package pro.sketchware.core;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Locale;

/** Date strings used in file names and IDs must not depend on the device locale. */
public class DateTimeUtilsLocaleTest {

    @Test
    public void gmtPatternUsesAsciiDigitsUnderArabicLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("ar", "EG"));
            String value = new DateTimeUtils().b("yyyy-MM-dd");
            assertTrue("expected ASCII date, got " + value,
                    value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"));
        } finally {
            Locale.setDefault(original);
        }
    }
}
