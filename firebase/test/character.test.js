import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc,
} from 'firebase/firestore';
import {
  FAMILY, HID, KIOSK, base64Jpeg, createTestEnv, db, seed, seededFamily, seededHousehold,
} from './helpers.js';

// The single picture character (`character/main`) was replaced by people and their portraits:
// its rules are gone, so it is denied by default for everyone, the household's own too.
describe('character (removed)', () => {
  let env;
  const characterRef = (uid) => doc(db(env, uid), `households/${HID}/character/main`);
  const oldCharacter = (uid) => ({ image: base64Jpeg(), createdAt: serverTimestamp(), createdBy: uid, consent: true });

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, { ...seededHousehold(), ...seededFamily() });
  });

  it('denies the family and the kiosk making it', async () => {
    await assertFails(setDoc(characterRef(FAMILY), oldCharacter(FAMILY)));
    await assertFails(setDoc(characterRef(KIOSK), oldCharacter(KIOSK)));
  });

  describe('an old one left in the household', () => {
    beforeEach(async () => {
      await seed(env, {
        [`households/${HID}/character/main`]: { ...oldCharacter(FAMILY), createdAt: Timestamp.now() },
      });
    });

    it('denies reading and listing it', async () => {
      await assertFails(getDoc(characterRef(FAMILY)));
      await assertFails(getDoc(characterRef(KIOSK)));
      await assertFails(getDocs(collection(db(env, FAMILY), `households/${HID}/character`)));
    });

    it('denies re-making and deleting it', async () => {
      await assertFails(setDoc(characterRef(FAMILY), oldCharacter(FAMILY)));
      await assertFails(setDoc(characterRef(KIOSK), oldCharacter(KIOSK)));
      await assertFails(deleteDoc(characterRef(FAMILY)));
      await assertFails(deleteDoc(characterRef(KIOSK)));
    });
  });
});
