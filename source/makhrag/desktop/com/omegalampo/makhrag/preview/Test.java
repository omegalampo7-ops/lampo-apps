package com.omegalampo.makhrag.preview;

import com.omegalampo.makhrag.App;
import com.omegalampo.makhrag.Store;

import java.util.HashMap;
import java.util.Map;

/** Functional checks on the shared app logic. Run with: java -cp out/core:out/preview ...Test */
public class Test {

    static int pass = 0, fail = 0;
    static long clock = 1766000000000L;

    static class MapStore implements Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { String v = m.get(k); return v == null ? d : v; }
        public void set(String k, String v) { m.put(k, v); }
    }

    static void check(String what, boolean ok) {
        if (ok) { pass++; } else { fail++; System.out.println("FAIL: " + what); }
    }

    static void eq(String what, Object a, Object b) {
        check(what + " (got " + a + ", want " + b + ")", String.valueOf(a).equals(String.valueOf(b)));
    }

    static App make(Store store) {
        App a = new App(store);
        a.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public long now() { return clock; }
            public void scheduleAlarm(App.Call c) {}
            public void cancelAlarm(long id) {}
            public void ringNow(String name) { a.startIncoming(name); }
            public void askNotificationPermission() {}
            public void openNotificationSettings() {}
            public void keepAwake(boolean on) {}
            public void askName() {}
            public void askTime() {}
            public boolean notificationsEnabled() { return true; }
            public void startRing() {}
            public void stopRing() {}
            public void setMuted(boolean on) {}
            public void setSpeaker(boolean on) {}
            public java.util.List<String[]> systemRingtones() { return new java.util.ArrayList<>(); }
            public void pickAudioFile() {}

        };
        return a;
    }

    public static void main(String[] args) {
        MapStore store = new MapStore();
        App a = make(store);

        // --- scheduling
        App.Call c1 = a.scheduleNew("ماما", clock + 5 * 60000L);
        eq("one call scheduled", a.calls.size(), 1);
        eq("screen after schedule", a.screen, App.WAITING);
        eq("next call is c1", a.nextCall().name, "ماما");
        App.Call c2 = a.scheduleNew("المدير", clock + 2 * 60000L);
        eq("next call is the earlier one", a.nextCall().name, "المدير");
        eq("two calls", a.calls.size(), 2);

        // --- persistence round trip
        App b = make(store);
        eq("calls reload from store", b.calls.size(), 2);
        eq("name survives", b.calls.get(0).name, "ماما");

        // --- countdown text
        eq("countdown", a.countdown(), "02:00");

        // --- a due call starts the ring
        clock += 2 * 60000L;
        a.tick();
        eq("ringing", a.screen, App.INCOMING);
        eq("incoming name", a.incomingName, "المدير");
        eq("due call removed from list", a.calls.size(), 1);

        // --- answer then hang up
        a.answer();
        eq("in call", a.screen, App.INCALL);
        clock += 47_000L;
        eq("in-call seconds", a.inCallSeconds(), 47);
        a.hangUp();
        eq("after screen", a.screen, App.AFTER);
        eq("answered flag", a.lastAnswered, true);
        eq("call length", (int) a.lastCallSeconds, 47);
        a.done();
        eq("back home", a.screen, App.HOME);

        // --- decline path
        a.startIncoming("صاحبي");
        eq("preview ring", a.screen, App.INCOMING);
        a.decline();
        eq("declined", a.lastAnswered, false);
        eq("after decline screen", a.screen, App.AFTER);

        // --- cancel a scheduled call
        App.Call c3 = a.scheduleNew("تاكسي", clock + 60 * 60000L);
        int before = a.calls.size();
        a.removeCall(c3.id);
        eq("cancelled", a.calls.size(), before - 1);

        // --- tap routing
        a.go(App.HOME);
        Draw0(a);
        a.tap(1, 1);
        eq("empty tap does nothing", a.screen, App.HOME);
        tapId(a, "new");
        eq("new screen via hot zone", a.screen, App.NEW);
        tapId(a, "who2");
        eq("preset name picked", a.newName, "المدير");
        tapId(a, "delay10");
        eq("delay set", (a.newAt - clock) / 60000L, 10L);
        tapId(a, "confirm");
        eq("confirmed goes to waiting", a.screen, App.WAITING);

        // --- quick chip on home schedules immediately
        a.calls.clear();
        a.saveCalls();
        a.go(App.HOME);
        tapId(a, "quick5");
        eq("quick chip schedules", a.screen, App.WAITING);
        eq("quick chip is 5 minutes", (a.nextCall().at - clock) / 60000L, 5L);

        // --- past time guard
        a.openNew();
        a.setNewAt(clock - 60000L);
        a.confirmNew();
        eq("past time pushed to future", a.nextCall().at > clock, true);

        // --- text helpers
        eq("mmss 90s", App.mmss(90_000L), "01:30");
        eq("mmss negative", App.mmss(-5), "00:00");
        eq("min 1", App.minWord(1), "دقيقة");
        eq("min 2", App.minWord(2), "دقيقتين");
        eq("min 5", App.minWord(5), "5 دقايق");
        eq("min 15", App.minWord(15), "15 دقيقة");
        eq("clock noon", App.clock(ts(12, 5)), "12:05 م");
        eq("clock midnight", App.clock(ts(0, 30)), "12:30 ص");
        eq("clock morning", App.clock(ts(9, 7)), "9:07 ص");

        eq("digits", App.digits("2:17"), "2:17");

        // --- toggles persist
        App t = make(new MapStore());
        t.toggleVibrate();
        eq("vibrate off", t.vibrate, false);
        t.toggleSound();
        eq("sound off", t.sound, false);

        // --- empty state
        App e = make(new MapStore());
        eq("no next call", e.nextCall(), null);
        eq("empty countdown", e.countdown(), "");

        System.out.println(fail == 0 ? "ALL PASS " + pass + " checks" : fail + " FAILED of " + (pass + fail));
        if (fail > 0) System.exit(1);
    }

    static void Draw0(App a) {
        // fill hot zones for the home screen without a painter
        com.omegalampo.makhrag.Draw.render(a, new NullP());
    }

    static void tapId(App a, String id) {
        Draw0(a);
        for (App.Hot h : new java.util.ArrayList<>(a.hots)) {
            if (h.id.equals(id)) { a.tap((h.l + h.r) / 2f, (h.t + h.b) / 2f); return; }
        }
        check("hot zone " + id + " exists", false);
    }

    static long ts(int h, int m) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, 11, 18, h, m, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Painter that draws nothing but keeps layout maths running. */
    static class NullP implements com.omegalampo.makhrag.P {
        public float W() { return 360; }
        public float H() { return 780; }
        public void save() {}
        public void restore() {}
        public void clip(float l, float t, float r, float b) {}
        public void rect(float l, float t, float r, float b, int c) {}
        public void rrect(float l, float t, float r, float b, float rad, int c) {}
        public void rrectStroke(float l, float t, float r, float b, float rad, float sw, int c) {}
        public void circle(float cx, float cy, float r, int c) {}
        public void ring(float cx, float cy, float r, float sw, int c) {}
        public void line(float x1, float y1, float x2, float y2, float sw, int c) {}
        public void rotate(float deg, float cx, float cy) {}
        public void vgrad(float l, float t, float r, float b, float rad, int top, int bottom) {}
        public float text(String s, float x, float y, float size, int weight, int color, int align) { return 0; }
        public float measure(String s, float size, int weight) { return s.length() * size * 0.5f; }
        public float ascent(float size, int weight) { return size * 0.8f; }
        public float descent(float size, int weight) { return size * 0.2f; }
        public float textSys(String s2, float x, float y, float size, int weight, int color, int align) { return 0; }
    }
}
