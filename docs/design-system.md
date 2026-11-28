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

No other colors are introduced. Derived alphas of these tokens are allowed
(hairlines, scrims, the night photo veil).

### Color roles (`MaterialTheme.brand`)

Shared components and all kiosk UI read **roles** from `MaterialTheme.brand`
(`BrandColors`), never fixed tokens, so one theme switch turns the screen:

| Role | Day (ivory) | Night (kiosk only) |
| --- | --- | --- |
| `ground` | Warm Ivory | Deep Indigo |
| `paper` (cards) | Paper Raised | Deep Indigo |
| `ink` | Deep Indigo | Warm Ivory |
| `inkMuted` | Ink Muted | Soft Silver |
| `hairline` | Deep Indigo 12% | Soft Silver 28% |
| `scrim` (text on photos, used at 82%) | Paper Raised | Deep Indigo |

The Material color schemes are built from the same tokens (menus and dialogs
sit on paper / indigo, not Material's baseline tints).

## Kiosk night theme

While it is night in Ano's room, the kiosk uses the night roles above:
Deep Indigo ground, Warm Ivory text, Soft Silver secondary text, indigo
scrims, and family photos dimmed under a Deep Indigo veil at 40%
(`NIGHT_PHOTO_DIM_ALPHA`). Night follows the room's light as the camera sees
it, not the clock (`docs/decisions.md`, "Night follows the room's light, not
the clock"; thresholds in `apps/kiosk/.../night/RoomLight.kt`). `MainActivity`
feeds what the room shows (`KioskViewModel.roomShownPhase` is `RoomPhase.NIGHT`)
to `AnohiniTheme(kiosk = true, night = ...)`, so the theme switches on the first
frame of the room's instant cut to the night or the morning (no fade; the room's
player reports that frame, at most 1 s after the cut otherwise), not before it,
debug "Night now" and "Morning now" included. The room's wall above the video
follows the same shown phase, so the wall, the clock and the picture change
together. (`KioskViewModel.roomPhase` turns at once, for the scheduling rules.)
The family app always stays on ivory.

**Room clock at night: silver thread.** Ano's wall turns dark at night, so the
room clock's embroidered digits are re-dyed from Deep Indigo to **Soft Silver**
(the moon) while keeping their stitch shading: a `ColorFilter.colorMatrix` on
each glyph image maps luminance L to `SoftSilver * (0.45 + 0.55 * L / 110)`
(`threadRecolorMatrix` in `apps/kiosk/.../ui/ClockNightColors.kt`). The date
under it turns Soft Silver at 85% alpha. Both follow `MaterialTheme.brand.isNight`;
by day nothing changes. The pairing code (same glyph images, on ivory felt day
and night) stays Deep Indigo.

## Typography

- **Jost** (geometric sans, SIL OFL 1.1, from google/fonts) for every
  display, headline, title, and label style: the kiosk clock (Light), titles,
  buttons, section labels, the source badge. It echoes the wordmark's thin
  lines and wide letters. The font file is `shared/designsystem/src/main/res/font/jost.ttf`
  (variable weight axis; Compose applies weights via `FontVariation` on API 26+),
  license at `shared/designsystem/src/main/assets/licenses/jost-OFL.txt`, wired
  in `BrandFont.kt`. **Pending:** the file was not yet added when the typography
  was wired, so `JostFontFamily` currently falls back to the platform sans.
- **Platform sans** for body text: captions, digests, paragraphs.
- **Section labels** (`SectionLabel`): short labels may be uppercase with wide
  letter spacing (0.12em), in the brand's "ANOHINI / VISUAL IDENTITY" voice:
  timeline day labels ("TODAY"), card titles ("THIS WEEK"), the time on a
  caption, the kiosk's "PAIR A FAMILY PHONE". Never body text or captions.
  Status lines such as "Writing a note" stay in sentence case.
- **Zen Maru Gothic** (rounded, SIL OFL 1.1, The Zen Maru Gothic Project
  Authors) for the kiosk's felt room UI: the date, the room card, the menu,
  the pairing card and dialogs. Medium for body text, greetings and small
  labels; Bold for the card's main line, pills, titles, the date and the
  pairing code. Files: `apps/kiosk/src/main/res/font/zen_maru_gothic_medium.ttf`
  and `zen_maru_gothic_bold.ttf` (unmodified, with Japanese glyphs, about
  3.8 MB each), license at `apps/kiosk/src/main/assets/licenses/zen-maru-gothic-OFL.txt`.
  Every room style comes from one small scale, `RoomType` (`RoomType.kt`);
  the face is the single `RoomFont` value there. The family app keeps
  Jost/platform sans for now.
- **The kiosk clock is not type**: HH:mm is composed from embroidered digit
  images (fixed advance, narrower colon) in `apps/kiosk/src/main/res/drawable-nodpi`.
- Never type the ANOHINI wordmark in any font; use the vector assets.

Two scales:

- **Family scale** (`AnohiniTypography`): standard Material 3 sizes for a phone
  held in the hand; light weights for headlines.
- **Kiosk scale** (`KioskTypography`): the home terminal is read from across a
  living room, often by older eyes. Clock at 84sp, body text at 20-24sp.
  Nothing essential is ever small on the kiosk.

## Surfaces and spacing

Flat, like the logo: **no shadows, no gradients**. Cards (`LetterCard`) are a
sheet of paper with small geometric corners (4dp, `BrandShapes.Surface`), an
optional 1dp `hairline` border instead of elevation, and generous 20dp inner
margins. Kiosk scrims use the same 4dp corners. Material shapes are tightened
to match (2-8dp). Favour open space over density.

## Components (shared/designsystem)

| Component | Use |
| --- | --- |
| `LetterCard` | Base card: flat paper, 4dp corners, hairline border. Follows the day/night roles. |
| `SectionLabel` | Uppercase, widely spaced short label. |
| `CaptionRow` | One timeline entry: time label, caption text, source badge. |
| `SourceBadge` | The logo motif as a disclosure: a 14dp square in gold (On-device) or silver (Cloud) with a circle punched out of it (truly transparent, the surface shows through), then the label in the current ink. |
| `PunchedSquare` | One square of the logo with its circle cut out (offscreen layer + `BlendMode.Clear`). |
| `CaptionPulseDot` | Gold dot shown on the kiosk the moment a caption is written (transparency: the camera never hides). |
| `AnohiniSymbol`, `AnohiniStackedLogo`, `AnohiniWordmark` | The logo vector assets (below). |

## Logo in the apps

VectorDrawables in `shared/designsystem/src/main/res/drawable/`, converted
from the anohini-docs logo kit v1.0 SVGs (plain paths; punched circles and the
gap use even-odd fill, so the ground shows through):
`anohini_symbol`, `anohini_stacked` (indigo wordmark), `anohini_wordmark`
(indigo), `anohini_wordmark_ivory`. Re-convert from the source; never edit by hand.

- **Family app**: the stacked logo (160dp wide; guideline minimum 112dp) on the
  start screen and on the pairing ("join your home") screen, with at least the
  guideline clear space (half a square's side, `logoClearSpace`). Not on the
  timeline header.
- **Kiosk**: when there are no photos yet, the symbol (88dp wide) rests in the
  open middle of the plain ground, only if the space holds it with its clear
  space. Never over a photo.
- Never retype, recolor, stretch, or add shadows/outlines to the logo.

## Platform notes

- Android first (hackathon). iOS joins via Compose Multiplatform sharing
  `shared/designsystem` and `shared/core`; Firebase AI Logic calls sit behind
  platform modules (Android SDK / iOS SDK with Apple Foundation Models).
- All UI strings are English. Japanese localization is a post-hackathon task.
