# Anohini Letter

**In touch, not in sight.** Home monitoring that sends a family words, not camera video.

![In touch, not in sight: the camera image stays home, and one letter a day goes to the family](docs/images/readme-concept.jpg)

An older parent who lives alone will not accept a camera that watches her, and her family
does not want to watch one. Anohini Letter puts **Ano**, an AI that lives in a small home
terminal, between them. The camera is Ano's eyes. When something moves, the phone's own AI
reads one frame and writes one gentle sentence about what seems to be happening, and the
image is discarded. At night Ano writes a short letter about the day on the device. When the
room wakes up in the morning, the family receives that letter: a few sentences with one
small thing worth talking about, and Ano's picture of the day. Ano's letter is a picture
diary of her day. The family reads it, calls, and sends photos back. Ano hangs those photos on the wall of her room on the home screen.

- Demo video: [youtu.be/MqdkGv77nGg](https://youtu.be/MqdkGv77nGg)
- Devpost: [devpost.com/software/anohini-letter](https://devpost.com/software/anohini-letter)

Built for Google #BuildHybridAI 2026 with **Firebase AI Logic hybrid inference**: two apps,
the Home app and the Family app, each native on Android and iOS.

## For judges

### The four criteria, and where to look

| Criterion | In short | Where to look |
| --- | --- | --- |
| Technological Implementation | Camera frames are read on the device whenever it has an on-device model: Gemini Nano through Firebase AI Logic's on-device API on Android, Apple's on-device model on iOS. The cloud is an automatic fallback. Each result records where it ran, and the family sees that route on every sentence. Every AI call is placed on the device or in the cloud for a stated reason. App Check runs in all four apps | [Hybrid inference](#hybrid-inference-with-firebase-ai-logic), [Every AI call](#every-ai-call), [The route badge](#the-route-badge) |
| Design | A complete loop, not a demo of one call: pairing, notes during the day, a letter at night, delivery in the morning, Ano's picture, a call, and photos back to the home screen. The parent operates nothing. Ano's room is a video in felt and embroidery, so the terminal reads as a picture frame, not a camera. The same experience on Android and iOS | [How it works](#how-it-works), [System architecture](#system-architecture) |
| Potential Impact | For a parent living alone, a monitoring camera fails because she refuses to be watched. Words instead of video make monitoring acceptable to her, and the letter gives the family a reason to call. Phones without on-device AI still work through the cloud, and the badge says so | [The idea](#the-idea), [Privacy design](#privacy-design) |
| Quality of the Idea | On-device AI is used for privacy, through an AI mediator: the image of her day stays home whenever the device can manage it. Ano's pictures are drawn from words and consented portraits, never from the camera. Names never reach a cloud model | [The idea](#the-idea), [Why this split](#why-this-split) |

### Submission requirements

| Requirement | Where |
| --- | --- |
| Firebase AI Logic, called at runtime | Android: [`HybridModel.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/HybridModel.kt) builds the on-device and cloud `GenerativeModel`s. iOS: [`GeminiDirectCalls.swift`](apps/ios-kiosk/LetterHome/Caption/GeminiDirectCalls.swift). Image generation: [`GeminiPicturePainter.kt`](apps/family/src/main/java/com/anohini/letter/family/pictures/GeminiPicturePainter.kt) |
| Android with Gemini Nano through Firebase AI Logic | `OnDeviceConfig(mode = ONLY_ON_DEVICE)` in the Android kiosk, verified on a Pixel 10 Pro, offline too ([`docs/verification.md`](docs/verification.md)) |
| iOS with Apple's Foundation Models and Firebase AI Logic | The iOS kiosk uses Apple's on-device model where it is available, and Gemini through Firebase AI Logic otherwise ([call 9](#every-ai-call)) |
| App Check | All four apps, before any Firebase call ([App Check](#app-check)) |
| Open-source license | Apache-2.0 ([`LICENSE`](LICENSE)) |
| Demo video in English, 3 minutes or less | [youtu.be/MqdkGv77nGg](https://youtu.be/MqdkGv77nGg) |
| What was built during the period | [Built during the hackathon](#built-during-the-hackathon) |

## The idea

**The problem.** Monitoring cameras fail socially. The parent does not want to be watched,
and the family does not want to watch. So the camera is refused, and the family is left
worrying about whether she is up and how her day went.

**An AI in between.** Anohini Letter puts Ano between them. Ano lives in a home terminal, a
phone on a stand in the living room, and the camera is only her eyes. What the family gets
is what Ano writes: a few kind words, never the image. On-device AI makes this possible. The
image of the parent's day is read by the phone's own model and stays in the room whenever
the hardware allows.

**A letter, not a feed.** One letter a day, written at night and delivered in the morning,
ends with one small thing worth talking about. It is not a feed to check but a reason to
call, and the product is meant to end in that call, or a visit.

**Who it is for.**

- **The parent living alone.** An older adult who will not accept a camera that watches her.
  She operates nothing. She sees family photos and words, a greeting, and "Ano told your
  family." after a note goes out, never Ano's notes about her.
- **The family.** Adult children and grandchildren living elsewhere. They want to know in a
  few seconds that she is up and how her day went, and they want a reason to call. There are
  no read receipts and no reminders to send, call or open the app.

## How it works

![A day with Ano: notes on the device, one letter at night, sent when the room wakes, the family reads and calls, and photos go back to Ano's wall](docs/images/readme-day.jpg)

### A day with Ano

1. **Day.** Motion detection on the camera's brightness (no AI) wakes the pipeline. At most
   once every 5 minutes Ano reads a frame and writes a note, for example "Someone seems to be
   watering the plants by the window." Then the frame is dropped. Every note is kept on the
   kiosk. A note is sent to the family only when it says something new: an AI NEW/SAME
   check against the last note sent, at least 10 minutes after it, plus an hourly
   heartbeat.
2. **Night.** Night in Ano's room follows the room's light, not the clock. Once the room has
   been dark for 10 minutes after 19:00 (or at 23:30 if it never goes dark), Ano writes one
   letter of 3 to 5 sentences from the day's notes, on the device. The notes are then
   deleted. The same model also describes one calm moment of the letter as a small JSON
   scene for Ano's illustration.
3. **Morning.** When the room turns light again (from 04:00 the next day), the kiosk sends
   the letter along with the time she got up. If the room is still dark at 09:00, the letter
   goes out anyway. If no movement has been seen since 04:00 by 09:00, the kiosk also writes
   a **late wake-up notice**. That notice is a fixed rule, not an AI judgment
   ([`LateWakeUpRule.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/notice/LateWakeUpRule.kt)).
4. **Family.** Each home gets a felt card. It shows today's letter with its route badge,
   **Ano's picture** in the letter, the wake-up time, and "Call Mom". The
   first family phone that opens the new letter has Gemini draw the picture in the cloud,
   from the scene's words and the portraits of the people it names, never from the camera.
   Every family phone then shows the same picture. Opening a card shows the day's notable
   moments, the photo on her frame now, and the weekly digest. A notice appears as a red
   strip with a call button.
5. **Back home.** The family sends a photo with up to 80 characters of words. Ano carries it
   in and hangs it on the wall frame in her room, with the words on a felt card. Every 5 to
   10 minutes she swaps it for the next photo.

On the kiosk, Ano's state is shown by her motion, not by text. She writes while a note is
being written, posts the morning letter into her mailbox, and Nihi the postal cat comes to
collect it. The kiosk never shows Ano's notes about the person. It shows only words meant
for her: family words, a greeting, and "Ano told your family."

**A home's people.** Each home keeps one list of up to 4 people, shared by the kiosk and the
family phones. A person is added on the kiosk ("People" in the menu: a name and one live
camera shot) or in the family app (the home's settings: a name and a photo taken or chosen).
Consent is given at the photo, and both screens say so in small text. The photo is used
twice. The Android kiosk crops it to a 256 px face with ML Kit face detection on the device,
and the on-device model then names that person in notes ("Miyuki seems to be ..."). Face
naming is off on iOS. Ano also draws the person's portrait from the photo in the cloud, and
that portrait is how they appear in Ano's daily pictures. A person card shows the photo
beside the portrait, with "Draw again" and "Forget" (kiosk) or "Remove" (family).

## System architecture

![System architecture: the Home app sends words only to Firebase; the Family app reads letters and sends photos; Gemini in the cloud draws pictures and writes the digest](docs/images/readme-architecture.jpg)

Four apps share one Firebase project, one Firestore schema and one set of security rules, so
either family app pairs with either kiosk.

| App | Platform | Path | Role |
| --- | --- | --- | --- |
| LetterHome (kiosk) | Android | [`apps/kiosk`](apps/kiosk) | The home terminal: Ano's room (a video), the camera pipeline, on-device captions, the daily letter, face naming |
| LetterHome for iOS (kiosk) | iOS | [`apps/ios-kiosk`](apps/ios-kiosk) | The same terminal on iPhone: Apple's on-device model through Foundation Models, with Gemini in the cloud |
| Letter (family) | Android | [`apps/family`](apps/family) | Several homes at a glance, Ano's letters and pictures, Call, sending photos, the weekly digest |
| Letter for iOS (family) | iOS | [`apps/ios-family`](apps/ios-family) | The same family app on iPhone |

There is also [`apps/verify`](apps/verify), a minimal Android app that proved on-device
captioning on the Pixel 10 Pro, offline too ([`docs/verification.md`](docs/verification.md)).
It is not part of the product.

What a home shares, under `households/{householdId}/` in Firestore
([`firebase/firestore.rules`](firebase/firestore.rules)):

| Collection | Written by | What it holds |
| --- | --- | --- |
| `captions` | The kiosk | Notable moments: one sentence, its time and route. Never an image |
| `letters` | The kiosk | One letter a day: text, route, wake-up time and the scene for Ano's picture |
| `notices` | The kiosk | The late wake-up notice |
| `photos` | Family phones | Family photos with words, for Ano's wall |
| `people`, `portraits` | The kiosk or a family phone | A home's people: the photo given with the person's OK, and Ano's portrait of them |
| `illustrations` | A family phone | Ano's picture for a letter, drawn in the cloud |
| `digests` | A family phone | The weekly digest, written in the cloud |

## Hybrid inference with Firebase AI Logic

![Hybrid inference: a camera frame goes to the on-device model when there is one, otherwise to Gemini 2.5 Flash in the cloud; either way one sentence comes out, the frame is discarded, and the family sees the route](docs/images/readme-hybrid.jpg)

The routing rule is simple. Anything that sees a camera image runs on the home terminal
whenever the terminal can do it. The cloud handles only two kinds of work: what on-device
models cannot do (drawing pictures, reading a week of long context), and the captions of
terminals that have no on-device model. Every result records which side produced it, and
the family sees that route.

### At a glance

| Work | Where | Model | Why |
| --- | --- | --- | --- |
| Motion detection | Device, no AI | None | Always-on work must not depend on AI quotas |
| Caption a camera frame | Device first, cloud fallback | Gemini Nano (PREVIEW, then STABLE) or Apple's on-device model; cloud `gemini-2.5-flash` | The image stays in the room whenever the hardware allows |
| Match registered faces (Android) | Device only | Gemini Nano on a collage of the frame and labelled faces | Faces and names never go to the cloud for captions |
| NEW/SAME change check | Device first, cloud fallback | Same tiers, text only (iOS without an on-device model: Apple Vision) | Fewer sends. On iOS, a frame goes to the cloud only when the scene changed |
| Daily letter and its scene | Device first, cloud fallback | Same tiers, text only. The cloud gets "someone" for every name | The day's notes never leave the terminal, only the letter |
| Portraits and Ano's daily picture | Cloud | `gemini-2.5-flash-image` | On-device models produce text only |
| Weekly digest | Cloud | `gemini-2.5-flash` | A week of notes is long context (on-device requests are about 4,000 tokens) |

### Every AI call

| # | Call | Runs on | Model and route | Fallback | What leaves the device | Code |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Caption a camera frame (Android kiosk) | Kiosk | Gemini Nano through Firebase AI Logic's on-device API: `OnDeviceConfig(mode = ONLY_ON_DEVICE, modelOption = PREVIEW)`, then the same with `STABLE` | Cloud `gemini-2.5-flash` (`ONLY_IN_CLOUD`). A failing on-device tier is skipped for 30 minutes | On device: only the one-sentence caption (text, to Firestore). Cloud fallback: the downscaled frame and the prompt, for that one call | [`HybridModel.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/HybridModel.kt), [`FirebaseCaptionEngine.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/FirebaseCaptionEngine.kt) |
| 2 | Match registered faces (Android kiosk) | Kiosk only | The same on-device model gets a collage: the frame on top, a strip of labelled face tiles below. It is asked only which of these people are in the top photo. The caption is then written from the plain frame, with the matched names given as text | None. If matching fails, the caption has no names | Nothing. The cloud tier always gets the plain frame and the standard prompt, never faces or names | [`FaceCollage.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/FaceCollage.kt), [`FaceMatch.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/FaceMatch.kt) |
| 3 | NEW/SAME change check (Android kiosk) | Kiosk | Same tiers as captions, text only: the last caption sent vs the new one | Cloud tier. If the check fails, the caption is sent anyway (fail-open) | Cloud tier only: the two caption texts, with every registered name replaced by "someone". Two captions that differ only in which registered person they name count as NEW without asking any model | [`FirebaseTextModel.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/FirebaseTextModel.kt), [`ChangeCheck.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/pipeline/ChangeCheck.kt) |
| 4 | Daily letter (both kiosks) | Kiosk | Android: same tiers. iOS: Apple's on-device model where available. Text only, the day's notes in | Cloud `gemini-2.5-flash` | Only the finished letter, never the notes. Cloud fallback: the notes, with every registered name replaced by "someone" | [`FirebaseLetterAuthor.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/letter/FirebaseLetterAuthor.kt), [`ModelAuthors.swift`](apps/ios-kiosk/KioskCore/Sources/KioskCore/Letter/ModelAuthors.swift) |
| 5 | Scene for Ano's picture (both kiosks) | Kiosk | Same route as the letter. The finished letter goes in. Out comes strict JSON: `place`, `activity`, `objects` (0-3), `timeOfDay`, and from the Android on-device tiers only, `people` (0-3 registered names in the moment). Plain code then checks it against the letter, the registered names and the privacy rules | Cloud `gemini-2.5-flash`, which gets the letter with every registered name replaced by "someone"; its scene never has people. An invalid answer means no scene, never a retry in the cloud | The scene (four short fields, plus up to 3 registered names) goes with the letter | [`FirebaseSceneAuthor.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/letter/FirebaseSceneAuthor.kt), [`SceneText.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/letter/SceneText.kt) |
| 6 | A person's portrait (kiosk and family apps) | Cloud | `gemini-2.5-flash-image` through Firebase AI Logic (`ONLY_IN_CLOUD` on Android), image in, image out, square. Drawn when a person is added (on the kiosk or a family phone), at kiosk start for anyone without one, and on "Draw again" | None (on-device models produce text only). The card says "Couldn't draw the picture now." and "Draw again" stays | The photo the person agreed to (upright, no EXIF, long edge at most 768 px) and the fixed character template. Never the name. The photo is stored for the home in `people/{id}` and the drawing in `portraits/{id}` | [`PeopleSync.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/people/PeopleSync.kt), [`GeminiPortraitPainter.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/pictures/GeminiPortraitPainter.kt), [`PeopleFlow.kt`](apps/family/src/main/java/com/anohini/letter/family/people/PeopleFlow.kt), [`GeminiPicturePainter.kt`](apps/family/src/main/java/com/anohini/letter/family/pictures/GeminiPicturePainter.kt), [`GeminiPicturePainter.swift`](apps/ios-family/LetterFamily/Pictures/GeminiPicturePainter.swift), [`GeminiPortraitPainter.swift`](apps/ios-kiosk/LetterHome/People/GeminiPortraitPainter.swift) |
| 7 | Ano's daily picture (family apps) | Cloud | `gemini-2.5-flash-image`: the portraits of the people the scene names (0-3, in its order), then a fixed style template and the checked scene. A scene naming nobody is drawn with no people | None. That day has no picture | The template, the scene fields and those portraits. No names, no letter text, no notes, no camera image | [`DailyPictureFlow.kt`](apps/family/src/main/java/com/anohini/letter/family/pictures/DailyPictureFlow.kt), [`PicturePrompt.kt`](apps/family/src/main/java/com/anohini/letter/family/pictures/PicturePrompt.kt) |
| 8 | Weekly digest (family apps) | Cloud | `gemini-2.5-flash` (`ONLY_IN_CLOUD` on Android), on request. A week of notes is long context | None | The week's captions that were already sent to the family (text) | [`GeminiDigestWriter.kt`](apps/family/src/main/java/com/anohini/letter/family/digest/GeminiDigestWriter.kt), [`GeminiDigestWriter.swift`](apps/ios-family/LetterFamily/Digest/GeminiDigestWriter.swift) |
| 9 | Caption a camera frame (iOS kiosk) | Kiosk | On iOS 27+, when Apple Intelligence is available and the model accepts images: Apple's on-device model through the Foundation Models framework (`LanguageModelSession`, frame as an image attachment) | Gemini `gemini-2.5-flash` through Firebase AI Logic's `GeminiLanguageModel`, behind the same Foundation Models session API. On iOS 18-26: Firebase AI Logic `GenerativeModel`. A failing on-device model is skipped for 30 minutes | As on Android | [`CaptionRoute.swift`](apps/ios-kiosk/KioskCore/Sources/KioskCore/Caption/CaptionRoute.swift), [`FoundationModelsCalls.swift`](apps/ios-kiosk/LetterHome/Caption/FoundationModelsCalls.swift), [`GeminiDirectCalls.swift`](apps/ios-kiosk/LetterHome/Caption/GeminiDirectCalls.swift) |
| 10 | Change check (iOS kiosk) | Kiosk | With Apple's on-device model: the text NEW/SAME check (on-device first, then Gemini). Without it: Apple Vision on the phone, before any caption. Vision compares this frame with the frame of the last sent caption: feature-print distance, people count and posture | Cloud tier for the text check only. Vision never needs one | With Vision, a frame goes to the cloud only when the scene has changed. Only the last feature print and counts are kept, in memory | [`VisionSceneGate.swift`](apps/ios-kiosk/LetterHome/Caption/VisionSceneGate.swift), [`FirebaseTextModel.swift`](apps/ios-kiosk/LetterHome/Caption/FirebaseTextModel.swift) |
| 11 | Verification (`apps/verify`) | Android | `PREVIEW` or `STABLE` with `ONLY_ON_DEVICE`. Shows `inferenceSource` and latency | None | Nothing | [`MainActivity.kt`](apps/verify/src/main/java/com/anohini/letter/verify/MainActivity.kt) |

How the Android tiers work: [`HybridModels`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/HybridModel.kt)
builds three Firebase AI Logic `GenerativeModel`s: on-device PREVIEW, on-device STABLE, and
cloud. It tries them in order and the first success wins. The tiers are explicit instead of
one `PREFER_ON_DEVICE` model because the PREVIEW model sometimes failed on the Pixel while
STABLE still worked, so STABLE gets a turn before the cloud
([`docs/decisions.md`](docs/decisions.md)).

All kiosk calls share one 30-minute cooldown
([`TierCooldown.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/pipeline/TierCooldown.kt)),
so captions, the change check and the letter always take the same route. Gemini Nano runs
only while the app is in front. A failure caused by the app being in the background does not
count toward the cooldown, and the cooldown is cleared when the kiosk comes back to the
front. A `privacyFirst` flag in `CaptionEngineConfig` removes the cloud tier completely; it
is off in this build. On-device APIs are an experimental public preview
(`@OptIn(PublicPreviewAPI::class)`). The pinned versions are `firebase-ai` 18.2.0,
`firebase-ai-ondevice` 16.0.0-beta08 and firebase-ios-sdk 13.2.0 (`FirebaseAILogic`).

### The route badge

Every caption and letter is stored with `source` = `ON_DEVICE` or `IN_CLOUD`:

- **Android:** the value comes from the Firebase AI Logic response's `inferenceSource`.
  Anything that is not a confirmed on-device result is shown as cloud
  ([`CaptionSourceMapping.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/CaptionSourceMapping.kt)).
- **iOS:** the value comes from the model that answered.

The family apps show the route on every letter and note as an embroidered patch: gold
**ON DEVICE** or silver **ON CLOUD**. Each home card is stitched in the letter's colour. Ano's
pictures and the digest always carry the silver patch. The kiosk shows the route of Ano's
last note under the clock, so the person at home can see it too.

### App Check

App Check is required for Firebase AI Logic and is installed before any Firebase call in all
four apps:

- **Debug builds:** the debug provider. Each install's token must be registered in the
  console.
- **Release builds, Android:** Play Integrity
  ([kiosk](apps/kiosk/src/release/java/com/anohini/letter/kiosk/AppCheckSetup.kt),
  [family](apps/family/src/release/java/com/anohini/letter/family/AppCheckSetup.kt)).
- **Release builds, iOS:** App Attest, with DeviceCheck where App Attest is unsupported
  ([`FirebaseSetup.swift`](apps/ios-kiosk/LetterHome/Firebase/FirebaseSetup.swift)).

### Images

- Camera frames exist only in memory for one call. They are never written to disk, never
  stored in Firebase, and never shown to the family.
- On the on-device route, a frame never leaves the terminal.
- On the cloud route (terminals without on-device AI), the downscaled frame goes to Gemini
  for that single caption and is then dropped.
- The one camera shot that is kept is the kiosk's "Add a person" shot, taken with the
  person's OK. It becomes that person's face photo, as described in the privacy design below.

### Why this split

- **Privacy:** the image is the sensitive part, so it stays in the room whenever the
  hardware allows. The on-device route was verified on a Pixel 10 Pro in airplane mode
  ([`docs/verification.md`](docs/verification.md)).
- **Offline and cost:** captioning every few minutes, all day, needs no network and no
  per-call cloud cost on capable hardware.
- **Reach:** a terminal without on-device AI still works through the cloud, and the badge
  says so.
- **Cloud where it is needed:** on-device models produce text only, which rules out
  pictures. They are also limited to about 4,000 tokens per request, which rules out a
  week of notes.
- **Form factor:** Gemini Nano runs only for the foreground app. A docked terminal that is
  always in front fits that constraint.

## Privacy design

From the promises in [`docs/experience.md`](docs/experience.md), as built:

- **No camera image is kept and the route is always shown.** Gold means on the device,
  silver means the cloud.
- **Notes stay on the terminal.** All of the day's notes live only on the kiosk, excluded
  from backups. Only notable moments and the finished letter are uploaded, and the notes are
  deleted once the letter is written.
- **Private scenes are left out.** Notes describe only what seems to be happening and
  where. They never mention clothing, appearance, bathing, dressing, the toilet, the bedroom
  or the camera. A filter
  ([`CaptionPrivacy.kt`](apps/kiosk/src/main/java/com/anohini/letter/kiosk/caption/CaptionPrivacy.kt))
  drops any note that still names one, and no other tier is asked about that frame.
- **No worrying words.** Ano never makes medical, safety, mood or facial-expression
  judgments. She describes softly ("seems to").
- **A face photo only with the person's OK.** The owner's line: face images are fine; what
  must never happen is a photo taken without the person's OK going to the cloud. So the OK is
  given at the photo itself. On the kiosk, taking the "Add a person" shot means the person
  agrees, and the screen says so. On a family phone, the screen asks to use a photo only with
  the person's OK. That photo is kept for the home (Firestore `people/{id}`, shared by the
  kiosk and the family phones) and goes to the cloud only to draw the person's portrait.
  Matching faces against camera frames happens only on the kiosk's on-device model; the
  cloud tier never gets the registered faces.
- **Names never reach a cloud model.** Cloud text tiers get "someone" in place of every
  registered name. The image model gets portraits, never names.
- **Pictures come from words.** Ano's pictures are drawn from words and the portraits of the
  people the scene names, never from the camera. A scene that names nobody is drawn with no
  people.
- **Households are closed.** Anonymous Auth plus a 6-digit pairing code (valid 10 minutes).
  Firestore rules let only household members read, and only the household's kiosk write
  notes and letters ([`firebase/firestore.rules`](firebase/firestore.rules), tested in
  [`firebase/test`](firebase/test)).
- **Family data stays on the phone.** Family photos are resized to 1280 px and re-encoded as
  JPEG without EXIF before upload. Home names and phone numbers stay on the family phone,
  never in Firestore.
- **No obligations.** There are no read receipts and no reminders to send or call.

## Repository layout

| Path | What |
| --- | --- |
| [`apps/kiosk`](apps/kiosk) | Android home terminal (`com.anohini.letter.kiosk`, "LetterHome"): Kotlin, Jetpack Compose, CameraX, Media3 |
| [`apps/family`](apps/family) | Android family app (`com.anohini.letter.family`, "Letter") |
| [`apps/ios-kiosk`](apps/ios-kiosk) | iOS home terminal: SwiftUI app `LetterHome` + pure-logic package `KioskCore` ([README](apps/ios-kiosk/README.md)) |
| [`apps/ios-family`](apps/ios-family) | iOS family app: SwiftUI app `LetterFamily` + pure-logic package `FamilyCore` ([README](apps/ios-family/README.md)) |
| [`apps/verify`](apps/verify) | Minimal on-device verification app (`com.anohini.letter.verify`) |
| [`shared/designsystem`](shared/designsystem) | Brand tokens, felt components and route patches for the Android apps (also the source of the iOS family app's felt assets) |
| [`shared/core`](shared/core) | Domain models shared by the Android apps |
| [`firebase`](firebase) | Firestore security rules and their emulator tests |
| [`branding`](branding) | Anohini symbol and wordmark (from the team's `anohini-docs` repo) |
| [`docs`](docs) | Product spec, experience design, decision log, hackathon facts, Firebase setup, design system, iOS port plan, the README's diagrams |

## Build and run

### Prerequisites

- **Android:** Android Studio with its bundled JDK 21, and Android SDK 35. Gradle 8.11.1 is
  committed as the wrapper.
- **iOS:** Xcode 27.2 (Swift 6.4). The deployment target is iOS 18.0.
- **Firebase project:**
  - AI Logic enabled with the Gemini Developer API.
  - Firestore.
  - Authentication with the Anonymous provider.
  - App Check.
  - Image generation (`gemini-2.5-flash-image`) needs billing (Blaze).
- **Firebase apps to register:**
  - Android: `com.anohini.letter.kiosk`, `com.anohini.letter.family`, `com.anohini.letter.verify`.
  - iOS: `com.anohini.letter.kiosk`, `com.anohini.letter.family`.
- **Node.js and npm** for the Firestore rules (deploy and tests).

Step by step: [`docs/firebase-setup.md`](docs/firebase-setup.md).

### Local files (git-ignored, never committed)

| File | Where |
| --- | --- |
| `google-services.json` | One file from the console, copied into `apps/kiosk/`, `apps/family/` and `apps/verify/` |
| `GoogleService-Info.plist` | `apps/ios-kiosk/` (kiosk app) and `apps/ios-family/` (family app) |
| `Local.xcconfig` | `cp Local.xcconfig.example Local.xcconfig` in each iOS app folder, then set `DEVELOPMENT_TEAM`. Needed for device builds only |
| `local.properties` | `sdk.dir=...`. Android Studio writes it |

### Deploy the Firestore rules

```
cd firebase
npm install
npx firebase-tools login
npx firebase-tools deploy --only firestore:rules --project <your-project-id>
```

### Android

```
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
ANDROID_SERIAL=<kiosk device> ./gradlew :apps:kiosk:installDebug
ANDROID_SERIAL=<family phone>  ./gradlew :apps:family:installDebug
adb -s <kiosk device> shell am start -n com.anohini.letter.kiosk/.MainActivity
```

### iOS

The iOS apps reuse Android's media (Ano's clips, felt art, fonts). Copy it into the
git-ignored resource folders first:

```
apps/ios-kiosk/scripts/sync-android-assets.sh
apps/ios-family/scripts/sync-android-assets.sh
```

Then build for a device. The iOS family app works the same way: `LetterFamily.xcodeproj`,
scheme `LetterFamily`.

```
cd apps/ios-kiosk
xcodebuild build -project LetterHome.xcodeproj -scheme LetterHome -configuration Debug \
  -destination 'generic/platform=iOS' -derivedDataPath DerivedData -allowProvisioningUpdates
xcrun devicectl device install app --device <UDID> DerivedData/Build/Products/Debug-iphoneos/LetterHome.app
xcrun devicectl device process launch --device <UDID> --console --terminate-existing com.anohini.letter.kiosk
```

Simulator builds and debug launch arguments are in each app's README
([kiosk](apps/ios-kiosk/README.md), [family](apps/ios-family/README.md)). In the simulator,
the debug kiosk uses a bundled sample frame instead of the camera.

### Register App Check debug tokens

Debug builds fail cloud AI calls until their token is registered. Add each token in the
console under App Check > Apps > Manage debug tokens, for that app:

- **Android:** run the app once, then read the token with
  `adb logcat -s DebugAppCheckProvider`. A reinstall or cleared app data creates a new
  token.
- **iOS:** the app logs `AppCheckDebugToken: <token>` once per launch. The token is kept in
  the keychain.

### Pair a family phone with a kiosk

1. Start the kiosk and allow the camera. It signs in anonymously, creates a household, and
   shows a 6-digit code under the clock ("Pair a family phone").
2. In the family app, enter the code, choose who lives there (Mom, Dad, ...), optionally
   add a phone number for Call, and tap "Pair with Mom's home". The home's card appears.
3. To pair more phones, use the kiosk menu (top right) > "Show pairing code". One family
   phone can pair with several homes ("+").

### Hardware notes

- **On-device Gemini Nano** needs a supported Android device, used while the app is in
  front. The Pixel 10 Pro was used. Emulators have no Gemini Nano.
- **The iOS on-device route** needs iOS 27 with Apple Intelligence available, and a model
  that accepts images.
- **Everywhere else**, the cloud route is used automatically and the badge shows it. The
  iOS kiosk was tested on an iPhone 12 Pro (iOS 18, no Apple Intelligence), where captions
  take the cloud route and the change check runs on Apple Vision.

## Testing

```
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :apps:kiosk:testDebugUnitTest :apps:family:testDebugUnitTest :shared:designsystem:testDebugUnitTest
(cd apps/ios-kiosk/KioskCore && swift test)
(cd apps/ios-family/FamilyCore && swift test --disable-xctest)
export PATH="$JAVA_HOME/bin:$PATH"   # the Firestore emulator needs Java 21
(cd firebase && npm install && npm run test:rules)
```

The JVM and Swift tests cover the pure logic: prompts, caption cleanup and privacy filters,
tiers and cooldown, the send policy, letter scheduling and scene checks, room light, Ano's
clip graph, pairing. The rules tests run against the Firestore emulator under a `demo-`
project ID, so they never touch a real project. On-device inference itself can only be
checked on real hardware.

## Trying it (for judges)

Install the debug builds as above, with the kiosk on a supported phone on a stand and the
family app on a second phone (an emulator works for the family app). Debug builds differ
from release builds:

- Android: no screen pinning.
- Shorter intervals: captions every 1 minute instead of 5, sends at least 1 minute apart
  instead of 10, a heartbeat every 5 minutes instead of 60, and a 1-minute dark settle
  before the letter instead of 10.
- The letter keeps its 19:00 and next-morning rules. To try it at any hour, use "Write the
  letter now" and "Send the letter now" below.
- A tap on Ano's room writes a note immediately.

The kiosk menu (top right) has a **Debug** page:

| Entry | What it does |
| --- | --- |
| Caption now | Captions the current frame right away. The route patch under the clock shows where it was written. A note that passes the send policy reaches the family app with its badge |
| Night now / Morning now | Switches Ano's room to night or morning, as if the lights went off or on. The letter follows its usual rules: a night after 19:00 writes it, and a morning on a later day sends it |
| Write the letter now / Send the letter now | Writes the letter from today's notes so far, or sends the waiting letter as if it were morning |
| Clock: 7:05 / Clock: now | Android only. Shows the room clock at 7:05, which is also the morning time reported with the letter, for filming a morning. Nothing else changes |
| Hang or swap the photo now, Post a letter (no note sent), Nihi comes now | Ano's room motions on demand |
| Import sample faces | Android only. Imports face photos pushed to the kiosk's external files `faces/` folder |

A short path through the whole loop:

1. Pair the phones.
2. Tap "Caption now" a few times as people move.
3. Add a person: on the kiosk, menu > "People" > "Add a person" (name, then the shot), or
   in the family app, open the home, then "...", then "Add a person". Ano draws the
   portrait in the cloud, and the person card shows it beside the photo.
4. On the kiosk, tap "Write the letter now", then "Send the letter now". The letter
   arrives with its route badge. When the letter has a scene, the family phone draws Ano's
   picture in the cloud, with the people the scene names drawn from their portraits.
5. Send a photo with a few words from the family app. Ano hangs it on her wall.

## Built during the hackathon

- **Code and docs.** Everything in this repository was built during the submission period
  (Nov 11 - Nov 30, 2026 PT): all four apps, the verification app, the shared modules, the
  Firestore rules and tests, and the documentation. The first commit is dated 2026-11-16
  (JST).
- **Pre-existing brand.** The Anohini brand predates the period: the name, palette, logo
  "The Space Between Sun and Moon" and the symbol and wordmark in `branding/`. It comes from
  the team's separate `anohini-docs` repository. Anohini Letter builds on the earlier
  Anohini series concepts, which were documents, not code.
- **Ano's art and clips.** Ano and Nihi, the room keyframes and the app icon art were made
  during the period (kept in `anohini-docs`) with AI image-generation models. Ano's room
  video clips were generated from those keyframes with Kling, then imported with
  [`apps/kiosk/scripts/import-ano-clips.sh`](apps/kiosk/scripts/import-ano-clips.sh). The
  README's diagrams were made with an AI image-generation model (through Codex).
- **AI coding assistants.** AI coding assistants (Claude Code, Codex) were used to write
  the code, under the owner's direction. Product decisions are recorded in
  [`docs/decisions.md`](docs/decisions.md).

### Known limits

- Release builds (Play Integrity, App Attest, screen pinning) have not been tried on a
  device. The debug builds above are the ones to try.
- The iOS on-device route is built but not tested on a device. The test iPhone 12 Pro has
  no Apple Intelligence, so its captions take the cloud route.
- The late wake-up notice has not yet been seen firing on a device. Face-naming accuracy
  and the motion thresholds have not been measured.
- There are no push notifications. The family sees a new letter when they open the app.

## License

Copyright 2026 Anohini. Licensed under the [Apache License, Version 2.0](LICENSE).

Third-party: the Zen Maru Gothic font (SIL Open Font License 1.1) is bundled in
`shared/designsystem` and `apps/kiosk`. Its licence is in
[`shared/designsystem/src/main/assets/licenses`](shared/designsystem/src/main/assets/licenses/zen-maru-gothic-OFL.txt)
and [`apps/kiosk/src/main/assets/licenses`](apps/kiosk/src/main/assets/licenses/zen-maru-gothic-OFL.txt).
The iOS apps bundle the same font through their sync scripts. SDKs such as Firebase, ML Kit
and AndroidX are fetched by Gradle and Swift Package Manager under their own licences.

## Further reading

- [Product specification](docs/product-spec.md)
- [Experience design: Ano, the people, the promises](docs/experience.md)
- [Decision log](docs/decisions.md)
- [Hackathon facts and rules](docs/hackathon.md)
- [On-device verification](docs/verification.md)
- [Firebase setup](docs/firebase-setup.md)
- [Design system](docs/design-system.md)
- [iOS kiosk port plan](docs/ios-port-plan.md)
