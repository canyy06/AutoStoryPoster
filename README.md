# AutoStoryPoster

**Post your daily promo videos and photos as WhatsApp status and Instagram story, automatically, at the time you choose.**

AutoStoryPoster is a free, open-source Android app for small businesses (cafés, kiosks, shops…) that share the same promotional videos and photos every day. Add them once, set a plan (time, days, where to share), and the app does the tapping for you every day until you change the plan.

- Simple, large-button interface made for people who are not tech-savvy
- English and Turkish (follows the phone language)
- No account, no server, no ads, no analytics: everything stays on the phone

> **Disclaimer.** AutoStoryPoster is an independent project. It is **not affiliated with, endorsed by, or connected to WhatsApp, Instagram or Meta**. "WhatsApp" and "Instagram" are trademarks of their respective owners. Use it at your own risk and in line with those apps' terms.

## Screenshots

| Home | Videos | Plan | Permissions |
|------|--------|------|-------------|
| _screenshot coming soon_ | _screenshot coming soon_ | _screenshot coming soon_ | _screenshot coming soon_ |

<!-- Put images in docs/screenshots/ and replace the placeholders, e.g. ![Home](docs/screenshots/home.png) -->

## How it works

1. **Videos and photos are copied into the app** (`filesDir/videos/`), so deleting them from the gallery does not break the plan.
2. **One alarm** (`AlarmManager.setExactAndAllowWhileIdle`) is armed for the next run only. After each run, boot, time change or app update, the next one is computed and armed again. A run missed because the phone was off is done later the same day, otherwise recorded as "Missed".
3. At the planned time a **foreground service** starts and, depending on the sharing mode:
   - **With notification (default):** shows "Stories are ready, tap to share". Tapping it runs the flow in front of you.
   - **Fully automatic:** turns the screen on and runs the flow. If the phone is locked, it falls back to the notification.
4. For each target the app opens the **real WhatsApp / Instagram app with a normal Android share intent** (`ACTION_SEND` / Instagram's "Add to story"), and an **Accessibility Service** taps the buttons a person would tap: "My status" → "Send" on WhatsApp, "Your story" on Instagram.
5. Every result is written to **History** (kept 60 days) and summarised in one notification, e.g. "WhatsApp ✅, Instagram ⚠️ needs manual sharing".

**No unofficial WhatsApp API is used.** The app never logs into WhatsApp, never uses WhatsApp Web, Baileys, whatsapp-web.js or similar libraries. It only drives the official apps installed on the phone, the same way a person would.

The accessibility service is limited to `com.whatsapp`, `com.whatsapp.w4b` and `com.instagram.android`, and it **acts only while AutoStoryPoster is running a share task** (max. 90 seconds per task). While you use WhatsApp or Instagram yourself it does nothing.

## Limitations

- **Locked screen:** Android does not let apps unlock the phone. If the phone is locked at the planned time you get a notification and tap it.
- **App UI changes:** buttons are found by their visible text ("Durumum", "My status", "Send", "Your story"…). When WhatsApp or Instagram rename or move a button, a run ends with "needs manual sharing" until [the selectors are updated](#updating-the-selectors).
- **Phone language:** labels are included for Turkish and English. Other languages need extra selectors.
- **WhatsApp video length:** status videos longer than 60 s may be split or WhatsApp may ask you to trim them (the app warns you).
- **Instagram "Add to story"** requires a Facebook App ID (free, see Settings). Without it the app uses the normal share screen and picks "Story".
- **Battery savers** on Xiaomi/Samsung and others can delay or kill the alarm. The permission screen shows the brand-specific setting.
- **Instagram API mode** (background posting) is only a skeleton in this version: connection test works, but posting needs a media host that is not implemented yet.

## Install

Download the latest `AutoStoryPoster-vX.Y.Z-*.apk` from **[Releases](../../releases)** and open it on the phone (allow "Install unknown apps" for your browser/file manager when asked).

### First setup on the phone

1. Open the app, enter your business name (optional) and tap **Set up permissions**.
2. Turn on each item until all are green:
   1. **Notifications**
   2. **Alarms and reminders** (exact alarms)
   3. **No battery restriction** (battery optimisation exemption)
   4. **Accessibility service** → "AutoStoryPoster automatic sharing"
3. **"Restricted setting" on Android 13+:** apps installed from an APK cannot enable accessibility at first. Go to *Settings → Apps → AutoStoryPoster → ⋮ (top right) → Allow restricted settings*, then turn the accessibility service on again.
4. **Xiaomi / Redmi / POCO:** enable *Autostart* and set *Battery saver → No restrictions*. **Samsung:** make sure the app is not in *Sleeping apps / Deep sleeping apps* and add it to *Never sleeping apps*.
5. **Videos** tab → *Add videos*. **Plan** tab → time, days, videos (drag ≡ to order), targets → *Save plan*.
6. In **Settings** turn on **Test mode** and tap **Share now** on Home: the app goes through every screen and stops right before the final "Send"/"Your story" tap. When History shows "Test finished", turn test mode off.

## Build

Requirements: JDK 17+ (Android Studio's bundled JBR works), Android SDK with platform 36.

```bash
./gradlew assembleDebug          # debug APK → app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleRelease        # release APK → app/build/outputs/apk/release/
```

### Signing a release APK

Create a keystore once (keep it safe and **never commit it**):

```bash
keytool -genkeypair -v -keystore release.jks -alias autostoryposter -keyalg RSA -keysize 4096 -validity 10000
```

Then either create `secrets.properties` in the project root (git-ignored):

```properties
SIGNING_STORE_FILE=/absolute/path/to/release.jks
SIGNING_STORE_PASSWORD=...
SIGNING_KEY_ALIAS=autostoryposter
SIGNING_KEY_PASSWORD=...
# optional default for the Instagram "Add to story" intent
FACEBOOK_APP_ID=
```

or set the same names as environment variables. Without them `assembleRelease` produces an **unsigned** APK, which must be signed (e.g. with `apksigner`) before it can be installed.

### GitHub Actions

- `.github/workflows/ci.yml` builds and runs the unit tests on every push and pull request.
- `.github/workflows/release.yml` runs on tags `v*` and uploads the release APK to GitHub Releases. To publish a signed APK, add the repository secrets `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`; otherwise the uploaded APK is unsigned.

```bash
git tag v0.1.0 && git push origin v0.1.0
```

## Updating the selectors

All button labels live in one file: [`app/src/main/java/io/github/autostoryposter/automation/Selectors.kt`](app/src/main/java/io/github/autostoryposter/automation/Selectors.kt).

When a run ends with "needs manual sharing":

1. In **Settings**, tap the version line **5 times** to show *Developer options*, and turn on **Save screen tree**.
2. Turn on **Test mode** and tap **Share now**.
3. Get the dumps from the phone:
   ```bash
   adb shell run-as io.github.autostoryposter ls files/debug
   adb shell run-as io.github.autostoryposter cat files/debug/<file>.txt
   ```
   (`run-as` works on debug builds; on release builds use a debug build for this.)
4. Each line shows `text=… desc=… [clickable]`. Find the button that should have been tapped and add its exact text (Turkish and English) to the right list in `Selectors.kt`. Exact matches win over prefix matches; earlier entries win over later ones.
5. Run the unit tests and open a pull request.

## Instagram API (optional, work in progress)

Settings → Instagram → *Connect Instagram API* stores an Instagram Business account ID and a long-lived access token (encrypted with `EncryptedSharedPreferences`, never logged) and can test the connection. Posting stories through the API needs the video at a public URL first; the `MediaHost` interface in `graph/Graph.kt` is where an uploader (e.g. Firebase Storage or Cloudflare R2) will plug in. Until then, Instagram runs in API mode report "needs manual sharing".

## Project structure

```
app/src/main/java/io/github/autostoryposter/
  automation/   accessibility service, pure state machine (AutomationEngine), Selectors.kt
  data/         Room entities/DAOs, DataStore settings, video & schedule repositories
  graph/        Instagram Graph API skeleton
  permissions/  permission checks, brand-specific battery settings
  scheduling/   next-run calculation, missed-run rule, AlarmManager, receivers
  share/        ShareService (foreground), orchestrator, WhatsApp & Instagram publishers
  ui/           Compose screens
```

Design notes and decisions: [`docs/PLAN.md`](docs/PLAN.md), [`DECISIONS.md`](DECISIONS.md).

## License

[MIT](LICENSE)
