# CLAUDE.md - Handover for Claude Code

This repository is developed primarily by Claude Code on the owner's Mac.
This file is the entry point. Read the docs below before writing code.

## What this is

**Anohini Letter** - a Google #BuildHybridAI 2026 hackathon entry.
Home monitoring that sends families *sentences, not camera feeds*: a docked
home terminal captions the room with on-device AI and discards the image;
the family reads a text timeline and sends photos back to the home frame.

## Read these first (in order)

1. `docs/product-spec.md` - concept, users, experience, privacy design, MVP scope
2. `docs/hackathon.md` - official rules, judging criteria, verified platform facts
3. `docs/decisions.md` - every product decision already made, with rationale. **Do not reopen these without asking the owner.**
4. `docs/verification.md` - the current gate: minimal on-device verification on the real device
5. `docs/schedule.md` - calendar-aware schedule to the Dec 1, 07:00 JST deadline
6. `docs/firebase-setup.md` - Firebase project state and setup checklist
7. `docs/design-system.md` - brand tokens and shared components

## Repository layout

| Path | What |
| --- | --- |
| `apps/kiosk` | Home terminal app (`com.anohini.letter.kiosk`, label "Anohini Letter Home") |
| `apps/family` | Family app (`com.anohini.letter.family`, label "Anohini Letter") |
| `apps/verify` | Minimal verification app (`com.anohini.letter.verify`, label "Anohini Letter Verify") - proves on-device captioning; not a product app |
| `shared/designsystem` | Material 3 theme on Anohini brand tokens + shared components |
| `shared/core` | Domain models shared by both apps |
| `branding/` | Logo assets copied from the anohini-docs repo (source of truth for brand) |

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

## Current state (2026-11-16)

- Monorepo scaffold builds structure only: both product apps render placeholder
  screens using the design system. No camera, Firestore, or AI wiring yet,
  except `apps/verify`, which contains the full minimal caption call.
- Firebase project is created by the owner; `google-services.json` is placed
  in all three app modules.
- Immediate next step: run `apps/verify` on the Pixel 10 Pro and pass the
  verification in `docs/verification.md`. Then port the caption call into
  `apps/kiosk` and build the MVP in `docs/schedule.md` order.
