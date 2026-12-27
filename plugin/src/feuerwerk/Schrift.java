package feuerwerk;

import java.text.Normalizer;
import java.util.*;

/** Strichschrift: jeder Buchstabe besteht aus Linien und Boegen, die in gleichmaessige Leuchtpunkte zerlegt werden. */
final class Schrift {
    /** Hoehe eines Grossbuchstabens in Rastereinheiten. */
    static final float HOEHE = 6f;
    private static final float SCHRITT = 0.75f, LUECKE = 2.025f, ZEILE = 10.12f;

    static final class Zeichen {
        final float breite;          // in Buchstabenhoehen
        final float[][] punkte;      // x (0 = Mitte), y (0 = Mitte), in Buchstabenhoehen
        Zeichen(float b, float[][] p) { breite = b; punkte = p; }
    }
    /** Ein gesetzter Buchstabe: Mittelpunkt relativ zur Textmitte, in Buchstabenhoehen. */
    static final class Platz {
        final char c; final float x, y;
        Platz(char c, float x, float y) { this.c = c; this.x = x; this.y = y; }
    }
    static final class Satz {
        final List<Platz> plaetze = new ArrayList<>();
        float breite, hoehe;
    }

    private static final Map<Character, String> S = new HashMap<>();
    private static final Map<Character, Zeichen> FERTIG = new HashMap<>();
    private static void d(char c, String s) { S.put(c, s); }
    static {
        d('A', "L0,0 2.1,6 4.2,0;L0.75,2.1 3.45,2.1");
        d('B', "L2.3,6 0,6 0,0 2.3,0;L0,3.2 2.3,3.2;A2.3,4.6,1.4,1.4,90,-90;A2.3,1.6,1.7,1.6,90,-90");
        d('C', "A2.2,3,2.2,3,48,312");
        d('D', "L1.6,6 0,6 0,0 1.6,0;A1.6,3,2.5,3,90,-90");
        d('E', "L3.6,6 0,6 0,0 3.6,0;L0,3.1 2.8,3.1");
        d('F', "L3.6,6 0,6 0,0;L0,3.1 2.8,3.1");
        d('G', "A2.2,3,2.2,3,48,325;L4.1,1.3 4.1,2.8 2.5,2.8");
        d('H', "L0,0 0,6;L4,0 4,6;L0,3 4,3");
        d('I', "L0,0 0,6");
        d('J', "L3,6 3,1.6;A1.5,1.6,1.5,1.6,0,-170");
        d('K', "L0,0 0,6;L3.8,6 0,2.3;L1.35,3.6 4,0");
        d('L', "L0,6 0,0 3.5,0");
        d('M', "L0,0 0,6 2.4,2.2 4.8,6 4.8,0");
        d('N', "L0,0 0,6 4,0 4,6");
        d('O', "A2.3,3,2.3,3,0,360");
        d('P', "L2.2,6 0,6 0,0;L0,2.8 2.2,2.8;A2.2,4.4,1.7,1.6,90,-90");
        d('Q', "A2.3,3,2.3,3,0,360;L2.9,1.5 4.6,-0.4");
        d('R', "L2.2,6 0,6 0,0;L0,2.8 2.2,2.8;A2.2,4.4,1.7,1.6,90,-90;L2,2.8 4,0");
        d('S', "A2,4.5,1.9,1.5,30,270;A2,1.5,2,1.5,90,-150");
        d('T', "L0,6 4.2,6;L2.1,6 2.1,0");
        d('U', "L0,6 0,2;A2,2,2,2,180,360;L4,2 4,6");
        d('V', "L0,6 2.1,0 4.2,6");
        d('W', "L0,6 1.4,0 2.9,4.8 4.4,0 5.8,6");
        d('X', "L0,0 4,6;L0,6 4,0");
        d('Y', "L0,6 2,3 4,6;L2,3 2,0");
        d('Z', "L0,6 4,6 0,0 4,0");
        d('\u00c4', S.get('A') + ";P1,7.3;P3.2,7.3");
        d('\u00d6', S.get('O') + ";P1.4,7.4;P3.2,7.4");
        d('\u00dc', S.get('U') + ";P1.1,7.3;P2.9,7.3");
        d('\u1e9e', "L0,0 0,4.4;A1.5,4.4,1.5,1.6,180,0;L3,4.4 1.7,3.3;A1.7,1.65,1.9,1.65,90,-100");
        d('0', "A2,3,2,3,0,360;P2,3");
        d('1', "L0,4.6 1.5,6 1.5,0");
        d('2', "A1.95,4.2,1.9,1.8,165,-25;L3.6,3.3 0,0 4,0");
        d('3', "A1.8,4.6,1.7,1.4,150,-90;A1.8,1.6,2,1.6,90,-150");
        d('4', "L3,0 3,6 0,1.8 4.2,1.8");
        d('5', "L3.6,6 0.4,6 0.2,3.4;A1.8,2,2,2,140,-150");
        d('6', "A2,1.9,1.95,1.9,0,360;L0.25,2.7 2.6,6");
        d('7', "L0,6 4,6 1.4,0");
        d('8', "A2,4.6,1.6,1.4,0,360;A2,1.6,1.95,1.6,0,360");
        d('9', "A1.95,4.1,1.95,1.9,0,360;L3.7,3.3 1.35,0");
        d('.', "P0,0"); d(',', "L0.3,0.3 0,-1"); d(':', "P0,1;P0,3.6"); d(';', "P0.3,3.6;L0.3,0.5 0,-0.8");
        d('!', "L0,6 0,1.9;P0,0"); d('?', "A1.8,4.4,1.8,1.6,170,-60;L2.6,2.95 1.8,1.8;P1.8,0");
        d('-', "L0,3 2.4,3"); d('_', "L0,0 4,0"); d('+', "L0,3 3,3;L1.5,1.5 1.5,4.5"); d('=', "L0,2.2 3,2.2;L0,3.8 3,3.8");
        d('/', "L0,-0.3 2.8,6.3"); d('\'', "L0,6 0,4.7"); d('"', "L0,6 0,4.7;L1.3,6 1.3,4.7");
        d('(', "A2.6,3,2.6,3.7,130,230"); d(')', "A-1,3,2.6,3.7,50,-50");
        d('*', "L1.5,2.6 1.5,5.4;L0.3,3.3 2.7,4.7;L0.3,4.7 2.7,3.3");
        d('#', "L0.6,0.5 1.4,5.5;L2.6,0.5 3.4,5.5;L0,2 3.8,2;L0.2,4 4,4");
        d('%', "L0.3,0 3.9,6;A0.9,4.9,0.9,1.1,0,360;A3.3,1.1,0.9,1.1,0,360");
        d('&', "L4,0 0.9,4.3;A1.9,4.8,1.15,1.2,205,-40;L2.7,3.9 0.7,2.7;A1.7,1.5,1.7,1.5,140,325;L3.1,0.8 4.1,2.5");
        d('\u20ac', "A2.6,3,2.2,3,48,312;L-0.3,3.7 2.7,3.7;L-0.3,2.4 2.5,2.4");
        d('\u2665', "HERZ"); d('\u2605', "STERN"); d('\u263a', "A3,3,3,3,0,360;P1.9,4.2;P4.1,4.2;A3,2.7,1.7,1.5,200,340");
    }
    /** Zeichen, die der Editor als Sonderzeichen anbietet. */
    static final String SONDER = "\u2665\u2605\u263a";

    private Schrift() {}

    /** Vereinheitlicht den Text: Grossbuchstaben, bekannte Ersatzzeichen, Akzente entfernt. */
    static String bereinigen(String t) {
        StringBuilder b = new StringBuilder();
        t = t.replace("<3", "\u2665").replace("(*)", "\u2605").replace("\u2764", "\u2665").replace(":)", "\u263a").replace(":-)", "\u263a")
             .replace("\u00df", "\u1e9e").replace("\u2013", "-").replace("\u2019", "'").replace("\u2b50", "\u2605");
        for (int i = 0; i < t.length(); i++) {
            char c = Character.toUpperCase(t.charAt(i));
            if (c == '\n' || c == '|') { b.append('\n'); continue; }
            if (c == ' ' || S.containsKey(c)) { b.append(c); continue; }
            String n = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD);
            if (!n.isEmpty() && S.containsKey(n.charAt(0))) b.append(n.charAt(0));
        }
        return b.toString();
    }

    static synchronized Zeichen zeichen(char c) {
        Zeichen z = FERTIG.get(c);
        if (z == null) FERTIG.put(c, z = bauen(S.get(c)));
        return z;
    }

    private static Zeichen bauen(String def) {
        List<float[]> p = new ArrayList<>();
        if (def.equals("HERZ")) {
            for (int i = 0; i < 26; i++) {
                double t = Math.PI * 2 * i / 26;
                dazu(p, 3.1 + 3.1 * Math.pow(Math.sin(t), 3), 3.3 + (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) * 0.2);
            }
        } else if (def.equals("STERN")) {
            for (int i = 0; i < 10; i++) {
                double a = Math.PI / 2 + i * Math.PI / 5, b = a + Math.PI / 5, r = i % 2 == 0 ? 3.4 : 1.45, q = i % 2 == 0 ? 1.45 : 3.4;
                strecke(p, 3.2 + r * Math.cos(a), 2.9 + r * Math.sin(a), 3.2 + q * Math.cos(b), 2.9 + q * Math.sin(b));
            }
        } else for (String teil : def.split(";")) {
            char art = teil.charAt(0);
            String[] w = teil.substring(1).split(" ");
            if (art == 'P') { float[] a = zahlen(w[0]); dazu(p, a[0], a[1]); }
            else if (art == 'L') {
                for (int i = 1; i < w.length; i++) { float[] a = zahlen(w[i - 1]), b = zahlen(w[i]); strecke(p, a[0], a[1], b[0], b[1]); }
            } else {
                float[] a = zahlen(w[0]);
                double von = Math.toRadians(a[4]), bis = Math.toRadians(a[5]), len = 0;
                int fein = 200; double[] weg = new double[fein + 1];
                for (int i = 1; i <= fein; i++) {
                    double u = von + (bis - von) * (i - 1) / fein, v = von + (bis - von) * i / fein;
                    len += Math.hypot(a[2] * (Math.cos(v) - Math.cos(u)), a[3] * (Math.sin(v) - Math.sin(u))); weg[i] = len;
                }
                int n = Math.max(2, (int) Math.round(len / SCHRITT)), k = 0;
                boolean rund = Math.abs(a[5] - a[4]) >= 359.9;
                for (int i = 0; i <= (rund ? n - 1 : n); i++) {
                    while (k < fein && weg[k] < len * i / n - 1e-6) k++;
                    double v = von + (bis - von) * k / fein;
                    dazu(p, a[0] + a[2] * Math.cos(v), a[1] + a[3] * Math.sin(v));
                }
            }
        }
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (float[] q : p) { min = Math.min(min, q[0]); max = Math.max(max, q[0]); }
        float[][] r = new float[p.size()][];
        for (int i = 0; i < r.length; i++) r[i] = new float[]{(p.get(i)[0] - (min + max) / 2) / HOEHE, (p.get(i)[1] - 3f) / HOEHE};
        return new Zeichen((max - min) / HOEHE, r);
    }
    private static float[] zahlen(String s) {
        String[] t = s.split(","); float[] f = new float[t.length];
        for (int i = 0; i < f.length; i++) f[i] = Float.parseFloat(t[i]);
        return f;
    }
    private static void strecke(List<float[]> p, double x0, double y0, double x1, double y1) {
        int n = Math.max(1, (int) Math.round(Math.hypot(x1 - x0, y1 - y0) / SCHRITT));
        for (int i = 0; i <= n; i++) dazu(p, x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n);
    }
    private static void dazu(List<float[]> p, double x, double y) {
        for (float[] q : p) if (Math.hypot(q[0] - x, q[1] - y) < SCHRITT * 0.6) return;
        p.add(new float[]{(float) x, (float) y});
    }

    /** Bricht lange Zeilen an Leerzeichen um. */
    static List<String> zeilen(String text, int max) {
        List<String> r = new ArrayList<>();
        for (String z : bereinigen(text).split("\n")) {
            StringBuilder b = new StringBuilder();
            for (String w : z.trim().split(" +")) {
                if (b.length() > 0 && b.length() + 1 + w.length() > max) { r.add(b.toString()); b.setLength(0); }
                if (b.length() > 0) b.append(' ');
                b.append(w);
            }
            if (b.length() > 0) r.add(b.toString());
        }
        return r;
    }

    static Satz setzen(String text) {
        Satz s = new Satz();
        List<String> z = zeilen(text, Effekte.ZEILE);
        for (int i = 0; i < z.size(); i++) {
            String t = z.get(i); float w = 0;
            for (int k = 0; k < t.length(); k++) w += vor(t.charAt(k));
            w -= LUECKE / HOEHE;
            float x = -w / 2, y = ((z.size() - 1) / 2f - i) * ZEILE / HOEHE;
            for (int k = 0; k < t.length(); k++) {
                char c = t.charAt(k);
                if (c != ' ') s.plaetze.add(new Platz(c, x + zeichen(c).breite / 2, y));
                x += vor(c);
            }
            s.breite = Math.max(s.breite, w);
        }
        s.hoehe = z.isEmpty() ? 0 : 1 + (z.size() - 1) * ZEILE / HOEHE;
        return s;
    }
    private static float vor(char c) { return c == ' ' ? 2.6f / HOEHE : zeichen(c).breite + LUECKE / HOEHE; }
}
