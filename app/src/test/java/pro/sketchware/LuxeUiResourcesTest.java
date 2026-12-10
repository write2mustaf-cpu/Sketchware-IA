package pro.sketchware;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Guards the shared Luxe design tokens and state strings across all locales. */
public class LuxeUiResourcesTest {

    private static final List<String> LOCALES = List.of(
            "values", "values-ar", "values-hi", "values-pt-rBR",
            "values-ru", "values-tr", "values-zh-rCN");

    @Test
    public void gradientBorderUsesTheRequestedPalette() throws Exception {
        String colors = Files.readString(Path.of("src/main/res/values/colors.xml"));
        assertTrue(colors.contains("#C4B5FD"));
        assertTrue(colors.contains("#6D5DF6"));
        String primary = Files.readString(Path.of("src/main/res/drawable/bg_btn_primary.xml"));
        assertTrue(primary.contains("@color/luxe_border_start"));
        assertTrue(primary.contains("@color/luxe_border_end"));
        assertTrue(primary.contains("2dp"));
    }

    @Test
    public void buttonStylesCarryPillSizingAndTypography() throws Exception {
        String styles = Files.readString(Path.of("src/main/res/values/button_styles.xml"));
        assertTrue(styles.contains("<item name=\"android:minHeight\">@dimen/luxe_button_touch_height</item>"));
        assertTrue(styles.contains("<item name=\"android:textSize\">@dimen/luxe_button_text_size</item>"));
        assertTrue(styles.contains("<item name=\"android:minHeight\">@dimen/luxe_fab_size</item>"));
        assertTrue(styles.contains("<item name=\"backgroundTint\">@color/luxe_accent_end</item>"));
        assertTrue(styles.contains("<item name=\"backgroundTint\">@color/luxe_accent_soft</item>"));
        assertTrue(styles.contains("@color/luxe_danger_end"));
        assertTrue(styles.contains("@color/luxe_success_end"));
        assertFalse(styles.contains("android:background\">@drawable/bg_btn_primary"));
        assertFalse(styles.contains("android:background\">@drawable/bg_btn_secondary"));
    }

    @Test
    public void everyButtonShapeVariantExists() {
        for (String base : List.of(
                "bg_btn_primary", "bg_btn_secondary", "bg_btn_danger",
                "bg_btn_success", "bg_btn_fab")) {
            for (String shape : List.of("rounded", "soft", "square")) {
                assertTrue(base + "_" + shape + " is missing",
                        Files.exists(Path.of("src/main/res/drawable", base + "_" + shape + ".xml")));
            }
        }
    }

    @Test
    public void emptyAndErrorStatesExistInEveryLocale() throws Exception {
        for (String locale : LOCALES) {
            String strings = Files.readString(Path.of("src/main/res", locale, "strings.xml"));
            for (String key : List.of(
                    "myprojects_empty_title", "myprojects_empty_description",
                    "myprojects_empty_action", "myprojects_error_title",
                    "myprojects_error_description", "myprojects_error_retry")) {
                assertTrue(locale + " is missing " + key, strings.contains("name=\"" + key + "\""));
            }
        }
    }
}
