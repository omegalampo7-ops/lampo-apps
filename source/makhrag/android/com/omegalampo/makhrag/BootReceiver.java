package com.omegalampo.makhrag;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Android throws away every pending alarm when the phone restarts, so a call the user
 *  scheduled for tomorrow would simply never ring. On boot this reads the calls the app
 *  stored and sets their alarms again. A call that was due more than an hour ago is
 *  dropped: the app only rings a call inside that window, so it can never fire. */
public class BootReceiver extends BroadcastReceiver {

    private static final String PREFS = "makhrag";
    private static final long STALE = 60L * 60L * 1000L;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !"android.intent.action.QUICKBOOT_POWERON".equals(action)) return;

        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString("calls", "");
        android.util.Log.i("MakhragBoot", "onReceive calls=" + raw);
        if (raw == null || raw.isEmpty()) return;

        long now = System.currentTimeMillis();
        StringBuilder keep = new StringBuilder();
        for (String row : raw.split(";;")) {
            String[] p = row.split("\\|", 3);
            if (p.length != 3) continue;
            long id, at;
            try {
                id = Long.parseLong(p[0]);
                at = Long.parseLong(p[1]);
            } catch (Exception e) {
                continue;
            }
            if (at <= now - STALE) continue;
            if (keep.length() > 0) keep.append(";;");
            keep.append(id).append('|').append(at).append('|').append(p[2]);
            if (at > now) schedule(ctx, id, at, p[2]);
        }
        sp.edit().putString("calls", keep.toString()).apply();
    }

    private void schedule(Context ctx, long id, long at, String name) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(ctx, (int) (id % 100000), ringIntent(ctx, name),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent show = new Intent(ctx, MainActivity.class);
        show.putExtra(RingReceiver.EXTRA_NAME, name);
        show.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent si = PendingIntent.getActivity(ctx, 3, show,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, si), pi);
        } catch (Exception e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private Intent ringIntent(Context ctx, String name) {
        Intent i = new Intent(ctx, RingReceiver.class);
        i.putExtra(RingReceiver.EXTRA_NAME, name);
        return i;
    }
}
