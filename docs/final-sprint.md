# Final Sprint Brief - Nov 26 to Submission (Dec 1, 07:00 JST)

The owner approved the final push on 2026-11-26. Submission target:
**Nov 30** (deadline Dec 1, 07:00 JST). The Devpost project page already
exists (created Nov 16); update it in place.

## Where things stand (per CLAUDE.md, 2026-11-18)

- Minimal verification PASSED (2026-11-16): PREVIEW + ONLY_ON_DEVICE on
  the Pixel 10 Pro, including airplane mode.
- Device-verified: on-device and cloud captions with route badges,
  caption tiers (PREVIEW -> STABLE -> cloud), caption send policy,
  pairing, live family timeline, photo frame from family photos, weekly
  digest (cloud), registered faces named in on-device captions.
- Firestore rules for photos / notices / digests are deployed.
- App Check is installed in kiosk and family.

## Remaining work, in order

1. **Late wake-up notice on the device.** The one anomaly type has not
   yet been observed firing on real hardware. Trigger it (or simulate
   the morning condition) and confirm the family app receives it.
2. **Release build.** Try the release build once: Play Integrity App
   Check and screen pinning (Lock Task) active. Judges receive a build
   that installs and runs on a stock device.
3. **Repository public.** Add LICENSE (Apache-2.0) and finish the
   README (what it is, how Firebase AI Logic is used, how to build).
   Confirm no secrets and no `google-services.json` are committed.
   The rules require a public repo with a detectable OSS license.
4. **Demo video (by Nov 29).** Under 3 minutes, public on YouTube,
   English subtitles. Outline in `docs/schedule.md`. Must show: the
   room being captioned on-device, the image being discarded, the
   family timeline with route badges, a photo arriving on the home
   frame.
5. **Devpost final pass (Nov 30).** Update the project page text
   (draft in the Nov 18 handover; refresh the "How we built it" and
   results to match the final build), add screenshots, video link,
   repository URL, and judge test access. Then submit.

## Lower priority (only if time remains)

- Motion threshold tuning in `MotionConfig`.
- Face-naming accuracy measurement.
- Any family-side polish. Cut these before touching items 1-5.

## Quota window

- Sprint 3 Google Account Quota: **approved**; the account is emailed
  on **Friday, Nov 27** and lasts about 4 days, covering the submission
  window. Reserve it for billing-required extras (e.g. TTS or image
  generation for the demo video). The product itself runs on the free
  tier; if the account never arrives, nothing above changes.

## Reporting

Report to the owner as each item lands: late wake-up notice seen on
device, release build result, repo public URL, video URL, submission
completed (Devpost URL).
