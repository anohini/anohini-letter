# Anohini Letter Design System

One design system for both apps, on both platforms.
Built on **Material 3** tokens and components (Jetpack Compose on Android;
Compose Multiplatform carries the same tokens and UI code to iOS later).

## Brand foundation

Source of truth: `anohini-docs/docs/BRAND.md` and the logo guidelines
(assets in `branding/`, copied from `anohini-docs/images/logo/assets/`).

The logo is "The Space Between Sun and Moon": silver moon on the left,
golden sun on the right, two circles with the background showing through.
The palette carries the same pairing into the UI.

## Color tokens

| Token | Value | Meaning | UI role |
| --- | --- | --- | --- |
| Deep Indigo | `#3E3C52` | Night, ink | Primary, text, dark surfaces |
| Warm Gold | `#D2A64C` | The sun, daytime, home | Accent, on-device badge |
| Soft Silver | `#C4C5C7` | The moon, distance | Secondary, cloud badge |
| Warm Ivory | `#EFEAEA` | Letter paper | Background |
| Paper Raised | `#FAF7F5` | A sheet on the desk | Card surface |
| Ink Muted | `#6E6B80` | Pencil notes | Secondary text |
| Notice | `#B3261E` | - | Anomaly notices only |

Semantic rule: **gold means it happened here (on-device), silver means it
travelled (cloud)**. The family can see, at a glance, where each caption
was processed. Privacy is not a settings page; it is a color.

## Typography

Two scales share one family (platform default sans for now):

- **Family scale** (`AnohiniTypography`): standard Material 3 sizes for a phone
  held in the hand.
- **Kiosk scale** (`KioskTypography`): the home terminal is read from across a
  living room, often by older eyes. Clock at 84sp, body text at 20-24sp.
  Nothing essential is ever small on the kiosk.

## Components (shared/designsystem)

| Component | Use |
| --- | --- |
| `LetterCard` | Base card, shaped and colored like a sheet of letter paper. |
| `CaptionRow` | One timeline entry: time, caption text, source badge. |
| `SourceBadge` | Gold "On-device" / silver "Cloud" disclosure chip. |
| `CaptionPulseDot` | Gold dot shown on the kiosk the moment a caption is written (transparency: the camera never hides). |

## Platform notes

- Android first (hackathon). iOS joins via Compose Multiplatform sharing
  `shared/designsystem` and `shared/core`; Firebase AI Logic calls sit behind
  platform modules (Android SDK / iOS SDK with Apple Foundation Models).
- All UI strings are English. Japanese localization is a post-hackathon task.
