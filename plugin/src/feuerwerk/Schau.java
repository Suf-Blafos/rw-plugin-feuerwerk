package feuerwerk;

import feuerwerk.Effekte.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** Eine Show: Folge von Schritten mit Wartezeit. Eine Zeile je Schritt in shows/NAME.show. */
final class Schau {
    static final class Schritt implements Cloneable {
        float warte = 2, seite = 0; boolean text, rakete = true; String wert = ""; Stil stil = new Stil();
        Schritt kopie() { try { Schritt s = (Schritt) clone(); s.stil = stil.kopie(); return s; } catch (CloneNotSupportedException e) { throw new AssertionError(e); } }
        String anzeige(boolean en) {
            if (text) return "\u201e" + wert.replace("\n", " / ").replace("|", " / ") + "\u201c";
            return Sprache.t(en, Effekte.name(wert));
        }
    }
    String name; final List<Schritt> schritte = new ArrayList<>();
    Schau(String n) { name = n; }
    /** Kommt {name} vor? Dann wird vor dem Start gefragt, wer gemeint ist. */
    boolean brauchtName() { for (Schritt x : schritte) if (x.text && x.wert.contains("{name}")) return true; return false; }
    Schau kopie() { Schau s = new Schau(name); for (Schritt x : schritte) s.schritte.add(x.kopie()); return s; }
    float laenge() { float s = 0; for (Schritt x : schritte) s += x.warte + (x.text ? Effekte.laenger(x.wert, x.stil) : 0); return s; }

    // ---------------------------------------------------------------- Abspielen
    /** spieler ersetzt {name}, starter ersetzt {spieler} (wer die Show gestartet hat, leer beim Zeitplan). */
    void abspielen(Effekte e, Himmel h, Ort ort, String spieler, String starter) {
        double t = 0;
        for (Schritt s : schritte) {
            t += s.warte; Schritt k = s.kopie(); if (k.text) k.stil.frei = Math.min(k.stil.frei, frei(s));
            h.spaeter(t, () -> { if (k.text) e.text(ort, Effekte.platzhalter(k.wert.replace("{spieler}", starter), spieler), k.stil, k.seite, k.rakete); else e.effekt(ort, k.wert, k.stil, k.seite, k.rakete); }); if (k.text) t += Effekte.laenger(k.wert, k.stil);
        }
    }

    /** Sekunden bis zur naechsten Schrift an ungefaehr derselben Stelle. */
    private float frei(Schritt s) {
        float f = 0; boolean da = false; for (Schritt x : schritte) { if (da) { f += x.warte; if (x.text && Math.abs(x.seite - s.seite) < 90) return f; } if (x == s) da = true; } return 999;
    }
    // ---------------------------------------------------------------- Datei
    static String sicher(String n) { String s = n.replaceAll("[^\\p{L}\\p{N} _-]", "").trim(); return s.length() > 40 ? s.substring(0, 40).trim() : s; }
    void speichern(Path ordner, String besitzer) throws IOException {
        List<String> z = new ArrayList<>(); z.add("# besitzer=" + besitzer);
        z.add("# warte;art;wert;seite;rakete;farbeA;farbeB;farbmodus;auftritt;ende;groesse;dauer");
        z.addAll(zeilen()); Files.createDirectories(ordner); Files.write(ordner.resolve(name + ".show"), z, StandardCharsets.UTF_8);
    }
    /** Alle Schritte als Text, um Aenderungen seit dem Speichern zu erkennen. */
    String abdruck() { return String.join("\n", zeilen()); }
    private List<String> zeilen() {
        List<String> z = new ArrayList<>();
        for (Schritt s : schritte) z.add(String.join(";", "" + s.warte, s.text ? "text" : "effekt", s.wert.replace(";", ",").replace("\r", "").replace("\n", "|"), "" + s.seite, "" + s.rakete,
            farbe(s.stil.a), farbe(s.stil.b), s.stil.modus.name(), s.stil.auftritt.name(), s.stil.ende.name(), "" + s.stil.groesse, "" + s.stil.dauer));
        return z;
    }
    /** Kennung dessen, der die Show gespeichert hat; leer bei aelteren Dateien. */
    static String besitzer(Path f) { try (Stream<String> l = Files.lines(f, StandardCharsets.UTF_8)) { return l.filter(z -> z.startsWith("# besitzer=")).map(z -> z.substring(11).trim()).findFirst().orElse(""); } catch (IOException | java.io.UncheckedIOException e) { return ""; } }
    static Schau laden(Path f) throws IOException {
        String n = f.getFileName().toString(); Schau s = new Schau(n.substring(0, n.length() - 5)); int nr = 0;
        for (String z : Files.readAllLines(f, StandardCharsets.UTF_8)) {
            nr++; if (z.isBlank() || z.startsWith("#")) continue;
            try {
                String[] t = z.split(";", -1); Schritt x = new Schritt();
                x.warte = Math.max(0, Math.min(600, Float.parseFloat(t[0].trim()))); x.text = t[1].trim().equalsIgnoreCase("text"); x.wert = t[2].trim();
                if (!x.text && Effekte.suche(x.wert) == null) throw new IllegalArgumentException("unbekannter Effekt " + x.wert);
                if (!x.text) x.wert = Effekte.suche(x.wert).id();
                if (t.length > 3) x.seite = Math.max(-200, Math.min(200, Float.parseFloat(t[3].trim())));
                if (t.length > 4) x.rakete = Boolean.parseBoolean(t[4].trim());
                if (t.length > 6) { x.stil.a = farbe(t[5]); x.stil.b = farbe(t[6]); }
                if (t.length > 9) { x.stil.modus = Farbmodus.valueOf(t[7].trim()); x.stil.auftritt = Auftritt.valueOf(t[8].trim()); x.stil.ende = Himmel.Ende.valueOf(t[9].trim()); }
                if (t.length > 11) { x.stil.groesse = Math.max(0, Math.min(3, Integer.parseInt(t[10].trim()))); x.stil.dauer = Math.max(.3f, Math.min(30, Float.parseFloat(t[11].trim()))); }
                s.schritte.add(x);
            } catch (RuntimeException e) { FeuerwerkPlugin.log("Show " + s.name + ", Zeile " + nr + " uebersprungen: " + e.getMessage()); }
        }
        return s;
    }
    static String farbe(int f) { return f < 0 ? "zufall" : String.format("%06X", f); }
    static int farbe(String s) { s = s.trim().replace("#", ""); return s.equalsIgnoreCase("zufall") ? -1 : Integer.parseInt(s, 16) & 0xFFFFFF; }
    static List<String> namen(Path ordner) {
        if (!Files.isDirectory(ordner)) return List.of();
        try (Stream<Path> f = Files.list(ordner)) {
            return f.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".show")).map(n -> n.substring(0, n.length() - 5)).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        } catch (IOException e) { return List.of(); }
    }

    // ---------------------------------------------------------------- Eingebaute Shows
    static final List<String> FERTIGE = List.of("Willkommen", "Silvester", "Romantik", "Geburtstag", "Kunterbunt", "Weihnachten");
    /** Abstand der Countdown-Zahlen in Sekunden. */
    private static final double TAKT = 1.6;
    /** Sekunden vom Start bis zur Null eines Countdowns (die Rakete danach braucht 2,1 s nach oben), ohne Countdown 0. Eine geplante Show startet so viel frueher. */
    double vorlauf() {
        int k = -1; for (int i = 0; i < schritte.size(); i++) { Schritt s = schritte.get(i); if (s.text && s.stil.dauer < .5f && s.wert.trim().matches("\\d{1,2}")) k = i; }
        if (k < 0 || k + 1 >= schritte.size()) return 0; double t = 0; for (int i = 0; i <= k + 1; i++) t += schritte.get(i).warte; return t + (schritte.get(k + 1).rakete ? 2.1 : 0);
    }

    private Schritt e(double warte, String id, int a, int b, int groesse, double seite) {
        Schritt s = new Schritt(); s.warte = (float) warte; s.wert = id; s.stil.a = a; s.stil.b = b; s.stil.groesse = groesse; s.seite = (float) seite; schritte.add(s); return s;
    }
    private Schritt t(double warte, String text, Farbmodus m, int a, int b, int groesse, double dauer) {
        Schritt s = new Schritt(); s.warte = (float) warte; s.text = true; s.wert = text; s.stil.auftritt = Auftritt.KNALL; s.stil.a = a; s.stil.b = b; s.stil.modus = m; s.stil.groesse = groesse; s.stil.dauer = (float) dauer; schritte.add(s); return s;
    }
    /** Stellt die bekannten Schriftzuege um, auch in Kopien der fertigen Shows. */
    Schau sprache(boolean en) { 
        boolean gruss = false; for (Schritt x : schritte) if (x.text) { x.wert = Sprache.himmel(en, x.wert); gruss |= x.wert.equals("WILLKOMMEN") || x.wert.equals("WELCOME"); }
        if (gruss) for (Schritt x : schritte) if (!x.text && x.wert.equals("regenbogen")) x.stil.groesse = en ? 0 : 1;   // WELCOME ist kuerzer, der Vorhang rueckt nach
        return this;
    }
    /** Eingebaute Show; Name und Schriftzuege in der gewuenschten Sprache. */
    static Schau fertige(String name, boolean en) {
        Schau s = fertige(name); if (s == null) for (String n : FERTIGE) if (Sprache.t(true, n).replace(" ", "").equalsIgnoreCase(name.replace(" ", ""))) s = fertige(n);
        if (s != null) s.sprache(en);
        if (s != null) for (String n : FERTIGE) if (n.equalsIgnoreCase(s.name)) s.name = n; return s;
    }
    private static Schau fertige(String name) {
        int gold = 0xFFC830, rot = 0xFF3030, weiss = 0xFFFFFF, gruen = 0x50FF50, blau = 0x40A0FF, rosa = 0xFF50C0, lila = 0xB050FF, z = -1;
        Schau s = new Schau(name);
        switch (name.toLowerCase(Locale.ROOT)) {
            case "silvester" -> {
                for (int i = 10; i >= 1; i--) {   // Abstand so, dass der Knall der einen Zahl verloschen ist, bevor die naechste kommt
                    Schritt x = s.t(i == 10 ? .9 : TAKT, "" + i, Farbmodus.EINFARBIG, i > 3 ? gold : rot, weiss, 3, .1); x.stil.ende = Himmel.Ende.VERGLUEHEN;
                }
                Schritt n = s.t(TAKT, "FROHES NEUES|JAHR!", Farbmodus.LAUFLICHT, gold, rot, 2, 8);
                // Solange eine Schrift steht, bleibt die Mitte frei: Begleiter nur weit links und rechts
                s.e(1.9, "bombe", gold, rot, 1, -165); s.e(.3, "bombe", blau, weiss, 1, 165); s.e(3.2, "weide", gold, weiss, 2, -175); s.e(.5, "weide", gold, weiss, 2, 175);
                Schritt j = s.t(5.6, "{jahr}", Farbmodus.VERLAUF, gold, rosa, 3, 6); j.stil.auftritt = Auftritt.SALVE;
                s.e(2.5, "chrysantheme", rot, gold, 1, -160); s.e(.8, "chrysantheme", gruen, weiss, 1, 160); s.e(5, "faecher", gold, rot, 1, 0); s.e(2.2, "schneeflocke", blau, weiss, 2, 0); s.e(2, "kaskade", rosa, lila, 2, -50);
                s.e(.7, "kaskade", blau, gruen, 2, 50); s.e(2, "roemisch", rot, gold, 1, 0); s.e(3, "saturn", gold, blau, 2, -40); s.e(1.2, "palme", gruen, gold, 2, 45); s.e(4, "finale", gold, z, 1, 0).stil.b = rot;
                // Ausklang nach dem Finale: Goldvorhang, zwei Trauerweiden als Rahmen, zum Schluss ein letzter grosser Schlag
                s.e(23, "vorhang", gold, weiss, 2, 0); s.e(8, "weide", gold, weiss, 2, -75); s.e(.6, "weide", gold, weiss, 2, 75); s.e(3.2, "bombe", gold, weiss, 3, 0);
            }
            case "willkommen" -> {   // ohne Vulkan: Die Batterie darf auch oben auf einem Turm stehen
                s.e(.5, "faecher", gold, blau, 1, 0); s.e(2.4, "regenbogen", gold, rot, 1, 0);
                s.t(1.8, "WILLKOMMEN", Farbmodus.REGENBOGEN, gold, rot, 1, 11).stil.auftritt = Auftritt.SALVE;
                s.e(5, "roemisch", gold, weiss, 1, 0);
                Schritt n = s.t(9, "{spieler}", Farbmodus.VERLAUF, gold, weiss, 1, 6); n.stil.auftritt = Auftritt.SALVE; n.stil.frei = 9;   // begruesst den, der die Show gestartet hat
                // Erst wenn auch ein langer Name verglueht ist, geht es weiter, sonst ueberdecken die Weiden seine aeusseren Buchstaben
                s.e(10, "weide", gold, weiss, 1, -85); s.e(.4, "weide", gold, weiss, 1, 85);
                s.e(4, "schmetterling", blau, rosa, 2, 0); s.e(3.6, "palme", gruen, gold, 1, -45); s.e(.5, "palme", blau, gold, 1, 45); s.e(2.6, "kaskade", rosa, gold, 1, -30); s.e(.4, "kaskade", gold, blau, 1, 30); s.e(2.4, "bombe", gold, weiss, 2, 0);
            }
            case "romantik" -> {
                s.e(.5, "herz", rot, rosa, 2, 0); s.e(3, "blume", rosa, weiss, 1, -45); s.e(.8, "blume", lila, gold, 1, 45); s.e(3.5, "funkenkugel", rosa, rot, 1, -30); s.e(.6, "funkenkugel", rot, rosa, 1, 30);
                s.t(3, "ICH \u2665 DICH", Farbmodus.VERLAUF, rot, rosa, 2, 6).stil.auftritt = Auftritt.SALVE;
                s.e(10.5, "schmetterling", rosa, lila, 2, 0); s.e(3, "weide", gold, weiss, 2, -45); s.e(.7, "weide", gold, weiss, 2, 45); s.e(5, "herz", rot, weiss, 0, -55); s.e(.4, "herz", rosa, weiss, 0, 55); s.e(.4, "herz", rot, rosa, 3, 0);
            }
            case "geburtstag" -> {
                s.e(.5, "faecher", rosa, blau, 1, 0); s.t(3, "HAPPY BIRTHDAY|{name}", Farbmodus.REGENBOGEN, gold, rot, 2, 7).stil.auftritt = Auftritt.SALVE;
                s.e(11.5, "smiley", gold, rot, 2, 0); s.e(3, "kugel", blau, rosa, 1, -50); s.e(.5, "kugel", gruen, gold, 1, 50); s.e(2, "stern", gold, weiss, 2, 0); s.e(2.5, "knister", rosa, gold, 2, -30); s.e(1, "knister", blau, weiss, 2, 30); s.e(4, "bombe", gold, rosa, 2, 0);
            }
            case "weihnachten" -> {
                s.e(.5, "schneeflocke", blau, weiss, 1, -50); s.e(.8, "schneeflocke", weiss, blau, 1, 50); s.e(3, "tannenbaum", gruen, rot, 3, 0); s.t(6, "FROHE|WEIHNACHTEN", Farbmodus.WECHSEL, rot, gruen, 1, 7).stil.auftritt = Auftritt.SALVE;
                s.e(12, "stern", gold, weiss, 2, 0); s.e(2.5, "goldregen", gold, weiss, 1, -45); s.e(.6, "goldregen", gold, weiss, 1, 45); s.e(3, "vorhang", gold, weiss, 2, 0);
            }
            case "kunterbunt" -> {
                Random r = new Random(); List<Effekt> l = new ArrayList<>(Effekte.LISTE); l.removeIf(x -> x.id().equals("finale") || x.id().equals("vulkan"));   // ein Vulkan hinge in der Luft, wenn die Batterie auf einem Turm steht
                Collections.shuffle(l, r);
                for (int i = 0; i < l.size(); i++) s.e(1.2 + r.nextFloat() * 1.6, l.get(i).id(), z, z, r.nextInt(3), r.nextInt(100) - 50);
                s.e(3, "finale", gold, rot, 1, 0);
            }
            default -> { return null; }
        }
        return s;
    }
}
