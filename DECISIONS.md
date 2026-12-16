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
