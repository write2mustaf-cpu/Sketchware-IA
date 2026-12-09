package {{PACKAGE}};

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.util.Locale;

/**
 * WebView host of the generated app. Every behaviour is driven by {@link WebConfig},
 * {@link PopupConfig} and the resources produced by Sketchware IA.
 */
public class MainActivity extends Activity {

    private static final int REQUEST_FILE_CHOOSER = 4711;
    private static final int REQUEST_WEB_PERMISSIONS = 4712;
    private static final int REQUEST_LOCATION_PERMISSION = 4713;
    private static final String PREFS = "web_app";

    private WebView webView;
    private ProgressBar progressBar;
    private FrameLayout root;
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingPermissionRequest;
    private String pendingGeoOrigin;
    private GeolocationPermissions.Callback pendingGeoCallback;
    private WebMusicPlayer musicPlayer;
    private boolean pageFailed;
    private boolean initialLoadDone;
    private String failedUrl;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applyWindowFlags();
        buildLayout();
        configureWebView();
        configureCookies();
        int musicId = getResources().getIdentifier("web_music", "raw", getPackageName());
        if (WebConfig.MUSIC && musicId != 0) {
            musicPlayer = new WebMusicPlayer(this, musicId);
            if (WebConfig.MUSIC_START_ON_LAUNCH) {
                musicPlayer.start();
            }
        }
        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
            initialLoadDone = true;
            WebActivation.ensure(this, () -> {
                if (isFinishing()) {
                    return;
                }
                setContentView(root);
                if (!isOnline()) {
                    showOfflinePage();
                }
            });
            return;
        }
        runStartupFlow();
    }

    private void runStartupFlow() {
        if (WebConfig.SPLASH) {
            showSplash(this::gateAndLoad);
        } else {
            gateAndLoad();
        }
    }

    private void gateAndLoad() {
        WebActivation.ensure(this, () -> {
            if (isFinishing()) {
                return;
            }
            setContentView(root);
            if (!isOnline()) {
                showOfflinePage();
                if (WebConfig.POPUP_ON_OFFLINE) {
                    WebPopup.maybeShow(this, "offline");
                }
                return;
            }
            loadStartUrl();
            if (WebConfig.POPUP_ON_LAUNCH) {
                WebPopup.maybeShow(this, "launch");
            }
        });
    }

    private void applyWindowFlags() {
        if (WebConfig.FULLSCREEN) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
            if (Build.VERSION.SDK_INT >= 19) {
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }
        }
        if (WebConfig.KEEP_SCREEN_ON) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        getWindow().setStatusBarColor(getResources().getColor(R.color.web_status_bar));
        getWindow().setNavigationBarColor(getResources().getColor(R.color.web_navigation_bar));
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = getWindow().getDecorView().getSystemUiVisibility();
            if (getResources().getBoolean(R.bool.web_light_status_icons)) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
            if (Build.VERSION.SDK_INT >= 26 && getResources().getBoolean(R.bool.web_light_navigation_icons)) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
        if ("portrait".equals(WebConfig.ORIENTATION)) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else if ("landscape".equals(WebConfig.ORIENTATION)) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        }
    }

    private void buildLayout() {
        root = new FrameLayout(this);
        root.setBackgroundColor(getResources().getColor(R.color.web_background));

        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(webView);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (3 * getResources().getDisplayMetrics().density));
        progressParams.gravity = Gravity.TOP;
        progressBar.setLayoutParams(progressParams);
        progressBar.setMax(100);
        root.addView(progressBar);
        setContentView(root);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(WebConfig.JS);
        settings.setDomStorageEnabled(WebConfig.DOM_STORAGE);
        settings.setSupportZoom(WebConfig.ZOOM);
        settings.setBuiltInZoomControls(WebConfig.ZOOM);
        settings.setDisplayZoomControls(WebConfig.ZOOM_CONTROLS);
        settings.setTextZoom(WebConfig.TEXT_ZOOM);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setAllowFileAccess(WebConfig.FILE_ACCESS);
        settings.setAllowContentAccess(true);
        settings.setSupportMultipleWindows(WebConfig.POPUPS);
        settings.setJavaScriptCanOpenWindowsAutomatically(WebConfig.POPUPS);
        settings.setMediaPlaybackRequiresUserGesture(WebConfig.MEDIA_GESTURE);
        settings.setCacheMode(mapCacheMode(WebConfig.CACHE_MODE));
        if (Build.VERSION.SDK_INT >= 21) {
            settings.setMixedContentMode("compatibility".equals(WebConfig.MIXED_CONTENT)
                    ? WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    : WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }
        if (Build.VERSION.SDK_INT >= 26) {
            settings.setSafeBrowsingEnabled(WebConfig.SAFE_BROWSING);
        }
        settings.setUserAgentString(resolveUserAgent(settings.getUserAgentString()));

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleNavigation(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleNavigation(request.getUrl().toString());
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                pageFailed = false;
                if (WebConfig.INJECT_ON_START) {
                    injectCustomizations();
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                if (!pageFailed) {
                    if (!WebConfig.INJECT_ON_START) {
                        injectCustomizations();
                    }
                    if (WebConfig.TRANSLATE && !isTranslateExcluded(url)) {
                        view.evaluateJavascript(translateScript(), null);
                    }
                }
                rememberLastUrl(url);
                initialLoadDone = true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    pageFailed = true;
                    failedUrl = request.getUrl().toString();
                    showErrorPage();
                }
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                // The deprecated callback also fires for subresources; only replace the main page.
                String current = view.getUrl();
                if (failingUrl == null || current == null || failingUrl.equals(current)) {
                    pageFailed = true;
                    failedUrl = failingUrl;
                    showErrorPage();
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler,
                                           android.net.http.SslError error) {
                // Never continue past a certificate error: user data would be exposed.
                handler.cancel();
                pageFailed = true;
                showErrorPage();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                progressBar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (!WebConfig.FILE_UPLOAD) {
                    return false;
                }
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
                fileCallback = callback;
                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    if (params != null && params.getAcceptTypes() != null) {
                        StringBuilder builder = new StringBuilder();
                        for (String type : params.getAcceptTypes()) {
                            if (type != null && !type.trim().isEmpty()) {
                                if (builder.length() > 0) {
                                    builder.append(',');
                                }
                                builder.append(type.trim());
                            }
                        }
                        if (builder.length() > 0) {
                            intent.putExtra(Intent.EXTRA_MIME_TYPES, builder.toString().split(","));
                        }
                    }
                    if (params != null && params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    startActivityForResult(Intent.createChooser(intent, "Select file"), REQUEST_FILE_CHOOSER);
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }

            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> handleWebPermission(request));
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin,
                                                           GeolocationPermissions.Callback callback) {
                if (!WebConfig.PERM_LOCATION) {
                    callback.invoke(origin, false, false);
                    return;
                }
                if (checkSelfPermissionGranted("android.permission.ACCESS_FINE_LOCATION")) {
                    callback.invoke(origin, true, false);
                    return;
                }
                if (Build.VERSION.SDK_INT >= 23) {
                    pendingGeoOrigin = origin;
                    pendingGeoCallback = callback;
                    requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION"},
                            REQUEST_LOCATION_PERMISSION);
                    return;
                }
                callback.invoke(origin, false, false);
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture,
                                          android.os.Message resultMsg) {
                if (!WebConfig.POPUPS) {
                    return false;
                }
                final WebView popup = new WebView(MainActivity.this);
                popup.setWebViewClient(new WebViewClient() {
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, String url) {
                        loadUrl(url);
                        return true;
                    }

                    @Override
                    public void onPageStarted(WebView v, String url, android.graphics.Bitmap favicon) {
                        loadUrl(url);
                    }
                });
                popup.getSettings().setJavaScriptEnabled(WebConfig.JS);
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popup);
                resultMsg.sendToTarget();
                return true;
            }
        });

        if (WebConfig.DOWNLOADS) {
            webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
                if (url == null || url.startsWith("blob:") || url.startsWith("data:")) {
                    Toast.makeText(this, "This download is not supported", Toast.LENGTH_SHORT).show();
                    return;
                }
                try {
                    DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                    request.setMimeType(mimeType);
                    String cookies = CookieManager.getInstance().getCookie(url);
                    if (cookies != null) {
                        request.addRequestHeader("cookie", cookies);
                    }
                    request.addRequestHeader("User-Agent", userAgent);
                    String name = URLUtil.guessFileName(url, contentDisposition, mimeType);
                    request.setTitle(name);
                    request.setNotificationVisibility(
                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                    DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
                    if (manager != null) {
                        manager.enqueue(request);
                        Toast.makeText(this, "Download started", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "Download failed", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void configureCookies() {
        CookieManager manager = CookieManager.getInstance();
        manager.setAcceptCookie(WebConfig.COOKIES);
        if (Build.VERSION.SDK_INT >= 21) {
            manager.setAcceptThirdPartyCookies(webView, WebConfig.THIRD_PARTY_COOKIES);
        }
    }

    private int mapCacheMode(String mode) {
        switch (mode) {
            case "no_cache":
                return WebSettings.LOAD_NO_CACHE;
            case "cache_else_network":
                return WebSettings.LOAD_CACHE_ELSE_NETWORK;
            case "cache_only":
                return WebSettings.LOAD_CACHE_ONLY;
            default:
                return WebSettings.LOAD_DEFAULT;
        }
    }

    private String resolveUserAgent(String fallback) {
        switch (WebConfig.UA_MODE) {
            case "desktop":
                return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                        + "Chrome/122.0.0.0 Safari/537.36";
            case "mobile":
                return "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) "
                        + "Chrome/122.0.0.0 Mobile Safari/537.36";
            case "custom":
                return WebConfig.CUSTOM_UA.isEmpty() ? fallback : WebConfig.CUSTOM_UA;
            default:
                return fallback;
        }
    }

    private boolean handleNavigation(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.startsWith("sketchware-retry:")) {
            retryNow();
            return true;
        }
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            if (isInternalHost(url)) {
                return false;
            }
            return openExternally(url);
        }
        if (lower.startsWith("file://") || lower.startsWith("about:") || lower.startsWith("data:")
                || lower.startsWith("javascript:") || lower.startsWith("blob:")) {
            return false;
        }
        if (lower.startsWith("intent:")) {
            try {
                Intent intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                startActivity(intent);
            } catch (Exception ignored) {
            }
            return true;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
        return true;
    }

    private boolean isInternalHost(String url) {
        String host;
        try {
            host = Uri.parse(url).getHost();
        } catch (Exception e) {
            return false;
        }
        if (host == null) {
            return false;
        }
        String base = null;
        try {
            base = Uri.parse(WebConfig.START_URL).getHost();
        } catch (Exception ignored) {
        }
        if (base != null && host.equalsIgnoreCase(base)) {
            return true;
        }
        for (String allowed : WebConfig.ALLOWED_HOSTS) {
            String value = allowed == null ? "" : allowed.trim().toLowerCase(Locale.ROOT);
            if (value.isEmpty()) {
                continue;
            }
            if (host.toLowerCase(Locale.ROOT).equals(value)
                    || host.toLowerCase(Locale.ROOT).endsWith("." + value)) {
                return true;
            }
        }
        return WebConfig.ALLOW_IN_APP;
    }

    private boolean openExternally(String url) {
        if ("in_app".equals(WebConfig.EXTERNAL_MODE)) {
            return false;
        }
        if ("ask".equals(WebConfig.EXTERNAL_MODE)) {
            new AlertDialog.Builder(this)
                    .setMessage("Open this link outside the app?")
                    .setPositiveButton("Open", (d, w) -> launchExternal(url))
                    .setNegativeButton("Cancel", null)
                    .show();
            return true;
        }
        launchExternal(url);
        return true;
    }

    private void launchExternal(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception ignored) {
        }
    }

    private void loadUrl(String url) {
        if (url == null || url.isEmpty()) {
            return;
        }
        webView.loadUrl(url);
    }

    private void loadStartUrl() {
        String url = deepLinkUrl();
        if (url == null && WebConfig.RESTORE_LAST_PAGE) {
            String saved = getSharedPreferences(PREFS, MODE_PRIVATE).getString("last_url", "");
            if (saved != null && !saved.isEmpty()
                    && (saved.startsWith("http") || saved.startsWith("file:"))) {
                url = saved;
            }
        }
        if (url == null) {
            url = WebConfig.START_URL;
        }
        loadUrl(url);
    }

    private String deepLinkUrl() {
        Intent intent = getIntent();
        Uri data = intent == null ? null : intent.getData();
        if (data == null) {
            return null;
        }
        String url = data.toString();
        if (!url.startsWith("http")) {
            return null;
        }
        if (!WebConfig.DEEP_LINK_HOST.isEmpty()) {
            String host = data.getHost();
            if (host == null || !host.equalsIgnoreCase(WebConfig.DEEP_LINK_HOST)) {
                return null;
            }
        }
        return url;
    }

    private void rememberLastUrl(String url) {
        if (url != null && !url.isEmpty() && !url.startsWith("about:")) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("last_url", url).apply();
        }
    }

    private boolean isOnline() {
        ConnectivityManager manager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) {
            return true;
        }
        NetworkInfo info = manager.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }

    private void showOfflinePage() {
        failedUrl = null;
        String title = WebConfig.CUSTOM_OFFLINE ? WebConfig.OFFLINE_TITLE : "You are offline";
        String message = WebConfig.CUSTOM_OFFLINE ? WebConfig.OFFLINE_MESSAGE
                : "Check your internet connection and try again.";
        webView.loadDataWithBaseURL(null, messageHtml(title, message), "text/html", "UTF-8", null);
    }

    private void showErrorPage() {
        String title = WebConfig.CUSTOM_ERROR ? WebConfig.ERROR_TITLE : "Something went wrong";
        String message = WebConfig.CUSTOM_ERROR ? WebConfig.ERROR_MESSAGE
                : "The page could not be loaded. Check the address and try again.";
        webView.loadDataWithBaseURL(null, messageHtml(title, message), "text/html", "UTF-8", null);
    }

    private String messageHtml(String title, String message) {
        return "<!DOCTYPE html><html><head><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<style>body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;"
                + "font-family:system-ui,sans-serif;background:#0f172a;color:#e2e8f0;padding:24px}"
                + "div{max-width:420px;text-align:center}h1{font-size:1.35rem;margin:0 0 10px}"
                + "p{opacity:.8;line-height:1.7;margin:0 0 18px}"
                + "button{padding:12px 22px;border:0;border-radius:12px;background:#2563eb;color:#fff;font-size:1rem}"
                + "</style></head><body><div><h1>" + escapeHtml(title) + "</h1><p>" + escapeHtml(message) + "</p>"
                + "<a href=\"sketchware-retry://retry\" style=\"display:inline-block;padding:12px 22px;"
                + "border-radius:12px;background:#2563eb;color:#fff;text-decoration:none\">Retry</a>"
                + "</div></body></html>";
    }

    private String escapeHtml(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void injectCustomizations() {
        if (!WebConfig.INJECT_CSS.isEmpty()) {
            String css = "var style=document.createElement('style');style.type='text/css';"
                    + "style.appendChild(document.createTextNode(" + jsString(WebConfig.INJECT_CSS) + "));"
                    + "(document.head||document.documentElement).appendChild(style);";
            webView.evaluateJavascript(css, null);
        }
        if (!WebConfig.INJECT_JS.isEmpty()) {
            webView.evaluateJavascript(WebConfig.INJECT_JS, null);
        }
    }

    private String jsString(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }

    private boolean isTranslateExcluded(String url) {
        String host;
        try {
            host = Uri.parse(url).getHost();
        } catch (Exception e) {
            return true;
        }
        if (host == null) {
            return false;
        }
        for (String excluded : WebConfig.TRANSLATE_EXCLUDED) {
            if (excluded != null && !excluded.trim().isEmpty()
                    && host.toLowerCase(Locale.ROOT).endsWith(excluded.trim().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Translates visible text nodes in place using the public Google translate endpoint.
     * Runs in the page context, so the WebView keeps its own cookies and layout.
     */
    private String translateScript() {
        return "(function(){"
                + "if(window.__swTranslate){return;}"
                + "window.__swTranslate=true;"
                + "var target=" + jsString(WebConfig.TRANSLATE_TARGET) + ";"
                + "var source=" + jsString(WebConfig.TRANSLATE_SOURCE) + ";"
                + "var skip={SCRIPT:1,STYLE:1,NOSCRIPT:1,CODE:1,PRE:1,TEXTAREA:1};"
                + "var nodes=[];"
                + "var walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,null);"
                + "while(walker.nextNode()){"
                + "var n=walker.currentNode;"
                + "if(!n.nodeValue||!n.nodeValue.trim())continue;"
                + "if(n.parentNode&&skip[n.parentNode.tagName])continue;"
                + "if(n.nodeValue.trim().length<2)continue;"
                + "nodes.push(n);"
                + "}"
                + "function translate(text){"
                + "var url='https://translate.googleapis.com/translate_a/single?client=gtx&dt=t&sl='+encodeURIComponent(source)+'&tl='+encodeURIComponent(target)+'&q='+encodeURIComponent(text);"
                + "return fetch(url).then(function(r){return r.json();}).then(function(d){"
                + "if(!d||!d[0])return text;"
                + "var out='';for(var i=0;i<d[0].length;i++){if(d[0][i]&&d[0][i][0])out+=d[0][i][0];}"
                + "return out||text;"
                + "}).catch(function(){return text;});"
                + "}"
                + "var i=0;"
                + "function next(){"
                + "if(i>=nodes.length)return;"
                + "var node=nodes[i++];"
                + "var text=node.nodeValue;"
                + "translate(text).then(function(result){"
                + "if(result&&result!==text){node.nodeValue=result;}"
                + "next();"
                + "});"
                + "}"
                + "next();"
                + "})();";
    }

    private void handleWebPermission(PermissionRequest request) {
        boolean needsCamera = false;
        boolean needsMic = false;
        for (String resource : request.getResources()) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)) {
                needsCamera = true;
            } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) {
                needsMic = true;
            }
        }
        if ((needsCamera && !WebConfig.PERM_CAMERA) || (needsMic && !WebConfig.PERM_MIC)) {
            request.deny();
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && !hasPermissionsFor(needsCamera, needsMic)) {
            pendingPermissionRequest = request;
            requestPermissions(requiredPermissions(needsCamera, needsMic), REQUEST_WEB_PERMISSIONS);
            return;
        }
        request.grant(request.getResources());
    }

    private String[] requiredPermissions(boolean camera, boolean mic) {
        java.util.List<String> list = new java.util.ArrayList<>();
        if (camera) {
            list.add("android.permission.CAMERA");
        }
        if (mic) {
            list.add("android.permission.RECORD_AUDIO");
        }
        return list.toArray(new String[0]);
    }

    private boolean hasPermissionsFor(boolean camera, boolean mic) {
        return (!camera || checkSelfPermissionGranted("android.permission.CAMERA"))
                && (!mic || checkSelfPermissionGranted("android.permission.RECORD_AUDIO"));
    }

    private boolean checkSelfPermissionGranted(String permission) {
        if (Build.VERSION.SDK_INT < 23) {
            return true;
        }
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION_PERMISSION && pendingGeoCallback != null) {
            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            pendingGeoCallback.invoke(pendingGeoOrigin, granted, false);
            pendingGeoOrigin = null;
            pendingGeoCallback = null;
            return;
        }
        if (requestCode == REQUEST_WEB_PERMISSIONS && pendingPermissionRequest != null) {
            boolean granted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    granted = false;
                    break;
                }
            }
            if (granted) {
                pendingPermissionRequest.grant(pendingPermissionRequest.getResources());
            } else {
                pendingPermissionRequest.deny();
            }
            pendingPermissionRequest = null;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_FILE_CHOOSER || fileCallback == null) {
            return;
        }
        Uri[] results = null;
        if (resultCode == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                int count = data.getClipData().getItemCount();
                results = new Uri[count];
                for (int i = 0; i < count; i++) {
                    results[i] = data.getClipData().getItemAt(i).getUri();
                }
            } else if (data.getData() != null) {
                results = new Uri[]{data.getData()};
            }
        }
        fileCallback.onReceiveValue(results);
        fileCallback = null;
    }

    private void retryNow() {
        if (isFinishing() || webView == null) {
            return;
        }
        if (!isOnline()) {
            showOfflinePage();
            return;
        }
        if (failedUrl != null && !failedUrl.isEmpty() && !failedUrl.startsWith("data:")) {
            String target = failedUrl;
            failedUrl = null;
            loadUrl(target);
        } else {
            loadStartUrl();
        }
    }

    private void showSplash(Runnable onFinished) {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!WebConfig.SPLASH_EVERY_LAUNCH && prefs.getBoolean("splash_shown", false)) {
            onFinished.run();
            return;
        }
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(getResources().getColor(R.color.web_splash_background));
        overlay.setClickable(true);

        int videoId = getResources().getIdentifier("web_splash_video", "raw", getPackageName());
        if ("video".equals(WebConfig.SPLASH_KIND) && videoId != 0) {
            VideoView video = new VideoView(this);
            String path = "android.resource://" + getPackageName() + "/" + videoId;
            video.setVideoURI(Uri.parse(path));
            video.setOnPreparedListener(mp -> {
                mp.setLooping(false);
                video.start();
            });
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            params.gravity = Gravity.CENTER;
            video.setLayoutParams(params);
            overlay.addView(video);
        } else if ("image".equals(WebConfig.SPLASH_KIND) && getResources().getIdentifier(
                "web_splash_image", "drawable", getPackageName()) != 0) {
            ImageView image = new ImageView(this);
            image.setImageResource(getResources().getIdentifier(
                    "web_splash_image", "drawable", getPackageName()));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            overlay.addView(image);
        }

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        centerParams.gravity = Gravity.CENTER;

        int logoId = getResources().getIdentifier("web_splash_logo", "drawable", getPackageName());
        if (WebConfig.SPLASH_LOGO && logoId != 0) {
            ImageView logo = new ImageView(this);
            logo.setImageResource(logoId);
            int size = (int) (96 * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(size, size);
            logoParams.gravity = Gravity.CENTER_HORIZONTAL;
            logo.setLayoutParams(logoParams);
            center.addView(logo);
        }
        if (!WebConfig.SPLASH_TITLE.isEmpty()) {
            TextView title = new TextView(this);
            title.setText(WebConfig.SPLASH_TITLE);
            title.setTextColor(getResources().getColor(R.color.web_splash_text));
            title.setTextSize(20f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            titleParams.topMargin = (int) (18 * getResources().getDisplayMetrics().density);
            title.setLayoutParams(titleParams);
            center.addView(title);
        }
        overlay.addView(center, centerParams);
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        prefs.edit().putBoolean("splash_shown", true).apply();
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing()) {
                return;
            }
            if (WebConfig.SPLASH_FADE > 0) {
                overlay.animate().alpha(0f).setDuration(WebConfig.SPLASH_FADE).withEndAction(() -> {
                    root.removeView(overlay);
                    onFinished.run();
                }).start();
            } else {
                root.removeView(overlay);
                onFinished.run();
            }
        }, WebConfig.SPLASH_DURATION);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent == null || intent.getData() == null) {
            return;
        }
        String url = intent.getData().toString();
        if (!url.startsWith("http")) {
            return;
        }
        if (!WebConfig.DEEP_LINK_HOST.isEmpty()) {
            String host = intent.getData().getHost();
            if (host == null || !host.equalsIgnoreCase(WebConfig.DEEP_LINK_HOST)) {
                return;
            }
        }
        if (webView != null) {
            loadUrl(url);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (musicPlayer != null) {
            musicPlayer.resume();
        }
        if (WebConfig.RELOAD_ON_RESUME && initialLoadDone && webView != null) {
            webView.reload();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (musicPlayer != null && WebConfig.MUSIC_STOP_ON_BACKGROUND) {
            musicPlayer.pause();
        }
        if (webView != null) {
            webView.onPause();
            CookieManager.getInstance().flush();
        }
    }

    @Override
    protected void onDestroy() {
        if (musicPlayer != null) {
            musicPlayer.release();
            musicPlayer = null;
        }
        if (webView != null) {
            root.removeView(webView);
            webView.stopLoading();
            webView.loadUrl("about:blank");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && webView != null) {
            if ("exit".equals(WebConfig.BACK_BEHAVIOR)) {
                finish();
                return true;
            }
            if (webView.canGoBack()) {
                webView.goBack();
                return true;
            }
            if ("confirm".equals(WebConfig.BACK_BEHAVIOR)) {
                new AlertDialog.Builder(this)
                        .setMessage("Exit the app?")
                        .setPositiveButton("Exit", (d, w) -> finish())
                        .setNegativeButton("Stay", null)
                        .show();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }
}
