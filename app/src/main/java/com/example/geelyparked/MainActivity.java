package com.example.geelyparked;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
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
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
    private static final int PANEL = 0xff191821;
    private static final int CARD = 0xff302b3d;
    private final ArrayList<Tab> tabs = new ArrayList<>();
    private Tab activeTab;
    private WebView page;
    private EditText address;
    private FrameLayout root;
    private LinearLayout browser;
    private LinearLayout toolbar;
    private Button back;
    private Button youtube;
    private Button tabCount;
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
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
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
        address.setOnFocusChangeListener((view, editing) -> {
            youtube.setVisibility(editing ? View.GONE : View.VISIBLE);
            tabCount.setVisibility(editing ? View.GONE : View.VISIBLE);
            star.setVisibility(editing ? View.GONE : View.VISIBLE);
            updateBookmarkVisibility();
            back.setContentDescription(editing ? "Отменить ввод" : "Назад");
            sizeToolbar(toolbar.getWidth());
            if (!editing) updateAddress(page.getUrl());
        });
        browser.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        updateTabCount();
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::goBack);
        page.loadUrl(HOME);
    }

    private WebView createPage(Tab tab) {
        WebView web = new WebView(this);
        tab.view = web;
        web.setBackgroundColor(Color.BLACK);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setBuiltInZoomControls(true);
        web.getSettings().setDisplayZoomControls(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap icon) {
                if (tab == activeTab) updateAddress(url);
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                if (tab == activeTab) updateAddress(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"https".equalsIgnoreCase(request.getUrl().getScheme());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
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
        if (!address.hasFocus()) address.setText("about:blank".equals(url) ? "" : url);
        updateStar(url);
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

        address = new EditText(this);
        address.setHint("Поиск или адрес");
        address.setContentDescription("Поиск или адрес");
        address.setHintTextColor(0xffaebdcc);
        address.setTextColor(Color.WHITE);
        GradientDrawable addressBackground = rounded(CARD);
        addressBackground.setCornerRadius(dp(32));
        address.setBackground(addressBackground);
        address.setPadding(dp(16), 0, dp(16), 0);
        address.setSingleLine();
        address.setSelectAllOnFocus(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT);
        address.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        address.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            openAddress();
            return true;
        });
        toolbar.addView(address, new LinearLayout.LayoutParams(0, -2, 1));

        open = button("→", true);
        open.setContentDescription("Поиск или переход");
        open.setOnClickListener(view -> openAddress());
        toolbar.addView(open);

        star = button("☆", false);
        star.setOnClickListener(view -> toggleBookmark());
        toolbar.addView(star);

        expand = button("⛶", false);
        expand.setContentDescription("Развернуть страницу");
        expand.setOnClickListener(view -> setExpanded(true));
        toolbar.addView(expand);

        tabCount = button("", false);
        tabCount.setOnClickListener(view -> showTabs());
        toolbar.addView(tabCount);

        youtube = button("", false);
        youtube.setBackground(rounded(0xff542638));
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

    private void updateTabCount() {
        tabCount.setText(Integer.toString(tabs.size()));
        tabCount.setContentDescription("Вкладки");
    }

    private void captureTab() {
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
        if (tab == activeTab) return;
        captureTab();
        pausePage();
        browser.removeView(page);
        activeTab = tab;
        page = tab.view;
        browser.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        page.onResume();
        page.requestFocus();
        updateAddress(page.getUrl());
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
        updateTabCount();
        if (url == null) {
            address.requestFocus();
            address.post(() -> {
                WindowInsetsController controller = address.getWindowInsetsController();
                if (controller != null && address.hasFocus()) controller.show(WindowInsets.Type.ime());
            });
        } else {
            page.loadUrl(url);
        }
    }

    private void openYouTube() {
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
        updateTabCount();
    }

    private void showTabs() {
        captureTab();
        ScrollView scroll = new ScrollView(this);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(12), dp(8), dp(12), dp(12));
        grid.setBackgroundColor(PANEL);
        scroll.addView(grid);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Вкладки")
                .setView(scroll)
                .setNegativeButton("Назад", null)
                .setPositiveButton("+ Новая вкладка", (window, which) -> newTab(null))
                .create();
        fillTabCards(grid, dialog);
        dialog.show();
        dialog.getWindow().setLayout(Math.min(root.getWidth() - dp(24), dp(960)), -2);
    }

    private void fillTabCards(LinearLayout grid, AlertDialog dialog) {
        grid.removeAllViews();
        int columns = root.getWidth() >= dp(720) ? 2 : 1;
        LinearLayout row = null;
        for (int i = 0; i < tabs.size(); i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                grid.addView(row);
            }
            Tab tab = tabs.get(i);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(rounded(tab == activeTab ? 0xff594571 : CARD));
            card.setClipToOutline(true);
            LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(0, -2, 1);
            space.setMargins(dp(6), dp(6), dp(6), dp(6));
            row.addView(card, space);

            LinearLayout header = new LinearLayout(this);
            header.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(header);
            String title = tab.view.getTitle();
            if (title == null || title.isBlank() || "about:blank".equals(tab.view.getUrl())) {
                title = "Новая вкладка";
            }
            Button label = button(title, false);
            label.setBackgroundColor(Color.TRANSPARENT);
            label.setTextSize(18);
            label.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            label.setPadding(dp(14), 0, dp(8), 0);
            label.setSingleLine();
            label.setEllipsize(TextUtils.TruncateAt.END);
            View.OnClickListener activate = view -> {
                dialog.dismiss();
                selectTab(tab);
            };
            label.setOnClickListener(activate);
            header.addView(label, new LinearLayout.LayoutParams(0, dp(56), 1));
            Button close = button("×", false);
            close.setContentDescription("Закрыть вкладку " + title);
            close.setOnClickListener(view -> {
                boolean last = tabs.size() == 1;
                closeTab(tab);
                if (last) dialog.dismiss();
                else fillTabCards(grid, dialog);
            });
            header.addView(close, new LinearLayout.LayoutParams(dp(56), dp(56)));

            ImageView thumbnail = new ImageView(this);
            thumbnail.setBackgroundColor(0xff211c2c);
            thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumbnail.setImageBitmap(tab.preview);
            thumbnail.setContentDescription("Открыть вкладку " + title);
            thumbnail.setOnClickListener(activate);
            card.addView(thumbnail, new LinearLayout.LayoutParams(-1, dp(128)));
        }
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
        star.setTextColor(saved ? 0xffffce66 : Color.WHITE);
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
            URI uri = URI.create(url);
            String label = uri.getHost().replaceFirst("^www\\.", "");
            if (uri.getPath().length() > 1) label += uri.getPath();
            Button item = button(label, false);
            item.setTextSize(18);
            item.setSingleLine();
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setMaxWidth(dp(280));
            item.setPadding(dp(18), 0, dp(18), 0);
            item.setOnClickListener(view -> page.loadUrl(url));
            item.setOnLongClickListener(view -> {
                confirmRemoval(url);
                return true;
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(56));
            params.setMarginEnd(dp(8));
            bookmarkList.addView(item, params);
        }
        updateStar(page.getUrl());
        updateBookmarkVisibility();
    }

    private void updateBookmarkVisibility() {
        bookmarkBar.setVisibility(bookmarks.isEmpty() || expanded || address.hasFocus()
                ? View.GONE : View.VISIBLE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(14));
        return background;
    }

    private Button button(String text, boolean primary) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(text);
        button.setTextColor(primary ? 0xff081c2e : Color.WHITE);
        button.setBackground(rounded(primary ? 0xffcbb8ff : CARD));
        button.setPadding(0, 0, 0, 0);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        return button;
    }

    private void sizeToolbar(int width) {
        boolean wide = width >= dp(900);
        boolean compact = width < dp(660);
        int height = dp(wide ? 76 : compact ? 56 : 64);
        int gap = dp(compact ? 4 : 10);
        toolbar.setPadding(gap, gap, gap, gap);
        back.setLayoutParams(new LinearLayout.LayoutParams(height, height));
        boolean editing = address.hasFocus();
        open.setVisibility(editing || width >= dp(520) ? View.VISIBLE : View.GONE);
        expand.setVisibility(!editing && width >= dp(420) ? View.VISIBLE : View.GONE);
        for (Button button : new Button[]{star, expand, tabCount, youtube, open}) {
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(height, height);
            params.setMarginStart(gap);
            button.setLayoutParams(params);
        }
        address.setTextSize(wide ? 25 : 20);
        address.setLayoutParams(new LinearLayout.LayoutParams(0, height, 1));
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
        updateBookmarkVisibility();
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

    private void openAddress() {
        String input = address.getText().toString().trim();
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
        browser.removeView(page);
        for (Tab tab : tabs) tab.view.destroy();
        super.onDestroy();
    }
}
