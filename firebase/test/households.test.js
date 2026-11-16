import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, Timestamp, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, HID, KIOSK, OTHER_KIOSK, STRANGER, createTestEnv, db, householdBatch, seed, seededFamily,
  seededHousehold,
} from './helpers.js';

describe('households', () => {
  let env;
  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => { await env.clearFirestore(); });

  describe('create', () => {
    it('allows a kiosk to create its own household', async () => {
      await assertSucceeds(setDoc(doc(db(env, KIOSK), `households/${HID}`),
        { kioskUid: KIOSK, createdAt: serverTimestamp() }));
    });

    it('allows household + kiosk member in one batch', async () => {
      await assertSucceeds(householdBatch(db(env, KIOSK)).commit());
    });

    it('denies an unauthenticated create', async () => {
      await assertFails(setDoc(doc(db(env, null), `households/${HID}`),
        { kioskUid: KIOSK, createdAt: serverTimestamp() }));
    });

    it('denies a household owned by someone else', async () => {
      await assertFails(setDoc(doc(db(env, KIOSK), `households/${HID}`),
        { kioskUid: OTHER_KIOSK, createdAt: serverTimestamp() }));
    });

    it('denies extra fields', async () => {
      await assertFails(setDoc(doc(db(env, KIOSK), `households/${HID}`),
        { kioskUid: KIOSK, createdAt: serverTimestamp(), name: 'x' }));
    });

    it('denies a client-chosen createdAt', async () => {
      await assertFails(setDoc(doc(db(env, KIOSK), `households/${HID}`),
        { kioskUid: KIOSK, createdAt: Timestamp.fromMillis(0) }));
    });
  });

  describe('read / update / delete', () => {
    beforeEach(async () => { await seed(env, { ...seededHousehold(), ...seededFamily() }); });

    it('allows the kiosk member to get', async () => {
      await assertSucceeds(getDoc(doc(db(env, KIOSK), `households/${HID}`)));
    });

    it('allows a family member to get', async () => {
      await assertSucceeds(getDoc(doc(db(env, FAMILY), `households/${HID}`)));
    });

    it('denies a non-member get', async () => {
      await assertFails(getDoc(doc(db(env, STRANGER), `households/${HID}`)));
    });

    it('denies an unauthenticated get', async () => {
      await assertFails(getDoc(doc(db(env, null), `households/${HID}`)));
    });

    it('denies list, even for members', async () => {
      await assertFails(getDocs(collection(db(env, KIOSK), 'households')));
    });

    it('denies update, even by the kiosk', async () => {
      await assertFails(updateDoc(doc(db(env, KIOSK), `households/${HID}`), { kioskUid: STRANGER }));
    });

    it('denies delete, even by the kiosk', async () => {
      await assertFails(deleteDoc(doc(db(env, KIOSK), `households/${HID}`)));
    });
  });
});
