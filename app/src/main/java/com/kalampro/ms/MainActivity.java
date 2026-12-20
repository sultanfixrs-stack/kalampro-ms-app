package com.kalampro.ms;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements TextToSpeech.OnInitListener {
    private WebView webView;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String activeLocaleTag = "none";

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        tts = new TextToSpeech(this, this);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new KalamBridge(), "KalamNative");
        webView.loadUrl("file:///android_asset/index.html");
    }

    private boolean trySetLanguage(Locale locale) {
        int res = tts.setLanguage(locale);
        if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
            activeLocaleTag = locale.toLanguageTag();
            return true;
        }
        return false;
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            ttsReady = trySetLanguage(new Locale("ar", "SA"))
                    || trySetLanguage(new Locale("ar"))
                    || trySetLanguage(new Locale("ar", "EG"));

            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {
                    notifyJs("onNativeTtsStart", utteranceId);
                }

                @Override
                public void onDone(String utteranceId) {
                    notifyJs("onNativeTtsDone", utteranceId);
                }

                @Override
                public void onError(String utteranceId) {
                    notifyJs("onNativeTtsError", utteranceId);
                }
            });

            notifyJs("onNativeTtsReady", ttsReady ? activeLocaleTag : "NO_AR_PACK");
        } else {
            ttsReady = false;
            notifyJs("onNativeTtsReady", "INIT_FAILED");
        }
    }

    private void notifyJs(String fnName, String payload) {
        if (webView == null) return;
        String safe = payload == null ? "" : payload.replace("\\", "\\\\").replace("'", "\\'");
        runOnUiThread(() -> webView.evaluateJavascript(
                "if (typeof window." + fnName + " === 'function') { window." + fnName + "('" + safe + "'); }",
                null
        ));
    }

    public class KalamBridge {
        @JavascriptInterface
        public String speakArabic(String text) {
            if (!ttsReady || tts == null || text == null || text.trim().isEmpty()) {
                return "NO_AR_PACK";
            }
            String utteranceId = "kalam_ms_" + System.currentTimeMillis();
            int code = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId);
            return (code == TextToSpeech.SUCCESS) ? "OK:" + utteranceId : "SPEAK_ERROR";
        }

        @JavascriptInterface
        public boolean isTtsReady() {
            return ttsReady;
        }

        @JavascriptInterface
        public String getTtsLocale() {
            return activeLocaleTag;
        }

        @JavascriptInterface
        public void openTtsSettings() {
            runOnUiThread(() -> {
                try {
                    Intent intent = new Intent("com.android.settings.TTS_SETTINGS");
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                } catch (Exception e) {
                    startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                }
            });
        }

        @JavascriptInterface
        public void stopAudio() {
            if (tts != null) {
                tts.stop();
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}