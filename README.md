# Anohini Letter

**Home care in words, not video.**

Anohini Letter is a home monitoring system that sends families *sentences*, not camera feeds.
A docked home terminal watches for motion, describes the scene with on-device AI,
and discards the image. The family reads the day at home as a timeline of captions -
letters from home. In return, the family app selects photos on-device and sends them
to the home terminal's photo frame - letters back.

Built for Google #BuildHybridAI 2026 with Firebase AI Logic hybrid inference.

## Apps

| App | Role |
| --- | --- |
| `apps/kiosk` | Home terminal. Photo frame when idle (never a black screen), Lock Task kiosk form, motion-triggered captioning (on-device first, cloud fallback), captions to Firestore. |
| `apps/family` | Family app. Caption timeline, anomaly notices, weekly digest, and on-device photo auto-selection (first scan: last month; then incremental) with upload to the home frame. |

## Shared modules

| Module | Contents |
| --- | --- |
| `shared/designsystem` | Anohini brand tokens (from anohini-docs BRAND.md) on Material 3, plus shared components: letter cards, caption rows, processing-source badges. Two type scales: family and kiosk (large). |
| `shared/core` | Domain models: captions, anomaly notices, weekly digests, frame photos. |

## Documentation

- [Product specification](docs/product-spec.md)
- [Hackathon facts and rules](docs/hackathon.md)
- [Decision log](docs/decisions.md)
- [Minimal verification (current gate)](docs/verification.md)
- [Schedule](docs/schedule.md)
- [Firebase setup](docs/firebase-setup.md)
- [Design system](docs/design-system.md)

Brand assets in `branding/` are copied from `anohini-docs/images/logo/assets/`
(logo "The Space Between Sun and Moon").

## Hybrid inference design

- Frame to caption: `PREFER_ON_DEVICE` by default. Capable devices caption locally;
  budget devices fall back to the cloud automatically. A privacy-first mode uses
  `ONLY_ON_DEVICE`. Either way the image is discarded after captioning.
- The processing route (`inferenceSource`) is shown to the family on every caption.
- Cloud handles what needs length and context: timeline reasoning, anomaly
  detection, weekly digests, and Q&A over caption history.
- Photo selection runs on the family phone: thousands of photos are filtered
  on-device and only the selected few are uploaded.

## Status

Hackathon build in progress. Submission deadline: Dec 1, 2026, 07:00 JST.
Demo device: Pixel 10 Pro.

## License

Apache License 2.0 (open-source license required for the hackathon submission).
