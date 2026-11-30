import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, limit, orderBy, query, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, HID, KIOSK, LETTER_DAY, MAX_LETTER_CHARS, MAX_PERSON_NAME_CHARS, MAX_SCENE_FIELD_CHARS, MAX_SCENE_OBJECTS,
  MAX_SCENE_PEOPLE, OTHER_HID, OTHER_KIOSK, STRANGER, createTestEnv, db, seed, seededFamily, seededHousehold,
  validLetter, validScene,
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

  describe('scene', () => {
    const withScene = (overrides = {}) => validLetter({ scene: validScene(overrides) });
    const sceneWith = (scene) => validLetter({ scene });

    it('allows a letter with a scene, and a resend with one', async () => {
      await assertSucceeds(setDoc(letterRef(KIOSK), withScene()));
      await assertSucceeds(setDoc(letterRef(KIOSK), withScene({ place: 'veranda', objects: [] })));
    });

    it('allows no scene: null, or absent (older kiosks)', async () => {
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter({ scene: null })));
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter()));
    });

    it('allows 0 to 3 objects and fields of exactly the limit', async () => {
      const max = 'a'.repeat(MAX_SCENE_FIELD_CHARS);
      await assertSucceeds(setDoc(letterRef(KIOSK), withScene({ objects: [] })));
      await assertSucceeds(setDoc(letterRef(KIOSK), withScene({ objects: ['cup'] })));
      await assertSucceeds(setDoc(letterRef(KIOSK), withScene({ objects: Array(MAX_SCENE_OBJECTS).fill(max) })));
      await assertSucceeds(setDoc(letterRef(KIOSK), withScene({ place: max, activity: max })));
    });

    it('allows every time of day', async () => {
      for (const timeOfDay of ['morning', 'afternoon', 'evening', 'night']) {
        await assertSucceeds(setDoc(letterRef(KIOSK), withScene({ timeOfDay })));
      }
    });

    it('denies a scene that is not a map', async () => {
      await assertFails(setDoc(letterRef(KIOSK), sceneWith('sofa, resting with tea')));
      await assertFails(setDoc(letterRef(KIOSK), sceneWith(['sofa'])));
      await assertFails(setDoc(letterRef(KIOSK), sceneWith(3)));
    });

    it('denies extra and missing scene keys (the four, and people only as an extra)', async () => {
      await assertFails(setDoc(letterRef(KIOSK), withScene({ mood: 'calm' })));
      await assertFails(setDoc(letterRef(KIOSK), withScene({ image: 'data:image/jpeg;base64,' })));
      for (const key of ['place', 'activity', 'objects', 'timeOfDay']) {
        const { [key]: _, ...missing } = validScene();
        await assertFails(setDoc(letterRef(KIOSK), sceneWith(missing)));
      }
    });

    it('denies an empty, over-long or non-string place or activity', async () => {
      for (const key of ['place', 'activity']) {
        await assertFails(setDoc(letterRef(KIOSK), withScene({ [key]: '' })));
        await assertFails(setDoc(letterRef(KIOSK), withScene({ [key]: 'a'.repeat(MAX_SCENE_FIELD_CHARS + 1) })));
        await assertFails(setDoc(letterRef(KIOSK), withScene({ [key]: 5 })));
        await assertFails(setDoc(letterRef(KIOSK), withScene({ [key]: null })));
      }
    });

    it('denies objects that are not a list of up to 3 short strings', async () => {
      await assertFails(setDoc(letterRef(KIOSK), withScene({ objects: 'cup' })));
      await assertFails(setDoc(letterRef(KIOSK), withScene({ objects: null })));
      await assertFails(setDoc(letterRef(KIOSK), withScene({ objects: ['cup', 'cushion', 'tea', 'sofa'] })));
      await assertFails(setDoc(letterRef(KIOSK), withScene({ objects: [1] })));
      await assertFails(setDoc(letterRef(KIOSK), withScene({ objects: ['cup', ''] })));
      await assertFails(setDoc(letterRef(KIOSK), withScene({ objects: ['cup', 'tea', 'a'.repeat(MAX_SCENE_FIELD_CHARS + 1)] })));
      await assertFails(setDoc(letterRef(KIOSK), withScene({ objects: [{ name: 'cup' }] })));
    });

    it('denies an unknown or non-string time of day', async () => {
      for (const timeOfDay of ['noon', 'Morning', '', 3, null]) {
        await assertFails(setDoc(letterRef(KIOSK), withScene({ timeOfDay })));
      }
    });

    it('denies a family member writing a letter with a scene', async () => {
      await assertFails(setDoc(letterRef(FAMILY), withScene()));
      await assertFails(setDoc(letterRef(FAMILY), withScene({ people: ['Teruko'] })));
    });
  });

  describe('scene people', () => {
    const withPeople = (people) => validLetter({ scene: validScene({ people }) });

    it('allows a scene without people (the iOS kiosk omits them)', async () => {
      const { people, ...withoutPeople } = validScene({ people: ['Teruko'] });
      await assertSucceeds(setDoc(letterRef(KIOSK), validLetter({ scene: withoutPeople })));
    });

    it('allows 0 to 3 registered names, in any script, of up to 20 characters', async () => {
      const max = 'a'.repeat(MAX_PERSON_NAME_CHARS);
      await assertSucceeds(setDoc(letterRef(KIOSK), withPeople([])));
      await assertSucceeds(setDoc(letterRef(KIOSK), withPeople(['Teruko'])));
      await assertSucceeds(setDoc(letterRef(KIOSK), withPeople(['Teruko', 'Haruto'])));
      await assertSucceeds(setDoc(letterRef(KIOSK), withPeople(Array(MAX_SCENE_PEOPLE).fill(max))));
      await assertSucceeds(setDoc(letterRef(KIOSK), withPeople(['照'.repeat(MAX_PERSON_NAME_CHARS)])));
    });

    it('denies people that is not a list', async () => {
      for (const people of ['Teruko', null, 2, { name: 'Teruko' }]) {
        await assertFails(setDoc(letterRef(KIOSK), withPeople(people)));
      }
    });

    it('denies more than 3 names', async () => {
      await assertFails(setDoc(letterRef(KIOSK), withPeople(['Teruko', 'Haruto', 'Yui', 'Sora'])));
    });

    it('denies an empty, over-long or non-string name in any place', async () => {
      const over = 'a'.repeat(MAX_PERSON_NAME_CHARS + 1);
      // A nested list is not tried: Firestore itself does not accept arrays in arrays.
      for (const bad of ['', over, 3, null, { name: 'Teruko' }]) {
        await assertFails(setDoc(letterRef(KIOSK), withPeople([bad])));
        await assertFails(setDoc(letterRef(KIOSK), withPeople(['Teruko', bad])));
        await assertFails(setDoc(letterRef(KIOSK), withPeople(['Teruko', 'Haruto', bad])));
      }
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
