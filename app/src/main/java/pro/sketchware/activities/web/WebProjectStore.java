package pro.sketchware.activities.web;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import pro.sketchware.core.DateTimeUtils;
import pro.sketchware.core.DeviceEnvironmentUtils;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.workspace.RecentProjectsRegistry;
import pro.sketchware.workspace.WorkspacePathManager;

/** Creates and manages the files of a web app project. */
public class WebProjectStore {

    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$");
    private static final Set<String> JAVA_RESERVED = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
            "class", "const", "continue", "default", "do", "double", "else", "enum",
            "extends", "final", "finally", "float", "for", "goto", "if", "implements",
            "import", "instanceof", "int", "interface", "long", "native", "new",
            "package", "private", "protected", "public", "return", "short", "static",
            "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
            "transient", "try", "void", "volatile", "while", "true", "false", "null", "_");
    private static final int MAX_ZIP_ENTRIES = 20_000;
    private static final long MAX_ZIP_UNCOMPRESSED_BYTES = 1024L * 1024 * 1024;
    private static final long MAX_SINGLE_IMPORT_BYTES = 512L * 1024 * 1024;

    public static final String[] TEXT_EXTENSIONS = {
            "html", "htm", "css", "js", "jsx", "ts", "tsx", "json", "svg", "txt", "md",
            "xml", "webmanifest", "env", "yml", "yaml", "csv", "gitignore"
    };

    /**
     * Creates a project of kind {@code web_app} and returns its id.
     *
     * @param iconPath optional source image used as launcher icon
     */
    public static String createProject(Context context, WebProjectConfig config, String iconPath) throws IOException {
        String appName = config.appName == null ? "" : config.appName.trim();
        if (appName.isEmpty()) {
            throw new IOException("App name is empty");
        }
        String scId = RecentProjectsRegistry.b();
        String packageName = normalizePackage(config.packageName, scId);
        config.packageName = packageName;
        config.appName = appName;
        if (config.isUrlMode()) {
            config.url = normalizeUrl(config.url);
        }

        HashMap<String, Object> data = new HashMap<>();
        data.put("sc_id", scId);
        data.put("my_sc_pkg_name", packageName);
        data.put("my_ws_name", appName);
        data.put("my_app_name", appName);
        data.put("proj_type", 1);
        data.put(RecentProjectsRegistry.PROJECT_KIND_KEY, RecentProjectsRegistry.PROJECT_KIND_WEB_APP);
        data.put("my_sc_reg_dt", new DateTimeUtils().a("yyyyMMddHHmmss"));
        data.put("sc_ver_code", "1");
        data.put("sc_ver_name", "1.0");
        data.put("sketchware_ver", DeviceEnvironmentUtils.d(context.getApplicationContext()));
        boolean hasIcon = iconPath != null && new File(iconPath).isFile();
        data.put("custom_icon", hasIcon);
        data.put("isIconAdaptive", false);

        RecentProjectsRegistry.a(scId, data);
        WorkspacePathManager.a(context, scId);

        File wwwDir = new File(WebProjectConfig.wwwDir(scId));
        if (!wwwDir.exists() && !wwwDir.mkdirs()) {
            throw new IOException("Could not create " + wwwDir.getAbsolutePath());
        }
        if (!config.isUrlMode()) {
            writeStarterFiles(scId, appName);
            for (String starter : new String[]{"index.html", "style.css", "app.js"}) {
                if (!new File(wwwDir, starter).isFile()) {
                    throw new IOException("Could not create starter file " + starter);
                }
            }
        }
        config.save(scId);

        if (hasIcon) {
            File iconDir = new File(WorkspacePathManager.e(), scId);
            File iconFile = new File(iconDir, "icon.png");
            if (iconDir.exists() || iconDir.mkdirs()) {
                FileUtil.resizeBitmapFileToSquare(iconPath, iconFile.getAbsolutePath(), 512);
            }
            if (!iconFile.isFile()) {
                // Do not make the build runner look for an icon that was never written.
                data.put("custom_icon", false);
                RecentProjectsRegistry.a(scId, data);
            }
        }
        return scId;
    }

    private static final Pattern EXPLICIT_SCHEME = Pattern.compile("^([a-zA-Z][a-zA-Z0-9+.\\-]*)://");
    private static final Pattern BLOCKED_SCHEME =
            Pattern.compile("^(?i)(javascript|data|file|ftp|ftps|mailto|tel|intent|content|about):.*");

    public static String normalizeUrl(String raw) throws IOException {
        String url = raw == null ? "" : raw.trim();
        if (url.isEmpty()) {
            throw new IOException("URL is empty");
        }
        Matcher scheme = EXPLICIT_SCHEME.matcher(url);
        if (scheme.find()) {
            String name = scheme.group(1).toLowerCase(Locale.ROOT);
            if (!name.equals("http") && !name.equals("https")) {
                throw new IOException("Only http and https links are supported");
            }
        } else if (BLOCKED_SCHEME.matcher(url).matches()) {
            throw new IOException("Only http and https links are supported");
        }
        if (!url.contains("://")) {
            url = "https://" + url;
        }
        try {
            URI parsed = new URI(url);
            String host = parsed.getHost();
            if (host == null || host.isEmpty()) {
                throw new IOException("URL has no host");
            }
            int port = parsed.getPort();
            if (port == 0 || port > 65535) {
                throw new IOException("URL has an invalid port");
            }
            validateExplicitPort(parsed);
        } catch (URISyntaxException e) {
            throw new IOException("Malformed URL: " + url);
        }
        return url;
    }

    private static void validateExplicitPort(URI parsed) throws IOException {
        String authority = parsed.getRawAuthority();
        if (authority == null) {
            return;
        }
        int at = authority.lastIndexOf('@');
        String hostPort = at >= 0 ? authority.substring(at + 1) : authority;
        String portPart = null;
        if (hostPort.startsWith("[")) {
            int end = hostPort.indexOf(']');
            if (end >= 0 && end + 1 < hostPort.length()) {
                if (hostPort.charAt(end + 1) != ':') {
                    throw new IOException("URL has an invalid port");
                }
                portPart = hostPort.substring(end + 2);
            }
        } else {
            int colon = hostPort.lastIndexOf(':');
            if (colon >= 0) {
                portPart = hostPort.substring(colon + 1);
            }
        }
        if (portPart == null) {
            return;
        }
        if (portPart.isEmpty() || !portPart.matches("\\d+")) {
            throw new IOException("URL has an invalid port");
        }
        try {
            long value = Long.parseLong(portPart);
            if (value < 1 || value > 65535) {
                throw new IOException("URL has an invalid port");
            }
        } catch (NumberFormatException e) {
            throw new IOException("URL has an invalid port");
        }
    }

    static String normalizePackage(String requested, String scId) throws IOException {
        String pkg = requested == null ? "" : requested.trim().toLowerCase(Locale.ROOT);
        if (pkg.isEmpty()) {
            return "com.webapp.app" + scId;
        }
        if (!PACKAGE_PATTERN.matcher(pkg).matches()) {
            throw new IOException("Invalid package name: " + requested);
        }
        for (String segment : pkg.split("\\.")) {
            if (JAVA_RESERVED.contains(segment)) {
                throw new IOException("Invalid package name: " + requested);
            }
        }
        return pkg;
    }

    private static void writeStarterFiles(String scId, String appName) {
        String dir = WebProjectConfig.wwwDir(scId);
        FileUtil.makeDir(dir);
        FileUtil.writeFile(dir + File.separator + "index.html", starterHtml(appName));
        FileUtil.writeFile(dir + File.separator + "style.css", STARTER_CSS);
        FileUtil.writeFile(dir + File.separator + "app.js", STARTER_JS);
    }

    private static String starterHtml(String appName) {
        String safeName = appName.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<!DOCTYPE html>\n"
                + "<html lang=\"ar\">\n"
                + "<head>\n"
                + "  <meta charset=\"utf-8\">\n"
                + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "  <title>" + safeName + "</title>\n"
                + "  <link rel=\"stylesheet\" href=\"style.css\">\n"
                + "</head>\n"
                + "<body>\n"
                + "  <main>\n"
                + "    <h1>" + safeName + "</h1>\n"
                + "    <p id=\"status\">مرحباً! عدّل الملفات ثم اضغط معاينة أو بناء.</p>\n"
                + "    <button id=\"action\">جرّب JavaScript</button>\n"
                + "  </main>\n"
                + "  <script src=\"app.js\"></script>\n"
                + "</body>\n"
                + "</html>\n";
    }

    private static final String STARTER_CSS = """
            :root {
              color-scheme: light dark;
              --accent: #2f6bff;
            }
            * { box-sizing: border-box; }
            body {
              margin: 0;
              min-height: 100vh;
              display: flex;
              align-items: center;
              justify-content: center;
              font-family: system-ui, -apple-system, "Segoe UI", Tahoma, sans-serif;
              background: linear-gradient(160deg, #0f172a, #1e3a8a);
              color: #f8fafc;
              padding: 24px;
            }
            main {
              width: 100%;
              max-width: 480px;
              text-align: center;
            }
            h1 { font-size: 1.6rem; margin: 0 0 12px; }
            p { opacity: .85; line-height: 1.7; }
            button {
              margin-top: 18px;
              padding: 12px 22px;
              border: 0;
              border-radius: 12px;
              background: var(--accent);
              color: #fff;
              font-size: 1rem;
            }
            """;

    private static final String STARTER_JS = """
            const button = document.getElementById('action');
            const status = document.getElementById('status');
            let taps = 0;
            button.addEventListener('click', () => {
              taps++;
              status.textContent = 'تم الضغط ' + taps + ' مرة';
            });
            """;

    /** Relative paths of every file inside the project's web folder, sorted for display. */
    public static List<String> listFiles(String scId) {
        List<String> result = new ArrayList<>();
        File root = new File(WebProjectConfig.wwwDir(scId));
        collectFiles(root, root, result, new HashSet<>(), 0);
        Collections.sort(result);
        return result;
    }

    private static final int MAX_SCAN_DEPTH = 64;

    private static void collectFiles(File root, File dir, List<String> out, Set<String> visited, int depth) {
        if (depth > MAX_SCAN_DEPTH) {
            return;
        }
        try {
            if (!visited.add(dir.getCanonicalPath())) {
                return;
            }
        } catch (IOException e) {
            return;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            // Skip symlinks that resolve outside the project and break link cycles.
            if (!isInsideDirectory(root, child)) {
                continue;
            }
            if (child.isDirectory()) {
                collectFiles(root, child, out, visited, depth + 1);
            } else {
                String relative = toRelativePath(root, child);
                if (relative != null) {
                    out.add(relative);
                }
            }
        }
    }

    /**
     * Returns the filesystem-relative path of {@code child} below {@code root}, using {@code /}
     * separators. Unlike {@link File#toURI()} this keeps spaces and non-ASCII names literal.
     */
    static String toRelativePath(File root, File child) {
        String rootPath = root.getAbsolutePath();
        String childPath = child.getAbsolutePath();
        if (!childPath.startsWith(rootPath + File.separator)) {
            return null;
        }
        return childPath.substring(rootPath.length() + 1).replace(File.separatorChar, '/');
    }

    public static boolean isTextFile(String relativePath) {
        String ext = extensionOf(relativePath);
        for (String textExt : TEXT_EXTENSIONS) {
            if (textExt.equals(ext)) {
                return true;
            }
        }
        return false;
    }

    public static String extensionOf(String path) {
        int dot = path.lastIndexOf('.');
        int slash = path.lastIndexOf('/');
        return dot > slash ? path.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    public static String readFile(String scId, String relativePath) {
        File target = resolveInside(new File(WebProjectConfig.wwwDir(scId)), relativePath);
        return target == null ? "" : FileUtil.readFile(target.getAbsolutePath());
    }

    public static void writeFile(String scId, String relativePath, String content) {
        File target = resolveInside(new File(WebProjectConfig.wwwDir(scId)), relativePath);
        if (target == null) {
            throw new IllegalArgumentException("Path escapes the web project: " + relativePath);
        }
        File parent = target.getParentFile();
        if (parent != null) {
            FileUtil.makeDir(parent.getAbsolutePath());
        }
        FileUtil.writeFile(target.getAbsolutePath(), content);
    }

    public static void deleteFile(String scId, String relativePath) {
        File target = resolveInside(new File(WebProjectConfig.wwwDir(scId)), relativePath);
        if (target != null && target.exists()) {
            FileUtil.deleteFile(target.getAbsolutePath());
        }
    }

    /**
     * Resolves a user-supplied relative path below the project root, or returns
     * {@code null} when it escapes the root (e.g. {@code ../../secret}).
     */
    static File resolveInside(File root, String relativePath) {
        if (relativePath == null || relativePath.trim().isEmpty()) {
            return null;
        }
        File target = new File(root, relativePath);
        try {
            String canonicalRoot = root.getCanonicalPath();
            String canonicalTarget = target.getCanonicalPath();
            return canonicalTarget.startsWith(canonicalRoot + File.separator) ? target : null;
        } catch (IOException e) {
            return null;
        }
    }

    public static void createFile(String scId, String relativePath) {
        if (!isValidNewFilePath(relativePath)) {
            throw new IllegalArgumentException("Invalid file name: " + relativePath);
        }
        File target = resolveInside(new File(WebProjectConfig.wwwDir(scId)), relativePath);
        if (target == null) {
            throw new IllegalArgumentException("Path escapes the web project: " + relativePath);
        }
        if (target.exists()) {
            throw new IllegalArgumentException("File already exists: " + relativePath);
        }
        writeFile(scId, relativePath, "");
    }

    /** Rejects empty, absolute, directory-shaped and dot-segment-only new file paths. */
    public static boolean isValidNewFilePath(String relativePath) {
        if (relativePath == null) {
            return false;
        }
        String normalized = relativePath.replace('\\', '/').trim();
        if (normalized.isEmpty() || normalized.startsWith("/") || normalized.endsWith("/")) {
            return false;
        }
        for (String segment : normalized.split("/", -1)) {
            if (segment.isEmpty() || ".".equals(segment) || "..".equals(segment)) {
                return false;
            }
        }
        return true;
    }

    private static File createTempSibling(File target) throws IOException {
        File parent = target.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            throw new IOException("Cannot create folder for " + target);
        }
        return File.createTempFile(".import-", ".tmp", parent);
    }

    private static void commitTempFile(File temp, File target) throws IOException {
        try {
            Files.move(temp.toPath(), target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException | UnsupportedOperationException e) {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Copies a single picked document into the web folder. Returns its relative path. */
    public static String importUri(Context context, String scId, Uri uri, String displayName) throws IOException {
        String name = sanitizeFileName(displayName == null ? "imported" : displayName);
        if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            importZip(context, scId, uri);
            return "";
        }
        File target = resolveInside(new File(WebProjectConfig.wwwDir(scId)), name);
        if (target == null) {
            throw new IOException("Invalid file name: " + name);
        }
        File temp = createTempSibling(target);
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             FileOutputStream output = new FileOutputStream(temp)) {
            if (input == null) {
                throw new IOException("Cannot read " + uri);
            }
            byte[] buffer = new byte[8192];
            long totalBytes = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                totalBytes += read;
                if (totalBytes > MAX_SINGLE_IMPORT_BYTES) {
                    throw new IOException("File is larger than the import limit");
                }
                output.write(buffer, 0, read);
            }
        } catch (IOException | RuntimeException e) {
            FileUtil.deleteFile(temp.getAbsolutePath());
            throw e;
        }
        try {
            commitTempFile(temp, target);
        } catch (IOException e) {
            FileUtil.deleteFile(temp.getAbsolutePath());
            throw e;
        }
        return name;
    }

    public static void importZip(Context context, String scId, Uri uri) throws IOException {
        File root = new File(WebProjectConfig.wwwDir(scId));
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Cannot read " + uri);
            }
            try (ZipInputStream zip = new ZipInputStream(input)) {
                ZipEntry entry;
                int entryCount = 0;
                long totalBytes = 0;
                List<File> created = new ArrayList<>();
                List<File> backups = new ArrayList<>();
                List<File> backupTargets = new ArrayList<>();
                try {
                    while ((entry = zip.getNextEntry()) != null) {
                        if (++entryCount > MAX_ZIP_ENTRIES) {
                            throw new IOException("Archive has too many entries");
                        }
                        String name = entry.getName().replace('\\', '/');
                        if (name.isEmpty() || name.startsWith("__MACOSX/") || name.contains("../")) {
                            continue;
                        }
                        File target = new File(root, name);
                        if (!isInsideDirectory(root, target)) {
                            continue;
                        }
                        if (entry.isDirectory() || name.endsWith("/")) {
                            if (target.exists() && !target.isDirectory()) {
                                throw new IOException("Archive folder conflicts with a file: " + name);
                            }
                            if (!target.exists() && !target.mkdirs()) {
                                throw new IOException("Cannot create " + target);
                            }
                            continue;
                        }
                        if (target.exists() && !target.isFile()) {
                            throw new IOException("Archive entry conflicts with a folder: " + name);
                        }
                        File parent = target.getParentFile();
                        if (parent != null && !parent.exists() && !parent.mkdirs()) {
                            throw new IOException("Cannot create " + parent);
                        }
                        boolean existed = target.isFile();
                        File backup = null;
                        if (existed) {
                            backup = createTempSibling(target);
                            try {
                                Files.copy(target.toPath(), backup.toPath(),
                                        StandardCopyOption.REPLACE_EXISTING);
                            } catch (IOException | RuntimeException e) {
                                FileUtil.deleteFile(backup.getAbsolutePath());
                                throw e;
                            }
                        }
                        File temp;
                        try {
                            temp = createTempSibling(target);
                        } catch (IOException e) {
                            if (backup != null) {
                                FileUtil.deleteFile(backup.getAbsolutePath());
                            }
                            throw e;
                        }
                        try (FileOutputStream output = new FileOutputStream(temp)) {
                            byte[] buffer = new byte[8192];
                            int read;
                            while ((read = zip.read(buffer)) != -1) {
                                totalBytes += read;
                                if (totalBytes > MAX_ZIP_UNCOMPRESSED_BYTES) {
                                    throw new IOException("Archive expands beyond the size limit");
                                }
                                output.write(buffer, 0, read);
                            }
                        } catch (IOException | RuntimeException e) {
                            FileUtil.deleteFile(temp.getAbsolutePath());
                            if (backup != null) {
                                FileUtil.deleteFile(backup.getAbsolutePath());
                            }
                            throw e;
                        }
                        try {
                            commitTempFile(temp, target);
                        } catch (IOException e) {
                            FileUtil.deleteFile(temp.getAbsolutePath());
                            if (backup != null) {
                                FileUtil.deleteFile(backup.getAbsolutePath());
                            }
                            throw e;
                        }
                        if (backup == null) {
                            created.add(target);
                        } else {
                            backups.add(backup);
                            backupTargets.add(target);
                        }
                    }
                } catch (IOException | RuntimeException e) {
                    restoreBackups(backups, backupTargets);
                    for (File file : created) {
                        FileUtil.deleteFile(file.getAbsolutePath());
                    }
                    throw e;
                }
                for (File backup : backups) {
                    FileUtil.deleteFile(backup.getAbsolutePath());
                }
            }
        }
    }

    private static void restoreBackups(List<File> backups, List<File> targets) {
        for (int i = backups.size() - 1; i >= 0; i--) {
            try {
                Files.move(backups.get(i).toPath(), targets.get(i).toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // Leave the backup in place rather than deleting the only remaining copy.
            }
        }
    }

    /** Rejects zip entries whose canonical path escapes the project's web directory. */
    static boolean isInsideDirectory(File root, File target) {
        try {
            String rootPath = root.getCanonicalPath();
            String targetPath = target.getCanonicalPath();
            return targetPath.startsWith(rootPath + File.separator);
        } catch (IOException e) {
            return false;
        }
    }

    private static String sanitizeFileName(String name) {
        String cleaned = name.replace('/', '_').replace('\\', '_').trim();
        if (cleaned.isEmpty() || ".".equals(cleaned) || "..".equals(cleaned)) {
            return "imported";
        }
        return cleaned;
    }

    public static String startPageOrDefault(String scId, WebProjectConfig config) {
        File root = new File(WebProjectConfig.wwwDir(scId));
        String page = config.startPage == null ? "" : config.startPage.trim();
        File configured = resolveInside(root, page);
        if (configured != null && configured.isFile()) {
            return page;
        }
        File defaultIndex = resolveInside(root, "index.html");
        if (defaultIndex != null && defaultIndex.isFile()) {
            return "index.html";
        }
        List<String> files = listFiles(scId);
        for (String file : files) {
            String ext = extensionOf(file);
            if (ext.equals("html") || ext.equals("htm")) {
                return file;
            }
        }
        return "index.html";
    }
}
