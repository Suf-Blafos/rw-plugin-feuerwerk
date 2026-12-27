# Feuerwerk – Raketen ohne Rauch für Rising World / Smokeless fireworks for Rising World

Plugin für [Rising World](https://www.rising-world.net) (aktuelle Unity-Version, Java-Plugin-API): Raketenbatterie zum Aufstellen, Schriftzüge am Himmel, 25 Effekte, fertige Shows und ein Show-Editor. Deutsch und Englisch.
Plugin for [Rising World](https://www.rising-world.net) (current Unity version, Java Plugin API): a rocket battery to place, lettering in the sky, 25 effects, ready-made shows and a show editor. German and English.

**Download:** [github.com/Suf-Blafos/rw-plugin-feuerwerk/releases/latest](https://github.com/Suf-Blafos/rw-plugin-feuerwerk/releases/latest) → `Feuerwerk.zip`

[Deutsch](#feuerwerk-100--deutsch) · [English](#fireworks-100--english) · [Quellcode / Source code](#quellcode--source-code)

![Raketenbatterie mit neun Raketen / Rocket battery with nine rockets](bilder/raketenbatterie.jpg)

---

## Feuerwerk 1.00 – Deutsch

**Alle Jahre wieder:** Du trägst ein halbes Monatsgehalt in den Baumarkt, stehst um Mitternacht frierend auf der Straße, und nach vier Minuten ist alles vorbei. Am nächsten Morgen riecht die Jacke nach Schwefel, der Hund sitzt noch in der Badewanne, und irgendwer muss die Pappröhren aus der Hecke fischen.

**Dieses Jahr nicht.** Zünde deine Raketen in Rising World:

- **Kostet nichts.** Das gesparte Geld reicht für Raclette. Für viel Raclette.
- **Stinkt nicht.** Null Gramm Feinstaub, garantiert rauchfrei, auch bei Westwind.
- **Alle zehn Finger bleiben dran.** Du brauchst nur einen, und zwar für die Taste F.
- **Der Hund schläft weiter.** Die Lautstärke hat einen Regler. Nachbars Böller haben keinen.
- **Regen ist egal.** Zündet immer, sogar im Juli.
- **Kein Aufräumen am 1. Januar.** Die Kiste ist danach wieder voll. Versuch das mal mit der aus dem Baumarkt.

Und wenn um Mitternacht „FROHES NEUES JAHR“ über deiner Burg steht, schaut wenigstens keiner aufs Handy.

Das Plugin läuft im Einzelspieler und auf Multiplayer-Servern. Entwickelt und getestet mit Rising World 0.9.4.5.

### Was drin ist

- **Raketenbatterie:** eine Holzkiste mit neun Raketen. `/fw` eingeben, hinstellen, F drücken, Show wählen, starten.
- **Fertige Shows:** Willkommen, Silvester (mit Countdown und Jahreszahl), Romantik, Geburtstag (fragt nach dem Namen), Kunterbunt, Weihnachten.
- **25 Effekte:** von der Pfingstrose über Herz, Saturn und Schmetterling bis zum Großen Finale.
- **Schriftzüge am Himmel:** eigener Text, Farben, Verläufe und Größe. Mit Herz, Stern und Smiley, `{name}` und `{jahr}`.
- **Show-Editor:** eigene Shows aus Schriftzügen und Effekten bauen, ausprobieren und speichern. „So geht's“ erklärt die Schritte im Spiel.
- **Zeitplan:** alle 15 oder 30 Minuten, stündlich, alle 2 Stunden oder täglich um 0 Uhr. Beim Countdown fällt die Null genau auf die volle Zeit.
- **Serverweit (nur Admins):** jeder Spieler sieht die Show vor sich am Himmel. Angekündigt wird sie 60 Sekunden vorher im Chat.
- **Schwächere PCs:** „Sparsam“ in den Einstellungen zeigt weniger Beiwerk, jeder stellt das für sich ein.

### Installation

1. `Feuerwerk.zip` herunterladen und den Ordner `Feuerwerk` nach `RisingWorld\Plugins` kopieren, sodass `Plugins\Feuerwerk\Feuerwerk.jar` entsteht. Auf Servern genauso.
2. Spiel oder Server neu starten.
3. Im Chat `/fw` eingeben, die Batterie mit F hinstellen, anschauen und F drücken.

### Rechte

Admins dürfen alles. Unter „Admin“ im Fenster legst du fest:

- wer Batterien aufstellen darf: alle Spieler oder nur einzeln erlaubte
- wie viele Batterien jeder Spieler haben darf (Standard 3)
- ob Spieler an fremden Batterien die dort festgelegte Show starten dürfen

Unter „Alle Batterien“ stehen alle Kisten mit Besitzer, Entfernung und Zeitplan. Du kannst sie von dort bedienen, versetzen oder löschen.

### Die wichtigsten Befehle

| Befehl | Wirkung |
|---|---|
| `/fw` | Batterie aufstellen |
| `/fw fenster` | Fenster ohne Batterie öffnen |
| `/fw show silvester` | Show sofort starten |
| `/fw text FROHES\|FEST` | Text an den Himmel schreiben (`\|` = neue Zeile) |
| `/fw effekt herz` | einzelnen Effekt zünden |
| `/fw alle silvester` | Show für alle Spieler ansagen (nur Admins) |
| `/fw stop` | alles beenden |
| `/fw sparsam` | weniger Beiwerk, nur für dich |

Alles Weitere steht in [ANLEITUNG.txt](docs/ANLEITUNG.txt).

### Update

`Feuerwerk.jar` und die beiden Textdateien ersetzen. Die Ordner `batterien`, `shows`, `spieler` und die Datei `einstellungen.properties` nicht löschen, darin stecken deine Batterien, Shows und Einstellungen.

### Hinweise

Das Feuerwerk enthält Blitze und schnelle Lichtwechsel. Wer darauf empfindlich reagiert, sollte es meiden.

Dieses Plugin wurde mit Hilfe von KI (Claude) erstellt. Es wurde im Einzelspieler und zusammen mit Mitspielern getestet, der Code wurde aber nicht von einem professionellen Entwickler geprüft. Rückmeldungen sind willkommen. Nutzung auf eigene Verantwortung.

### Danke

Die Idee zu diesem Plugin stammt von der Spielerin **SonoBionda**. Sie hat es außerdem im Spiel getestet und mitentwickelt. Vielen Dank dafür!

Guten Rutsch, und bitte trotzdem Abstand halten. Alte Gewohnheit.

SUF

---

## Fireworks 1.00 – English

**It happens every year:** you carry half a month's pay into the DIY store, stand freezing in the street at midnight, and four minutes later it is all over. The next morning your coat smells of sulphur, the dog is still in the bathtub and somebody has to pick cardboard tubes out of the hedge.

**Not this year.** Light your rockets in Rising World:

- **Costs nothing.** Spend the savings on cheese. A lot of cheese.
- **Doesn't stink.** Zero grams of soot, guaranteed smoke-free whichever way the wind blows.
- **You keep all ten fingers.** You only need one, for the F key.
- **The dog sleeps on.** This one has a volume control. The neighbour's bangers don't.
- **Rain doesn't matter.** Lights every time, even in July.
- **No clearing up on 1 January.** The crate is full again afterwards. Try that with the one from the DIY store.

And when "HAPPY NEW YEAR" hangs above your castle at midnight, at least nobody is looking at their phone.

The plugin works in singleplayer and on multiplayer servers. Developed and tested with Rising World 0.9.4.5.

### What's inside

- **Rocket battery:** a wooden crate with nine rockets. Type `/fw`, place it, press F, choose a show, start.
- **Ready-made shows:** Welcome, New Year (with countdown and year), Romance, Birthday (asks for the name), Mixed bag, Christmas.
- **25 effects:** from peony, heart, Saturn and butterfly to the grand finale.
- **Lettering in the sky:** your own text, colours, gradients and size. With heart, star and smiley, `{name}` and `{jahr}` (year).
- **Show editor:** build, try out and save your own shows from lettering and effects. "How to" explains the steps in game.
- **Schedule:** every 15 or 30 minutes, hourly, every 2 hours or daily at midnight. With a countdown, zero falls exactly on the full time.
- **Server-wide (admins only):** every player sees the show in the sky in front of them, announced in the chat 60 seconds before.
- **Weaker PCs:** "Economy" in the settings shows fewer extras, set by each player for themselves.

### Installation

1. Download `Feuerwerk.zip` and copy the `Feuerwerk` folder into `RisingWorld\Plugins`, so that `Plugins\Feuerwerk\Feuerwerk.jar` exists. The same applies to servers.
2. Restart the game or server.
3. Type `/fw` in the chat, place the battery with F, look at it and press F.

### Permissions

Admins can do everything. Under "Admin" in the window you decide:

- who may place batteries: all players or only those you allow
- how many batteries each player may have (3 by default)
- whether players may start the show set at other players' batteries

"All batteries" lists every crate with owner, distance and schedule. You can operate, move or delete them from there.

### Main commands

| Command | Effect |
|---|---|
| `/fw` | place a battery |
| `/fw window` | open the window without a battery |
| `/fw show newyear` | start a show right away |
| `/fw text HAPPY\|PARTY` | write text in the sky (`\|` = new line) |
| `/fw effect heart` | launch a single effect |
| `/fw all newyear` | announce a show for all players (admins only) |
| `/fw stop` | stop everything |
| `/fw economy` | fewer extras, only for you |

Everything else is in [MANUAL.txt](docs/MANUAL.txt).

### Updating

Replace `Feuerwerk.jar` and the two text files. Do not delete the folders `batterien`, `shows` and `spieler` or the file `einstellungen.properties`. They hold your batteries, shows and settings.

### Notes

The fireworks contain flashes and rapid light changes. Avoid them if you are sensitive to these.

This plugin was created with the help of AI (Claude). It has been tested in singleplayer and with other players, but the code has not been reviewed by a professional developer. Feedback is welcome. Use at your own risk.

### Thanks

The idea for this plugin came from the player **SonoBionda**, who also tested it in game and helped develop it. Thank you very much!

Happy New Year, and please keep your distance anyway. Old habit.

SUF

---

## Quellcode / Source code

| Ordner / Folder | Inhalt / Contents |
|---|---|
| `plugin/src/feuerwerk` | Java-Quellcode / Java source code |
| `plugin/resources` | Plugin-Beschreibung, Textur der Kiste, Flaggen / descriptor, crate texture, flags |
| `textur` | Python-Skript für die Textur (aus `plugin` starten) / texture generator (run from `plugin`) |
| `simulator` | Automatischer Test ohne Spiel / automated test without the game |
| `docs` | ANLEITUNG.txt (Deutsch), MANUAL.txt (English) |

**Bauen / Build** (Java 21, `PluginAPI.jar` aus / from `RisingWorld/Data/SDK`, nicht enthalten / not included):

```
javac --release 21 -cp PluginAPI.jar -d build plugin/src/feuerwerk/*.java
cp -r plugin/resources build/
jar cf Feuerwerk.jar -C build .
```

**Testen / Test:** `simulator/run.sh /pfad/zu/PluginAPI.jar`

### OZ Tools

Das Release-Paket `Feuerwerk.zip` enthält genau den Ordner `Feuerwerk` mit einer `Feuerwerk.jar`. Die Version in `plugin.yml` entspricht dem Release-Tag (`v1.00` → `1.00`).
`Feuerwerk.zip` contains exactly the `Feuerwerk` folder with a single `Feuerwerk.jar`. The `plugin.yml` version matches the release tag.

```json
{
  "name": "Feuerwerk",
  "repository": "Suf-Blafos/rw-plugin-feuerwerk",
  "directory": "Feuerwerk",
  "archive": "Feuerwerk.zip",
  "jar": "Feuerwerk.jar"
}
```

## Lizenz / License

[MIT](LICENSE), auch für die selbst erzeugte Textur / including the generated texture.
Der Programmcode wurde mit Hilfe von Claude (KI von Anthropic) erstellt. / The code was created with the help of Claude (AI by Anthropic).
