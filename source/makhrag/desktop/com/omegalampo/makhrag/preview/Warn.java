package com.omegalampo.makhrag.preview;

import com.omegalampo.makhrag.App;
import com.omegalampo.makhrag.Draw;
import com.omegalampo.makhrag.Store;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Renders the waiting screen with the exact-alarm and full-screen-intent notices on. */
public class Warn {
    static final int DW = 360, DH = 780;
    static final float SCALE = 2f;
    static class MapStore implements Store {
        final Map<String,String> m = new HashMap<>();
        public String get(String k,String d){String v=m.get(k);return v==null?d:v;}
        public void set(String k,String v){m.put(k,v);}
    }
    public static void main(String[] a) throws Exception {
        String out = a.length > 0 ? a[0] : "/tmp/mkwarn";
        String fonts = a.length > 1 ? a[1] : "/home/sandbox/apps/makhrag/assets/fonts";
        new File(out).mkdirs();
        App app = new App(new MapStore());
        app.host = new App.Host() {
            public void onChanged() {}
            public void haptic() {}
            public long now() { return 1766000000000L; }
            public void scheduleAlarm(App.Call c) {}
            public void cancelAlarm(long id) {}
            public void ringNow(String n) {}
            public void askNotificationPermission() {}
            public void openNotificationSettings() {}
            public void keepAwake(boolean on) {}
            public void askName() {}
            public void askTime() {}
            public boolean notificationsEnabled() { return true; }
            public void startRing() {}
            public void stopRing() {}
            public void setMuted(boolean on) {}
            public void setSpeaker(boolean on) {}
            public java.util.List<String[]> systemRingtones() { return new java.util.ArrayList<>(); }
            public void pickAudioFile() {}
        };
        app.scheduleNew("ماما", 1766000000000L + 5 * 60000L);
        app.exactOk = false;
        app.showFullScreenPrompt = true;
        BufferedImage img = new BufferedImage((int)(DW*SCALE), (int)(DH*SCALE), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        Draw.render(app, new AwtP(g, SCALE, DW, DH, fonts));
        g.dispose();
        ImageIO.write(img, "png", new File(out, "waiting-warnings.png"));
        System.out.println("wrote " + out + "/waiting-warnings.png  exactOk=" + app.exactOk + " prompt=" + app.showFullScreenPrompt);
    }
}
