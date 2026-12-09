package pro.sketchware.activities.web.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

import pro.sketchware.R;
import pro.sketchware.activities.web.WebAppBuildRunner;
import pro.sketchware.activities.web.WebAppSettings;
import pro.sketchware.activities.web.WebBuildProgressDialog;
import pro.sketchware.activities.web.WebMediaStore;
import pro.sketchware.activities.web.WebProjectConfig;
import pro.sketchware.activities.web.WebProjectMetadataApplier;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.workspace.RecentProjectsRegistry;
import mod.hey.studios.build.BuildSettings;
import mod.hey.studios.project.ProjectSettings;

/**
 * Full settings editor of a web app project. Every option here is written into the generated APK.
 */
public class WebAppSettingsActivity extends AppCompatActivity {

    private static final String EXTRA_SC_ID = "sc_id";

    private ActivityResultLauncher<String[]> filePicker;

    private String scId;
    private WebProjectConfig config;
    private LinearLayout container;
    private android.widget.ImageView headerIcon;

    public static void start(Context context, String scId) {
        Intent intent = new Intent(context, WebAppSettingsActivity.class);
        intent.putExtra(EXTRA_SC_ID, scId);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        scId = getIntent().getStringExtra(EXTRA_SC_ID);
        if (scId == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_web_app_settings);
        container = findViewById(R.id.groups_container);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(WebSettingsUi.t("Web app settings", "إعدادات تطبيق الويب"));
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_web_app_settings);
        toolbar.setOnMenuItemClickListener(this::onMenuItem);

        filePicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) {
                return;
            }
            handlePickedUri(uri);
        });

        config = WebProjectConfig.load(scId);
        if (config.settings == null) {
            config.settings = WebAppSettings.defaults();
        }
        config.settings.normalize();
        buildUi();
    }

    private java.util.function.Consumer<Uri> pendingConsumer;

    private void handlePickedUri(Uri uri) {
        if (pendingConsumer != null) {
            java.util.function.Consumer<Uri> consumer = pendingConsumer;
            pendingConsumer = null;
            consumer.accept(uri);
        }
    }

    private void pickFile(String[] mimeTypes, java.util.function.Consumer<Uri> consumer) {
        pendingConsumer = consumer;
        try {
            filePicker.launch(mimeTypes);
        } catch (Exception e) {
            pendingConsumer = null;
            toast(e);
        }
    }

    private boolean onMenuItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_save_template) {
            promptTemplateName();
            return true;
        } else if (id == R.id.action_load_template) {
            showTemplateList();
            return true;
        }
        return false;
    }

    private void promptTemplateName() {
        EditText input = new EditText(this);
        input.setHint(WebSettingsUi.t("Template name", "اسم القالب"));
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Save as template", "حفظ كقالب"))
                .setView(input)
                .setPositiveButton(WebSettingsUi.t("Save", "حفظ"), (d, w) -> {
                    if (WebAppSettings.saveTemplate(input.getText().toString(), config.settings)) {
                        Toast.makeText(this, WebSettingsUi.t("Template saved", "تم حفظ القالب"),
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private void showTemplateList() {
        List<String> templates = WebAppSettings.listTemplates();
        if (templates.isEmpty()) {
            Toast.makeText(this, WebSettingsUi.t("No templates yet", "لا توجد قوالب بعد"),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = templates.toArray(new String[0]);
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Load template", "تحميل قالب"))
                .setItems(items, (d, which) -> {
                    WebAppSettings loaded = WebAppSettings.loadTemplate(items[which]);
                    if (loaded == null) {
                        return;
                    }
                    String appName = config.settings.identity.appName;
                    String packageName = config.settings.identity.packageName;
                    config.settings = loaded.normalize();
                    config.settings.identity.appName = appName;
                    config.settings.identity.packageName = packageName;
                    buildUi();
                })
                .setNeutralButton(WebSettingsUi.t("Delete", "حذف"), (d, w) -> deleteTemplate(items))
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private void deleteTemplate(String[] templates) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Delete template", "حذف قالب"))
                .setItems(templates, (d, which) -> {
                    WebAppSettings.deleteTemplate(templates[which]);
                    Toast.makeText(this, WebSettingsUi.t("Deleted", "تم الحذف"), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private WebAppSettings s() {
        return config.settings;
    }

    private void buildUi() {
        container.removeAllViews();
        buildHeader();
        buildIdentityGroup();
        buildIconGroup();
        buildSplashGroup();
        buildMusicGroup();
        buildEngineGroup();
        buildLinksGroup();
        buildPagesGroup();
        buildInjectionGroup();
        buildActivationGroup();
        buildDnsGroup();
        buildPopupGroup();
        buildTranslateGroup();
        buildPermissionsGroup();
    }

    private void buildHeader() {
        WebSettingsUi.Group group = WebSettingsUi.addGroup(this, container,
                s().identity.appName.isEmpty() ? WebSettingsUi.t("Untitled app", "تطبيق بدون اسم")
                        : s().identity.appName,
                s().identity.packageName.isEmpty() ? WebSettingsUi.t("Package generated automatically",
                        "سيتم توليد اسم الحزمة تلقائياً") : s().identity.packageName, true);
        Bitmap preview = WebMediaStore.previewIcon(s(), WebSettingsUi.dp(this, 72));
        headerIcon = new android.widget.ImageView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                WebSettingsUi.dp(this, 72), WebSettingsUi.dp(this, 72));
        params.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        params.topMargin = WebSettingsUi.dp(this, 6);
        headerIcon.setLayoutParams(params);
        headerIcon.setImageBitmap(preview);
        group.add(headerIcon);
        WebSettingsUi.note(this, group, WebSettingsUi.t(
                "These settings are applied when the APK is built.",
                "تُطبَّق هذه الإعدادات عند بناء الـ APK."));
    }

    private void buildIdentityGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("App identity", "هوية التطبيق"),
                WebSettingsUi.t("Name, package, versions and SDK", "الاسم والحزمة والإصدارات"), true);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("App name", "اسم التطبيق"), "My App",
                s().identity.appName, v -> {
                    s().identity.appName = v;
                    updateHeader();
                });
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Package name", "اسم الحزمة"),
                "com.example.app", s().identity.packageName, v -> s().identity.packageName = v.trim());
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Version code", "رقم الإصدار"),
                s().identity.versionCode, v -> s().identity.versionCode = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Version name", "اسم الإصدار"), "1.0",
                s().identity.versionName, v -> s().identity.versionName = v.trim());
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Min SDK (21-36)", "أدنى إصدار أندرويد (21-36)"),
                s().identity.minSdk, v -> s().identity.minSdk = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Target SDK (21-36)", "الإصدار المستهدف (21-36)"),
                s().identity.targetSdk, v -> s().identity.targetSdk = v);
        String[] orientations = {
                WebSettingsUi.t("Automatic", "تلقائي"),
                WebSettingsUi.t("Portrait", "عمودي"),
                WebSettingsUi.t("Landscape", "أفقي")};
        int selected = WebAppSettings.ORIENTATION_PORTRAIT.equals(s().identity.orientation) ? 1
                : WebAppSettings.ORIENTATION_LANDSCAPE.equals(s().identity.orientation) ? 2 : 0;
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Screen orientation", "اتجاه الشاشة"),
                orientations, selected, index -> s().identity.orientation = index == 1
                        ? WebAppSettings.ORIENTATION_PORTRAIT
                        : index == 2 ? WebAppSettings.ORIENTATION_LANDSCAPE : WebAppSettings.ORIENTATION_AUTO);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Fullscreen", "ملء الشاشة"), null,
                s().identity.fullscreen, v -> s().identity.fullscreen = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Keep screen on", "إبقاء الشاشة مضاءة"), null,
                s().identity.keepScreenOn, v -> s().identity.keepScreenOn = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Developer name", "اسم المطور"), "",
                s().identity.developer, v -> s().identity.developer = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("App description", "وصف التطبيق"), "",
                s().identity.description, v -> s().identity.description = v);
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("APK output folder", "مجلد حفظ ملفات APK"),
                s().identity.outputFolder.isEmpty()
                        ? WebSettingsUi.t("Default (Downloads)", "افتراضي (التنزيلات)")
                        : s().identity.outputFolder,
                () -> pickFolder());
    }

    private void pickFolder() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("APK output folder", "مجلد حفظ ملفات APK"))
                .setMessage(WebSettingsUi.t(
                        "Built APKs are copied here. Leave empty to use the app's default output.",
                        "تُنسخ ملفات APK هنا. اتركه فارغاً لاستخدام المسار الافتراضي."))
                .setPositiveButton(WebSettingsUi.t("Edit", "تعديل"), (d, w) -> {
                    EditText input = new EditText(this);
                    input.setText(s().identity.outputFolder);
                    input.setHint("/storage/emulated/0/Download");
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(WebSettingsUi.t("Folder path", "مسار المجلد"))
                            .setView(input)
                            .setPositiveButton(WebSettingsUi.t("Save", "حفظ"), (d2, w2) ->
                                    s().identity.outputFolder = input.getText().toString().trim())
                            .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                            .show();
                })
                .setNegativeButton(WebSettingsUi.t("Close", "إغلاق"), null)
                .show();
    }

    private void buildIconGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Launcher icon", "أيقونة التطبيق"),
                WebSettingsUi.t("Custom image or generated icon", "صورة مخصصة أو أيقونة مولّدة"), false);
        String[] modes = {WebSettingsUi.t("Generated letter icon", "أيقونة حرف مولّدة"),
                WebSettingsUi.t("Image from phone", "صورة من الهاتف")};
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Icon type", "نوع الأيقونة"), modes,
                WebAppSettings.ICON_CUSTOM.equals(s().icon.mode) ? 1 : 0, index -> {
                    s().icon.mode = index == 1 ? WebAppSettings.ICON_CUSTOM : WebAppSettings.ICON_AUTO;
                    updateHeader();
                });
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Icon letter", "حرف الأيقونة"), "A",
                s().icon.letter, v -> {
                    s().icon.letter = v;
                    updateHeader();
                });
        WebSettingsUi.colorRow(this, g, WebSettingsUi.t("Icon background", "خلفية الأيقونة"),
                s().icon.backgroundColor, v -> {
                    s().icon.backgroundColor = v;
                    updateHeader();
                });
        WebSettingsUi.colorRow(this, g, WebSettingsUi.t("Icon foreground", "لون الحرف"),
                s().icon.foregroundColor, v -> {
                    s().icon.foregroundColor = v;
                    updateHeader();
                });
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("Pick icon image", "اختيار صورة الأيقونة"),
                s().icon.storedPath.isEmpty() ? WebSettingsUi.t("Not selected", "لم يتم الاختيار")
                        : new java.io.File(s().icon.storedPath).getName(),
                () -> pickFile(new String[]{"image/*"}, uri -> {
                    try {
                        s().icon.storedPath = WebMediaStore.storeFromUri(this, scId, uri, "icon");
                        s().icon.mode = WebAppSettings.ICON_CUSTOM;
                        Toast.makeText(this, WebSettingsUi.t("Icon saved", "تم حفظ الأيقونة"),
                                Toast.LENGTH_SHORT).show();
                        updateHeader();
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }));
        WebSettingsUi.note(this, g, WebSettingsUi.t(
                "Icons are generated for mdpi, hdpi, xhdpi, xxhdpi and xxxhdpi.",
                "تُولَّد الأيقونات بمقاسات mdpi و hdpi و xhdpi و xxhdpi و xxxhdpi."));
    }

    private void updateHeader() {
        if (headerIcon == null) {
            return;
        }
        Bitmap preview = WebMediaStore.previewIcon(s(), WebSettingsUi.dp(this, 72));
        headerIcon.setImageBitmap(preview);
    }

    private void buildSplashGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Splash screen", "شاشة البداية"),
                WebSettingsUi.t("Image, video or color with a timed fade", "صورة أو فيديو أو لون مع تلاشي"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Enable splash", "تفعيل شاشة البداية"), null,
                s().splash.enabled, v -> s().splash.enabled = v);
        String[] kinds = {WebSettingsUi.t("Solid color", "لون ثابت"),
                WebSettingsUi.t("Image", "صورة"), WebSettingsUi.t("Video", "فيديو")};
        int kindIndex = WebAppSettings.SPLASH_IMAGE.equals(s().splash.kind) ? 1
                : WebAppSettings.SPLASH_VIDEO.equals(s().splash.kind) ? 2 : 0;
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Background type", "نوع الخلفية"), kinds,
                kindIndex, index -> s().splash.kind = index == 1 ? WebAppSettings.SPLASH_IMAGE
                        : index == 2 ? WebAppSettings.SPLASH_VIDEO : WebAppSettings.SPLASH_COLOR);
        WebSettingsUi.colorRow(this, g, WebSettingsUi.t("Background color", "لون الخلفية"),
                s().splash.backgroundColor, v -> s().splash.backgroundColor = v);
        WebSettingsUi.colorRow(this, g, WebSettingsUi.t("Title color", "لون العنوان"),
                s().splash.titleColor, v -> s().splash.titleColor = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Splash title", "عنوان شاشة البداية"), "",
                s().splash.title, v -> s().splash.title = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Show logo", "إظهار الشعار"), null,
                s().splash.showLogo, v -> s().splash.showLogo = v);
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("Splash image", "صورة شاشة البداية"),
                fileLabel(s().splash.storedImage), () -> pickFile(new String[]{"image/*"}, uri -> {
                    try {
                        s().splash.storedImage = WebMediaStore.storeFromUri(this, scId, uri, "splash");
                        s().splash.kind = WebAppSettings.SPLASH_IMAGE;
                    } catch (Exception e) {
                        toast(e);
                    }
                }));
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("Splash video", "فيديو شاشة البداية"),
                fileLabel(s().splash.storedVideo), () -> pickFile(new String[]{"video/*"}, uri -> {
                    try {
                        s().splash.storedVideo = WebMediaStore.storeFromUri(this, scId, uri, "splash_video");
                        s().splash.kind = WebAppSettings.SPLASH_VIDEO;
                    } catch (Exception e) {
                        toast(e);
                    }
                }));
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("Logo image", "صورة الشعار"),
                fileLabel(s().splash.storedLogo), () -> pickFile(new String[]{"image/*"}, uri -> {
                    try {
                        s().splash.storedLogo = WebMediaStore.storeFromUri(this, scId, uri, "logo");
                    } catch (Exception e) {
                        toast(e);
                    }
                }));
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Duration (ms)", "مدة العرض (مللي ثانية)"),
                s().splash.durationMs, v -> s().splash.durationMs = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Fade out (ms)", "مدة التلاشي (مللي ثانية)"),
                s().splash.fadeMs, v -> s().splash.fadeMs = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Show on every launch", "عرض عند كل تشغيل"),
                WebSettingsUi.t("Otherwise only the first launch shows it", "وإلا فتُعرض عند التشغيل الأول فقط"),
                s().splash.everyLaunch, v -> s().splash.everyLaunch = v);
    }

    private void buildMusicGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Background music", "الموسيقى الخلفية"),
                WebSettingsUi.t("Looping audio with lifecycle handling", "صوت متكرر مع إدارة دورة الحياة"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Enable music", "تفعيل الموسيقى"), null,
                s().music.enabled, v -> s().music.enabled = v);
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("Audio file", "ملف الصوت"),
                fileLabel(s().music.storedPath), () -> pickFile(new String[]{"audio/*"}, uri -> {
                    try {
                        s().music.storedPath = WebMediaStore.storeFromUri(this, scId, uri, "music");
                        s().music.enabled = true;
                    } catch (Exception e) {
                        toast(e);
                    }
                }));
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Loop", "تكرار"), null,
                s().music.loop, v -> s().music.loop = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Volume (0-100)", "مستوى الصوت (0-100)"),
                s().music.volumePercent, v -> s().music.volumePercent = Math.max(0, Math.min(100, v)));
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Stop when app goes to background",
                        "إيقاف عند الانتقال للخلفية"), null,
                s().music.stopOnBackground, v -> s().music.stopOnBackground = v);
        WebSettingsUi.note(this, g, WebSettingsUi.t(
                "Music respects silent mode and audio focus.",
                "تحترم الموسيقى وضع الصامت وتنازع الصوت."));
    }

    private void buildEngineGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("WebView engine", "محرك عرض الويب"),
                WebSettingsUi.t("JavaScript, storage, cookies, caching and more",
                        "جافاسكربت والتخزين والكوكيز والتخزين المؤقت"), false);
        WebSettingsUi.switchRow(this, g, "JavaScript", null, s().engine.javascript, v -> s().engine.javascript = v);
        WebSettingsUi.switchRow(this, g, "DOM storage", null, s().engine.domStorage, v -> s().engine.domStorage = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Cookies", "الكوكيز"), null,
                s().engine.cookies, v -> s().engine.cookies = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Third-party cookies", "كوكيز الطرف الثالث"), null,
                s().engine.thirdPartyCookies, v -> s().engine.thirdPartyCookies = v);
        String[] uaModes = {WebSettingsUi.t("Device default", "افتراضي الجهاز"),
                WebSettingsUi.t("Mobile browser", "متصفح جوال"),
                WebSettingsUi.t("Desktop browser", "متصفح سطح مكتب"),
                WebSettingsUi.t("Custom", "مخصص")};
        int uaIndex = WebAppSettings.UA_DESKTOP.equals(s().engine.userAgentMode) ? 2
                : WebAppSettings.UA_MOBILE.equals(s().engine.userAgentMode) ? 1
                : WebAppSettings.UA_CUSTOM.equals(s().engine.userAgentMode) ? 3 : 0;
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("User agent", "معرّف المتصفح"), uaModes, uaIndex,
                index -> s().engine.userAgentMode = index == 2 ? WebAppSettings.UA_DESKTOP
                        : index == 1 ? WebAppSettings.UA_MOBILE
                        : index == 3 ? WebAppSettings.UA_CUSTOM : WebAppSettings.UA_DEFAULT);
        WebSettingsUi.multilineRow(this, g, WebSettingsUi.t("Custom user agent", "معرّف مخصص"),
                "Mozilla/5.0 ...", s().engine.customUserAgent, v -> s().engine.customUserAgent = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Pinch zoom", "التكبير باللمس"), null,
                s().engine.zoom, v -> s().engine.zoom = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Zoom buttons", "أزرار التكبير"), null,
                s().engine.showZoomControls, v -> s().engine.showZoomControls = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Text zoom (50-200%)", "تكبير النص (50-200%)"),
                s().engine.textZoom, v -> s().engine.textZoom = v);
        String[] cacheModes = {WebSettingsUi.t("Default", "افتراضي"),
                WebSettingsUi.t("No cache", "بدون تخزين مؤقت"),
                WebSettingsUi.t("Prefer cache", "تفضيل التخزين المؤقت"),
                WebSettingsUi.t("Cache only", "التخزين المؤقت فقط")};
        int cacheIndex = WebAppSettings.CACHE_NO_CACHE.equals(s().engine.cacheMode) ? 1
                : WebAppSettings.CACHE_CACHE_ELSE_NETWORK.equals(s().engine.cacheMode) ? 2
                : WebAppSettings.CACHE_CACHE_ONLY.equals(s().engine.cacheMode) ? 3 : 0;
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Cache mode", "وضع التخزين المؤقت"), cacheModes,
                cacheIndex, index -> s().engine.cacheMode = index == 1 ? WebAppSettings.CACHE_NO_CACHE
                        : index == 2 ? WebAppSettings.CACHE_CACHE_ELSE_NETWORK
                        : index == 3 ? WebAppSettings.CACHE_CACHE_ONLY : WebAppSettings.CACHE_DEFAULT);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Allow popup windows", "السماح بالنوافذ المنبثقة"), null,
                s().engine.popups, v -> s().engine.popups = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("File uploads", "رفع الملفات"), null,
                s().engine.fileUpload, v -> s().engine.fileUpload = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("File downloads", "تنزيل الملفات"), null,
                s().engine.downloads, v -> s().engine.downloads = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Media needs a user gesture",
                        "الوسائط تتطلب لمسة من المستخدم"), null,
                s().engine.mediaGestureRequired, v -> s().engine.mediaGestureRequired = v);
        String[] mixedModes = {WebSettingsUi.t("Compatibility (recommended)", "توافق (موصى به)"),
                WebSettingsUi.t("Block mixed content", "حظر المحتوى المختلط")};
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Mixed content", "المحتوى المختلط"), mixedModes,
                "never".equals(s().engine.mixedContent) ? 1 : 0,
                index -> s().engine.mixedContent = index == 1 ? "never" : "compatibility");
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Safe browsing", "التصفح الآمن"), null,
                s().engine.safeBrowsing, v -> s().engine.safeBrowsing = v);
    }

    private void buildLinksGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Links and navigation", "الروابط والتنقل"),
                WebSettingsUi.t("Internal hosts, external browser and deep links",
                        "النطاقات الداخلية والمتصفح الخارجي والروابط العميقة"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Keep navigation inside the app",
                        "إبقاء التنقل داخل التطبيق"), null,
                s().links.allowInAppNavigation, v -> s().links.allowInAppNavigation = v);
        WebSettingsUi.multilineRow(this, g, WebSettingsUi.t("Allowed hosts (one per line)",
                        "النطاقات المسموح بها (سطر لكل نطاق)"), "example.com",
                String.join("\n", s().links.allowedHosts), v -> {
                    s().links.allowedHosts.clear();
                    for (String line : v.split("\n")) {
                        String host = line.trim();
                        if (!host.isEmpty()) {
                            s().links.allowedHosts.add(host);
                        }
                    }
                });
        String[] modes = {WebSettingsUi.t("External browser", "المتصفح الخارجي"),
                WebSettingsUi.t("Ask every time", "اسأل في كل مرة"),
                WebSettingsUi.t("Inside the app", "داخل التطبيق")};
        int modeIndex = WebAppSettings.EXTERNAL_ASK.equals(s().links.externalMode) ? 1
                : WebAppSettings.EXTERNAL_IN_APP.equals(s().links.externalMode) ? 2 : 0;
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("External links", "الروابط الخارجية"), modes,
                modeIndex, index -> s().links.externalMode = index == 1 ? WebAppSettings.EXTERNAL_ASK
                        : index == 2 ? WebAppSettings.EXTERNAL_IN_APP : WebAppSettings.EXTERNAL_BROWSER);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Deep links", "الروابط العميقة"), null,
                s().links.deepLinks, v -> s().links.deepLinks = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Deep link host", "نطاق الروابط العميقة"),
                "example.com", s().links.deepLinkHost, v -> s().links.deepLinkHost = v.trim());
        String[] backModes = {WebSettingsUi.t("Browser history", "سجل التصفح"),
                WebSettingsUi.t("Exit immediately", "خروج مباشر"),
                WebSettingsUi.t("Ask before exit", "تأكيد قبل الخروج")};
        int backIndex = WebAppSettings.BACK_EXIT.equals(s().links.backBehavior) ? 1
                : WebAppSettings.BACK_CONFIRM.equals(s().links.backBehavior) ? 2 : 0;
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Back button", "زر الرجوع"), backModes,
                backIndex, index -> s().links.backBehavior = index == 1 ? WebAppSettings.BACK_EXIT
                        : index == 2 ? WebAppSettings.BACK_CONFIRM : WebAppSettings.BACK_HISTORY);
    }

    private void buildPagesGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Pages and errors", "الصفحات والأخطاء"),
                WebSettingsUi.t("Restore state, offline and error screens",
                        "استعادة الحالة وصفحات الخطأ والانقطاع"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Restore last page", "استعادة آخر صفحة"), null,
                s().pages.restoreLastPage, v -> s().pages.restoreLastPage = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Reload when returning to the app",
                        "إعادة التحميل عند العودة للتطبيق"), null,
                s().pages.reloadOnResume, v -> s().pages.reloadOnResume = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Custom error page", "صفحة خطأ مخصصة"), null,
                s().pages.customErrorPage, v -> s().pages.customErrorPage = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Error title", "عنوان الخطأ"), "",
                s().pages.errorTitle, v -> s().pages.errorTitle = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Error message", "رسالة الخطأ"), "",
                s().pages.errorMessage, v -> s().pages.errorMessage = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Custom offline page", "صفحة انقطاع مخصصة"), null,
                s().pages.customOfflinePage, v -> s().pages.customOfflinePage = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Offline title", "عنوان الانقطاع"), "",
                s().pages.offlineTitle, v -> s().pages.offlineTitle = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Offline message", "رسالة الانقطاع"), "",
                s().pages.offlineMessage, v -> s().pages.offlineMessage = v);
    }

    private void buildInjectionGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Custom CSS and JavaScript", "أكواد CSS وJavaScript مخصصة"),
                WebSettingsUi.t("Injected into every page", "تُحقن في كل صفحة"), false);
        WebSettingsUi.multilineRow(this, g, "CSS", "body { background: #000; }",
                s().injection.css, v -> s().injection.css = v);
        WebSettingsUi.multilineRow(this, g, "JavaScript", "console.log('ready');",
                s().injection.js, v -> s().injection.js = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Inject as soon as the page starts",
                        "الحقن عند بدء تحميل الصفحة"), null,
                s().injection.injectOnPageStart, v -> s().injection.injectOnPageStart = v);
    }

    private void buildActivationGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Activation codes", "رموز التفعيل"),
                WebSettingsUi.t("Local codes or an online verification server",
                        "رموز محلية أو خادم تحقق عبر الإنترنت"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Require activation", "تفعيل نظام الرموز"), null,
                s().activation.enabled, v -> s().activation.enabled = v);
        String[] modes = {WebSettingsUi.t("Local codes", "رموز محلية"),
                WebSettingsUi.t("Online server", "خادم عبر الإنترنت")};
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Verification mode", "طريقة التحقق"), modes,
                WebAppSettings.ACTIVATION_REMOTE.equals(s().activation.mode) ? 1 : 0,
                index -> s().activation.mode = index == 1
                        ? WebAppSettings.ACTIVATION_REMOTE : WebAppSettings.ACTIVATION_LOCAL);
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("Manage codes", "إدارة الرموز"),
                WebSettingsUi.t(s().activation.codes.size() + " codes",
                        s().activation.codes.size() + " رمز"), this::showCodesEditor);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Verification URL", "رابط التحقق"),
                "https://example.com/verify", s().activation.remoteUrl, v -> s().activation.remoteUrl = v.trim());
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Ask on every launch", "طلب التفعيل عند كل تشغيل"),
                null, s().activation.requireEveryLaunch, v -> s().activation.requireEveryLaunch = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Stay activated after success",
                        "البقاء مفعّلاً بعد النجاح"), null,
                s().activation.keepAfterSuccess, v -> s().activation.keepAfterSuccess = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Dialog title", "عنوان نافذة التفعيل"), "",
                s().activation.dialogTitle, v -> s().activation.dialogTitle = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Dialog message", "محتوى نافذة التفعيل"), "",
                s().activation.dialogMessage, v -> s().activation.dialogMessage = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Button text", "نص الزر"), "",
                s().activation.buttonText, v -> s().activation.buttonText = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Input hint", "نص حقل الإدخال"), "",
                s().activation.hintText, v -> s().activation.hintText = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Wrong code message", "رسالة الرمز الخاطئ"), "",
                s().activation.errorInvalid, v -> s().activation.errorInvalid = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Expired code message", "رسالة الرمز المنتهي"), "",
                s().activation.errorExpired, v -> s().activation.errorExpired = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Used code message", "رسالة الرمز المستخدم"), "",
                s().activation.errorUsed, v -> s().activation.errorUsed = v);
        WebSettingsUi.note(this, g, WebSettingsUi.t(
                "Local codes are stored inside the APK; keep the online mode for stronger control.",
                "الرموز المحلية تُخزَّن داخل الـ APK؛ استخدم الوضع عبر الإنترنت لتحكم أقوى."));
    }

    private void showCodesEditor() {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int padding = WebSettingsUi.dp(this, 16);
        list.setPadding(padding, padding, padding, padding);

        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> {
            list.removeAllViews();
            for (int i = 0; i < s().activation.codes.size(); i++) {
                WebAppSettings.Code code = s().activation.codes.get(i);
                TextView row = new TextView(this);
                row.setText(code.value + "  ·  "
                        + (code.maxUses <= 0 ? WebSettingsUi.t("unlimited", "غير محدود")
                        : code.maxUses + " " + WebSettingsUi.t("uses", "استخدام"))
                        + (code.oneTime ? "  ·  " + WebSettingsUi.t("one-time", "لمرة واحدة") : ""));
                row.setTextSize(14f);
                row.setPadding(0, WebSettingsUi.dp(this, 10), 0, WebSettingsUi.dp(this, 10));
                int index = i;
                row.setOnClickListener(v -> editCode(index, refresh[0]));
                list.addView(row);
            }
            if (s().activation.codes.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText(WebSettingsUi.t("No codes yet", "لا توجد رموز بعد"));
                empty.setTextSize(13f);
                list.addView(empty);
            }
        };
        refresh[0].run();

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(list);
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Activation codes", "رموز التفعيل"))
                .setView(scroll)
                .setPositiveButton(WebSettingsUi.t("Add", "إضافة"), (d, w) -> editCode(-1, refresh[0]))
                .setNegativeButton(WebSettingsUi.t("Close", "إغلاق"), null)
                .show();
    }

    private void editCode(int index, Runnable onChanged) {
        WebAppSettings.Code code = index >= 0 ? s().activation.codes.get(index) : new WebAppSettings.Code();
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = WebSettingsUi.dp(this, 16);
        form.setPadding(padding, padding, padding, padding);

        EditText value = field(form, WebSettingsUi.t("Code", "الرمز"), code.value);
        EditText maxUses = field(form, WebSettingsUi.t("Max uses (0 = unlimited)", "أقصى استخدام (0 = غير محدود)"),
                String.valueOf(code.maxUses));
        EditText start = field(form, WebSettingsUi.t("Start date (yyyy-MM-dd)", "تاريخ البداية (yyyy-MM-dd)"),
                code.startDate);
        EditText end = field(form, WebSettingsUi.t("End date (yyyy-MM-dd)", "تاريخ النهاية (yyyy-MM-dd)"),
                code.endDate);

        com.google.android.material.switchmaterial.SwitchMaterial oneTime =
                new com.google.android.material.switchmaterial.SwitchMaterial(this);
        oneTime.setText(WebSettingsUi.t("One-time code", "رمز لمرة واحدة"));
        oneTime.setChecked(code.oneTime);
        form.addView(oneTime);

        com.google.android.material.switchmaterial.SwitchMaterial enabled =
                new com.google.android.material.switchmaterial.SwitchMaterial(this);
        enabled.setText(WebSettingsUi.t("Enabled", "مفعّل"));
        enabled.setChecked(code.enabled);
        form.addView(enabled);

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(index >= 0 ? WebSettingsUi.t("Edit code", "تعديل الرمز")
                        : WebSettingsUi.t("New code", "رمز جديد"))
                .setView(form)
                .setPositiveButton(WebSettingsUi.t("Save", "حفظ"), (d, w) -> {
                    code.value = value.getText().toString().trim();
                    try {
                        code.maxUses = Integer.parseInt(maxUses.getText().toString().trim());
                    } catch (NumberFormatException e) {
                        code.maxUses = 0;
                    }
                    code.startDate = start.getText().toString().trim();
                    code.endDate = end.getText().toString().trim();
                    code.oneTime = oneTime.isChecked();
                    code.enabled = enabled.isChecked();
                    if (!code.value.isEmpty()) {
                        if (index < 0) {
                            s().activation.codes.add(code);
                        } else {
                            s().activation.codes.set(index, code);
                        }
                        onChanged.run();
                    }
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null);
        if (index >= 0) {
            builder.setNeutralButton(WebSettingsUi.t("Delete", "حذف"), (d, w) -> {
                s().activation.codes.remove(index);
                onChanged.run();
            });
        }
        builder.show();
    }

    private EditText field(LinearLayout parent, String hint, String value) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setText(value == null ? "" : value);
        input.setSingleLine(true);
        parent.addView(input);
        return input;
    }

    private void buildDnsGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Custom DNS", "DNS مخصص"),
                WebSettingsUi.t("Secure DNS over HTTPS for the app's own requests",
                        "DNS آمن عبر HTTPS لطلبات التطبيق الداخلية"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Enable custom DNS", "تفعيل DNS المخصص"), null,
                s().dns.enabled, v -> s().dns.enabled = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("DNS over HTTPS endpoint", "عنوان DNS الآمن"),
                "https://cloudflare-dns.com/dns-query", s().dns.dohUrl, v -> s().dns.dohUrl = v.trim());
        WebSettingsUi.note(this, g, WebSettingsUi.t(
                "Android does not allow one app to change the system resolver, so this endpoint is used by "
                        + "the app's own connectivity and activation checks only.",
                "لا يسمح أندرويد لتطبيق واحد بتغيير محلل النظام، لذا يُستخدم هذا العنوان في فحوصات "
                        + "الاتصال والتفعيل الخاصة بالتطبيق فقط."));
    }

    private void buildPopupGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Popup notice", "الإعلان المنبثق"),
                WebSettingsUi.t("Styled notice with scheduling rules", "نافذة منسقة بقواعد عرض"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Enable popup", "تفعيل الإعلان"), null,
                s().popup.enabled, v -> s().popup.enabled = v);
        String[] themes = {WebSettingsUi.t("Light", "فاتح"), WebSettingsUi.t("Dark", "داكن")};
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Theme", "النمط"), themes,
                WebAppSettings.THEME_DARK.equals(s().popup.theme) ? 1 : 0, index -> {
                    s().popup.theme = index == 1 ? WebAppSettings.THEME_DARK : WebAppSettings.THEME_LIGHT;
                    if (index == 1) {
                        s().popup.backgroundColor = "#111827";
                        s().popup.titleColor = "#F9FAFB";
                        s().popup.textColor = "#D1D5DB";
                    }
                });
        WebSettingsUi.colorRow(this, g, WebSettingsUi.t("Background", "الخلفية"),
                s().popup.backgroundColor, v -> s().popup.backgroundColor = v);
        WebSettingsUi.colorRow(this, g, WebSettingsUi.t("Title color", "لون العنوان"),
                s().popup.titleColor, v -> s().popup.titleColor = v);
        WebSettingsUi.colorRow(this, g, WebSettingsUi.t("Text color", "لون النص"),
                s().popup.textColor, v -> s().popup.textColor = v);
        WebSettingsUi.colorRow(this, g, WebSettingsUi.t("Button color", "لون الزر"),
                s().popup.accentColor, v -> s().popup.accentColor = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Corner radius (dp)", "استدارة الزوايا (dp)"),
                s().popup.cornerRadiusDp, v -> s().popup.cornerRadiusDp = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Elevation (dp)", "الظل (dp)"),
                s().popup.elevationDp, v -> s().popup.elevationDp = v);
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("Popup icon", "أيقونة الإعلان"),
                fileLabel(s().popup.storedIcon), () -> pickFile(new String[]{"image/*"}, uri -> {
                    try {
                        s().popup.storedIcon = WebMediaStore.storeFromUri(this, scId, uri, "popup_icon");
                    } catch (Exception e) {
                        toast(e);
                    }
                }));
        WebSettingsUi.actionRow(this, g, WebSettingsUi.t("Popup image", "صورة الإعلان"),
                fileLabel(s().popup.storedImage), () -> pickFile(new String[]{"image/*"}, uri -> {
                    try {
                        s().popup.storedImage = WebMediaStore.storeFromUri(this, scId, uri, "popup_image");
                    } catch (Exception e) {
                        toast(e);
                    }
                }));
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Icon above the title", "الأيقونة أعلى العنوان"),
                null, s().popup.iconOnTop, v -> s().popup.iconOnTop = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Title", "العنوان"), "", s().popup.title,
                v -> s().popup.title = v);
        WebSettingsUi.multilineRow(this, g, WebSettingsUi.t("Content", "المحتوى"), "",
                s().popup.content, v -> s().popup.content = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Button text", "نص الزر"), "", s().popup.buttonText,
                v -> s().popup.buttonText = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Button link", "رابط الزر"), "https://...",
                s().popup.buttonUrl, v -> s().popup.buttonUrl = v.trim());
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Second button text", "نص الزر الثاني"), "",
                s().popup.secondaryText, v -> s().popup.secondaryText = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Second button link", "رابط الزر الثاني"), "",
                s().popup.secondaryUrl, v -> s().popup.secondaryUrl = v.trim());
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Show on launch", "عرض عند التشغيل"), null,
                s().popup.showOnLaunch, v -> s().popup.showOnLaunch = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Show when offline", "عرض عند انقطاع الإنترنت"),
                null, s().popup.showOnOffline, v -> s().popup.showOnOffline = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Delay before showing (ms)", "تأخير الظهور (مللي)"),
                s().popup.delayMs, v -> s().popup.delayMs = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Auto close after (ms, 0 = never)",
                        "إغلاق تلقائي بعد (مللي، 0 = أبداً)"),
                s().popup.displayDurationMs, v -> s().popup.displayDurationMs = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Once per app version", "مرة لكل إصدار"), null,
                s().popup.oncePerVersion, v -> s().popup.oncePerVersion = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Show on every launch", "عرض عند كل تشغيل"), null,
                s().popup.everyLaunch, v -> s().popup.everyLaunch = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Valid from (yyyy-MM-dd)", "صالح من (yyyy-MM-dd)"), "",
                s().popup.validFrom, v -> s().popup.validFrom = v.trim());
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Valid until (yyyy-MM-dd)", "صالح حتى (yyyy-MM-dd)"), "",
                s().popup.validUntil, v -> s().popup.validUntil = v.trim());
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Max impressions (0 = unlimited)",
                        "أقصى عدد مرات عرض (0 = غير محدود)"),
                s().popup.maxImpressions, v -> s().popup.maxImpressions = v);
        WebSettingsUi.numberRow(this, g, WebSettingsUi.t("Width (% of screen)", "العرض (% من الشاشة)"),
                s().popup.widthPercent, v -> s().popup.widthPercent = v);
        String[] positions = {WebSettingsUi.t("Center", "وسط"), WebSettingsUi.t("Bottom", "أسفل"),
                WebSettingsUi.t("Top", "أعلى")};
        int position = "bottom".equals(s().popup.position) ? 1 : "top".equals(s().popup.position) ? 2 : 0;
        WebSettingsUi.choiceRow(this, g, WebSettingsUi.t("Position", "الموضع"), positions, position,
                index -> s().popup.position = index == 1 ? "bottom" : index == 2 ? "top" : "center");
    }

    private void buildTranslateGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("Auto translate", "الترجمة التلقائية"),
                WebSettingsUi.t("Translates page text in place", "يترجم نص الصفحة في مكانه"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Enable translation", "تفعيل الترجمة"), null,
                s().translate.enabled, v -> s().translate.enabled = v);
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Target language", "اللغة الهدف"), "ar",
                s().translate.targetLanguage, v -> s().translate.targetLanguage = v.trim());
        WebSettingsUi.textRow(this, g, WebSettingsUi.t("Source language (auto = detect)", "اللغة المصدر"),
                "auto", s().translate.sourceLanguage, v -> s().translate.sourceLanguage = v.trim());
        WebSettingsUi.multilineRow(this, g, WebSettingsUi.t("Excluded hosts (one per line)",
                        "نطاقات مستثناة (سطر لكل نطاق)"), "example.com",
                String.join("\n", s().translate.excludedHosts), v -> {
                    s().translate.excludedHosts.clear();
                    for (String line : v.split("\n")) {
                        String host = line.trim();
                        if (!host.isEmpty()) {
                            s().translate.excludedHosts.add(host);
                        }
                    }
                });
        WebSettingsUi.note(this, g, WebSettingsUi.t(
                "Translation needs a network connection and sends page text to the translation service.",
                "تتطلب الترجمة اتصالاً بالإنترنت وتُرسل نص الصفحة إلى خدمة الترجمة."));
    }

    private void buildPermissionsGroup() {
        WebSettingsUi.Group g = WebSettingsUi.addGroup(this, container,
                WebSettingsUi.t("App permissions", "صلاحيات التطبيق"),
                WebSettingsUi.t("Declared in the generated manifest", "تُعلن في ملف البيان الناتج"), false);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Camera", "الكاميرا"), null,
                s().permissions.camera, v -> s().permissions.camera = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Microphone", "الميكروفون"), null,
                s().permissions.microphone, v -> s().permissions.microphone = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Storage (Android 12 and below)",
                        "التخزين (أندرويد 12 وأقدم)"), null,
                s().permissions.storage, v -> s().permissions.storage = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Location", "الموقع"), null,
                s().permissions.location, v -> s().permissions.location = v);
        WebSettingsUi.switchRow(this, g, WebSettingsUi.t("Notifications", "الإشعارات"), null,
                s().permissions.notifications, v -> s().permissions.notifications = v);
    }

    private String fileLabel(String path) {
        if (path == null || path.isEmpty()) {
            return WebSettingsUi.t("Not selected", "لم يتم الاختيار");
        }
        java.io.File file = new java.io.File(path);
        return file.isFile() ? file.getName() : WebSettingsUi.t("Missing file", "ملف مفقود");
    }

    private void toast(Exception e) {
        Toast.makeText(this, e.getMessage() == null ? "Error" : e.getMessage(), Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
    }

    private void save(boolean finishAfter) {
        List<String> errors = s().validate();
        if (!errors.isEmpty()) {
            StringBuilder message = new StringBuilder();
            for (String error : errors) {
                message.append("• ").append(error).append('\n');
            }
            new MaterialAlertDialogBuilder(this)
                    .setTitle(WebSettingsUi.t("Check these settings", "تحقق من هذه الإعدادات"))
                    .setMessage(message.toString().trim())
                    .setPositiveButton(WebSettingsUi.t("OK", "حسناً"), null)
                    .show();
            return;
        }
        config.syncFromSettings();
        config.save(scId);
        applyToProject();
        Toast.makeText(this, WebSettingsUi.t("Settings saved", "تم حفظ الإعدادات"),
                Toast.LENGTH_SHORT).show();
        if (finishAfter) {
            finish();
        }
    }

    private void applyToProject() {
        WebProjectMetadataApplier.apply(scId, s());
    }

    private void startBuild() {
        List<String> errors = s().validate();
        if (!errors.isEmpty()) {
            save(false);
            return;
        }
        save(false);
        WebBuildProgressDialog dialog = new WebBuildProgressDialog(this, scId, apkPath -> {
        });
        dialog.start();
    }
}
