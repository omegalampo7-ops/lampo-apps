package com.omegalampo.hadouta.preview;

import com.omegalampo.hadouta.*;
import java.util.*;

/** Audits the story graph: every choice target exists, every ending is reachable, no dead ends. */
public class Graph {
    static class MapStore implements Store {
        final Map<String,String> m = new HashMap<>();
        public String get(String k,String d){String v=m.get(k);return v==null?d:v;}
        public void set(String k,String v){m.put(k,v);}
    }

    public static void main(String[] a) {
        App app = new App(new MapStore());
        for (Tale t : app.library) audit(t);
    }

    static void audit(Tale t) {
        System.out.println("TALE " + t.id + "  title=" + t.title + "  scenes=" + t.scenes.size()
                + "  endings=" + t.endingCount() + "  reachable()=" + t.reachable()
                + "  start=" + t.start);
        List<String> problems = t.problems();
        System.out.println("  problems=" + (problems.isEmpty() ? "none" : problems));

        int badTargets = 0, deadEnds = 0, selfLoops = 0;
        for (Tale.Scene s : t.scenes.values()) {
            if (s.choices.size() != s.targets.size())
                System.out.println("  MISMATCH choices/targets in " + s.id + " " + s.choices.size() + "/" + s.targets.size());
            for (int i = 0; i < s.targets.size(); i++) {
                String tg = s.targets.get(i);
                if (t.scene(tg) == null) { badTargets++; System.out.println("  BAD TARGET " + s.id + " -> " + tg); }
                if (tg.equals(s.id)) selfLoops++;
            }
            if (!s.ending && s.choices.isEmpty()) { deadEnds++; System.out.println("  DEAD END " + s.id); }
        }

        // reachability from start, and which endings can be reached
        Set<String> seen = new HashSet<>();
        Deque<String> st = new ArrayDeque<>();
        st.push(t.start); 
        while (!st.isEmpty()) {
            String id = st.pop();
            if (!seen.add(id)) continue;
            Tale.Scene s = t.scene(id);
            if (s == null) continue;
            for (String tg : s.targets) if (t.scene(tg) != null) st.push(tg);
        }
        List<String> unreachable = new ArrayList<>();
        for (String id : t.scenes.keySet()) if (!seen.contains(id)) unreachable.add(id);
        List<String> endingsSeen = new ArrayList<>();
        for (Tale.Scene s : t.scenes.values()) if (s.ending && seen.contains(s.id)) endingsSeen.add(s.endingName.isEmpty() ? s.id : s.endingName);
        List<String> endingsUnreachable = new ArrayList<>();
        for (Tale.Scene s : t.scenes.values()) if (s.ending && !seen.contains(s.id)) endingsUnreachable.add(s.id);

        System.out.println("  reachable scenes=" + seen.size() + "/" + t.scenes.size()
                + "  unreachable=" + (unreachable.isEmpty() ? "none" : unreachable));
        System.out.println("  endings reachable=" + endingsSeen);
        System.out.println("  endings UNREACHABLE=" + (endingsUnreachable.isEmpty() ? "none" : endingsUnreachable));
        System.out.println("  badTargets=" + badTargets + "  deadEnds=" + deadEnds + "  selfLoops=" + selfLoops);
    }
}
