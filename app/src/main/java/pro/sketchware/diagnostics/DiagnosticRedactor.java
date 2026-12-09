package pro.sketchware.diagnostics;

/** Pure-Java secret redaction, kept separate so it can be unit tested off-device. */
public final class DiagnosticRedactor {

    private DiagnosticRedactor() {
    }

    public static String redact(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String safe = text;
        safe = safe.replaceAll("(?i)Basic\\s+[A-Za-z0-9+/=]{8,}", "Basic [REDACTED]");
        safe = safe.replaceAll("(?i)Bearer\\s+[A-Za-z0-9._~+/=-]+", "Bearer [REDACTED]");
        safe = safe.replaceAll("(?i)(authorization|proxy-authorization|cookie|set-cookie|"
                        + "password|passwd|pwd|token|secret|api[_-]?key|access[_-]?token|"
                        + "refresh[_-]?token)\"?\\s*[:=]\\s*\"?[^\\s,;\"'}&]+",
                "$1=[REDACTED]");
        safe = safe.replaceAll(
                "(?i)([?&](?:token|key|secret|password|auth|code|sig|signature)=)[^&\\s]+",
                "$1***");
        safe = safe.replaceAll("\\bsk-[A-Za-z0-9_-]{16,}\\b", "[REDACTED]");
        safe = safe.replaceAll(
                "\\b(?:ghp_|gho_|ghu_|ghs_|ghr_|github_pat_)[A-Za-z0-9_]{16,}\\b",
                "[REDACTED]");
        safe = safe.replaceAll("\\bAIza[0-9A-Za-z_-]{30,}\\b", "[REDACTED]");
        safe = safe.replaceAll("\\bxox[baprs]-[A-Za-z0-9-]{10,}\\b", "[REDACTED]");
        safe = safe.replaceAll("\\bAKIA[0-9A-Z]{16}\\b", "[REDACTED]");
        safe = safe.replaceAll("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "[EMAIL]");
        safe = safe.replaceAll("(?<!\\d)(?:\\+?\\d[\\d\\s\\-]{8,}\\d)(?!\\d)", "[PHONE]");
        return safe;
    }
}
