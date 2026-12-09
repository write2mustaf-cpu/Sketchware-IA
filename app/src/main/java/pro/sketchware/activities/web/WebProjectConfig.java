package pro.sketchware.activities.web;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;

import pro.sketchware.utility.FileUtil;
import pro.sketchware.workspace.WorkspacePathManager;

/**
 * Settings of a "web app" project: either a remote URL wrapped in a WebView or a
 * bundle of HTML/CSS/JS files shipped in the APK assets.
 */
public class WebProjectConfig {

    public static final String MODE_URL = "url";
    public static final String MODE_CODE = "code";

    public String mode = MODE_CODE;
    public String url = "";
    public String startPage = "index.html";
    public String appName = "";
    public String packageName = "";
    public boolean allowNavigation = false;
    public boolean javascriptEnabled = true;
    public boolean domStorageEnabled = true;
    public boolean zoomEnabled = true;
    public boolean keepScreenOn = false;

    /** Every advanced option of the generated APK. */
    public WebAppSettings settings = WebAppSettings.defaults();

    public static String configPath(String scId) {
        return WorkspacePathManager.b(scId) + File.separator + "web" + File.separator + "webapp.json";
    }

    public static String wwwDir(String scId) {
        return WorkspacePathManager.b(scId) + File.separator + "web" + File.separator + "www";
    }

    public static String mediaDir(String scId) {
        return WorkspacePathManager.b(scId) + File.separator + "web" + File.separator + "media";
    }

    public static String buildHistoryDir(String scId) {
        return WorkspacePathManager.b(scId) + File.separator + "web" + File.separator + "builds";
    }

    public boolean isUrlMode() {
        return MODE_URL.equals(mode);
    }

    public static WebProjectConfig load(String scId) {
        String path = configPath(scId);
        if (!FileUtil.isExistFile(path)) {
            return new WebProjectConfig();
        }
        return fromJson(FileUtil.readFile(path));
    }

    public static WebProjectConfig fromJson(String raw) {
        WebProjectConfig config = new WebProjectConfig();
        try {
            JSONObject json = new JSONObject(raw);
            config.mode = json.optString("mode", MODE_CODE);
            config.url = json.optString("url", "");
            config.startPage = json.optString("startPage", "index.html");
            config.appName = json.optString("appName", "");
            config.packageName = json.optString("packageName", "");
            config.allowNavigation = json.optBoolean("allowNavigation", false);
            config.javascriptEnabled = json.optBoolean("javascriptEnabled", true);
            config.domStorageEnabled = json.optBoolean("domStorageEnabled", true);
            config.zoomEnabled = json.optBoolean("zoomEnabled", true);
            config.keepScreenOn = json.optBoolean("keepScreenOn", false);
            config.settings = WebAppSettings.fromJson(json.optString("settings", ""));
        } catch (JSONException ignored) {
        }
        config.syncLegacyFields();
        return config;
    }

    /** Mirrors the advanced settings into the legacy fields so older screens keep working. */
    public void syncLegacyFields() {
        if (settings == null) {
            settings = WebAppSettings.defaults();
        }
        if (appName != null && !appName.trim().isEmpty()) {
            settings.identity.appName = appName.trim();
        }
        if (packageName != null && !packageName.trim().isEmpty()) {
            settings.identity.packageName = packageName.trim();
        }
        settings.engine.javascript = javascriptEnabled;
        settings.engine.domStorage = domStorageEnabled;
        settings.engine.zoom = zoomEnabled;
        settings.identity.keepScreenOn = keepScreenOn;
        settings.links.allowInAppNavigation = allowNavigation;
    }

    /** Mirrors the advanced settings back to the legacy fields before serializing. */
    public void syncFromSettings() {
        if (settings == null) {
            return;
        }
        if (settings.identity.appName != null && !settings.identity.appName.trim().isEmpty()) {
            appName = settings.identity.appName.trim();
        }
        if (settings.identity.packageName != null && !settings.identity.packageName.trim().isEmpty()) {
            packageName = settings.identity.packageName.trim();
        }
        javascriptEnabled = settings.engine.javascript;
        domStorageEnabled = settings.engine.domStorage;
        zoomEnabled = settings.engine.zoom;
        keepScreenOn = settings.identity.keepScreenOn;
        allowNavigation = settings.links.allowInAppNavigation;
    }

    public void save(String scId) {
        String path = configPath(scId);
        FileUtil.makeDir(path.substring(0, path.lastIndexOf(File.separator)));
        FileUtil.writeFile(path, toJson());
    }

    public String toJson() {
        try {
            JSONObject json = new JSONObject();
            json.put("mode", mode);
            json.put("url", url);
            json.put("startPage", startPage);
            json.put("appName", appName);
            json.put("packageName", packageName);
            json.put("allowNavigation", allowNavigation);
            json.put("javascriptEnabled", javascriptEnabled);
            json.put("domStorageEnabled", domStorageEnabled);
            json.put("zoomEnabled", zoomEnabled);
            json.put("keepScreenOn", keepScreenOn);
            json.put("settings", settings == null ? "{}" : settings.toJson());
            return json.toString(2);
        } catch (JSONException e) {
            return "{}";
        }
    }
}
