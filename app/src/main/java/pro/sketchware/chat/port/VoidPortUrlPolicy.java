package pro.sketchware.chat.port;

import okhttp3.HttpUrl;

/** Keeps provider credentials off cleartext connections to public hosts. */
public final class VoidPortUrlPolicy {
    private VoidPortUrlPolicy() {
    }

    public static boolean isSecure(String rawUrl) {
        HttpUrl url = HttpUrl.parse(rawUrl == null ? "" : rawUrl.trim());
        if (url == null) {
            return true;
        }
        if ("https".equals(url.scheme())) {
            return true;
        }
        if (!"http".equals(url.scheme())) {
            return false;
        }
        return isLocalHost(url.host());
    }

    private static boolean isLocalHost(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        String normalized = host.toLowerCase(java.util.Locale.US);
        if (normalized.equals("localhost") || normalized.equals("127.0.0.1")
                || normalized.equals("::1") || normalized.equals("0.0.0.0")
                || normalized.equals("host.docker.internal") || normalized.endsWith(".local")) {
            return true;
        }
        if (normalized.contains(":")
                && (normalized.startsWith("fc") || normalized.startsWith("fd")
                || normalized.startsWith("fe80:"))) {
            return true;
        }
        String[] parts = normalized.split("\\.");
        if (parts.length != 4) {
            return false;
        }
        try {
            int a = Integer.parseInt(parts[0]);
            int b = Integer.parseInt(parts[1]);
            return a == 10
                    || a == 127
                    || (a == 192 && b == 168)
                    || (a == 172 && b >= 16 && b <= 31)
                    || (a == 169 && b == 254);
        } catch (NumberFormatException ignored) {
            return false;
        }
    }
}
