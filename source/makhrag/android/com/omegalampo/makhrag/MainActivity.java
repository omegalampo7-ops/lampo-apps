package com.omegalampo.makhrag;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.MobileAds;

import java.util.Calendar;

public class MainActivity extends Activity implements App.Host {

    /** The running activity, so the alarm receiver can hand a ring straight to it. */
    public static MainActivity live;
    private static final int REQ_NOTIF = 91;
    private static final int REQ_AUDIO = 92;

    private App app;
    private MainView view;
    private AdView banner;
    private Ringtone ringtone;
    private Vibrator vibrator;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window win = getWindow();
        win.setStatusBarColor(0xFF06080F);
        win.setNavigationBarColor(0xFF06080F);
        if (Build.VERSION.SDK_INT >= 27) {
            win.setNavigationBarDividerColor(0xFF06080F);
        }
        app = new App(new PrefsStore(getSharedPreferences("makhrag", MODE_PRIVATE)));
        app.host = this;
        try {
            app.version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            app.version = "";
        }
        app.loadRingtones();

        // TEMP test hook (temp branch only, never shipped): open a screen or fire a ring from the launch intent.
        String want = getIntent() == null ? null : getIntent().getStringExtra("screen");
        if ("about".equals(want)) app.screen = App.ABOUT;
        else if ("incall".equals(want)) { app.screen = App.INCALL; app.panel = 0; }
        else if ("keypad".equals(want)) { app.screen = App.INCALL; app.panel = 1; }
        else if ("ring".equals(want)) app.scheduleNew("ماما", System.currentTimeMillis() + 5000);
        view = new MainView(this, app);

        // The banner sits under the app area and is hidden on the fake-call screens:
        // an ad inside a call screen would be a mis-click trap and would break the illusion.
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF06080F);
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
                MobileAds.initialize(this, s2 -> {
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
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String name = intent.getStringExtra(RingReceiver.EXTRA_NAME);
        if (name != null) {
            intent.removeExtra(RingReceiver.EXTRA_NAME);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(11);
            app.startIncoming(name);
        }
    }

    /** Called by RingReceiver when the alarm fires while the app is on screen. */
    public void ringFromAlarm(String name) {
        runOnUiThread(() -> app.startIncoming(name));
    }

    @Override
    protected void onResume() {
        super.onResume();
        live = this;
        app.notificationsOk = notificationsEnabled();
        app.exactOk = canExact();
        if (Build.VERSION.SDK_INT >= 34
                && !getSharedPreferences("makhrag", MODE_PRIVATE).getBoolean("fsPrompted", false)) {
            app.showFullScreenPrompt = true;
        }
        app.tick();
        if (view != null) view.invalidate();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (live == this) live = null;
    }

    @Override
    protected void onDestroy() {
        stopRing();
        super.onDestroy();
    }

    // ---- App.Host ----
    @Override
    public void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception ignored) { }
    }

    @Override
    public void onChanged() { if (view != null) view.invalidate(); syncBanner(); }

    /** Ads never show on the incoming-call or in-call screens. */
    private void syncBanner() {
        if (banner == null || app == null) return;
        boolean call = app.screen == App.INCOMING || app.screen == App.INCALL;
        banner.setVisibility(call ? View.GONE : View.VISIBLE);
    }

    @Override
    public void haptic() {
        if (view != null) view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
    }

    @Override
    public long now() { return System.currentTimeMillis(); }

    @Override
    public void scheduleAlarm(App.Call c) {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        app.exactOk = canExact();
        PendingIntent pi = ringIntent(c.id, c.name);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(c.at, showIntent(c.name)), pi);
        } catch (Exception e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.at, pi);
        }
        if (!notificationsEnabled()) {
            Toast.makeText(this, "الإشعارات مقفولة، افتح التطبيق في وقت المكالمة",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void cancelAlarm(long id) {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(ringIntent(id, ""));
    }

    private PendingIntent ringIntent(long id, String name) {
        Intent i = new Intent(this, RingReceiver.class);
        i.putExtra(RingReceiver.EXTRA_NAME, name);
        return PendingIntent.getBroadcast(this, (int) (id % 100000), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private PendingIntent showIntent(String name) {
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra(RingReceiver.EXTRA_NAME, name);
        return PendingIntent.getActivity(this, 3, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void ringNow(String name) { app.startIncoming(name); }

    @Override
    public void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIF);
        } else {
            openNotificationSettings();
        }
    }

    @Override
    public void openNotificationSettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "افتح إعدادات التطبيق وقفّل/شغّل الإشعارات", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void keepAwake(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    public void askName() {
        EditText et = new EditText(this);
        et.setHint("اسم اللي هيتصل");
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setText(app.newName);
        new AlertDialog.Builder(this)
                .setTitle("مين اللي هيتصل؟")
                .setView(et)
                .setPositiveButton("تمام", (d, w) -> app.setNewName(et.getText().toString()))
                .setNegativeButton("إلغاء", null)
                .show();
    }

    @Override
    public void askTime() {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(app.newAt > 0 ? app.newAt : System.currentTimeMillis() + 5 * 60000L);
        new TimePickerDialog(this, (tp, h, m) -> {
            Calendar t = Calendar.getInstance();
            t.set(Calendar.HOUR_OF_DAY, h);
            t.set(Calendar.MINUTE, m);
            t.set(Calendar.SECOND, 0);
            if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_MONTH, 1);
            app.setNewAt(t.getTimeInMillis());
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show();
    }

    @Override
    public boolean notificationsEnabled() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    @Override
    public void startRing() {
        if (app.sound && ringtone == null) {
            Uri u = app.ringUri == null || app.ringUri.isEmpty()
                    ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    : Uri.parse(app.ringUri);
            ringtone = RingtoneManager.getRingtone(this, u);
            if (ringtone != null) ringtone.play();
        }
        if (app.vibrate && vibrator != null && vibrator.hasVibrator()) {
            long[] pattern = {0, 600, 500, 600, 500, 600};
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
            } else {
                vibrator.vibrate(pattern, 0);
            }
        }
    }

    @Override
    public void stopRing() {
        if (ringtone != null) { try { ringtone.stop(); } catch (Exception ignored) {} ringtone = null; }
        if (vibrator != null) vibrator.cancel();
        // the call is over and the user is back on their own screen: the ad goes here, never during the ring
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ_NOTIF) {
            app.notificationsOk = notificationsEnabled();
            app.changed();
            if (!app.notificationsOk) {
                Toast.makeText(this, "من غير الإشعارات المكالمة هتظهر لما تفتح التطبيق بس",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void setMuted(boolean on) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am != null) { try { am.setMicrophoneMute(on); } catch (Exception ignored) {} }
    }

    @Override
    public void setSpeaker(boolean on) {
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return;
        try {
            am.setSpeakerphoneOn(on);
            if (on) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0);
        } catch (Exception ignored) {}
    }

    @Override
    public java.util.List<String[]> systemRingtones() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        out.add(new String[]{"نغمة الهاتف", ""});
        try {
            RingtoneManager rm = new RingtoneManager(this);
            rm.setType(RingtoneManager.TYPE_RINGTONE);
            Cursor c = rm.getCursor();
            int n = 0;
            while (c != null && c.moveToNext() && n < 12) {
                String title = c.getString(RingtoneManager.TITLE_COLUMN_INDEX);
                Uri u = rm.getRingtoneUri(c.getPosition());
                if (u != null && title != null) { out.add(new String[]{title, u.toString()}); n++; }
            }
            if (c != null) c.close();
        } catch (Exception ignored) {}
        return out;
    }

    @Override
    public void pickAudioFile() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("audio/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(Intent.createChooser(i, "اختار نغمة"), REQ_AUDIO);
        } catch (Exception e) {
            Toast.makeText(this, "مفيش تطبيق على الجهاز يفتح الملفات", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_AUDIO && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            String title = "ملف من الجهاز";
            try {
                Cursor c = getContentResolver().query(u, null, null, null, null);
                if (c != null) {
                    int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (c.moveToFirst() && idx >= 0) title = c.getString(idx);
                    c.close();
                }
            } catch (Exception ignored) {}
            app.setRingtone(title, u.toString());
        }
    }

    @Override
    public boolean canExact() {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    @Override
    public void askExact() {
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            i.setData(Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception ignored) {}
    }

    @Override
    public void dismissFullScreen() {
        getSharedPreferences("makhrag", MODE_PRIVATE).edit().putBoolean("fsPrompted", true).apply();
    }

    /** Android 14+ needs this switch on before a full-screen call can take over the lock screen. */
    public void askFullScreen() {
        dismissFullScreen();
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception ignored) {}
        }
    }


    /** System back steps inside the app first; only the home screen leaves it. */
    @Override
    public void onBackPressed() {
        if (app != null && app.screen != App.HOME) {
            app.go(App.HOME);
            return;
        }
        super.onBackPressed();
    }
}
