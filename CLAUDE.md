# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

This repository is developed primarily by Claude Code on the owner's Mac.
This file is the entry point. Read the docs below before writing code.

## What this is

**Anohini Letter** - a Google #BuildHybridAI 2026 hackathon entry.
Home monitoring that sends families *sentences, not camera feeds*: a docked
home terminal captions the room with on-device AI and discards the image;
the family reads a text timeline and sends photos back to the home frame.

## Read these first (in order)

1. `docs/product-spec.md` - concept, users, experience, privacy design, MVP scope
2. `docs/experience.md` - story, personas, promises, Ano (the AI in between); the intent the spec follows
3. `docs/hackathon.md` - official rules, judging criteria, verified platform facts
4. `docs/decisions.md` - every product decision already made, with rationale. **Do not reopen these without asking the owner.**
5. `docs/verification.md` - the current gate: minimal on-device verification on the real device
6. `docs/schedule.md` - calendar-aware schedule to the Dec 1, 07:00 JST deadline
7. `docs/firebase-setup.md` - Firebase project state and setup checklist
8. `docs/design-system.md` - brand tokens and shared components
9. `docs/final-sprint.md` - **the active work order for Nov 26-30 (owner approved the final push)**

## Repository layout

| Path | What |
| --- | --- |
| `apps/kiosk` | Home terminal app (`com.anohini.letter.kiosk`, label "LetterHome") |
| `apps/family` | Family app (`com.anohini.letter.family`, label "Letter") |
| `apps/verify` | Minimal verification app (`com.anohini.letter.verify`, label "Anohini Letter Verify") - proves on-device captioning; not a product app |
| `shared/designsystem` | Material 3 theme on Anohini brand tokens + shared components |
| `shared/core` | Domain models shared by both apps |
| `branding/` | Logo assets copied from the anohini-docs repo (source of truth for brand) |

Module wiring: `kiosk` and `family` depend on both `shared/*` modules; `verify` is
standalone (no shared modules). Every app applies the `google-services` plugin, so an
app module will not build without its local `google-services.json`. All modules:
Kotlin + Jetpack Compose, compileSdk/targetSdk 35, minSdk 26, JVM 17.

## Commands

Gradle wrapper 8.11.1 is committed. The system `java` is JDK 20, which is not
supported; run Gradle with Android Studio's bundled JDK 21:
`export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.
`local.properties` (`sdk.dir=~/Library/Android/sdk`) is git-ignored and local only.

On-device APIs (`InferenceMode`, `OnDeviceConfig`, `OnDeviceModelOption`) live in
package `com.google.firebase.ai` (not `.type`) and require
`@OptIn(PublicPreviewAPI::class)`.

```
./gradlew :apps:kiosk:assembleDebug            # build one app (also :apps:family, :apps:verify)
./gradlew :apps:verify:installDebug            # install on the connected device (Pixel 10 Pro)
adb shell am start -n com.anohini.letter.verify/.MainActivity
adb logcat | grep -i -E 'firebase|aicore'      # inspect inference / App Check output
```

```
./gradlew :apps:kiosk:testDebugUnitTest        # kiosk unit tests (JVM)
./gradlew :apps:family:testDebugUnitTest       # family unit tests (JVM)
./gradlew :apps:kiosk:testDebugUnitTest --tests 'com.anohini.letter.kiosk.SomeTest'
```

Firestore security rules live in `firebase/firestore.rules` with emulator tests in
`firebase/test/` (`node:test` + `@firebase/rules-unit-testing`). The emulator
needs Java 21 on `PATH`:

```
export PATH="$JAVA_HOME/bin:$PATH"             # JAVA_HOME as above
(cd firebase && npm install && npm run test:rules)
```

Rules are deployed by the owner only (`npx firebase-tools deploy --only
firestore:rules` from `firebase/`); see `docs/firebase-setup.md`.

On-device inference only works on real supported hardware in the foreground
(see the triage table in `docs/verification.md`); emulators cannot verify it.

## Working rules

- **All documents, code comments, and UI strings are in English.** No exceptions.
- Never commit production API keys, secrets, or personal data. `google-services.json`
  is git-ignored; the owner places it locally in each app module.
- Dependency versions are pinned in `gradle/libs.versions.toml`. Note:
  `firebase-ai-ondevice` is NOT part of the Firebase BoM; keep its explicit pin.
- The hybrid-inference design in `docs/product-spec.md` section 5 is the core of
  the entry. In particular: images are discarded after captioning, and the
  processing route (`inferenceSource`) is surfaced to the family in the UI.
- Brand source of truth is the sibling repo `~/src/github.com/anohini/anohini-docs`
  (`docs/BRAND.md`, `images/logo/assets/`). Do not invent new brand colors.
- Commit and push as work progresses, in small, working increments.

## Terminology (owner, 2026-12-01)

Use these words the same way in UI strings, docs, the demo film and Devpost text.

| Term | Means | Do not call it |
| --- | --- | --- |
| **note** | One sentence Ano writes about a camera frame during the day ("Miyuki seems to be ..."), with its route patch. Notes stay on the terminal. | letter, report, caption (in user-facing text) |
| **letter** (Ano's letter) | The one message a day: at night the day's notes become a few sentences (written on the device when it can) plus Ano's picture (always drawn in the cloud). Delivered to the Family app in the morning. | picture diary (except once, below), report, summary |
| **Ano's picture** | The illustration in a letter, drawn by Gemini in the cloud from the letter's words and the people's portraits, never from a camera frame. | photo |
| **portrait** | Ano's drawing of one person, made once from their registered photo. | avatar |
| **Home app** / **Family app** | The kiosk app in the parent's home / the app on the family's phones, in the film, docs and Devpost text (app labels: LetterHome / Letter; in-app text says "home terminal"). | - |
| **ON DEVICE** / **ON CLOUD** | The route patch on every note and letter (gold / silver embroidered patch images). A letter's words carry their own route; its picture is always ON CLOUD. | badge colors only |

- "Picture diary" may appear **once** in a piece, as the definition of a letter
  ("Ano's letter is a picture diary of Miyuki's day."); everywhere else say
  "letter".
- Demo family (film, docs, screenshots): **Miyuki** (the grandmother, lives
  alone, has the Home app), **Yuka** (her daughter) and **Kanata** (her
  grandson), both with the Family app. Use their names in narration; "Mom" only
  inside dialogue.

## Current state (2026-11-18)

- On-device verification PASSED on the Pixel 10 Pro (PREVIEW + ONLY_ON_DEVICE,
  also offline); see the Result section of `docs/verification.md`.
- Verified on the device (Pixel 10 Pro as the kiosk, an emulator as a second
  family phone): on-device and cloud captions with route badges; caption tiers
  PREVIEW -> STABLE -> cloud (a failing tier is skipped for 30 minutes; the skip
  list is cleared when the kiosk returns to the front); caption send policy
  (10 min minimum, AI NEW/SAME change check, hourly heartbeat); pairing and
  "Show pairing code" (formerly "Pair another phone"); live family timeline; photo frame from family photos;
  weekly digest (cloud Gemini); registered faces named in on-device captions.
- Firestore rules for photos / notices / digests are deployed.
- Face naming: kiosk menu "Remember a face" / "Forget faces", debug "Import
  sample faces" (reads `/sdcard/Android/data/com.anohini.letter.kiosk/files/faces/*.jpg`).
  Two on-device steps: match on a collage (frame + labelled faces), then caption
  the plain frame with the matched names. Cloud never gets faces or names. Flag
  `FACE_NAMES_ENABLED`. See `docs/decisions.md`.
- Debug builds: kiosk skips screen pinning; tap the kiosk screen (or menu
  "Caption now") to caption immediately.
- App Check is installed in kiosk and family (debug provider in debug builds,
  Play Integrity in release). Each app's debug token (logcat tag
  `DebugAppCheckProvider`) must be registered in the console before cloud AI
  calls work; see `docs/firebase-setup.md` section 4.
- Open: late wake-up notice not yet seen on the device; face-naming accuracy
  not measured; motion thresholds in `MotionConfig` untuned; release build
  (Play Integrity, screen pinning) not yet tried; repo not yet public (needs
  LICENSE and README).
