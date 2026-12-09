package pro.sketchware.diagnostics;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class DiagnosticRedactorTest {
    @Test
    public void removesCommonCredentials() {
        String input = "password=hunter2 token: abc123 Authorization: Bearer eyJhbGciOi.payload "
                + "api_key=AIzaSyD-1234567890abcdefghijklmnop "
                + "https://example.test/v1?key=secret-value&q=ok";
        String output = DiagnosticRedactor.redact(input);
        assertFalse(output.contains("hunter2"));
        assertFalse(output.contains("abc123"));
        assertFalse(output.contains("eyJhbGciOi.payload"));
        assertFalse(output.contains("AIzaSyD-1234567890abcdefghijklmnop"));
        assertFalse(output.contains("secret-value"));
        assertTrue(output.contains("q=ok"));
    }

    @Test
    public void removesProviderSpecificTokens() {
        String output = DiagnosticRedactor.redact(
                "sk-abcdefghijklmnopqrstuvwxyz ghp_abcdefghijklmnopqrstuvwxyz "
                        + "AKIAABCDEFGHIJKLMNOP xoxb-1234567890-abcdef");
        assertFalse(output.contains("sk-abcdefghijklmnopqrstuvwxyz"));
        assertFalse(output.contains("ghp_abcdefghijklmnopqrstuvwxyz"));
        assertFalse(output.contains("AKIAABCDEFGHIJKLMNOP"));
        assertFalse(output.contains("xoxb-1234567890-abcdef"));
    }

    @Test
    public void leavesOrdinaryDiagnosticsReadable() {
        String input = "java.io.FileNotFoundException: /storage/emulated/0/project/data.json";
        assertTrue(DiagnosticRedactor.redact(input).contains("FileNotFoundException"));
    }
}
