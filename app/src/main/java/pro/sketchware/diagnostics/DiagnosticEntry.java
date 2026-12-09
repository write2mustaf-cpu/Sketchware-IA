package pro.sketchware.diagnostics;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Immutable record of one diagnostic event. */
public final class DiagnosticEntry {
    public static final String LEVEL_CRASH = "crash";
    public static final String LEVEL_ERROR = "error";
    public static final String LEVEL_WARNING = "warning";

    private static final int MAX_MESSAGE_LENGTH = 4_000;
    private static final int MAX_STACK_LENGTH = 16_000;
    private static final int MAX_BREADCRUMB_LENGTH = 500;
    private static final int MAX_SUMMARY_LENGTH = 240;

    private final String id;
    private final long timestamp;
    private final String level;
    private final String category;
    private final String screen;
    private final String message;
    private final String stackTrace;
    private final String versionName;
    private final int versionCode;
    private final String deviceModel;
    private final String androidVersion;
    private final String memory;
    private final String network;
    private final List<String> breadcrumbs;

    private DiagnosticEntry(String id, long timestamp, String level, String category, String screen,
                            String message, String stackTrace, String versionName, int versionCode,
                            String deviceModel, String androidVersion, String memory, String network,
                            List<String> breadcrumbs) {
        this.id = id;
        this.timestamp = timestamp;
        this.level = level;
        this.category = category;
        this.screen = screen;
        this.message = message;
        this.stackTrace = stackTrace;
        this.versionName = versionName;
        this.versionCode = versionCode;
        this.deviceModel = deviceModel;
        this.androidVersion = androidVersion;
        this.memory = memory;
        this.network = network;
        this.breadcrumbs = Collections.unmodifiableList(new ArrayList<>(breadcrumbs));
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getId() {
        return id;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getLevel() {
        return level;
    }

    public String getCategory() {
        return category;
    }

    public String getScreen() {
        return screen;
    }

    public String getMessage() {
        return message;
    }

    public String getStackTrace() {
        return stackTrace;
    }

    public String getVersionName() {
        return versionName;
    }

    public int getVersionCode() {
        return versionCode;
    }

    public String getDisplayVersion() {
        String name = versionName == null || versionName.trim().isEmpty() ? "?" : versionName;
        return versionCode > 0 ? name + " (" + versionCode + ")" : name;
    }

    public String getDeviceModel() {
        return deviceModel;
    }

    public String getAndroidVersion() {
        return androidVersion;
    }

    public String getMemory() {
        return memory;
    }

    public String getNetwork() {
        return network;
    }

    public List<String> getBreadcrumbs() {
        return breadcrumbs;
    }

    public String getSummary() {
        String source = message == null ? "" : message.trim();
        if (source.isEmpty()) {
            source = stackTrace == null ? "" : stackTrace.trim();
            int firstLine = source.indexOf('\n');
            if (firstLine >= 0) {
                source = source.substring(0, firstLine);
            }
        }
        if (source.length() > MAX_SUMMARY_LENGTH) {
            source = source.substring(0, MAX_SUMMARY_LENGTH) + "…";
        }
        return source.isEmpty() ? "?" : source;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("id", id);
        object.put("timestamp", timestamp);
        object.put("level", level);
        object.put("category", category);
        object.put("screen", screen);
        object.put("message", message);
        object.put("stackTrace", stackTrace);
        object.put("versionName", versionName);
        object.put("versionCode", versionCode);
        object.put("deviceModel", deviceModel);
        object.put("androidVersion", androidVersion);
        object.put("memory", memory);
        object.put("network", network);
        JSONArray actions = new JSONArray();
        for (String breadcrumb : breadcrumbs) {
            actions.put(breadcrumb);
        }
        object.put("breadcrumbs", actions);
        return object;
    }

    public static DiagnosticEntry fromJson(JSONObject object) {
        List<String> breadcrumbs = new ArrayList<>();
        JSONArray actions = object.optJSONArray("breadcrumbs");
        if (actions != null) {
            for (int i = 0; i < actions.length(); i++) {
                String value = actions.optString(i, "");
                if (!value.isEmpty()) {
                    breadcrumbs.add(value);
                }
            }
        }
        return new DiagnosticEntry(
                object.optString("id", UUID.randomUUID().toString()),
                object.optLong("timestamp", System.currentTimeMillis()),
                normalizeLevel(object.optString("level", LEVEL_ERROR)),
                object.optString("category", "Application"),
                object.optString("screen", "Unknown"),
                limit(DiagnosticRedactor.redact(object.optString("message", "")), MAX_MESSAGE_LENGTH),
                limit(DiagnosticRedactor.redact(object.optString("stackTrace", "")), MAX_STACK_LENGTH),
                object.optString("versionName", ""),
                object.optInt("versionCode", 0),
                object.optString("deviceModel", "Unknown"),
                object.optString("androidVersion", "Unknown"),
                object.optString("memory", "Unknown"),
                object.optString("network", "Unknown"),
                breadcrumbs);
    }

    private static String normalizeLevel(String level) {
        if (LEVEL_CRASH.equals(level) || LEVEL_WARNING.equals(level) || LEVEL_ERROR.equals(level)) {
            return level;
        }
        return LEVEL_ERROR;
    }

    private static String limit(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "\n...[truncated]";
    }

    public static final class Builder {
        private String id = UUID.randomUUID().toString();
        private long timestamp = System.currentTimeMillis();
        private String level = LEVEL_ERROR;
        private String category = "Application";
        private String screen = "Unknown";
        private String message = "";
        private String stackTrace = "";
        private String versionName = "";
        private int versionCode;
        private String deviceModel = "Unknown";
        private String androidVersion = "Unknown";
        private String memory = "Unknown";
        private String network = "Unknown";
        private List<String> breadcrumbs = new ArrayList<>();

        public Builder id(String id) {
            if (id != null && !id.trim().isEmpty()) {
                this.id = id;
            }
            return this;
        }

        public Builder timestamp(long timestamp) {
            if (timestamp > 0) {
                this.timestamp = timestamp;
            }
            return this;
        }

        public Builder level(String level) {
            this.level = normalizeLevel(level);
            return this;
        }

        public Builder category(String category) {
            if (category != null && !category.trim().isEmpty()) {
                this.category = category;
            }
            return this;
        }

        public Builder screen(String screen) {
            if (screen != null && !screen.trim().isEmpty()) {
                this.screen = screen;
            }
            return this;
        }

        public Builder message(String message) {
            this.message = message == null ? "" : message;
            return this;
        }

        public Builder stackTrace(String stackTrace) {
            this.stackTrace = stackTrace == null ? "" : stackTrace;
            return this;
        }

        public Builder versionName(String versionName) {
            this.versionName = versionName == null ? "" : versionName;
            return this;
        }

        public Builder versionCode(int versionCode) {
            this.versionCode = versionCode;
            return this;
        }

        public Builder deviceModel(String deviceModel) {
            if (deviceModel != null && !deviceModel.trim().isEmpty()) {
                this.deviceModel = deviceModel;
            }
            return this;
        }

        public Builder androidVersion(String androidVersion) {
            if (androidVersion != null && !androidVersion.trim().isEmpty()) {
                this.androidVersion = androidVersion;
            }
            return this;
        }

        public Builder memory(String memory) {
            if (memory != null && !memory.trim().isEmpty()) {
                this.memory = memory;
            }
            return this;
        }

        public Builder network(String network) {
            if (network != null && !network.trim().isEmpty()) {
                this.network = network;
            }
            return this;
        }

        public Builder breadcrumbs(List<String> breadcrumbs) {
            this.breadcrumbs = breadcrumbs == null ? new ArrayList<>() : new ArrayList<>(breadcrumbs);
            return this;
        }

        public DiagnosticEntry build() {
            List<String> safeBreadcrumbs = new ArrayList<>(breadcrumbs.size());
            for (String breadcrumb : breadcrumbs) {
                String safe = limit(DiagnosticRedactor.redact(breadcrumb), MAX_BREADCRUMB_LENGTH);
                if (!safe.isEmpty()) {
                    safeBreadcrumbs.add(safe);
                }
            }
            return new DiagnosticEntry(
                    id,
                    timestamp,
                    normalizeLevel(level),
                    category,
                    screen,
                    limit(DiagnosticRedactor.redact(message), MAX_MESSAGE_LENGTH),
                    limit(DiagnosticRedactor.redact(stackTrace), MAX_STACK_LENGTH),
                    versionName,
                    versionCode,
                    deviceModel,
                    androidVersion,
                    memory,
                    network,
                    safeBreadcrumbs);
        }
    }
}
