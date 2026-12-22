package com.omegalampo.hadouta;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Shared state for حدوتة: the library, the reader and the tale editor. */
public class App {

    /** Play requires a reachable privacy policy; the About screen opens this. */
    public static final String PRIVACY_URL = "https://lampoblob.blogspot.com/p/privacy-policy-lampo-apps.html";

    public interface Host {
        /** Open a web page (privacy policy) in the device browser. */
        void openUrl(String url);
        void onChanged();
        void haptic();
        /** Ask the user for a line of text; cb runs with the result (null = cancelled). */
        void askText(String title, String initial, TextCb cb);
        /** Same, but an empty answer is refused: the dialog stays open and shows `hint` in red. */
        void askTextRequired(String title, String initial, String hint, TextCb cb);
        /** Let the user pick a picture from the phone for this scene. */
        void pickImage(String sceneId);
        /** Let the user pick a sound clip from the phone for this scene. */
        void pickAudio(String sceneId);
        /** Read this text out loud with the phone's Arabic voice. */
        void speak(String character, String text);
        void stopSpeaking();
        /** Write every stored key to a JSON file the user picks. */
        void exportData();
        /** Read a JSON file the user picks and restore every stored key. */
        void importData();
    }

    public interface TextCb { void on(String text); }

    public static final int HOME = 0, READ = 1, END = 2, ABOUT = 3, EDIT = 4, SCENE = 5, PICK = 6;

    public final Store store;
    public Host host;
    public boolean haptics = true;

    public int screen = HOME;
    /** versionName read once from PackageManager (set by MainActivity). */
    public String version = "";
    public final List<Tale> library = new ArrayList<>();
    /** Which page of the library the home screen shows: three tales per page. */
    public int libPage = 0;
    /** Tales per page: three on a tall screen, fewer when the screen cannot hold three whole cards. */
    public int libPageSize = 3;
    public final Set<String> found = new HashSet<>();

    public Tale tale;          // the tale being read
    public String sceneId;     // the scene being read
    public final List<String> path = new ArrayList<>();
    public boolean readFromEditor; // reader was opened from the editor, so back returns there

    public Tale editing;       // the tale being edited
    public String editScene;   // scene open in the editor
    public String pendingChoiceLabel; // choice waiting for a target
    public int editPage = 0, pickPage = 0;

    private final List<Object[]> hot = new ArrayList<>();

    /** Read-only view of the current screen's touch regions, for layout audits. */
    public List<Object[]> hots() { return hot; }

    public App(Store store) {
        this.store = store;
        String f = store.get("found", "");
        if (f != null && !f.isEmpty()) for (String x : f.split(",")) if (!x.isEmpty()) found.add(x);
        loadLibrary();
    }

    // ------------------------------------------------------------- persistence
    @SuppressWarnings("unchecked")
    private void loadLibrary() {
        library.clear();
        library.add(Tale.builtin());
        library.addAll(Library.tales());
        String raw = store.get("tales", "");
        if (raw != null && !raw.isEmpty()) {
            try {
                List<Object> arr = (List<Object>) Json.parse(raw);
                for (Object o : arr) {
                    try {
                        Tale t = Tale.fromJson((String) o);
                        if (!t.scenes.isEmpty()) library.add(t);
                    } catch (RuntimeException ignored) { }
                }
            } catch (RuntimeException ignored) { }
        }
    }

    public void saveLibrary() {
        StringBuilder b = new StringBuilder("[");
        boolean first = true;
        for (Tale t : library) {
            if (t.builtin) continue;
            if (!first) b.append(',');
            first = false;
            b.append(Json.esc(t.toJson()));
        }
        store.set("tales", b.append(']').toString());
    }

    // ---------------------------------------------------------------- hotspots
    public void clearHot() { hot.clear(); }
    public void hot(String id, float l, float t, float r, float b) { hot.add(new Object[]{id, l, t, r, b}); }
    public void tap(float x, float y) {
        for (int i = hot.size() - 1; i >= 0; i--) {
            Object[] h = hot.get(i);
            if (x >= (Float) h[1] && x <= (Float) h[3] && y >= (Float) h[2] && y <= (Float) h[4]) {
                hit((String) h[0]);
                return;
            }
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

    public void hit(String id) {
        buzz();
        // exact ids first: "editprev" and "editnext" also start with "edit", and must never reach a number parse
        if (id.equals("editnext")) { editPage++; changed(); return; }
        if (id.equals("editprev")) { editPage = Math.max(0, editPage - 1); changed(); return; }
        if (id.equals("edittex")) { editSceneText(); return; }
        if (id.equals("editwho")) { editSceneWho(); return; }
        if (id.equals("about")) { screen = ABOUT; changed(); return; }
        if (id.equals("privacy")) { if (host != null) host.openUrl(PRIVACY_URL); return; }
        if (id.equals("export")) { if (host != null) host.exportData(); return; }
        if (id.equals("import")) { if (host != null) host.importData(); return; }
        if (id.equals("home")) { screen = HOME; stopVoice(); changed(); return; }
        if (id.equals("back")) { back(); return; }
        if (id.equals("newtale")) { newTale(); return; }
        if (id.equals("libnext")) { if ((libPage + 1) * libPageSize < library.size()) libPage++; changed(); return; }
        if (id.equals("libprev")) { if (libPage > 0) libPage--; changed(); return; }
        if (id.startsWith("read")) { int i = num(id.substring(4), -1); if (i >= 0) open(i); return; }
        if (id.startsWith("edit")) { int i = num(id.substring(4), -1); if (i >= 0) edit(i); return; }
        if (id.equals("addscene")) { addScene(); return; }
        if (id.equals("deltale")) { deleteTale(); return; }
        if (id.equals("picknext")) { pickPage++; changed(); return; }
        if (id.equals("pickprev")) { pickPage = Math.max(0, pickPage - 1); changed(); return; }
        if (id.startsWith("scene:")) { editScene = id.substring(6); screen = SCENE; changed(); return; }
        if (id.equals("pickimage")) { if (host != null) host.pickImage(editScene); return; }
        if (id.equals("pickaudio")) { if (host != null) host.pickAudio(editScene); return; }
        if (id.equals("style")) { cycleStyle(); return; }
        if (id.equals("addchoice")) { addChoice(); return; }
        if (id.startsWith("choice:")) { int i = num(id.substring(7), -1); if (i >= 0) openChoice(i); return; }
        if (id.startsWith("target:")) { setTarget(id.substring(7)); return; }
        if (id.equals("newtarget")) { setTargetNew(); return; }
        if (id.equals("newending")) { setTargetNewEnding(); return; }
        if (id.equals("toggleend")) { toggleEnding(); return; }
        if (id.equals("delchoice")) { deleteChoice(); return; }
        if (id.equals("delscene")) { deleteScene(); return; }
        if (id.equals("playfrom")) { playFrom(); return; }
        if (id.equals("speak")) { speakScene(); return; }
        if (id.startsWith("choose:")) { int i = num(id.substring(7), -1); if (i >= 0) choose(i); return; }
        if (id.equals("again")) { open(library.indexOf(tale)); return; }
    }

    // ------------------------------------------------------------------ reader
    public void open(int index) {
        if (index < 0 || index >= library.size()) return;
        tale = library.get(index);
        sceneId = tale.start;
        path.clear();
        readFromEditor = false;
        screen = READ;
        speakScene();
        changed();
    }

    public Tale.Scene current() { return tale == null ? null : tale.scene(sceneId); }

    public void choose(int i) {
        Tale.Scene s = current();
        if (s == null || i < 0 || i >= s.targets.size()) return;
        path.add(sceneId);
        sceneId = s.targets.get(i);
        Tale.Scene next = tale.scene(sceneId);
        if (next == null) { screen = HOME; changed(); return; }
        if (next.ending) {
            found.add(tale.id + "/" + next.id);
            saveFound();
            screen = END;
            speakScene();
        } else {
            screen = READ;
            speakScene();
        }
        changed();
    }

    public void speakScene() {
        Tale.Scene s = current();
        if (s == null || host == null) return;
        host.speak(s.character, s.text);
    }

    public void stopVoice() { if (host != null) host.stopSpeaking(); }

    public void back() {
        stopVoice();
        if (screen == READ || screen == END) {
            path.clear();
            screen = readFromEditor ? EDIT : HOME;
            changed();
            return;
        }
        if (screen == SCENE) { screen = EDIT; changed(); return; }
        if (screen == PICK) { pendingChoiceLabel = null; screen = SCENE; changed(); return; }
        if (screen == EDIT) { saveLibrary(); screen = HOME; changed(); return; }
        screen = HOME;
        changed();
    }

    private void saveFound() {
        StringBuilder b = new StringBuilder();
        for (String s : found) { if (b.length() > 0) b.append(','); b.append(s); }
        store.set("found", b.toString());
    }

    public int foundCount(Tale t) {
        int n = 0;
        for (Tale.Scene s : t.scenes.values()) if (s.ending && found.contains(t.id + "/" + s.id)) n++;
        return n;
    }

    // ------------------------------------------------------------------ editor
    private void newTale() {
        if (host == null) return;
        host.askTextRequired("اسم الحكاية", "", "اكتب اسم للحكاية", name -> {
            if (name == null || name.trim().isEmpty()) return;
            host.askTextRequired("أول مشهد", "", "اكتب نص أول مشهد", text -> {
                if (text == null || text.trim().isEmpty()) return;
                Tale t = new Tale();
                t.id = "u" + System.currentTimeMillis();
                t.title = name.trim();
                t.hook = "حكايتك انت";
                Tale.Scene s = new Tale.Scene();
                s.id = "s1";
                s.text = text.trim();
                t.scenes.put(s.id, s);
                t.start = s.id;
                library.add(t);
                saveLibrary();
                editing = t;
                editScene = s.id;
                screen = SCENE;
                changed();
            });
        });
    }

    private void edit(int index) {
        if (index < 0 || index >= library.size()) return;
        Tale t = library.get(index);
        if (t.builtin) {
            // copy the built-in tale so the reader can fork it
            Tale copy = Tale.fromJson(t.toJson());
            copy.builtin = false;
            copy.id = "u" + System.currentTimeMillis();
            copy.title = t.title + " (نسختي)";
            library.add(copy);
            saveLibrary();
            t = copy;
        }
        editing = t;
        editScene = t.start;
        screen = EDIT;
        changed();
    }

    public Tale.Scene editCurrent() { return editing == null ? null : editing.scene(editScene); }

    private void addScene() {
        if (editing == null || host == null) return;
        host.askTextRequired("المشهد الجديد", "", "اكتب نص المشهد", text -> {
            if (text == null || text.trim().isEmpty()) return;
            Tale.Scene s = new Tale.Scene();
            s.id = editing.newSceneId();
            s.text = text.trim();
            editing.scenes.put(s.id, s);
            editScene = s.id;
            saveLibrary();
            screen = SCENE;
            changed();
        });
    }

    private void editSceneText() {
        Tale.Scene s = editCurrent();
        if (s == null || host == null) return;
        host.askText("نص المشهد", s.text, text -> {
            if (text == null) return;
            s.text = text.trim();
            saveLibrary();
            changed();
        });
    }

    private void editSceneWho() {
        Tale.Scene s = editCurrent();
        if (s == null || host == null) return;
        host.askText("مين اللي بيتكلم؟", s.character, text -> {
            if (text == null) return;
            s.character = text.trim();
            saveLibrary();
            changed();
        });
    }

    private void cycleStyle() {
        if (editing == null) return;
        String[] all = {"night", "warm", "paper"};
        int i = 0;
        for (int k = 0; k < all.length; k++) if (all[k].equals(editing.style)) i = k;
        editing.style = all[(i + 1) % all.length];
        saveLibrary();
        changed();
    }

    private void addChoice() {
        Tale.Scene s = editCurrent();
        if (s == null || host == null) return;
        if (s.choices.size() >= 4) return;
        host.askTextRequired("نص الاختيار", "", "اكتب نص الاختيار", text -> {
            if (text == null || text.trim().isEmpty()) return;
            pendingChoiceLabel = text.trim();
            screen = PICK;
            changed();
        });
    }

    private void openChoice(int index) {
        Tale.Scene s = editCurrent();
        if (s == null || index < 0 || index >= s.choices.size()) return;
        if (host == null) return;
        host.askText("نص الاختيار", s.choices.get(index), text -> {
            if (text == null) return;
            if (text.trim().isEmpty()) {
                s.choices.remove(index);
                s.targets.remove(index);
            } else {
                s.choices.set(index, text.trim());
            }
            saveLibrary();
            changed();
        });
    }

    private void setTarget(String targetScene) {
        Tale.Scene s = editCurrent();
        if (s == null || pendingChoiceLabel == null) return;
        s.choices.add(pendingChoiceLabel);
        s.targets.add(targetScene);
        pendingChoiceLabel = null;
        saveLibrary();
        screen = SCENE;
        changed();
    }

    private void setTargetNew() {
        Tale.Scene s = editCurrent();
        if (s == null || host == null || pendingChoiceLabel == null) return;
        host.askTextRequired("المشهد الجديد", "", "اكتب نص المشهد", text -> {
            if (text == null || text.trim().isEmpty()) return;
            Tale.Scene n = new Tale.Scene();
            n.id = editing.newSceneId();
            n.text = text.trim();
            editing.scenes.put(n.id, n);
            s.choices.add(pendingChoiceLabel);
            s.targets.add(n.id);
            pendingChoiceLabel = null;
            saveLibrary();
            screen = SCENE;
            changed();
        });
    }

    private void setTargetNewEnding() {
        Tale.Scene s = editCurrent();
        if (s == null || host == null || pendingChoiceLabel == null) return;
        host.askTextRequired("اسم النهاية", "", "اكتب اسم النهاية", name -> {
            if (name == null || name.trim().isEmpty()) return;
            host.askTextRequired("نص النهاية", "", "اكتب نص النهاية", text -> {
                if (text == null || text.trim().isEmpty()) return;
                Tale.Scene n = new Tale.Scene();
                n.id = editing.newSceneId();
                n.text = text.trim();
                n.ending = true;
                n.endingName = name.trim();
                editing.scenes.put(n.id, n);
                s.choices.add(pendingChoiceLabel);
                s.targets.add(n.id);
                pendingChoiceLabel = null;
                saveLibrary();
                screen = SCENE;
                changed();
            });
        });
    }

    private void toggleEnding() {
        Tale.Scene s = editCurrent();
        if (s == null) return;
        if (s.ending) {
            s.ending = false;
            s.endingName = "";
        } else if (host != null) {
            host.askTextRequired("اسم النهاية", s.endingName, "اكتب اسم النهاية", name -> {
                if (name == null || name.trim().isEmpty()) return;
                s.ending = true;
                s.endingName = name.trim();
                saveLibrary();
                changed();
            });
            return;
        }
        saveLibrary();
        changed();
    }

    private void deleteChoice() {
        Tale.Scene s = editCurrent();
        if (s == null) return;
        if (!s.choices.isEmpty()) {
            s.choices.remove(s.choices.size() - 1);
            if (!s.targets.isEmpty()) s.targets.remove(s.targets.size() - 1);
        }
        saveLibrary();
        changed();
    }

    private void deleteScene() {
        if (editing == null || editScene == null) return;
        editing.scenes.remove(editScene);
        for (Tale.Scene s : editing.scenes.values()) {
            for (int i = s.targets.size() - 1; i >= 0; i--) {
                if (s.targets.get(i).equals(editScene)) {
                    s.targets.remove(i);
                    s.choices.remove(i);
                }
            }
        }
        if (editScene.equals(editing.start) && !editing.scenes.isEmpty()) {
            editing.start = editing.scenes.keySet().iterator().next();
        }
        saveLibrary();
        screen = EDIT;
        changed();
    }

    private void deleteTale() {
        if (editing == null) return;
        library.remove(editing);
        saveLibrary();
        editing = null;
        screen = HOME;
        changed();
    }

    private void playFrom() {
        if (editing == null) return;
        tale = editing;
        sceneId = editScene;
        path.clear();
        readFromEditor = true;
        screen = READ;
        speakScene();
        changed();
    }

    public void onImagePicked(String sceneId, String path) {
        if (editing == null) return;
        Tale.Scene s = editing.scene(sceneId);
        if (s == null) return;
        s.image = path == null ? "" : path;
        saveLibrary();
        changed();
    }

    public void onAudioPicked(String sceneId, String path) {
        if (editing == null) return;
        Tale.Scene s = editing.scene(sceneId);
        if (s == null) return;
        s.audio = path == null ? "" : path;
        saveLibrary();
        changed();
    }

    // ------------------------------------------------------------------ helper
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

    /** After a restore: drop what is in memory and read the store again. */
    public void reloadAfterImport() {
        library.clear();
        found.clear();
        loadLibrary();
        screen = HOME;
        changed();
    }

    public void changed() { if (host != null) host.onChanged(); }
    public void buzz() { if (host != null) host.haptic(); }
}
