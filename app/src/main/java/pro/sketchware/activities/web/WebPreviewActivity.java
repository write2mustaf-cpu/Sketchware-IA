package pro.sketchware.activities.web;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;

import androidx.annotation.Nullable;
import com.besome.sketch.lib.base.BaseAppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;

import java.io.File;

import pro.sketchware.R;

/** Local preview of a web app project before building the APK. */
public class WebPreviewActivity extends BaseAppCompatActivity {

    private static final String EXTRA_SC_ID = "sc_id";

    private WebView webView;

    public static void start(Context context, String scId) {
        Intent intent = new Intent(context, WebPreviewActivity.class);
        intent.putExtra(EXTRA_SC_ID, scId);
        context.startActivity(intent);
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String scId = getIntent().getStringExtra(EXTRA_SC_ID);
        if (scId == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_web_preview);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        WebProjectConfig config = WebProjectConfig.load(scId);
        WebAppSettings settings = config.settings == null
                ? WebAppSettings.defaults() : config.settings.normalize();
        toolbar.setTitle(settings.identity.appName.isEmpty()
                ? getString(R.string.web_preview_title) : settings.identity.appName);

        ProgressBar progress = findViewById(R.id.preview_progress);
        webView = findViewById(R.id.preview_web);
        WebSettings web = webView.getSettings();
        web.setJavaScriptEnabled(settings.engine.javascript);
        web.setDomStorageEnabled(settings.engine.domStorage);
        web.setSupportZoom(settings.engine.zoom);
        web.setBuiltInZoomControls(settings.engine.zoom);
        web.setDisplayZoomControls(false);
        web.setAllowFileAccess(true);
        web.setAllowContentAccess(true);
        web.setTextZoom(settings.engine.textZoom);
        web.setLoadWithOverviewMode(true);
        web.setUseWideViewPort(true);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
            }
        });

        if (config.isUrlMode()) {
            webView.loadUrl(config.url);
        } else {
            String page = WebProjectStore.startPageOrDefault(scId, config);
            File file = new File(WebProjectConfig.wwwDir(scId), page);
            webView.loadUrl("file://" + file.getAbsolutePath());
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
