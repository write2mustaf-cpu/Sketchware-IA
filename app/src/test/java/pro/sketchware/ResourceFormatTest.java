package pro.sketchware;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Guards user-visible resources against format crashes and accidental corruption. */
public class ResourceFormatTest {

    private static final List<String> LOCALES = List.of(
            "values", "values-ar", "values-hi", "values-pt-rBR",
            "values-ru", "values-tr", "values-zh-rCN");

    @Test
    public void importCountUsesIntegerPlaceholderInEveryLocale() throws Exception {
        for (String locale : LOCALES) {
            String block = pluralBlock(locale, "common_word_import_count");
            assertTrue(locale + " must use %d for the item count", block.contains("%d"));
            assertFalse(locale + " must not use %s for the item count", block.contains("%s"));
        }
    }

    @Test
    public void literalPercentStringsAreMarkedAsUnformatted() throws Exception {
        for (String locale : LOCALES) {
            for (String name : List.of(
                    "helper_m_name_without_percent", "game_light_day", "game_light_dusk", "game_light_night")) {
                String attributes = stringAttributes(locale, name);
                assertTrue(locale + "/" + name + " must be formatted=\"false\"",
                        attributes.contains("formatted=\"false\""));
            }
        }
    }

    @Test
    public void outlineDrawableContainsOnlyValidShapeMarkup() throws Exception {
        String drawable = Files.readString(
                Path.of("src/main/res/drawable/bg_outline_green.xml"));
        assertTrue("drawable must stay small and free of escaped garbage",
                drawable.length() < 500);
        assertFalse("drawable contains stray backslash runs", drawable.contains("\\\\"));
        assertTrue(drawable.contains("<stroke"));
    }

    private static String stringAttributes(String locale, String name) throws Exception {
        String xml = readStrings(locale);
        Matcher matcher = Pattern.compile(
                "<string\\s+name=\"" + Pattern.quote(name) + "\"([^>]*)>").matcher(xml);
        assertTrue(locale + " is missing " + name, matcher.find());
        return matcher.group(1);
    }

    private static String stringBody(String locale, String name) throws Exception {
        String xml = readStrings(locale);
        Matcher matcher = Pattern.compile(
                "<string\\s+name=\"" + Pattern.quote(name) + "\"[^>]*>(.*?)</string>",
                Pattern.DOTALL).matcher(xml);
        assertTrue(locale + " is missing " + name, matcher.find());
        return matcher.group(1);
    }

    private static String pluralBlock(String locale, String name) throws Exception {
        String xml = readStrings(locale);
        Matcher matcher = Pattern.compile(
                "<plurals\\s+name=\"" + Pattern.quote(name) + "\"[^>]*>(.*?)</plurals>",
                Pattern.DOTALL).matcher(xml);
        assertTrue(locale + " is missing plural " + name, matcher.find());
        return matcher.group(1);
    }

    private static String readStrings(String locale) throws Exception {
        return Files.readString(Path.of("src/main/res", locale, "strings.xml"));
    }
}
