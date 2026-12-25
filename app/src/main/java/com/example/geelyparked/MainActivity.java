package com.example.geelyparked;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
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
    private View video;
    private WebChromeClient.CustomViewCallback videoCallback;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets edges = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(edges.left, edges.top, edges.right, edges.bottom);
            return insets;
        });
        browser = new LinearLayout(this);
        browser.setOrientation(LinearLayout.VERTICAL);
        root.addView(browser);
        setContentView(root);

        page = new WebView(this);
        addToolbar();
        browser.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        page.getSettings().setJavaScriptEnabled(true);
        page.getSettings().setDomStorageEnabled(true);
        page.getSettings().setAllowFileAccess(false);
        page.getSettings().setAllowContentAccess(false);
        page.getSettings().setBuiltInZoomControls(true);
        page.getSettings().setDisplayZoomControls(false);
        page.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap icon) {
                address.setText(url);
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
        LinearLayout toolbar = new LinearLayout(this);
        browser.addView(toolbar);
        Button back = new Button(this);
        back.setText("←");
        back.setContentDescription("Назад");
        back.setOnClickListener(view -> goBack());
        toolbar.addView(back);

        Button youtube = new Button(this);
        youtube.setText("YouTube");
        youtube.setOnClickListener(view -> page.loadUrl(HOME));
        toolbar.addView(youtube);

        address = new EditText(this);
        address.setHint("Адрес сайта");
        address.setSingleLine();
        address.setSelectAllOnFocus(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO);
        address.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_GO) return false;
            openAddress();
            return true;
        });
        toolbar.addView(address, new LinearLayout.LayoutParams(0, -2, 1));

        Button open = new Button(this);
        open.setText("Открыть");
        open.setOnClickListener(view -> openAddress());
        toolbar.addView(open);
    }

    private void openAddress() {
        String input = address.getText().toString().trim();
        if (!input.contains("://")) input = "https://" + input;
        try {
            URI url = new URI(input);
            if ("https".equalsIgnoreCase(url.getScheme()) && url.getHost() != null
                    && url.getUserInfo() == null) {
                address.getWindowInsetsController().hide(WindowInsets.Type.ime());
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
        videoCallback.onCustomViewHidden();
        videoCallback = null;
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
