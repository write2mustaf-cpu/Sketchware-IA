package pro.sketchware.activities.game.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.Set;

public class GameProjectRepositoryAssetTest {

    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void listsNestedMediaNamesRecursively() throws Exception {
        File assets = temporaryFolder.newFolder("assets");
        File sprites = new File(assets, "sprites");
        assertTrue(sprites.mkdirs());
        Files.write(new File(sprites, "hero.png").toPath(), new byte[]{1});
        Files.write(new File(sprites, "jump.mp3").toPath(), new byte[]{2});

        Set<String> images = new LinkedHashSet<>();
        GameProjectRepository.collectAssetNamesRecursive(
                assets, "", images, GameProjectRepository.AssetKind.IMAGE);
        assertEquals(1, images.size());
        assertTrue(images.contains("sprites/hero"));

        Set<String> sounds = new LinkedHashSet<>();
        GameProjectRepository.collectAssetNamesRecursive(
                assets, "", sounds, GameProjectRepository.AssetKind.SOUND);
        assertEquals(1, sounds.size());
        assertTrue(sounds.contains("sprites/jump"));
    }

    @Test
    public void resolvesNestedPathWithOrWithoutExtension() throws Exception {
        File assets = temporaryFolder.newFolder("assets");
        File sprites = new File(assets, "sprites");
        assertTrue(sprites.mkdirs());
        File hero = new File(sprites, "hero.png");
        Files.write(hero.toPath(), new byte[]{1});

        File byPath = GameProjectRepository.findAssetFileRecursive(
                assets, "sprites/hero", GameProjectRepository.AssetKind.IMAGE);
        assertNotNull(byPath);
        assertEquals(hero.getCanonicalPath(), byPath.getCanonicalPath());

        File byFullName = GameProjectRepository.findAssetFileRecursive(
                assets, "sprites/hero.png", GameProjectRepository.AssetKind.IMAGE);
        assertNotNull(byFullName);
        assertEquals(hero.getCanonicalPath(), byFullName.getCanonicalPath());
    }

    @Test
    public void resolvesUniqueBasenameAndIgnoresWrongKind() throws Exception {
        File assets = temporaryFolder.newFolder("assets");
        File sprites = new File(assets, "sprites");
        assertTrue(sprites.mkdirs());
        File hero = new File(sprites, "hero.png");
        Files.write(hero.toPath(), new byte[]{1});
        Files.write(new File(sprites, "theme.mp3").toPath(), new byte[]{2});

        assertNotNull(GameProjectRepository.findAssetFileRecursive(
                assets, "hero", GameProjectRepository.AssetKind.IMAGE));
        assertNull(GameProjectRepository.findAssetFileRecursive(
                assets, "hero", GameProjectRepository.AssetKind.SOUND));
        assertNull(GameProjectRepository.findAssetFileRecursive(
                assets, "theme", GameProjectRepository.AssetKind.IMAGE));
        assertNull(GameProjectRepository.findAssetFileRecursive(
                assets, "missing", GameProjectRepository.AssetKind.IMAGE));
    }

    @Test
    public void resolvesUniqueBasenameInsideNestedFolders() throws Exception {
        File assets = temporaryFolder.newFolder("assets");
        File sprites = new File(assets, "art/sprites");
        assertTrue(sprites.mkdirs());
        File hero = new File(sprites, "hero.9.png");
        Files.write(hero.toPath(), new byte[]{1});

        File found = GameProjectRepository.findAssetFileRecursive(
                assets, "hero", GameProjectRepository.AssetKind.IMAGE);
        assertNotNull(found);
        assertEquals(hero.getCanonicalPath(), found.getCanonicalPath());
    }

    @Test
    public void ignoresHiddenEntries() throws Exception {
        File assets = temporaryFolder.newFolder("assets");
        Files.write(new File(assets, ".hidden.png").toPath(), new byte[]{1});
        Files.write(new File(assets, "visible.png").toPath(), new byte[]{2});

        Set<String> images = new LinkedHashSet<>();
        GameProjectRepository.collectAssetNamesRecursive(
                assets, "", images, GameProjectRepository.AssetKind.IMAGE);
        assertEquals(1, images.size());
        assertTrue(images.contains("visible"));
    }

    @Test
    public void rejectsResourceNameEscapingAssetDirectory() throws Exception {
        File assets = temporaryFolder.newFolder("assets");
        File outside = new File(temporaryFolder.getRoot(), "outside.png");
        Files.write(outside.toPath(), new byte[]{1});
        File inside = new File(assets, "inside.png");
        Files.write(inside.toPath(), new byte[]{2});

        assertNull(GameProjectRepository.findResourceFileInDir(assets, "../outside.png"));
        assertNull(GameProjectRepository.findResourceFileInDir(assets, "../outside"));
        assertNotNull(GameProjectRepository.findResourceFileInDir(assets, "inside.png"));
    }

    @Test
    public void boundsAssetTraversalDepth() throws Exception {
        File assets = temporaryFolder.newFolder("assets");
        File current = assets;
        for (int i = 0; i < 70; i++) {
            current = new File(current, "d" + i);
            assertTrue(current.mkdirs());
        }
        Files.write(new File(current, "deep.png").toPath(), new byte[]{1});

        Set<String> images = new LinkedHashSet<>();
        GameProjectRepository.collectAssetNamesRecursive(
                assets, "", images, GameProjectRepository.AssetKind.IMAGE);
        assertTrue(images.isEmpty());
        assertNull(GameProjectRepository.findAssetFileRecursive(
                assets, "deep", GameProjectRepository.AssetKind.IMAGE));
    }
}
