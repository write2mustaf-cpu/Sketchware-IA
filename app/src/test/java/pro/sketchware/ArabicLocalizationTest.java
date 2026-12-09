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
    private static final List<String> LOCALES = List.of(
            "values-ar", "values-hi", "values-tr", "values-zh-rCN", "values-ru", "values-pt-rBR");
    private static final Pattern STRING = Pattern.compile(
            "<string\\s+name=\"([^\"]+)\"([^>]*?)(?:/>|>(.*?)</string>)", Pattern.DOTALL);
    private static final Pattern PLACEHOLDER = Pattern.compile(
            "%(\\d+\\$)?[-#+ 0,(]*\\d*(\\.\\d+)?[a-zA-Z%]");
    private static final Pattern PLURAL = Pattern.compile(
            "<plurals\\s+name=\"([^\"]+)\"[^>]*>(.*?)</plurals>", Pattern.DOTALL);
    private static final Pattern PLURAL_ITEM = Pattern.compile(
            "<item\\s+quantity=\"([^\"]+)\"[^>]*>(.*?)</item>", Pattern.DOTALL);

    @Test
    public void everySupportedLocaleHasAllBaseStrings() throws Exception {
        for (String locale : LOCALES) {
            for (String file : FILES) {
                Map<String, Item> base = parse(Path.of("src/main/res/values", file));
                Map<String, Item> translated = parse(Path.of("src/main/res", locale, file));
                for (Map.Entry<String, Item> entry : base.entrySet()) {
                    Item source = entry.getValue();
                    if (source.attributes.contains("translatable=\"false\"")) continue;
                    assertTrue(locale + "/" + file + " is missing " + entry.getKey(),
                            translated.containsKey(entry.getKey()));
                    if (source.body.isEmpty()) continue;
                    assertTrue(locale + "/" + file + " has empty " + entry.getKey(),
                            !translated.get(entry.getKey()).body.trim().isEmpty());
                }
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
    public void everyBasePluralHasArabicCategoriesAndPlaceholders() throws Exception {
        for (String file : FILES) {
            Map<String, Map<String, String>> base = parsePlurals(Path.of("src/main/res/values", file));
            Map<String, Map<String, String>> arabic = parsePlurals(Path.of("src/main/res/values-ar", file));
            for (Map.Entry<String, Map<String, String>> entry : base.entrySet()) {
                Map<String, String> translated = arabic.get(entry.getKey());
                assertTrue(file + " is missing Arabic plural " + entry.getKey(), translated != null);
                assertTrue(file + "/" + entry.getKey() + " lacks one/other",
                        translated.containsKey("one") && translated.containsKey("other"));
                for (Map.Entry<String, String> quantity : entry.getValue().entrySet()) {
                    String value = translated.get(quantity.getKey());
                    assertTrue(file + "/" + entry.getKey() + " lacks " + quantity.getKey(), value != null);
                    if (List.of("zero", "one", "two").contains(quantity.getKey())) {
                        // Arabic zero/one/two forms often omit the count; they must not add unknown placeholders.
                        assertTrue(file + "/" + entry.getKey() + "/" + quantity.getKey() + " has extra placeholders",
                                placeholders(quantity.getValue()).containsAll(placeholders(value)));
                    } else {
                        assertEquals(file + "/" + entry.getKey() + "/" + quantity.getKey() + " placeholders differ",
                                placeholders(quantity.getValue()), placeholders(value));
                    }
                }
            }
        }
    }

    @Test
    public void translatedPlaceholdersMatchTheBaseString() throws Exception {
        for (String locale : LOCALES) {
            for (String file : FILES) {
                Map<String, Item> base = parse(Path.of("src/main/res/values", file));
                Map<String, Item> translated = parse(Path.of("src/main/res", locale, file));
                for (Map.Entry<String, Item> entry : base.entrySet()) {
                    Item source = entry.getValue();
                    if (source.attributes.contains("translatable=\"false\"")) continue;
                    if (source.attributes.contains("formatted=\"false\"") || source.body.isEmpty()) continue;
                    Item localized = translated.get(entry.getKey());
                    if (localized == null) continue;
                    assertEquals(locale + "/" + file + "/" + entry.getKey() + " placeholders differ",
                            placeholders(source.body), placeholders(localized.body));
                }
            }
        }
    }

    @Test
    public void everyBasePluralExistsInEverySupportedLocale() throws Exception {
        for (String locale : LOCALES) {
            for (String file : FILES) {
                Map<String, Map<String, String>> base = parsePlurals(Path.of("src/main/res/values", file));
                Map<String, Map<String, String>> translated = parsePlurals(Path.of("src/main/res", locale, file));
                for (Map.Entry<String, Map<String, String>> entry : base.entrySet()) {
                    Map<String, String> localized = translated.get(entry.getKey());
                    assertTrue(locale + "/" + file + " is missing plural " + entry.getKey(), localized != null);
                    assertTrue(locale + "/" + file + "/" + entry.getKey() + " lacks other",
                            localized.containsKey("other"));
                    for (Map.Entry<String, String> quantity : localized.entrySet()) {
                        String baseValue = entry.getValue().get(quantity.getKey());
                        if (baseValue == null) continue;
                        if (List.of("zero", "one", "two").contains(quantity.getKey())) {
                            assertTrue(locale + "/" + file + "/" + entry.getKey() + "/" + quantity.getKey()
                                            + " has extra placeholders",
                                    placeholders(baseValue).containsAll(placeholders(quantity.getValue())));
                        } else {
                            assertEquals(locale + "/" + file + "/" + entry.getKey() + "/" + quantity.getKey()
                                            + " placeholders differ",
                                    placeholders(baseValue), placeholders(quantity.getValue()));
                        }
                    }
                }
            }
        }
    }

    private static Map<String, Map<String, String>> parsePlurals(Path path) throws Exception {
        String xml = Files.readString(path);
        Map<String, Map<String, String>> result = new LinkedHashMap<>();
        Matcher matcher = PLURAL.matcher(xml);
        while (matcher.find()) {
            Map<String, String> items = new LinkedHashMap<>();
            Matcher item = PLURAL_ITEM.matcher(matcher.group(2));
            while (item.find()) {
                items.put(item.group(1), item.group(2));
            }
            result.put(matcher.group(1), items);
        }
        return result;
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
