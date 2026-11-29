import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, limit, orderBy, query, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, FAMILY_2, HID, ILLUSTRATION_DAY, KIOSK, MAX_IMAGE_CHARS, OTHER_HID, OTHER_KIOSK, STRANGER, base64Jpeg,
  createTestEnv, db, jpegBytes, seed, seededFamily, seededHousehold, validIllustration,
} from './helpers.js';

const OTHER_FAMILY = 'other-family-uid';

describe('illustrations', () => {
  let env;
  const illustrations = (uid, hid = HID) => collection(db(env, uid), `households/${hid}/illustrations`);
  const illustrationRef = (uid, day = ILLUSTRATION_DAY, hid = HID) =>
    doc(db(env, uid), `households/${hid}/illustrations/${day}`);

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
    it('allows a family member to write a valid illustration for its day', async () => {
      await assertSucceeds(setDoc(illustrationRef(FAMILY), validIllustration()));
    });

    it('allows an image of exactly the limit and a model name of 60 characters', async () => {
      await assertSucceeds(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, {
        image: base64Jpeg(MAX_IMAGE_CHARS),
        model: 'm'.repeat(60),
      })));
    });

    it('lets the first writer win: no second write of a day, by anyone', async () => {
      await assertSucceeds(setDoc(illustrationRef(FAMILY), validIllustration()));
      await assertFails(setDoc(illustrationRef(FAMILY_2), validIllustration(FAMILY_2)));
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration()));
      await assertFails(updateDoc(illustrationRef(FAMILY), { image: base64Jpeg(2048) }));
    });

    it('allows one illustration for each day', async () => {
      await assertSucceeds(setDoc(illustrationRef(FAMILY), validIllustration()));
      await assertSucceeds(setDoc(illustrationRef(FAMILY_2, '2026-11-30'), validIllustration(FAMILY_2, { day: '2026-11-30' })));
    });

    it('denies the kiosk and non-members', async () => {
      await assertFails(setDoc(illustrationRef(KIOSK), validIllustration(KIOSK)));
      await assertFails(setDoc(illustrationRef(STRANGER), validIllustration(STRANGER)));
      await assertFails(setDoc(illustrationRef(OTHER_KIOSK), validIllustration(OTHER_KIOSK)));
      await assertFails(setDoc(illustrationRef(OTHER_FAMILY), validIllustration(OTHER_FAMILY)));
      await assertFails(setDoc(illustrationRef(null), validIllustration()));
    });

    it('denies a family member writing into another household', async () => {
      await assertFails(setDoc(illustrationRef(FAMILY, ILLUSTRATION_DAY, OTHER_HID), validIllustration()));
    });

    it('denies a day field that is not the document ID, or a malformed day', async () => {
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { day: '2026-11-28' })));
      await assertFails(setDoc(illustrationRef(FAMILY, '2026-11-28'), validIllustration()));
      for (const day of ['2026-1-29', '26-11-29', '20261129', 'today']) {
        await assertFails(setDoc(illustrationRef(FAMILY, day), validIllustration(FAMILY, { day })));
      }
    });

    it('denies any source but the cloud', async () => {
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { source: 'ON_DEVICE' })));
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { source: null })));
    });

    it('denies an empty, over-long or non-string model', async () => {
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { model: '' })));
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { model: 'm'.repeat(61) })));
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { model: 2 })));
    });

    it('denies an empty, over-long or non-string image', async () => {
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { image: '' })));
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { image: base64Jpeg(MAX_IMAGE_CHARS + 1) })));
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { image: jpegBytes() })));
    });

    it('denies someone else as the maker, and a client-chosen time', async () => {
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY_2)));
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { createdAt: Timestamp.now() })));
    });

    it('denies extra and missing fields', async () => {
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { prompt: 'a drawing' })));
      await assertFails(setDoc(illustrationRef(FAMILY), validIllustration(FAMILY, { scene: {} })));
      for (const key of ['image', 'day', 'createdAt', 'createdBy', 'source', 'model']) {
        const { [key]: _, ...missing } = validIllustration();
        await assertFails(setDoc(illustrationRef(FAMILY), missing));
      }
    });
  });

  describe('read / delete', () => {
    beforeEach(async () => {
      await seed(env, {
        [`households/${HID}/illustrations/${ILLUSTRATION_DAY}`]: { ...validIllustration(), createdAt: Timestamp.now() },
      });
    });

    it('allows members to get and list', async () => {
      await assertSucceeds(getDoc(illustrationRef(FAMILY)));
      await assertSucceeds(getDoc(illustrationRef(FAMILY_2)));
      await assertSucceeds(getDoc(illustrationRef(KIOSK)));
      await assertSucceeds(getDocs(query(illustrations(FAMILY), orderBy('day', 'desc'), limit(7))));
      await assertSucceeds(getDocs(illustrations(KIOSK)));
    });

    it('denies non-members reading illustrations', async () => {
      await assertFails(getDoc(illustrationRef(STRANGER)));
      await assertFails(getDocs(illustrations(STRANGER)));
      await assertFails(getDocs(illustrations(OTHER_KIOSK)));
      await assertFails(getDocs(illustrations(OTHER_FAMILY)));
      await assertFails(getDocs(illustrations(null)));
    });

    it('denies every delete', async () => {
      await assertFails(deleteDoc(illustrationRef(FAMILY)));
      await assertFails(deleteDoc(illustrationRef(KIOSK)));
      await assertFails(deleteDoc(illustrationRef(STRANGER)));
    });
  });
});
