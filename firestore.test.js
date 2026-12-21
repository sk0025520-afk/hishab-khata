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

test("Unauthenticated user cannot read or write transactions or preferences", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set({
        userId: ALICE_UID,
        title: "বাজার",
        amount: 450,
        type: "EXPENSE",
        category: "FOOD",
        paymentMethod: "CASH",
        dateEpochMillis: Date.now() - 5000,
        dateKey: "2026-12-20",
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("preferences")
      .get()
  );
});

test("Owner can create, list, partially update, and delete transactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_1");

  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      title: "সকালের বাজার",
      amount: 550,
      type: "EXPENSE",
      category: "FOOD",
      paymentMethod: "BKASH",
      note: "সবজি ও মাছ",
      dateEpochMillis: Date.now() - 5000,
      dateKey: "2026-12-20",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );

  await assertSucceeds(
    txRef.update({
      title: "সাপ্তাহিক বাজার",
      amount: 720,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    txRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject unexpected @DocumentId field on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_with_id")
      .set({
        id: "tx_with_id",
        userId: ALICE_UID,
        title: "Invalid",
        amount: 100,
        type: "EXPENSE",
        category: "FOOD",
        paymentMethod: "CASH",
        dateEpochMillis: Date.now() - 5000,
        dateKey: "2026-12-20",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_future")
      .set({
        userId: ALICE_UID,
        title: "Future",
        amount: 100,
        type: "EXPENSE",
        category: "FOOD",
        paymentMethod: "CASH",
        dateEpochMillis: Date.now() - 5000,
        dateKey: "2026-12-20",
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Reject negative/zero amount
  await assertFails(
    txRef.update({
      amount: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(txRef.delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const ts = new Date(Date.now() - 10000);
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("bob_tx")
      .set({
        userId: BOB_UID,
        title: "ববের খরচ",
        amount: 1200,
        type: "EXPENSE",
        category: "SHOPPING",
        paymentMethod: "CASH",
        dateEpochMillis: Date.now() - 5000,
        dateKey: "2026-12-20",
        createdAt: ts,
        updatedAt: ts,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("bob_tx")
      .get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("transactions").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("transactions")
      .doc("bob_tx")
      .update({ amount: 1, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Owner can manage preferences while non-preferences doc IDs fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const prefRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("settings")
    .doc("preferences");

  await assertSucceeds(
    prefRef.set({
      userId: ALICE_UID,
      monthlyBudget: 25000,
      useBengaliDigits: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    prefRef.update({
      monthlyBudget: 30000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("settings")
      .doc("other")
      .set({
        userId: ALICE_UID,
        monthlyBudget: 10000,
        useBengaliDigits: false,
        createdAt: created,
        updatedAt: created,
      })
  );
});
