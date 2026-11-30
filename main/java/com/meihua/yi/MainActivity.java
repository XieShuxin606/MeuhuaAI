package com.meihua.yi;

import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebView;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import android.view.WindowInsetsController;
import android.content.Intent;

public class MainActivity extends AppCompatActivity {
    private WebView webView;
    private boolean isDark = false;
    private AIService aiService;
    private android.webkit.ValueCallback<android.net.Uri[]> _fileCallback;
    private static final int FILE_CHOOSER_REQUEST = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        setContentView(webView);

        applyStatusBar();

        WebSettings settings = webView.getSettings();
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        webView.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        // 只有 debug 包才开 WebView 调试，release 包插上 USB 也连不上 DevTools
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG);

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());

        // 创建 AI 服务并暴露给 JavaScript
        aiService = new AIService(this);
        webView.addJavascriptInterface(aiService, "AIService");

        // 暴露原有 Android 接口
        webView.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface
            public void exit() {
                finish();
            }

            @android.webkit.JavascriptInterface
            public void setDarkMode(boolean dark) {
                isDark = dark;
                runOnUiThread(() -> applyStatusBar());
            }
        }, "Android");

        webView.loadUrl("file:///android_asset/Meihua.html");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView webView,
                                             android.webkit.ValueCallback<android.net.Uri[]> filePathCallback,
                                             FileChooserParams fileChooserParams) {
                _fileCallback = filePathCallback;
                android.content.Intent intent = fileChooserParams.createIntent();
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    _fileCallback = null;
                    return false;
                }
                return true;
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView == null) {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    return;
                }
                // 以 JS 的返回值为唯一判据，不再靠猜页面 id：
                // "handled" 交给页面处理，其余（含 JS 尚未就绪）一律真正退出。
                webView.evaluateJavascript(
                        "(function(){try{" +
                                "  return window._doBack?String(window._doBack()):'exit';" +
                                "}catch(e){return 'exit'}})()",
                        value -> {
                            if (value != null && value.contains("handled")) {
                                return;
                            }
                            setEnabled(false);
                            getOnBackPressedDispatcher().onBackPressed();
                        }
                );
            }
        });
    }

    // 供 AIService 调用的 WebView JS 执行方法
    public void runWebViewJavascript(String js) {
        if (webView != null) {
            webView.evaluateJavascript(js, null);
        }
    }

    @SuppressWarnings("deprecation")
    private void applyStatusBar() {
        try {
            View decor = getWindow().getDecorView();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Android 11+ 使用新 API
                getWindow().setStatusBarColor(isDark ? Color.parseColor("#111111") : Color.WHITE);
                WindowInsetsController controller = getWindow().getInsetsController();
                if (controller != null) {
                    if (isDark) {
                        controller.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                    } else {
                        controller.setSystemBarsAppearance(
                                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        );
                    }
                }
            } else {
                // Android 11 以下使用旧 API
                int flags = decor.getSystemUiVisibility();
                if (isDark) {
                    getWindow().setStatusBarColor(Color.parseColor("#111111"));
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    getWindow().setStatusBarColor(Color.WHITE);
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                decor.setSystemUiVisibility(flags);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.loadUrl("about:blank");
            webView.clearHistory();
            webView.removeAllViews();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST) {
            if (_fileCallback != null) {
                android.net.Uri[] results = null;
                if (resultCode == RESULT_OK && data != null) {
                    String dataString = data.getDataString();
                    if (dataString != null) {
                        results = new android.net.Uri[]{android.net.Uri.parse(dataString)};
                    } else if (data.getClipData() != null) {
                        results = new android.net.Uri[data.getClipData().getItemCount()];
                        for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                            results[i] = data.getClipData().getItemAt(i).getUri();
                        }
                    }
                }
                _fileCallback.onReceiveValue(results);
                _fileCallback = null;
            }
        }
    }
}