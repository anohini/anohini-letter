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

App Check is enforced for AI Logic: cloud calls without a valid token fail
with `Firebase App Check token is invalid.` Both `apps/kiosk` and `apps/family`
install a provider at startup (`KioskApplication` / `FamilyApplication`):
debug builds use the debug provider, release builds use Play Integrity.

1. Build -> App Check -> register each app with **Play Integrity**. Release
   builds need the app's signing SHA-256 fingerprint added to the app in
   Project settings.
2. Debug builds: run the app once, copy the debug token from logcat
   (`adb logcat -s DebugAppCheckProvider`), and add it under App Check ->
   Apps -> Manage debug tokens **for that app** (kiosk and family each have
   their own token; a reinstall or cleared app data creates a new one).

## 5. Firestore and Anonymous Auth (done)

- Firestore `(default)` database exists in `asia-northeast1`, production mode.
- Authentication -> Sign-in method -> **Anonymous** is enabled. Both apps
  sign in anonymously; the kiosk shows a 6-digit pairing code and the family
  app enters it to join the household (see `docs/decisions.md`).

Data model (enforced by `firebase/firestore.rules`):

| Path | Fields |
| --- | --- |
| `households/{householdId}` | `kioskUid`, `createdAt` |
| `households/{householdId}/members/{uid}` | `role` (`kiosk` / `family`), `joinedAt`, `code` (family only) |
| `households/{householdId}/captions/{captionId}` | `text` (1-280 chars), `source` (`ON_DEVICE` / `IN_CLOUD`), `capturedAt`, `createdAt` (server time). Text only. |
| `households/{householdId}/letters/{day}` | Ano's daily letter, one per day; `day` is `yyyy-MM-dd` (local) and the document id. `text` (1-1000 chars), `day`, `writtenAt`, `sentAt` (server time), `upAt` (the morning time, or null when it went out at 09:00 without a morning), `source` (`ON_DEVICE` / `IN_CLOUD`), `scene` (optional: null, or a map of exactly `place` (1-40 chars), `activity` (1-40 chars), `objects` (list of 0-3 strings, 1-40 chars each) and `timeOfDay` (`morning` / `afternoon` / `evening` / `night`): the moment Ano's illustration draws, written on the kiosk from the finished letter). The kiosk always writes every field (`scene` null when there is no picture). Only the household's kiosk creates or updates (a resend overwrites); members read; no delete. Text only: the day's notes stay on the kiosk. |
| `households/{householdId}/character/main` | The person's illustrated character, made once by the family with the person's consent. `image` (base64 JPEG string, 1-900000 chars), `createdAt` (server time), `createdBy` (the writer's uid), `consent` (must be `true`). Exactly these fields. Family members create, re-make (update) and delete; members (the kiosk too) get; no list; only the `main` document. |
| `households/{householdId}/illustrations/{day}` | Ano's illustration of one letter day, shared by every family phone; `day` is `yyyy-MM-dd` and the document id. `image` (base64 JPEG string, 1-900000 chars), `day`, `createdAt` (server time), `createdBy` (the writer's uid), `source` (`IN_CLOUD` only), `model` (1-60 chars). Exactly these fields. Family members create; the first writer wins (no update); members get and list; no delete. |
| `pairingCodes/{code}` | `householdId`, `createdBy`, `expiresAt` (10 minutes) |

## 6. Deploy security rules

Production mode denies everything until the rules are deployed; until then the
kiosk still captions on screen, but its debug line shows sync errors.
The Firebase CLI is a devDependency in `firebase/`, so no global install is needed.

```
cd firebase
npm install
npx firebase-tools login
npx firebase-tools deploy --only firestore:rules
```

`firebase/.firebaserc` points the deploy at project `aikata-f0cf5`.

## 7. Test security rules (emulator)

The tests run against the Firestore emulator with a `demo-` project ID, so they
never touch the real project. The emulator needs Java 21 on `PATH`:

```
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
cd firebase
npm install
npm run test:rules
```

The emulator listens on `127.0.0.1:8282` (see `firebase/firebase.json`;
8080 is often taken by other tools).

## Verification checklist

- [x] Project created
- [x] Three package names registered
- [x] google-services.json placed in `apps/kiosk/`, `apps/family/`, and `apps/verify/`
- [x] AI Logic enabled (Gemini Developer API)
- [ ] App Check registered (debug token added after first run)
- [x] Firestore created (asia-northeast1, production mode)
- [x] Anonymous Auth enabled
- [ ] Security rules deployed (`firebase/firestore.rules`)
