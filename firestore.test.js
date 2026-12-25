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

function conceptPayload(userId, title, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    title,
    summary: "Stores energy inside chemical bonds.",
    topic: "Biology",
    mentalAnchor: "Think of ATP as a rechargeable battery coin.",
    posX: 0.35,
    posY: 0.45,
    masteryLevel: 2,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function connectionPayload(userId, fromId, toId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    fromConceptId: fromId,
    toConceptId: toId,
    relationLabel: "powers synthesis of",
    bridgeType: "CAUSE_EFFECT",
    explanation: "Light reactions produce ATP which fuels the Calvin cycle.",
    memoryHook: "Solar chargers fill the battery before baking sugar.",
    recallQuestion: "How does ATP bridge the light reactions to sugar synthesis?",
    strength: 2,
    reviewCount: 0,
    aiGenerated: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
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

test("Unauthenticated user cannot read or write any Synapse collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("concepts").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("concepts")
      .doc("c1")
      .set(conceptPayload(ALICE_UID, "ATP"))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("connections").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("coachMessages").get()
  );
});

test("Owner can list empty subcollections without PERMISSION_DENIED", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("concepts").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("connections").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("coachMessages")
      .orderBy("createdAt", "asc")
      .get()
  );
});

test("Cross-user isolation blocks Bob from Alice's concepts and connections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("concepts")
      .doc("c1")
      .set(conceptPayload(ALICE_UID, "ATP"))
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("concepts")
      .doc("c1")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("concepts").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("concepts")
      .doc("c1")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("concepts")
      .doc("c1")
      .delete()
  );
});

test("Concept create/update validates schema, bounds, ghost fields, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("concepts");

  await assertSucceeds(col.doc("c1").set(conceptPayload(ALICE_UID, "ATP")));

  // Partial update: reposition node
  await assertSucceeds(
    col.doc("c1").update({
      posX: 0.72,
      posY: 0.25,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update: edit content
  await assertSucceeds(
    col.doc("c1").update({
      title: "ATP Synthase",
      masteryLevel: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on create
  await assertFails(
    col
      .doc("c2")
      .set(conceptPayload(ALICE_UID, "Ghost", { id: "c2" }))
  );

  // Reject future timestamp
  await assertFails(
    col
      .doc("c3")
      .set(
        conceptPayload(ALICE_UID, "Future", {
          createdAt: new Date(Date.now() + 60000),
          updatedAt: new Date(Date.now() + 60000),
        })
      )
  );

  // Reject immutable createdAt mutation
  await assertFails(
    col.doc("c1").update({
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject out-of-range coordinates
  await assertFails(
    col.doc("c1").update({
      posX: 1.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Connections enforce existsAfter integrity, disallow self-loops, and support recall review updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const concepts = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("concepts");
  const connections = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("connections");

  // Orphaned connection must fail
  await assertFails(
    connections
      .doc("edge_orphan")
      .set(connectionPayload(ALICE_UID, "missing_a", "missing_b"))
  );

  // Atomic batch creating 2 concepts + 1 connection must succeed via existsAfter
  const batch = aliceDb.batch();
  batch.set(concepts.doc("c1"), conceptPayload(ALICE_UID, "Light Reactions"));
  batch.set(concepts.doc("c2"), conceptPayload(ALICE_UID, "Calvin Cycle"));
  batch.set(
    connections.doc("e1"),
    connectionPayload(ALICE_UID, "c1", "c2")
  );
  await assertSucceeds(batch.commit());

  // Self-loop must fail
  await assertFails(
    connections
      .doc("e_self")
      .set(connectionPayload(ALICE_UID, "c1", "c1"))
  );

  // Recall strengthening update must succeed
  await assertSucceeds(
    connections.doc("e1").update({
      strength: 4,
      reviewCount: 1,
      lastReviewedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid bridgeType must fail
  await assertFails(
    connections.doc("e1").update({
      bridgeType: "RANDOM_TYPE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Changing endpoint IDs on update must fail
  await assertFails(
    connections.doc("e1").update({
      toConceptId: "c1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Coach messages are append-only and cannot be updated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const messages = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("coachMessages");

  await assertSucceeds(
    messages.doc("m1").set({
      userId: ALICE_UID,
      sender: "USER",
      content: "How should I connect ATP to neural signaling?",
      createdAt: new Date(Date.now() - 2000),
    })
  );

  await assertFails(
    messages.doc("m1").update({
      content: "Tampered message",
    })
  );

  await assertFails(
    messages.doc("m2").set({
      userId: ALICE_UID,
      sender: "SYSTEM",
      content: "Invalid sender",
      createdAt: new Date(Date.now() - 2000),
    })
  );
});
