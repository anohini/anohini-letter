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
  display, headline, title, and label style of the kiosk scale
  (`KioskTypography`; the family scale is all Zen Maru Gothic, below). It
  echoes the wordmark's thin lines and wide letters. The font file is `shared/designsystem/src/main/res/font/jost.ttf`
  (variable weight axis; Compose applies weights via `FontVariation` on API 26+),
  license at `shared/designsystem/src/main/assets/licenses/jost-OFL.txt`, wired
  in `BrandFont.kt`. **Pending:** the file was not yet added when the typography
  was wired, so `JostFontFamily` currently falls back to the platform sans.
- **Platform sans** for the kiosk scale's body text.
- **Section labels** (`SectionLabel`): short labels may be uppercase with wide
  letter spacing (0.12em), in the brand's "ANOHINI / VISUAL IDENTITY" voice,
  on the kiosk's older paper screens ("PAIR A FAMILY PHONE"). Never body text
  or captions. On the kiosk's felt, titles are sentence case in Bold. The
  family app has **no titles or headings** at all (owner, 2026-11-29: "titles
  aren't needed"); its TODAY screen is laid out by felt pieces and icons.
  Status lines such as "Writing a note" stay in sentence case.
- **Zen Maru Gothic** (rounded, SIL OFL 1.1, The Zen Maru Gothic Project
  Authors), the felt face `FeltFont` (`shared/designsystem/.../FeltFont.kt`),
  for the kiosk's felt room UI (the date, the room card, the menu, the pairing
  card and dialogs) and, since 2026-11-29 (owner: "make the family app feel
  like the kiosk app"), for **all text in the family app**. Medium for body
  text, notes, greetings and small labels; Bold for headlines, titles, pills,
  the card's main line, the date and the pairing code. Files:
  `shared/designsystem/src/main/res/font/zen_maru_gothic_medium.ttf` and
  `zen_maru_gothic_bold.ttf` (unmodified, with Japanese glyphs, about 3.8 MB
  each; the family APK grows by about 7.6 MB), license at
  `shared/designsystem/src/main/assets/licenses/zen-maru-gothic-OFL.txt`. The
  kiosk keeps byte-identical copies in its own `res/font` and `assets/licenses`
  (`apps/ios-kiosk/scripts/sync-android-assets.sh` reads them there; same-named
  app resources overlay the library's), guarded by `FeltAssetsInSyncTest`.
  Every room style comes from one small scale, `RoomType` (`RoomType.kt`);
  the face is the single `RoomFont` value there (`= FeltFont`).
- **The kiosk clock is not type**: HH:mm is composed from embroidered digit
  images (fixed advance, narrower colon) in `apps/kiosk/src/main/res/drawable-nodpi`.
- Never type the ANOHINI wordmark in any font; use the vector assets.

Two scales:

- **Family scale** (`AnohiniTypography`): standard Material 3 sizes for a phone
  held in the hand, every slot in `FeltFont` (Medium or Bold only, never a
  synthesized weight; checked by `FeltHelpersTest`).
- **Kiosk scale** (`KioskTypography`): the home terminal is read from across a
  living room, often by older eyes. Clock at 84sp, body text at 20-24sp.
  Nothing essential is ever small on the kiosk.

## Surfaces and spacing

Flat, like the logo: **no shadows, no gradients**. Cards (`LetterCard`) are a
sheet of paper with small geometric corners (4dp, `BrandShapes.Surface`), an
optional 1dp `hairline` border instead of elevation, and generous 20dp inner
margins. Kiosk scrims use the same 4dp corners. Material shapes are tightened
to match (2-8dp). Favour open space over density.

## Felt (kiosk room UI and the family app)

The kiosk's room UI is hand-sewn felt (`docs/decisions.md`, "Kiosk UI theme:
hand-sewn embroidery"), and since 2026-11-29 the family app is cut from the
same felt. Unlike the flat paper above, felt pieces cast a soft Deep Indigo
shadow (45%, never black). The felt textures (`felt_texture_ivory`,
`felt_texture_indigo`) and the route patch art (`patch_word_on_device`,
`patch_word_on_cloud`) live in `shared/designsystem/src/main/res/drawable-nodpi`
(the kiosk keeps identical copies, as for the font).

- **Cards**: ivory felt with a dashed running stitch 6 dp inside the edge.
  Warm Gold by default; on a card that shows a note, the stitch is in that
  note's route thread (`routeThreadColor`: Warm Gold on the device, Soft Silver
  a quarter towards Deep Indigo in the cloud, so it shows on ivory); on a
  notice, the Notice red. Kiosk card: 24 dp corners, 8 dp lift; family card:
  20 dp corners, 4 dp lift.
- **Pills** (`FeltPillButton`): the lighter ivory felt with Deep Indigo words,
  or the Deep Indigo felt with ivory words for the screen's main action
  (family: Pair, Send, Send a photo, Try again on the start screen; dialog main
  actions). Family pills are 48 dp high (the touch target), Bold labelLarge;
  most carry a Material rounded icon before one or two words (`LetterIconPill`).
- **Route patches** (`RoutePatch`): the embroidered name tapes, gold
  "ON DEVICE" and silver "ON CLOUD". The family app shows one on every letter
  (72 dp wide) and on the weekly digest (always "ON CLOUD"); its notes carry
  the route dot instead (below). No legend line. TalkBack: "Written on the home
  terminal" / "Written in the cloud" in the family app, "Written on this device"
  on the kiosk.
- **Text fields**: outlined, 16 dp corners, on a light felt tint, Deep Indigo
  words and focused outline (`feltTextFieldColors`).
- **Family ink**: Deep Indigo for words; quiet words (times, hints, intros) in
  Deep Indigo at 80% (`LetterInkQuiet`), because Ink Muted is only about 4.1:1
  on the ivory felt, below WCAG AA for small text. The kiosk keeps Ink Muted.
- The family app keeps the plain Warm Ivory ground and stays on ivory at night.

### Family TODAY pieces (`apps/family/.../ui`)

One scroll, no headings (`docs/experience.md` section 8):

- **Notice patch** (`NoticePatch`): the Notice red at 92% over the ivory felt
  (`NoticeFelt`), Warm Ivory stitch and words (about 4.9:1, `LetterFeltTest`),
  the kiosk's one line and a "Call" pill that opens the phone's dialer
  (no number is stored). TalkBack also hears when it was noticed.
- **Morning tag** (`MorningTag`): the lighter felt, the sun mark (a Warm Gold
  disc with eight short rays, decorative) and the wake-up time ("6:40", Bold
  titleMedium). TalkBack: "Up at 6:40 this morning".
- **Letter paper** (`LetterShelf`): the lighter felt, 22 dp corners, 5 dp lift,
  stitched in the letter's route thread; the date in the corner ("Nov 28",
  quiet ink), the text in Zen Maru Gothic Medium 19/33 sp, the route patch and
  "— Ano". A horizontal pager, newest at the right (swipe right for earlier
  days), with round chevrons under it when there are more letters.
- **Ano's picture** (`LetterPictureFrame`): on a letter with a picture, between
  the date and the text: a 4:3 drawing on raised paper (`PaperRaised`) in an
  ivory felt frame (8 dp border, 14 dp corners, 2 dp lift), the silver
  "ON CLOUD" patch (64 dp) sewn on its bottom-end corner. While this phone is
  drawing it, the empty paper holds a small progress ring in the cloud's thread.
  A tap opens it large over TODAY (`PictureViewer`: the same paper ground, pinch
  zoom and Back as the frame's photo, the patch in the corner). TalkBack:
  "Ano's picture of the day", patch "Drawn in the cloud".
- **A home's people** (owner, 2026-11-30; replaces the picture character card
  `CharacterCard` that sat in the fold after the digest). Not on TODAY: in a
  home's settings sheet, `PeopleSection` ("People at Mom's home", one quiet
  line, one row per person with the round portrait `PersonCircle` (56 dp, in a
  Deep Indigo felt ring; the face photo until a portrait exists, a small cloud
  ring while this phone draws it), the name and who added them, a chevron; the
  gold "Add a person" pill, gone at 4, and "Up to 4 people." under it). Both
  open the tall felt `PeopleSheet`: `AddPersonContent` (name field, the photo
  in a 220 x 260 gold-stitched frame, "Take a photo" and "Choose a photo" as
  paper pills, the small consent line, gold "Send and draw <Name>") and
  `PersonCardContent`, the person card: "Photo" and "Ano's picture" as two
  square raised-paper tiles of at most 160 dp with the gold dashed stitch
  (`GoldStitchedTile`) and no route patch, a red "Remove <Name>" under the
  photo and "Draw again" under the picture (paper pills), the card's line and
  note, and the gold "Done".
- **Moment chips** (`MomentChip`): ivory felt, 18 dp corners, 2 dp lift,
  stitched in the note's route thread: time, note, and the **route dot**
  (`RouteDot`: a 12 dp disc in `routeThreadColor`, ringed in Deep Indigo at
  35%). Up to three today; the rest in the fold.
- **The frame** (`HomeFrameRow`): a small Deep Indigo felt frame (8 dp border,
  14 dp corners) around the last photo the family sent, its words in quotes,
  and the main "Send" pill. A tap on the photo shows it large on its own screen
  (`PhotoViewerScreen`: fitted on the paper ground, pinch to zoom up to 4x; a tap,
  the round Back button or Back returns to TODAY); the pill, and the frame while
  it is still empty, open the sending screen.
- **Round icon buttons** (`LetterIconButton`): 40 dp light felt, padded to the
  48 dp touch target, always with a TalkBack label ("Earlier letter", "Later
  letter", "Back").

## Components (shared/designsystem)

| Component | Use |
| --- | --- |
| `LetterCard` | Base card: flat paper, 4dp corners, hairline border. Follows the day/night roles. |
| `SectionLabel` | Uppercase, widely spaced short label. |
| `CaptionRow` | One timeline entry: time label, caption text, source badge. |
| `SourceBadge` | The logo motif as a disclosure: a 14dp square in gold (On-device) or silver (Cloud) with a circle punched out of it (truly transparent, the surface shows through), then the label in the current ink. |
| `PunchedSquare` | One square of the logo with its circle cut out (offscreen layer + `BlendMode.Clear`). |
| `CaptionPulseDot` | Gold dot shown on the kiosk the moment a caption is written (transparency: the camera never hides). |
| `Felt`, `FeltShape`, `FeltPatch` | A raised felt piece: texture, soft shadow, optional running stitch, pressed and disabled states, the kiosk's night veil. |
| `ProvideFeltTextures` | Decodes the felt textures once for a whole screen (the family app wraps its root in it); without it each piece decodes its own (the kiosk). |
| `StitchedDivider` | A straight running stitch between sections (kiosk menu). |
| `FeltPillButton`, `FeltPillSize` | Felt pill button; each app passes its own size and type. |
| `RoutePatch`, `routeThreadColor` | The embroidered route patch and the route's thread colour; each app words the TalkBack description. |
| `FeltDialog`, `FeltDialogAction` | Dialog cut from stitched felt with felt pill actions. |
| `feltTextFieldColors` | Outlined text field colours on felt. |
| `FeltFont`, `FeltInk`, `FeltInkMuted` | The felt face and the ink on ivory felt. |

`LetterCard`, `SectionLabel` and `CaptionPulseDot` remain for the kiosk's older
header screens; `CaptionRow` and `SourceBadge` are no longer used by either app.
| `AnohiniSymbol`, `AnohiniStackedLogo`, `AnohiniWordmark`, `AnohiniLetterLogo`, `AnohiniLetterStackedLogo` | The logo assets (below). `AnohiniLetterLogo` is Ano's medallion over the two-line name (one TalkBack description, "Anohini Letter"). |

## Logo in the apps

VectorDrawables in `shared/designsystem/src/main/res/drawable/`, converted
from the anohini-docs logo kit v1.0 SVGs (plain paths; punched circles and the
gap use even-odd fill, so the ground shows through):
`anohini_symbol`, `anohini_stacked` (indigo wordmark), `anohini_wordmark`
(indigo), `anohini_wordmark_ivory`. Re-convert from the source; never edit by hand.

The product logo, Anohini Letter, is generated by anohini-docs
`images/letter-logo/build_kit.py --android` (never edit by hand; fix the script
and regenerate): `anohini_letter_name` (the two-line name ANOHINI / LETTER,
Deep Indigo, 797 x 229), `anohini_letter_name_ivory` (the same in Warm Ivory
for dark grounds), `anohini_letter_stacked` (the symbol over the name,
195 x 168.03), and `drawable-nodpi/ano_medallion.webp` (Ano in the gold ring
cut from the Home icon, 676 x 676, transparent outside the circle). LETTER is
outlined in the wordmark's construction; never retype it in a font.
`LetterLogoGeometryTest` reads the drawables' viewports so the code cannot
drift from a regenerated drawable.

- **Family app**: the start screen shows the Anohini Letter logo with Ano
  (`AnohiniLetterLogo`, 160dp wide, medallion about 123dp); the pairing ("join
  your home") screen still shows the ANOHINI stacked logo (160dp wide;
  guideline minimum 112dp). Both keep at least the guideline clear space (half
  a square's side, `logoClearSpace`). Not on TODAY.
- **Kiosk**: when there are no photos yet, the symbol (88dp wide) rests in the
  open middle of the plain ground, only if the space holds it with its clear
  space. Never over a photo.
- Never retype, recolor, stretch, or add shadows/outlines to the logo.

## Platform notes

- Android first (hackathon). iOS joins via Compose Multiplatform sharing
  `shared/designsystem` and `shared/core`; Firebase AI Logic calls sit behind
  platform modules (Android SDK / iOS SDK with Apple Foundation Models).
- All UI strings are English. Japanese localization is a post-hackathon task.
