import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the حدوتة launcher icon: a golden story path that forks into two endings on night blue. */
public class Icon {

    public static void main(String[] a) throws Exception {
        String res = "/home/sandbox/apps/hadouta/res";
        Object[][] legacy = {{48, "mipmap-mdpi"}, {72, "mipmap-hdpi"}, {96, "mipmap-xhdpi"},
                {144, "mipmap-xxhdpi"}, {192, "mipmap-xxxhdpi"}};
        for (Object[] m : legacy) {
            File d = new File(res, (String) m[1]);
            d.mkdirs();
            int sz = (Integer) m[0];
            BufferedImage img = new BufferedImage(sz, sz, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            paint(g, sz, true);
            g.dispose();
            ImageIO.write(img, "png", new File(d, "ic_launcher.png"));
        }
        Object[][] fg = {{108, "mipmap-mdpi"}, {162, "mipmap-hdpi"}, {216, "mipmap-xhdpi"},
                {324, "mipmap-xxhdpi"}, {432, "mipmap-xxxhdpi"}};
        for (Object[] m : fg) {
            File d = new File(res, (String) m[1]);
            d.mkdirs();
            int sz = (Integer) m[0];
            BufferedImage img = new BufferedImage(sz, sz, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            paint(g, sz, false);
            g.dispose();
            ImageIO.write(img, "png", new File(d, "ic_launcher_foreground.png"));
        }
        BufferedImage big = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = big.createGraphics();
        paint(g, 512, true);
        g.dispose();
        ImageIO.write(big, "png", new File("/home/sandbox/apps/hadouta/icon-512.png"));
        System.out.println("hadouta icons done");
    }

    /** full = draw the night plate too; otherwise only the mark (adaptive foreground). */
    static void paint(Graphics2D g, int size, boolean full) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        float s = size / 512f;
        g.scale(s, s);

        if (full) {
            RoundRectangle2D plate = new RoundRectangle2D.Float(0, 0, 512, 512, 118, 118);
            g.setPaint(new GradientPaint(0, 0, new Color(0x1C, 0x16, 0x38), 0, 512,
                    new Color(0x08, 0x07, 0x12)));
            g.fill(plate);
            g.setClip(plate);
            g.setPaint(new RadialGradientPaint(new Point2D.Float(256, 150), 420,
                    new float[]{0f, 1f}, new Color[]{new Color(0x6A, 0x55, 0xC8, 70),
                    new Color(0x6A, 0x55, 0xC8, 0)}));
            g.fill(plate);
            // moon crescent, top right (real crescent shape, no cut disc)
            Area moon = new Area(new Ellipse2D.Float(372, 58, 84, 84));
            moon.subtract(new Area(new Ellipse2D.Float(348, 44, 84, 84)));
            g.setColor(new Color(0xFF, 0xE7, 0xB0, 215));
            g.fill(moon);
            g.setClip(null);
        } else {
            // adaptive foreground: keep the mark inside the safe zone
            g.translate(256, 256);
            g.scale(0.76, 0.76);
            g.translate(-256, -256);
        }

        // the story path: one trunk, a fork, two endings
        Path2D trunk = new Path2D.Float();
        trunk.moveTo(256, 412);
        trunk.curveTo(256, 372, 256, 344, 256, 300);
        Path2D left = new Path2D.Float();
        left.moveTo(256, 300);
        left.curveTo(238, 226, 196, 196, 152, 168);
        Path2D right = new Path2D.Float();
        right.moveTo(256, 300);
        right.curveTo(274, 226, 316, 196, 360, 168);

        g.setStroke(new BasicStroke(40f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x6B, 0x52, 0x1A, 160));
        g.draw(trunk); g.draw(left); g.draw(right);

        g.setStroke(new BasicStroke(28f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xF2, 0xC1, 0x4E));
        g.draw(trunk); g.draw(left); g.draw(right);

        // scene node on the trunk
        node(g, 256, 300, 30);
        // the two endings
        node(g, 152, 168, 34);
        node(g, 360, 168, 34);
        // start
        node(g, 256, 412, 30);
    }

    static void node(Graphics2D g, float cx, float cy, float r) {
        g.setColor(new Color(0x0B, 0x0A, 0x14, 200));
        g.fill(new Ellipse2D.Float(cx - r - 6, cy - r - 6, (r + 6) * 2, (r + 6) * 2));
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx - r * 0.3f, cy - r * 0.4f),
                r * 1.7f, new float[]{0f, 1f},
                new Color[]{new Color(0xFF, 0xEE, 0xC2), new Color(0xF2, 0xC1, 0x4E)}));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }
}
