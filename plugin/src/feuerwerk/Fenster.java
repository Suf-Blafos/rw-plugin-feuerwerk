package feuerwerk;

import feuerwerk.Effekte.*;
import feuerwerk.Schau.Schritt;
import java.util.*;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.*;
import net.risingworld.api.ui.style.*;
import net.risingworld.api.utils.*;

/** Editor-Fenster eines Spielers. */
final class Fenster {
    private static final int NAV = 212, B = NAV + 966, H = 742;
    /** Farben und Formen wie im Musik-Plugin von SUF, damit beide als zusammengehoerig zu erkennen sind: eckige Knoepfe mit Bronzerand auf fast schwarzem Grund. */
    static final int GOLD = 0xD9BF8CFF, KNOPF = 0x38332EFF, AN = 0xBF731FFF, RAND = 0x99734DFF, RAHMEN = 0xD98C33FF, GRUND = 0x14171FEB, DUNKEL = 0x0D0F14FF, LEISTE = 0x0E1016FF, REIHE = 0x161921FF, LINIE = 0x3D4047FF, GRAU = 0xA1A6B0FF, ROT = 0xB32626FF;
    static final String[] REITER = {"Schriftzug", "Effekte", "Batterie", "Show-Editor", "Einstellungen", "Alle Batterien", "Admin"};

    final FeuerwerkPlugin pl; final Player p; final Profil pr;
    private final UIElement fenster = new UIElement(), inhalt = new UIElement();
    private final List<UILabel> reiter = new ArrayList<>(); private int tab;
    UITextField feld, nameFeld; private UIPainter2D vorschau; private UILabel hinweis, teile;
    String showName; /** Batterie, an der das Fenster geoeffnet wurde, sonst null. */ final Batterien.Batterie bat;

    Fenster(FeuerwerkPlugin pl, Player p, Profil pr, int tab, Batterien.Batterie bat) {
        this.bat = bat; this.pl = pl; this.p = p; this.pr = pr; this.tab = tab; showName = pr.schau.name;
        fenster.setPivot(Pivot.MiddleCenter); fenster.setPosition(50, 50, true); fenster.setSize(B, H, false);
        fenster.setBackgroundColor(GRUND); fenster.setBorder(2); fenster.setBorderColor(RAHMEN);
        nurStart = bat != null && !bat.darf(p);
        if (nurStart) { klein(); p.addUIElement(fenster); return; }
        flaeche(fenster, 1, 1, NAV - 2, H - 6, LEISTE); flaeche(fenster, NAV - 1, 1, 1, H - 6, LINIE);   // 1 Abstand: sonst deckt die Leiste beim Runden einen Teil des Rahmens zu
        text(fenster, "<b>Feuerwerk</b>", 14, 8, 186, 26, 16, GOLD); text(fenster, bat != null ? "An der Batterie" : "Ohne Batterie", 14, 34, 186, 18, 12, GRAU);
        for (int i = 0; i < REITER.length; i++) reiter.add(null);
        int y = 62; text(fenster, "BATTERIE", 14, y, 186, 18, 12, GRAU); y = menue(5, menue(2, y + 22)) + 10;
        text(fenster, "GESTALTEN", 14, y, 186, 18, 12, GRAU); y = menue(3, menue(1, menue(0, y + 22))) + 10;
        text(fenster, "ALLGEMEIN", 14, y, 186, 18, 12, GRAU); y = menue(4, y + 22); if (p.isAdmin()) menue(6, y);
        flagge(false, 14, H - 32); flagge(true, 50, H - 32); marke(86, H - 30, 114);
        kopf = text(fenster, "", NAV + 14, 10, 560, 32, 20, GOLD); knopf(fenster, "X", B - 60, 12, 42, 30, false, () -> pl.schliessen(p)).setBackgroundColor(ROT); flaeche(fenster, NAV + 14, 50, B - NAV - 28, 1, LINIE);
        inhalt.setPosition(NAV + 14, 62, false); inhalt.setSize(B - NAV - 28, H - 100, false); fenster.addChild(inhalt);
        hinweis = text(fenster, "", NAV + 14, H - 34, B - NAV - 28, 26, 13, GOLD);
        p.addUIElement(fenster); zeige(tab);
    }
    private UILabel kopf;
    private String titel(int k) { return k == 5 && !p.isAdmin() ? "Meine Batterien" : REITER[k]; }
    private void flaeche(UIElement e, float x, float y, float b, float h, int farbe) { UIElement u = new UIElement(); u.setPosition(x, y, false); u.setSize(b, h, false); u.setBackgroundColor(farbe); e.addChild(u); }
    /** Menuepunkt links; der Text sitzt eingerueckt auf dem Knopf und nimmt Klicks selbst an. */
    private int menue(int k, int y) {
        Runnable r = () -> zeige(k); UILabel l = knopf(fenster, " ", 12, y, 187, 36, false, r); reiter.set(k, l);
        UILabel z = new UILabel(t(titel(k))) { @Override public void onClick(PlayerUIElementClickEvent ev) { if (ev.getPlayer().getDbID() == p.getDbID()) FeuerwerkPlugin.allein(r); } };
        z.setPosition(12, 0, false); z.setSize(172, 36, false); z.setFontSize(14); z.setFontColor(0xFFFFFFFF); z.setTextAlign(TextAnchor.MiddleLeft); z.setClickable(true); l.addChild(z); return y + 41;
    }
    private static final net.risingworld.api.assets.TextureAsset[] FLAGGEN = new net.risingworld.api.assets.TextureAsset[2];
    final UILabel[] flaggen = new UILabel[2];
    /** Sprachwahl als Flagge; die aktive hat einen dicken hellen Rand. */
    private void flagge(boolean en, float x, float y) {
        int i = en ? 1 : 0; if (FLAGGEN[i] == null) try { FLAGGEN[i] = net.risingworld.api.assets.TextureAsset.load(Batterien.quelle(pl, en ? "en.png" : "de.png")); } catch (Exception | LinkageError e) { FeuerwerkPlugin.log("Flagge: " + e); }
        UILabel l = flaggen[i] = knopf(fenster, FLAGGEN[i] == null ? en ? "EN" : "DE" : " ", x, y, 30, 20, false, () -> pl.sprache(p, en)); l.setFontSize(10); boolean an = pr.en == en;
        if (FLAGGEN[i] != null) { l.style.backgroundImage.set(FLAGGEN[i]); l.style.backgroundImageScaleMode.set(ScaleMode.StretchToFill); }
        l.setBorder(an ? 3 : 1); l.setBorderColor(an ? 0xFFFFFFFF : 0x4D4D4DFF); l.updateStyle();
    }
    private void marke(float x, float y, float b) { text(fenster, "by SUF \u30C4  v" + FeuerwerkPlugin.VERSION, x, y, b, 16, 11, 0x8C94A6D9).setTextAlign(TextAnchor.MiddleRight); }
    /** Fremde Batterie: Der Spieler darf sie nur abspielen, also sieht er auch nichts anderes. */
    final boolean nurStart;
    private void klein() {
        int b = 460, h = 316; fenster.setSize(b, h, false); inhalt.setSize(1, 1, false); Schau s = pl.holeShow(bat.show, bat.fertig, pr.en); double rest = pl.himmel.showRest(); boolean geht = s != null && !s.schritte.isEmpty() && rest <= 0;
        text(fenster, "<b>Feuerwerk</b>", 24, 10, 220, 32, 20, GOLD); knopf(fenster, "X", b - 60, 12, 42, 30, false, () -> pl.schliessen(p)).setBackgroundColor(ROT); flaeche(fenster, 14, 50, b - 28, 1, LINIE);
        text(fenster, "", 24, 62, b - 48, 34, 20, 0xFFFFFFFF).setText("<b>" + anzeige(bat.show, bat.fertig) + "</b>");
        hinweis = text(fenster, "", 24, 94, b - 48, 24, 14, GRAU);
        melde(rest > 0 ? t("Es läuft gerade eine Show, noch etwa {0} s.", Math.round(rest)) : s == null ? "Diese Show gibt es nicht." : t("Dauert etwa {0} Sekunden.", Math.round(s.laenge()) + 8));
        UILabel k = knopf(fenster, "<b>Show abspielen</b>", 24, 130, b - 48, 56, geht, () -> { if (geht) pl.spieleShow(p, pl.holeShow(bat.show, bat.fertig, pr.en), bat.name.isEmpty() ? null : bat.name); }); k.setFontSize(16); if (!geht) { k.setFontColor(0x808080FF); k.setClickable(false); }
        text(fenster, "Grafik (nur für dich)", 24, 206, 200, 24, 13, GRAU);
        knopf(fenster, "Normal", 24, 234, 96, 32, !pr.sparsam, () -> { pr.sparsam = false; pr.speichern(); pl.neuOeffnen(this); }); knopf(fenster, "Sparsam", 126, 234, 96, 32, pr.sparsam, () -> { pr.sparsam = true; pr.pracht = false; pr.speichern(); pl.neuOeffnen(this); });
        flagge(false, 14, h - 30); flagge(true, 50, h - 30); marke(b - 134, h - 28, 120);
    }
    void weg() { p.removeUIElement(fenster); }
    void melde(String s) { hinweis.setText(t(s)); }
    int tab() { return tab; }
    private String t(String s, Object... a) { return Sprache.t(pr.en, s, a); }

    void zeige(int t) {
        if (nurStart) return; if (t == 6 && !p.isAdmin()) t = 0;
        if (t != tab) { frischOk = wirklich = fragtAlle = false; loeschen = null; weg = null; } tab = t; inhalt.removeAllChilds(); feld = null; nameFeld = null; vorschau = null;
        melde(""); kopf.setText("<b>" + t(titel(t)) + "</b>"); for (int i = 0; i < reiter.size(); i++) if (reiter.get(i) != null) reiter.get(i).setBackgroundColor(i == t ? AN : KNOPF);
        switch (t) { case 0 -> textReiter(); case 1 -> effektReiter(); case 2 -> batterieReiter(); case 3 -> showReiter(); case 5 -> liste(); case 6 -> admin(); default -> einstellReiter(); }
    }
    private void neu() { zeige(tab); }
    void neuZeichnen() { zeige(tab); }

    // ------------------------------------------------------------------ Reiter
    private void textReiter() {
        text(inhalt, "Dein Text (neue Zeile mit Enter oder | )", 0, 0, 268, 22, 14, GRAU); teile = text(inhalt, "", 270, 0, 666, 22, 14, GOLD);
        feld = new UITextField(pr.text.replace("|", "\n")); feld.setMultiLine(true); feld.setMaxCharacters(Effekte.TEXT); feld.setPosition(0, 24, false); feld.setSize(620, 74, false); feld.setFontSize(14);
        feld.setBackgroundColor(DUNKEL); feld.setBorder(1); feld.setBorderColor(RAND); feld.setFontColor(0xFFFFFFFF); inhalt.addChild(feld);
        String[][] z = {{"Herz", "<3"}, {"Stern", "(*)"}, {"Smiley", ":)"}, {"Jahr", "{jahr}"}, {"Mein Name", "{name}"}, {"Leeren", ""}};
        for (int i = 0; i < z.length; i++) { String s = z[i][1]; knopf(inhalt, z[i][0], 632 + i % 3 * 102, 24 + i / 3 * 38, 98, 34, false, () -> einfuegen(s)); }
        vorschau = new UIPainter2D(); vorschau.setPosition(0, 0, false); vorschau.setSize(936, 210, false);
        UIElement k = new UIElement(); k.setPosition(0, 106, false); k.setSize(936, 210, false); k.setBackgroundColor(0x05060AFF); k.setBorder(1); k.setBorderColor(LINIE); k.addChild(vorschau); inhalt.addChild(k);
        int y = 326; y = farbzeilen(y); y = modi(y, Farbmodus.values().length);
        zeile("Auftritt", y); for (Auftritt a : Auftritt.values()) knopf(inhalt, a.name, 110 + a.ordinal() * 160, y, 154, 32, pr.stil.auftritt == a, () -> { pr.stil.auftritt = a; neu(); }); y += 38;
        y = enden(y); y = groesse(y, true);
        aktionen(y + 6, "In den Himmel schießen", () -> pl.schiesseText(p, pr), () -> { Schritt s = new Schritt(); s.text = true; s.wert = pr.text; s.warte = pr.schau.schritte.isEmpty() ? .5f : 5; return s; });
        malen();
    }
    private void einfuegen(String s) { pr.text = s.isEmpty() ? "" : pr.text + s; if (pr.text.length() > Effekte.TEXT) pr.text = pr.text.substring(0, Effekte.TEXT); neu(); }
    void textGeaendert(String t) { pr.text = t.replace("\r", "").replace("\n", "|"); malen(); }

    private void effektReiter() {
        text(inhalt, "Klick = sofort abschießen", 0, 0, 500, 22, 14, GRAU);
        for (int i = 0; i < Effekte.LISTE.size(); i++) {
            Effekt e = Effekte.LISTE.get(i); int x = i % 4 * 235, y = 26 + i / 4 * 50;
            UILabel l = knopf(inhalt, "<b>" + t(e.name()) + "</b>\n<size=12><color=#" + (e.id().equals(pr.effekt) ? "F0E4D0" : "A1A6B0") + ">" + t(e.info()) + "</color></size>", x, y, 229, 46, e.id().equals(pr.effekt), () -> { boolean w = !e.id().equals(pr.effekt); pr.effekt = e.id(); pl.schiesseEffekt(p, pr); if (w) neu(); });
            l.setFontSize(14);
        }
        int y = 382; y = farbzeilen(y); y = modi(y, Farbmodus.values().length); y = groesse(y, false);
        aktionen(y + 8, t("Nochmal: {0}", Effekte.name(pr.effekt)), () -> pl.schiesseEffekt(p, pr), () -> { Schritt s = new Schritt(); s.wert = pr.effekt; s.warte = pr.schau.schritte.isEmpty() ? .5f : 2; return s; });
    }

    private boolean wirklich, fragtAlle;
    private void batterieReiter() {
        if (bat == null || !pl.batterien.alle.contains(bat)) {
            ueber(inhalt, "Raketenbatterie", 0, 0, 500, 26);
            text(inhalt, "Stell eine Raketenbatterie auf den Boden. Danach schaust du sie an, drückst F, und dieses Fenster geht auf.\nSie kann Shows auch von selbst zünden, zum Beispiel jede volle Stunde.", 0, 32, 930, 48, 14, GRAU);
            knopf(inhalt, "<b>Raketenbatterie aufstellen</b>", 0, 92, 330, 42, true, () -> pl.aufstellen(p, null)).setFontSize(14);
            text(inhalt, p.isAdmin() ? t("In dieser Welt: {0}", pl.batterien.alle.size()) : t("Deine Batterien: {0} von {1}", pl.batterien.anzahl(p), pl.cfg.proSpieler), 0, 146, 400, 24, 14, GRAU); return;
        }
        boolean darf = bat.darf(p); ueber(inhalt, "Welche Show soll diese Batterie zünden?", 0, 0, 500, 26);
        UIScrollView l = liste(0, 30, 330, 440); inhalt.addChild(l);
        for (String n : Schau.FERTIGE) showWahl(l, n, true, darf);
        for (String n : Schau.namen(pl.shows)) showWahl(l, n, false, darf);
        text(inhalt, "Eigene Shows baust du links im „Show-Editor“.", 0, 474, 340, 24, 13, GRAU);
        if (pl.holeShow(bat.show, bat.fertig, pr.en) instanceof Schau w && w.brauchtName()) {
            ueber(inhalt, "Name am Himmel", 0, 510, 200, 24); text(inhalt, "", 0, 538, 200, 34, 16, 0xFFFFFFFF).setText(bat.name.isEmpty() ? t("noch keiner") : sicher(bat.name));
            knopf(inhalt, "Name ändern", 208, 536, 122, 36, bat.name.isEmpty(), this::name);
        }
        ueber(inhalt, "Von selbst zünden", 380, 0, 400, 26);
        for (int i = 0; i < Batterien.TAKTE.length; i++) { int t = Batterien.TAKTE[i]; knopf(inhalt, Batterien.TAKTNAMEN[i], 380 + i % 3 * 186, 32 + i / 3 * 44, 178, 38, bat.takt == t, () -> { if (!darfAendern()) return; bat.takt = t; pl.batterien.planen(bat); pl.batterien.speichern(); neu(); }); }
        String uhr = java.time.LocalTime.now().toString().substring(0, 5); Schau s = pl.holeShow(bat.show, bat.fertig, pr.en);
        text(inhalt, bat.takt == 0 ? "Aus: Die Show startet nur, wenn du sie hier startest." : t(bat.weit ? "Nächster Start für alle: <b>{0} Uhr</b>" : "Nächster Start: <b>{0} Uhr</b>, wenn dann jemand in der Nähe ist.", pl.batterien.wann(bat)), 380, 126, 556, 26, 14, 0xFFFFFFFF);
        text(inhalt, t("Es gilt die Uhr des Servers, jetzt {0} Uhr.", uhr) + (s != null && s.vorlauf() > 0 ? "<br>" + t("Der Countdown erreicht die Null genau zur vollen Zeit.") : ""), 380, 152, 556, 40, 13, GRAU);
        boolean alle = bat.weit && p.isAdmin(); String kurz = anzeige(bat.show.length() > 22 ? bat.show.substring(0, 21) + "..." : bat.show, bat.fertig);
        knopf(inhalt, "<b>" + t(alle ? "Für alle starten: {0}" : "Jetzt starten: {0}", new StringBuilder(kurz)) + "</b>", 380, 214, 366, 46, true, () -> {
            String n = bat.name.isEmpty() ? null : bat.name; if (alle) { String sn = bat.show; boolean sf = bat.fertig; pl.fuerAlle(p, en -> pl.holeShow(sn, sf, en), n); } else pl.spieleShow(p, pl.holeShow(bat.show, bat.fertig, pr.en), n); }).setFontSize(14);
        if (p.isAdmin()) {
            knopf(inhalt, bat.weit ? "Serverweit ausspielen: An" : fragtAlle ? "Wirklich für alle Spieler?" : "Serverweit ausspielen: Aus", 380, 268, 366, 34, bat.weit || fragtAlle, () -> {
                if (!bat.weit && !fragtAlle) { fragtAlle = true; neu(); return; } fragtAlle = false; bat.weit = !bat.weit; pl.batterien.planen(bat); pl.batterien.speichern(); neu(); });
            text(inhalt, bat.weit ? "Jeder Spieler sieht die Show vor sich am Himmel, 60 Sekunden vorher beginnt die Ansage im Chat." : fragtAlle ? "Alle Spieler sehen dann diese Show, auch nach Zeitplan. Zum Bestätigen nochmal klicken." : "Aus: Die Show startet nur hier aus der Batterie.", 380, 304, 560, 22, 12, fragtAlle ? 0xFFB060FF : GRAU);
        }
        knopf(inhalt, "Alles stoppen", 754, 214, 182, 46, false, () -> pl.stopp(p));
        ueber(inhalt, "Die Batterie", 380, 344, 400, 26);
        knopf(inhalt, "Versetzen", 380, 376, 178, 38, false, () -> { if (darfAendern()) pl.aufstellen(p, bat); });
        knopf(inhalt, wirklich ? "Wirklich abbauen?" : "Abbauen", 566, 376, 178, 38, wirklich, () -> { if (!darfAendern()) return; if (!wirklich) { wirklich = true; neu(); return; } pl.batterien.abbauen(bat); pl.schliessen(p); pl.sag(p, "Raketenbatterie abgebaut."); });
        ueber(inhalt, "Richtung der Show", 380, 436, 500, 26);
        knopf(inhalt, "Umdrehen", 380, 468, 178, 38, false, () -> { if (darfAendern()) { pl.batterien.umdrehen(bat); melde("Umgedreht: Die Show startet jetzt auf der anderen Seite."); } });
        knopf(inhalt, "Dorthin, wo ich hinschaue", 566, 468, 260, 38, false, () -> { if (darfAendern()) { pl.batterien.vorMich(bat, p); melde("Die Show startet jetzt vor dir."); } });
        text(inhalt, "Schriftzug und Effekte aus diesem Fenster starten ebenfalls aus der Batterie.", 380, 518, 556, 26, 13, GRAU);
    }
    private void name() { if (darfAendern()) pl.frageName(p, bat.name.isEmpty() ? pr.fuer : bat.name, n -> { if (n.isEmpty()) return; bat.name = n; pr.fuer = n; pl.batterien.speichern(); pl.aktualisieren(this); }); }
    private boolean darfAendern() { if (bat.darf(p)) return true; melde("Das kann nur der Besitzer oder ein Admin ändern."); return false; }
    private void showWahl(UIElement l, String n, boolean fertig, boolean darf) {
        UIElement z = new UIElement(); z.setSize(312, 40, false); knopf(z, sicher(n), 4, 3, 304, 34, bat.show.equals(n) && bat.fertig == fertig, () -> { if (!darfAendern()) return; bat.show = n; bat.fertig = fertig; pl.batterien.planen(bat); pl.batterien.speichern(); neu(); if (pl.holeShow(n, fertig, pr.en) instanceof Schau w && w.brauchtName()) name(); }).setText(anzeige(n, fertig)); l.addChild(z);
    }

    /** Namen eigener Shows bleiben, wie sie sind; nur die fertigen werden uebersetzt. */
    private String anzeige(String n, boolean fertig) { return fertig ? t(n) : sicher(n); }
    private void showReiter() {
        // Hier wird nur gebaut und bearbeitet; gestartet wird an der Batterie
        ueber(inhalt, "Fertige Shows", 0, 0, 300, 22); int y = 26;
        for (String n : Schau.FERTIGE) { showZeile(inhalt, n, y, true); y += 38; }
        ueber(inhalt, "Eigene Shows", 0, y + 8, 300, 22); y += 34;
        UIScrollView l = liste(0, y, 330, 628 - y); inhalt.addChild(l);
        List<String> eigene = Schau.namen(pl.shows);
        if (eigene.isEmpty()) text(l, "Noch keine gespeichert", 6, 6, 300, 24, 13, GRAU);
        for (String n : eigene) { UIElement z = new UIElement(); z.setSize(312, 38, false); showZeile(z, n, 2, false); l.addChild(z); }

        ueber(inhalt, "Aufbau der Show", 350, 0, 200, 22);
        nameFeld = new UITextField(showName); nameFeld.setMaxCharacters(40); nameFeld.setPosition(350, 26, false); nameFeld.setSize(270, 34, false); nameFeld.setFontSize(14); nameFeld.setBackgroundColor(DUNKEL); nameFeld.setBorder(1); nameFeld.setBorderColor(RAND); nameFeld.setFontColor(0xFFFFFFFF); inhalt.addChild(nameFeld);
        knopf(inhalt, "Speichern", 628, 26, 96, 34, false, () -> pl.speichereShow(p, this));
        knopf(inhalt, "Neu", 730, 26, 70, 34, false, () -> {
            if (!frischOk && !pr.schau.schritte.isEmpty() && !pr.schau.abdruck().equals(pr.gesichert)) { frischOk = true; melde("Diese Show ist noch nicht gespeichert. Nochmal auf „Neu“ klicken, um sie zu verwerfen."); return; }
            frischOk = hilfe = false; String n = t("Meine Show"); List<String> da = Schau.namen(pl.shows); for (int i = 2; hat(da, n); i++) n = t("Meine Show") + " " + i;
            pr.schau = new Schau(n); pr.gesichert = ""; showName = n; neu(); melde("Neue, leere Show. Gib ihr oben einen Namen und füge dann Schritte hinzu."); });
        knopf(inhalt, "So geht's", 840, -6, 96, 28, hilfe, () -> { hilfe = !hilfe; neu(); });
        knopf(inhalt, "Ausprobieren", 806, 26, 130, 34, true, () -> pl.spieleShow(p, pr.schau));   // aus dem Editor immer nur hier, zum Ausprobieren
        text(inhalt, "Pause davor", 356, 66, 100, 20, 12, GRAU); text(inhalt, "Links / rechts (m)", 706, 66, 130, 20, 12, GRAU);
        UIScrollView r = liste(350, 88, 586, 500); inhalt.addChild(r);
        List<Schritt> s = pr.schau.schritte;
        boolean lies = hilfe || s.isEmpty(); if (lies) text(r, HILFE, 10, 10, 560, 260, 13, 0xFFFFFFFF).setTextAlign(TextAnchor.UpperLeft);
        for (int i = 0; i < (lies ? 0 : s.size()); i++) {
            int k = i; Schritt x = s.get(i); UIElement z = new UIElement(); z.setSize(566, 36, false); if (i % 2 == 1) z.setBackgroundColor(REIHE);
            knopf(z, "-", 4, 4, 26, 28, false, () -> { x.warte = Math.max(0, x.warte - (x.warte > 5 ? 1 : .5f)); neu(); });
            text(z, String.format(pr.en ? Locale.US : Locale.GERMANY, "%.1f s", x.warte), 32, 4, 48, 28, 14, 0xFFFFFFFF).setTextAlign(TextAnchor.MiddleCenter);
            knopf(z, "+", 82, 4, 26, 28, false, () -> { x.warte = Math.min(120, x.warte + (x.warte >= 5 ? 1 : .5f)); neu(); });
            UIElement f = new UIElement(); f.setPosition(118, 10, false); f.setSize(16, 16, false); f.setBackgroundColor((x.stil.a < 0 ? 0x888888 : x.stil.a) << 8 | 0xFF); z.addChild(f);
            String n = x.anzeige(pr.en); text(z, sicher(n.length() > 25 ? n.substring(0, 24) + "..." : n), 142, 4, 214, 28, 14, x.text ? GOLD : 0xFFFFFFFF);
            knopf(z, "-", 362, 4, 26, 28, false, () -> { x.seite = Math.max(-200, x.seite - 10); neu(); });
            text(z, "" + Math.round(x.seite), 390, 4, 42, 28, 14, 0xFFFFFFFF).setTextAlign(TextAnchor.MiddleCenter);
            knopf(z, "+", 434, 4, 26, 28, false, () -> { x.seite = Math.min(200, x.seite + 10); neu(); });
            knopf(z, "Hoch", 468, 4, 48, 28, false, () -> { if (k > 0) Collections.swap(s, k, k - 1); neu(); });
            knopf(z, "X", 522, 4, 30, 28, false, () -> { s.remove(k); neu(); });
            r.addChild(z);
        }
        text(inhalt, t("{0} Schritte, {1} Sekunden", s.size(), Math.round(pr.schau.laenge())) + (s.isEmpty() || pr.schau.abdruck().equals(pr.gesichert) ? "" : ", " + t("nicht gespeichert")), 350, 596, 254, 30, 12, GRAU);
        knopf(inhalt, "+ Schriftzug", 606, 594, 96, 34, false, () -> zeige(0)); knopf(inhalt, "+ Effekt", 706, 594, 84, 34, false, () -> zeige(1));
        knopf(inhalt, "Alles stoppen", 800, 594, 136, 34, false, () -> pl.stopp(p));
    }
    private boolean hilfe, frischOk;
    private static boolean hat(List<String> l, String n) { for (String x : l) if (x.equalsIgnoreCase(n)) return true; return false; }
    static final String HILFE = "So baust du deine eigene Show:\n\n1.  Gib oben einen Namen ein.\n2.  Geh links auf „Schriftzug“ oder „Effekte“ und stell dort Text, Farbe und Größe ein.\n3.  Klick dort auf „Zur Show hinzufügen“. Das wird ein Schritt der Show.\n4.  Wiederhole das in der Reihenfolge, in der alles am Himmel erscheinen soll.\n5.  Komm hierher zurück: Pausen einstellen, mit „Hoch“ umsortieren, mit „X“ entfernen.\n6.  Mit „Ausprobieren“ ansehen, dann „Speichern“.\n\nStarten: links auf „Batterie“ gehen und dort diese Show auswählen.";
    private String loeschen;   // eigene Show, bei der gerade nachgefragt wird
    private void showZeile(UIElement e, String n, int y, boolean fertig) {
        boolean weg = !fertig && pl.darfShow(p, n);
        if (weg && n.equals(loeschen)) {
            text(e, "Wirklich löschen?", 4, y, 130, 34, 14, 0xFF9080FF); knopf(e, "Löschen", 138, y, 90, 34, false, () -> { loeschen = null; pl.loescheShow(p, this, n); }).setBackgroundColor(ROT); knopf(e, "Nein", 234, y, 76, 34, false, () -> { loeschen = null; neu(); }); return;
        }
        text(e, sicher(n), 4, y, weg ? 170 : 210, 34, 14, 0xFFFFFFFF).setText(anzeige(n, fertig));
        knopf(e, "Bearbeiten", weg ? 176 : 218, y, weg ? 94 : 92, 34, false, () -> { Schau q = pl.holeShow(n, fertig, pr.en); if (q != null) { hilfe = false; pr.schau = q; pr.gesichert = fertig ? "" : q.abdruck(); showName = q.name = fertig ? t(n) + " 2" : n; neu(); } });
        if (weg) knopf(e, "X", 274, y, 36, 34, false, () -> { loeschen = n; neu(); }).setBackgroundColor(ROT);
    }

    private void einstellReiter() {
        ueber(inhalt, "Abschusspunkt ohne Batterie", 0, 0, 400, 24);
        text(inhalt, pr.punkt == null ? "Frei: Das Feuerwerk startet vor dir, der Abstand passt sich der Größe an." : "Fest: Alles startet am gespeicherten Punkt.", 0, 26, 500, 26, 14, GRAU);
        knopf(inhalt, "Hier festlegen", 0, 56, 170, 36, pr.punkt != null, () -> { pl.setzePunkt(p, pr, true); neu(); });
        knopf(inhalt, "Frei schießen", 178, 56, 170, 36, pr.punkt == null, () -> { pl.setzePunkt(p, pr, false); neu(); });
        ueber(inhalt, "Grafik (nur für dich)", 540, 0, 390, 24); text(inhalt, "Sparsam schont die Bildrate, die Schrift bleibt lesbar.", 540, 26, 396, 26, 14, GRAU);
        knopf(inhalt, "Normal", 540, 56, 170, 36, !pr.sparsam, () -> { pr.sparsam = false; pr.speichern(); neu(); });
        knopf(inhalt, "Sparsam", 718, 56, 170, 36, pr.sparsam, () -> { pr.sparsam = true; pr.pracht = false; pr.speichern(); neu(); });
    }

    /** Alle Batterien der Welt (Admins) oder die eigenen, naechste zuerst. */
    private void liste() {
        boolean ad = p.isAdmin(); Vector3f q = p.getPosition(); List<Batterien.Batterie> l = new ArrayList<>(pl.batterien.alle); if (!ad) l.removeIf(b -> !b.besitzer.equals(p.getUID()));
        java.util.function.ToDoubleFunction<Batterien.Batterie> weit = b -> Himmel.laenge(new Vector3f(b.pos.x - q.x, b.pos.y - q.y, b.pos.z - q.z)); l.sort(Comparator.comparingDouble(weit));
        text(inhalt, ad ? t("Batterien in dieser Welt: {0}, nächste zuerst", l.size()) : t("Deine Batterien: {0} von {1}", l.size(), pl.cfg.proSpieler), 0, -4, 560, 26, 13, GRAU);
        knopf(inhalt, "Neue Batterie", 778, -4, 160, 32, false, () -> pl.aufstellen(p, null));
        if (l.isEmpty()) { text(inhalt, "Noch keine Batterie aufgestellt.", 0, 40, 500, 26, 14, 0xFFFFFFFF); return; }
        UIScrollView v = liste(0, 36, 938, 594); inhalt.addChild(v);
        for (Batterien.Batterie b : l) {
            UIElement z = new UIElement(); z.setSize(916, 56, false); flaeche(z, 2, 3, 912, 50, b == bat ? 0x453018FF : REIHE); int takt = 0; for (int i = 0; i < Batterien.TAKTE.length; i++) if (Batterien.TAKTE[i] == b.takt) takt = i;
            String wer = Batterien.eigner(b); text(z, "", 14, 6, 540, 24, 14, 0xFFFFFFFF).setText(anzeige(b.show, b.fertig) + (b.weit ? "  " + t("(serverweit)") : ""));
            text(z, "", 14, 29, 540, 18, 12, GRAU).setText(t("{0} m entfernt, gehört {1}", Math.round(weit.applyAsDouble(b)), new StringBuilder(wer.isEmpty() ? "?" : sicher(wer))) + (b.takt > 0 ? ", " + t("startet von selbst: {0}", t(Batterien.TAKTNAMEN[takt])) : ""));
            knopf(z, "Bedienen", 566, 12, 108, 32, true, () -> { if (b.bedienbar(p) && pl.batterien.alle.contains(b)) pl.wechseln(this, b); else neu(); });
            knopf(z, "Versetzen", 680, 12, 112, 32, false, () -> { if (b.darf(p) && pl.batterien.alle.contains(b)) pl.aufstellen(p, b); else melde("Das kann nur der Besitzer oder ein Admin ändern."); });
            knopf(z, b == weg ? "Sicher?" : "Löschen", 798, 12, 108, 32, false, () -> {
                if (!b.darf(p)) { melde("Das kann nur der Besitzer oder ein Admin ändern."); return; } if (weg != b) { weg = b; neu(); return; }
                weg = null; if (pl.batterien.alle.contains(b)) pl.batterien.abbauen(b); neu(); melde("Raketenbatterie abgebaut."); }).setBackgroundColor(b == weg ? ROT : KNOPF);
            v.addChild(z);
        }
    }
    private Batterien.Batterie weg;   // im Verzeichnis zum Loeschen vorgemerkt

    private void admin() {
        Einstellungen c = pl.cfg; ueber(inhalt, "Batterien", 0, 0, 400, 22);
        text(inhalt, "Batterien pro Spieler", 0, 28, 190, 34, 14, 0xFFFFFFFF); knopf(inhalt, "-", 194, 28, 36, 34, false, () -> { c.proSpieler = Math.max(1, c.proSpieler - 1); c.speichern(); neu(); });
        text(inhalt, "" + c.proSpieler, 234, 28, 90, 34, 15, GOLD).setTextAlign(TextAnchor.MiddleCenter); knopf(inhalt, "+", 328, 28, 36, 34, false, () -> { c.proSpieler = Math.min(20, c.proSpieler + 1); c.speichern(); neu(); });
        schalter("Fremde Batterien abspielen", c.fremdeAbspielen, 0, 68, () -> c.fremdeAbspielen = !c.fremdeAbspielen);
        text(inhalt, c.fremdeAbspielen ? "Jeder startet mit F die Show, die an der Batterie<br>festgelegt ist. Auswählen kann er sie nicht." : "Nur Besitzer und Admins können eine Batterie starten.", 0, 104, 450, 36, 13, GRAU);
        ueber(inhalt, "Darstellung für alle Spieler", 0, 156, 400, 22);
        regler("Helligkeit Schrift", c.feinkraft, 0, 184, f -> c.feinkraft = Math.max(1, Math.min(5000, c.feinkraft * f)));
        regler("Helligkeit Feuerwerk", c.partikelkraft, 0, 224, f -> { c.partikelkraft = Math.max(.05f, Math.min(100000, c.partikelkraft * f)); });
        regler("Lichtblitz am Boden", c.lichtkraft, 0, 264, f -> c.lichtkraft = Math.max(1, Math.min(1000000, c.lichtkraft * f)));
        regler("Lautstärke", c.lautstaerke, 0, 304, f -> c.lautstaerke = Math.max(.05f, Math.min(2, c.lautstaerke * f)));
        regler("Höhe am Himmel", c.hoehe, 0, 344, f -> c.hoehe = Math.max(.5f, Math.min(3, c.hoehe * (f > 1 ? 1.15f : 1 / 1.15f))));
        schalter("Partikel des Spiels", c.partikel, 0, 392, () -> c.partikel = !c.partikel);
        schalter("Alle Spielraketen bunt", c.raketenBunt, 0, 432, () -> c.raketenBunt = !c.raketenBunt);
        schalter("Ausführliches Log", c.debug, 0, 472, () -> FeuerwerkPlugin.debug = c.debug = !c.debug);
        knopf(inhalt, "Testreihe starten", 0, 528, 178, 36, false, () -> pl.test(p, pr)); knopf(inhalt, "Alles stoppen", 186, 528, 178, 36, false, () -> pl.stopp(p));

        int x = 490; ueber(inhalt, "Wer darf Batterien aufstellen?", x, 0, 440, 22);
        knopf(inhalt, "Alle Spieler", x, 28, 218, 34, c.stellenAlle, () -> { c.stellenAlle = true; c.speichern(); neu(); }); knopf(inhalt, "Nur erlaubte Spieler", x + 226, 28, 222, 34, !c.stellenAlle, () -> { c.stellenAlle = false; c.speichern(); neu(); });
        text(inhalt, "Wer aufstellen darf, wählt auch Shows aus und benutzt die Befehle.", x, 66, 448, 22, 13, GRAU);
        if (c.stellenAlle) { text(inhalt, "Um einzelne Spieler freizugeben, auf „Nur erlaubte Spieler“ stellen.", x, 92, 448, 22, 13, GRAU); return; }
        c.erlaubt.forEach((u, n) -> gesehen.putIfAbsent(u, n)); Set<String> da = new HashSet<>();
        for (Player o : net.risingworld.api.Server.getAllPlayers()) if (!o.isAdmin()) { gesehen.put(o.getUID(), o.getName()); da.add(o.getUID()); if (c.erlaubt.containsKey(o.getUID())) c.erlaubt.put(o.getUID(), o.getName()); } else gesehen.remove(o.getUID());
        if (gesehen.isEmpty()) { text(inhalt, "Gerade ist kein anderer Spieler online. Admins dürfen immer aufstellen.", x, 92, 448, 22, 13, GRAU); return; }
        UIScrollView v = liste(x, 98, 448, 532); inhalt.addChild(v); List<String> l = new ArrayList<>(gesehen.keySet()); l.sort(Comparator.comparing(u -> gesehen.get(u).toLowerCase(Locale.ROOT)));
        for (String u : l) {
            String n = gesehen.get(u); boolean ja = c.erlaubt.containsKey(u); UIElement z = new UIElement(); z.setSize(428, 46, false); flaeche(z, 2, 3, 424, 40, REIHE);
            text(z, "", 12, 4, 220, 21, 14, 0xFFFFFFFF).setText(sicher(n.length() > 22 ? n.substring(0, 21) + "..." : n)); text(z, da.contains(u) ? "online" : "offline", 12, 24, 220, 17, 12, GRAU);
            knopf(z, "erlaubt", 238, 8, 88, 30, ja, () -> { c.erlaubt.put(u, n); c.speichern(); neu(); }); knopf(z, "gesperrt", 332, 8, 88, 30, !ja, () -> { c.erlaubt.remove(u); c.speichern(); neu(); }); v.addChild(z);
        }
    }
    /** Spieler in der Freigabeliste; wer gesperrt wird, bleibt bis zum Schliessen des Fensters stehen, falls es ein Versehen war. */
    private final Map<String, String> gesehen = new HashMap<>();
    private interface Faktor { void mal(float f); }
    private void regler(String n, float w, int x, int y, Faktor f) {
        text(inhalt, n, x, y, 190, 34, 14, 0xFFFFFFFF); knopf(inhalt, "-", x + 194, y, 36, 34, false, () -> { f.mal(1 / 1.5f); pl.cfg.speichern(); neu(); });
        text(inhalt, w >= 100 ? "" + Math.round(w) : String.format(pr.en ? Locale.US : Locale.GERMANY, "%.2f", w), x + 234, y, 90, 34, 15, GOLD).setTextAlign(TextAnchor.MiddleCenter);
        knopf(inhalt, "+", x + 328, y, 36, 34, false, () -> { f.mal(1.5f); pl.cfg.speichern(); neu(); });
    }
    private void schalter(String n, boolean an, int x, int y, Runnable r) {
        text(inhalt, n, x, y, 230, 34, 14, 0xFFFFFFFF); knopf(inhalt, an ? "An" : "Aus", x + 236, y, 70, 34, an, () -> { r.run(); pl.cfg.speichern(); neu(); });
    }

    // ------------------------------------------------------------------ Gemeinsame Zeilen
    private void zeile(String n, int y) { text(inhalt, n, 0, y, 106, 32, 14, 0xFFFFFFFF); }
    private int farbzeilen(int y) {
        for (int k = 0; k < 2; k++) {
            boolean a = k == 0; int ist = a ? pr.stil.a : pr.stil.b, yy = y + k * 38; zeile(a ? "Farbe 1" : "Farbe 2", yy); boolean drin = false;
            for (int i = 0; i < Effekte.PALETTE.length; i++) {
                int f = Effekte.PALETTE[i]; boolean w = f == ist; drin |= w; UILabel l = knopf(inhalt, "", 110 + i * 50, yy, 44, 32, false, () -> { if (a) pr.stil.a = f; else pr.stil.b = f; neu(); });
                l.setBackgroundColor(f << 8 | 0xFF); l.setBorder(w ? 4 : 1); l.setBorderColor(w ? 0xFFFFFFFF : 0x000000FF);
            }
            UILabel l = knopf(inhalt, "Eigene Farbe", 666, yy, 130, 32, !drin, () -> p.showColorPicker(t(a ? "Farbe 1" : "Farbe 2"), ist, c -> FeuerwerkPlugin.allein(() -> { if (c != null) { if (a) pr.stil.a = c & 0xFFFFFF; else pr.stil.b = c & 0xFFFFFF; pl.aktualisieren(this); } })));
            UIElement q = new UIElement(); q.setPosition(804, yy, false); q.setSize(44, 32, false); q.setBackgroundColor(ist << 8 | 0xFF); inhalt.addChild(q);
        }
        return y + 76;
    }
    private int modi(int y, int n) {
        zeile("Farbverlauf", y); for (int i = 0; i < n; i++) { Farbmodus m = Farbmodus.values()[i]; knopf(inhalt, m.name, 110 + i * 160, y, 154, 32, pr.stil.modus == m, () -> { pr.stil.modus = m; neu(); }); }
        return y + 38;
    }
    private int enden(int y) {
        zeile("Ende", y); for (Himmel.Ende e : Himmel.Ende.values()) knopf(inhalt, Effekte.ENDEN[e.ordinal()], 110 + e.ordinal() * 160, y, 154, 32, pr.stil.ende == e, () -> { pr.stil.ende = e; neu(); });
        return y + 38;
    }
    private int groesse(int y, boolean dauer) {
        zeile("Größe", y); for (int i = 0; i < 4; i++) { int k = i; knopf(inhalt, Effekte.GROESSEN[i], 110 + i * 62, y, 56, 32, pr.stil.groesse == i, () -> { pr.stil.groesse = k; neu(); }); }
        if (dauer) {
            text(inhalt, "Leuchtdauer", 430, y, 110, 32, 14, 0xFFFFFFFF); knopf(inhalt, "-", 540, y, 36, 32, false, () -> { pr.stil.dauer = Math.max(1, pr.stil.dauer - 1); neu(); });
            text(inhalt, Math.round(pr.stil.dauer) + " s", 580, y, 50, 32, 15, GOLD).setTextAlign(TextAnchor.MiddleCenter); knopf(inhalt, "+", 634, y, 36, 32, false, () -> { pr.stil.dauer = Math.min(15, pr.stil.dauer + 1); neu(); });
        }
        return y + 38;
    }
    private interface Macher { Schritt neu(); }
    private void aktionen(int y, String haupt, Runnable r, Macher m) {
        knopf(inhalt, "<b>" + haupt + "</b>", 0, y, 330, 42, true, r).setFontSize(14);
        knopf(inhalt, "Zur Show hinzufügen", 340, y, 230, 42, false, () -> { Schritt s = m.neu(); s.stil = pr.stil.kopie(); pr.schau.schritte.add(s); frischOk = false; melde(t("Schritt {0} ist in der Show. Weitere hinzufügen oder im „Show-Editor“ ordnen und speichern.", pr.schau.schritte.size())); });
        knopf(inhalt, "Stopp", 580, y, 136, 42, false, () -> pl.stopp(p));
    }

    // ------------------------------------------------------------------ Vorschau
    /** Zeichnet den Schriftzug aus genau den Punkten, die auch am Himmel leuchten. */
    void malen() {
        if (vorschau == null) return;
        String voll = Effekte.platzhalter(pr.text, p.getName()); List<String> l = Effekte.seiten(voll); int lang = Effekte.zulang(voll);
        if (teile != null) {
            teile.setFontColor(lang > 0 || pr.text.length() >= Effekte.TEXT ? 0xFF7060FF : GOLD);
            teile.setText(lang > 0 ? t("Zeile {0}: maximale Länge erreicht ({1} Zeichen), bitte Zeilenumbruch setzen", lang, Effekte.ZEILE) : pr.text.length() >= Effekte.TEXT ? t("Maximale Textlänge erreicht ({0} Zeichen)", Effekte.TEXT) : l.size() < 2 ? "" : t("Jede Zeile erscheint einzeln: {0} Teile nacheinander", l.size()));
        }
        // Jeder Teil bekommt in der Vorschau seine eigene Reihe, bei vielen Teilen in zwei Spalten
        vorschau.clear(); int spalten = l.size() > 4 ? 2 : 1, reihen = (l.size() + spalten - 1) / spalten; float hoch = 200f / Math.max(1, reihen), breit = 910f / spalten;
        for (int n = 0; n < l.size(); n++) {
            Schrift.Satz s = Schrift.setzen(l.get(n)); if (s.plaetze.isEmpty()) continue; float mx = 13 + breit * (n / reihen + .5f), my = 5 + hoch * (n % reihen + .5f);
            float g = Math.min(110, Math.min((breit - 20) / s.breite, hoch * .9f / (s.hoehe + .35f))), q = Math.max(1.2f, g * .042f); Himmel.Faerbung f = Effekte.textfarbe(pr.stil, s.plaetze.size());
            for (int i = 0; i < s.plaetze.size(); i++) {
                Schrift.Platz z = s.plaetze.get(i); Vector4f c = Himmel.vier(f.rgb(i, 0)); vorschau.setFillColor(c.x, c.y, c.z, 1); vorschau.beginPath();
                for (float[] k : Schrift.zeichen(z.c).punkte) {
                    float x = mx + (z.x + k[0]) * g, y = my - (z.y + k[1]) * g;
                    vorschau.moveTo(new Vector2f(x, y - q)); vorschau.lineTo(new Vector2f(x + q, y)); vorschau.lineTo(new Vector2f(x, y + q)); vorschau.lineTo(new Vector2f(x - q, y)); vorschau.closePath();
                }
                vorschau.fill(UIPainter2D.FillRule.NonZero);
            }
        }
        vorschau.update();
    }

    // ------------------------------------------------------------------ Bausteine
    static String sicher(String s) { return s.replace("<", "\u2039").replace(">", "\u203a"); }
    private UILabel text(UIElement e, String s, float x, float y, float b, float h, float g, int farbe) {
        UILabel l = new UILabel(t(s)); l.setRichTextEnabled(true); l.setPosition(x, y, false); l.setSize(b, h, false); l.setFontSize(g); l.setFontColor(farbe); l.setTextAlign(TextAnchor.MiddleLeft); e.addChild(l); return l;
    }
    /** Abschnittstitel wie im Musik-Plugin: klein, in Grossbuchstaben, sandfarben. */
    private void ueber(UIElement e, String s, float x, float y, float b, float h) { text(e, "", x, y, b, h, 12, GOLD).setText(t(s).toUpperCase(Locale.GERMAN)); }
    private UIScrollView liste(float x, float y, float b, float h) {
        UIScrollView l = new UIScrollView(UIScrollView.ScrollViewMode.Vertical); l.setPosition(x, y, false); l.setSize(b, h, false); l.setBackgroundColor(LEISTE); l.setBorder(1); l.setBorderColor(LINIE);
        l.setVerticalScrollerVisibility(UIScrollView.ScrollerVisibility.AlwaysVisible); l.setMouseWheelScrollSize(120); return l;
    }
    private UILabel knopf(UIElement e, String s, float x, float y, float b, float h, boolean an, Runnable r) {
        UILabel l = new UILabel(t(s)) { @Override public void onClick(PlayerUIElementClickEvent ev) { if (ev.getPlayer().getDbID() == p.getDbID()) FeuerwerkPlugin.allein(r); } };
        l.setRichTextEnabled(true); l.setPosition(x, y, false); l.setSize(b, h, false); l.setFontSize(14); l.setFontColor(0xFFFFFFFF); l.setTextAlign(TextAnchor.MiddleCenter);
        l.setBackgroundColor(an ? AN : KNOPF); l.setBorder(1); l.setBorderColor(RAND); l.setClickable(true); e.addChild(l); return l;
    }
}
