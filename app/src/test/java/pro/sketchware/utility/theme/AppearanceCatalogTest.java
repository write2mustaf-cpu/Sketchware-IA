package pro.sketchware.utility.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AppearanceCatalogTest {

    @Test
    public void everyThemeHasLabelDescriptionAndOverlay() {
        assertEquals(16, ThemeManager.THEMES.length);
        for (int theme : ThemeManager.THEMES) {
            assertEquals(theme, ThemeManager.normalize(theme));
            assertNotEquals(0, ThemeManager.labelFor(theme));
            assertNotEquals(0, ThemeManager.descriptionFor(theme));
            if (theme != ThemeManager.THEME_SYSTEM
                    && theme != ThemeManager.THEME_LIGHT
                    && theme != ThemeManager.THEME_DARK) {
                assertNotEquals(0, ThemeManager.overlayFor(theme));
            }
        }
    }

    @Test
    public void newThemesAreSelectable() {
        assertTrue(contains(ThemeManager.THEMES, ThemeManager.THEME_COFFEE));
        assertTrue(contains(ThemeManager.THEMES, ThemeManager.THEME_MINT));
        assertTrue(contains(ThemeManager.THEMES, ThemeManager.THEME_LAVENDER));
        assertTrue(contains(ThemeManager.THEMES, ThemeManager.THEME_CRIMSON));
    }

    @Test
    public void everyIconHasResourcesAndAliasSlot() {
        assertEquals(12, AppIconManager.ICONS.length);
        for (int icon : AppIconManager.ICONS) {
            assertEquals(icon, AppIconManager.normalize(icon));
            assertNotEquals(0, AppIconManager.iconRes(icon));
            assertNotEquals(0, AppIconManager.roundIconRes(icon));
            assertNotEquals(0, AppIconManager.nameRes(icon));
            assertNotEquals(0, AppIconManager.descriptionRes(icon));
        }
    }

    private static boolean contains(int[] values, int target) {
        for (int value : values) {
            if (value == target) {
                return true;
            }
        }
        return false;
    }
}
