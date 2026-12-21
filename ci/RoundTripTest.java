import com.omegalampo.hadouta.App;
import com.omegalampo.hadouta.Store;
import com.omegalampo.hadouta.Tale;

import org.json.JSONObject;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mirrors MainActivity.writeBackup / readBackup exactly (same org.json calls, same
 * "every pref becomes a string" rule) but with a Map-backed Store instead of
 * SharedPreferences, so the round trip can be judged on the JVM with no device.
 */
public final class RoundTripTest {

    static final class MapStore implements Store {
        final Map<String, String> m = new LinkedHashMap<>();
        public String get(String k, String d) { String v = m.get(k); return v == null ? d : v; }
        public void set(String k, String v) { m.put(k, v); }
    }

    static int fails = 0;
    static void check(String what, boolean ok, String detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + what + " :: " + detail);
        if (!ok) fails++;
    }

    /** Exactly MainActivity.writeBackup's body, minus the Uri. */
    static String writeBackup(MapStore store) throws Exception {
        JSONObject data = new JSONObject();
        for (Map.Entry<String, String> e : store.m.entrySet()) {
            Object v = e.getValue();
            if (v != null) data.put(e.getKey(), String.valueOf(v));
        }
        JSONObject root = new JSONObject();
        root.put("app", "hadouta");
        root.put("format", 1);
        root.put("data", data);
        return root.toString();
    }

    /** Exactly MainActivity.readBackup's body, minus the Uri. */
    static int readBackup(MapStore dst, String text) throws Exception {
        JSONObject root = new JSONObject(text);
        if (!"hadouta".equals(root.optString("app"))) throw new IllegalStateException("wrong app tag");
        JSONObject data = root.optJSONObject("data");
        if (data == null) throw new IllegalStateException("empty file");
        Iterator<String> it = data.keys();
        int n = 0;
        while (it.hasNext()) { String k = it.next(); dst.set(k, data.optString(k)); n++; }
        return n;
    }

    public static void main(String[] a) throws Exception {
        String taleJson = "{\"id\":\"u1\",\"title\":\"MYSTORY77\",\"hook\":\"x\",\"style\":\"night\",\"start\":\"s1\","
                + "\"scenes\":[{\"id\":\"s1\",\"text\":\"SCENE_ONE_LINE\",\"choices\":[],\"targets\":[]}]}";

        MapStore src = new MapStore();
        App app1 = new App(src);
        app1.library.add(Tale.fromJson(taleJson));
        app1.saveLibrary();
        check("saveLibrary wrote tales", String.valueOf(src.get("tales", "")).contains("MYSTORY77"),
                "tales.len=" + src.get("tales", "").length());

        String backup = writeBackup(src);
        check("backup is not empty data", !backup.contains("\"data\":{}"), "len=" + backup.length());

        MapStore dst = new MapStore();
        int n = readBackup(dst, backup);
        check("readBackup restored keys", n > 0, "keys=" + n + " " + dst.m.keySet());

        App app2 = new App(dst);
        Tale found = null;
        for (Tale t : app2.library) if ("MYSTORY77".equals(t.title)) found = t;
        check("library after restore has MYSTORY77", found != null, "library=" + app2.library.size());
        if (found != null) {
            Tale.Scene s1 = found.scenes.get("s1");
            check("scene text survived", s1 != null && "SCENE_ONE_LINE".equals(s1.text),
                    "scenes=" + found.scenes.size() + " keys=" + found.scenes.keySet());
            check("tale id survived", "u1".equals(found.id), "id=" + found.id);
        }

        // the real empty backup the device produced after pm clear
        MapStore empty = new MapStore();
        String emptyBackup = writeBackup(empty);
        check("empty store produces data:{}", emptyBackup.contains("\"data\":{}"), emptyBackup);
        MapStore dst2 = new MapStore();
        int n2 = readBackup(dst2, emptyBackup);
        App app3 = new App(dst2);
        int userTales = 0;
        for (Tale t : app3.library) if (!t.builtin) userTales++;
        check("empty backup restores nothing", userTales == 0, "keys=" + n2 + " userTales=" + userTales);

        System.out.println(fails == 0 ? "RESULT PASS" : "RESULT FAIL " + fails);
        System.exit(fails == 0 ? 0 : 1);
    }
}
