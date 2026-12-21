package com.omegalampo.makhrag.preview;

import com.omegalampo.makhrag.App;
import com.omegalampo.makhrag.Draw;
import com.omegalampo.makhrag.Store;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Renders makhrag's screens with its own painter at 1080x1920 (411.4 x 731.4 dp) and audits hot regions. */
public class Audit {

    static final float DW = 1080 / 2.625f, DH = 1920 / 2.625f, SCALE = 2.625f;
    static final String FONTS = "/home/sandbox/apps/makhrag/assets/fonts";

    static class MapStore implements Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { String v = m.get(k); return v == null ? d : v; }
        public void set(String k, String v) { m.put(k, v); }
    }

    static App app;
    static String out;

    public static void main(String[] a) throws Exception {
        out = a.length > 0 ? a[0] : "/tmp/audit-makhrag";
        new File(out).mkdirs();
        app = new App(new MapStore());
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public long now() { return 1766000000000L; }
            public void scheduleAlarm(App.Call c) {}
            public void cancelAlarm(long id) {}
            public void ringNow(String name) {}
            public void askNotificationPermission() {}
            public void openNotificationSettings() {}
            public void stopRing() {}
            public void startRing() {}
            public void setMuted(boolean on) {}
            public void setSpeaker(boolean on) {}
            public java.util.List<String[]> systemRingtones() {
                java.util.List<String[]> l = new ArrayList<>();
                l.add(new String[]{"نغمة الهاتف", ""});
                l.add(new String[]{"Ring 1", "content://x/1"});
                return l;
            }
            public void pickAudioFile() {}
            public void keepAwake(boolean on) {}
            public void askName() {}
            public void askTime() {}
            public boolean notificationsEnabled() { return true; }
        };

        shot("makhrag-01-home");
        app.screen = App.NEW;
        renderOnly();
        shot("makhrag-02-new");
        app.incomingName = "ماما";
        app.loadRingtones();
        app.screen = App.INCOMING;
        renderOnly();
        shot("makhrag-03-incoming");
        app.screen = App.INCALL;
        renderOnly();
        shot("makhrag-04-incall");
        app.screen = App.ABOUT;
        renderOnly();
        app.screen = App.INCALL;
        app.panel = 1;
        app.dialBuf = "0100";
        System.out.println("DIAL=[" + app.dialBuf + "] len=" + app.dialBuf.length());
        renderOnly();
        shot("makhrag-06-keypad");
        app.panel = 2;
        renderOnly();
        shot("makhrag-07-more");
        app.panel = 0;
        app.screen = App.RING;
        renderOnly();
        shot("makhrag-08-ringtone");
        shot("makhrag-05-about");
        System.out.println("AUDIT DONE");
    }

    static void renderOnly() {
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        Draw.render(app, new AwtP(g, 1f, DW, DH, FONTS));
        g.dispose();
    }

    static void shot(String name) {
        BufferedImage img = new BufferedImage((int) (DW * SCALE), (int) (DH * SCALE),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        AwtP p = new AwtP(g, SCALE, DW, DH, FONTS);
        Draw.render(app, p);
        g.dispose();
        try { ImageIO.write(img, "png", new File(out, name + ".png")); }
        catch (Exception e) { throw new RuntimeException(e); }

        List<App.Hot> hs = new ArrayList<>(app.hots);
        System.out.println("== " + name + "  (" + hs.size() + " controls)");
        for (App.Hot h : hs) {
            String bad = "";
            if (h.l < 0 || h.t < 0 || h.r > DW || h.b > DH) bad += " OUTSIDE";
            for (App.Hot o : hs) {
                if (o == h || o.id.equals(h.id)) continue;
                if (h.l < o.r && o.l < h.r && h.t < o.b && o.t < h.b) bad += " OVERLAPS:" + o.id;
            }
            System.out.printf("  %-14s x %6.1f..%6.1f  y %6.1f..%6.1f  %s%n",
                    h.id, h.l, h.r, h.t, h.b, bad.isEmpty() ? "ok" : bad.trim());
        }
    }
}
