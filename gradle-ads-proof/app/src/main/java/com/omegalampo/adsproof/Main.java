package com.omegalampo.adsproof;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;

public class Main extends Activity {
    private static final String TAG = "ADSPROOF";
    // Google's official TEST unit ids - never a real ad unit.
    private static final String TEST_BANNER = "ca-app-pub-3940256099942544/6300978111";
    private static final String TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712";

    private final StringBuilder log = new StringBuilder();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        final TextView tv = new TextView(this);
        tv.setText("ADSPROOF starting\n");
        tv.setTextSize(11);

        WebView wv = new WebView(this);
        wv.loadUrl("file:///android_asset/index.html");

        AdView adView = new AdView(this);
        adView.setAdUnitId(TEST_BANNER);
        adView.setAdSize(AdSize.BANNER);

        root.addView(wv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(adView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 240));
        setContentView(root);

        Log.i(TAG, "SDK init start");
        tv.append("SDK init start\n");
        MobileAds.initialize(this, initializationStatus -> {
            Log.i(TAG, "SDK init done: " + initializationStatus.getAdapterStatusMap().keySet());
            tv.append("SDK init done\n");
            adView.loadAd(new AdRequest.Builder().build());
            InterstitialAd.load(this, TEST_INTERSTITIAL, new AdRequest.Builder().build(),
                new InterstitialAdLoadCallback() {
                    @Override public void onAdLoaded(InterstitialAd ad) {
                        Log.i(TAG, "INTERSTITIAL LOADED");
                        tv.append("interstitial loaded\n");
                    }
                    @Override public void onAdFailedToLoad(LoadAdError e) {
                        Log.i(TAG, "INTERSTITIAL FAILED: " + e.getCode() + " " + e.getMessage());
                        tv.append("interstitial failed: " + e.getCode() + "\n");
                    }
                });
        });
    }
}
