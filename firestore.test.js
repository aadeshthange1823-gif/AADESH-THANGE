const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";
const ADMIN_UID = "admin_seagull_1";
const ADMIN_EMAIL = "aadeshthange1823@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validEnquiryCreate(userId, overrides = {}) {
  const nowPast = new Date(Date.now() - 2000);
  return {
    userId,
    referenceCode: "SEG-26-123456",
    customerName: "Alice Sharma",
    customerPhone: "+91 9876543210",
    financeType: "Used Vehicle Finance",
    status: "PENDING",
    valuationIncluded: true,
    existingLoanStatus: "YES",
    existingLoanAmount: 350000,
    existingLenderName: "HDFC Bank",
    manufacturingYear: 2022,
    kilometresDriven: 42000,
    customerCondition: "Good",
    aiBrand: "Hyundai",
    aiModel: "Creta",
    aiVariant: "SX",
    aiCondition: "Good",
    aiOdometerReading: "42100 km",
    aiConfidence: "High",
    aiNotes: "Minor scuff on rear bumper.",
    valuationDate: "29 Dec 2026",
    valuationStatus: "MANUAL_REQUIRED",
    valuationConfidence: "Manual Required",
    valuationDataSource: "Live market-price API not connected — Manual Valuation Required",
    photoCount: 0,
    createdAt: nowPast,
    updatedAt: nowPast,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write enquiries or photos", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("enquiries").get());
  await assertFails(
    unauth.collection("enquiries").doc("enq_1").set(validEnquiryCreate(ALICE_UID))
  );
  await assertFails(
    unauth.collection("enquiries").doc("enq_1").collection("photos").doc("p1").get()
  );
});

test("Customer can create valid enquiry (without optional fields or with AI valuation) and read own list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Standard enquiry without optional valuation fields
  await assertSucceeds(
    aliceDb.collection("enquiries").doc("enq_basic").set({
      userId: ALICE_UID,
      referenceCode: "SEG-26-100001",
      customerName: "Alice Basic",
      customerPhone: "9876543210",
      financeType: "Vehicle Refinance",
      status: "PENDING",
      valuationIncluded: false,
      existingLoanStatus: "NOT_SPECIFIED",
      photoCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Full enquiry with optional AI valuation data
  await assertSucceeds(
    aliceDb.collection("enquiries").doc("enq_full").set(validEnquiryCreate(ALICE_UID))
  );

  // Filtered query matches EnquiryRepository.observeMyEnquiries
  await assertSucceeds(
    aliceDb.collection("enquiries").where("userId", "==", ALICE_UID).get()
  );

  // Unfiltered query rejected for non-admin customer
  await assertFails(aliceDb.collection("enquiries").get());
});

test("Customer cannot self-approve, spoof userId, include @DocumentId 'id', or send future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertFails(
    aliceDb.collection("enquiries").doc("enq_spoof").set(validEnquiryCreate(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("enquiries").doc("enq_approved").set(
      validEnquiryCreate(ALICE_UID, { status: "APPROVED" })
    )
  );
  await assertFails(
    aliceDb.collection("enquiries").doc("enq_with_id").set(
      validEnquiryCreate(ALICE_UID, { id: "enq_with_id" })
    )
  );
  await assertFails(
    aliceDb.collection("enquiries").doc("enq_remarks").set(
      validEnquiryCreate(ALICE_UID, { adminRemarks: "Self approved" })
    )
  );
  await assertFails(
    aliceDb.collection("enquiries").doc("enq_future").set(
      validEnquiryCreate(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Cross-user isolation prevents Bob from reading or updating Alice's enquiry or photos", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("enquiries").doc("enq_alice").set(validEnquiryCreate(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb
      .collection("enquiries")
      .doc("enq_alice")
      .collection("photos")
      .doc("p_front")
      .set({
        ownerUserId: ALICE_UID,
        slot: "FRONT",
        label: "Front View",
        mimeType: "image/jpeg",
        thumbnailBase64: "dGVzdA==",
        createdAt: new Date(Date.now() - 1000),
      })
  );

  await assertFails(bobDb.collection("enquiries").doc("enq_alice").get());
  await assertFails(
    bobDb.collection("enquiries").doc("enq_alice").update({
      photoCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb
      .collection("enquiries")
      .doc("enq_alice")
      .collection("photos")
      .where("ownerUserId", "==", ALICE_UID)
      .get()
  );
});

test("Verified admin can list all enquiries, view photos, edit valuation, approve, and add remarks; unverified email spoof is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("enquiries").doc("enq_review").set(validEnquiryCreate(ALICE_UID))
  );

  // Unverified spoof attempt MUST fail
  const spoofAdmin = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(spoofAdmin.collection("enquiries").get());
  await assertFails(
    spoofAdmin.collection("enquiries").doc("enq_review").update({
      status: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified admin succeeds
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(adminDb.collection("enquiries").get());
  await assertSucceeds(
    adminDb.collection("enquiries").doc("enq_review").update({
      status: "APPROVED",
      valuationStatus: "VERIFIED_ADMIN",
      estimatedMarketValue: 900000,
      estimatedPriceMin: 860000,
      estimatedPriceMax: 940000,
      potentialFinanceAmount50: 450000,
      valuationConfidence: "Verified",
      valuationDataSource: "Verified by Seagull Enterprise Authorized Team",
      valuationDate: "29 Dec 2026",
      adminRemarks: "Verified against physical inspection and RC.",
      reviewedByEmail: ADMIN_EMAIL,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner cannot mutate photoCount once APPROVED (terminal state lock)
  await assertFails(
    aliceDb.collection("enquiries").doc("enq_review").update({
      photoCount: 2,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Customer can update photoCount before approval and read own filtered photos", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("enquiries").doc("enq_p").set(validEnquiryCreate(ALICE_UID))
  );
  await assertSucceeds(
    aliceDb.collection("enquiries").doc("enq_p").collection("photos").doc("p1").set({
      ownerUserId: ALICE_UID,
      slot: "ODOMETER",
      label: "Odometer Photo",
      mimeType: "image/jpeg",
      thumbnailBase64: "abc123",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("enquiries").doc("enq_p").update({
      photoCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb
      .collection("enquiries")
      .doc("enq_p")
      .collection("photos")
      .where("ownerUserId", "==", ALICE_UID)
      .get()
  );
});
