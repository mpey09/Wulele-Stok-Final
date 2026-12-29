const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_other_456";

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

test("Unauthenticated user cannot access shop profile or products", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("products").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("products").doc("p_1").set({
      localId: 1,
      name: "Unauthorized",
      sku: "X",
      barcode: "1",
      categoryId: 1,
      costPriceHpp: 1000,
      sellPrice: 2000,
      stock: 5,
      minStockAlert: 2,
      active: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create/update profile, products, transactions, and settle Kasbon", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);

  // Shop profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Toko Alice",
      email: "alice@example.com",
      storeName: "WuleleStock Alice",
      defaultTaxEnabled: false,
      defaultTaxRatePercent: 11,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Category
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("c_1").set({
      localId: 1,
      name: "LCD & Layar",
      iconKey: "lcd",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Product create + partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_1").set({
      localId: 1,
      name: "LCD Samsung A54",
      sku: "LCD-A54",
      barcode: "8991001",
      variant: "OLED Ori",
      categoryId: 1,
      costPriceHpp: 420000,
      sellPrice: 575000,
      stock: 10,
      minStockAlert: 3,
      imageResName: "img_part_lcd",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_1").update({
      stock: 8,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").get()
  );

  // Transaction Kasbon create + settle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t_1").set({
      localId: 1,
      invoiceNumber: "WS-261228-001",
      timestampMillis: Date.now() - 5000,
      subtotal: 575000,
      itemDiscountTotal: 0,
      cartDiscountAmount: 0,
      taxRatePercent: 0,
      taxAmount: 0,
      grandTotal: 575000,
      totalCostHpp: 420000,
      paymentMethod: "KASBON",
      paidAmount: 0,
      changeAmount: 0,
      customerName: "Budi",
      customerPhone: "08123456",
      debtSettled: false,
      cashierName: "Kasir",
      cashierRole: "CASHIER",
      notes: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t_1").update({
      debtSettled: true,
      paidAmount: 575000,
      changeAmount: 0,
      updatedAt: now,
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("products").doc("p_1").update({
      isAdmin: true,
      updatedAt: now,
    })
  );
});

test("Cross-user access and future timestamps are rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      storeName: "Bob Cell",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("products").get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("c_bad").set({
      localId: 9,
      name: "Future",
      iconKey: "lcd",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
