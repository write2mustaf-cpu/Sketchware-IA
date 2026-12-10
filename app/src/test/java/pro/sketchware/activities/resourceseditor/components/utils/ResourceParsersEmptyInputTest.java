package pro.sketchware.activities.resourceseditor.components.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;

public class ResourceParsersEmptyInputTest {
    @Test
    public void stringsParserHandlesNullAndEmpty() {
        StringsEditorManager manager = new StringsEditorManager();
        ArrayList<HashMap<String, Object>> list = new ArrayList<>();

        manager.convertXmlStringsToListMap(null, list);
        assertTrue(list.isEmpty());
        assertFalse(manager.isDataLoadingFailed);

        manager.convertXmlStringsToListMap("  ", list);
        assertTrue(list.isEmpty());
        assertFalse(manager.isDataLoadingFailed);
    }

    @Test
    public void arraysParserHandlesNullAndEmpty() {
        ArraysEditorManager manager = new ArraysEditorManager();
        assertTrue(manager.parseArraysFile(null).isEmpty());
        assertFalse(manager.isDataLoadingFailed);
        assertTrue(manager.parseArraysFile("  ").isEmpty());
        assertFalse(manager.isDataLoadingFailed);
    }

    @Test
    public void stylesParserHandlesNullAndEmpty() {
        StylesEditorManager manager = new StylesEditorManager();
        assertTrue(manager.parseStylesFile(null).isEmpty());
        assertFalse(manager.isDataLoadingFailed);
        assertTrue(manager.parseStylesFile("  ").isEmpty());
        assertFalse(manager.isDataLoadingFailed);
    }
}
