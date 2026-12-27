package feuerwerk;

import feuerwerk.Himmel.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import net.risingworld.api.utils.Vector3f;

/** Alle Effekte und der Schriftzug. */
final class Effekte {
    enum Farbmodus {
        EINFARBIG("Einfarbig"), VERLAUF("Verlauf"), WECHSEL("Abwechselnd"), REGENBOGEN("Regenbogen"), LAUFLICHT("Lauf-Regenbogen");
        final String name; Farbmodus(String n) { name = n; }
    }
    enum Auftritt {
        KNALL("Explosion"), REIHE("Nacheinander"), SALVE("Fächer vom Boden");
        final String name; Auftritt(String n) { name = n; }
    }
    static final String[] ENDEN = {"Verglühen", "Funkeln", "Herabregnen"};
    static final String[] GROESSEN = {"S", "M", "L", "XL"};
    static final int[] PALETTE = {0xFF3030, 0xFF8020, 0xFFC830, 0xFFFF60, 0x50FF50, 0x30FFD0, 0x40A0FF, 0x5050FF, 0xB050FF, 0xFF50C0, 0xFFFFFF};

    /** Aussehen eines Schusses. farbeA = -1 bedeutet zufaellig. */
    static final class Stil implements Cloneable {
        int a = 0xFFC830, b = 0xFF3030, groesse = 1; float dauer = 4; /** Sekunden, bis an derselben Stelle die naechste Schrift kommt; bis dahin ist diese zerfallen. */ float frei = 999;
        Farbmodus modus = Farbmodus.VERLAUF; Auftritt auftritt = Auftritt.SALVE; Ende ende = Ende.FUNKELN;
        Stil kopie() { try { return (Stil) clone(); } catch (CloneNotSupportedException e) { throw new AssertionError(e); } }
    }
    record Effekt(String id, String name, String info) {}
    static final List<Effekt> LISTE = List.of(
        new Effekt("kugel", "Pfingstrose", "Klassische runde Kugel"), new Effekt("chrysantheme", "Chrysantheme", "Kugel mit langen Strahlen"),
        new Effekt("weide", "Trauerweide", "Hängende Goldfäden"), new Effekt("palme", "Palme", "Dicke, gebogene Wedel"),
        new Effekt("ring", "Doppelring", "Zwei Ringe ineinander"), new Effekt("saturn", "Saturn", "Planet mit Ring"),
        new Effekt("herz", "Herz", "Großes Herz"), new Effekt("stern", "Stern", "Fünfzack"),
        new Effekt("smiley", "Smiley", "Lacht vom Himmel"), new Effekt("schneeflocke", "Schneeflocke", "Sechs Arme aus Eis"),
        new Effekt("blume", "Blume", "Sechs Blütenblätter"), new Effekt("schmetterling", "Schmetterling", "Ausgebreitete Flügel"),
        new Effekt("tannenbaum", "Tannenbaum", "Mit Kugeln und Spitze"), new Effekt("galaxie", "Galaxie", "Dreht sich am Himmel"),
        new Effekt("funkenkugel", "Funkenkugel", "Partikel des Spiels"), new Effekt("kaskade", "Kaskade", "Partikel, platzt doppelt"),
        new Effekt("goldregen", "Goldregen", "Rieselt lange herab"), new Effekt("knister", "Knisterbombe", "Kugel platzt in 7 kleine"),
        new Effekt("bombe", "Königsbombe", "Alles auf einmal"), new Effekt("faecher", "Kometenfächer", "9 Kometen im Bogen"),
        new Effekt("roemisch", "Römische Lichter", "12 Kugeln nacheinander"), new Effekt("vulkan", "Vulkan", "Fontäne am Boden"),
        new Effekt("vorhang", "Lichtervorhang", "Goldener Wasserfall"), new Effekt("finale", "Großes Finale", "20 Sekunden Dauerfeuer"),
        new Effekt("regenbogen", "Regenbogenvorhang", "Baut sich von außen auf"));

    static Effekt suche(String id) { for (Effekt e : LISTE) if (e.id.equalsIgnoreCase(id) || e.name.equalsIgnoreCase(id) || Sprache.t(true, e.name).equalsIgnoreCase(id)) return e; return null; }

    static String name(String id) { Effekt e = suche(id); return e == null ? id : e.name; }

    /** Abschussort: Bodenpunkt und Blickrichtung des Ausloesers (waagerecht). */
    static final class Ort {
        final Vector3f boden; final float vx, vz; final boolean fest; final Vector3f spieler; /** Muendung einer Raketenbatterie: Von dort starten dann alle Raketen. */ Vector3f rampe;
        Ort(Vector3f boden, float vx, float vz, boolean fest, Vector3f spieler) { this.boden = boden; this.vx = vx; this.vz = vz; this.fest = fest; this.spieler = spieler; }
        /** Punkt: seite nach rechts, vor nach vorn, hoch nach oben. */
        Vector3f punkt(float seite, float vor, float hoch) { return new Vector3f(boden.x + vz * seite + vx * vor, boden.y + hoch, boden.z - vx * seite + vz * vor); }
        /** Freier Ort: in Blickrichtung so weit weg, dass alles ins Bild passt. */
        Ort abstand(float d) { return fest ? this : new Ort(new Vector3f(spieler.x + vx * d, spieler.y, spieler.z + vz * d), vx, vz, true, spieler).mit(rampe); }
        Ort mit(Vector3f r) { rampe = r; return this; }
        /** Startplatz einer Rakete. */
        Vector3f start(float seite) { return rampe == null ? punkt(seite, 0, 1) : new Vector3f(rampe.x, rampe.y, rampe.z); }
    }

    private final Himmel h;
    Effekte(Himmel h) { this.h = h; }

    /** Gemessen im Spiel: kleine Rakete platzt 121 m, grosse 141 m ueber dem Spieler. Daran orientieren sich Hoehe und Groesse. */
    static final float[] RADIUS = {19, 32, 48, 66}, BUCHSTABE = {9, 15, 21, 30}; private static final float[] HOEHE = {118, 128, 141, 158};
    private float z(double a, double b) { return (float) (a + h.zufall.nextFloat() * (b - a)); }
    private int zufallsfarbe() { return PALETTE[h.zufall.nextInt(PALETTE.length)]; }
    private long jetzt(double sek) { return h.zeit() + Math.round(sek * 1000); }

    static int mischen(int a, int b, float t) {
        int r = 0; for (int s = 16; s >= 0; s -= 8) { float x = a >> s & 255, y = b >> s & 255; r |= Math.round(x + (y - x) * t) << s; } return r;
    }
    static int regenbogen(float t) { return java.awt.Color.HSBtoRGB(t - (float) Math.floor(t), .85f, 1f) & 0xFFFFFF; }

    static Faerbung textfarbe(Stil s, int n) {
        int m = Math.max(1, n - 1);
        return switch (s.modus) {
            case EINFARBIG -> (i, t) -> s.a;
            case VERLAUF -> (i, t) -> mischen(s.a, s.b, Math.round(8f * i / m) / 8f);
            case WECHSEL -> (i, t) -> i % 2 == 0 ? s.a : s.b;
            case REGENBOGEN -> (i, t) -> regenbogen(Math.round(12f * i / (m + 1)) / 12f);
            case LAUFLICHT -> (i, t) -> regenbogen((i - t / 400) / 12f);
        };
    }

    static String platzhalter(String t, String name) {
        LocalDate d = LocalDate.now(); int neu = d.getMonthValue() == 12 ? d.getYear() + 1 : d.getYear();
        return t.replace("{jahr}", "" + neu).replace("{name}", name).replace("{spieler}", name).replace("{zeit}", LocalTime.now().toString().substring(0, 5));
    }

    /** Rakete hoch, oben erscheint der Schriftzug. Rueckgabe: false, wenn nichts Darstellbares im Text steht. */
    /** Bis zu so vielen Buchstaben steht der ganze Text zusammen am Himmel, sonst kommt jede Zeile einzeln: Jeder Buchstabe braucht eigene Wolken. */
    static final int ZUSAMMEN = 18, ZEILE = 20, TEXT = 160;
    private static List<String> eingabe(String text) { List<String> l = new ArrayList<>(); for (String z : text.split("[|\\r\\n]+")) { z = z.replaceAll("\\s+", " ").trim(); if (!z.isEmpty()) l.add(z); } return l; }
    /** Nummer der ersten Zeile, die laenger als ZEILE Zeichen ist, sonst 0. */
    static int zulang(String text) { int n = 0; for (String z : eingabe(text)) { n++; if (z.length() > ZEILE) return n; } return 0; }
    /** Teile, die nacheinander erscheinen: ein Zeilenumbruch ist ein Teil. Zu lange Zeilen werden an Wortgrenzen getrennt. */
    static List<String> seiten(String text) {
        List<String> l = new ArrayList<>(), zeilen = eingabe(text); int alle = 0;
        for (String z : zeilen) {
            alle += z.replace(" ", "").length(); if (z.length() <= ZEILE) { l.add(z); continue; }
            double ziel = z.length() / Math.ceil(z.length() / (double) ZEILE); StringBuilder b = new StringBuilder();
            for (String w : z.split(" ")) { if (b.length() > 0 && (b.length() + 1 + w.length() > ZEILE || b.length() >= ziel - 2)) { l.add(b.toString()); b.setLength(0); } if (b.length() > 0) b.append(' '); b.append(w); }
            l.add(b.toString());
        }
        return alle <= ZUSAMMEN ? List.of(String.join("|", l)) : l;
    }
    /** Sekunden je Teil. */
    static float seitenzeit(Stil st) { return Math.max(6.5f, Math.min(9, st.dauer * .6f)); }
    /** Zusaetzliche Sekunden, die ein geteilter Text braucht. */
    static float laenger(String text, Stil st) { return (seiten(platzhalter(text, "Spielername")).size() - 1) * seitenzeit(st); }
    boolean text(Ort ort, String text, Stil st, float seite, boolean rakete) {
        List<String> l = seiten(text); if (l.size() < 2) return textteil(ort, text, st, seite, rakete);
        float zeit = seitenzeit(st), frei = st.frei; boolean ok = false;
        for (int i = 0; i < l.size(); i++) { Stil k = st.kopie(); k.frei = i + 1 < l.size() ? zeit : frei; String t = l.get(i); if (i == 0) ok = textteil(ort, t, k, seite, rakete); else h.spaeter(i * zeit, () -> textteil(ort, t, k, seite, rakete)); }
        h.textBis(l.size() * zeit + 2); return ok;
    }
    private boolean textteil(Ort ort, String text, Stil st, float seite, boolean rakete) {
        Schrift.Satz s = Schrift.setzen(text); if (s.plaetze.isEmpty()) return false;
        if (h.voll()) return true;
        float g = BUCHSTABE[st.groesse], w = s.breite * g, hoch = s.hoehe * g;
        float d = Math.max(75, Math.min(240, Math.max(w * .62f, hoch * 1.5f)));
        if (!ort.fest && w > d * 1.7f) g *= d * 1.7f / w;   // sehr lange Texte verkleinern, damit sie ins Bild passen
        Ort o = ort.abstand(d);
        Vector3f oben = o.punkt(seite, 0, Math.max(98, d * .85f) * h.cfg.hoehe + s.hoehe * g / 2);
        boolean salve = rakete || st.auftritt == Auftritt.SALVE;   // fuer jeden Buchstaben eine eigene Rakete, alle von einem Punkt
        schriftzug(oben, s, st, g, salve ? FAECHER : .35f, o.start(seite), salve);
        return true;
    }

    /** Punkte eines Satzes; farbe = Nummer des Buchstabens. Lange Texte bekommen weniger Punkte je Buchstabe. */
    static List<Form.Stern> textpunkte(Schrift.Satz s, int schritt) {
        List<Form.Stern> l = new ArrayList<>();
        for (int i = 0; i < s.plaetze.size(); i++) { Schrift.Platz p = s.plaetze.get(i); float[][] k = Schrift.zeichen(p.c).punkte; for (int j = 0; j < k.length; j += schritt) l.add(new Form.Stern(p.x + k[j][0], p.y + k[j][1], i)); }
        return l;
    }
    /** Schriftzug direkt an einer Stelle am Himmel; zuendet nach vorlauf Sekunden. */
    void schriftzug(Vector3f oben, Schrift.Satz s, Stil st, float g, float vorlauf, Vector3f boden, boolean ersteWelle) {
        int n = s.plaetze.size(), schritt = 1; List<Form.Stern> l = textpunkte(s, 1);   // nie Punkte weglassen, die Figur fasst sie selbst zu Streifen zusammen
        // Lauf-Regenbogen: Die Farbe rueckt nur weiter, wenn eine neue Rakete den Buchstaben zuendet, und nur um eine Stufe.
        long[][] ab = {new long[n]}; boolean lauf = st.modus == Farbmodus.LAUFLICHT && h.cfg.glimmen && st.dauer >= .5f;
        Faerbung farben = lauf ? (i, t) -> regenbogen((i - Math.max(0, Math.floorDiv(t - ab[0][Math.min(i, n - 1)] + 60, WELLE))) / 12f) : textfarbe(st, n);
        Himmel.Figur q = h.new Figur(oben, l, g, .115f * g * (schritt == 1 ? 1 : 1.15f), jetzt(vorlauf), farben);
        q.ende = st.ende; q.kurz = st.dauer < .5f; q.auf = 1.25f; q.jeBuchstabe = true; q.sinken = g * 1.5f;
        // Lesezeit ab dem letzten Buchstaben: waechst mit der Textlaenge; danach zerfaellt sie beim Sinken
        q.dauer = Math.round((Math.max(h.cfg.glimmen ? 2.4 : 1.2, st.dauer * (h.cfg.glimmen ? .45 : .24)) + Math.max(0, n - 5) * .2) * 1000);
        // Die Raketen kommen in Wellen vom Boden. Nur wenn eine ankommt, leuchtet ihr Buchstabe neu auf, die letzte Welle laesst ihn zerplatzen.
        double takt = st.auftritt == Auftritt.KNALL ? 0 : Math.min(.3, 3.0 / n); int wellen = 0; q.einzeln = new long[n]; for (int i = 0; i < n; i++) q.einzeln[i] = q.kurz ? 0 : Math.round(i * takt * 1000) + (takt == 0 ? h.zufall.nextInt(260) : 0);
        // Jeder Buchstabe bekommt bei jedem Auffrischen seine eigene Rakete. Nur bei sehr langen Texten teilen sich zwei Nachbarn eine: Sie platzt zwischen ihnen, und genau dann leuchten beide neu auf.
        int[] paar = new int[n]; Arrays.fill(paar, -1); boolean weich = h.cfg.glimmen && !q.kurz; if (weich && n > EINZELN) for (int i = 0; i + 1 < n; i++) { Schrift.Platz a = s.plaetze.get(i), b = s.plaetze.get(i + 1); if (Math.abs(a.y - b.y) < .1 && b.x - a.x > 0 && b.x - a.x < 1.6) { paar[i] = i + 1; q.einzeln[i + 1] = q.einzeln[i]; i++; } }
        ab[0] = q.einzeln; List<Integer> ziele = new ArrayList<>(); for (int i = 0; i < n; i++) if (i == 0 || paar[i - 1] != i) ziele.add(i);
        if (!q.kurz) {
            if (takt > 0) { int[] nr = {0}; int jeder = takt < .12 ? 2 : 1; q.beiEinzeln = () -> { if (nr[0]++ % jeder == 0) h.ton("fireworks_explosion", oben, .45f); }; }
            long letzter = q.einzeln[n - 1]; wellen = Math.max(st.dauer >= 3 ? 2 : 1, (int) Math.ceil((q.dauer + letzter) / (double) WELLE)); wellen = Math.max(1, Math.min(wellen, (int) ((st.frei * 1000 - letzter * .5 - 300) / WELLE))); q.welle = WELLE; q.fest = new long[n]; for (int i = 0; i < n; i++) q.fest[i] = q.einzeln[i] + wellen * WELLE;
        }
        q.bauen(); if (!q.kurz) h.textBis(vorlauf + Arrays.stream(q.fest).max().orElse(0) / 1000f);
        for (int w = ersteWelle ? 0 : 1; w <= wellen; w++) {
            if (weich && w > 0) {
                int jede = Math.max(1, (int) Math.ceil(ziele.size() / (double) EINZELN)), ww = w;
                for (int m = 0; m < ziele.size(); m++) { if ((m + w) % jede != 0) continue; int i = ziele.get(m), k = paar[i] < 0 ? i : paar[i]; float x = (s.plaetze.get(i).x + s.plaetze.get(k).x) / 2, y = s.plaetze.get(i).y; boolean laut = m % 3 == 0; h.spaeter(Math.max(0, vorlauf + (q.einzeln[i] + ww * WELLE) / 1000.0 - FAECHER), () -> salvenrakete(q, x, y, boden, laut, false)); }
                continue;
            }
            int jede = Math.max(1, (int) Math.ceil(n / (w == 0 ? 40.0 : 14.0))), welle = w;
            for (int i = 0; i < n; i += jede) { Schrift.Platz p = s.plaetze.get(i); boolean laut = i % Math.max(1, n / 6) == 0; h.spaeter(Math.max(0, vorlauf + (q.einzeln[i] + w * WELLE) / 1000.0 - FAECHER), () -> salvenrakete(q, p, boden, laut, welle == 0 && n <= 8)); }
        }
        // Oben platzt die Rakete sichtbar: Der Knall ueberdeckt den Buchstaben kurz, verglimmt, und der Buchstabe bleibt stehen.
        Faerbung knallfarbe = farben;
        for (int w = 0; w <= wellen; w++) {
            int jede = Math.max(1, (int) Math.ceil(n / (w == 0 ? 40.0 : 14.0))), welle = w;
            if (weich && w > 0) {
                int nur = Math.max(1, (int) Math.ceil(ziele.size() / (double) EINZELN));
                for (int m = 0; m < ziele.size(); m++) { if ((m + w) % nur != 0) continue; int i = ziele.get(m), k = paar[i] < 0 ? i : paar[i], mm = m; float x = (s.plaetze.get(i).x + s.plaetze.get(k).x) / 2, y = s.plaetze.get(i).y; h.spaeter(vorlauf + (q.einzeln[i] + w * WELLE) / 1000.0, () -> { h.platzen(q, x, y, Math.max(7, g * z(.55, .75)), mischen(knallfarbe.rgb(i, q.einzeln[i] + welle * WELLE), 0xFFE8B0, .1f), .24f, 1.5f, 850, false); if (mm % 2 == 0) h.ton("fireworks_explosion", oben, .3f); }); }
                continue;
            }
            for (int i = 0; i < n; i += jede) {
                int k = i; Schrift.Platz p = s.plaetze.get(i);
                h.spaeter(vorlauf + (q.einzeln[i] + w * WELLE) / 1000.0 - (q.kurz ? KNALLVOR : 0), () -> {
                    int c = mischen(knallfarbe.rgb(k, q.einzeln[k] + welle * WELLE), 0xFFE8B0, .3f);
                    if (q.kurz) h.platzen(q, p.x, p.y, g * z(1.2, 1.4), c, 1, 2.6f, 750, false);
                    else h.platzen(q, p.x, p.y, Math.max(8, g * (welle == 0 ? weich ? z(1.2, 1.5) : z(1.5, 1.9) : z(.75, 1.05))), c, welle == 0 ? 1.5f : .8f, 1.5f, welle == 0 ? weich ? 1250 : 1700 : 1300, welle == 0 && (n <= 8 && !weich || k % 3 == 1));
                    if (welle > 0 && k % 3 == 0) h.ton("fireworks_explosion", oben, .3f);
                });
            }
        }
        if (!q.kurz) {
            // jeder Buchstabe zerplatzt beim Sinken noch einmal in eine eigene kleine Explosion
            int je = Math.max(1, (int) Math.ceil(n / 7.0)); Faerbung f = textfarbe(st, n);
            for (int i = 0; i < n; i += je) {
                int k = i; Schrift.Platz b = s.plaetze.get(i);
                h.spaeter(vorlauf + q.fest[i] / 1000.0 + .25 + h.zufall.nextDouble() * .7, () -> {
                    List<net.risingworld.api.objects.Player> z = h.zuschauer(oben); if (z.isEmpty()) return;
                    Vector3f r = Himmel.zumSpieler(z.get(0), oben, 1).mult(new Vector3f(b.x * g + z(-.3, .3) * g, b.y * g, 0)), o = new Vector3f(oben.x + r.x, oben.y + r.y - g * z(.9, 1.7), oben.z + r.z); int c = f.rgb(k, 0);
                    if (k / je % 3 == 2) { h.partikel(o, 2, c, 0xFFFFFF, .35f + g / 60); h.ton("fireworks_explosion", o, .5f); } else beiwerk(o, c, g * z(.8, 1.5));
                });
            }
        }
        if (!q.kurz && st.dauer >= 2) zugabe(q, boden, oben, s, st, g, vorlauf + (q.einzeln == null ? 0 : q.einzeln[n - 1] / 1000.0));
        h.spaeter(vorlauf, () -> { if (st.auftritt == Auftritt.KNALL) h.ton("fireworks_explosion", oben, 1); h.blitz(oben, st.a, q.kurz ? .3f : .6f); });
    }
    /** Jeder Spieler sieht den Schriftzug zu sich gedreht, darum bekommt auch jeder seine eigene Raketenbahn. */
    private void salvenrakete(Himmel.Figur q, Schrift.Platz p, Vector3f von, boolean laut, boolean schweif) { salvenrakete(q, p.x, p.y, von, laut, schweif); }
    void salvenrakete(Himmel.Figur q, float x, float y, Vector3f von, boolean laut, boolean schweif) {
        for (Himmel.Sicht v : new ArrayList<>(q.sichten)) {
            if (!v.p.isConnected()) continue;
            Himmel.Flug f = h.new Flug(von, q.welt(v, x, y), q.kurz ? FAECHER - KNALLVOR : FAECHER, 1.3f, false, v.p, schweif ? 10 : h.cfg.glimmen && !q.kurz ? 2 : 6); f.an();
        }
        if (laut) h.ton("fireworks_start", von, .5f);
    }
    /** Flugzeit der Buchstabenraketen: alle starten an einem Punkt und fliegen faecherfoermig zu ihrem Platz. */
    private static final float FAECHER = 2.1f;
    /** Bis zu so vielen Buchstaben hat beim Auffrischen jeder seine eigene Rakete. */
    private static final int EINZELN = 20;
    /** Countdown-Zahlen: So viel frueher (s) platzt die Rakete, damit die Zahl selbst auf die Sekunde genau dasteht. */
    private static final float KNALLVOR = .2f;
    /** Abstand der Raketenwellen, die die Schrift erneuern (ms). */
    private static final long WELLE = 2300;
    /** Waehrend die Schrift glitzert: kleine Explosionen ringsum, ober- und unterhalb der Zeilen, damit sie lesbar bleibt. */
    private void zugabe(Himmel.Figur q, Vector3f boden, Vector3f oben, Schrift.Satz s, Stil st, float g, double ab) {
        // reihum links oben, rechts unten, rechts oben, links unten, weit um die Schrift verteilt; jede mit eigener Rakete
        float steht = Math.min(st.dauer, st.frei - 1.5f); if (steht < 1.5f) return; int n = Math.max(2, Math.min(5, Math.round(steht * .8f)));
        for (int i = 0; i < n; i++) {
            int k = i; double wann = ab + .4 + steht * .85 * i / n + h.zufall.nextDouble() * .4; float links = k % 4 == 0 || k % 4 == 3 ? -1 : 1, auf = k % 2 == 0 ? 1 : -1;
            float gross = z(1.1, 1.9), x = links * z(.15, .5) * s.breite + links * z(0, 1.6), y = auf * (s.hoehe / 2 + gross + (auf > 0 ? z(.4, 1.6) : z(.3, .9))); int f = k % 3 == 2 ? 0xFFE8B0 : k % 2 == 0 ? st.a : st.b;
            h.spaeter(Math.max(0, wann - FAECHER), () -> salvenrakete(q, x, y, boden, k % 2 == 0, false));
            h.spaeter(wann, () -> {
                List<net.risingworld.api.objects.Player> z = h.zuschauer(oben); if (z.isEmpty()) return;
                Vector3f r = Himmel.zumSpieler(z.get(0), oben, 1).mult(new Vector3f(x * g, y * g, 0)); beiwerk(new Vector3f(oben.x + r.x, oben.y + r.y, oben.z + r.z), f, g * gross);
            });
        }
    }

    private void start(Vector3f von, Vector3f bis, float sek, int farbe) {
        h.flug(von, bis, sek, 1.5f, true); h.ton("fireworks_start", von, 1);
    }

    /** Rakete mit Effekt oben. */
    void effekt(Ort ort, String id, Stil st0, float seite, boolean rakete) {
        if (h.voll()) return;
        Stil st = st0.kopie();
        if (st.a < 0) { st.a = zufallsfarbe(); st.b = zufallsfarbe(); }
        if (id.equals("herz") && st.a == 0xFFC830) { st.a = 0xFF3040; st.b = 0xFF70B0; }   // ein goldenes Herz erkennt man schlecht
        if (id.equals("goldregen")) { st.a = 0xFFB040; st.b = 0xFFE8A0; }
        float r = RADIUS[st.groesse]; Ort o = ort.abstand(70 + r);
        switch (id) {
            case "faecher" -> { faecher(o, st, seite, r); return; }
            case "roemisch" -> { roemisch(o, st, seite); return; }
            case "vulkan" -> { Ort n = ort.abstand(26); h.fontaene(n.punkt(seite, 0, 0), 9 + r * .4f, 8, st.a, st.b); h.blitz(n.punkt(seite, 0, 6), st.a, .1f); return; }
            case "finale" -> { finale(o, st, seite); return; }
            case "regenbogen" -> { regenbogentor(ort.abstand(95), seite, new float[]{70, 88, 104, 122}[st.groesse]); return; }
            case "vorhang" -> { vorhang(o, seite, HOEHE[st.groesse] * h.cfg.hoehe + r * .55f, r * 3, r * 1.75f); return; }
            default -> { }
        }
        Vector3f oben = o.punkt(seite, 0, HOEHE[st.groesse] * h.cfg.hoehe);
        if (!rakete) { zuenden(id, oben, st, r); return; }
        start(o.start(seite), oben, 2.4f, st.a);
        h.spaeter(2.05, () -> zuenden(id, oben, st, r));
        // wie eine grosse Rakete: oben folgen mehrere Schlaege aufeinander
        if (Set.of("kugel", "chrysantheme", "funkenkugel", "kaskade", "weide", "goldregen", "palme").contains(id)) for (int i = 0; i < 3; i++) {
            int k = i; h.spaeter(2.4 + 1.1 + i * .75, () -> {
                double w = k * 2.1 + h.zufall.nextDouble(); Vector3f q = new Vector3f(oben.x + (float) Math.cos(w) * r * .8f, oben.y + z(-.25, .45) * r, oben.z + (float) Math.sin(w) * r * .8f); int f = k % 2 == 0 ? st.b : st.a;
                if (k == 1) { h.partikel(q, 2, f, 0xFFFFFF, .5f + r / 40); h.ton("fireworks_explosion", q, .7f); } else klein(q, f, r * .7f);
            });
        }
    }

    /** Zuendet am Himmel. */
    void zuenden(String id, Vector3f p, Stil st, float r) {
        double v = .35;
        Stil g = st.kopie(); g.a = 0xFFB040; g.b = 0xFFE8A0; float k = 1 + r / 18;
        switch (id) {
            case "kugel" -> { knall(p, st, v, 1); h.spaeter(v, () -> h.partikel(p, 1, st.a, st.b, k, 6)); h.spaeter(v + .18, () -> h.partikel(p, 1, st.b, st.a, k * .45f, 4)); }
            case "chrysantheme" -> { knall(p, st, v, 1); h.spaeter(v, () -> h.partikel(p, 1, st.a, st.b, k, 55)); }
            case "funkenkugel" -> { knall(p, st, v, 1); h.spaeter(v, () -> h.partikel(p, 1, st.a, st.b, k)); }
            case "kaskade" -> { knall(p, st, v, 1); h.spaeter(v, () -> h.partikel(p, 2, st.a, st.b, k)); }
            case "goldregen" -> { knall(p, g, v, 1); h.spaeter(v, () -> { h.haengend(p, g.a, 0xFFD070, k * .8f, 48, .5f, r * .7f); h.partikel(p, 2, g.a, g.b, k * .55f); }); h.spaeter(v + .7, () -> h.haengend(p, g.b, g.a, k * .5f, 40, .5f, r * .8f)); }
            case "weide" -> { knall(p, st, v, 1); h.spaeter(v, () -> { h.haengend(p, st.a, mischen(st.a, 0xFFB040, .6f), k, 60, .55f, r * .55f); h.haengend(p, st.b, 0xFFC060, k * .62f, 50, .5f, r * .6f); }); }
            case "palme" -> { knall(p, st, v, 1); h.spaeter(v, () -> { h.partikel(p, 2, st.a, st.b, k * 1.05f); h.haengend(p, st.a, st.b, k * .45f, 45, .7f, r * .3f); }); }
            case "knister" -> {
                knall(p, st, v, 1); h.spaeter(v, () -> h.partikel(p, 1, st.a, st.b, k * .5f, 25));
                h.spaeter(v + 1, () -> { for (int i = 0; i < 9; i++) { double w = i * Math.PI * 2 / 9; Vector3f q = new Vector3f(p.x + (float) Math.cos(w) * r * .85f, p.y + z(-.5, .6) * r, p.z + (float) Math.sin(w) * r * .85f); int f = i % 2 == 0 ? st.a : st.b; h.spaeter(i * .12, () -> klein(q, f, Math.max(14, r * .5f))); } });
            }
            case "bombe" -> {
                knall(p, st, v, 1.5f); h.spaeter(v, () -> { h.partikel(p, 1, st.a, st.b, k * 1.25f, 40); h.partikel(p, 2, st.b, st.a, k * .8f); });
                h.spaeter(v + 1.2, () -> { h.partikel(p, 1, st.b, 0xFFFFFF, k * .7f, 10); h.ton("fireworks_explosion", p, .8f); });
            }
            default -> {
                List<Form.Stern> l = Form.bauen(id); knall(p, st, v, .6f);
                Faerbung f = switch (st.modus) { case EINFARBIG -> (i, t) -> st.a; case REGENBOGEN -> (i, t) -> regenbogen(i * .5f + (t / 500) / 9f); case LAUFLICHT -> (i, t) -> regenbogen(i * .33f + (t / 300) / 10f); default -> (i, t) -> i == 0 ? st.a : st.b; };
                
                if (id.equals("saturn")) h.spaeter(v, () -> { h.ringbombe(p, st.b, mischen(st.b, 0xFFFFFF, .35f), Math.max(75, r * 2.2f), 24, 18, 16, 1); h.ringbombe(p, mischen(st.b, 0xFFFFFF, .4f), st.b, Math.max(58, r * 1.7f), 24, 18, 5, .9f); });
                else h.spaeter(v, () -> h.muster(p, l, id.equals("ring") ? Math.max(48, r * 1.6f) : r * 1.45f, f, switch (id) { case "herz" -> .19f; case "ring" -> .33f; default -> .155f; })); if (id.equals("saturn")) h.spaeter(v, () -> h.partikel(p, 1, st.a, Effekte.mischen(st.a, 0xFFFFFF, .3f), Math.max(26, r * .8f) / 25, 2));
            }
        }
    }
    private Himmel.Figur figur(Vector3f p, List<Form.Stern> l, float g, float radius, Stil st, Faerbung f) { Himmel.Figur q = h.new Figur(p, l, g, radius, jetzt(.35), f); q.dauer = Math.round(Math.max(1.8f, st.dauer * .4f) * 1000); q.ende = st.ende;
        // von der Mitte nach aussen, wie bei einer platzenden Bombe
        q.zeit = new long[l.size()]; for (int i = 0; i < l.size(); i++) q.zeit[i] = Math.round(Math.min(1.3, Math.hypot(l.get(i).x(), l.get(i).y())) * 550) + h.zufall.nextInt(170);
        q.sinken = g * .4f; int n = l.size(); q.aus = new long[n]; for (int i = 0; i < n; i++) q.aus[i] = i * 2200L / n;
        q.wandern = false;
        q.bauen(); return q; }
    /** Kleiner, feiner Knall in einer Farbe. */
    private void beiwerk(Vector3f p, int f, float r) { h.beiwerk = true; klein(p, f, r); h.beiwerk = false; }
    private void klein(Vector3f p, int f, float r) { h.partikel(p, 1, f, mischen(f, 0xFFFFFF, .15f), r / 25, 6); h.ton("fireworks_explosion", p, .5f); }
    private void knall(Vector3f p, Stil st, double vor, float kraft) { h.spaeter(vor, () -> { h.ton("fireworks_explosion", p, Math.min(1.5f, kraft)); h.blitz(p, st.a, kraft); }); }

    /**
     * Lichtervorhang: Raketen steigen im Faecher auf und platzen der Reihe nach an der Oberkante, aus jeder rieselt eine Goldbahn
     * nach unten. Jede neue Welle kommt vom Boden, laeuft andersherum und trifft die Luecken der vorigen. Ohne Rakete leuchtet nichts nach.
     */
    private void vorhang(Ort o, float seite, float oben, float breit, float hoch) {
        int wellen = 4; float flug = 2.1f;
        for (int w = 0; w < wellen; w++) {
            int n = w % 2 == 0 ? 8 : 7;
            for (int i = 0; i < n; i++) {
                int k = i, platz = w % 2 == 0 ? i : n - 1 - i; float x = seite + breit * ((platz + .5f) / n - .5f) * (w % 2 == 0 ? 1 : .88f) + z(-.02, .02) * breit, y = oben + z(-.07, .07) * hoch;
                h.spaeter(w * 2.05 + i * .13 + z(0, .07), () -> {
                    Vector3f von = o.start(x * .25f), bis = o.punkt(x, 0, y); h.flug(von, bis, flug, 1.3f, false); if (k % 3 == 0) h.ton("fireworks_start", von, .5f);
                    h.spaeter(flug, () -> { h.rieseln(bis, breit / 8 * z(.8, 1.15), hoch * z(.8, 1.15), 0xFFB040, 0xFFE0A0); if (k % 2 == 0) h.ton("fireworks_explosion", bis, .4f); });
                });
            }
        }
        h.spaeter(flug, () -> h.blitz(o.punkt(seite, 0, oben), 0xFFB040, .4f));
    }
    /**
     * Regenbogenvorhang: Links und rechts steigen gleichzeitig Raketen auf, zuerst ganz aussen, dann immer weiter innen. Aus jeder rieselt eine
     * Bahn in ihrer Farbe. Die Mitte bleibt frei, dort ist Platz fuer eine Schrift. innen = Meter von der Mitte bis zur ersten Bahn.
     */
    private void regenbogentor(Ort o, float seite, float innen) {
        int wellen = 5, bahnen = 3; float flug = 2.1f, weite = 13, oben = 134 * h.cfg.hoehe, hoch = 62;
        for (int w = 0; w < wellen; w++) for (int k = 0; k < bahnen; k++) for (int s = -1; s <= 1; s += 2) {
            int f = regenbogen((s < 0 ? bahnen - 1 - k : bahnen + k) / (2f * bahnen) + w * .12f), ww = w, kk = k, ss = s; float x = seite + s * (innen + (bahnen - 1 - k + z(-.2, .2)) * weite), y = oben + z(-4, 4);
            h.spaeter(w * 2.5 + k * .36 + z(0, .06), () -> {
                Vector3f von = o.start(x * .25f), bis = o.punkt(x, 0, y); h.flug(von, bis, flug, 1.3f, false); if (kk % 2 == 0) h.ton("fireworks_start", von, .5f);
                h.spaeter(flug, () -> { h.rieseln(bis, 16 * z(.9, 1.15), hoch * z(.9, 1.1), f, mischen(f, 0xFFFFFF, .3f)); if ((kk + ww) % 2 == 0 && ss > 0) h.ton("fireworks_explosion", bis, .4f); });
            });
        }
    }
    private void faecher(Ort o, Stil st, float seite, float r) {
        for (int i = 0; i < 9; i++) {
            int k = i; double w = Math.toRadians(-52 + 13 * i);
            h.spaeter(i * .16, () -> {
                float lang = (76 + r * .8f) * h.cfg.hoehe; int f = st.modus == Farbmodus.REGENBOGEN || st.modus == Farbmodus.LAUFLICHT ? regenbogen(k / 9f) : mischen(st.a, st.b, k / 8f);
                Vector3f von = o.start(seite), bis = o.punkt(seite + (float) Math.sin(w) * lang, 0, (float) Math.cos(w) * lang);
                h.flug(von, bis, 1.7f, 1.3f, false); h.ton("fireworks_start", von, .6f); h.spaeter(1.68, () -> klein(bis, f, 10 + r * .25f));
            });
        }
    }
    private void roemisch(Ort o, Stil st, float seite) {
        for (int i = 0; i < 12; i++) {
            int k = i;
            h.spaeter(i * .55, () -> {
                float s = seite + (k % 2 == 0 ? -7 : 7); int f = k % 4 < 2 ? st.a : st.b; Vector3f von = o.start(s), bis = o.punkt(s + z(-6, 6), 0, z(62, 84) * h.cfg.hoehe);
                h.flug(von, bis, 1.5f, 1.1f, false); h.ton("fireworks_start", von, .6f); h.spaeter(1.48, () -> klein(bis, f, 13));
            });
        }
    }
    private void finale(Ort o, Stil st, float seite) {
        String[] art = {"kugel", "funkenkugel", "chrysantheme", "kaskade", "ring", "weide", "knister", "palme"};
        for (int i = 0; i < 26; i++) {
            double t = 17 * (1 - Math.pow(1 - i / 26.0, 1.6)); int k = i;
            h.spaeter(t, () -> {
                Stil s = st.kopie(); s.a = k % 3 == 0 ? st.a : zufallsfarbe(); s.b = zufallsfarbe(); s.groesse = k % 5 == 4 ? 2 : k % 2; s.modus = Farbmodus.VERLAUF;
                effekt(o, art[h.zufall.nextInt(art.length)], s, seite + z(-55, 55), true);
            });
        }
        h.spaeter(17.6, () -> { for (int i = -1; i <= 1; i++) { Stil s = st.kopie(); s.groesse = 3; if (i != 0) { s.a = 0xFFC860; s.b = 0xFFFFFF; } s.modus = Farbmodus.VERLAUF; effekt(o, i == 0 ? "bombe" : "weide", s, seite + i * 50, true); } });
        h.spaeter(17.6, () -> effekt(o, "faecher", st, seite, true));
    }
}
