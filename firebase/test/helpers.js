// Shared setup for the Firestore rules tests (run inside `firebase emulators:exec`).
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { Timestamp, doc, serverTimestamp, setDoc, writeBatch } from 'firebase/firestore';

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

/** Kiosk-style batched household creation (household + its own member doc). */
export function householdBatch(firestore, { hid = HID, kioskUid = KIOSK, role = 'kiosk' } = {}) {
  const batch = writeBatch(firestore);
  batch.set(doc(firestore, `households/${hid}`), { kioskUid, createdAt: serverTimestamp() });
  batch.set(doc(firestore, `households/${hid}/members/${kioskUid}`), { role, joinedAt: serverTimestamp() });
  return batch;
}
