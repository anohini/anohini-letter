# Anohini Letter - Product Specification

Status: hackathon build for Google #BuildHybridAI 2026.
Submission deadline: Dec 1, 2026, 07:00 JST. Demo device: Pixel 10 Pro.
Tagline: "Home care in words, not video."

## 1. Concept

Monitoring cameras fail socially, not technically: the watched person does not
want to be watched, and the family does not want to watch. Anohini Letter
removes the image from monitoring entirely. A docked home terminal describes
the room in one sentence at a time using AI, discards the image, and sends
only the sentence. The family reads the day at home as a timeline of short
captions - letters from home. In return, the family app selects photos and
sends them to the terminal's photo frame - letters back.

The experience is framed around **Ano**, the AI in between: the camera is
Ano's eyes, and the family receives letters from Ano, including one daily
letter written on the device. See `docs/experience.md` for the story, people,
and promises; this spec follows it.

Anohini Letter is the monitoring-focused product in the Anohini series.
The full-featured product (including conversation) is Anohini Life;
"Life" stands for accompanying a person's whole life, which is broader
than this product's scope.

## 2. Users

- The watched person: an older adult living alone. Zero operation required.
- The family: adult children living elsewhere. They read, they are notified
  only on anomalies, and they send photos back.
- Third parties in frame (visitors, home helpers) are protected by the same
  design: no image of them ever becomes a feed.

## 3. Home terminal (apps/kiosk)

- Docked in the living room, app in front, Lock Task (screen pinning) only.
  No Device Owner provisioning, so the same build runs on stock devices.
- Idle screen is a photo frame: family photos as a slideshow, never a black
  screen. Clock, weather, and a one-line family message overlay the photo.
  In the morning, one older photo is featured ("photo of the day"), an entry
  point for reminiscence.
- Motion detection is non-AI camera analysis. AI inference runs only at
  motion events, at most once per 5 minutes.
- A small gold dot lights at the moment a caption is written. The camera
  never hides what it is doing.
- Caption wording never asserts: "seems to be ..." phrasing. No medical or
  safety determinations, ever.
- Captions say only what seems to be happening and where: never clothing or
  appearance, private scenes (bath, dressing, toilet, bed) or the camera; a
  caption that still names one is dropped (`docs/decisions.md`, 2026-11-29).

## 4. Family app (apps/family)

- Timeline of today's captions as text.
- Anomaly notices only: late wake-up (MVP: this one type), unusual night
  activity, not returned home.
- Weekly digest "This week's rhythm", generated in the cloud.
- Q&A over caption history ("Did she go out today?").
- Photo auto-selection and upload (see section 6).

## 5. Hybrid inference architecture (Firebase AI Logic)

| Processing | Where | Why |
| --- | --- | --- |
| Motion detection | Device (non-AI) | Always-on must not depend on AI quotas |
| Frame to caption | Hybrid, on-device first by default: on-device PREVIEW model, then STABLE, then cloud (a failing on-device model is skipped for 30 min) | Capable devices caption locally; budget devices fall back to cloud automatically. Privacy-first mode: on-device models only, no cloud step |
| Caption storage | Cloud (Firestore) | Text only, lightweight |
| Timeline reasoning, anomaly detection, digest, Q&A | Cloud (Gemini) | Needs length and context |
| Photo selection (family phone) | Family device (on-device ML / gen AI) | Thousands of photos are filtered locally; only selections are uploaded |

Rules:
- An image is discarded immediately after captioning, on whichever side
  processed it. Images are never stored.
- Every caption carries its processing route (`inferenceSource`), and the
  family app displays it (gold badge = on-device, silver = cloud).
- App Check is enabled (required by Firebase AI Logic); debug tokens are
  acceptable for the hackathon.
- On-device inference is foreground-only on Android. The docked,
  always-in-front form factor is the answer to that constraint.

## 6. Photo selection (family app)

- The family member grants photo library access on their own phone.
  (Google Photos albums cannot be read by third-party apps since the
  March 2025 API change; selection runs over the device library instead.)
- First scan: photos from the last month. Later scans are incremental:
  only media added since the last scan timestamp.
- On-device scoring: prefer photos with faces; exclude screenshots,
  documents, and blurry shots; rank by smile, recency, and diversity.
- Only selected photos are uploaded for the home frame (downscaled JPEG stored in
  Firestore, see `docs/decisions.md`).
- The family can always exclude specific photos; human control wins over AI.

## 7. Privacy design

- Raw images and audio never become a feed and are never stored.
- Standard mode may process in the cloud on devices without on-device AI;
  the route is disclosed per caption. Privacy-first mode never lets a
  room camera frame leave the device (supported devices only).
- A home's people (optional, at most 4; owner, 2026-11-30) are one list
  shared by the home terminal and the family phones. Each person gives one
  face photo with their OK, on the terminal (taking the shot is the OK) or
  on a family phone (a photo used only with the person's OK); the screens
  say so. The photo is stored for the home and goes to the cloud only to
  draw the person's portrait, which Ano's daily pictures use. Matching
  faces against camera frames, to name people in captions, runs only on the
  terminal's on-device model; the captioning cloud route never gets the
  registered faces. No name is ever sent to a cloud AI model. Rule: a photo
  taken without the person's OK never goes to the cloud.
- Retention period on the family side is configurable.

## 8. MVP scope (by Dec 1)

1. Kiosk app: motion detection -> caption (Firebase AI Logic) -> Firestore.
2. Family app: timeline + one anomaly type (late wake-up) + photo selection.
3. Weekly digest generation (cloud).
4. Submission assets: public repository with an open-source license,
   English description, demo video under 3 minutes (YouTube, English
   subtitles), test access for judges.

iOS is out of MVP scope; it joins later via Compose Multiplatform sharing
the design system and core modules (multi-platform is a Grand Prize plus).

## 9. Existing work and what is new

Anohini Letter builds on the Anohini series (Sense / Life concepts).
The hybrid-inference implementation, both apps, and the design system in
this repository are new work built during the submission period.
