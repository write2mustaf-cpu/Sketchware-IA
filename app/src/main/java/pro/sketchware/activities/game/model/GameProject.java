package pro.sketchware.activities.game.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Root 2D game project configuration containing scenes, prefabs, and global variables.
 */
public class GameProject {
    public static final int CURRENT_SCHEMA_VERSION = 1;
    private static final int MIN_VIEWPORT_SIZE = 240;
    private static final int MAX_VIEWPORT_SIZE = 8192;
    private static final int MIN_TARGET_FPS = 15;
    private static final int MAX_TARGET_FPS = 120;

    public int schemaVersion = CURRENT_SCHEMA_VERSION;
    public String scId;
    public int virtualWidth = 1280;
    public int virtualHeight = 720;
    public boolean landscape = true;
    public int targetFps = 60;
    public boolean showDebugHitboxes = false;
    public String startSceneId = "scene_1";
    public ArrayList<GameScene> scenes = new ArrayList<>();
    public ArrayList<GameObjectBean> prefabs = new ArrayList<>();
    public ArrayList<GameScriptNode> prefabScripts = new ArrayList<>();
    public HashMap<String, String> globalVariables = new HashMap<>();

    public GameProject() {
    }

    public void ensureInitialized(String fallbackScId) {
        if (schemaVersion <= 0) {
            schemaVersion = CURRENT_SCHEMA_VERSION;
        }
        if (scId == null || scId.isEmpty()) {
            scId = fallbackScId == null ? "" : fallbackScId;
        }
        if (virtualWidth <= 0) {
            virtualWidth = landscape ? 1280 : 720;
        }
        if (virtualHeight <= 0) {
            virtualHeight = landscape ? 720 : 1280;
        }
        if (targetFps <= 0) {
            targetFps = 60;
        }
        virtualWidth = clampInt(virtualWidth, MIN_VIEWPORT_SIZE, MAX_VIEWPORT_SIZE);
        virtualHeight = clampInt(virtualHeight, MIN_VIEWPORT_SIZE, MAX_VIEWPORT_SIZE);
        targetFps = clampInt(targetFps, MIN_TARGET_FPS, MAX_TARGET_FPS);
        if (scenes == null) {
            scenes = new ArrayList<>();
        }
        scenes.removeIf(java.util.Objects::isNull);
        if (scenes.isEmpty()) {
            GameProject def = createDefault(scId);
            scenes.addAll(def.scenes);
            if (prefabs == null || prefabs.isEmpty()) {
                prefabs = def.prefabs;
            }
            if (globalVariables == null || globalVariables.isEmpty()) {
                globalVariables = def.globalVariables;
            }
            startSceneId = def.startSceneId;
        }
        for (GameScene scene : scenes) {
            scene.ensureInitialized();
        }
        normalizeSceneIdentities();
        if (prefabs == null) {
            prefabs = new ArrayList<>();
        }
        prefabs.removeIf(java.util.Objects::isNull);
        for (GameObjectBean prefab : prefabs) {
            prefab.ensureInitialized();
        }
        normalizePrefabIdentities();
        if (prefabScripts == null) {
            prefabScripts = new ArrayList<>();
        } else {
            for (GameScriptNode script : prefabScripts) {
                if (script != null) {
                    script.ensureInitialized();
                }
            }
        }
        if (globalVariables == null) {
            globalVariables = new HashMap<>();
        }
        if (startSceneId == null || startSceneId.isEmpty() || getSceneById(startSceneId) == null) {
            startSceneId = scenes.get(0).id;
        }
    }

    /**
     * Deep copy suitable for handing to a background save task; the live project may keep
     * mutating while the snapshot is serialized and written.
     */
    public GameProject copy() {
        GameProject clone = new GameProject();
        clone.schemaVersion = schemaVersion;
        clone.scId = scId;
        clone.virtualWidth = virtualWidth;
        clone.virtualHeight = virtualHeight;
        clone.landscape = landscape;
        clone.targetFps = targetFps;
        clone.showDebugHitboxes = showDebugHitboxes;
        clone.startSceneId = startSceneId;
        if (scenes != null) {
            for (GameScene scene : scenes) {
                if (scene != null) {
                    clone.scenes.add(scene.copy(scene.id, scene.name));
                }
            }
        }
        if (prefabs != null) {
            for (GameObjectBean prefab : prefabs) {
                if (prefab != null) {
                    clone.prefabs.add(prefab.copy());
                }
            }
        }
        if (prefabScripts != null) {
            for (GameScriptNode script : prefabScripts) {
                if (script != null) {
                    clone.prefabScripts.add(script.copy());
                }
            }
        }
        if (globalVariables != null) {
            clone.globalVariables = new HashMap<>(globalVariables);
        }
        return clone;
    }

    private void normalizeSceneIdentities() {
        Set<String> usedIds = new HashSet<>();
        for (int i = 0; i < scenes.size(); i++) {
            GameScene scene = scenes.get(i);
            String base = scene.id == null || scene.id.trim().isEmpty()
                    ? "scene_" + (i + 1) : scene.id;
            String id = uniqueFrom(base, usedIds);
            scene.id = id;
            usedIds.add(lower(id));
        }
        Set<String> usedNames = new HashSet<>();
        for (int i = 0; i < scenes.size(); i++) {
            GameScene scene = scenes.get(i);
            String base = scene.name == null || scene.name.trim().isEmpty()
                    ? "Scene " + (i + 1) : scene.name.trim();
            String name = base;
            int suffix = 2;
            while (usedNames.contains(lower(name)) || usedIds.contains(lower(name))) {
                name = base + " (" + suffix++ + ")";
            }
            scene.name = name;
            usedNames.add(lower(name));
        }
    }

    private void normalizePrefabIdentities() {
        Set<String> usedIds = new HashSet<>();
        for (int i = 0; i < prefabs.size(); i++) {
            GameObjectBean prefab = prefabs.get(i);
            String base = prefab.id == null || prefab.id.trim().isEmpty()
                    ? "prefab_" + (i + 1) : prefab.id;
            String id = uniqueFrom(base, usedIds);
            prefab.id = id;
            usedIds.add(lower(id));
        }
        Set<String> usedNames = new HashSet<>();
        for (int i = 0; i < prefabs.size(); i++) {
            GameObjectBean prefab = prefabs.get(i);
            String base = prefab.name == null || prefab.name.trim().isEmpty()
                    ? "Prefab " + (i + 1) : prefab.name.trim();
            String name = base;
            int suffix = 2;
            while (usedNames.contains(lower(name)) || usedIds.contains(lower(name))) {
                name = base + " (" + suffix++ + ")";
            }
            prefab.name = name;
            usedNames.add(lower(name));
        }
    }

    private static String uniqueFrom(String base, Set<String> usedLower) {
        String candidate = base;
        int suffix = 2;
        while (usedLower.contains(lower(candidate))) {
            candidate = base + "_" + suffix++;
        }
        return candidate;
    }

    private static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    /**
     * Removes a saved prefab by ID and cascades deletion to matching {@link #prefabScripts}.
     *
     * @return {@code true} if a prefab was removed.
     */
    public boolean removePrefab(String prefabId) {
        return removePrefab(prefabId, true);
    }

    /**
     * Removes a saved prefab and its scripts. When {@code detachInstances} is true, placed
     * objects lose their {@code prefabId} link so they cannot keep targeting a deleted template.
     * Replacing a prefab by name reuses its ID and passes {@code false} to preserve links.
     */
    public boolean removePrefab(String prefabId, boolean detachInstances) {
        if (prefabId == null || prefabId.isEmpty() || prefabs == null) {
            return false;
        }
        boolean removed = false;
        String prefabName = "";
        for (int i = prefabs.size() - 1; i >= 0; i--) {
            GameObjectBean p = prefabs.get(i);
            if (p != null && prefabId.equals(p.id)) {
                if (p.name != null) {
                    prefabName = p.name;
                }
                prefabs.remove(i);
                removed = true;
            }
        }
        if (prefabScripts != null) {
            for (int i = prefabScripts.size() - 1; i >= 0; i--) {
                GameScriptNode s = prefabScripts.get(i);
                if (s != null && prefabId.equals(s.targetObjectId)) {
                    prefabScripts.remove(i);
                }
            }
        }
        if (detachInstances && scenes != null) {
            for (GameScene scene : scenes) {
                if (scene == null) {
                    continue;
                }
                // Older editor builds copied prefab scripts into scene.scripts; drop those
                // stale copies together with the template they belonged to.
                if (scene.scripts != null) {
                    scene.scripts.removeIf(s -> s != null && prefabId.equals(s.targetObjectId));
                }
                if (scene.objects == null) {
                    continue;
                }
                for (GameObjectBean obj : scene.objects) {
                    if (obj != null && prefabId.equals(obj.prefabId)) {
                        obj.prefabId = "";
                        if (!prefabName.isEmpty() && prefabName.equals(obj.prefabName)) {
                            obj.prefabName = "";
                        }
                    }
                }
            }
        }
        return removed;
    }

    /**
     * Repairs {@link #startSceneId} if it pointed to the deleted scene and resets Goal targets
     * that referenced the deleted scene (by ID or display name) back to {@code "__next__"}.
     */
    public void cleanupDeletedSceneReferences(String deletedSceneId, String deletedSceneName) {
        String idTrim = deletedSceneId == null ? "" : deletedSceneId.trim();
        String nameTrim = deletedSceneName == null ? "" : deletedSceneName.trim();
        if (!idTrim.isEmpty() && idTrim.equals(startSceneId) || getSceneById(startSceneId) == null) {
            startSceneId = (scenes != null && !scenes.isEmpty() && scenes.get(0) != null)
                    ? scenes.get(0).id
                    : "";
        }
        if (idTrim.isEmpty() && nameTrim.isEmpty()) {
            return;
        }
        if (scenes != null) {
            for (GameScene s : scenes) {
                if (s != null) {
                    resetDeletedSceneTargets(s.objects, idTrim, nameTrim);
                    resetDeletedSceneRefsInScripts(s.scripts, idTrim, nameTrim);
                }
            }
        }
        resetDeletedSceneTargets(prefabs, idTrim, nameTrim);
        resetDeletedSceneRefsInScripts(prefabScripts, idTrim, nameTrim);
    }

    private static void resetDeletedSceneRefsInScripts(List<GameScriptNode> scripts, String deletedId, String deletedName) {
        if (scripts == null) {
            return;
        }
        for (GameScriptNode node : scripts) {
            if (node == null) {
                continue;
            }
            resetDeletedSceneRefsInBlocks(node.blocks, deletedId, deletedName);
            if (node.floatingStacks != null) {
                for (ArrayList<GameBlockItem> stack : node.floatingStacks) {
                    resetDeletedSceneRefsInBlocks(stack, deletedId, deletedName);
                }
            }
        }
    }

    private static void resetDeletedSceneRefsInBlocks(List<GameBlockItem> blocks, String deletedId, String deletedName) {
        if (blocks == null) {
            return;
        }
        for (GameBlockItem b : blocks) {
            if (b == null) {
                continue;
            }
            if (("loadScene".equals(b.opCode) || "loadSceneWithTransition".equals(b.opCode))
                    && b.parameters != null && !b.parameters.isEmpty()) {
                String ref = b.parameters.get(0);
                String trimmed = ref == null ? "" : ref.trim();
                if ((!deletedId.isEmpty() && deletedId.equalsIgnoreCase(trimmed))
                        || (!deletedName.isEmpty() && deletedName.equalsIgnoreCase(trimmed))) {
                    b.parameters.set(0, "__next__");
                }
            }
            resetDeletedSceneRefsInBlocks(b.paramBlocks, deletedId, deletedName);
            resetDeletedSceneRefsInBlocks(b.subStack1, deletedId, deletedName);
            resetDeletedSceneRefsInBlocks(b.subStack2, deletedId, deletedName);
        }
    }

    private static void resetDeletedSceneTargets(List<GameObjectBean> objs, String deletedId, String deletedName) {
        if (objs == null) {
            return;
        }
        for (GameObjectBean obj : objs) {
            if (obj == null || obj.targetScene == null) {
                continue;
            }
            String ref = obj.targetScene.trim();
            if ((!deletedId.isEmpty() && deletedId.equalsIgnoreCase(ref))
                    || (!deletedName.isEmpty() && deletedName.equalsIgnoreCase(ref))) {
                obj.targetScene = "__next__";
            }
        }
    }

    public GameScene getSceneById(String id) {
        if (id == null || scenes == null) {
            return null;
        }
        for (GameScene scene : scenes) {
            if (scene != null && id.equals(scene.id)) {
                return scene;
            }
        }
        return null;
    }

    public GameScene getStartScene() {
        GameScene start = getSceneById(startSceneId);
        if (start != null) {
            return start;
        }
        if (scenes != null && !scenes.isEmpty()) {
            return scenes.get(0);
        }
        return null;
    }

    /**
     * Checks whether any scene (excluding {@code excludeSceneId} if provided) already uses {@code name}.
     */
    public boolean hasSceneWithName(String name, String excludeSceneId) {
        if (name == null || scenes == null) {
            return false;
        }
        String candidate = name.trim();
        if (candidate.isEmpty()) {
            return false;
        }
        for (GameScene scene : scenes) {
            if (scene == null) {
                continue;
            }
            if (excludeSceneId != null && excludeSceneId.equals(scene.id)) {
                continue;
            }
            if ((scene.name != null && candidate.equalsIgnoreCase(scene.name.trim()))
                    || (scene.id != null && candidate.equalsIgnoreCase(scene.id))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Renames {@code targetScene} after validating non-empty unique name, and propagates the name
     * change to all Goal targets and scene-loading blocks across the project.
     *
     * @return {@code true} if the scene name is valid and applied (or unchanged); {@code false} if invalid or duplicate.
     */
    public boolean renameScene(GameScene targetScene, String rawNewName) {
        if (targetScene == null || rawNewName == null) {
            return false;
        }
        String newName = rawNewName.trim();
        if (newName.isEmpty()) {
            return false;
        }
        String oldName = targetScene.name == null ? "" : targetScene.name.trim();
        if (newName.equals(oldName)) {
            targetScene.name = newName;
            return true;
        }
        if (hasSceneWithName(newName, targetScene.id)) {
            return false;
        }
        targetScene.name = newName;
        if (!oldName.isEmpty()) {
            propagateSceneNameChange(oldName, newName);
        }
        return true;
    }

    private void propagateSceneNameChange(String oldName, String newName) {
        if (scenes != null) {
            for (GameScene s : scenes) {
                if (s == null) {
                    continue;
                }
                updateSceneRefsInObjects(s.objects, oldName, newName);
                updateSceneRefsInScripts(s.scripts, oldName, newName);
            }
        }
        updateSceneRefsInObjects(prefabs, oldName, newName);
        updateSceneRefsInScripts(prefabScripts, oldName, newName);
    }

    private static void updateSceneRefsInObjects(List<GameObjectBean> objs, String oldName, String newName) {
        if (objs == null) {
            return;
        }
        for (GameObjectBean obj : objs) {
            if (obj != null && obj.targetScene != null
                    && oldName.equalsIgnoreCase(obj.targetScene.trim())) {
                obj.targetScene = newName;
            }
        }
    }

    private static void updateSceneRefsInScripts(List<GameScriptNode> scripts, String oldName, String newName) {
        if (scripts == null) {
            return;
        }
        for (GameScriptNode node : scripts) {
            if (node != null) {
                updateSceneRefsInBlocks(node.blocks, oldName, newName);
                if (node.floatingStacks != null) {
                    for (ArrayList<GameBlockItem> stack : node.floatingStacks) {
                        updateSceneRefsInBlocks(stack, oldName, newName);
                    }
                }
            }
        }
    }

    private static void updateSceneRefsInBlocks(List<GameBlockItem> blocks, String oldName, String newName) {
        if (blocks == null) {
            return;
        }
        for (GameBlockItem b : blocks) {
            if (b == null) {
                continue;
            }
            if (("loadScene".equals(b.opCode) || "loadSceneWithTransition".equals(b.opCode))
                    && b.parameters != null && !b.parameters.isEmpty()) {
                String currentRef = b.parameters.get(0);
                if (currentRef != null && oldName.equalsIgnoreCase(currentRef.trim())) {
                    b.parameters.set(0, newName);
                }
            }
            updateSceneRefsInBlocks(b.paramBlocks, oldName, newName);
            updateSceneRefsInBlocks(b.subStack1, oldName, newName);
            updateSceneRefsInBlocks(b.subStack2, oldName, newName);
        }
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Creates an empty starter 2D game project with a blank "Scene 1"
     * so the user can freely choose and place any world/HUD objects.
     */
    public static GameProject createDefault(String scId) {
        GameProject project = new GameProject();
        project.scId = scId == null ? "" : scId;
        project.virtualWidth = 1280;
        project.virtualHeight = 720;
        project.landscape = true;
        project.targetFps = 60;
        project.showDebugHitboxes = false;
        project.startSceneId = "scene_1";

        GameScene scene = new GameScene("scene_1", "Scene 1");
        scene.backgroundColor = 0xFF141A24;
        scene.gravityY = 980f;
        scene.worldWidth = 0;
        scene.worldHeight = 0;
        scene.worldBoundsMode = GameScene.WORLD_BOUNDS_FREE;

        project.scenes.add(scene);
        return project;
    }
}
