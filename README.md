# DJ CYBERPANTHER RADIO

100 % werbefreies Android-Radio mit 24/7-Synchronplayer, Live-Schweiz-Verkehr (TomTom Traffic API v5), KI-Moderator (Firebase AI Logic) und Firebase-Admin-Steuerung (`KBDJCYBERPANTHER@gmail.com`).

## Automatischer APK-Build & HTML-Downloadseite (GitHub Actions + GitHub Pages)

Die Workflow-Konfiguration liegt an zwei Stellen im Repository:
- `.github/workflows/build-apk-pages.yml` (aktiver GitHub-Actions-Workflow)
- `ci/build-apk-pages.yml` (Spiegelkopie, falls dein GitHub-Sync versteckte `.github`-Ordner überspringt)

### Einmalige Einrichtung auf GitHub
1. **GitHub Pages aktivieren:** `Settings → Pages → Source: GitHub Actions`.
2. **Optional TomTom-API-Key setzen:** `Settings → Secrets and variables → Actions → New repository secret` mit Name `TOMTOM_API_KEY`.
3. **Falls `.github/workflows/build-apk-pages.yml` auf GitHub noch die alte Version ist:** Öffne `ci/build-apk-pages.yml`, kopiere den Inhalt und füge ihn auf GitHub in `.github/workflows/build-apk-pages.yml` ein.
4. **Build starten:** Im Tab **Actions** den Workflow **Build APK & Deploy Download Page** ausführen (oder neu pushen).

Danach steht die gebaute APK unter **Releases (`latest`)** sowie auf deiner **GitHub-Pages-HTML-Seite** (`docs/index.html`) zum Direktdownload bereit.

### Wichtige Korrekturen im Workflow (v3)
- Installiert **`platforms;android-37.0`** und **`build-tools;37.0.0`** (ohne doppelten Symlink, passend zu AGP 9.1.1).
- Nutzt **`android-actions/setup-android@v4`** (Node 24 / aktuelle `cmdline-tools`) und **`gradle/actions/setup-gradle@v6`** (empfohlen für Gradle 9.3.1).
- Verifiziert den Debug-Keystore automatisch per `keytool` und generiert bei Bedarf einen gültigen Fallback-Keystore.
- Begrenzt Gradle-Speicher für CI-Runner (`-Xmx3g`) und gibt bei Fehlern `--stacktrace` aus.
- Schreibt Release-Notes sicher über Umgebungsvariablen in `/tmp/release-notes.md` und aktualisiert das `latest`-Release ohne Tag-Konflikt.
