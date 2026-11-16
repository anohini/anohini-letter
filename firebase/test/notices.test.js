import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, addDoc, collection, deleteDoc, doc, getDoc, getDocs, limit, orderBy, query, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, HID, KIOSK, OTHER_HID, OTHER_KIOSK, STRANGER, createTestEnv, db, seed, seededFamily, seededHousehold,
  validNotice,
} from './helpers.js';

describe('notices', () => {
  let env;
  const notices = (uid, hid = HID) => collection(db(env, uid), `households/${hid}/notices`);
  const noticeRef = (uid, id = 'late-wake-up-2026-11-16') => doc(db(env, uid), `households/${HID}/notices/${id}`);

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, { ...seededHousehold(), ...seededFamily(), ...seededHousehold(OTHER_HID, OTHER_KIOSK) });
  });

  describe('create', () => {
    it('allows the kiosk to write a valid notice', async () => {
      await assertSucceeds(setDoc(noticeRef(KIOSK), validNotice()));
      await assertSucceeds(addDoc(notices(KIOSK), validNotice()));
    });

    it('denies a family member writing a notice (only the kiosk writes)', async () => {
      await assertFails(setDoc(noticeRef(FAMILY), validNotice()));
      await assertFails(addDoc(notices(FAMILY), validNotice()));
    });

    it('denies a non-member, including another household\'s kiosk', async () => {
      await assertFails(addDoc(notices(STRANGER), validNotice()));
      await assertFails(addDoc(notices(OTHER_KIOSK), validNotice()));
      await assertFails(addDoc(notices(null), validNotice()));
    });

    it('denies a second create with the same ID (one notice per day)', async () => {
      await assertSucceeds(setDoc(noticeRef(KIOSK), validNotice()));
      await assertFails(setDoc(noticeRef(KIOSK), validNotice()));
    });

    it('denies an unknown kind', async () => {
      await assertFails(addDoc(notices(KIOSK), validNotice({ kind: 'NIGHT_ACTIVITY' })));
      await assertFails(addDoc(notices(KIOSK), validNotice({ kind: 'FALL_DETECTED' })));
    });

    it('denies empty, over-long, or non-string messages', async () => {
      await assertFails(addDoc(notices(KIOSK), validNotice({ message: '' })));
      await assertFails(addDoc(notices(KIOSK), validNotice({ message: 'a'.repeat(281) })));
      await assertFails(addDoc(notices(KIOSK), validNotice({ message: 7 })));
    });

    it('allows a message of exactly 280 characters', async () => {
      await assertSucceeds(addDoc(notices(KIOSK), validNotice({ message: 'a'.repeat(280) })));
    });

    it('denies a non-timestamp detectedAt', async () => {
      await assertFails(addDoc(notices(KIOSK), validNotice({ detectedAt: Date.now() })));
    });

    it('denies a client-chosen createdAt', async () => {
      await assertFails(addDoc(notices(KIOSK), validNotice({ createdAt: Timestamp.now() })));
    });

    it('denies extra and missing fields', async () => {
      await assertFails(addDoc(notices(KIOSK), validNotice({ severity: 'high' })));
      const { detectedAt, ...withoutDetectedAt } = validNotice();
      await assertFails(addDoc(notices(KIOSK), withoutDetectedAt));
    });
  });

  describe('read / update / delete', () => {
    beforeEach(async () => {
      await seed(env, {
        [`households/${HID}/notices/n1`]: { ...validNotice(), createdAt: Timestamp.now() },
      });
    });

    it('allows members to get and list (notice query)', async () => {
      await assertSucceeds(getDoc(noticeRef(FAMILY, 'n1')));
      await assertSucceeds(getDocs(query(notices(FAMILY), orderBy('detectedAt', 'desc'), limit(10))));
      await assertSucceeds(getDocs(notices(KIOSK)));
    });

    it('denies a non-member reading notices', async () => {
      await assertFails(getDoc(noticeRef(STRANGER, 'n1')));
      await assertFails(getDocs(notices(STRANGER)));
      await assertFails(getDocs(notices(OTHER_KIOSK)));
      await assertFails(getDocs(notices(null)));
    });

    it('denies updates, even by the kiosk', async () => {
      await assertFails(updateDoc(noticeRef(KIOSK, 'n1'), { message: 'Edited.' }));
      await assertFails(updateDoc(noticeRef(FAMILY, 'n1'), { message: 'Edited.' }));
    });

    it('allows members to delete', async () => {
      await assertSucceeds(deleteDoc(noticeRef(FAMILY, 'n1')));
    });

    it('denies a non-member delete', async () => {
      await assertFails(deleteDoc(noticeRef(STRANGER, 'n1')));
      await assertFails(deleteDoc(noticeRef(OTHER_KIOSK, 'n1')));
    });
  });
});
