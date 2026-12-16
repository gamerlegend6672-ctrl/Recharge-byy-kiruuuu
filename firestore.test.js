const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "chakub93@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("recharges").where("userId", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("coupons").get());
  await assertFails(unauthDb.collection("admin_config").get());
});

test("User profile isolation, zero initial balance, and ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = pastDate(5000);

  // Reject creating profile with non-zero initial wallet balance
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      walletBalancePaise: 50000,
      phoneVerified: false,
      kycVerified: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field like isAdmin: true
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      walletBalancePaise: 0,
      phoneVerified: false,
      kycVerified: false,
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      walletBalancePaise: 0,
      phoneVerified: false,
      kycVerified: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read or list Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Recharge lifecycle: demo create, terminal lock, and LIVE_VERIFIED spoofing blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = pastDate(5000);

  // Client cannot spoof LIVE_VERIFIED mode
  await assertFails(
    aliceDb.collection("recharges").doc("tx_spoof").set({
      userId: ALICE_UID,
      serviceType: "MOBILE_PREPAID",
      operatorName: "Jio",
      subscriberNumber: "9876543210",
      amountPaise: 29900,
      discountPaise: 0,
      payablePaise: 29900,
      paymentMethod: "WALLET",
      idempotencyKey: "idem_12345678",
      status: "INITIATED",
      mode: "LIVE_VERIFIED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Client cannot include @DocumentId `id` key
  await assertFails(
    aliceDb.collection("recharges").doc("tx_with_id").set({
      id: "tx_with_id",
      userId: ALICE_UID,
      serviceType: "MOBILE_PREPAID",
      operatorName: "Jio",
      subscriberNumber: "9876543210",
      amountPaise: 29900,
      discountPaise: 0,
      payablePaise: 29900,
      paymentMethod: "WALLET",
      idempotencyKey: "idem_12345678",
      status: "INITIATED",
      mode: "DEMO_SANDBOX",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid DEMO_SANDBOX recharge creation
  await assertSucceeds(
    aliceDb.collection("recharges").doc("tx_001").set({
      userId: ALICE_UID,
      serviceType: "MOBILE_PREPAID",
      operatorName: "Jio",
      circle: "Delhi NCR",
      subscriberNumber: "9876543210",
      planTitle: "2GB/Day Unlimited 28D",
      amountPaise: 29900,
      discountPaise: 2000,
      payablePaise: 27900,
      couponCode: "WELCOME20",
      paymentMethod: "WALLET",
      idempotencyKey: "idem_001_abcdef",
      status: "INITIATED",
      mode: "DEMO_SANDBOX",
      statusMessage: "Demo transaction initiated",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query succeeds, unfiltered query fails for non-admin
  await assertSucceeds(aliceDb.collection("recharges").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("recharges").get());
  await assertFails(bobDb.collection("recharges").doc("tx_001").get());

  // Transition to SUCCESS
  await assertSucceeds(
    aliceDb.collection("recharges").doc("tx_001").update({
      status: "SUCCESS",
      providerRef: "DEMO-MPAY-001",
      statusMessage: "Demo simulation completed",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock prevents customer from modifying SUCCESS transaction
  await assertFails(
    aliceDb.collection("recharges").doc("tx_001").update({
      status: "FAILED",
      updatedAt: pastDate(500),
    })
  );

  // Admin can manually reconcile / reverse
  await assertSucceeds(
    adminDb.collection("recharges").doc("tx_001").update({
      status: "REVERSED",
      statusMessage: "Reconciled by admin",
      updatedAt: pastDate(200),
    })
  );
});

test("Email spoofing with email_verified: false cannot access admin resources", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const ts = pastDate(2000);

  await assertFails(spoofedAdminDb.collection("admin_config").doc("provider_settings").get());
  await assertFails(
    spoofedAdminDb.collection("coupons").doc("cpn_1").set({
      code: "HACK99",
      title: "Fake",
      description: "Fake coupon",
      discountPaise: 5000,
      minOrderPaise: 1000,
      serviceScope: "ALL",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    realAdminDb.collection("admin_config").doc("provider_settings").set({
      providerName: "MPay4U Adapter",
      sandboxMode: true,
      jioCommissionBps: 250,
      airtelCommissionBps: 220,
      viCommissionBps: 280,
      bsnlCommissionBps: 350,
      utilityFeePaise: 0,
      updatedBy: ADMIN_UID,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    realAdminDb.collection("audit_logs").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      action: "UPDATE_PROVIDER_CONFIG",
      targetCollection: "admin_config",
      targetId: "provider_settings",
      details: "Enabled sandbox mode",
      createdAt: ts,
    })
  );

  // Audit logs are immutable
  await assertFails(
    realAdminDb.collection("audit_logs").doc("log_1").update({
      details: "Tampered",
    })
  );
});

test("User notifications subcollection works cleanly even when empty", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ts = pastDate(2000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      userId: ALICE_UID,
      title: "Welcome to Recharge Hub",
      body: "Account initialized in Demo Sandbox mode.",
      category: "SECURITY",
      read: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").update({
      read: true,
      updatedAt: pastDate(500),
    })
  );
});
