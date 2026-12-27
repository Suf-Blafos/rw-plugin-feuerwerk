package feuerwerk;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Globale Einstellungen (einstellungen.properties im Plugin-Ordner). */
final class Einstellungen {
    private final Path datei;
    float feinkraft = 100, koernung = .6f, partikelkraft = 1000, lichtkraft = 40000, lautstaerke = 1, sichtweite = 600, tonabstand = 45, abklingzeit = 1.5f, hoehe = 1;
    int maxObjekte = 60, schweif = 2;
    boolean partikel = true, raketenBunt = false, debug = false;
    /** Wolken der Schrift gluehen weich auf und ab, statt lange zu stehen oder als Ganzes zu sinken. */
    boolean glimmen = true, vorrat = true;
    /** Wer Batterien aufstellen, Shows auswaehlen und Befehle benutzen darf: alle oder nur die freigegebenen Spieler (Kennung, Name). Admins immer. */
    boolean stellenAlle = true; final Map<String, String> erlaubt = new LinkedHashMap<>(); int proSpieler = 3;
    /** An fremden Batterien die dort festgelegte Show abspielen. */
    boolean fremdeAbspielen = true;

    Einstellungen(Path ordner) { datei = ordner.resolve("einstellungen.properties"); laden(); }

    private void laden() {
        Properties p = lesen(datei);
        feinkraft = zahl(p, "feinkraft", feinkraft, 1, 5000); koernung = zahl(p, "koernung", koernung, .2f, 5);
        partikelkraft = zahl(p, "partikelkraft", partikelkraft, 0, 100000);
        lichtkraft = zahl(p, "lichtkraft", lichtkraft, 0, 1000000); lautstaerke = zahl(p, "lautstaerke", lautstaerke, 0, 2);
        sichtweite = zahl(p, "sichtweite", sichtweite, 50, 3000); tonabstand = zahl(p, "tonabstand", tonabstand, 3, 500);
        hoehe = zahl(p, "hoehe", hoehe, .5f, 3); abklingzeit = zahl(p, "abklingzeit", abklingzeit, 0, 600); maxObjekte = (int) zahl(p, "maxObjekte", maxObjekte, 5, 300);
        schweif = (int) zahl(p, "schweif", schweif, 1, 5);
        partikel = ja(p, "partikel", partikel); String alt = p.getProperty("bedienung", ja(p, "nurAdmins", false) ? "admins" : "alle").trim();   // bis 2.8 eine Stufe statt zwei Schalter
        stellenAlle = ja(p, "stellenAlle", alt.equals("alle") || alt.equals("besitzer")); fremdeAbspielen = ja(p, "fremdeAbspielen", alt.equals("alle") || alt.equals("abspielen")); proSpieler = (int) zahl(p, "proSpieler", proSpieler, 1, 20);
        for (int i = 0; i < 1000 && p.getProperty("erlaubt." + i + ".uid") instanceof String u; i++) if (!u.isBlank()) erlaubt.put(u.trim(), p.getProperty("erlaubt." + i + ".name", "?"));
        vorrat = ja(p, "vorrat", vorrat); raketenBunt = ja(p, "raketenBunt", raketenBunt); debug = ja(p, "debug", debug); glimmen = ja(p, "glimmen", glimmen);
        String stand = p.getProperty("stand", "1");
        if (stand.compareTo("5") < 0) schweif = 2;   // im Spiel verglichen: Nr. 2 zeigt nach unten
        if (stand.compareTo("4") < 0) { feinkraft = 100; koernung = .6f; }   // 1.0-h: neue Bedeutung, Koernung nach Labor
        if (stand.compareTo("3") < 0) {   // Vor 1.0-c: hoehe hatte einen anderen Bezug, partikelkraft wurde faelschlich von der kleinen Spielrakete uebernommen
            hoehe = 1; if (partikelkraft == 10000 || partikelkraft == 2000) partikelkraft = 1000;
        }
        FeuerwerkPlugin.debug = debug;
        speichern();
    }
    void speichern() {
        Properties p = new Properties();
        p.setProperty("stand", "5"); p.setProperty("feinkraft", "" + feinkraft); p.setProperty("koernung", "" + koernung); p.setProperty("partikelkraft", "" + partikelkraft); p.setProperty("lichtkraft", "" + lichtkraft);
        p.setProperty("lautstaerke", "" + lautstaerke); p.setProperty("sichtweite", "" + sichtweite); p.setProperty("tonabstand", "" + tonabstand);
        p.setProperty("hoehe", "" + hoehe); p.setProperty("abklingzeit", "" + abklingzeit); p.setProperty("maxObjekte", "" + maxObjekte); p.setProperty("partikel", "" + partikel);
        p.setProperty("stellenAlle", "" + stellenAlle); p.setProperty("fremdeAbspielen", "" + fremdeAbspielen); p.setProperty("proSpieler", "" + proSpieler); int nr = 0; for (Map.Entry<String, String> e : erlaubt.entrySet()) { p.setProperty("erlaubt." + nr + ".uid", e.getKey()); p.setProperty("erlaubt." + nr++ + ".name", e.getValue()); } p.setProperty("vorrat", "" + vorrat); p.setProperty("raketenBunt", "" + raketenBunt); p.setProperty("debug", "" + debug); p.setProperty("schweif", "" + schweif); p.setProperty("glimmen", "" + glimmen);
        schreiben(datei, p, "Feuerwerk-Einstellungen, Erklaerung in der ANLEITUNG.txt");
    }

    static float zahl(Properties p, String k, float std, float min, float max) {
        try { float f = Float.parseFloat(p.getProperty(k, "" + std).trim().replace(',', '.')); return Float.isNaN(f) ? std : Math.max(min, Math.min(max, f)); }
        catch (NumberFormatException e) { return std; }
    }
    static boolean ja(Properties p, String k, boolean std) { return Boolean.parseBoolean(p.getProperty(k, "" + std).trim()); }
    static Properties lesen(Path f) {
        Properties p = new Properties();
        if (Files.exists(f)) try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) { p.load(r); }
        catch (IOException | IllegalArgumentException e) { FeuerwerkPlugin.log("Datei nicht lesbar: " + f.getFileName() + " (" + e.getMessage() + ")"); }
        return p;
    }
    static void schreiben(Path f, Properties p, String kopf) {
        try {
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) { p.store(w, kopf); }
        } catch (IOException e) { FeuerwerkPlugin.log("Speichern fehlgeschlagen: " + f.getFileName() + " (" + e.getMessage() + ")"); }
    }
}
