# Firebase Setup

One Firebase project serves both apps and the verification kit.
Register all three Android package names in the same project:

| App | Package name |
| --- | --- |
| Kiosk | `com.anohini.letter.kiosk` |
| Family | `com.anohini.letter.family` |
| Verification app (`apps/verify`) | `com.anohini.letter.verify` |

## 1. Create the project

1. Open https://console.firebase.google.com and sign in.
2. "Add project" -> name it (e.g. `anohini-letter`) -> Continue.
3. Google Analytics can be off for the hackathon project -> Create project.

## 2. Register the Android apps and get google-services.json

1. On the project overview, click the Android icon to add an app.
2. Enter a package name from the table above. Nickname and SHA-1 are
   optional for now (SHA-1 is needed later for some auth features).
3. Repeat for the other two package names (Project settings -> Your apps ->
   Add app). A single project holds all three.
4. Download `google-services.json` from Project settings -> Your apps.
   The file contains one client entry per package name.
5. Place a copy of that same file in each app module folder:
   - `apps/kiosk/google-services.json`
   - `apps/family/google-services.json`
   - `apps/verify/google-services.json`

   The google-services Gradle plugin picks the client entry that matches
   each module's applicationId. The file is git-ignored by default.

## 3. Enable AI Logic (required)

1. In the console, open "AI Logic" (under Build, or the AI section).
2. "Get started" -> choose the **Gemini Developer API** (free tier is fine)
   and enable it. This turns on the APIs the SDK calls at runtime.

## 4. Enable App Check (required by AI Logic)

1. Build -> App Check -> register each app with **Play Integrity**.
2. For development and judging, debug tokens are accepted: run the app
   once, copy the debug token from Logcat, and add it under App Check ->
   Apps -> Manage debug tokens.

## 5. Create Firestore (for the MVP, after verification)

1. Build -> Firestore Database -> Create database (production mode).
2. Access is via the apps only; security rules are added with the MVP code.

## Verification checklist

- [ ] Project created
- [ ] Three package names registered
- [ ] google-services.json placed in `apps/kiosk/` and `apps/family/`
- [ ] AI Logic enabled (Gemini Developer API)
- [ ] App Check registered (debug token added after first run)
