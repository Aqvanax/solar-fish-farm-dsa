package fishpond.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.JComponent;

/**
 * One tank drawn for the farmer: water colour follows oxygen, bubbles only while
 * the aerator draws power, fish swim up to the surface to gulp air when oxygen is
 * below the threshold. The status under the tank is word + symbol + colour.
 * Sprites are small pixel art scaled by whole numbers with nearest-neighbour.
 */
@SuppressWarnings("serial") // Swing components are never serialised here.
final class TankView extends JComponent {

    static final Color GOOD = new Color(0x1b7f3b);
    static final Color WATCH = new Color(0xa15c00);
    static final Color BAD = new Color(0xc62828);
    private static final Color CLEAR_WATER = new Color(0x3fa7d6);
    private static final Color MURKY_WATER = new Color(0x7d8a4a);
    private static final Color SAND = new Color(0xc9a66b);
    private static final Color FRAME = new Color(0x37474f);
    private static final Color TEXT = new Color(0x263238);
    /** Above the threshold but closer than this counts as "Watch". */
    private static final double WATCH_BAND = 0.5;
    private static final int FISH = 3;
    private static final int FISH_SCALE = 4;
    private static final int PROP_SCALE = 3;
    private static final int BUBBLE_SCALE = 3;
    private static final int BUBBLE_CLUSTERS = 4;
    private static final int BUBBLE_FRAME_WIDTH = 23;
    private static final int SAND_HEIGHT = 26;

    /** Pixel-art sprites (CC0, see assets/CREDITS.md); a missing file draws a plain shape instead. */
    record Sprites(BufferedImage fish, BufferedImage[] bubbleFrames, BufferedImage[] plants,
            BufferedImage[] sandMounds) {

        static Sprites load(File dir) {
            return new Sprites(read(dir, "fish_tilapia.png"), frames(read(dir, "bubbles.png")),
                    new BufferedImage[] {read(dir, "plant_seaweed_3.png"), read(dir, "plant_bush_weed_1.png"),
                            read(dir, "plant_seaweed_1.png")},
                    new BufferedImage[] {read(dir, "sand_mound_2.png"), read(dir, "sand_mound_4.png")});
        }

        /** The bubble strip holds 4 frames side by side: a cluster that spreads out as it rises. */
        private static BufferedImage[] frames(BufferedImage strip) {
            if (strip == null) {
                return new BufferedImage[] {null};
            }
            int n = strip.getWidth() / BUBBLE_FRAME_WIDTH;
            BufferedImage[] out = new BufferedImage[n];
            for (int i = 0; i < n; i++) {
                out[i] = strip.getSubimage(i * BUBBLE_FRAME_WIDTH, 0, BUBBLE_FRAME_WIDTH, strip.getHeight());
            }
            return out;
        }

        private static BufferedImage read(File dir, String name) {
            try {
                return ImageIO.read(new File(dir, name));
            } catch (IOException e) {
                System.err.println("asset " + name + " not loaded (" + e.getMessage() + "), drawing a shape");
                return null;
            }
        }
    }

    private final int number;
    private final double threshold;
    private final Sprites sprites;
    private double oxygen = Double.NaN;
    private boolean aeratorRunning;
    private double phase;
    private int fontSize = 16;

    TankView(int number, double threshold, Sprites sprites) {
        this.number = number;
        this.threshold = threshold;
        this.sprites = sprites;
        phase = number * 1.7; // tanks out of step, so the fish don't swim in lockstep
        setPreferredSize(new Dimension(280, 360));
    }

    void show(double oxygenMgL, boolean running) {
        oxygen = oxygenMgL;
        aeratorRunning = running;
        repaint();
    }

    void tick(double seconds) {
        phase += seconds;
        repaint();
    }

    void setFontSize(int size) {
        fontSize = size;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        int statusHeight = fontSize * 5;
        int x = 6;
        int y = fontSize * 2 + 4;
        int w = getWidth() - 12;
        int h = Math.max(120, getHeight() - y - statusHeight - 8);
        g.setFont(new Font(MainWindow.FONT, Font.BOLD, fontSize + 4));
        g.setColor(TEXT);
        g.drawString("Tank " + number, x, fontSize + 8);
        drawTank(g, x, y, w, h);
        drawStatus(g, x, y + h + fontSize + 14);
        g.dispose();
    }

    private void drawTank(Graphics2D g, int x, int y, int w, int h) {
        Shape tank = new RoundRectangle2D.Double(x, y, w, h, 18, 18);
        g.setColor(waterColor());
        g.fill(tank);
        Shape oldClip = g.getClip();
        g.clip(tank);
        int ground = y + h - SAND_HEIGHT;
        planted(g, sprites.sandMounds()[0], x + w * 0.22, ground + 8);
        planted(g, sprites.sandMounds()[1], x + w * 0.75, ground + 8);
        g.setColor(SAND);
        g.fillRect(x, ground, w, SAND_HEIGHT);
        planted(g, sprites.plants()[0], x + 34, ground + 4);
        planted(g, sprites.plants()[1], x + w - 96, ground + 4);
        planted(g, sprites.plants()[2], x + w - 40, ground + 4);
        if (aeratorRunning) {
            drawBubbles(g, x + w / 2.0, y, ground);
        }
        drawFish(g, x, y, w, h);
        g.setClip(oldClip);
        g.setStroke(new BasicStroke(4));
        g.setColor(FRAME);
        g.draw(tank);
    }

    /** Clusters rise from the aerator outlet on the floor and spread out (next frame) as they go up. */
    private void drawBubbles(Graphics2D g, double cx, int top, int bottom) {
        BufferedImage[] frames = sprites.bubbleFrames();
        double height = bottom - top;
        for (int k = 0; k < BUBBLE_CLUSTERS; k++) {
            double risen = (phase * 70 + k * height / BUBBLE_CLUSTERS) % height;
            int frame = Math.min(frames.length - 1, (int) (risen / height * frames.length));
            double bx = cx + 10 * Math.sin(phase * 2 + k);
            sprite(g, frames[frame], bx, bottom - 40 - risen, BUBBLE_SCALE, false, 0);
        }
    }

    /** The sprite faces left; a fish swimming right is mirrored. Low oxygen: fish gulp at the surface, nose up. */
    private void drawFish(Graphics2D g, int x, int y, int w, int h) {
        boolean low = oxygen < threshold;
        for (int i = 0; i < FISH; i++) {
            double speed = 0.5 + 0.2 * i;
            double angle = phase * speed + i * 2.1;
            double cx = x + w / 2.0 + Math.sin(angle) * (w / 2.0 - 50);
            boolean right = Math.cos(angle) > 0;
            double cy = low ? y + 30 + 4 * Math.sin(phase * 4 + i)
                    : y + h * (0.25 + 0.18 * i) + 6 * Math.sin(phase * 1.5 + i);
            double tilt = low ? (right ? -0.45 : 0.45) : 0;
            sprite(g, sprites.fish(), cx, cy, FISH_SCALE, right, tilt);
        }
    }

    private void drawStatus(Graphics2D g, int x, int y) {
        String word;
        Color colour;
        if (Double.isNaN(oxygen)) {
            word = "… No reading yet";
            colour = Color.GRAY;
        } else if (oxygen >= threshold + WATCH_BAND) {
            word = "✔ Good";
            colour = GOOD;
        } else if (oxygen >= threshold) {
            word = "⚠ Watch";
            colour = WATCH;
        } else {
            word = "✖ Low oxygen";
            colour = BAD;
        }
        g.setFont(new Font(MainWindow.FONT, Font.BOLD, fontSize + 4));
        g.setColor(colour);
        g.drawString(word, x, y);
        g.setFont(new Font(MainWindow.FONT, Font.PLAIN, fontSize));
        g.setColor(TEXT);
        int line = fontSize + 8;
        // Clamp the shown value: a tiny negative from the simulation would print as "-0.0".
        g.drawString(String.format("O2 %.1f mg/L (need ≥ %.0f)", Math.max(0.0, oxygen), threshold), x, y + line);
        g.drawString("Aerator: " + (aeratorRunning ? "running" : "off"), x, y + 2 * line);
    }

    private Color waterColor() {
        if (Double.isNaN(oxygen)) {
            return CLEAR_WATER;
        }
        double t = Math.max(0, Math.min(1, (oxygen - (threshold - 1)) / 3));
        return new Color(mix(MURKY_WATER.getRed(), CLEAR_WATER.getRed(), t),
                mix(MURKY_WATER.getGreen(), CLEAR_WATER.getGreen(), t),
                mix(MURKY_WATER.getBlue(), CLEAR_WATER.getBlue(), t));
    }

    private static int mix(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * t);
    }

    /** A prop standing on the floor: bottom edge at {@code groundY}. */
    private static void planted(Graphics2D g, BufferedImage img, double cx, double groundY) {
        double half = img == null ? 8 : img.getHeight() * PROP_SCALE / 2.0;
        sprite(g, img, cx, groundY - half, PROP_SCALE, false, 0);
    }

    /** Draws {@code img} centred on (cx, cy) at {@code scale}x, rotated then mirrored if asked. */
    private static void sprite(Graphics2D g, BufferedImage img, double cx, double cy, int scale, boolean flip,
            double angle) {
        AffineTransform saved = g.getTransform();
        g.translate(cx, cy);
        g.rotate(angle);
        if (flip) {
            g.scale(-1, 1);
        }
        if (img != null) {
            int w = img.getWidth() * scale;
            int h = img.getHeight() * scale;
            g.drawImage(img, -w / 2, -h / 2, w, h, null);
        } else {
            g.setColor(Color.GRAY);
            g.fill(new Ellipse2D.Double(-8 * scale, -4 * scale, 16 * scale, 8 * scale));
        }
        g.setTransform(saved);
    }
}
