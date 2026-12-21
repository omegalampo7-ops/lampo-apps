package com.omegalampo.fakka.preview;

import com.omegalampo.fakka.App;
import com.omegalampo.fakka.Draw;
import com.omegalampo.fakka.Money;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/** Walks the real screens through a full trip and checks every number. */
public class Test {
    static int checks = 0, fails = 0;
    static App app;
    static Preview.MapStore store = new Preview.MapStore();

    static void eq(String what, Object got, Object want) {
        checks++;
        if (!String.valueOf(got).equals(String.valueOf(want))) {
            fails++;
            System.out.println("FAIL " + what + ": got " + got + " want " + want);
        }
    }

    public static void main(String[] a) {
        app = new App(store);
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public void onTripSaved(int t) {}
            public void exportData() {}
            public void importData() {}
        };
        render();
        eq("start screen", app.screen, App.HOME);
        eq("default fare", app.fare, 1000);

        tap("f1500"); eq("preset fare", app.fare, 1500);
        tap("f1000"); eq("preset back", app.fare, 1000);

        tap("start"); render();
        eq("screen trip", app.screen, App.TRIP);
        eq("passengers 0", app.passengers, 0);

        eq("four seats ready", app.seats.size(), 4);
        eq("nobody paid yet", app.passengers, 0);

        tap("seat:0"); render();
        eq("seat 1 paid -> 1 pax", app.passengers, 1);
        eq("seat 1 paid -> cash 10", app.cashIn, 1000);
        eq("three still waiting", app.unpaidCount(), 3);

        tap("seat:1"); render();
        eq("seat 2 paid -> 2 pax", app.passengers, 2);
        eq("seat 2 paid -> cash 20", app.cashIn, 2000);

        tap("seat:1"); render();
        eq("tap again clears seat 2", app.passengers, 1);
        eq("cash back to 10", app.cashIn, 1000);

        tap("addseat"); render();
        eq("a fifth seat", app.seats.size(), 5);
        tap("seat:4"); render();
        eq("fifth seat paid", app.passengers, 2);
        eq("cash 20", app.cashIn, 2000);
        eq("due 20", app.due(), 2000);

        tap("settle"); render();
        eq("screen settle", app.screen, App.SETTLE);
        eq("settle due", app.due(), 2000);
        tap("cashedit"); render();
        for (String k : new String[]{"2", "5"}) tap("kp_" + k);
        tap("kpok"); render();
        eq("cash entered", app.settleCash, 2500);

        tap("save"); render();
        eq("back home", app.screen, App.HOME);
        eq("one trip saved", app.trips.size(), 1);
        eq("trip total", app.trips.get(0).total, 2000);
        eq("today total", app.todayTotal(), 2000);

        tap("history"); render();
        eq("history screen", app.screen, App.HISTORY);
        tap("home"); render();
        eq("home again", app.screen, App.HOME);
        tap("about"); render();
        eq("about screen", app.screen, App.ABOUT);
        tap("haptics"); eq("haptics off", app.haptics, false);
        tap("haptics"); eq("haptics on", app.haptics, true);
        tap("home"); render();

        // persistence
        App again = new App(store);
        eq("trips survive restart", again.trips.size(), 1);
        eq("fare survives", again.defaultFare, 1000);

        // money edge cases
        eq("fmt 10", Money.fmt(1000), "10");
        eq("fmt 7.5", Money.fmt(750), "7.5");
        eq("fmt 12.25", Money.fmt(1225), "12.25");
        eq("parse 7.5", Money.parse("7.5"), 750);
        eq("parse arabic 7.5", Money.parse("\u0667.\u0665"), 750);
        eq("digits", App.digits("Trip 12.5"), "Trip 12.5");   // one numeral system: Latin
        eq("parse 12.25", Money.parse("12.25"), 1225);
        eq("parse junk", Money.parse(".."), -1);
        eq("breakdown 30", Money.breakdown(3000), "20 + 10");
        eq("breakdown 80", Money.breakdown(8000), "50 + 20 + 10");
        eq("breakdown 45", Money.breakdown(4500), "20 + 20 + 5");

        System.out.println(fails == 0 ? "ALL PASS " + checks + " checks" : fails + " FAILED of " + checks);
    }

    static void render() {
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        Draw.render(app, new com.omegalampo.fakka.preview.AwtP(g, 1f, Preview.DW, Preview.DH,
                "/home/sandbox/apps/fakka/assets/fonts"));
        g.dispose();
    }

    static void tap(String id) {
        App.Hot found = null;
        for (App.Hot h : app.hots) if (h.id.equals(id)) found = h;
        if (found == null) { System.out.println("MISSING HOT " + id); fails++; checks++; return; }
        app.tap((found.l + found.r) / 2f, (found.t + found.b) / 2f);
    }
}
