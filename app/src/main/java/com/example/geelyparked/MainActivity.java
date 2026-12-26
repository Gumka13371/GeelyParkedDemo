package com.example.geelyparked;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.net.Uri;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

public final class MainActivity extends Activity {
    private static final String HOME = "https://www.youtube.com/";
    private static final int MAX_TABS = 8;
    private static final int INK = 0xff20252b;
    private static final int MUTED = 0xff58616c;
    private static final int PANEL = 0xfff4f5f6;
    private static final int CARD = 0xffe6e9ed;
    private static final int ACCENT = 0xff35495a;
    private static final int SELECTED = 0xffd5e0e8;
    private final ArrayList<Tab> tabs = new ArrayList<>();
    private Tab activeTab;
    private WebView page;
    private EditText address;
    private FrameLayout root;
    private LinearLayout browser;
    private LinearLayout toolbar;
    private FrameLayout content;
    private View startPage;
    private LinearLayout rail;
    private LinearLayout railItems;
    private Button drawerButton;
    private View drawerShade;
    private ScrollView sidebar;
    private LinearLayout sidebarItems;
    private boolean drawerOpen;
    private ProgressBar progress;
    private Button back;
    private Button youtube;
    private Button expand;
    private Button open;
    private Button restore;
    private Button star;
    private HorizontalScrollView bookmarkBar;
    private LinearLayout bookmarkList;
    private SharedPreferences preferences;
    private final Set<String> bookmarks = new LinkedHashSet<>();
    private boolean expanded;
    private View video;
    private WebChromeClient.CustomViewCallback videoCallback;

    private static final class Tab {
        WebView view;
        Bitmap preview;
        Bitmap favicon;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setBackgroundColor(PANEL);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets edges = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(edges.left, edges.top, edges.right, edges.bottom);
            return insets;
        });
        browser = new LinearLayout(this);
        browser.setOrientation(LinearLayout.VERTICAL);
        browser.setFocusableInTouchMode(true);
        root.addView(browser);
        setContentView(root);

        preferences = getSharedPreferences("browser", MODE_PRIVATE);
        activeTab = new Tab();
        page = createPage(activeTab);
        tabs.add(activeTab);
        addToolbar();
        addBookmarkBar();
        addContent();
        address.setOnFocusChangeListener((view, editing) -> {
            youtube.setVisibility(editing ? View.GONE : View.VISIBLE);
            star.setVisibility(editing ? View.GONE : View.VISIBLE);
            if (editing) setDrawerOpen(false);
            updateBookmarkVisibility();
            back.setContentDescription(editing ? "Отменить ввод" : "Назад");
            sizeToolbar(toolbar.getWidth());
            if (!editing) updateAddress(page.getUrl());
        });
        updateRail();
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::goBack);
        updateAddress(null);
    }

    private WebView createPage(Tab tab) {
        WebView web = new WebView(this);
        tab.view = web;
        web.setBackgroundColor(Color.WHITE);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBuiltInZoomControls(true);
        web.getSettings().setDisplayZoomControls(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap icon) {
                tab.preview = null;
                tab.favicon = icon;
                if (tab == activeTab) updateAddress(url);
                updateRail();
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                if (tab == activeTab) updateAddress(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                updateRail();
                if (drawerOpen && tab == activeTab) {
                    view.post(() -> {
                        if (!drawerOpen || tab != activeTab || isFinishing()) return;
                        captureTab();
                        updateSidebar();
                    });
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"https".equalsIgnoreCase(request.getUrl().getScheme());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedIcon(WebView view, Bitmap icon) {
                tab.favicon = icon;
                updateRail();
            }

            @Override
            public void onProgressChanged(WebView view, int value) {
                if (tab == activeTab && progress != null) {
                    progress.setProgress(value, true);
                    progress.setVisibility(value < 100 && !isStart(page.getUrl())
                            ? View.VISIBLE : View.GONE);
                }
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (tab != activeTab || video != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                video = view;
                videoCallback = callback;
                browser.setVisibility(View.GONE);
                restore.setVisibility(View.GONE);
                showSystemBars(false);
                root.addView(video, new FrameLayout.LayoutParams(-1, -1));
            }

            @Override
            public void onHideCustomView() {
                if (tab == activeTab) exitVideo();
            }
        });
        return web;
    }

    private void updateAddress(String url) {
        boolean blank = isStart(url);
        if (!address.hasFocus()) address.setText(blank ? "" : url);
        updateStar(url);
        if (startPage != null) {
            if (blank && startPage.getVisibility() != View.VISIBLE) {
                startPage.setVisibility(View.VISIBLE);
                appear(startPage, 8);
            } else if (!blank) {
                startPage.setVisibility(View.GONE);
            }
        }
    }

    private boolean isStart(String url) {
        return url == null || "about:blank".equals(url);
    }

    private void appear(View view, int offset) {
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(dp(offset));
        view.animate().alpha(1f).translationY(0).setDuration(180).start();
    }

    private void addToolbar() {
        toolbar = new LinearLayout(this);
        toolbar.setBackgroundColor(PANEL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        browser.addView(toolbar);
        back = button("←", false);
        back.setContentDescription("Назад");
        back.setOnClickListener(view -> goBack());
        toolbar.addView(back);

        address = searchField("Поиск или адрес");
        toolbar.addView(address, new LinearLayout.LayoutParams(0, -2, 1));

        open = button("→", true);
        open.setContentDescription("Поиск или переход");
        open.setOnClickListener(view -> openAddress(address));
        toolbar.addView(open);

        star = button("☆", false);
        star.setOnClickListener(view -> toggleBookmark());
        toolbar.addView(star);

        expand = button("⛶", false);
        expand.setContentDescription("Развернуть страницу");
        expand.setOnClickListener(view -> setExpanded(true));
        toolbar.addView(expand);

        youtube = button("", false);
        youtube.setBackground(touchBackground(0xffffe8eb));
        youtube.setTextColor(0xffb6203c);
        youtube.setText("▶");
        youtube.setContentDescription("Открыть YouTube");
        youtube.setOnClickListener(view -> openYouTube());
        toolbar.addView(youtube);

        restore = button("↙", false);
        restore.setContentDescription("Вернуть панель браузера");
        restore.setVisibility(View.GONE);
        restore.setOnClickListener(view -> setExpanded(false));
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(dp(60), dp(60),
                Gravity.TOP | Gravity.END);
        corner.setMargins(0, dp(12), dp(12), 0);
        root.addView(restore, corner);
        toolbar.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop,
                                            oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft) sizeToolbar(right - left);
        });
        browser.requestFocus();
    }

    private void updateRail() {
        railItems.removeAllViews();
        for (Tab tab : tabs) {
            ImageButton icon = new ImageButton(this);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setPadding(dp(13), dp(13), dp(13), dp(13));
            if (tab.favicon == null) icon.setImageResource(R.drawable.ic_tab);
            else icon.setImageBitmap(tab.favicon);
            icon.setBackground(touchBackground(tab == activeTab ? SELECTED : Color.TRANSPARENT));
            icon.setSelected(tab == activeTab);
            String title = tabTitle(tab);
            icon.setTooltipText(title);
            icon.setContentDescription("Вкладка: " + title);
            icon.setOnClickListener(view -> selectTab(tab));
            LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(-1, dp(46));
            slot.bottomMargin = dp(4);
            railItems.addView(icon, slot);
        }
    }

    private void addContent() {
        LinearLayout body = new LinearLayout(this);
        browser.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setPadding(dp(4), dp(6), dp(4), dp(6));
        rail.setBackgroundColor(CARD);
        body.addView(rail, new LinearLayout.LayoutParams(dp(54), -1));
        drawerButton = button("▥", false);
        drawerButton.setContentDescription("Открыть панель вкладок");
        drawerButton.setOnClickListener(view -> setDrawerOpen(!drawerOpen));
        rail.addView(drawerButton, new LinearLayout.LayoutParams(-1, dp(46)));
        ScrollView railScroll = new ScrollView(this);
        railScroll.setVerticalScrollBarEnabled(false);
        railItems = new LinearLayout(this);
        railItems.setOrientation(LinearLayout.VERTICAL);
        railItems.setPadding(0, dp(6), 0, 0);
        railScroll.addView(railItems);
        rail.addView(railScroll, new LinearLayout.LayoutParams(-1, -2, 1));
        Button add = button("+", false);
        add.setContentDescription("Новая вкладка");
        add.setOnClickListener(view -> newTab(null));
        rail.addView(add, new LinearLayout.LayoutParams(-1, dp(46)));

        FrameLayout viewport = new FrameLayout(this);
        body.addView(viewport, new LinearLayout.LayoutParams(0, -1, 1));
        content = new FrameLayout(this);
        content.setBackground(rounded(Color.WHITE));
        content.setClipToOutline(true);
        FrameLayout.LayoutParams surface = new FrameLayout.LayoutParams(-1, -1);
        surface.setMargins(dp(8), 0, dp(8), dp(8));
        viewport.addView(content, surface);
        drawerShade = new View(this);
        drawerShade.setBackgroundColor(0x3020252b);
        drawerShade.setVisibility(View.GONE);
        drawerShade.setContentDescription("Закрыть панель");
        drawerShade.setOnClickListener(view -> setDrawerOpen(false));
        viewport.addView(drawerShade, new FrameLayout.LayoutParams(-1, -1));
        sidebar = new ScrollView(this);
        sidebar.setBackgroundColor(PANEL);
        sidebar.setVisibility(View.GONE);
        sidebar.setClickable(true);
        sidebarItems = new LinearLayout(this);
        sidebarItems.setOrientation(LinearLayout.VERTICAL);
        sidebarItems.setPadding(dp(12), dp(14), dp(12), dp(14));
        sidebar.addView(sidebarItems);
        viewport.addView(sidebar, new FrameLayout.LayoutParams(dp(250), -1, Gravity.START));
        viewport.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop,
                                             oldRight, oldBottom) -> {
            int width = Math.min(dp(250), right - left);
            if (sidebar.getLayoutParams().width != width) {
                sidebar.getLayoutParams().width = width;
                sidebar.requestLayout();
            }
        });
        content.addView(page, new FrameLayout.LayoutParams(-1, -1));
        startPage = makeStartPage();
        startPage.setVisibility(View.GONE);
        content.addView(startPage, new FrameLayout.LayoutParams(-1, -1));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(ACCENT));
        progress.setVisibility(View.GONE);
        content.addView(progress, new FrameLayout.LayoutParams(-1, dp(4), Gravity.TOP));
    }

    private View makeStartPage() {
        FrameLayout surface = new FrameLayout(this);
        surface.setBackgroundColor(0xfffafbfc);
        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(dp(16), 0, dp(16), 0);
        surface.addView(center, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

        ImageView mark = new ImageView(this);
        mark.setImageResource(R.mipmap.parked_web_icon);
        mark.setContentDescription(null);
        center.addView(mark, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView name = new TextView(this);
        name.setText("Parked Web");
        name.setTextColor(INK);
        name.setTextSize(27);
        name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
        LinearLayout.LayoutParams nameSpace = new LinearLayout.LayoutParams(-2, -2);
        nameSpace.setMargins(0, dp(5), 0, dp(14));
        center.addView(name, nameSpace);
        surface.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop,
                                             oldRight, oldBottom) -> {
            int visibility = bottom - top >= dp(245) ? View.VISIBLE : View.GONE;
            mark.setVisibility(visibility);
            name.setVisibility(visibility);
        });

        LinearLayout search = new LinearLayout(this);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setPadding(dp(4), dp(4), dp(4), dp(4));
        search.setBackground(rounded(CARD));
        center.addView(search, new LinearLayout.LayoutParams(-1, -2));
        center.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft) {
                search.setLayoutParams(new LinearLayout.LayoutParams(
                        Math.max(0, Math.min(right - left - dp(32), dp(460))), -2));
            }
        });
        EditText query = searchField("Поиск в интернете");
        query.setBackgroundColor(Color.TRANSPARENT);
        query.setTextSize(18);
        search.addView(query, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button submit = button("→", true);
        submit.setContentDescription("Найти");
        submit.setOnClickListener(view -> openAddress(query));
        search.addView(submit, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView version = new TextView(this);
        version.setText(BuildConfig.VERSION_NAME);
        version.setContentDescription("Версия " + BuildConfig.VERSION_NAME);
        version.setTextColor(MUTED);
        version.setTextSize(13);
        version.setPadding(0, dp(10), 0, 0);
        center.addView(version);
        return surface;
    }

    private EditText searchField(String hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setContentDescription(hint);
        field.setHintTextColor(MUTED);
        field.setTextColor(INK);
        field.setBackground(rounded(CARD));
        field.setPadding(dp(16), 0, dp(16), 0);
        field.setSingleLine();
        field.setSelectAllOnFocus(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            openAddress(field);
            return true;
        });
        return field;
    }

    private void setDrawerOpen(boolean show) {
        if (drawerOpen == show) return;
        drawerOpen = show;
        sidebar.animate().cancel();
        drawerShade.animate().cancel();
        drawerButton.setContentDescription(show ? "Свернуть панель вкладок" : "Открыть панель вкладок");
        drawerButton.setSelected(show);
        float offset = -sidebar.getLayoutParams().width;
        if (show) {
            hideKeyboard();
            page.requestFocus();
            captureTab();
            updateSidebar();
            sidebar.setTranslationX(offset);
            drawerShade.setAlpha(0f);
            sidebar.setVisibility(View.VISIBLE);
            drawerShade.setVisibility(View.VISIBLE);
            sidebar.animate().translationX(0).setDuration(220).start();
            drawerShade.animate().alpha(1).setDuration(220).start();
        } else {
            sidebar.animate().translationX(offset).setDuration(180).withEndAction(() -> {
                if (!drawerOpen) {
                    sidebar.setVisibility(View.GONE);
                    drawerShade.setVisibility(View.GONE);
                }
            }).start();
            drawerShade.animate().alpha(0).setDuration(180).start();
        }
        updateBookmarkVisibility();
    }

    private void updateSidebar() {
        sidebarItems.removeAllViews();
        sidebarButton("+ Новая вкладка", true).setOnClickListener(view -> newTab(null));
        for (Tab tab : tabs) {
            addTabCard(tab);
        }
        if (!bookmarks.isEmpty()) {
            TextView label = new TextView(this);
            label.setText("Закладки");
            label.setTextColor(MUTED);
            label.setTextSize(15);
            label.setPadding(dp(12), dp(16), 0, dp(4));
            sidebarItems.addView(label);
            for (String url : bookmarks) {
                Button item = sidebarButton(bookmarkLabel(url), false);
                configureBookmark(item, url);
                item.setOnClickListener(view -> {
                    setDrawerOpen(false);
                    page.loadUrl(url);
                });
            }
        }
    }

    private Button sidebarButton(String title, boolean selected) {
        Button item = button(title, false);
        item.setTextSize(16);
        item.setSingleLine();
        item.setEllipsize(TextUtils.TruncateAt.END);
        item.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        item.setPadding(dp(12), 0, dp(12), 0);
        item.setBackground(touchBackground(selected ? SELECTED : CARD));
        LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(-1, dp(54));
        space.bottomMargin = dp(6);
        sidebarItems.addView(item, space);
        return item;
    }

    private void captureTab() {
        if (isStart(page.getUrl())) return;
        int width = page.getWidth();
        int height = page.getHeight();
        if (width <= 0 || height <= 0) return;
        Bitmap preview = Bitmap.createBitmap(480, 240, Bitmap.Config.RGB_565);
        float scale = Math.max(480f / width, 240f / height);
        Canvas canvas = new Canvas(preview);
        canvas.scale(scale, scale);
        page.draw(canvas);
        activeTab.preview = preview;
    }

    private void selectTab(Tab tab) {
        setDrawerOpen(false);
        if (tab == activeTab) return;
        captureTab();
        pausePage();
        content.removeView(page);
        activeTab = tab;
        page = tab.view;
        content.addView(page, 0, new FrameLayout.LayoutParams(-1, -1));
        page.onResume();
        page.requestFocus();
        updateAddress(page.getUrl());
        progress.setVisibility(View.GONE);
        if (!isStart(page.getUrl())) appear(page, 6);
        updateRail();
    }

    private void newTab(String url) {
        if (tabs.size() >= MAX_TABS) {
            Toast.makeText(this, "Можно открыть до 8 вкладок", Toast.LENGTH_SHORT).show();
            return;
        }
        Tab tab = new Tab();
        createPage(tab);
        tabs.add(tab);
        selectTab(tab);
        if (url != null) page.loadUrl(url);
    }

    private void openYouTube() {
        if (isStart(page.getUrl())) {
            page.loadUrl(HOME);
            return;
        }
        for (Tab tab : tabs) {
            URI url = httpsUri(tab.view.getUrl());
            if (url != null && ("youtube.com".equalsIgnoreCase(url.getHost())
                    || "www.youtube.com".equalsIgnoreCase(url.getHost())
                    || "m.youtube.com".equalsIgnoreCase(url.getHost()))) {
                selectTab(tab);
                return;
            }
        }
        if (tabs.size() >= MAX_TABS) {
            page.loadUrl(HOME);
            return;
        }
        newTab(HOME);
    }

    private void closeTab(Tab tab) {
        if (tabs.size() == 1) {
            Tab replacement = new Tab();
            createPage(replacement);
            tabs.add(replacement);
        }
        int position = tabs.indexOf(tab);
        tabs.remove(position);
        if (tab == activeTab) selectTab(tabs.get(Math.min(position, tabs.size() - 1)));
        tab.view.destroy();
        updateRail();
        if (drawerOpen) updateSidebar();
    }

    private void addTabCard(Tab tab) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(tab == activeTab ? SELECTED : CARD));
        card.setClipToOutline(true);
        LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(-1, -2);
        space.bottomMargin = dp(8);
        sidebarItems.addView(card, space);

        LinearLayout header = new LinearLayout(this);
        card.addView(header);
        String title = tabTitle(tab);
        Button label = button(title, false);
        label.setBackground(touchBackground(Color.TRANSPARENT));
        label.setTextSize(16);
        label.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        label.setPadding(dp(10), 0, dp(4), 0);
        label.setSingleLine();
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setOnClickListener(view -> selectTab(tab));
        header.addView(label, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button close = button("×", false);
        close.setContentDescription("Закрыть вкладку " + title);
        close.setOnClickListener(view -> {
            close.setEnabled(false);
            label.setEnabled(false);
            card.animate().alpha(0).translationX(-dp(16)).setDuration(150)
                    .withEndAction(() -> {
                        if (tabs.contains(tab)) closeTab(tab);
                    }).start();
        });
        header.addView(close, new LinearLayout.LayoutParams(dp(48), dp(48)));

        if (tab.preview == null) return;
        ImageView thumbnail = new ImageView(this);
        thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbnail.setImageBitmap(tab.preview);
        thumbnail.setContentDescription("Миниатюра вкладки " + title);
        thumbnail.setOnClickListener(view -> selectTab(tab));
        card.addView(thumbnail, new LinearLayout.LayoutParams(-1, dp(110)));
    }

    private String tabTitle(Tab tab) {
        String title = tab.view.getTitle();
        return isStart(tab.view.getUrl()) || title == null || title.isBlank()
                ? "Новая вкладка" : title;
    }

    private void addBookmarkBar() {
        bookmarkBar = new HorizontalScrollView(this);
        bookmarkBar.setBackgroundColor(PANEL);
        bookmarkBar.setHorizontalScrollBarEnabled(false);
        bookmarkList = new LinearLayout(this);
        bookmarkList.setPadding(dp(10), 0, dp(10), dp(10));
        bookmarkBar.addView(bookmarkList);
        browser.addView(bookmarkBar);
        loadBookmarks();
    }

    private void loadBookmarks() {
        bookmarks.clear();
        try {
            JSONArray saved = new JSONArray(preferences.getString("bookmarks", "[]"));
            for (int i = 0; i < saved.length(); i++) {
                String url = saved.optString(i);
                if (httpsUri(url) != null) bookmarks.add(url);
            }
        } catch (JSONException ignored) {
            // A damaged preference should not prevent the browser from opening.
        }
        showBookmarks();
    }

    private void updateStar(String url) {
        boolean saved = bookmarks.contains(url);
        star.setText(saved ? "★" : "☆");
        star.setTextColor(saved ? ACCENT : INK);
        star.setContentDescription(saved ? "Удалить закладку" : "Добавить закладку");
        star.setEnabled(httpsUri(url) != null);
    }

    private void toggleBookmark() {
        String url = page.getUrl();
        if (httpsUri(url) == null) return;
        if (bookmarks.contains(url)) {
            confirmRemoval(url);
            return;
        }
        bookmarks.add(url);
        saveBookmarks();
        bookmarkBar.post(() -> bookmarkBar.scrollTo(bookmarkList.getWidth(), 0));
        Toast.makeText(this, "Закладка сохранена", Toast.LENGTH_SHORT).show();
    }

    private void confirmRemoval(String url) {
        new AlertDialog.Builder(this)
                .setTitle("Удалить закладку?")
                .setMessage(url)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, which) -> {
                    bookmarks.remove(url);
                    saveBookmarks();
                })
                .show();
    }

    private void saveBookmarks() {
        preferences.edit().putString("bookmarks", new JSONArray(bookmarks).toString()).apply();
        showBookmarks();
    }

    private void showBookmarks() {
        bookmarkList.removeAllViews();
        for (String url : bookmarks) {
            Button item = button(bookmarkLabel(url), false);
            item.setTextSize(18);
            item.setSingleLine();
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setMaxWidth(dp(280));
            item.setPadding(dp(18), 0, dp(18), 0);
            configureBookmark(item, url);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(56));
            params.setMarginEnd(dp(8));
            bookmarkList.addView(item, params);
        }
        updateStar(page.getUrl());
        updateBookmarkVisibility();
        if (drawerOpen) updateSidebar();
    }

    private String bookmarkLabel(String url) {
        URI uri = URI.create(url);
        String label = uri.getHost().replaceFirst("^www\\.", "");
        return uri.getPath().length() > 1 ? label + uri.getPath() : label;
    }

    private void configureBookmark(Button item, String url) {
        item.setOnClickListener(view -> page.loadUrl(url));
        item.setOnLongClickListener(view -> {
            confirmRemoval(url);
            return true;
        });
    }

    private void updateBookmarkVisibility() {
        bookmarkBar.setVisibility(bookmarks.isEmpty() || expanded || address.hasFocus()
                || drawerOpen
                ? View.GONE : View.VISIBLE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(8));
        return background;
    }

    private Button button(String text, boolean primary) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(text);
        button.setTextColor(primary ? Color.WHITE : INK);
        button.setBackground(touchBackground(primary ? ACCENT : CARD));
        button.setPadding(0, 0, 0, 0);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        return button;
    }

    private RippleDrawable touchBackground(int color) {
        return new RippleDrawable(ColorStateList.valueOf(0x3035495a),
                rounded(color), rounded(Color.WHITE));
    }

    private void sizeToolbar(int width) {
        boolean wide = width >= dp(900);
        boolean compact = width < dp(660);
        int height = dp(wide ? 60 : compact ? 50 : 54);
        int gap = dp(compact ? 4 : 8);
        toolbar.setPadding(gap, dp(6), gap, dp(6));
        back.setLayoutParams(new LinearLayout.LayoutParams(height, height));
        boolean editing = address.hasFocus();
        open.setVisibility(editing || width >= dp(520) ? View.VISIBLE : View.GONE);
        expand.setVisibility(!editing && width >= dp(420) ? View.VISIBLE : View.GONE);
        for (Button button : new Button[]{star, expand, youtube, open}) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(height, height);
            params.setMarginStart(gap);
            button.setLayoutParams(params);
        }
        address.setTextSize(wide ? 21 : 18);
        LinearLayout.LayoutParams field = new LinearLayout.LayoutParams(0, dp(wide ? 50 : 46), 1);
        field.setMarginStart(gap);
        address.setLayoutParams(field);
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        WindowInsetsController controller = root.getWindowInsetsController();
        if (controller != null) {
            controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    private void showSystemBars(boolean show) {
        WindowInsetsController controller = root.getWindowInsetsController();
        if (controller == null) return;
        if (show) controller.show(WindowInsets.Type.systemBars());
        else controller.hide(WindowInsets.Type.systemBars());
    }

    private void hideKeyboard() {
        WindowInsetsController controller = root.getWindowInsetsController();
        if (controller != null) controller.hide(WindowInsets.Type.ime());
    }

    private void setExpanded(boolean value) {
        expanded = value;
        toolbar.setVisibility(value ? View.GONE : View.VISIBLE);
        if (value) setDrawerOpen(false);
        rail.setVisibility(value ? View.GONE : View.VISIBLE);
        updateBookmarkVisibility();
        FrameLayout.LayoutParams surface = (FrameLayout.LayoutParams) content.getLayoutParams();
        int margin = value ? 0 : dp(8);
        surface.setMargins(margin, 0, margin, margin);
        content.setLayoutParams(surface);
        content.setClipToOutline(!value);
        restore.setVisibility(value ? View.VISIBLE : View.GONE);
        showSystemBars(!value);
    }

    private URI httpsUri(String input) {
        if (input == null) return null;
        try {
            URI url = new URI(input);
            if ("https".equalsIgnoreCase(url.getScheme()) && url.getHost() != null
                    && url.getUserInfo() == null) {
                return url;
            }
        } catch (URISyntaxException ignored) {
            return null;
        }
        return null;
    }

    private void openAddress(EditText field) {
        String input = field.getText().toString().trim();
        if (input.isEmpty()) return;
        URI url = httpsUri(input.contains("://") ? input : "https://" + input);
        if (input.contains("://") && url == null) {
            Toast.makeText(this, "Введите HTTPS-адрес сайта", Toast.LENGTH_SHORT).show();
            return;
        }
        String target = url != null && (input.contains("://") || url.getHost().contains("."))
                ? url.toASCIIString()
                : "https://www.google.com/search?q=" + Uri.encode(input);
        hideKeyboard();
        page.requestFocus();
        page.loadUrl(target);
    }

    private void goBack() {
        if (video != null) {
            exitVideo();
        } else if (drawerOpen) {
            setDrawerOpen(false);
        } else if (expanded) {
            setExpanded(false);
        } else if (address.hasFocus()) {
            hideKeyboard();
            page.requestFocus();
        } else if (page.canGoBack()) {
            page.goBack();
        } else {
            finish();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        goBack();
    }

    private void exitVideo() {
        if (video == null) return;
        root.removeView(video);
        video = null;
        browser.setVisibility(View.VISIBLE);
        setExpanded(expanded);
        WebChromeClient.CustomViewCallback callback = videoCallback;
        videoCallback = null;
        callback.onCustomViewHidden();
    }

    private void pausePage() {
        page.evaluateJavascript("document.querySelectorAll('video,audio').forEach(m=>m.pause())", null);
        page.onPause();
    }

    @Override
    protected void onPause() {
        pausePage();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        page.onResume();
    }

    @Override
    protected void onDestroy() {
        exitVideo();
        content.removeView(page);
        for (Tab tab : tabs) tab.view.destroy();
        super.onDestroy();
    }
}
