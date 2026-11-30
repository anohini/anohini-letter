# Anohini Letter - Experience Design

Status: agreed with the owner on 2026-11-18. This document defines the story,
the people, and the promises the product keeps. `docs/product-spec.md`
describes what is built; where the two differ, this document states the
intent and the spec follows it.

Source of the core concept: the sibling repo `anohini-docs`
(`docs/BRAND.md`, `docs/Anohini_Business_Concept_2026-11-02.md` section 3.2,
and `docs/archive/ANOHINI_LIFE.md`). Anohini Letter applies that concept to
one narrow job: keeping a family loosely connected to a parent who lives alone.

## 1. Core concept: Ano, the one in between

Until now there were only two parties, the older adult and the family, and
the older adult refuses to be watched. Anohini Letter puts a third presence
between them: **Ano**, the AI that lives in the home terminal.

- The camera is **Ano's eyes**, not a sensor. Ano looks at the person,
  cares about them, and lightly tells the family how they are.
- The family does not watch. They receive **letters from Ano**.
- The older adult does nothing. Placing the terminal in the room is enough.
- Ano knows the person because it has spent the days with them, not because
  it records everything ("It knows my life because it has spent time with
  me - not because it watches everything I do", ANOHINI_LIFE.md).
- Ano also carries words the other way: short messages and photos from the
  family reach the person through Ano on the photo frame.
- What Ano produces in the end is not a screen but a human conversation:
  a phone call, a visit, a "how was the cat?".

Internal design image (not for public material): Ano understands and looks
after the person like someone who has lived beside them for many years and
keeps the family informed. In public text say "someone who has spent the days
with her"; never present Ano as a stand-in for a person who has died.

The brand name stays Anohini; "Ano" is the AI's name in daily life
(the initial-name candidate "Ano-chan" in BRAND.md). The name is a setting
the family can change later.

### On-device first

Ano's thinking happens on the home terminal. Camera frames of the room never leave it, and in
the daily letter not even the day's notes leave it: only the finished letter
does. The cloud is a fallback for terminals without on-device AI, disclosed
per message with the route badge.

## 2. People (synthetic personas)

These personas were built by an experience-design agent and role-played in
interviews (2026-11-18). They are synthetic; check them against real families.

The Okamoto family:

- **Teruko (78)** lives alone in Ueda, Nagano. Field work, calligraphy, tea
  with friends on Thursdays. Rejects watching cameras; accepts words. Her
  greatest joy is a grandchild's photo appearing on the frame.
- **Kenichi (47)**, her eldest son, a section manager in Tokyo. His father
  died suddenly; his fear is "she falls and nobody notices". Opens the app
  for about ten seconds on the morning train. What he really wants is a
  reason to call.
- **Miho (45)**, Kenichi's wife, part-time dental receptionist. Her own father
  also lives alone in Akita. For her, knowing becomes responsibility. She
  will be the one who sends photos; she must not become the one who checks.
- **Haruto (16)**, grandson, basketball club. Hates read receipts and
  nagging. Looks only when something makes him think "oh, what's that?".

Notices go first to Kenichi, not to Miho, so the design never makes the
daughter-in-law the default carer.

## 3. Insights

1. Teruko's fear is not being seen; it is not choosing who sees what.
   A mediator that can leave things out answers this.
2. False alarms are the enemy. Three in a row and notifications get turned
   off, and the safety value goes with them.
3. "As usual today" is itself the news the family wants every day. What must
   be hidden is a repeated list of near-identical sentences.
4. The exit of the product is a conversation, not a screen.
5. A gift needs the freedom not to send. Per-person read receipts or nagging
   turn photo sending into an obligation.

## 4. Promises

1. Not watched, but living together: Ano lives alongside the person rather
   than watching her, and her privacy stays with her (Ano can be told to
   rest; Ano leaves private scenes out). Owner, 2026-11-20: "in charge" was
   too strong.
2. The usual takes one line; only changes stand out.
3. No worrying words. No medical, safety, mood, or facial-expression
   judgments; Ano describes what happened, softly ("seems to").
4. No obligations: no per-person read receipts, no reminders to send.
5. End in conversation: every letter leaves something to talk about.
6. No camera frame of the room is kept, and the route is always shown (gold = on-device,
   silver = cloud).
7. Do not load everything onto one person.

## 5. Ano's day

| When | What Ano does | What the family sees |
| --- | --- | --- |
| Day | Looks when there is movement; writes a short note each time. Keeps all notes on the terminal. | Only notable moments, as they happen (the existing send policy: new situations only, at most every 10 minutes). |
| After she goes to sleep | Writes one letter about the day from the day's notes, on-device. Deletes the notes. | Nothing yet. |
| Next morning, when she starts moving | Sends the letter. Her first movement is itself the news. | "Good morning: Teruko is up (6:40)" with yesterday's letter. |
| 09:00 with no movement yet | Sends a notice and still sends the letter. | The notice in Notice red, with a call action. |

"After she goes to sleep" means: after the night window starts (19:00), once
the room has been dark and still for a while. If that never happens, Ano
writes the letter at a latest time. Exact thresholds are configuration, set
in `docs/decisions.md`.

### Ano's voice

- Short, warm, specific, in the third person about the person.
  Example: "Teruko came back from the field around ten and looked at
  Haruto's photo for a while."
- Remembers what it saw before ("the cat came back to the veranda again").
- Leaves out bathing, dressing, the bedroom, and anything that would embarrass
  her. Never guesses age, mood, or health.
- Signs letters as Ano.

## 6. How Teruko, Ano, and the family relate

Ano is not a pipe from Teruko to the family. Ano has a relationship with each
side, and carries things in both directions. Every arrow below is concrete.

### Ano and Teruko

| Direction | What happens | Teruko's effort |
| --- | --- | --- |
| Ano -> Teruko | **Greeting.** When she first comes into view in the morning, the frame shows "Good morning, Teruko." with the day's weather; at night "Good night." before the screen dims. | None |
| Ano -> Teruko | **Ano's eye.** The symbol on the frame glows gold while Ano is looking and rests as a calm silver mark otherwise. She can always tell. | None |
| Ano -> Teruko | **Letter delivered.** In the morning, after the letter goes out: "Ano told your family about yesterday." No names and no read status. | None |
| Ano -> Teruko | **Family words.** A line from the family appears over their photo ("From Haruto: We won on Sunday!"). | None |
| Teruko -> Ano | **Rest.** One press on Ano's eye: "Ano will rest for 2 hours." Ano does not look, write, or send while resting; the family sees only "Ano is resting", never why. | One press, only when she wants |
| Teruko -> Ano | **Being there.** Walking by, standing in front of a photo, watering the plants: Ano notices and remembers. This is her main way of "telling" Ano anything. | None |

### Ano and the family

| Direction | What happens |
| --- | --- |
| Ano -> family | **Moments** during the day (only new situations), the **morning letter** (she is up, plus yesterday), and the **09:00 notice** when there is no movement. |
| Ano -> family | **Something to talk about.** Each letter ends with one small thing worth asking about ("The cat came to the veranda again."), never a task ("Please call her."). |
| Ano -> family | **Photo loop.** When Teruko stood in front of the frame, Ano's note names the photo showing then, so the letter can say "She looked at the photo Haruto sent for a while." The sender learns the gift arrived without a read receipt. |
| Family -> Ano | **Words and photos to carry.** "Tell Mom: we won on Sunday" with or without a photo. Ano shows it on the frame for the day, then it joins the slideshow. |
| Family -> Ano | **Ano's name.** The family can rename Ano (default "Ano"). |
| Family -> Ano (later) | **Questions.** "Did she go out today?" Ano answers from the day's moments (the Q&A in the spec). |

### Teruko and the family, through Ano

- Teruko never has to report, and the family never has to check. Each side
  receives something small and true from Ano, and the next step is theirs:
  a phone call, a visit, a photo.
- The loop that matters: family sends a photo -> Teruko looks at it -> Ano
  mentions it in the letter -> the sender calls ("Did you see the photo?").

### What Ano never does

- Never tells Teruko that the family is worried, and never asks her to do
  anything for the family.
- Never tells the family who read or did not read, on either side.
- Never reminds anyone to send, call, or open the app.
- Never reports why Teruko asked Ano to rest, or what happens in private
  places (bath, dressing, bedroom).
- Never pretends to be a person, and never speaks for Teruko ("Teruko says
  ...") about things she did not say.

## 7. User stories (Must, in build order)

1. **Ano's voice.** As Kenichi, I read sentences written by someone who knows
   my mother, not sensor logs, and each letter gives me one thing to ask her.
2. **The daily letter.** As Kenichi, when my mother starts moving in the
   morning I get one letter about yesterday, so ten seconds on the train tell
   me she is up and what her day was like.
3. **TODAY screen.** As Miho, the family app shows the letter and the day's
   few notable moments, with the plain notes folded away, so I am not asked to
   read everything.
4. **Words to Teruko.** As Haruto, I can send a short line with a photo, and
   Ano shows it on the frame ("From Haruto: ..."), with no read receipt. When
   my grandmother looks at it, Ano may mention it in the next letter.
5. **Ano's eye, greeting, and rest.** As Teruko, I am greeted in the
   morning, I can see when Ano is looking, and one press makes Ano rest for a
   while.

Should (if time allows): "Ano told your family" on the frame; renaming Ano;
**Ano's illustration** (below).
Later: questions to Ano.

### Ano's illustration (agreed with the owner, 2026-11-20)

Each daily letter may carry one small hand-drawn picture that Ano "drew" of
the day: Teruko resting on the sofa, coming back from the field. Words stay
the letter; the picture only warms it.

- **Drawn from words, never from the camera.** The on-device model reads the
  finished letter and writes the scene as structured output (place, what
  Teruko is doing, up to three objects, time of day; for example sofa /
  resting with tea / cup, cushion / afternoon), and, on the device only,
  which of the home's people the moment is about. The app checks it (no
  bath, dressing or bedroom; otherwise no picture) and builds the image
  prompt from a fixed template: the house style, the calm-expression rule,
  and the scene. Only that prompt goes to the cloud image model, together
  with the portraits of the people in the moment. No camera image is used
  or sent, and no name.
  Why the template: the style and the promises stay the same every day, and
  the small on-device model only has to describe the scene.
- **Cloud, shown as cloud.** On-device models produce text only, so the
  picture is generated in the cloud and carries the silver route badge.
- **Likeness from a photo given with an OK** (owner, 2026-11-30; replaces
  "likeness without photos", a character made once from one photo that was
  never kept). Each person of the home gives one photo of themselves, and
  Ano draws their portrait from it. Face photos are fine; what must never
  happen is a photo taken without the person's OK going to the cloud. So
  the OK is given at the photo, and the screen says so in small words.
- **Same promises.** Calm, content expressions only; no mood, health or
  tiredness drawn; only scenes the letter mentions; never bath, dressing or
  bedroom.
- **Style.** One look for every picture Ano draws: a fine pen line and soft
  transparent watercolour on one even cream paper colour (`#FBF8E7`).
  Everyone has the same very simple face (dot eyes, a small smile, pink
  cheeks); likeness comes only from hair, glasses and clothes. Plenty of
  empty paper; never anime or cartoon colouring. Every portrait request
  carries one fixed style-reference drawing, which the model copies for
  style, framing and level of detail. Original to Anohini; no living
  artist's style is copied.

As built (owner, 2026-11-30: one list of people per home, each with a
portrait; replaces the single picture character of 2026-11-29, which the
family made once in the "All notes" fold and stored as `character/main`):

- **One list for the home.** Teruko's home has one list of up to four
  people, shared by the home terminal and every family phone: a name, the
  photo the person agreed to, and Ano's portrait of them. On the terminal
  it is "People" in the menu; on a family phone it is "People at Mom's
  home" in the home's settings ("Ano names them in the notes and draws them
  in the letters."), with who added each person.
- **Added at home.** On the terminal, "Add a person": a name and one shot
  with the live camera. Taking the photo is the person's OK, and the small
  line under the buttons says so: "Taking the photo means this person
  agrees: it is shared with the family's phones, and sent to the cloud so
  Ano can draw them." Teruko can be added right there in her room, with no
  phone involved.
- **Added from a phone.** Miho types a name, takes a photo or chooses one,
  and taps "Send and draw Teruko". The small line under the photo buttons:
  "Use a photo only with this person's OK. Sending it shares it with Mom's
  terminal, and the cloud draws them from it."
- **One photo, two uses.** Wherever a person is added, the Android terminal
  learns the face on the device and names the person in Ano's notes
  ("Teruko seems to be ..."; the iOS terminal has no face naming), and Ano
  draws the portrait from the photo in the cloud. A terminal that starts
  (or pairs) shares its people and draws any portrait still missing.
- **The person card.** After adding someone, and whenever a person is
  tapped: the name, then the photo and "Ano's picture" side by side, with
  no route patch. "Draw again" under the portrait sends the stored photo to
  the cloud once more; "Forget Teruko" (terminal) or "Remove Teruko"
  (family) under the photo asks first, then takes her photo and picture off
  the home, on the terminal and on every phone. "Done" closes it.
- **Daily picture.** When the newest letter has a scene and its day has no
  picture, a family phone sends the template, the checked scene fields and
  the portraits of the people the scene names (up to three; nothing else)
  to Gemini through Firebase AI Logic and stores the result in
  `illustrations/{day}` (first phone wins; a later one shows that picture).
  The family app checks the scene again (private, health and mood words;
  when in doubt, no picture). The image model gets the portraits, never
  the names.
- **Nobody named, nobody drawn.** A scene that names nobody, or nobody with
  a portrait, is drawn with no people at all: the place and the objects
  only. No stand-in figure is ever drawn in someone's place.
- **Shown** above the letter's text on paper in a felt frame, with the silver
  "ON CLOUD" patch; a tap opens it large.

Dropped from the earlier draft: the "I'm fine" button (Teruko does nothing;
her morning movement already says it) and a separate "is it working"
indicator (folded into Ano's eye).

## 8. TODAY screen (family app)

Top to bottom:

1. Notice, only when there is one (brand Notice red, call action).
2. This morning: "Teruko is up (6:40)" and yesterday's letter from Ano.
3. Today so far: 0-3 notable moments, newest first.
4. The frame now: the photo currently on Teruko's frame, the family line,
   and a field to send words through Ano.
5. All notes for today, folded.

As built (owner, 2026-11-29: "I don't want to be shown a list... titles
aren't needed"): one scroll with no headings or explanatory lines; layout,
felt pieces and icons carry the meaning.

- This morning is a small sun tag with the time only ("6:40"), shown once
  today's letter has arrived; the letter itself is the large felt letter
  paper below it. Swipe right (or the chevrons) for earlier days' letters.
  Until the first letter: one line, "Ano's first letter comes tomorrow
  morning."
- The frame shows the last photo the family sent and its words, with a
  "Send" pill. Words travel with a photo, on a second screen.
- The fold ("All notes") holds the rest of today's notes and the weekly
  digest.

## 9. Demo video axis

The video follows one phone call being born between Teruko and Kenichi.
The 09:00 notice appears only briefly; it is not the climax.

1. Kenichi misses his mother's call and thinks "I'll call back tomorrow".
2. Living room: the frame shows Haruto's photo. Teruko walks by; Ano's eye
   glows gold; no image is kept.
3. Night: the room goes dark; Ano writes the letter on the device.
4. Morning train: Teruko gets up ("Good morning, Teruko." on the frame), and
   Kenichi's phone shows Ano's letter ("She looked at the photo Haruto sent
   for a while... the cat came to the veranda again.").
5. Kenichi calls: "The cat came again?" The conversation starts.
6. Teruko's privacy stays hers: she tells Ano to rest during the Obon visit.
7. Close: how the hybrid design works; "Words, not video."
