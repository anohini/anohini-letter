import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, FAMILY_2, HID, KIOSK, MAX_IMAGE_CHARS, MAX_PORTRAIT_MODEL_CHARS, OTHER_HID, OTHER_KIOSK, PERSON_ID, STRANGER,
  base64Jpeg, createTestEnv, db, jpegBytes, seed, seededFamily, seededHousehold, validPortrait,
} from './helpers.js';

const OTHER_FAMILY = 'other-family-uid';

describe('portraits', () => {
  let env;
  const portraits = (uid, hid = HID) => collection(db(env, uid), `households/${hid}/portraits`);
  const portraitRef = (uid, hid = HID, id = PERSON_ID) => doc(db(env, uid), `households/${hid}/portraits/${id}`);
  const storedPortrait = (uid = FAMILY) => ({ ...validPortrait(uid), createdAt: Timestamp.now() });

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
    it('allows a family member to write a person\'s portrait', async () => {
      await assertSucceeds(setDoc(portraitRef(FAMILY), validPortrait()));
    });

    it('allows the household\'s kiosk to write a person\'s portrait', async () => {
      await assertSucceeds(setDoc(portraitRef(KIOSK), validPortrait(KIOSK)));
    });

    it('allows one portrait for each person', async () => {
      await assertSucceeds(setDoc(portraitRef(FAMILY), validPortrait()));
      await assertSucceeds(setDoc(portraitRef(KIOSK, HID, 'an0therPers0nAut0Id0'), validPortrait(KIOSK)));
    });

    it('allows "Draw again" from the family or the kiosk, over each other\'s', async () => {
      await assertSucceeds(setDoc(portraitRef(FAMILY), validPortrait()));
      await assertSucceeds(setDoc(portraitRef(FAMILY_2), validPortrait(FAMILY_2, { image: base64Jpeg(2048) })));
      await assertSucceeds(setDoc(portraitRef(KIOSK), validPortrait(KIOSK, { image: base64Jpeg(4096) })));
      await assertSucceeds(setDoc(portraitRef(FAMILY), validPortrait()));
    });

    it('allows an image and a model name of exactly the limits', async () => {
      await assertSucceeds(setDoc(portraitRef(FAMILY), validPortrait(FAMILY, {
        image: base64Jpeg(MAX_IMAGE_CHARS),
        model: 'm'.repeat(MAX_PORTRAIT_MODEL_CHARS),
      })));
    });

    it('denies non-members, another household\'s kiosk and its family', async () => {
      await assertFails(setDoc(portraitRef(STRANGER), validPortrait(STRANGER)));
      await assertFails(setDoc(portraitRef(OTHER_KIOSK), validPortrait(OTHER_KIOSK)));
      await assertFails(setDoc(portraitRef(OTHER_FAMILY), validPortrait(OTHER_FAMILY)));
      await assertFails(setDoc(portraitRef(null), validPortrait()));
    });

    it('denies the family and the kiosk writing into another household', async () => {
      await assertFails(setDoc(portraitRef(FAMILY, OTHER_HID), validPortrait()));
      await assertFails(setDoc(portraitRef(KIOSK, OTHER_HID), validPortrait(KIOSK)));
    });

    it('denies the household\'s kioskUid before it has joined as a member', async () => {
      await env.withSecurityRulesDisabled(async (context) => {
        await deleteDoc(doc(context.firestore(), `households/${HID}/members/${KIOSK}`));
      });
      await assertFails(setDoc(portraitRef(KIOSK), validPortrait(KIOSK)));
    });

    it('denies someone else as the maker, and a client-chosen time', async () => {
      await assertFails(setDoc(portraitRef(FAMILY), validPortrait(FAMILY_2)));
      await assertFails(setDoc(portraitRef(KIOSK), validPortrait(FAMILY)));
      await assertFails(setDoc(portraitRef(FAMILY), validPortrait(FAMILY, { createdAt: Timestamp.now() })));
    });

    it('denies an empty, over-long or non-string image', async () => {
      for (const image of ['', base64Jpeg(MAX_IMAGE_CHARS + 1), jpegBytes(), null]) {
        await assertFails(setDoc(portraitRef(FAMILY), validPortrait(FAMILY, { image })));
      }
    });

    it('denies an empty, over-long or non-string model', async () => {
      for (const model of ['', 'm'.repeat(MAX_PORTRAIT_MODEL_CHARS + 1), 2, null]) {
        await assertFails(setDoc(portraitRef(FAMILY), validPortrait(FAMILY, { model })));
      }
    });

    it('denies extra and missing fields (no face, no name)', async () => {
      await assertFails(setDoc(portraitRef(FAMILY), validPortrait(FAMILY, { face: base64Jpeg() })));
      await assertFails(setDoc(portraitRef(FAMILY), validPortrait(FAMILY, { name: 'Teruko' })));
      await assertFails(setDoc(portraitRef(FAMILY), validPortrait(FAMILY, { consent: true })));
      await assertFails(setDoc(portraitRef(FAMILY), validPortrait(FAMILY, { prompt: 'a drawing' })));
      for (const key of ['image', 'createdAt', 'createdBy', 'model']) {
        const { [key]: _, ...missing } = validPortrait();
        await assertFails(setDoc(portraitRef(FAMILY), missing));
      }
    });

    it('denies a partial update that keeps the old time and maker', async () => {
      await assertSucceeds(setDoc(portraitRef(FAMILY), validPortrait()));
      await assertFails(updateDoc(portraitRef(FAMILY), { image: base64Jpeg(2048) }));
      await assertFails(updateDoc(portraitRef(KIOSK), { image: base64Jpeg(2048) }));
    });
  });

  describe('read / delete', () => {
    beforeEach(async () => {
      await seed(env, { [`households/${HID}/portraits/${PERSON_ID}`]: storedPortrait() });
    });

    it('allows members, the kiosk too, to get and list', async () => {
      await assertSucceeds(getDoc(portraitRef(FAMILY)));
      await assertSucceeds(getDoc(portraitRef(FAMILY_2)));
      await assertSucceeds(getDoc(portraitRef(KIOSK)));
      await assertSucceeds(getDocs(portraits(FAMILY)));
      await assertSucceeds(getDocs(portraits(KIOSK)));
    });

    it('denies non-members reading portraits', async () => {
      await assertFails(getDoc(portraitRef(STRANGER)));
      await assertFails(getDoc(portraitRef(OTHER_KIOSK)));
      await assertFails(getDocs(portraits(STRANGER)));
      await assertFails(getDocs(portraits(OTHER_KIOSK)));
      await assertFails(getDocs(portraits(OTHER_FAMILY)));
      await assertFails(getDocs(portraits(null)));
    });

    it('allows a family member to delete a portrait', async () => {
      await assertSucceeds(deleteDoc(portraitRef(FAMILY_2)));
    });

    it('allows the household\'s kiosk to delete a portrait (the person was forgotten)', async () => {
      await assertSucceeds(deleteDoc(portraitRef(KIOSK)));
    });

    it('allows the kiosk to delete a family-made one, and the family a kiosk-made one', async () => {
      await assertSucceeds(deleteDoc(portraitRef(KIOSK)));
      await seed(env, { [`households/${HID}/portraits/${PERSON_ID}`]: storedPortrait(KIOSK) });
      await assertSucceeds(deleteDoc(portraitRef(FAMILY)));
    });

    it('denies anyone else deleting a portrait', async () => {
      await assertFails(deleteDoc(portraitRef(STRANGER)));
      await assertFails(deleteDoc(portraitRef(OTHER_KIOSK)));
      await assertFails(deleteDoc(portraitRef(OTHER_FAMILY)));
      await assertFails(deleteDoc(portraitRef(null)));
    });

    it('denies the kiosk deleting another household\'s portrait', async () => {
      await seed(env, { [`households/${OTHER_HID}/portraits/${PERSON_ID}`]: storedPortrait(OTHER_KIOSK) });
      await assertFails(deleteDoc(portraitRef(KIOSK, OTHER_HID)));
      await assertSucceeds(deleteDoc(portraitRef(OTHER_KIOSK, OTHER_HID)));
    });
  });
});
