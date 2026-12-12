package pro.sketchware.activities.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.StringWriter;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import pro.sketchware.activities.game.blocks.GameBlockBeanConverter;
import pro.sketchware.activities.game.blocks.GameBlockCatalog;
import pro.sketchware.activities.game.compiler.GameApkSourceGenerator;
import pro.sketchware.activities.game.model.GameBlockItem;
import pro.sketchware.activities.game.model.GameObjectBean;
import pro.sketchware.activities.game.model.GameProject;
import pro.sketchware.activities.game.model.GameProjectRepository;
import pro.sketchware.activities.game.model.GameScene;
import pro.sketchware.activities.game.model.GameScriptNode;
import pro.sketchware.activities.game.ui.GamePropertyPanelView;

public class GameProjectAndCatalogTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void renameSceneValidatesUniquenessAndPropagatesReferences() {
        GameProject project = new GameProject();
        GameScene scene1 = new GameScene("scene_1", "Stage 1");
        GameScene scene2 = new GameScene("scene_2", "Stage 2");
        project.scenes.add(scene1);
        project.scenes.add(scene2);

        GameObjectBean goal = new GameObjectBean();
        goal.type = GameObjectBean.TYPE_GOAL;
        goal.targetScene = "Stage 2";
        scene1.objects.add(goal);

        GameBlockItem loadBlock = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("loadScene"));
        loadBlock.parameters.set(0, "Stage 2");
        GameBlockItem ifBlock = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("if"));
        ifBlock.subStack1.add(loadBlock);

        GameScriptNode sceneScript = new GameScriptNode();
        sceneScript.blocks.add(ifBlock);
        scene1.scripts.add(sceneScript);

        GameBlockItem prefabLoad = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("loadSceneWithTransition"));
        prefabLoad.parameters.set(0, "Stage 2");
        GameScriptNode prefabScript = new GameScriptNode();
        prefabScript.blocks.add(prefabLoad);
        project.prefabScripts.add(prefabScript);

        assertFalse(project.renameScene(scene2, "   "));
        assertFalse(project.renameScene(scene2, null));
        assertFalse(project.renameScene(scene2, "stage 1"));
        assertEquals("Stage 2", scene2.name);

        assertTrue(project.renameScene(scene2, "Boss Arena"));
        assertEquals("Boss Arena", scene2.name);
        assertEquals("Boss Arena", goal.targetScene);
        assertEquals("Boss Arena", loadBlock.parameters.get(0));
        assertEquals("Boss Arena", prefabLoad.parameters.get(0));

        assertTrue(project.renameScene(scene1, "stage 1"));
        assertEquals("stage 1", scene1.name);
    }

    @Test
    public void objectRenameRejectsDuplicateNameOrId() {
        GameScene scene = new GameScene("scene_1", "Stage 1");
        GameObjectBean player = new GameObjectBean();
        player.id = "player";
        player.name = "Player";
        GameObjectBean enemy = new GameObjectBean();
        enemy.id = "enemy";
        enemy.name = "Enemy";
        scene.objects.add(player);
        scene.objects.add(enemy);

        assertTrue(scene.isObjectNameAvailable("Player", "player"));
        assertFalse(scene.isObjectNameAvailable("player", "enemy"));
        assertFalse(scene.isObjectNameAvailable("enemy", "player"));
        assertFalse(scene.isObjectNameAvailable("  ", "player"));
        assertTrue(scene.isObjectNameAvailable("Hero", "player"));

        scene.objects = null;
        assertTrue(scene.isObjectNameAvailable("Hero", "player"));
    }

    @Test
    public void clonedObjectDoesNotShadowExistingIdsOrNames() {
        GameScene scene = new GameScene("scene_1", "Scene 1");
        GameObjectBean source = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 0, 0, 1);
        source.id = "obj_a";
        source.name = "Hero";
        GameObjectBean other = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 50, 0, 2);
        other.id = "hero_1";
        other.name = "Enemy";
        scene.objects.add(source);
        scene.objects.add(other);

        GameObjectBean clone = scene.cloneObjectWithUniqueIdentity(source, 10f, 10f, false);
        assertNotEquals("hero_1", clone.name.toLowerCase(java.util.Locale.ROOT));
        assertTrue(scene.isObjectNameAvailable(clone.name, clone.id));
        assertNotEquals(other.id, clone.id);
    }

    @Test
    public void sceneNamesCannotShadowSceneIds() {
        GameProject project = new GameProject();
        project.scenes = new ArrayList<>();
        GameScene first = new GameScene("scene_1", "Stage 1");
        GameScene second = new GameScene("scene_2", "Stage 2");
        project.scenes.add(first);
        project.scenes.add(second);

        assertFalse(project.renameScene(second, "scene_1"));
        assertFalse(project.renameScene(second, "Stage 1"));
        assertTrue(project.renameScene(second, "Boss"));
        assertEquals("Boss", second.name);
    }

    @Test
    public void foreverBlockIsTerminal() {
        GameBlockCatalog.BlockDef forever = GameBlockCatalog.findByOpCode("forever");
        assertNotNull(forever);
        assertEquals("f", forever.type);
    }

    @Test
    public void catalogHidesRawExprAndUsesScratchBooleanDefaults() {
        Set<String> emptyHexOps = new HashSet<>(Arrays.asList(
                "if", "ifElse", "waitUntil", "repeatUntil", "opAnd", "opOr", "opNot"));
        Set<String> seenEmptyHexOps = new HashSet<>();

        for (GameBlockCatalog.CategoryDef cat : GameBlockCatalog.getCategories()) {
            for (GameBlockCatalog.BlockDef def : cat.blocks) {
                assertNotEquals("boolTrue", def.opCode);
                assertNotEquals("boolFalse", def.opCode);

                if (def.paramKinds != null) {
                    for (int i = 0; i < def.paramKinds.length; i++) {
                        String kind = def.paramKinds[i];
                        assertNotEquals(
                                "Visible block " + def.opCode + " must not use KIND_EXPR",
                                GameBlockCatalog.KIND_EXPR,
                                kind);
                        if (emptyHexOps.contains(def.opCode)
                                && GameBlockCatalog.KIND_COND.equals(kind)) {
                            assertEquals(
                                    "Hex slot on " + def.opCode + " must default empty",
                                    "",
                                    def.defaultParams[i]);
                            seenEmptyHexOps.add(def.opCode);
                        }
                    }
                }
                if (def.defaultParams != null) {
                    for (String param : def.defaultParams) {
                        assertFalse(
                                "Default param on " + def.opCode + " must not expose {var} syntax",
                                param != null && param.contains("{score}"));
                    }
                }
            }
        }

        assertEquals(emptyHexOps, seenEmptyHexOps);
        assertNotNull(GameBlockCatalog.findByOpCode("boolTrue"));
        assertNotNull(GameBlockCatalog.findByOpCode("boolFalse"));
    }

    @Test
    public void catalogToExpressionHandlesNestedComparisonAndEmptyConditions() {
        GameBlockItem cmp = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opGt"));
        GameBlockItem varBlock = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("getVar"));
        varBlock.parameters.set(0, "coins");
        cmp.setParamBlock(0, varBlock);
        cmp.parameters.set(1, "10");

        GameBlockCatalog.syncNestedExpressions(cmp);
        assertEquals("(coins > 10)", GameBlockCatalog.toExpression(cmp));

        GameBlockItem emptyAnd = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opAnd"));
        assertEquals("(false && false)", GameBlockCatalog.toExpression(emptyAnd));

        GameBlockItem emptyNot = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opNot"));
        assertEquals("!(false)", GameBlockCatalog.toExpression(emptyNot));
    }

    @Test
    public void catalogMathFnMappingAndEqQuotingAndStringReporter() {
        assertTrue(GameBlockCatalog.isReporterBlock(
                GameBlockCatalog.createBlockInstance(GameBlockCatalog.findByOpCode("opJoin"))));
        assertTrue(GameBlockCatalog.isReporterBlock(
                GameBlockCatalog.createBlockInstance(GameBlockCatalog.findByOpCode("getSpriteName"))));
        assertFalse(GameBlockCatalog.isReporterBlock(
                GameBlockCatalog.createBlockInstance(GameBlockCatalog.findByOpCode("moveSteps"))));

        GameBlockItem eqText = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opEq"));
        GameBlockItem getState = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("getVar"));
        getState.parameters.set(0, "state");
        eqText.setParamBlock(0, getState);
        eqText.parameters.set(1, "idle");
        assertEquals("(state == \"idle\")", GameBlockCatalog.toExpression(eqText));

        GameBlockItem eqNum = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opEq"));
        eqNum.setParamBlock(0, getState);
        eqNum.parameters.set(1, "42");
        assertEquals("(state == 42)", GameBlockCatalog.toExpression(eqNum));

        GameBlockItem ceilFn = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opMathFn"));
        ceilFn.parameters.set(0, "ceiling");
        ceilFn.parameters.set(1, "3.2");
        assertEquals("ceil(3.2)", GameBlockCatalog.toExpression(ceilFn));

        GameBlockItem logFn = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opMathFn"));
        logFn.parameters.set(0, "log");
        logFn.parameters.set(1, "100");
        assertEquals("log10(100)", GameBlockCatalog.toExpression(logFn));

        GameBlockItem expFn = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opMathFn"));
        expFn.parameters.set(0, "e ^");
        expFn.parameters.set(1, "2");
        assertEquals("exp(2)", GameBlockCatalog.toExpression(expFn));

        GameBlockItem pow10Fn = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("opMathFn"));
        pow10Fn.parameters.set(0, "10 ^");
        pow10Fn.parameters.set(1, "3");
        assertEquals("pow10(3)", GameBlockCatalog.toExpression(pow10Fn));
    }

    @Test
    public void importedGameUsesDestinationProjectId() throws Exception {
        File projectFile = tempFolder.newFile("game_project.json");
        GameProject source = GameProject.createDefault("601");
        source.scenes.get(0).name = "Shared level";
        assertTrue(GameProjectRepository.saveToFile(projectFile, "601", source));

        GameProject imported = GameProjectRepository.loadOrCreateFromFile(projectFile, "702").project;
        assertEquals("702", imported.scId);
        assertEquals("Shared level", imported.scenes.get(0).name);
    }

    @Test
    public void repositoryAtomicSaveBackupRecoveryAndQuarantine() throws Exception {
        File dir = tempFolder.newFolder("game_repo");
        File projectFile = new File(dir, "game_project.json");

        GameProject p = GameProject.createDefault("601");
        p.scenes.get(0).name = "World Alpha";
        p.globalVariables.put("score", "999");

        // Floating stack must survive JSON serialization (not transient)
        GameScriptNode script = new GameScriptNode();
        script.id = "scr_float";
        ArrayList<GameBlockItem> floating = new ArrayList<>();
        floating.add(GameBlockCatalog.createBlockInstance(GameBlockCatalog.findByOpCode("show")));
        script.floatingStacks.add(floating);
        p.scenes.get(0).scripts.add(script);

        assertTrue(GameProjectRepository.saveToFile(projectFile, "601", p));
        assertTrue(projectFile.exists());
        assertEquals(GameProject.CURRENT_SCHEMA_VERSION, p.schemaVersion);

        // Save a second time so .bak is populated with previous valid JSON
        p.scenes.get(0).name = "World Beta";
        assertTrue(GameProjectRepository.saveToFile(projectFile, "601", p));
        File backupFile = GameProjectRepository.getBackupFile(projectFile);
        assertTrue(backupFile.exists());

        // Normal load returns World Beta with floating stack preserved
        GameProjectRepository.LoadResult normalLoad = GameProjectRepository.loadOrCreateFromFile(projectFile, "601");
        assertFalse(normalLoad.recoveredFromBackup);
        assertEquals("World Beta", normalLoad.project.scenes.get(0).name);
        assertEquals(1, normalLoad.project.scenes.get(0).scripts.get(0).floatingStacks.size());
        assertEquals("show", normalLoad.project.scenes.get(0).scripts.get(0).floatingStacks.get(0).get(0).opCode);

        // Corrupt primary JSON -> must recover from .bak and quarantine corrupt file
        Files.write(projectFile.toPath(), "{corrupt json!!!".getBytes(StandardCharsets.UTF_8));
        GameProjectRepository.LoadResult recovered = GameProjectRepository.loadOrCreateFromFile(projectFile, "601");
        assertTrue(recovered.recoveredFromBackup);
        assertEquals("World Alpha", recovered.project.scenes.get(0).name);

        File[] files = dir.listFiles();
        assertNotNull(files);
        boolean hasQuarantine = false;
        for (File f : files) {
            if (f.getName().contains(".corrupt.")) {
                hasQuarantine = true;
            }
            assertFalse("Atomic saves must not leave temp files behind: " + f.getName(),
                    f.getName().endsWith(".tmp"));
        }
        assertTrue("Corrupt JSON must be quarantined instead of erased", hasQuarantine);
    }

    @Test
    public void cascadeDeletionLayerZIndexAndPrefabLinking() {
        GameProject project = new GameProject();
        GameScene scene1 = new GameScene("scene_1", "Level 1");
        GameScene scene2 = new GameScene("scene_2", "Level 2");
        project.scenes.add(scene1);
        project.scenes.add(scene2);
        project.startSceneId = "scene_2";

        // Layer-scoped Z-index calculation
        GameObjectBean worldObj = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 10, 10, 1);
        worldObj.zIndex = 5;
        GameObjectBean hudObj = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_HUD_TEXT, 10, 10, 2);
        hudObj.zIndex = 120;
        scene1.objects.add(worldObj);
        scene1.objects.add(hudObj);
        assertEquals(5, scene1.computeTopZIndex(false));
        assertEquals(120, scene1.computeTopZIndex(true));

        // Object cascade removal removes scripts targeting that object
        GameScriptNode objScript = new GameScriptNode();
        objScript.targetObjectId = worldObj.id;
        scene1.scripts.add(objScript);
        assertEquals(1, scene1.removeObjectCascade(worldObj.id).size());
        assertEquals(0, scene1.scripts.size());

        // Prefab spawn linking + prefab removal cascade
        GameObjectBean prefab = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 0, 0, 1);
        prefab.tag = "enemy";
        prefab.id = "prefab_slime";
        prefab.name = "Slime";
        project.prefabs.add(prefab);
        GameScriptNode prefabScript = new GameScriptNode();
        prefabScript.targetObjectId = prefab.id;
        project.prefabScripts.add(prefabScript);

        GameObjectBean spawned = scene1.cloneObjectWithUniqueIdentity(prefab, 40f, 40f, true);
        spawned.prefabName = prefab.name;
        scene1.objects.add(spawned);
        assertEquals("prefab_slime", spawned.prefabId);
        assertNotEquals(prefab.id, spawned.id);
        GameScriptNode legacySceneCopy = new GameScriptNode();
        legacySceneCopy.targetObjectId = prefab.id;
        scene1.scripts.add(legacySceneCopy);

        assertTrue(project.removePrefab(prefab.id));
        assertTrue(project.prefabs.isEmpty());
        assertTrue(project.prefabScripts.isEmpty());
        for (GameScriptNode remaining : scene1.scripts) {
            assertNotEquals("Legacy prefab script copies must not survive prefab deletion",
                    prefab.id, remaining.targetObjectId);
        }
        assertEquals("Deleting a prefab must detach placed instances", "", spawned.prefabId);
        assertEquals("Deleting a prefab must clear stale instance labels", "", spawned.prefabName);

        // Replacing a prefab by name keeps instance links when detachInstances is false
        GameObjectBean replacement = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 0, 0, 2);
        replacement.id = "prefab_slime";
        replacement.name = "Slime";
        project.prefabs.add(replacement);
        spawned.prefabId = replacement.id;
        assertTrue(project.removePrefab(replacement.id, false));
        assertEquals("prefab_slime", spawned.prefabId);

        // Scene delete cleanup repairs startSceneId and goal references
        GameObjectBean goal = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_GOAL, 0, 0, 1);
        goal.targetScene = "Level 2";
        scene1.objects.add(goal);

        GameScriptNode sceneLoadScript = new GameScriptNode();
        GameBlockItem byName = new GameBlockItem(null, "loadScene", "go to scene %m.scene", " ", 0, "Level 2");
        GameBlockItem byId = new GameBlockItem(null, "loadSceneWithTransition", "go to scene %m.scene", " ", 0, "scene_2");
        GameBlockItem nested = new GameBlockItem(null, "loadScene", "go to scene %m.scene", " ", 0, "Level 2");
        byId.subStack1.add(nested);
        sceneLoadScript.blocks.add(byName);
        sceneLoadScript.blocks.add(byId);
        scene1.scripts.add(sceneLoadScript);

        project.scenes.remove(scene2);
        project.cleanupDeletedSceneReferences(scene2.id, scene2.name);
        assertEquals("scene_1", project.startSceneId);
        assertEquals("__next__", goal.targetScene);
        assertEquals("__next__", byName.parameters.get(0));
        assertEquals("__next__", byId.parameters.get(0));
        assertEquals("__next__", nested.parameters.get(0));

        // Physics capability filtering for Inspector UX
        assertTrue(GamePropertyPanelView.supportsPhysics(
                GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 0, 0, 1)));
        assertTrue(GamePropertyPanelView.supportsPhysics(
                GameObjectBean.createDefaultForType(GameObjectBean.TYPE_GOAL, 0, 0, 1)));
        assertFalse(GamePropertyPanelView.supportsPhysics(
                GameObjectBean.createDefaultForType(GameObjectBean.TYPE_HUD_BUTTON, 0, 0, 1)));
        assertFalse(GamePropertyPanelView.supportsPhysics(
                GameObjectBean.createDefaultForType(GameObjectBean.TYPE_CAMERA, 0, 0, 1)));
        assertFalse(GamePropertyPanelView.supportsPhysics(
                GameObjectBean.createDefaultForType(GameObjectBean.TYPE_LIGHT_2D, 0, 0, 1)));
        assertFalse(GamePropertyPanelView.supportsPhysics(
                GameObjectBean.createDefaultForType(GameObjectBean.TYPE_PARALLAX_BG, 0, 0, 1)));
        assertFalse(GamePropertyPanelView.supportsPhysics(
                GameObjectBean.createDefaultForType(GameObjectBean.TYPE_PARTICLES, 0, 0, 1)));
        assertFalse(GamePropertyPanelView.supportsPhysics(
                GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPAWNER, 0, 0, 1)));
    }

    @Test
    public void blockBeanConverterPreservesAtLiteralsAndCanonicalSpecs() {
        assertEquals(-1, GameBlockBeanConverter.parseBlockRefId("@player"));
        assertEquals(-1, GameBlockBeanConverter.parseBlockRefId("@"));
        assertEquals(12, GameBlockBeanConverter.parseBlockRefId("@12"));

        GameBlockItem sayBlock = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("sayText"));
        sayBlock.parameters.set(0, "@player");

        GameBlockItem setVarBlock = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("setVar"));
        setVarBlock.parameters.set(0, "handle");
        setVarBlock.parameters.set(1, "@12");

        GameBlockItem getVarBlock = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("getVar"));
        getVarBlock.parameters.set(0, "score");
        GameBlockItem moveBlock = GameBlockCatalog.createBlockInstance(
                GameBlockCatalog.findByOpCode("moveSteps"));
        moveBlock.setParamBlock(0, getVarBlock);

        ArrayList<GameBlockItem> chain = new ArrayList<>();
        chain.add(sayBlock);
        chain.add(setVarBlock);
        chain.add(moveBlock);

        GameBlockBeanConverter.ConversionResult conv = GameBlockBeanConverter.toBlockBeans(null, chain, 10);
        // Safe start ID must be > 12 so "@12" cannot hijack any converted BlockBean ID
        assertTrue("Allocated bean IDs must skip literal @12", conv.rootNextId > 12);

        ArrayList<GameBlockItem> roundTrip = GameBlockBeanConverter.fromBlockBeans(conv.beans, conv.rootNextId);
        assertEquals(3, roundTrip.size());
        assertEquals("@player", roundTrip.get(0).parameters.get(0));
        assertEquals("@12", roundTrip.get(1).parameters.get(1));
        assertNotNull(roundTrip.get(2).getParamBlock(0));
        assertEquals("getVar", roundTrip.get(2).getParamBlock(0).opCode);
        assertEquals("score", roundTrip.get(2).getParamBlock(0).parameters.get(0));
        assertEquals(GameBlockCatalog.findByOpCode("moveSteps").color, roundTrip.get(2).color);
    }

    @Test
    public void ensureInitializedRepairsNullAndDuplicateSceneIdentities() {
        GameProject project = new GameProject();
        project.scenes.add(null);
        GameScene first = new GameScene("dup", "Shared");
        GameScene second = new GameScene("dup", "Shared");
        GameScene third = new GameScene("", "dup_2");
        project.scenes.add(first);
        project.scenes.add(second);
        project.scenes.add(third);
        project.startSceneId = "missing";

        project.ensureInitialized("123");

        assertEquals(3, project.scenes.size());
        Set<String> ids = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (GameScene scene : project.scenes) {
            assertNotNull(scene.id);
            assertFalse(scene.id.trim().isEmpty());
            assertNotNull(scene.name);
            assertFalse(scene.name.trim().isEmpty());
            assertTrue("Duplicate scene id: " + scene.id, ids.add(scene.id.toLowerCase()));
            assertTrue("Duplicate scene name: " + scene.name, names.add(scene.name.toLowerCase()));
        }
        for (GameScene scene : project.scenes) {
            assertFalse("Scene name must not shadow a scene id: " + scene.name,
                    ids.contains(scene.name.toLowerCase()));
        }
        assertNotNull(project.getSceneById(project.startSceneId));
    }

    @Test
    public void ensureInitializedRepairsDuplicateObjectAndPrefabIdentities() {
        GameScene scene = new GameScene("scene_1", "Scene 1");
        GameObjectBean first = new GameObjectBean();
        first.id = "hero";
        first.name = "Hero";
        GameObjectBean second = new GameObjectBean();
        second.id = "hero";
        second.name = "Hero";
        GameObjectBean third = new GameObjectBean();
        third.id = "";
        third.name = "hero";
        scene.objects.add(null);
        scene.objects.add(first);
        scene.objects.add(second);
        scene.objects.add(third);

        GameProject project = new GameProject();
        project.scenes.add(scene);
        GameObjectBean prefabA = new GameObjectBean();
        prefabA.id = "coin";
        prefabA.name = "Coin";
        GameObjectBean prefabB = new GameObjectBean();
        prefabB.id = "coin";
        prefabB.name = "Coin";
        project.prefabs.add(prefabA);
        project.prefabs.add(prefabB);

        project.ensureInitialized("123");

        assertEquals(3, scene.objects.size());
        Set<String> objectIds = new HashSet<>();
        Set<String> objectNames = new HashSet<>();
        for (GameObjectBean obj : scene.objects) {
            assertTrue("Duplicate object id: " + obj.id, objectIds.add(obj.id.toLowerCase()));
            assertTrue("Duplicate object name: " + obj.name, objectNames.add(obj.name.toLowerCase()));
        }
        for (GameObjectBean obj : scene.objects) {
            for (GameObjectBean other : scene.objects) {
                if (other == obj) continue;
                assertFalse("Object name must not shadow another object id: " + obj.name,
                        obj.name.equalsIgnoreCase(other.id));
            }
        }
        assertEquals(2, project.prefabs.size());
        Set<String> prefabIds = new HashSet<>();
        Set<String> prefabNames = new HashSet<>();
        for (GameObjectBean prefab : project.prefabs) {
            assertTrue("Duplicate prefab id: " + prefab.id, prefabIds.add(prefab.id.toLowerCase()));
            assertTrue("Duplicate prefab name: " + prefab.name, prefabNames.add(prefab.name.toLowerCase()));
        }
    }

    @Test
    public void projectCopyIsDeepAndIndependent() {
        GameProject original = GameProject.createDefault("601");
        original.globalVariables.put("score", "10");
        GameScene scene = original.scenes.get(0);
        scene.name = "Level 1";
        GameObjectBean object = new GameObjectBean();
        object.id = "hero";
        object.name = "Hero";
        object.x = 120f;
        scene.objects.add(object);
        GameScriptNode script = new GameScriptNode();
        script.targetObjectId = "hero";
        script.eventType = GameScriptNode.EVENT_UPDATE;
        scene.scripts.add(script);

        GameProject copy = original.copy();

        assertTrue(copy != original);
        assertTrue(copy.scenes != original.scenes);
        assertTrue(copy.globalVariables != original.globalVariables);
        assertNotEquals(scene, copy.scenes.get(0));
        assertEquals("10", copy.globalVariables.get("score"));
        assertEquals(1, copy.scenes.get(0).objects.size());
        assertEquals(1, copy.scenes.get(0).scripts.size());

        copy.globalVariables.put("score", "99");
        copy.scenes.get(0).name = "Changed";
        copy.scenes.get(0).objects.get(0).x = 999f;
        copy.scenes.get(0).scripts.get(0).eventType = GameScriptNode.EVENT_TOUCH;

        assertEquals("10", original.globalVariables.get("score"));
        assertEquals("Level 1", original.scenes.get(0).name);
        assertEquals(120f, original.scenes.get(0).objects.get(0).x, 0.001f);
        assertEquals(GameScriptNode.EVENT_UPDATE, original.scenes.get(0).scripts.get(0).eventType);
    }

    @Test
    public void nonFiniteObjectAndSceneValuesAreSanitized() {
        GameObjectBean object = new GameObjectBean();
        object.x = Float.NaN;
        object.y = Float.POSITIVE_INFINITY;
        object.width = Float.NaN;
        object.alpha = Float.NEGATIVE_INFINITY;
        object.animFps = Float.NaN;
        object.ensureInitialized();
        assertEquals(100f, object.x, 0f);
        assertEquals(100f, object.y, 0f);
        assertEquals(96f, object.width, 0f);
        assertEquals(1f, object.alpha, 0f);
        assertEquals(8f, object.animFps, 0f);

        GameScene scene = new GameScene("scene_1", "Scene 1");
        scene.gravityY = Float.NaN;
        scene.ambientDarkness = Float.POSITIVE_INFINITY;
        scene.ensureInitialized();
        assertEquals(980f, scene.gravityY, 0f);
        assertEquals(0f, scene.ambientDarkness, 0f);
    }

    @Test
    public void extremeProjectAndSceneValuesAreClamped() {
        GameProject project = new GameProject();
        project.virtualWidth = Integer.MAX_VALUE;
        project.virtualHeight = 10;
        project.targetFps = 100000;
        project.ensureInitialized("601");
        assertEquals(8192, project.virtualWidth);
        assertEquals(240, project.virtualHeight);
        assertEquals(120, project.targetFps);

        GameScene scene = new GameScene("scene_1", "Scene 1");
        scene.worldWidth = Integer.MAX_VALUE;
        scene.worldHeight = -5;
        scene.gravityY = 1e30f;
        scene.ensureInitialized();
        assertEquals(20000, scene.worldWidth);
        assertEquals(0, scene.worldHeight);
        assertEquals(10000f, scene.gravityY, 0f);
    }

    @Test
    public void extremeObjectValuesAreClamped() {
        GameObjectBean object = new GameObjectBean();
        object.x = 1e30f;
        object.y = -1e30f;
        object.width = -5f;
        object.height = 1e9f;
        object.scaleX = 1e9f;
        object.gravityScale = -1e9f;
        object.bounce = 1e9f;
        object.friction = -1e9f;
        object.zIndex = Integer.MAX_VALUE;
        object.animFps = 1e9f;
        object.ensureInitialized();
        assertEquals(1_000_000f, object.x, 0f);
        assertEquals(-1_000_000f, object.y, 0f);
        assertEquals(1f, object.width, 0f);
        assertEquals(100_000f, object.height, 0f);
        assertEquals(100f, object.scaleX, 0f);
        assertEquals(-10f, object.gravityScale, 0f);
        assertEquals(1.5f, object.bounce, 0f);
        assertEquals(0f, object.friction, 0f);
        assertEquals(10000, object.zIndex);
        assertEquals(120f, object.animFps, 0f);
    }

    @Test
    public void nextTopZIndexIsCappedAtModelLimit() {
        GameScene scene = new GameScene("scene_1", "Scene 1");
        GameObjectBean top = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 0, 0, 1);
        top.id = "obj_top";
        top.zIndex = 10000;
        scene.objects.add(top);

        GameObjectBean hudTop = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_HUD_BUTTON, 0, 0, 1);
        hudTop.id = "obj_hud_top";
        hudTop.isHud = true;
        hudTop.zIndex = 10000;
        scene.objects.add(hudTop);

        assertEquals(10000, scene.nextTopZIndex(false));
        assertEquals(10000, scene.nextTopZIndex(true));

        GameObjectBean copy = scene.cloneObjectWithUniqueIdentity(top, 10f, 10f, false);
        assertEquals(10000, copy.zIndex);
    }

    @Test
    public void nextTopZIndexIsOverflowSafeForUnclampedMaximum() {
        GameScene scene = new GameScene("scene_1", "Scene 1");
        GameObjectBean top = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 0, 0, 1);
        top.id = "obj_top";
        top.zIndex = Integer.MAX_VALUE;
        scene.objects.add(top);

        assertEquals(10000, scene.nextTopZIndex(false));
        assertEquals(10000, GameObjectBean.clampZIndex(Long.MAX_VALUE));
        assertEquals(-10000, GameObjectBean.clampZIndex(Long.MIN_VALUE));
    }

    @Test
    public void editorLayerButtonsUseOverflowSafeClamp() throws Exception {
        File dialogFile = new File("src/main/java/pro/sketchware/activities/game/ui/GameHierarchyDialog.java");
        if (!dialogFile.isFile()) {
            dialogFile = new File("../app/src/main/java/pro/sketchware/activities/game/ui/GameHierarchyDialog.java");
        }
        assertTrue("GameHierarchyDialog.java must be readable", dialogFile.isFile());
        String dialog = new String(Files.readAllBytes(dialogFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(dialog.contains("GameObjectBean.clampZIndex((long) obj.zIndex + 1L)"));
        assertTrue(dialog.contains("GameObjectBean.clampZIndex((long) obj.zIndex - 1L)"));

        File panelFile = new File("src/main/java/pro/sketchware/activities/game/ui/GamePropertyPanelView.java");
        if (!panelFile.isFile()) {
            panelFile = new File("../app/src/main/java/pro/sketchware/activities/game/ui/GamePropertyPanelView.java");
        }
        assertTrue("GamePropertyPanelView.java must be readable", panelFile.isFile());
        String panel = new String(Files.readAllBytes(panelFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(panel.contains("int next = scene.nextTopZIndex(forHud);"));
        assertTrue(panel.contains("if (next == selected.zIndex) {"));
    }

    @Test
    public void cloneOffsetsStayInsideModelBounds() {
        GameScene scene = new GameScene("scene_1", "Scene 1");
        GameObjectBean source = GameObjectBean.createDefaultForType(GameObjectBean.TYPE_SPRITE, 0, 0, 1);
        source.id = "obj_edge";
        source.x = 1_000_000f;
        source.y = -1_000_000f;
        source.ensureInitialized();
        scene.objects.add(source);

        GameObjectBean copy = scene.cloneObjectWithUniqueIdentity(source, 24f, -24f, false);
        assertEquals(1_000_000f, copy.x, 0f);
        assertEquals(-1_000_000f, copy.y, 0f);
    }

    @Test
    public void resetInputDiscardsQueuedTouchEvents() throws Exception {
        File runtimeFile = new File("src/main/java/pro/sketchware/activities/game/runtime/GameRuntimeView.java");
        if (!runtimeFile.isFile()) {
            runtimeFile = new File("../app/src/main/java/pro/sketchware/activities/game/runtime/GameRuntimeView.java");
        }
        assertTrue("GameRuntimeView.java must be readable", runtimeFile.isFile());
        String runtime = new String(Files.readAllBytes(runtimeFile.toPath()), StandardCharsets.UTF_8);
        int runtimeStart = runtime.indexOf("private void resetInputStateLocked()");
        int runtimeEnd = runtime.indexOf("private void rebuildPressedButtons", runtimeStart);
        assertTrue(runtimeStart >= 0 && runtimeEnd > runtimeStart);
        assertTrue(runtime.substring(runtimeStart, runtimeEnd).contains("pendingEvents.clear();"));

        String apk = GameApkSourceGenerator.buildMainActivitySource("com.example.gameparity", true);
        int apkStart = apk.indexOf("private void resetInputState()");
        int apkEnd = apk.indexOf("private void rebuildPressedButtons", apkStart);
        assertTrue(apkStart >= 0 && apkEnd > apkStart);
        assertTrue(apk.substring(apkStart, apkEnd).contains("pendingEvents.clear();"));
    }

    @Test
    public void touchEventsAreRejectedAfterReleaseInBothRuntimes() throws Exception {
        File runtimeFile = new File("src/main/java/pro/sketchware/activities/game/runtime/GameRuntimeView.java");
        if (!runtimeFile.isFile()) {
            runtimeFile = new File("../app/src/main/java/pro/sketchware/activities/game/runtime/GameRuntimeView.java");
        }
        assertTrue("GameRuntimeView.java must be readable", runtimeFile.isFile());
        String runtime = new String(Files.readAllBytes(runtimeFile.toPath()), StandardCharsets.UTF_8);
        String apk = GameApkSourceGenerator.buildMainActivitySource("com.example.gameparity", true);

        String runtimeTouch = runtime.substring(
                runtime.indexOf("public boolean onTouchEvent"),
                runtime.indexOf("private float screenToVirtualX"));
        String apkTouch = apk.substring(
                apk.indexOf("public boolean onTouchEvent"),
                apk.indexOf("private void handlePointerDown"));

        assertTrue("runtime must re-check released under the state lock",
                countOccurrences(runtimeTouch, "if (released)") >= 2);
        assertTrue("generated runtime must re-check released under the state lock",
                countOccurrences(apkTouch, "if (released)") >= 2);
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int from = 0;
        while ((from = text.indexOf(needle, from)) >= 0) {
            count++;
            from += needle.length();
        }
        return count;
    }

    @Test
    public void previewExecutesEveryActionSupportedByGeneratedApk() throws Exception {
        File runtimeFile = new File("src/main/java/pro/sketchware/activities/game/runtime/GameRuntimeView.java");
        if (!runtimeFile.isFile()) {
            runtimeFile = new File("../app/src/main/java/pro/sketchware/activities/game/runtime/GameRuntimeView.java");
        }
        assertTrue("GameRuntimeView.java must be readable", runtimeFile.isFile());
        String runtime = new String(Files.readAllBytes(runtimeFile.toPath()), StandardCharsets.UTF_8);
        String apk = GameApkSourceGenerator.buildMainActivitySource("com.example.gameparity", true);

        Set<String> previewOps = new HashSet<>();
        Matcher previewMatcher = Pattern.compile("case \"([^\"]+)\"")
                .matcher(methodBody(runtime, "private boolean executeBlock("));
        while (previewMatcher.find()) {
            previewOps.add(previewMatcher.group(1));
        }

        Set<String> packagedOps = new HashSet<>();
        Matcher packagedMatcher = Pattern.compile("\"([^\"]+)\"\\.equals\\(op\\)")
                .matcher(methodBody(apk, "private boolean executeBlock("));
        while (packagedMatcher.find()) {
            packagedOps.add(packagedMatcher.group(1));
        }

        packagedOps.removeAll(previewOps);
        assertTrue("Preview runtime ignores actions shipped in the APK: " + packagedOps,
                packagedOps.isEmpty());
    }

    private static String methodBody(String text, String marker) {
        int start = text.indexOf(marker);
        assertTrue("Method not found: " + marker, start >= 0);
        int open = text.indexOf('{', start);
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return text.substring(start, i + 1);
                }
            }
        }
        throw new IllegalStateException("Unbalanced method: " + marker);
    }

    @Test
    public void runtimeAndApkZIndexBlocksShareAliasesAndOverflowSafeBounds() throws Exception {
        File runtimeFile = new File("src/main/java/pro/sketchware/activities/game/runtime/GameRuntimeView.java");
        if (!runtimeFile.isFile()) {
            runtimeFile = new File("../app/src/main/java/pro/sketchware/activities/game/runtime/GameRuntimeView.java");
        }
        assertTrue("GameRuntimeView.java must be readable", runtimeFile.isFile());
        String runtime = new String(Files.readAllBytes(runtimeFile.toPath()), StandardCharsets.UTF_8);
        String apk = GameApkSourceGenerator.buildMainActivitySource("com.example.gameparity", true);

        for (String source : Arrays.asList(runtime, apk)) {
            assertTrue(source.contains("\"frente\""));
            assertTrue(source.contains("\"tras\""));
            assertTrue(source.contains("(long) maxZ + 1L"));
            assertTrue(source.contains("(long) minZ - 1L"));
            assertTrue(source.contains("(long) self.bean.zIndex + delta"));
            assertTrue(source.contains("dir.contains(\"back\") || dir.contains(\"tras\")"));
        }
    }

    @Test
    public void generatedApkMainActivityCompilesCleanlyWithJavac() throws Exception {
        String source = GameApkSourceGenerator.buildMainActivitySource("com.example.gameparity", true);
        assertTrue(source.contains("spawned.isClone = true;"));
        assertTrue(source.contains("targetObj.matchKey()"));
        assertTrue(source.contains("lastCheckpointId"));
        assertTrue(source.contains("waitingFibers"));
        assertTrue(source.contains("resolveCircleSolidContact"));
        assertTrue(source.contains("coyoteTimer"));
        assertTrue(source.contains("dstOutXfermode"));
        assertTrue(source.contains("isKnownBuiltInIdentifier"));
        assertTrue(source.contains("worldTouchPointerIds"));
        assertFalse(source.contains("worldTouchPointerId ="));
        assertTrue(source.contains("bounded((float) obj.optDouble(\"x\""));
        assertTrue(source.contains("bounded((float) obj.optDouble(\"gravityY\""));
        assertTrue(source.contains("Math.min(8192, obj.optInt(\"virtualWidth\""));
        assertTrue(source.contains("private void resetInputState()"));
        assertTrue(source.split("resetInputState\\(\\);", -1).length - 1 >= 2);

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull("JDK JavaCompiler must be available in test environment", compiler);

        File outDir = tempFolder.newFolder("apk_javac_out");
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            JavaFileObject srcObj = new SimpleJavaFileObject(
                    URI.create("string:///com/example/gameparity/MainActivity.java"),
                    JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return source;
                }
            };
            String classpath = System.getProperty("java.class.path", "");
            JavaCompiler.CompilationTask task = compiler.getTask(
                    new StringWriter(),
                    fileManager,
                    diagnostics,
                    Arrays.asList("-classpath", classpath, "-d", outDir.getAbsolutePath()),
                    null,
                    Collections.singletonList(srcObj));
            boolean ok = Boolean.TRUE.equals(task.call());
            if (!ok) {
                StringBuilder errors = new StringBuilder("Generated MainActivity.java failed javac:\n");
                for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
                    if (d.getKind() == Diagnostic.Kind.ERROR) {
                        errors.append("Line ").append(d.getLineNumber())
                                .append(": ").append(d.getMessage(null)).append('\n');
                    }
                }
                assertTrue(errors.toString(), false);
            }
        }
    }
}
