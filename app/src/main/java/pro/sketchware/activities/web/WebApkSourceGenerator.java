package pro.sketchware.activities.web;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import pro.sketchware.utility.FileUtil;
import pro.sketchware.workspace.ProjectWorkspaceManager;

/**
 * Turns a {@link WebProjectConfig} into compilable sources: it copies the web files into the APK
 * assets, writes a self-contained {@code MainActivity} hosting a WebView and makes sure the
 * generated manifest can reach the network.
 */
public class WebApkSourceGenerator {

    private static final Pattern MANIFEST_ROOT = Pattern.compile("(<manifest[^>]*>)");
    private static final Pattern APPLICATION_TAG = Pattern.compile("<application([^>]*?)(/?)>");
    private static final Pattern CLEARTEXT_FALSE =
            Pattern.compile("android:usesCleartextTraffic\\s*=\\s*([\"'])false\\1");

    public static void injectIntoWorkspace(String scId, ProjectWorkspaceManager workspace, WebProjectConfig config) {
        if (workspace == null || config == null) {
            return;
        }
        String startUrl;
        if (config.isUrlMode()) {
            try {
                startUrl = WebProjectStore.normalizeUrl(config.url);
                config.url = startUrl;
            } catch (IOException e) {
                throw new IllegalStateException("Invalid web app URL", e);
            }
        } else {
            String page = WebProjectStore.startPageOrDefault(scId, config);
            copyWebFiles(scId, workspace);
            startUrl = "file:///android_asset/www/" + encodePath(page);
        }
        writeMainActivity(workspace, config, startUrl);
        patchManifest(workspace, config);
    }

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    /** Percent-encodes a relative file path so spaces and reserved characters work in a WebView URL. */
    static String encodePath(String path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
        StringBuilder encoded = new StringBuilder(path.length());
        for (byte value : path.getBytes(StandardCharsets.UTF_8)) {
            int c = value & 0xFF;
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '~' || c == '/') {
                encoded.append((char) c);
            } else {
                encoded.append('%').append(HEX[c >> 4]).append(HEX[c & 0x0F]);
            }
        }
        return encoded.toString();
    }

    private static void copyWebFiles(String scId, ProjectWorkspaceManager workspace) {
        File source = new File(WebProjectConfig.wwwDir(scId));
        if (!source.isDirectory()) {
            throw new IllegalStateException("Web project folder is missing: " + source);
        }
        File destination = new File(workspace.assetsPath, "www");
        try {
            copyTree(source, destination, source.getCanonicalPath(), new HashSet<>(), 0);
        } catch (Exception e) {
            throw new IllegalStateException("Could not copy web project files", e);
        }
    }

    private static final int MAX_COPY_DEPTH = 64;

    static void copyTree(File source, File destination, String rootCanonical,
                         Set<String> visited, int depth) throws IOException {
        if (depth > MAX_COPY_DEPTH) {
            return;
        }
        String canonical = source.getCanonicalPath();
        if (!canonical.equals(rootCanonical) && !canonical.startsWith(rootCanonical + File.separator)) {
            return;
        }
        if (!visited.add(canonical)) {
            return;
        }
        if (source.isDirectory()) {
            if (!destination.exists() && !destination.mkdirs()) {
                throw new IOException("Cannot create " + destination);
            }
            File[] children = source.listFiles();
            if (children == null) {
                return;
            }
            for (File child : children) {
                copyTree(child, new File(destination, child.getName()), rootCanonical, visited, depth + 1);
            }
            return;
        }
        File parent = destination.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create " + parent);
        }
        try (FileInputStream input = new FileInputStream(source);
             FileOutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
        }
    }

    private static void writeMainActivity(ProjectWorkspaceManager workspace, WebProjectConfig config, String startUrl) {
        String packageName = workspace.packageName == null ? "" : workspace.packageName.trim();
        File javaDir = (workspace.packageNameAsFolders == null || workspace.packageNameAsFolders.isEmpty())
                ? new File(workspace.javaFilesPath)
                : new File(workspace.javaFilesPath, workspace.packageNameAsFolders);
        FileUtil.makeDir(javaDir.getAbsolutePath());
        FileUtil.writeFile(new File(javaDir, "MainActivity.java").getAbsolutePath(),
                generateMainActivity(packageName, startUrl, config));
    }

    public static String generateMainActivity(String packageName, String startUrl, WebProjectConfig config) {
        boolean fileMode = startUrl != null && startUrl.startsWith("file:///android_asset/");
        return "package " + packageName + ";\n"
                + "\n"
                + "import android.annotation.SuppressLint;\n"
                + "import android.app.Activity;\n"
                + "import android.content.Intent;\n"
                + "import android.graphics.Color;\n"
                + "import android.net.Uri;\n"
                + "import android.os.Bundle;\n"
                + "import android.view.Gravity;\n"
                + "import android.view.KeyEvent;\n"
                + "import android.view.View;\n"
                + "import android.view.ViewGroup;\n"
                + "import android.view.ViewParent;\n"
                + "import android.view.WindowManager;\n"
                + "import android.webkit.WebChromeClient;\n"
                + "import android.webkit.WebSettings;\n"
                + "import android.webkit.WebView;\n"
                + "import android.webkit.WebViewClient;\n"
                + "import android.webkit.WebResourceRequest;\n"
                + "import android.widget.FrameLayout;\n"
                + "import android.widget.ProgressBar;\n"
                + "\n"
                + "public class MainActivity extends Activity {\n"
                + "\n"
                + "    private static final String START_URL = " + javaString(startUrl) + ";\n"
                + "    private static final boolean ALLOW_IN_APP_NAVIGATION = " + config.allowNavigation + ";\n"
                + "    private static final boolean FILE_MODE = " + fileMode + ";\n"
                + "    private static final boolean JAVASCRIPT_ENABLED = " + config.javascriptEnabled + ";\n"
                + "    private static final boolean DOM_STORAGE_ENABLED = " + config.domStorageEnabled + ";\n"
                + "    private static final boolean ZOOM_ENABLED = " + config.zoomEnabled + ";\n"
                + "    private static final boolean KEEP_SCREEN_ON = " + config.keepScreenOn + ";\n"
                + "\n"
                + "    private WebView webView;\n"
                + "    private ProgressBar progressBar;\n"
                + "\n"
                + "    @SuppressLint(\"SetJavaScriptEnabled\")\n"
                + "    @Override\n"
                + "    protected void onCreate(Bundle savedInstanceState) {\n"
                + "        super.onCreate(savedInstanceState);\n"
                + "        FrameLayout root = new FrameLayout(this);\n"
                + "        root.setBackgroundColor(Color.WHITE);\n"
                + "\n"
                + "        webView = new WebView(this);\n"
                + "        webView.setLayoutParams(new FrameLayout.LayoutParams(\n"
                + "                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));\n"
                + "        root.addView(webView);\n"
                + "\n"
                + "        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);\n"
                + "        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(\n"
                + "                ViewGroup.LayoutParams.MATCH_PARENT, (int) (3 * getResources().getDisplayMetrics().density));\n"
                + "        progressParams.gravity = Gravity.TOP;\n"
                + "        progressBar.setLayoutParams(progressParams);\n"
                + "        progressBar.setMax(100);\n"
                + "        root.addView(progressBar);\n"
                + "        setContentView(root);\n"
                + "\n"
                + "        WebSettings settings = webView.getSettings();\n"
                + "        settings.setJavaScriptEnabled(JAVASCRIPT_ENABLED);\n"
                + "        settings.setDomStorageEnabled(DOM_STORAGE_ENABLED);\n"
                + "        settings.setSupportZoom(ZOOM_ENABLED);\n"
                + "        settings.setBuiltInZoomControls(ZOOM_ENABLED);\n"
                + "        settings.setDisplayZoomControls(false);\n"
                + "        settings.setLoadWithOverviewMode(true);\n"
                + "        settings.setUseWideViewPort(true);\n"
                + "        settings.setAllowFileAccess(FILE_MODE);\n"
                + "        settings.setAllowContentAccess(FILE_MODE);\n"
                + "        settings.setAllowFileAccessFromFileURLs(FILE_MODE);\n"
                + "        settings.setAllowUniversalAccessFromFileURLs(FILE_MODE);\n"
                + "        if (KEEP_SCREEN_ON) {\n"
                + "            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);\n"
                + "        }\n"
                + "\n"
                + "        webView.setWebChromeClient(new WebChromeClient() {\n"
                + "            @Override\n"
                + "            public void onProgressChanged(WebView view, int newProgress) {\n"
                + "                progressBar.setProgress(newProgress);\n"
                + "                progressBar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);\n"
                + "            }\n"
                + "        });\n"
                + "        webView.setWebViewClient(new WebViewClient() {\n"
                + "            @Override\n"
                + "            public boolean shouldOverrideUrlLoading(WebView view, String url) {\n"
                + "                return shouldOverrideUrl(url);\n"
                + "            }\n"
                + "\n"
                + "            @Override\n"
                + "            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {\n"
                + "                if (request == null || request.getUrl() == null) {\n"
                + "                    return false;\n"
                + "                }\n"
                + "                String scheme = request.getUrl().getScheme();\n"
                + "                if (!FILE_MODE && (\"file\".equalsIgnoreCase(scheme) || \"content\".equalsIgnoreCase(scheme))) {\n"
                + "                    return true;\n"
                + "                }\n"
                + "                if (!request.isForMainFrame()) {\n"
                + "                    return false;\n"
                + "                }\n"
                + "                return shouldOverrideUrl(request.getUrl().toString());\n"
                + "            }\n"
                + "\n"
                + "            private boolean shouldOverrideUrl(String url) {\n"
                + "                if (url == null) {\n"
                + "                    return false;\n"
                + "                }\n"
                + "                String lower = url.toLowerCase(java.util.Locale.ROOT);\n"
                + "                if (!FILE_MODE && (lower.startsWith(\"file:\") || lower.startsWith(\"content:\"))) {\n"
                + "                    return true;\n"
                + "                }\n"
                + "                boolean internal = lower.startsWith(\"about:\")\n"
                + "                        || lower.startsWith(\"data:\")\n"
                + "                        || lower.startsWith(\"javascript:\")\n"
                + "                        || (FILE_MODE && (lower.startsWith(\"file:\") || lower.startsWith(\"content:\")));\n"
                + "                boolean web = lower.startsWith(\"http://\") || lower.startsWith(\"https://\");\n"
                + "                if (internal || (ALLOW_IN_APP_NAVIGATION && web)) {\n"
                + "                    return false;\n"
                + "                }\n"
                + "                if (!(web || lower.startsWith(\"mailto:\") || lower.startsWith(\"tel:\"))) {\n"
                + "                    return true;\n"
                + "                }\n"
                + "                try {\n"
                + "                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));\n"
                + "                } catch (Exception ignored) {\n"
                + "                }\n"
                + "                return true;\n"
                + "            }\n"
                + "\n"
                + "            @Override\n"
                + "            public void onPageFinished(WebView view, String url) {\n"
                + "                progressBar.setVisibility(View.GONE);\n"
                + "            }\n"
                + "        });\n"
                + "        if (savedInstanceState != null) {\n"
                + "            webView.restoreState(savedInstanceState);\n"
                + "        } else {\n"
                + "            webView.loadUrl(START_URL);\n"
                + "        }\n"
                + "    }\n"
                + "\n"
                + "    @Override\n"
                + "    protected void onSaveInstanceState(Bundle outState) {\n"
                + "        super.onSaveInstanceState(outState);\n"
                + "        if (webView != null) {\n"
                + "            webView.saveState(outState);\n"
                + "        }\n"
                + "    }\n"
                + "\n"
                + "    @Override\n"
                + "    protected void onPause() {\n"
                + "        if (webView != null) {\n"
                + "            webView.onPause();\n"
                + "        }\n"
                + "        super.onPause();\n"
                + "    }\n"
                + "\n"
                + "    @Override\n"
                + "    protected void onResume() {\n"
                + "        super.onResume();\n"
                + "        if (webView != null) {\n"
                + "            webView.onResume();\n"
                + "        }\n"
                + "    }\n"
                + "\n"
                + "    @Override\n"
                + "    public boolean onKeyDown(int keyCode, KeyEvent event) {\n"
                + "        if (keyCode == KeyEvent.KEYCODE_BACK && webView != null && webView.canGoBack()) {\n"
                + "            webView.goBack();\n"
                + "            return true;\n"
                + "        }\n"
                + "        return super.onKeyDown(keyCode, event);\n"
                + "    }\n"
                + "\n"
                + "    @Override\n"
                + "    protected void onDestroy() {\n"
                + "        if (webView != null) {\n"
                + "            ViewParent parent = webView.getParent();\n"
                + "            if (parent instanceof ViewGroup) {\n"
                + "                ((ViewGroup) parent).removeView(webView);\n"
                + "            }\n"
                + "            webView.stopLoading();\n"
                + "            webView.loadUrl(\"about:blank\");\n"
                + "            webView.clearHistory();\n"
                + "            webView.removeAllViews();\n"
                + "            webView.destroy();\n"
                + "            webView = null;\n"
                + "        }\n"
                + "        super.onDestroy();\n"
                + "    }\n"
                + "}\n";
    }

    private static void patchManifest(ProjectWorkspaceManager workspace, WebProjectConfig config) {
        String path = workspace.androidManifestPath;
        if (path == null || !new File(path).isFile()) {
            return;
        }
        boolean cleartextNeeded = config.isUrlMode()
                && config.url != null
                && config.url.toLowerCase(java.util.Locale.ROOT).startsWith("http://");
        FileUtil.writeFile(path, patchManifestXml(FileUtil.readFile(path), cleartextNeeded));
    }

    static String patchManifestXml(String xml, boolean cleartextNeeded) {
        if (!xml.contains("android.permission.INTERNET")) {
            Matcher matcher = MANIFEST_ROOT.matcher(xml);
            if (matcher.find()) {
                xml = matcher.replaceFirst(Matcher.quoteReplacement(matcher.group(1)
                        + "\n    <uses-permission android:name=\"android.permission.INTERNET\"/>"));
            }
        }
        if (cleartextNeeded) {
            Matcher falseFlag = CLEARTEXT_FALSE.matcher(xml);
            if (falseFlag.find()) {
                String quote = falseFlag.group(1);
                xml = xml.substring(0, falseFlag.start())
                        + "android:usesCleartextTraffic=" + quote + "true" + quote
                        + xml.substring(falseFlag.end());
            } else if (!xml.contains("usesCleartextTraffic")) {
                Matcher matcher = APPLICATION_TAG.matcher(xml);
                if (matcher.find()) {
                    String closing = "/".equals(matcher.group(2)) ? "/>" : ">";
                    xml = matcher.replaceFirst(Matcher.quoteReplacement(
                            "<application" + matcher.group(1)
                                    + " android:usesCleartextTraffic=\"true\"" + closing));
                }
            }
        }
        return xml;
    }

    private static String javaString(String value) {
        if (value == null) {
            return "\"\"";
        }
        StringBuilder builder = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) {
                case '\\' -> builder.append("\\\\");
                case '"' -> builder.append("\\\"");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> builder.append(c);
            }
        }
        return builder.append('"').toString();
    }
}
