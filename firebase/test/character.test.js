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

    it('allows the household\'s kiosk to make it from the "Add a person" shot', async () => {
      await assertSucceeds(setDoc(characterRef(KIOSK), validCharacter(KIOSK)));
    });

    it('allows the household\'s kiosk to re-make it, over its own or a family-made one', async () => {
      await assertSucceeds(setDoc(characterRef(KIOSK), validCharacter(KIOSK)));
      await assertSucceeds(setDoc(characterRef(KIOSK), validCharacter(KIOSK, { image: base64Jpeg(2048) })));
      await assertSucceeds(setDoc(characterRef(FAMILY), validCharacter()));
      await assertSucceeds(setDoc(characterRef(KIOSK), validCharacter(KIOSK)));
    });

    it('allows the family to re-make a kiosk-made one', async () => {
      await assertSucceeds(setDoc(characterRef(KIOSK), validCharacter(KIOSK)));
      await assertSucceeds(setDoc(characterRef(FAMILY), validCharacter()));
    });

    it('holds the kiosk to the same character rules', async () => {
      await assertSucceeds(setDoc(characterRef(KIOSK), validCharacter(KIOSK, { image: base64Jpeg(MAX_IMAGE_CHARS) })));
      await assertFails(setDoc(characterRef(KIOSK), validCharacter(KIOSK, { consent: false })));
      await assertFails(setDoc(characterRef(KIOSK), validCharacter(FAMILY)));
      await assertFails(setDoc(characterRef(KIOSK), validCharacter(KIOSK, { createdAt: Timestamp.now() })));
      await assertFails(setDoc(characterRef(KIOSK), validCharacter(KIOSK, { image: base64Jpeg(MAX_IMAGE_CHARS + 1) })));
      await assertFails(setDoc(characterRef(KIOSK), validCharacter(KIOSK, { photo: base64Jpeg() })));
      await assertFails(setDoc(characterRef(KIOSK), validCharacter(KIOSK, { name: 'Teruko' })));
      await assertFails(setDoc(characterRef(KIOSK, HID, 'second'), validCharacter(KIOSK)));
    });

    it('denies non-members, another household\'s kiosk and its family', async () => {
      await assertFails(setDoc(characterRef(STRANGER), validCharacter(STRANGER)));
      await assertFails(setDoc(characterRef(OTHER_KIOSK), validCharacter(OTHER_KIOSK)));
      await assertFails(setDoc(characterRef(OTHER_FAMILY), validCharacter(OTHER_FAMILY)));
      await assertFails(setDoc(characterRef(null), validCharacter()));
    });

    it('denies a family member writing into another household', async () => {
      await assertFails(setDoc(characterRef(FAMILY, OTHER_HID), validCharacter()));
    });

    it('denies the kiosk writing into another household', async () => {
      await assertFails(setDoc(characterRef(KIOSK, OTHER_HID), validCharacter(KIOSK)));
    });

    it('denies the household\'s kioskUid before it has joined as a member', async () => {
      await env.withSecurityRulesDisabled(async (context) => {
        await deleteDoc(doc(context.firestore(), `households/${HID}/members/${KIOSK}`));
      });
      await assertFails(setDoc(characterRef(KIOSK), validCharacter(KIOSK)));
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

    it('allows a family member to delete it', async () => {
      await assertSucceeds(deleteDoc(characterRef(FAMILY_2)));
    });

    it('allows the household\'s kiosk to delete it (the person was forgotten)', async () => {
      await assertSucceeds(deleteDoc(characterRef(KIOSK)));
    });

    it('allows the household\'s kiosk to delete a family-made one, and the family a kiosk-made one', async () => {
      await assertSucceeds(deleteDoc(characterRef(KIOSK)));
      await seed(env, {
        [`households/${HID}/character/main`]: { ...validCharacter(KIOSK), createdAt: Timestamp.now() },
      });
      await assertSucceeds(deleteDoc(characterRef(FAMILY)));
    });

    it('denies anyone else deleting it', async () => {
      await assertFails(deleteDoc(characterRef(STRANGER)));
      await assertFails(deleteDoc(characterRef(OTHER_KIOSK)));
      await assertFails(deleteDoc(characterRef(OTHER_FAMILY)));
      await assertFails(deleteDoc(characterRef(null)));
    });

    it('denies the kiosk deleting another household\'s character', async () => {
      await seed(env, {
        [`households/${OTHER_HID}/character/main`]: { ...validCharacter(OTHER_KIOSK), createdAt: Timestamp.now() },
      });
      await assertFails(deleteDoc(characterRef(KIOSK, OTHER_HID)));
      await assertSucceeds(deleteDoc(characterRef(OTHER_KIOSK, OTHER_HID)));
    });
  });
});
