const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTimestamp(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function futureTimestamp(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
      .get()
  );
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("m1")
      .set({
        userId: ALICE_UID,
        category: "Vault",
        title: "Unauthorized",
        content: "Blocked",
        isPinned: false,
        createdAt: pastTimestamp(),
        updatedAt: pastTimestamp(),
      })
  );
});

test("User profile: owner CRUD works, cross-user & ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTimestamp(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      avatarId: 3,
      selectedModelId: "inomokgoko/icynigma.ai",
      themePresetId: "void_obsidian",
      hackerThemeEnabled: false,
      webSearchEnabled: true,
      voiceAutoSpeak: true,
      geminiFallbackEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner partial update succeeds including TTS preferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themePresetId: "cryo_frost_glass",
      hackerThemeEnabled: true,
      ttsSpeechRate: 1.25,
      ttsPitch: 0.95,
      ttsVoiceName: "en-us-x-sfg-local",
      updatedAt: pastTimestamp(1000),
    })
  );

  // Out-of-bounds ttsSpeechRate and ttsPitch rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ttsSpeechRate: 2.5,
      updatedAt: pastTimestamp(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ttsPitch: 0.5,
      updatedAt: pastTimestamp(500),
    })
  );

  // Backwards timestamp update rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Stale Write",
      updatedAt: pastTimestamp(20000),
    })
  );

  // Cross-user read & write & delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastTimestamp(500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());

  // Listing /users collection is denied
  await assertFails(aliceDb.collection("users").get());

  // Shadow update with ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTimestamp(500),
    })
  );

  // Invalid theme enum rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themePresetId: "invalid_theme",
      updatedAt: pastTimestamp(500),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastTimestamp(1000),
      updatedAt: pastTimestamp(500),
    })
  );
});

test("Prompt templates: owner CRUD + validation + whitespace & future timestamp guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTimestamp(10000);
  const tplRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("prompt_templates")
    .doc("tpl_1");

  await assertSucceeds(
    tplRef.set({
      userId: ALICE_UID,
      title: "Root Cause Debug",
      category: "Coding",
      content: "Find the root cause of [bug]",
      isPreset: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Whitespace-only content rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
      .doc("tpl_blank")
      .set({
        userId: ALICE_UID,
        title: "   ",
        category: "Custom",
        content: "Valid body",
        isPreset: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Bounded ordered list succeeds for owner
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
      .where("category", "==", "Coding")
      .orderBy("isPreset", "asc")
      .orderBy("updatedAt", "desc")
      .limit(25)
      .get()
  );

  // Bob cannot list or read Alice's templates
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
      .limit(25)
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
      .doc("tpl_1")
      .get()
  );

  // Valid partial update succeeds
  await assertSucceeds(
    tplRef.update({
      title: "Updated Debug Brief",
      updatedAt: pastTimestamp(1000),
    })
  );

  // Invalid category rejected
  await assertFails(
    tplRef.update({
      category: "InvalidCat",
      updatedAt: pastTimestamp(500),
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
      .doc("tpl_future")
      .set({
        userId: ALICE_UID,
        title: "Future",
        category: "Custom",
        content: "Body",
        isPreset: false,
        createdAt: futureTimestamp(),
        updatedAt: futureTimestamp(),
      })
  );

  // Extra @DocumentId 'id' key rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
      .doc("tpl_extra")
      .set({
        id: "tpl_extra",
        userId: ALICE_UID,
        title: "Extra ID",
        category: "Custom",
        content: "Body",
        isPreset: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(tplRef.delete());
});

test("Batched thread + message integrity (existsAfter), validation & cursor pagination", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t1 = pastTimestamp(15000);
  const t2 = pastTimestamp(10000);
  const t3 = pastTimestamp(5000);

  // Orphaned message creation without parent thread fails existsAfter check
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("threads")
      .doc("missing_thread")
      .collection("messages")
      .doc("msg_orphan")
      .set({
        userId: ALICE_UID,
        role: "user",
        content: "Orphaned message",
        createdAt: t1,
        updatedAt: t1,
      })
  );

  // Atomic WriteBatch creating thread + messages succeeds
  const threadRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("threads")
    .doc("thread_1");
  const batch = aliceDb.batch();
  batch.set(threadRef, {
    userId: ALICE_UID,
    title: "Session 1",
    messageCount: 3,
    lastMessagePreview: "Third message",
    createdAt: t1,
    updatedAt: t3,
  });
  batch.set(threadRef.collection("messages").doc("msg_1"), {
    userId: ALICE_UID,
    role: "user",
    content: "First message",
    createdAt: t1,
    updatedAt: t1,
  });
  batch.set(threadRef.collection("messages").doc("msg_2"), {
    userId: ALICE_UID,
    role: "assistant",
    content: "Second message",
    providerTag: "iEnigma AI (Firebase AI Logic)",
    createdAt: t2,
    updatedAt: t2,
  });
  batch.set(threadRef.collection("messages").doc("msg_3"), {
    userId: ALICE_UID,
    role: "user",
    content: "Third message",
    createdAt: t3,
    updatedAt: t3,
  });
  await assertSucceeds(batch.commit());

  // Cursor pagination on messages (limit 2 + startAfter)
  const page1Snap = await assertSucceeds(
    threadRef
      .collection("messages")
      .orderBy("createdAt", "desc")
      .limit(2)
      .get()
  );
  assert.equal(page1Snap.docs.length, 2);
  assert.equal(page1Snap.docs[0].id, "msg_3");

  const page2Snap = await assertSucceeds(
    threadRef
      .collection("messages")
      .orderBy("createdAt", "desc")
      .startAfter(page1Snap.docs[page1Snap.docs.length - 1])
      .limit(2)
      .get()
  );
  assert.equal(page2Snap.docs.length, 1);
  assert.equal(page2Snap.docs[0].id, "msg_1");

  // Cross-user thread & message list denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("threads")
      .orderBy("updatedAt", "desc")
      .limit(20)
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("threads")
      .doc("thread_1")
      .collection("messages")
      .limit(10)
      .get()
  );

  // Negative messageCount rejected
  await assertFails(
    threadRef.update({
      messageCount: -1,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Invalid role rejected
  await assertFails(
    threadRef.collection("messages").doc("msg_bad_role").set({
      userId: ALICE_UID,
      role: "admin",
      content: "Spoofed role",
      createdAt: t3,
      updatedAt: t3,
    })
  );
});

test("Memories enforce owner isolation, pinned-only query bounds, and ID poisoning guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const t1 = pastTimestamp(10000);
  const t2 = pastTimestamp(5000);

  const memBatch = aliceDb.batch();
  memBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1"),
    {
      userId: ALICE_UID,
      category: "Preference",
      title: "Tone",
      content: "Keep responses direct",
      isPinned: true,
      createdAt: t1,
      updatedAt: t1,
    }
  );
  memBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_2"),
    {
      userId: ALICE_UID,
      category: "Knowledge",
      title: "Note",
      content: "Unpinned background context",
      isPinned: false,
      createdAt: t2,
      updatedAt: t2,
    }
  );
  await assertSucceeds(memBatch.commit());

  // Pinned-only bounded query returns only pinned documents
  const pinnedSnap = await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .where("isPinned", "==", true)
      .orderBy("updatedAt", "desc")
      .limit(25)
      .get()
  );
  assert.equal(pinnedSnap.docs.length, 1);
  assert.equal(pinnedSnap.docs[0].id, "mem_1");

  // Cross-user read & write denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .where("isPinned", "==", true)
      .get()
  );

  // ID poisoning rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("bad id with spaces!")
      .set({
        userId: ALICE_UID,
        category: "Vault",
        title: "Bad ID",
        content: "Blocked",
        isPinned: false,
        createdAt: t1,
        updatedAt: t1,
      })
  );

  // Category + pinned ASC ordered query matches added composite index
  const unpinnedKnowledge = await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .where("category", "==", "Knowledge")
      .where("isPinned", "==", false)
      .orderBy("updatedAt", "desc")
      .limit(25)
      .get()
  );
  assert.equal(unpinnedKnowledge.docs.length, 1);
  assert.equal(unpinnedKnowledge.docs[0].id, "mem_2");

  // Updating or deleting a non-existent doc must fail strict resource != null ownership guard
  const missingRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("memories")
    .doc("mem_missing");
  await assertFails(
    missingRef.update({
      title: "Ghost Update",
      updatedAt: pastTimestamp(1000),
    })
  );
  await assertFails(missingRef.delete());
});

