package com.omegalampo.fakka.preview;

import com.omegalampo.fakka.App;
import com.omegalampo.fakka.Draw;
import com.omegalampo.fakka.Store;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders each screen with the app's own painter at the emulator's real size
 * (411.4 x 731.4 dp, i.e. 1080x1920 at density 2.625) and reports every hot
 * region that falls outside the screen or overlaps another control.
 */
public class Audit {

    static final float DW = 1080 / 2.625f, DH = 1920 / 2.625f, SCALE = 2.625f;
    static final String FONTS = "/home/sandbox/apps/fakka/assets/fonts";

    static class MapStore implements Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { String v = m.get(k); return v == null ? d : v; }
        public void set(String k, String v) { m.put(k, v); }
    }

    static App app;
    static MapStore store;
    static String out;

    public static void main(String[] a) throws Exception {
        out = a.length > 0 ? a[0] : "/tmp/audit-fakka";
        new File(out).mkdirs();
        store = new MapStore();
        app = new App(store);
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public void onTripSaved(int total) {}
            public void exportData() {}
            public void importData() {}
        };

        shot("fakka-01-home");
        tap("start");
        tap("seat:0");
        tap("seat:2");
        shot("fakka-02-trip-paid-unpaid");
        tap("settle");
        shot("fakka-03-settle");
        tap("save");
        tap("history");
        shot("fakka-04-history");
        tap("home");
        tap("about");
        shot("fakka-05-about");
        // the parent's mandatory scenario: fare 7.50, rider 1 hands 20, rider 2 exact, rider 3 unpaid
        app.go(App.HOME);
        app.setFare(750);
        app.startTrip();
        renderOnly();
        app.fire("seatchg:0");
        app.openSeatKeypad(0);
        for (char c : "20".toCharArray()) app.keypadKey(String.valueOf(c));
        app.keypadOk();
        renderOnly();
        app.tapSeat(1);
        renderOnly();
        shot("fakka-06-uneven-cash");
        System.out.println("SEATS " + app.seats + " cashIn=" + app.cashIn
                + " changeTotal=" + app.changeTotal() + " paid=" + app.passengers
                + " unpaid=" + app.unpaidCount());
        // reopen the app on the same store: the trip must come back exactly as it was
        App again = new App(store);
        System.out.println("AFTER RESTART seats=" + again.seats + " screen=" + again.screen
                + " cashIn=" + again.cashIn + " change=" + again.changeTotal());
        // big numbers: fare 12.50, one rider hands 50
        app.go(App.HOME);
        app.setFare(1250);
        app.startTrip();
        renderOnly();
        app.openSeatKeypad(0);
        app.keypadKey("5"); app.keypadKey("0");
        app.keypadOk();
        app.tapSeat(1);
        renderOnly();
        shot("fakka-07-big-numbers");
        System.out.println("BIG seats=" + app.seats + " cashIn=" + app.cashIn
                + " change=" + app.changeTotal() + " net=" + (app.cashIn - app.changeTotal()));
        System.out.println("AUDIT DONE");
    }

    static void tap(String id) {
        App.Hot f = null;
        for (App.Hot h : app.hots) if (h.id.equals(id)) f = h;
        if (f == null) { System.out.println("MISSING " + id); return; }
        app.tap((f.l + f.r) / 2f, (f.t + f.b) / 2f);
        renderOnly();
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
