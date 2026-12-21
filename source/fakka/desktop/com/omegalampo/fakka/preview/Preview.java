package com.omegalampo.fakka.preview;

import com.omegalampo.fakka.App;
import com.omegalampo.fakka.Draw;
import com.omegalampo.fakka.Store;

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

    public static void main(String[] args) throws Exception {
        out = args.length > 0 ? args[0] : "/tmp/preview";
        new File(out).mkdirs();
        app = new App(new MapStore());
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public void onTripSaved(int total) {}
            public void exportData() {}
            public void importData() {}
        };
        String fonts = args.length > 1 ? args[1] : "/home/sandbox/apps/fakka/assets/fonts";

        shot("01-home");
        tap("start");
        shot("02-trip-empty");
        tap("p2000");
        shot("03-trip-change");
        tap("b2");
        tap("p5000");
        tap("exact");
        shot("04-trip-many");
        tap("settle");
        shot("05-settle");
        tap("cashedit");
        shot("06-keypad");
        for (String k : new String[]{"1", "0", "0"}) tap("kp_" + k);
        tap("kpok");
        shot("07-settle-diff");
        tap("save");
        tap("history");
        shot("08-history");
        tap("home");
        tap("about");
        shot("09-about");
        System.out.println("done");
    }

    static void tap(String id) {
        App.Hot found = null;
        for (App.Hot h : app.hots) if (h.id.equals(id)) found = h;
        if (found == null) {
            System.out.println("MISSING HOT: " + id);
            return;
        }
        app.tap((found.l + found.r) / 2f, (found.t + found.b) / 2f);
        render();   // the real app invalidates and redraws after every tap
    }

    static void render() {
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        Draw.render(app, new AwtP(g, 1f, DW, DH, System.getProperty("fonts",
                "/home/sandbox/apps/fakka/assets/fonts")));
        g.dispose();
    }

    static void shot(String name) {
        BufferedImage img = new BufferedImage((int) (DW * SCALE), (int) (DH * SCALE),
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        AwtP p = new AwtP(g, SCALE, DW, DH, System.getProperty("fonts", "/home/sandbox/apps/fakka/assets/fonts"));
        Draw.render(app, p);
        g.dispose();
        try {
            ImageIO.write(img, "png", new File(out, name + ".png"));
        } catch (Exception e) { throw new RuntimeException(e); }
    }
}
