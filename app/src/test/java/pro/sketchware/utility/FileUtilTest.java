package pro.sketchware.utility;

import static org.junit.Assert.assertEquals;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class FileUtilTest {
    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void missingFileReturnsEmptyString() {
        String path = new File(folder.getRoot(), "values-night/colors.xml").getAbsolutePath();
        assertEquals("", FileUtil.readFileIfExist(path));
    }

    @Test
    public void nullPathReturnsEmptyString() {
        assertEquals("", FileUtil.readFileIfExist(null));
    }

    @Test
    public void directoryReturnsEmptyString() throws Exception {
        assertEquals("", FileUtil.readFileIfExist(folder.newFolder("values-night").getAbsolutePath()));
    }

    @Test
    public void existingFileIsRead() throws Exception {
        File file = folder.newFile("colors.xml");
        Files.writeString(file.toPath(), "<resources/>", StandardCharsets.UTF_8);
        assertEquals("<resources/>", FileUtil.readFileIfExist(file.getAbsolutePath()));
    }
}
