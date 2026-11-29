import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, FAMILY_2, HID, KIOSK, MAX_IMAGE_CHARS, OTHER_HID, OTHER_KIOSK, STRANGER, base64Jpeg, createTestEnv, db,
  jpegBytes, seed, seededFamily, seededHousehold, validCharacter,
} from './helpers.js';

const OTHER_FAMILY = 'other-family-uid';

describe('character', () => {
  let env;
  const characterRef = (uid, hid = HID, id = 'main') => doc(db(env, uid), `households/${hid}/character/${id}`);

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, {
      ...seededHousehold(),
      ...seededFamily(),
      ...seededFamily(HID, FAMILY_2),
      ...seededHousehold(OTHER_HID, OTHER_KIOSK),
      ...seededFamily(OTHER_HID, OTHER_FAMILY),
    });
  });

  describe('create / update', () => {
    it('allows a family member to make the character with consent', async () => {
      await assertSucceeds(setDoc(characterRef(FAMILY), validCharacter()));
    });

    it('allows the family to re-make it (any family member)', async () => {
      await assertSucceeds(setDoc(characterRef(FAMILY), validCharacter()));
      await assertSucceeds(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { image: base64Jpeg(2048) })));
      await assertSucceeds(setDoc(characterRef(FAMILY_2), validCharacter(FAMILY_2)));
    });

    it('allows an image of exactly the limit', async () => {
      await assertSucceeds(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { image: base64Jpeg(MAX_IMAGE_CHARS) })));
    });

    it('denies the kiosk and non-members', async () => {
      await assertFails(setDoc(characterRef(KIOSK), validCharacter(KIOSK)));
      await assertFails(setDoc(characterRef(STRANGER), validCharacter(STRANGER)));
      await assertFails(setDoc(characterRef(OTHER_KIOSK), validCharacter(OTHER_KIOSK)));
      await assertFails(setDoc(characterRef(OTHER_FAMILY), validCharacter(OTHER_FAMILY)));
      await assertFails(setDoc(characterRef(null), validCharacter()));
    });

    it('denies a family member writing into another household', async () => {
      await assertFails(setDoc(characterRef(FAMILY, OTHER_HID), validCharacter()));
    });

    it('denies any document but main', async () => {
      await assertFails(setDoc(characterRef(FAMILY, HID, 'second'), validCharacter()));
    });

    it('denies a character without consent', async () => {
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { consent: false })));
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { consent: 'true' })));
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { consent: null })));
      const { consent, ...withoutConsent } = validCharacter();
      await assertFails(setDoc(characterRef(FAMILY), withoutConsent));
    });

    it('denies someone else as the maker, and a client-chosen time', async () => {
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY_2)));
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { createdAt: Timestamp.now() })));
    });

    it('denies an empty, over-long or non-string image', async () => {
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { image: '' })));
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { image: base64Jpeg(MAX_IMAGE_CHARS + 1) })));
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { image: jpegBytes() })));
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { image: null })));
    });

    it('denies extra and missing fields (no photo, no name)', async () => {
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { photo: base64Jpeg() })));
      await assertFails(setDoc(characterRef(FAMILY), validCharacter(FAMILY, { name: 'Teruko' })));
      for (const key of ['image', 'createdAt', 'createdBy']) {
        const { [key]: _, ...missing } = validCharacter();
        await assertFails(setDoc(characterRef(FAMILY), missing));
      }
    });

    it('denies a partial update that keeps the old time', async () => {
      await assertSucceeds(setDoc(characterRef(FAMILY), validCharacter()));
      await assertFails(updateDoc(characterRef(FAMILY), { image: base64Jpeg(2048) }));
    });
  });

  describe('read / delete', () => {
    beforeEach(async () => {
      await seed(env, {
        [`households/${HID}/character/main`]: { ...validCharacter(), createdAt: Timestamp.now() },
      });
    });

    it('allows members, the kiosk too, to get it', async () => {
      await assertSucceeds(getDoc(characterRef(FAMILY)));
      await assertSucceeds(getDoc(characterRef(FAMILY_2)));
      await assertSucceeds(getDoc(characterRef(KIOSK)));
    });

    it('denies non-members reading it', async () => {
      await assertFails(getDoc(characterRef(STRANGER)));
      await assertFails(getDoc(characterRef(OTHER_KIOSK)));
      await assertFails(getDoc(characterRef(OTHER_FAMILY)));
      await assertFails(getDoc(characterRef(null)));
    });

    it('denies listing', async () => {
      await assertFails(getDocs(collection(db(env, FAMILY), `households/${HID}/character`)));
    });

    it('allows a family member to delete it, nobody else', async () => {
      await assertFails(deleteDoc(characterRef(KIOSK)));
      await assertFails(deleteDoc(characterRef(STRANGER)));
      await assertFails(deleteDoc(characterRef(OTHER_FAMILY)));
      await assertSucceeds(deleteDoc(characterRef(FAMILY_2)));
    });
  });
});
