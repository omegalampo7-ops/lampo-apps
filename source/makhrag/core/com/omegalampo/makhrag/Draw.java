package com.omegalampo.makhrag;

/** Every screen of مخرج, drawn through the shared painter. */
public final class Draw {

    static final float PAD = 18f;

    private Draw() {}

    // ---------- shared bits ----------
    static void bg(P p) {
        p.vgrad(0, 0, p.W(), p.H(), 0, Theme.BG2, Theme.BG);
        p.circle(p.W() * 0.9f, 190, 210, 0x146C8BFF);
    }

    static void card(P p, float l, float t, float r, float b, int fill) {
        p.rrect(l, t, r, b, 22, fill);
        p.rrectStroke(l, t, r, b, 22, 1.2f, Theme.STROKE);
    }

    static void hot(App a, String id, float l, float t, float r, float b) {
        a.hots.add(new App.Hot(id, l, t, r, b));
    }

    /** Clock time + ص/م suffix, centred as one unit; the digits themselves are
     *  laid out tightly by the painter so the time reads as a single number. */
    static void clockRow(P p, long at, float cx, float y, float size, int weight, int color) {
        String ck = App.clock(at);
        int sp = ck.lastIndexOf(' ');
        String hm = sp > 0 ? ck.substring(0, sp) : ck;
        String ap = sp > 0 ? ck.substring(sp + 1) : "";
        float wap = ap.isEmpty() ? 0 : p.measure(ap, size, weight);
        float gap = ap.isEmpty() ? 0 : size * 0.28f;
        float x0 = cx - (wap + gap) / 2f;
        float whm = p.text(hm, x0, y, size, weight, color, 1);
        if (!ap.isEmpty()) p.text(ap, x0 + whm / 2f + gap, y, size, weight, color, 0);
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
        p.rrect(l, t, r, b, (b - t) / 2f, on ? 0x336C8BFF : Theme.CARD2);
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

    static void toggle(P p, App a, String id, float right, float y, boolean on) {
        float w = 52, h = 30;
        p.rrect(right - w, y - h / 2, right, y + h / 2, h / 2, on ? Theme.ACCENT : Theme.CARD2);
        p.circle(on ? right - h / 2 : right - w + h / 2, y, 11, 0xFF0A0E18);
        hot(a, id, right - w - 60, y - 26, right, y + 26);
    }

    // ---------- entry ----------
    public static void render(App a, P p) {
        a.hots.clear();
        switch (a.screen) {
            case App.HOME: bg(p); home(a, p); break;
            case App.NEW: bg(p); newCall(a, p); break;
            case App.WAITING: bg(p); waiting(a, p); break;
            case App.INCOMING: incoming(a, p); return;
            case App.INCALL: inCall(a, p); return;
            case App.RING: ring(a, p); return;
            case App.AFTER: bg(p); after(a, p); break;
            case App.ABOUT: bg(p); about(a, p); break;
            default: bg(p); settings(a, p); break;
        }
    }

    // ---------- home ----------
    static void home(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;

        // Footer is fixed at the bottom; everything else is packed upwards from it and the
        // blocks shrink in a fixed order (pills, then card, then button heights) so nothing
        // is ever drawn outside its own box.
        float by = p.H() - 126;
        float noteY = by - 16;
        float previewBot = noteY - 26, previewTop = previewBot - 46;
        float avail = previewTop - 108f;          // room between the title block and preview

        boolean showPreview = avail >= 222f;      // on a very short screen the preview goes first
        boolean showPills = avail >= 312f;
        float cardH = avail >= 312f ? 164f : (avail >= 260f ? 164f : (avail >= 222f ? 140f : 120f));
        float newH  = avail >= 222f ? 64f : 52f;
        float gapCard = avail >= 222f ? 20f : 14f;
        float gapMid  = avail >= 260f ? 12f : 8f;

        float cardTop = 108f, cardBottom = cardTop + cardH;
        float quickY = cardBottom + gapCard;
        float newTop = showPills ? quickY + 40 + gapMid : cardBottom + gapCard;
        float newBot = newTop + newH;

        p.text("مخرج", right, 62, 30, Theme.BOLD, Theme.TXT, 2);
        label(p, "مكالمة تخرجك من أي موقف", right, 86, 13, Theme.DIM, 2);

        App.Call next = a.nextCall();
        card(p, left, cardTop, right, cardBottom, Theme.CARD);
        if (next != null) {
            float cdY = cardTop + (cardH >= 140f ? 118f : 100f);
            label(p, "المكالمة الجاية", right - 18, cardTop + 28, 12, Theme.DIM, 2);
            p.text(next.name, right - 18, cardTop + 64, 24, Theme.BOLD, Theme.TXT, 2);
            p.text(App.clock(next.at), left + 18, cardTop + 64, 14, Theme.SEMI, Theme.DIM, 0);
            p.text(a.countdown(), right - 18, cdY, 36, Theme.BOLD, Theme.ACCENT, 2);
            label(p, "فاضل", left + 18, cdY, 12, Theme.DIM, 0);
            hot(a, "cancel:" + next.id, right - 120, cardBottom - 34, right - 18, cardBottom - 4);
            label(p, "إلغاء", right - 18, cardBottom - 12, 12, Theme.RED, 2);
        } else {
            label(p, "مفيش مكالمة مجدولة", right - 18, cardTop + 50, 18, Theme.SEMI, Theme.TXT, 2);
            label(p, "اختار الوقت، وسيب التليفون في جيبك.", right - 18, cardTop + 82, 13, Theme.DIM, 2);
            if (cardH >= 140f) {
                label(p, "هيوصلك إشعار بالرنة في وقته، ولو نظام التليفون", right - 18, cardTop + 100, 12, Theme.DIM, 2);
                label(p, "سمح، شاشة المكالمة هتفتح على طول.", right - 18, cardTop + 120, 12, Theme.DIM, 2);
            }
        }

        if (showPills) {
            String[] quick = {App.digits("بعد دقيقة"), App.digits("بعد 5 دقايق"), App.digits("بعد 10 دقايق"), App.digits("بعد نص ساعة")};
            int[] mins = {1, 5, 10, 30};
            float cw = (right - left - 3 * 8) / 4f;
            for (int i = 0; i < 4; i++) {
                float l = right - (i + 1) * cw - i * 8;
                pill(p, a, "quick" + mins[i], l, quickY, l + cw, quickY + 40, quick[i], 12, false, Theme.ACCENT);
            }
        }

        if (showPreview) {
            btn(p, a, "new", left, newTop, right, newBot, "ظبّط مكالمة", 19,
                    Theme.ACCENT, Theme.ACCENT_D, 0xFF06122E, false);
            btn(p, a, "preview", left, previewTop, right, previewBot, "شوف شكل المكالمة دلوقتي", 14,
                    Theme.CARD, Theme.CARD, Theme.TXT, true);
        } else {
            btn(p, a, "new", left, previewTop, right, previewBot, "ظبّط مكالمة", 19,
                    Theme.ACCENT, Theme.ACCENT_D, 0xFF06122E, false);
        }

        float listTop = newBot + 10;
        float listLimit = noteY - 14;
        int maxRows = (int) Math.floor((listLimit - listTop) / 54f);
        if (maxRows > 3) maxRows = 3;
        if (!a.calls.isEmpty() && maxRows > 0) {
            label(p, "المجدول", right, listTop + 4, 12, Theme.DIM, 2);
            int shown = 0;
            for (App.Call c : a.calls) {
                if (shown >= maxRows) break;
                float t = listTop + 12 + shown * 54;
                p.rrect(left, t, right, t + 46, 16, Theme.CARD);
                p.text(c.name, right - 16, t + 28, 15, Theme.SEMI, Theme.TXT, 2);
                label(p, App.clock(c.at), left + 16, t + 28, 13, Theme.DIM, 0);
                shown++;
            }
        }

        label(p, "ده شكل مكالمة واردة بس. مخرج مش بيعمل مكالمات حقيقية.", w / 2f, noteY, 11, Theme.DIM, 1);
        float gap = 8f;
        int slots = 2;
        float gw = (right - left - (slots - 1) * gap) / slots;
        btn(p, a, "about", right - gw, by, right, by + 52, "عن التطبيق", 15,
                Theme.CARD, Theme.CARD, Theme.TXT, true);
        btn(p, a, "settings", right - 2 * gw - gap, by, right - gw - gap, by + 52, "الإعدادات", 15,
                Theme.CARD, Theme.CARD, Theme.TXT, true);
    }

    // ---------- new call ----------
    static void newCall(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;

        backBtn(p, a, "back", w - 34, 44, Theme.TXT);
        p.text("مكالمة جديدة", right - 52, 52, 20, Theme.BOLD, Theme.TXT, 2);

        label(p, "مين اللي هيتصل؟", right - 52, 108, 13, Theme.DIM, 2);
        float gw = (right - left - 2 * 8) / 3f;
        for (int i = 0; i < App.PRESETS.length; i++) {
            int row = i / 3, col = i % 3;
            float l = right - (col + 1) * gw - col * 8;
            float t = 122 + row * 50;
            boolean on = App.PRESETS[i].equals(a.newName);
            pill(p, a, "who" + i, l, t, l + gw, t + 42, App.PRESETS[i], 13, on, Theme.ACCENT);
        }
        btn(p, a, "askname", left, 224, right, 266, "اسم تاني", 14,
                Theme.CARD, Theme.CARD, Theme.TXT, true);

        label(p, "امتى ترن؟", right, 300, 13, Theme.DIM, 2);
        String[] qs = {App.digits("دقيقة"), App.digits("5 دقايق"), App.digits("10 دقايق"), App.digits("نص ساعة")};
        int[] mins = {1, 5, 10, 30};
        float cw = (right - left - 3 * 8) / 4f;
        long now = a.now();
        for (int i = 0; i < 4; i++) {
            float l = right - (i + 1) * cw - i * 8;
            boolean on = a.newAt > 0 && Math.abs(a.newAt - (now + mins[i] * 60000L)) < 20000L;
            pill(p, a, "delay" + mins[i], l, 314, l + cw, 314 + 42, qs[i], 12, on, Theme.ACCENT);
        }
        btn(p, a, "asktime", left, 366, right, 408, "وقت محدد", 14,
                Theme.CARD, Theme.CARD, Theme.TXT, true);

        p.rrect(left, 418, right, 460, 16, Theme.CARD);
        p.text("نغمة الرنين", right - 16, 445, 13, Theme.SEMI, Theme.TXT, 2);
        p.text(a.ringTitle, left + 16, 445, 12, Theme.REG, Theme.DIM, 0);
        hot(a, "gorings", left, 418, right, 460);

        long at = a.newAt > 0 ? a.newAt : a.now() + 5 * 60000L;
        card(p, left, 470, right, 534, Theme.CARD);
        label(p, "هترن الساعة", right - 16, 498, 12, Theme.DIM, 2);
        p.text(App.clock(at), right - 16, 522, 20, Theme.BOLD, Theme.ACCENT, 2);
        label(p, a.newName, left + 16, 522, 14, Theme.SEMI, Theme.TXT, 0);

        btn(p, a, "confirm", left, p.H() - 96, right, p.H() - 40, "ظبّط المكالمة", 18,
                Theme.ACCENT, Theme.ACCENT_D, 0xFF06122E, false);
    }

    // ---------- waiting ----------
    static void waiting(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;
        App.Call c = a.nextCall();

        backBtn(p, a, "back", w - 34, 44, Theme.TXT);
        p.text("مستنية ترن", right - 52, 52, 20, Theme.BOLD, Theme.TXT, 2);

        p.circle(w / 2f, 230, 96, 0x226C8BFF);
        p.circle(w / 2f, 230, 74, Theme.CARD);
        person(p, w / 2f, 230, 40, Theme.ACCENT);

        p.text(c == null ? "--:--" : a.countdown(), w / 2f, 366, 54, Theme.BOLD, Theme.TXT, 1);
        label(p, c == null ? "مفيش مكالمة مجدولة" : "هترن الساعة", w / 2f, 396, 14, Theme.DIM, 1);
        if (c != null) clockRow(p, c.at, w / 2f, 418, 15, Theme.SEMI, Theme.DIM);
        if (c != null) label(p, c.name, w / 2f, 444, 16, Theme.SEMI, Theme.ACCENT, 1);

        // Everything below is measured up from the fixed cancel button, so the note and the
        // warnings can never share a box with it on a short screen.
        float footerTop = p.H() - 96;
        float noteBottom = footerTop - 14;
        float noteRoom = noteBottom - 470f;        // space between the name and the button
        float noteTop = noteBottom;
        if (noteRoom >= 84f) {
            // The note gets its own box above the button; on a short screen the box shrinks,
            // and when even 84dp is not there it is dropped rather than drawn over the button.
            float noteH = Math.min(108f, noteRoom);
            noteTop = noteBottom - noteH;
            card(p, left, noteTop, right, noteBottom, Theme.CARD);
            label(p, "سيب التليفون زي ما هو.", right - 18, noteTop + noteH * 0.30f, 13, Theme.DIM, 2);
            label(p, "لو الشاشة مقفولة هيجيلك إشعار بالمكالمة.", right - 18, noteTop + noteH * 0.54f, 13, Theme.DIM, 2);
            label(p, "ولو الإشعارات مقفولة، افتح التطبيق في وقته.", right - 18, noteTop + noteH * 0.78f, 13, Theme.DIM, 2);
        }

        // exact-alarm warning: never let the app stay quiet when the OS will delay the ring
        float wy = noteTop - 52;
        if (!a.exactOk) {
            card(p, left, wy, right, wy + 46, 0xFF3A2A08);
            label(p, "المنبه مش دقيق، فعّل الإذن", right - 12, wy + 29, 11, Theme.AMBER, 2);
            btn(p, a, "exactfix", left + 10, wy + 9, left + 70, wy + 37, "تفعيل", 10,
                    Theme.AMBER, Theme.AMBER, 0xFF201400, false);
            wy += 52;
        }
        if (a.showFullScreenPrompt) {
            wy = noteTop - 52;
            card(p, left, wy, right, wy + 46, Theme.CARD2);
            label(p, "الشاشة الكاملة محتاجة إذن", right - 12, wy + 29, 11, Theme.DIM, 2);
            btn(p, a, "fs_yes", left + 10, wy + 9, left + 66, wy + 37, "تفعيل", 10,
                    Theme.GREEN, Theme.GREEN, 0xFF05200F, false);
            btn(p, a, "fs_no", left + 72, wy + 9, left + 148, wy + 37, "مش دلوقتي", 10,
                    Theme.CARD, Theme.CARD, Theme.DIM, true);
        }

        btn(p, a, "waitcancel", left, p.H() - 96, right, p.H() - 40, "إلغاء المكالمة", 16,
                Theme.CARD, Theme.CARD, Theme.RED, true);
    }

    // ---------- incoming call ----------
    static void incoming(App a, P p) {
        float w = p.W(), h = p.H();
        p.vgrad(0, 0, w, h, 0, 0xFF0B1020, 0xFF04060C);
        p.circle(w * 0.85f, 120, 220, 0x146C8BFF);

        long t = a.now();
        float pulse = (t % 1400L) / 1400f;
        int pa = 0x14 + (int) ((1 - pulse) * 0x30);
        p.ring(w / 2f, 250, 96 + pulse * 34, 2.5f, (pa << 24) | 0x6C8BFF);

        p.circle(w / 2f, 250, 92, Theme.CARD);
        person(p, w / 2f, 250, 50, Theme.ACCENT);

        p.text(a.incomingName, w / 2f, 400, 30, Theme.BOLD, Theme.TXT, 1);
        label(p, "مكالمة واردة", w / 2f, 434, 15, Theme.DIM, 1);
        clockRow(p, a.incomingAt, w / 2f, 460, 13, Theme.REG, Theme.DIM);

        float cy = h - 168;
        p.circle(w * 0.28f, cy, 44, Theme.RED_D);
        p.circle(w * 0.28f, cy, 40, Theme.RED);
        p.text("اقفل", w * 0.28f, cy + 8, 15, Theme.BOLD, 0xFF2A0606, 1);
        hot(a, "decline", w * 0.28f - 52, cy - 52, w * 0.28f + 52, cy + 52);

        p.circle(w * 0.72f, cy, 44, Theme.GREEN_D);
        p.circle(w * 0.72f, cy, 40, Theme.GREEN);
        p.text("رد", w * 0.72f, cy + 8, 16, Theme.BOLD, 0xFF05200F, 1);
        hot(a, "answer", w * 0.72f - 52, cy - 52, w * 0.72f + 52, cy + 52);
    }

    // ---------- in call ----------
    static final int LIGHT_BG = 0xFFF1F1EC, SHEET = 0xFFE7E7E1, INK = 0xFF14140F,
            GREY = 0xFF6B6B63, OP_BLUE = 0xFF3D6FD8, WHITE = 0xFFFFFFFF, RED_PILL = 0xFFD93A2B,
            AVATAR = 0xFFF5B800, AVATAR_INK = 0xFF4A3200;

    /** The live call screen, shaped like the phone's own call UI: light, quiet, one red button. */
    static void inCall(App a, P p) {
        float w = p.W(), h = p.H();
        p.rect(0, 0, w, h, LIGHT_BG);

        // «الاتصال عبر <operator>»
        float gw = p.measure("الاتصال عبر", 14, Theme.REG);
        float bw = p.measure(a.operator, 14, Theme.REG);
        float x0 = w / 2f + (gw + bw + 6) / 2f;
        p.text("الاتصال عبر", x0, 60, 14, Theme.REG, GREY, 2);
        p.text(a.operator, x0 - gw - 6, 60, 14, Theme.REG, OP_BLUE, 2);

        p.text(shortName(a.incomingName), w / 2f, 130, 30, Theme.BOLD, INK, 1);
        float nw = p.measure(a.callNumber, 15, Theme.REG);
        float lw = p.measure("الجوّال", 15, Theme.REG);
        float nx = w / 2f + (lw + nw + 6) / 2f;
        p.text("الجوّال", nx, 168, 15, Theme.REG, GREY, 2);
        p.textSys(a.callNumber, nx - lw - 6, 168, 15, Theme.REG, GREY, 2);

        scallop(p, w / 2f, 274, 66, AVATAR);
        p.text(initial(a.incomingName), w / 2f, 294, 46, Theme.BOLD, AVATAR_INK, 1);

        // the call timer stays in Latin digits: an Arabic-Indic zero is a bare dot, so mm:ss
        // would read as five specks. Every Android dialer shows this clock in Latin digits too.
        int s = Math.max(0, Math.min(a.inCallSeconds(), 99 * 60 + 59));
        String tm = (s / 60 < 10 ? "0" : "") + (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
        p.textSys(tm, w / 2f, 372, 14, Theme.REG, GREY, 1);

        // bottom sheet with the four in-call controls, right to left
        float sheetTop = h - 202;
        p.rrect(0, sheetTop, w, h + 40, 26, SHEET);

        float by = sheetTop + 44;
        String[] labels = {"لوحة المفاتيح", "كتم", "مكبر الصوت", "المزيد"};
        String[] ids = {"keypad", "mute", "speaker", "more"};
        for (int i = 0; i < 4; i++) {
            float cx = w - 58 - i * 98;
            boolean on = (i == 1 && a.muted) || (i == 2 && a.speaker);
            p.circle(cx, by, 27, on ? INK : WHITE);
            icon(p, ids[i], cx, by, on ? WHITE : INK);
            p.text(labels[i], cx, by + 36, 9, Theme.REG, on ? INK : GREY, 1);
            hot(a, ids[i], cx - 44, by - 32, cx + 44, by + 44);
        }

        // one wide red pill, not a floating circle
        float px = w / 2f;
        p.rrect(px - 104, h - 106, px + 104, h - 48, 28, RED_PILL);
        handset(p, px, h - 77, 13, WHITE);
        hot(a, "hangup", px - 110, h - 110, px + 110, h - 44);

        if (a.panel == 1) keypadPanel(a, p);
        if (a.panel == 2) morePanel(a, p);
    }

    /** A circle with soft scalloped edges, like the phone's own contact photo mask. */
    static void scallop(P p, float cx, float cy, float r, int color) {
        int lobes = 16;
        for (int i = 0; i < lobes; i++) {
            double ang = Math.PI * 2 * i / lobes;
            p.circle(cx + (float) Math.cos(ang) * r * 0.93f, cy + (float) Math.sin(ang) * r * 0.93f,
                    r * 0.16f, color);
        }
        p.circle(cx, cy, r, color);
    }

    static String shortName(String n) {
        if (n == null || n.isEmpty()) return "مكالمة";
        return n.length() > 16 ? n.substring(0, 16) : n;
    }

    static String initial(String n) {
        if (n == null || n.isEmpty()) return "؟";
        return n.substring(0, 1);
    }

    /** Small line icons, drawn from shapes so no glyph can come out as an empty box. */
    static void icon(P p, String id, float cx, float cy, int c) {
        if (id.equals("keypad")) {
            for (int r0 = 0; r0 < 4; r0++) for (int c0 = 0; c0 < 3; c0++)
                p.circle(cx - 8 + c0 * 8, cy - 11 + r0 * 7.5f, 2.1f, c);
            return;
        }
        if (id.equals("more")) {
            for (int i = 0; i < 3; i++) p.circle(cx, cy - 8 + i * 8, 2.4f, c);
            return;
        }
        if (id.equals("mute")) {
            p.rrect(cx - 4, cy - 13, cx + 4, cy + 3, 4, c);       // mic body
            p.line(cx, cy + 3, cx, cy + 11, 2, c);                // stem
            p.line(cx - 7, cy + 11, cx + 7, cy + 11, 2, c);       // base
            p.line(cx - 11, cy - 11, cx + 11, cy + 11, 2.4f, c);  // slash
            return;
        }
        if (id.equals("speaker")) {
            p.rrect(cx - 12, cy - 5, cx - 4, cy + 5, 2, c);        // box
            p.line(cx - 4, cy - 5, cx + 3, cy - 11, 2.6f, c);      // cone top
            p.line(cx + 3, cy - 11, cx + 3, cy + 11, 2.6f, c);     // cone face
            p.line(cx + 3, cy + 11, cx - 4, cy + 5, 2.6f, c);      // cone bottom
            p.ring(cx + 6, cy, 9, 1.8f, c);                        // wave
            return;
        }
    }

    static void handset(P p, float cx, float cy, float r, int c) {
        // a diagonal bar with two fat ends: the classic handset, drawn without any rotation
        p.line(cx - r * 0.62f, cy + r * 0.62f, cx + r * 0.62f, cy - r * 0.62f, r * 0.46f, c);
        p.circle(cx - r * 0.66f, cy + r * 0.66f, r * 0.36f, c);
        p.circle(cx + r * 0.66f, cy - r * 0.66f, r * 0.36f, c);
    }

    /** The in-call dial pad: it opens over the call and types into the line at the top. */
    static void keypadPanel(App a, P p) {
        float w = p.W(), h = p.H();
        p.rect(0, 0, w, h, 0x66000000);
        float top = h - 520;
        p.rrect(0, top, w, h + 30, 26, LIGHT_BG);
        p.rrect(w - 96, top + 16, w - 20, top + 52, 16, WHITE);
        p.text("إغلاق", w - 58, top + 40, 12, Theme.SEMI, GREY, 1);
        hot(a, "panelclose", w - 100, top + 12, w - 16, top + 56);

        if (!a.dialBuf.isEmpty()) p.textSys(a.dialBuf, w / 2f, top + 108, 30, Theme.REG, INK, 1);
        if (!a.dialBuf.isEmpty()) {
            // backspace: an arrow drawn from strokes, no glyph to go missing
            p.line(w - 56, top + 100, w - 30, top + 100, 2.6f, INK);
            p.line(w - 56, top + 100, w - 44, top + 90, 2.6f, INK);
            p.line(w - 56, top + 100, w - 44, top + 110, 2.6f, INK);
            hot(a, "kp:del", w - 70, top + 76, w - 22, top + 116);
        }
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};
        for (int i = 0; i < 12; i++) {
            int r0 = i / 3, c0 = i % 3;
            float cx = w / 2f + (c0 - 1) * 78, cy = top + 168 + r0 * 80;
            p.circle(cx, cy, 31, WHITE);
            if (keys[i].equals("*")) star(p, cx, cy, 9, INK);
            else if (keys[i].equals("#")) hash(p, cx, cy, 9, INK);
            else p.text(App.digits(keys[i]), cx, cy + 8, 22, Theme.REG, INK, 1);
            hot(a, "kp:" + keys[i], cx - 35, cy - 35, cx + 35, cy + 35);
        }
    }

    /** The two dial-pad symbols the Arabic font has no glyph for. */
    static void star(P p, float cx, float cy, float r, int c) {
        for (int i = 0; i < 3; i++) {
            double a0 = Math.PI * i / 3;
            p.line(cx - (float) Math.cos(a0) * r, cy - (float) Math.sin(a0) * r,
                    cx + (float) Math.cos(a0) * r, cy + (float) Math.sin(a0) * r, 2.2f, c);
        }
    }

    static void hash(P p, float cx, float cy, float r, int c) {
        p.line(cx - r * 0.45f, cy - r, cx - r * 0.15f, cy + r, 2, c);
        p.line(cx + r * 0.15f, cy - r, cx + r * 0.45f, cy + r, 2, c);
        p.line(cx - r, cy - r * 0.35f, cx + r, cy - r * 0.35f, 2, c);
        p.line(cx - r, cy + r * 0.35f, cx + r, cy + r * 0.35f, 2, c);
    }

    static void morePanel(App a, P p) {
        float w = p.W(), h = p.H();
        p.rect(0, 0, w, h, 0x99000000);
        p.rrect(20, h - 240, w - 20, h - 24, 24, WHITE);
        p.text("خيارات المكالمة", w / 2f, h - 196, 15, Theme.BOLD, INK, 1);
        p.rrect(40, h - 172, w - 40, h - 124, 18, LIGHT_BG);
        p.text("نغمة الرنين", w / 2f, h - 142, 14, Theme.REG, INK, 1);
        hot(a, "gorings", 40, h - 176, w - 40, h - 120);
        p.text("إغلاق", w / 2f, h - 62, 14, Theme.SEMI, GREY, 1);
        hot(a, "panelclose", 40, h - 90, w - 40, h - 34);
    }

    // ---------- ringtone picker ----------
    static void ring(App a, P p) {
        float w = p.W(), h = p.H();
        p.rect(0, 0, w, h, LIGHT_BG);
        p.rrect(w - 84, 28, w - 18, 62, 16, WHITE);
        p.text("رجوع", w - 51, 50, 12, Theme.SEMI, INK, 1);
        hot(a, "back", w - 88, 24, w - 14, 66);
        p.text("نغمة الرنين", w - 18, 116, 22, Theme.BOLD, INK, 2);
        p.text("النغمة اللي هترن بيها المكالمة الجاية", w - 18, 142, 11, Theme.REG, GREY, 2);

        float y = 168;
        for (int i = 0; i < a.ringtones.size() && i < 9; i++) {
            String[] r0 = a.ringtones.get(i);
            boolean sel = r0[1].equals(a.ringUri);
            p.rrect(16, y, w - 16, y + 50, 16, sel ? 0xFFE2F0E6 : WHITE);
            if (sel) p.rrectStroke(16, y, w - 16, y + 50, 16, 1.4f, Theme.GREEN);
            p.textSys(r0[0], w - 30, y + 30, 13, sel ? Theme.SEMI : Theme.REG, INK, 2);
            hot(a, "ring:" + i, 16, y, w - 16, y + 50);
            y += 58;
        }
        p.rrect(16, y, w - 16, y + 50, 16, WHITE);
        p.text("اختار ملف من الجهاز", w - 30, y + 30, 13, Theme.SEMI, OP_BLUE, 2);
        hot(a, "ringfile", 16, y, w - 16, y + 50);
        p.text("الحالية: " + a.ringTitle, w / 2f, h - 30, 11, Theme.REG, GREY, 1);
    }

    /** Simple head-and-shoulders mark, so the avatar never reads as a stray letter. */
    static void person(P p, float cx, float cy, float r, int color) {
        p.circle(cx, cy - r * 0.30f, r * 0.34f, color);
        float bw = r * 0.92f;
        p.rrect(cx - bw / 2f, cy + r * 0.14f, cx + bw / 2f, cy + r * 0.86f, r * 0.46f, color);
    }

    static void circleBtn(P p, App a, String id, float x, float y, int fill, int ink, String label) {
        p.circle(x, y, 34, fill);
        p.text(label, x, y + 5, 11, Theme.SEMI, ink, 1);
        hot(a, id, x - 42, y - 42, x + 42, y + 42);
    }

    // ---------- after ----------
    static void after(App a, P p) {
        float w = p.W();
        p.circle(w / 2f, 260, 74, Theme.CARD);
        if (a.lastAnswered) {
            p.line(w / 2f - 20, 260, w / 2f - 4, 276, 5, Theme.GREEN);
            p.line(w / 2f - 4, 276, w / 2f + 22, 244, 5, Theme.GREEN);
        } else {
            p.line(w / 2f - 16, 244, w / 2f + 16, 276, 5, Theme.RED);
            p.line(w / 2f + 16, 244, w / 2f - 16, 276, 5, Theme.RED);
        }
        p.text(a.lastAnswered ? "انتهت المكالمة" : "مردتش على المكالمة", w / 2f, 388, 22,
                Theme.BOLD, Theme.TXT, 1);
        if (a.lastAnswered) {
            int s = (int) a.lastCallSeconds;
            label(p, "مدة المكالمة " + App.digits((s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60)),
                    w / 2f, 420, 14, Theme.DIM, 1);
        } else {
            label(p, a.incomingName + " اتصلت، ومردتش.", w / 2f, 420, 14, Theme.DIM, 1);
        }
        btn(p, a, "done", PAD, p.H() - 96, p.W() - PAD, p.H() - 40, "تمام", 17,
                Theme.ACCENT, Theme.ACCENT_D, 0xFF06122E, false);
    }

    // ---------- about ----------
    static void about(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;
        backBtn(p, a, "back", w - 34, 44, Theme.TXT);
        p.text("عن التطبيق", right - 52, 52, 20, Theme.BOLD, Theme.TXT, 2);

        card(p, left, 84, right, 190, Theme.CARD);
        p.text("مخرج", right - 18, 122, 24, Theme.BOLD, Theme.TXT, 2);
        if (a.version != null && a.version.length() > 0)
            label(p, "الإصدار " + App.digits(a.version), right - 18, 148, 12, Theme.DIM, 2);
        label(p, "مكالمة محاكاة في الوقت اللي تحدده.", right - 18, 174, 13, Theme.DIM, 2);

        // The address sits at H-16, so nothing may print below H-44: the body is
        // cut line-by-line before it can reach the address, never printed over it.
        // The block is centred between the top card and the address, so a tall screen
        // does not leave one big hole under the text.
        float bodyTop = 190, bodyLimit = p.H() - 64;   // centre between the card and the address's ink
        float step = 20;
        String[] body = {
            "حقوق النشر ٢٠٢٦ لامبو آبس",
            "التطبيق واسمه وتصميمه وكوده ملك لامبو آبس.",
            "ممنوع نسخ التطبيق أو توزيعه من غير إذن مكتوب.",
            "باستخدامك التطبيق انت موافق على الشروط.",
            "مفيش حساب ومفيش إنترنت، وكل حاجة بتتخزن على تليفونك.",
            "لازم الإشعارات تفضل مفتوحة عشان المكالمة تظهر."
        };
        float blockH = (body.length - 1) * step + 15;
        float centreBot = p.H() - 26;
        float cy = bodyTop + Math.max(0f, (centreBot - bodyTop - blockH) / 2f) + 11;
        for (String s : body) {
            if (cy + 4 > bodyLimit) break;
            label(p, s, right, cy, 12, Theme.DIM, 2);
            cy += step;
        }
        // Play requires a reachable privacy policy: its own row, never dropped with the body.
        label(p, "سياسة الخصوصية", right, p.H() - 42, 12, Theme.SEMI, 0xFF5AA9FF, 2);
        hot(a, "privacy", left, p.H() - 60, right, p.H() - 34);
    }

    // ---------- settings ----------
    static void settings(App a, P p) {
        float w = p.W();
        float right = w - PAD, left = PAD;
        backBtn(p, a, "back", w - 34, 44, Theme.TXT);
        p.text("الإعدادات", right - 52, 52, 20, Theme.BOLD, Theme.TXT, 2);

        float y = 100;
        p.rrect(left, y, right, y + 64, 20, Theme.CARD);
        p.text("اهتزاز وقت الرنة", right - 18, y + 38, 15, Theme.SEMI, Theme.TXT, 2);
        toggle(p, a, "togglevibrate", left + 70, y + 32, a.vibrate);

        y += 74;
        p.rrect(left, y, right, y + 64, 20, Theme.CARD);
        p.text("صوت الرنة", right - 18, y + 38, 15, Theme.SEMI, Theme.TXT, 2);
        toggle(p, a, "togglesound", left + 70, y + 32, a.sound);

        y += 82;
        p.rrect(left, y, right, y + 132, 20, Theme.CARD);
        p.text("الإشعارات", right - 18, y + 32, 15, Theme.SEMI, Theme.TXT, 2);
        label(p, a.notificationsOk ? "مفتوحة. المكالمة هتيجي وإنت بره التطبيق."
                        : "مقفولة. المكالمة هتظهر لما تفتح التطبيق.",
                right - 18, y + 60, 12, a.notificationsOk ? Theme.GREEN : Theme.AMBER, 2);
        if (!a.notificationsOk) {
            btn(p, a, "notifsettings", left + 14, y + 76, right - 14, y + 118,
                    "افتح إعدادات الإشعارات", 13, Theme.CARD2, Theme.CARD2, Theme.TXT, true);
        } else {
            label(p, "لو قفلتها، المكالمة مش هتيجي وإنت بره التطبيق.",
                    right - 18, y + 90, 11, Theme.DIM, 2);
        }

        y += 146;
        card(p, left, y, right, y + 96, Theme.CARD);
        label(p, "مخرج بيحاكي شاشة مكالمة.", right - 18, y + 32, 12, Theme.DIM, 2);
        label(p, "مش بيعمل مكالمات حقيقية ومش بيبعت ولا بيستقبل.", right - 18, y + 56, 12, Theme.DIM, 2);
        label(p, "الرنة اللي بتشوفها جزء من التطبيق.", right - 18, y + 80, 12, Theme.DIM, 2);
    }
}
