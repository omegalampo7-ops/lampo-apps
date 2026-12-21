package com.omegalampo.makhrag;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

/** Fires at the scheduled time: posts the call notification, and hands the ring
 *  to the running app when it is already on screen. */
public class RingReceiver extends BroadcastReceiver {

    public static final String CHANNEL = "call_full";
    public static final String EXTRA_NAME = "ring_name";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String name = intent.getStringExtra(EXTRA_NAME);
        if (name == null || name.isEmpty()) name = "مكالمة";

        if (MainActivity.live != null) {
            MainActivity.live.ringFromAlarm(name);
        }
        notifyCall(ctx, name);
    }

    public static void notifyCall(Context ctx, String name) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "المكالمة الواردة",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("شاشة المكالمة الواردة");
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 400, 300, 400, 300, 400});
            ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                    new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            ch.setShowBadge(true);
            nm.createNotificationChannel(ch);
        }
        if (!nm.areNotificationsEnabled()) return;

        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra(EXTRA_NAME, name);
        PendingIntent pi = PendingIntent.getActivity(ctx, 7, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, CHANNEL)
                : new Notification.Builder(ctx);
        b.setContentTitle(name)
                .setContentText("مكالمة واردة")
                .setSmallIcon(android.R.drawable.sym_call_incoming)
                .setPriority(Notification.PRIORITY_MAX)
                .setCategory(Notification.CATEGORY_CALL)
                .setAutoCancel(false)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .setOngoing(true);
        if (Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(90_000L);
        nm.notify(11, b.build());
    }
}
