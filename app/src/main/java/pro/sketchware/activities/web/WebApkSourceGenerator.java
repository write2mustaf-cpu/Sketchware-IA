package pro.sketchware.activities.web;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import pro.sketchware.SketchApplication;
import pro.sketchware.activities.web.gen.WebActivationBuilder;
import pro.sketchware.activities.web.gen.WebPopupBuilder;
import pro.sketchware.activities.web.gen.WebResBuilder;
import pro.sketchware.activities.web.gen.WebSourceBuilder;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.workspace.ProjectWorkspaceManager;

/**
 * Turns a {@link WebProjectConfig} into a complete, compilable Android project: sources,
 * resources, assets and the manifest entries required by every enabled feature.
 */
public class WebApkSourceGenerator {

    private static final Pattern MANIFEST_ROOT = Pattern.compile("(<manifest[^>]*>)");
    private static final Pattern APPLICATION_TAG = Pattern.compile("<application([^>]*)>");
    private static final Pattern MAIN_ACTIVITY = Pattern.compile(
            "<activity\\b[^>]*android:name\\s*=\\s*\"[^\"]*MainActivity\"[^>]*>");
    private static final Pattern ICON_ATTR = Pattern.compile("android:icon\\s*=\\s*\"[^\"]*\"");
    private static final Pattern ROUND_ICON_ATTR = Pattern.compile("android:roundIcon\\s*=\\s*\"[^\"]*\"");

    public static void injectIntoWorkspace(String scId, ProjectWorkspaceManager workspace, WebProjectConfig config) {
        if (workspace == null || config == null) {
            return;
        }
        WebAppSettings settings = config.settings == null ? WebAppSettings.defaults() : config.settings;
        settings.normalize();
        if (settings.identity.appName == null || settings.identity.appName.trim().isEmpty()) {
            settings.identity.appName = config.appName;
        }
        if (settings.identity.packageName == null || settings.identity.packageName.trim().isEmpty()) {
            settings.identity.packageName = workspace.packageName;
        }
        if (workspace.packageName != null && !workspace.packageName.trim().isEmpty()) {
            settings.identity.packageName = workspace.packageName;
        }

        String startUrl;
        if (config.isUrlMode()) {
            startUrl = config.url;
        } else {
            String page = WebProjectStore.startPageOrDefault(scId, config);
            copyWebFiles(scId, workspace);
            startUrl = "file:///android_asset/www/" + page;
        }

        try {
            WebMediaStore.generateIcons(scId, settings);
        } catch (Exception ignored) {
        }
        if (settings.splash.enabled && settings.splash.showLogo) {
            try {
                WebMediaStore.generateSplashLogo(scId, settings);
            } catch (Exception ignored) {
            }
        }

        writeSources(workspace, settings, startUrl);
        WebResBuilder.writeResources(scId, workspace, settings);
        WebResBuilder.writeActivationAssets(workspace, settings);
        patchManifest(workspace, settings, config);
    }

    private static void copyWebFiles(String scId, ProjectWorkspaceManager workspace) {
        File source = new File(WebProjectConfig.wwwDir(scId));
        if (!source.isDirectory()) {
            return;
        }
        File destination = new File(workspace.assetsPath, "www");
        if (destination.exists()) {
            FileUtil.deleteFile(destination.getAbsolutePath());
        }
        FileUtil.makeDir(destination.getAbsolutePath());
        try {
            FileUtil.copyDirectory(source, destination);
        } catch (Exception ignored) {
        }
    }

    private static void writeSources(ProjectWorkspaceManager workspace, WebAppSettings settings, String startUrl) {
        String packageName = workspace.packageName == null ? "" : workspace.packageName.trim();
        if (packageName.isEmpty()) {
            packageName = "pro.sketchware.webapp.generated";
        }
        settings.identity.packageName = packageName;
        File javaDir = (workspace.packageNameAsFolders == null || workspace.packageNameAsFolders.isEmpty())
                ? new File(workspace.javaFilesPath)
                : new File(workspace.javaFilesPath, workspace.packageNameAsFolders);
        FileUtil.makeDir(javaDir.getAbsolutePath());

        write(javaDir, "WebConfig.java", WebSourceBuilder.webConfig(settings, startUrl));
        write(javaDir, "PopupConfig.java", WebPopupBuilder.popupConfig(packageName, settings,
                !settings.popup.storedIcon.isEmpty(), !settings.popup.storedImage.isEmpty()));
        write(javaDir, "WebPopup.java", WebPopupBuilder.popup(packageName));
        write(javaDir, "WebActivation.java", WebActivationBuilder.activation(packageName));
        write(javaDir, "WebMusicPlayer.java", WebSourceBuilder.musicPlayer(packageName));
        write(javaDir, "MainActivity.java", mainActivityTemplate(packageName));
    }

    private static void write(File dir, String name, String content) {
        FileUtil.writeFile(new File(dir, name).getAbsolutePath(), content);
    }

    static String mainActivityTemplate(String packageName) {
        try (InputStream input = SketchApplication.getContext().getAssets()
                .open("web_templates/MainActivity.java.tpl")) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toString("UTF-8").replace("{{PACKAGE}}", packageName);
        } catch (Exception e) {
            throw new IllegalStateException("Missing MainActivity template", e);
        }
    }

    // ------------------------------------------------------------------
    // Manifest
    // ------------------------------------------------------------------

    private static void patchManifest(ProjectWorkspaceManager workspace, WebAppSettings settings,
                                      WebProjectConfig config) {
        String path = workspace.androidManifestPath;
        if (path == null || !new File(path).isFile()) {
            return;
        }
        boolean cleartext = (config.isUrlMode() && config.url != null
                && config.url.toLowerCase(Locale.ROOT).startsWith("http://"))
                || (settings.activation.enabled
                && WebAppSettings.ACTIVATION_REMOTE.equals(settings.activation.mode)
                && settings.activation.remoteUrl != null
                && settings.activation.remoteUrl.toLowerCase(Locale.ROOT).startsWith("http://"));
        FileUtil.writeFile(path, patchManifestXml(FileUtil.readFile(path), settings, cleartext));
    }

    static String patchManifestXml(String xml, WebAppSettings settings, boolean cleartextNeeded) {
        if (xml == null) {
            return "";
        }
        StringBuilder permissions = new StringBuilder();
        permissions.append(permission(xml, "android.permission.INTERNET", ""));
        permissions.append(permission(xml, "android.permission.ACCESS_NETWORK_STATE", ""));
        if (settings.permissions.camera) {
            permissions.append(permission(xml, "android.permission.CAMERA", ""));
            permissions.append(permission(xml, "android.permission.MODIFY_AUDIO_SETTINGS", ""));
            permissions.append(feature(xml, "android.hardware.camera", "false"));
        }
        if (settings.permissions.microphone) {
            permissions.append(permission(xml, "android.permission.RECORD_AUDIO", ""));
            permissions.append(feature(xml, "android.hardware.microphone", "false"));
        }
        if (settings.permissions.storage) {
            permissions.append(permission(xml, "android.permission.WRITE_EXTERNAL_STORAGE", "28"));
            permissions.append(permission(xml, "android.permission.READ_EXTERNAL_STORAGE", "32"));
        }
        if (settings.permissions.location) {
            permissions.append(permission(xml, "android.permission.ACCESS_FINE_LOCATION", ""));
            permissions.append(permission(xml, "android.permission.ACCESS_COARSE_LOCATION", ""));
        }
        if (settings.permissions.notifications) {
            permissions.append(permission(xml, "android.permission.POST_NOTIFICATIONS", ""));
        }
        if (permissions.length() > 0) {
            Matcher root = MANIFEST_ROOT.matcher(xml);
            if (root.find()) {
                xml = xml.substring(0, root.end()) + "\n" + permissions + xml.substring(root.end());
            }
        }

        Matcher application = APPLICATION_TAG.matcher(xml);
        if (application.find()) {
            String attributes = application.group(1);
            String tag = "<application" + attributes + ">";
            if (cleartextNeeded && !attributes.contains("usesCleartextTraffic")) {
                tag = tag.replace(">", " android:usesCleartextTraffic=\"true\">");
            }
            if (!attributes.contains("android:hardwareAccelerated")) {
                tag = tag.replace(">", " android:hardwareAccelerated=\"true\">");
            }
            if (tag.contains("android:icon=")) {
                tag = ICON_ATTR.matcher(tag).replaceFirst("android:icon=\"@mipmap/ic_launcher_web\"");
            } else {
                tag = tag.replace(">", " android:icon=\"@mipmap/ic_launcher_web\">");
            }
            if (tag.contains("android:roundIcon")) {
                tag = ROUND_ICON_ATTR.matcher(tag)
                        .replaceFirst("android:roundIcon=\"@mipmap/ic_launcher_web\"");
            }
            xml = xml.substring(0, application.start()) + tag + xml.substring(application.end());
        }

        Matcher activity = MAIN_ACTIVITY.matcher(xml);
        if (activity.find()) {
            String tag = activity.group();
            String updated = tag;
            if (updated.contains("android:theme=")) {
                updated = updated.replaceAll("android:theme=\"[^\"]*\"", "android:theme=\"@style/WebAppTheme\"");
            } else {
                updated = updated.replace(">", " android:theme=\"@style/WebAppTheme\">");
            }
            String orientation = "portrait".equals(settings.identity.orientation) ? "portrait"
                    : "landscape".equals(settings.identity.orientation) ? "landscape" : "";
            if (!orientation.isEmpty()) {
                if (updated.contains("android:screenOrientation=")) {
                    updated = updated.replaceAll("android:screenOrientation=\"[^\"]*\"",
                            "android:screenOrientation=\"" + orientation + "\"");
                } else {
                    updated = updated.replace(">", " android:screenOrientation=\"" + orientation + "\">");
                }
            }
            if (settings.links.deepLinks && !settings.links.deepLinkHost.trim().isEmpty()
                    && !updated.contains("android:launchMode=")) {
                updated = updated.replace(">", " android:launchMode=\"singleTop\">");
            }
            xml = xml.substring(0, activity.start()) + updated + xml.substring(activity.end());

            if (settings.links.deepLinks && !settings.links.deepLinkHost.trim().isEmpty()) {
                int closing = xml.indexOf("</activity>", activity.start());
                if (closing > 0) {
                    String host = settings.links.deepLinkHost.trim().toLowerCase(Locale.ROOT);
                    String filter = "\n            <intent-filter android:autoVerify=\"false\">\n"
                            + "                <action android:name=\"android.intent.action.VIEW\"/>\n"
                            + "                <category android:name=\"android.intent.category.DEFAULT\"/>\n"
                            + "                <category android:name=\"android.intent.category.BROWSABLE\"/>\n"
                            + "                <data android:scheme=\"https\" android:host=\"" + host + "\"/>\n"
                            + "            </intent-filter>";
                    xml = xml.substring(0, closing) + filter + xml.substring(closing);
                }
            }
        }
        return xml;
    }

    private static String permission(String xml, String name, String maxSdk) {
        if (xml.contains("android:name=\"" + name + "\"")) {
            return "";
        }
        if (maxSdk.isEmpty()) {
            return "    <uses-permission android:name=\"" + name + "\"/>\n";
        }
        return "    <uses-permission android:name=\"" + name + "\" android:maxSdkVersion=\"" + maxSdk + "\"/>\n";
    }

    private static String feature(String xml, String name, String required) {
        if (xml.contains("android:name=\"" + name + "\"")) {
            return "";
        }
        return "    <uses-feature android:name=\"" + name + "\" android:required=\"" + required + "\"/>\n";
    }
}
