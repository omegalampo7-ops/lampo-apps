package com.omegalampo.hadouta;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A branching tale: nodes with choices, endings with a name. */
public final class Story {
    public static final class Node {
        public final String id, text, ending;
        public final List<String> choices = new ArrayList<>();
        public final List<String> targets = new ArrayList<>();
        Node(String id, String text, String ending) { this.id = id; this.text = text; this.ending = ending; }
        public boolean isEnding() { return ending != null; }
    }

    public final String id, title, hook;
    public final Map<String, Node> nodes = new LinkedHashMap<>();
    public final String start;

    private Story(String id, String title, String hook, String start) {
        this.id = id; this.title = title; this.hook = hook; this.start = start;
    }

    public Node node(String nodeId) { return nodes.get(nodeId); }
    public int endingCount() {
        int n = 0;
        for (Node x : nodes.values()) if (x.isEnding()) n++;
        return n;
    }

    // ---------------------------------------------------------------- builder
    private static final class B {
        final Story s;
        B(Story s) { this.s = s; }
        B n(String id, String text) { s.nodes.put(id, new Node(id, text, null)); return this; }
        B e(String id, String name, String text) { s.nodes.put(id, new Node(id, text, name)); return this; }
        B c(String from, String label, String to) {
            Node n = s.nodes.get(from);
            if (n == null) throw new IllegalStateException("no node " + from);
            n.choices.add(label);
            n.targets.add(to);
            return this;
        }
        Story done() { return s; }
    }

    // ------------------------------------------------------------------ tales
    public static Story fanous() {
        Story st = new Story("fanous", "الفانوس", "حكاية في حارة ضيقة، آخر الليل", "n0");
        B b = new B(st);
        b.n("n0", "آخر الليل، في حارة ضيقة، لقيت فانوس نحاسي مطفّي على السلم. الباب اللي جنبه مفتوح نص فتحة، ومن جوه صوت واطي بيقول: «ادخل يا ولد، النور عندك.»")
         .c("n0", "أدخل من الباب", "n1")
         .c("n0", "أشعل الفانوس الأول", "n2")
         .c("n0", "أسيب الفانوس وأمشي", "e_walk")

         .n("n1", "دخلت. الأوضة فيها مرايا كتير، وكل مراية بتوريك وش مختلف. واحدة منهم بتبتسملك.")
         .c("n1", "أكلّم المراية", "n3")
         .c("n1", "أكسر المراية", "e_break")

         .n("n2", "شعلت الفانوس. النور وقع على الحيطة، والحيطة اتفتحت زي ستارة، وطلع منها درج بينزل تحت.")
         .c("n2", "أنزل الدرج", "n4")
         .c("n2", "أقفل الفانوس وأجري", "e_walk")

         .n("n3", "المراية قالت: «أنا اللي فاضل من حدوتة قديمة. عايز تسمعها؟» قلت آه. حكيت، وأنا سامع نفسي في كل كلمة.")
         .c("n3", "أسمع للآخر", "e_teller")
         .c("n3", "أسألها هي مين", "n5")

         .n("n4", "تحت في السرداب: صندوق خشب مقفول، وجنبه مفتاح، وجنبه كمان ورقة مكتوب عليها «اللي يفتح، يفتح على مسؤوليته».")
         .c("n4", "أفتح الصندوق", "n6")
         .c("n4", "آخد الورقة وأسيب الصندوق", "e_paper")

         .n("n5", "«أنا الحكاية اللي اتنسيت،» قالت. «كل حد سمعها، سمعها ناقصة.» ومدّت إيدها ناحية الفانوس.")
         .c("n5", "أديهالها الفانوس", "e_teller")
         .c("n5", "أسحب الفانوس وأطلع", "e_walk")

         .n("n6", "فتحت الصندوق. جواه فانوس تاني، أصغر، ولسه شغال. والنور اللي طالع منه كان دافي زي نور البيت.")
         .c("n6", "آخده وأطلع", "e_lamp")
         .c("n6", "أطفيه وأقفل الصندوق", "e_paper")

         .e("e_walk", "اللي مشي", "مشيت. الحارة رجعت ساكتة، والباب اتقفل لوحده. الصبح سألت عليهم، محدش عرف حاجة.")
         .e("e_break", "الكسر", "كسرت المراية. سبع سنين حظ مش مظبوط، وحكاية مبقتش تتقال.")
         .e("e_teller", "الحكّاء", "قعدت أسمع لحد الفجر. طلعت من البيت وأنا حافظ حدوتة كاملة، ومحدش صدّقني.")
         .e("e_paper", "شايل الحكاية", "خدت الورقة وطلعت. مكتوب فيها: «اللي يقرا، يبقى شايل الحكاية.» وبقيت شايلها.")
         .e("e_lamp", "النور", "طلعت والفانوس الصغير في جيبك. من يومها، أي حدوتة تحكيها، حد يفتكرها معاك.");
        return b.done();
    }

    public static List<Story> all() {
        List<Story> list = new ArrayList<>();
        list.add(fanous());
        return list;
    }
}
