const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_owner_1";
const ADMIN_MOBILE = "9173207775";
const CUST_A_UID = "cust_a_uid";
const CUST_B_UID = "cust_b_uid";
const CUST_A_MOBILE = "9876543210";
const CUST_B_MOBILE = "9123456789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = () => new Date(Date.now() - 2000);
const adminPinHash = "a".repeat(64);
const custAPinHash = "b".repeat(64);
const custBPinHash = "c".repeat(64);
const wrongPinHash = "f".repeat(64);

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

async function seedAdminAndCustomers() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate();
    await db.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      mobile: ADMIN_MOBILE,
      pinHash: adminPinHash,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("pin_auth").doc(ADMIN_MOBILE).set({
      mobile: ADMIN_MOBILE,
      pinHash: adminPinHash,
      role: "admin",
      usingDefaultPin: true,
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("pin_auth").doc(CUST_A_MOBILE).set({
      mobile: CUST_A_MOBILE,
      pinHash: custAPinHash,
      role: "customer",
      usingDefaultPin: true,
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("pin_auth").doc(CUST_B_MOBILE).set({
      mobile: CUST_B_MOBILE,
      pinHash: custBPinHash,
      role: "customer",
      usingDefaultPin: true,
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("store_meta").doc("config").set({
      storeName: "Adinathi Kirana Store",
      storeLocation: "Katisour, Dungarpur (Raj.)",
      upiId: "adinathikirana@upi",
      ownerUid: ADMIN_UID,
      ownerMobile: ADMIN_MOBILE,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("user_links").doc(CUST_A_UID).set({
      uid: CUST_A_UID,
      mobile: CUST_A_MOBILE,
      pinHash: custAPinHash,
      role: "customer",
      displayName: "Ramesh Patidar",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("user_links").doc(CUST_B_UID).set({
      uid: CUST_B_UID,
      mobile: CUST_B_MOBILE,
      pinHash: wrongPinHash, // deliberately mismatched PIN hash to test rule enforcement
      role: "customer",
      displayName: "Impostor",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(CUST_A_MOBILE).set({
      name: "Ramesh Patidar",
      mobile: CUST_A_MOBILE,
      address: "Katisour",
      usingDefaultPin: true,
      totalPurchases: 500,
      totalJama: 200,
      pendingBalance: 300,
      createdByUid: ADMIN_UID,
      lastActivityAt: ts,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(CUST_B_MOBILE).set({
      name: "Suresh Meena",
      mobile: CUST_B_MOBILE,
      usingDefaultPin: true,
      totalPurchases: 800,
      totalJama: 0,
      pendingBalance: 800,
      createdByUid: ADMIN_UID,
      lastActivityAt: ts,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bills").doc("bill_a1").set({
      billNumber: "AKS-1001",
      customerMobile: CUST_A_MOBILE,
      customerName: "Ramesh Patidar",
      items: [{ productId: "p1", name: "Atta", unit: "kg", qty: 10, rate: 40, lineTotal: 400 }],
      billTotal: 400,
      paymentMode: "UDHAAR",
      amountPaid: 0,
      previousBalance: 0,
      closingBalance: 400,
      billDateMillis: Date.now() - 10000,
      monthKey: "2026-12",
      yearKey: "2026",
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("bills").doc("bill_b1").set({
      billNumber: "AKS-1002",
      customerMobile: CUST_B_MOBILE,
      customerName: "Suresh Meena",
      items: [{ productId: "p2", name: "Oil", unit: "L", qty: 5, rate: 160, lineTotal: 800 }],
      billTotal: 800,
      paymentMode: "UDHAAR",
      amountPaid: 0,
      previousBalance: 0,
      closingBalance: 800,
      billDateMillis: Date.now() - 5000,
      monthKey: "2026-12",
      yearKey: "2026",
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("payments").doc("pay_a1").set({
      receiptNumber: "JAMA-1001",
      customerMobile: CUST_A_MOBILE,
      customerName: "Ramesh Patidar",
      amount: 100,
      paymentMode: "CASH",
      previousBalance: 400,
      closingBalance: 300,
      paymentDateMillis: Date.now() - 4000,
      monthKey: "2026-12",
      yearKey: "2026",
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated user: denied all reads and writes", async () => {
  await seedAdminAndCustomers();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").get());
  await assertFails(unauth.collection("pin_auth").doc(CUST_A_MOBILE).get());
  await assertFails(unauth.collection("users").doc(CUST_A_MOBILE).get());
  await assertFails(unauth.collection("bills").get());
  await assertFails(unauth.collection("payments").get());
});

test("First-run Admin bootstrap & PIN-gated multi-device admin claim", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    adminDb.collection("pin_auth").doc(ADMIN_MOBILE).set({
      mobile: ADMIN_MOBILE,
      pinHash: adminPinHash,
      role: "admin",
      usingDefaultPin: true,
      createdByUid: ADMIN_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("admins").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      mobile: ADMIN_MOBILE,
      pinHash: adminPinHash,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("store_meta").doc("config").set({
      storeName: "Adinathi Kirana Store",
      storeLocation: "Katisour, Dungarpur (Raj.)",
      upiId: "adinathikirana@upi",
      ownerUid: ADMIN_UID,
      ownerMobile: ADMIN_MOBILE,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Attacker with wrong PIN cannot register themselves as Admin or escalate user_links
  const attackerDb = testEnv.authenticatedContext(CUST_A_UID).firestore();
  await assertFails(
    attackerDb.collection("admins").doc(CUST_A_UID).set({
      uid: CUST_A_UID,
      mobile: ADMIN_MOBILE,
      pinHash: wrongPinHash,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    attackerDb.collection("user_links").doc(CUST_A_UID).set({
      uid: CUST_A_UID,
      mobile: CUST_A_MOBILE,
      pinHash: wrongPinHash,
      role: "admin",
      displayName: "Attacker",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Cannot list pin_auth collection
  await assertFails(attackerDb.collection("pin_auth").get());
});

test("Customer isolation: verified PIN link reads own Khata & changes own PIN; mismatched PIN fails", async () => {
  await seedAdminAndCustomers();
  const custADb = testEnv.authenticatedContext(CUST_A_UID).firestore();
  const custBDb = testEnv.authenticatedContext(CUST_B_UID).firestore();

  // Verified customer A succeeds
  await assertSucceeds(custADb.collection("users").doc(CUST_A_MOBILE).get());
  await assertSucceeds(custADb.collection("bills").where("customerMobile", "==", CUST_A_MOBILE).get());
  await assertSucceeds(custADb.collection("payments").where("customerMobile", "==", CUST_A_MOBILE).get());

  // Customer A cannot read Customer B
  await assertFails(custADb.collection("users").doc(CUST_B_MOBILE).get());
  await assertFails(custADb.collection("bills").where("customerMobile", "==", CUST_B_MOBILE).get());

  // Customer B with wrong pinHash in user_links is blocked even from CUST_B_MOBILE!
  await assertFails(custBDb.collection("users").doc(CUST_B_MOBILE).get());
  await assertFails(custBDb.collection("bills").where("customerMobile", "==", CUST_B_MOBILE).get());

  // Customer A can change their own PIN in pin_auth + user_links
  const newPinHash = "d".repeat(64);
  await assertSucceeds(
    custADb.collection("pin_auth").doc(CUST_A_MOBILE).update({
      pinHash: newPinHash,
      usingDefaultPin: false,
      updatedAt: pastDate(),
    })
  );
  await assertSucceeds(
    custADb.collection("user_links").doc(CUST_A_UID).update({
      pinHash: newPinHash,
      updatedAt: pastDate(),
    })
  );
});
