package pro.sketchware.activities.web;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/** Reads a website's title and icon so the URL project form can be filled in one tap. */
public final class WebMetadataFetcher {

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 8000;
    private static final int MAX_HTML_BYTES = 512 * 1024;
    private static final int MAX_ICON_BYTES = 2 * 1024 * 1024;
    private static final String USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/122.0.0.0 Mobile Safari/537.36";

    private static final Pattern TITLE = Pattern.compile("(?is)<title\\b[^>]*>(.*?)</title>");
    private static final Pattern LINK_TAG = Pattern.compile("(?is)<link\\b[^>]*>");
    private static final Pattern HREF_ATTRIBUTE =
            Pattern.compile("(?is)\\bhref\\s*=\\s*([\"'])(.*?)\\1");
    private static final Pattern REL_ATTRIBUTE =
            Pattern.compile("(?is)\\brel\\s*=\\s*([\"'])(.*?)\\1");
    private static final Pattern SIZE_ATTRIBUTE =
            Pattern.compile("(?is)\\bsizes\\s*=\\s*([\"'])(.*?)\\1");
    private static final Pattern SIZE_VALUE = Pattern.compile("(\\d+)");
    private static final Pattern NUMERIC_ENTITY = Pattern.compile("&#(x?[0-9a-fA-F]+);");

    private WebMetadataFetcher() {
    }

    public static final class Metadata {
        public final String title;
        public final String iconUrl;

        Metadata(String title, String iconUrl) {
            this.title = title == null ? "" : title;
            this.iconUrl = iconUrl == null ? "" : iconUrl;
        }

        public boolean isEmpty() {
            return title.isEmpty() && iconUrl.isEmpty();
        }
    }

    public static Metadata fetch(String rawUrl) throws IOException {
        String url = WebProjectStore.normalizeUrl(rawUrl);
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            connection.setRequestProperty("Accept", "text/html,application/xhtml+xml");
            int status = connection.getResponseCode();
            if (status < 200 || status >= 400) {
                throw new IOException("HTTP " + status);
            }
            InputStream stream = connection.getInputStream();
            if ("gzip".equalsIgnoreCase(connection.getContentEncoding())) {
                stream = new GZIPInputStream(stream);
            }
            String html;
            try (InputStream input = stream) {
                html = new String(readAtMost(input, MAX_HTML_BYTES),
                        charsetOf(connection.getContentType()));
            }
            return new Metadata(extractTitle(html), extractIcon(html, connection.getURL().toString()));
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** Downloads a small icon, rejecting anything that is not an image. */
    public static void download(String iconUrl, File target) throws IOException {
        if (iconUrl == null || iconUrl.trim().isEmpty()) {
            throw new IOException("No icon URL");
        }
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(iconUrl).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            int status = connection.getResponseCode();
            if (status < 200 || status >= 400) {
                throw new IOException("HTTP " + status);
            }
            File parent = target.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IOException("Cannot create " + parent.getAbsolutePath());
            }
            try (InputStream input = connection.getInputStream();
                 OutputStream output = new FileOutputStream(target)) {
                copyAtMost(input, output, MAX_ICON_BYTES);
            }
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    static String extractTitle(String html) {
        if (html == null) {
            return "";
        }
        Matcher matcher = TITLE.matcher(html);
        if (!matcher.find()) {
            return "";
        }
        String title = decodeEntities(matcher.group(1)).replaceAll("\\s+", " ").trim();
        return title.length() > 120 ? title.substring(0, 120).trim() : title;
    }

    static String extractIcon(String html, String baseUrl) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        String best = "";
        int bestScore = -1;
        Matcher tags = LINK_TAG.matcher(html);
        while (tags.find()) {
            String tag = tags.group();
            Matcher rel = REL_ATTRIBUTE.matcher(tag);
            if (!rel.find() || !rel.group(2).toLowerCase(Locale.ROOT).contains("icon")) {
                continue;
            }
            Matcher href = HREF_ATTRIBUTE.matcher(tag);
            if (!href.find()) {
                continue;
            }
            String resolved = resolve(baseUrl, decodeEntities(href.group(2)).trim());
            if (resolved.isEmpty()) {
                continue;
            }
            int score = 1;
            String relation = rel.group(2).toLowerCase(Locale.ROOT);
            if (relation.contains("apple-touch-icon")) {
                score += 1000;
            }
            Matcher sizes = SIZE_ATTRIBUTE.matcher(tag);
            if (sizes.find()) {
                Matcher value = SIZE_VALUE.matcher(sizes.group(2));
                int largest = 0;
                while (value.find()) {
                    try {
                        largest = Math.max(largest, Integer.parseInt(value.group(1)));
                    } catch (NumberFormatException ignored) {
                    }
                }
                score += Math.min(largest, 1024);
            }
            if (score > bestScore) {
                best = resolved;
                bestScore = score;
            }
        }
        return best.isEmpty() ? resolve(baseUrl, "/favicon.ico") : best;
    }

    private static String resolve(String baseUrl, String href) {
        if (href == null || href.isEmpty()
                || href.toLowerCase(Locale.ROOT).startsWith("data:")
                || href.toLowerCase(Locale.ROOT).startsWith("javascript:")) {
            return "";
        }
        try {
            URL url = new URL(new URL(baseUrl), href);
            String protocol = url.getProtocol().toLowerCase(Locale.ROOT);
            return protocol.equals("http") || protocol.equals("https") ? url.toString() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private static Charset charsetOf(String contentType) {
        if (contentType != null) {
            for (String part : contentType.split(";")) {
                String value = part.trim();
                if (value.toLowerCase(Locale.ROOT).startsWith("charset=")) {
                    try {
                        return Charset.forName(value.substring("charset=".length()).trim());
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    private static byte[] readAtMost(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        copyAtMost(input, output, limit);
        return output.toByteArray();
    }

    private static void copyAtMost(InputStream input, OutputStream output, int limit)
            throws IOException {
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            if (total + read > limit) {
                output.write(buffer, 0, Math.max(0, limit - total));
                break;
            }
            output.write(buffer, 0, read);
            total += read;
        }
    }

    static String decodeEntities(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String decoded = value.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'");
        Matcher matcher = NUMERIC_ENTITY.matcher(decoded);
        StringBuilder builder = new StringBuilder();
        while (matcher.find()) {
            String number = matcher.group(1);
            try {
                int codePoint = number.startsWith("x") || number.startsWith("X")
                        ? Integer.parseInt(number.substring(1), 16)
                        : Integer.parseInt(number);
                matcher.appendReplacement(builder, Matcher.quoteReplacement(
                        new String(Character.toChars(codePoint))));
            } catch (Exception ignored) {
                matcher.appendReplacement(builder, Matcher.quoteReplacement(matcher.group()));
            }
        }
        matcher.appendTail(builder);
        return builder.toString();
    }
}
