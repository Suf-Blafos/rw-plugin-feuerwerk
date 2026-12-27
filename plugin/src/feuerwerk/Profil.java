package feuerwerk;

import feuerwerk.Effekte.*;
import java.nio.file.Path;
import java.util.*;
import net.risingworld.api.utils.Vector3f;

/** Was sich das Plugin je Spieler merkt (spieler/UID.properties). */
final class Profil {
    private final Path datei; String text = "FROHES NEUES|JAHR!"; Stil stil = new Stil(); String effekt = "herz";
    /** Fester Abschusspunkt: x, y, z, Blickrichtung x, z. */
    float[] punkt; boolean seite; Schau schau = new Schau("Meine Show"); /** Stand des Editors beim letzten Speichern oder Oeffnen. */ String gesichert = "";
    /** gewaehlt: Der Spieler hat die Sprache selbst umgestellt, sonst gilt die des Spiels. */ boolean gewaehlt; boolean sparsam, pracht, en; long letzter; /** Zuletzt beschenkter Name. */ String fuer = "";

    Profil(Path ordner, String uid, boolean englisch) {
        datei = ordner.resolve(uid.replaceAll("[^A-Za-z0-9_-]", "_") + ".properties");
        Properties p = Einstellungen.lesen(datei); gewaehlt = p.containsKey("spracheGewaehlt"); en = gewaehlt ? p.getProperty("spracheGewaehlt").equals("en") : englisch; schau.name = Sprache.t(en, schau.name); text = p.getProperty("text", Sprache.t(en, text));
        try {
            stil.a = Schau.farbe(p.getProperty("farbeA", "FFC830")); stil.b = Schau.farbe(p.getProperty("farbeB", "FF3030"));
            stil.modus = Farbmodus.valueOf(p.getProperty("farbmodus", "VERLAUF")); stil.auftritt = Auftritt.valueOf(p.getProperty("auftritt", "SALVE")); stil.ende = Himmel.Ende.valueOf(p.getProperty("ende", "FUNKELN"));
            String q = p.getProperty("punkt", ""); if (!q.isBlank()) { String[] t = q.split(" "); float[] f = new float[5]; for (int i = 0; i < 5; i++) f[i] = Float.parseFloat(t[i]); punkt = f; }
        } catch (RuntimeException e) { stil = new Stil(); FeuerwerkPlugin.log("Profil teilweise unlesbar: " + e.getMessage()); }
        stil.groesse = (int) Einstellungen.zahl(p, "groesse", 1, 0, 3); stil.dauer = Einstellungen.zahl(p, "dauer", 6, 1, 15);
        pracht = p.getProperty("pracht", "false").equals("true"); sparsam = p.getProperty("sparsam", "false").equals("true");
        if (stil.a < 0) stil.a = 0xFFC830;
        if (stil.b < 0) stil.b = 0xFF3030;
    }
    void speichern() {
        Properties p = new Properties(); p.setProperty("text", text); if (gewaehlt) p.setProperty("spracheGewaehlt", en ? "en" : "de"); p.setProperty("sparsam", "" + sparsam); p.setProperty("pracht", "" + pracht); p.setProperty("farbeA", Schau.farbe(stil.a)); p.setProperty("farbeB", Schau.farbe(stil.b));
        p.setProperty("farbmodus", stil.modus.name()); p.setProperty("auftritt", stil.auftritt.name()); p.setProperty("ende", stil.ende.name()); p.setProperty("groesse", "" + stil.groesse); p.setProperty("dauer", "" + stil.dauer);
        if (punkt != null) { StringBuilder b = new StringBuilder(); for (float f : punkt) b.append(f).append(' '); p.setProperty("punkt", b.toString().trim()); }
        Einstellungen.schreiben(datei, p, "Feuerwerk: Spielerdaten");
    }
    Ort ort(Vector3f pos, Vector3f blick) {
        if (punkt != null) return new Ort(new Vector3f(punkt[0], punkt[1], punkt[2]), punkt[3], punkt[4], true, pos);
        float l = (float) Math.hypot(blick.x, blick.z), x = l < .05f ? 0 : blick.x / l, z = l < .05f ? 1 : blick.z / l;
        return new Ort(pos, x, z, false, pos);
    }
}
