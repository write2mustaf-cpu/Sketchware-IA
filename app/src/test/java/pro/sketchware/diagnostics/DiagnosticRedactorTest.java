package pro.sketchware.diagnostics;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DiagnosticRedactorTest {

    @Test
    public void redactsHeadersPasswordsAndTokens() {
        String input = "Authorization: Bearer abc.def.ghi\npassword=hunter2\n"
                + "api_key=sk-1234567890abcdefghijkl\nCookie: session=abcdef";
        String output = DiagnosticRedactor.redact(input);
        assertFalse(output.contains("abc.def.ghi"));
        assertFalse(output.contains("hunter2"));
        assertFalse(output.contains("1234567890abcdefghijkl"));
        assertFalse(output.contains("session=abcdef"));
    }

    @Test
    public void redactsQueryValuesPhonesAndEmails() {
        String input = "GET https://example.com/api?token=secret&q=ok user@example.com "
                + "+966 55 123 4567";
        String output = DiagnosticRedactor.redact(input);
        assertFalse(output.contains("secret"));
        assertFalse(output.contains("user@example.com"));
        assertFalse(output.contains("123 4567"));
        assertTrue(output.contains("q=ok"));
    }

    @Test
    public void keepsOrdinaryStackTracesReadable() {
        String input = "java.lang.IllegalStateException: boom\n"
                + "\tat pro.sketchware.MainActivity.onCreate(MainActivity.java:42)";
        String output = DiagnosticRedactor.redact(input);
        assertTrue(output.contains("IllegalStateException"));
        assertTrue(output.contains("MainActivity.java:42"));
    }
}
