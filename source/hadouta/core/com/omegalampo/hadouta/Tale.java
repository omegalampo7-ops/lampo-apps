package com.omegalampo.hadouta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** An editable tale: scenes, choices that jump between them, and endings. */
public final class Tale {
    public static final class Scene {
        public String id = "";
        public String text = "";
        public String character = "";
        public String image = "";
        public String audio = "";
        public String endingName = "";
        public final List<String> choices = new ArrayList<>();
        public final List<String> targets = new ArrayList<>();
        public boolean ending;
        public boolean isEnding() { return ending; }
    }

    public String id = "";
    public String title = "";
    public String hook = "";
    public String style = "night";
    public String start = "";
    public boolean builtin;
    public final LinkedHashMap<String, Scene> scenes = new LinkedHashMap<>();

    public Scene scene(String sid) { return scenes.get(sid); }

    public int endingCount() {
        int n = 0;
        for (Scene s : scenes.values()) if (s.ending) n++;
        return n;
    }

    public String newSceneId() {
        int i = 1;
        while (scenes.containsKey("s" + i)) i++;
        return "s" + i;
    }

    // ------------------------------------------------------------------- json
    public String toJson() {
        StringBuilder b = new StringBuilder();
        b.append("{\"id\":").append(Json.esc(id))
         .append(",\"title\":").append(Json.esc(title))
         .append(",\"hook\":").append(Json.esc(hook))
         .append(",\"style\":").append(Json.esc(style))
         .append(",\"start\":").append(Json.esc(start))
         .append(",\"scenes\":[");
        boolean first = true;
        for (Scene s : scenes.values()) {
            if (!first) b.append(',');
            first = false;
            b.append("{\"id\":").append(Json.esc(s.id))
             .append(",\"text\":").append(Json.esc(s.text))
             .append(",\"character\":").append(Json.esc(s.character))
             .append(",\"image\":").append(Json.esc(s.image))
             .append(",\"audio\":").append(Json.esc(s.audio))
             .append(",\"ending\":").append(s.ending)
             .append(",\"endingName\":").append(Json.esc(s.endingName))
             .append(",\"choices\":[");
            for (int i = 0; i < s.choices.size(); i++) {
                if (i > 0) b.append(',');
                b.append(Json.esc(s.choices.get(i)));
            }
            b.append("],\"targets\":[");
            for (int i = 0; i < s.targets.size(); i++) {
                if (i > 0) b.append(',');
                b.append(Json.esc(s.targets.get(i)));
            }
            b.append("]}");
        }
        return b.append("]}").toString();
    }

    @SuppressWarnings("unchecked")
    public static Tale fromJson(String json) {
        Map<String, Object> m = (Map<String, Object>) Json.parse(json);
        Tale t = new Tale();
        t.id = str(m, "id");
        t.title = str(m, "title");
        t.hook = str(m, "hook");
        t.style = m.containsKey("style") ? str(m, "style") : "night";
        t.start = str(m, "start");
        List<Object> arr = (List<Object>) m.get("scenes");
        if (arr != null) for (Object o : arr) {
            Map<String, Object> sm = (Map<String, Object>) o;
            Scene s = new Scene();
            s.id = str(sm, "id");
            s.text = str(sm, "text");
            s.character = str(sm, "character");
            s.image = str(sm, "image");
            s.audio = str(sm, "audio");
            s.ending = Boolean.TRUE.equals(sm.get("ending"));
            s.endingName = str(sm, "endingName");
            List<Object> cs = (List<Object>) sm.get("choices");
            if (cs != null) for (Object c : cs) s.choices.add(String.valueOf(c));
            List<Object> ts = (List<Object>) sm.get("targets");
            if (ts != null) for (Object c : ts) s.targets.add(String.valueOf(c));
            t.scenes.put(s.id, s);
        }
        return t;
    }

    private static String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? "" : String.valueOf(v);
    }

    // -------------------------------------------------------------- validation
    /** Every problem that would break the tale when read. Empty means it reads cleanly. */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (title.trim().isEmpty()) out.add("الحكاية من غير اسم");
        if (scenes.isEmpty()) out.add("مفيش مشاهد");
        if (!scenes.containsKey(start)) out.add("مشهد البداية مش موجود");
        for (Scene s : scenes.values()) {
            if (!s.ending && s.choices.isEmpty()) out.add("مشهد من غير اختيارات: " + s.id);
            if (s.choices.size() != s.targets.size()) out.add("اختيار من غير هدف: " + s.id);
            for (String t : s.targets) if (!scenes.containsKey(t)) out.add("هدف مش موجود: " + t);
            if (s.ending && s.endingName.trim().isEmpty()) out.add("نهاية من غير اسم: " + s.id);
        }
        return out;
    }

    /** Nodes you can actually reach by reading from the start. */
    public int reachable() {
        if (!scenes.containsKey(start)) return 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<String> q = new java.util.ArrayDeque<>();
        q.add(start);
        seen.add(start);
        while (!q.isEmpty()) {
            Scene s = scenes.get(q.poll());
            if (s == null) continue;
            for (String t : s.targets) if (seen.add(t)) q.add(t);
        }
        return seen.size();
    }

    // ---------------------------------------------------------------- builtin
    /** The tale that ships with the app. Written as data, so the same reader loads it. */
    public static Tale builtin() {
        Tale t = fromJson(BUILTIN_JSON);
        t.builtin = true;
        return t;
    }

    private static final String BUILTIN_JSON =
        "{\"id\":\"fanous\",\"title\":\"الفانوس\",\"hook\":\"حكاية في حارة ضيقة، آخر الليل\",\"style\":\"night\",\"start\":\"n0\",\"scenes\":["
      + "{\"id\":\"n0\",\"text\":\"آخر الليل، في حارة ضيقة، لقيت فانوس نحاسي مطفّي على السلم. الباب اللي جنبه مفتوح نص فتحة، ومن جوه صوت واطي بيقول: «ادخل يا ولد، النور عندك.»\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":false,\"endingName\":\"\",\"choices\":[\"أدخل من الباب\",\"أشعل الفانوس الأول\",\"أسيب الفانوس وأمشي\"],\"targets\":[\"n1\",\"n2\",\"e_walk\"]},"
      + "{\"id\":\"n1\",\"text\":\"دخلت. الأوضة فيها مرايا كتير، وكل مراية بتوريك وش مختلف. واحدة منهم بتبتسملك.\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":false,\"endingName\":\"\",\"choices\":[\"أكلّم المراية\",\"أكسر المراية\"],\"targets\":[\"n3\",\"e_break\"]},"
      + "{\"id\":\"n2\",\"text\":\"شعلت الفانوس. النور وقع على الحيطة، والحيطة اتفتحت زي ستارة، وطلع منها درج بينزل تحت.\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":false,\"endingName\":\"\",\"choices\":[\"أنزل الدرج\",\"أقفل الفانوس وأجري\"],\"targets\":[\"n4\",\"e_walk\"]},"
      + "{\"id\":\"n3\",\"text\":\"المراية قالت: «أنا اللي فاضل من حدوتة قديمة. عايز تسمعها؟» قلت آه. حكيت، وأنا سامع نفسي في كل كلمة.\",\"character\":\"المراية\",\"image\":\"\",\"audio\":\"\",\"ending\":false,\"endingName\":\"\",\"choices\":[\"أسمع للآخر\",\"أسألها هي مين\"],\"targets\":[\"e_teller\",\"n5\"]},"
      + "{\"id\":\"n4\",\"text\":\"تحت في السرداب: صندوق خشب مقفول، وجنبه مفتاح، وجنبه كمان ورقة مكتوب عليها «اللي يفتح، يفتح على مسؤوليته».\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":false,\"endingName\":\"\",\"choices\":[\"أفتح الصندوق\",\"آخد الورقة وأسيب الصندوق\"],\"targets\":[\"n6\",\"e_paper\"]},"
      + "{\"id\":\"n5\",\"text\":\"«أنا الحكاية اللي اتنسيت،» قالت. «كل حد سمعها، سمعها ناقصة.» ومدّت إيدها ناحية الفانوس.\",\"character\":\"المراية\",\"image\":\"\",\"audio\":\"\",\"ending\":false,\"endingName\":\"\",\"choices\":[\"أديهالها الفانوس\",\"أسحب الفانوس وأطلع\"],\"targets\":[\"e_teller\",\"e_walk\"]},"
      + "{\"id\":\"n6\",\"text\":\"فتحت الصندوق. جواه فانوس تاني، أصغر، ولسه شغال. والنور اللي طالع منه كان دافي زي نور البيت.\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":false,\"endingName\":\"\",\"choices\":[\"آخده وأطلع\",\"أطفيه وأقفل الصندوق\"],\"targets\":[\"e_lamp\",\"e_paper\"]},"
      + "{\"id\":\"e_walk\",\"text\":\"مشيت. الحارة رجعت ساكتة، والباب اتقفل لوحده. الصبح سألت عليهم، محدش عرف حاجة.\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":true,\"endingName\":\"اللي مشي\",\"choices\":[],\"targets\":[]},"
      + "{\"id\":\"e_break\",\"text\":\"كسرت المراية. سبع سنين حظ مش مظبوط، وحكاية مبقتش تتقال.\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":true,\"endingName\":\"الكسر\",\"choices\":[],\"targets\":[]},"
      + "{\"id\":\"e_teller\",\"text\":\"قعدت أسمع لحد الفجر. طلعت من البيت وأنا حافظ حدوتة كاملة، ومحدش صدّقني.\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":true,\"endingName\":\"الحكّاء\",\"choices\":[],\"targets\":[]},"
      + "{\"id\":\"e_paper\",\"text\":\"خدت الورقة وطلعت. مكتوب فيها: «اللي يقرا، يبقى شايل الحكاية.» وبقيت شايلها.\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":true,\"endingName\":\"شايل الحكاية\",\"choices\":[],\"targets\":[]},"
      + "{\"id\":\"e_lamp\",\"text\":\"طلعت والفانوس الصغير في جيبك. من يومها، أي حدوتة تحكيها، حد يفتكرها معاك.\",\"character\":\"\",\"image\":\"\",\"audio\":\"\",\"ending\":true,\"endingName\":\"النور\",\"choices\":[],\"targets\":[]}"
      + "]}";
}
