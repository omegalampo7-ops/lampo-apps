package com.omegalampo.hadouta.preview;

import com.omegalampo.hadouta.App;
import com.omegalampo.hadouta.Draw;
import com.omegalampo.hadouta.Json;
import com.omegalampo.hadouta.Store;
import com.omegalampo.hadouta.Tale;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Headless checks for the tale engine and the editor. */
public class Test {
    static int pass = 0, fail = 0;

    static void ok(String what, boolean cond) {
        if (cond) pass++;
        else { fail++; System.out.println("FAIL: " + what); }
    }

    static final class Mem implements Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String k, String d) { return m.containsKey(k) ? m.get(k) : d; }
        public void set(String k, String v) { m.put(k, v); }
    }

    /** Answers askText from a script, like a person typing. */
    static final class Fake implements App.Host {
        final ArrayDeque<String> answers = new ArrayDeque<>();
        final List<String> said = new ArrayList<>();
        public void onChanged() { }
        public void haptic() { }
        public void askText(String title, String initial, App.TextCb cb) {
            cb.on(answers.isEmpty() ? null : answers.poll());
        }
        public void pickImage(String sceneId) { }
        public void pickAudio(String sceneId) { }
        public void speak(String character, String text) { said.add(text); }
        public void stopSpeaking() { }
        public void exportData() { }
        public void importData() { }
    }

    public static void main(String[] args) {
        // ---------- json ----------
        String json = "{\"a\":\"نص \\\"مقتبس\\\"\",\"b\":[1,2],\"c\":true}";
        Map<?, ?> m = (Map<?, ?>) Json.parse(json);
        ok("json parses strings with escapes", "نص \"مقتبس\"".equals(m.get("a")));
        ok("json parses arrays", ((List<?>) m.get("b")).size() == 2);
        ok("json parses booleans", Boolean.TRUE.equals(m.get("c")));

        // ---------- built-in tale ----------
        Tale b = Tale.builtin();
        ok("builtin has 12 scenes", b.scenes.size() == 12);
        ok("builtin has 5 endings", b.endingCount() == 5);
        ok("builtin has no problems", b.problems().isEmpty());
        ok("builtin is fully reachable", b.reachable() == b.scenes.size());

        // round trip through json keeps everything
        Tale rt = Tale.fromJson(b.toJson());
        ok("round trip keeps scene count", rt.scenes.size() == b.scenes.size());
        ok("round trip keeps text", rt.scene("n0").text.equals(b.scene("n0").text));
        ok("round trip keeps choices", rt.scene("n0").choices.equals(b.scene("n0").choices));
        ok("round trip keeps endings", rt.endingCount() == b.endingCount());
        ok("round trip has no problems", rt.problems().isEmpty());

        // ---------- editor: build a tale by typing ----------
        Mem mem = new Mem();
        App app = new App(mem);
        Fake host = new Fake();
        app.host = host;
        ok("library starts with the builtin", app.library.size() == 1);

        host.answers.add("حكاية تجربة");
        host.answers.add("اول مشهد");
        app.hit("newtale");
        ok("new tale created", app.library.size() == 2);
        ok("editor opened on the new scene", app.screen == App.SCENE);
        Tale mine = app.editing;
        ok("tale has a title", "حكاية تجربة".equals(mine.title));
        ok("tale has one scene", mine.scenes.size() == 1);
        ok("start points at it", mine.start.equals("s1"));

        // second scene
        host.answers.add("تاني مشهد");
        app.hit("addscene");
        ok("second scene added", mine.scenes.size() == 2);

        // a choice from s1 to s2
        app.editScene = "s1";
        app.screen = App.SCENE;
        host.answers.add("روح للتاني");
        app.hit("addchoice");
        ok("choice asks for a target", app.screen == App.PICK);
        app.hit("target:s2");
        ok("choice saved with its target", mine.scene("s1").choices.size() == 1
                && mine.scene("s1").targets.get(0).equals("s2"));

        // make s2 an ending
        app.editScene = "s2";
        host.answers.add("نهاية التجربة");
        app.hit("toggleend");
        ok("scene marked as an ending", mine.scene("s2").ending
                && "نهاية التجربة".equals(mine.scene("s2").endingName));

        ok("edited tale validates", mine.problems().isEmpty());
        ok("edited tale reachable from start", mine.reachable() == 2);

        // persistence
        app.saveLibrary();
        ok("library saved", mem.get("tales", "").contains("حكاية تجربة"));
        App reloaded = new App(mem);
        ok("library reloads the user tale", reloaded.library.size() == 2);
        Tale again = reloaded.library.get(1);
        ok("reloaded tale keeps choices", again.scene("s1").choices.size() == 1);
        ok("reloaded tale keeps the ending", again.scene("s2").ending);

        // reading it
        reloaded.host = new Fake();
        reloaded.open(1);
        ok("opens on the start scene", reloaded.screen == App.READ);
        reloaded.choose(0);
        ok("choice moves to the next scene", "s2".equals(reloaded.sceneId));
        ok("ending screen shown", reloaded.screen == App.END);
        ok("ending recorded", reloaded.foundCount(again) == 1);
        reloaded.back();
        ok("back leaves the ending", reloaded.screen != App.END);

        // back from reading leaves the reader for the library
        App walk = new App(new Mem());
        walk.host = new Fake();
        walk.open(0);
        walk.choose(0);
        walk.back();
        ok("back leaves the reader for the library", walk.screen == App.HOME);

        // back from a tale opened in the editor returns to the editor
        App walk2 = new App(new Mem());
        walk2.host = new Fake();
        walk2.open(0);
        walk2.editing = walk2.tale;
        walk2.editScene = walk2.sceneId;
        walk2.hit("playfrom");
        walk2.back();
        ok("back from the editor reader returns to the editor", walk2.screen == App.EDIT);

        // zero endings is said in words, never a bare Arabic zero
        ok("zero endings uses words", Draw.endingWord(0).equals("لسه من غير نهايات"));
        ok("zero progress uses words", Draw.progressText(0, 5).equals("لسه ماوصلتش ولا نهاية"));

        // deleting a scene removes the choices pointing at it
        App del = new App(new Mem());
        del.host = new Fake();
        Fake h2 = new Fake();
        del.host = h2;
        h2.answers.add("اسم"); h2.answers.add("اول"); del.hit("newtale");
        h2.answers.add("تاني"); del.hit("addscene");
        del.editScene = "s1"; del.screen = App.SCENE;
        h2.answers.add("روح"); del.hit("addchoice");
        del.hit("target:s2");
        del.editScene = "s2"; del.screen = App.SCENE;
        del.hit("delscene");
        ok("deleted scene is gone", del.editing.scenes.size() == 1);
        ok("dangling choice removed", del.editing.scene("s1").choices.isEmpty());
        ok("dead end is reported after delete",
                del.editing.problems().toString().contains("من غير اختيارات"));

        // digits helper
        ok("digits keeps Latin digits", App.digits("05").equals("05"));

        System.out.println(fail == 0 ? ("ALL PASS " + pass + " checks") : (fail + " FAILED, " + pass + " passed"));
        if (fail > 0) System.exit(1);
    }
}
