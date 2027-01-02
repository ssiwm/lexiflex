# Google Play Console Compliance & Launch Checklist — LexiFlow B1–C2

**App:** LexiFlow B1–C2 (`com.engapp.lexiflow`)  
**Release:** `v1.51.2` (`versionCode = 60`, `minSdk = 26`, `targetSdk = 36`)  
**Privacy Policy URL:** `https://ssiwm.github.io/lexiflex/privacy-policy.html`  
**Support / Issues URL:** `https://github.com/ssiwm/lexiflex/issues`  
**Support Email (replace before submission):** `[YOUR_SUPPORT_EMAIL]`

> Use the copy-paste answers below directly inside Google Play Console (**Policy and programs → App content** and **Release → Production/Testing**). Every answer matches the verified behavior of the current codebase.

---

## 1. GitHub Pages Activation (Privacy Policy Hosting)

Before filling out Play Console URLs, make sure the policy page is live:

1. Push the repository containing `docs/index.html` and `docs/privacy-policy.html` to GitHub (`main` branch).
2. Open the repository on GitHub → **Settings** → **Pages**.
3. Under **Build and deployment → Source**, choose **Deploy from a branch**.
4. Select branch **`main`** and folder **`/docs`**, then click **Save**.
5. Wait 1–2 minutes for deployment and verify in a browser:
   - `https://ssiwm.github.io/lexiflex/` returns HTTP 200.
   - `https://ssiwm.github.io/lexiflex/privacy-policy.html` returns HTTP 200, loads cleanly on mobile in both light and dark mode, and shows both `#en` and `#pl` sections.
6. Paste `https://ssiwm.github.io/lexiflex/privacy-policy.html` into **Play Console → App content → Privacy policy**.

---

## 2. Data Safety Form (Exact Answers)

LexiFlow has **no developer backend, no accounts, no ads, and no analytics/tracking SDKs**.

| Question | Answer |
| --- | --- |
| Does your app collect or share any of the required user data types? | **Yes — `Financial info → Purchase history` only** *(processed solely by Google Play Billing for the one-time `lexiflow_pro_unlock` purchase and entitlement restoration; zero ads, zero analytics SDKs, zero accounts, and all learning data/recordings/API keys stay locally on device).* |
| Is all of the user data collected by your app encrypted in transit? | **Yes** *(all Google Play Billing traffic and optional user-initiated network traffic enforces HTTPS; `usesCleartextTraffic="false"`).* |
| Do you provide a way for users to request that their data be deleted? | **Optional / No app accounts** *(LexiFlow has no developer accounts; users delete all local data via Clear Storage or uninstall).* |
| Purchase history details | **Collected:** Yes · **Shared:** No · **Processed ephemerally:** No · **Required/Optional:** Optional (only if user buys Pro) · **Purpose:** App functionality. |

### Reviewer / Internal Notes on Optional User-Initiated Transmission
Under Google Play's Data Safety guidance, strictly local on-device storage and direct user-configured BYOK calls are distinct from developer data collection. Document these facts clearly if asked during review:
- **BYOK AI calls (optional):** When a user enters their own API key (Gemini, Claude, OpenAI, or custom HTTPS endpoint) and explicitly taps evaluate/generate, their prompt is sent directly from the device to that provider under the user's own account and key. Keys are stored locally encrypted with Android Keystore `AES/GCM/NoPadding` (256-bit) and excluded from cloud backups (`backup_rules.xml`, `data_extraction_rules.xml`).
- **Online dictionary & UK audio (optional):** Single English words looked up or tapped for native UK playback are sent directly to `https://api.dictionaryapi.dev/api/v2/entries/en/{word}` (and returned public HTTPS MP3 audio URLs are downloaded to local `cacheDir/uk_audio`).
- **Article Reader URL fetch (optional):** User-submitted public `https://` URLs are fetched directly by the device to extract article text locally. Private/localhost/non-HTTPS URLs are blocked.
- **Audio & `RECORD_AUDIO`:** Shadowing recordings (up to 12 s AAC in `cacheDir/shadowing_take.m4a`) stay strictly on-device and are never uploaded by LexiFlow. Voice-to-text dictation uses Android's system `SpeechRecognizer` intent; LexiFlow receives only the transcribed text.

*(Google Play Billing product `lexiflow_pro_unlock` and `billing-ktx:9.2.1` are active in this build; ensure **Data Safety** in Play Console lists **Financial info → Purchase history** as Collected=Yes, Shared=No, Encrypted=Yes, Optional, App functionality. If you ever integrate a developer-hosted backend, crash reporter, analytics SDK, or ad SDK in a future update, you MUST update the Data Safety form and Privacy Policy before publishing.)*

---

## 3. Foreground Service Declaration (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`)

Navigate to **Play Console → App content → Foreground service permissions**.

- **Declared type:** `mediaPlayback` (`android:foregroundServiceType="mediaPlayback"` on `.commute.AudioCommuteService`).
- **Demo Video URL:** `https://ssiwm.github.io/lexiflex/audio_commute_fgs_demo.mp4`
- **Is the foreground service user-initiated?** **Yes** — started only when the user taps **Start** in the **Audio Commute** screen (or interacts with active notification controls).
- **Can the user stop it easily?** **Yes** — from the Audio Commute screen, the persistent notification/MediaSession stop/dismiss action, and automatically after 5 minutes of paused idle time.

### Copy-Paste Justification Text
> LexiFlow B1–C2 includes a hands-free **Audio Commute** learning mode that plays spoken British English vocabulary, phonetics, definitions, and example sentences sequentially while the screen is off or the user is commuting. `AudioCommuteService` uses the `mediaPlayback` foreground service type with a `MediaSession` and media-style notification providing Play/Pause, Previous, Next, Mark Known, Mark Hard, and Stop controls. Playback is strictly user-initiated, holds a partial wake lock only during active playback (with a 30-minute safety cap), and automatically stops when the user dismisses/stops playback or after 5 minutes while paused.

### 20-Second Demo Video Script (for Play Console Upload)
Record your device screen (portrait, no audio secrets/API keys visible) and upload as an unlisted YouTube video or direct file per Play Console instructions:
- **0:00–0:04:** Open LexiFlow B1–C2 → navigate to **Audio Commute** screen.
- **0:04–0:08:** Tap **Start / Play** so the British English vocabulary audio session begins.
- **0:08–0:13:** Pull down the Android notification shade (and/or lock the screen) showing the ongoing **LexiFlow Audio Commute** media notification with artwork, term title, and `Prev / Pause / Next / Known / Hard` buttons.
- **0:13–0:17:** Tap **Next** and **Pause** from the notification shade to confirm live MediaSession control.
- **0:17–0:20:** Swipe/dismiss or tap **Stop** inside the app and show the foreground notification cleanly disappearing.

---

## 4. AI-Generated Content Declaration (BYOK)

Navigate to **Play Console → App content → AI-generated content** (if prompted):
- **Does the app contain or generate AI content?** **Optional / User-initiated (BYOK only).**
- **Copy-paste explanation:**
  > All bundled curriculum content (2,000 B1–C2 entries, 1,580 bespoke entry illustrations, and 24 thematic scene backgrounds = 1,604 bundled WebP artworks) is static and pre-packaged offline. Optional AI features (Writing Lab feedback, Roleplay coaching, dictionary enrichment, extra example sentences, and Art Studio illustrations) work **only** when the user manually configures their own API key (Gemini, Claude, OpenAI, or a custom HTTPS OpenAI-compatible endpoint). LexiFlow does not provide shared/free AI endpoints, does not generate unmoderated public feeds, and does not allow users to publish AI output to other users. All outputs remain private and local on the user's device. Users can report any app issues via `https://github.com/ssiwm/lexiflex/issues`.

---

## 5. Content Rating (IARC) & Target Audience

### IARC Questionnaire Answers
- **Category:** Reference, News, or Educational *(Education)*
- **Violence / Gore:** No
- **Sexuality / Nudity:** No
- **Profanity / Crude Humor:** No *(advanced editorial/idiomatic vocabulary only, non-abusive)*
- **Controlled Substances:** No
- **Gambling / Simulated Gambling:** No
- **User-to-User Interaction / Chat / Sharing:** No *(local-only learning; OS share sheet exports personal JSON backups)*
- **Shares Location:** No
- **Digital Purchases / Loot Boxes:** **Yes — one-time non-consumable in-app unlock (`lexiflow_pro_unlock`, no loot boxes, no subscriptions)** *(after Merchant profile setup in Play Console)*.
- **Expected Result:** **Everyone / PEGI 3–12 / IARC 13+** (note: mark **Target Audience** conservatively below).

### Target Audience & Content
- **Target Age Groups:** **13–15, 16–17, and 18+** (do NOT select under 13, to avoid Families Policy restrictions and match B1–C2 adult/teen exam prep positioning).
- **Could your store listing unintentionally appeal to children?** **No** (B1–C2 vocabulary trainer with clean editorial dark/light aesthetics).

---

## 6. App Access & Ads & Financial Features

- **App Access:** Select **"All functionality is available without special access."**
  - *Optional reviewer note:* All core offline features (2,000 B1–C2 entries, SRS reviews, quizzes, idioms, Polish Traps, Audio Commute, Shadowing, Quick Lookup, and Article Reader with pasted text) work immediately with no account or login. Optional AI features require the user's own BYOK API key.
- **Ads Declaration:** **No, my app does not contain ads.**
- **News Apps:** **No.**
- **COVID-19 / Health / Government / Financial Features:** **None / No.**
- **Advertising ID (`AD_ID`):** **No** (app does not include the `com.google.android.gms.permission.AD_ID` permission or any ad/attribution SDK).

---

## 7. Other Required App Content Declarations

- **Permissions:**
  - `POST_NOTIFICATIONS`: Requested only when the user enables daily review reminders or starts Audio Commute on Android 13+.
  - `RECORD_AUDIO`: Requested in-context when the user uses Shadowing or voice dictation in speaking/Roleplay exercises.
- **16 KB Page Size Compatibility:** Verify via `release-verifier` / AAB contents report — pure Kotlin/Compose/Room/OkHttp apps with `0` native `.so` libraries are inherently 16 KB page-size safe.
- **Third-Party Trademarks:** Confirm zero trademarked third-party brand names appear in app UI, store listing, screenshots, or graphics (`Glass Minimal`, `Neon Pulse`, "British editorial style").

---

## 8. Upload Keystore Creation, Play App Signing & `mapping.txt`

> **NEVER commit `.jks`, `.keystore`, or `keystore.properties` to Git.** Keep the upload keystore and passwords in a secure password manager + encrypted offline backup.

### Step A — Generate Upload Keystore (outside the repository)
Run in PowerShell (adjust path if desired):
```powershell
New-Item -ItemType Directory -Force -Path "$HOME\lexiflow-signing"
keytool -genkeypair -v `
  -keystore "$HOME\lexiflow-signing\lexiflow-upload.jks" `
  -alias lexiflow-upload `
  -keyalg RSA -keysize 2048 -validity 10000
```
*(Or copy `d:\ENGAPP\keystore.properties.example` to `d:\ENGAPP\keystore.properties` — which is gitignored — and fill in your 4 real values, or pass `LEXIFLOW_KEYSTORE_PATH`, `LEXIFLOW_KEYSTORE_PASSWORD`, `LEXIFLOW_KEY_ALIAS`, and `LEXIFLOW_KEY_PASSWORD` via environment variables.)*

### Step B — Build Signed Release AAB
```powershell
.\gradlew.bat bundleRelease --no-daemon
```
Outputs to upload:
- **App Bundle:** `app/build/outputs/bundle/release/app-release.aab`
- **R8 Deobfuscation Mapping:** `app/build/outputs/mapping/release/mapping.txt`

### Step C — Enable Play App Signing
1. In **Play Console → Setup → App integrity → Play App Signing**, accept Google Play App Signing (recommended for all new apps).
2. Google manages the app signing key; your local `.jks` is the **Upload key** (can be reset by Google Support if ever lost, though backing it up saves time).
3. On every release upload, attach `app/build/outputs/mapping/release/mapping.txt` inside **App bundle explorer → Downloads / Deobfuscation file** (so crash stack traces in Android Vitals are readable).

---

## 9. Closed Testing Requirement (New Personal Developer Accounts)

For personal Google Play developer accounts created after **November 13, 2023**:
- You must run a **Closed Testing** track with at least **12 testers** opted in for **14 consecutive days** before applying for Production access.
- Practical tips:
  1. Start with **Internal Testing** first (instant distribution, no review delay).
  2. Create a Google Group or email list of 15–20 real Android testers (buffer above 12 in case someone opts out).
  3. Ask testers to install via the Play Store opt-in link, open LexiFlow several times across the 14 days, and test core flows (onboarding, swipe triage, SRS review, quiz, Audio Commute, Shadowing, Settings → Privacy Policy).
  4. Collect concrete feedback notes before answering the Production Access questionnaire (how testers were recruited, bugs fixed, and feedback applied).

---

## 10. Internal Testing → Pre-Launch Report Checklist

Before promoting `v1.51.2 (build 60)` beyond Internal Testing:
- [ ] Privacy Policy live at `https://ssiwm.github.io/lexiflex/privacy-policy.html` (EN & PL).
- [ ] `[YOUR_SUPPORT_EMAIL]` replaced with a real monitored email in Play Console.
- [ ] Store listing PL & EN pasted and double-checked (`<= 30 / <= 80 / <= 4000 / <= 500` chars).
- [ ] High-res icon (`512x512` RGB PNG) & Feature Graphic (`1024x500` RGB PNG) uploaded.
- [ ] At least 2–8 phone screenshots captured (both dark/light or key screens: Learn/Flashcard, Tracks, Quiz Arena, Audio Commute, Writing Lab, Article Reader) — clean of any third-party trademarks or real API keys.
- [ ] Signed `app-release.aab` uploaded with `mapping.txt` deobfuscation file.
- [ ] Review **Pre-Launch Report** in Play Console (automatically runs on Robo test devices):
  - [ ] Zero crashes or ANRs.
  - [ ] Accessibility / contrast warnings reviewed.
  - [ ] No unintended permissions or cleartext HTTP warnings.
  - [ ] `AudioCommuteService` starts, shows notification, and stops cleanly on Android 14–16.
  - [ ] `RECORD_AUDIO` denial path handled gracefully without crash.
  - [ ] Fresh install seeds all 2,000 B1–C2 entries and 1,580 bespoke entry illustrations + 24 scene backgrounds (1,604 bundled WebP artworks) properly.
  - [ ] Settings → Privacy Policy link opens the browser without crash.
  - [ ] R8 release build preserves JSON backup export/import, widget updates, reminders, and dictionary lookup.
- [ ] Data Safety, Foreground Service (`mediaPlayback` + demo video), Content Rating (IARC), Target Audience (13+), Ads (No), and App Access forms submitted and marked green.
