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

| App state | Ano does | Clips | What it tells Teruko |
| --- | --- | --- | --- |
| Nothing happening (day) | Rests chin on hand; about once a minute a small idle movement | `idle` | Ano is here, all is calm |
| Ano is looking (camera frame taken) | Glances up from her rest (the idle clip, played now) | `idle` | Ano notices her, lightly |
| Writing a note (captioning) | Takes the pen and writes | `D-to-r04`, `r04-hold` | Ano is writing about the moment |
| Note sent to the family | Finishes, holds up the sealed envelope, puts it down | `r04-to-r13`, `r13-to-D` | Ano told the family |
| Note kept (same situation, not sent) | Puts the pen down | `r04-to-D` | Ano noted it, nothing sent |
| Family photo or words arrive | Lifts the photo and shows it; the family line shows on the card | `D-to-r16a/b`, `r16a/b-hold`, `r16a/b-to-D` | Something arrived from the family |
| Teruko asked Ano to rest | Falls asleep at the desk until the rest ends | `D-to-r08`, `r08-hold`, `r08-to-D` | Ano is not looking now |
| Room goes dark (night) | The room turns to night with Ano reading her letter by the lamp; about 5 s later she switches the lamp off and walks out to the right; the room stays empty and dark | fade to `r15-night`, `r15-to-r17`, rest on `r17-night-empty` | Good night: Ano has gone to bed too |
| Morning, first movement | The room turns to day (empty), Ano walks in from the right, sits and stretches | fade to `r09-empty`, `r09-to-D`, `D-to-r06`, `r06-to-D` | Good morning; the letter goes out |
| Daily letter sent (morning) | Holds up the envelope | `D-to-r13`, `r13-to-D` | Yesterday's letter reached the family |
| Camera off (permission denied) | Is away from the desk | `D-to-r09`, `r09-hold` | Ano cannot see now |
| Long quiet afternoon (ambient) | Tea, the plant, the window, in turn | `r10`, `r14`, `r07` | Nothing is happening, life goes on |

`r11` (pointing at the photo frame) is kept for a later state: Teruko
standing in front of the frame for a while (the photo loop), if that
becomes visible on the terminal.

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
