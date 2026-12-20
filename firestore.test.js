const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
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

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themePresetId: "cryo_frost_glass",
      hackerThemeEnabled: true,
      updatedAt: pastTimestamp(1000),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastTimestamp(1000),
    })
  );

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

test("Prompt templates: owner CRUD + validation + future timestamp guard", async () => {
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

  // List own templates succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
      .get()
  );

  // Bob cannot list or read Alice's templates
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("prompt_templates")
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

test("Memories, threads, and messages enforce owner isolation & role enums", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTimestamp(10000);

  const memRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("memories")
    .doc("mem_1");
  await assertSucceeds(
    memRef.set({
      userId: ALICE_UID,
      category: "Preference",
      title: "Tone",
      content: "Keep responses direct",
      isPinned: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_1")
      .get()
  );

  const threadRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("threads")
    .doc("thread_1");
  await assertSucceeds(
    threadRef.set({
      userId: ALICE_UID,
      title: "Session 1",
      createdAt: created,
      updatedAt: created,
    })
  );

  const msgRef = threadRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "assistant",
      content: "Ready to help.",
      providerTag: "iEnigma AI (Firebase AI Logic)",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid role rejected
  await assertFails(
    threadRef.collection("messages").doc("msg_bad_role").set({
      userId: ALICE_UID,
      role: "admin",
      content: "Spoofed role",
      createdAt: created,
      updatedAt: created,
    })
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
        createdAt: created,
        updatedAt: created,
      })
  );
});
