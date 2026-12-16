# Strangerly

**"Meet someone. Share a moment."**

Strangerly is an Android (Kotlin + Jetpack Compose + Material 3) real-time anonymous stranger chat application backed by Firebase Authentication (Google Sign-In via Credential Manager), Cloud Firestore, Firebase App Check, and Firebase AI Logic (`Firebase.ai` / Gemini).

## Architecture Overview

- **UI & Design System:** Jetpack Compose + Material 3 (`#0B0B12` primary dark surface, `#161622` elevated surface, `#8B5CF6` primary violet accent, `#EC4899` secondary magenta accent, `Inter` typography, 20dp rounded geometry, Late Night Chat Mode, Dark/Light theme, English / Hindi / Hinglish localization).
- **Authentication & Identity Isolation:**
  - Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption` + `GetGoogleIdOption`).
  - Public profiles (`publicProfiles/{uid}`) store only the user's chosen anonymous handle, avatar ID, interests, language, country, optional gender, and online presence—never exposing real name, email, or auth metadata to strangers.
  - 18+ confirmation, community guidelines acceptance, and privacy acceptance are required during onboarding.
- **Atomic Matchmaking (`matchmakingQueue` -> `chatRooms`):**
  - Users enter `matchmakingQueue/{uid}` and run a Firestore `runTransaction` to pair eligible online strangers while prioritizing shared interests and language, excluding self, blocked users, and immediate repeat matches.
  - Optional filters can be relaxed after 15 seconds if the user taps **Expand Search**.
- **Private Chat & Ephemeral Media:**
  - Real-time messaging, typing indicators, read receipts, replies, emoji reactions, message deletion, anti-spam rate limiting, and external link warnings.
  - Consent-gated disappearing photos (camera or Android Photo Picker `PickVisualMedia`, crop/rotate preview, EXIF/GPS stripped JPEG compression, `once` / `5s` / `10s` / `30s` countdown viewer, server-side wipe on expiry or room disconnect).
  - Voice notes up to 60 seconds (`MediaRecorder` + `MediaPlayer` with 1.0x / 1.5x / 2.0x playback speed).
  - Ice Breakers (Firebase AI Logic), Truth or Dare (Safe Mode), and Mystery Question (simultaneous reveal).
- **Mutual Reconnects & Safety:**
  - Private reconnect requests (`connectionRequests/{fromUid}__{toUid}`) cannot be read by recipients unless a reciprocal request exists, preventing one-sided likes from leaking.
  - Mutual reconnects create a persistent `connections/{uidA}__{uidB}` entry with custom private nicknames and a dedicated reconnected chat room.
  - Automated AI safety moderation (text + photos via `Firebase.ai`), user reporting with evidence snapshots, blocking, and a role-restricted Moderation Console (`piyushkdawar00@gmail.com` / `admins/{uid}`) that has zero access to private chat transcripts.

## Configuration Notes

- **Firebase Database:** Bound to the named Firestore database ID configured in `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`), always retrieved via `FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))`.
- **Voice Calls (WebRTC + TURN Relay):** Disabled by default so participant IP addresses are never exposed peer-to-peer. Configure `TURN_SERVER_URL`, `TURN_USERNAME`, and `TURN_CREDENTIAL` in `.env` / AI Studio Secrets before enabling WebRTC relay calls.
- **Strangerly Plus (₹199/month):** Previewed in-app with billing disabled until server-side receipt verification (Razorpay webhooks or Google Play Billing backend validation) is connected.

## Verification Commands

- **Firestore Security Rules Emulator Tests:**
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Android Unit & Robolectric Tests:**
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
