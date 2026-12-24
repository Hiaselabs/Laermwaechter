<div align="center">

<img src="logo.svg" width="112" height="112" alt="Logo Lärmwächter">

# Lärmwächter

</div>

Android-App, die im Hintergrund die Umgebungslautstärke misst und warnt, wenn es für das Gehör zu
laut wird – ähnlich der Geräusche-App der Apple Watch, aber auf geringen Akkuverbrauch ausgelegt.

## Wie sie Akku spart

Die App hört nicht dauerhaft zu. Sie nimmt alle 30 Sekunden eine halbe Sekunde lang eine Probe,
berechnet daraus den Pegel in dB(A) und schaltet das Mikrofon wieder ab. Dazwischen hält sie den
Prozessor nicht wach; ein exakter Alarm weckt das Telefon für die nächste Probe. Wird es laut
(10 dB unter der Warnschwelle), misst sie automatisch öfter.

Geschätzter Verbrauch (typische Werte, 4500-mAh-Akku, nicht am Gerät gemessen):

| Abstand der Messungen | Mikrofon aktiv | Akku pro Tag |
| --- | --- | --- |
| 30 s (Standard) | ca. 4 % der Zeit | ca. 1–2 % |
| 10 s | ca. 11 % der Zeit | ca. 4 % |
| 5 s (Prozessor bleibt wach) | ca. 22 % der Zeit | ca. 12 % |
| 5 min | unter 1 % der Zeit | ca. 0,1 % |

Die App zeigt die Schätzung für die aktuellen Einstellungen an. Den echten Verbrauch nennt Android
unter Einstellungen → Akku.

## Einstellbar

- Warnschwelle (70–110 dB(A)), wie lange der Lärm anhalten muss (sofort bis 10 min) und die Pause
  zwischen zwei Warnungen
- Vibration, Ton, Warnung bei 100 % Tagesdosis
- Abstand und Dauer der Messungen, „bei Lärm öfter messen“
- Kalibrierung (±20 dB), weil Handy-Mikrofone nicht geeicht sind

## Grenzen

- Die Werte sind eine Näherung. Ohne Kalibrierung sind einige dB Abweichung normal, in der
  Hosentasche misst das Mikrofon weniger, und ab etwa 110 dB übersteuert es.
- Zwischen zwei Messungen hört die App nichts. Ein einzelner Knall kann unbemerkt bleiben;
  anhaltender Lärm wird erkannt.
- Android zeigt bei jeder Messung kurz den grünen Mikrofon-Punkt.
- Nach einem Neustart des Telefons darf die App nicht von selbst starten (Android-Vorgabe für
  Mikrofon-Dienste). Sie zeigt dann eine Benachrichtigung zum Antippen.
- Es wird nichts aufgenommen oder gespeichert. Ins Internet geht die App nur für Updates: Beim Öffnen
  fragt sie GitHub nach der neuesten Version. Messwerte werden nie gesendet.

## Herunterladen und installieren

Fester Download-Link zur neuesten Version (immer dieselbe Adresse):

https://github.com/Hiaselabs/Laermwaechter/releases/latest/download/Laermwaechter.apk

Auf dem Telefon öffnen und die Installation aus unbekannter Quelle erlauben. Der Workflow „Build“
baut bei jedem Push auf main eine neue APK und veröffentlicht sie als Release `v1.0.<Build-Nummer>`. Neue Versionen lassen
sich über die alte installieren, weil alle mit demselben Schlüssel signiert sind.

**Updates in der App:** Gibt es eine neue Version, steht oben „Version X ist da“ mit „Jetzt aktualisieren“
und „Im Browser laden“. Vor dem Installieren prüft die App Paketname, Version und Signatur.

Der Signaturschlüssel liegt nicht im Repo. Der Workflow erzeugt ihn beim ersten Lauf und legt ihn
verschlüsselt im Branch `android-signing` ab, das Passwort steht nur im Repository-Secret
`ANDROID_KEYSTORE_PASSWORD`. Den SHA-256-Fingerabdruck des Schlüssels zeigt jeder Build in seiner
Zusammenfassung, zu jeder APK gibt es eine `.sha256`-Prüfsumme und einen Herkunftsnachweis:
`gh attestation verify Laermwaechter.apk -R Hiaselabs/Laermwaechter`.

**Seit 21.12.2026 neuer Schlüssel:** Der alte lag öffentlich im Repo. Wer eine ältere Version hat,
deinstalliert sie einmal und installiert die neue.

Selbst bauen:

```
./gradlew assembleRelease
```

Die APK liegt danach unter `app/build/outputs/apk/release/app-release.apk`.

Mindestens Android 8.0. Die App nutzt die Berechtigung `USE_EXACT_ALARM`; für eine Veröffentlichung
im Play Store müsste sie durch `SCHEDULE_EXACT_ALARM` ersetzt werden.

## Lizenz

Der Code steht unter der [MIT-Lizenz](LICENSE).
