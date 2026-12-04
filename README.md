<div align="center">
<img width="1200" height="475" alt="GHBanner" src="https://ai.google.dev/static/site-assets/images/share-ais-513315318.png" />
</div>

# Run and deploy your AI Studio app

This contains everything you need to run your app locally.

View your app in AI Studio: https://ai.studio/apps/94d9161e-421d-471e-8869-877d615228cf

## Run Locally

**Prerequisites:**  [Android Studio](https://developer.android.com/studio)


1. Open Android Studio
2. Select **Open** and choose the directory containing this project
3. Allow Android Studio to fix any incompatibilities as it imports the project.
4. Create a file named `.env` in the project directory and set `GEMINI_API_KEY` in that file to your Gemini API key (see `.env.example` for an example)
5. Remove this line from the app's `build.gradle.kts` file: `signingConfig = signingConfigs.getByName("debugConfig")`
6. Run the app on an emulator or physical device
7. If you have already published your app in AI Studio, please [request upload key reset](https://support.google.com/googleplay/android-developer/answer/9842756#zippy=%2Crequest-an-upload-key-reset) in Google Play Console.

---

## OstoraDz — security & operations notes

**Before publishing the Firestore rules**
1. Create the admin registry entry from the Firebase console: `admins/<your-uid>` (any field). Admins are no longer identified by e-mail.
2. Deploy Cloud Functions (needs the Blaze plan): `cd functions && npm install && cd .. && firebase deploy --only functions,firestore`.
   - `claimTrial`: grants the free trial once per account and per device (written to `trial_grants/{uid}`; rules require it for `TRIAL`).
   - `deleteMyAccount`: deletes user data + the Auth user, removes redeemer name/e-mail from used activation codes, and keeps pseudonymous trial tombstones to prevent a second trial.
   - `consumeAiQuota`: reserves a per-user daily AI allowance transactionally on the server; client Firestore access to usage counters is denied.
   - Set a stable secret before deployment: `firebase functions:secrets:set DEVICE_HASH_SALT`. Keep its value stable; rotating it without migrating tombstones can reset the anti-abuse identifiers.
3. Firebase console → App Check: keep enforcement ON for Firestore, Functions and AI Logic. AI Logic → set a per-user rate limit.
4. Crashlytics/Analytics are disabled in debug builds. Publish `PRIVACY_POLICY_AR.md` at a public URL and declare it in Play Console (Data safety + account deletion).

**Per-tier daily AI quota reservation** (`consumeAiQuota`, `users/{uid}/ai_usage`): 15 / day for FREE/TRIAL, 60 for ACTIVE, 500 for admins. The app calls Firebase AI Logic directly after reserving a quota unit; configure Firebase AI Logic per-user rate limits as an additional safeguard. For strict protection against a modified client calling the model directly without reserving quota, route model requests through a trusted backend instead of exposing direct client generation.

**Tests**
- Unit: `./gradlew testDebugUnitTest`
- Rules: `firebase emulators:exec --only firestore "node --test firestore.test.js"`
