package pro.sketchware.activities.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

public class WebAppGenerationTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private static final String MANIFEST = """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.app">
                <application android:label="Demo" android:theme="@style/AppTheme">
                    <activity android:name=".MainActivity" android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN"/>
                            <category android:name="android.intent.category.LAUNCHER"/>
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
            """;

    @Test
    public void urlModeActivityCompiles() throws Exception {
        WebProjectConfig config = new WebProjectConfig();
        config.mode = WebProjectConfig.MODE_URL;
        config.url = "https://example.com/path?a=1";
        config.allowNavigation = true;

        String source = WebApkSourceGenerator.generateMainActivity("com.example.app", config.url, config);

        assertTrue(source.contains("package com.example.app;"));
        assertTrue(source.contains("START_URL = \"https://example.com/path?a=1\""));
        assertTrue(source.contains("ALLOW_IN_APP_NAVIGATION = true"));
        assertTrue(source.contains("FILE_MODE = false"));
        assertTrue(source.contains("settings.setAllowFileAccess(FILE_MODE)"));
        assertTrue(source.contains("settings.setAllowContentAccess(FILE_MODE)"));
        assertTrue(source.contains("settings.setAllowUniversalAccessFromFileURLs(FILE_MODE)"));
        assertTrue(source.contains("if (!FILE_MODE && (lower.startsWith(\"file:\")"));
        assertTrue(source.contains("shouldOverrideUrlLoading(WebView view, WebResourceRequest request)"));
        assertTrue(source.contains("request.isForMainFrame()"));
        assertTrue(source.contains("ALLOW_IN_APP_NAVIGATION && web"));
        assertTrue(source.contains("lower.startsWith(\"mailto:\")"));
        assertTrue(source.contains("webView.removeAllViews()"));
        compile("com/example/app/MainActivity.java", source);
    }

    @Test
    public void fileModeActivityCompilesAndUsesAssetUrl() throws Exception {
        WebProjectConfig config = new WebProjectConfig();
        config.mode = WebProjectConfig.MODE_CODE;
        config.zoomEnabled = false;

        String startUrl = "file:///android_asset/www/index.html";
        String source = WebApkSourceGenerator.generateMainActivity("com.example.app", startUrl, config);

        assertTrue(source.contains("START_URL = \"file:///android_asset/www/index.html\""));
        assertTrue(source.contains("FILE_MODE = true"));
        assertTrue(source.contains("settings.setAllowUniversalAccessFromFileURLs(FILE_MODE)"));
        assertTrue(source.contains("ZOOM_ENABLED = false"));
        compile("com/example/app/MainActivity.java", source);
    }

    @Test
    public void activityEscapesSpecialCharacters() throws Exception {
        WebProjectConfig config = new WebProjectConfig();
        config.mode = WebProjectConfig.MODE_URL;
        String url = "https://example.com/a\"b\\c";

        String source = WebApkSourceGenerator.generateMainActivity("com.example.app", url, config);

        assertTrue(source.contains("START_URL = \"https://example.com/a\\\"b\\\\c\""));
        compile("com/example/app/MainActivity.java", source);
    }

    @Test
    public void manifestGetsInternetPermissionAndCleartextFlag() {
        String patched = WebApkSourceGenerator.patchManifestXml(MANIFEST, true);

        assertTrue(patched.contains("<uses-permission android:name=\"android.permission.INTERNET\"/>"));
        assertTrue(patched.contains("android:usesCleartextTraffic=\"true\""));
        assertTrue(patched.contains("<activity android:name=\".MainActivity\" android:exported=\"true\">"));
    }

    @Test
    public void manifestPatchIsIdempotentAndSkipsCleartextForHttps() {
        String https = WebApkSourceGenerator.patchManifestXml(MANIFEST, false);
        assertTrue(https.contains("android.permission.INTERNET"));
        assertFalse(https.contains("usesCleartextTraffic"));

        String twice = WebApkSourceGenerator.patchManifestXml(https, false);
        assertEquals(1, countOccurrences(twice, "android.permission.INTERNET"));
    }

    @Test
    public void manifestUpgradesSingleQuotedFalseCleartextFlag() {
        String manifest = MANIFEST.replace("android:theme=\"@style/AppTheme\"",
                "android:usesCleartextTraffic='false' android:theme=\"@style/AppTheme\"");

        String patched = WebApkSourceGenerator.patchManifestXml(manifest, true);

        assertTrue(patched.contains("android:usesCleartextTraffic='true'"));
        assertFalse(patched.contains("usesCleartextTraffic='false'"));
    }

    @Test
    public void manifestAddsCleartextFlagToSelfClosingApplication() {
        String manifest = "<?xml version=\"1.0\"?>\n"
                + "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"com.example.app\">\n"
                + "    <application android:label=\"Demo\"/>\n"
                + "</manifest>\n";

        String patched = WebApkSourceGenerator.patchManifestXml(manifest, true);

        assertTrue(patched.contains("android:usesCleartextTraffic=\"true\"/>"));
        assertFalse(patched.contains("/ android:usesCleartextTraffic"));
    }

    @Test
    public void manifestUpgradesExistingFalseCleartextFlag() {
        String manifest = MANIFEST.replace("android:theme=\"@style/AppTheme\"",
                "android:usesCleartextTraffic=\"false\" android:theme=\"@style/AppTheme\"");

        String patched = WebApkSourceGenerator.patchManifestXml(manifest, true);

        assertTrue(patched.contains("android:usesCleartextTraffic=\"true\""));
        assertFalse(patched.contains("android:usesCleartextTraffic=\"false\""));
    }

    @Test
    public void configJsonRoundTripKeepsEverySetting() {
        WebProjectConfig config = new WebProjectConfig();
        config.mode = WebProjectConfig.MODE_URL;
        config.url = "https://example.com";
        config.startPage = "home.html";
        config.appName = "My App";
        config.packageName = "com.example.myapp";
        config.allowNavigation = true;
        config.javascriptEnabled = false;
        config.domStorageEnabled = false;
        config.zoomEnabled = false;
        config.keepScreenOn = true;

        WebProjectConfig restored = WebProjectConfig.fromJson(config.toJson());

        assertEquals(config.mode, restored.mode);
        assertEquals(config.url, restored.url);
        assertEquals(config.startPage, restored.startPage);
        assertEquals(config.appName, restored.appName);
        assertEquals(config.packageName, restored.packageName);
        assertEquals(config.allowNavigation, restored.allowNavigation);
        assertEquals(config.javascriptEnabled, restored.javascriptEnabled);
        assertEquals(config.domStorageEnabled, restored.domStorageEnabled);
        assertEquals(config.zoomEnabled, restored.zoomEnabled);
        assertEquals(config.keepScreenOn, restored.keepScreenOn);
    }

    @Test
    public void configRejectsUnsafeStoredUrls() {
        WebProjectConfig restored = WebProjectConfig.fromJson(
                "{\"mode\":\"url\",\"url\":\"javascript:alert(1)\"}");
        assertEquals("", restored.url);

        WebProjectConfig fileUrl = WebProjectConfig.fromJson(
                "{\"mode\":\"url\",\"url\":\"file:///sdcard/secret.txt\"}");
        assertEquals("", fileUrl.url);
    }

    @Test
    public void configFallsBackToDefaultsOnBrokenJson() {
        WebProjectConfig restored = WebProjectConfig.fromJson("not json at all");

        assertEquals(WebProjectConfig.MODE_CODE, restored.mode);
        assertEquals("index.html", restored.startPage);
        assertTrue(restored.javascriptEnabled);
    }

    @Test
    public void urlNormalizationAcceptsHostsAndRejectsOtherSchemes() throws Exception {
        assertEquals("https://example.com", WebProjectStore.normalizeUrl("example.com"));
        assertEquals("http://example.com", WebProjectStore.normalizeUrl("  http://example.com "));
        assertEquals("https://example.com/a", WebProjectStore.normalizeUrl("https://example.com/a"));
        assertEquals("https://example.com:8443", WebProjectStore.normalizeUrl("https://example.com:8443"));
        assertEquals("http://[::1]:8080/a", WebProjectStore.normalizeUrl("http://[::1]:8080/a"));

        for (String invalid : Arrays.asList("", "   ", "ftp://example.com", "javascript:alert(1)",
                "https://example.com:0", "https://example.com:70000",
                "https://example.com:abc", "https://example.com:999999999999",
                "https://example.com:")) {
            try {
                WebProjectStore.normalizeUrl(invalid);
                fail("Expected rejection of: " + invalid);
            } catch (Exception expected) {
                // expected
            }
        }
    }

    @Test
    public void packageNameIsGeneratedOrValidated() throws Exception {
        assertEquals("com.webapp.app600", WebProjectStore.normalizePackage("", "600"));
        assertEquals("com.example.myapp", WebProjectStore.normalizePackage("com.example.MyApp", "600"));
        try {
            WebProjectStore.normalizePackage("Invalid Package", "600");
            fail("Expected invalid package to be rejected");
        } catch (Exception expected) {
            // expected
        }
        assertThrows(IOException.class,
                () -> WebProjectStore.normalizePackage("com.example.new", "600"));
        assertThrows(IOException.class,
                () -> WebProjectStore.normalizePackage("com.example._", "600"));
    }

    @Test
    public void newFilePathsRejectDirectoriesAndDotSegments() {
        assertTrue(WebProjectStore.isValidNewFilePath("index.html"));
        assertTrue(WebProjectStore.isValidNewFilePath("pages/about.html"));
        assertTrue(WebProjectStore.isValidNewFilePath(".env"));

        for (String invalid : Arrays.asList(null, "", " ", ".", "..", "./index.html", "pages/../index.html",
                "pages/", "/index.html", "pages//about.html")) {
            assertFalse("Expected rejection of: " + invalid, WebProjectStore.isValidNewFilePath(invalid));
        }
    }

    @Test
    public void textFileDetectionCoversWebSourcesAndDotfiles() {
        assertTrue(WebProjectStore.isTextFile("index.html"));
        assertTrue(WebProjectStore.isTextFile("app.ts"));
        assertTrue(WebProjectStore.isTextFile(".env"));
        assertTrue(WebProjectStore.isTextFile(".gitignore"));
        assertFalse(WebProjectStore.isTextFile("logo.png"));
    }

    @Test
    public void urlNormalizationRejectsNonWebSchemes() {
        for (String invalid : Arrays.asList("intent://scan/#Intent;end", "file:///sdcard/a.html",
                "data:text/html,<h1>x</h1>", "content://com.example/file", "mailto:a@example.com")) {
            try {
                WebProjectStore.normalizeUrl(invalid);
                fail("Expected rejection of: " + invalid);
            } catch (Exception expected) {
                // expected
            }
        }
    }

    @Test
    public void relativePathsKeepSpacesAndNestedFolders() throws Exception {
        File root = tempFolder.newFolder("www");
        File pages = new File(root, "pages");
        assertTrue(pages.mkdirs());
        File child = new File(pages, "my page.html");
        assertTrue(child.createNewFile());

        assertEquals("pages/my page.html", WebProjectStore.toRelativePath(root, child));
        assertNull(WebProjectStore.toRelativePath(root, new File(root.getParentFile(), "outside.html")));
    }

    @Test
    public void zipEntryGuardRejectsPathsOutsideWebDirectory() throws Exception {
        File root = tempFolder.newFolder("www_zip");

        assertTrue(WebProjectStore.isInsideDirectory(root, new File(root, "index.html")));
        assertTrue(WebProjectStore.isInsideDirectory(root, new File(root, "pages/app.js")));
        assertFalse(WebProjectStore.isInsideDirectory(root, root));
        assertFalse(WebProjectStore.isInsideDirectory(root, new File(root, "../escape.html")));
        assertFalse(WebProjectStore.isInsideDirectory(root, new File(root.getParentFile(), "escape.html")));
    }

    @Test
    public void projectPathsCannotEscapeWebDirectory() throws Exception {
        File root = tempFolder.newFolder("www_paths");
        File safe = WebProjectStore.resolveInside(root, "pages/index.html");
        assertTrue(WebProjectStore.isInsideDirectory(root, safe));

        assertNull(WebProjectStore.resolveInside(root, "../escape.html"));
        assertNull(WebProjectStore.resolveInside(root, "pages/../../escape.html"));
        assertNull(WebProjectStore.resolveInside(root, ""));
        assertNull(WebProjectStore.resolveInside(root, "."));
        assertNull(WebProjectStore.resolveInside(root, "pages/.."));
        assertNull(WebProjectStore.resolveInside(root, null));
    }

    @Test
    public void assetPathsArePercentEncoded() {
        assertEquals("", WebApkSourceGenerator.encodePath(null));
        assertEquals("", WebApkSourceGenerator.encodePath(""));
        assertEquals("index.html", WebApkSourceGenerator.encodePath("index.html"));
        assertEquals("my%20page.html", WebApkSourceGenerator.encodePath("my page.html"));
        assertEquals("pages/a%20b.html", WebApkSourceGenerator.encodePath("pages/a b.html"));
        assertEquals("a%23b.html", WebApkSourceGenerator.encodePath("a#b.html"));
        assertEquals("a%3Fb.html", WebApkSourceGenerator.encodePath("a?b.html"));
        assertEquals("100%25.html", WebApkSourceGenerator.encodePath("100%.html"));
        assertEquals("caf%C3%A9.html", WebApkSourceGenerator.encodePath("café.html"));
    }

    @Test
    public void webAssetCopySkipsEscapingSymlinksAndCycles() throws Exception {
        File source = tempFolder.newFolder("copy_source");
        File destination = tempFolder.newFolder("copy_destination");
        File outside = tempFolder.newFile("copy_outside.txt");
        Files.writeString(new File(source, "index.html").toPath(), "<html></html>");
        Files.writeString(outside.toPath(), "secret");
        try {
            Files.createSymbolicLink(new File(source, "outside.txt").toPath(), outside.toPath());
            Files.createSymbolicLink(new File(source, "loop").toPath(), source.toPath());
        } catch (UnsupportedOperationException | IOException e) {
            Assume.assumeNoException("Filesystem does not support symlinks", e);
        }

        WebApkSourceGenerator.copyTree(source, destination, source.getCanonicalPath(), new HashSet<>(), 0);

        assertTrue(new File(destination, "index.html").isFile());
        assertFalse(new File(destination, "outside.txt").exists());
        assertFalse(new File(destination, "loop").exists());
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }

    private static void compile(String relativePath, String source) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            return;
        }
        File output = Files.createTempDirectory("webapp-src").toFile();

        List<String> options = new ArrayList<>();
        options.add("-classpath");
        options.add(System.getProperty("java.class.path"));
        options.add("-d");
        options.add(output.getAbsolutePath());

        SimpleJavaFileObject unit = new SimpleJavaFileObject(
                java.net.URI.create("string:///" + relativePath), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };

        java.io.StringWriter errors = new java.io.StringWriter();
        boolean success = compiler.getTask(errors, null, null, options, null, List.of(unit)).call();
        if (!success) {
            throw new AssertionError("Generated source does not compile:\n"
                    + errors.toString().lines().collect(Collectors.joining("\n")) + "\n" + source);
        }
    }
}
