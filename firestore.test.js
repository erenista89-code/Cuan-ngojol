const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "driver_alice_123";
const BOB_UID = "driver_bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validEarningPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    platform: "GOJEK",
    amount: 175000,
    bonusAmount: 25000,
    expenseAmount: 30000,
    orderCount: 14,
    dateMillis: Date.now(),
    note: "Gacor area Sudirman",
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

test("Unauthenticated user cannot read, list, or write earnings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("earnings").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("earnings")
      .doc("earn_1")
      .set(validEarningPayload(ALICE_UID))
  );
});

test("Owner can list empty and populated earnings subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("earnings");

  await assertSucceeds(col.orderBy("dateMillis", "desc").get());

  await assertSucceeds(col.doc("earn_1").set(validEarningPayload(ALICE_UID)));
  await assertSucceeds(col.orderBy("dateMillis", "desc").get());
});

test("Owner can create earnings across all 4 ojol platforms and optional note omitted", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("earnings");

  for (const platform of ["GOJEK", "GRAB", "INDRIVE", "SHOPEE_FOOD"]) {
    const payload = validEarningPayload(ALICE_UID, { platform });
    delete payload.note;
    await assertSucceeds(col.doc(`earn_${platform}`).set(payload));
  }
});

test("Owner can partially update mutable fields while preserving createdAt and userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("earnings")
    .doc("earn_edit");

  await assertSucceeds(docRef.set(validEarningPayload(ALICE_UID)));

  await assertSucceeds(
    docRef.update({
      platform: "GRAB",
      amount: 210000,
      bonusAmount: 30000,
      expenseAmount: 35000,
      orderCount: 16,
      note: "Updated shift sore",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating createdAt or userId
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    docRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Owner can delete own earning record", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("earnings")
    .doc("earn_del");

  await assertSucceeds(docRef.set(validEarningPayload(ALICE_UID)));
  await assertSucceeds(docRef.delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("earnings")
      .doc("bob_earn_1")
      .set(validEarningPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("earnings");

  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_earn_1").get());
  await assertFails(bobCol.doc("bob_earn_1").update({ amount: 999999 }));
  await assertFails(bobCol.doc("bob_earn_1").delete());
  await assertFails(
    bobCol.doc("alice_spoof").set(validEarningPayload(ALICE_UID))
  );
});

test("Schema validation rejects invalid platform, negative/zero amount, extra id field, future timestamp, or oversized note", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("earnings");

  // Unknown platform
  await assertFails(
    col.doc("bad_1").set(validEarningPayload(ALICE_UID, { platform: "MAXIM" }))
  );

  // Zero amount
  await assertFails(
    col.doc("bad_2").set(validEarningPayload(ALICE_UID, { amount: 0 }))
  );

  // Negative expense
  await assertFails(
    col.doc("bad_3").set(validEarningPayload(ALICE_UID, { expenseAmount: -5000 }))
  );

  // Ghost @DocumentId 'id' field
  await assertFails(
    col.doc("bad_4").set(validEarningPayload(ALICE_UID, { id: "bad_4" }))
  );

  // Future timestamp
  await assertFails(
    col
      .doc("bad_5")
      .set(
        validEarningPayload(ALICE_UID, {
          createdAt: new Date(Date.now() + 60000),
        })
      )
  );

  // Oversized note (> 200 chars)
  await assertFails(
    col
      .doc("bad_6")
      .set(validEarningPayload(ALICE_UID, { note: "a".repeat(201) }))
  );
});
