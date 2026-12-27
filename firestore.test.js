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

function validPrefsPayload(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    cityKey: "tokyo",
    cityName: "東京",
    cityLat: 35.6762,
    cityLon: 139.6503,
    rssUrl: "https://feeds.bbci.co.uk/japanese/rss.xml",
    stepsGoal: 8000,
    caloriesGoalKcal: 400,
    activeMinutesGoal: 30,
    sleepGoalMinutes: 420,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTaskPayload(uid, ts = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    title: "タスクを消化する",
    dueIsoDate: "2026-12-21",
    dueTimeLabel: "23:10",
    notes: "確認事項あり",
    completed: false,
    listName: "タスク",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write preferences or tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validPrefsPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .set(validTaskPayload(ALICE_UID))
  );
});

test("Owner can create, read, and partially update user preferences", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(ref.set(validPrefsPayload(ALICE_UID)));
  await assertSucceeds(ref.get());

  await assertSucceeds(
    ref.update({
      cityKey: "osaka",
      cityName: "大阪",
      cityLat: 34.6937,
      cityLon: 135.5023,
      stepsGoal: 10000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    ref.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    ref.update({
      stepsGoal: 9000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner cannot list /users collection or access another user's docs", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validPrefsPayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("tasks")
      .doc("bob_task_1")
      .set(validTaskPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("tasks").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("tasks")
      .doc("bob_task_1")
      .update({ completed: true, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Owner can CRUD tasks with Kotlin-mirrored payloads and list subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const tasksRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks");

  await assertSucceeds(tasksRef.doc("task_1").set(validTaskPayload(ALICE_UID)));
  await assertSucceeds(tasksRef.get());
  await assertSucceeds(
    tasksRef.doc("task_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject unexpected @DocumentId "id" key inside document map
  const badPayload = { ...validTaskPayload(ALICE_UID), id: "task_2" };
  await assertFails(tasksRef.doc("task_2").set(badPayload));

  // Reject invalid title length
  await assertFails(
    tasksRef.doc("task_3").set({
      ...validTaskPayload(ALICE_UID),
      title: "",
    })
  );

  await assertSucceeds(tasksRef.doc("task_1").delete());
});
