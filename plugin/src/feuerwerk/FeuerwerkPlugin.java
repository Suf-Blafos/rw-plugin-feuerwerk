package feuerwerk;

import feuerwerk.Effekte.*;
import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import net.risingworld.api.Plugin;
import net.risingworld.api.Server;
import net.risingworld.api.Timer;
import net.risingworld.api.World;
import net.risingworld.api.events.*;
import net.risingworld.api.events.player.*;
import net.risingworld.api.events.player.ui.PlayerUITextFieldChangeEvent;
import net.risingworld.api.events.world.FireworkEvent;
import net.risingworld.api.objects.Player;
import net.risingworld.api.utils.*;

public final class FeuerwerkPlugin extends Plugin implements Listener {
    static final String VERSION = "1.00", TAG = "<color=#D9BF8C>[Feuerwerk]</color> ";
    static boolean debug;
    Einstellungen cfg; Himmel himmel; Effekte effekte; Path shows; private Path spieler; private Timer takt;
    private final Map<Integer, Profil> profile = new HashMap<>(); private final Map<Integer, Fenster> fenster = new HashMap<>();
    Batterien batterien;

    static void log(String s) { System.out.println("[Feuerwerk] " + s); }
    static void debug(String s) { if (debug) log(s); }

    @Override public void onEnable() {
        Path p = Paths.get(getPath()); shows = p.resolve("shows"); spieler = p.resolve("spieler");
        cfg = new Einstellungen(p); himmel = new Himmel(cfg); himmel.sparsam = p2 -> profil(p2).sparsam; himmel.pracht = p2 -> profil(p2).pracht; effekte = new Effekte(himmel); batterien = new Batterien(this, p.resolve("batterien"), World.getName());
        klassenVorladen(p); registerEventListener(this);
        takt = new Timer(.05f, .05f, -1, () -> allein(this::tick)); takt.start();
        log("Version " + VERSION + " gestartet, " + Effekte.LISTE.size() + " Effekte. Befehl: /fw");
    }
    /** Wird die Jar bei laufendem Spiel ersetzt, liessen sich fehlende Klassen nicht mehr nachladen. Darum alle sofort holen. */
    private void klassenVorladen(Path ordner) {
        int n = 0;
        try (java.nio.file.DirectoryStream<Path> d = Files.newDirectoryStream(ordner, "*.jar")) {
            for (Path j : d) try (java.util.jar.JarFile f = new java.util.jar.JarFile(j.toFile())) {
                for (java.util.jar.JarEntry e : Collections.list(f.entries())) { String k = e.getName(); if (k.startsWith("feuerwerk/") && k.endsWith(".class")) { Class.forName(k.substring(0, k.length() - 6).replace('/', '.'), true, getClass().getClassLoader()); n++; } }
            }
        } catch (IOException | ClassNotFoundException | LinkageError e) { log("Klassen vorladen: " + e); }
        debug(n + " Klassen vorgeladen");
    }
    @Override public void onDisable() {
        if (takt != null) takt.kill();
        allein(() -> {
        for (Fenster f : new ArrayList<>(fenster.values())) schliessen(f.p);
        for (Profil q : profile.values()) q.speichern();
       
        if (batterien != null) batterien.ende();
        if (himmel != null) himmel.ende();
        });
    }
    /**
     * Das Spiel ruft Zeitgeber, Klicks, Befehle und Antworten des Clients auf verschiedenen Threads auf. Damit sich nichts in die Quere kommt, laeuft hier
     * immer nur eins davon. Die Wartezeit ist begrenzt, damit das Spiel in keinem Fall haengen bleibt.
     */
    private static final java.util.concurrent.locks.ReentrantLock SPERRE = new java.util.concurrent.locks.ReentrantLock();
    static void allein(Runnable r) {
        boolean hat = false; try { hat = SPERRE.tryLock(2, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        if (!hat) log("Warten auf Sperre abgebrochen");
        try { r.run(); } catch (RuntimeException e) { log("Fehler: " + e + (e.getStackTrace().length > 0 ? " bei " + e.getStackTrace()[0] : "")); } finally { if (hat) SPERRE.unlock(); }
    }
    void tick() {
        if (Himmel.uhr.getAsLong() - sprachTakt > 3000) { sprachTakt = Himmel.uhr.getAsLong(); for (Player p : Server.getAllPlayers()) if (p.isConnected() && !fensterOffen(p)) spielsprache(p); }
        ansagen(); himmel.tick(); batterien.tick(Himmel.uhr.getAsLong());
    }
    Profil profil(Player p) { return profile.computeIfAbsent(p.getDbID(), i -> new Profil(spieler, p.getUID(), !Boolean.FALSE.equals(Sprache.englisch(p)))); }
    /** Solange der Spieler nichts gewaehlt hat, folgt das Plugin der Sprache des Spiels (kurz nach dem Beitritt ist sie manchmal noch nicht bekannt). */
    private void spielsprache(Player p) { Profil q = profil(p); if (q.gewaehlt) return; Boolean en = Sprache.englisch(p); if (en != null && en != q.en) setzeSprache(p, q, en); }
    private long sprachTakt;

    // ------------------------------------------------------------------ Aktionen
    /** Batterien aufstellen, Shows auswaehlen, Befehle benutzen: Admins immer, sonst alle oder nur freigegebene Spieler. */
    boolean darfStellen(Player p) { return p.isAdmin() || cfg.stellenAlle || cfg.erlaubt.containsKey(p.getUID()); }
    boolean darf(Player p) {
        if (darfStellen(p)) return true;
        sag(p, cfg.fremdeAbspielen ? "Auf diesem Server startest du Feuerwerk an einer Raketenbatterie: hingehen und F drücken." : "Auf diesem Server dürfen nur freigegebene Spieler Feuerwerk zünden."); return false;
    }
    private boolean bereit(Player p, Profil q) { return bereit(p, q, false); }
    private boolean bereit(Player p, Profil q, boolean fest) {
        if (!fest && !darf(p)) return false;
        long j = Himmel.uhr.getAsLong(); if (!p.isAdmin() && j - q.letzter < cfg.abklingzeit * 1000) return false;
        if (himmel.voll()) { sag(p, "Der Himmel ist gerade voll, warte einen Moment."); return false; }
        q.letzter = j; return true;
    }
    /** Aus dem Fenster einer Batterie geschossen, kommt alles aus ihren Rohren. */
    private Ort ort(Player p, Profil q) { Fenster f = fenster.get(p.getDbID()); if (f != null && f.bat != null && batterien.alle.contains(f.bat)) return f.bat.ort(); return q.ort(p.getPosition(), p.getViewDirection()); }
    void schiesseText(Player p, Profil q) {
        if (himmel.textRest() > 1.5) { sag(p, "Am Himmel steht noch eine Schrift, noch etwa {0} s. Vorher beenden: /fw stop", Math.round(himmel.textRest())); return; }
        if (!bereit(p, q)) return;
        if (!effekte.text(ort(p, q), Effekte.platzhalter(q.text, p.getName()), q.stil.kopie(), 0, true)) sag(p, "Der Text ist leer. Tippe zuerst etwas ein.");
        else q.speichern();
    }
    void schiesseEffekt(Player p, Profil q) { if (bereit(p, q)) effekte.effekt(ort(p, q), q.effekt, q.stil.kopie(), 0, true); }
    void spieleShow(Player p, Schau s) { spieleShow(p, s, null); }
    void spieleShow(Player p, Schau s, String name) {
        Profil q = profil(p); if (ansage != null) { sag(p, "In {0} Sekunden startet ein Feuerwerk für alle, bitte so lange warten.", ansageRest()); return; }
        if (s == null) { sag(p, "Diese Show gibt es nicht."); return; }
        if (s.schritte.isEmpty()) { sag(p, "Die Show hat noch keine Schritte."); return; }
        if (himmel.showRest() > 0) { sag(p, "Es läuft schon eine Show, noch etwa {0} s. Vorher beenden: /fw stop", Math.round(himmel.showRest())); return; }
        Fenster f = fenster.get(p.getDbID()); boolean fest = f != null && f.nurStart && batterien.alle.contains(f.bat) && f.bat.bedienbar(p) && s.name.equals(f.bat.show);   // genau die Show, die an der Batterie eingestellt ist
        if (!bereit(p, q, fest)) return;
        Ort o = ort(p, q); Batterien.Batterie b = f == null ? null : f.bat; schliessen(p);
        if (s.brauchtName() && name == null) {   // die Show ist meist fuer jemand anderen gedacht
            q.letzter = 0; frageName(p, b != null && !b.name.isEmpty() ? b.name : q.fuer, n -> { if (n.isEmpty()) return; q.fuer = n; if (b != null && b.darf(p)) { b.name = n; batterien.speichern(); } if (himmel.showRest() > 0) sag(p, "Es läuft schon eine Show, noch etwa {0} s. Vorher beenden: /fw stop", Math.round(himmel.showRest())); else if (bereit(p, q, fest)) los(p, s, o, n); }); return;
        }
        los(p, s, o, name == null || !s.brauchtName() ? p.getName() : name);
    }
    /** Fragt nach einem Namen; leer = abgebrochen. */
    void frageName(Player p, String vorgabe, java.util.function.Consumer<String> r) {
        boolean en = profil(p).en; p.showInputMessageBox(Sprache.t(en, "Für wen ist das Feuerwerk?"), Sprache.t(en, "Dieser Name erscheint am Himmel:"), vorgabe, a -> allein(() -> { if (p.isConnected()) r.accept(name(a)); }));
    }
    /** Nur Zeichen, die am Himmel und in der Datei gut gehen, hoechstens 20. */
    static String name(String a) { if (a == null) return ""; String n = a.replaceAll("[|;{}<>\\r\\n]", " ").replaceAll("\\s+", " ").trim(); return n.length() > 20 ? n.substring(0, 20).trim() : n; }
    private void los(Player p, Schau s, Ort o, String name) {
        weit = false; himmel.showLaeuft(s.laenge() + 9); s.abspielen(effekte, himmel, o, name, p.getName()); sag(p, !darfStellen(p) ? "Show „{0}“ läuft ({1} s)." : "Show „{0}“ läuft ({1} s). Abbruch: /fw stop", Schau.FERTIGE.contains(s.name) ? s.name : new StringBuilder(Fenster.sicher(s.name)), Math.round(s.laenge()));
    }
    Schau holeShow(String n, boolean fertig, boolean en) {
        if (fertig) return Schau.fertige(n, en);
        Path f = shows.resolve(Schau.sicher(n) + ".show"); if (!Files.exists(f)) return null;
        try { return Schau.laden(f).sprache(en); } catch (IOException e) { log("Show nicht lesbar: " + e.getMessage()); return null; }
    }
    void speichereShow(Player p, Fenster f) {
        if (!darf(p)) return;
        String n = Schau.sicher(f.showName);
        if (n.isEmpty()) { f.melde("Bitte zuerst einen Namen eingeben."); return; }
        for (String s : Schau.FERTIGE) if (s.equalsIgnoreCase(n)) { f.melde("Dieser Name gehört einer fertigen Show, bitte einen anderen wählen."); return; }
        Path d = shows.resolve(n + ".show"); String besitzer = Files.exists(d) ? Schau.besitzer(d) : p.getUID(); if (Files.exists(d) && !darfShow(p, n)) { f.melde("Diese Show gehört jemand anderem, bitte einen anderen Namen wählen."); return; }
        f.pr.schau.name = n;
        try { f.pr.schau.speichern(shows, besitzer.isEmpty() ? p.getUID() : besitzer); f.pr.gesichert = f.pr.schau.abdruck(); f.showName = n; f.zeige(3); f.melde(f.pr.schau.schritte.isEmpty() ? "Gespeichert, aber noch leer. Füge jetzt Schritte hinzu und speichere danach nochmal." : "Show gespeichert. Du kannst sie jetzt an der Batterie auswählen."); } catch (IOException e) { f.melde("Speichern fehlgeschlagen."); log("Show speichern: " + e); }
    }
    /** Eigene Shows aendert und loescht, wer sie gespeichert hat, dazu die Admins. */
    boolean darfShow(Player p, String n) { return p.isAdmin() || Schau.besitzer(shows.resolve(Schau.sicher(n) + ".show")).equals(p.getUID()); }
    void loescheShow(Player p, Fenster f, String n) {
        if (!darfShow(p, n)) { f.melde("Das darf nur, wer die Show gespeichert hat, oder ein Admin."); return; }
        try {
            boolean weg = Files.deleteIfExists(shows.resolve(Schau.sicher(n) + ".show")); int b = batterien.ohneShow(n); f.zeige(3);
            f.melde(!weg ? "Diese Show gibt es nicht." : b == 0 ? "Show gelöscht." : "Show gelöscht. Batterien, die sie benutzt haben, stehen jetzt auf Kunterbunt ohne Zeitplan.");
        } catch (IOException e) { f.melde("Löschen fehlgeschlagen."); log("Show loeschen: " + e); }
    }
    // ------------------------------------------------------------------ Serverweit
    /** Vorlauf in Sekunden, in denen alle 10 Sekunden eine Ansage kommt. */
    static final int VORLAUF = 60;
    private static final class Ansage { final java.util.function.Function<Boolean, Schau> show; final String titel, name; final long start; int naechste = VORLAUF; Ansage(java.util.function.Function<Boolean, Schau> s, String titel, String name, long start) { show = s; this.titel = titel; this.name = name; this.start = start; } }
    private Ansage ansage; private boolean weit;
    /** Laeuft eine serverweite Show oder ist eine angesagt? */
    boolean serverweit() { return ansage != null || weit && himmel.showRest() > 0; }
    /** Sekunden bis zu einer angesagten Show, sonst 0. */
    long ansageRest() { return ansage == null ? 0 : Math.max(1, (ansage.start - Himmel.uhr.getAsLong() + 999) / 1000); }
    /** Sagt eine Show fuer alle Spieler an; jeder sieht sie nach dem Vorlauf vor sich am Himmel. show liefert sie in der gewuenschten Sprache. */
    boolean fuerAlle(java.util.function.Function<Boolean, Schau> show, String name) {
        Schau s = show.apply(false); if (ansage != null || s == null || s.schritte.isEmpty()) return false;
        ansage = new Ansage(show, s.name, name == null ? "" : name, Himmel.uhr.getAsLong() + VORLAUF * 1000L); log("Serverweite Show angesagt: " + s.name); return true;
    }
    /** Ein Admin startet serverweit. */
    void fuerAlle(Player p, java.util.function.Function<Boolean, Schau> show, String name) {
        if (!p.isAdmin()) { sag(p, "Das können nur Admins."); return; }
        Schau s = show.apply(false); if (s == null) { sag(p, "Diese Show gibt es nicht."); return; } if (s.schritte.isEmpty()) { sag(p, "Die Show hat noch keine Schritte."); return; }
        if (serverweit()) { sag(p, ansage != null ? "Es ist schon ein Feuerwerk für alle angesagt." : "Es läuft schon ein Feuerwerk für alle. Vorher beenden: /fw stop"); return; }
        schliessen(p); if (s.brauchtName() && name == null) { frageName(p, profil(p).fuer, n -> { if (n.isEmpty()) return; profil(p).fuer = n; fuerAlle(p, show, n); }); return; }
        fuerAlle(show, name);
    }
    private static Object titel(String s) { return Schau.FERTIGE.contains(s) ? s : new StringBuilder(Fenster.sicher(s)); }
    private void allen(String s, Object... a) { for (Player p : Server.getAllPlayers()) if (p.isConnected() && p.isSpawned()) sag(p, s, a); }
    private void ansagen() {
        Ansage a = ansage; if (a == null) return; long rest = a.start - Himmel.uhr.getAsLong();
        if (rest > 0) {
            if (a.naechste <= 0 || rest > a.naechste * 1000L) return; int n = a.naechste; while (n > 10 && rest <= (n - 10) * 1000L) n -= 10; a.naechste = n - 10;
            if (n == VORLAUF) allen("Feuerwerk für alle in {0} Sekunden: „{1}“. Geh nach draußen und schau in den Himmel!", n, titel(a.titel)); else allen("Noch {0} Sekunden bis zum Feuerwerk.", n); return;
        }
        ansage = null; himmel.allesWeg(); int i = 0; double lang = 0; boolean gleich = a.show.apply(false) instanceof Schau x && x.vorlauf() > 0;   // Countdown: die Null soll fuer alle gleichzeitig kommen
        for (Player p : Server.getAllPlayers()) {
            if (!p.isConnected() || !p.isSpawned()) continue; Schau s = a.show.apply(profil(p).en); if (s == null) continue;
            double d = gleich ? 0 : Math.min(3, i++ * .15); lang = Math.max(lang, s.laenge() + d); Vector3f b = p.getViewDirection(); float l = (float) Math.hypot(b.x, b.z);
            // jeder sieht sie dort, wo er gerade hinschaut, unabhaengig von einem festgelegten Abschusspunkt
            himmel.nurFuer(p, () -> himmel.spaeter(d, () -> { if (p.isConnected()) s.abspielen(effekte, himmel, new Ort(p.getPosition(), l < .05f ? 0 : b.x / l, l < .05f ? 1 : b.z / l, false, p.getPosition()), a.name, p.getName()); }));
        }
        weit = true; himmel.showLaeuft(lang + 9); allen("Das Feuerwerk beginnt!"); log("Serverweite Show gestartet: " + a.titel);
    }
    /** Shows laufen fuer alle; stoppen darf deshalb jeder, der auch zuenden darf. Serverweite nur ein Admin. */
    void stopp(Player p) { if (serverweit() && !p.isAdmin()) { sag(p, "Ein Feuerwerk für alle kann nur ein Admin beenden."); return; } if (ansage != null) { ansage = null; allen("Das Feuerwerk für alle wurde abgesagt."); return; } if (darf(p)) { himmel.allesWeg(); sag(p, "Alles gestoppt."); } }
    void setzePunkt(Player p, Profil q, boolean an) {
        if (an) {
            Vector3f v = p.getPosition(), b = p.getViewDirection(); float l = Math.max(.05f, (float) Math.hypot(b.x, b.z)); q.punkt = new float[]{v.x, v.y, v.z, b.x / l, b.z / l};
        } else q.punkt = null;
        q.speichern(); sag(p, an ? "Abschusspunkt gesetzt. Geh ein Stück zurück (60 m oder mehr) und schau zu." : "Feuerwerk startet jetzt wieder vor dir.");
    }
    void test(Player p, Profil q) {
        if (himmel.showRest() > 0) { sag(p, "Es läuft schon eine Show, noch etwa {0} s. Vorher beenden: /fw stop", Math.round(himmel.showRest())); return; }
        if (!bereit(p, q)) return;
        Ort o = ort(p, q); schliessen(p); himmel.showLaeuft(80);   // erst den Ort holen: Mit dem Fenster geht auch die Batterie verloren
        Stil s = new Stil(); s.a = 0xFF3030; s.b = 0x40A0FF; double t = .5; Stil n = s.kopie(); n.modus = Farbmodus.REGENBOGEN; n.auftritt = Auftritt.KNALL; Stil m = n.kopie(); m.auftritt = Auftritt.SALVE; m.dauer = 7;
        String[][] r = {{"herz", "Herz"}, {"stern", "Stern"}, {"vulkan", "Vulkan (bitte geradeaus schauen, er steht am Boden)"}, {"vorhang", "Lichtervorhang (wieder nach oben schauen)"}}; int z = r.length + 2;
        for (int i = 0; i < r.length; i++) { String[] x = r[i]; int k = i + 1; himmel.spaeter(t, () -> { sagen("Test {0}/{1}: {2}", k, z, x[1]); Stil e = s.kopie(); if (k == 1) e.b = 0xFF70B0; effekte.effekt(o, x[0], e, 0, true); }); t += 12; }
        himmel.spaeter(t, () -> { sagen("Test {0}/{1}: {2}", 5, z, "Schrift mit Explosion"); effekte.text(o, "TEST 123", n, 0, true); }); t += 13;
        himmel.spaeter(t, () -> { sagen("Test {0}/{1}: {2}", 6, z, "Schrift im Fächer vom Boden"); effekte.text(o, Sprache.t(q.en, "HALLO"), m, 0, true); });
        sagen("Testreihe läuft, etwa 75 Sekunden.");
    }
    /** Meldung an alle: Wer mitschaut, soll die Nummern auch sehen. */
    private void sagen(String s, Object... a) { for (Player p : Server.getAllPlayers()) if (p.isConnected()) sag(p, s, a); log(Sprache.t(false, s, a)); }
    /** Chat-Meldung in der Sprache des Spielers. */
    void sag(Player p, String s, Object... a) { boolean en = profil(p).en; p.sendTextMessage((en ? TAG.replace("Feuerwerk", "Fireworks") : TAG) + Sprache.t(en, s, a)); }
    /** Sprache umstellen: Menue, Meldungen, Kistenetikett und Texte der fertigen Shows. */
    void sprache(Player p, boolean en) {
        Profil q = profil(p); Boolean spiel = Sprache.englisch(p); q.gewaehlt = spiel == null || spiel != en; setzeSprache(p, q, en); sag(p, "Sprache: Deutsch");
        Fenster f = fenster.get(p.getDbID()); if (f != null) neuOeffnen(f);
    }
    /** Vom Verzeichnis aus zur Batterie wechseln. */
    void wechseln(Fenster f, Batterien.Batterie b) { if (fenster.get(f.p.getDbID()) != f) return; f.weg(); fenster.put(f.p.getDbID(), new Fenster(this, f.p, f.pr, 2, b)); }
    void neuOeffnen(Fenster f) { if (fenster.get(f.p.getDbID()) != f) return; f.weg(); fenster.put(f.p.getDbID(), new Fenster(this, f.p, f.pr, f.tab(), f.bat)); }
    private void setzeSprache(Player p, Profil q, boolean en) {
        String alt = Sprache.t(q.en, "FROHES NEUES|JAHR!"), name = Sprache.t(q.en, "Meine Show"); if (q.text.equals(alt)) q.text = Sprache.t(en, "FROHES NEUES|JAHR!"); if (q.schau.name.equals(name) && q.schau.schritte.isEmpty()) q.schau.name = Sprache.t(en, "Meine Show");
        q.schau.sprache(en); q.en = en; q.speichern(); batterien.sprache(p, en);
    }
    /** Sechs Belastungen nacheinander, dazwischen Pause. Jeder liest seine eigene Bildrate ab. */
    void messen(Player p, Profil q) {
        if (!p.isAdmin()) { sag(p, "Messen können nur Admins."); return; }
        himmel.allesWeg(); Ort o = new Ort(p.getPosition(), ort(p, q).vx, ort(p, q).vz, false, p.getPosition()).abstand(80); int n = Himmel.MESSUNG.length;
        for (int i = 0; i < n; i++) { int k = i; himmel.spaeter(4 + i * 11, () -> { sagen("Messung {0}/{1}: {2}. Bitte die FPS merken.", k + 1, n, Himmel.MESSUNG[k]); himmel.new Messung(o.punkt(0, 0, k > 2 ? 90 : 75), k).an(); }); }
        himmel.spaeter(4 + n * 11, () -> sagen("Messung fertig, danke! Bitte die {0} Werte aufschreiben.", n));
        sagen("Messung startet: {0} Belastungen, je 7 Sekunden, dazwischen 4 Sekunden Pause. Bitte alle in den Himmel schauen, die FPS in der Pause ist der Normalwert.", n);
    }
    /** Fuenf stehende Raketen nebeneinander, jede mit anderer Schweifrichtung. */
    void labor(Player p, Profil q) {
        if (!p.isAdmin()) { sag(p, "Das Labor ist nur für Admins."); return; }
        himmel.allesWeg(); Ort o = new Ort(p.getPosition(), ort(p, q).vx, ort(p, q).vz, false, p.getPosition()).abstand(16);
        for (int i = 0; i < 5; i++) himmel.new Stand(o.punkt((i - 2) * 5, 0, 5), i + 1).an();
        sagen("Labor: fünf Raketen, von links nach rechts 1 bis 5. Bei welcher sprühen die Funken nach unten? Dann /fw schweif NUMMER (jetzt: {0})", cfg.schweif);
    }

    // ------------------------------------------------------------------ Fenster
    boolean fensterOffen(Player p) { return fenster.containsKey(p.getDbID()); }
    void oeffnen(Player p, int tab) { oeffnen(p, tab, null); }
    void oeffnen(Player p, int tab, Batterien.Batterie bat) {
        if (!(bat != null && bat.bedienbar(p)) && !darf(p)) return;
        Fenster a = fenster.get(p.getDbID()); if (a != null) { a.zeige(tab); return; }
        fenster.put(p.getDbID(), new Fenster(this, p, profil(p), tab, bat)); p.setMouseCursorVisible(true);
        // ESC soll nur das Fenster schliessen, nicht das Spielmenue oeffnen
        p.registerKeys(Key.Escape); p.setListenForKeyInput(true); p.disableClientsideKeys(Key.Escape);
    }
    void schliessen(Player p) {
        Fenster f = fenster.remove(p.getDbID()); if (f == null) return;
        f.pr.speichern(); f.weg(); p.setMouseCursorVisible(false); executeDelayed(1.5f, () -> allein(() -> escFrei(p)));
    }
    private void escFrei(Player p) {
        if (!p.isConnected() || fenster.containsKey(p.getDbID()) || batterien.traegt(p)) return;
        p.enableClientsideKeys(Key.Escape); p.unregisterKeys(Key.Escape);
    }
    void aktualisieren(Fenster f) { if (fenster.get(f.p.getDbID()) == f) f.neuZeichnen(); }

    // ------------------------------------------------------------------ Ereignisse
    /** Eine Batterie aufnehmen und vor sich hertragen (umzug = eine vorhandene versetzen). */
    void aufstellen(Player p, Batterien.Batterie umzug) { if (darf(p)) { schliessen(p); batterien.aufheben(p, umzug); } }
    @EventMethod public void anfassen(PlayerGameObjectInteractionEvent e) { allein(() -> { if (batterien.angefasst(e.getPlayer(), e.getGameObject())) e.setCancelled(true); }); }
    @EventMethod public void taste(PlayerKeyEvent e) { allein(() -> {
        if (batterien.taste(e.getPlayer(), e.getKey(), e.isPressed())) return;
        if (e.getKey() != Key.Escape) return;
        Player p = e.getPlayer(); if (e.isPressed()) schliessen(p); else escFrei(p);
    }); }
    @EventMethod public void tippen(PlayerUITextFieldChangeEvent e) { allein(() -> {
        Fenster f = fenster.get(e.getPlayer().getDbID()); if (f == null || e.getUITextField() == null) return;
        int id = e.getUITextField().getID(); String t = e.getNewText(); if (t == null) return;
        if (f.feld != null && f.feld.getID() == id) f.textGeaendert(t); else if (f.nameFeld != null && f.nameFeld.getID() == id) f.showName = t;
    }); }
    @EventMethod public void weg(PlayerDisconnectEvent e) { allein(() -> {
        Player p = e.getPlayer(); fenster.remove(p.getDbID()); himmel.spielerWeg(p); batterien.spielerWeg(p); Profil q = profile.remove(p.getDbID()); if (q != null) q.speichern();
    }); }
    /** Normale Feuerwerksrakete des Spiels: auf Wunsch in Zufallsfarben. */
    @EventMethod public void spielrakete(FireworkEvent e) { allein(() -> {
        if (cfg.raketenBunt && !e.isCancelled()) faerben(e, Effekte.PALETTE[himmel.zufall.nextInt(Effekte.PALETTE.length)], Effekte.PALETTE[himmel.zufall.nextInt(Effekte.PALETTE.length)]);
    }); }
    private static void faerben(FireworkEvent e, int a, int b) { Vector4f x = Himmel.vier(a), y = Himmel.vier(b); e.setStartColor(x.x, x.y, x.z, 1); e.setEndColor(y.x, y.y, y.z, 1); }

    @EventMethod public void befehl(PlayerCommandEvent e) { allein(() -> {
        String c = e.getCommand().trim(); String[] t = c.split("\\s+", 3); String b = t[0].toLowerCase(Locale.ROOT);
        if (!b.equals("/fw") && !b.equals("/feuerwerk") && !b.equals("/fireworks")) return;
        e.setCancelled(true); Player p = e.getPlayer(); Profil q = profil(p); String a = t.length > 1 ? t[1].toLowerCase(Locale.ROOT) : "", w = t.length > 2 ? t[2].trim() : "";
        switch (a) {
            case "" -> aufstellen(p, null);
            case "deutsch", "german" -> sprache(p, false);
            case "english", "englisch" -> sprache(p, true);
            case "sprache", "language" -> sprache(p, !q.en);
            case "fenster", "menü", "menue", "editor", "window", "menu" -> oeffnen(p, 0);
            case "effekte", "effects" -> oeffnen(p, 1);
            case "text" -> { if (w.isEmpty()) oeffnen(p, 0); else { q.text = w.length() > Effekte.TEXT ? w.substring(0, Effekte.TEXT) : w; schiesseText(p, q); } }
            case "effekt", "effect" -> { Effekt x = Effekte.suche(w); if (x == null) { StringBuilder l = new StringBuilder(); for (Effekt y : Effekte.LISTE) l.append(l.length() == 0 ? "" : ", ").append(y.id()); sag(p, "Effekte: {0}", "" + l); } else { q.effekt = x.id(); schiesseEffekt(p, q); } }
            case "glimmen", "glow" -> {
                if (!p.isAdmin()) { sag(p, "Das können nur Admins ändern."); break; }
                cfg.glimmen = !cfg.glimmen; cfg.speichern(); sag(p, cfg.glimmen ? "Glimmen an: Die Schrift glüht weich auf und ab." : "Glimmen aus: Schrift wie in Version 1.2.");
            }
            case "hell", "korn", "bright", "grain" -> {
                boolean hell = a.equals("hell") || a.equals("bright"); if (!p.isAdmin()) { sag(p, "Das können nur Admins ändern."); break; }
                try {
                    float f = Float.parseFloat(w.replace(',', '.')); if (!(f >= (hell ? 1 : .2f) && f <= (hell ? 5000 : 5))) throw new NumberFormatException();
                    if (hell) cfg.feinkraft = f; else cfg.koernung = f; cfg.speichern(); sag(p, hell ? "Helligkeit der Schrift jetzt {0}." : "Körnung jetzt {0}.", f);
                } catch (NumberFormatException x) { sag(p, hell ? "Helligkeit der Schrift ist {0}. Ändern mit /fw hell 100 (1 bis 5000)." : "Körnung ist {0}. Ändern mit /fw korn 0.8 (0.2 bis 5, kleiner = feiner).", hell ? cfg.feinkraft : cfg.koernung); }
            }
            case "show" -> {
                if (w.isEmpty()) { oeffnen(p, 3); break; }
                String[] g = w.split("\\s+", 2); if (g.length > 1 && g[0].toLowerCase(Locale.ROOT).matches("geburtstag|birthday") && holeShow(w, false, q.en) == null) { spieleShow(p, Schau.fertige(g[0], q.en), name(g[1])); break; }
                Schau s = Schau.fertige(w, q.en); spieleShow(p, s != null ? s : holeShow(w, false, q.en));
            }
            case "alle", "all" -> {
                if (w.isEmpty()) { sag(p, "Beispiel: /fw alle silvester"); break; } String[] g = w.split("\\s+", 2); boolean mitName = g.length > 1 && g[0].toLowerCase(Locale.ROOT).matches("geburtstag|birthday") && holeShow(w, false, q.en) == null; String n = mitName ? g[0] : w;
                fuerAlle(p, en -> Schau.fertige(n, en) instanceof Schau x ? x : holeShow(n, false, en), mitName ? name(g[1]) : null);
            }
            case "punkt", "point" -> setzePunkt(p, q, !w.equalsIgnoreCase("weg") && !w.equalsIgnoreCase("off"));
            case "stop", "stopp" -> stopp(p);
            case "test" -> test(p, q);
            case "pracht", "full" -> {
                q.pracht = !q.pracht; if (q.pracht) q.sparsam = false; q.speichern();
                sag(p, q.pracht ? "Volle Pracht an: Der Knall beleuchtet die Landschaft, große Raketen haben den Originalschweif. Braucht einen starken PC. Nur für dich." : "Volle Pracht aus.");
            }
            case "sparsam", "economy" -> {
                q.sparsam = !q.sparsam; if (q.sparsam) q.pracht = false; q.speichern();
                sag(p, q.sparsam ? "Sparmodus an: Du siehst weniger Beiwerk, das schont deine Bildrate. Nur für dich." : "Sparmodus aus: Du siehst wieder alles.");
            }
            case "vorrat", "pool" -> {
                if (!p.isAdmin()) { sag(p, "Das können nur Admins ändern."); break; }
                himmel.allesWeg(); himmel.vorratLeeren(); cfg.vorrat = !cfg.vorrat; cfg.speichern(); sag(p, cfg.vorrat ? "Vorrat an: Feuerwerke werden wiederverwendet." : "Vorrat aus: Jede Zündung ist ein neues Objekt (langsamer).");
            }
            case "messen", "measure" -> messen(p, q);
            case "labor", "lab" -> labor(p, q);
            case "schweif", "trail" -> {
                if (!p.isAdmin()) { sag(p, "Das können nur Admins ändern."); break; }
                String z = t.length > 2 ? t[2].trim() : ""; if (!z.matches("[1-5]")) { sag(p, "Beispiel: /fw schweif 1 (1 bis 5, Vergleich mit /fw labor)"); break; }
                cfg.schweif = Integer.parseInt(z); cfg.speichern(); sag(p, "Schweifrichtung {0} gespeichert.", z);
            }
            default -> sag(p, "/fw (Raketenbatterie aufstellen), /fw fenster, /fw text HALLO, /fw effekt herz, /fw show silvester, /fw punkt, /fw punkt weg, /fw hell 100, /fw stop, /fw test, /fw english");
        }
    }); }
}
