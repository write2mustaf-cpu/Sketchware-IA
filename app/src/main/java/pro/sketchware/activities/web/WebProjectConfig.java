package pro.sketchware.activities.web;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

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

    public static String configPath(String scId) {
        return WorkspacePathManager.b(scId) + File.separator + "web" + File.separator + "webapp.json";
    }

    public static String wwwDir(String scId) {
        return WorkspacePathManager.b(scId) + File.separator + "web" + File.separator + "www";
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
        } catch (JSONException ignored) {
        }
        if (config.isUrlMode()) {
            try {
                config.url = WebProjectStore.normalizeUrl(config.url);
            } catch (IOException e) {
                // A tampered config must not turn the preview into a local-file reader.
                config.url = "";
            }
        }
        return config;
    }

    public void save(String scId) {
        String path = configPath(scId);
        File target = new File(path);
        File parent = target.getParentFile();
        if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
            return;
        }
        File temp = null;
        try {
            temp = File.createTempFile(".webapp-", ".tmp", parent);
            Files.writeString(temp.toPath(), toJson(), StandardCharsets.UTF_8);
            try {
                Files.move(temp.toPath(), target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException | UnsupportedOperationException e) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            if (temp != null) {
                // Keep the previous config rather than leaving a truncated one.
                temp.delete();
            }
        }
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
            return json.toString(2);
        } catch (JSONException e) {
            return "{}";
        }
    }
}
