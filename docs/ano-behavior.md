# Ano's behaviour on the home terminal

Status: draft for the owner's review, 2026-11-20.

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
ones.

| App state | Ano does | Clips | What it tells Teruko |
| --- | --- | --- | --- |
| Nothing happening (day) | Rests chin on hand; about once a minute a small idle movement | `idle` | Ano is here, all is calm |
| Ano is looking (camera frame taken) | Glances up from her rest (the idle clip, played now) | `idle` | Ano notices her, lightly |
| Writing a note (captioning) | Takes the pen and writes | `D-to-r04`, `r04-hold` | Ano is writing about the moment |
| Note sent to the family | Finishes, holds up the sealed envelope, puts it down | `r04-to-r13`, `r13-to-D` | Ano told the family |
| Note kept (same situation, not sent) | Puts the pen down | `r04-to-D` | Ano noted it, nothing sent |
| A family photo is on the wall (first after start) | Pushes the chair aside, walks out, carries the framed photo in, hangs it on the nail, puts the chair back and sits | `D-to-r09b`, `r09b-to-r18c`, `r18c-to-r19` | The family's photo is with her |
| Time for the next photo (every 5-10 minutes, with two photos or more) | Takes the frame down, carries it out, brings the next one in and hangs it | `r19-to-r18c`, `r18c-to-r09b`, `r09b-to-r18c`, `r18c-to-r19` | Something new from the family |
| Teruko asked Ano to rest | Falls asleep at the desk until the rest ends | `D-to-r08`, `r08-hold`, `r08-to-D` | Ano is not looking now |
| Room goes dark (night) | The room turns to night with Ano reading her letter by the lamp; about 5 s later she switches the lamp off and walks out to the right; the room stays empty and dark | fade to `r15-night`, `r15-to-r17`, rest on `r17-night-empty` | Good night: Ano has gone to bed too |
| Morning, first movement | The room turns to day (empty), Ano walks in from the right, sits and stretches | fade to `r09-empty`, `r09-to-D`, `D-to-r06`, `r06-to-D` | Good morning; the letter goes out |
| Daily letter sent (morning) | Holds up the envelope | `D-to-r13`, `r13-to-D` | Yesterday's letter reached the family |
| Camera off (permission denied) | For now nothing shows it: the room card that said so is gone, and the motion-2 "away" clips do not exist yet. Once `D-to-r09` and `r09-hold` land, Ano will be away from the desk | (`D-to-r09`, `r09-hold`) | Ano cannot see now |
| Long quiet afternoon (ambient) | Tea, the plant, looking at the photo on the wall, in turn | `r10`, `r14`, `r19-to-r20`, `r20-hold`, `r20-to-r19` | Nothing is happening, life goes on |

The window motion (`r07`) is gone with the window; looking at the photo (`r20`,
only while a photo hangs) takes its place. `r11` (pointing at the photo stand)
is dropped.

The wall photo has its own schedule, not the ambient one: the first photo is
hung right after the kiosk starts (as soon as Ano rests at the desk), then the
next one every 5 to 10 minutes (only with two photos or more). It never happens
in the night window, never while a note is being written or the letter goes
out, and waits until Ano rests at the desk. A note written while she carries
the frame is not lost: the writing and the letter follow once the frame hangs.
A photo the family deletes comes off the wall at once, behind a fade, as soon
as the frame is not in the video; the next photo, if any, is hung after that.

Until `D-to-r09`, `r09-hold` and `r09-to-D` exist for motion-2, "step out" is
not offered and the morning fades straight to Ano at the desk, where she
stretches.

## Timing

- An event waits for the current clip to end (at most 5 s); a resting Ano
  starts at once.
- Ambient motions start only after 15 minutes without events, at most one
  every 20 minutes, and only between 09:00 and 18:00.
- Rest and night override everything else until they end.
- Night and morning follow the kiosk's night window (the clock, 19:00-06:00, the
  same as the night theme) for now: night starts when the window starts, morning
  when it ends. There is no darkness sensor; "first movement" in the morning is
  not used yet.

## Open questions for the owner

- Should the "Ano is looking" glance happen on every camera frame, or only
  when a note is about to be written?
- Is "away" (empty room) the right picture for "camera off", or should it
  mean something else?
