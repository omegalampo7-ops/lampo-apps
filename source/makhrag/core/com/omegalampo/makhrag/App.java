package com.omegalampo.makhrag;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Shared state and behaviour for مخرج. No platform imports: the Android shell
 *  and the desktop test harness both drive this class. */
public class App {

    /** Play requires a reachable privacy policy; the About screen opens this. */
    public static final String PRIVACY_URL = "https://lampoblob.blogspot.com/p/privacy-policy-lampo-apps.html";

    public static final int HOME = 0, NEW = 1, WAITING = 2, INCOMING = 3,
            INCALL = 4, AFTER = 5, ABOUT = 6, SETTINGS = 7, RING = 8;

    public static class Hot {
        public final String id;
        public final float l, t, r, b;
        Hot(String id, float l, float t, float r, float b) {
            this.id = id; this.l = l; this.t = t; this.r = r; this.b = b;
        }
        boolean has(float x, float y) { return x >= l && x <= r && y >= t && y <= b; }
    }

    /** A scheduled simulated call. */
    public static class Call {
        public long id;
        public long at;          // wall clock millis
        public String name;
        public Call(long id, long at, String name) {
            this.id = id; this.at = at; this.name = name;
        }
    }

    public interface Host {
        /** Open a web page (privacy policy) in the device browser. */
        void openUrl(String url);
        void onChanged();
        void haptic();
        long now();
        void scheduleAlarm(Call c);
        void cancelAlarm(long id);
        void ringNow(String name);          // preview: ring the call screen immediately
        void askNotificationPermission();
        void openNotificationSettings();
        void keepAwake(boolean on);
        void askName();                     // system input dialog
        void askTime();                     // system time picker
        boolean notificationsEnabled();
        void startRing();                   // vibration / sound on the device
        void stopRing();
        void setMuted(boolean on);
        void setSpeaker(boolean on);
        java.util.List<String[]> systemRingtones();
        void pickAudioFile();
        default boolean canExact() { return true; }      // exact alarms allowed on this device
        default void askExact() {}                       // open the exact-alarm settings page
        default void askFullScreen() {}                  // open the full-screen-intent settings page
        default void dismissFullScreen() {}              // remember "not now"''
    }

    // ---- state ----
    public int screen = HOME;
    /** versionName read once from PackageManager (set by MainActivity). */
    public String version = "";
    public final List<Call> calls = new ArrayList<>();
    public String newName = "ماما";
    public long newAt = 0;
    public String incomingName = "";
    public long incomingAt = 0;
    public long callStartedAt = 0;
    public long lastCallSeconds = 0;
    public boolean lastAnswered = false;
    public boolean muted = false, speaker = false;

    /** 0 none, 1 dial pad, 2 the more menu. */
    public int panel = 0;
    public String dialBuf = "";
    /** Shown above the name on the call screen, in blue. */
    public String operator = "فودافون";
    /** Fake number on the call screen, already grouped 4-3-4. */
    public String callNumber = "0100 000 0000";
    /** Ringtone for the next call: a system tone uri, a picked file uri, or "" for the default. */
    public String ringUri = "";
    public String ringTitle = "نغمة الهاتف";
    /** {title, uri} pairs supplied by the device. */
    public final java.util.List<String[]> ringtones = new java.util.ArrayList<>();
    /** false when the OS refuses exact alarms; the waiting screen then warns instead of staying silent. */
    public boolean exactOk = true;
    /** true only on Android 14+ and only until the user answers the one-time prompt. */
    public boolean showFullScreenPrompt = false;

    public boolean vibrate = true, sound = true;
    public boolean notificationsOk = true;
    public String toast = "";
    public long toastAt = 0;
    public long firstSeenAt = 0;

    public final List<Hot> hots = new ArrayList<>();
    private final Store store;
    public Host host;

    public static final String[] PRESETS = {"ماما", "بابا", "المدير", "الدكتور", "صاحبي", "تاكسي"};

    public App(Store store) {
        this.store = store;
        vibrate = !"0".equals(store.get("vibrate", "1"));
        sound = !"0".equals(store.get("sound", "1"));
        newName = or(store.get("newName", "ماما"), "ماما");
        ringUri = store.get("ringUri", "");
        ringTitle = or(store.get("ringTitle", "نغمة الهاتف"), "نغمة الهاتف");
        loadCalls();
    }

    private static String or(String s, String d) { return s == null || s.isEmpty() ? d : s; }

    public long now() { return host == null ? System.currentTimeMillis() : host.now(); }

    // ---- persistence: id|at|name  separated by ;; ----
    private void loadCalls() {
        calls.clear();
        String raw = store.get("calls", "");
        if (raw == null || raw.isEmpty()) return;
        for (String row : raw.split(";;")) {
            String[] p = row.split("\\|", 3);
            if (p.length != 3) continue;
            try {
                calls.add(new Call(Long.parseLong(p[0]), Long.parseLong(p[1]), p[2]));
            } catch (Exception ignored) {}
        }
    }

    public void saveCalls() {
        StringBuilder sb = new StringBuilder();
        for (Call c : calls) {
            if (sb.length() > 0) sb.append(";;");
            sb.append(c.id).append('|').append(c.at).append('|')
              .append(c.name.replace("|", " ").replace(";", " "));
        }
        store.set("calls", sb.toString());
    }

    // ---- scheduling ----
    public Call nextCall() {
        long t = now();
        Call best = null;
        for (Call c : calls) if (c.at > t - 1000 && (best == null || c.at < best.at)) best = c;
        return best;
    }

    public Call scheduleNew(String name, long at) {
        if (name == null || name.trim().isEmpty()) name = "مكالمة";
        name = name.trim();
        long id = now() * 1000 + (calls.size() % 1000);
        Call c = new Call(id, at, name);
        calls.add(c);
        saveCalls();
        newName = name;
        store.set("newName", name);
        if (host != null) host.scheduleAlarm(c);
        toast("المكالمة اتظبّطت " + whenLabel(at));
        go(WAITING);
        return c;
    }

    public void removeCall(long id) {
        for (int i = 0; i < calls.size(); i++) {
            if (calls.get(i).id == id) {
                if (host != null) host.cancelAlarm(id);
                calls.remove(i);
                saveCalls();
                toast("المكالمة اتلغت");
                return;
            }
        }
    }

    /** Called on every frame while the app is open: starts the ring when a call is due. */
    public void tick() {
        if (screen == INCOMING || screen == INCALL) return;
        long t = now();
        for (Call c : calls) {
            if (c.at <= t && c.at > t - 60L * 60L * 1000L) {
                calls.remove(c);
                saveCalls();
                startIncoming(c.name);
                return;
            }
        }
    }

    public void startIncoming(String name) {
        incomingName = name == null || name.isEmpty() ? "مكالمة" : name;
        incomingAt = now();
        screen = INCOMING;
        muted = false;
        speaker = false;
        if (host != null) { host.startRing(); host.keepAwake(true); }
        changed();
    }

    public void answer() {
        if (screen != INCOMING) return;
        if (host != null) host.stopRing();
        callStartedAt = now();
        screen = INCALL;
        changed();
    }

    public void decline() {
        if (screen != INCOMING) return;
        if (host != null) { host.stopRing(); host.keepAwake(false); }
        lastAnswered = false;
        lastCallSeconds = 0;
        screen = AFTER;
        changed();
    }

    public void hangUp() {
        if (host != null) { host.stopRing(); host.keepAwake(false); }
        lastAnswered = true;
        lastCallSeconds = (now() - callStartedAt) / 1000L;
        screen = AFTER;
        changed();
    }

    public void done() {
        screen = HOME;
        changed();
    }

    public int inCallSeconds() {
        if (callStartedAt <= 0) return 0;
        return Math.max(0, (int) ((now() - callStartedAt) / 1000L));
    }

    public boolean needsTicks() {
        return screen == WAITING || screen == INCALL || screen == INCOMING || nextCall() != null;
    }

    // ---- navigation ----
    public void go(int s) { screen = s; changed(); }

    public void openNew() {
        newAt = 0;
        screen = NEW;
        changed();
    }

    public void setNewName(String n) {
        if (n == null) return;
        n = n.trim();
        if (n.isEmpty()) return;
        if (n.length() > 24) n = n.substring(0, 24);
        newName = n;
        store.set("newName", n);
        changed();
    }

    public void setNewDelay(int minutes) { newAt = now() + minutes * 60_000L; changed(); }

    public void setNewAt(long at) { newAt = at; changed(); }

    public void confirmNew() {
        long at = newAt > 0 ? newAt : now() + 5 * 60_000L;
        if (at < now() + 5_000L) at = now() + 60_000L;
        scheduleNew(newName, at);
    }

    public void toggleVibrate() { vibrate = !vibrate; store.set("vibrate", vibrate ? "1" : "0"); changed(); }
    public void toggleSound() { sound = !sound; store.set("sound", sound ? "1" : "0"); changed(); }

    public void toast(String s) { toast = s; toastAt = now(); }

    public void changed() { if (host != null) host.onChanged(); }

    /** Ask the device for its ringtones; the activity calls this once the host is attached. */
    public void loadRingtones() {
        ringtones.clear();
        if (host != null) ringtones.addAll(host.systemRingtones());
        changed();
    }

    /** Choose the ringtone; it sticks for every call until changed again. */
    public void setRingtone(String title, String uri) {
        ringTitle = title == null || title.isEmpty() ? "نغمة الهاتف" : title;
        ringUri = uri == null ? "" : uri;
        store.set("ringUri", ringUri);
        store.set("ringTitle", ringTitle);
        screen = NEW;
        changed();
    }

    // ---- input ----
    public void tap(float x, float y) {
        for (int i = hots.size() - 1; i >= 0; i--) {
            Hot h = hots.get(i);
            if (h.has(x, y)) { press(h.id); return; }
        }
    }

    /** Digits only; anything else (prev, next, back, home) returns def instead of throwing. */
    public static int num(String s, int def) {
        if (s == null || s.isEmpty()) return def;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return def;
        }
        try { return Integer.parseInt(s); } catch (Exception e) { return def; }
    }

    private void press(String id) {
        if (host != null) host.haptic();
        if (id.equals("privacy")) { if (host != null) host.openUrl(PRIVACY_URL); return; }
        if (id.equals("new")) { openNew(); return; }
        if (id.equals("about")) { go(ABOUT); return; }
        if (id.equals("settings")) { go(SETTINGS); return; }
        if (id.equals("home")) { go(HOME); return; }
        if (id.equals("back")) { go(screen == WAITING ? HOME : HOME); return; }
        if (id.equals("confirm")) { confirmNew(); return; }
        if (id.equals("askname")) { if (host != null) host.askName(); return; }
        if (id.equals("asktime")) { if (host != null) host.askTime(); return; }
        if (id.startsWith("delay")) { int d = num(id.substring(5), -1); if (d >= 0) setNewDelay(d); return; }
        if (id.startsWith("quick")) {
            int m = num(id.substring(5), -1);
            if (m > 0) scheduleNew(newName, now() + m * 60000L);
            return;
        }
        if (id.startsWith("who")) { int i = num(id.substring(3), -1); if (i >= 0 && i < PRESETS.length) setNewName(PRESETS[i]); return; }
        if (id.startsWith("cancel:")) {
            String rest = id.substring(7);
            try { removeCall(Long.parseLong(rest)); go(HOME); } catch (Exception e) { /* not a call id: ignore the tap */ }
            return;
        }
        if (id.equals("waitcancel")) {
            Call c = nextCall();
            if (c != null) removeCall(c.id);
            go(HOME);
            return;
        }
        if (id.equals("exactfix")) { if (host != null) host.askExact(); return; }
        if (id.equals("fs_yes")) { showFullScreenPrompt = false; if (host != null) host.askFullScreen(); changed(); return; }
        if (id.equals("fs_no")) { showFullScreenPrompt = false; if (host != null) host.dismissFullScreen(); changed(); return; }
        if (id.equals("answer")) { answer(); return; }
        if (id.equals("decline")) { decline(); return; }
        if (id.equals("hangup")) { hangUp(); return; }
        if (id.equals("mute")) { muted = !muted; if (host != null) host.setMuted(muted); changed(); return; }
        if (id.equals("speaker")) {
            speaker = !speaker;
            if (host != null) host.setSpeaker(speaker);
            changed(); return;
        }
        if (id.equals("keypad")) { panel = 1; dialBuf = ""; changed(); return; }
        if (id.equals("more")) { panel = 2; changed(); return; }
        if (id.equals("panelclose")) { panel = 0; changed(); return; }
        if (id.equals("kp:del")) {
            if (!dialBuf.isEmpty()) dialBuf = dialBuf.substring(0, dialBuf.length() - 1);
            changed(); return;
        }
        if (id.startsWith("kp:")) {
            if (dialBuf.length() < 14) dialBuf = dialBuf + id.substring(3);
            changed(); return;
        }
        if (id.equals("gorings")) { panel = 0; screen = RING; changed(); return; }
        if (id.equals("ringfile")) { if (host != null) host.pickAudioFile(); return; }
        if (id.startsWith("ring:")) {
            int i;
            try { i = Integer.parseInt(id.substring(5)); } catch (Exception e) { i = -1; }
            if (i >= 0 && i < ringtones.size()) setRingtone(ringtones.get(i)[0], ringtones.get(i)[1]);
            return;
        }
        if (id.equals("done")) { done(); return; }
        if (id.equals("preview")) { if (host != null) host.ringNow(newName); return; }
        if (id.equals("togglevibrate")) { toggleVibrate(); return; }
        if (id.equals("togglesound")) { toggleSound(); return; }
        if (id.equals("notifsettings")) { if (host != null) host.openNotificationSettings(); return; }
        if (id.equals("notifask")) { if (host != null) host.askNotificationPermission(); return; }
    }

    // ---- text helpers ----
    /** Latin digits -> Arabic-Indic, so every number on screen uses one system. */
    public static String digits(String s) {
        if (s == null) return null;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '0' && ch <= '9') b.append((char) ('\u0660' + (ch - '0')));
            else b.append(ch);
        }
        return b.toString();
    }

    public static String clock(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        int h = c.get(Calendar.HOUR_OF_DAY);
        int m = c.get(Calendar.MINUTE);
        String ap = h < 12 ? "ص" : "م";
        int h12 = h % 12; if (h12 == 0) h12 = 12;
        return digits(h12 + ":" + (m < 10 ? "0" + m : Integer.toString(m))) + " " + ap;
    }

    public static String mmss(long ms) {
        if (ms < 0) ms = 0;
        long s = ms / 1000L;
        long m = s / 60; s = s % 60;
        return digits((m < 10 ? "0" + m : Long.toString(m)) + ":" + (s < 10 ? "0" + s : Long.toString(s)));
    }

    public static String minWord(int n) {
        if (n == 1) return "دقيقة";
        if (n == 2) return "دقيقتين";
        if (n >= 3 && n <= 10) return digits(Integer.toString(n)) + " دقايق";
        return digits(Integer.toString(n)) + " دقيقة";
    }

    public String whenLabel(long at) {
        long diff = at - now();
        long mins = Math.round(diff / 60000.0);
        if (mins >= 0 && mins <= 1) return "بعد دقيقة";
        if (diff > 0 && diff < 60L * 60L * 1000L) return "بعد " + minWord((int) Math.max(1, mins));
        return "الساعة " + clock(at);
    }

    public String countdown() {
        Call c = nextCall();
        if (c == null) return "";
        return mmss(c.at - now());
    }
}
