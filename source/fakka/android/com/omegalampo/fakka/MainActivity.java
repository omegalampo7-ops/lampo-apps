package com.omegalampo.fakka;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;

public class MainActivity extends Activity implements App.Host {
    private static final int REQ_EXPORT = 21, REQ_IMPORT = 22;
    private static final int BACKUP_FORMAT = 1;
    private App app;
    private MainView view;
    private AdView banner;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window win = getWindow();
        win.setStatusBarColor(0xFF080C0E);
        win.setNavigationBarColor(0xFF080C0E);
        if (Build.VERSION.SDK_INT >= 30) {
            win.setDecorFitsSystemWindows(true);
        }
        app = new App(new PrefsStore(getSharedPreferences("fakka", MODE_PRIVATE)));
        app.host = this;

        // TEMP test hook (temp branch only, never shipped): open a screen from the launch intent.
        String want = getIntent() == null ? null : getIntent().getStringExtra("screen");
        if ("about".equals(want)) app.screen = App.ABOUT;
        else if ("keypad".equals(want)) { app.setFare(1000); app.startTrip(); app.openSeatKeypad(0); }
        try {
            app.version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            app.version = "";
        }
        view = new MainView(this, app);

        // The game area keeps the whole screen; the banner sits under it and never covers a control.
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF080C0E);
        root.addView(view, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        banner = new AdView(this);
        banner.setAdUnitId(getString(R.string.banner_unit_id));
        banner.setAdSize(AdSize.BANNER);

        setContentView(root);

        // Ads are optional: the app must open and work with no network and no Play services.
        // The banner joins the layout only after init succeeds, and nothing here may crash the app.
        root.post(() -> {
            try {
                MobileAds.initialize(this, s -> {
                    try {
                        if (banner.getParent() == null) {
                            root.addView(banner, new LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
                        }
                        banner.loadAd(new AdRequest.Builder().build());
                    } catch (Throwable t) {
                        Log.w("ads", "banner load failed", t);
                    }
                });
            } catch (Throwable t) {
                Log.w("ads", "ads init failed", t);
            }
        });
    }


    // ---- backup: one JSON file the user picks; no network, no extra permission ----
    @Override public void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception ignored) { }
    }

    @Override public void exportData() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "fakka-backup.json");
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

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (req == REQ_EXPORT) writeBackup(data.getData());
        else if (req == REQ_IMPORT) readBackup(data.getData());
    }

    private void writeBackup(Uri uri) {
        try {
            SharedPreferences sp = getSharedPreferences("fakka", MODE_PRIVATE);
            JSONObject data = new JSONObject();
            for (java.util.Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                Object v = e.getValue();
                if (v != null) data.put(e.getKey(), String.valueOf(v));
            }
            JSONObject root = new JSONObject();
            root.put("app", "fakka");
            root.put("format", BACKUP_FORMAT);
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

    /** Everything is read and checked first; nothing is written unless the whole file is valid. */
    private void readBackup(Uri uri) {
        String body;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(getContentResolver().openInputStream(uri), "UTF-8"));
            StringBuilder b = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) b.append(line);
            r.close();
            body = b.toString();
        } catch (Throwable t) {
            Log.w("backup", "read failed", t);
            Toast.makeText(this, "الملف مقروءش", Toast.LENGTH_SHORT).show();
            return;
        }
        JSONObject root;
        JSONObject data;
        String trips;
        try {
            root = new JSONObject(body);
            if (!"fakka".equals(root.optString("app"))) {
                Toast.makeText(this, "الملف مش نسخة فكة", Toast.LENGTH_LONG).show();
                return;
            }
            int fmt = root.optInt("format", -1);
            if (fmt != BACKUP_FORMAT) {
                Toast.makeText(this, "النسخة دى بصيغة " + fmt + " والتطبيق بيفهم صيغة " + BACKUP_FORMAT, Toast.LENGTH_LONG).show();
                return;
            }
            data = root.optJSONObject("data");
            if (data == null || data.length() == 0) {
                Toast.makeText(this, "الملف فاضي", Toast.LENGTH_LONG).show();
                return;
            }
            trips = data.optString("trips", "");
            if (!tripsValid(trips)) {
                Toast.makeText(this, "بيانات الرحلات فى الملف تالفة", Toast.LENGTH_LONG).show();
                return;
            }
        } catch (Throwable t) {
            Log.w("backup", "parse failed", t);
            Toast.makeText(this, "الملف مش JSON سليم", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            SharedPreferences.Editor ed = getSharedPreferences("fakka", MODE_PRIVATE).edit();
            java.util.Iterator<String> it = data.keys();
            int n = 0;
            while (it.hasNext()) { String k = it.next(); ed.putString(k, data.optString(k)); n++; }
            ed.apply();
            app.reloadAfterImport();
            Toast.makeText(this, "اتسترجع " + n + " عنصر", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Log.w("backup", "write failed", t);
            Toast.makeText(this, "الكتابة فشلت", Toast.LENGTH_SHORT).show();
        }
    }

    /** Same shape the app writes: ts:fare:pax:total rows separated by ';'. */
    private static boolean tripsValid(String raw) {
        if (raw == null || raw.isEmpty()) return true;
        for (String row : raw.split(";")) {
            String[] p = row.split(":");
            if (p.length != 4) return false;
            try {
                Long.parseLong(p[0]);
                Integer.parseInt(p[1]);
                Integer.parseInt(p[2]);
                Integer.parseInt(p[3]);
            } catch (Exception e) { return false; }
        }
        return true;
    }

    @Override
    public void onChanged() { if (view != null) view.invalidate(); }

    @Override
    public void haptic() {
        if (!app.haptics) return;
        View v = view;
        if (v != null) v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
    }

    @Override
    public void onTripSaved(int total) {
        Toast.makeText(this, "الرحلة اتحفظت: " + Money.egp(total), Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (view != null) view.invalidate();
        if (banner != null) banner.resume();
    }

    @Override
    protected void onPause() {
        if (banner != null) banner.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (banner != null) banner.destroy();
        super.onDestroy();
    }
}
