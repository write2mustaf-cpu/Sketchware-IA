extends Node3D

const I18n = preload("i18n.gd")
## Standalone entry point for a graph exported by the 3D editor.
const Graph = preload("scene_graph.gd")
const Storage = preload("editor_scene_storage.gd")
const Runtime = preload("scene_playtest.gd")
const BUNDLED := "res://scene3d.json"
var game: Node3D

func _ready() -> void:
	var graph := Graph.new()
	var storage := Storage.new()
	if storage.load_into(graph, BUNDLED) != "current":
		_problem(I18n.t("workbench.open_failed"))
		return
	var candidate := Runtime.new()
	if not candidate.configure(graph.snapshot()):
		candidate.free()
		_problem(I18n.t("workbench.run_failed"))
		return
	game = candidate
	add_child(game)

func _problem(message: String) -> void:
	var hud := CanvasLayer.new()
	add_child(hud)
	var label := Label.new()
	label.position = Vector2(12, 16)
	label.text = message
	hud.add_child(label)
