package pro.sketchware.activities.web;

import java.util.HashMap;

import mod.hey.studios.build.BuildSettings;
import mod.hey.studios.project.ProjectSettings;
import pro.sketchware.workspace.RecentProjectsRegistry;

/** Pushes the web app settings into the project metadata and the compiler's SDK settings. */
public final class WebProjectMetadataApplier {

    private WebProjectMetadataApplier() {
    }

    public static void apply(String scId, WebAppSettings settings) {
        if (settings == null) {
            return;
        }
        settings.normalize();
        try {
            HashMap<String, Object> metadata = RecentProjectsRegistry.b(scId);
            if (!settings.identity.appName.trim().isEmpty()) {
                metadata.put("my_app_name", settings.identity.appName.trim());
                metadata.put("my_ws_name", settings.identity.appName.trim());
            }
            metadata.put("sc_ver_code", String.valueOf(Math.max(1, settings.identity.versionCode)));
            metadata.put("sc_ver_name", settings.identity.versionName.trim().isEmpty()
                    ? "1.0" : settings.identity.versionName.trim());
            if (!settings.identity.packageName.trim().isEmpty()) {
                metadata.put("my_sc_pkg_name", settings.identity.packageName.trim());
            }
            RecentProjectsRegistry.a(scId, metadata);

            int minSdk = Math.max(21, Math.min(36, settings.identity.minSdk));
            int targetSdk = Math.max(minSdk, Math.min(36, settings.identity.targetSdk));
            BuildSettings buildSettings = new BuildSettings(scId);
            buildSettings.setValue(ProjectSettings.SETTING_MINIMUM_SDK_VERSION, String.valueOf(minSdk));
            buildSettings.setValue(ProjectSettings.SETTING_TARGET_SDK_VERSION, String.valueOf(targetSdk));
        } catch (Exception ignored) {
        }
    }
}
