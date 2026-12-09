package pro.sketchware.activities.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import pro.sketchware.utility.FileUtil;
import pro.sketchware.workspace.WorkspacePathManager;

/**
 * Every option that ends up inside the generated APK of a web app project.
 *
 * <p>The object is serialized with Gson inside {@code web/webapp.json} (key {@code settings}),
 * so old projects keep loading with sane defaults.
 */
public class WebAppSettings {

    public static final String ORIENTATION_AUTO = "auto";
    public static final String ORIENTATION_PORTRAIT = "portrait";
    public static final String ORIENTATION_LANDSCAPE = "landscape";

    public static final String ICON_AUTO = "auto";
    public static final String ICON_CUSTOM = "custom";

    public static final String SPLASH_COLOR = "color";
    public static final String SPLASH_IMAGE = "image";
    public static final String SPLASH_VIDEO = "video";

    public static final String UA_DEFAULT = "default";
    public static final String UA_MOBILE = "mobile";
    public static final String UA_DESKTOP = "desktop";
    public static final String UA_CUSTOM = "custom";

    public static final String CACHE_DEFAULT = "default";
    public static final String CACHE_NO_CACHE = "no_cache";
    public static final String CACHE_CACHE_ELSE_NETWORK = "cache_else_network";
    public static final String CACHE_CACHE_ONLY = "cache_only";

    public static final String EXTERNAL_BROWSER = "browser";
    public static final String EXTERNAL_ASK = "ask";
    public static final String EXTERNAL_IN_APP = "in_app";

    public static final String BACK_HISTORY = "history";
    public static final String BACK_EXIT = "exit";
    public static final String BACK_CONFIRM = "confirm";

    public static final String ACTIVATION_LOCAL = "local";
    public static final String ACTIVATION_REMOTE = "remote";

    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    public int schema = 2;

    public Identity identity = new Identity();
    public Theme theme = new Theme();
    public Icon icon = new Icon();
    public Splash splash = new Splash();
    public Music music = new Music();
    public Engine engine = new Engine();
    public Links links = new Links();
    public Pages pages = new Pages();
    public Injection injection = new Injection();
    public Activation activation = new Activation();
    public Dns dns = new Dns();
    public Popup popup = new Popup();
    public Translate translate = new Translate();
    public Permissions permissions = new Permissions();

    public static class Identity {
        public String appName = "";
        public String packageName = "";
        public int versionCode = 1;
        public String versionName = "1.0";
        public int minSdk = 26;
        public int targetSdk = 36;
        public String orientation = ORIENTATION_AUTO;
        public boolean fullscreen = false;
        public boolean keepScreenOn = false;
        public String developer = "";
        public String description = "";
        /** Optional folder where the built APK is copied. Empty means the default output. */
        public String outputFolder = "";
    }

    public static class Theme {
        public String primaryColor = "#1F6FEB";
        public String accentColor = "#2F81F7";
        public String backgroundColor = "#FFFFFF";
        public String statusBarColor = "#1F6FEB";
        public String navigationBarColor = "#FFFFFF";
        public boolean lightStatusBarIcons = false;
        public boolean lightNavigationBarIcons = true;
    }

    public static class Icon {
        public String mode = ICON_AUTO;
        public String letter = "";
        public String backgroundColor = "#1F6FEB";
        public String foregroundColor = "#FFFFFF";
        /** Absolute path of the picked image, copied into the project when the project is saved. */
        public String customPath = "";
        public String storedPath = "";
    }

    public static class Splash {
        public boolean enabled = true;
        public String kind = SPLASH_COLOR;
        public String imagePath = "";
        public String videoPath = "";
        public String storedImage = "";
        public String storedVideo = "";
        public String backgroundColor = "#1F6FEB";
        public String titleColor = "#FFFFFF";
        public String title = "";
        public boolean showLogo = true;
        public String logoPath = "";
        public String storedLogo = "";
        public int durationMs = 1500;
        public int fadeMs = 350;
        public boolean everyLaunch = true;
    }

    public static class Music {
        public boolean enabled = false;
        public String path = "";
        public String storedPath = "";
        public boolean loop = true;
        public int volumePercent = 70;
        public boolean startOnLaunch = true;
        public boolean stopOnBackground = true;
    }

    public static class Engine {
        public boolean javascript = true;
        public boolean domStorage = true;
        public boolean cookies = true;
        public boolean thirdPartyCookies = true;
        public String userAgentMode = UA_DEFAULT;
        public String customUserAgent = "";
        public boolean zoom = true;
        public boolean showZoomControls = false;
        public int textZoom = 100;
        public String cacheMode = CACHE_DEFAULT;
        public boolean popups = false;
        public boolean fileUpload = true;
        public boolean downloads = true;
        public boolean mediaGestureRequired = true;
        public String mixedContent = "compatibility";
        public boolean safeBrowsing = true;
        public boolean allowFileAccess = true;
        public boolean mediaPlayback = true;
    }

    public static class Links {
        public boolean allowInAppNavigation = true;
        public List<String> allowedHosts = new ArrayList<>();
        public String externalMode = EXTERNAL_BROWSER;
        public boolean deepLinks = false;
        public String deepLinkHost = "";
        public String backBehavior = BACK_HISTORY;
    }

    public static class Pages {
        public boolean restoreLastPage = true;
        public boolean reloadOnResume = false;
        public boolean customErrorPage = true;
        public String errorTitle = "";
        public String errorMessage = "";
        public boolean customOfflinePage = true;
        public String offlineTitle = "";
        public String offlineMessage = "";
        public String loadingTitle = "";
        public String loadingMessage = "";
    }

    public static class Injection {
        public String css = "";
        public String js = "";
        public boolean injectOnPageStart = false;
    }

    public static class Activation {
        public boolean enabled = false;
        public String mode = ACTIVATION_LOCAL;
        public List<Code> codes = new ArrayList<>();
        public boolean requireEveryLaunch = false;
        public boolean keepAfterSuccess = true;
        public String remoteUrl = "";
        public String remoteSecret = "";
        public String dialogTitle = "";
        public String dialogMessage = "";
        public String buttonText = "";
        public String hintText = "";
        public String errorInvalid = "";
        public String errorExpired = "";
        public String errorUsed = "";
        public String successMessage = "";
    }

    public static class Code {
        public String value = "";
        public boolean enabled = true;
        public int maxUses = 0; // 0 = unlimited
        public int uses = 0;
        public boolean oneTime = false;
        public String startDate = ""; // yyyy-MM-dd
        public String endDate = "";   // yyyy-MM-dd

        public Code() {
        }

        public Code(String value, boolean enabled, int maxUses, boolean oneTime,
                    String startDate, String endDate) {
            this.value = value;
            this.enabled = enabled;
            this.maxUses = maxUses;
            this.oneTime = oneTime;
            this.startDate = startDate;
            this.endDate = endDate;
        }
    }

    public static class Dns {
        public boolean enabled = false;
        public String dohUrl = "https://cloudflare-dns.com/dns-query";
    }

    public static class Popup {
        public boolean enabled = false;
        public String theme = THEME_LIGHT;
        public String backgroundColor = "#FFFFFF";
        public String titleColor = "#111827";
        public String textColor = "#374151";
        public String accentColor = "#1F6FEB";
        public int cornerRadiusDp = 18;
        public int elevationDp = 8;
        public String iconPath = "";
        public String storedIcon = "";
        public String imagePath = "";
        public String storedImage = "";
        public boolean iconOnTop = true;
        public String title = "";
        public String content = "";
        public String buttonText = "";
        public String buttonUrl = "";
        public String secondaryText = "";
        public String secondaryUrl = "";
        public boolean showOnLaunch = true;
        public boolean showOnOffline = false;
        public int delayMs = 0;
        public int displayDurationMs = 0;
        public boolean oncePerVersion = true;
        public boolean everyLaunch = false;
        public String validFrom = "";
        public String validUntil = "";
        public int maxImpressions = 0;
        public int widthPercent = 88;
        public String position = "center";
    }

    public static class Translate {
        public boolean enabled = false;
        public String targetLanguage = "ar";
        public String sourceLanguage = "auto";
        public List<String> excludedHosts = new ArrayList<>();
        public boolean translateOnLoad = true;
    }

    public static class Permissions {
        public boolean camera = false;
        public boolean microphone = false;
        public boolean storage = false;
        public boolean location = false;
        public boolean notifications = false;
    }

    private static final Gson GSON = new GsonBuilder().serializeNulls().setPrettyPrinting().create();

    public static WebAppSettings defaults() {
        return new WebAppSettings();
    }

    public WebAppSettings copy() {
        return GSON.fromJson(GSON.toJson(this), WebAppSettings.class).normalize();
    }

    public WebAppSettings normalize() {
        if (identity == null) identity = new Identity();
        if (theme == null) theme = new Theme();
        if (icon == null) icon = new Icon();
        if (splash == null) splash = new Splash();
        if (music == null) music = new Music();
        if (engine == null) engine = new Engine();
        if (links == null) links = new Links();
        if (pages == null) pages = new Pages();
        if (injection == null) injection = new Injection();
        if (activation == null) activation = new Activation();
        if (dns == null) dns = new Dns();
        if (popup == null) popup = new Popup();
        if (translate == null) translate = new Translate();
        if (permissions == null) permissions = new Permissions();
        if (activation.codes == null) activation.codes = new ArrayList<>();
        if (links.allowedHosts == null) links.allowedHosts = new ArrayList<>();
        if (translate.excludedHosts == null) translate.excludedHosts = new ArrayList<>();
        return this;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static WebAppSettings fromJson(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaults();
        }
        try {
            WebAppSettings parsed = GSON.fromJson(raw, WebAppSettings.class);
            return parsed == null ? defaults() : parsed.normalize();
        } catch (Exception e) {
            return defaults();
        }
    }

    /** Validates the settings and returns user-facing error messages. */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (identity.appName.trim().isEmpty()) {
            errors.add("App name is required");
        }
        if (!identity.packageName.trim().isEmpty()
                && !identity.packageName.trim().matches("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")) {
            errors.add("Package name is invalid");
        }
        if (identity.versionCode < 1) {
            errors.add("Version code must be 1 or higher");
        }
        if (identity.minSdk < 21 || identity.minSdk > 36) {
            errors.add("Min SDK must be between 21 and 36");
        }
        if (identity.targetSdk < identity.minSdk || identity.targetSdk > 36) {
            errors.add("Target SDK must be between min SDK and 36");
        }
        if (activation.enabled && ACTIVATION_REMOTE.equals(activation.mode)) {
            if (!activation.remoteUrl.startsWith("http")) {
                errors.add("Activation server URL must start with http");
            }
        }
        if (activation.enabled && ACTIVATION_LOCAL.equals(activation.mode) && usableCodes().isEmpty()) {
            errors.add("Add at least one activation code or disable activation");
        }
        if (dns.enabled && !dns.dohUrl.startsWith("https://")) {
            errors.add("Custom DNS endpoint must use https");
        }
        if (music.enabled && music.storedPath.isEmpty() && music.path.isEmpty()) {
            errors.add("Pick a music file or disable background music");
        }
        if (popup.enabled && popup.title.trim().isEmpty() && popup.content.trim().isEmpty()) {
            errors.add("Popup needs a title or content");
        }
        return errors;
    }

    public List<Code> usableCodes() {
        List<Code> result = new ArrayList<>();
        for (Code code : activation.codes) {
            if (code != null && code.enabled && code.value != null && !code.value.trim().isEmpty()) {
                result.add(code);
            }
        }
        return result;
    }

    public String iconLetter() {
        String letter = icon.letter == null ? "" : icon.letter.trim();
        if (!letter.isEmpty()) {
            return letter.substring(0, 1).toUpperCase(Locale.ROOT);
        }
        String name = identity.appName == null ? "" : identity.appName.trim();
        return name.isEmpty() ? "A" : name.substring(0, 1).toUpperCase(Locale.ROOT);
    }

    // ---------------------------------------------------------------------
    // Templates: reusable presets stored outside the project
    // ---------------------------------------------------------------------

    public static File templateDir() {
        return new File(WorkspacePathManager.e(), "web_templates");
    }

    public static List<String> listTemplates() {
        List<String> names = new ArrayList<>();
        File[] files = templateDir().listFiles();
        if (files == null) {
            return names;
        }
        for (File file : files) {
            if (file.isFile() && file.getName().endsWith(".json")) {
                names.add(file.getName().substring(0, file.getName().length() - 5));
            }
        }
        names.sort(String::compareToIgnoreCase);
        return names;
    }

    public static boolean saveTemplate(String name, WebAppSettings settings) {
        String safe = name == null ? "" : name.trim().replaceAll("[^\\p{L}\\p{N}_\\- ]", "_");
        if (safe.isEmpty()) {
            return false;
        }
        File dir = templateDir();
        FileUtil.makeDir(dir.getAbsolutePath());
        FileUtil.writeFile(new File(dir, safe + ".json").getAbsolutePath(), settings.toJson());
        return true;
    }

    public static WebAppSettings loadTemplate(String name) {
        File file = new File(templateDir(), name + ".json");
        if (!file.isFile()) {
            return null;
        }
        return fromJson(FileUtil.readFile(file.getAbsolutePath()));
    }

    public static void deleteTemplate(String name) {
        File file = new File(templateDir(), name + ".json");
        if (file.isFile()) {
            FileUtil.deleteFile(file.getAbsolutePath());
        }
    }
}
