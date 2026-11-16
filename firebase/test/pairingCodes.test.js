import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc } from 'firebase/firestore';
import {
  CODE, FAMILY, HID, KIOSK, OTHER_HID, OTHER_KIOSK, STRANGER, createTestEnv, db, minutesFromNow, seed,
  seededCode, seededHousehold,
} from './helpers.js';

const codeDoc = (overrides = {}) => ({
  householdId: HID, createdBy: KIOSK, expiresAt: minutesFromNow(10), ...overrides,
});

describe('pairingCodes', () => {
  let env;
  const codeRef = (uid, code = CODE) => doc(db(env, uid), `pairingCodes/${code}`);

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, { ...seededHousehold(), ...seededHousehold(OTHER_HID, OTHER_KIOSK) });
  });

  describe('create', () => {
    it('allows the household kiosk to issue a 10-minute code', async () => {
      await assertSucceeds(setDoc(codeRef(KIOSK), codeDoc()));
    });

    it('denies a kiosk issuing a code for another household', async () => {
      await assertFails(setDoc(codeRef(KIOSK), codeDoc({ householdId: OTHER_HID })));
    });

    it('denies a family member or stranger issuing a code', async () => {
      await assertFails(setDoc(codeRef(STRANGER), codeDoc({ createdBy: STRANGER })));
      await assertFails(setDoc(codeRef(FAMILY), codeDoc({ createdBy: FAMILY })));
    });

    it('denies createdBy that is not the caller', async () => {
      await assertFails(setDoc(codeRef(OTHER_KIOSK), codeDoc()));
    });

    it('denies expiry beyond 15 minutes', async () => {
      await assertFails(setDoc(codeRef(KIOSK), codeDoc({ expiresAt: minutesFromNow(16) })));
    });

    it('denies an already expired code', async () => {
      await assertFails(setDoc(codeRef(KIOSK), codeDoc({ expiresAt: minutesFromNow(-1) })));
    });

    it('denies a doc ID that is not 6 digits', async () => {
      await assertFails(setDoc(codeRef(KIOSK, '12345'), codeDoc()));
      await assertFails(setDoc(codeRef(KIOSK, 'abcdef'), codeDoc()));
    });

    it('denies extra fields', async () => {
      await assertFails(setDoc(codeRef(KIOSK), codeDoc({ note: 'x' })));
    });

    it('denies an unauthenticated create', async () => {
      await assertFails(setDoc(codeRef(null), codeDoc()));
    });

    it('denies overwriting an existing code (collision)', async () => {
      await seed(env, seededCode({ hid: OTHER_HID, createdBy: OTHER_KIOSK }));
      await assertFails(setDoc(codeRef(KIOSK), codeDoc()));
    });
  });

  describe('read / update / delete', () => {
    beforeEach(async () => { await seed(env, seededCode()); });

    it('allows any signed-in user to get a code', async () => {
      await assertSucceeds(getDoc(codeRef(STRANGER)));
      await assertSucceeds(getDoc(codeRef(FAMILY, '000000')));
    });

    it('denies an unauthenticated get', async () => {
      await assertFails(getDoc(codeRef(null)));
    });

    it('denies list, so codes cannot be enumerated', async () => {
      await assertFails(getDocs(collection(db(env, KIOSK), 'pairingCodes')));
      await assertFails(getDocs(collection(db(env, STRANGER), 'pairingCodes')));
    });

    it('denies update, even by the creator', async () => {
      await assertFails(updateDoc(codeRef(KIOSK), { expiresAt: minutesFromNow(14) }));
    });

    it('allows the creator to delete', async () => {
      await assertSucceeds(deleteDoc(codeRef(KIOSK)));
    });

    it('denies delete by anyone else', async () => {
      await assertFails(deleteDoc(codeRef(STRANGER)));
      await assertFails(deleteDoc(codeRef(OTHER_KIOSK)));
    });
  });
});
