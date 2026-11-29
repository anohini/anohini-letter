# Google #BuildHybridAI 2026 - Official Facts

Verified from the official Devpost page and Official Rules on 2026-11-14;
re-checked on 2026-11-29 (rules page and the organizer's updates of 11-24 and
11-28; see "Re-check 2026-11-29" at the end).
Re-check https://firebasehybridaihackathon.devpost.com/ before submitting;
organizer interpretation is final.

## Registration (required, do this first)

Entry is via Devpost and is free:

1. Create a Devpost account (or sign in).
2. Open https://firebasehybridaihackathon.devpost.com/ and join the hackathon.
3. Create the project submission (title, team, description) - it can be
   created early and edited freely until the deadline. Only the final
   submitted state at Nov 30, 2:00 PM PT is judged.

Registering early is recommended: it reserves the project page and makes
the final week a matter of filling in assets, not account logistics.
The optional Google Account Quota (for billing-required models) runs in
sprints and is separate; Anohini Letter does not need it.

## Basics

- Organizer: Google. Administrator: Devpost.
- Submission period: Nov 11, 2026, 1:30 PM PT - **Nov 30, 2026, 2:00 PM PT**
  (= **Dec 1, 2026, 07:00 JST**). Judging Dec 10-16 PT. Winners announced
  on or around Dec 21 PT.
- Prizes (cash, total $30,000): Grand Prize $10,000; 1st Runner Up $7,000;
  2nd Runner Up $4,000; Best iOS App $3,000; Best Android App $3,000;
  Best Web/Chrome App $3,000. Grand Prize and a platform award can combine
  (max $13,000 for one entry). Top winners also receive an interview and a
  featured Firebase blog post.
- Eligibility: above the age of majority; Japan is eligible. Individuals,
  teams, and organizations may enter.
- Multi-platform apps receive strong consideration for the Grand Prize.
  A single-platform app can still win. Plan: Android first; iOS only if time
  remains after Android is complete.

## Judging criteria

1. **Technological Implementation** - quality of the build and how
   effectively it uses Firebase AI Logic hybrid inference. Explainer-level
   signals: a clear architectural rationale for what runs on-device
   (latency, cost, privacy, offline) vs in the cloud, and UI feedback that
   shows on-device vs cloud state.
2. **Design** - a complete, coherent product experience, not a technical PoC.
3. **Potential Impact** - a credible, specific case for solving a real
   problem for a real audience, based on what is demonstrated.
4. **Quality of the Idea** - creative, non-obvious use of Firebase AI Logic;
   genuine understanding of the problem space.

## Submission requirements (failure = disqualification)

- A Gen AI app built with Firebase AI Logic (plus supported Firebase
  products such as App Check, Remote Config, Firestore, Authentication).
- At least one platform: Web (Chrome), Android "with Gemini Nano 4 via
  Firebase AI Logic", or iOS via the Apple Foundation Models API through
  Firebase AI Logic.
- **App Check is required** (debug tokens are accepted).
- Firebase AI Logic must be **actually called at runtime** in the code,
  not merely named in the README.
- **Public repository with an open-source license file** (Apache preferred;
  any OSS license is acceptable).
- **Demo video of 3 minutes or less** (only the first 3 minutes are
  evaluated), publicly visible on YouTube, in English or with English
  subtitles.
- **All submission materials in English**, including a text description
  covering how Firebase AI Logic was used, features and functionality,
  and the value proposition.
- The project must be available free of charge. Testing access (link or
  test build) must be provided for judges until the judging period ends.
- Existing apps are eligible if significantly updated during the submission
  period, with a **summary of what was built during the period** (plus, if
  the app already had public usage, its core value and optionally scale).
- No production API keys, secrets, or PII in the repository or submission.

## Firebase AI Logic hybrid inference - verified capabilities

Sources: Firebase AI Logic documentation and ML Kit GenAI documentation,
checked 2026-11-14/15.

- Hybrid inference is a routing layer: one `GenerativeModel` call is routed
  per request between the on-device model and a cloud Gemini model.
  Modes: `PREFER_ON_DEVICE`, `ONLY_ON_DEVICE`, `PREFER_IN_CLOUD`,
  `ONLY_IN_CLOUD`. Every response carries `inferenceSource`
  (`ON_DEVICE` / `IN_CLOUD`). A cloud model name must be specified
  explicitly for any mode that can reach the cloud.
- The feature is an **experimental public preview**: opt-in required; pin
  SDK versions (`gradle/libs.versions.toml`).
- On-device side (Android: Gemini Nano via ML Kit GenAI Prompt API in
  AICore; Web: Chrome Prompt API; iOS: Apple Foundation Models):
  - Single-turn text generation only (no multi-turn chat). Text in, or
    text + one image.
  - Structured output (JSON, enums) is supported.
  - About 4,000 tokens per request (input + output combined); keep output
    at or below ~256 tokens.
  - **No audio, no video, no PDFs, no tools/function calling.**
    (Consequence: speech transcription is cloud-only in this design.)
  - Per-app quotas apply (see foreground constraint below).
  - The on-device model is chosen by category in `OnDeviceConfig`:
    `STABLE` (default; examples in Firebase docs: Gemini Nano 3 `nano-v3`,
    Nano 2 `nano-v2`), `PREVIEW` (latest preview at full performance;
    e.g. Gemini Nano 4 Full `nano-v4-full`), `PREVIEW_FAST` (e.g. Nano 4
    Fast `nano-v4-fast`). AICore auto-selects the model matching the
    category that the device supports. Firebase's own docs give a Pixel 9
    auto-selecting `nano-v4-full` under PREVIEW as an example.
- Cloud side (Gemini via Firebase AI Logic): full multimodal input (text,
  images, audio, video, PDFs), audio transcription/summarization, Live API
  streaming, image generation, multi-turn chat, function calling.

## The Nano 4 question (rules wording vs SDK reality)

The rules say Android integrates "Gemini Nano 4 via Firebase AI Logic",
but the SDK takes a model **category**, and the default STABLE category
explicitly includes Gemini Nano 3 and Nano 2. The substance of the
requirement is using the Firebase AI Logic hybrid SDK; a Pixel 10 Pro
(Gemini Nano v3) is within the SDK's design. The verification plan
(`docs/verification.md`) uses the PREVIEW category, which is also the
channel through which Nano 4 may reach the Pixel 10 Pro. Do not claim a
specific Nano version in submission materials unless it was confirmed on
the device; the SDK does not report the selected model version.

## Android foreground constraint (confirmed from ML Kit GenAI docs)

- Gemini Nano inference is permitted **only while the app is the top
  foreground application**. Calls from the background - including from a
  foreground service - are refused with `BACKGROUND_USE_BLOCKED`.
  Do not retry in a loop; defer the work or send it to the cloud if the
  mode allows.
- Quotas: short-burst limit returns `BUSY` (use exponential backoff);
  long-duration battery quota returns `PER_APP_BATTERY_USE_QUOTA_EXCEEDED`.
  Numbers are not published. Design consequence: caption only at motion
  events, minimum interval 5 minutes, never burst.
- Requirements: Android API 26+; not supported on unlocked bootloaders;
  supported silicon is Tensor / Snapdragon / Dimensity (flagship tiers);
  emulators have no Gemini Nano (cloud path only when testing there).
- The restriction is on **AI inference, not data capture**: frames can be
  captured in the background and processed when the app is in front.
- iOS is looser (Apple Foundation Models; a `rateLimited` error only if a
  background app exceeds a system rate limit).
- Product consequence: on-device AI UX must be a "session in front of the
  app" pattern. The docked, always-in-front kiosk form factor is the
  structural answer, not a workaround.

## Device support facts (ML Kit official tables, checked 2026-11-15)

- Pixel 10 Pro (the demo device): supported for custom generation (Prompt
  API) and the Image Description task API, with Gemini Nano v3,
  image-input multimodal capable.
- Gemini Nano v4 device list (custom generation): Pixel 11 / 11 Pro /
  11 Pro XL / 11 Pro Fold; Galaxy Z Flip8; Galaxy Z Fold8 / Fold8 Ultra.
  Phones and foldables only - **no tablets in the v4 list** (tablets appear
  on the v3 side, e.g. Lenovo Idea Tab Pro Gen 2, Legion Tab Gen 5).
- A ~JPY 10,000 budget Android tablet will not have AICore / Gemini Nano.
  The product answers this with the hybrid fallback (cloud captioning) and
  the disclosed processing route; see `docs/product-spec.md` section 5.

## Google Photos constraint (checked 2026-11-16)

Since March 31, 2025, third-party apps cannot read a user's existing
Google Photos library or shared albums via the Library API; apps can only
manage media they uploaded themselves. Existing photos are reachable only
through the Picker API (manual selection). Consequence: the family app's
photo selection scans the family phone's own media library on-device
(with permission); it does not read Google Photos albums.

## Re-check 2026-11-29

From the Official Rules and the organizer's updates ("Last build week", 11-24;
"Your weekend game plan", 11-28):

- Testing: access "by providing a link to a website, functioning demo, or a
  test build", free and without restriction until the Judging Period ends
  (Dec 16 PT). "Judges are not required to test the Project and may choose to
  judge based solely on the text description, images, and video provided in
  the Submission." A link to a working demo app is optional but preferred.
- App Check is required; "debug tokens are accepted in submissions".
- Functionality: the Project must install and run consistently on its
  platform and work as shown in the video and description.
- Repository: public on GitHub or GitLab, an open-source license detectable
  in the repo's About section, setup instructions, all source and assets
  needed to be functional, Firebase AI Logic imported and actually called.
  Commits pushed after the deadline are not evaluated.
- Video: about 3 minutes, public on YouTube, English; show the real app and
  make Firebase AI Logic and the on-device/cloud handoff easy to see.
- Disclose pre-existing code; AI coding assistants are allowed. Summary of
  what was built during the period.
- Judging: Stage 1 pass/fail on the requirements; Stage 2 four equally
  weighted criteria scored 1-5: Technological Implementation (use of Firebase
  AI Logic hybrid inference), Design (complete, coherent product), Potential
  Impact, Quality of the Idea. Judging may use automated AI-driven analysis.
- iOS: Apple's on-device model and Gemini in the cloud may be used together
  (organizer, 11-24). Multi-platform is preferred; Best iOS / Best Android
  category prizes.
- Billing-required models (e.g. image generation) need quota or billing; the
  quota sprints are over, the project is on Blaze.

