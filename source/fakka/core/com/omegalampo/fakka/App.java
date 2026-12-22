package com.omegalampo.fakka;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Shared application state and behaviour for فكة. No platform imports. */
public class App {

    /** Latin digits -> Arabic-Indic, so every number on screen uses one system. */
    /** One numeral system across the app: Latin digits with Arabic words.
     *  Arabic-Indic ١ is a bare stroke and ٠ a bare dot, so a number at display size
     *  reads as scattered marks. Kept as a function so the call sites stay unchanged. */
    public static String digits(String s) {
        return s;
    }

    /** Arabic-Indic digits for numbers the app writes inside a sentence (dates, counts,
     *  copyright). Money the user types or taps stays Latin, so the calculator reads fast. */
    public static String digitsAr(String s) {
        if (s == null) return null;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') b.append((char) ('\u0660' + (ch - '0')));
            else b.append(ch);
        }
        return b.toString();
    }

    public static String arabicDigits(String s) {
        if (s == null) return null;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') b.append((char) ('\u0660' + (ch - '0')));
            else b.append(ch);
        }
        return b.toString();
    }

    /** Arabic-Indic digits -> Latin, for parsing what the user typed. */
    public static String latin(String s) {
        if (s == null) return null;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u0660' && ch <= '\u0669') b.append((char) ('0' + (ch - '\u0660')));
            else if (ch == '\u066b' || ch == '\u066c') b.append('.');
            else b.append(ch);
        }
        return b.toString();
    }

    public static final int NO_PAY = Integer.MIN_VALUE;
    public static final int HOME = 0, TRIP = 1, SETTLE = 2, HISTORY = 3, ABOUT = 4;

    public static class Hot {
        public final String id;
        public final float l, t, r, b;
        Hot(String id, float l, float t, float r, float b) {
            this.id = id; this.l = l; this.t = t; this.r = r; this.b = b;
        }
        boolean has(float x, float y) { return x >= l && x <= r && y >= t && y <= b; }
    }

    public static class Trip {
        public long ts;
        public int fare, pax, total;
        Trip(long ts, int fare, int pax, int total) {
            this.ts = ts; this.fare = fare; this.pax = pax; this.total = total;
        }
    }

    public interface Host {
        /** Open a web page (privacy policy) in the device browser. */
        void openUrl(String url);
        void onChanged();
        void haptic();
        void onTripSaved(int total);
        /** Write every stored key to a JSON file the user picks. */
        void exportData();
        /** Read a JSON backup the user picks and restore it, or leave everything untouched. */
        void importData();
    }

    /** Play requires a reachable privacy policy; the About screen opens this. */
    public static final String PRIVACY_URL = "https://lampoblob.blogspot.com/p/privacy-policy-lampo-apps.html";

    // ---- state ----
    public int screen = HOME;
    /** versionName read once from PackageManager (set by MainActivity). */
    public String version = "";
    public int fare = 1000;
    public int defaultFare = 1000;
    public int passengers = 0;
    public int cashIn = 0;
    public int batch = 1;
    public int lastChange = NO_PAY;
    public int lastPaid = 0;
    public int lastBatch = 1;
    public int settleCash = -1;
    public String settleBuf = "";
    public boolean keypadOpen = false;
    public String keypadBuf = "";
    public int keypadFor = 0;            // 0 fare, 1 settle cash, 2 custom payment
    public final List<Trip> trips = new ArrayList<>();
    public final List<int[]> payments = new ArrayList<>();   // {paid piastres, passenger count}
    public boolean haptics = true;
    public String toast = "";
    public long toastAt = 0;

    public final List<Hot> hots = new ArrayList<>();
    private final Store store;
    public Host host;

    public App(Store store) {
        this.store = store;
        defaultFare = intOr(store.get("defaultFare", "1000"), 1000);
        fare = defaultFare;
        haptics = !"0".equals(store.get("haptics", "1"));
        loadTrips();
        restoreTrip();
    }

    /** After a restore: throw away what is in memory and read the store again. */
    public void reloadAfterImport() {
        trips.clear();
        defaultFare = intOr(store.get("defaultFare", "1000"), 1000);
        fare = defaultFare;
        haptics = !"0".equals(store.get("haptics", "1"));
        loadTrips();
        passengers = 0;
        batch = 1;
        cashIn = 0;
        screen = HOME;
        if (host != null) host.onChanged();
    }

    // ---- persistence ----
    private static int intOr(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private void loadTrips() {
        trips.clear();
        String raw = store.get("trips", "");
        if (raw == null || raw.isEmpty()) return;
        for (String row : raw.split(";")) {
            String[] p = row.split(":");
            if (p.length != 4) continue;
            try {
                trips.add(new Trip(Long.parseLong(p[0]), Integer.parseInt(p[1]),
                        Integer.parseInt(p[2]), Integer.parseInt(p[3])));
            } catch (Exception ignored) {}
        }
    }

    private void saveTrips() {
        StringBuilder sb = new StringBuilder();
        for (Trip t : trips) {
            if (sb.length() > 0) sb.append(';');
            sb.append(t.ts).append(':').append(t.fare).append(':')
              .append(t.pax).append(':').append(t.total);
        }
        store.set("trips", sb.toString());
    }

    // ---- derived ----
    public int due() { return passengers * fare; }

    public int changeFor(int paid) { return paid - batch * fare; }

    /** Total change handed back this trip. */
    public int changesOut() {
        int sum = 0;
        for (int[] row : payments) sum += row[0] - row[1] * fare;
        return sum;
    }

    public int todayTotal() {
        long dayStart = dayStartMillis(System.currentTimeMillis());
        int s = 0;
        for (Trip t : trips) if (t.ts >= dayStart) s += t.total;
        return s;
    }

    public int todayTrips() {
        long dayStart = dayStartMillis(System.currentTimeMillis());
        int n = 0;
        for (Trip t : trips) if (t.ts >= dayStart) n++;
        return n;
    }

    public int monthTotal() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        long from = c.getTimeInMillis();
        int s = 0;
        for (Trip t : trips) if (t.ts >= from) s += t.total;
        return s;
    }

    private static long dayStartMillis(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    // ---- actions ----
    public void go(int s) {
        screen = s;
        keypadOpen = false;
        if (s == HOME) { passengers = 0; cashIn = 0; lastChange = NO_PAY; batch = 1; payments.clear(); seats.clear(); }
        if (s == SETTLE) { settleCash = -1; settleBuf = ""; }
        changed();
    }

    public void setFare(int p) {
        if (p < 0) return;
        fare = p;
        if (passengers == 0) { defaultFare = p; store.set("defaultFare", Integer.toString(p)); }
        changed();
    }

    public final java.util.List<Integer> seats = new java.util.ArrayList<>();

    public void startTrip() {
        passengers = 0; cashIn = 0; lastChange = NO_PAY; batch = 1; payments.clear();
        seats.clear();
        for (int i = 0; i < 4; i++) seats.add(0);
        screen = TRIP;
        changed();
    }

    /** One tap on a rider marks him paid at the current fare, another tap clears him. */
    public void tapSeat(int i) {
        if (i < 0 || i >= seats.size()) return;
        seats.set(i, seats.get(i) > 0 ? 0 : fare);
        recomputeSeats();
        if (haptics && host != null) host.haptic();
        changed();
    }

    /** What one rider still has to get back, in piastres. */
    public int changeOnSeat(int i) {
        if (i < 0 || i >= seats.size()) return 0;
        int v = seats.get(i);
        return v > fare ? v - fare : 0;
    }

    /** Total change to hand back across the trip. */
    public int changeTotal() {
        int c = 0;
        for (int i = 0; i < seats.size(); i++) c += changeOnSeat(i);
        return c;
    }

    /** A rider handed a different amount than the fare: record exactly what he handed. */
    public void setSeatPaid(int i, int v) {
        if (i < 0 || i >= seats.size()) return;
        seats.set(i, Math.max(0, v));
        recomputeSeats();
        if (haptics && host != null) host.haptic();
        changed();
    }

    /** Which rider the amount keypad is editing, or -1. */
    public int paySeat = -1;

    public void openSeatKeypad(int i) {
        if (i < 0 || i >= seats.size()) return;
        paySeat = i;
        openKeypad(3, seats.get(i) > 0 ? Money.fmt(seats.get(i)) : "");
    }

    private void saveTripState() {
        StringBuilder sb = new StringBuilder();
        for (int v : seats) { if (sb.length() > 0) sb.append(','); sb.append(v); }
        store.set("tripSeats", sb.toString());
        store.set("tripFare", Integer.toString(fare));
        store.set("tripOpen", seats.isEmpty() ? "0" : "1");
    }

    private void restoreTrip() {
        if (!"1".equals(store.get("tripOpen", "0"))) return;
        String csv = store.get("tripSeats", "");
        if (csv.isEmpty()) return;
        seats.clear();
        for (String part : csv.split(",")) seats.add(intOr(part.trim(), 0));
        if (seats.isEmpty()) return;
        fare = intOr(store.get("tripFare", Integer.toString(fare)), fare);
        recomputeSeats();
        screen = TRIP;
    }

    public void addSeat() {
        if (seats.size() >= 8) return;
        seats.add(0);
        recomputeSeats();
        changed();
    }

    public int unpaidCount() {
        int n = 0;
        for (int v : seats) if (v <= 0) n++;
        return n;
    }

    private void recomputeSeats() {
        int paid = 0, sum = 0;
        for (int v : seats) if (v > 0) { paid++; sum += v; }
        passengers = paid;
        cashIn = sum;
        lastChange = NO_PAY;
        saveTripState();
    }

    public void pay(int paid) {
        if (paid < 0) return;
        lastPaid = paid;
        lastBatch = batch;
        lastChange = paid - batch * fare;
        passengers += batch;
        cashIn += paid;
        payments.add(new int[]{paid, batch});   // {cash handed for this batch, passengers in it}
        batch = 1;
        if (haptics && host != null) host.haptic();
        changed();
    }

    public void exact() {
        pay(batch * fare);
    }

    public void undo() {
        if (passengers <= 0) return;
        passengers -= lastBatch;
        if (passengers < 0) passengers = 0;
        if (!payments.isEmpty()) payments.remove(payments.size() - 1);
        cashIn -= lastPaid;
        if (cashIn < 0) cashIn = 0;
        lastChange = NO_PAY;
        changed();
    }

    public void settle(int cash) {
        settleCash = cash;
        changed();
    }

    public void saveTrip() {
        if (passengers <= 0) { go(HOME); return; }
        Trip t = new Trip(System.currentTimeMillis(), fare, passengers, due());
        trips.add(0, t);
        while (trips.size() > 200) trips.remove(trips.size() - 1);
        saveTrips();
        store.set("tripOpen", "0");
        seats.clear();
        if (host != null) host.onTripSaved(due());
        go(HOME);
    }

    public void toggleHaptics() {
        haptics = !haptics;
        store.set("haptics", haptics ? "1" : "0");
        changed();
    }

    public void clearHistory() {
        trips.clear();
        saveTrips();
        changed();
    }

    public void changed() { if (host != null) host.onChanged(); }

    // ---- keypad ----
    public void openKeypad(int target, String initial) {
        keypadFor = target;
        keypadBuf = initial == null ? "" : initial;
        keypadOpen = true;
        changed();
    }

    public void keypadKey(String k) {
        if (k.equals("del")) {
            if (keypadBuf.length() > 0) keypadBuf = keypadBuf.substring(0, keypadBuf.length() - 1);
        } else if (k.equals(".")) {
            if (!keypadBuf.contains(".")) keypadBuf = (keypadBuf.isEmpty() ? "0" : keypadBuf) + ".";
        } else {
            if (keypadBuf.length() < 7) keypadBuf = keypadBuf + k;
        }
        if (keypadFor == 1) settleBuf = keypadBuf;
        changed();
    }

    public void keypadOk() {
        int v = Money.parse(keypadBuf);
        if (v < 0) v = 0;
        if (keypadFor == 3) {
            setSeatPaid(paySeat, v);
            paySeat = -1;
        } else if (keypadFor == 0) {
            setFare(v);
        } else if (keypadFor == 2) {
            pay(v);
        } else {
            settle(v);
        }
        keypadOpen = false;
        changed();
    }

    public void keypadCancel() { keypadOpen = false; changed(); }

    // ---- input ----
    public void tap(float x, float y) {
        for (int i = hots.size() - 1; i >= 0; i--) {
            Hot h = hots.get(i);
            if (h.has(x, y)) { fire(h.id); return; }
        }
    }

    /** Digits only; anything else (prev, next, back, home) is not an amount or a seat. */
    static boolean allDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    public void fire(String id) {
        if (keypadOpen && !id.startsWith("kp_")) {
            if (id.startsWith("kpcancel")) { keypadCancel(); return; }
        }
        if (id.equals("start")) { startTrip(); return; }
        if (id.equals("addseat")) { addSeat(); return; }
        if (id.startsWith("seat:")) { int i = intOr(id.substring(5), -1); if (i >= 0) tapSeat(i); return; }
        if (id.startsWith("seatchg:")) { int i = intOr(id.substring(8), -1); if (i >= 0) openSeatKeypad(i); return; }
        if (id.equals("history")) { go(HISTORY); return; }
        if (id.equals("about")) { go(ABOUT); return; }
        if (id.equals("export")) { if (host != null) host.exportData(); return; }
        if (id.equals("import")) { if (host != null) host.importData(); return; }
        if (id.equals("home")) { go(HOME); return; }
        if (id.equals("tripback")) { go(HOME); return; }
        if (id.equals("settle")) { go(SETTLE); return; }
        if (id.equals("settleback")) { go(TRIP); return; }
        if (id.equals("save")) { saveTrip(); return; }
        if (id.equals("undo")) { undo(); return; }
        if (id.equals("exact")) { exact(); return; }
        if (id.equals("fareedit")) { openKeypad(0, Money.fmt(fare)); return; }
        if (id.equals("cashedit")) { openKeypad(1, settleBuf); return; }
        if (id.equals("payedit")) { openKeypad(2, ""); return; }
        if (id.equals("clearhist")) { clearHistory(); return; }
        if (id.equals("privacy")) { if (host != null) host.openUrl(PRIVACY_URL); return; }
        if (id.equals("haptics")) { toggleHaptics(); return; }
        if (id.startsWith("f") && allDigits(id.substring(1))) { // fare presets f500, f750 ...
            setFare(intOr(id.substring(1), fare));
            return;
        }
        if (id.startsWith("b") && allDigits(id.substring(1))) { // batch count b1..b4
            batch = intOr(id.substring(1), 1);
            changed();
            return;
        }
        if (id.startsWith("p") && allDigits(id.substring(1))) { // paid amount p2000
            pay(intOr(id.substring(1), 0));
            return;
        }
        if (id.startsWith("kp_")) {
            keypadKey(id.substring(3));
            return;
        }
        if (id.equals("kpok")) { keypadOk(); return; }
        if (id.equals("kpcancel")) { keypadCancel(); return; }
    }
}
