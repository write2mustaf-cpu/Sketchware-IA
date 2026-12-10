package com.besome.sketch.lib.base;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface.OnCancelListener;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.AsyncTask.Status;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.ui.LoadingDialog;
import com.google.firebase.analytics.FirebaseAnalytics;

import java.util.ArrayList;

import pro.sketchware.core.BackgroundTask;
import pro.sketchware.workspace.RecentProjectsRegistry;
import dev.chrisbanes.insetter.Insetter;
import pro.sketchware.diagnostics.Diagnostics;
import pro.sketchware.dialogs.ProgressDialog;
import pro.sketchware.utility.StoragePermission;
import pro.sketchware.utility.SystemBarInsets;
import pro.sketchware.utility.TranslationFunction;
import pro.sketchware.utility.theme.ThemeManager;
import pro.sketchware.ui.LuxeUi;

public abstract class BaseAppCompatActivity extends AppCompatActivity {
    /**
     * Whether this screen handles the system bar insets itself. Since Sketchware targets API 35+,
     * Android 15+ draws every Activity edge-to-edge; the others get padded by the system bars.
     */
    private boolean laysOutEdgeToEdge;

    public FirebaseAnalytics mAnalytics;

    @Deprecated
    public Context e;
    public Activity parent;
    protected ProgressDialog progressDialog;
    private LoadingDialog lottieDialog;
    private ArrayList<BackgroundTask> taskList;

    public void a(BackgroundTask var1) {
        taskList.add(var1);
    }

    public void addTask(BackgroundTask task) {
        taskList.add(task);
    }

    public void a(OnCancelListener cancelListener) {
        if (progressDialog != null && !progressDialog.isShowing()) {
            progressDialog.setOnCancelListener(cancelListener);
            progressDialog.show();
        }
    }

    public void a(String var1) {
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.setMessage(var1);
        }
    }

    public void g() {
        for (BackgroundTask task : taskList) {
            if (task.getStatus() != Status.FINISHED && !task.isCancelled()) {
                task.cancel(true);
            }
        }
        taskList.clear();
    }

    public void h() {
        try {
            if (lottieDialog != null && lottieDialog.isShowing()) {
                lottieDialog.dismiss();
            }
        } catch (Exception var2) {
            lottieDialog = null;
            lottieDialog = new LoadingDialog(this);
        }
    }

    public void i() {
        try {
            if (progressDialog != null && progressDialog.isShowing()) {
                progressDialog.dismiss();
            }
        } catch (Exception var2) {
            progressDialog = null;
            progressDialog = new ProgressDialog(this);
        }

    }

    public boolean isStoragePermissionGranted() {
        return StoragePermission.isGranted(this);
    }

    public boolean j() {
        return isStoragePermissionGranted();
    }

    public void k() {
        if (lottieDialog != null && !lottieDialog.isShowing() && !isFinishing()) {
            lottieDialog.show();
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyThemeOverlay(this);
        super.onCreate(savedInstanceState);
        e = getApplicationContext();
        taskList = new ArrayList<>();
        lottieDialog = new LoadingDialog(this);
        RecentProjectsRegistry.a(getApplicationContext(), false);
        progressDialog = new ProgressDialog(this);
        mAnalytics = FirebaseAnalytics.getInstance(this);
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        LuxeUi.install(this);
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        LuxeUi.install(this);
    }

    @Override
    public void setContentView(View view, ViewGroup.LayoutParams params) {
        super.setContentView(view, params);
        LuxeUi.install(this);
    }

    @Override
    public void onDestroy() {
        g();
        if (lottieDialog != null && lottieDialog.isShowing()) {
            lottieDialog.cancelAnimation();
        }
        super.onDestroy();
    }

    @Override
    public void onPause() {
        if (lottieDialog != null && lottieDialog.isShowing()) {
            lottieDialog.pauseAnimation();
        }
        super.onPause();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (ThemeManager.recreateIfThemeChanged(this)) {
            return;
        }
        if (pro.sketchware.utility.theme.ButtonStyleManager.recreateIfStyleChanged(this)) {
            return;
        }
        if (lottieDialog != null && lottieDialog.isShowing()) {
            lottieDialog.resumeAnimation();
        }
        Diagnostics.showPendingCrashPrompt(this);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && Diagnostics.isEnabled()) {
            try {
                Diagnostics.trackTap(findViewAt(getWindow().getDecorView(),
                        event.getRawX(), event.getRawY()));
            } catch (Throwable ignored) {
            }
        }
        return super.dispatchTouchEvent(event);
    }

    private static View findViewAt(View root, float x, float y) {
        if (!(root instanceof android.view.ViewGroup group)) {
            return root;
        }
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) {
                continue;
            }
            Rect bounds = new Rect();
            if (child.getGlobalVisibleRect(bounds)
                    && bounds.contains((int) x, (int) y)) {
                View nested = findViewAt(child, x, y);
                return nested == null ? child : nested;
            }
        }
        return root;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (parent != null) {
            return parent.onCreateOptionsMenu(menu);
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (parent != null) {
            return parent.onOptionsItemSelected(item);
        }
        return false;
    }

    public void handleInsetts(View root) {
        Insetter.builder()
                .padding(WindowInsetsCompat.Type.navigationBars())
                .applyToView(root);
    }

    @Override
    public Resources getResources() {
        return TranslationFunction.wrapResources(this, super.getResources());
    }

    @Override
    protected void onPostCreate(@Nullable Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        if (!laysOutEdgeToEdge) {
            SystemBarInsets.keepContentClear(this);
        }
    }

    protected void enableEdgeToEdgeNoContrast() {
        laysOutEdgeToEdge = true;
        SystemBarStyle systemBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT);
        EdgeToEdge.enable(this, systemBarStyle);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
    }
}
