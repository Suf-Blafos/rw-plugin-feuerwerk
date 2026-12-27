package feuerwerk;

import java.util.*;
import net.risingworld.api.Server;
import net.risingworld.api.assets.*;
import net.risingworld.api.objects.Player;
import net.risingworld.api.sounds.GameSound;
import net.risingworld.api.utils.*;
import net.risingworld.api.worldelements.*;

/** Verwaltet alles, was gerade am Himmel ist. Jeder Spieler bekommt eigene Objektkopien. */
final class Himmel {
    static final String VFX = "Effects/VFX/Firework/", RAKETE = "Models/Items/Firework/fireworkrocket.prefab";
    static final String FUNKEN = "Effects/VFX/Sparks/sparks_loop.prefab";

    final Einstellungen cfg;
    private final List<Ding> aktiv = new ArrayList<>();
    private final PriorityQueue<Auftrag> plan = new PriorityQueue<>();
    private final Map<String, PrefabAsset> prefabs = new HashMap<>();
    /** Austauschbar fuer Tests. */
    static java.util.function.LongSupplier uhr = System::currentTimeMillis;
    private long folge, jetzt = uhr.getAsLong(), gesehen = jetzt, pause;
    /** Zeit am Himmel. Sie steht, solange das Spiel pausiert, sonst wuerde nach der Pause alles Verpasste auf einmal zuenden. */
    long zeit() { return jetzt; }
    private int lichter;
    /** Bis dahin laeuft eine Show (Uhrzeit in ms), 0 = keine. */
    private long showBis; void showLaeuft(double sek) { showBis = jetzt + Math.round(sek * 1000); } private long textEnde; void textBis(double sek) { textEnde = Math.max(textEnde, jetzt + Math.round(sek * 1000)); } double textRest() { return Math.max(0, (textEnde - jetzt) / 1000.0); }
    double showRest() { return Math.max(0, (showBis - jetzt) / 1000.0); }
    final Random zufall = new Random();

    private record Auftrag(long zeit, long nr, Runnable r) implements Comparable<Auftrag> {
        public int compareTo(Auftrag o) { return zeit != o.zeit ? Long.compare(zeit, o.zeit) : Long.compare(nr, o.nr); }
    }

    Himmel(Einstellungen c) { cfg = c; }

    /** Serverweite Show: Alles, was gerade entsteht, ist nur fuer diesen Spieler bestimmt; null = fuer alle in der Naehe. Erbt sich auf Auftraege und Effekte weiter. */
    private Player fuer;
    void nurFuer(Player p, Runnable r) { Player alt = fuer; fuer = p; try { r.run(); } finally { fuer = alt; } }
    void spaeter(double sek, Runnable r) { Player f = fuer; plan.add(new Auftrag(jetzt + Math.round(sek * 1000), folge++, f == null ? r : () -> nurFuer(f, r))); }
    int anzahl() { return aktiv.size(); }
    /** Raketen zaehlen nicht mit: Bei zwei Zuschauern waeren sonst schon die Nachzuender einer Schrift genug, um Explosionen zu verschlucken. */
    boolean voll() { int n = 0; for (Ding d : aktiv) if (d.nur == fuer && !(d instanceof Flug)) n++; return n >= cfg.maxObjekte; }

    void tick() {
        long echt = uhr.getAsLong(); if (echt - gesehen > 700 || echt < gesehen) pause += echt - gesehen - 50; gesehen = echt; jetzt = echt - pause;
        while (!plan.isEmpty() && plan.peek().zeit <= jetzt) {
            Runnable r = plan.poll().r;
            try { r.run(); } catch (RuntimeException | LinkageError e) { FeuerwerkPlugin.log("Fehler im Ablauf: " + e); }
        }
        for (Ding d : new ArrayList<>(aktiv)) {
            fuer = d.nur; try { if (!d.tick(jetzt)) { d.weg(); aktiv.remove(d); } }
            catch (RuntimeException | LinkageError e) { FeuerwerkPlugin.log("Fehler bei Objekt: " + e); d.weg(); aktiv.remove(d); }
            fuer = null;
        }
        vorratPflegen();
    }
    void allesWeg() { showBis = 0; textEnde = 0; plan.clear(); for (Ding d : aktiv) d.weg(); aktiv.clear(); lichter = 0; }
    void spielerWeg(Player p) { int id = p.getDbID(); for (Ding d : aktiv) if (!(d instanceof Fontaene)) d.sichten.removeIf(s -> s.id == id); Topf t = toepfe.remove(id); if (t != null) stuecke.keySet().removeIf(g -> t.ruhe.contains(g) || t.frei.values().stream().anyMatch(l -> l.contains(g))); }

    // ------------------------------------------------------------------ Bausteine

    static final class Sicht {
        final Player p; final int id; final GameObject wurzel; GameObject[] teile = {}; Quaternion dreh;
        Sicht(Player p, GameObject w) { this.p = p; id = p.getDbID(); wurzel = w; }
    }

    abstract class Ding {
        final List<Sicht> sichten = new ArrayList<>(); final Vector3f pos; final Player nur = fuer;
        Ding(Vector3f pos) { this.pos = pos; }
        /** false = fertig, wird entfernt. */
        abstract boolean tick(long t);
        void weg() { for (Sicht s : sichten) if (s.p.isConnected()) fort(s.p, s.wurzel); sichten.clear(); }
        void an() { aktiv.add(this); }
    }

    /** Spieler mit schwachem Rechner: bekommen Schrift, Figuren und Hauptschlaege, aber kein Beiwerk. */
    java.util.function.Predicate<Player> sparsam = p -> false, pracht = p -> false; boolean beiwerk;
    List<Player> zuschauer(Vector3f pos) {
        List<Player> l = new ArrayList<>();
        for (Player p : fuer != null ? new Player[]{fuer} : Server.getAllPlayers()) {
            if (p == null || !p.isConnected() || !p.isSpawned() || beiwerk && (sparsam.test(p) || toepfe.get(p.getDbID()) instanceof Topf t && t.zahl > 150)) continue;   // Beiwerk nur, solange Luft ist
            Vector3f q = p.getPosition(); float dx = q.x - pos.x, dz = q.z - pos.z;
            if (dx * dx + dz * dz <= cfg.sichtweite * cfg.sichtweite) l.add(p);
        }
        return l;
    }

    interface Faerbung { int rgb(int nr, long ms); }
    enum Ende { VERGLUEHEN, FUNKELN, REGEN }
    private static final float KUGEL = 25;   // Radius in Metern, den Firework01 bei Groesse 1 erreicht (aus Screenshots gemessen)

    /** Weltgroesse eines Funkens, die beim Betrachter gut einen Bildpunkt fuellt. */
    private float korn(Player p, Vector3f o) { Vector3f q = p.getPosition(); return Math.max(.03f, laenge(new Vector3f(o.x - q.x, o.y - q.y, o.z - q.z)) * .0009f) * cfg.koernung; }
    // ------------------------------------------------------------------ Vorrat
    /**
     * Ausgebrannte Feuerwerke werden nicht geloescht, sondern ausgeblendet und fuer die naechste Zuendung neu gestartet. Ein neues Objekt ist fuer
     * den Spielclient teuer (eigener Partikelspeicher), und der Server geht bei jedem neuen Objekt die Liste aller frueheren durch.
     */
    private static final class Stueck { final String art; int schweif; long bewegtBis; boolean bekannt; Stueck(String a) { art = a; } }
    private static final class Topf { final Player p; final Map<String, ArrayDeque<Prefab>> frei = new HashMap<>(); final List<Prefab> ruhe = new ArrayList<>(); int last, zahl; Topf(Player p) { this.p = p; } }
    private final Map<GameObject, Stueck> stuecke = new IdentityHashMap<>(); private final Map<Integer, Topf> toepfe = new HashMap<>(); private long leerSeit;
    /** Hoechstlast je Spieler in Schweifstuecken (je 2000 Funken). Darueber bekommen neue grosse Feuerwerke kuerzere Schweife. */
    private static final int LAST = 1300, LASTSPAR = 450;
    private Prefab aus(Player p, String pfad, String art) {
        if (p == null || !cfg.vorrat) return new Prefab(prefab(pfad));
        Topf t = toepfe.computeIfAbsent(p.getDbID(), i -> new Topf(p)); ArrayDeque<Prefab> l = t.frei.get(pfad + art); Prefab f = l == null ? null : l.poll();
        if (f == null) { f = new Prefab(prefab(pfad)); stuecke.put(f, new Stueck(pfad + art)); } else { f.setLocalRotation(new Quaternion(0, 0, 0, 1)); f.setVFXPlayRate(null, 1); } return f;
    }
    private void zeige(Player p, GameObject g) {
        Stueck s = stuecke.get(g); if (s == null) { p.addGameObject(g); return; }
        { Topf t = toepfe.get(p.getDbID()); t.last += s.schweif; t.zahl++; } if (s.bekannt) { g.setActive(true); ((Prefab) g).reinitVFX(null); } else { s.bekannt = true; p.addGameObject(g); }
    }
    private void fort(Player p, GameObject g) {
        Stueck s = g == null ? null : stuecke.get(g); if (s == null) { p.removeGameObject(g); return; } Topf t = toepfe.get(p.getDbID()); if (t == null) { stuecke.remove(g); return; }
        t.last -= s.schweif; t.zahl--; g.setActive(false); t.ruhe.add((Prefab) g);
    }
    /** Eine laufende Bewegung laesst sich nicht abbrechen, darum ruht ein Stueck, bis sie sicher vorbei ist. */
    private void merke(GameObject g, float ms) { Stueck s = stuecke.get(g); if (s != null) s.bewegtBis = jetzt + (long) ms + 200; }
    private int schweif(Player p, int wunsch) {
        if (wunsch <= 6) return wunsch; Topf t = toepfe.get(p.getDbID()); int rest = (sparsam.test(p) ? LASTSPAR : LAST) - (t == null ? 0 : t.last); return Math.max(5, Math.min(wunsch, rest / 5));
    }
    private void vorratPflegen() {
        for (Topf t : toepfe.values()) t.ruhe.removeIf(f -> { Stueck s = stuecke.get(f); if (jetzt < s.bewegtBis + 100) return false; t.frei.computeIfAbsent(s.art, k -> new ArrayDeque<>()).add(f); return true; });
        if (!aktiv.isEmpty() || !plan.isEmpty()) leerSeit = jetzt; else if (jetzt - leerSeit > 120000 && !toepfe.isEmpty()) vorratLeeren();
    }
    void vorratLeeren() { for (Topf t : toepfe.values()) { if (t.p.isConnected()) { for (Prefab f : t.ruhe) t.p.removeGameObject(f); for (ArrayDeque<Prefab> l : t.frei.values()) for (Prefab f : l) t.p.removeGameObject(f); } } toepfe.clear(); stuecke.clear(); }

    private Prefab feuer(Player p, Vector3f o, float sx, float sy, int a, int b, float kraft, float korn, int schweif) {
        if (p != null) schweif = schweif(p, schweif); Prefab q = aus(p, VFX + "Firework01.prefab", ""); { Stueck s = stuecke.get(q); if (s != null) s.schweif = 1 + schweif; } q.setLocalPosition(o.x, o.y, o.z); q.setLocalScale(sx, sy, sx);
        q.setVFXParameter(null, "StartColor", vier(a)); q.setVFXParameter(null, "EndColor", vier(b)); q.setVFXParameter(null, "ColorIntensity", kraft);
        q.setVFXParameter(null, "Size", korn / (float) Math.cbrt(sx * sx * sy)); q.setVFXParameter(null, "TrailCount", schweif); return q;
    }

    /**
     * Jede Zuendung geht schnell und gedaempft auf (sonst verschmelzen 2000 Funken zu einer hellen Scheibe) und
     * zerfaellt dann langsamer und heller in einzelne Funken.
     */
    private static final float RAFFER = 6, LUPE = .95f, DUNKEL = .16f;
    
    /** Schrift oder Figur: an jedem Punkt zuendet ein feines Mini-Feuerwerk des Spiels, das spaeter nachzuendet. */
    final class Figur extends Ding {
        final List<Form.Stern> punkte; final float g, radius; final long start; final Faerbung farbe;
        long dauer = 4000; float kraft = cfg.feinkraft, koernung = 1; Ende ende = Ende.FUNKELN; boolean kurz;
        /** Startzeit je farbe-Nummer (ms nach start), sonst null = alles gemeinsam. */
        long[] einzeln; Runnable beiEinzeln;
        /** Oder: Startzeit je Punkt (ms nach start). */
        long[] zeit;
        /** Verzoegerung je Punkt beim Aufloesen (ms): die Figur zerplatzt der Reihe nach. */
        long[] aus; boolean wandern = true;
        /** Ketten von Punktnummern, an denen Funkensprueher entlanglaufen. */
        List<int[]> ketten; private long schwund; private boolean spruehen;
        /** Meter, die die Figur bis zum Aufloesen absinkt; je Buchstabe verschieden schnell, wenn jeBuchstabe gesetzt ist. */
        float sinken; boolean jeBuchstabe;
        /** Schrift: alle welle ms zuendet ein Buchstabe als Ganzes neu, naemlich wenn seine Rakete ankommt; bei fest[Nummer] zerplatzt er. */
        long welle; long[] fest; private int[] blende; private long[] aus0; private int[] platz; private int n0;
        /** Aus den Punkten werden Lichtstreifen: je Strich ein einziges, in die Laenge gezogenes Feuerwerk. Das spart rund vier Fuenftel der Objekte. */
        private int[] zu, fb; private float[] mx, my, halb, wink; private long[] zeitS, ausS;
        private static final int BUDGET = 62;
        /** Zeitpunkt, zu dem ein Streifen zerbroeselt, und die Funken, die dabei herausfallen. */
        private long[] bruch; private Halme krumen; private final Map<Sicht, Sicht> dort = new HashMap<>();
        /** Groesse der Zuendungen, solange die Figur steht. */
        float auf = 1.1f;
        private long[] naechste, spaet, ab; private float[] glut; private int[] alt; private boolean[] da; private long letzterRegen; private long[] geboren; private float[] zuletzt;
        /** Glimmen: Jede Rakete zuendet an jedem Streifen eine neue Wolke, waehrend die alte noch verglueht. Jede zweite sitzt ueber der Naht zum naechsten Streifen, damit keine festen Stuecke zu sehen sind. */
        private static final int LEBEN = 3500, DUNKELZEIT = 330; private static final float NAH = .15f, NAHER = .23f, WEIT = .34f, LOS = .64f; private boolean glimm; private int[] gen, folgt; private float[] ox, oy; private int[] flug; private float[] fall; private float wind; private long schluss; private int gemeldet = -1; private boolean regen;

        Figur(Vector3f pos, List<Form.Stern> punkte, float g, float radius, long start, Faerbung f) { super(pos); this.punkte = punkte; this.g = g; this.radius = radius; this.start = start; farbe = f; }
        void bauen() {
            float ml = welle > 0 && cfg.glimmen ? .95f : .6f; List<int[]> st = streifen(.05f, ml); for (float tol = .06f; st.size() > BUDGET && tol < .14f && wandern; tol += .02f) st = streifen(tol, ml + tol * 2);
            int n = st.size(); zu = new int[punkte.size()]; fb = new int[n]; mx = new float[n]; my = new float[n]; halb = new float[n]; wink = new float[n]; zeitS = new long[n]; ausS = new long[n];
            for (int i = 0; i < n; i++) {
                int u = st.get(i)[0], v = st.get(i)[1]; Form.Stern a = punkte.get(u), b = punkte.get(v); fb[i] = a.farbe(); mx[i] = (a.x() + b.x()) / 2; my[i] = (a.y() + b.y()) / 2; halb[i] = (float) Math.hypot(b.x() - a.x(), b.y() - a.y()) / 2; wink[i] = halb[i] < .01f ? 0 : (float) Math.atan2(b.y() - a.y(), b.x() - a.x());
                zeitS[i] = zeit != null ? zeit[u] : einzeln == null ? 0 : einzeln[fb[i]]; long summe = 0; for (int k = u; k <= v; k++) { zu[k] = i; if (aus != null) summe += aus[k]; if (zeit != null) zeitS[i] = Math.min(zeitS[i], zeit[k]); } ausS[i] = summe / (v - u + 1);
            }
            glimm = cfg.glimmen && !kurz; geboren = new long[2 * n]; zuletzt = new float[2 * n]; gen = new int[n]; folgt = new int[n]; ox = new float[2 * n]; oy = new float[2 * n]; flug = new int[2 * n]; fall = new float[2 * n]; wind = (zufall.nextFloat() - .5f) * .3f;
            for (int i = 0; i < n; i++) { folgt[i] = -1; if (i + 1 < n && fb[i] == fb[i + 1] && halb[i] > .01f && halb[i + 1] > .01f) { double ex = mx[i] + halb[i] * Math.cos(wink[i]), ey = my[i] + halb[i] * Math.sin(wink[i]), ax = mx[i + 1] - halb[i + 1] * Math.cos(wink[i + 1]), ay = my[i + 1] - halb[i + 1] * Math.sin(wink[i + 1]); if (Math.hypot(ex - ax, ey - ay) < .2 && Math.cos(wink[i] - wink[i + 1]) > .55) folgt[i] = i + 1; } }
            naechste = new long[n]; spaet = new long[2 * n]; glut = new float[2 * n]; alt = new int[2 * n]; da = new boolean[n]; platz = new int[n]; ab = new long[n]; bruch = new long[n];
            for (int i = 0; i < n; i++) naechste[i] = zeitS[i] + (kurz ? 0 : welle > 0 ? 200 + zufall.nextInt(50) : zufall.nextInt(einzeln == null ? 500 : 260));
            // Die Rakete platzt in der Mitte des Buchstabens, von dort laeuft das Leuchten nach aussen
            if (glimm) { Map<Integer, float[]> rahmen = new HashMap<>(); for (int i = 0; i < n; i++) { float[] r = rahmen.computeIfAbsent(fb[i], k -> new float[]{9e9f, -9e9f, 9e9f, -9e9f}); r[0] = Math.min(r[0], mx[i]); r[1] = Math.max(r[1], mx[i]); r[2] = Math.min(r[2], my[i]); r[3] = Math.max(r[3], my[i]); }
                for (int i = 0; i < n; i++) { float[] r = rahmen.get(fb[i]); naechste[i] += Math.round(Math.min(.8, Math.hypot(mx[i] - (r[0] + r[1]) / 2, my[i] - (r[2] + r[3]) / 2)) * 550); } }
            for (Player p : zuschauer(pos)) { Sicht s = new Sicht(p, null); s.teile = new GameObject[2 * n]; s.dreh = zumSpieler(p, pos, 1); sichten.add(s); }
            schluss = kurz ? 1400 : dauer + (einzeln == null ? 0 : einzeln[einzeln.length - 1]) + 4300; if (zeit != null) schluss += Arrays.stream(zeit).max().orElse(0);
            blende = new int[n]; aus0 = new long[n]; n0 = n; 
            if (welle > 0) { for (int i = 0; i < n; i++) ausS[i] = 0; schluss = Arrays.stream(fest).max().orElse(0) + 4300; }
            schwund = welle > 0 ? Arrays.stream(fest).min().orElse(0) : schluss - 4300; if (!kurz) schluss += Arrays.stream(ausS).max().orElse(0);
            if (!kurz) { krumen = new Halme(pos); krumen.offen = true; for (Sicht v : sichten) { Sicht k = new Sicht(v.p, null); dort.put(v, k); krumen.dazu(k, new ArrayList<>()); } krumen.an(); }
            FeuerwerkPlugin.debug("Figur mit " + n + " Streifen an " + sichten.size() + " Spieler"); an();
        }
        Vector3f welt(Sicht s, float x, float y) { Vector3f r = s.dreh.mult(new Vector3f(x * g, y * g, 0)); return new Vector3f(pos.x + r.x, pos.y + r.y, pos.z + r.z); }
        /** Bewegt Wolke j zwischen zwei Lagen: Naehe zum Zuschauer, Anteil des Windes, Fall in Buchstabenhoehen. */
        private void ziehe(int j, float nah0, float wind0, float tief0, float nah1, float wind1, float tief1, float ms) {
            for (Sicht s : sichten) if (s.teile[j] != null && s.p.isConnected()) fliege(s.teile[j], naeher(welt(s, ox[j] + wind * wind0, oy[j]), s.p, nah0, tief0 * g), naeher(welt(s, ox[j] + wind * wind1, oy[j]), s.p, nah1, tief1 * g), ms);
        }
        boolean tick(long now) {
            long t = now - start; if (t < 0) return true;
            if (t >= schluss) return false;
            for (int i = 0; i < spaet.length; i++) if (spaet[i] > 0 && t >= spaet[i]) { spaet[i] = 0; for (Sicht s : sichten) if (s.teile[i] instanceof Prefab f) { if (!glimm) f.setVFXParameter(null, "ColorIntensity", glut[i]); f.setVFXPlayRate(null, glimm ? .5f : welle > 0 ? .6f : LUPE); } }
            if (glimm) for (int j = 0; j < geboren.length; j++) if (geboren[j] > 0) {
                long alt = t - geboren[j]; if (alt >= LEBEN) { geboren[j] = 0; for (Sicht s : sichten) if (s.teile[j] != null) { if (s.p.isConnected()) fort(s.p, s.teile[j]); s.teile[j] = null; } continue; }
                // Beim Vergluehen loest sich die Wolke: Sie laeuft weiter auseinander, faellt immer schneller und treibt mit dem Wind. Lesbar bleibt
                // der Buchstabe, weil dann schon die naechste Wolke an seinem Platz leuchtet.
                if (flug[j] == 0 && alt >= LEBEN * KNICK) { flug[j] = 1; ziehe(j, NAH, 0, .02f, NAHER, .25f, .1f, LEBEN * (LOS - KNICK)); }
                if (flug[j] == 1 && alt >= LEBEN * LOS) { flug[j] = 2; ziehe(j, NAHER, .25f, .1f, WEIT, 1, .1f + fall[j], LEBEN * (1 - LOS)); }
                float hell = glut[j] * sanft((alt - 260f) / (LEBEN - 260f)); if (merklich(hell, zuletzt[j], glut[j])) { zuletzt[j] = hell; for (Sicht s : sichten) if (s.teile[j] instanceof Prefab f && s.p.isConnected()) f.setVFXParameter(null, "ColorIntensity", Math.max(hell, .5f)); }
            }
            for (int i = 0; i < naechste.length; i++) if (t >= naechste[i]) {
                long weg = welle > 0 ? fest[fb[i]] : schwund + ausS[i]; int rgb = farbe.rgb(fb[i], t), hell = Effekte.mischen(rgb, 0xFFFFFF, glimm ? .05f : .2f);
                boolean neu = !da[i], fertig = kurz || t >= weg; long next = glimm ? naechste[i] + (welle > 0 ? welle : 1500) : welle > 0 ? naechste[i] + welle : t + 1350 + zufall.nextInt(650); if (next >= weg - 300) fertig = true;
                float z = zufall.nextFloat(), dick = radius / KUGEL * (kurz ? 1.1f : auf * (glimm ? .8f + .35f * z : .85f + .35f * z)), lang = halb[i] < .01f ? dick : (halb[i] * g * (glimm && welle > 0 ? 1.2f : 1.1f) + radius * auf * .8f) / KUGEL;
                float kr = kraft * (welle > 0 ? .5f + .15f * zufall.nextFloat() : neu ? .55f + .2f * zufall.nextFloat() : .25f + .4f * zufall.nextFloat()), kg = koernung * (1.1f + .35f * zufall.nextFloat());
                if (glimm) kr = kraft * (gen[i] == 0 ? .6f : .44f + .14f * zufall.nextFloat());
                naechste[i] = fertig ? Long.MAX_VALUE : next;
                // Zwei Plaetze im Wechsel: Der alte Streifen brennt aus, waehrend der neue aufgeht. Verschoben wird nie etwas, denn dann
                // stehen die Funken zueinander still und es sieht aus wie ein wanderndes Standbild. Alle Bewegung kommt aus dem Effekt.
                int j = i + n0 * platz[i]; platz[i] ^= 1; da[i] = true; float rate = kurz ? 1.5f : RAFFER, dunkel = kurz ? 12 : glimm ? .5f : kr * DUNKEL;
                // jede Wolke sitzt ein wenig anders, so wiederholt sich kein Muster
                float sx = glimm ? mx[i] + (zufall.nextFloat() - .5f) * .05f : mx[i], sy = glimm ? my[i] + (zufall.nextFloat() - .5f) * .05f : my[i], dreh = wink[i];
                if (glimm && (gen[i]++ & 1) == 1 && folgt[i] >= 0 && welle == 0) { int k = folgt[i]; float ax = mx[i], ay = my[i]; if (i == 0 || folgt[i - 1] != i) { ax -= halb[i] * .8f * (float) Math.cos(wink[i]); ay -= halb[i] * .8f * (float) Math.sin(wink[i]); } float vx = mx[k] - ax, vy = my[k] - ay, l = (float) Math.hypot(vx, vy); sx = (ax + mx[k]) / 2; sy = (ay + my[k]) / 2;   // am Anfang eines Zuges bis zur Spitze
                    dreh = (float) Math.atan2(vy, vx); lang = (l / 2 * g * 1.1f + radius * auf * .8f) / KUGEL; }
                ox[j] = sx; oy[j] = sy; flug[j] = 0; fall[j] = welle > 0 ? .12f + .2f * zufall.nextFloat() : .25f + .4f * zufall.nextFloat(); if (glimm) rate = 7;   // bis zum Alter von gut 2 s vorspulen, dann ist ein Teil der Funken verloschen und die Wolke locker statt milchig
                if (neu && beiEinzeln != null && fb[i] != gemeldet) { gemeldet = fb[i]; beiEinzeln.run(); }
                for (Sicht s : sichten) {
                    if (!s.p.isConnected()) continue; Vector3f o = welt(s, sx, sy);
                    Prefab f = feuer(s.p, glimm ? naeher(o, s.p, HINTEN, 0) : o, dick, lang, rgb, hell, dunkel, korn(s.p, o) * kg * (glimm ? .66f : 1), glimm ? 1 : 3); if (lang != dick) { f.setLocalScale(lang, dick, dick); f.setLocalRotation(mal(s.dreh, new Quaternion(0, 0, (float) Math.sin(dreh / 2), (float) Math.cos(dreh / 2)))); }
                    f.setVFXPlayRate(null, rate); if (s.teile[j] != null) fort(s.p, s.teile[j]); s.teile[j] = f; zeige(s.p, f); if (glimm) fliege(f, naeher(o, s.p, HINTEN, 0), naeher(o, s.p, NAH, .02f * g), LEBEN * KNICK);
                }
                if (!kurz) { spaet[j] = t + (glimm ? DUNKELZEIT : 260 + zufall.nextInt(welle > 0 ? 60 : 160)); glut[j] = kr; if (glimm) { geboren[j] = Math.max(1, t); zuletzt[j] = 0; } else if (!neu) ab[i] = t + 1000; if (fertig) { bruch[i] = welle > 0 ? weg + zufall.nextInt(120) : Math.max(t + 500, Math.min(weg, t + 1500)); aus0[i] = glimm ? 0 : bruch[i] - 550; } }
            }
            // der Vorgaenger ist ausgebrannt: weg damit, jedes Objekt kostet Bildrate
            for (int i = 0; i < n0; i++) if (ab[i] > 0 && t >= ab[i]) { ab[i] = 0; int j = i + n0 * platz[i]; for (Sicht s : sichten) if (s.teile[j] != null) { if (s.p.isConnected()) fort(s.p, s.teile[j]); s.teile[j] = null; } }
            for (int i = 0; i < n0; i++) if (bruch[i] > 0 && t >= bruch[i]) { bruch[i] = 0; broeseln(i, t); }
            // Letzte Zuendung: in feinen Stufen dunkler, dann weg, noch waehrend sie sinkt
            if (!kurz) for (int i = 0; i < aus0.length; i++) if (aus0[i] > 0 && blende[i] <= 10 && t - aus0[i] >= 700 + blende[i] * 85L) {
                int j = i + n0 * (platz[i] ^ 1), st = blende[i]++; float k = (float) Math.pow(.72, st + 1);
                for (Sicht s : sichten) if (s.teile[j] instanceof Prefab f) {
                    if (st < 10) f.setVFXParameter(null, "ColorIntensity", glut[j] * k);
                    else for (int m = i; m < 2 * n0; m += n0) if (s.teile[m] != null) { if (s.p.isConnected()) fort(s.p, s.teile[m]); s.teile[m] = null; }
                }
            }
            // Waehrend die Schrift steht, loest sich hier und da feiner Glitzerstaub
            if (!kurz && !glimm && t > 900 && t < schwund && now - letzterRegen > (glimm ? 600 : 420)) { letzterRegen = now; int i = zufall.nextInt(n0); if (da[i]) staub(i, 0); }
            if (ende == Ende.REGEN && !regen && !kurz && t >= schwund) { regen = true; for (int i = 0; i < n0; i += Math.max(1, n0 / (glimm ? 12 : 20))) for (int k = 0; k < (glimm ? 1 : 2); k++) staub(i, 400 + k * 700); }
            return true;
        }
        /** Streifen i zerfaellt: Er verglimmt an Ort und Stelle, und aus ihm platzen echte kleine Blueten, jede anders, deren Funken selbst fliegen und fallen. */
        private void broeseln(int i, long t) {
            float m = g / 15, wie = Math.min(1, (glimm ? 30f : 40f) / n0); int n = zufall.nextFloat() < wie ? 1 : 0, rgb = farbe.rgb(fb[i], t); long jetztRel = jetzt - krumen.start;
            for (int k = 0; k < n; k++) {
                float u = (zufall.nextFloat() * 2 - 1) * halb[i], z = zufall.nextFloat(), x = mx[i] + u * (float) Math.cos(wink[i]), y = my[i] + u * (float) Math.sin(wink[i]); float[] f = bluete(0, x, y, (glimm ? 9 + 9 * z * z : 6 + 8 * z * z) * m, 0); long wann = jetztRel + k * 260L + zufall.nextInt(260);
                for (Sicht s : sichten) { Sicht v = dort.get(s); if (v == null) continue; Vector3f a = welt(s, x, y); krumen.nach(v, new Halm(wann, a, a, f[3], rgb, f[5] * (glimm ? .22f : .6f), 0, glimm ? 1500 + Math.round(400 * f[8]) : Math.round(f[12]), (int) f[6], new float[]{f[7], f[8], glimm ? 1.1f + .3f * z : f[9], f[10], glimm ? 3 : 0})); }
            }
            if (zufall.nextFloat() < (glimm ? .2f : .4f)) staub(i, 200 + zufall.nextInt(500));
        }
        /**
         * Feiner Glitzerstaub: ein grosses Mini-Feuerwerk, dessen dichter Anfang unsichtbar uebersprungen wird. Kleine Zuendungen
         * (unter etwa 3 m) verschmelzen sonst zu leuchtenden Kapseln.
         */
        private void staub(int i, int spaeter) {
            float m = g / 15, u = (zufall.nextFloat() * 2 - 1) * halb[i], x = mx[i] + u * (float) Math.cos(wink[i]), y = my[i] + u * (float) Math.sin(wink[i]), dick = (4.5f + 3.5f * zufall.nextFloat()) * m, sink = (4 + 7 * zufall.nextFloat()) * m, st = kraft * (.25f + .3f * zufall.nextFloat());
            int f = Effekte.mischen(farbe.rgb(fb[i], jetzt - start), 0xFFD080, .25f * zufall.nextFloat()), dauer = 1900 + zufall.nextInt(900); long ab = jetzt - krumen.start + spaeter;
            if (glimm) {   // grosse, lockere Wolke mit fallenden Funken; kleine Kugeln saehen wie Lampen vor der Schrift aus
                float r = (11 + 6 * zufall.nextFloat()) * m; int leben = 1700 + zufall.nextInt(500), sw = 10 + zufall.nextInt(20);
                for (Sicht s : sichten) { Sicht v = dort.get(s); if (v == null) continue; Vector3f a = welt(s, x, y); krumen.nach(v, new Halm(ab, a, a, r, f, st * .5f, 0, leben, sw, new float[]{1, 1, 1.2f, 1, 3})); }
                return;
            }
            for (Sicht s : sichten) { Sicht v = dort.get(s); if (v == null) continue; Vector3f a = welt(s, x, y); a.y -= 2 * m; krumen.nach(v, new Halm(ab, a, a, dick, f, st, sink, -dauer)); }
        }
        /** Fasst aufeinanderfolgende Punkte zu geraden Stuecken zusammen: {erster, letzter}. Boegen werden in Sehnen zerlegt. */
        private List<int[]> streifen(float tol, float max) {
            List<int[]> l = new ArrayList<>(); int n = punkte.size();
            for (int i = 0; i < n; ) {
                int j = i; while (wandern && j + 1 < n && nah(j) && gerade(i, j + 1, tol, max)) j++;
                l.add(new int[]{i, j}); i = j > i && j + 1 < n && nah(j) ? j : j + 1;
            }
            return l;
        }
        private boolean nah(int j) { Form.Stern a = punkte.get(j), b = punkte.get(j + 1); return a.farbe() == b.farbe() && Math.hypot(a.x() - b.x(), a.y() - b.y()) < .21; }
        private boolean gerade(int i, int j, float tol, float max) {
            Form.Stern a = punkte.get(i), b = punkte.get(j); double dx = b.x() - a.x(), dy = b.y() - a.y(), l = Math.hypot(dx, dy); if (l > max) return false; if (j == i + 1) return true; if (l < .05) return false;
            for (int k = i + 1; k < j; k++) { Form.Stern q = punkte.get(k); if (Math.abs((q.x() - a.x()) * dy - (q.y() - a.y()) * dx) / l > tol) return false; } return true;
        }
        void weg() { if (krumen != null) krumen.offen = false; for (Sicht s : sichten) if (s.p.isConnected()) for (GameObject o : s.teile) if (o != null) fort(s.p, o); sichten.clear(); }
    }

    /** Ein Funkenstreifen von a nach b, der ab der Zeit ab (ms) aufgeht, absinkt und verlischt. dick = Radius in Metern. */
    private record Halm(long ab, Vector3f a, Vector3f b, float dick, int farbe, float kraft, float sink, int dauer, int schweif, float[] art) {
        Halm(long ab, Vector3f a, Vector3f b, float dick, int farbe, float kraft, float sink, int dauer) { this(ab, a, b, dick, farbe, kraft, sink, dauer, 0, null); }
    }
    /**
     * Verlauf fuer das Glimmen, u = 0 bis 1: weich aufgluehen, kurz hell, lange ausgluehen. Fallen am Ende alle Funken gleich schnell, stehen
     * sie zueinander still und die Wolke wirkt wie ein wanderndes Bild; darum ist sie dann schon dunkel.
     */
    static float glimmen(float u) { if (u <= 0 || u >= 1) return 0; double e = u < .2 ? Math.sin(u / .2 * Math.PI / 2) : u < .32 ? 1 : Math.cos((u - .32) / .68 * Math.PI / 2); return (float) (e * e); }
    /**
     * Auseinanderlaufen: Fliegt eine Wolke genau auf den Zuschauer zu, bleibt ihre Mitte am Himmel stehen, aber alle Funken entfernen sich
     * fuer ihn stufenlos voneinander, wie bei einer echten Explosion. (setLocalScale kann die API nur ruckweise.) weg = Anteil der Strecke
     * zum Zuschauer, tief = Meter, die sie dabei faellt.
     */
    private static Vector3f naeher(Vector3f o, Player p, float weg, float tief) { Vector3f q = p.getPosition(); return new Vector3f(o.x + (q.x - o.x) * weg, o.y + (q.y + 1.6f - o.y) * weg - tief, o.z + (q.z - o.z) * weg); }
    /** Start etwas hinter dem Platz, dann erst schnell, danach langsam heran: scheinbare Groesse 0,9 - 1,3 - 1,65. */
    private static final float HINTEN = -.1f, HALB = .23f, VORN = .39f, KNICK = .4f;
    private void fliege(GameObject f, Vector3f von, Vector3f nach, float ms) { merke(f, ms); float l = laenge(new Vector3f(nach.x - von.x, nach.y - von.y, nach.z - von.z)); f.moveToLocalPosition(nach, Math.max(.1f, l * 1000 / ms)); }
    /** Schrift: sanft auf, laenger hell, sanft ab. Zusammen mit der naechsten Welle bleibt immer rund vier Fuenftel der Helligkeit, sonst wird sie zwischendurch unleserlich. */
    private static float sanft(float u) { if (u <= 0 || u >= 1) return 0; double e = u < .2 ? Math.sin(u / .2 * Math.PI / 2) : u < .6 ? 1 : Math.cos((u - .6) / .4 * Math.PI / 2); return (float) (e * e); }
    /** Neue Helligkeit nur senden, wenn man den Unterschied sieht. */
    private static boolean merklich(float neu, float alt, float voll) { return Math.abs(neu - alt) > voll * .14f; }
    private static final class Lebt { final Prefab f; final long seit; final float kraft; final int dauer; final boolean staub; int stufe = -1; float zuendKraft, zuendTempo, zuletzt; boolean glimm; Vector3f ort; float fallen; Lebt(Prefab f, long t, float k, int d, boolean st) { staub = st; this.f = f; seit = t; kraft = k; dauer = d; } }
    /**
     * Funkenschweife aus lauter gestreckten Mini-Feuerwerken. sparks_loop und firework_trail des Spiels sehen aehnlich aus,
     * kosten auf schwachen Rechnern aber je Stueck 2 bis 3 ms pro Bild (gemessen mit /fw messen).
     */
    class Halme extends Ding {
        final long start = jetzt; final Map<Sicht, List<Halm>> plan = new LinkedHashMap<>(); private final Map<Sicht, List<Lebt>> da = new HashMap<>();
        boolean duenn = true, offen;
        void nach(Sicht s, Halm h) { List<Halm> p = plan.get(s); if (p == null) return; int i = p.size(); while (i > 0 && p.get(i - 1).ab > h.ab) i--; p.add(i, h); }
        Halme(Vector3f pos) { super(pos); }
        void dazu(Sicht s, List<Halm> l) { l.sort(Comparator.comparingLong(Halm::ab)); if (duenn && sparsam.test(s.p)) { List<Halm> k = new ArrayList<>(); for (int i = 0; i < l.size(); i += 2) k.add(l.get(i)); l = k; } sichten.add(s); plan.put(s, new LinkedList<>(l)); da.put(s, new ArrayList<>()); }
        boolean tick(long now) {
            long t = now - start; boolean noch = offen;
            for (Sicht s : sichten) {
                if (!s.p.isConnected()) continue; List<Halm> p = plan.get(s); List<Lebt> d = da.get(s);
                while (!p.isEmpty() && p.get(0).ab <= t) {
                    Halm h = p.remove(0);
                    if (h.schweif > 0) {   // Bluete: jeder Funke fliegt, faellt und verlischt von selbst, am Objekt wird nichts bewegt
                        // art: Breite, Hoehe, Tempo, Korn, 1 = Stern mit Strahlen (Firework02)
                        float k = h.dick / KUGEL; Prefab f;
                        if (h.art[4] == 1) { f = aus(s.p, VFX + "Firework02.prefab", ""); f.setLocalPosition(h.a); f.setLocalScale(k, k, k); f.setVFXParameter(null, "StartColor", vier(h.farbe)); f.setVFXParameter(null, "EndColor", vier(0xFFC060)); f.setVFXParameter(null, "ColorIntensity", h.kraft); }
                        else { f = feuer(s.p, h.a, k, k, h.farbe, h.art[4] == 3 ? Effekte.mischen(h.farbe, 0, .25f) : Effekte.mischen(h.farbe, 0xFFB050, .45f), h.kraft * (h.art[4] == 2 ? .5f : h.art[4] == 3 && cfg.glimmen ? .02f : .1f), korn(s.p, h.a) * h.art[3] * (h.art[4] == 3 ? 1.7f : 1), sparsam.test(s.p) ? Math.min(12, h.schweif) : h.schweif); f.setLocalScale(k * h.art[0], k * h.art[1], k); }
                        Lebt neu = new Lebt(f, t, h.art[4] >= 2 ? h.kraft : -1, h.dauer, false); if (h.art[4] != 1) { neu.zuendKraft = h.kraft; neu.zuendTempo = h.art[2]; } neu.glimm = cfg.glimmen && h.art[4] == 3; if (neu.glimm) { neu.ort = h.a; neu.fallen = h.sink; neu.zuendTempo *= .6f; f.setLocalPosition(naeher(h.a, s.p, HINTEN, 0)); } f.setVFXPlayRate(null, h.art[4] == 1 ? h.art[2] : neu.glimm ? 2.4f : 3.4f); zeige(s.p, f); if (neu.glimm) fliege(f, naeher(h.a, s.p, HINTEN, 0), naeher(h.a, s.p, HALB, h.dick * .1f + h.sink * .3f), h.dauer * KNICK); d.add(neu); continue;
                    }
                    if (h.schweif == -3) {   // Raketenkopf: ein kleiner gluehender Punkt, der als Einziges wirklich fliegt
                        Prefab f = feuer(s.p, h.a, h.dick / KUGEL, h.dick / KUGEL, h.farbe, 0xFFF0C0, h.kraft, korn(s.p, h.b) * 1.4f, 2); f.setVFXPlayRate(null, .5f); zeige(s.p, f); f.moveToLocalPosition(h.b, laenge(new Vector3f(h.b.x - h.a.x, h.b.y - h.a.y, h.b.z - h.a.z)) * 1000 / h.dauer); merke(f, h.dauer); d.add(new Lebt(f, t, -1, h.dauer, false)); continue;
                    }
                    Vector3f v = new Vector3f(h.b.x - h.a.x, h.b.y - h.a.y, h.b.z - h.a.z), o = new Vector3f(h.a.x + v.x / 2, h.a.y + v.y / 2, h.a.z + v.z / 2); float l = laenge(v), dick = h.dick / KUGEL, lang = Math.max(dick, l * .6f / KUGEL);
                    Prefab f = feuer(s.p, o, dick, lang, h.farbe, h.art != null ? Effekte.mischen(h.farbe, 0xFFFFFF, .1f) : Effekte.mischen(h.farbe, 0xFF6010, .5f), h.kraft * (h.dauer < 0 ? .04f : h.art != null ? (h.art[4] == 8 ? .02f : .1f) : .2f), korn(s.p, o) * (h.art != null && h.art[4] == 9 ? 2 : h.art != null && h.art[4] == 8 ? 1.5f : 1.15f), 2); int dauer = Math.abs(h.dauer); f.setLocalScale(lang, dick, dick); if (l > .01f) f.setLocalRotation(laengs(v)); boolean gl = h.art != null && h.art[4] == 8; f.setVFXPlayRate(null, gl ? 3.4f : h.dauer < 0 || h.art != null ? 7 : 4000f / dauer); if (gl) f.setLocalPosition(naeher(o, s.p, HINTEN, 0)); zeige(s.p, f); if (gl) fliege(f, naeher(o, s.p, HINTEN, 0), naeher(o, s.p, HALB, h.dick * .15f), dauer * KNICK);
                    if (h.sink > 0) { f.moveToLocalPosition(new Vector3f(o.x, o.y - h.sink, o.z), h.sink * 1000 / (dauer + 700)); merke(f, dauer + 700); } Lebt neu = new Lebt(f, t, h.kraft, dauer, h.dauer < 0); if (h.art != null) { neu.zuendKraft = h.kraft; neu.zuendTempo = h.art[2]; neu.glimm = h.art[4] == 8; if (gl) { neu.ort = o; neu.zuendTempo *= .7f; } } d.add(neu);
                }
                for (Iterator<Lebt> i = d.iterator(); i.hasNext(); ) { Lebt x = i.next(); long alt = t - x.seit;
                    if (x.glimm) {
                        if (alt >= x.dauer) { fort(s.p, x.f); i.remove(); continue; }
                        if (x.zuendKraft > 0 && alt >= 190) { x.f.setVFXPlayRate(null, x.zuendTempo); x.zuendKraft = 0; }
                        if (x.ort != null && alt >= x.dauer * KNICK) { fliege(x.f, naeher(x.ort, s.p, HALB, .3f + x.fallen * .3f), naeher(x.ort, s.p, VORN, 1.2f + x.fallen), x.dauer * (1 - KNICK)); x.ort = null; }
                        // die ersten 100 ms bleibt sie dunkel, dort waere sie noch eine dichte Kapsel
                        float hell = x.kraft * glimmen((alt - 100f) / (x.dauer - 100f)); if (merklich(hell, x.zuletzt, x.kraft)) { x.zuletzt = hell; x.f.setVFXParameter(null, "ColorIntensity", Math.max(hell, .5f)); } continue;
                    }
                    if (x.zuendKraft > 0 && alt >= 190) { x.f.setVFXParameter(null, "ColorIntensity", x.zuendKraft); x.f.setVFXPlayRate(null, x.zuendTempo); x.zuendKraft = 0; } if (alt >= x.dauer) { fort(s.p, x.f); i.remove(); } else if (x.kraft >= 0 && x.zuendKraft == 0 && (x.stufe < 0 ? alt >= (x.staub ? 330 : x.dauer / 12) : alt >= x.dauer * (.4 + .1 * x.stufe))) { if (x.staub && x.stufe < 0) x.f.setVFXPlayRate(null, .75f); x.f.setVFXParameter(null, "ColorIntensity", x.kraft * (float) Math.pow(.55, ++x.stufe)); } }
                noch |= !p.isEmpty() || !d.isEmpty();
            }
            return noch;
        }
        void weg() { for (Map.Entry<Sicht, List<Lebt>> e : da.entrySet()) if (e.getKey().p.isConnected()) for (Lebt x : e.getValue()) fort(e.getKey().p, x.f); da.clear(); plan.clear(); sichten.clear(); }
    }
    /** Dreht +X in Richtung v. */
    private static Quaternion laengs(Vector3f v) { double[] x = norm(v.x, v.y, v.z), z = Math.abs(x[1]) > .99 ? new double[]{0, 0, 1} : norm(-x[2], 0, x[0]), y = kreuz(z, x); y = norm(y[0], y[1], y[2]); return ausAchsen(x, y, kreuz(x, y)); }

    /**
     * Figurenbombe: Kometen schiessen aus der Mitte zum Umriss, dort platzt jeder in eine echte kleine Bluete, danach folgt eine
     * zweite, kleinere Welle dazwischen. Die ganze Bewegung kommt aus den Funken selbst, nicht aus verschobenen Objekten.
     */
    void muster(Vector3f pos, List<Form.Stern> punkte, float g, Faerbung farbe, float abstand) {
        if (voll()) return; List<Form.Stern> l = new ArrayList<>();
        // Hoechstens gut 50 Blueten im Umriss: lieber etwas groessere als zu viele, das haelt die Bildrate
        for (int runde = 0; runde < 12; runde++) {
            l.clear(); for (Form.Stern p : punkte) { boolean frei = true; for (Form.Stern q : l) if (Math.hypot(p.x() - q.x(), p.y() - q.y()) < abstand) { frei = false; break; } if (frei) l.add(p); }
            if (l.size() <= 52) break; abstand *= 1.08f;
        }
        // Plan in der Bildebene, fuer alle Zuschauer gleich: {ms, x, y, Radius, Farbnummer, Kraft, Schweif, Breite, Hoehe, Tempo, Korn, Art, Dauer}
        Halme h = new Halme(pos); h.duenn = false; int n = l.size(); float mitte = abstand * g; List<float[]> plan = new ArrayList<>(); List<float[]> spuren = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Form.Stern q = l.get(i); float x = q.x() + w(.025f), y = q.y() + w(.025f), da = .42f + .24f * zufall.nextFloat(), z = zufall.nextFloat();
            if (Math.hypot(x, y) > .15 && zufall.nextFloat() < (n > 24 ? .4f : .7f)) spuren.add(new float[]{da, x, y, .05f + .4f * z * z, .009f + .014f * zufall.nextFloat(), q.farbe(), .15f + .25f * zufall.nextFloat()});
            plan.add(bluete(da, x, y, mitte * (.55f + .75f * z * z), q.farbe()));   // viele mittlere, einige sehr grosse
            if (zufall.nextFloat() < .12f) plan.add(bluete(da + .15 + .5 * zufall.nextFloat(), x + w(.05f), y + w(.05f), mitte * (.4f + .25f * zufall.nextFloat()), q.farbe()));
        }
        // Nachzuender: unregelmaessig ueber gut zwei Sekunden, irgendwo zwischen den Punkten, manche als Stern mit Strahlen
        int nach = Math.round(n * .45f), sterne = 0;
        for (int i = 0; i < nach; i++) {
            int k = zufall.nextInt(n); Form.Stern a = l.get(k), b = l.get((k + 1) % n); boolean nah = a.farbe() == b.farbe() && Math.hypot(a.x() - b.x(), a.y() - b.y()) < abstand * 2; float u = nah ? zufall.nextFloat() : 0, weit = 1 + .06f * zufall.nextFloat(), z = zufall.nextFloat();
            float[] f = bluete(1.05 + 1.0 * zufall.nextFloat(), (a.x() + (b.x() - a.x()) * u) * weit + w(.035f), (a.y() + (b.y() - a.y()) * u) * weit + w(.035f) - .02f, mitte * (.7f + 1.1f * z * z), a.farbe());
            if (i < sterne) { f[11] = 1; f[3] = mitte * (1.2f + 1.1f * zufall.nextFloat()); f[5] = cfg.partikelkraft * .2f; f[9] = 1; } plan.add(f);
        }
        // Ausklang: der ganze Umriss zerfliesst gleichzeitig in grosse, lockere, lange nachrieselnde Wolken
        for (int i = 0, viele = Math.min(10, n); i < viele; i++) { Form.Stern q = l.get(i * n / viele); float[] f = bluete(1.75 + .55 * zufall.nextFloat(), q.x() * 1.03f + w(.05f), q.y() * 1.03f + w(.05f), mitte * (2 + 1.2f * zufall.nextFloat()), q.farbe()); f[5] *= .75f; f[6] = 30 + zufall.nextInt(25); f[9] = .75f + .2f * zufall.nextFloat(); f[12] = 4800 / f[9]; plan.add(f); }
        for (Player p : zuschauer(pos)) {
            Quaternion d = zumSpieler(p, pos, 1); List<Halm> k = new ArrayList<>();
            for (float[] f : plan) { Vector3f v = d.mult(new Vector3f(f[1] * g, f[2] * g, 0)), o = am(pos, v, 1); k.add(new Halm(Math.round(f[0] * 1000), o, o, f[3], Effekte.mischen(farbe.rgb((int) f[4], Math.round(f[0] * 1000)), 0xFFFFFF, .12f * (f[10] - .8f)), f[5], 0, Math.round(f[12]), (int) f[6], new float[]{f[7], f[8], f[9], f[10], f[11]})); }
            for (float[] f : spuren) { Vector3f v = d.mult(new Vector3f(f[1] * g, f[2] * g, 0)); int stuecke = n > 24 ? 3 : 4; float von = f[3], rest = 1 - von; for (int m = 0; m < stuecke; m++) { float u = von + rest * m / stuecke, o = Math.min(1, u + 1.7f * rest / stuecke); k.add(new Halm(Math.round((u * .4f + o * .6f) * f[0] * 1000), am(pos, v, u), am(pos, v, o), f[4] * g, Effekte.mischen(farbe.rgb((int) f[5], 0), 0xFFE0B0, .5f), cfg.feinkraft * f[6], 2, 650 + (int) (900 * f[6]))); } }
            h.dazu(new Sicht(p, null), k);
        }
        h.an();
        for (int i = 0; i < 6; i++) spaeter(.95 + 2.1 * zufall.nextDouble(), () -> ton("fireworks_explosion", pos, .15f + .2f * zufall.nextFloat()));
    }
    /**
     * Knall einer Buchstabenrakete: kurzer heller Kern, der weit ueber den Buchstaben hinausschiesst und schnell verglimmt,
     * so dass nur der Buchstabe stehen bleibt. strahlen legt noch einen Stern mit Strahlen darueber.
     */
    void platzen(Figur q, float x, float y, float radius, int farbe, float kraft, float tempo, int dauer, boolean strahlen) {
        if (!cfg.partikel || voll()) return; Halme h = new Halme(q.pos); float breit = .85f + .3f * zufall.nextFloat(), hoch = .85f + .3f * zufall.nextFloat(), korn = 1 + .4f * zufall.nextFloat(); int schweif = 8 + zufall.nextInt(14);
        for (Sicht v : q.sichten) {
            if (!v.p.isConnected() || kraft <= .4f && sparsam.test(v.p)) continue; Vector3f o = q.welt(v, x, y); List<Halm> k = new ArrayList<>();
            k.add(new Halm(0, o, o, radius, farbe, cfg.feinkraft * kraft, 0, dauer, schweif, new float[]{breit, hoch, tempo, korn, 2}));
            if (strahlen) k.add(new Halm(0, o, o, radius * .9f, farbe, cfg.partikelkraft * .2f, 0, cfg.glimmen ? 1500 : 2300, 1, new float[]{1, 1, 1.5f, 1, 1}));
            h.dazu(new Sicht(v.p, null), k);
        }
        h.an();
    }
    /**
     * Echte Ringbombe: ein einziges Feuerwerk, das nur in einer schraegen Ebene auseinanderfliegt. Jeder Funke kommt aus der Mitte.
     * kipp: 0 = genau von der Seite, 90 = voll zugewandt; roll dreht den Ring in der Bildebene (Grad).
     */
    void ringbombe(Vector3f pos, int a, int b, float radius, float kipp, float roll, int schweif, float tempo) {
        if (!cfg.partikel || voll()) return; float k = radius / KUGEL, x = (float) Math.toRadians(kipp) / 2, z = (float) Math.toRadians(roll) / 2;
        final class Ring extends Ding {
            final long ende = jetzt + Math.round(5200 / tempo); Ring(Vector3f p) { super(p); }
            boolean tick(long t) { return t < ende; }
        }
        Ring g = new Ring(pos);
        for (Player p : zuschauer(pos)) {
            Prefab f = feuer(p, pos, k, k * .07f, a, b, cfg.partikelkraft * .35f, korn(p, pos) * 1.3f, sparsam.test(p) ? Math.min(14, schweif) : schweif);
            f.setLocalRotation(mal(zumSpieler(p, pos, 1), mal(new Quaternion(0, 0, (float) Math.sin(z), (float) Math.cos(z)), new Quaternion((float) Math.sin(x), 0, 0, (float) Math.cos(x)))));
            f.setVFXPlayRate(null, tempo); zeige(p, f); g.sichten.add(new Sicht(p, f));
        }
        g.an();
    }
    private float w(float a) { return (zufall.nextFloat() * 2 - 1) * a; }
    /** Keine zwei Blueten gleichen sich: Form, Dichte, Tempo, Korn, Helligkeit und Schweiflaenge streuen unabhaengig. */
    private float[] bluete(double sek, float x, float y, float r, int farbe) {
        float z = zufall.nextFloat(), tempo = .75f + .75f * zufall.nextFloat(); int schweif = z < .5f ? 3 + zufall.nextInt(6) : z < .8f ? 12 + zufall.nextInt(12) : 28 + zufall.nextInt(24);
        return new float[]{(float) sek, x, y, r, farbe, cfg.feinkraft * (.7f + 1.5f * zufall.nextFloat()), schweif, .7f + .65f * zufall.nextFloat(), .7f + .65f * zufall.nextFloat(), tempo, .8f + .8f * zufall.nextFloat(), 0, 3700 / tempo};
    }
    private static Vector3f am(Vector3f p, Vector3f v, float u) { return new Vector3f(p.x + v.x * u, p.y + v.y * u, p.z + v.z * u); }

    /** Goldbahn unter einer geplatzten Rakete: Die Funken zuenden von oben nach unten nacheinander, laufen auseinander und fallen dabei. */
    void rieseln(Vector3f pos, float breit, float hoch, int gold, int hell) {
        if (!cfg.partikel || voll()) return; Halme h = new Halme(pos); h.duenn = false; int n = 5; List<Object[]> l = new ArrayList<>();
        for (int i = 0; i < n; i++) { float u = i / (float) n, z = zufall.nextFloat(); l.add(new Object[]{Math.round((i * .36f + .12f * zufall.nextFloat()) * 1000), w(breit * .25f), hoch * (u + .06f * zufall.nextFloat()), breit * (.8f + .3f * z) * (1 - u * .12f), i == 0 || z > .75f ? hell : gold, 7 + zufall.nextInt(5), 1500 + zufall.nextInt(500) + i * 130, .62f + .2f * zufall.nextFloat(), 1.1f + .35f * zufall.nextFloat(), hoch * (.16f + .12f * zufall.nextFloat())}); }
        for (Player p : zuschauer(pos)) {
            Quaternion d = zumSpieler(p, pos, 0); List<Halm> k = new ArrayList<>();
            for (Object[] f : l) { Vector3f v = d.mult(new Vector3f((Float) f[1], 0, 0)), a = new Vector3f(pos.x + v.x, pos.y - (Float) f[2], pos.z + v.z); k.add(new Halm((Integer) f[0], a, a, (Float) f[3], (Integer) f[4], cfg.feinkraft * .75f, (Float) f[9], (Integer) f[6], (Integer) f[5], new float[]{(Float) f[7], (Float) f[8], 1.3f, 1.1f, 3})); }
            h.dazu(new Sicht(p, null), k);
        }
        h.an();
    }

    private boolean jemandPracht(Vector3f b) { for (Player p : zuschauer(b)) if (pracht.test(p)) return true; return false; }
    private int echte;   // Raketen mit dem teuren Originalschweif, hoechstens eine zur Zeit
    /** Rakete oder Komet: gluehender Kopf, dahinter ein Schweif aus Funkenstreifen, die einen Moment stehen bleiben und absinken. */
    final class Flug extends Halme {
        final long ende; private boolean aus; private final boolean echt; private final List<Sicht> koepfe = new ArrayList<>();
        Flug(Vector3f a, Vector3f b, float sek, float groesse, boolean modell, Player nur, int stuecke) {
            super(a); duenn = false; ende = Math.round(sek * 1000); Vector3f d = new Vector3f(b.x - a.x, b.y - a.y, b.z - a.z); float l = laenge(d); echt = modell && echte == 0 && jemandPracht(b); if (echt) echte++;
            for (Player p : nur != null ? List.of(nur) : zuschauer(b)) {
                float k = .45f * groesse / KUGEL;
                Prefab f = feuer(modell ? null : p, new Vector3f(0, 0, 0), k, k, 0xFFC060, 0xFFF0C0, cfg.feinkraft * .9f, korn(p, b) * 1.4f, 2); f.setVFXPlayRate(null, .5f);
                GameObject w = f; if (modell) { w = new GameObject(); w.addChild(f); } w.setLocalPosition(a.x, a.y, a.z); Sicht v = new Sicht(p, w); v.teile = new GameObject[1];
                if (modell) { Prefab q = new Prefab(prefab(RAKETE)); q.setLocalRotation(kometDrehung(d, p, a)); w.addChild(q); }
                if (echt && pracht.test(p)) { Prefab e = new Prefab(prefab(FUNKEN)); e.setLocalScale(2.6f * groesse, 2.6f * groesse, 2.6f * groesse); w.addChild(e); v.teile[0] = e; }
                zeige(p, w); w.moveToLocalPosition(b.x, b.y, b.z, l / sek); merke(w, sek * 1000); koepfe.add(v);
                // kurze, schwache Stuecke, die sich weit ueberlappen und sofort verglimmen: ein durchgehender Schweif, der hinten ausduennt
                List<Halm> h = new ArrayList<>();
                int teile = stuecke; float lap = teile <= 3 ? 1.4f : 2.3f;
                for (int i = 0; i < teile; i++) {
                    float u = (i + .2f * zufall.nextFloat()) / teile, o = Math.min(1, u + lap / teile), q = .25f * groesse, sx = (zufall.nextFloat() - .5f) * q, sz = (zufall.nextFloat() - .5f) * q;
                    h.add(new Halm(Math.round((u * .4f + o * .6f) * sek * 1000), new Vector3f(a.x + d.x * u + sx, a.y + d.y * u, a.z + d.z * u + sz), new Vector3f(a.x + d.x * o - sx, a.y + d.y * o, a.z + d.z * o - sz), (.35f + .25f * zufall.nextFloat()) * groesse, zufall.nextInt(3) == 0 ? 0xFFD890 : 0xFFA040, cfg.feinkraft * (.18f + .12f * zufall.nextFloat()), 3, 1050 + zufall.nextInt(350)));
                }
                dazu(new Sicht(p, null), h);
            }
        }
        boolean tick(long now) {
            long t = now - start; boolean noch = super.tick(now);
            if (!aus && t >= ende) { aus = true; for (Sicht v : koepfe) if (v.p.isConnected()) { if (v.teile[0] == null) fort(v.p, v.wurzel); else { ((Prefab) v.teile[0]).invokeComponentMethod(null, "ParticleSystem", "Stop", true); for (GameObject o : v.wurzel.getChilds()) if (o != v.teile[0]) o.setActive(false); } } koepfe.removeIf(v -> v.teile[0] == null); }
            return noch || t < ende + (koepfe.isEmpty() ? 0 : 2600);
        }
        void weg() { super.weg(); if (echt) echte--; for (Sicht v : koepfe) if (v.p.isConnected()) fort(v.p, v.wurzel); koepfe.clear(); }
    }

    /** Drehung, mit der der Schweif des Spiels nach hinten zeigt. Welche Achse der Effekt ausstoesst, ist nicht dokumentiert, darum waehlbar. */
    static Quaternion schweif(int nr) {
        float h = .70710677f;
        return switch (nr) { case 2 -> new Quaternion(-h, 0, 0, h); case 3 -> new Quaternion(0, 0, -h, h); case 4 -> new Quaternion(0, 0, h, h); case 5 -> new Quaternion(1, 0, 0, 0); default -> new Quaternion(h, 0, 0, h); };
    }
    static Quaternion mal(Quaternion a, Quaternion b) {
        return new Quaternion(a.w * b.x + a.x * b.w + a.y * b.z - a.z * b.y, a.w * b.y - a.x * b.z + a.y * b.w + a.z * b.x, a.w * b.z + a.x * b.y - a.y * b.x + a.z * b.w, a.w * b.w - a.x * b.x - a.y * b.y - a.z * b.z);
    }
    /** Vergleich: stehende Rakete mit einer der fuenf Schweifrichtungen. */
    final class Stand extends Ding {
        final long ende = jetzt + 25000;
        Stand(Vector3f pos, int nr) {
            super(pos);
            for (Player p : zuschauer(pos)) {
                GameObject w = new GameObject(); w.setLocalPosition(pos.x, pos.y, pos.z); Quaternion kd = kometDrehung(new Vector3f(0, 1, 0), p, pos), n = mal(kd, schweif(nr));
                Prefab r = new Prefab(prefab(RAKETE)); r.setLocalRotation(kd); r.setLocalScale(2, 2, 2); w.addChild(r);
                for (String s : new String[]{FUNKEN, VFX + "firework_trail.prefab"}) { Prefab f = new Prefab(prefab(s)); f.setLocalRotation(n); f.setLocalScale(2, 2, 2); w.addChild(f); }
                zeige(p, w); sichten.add(new Sicht(p, w));
            }
        }
        boolean tick(long t) { return t < ende; }
    }

    /** Misst, welcher Effekt wie viel Bildrate kostet: viele gleiche Objekte, ein paar Sekunden lang. */
    static final String[] MESSUNG = {"28 Funkensprüher", "28 Raketenschweife", "80 Lichtstreifen der Schrift", "6 große Kugeln", "6 große Chrysanthemen (lange Schweife)", "6 große Kaskaden", "3 Lichtblitze (Lampen, die die Landschaft beleuchten)"};
    final class Messung extends Ding {
        final long start = jetzt; final int art;
        Messung(Vector3f pos, int art) {
            super(pos); this.art = art; int n = new int[]{28, 28, 80, 6, 6, 6, 3}[art];
            for (Player p : zuschauer(pos)) {
                Sicht s = new Sicht(p, null); s.dreh = zumSpieler(p, pos, 1); s.teile = new GameObject[n];
                for (int i = 0; i < n; i++) {
                    int reihe = art < 2 ? 7 : art == 2 ? 16 : 3; float ab = art < 2 ? 9 : art == 2 ? 6 : 38; Vector3f r = s.dreh.mult(new Vector3f((i % reihe - (reihe - 1) / 2f) * ab, (i / reihe) * ab * .8f, 0)), o = new Vector3f(pos.x + r.x, pos.y + r.y, pos.z + r.z); Prefab f;
                    if (art == 6) { Light l = new Light(Light.Type.Point, cfg.lichtkraft, 220, 0xFFC860FF); l.setRadius(8); l.setVisibleDistance(1000); l.setShadowsEnabled(false); l.setLocalPosition(o); s.teile[i] = l; zeige(p, l); continue; }
                    if (art < 2) { f = new Prefab(prefab(art == 0 ? FUNKEN : VFX + "firework_trail.prefab")); f.setLocalPosition(o); f.setLocalScale(4, 4, 4); }
                    else if (art == 2) { f = feuer(p, o, .07f, .25f, 0xFFC830, 0xFFE8A0, cfg.feinkraft, korn(p, o) * 1.25f, 2); f.setVFXPlayRate(null, .5f); }
                    else { f = new Prefab(prefab(VFX + (art == 5 ? "Firework02.prefab" : "Firework01.prefab"))); f.setLocalPosition(o); f.setLocalScale(2.8f, 2.8f, 2.8f); f.setVFXParameter(null, "StartColor", vier(0xFF5050)); f.setVFXParameter(null, "EndColor", vier(0xFFC830)); f.setVFXParameter(null, "ColorIntensity", cfg.partikelkraft * .7f); if (art < 5) { f.setVFXParameter(null, "Size", Math.max(.075f, korn(p, o) / 2.8f)); f.setVFXParameter(null, "TrailCount", art == 3 ? 6 : 55); } }
                    s.teile[i] = f; zeige(p, f);
                }
                sichten.add(s);
            }
        }
        boolean tick(long t) { return t < start + 7000; }
        void weg() { for (Sicht s : sichten) if (s.p.isConnected()) for (GameObject o : s.teile) fort(s.p, o); sichten.clear(); }
    }

    /** Bodenfontaene: schmale, hohe Feuerwerke in schneller Folge, dazu spruehende Funken an der Duese. */
    final class Fontaene extends Ding {
        final long start = jetzt, dauer; final float hoehe; final int a, b; private long letzte; private int n; private final List<Long> zeiten = new ArrayList<>(); private final List<List<GameObject>> stoesse = new ArrayList<>();
        Fontaene(Vector3f pos, float hoehe, float sek, int a, int b) { super(pos); this.hoehe = hoehe; this.a = a; this.b = b; dauer = Math.round(sek * 1000); for (Player p : zuschauer(pos)) sichten.add(new Sicht(p, null)); }
        boolean tick(long t) {
            long u = t - start;
            if (u < dauer && t - letzte >= 340) {
                letzte = t; List<GameObject> l = new ArrayList<>(); float hy = hoehe / KUGEL * (.75f + .4f * zufall.nextFloat()) * Math.min(1, .5f + u / 2000f), hx = hoehe / KUGEL * (.13f + .08f * zufall.nextFloat()); int f = n++ % 3 == 2 ? b : a;
                for (Sicht s : sichten) { Prefab q = null; if (s.p.isConnected()) { q = feuer(s.p, new Vector3f(pos.x, pos.y + .3f, pos.z), hx, hy, f, Effekte.mischen(f, 0xFFFFFF, .3f), cfg.feinkraft * 3, korn(s.p, pos), 3); zeige(s.p, q); } l.add(q); }
                stoesse.add(l); zeiten.add(t + 3600);
            }
            while (!zeiten.isEmpty() && t >= zeiten.get(0)) { zeiten.remove(0); loeschen(stoesse.remove(0)); }
            return u < dauer || !stoesse.isEmpty();
        }
        private void loeschen(List<GameObject> l) { for (int i = 0; i < Math.min(l.size(), sichten.size()); i++) { Sicht s = sichten.get(i); if (l.get(i) != null && s.p.isConnected()) fort(s.p, l.get(i)); } }
        /** Beim Abmelden bleibt der Platz in der Liste, damit die Zuordnung der Stoesse stimmt. */
        void weg() { for (List<GameObject> l : stoesse) loeschen(l); stoesse.clear(); zeiten.clear(); sichten.clear(); }
    }

    /** Partikeleffekt aus dem Spiel. */
    final class Partikel extends Ding {
        final long ende, seit = jetzt; private float voll, zuletzt = 1; private boolean klein;
        Partikel(Vector3f pos, int nr, int a, int b, float groesse, int schweif) { this(pos, nr, a, b, groesse, schweif, 1, 0); }
        Partikel(Vector3f pos, int nr, int a, int b, float groesse, int schweif, float rate, float sink) {
            super(pos); ende = jetzt + Math.round((groesse < 1 ? 5200 : 6500) / Math.min(1, rate * 1.15f)); int spar = sink > 0 ? 22 : 8;
            for (Player p : zuschauer(pos)) {
                int sw0 = sparsam.test(p) ? Math.min(schweif == 0 ? spar : schweif, spar) : schweif, sw = schweif(p, sw0); Prefab q = aus(p, VFX + "Firework0" + nr + ".prefab", sw > 0 ? "" : " ohne"); { Stueck u = stuecke.get(q); if (u != null) u.schweif = 1 + (sw > 0 && nr == 1 ? sw : 12); }
                q.setLocalPosition(pos.x, pos.y, pos.z); q.setLocalScale(groesse, groesse, groesse);
                if (nr < 3) {   // Firework03 hat keine einstellbaren Werte
                    q.setVFXParameter(null, "StartColor", vier(a)); q.setVFXParameter(null, "EndColor", vier(b));
                    voll = cfg.partikelkraft * Math.max(.2f, Math.min(.7f, groesse * .3f)); klein = nr == 1 && groesse < 1.3f && sink == 0; if (klein) zuletzt = .2f; q.setVFXParameter(null, "ColorIntensity", voll * zuletzt); if (nr == 1) { q.setVFXParameter(null, "Size", Math.max(.075f, korn(p, pos) / groesse)); if (sw > 0) q.setVFXParameter(null, "TrailCount", sw); }
                }
                if (rate != 1) q.setVFXPlayRate(null, rate); zeige(p, q); if (sink > 0) { q.moveToLocalPosition(new Vector3f(pos.x, pos.y - sink, pos.z), sink * 1000 / (ende - jetzt)); merke(q, ende - jetzt); } sichten.add(new Sicht(p, q));
            }
        }
        boolean tick(long t) {   // weich ausblenden statt am Ende einfach zu verschwinden
            float u = (t - seit) / (float) (ende - seit); if (klein && voll > 0 && u < .4f && zuletzt < 1) { float k = Math.min(1, .2f + .8f * (t - seit) / 450f); if (k - zuletzt > .12f || k == 1) { zuletzt = k; for (Sicht s : sichten) if (s.p.isConnected()) ((Prefab) s.wurzel).setVFXParameter(null, "ColorIntensity", voll * k); } }
            if (voll > 0 && u > .4f) { double c = Math.cos((u - .4) / .6 * Math.PI / 2); float k = (float) (c * c); if (zuletzt - k > .07f) { zuletzt = k; for (Sicht s : sichten) if (s.p.isConnected()) ((Prefab) s.wurzel).setVFXParameter(null, "ColorIntensity", voll * k); } }
            return t < ende;
        }
    }

    final class Blitz extends Ding {
        final long start = jetzt; int stufe = 0; final float kraft;
        Blitz(Vector3f pos, int farbe, float kraft) {
            super(pos); this.kraft = kraft; lichter++;
            for (Player p : zuschauer(pos)) { if (!pracht.test(p)) continue;   // eine Lampe mit 220 m Reichweite druecken schwache Rechner von 60 auf 8 FPS
                Light l = new Light(Light.Type.Point, kraft, 220, farbe << 8 | 0xFF);
                l.setRadius(8); l.setVisibleDistance(1000); l.setShadowsEnabled(false);
                l.setLocalPosition(pos.x, pos.y, pos.z); zeige(p, l); sichten.add(new Sicht(p, l));
            }
        }
        boolean tick(long t) {
            int s = (int) ((t - start) / 160); if (s >= 6) return false;
            if (s != stufe) { stufe = s; for (Sicht v : sichten) ((Light) v.wurzel).setIntensity(kraft * (float) Math.pow(.55, s)); }
            return true;
        }
        void weg() { super.weg(); lichter = Math.max(0, lichter - 1); }
    }

    // ------------------------------------------------------------------ Aufrufe

    void flug(Vector3f a, Vector3f b, float sek, float groesse, boolean modell) { new Flug(a, b, sek, groesse, modell, null, modell ? 14 : 9).an(); }
    void partikel(Vector3f pos, int nr, int a, int b, float groesse) { partikel(pos, nr, a, b, groesse, 0); }
    void partikel(Vector3f pos, int nr, int a, int b, float groesse, int schweif) { if (cfg.partikel && !voll()) new Partikel(pos, nr, a, b, groesse, schweif).an(); }
    void fontaene(Vector3f pos, float h, float sek, int a, int b) { if (!voll()) new Fontaene(pos, h, sek, a, b).an(); }
    void blitz(Vector3f pos, int farbe, float faktor) { if (cfg.lichtkraft > 0 && lichter < 3) new Blitz(pos, farbe, cfg.lichtkraft * faktor).an(); }

    /** Haengende Goldfaeden: grosses Feuerwerk mit langen Schweifen in Zeitlupe, das dabei langsam absinkt. */
    void haengend(Vector3f pos, int a, int b, float groesse, int schweif, float rate, float sink) { if (cfg.partikel && !voll()) new Partikel(pos, 1, a, b, groesse, schweif, rate, sink).an(); }

    /** Spielt einen Spielsound: naeher am Zuhoerer als das Feuerwerk (sonst zu leise), dafuer mit Schallverzoegerung. */
    void ton(String name, Vector3f pos, float faktor) {
        if (cfg.lautstaerke <= 0) return;
        for (Player p : zuschauer(pos)) {
            Vector3f q = p.getPosition(), d = new Vector3f(pos.x - q.x, pos.y - q.y, pos.z - q.z); float l = laenge(d);
            float k = l > cfg.tonabstand ? cfg.tonabstand / l : 1;
            Vector3f o = new Vector3f(q.x + d.x * k, q.y + d.y * k, q.z + d.z * k);
            spaeter(Math.min(.8, l / 340.0), () -> {
                if (!p.isConnected()) return;
                GameSound s = p.playGameSound(name, o); if (s != null && cfg.lautstaerke * faktor != 1) s.setVolume(cfg.lautstaerke * faktor);
            });
        }
    }

    PrefabAsset prefab(String pfad) { return prefabs.computeIfAbsent(pfad, PrefabAsset::loadFromGame); }
    void ende() { allesWeg(); vorratLeeren(); for (PrefabAsset p : prefabs.values()) p.dispose(); prefabs.clear(); }

    // ------------------------------------------------------------------ Mathematik (Unity: linkshaendig, Y oben)

    static Vector4f vier(int rgb) { return new Vector4f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1); }
    static float laenge(Vector3f v) { return (float) Math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z); }
    private static double[] norm(double x, double y, double z) { double l = Math.sqrt(x * x + y * y + z * z); return l < 1e-9 ? new double[]{0, 0, 1} : new double[]{x / l, y / l, z / l}; }
    private static double[] kreuz(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }

    /** +Z zeigt vom Spieler zum Objekt, +X ist damit fuer ihn rechts. neigung 0 = senkrecht stehend, 1 = ganz zugewandt. */
    static Quaternion zumSpieler(Player p, Vector3f pos, float neigung) {
        Vector3f q = p.getPosition(); double dx = pos.x - q.x, dy = (pos.y - q.y - 1.7) * neigung, dz = pos.z - q.z;
        double h = Math.hypot(dx, dz); if (h < 1) { dx = 0; dz = 1; h = 1; }
        double max = h * 3; dy = Math.max(-max, Math.min(max, dy));   // fast senkrecht darueber: nicht flach legen
        double[] z = norm(dx, dy, dz), x = norm(z[2], 0, -z[0]);
        return ausAchsen(x, kreuz(z, x), z);
    }
    /** +Y zeigt in Flugrichtung, die Flaeche dabei moeglichst zum Spieler. */
    static Quaternion kometDrehung(Vector3f d, Player p, Vector3f pos) {
        Vector3f q = p.getPosition(); double[] y = norm(d.x, d.y, d.z), v = norm(pos.x - q.x, 0, pos.z - q.z), x = kreuz(y, v);
        if (Math.abs(x[0]) + Math.abs(x[1]) + Math.abs(x[2]) < 1e-3) x = new double[]{1, 0, 0};
        x = norm(x[0], x[1], x[2]);
        return ausAchsen(x, y, kreuz(x, y));
    }
    static Quaternion ausAchsen(double[] a, double[] b, double[] c) {
        double x, y, z, w, t = a[0] + b[1] + c[2], s;
        if (t > 0) { s = Math.sqrt(t + 1) * 2; w = s / 4; x = (b[2] - c[1]) / s; y = (c[0] - a[2]) / s; z = (a[1] - b[0]) / s; }
        else if (a[0] > b[1] && a[0] > c[2]) { s = Math.sqrt(1 + a[0] - b[1] - c[2]) * 2; w = (b[2] - c[1]) / s; x = s / 4; y = (b[0] + a[1]) / s; z = (c[0] + a[2]) / s; }
        else if (b[1] > c[2]) { s = Math.sqrt(1 + b[1] - a[0] - c[2]) * 2; w = (c[0] - a[2]) / s; x = (b[0] + a[1]) / s; y = s / 4; z = (c[1] + b[2]) / s; }
        else { s = Math.sqrt(1 + c[2] - a[0] - b[1]) * 2; w = (a[1] - b[0]) / s; x = (c[0] + a[2]) / s; y = (c[1] + b[2]) / s; z = s / 4; }
        return new Quaternion((float) x, (float) y, (float) z, (float) w);
    }
}
