package pro.sketchware.activities.web;

import android.content.Context;
import android.net.Uri;

import androidx.documentfile.provider.DocumentFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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

    public static final String[] TEXT_EXTENSIONS = {
            "html", "htm", "css", "js", "json", "svg", "txt", "md", "xml", "webmanifest"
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

        if (config.settings == null) {
            config.settings = WebAppSettings.defaults();
        }
        config.settings.normalize();
        config.settings.identity.appName = appName;
        config.settings.identity.packageName = packageName;
        config.settings.links.allowInAppNavigation = config.allowNavigation;
        config.settings.identity.versionCode = 1;
        config.settings.identity.versionName = "1.0";
        if (config.isUrlMode() && config.url != null) {
            try {
                String host = new java.net.URI(config.url).getHost();
                if (host != null && !host.isEmpty() && config.settings.links.allowedHosts.isEmpty()) {
                    config.settings.links.allowedHosts.add(host);
                }
            } catch (Exception ignored) {
            }
        }
        if (hasIcon) {
            try {
                config.settings.icon.storedPath = WebMediaStore.storeFromFile(scId, new File(iconPath), "icon");
                config.settings.icon.mode = WebAppSettings.ICON_CUSTOM;
            } catch (Exception ignored) {
            }
        }

        RecentProjectsRegistry.a(scId, data);
        WorkspacePathManager.a(context, scId);

        File wwwDir = new File(WebProjectConfig.wwwDir(scId));
        if (!wwwDir.exists() && !wwwDir.mkdirs()) {
            throw new IOException("Could not create " + wwwDir.getAbsolutePath());
        }
        if (config.isUrlMode()) {
            config.url = normalizeUrl(config.url);
        } else {
            writeStarterFiles(scId, appName);
        }
        config.save(scId);

        if (hasIcon) {
            File iconDir = new File(WorkspacePathManager.e(), scId);
            if (iconDir.exists() || iconDir.mkdirs()) {
                FileUtil.resizeBitmapFileToSquare(iconPath, new File(iconDir, "icon.png").getAbsolutePath(), 512);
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
            String host = new URI(url).getHost();
            if (host == null || host.isEmpty()) {
                throw new IOException("URL has no host");
            }
        } catch (URISyntaxException e) {
            throw new IOException("Malformed URL: " + url);
        }
        return url;
    }

    static String normalizePackage(String requested, String scId) throws IOException {
        String pkg = requested == null ? "" : requested.trim().toLowerCase(Locale.ROOT);
        if (pkg.isEmpty()) {
            return "com.webapp.app" + scId;
        }
        if (!PACKAGE_PATTERN.matcher(pkg).matches()) {
            throw new IOException("Invalid package name: " + requested);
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
        collectFiles(root, root, result);
        Collections.sort(result);
        return result;
    }

    private static void collectFiles(File root, File dir, List<String> out) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectFiles(root, child, out);
            } else {
                out.add(root.toURI().relativize(child.toURI()).getPath());
            }
        }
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
        return FileUtil.readFile(new File(WebProjectConfig.wwwDir(scId), relativePath).getAbsolutePath());
    }

    public static void writeFile(String scId, String relativePath, String content) {
        File target = new File(WebProjectConfig.wwwDir(scId), relativePath);
        File parent = target.getParentFile();
        if (parent != null) {
            FileUtil.makeDir(parent.getAbsolutePath());
        }
        FileUtil.writeFile(target.getAbsolutePath(), content);
    }

    public static void deleteFile(String scId, String relativePath) {
        File target = new File(WebProjectConfig.wwwDir(scId), relativePath);
        if (target.isDirectory()) {
            FileUtil.deleteFile(target.getAbsolutePath());
        } else if (target.exists()) {
            FileUtil.deleteFile(target.getAbsolutePath());
        }
    }

    public static void createFile(String scId, String relativePath) {
        writeFile(scId, relativePath, isTextFile(relativePath) ? "" : "");
    }

    /** Copies a single picked document into the web folder. Returns its relative path. */
    public static String importUri(Context context, String scId, Uri uri, String displayName) throws IOException {
        String name = sanitizeFileName(displayName == null ? "imported" : displayName);
        if (name.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            importZip(context, scId, uri);
            return "";
        }
        File target = new File(WebProjectConfig.wwwDir(scId), name);
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             FileOutputStream output = new FileOutputStream(target)) {
            if (input == null) {
                throw new IOException("Cannot read " + uri);
            }
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
        }
        return name;
    }

    public static void importZip(Context context, String scId, Uri uri) throws IOException {
        File root = new File(WebProjectConfig.wwwDir(scId));
        InputStream input = context.getContentResolver().openInputStream(uri);
        if (input == null) {
            throw new IOException("Cannot read " + uri);
        }
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("/") || name.startsWith("__MACOSX/") || name.contains("../")) {
                    continue;
                }
                File target = new File(root, name);
                String rootPath = root.getCanonicalPath() + File.separator;
                if (!target.getCanonicalPath().startsWith(rootPath)) {
                    continue;
                }
                if (entry.isDirectory()) {
                    FileUtil.makeDir(target.getAbsolutePath());
                    continue;
                }
                File parent = target.getParentFile();
                if (parent != null) {
                    FileUtil.makeDir(parent.getAbsolutePath());
                }
                try (FileOutputStream output = new FileOutputStream(target)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = zip.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                }
            }
        }
    }

    /** Checks an archive before creating a project so an empty ZIP does not leave a broken project. */
    public static boolean zipContainsHtml(Context context, Uri uri) throws IOException {
        InputStream input = context.getContentResolver().openInputStream(uri);
        if (input == null) {
            throw new IOException("Cannot read " + uri);
        }
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName().toLowerCase(Locale.ROOT);
                if (!entry.isDirectory() && (name.endsWith(".html") || name.endsWith(".htm"))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Checks a selected folder before creating a project. */
    public static boolean folderContainsHtml(Context context, Uri uri) throws IOException {
        DocumentFile root = treeRoot(context, uri);
        return folderContainsHtml(root, 0);
    }

    private static boolean folderContainsHtml(DocumentFile directory, int depth) {
        if (depth > 32) {
            return false;
        }
        DocumentFile[] children;
        try {
            children = directory.listFiles();
        } catch (RuntimeException e) {
            return false;
        }
        for (DocumentFile child : children) {
            String name = child.getName();
            if (!isSafeDocumentName(name)) {
                continue;
            }
            if (child.isDirectory()) {
                if (folderContainsHtml(child, depth + 1)) {
                    return true;
                }
            } else if (child.isFile()
                    && (name.toLowerCase(Locale.ROOT).endsWith(".html")
                    || name.toLowerCase(Locale.ROOT).endsWith(".htm"))) {
                return true;
            }
        }
        return false;
    }

    /** Copies a selected folder tree into the project's {@code www} directory. */
    public static int importFolder(Context context, String scId, Uri uri) throws IOException {
        DocumentFile root = treeRoot(context, uri);
        File targetRoot = new File(WebProjectConfig.wwwDir(scId));
        if (!targetRoot.exists() && !targetRoot.mkdirs()) {
            throw new IOException("Could not create " + targetRoot.getAbsolutePath());
        }
        return copyFolder(context, root, targetRoot, 0);
    }

    private static int copyFolder(Context context, DocumentFile directory, File target,
                                  int depth) throws IOException {
        if (depth > 32) {
            throw new IOException("Folder nesting is too deep");
        }
        DocumentFile[] children;
        try {
            children = directory.listFiles();
        } catch (RuntimeException e) {
            throw new IOException("Cannot read " + directory.getUri(), e);
        }
        int copied = 0;
        String parentPath = target.getCanonicalPath();
        for (DocumentFile child : children) {
            String name = child.getName();
            if (!isSafeDocumentName(name)) {
                continue;
            }
            File destination = new File(target, name);
            String destinationPath = destination.getCanonicalPath();
            if (!destinationPath.startsWith(parentPath + File.separator)) {
                continue;
            }
            if (child.isDirectory()) {
                FileUtil.makeDir(destinationPath);
                copied += copyFolder(context, child, destination, depth + 1);
            } else if (child.isFile()) {
                File parent = destination.getParentFile();
                if (parent != null) {
                    FileUtil.makeDir(parent.getAbsolutePath());
                }
                copyDocument(context, child, destination);
                copied++;
            }
        }
        return copied;
    }

    private static DocumentFile treeRoot(Context context, Uri uri) throws IOException {
        DocumentFile root;
        try {
            root = DocumentFile.fromTreeUri(context, uri);
        } catch (RuntimeException e) {
            throw new IOException("Cannot read " + uri, e);
        }
        if (root == null || !root.isDirectory()) {
            throw new IOException("Cannot read " + uri);
        }
        return root;
    }

    private static void copyDocument(Context context, DocumentFile file, File target)
            throws IOException {
        try (InputStream input = context.getContentResolver().openInputStream(file.getUri());
             FileOutputStream output = new FileOutputStream(target)) {
            if (input == null) {
                throw new IOException("Cannot read " + file.getUri());
            }
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
        }
    }

    static boolean isSafeDocumentName(String name) {
        return name != null && !name.isEmpty() && !name.equals(".") && !name.equals("..")
                && !name.startsWith(".") && !name.contains("/") && !name.contains("\\");
    }

    private static String sanitizeFileName(String name) {
        String cleaned = name.replace('/', '_').replace('\\', '_').trim();
        return cleaned.isEmpty() ? "imported" : cleaned;
    }

    /** First HTML page in the project, preferring a root index page. */
    public static String firstHtmlPage(String scId) {
        String fallback = null;
        int fallbackDepth = Integer.MAX_VALUE;
        for (String file : listFiles(scId)) {
            String extension = extensionOf(file);
            if (!extension.equals("html") && !extension.equals("htm")) {
                continue;
            }
            int slash = file.lastIndexOf('/');
            String name = slash >= 0 ? file.substring(slash + 1) : file;
            int depth = slash < 0 ? 0 : (int) file.chars().filter(c -> c == '/').count();
            if (name.equalsIgnoreCase("index.html") || name.equalsIgnoreCase("index.htm")) {
                if (depth == 0) {
                    return file;
                }
                if (fallback == null || depth < fallbackDepth) {
                    fallback = file;
                    fallbackDepth = depth;
                }
            } else if (fallback == null || depth < fallbackDepth) {
                fallback = file;
                fallbackDepth = depth;
            }
        }
        return fallback;
    }

    public static String startPageOrDefault(String scId, WebProjectConfig config) {
        String page = config.startPage == null ? "" : config.startPage.trim().replace('\\', '/');
        while (page.startsWith("/")) {
            page = page.substring(1);
        }
        if (!page.isEmpty() && !page.contains("..")
                && new File(WebProjectConfig.wwwDir(scId), page).isFile()) {
            return page;
        }
        String first = firstHtmlPage(scId);
        return first == null ? "index.html" : first;
    }
}
