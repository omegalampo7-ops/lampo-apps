package com.omegalampo.hadouta.preview;

import com.omegalampo.hadouta.App;
import com.omegalampo.hadouta.Draw;
import com.omegalampo.hadouta.Store;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Renders hadouta's screens with its own painter at 1080x1920 (411.4 x 731.4 dp) and audits hot regions. */
public class Audit {

    static final float DW = 1080 / 2.625f, DH = 1920 / 2.625f, SCALE = 2.625f;
    static final String FONTS = "/home/sandbox/apps/hadouta/assets/fonts";

    static class MapStore implements Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { String v = m.get(k); return v == null ? d : v; }
        public void set(String k, String v) { m.put(k, v); }
    }

    static App app;
    static String out;

    public static void main(String[] a) throws Exception {
        out = a.length > 0 ? a[0] : "/tmp/audit-hadouta";
        new File(out).mkdirs();
        app = new App(new MapStore());
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public void askText(String title, String initial, App.TextCb cb) {}
            public void speak(String who, String text) {}
            public void stopSpeaking() {}
            public void pickImage(String sceneId) {}
            public void pickAudio(String sceneId) {}
            public void exportData() {}
            public void importData() {}
        };

        shot("hadouta-01-library");
        app.open(0);
        renderOnly();
        shot("hadouta-02-reader");
        app.back();
        renderOnly();
        app.hit("edit0");
        renderOnly();
        shot("hadouta-03-editor");
        app.hit("scene:" + app.editing.start);
        renderOnly();
        shot("hadouta-04-scene");
        app.pendingChoiceLabel = "افتح الباب";
        app.screen = App.PICK;
        renderOnly();
        shot("hadouta-05-pick");
        app.screen = App.ABOUT;
        renderOnly();
        shot("hadouta-06-about");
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

        List<Object[]> hs = new ArrayList<>(app.hots());
        System.out.println("== " + name + "  (" + hs.size() + " controls)");
        for (Object[] h : hs) {
            String id = (String) h[0];
            float l = (Float) h[1], t = (Float) h[2], r = (Float) h[3], b = (Float) h[4];
            String bad = "";
            if (l < 0 || t < 0 || r > DW || b > DH) bad += " OUTSIDE";
            for (Object[] o : hs) {
                if (o == h || ((String) o[0]).equals(id)) continue;
                float ol = (Float) o[1], ot = (Float) o[2], or = (Float) o[3], ob = (Float) o[4];
                if (l < or && ol < r && t < ob && ot < b) bad += " OVERLAPS:" + o[0];
            }
            System.out.printf("  %-14s x %6.1f..%6.1f  y %6.1f..%6.1f  %s%n",
                    id, l, r, t, b, bad.isEmpty() ? "ok" : bad.trim());
        }
    }
}
