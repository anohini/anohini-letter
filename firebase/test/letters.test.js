import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, limit, orderBy, query, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, HID, KIOSK, LETTER_DAY, MAX_LETTER_CHARS, OTHER_HID, OTHER_KIOSK, STRANGER, createTestEnv, db, seed,
  seededFamily, seededHousehold, validLetter,
} from './helpers.js';

describe('letters', () => {
  let env;
  const letters = (uid, hid = HID) => collection(db(env, uid), `households/${hid}/letters`);
  const letterRef = (uid, day = LETTER_DAY, hid = HID) => doc(db(env, uid), `households/${hid}/letters/${day}`);

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, { ...seededHousehold(), ...seededFamily(), ...seededHousehold(OTHER_HID, OTHER_KIOSK) });
  });

  describe('create / update', () => {
    it('allows the kiosk to write a valid letter for its day', async () => {
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter()));
    });

    it('allows the kiosk to send the same day again (a resend overwrites it)', async () => {
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter()));
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter({ text: 'It seems to have been a quiet day at home.' })));
    });

    it('allows a letter without a morning seen (upAt null)', async () => {
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter({ upAt: null })));
    });

    it('allows both routes', async () => {
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter({ source: 'IN_CLOUD' })));
    });

    it('allows a text of exactly the limit', async () => {
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter({ text: 'a'.repeat(MAX_LETTER_CHARS) })));
    });

    it('denies a family member writing a letter (only the kiosk writes)', async () => {
      await assertFails(setDoc(letterRef(FAMILY), validLetter()));
    });

    it('denies a non-member, including another household\'s kiosk', async () => {
      await assertFails(setDoc(letterRef(STRANGER), validLetter()));
      await assertFails(setDoc(letterRef(OTHER_KIOSK), validLetter()));
      await assertFails(setDoc(letterRef(null), validLetter()));
    });

    it('denies a kiosk writing into another household', async () => {
      await assertFails(setDoc(letterRef(KIOSK, LETTER_DAY, OTHER_HID), validLetter()));
    });

    it('denies a day field that is not the document ID', async () => {
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ day: '2026-11-28' })));
      await assertFails(setDoc(letterRef(KIOSK, '2026-11-28'), validLetter()));
    });

    it('denies a malformed day', async () => {
      for (const day of ['2026-1-29', '26-11-29', '2026-11-29T00', '20261129', 'today']) {
        await assertFails(setDoc(letterRef(KIOSK, day), validLetter({ day })));
      }
    });

    it('denies a non-string day', async () => {
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ day: 20261129 })));
    });

    it('denies empty, over-long, or non-string texts', async () => {
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ text: '' })));
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ text: 'a'.repeat(MAX_LETTER_CHARS + 1) })));
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ text: 5 })));
    });

    it('denies an unknown source', async () => {
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ source: 'HYBRID' })));
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ source: null })));
    });

    it('denies a non-timestamp writtenAt or upAt', async () => {
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ writtenAt: Date.now() })));
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ writtenAt: null })));
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ upAt: '06:40' })));
    });

    it('denies a client-chosen sentAt', async () => {
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ sentAt: Timestamp.now() })));
    });

    it('denies extra and missing fields (text only, every field present)', async () => {
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ notes: ['a'] })));
      await assertFails(setDoc(letterRef(KIOSK), validLetter({ image: 'data:image/jpeg;base64,' })));
      const { upAt, ...withoutUpAt } = validLetter();
      await assertFails(setDoc(letterRef(KIOSK), withoutUpAt));
      const { writtenAt, ...withoutWrittenAt } = validLetter();
      await assertFails(setDoc(letterRef(KIOSK), withoutWrittenAt));
    });

    it('denies a partial update that would leave the letter invalid', async () => {
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter()));
      // sentAt stays the old value, which is not the request time.
      await assertFails(updateDoc(letterRef(KIOSK), { text: 'Edited.' }));
      await assertFails(updateDoc(letterRef(FAMILY), { text: 'Edited.' }));
    });
  });

  describe('read / delete', () => {
    beforeEach(async () => {
      await seed(env, {
        [`households/${HID}/letters/${LETTER_DAY}`]: { ...validLetter(), sentAt: Timestamp.now() },
      });
    });

    it('allows members to get and list (newest letters first)', async () => {
      await assertSucceeds(getDoc(letterRef(FAMILY)));
      await assertSucceeds(getDoc(letterRef(KIOSK)));
      await assertSucceeds(getDocs(query(letters(FAMILY), orderBy('day', 'desc'), limit(7))));
      await assertSucceeds(getDocs(letters(KIOSK)));
    });

    it('denies a non-member reading letters', async () => {
      await assertFails(getDoc(letterRef(STRANGER)));
      await assertFails(getDocs(letters(STRANGER)));
      await assertFails(getDocs(letters(OTHER_KIOSK)));
      await assertFails(getDocs(letters(null)));
    });

    it('denies every delete', async () => {
      await assertFails(deleteDoc(letterRef(FAMILY)));
      await assertFails(deleteDoc(letterRef(KIOSK)));
      await assertFails(deleteDoc(letterRef(STRANGER)));
    });
  });
});
