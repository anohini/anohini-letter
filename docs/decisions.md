# Decision Log

Decisions made by the owner (Hideyuki Takei) during planning, 2026-11-14 to
2026-11-16. Each entry: what was decided, when, and why. Treat these as
settled; raise a question with the owner before changing any of them.

## Product identity

- **Concept: caption-based monitoring** (chosen 2026-11-15 from ten
  elderly-monitoring concepts and ten children's concepts). The home
  terminal writes sentences about the room; images never become a feed.
- **Name: Anohini Letter** (decided 2026-11-15). The full-featured product
  in the series (with conversation features) is **Anohini Life**; "Life"
  means accompanying a person's whole life, which is broader than this
  monitoring-focused entry, so the entry carries its own name. "Letter"
  names the core metaphor: captions are letters from home, photos are
  letters back. Candidates considered: Letter, Days, Note, Home, Watch.
- **Tagline: "Home care in words, not video."**
- Brand follows `anohini-docs/docs/BRAND.md`: wordmark ANOHINI, text form
  "Anohini", logo "The Space Between Sun and Moon", palette Deep Indigo
  `#3E3C52`, Warm Gold `#D2A64C`, Soft Silver `#C4C5C7`, Warm Ivory `#EFEAEA`.

## Architecture

- **Caption routing: `PREFER_ON_DEVICE` is the product default** (decided
  2026-11-15). Devices without on-device AI fall back to cloud captioning
  automatically - the owner explicitly accepted sending images to the
  cloud on such devices (discarded after captioning, never stored).
  A **privacy-first mode (`ONLY_ON_DEVICE`)** remains as a setting for
  households that never want an image to leave the device.
  (Earlier plan versions had ONLY_ON_DEVICE as the only mode; superseded.)
- **The processing route is disclosed**: every caption shows whether it
  was processed on-device (gold badge) or in the cloud (silver badge),
  using `inferenceSource` from the SDK response.
- **Verification uses the PREVIEW model category** (decided 2026-11-15)
  with `ONLY_ON_DEVICE`, so a cloud fallback can never fake an on-device
  result. See `docs/verification.md`.
- **Demo device: the owner's Pixel 10 Pro** (decided 2026-11-15), on a
  stand as the home terminal. Gemini Nano v3 device; see the Nano 4 note
  in `docs/hackathon.md`.
- **Kiosk form: Lock Task only, no Device Owner** (decided 2026-11-16).
  No provisioning or factory reset; the same build runs on stock devices,
  including judges' devices.
- **Idle screen is a photo frame, never a black screen** (decided
  2026-11-16). The terminal reads as a picture frame in the room, not as
  a camera. Clock, weather, and a family message overlay the photos.
- **Household pairing: anonymous auth + 6-digit pairing code** (decided
  2026-11-16). Both apps sign in with Firebase Anonymous Auth; the kiosk
  shows a 6-digit code and the family app enters it to join that household.
  Security rules allow reads/writes only to members of the household.
  Chosen over Google sign-in (extra friction for judges) and a single fixed
  demo household (rules too loose for a privacy-first entry).
- **Only the home terminal writes captions** (decided 2026-11-16).
  Security rules allow caption creation only by the household's kiosk
  (`kioskUid`), so a family phone cannot fake a caption "from home".
  Family members can still read and delete captions.

## Family side

- **The family side is an app, not a website** (decided 2026-11-16).
  Photo selection needs on-device library access, so an app is required
  anyway; timeline, notices, and photo selection live in one app.
- **Photo auto-selection with AI** (owner's proposal, 2026-11-16): the
  family app scans the family phone's own library on-device, prefers
  photos with faces, excludes screenshots/documents/blurry shots, ranks
  by smile/recency/diversity, and uploads only the selections for the
  home frame. The family keeps an always-available exclude control.
- **Scan policy: first scan covers the last month; later scans are
  incremental** - only media added since the last scan timestamp
  (decided 2026-11-16).
- **App names/labels**: family = "Anohini Letter", kiosk =
  "Anohini Letter Home" ("Home", not "Kiosk" - confirmed 2026-11-16),
  verify = "Anohini Letter Verify". Package names:
  `com.anohini.letter.family`, `com.anohini.letter.kiosk`,
  `com.anohini.letter.verify` (all under the Anohini namespace; an early
  `com.haptlab.*` package for the verification app was renamed).

## Process

- **All documents, code comments, and UI strings are in English**
  (decided 2026-11-16; the submission requires English materials anyway).
- **Monorepo with two product apps under `apps/` plus a shared design
  system built first** (decided 2026-11-16). Both platforms eventually
  (iPhone/Android); Android first. The shared design language is
  Material 3; Compose Multiplatform is the path for sharing UI code and
  tokens with iOS later.
- **Brand assets come from the anohini-docs repo** (owner instruction,
  2026-11-16): launcher icons use `anohini-square-indigo.png`; symbol and
  wordmark live in `branding/`.
- **Development is executed by Claude Code** on the owner's Mac
  (decided 2026-11-16); this documentation set is the handover.
  The owner runs builds and the physical device; errors come back as text.

## Schedule decisions

- The owner does **not** attend EdgeTech+ 2026 in person (decided
  2026-11-15), so Nov 18-20 are available for implementation.
- Submission target is **Nov 30**, ahead of the Dec 1, 07:00 JST deadline.
- Full calendar-aware plan: `docs/schedule.md`.
