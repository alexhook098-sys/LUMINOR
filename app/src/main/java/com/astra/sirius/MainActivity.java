package com.astra.sirius;

import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.astra.sirius.browser.SiriusBrowserBridge;

public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(7, 9, 20);
    private static final int PANEL = Color.rgb(19, 23, 43);
    private static final int PANEL_ALT = Color.rgb(27, 29, 57);
    private static final int PURPLE = Color.rgb(153, 111, 255);
    private static final int LAVENDER = Color.rgb(202, 181, 255);
    private static final int MUTED = Color.rgb(153, 160, 185);

    private TextView status;
    private SiriusRouter router;
    private SiriusTaskDispatcher dispatcher;
    private SiriusBrowserBridge browserBridge;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);

        startServiceCompat(SiriusNodeService.class);
        startServiceCompat(SiriusSupervisorService.class);

        router = new SiriusRouter("192.168.100.27", 8766);
        router.addNode("Samsung", "192.168.100.5", 8766);
        router.addNode("Huawei", "192.168.100.3", 8766);
        dispatcher = new SiriusTaskDispatcher(router, new SiriusClient());
        try { browserBridge = new SiriusBrowserBridge(8767); browserBridge.start(); } catch (Exception ignored) {}

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(24), dp(22), dp(30));
        scroll.addView(root);

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = text("✦", 30, LAVENDER, true);
        brandRow.addView(mark, new LinearLayout.LayoutParams(dp(42), dp(46)));
        LinearLayout brandText = new LinearLayout(this);
        brandText.setOrientation(LinearLayout.VERTICAL);
        brandText.addView(text("LIASTRALEX", 25, Color.WHITE, true));
        TextView eyebrow = text("CREATIVE INTELLIGENCE", 10, MUTED, true);
        eyebrow.setLetterSpacing(0.18f);
        brandText.addView(eyebrow);
        brandRow.addView(brandText, new LinearLayout.LayoutParams(0, -2, 1));
        TextView menu = text("⋯", 28, LAVENDER, true);
        menu.setGravity(Gravity.CENTER);
        menu.setBackground(round(PANEL_ALT, 40));
        brandRow.addView(menu, new LinearLayout.LayoutParams(dp(48), dp(44)));
        root.addView(brandRow);

        TextView greeting = text("ТВОЁ ПРОСТРАНСТВО\nДЛЯ НЕОБЫЧНЫХ ИДЕЙ", 12, MUTED, true);
        greeting.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams gp = params(-2, -2);
        gp.topMargin = dp(30);
        root.addView(greeting, gp);

        ImageView heroArt = new ImageView(this);
        heroArt.setImageResource(R.drawable.liastralex_hero);
        heroArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        heroArt.setBackground(round(PANEL_ALT, 24));
        heroArt.setClipToOutline(true);
        LinearLayout.LayoutParams artParams = params(-1, 220);
        artParams.topMargin = dp(14);
        root.addView(heroArt, artParams);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(22), dp(24), dp(22), dp(22));
        hero.setBackground(gradient(new int[]{Color.rgb(48, 35, 88), Color.rgb(23, 27, 54), Color.rgb(15, 20, 39)}, 28));
        LinearLayout.LayoutParams hp = params(-1, -2);
        hp.topMargin = dp(14);
        root.addView(hero, hp);
        TextView heroTag = text("✧  LIASTRALEX  /  01", 11, LAVENDER, true);
        heroTag.setLetterSpacing(0.12f);
        hero.addView(heroTag);
        TextView heroTitle = text("Создавай то,\nчего ещё нет.", 30, Color.WHITE, true);
        LinearLayout.LayoutParams htp = params(-1, -2);
        htp.topMargin = dp(14);
        hero.addView(heroTitle, htp);
        TextView heroDesc = text("Идеи превращаются в образы, эксперименты и готовые проекты.", 14, Color.rgb(205, 205, 224), false);
        LinearLayout.LayoutParams hdp = params(-1, -2);
        hdp.topMargin = dp(10);
        hero.addView(heroDesc, hdp);
        Button enter = actionButton("ОТКРЫТЬ ПРОСТРАНСТВО  →", true);
        LinearLayout.LayoutParams ep = params(-1, dp(52));
        ep.topMargin = dp(22);
        hero.addView(enter, ep);
        enter.setOnClickListener(v -> openBrowser());

        section(root, "ТВОИ ИНСТРУМЕНТЫ", "Выбирай среду для следующего шага");
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(grid, params(-1, -2));
        grid.addView(featureCard("◈", "BROWSER", "Веб-пространство", () -> openBrowser()), weightParams(1));
        View spacer = new View(this);
        grid.addView(spacer, new LinearLayout.LayoutParams(dp(10), 1));
        grid.addView(featureCard("✧", "TOOLS", "Внешние сервисы", () -> openBrowser()), weightParams(1));

        LinearLayout grid2 = new LinearLayout(this);
        grid2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams g2p = params(-1, -2);
        g2p.topMargin = dp(10);
        root.addView(grid2, g2p);
        grid2.addView(featureCard("✦", "CREATIVE LAB", "Идеи и эксперименты", () -> openBrowser()), weightParams(1));
        View spacer2 = new View(this);
        grid2.addView(spacer2, new LinearLayout.LayoutParams(dp(10), 1));
        grid2.addView(featureCard("⌘", "WORKSPACE", "Твои проекты", () -> openBrowser()), weightParams(1));

        section(root, "SIRIUS NETWORK", "Распределённая система устройств");
        LinearLayout sirius = new LinearLayout(this);
        sirius.setOrientation(LinearLayout.VERTICAL);
        sirius.setPadding(dp(18), dp(18), dp(18), dp(16));
        sirius.setBackground(round(PANEL, 22));
        root.addView(sirius, params(-1, -2));
        LinearLayout sr = new LinearLayout(this);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        TextView siriusIcon = text("✺", 25, LAVENDER, true);
        sr.addView(siriusIcon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout st = new LinearLayout(this);
        st.setOrientation(LinearLayout.VERTICAL);
        st.addView(text("SIRIUS", 17, Color.WHITE, true));
        st.addView(text("Узлы и распределённые задачи", 11, MUTED, false));
        sr.addView(st, new LinearLayout.LayoutParams(0, -2, 1));
        TextView live = text("● ACTIVE", 10, Color.rgb(125, 226, 180), true);
        sr.addView(live);
        sirius.addView(sr);
        status = text("Подключаемся к узлам…", 12, MUTED, false);
        LinearLayout.LayoutParams sp = params(-1, -2);
        sp.topMargin = dp(12);
        sirius.addView(status, sp);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ap = params(-1, dp(46));
        ap.topMargin = dp(14);
        sirius.addView(actions, ap);
        Button check = actionButton("ПРОВЕРИТЬ УЗЛЫ", false);
        actions.addView(check, weightParams(1));
        View gap = new View(this);
        actions.addView(gap, new LinearLayout.LayoutParams(dp(8), 1));
        Button test = actionButton("ТЕСТ ЗАДАЧИ", false);
        actions.addView(test, weightParams(1));
        check.setOnClickListener(v -> checkNodes());
        test.setOnClickListener(v -> testTask());

        TextView footer = text("LUMINOR  •  A CREATIVE SYSTEM", 9, Color.rgb(91, 99, 128), true);
        footer.setGravity(Gravity.CENTER);
        footer.setLetterSpacing(0.16f);
        LinearLayout.LayoutParams fp = params(-1, dp(40));
        fp.topMargin = dp(20);
        root.addView(footer, fp);

        setContentView(scroll);
        checkNodes();
    }

    private void section(LinearLayout root, String title, String subtitle) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams p = params(-1, -2);
        p.topMargin = dp(28);
        p.bottomMargin = dp(12);
        root.addView(block, p);
        block.addView(text(title, 12, LAVENDER, true));
        TextView sub = text(subtitle, 12, MUTED, false);
        LinearLayout.LayoutParams sp = params(-1, -2);
        sp.topMargin = dp(4);
        block.addView(sub, sp);
    }

    private View featureCard(String icon, String title, String subtitle, Runnable click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(16), dp(12), dp(15));
        card.setMinimumHeight(dp(132));
        card.setBackground(round(PANEL_ALT, 20));
        TextView symbol = text(icon, 23, LAVENDER, true);
        card.addView(symbol);
        TextView name = text(title, 13, Color.WHITE, true);
        LinearLayout.LayoutParams np = params(-1, -2);
        np.topMargin = dp(12);
        card.addView(name, np);
        TextView desc = text(subtitle, 10, MUTED, false);
        LinearLayout.LayoutParams dp = params(-1, -2);
        dp.topMargin = dp(4);
        card.addView(desc, dp);
        card.setOnClickListener(v -> click.run());
        return card;
    }

    private Button actionButton(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(10);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setTextColor(primary ? Color.WHITE : LAVENDER);
        b.setAllCaps(false);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setBackground(round(primary ? PURPLE : Color.rgb(39, 37, 70), 16));
        return b;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private GradientDrawable gradient(int[] colors, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), Color.rgb(74, 65, 119));
        return d;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width < 0 ? width : dp(width), height < 0 ? height : dp(height));
    }

    private LinearLayout.LayoutParams weightParams(float weight) {
        return new LinearLayout.LayoutParams(0, -1, weight);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void openBrowser() {
        startActivity(new Intent(this, com.astra.sirius.browser.LiastralexBrowserActivity.class));
    }

    private void startServiceCompat(Class<?> cls) {
        Intent i = new Intent(this, cls);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
    }

    private void checkNodes() {
        status.setText("Проверяем доступность устройств…");
        new Thread(() -> {
            String result = router.getNodesStatus();
            runOnUiThread(() -> status.setText(result));
        }).start();
    }

    private void testTask() {
        status.setText("Отправляем тестовую задачу…");
        new Thread(() -> {
            String result = dispatcher.dispatch(router.createAddTask(15, 27));
            runOnUiThread(() -> status.setText(result + "\nУзел: " + dispatcher.getLastNodeName()));
        }).start();
    }

    @Override protected void onDestroy() {
        if (browserBridge != null) browserBridge.stop();
        super.onDestroy();
    }
}