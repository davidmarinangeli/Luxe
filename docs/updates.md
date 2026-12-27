# App updates over Wi-Fi

The dock phone updates itself from this repository's GitHub Releases, so it never has to come off
the machine for a new build.

- **GitHub** (`.github/workflows/release.yml`): "Run workflow" in the Actions tab (or pushing a `v…`
  tag) builds the release APK, signed with the same debug key as the Mac, and publishes it as
  release `build-<N>` with the asset `luxe-<N>.apk`. N is the version code: the number of commits.
  People read `0.2.0` instead (N 114; one more per commit). Notes for a version go in `docs/releases/0.2.0.md`.
- **Phone** (`update/Updater.kt`): checks every 4 hours while the app is on screen, and on
  **Cura → Cerca aggiornamenti**. A newer build is downloaded straight away and installed silently
  (the app is device owner) the next time the shelf clock is showing and no shot is running; or
  tap **Installa ora**. The app restarts on the new version with all data kept.
- Cost: nothing. A private repo gets 2,000 free Actions minutes a month; a build takes about 5–8.

## One-time setup

1. **Signing key.** On the Mac, copy the debug keystore that signed the app on the phone:

   ```bash
   base64 -i ~/.android/debug.keystore | pbcopy
   ```

   Add it as repository secret `DEBUG_KEYSTORE` (GitHub → repo → Settings → Secrets and
   variables → Actions → New repository secret). A different key cannot update the installed app,
   and the only way around that is uninstalling, which deletes the shot log.

   Then send the key's fingerprint, so CI can refuse a wrong key before building (it is not a
   secret: every APK shows it):

   ```bash
   keytool -exportcert -keystore ~/.android/debug.keystore -storepass android -alias androiddebugkey | shasum -a 256
   ```

   It goes in `signing-sha256.txt` at the repo root (one line, the hex digest).

2. **Read token for the phone: private repositories only.** This repository is public, so leave the secret `UPDATE_TOKEN`
   unset: whatever is built into a public APK can be read by anyone who downloads it, and the release workflow refuses to
   publish one that carries a key. For a private fork: GitHub → Settings → Developer settings → Personal access
   tokens → Fine-grained tokens → Generate new token:
   - Repository access: *Only select repositories* → `luxe`
   - Permissions: *Contents: Read-only* (Metadata read-only is added by itself)
   - Expiration: the longest offered

   Add it as secret `UPDATE_TOKEN`, and to the Mac's `local.properties` as
   `github.token=github_pat_…` so builds from the Mac have it too.

3. **Gemini key**: not in CI, for the same reason. Type it on the dock (Settings → AI & Dock).

4. **Last install by cable.** The build on the phone has no updater yet. Merge this branch into
   `main`, then on the Mac (with `github.token` in `local.properties`):

   ```bash
   ./gradlew installRelease
   ```

   From then on, releases arrive over Wi-Fi.

## Publishing an update

Merge into `main`, then Actions → **Release** → **Run workflow**. Within 4 hours the dock has it;
for it to be immediate, tap **Cerca aggiornamenti** in Cura.

## Things to know

- **Token expiry.** Each release builds in the token that is in the `UPDATE_TOKEN` secret then. Before
  the token expires, make a new one, put it in the secret and publish a release; the phone picks up
  the new token with that update. Cura shows the expiry date in amber from 30 days before.
  If it lapses anyway, the phone needs one more install by cable.
- **No downgrades.** The phone only installs a higher version code. A build from an older commit
  (or the same commit twice) is ignored; the workflow refuses to release a commit count twice.
- **A failed install is not retried by itself** (for example a wrong signing key): Cura shows the
  reason in amber and **Installa ora** tries again.
- Downloads go to the app's cache and are deleted once the phone is up to date.

## "Firma diversa"

The phone refused build-31 with this (2026-12-11): CI builds 25 and 31 carried two different
certificates (2ef20567… and c79f4990…), so at least one CI build did not use the Mac's key. Until
then the workflow left the keystore in `~/.android/` and relied on AGP finding it there. Now it passes
the file to Gradle (`-Pluxe.keystore`), prints the keystore's fingerprint, fails if it differs from
`signing-sha256.txt`, and publishes only an APK signed with that keystore. To see which key the phone's
app has: `apksigner verify --print-certs` on the APK pulled with `adb shell pm path com.luxe.companion`.
