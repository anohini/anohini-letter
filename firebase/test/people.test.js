import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, addDoc, collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, FAMILY_2, HID, KIOSK, MAX_FACE_CHARS, MAX_PERSON_NAME_CHARS, OTHER_HID, OTHER_KIOSK, PERSON_ID, STRANGER,
  base64Jpeg, createTestEnv, db, jpegBytes, seed, seededFamily, seededHousehold, validPerson,
} from './helpers.js';

const OTHER_FAMILY = 'other-family-uid';

describe('people', () => {
  let env;
  const people = (uid, hid = HID) => collection(db(env, uid), `households/${hid}/people`);
  const personRef = (uid, hid = HID, id = PERSON_ID) => doc(db(env, uid), `households/${hid}/people/${id}`);
  const storedPerson = (uid = FAMILY, overrides = {}) => ({ ...validPerson(uid, overrides), addedAt: Timestamp.now() });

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

  describe('create', () => {
    it('allows a family member to add a person (a photo taken or chosen on the phone)', async () => {
      await assertSucceeds(setDoc(personRef(FAMILY), validPerson()));
      await assertSucceeds(addDoc(people(FAMILY_2), validPerson(FAMILY_2, { name: 'Haruto' })));
    });

    it('allows the household\'s kiosk to add a person (the "Add a person" shot)', async () => {
      await assertSucceeds(setDoc(personRef(KIOSK), validPerson(KIOSK)));
      await assertSucceeds(addDoc(people(KIOSK), validPerson(KIOSK, { name: 'Haruto' })));
    });

    it('allows a name and a face of exactly the limits', async () => {
      await assertSucceeds(setDoc(personRef(FAMILY), validPerson(FAMILY, {
        name: 'a'.repeat(MAX_PERSON_NAME_CHARS),
        face: base64Jpeg(MAX_FACE_CHARS),
      })));
    });

    it('counts characters, not bytes (a 20-character Japanese name)', async () => {
      await assertSucceeds(setDoc(personRef(FAMILY), validPerson(FAMILY, { name: '照'.repeat(MAX_PERSON_NAME_CHARS) })));
    });

    it('denies non-members, another household\'s kiosk and its family', async () => {
      await assertFails(setDoc(personRef(STRANGER), validPerson(STRANGER)));
      await assertFails(setDoc(personRef(OTHER_KIOSK), validPerson(OTHER_KIOSK)));
      await assertFails(setDoc(personRef(OTHER_FAMILY), validPerson(OTHER_FAMILY)));
      await assertFails(setDoc(personRef(null), validPerson()));
    });

    it('denies the family and the kiosk writing into another household', async () => {
      await assertFails(setDoc(personRef(FAMILY, OTHER_HID), validPerson()));
      await assertFails(setDoc(personRef(KIOSK, OTHER_HID), validPerson(KIOSK)));
    });

    it('denies the household\'s kioskUid before it has joined as a member', async () => {
      await env.withSecurityRulesDisabled(async (context) => {
        await deleteDoc(doc(context.firestore(), `households/${HID}/members/${KIOSK}`));
      });
      await assertFails(setDoc(personRef(KIOSK), validPerson(KIOSK)));
    });

    it('denies a person without consent', async () => {
      for (const consent of [false, 'true', 1, null]) {
        await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { consent })));
      }
      const { consent, ...withoutConsent } = validPerson();
      await assertFails(setDoc(personRef(FAMILY), withoutConsent));
    });

    it('denies someone else as the adder, and a client-chosen time', async () => {
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY_2)));
      await assertFails(setDoc(personRef(KIOSK), validPerson(FAMILY)));
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { addedAt: Timestamp.now() })));
    });

    it('denies an empty, over-long or non-string name', async () => {
      for (const name of ['', 'a'.repeat(MAX_PERSON_NAME_CHARS + 1), 7, null, ['Teruko']]) {
        await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { name })));
      }
    });

    it('denies an empty, over-long or non-string face', async () => {
      for (const face of ['', base64Jpeg(MAX_FACE_CHARS + 1), jpegBytes(), null]) {
        await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { face })));
      }
    });

    it('denies extra and missing fields', async () => {
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { portrait: base64Jpeg() })));
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { image: base64Jpeg() })));
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { embedding: [0.1, 0.2] })));
      for (const key of ['name', 'face', 'addedAt', 'addedBy']) {
        const { [key]: _, ...missing } = validPerson();
        await assertFails(setDoc(personRef(FAMILY), missing));
      }
    });
  });

  describe('update', () => {
    beforeEach(async () => {
      await seed(env, { [`households/${HID}/people/${PERSON_ID}`]: storedPerson() });
    });

    it('allows the family and the kiosk to replace the face, over each other\'s', async () => {
      await assertSucceeds(setDoc(personRef(FAMILY_2), validPerson(FAMILY_2, { face: base64Jpeg(2048) })));
      await assertSucceeds(setDoc(personRef(KIOSK), validPerson(KIOSK, { face: base64Jpeg(4096) })));
      await assertSucceeds(setDoc(personRef(FAMILY), validPerson()));
    });

    it('denies a name change on update, even of case only', async () => {
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { name: 'Haruto' })));
      await assertFails(setDoc(personRef(KIOSK), validPerson(KIOSK, { name: 'teruko' })));
      await assertFails(updateDoc(personRef(FAMILY), { name: 'Haruto' }));
    });

    it('holds an update to the same shape', async () => {
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { consent: false })));
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY_2)));
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { addedAt: Timestamp.now() })));
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { face: base64Jpeg(MAX_FACE_CHARS + 1) })));
      await assertFails(setDoc(personRef(FAMILY), validPerson(FAMILY, { image: base64Jpeg() })));
    });

    it('denies a partial update that keeps the old time and adder', async () => {
      await assertFails(updateDoc(personRef(FAMILY), { face: base64Jpeg(2048) }));
      await assertFails(updateDoc(personRef(KIOSK), { face: base64Jpeg(2048) }));
    });

    it('denies non-members and another household\'s kiosk', async () => {
      await assertFails(setDoc(personRef(STRANGER), validPerson(STRANGER)));
      await assertFails(setDoc(personRef(OTHER_KIOSK), validPerson(OTHER_KIOSK)));
      await assertFails(setDoc(personRef(OTHER_FAMILY), validPerson(OTHER_FAMILY)));
      await assertFails(setDoc(personRef(null), validPerson()));
    });
  });

  describe('read / delete', () => {
    beforeEach(async () => {
      await seed(env, { [`households/${HID}/people/${PERSON_ID}`]: storedPerson() });
    });

    it('allows members, the kiosk too, to get and list', async () => {
      await assertSucceeds(getDoc(personRef(FAMILY)));
      await assertSucceeds(getDoc(personRef(FAMILY_2)));
      await assertSucceeds(getDoc(personRef(KIOSK)));
      await assertSucceeds(getDocs(people(FAMILY)));
      await assertSucceeds(getDocs(people(KIOSK)));
    });

    it('denies non-members reading people', async () => {
      await assertFails(getDoc(personRef(STRANGER)));
      await assertFails(getDoc(personRef(OTHER_KIOSK)));
      await assertFails(getDocs(people(STRANGER)));
      await assertFails(getDocs(people(OTHER_KIOSK)));
      await assertFails(getDocs(people(OTHER_FAMILY)));
      await assertFails(getDocs(people(null)));
    });

    it('allows a family member to remove a person', async () => {
      await assertSucceeds(deleteDoc(personRef(FAMILY_2)));
    });

    it('allows the household\'s kiosk to remove a person (Forget)', async () => {
      await assertSucceeds(deleteDoc(personRef(KIOSK)));
    });

    it('allows the kiosk to remove a family-added person, and the family a kiosk-added one', async () => {
      await assertSucceeds(deleteDoc(personRef(KIOSK)));
      await seed(env, { [`households/${HID}/people/${PERSON_ID}`]: storedPerson(KIOSK) });
      await assertSucceeds(deleteDoc(personRef(FAMILY)));
    });

    it('denies anyone else removing a person', async () => {
      await assertFails(deleteDoc(personRef(STRANGER)));
      await assertFails(deleteDoc(personRef(OTHER_KIOSK)));
      await assertFails(deleteDoc(personRef(OTHER_FAMILY)));
      await assertFails(deleteDoc(personRef(null)));
    });

    it('denies the kiosk removing another household\'s person', async () => {
      await seed(env, { [`households/${OTHER_HID}/people/${PERSON_ID}`]: storedPerson(OTHER_KIOSK) });
      await assertFails(deleteDoc(personRef(KIOSK, OTHER_HID)));
      await assertSucceeds(deleteDoc(personRef(OTHER_KIOSK, OTHER_HID)));
    });
  });
});
