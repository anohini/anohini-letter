import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, addDoc, collection, deleteDoc, doc, getDoc, getDocs, orderBy, query, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, HID, KIOSK, OTHER_HID, OTHER_KIOSK, STRANGER, createTestEnv, db, seed, seededFamily,
  seededHousehold, validCaption,
} from './helpers.js';

describe('captions', () => {
  let env;
  const captions = (uid, hid = HID) => collection(db(env, uid), `households/${hid}/captions`);
  const captionRef = (uid, id = 'c1') => doc(db(env, uid), `households/${HID}/captions/${id}`);

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, { ...seededHousehold(), ...seededFamily(), ...seededHousehold(OTHER_HID, OTHER_KIOSK) });
  });

  describe('create', () => {
    it('allows the kiosk to write a valid caption', async () => {
      await assertSucceeds(addDoc(captions(KIOSK), validCaption()));
      await assertSucceeds(setDoc(captionRef(KIOSK, 'uuid-1'), validCaption({ source: 'IN_CLOUD' })));
    });

    it('denies a family member writing a caption (only the kiosk writes)', async () => {
      await assertFails(addDoc(captions(FAMILY), validCaption()));
      await assertFails(setDoc(captionRef(FAMILY, 'uuid-2'), validCaption()));
    });

    it('denies a non-member, including another household\'s kiosk', async () => {
      await assertFails(addDoc(captions(STRANGER), validCaption()));
      await assertFails(addDoc(captions(OTHER_KIOSK), validCaption()));
    });

    it('denies an unauthenticated write', async () => {
      await assertFails(addDoc(captions(null), validCaption()));
    });

    it('denies an extra field', async () => {
      await assertFails(addDoc(captions(KIOSK), validCaption({ mood: 'calm' })));
    });

    it('denies image-like fields', async () => {
      await assertFails(addDoc(captions(KIOSK), validCaption({ imageUrl: 'https://example.com/a.jpg' })));
      await assertFails(addDoc(captions(KIOSK), validCaption({ image: 'data:image/jpeg;base64,AAAA' })));
    });

    it('denies missing fields', async () => {
      const { source, ...withoutSource } = validCaption();
      await assertFails(addDoc(captions(KIOSK), withoutSource));
    });

    it('denies empty and over-long text', async () => {
      await assertFails(addDoc(captions(KIOSK), validCaption({ text: '' })));
      await assertFails(addDoc(captions(KIOSK), validCaption({ text: 'a'.repeat(281) })));
    });

    it('allows text of exactly 280 characters', async () => {
      await assertSucceeds(addDoc(captions(KIOSK), validCaption({ text: 'a'.repeat(280) })));
    });

    it('denies non-string text', async () => {
      await assertFails(addDoc(captions(KIOSK), validCaption({ text: 42 })));
    });

    it('denies an unknown source', async () => {
      await assertFails(addDoc(captions(KIOSK), validCaption({ source: 'SOMEWHERE' })));
    });

    it('denies a non-timestamp capturedAt', async () => {
      await assertFails(addDoc(captions(KIOSK), validCaption({ capturedAt: Date.now() })));
    });

    it('denies a client-chosen createdAt', async () => {
      await assertFails(addDoc(captions(KIOSK), validCaption({ createdAt: Timestamp.now() })));
    });
  });

  describe('read / update / delete', () => {
    beforeEach(async () => {
      await seed(env, {
        [`households/${HID}/captions/c1`]: { ...validCaption(), createdAt: Timestamp.now() },
      });
    });

    it('allows members to get and list (timeline query)', async () => {
      await assertSucceeds(getDoc(captionRef(FAMILY)));
      await assertSucceeds(getDocs(query(captions(FAMILY), orderBy('createdAt', 'desc'))));
      await assertSucceeds(getDocs(captions(KIOSK)));
    });

    it('denies a non-member reading captions', async () => {
      await assertFails(getDoc(captionRef(STRANGER)));
      await assertFails(getDocs(captions(STRANGER)));
      await assertFails(getDocs(captions(OTHER_KIOSK)));
    });

    it('denies an unauthenticated read', async () => {
      await assertFails(getDocs(captions(null)));
    });

    it('denies updates, even by members', async () => {
      await assertFails(updateDoc(captionRef(KIOSK), { text: 'Edited.' }));
      await assertFails(updateDoc(captionRef(FAMILY), { text: 'Edited.' }));
    });

    it('allows members to delete', async () => {
      await assertSucceeds(deleteDoc(captionRef(FAMILY)));
    });

    it('denies a non-member delete', async () => {
      await assertFails(deleteDoc(captionRef(STRANGER)));
    });
  });
});
