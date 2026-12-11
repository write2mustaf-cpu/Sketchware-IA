package pro.sketchware.activities.web;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import mod.hey.studios.util.ProjectMapUtils;
import mod.jbk.build.BuildProgressReceiver;
import mod.jbk.build.BuiltInLibraries;
import mod.jbk.diagnostic.CompileErrorSaver;
import mod.jbk.diagnostic.MissingFileException;
import pro.sketchware.compiler.ProjectBuilder;
import pro.sketchware.filemanagers.ProjectResourceManager;
import pro.sketchware.filemanagers.ProjectResourceStore;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.workspace.ProjectDataManagerRegistry;
import pro.sketchware.workspace.ProjectWorkspaceManager;
import pro.sketchware.workspace.RecentProjectsRegistry;
import pro.sketchware.workspace.WorkspacePathManager;

/** Builds the APK of a web app project with the compiler that ships inside Sketchware IA. */
public class WebAppBuildRunner implements BuildProgressReceiver {

    public interface Listener {
        void onBuildProgress(String message, int percent);

        void onBuildFinished(boolean success, String message, String apkPath);
    }

    private static final int TOTAL_STEPS = 20;

    private final WeakReference<Context> contextRef;
    private final String scId;
    private final Listener listener;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private volatile boolean running;
    private volatile boolean canceled;
    private volatile boolean finished;

    public WebAppBuildRunner(Context context, String scId, Listener listener) {
        this.contextRef = new WeakReference<>(context.getApplicationContext());
        this.scId = scId;
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    public void cancel() {
        canceled = true;
    }

    public synchronized void start() {
        if (running || finished) {
            return;
        }
        running = true;
        if (canceled) {
            finish(false, "Build canceled.", null);
            return;
        }
        try {
            executor.execute(this::runBuild);
        } catch (RejectedExecutionException e) {
            finish(false, "Build executor is unavailable.", null);
        }
    }

    private void runBuild() {
        Context context = contextRef.get();
        if (context == null) {
            finish(false, "Context unavailable.", null);
            return;
        }
        try {
            WebProjectConfig config = WebProjectConfig.load(scId);
            HashMap<String, Object> metadata = RecentProjectsRegistry.b(scId);
            ProjectWorkspaceManager workspace = new ProjectWorkspaceManager(context, scId);

            progress("Deleting temporary files...", 1);
            FileUtil.deleteFile(workspace.projectMyscPath);
            workspace.c(context);
            workspace.a();
            workspace.a(context, WorkspacePathManager.e("600"));
            if (ProjectMapUtils.getBoolean(metadata, "custom_icon")) {
                String projectDir = WorkspacePathManager.e() + File.separator + scId;
                if (ProjectMapUtils.getBoolean(metadata, "isIconAdaptive", false)) {
                    workspace.aa(projectDir + File.separator + "mipmaps");
                    workspace.createLauncherIconXml(
                            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                                    + "<adaptive-icon xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"
                                    + "    <background android:drawable=\"@mipmap/ic_launcher_background\"/>\n"
                                    + "    <foreground android:drawable=\"@mipmap/ic_launcher_foreground\"/>\n"
                                    + "    <monochrome android:drawable=\"@mipmap/ic_launcher_monochrome\"/>\n"
                                    + "</adaptive-icon>");
                } else {
                    File iconFile = new File(projectDir, "icon.png");
                    if (iconFile.isFile()) {
                        workspace.a(iconFile.getAbsolutePath());
                    }
                }
            }
            if (canceled) {
                finish(false, "Build canceled.", null);
                return;
            }

            progress("Copying web resources...", 2);
            ProjectResourceManager resourceManager = ProjectDataManagerRegistry.d(scId);
            resourceManager.b(workspace.resDirectoryPath + File.separator + "drawable-xhdpi");
            resourceManager = ProjectDataManagerRegistry.d(scId);
            resourceManager.c(workspace.resDirectoryPath + File.separator + "raw");
            resourceManager = ProjectDataManagerRegistry.d(scId);
            resourceManager.a(workspace.assetsPath + File.separator + "fonts");

            var fileManager = ProjectDataManagerRegistry.b(scId);
            if (fileManager.b().isEmpty()) {
                fileManager.a(0, "main");
            }
            var dataManager = ProjectDataManagerRegistry.a(scId);
            var libraryManager = ProjectDataManagerRegistry.c(scId);
            ProjectBuilder builder = new ProjectBuilder(this, context, workspace);
            workspace.a(libraryManager, fileManager, dataManager);
            builder.buildBuiltInLibraryInformation();
            workspace.b(fileManager, dataManager, libraryManager, builder.getBuiltInLibraryManager());
            workspace.f();
            workspace.e();

            progress("Generating WebView activity...", 3);
            WebApkSourceGenerator.injectIntoWorkspace(scId, workspace, config);
            if (canceled) {
                finish(false, "Build canceled.", null);
                return;
            }

            progress("Preparing aapt2...", 5);
            builder.maybeExtractAapt2();
            progress("Extracting built-in libraries...", 6);
            BuiltInLibraries.extractCompileAssets(this);
            if (canceled) {
                finish(false, "Build canceled.", null);
                return;
            }

            progress("Compiling resources...", 8);
            builder.compileResources();
            progress("Generating view binding...", 11);
            builder.generateViewBinding();
            progress("Compiling Java...", 13);
            builder.compileJavaCode();
            progress(builder.getDxRunningText(), 17);
            builder.createDexFilesFromClasses();
            progress("Merging DEX files...", 18);
            builder.getDexFilesReady();
            if (canceled) {
                finish(false, "Build canceled.", null);
                return;
            }

            progress("Building APK...", 19);
            builder.buildApk();
            progress("Signing APK...", 20);
            builder.signDebugApk();
            if (!new File(workspace.finalToInstallApkPath).isFile()) {
                finish(false, "The build finished without producing an APK.", null);
                return;
            }
            finish(true, "Build finished", workspace.finalToInstallApkPath);
        } catch (MissingFileException e) {
            String path = e.getMissingFile() != null ? e.getMissingFile().getAbsolutePath() : "";
            finish(false, "Missing " + (e.isMissingDirectory() ? "directory" : "file") + ": " + path, null);
        } catch (ProjectResourceStore e) {
            new CompileErrorSaver(scId).writeLogsToFile(e.getMessage());
            finish(false, e.getMessage(), null);
        } catch (IllegalStateException e) {
            finish(false, e.getMessage(), null);
        } catch (Throwable t) {
            String stackTrace = Log.getStackTraceString(t);
            new CompileErrorSaver(scId).writeLogsToFile(stackTrace);
            finish(false, stackTrace, null);
        }
    }

    @Override
    public void onProgress(String progress, int step) {
        if (listener != null && progress != null) {
            int percent = step <= 0 ? 0 : (step * 100) / TOTAL_STEPS;
            listener.onBuildProgress(progress, percent);
        }
    }

    private void progress(String message, int step) {
        onProgress(message, step);
    }

    private synchronized void finish(boolean success, String message, String apkPath) {
        if (finished) {
            return;
        }
        finished = true;
        running = false;
        executor.shutdown();
        if (listener != null) {
            listener.onBuildFinished(success, message, apkPath);
        }
    }
}
