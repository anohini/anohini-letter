import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp, setDoc, updateDoc, where,
} from 'firebase/firestore';
import {
  CODE, FAMILY, HID, KIOSK, OTHER_HID, OTHER_KIOSK, STRANGER, createTestEnv, db, householdBatch, seed,
  seededCode, seededFamily, seededHousehold,
} from './helpers.js';

const familyJoin = (code = CODE, extra = {}) => ({ role: 'family', joinedAt: serverTimestamp(), code, ...extra });
const memberRef = (uid, actingUid = uid, hid = HID) => doc(db(env(), actingUid), `households/${hid}/members/${uid}`);

let testEnv;
const env = () => testEnv;

describe('members', () => {
  before(async () => { testEnv = await createTestEnv(); });
  after(async () => { await testEnv.cleanup(); });
  beforeEach(async () => { await testEnv.clearFirestore(); });

  describe('kiosk joins its own household', () => {
    beforeEach(async () => {
      await seed(testEnv, { [`households/${HID}`]: seededHousehold()[`households/${HID}`] });
    });

    it('allows the household kiosk to add itself as kiosk', async () => {
      await assertSucceeds(setDoc(memberRef(KIOSK), { role: 'kiosk', joinedAt: serverTimestamp() }));
    });

    it('denies another kiosk claiming the kiosk role', async () => {
      await assertFails(setDoc(memberRef(OTHER_KIOSK), { role: 'kiosk', joinedAt: serverTimestamp() }));
    });

    it('denies creating a member doc for another uid', async () => {
      await assertFails(setDoc(memberRef(STRANGER, KIOSK), { role: 'kiosk', joinedAt: serverTimestamp() }));
    });

    it('denies a kiosk role in a batch that claims someone else\'s household', async () => {
      await assertFails(householdBatch(db(testEnv, OTHER_KIOSK), { kioskUid: OTHER_KIOSK }).commit());
    });
  });

  describe('family joins with a pairing code', () => {
    beforeEach(async () => {
      await seed(testEnv, { ...seededHousehold(), ...seededHousehold(OTHER_HID, OTHER_KIOSK), ...seededCode() });
    });

    it('allows a family join with a live code for this household', async () => {
      await assertSucceeds(setDoc(memberRef(FAMILY), familyJoin()));
    });

    it('allows the family to look up the code, then join, then read the household', async () => {
      const familyDb = db(testEnv, FAMILY);
      const code = await assertSucceeds(getDoc(doc(familyDb, `pairingCodes/${CODE}`)));
      const hid = code.data().householdId;
      await assertSucceeds(setDoc(doc(familyDb, `households/${hid}/members/${FAMILY}`), familyJoin()));
      await assertSucceeds(getDoc(doc(familyDb, `households/${hid}`)));
    });

    it('denies an expired code', async () => {
      await seed(testEnv, seededCode({ expiresInMinutes: -1 }));
      await assertFails(setDoc(memberRef(FAMILY), familyJoin()));
    });

    it('denies a code issued for another household', async () => {
      await seed(testEnv, seededCode({ code: '654321', hid: OTHER_HID, createdBy: OTHER_KIOSK }));
      await assertFails(setDoc(memberRef(FAMILY), familyJoin('654321')));
    });

    it('denies a code that does not exist', async () => {
      await assertFails(setDoc(memberRef(FAMILY), familyJoin('000000')));
    });

    it('denies a join without a code', async () => {
      await assertFails(setDoc(memberRef(FAMILY), { role: 'family', joinedAt: serverTimestamp() }));
    });

    it('denies a family user claiming the kiosk role', async () => {
      await assertFails(setDoc(memberRef(FAMILY), { role: 'kiosk', joinedAt: serverTimestamp(), code: CODE }));
      await assertFails(setDoc(memberRef(FAMILY), { role: 'kiosk', joinedAt: serverTimestamp() }));
    });

    it('denies an unknown role', async () => {
      await assertFails(setDoc(memberRef(FAMILY), { ...familyJoin(), role: 'admin' }));
    });

    it('denies extra fields', async () => {
      await assertFails(setDoc(memberRef(FAMILY), familyJoin(CODE, { name: 'Grandchild' })));
    });

    it('denies adding someone else as family', async () => {
      await assertFails(setDoc(memberRef(STRANGER, FAMILY), familyJoin()));
    });

    it('denies an unauthenticated join', async () => {
      await assertFails(setDoc(doc(db(testEnv, null), `households/${HID}/members/${FAMILY}`), familyJoin()));
    });
  });

  describe('read / update / delete', () => {
    beforeEach(async () => { await seed(testEnv, { ...seededHousehold(), ...seededFamily() }); });

    it('allows members to list the members', async () => {
      await assertSucceeds(getDocs(collection(db(testEnv, KIOSK), `households/${HID}/members`)));
      await assertSucceeds(getDocs(collection(db(testEnv, FAMILY), `households/${HID}/members`)));
    });

    it('allows the kiosk to query for family members', async () => {
      const members = collection(db(testEnv, KIOSK), `households/${HID}/members`);
      await assertSucceeds(getDocs(query(members, where('role', '==', 'family'))));
    });

    it('denies a non-member list or get', async () => {
      await assertFails(getDocs(collection(db(testEnv, STRANGER), `households/${HID}/members`)));
      await assertFails(getDoc(memberRef(KIOSK, STRANGER)));
    });

    it('denies updates, including role changes', async () => {
      await assertFails(updateDoc(memberRef(FAMILY), { role: 'kiosk' }));
      await assertFails(updateDoc(memberRef(KIOSK), { role: 'kiosk' }));
    });

    it('allows a member to delete their own doc', async () => {
      await assertSucceeds(deleteDoc(memberRef(FAMILY)));
    });

    it('denies deleting another member', async () => {
      await assertFails(deleteDoc(memberRef(FAMILY, KIOSK)));
      await assertFails(deleteDoc(memberRef(KIOSK, FAMILY)));
    });
  });
});
