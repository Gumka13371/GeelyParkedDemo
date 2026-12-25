package com.example.geelyparked;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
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
import android.widget.LinearLayout;
import android.widget.Toast;

import java.net.URI;
import java.net.URISyntaxException;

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
    private boolean expanded;
    private View video;
    private WebChromeClient.CustomViewCallback videoCallback;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        getWindow().getInsetsController().setSystemBarsBehavior(
                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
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
        addToolbar();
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
            youtube.setVisibility(editing ? View.GONE : View.VISIBLE);
            expand.setVisibility(editing ? View.GONE : View.VISIBLE);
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
        int height = dp(wide ? 76 : compact ? 56 : 64);
        int gap = dp(compact ? 4 : 10);
        toolbar.setPadding(gap, gap, gap, gap);
        back.setLayoutParams(new LinearLayout.LayoutParams(height, height));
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

    private void showSystemBars(boolean show) {
        WindowInsetsController controller = getWindow().getInsetsController();
        if (show) controller.show(WindowInsets.Type.systemBars());
        else controller.hide(WindowInsets.Type.systemBars());
    }

    private void setExpanded(boolean value) {
        expanded = value;
        toolbar.setVisibility(value ? View.GONE : View.VISIBLE);
        restore.setVisibility(value ? View.VISIBLE : View.GONE);
        showSystemBars(!value);
    }

    private void openAddress() {
        String input = address.getText().toString().trim();
        if (!input.contains("://")) input = "https://" + input;
        try {
            URI url = new URI(input);
            if ("https".equalsIgnoreCase(url.getScheme()) && url.getHost() != null
                    && url.getUserInfo() == null) {
                getWindow().getInsetsController().hide(WindowInsets.Type.ime());
                page.requestFocus();
                page.loadUrl(url.toASCIIString());
                return;
            }
        } catch (URISyntaxException ignored) {
            // Invalid input uses the same message as unsupported URLs.
        }
        Toast.makeText(this, "Введите HTTPS-адрес сайта", Toast.LENGTH_SHORT).show();
    }

    private void goBack() {
        if (video != null) {
            exitVideo();
        } else if (expanded) {
            setExpanded(false);
        } else if (address.hasFocus()) {
            getWindow().getInsetsController().hide(WindowInsets.Type.ime());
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
