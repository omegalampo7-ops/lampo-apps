package com.omegalampo.calc;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.initialization.InitializationStatus;
import com.google.android.gms.ads.initialization.OnInitializationCompleteListener;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * CALC — one HTML file inside the APK, with one banner at the bottom.
 *
 * The page is served from https://appassets.androidplatform.net/assets/index.html, a host that is
 * intercepted before it reaches any socket and answered out of the APK's own assets. That gives
 * the page a real https origin, so localStorage lands on disk and survives a restart.
 *
 * The banner is the only network user in the app. With -PtestAds=true the ids are Google's test
 * ids and nothing is billed; with real ids the AdMob account is billed/credited per impression.
 */
public class Main extends Activity {
  private static final String HOST = "appassets.androidplatform.net";
  private static final String START = "https://" + HOST + "/assets/index.html";
  private static final String TAG = "CALC";

  private WebView web;
  private AdView adView;

  private static String mimeOf(String p) {
    if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
    if (p.endsWith(".js")) return "application/javascript";
    if (p.endsWith(".css")) return "text/css";
    if (p.endsWith(".json")) return "application/json";
    if (p.endsWith(".png")) return "image/png";
    if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
    if (p.endsWith(".webp")) return "image/webp";
    if (p.endsWith(".svg")) return "image/svg+xml";
    if (p.endsWith(".woff2")) return "font/woff2";
    return "application/octet-stream";
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);

    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Color.parseColor("#F4F5F7"));

    web = new WebView(this);
    web.setBackgroundColor(Color.parseColor("#F4F5F7"));
    if (Build.VERSION.SDK_INT >= 19) web.setLayerType(WebView.LAYER_TYPE_HARDWARE, null);

    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setDatabaseEnabled(true);
    s.setAllowFileAccess(false);
    s.setAllowContentAccess(false);
    s.setTextZoom(100);

    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onConsoleMessage(ConsoleMessage m) {
        Log.i(TAG, m.message() + " @" + m.lineNumber());
        return true;
      }
    });

    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
        Uri u = (req == null) ? null : req.getUrl();
        if (u == null || !HOST.equals(u.getHost())) return null;
        String path = u.getPath();
        if (path == null) path = "/assets/index.html";
        if (path.startsWith("/")) path = path.substring(1);
        if (path.startsWith("assets/")) path = path.substring("assets/".length());
        if (path.length() == 0) path = "index.html";
        if (path.indexOf("..") >= 0) {
          return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
        }
        try {
          InputStream in = getAssets().open(path);
          Map<String, String> h = new HashMap<String, String>();
          h.put("Cache-Control", "no-cache");
          WebResourceResponse r = new WebResourceResponse(mimeOf(path), "utf-8", in);
          r.setResponseHeaders(h);
          return r;
        } catch (Throwable e) {
          Log.i(TAG, "MISS " + path + " " + e);
          return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
        }
      }
    });

    root.addView(web, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

    adView = new AdView(this);
    adView.setAdSize(AdSize.BANNER);
    adView.setAdUnitId(BuildConfig.BANNER_UNIT);
    root.addView(adView, new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    setContentView(root);

    Log.i(TAG, "TEST_ADS=" + BuildConfig.TEST_ADS + " unit=" + BuildConfig.BANNER_UNIT);

    MobileAds.initialize(this, new OnInitializationCompleteListener() {
      @Override public void onInitializationComplete(InitializationStatus status) {
        adView.loadAd(new AdRequest.Builder().build());
      }
    });

    web.loadUrl(START);
  }

  @Override protected void onDestroy() {
    if (adView != null) adView.destroy();
    if (web != null) web.destroy();
    super.onDestroy();
  }

  @Override public void onBackPressed() {
    if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
  }
}
