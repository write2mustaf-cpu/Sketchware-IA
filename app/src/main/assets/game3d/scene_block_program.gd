extends RefCounted

const I18n = preload("i18n.gd")
## Interpreter for validated 3D scene-block ASTs. The resolver is scoped to
## one scene instance and must return its live Node3D for each stable ID.
## Positions are local (like scene-graph transforms). Nothing executes arbitrary code.
## A successful configure() starts a new session; declared numeric vars start at zero.

const EVENTS := ["start", "update", "button_press", "trigger_enter", "trigger_exit"]
const MAX_ID := 2147483647
const MAX_DEPTH := 16
const MAX_AST_NODES := 384
const MAX_REPEATS := 128
const MAX_INSTRUCTIONS := 1000
const MAX_NUMBER := 1000000.0
const MAX_POSITION := 1000.0
const MAX_VELOCITY := 1000.0
const VELOCITY_AXES := {"get_velocity_x": 0, "get_velocity_y": 1, "get_velocity_z": 2}
const INPUT_REPORTERS := ["joystick_x", "joystick_y", "button_pressed"]
const EXPR_TYPES := {
	"number": "number", "get_x": "number", "get_y": "number", "get_z": "number",
	"get_velocity_x": "number", "get_velocity_y": "number", "get_velocity_z": "number",
	"is_grounded": "bool", "joystick_x": "number", "joystick_y": "number", "button_pressed": "bool",
	"get_var": "number", "add": "number", "subtract": "number", "multiply": "number", "divide": "number",
	"absolute": "number", "minimum": "number", "maximum": "number", "remainder": "number",
	"boolean": "bool", "less_than": "bool", "greater_than": "bool", "equal": "bool",
	"less_or_equal": "bool", "greater_or_equal": "bool", "not_equal": "bool",
	"and": "bool", "or": "bool", "not": "bool",
}

var last_error := ""
var _initialized := false
var _program: Dictionary = {}
var _resolve: Callable
var _read_input: Callable
var _variables: Dictionary = {}
var _control_target := 0
var _control_links: Dictionary = {}
var _hud_targets: Dictionary = {}
var _last_hud_text_updates: Dictionary = {}
var _last_hud_bar_updates: Dictionary = {}
var _last_animation_action: Array = []
var _animation_clips: PackedStringArray = []

## Program contains arrays at start/update/button_press (omitted events are no-ops).
## Each command/reporter has op + ordered args. Control commands also have a
## body array; if alone may have an else array. Raw literals occur only in
## number/boolean, object IDs, literal HUD text, and variable-name fields.
func configure(program: Dictionary, resolve: Callable, control_target: int = 0, read_input: Callable = Callable(), hud_targets: Dictionary = {}, animation_clips: PackedStringArray = []) -> bool:
	last_error = ""
	if not resolve.is_valid():
		return _reject(I18n.t("program.invalid_resolver"))
	var validation := _analyze(program)
	if validation.is_empty():
		return false
	var instances := {}
	for id: int in validation.object_ids:
		var node: Variant = resolve.call(id)
		if not node is Object or not is_instance_valid(node) or not node is Node3D:
			return _reject(I18n.t("program.object_missing") % id)
		if validation.physics_ids.has(id) and not node is CharacterBody3D:
			return _reject(I18n.t("program.physics_needs_character") % id)
		var instance: int = node.get_instance_id()
		if instances.has(instance):
			return _reject(I18n.t("program.duplicate_object_ids"))
		instances[instance] = true
	for id: int in validation.hud_ids:
		if hud_targets.get(id) != validation.hud_ids[id]:
			return _reject("Escolha um item HUD do tipo correto nesta cena.")
	_hud_targets = hud_targets.duplicate()
	_animation_clips = animation_clips.duplicate()
	_last_animation_action.clear()
	_last_hud_text_updates.clear()
	_last_hud_bar_updates.clear()
	_program = _canonical_copy(program)
	_resolve = resolve
	_read_input = read_input
	_control_target = control_target
	_control_links.clear()
	_variables.clear()
	for name: String in validation.vars:
		_variables[name] = 0.0
	_initialized = true
	return true

## Checks detached scene data without constructing/rendering any Node3D.
## has_object(id) must return a boolean for each referenced stable ID.
func validate_schema(program: Variant, has_object: Callable) -> bool:
	last_error = ""
	if not has_object.is_valid():
		return _reject(I18n.t("program.invalid_object_index"))
	var validation := _analyze(program)
	if validation.is_empty():
		return false
	for id: int in validation.ids:
		if has_object.call(id) != true:
			return _reject(I18n.t("program.object_missing") % id)
	return true

## Snapshot-safe canonical copy, or null for an invalid program. An empty
## Dictionary is a valid typed program, distinct from validation failure.
func canonical_schema(program: Variant, has_object: Callable) -> Variant:
	return _canonical_copy(program) if validate_schema(program, has_object) else null

func _canonical_copy(program: Dictionary) -> Dictionary:
	var result := program.duplicate(true)
	for event: String in result:
		for block: Dictionary in result[event]:
			_canonicalize_block(block)
	return result

func _canonicalize_block(block: Dictionary) -> void:
	if block.op in ["set_xyz", "move_xyz", "get_x", "get_y", "get_z", "bind_joystick", "bind_jump", "set_velocity", "is_grounded", "set_hud_text", "set_hud_bar", "play_character_animation", "stop_character_animation"] or block.op in VELOCITY_AXES or block.op in INPUT_REPORTERS:
		block.args[0] = int(block.args[0])
	elif block.op == "number":
		block.args[0] = float(block.args[0])
	for argument: Variant in block.args:
		if argument is Dictionary:
			_canonicalize_block(argument)
	for branch: String in ["body", "else"]:
		for child: Dictionary in block.get(branch, []):
			_canonicalize_block(child)

func _analyze(program: Variant) -> Dictionary:
	if not program is Dictionary:
		_reject(I18n.t("program.invalid_program"))
		return {}
	for event: Variant in program:
		if not event is String or event not in EVENTS:
			_reject(I18n.t("program.unknown_event"))
			return {}
	var validation := {"count": 0, "vars": {}, "reads": {}, "ids": {}, "object_ids": {}, "physics_ids": {}, "hud_ids": {}}
	for event: String in EVENTS:
		if not _validate_body(program.get(event, []), 1, validation):
			return {}
	for name: String in validation.reads:
		if not validation.vars.has(name):
			_reject(I18n.t("program.undeclared_variable") % name)
			return {}
	return validation

func is_control_linked(op: String) -> bool:
	return _control_links.get(op, false)

func get_variable(name: String) -> float:
	return _variables.get(name, 0.0)

func hud_text_updates() -> Dictionary:
	return _last_hud_text_updates.duplicate()

func hud_bar_updates() -> Dictionary:
	return _last_hud_bar_updates.duplicate()

func animation_action() -> Array:
	return _last_animation_action.duplicate()

## Executes an event transaction. Reads observe earlier staged statements.
## Any failure (including deletion or exhausted budget) discards all staged
## positions, velocities, HUD edits and variables from the event.
func run_event(event: String, instruction_budget: int = MAX_INSTRUCTIONS) -> bool:
	last_error = ""
	_last_hud_text_updates.clear()
	_last_hud_bar_updates.clear()
	_last_animation_action.clear()
	if not _initialized or not _resolve.is_valid() or event not in EVENTS:
		return _reject(I18n.t("program.invalid_event_session"))
	if instruction_budget < 1 or instruction_budget > MAX_INSTRUCTIONS:
		return _reject(I18n.t("program.invalid_instruction_limit"))
	var tx := {
		"remaining": instruction_budget, "vars": _variables.duplicate(),
		"nodes": {}, "ids_by_instance": {}, "positions": {}, "velocities": {}, "hud_text": {}, "hud_bar": {}, "animation": [], "inputs": {}, "links": _control_links.duplicate(),
	}
	if not _execute(_program.get(event, []), tx):
		return false
	for id: int in tx.nodes:
		if not is_instance_valid(tx.nodes[id]):
			return _reject(I18n.t("program.object_removed") % id)
	for id: int in tx.positions:
		var object: Node3D = tx.nodes[id]
		object.position = tx.positions[id]
	for id: int in tx.velocities:
		var body: CharacterBody3D = tx.nodes[id]
		body.velocity = tx.velocities[id]
	_last_hud_text_updates = tx.hud_text
	_last_hud_bar_updates = tx.hud_bar
	_last_animation_action = tx.animation
	_variables = tx.vars
	_control_links = tx.links
	return true

func _reject(message: String) -> bool:
	last_error = message
	return false

func _count(depth: int, state: Dictionary) -> bool:
	state.count += 1
	if depth > MAX_DEPTH or state.count > MAX_AST_NODES:
		return _reject(I18n.t("program.too_large"))
	return true

func _validate_body(body: Variant, depth: int, state: Dictionary) -> bool:
	if not body is Array or body.size() > MAX_AST_NODES:
		return _reject(I18n.t("program.invalid_sequence"))
	for node: Variant in body:
		if not _validate_statement(node, depth, state):
			return false
	return true

func _header_valid(node: Variant) -> bool:
	return node is Dictionary and node.get("op") is String and node.get("args") is Array

func _validate_statement(node: Variant, depth: int, state: Dictionary) -> bool:
	if not _count(depth, state):
		return false
	if not _header_valid(node):
		return _reject(I18n.t("program.invalid_command"))
	var op: String = node.op
	var args: Array = node.args
	match op:
		"bind_joystick", "bind_jump":
			return (node.size() == 2 and args.size() == 1 and _validate_id(args[0], state)) or _reject(I18n.t("program.choose_character_control"))
		"set_xyz", "move_xyz", "set_velocity":
			if node.size() != 2 or args.size() != 4 or not _validate_id(args[0], state, false, op == "set_velocity"):
				return _reject(I18n.t("program.invalid_target_args") % op)
			for i: int in range(1, 4):
				if not _validate_expression(args[i], "number", depth + 1, state):
					return false
			return true
		"play_character_animation", "stop_character_animation":
			var play: bool = op == "play_character_animation"
			return (node.size() == 2 and args.size() == (2 if play else 1)
				and _validate_id(args[0], state, false, true)
				and (not play or _valid_clip_name(args[1]))) or _reject("Escolha um Personagem e um clipe válido.")
		"set_hud_text":
			if node.size() != 2 or args.size() != 2 or not _validate_id(args[0], state, true) or not _valid_hud_text(args[1]):
				return _reject("Escolha um Texto HUD e use até 80 caracteres em uma linha.")
			return _declare_hud_target(state, int(args[0]), "hud_text")
		"set_hud_bar":
			if node.size() != 2 or args.size() != 2 or not _validate_id(args[0], state, true):
				return _reject("Escolha uma Barra HUD e informe um valor percentual.")
			return _declare_hud_target(state, int(args[0]), "hud_bar") \
				and _validate_expression(args[1], "number", depth + 1, state)
		"set_var":
			if node.size() != 2 or args.size() != 2 or not _valid_name(args[0]):
				return _reject(I18n.t("program.invalid_variable_args"))
			state.vars[args[0]] = true
			return _validate_expression(args[1], "number", depth + 1, state)
		"if", "repeat":
			var has_else: bool = op == "if" and node.has("else")
			if node.size() != (4 if has_else else 3) or args.size() != 1 or not node.has("body"):
				return _reject(I18n.t("program.invalid_structure") % op)
			if not _validate_expression(args[0], "bool" if op == "if" else "number", depth + 1, state):
				return false
			if op == "repeat" and args[0].op == "number" and not _valid_repeat(args[0].args[0]):
				return _reject(I18n.t("program.repeat_integer") % MAX_REPEATS)
			if not _validate_body(node.body, depth + 1, state):
				return false
			return not has_else or _validate_body(node["else"], depth + 1, state)
	return _reject(I18n.t("program.unknown_command") % op)

func _validate_expression(node: Variant, expected: String, depth: int, state: Dictionary) -> bool:
	if not _count(depth, state):
		return false
	if not _header_valid(node) or node.size() != 2 or EXPR_TYPES.get(node.op) != expected:
		return _reject(I18n.t("program.input_type") % expected)
	var args: Array = node.args
	match node.op:
		"number":
			return (args.size() == 1 and _valid_number(args[0])) or _reject(I18n.t("program.invalid_number_constant"))
		"boolean":
			return (args.size() == 1 and args[0] is bool) or _reject(I18n.t("program.invalid_boolean_constant"))
		"get_x", "get_y", "get_z":
			return (args.size() == 1 and _validate_id(args[0], state)) or _reject(I18n.t("program.invalid_object_ref"))
		"get_velocity_x", "get_velocity_y", "get_velocity_z", "is_grounded":
			return (args.size() == 1 and _validate_id(args[0], state, false, true)) or _reject(I18n.t("program.choose_character_block"))
		"joystick_x", "joystick_y", "button_pressed":
			return (args.size() == 1 and _validate_id(args[0], state, true)) or _reject(I18n.t("program.choose_scene_control"))
		"get_var":
			if args.size() != 1 or not _valid_name(args[0]):
				return _reject(I18n.t("program.invalid_variable_ref"))
			state.reads[args[0]] = true
			return true
		"absolute":
			return (args.size() == 1 and _validate_expression(args[0], "number", depth + 1, state)) or _reject(I18n.t("program.absolute_needs_number"))
		"not":
			return (args.size() == 1 and _validate_expression(args[0], "bool", depth + 1, state)) or _reject(I18n.t("program.negation_needs_bool"))
		"and", "or":
			if args.size() != 2:
				return _reject(I18n.t("program.logical_needs_two"))
			return _validate_expression(args[0], "bool", depth + 1, state) and _validate_expression(args[1], "bool", depth + 1, state)
		"add", "subtract", "multiply", "divide", "minimum", "maximum", "remainder", \
		"less_than", "greater_than", "equal", "less_or_equal", "greater_or_equal", "not_equal":
			if args.size() != 2:
				return _reject(I18n.t("program.binary_needs_two"))
			return _validate_expression(args[0], "number", depth + 1, state) and _validate_expression(args[1], "number", depth + 1, state)
	return _reject(I18n.t("program.unknown_expression"))

func _validate_id(value: Variant, state: Dictionary, input: bool = false, physics: bool = false) -> bool:
	if not (value is int or value is float) or not is_finite(float(value)) or value < 1 or value > MAX_ID or float(value) != floorf(float(value)):
		return false
	var id := int(value)
	state.ids[id] = true
	if not input:
		state.object_ids[id] = true
	if physics:
		state.physics_ids[id] = true
	return true

func _declare_hud_target(state: Dictionary, id: int, shape: String) -> bool:
	if state.hud_ids.get(id, shape) != shape:
		return _reject("O mesmo item HUD não pode ser de dois tipos.")
	state.hud_ids[id] = shape
	return true

func _valid_clip_name(value: Variant) -> bool:
	if not value is String or value.is_empty() or value.length() > 32:
		return false
	for i in range(value.length()):
		var code: int = value.unicode_at(i)
		if not ((code >= 65 and code <= 90) or (code >= 97 and code <= 122)
			or (i > 0 and ((code >= 48 and code <= 57) or code == 95))):
			return false
	return true

func _valid_hud_text(value: Variant) -> bool:
	if not value is String or value.length() > 80:
		return false
	for i: int in range(value.length()):
		var code: int = value.unicode_at(i)
		if code < 32 or code == 0x2028 or code == 0x2029 or (code >= 0xd800 and code <= 0xdfff):
			return false
	return true

func _valid_number(value: Variant) -> bool:
	return (value is int or value is float) and is_finite(float(value)) and absf(float(value)) <= MAX_NUMBER

func _valid_repeat(value: float) -> bool:
	return value >= 0 and value <= MAX_REPEATS and floorf(value) == value

func _valid_name(value: Variant) -> bool:
	if not value is String or value.length() == 0 or value.length() > 32:
		return false
	for i: int in range(value.length()):
		var code: int = value.unicode_at(i)
		if code == 95 or (code >= 65 and code <= 90) or (code >= 97 and code <= 122):
			continue
		if i == 0 or code < 48 or code > 57:
			return false
	return true

func _consume(tx: Dictionary) -> bool:
	if tx.remaining <= 0:
		return _reject(I18n.t("program.instruction_limit"))
	tx.remaining -= 1
	return true

func _execute(commands: Array, tx: Dictionary) -> bool:
	for command: Dictionary in commands:
		if not _consume(tx):
			return false
		var args: Array = command.args
		match command.op:
			"bind_joystick", "bind_jump":
				if _control_target == 0 or int(args[0]) != _control_target:
					return _reject(I18n.t("program.control_must_attach"))
				tx.links[command.op] = true
			"set_xyz", "move_xyz", "set_velocity":
				var xyz: Array[float] = []
				for i: int in range(1, 4):
					var value: Variant = _evaluate(args[i], tx)
					if value == null:
						return false
					xyz.append(value)
				var id := int(args[0])
				var vector := Vector3(xyz[0], xyz[1], xyz[2])
				if command.op == "set_velocity":
					if _character(id, tx) == null:
						return false
					if not _valid_vector(vector, MAX_VELOCITY):
						return _reject(I18n.t("program.speed_out_of_range"))
					tx.velocities[id] = vector
				else:
					var previous: Variant = _position(id, tx)
					if previous == null:
						return false
					if command.op == "move_xyz":
						vector += previous
					if not _valid_vector(vector, MAX_POSITION):
						return _reject(I18n.t("program.position_out_of_range"))
					tx.positions[id] = vector
			"play_character_animation", "stop_character_animation":
				if int(args[0]) != _control_target or _animation_clips.is_empty() or _character(int(args[0]), tx) == null:
					return _reject("Este Personagem não tem um GLB animado disponível.")
				var play: bool = command.op == "play_character_animation"
				if play and not _animation_clips.has(args[1]):
					return _reject(I18n.t("program.animation_clip_missing") % args[1])
				tx.animation = ["play", args[1]] if play else ["stop", ""]
			"set_hud_text":
				var id := int(args[0])
				if _hud_targets.get(id) != "hud_text":
					return _reject(I18n.t("program.hud_text_unavailable"))
				tx.hud_text[id] = args[1]
			"set_hud_bar":
				var id := int(args[0])
				if _hud_targets.get(id) != "hud_bar":
					return _reject(I18n.t("program.hud_bar_unavailable"))
				var value: Variant = _evaluate(args[1], tx)
				if value == null:
					return false
				tx.hud_bar[id] = clampf(float(value), 0.0, 100.0)
			"set_var":
				var value: Variant = _evaluate(args[1], tx)
				if value == null:
					return false
				tx.vars[args[0]] = value
			"if":
				var condition: Variant = _evaluate(args[0], tx)
				if condition == null or not _execute(command.body if condition else command.get("else", []), tx):
					return false
			"repeat":
				var repeats: Variant = _evaluate(args[0], tx)
				if repeats == null:
					return false
				if not _valid_repeat(repeats):
					return _reject(I18n.t("program.repeat_integer") % MAX_REPEATS)
				for i: int in range(int(repeats)):
					if not _consume(tx) or not _execute(command.body, tx):
						return false
	return true

func _evaluate(node: Dictionary, tx: Dictionary) -> Variant:
	if not _consume(tx):
		return null
	var args: Array = node.args
	match node.op:
		"number":
			return float(args[0])
		"boolean":
			return args[0]
		"get_var":
			return tx.vars[args[0]]
		"get_x", "get_y", "get_z":
			var pos: Variant = _position(int(args[0]), tx)
			if pos == null:
				return null
			var axis: int = {"get_x": 0, "get_y": 1, "get_z": 2}[node.op]
			return pos[axis]
		"get_velocity_x", "get_velocity_y", "get_velocity_z", "is_grounded":
			var id := int(args[0])
			var body := _character(id, tx)
			if body == null:
				return null
			if node.op == "is_grounded":
				return body.is_on_floor()
			var velocity: Vector3 = tx.velocities.get(id, body.velocity)
			if not _valid_vector(velocity, MAX_VELOCITY):
				_reject(I18n.t("program.speed_out_of_range"))
				return null
			return velocity[VELOCITY_AXES[node.op]]
		"joystick_x", "joystick_y", "button_pressed":
			return _input_value(node.op, int(args[0]), tx)
		"absolute":
			var operand: Variant = _evaluate(args[0], tx)
			if operand == null:
				return null
			var absolute := absf(float(operand))
			if _valid_number(absolute):
				return absolute
			_reject("Resultado numérico fora dos limites.")
		"not":
			var operand: Variant = _evaluate(args[0], tx)
			return null if operand == null else not operand
		"and", "or":
			var left: Variant = _evaluate(args[0], tx)
			if left == null:
				return null
			if (node.op == "and" and not left) or (node.op == "or" and left):
				return left
			return _evaluate(args[1], tx)
		"add", "subtract", "multiply", "divide", "minimum", "maximum", "remainder", \
		"less_than", "greater_than", "equal", "less_or_equal", "greater_or_equal", "not_equal":
			var left: Variant = _evaluate(args[0], tx)
			if left == null:
				return null
			var right: Variant = _evaluate(args[1], tx)
			if right == null:
				return null
			var result: float
			match node.op:
				"less_than": return left < right
				"greater_than": return left > right
				"equal": return left == right
				"less_or_equal": return left <= right
				"greater_or_equal": return left >= right
				"not_equal": return left != right
				"add": result = left + right
				"subtract": result = left - right
				"multiply": result = left * right
				"minimum": result = minf(float(left), float(right))
				"maximum": result = maxf(float(left), float(right))
				"remainder":
					if right == 0.0:
						_reject("Resto da divisão por zero.")
						return null
					# Like the native remainder operator, retain the numerator's sign.
					result = fmod(float(left), float(right))
				"divide":
					if right == 0.0:
						_reject(I18n.t("program.division_by_zero"))
						return null
					result = left / right
			if _valid_number(result):
				return result
			_reject(I18n.t("program.result_out_of_range"))
	return null

func _input_value(op: String, id: int, tx: Dictionary) -> Variant:
	var key := "%s:%d" % [op, id]
	if tx.inputs.has(key):
		return tx.inputs[key]
	if not _read_input.is_valid():
		_reject(I18n.t("program.controls_unavailable"))
		return null
	var value: Variant = _read_input.call(op, id)
	if op == "button_pressed":
		if not value is bool:
			_reject(I18n.t("program.invalid_button_value"))
			return null
	elif not _valid_number(value) or absf(float(value)) > 1.0:
		_reject(I18n.t("program.joystick_range"))
		return null
	else:
		value = float(value)
	tx.inputs[key] = value
	return value

func _character(id: int, tx: Dictionary) -> CharacterBody3D:
	var node := _live_node(id, tx)
	if node != null and not node is CharacterBody3D:
		_reject(I18n.t("program.physics_needs_character") % id)
		return null
	return node as CharacterBody3D

func _live_node(id: int, tx: Dictionary) -> Node3D:
	if not tx.nodes.has(id):
		var node: Variant = _resolve.call(id)
		if not node is Object or not is_instance_valid(node) or not node is Node3D:
			_reject(I18n.t("program.object_missing") % id)
			return null
		var instance: int = node.get_instance_id()
		if tx.ids_by_instance.has(instance):
			_reject(I18n.t("program.duplicate_object_ids"))
			return null
		tx.ids_by_instance[instance] = id
		tx.nodes[id] = node
	var live: Variant = tx.nodes[id]
	if not is_instance_valid(live):
		_reject(I18n.t("program.object_removed") % id)
		return null
	return live

func _position(id: int, tx: Dictionary) -> Variant:
	var live := _live_node(id, tx)
	if live == null:
		return null
	var position: Vector3 = tx.positions.get(id, live.position)
	if not _valid_vector(position, MAX_POSITION):
		_reject(I18n.t("program.object_position_out_of_range"))
		return null
	return position

func _valid_vector(vector: Vector3, bound: float) -> bool:
	return vector.is_finite() and absf(vector.x) <= bound and absf(vector.y) <= bound and absf(vector.z) <= bound
