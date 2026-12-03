package com.astra.sirius.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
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
import android.widget.Dialog;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Site-neutral embedded browser with basic in-memory tabs.
 * Tabs currently share the Android WebView cookie/storage profile.
 * No remote JavaScript bridge or site-specific adapters are exposed.
 */
public final class LiastralexBrowserActivity extends Activity {
    private static final int MAX_TABS = 8;
    private final ArrayList<WebView> tabs = new ArrayList<>();
    private final ArrayList<String> tabTitles = new ArrayList<>();
    private int activeTab = -1;

    private EditText address;
    private ProgressBar progress;
    private TextView title;
    private LinearLayout tabStrip;
    private FrameLayout webContainer;
    private WebToolCatalog toolCatalog;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(10, 12, 22));
        getWindow().setNavigationBarColor(Color.rgb(10, 12, 22));
        CookieManager.getInstance().setAcceptCookie(true);
        toolCatalog = new WebToolCatalog(this);
        buildInterface();

        if (state != null && state.getInt("tabCount", 0) > 0) {
            int count = Math.min(MAX_TABS, state.getInt("tabCount", 0));
            for (int i = 0; i < count; i++) {
                WebView view = createWebView();
                Bundle saved = state.getBundle("tab_" + i);
                if (saved != null) view.restoreState(saved);
                tabs.add(view);
                tabTitles.add(saved == null ? "Новая вкладка" : saved.getString("title", "Вкладка"));
                webContainer.addView(view, new FrameLayout.LayoutParams(-1, -1));
                view.setVisibility(View.GONE);
            }
            int selected = state.getInt("activeTab", 0);
            showTab(Math.max(0, Math.min(selected, tabs.size() - 1)));
        } else {
            addTab(getIntent().getStringExtra("url"));
        }
    }

    private void buildInterface() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(10, 12, 22));
        root.setPadding(dp(10), dp(8), dp(10), 0);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = new TextView(this);
        brand.setText("✦  LIASTRALEX");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(17);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(40), 1));
        title = new TextView(this);
        title.setText("Браузер");
        title.setTextColor(Color.LTGRAY);
        title.setTextSize(11);
        title.setMaxLines(1);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(40), 1));
        Button close = button("×");
        close.setOnClickListener(v -> finish());
        header.addView(close, new LinearLayout.LayoutParams(dp(42), dp(40)));
        root.addView(header);

        LinearLayout addressRow = new LinearLayout(this);
        addressRow.setGravity(Gravity.CENTER_VERTICAL);
        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(Color.LTGRAY);
        address.setHint("Адрес или поисковый запрос");
        address.setTextSize(14);
        address.setSelectAllOnFocus(true);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(90, 105, 145)));
        address.setPadding(dp(10), 0, dp(8), 0);
        addressRow.addView(address, new LinearLayout.LayoutParams(0, dp(44), 1));
        Button go = button("GO");
        go.setOnClickListener(v -> submitAddress());
        addressRow.addView(go, new LinearLayout.LayoutParams(dp(52), dp(42)));
        root.addView(addressRow);

        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                submitAddress();
                return true;
            }
            return false;
        });

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        tabStrip = new LinearLayout(this);
        tabStrip.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(tabStrip);
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setGravity(Gravity.CENTER_VERTICAL);
        tabRow.addView(scroll, new LinearLayout.LayoutParams(0, dp(44), 1));
        Button tools = button("TOOLS");
        tools.setTextSize(11);
        tools.setOnClickListener(v -> showToolsDialog());
        tabRow.addView(tools, new LinearLayout.LayoutParams(dp(66), dp(40)));
        Button add = button("+");
        add.setOnClickListener(v -> addTab(null));
        tabRow.addView(add, new LinearLayout.LayoutParams(dp(40), dp(40)));
        root.addView(tabRow);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

        webContainer = new FrameLayout(this);
        root.addView(webContainer, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        Button back = button("‹");
        back.setOnClickListener(v -> { WebView w = current(); if (w != null && w.canGoBack()) w.goBack(); });
        Button forward = button("›");
        forward.setOnClickListener(v -> { WebView w = current(); if (w != null && w.canGoForward()) w.goForward(); });
        Button refresh = button("↻");
        refresh.setOnClickListener(v -> { WebView w = current(); if (w != null) w.reload(); });
        Button home = button("⌂");
        home.setOnClickListener(v -> navigate("https://www.google.com/"));
        Button closeTab = button("−");
        closeTab.setOnClickListener(v -> closeCurrentTab());
        controls.addView(back, new LinearLayout.LayoutParams(0, dp(46), 1));
        controls.addView(forward, new LinearLayout.LayoutParams(0, dp(46), 1));
        controls.addView(refresh, new LinearLayout.LayoutParams(0, dp(46), 1));
        controls.addView(home, new LinearLayout.LayoutParams(0, dp(46), 1));
        controls.addView(closeTab, new LinearLayout.LayoutParams(0, dp(46), 1));
        root.addView(controls);
        setContentView(root);
    }

    private void showToolsDialog() {
        ArrayList<WebToolCatalog.Tool> tools = toolCatalog.getAll();
        CharSequence[] labels = new CharSequence[tools.size()];
        for (int i = 0; i < tools.size(); i++) labels[i] = tools.get(i).toString();

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
            .setTitle("Инструменты LIASTRALEX");
        if (labels.length > 0) {
            builder.setItems(labels, (dialog, which) -> {
                WebToolCatalog.Tool selected = tools.get(which);
                addTab(selected.url);
            });
        } else {
            builder.setMessage("Здесь будут сайты, которые ты добавишь как инструменты.");
        }
        builder.setPositiveButton("Добавить сайт", (dialog, which) -> showAddToolDialog());
        if (!tools.isEmpty()) {
            builder.setNeutralButton("Управление", (dialog, which) -> showRemoveToolDialog());
        }
        builder.setNegativeButton("Закрыть", null);
        builder.show();
    }

    private void showAddToolDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);
        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setHint("Название инструмента");
        form.addView(nameInput, new LinearLayout.LayoutParams(-1, dp(52)));
        EditText urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setHint("https://example.com");
        urlInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
            android.text.InputType.TYPE_TEXT_VARIATION_URI);
        WebView web = current();
        if (web != null && web.getUrl() != null && web.getUrl().startsWith("https://")) {
            urlInput.setText(web.getUrl());
        }
        form.addView(urlInput, new LinearLayout.LayoutParams(-1, dp(52)));

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Добавить Web Tool")
            .setMessage("Сохраняется адрес сайта. Авторизация и доступность функций зависят от самого сайта.")
            .setView(form)
            .setPositiveButton("Сохранить", null)
            .setNegativeButton("Отмена", null)
            .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            .setOnClickListener(v -> {
                String name = nameInput.getText().toString();
                String url = urlInput.getText().toString();
                if (toolCatalog.add(name, url)) {
                    Toast.makeText(this, "Инструмент добавлен", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                } else {
                    Toast.makeText(this, "Проверь название и HTTPS-адрес. Дубликаты не добавляются.", Toast.LENGTH_LONG).show();
                }
            }));
        dialog.show();
    }

    private void showRemoveToolDialog() {
        ArrayList<WebToolCatalog.Tool> tools = toolCatalog.getAll();
        CharSequence[] labels = new CharSequence[tools.size()];
        for (int i = 0; i < tools.size(); i++) labels[i] = tools.get(i).toString();
        new AlertDialog.Builder(this)
            .setTitle("Удалить инструмент")
            .setItems(labels, (dialog, which) -> {
                WebToolCatalog.Tool selected = tools.get(which);
                new AlertDialog.Builder(this)
                    .setTitle("Удалить «" + selected.name + "»?")
                    .setMessage("Сайт будет удалён из каталога. Данные аккаунта на сайте не затрагиваются.")
                    .setPositiveButton("Удалить", (d, w) -> {
                        if (toolCatalog.remove(selected.id)) {
                            Toast.makeText(this, "Инструмент удалён", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Отмена", null)
                    .show();
            })
            .setNegativeButton("Назад", null)
            .show();
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(31, 39, 64)));
        return b;
    }

    private WebView createWebView() {
        WebView web = new WebView(this);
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
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);

        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
                if ("https".equals(scheme) || "http".equals(scheme)) return false;
                openExternal(uri);
                return true;
            }
            @Override public void onPageStarted(WebView view, String url, Bitmap icon) {
                if (view == current()) {
                    address.setText(url);
                    progress.setVisibility(View.VISIBLE);
                    title.setText("Загрузка страницы…");
                }
            }
            @Override public void onPageFinished(WebView view, String url) {
                int index = tabs.indexOf(view);
                if (index >= 0) {
                    String pageTitle = view.getTitle();
                    tabTitles.set(index, pageTitle == null || pageTitle.isEmpty() ? hostOf(url) : pageTitle);
                    refreshTabs();
                }
                if (view == current()) {
                    address.setText(url);
                    title.setText(view.getTitle() == null ? "Браузер" : view.getTitle());
                    progress.setVisibility(View.GONE);
                }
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
                if (view == current()) {
                    progress.setProgress(value);
                    progress.setVisibility(value >= 100 ? View.GONE : View.VISIBLE);
                }
            }
            @Override public void onReceivedTitle(WebView view, String pageTitle) {
                int index = tabs.indexOf(view);
                if (index >= 0) {
                    tabTitles.set(index, pageTitle == null ? "Вкладка" : pageTitle);
                    refreshTabs();
                }
                if (view == current()) title.setText(pageTitle == null ? "Браузер" : pageTitle);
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
        return web;
    }

    private void addTab(String url) {
        if (tabs.size() >= MAX_TABS) {
            Toast.makeText(this, "Достигнут лимит вкладок: " + MAX_TABS, Toast.LENGTH_SHORT).show();
            return;
        }
        WebView web = createWebView();
        tabs.add(web);
        tabTitles.add("Новая вкладка");
        webContainer.addView(web, new FrameLayout.LayoutParams(-1, -1));
        showTab(tabs.size() - 1);
        if (url == null || url.trim().isEmpty()) navigate("https://www.google.com/");
        else navigate(url);
    }

    private void showTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        activeTab = index;
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        WebView web = current();
        if (web != null) {
            address.setText(web.getUrl() == null ? "" : web.getUrl());
            title.setText(web.getTitle() == null ? "Браузер" : web.getTitle());
            progress.setVisibility(View.GONE);
        }
        refreshTabs();
    }

    private void refreshTabs() {
        if (tabStrip == null) return;
        tabStrip.removeAllViews();
        for (int i = 0; i < tabs.size(); i++) {
            final int index = i;
            String label = tabTitles.get(i);
            if (label.length() > 13) label = label.substring(0, 12) + "…";
            Button tab = button((i == activeTab ? "● " : "") + label);
            tab.setOnClickListener(v -> showTab(index));
            tabStrip.addView(tab, new LinearLayout.LayoutParams(dp(112), dp(38)));
        }
    }

    private void closeCurrentTab() {
        if (activeTab < 0 || activeTab >= tabs.size()) return;
        WebView removed = tabs.remove(activeTab);
        tabTitles.remove(activeTab);
        webContainer.removeView(removed);
        removed.stopLoading();
        removed.destroy();
        if (tabs.isEmpty()) {
            addTab(null);
        } else {
            showTab(Math.min(activeTab, tabs.size() - 1));
        }
    }

    private WebView current() {
        return activeTab >= 0 && activeTab < tabs.size() ? tabs.get(activeTab) : null;
    }

    private void submitAddress() {
        String value = address.getText().toString().trim();
        if (value.isEmpty()) return;
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(address.getWindowToken(), 0);
        navigate(value);
    }

    private void navigate(String raw) {
        WebView web = current();
        if (web == null) return;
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

    private String hostOf(String url) {
        try { String host = Uri.parse(url).getHost(); return host == null ? "Вкладка" : host; }
        catch (Exception e) { return "Вкладка"; }
    }

    private void openExternal(Uri uri) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
        catch (Exception e) {
            Toast.makeText(this, "Для этой ссылки нет подходящего приложения", Toast.LENGTH_SHORT).show();
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void onBackPressed() {
        WebView web = current();
        if (web != null && web.canGoBack()) web.goBack();
        else if (tabs.size() > 1) closeCurrentTab();
        else super.onBackPressed();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("tabCount", tabs.size());
        out.putInt("activeTab", activeTab);
        for (int i = 0; i < tabs.size(); i++) {
            Bundle state = new Bundle();
            tabs.get(i).saveState(state);
            state.putString("title", tabTitles.get(i));
            out.putBundle("tab_" + i, state);
        }
        super.onSaveInstanceState(out);
    }

    @Override protected void onDestroy() {
        for (WebView web : tabs) {
            web.stopLoading();
            web.setWebChromeClient(null);
            web.setWebViewClient(null);
            web.destroy();
        }
        tabs.clear();
        super.onDestroy();
    }
}
