import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, HID, KIOSK, OTHER_HID, OTHER_KIOSK, STRANGER, WEEK_ID, createTestEnv, db, seed, seededFamily,
  seededHousehold, validDigest,
} from './helpers.js';

describe('digests', () => {
  let env;
  const digests = (uid, hid = HID) => collection(db(env, uid), `households/${hid}/digests`);
  const digestRef = (uid, weekId = WEEK_ID) => doc(db(env, uid), `households/${HID}/digests/${weekId}`);

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, { ...seededHousehold(), ...seededFamily(), ...seededHousehold(OTHER_HID, OTHER_KIOSK) });
  });

  describe('create', () => {
    it('allows a family member to write a valid digest', async () => {
      await assertSucceeds(setDoc(digestRef(FAMILY), validDigest()));
    });

    it('allows a captionCount of 0', async () => {
      await assertSucceeds(setDoc(digestRef(FAMILY), validDigest(FAMILY, { captionCount: 0 })));
    });

    it('denies the kiosk and non-members', async () => {
      await assertFails(setDoc(digestRef(KIOSK), validDigest(KIOSK)));
      await assertFails(setDoc(digestRef(STRANGER), validDigest(STRANGER)));
      await assertFails(setDoc(digestRef(OTHER_KIOSK), validDigest(OTHER_KIOSK)));
      await assertFails(setDoc(digestRef(null), validDigest()));
    });

    it('denies a malformed week ID', async () => {
      for (const weekId of ['2026-47', '2026-W7', '26-W47', '2026-w47', '2026-W470', 'latest']) {
        await assertFails(setDoc(digestRef(FAMILY, weekId), validDigest()));
      }
    });

    it('denies a second create for the same week (delete first to regenerate)', async () => {
      await assertSucceeds(setDoc(digestRef(FAMILY), validDigest()));
      await assertFails(setDoc(digestRef(FAMILY), validDigest()));
    });

    it('denies empty, over-long, or non-string summaries', async () => {
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { summary: '' })));
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { summary: 'a'.repeat(2001) })));
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { summary: 3 })));
    });

    it('allows a summary of exactly 2000 characters', async () => {
      await assertSucceeds(setDoc(digestRef(FAMILY), validDigest(FAMILY, { summary: 'a'.repeat(2000) })));
    });

    it('denies a negative or non-integer captionCount', async () => {
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { captionCount: -1 })));
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { captionCount: 1.5 })));
    });

    it('denies a source other than IN_CLOUD', async () => {
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { source: 'ON_DEVICE' })));
    });

    it('denies a non-timestamp weekStart and a client-chosen createdAt', async () => {
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { weekStart: '2026-11-16' })));
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { createdAt: Timestamp.now() })));
    });

    it('denies createdBy naming someone else', async () => {
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { createdBy: KIOSK })));
    });

    it('denies extra and missing fields', async () => {
      await assertFails(setDoc(digestRef(FAMILY), validDigest(FAMILY, { captions: ['a'] })));
      const { source, ...withoutSource } = validDigest();
      await assertFails(setDoc(digestRef(FAMILY), withoutSource));
    });
  });

  describe('read / update / delete', () => {
    beforeEach(async () => {
      await seed(env, {
        [`households/${HID}/digests/${WEEK_ID}`]: { ...validDigest(), createdAt: Timestamp.now() },
      });
    });

    it('allows members to get and list', async () => {
      await assertSucceeds(getDoc(digestRef(FAMILY)));
      await assertSucceeds(getDoc(digestRef(KIOSK)));
      await assertSucceeds(getDocs(digests(FAMILY)));
    });

    it('denies a non-member reading digests', async () => {
      await assertFails(getDoc(digestRef(STRANGER)));
      await assertFails(getDocs(digests(STRANGER)));
      await assertFails(getDocs(digests(OTHER_KIOSK)));
    });

    it('denies updates, even by family members', async () => {
      await assertFails(updateDoc(digestRef(FAMILY), { summary: 'Edited.' }));
    });

    it('allows a family member to delete (to regenerate)', async () => {
      await assertSucceeds(deleteDoc(digestRef(FAMILY)));
    });

    it('denies the kiosk and non-members deleting', async () => {
      await assertFails(deleteDoc(digestRef(KIOSK)));
      await assertFails(deleteDoc(digestRef(STRANGER)));
    });
  });
});
