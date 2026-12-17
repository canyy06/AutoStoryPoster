# Progress

Plan: [docs/PLAN.md](docs/PLAN.md) · Decisions: [DECISIONS.md](DECISIONS.md) · Spec: [AutoStoryPoster_Prompt.md](AutoStoryPoster_Prompt.md)

## How to resume (for the next session)

1. Read this file, then the next unfinished task in `docs/PLAN.md`.
2. Build env: `JAVA_HOME=D:/AndroidStudio/jbr` (JDK 21), SDK in `%LOCALAPPDATA%/Android/Sdk` (`local.properties`).
3. Gate per stage: `./gradlew assembleDebug testDebugUnitTest`, then commit `Aşama N: ...`. Never push.

## Stages

| Stage | Status |
|-------|--------|
| 1. Skeleton | done |
| 2. Video library | done |
| 3. Schedule + alarms | done |
| 4. WhatsApp flow | done |
| 5. Instagram flow | done |
| 6. Graph API skeleton | done |
| 7. Polish + README | done |

All 85 unit tests pass, lint reports no errors; `assembleDebug` builds `app/build/outputs/apk/debug/app-debug.apk`.

## Remaining / not done

- **Instagram API posting**: only the connection test exists. A `MediaHost` (Firebase Storage or Cloudflare R2, owner's choice) and the container/publish calls are still to be written (`graph/Graph.kt`).
- **Not tested on a real phone.** Everything that touches WhatsApp/Instagram screens (selectors, timing) is verified only by unit tests with fake screens. Use the checklist below.
- Screenshots in README are placeholders.
- GitHub user name: package is `io.github.autostoryposter`; change `applicationId`/`namespace` in `app/build.gradle.kts` if you want `io.github.<user>.autostoryposter`.

## Known issues / risks

- Selectors (`automation/Selectors.kt`) are best guesses for current WhatsApp/Instagram TR+EN UIs. If a run says "needs manual sharing", follow README → "Updating the selectors".
- Instagram: success is checked by the story editor closing (its "Yakın Arkadaşlar"/"Close Friends" button disappears). A tap Instagram ignores is retried once after 5 s; if the editor stays open the run says "needs manual sharing". If a future Instagram version drops that button, the check passes without verifying.
- WhatsApp: after the first Send the app waits 3 s for the media editor. If the editor opens slower than that, the editor's Send may be missed; the run then says "needs manual sharing" (never a false ✅). If no editor appears at all, the run waits up to 10 s before finishing.
- If notification permission is off, "With notification" mode cannot tell you it is time to share (Home shows the red warning card).
- The Instagram "Add to story" intent is started from a service, not an Activity; if Instagram refuses that on some versions, leave the Facebook App ID empty to use the plain-share fallback.
- Graph API version is pinned to `v23.0` (`GraphApiClient.BASE_URL`).

## Phone test checklist (step by step)

Before you start: install `app-debug.apk` (copy it to the phone, or `adb install -r app/build/outputs/apk/debug/app-debug.apk`). Have WhatsApp Business (or WhatsApp) and Instagram installed and logged in. Use a test video of 10–20 s.

**A. First launch and permissions**
1. Open AutoStoryPoster → welcome screen appears (Turkish if the phone is Turkish).
2. Type a business name, tap **İzinleri ayarla**.
3. Tap **Aç** for each item and turn it on; come back each time. Every row should get a green tick: Bildirimler, Alarmlar ve hatırlatıcılar, Pil kısıtlaması olmasın, Erişilebilirlik servisi.
4. If accessibility is greyed out / "Kısıtlanmış ayar": follow the blue card (⋮ → Kısıtlanmış ayarlara izin ver), then enable it again.
5. On Xiaomi/Samsung: tap **Aç** on the brand card and set autostart / never sleeping. If it can't open, follow the written steps.
6. Back → **Başla**. Home opens; the red "ayar eksik" card must be gone.

**B. Video library**
7. **Videolar** → **Video ekle** → pick 2–3 videos → progress bar shows, then "3 video eklendi".
8. Thumbnails and durations appear. A video longer than 60 s shows the red WhatsApp warning.
9. ⋮ → **Yeniden adlandır** works. Delete one of the videos in the gallery app → it is still in AutoStoryPoster.

**C. Plan**
10. **Plan** → set the time 2–3 minutes from now, select today, **Video seç** → pick 2, drag ≡ to reorder, tick WhatsApp Business (and/or WhatsApp) and Instagram → **Planı kaydet**.
11. Home shows "Bir sonraki paylaşım: Bugün HH:MM · 2 video · WhatsApp Business + Instagram".

**D. Test mode (nothing is posted)**
12. **Ayarlar** → turn on **Test modu**.
13. Home → **Şimdi paylaş**. WhatsApp opens, "Durumum" gets selected, then it stops before Send; Instagram opens the story editor and stops before "Hikayen". The app comes back.
14. Notification: "WhatsApp Business 🧪 test tamam, son adıma gelindi, Instagram 🧪 …". **Geçmiş** shows the same.
15. If any target says "elle paylaşım gerekiyor": Ayarlar → tap **Sürüm** 5 times → turn on **Ekran ağacını kaydet**, repeat step 13, then collect the files from `files/debug/` (README → "Updating the selectors").

**E. Real post**
16. Turn **Test modu** off. Home → **Şimdi paylaş**. Check that the videos appear in your WhatsApp status (in the chosen order) and Instagram story.
17. The summary notification shows ✅ for each; Home "Bugün" shows ✅.

**F. Scheduled run, "Bildirimli" mode (default)**
18. Plan time = 2 minutes from now, save, wait. At the time a "Paylaşım zamanı geldi!" notification appears.
19. Tap it → the flow runs in front of you → summary notification.

**G. Scheduled run, "Tam otomatik" mode**
20. Ayarlar → **Tam otomatik**. Plan time = 2 minutes from now. Use a phone without a screen lock (or keep it unlocked) and let the screen turn off by itself → at the time the screen turns on and the flow runs.
21. Repeat with the phone **locked** (PIN) → instead of running, the "dokun ve paylaş" notification appears.

**H. Reboot and missed runs**
22. Plan time = 3 minutes from now, switch the phone off before that time and on again after it → after boot the run starts (or the notification appears), same day.
23. Plan a time, switch off, switch on the next day → **Geçmiş** shows "Kaçırıldı".

**I. Pause**
24. Home → turn the plan switch off → "Plan duraklatıldı", nothing happens at the planned time. Turn it back on → the next share is shown again.

**J. Instagram fallback**
25. Ayarlar → clear the Facebook App ID → Test modu → Şimdi paylaş: Instagram's share screen opens and "Hikaye" is picked, then it stops before "Hikayen".
