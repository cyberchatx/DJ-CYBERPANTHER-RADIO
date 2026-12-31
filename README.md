# DJ CYBERPANTHER RADIO

100 % werbefreies Android-Radio mit 24/7-Synchronplayer, Live-Schweiz-Verkehr (TomTom Traffic API v5), KI-Moderator (Firebase AI Logic) und Firebase-Admin-Steuerung (`KBDJCYBERPANTHER@gmail.com`).

## Automatischer APK-Build & HTML-Downloadseite (GitHub Actions + GitHub Pages)

Die Workflow-Konfiguration liegt an zwei Stellen im Repository:
- `.github/workflows/build-apk-pages.yml` (aktiver GitHub-Actions-Workflow)
- `ci/build-apk-pages.yml` (Spiegelkopie, falls dein GitHub-Sync versteckte `.github`-Ordner überspringt)

### Einmalige Einrichtung auf GitHub
1. **GitHub Pages aktivieren:** `Settings → Pages → Source: GitHub Actions`.
2. **Optionale GitHub Secrets setzen** (`Settings → Secrets and variables → Actions → New repository secret`):
   - `TOMTOM_API_KEY`: für Live-Verkehrsnachrichten in der Schweiz.
   - `GOOGLE_SERVICES_JSON` (oder `GOOGLE_SERVICES_JSON_BASE64`): Inhalt von `app/google-services.json` (Projekt `dj-cyberpanther-radio`), damit Firebase-Sync, Google-Login & KI-Moderator in der GitHub-APK aktiv sind.
3. **Firebase Console prüfen (für Login mit `KBDJCYBERPANTHER@gmail.com`):**
   - **Authentication → Sign-in method → Google** aktivieren.
   - **Project settings → Android-App (`com.aistudio.cyberpantherradio.vkbxqm`) → SHA-1 hinzufügen:**
     `94:8D:59:C8:B2:59:E8:B3:A3:28:38:AD:DA:77:58:1F:CB:1F:1D:91`
4. **Falls `.github/workflows/build-apk-pages.yml` auf GitHub noch die alte Version ist:** Öffne `ci/build-apk-pages.yml`, kopiere den Inhalt und füge ihn auf GitHub in `.github/workflows/build-apk-pages.yml` ein.
5. **Build starten:** Im Tab **Actions** den Workflow **Build APK & Deploy Download Page** ausführen (oder neu pushen).

Danach steht die gebaute APK unter **Releases (`latest`)** sowie auf deiner **GitHub-Pages-HTML-Seite** (`docs/index.html`) zum Direktdownload bereit.

### Wichtige Korrekturen im Workflow (v4)
- **Kein `gradle-wrapper.jar` nötig:** Installiert Gradle **`9.3.1`** direkt über `gradle/actions/setup-gradle@v6` und fällt automatisch auf `gradle :app:assembleDebug` zurück, falls `gradle-wrapper.jar` im Repo fehlt.
- Unterstützt das optionale Secret **`GOOGLE_SERVICES_JSON`**, falls `app/google-services.json` beim GitHub-Sync ausgelassen wurde.
- Installiert **`platforms;android-37.0`** und **`build-tools;37.0.0`** passend zu AGP 9.1.1 mit **`android-actions/setup-android@v4`**.
- Verifiziert den Debug-Keystore automatisch per `keytool` und generiert bei Bedarf einen gültigen Fallback-Keystore.
- Begrenzt Gradle-Speicher für CI-Runner (`-Xmx3g`) und gibt bei Fehlern `--stacktrace` aus.
- Schreibt Release-Notes sicher über Umgebungsvariablen in `/tmp/release-notes.md` und aktualisiert das `latest`-Release ohne Tag-Konflikt.
