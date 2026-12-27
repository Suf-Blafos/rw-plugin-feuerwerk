package feuerwerk;

import java.util.*;

/** Umrisse der Figuren als Punktlisten (Radius etwa 1). An jedem Punkt zuendet ein feines Mini-Feuerwerk. */
final class Form {
    /** farbe = 0 oder 1 bei Figuren, Farbnummer bei Bildern. */
    record Stern(float x, float y, int farbe) {}
    static final Set<String> FIGUREN = Set.of("ring", "saturn", "herz", "stern", "smiley", "schneeflocke", "galaxie", "schmetterling", "blume", "tannenbaum");

    private final List<Stern> l = new ArrayList<>();
    private Form() {}
    private void p(double x, double y, int f) { l.add(new Stern((float) x, (float) y, f)); }
    private interface Kurve { double[] punkt(double t); }
    /** Verteilt n Punkte gleichmaessig auf einer geschlossenen Kurve (t = 0..1). */
    private void kurve(Kurve k, int n, int farbe) {
        int fein = 3000; double[] weg = new double[fein + 1], a = k.punkt(0);
        for (int i = 1; i <= fein; i++) { double[] b = k.punkt(i / (double) fein); weg[i] = weg[i - 1] + Math.hypot(b[0] - a[0], b[1] - a[1]); a = b; }
        for (int i = 0, j = 0; i < n; i++) { while (weg[j] < weg[fein] * i / n) j++; double[] q = k.punkt(j / (double) fein); p(q[0], q[1], farbe); }
    }
    private void linie(double x0, double y0, double x1, double y1, double schritt, int f) {
        int n = Math.max(1, (int) Math.round(Math.hypot(x1 - x0, y1 - y0) / schritt)); for (int i = 0; i < n; i++) p(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, f);
    }

    static List<Stern> bauen(String name) {
        Form f = new Form();
        switch (name) {
            case "ring" -> { f.kurve(t -> new double[]{Math.cos(t * 2 * Math.PI), Math.sin(t * 2 * Math.PI)}, 34, 0); f.kurve(t -> new double[]{.52 * Math.cos(t * 2 * Math.PI), .52 * Math.sin(t * 2 * Math.PI)}, 18, 1); }
            case "saturn" -> f.kurve(t -> { double a = t * 2 * Math.PI, x = Math.cos(a) * 1.05, y = Math.sin(a) * .28; return new double[]{x * .94 - y * .34, x * .34 + y * .94}; }, 40, 1);
            case "herz" -> {
                f.kurve(q -> { double t = Math.PI * 2 * q; return new double[]{Math.pow(Math.sin(t), 3), (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16.5 + .08}; }, 60, 0);
            }
            case "stern" -> {
                for (int j = 0; j < 2; j++) for (int i = 0; i < 10; i++) {
                    double g = j == 0 ? 1 : .5, a = Math.PI / 2 + i * Math.PI / 5, b = a + Math.PI / 5, r = (i % 2 == 0 ? 1 : .42) * g, q = (i % 2 == 0 ? .42 : 1) * g;
                    f.linie(r * Math.cos(a), r * Math.sin(a), q * Math.cos(b), q * Math.sin(b), .165, j);
                }
            }
            case "smiley" -> {
                f.kurve(t -> new double[]{Math.cos(t * 2 * Math.PI), Math.sin(t * 2 * Math.PI)}, 36, 0);
                for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) f.p(s * .36 + .05 * Math.cos(i * Math.PI / 2), .33 + .13 * Math.sin(i * Math.PI / 2), 1);
                for (int i = 0; i <= 10; i++) { double a = Math.toRadians(205 + 130 * i / 10.0); f.p(.62 * Math.cos(a), .02 + .62 * Math.sin(a), 1); }
            }
            case "schneeflocke" -> {
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI / 2 + i * Math.PI / 3; for (int k = 1; k <= 6; k++) f.p(Math.cos(a) * k / 6, Math.sin(a) * k / 6, 0);
                    for (int s = -1; s <= 1; s += 2) for (int k = 1; k <= 2; k++) { double w = a + s * Math.PI / 3.4, g = k * .16; f.p(Math.cos(a) * .6 + Math.cos(w) * g, Math.sin(a) * .6 + Math.sin(w) * g, 1); }
                }
                f.p(0, 0, 1);
            }
            case "galaxie" -> { for (int m = 0; m < 4; m++) for (int k = 0; k < 15; k++) { double t = k / 15.0, a = m * Math.PI / 2 + t * 4.2, r = .1 + .9 * t; f.p(Math.cos(a) * r, Math.sin(a) * r, m % 2); } }
            case "schmetterling" -> {
                for (int s = -1; s <= 1; s += 2) { double q = s;
                    f.kurve(t -> { double a = t * 2 * Math.PI; return new double[]{q * (.52 + .42 * Math.cos(a) + .1 * Math.sin(a)), .36 + .42 * Math.sin(a) + .16 * Math.cos(a)}; }, 20, 0);
                    f.kurve(t -> { double a = t * 2 * Math.PI; return new double[]{q * (.38 + .28 * Math.cos(a)), -.42 + .3 * Math.sin(a) - .08 * Math.cos(a)}; }, 13, 1); }
                f.linie(0, .5, 0, -.6, .16, 1);
            }
            case "blume" -> {
                for (int m = 0; m < 6; m++) { double a = m * Math.PI / 3 + Math.PI / 6; f.kurve(q -> { double t = q * 2 * Math.PI, u = .64 + .36 * Math.cos(t), v = .24 * Math.sin(t); return new double[]{u * Math.cos(a) - v * Math.sin(a), u * Math.sin(a) + v * Math.cos(a)}; }, 10, 0); }
                for (int i = 0; i < 6; i++) f.p(.13 * Math.cos(i * Math.PI / 3), .13 * Math.sin(i * Math.PI / 3), 1);
            }
            case "tannenbaum" -> {
                double[][] u = {{0, .85}, {.34, .4}, {.17, .4}, {.52, -.08}, {.28, -.08}, {.72, -.6}, {.13, -.6}, {.13, -.9}};
                for (int s = -1; s <= 1; s += 2) for (int i = 1; i < u.length; i++) f.linie(s * u[i - 1][0], u[i - 1][1], s * u[i][0], u[i][1], .135, 0);
                double[][] k = {{0, .5}, {-.1, .2}, {.14, .1}, {-.24, -.2}, {.05, -.15}, {.3, -.24}, {-.42, -.45}, {-.1, -.42}, {.2, -.45}}; for (double[] q : k) f.p(q[0], q[1], 1);
                f.p(0, 1, 1);
            }
            default -> throw new IllegalArgumentException(name);
        }
        return f.l;
    }
}
