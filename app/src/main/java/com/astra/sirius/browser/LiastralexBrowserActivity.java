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
        final int bg = Color.rgb(7, 10, 20);
        final int panel = Color.rgb(17, 23, 42);
        final int accent = Color.rgb(133, 112, 255);
        final int muted = Color.rgb(145, 158, 190);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setPadding(dp(14), dp(12), dp(14), dp(8));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(2), dp(2), dp(2), dp(10));

        LinearLayout brandStack = new LinearLayout(this);
        brandStack.setOrientation(LinearLayout.VERTICAL);
        TextView brand = new TextView(this);
        brand.setText("✦  LIASTRALEX");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(18);
        brand.setLetterSpacing(0.08f);
        brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        brandStack.addView(brand);
        TextView subtitle = new TextView(this);
        subtitle.setText("ПРОСТРАНСТВО ИНСТРУМЕНТОВ");
        subtitle.setTextColor(muted);
        subtitle.setTextSize(9);
        subtitle.setLetterSpacing(0.16f);
        brandStack.addView(subtitle);
        header.addView(brandStack, new LinearLayout.LayoutParams(0, -2, 1));

        title = new TextView(this);
        title.setText("Готова исследовать");
        title.setTextColor(Color.rgb(196, 190, 255));
        title.setTextSize(11);
        title.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        title.setMaxLines(1);
        header.addView(title, new LinearLayout.LayoutParams(0, dp(42), 1));
        Button close = button("×");
        close.setTextSize(20);
        close.setBackground(rounded(Color.rgb(27, 32, 53), Color.rgb(48, 55, 84), 18));
        close.setOnClickListener(v -> finish());
        header.addView(close, new LinearLayout.LayoutParams(dp(42), dp(42)));
        root.addView(header);

        LinearLayout addressCard = new LinearLayout(this);
        addressCard.setGravity(Gravity.CENTER_VERTICAL);
        addressCard.setPadding(dp(8), dp(5), dp(6), dp(5));
        addressCard.setBackground(rounded(panel, Color.rgb(42, 50, 78), 18));

        TextView secure = new TextView(this);
        secure.setText("◈");
        secure.setTextColor(Color.rgb(142, 126, 255));
        secure.setTextSize(19);
        secure.setGravity(Gravity.CENTER);
        addressCard.addView(secure, new LinearLayout.LayoutParams(dp(32), dp(42)));

        address = new EditText(this);
        address.setSingleLine(true);
        address.setTextColor(Color.WHITE);
        address.setHintTextColor(muted);
        address.setHint("Адрес или поисковый запрос");
        address.setTextSize(13);
        address.setSelectAllOnFocus(true);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setBackgroundColor(Color.TRANSPARENT);
        address.setPadding(dp(4), 0, dp(4), 0);
        addressCard.addView(address, new LinearLayout.LayoutParams(0, dp(44), 1));
        Button go = button("→");
        go.setTextSize(19);
        go.setBackground(rounded(accent, accent, 14));
        go.setOnClickListener(v -> submitAddress());
        addressCard.addView(go, new LinearLayout.LayoutParams(dp(46), dp(42)));
        root.addView(addressCard);

        address.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                submitAddress();
                return true;
            }
            return false;
        });

        LinearLayout sectionHead = new LinearLayout(this);
        sectionHead.setGravity(Gravity.CENTER_VERTICAL);
        sectionHead.setPadding(dp(2), dp(13), dp(2), dp(5));
        TextView tabsLabel = new TextView(this);
        tabsLabel.setText("ОТКРЫТЫЕ ВКЛАДКИ");
        tabsLabel.setTextColor(muted);
        tabsLabel.setTextSize(9);
        tabsLabel.setLetterSpacing(0.14f);
        sectionHead.addView(tabsLabel, new LinearLayout.LayoutParams(0, dp(28), 1));
        TextView tabCount = new TextView(this);
        tabCount.setText("до " + MAX_TABS);
        tabCount.setTextColor(muted);
        tabCount.setTextSize(10);
        sectionHead.addView(tabCount);
        root.addView(sectionHead);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        tabStrip = new LinearLayout(this);
        tabStrip.setGravity(Gravity.CENTER_VERTICAL);
        tabStrip.setPadding(0, 0, dp(4), 0);
        scroll.addView(tabStrip);
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setGravity(Gravity.CENTER_VERTICAL);
        tabRow.addView(scroll, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button tools = button("✧  TOOLS");
        tools.setTextSize(10);
        tools.setTextColor(Color.rgb(211, 205, 255));
        tools.setBackground(rounded(Color.rgb(36, 31, 69), Color.rgb(91, 76, 153), 14));
        tools.setOnClickListener(v -> showToolsDialog());
        tabRow.addView(tools, new LinearLayout.LayoutParams(dp(88), dp(40)));
        Button add = button("+");
        add.setTextSize(19);
        add.setBackground(rounded(Color.rgb(27, 34, 57), Color.rgb(56, 66, 100), 14));
        add.setOnClickListener(v -> addTab(null));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(dp(40), dp(40));
        addParams.leftMargin = dp(6);
        tabRow.addView(add, addParams);
        root.addView(tabRow);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(30, 35, 57)));
        progress.setVisibility(View.GONE);
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

        webContainer = new FrameLayout(this);
        webContainer.setBackground(rounded(Color.rgb(11, 15, 28), Color.rgb(28, 35, 57), 18));
        root.addView(webContainer, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(0, dp(9), 0, dp(3));
        String[] symbols = {"‹", "›", "↻", "⌂", "−"};
        for (int i = 0; i < symbols.length; i++) {
            final int action = i;
            Button control = button(symbols[i]);
            control.setTextSize(i == 2 ? 21 : 20);
            control.setBackground(rounded(i == 2 ? Color.rgb(43, 36, 82) : panel,
                i == 2 ? Color.rgb(91, 76, 153) : Color.rgb(39, 47, 72), 15));
            control.setOnClickListener(v -> {
                WebView w = current();
                if (action == 0 && w != null && w.canGoBack()) w.goBack();
                else if (action == 1 && w != null && w.canGoForward()) w.goForward();
                else if (action == 2 && w != null) w.reload();
                else if (action == 3) navigate("https://www.google.com/");
                else if (action == 4) closeCurrentTab();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(46), 1);
            if (i > 0) p.leftMargin = dp(6);
            controls.addView(control, p);
        }
        root.addView(controls);
        setContentView(root);
    }

    private void showToolsDialog() {
        ArrayList<WebToolCatalog.Tool> tools = toolCatalog.getAll();
        final int panel = Color.rgb(17, 23, 42);
        final int muted = Color.rgb(145, 158, 190);
        final int accent = Color.rgb(160, 143, 255);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(8), dp(18), dp(8));
        content.setBackgroundColor(Color.rgb(9, 13, 25));

        TextView intro = new TextView(this);
        intro.setText("ТВОИ ЦИФРОВЫЕ ИНСТРУМЕНТЫ");
        intro.setTextColor(accent);
        intro.setTextSize(9);
        intro.setLetterSpacing(0.14f);
        intro.setPadding(dp(2), dp(4), dp(2), dp(10));
        content.addView(intro);

        TextView description = new TextView(this);
        description.setText("Собери собственное пространство сайтов и сервисов. Выбирай инструмент — он откроется в новой вкладке.");
        description.setTextColor(muted);
        description.setTextSize(12);
        description.setPadding(dp(2), 0, dp(2), dp(14));
        content.addView(description);

        if (tools.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(24), dp(16), dp(24));
            empty.setBackground(rounded(panel, Color.rgb(45, 52, 80), 18));
            TextView symbol = new TextView(this);
            symbol.setText("✧");
            symbol.setTextColor(accent);
            symbol.setTextSize(32);
            symbol.setGravity(Gravity.CENTER);
            empty.addView(symbol);
            TextView emptyTitle = new TextView(this);
            emptyTitle.setText("Здесь пока тихо");
            emptyTitle.setTextColor(Color.WHITE);
            emptyTitle.setTextSize(15);
            emptyTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            emptyTitle.setGravity(Gravity.CENTER);
            emptyTitle.setPadding(0, dp(6), 0, dp(4));
            empty.addView(emptyTitle);
            TextView emptyText = new TextView(this);
            emptyText.setText("Добавь первый сайт — и он появится в твоей личной коллекции.");
            emptyText.setTextColor(muted);
            emptyText.setTextSize(11);
            emptyText.setGravity(Gravity.CENTER);
            empty.addView(emptyText);
            content.addView(empty);
        } else {
            for (int i = 0; i < tools.size(); i++) {
                final WebToolCatalog.Tool tool = tools.get(i);
                LinearLayout item = new LinearLayout(this);
                item.setGravity(Gravity.CENTER_VERTICAL);
                item.setPadding(dp(12), dp(8), dp(10), dp(8));
                item.setBackground(rounded(panel, Color.rgb(43, 51, 79), 16));

                TextView emblem = new TextView(this);
                emblem.setText("✧");
                emblem.setTextColor(accent);
                emblem.setTextSize(21);
                emblem.setGravity(Gravity.CENTER);
                item.addView(emblem, new LinearLayout.LayoutParams(dp(38), dp(42)));

                LinearLayout labels = new LinearLayout(this);
                labels.setOrientation(LinearLayout.VERTICAL);
                TextView name = new TextView(this);
                name.setText(tool.name);
                name.setTextColor(Color.WHITE);
                name.setTextSize(13);
                name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                name.setMaxLines(1);
                labels.addView(name);
                TextView host = new TextView(this);
                host.setText(tool.host);
                host.setTextColor(muted);
                host.setTextSize(10);
                host.setMaxLines(1);
                labels.addView(host);
                LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(0, -2, 1);
                labelsParams.leftMargin = dp(8);
                item.addView(labels, labelsParams);

                TextView open = new TextView(this);
                open.setText("ОТКРЫТЬ  ›");
                open.setTextColor(Color.rgb(196, 187, 255));
                open.setTextSize(9);
                open.setLetterSpacing(0.04f);
                item.addView(open);
                item.setOnClickListener(v -> {
                    addTab(tool.url);
                    // The dialog is dismissed by the item action.
                });
                LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(-1, dp(62));
                if (i > 0) itemParams.topMargin = dp(8);
                content.addView(item, itemParams);
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("✦  Пространство LIASTRALEX")
            .setView(content)
            .setPositiveButton("＋  Добавить сайт", (d, w) -> showAddToolDialog())
            .setNeutralButton(tools.isEmpty() ? "Готово" : "Управление", tools.isEmpty() ? null :
                (d, w) -> showRemoveToolDialog())
            .setNegativeButton("Закрыть", null)
            .create();
        dialog.show();
        dialog.getWindow().setBackgroundDrawable(rounded(Color.rgb(9, 13, 25), Color.rgb(63, 57, 105), 22));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.rgb(190, 178, 255));
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(muted);
        if (!tools.isEmpty()) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(accent);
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
            .setTitle("Управление инструментами")
            .setItems(labels, (dialog, which) -> {
                WebToolCatalog.Tool selected = tools.get(which);
                new AlertDialog.Builder(this)
                    .setTitle("Удалить «" + selected.name + "»?")
                    .setMessage("Сайт исчезнет из каталога. Данные аккаунта на самом сайте не затрагиваются.")
                    .setPositiveButton("Удалить", (d, w) -> {
                        if (toolCatalog.remove(selected.id)) {
                            Toast.makeText(this, "Инструмент удалён", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Оставить", null)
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
        b.setMinimumHeight(0);
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setStateListAnimator(null);
        b.setBackground(rounded(Color.rgb(27, 34, 57), Color.rgb(48, 58, 88), 14));
        return b;
    }

    private android.graphics.drawable.GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), stroke);
        return drawable;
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
            Button tab = button((i == activeTab ? "✦  " : "○  ") + label);
            tab.setTextSize(10);
            tab.setTextColor(i == activeTab ? Color.rgb(220, 215, 255) : Color.rgb(155, 166, 193));
            tab.setBackground(rounded(i == activeTab ? Color.rgb(43, 36, 82) : Color.rgb(18, 24, 42),
                i == activeTab ? Color.rgb(112, 94, 190) : Color.rgb(39, 47, 72), 13));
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

    @Override protected void onPause() {
        // Pause every tab while the browser is not visible to reduce background work.
        for (WebView web : tabs) {
            web.onPause();
        }
        WebView.pauseTimers();
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        WebView.resumeTimers();
        for (WebView web : tabs) {
            web.onResume();
        }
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
