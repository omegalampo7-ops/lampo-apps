package com.omegalampo.hadouta.preview;

import com.omegalampo.hadouta.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/** Reads the OTHER branch from the start and walks it to an ending, rendering every screen. */
public class Branch {
    static final float DW = 1080 / 2.625f, DH = 1920 / 2.625f, SCALE = 2.625f;
    static final String FONTS = "/home/sandbox/apps/hadouta/assets/fonts";
    static App app; static String out;

    static class MapStore implements Store {
        final Map<String,String> m = new HashMap<>();
        public String get(String k,String d){String v=m.get(k);return v==null?d:v;}
        public void set(String k,String v){m.put(k,v);}
    }

    public static void main(String[] a) throws Exception {
        out = a.length > 0 ? a[0] : "/tmp/branch-hadouta";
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
        shot("branchB-01-start");
        int n = 2;
        for (int guard = 0; guard < 12; guard++) {
            if (app.screen == App.END) break;
            Tale.Scene s = app.current();
            if (s == null || s.choices.isEmpty()) break;
            String label = s.choices.get(0);
            System.out.println("press choose:0  label=" + label + "  scene before=" + app.sceneId);
            app.hit("choose:0");
            System.out.println("   -> scene=" + app.sceneId + " screen=" + app.screen);
            shot(String.format("branchB-%02d", n++));
        }
        System.out.println("END screen=" + app.screen + " scene=" + app.sceneId + " path=" + app.path);
        System.out.println("BRANCH DONE");
    }

    static void shot(String name) {
        BufferedImage img = new BufferedImage((int)(DW*SCALE), (int)(DH*SCALE), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        Draw.render(app, new AwtP(g, SCALE, DW, DH, FONTS));
        g.dispose();
        try { ImageIO.write(img, "png", new File(out, name + ".png")); }
        catch (Exception e) { throw new RuntimeException(e); }
        Tale.Scene c = app.current();
        String txt = c == null ? "?" : c.text;
        if (txt.length() > 30) txt = txt.substring(0, 30);
        System.out.println("SHOT " + name + " scene=" + app.sceneId + " screen=" + app.screen + " text=" + txt);
    }
}
