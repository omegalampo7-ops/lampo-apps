import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Draws the مخرج launcher icon: a ringing handset on a deep night plate. */
public class Icon {

    public static void main(String[] a) throws Exception {
        String res = "/home/sandbox/apps/makhrag/res";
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
        ImageIO.write(big, "png", new File("/home/sandbox/apps/makhrag/icon-512.png"));
        System.out.println("icons done");
    }

    static void paint(Graphics2D g, int size, boolean full) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        float s = size / 512f;
        g.scale(s, s);

        if (full) {
            RoundRectangle2D plate = new RoundRectangle2D.Float(0, 0, 512, 512, 116, 116);
            g.setPaint(new GradientPaint(0, 0, new Color(0x1A, 0x23, 0x50), 0, 512,
                    new Color(0x05, 0x07, 0x0F)));
            g.fill(plate);
            g.setClip(plate);
            g.setPaint(new RadialGradientPaint(new Point2D.Float(150, 110), 400,
                    new float[]{0f, 1f}, new Color[]{new Color(0x6C, 0x8B, 0xFF, 70),
                    new Color(0x6C, 0x8B, 0xFF, 0)}));
            g.fill(plate);
            g.setClip(null);
        }

        // handset: thick U arc with two ear pieces, tilted
        AffineTransform old = g.getTransform();
        g.rotate(Math.toRadians(-38), 256, 256);
        g.setColor(new Color(0, 0, 0, 95));
        g.setStroke(new BasicStroke(64f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(256 - 96, 262 - 96, 192, 192, 178, -176, Arc2D.OPEN));
        g.setPaint(new GradientPaint(0, 150, new Color(0xF4, 0xF7, 0xFF), 0, 360,
                new Color(0xB4, 0xC2, 0xF0)));
        g.setStroke(new BasicStroke(54f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(256 - 96, 262 - 96, 192, 192, 178, -176, Arc2D.OPEN));
        g.fill(new Ellipse2D.Float(256 - 96 - 36, 262 - 36, 72, 72));
        g.fill(new Ellipse2D.Float(256 + 96 - 36, 262 - 36, 72, 72));
        g.setColor(new Color(0x6C, 0x8B, 0xFF, 110));
        g.setStroke(new BasicStroke(4f));
        g.draw(new Ellipse2D.Float(256 - 96 - 36, 262 - 36, 72, 72));
        g.draw(new Ellipse2D.Float(256 + 96 - 36, 262 - 36, 72, 72));
        g.setTransform(old);

        // ringing arcs, upper right, on top
        g.setStroke(new BasicStroke(15f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 3; i++) {
            g.setColor(new Color(0x6C, 0x8B, 0xFF, 230 - i * 60));
            double r = 168 + i * 36;
            g.draw(new Arc2D.Double(256 - r, 256 - r, r * 2, r * 2, 62, 40, Arc2D.OPEN));
        }

        // small green status dot
        g.setColor(new Color(0x35, 0xD0, 0x7F));
        g.fill(new Ellipse2D.Float(372, 372, 54, 54));
        g.setColor(new Color(0x05, 0x07, 0x0F));
        g.setStroke(new BasicStroke(8f));
        g.draw(new Ellipse2D.Float(372, 372, 54, 54));
    }
}
