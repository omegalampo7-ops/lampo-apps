package com.omegalampo.fakka.preview;

import com.omegalampo.fakka.App;

import java.util.HashMap;
import java.util.Map;

/**
 * The exact trip Omega described, checked end to end:
 * fare 7.50, rider 1 hands 20 (change 12.50), rider 2 pays the fare, rider 3 has not paid,
 * then the app is closed and reopened and the trip must come back unchanged.
 */
public class Scenario {

    static int pass = 0, fail = 0;

    static class MapStore implements com.omegalampo.fakka.Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { String v = m.get(k); return v == null ? d : v; }
        public void set(String k, String v) { m.put(k, v); }
    }

    static void eq(String what, Object got, Object want) {
        if (String.valueOf(got).equals(String.valueOf(want))) { pass++; System.out.println("  ok   " + what); }
        else { fail++; System.out.println("  FAIL " + what + "  got=" + got + " want=" + want); }
    }

    public static void main(String[] a) {
        MapStore store = new MapStore();
        App app = new App(store);
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public void onTripSaved(int total) {}
            public void exportData() {}
            public void importData() {}
        };

        System.out.println("-- fare 7.50, rider 1 hands 20");
        app.go(App.HOME);
        app.setFare(750);
        app.startTrip();
        eq("four riders on a new trip", app.seats.size(), 4);

        app.openSeatKeypad(0);
        app.keypadKey("2");
        app.keypadKey("0");
        app.keypadOk();
        eq("rider 1 recorded 20", app.seats.get(0), 2000);
        eq("rider 1 change is 12.50", app.changeOnSeat(0), 1250);

        app.tapSeat(1);
        eq("rider 2 paid the fare exactly", app.seats.get(1), 750);
        eq("rider 2 owes no change", app.changeOnSeat(1), 0);

        eq("riders who paid", app.passengers, 2);
        eq("riders still owing", app.unpaidCount(), 2);
        eq("cash in hand", app.cashIn, 2750);
        eq("change to hand back", app.changeTotal(), 1250);
        eq("net collected", app.cashIn - app.changeTotal(), 1500);

        System.out.println("-- one tap is still the common case");
        app.tapSeat(2);
        eq("rider 3 marked paid at the fare", app.seats.get(2), 750);
        app.tapSeat(2);
        eq("tapping again clears him", app.seats.get(2), 0);

        System.out.println("-- close the app and open it again");
        App again = new App(store);
        eq("still on the trip screen", again.screen, App.TRIP);
        eq("rider amounts survived", again.seats.toString(), "[2000, 750, 0, 0]");
        eq("fare survived", again.fare, 750);
        eq("cash in hand survived", again.cashIn, 2750);
        eq("change survived", again.changeTotal(), 1250);
        eq("riders who paid survived", again.passengers, 2);

        System.out.println("-- saving the trip closes it");
        again.saveTrip();
        App third = new App(store);
        eq("nothing reopens after saving", third.screen, App.HOME);

        System.out.println("SCENARIO " + (fail == 0 ? "ALL PASS " + pass : fail + " FAILED of " + (pass + fail)));
        if (fail > 0) System.exit(1);
    }
}
