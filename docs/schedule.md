# Schedule to Submission (calendar-aware, v2)

Deadline: **Dec 1, 2026, 07:00 JST**. Submission target: **Nov 30**.

## Fixed points in the owner's calendar

- Nov 16 (Mon) 15:00-19:00 - development session (OiTr)
- Nov 17 (Tue) 12:30-15:00 - AIP
- Nov 18 (Wed) - Nov 20 (Fri) - EdgeTech+ 2026 exhibition (Pacifico
  Yokohama). **The owner does not attend in person**; these days are
  implementation time. Nov 18 also has AIP (10:00) and a hardware
  meeting (15:00), so it is not a full day.
- Nov 21 (Sat) 09:00-10:00 - YouTube planning meeting
- Nov 23 (Mon) is a national holiday; whether the regular Monday
  development session runs is unconfirmed.

## Plan

| Dates | Work |
| --- | --- |
| Nov 16 (Mon), morning | **Minimal verification** (`docs/verification.md`) on the Pixel 10 Pro: PREVIEW + ONLY_ON_DEVICE caption + airplane-mode check. This is the gate. |
| Nov 17 (Tue) | Go / no-go on the verification result. If it failed, use this day to rework the design (STABLE or fallback). |
| Nov 18 (Wed) - Nov 20 (Fri) | **Kiosk MVP**: camera + motion detection -> caption (port from `apps/verify`) -> Firestore. Start long-running docked tests. |
| Nov 21 (Sat) afternoon - Nov 22 (Sun) | Family app: timeline view. Kiosk photo frame (cached photos, clock overlay). |
| Nov 23 (Mon) - Nov 26 (Thu) | One anomaly type (late wake-up), weekly digest (cloud), family photo selection (last-month scan + incremental), integration, in-home trial. |
| Nov 27 (Fri) - Nov 29 (Sun) | Demo video (under 3 minutes, English subtitles), English submission text, repository polish, license file, judge test access. |
| Nov 30 (Mon) | Submit on Devpost. |

## Scope-cut order (if time runs short)

Cut from the family/viewer side first (visual polish before function).
Never cut: the on-device caption demonstration and the discarded-image
flow - they are the core of judging criteria 1 and 4.

## Demo video outline (3 minutes)

- 0:00 - The problem: resistance to monitoring cameras ("I don't want to
  be watched" / "I don't want to watch").
- 0:30 - Live demo: a person crosses the living room; a caption appears
  on the home terminal; the image is shown being discarded.
- 1:30 - Family side: timeline, anomaly notice, weekly digest; a photo
  selected on the family phone arrives on the home frame.
- 2:30 - Why on-device, in 30 seconds: the gatekeeper and the reflex;
  semantic compression from gigabytes of video to kilobytes of text.
