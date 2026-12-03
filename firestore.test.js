const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_s25fe_123";
const BOB_UID = "bob_s25fe_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validSnapshotPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    deviceModel: "Samsung SM-S731U",
    simState: "Ready",
    simOperator: "Cricket (310150)",
    networkOperator: "Cricket (310150)",
    signalSummary: "Good (3/4, -92 dBm, 5G)",
    readinessStatus: "CRICKET_OR_ATT_ACTIVE",
    reportText: "=== Cricket SIM Setup - Diagnostic Report ===\nModel: SM-S731U",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated user cannot read or write diagnosticSnapshots or setupProgress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("diagnosticSnapshots").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("diagnosticSnapshots").doc("snap_1")
      .set(validSnapshotPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("setupProgress").doc("current").get()
  );
});

test("Authenticated owner: valid diagnosticSnapshot create, query, partial note update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const snapRef = aliceDb.collection("users").doc(ALICE_UID).collection("diagnosticSnapshots").doc("snap_1");

  // Create without optional note and without @DocumentId `id`
  await assertSucceeds(snapRef.set(validSnapshotPayload(ALICE_UID)));

  // Mirror Kotlin query: orderBy("updatedAt", "desc")
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("diagnosticSnapshots")
      .orderBy("updatedAt", "desc")
      .get()
  );

  // Partial update of note + updatedAt
  await assertSucceeds(
    snapRef.update({
      note: "Called Cricket support - ticket #1042",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable createdAt or userId
  await assertFails(
    snapRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    snapRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Delete succeeds for owner
  await assertSucceeds(snapRef.delete());
});

test("Validation guards reject @DocumentId field, future timestamps, invalid enum, and oversized note", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const snaps = aliceDb.collection("users").doc(ALICE_UID).collection("diagnosticSnapshots");

  await assertFails(
    snaps.doc("bad_id_field").set(validSnapshotPayload(ALICE_UID, { id: "bad_id_field" }))
  );
  await assertFails(
    snaps.doc("future_ts").set(validSnapshotPayload(ALICE_UID, {
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    }))
  );
  await assertFails(
    snaps.doc("bad_status").set(validSnapshotPayload(ALICE_UID, { readinessStatus: "BYPASS_ACTIVE" }))
  );
  await assertFails(
    snaps.doc("long_note").set(validSnapshotPayload(ALICE_UID, { note: "x".repeat(501) }))
  );
});

test("Cross-user isolation: Alice cannot read, update, or delete Bob's snapshots or setupProgress", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore()
      .collection("users").doc(BOB_UID).collection("diagnosticSnapshots").doc("bob_snap")
      .set(validSnapshotPayload(BOB_UID));
    await context.firestore()
      .collection("users").doc(BOB_UID).collection("setupProgress").doc("current")
      .set({
        userId: BOB_UID,
        completedChecklistIds: ["eligibility"],
        completedApnSteps: [1, 2],
        createdAt: new Date(Date.now() - 5000),
        updatedAt: new Date(Date.now() - 5000),
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("diagnosticSnapshots").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("diagnosticSnapshots").doc("bob_snap")
      .update({ note: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("diagnosticSnapshots").doc("bob_snap").delete()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("setupProgress").doc("current").get()
  );
});

test("SetupProgress allows owner create & partial update on 'current' doc only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const progressRef = aliceDb.collection("users").doc(ALICE_UID).collection("setupProgress").doc("current");
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    progressRef.set({
      userId: ALICE_UID,
      completedChecklistIds: ["eligibility", "unlock"],
      completedApnSteps: [1, 2, 3],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    progressRef.update({
      completedChecklistIds: ["eligibility", "unlock", "byod_sim"],
      completedApnSteps: [1, 2, 3, 4],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Other progress doc IDs must be rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("setupProgress").doc("other").set({
      userId: ALICE_UID,
      completedChecklistIds: [],
      completedApnSteps: [],
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Default deny catch-all rejects arbitrary top-level collections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("admin").doc("config").get());
  await assertFails(aliceDb.collection("admin").doc("config").set({ unlocked: true }));
});
