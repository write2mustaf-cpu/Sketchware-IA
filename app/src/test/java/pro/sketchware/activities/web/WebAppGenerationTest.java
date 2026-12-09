package pro.sketchware.activities.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

public class WebAppGenerationTest {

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

        for (String invalid : Arrays.asList("", "   ", "ftp://example.com", "javascript:alert(1)")) {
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
