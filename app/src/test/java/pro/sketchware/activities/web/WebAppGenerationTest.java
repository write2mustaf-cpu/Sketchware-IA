package pro.sketchware.activities.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import pro.sketchware.activities.web.gen.WebActivationBuilder;
import pro.sketchware.activities.web.gen.WebPopupBuilder;
import pro.sketchware.activities.web.gen.WebSourceBuilder;

public class WebAppGenerationTest {

    private static final String MANIFEST = """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.app">
                <application android:label="Demo" android:icon="@mipmap/ic_launcher" android:theme="@style/AppTheme">
                    <activity android:name=".MainActivity" android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN"/>
                            <category android:name="android.intent.category.LAUNCHER"/>
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
            """;

    private static final Path TEMPLATE =
            Path.of("src/main/assets/web_templates/MainActivity.java.tpl");

    @Test
    public void templateIsCompleteAndUsesPackagePlaceholder() throws Exception {
        String template = Files.readString(TEMPLATE);
        assertTrue(template.contains("{{PACKAGE}}"));
        assertTrue(template.contains("class MainActivity extends"));
        assertTrue(template.contains("package {{PACKAGE}};"));

        String source = template.replace("{{PACKAGE}}", "com.example.app");
        assertFalse(source.contains("{{"));
        assertEquals(balanceOf(source), 0);
    }

    @Test
    public void templateWiresEveryGeneratedFeature() throws Exception {
        String template = Files.readString(TEMPLATE);
        for (String required : List.of(
                "WebConfig.START_URL", "WebConfig.ACTIVATION_ENABLED", "WebConfig.POPUP_ENABLED",
                "WebConfig.MUSIC_ENABLED", "WebConfig.DEEP_LINK_HOST", "WebConfig.INJECT_CSS",
                "new WebPopup(", "new WebActivation(", "new WebMusicPlayer(",
                "activation.json", "web_splash", "WebView", "onBackPressed",
                "ALLOWED_HOSTS", "EXTERNAL_MODE", "BACK_BEHAVIOR")) {
            assertTrue("template is missing " + required, template.contains(required));
        }
    }

    @Test
    public void templateDoesNotReferenceMissingResources() throws Exception {
        String template = Files.readString(TEMPLATE);
        assertTrue(template.contains("getIdentifier("));
        assertFalse(template.contains("R.layout."));
    }

    @Test
    public void webConfigContainsStartUrlAndSettings() {
        WebAppSettings settings = WebAppSettings.defaults();
        settings.identity.appName = "Demo";
        settings.engine.javascript = true;
        settings.engine.textZoom = 120;
        settings.links.allowedHosts.add("example.com");
        settings.links.deepLinkHost = "example.com";
        settings.injection.css = "body { color: red; }";

        String source = WebSourceBuilder.webConfig(settings, "https://example.com/a\"b");

        assertTrue(source.contains("public final class WebConfig"));
        assertTrue(source.contains("START_URL = \"https://example.com/a\\\"b\""));
        assertTrue(source.contains("ALLOWED_HOSTS = new String[]{\"example.com\"}"));
        assertTrue(source.contains("DEEP_LINK_HOST = \"example.com\""));
        assertTrue(source.contains("INJECT_CSS = \"body { color: red; }\""));
        assertEquals(0, balanceOf(source));
    }

    @Test
    public void popupConfigReflectsPopupSettings() {
        WebAppSettings settings = WebAppSettings.defaults();
        settings.popup.enabled = true;
        settings.popup.title = "New update";
        settings.popup.content = "Tap to install";
        settings.popup.buttonText = "Update";
        settings.popup.widthPercent = 88;
        settings.popup.cornerRadiusDp = 22;

        String source = WebPopupBuilder.popupConfig("com.example.app", settings, false, true);

        assertTrue(source.contains("public final class PopupConfig"));
        assertTrue(source.contains("ENABLED = true"));
        assertTrue(source.contains("TITLE = \"New update\""));
        assertTrue(source.contains("WIDTH_PERCENT = 88"));
        assertTrue(source.contains("CORNER_RADIUS = 22"));
        assertTrue(source.contains("HAS_IMAGE = true"));
        assertTrue(source.contains("HAS_ICON = false"));
        assertEquals(0, balanceOf(source));
        assertEquals(0, balanceOf(WebPopupBuilder.popup("com.example.app")));
    }

    @Test
    public void activationBuilderHandlesCodesAndServerMode() {
        String source = WebActivationBuilder.activation("com.example.app");
        assertTrue(source.contains("public class WebActivation"));
        assertTrue(source.contains("activation.json"));
        assertTrue(source.contains("ACTIVATION_URL"));
        assertEquals(0, balanceOf(source));
        assertEquals(0, balanceOf(WebSourceBuilder.musicPlayer("com.example.app")));
    }

    @Test
    public void manifestGetsPermissionsIconThemeAndDeepLink() {
        WebAppSettings settings = WebAppSettings.defaults();
        settings.identity.orientation = WebAppSettings.ORIENTATION_PORTRAIT;
        settings.links.deepLinks = true;
        settings.links.deepLinkHost = "example.com";
        settings.permissions.camera = true;
        settings.permissions.notifications = true;

        String patched = WebApkSourceGenerator.patchManifestXml(MANIFEST, settings, true);

        assertTrue(patched.contains("<uses-permission android:name=\"android.permission.INTERNET\"/>"));
        assertTrue(patched.contains("android.permission.CAMERA"));
        assertTrue(patched.contains("android.permission.POST_NOTIFICATIONS"));
        assertTrue(patched.contains("android:usesCleartextTraffic=\"true\""));
        assertTrue(patched.contains("android:icon=\"@mipmap/ic_launcher_web\""));
        assertTrue(patched.contains("android:theme=\"@style/WebAppTheme\""));
        assertTrue(patched.contains("android:screenOrientation=\"portrait\""));
        assertTrue(patched.contains("android:host=\"example.com\""));
        assertTrue(patched.contains("android:launchMode=\"singleTop\""));
    }

    @Test
    public void manifestPatchIsIdempotentAndSkipsCleartextForHttps() {
        WebAppSettings settings = WebAppSettings.defaults();
        String https = WebApkSourceGenerator.patchManifestXml(MANIFEST, settings, false);
        assertTrue(https.contains("android.permission.INTERNET"));
        assertFalse(https.contains("usesCleartextTraffic"));

        String twice = WebApkSourceGenerator.patchManifestXml(https, settings, false);
        assertEquals(1, countOccurrences(twice, "android.permission.INTERNET"));
        assertEquals(1, countOccurrences(twice, "android:theme=\"@style/WebAppTheme\""));
        assertEquals(1, countOccurrences(twice, "android:icon=\"@mipmap/ic_launcher_web\""));
    }

    @Test
    public void manifestWithoutDeepLinksKeepsActivitySimple() {
        WebAppSettings settings = WebAppSettings.defaults();
        settings.links.deepLinks = false;
        settings.identity.orientation = WebAppSettings.ORIENTATION_AUTO;

        String patched = WebApkSourceGenerator.patchManifestXml(MANIFEST, settings, false);

        assertFalse(patched.contains("android:host="));
        assertFalse(patched.contains("android:screenOrientation="));
        assertTrue(patched.contains("android:exported=\"true\""));
    }

    @Test
    public void settingsJsonRoundTripKeepsValues() {
        WebAppSettings settings = WebAppSettings.defaults();
        settings.identity.appName = "Demo";
        settings.identity.packageName = "com.example.demo";
        settings.identity.versionCode = 7;
        settings.identity.versionName = "2.1";
        settings.engine.textZoom = 130;
        settings.splash.enabled = true;
        settings.splash.durationMs = 2500;
        settings.links.allowedHosts.add("a.example");
        settings.links.allowedHosts.add("b.example");
        settings.activation.codes.add(new WebAppSettings.Code("ABC-123", true, 5, false, "", ""));
        settings.popup.widthPercent = 92;

        WebAppSettings restored = WebAppSettings.fromJson(settings.toJson());

        assertEquals("Demo", restored.identity.appName);
        assertEquals("com.example.demo", restored.identity.packageName);
        assertEquals(7, restored.identity.versionCode);
        assertEquals("2.1", restored.identity.versionName);
        assertEquals(130, restored.engine.textZoom);
        assertTrue(restored.splash.enabled);
        assertEquals(2500, restored.splash.durationMs);
        assertEquals(2, restored.links.allowedHosts.size());
        assertEquals(1, restored.activation.codes.size());
        assertEquals("ABC-123", restored.activation.codes.get(0).value);
        assertEquals(92, restored.popup.widthPercent);
    }

    @Test
    public void settingsValidationReportsInvalidValues() {
        WebAppSettings settings = WebAppSettings.defaults();
        settings.identity.appName = "";
        settings.identity.packageName = "Invalid Package";
        settings.identity.versionCode = 0;
        settings.identity.minSdk = 15;
        settings.identity.targetSdk = 40;
        settings.dns.enabled = true;
        settings.dns.dohUrl = "http://dns.example";
        settings.music.enabled = true;
        settings.music.storedPath = "";
        settings.music.path = "";
        settings.popup.enabled = true;
        settings.popup.title = "";
        settings.popup.content = "";
        settings.activation.enabled = true;
        settings.activation.mode = WebAppSettings.ACTIVATION_REMOTE;
        settings.activation.remoteUrl = "";

        List<String> errors = settings.validate();
        assertEquals(String.join("; ", errors), 9, errors.size());
    }

    @Test
    public void defaultsAreValid() {
        WebAppSettings settings = WebAppSettings.defaults();
        settings.identity.appName = "Demo";
        settings.normalize();
        assertTrue(settings.validate().isEmpty());
    }

    @Test
    public void everyTemplateHasWorkingEntryPoint() {
        Set<String> ids = new HashSet<>();
        for (WebTemplates.Template template : WebTemplates.all()) {
            assertTrue("duplicate id " + template.id, ids.add(template.id));
            assertTrue(template.nameEn.length() > 0);
            assertTrue(template.nameAr.length() > 0);
            assertTrue(template.files.containsKey("index.html"));
            String html = template.files.get("index.html");
            assertTrue(template.id + " has no doctype", html.trim().startsWith("<!DOCTYPE html>"));
            assertTrue(template.id + " has no viewport", html.contains("name=\"viewport\""));
            assertTrue(template.id + " is too small", html.length() > 400);
            assertEquals(template.id + " has unbalanced html", 0, balanceOf(html));
            for (String file : template.files.keySet()) {
                assertTrue(template.id + " has empty " + file,
                        !template.files.get(file).trim().isEmpty());
            }
        }
        assertTrue(ids.size() >= 8);
    }

    @Test
    public void templatesIncludeJavascriptAppsWithBalancedScripts() {
        for (WebTemplates.Template template : WebTemplates.all()) {
            String js = template.files.get("app.js");
            if (js == null) {
                continue;
            }
            assertEquals(template.id + " has unbalanced js", 0, balanceOf(js));
            assertFalse(template.id + " has TODO", js.contains("TODO"));
        }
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
        config.settings.identity.versionName = "3.4";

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
        assertEquals("3.4", restored.settings.identity.versionName);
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

    /** Counts curly braces outside string literals and comments, ignoring escaped quotes. */
    static int balanceOf(String source) {
        int balance = 0;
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
                balance++;
            } else if (c == '}') {
                balance--;
            }
        }
        return balance;
    }
}
