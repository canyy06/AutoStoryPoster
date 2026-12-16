# AutoStoryPoster Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An open-source Android app that stores a business's promo videos once and, on a weekly schedule, posts them as WhatsApp (Business) status and Instagram story through the real apps (share intent + Accessibility Service).

**Architecture:** Single-activity Compose app with manual DI (`AppContainer`). Room holds videos/schedules/history, DataStore holds settings. `AlarmManager` arms only the next run; the alarm starts a foreground `ShareService` that runs `ShareOrchestrator` → one `StoryPublisher` per target. Publishers fire share intents and hand a scripted `AutomationScript` to the Accessibility Service, whose pure `AutomationEngine` decides each click from a `NodeView` tree, so all decision logic is JVM-testable.

**Tech Stack:** Kotlin 2.2.20, AGP 8.13.0, Gradle 8.13, KSP 2.2.20-2.0.4, Compose BOM 2025.10.01 (Material 3), Navigation Compose 2.9.5, Room 2.8.2, DataStore Preferences 1.1.7, security-crypto 1.1.0, OkHttp 4.12.0 (Graph API only), sh.calvin.reorderable 2.5.1, JUnit 4.13.2, kotlinx-coroutines-test.

**Spec:** `AutoStoryPoster_Prompt.md` (repo root). Decisions taken where the spec is open live in `DECISIONS.md`; status in `PROGRESS.md`.

## Global Constraints

- Package `io.github.autostoryposter`, app name **AutoStoryPoster**, single Activity, minSdk 26, compileSdk/targetSdk 36 (newest platform installed locally).
- No business-specific name/logo/number/text anywhere in code or resources. Business name only comes from the user at onboarding.
- NEVER use unofficial WhatsApp libraries. WhatsApp/Instagram are reached only through their real apps (intents + Accessibility).
- No analytics/ads SDKs; no data leaves the device except the Graph API module. No contacts/location/mic permissions.
- Every user-visible string in `res/values/strings.xml` (English) + `res/values-tr/strings.xml` (Turkish). Code, comments, commits, README in English.
- Secrets (tokens, FB App ID, keystores) never committed: `.gitignore` covers `local.properties`, `*.jks`, `*.keystore`, `secrets.properties`. Optional `secrets.properties` → `BuildConfig.DEFAULT_FACEBOOK_APP_ID` (empty default).
- Graph API token stored only in `EncryptedSharedPreferences`, never logged.
- Target packages: `com.whatsapp.w4b`, `com.whatsapp`, `com.instagram.android` (declared in `<queries>`).
- Commit after each stage as `Aşama N: <summary>`; never `git push`. Gate: `gradlew assembleDebug testDebugUnitTest` green.
- Build env: `JAVA_HOME=D:/AndroidStudio/jbr` (JDK 21), SDK `%LOCALAPPDATA%/Android/Sdk`.

## Review Focus

1. **A scheduled video was deleted from the library** → `ScheduleVideo` rows cascade-delete; orchestrator drops missing files; if no files remain, log `FAILED` ("no videos") for each target and launch no app. Test: `ShareOrchestratorTest.noVideos_logsFailedAndPublishesNothing`.
2. **User is using WhatsApp/Instagram normally while the service is enabled** → with no active task the engine never acts. Test: `AutomationEngineTest.noScript_neverClicks` (controller returns no engine → service ignores events).
3. **Schedule with no days, no targets or no videos** → Save button disabled, no alarm armed, Home shows "No upcoming share". Test: `NextRunCalculatorTest.emptyMask_returnsNull`, `ScheduleValidationTest`.
4. **Alarm fires exactly at / slightly after the slot, or clock jumps** → next run is computed strictly after `now`, never re-arming the slot just executed. Test: `NextRunCalculatorTest.nowExactlyAtSlot_returnsNextDay`.
5. **Import of an unreadable URI or a full disk** → that item fails, partial file deleted, other items continue, a snackbar reports the failure count. Test: manual (Stage 2 checklist) since it needs ContentResolver.

---

### Task 1 (Aşama 1): Skeleton

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, gradle wrapper (generated with cached Gradle 8.7: `gradle wrapper --gradle-version 8.13`), `local.properties` (ignored)
- Create: `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`
- Create: `LICENSE` (MIT), `.gitignore`, `.github/workflows/ci.yml`, `.github/workflows/release.yml`, `DECISIONS.md`, `PROGRESS.md`
- Create: `app/src/main/java/io/github/autostoryposter/{AutoStoryApp.kt, AppContainer.kt, MainActivity.kt}`
- Create: `.../data/model/{Target.kt, RunResult.kt}`, `.../data/db/{AppDatabase.kt, Entities.kt, Converters.kt, VideoDao.kt, ScheduleDao.kt, RunLogDao.kt}`
- Create: `.../data/settings/{AppSettings.kt, SettingsRepository.kt}`
- Create: `.../ui/theme/{Theme.kt, Type.kt}`, `.../ui/AppNavHost.kt`, `.../ui/{home,library,schedule,history,settings,onboarding}/*Screen.kt` (placeholders)
- Create: `res/values/strings.xml`, `res/values-tr/strings.xml`, `res/values/themes.xml`, launcher icon (adaptive, vector)
- Test: `app/src/test/java/io/github/autostoryposter/data/ConvertersTest.kt`

**Interfaces (produces):**
- `enum class Target(val packageName: String) { WHATSAPP_BUSINESS("com.whatsapp.w4b"), WHATSAPP("com.whatsapp"), INSTAGRAM("com.instagram.android") }`
- `enum class RunResult { SUCCESS, NEEDS_MANUAL, FAILED, SKIPPED_TEST, MISSED }` (`MISSED` added for the missed-run rule, see DECISIONS)
- Entities: `VideoEntity(id: Long, fileName: String, displayName: String, durationMs: Long, sizeBytes: Long, addedAt: Long)`; `ScheduleEntity(id, name, hour, minute, daysOfWeekMask: Int, enabled: Boolean, targets: Set<Target>)`; `ScheduleVideoEntity(scheduleId, videoId, orderIndex)` PK(scheduleId, videoId), both FKs `CASCADE`; `RunLogEntity(id, scheduleId: Long?, startedAt, finishedAt, target: Target, videoCount, result: RunResult, message: String?)`.
- `Converters`: `Set<Target>` ↔ comma-separated names; enums ↔ name.
- DAOs: `VideoDao.observeAll(): Flow<List<VideoEntity>>`, `insert`, `delete`, `rename(id, name)`, `getByIds`; `ScheduleDao.observeAll()`, `getAll()`, `get(id)`, `upsert(schedule): Long`, `replaceVideos(scheduleId, videoIds: List<Long>)` (@Transaction), `videosFor(scheduleId): List<VideoEntity>` ordered by `orderIndex`, `observeVideoIds(scheduleId)`; `RunLogDao.insert`, `observeRecent()`, `observeSince(t)`, `deleteOlderThan(t)`.
- `AppSettings(businessName, onboardingDone, shareMode: ShareMode{NOTIFY, FULL_AUTO}, instagramMethod: InstagramMethod{INTENT, GRAPH_API}, facebookAppId, testMode, dumpTree, pendingRunAt: Long?, pendingScheduleId: Long?, graphConnected, igUserId)`; `SettingsRepository.settings: Flow<AppSettings>`, `suspend fun current()`, `suspend fun update(transform: (AppSettings) -> AppSettings)`.
- `AppContainer(context)` exposes `db`, `settings`, and later repositories/services; `(context.applicationContext as AutoStoryApp).container`.
- Routes: `home`, `library`, `schedule`, `history`, `settings`, `permissions`, `onboarding`. Bottom bar with Home/Videos/Plan/History/Settings; onboarding shown when `!onboardingDone`.

- [ ] **Step 1:** Write `ConvertersTest`: `targetsRoundTrip` (`setOf(WHATSAPP_BUSINESS, INSTAGRAM)` → string → same set), `emptyTargets_roundTrip`, `unknownName_isIgnored`.
- [ ] **Step 2:** Generate wrapper, write Gradle files and sources; theme with large type (body 18sp, buttons min height 56dp).
- [ ] **Step 3:** CI: `ci.yml` on push/PR → JDK 17 (temurin), `./gradlew assembleDebug testDebugUnitTest`. `release.yml` on tag `v*` → `assembleRelease`; if `KEYSTORE_BASE64` secret exists decode it and pass `SIGNING_*` env vars (read by `app/build.gradle.kts`), else unsigned; upload `app-release*.apk` with `softprops/action-gh-release@v2`.
- [ ] **Step 4:** Run `gradlew assembleDebug testDebugUnitTest` → BUILD SUCCESSFUL.
- [ ] **Step 5:** `git init`, commit `Aşama 1: project skeleton`.

### Task 2 (Aşama 2): Video library

**Files:**
- Create: `.../data/VideoRepository.kt`, `.../data/VideoFiles.kt`, `.../ui/library/{LibraryScreen.kt, LibraryViewModel.kt, VideoThumbnail.kt}`
- Test: `app/src/test/.../data/VideoFilesTest.kt`

**Interfaces:**
- `VideoFiles(baseDir: File)`: `videosDir = filesDir/videos`, `thumbsDir = filesDir/thumbs`; `fun videoFile(fileName): File`, `fun thumbFile(videoId): File`, `fun newFileName(extension: String): String` (`UUID.mp4`), `fun displayNameFrom(original: String?, index: Int): String`.
- `fun isLongForWhatsApp(durationMs: Long): Boolean = durationMs > 60_000`.
- `VideoRepository.observeVideos(): Flow<List<VideoEntity>>`, `suspend fun import(uris: List<Uri>, onProgress: (done: Int, total: Int, fraction: Float) -> Unit): ImportResult(imported: Int, failed: Int)`, `suspend fun delete(video)` (deletes files), `suspend fun rename(id, name)`, `fun file(video): File`.
- Import: copy stream to temp file in `videosDir`, read duration with `MediaMetadataRetriever`, write JPEG thumbnail (`getFrameAtTime(1s)`, scaled ≤ 480px) to `thumbsDir/<id>.jpg`; on any exception delete partial files and count as failed.

- [ ] **Step 1:** Write `VideoFilesTest`: `newFileName_isUniqueMp4`, `displayNameFrom_stripsExtension` (`"promo.mp4"` → `"promo"`), `displayNameFrom_nullUsesIndex` (→ `"Video 3"`), `isLongForWhatsApp` (`60_000` false, `60_001` true).
- [ ] **Step 2:** Implement; `LibraryScreen`: grid (2 columns) of thumbnail, duration `m:ss`, name, ⚠️ long-video label; FAB/big button "Add video" → `PickMultipleVisualMedia(VideoOnly)`; `LinearProgressIndicator` during copy; long-press/menu → rename dialog, delete confirm dialog.
- [ ] **Step 3:** Build + tests green, commit `Aşama 2: video library`.

### Task 3 (Aşama 3): Schedule screen + scheduling

**Files:**
- Create: `.../scheduling/{DaysOfWeek.kt, NextRunCalculator.kt, MissedRunPolicy.kt, AlarmScheduler.kt, AlarmReceiver.kt, SystemEventReceiver.kt}`
- Create: `.../share/{ShareService.kt, Notifications.kt}`, `.../data/ScheduleRepository.kt`, `.../ui/schedule/{ScheduleScreen.kt, ScheduleViewModel.kt}`
- Test: `app/src/test/.../scheduling/{DaysOfWeekTest.kt, NextRunCalculatorTest.kt, MissedRunPolicyTest.kt}`, `.../data/ScheduleValidationTest.kt`

**Interfaces:**
- `object DaysOfWeek { const val EVERY_DAY = 0x7F; fun bit(day: java.time.DayOfWeek): Int /* MONDAY=1 shl 0 … SUNDAY=1 shl 6 */; fun contains(mask: Int, day): Boolean; fun toggle(mask: Int, day): Int; fun of(days: Collection<DayOfWeek>): Int }`
- `object NextRunCalculator { fun next(after: ZonedDateTime, hour: Int, minute: Int, mask: Int): ZonedDateTime?; fun nextAmong(after: ZonedDateTime, schedules: List<ScheduleEntity>): Pair<ScheduleEntity, ZonedDateTime>? }` — strictly after `after`; only `enabled` schedules with non-empty mask, targets and (caller-filtered) videos; scans at most 8 days.
- `object MissedRunPolicy { fun decide(scheduledAt: ZonedDateTime, now: ZonedDateTime): Decision /* RUN_NOW if same local date and now >= scheduledAt, MARK_MISSED if earlier date, NOT_DUE if now < scheduledAt */ }`
- `fun ScheduleEntity.isRunnable(videoCount: Int): Boolean` = mask != 0 && targets.isNotEmpty() && videoCount > 0.
- `AlarmScheduler(context, scheduleRepo, settings)`: `suspend fun reconcile(now = ZonedDateTime.now())` — applies `MissedRunPolicy` to `pendingRunAt` (RUN_NOW → `ShareService.startScheduled(id)`; MARK_MISSED → `RunLog(result = MISSED)` per target), then arms next via `setExactAndAllowWhileIdle(RTC_WAKEUP)` (falls back to `setAndAllowWhileIdle` if `!canScheduleExactAlarms()`), stores `pendingRunAt/pendingScheduleId`; cancels when none.
- `AlarmReceiver` (explicit, not exported): clears pending, starts `ShareService.startScheduled(scheduleId)`, then `reconcile()` via `goAsync()`.
- `SystemEventReceiver`: `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED` → `reconcile()`. Also called from `AutoStoryApp.onCreate` and after Save.
- `ShareService` (foregroundServiceType `specialUse`): `companion fun startScheduled(ctx, scheduleId)`, `fun startNow(ctx, scheduleId)`. Stage 3 body: post "Share time!" notification and stop.
- `Notifications`: channels `share` (low, FGS) and `alerts` (high); `fun foreground(ctx, text)`, `fun shareReady(ctx, scheduleId)`, `fun summary(ctx, text)`, `fun manualNeeded(ctx, text)`.
- `ScheduleRepository`: `observeActive(): Flow<ScheduleWithVideos?>`, `ensureDefault()` (10:00, every day, targets = installed WhatsApp Business/WhatsApp/Instagram, name "Default"), `save(schedule, videoIds)`, `setEnabled(id, enabled)`.

- [ ] **Step 1:** Write tests:
  - `DaysOfWeekTest`: `monday_isBit0`, `sunday_isBit6`, `everyDay_containsAll`, `toggle_addsAndRemoves`.
  - `NextRunCalculatorTest` (zone `Europe/Istanbul`): `beforeSlotToday_returnsToday` (Mon 09:00, 10:00 every day → Mon 10:00), `afterSlotToday_returnsTomorrow`, `nowExactlyAtSlot_returnsNextDay`, `skipsUnselectedDays` (Fri 11:00, mask Mon only → next Mon 10:00), `emptyMask_returnsNull`, `nextAmong_picksEarliestEnabled`, `nextAmong_ignoresDisabled`.
  - `MissedRunPolicyTest`: `sameDayLater_runNow` (sched 10:00, now 14:00 same day), `previousDay_markMissed`, `future_notDue`, `justBeforeMidnight_runNow` (sched 10:00, now 23:59).
  - `ScheduleValidationTest`: `noDays_notRunnable`, `noTargets_notRunnable`, `noVideos_notRunnable`, `complete_runnable`.
- [ ] **Step 2:** Run tests → fail (missing classes).
- [ ] **Step 3:** Implement. `ScheduleScreen`: time picker (Material3 `TimePicker` in dialog), "Every day" chip + 7 `FilterChip`s (Mon…Sun localized), selected-video list with drag handle (`reorderable`) plus "add videos" multi-select dialog, target checkboxes (WhatsApp hidden if not installed), Save (disabled if not runnable) → `save` + `reconcile`.
- [ ] **Step 4:** Manifest: `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, receivers, service with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`.
- [ ] **Step 5:** Build + tests green, commit `Aşama 3: schedule and alarms`.

### Task 4 (Aşama 4): WhatsApp flow

**Files:**
- Create: `.../share/{StoryPublisher.kt, ShareOrchestrator.kt, VideoUris.kt, WhatsAppStatusPublisher.kt}`, `.../data/HistoryRepository.kt`
- Create: `.../automation/{Selectors.kt, NodeView.kt, NodeMatcher.kt, AutomationScript.kt, AutomationEngine.kt, AutomationController.kt, AutomationAccessibilityService.kt, TreeDumper.kt}`
- Create: `res/xml/{file_paths.xml, accessibility_service_config.xml}`, `.../ui/history/{HistoryScreen.kt, HistoryViewModel.kt}`
- Modify: `ShareService.kt` (run orchestrator), `AndroidManifest.xml` (FileProvider, service), settings screen (test mode, dump-tree toggle)
- Test: `app/src/test/.../automation/{NodeMatcherTest.kt, AutomationEngineTest.kt}`, `.../share/ShareOrchestratorTest.kt`

**Interfaces:**
- `interface StoryPublisher { val target: Target; suspend fun publish(videos: List<File>, testMode: Boolean): PublishResult }`; `data class PublishResult(val result: RunResult, val message: String? = null)`.
- `ShareOrchestrator(publishers: Map<Target, StoryPublisher>, log: suspend (RunLogEntity) -> Unit, clock: () -> Long)`: `suspend fun run(scheduleId: Long?, targets: Set<Target>, videos: List<File>, testMode: Boolean): List<Pair<Target, PublishResult>>` — order WHATSAPP_BUSINESS, WHATSAPP, INSTAGRAM; catches exceptions per target as `FAILED`; drops non-existent files; empty → `FAILED` "no videos" for all targets without calling publishers.
- `fun summaryText(results, labels: (Target) -> String, icons: (RunResult) -> String): String` ("WhatsApp ✅, Instagram ⚠️").
- `interface NodeView { val text: String?; val contentDescription: String?; val isClickable: Boolean; val isEnabled: Boolean; val bounds: android.graphics.Rect?/*use own IntRect*/; val children: List<NodeView>; val parent: NodeView? }` — `IntRect(left, top, right, bottom)` own data class so tests run on JVM.
- `object NodeMatcher { fun normalize(s: String): String /* trim, lowercase(Locale.ROOT), collapse spaces */; fun find(root: NodeView, selectors: List<String>): NodeView? /* exact match on text or desc first (in selector order), then startsWith */; fun clickTarget(node: NodeView): NodeView? /* self or nearest clickable ancestor */ }`
- `Selectors` object: `WA_MY_STATUS = listOf("Durumum", "Durum", "My status", "Status")`, `WA_SEND = listOf("Gönder", "Send")`, `IG_YOUR_STORY = listOf("Hikayen", "Hikayene ekle", "Your story", "Your stories", "Add to story")`, `IG_NEXT = listOf("İleri", "Paylaş", "Next", "Share")`, `IG_STORY_TARGET = listOf("Hikaye", "Hikayeler", "Story", "Stories")`, `IG_SHARE_CONFIRM = listOf("Paylaş", "Share")`.
- `sealed interface Step { data class Click(val selectors: List<String>, val timeoutMs: Long, val optional: Boolean = false, val isSend: Boolean = false, val via: List<String> = emptyList()) : Step; data class WaitGone(val selectors: List<String>, val timeoutMs: Long) : Step }`; `data class AutomationScript(val packageName: String, val steps: List<Step>)`.
- `class AutomationEngine(script, testMode, startMs)`: `fun tick(root: NodeView?, nowMs: Long): EngineAction`; `sealed EngineAction { Wait; Click(node: NodeView); Done(PublishResult) }`. Rules: ≥1200 ms settle after each click; `Click` step not found before timeout → optional: skip, else `Done(NEEDS_MANUAL, "selector not found: <first>")`; `isSend && testMode` when found → `Done(SKIPPED_TEST)`; `via` selectors clicked (at most 2 times) when target absent; `WaitGone` timeout → `Done(SUCCESS, "unverified")`, gone → `Done(SUCCESS)`; whole script 90 s cap → `NEEDS_MANUAL`.
- `object AutomationController { val active: StateFlow<ActiveTask?>; suspend fun run(script, testMode, timeoutMs = 90_000): PublishResult; fun isServiceEnabled(ctx): Boolean }` — service ticks `active` engine on events + a 500 ms poll; only when `rootInActiveWindow.packageName == script.packageName`. Click: `performAction(ACTION_CLICK)` on `clickTarget`, else `dispatchGesture` tap at bounds center.
- WhatsApp script: `Click(WA_MY_STATUS, 20s)`, `Click(WA_SEND, 15s, isSend)`, `Click(WA_SEND, 6s, optional, isSend)`, `WaitGone(WA_SEND, 8s)`. Publisher: accessibility off → `NEEDS_MANUAL` (no launch); intent `ACTION_SEND`/`ACTION_SEND_MULTIPLE`, `video/*`, `EXTRA_STREAM`, `ClipData`, `FLAG_GRANT_READ_URI_PERMISSION | FLAG_ACTIVITY_NEW_TASK`, `setPackage`; app not installed → `FAILED`.
- `TreeDumper.dump(root, file)` writes indented `text | desc | clickable` lines to `filesDir/debug/<timestamp>.txt` when `dumpTree`.
- After the orchestrator finishes: log each result, prune logs > 60 days, post summary, relaunch `MainActivity`, `stopSelf()`. Mode handling: scheduled run in NOTIFY mode → `shareReady` notification whose tap opens `MainActivity` with `EXTRA_RUN_SCHEDULE_ID` → `ShareService.startNow`; FULL_AUTO + `isKeyguardLocked` → same notification; FULL_AUTO unlocked → screen wake lock (`SCREEN_BRIGHT_WAKE_LOCK or ACQUIRE_CAUSES_WAKEUP`, 5 min max) + run.

- [ ] **Step 1:** Write tests with an in-memory `FakeNode` tree:
  - `NodeMatcherTest`: `exactBeatsPrefix` ("Durum güncellemeleri" vs "Durumum" with selectors ["Durumum","Durum"] → "Durumum"), `matchesContentDescription`, `caseAndSpaceInsensitive`, `clickTarget_climbsToClickableParent`, `noMatch_returnsNull`.
  - `AutomationEngineTest`: `happyPath_clicksStatusThenSend_thenSuccess`, `testMode_stopsBeforeSend_skippedTest`, `requiredSelectorTimeout_needsManual`, `optionalStepTimeout_isSkipped`, `waitGoneTimeout_unverifiedSuccess`, `noRoot_waits`, `settleDelay_respected`, `viaSelector_clickedWhenTargetMissing`, `globalTimeout_needsManual`.
  - `ShareOrchestratorTest` (fake publishers): `runsTargetsInOrder_whatsAppBeforeInstagram`, `failureInOne_continuesOthers`, `exceptionBecomesFailed`, `noVideos_logsFailedAndPublishesNothing`, `logsOneEntryPerTarget`, `summaryText_format`.
- [ ] **Step 2:** Run → fail. **Step 3:** Implement. History screen: list of logs (date/time, target, count, result icon, message). **Step 4:** Build + tests green, commit `Aşama 4: WhatsApp status flow`.

### Task 5 (Aşama 5): Instagram intent flow + fallback

**Files:** Create `.../share/InstagramIntentPublisher.kt`; Modify `ShareService.kt` wiring, Settings screen (FB App ID field). Test: `.../share/InstagramIntentsTest.kt` (pure builder for decision).

**Interfaces:**
- `object InstagramIntents { fun chooseRoute(facebookAppId: String, addToStoryResolvable: Boolean, sendResolvable: Boolean): Route /* ADD_TO_STORY, SEND_FALLBACK, MANUAL */ }`
- ADD_TO_STORY intent: action `com.instagram.share.ADD_TO_STORY`, `setDataAndType(uri, "video/*")`, extra `source_application` = FB App ID, `setPackage("com.instagram.android")`, grant read. Script: `Click(IG_YOUR_STORY, 25s, isSend, via = IG_NEXT)`, `Click(IG_SHARE_CONFIRM, 5s, optional, isSend)`, `WaitGone(IG_YOUR_STORY, 10s)`.
- SEND_FALLBACK: `ACTION_SEND` single video to package; script prefixed with `Click(IG_STORY_TARGET, 15s)`.
- One video at a time; 4 s pause between; first non-success result stops remaining videos for this target and is returned; message includes `"n/m"`.

- [ ] **Step 1:** `InstagramIntentsTest`: `blankAppId_usesSendFallback`, `appIdButUnresolvable_usesSendFallback`, `appIdResolvable_usesAddToStory`, `nothingResolvable_manual`.
- [ ] **Step 2:** Implement, build + tests green, commit `Aşama 5: Instagram story flow`.

### Task 6 (Aşama 6): Graph API skeleton

**Files:** Create `.../graph/{SecureStore.kt, MediaHost.kt, GraphApiClient.kt, InstagramGraphApiPublisher.kt}`, Settings section UI. Test: `.../graph/GraphApiClientTest.kt` (URL building only).

**Interfaces:**
- `SecureStore(context)`: `var accessToken: String?` via `EncryptedSharedPreferences` (`MasterKey.KeyScheme.AES256_GCM`).
- `interface MediaHost { suspend fun upload(file: File): String /* public URL */ }` — no implementation yet (user decides Firebase vs R2).
- `GraphApiClient(http: OkHttpClient, baseUrl = "https://graph.facebook.com/v21.0")`: `fun testUrl(igUserId): HttpUrl` (fields=id,username, token passed as query only at call time, never logged), `suspend fun testConnection(igUserId, token): Result<String /*username*/>`.
- `InstagramGraphApiPublisher(mediaHost: MediaHost?)`: returns `NEEDS_MANUAL("Media host not configured")` until a `MediaHost` exists. Settings: IG user id, token field (masked), "Test connection" → sets `graphConnected`; "Instagram API" radio disabled until connected, with "Connect" button scrolling to the section.

- [ ] **Step 1:** `GraphApiClientTest`: `testUrl_containsUserIdAndFields`, `testUrl_hasNoToken` (token never in the built preview URL used for logs).
- [ ] **Step 2:** Implement, `INTERNET` permission, build + tests green, commit `Aşama 6: Instagram Graph API skeleton`.

### Task 7 (Aşama 7): Polish

**Files:** Create `.../permissions/{PermissionChecker.kt, OemBatteryHelper.kt}`, `.../ui/permissions/PermissionsScreen.kt`, `.../ui/onboarding/OnboardingScreen.kt` (final), `.../ui/home/{HomeScreen.kt, HomeViewModel.kt}`, `README.md`. Test: `.../permissions/OemBatteryHelperTest.kt`, `.../ui/home/HomeStatusTest.kt`.

**Interfaces:**
- `PermissionChecker(context)`: `fun status(): PermissionStatus(notifications, exactAlarm, batteryExempt, accessibility, oem: Oem?)`, `missingCount`.
- `enum class Oem { XIAOMI, SAMSUNG, OTHER }`; `object OemBatteryHelper { fun detect(manufacturer: String): Oem /* xiaomi/redmi/poco → XIAOMI, samsung → SAMSUNG */; fun settingsIntents(oem): List<Intent> }` (Xiaomi autostart `com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity`; Samsung `com.samsung.android.lool/com.samsung.android.sm.battery.ui.BatteryActivity`, `com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity`); first resolvable is launched, else text instructions.
- `object HomeStatus { fun todayStatus(targets: Set<Target>, todayLogs: List<RunLogEntity>): Map<Target, TodayState> /* latest log per target; none → PENDING */; fun nextRunLabel(next: ZonedDateTime, now: ZonedDateTime): DayLabel /* TODAY, TOMORROW, WEEKDAY */ }`
- Home: red warning card when `missingCount > 0` → Permissions; big status card ("Next share: Tomorrow 10:00, 3 videos, WhatsApp + Instagram"); today's per-target row (✅/⏳/⚠️/❌); big "Share now"; pause/resume `Switch`. Permissions screen: checklist with green tick or "Open", restricted-settings instruction on Android 13+ when accessibility is off.
- Onboarding: business name (optional) + "Set up permissions" → Permissions → `onboardingDone = true`.

- [ ] **Step 1:** Tests: `OemBatteryHelperTest` (`xiaomi`, `Redmi`, `POCO` → XIAOMI; `samsung` → SAMSUNG; `Google` → OTHER); `HomeStatusTest` (`noLogs_allPending`, `latestLogWins`, `tomorrowLabel`, `todayLabel`, `laterThisWeek_weekdayLabel`).
- [ ] **Step 2:** Implement; README (all sections from spec §7); final `PROGRESS.md` with phone test checklist.
- [ ] **Step 3:** Build + tests green, commit `Aşama 7: polish, permissions, README`.
