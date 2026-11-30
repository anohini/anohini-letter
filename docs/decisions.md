# Decision Log

Decisions made by the owner (Hideyuki Takei) during planning, 2026-11-14 to
2026-11-16. Each entry: what was decided, when, and why. Treat these as
settled; raise a question with the owner before changing any of them.

## Product identity

- **Concept: caption-based monitoring** (chosen 2026-11-15 from ten
  elderly-monitoring concepts and ten children's concepts). The home
  terminal writes sentences about the room; images never become a feed.
- **Name: Anohini Letter** (decided 2026-11-15). The full-featured product
  in the series (with conversation features) is **Anohini Life**; "Life"
  means accompanying a person's whole life, which is broader than this
  monitoring-focused entry, so the entry carries its own name. "Letter"
  names the core metaphor: captions are letters from home, photos are
  letters back. Candidates considered: Letter, Days, Note, Home, Watch.
- **Tagline: "Home care in words, not video."**
- Brand follows `anohini-docs/docs/BRAND.md`: wordmark ANOHINI, text form
  "Anohini", logo "The Space Between Sun and Moon", palette Deep Indigo
  `#3E3C52`, Warm Gold `#D2A64C`, Soft Silver `#C4C5C7`, Warm Ivory `#EFEAEA`.
- **Brand typeface: Jost for display/labels, platform sans for body**
  (owner, 2026-11-18). Jost (SIL OFL 1.1, from google/fonts) is bundled in
  `shared/designsystem` and used for the display (clock), headline, title,
  and label styles of both type scales. Captions, digests, and paragraphs
  stay on the platform sans for readability. Short section labels may be
  uppercase with wide letter spacing (`SectionLabel`); body text never is.
  Why: a geometric sans matches the wordmark's thin lines and wide letters
  without retyping the wordmark itself (the logo is always the vector asset).
  Kiosk room text uses **Zen Maru Gothic** (SIL OFL 1.1, owner 2026-11-20)
  for its rounded, hand-made feel: the date, the card, the menu, the pairing
  card and dialogs (Medium and Bold, bundled in `apps/kiosk`). The clock uses
  embroidered digit images, not a font. The family app keeps Jost/platform
  sans for now.
- **Kiosk night theme 19:00-06:00 on Deep Indigo** (owner, 2026-11-18).
  From 19:00 to 06:00 local time the kiosk switches to a Deep Indigo ground
  with Warm Ivory text, Soft Silver secondary text, indigo scrims, and
  family photos dimmed under an indigo veil (40%). The window lives in
  `NightConfig` (kiosk `night/NightWindow.kt`) and follows the minute clock.
  Why: the terminal sits in a living room or bedroom; at night it should be
  a calm, dark object, not a bright panel. The family app stays on ivory.
  *Superseded (2026-11-28) by "Night follows the room's light, not the
  clock": the night colours stay, but there is no 19:00-06:00 window any
  more; `NightConfig` and `night/NightWindow.kt` are gone.*

- **Ano, the AI in between** (owner, 2026-11-18). Anohini Letter places an
  AI named **Ano** between the older adult and the family. The camera is
  Ano's eyes, never described as a sensor; the family receives letters from
  Ano, and Ano also carries the family's words and photos back to the frame.
  "Ano" is the AI's everyday name (BRAND.md keeps the brand name and the AI's
  name separate; "Ano-chan" was the initial-name candidate); the brand stays
  Anohini. Why: the brand concept in `anohini-docs` ("it knows my life
  because it has spent time with me") and the persona interviews: the older
  adult accepts a caring presence, not a watching device. Full story, people,
  and promises: `docs/experience.md`.
- **Product logo: Anohini Letter** (owner, 2026-12-01). The logo is the sun
  and moon symbol (日月, "The Space Between Sun and Moon") over the two-line
  name ANOHINI / LETTER. LETTER is not typed in a font: it is outlined in the
  wordmark's own construction (13-unit stems, 11-unit horizontals, cap height
  88) and tracked to the wordmark's width. For the app start screen and the
  top of the homepage, the same name sits under Ano's medallion, cut from the
  Home icon (never redrawn). Source of truth: `anohini-docs/images/letter-logo/`
  (`build_kit.py` regenerates the SVG, PNG and Android drawables). In the
  family app the start screen shows the version with Ano
  (`AnohiniLetterLogo`); the pairing screen keeps the ANOHINI stacked logo.

## Architecture

- **Caption routing: `PREFER_ON_DEVICE` is the product default** (decided
  2026-11-15). Devices without on-device AI fall back to cloud captioning
  automatically - the owner explicitly accepted sending images to the
  cloud on such devices (discarded after captioning, never stored).
  A **privacy-first mode (`ONLY_ON_DEVICE`)** remains as a setting for
  households that never want an image to leave the device.
  (Earlier plan versions had ONLY_ON_DEVICE as the only mode; superseded.)
  On-device model order (owner, 2026-11-17): PREVIEW, then STABLE, then
  cloud; a failing on-device model is skipped for 30 minutes. (The PREVIEW
  model began failing with AICore COMPUTE_ERROR while STABLE still worked.)
  Privacy-first mode drops the cloud step.
- **The processing route is disclosed**: every caption shows whether it
  was processed on-device (gold badge) or in the cloud (silver badge),
  using `inferenceSource` from the SDK response.
- **Verification uses the PREVIEW model category** (decided 2026-11-15)
  with `ONLY_ON_DEVICE`, so a cloud fallback can never fake an on-device
  result. See `docs/verification.md`.
- **Demo device: the owner's Pixel 10 Pro** (decided 2026-11-15), on a
  stand as the home terminal. Gemini Nano v3 device; see the Nano 4 note
  in `docs/hackathon.md`.
- **Kiosk form: Lock Task only, no Device Owner** (decided 2026-11-16).
  No provisioning or factory reset; the same build runs on stock devices,
  including judges' devices.
- **Idle screen is a photo frame, never a black screen** (decided
  2026-11-16). The terminal reads as a picture frame in the room, not as
  a camera. Clock, weather, and a family message overlay the photos.
- **Kiosk UI theme: hand-sewn embroidery** (owner, 2026-11-20). Every UI
  element on the home terminal should look hand-stitched into fabric: the
  clock in hand-embroidered satin-stitch numerals, the card as felt with a
  running stitch, route marks as embroidered patches. Hand-made and slightly
  uneven, never geometric or printed. New UI elements follow this theme.
- **The kiosk does not show Ano's notes** (owner, 2026-11-20). Teruko does
  not need to read about what she herself is doing, and showing notes about
  her on her own screen feels like being watched (visitors could read them
  too). The kiosk card shows only words meant for her: family words
  ("From Haruto: ..."), a greeting, and "Ano told your family" after a note
  goes out. What Ano is doing is shown by her motion (writing, holding up the
  envelope), not by text. The notes and their route badges live in the
  family app.
- **Family photos hang on the wall in a frame** (owner, 2026-11-20). Ano
  carries a framed photo in from off-screen, hangs it on the wall and goes
  back to her desk; every 5-10 minutes she takes it down, carries it out and
  brings the next one. Holding the photo was dropped because it blocked her
  other motions.
- **Portrait and square photos go on a mat** (owner, 2026-11-24). The frame
  stays landscape (it is drawn into the carrying, hanging and looking clips);
  a portrait or square photo is shown whole, centred on a paper-coloured mat
  (PaperRaised #FAF7F5, owner OK) inside it, instead of being cropped.
  Portrait (3:4) and square frames with
  their own clips may follow if time allows before the deadline.
- **The route patch and the family's words come back under the clock** (owner,
  2026-11-24). The embroidered route patch shows which side wrote Ano's last note
  (gold "On device", silver "On cloud"): the current mode, and always true. A few
  words (up to 80 characters) can go with a photo and show on a felt card only
  while that photo hangs; names are typed by the family and kept on their phone.
- **Kiosk is portrait only** (owner, 2026-11-20): Ano's room is a portrait
  video. Supersedes "the kiosk follows the device orientation" (owner,
  2026-11-18), which had itself replaced the first portrait-only decision.
  On a screen wider than the clip (an upright tablet) the video fits the
  height with the wall at the sides. Photos shaped like the screen fill it;
  others are shown whole over a blurred copy.
- **Household pairing: anonymous auth + 6-digit pairing code** (decided
  2026-11-16). Both apps sign in with Firebase Anonymous Auth; the kiosk
  shows a 6-digit code and the family app enters it to join that household.
  Security rules allow reads/writes only to members of the household.
  Chosen over Google sign-in (extra friction for judges) and a single fixed
  demo household (rules too loose for a privacy-first entry).
- **Only the home terminal writes captions** (decided 2026-11-16).
  Security rules allow caption creation only by the household's kiosk
  (`kioskUid`), so a family phone cannot fake a caption "from home".
  Family members can still read and delete captions.
- **Caption send policy** (owner request 2026-11-16; values chosen by Claude,
  configurable). A caption is uploaded only when it says something new:
  - Minimum send interval: 10 minutes. No motion capture is attempted while
    the last sent caption is younger than that (the 5-minute inference
    throttle still applies on top).
  - AI change check: after captioning, the kiosk asks the model (text only,
    same hybrid mode as captioning) whether the new caption describes a
    meaningfully different situation from the last sent one. "Same" is not
    uploaded (it still shows on the kiosk). If the check fails, the caption
    is sent (fail-open, so the family never silently loses a real event).
  - Hourly heartbeat: if nothing was sent for 60 minutes, the kiosk captions
    a frame even without motion and always sends it.
- **More than one family phone** (owner request 2026-11-16): the kiosk has a
  discreet menu button with "Pair another phone", which shows a fresh
  pairing code even after a family member has joined.
- **Family photos are stored in Firestore, not Cloud Storage** (decided
  2026-11-16 by Claude, assuming the free Spark plan, where new Storage buckets
  need Blaze; the project turned out to be on Blaze already (noted 2026-11-17),
  and photos stay in Firestore because that path is built and verified). The
  family app downscales each photo to about 1280 px, re-encodes
  it as JPEG under 700 KB (this also strips EXIF such as location), and
  writes it as a Blob in `households/{id}/photos`. Only family members add
  photos; the kiosk shows them as the idle photo frame. Manual photo picking
  comes first; on-device auto-selection is a later step.
- **Late wake-up notice is a rule on the kiosk, not an AI judgment**
  (decided 2026-11-16 by Claude): if no motion has been seen since 04:00 by
  09:00 local time (configurable), the kiosk writes one notice for that day
  ("No movement has been noticed at home yet this morning."). Shown in the
  family app only; push notifications are out of scope for now. This keeps
  notices factual and never medical.
- **Weekly digest is written in the cloud from text only** (decided
  2026-11-16 by Claude): the family app sends the current week's caption text (ISO week, Monday 00:00
  local to now)
  to Gemini through Firebase AI Logic (cloud only) and stores the result in
  `households/{id}/digests/{week}`. This is the cloud half of the hybrid
  story: on-device for images, cloud for long context.

- **Registered faces may be named in captions** (owner, 2026-11-17).
  The privacy line is the image, not the identity: text that says who is
  home is fine as long as no image leaves the device. Design (collage, no
  separate face-recognition model):
  - Faces are registered on the kiosk itself (menu "People", "Add a person": a
    name plus one camera shot). ML Kit face detection (bundled model, on-device)
    requires exactly one face, crops a square around it (about 30% margin)
    and keeps only a 256 px crop; the source frame is discarded. At most 4
    faces. Names are 1-20 letters (spaces, hyphens, apostrophes allowed); a
    duplicate name replaces the old face.
    *Amended (2026-11-30) by "A home's people: one list, each with Ano's
    portrait": a person can also be added on a family phone (a photo taken or
    chosen); the kiosk downloads it and crops it the same way.*
  - Reference faces are stored only on the kiosk (`noBackupFilesDir/faces`),
    never uploaded, never synced, and excluded from backup and device transfer.
    *Superseded (2026-11-30) by "A home's people: one list, each with Ano's
    portrait": the 256 px crops still live only in the kiosk's local face
    index, but the photo the person agreed to is stored in Firestore
    (`people/{id}`), shared with the family phones, and sent to the cloud
    image model to draw the person's portrait.*
  - On-device captioning is two calls on the same on-device model. First a
    separate match step: the camera frame and the labelled reference faces are
    drawn into one image (frame on top, a strip of named face tiles below), and
    Gemini Nano is asked only which reference people are in the top photo. Only
    registered names are accepted from its answer. Then the caption is written
    from the plain frame (no collage), with the matched names given as text.
    Why: one combined prompt (collage + "match and caption") always answered
    "someone" on the Pixel 10 Pro (2026-11-17), while the match-only question
    on the same collage named people correctly. If the match step fails, the
    caption is written without names.
  - The cloud route never gets faces or names: it receives the plain frame and
    the standard prompt, exactly as without registered faces.
    *Still true for captions. Since 2026-11-30 ("A home's people: one list,
    each with Ano's portrait") a person's agreed photo goes to the cloud for
    one other purpose, drawing their portrait; no cloud AI model ever gets a
    name.*
  - Unregistered or uncertain people stay "someone". Names use soft wording
    ("Mom seems to be ..."). Ages are still never guessed.
  - Registered faces can be deleted from the kiosk menu ("People": a
    person's "x", after "Forget <name>?").
    *Superseded (2026-11-30): the "x" is gone; "Forget <name>" is on the
    person's card (still after "Forget <name>?"), and it removes the person
    here and on the family's phones.*
  - The build flag `FACE_NAMES_ENABLED` turns the feature off; off, or with no
    registered faces, captioning is exactly as before.
  Owner's view: portrait rights are not an issue because no image is
  published or sent.
  *Superseded (2026-11-30), with "as long as no image leaves the device"
  above, by the owner's line in "A home's people: one list, each with Ano's
  portrait": face images are fine; what must never happen is a photo taken
  without the person's OK going to the cloud. Camera frames are unchanged:
  they still never leave the device on the on-device route.*

- **Captions never describe clothing, appearance or private scenes** (owner,
  2026-11-29). Real captions from the iPhone kiosk reached the family: "Someone
  seems to be relaxing indoors, possibly in a bathrobe, ..." and "Someone seems
  to be taking a selfie indoors, wearing glasses and a striped robe." A caption
  says what seems to be happening and where, nothing else. Both kiosks, the
  same rules and tests (`caption/CaptionPrompt`, `caption/CaptionPrivacy`):
  - Prompt (standard and with names): describe only what people seem to be
    doing and the room; never clothing, what anyone is wearing, appearance,
    body, hair, glasses or accessories; never bathing, showering, dressing or
    undressing, a towel, nightwear, bathrobes, the toilet, the bathroom, the
    bed or the bedroom; never the camera, taking photos or selfies, or anyone
    looking into the camera (someone very close "seems to be nearby"; "looking
    at a photo" stays allowed, for the photo loop of `docs/experience.md`).
  - After the model, an aside about clothing or appearance is removed when
    the rest still reads as a sentence: a comma aside (", wearing glasses and
    a striped robe", ", possibly in a bathrobe,") or an inline phrase (" in
    pajamas", " in a red shirt"). An aside with a private scene word (towel,
    shower, underwear, ...) is never removed.
  - Then a caption that still has an off-limits word is dropped: bath(e,
    -ing, -tub, -room), shower, towel, toilet, bed, bedside, bedroom, dressing,
    getting dressed, undress(ing), naked, nude, underwear, lingerie, robe(s,
    -d), bathrobe, pajama(s)/pyjama(s), nightgown, nightwear, nightclothes,
    nightdress, wearing, selfie, camera. Whole words, any case ("probe",
    "wardrobe", "Robert", "toiletries", "flowerbed" are kept; "salad
    dressing" and "sofa bed" are dropped, accepted). A dropped caption is no
    caption: nothing is sent, nothing is kept for the letter, no other tier
    (never the cloud) is asked about the frame, and the tier is not put on
    cooldown. Its words are logged in debug builds only.
  The two real captions become "Someone seems to be relaxing indoors, with
  natural light coming through a window." and dropped (the selfie stays
  after the clothing tail is removed).

- **Daily letter, written on-device after she goes to sleep, delivered
  when she starts moving** (owner, 2026-11-18; thresholds chosen by Claude,
  configurable in a `LetterConfig`):
  - During the day the kiosk keeps every caption it writes (sent or not) as
    local notes on the terminal only.
  - After 19:00, once the room has been dark (low average frame brightness)
    and still for 30 minutes, the kiosk writes one letter from the notes;
    at 02:00 it writes the letter anyway. The notes are deleted once the
    letter exists.
  - The letter is uploaded at the first movement after 04:00, which also
    tells the family she is up. If the 09:00 late wake-up notice fires, the
    letter is uploaded with it.
  - Notable moments still go out during the day under the caption send
    policy; the letter does not replace them.
  - The letter uses the same route order as captions (on-device first,
    cloud as fallback for terminals without on-device AI, text only) and
    shows its route badge. Before building, a spike on the Pixel compares
    the on-device letter with a cloud letter from the same notes (the owner
    asked whether on-device quality is enough).
  - Stored in `households/{id}/letters/{date}`; only the kiosk may create.
  Why: the owner wants AI work on the device and the family to hear about
  "yesterday and how today looks" when the parent starts moving; even the
  day's notes never leave the terminal.
  *Superseded (2026-11-29) by "The daily letter, written on the device at
  night and sent in the morning": the room's light (the room's night and
  morning) replaces "dark and still" and "first movement"; the times below
  are the new ones. The on-device versus cloud spike was not run.*

- **The daily letter, written on the device at night and sent in the
  morning** (owner, 2026-11-29; the letter is the family app's centre and
  part of the demo's climax; values in kiosk `letter/LetterConfig.kt`,
  marked "Claude" where not owner-set):
  - Notes: every caption Ano writes during the day (sent to the family or
    not) is kept on the kiosk only, with its time and route, in
    `noBackupFilesDir/letter` (never uploaded as notes, synced or backed
    up). Captions still go out under the caption send policy as before.
  - A day runs from 04:00 to 04:00 (the late wake-up window's start;
    Claude), so a letter written after midnight is about the day before.
    The day is the letter's id (`yyyy-MM-dd`, local).
  - Written at night: once the room's night (the room went dark,
    `RoomNight` phase NIGHT, see "Night follows the room's light") has
    lasted 10 minutes (`LETTER_DARK_SETTLE_MILLIS`; debug builds 1 minute),
    Ano writes one letter from that day's notes on the device. A darkness
    that settles before 19:00 writes nothing (Claude, from the 19:00 night
    window of `docs/experience.md` section 5: an afternoon with the lights
    off, or dark again at dawn after a light at night, is not the end of
    the day). If the room never goes dark, the letter is written at 23:30
    (`LETTER_LATEST_WRITE`). One letter per day: a second night on the same
    day writes nothing.
  - How: Firebase AI Logic on the captions' route and cooldown (on-device
    PREVIEW, then STABLE, then cloud; text only, the day's notes in). On
    the device the letter names people as the notes do; the cloud gets the
    notes with every registered name replaced by "someone". Ano's voice: 3
    to 5 short sentences, warm and specific, third person, "seemed to",
    never medical, safety, mood or face judgments, no bath, dressing,
    toilet or bedroom, ending with one small thing worth talking about,
    never a task. The app cleans the answer (quotes, greeting and signature,
    an unfinished last sentence, task-like or off-limits sentences, at most
    5 sentences and 600 characters) and signs it as Ano in the UI. A day
    without notes gets "It seems to have been a quiet day at home."
    (written on the kiosk, no model, `ON_DEVICE`). Then the day's notes are
    deleted; only the letter is kept, until it is sent. A letter that could
    not be written is tried again every 10 minutes.
  - Sent in the morning: when the room is light again (the room's morning)
    on a later day than the letter's (from 04:00 on; a light in the small
    hours or the lights on again the same evening does not send it), the
    kiosk sends it with that time as `upAt`. Still waiting at 09:00 the
    next day (the late wake-up notice time; the notice stays as it is), it
    goes out anyway with `upAt` null. A failed send is tried again every 10
    minutes.
  - Firestore: `households/{householdId}/letters/{yyyy-MM-dd}` with `text`
    (1-1000 characters), `day` (`yyyy-MM-dd`, the document id), `writtenAt`,
    `sentAt` (server time), `upAt` (the morning time, or null) and `source`
    (`ON_DEVICE` / `IN_CLOUD`). Only the household's kiosk may create or
    update (sending a day again overwrites it); members may read; nobody
    deletes.
  - Debug builds: "Write the letter now" (from today's notes so far; they
    are then deleted) and "Send the letter now" (as if the morning were
    now). The 19:00 and next-day rules hold in debug builds too (owner,
    2026-12-01; they were dropped there before, so the demo needed no night).
  Why: Kenichi reads one letter about yesterday on the morning train, and
  it arrives when the room wakes up; the day's notes never leave the
  terminal, only the finished letter does.

- **Ano's illustration: scene on the device, picture in the cloud, the
  person's character made once with consent** (owner, 2026-11-29: build it
  now, including the character; follows `docs/experience.md` section 7,
  "Ano's illustration"; details marked "Claude" where not owner-set):
  - Scene on the kiosk: once the letter's text is final (after the
    letter's cleanup), the kiosk asks the same tiers (on-device PREVIEW,
    then STABLE, then cloud; text only, the finished letter in; the cloud
    gets it with registered names replaced by "someone") for one calm,
    everyday moment as a JSON object: `place`, `activity`, `objects` (0
    to 3) and `timeOfDay` (morning / afternoon / evening / night). Prompt
    and checks: kiosk `letter/ScenePrompt.kt`, `letter/SceneText.kt`.
  - Checked in pure code, otherwise no scene and no picture: exactly the
    four keys and their types; lower-case plain words, each field at most
    40 characters; no off-limits word (the letter's list plus bed, sleep,
    dressing and clothes, health aids, crying, being alone; Claude); no
    registered name and no word the letter only writes as a name (Claude);
    the activity's things must be words of the letter (Claude); a place
    the letter does not mention becomes the generic "home", which adds
    nothing the letter does not imply (coordinator, 2026-11-29, for the
    demo); objects it does not mention are dropped (Claude). Sleep and nap
    words stay off-limits (coordinator, 2026-11-29). Only a model that
    fails falls through to the next tier; an invalid answer is simply no
    scene, so it never puts an on-device tier on cooldown or sends the
    letter to the cloud (Claude). The quiet day gets no scene. A scene that
    cannot be written never holds the letter back.
  - Sent with the letter: `households/{id}/letters/{day}` gains `scene`
    (null, or the map of exactly the four fields). The kiosk keeps the
    waiting letter's scene on the device with it until the morning send.
    *Amended (2026-11-30): the scene may also carry an optional `people`
    (0-3 registered names), see "A home's people: one list, each with
    Ano's portrait".*
  - The person's character: `households/{id}/character/main` (`image` as
    a base64 JPEG string, `createdAt`, `createdBy`, `consent` must be
    true), made once by a family member with the person's consent from
    one photo; re-making replaces it. The photo itself is not stored.
    Family members create, update and delete; members (the kiosk too) read.
    *Superseded (2026-11-30) by "A home's people: one list, each with
    Ano's portrait": `character/main` is gone (rules removed, no client
    uses it); every registered person has a portrait in
    `portraits/{personId}`, drawn from the photo they agreed to, which is
    kept in `people/{personId}`.*
  - The picture: `households/{id}/illustrations/{day}` (`image` base64
    JPEG, `day`, `createdAt`, `createdBy`, `source` must be `IN_CLOUD`,
    `model`), one per letter day, made in the cloud by a family phone from
    the scene and the character, shared by every family phone. The first
    writer wins (no update); nobody deletes.
    *Amended (2026-11-30): drawn from the scene and the portraits of the
    people it names; a scene naming nobody is drawn with no people, so
    "no character, no picture" no longer applies.*
  Why: words stay the letter and the picture only warms it; the small
  on-device model only describes the scene, while the house style and the
  promises live in a fixed template; no camera image is ever used, and the
  likeness comes from a character made once with consent, never from the
  photo again.
  *Partly superseded (2026-11-30): the likeness now comes from each
  person's portrait, and the photo they agreed to is kept and may be sent
  again ("Draw again"). Still true: no camera image is ever used, and the
  image model never gets a name.*

- **A home's people: one list, each with Ano's portrait** (owner,
  2026-11-30; supersedes the picture character of the entry above and the
  kiosk-only reference faces of "Registered faces may be named in
  captions"; the UI follows the owner's mockup boards, with the person card
  added later the same day; details marked "Claude" where not owner-set).
  The owner's line: face images are fine; what must never happen is a
  photo taken without the person's OK going to the cloud. Earlier the same
  day the character was to be drawn on the terminal from the "Add a person"
  shot, sent to the cloud once and never stored (commit 626ad0e, groundwork
  only); this replaces that too.
  - One list per home, shared by the terminal and the family phones, at
    most 4 people (the kiosk's face collage limit, `MAX_FACES`). A person
    is added on the terminal ("People" > "Add a person": a name and one
    live camera shot) or on a family phone (a name and a photo taken or
    chosen). Either way the face is used for both: the Android terminal's
    on-device face naming in the notes and the person's portrait. The iOS
    terminal gets the same People screens but has no face naming.
  - Consent is given at the photo, and each "Add a person" screen says so
    in small text. Terminal: "Taking the photo means this person agrees: it
    is shared with the family's phones, and sent to the cloud so Ano can
    draw them." Family: "Use a photo only with this person's OK. Sending it
    shares it with <Home>'s terminal, and the cloud draws them from it."
    There is no drawing switch: every person gets a portrait.
  - Firestore (rules in commit 3e3828e; the owner deploys them):
    `households/{id}/people/{personId}` (a Firestore auto ID) with `name`
    (1-20 characters, as typed), `face` (the photo the person agreed to:
    base64 JPEG, upright, no EXIF, long edge at most 768 px, head and
    shoulders where possible; at most 300000 characters), `addedAt` (server
    time), `addedBy` (the writer's uid) and `consent` (must be true); an
    update keeps the name and replaces the face. `portraits/{personId}`
    (the same ID) with `image` (base64 JPEG, 1:1, at most 900000
    characters), `createdAt`, `createdBy` and `model`. Members get and
    list; the family or the household's kiosk write and delete.
    `character/main` is gone: its rules are removed (denied by default)
    and no client uses it. Names are stored in Firestore, as the letters
    already contain them; they are never sent to a cloud AI model.
  - The portrait is drawn in the cloud with `gemini-2.5-flash-image`
    through Firebase AI Logic, from the stored face photo and the fixed
    `characterPrompt()` (`shared/core`, unchanged words), square. "Draw
    again", on the terminal or a family phone, sends the stored photo once
    more, with no extra confirmation. At start and when it pairs, the
    terminal uploads its local people not yet in Firestore, then draws
    every missing portrait; nothing is uploaded before pairing.
    *Amended (2026-11-30, owner): one look for every picture Ano draws,
    portraits and the day's pictures: the house style is now a fine pen
    line with soft, transparent watercolour on cream paper (`#FBF8E7`),
    with the same simple dot-eye face for everyone (likeness only from
    hair, glasses and clothes). The ink-and-marker look drifted into
    anime-like portraits (bold black outlines, solid black hair), faces
    varied in detail, and backgrounds varied between white and cream.*
    *Amended (2026-11-30, owner): portraits are drawn from the photo and the
    words only. A bundled style-reference sheet was tried and dropped: the
    image model copied the sheet's people (a short-haired boy came back with
    the sheet's bob), whichever image went first. The framing numbers and
    the paper colour were measured from the portrait the owner chose, and
    the rules now say the hair matters most and comes from the photo.*
  - The Android terminal follows the list: for a person added on a phone
    it downloads the face, ML Kit must find exactly one face (as in
    registration), and the crop joins the local face index
    (`noBackupFilesDir/faces`, with a name-to-personId map beside it); a
    newer face is registered again; a removed person is forgotten. A photo
    with no detectable face keeps the person for portraits only (logged,
    not recognised). "Forget <name>" on the terminal, or "Remove <name>" on
    a phone, deletes the person and the portrait for the whole home.
  - The day's picture: the letter's scene gains an optional `people` (0-3
    registered names in the moment). Only an on-device answer may name
    them; the kiosk keeps only exact (case-insensitive) matches to
    registered names, at most 3, in the answer's order, and only names the
    letter mentions (Claude). The cloud tier never gets names, and the iOS
    kiosk omits the key (absent is nobody). A family phone sends the named
    people's portraits as images (in that order, skipping anyone without a
    portrait), then the scene prompt (Android `pictures/PicturePrompt.kt`
    and iOS `PicturePrompt.swift`, word for word). A scene naming nobody,
    or nobody with a portrait, is drawn with no people (place and objects
    only). The image model gets portrait images, never names.
  - UI: one person card on every app, after "Add a person" and when a
    person is tapped: the name; two tiles side by side, "Photo" (the stored
    photo) and "Ano's picture" (the portrait; a spinner and "Ano is drawing
    <name>..." while it is drawn), with no route patch on this card;
    "Forget <name>" (terminal) or a red "Remove <name>" (family) under the
    photo, both asking first; "Draw again" under the portrait; "Done". The
    terminal's People panel shows each person's portrait (the face crop
    until one exists) and the line "Only with the person's OK. Shared with
    the family's phones. Tap a person to see them."; a home's settings in
    the family app list "People at <Home>'s home" with a gold "Add a
    person" (gone at 4). No first-run character step and no character row
    anywhere.
  Why: the owner's line puts privacy at consent for the photo, not at where
  the image is kept. One shared list means a person is registered once, and
  the family sees the same people the terminal names; a portrait per person
  lets the day's picture show who was there while the cloud still gets no
  camera image and no name (Claude, from the owner's line).

## Family side

- **The family side is an app, not a website** (decided 2026-11-16).
  Photo selection needs on-device library access, so an app is required
  anyway; timeline, notices, and photo selection live in one app.
- **Photo auto-selection with AI** (owner's proposal, 2026-11-16): the
  family app scans the family phone's own library on-device, prefers
  photos with faces, excludes screenshots/documents/blurry shots, ranks
  by smile/recency/diversity, and uploads only the selections for the
  home frame. The family keeps an always-available exclude control.
- **Scan policy: first scan covers the last month; later scans are
  incremental** - only media added since the last scan timestamp
  (decided 2026-11-16).
- **App names/labels**: family = "Letter" (changed 2026-11-20 from
  "Anohini Letter", which the launcher truncated), kiosk =
  "LetterHome" (changed 2026-11-20 from "Anohini Letter Home", which the
  launcher truncated; "Home", not "Kiosk" - confirmed 2026-11-16), verify = "Anohini Letter Verify". Package names:
  `com.anohini.letter.family`, `com.anohini.letter.kiosk`,
  `com.anohini.letter.verify` (all under the Anohini namespace; an early
  `com.haptlab.*` package for the verification app was renamed).

## Process

- **All documents, code comments, and UI strings are in English**
  (decided 2026-11-16; the submission requires English materials anyway).
- **Monorepo with two product apps under `apps/` plus a shared design
  system built first** (decided 2026-11-16). Both platforms eventually
  (iPhone/Android); Android first. The shared design language is
  Material 3; Compose Multiplatform is the path for sharing UI code and
  tokens with iOS later.
- **Kiosk background: Ano's room video** (owner, 2026-11-20). The kiosk
  shows Ano (the 144 girl) in her room as a portrait video, fitted to the
  screen width and aligned to the bottom; the wall colour `#ECD4CC`
  (sampled from the clips, not a brand token) fills the space above, where
  the clock and the latest note sit. The top 48 px of each clip (a wooden
  ceiling trim) is cropped on import. The family photo frame stays one
  menu tap away ("Show family photos"). Clips: Kling 4.0, 720p, 5 s, from
  `anohini-docs/images/ano/motion-1/`. Poses form a clip graph: a request
  takes the shortest chain of clips, switches only at clip boundaries
  (every clip starts and ends on a keyframe, so nothing cuts), the latest
  request wins, holdable poses loop, and one-shot poses (stretch, point at
  the photo, letter done) play once and return to idle. She rests still on
  the last frame of a held pose and plays its hold clip once about every
  minute (45-75 s); a request while resting starts at once. One menu button at
  the top-right holds Ano's motions and the settings.
- **Brand assets come from the anohini-docs repo** (owner instruction,
  2026-11-16): symbol and wordmark live in `branding/`.
- **App icons: Ano at a window** (owner, 2026-11-20; replaces the earlier
  `anohini-square-indigo.png` launcher icon). Ano leans on the window sill,
  chin on her hand, sleepy half-closed eyes, an envelope on the sill. Android
  uses a round window (adaptive icon with a monochrome layer); iOS uses a
  rounded-square window. Home (kiosk) shows Ano chin on hand in a Warm Gold
  felt frame; Family shows Ano handing a letter in a Soft Silver one (gold =
  on the device, silver = through the cloud, as in the route badge). Art lives
  in `anohini-docs/images/ano/icon-1/`.
- **Family icon: the postal cat** (owner, 2026-11-23; replaces Ano in the
  Family icon). The postal cat carries Ano's letters to the family, so it
  holds an envelope in both paws in the Soft Silver window. One silver band,
  as wide as Home's gold band (window edge at the same radius); the cat and the
  letter are in the same colours as the cat in Ano's room. Home keeps Ano. Art
  lives in `anohini-docs/images/ano/icon-2/`.
- **The postal cat collects Ano's letters** (owner, 2026-11-23). The cat is
  named Nihi (ニヒ). When Ano posts a letter, the mailbox notices it and
  tells the post office; Nihi comes to collect it 5-10 minutes later, every
  time (it is mostly idle).
  It waits until Ano rests at the desk (not at night, during a rest, or while
  the wall frame is being changed), walks in from the bottom-left along the
  front of the desk, takes the letter out through the mailbox's front door,
  holds it up to the viewer, stows it in its satchel, nods to Ano and leaves to
  the left; Ano follows it with her eyes, is surprised, smiles and waves. No
  letter in the box, no cat; letters posted before it arrives go with it in
  one visit. The visit is one uninterrupted plan (about 35 s).
- **The posting clip stays as it is** (owner, 2026-11-24). A remake of
  `r04-post-to-D` (paper folded twice, pen put back, the letter put into a
  small envelope, an envelope that fits the slot) was made and rejected: the
  Kling takes kept small faults (a head jump at the start, the letter and
  envelope swapping places, the pad fading in), and fixing them all was not
  worth the time. The original 10 s clip, with the sheet turning into the
  envelope, remains. The remake material is in the git-ignored
  `apps/verify/build/ano-room-3/posting-final/`.
- **The room menu opens on two items** (owner, 2026-11-24): "Show pairing
  code" (formerly "Pair another phone") and, in debug builds, "Debug", which
  holds everything else (Ano's motions, settings, debug actions). Nothing under
  the clock (the pairing card, the family's words) may cover the wall frame:
  the block stops 8 dp above it, and both cards are compact enough to fit.
- **Faces are in the main menu as "People"** (owner, 2026-11-29; amends the
  item above). Face registration is a real feature, not a debug tool: in every
  build the menu's first page has "Show pairing code" and "People" ("Debug"
  stays last in debug builds; release builds keep Ano's motions and "Show
  family photos" on the same page). "People" opens a felt card with few words:
  the registered people as felt name patches (the face crop, shown only on the
  kiosk, and an "x" that asks "Forget <name>?"), one line "Only with the
  person's OK. Faces stay on this terminal.", and an "Add a person" pill (the
  existing name-plus-one-shot flow). "Remember a face" and "Forget faces" are
  gone; only the debug "Import sample faces" stays on the debug page. With
  `FACE_NAMES_ENABLED` off there is no "People" entry.
  *Amended (2026-11-30) by "A home's people: one list, each with Ano's
  portrait": each patch shows the person's portrait (the face crop until one
  exists) and opens the person's card, where "Forget <name>" now lives (the
  "x" is gone); the line is now "Only with the person's OK. Shared with the
  family's phones. Tap a person to see them."*
- **The wall photo survives a restart** (owner, 2026-11-28). The kiosk
  remembers on the device which photo hangs (its id only). After a restart,
  if the family still has that photo, it is on the wall from the start (it
  fades in; Ano does not carry it in), and the next swap is 5-10 minutes
  later. Otherwise (nothing saved, the photo deleted, or it cannot be
  decoded), the first photo is hung right after start, as before. Why:
  re-hanging the photo on every launch looked like a glitch.
- **Night follows the room's light, not the clock** (owner, 2026-11-28;
  supersedes the clock window of "Kiosk night theme 19:00-06:00 on Deep
  Indigo"). There is no night time window. Night starts when the camera sees
  the room go dark (the lights off); while the room is lit, Ano stays in the
  room, whatever the time; when the room turns light again (morning light,
  the lights on), she comes back with the morning sequence. The kiosk's night
  theme follows the room's night. The camera's frames give one number each,
  their mean luma (0-255); nothing else is used, logged or kept. Values
  (kiosk `night/RoomLight.kt`): the mean is smoothed first (a moving average
  with a 2 s time constant, so a dip of a second seldom changes anything), then dark
  below 60 for 20 s, bright above 90 for 20 s (thresholds calibrated on the
  Pixel on 2026-11-28: lit room 118-160, lights off 11-44; both holds
  owner-set on 2026-11-28; in between keeps the state), and
  a 10 s warm-up for the first decision after start. Pauses in the samples (a
  caption running) do not count, and do not reset a pending change. Without
  the camera the room stays day. Why: the terminal should go to bed when the
  room does, not at a fixed hour; while the room is lit and people are up,
  Ano stays with them. The switch is an instant cut, no fade (owner,
  2026-11-28): the room goes straight from day to night and back, and the
  theme switches with the picture, not before it.
- **The night starts on the day pose; reading by the lamp (r15) is retired**
  (owner, 2026-11-29; take v2 of the clip approved as it is). The night's cut
  goes from her rest at the desk (D) to the same chin-on-hand pose in the
  night light, the lamp on (`D-night`), so the cut changes only the light;
  mid-motion, the cut first waits up to 15 s for her to come to rest (both
  kiosks). She stays so 5 s, raises her chin, touches the lamp shade, the
  lamp goes out, gives a small sleepy smile and leaves to the right; the dark
  empty room keeps the chair where it stands by day (`r17b`), so the
  morning's cut to the empty day room is only light too. One 10 s clip,
  `D-night-to-r17b` (`ano_dnight_to_r17` in the app); `r15-to-r17` is no
  longer used.
- **Development is executed by Claude Code** on the owner's Mac
  (decided 2026-11-16); this documentation set is the handover.
  The owner runs builds and the physical device; errors come back as text.

## Schedule decisions

- The owner does **not** attend EdgeTech+ 2026 in person (decided
  2026-11-15), so Nov 18-20 are available for implementation.
- Submission target is **Nov 30**, ahead of the Dec 1, 07:00 JST deadline.
- Full calendar-aware plan: `docs/schedule.md`.
