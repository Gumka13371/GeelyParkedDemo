package com.example.geelyparked;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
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
import android.widget.LinearLayout;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashSet;
import java.util.Set;

public final class MainActivity extends Activity {
    private static final String HOME = "https://www.youtube.com/";
    private WebView page;
    private EditText address;
    private FrameLayout root;
    private LinearLayout browser;
    private LinearLayout toolbar;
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

        page = new WebView(this);
        preferences = getSharedPreferences("browser", MODE_PRIVATE);
        addToolbar();
        addBookmarkBar();
        browser.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        page.setBackgroundColor(Color.BLACK);
        page.getSettings().setJavaScriptEnabled(true);
        page.getSettings().setDomStorageEnabled(true);
        page.getSettings().setAllowFileAccess(false);
        page.getSettings().setAllowContentAccess(false);
        page.getSettings().setBuiltInZoomControls(true);
        page.getSettings().setDisplayZoomControls(false);
        page.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap icon) {
                if (!address.hasFocus()) address.setText(url);
                updateStar(url);
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                if (!address.hasFocus()) address.setText(url);
                updateStar(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"https".equalsIgnoreCase(request.getUrl().getScheme());
            }
        });
        page.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (video != null) {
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
                exitVideo();
            }
        });
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::goBack);
        page.loadUrl(HOME);
    }

    private void addToolbar() {
        toolbar = new LinearLayout(this);
        toolbar.setBackgroundColor(0xff101720);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        browser.addView(toolbar);
        back = button("←", false);
        back.setContentDescription("Назад");
        back.setOnClickListener(view -> goBack());
        toolbar.addView(back);

        youtube = button("YouTube", false);
        youtube.setOnClickListener(view -> page.loadUrl(HOME));
        toolbar.addView(youtube);

        address = new EditText(this);
        address.setHint("Введите адрес сайта");
        address.setHintTextColor(0xffaebdcc);
        address.setTextColor(Color.WHITE);
        address.setBackground(rounded(0xff263342));
        address.setPadding(dp(16), 0, dp(16), 0);
        address.setSingleLine();
        address.setSelectAllOnFocus(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setOnFocusChangeListener((view, editing) -> {
            youtube.setVisibility(editing || toolbar.getWidth() < dp(410) ? View.GONE : View.VISIBLE);
            expand.setVisibility(editing ? View.GONE : View.VISIBLE);
            star.setVisibility(editing ? View.GONE : View.VISIBLE);
            updateBookmarkVisibility();
            back.setContentDescription(editing ? "Отменить ввод" : "Назад");
            if (!editing) address.setText(page.getUrl());
        });
        address.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_GO) return false;
            openAddress();
            return true;
        });
        toolbar.addView(address, new LinearLayout.LayoutParams(0, -2, 1));

        open = button("Открыть", true);
        open.setOnClickListener(view -> openAddress());
        toolbar.addView(open);

        star = button("☆", false);
        star.setOnClickListener(view -> toggleBookmark());
        toolbar.addView(star);

        expand = button("⛶", false);
        expand.setContentDescription("Развернуть страницу");
        expand.setOnClickListener(view -> setExpanded(true));
        toolbar.addView(expand);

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

    private void addBookmarkBar() {
        bookmarkBar = new HorizontalScrollView(this);
        bookmarkBar.setBackgroundColor(0xff101720);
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
        button.setBackground(rounded(primary ? 0xff7dd9ff : 0xff304154));
        button.setPadding(0, 0, 0, 0);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        return button;
    }

    private void sizeToolbar(int width) {
        boolean wide = width >= dp(900);
        boolean compact = width < dp(660);
        youtube.setVisibility(width < dp(410) || address.hasFocus() ? View.GONE : View.VISIBLE);
        int height = dp(wide ? 76 : compact ? 56 : 64);
        int gap = dp(compact ? 4 : 10);
        toolbar.setPadding(gap, gap, gap, gap);
        back.setLayoutParams(new LinearLayout.LayoutParams(height, height));
        LinearLayout.LayoutParams starParams = new LinearLayout.LayoutParams(height, height);
        starParams.setMarginEnd(gap);
        star.setLayoutParams(starParams);
        expand.setLayoutParams(new LinearLayout.LayoutParams(height, height));
        youtube.setText(compact ? "▶" : "YouTube");
        youtube.setContentDescription("Открыть YouTube");
        open.setText(compact ? "→" : "Открыть");
        open.setContentDescription("Открыть адрес");
        for (Button button : new Button[]{youtube, open}) {
            button.setTextSize(wide ? 22 : 18);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    compact ? height : dp(wide ? 148 : 112), height);
            params.setMargins(gap, 0, gap, 0);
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
        if (!input.contains("://")) input = "https://" + input;
        URI url = httpsUri(input);
        if (url == null) {
            Toast.makeText(this, "Введите HTTPS-адрес сайта", Toast.LENGTH_SHORT).show();
            return;
        }
        hideKeyboard();
        page.requestFocus();
        page.loadUrl(url.toASCIIString());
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

    @Override
    protected void onPause() {
        page.evaluateJavascript("document.querySelectorAll('video,audio').forEach(m=>m.pause())", null);
        page.onPause();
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
        page.destroy();
        super.onDestroy();
    }
}
