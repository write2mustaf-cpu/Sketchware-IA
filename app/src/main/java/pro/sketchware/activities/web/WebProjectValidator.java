package pro.sketchware.activities.web;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/** Lightweight static checks so broken files are reported before an APK is built. */
public final class WebProjectValidator {

    private static final Pattern REFERENCE =
            Pattern.compile("(?:href|src)\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    private WebProjectValidator() {
    }

    /** Problems that make the generated APK unusable. */
    public static List<String> fatal(String scId, WebProjectConfig config) {
        List<String> errors = new ArrayList<>();
        if (config != null && config.isUrlMode()) {
            try {
                WebProjectStore.normalizeUrl(config.url);
            } catch (Exception e) {
                errors.add("URL: " + e.getMessage());
            }
            return errors;
        }
        String startPage = WebProjectStore.startPageOrDefault(scId, config);
        File start = new File(WebProjectConfig.wwwDir(scId), startPage);
        if (!start.isFile()) {
            errors.add("Start page not found: " + startPage);
        }
        boolean hasHtml = false;
        for (String path : WebProjectStore.listFiles(scId)) {
            String extension = WebProjectStore.extensionOf(path);
            if (extension.equals("html") || extension.equals("htm")) {
                hasHtml = true;
                break;
            }
        }
        if (!hasHtml) {
            errors.add("Add at least one HTML file (for example index.html).");
        }
        return errors;
    }

    /** Non-fatal findings: unbalanced code and missing local assets. */
    public static List<String> warnings(String scId, WebProjectConfig config) {
        List<String> warnings = new ArrayList<>();
        if (config != null && config.isUrlMode()) {
            return warnings;
        }
        for (String path : WebProjectStore.listFiles(scId)) {
            if (!WebProjectStore.isTextFile(path)) {
                continue;
            }
            String extension = WebProjectStore.extensionOf(path);
            String content;
            try {
                content = WebProjectStore.readFile(scId, path);
            } catch (Exception e) {
                warnings.add(path + ": cannot read file");
                continue;
            }
            if (content.trim().isEmpty()) {
                warnings.add(path + ": file is empty");
                continue;
            }
            if (extension.equals("html") || extension.equals("htm")) {
                if (!content.toLowerCase(Locale.ROOT).contains("<!doctype")) {
                    warnings.add(path + ": missing <!DOCTYPE html>");
                }
                checkReferences(scId, path, content, warnings);
            } else if (extension.equals("css")) {
                int balance = balance(content, false);
                if (balance != 0) {
                    warnings.add(path + ": unbalanced braces");
                }
            } else if (extension.equals("js") || extension.equals("mjs")) {
                int balance = balance(content, true);
                if (balance != 0) {
                    warnings.add(path + ": unbalanced brackets or braces");
                }
            }
        }
        return warnings;
    }

    private static void checkReferences(String scId, String path, String content,
                                        List<String> warnings) {
        Matcher matcher = REFERENCE.matcher(content);
        String parent = parentOf(path);
        while (matcher.find()) {
            String reference = matcher.group(1).trim();
            String lower = reference.toLowerCase(Locale.ROOT);
            if (reference.isEmpty() || lower.startsWith("http://") || lower.startsWith("https://")
                    || lower.startsWith("//") || lower.startsWith("data:") || lower.startsWith("#")
                    || lower.startsWith("mailto:") || lower.startsWith("tel:")
                    || lower.startsWith("javascript:") || lower.startsWith("blob:")) {
                continue;
            }
            int query = reference.indexOf('?');
            if (query >= 0) {
                reference = reference.substring(0, query);
            }
            int hash = reference.indexOf('#');
            if (hash >= 0) {
                reference = reference.substring(0, hash);
            }
            if (reference.startsWith("/")) {
                reference = reference.substring(1);
            }
            String relative = parent.isEmpty() ? reference : parent + "/" + reference;
            File target = new File(WebProjectConfig.wwwDir(scId), relative);
            if (!target.exists()) {
                warnings.add(path + ": missing " + matcher.group(1));
            }
        }
    }

    private static String parentOf(String path) {
        int slash = path.lastIndexOf('/');
        return slash > 0 ? path.substring(0, slash) : "";
    }

    /** Counts brackets outside strings and comments. */
    static int balance(String source, boolean includeParentheses) {
        int braces = 0;
        int parentheses = 0;
        int brackets = 0;
        char quote = 0;
        boolean lineComment = false;
        boolean blockComment = false;
        boolean escaped = false;
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            char next = i + 1 < source.length() ? source.charAt(i + 1) : 0;
            if (lineComment) {
                if (c == '\n') {
                    lineComment = false;
                }
                continue;
            }
            if (blockComment) {
                if (c == '*' && next == '/') {
                    blockComment = false;
                    i++;
                }
                continue;
            }
            if (quote != 0) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '/' && next == '/') {
                lineComment = true;
                i++;
            } else if (c == '/' && next == '*') {
                blockComment = true;
                i++;
            } else if (c == '\'' || c == '"' || c == '`') {
                quote = c;
            } else if (c == '{') {
                braces++;
            } else if (c == '}') {
                braces--;
            } else if (includeParentheses && c == '(') {
                parentheses++;
            } else if (includeParentheses && c == ')') {
                parentheses--;
            } else if (includeParentheses && c == '[') {
                brackets++;
            } else if (includeParentheses && c == ']') {
                brackets--;
            }
        }
        return braces + parentheses + brackets;
    }
}
