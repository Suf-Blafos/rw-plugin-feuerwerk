package feuerwerk;

import feuerwerk.Effekte.Ort;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import net.risingworld.api.assets.*;
import net.risingworld.api.collider.BoxCollider;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.*;
import net.risingworld.api.ui.style.*;
import net.risingworld.api.utils.*;
import net.risingworld.api.worldelements.*;

/** Raketenbatterien in der Welt: aufstellen, ansehen, mit F oeffnen, Shows nach Uhrzeit zuenden. Eine Datei je Welt (batterien/WELT.txt). */
final class Batterien {
    static final int[] TAKTE = {0, 15, 30, 60, 120, 1440}; static final String[] TAKTNAMEN = {"Aus", "Alle 15 Min.", "Alle 30 Min.", "Stündlich", "Alle 2 Std.", "Täglich 0 Uhr"};
    private static final int HOECHSTENS = 60; private static final float REICHWEITE = 6, TASTE = 9, SICHT = 140;

    final class Batterie {
        Vector3f pos; float dreh; final String besitzer; String show = "Kunterbunt", name = "", eigner = ""; boolean fertig = true, en; /** Fuer alle Spieler auf dem Server statt aus dieser Kiste. */ boolean weit; int takt; long naechste;
        final Map<Integer, GameObject> sicht = new HashMap<>();
        Batterie(Vector3f pos, float dreh, String besitzer) { this.pos = pos; this.dreh = dreh; this.besitzer = besitzer; }
        /** Raketen starten aus den Rohren, das Bild steht dahinter in Blickrichtung dessen, der sie aufgestellt hat. */
        Ort ort() { return new Ort(pos, (float) Math.sin(dreh), (float) Math.cos(dreh), false, pos).mit(new Vector3f(pos.x, pos.y + 1.1f, pos.z)); }
        /** Fenster oeffnen und zuenden. */
        boolean bedienbar(Player p) { return pl.cfg.fremdeAbspielen || darf(p); }
        boolean darf(Player p) { return p.isAdmin() || !weit && besitzer.equals(p.getUID()) && pl.darfStellen(p); }   // was alle sehen, stellt nur ein Admin ein
        long ansage() { return weit ? FeuerwerkPlugin.VORLAUF * 1000L : 0; }
    }
    /** Ein Spieler traegt gerade eine Batterie vor sich her. */
    private static final class Trage { final Player p; final Batterie umzug; GameObject modell; UILabel hinweis; Vector3f ziel, ist; float dreh; long gefragt; boolean offen; Trage(Player p, Batterie b) { this.p = p; umzug = b; } }

    private final FeuerwerkPlugin pl; private final Path datei; final List<Batterie> alle = new ArrayList<>();
    private final Map<Integer, Trage> trage = new HashMap<>(); private final Map<Integer, UILabel> tipp = new HashMap<>(); private final Set<Integer> hoert = new HashSet<>(); private final Map<Integer, Long> gedrueckt = new HashMap<>();
    private final List<Asset> assets = new ArrayList<>(); private List<Object[]> bauteile; private Object[] pfeil; private long letzte, letzteTrage;

    Batterien(FeuerwerkPlugin pl, Path ordner, String welt) {
        this.pl = pl; String w = welt == null ? "" : welt.replaceAll("[^\\p{L}\\p{N} _-]", "_").trim(); datei = ordner.resolve((w.isEmpty() ? "welt" : w) + ".txt"); laden();
    }

    // ------------------------------------------------------------------ Datei
    private void laden() {
        if (!Files.exists(datei)) return;
        try {
            for (String z : Files.readAllLines(datei, StandardCharsets.UTF_8)) {
                if (z.isBlank() || z.startsWith("#")) continue;
                try {
                    String[] t = z.split(";", -1); Batterie b = new Batterie(new Vector3f(Float.parseFloat(t[0]), Float.parseFloat(t[1]), Float.parseFloat(t[2])), Float.parseFloat(t[3]), t[4]);
                    b.takt = Integer.parseInt(t[5]); b.fertig = Boolean.parseBoolean(t[6]); b.show = t[7]; b.en = t.length > 8 && t[8].equals("en"); b.name = t.length > 9 ? t[9] : ""; b.weit = t.length > 10 && t[10].equals("alle"); b.eigner = t.length > 11 ? t[11] : ""; planen(b); alle.add(b);
                } catch (RuntimeException e) { FeuerwerkPlugin.log("Batterie uebersprungen: " + z); }
            }
        } catch (IOException e) { FeuerwerkPlugin.log("Batterien nicht lesbar: " + e.getMessage()); }
    }
    void speichern() {
        List<String> z = new ArrayList<>(); z.add("# x;y;z;drehung;besitzer;takt in minuten;fertige show;show;sprache;name;reichweite;name des besitzers");
        for (Batterie b : alle) z.add(b.pos.x + ";" + b.pos.y + ";" + b.pos.z + ";" + b.dreh + ";" + b.besitzer + ";" + b.takt + ";" + b.fertig + ";" + b.show.replace(";", ",") + ";" + (b.en ? "en" : "de") + ";" + b.name + ";" + (b.weit ? "alle" : "hier") + ";" + eigner(b));
        try { Files.createDirectories(datei.getParent()); Files.write(datei, z, StandardCharsets.UTF_8); } catch (IOException e) { FeuerwerkPlugin.log("Batterien speichern: " + e.getMessage()); }
    }

    // ------------------------------------------------------------------ Zeitplan
    /** Naechster Start nach der Uhr des Servers. Bei einem Countdown faellt die Null auf die volle Zeit, die Show beginnt entsprechend frueher. */
    void planen(Batterie b) {
        if (b.takt <= 0) { b.naechste = 0; return; }
        Schau s = pl.holeShow(b.show, b.fertig, b.en); long vor = (s == null ? 0 : Math.round(s.vorlauf() * 1000)) + b.ansage(), jetzt = Himmel.uhr.getAsLong();
        ZonedDateTime t = Instant.ofEpochMilli(jetzt).atZone(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneId.systemDefault());
        while (t.toInstant().toEpochMilli() - vor <= jetzt) t = t.plusMinutes(b.takt); b.naechste = t.toInstant().toEpochMilli() - vor;
    }
    /** Uhrzeit, auf die der naechste Start faellt (bei Countdown die Null). */
    String wann(Batterie b) { Schau s = pl.holeShow(b.show, b.fertig, b.en); return Instant.ofEpochMilli(b.naechste + b.ansage() + (s == null ? 0 : Math.round(s.vorlauf() * 1000))).atZone(ZoneId.systemDefault()).toLocalTime().toString().substring(0, 5); }
    private void zuenden(Batterie b) {
        Schau s = pl.holeShow(b.show, b.fertig, b.en); planen(b); if (s == null) { FeuerwerkPlugin.log("Geplante Show fehlt: " + b.show); return; }
        if (pl.serverweit()) return;   // ein Feuerwerk fuer alle geht vor
        if (b.weit) { if (net.risingworld.api.Server.getAllPlayers().length > 0) { String n = b.show; boolean f = b.fertig; pl.fuerAlle(en -> pl.holeShow(n, f, en), b.name); } return; }
        if (pl.himmel.zuschauer(b.pos).isEmpty()) return;   // niemand da, der es sehen koennte
        pl.himmel.allesWeg(); pl.himmel.showLaeuft(s.laenge() + 9); s.abspielen(pl.effekte, pl.himmel, b.ort(), b.name, "");   // der Zeitplan geht vor
    }

    // ------------------------------------------------------------------ Takt
    void tick(long jetzt) {
        if (!trage.isEmpty() && jetzt - letzteTrage >= 100) { letzteTrage = jetzt; for (Trage t : new ArrayList<>(trage.values())) tragen(t, jetzt); }
        if (jetzt - letzte < 250) return; letzte = jetzt;
        for (Batterie b : new ArrayList<>(alle)) if (b.takt > 0 && jetzt >= b.naechste) zuenden(b);
        for (Player p : net.risingworld.api.Server.getAllPlayers()) if (p.isConnected()) {
            Vector3f q = p.getPosition(); int id = p.getDbID(); boolean nah = trage.containsKey(id);
            for (Batterie b : alle) {
                if (wandert(b)) continue; float d = weite(q, b.pos); GameObject m = b.sicht.get(id); nah |= d < TASTE;
                if (m == null && d < SICHT) { m = modell(true, pl.profil(p).en); m.setLocalPosition(b.pos); m.setLocalRotation(yaw(b.dreh)); b.sicht.put(id, m); p.addGameObject(m); }
                else if (m != null && d > SICHT + 20) { p.removeGameObject(m); b.sicht.remove(id); }
            }
            if (nah && hoert.add(id)) { p.registerKeys(Key.F); p.setListenForKeyInput(true); } else if (!nah && hoert.remove(id)) p.unregisterKeys(Key.F);
            if (nah && !trage.containsKey(id) && !pl.fensterOffen(p)) zielen(p);
            boolean zeigen = nah && !trage.containsKey(id) && !pl.fensterOffen(p) && blick(p) instanceof Batterie s && s.bedienbar(p); UILabel l = tipp.get(id);
            if (zeigen && l == null) { l = hinweis(Sprache.t(pl.profil(p).en, blick(p) instanceof Batterie x && !x.darf(p) ? "<b>F</b>  Feuerwerk starten" : "<b>F</b>  Feuerwerk öffnen"), 260); tipp.put(id, l); p.addUIElement(l); } else if (!zeigen && l != null) { p.removeUIElement(l); tipp.remove(id); }
        }
    }
    private boolean wandert(Batterie b) { for (Trage t : trage.values()) if (t.umzug == b) return true; return false; }
    private static float weite(Vector3f a, Vector3f b) { return Himmel.laenge(new Vector3f(a.x - b.x, a.y - b.y, a.z - b.z)); }
    /** Punkt unter dem Fadenkreuz, vom Spielclient gemeldet: {x, y, z, Zeit}. */
    private final Map<Integer, double[]> ziel = new HashMap<>();
    private void zielen(Player p) {
        int id = p.getDbID(); p.raycastFromScreenPosition(.5f, .5f, true, 16, BODEN, false, r -> FeuerwerkPlugin.allein(() -> { Vector3f v = r == null || !r.hasCollision() ? null : r.getCollisionPoint(); if (v == null) ziel.remove(id); else ziel.put(id, new double[]{v.x, v.y, v.z, Himmel.uhr.getAsLong()}); }));
    }
    /**
     * Welche Batterie liegt unter dem Fadenkreuz? Zuerst zaehlt der Punkt, den der Client genau in der Bildmitte trifft; das stimmt auch, wenn die
     * Kamera hoeher oder hinter dem Spieler steht. Zusaetzlich gilt ein Strahl vom Auge durch den ganzen Koerper aus Kiste und Raketen.
     */
    Batterie blick(Player p) {
        Vector3f q = p.getPosition(), d = p.getViewDirection(), a = p.getViewPosition(); if (a == null || weite(a, q) > 8 || weite(a, q) < .3f) a = new Vector3f(q.x, q.y + 1.65f, q.z);
        Batterie best = null; float nah = 99; double[] z = ziel.get(p.getDbID()); if (z != null && Himmel.uhr.getAsLong() - z[3] > 1200) z = null;
        for (Batterie b : alle) {
            float w = weite(q, b.pos); if (wandert(b) || w > REICHWEITE || w > nah) continue;
            if (z != null && trifft(b, z[0], z[1], z[2], 0, 0, 0) || trifft(b, a.x, a.y, a.z, d.x, d.y, d.z)) { best = b; nah = w; }
        }
        return best;
    }
    /** Trifft der Strahl (oder ohne Richtung: liegt der Punkt in) Kiste und Raketen samt etwas Rand? */
    static boolean trifft(Batterie b, double x, double y, double z, double dx, double dy, double dz) {
        double s = Math.sin(b.dreh), c = Math.cos(b.dreh), ax = x - b.pos.x, az = z - b.pos.z; double[] o = {ax * c - az * s, y - b.pos.y, ax * s + az * c}, v = {dx * c - dz * s, dy, dx * s + dz * c}, lo = {-.7, -.12, -.6}, hi = {.7, 1.3, .6}; double von = 0, bis = 99;
        for (int i = 0; i < 3; i++) { if (Math.abs(v[i]) < 1e-6) { if (o[i] < lo[i] || o[i] > hi[i]) return false; continue; } double t0 = (lo[i] - o[i]) / v[i], t1 = (hi[i] - o[i]) / v[i]; von = Math.max(von, Math.min(t0, t1)); bis = Math.min(bis, Math.max(t0, t1)); }
        return von <= bis;
    }

    // ------------------------------------------------------------------ Aufstellen
    boolean traegt(Player p) { return trage.containsKey(p.getDbID()); }
    /** Name des Besitzers; wer online ist, zaehlt mit seinem jetzigen Namen, sonst der zuletzt bekannte. */
    static String eigner(Batterie b) {
        String n = null; try { for (Player p : net.risingworld.api.Server.getAllPlayers()) if (b.besitzer.equals(p.getUID())) n = p.getName(); if (n == null && b.eigner.isEmpty()) n = net.risingworld.api.Server.getLastKnownPlayerName(b.besitzer); } catch (RuntimeException e) { }
        if (n != null) b.eigner = n.replaceAll("[;\\r\\n]", " ").trim(); return b.eigner;
    }
    int anzahl(Player p) { int n = 0; for (Batterie b : alle) if (b.besitzer.equals(p.getUID())) n++; return n; }
    /** Eine weitere Batterie erlaubt? Admins haben keine Obergrenze ausser der fuer die ganze Welt. */
    private boolean nochEine(Player p) {
        if (alle.size() >= HOECHSTENS) { pl.sag(p, "In dieser Welt stehen schon {0} Raketenbatterien.", HOECHSTENS); return false; }
        if (!p.isAdmin() && anzahl(p) >= pl.cfg.proSpieler) { pl.sag(p, "Du hast schon {0} von {1} Batterien aufgestellt.", anzahl(p), pl.cfg.proSpieler); return false; } return true;
    }
    void aufheben(Player p, Batterie umzug) {
        if (traegt(p) || umzug != null && wandert(umzug)) return;
        if (umzug == null && !nochEine(p)) return;
        Trage t = new Trage(p, umzug); Vector3f d = p.getViewDirection(); t.dreh = 0; t.modell = modell(false, pl.profil(p).en); t.ziel = t.ist = vor(p); t.modell.setLocalPosition(t.ist); t.modell.setLocalRotation(yaw((float) Math.atan2(d.x, d.z)));
        t.hinweis = hinweis(Sprache.t(pl.profil(p).en, "<b>F</b>  hinstellen      <b>R</b>  drehen      <b>ESC</b>  abbrechen      Pfeil = Richtung der Show"), 700); trage.put(p.getDbID(), t); p.addGameObject(t.modell); p.addUIElement(t.hinweis);
        if (umzug != null) unsichtbar(umzug); hoert.add(p.getDbID()); p.registerKeys(Key.F, Key.R, Key.Escape); p.setListenForKeyInput(true); p.disableClientsideKeys(Key.F, Key.R, Key.Escape);
    }
    /** Platz vor dem Spieler: wo sein Blick den Boden trifft, zwischen 2 und 5 m. */
    private static Vector3f vor(Player p) {
        Vector3f q = p.getPosition(), d = p.getViewDirection(); float h = Math.max(.05f, (float) Math.hypot(d.x, d.z)), w = d.y >= -.05f ? 5 : Math.max(2, Math.min(5, 1.65f * h / -d.y)); return new Vector3f(q.x + d.x / h * w, q.y, q.z + d.z / h * w);
    }
    private void tragen(Trage t, long jetzt) {
        if (!t.p.isConnected()) { trage.remove(t.p.getDbID()); return; }
        Vector3f v = vor(t.p); t.ziel = new Vector3f(v.x, t.ziel.y, v.z);
        // Den Boden kennt nur der Spielclient: von etwas ueber Kopfhoehe senkrecht nach unten fragen, damit es auch unter einem Dach stimmt
        if (!t.offen || jetzt - t.gefragt > 700) {
            t.offen = true; t.gefragt = jetzt; float y = t.p.getPosition().y;
            t.p.raycastFromWorldPosition(new Vector3f(v.x, y + 2.2f, v.z), new Vector3f(0, -1, 0), 16, BODEN, false, r -> FeuerwerkPlugin.allein(() -> { t.offen = false; if (r != null && r.hasCollision() && r.getCollisionPoint() != null) t.ziel = new Vector3f(t.ziel.x, r.getCollisionPoint().y, t.ziel.z); }));
        }
        float l = weite(t.ist, t.ziel); if (l > .02f) { t.modell.moveToLocalPosition(t.ziel, Math.max(.4f, l / .13f)); t.ist = t.ziel; }
        t.modell.setLocalRotation(yaw(drehung(t)));
    }
    private static final int BODEN = Layer.getBitmask(Layer.DEFAULT, Layer.TERRAIN, Layer.WORLD, Layer.CONSTRUCTION, Layer.TRANSPARENT_CONSTRUCTION, Layer.OBJECT);
    private static float drehung(Trage t) { Vector3f d = t.p.getViewDirection(); return (float) Math.atan2(d.x, d.z) + t.dreh; }
    private void ablegen(Trage t, boolean hinstellen) {
        Player p = t.p; trage.remove(p.getDbID()); if (p.isConnected()) { p.removeGameObject(t.modell); p.removeUIElement(t.hinweis); p.unregisterKeys(Key.R); pl.executeDelayed(1.5f, () -> FeuerwerkPlugin.allein(() -> tastenFrei(p))); }
        if (!hinstellen) { pl.sag(p, "Abgebrochen."); return; }
        if (!pl.darf(p) || t.umzug == null && !nochEine(p)) return;   // kann sich beim Tragen geaendert haben
        float w = drehung(t); Vector3f z = new Vector3f(t.ziel.x, t.ziel.y, t.ziel.z);
        if (t.umzug != null) { if (!alle.contains(t.umzug)) return; t.umzug.pos = z; t.umzug.dreh = w; } else { Batterie n = new Batterie(z, w, p.getUID()); n.en = pl.profil(p).en; n.eigner = p.getName(); alle.add(n); }
        Vector3f q = p.getPosition(), d = p.getViewDirection(); System.out.println(String.format(java.util.Locale.ROOT, "[Feuerwerk] Batterie hingestellt: Kiste %.1f/%.1f, Spieler %.1f/%.1f, Blick %.2f/%.2f, Show-Richtung %.2f/%.2f, gedreht um %d Grad", z.x, z.z, q.x, q.z, d.x, d.z, Math.sin(w), Math.cos(w), Math.round(Math.toDegrees(t.dreh))));
        speichern(); pl.sag(p, "Die Raketenbatterie steht, das Feuerwerk startet in der gezeigten Richtung. Schau sie an und drücke F.");
    }
    private void tastenFrei(Player p) { if (!p.isConnected() || traegt(p)) return; p.enableClientsideKeys(Key.F, Key.R); if (!pl.fensterOffen(p)) { p.enableClientsideKeys(Key.Escape); p.unregisterKeys(Key.Escape); } }
    /** true = die Taste gehoerte zur Batterie. */
    boolean taste(Player p, Key k, boolean gedruecktJetzt) {
        Trage t = trage.get(p.getDbID());
        if (t != null) { if (gedruecktJetzt) { if (k == Key.F) { gedrueckt.put(p.getDbID(), Himmel.uhr.getAsLong()); ablegen(t, true); } else if (k == Key.R) t.dreh += (float) Math.toRadians(30); else if (k == Key.Escape) ablegen(t, false); } return true; }
        if (k != Key.F) return false; if (gedruecktJetzt) oeffnen(p, blick(p)); return true;
    }
    /** Spielobjekt angeklickt: gleicher Weg wie die Taste, falls das Spiel F selbst meldet. */
    boolean angefasst(Player p, GameObject g) { for (Batterie b : alle) if (b.sicht.get(p.getDbID()) == g && g != null) { oeffnen(p, b); return true; } return false; }
    private void oeffnen(Player p, Batterie b) {
        long j = Himmel.uhr.getAsLong(); if (b == null || traegt(p) || pl.fensterOffen(p) || j - gedrueckt.getOrDefault(p.getDbID(), 0L) < 500) return; gedrueckt.put(p.getDbID(), j); if (!b.bedienbar(p)) { pl.sag(p, "Diese Batterie dürfen nur ihr Besitzer und Admins bedienen."); return; } pl.oeffnen(p, 2, b);
    }
    private void unsichtbar(Batterie b) { for (Player p : net.risingworld.api.Server.getAllPlayers()) { GameObject m = b.sicht.get(p.getDbID()); if (m != null && p.isConnected()) p.removeGameObject(m); } b.sicht.clear(); }
    /** Richtung aendern: ganz umdrehen oder so, dass die Show vor dem Spieler steht. */
    void umdrehen(Batterie b) { drehen(b, b.dreh + (float) Math.PI); }
    void vorMich(Batterie b, Player p) { Vector3f d = p.getViewDirection(); drehen(b, (float) Math.atan2(d.x, d.z)); }
    private void drehen(Batterie b, float w) { b.dreh = (float) Math.atan2(Math.sin(w), Math.cos(w)); for (GameObject m : b.sicht.values()) m.setLocalRotation(yaw(b.dreh)); speichern(); }
    /** Neue Sprache: Kisten dieses Spielers neu etikettieren (tick baut sie auf), seine eigenen Batterien zuenden Shows in dieser Sprache. */
    void sprache(Player p, boolean en) {
        for (Batterie b : alle) { GameObject m = b.sicht.remove(p.getDbID()); if (m != null) p.removeGameObject(m); if (b.besitzer.equals(p.getUID())) b.en = en; }
        UILabel l = tipp.remove(p.getDbID()); if (l != null) p.removeUIElement(l); speichern();
    }
    /** Eine eigene Show wurde geloescht: Batterien, die sie nutzen, auf eine fertige umstellen. */
    int ohneShow(String n) { int k = 0; for (Batterie b : alle) if (!b.fertig && b.show.equalsIgnoreCase(n)) { b.show = "Kunterbunt"; b.fertig = true; b.takt = 0; planen(b); k++; } if (k > 0) speichern(); return k; }
    void abbauen(Batterie b) { unsichtbar(b); alle.remove(b); speichern(); }
    void spielerWeg(Player p) { int id = p.getDbID(); trage.remove(id); tipp.remove(id); hoert.remove(id); gedrueckt.remove(id); ziel.remove(id); for (Batterie b : alle) b.sicht.remove(id); }
    void ende() {
        for (Trage t : new ArrayList<>(trage.values())) if (t.p.isConnected()) { t.p.removeGameObject(t.modell); t.p.removeUIElement(t.hinweis); t.p.enableClientsideKeys(Key.F, Key.R, Key.Escape); } trage.clear();
        for (Batterie b : alle) unsichtbar(b);
        for (Player p : net.risingworld.api.Server.getAllPlayers()) { UILabel l = tipp.get(p.getDbID()); if (l != null && p.isConnected()) p.removeUIElement(l); if (hoert.contains(p.getDbID()) && p.isConnected()) p.unregisterKeys(Key.F, Key.R); }
        tipp.clear(); hoert.clear(); for (Asset a : assets) a.dispose(); assets.clear(); bauteile = null; pfeil = null;
    }

    // ------------------------------------------------------------------ Modell
    private static Quaternion yaw(float a) { return new Quaternion(0, (float) Math.sin(a / 2), 0, (float) Math.cos(a / 2)); }
    private static UILabel hinweis(String s, float b) {
        UILabel l = new UILabel(s); l.setRichTextEnabled(true); l.setPivot(Pivot.MiddleCenter); l.setPosition(50, 72, true); l.setSize(b, 38, false); l.setFontSize(18); l.setFontColor(0xFFFFFFFF); l.setTextAlign(TextAnchor.MiddleCenter);
        l.setBackgroundColor(Fenster.GRUND); l.setBorder(2); l.setBorderColor(Fenster.RAHMEN); return l;
    }
    /** Jeder Spieler bekommt ein eigenes Modell, Netze und Farben werden geteilt. */
    private GameObject modell(boolean fest, boolean en) {
        if (bauteile == null) bauen(); GameObject w = new GameObject(); if (!fest) w.addChild(new Model((MeshAsset) pfeil[0], (MaterialAsset) pfeil[1]));   // Pfeil nur beim Platzieren
        for (int i : new int[]{0, en ? 2 : 1}) w.addChild(new Model((MeshAsset) bauteile.get(i)[0], (MaterialAsset) bauteile.get(i)[1]));
        if (fest) w.setCollider(new BoxCollider(0, .575f, 0, 1.12f, 1.15f, .92f)); return w;
    }
    /** Netz mit Texturkoordinaten. Ein Feld ist ein Ausschnitt der Textur batterie.jpg: x, y, Breite, Hoehe in Pixeln von oben links. */
    private static final class Netz {
        final List<float[]> e = new ArrayList<>(); final List<Integer> d = new ArrayList<>(); final boolean kacheln;
        /** kacheln: Texturkoordinaten in Metern fuer die Bautextur des Spiels statt Ausschnitten aus batterie.jpg. */
        Netz(boolean kacheln) { this.kacheln = kacheln; }
        /** Viereck unten links, unten rechts, oben rechts, oben links (von vorne gesehen); n = eine Normale oder je Ecke eine. */
        void viereck(double[] a, double[] b, double[] c, double[] f, double[] feld, boolean quer, double[]... n) {
            double[] m = n[0], u = {b[0] - a[0], b[1] - a[1], b[2] - a[2]}, v = {c[0] - a[0], c[1] - a[1], c[2] - a[2]}; double s = (u[1] * v[2] - u[2] * v[1]) * m[0] + (u[2] * v[0] - u[0] * v[2]) * m[1] + (u[0] * v[1] - u[1] * v[0]) * m[2]; int i = e.size(), k = 0;
            double x0 = feld[0] + 2, x1 = feld[0] + feld[2] - 2, y0 = feld[1] + feld[3] - 2, y1 = feld[1] + 2; double[][] t = quer ? new double[][]{{x0, y0}, {x0, y1}, {x1, y1}, {x1, y0}} : new double[][]{{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}};
            for (double[] p : new double[][]{a, b, c, f}) { double[] q = n.length > 1 ? n[k] : m; e.add(new float[]{(float) p[0], (float) p[1], (float) p[2], (float) q[0], (float) q[1], (float) q[2], (float) (t[k][0] / 2048), (float) (1 - t[k][1] / 2048)}); k++; }
            for (int r : s > 0 ? new int[]{0, 1, 2, 0, 2, 3} : new int[]{0, 2, 1, 0, 3, 2}) d.add(i + r);
        }
        /** Brett aus der Bautextur des Spiels: Deren Maserung laeuft senkrecht (v), also wird v an die Laengsachse gelegt. nr versetzt den Ausschnitt. */
        void brett(double x, double y, double z, double b, double h, double t, int nr) {
            double[][] ns = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}; double[] m = {x, y, z}, g = {b / 2, h / 2, t / 2}; int lang = b >= h && b >= t ? 0 : h >= t ? 1 : 2;
            for (double[] n : ns) {
                int na = n[0] != 0 ? 0 : n[1] != 0 ? 1 : 2, va = na == lang ? (na + 1) % 3 : lang, ua = 3 - na - va; double[] v = new double[3], u = new double[3]; v[va] = 1; u[ua] = 1;
                // Tangente fuer das Relief: u-Richtung, w so dass cross(n, u) * w = v
                double k = (n[1] * u[2] - n[2] * u[1]) * v[0] + (n[2] * u[0] - n[0] * u[2]) * v[1] + (n[0] * u[1] - n[1] * u[0]) * v[2]; int i0 = e.size(); double ou = nr * .37 % 1, ov = nr * .61 % 1;
                for (double[] q : new double[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) { double[] p = new double[3]; for (int i = 0; i < 3; i++) p[i] = m[i] + (n[i] + u[i] * q[0] + v[i] * q[1]) * g[i]; e.add(new float[]{(float) p[0], (float) p[1], (float) p[2], (float) n[0], (float) n[1], (float) n[2], (float) (ou + (q[0] + 1) * g[ua]), (float) (ov + (q[1] + 1) * g[va]), (float) u[0], (float) u[1], (float) u[2], (float) k}); }
                // Vorderseite: u x v zeigt nach n, wenn k > 0
                double s = (u[1] * v[2] - u[2] * v[1]) * n[0] + (u[2] * v[0] - u[0] * v[2]) * n[1] + (u[0] * v[1] - u[1] * v[0]) * n[2]; for (int r : s > 0 ? new int[]{0, 1, 2, 0, 2, 3} : new int[]{0, 2, 1, 0, 3, 2}) d.add(i0 + r);
            }
        }
        /** Drehkoerper um eine geneigte Achse, Profil aus Radius und Hoehe. dreh = Anfang des Etiketts. */
        void drehen(double x, double y, double z, double neig, double dreh, double[][] profil, double[] feld) {
            int n = 20; double s = Math.sin(neig), c = Math.cos(neig);
            for (int k = 0; k + 1 < profil.length; k++) for (int i = 0; i < n; i++) {
                double w0 = dreh + 2 * Math.PI * i / n, w1 = dreh + 2 * Math.PI * (i + 1) / n, r0 = profil[k][0], h0 = profil[k][1], r1 = profil[k + 1][0], h1 = profil[k + 1][1], l = Math.hypot(r1 - r0, h1 - h0); if (l < 1e-6) continue;
                double[][] p = {{r0 * Math.cos(w0), h0, r0 * Math.sin(w0)}, {r0 * Math.cos(w1), h0, r0 * Math.sin(w1)}, {r1 * Math.cos(w1), h1, r1 * Math.sin(w1)}, {r1 * Math.cos(w0), h1, r1 * Math.sin(w0)}}, nn = new double[4][];
                for (int q = 0; q < 4; q++) { double w = q == 1 || q == 2 ? w1 : w0; nn[q] = new double[]{Math.cos(w) * (h1 - h0) / l, -(r1 - r0) / l, Math.sin(w) * (h1 - h0) / l}; kippen(nn[q], s, c, 0, 0, 0); kippen(p[q], s, c, x, y, z); }
                double[] f = {feld[0] + feld[2] * i / n - 2, feld[1], feld[2] / n + 4, feld[3]}; if (i == 0) { f[0] += 2; f[2] -= 2; } if (i == n - 1) f[2] -= 2;
                if (r0 < 1e-6) dreieck(p[2], p[3], p[0], f, nn[2], nn[3], nn[0]); else if (r1 < 1e-6) dreieck(p[0], p[1], p[2], f, nn[0], nn[1], nn[2]); else viereck(p[0], p[1], p[2], p[3], f, false, nn);
            }
        }
        private void dreieck(double[] a, double[] b, double[] c, double[] f, double[] na, double[] nb, double[] nc) { viereck(a, b, c, c, f, false, na, nb, nc, nc); d.subList(d.size() - 3, d.size()).clear(); }
        private static void kippen(double[] q, double s, double c, double x, double y, double z) { double a = q[0] * c + q[1] * s, b = -q[0] * s + q[1] * c; q[0] = a + x; q[1] = b + y; q[2] += z; }
        MeshAsset fertig(String name) { MeshAsset m = MeshAsset.create(name, e.size(), d.size()); for (float[] p : e) { m.addVertex(p[0], p[1], p[2]); m.addNormal(new Vector3f(p[3], p[4], p[5])); m.addUV(p[6], p[7]); if (kacheln) m.addTangent(new Vector4f(p[8], p[9], p[10], p[11])); } for (int i : d) m.addIndex(i); m.uploadMeshData(false); return m; }
    }
    /** Textur aus der eigenen Jar, notfalls direkt aus der Datei gelesen. */
    private byte[] bild() throws IOException { return quelle(pl, "batterie.jpg"); }
    static byte[] quelle(FeuerwerkPlugin pl, String datei) throws IOException {
        try (java.io.InputStream in = Batterien.class.getResourceAsStream("/resources/" + datei)) { if (in != null) return in.readAllBytes(); }
        try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(pl.getPath() + "/Feuerwerk.jar"); java.io.InputStream in = z.getInputStream(z.getEntry("resources/" + datei))) { return in.readAllBytes(); }
    }
    /** Brettkiste mit neun Papprohren in Holzwolle, aus jedem schaut eine Rakete. Rund 1,1 m breit und 1,2 m hoch. Ein Netz, ein Material, eine Textur. */
    private void bauen() {
        bauteile = new ArrayList<>(); Netz holz = new Netz(true); int nr = 0;
        for (int s = -1; s <= 1; s += 2) {
            for (int k = 0; k < 3; k++) { double y = .118 + k * .096; holz.brett(0, y, s * .44, 1.12, .09, .028, ++nr); holz.brett(s * .546, y, 0, .028, .09, .846, ++nr); }
            for (int q = -1; q <= 1; q += 2) holz.brett(q * .505, .21, s * .4, .05, .27, .05, ++nr);
            holz.brett(s * .4, .035, 0, .1, .07, .9, ++nr);
        }
        holz.brett(0, .085, 0, 1.06, .02, .85, ++nr); MeshAsset hm = holz.fertig("fw_batterie_holz"); MaterialAsset hc = MaterialAsset.create("fw_batterie_holz_material"); hc.setMaterialType(MaterialAsset.MaterialType.Lit); hc.setSmoothness(.1f); hc.setMetallic(0); hc.setColor(.74f, .56f, .40f, 1);
        TextureAsset ht = TextureAsset.loadConstructionTexture(HOLZ), hn = TextureAsset.loadConstructionNormalMap(HOLZ); hc.setTexture(ht); hc.setNormalMap(hn); hc.setNormalMapStrength(1); hc.applyChanges(); assets.addAll(List.of(hm, hc, ht, hn)); bauteile.add(new Object[]{hm, hc});
        MaterialAsset c = MaterialAsset.create("fw_batterie_material"); c.setMaterialType(MaterialAsset.MaterialType.Lit); c.setSmoothness(.08f); c.setMetallic(0);
        try { TextureAsset x = TextureAsset.load(bild()); c.setTexture(x); c.setColor(1, 1, 1, 1); assets.add(x); }
        catch (Exception ex) { c.setColor(.3f, .2f, .12f, 1); System.out.println("[Feuerwerk] Textur der Batterie fehlt: " + ex); }
        c.applyChanges(); assets.add(c);
        for (int en = 0; en < 2; en++) { MeshAsset m = inhalt(en).fertig("fw_batterie_" + en); assets.add(m); bauteile.add(new Object[]{m, c}); }
        // Durchsichtiger Pfeil in Abschussrichtung (vorne = +Z), schraeg nach oben wie die Raketen
        Netz pf = new Netz(false); double[] hoch = {0, Math.cos(.45), -Math.sin(.45)}; double[][] e = {{-.17, .7}, {.17, .7}, {.17, 1.75}, {-.17, 1.75}, {-.5, 1.75}, {.5, 1.75}, {0, 2.6}}; double[][] q = new double[e.length][];
        for (int i = 0; i < e.length; i++) q[i] = new double[]{e[i][0], .75 + (e[i][1] - .7) * Math.sin(.45), .7 + (e[i][1] - .7) * Math.cos(.45)}; double[] egal = {0, 0, 100, 100}; pf.viereck(q[0], q[1], q[2], q[3], egal, false, hoch); pf.viereck(q[4], q[5], q[6], q[6], egal, false, hoch);
        MeshAsset pm = pf.fertig("fw_batterie_pfeil"); MaterialAsset pc = MaterialAsset.create("fw_batterie_pfeilfarbe"); pc.setMaterialType(MaterialAsset.MaterialType.Unlit); pc.setFlags(MaterialAsset.Flags.Transparent, MaterialAsset.Flags.DoubleSided); pc.setColor(1, .72f, .2f, .22f); pc.applyChanges(); assets.add(pm); assets.add(pc); pfeil = new Object[]{pm, pc};
    }
    /** Holztextur aus dem Spiel (Bautextur 109, helles verwittertes Holz), braun getoent. */
    private static final int HOLZ = 109;
    /** Rohre, Raketen, Naegel, Holzwolle und Schilder; en = 1 nimmt die englischen Etiketten. */
    private Netz inhalt(int en) {
        Netz n = new Netz(false); double[] rand = {1812, 1700, 100, 100}, russ = {1930, 1550, 100, 340}, wolle = {1530, 1280, 510, 256}, schild = {en * 900, 1536, 900, 384};
        for (int s = -1; s <= 1; s += 2) {
            double z = s * .458; n.viereck(new double[]{s * .27, .1, z}, new double[]{-s * .27, .1, z}, new double[]{-s * .27, .33, z}, new double[]{s * .27, .33, z}, schild, false, new double[]{0, 0, s});
            for (int k = 0; k < 3; k++) for (int h = -1; h <= 1; h += 2) for (int q = -1; q <= 1; q += 2) { double y = .118 + k * .096 + h * .024; nagel(n, q * .505, y, s * .454, 0, s, russ); nagel(n, s * .56, y, q * .4, s, 0, russ); }
        }
        n.viereck(new double[]{-.53, .285, -.425}, new double[]{.53, .285, -.425}, new double[]{.53, .285, .425}, new double[]{-.53, .285, .425}, wolle, false, new double[]{0, 1, 0});
        for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) {
            double x = (i - 1) * .3, z = (k - 1) * .26, w = (i - 1) * .16, dr = Math.PI + (i * 7 + k * 5) % 5 * .16 - .32; int f = (i + k) % 3;
            n.drehen(x, .27, z, w, dr, new double[][]{{.11, 0}, {.11, .5}}, new double[]{f * 680, en * 640, 680, 640}); n.drehen(x, .27, z, w, dr, new double[][]{{.11, .5}, {.092, .5}}, rand); n.drehen(x, .27, z, w, dr, new double[][]{{.092, .5}, {.092, .4}}, russ); n.drehen(x, .27, z, w, dr, new double[][]{{.092, .4}, {0, .4}}, russ);
            double h = (i * 5 + k * 3) % 4 * .012; n.drehen(x, .27, z, w, dr, new double[][]{{.048, .38}, {.048, .66 + h}}, new double[]{f * 340, 1280, 340, 256}); n.drehen(x, .27, z, w, dr, new double[][]{{.048, .655 + h}, {.066, .65 + h}}, russ); n.drehen(x, .27, z, w, dr, new double[][]{{.066, .65 + h}, {0, .82 + h}}, new double[]{1020 + f * 170, 1280, 170, 256});
        }
        return n;
    }
    /** Nagelkopf: kleine Eisenplatte, 4 mm vor dem Brett, nach aussen (nx, nz). */
    private static void nagel(Netz n, double x, double y, double z, double nx, double nz, double[] feld) {
        double r = .008, a = nz * r, b = -nx * r; double[] m = {x + nx * .004, y, z + nz * .004};
        n.viereck(new double[]{m[0] + a, y - r, m[2] + b}, new double[]{m[0] - a, y - r, m[2] - b}, new double[]{m[0] - a, y + r, m[2] - b}, new double[]{m[0] + a, y + r, m[2] + b}, feld, false, new double[]{nx, 0, nz});
    }
}
