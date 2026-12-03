package com.astra.sirius.browser;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.SafeBrowsingResponse;
import android.webkit.SslErrorHandler;
import android.net.http.SslError;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Site-neutral embedded browser MVP for LIASTRALEX.
 * No service-specific adapters or remote JavaScript bridge are exposed.
 */
public final class LiastralexBrowserActivity extends Activity {
    private WebView web;
    private EditText address;
    private ProgressBar progress;
    private TextView title;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(10, 12, 22));
        getWindow().setNavigationBarColor(Color.rgb(10, 12, 22));
        buildInterface();
        configureWebView();

        String initial = getIntent().getStringExtra("url");
        if (state != null) {
            web.restoreState(state);
        } else if (initial != null && !initial.trim().isEmpty()) {
            navigate(initial);
        } else {
            navigate("https://www.google.com/");
        }
    }

    private void buildInterface() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(10, 12, 22));
        root.setPadding(dp(12), dp(10), dp(12), 0);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = new TextView(this);
        brand.setText("✦  LIASTRALEX");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(17);
        brand.setPadding(dp(4), dp(6), dp(10), dp(8));
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        title = new TextView(this);
        title.setText("Браузер");
        title.setTextColor(Color.LTGRAY);
        title.setTextSize(11);
        title.setMaxLines(1);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        Button close = button("×");
        close.setOnClickListener(v -> finish());
        header.addView(close, new LinearLayout.LayoutParams(dp(44), dp(42)));
        root.addView(header);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(Color.LTGRAY);
        address.setHint("Введите адрес или поисковый запрос");
        address.setTextSize(14);
        address.setSelectAllOnFocus(true);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(90, 105, 145)));
        address.setPadding(dp(10), 0, dp(8), 0);
        bar.addView(address, new LinearLayout.LayoutParams(0, dp(46), 1));
        Button go = button("GO");
        go.setOnClickListener(v -> submitAddress());
        bar.addView(go, new LinearLayout.LayoutParams(dp(54), dp(44)));
        root.addView(bar);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

        web = new WebView(this);
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        Button back = button("‹");
        back.setOnClickListener(v -> { if (web.canGoBack()) web.goBack(); });
        Button forward = button("›");
        forward.setOnClickListener(v -> { if (web.canGoForward()) web.goForward(); });
        Button refresh = button("↻");
        refresh.setOnClickListener(v -> web.reload());
        Button home = button("⌂");
        home.setOnClickListener(v -> navigate("https://www.google.com/"));
        controls.addView(back, new LinearLayout.LayoutParams(0, dp(48), 1));
        controls.addView(forward, new LinearLayout.LayoutParams(0, dp(48), 1));
        controls.addView(refresh, new LinearLayout.LayoutParams(0, dp(48), 1));
        controls.addView(home, new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(controls);
        setContentView(root);

        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                submitAddress();
                return true;
            }
            return false;
        });
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(14);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(31, 39, 64)));
        return b;
    }

    private void configureWebView() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadsImagesAutomatically(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) s.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);

        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
                if ("https".equals(scheme) || "http".equals(scheme)) return false;
                openExternal(uri);
                return true;
            }

            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                address.setText(url);
                progress.setVisibility(View.VISIBLE);
                title.setText("Загрузка страницы…");
            }

            @Override public void onPageFinished(WebView view, String url) {
                address.setText(url);
                title.setText(view.getTitle() == null ? "Браузер" : view.getTitle());
                progress.setVisibility(View.GONE);
            }

            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                Toast.makeText(LiastralexBrowserActivity.this,
                    "Соединение не прошло проверку безопасности", Toast.LENGTH_LONG).show();
            }

            @Override public void onSafeBrowsingHit(WebView view, WebResourceRequest request,
                    int threatType, SafeBrowsingResponse callback) {
                callback.backToSafety(true);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int value) {
                progress.setProgress(value);
                progress.setVisibility(value >= 100 ? View.GONE : View.VISIBLE);
            }
            @Override public void onReceivedTitle(WebView view, String pageTitle) {
                title.setText(pageTitle == null ? "Браузер" : pageTitle);
            }
        });
        web.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
            try {
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                request.setMimeType(mimeType);
                request.addRequestHeader("User-Agent", userAgent);
                String cookie = CookieManager.getInstance().getCookie(url);
                if (cookie != null) request.addRequestHeader("Cookie", cookie);
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                request.setTitle("Загрузка файла");
                request.setDescription(Uri.parse(url).getLastPathSegment());
                request.setAllowedOverMetered(true);
                request.setAllowedOverRoaming(false);
                ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(request);
                Toast.makeText(this, "Загрузка добавлена", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Не удалось начать загрузку", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void submitAddress() {
        String value = address.getText().toString().trim();
        if (value.isEmpty()) return;
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(address.getWindowToken(), 0);
        navigate(value);
    }

    private void navigate(String raw) {
        String value = raw.trim();
        Uri parsed = Uri.parse(value.contains("://") ? value : "https://" + value);
        String scheme = parsed.getScheme() == null ? "" : parsed.getScheme().toLowerCase(Locale.ROOT);
        if (("http".equals(scheme) || "https".equals(scheme)) && parsed.getHost() != null) {
            web.loadUrl(parsed.toString());
        } else if (!value.contains("://")) {
            try {
                web.loadUrl("https://www.google.com/search?q=" +
                    URLEncoder.encode(value, StandardCharsets.UTF_8.name()));
            } catch (Exception ignored) { }
        } else {
            Toast.makeText(this, "Поддерживаются только веб-адреса HTTP(S)", Toast.LENGTH_LONG).show();
        }
    }

    private void openExternal(Uri uri) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception e) {
            Toast.makeText(this, "Для этой ссылки нет подходящего приложения", Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        if (web != null) web.saveState(out);
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        if (web != null) {
            web.stopLoading();
            web.setWebChromeClient(null);
            web.setWebViewClient(null);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
