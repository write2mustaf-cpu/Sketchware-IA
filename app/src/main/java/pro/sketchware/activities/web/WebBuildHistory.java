package pro.sketchware.activities.web;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import pro.sketchware.utility.FileUtil;

/** Build logs and version history of a web app project. */
public final class WebBuildHistory {

    public static final class Entry {
        public final long time;
        public final boolean success;
        public final String apkPath;
        public final String versionName;
        public final long size;
        public final String message;

        Entry(long time, boolean success, String apkPath, String versionName, long size, String message) {
            this.time = time;
            this.success = success;
            this.apkPath = apkPath;
            this.versionName = versionName;
            this.size = size;
            this.message = message;
        }

        public String formattedTime() {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(time));
        }
    }

    private WebBuildHistory() {
    }

    public static File historyFile(String scId) {
        return new File(WebProjectConfig.buildHistoryDir(scId), "history.json");
    }

    public static File newLogFile(String scId) {
        File dir = new File(WebProjectConfig.buildHistoryDir(scId));
        FileUtil.makeDir(dir.getAbsolutePath());
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        return new File(dir, "build-" + stamp + ".log");
    }

    public static void appendLog(File logFile, String line) {
        if (logFile == null) {
            return;
        }
        String stamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        String existing = logFile.isFile() ? FileUtil.readFile(logFile.getAbsolutePath()) : "";
        if (existing.length() > 512 * 1024) {
            existing = existing.substring(existing.length() - 256 * 1024);
        }
        FileUtil.writeFile(logFile.getAbsolutePath(), existing + stamp + "  " + line + "\n");
    }

    public static synchronized void record(String scId, boolean success, String apkPath,
                                           String versionName, String message) {
        try {
            JSONArray array = read(scId);
            JSONObject entry = new JSONObject();
            entry.put("time", System.currentTimeMillis());
            entry.put("success", success);
            entry.put("apk", apkPath == null ? "" : apkPath);
            entry.put("version", versionName == null ? "" : versionName);
            entry.put("size", apkPath != null && new File(apkPath).isFile() ? new File(apkPath).length() : 0);
            entry.put("message", message == null ? "" : shorten(message));
            array.put(entry);
            while (array.length() > 30) {
                array.remove(0);
            }
            File file = historyFile(scId);
            FileUtil.makeDir(file.getParentFile().getAbsolutePath());
            FileUtil.writeFile(file.getAbsolutePath(), array.toString(2));
        } catch (Exception ignored) {
        }
    }

    public static List<Entry> recent(String scId) {
        List<Entry> entries = new ArrayList<>();
        JSONArray array = read(scId);
        for (int i = array.length() - 1; i >= 0; i--) {
            JSONObject json = array.optJSONObject(i);
            if (json == null) {
                continue;
            }
            entries.add(new Entry(json.optLong("time"), json.optBoolean("success"),
                    json.optString("apk"), json.optString("version"),
                    json.optLong("size"), json.optString("message")));
        }
        return entries;
    }

    private static JSONArray read(String scId) {
        File file = historyFile(scId);
        if (!file.isFile()) {
            return new JSONArray();
        }
        try {
            return new JSONArray(FileUtil.readFile(file.getAbsolutePath()));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static String shorten(String text) {
        return text.length() > 400 ? text.substring(0, 400) : text;
    }

    /** Copies the APK into the user's chosen folder, keeping the version in the name. */
    public static String exportApk(String apkPath, WebAppSettings settings) {
        if (apkPath == null || settings == null || settings.identity.outputFolder.trim().isEmpty()) {
            return apkPath;
        }
        File apk = new File(apkPath);
        if (!apk.isFile()) {
            return apkPath;
        }
        try {
            File folder = new File(settings.identity.outputFolder.trim());
            FileUtil.makeDir(folder.getAbsolutePath());
            String safeName = settings.identity.appName.trim().isEmpty() ? "app" : settings.identity.appName.trim();
            safeName = safeName.replaceAll("[^\\p{L}\\p{N}_\\-. ]", "_");
            String version = settings.identity.versionName.trim().isEmpty()
                    ? "1.0" : settings.identity.versionName.trim();
            File target = new File(folder, safeName + "-" + version + ".apk");
            FileUtil.copyFile(apk.getAbsolutePath(), target.getAbsolutePath());
            return target.getAbsolutePath();
        } catch (Exception e) {
            return apkPath;
        }
    }
}
