const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_other_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write customers or rentals", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(db.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Rajesh Patil",
      mobile: "9876543210",
      address: "Pune",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create and update customer & material; cross-user access denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Suresh Shinde",
      mobile: "9822001122",
      address: "Nashik Road",
      notes: "Regular contractor",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      address: "College Road, Nashik",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & future timestamp & immutable createdAt change
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_bad_ts").set({
      userId: ALICE_UID,
      name: "Future TS",
      mobile: "9822001122",
      address: "Pune",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject Bob reading or writing Alice's data
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
    name: "Hijacked",
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Reject extra `id` field matching @DocumentId trap
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_2").set({
      id: "cust_2",
      userId: ALICE_UID,
      name: "With Id Field",
      mobile: "9999999999",
      address: "Mumbai",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Material CRUD, rental creation, partial return update, and immutable financial logs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("materials").doc("mat_ply").set({
      userId: ALICE_UID,
      name: "Plywood Sheet 8x4",
      category: "Plywood",
      unit: "Sheet",
      dailyRate: 25.0,
      totalQty: 100,
      availableQty: 100,
      rentedQty: 0,
      damagedQty: 0,
      missingQty: 0,
      lowStockAlert: 20,
      description: "Waterproof shuttering ply",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rentals").doc("rent_1").set({
      userId: ALICE_UID,
      billNumber: "GM-0001",
      customerId: "cust_1",
      customerName: "Suresh Shinde",
      customerMobile: "9822001122",
      startDateIso: "2026-12-01",
      status: "ACTIVE",
      items: [
        {
          materialId: "mat_ply",
          materialName: "Plywood Sheet 8x4",
          unit: "Sheet",
          dailyRate: 25.0,
          rentedQty: 100,
          returnedQty: 0,
          damagedReturnedQty: 0,
          missingReturnedQty: 0,
        },
      ],
      otherCharges: 0.0,
      settledReturnRent: 0.0,
      totalDamageCharges: 0.0,
      totalPaid: 0.0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial return update on rental succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("rentals").doc("rent_1").update({
      status: "PARTIAL_RETURN",
      items: [
        {
          materialId: "mat_ply",
          materialName: "Plywood Sheet 8x4",
          unit: "Sheet",
          dailyRate: 25.0,
          rentedQty: 100,
          returnedQty: 40,
          damagedReturnedQty: 0,
          missingReturnedQty: 0,
        },
      ],
      settledReturnRent: 5000.0,
      totalDamageCharges: 0.0,
      lastReturnDateIso: "2026-12-05",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Return record is append-only (no update/delete)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("return_records").doc("ret_1").set({
      userId: ALICE_UID,
      rentalId: "rent_1",
      billNumber: "GM-0001",
      customerId: "cust_1",
      customerName: "Suresh Shinde",
      returnDateIso: "2026-12-05",
      daysCharged: 5,
      returnedRentAmount: 5000.0,
      damageCharges: 0.0,
      items: [
        {
          materialId: "mat_ply",
          materialName: "Plywood Sheet 8x4",
          dailyRate: 25.0,
          returnedGoodQty: 40,
          damagedQty: 0,
          missingQty: 0,
          lineRent: 5000.0,
        },
      ],
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("return_records").doc("ret_1").delete()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("return_records").doc("ret_1").update({
      returnedRentAmount: 0.0,
    })
  );

  // Payment is immutable & delete forbidden
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_key_12345").set({
      userId: ALICE_UID,
      rentalId: "rent_1",
      billNumber: "GM-0001",
      customerId: "cust_1",
      customerName: "Suresh Shinde",
      receiptNumber: "RCP-0001",
      amount: 2000.0,
      method: "UPI",
      referenceNo: "UTR123456",
      paymentDateIso: "2026-12-05",
      idempotencyKey: "pay_key_12345",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_key_12345").delete()
  );

  // Empty list query on owner subcollection succeeds without resource.data errors
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").get()
  );
});
