package com.omegalampo.fakka;

/** Every screen of فكة, drawn through the shared painter. */
public final class Draw {

    static final float PAD = 18f;

    private Draw() {}

    // ---------- shared bits ----------
    static void bg(P p) {
        p.vgrad(0, 0, p.W(), p.H(), 0, Theme.BG2, Theme.BG);
        p.circle(p.W() * 0.92f, 210, 200, 0x0E34D08A);
    }

    static void card(P p, float l, float t, float r, float b, int fill) {
        p.rrect(l, t, r, b, 22, fill);
        p.rrectStroke(l, t, r, b, 22, 1.2f, Theme.STROKE);
    }

    static void hot(App a, String id, float l, float t, float r, float b) {
        a.hots.add(new App.Hot(id, l, t, r, b));
    }

    static void label(P p, String s, float x, float y, float size, int color, int align) {
        p.text(s, x, y, size, Theme.REG, color, align);
    }

    static void label(P p, String s, float x, float y, float size, int weight, int color, int align) {
        p.text(s, x, y, size, weight, color, align);
    }

    static void btn(P p, App a, String id, float l, float t, float r, float b,
                    String label, float size, int fill, int fill2, int ink, boolean border) {
        p.vgrad(l, t, r, b, 18, fill, fill2);
        if (border) p.rrectStroke(l, t, r, b, 18, 1.2f, Theme.STROKE);
        p.text(label, (l + r) / 2f, (t + b) / 2f + size * 0.36f, size, Theme.SEMI, ink, 1);
        hot(a, id, l, t, r, b);
    }

    static void pill(P p, App a, String id, float l, float t, float r, float b,
                     String label, float size, boolean on, int onColor) {
        p.rrect(l, t, r, b, (b - t) / 2f, on ? 0x332FD07A : Theme.CARD2);
        if (on) p.rrectStroke(l, t, r, b, (b - t) / 2f, 1.6f, onColor);
        else p.rrectStroke(l, t, r, b, (b - t) / 2f, 1.0f, Theme.STROKE);
        p.text(label, (l + r) / 2f, (t + b) / 2f + size * 0.36f, size, Theme.SEMI,
                on ? onColor : Theme.TXT, 1);
        hot(a, id, l, t, r, b);
    }

    static void backBtn(P p, App a, String id, float x, float y, int color) {
        p.circle(x, y, 19, Theme.CARD2);
        p.line(x - 6, y - 7, x + 2, y, 2.2f, color);
        p.line(x + 2, y, x - 6, y + 7, 2.2f, color);
        hot(a, id, x - 24, y - 24, x + 24, y + 24);
    }


    /** Arabic-Indic digits read as scattered marks at display size, so the big fare uses Latin ones. */
    static String latinDigits(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
            else b.append(c);
        }
        return b.toString();
    }

    // ---------- entry ----------
    public static void render(App a, P p) {
        a.hots.clear();
        bg(p);
        switch (a.screen) {
            case App.HOME: home(a, p); break;
            case App.TRIP: trip(a, p); break;
            case App.SETTLE: settle(a, p); break;
            case App.HISTORY: history(a, p); break;
            default: about(a, p); break;
        }
        if (a.keypadOpen) keypad(a, p);
    }

    // ---------- home ----------
    static void home(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;

        p.text("فكة", right, 62, 30, Theme.BOLD, Theme.TXT, 2);
        label(p, "حساب أجرة الميكروباص", right, 84, 13, Theme.DIM, 2);

        float top = 108, bot = 326;
        card(p, left, top, right, bot, Theme.CARD);
        label(p, "أجرة الراكب", right - 18, top + 30, 14, Theme.DIM, 2);
        String fs = Money.fmt(a.fare);
        // Arabic digits, system font: the bundled font scatters ١ and ٠ at display size
        p.textSys(fs, right - 18, top + 100, 52, Theme.BOLD, Theme.GREEN, 2);
        float fw = p.measureSys(fs, 52, Theme.BOLD);
        p.text("جنيه", right - 18 - fw - 10, top + 100, 17, Theme.REG, Theme.DIM, 2);

        float cw = (right - left - 36 - 4 * 8) / 5f;
        float cy = top + 124;
        int[] presets = {500, 750, 1000, 1250, 1500};
        for (int i = 0; i < presets.length; i++) {
            float r = right - 18 - i * (cw + 8);
            pill(p, a, "f" + presets[i], r - cw, cy, r, cy + 44,
                    Money.fmt(presets[i]), 14, a.fare == presets[i], Theme.GREEN);
        }
        btn(p, a, "fareedit", right - 18 - 132, cy + 54, right - 18, cy + 90,
                "اكتب رقم تاني", 13, Theme.CARD2, Theme.CARD2, Theme.DIM, true);

        float ly = 342;
        if (!a.trips.isEmpty()) {
            App.Trip t = a.trips.get(0);
            card(p, left, ly, right, ly + 74, Theme.CARD);
            label(p, "آخر رحلة", right - 18, ly + 26, 12, Theme.DIM, 2);
            label(p, plural(t.pax) + "، " + Money.fmt(t.fare) + " للراكب", right - 18, ly + 52, 14,
                    Theme.TXT, 2);
            p.text(Money.fmt(t.total), left + 18, ly + 46, 22, Theme.BOLD, Theme.GREEN, 0);
        } else {
            String[] steps = {"اختار أجرة الراكب", "اضغط اللي الراكب دفعه",
                    "التطبيق يقولك الباقي والفكة اللي تديهاله"};
            float sy = ly + 4;
            for (int i = 0; i < steps.length; i++) {
                float yy = sy + i * 34;
                p.circle(right - 12, yy + 10, 11, Theme.CARD2);
                p.text(App.digits(Integer.toString(i + 1)), right - 12, yy + 15, 12, Theme.SEMI, Theme.GREEN, 1);
                label(p, steps[i], right - 32, yy + 15, 13, Theme.DIM, 2);
            }
        }

        btn(p, a, "start", left, p.H() - 220, right, p.H() - 150, "ابدأ الرحلة", 20,
                Theme.GREEN, Theme.GREEN_D, 0xFF06231A, false);

        int tt = a.todayTrips();
        String today;
        if (tt == 0) {
            today = "مفيش رحلات النهاردة";
        } else {
            String trips = tt == 1 ? "رحلة" : (tt == 2 ? "رحلتين" : (tt <= 10 ? "رحلات" : "رحلة"));
            today = "النهاردة: " + App.digitsAr(Integer.toString(tt)) + " " + trips
                    + "، " + Money.fmt(a.todayTotal()) + " جنيه";
        }
        label(p, today, w / 2f, p.H() - 236, 13, Theme.DIM, 1);

        float by = p.H() - 126;
        btn(p, a, "history", right - 150, by, right, by + 52, "السجل", 15,
                Theme.CARD, Theme.CARD, Theme.TXT, true);
        btn(p, a, "about", left, by, right - 160, by + 52, "عن التطبيق", 15,
                Theme.CARD, Theme.CARD, Theme.TXT, true);
    }

    // ---------- trip ----------
    /** One screen: every rider is a row. Tap the row that paid. Nothing else to learn. */
    static void trip(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;

        backBtn(p, a, "tripback", w - 34, 44, Theme.TXT);
        p.text("مين دفع؟", right - 52, 52, 20, Theme.BOLD, Theme.TXT, 2);
        label(p, "المس الراكب اللي دفع", right - 52, 74, 12, Theme.DIM, 2);

        float top = 92, bot = 196;
        card(p, left, top, right, bot, Theme.CARD);
        float colW = (right - left - 36) / 3f;
        int paidN = a.passengers, leftN = a.unpaidCount();
        String[] heads = {"دفعوا", "لسه", "معاك"};
        String[] vals = {App.digitsAr(Integer.toString(paidN)), App.digitsAr(Integer.toString(leftN)),
                Money.fmt(a.cashIn - a.changeTotal())};
        int[] cols = {Theme.GREEN, leftN > 0 ? Theme.AMBER : Theme.DIM, Theme.TXT};
        for (int i = 0; i < 3; i++) {
            float cx = right - 18 - colW * i - colW / 2f;
            p.text(vals[i], cx, top + 62, 30, Theme.BOLD, cols[i], 1);
            label(p, heads[i], cx, top + 90, 12, Theme.DIM, 1);
        }

        float y = 214;
        float rh = 58, gap = 8;
        for (int i = 0; i < a.seats.size(); i++) {
            int paid = a.seats.get(i);
            boolean ok = paid > 0;
            p.rrect(left, y, right, y + rh, 16, ok ? 0x332FD07A : Theme.CARD);
            p.rrectStroke(left, y, right, y + rh, 16, ok ? 1.4f : 1.1f,
                    ok ? Theme.GREEN : Theme.STROKE);
            p.text("راكب " + App.digits(Integer.toString(i + 1)), right - 18, y + 34, 16,
                    Theme.SEMI, ok ? Theme.TXT : Theme.DIM, 2);
            int chg = a.changeOnSeat(i);
            if (ok) {
                float ax = left + 40;
                if (chg > 0) {
                    p.text("دفع " + Money.fmt(paid), ax, y + 26, 15, Theme.BOLD, Theme.GREEN, 0);
                    p.text("باقي " + Money.fmt(chg), ax, y + 45, 11, Theme.SEMI, Theme.AMBER, 0);
                } else {
                    p.text("دفع " + Money.fmt(paid), ax, y + 34, 15, Theme.BOLD, Theme.GREEN, 0);
                }
                p.circle(left + 22, y + 29, 11, Theme.GREEN);
                // tick drawn as two strokes: the Arabic font has no check-mark glyph
                p.line(left + 16, y + 29, left + 20, y + 34, 2.4f, 0xFF06231A);
                p.line(left + 20, y + 34, left + 29, y + 23, 2.4f, 0xFF06231A);
            } else {
                p.text("لسه", left + 18, y + 34, 15, Theme.SEMI, Theme.DIM, 0);
            }
            hot(a, "seat:" + i, left, y, right, y + rh);
            // the amount area opens the keypad so a rider who handed more than the fare is recorded exactly
            if (ok) hot(a, "seatchg:" + i, left + 10, y + 4, left + 150, y + rh - 4);
            y += rh + gap;
        }

        btn(p, a, "addseat", left, y, right, y + 42, "راكب جديد", 14,
                Theme.CARD2, Theme.CARD2, Theme.TXT, true);
        y += 50;

        int chgAll = a.changeTotal();
        String foot = "أجرة الراكب " + Money.fmt(a.fare) + " جنيه";
        label(p, foot, right, y + 16, 12, Theme.DIM, 2);
        if (chgAll > 0) label(p, "فكة ترجع " + Money.fmt(chgAll), left, y + 16, 12, Theme.AMBER, 0);

        float by = Math.min(y + 36, p.H() - 96);
        btn(p, a, "settle", left, by, right, by + 62, "خلصت الرحلة", 18,
                Theme.GREEN, Theme.GREEN_D, 0xFF06231A, false);
    }

    // ---------- settle ----------
    static void settle(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;

        backBtn(p, a, "settleback", w - 34, 44, Theme.TXT);
        p.text("خلاص؟", right - 52, 52, 20, Theme.BOLD, Theme.TXT, 2);

        card(p, left, 76, right, 186, Theme.CARD);
        label(p, "الحساب", right - 18, 104, 12, Theme.DIM, 2);
        label(p, plural(a.passengers) + "، " + Money.fmt(a.fare) + " جنيه للراكب", right - 18, 128, 15,
                Theme.TXT, 2);
        label(p, "المفروض", left + 18, 128, 12, Theme.DIM, 0);
        p.text(Money.fmt(a.due()), right - 18, 172, 30, Theme.BOLD, Theme.GREEN, 2);
        label(p, "جنيه", right - 18 - p.measure(Money.fmt(a.due()), 30, Theme.BOLD) - 6, 172, 12,
                Theme.DIM, 2);

        // how the money came in
        float py = 198;
        int rows = a.payments.size();
        if (rows > 0) {
            float h = 30 + rows * 26;
            card(p, left, py, right, py + h, Theme.CARD);
            label(p, "الدفعات", right - 16, py + 22, 11, Theme.DIM, 2);
            float ry = py + 44;
            for (int[] row : a.payments) {
                label(p, plural(row[1]) + " " + verb(row[1]) + " " + Money.fmt(row[0]),
                        right - 16, ry, 13, Theme.TXT, 2);
                int change = row[0] - row[1] * a.fare;
                String ch = change == 0 ? "مظبوط"
                        : (change < 0 ? "ناقص " + Money.fmt(-change) : "الباقي " + Money.fmt(change));
                label(p, ch, left + 16, ry, 12, change == 0 ? Theme.GREEN : Theme.AMBER, 0);
                ry += 26;
            }
            py += h + 14;
        }

        label(p, "اللي في إيدك كام؟", right, py + 6, 15, Theme.SEMI, Theme.TXT, 2);
        p.rrect(left, py + 18, right, py + 82, 18, Theme.CARD2);
        p.rrectStroke(left, py + 18, right, py + 82, 18, 1.2f, Theme.STROKE);
        String shown = App.digits(a.settleBuf.isEmpty() ? "0" : a.settleBuf);
        p.text(shown, right - 18, py + 66, 32, Theme.BOLD,
                a.settleBuf.isEmpty() ? Theme.DIM : Theme.TXT, 2);
        hot(a, "cashedit", left, py + 18, right, py + 82);

        int cash = a.settleCash;
        float by = py + 96;
        if (cash >= 0) {
            int diff = cash - a.due();
            int color = diff == 0 ? Theme.GREEN : (diff < 0 ? Theme.RED : Theme.AMBER);
            int bgc = diff == 0 ? 0x332FD07A : (diff < 0 ? 0x33FF6B6B : 0x2AFFC14B);
            p.rrect(left, by, right, by + 66, 18, bgc);
            p.rrectStroke(left, by, right, by + 66, 18, 1.4f, color);
            String msg = diff == 0 ? "مظبوط خالص" :
                    (diff < 0 ? "ناقص " + Money.fmt(-diff) + " جنيه" : "زيادة " + Money.fmt(diff) + " جنيه");
            p.text(msg, w / 2f, by + 42, 20, Theme.BOLD, color, 1);
        } else {
            p.rrect(left, by, right, by + 66, 18, Theme.CARD);
            p.rrectStroke(left, by, right, by + 66, 18, 1.2f, Theme.STROKE);
            label(p, "اكتب الكاش اللي في جيبك وأنا أقولك الفرق", w / 2f, by + 40, 13, Theme.DIM, 1);
        }

        float bottomY = p.H() - 128;
        btn(p, a, "save", left, bottomY, right, bottomY + 62, "احفظ الرحلة", 19,
                Theme.GREEN, Theme.GREEN_D, 0xFF06231A, false);
        label(p, "لو مش عايز تعد، الرحلة بتتحفظ بالمفروض", w / 2f, bottomY - 12, 11, Theme.DIM, 1);
    }

    // ---------- history ----------
    static void history(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;

        backBtn(p, a, "home", w - 34, 44, Theme.TXT);
        p.text("السجل", right - 52, 52, 20, Theme.BOLD, Theme.TXT, 2);

        card(p, left, 76, right, 158, Theme.CARD);
        label(p, "إجمالي الشهر", right - 18, 106, 12, Theme.DIM, 2);
        p.text(Money.fmt(a.monthTotal()), right - 18, 144, 30, Theme.BOLD, Theme.GREEN, 2);
        label(p, "رحلة محفوظة", left + 18, 120, 12, Theme.DIM, 0);
        p.text(App.digitsAr(Integer.toString(a.trips.size())), left + 18, 148, 22, Theme.BOLD, Theme.TXT, 0);

        float y = 174;
        if (a.trips.isEmpty()) {
            label(p, "لسه مفيش رحلات محفوظة", w / 2f, y + 60, 14, Theme.DIM, 1);
            return;
        }
        int shown = 0;
        for (App.Trip t : a.trips) {
            if (shown >= 7) break;
            float t0 = y + shown * 62;
            p.rrect(left, t0, right, t0 + 54, 16, Theme.CARD);
            String total = Money.fmt(t.total);
            p.text(total, right - 16, t0 + 34, 18, Theme.BOLD, Theme.TXT, 2);
            label(p, "جنيه", right - 16 - p.measure(total, 18, Theme.BOLD) - 5, t0 + 34, 12,
                    Theme.DIM, 2);
            label(p, plural(t.pax) + "، " + Money.fmt(t.fare) + " للراكب", left + 16, t0 + 24, 13,
                    Theme.DIM, 0);
            label(p, dateOf(t.ts), left + 16, t0 + 44, 11, Theme.DIM, 0);
            shown++;
        }
        btn(p, a, "clearhist", left, p.H() - 96, right, p.H() - 44, "مسح السجل", 14,
                Theme.CARD, Theme.CARD, Theme.DIM, true);
    }

    static String dateOf(long ts) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(ts);
        String[] months = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
                "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
        return App.digitsAr(Integer.toString(c.get(java.util.Calendar.DAY_OF_MONTH))) + " " + months[c.get(java.util.Calendar.MONTH)]
                + "، " + two(c.get(java.util.Calendar.HOUR_OF_DAY)) + ":" + two(c.get(java.util.Calendar.MINUTE));
    }

    static String two(int v) { return App.digitsAr(v < 10 ? "0" + v : Integer.toString(v)); }

    /** 1 راكب واحد، 2 راكبين، 3-10 ركاب، 11+ راكب */
    static String plural(int n) {
        if (n == 1) return "راكب واحد";
        if (n == 2) return "راكبين";
        if (n >= 3 && n <= 10) return App.digitsAr(Integer.toString(n)) + " ركاب";
        return App.digitsAr(Integer.toString(n)) + " راكب";
    }

    static String verb(int n) { return n == 1 ? "دفع" : "دفعوا"; }

    // ---------- about ----------
    static void about(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;
        backBtn(p, a, "home", w - 34, 44, Theme.TXT);
        p.text("عن التطبيق", right - 52, 52, 20, Theme.BOLD, Theme.TXT, 2);

        card(p, left, 76, right, 208, Theme.CARD);
        p.text("فكة", right - 18, 122, 26, Theme.BOLD, Theme.TXT, 2);
        if (a.version != null && a.version.length() > 0)
            label(p, "الإصدار " + App.digits(a.version), right - 18, 146, 12, Theme.DIM, 2);
        label(p, "تطبيق حساب أجرة الميكروباص", right - 18, 172, 13, Theme.TXT, 2);
        label(p, "بياناتك على تليفونك بس، والإعلانات هي اللي بتحتاج إنترنت", right - 18, 194, 12,
                Theme.DIM, 2);

        float y = 222;
        p.rrect(left, y, right, y + 62, 18, Theme.CARD);
        p.text("اهتزاز عند الدفع", right - 18, y + 38, 15, Theme.SEMI, Theme.TXT, 2);
        float tw = 46, th = 26;
        float tl = left + 18;
        p.rrect(tl, y + 18, tl + tw, y + 18 + th, 13, a.haptics ? Theme.GREEN : Theme.CARD2);
        p.circle(tl + (a.haptics ? tw - 13 : 13), y + 18 + th / 2f, 10, 0xFF0A0E10);
        hot(a, "haptics", left, y, right, y + 62);

        // The banner takes ~50dp off the bottom, so the buttons and the address are
        // pinned to the bottom edge and the body gets only the space above them.
        // A line that would land under a button is dropped whole: nothing prints
        // over a button or over the address, and no line is cut in half.
        // The block sits 12dp higher than H-116/H-64 because the address's ink starts
        // ~10dp above its baseline: at H-64+H-20 the last button's bottom edge would
        // sit inside the address. This keeps a 6dp gap and 44dp buttons.
        float exportTop = p.H() - 128, exportBot = exportTop + 44;
        float importTop = p.H() - 76, importBot = importTop + 44;
        float linkTop = exportTop - 34;      // privacy row: its own space, above the buttons
        float bodyTop = 296, bodyLimit = linkTop - 6;
        float step = 16;

        String[] body = {
            "حقوق النشر ٢٠٢٦ لامبو آبس",
            "التطبيق واسمه وتصميمه وكوده ملك لامبو آبس. ممنوع نسخ",
            "التطبيق أو تعديله أو توزيعه من غير إذن مكتوب.",
            "باستخدامك التطبيق انت موافق على الشروط.",
            "مفيش حساب ومفيش إنترنت، وكل حاجة بتتخزن على تليفونك."
        };
        // Centre the block in the space between the top card and the buttons, so a
        // tall screen does not leave one big hole under the text.
        float blockH = (body.length - 1) * step + 15;
        float cy = bodyTop + Math.max(0f, (bodyLimit - bodyTop - blockH) / 2f) + 11;
        for (String s : body) {
            if (cy + 4 > bodyLimit) break;
            label(p, s, right, cy, 12, Theme.DIM, 2);
            cy += step;
        }
        // Play requires a reachable privacy policy. The row has its own space above the
        // buttons so a short screen can never drop it with the body lines.
        label(p, "سياسة الخصوصية", right, linkTop + 14, 12, Theme.SEMI, 0xFF5AA9FF, 2);
        hot(a, "privacy", left, linkTop - 2, right, linkTop + 22);
        btn(p, a, "export", left + 14, exportTop, right - 14, exportBot, "صدّر نسخة احتياطية", 13, Theme.CARD2, Theme.CARD2, Theme.TXT, true);
        btn(p, a, "import", left + 14, importTop, right - 14, importBot, "استورد نسخة", 13, Theme.CARD2, Theme.CARD2, Theme.TXT, true);
    }

    // ---------- keypad ----------
    static void keypad(App a, P p) {
        p.rect(0, 0, p.W(), p.H(), 0xE6000000);
        float w = p.W();
        float right = w - PAD, left = PAD;
        float top = p.H() - 372;
        p.rrect(left, top, right, p.H(), 26, Theme.CARD2);
        p.rrectStroke(left, top, right, p.H(), 26, 1.2f, Theme.STROKE);
        p.rrect(p.W() / 2f - 22, top + 10, p.W() / 2f + 22, top + 15, 3, Theme.STROKE);

        label(p, a.keypadFor == 0 ? "أجرة الراكب" : (a.keypadFor == 2 ? "الراكب دفع كام؟" : "الكاش اللي في إيدك"), right - 20, top + 30, 13,
                Theme.DIM, 2);
        String shown = App.digits(a.keypadBuf.isEmpty() ? "0" : a.keypadBuf);
        p.text(shown, right - 20, top + 74, 34, Theme.BOLD, Theme.TXT, 2);

        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "del"};
        float kw = (right - left - 40 - 2 * 8) / 3f;
        float kh = 46;
        for (int i = 0; i < keys.length; i++) {
            int col = i % 3;
            int row = i / 3;
            float l = right - 20 - kw * (col + 1) - col * 8;
            float t = top + 96 + row * (kh + 8);
            p.rrect(l, t, l + kw, t + kh, 14, Theme.CARD);
            String k = keys[i].equals("del") ? "حذف" : App.digits(keys[i]);
            p.text(k, l + kw / 2f, t + kh / 2f + (keys[i].equals("del") ? 6 : 8),
                    keys[i].equals("del") ? 14 : 20, Theme.SEMI, Theme.TXT, 1);
            hot(a, "kp_" + keys[i], l, t, l + kw, t + kh);
        }
        float by = top + 96 + 4 * (kh + 8) + 6;
        btn(p, a, "kpcancel", left + 20, by, left + 20 + 100, by + 48, "إلغاء", 14,
                Theme.CARD, Theme.CARD, Theme.DIM, true);
        btn(p, a, "kpok", left + 132, by, right - 20, by + 48, "تم", 15,
                Theme.GREEN, Theme.GREEN_D, 0xFF06231A, false);
    }
}
