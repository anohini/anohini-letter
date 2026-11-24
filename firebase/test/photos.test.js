import assert from 'node:assert/strict';
import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp, addDoc, collection, deleteDoc, doc, getDoc, getDocs, limit, orderBy, query, setDoc, updateDoc,
} from 'firebase/firestore';
import {
  FAMILY, HID, KIOSK, MAX_FROM_CHARS, MAX_NOTE_CHARS, MAX_PHOTO_BYTES, OTHER_HID, OTHER_KIOSK, STRANGER,
  createTestEnv, db, jpegBytes, seed, seededFamily, seededHousehold, validPhoto,
} from './helpers.js';

const OTHER_FAMILY = 'other-family-uid';

describe('photos', () => {
  let env;
  const photos = (uid, hid = HID) => collection(db(env, uid), `households/${hid}/photos`);
  const photoRef = (uid, id = 'p1') => doc(db(env, uid), `households/${HID}/photos/${id}`);

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => {
    await env.clearFirestore();
    await seed(env, {
      ...seededHousehold(),
      ...seededFamily(),
      ...seededHousehold(OTHER_HID, OTHER_KIOSK),
      ...seededFamily(OTHER_HID, OTHER_FAMILY),
    });
  });

  describe('create', () => {
    it('allows a family member to add a valid photo', async () => {
      await assertSucceeds(addDoc(photos(FAMILY), validPhoto()));
      await assertSucceeds(setDoc(photoRef(FAMILY, 'p2'), validPhoto()));
    });

    it('denies the kiosk adding a photo (only family members add photos)', async () => {
      await assertFails(addDoc(photos(KIOSK), validPhoto(KIOSK)));
    });

    it('denies a non-member, including another household\'s family member', async () => {
      await assertFails(addDoc(photos(STRANGER), validPhoto(STRANGER)));
      await assertFails(addDoc(photos(OTHER_FAMILY), validPhoto(OTHER_FAMILY)));
    });

    it('denies an unauthenticated write', async () => {
      await assertFails(addDoc(photos(null), validPhoto()));
    });

    it('allows a JPEG of exactly 700 KB', async () => {
      await assertSucceeds(addDoc(photos(FAMILY), validPhoto(FAMILY, { jpeg: jpegBytes(MAX_PHOTO_BYTES) })));
    });

    it('denies an oversized or empty JPEG', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { jpeg: jpegBytes(MAX_PHOTO_BYTES + 1) })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { jpeg: jpegBytes(0) })));
    });

    it('denies a non-bytes jpeg (string or URL)', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { jpeg: 'data:image/jpeg;base64,AAAA' })));
    });

    it('denies an extra field (for example location)', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { location: '35.0,139.0' })));
    });

    it('denies missing fields', async () => {
      const { width, ...withoutWidth } = validPhoto();
      await assertFails(addDoc(photos(FAMILY), withoutWidth));
    });

    it('denies out-of-range or non-integer dimensions', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { width: 0 })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { height: 4097 })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { width: 12.5 })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { height: '960' })));
    });

    it('allows the 4096 px edge', async () => {
      await assertSucceeds(addDoc(photos(FAMILY), validPhoto(FAMILY, { width: 4096, height: 1 })));
    });

    it('denies a client-chosen addedAt', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { addedAt: Timestamp.now() })));
    });

    it('denies addedBy naming someone else', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { addedBy: KIOSK })));
    });
  });

  describe('create with a few words (optional note and from)', () => {
    it('still allows a photo without them', async () => {
      const photo = validPhoto();
      assert.ok(!('note' in photo) && !('from' in photo));
      await assertSucceeds(addDoc(photos(FAMILY), photo));
    });

    it('allows a note with the sender\'s name', async () => {
      await assertSucceeds(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'We won on Sunday!', from: 'Haruto' })));
    });

    it('allows a note without a name', async () => {
      await assertSucceeds(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'We won on Sunday!' })));
    });

    it('allows a note of exactly 80 and a name of exactly 20 characters', async () => {
      await assertSucceeds(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'a'.repeat(MAX_NOTE_CHARS), from: 'b'.repeat(MAX_FROM_CHARS) })));
    });

    it('counts characters, not bytes (an 80-character Japanese note, a 20-character name)', async () => {
      await assertSucceeds(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'あ'.repeat(MAX_NOTE_CHARS), from: '陽'.repeat(MAX_FROM_CHARS) })));
    });

    it('denies from without note (a name only goes with words)', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { from: 'Haruto' })));
    });

    it('denies a note over 80 or a name over 20 characters', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'a'.repeat(MAX_NOTE_CHARS + 1) })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'Hi', from: 'b'.repeat(MAX_FROM_CHARS + 1) })));
    });

    it('denies an empty note or name', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: '' })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'Hi', from: '' })));
    });

    it('denies a note or name that is not a string', async () => {
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 42 })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: ['We', 'won'] })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'Hi', from: { name: 'Haruto' } })));
      await assertFails(addDoc(photos(FAMILY), validPhoto(FAMILY, { note: 'Hi', from: null })));
    });
  });

  describe('read / update / delete', () => {
    beforeEach(async () => {
      await seed(env, {
        [`households/${HID}/photos/p1`]: { ...validPhoto(), addedAt: Timestamp.now() },
      });
    });

    it('allows members (family and kiosk) to get and list', async () => {
      await assertSucceeds(getDoc(photoRef(FAMILY)));
      await assertSucceeds(getDocs(query(photos(FAMILY), orderBy('addedAt', 'desc'), limit(10))));
      await assertSucceeds(getDocs(photos(KIOSK)));
    });

    it('denies a non-member reading photos', async () => {
      await assertFails(getDoc(photoRef(STRANGER)));
      await assertFails(getDocs(photos(STRANGER)));
      await assertFails(getDocs(photos(OTHER_FAMILY)));
      await assertFails(getDocs(photos(null)));
    });

    it('denies updates, even by the family member who added it', async () => {
      await assertFails(updateDoc(photoRef(FAMILY), { width: 640 }));
      await assertFails(setDoc(photoRef(FAMILY), validPhoto()));
    });

    it('allows a family member to delete', async () => {
      await assertSucceeds(deleteDoc(photoRef(FAMILY)));
    });

    it('denies the kiosk and non-members deleting', async () => {
      await assertFails(deleteDoc(photoRef(KIOSK)));
      await assertFails(deleteDoc(photoRef(STRANGER)));
      await assertFails(deleteDoc(photoRef(OTHER_FAMILY)));
    });
  });
});
