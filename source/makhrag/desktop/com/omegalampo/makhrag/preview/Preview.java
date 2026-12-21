package com.omegalampo.makhrag.preview;

import com.omegalampo.makhrag.App;
import com.omegalampo.makhrag.Draw;
import com.omegalampo.makhrag.Store;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Renders the real app screens to PNG on the desktop so the layout can be inspected. */
public class Preview {

    static final int DW = 360, DH = 780;
    static final float SCALE = 2f;

    static class MapStore implements Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { String v = m.get(k); return v == null ? d : v; }
        public void set(String k, String v) { m.put(k, v); }
    }

    static App app;
    static String out;
    static long clock = 1766000000000L;

    public static void main(String[] args) throws Exception {
        out = args.length > 0 ? args[0] : "/tmp/mkpreview";
        new File(out).mkdirs();
        app = new App(new MapStore());
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public long now() { return clock; }
            public void scheduleAlarm(App.Call c) {}
            public void cancelAlarm(long id) {}
            public void ringNow(String name) { app.startIncoming(name); }
            public void askNotificationPermission() {}
            public void openNotificationSettings() {}
            public void keepAwake(boolean on) {}
            public void askName() { app.setNewName("كابتن"); }
            public void askTime() { app.setNewAt(clock + 42 * 60000L); }
            public boolean notificationsEnabled() { return true; }
            public void startRing() {}
            public void stopRing() {}
            public void setMuted(boolean on) {}
            public void setSpeaker(boolean on) {}
            public java.util.List<String[]> systemRingtones() { return new java.util.ArrayList<>(); }
            public void pickAudioFile() {}

        };
        String fonts = args.length > 1 ? args[1] : "/home/sandbox/apps/makhrag/assets/fonts";

        shot("01-home-empty", fonts);
        tap("new");
        shot("02-new", fonts);
        tap("delay5");
        tap("confirm");
        shot("03-waiting", fonts);
        clock += 3 * 60000L;
        shot("04-waiting-later", fonts);
        clock += 3 * 60000L;
        app.tick();
        shot("05-incoming", fonts);
        tap("answer");
        clock += 47_000L;
        shot("06-incall", fonts);
        tap("mute");
        shot("07-incall-muted", fonts);
        tap("hangup");
        shot("08-after-answered", fonts);
        tap("done");
        shot("09-home-scheduled", fonts);
        tap("about");
        shot("10-about", fonts);
        tap("back");
        tap("settings");
        shot("11-settings", fonts);
        app.notificationsOk = false;
        shot("12-settings-nonotif", fonts);
        tap("back");
        tap("preview");
        shot("13-incoming-preview", fonts);
        tap("decline");
        shot("14-after-declined", fonts);
        System.out.println("preview written to " + out);
    }

    static void tap(String id) {
        Draw.render(app, new com.omegalampo.makhrag.preview.Test.NullP());
        for (App.Hot h : new java.util.ArrayList<>(app.hots)) {
            if (h.id.equals(id)) {
                app.tap((h.l + h.r) / 2f, (h.t + h.b) / 2f);
                return;
            }
        }
        System.out.println("!! no hot zone " + id);
    }

    static void shot(String name, String fonts) throws Exception {
        BufferedImage img = new BufferedImage((int) (DW * SCALE), (int) (DH * SCALE),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        AwtP p = new AwtP(g, SCALE, DW, DH, fonts);
        Draw.render(app, p);
        g.dispose();
        ImageIO.write(img, "png", new File(out, name + ".png"));
    }
}
