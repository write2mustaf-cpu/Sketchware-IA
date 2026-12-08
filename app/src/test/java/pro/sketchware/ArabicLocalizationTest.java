package pro.sketchware;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Arabic is the primary product language, so every translatable base string must exist there. */
public class ArabicLocalizationTest {

    private static final List<String> FILES = List.of(
            "strings.xml", "gemini_settings.xml", "strings_lottie.xml");
    private static final Pattern STRING = Pattern.compile(
            "<string\\s+name=\"([^\"]+)\"([^>]*?)(?:/>|>(.*?)</string>)", Pattern.DOTALL);
    private static final Pattern PLACEHOLDER = Pattern.compile(
            "%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[a-zA-Z%]");

    @Test
    public void everyTranslatableStringHasArabicText() throws Exception {
        for (String file : FILES) {
            Map<String, Item> base = parse(Path.of("src/main/res/values", file));
            Map<String, Item> arabic = parse(Path.of("src/main/res/values-ar", file));
            for (Map.Entry<String, Item> entry : base.entrySet()) {
                Item source = entry.getValue();
                if (source.attributes.contains("translatable=\"false\"")) continue;
                assertTrue(file + " is missing Arabic for " + entry.getKey(),
                        arabic.containsKey(entry.getKey()));
                if (source.body.isEmpty()) continue;
                assertTrue(file + " has empty Arabic for " + entry.getKey(),
                        !arabic.get(entry.getKey()).body.trim().isEmpty());
            }
        }
    }

    @Test
    public void importCountUsesAllArabicPluralCategories() throws Exception {
        String xml = Files.readString(Path.of("src/main/res/values-ar/strings.xml"));
        Matcher block = Pattern.compile(
                "<plurals\\s+name=\"common_word_import_count\"[^>]*>(.*?)</plurals>",
                Pattern.DOTALL).matcher(xml);
        assertTrue("missing Arabic import-count plural", block.find());
        for (String quantity : List.of("zero", "one", "two", "few", "many", "other")) {
            assertTrue("missing Arabic plural category " + quantity,
                    block.group(1).contains("quantity=\"" + quantity + "\""));
        }
    }

    @Test
    public void arabicPlaceholdersMatchTheBaseString() throws Exception {
        for (String file : FILES) {
            Map<String, Item> base = parse(Path.of("src/main/res/values", file));
            Map<String, Item> arabic = parse(Path.of("src/main/res/values-ar", file));
            for (Map.Entry<String, Item> entry : base.entrySet()) {
                Item source = entry.getValue();
                if (source.attributes.contains("translatable=\"false\"")) continue;
                if (source.attributes.contains("formatted=\"false\"") || source.body.isEmpty()) continue;
                Item translated = arabic.get(entry.getKey());
                if (translated == null) continue;
                assertEquals(file + "/" + entry.getKey() + " placeholders differ",
                        placeholders(source.body), placeholders(translated.body));
            }
        }
    }

    private static Map<String, Item> parse(Path path) throws Exception {
        String xml = Files.readString(path);
        Map<String, Item> result = new LinkedHashMap<>();
        Matcher matcher = STRING.matcher(xml);
        while (matcher.find()) {
            result.put(matcher.group(1), new Item(matcher.group(2),
                    matcher.group(3) == null ? "" : matcher.group(3)));
        }
        return result;
    }

    private static final class Item {
        final String attributes;
        final String body;

        Item(String attributes, String body) {
            this.attributes = attributes;
            this.body = body;
        }
    }

    private static List<String> placeholders(String value) {
        List<String> result = new ArrayList<>();
        Matcher matcher = PLACEHOLDER.matcher(value);
        while (matcher.find()) {
            if (!matcher.group().equals("%%")) result.add(matcher.group());
        }
        result.sort(String::compareTo);
        return result;
    }
}
