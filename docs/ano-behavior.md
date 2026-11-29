# Ano's behaviour on the home terminal

Status: draft for the owner's review, 2026-11-23 (regenerated motion-2 room; Nihi, the postal cat).

Ano is not decoration. What Ano does in the room **is** the state of the
app. Teruko never reads a status line; she sees Ano writing, Ano holding up
a photo, Ano asleep. Every motion therefore has one meaning, and every state
that matters to Teruko has one motion. Ambient motions exist only to show
that nothing is happening.

## Principles

1. **One meaning per motion.** A motion that signals a state is never used
   as idle decoration, so Teruko can learn it.
2. **Motion follows the app, not the menu.** In release builds Ano's
   motions are driven only by app events. The motion menu is a debug and
   demo tool.
3. **Events beat ambience.** An event motion interrupts an ambient one at
   the next clip boundary. Ambient motions never interrupt an event.
4. **Ano never mirrors Teruko.** Ano reacts to what the app does (writing,
   sending, delivering, resting), never to Teruko's body, mood or health.
5. **Quiet by default.** Most of the time Ano rests still. Motion is rare,
   so it is noticed.

## State to motion

The room is motion-2 (`anohini-docs/images/ano/motion-2/`): no window, a small
brass nail on the wall, and the family's photo in a large frame hung on it.
Once a photo hangs, the app draws the frame (with the photo) over every clip
without it, day and night, and Ano passes in front of it; the clips with the
frame in the video are only the hanging, taking down and looking-at-the-photo
ones. Landscape photos fill the frame (cropped at the edges); portrait and
square photos are shown whole on a paper-coloured mat inside the landscape
frame. On the desk, where the photo stand used to be, stands a small red post
box (the mailbox) with its flag folded down; the flag never moves (the app
draws nothing over it). By day the desk lamp is always on (at night she touches
its shade and it goes out before she leaves).

| App state | Ano does | Clips | What it tells Teruko |
| --- | --- | --- | --- |
| Nothing happening (day) | Rests chin on hand; about once a minute a small idle movement | `idle` | Ano is here, all is calm |
| Ano is looking (camera frame taken) | Glances up from her rest (the idle clip, played now) | `idle` | Ano notices her, lightly |
| Writing a note (captioning) | Takes the pen and writes | `D-to-r04`, `r04-hold` | Ano is writing about the moment |
| Note sent to the family | Finishes writing, folds the letter into an envelope, leans to the mailbox and posts it into the slot, puts the pen down and rests (10 s) | `r04-post-to-D` (after `D-to-r04` / `r04-hold`) | Ano told the family |
| Note kept (same situation, not sent) | Puts the pen down | `r04-to-D` | Ano noted it, nothing sent |
| A letter was posted | 5-10 minutes later Nihi, the postal cat, walks in, takes the letter out of the mailbox, holds it up, stows it and leaves; Ano watches, is surprised, smiles and waves | `D-to-r21`, `r21-to-r22`, `r22-to-r23`, `r23-to-D` | The letter is on its way to the family |
| A family photo is on the wall (first after start) | Pushes the chair aside, walks out, carries the framed photo in, hangs it on the nail, puts the chair back and sits | `D-to-r09b`, `r09b-to-r18c`, `r18c-to-r19` | The family's photo is with her |
| Time for the next photo (every 5-10 minutes, with two photos or more) | Takes the frame down, carries it out, brings the next one in and hangs it | `r19-to-r18c`, `r18c-to-r09b`, `r09b-to-r18c`, `r18c-to-r19` | Something new from the family |
| Teruko asked Ano to rest | Falls asleep at the desk until the rest ends | `D-to-r08`, `r08-hold`, `r08-to-D` | Ano is not looking now |
| Room goes dark (night) | The camera sees the room go dark (the lights off for about 20 seconds, whatever the time). If she is in the middle of a motion, the night first waits up to 15 s for her to come to rest (after Nihi's visit, see Timing). Then the room cuts at once (no fade) to night: Ano in the same chin-on-hand pose at the desk, in the night light with the lamp on, so from her rest at the desk only the light changes. She stays so for about 5 s, then raises her chin, touches the lamp shade, the lamp goes out, she gives a small sleepy smile and walks out to the right; the room stays empty and dark, the chair where it stands by day. The kiosk's night theme switches on the cut's first frame. Once the room has stayed dark for 10 minutes (from 19:00 on), Ano writes the day's letter on the device from the day's notes (no motion for it: she has gone to bed); the notes are then deleted (see "The daily letter" in `docs/decisions.md`) | cut to `D-night` (the clip's first frame), hold, `D-night-to-r17b`, rest on `r17b-night-empty-day-chair` | Good night: Ano has gone to bed too |
| Room is light again (morning) | The camera sees the room light again after the night (morning light or the lights on, for about 20 seconds): the room cuts at once (no fade) to day (empty; from the dark empty room only the light changes), Ano walks in from the right, sits and stretches. The day theme comes back on the cut's first frame. If it is the next morning (from 04:00 on), the letter written in the night goes out to the family with this time as the time she is up | cut to `r09-empty`, `r09-to-D`, `D-to-r06`, `r06-to-D` | Good morning; the letter goes out |
| Daily letter sent (morning) | Once the letter has gone out to the family (the morning's send, or the 09:00 one, a retry, debug "Send the letter now"), she posts it as soon as she rests at the desk by day with nothing else going on, so after her morning walk-in and stretch: she takes the pen, then folds the letter and posts it into the mailbox (no own clip yet: the note's posting). It is a letter in the mailbox like any other, so Nihi comes for it 5-10 minutes later. Letters sent before she could post them make one posting (Android; the iOS kiosk has no daily letter yet) | `D-to-r04`, `r04-post-to-D` | Yesterday's letter reached the family |
| Camera off (permission denied) | Ano away from the desk (the empty room). The clips exist now ("Step out" in the motion menu); the camera-off event is not wired to them yet (see the open questions) | (`D-to-r09`, `r09-hold`, `r09-to-D`) | Ano cannot see now |
| Long quiet afternoon (ambient) | Tea, the plant, looking at the photo on the wall, in turn | `r10`, `r14`, `r19-to-r20`, `r20-hold`, `r20-to-r19` | Nothing is happening, life goes on |

The window motion (`r07`) is gone with the window; looking at the photo (`r20`,
only while a photo hangs) takes its place. `r11` (pointing at the photo stand)
is dropped with the stand. `r13` (holding up the sealed envelope) is dropped
too: Ano posting the letter into the mailbox (`r04-post-to-D`) replaces it.

The wall photo has its own schedule, not the ambient one. The photo that hangs
is remembered on the device: after a restart, the same photo is on the wall
from the start (it fades in; she does not carry it in) if the family still has
it, and the next swap is 5 to 10 minutes later. Otherwise the first photo is
hung right after the kiosk starts (as soon as Ano rests at the desk), as before.
A restart while she is changing the frame starts with an empty wall and that
first hang. Then the next one comes every 5 to 10 minutes (only with two photos
or more). A hang or swap never happens at night, never while a note
is being written or the letter goes out, and waits until Ano rests at the desk.
A note written while she carries the frame is not lost: the writing and the
letter follow once the frame hangs.
A photo the family deletes comes off the wall at once, behind a fade, as soon
as the frame is not in the video; the next photo, if any, is hung after that.

**Seeing the photo large** (owner, 2026-11-29; Android and iOS). While a photo
hangs (not while she carries it, not on an empty wall), a tap on the wall frame
shows that photo large over the room: the whole photo fitted to the screen over a
blurred copy of itself, with the family's words under it on the felt words card
when it has words (at night too, though the room hides them under the clock). At
night it is veiled like the room's photos. The room plays on underneath. A tap
anywhere, Back (Android) or 30 s without a touch closes it, and so does the photo
leaving the wall (she starts taking the frame down, or the family deletes it). The
frame's tap area is the hung frame's overlay box mapped onto the screen with the
video; it takes the tap, so debug builds do not caption on it and the menu stays
shut. TalkBack and VoiceOver read the frame as "Photo from the family, tap to see
it large".

"Step out" (`D-to-r09`, `r09-hold`, `r09-to-D`) is in the motion menu, and the
morning cuts to the empty room (`r09-empty`) and brings Ano in with `r09-to-D`.

## Under the clock

The wall above Ano's head holds the embroidered clock and date, and with them
two things (owner, 2026-11-24):

- **The route patch of the last note, beside the date.** The embroidered word
  patch of the side that wrote the last note Ano wrote since the kiosk started:
  gold "On device" or silver "On cloud", an embroidered badge sewn onto the wall
  with a soft shadow like the felt pieces. It sits on the empty wall to the right
  of the date, centred on the middle of the date's capital letters (not on the
  text's line box), with its right edge at the right edge of the clock digits, so
  it reads as part of the clock. It is about 104 dp wide, never taller than one and
  a half date lines, at least 16 dp from the date and 4 dp clear of the clock
  digits above (it shrinks to stay clear); a long date or a narrow screen shrinks
  it, down to 62 dp, and below that it simply follows the date. It
  reads as the current mode and is always true, because it is the route of a note
  that was really written. Nothing shows before the first note; its place is kept,
  so nothing moves when it appears, and a change of route cross-fades. It stays at
  night, dimmed with the room.
- **The family's words while their photo hangs, under the clock.** A family
  member may send a few words (up to 80 characters) and their name with a photo.
  A felt card ("From Haruto", or "From your family" without a name, over the words
  in up to three lines) fades in once Ano has hung that photo (`r18c-to-r19` has ended), never
  while she carries it in. It stays while the photo hangs and fades out when she
  starts to take the frame down (`r19-to-r18c`), at once when the family deletes
  the photo (before the frame comes off the wall), and at night; in the morning it
  comes back if the same photo still hangs. The next photo's words fade in only
  after that photo is hung; a photo without words shows no card. When the pairing
  code is shown, it takes this place first.

For demos, the debug menu's "Show a family message" makes the sample ("From
Haruto: We won on Sunday!") the words of every wall picture without its own
(the placeholders too), so the card shows without the family app.

## Poses and their clips

The clip graph (`apps/kiosk/.../room/ClipGraph.kt`): poses are nodes, clips
are edges; 32 of the delivered motion-2 clips are in it (27 of 5 s; the posting,
three of Nihi's and the night's of 10 s). `r15-to-r17` (reading by the lamp) is
retired (2026-11-29): the night starts on the day pose.

| Pose (keyframe) | Reached by | Hold | Leaves by |
| --- | --- | --- | --- |
| Idle (`D`) | - | `idle` | - |
| Write a letter (`r04`) | `D-to-r04` | `r04-hold` | `r04-to-D` (a kept note), `r04-post-to-D` (a sent note, see below) |
| Stretch (`r06`) | `D-to-r06` | - (one-shot) | `r06-to-D` |
| Nap (`r08`) | `D-to-r08` | `r08-hold` | `r08-to-D` |
| Step out (`r09`) | `D-to-r09` | `r09-hold` | `r09-to-D` (also the morning) |
| Tea (`r10`) | `D-to-r10` | `r10-hold` | `r10-to-D` |
| Post the letter (a motion, not a place) | `D-to-r04` first if she is not writing, then `r04-post-to-D` | - | ends at Idle |
| Water the plant (`r14`) | `D-to-r14` | `r14-hold` | `r14-to-D` |
| Night at the desk (`D-night`) | cut (no fade; from the day rest only the light changes) | - (rests on the clip's first frame, about 5 s) | `D-night-to-r17b` (`ano_dnight_to_r17` in the app, 10 s): touches the lamp, it goes out, a sleepy smile, out to the right; its only way out |
| Night, empty room (`r17b`) | `D-night-to-r17b` | - (rests on its last frame; the chair as by day) | cut to the morning |
| Out, chair moved (`r09b`) | `D-to-r09b` | - | `r09b-to-r18c` (carrying a frame in) |
| Hang the frame (`r18c`) | `r09b-to-r18c`, `r19-to-r18c` | - | `r18c-to-r19` (hung), `r18c-to-r09b` (carried out) |
| Look at the photo (`r20`, photo hung only) | `r19-to-r20` | `r20-hold` | `r20-to-r19` |
| Nihi at the mailbox (`r21`, plan only) | `D-to-r21` | - | `r21-to-r22` |
| Nihi stowed the letter (`r22`, plan only) | `r21-to-r22` | - | `r22-to-r23` |
| Nihi has gone (`r23`, plan only) | `r22-to-r23` | - | `r23-to-D` |

`r19` is Idle with the frame hung: the clips that start or end there show the
frame in the video. `r04-post-to-D` is never on a route (r04 to D is
`r04-to-D`); it plays only as the posting motion. The frame clips
(`r09b-to-r18c`, `r18c-to-r19`, `r19-to-r18c`, `r18c-to-r09b`) play only inside
the wall-frame plans. Nihi's clips (`D-to-r21`, `r21-to-r22`, `r22-to-r23`,
`r23-to-D`) are never on a route either: they play only as his visit, one plan.
They have no frame in the video (the app draws the hung frame over them; Ano and
Nihi stay far below it).

## Timing

- An event waits for the current clip to end (at most 5 s); a resting Ano
  starts at once.
- Ambient motions start only after 15 minutes without events, at most one
  every 20 minutes, and only between 09:00 and 18:00.
- Rest and night override everything else until they end, except Nihi's visit:
  they wait until it has ended (the night at most 60 s; then it cuts to the
  night anyway, see Nihi below). Then, while she is in the middle of a motion
  (walking, posting, carrying the frame), the night's cut waits up to 15 s more
  for her to come to rest, so it never jumps out of a clip and, from her rest
  at the desk, only the light changes (2026-11-29). Resting in another place
  (tea, a nap, the plant, looking at the photo, stepped out), it cuts at once.
- Night and morning follow the room's light as the camera sees it, not the
  clock (owner, 2026-11-28); there is no night time window. While the room is
  lit, Ano stays in it, whatever the time. Each frame sampled for motion (every
  250 ms) gives one number, its mean luma (0-255); nothing else of the picture
  is used or kept. The mean is smoothed first (a moving average with a 2 s
  time constant), so a dip of a second (someone passing close to the camera,
  auto exposure hunting) seldom changes anything (in a dimly lit room it can
  restart a switch to bright that is on its way), while someone standing in
  front of it for several seconds does. The room turns dark when the smoothed mean
  stays below 60 for 20 s, and bright again when it stays above 90 for 20 s;
  a value in between keeps the current state and drops a change on its way.
  After the kiosk starts, the first decision comes after a 10 s warm-up (auto
  exposure settles): dark if the smoothed mean is then below 60, otherwise
  bright, so a start in a dark room is night within about 10 s. Pauses in the
  samples (a caption running, a face request, the app in the background) do
  not count, and do not reset: a change on its way, or the warm-up, goes on
  from where it was. Dark starts the night; light again after a night
  brings the morning ("first movement" is not used). Without the camera
  (permission denied, a camera error) the room stays day. The thresholds
  were calibrated on the Pixel on 2026-11-28 (smoothed mean: lit room
  118-160, lights off 11-44; `night/RoomLight.kt`).
- The switch between day and night is an instant cut, no fade (owner,
  2026-11-28): the room goes straight from the day room to Ano at the desk in
  the night light (the same pose as her day rest, 2026-11-29), and from the dark
  empty room to the empty day room (the chair stands the same in both).
- The kiosk's night theme (Deep Indigo ground, silver clock, dimmed photos,
  route patch and menu button) follows what the room shows: it switches, with
  the wall above the video, on the frame where the new clip of the night's or
  the morning's cut first shows (the player reports that first frame; at most
  1 s after the cut if it never does), not before it (while the night waits for
  Nihi, the clock stays day over the day room), debug "Night now" and "Morning
  now" included. The night's rules (no Nihi visit, no frame change) apply at
  once, from the moment the room turns dark. A debug night or morning is not
  undone until the light changes.
- For calibration, the debug line shows the light: "light 137 (bright)",
  "light 8 (dark)", "light 30 (warming up)" before the first decision, or
  "light -" without a camera. Logcat tag `RoomLight` logs the mean and the
  state every 30 s, and each change.
- Nihi comes 5 to 10 minutes (random) after the first letter waiting in the
  mailbox, every time. Letters posted before he arrives go with him in the same
  visit (the first letter sets the time; later ones do not move it). No letter in
  the box, no visit. For testing and demos, the debug menu has "Post a letter (no
  note sent)" and "Nihi comes now".
- He waits like the wall frame: by day only, until Ano rests at her desk with
  nothing else going on (no note being written, no wall-frame change or other
  plan, no nap or other motion, no request waiting). If both are due at the same
  free moment, whichever asks first goes first; the other waits for the next.
- The visit is one uninterrupted plan (about 35 s). A request during it (writing,
  posting, a nap, the motion menu) waits until she has waved and is back at the
  desk. The night waits for Nihi to leave: the room turns dark only after her
  wave, but it waits at most 60 s (owner, 2026-11-28); then the night cuts
  anyway (once she is at rest, at most 15 s more), and the cut ends the visit. The letters leave the mailbox when
  he takes them out (`r21-to-r22`): letters he took before the cut are delivered;
  letters still in the box stay there, and he comes for them again by day (at
  the first free moment, as his time has passed).
- Nothing plays while the kiosk is not on screen (another app in front, the
  screen off): a motion asked for meanwhile (Nihi's visit, a frame change) waits
  on its first frame and plays once the room is back. A room video that fails,
  or stands still mid-clip for 5 s while the room is on screen, starts again
  with a new player from where Ano is (that clip from its start) instead of
  staying frozen until the app restarts (2026-11-28; logcat tag `AnoPlaylist`).
- The mailbox lives in memory only: letters still waiting when the app restarts
  are forgotten, and Nihi does not come for them.
- The daily letter follows the same night and morning (owner, 2026-11-29): it is
  written once the room's night has lasted 10 minutes (debug builds: 1 minute),
  from 19:00 on, or at 23:30 if the room never went dark; it goes out at the next
  morning's light (from 04:00 on), or at 09:00 without a morning. Debug builds
  drop the 19:00 and 04:00 rules, so the light can be tried at any hour, and the
  debug menu has "Write the letter now" and "Send the letter now". Once a letter
  has gone out, Ano posts it in the room (the table above). The debug line
  shows "letter 12 notes, 2026-11-29 waiting (on device)" (counts and days, never
  the text); logcat tag `DailyLetter`.

## Open questions for the owner

- Should the "Ano is looking" glance happen on every camera frame, or only
  when a note is about to be written?
- Is "away" (empty room) the right picture for "camera off", or should it
  mean something else?
