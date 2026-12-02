# Block Hider

Clientseitiger Fabric-Mod für **Minecraft 26.2**. Blendet einzelne, exakt ausgewählte Blöcke **nur auf deinem Bildschirm** aus. Server und andere Spieler merken nichts, die echte Welt wird nie verändert.

> **Harte Regel:** Es wird immer nur die angeklickte Position (X, Y, Z) versteckt, nie alle Blöcke desselben Typs.

## Bedienung

| Aktion | Standard |
|---|---|
| Block verstecken | **Rechtsklick** auf den Block |
| Liste öffnen, Blöcke wieder einblenden | **H** |
| Rechtsklick-Verstecken an/aus | **K** |
| Anvisierten Block per Zusatztaste verstecken | nicht belegt |

Alle Tasten lassen sich unter *Optionen > Steuerung > Tasten > Block Hider* ändern.

Wichtig: Solange Rechtsklick-Verstecken **an** ist, kannst du mit Rechtsklick weder Blöcke setzen noch Kisten öffnen. Mit **K** schaltest du es aus und wieder ein, in den Mod-Menu-Einstellungen geht das auch.

Ist ein Block schon versteckt, trifft der nächste Rechtsklick den Block dahinter (den, den du siehst). Pro Klick wird genau ein Block versteckt, ein gehaltener Rechtsklick versteckt nicht automatisch weiter.

### Liste (Taste H)
- Alle versteckten Blöcke dieser Welt bzw. dieses Servers mit Blocktyp, Koordinaten und Dimension
- Suche nach Blocktyp, Koordinaten oder Dimension
- **Einblenden** pro Eintrag, **Alle einblenden** (mit Rückfrage)

### Einstellungen (Mod Menu)
- Rechtsklick versteckt Blöcke
- Meldung in der Actionbar
- ESP-Schutz (API)
- Versteckte Blöcke markieren (kleine Partikel)
- Partikel unterdrücken

## Speicherung

- `config/blockhider.json`: Einstellungen
- `config/blockhider/worlds/<welt-oder-server>.json`: versteckte Blöcke, **eine Datei pro Singleplayer-Welt bzw. Server**, darin getrennt pro Dimension
- Nach Relog und Neustart bleiben die Blöcke versteckt, bis du sie einblendest
- Eine defekte Datei führt nie zum Absturz: sie wird als `*.broken-<zeit>` gesichert, der Mod startet leer

## Installation (Spieler)

1. **Fabric Loader 0.20.1 oder neuer** für Minecraft 26.2 installieren (https://fabricmc.net/use/)
2. **Fabric API** `0.161.0+26.2` (oder neuer für 26.2) in den `mods`-Ordner legen
3. Optional: **Mod Menu** `20.0.4` (für 26.2) für den Einstellungsbildschirm
4. `blockhider-1.0.0.jar` in den `mods`-Ordner legen (`.minecraft/mods`)

Java 25 ist für Minecraft 26.2 nötig (der Launcher bringt es mit).

## Jar selbst bauen

Du brauchst **JDK 25**, z. B. Temurin: https://adoptium.net/

```
# Windows
gradlew.bat build

# Linux / macOS
./gradlew build
```

Die fertige Mod liegt danach in `build/libs/blockhider-1.0.0.jar`. Die Datei `blockhider-1.0.0-sources.jar` ist nur der Quellcode, die brauchst du nicht.

Alternativ ohne Installation: Projekt auf GitHub hochladen. Die Datei `.github/workflows/build.yml` baut die Jar automatisch (Reiter *Actions*, Artefakt *Artifacts*).

## Kompatibilität

- **Sodium**: Es gibt einen eigenen Hook für Sodiums Chunk-Mesher (`LevelSlice`). Er greift nur, wenn Sodium installiert ist. Ändert Sodium diese Klasse, bleibt nur dieser Hook wirkungslos, der Rest des Mods läuft weiter.
- **Iris / Embeddium**: nicht geprüft.
- Fabric API: Outline-Unterdrückung über `LevelRenderEvents.BEFORE_BLOCK_OUTLINE`, Rechtsklick über `UseBlockCallback`.

## Block-ESP und API für andere Mods

Der Mod kann einen fremden ESP-Mod nicht zwingen, etwas nicht zu zeichnen. Er bietet eine API, die ESP-Mods freiwillig abfragen können:

```java
import dev.blockhider.api.BlockHiderApi;

// true, wenn die Position versteckt ist UND "ESP-Schutz" aktiv ist
if (BlockHiderApi.shouldSuppressOverlay(pos)) {
    return; // nicht zeichnen
}

// Rohe Abfrage, unabhängig von der Option
BlockHiderApi.isHidden(pos);

// Benachrichtigung, wenn sich die Liste ändert (Client-Thread)
BlockHiderApi.CHANGED.register(() -> myCache.invalidate());
```

Die Abfragen sind thread-sicher, O(1) und erzeugen keinen Müll. Als Gradle-Abhängigkeit reicht die Jar als `compileOnly`-Datei.

Es werden keine Server-Schutzmechanismen umgangen und keine Serverdaten gefälscht. Der Mod ändert ausschließlich, was dein Client zeichnet.

## Bekannte Einschränkungen

- **Blockentities** (Kisten, Schilder, Köpfe, Betten usw.) werden als Block ausgeblendet, ihr Spezialmodell kann aber weiter gezeichnet werden.
- **Kollision und Anvisieren** bleiben wie in der echten Welt. Du kannst gegen einen versteckten Block laufen, und Abbauen oder Platzieren trifft ihn weiterhin. Das ist gewollt, weil die Welt nicht verändert wird.
- Eine Fläche, die nur durch den versteckten Block verdeckt war (z. B. Wasser dahinter), kann kurz nach dem Verstecken noch einen Chunk-Neuaufbau brauchen.
- Partikel: Abbau- und Bruch-Partikel werden unterdrückt, Lauf- und Landepartikel können weiter erscheinen.
- Manche Server verbieten Mods, die Sichtbarkeit verändern. Prüfe vor der Nutzung die Regeln deines Servers.

## Projektstruktur

```
src/main/java/dev/blockhider/
  BlockHiderClient.java      Einstieg, Tasten, Rechtsklick, Outline-Hook
  BlockTargeting.java        findet den sichtbaren Zielblock (überspringt versteckte)
  api/BlockHiderApi.java     öffentliche API für andere Mods
  config/BlockHiderConfig    Einstellungen (JSON)
  storage/HiddenBlockStore   Speicherung pro Welt/Server/Dimension, O(1)-Lookup
  mixin/RenderSectionRegionMixin   Vanilla-Chunk-Mesher
  mixin/SodiumLevelSliceMixin      Sodium-Mesher (optional)
  mixin/ParticleEngineMixin        Partikel (optional)
  gui/                       Liste (H), Einstellungen, Mod-Menu-Einstieg
```

Lizenz: MIT
