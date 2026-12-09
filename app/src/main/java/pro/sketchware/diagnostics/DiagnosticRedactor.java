package pro.sketchware.diagnostics;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Removes credentials before diagnostic entries are persisted or exported. */
public final class DiagnosticRedactor {
    private static final Pattern PRIVATE_KEY = Pattern.compile(
            "-----BEGIN [A-Z ]*PRIVATE KEY-----.*?-----END [A-Z ]*PRIVATE KEY-----",
            Pattern.DOTALL);
    private static final Pattern BEARER = Pattern.compile(
            "(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]+");
    private static final Pattern OPENAI_KEY = Pattern.compile("\\bsk-[A-Za-z0-9_-]{10,}\\b");
    private static final Pattern GITHUB_TOKEN = Pattern.compile("\\bgh[pousr]_[A-Za-z0-9_]{10,}\\b");
    private static final Pattern GOOGLE_KEY = Pattern.compile("\\bAIza[0-9A-Za-z_-]{20,}\\b");
    private static final Pattern AWS_KEY = Pattern.compile("\\bAKIA[0-9A-Z]{16}\\b");
    private static final Pattern SLACK_TOKEN = Pattern.compile("\\bxox[baprs]-[A-Za-z0-9-]{10,}\\b");
    private static final Pattern QUERY_SECRET = Pattern.compile(
            "(?i)([?&](?:key|api_key|apikey|token|access_token|refresh_token|password|secret)=)[^&\\s]+");
    private static final Pattern ASSIGNED_SECRET = Pattern.compile(
            "(?i)(\\b(?:password|passwd|pwd|pass|token|access[_-]?token|refresh[_-]?token|"
                    + "id[_-]?token|api[_-]?key|apikey|secret|client[_-]?secret|authorization|"
                    + "auth[_-]?token|session[_-]?id|cookie)\\b\\s*[:=]\\s*)"
                    + "(?:Bearer\\s+)?(\"[^\"]*\"|'[^']*'|[^\\s,;&}]+)");

    private DiagnosticRedactor() {
    }

    public static String redact(String value) {
        if (value == null || value.isEmpty()) {
            return value == null ? "" : value;
        }
        String result = value;
        result = PRIVATE_KEY.matcher(result).replaceAll("[private key redacted]");
        result = BEARER.matcher(result).replaceAll("Bearer ***");
        result = OPENAI_KEY.matcher(result).replaceAll("sk-***");
        result = GITHUB_TOKEN.matcher(result).replaceAll("***");
        result = GOOGLE_KEY.matcher(result).replaceAll("***");
        result = AWS_KEY.matcher(result).replaceAll("***");
        result = SLACK_TOKEN.matcher(result).replaceAll("***");
        result = QUERY_SECRET.matcher(result).replaceAll("$1***");
        result = ASSIGNED_SECRET.matcher(result).replaceAll("$1***");
        return result;
    }

    public static List<String> redact(List<String> values) {
        if (values == null || values.isEmpty()) {
            return new ArrayList<>();
        }
        List<String> result = new ArrayList<>(values.size());
        for (String value : values) {
            result.add(redact(value));
        }
        return result;
    }
}
