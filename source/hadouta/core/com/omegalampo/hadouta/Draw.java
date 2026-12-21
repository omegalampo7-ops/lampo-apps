package com.omegalampo.hadouta;

import java.util.ArrayList;
import java.util.List;

/** Every screen of حدوتة, drawn through the shared painter. */
public final class Draw {
    private static final float PAD = 18;
    private static final int PER_PAGE = 4;

    private Draw() {}

    public static void render(App a, P p) {
        a.clearHot();
        p.rect(0, 0, p.W(), p.H(), Theme.BG);
        switch (a.screen) {
            case App.READ: read(a, p); break;
            case App.END: end(a, p); break;
            case App.ABOUT: about(a, p); break;
            case App.EDIT: edit(a, p); break;
            case App.SCENE: scene(a, p); break;
            case App.PICK: pick(a, p); break;
            default: home(a, p); break;
        }
    }

    // ---------------------------------------------------------------- pieces
    static void card(P p, float l, float t, float r, float b) {
        p.rrect(l, t, r, b, 20, Theme.CARD);
        p.rrectStroke(l, t, r, b, 20, 1.2f, Theme.STROKE);
    }

    static void btn(App a, P p, String id, float l, float t, float r, float b,
                    String label, float size, int fill, int text) {
        p.rrect(l, t, r, b, 14, fill);
        p.text(label, (l + r) / 2f, (t + b) / 2f + size * 0.36f, size, Theme.SEMI, text, 1);
        a.hot(id, l, t, r, b);
    }

    static List<String> wrap(P p, String text, float size, int weight, float maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (word.isEmpty()) continue;
            // punctuation never starts a line: glue it to the word before it
            boolean punct = true;
            for (int i = 0; i < word.length(); i++) {
                if (Character.isLetterOrDigit(word.charAt(i))) { punct = false; break; }
            }
            if (punct) {
                if (line.length() > 0) line.append(word);
                continue;
            }
            String test = line.length() == 0 ? word : line + " " + word;
            if (p.measure(test, size, weight) > maxW && line.length() > 0) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(test);
            }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    static float para(P p, String text, float right, float top, float size, int weight,
                      int color, float maxW, float lineH) {
        float y = top;
        for (String s : wrap(p, text, size, weight, maxW)) {
            p.text(s, right, y, size, weight, color, 2);
            y += lineH;
        }
        return y;
    }

    static String shortText(String s, int max) {
        if (s == null) return "";
        s = s.trim();
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    public static String endingWord(int n) {
        if (n == 0) return "لسه من غير نهايات";
        if (n == 1) return "نهاية واحدة";
        if (n == 2) return "نهايتين";
        if (n <= 10) return App.digits(Integer.toString(n)) + " نهايات";
        return App.digits(Integer.toString(n)) + " نهاية";
    }

    public static String progressText(int f, int total) {
        if (f == 0) return "لسه ماوصلتش ولا نهاية";
        return "وصلت " + App.digits(Integer.toString(f)) + " من " + endingWord(total);
    }

    // --------------------------------------------------------------- library
    static void home(App a, P p) {
        float w = p.W(), right = w - PAD, left = PAD;
        p.text("حدوتة", right, 62, 30, Theme.BOLD, Theme.TXT, 2);
        p.text("حكايات بتتفرّع، وانت اللي بتكتبها", right, 88, 12, Theme.REG, Theme.DIM, 2);

        float y = 104;
        int shown = 0;
        for (int i = 0; i < a.library.size() && shown < 3; i++, shown++) {
            Tale t = a.library.get(i);
            card(p, left, y, right, y + 96);
            p.text(shortText(t.title, 22), right - 14, y + 26, 17, Theme.BOLD, Theme.TXT, 2);
            p.text(endingWord(t.endingCount()) + "، " + App.digits(Integer.toString(t.scenes.size())) + " مشهد",
                    right - 14, y + 48, 11, Theme.REG, Theme.DIM, 2);
            int f = a.foundCount(t);
            p.text(f == 0 ? "لسه مابدأتهاش" : "وصلت " + App.digits(Integer.toString(f)) + " منها",
                    right - 14, y + 66, 11, Theme.SEMI, Theme.ACCENT, 2);
            btn(a, p, "read" + i, left + 12, y + 52, left + 92, y + 86, "اقرا", 13,
                    Theme.ACCENT, 0xFF241A02);
            btn(a, p, "edit" + i, left + 100, y + 52, left + 188, y + 86, "عدّل", 13,
                    Theme.CARD2, Theme.TXT);
            y += 106;
        }

        // one tale leaves half the screen empty: say something useful there instead of nothing
        if (a.library.size() == 1) {
            p.text("عندك حكاية واحدة.", w / 2f, y + 42, 14, Theme.SEMI, Theme.DIM, 1);
            p.text("اضغط 'حكاية جديدة' وتكتب واحدة تانية.", w / 2f, y + 66, 12, Theme.REG, Theme.DIM, 1);
            int scenes = 0, opened = 0;
            for (Tale t : a.library) { scenes += t.scenes.size(); opened += a.foundCount(t); }
            String count = App.digits(Integer.toString(scenes)) + " مشهد"
                    + " - " + (opened == 0 ? "لسه مافتحتش نهاية"
                                            : App.digits(Integer.toString(opened)) + " نهاية فتحتها");
            p.text(count, w / 2f, y + 94, 12, Theme.SEMI, Theme.ACCENT, 1);
            btn(a, p, "newtale", w / 2f - 108, y + 114, w / 2f + 108, y + 158, "ابدأ حكاية جديدة", 13,
                    Theme.CARD2, Theme.TXT);
        }
        float by = p.H() - 132;
        btn(a, p, "newtale", left, by, right, by + 52, "حكاية جديدة", 17,
                Theme.ACCENT, 0xFF241A02);
        btn(a, p, "about", left, by + 64, right, by + 112, "عن التطبيق والشروط", 13,
                Theme.CARD, Theme.TXT);
    }

    // ---------------------------------------------------------------- reader
    static void read(App a, P p) {
        float w = p.W(), right = w - PAD, left = PAD;
        Tale.Scene n = a.current();
        if (n == null) { a.screen = App.HOME; return; }

        btn(a, p, "back", right - 84, 28, right, 62, "رجوع", 12, Theme.CARD, Theme.DIM);
        p.text(shortText(a.tale.title, 12), left, 50, 14, Theme.SEMI, Theme.DIM, 0);
        if (!n.character.isEmpty()) {
            // centred between the tale title and the back button, never under it
            p.text(shortText(n.character, 16), w / 2f, 50, 13, Theme.SEMI, Theme.ACCENT, 1);
        }

        // Story page: the scene sits in the middle of the page, choices follow it directly.
        float size = 20, lineH = 36, cx = w / 2f;
        List<String> lines = wrap(p, n.text, size, Theme.REG, right - left - 6);
        float blockH = lines.size() * lineH;
        float bh = 54, gap = 10;
        float choicesH = n.choices.size() * (bh + gap);
        // centre the whole page block (scene + speak + choices), not just the text
        float totalH = blockH + 40 + 32 + choicesH;
        float areaTop = 96, areaBot = p.H() - 28;
        float top = areaTop + Math.max(0, (areaBot - areaTop - totalH) / 2f);
        if (top + blockH > areaBot - choicesH) top = Math.max(areaTop, areaBot - choicesH - blockH);
        float y = top;
        for (String s : lines) {
            p.text(s, cx, y, size, Theme.REG, Theme.TXT, 1);
            y += lineH;
        }

        btn(a, p, "speak", cx - 44, y - 4, cx + 44, y + 28, "اسمع", 12, Theme.CARD, Theme.ACCENT);

        float by = y + 40;
        for (int i = 0; i < n.choices.size(); i++) {
            btn(a, p, "choose:" + i, left, by, right, by + bh, n.choices.get(i), 15,
                    Theme.CARD2, Theme.TXT);
            by += bh + gap;
        }
    }

    // ------------------------------------------------------------------- end
    static void end(App a, P p) {
        float w = p.W(), right = w - PAD, left = PAD;
        Tale.Scene n = a.current();
        if (n == null) { a.screen = App.HOME; return; }

        p.text("نهاية", right, 84, 13, Theme.SEMI, Theme.DIM, 2);
        p.text(n.endingName, right, 126, 26, Theme.BOLD, Theme.ACCENT, 2);
        float y = para(p, n.text, right, 164, 15, Theme.REG, Theme.TXT, right - left, 26);

        int f = a.foundCount(a.tale);
        int total = a.tale.endingCount();
        p.text(progressText(f, total), right, y + 20, 12, Theme.SEMI, Theme.DIM, 2);

        // ending marks: one dot per ending in the tale, filled for the ones already found
        float cx = w / 2f, cy = p.H() * 0.47f;
        // a small lantern so the page reads as finished, not cut off
        p.ring(cx, cy - 30, 9, 2.5f, Theme.STROKE);
        p.rrect(cx - 24, cy - 16, cx + 24, cy + 24, 8, Theme.CARD2);
        p.circle(cx, cy + 4, 11, Theme.ACCENT_D);
        p.circle(cx, cy + 4, 5, Theme.ACCENT);
        p.rect(cx - 17, cy + 24, cx + 17, cy + 29, Theme.STROKE);

        float dotR = 5, dotGap = 26, dy = cy + 66;
        float sx = cx - ((Math.max(total, 1) - 1) * dotGap) / 2f;
        for (int i = 0; i < total; i++) {
            float dx = sx + i * dotGap;
            if (i < f) p.circle(dx, dy, dotR, Theme.ACCENT);
            else p.ring(dx, dy, dotR, 1.4f, Theme.STROKE);
        }
        String hint = f >= total ? "جمعت كل النهايات" : "جرّب طريق تاني توصل لنهاية جديدة";
        p.text(hint, cx, dy + 30, 11, Theme.REG, Theme.DIM, 1);

        btn(a, p, "again", left, p.H() - 126, right, p.H() - 72, "اقراها تاني", 16,
                Theme.ACCENT, 0xFF241A02);
        btn(a, p, "home", left, p.H() - 62, right, p.H() - 18, "الحكايات", 14, Theme.CARD, Theme.TXT);
    }

    // ------------------------------------------------------------------ edit
    static void edit(App a, P p) {
        float w = p.W(), right = w - PAD, left = PAD;
        if (a.editing == null) { a.screen = App.HOME; return; }
        btn(a, p, "back", right - 84, 28, right, 62, "رجوع", 12, Theme.CARD, Theme.DIM);
        p.text("مشاهد: " + shortText(a.editing.title, 16), right - 92, 52, 17, Theme.BOLD, Theme.TXT, 2);

        List<Tale.Scene> all = new ArrayList<>(a.editing.scenes.values());
        int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
        if (a.editPage >= pages) a.editPage = pages - 1;
        int from = a.editPage * PER_PAGE;
        float y = 80;
        for (int i = from; i < Math.min(all.size(), from + PER_PAGE); i++) {
            Tale.Scene s = all.get(i);
            card(p, left, y, right, y + 74);
            p.text(shortText(s.text, 46), right - 14, y + 26, 13, Theme.REG, Theme.TXT, 2);
            String meta = s.ending ? "نهاية: " + shortText(s.endingName, 14)
                    : App.digits(Integer.toString(s.choices.size())) + " اختيار";
            if (s.id.equals(a.editing.start)) meta = "البداية، " + meta;
        p.text(meta, right - 14, y + 48, 11, Theme.REG, Theme.DIM, 2);
            btn(a, p, "scene:" + s.id, left + 12, y + 22, left + 92, y + 56, "افتح", 12,
                    Theme.CARD2, Theme.TXT);
            y += 82;
        }
        if (pages > 1) {
            btn(a, p, "editprev", left, y + 4, left + 90, y + 40, "السابق", 12, Theme.CARD, Theme.DIM);
            p.text(App.digits(Integer.toString(a.editPage + 1)) + " / " + App.digits(Integer.toString(pages)),
                    w / 2f, y + 28, 12, Theme.REG, Theme.DIM, 1);
            btn(a, p, "editnext", right - 90, y + 4, right, y + 40, "التالي", 12, Theme.CARD, Theme.TXT);
            y += 46;
        }
        btn(a, p, "addscene", left, p.H() - 122, right, p.H() - 70, "مشهد جديد", 16,
                Theme.ACCENT, 0xFF241A02);
        btn(a, p, "playfrom", left, p.H() - 62, right - 112, p.H() - 18, "اقرا من الأول", 13,
                Theme.CARD, Theme.TXT);
        btn(a, p, "deltale", right - 104, p.H() - 62, right, p.H() - 18, "امسح الحكاية", 11,
                Theme.CARD, Theme.RED);
    }

    // ----------------------------------------------------------------- scene
    static void scene(App a, P p) {
        float w = p.W(), right = w - PAD, left = PAD;
        Tale.Scene s = a.editCurrent();
        if (s == null) { a.screen = App.EDIT; return; }

        btn(a, p, "back", right - 84, 28, right, 62, "رجوع", 12, Theme.CARD, Theme.DIM);
        p.text(s.ending ? "مشهد نهاية" : "مشهد", right - 92, 52, 15, Theme.SEMI, Theme.DIM, 2);

        float y = para(p, s.text, right, 84, 14, Theme.REG, Theme.TXT, right - left, 24);

        btn(a, p, "edittex", left, y + 6, left + 110, y + 40, "عدّل النص", 12, Theme.CARD2, Theme.TXT);
        btn(a, p, "editwho", left + 118, y + 6, left + 228, y + 40,
                s.character.isEmpty() ? "مين بيتكلم؟" : shortText(s.character, 10), 12, Theme.CARD2, Theme.ACCENT);
        btn(a, p, "speak", left + 236, y + 6, left + 300, y + 40, "اسمع", 12, Theme.CARD, Theme.ACCENT);
        y += 50;

        btn(a, p, "pickimage", left, y, left + 96, y + 36, s.image.isEmpty() ? "صورة" : "صورة موجودة", 12,
                Theme.CARD, s.image.isEmpty() ? Theme.DIM : Theme.ACCENT);
        btn(a, p, "pickaudio", left + 104, y, left + 196, y + 36, s.audio.isEmpty() ? "صوت" : "صوت موجود", 12,
                Theme.CARD, s.audio.isEmpty() ? Theme.DIM : Theme.ACCENT);
        btn(a, p, "style", left + 204, y, right, y + 36, "ستايل: " + styleName(a.editing.style), 12,
                Theme.CARD, Theme.TXT);
        y += 48;

        p.text(s.ending ? "النهاية: " + s.endingName : "الاختيارات", right, y + 12, 13, Theme.SEMI, Theme.TXT, 2);
        y += 22;
        for (int i = 0; i < s.choices.size(); i++) {
            Tale.Scene tgt = a.editing.scene(s.targets.get(i));
            card(p, left, y, right, y + 50);
            p.text(shortText(s.choices.get(i), 30), right - 12, y + 20, 12, Theme.REG, Theme.TXT, 2);
            p.text("يودي على: " + (tgt == null ? "؟" : shortText(tgt.ending ? "نهاية: " + tgt.endingName : tgt.text, 22)),
                    right - 12, y + 38, 10, Theme.REG, Theme.DIM, 2);
            btn(a, p, "choice:" + i, left + 8, y + 10, left + 78, y + 40, "عدّل", 11, Theme.CARD2, Theme.TXT);
            y += 56;
        }

        float by = y + 10;
        if (!s.ending && s.choices.size() < 4) {
            btn(a, p, "addchoice", left, by, right, by + 40, "ضيف اختيار", 13, Theme.ACCENT, 0xFF241A02);
            by += 46;
        }
        if (!s.choices.isEmpty()) {
            btn(a, p, "delchoice", left, by, left + 150, by + 34, "امسح آخر اختيار", 11, Theme.CARD, Theme.DIM);
        }
        btn(a, p, "toggleend", left + 158, by, right, by + 34,
                s.ending ? "شيل علامة النهاية" : "خليها نهاية", 11, Theme.CARD, Theme.ACCENT);
        by += 40;
        btn(a, p, "delscene", left, by, left + 110, by + 34, "امسح المشهد", 11, Theme.CARD, Theme.RED);
        btn(a, p, "playfrom", left + 118, by, right, by + 34, "اقرا من هنا", 12, Theme.ACCENT, 0xFF241A02);
    }

    static String styleName(String s) {
        if ("warm".equals(s)) return "دافي";
        if ("paper".equals(s)) return "ورق";
        return "ليل";
    }

    // ------------------------------------------------------------------ pick
    static void pick(App a, P p) {
        float w = p.W(), right = w - PAD, left = PAD;
        if (a.editing == null) { a.screen = App.HOME; return; }
        btn(a, p, "back", right - 84, 28, right, 62, "رجوع", 12, Theme.CARD, Theme.DIM);
        p.text("الاختيار يودي فين؟", right - 92, 52, 16, Theme.BOLD, Theme.TXT, 2);
        if (a.pendingChoiceLabel != null) {
        p.text(shortText(a.pendingChoiceLabel, 30), right, 76, 12, Theme.REG, Theme.DIM, 2);
        }

        List<Tale.Scene> all = new ArrayList<>(a.editing.scenes.values());
        int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
        if (a.pickPage >= pages) a.pickPage = pages - 1;
        int from = a.pickPage * PER_PAGE;
        float y = 96;
        for (int i = from; i < Math.min(all.size(), from + PER_PAGE); i++) {
            Tale.Scene s = all.get(i);
            btn(a, p, "target:" + s.id, left, y, right, y + 52,
                    shortText(s.ending ? "نهاية: " + s.endingName : s.text, 34), 12, Theme.CARD2, Theme.TXT);
            y += 58;
        }
        if (pages > 1) {
            btn(a, p, "pickprev", left, y + 2, left + 90, y + 38, "السابق", 12, Theme.CARD, Theme.DIM);
            p.text(App.digits(Integer.toString(a.pickPage + 1)) + " / " + App.digits(Integer.toString(pages)),
                    w / 2f, y + 26, 12, Theme.REG, Theme.DIM, 1);
            btn(a, p, "picknext", right - 90, y + 2, right, y + 38, "التالي", 12, Theme.CARD, Theme.TXT);
            y += 44;
        }
        float by = y + 12;
        btn(a, p, "newtarget", left, by, right, by + 48, "مشهد جديد يودي عليه", 14,
                Theme.ACCENT, 0xFF241A02);
        btn(a, p, "newending", left, by + 58, right, by + 100, "نهاية جديدة", 14, Theme.CARD, Theme.ACCENT);
    }

    // ----------------------------------------------------------------- about
    static void about(App a, P p) {
        float w = p.W(), right = w - PAD, left = PAD;
        btn(a, p, "home", right - 84, 28, right, 62, "رجوع", 12, Theme.CARD, Theme.DIM);
        p.text("عن التطبيق", right - 92, 58, 20, Theme.BOLD, Theme.TXT, 2);

        card(p, left, 82, right, 170);
        p.text("حدوتة", right - 16, 118, 22, Theme.BOLD, Theme.TXT, 2);
        if (a.version != null && a.version.length() > 0)
            p.text("الإصدار " + App.digits(a.version), right - 16, 144, 11, Theme.REG, Theme.DIM, 2);
        p.text("مصنع حكايات: انت اللي بتكتبها.", right - 16, 160, 11, Theme.REG, Theme.DIM, 2);

        float y = para(p, "حدوتة بيسيبك تالف حكايتك: تكتب المشهد، تضيف اختيارات، وكل اختيار يودي لمشهد انت كاتبه. الحكايات بتتحفظ على تليفونك.",
                right, 196, 12, Theme.REG, Theme.DIM, right - left, 21);
        y = para(p, "الخصوصية: مفيش حساب، وحكاياتك بتتحفظ على تليفونك. الإنترنت بيتستخدم للإعلان بس.",
                right, y + 12, 12, Theme.REG, Theme.DIM, right - left, 21);
        y = para(p, "الحقوق: التطبيق واسمه وتصميمه وكوده ملك لامبو آبس. ممنوع نسخ التطبيق أو تعديله أو توزيعه من غير إذن مكتوب. باستخدامك التطبيق انت موافق على الشروط دي.",
                right, y + 12, 12, Theme.REG, Theme.DIM, right - left, 21);
        btn(a, p, "export", right - 200, p.H() - 150, right, p.H() - 106, "صدّر نسخة احتياطية", 12, Theme.CARD, Theme.TXT);
        btn(a, p, "import", right - 200, p.H() - 100, right, p.H() - 56, "استورد نسخة", 12, Theme.CARD, Theme.TXT);
        p.text("حقوق النشر 2026 لامبو آبس", right, p.H() - 26, 11, Theme.REG, Theme.DIM, 2);
    }
}
