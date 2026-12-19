import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.byted.idea.spatial.common.utils.SdfGenerator;

/**
 * Optional asset authoring tool. Run at the repository root with JDK 21 and
 * java -cp "/path/to/SpatialPlugin/lib/*" tools/HouseHeroIcon.java
 * The generated PNGs are checked in. Building the app does not need the plugin.
 */
class HouseHeroIcon {
    static final int N = 1024;

    static Shape house() {
        Path2D p = new Path2D.Double();
        p.moveTo(456, 238);
        p.quadTo(512, 194, 568, 238);
        p.lineTo(766, 395);
        p.quadTo(802, 423, 802, 475);
        p.lineTo(802, 701);
        p.curveTo(802, 762, 770, 798, 705, 798);
        p.lineTo(319, 798);
        p.curveTo(254, 798, 222, 762, 222, 701);
        p.lineTo(222, 475);
        p.quadTo(222, 423, 258, 395);
        p.closePath();
        return p;
    }

    static Shape sparkle(double cx, double cy, double r) {
        Path2D p = new Path2D.Double();
        p.moveTo(-.10, -.92);
        p.quadTo(0, -1.12, .10, -.92);
        for (int k = 0; k < 4; k++) {
            p.curveTo(.23, -.36, .36, -.23, .92, -.10);
            if (k < 3) {
                p.quadTo(1.12, 0, .92, .10);
                p.transform(AffineTransform.getQuadrantRotateInstance(-1));
            }
        }
        p.closePath();
        AffineTransform t = AffineTransform.getTranslateInstance(cx, cy);
        t.scale(r, r);
        return t.createTransformedShape(p);
    }

    static BufferedImage layer(boolean foreground, boolean smooth) {
        BufferedImage im = new BufferedImage(N, N, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        if (smooth) g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (foreground) {
            Area shape = new Area(house());
            AffineTransform inset = AffineTransform.getTranslateInstance(89.6, 89.6);
            inset.scale(.825, .825);
            shape.subtract(shape.createTransformedArea(inset));
            shape.add(new Area(sparkle(512, 542, 147)));
            g.setColor(new Color(0x035D64));
            g.fill(shape);
            g.setColor(new Color(0x00A383));
            g.fill(sparkle(766, 264, 79));
        } else {
            g.setPaint(new RadialGradientPaint(290, 10, 1050, new float[]{0, 1},
                new Color[]{new Color(0xEDFFF7), new Color(0x84EFCD)}));
            if (smooth) {
                g.fill(new Ellipse2D.Double(0, 0, N, N));
            } else {
                // Use exact pixel centres so the entire inscribed disk is opaque.
                g.fillRect(0, 0, N, N);
                for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) {
                    double dx = x + .5 - N / 2., dy = y + .5 - N / 2.;
                    if (dx * dx + dy * dy > N * N / 4.) im.setRGB(x, y, 0);
                }
            }
        }
        g.dispose();
        return im;
    }

    static BufferedImage sdf(BufferedImage layer) {
        byte[] src = new byte[N * N * 4], dst = new byte[src.length];
        for (int i = 0; i < N * N; i++)
            src[4 * i + 3] = (byte) (layer.getRGB(i % N, i / N) >>> 24);
        // The PICO Spatial Plugin 6.2.3 distance mode uses only the source alpha.
        SdfGenerator.INSTANCE.generateRaw(src, dst, N, N, 32f, 0f, 0f, SdfGenerator.RGBFillMode.Distance, 200);
        BufferedImage result = new BufferedImage(N, N, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < N * N; i++) {
            int d = dst[4 * i + 3] & 255;
            result.setRGB(i % N, i / N, 0x01010101 * d);
        }
        return result;
    }

    public static void main(String... args) throws IOException {
        File res = new File("app/src/main/res");
        for (int i = 0; i <= 1; i++) {
            BufferedImage layer = layer(i == 1, false);
            ImageIO.write(layer, "png", new File(res, "drawable-nodpi/icon_3d_layer_" + i + ".png"));
            ImageIO.write(sdf(layer), "png", new File(res, "drawable-nodpi/icon_3d_sdf_" + i + ".png"));
        }
        BufferedImage logo = layer(false, true);
        Graphics2D g = logo.createGraphics();
        g.drawImage(layer(true, true), 0, 0, null);
        g.dispose();
        ImageIO.write(logo, "png", new File(res, "mipmap-xxxhdpi/ic_house_hero.png"));
    }
}
