# Minimal Verification - the Gate for the Whole Entry

## Question to answer

On the real demo device (Pixel 10 Pro), does Firebase AI Logic return an
**on-device** caption for a photo when the model category is **PREVIEW**
and the mode is **ONLY_ON_DEVICE**?

If yes, the heart of the concept is proven and the rest is implementation
volume. If no, check STABLE the same way; if both fail, the design must be
reworked around cloud captioning (see Fallback below) before any MVP work.

## Where the code is

`apps/verify` - a standalone-purpose module in this monorepo.
Pick a photo, tap "Caption on-device (PREVIEW)" or "(STABLE)". The screen
shows the caption and the response's `inferenceSource`.
The caption prompt is in `MainActivity.kt` (non-assertive wording, no
name/age guessing - the same wording rules as the product).

## Prerequisites

- Firebase project created; `com.anohini.letter.verify` registered;
  `google-services.json` placed in `apps/verify/` (done 2026-11-16).
- AI Logic enabled in the console (Gemini Developer API).
- App Check: if calls are rejected, register a debug token (console:
  App Check -> manage debug tokens; token is printed in Logcat on first
  run) or add the App Check debug provider to the app.

## Run

```
./gradlew :apps:verify:installDebug
adb shell am start -n com.anohini.letter.verify/.MainActivity
```

(The Gradle wrapper may need generating once via Android Studio or
`gradle wrapper`.)

## Pass criteria

1. A caption is returned with **PREVIEW** and the screen shows
   `inferenceSource: ON_DEVICE`.
2. Repeat in **airplane mode**: a caption is still returned.
   This is the decisive proof that processing is fully on-device.
3. Also run STABLE once and note any difference in latency and wording.

Note: the SDK does not report which model version AICore selected.
"PREVIEW returns an on-device response" is the strongest claim available,
and is what the submission materials may say.

## Triage

| Symptom | Likely meaning | Action |
| --- | --- | --- |
| Model unavailable / download pending | On-device model not downloaded yet, or device unsupported | Wait for the download; update AICore and Play services; retry |
| Exception under ONLY_ON_DEVICE with PREVIEW, but STABLE works | The preview model is not served to this device | Proceed on STABLE (Nano 3). The concept still stands; do not claim Nano 4 |
| `inferenceSource: IN_CLOUD` under ONLY_ON_DEVICE | Should not happen; the mode must throw instead | Check the OnDeviceConfig construction in code |
| `BUSY` error | Short-burst quota | Wait and retry; never loop |
| `BACKGROUND_USE_BLOCKED` | Inference attempted while not foreground | Keep the app in front; expected behavior, not a bug |
| App Check / PERMISSION_DENIED errors | App Check enforcement without a valid token | Register the debug token (see Prerequisites) |

## Fallback if on-device fails entirely

Redesign around cloud captioning with the same privacy story told honestly
(images are captioned in the cloud and immediately discarded; route still
disclosed). This weakens judging criterion 1 and 4 materially, so it is a
last resort, and the decision belongs to the owner.

## After passing

Port the caption call from `apps/verify` into `apps/kiosk`
(`PREFER_ON_DEVICE` for the product, per `docs/decisions.md`), then follow
`docs/schedule.md`.
