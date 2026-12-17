# Decisions

Choices made where the spec (`AutoStoryPoster_Prompt.md`) left room, or where a problem could not be solved. Newest at the bottom.

| # | Stage | Decision | Why |
|---|-------|----------|-----|
| 1 | 1 | Manual DI (`AppContainer`) instead of Hilt. | Spec allows either; manual DI has no annotation processing and is easier to follow. |
| 2 | 1 | compileSdk/targetSdk **36**, AGP 8.13, Kotlin 2.2.20, Compose BOM 2025.10.01. | Newest platform installed on the build machine; versions known to work together without the AGP 9 migration. |
| 3 | 1 | Work is committed on `main` of a new local repo; nothing is pushed. | Owner will push to GitHub. |
| 4 | 1 | `RunResult` has an extra value `MISSED`. | Spec §5.1 asks to record "Missed" runs in history; none of the four listed results fits. |
| 5 | 1 | Release signing is read from env vars / `secrets.properties` (`SIGNING_STORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`); if absent the release APK is unsigned. | Spec: "unsigned (or signed from secrets)". |
| 6 | 1 | `jvmToolchain` not used; Java/Kotlin target 17 is set directly. | Build machine only has JDK 21 (Android Studio JBR); toolchain auto-provisioning would fail offline. |
| 7 | 3 | `USE_EXACT_ALARM` is declared next to `SCHEDULE_EXACT_ALARM`. | The APK is sideloaded, not on Play; on Android 13+ this is auto-granted, so shop owners have one setting less to change. If exact alarms are still refused, an inexact alarm is used and the run falls back to the "tap to share" notification. |
| 8 | 3 | Foreground service type `specialUse`. | `shortService` has a 3-minute cap (Instagram videos are posted one by one); `dataSync` is restricted from BOOT_COMPLETED on Android 15. `specialUse` is fine outside Play. |
| 9 | 3 | A slot is "claimed" in DataStore (`lastHandledSlot`) before it runs. | Alarm delivery, boot reconcile and app-start reconcile can race; claiming guarantees a slot never runs twice, also when the clock goes backwards. |
| 10 | 3 | Pausing the plan = `Schedule.enabled = false` (no separate global flag). | Keeps one source of truth; the model already has `enabled`. |
| 11 | 3 | Default plan: 10:00, every day, targets = those of WhatsApp Business / WhatsApp / Instagram that are installed. | Spec default time 10:00; pre-selecting only installed apps avoids failures. |
| 12 | 4 | "Probably posted" is logged as `SUCCESS` with the message "probably posted (could not verify)". | Spec §5.3 asks for a "probably successful" log but the result enum has no such value; the message keeps the distinction visible in History. |
| 13 | 4 | In test mode the run stops at the **first** send-type tap (after "My status" is selected). | WhatsApp may or may not show a media editor after the first "Send"; stopping before any send tap guarantees nothing is posted. |
| 14 | 4 | If the accessibility service is off, publishers return `NEEDS_MANUAL` without opening WhatsApp/Instagram. | Opening the app without automation would leave the user on a half-finished screen; the summary notification tells them to share by hand. |
| 15 | 4 | Technical detail in history (`message`, e.g. "button not found: Durumum") is English and not translated. | It is diagnostic text for updating `Selectors.kt`; the translated result label is shown above it. |
| 16 | 4 | Developer option "Save screen tree" is hidden until the version line in Settings is tapped 5 times. | Spec asks for a hidden option. |
| 17 | 4 | After a run the app is brought back to the front and a single summary notification is shown. | Spec §5.2.4 / §5.4. |
| 18 | 5 | Instagram script has no "Share" confirmation step after "Your story"; success is verified by waiting for the editor to close (usually reported as "probably posted"). | After posting, Instagram returns to the feed, whose posts carry a "Share" button — a confirmation step matching "Share" could tap a random post. |
| 19 | 5 | First non-success Instagram video stops the remaining videos of that run (message "video n/m"). | Continuing after a failed editor would stack screens; the user is told to finish by hand. |
| 20 | 5 | The fallback (plain `ACTION_SEND` → "Story" in Instagram's chooser) is used when the App ID is blank or "Add to story" cannot be resolved; it is not retried after a failed "Add to story" run. | Matches spec §5.3.4 literally and keeps one attempt per video. |
| 21 | 6 | **No `MediaHost` implementation yet** (Firebase Storage vs. Cloudflare R2 left open). | Spec §6 says to ask the owner before choosing. Until one exists, selecting "Instagram API" makes Instagram runs report `NEEDS_MANUAL`. |
| 22 | 6 | Graph API network code is limited to "Test connection" (`GET /{ig-user-id}?fields=id,username`); container create/poll/publish are documented in `Graph.kt` but not written. | Spec §6: "prepare UI and settings, leave network code for later". |
| 23 | 6 | Token is sent as `Authorization: Bearer …` header, never in the URL; Graph API version constant `v23.0`. | Keeps the token out of URLs and any logs. The version must be bumped when Meta retires it. |
| 24 | 6 | Editing the account ID or token resets "connected" and switches the method back to "Through the phone". | A changed token must be re-tested before the API path is trusted. |
| 25 | 7 | The red "settings missing" card counts 4 required items (notifications, exact alarm, battery exemption, accessibility). The brand-specific autostart setting is shown as advice only. | Android offers no API to read Xiaomi/Samsung autostart state. |
| 26 | 7 | Permission screen re-checks on every resume. Notification permission: runtime request first, app notification settings if denied. | Users return from system settings; the ticks must update without restarting. |
| 27 | 7 | Remaining lint warnings (newer dependency versions, `mipmap-anydpi-v26` folder, data-extraction rules) are left as is. | Not errors; upgrading dependencies overnight without a phone to test on is riskier than the warnings. |
| 28 | review | WhatsApp: 3 s settle after the first Send, and a Send button still visible 8 s after the last tap is reported as `NEEDS_MANUAL` (Instagram keeps "probably posted"). | Found in the final self-review: a slow media editor could otherwise produce a false "✅ shared". A false "needs manual" is cheaper than a false success. |
| 29 | review | A "tap to share" notification re-opened from Recents never starts a run. | Android redelivers the original intent from Recents; without the guard an old notification could post again. |
| 30 | after | Photos are supported next to videos in the same library. The kind comes from the file extension (no database change); photos are stored in the same `filesDir/videos/` folder. WhatsApp gets `image/*`, `video/*` or `*/*` for a mixed set; Instagram gets each item with its own type. | Owner asked for photos. No migration means installed copies keep working. |
| 31 | fix | Automation acts only after the target app opens a **new window** (`requireNewWindow`), and Instagram returns to AutoStoryPoster between items. | Bug: only the first item reached Instagram. After video 1 Instagram's feed stayed open; its story tray also says "Hikayen", so video 2's task tapped it at once and logged a false success. If no new window appears the run times out as "needs manual sharing" instead of a false ✅. |
