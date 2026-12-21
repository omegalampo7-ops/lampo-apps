import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the فكة launcher icon: a gold coin with an engraved ف on deep green. */
public class Icon {

    static Font bold;

    public static void main(String[] a) throws Exception {
        bold = Font.createFont(Font.TRUETYPE_FONT,
                new File("/home/sandbox/apps/fakka/assets/fonts/NotoSansArabic-Bold.ttf"));
        String res = "/home/sandbox/apps/fakka/res";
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
        ImageIO.write(big, "png", new File("/home/sandbox/apps/fakka/icon-512.png"));
        System.out.println("icons done");
    }

    /** full = draw the green plate too; otherwise only the coin (adaptive foreground). */
    static void paint(Graphics2D g, int size, boolean full) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        float s = size / 512f;
        g.scale(s, s);

        if (full) {
            RoundRectangle2D plate = new RoundRectangle2D.Float(0, 0, 512, 512, 116, 116);
            g.setPaint(new GradientPaint(0, 0, new Color(0x14, 0x45, 0x2F), 0, 512,
                    new Color(0x06, 0x12, 0x0D)));
            g.fill(plate);
            g.setClip(plate);
            g.setPaint(new RadialGradientPaint(new Point2D.Float(140, 90), 380,
                    new float[]{0f, 1f}, new Color[]{new Color(0x34, 0xD0, 0x8A, 60),
                    new Color(0x34, 0xD0, 0x8A, 0)}));
            g.fill(plate);
            g.setClip(null);
        }

        // back coins
        coin(g, 150, 372, 62, new Color(0xB9, 0x8C, 0x2A), new Color(0x8A, 0x66, 0x18));
        coin(g, 372, 152, 46, new Color(0xC9, 0x9A, 0x33), new Color(0x93, 0x6D, 0x1B));

        // shadow
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new Ellipse2D.Float(126, 388, 260, 40));

        // main coin
        coin(g, 256, 248, 132, new Color(0xFF, 0xD3, 0x7A), new Color(0xDE, 0x96, 0x2C));
        g.setColor(new Color(0xFF, 0xF0, 0xC4, 190));
        g.setStroke(new BasicStroke(6f));
        g.draw(new Ellipse2D.Float(256 - 112, 248 - 112, 224, 224));

        // engraved ف
        Font f = bold.deriveFont(150f);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics();
        String ch = "ف";
        int w = fm.stringWidth(ch);
        g.setColor(new Color(0x0B, 0x2A, 0x1E));
        g.drawString(ch, 256 - w / 2f, 248 + (fm.getAscent() - fm.getDescent()) / 2f);
    }

    static void coin(Graphics2D g, float cx, float cy, float r, Color light, Color dark) {
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx - r * 0.3f, cy - r * 0.35f),
                r * 1.6f, new float[]{0f, 1f}, new Color[]{light, dark}));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
        g.setColor(new Color(0, 0, 0, 40));
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }
}
