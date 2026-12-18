import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/** 桌面预览用的 Api 替身：用 Graphics2D 画到内存图像，声音只打印 */
public class ApiDesktop {
    public int pw, ph;
    public double density = 2.0;
    public BufferedImage img;
    public Graphics2D g;
    public final Map<String, String> prefs = new HashMap<>();
    public final StringBuilder log = new StringBuilder();
    public StringBuilder speech = new StringBuilder();

    private int clipDepth = 0;
    private Stroke baseStroke = new BasicStroke(1f);

    public ApiDesktop(int w, int h, double density) {
        this.pw = w; this.ph = h; this.density = density;
        img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    public void bind(Graphics2D gg) { g = gg; }

    public int w() { return pw; }
    public int h() { return ph; }
    public double dp(double v) { return v * density; }

    public void clear(double c) {
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.Src);
        g.setColor(new Color((int) (long) c, true));
        g.fillRect(0, 0, pw, ph);
        g.setComposite(old);
    }

    public void rect(double x, double y, double ww, double hh, double c) {
        g.setColor(new Color((int) (long) c, true));
        g.fill(new Rectangle2D.Double(x, y, ww, hh));
    }

    public void rrect(double x, double y, double ww, double hh, double r, double c) {
        g.setColor(new Color((int) (long) c, true));
        g.fill(new RoundRectangle2D.Double(x, y, ww, hh, r * 2, r * 2));
    }

    public void strokeRect(double x, double y, double ww, double hh, double sw, double c) {
        g.setColor(new Color((int) (long) c, true));
        g.setStroke(new BasicStroke((float) sw));
        g.draw(new Rectangle2D.Double(x, y, ww, hh));
    }

    public void strokeRrect(double x, double y, double ww, double hh, double r, double sw, double c) {
        g.setColor(new Color((int) (long) c, true));
        g.setStroke(new BasicStroke((float) sw));
        g.draw(new RoundRectangle2D.Double(x, y, ww, hh, r * 2, r * 2));
    }

    public void circle(double cx, double cy, double r, double c) {
        g.setColor(new Color((int) (long) c, true));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    public void ellipse(double cx, double cy, double rx, double ry, double c) {
        g.setColor(new Color((int) (long) c, true));
        g.fill(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2));
    }

    public void line(double x1, double y1, double x2, double y2, double sw, double c) {
        g.setColor(new Color((int) (long) c, true));
        g.setStroke(new BasicStroke((float) sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    public void arc(double cx, double cy, double r, double s, double sweep, double sw, double c) {
        g.setColor(new Color((int) (long) c, true));
        g.setStroke(new BasicStroke((float) sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - r, cy - r, r * 2, r * 2, s, sweep, Arc2D.OPEN));
    }

    private Font font(double size, boolean bold) {
        return new Font("Noto Sans CJK SC", bold ? Font.BOLD : Font.PLAIN, (int) Math.max(6, size));
    }

    public void text(String s, double x, double y, double size, double c, int align, boolean bold) {
        g.setFont(font(size, bold));
        g.setColor(new Color((int) (long) c, true));
        FontMetrics fm = g.getFontMetrics();
        double xx = x;
        if (align == 1) xx = x - fm.stringWidth(s) / 2.0;
        else if (align == 2) xx = x - fm.stringWidth(s);
        g.drawString(s, (float) xx, (float) y);
    }

    public double measure(String s, double size, boolean bold) {
        g.setFont(font(size, bold));
        return g.getFontMetrics().stringWidth(s);
    }

    public void clip(double x, double y, double ww, double hh) {
        g.setClip(new Rectangle2D.Double(x, y, ww, hh));
        clipDepth++;
    }

    public void unclip() {
        if (clipDepth > 0) { g.setClip(null); clipDepth--; }
    }

    public void frameBegin() { }
    public void frameEnd() { }

    public void sfx(String n, double v) { log.append("[sfx] ").append(n).append("\n"); }
    public void setVolumes(double b, double s) { }
    public void bgm(String n, double v) { log.append("[bgm] ").append(n).append("\n"); }
    public void bgmStop() { }
    public void bgmVol(double v) { }
    public boolean bgmPlaying() { return false; }
    public void beep(double f, double ms, double l, double r) { }

    public void say(String t, boolean i) {
        speech.append(t).append("\n");
        if (speech.length() > 4000) speech = new StringBuilder(speech.substring(2000));
    }
    public void stopSay() { }
    public boolean ttsReady() { return true; }
    public void setSpeech(double r, double v) { }

    public static boolean SYSREAD = false;
    public static String announced = "";
    public boolean touchExploration() { return SYSREAD; }
    public void announce(String t) { announced = t; speech.append("[a11y]").append(t).append("\n"); }
    public void a11yRefresh() { }

    public void vibrate(double ms) { }
    public void toneStart(double hz, double g) { speech.append("[tone]").append(String.format("%.0f Hz", hz)).append("\n"); }
    public void toneStop() { speech.append("[tone]stop\n"); }

    // ---- 电台流播放桩 ----
    public static String radioUrl = "";
    public static String radioStateVal = "idle";
    public static int radioPlayCount = 0;
    public static int radioStopCount = 0;
    public void radioPlay(String url) {
        radioUrl = url; radioPlayCount++;
        radioStateVal = "preparing";
        speech.append("[radio]play ").append(url).append("\n");
    }
    public void radioStop() {
        radioStopCount++;
        radioStateVal = "idle";
        speech.append("[radio]stop\n");
    }
    public String radioState() { return radioStateVal; }
    public double now() { return System.currentTimeMillis(); }
    public String get(String k, String d) { return prefs.containsKey(k) ? prefs.get(k) : d; }
    public void put(String k, String v) { prefs.put(k, v); }
    public void log(String s) { log.append("[log] ").append(s).append("\n"); }
    public void exit() { }

    public BufferedImage image() { return img; }
}
