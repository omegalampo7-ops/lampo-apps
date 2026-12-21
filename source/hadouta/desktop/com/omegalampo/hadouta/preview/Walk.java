package com.omegalampo.hadouta.preview;

import com.omegalampo.hadouta.App;
import com.omegalampo.hadouta.Draw;
import com.omegalampo.hadouta.Store;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Walks the story graph by pressing the reader's own choice buttons and rendering each step. */
public class Walk {
    static final float DW = 1080 / 2.625f, DH = 1920 / 2.625f, SCALE = 2.625f;
    static final String FONTS = "/home/sandbox/apps/hadouta/assets/fonts";
    static App app;
    static String out;

    static class MapStore implements Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { String v = m.get(k); return v == null ? d : v; }
        public void set(String k, String v) { m.put(k, v); }
    }

    public static void main(String[] a) throws Exception {
        out = a.length > 0 ? a[0] : "/tmp/walk-hadouta";
        new File(out).mkdirs();
        app = new App(new MapStore());
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public void askText(String t, String i, App.TextCb cb) {}
            public void speak(String w, String t) {}
            public void stopSpeaking() {}
            public void pickImage(String s) {}
            public void pickAudio(String s) {}
            public void exportData() {}
            public void importData() {}
        };

        app.open(0);
        step("walk-01-before", "افتح الحكاية");
        press("choose:1", "أشعل الفانوس الأول");
        step("walk-02-after-lamp", "بعد الدوس على «أشعل الفانوس الأول»");
        press("choose:0", "أنزل الدرج");
        step("walk-03-after-stairs", "بعد «أنزل الدرج»");
        press("choose:0", "أفتح الصندوق");
        step("walk-04-ending", "بعد «أفتح الصندوق»");
        System.out.println("WALK DONE");
    }

    static void press(String id, String label) {
        System.out.println("PRESS " + id + "  (" + label + ")  scene before=" + app.sceneId);
        app.hit(id);
        System.out.println("      scene after=" + app.sceneId + "  screen=" + app.screen);
    }

    static void step(String name, String note) {
        BufferedImage img = new BufferedImage((int) (DW * SCALE), (int) (DH * SCALE), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        Draw.render(app, new AwtP(g, SCALE, DW, DH, FONTS));
        g.dispose();
        try { ImageIO.write(img, "png", new File(out, name + ".png")); }
        catch (Exception e) { throw new RuntimeException(e); }
        System.out.println("SHOT " + name + "  (" + note + ")  scene=" + app.sceneId
                + "  text=" + (app.current() == null ? "?" : app.current().text.substring(0, Math.min(40, app.current().text.length()))));
    }
}
