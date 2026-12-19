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

function buildValidTask(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Implement keyboard drag-and-drop",
    description: "Add arrow key shortcuts and drag targets",
    column: "TODAY",
    priority: "HIGH",
    sortOrder: 100,
    dueDateEpochDay: 20450,
    labels: ["UX", "Keyboard"],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read, list, create, or delete tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/tasks`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/tasks`)
      .doc("task_1")
      .set(buildValidTask(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/tasks`).doc("task_1").delete()
  );
});

test("Owner can list, create, move, edit, and delete valid tasks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksRef = aliceDb.collection(`users/${ALICE_UID}/tasks`);

  // Create
  await assertSucceeds(tasksRef.doc("task_1").set(buildValidTask(ALICE_UID)));

  // List subcollection
  await assertSucceeds(tasksRef.get());

  // Move action (column + sortOrder + updatedAt)
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      column: "IN_PROGRESS",
      sortOrder: 200,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Full edit action
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      title: "Ship FlowBoard",
      description: "Final polish",
      column: "DONE",
      priority: "URGENT",
      sortOrder: 50,
      dueDateEpochDay: -1,
      labels: [],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Delete
  await assertSucceeds(tasksRef.doc("task_1").delete());
});

test("Cross-user isolation blocks Bob from Alice's tasks", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection(`users/${ALICE_UID}/tasks`)
      .doc("alice_task")
      .set(buildValidTask(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/tasks`).get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/tasks`).doc("alice_task").get()
  );
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/tasks`)
      .doc("alice_task")
      .update({ column: "DONE", sortOrder: 1, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/tasks`).doc("alice_task").delete()
  );
});

test("Rejects @DocumentId 'id' field, invalid enums, future timestamps, and immutable field tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksRef = aliceDb.collection(`users/${ALICE_UID}/tasks`);

  // Extra 'id' field forbidden (matches @DocumentId exclusion)
  await assertFails(
    tasksRef.doc("task_bad_id").set(buildValidTask(ALICE_UID, { id: "task_bad_id" }))
  );

  // Ghost field rejected
  await assertFails(
    tasksRef.doc("task_ghost").set(buildValidTask(ALICE_UID, { isAdmin: true }))
  );

  // Invalid column enum
  await assertFails(
    tasksRef.doc("task_bad_col").set(buildValidTask(ALICE_UID, { column: "ARCHIVED" }))
  );

  // Invalid priority enum
  await assertFails(
    tasksRef.doc("task_bad_prio").set(buildValidTask(ALICE_UID, { priority: "CRITICAL" }))
  );

  // Future timestamp rejected
  await assertFails(
    tasksRef
      .doc("task_future")
      .set(buildValidTask(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Blank title rejected
  await assertFails(
    tasksRef.doc("task_blank").set(buildValidTask(ALICE_UID, { title: "" }))
  );

  // Create valid doc, then verify immutable fields cannot be mutated
  await assertSucceeds(tasksRef.doc("task_imm").set(buildValidTask(ALICE_UID)));

  await assertFails(
    tasksRef.doc("task_imm").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    tasksRef.doc("task_imm").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
