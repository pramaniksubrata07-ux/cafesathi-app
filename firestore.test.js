const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_cafe_123";
const BOB_UID = "bob_cafe_456";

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

test("Unauthenticated user cannot read or write any CafeSathi collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(db.collection("global_notifications").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      shopName: "Hack Cafe",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create and update user profile; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      shopName: "Ma Tara Cyber Cafe",
      ownerName: "Subrata",
      phone: "9830011223",
      address: "Howrah, West Bengal",
      upiNote: "matara@upi",
      email: "owner@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      shopName: "Ma Tara Digital Seva",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & immutable createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ shopName: "Hijacked" }));
});

test("Owner can manage customers & token queue; cross-user and invalid payloads rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      tokenNo: 1,
      name: "Rahul Mondal",
      phone: "9876543210",
      serviceName: "SSC GD Constable",
      serviceCategory: "Exam",
      totalCharge: 150,
      paidAmount: 100,
      status: "Pending",
      docStatus: "Collected",
      deliveryMode: "WhatsApp PDF",
      notes: "Admit due next month",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Query list aligned with Kotlin observeCustomers()
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").orderBy("createdAt", "desc").get()
  );

  // Partial update marking paid & completed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").update({
      paidAmount: 150,
      status: "Completed",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId `id` inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_2").set({
      id: "cust_2",
      userId: ALICE_UID,
      tokenNo: 2,
      name: "Invalid",
      serviceName: "PAN",
      serviceCategory: "Identity",
      totalCharge: 100,
      paidAmount: 0,
      status: "Pending",
      docStatus: "Pending",
      deliveryMode: "Pickup",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_future").set({
      userId: ALICE_UID,
      tokenNo: 3,
      name: "Future",
      serviceName: "PAN",
      serviceCategory: "Identity",
      totalCharge: 100,
      paidAmount: 0,
      status: "Pending",
      docStatus: "Pending",
      deliveryMode: "Pickup",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid enum category
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_bad_cat").set({
      userId: ALICE_UID,
      tokenNo: 4,
      name: "Bad",
      serviceName: "Test",
      serviceCategory: "Illegal",
      totalCharge: 100,
      paidAmount: 0,
      status: "Pending",
      docStatus: "Pending",
      deliveryMode: "Pickup",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customers").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("customers").doc("cust_1").delete());
});

test("Owner can manage expenses; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      title: "A4 Glossy Photo Paper",
      category: "Paper & Ink",
      amount: 220,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_bad").set({
      userId: ALICE_UID,
      title: "Negative",
      category: "Other",
      amount: -10,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("expenses").get());
});

test("global_notifications is read-only for signed-in users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("global_notifications").doc("notif_1").set({
      title: "WBCS Prelims 2027",
      authority: "WBPSC",
      category: "West Bengal",
      lastDate: "28 Feb 2027",
      officialUrl: "https://psc.wb.gov.in",
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("global_notifications").get());
  await assertSucceeds(aliceDb.collection("global_notifications").doc("notif_1").get());
  await assertFails(
    aliceDb.collection("global_notifications").doc("notif_spoof").set({
      title: "Fake Alert",
      authority: "Spoof",
      category: "Central Govt",
      lastDate: "01 Jan 2028",
      officialUrl: "https://example.com",
    })
  );
});

test("Owner can manage applicants vault; unauthenticated, cross-user, and invalid payloads denied", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("applicants").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applicants").doc("app_1").set({
      userId: ALICE_UID,
      fullName: "Rahul Mondal",
      fatherName: "Suresh Mondal",
      motherName: "Mina Mondal",
      dob: "14/08/2003",
      gender: "Male",
      category: "SC",
      aadhaarLast4: "4821",
      pan: "ABCDE1234F",
      mobile: "9876543210",
      email: "rahul@example.com",
      address: "Barasat, WB",
      pin: "700124",
      state: "West Bengal",
      qualification: "HS 10+2",
      rollOrRegNo: "SSC-4401",
      photoPreset: "ssc_photo",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applicants").orderBy("updatedAt", "desc").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("applicants").doc("app_1").update({
      mobile: "9876543211",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("applicants").doc("app_1").update({
      fullAadhaar: "123456789012",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId id inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("applicants").doc("app_2").set({
      id: "app_2",
      userId: ALICE_UID,
      fullName: "Bad Doc",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("applicants").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("applicants").doc("app_1").delete());
});
