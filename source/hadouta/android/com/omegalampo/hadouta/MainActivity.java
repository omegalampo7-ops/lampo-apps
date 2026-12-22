package com.omegalampo.hadouta;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.BufferedReader;
import java.util.Locale;

public class MainActivity extends Activity implements App.Host {
    private static final int REQ_IMAGE = 11, REQ_AUDIO = 12, REQ_EXPORT = 13, REQ_IMPORT = 14;

    private App app;
    private MainView view;
    private AdView banner;
    private TextToSpeech tts;
    private boolean ttsReady;
    private String pendingScene;
    private boolean pickingImage;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window win = getWindow();
        win.setStatusBarColor(0xFF0B0A14);
        win.setNavigationBarColor(0xFF0B0A14);
        if (Build.VERSION.SDK_INT >= 30) win.setDecorFitsSystemWindows(true);
        app = new App(new PrefsStore(getSharedPreferences("hadouta", MODE_PRIVATE)));
        app.host = this;

        // TEMP test hook (temp branch only, never shipped): open a screen from the launch intent.
        String want = getIntent() == null ? null : getIntent().getStringExtra("screen");
        if ("about".equals(want)) app.screen = App.ABOUT;
        else if ("reader".equals(want)) app.open(0);
        try {
            app.version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            app.version = "";
        }
        view = new MainView(this, app);

        // Banner under the app area, hidden while reading a tale so the story keeps the screen.
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B0A14);
        root.addView(view, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        banner = new AdView(this);
        banner.setAdUnitId(getString(R.string.banner_unit_id));
        banner.setAdSize(AdSize.BANNER);
        setContentView(root);
        // The canvas must not draw under the navigation bar: pad the root by the real system
        // insets, so the footer sits above it and the measured height matches what the user sees.
        final int basePadBottom = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        android.view.WindowInsets.Type.navigationBars() | android.view.WindowInsets.Type.systemBars());
                bottom = bars.bottom;
            } else {
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), basePadBottom + bottom);
            return insets;
        });
        // Ads are optional: the app must open and work with no network and no Play services.
        // The banner joins the layout only after init succeeds, and nothing here may crash the app.
        root.post(() -> {
            try {
                MobileAds.initialize(this, st -> {
                    try {
                        if (banner.getParent() == null) {
                            root.addView(banner, new LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                        }
                        syncBanner();
                        banner.loadAd(new AdRequest.Builder().build());
                    } catch (Throwable t) {
                        Log.w("ads", "banner load failed", t);
                    }
                });
            } catch (Throwable t) {
                Log.w("ads", "ads init failed", t);
            }
        });
        syncBanner();
        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) {
                Locale ar = new Locale("ar");
                int r = tts.setLanguage(ar);
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    ttsReady = false;
                }
            }
        });
    }

    @Override public void onChanged() { if (view != null) view.invalidate(); syncBanner(); }

    /** No ad while a tale is being read. */
    private void syncBanner() {
        if (banner == null || app == null) return;
        banner.setVisibility(app.screen == App.READ ? View.GONE : View.VISIBLE);
    }

    @Override public void haptic() {
        if (!app.haptics) return;
        View v = view;
        if (v != null) v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
    }

    @Override public void askText(String title, String initial, App.TextCb cb) {
        askTextRequired(title, initial, null, cb);
    }

    /**
     * The one text dialog. With a hint, an empty answer is refused instead of being swallowed:
     * the dialog stays open and the hint shows in red under the field, so «تم» on an empty box
     * never looks like the app ignored the tap.
     */
    @Override public void askTextRequired(String title, String initial, String hint, App.TextCb cb) {
        runOnUiThread(() -> {
            EditText e = new EditText(this);
            e.setText(initial == null ? "" : initial);
            e.setSelection(e.getText().length());
            e.setGravity(Gravity.RIGHT);
            e.setTextDirection(View.TEXT_DIRECTION_RTL);
            e.setMinLines(2);

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.addView(e, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            TextView err = new TextView(this);
            err.setText(hint == null ? "" : hint);
            err.setTextColor(0xFFD32F2F);
            err.setTextSize(13f);
            err.setGravity(Gravity.RIGHT);
            err.setTextDirection(View.TEXT_DIRECTION_RTL);
            err.setVisibility(View.GONE);
            LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            int side = Math.round(16 * getResources().getDisplayMetrics().density);
            errLp.setMargins(side, Math.round(4 * getResources().getDisplayMetrics().density), side, 0);
            box.addView(err, errLp);

            AlertDialog d = new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setView(box)
                    .setPositiveButton("تم", null)
                    .setNegativeButton("إلغاء", (dl, w) -> cb.on(null))
                    .create();
            d.setOnShowListener(ignored -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String text = e.getText().toString();
                if (hint != null && text.trim().isEmpty()) {
                    err.setVisibility(View.VISIBLE);
                    return;
                }
                d.dismiss();
                cb.on(text);
            }));
            d.show();
        });
    }

    @Override public void pickImage(String sceneId) {
        pendingScene = sceneId;
        pickingImage = true;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        startActivityForResult(i, REQ_IMAGE);
    }

    @Override public void pickAudio(String sceneId) {
        pendingScene = sceneId;
        pickingImage = false;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("audio/*");
        startActivityForResult(i, REQ_AUDIO);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_EXPORT) { if (res == RESULT_OK && data != null && data.getData() != null) writeBackup(data.getData()); return; }
        if (req == REQ_IMPORT) { if (res == RESULT_OK && data != null && data.getData() != null) readBackup(data.getData()); return; }
        if (req != REQ_IMAGE && req != REQ_AUDIO) return;
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            String name = (pickingImage ? "img_" : "snd_") + System.currentTimeMillis()
                    + (pickingImage ? ".img" : ".snd");
            File out = new File(getFilesDir(), name);
            InputStream in = getContentResolver().openInputStream(uri);
            FileOutputStream os = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            in.close();
            os.close();
            if (pickingImage) app.onImagePicked(pendingScene, out.getAbsolutePath());
            else app.onAudioPicked(pendingScene, out.getAbsolutePath());
        } catch (Exception ignored) { }
    }


    // ---- backup: one JSON file the user picks, no network, no extra permission ----
    @Override public void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception ignored) { }
    }

    @Override public void exportData() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "hadouta-backup.json");
        try { startActivityForResult(i, REQ_EXPORT); }
        catch (Throwable t) { Log.w("backup", "export picker failed", t); }
    }

    @Override public void importData() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try { startActivityForResult(i, REQ_IMPORT); }
        catch (Throwable t) { Log.w("backup", "import picker failed", t); }
    }

    private void writeBackup(Uri uri) {
        try {
            SharedPreferences sp = getSharedPreferences("hadouta", MODE_PRIVATE);
            JSONObject data = new JSONObject();
            for (java.util.Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                Object v = e.getValue();
                if (v != null) data.put(e.getKey(), String.valueOf(v));
            }
            JSONObject root = new JSONObject();
            root.put("app", "hadouta");
            root.put("format", 1);
            root.put("data", data);
            OutputStreamWriter w = new OutputStreamWriter(getContentResolver().openOutputStream(uri), "UTF-8");
            w.write(root.toString());
            w.close();
            Toast.makeText(this, "اتحفظت النسخة", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Log.w("backup", "export failed", t);
            Toast.makeText(this, "النسخة ماحفظتش", Toast.LENGTH_SHORT).show();
        }
    }

    private void readBackup(Uri uri) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(getContentResolver().openInputStream(uri), "UTF-8"));
            StringBuilder b = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) b.append(line);
            r.close();
            JSONObject root = new JSONObject(b.toString());
            if (!"hadouta".equals(root.optString("app"))) {
                Toast.makeText(this, "الملف مش نسخة حدوتة", Toast.LENGTH_LONG).show();
                return;
            }
            JSONObject data = root.optJSONObject("data");
            if (data == null) { Toast.makeText(this, "الملف فاضي", Toast.LENGTH_LONG).show(); return; }
            SharedPreferences.Editor ed = getSharedPreferences("hadouta", MODE_PRIVATE).edit();
            java.util.Iterator<String> it = data.keys();
            int n = 0;
            while (it.hasNext()) { String k = it.next(); ed.putString(k, data.optString(k)); n++; }
            ed.apply();
            app.reloadAfterImport();
            Toast.makeText(this, "اتسترجع " + n + " عنصر", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Log.w("backup", "import failed", t);
            Toast.makeText(this, "الملف مقروءش", Toast.LENGTH_SHORT).show();
        }
    }

    @Override public void speak(String character, String text) {
        if (!ttsReady || text == null || text.trim().isEmpty()) return;
        String say = character == null || character.trim().isEmpty()
                ? text : character.trim() + " بيقول: " + text;
        tts.speak(say, TextToSpeech.QUEUE_FLUSH, null, "hadouta");
    }

    @Override public void stopSpeaking() { if (tts != null) tts.stop(); }

    @Override protected void onResume() { super.onResume(); if (view != null) view.invalidate(); }

    @Override protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}
