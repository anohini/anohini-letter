// Shared setup for the Firestore rules tests (run inside `firebase emulators:exec`).
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { Bytes, Timestamp, doc, serverTimestamp, setDoc, writeBatch } from 'firebase/firestore';

export const PROJECT_ID = 'demo-anohini-letter';
export const HID = 'household-1';
export const OTHER_HID = 'household-2';
export const KIOSK = 'kiosk-uid';
export const OTHER_KIOSK = 'other-kiosk-uid';
export const FAMILY = 'family-uid';
export const STRANGER = 'stranger-uid';
export const CODE = '123456';
export const MINUTE_MS = 60 * 1000;

export async function createTestEnv() {
  return initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
}

export function minutesFromNow(minutes) {
  return Timestamp.fromMillis(Date.now() + minutes * MINUTE_MS);
}

export function db(env, uid) {
  return uid ? env.authenticatedContext(uid).firestore() : env.unauthenticatedContext().firestore();
}

/** Seed documents with rules disabled. `docs` maps a path to its data. */
export async function seed(env, docs) {
  await env.withSecurityRulesDisabled(async (context) => {
    const firestore = context.firestore();
    for (const [path, data] of Object.entries(docs)) {
      await setDoc(doc(firestore, path), data);
    }
  });
}

export const seededHousehold = (hid = HID, kioskUid = KIOSK) => ({
  [`households/${hid}`]: { kioskUid, createdAt: Timestamp.now() },
  [`households/${hid}/members/${kioskUid}`]: { role: 'kiosk', joinedAt: Timestamp.now() },
});

export const seededFamily = (hid = HID, uid = FAMILY) => ({
  [`households/${hid}/members/${uid}`]: { role: 'family', joinedAt: Timestamp.now(), code: CODE },
});

export const seededCode = ({ code = CODE, hid = HID, createdBy = KIOSK, expiresInMinutes = 10 } = {}) => ({
  [`pairingCodes/${code}`]: { householdId: hid, createdBy, expiresAt: minutesFromNow(expiresInMinutes) },
});

export function validCaption(overrides = {}) {
  return {
    text: 'Someone seems to be reading in the living room.',
    source: 'ON_DEVICE',
    capturedAt: Timestamp.now(),
    createdAt: serverTimestamp(),
    ...overrides,
  };
}

/** Same limit as the rules and MAX_PHOTO_BYTES in the family app (700 KB). */
export const MAX_PHOTO_BYTES = 700 * 1024;

/** Same limits as the rules and the family app: a few words with a photo, and the sender's name. */
export const MAX_NOTE_CHARS = 80;
export const MAX_FROM_CHARS = 20;

export function jpegBytes(size = 1024) {
  const data = new Uint8Array(size);
  data[0] = 0xff;
  data[1] = 0xd8;
  return Bytes.fromUint8Array(data);
}

export function validPhoto(uid = FAMILY, overrides = {}) {
  return {
    jpeg: jpegBytes(),
    width: 1280,
    height: 960,
    addedAt: serverTimestamp(),
    addedBy: uid,
    ...overrides,
  };
}

export function validNotice(overrides = {}) {
  return {
    kind: 'LATE_WAKE_UP',
    message: 'No movement has been noticed at home yet this morning.',
    detectedAt: Timestamp.now(),
    createdAt: serverTimestamp(),
    ...overrides,
  };
}

export const WEEK_ID = '2026-W47';

export function validDigest(uid = FAMILY, overrides = {}) {
  return {
    summary: 'The home seems to have been active most mornings this week.',
    weekStart: Timestamp.now(),
    captionCount: 12,
    source: 'IN_CLOUD',
    createdAt: serverTimestamp(),
    createdBy: uid,
    ...overrides,
  };
}

/** The letter's day: the document ID and its `day` field (yyyy-MM-dd). */
export const LETTER_DAY = '2026-11-29';

/** Same limit as the rules and MAX_LETTER_TEXT_CHARS in the kiosk. */
export const MAX_LETTER_CHARS = 1000;

export function validLetter(overrides = {}) {
  return {
    text: 'Someone seemed to come back from the field around ten. The cat came to the veranda again.',
    day: LETTER_DAY,
    writtenAt: Timestamp.now(),
    sentAt: serverTimestamp(),
    upAt: Timestamp.now(),
    source: 'ON_DEVICE',
    ...overrides,
  };
}

/** Same limits as the rules and SCENE_MAX_FIELD_CHARS / SCENE_MAX_OBJECTS in the kiosk. */
export const MAX_SCENE_FIELD_CHARS = 40;
export const MAX_SCENE_OBJECTS = 3;

/** The moment Ano's illustration draws, sent with the letter. */
export function validScene(overrides = {}) {
  return {
    place: 'sofa',
    activity: 'resting with tea',
    objects: ['cup', 'cushion'],
    timeOfDay: 'afternoon',
    ...overrides,
  };
}

/** Same limit as the rules for the registered names in a scene. */
export const MAX_SCENE_PEOPLE = 3;

/** A second family member of the household. */
export const FAMILY_2 = 'family-2-uid';

/** Same limit as the rules for the portraits and the illustrations: a base64 JPEG string. */
export const MAX_IMAGE_CHARS = 900000;

/** A base64 JPEG-looking string of `size` characters. */
export function base64Jpeg(size = 1024) {
  return '/9j/'.concat('A'.repeat(Math.max(0, size - 4)));
}

/** A person's ID: a Firestore auto ID, shared by the person and their portrait. */
export const PERSON_ID = 'p3rs0nAut0Id20Chars0';

/** Same limits as the rules: a name (MAX_FACE_NAME_LENGTH in the kiosk), also in a scene, and a face photo. */
export const MAX_PERSON_NAME_CHARS = 20;
export const MAX_FACE_CHARS = 300000;

/** Same limit as the rules for a portrait's image model name. */
export const MAX_PORTRAIT_MODEL_CHARS = 100;

export function validPerson(uid = FAMILY, overrides = {}) {
  return {
    name: 'Teruko',
    face: base64Jpeg(),
    addedAt: serverTimestamp(),
    addedBy: uid,
    consent: true,
    ...overrides,
  };
}

export function validPortrait(uid = FAMILY, overrides = {}) {
  return {
    image: base64Jpeg(),
    createdAt: serverTimestamp(),
    createdBy: uid,
    model: 'gemini-2.5-flash-image',
    ...overrides,
  };
}

/** The illustration's day: the document ID and its `day` field (yyyy-MM-dd), a letter day. */
export const ILLUSTRATION_DAY = LETTER_DAY;

export function validIllustration(uid = FAMILY, overrides = {}) {
  return {
    image: base64Jpeg(),
    day: ILLUSTRATION_DAY,
    createdAt: serverTimestamp(),
    createdBy: uid,
    source: 'IN_CLOUD',
    model: 'gemini-2.5-flash-image',
    ...overrides,
  };
}

/** Kiosk-style batched household creation (household + its own member doc). */
export function householdBatch(firestore, { hid = HID, kioskUid = KIOSK, role = 'kiosk' } = {}) {
  const batch = writeBatch(firestore);
  batch.set(doc(firestore, `households/${hid}`), { kioskUid, createdAt: serverTimestamp() });
  batch.set(doc(firestore, `households/${hid}/members/${kioskUid}`), { role, joinedAt: serverTimestamp() });
  return batch;
}
