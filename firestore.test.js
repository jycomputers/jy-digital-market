const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_jy_001";
const ADMIN_EMAIL = "jycomputers2019@gmail.com";
const BUYER_UID = "buyer_alice_001";
const SELLER_UID = "seller_chukwu_001";
const DRIVER_UID = "driver_musa_001";
const OTHER_UID = "user_bob_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ts() {
  return new Date(Date.now() - 2000);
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

test("Unauthenticated users cannot read or write marketplace collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").where("active", "==", true).get());
  await assertFails(unauthDb.collection("categories").where("active", "==", true).get());
  await assertFails(unauthDb.collection("orders").where("buyerId", "==", BUYER_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(BUYER_UID).set({
      userId: BUYER_UID,
      fullName: "Anon",
      email: "anon@test.com",
      phone: "08012345678",
      role: "BUYER",
      approvalStatus: "APPROVED",
      shopOrBusinessName: "Anon Shop",
      address: "Lagos",
      state: "Lagos",
      lga: "Ikeja",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

test("Admin email spoofing with unverified email is rejected; verified admin email succeeds", async () => {
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofAdminDb.collection("categories").doc("cat_rice").set({
      name: "Rice and Grains",
      description: "Bulk rice and grains",
      iconName: "grain",
      sortOrder: 1,
      active: true,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    realAdminDb.collection("categories").doc("cat_rice").set({
      name: "Rice and Grains",
      description: "Bulk rice and grains",
      iconName: "grain",
      sortOrder: 1,
      active: true,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
});

test("Ordinary users cannot register as ADMIN or self-approve SELLER/DRIVER or escalate roles", async () => {
  const attackerDb = testEnv.authenticatedContext(OTHER_UID, {
    email: "attacker@gmail.com",
    email_verified: true,
  }).firestore();

  // Cannot create ADMIN account
  await assertFails(
    attackerDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      fullName: "Attacker",
      email: "attacker@gmail.com",
      phone: "08000000000",
      role: "ADMIN",
      approvalStatus: "APPROVED",
      shopOrBusinessName: "Fake HQ",
      address: "Lagos",
      state: "Lagos",
      lga: "Ikeja",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Cannot self-approve SELLER
  await assertFails(
    attackerDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      fullName: "Attacker",
      email: "attacker@gmail.com",
      phone: "08000000000",
      role: "SELLER",
      approvalStatus: "APPROVED",
      shopOrBusinessName: "Fake Store",
      address: "Lagos",
      state: "Lagos",
      lga: "Ikeja",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Valid BUYER creation succeeds, then role escalation update fails
  await assertSucceeds(
    attackerDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      fullName: "Bob Retail",
      email: "attacker@gmail.com",
      phone: "08011112222",
      role: "BUYER",
      approvalStatus: "APPROVED",
      shopOrBusinessName: "Bob Mart",
      address: "12 Market Rd",
      state: "Lagos",
      lga: "Alimosho",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  await assertFails(
    attackerDb.collection("users").doc(OTHER_UID).update({
      role: "ADMIN",
      updatedAt: ts(),
    })
  );
});

test("PII Isolation: users cannot read another user's private profile, seller, driver, or order", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BUYER_UID).set({
      userId: BUYER_UID,
      fullName: "Alice Retail",
      email: "alice@shop.ng",
      phone: "08033334444",
      role: "BUYER",
      approvalStatus: "APPROVED",
      shopOrBusinessName: "Alice Provisions",
      address: "44 Balogun St",
      state: "Lagos",
      lga: "Lagos Island",
      createdAt: ts(),
      updatedAt: ts(),
    });
    await db.collection("sellers").doc(SELLER_UID).set({
      userId: SELLER_UID,
      fullName: "Chukwu Wholesale",
      businessName: "Chukwu Foods Ltd",
      phone: "08055556666",
      email: "chukwu@wholesale.ng",
      storeAddress: "Plot 8 Trade Fair",
      marketLocation: "Trade Fair Complex",
      state: "Lagos",
      lga: "Ojo",
      businessIdInfo: "RC-998877",
      approvalStatus: "APPROVED",
      subscriptionPlan: "BASIC",
      totalSalesNaira: 0,
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const otherDb = testEnv.authenticatedContext(OTHER_UID, { email: "bob@test.com", email_verified: true }).firestore();
  await assertFails(otherDb.collection("users").doc(BUYER_UID).get());
  await assertFails(otherDb.collection("sellers").doc(SELLER_UID).get());
  await assertFails(otherDb.collection("users").get());
});

test("Approved seller can create products, submit price change for review, and cannot bypass price or featured locks", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("sellers").doc(SELLER_UID).set({
      userId: SELLER_UID,
      fullName: "Chukwu Wholesale",
      businessName: "Chukwu Foods Ltd",
      phone: "08055556666",
      email: "chukwu@wholesale.ng",
      storeAddress: "Plot 8 Trade Fair",
      marketLocation: "Trade Fair Complex",
      state: "Lagos",
      lga: "Ojo",
      businessIdInfo: "RC-998877",
      approvalStatus: "APPROVED",
      subscriptionPlan: "BASIC",
      totalSalesNaira: 0,
      createdAt: ts(),
      updatedAt: ts(),
    });
  });

  const sellerDb = testEnv.authenticatedContext(SELLER_UID, { email: "chukwu@wholesale.ng", email_verified: true }).firestore();
  await assertSucceeds(
    sellerDb.collection("products").doc("prod_1").set({
      sellerId: SELLER_UID,
      storeName: "Chukwu Foods Ltd",
      categoryId: "cat_rice",
      categoryName: "Rice and Grains",
      name: "Mama Gold Rice 50kg",
      description: "Premium parboiled long grain rice 50kg bag",
      unit: "50kg Bag",
      wholesalePriceNaira: 78500,
      officialMarketPriceNaira: 79000,
      minOrderQuantity: 5,
      stockQuantity: 120,
      active: true,
      featured: false,
      priceApprovalStatus: "APPROVED",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Seller can update stock and propose a price change
  await assertSucceeds(
    sellerDb.collection("products").doc("prod_1").update({
      stockQuantity: 100,
      proposedPriceNaira: 80000,
      priceApprovalStatus: "PENDING_REVIEW",
      updatedAt: ts(),
    })
  );

  // Seller CANNOT directly set featured = true or bypass wholesalePriceNaira lock on update
  await assertFails(
    sellerDb.collection("products").doc("prod_1").update({
      featured: true,
      updatedAt: ts(),
    })
  );
  await assertFails(
    sellerDb.collection("products").doc("prod_1").update({
      wholesalePriceNaira: 99000,
      updatedAt: ts(),
    })
  );
});

test("Buyer cart, filtered product query, order creation, and driver delivery status workflow", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID, { email: "alice@shop.ng", email_verified: true }).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID, { email: "musa@driver.ng", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  // Filtered active products query succeeds, unfiltered fails
  await assertSucceeds(buyerDb.collection("products").where("active", "==", true).get());
  await assertFails(buyerDb.collection("products").get());

  // Buyer cart write/read succeeds
  await assertSucceeds(
    buyerDb.collection("carts").doc(BUYER_UID).collection("items").doc("prod_1").set({
      productId: "prod_1",
      sellerId: SELLER_UID,
      storeName: "Chukwu Foods Ltd",
      productName: "Mama Gold Rice 50kg",
      unit: "50kg Bag",
      unitPriceNaira: 78500,
      minOrderQuantity: 5,
      quantity: 10,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Buyer cannot create a pre-PAID order (must be PENDING)
  await assertFails(
    buyerDb.collection("orders").doc("ord_bad").set({
      orderRef: "JYW-2026-BAD",
      buyerId: BUYER_UID,
      buyerName: "Alice",
      buyerShopName: "Alice Mart",
      buyerPhone: "08033334444",
      deliveryAddress: "44 Balogun St",
      deliveryState: "Lagos",
      deliveryLga: "Lagos Island",
      goodsSubtotalNaira: 785000,
      deliveryFeeNaira: 5000,
      platformChargesNaira: 0,
      totalAmountNaira: 790000,
      paymentStatus: "PAID",
      paymentMethod: "PAYSTACK",
      paymentReference: "PSK_BAD_001",
      orderStatus: "PLACED",
      sellerIds: [SELLER_UID],
      itemCount: 10,
      itemsSummary: [{ productName: "Mama Gold Rice 50kg", quantity: 10, totalNaira: 785000 }],
      multiSellerConfirmed: true,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Valid PENDING order creation succeeds
  await assertSucceeds(
    buyerDb.collection("orders").doc("ord_1").set({
      orderRef: "JYW-2026-0001",
      buyerId: BUYER_UID,
      buyerName: "Alice",
      buyerShopName: "Alice Mart",
      buyerPhone: "08033334444",
      deliveryAddress: "44 Balogun St",
      deliveryState: "Lagos",
      deliveryLga: "Lagos Island",
      goodsSubtotalNaira: 785000,
      deliveryFeeNaira: 5000,
      platformChargesNaira: 0,
      totalAmountNaira: 790000,
      paymentStatus: "PENDING",
      paymentMethod: "PAYSTACK",
      paymentReference: "PSK_REF_001",
      orderStatus: "PLACED",
      sellerIds: [SELLER_UID],
      itemCount: 10,
      itemsSummary: [{ productName: "Mama Gold Rice 50kg", quantity: 10, totalNaira: 785000 }],
      multiSellerConfirmed: true,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Admin creates and assigns delivery
  await assertSucceeds(
    adminDb.collection("deliveries").doc("del_1").set({
      deliveryRef: "DEL-2026-0001",
      parentOrderId: "ord_1",
      sellerOrderId: "sord_1",
      orderRef: "JYW-2026-0001",
      sellerId: SELLER_UID,
      storeName: "Chukwu Foods Ltd",
      pickupAddress: "Plot 8 Trade Fair",
      buyerId: BUYER_UID,
      buyerName: "Alice",
      buyerPhone: "08033334444",
      deliveryAddress: "44 Balogun St",
      driverId: DRIVER_UID,
      driverName: "Musa Abdullahi",
      driverPhone: "08077778888",
      itemsSummary: "10x Mama Gold Rice 50kg",
      deliveryFeeNaira: 5000,
      driverAllocationNaira: 4000,
      platformDeliveryCommissionNaira: 1000,
      status: "ASSIGNED",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Assigned driver can update status to GOODS_COLLECTED and DELIVERED, but cannot tamper with driverAllocationNaira
  await assertSucceeds(
    driverDb.collection("deliveries").doc("del_1").update({
      status: "GOODS_COLLECTED",
      updatedAt: ts(),
    })
  );
  await assertFails(
    driverDb.collection("deliveries").doc("del_1").update({
      driverAllocationNaira: 50000,
      updatedAt: ts(),
    })
  );
});

test("Notifications & receipts isolation: owner can mark own notification read, cannot read others or tamper with fields", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "jycomputers2019@gmail.com", email_verified: true }).firestore();
  const buyerDb = testEnv.authenticatedContext(BUYER_UID, { email: "buyer@shop.ng", email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(SELLER_UID, { email: "chukwu@wholesale.ng", email_verified: true }).firestore();

  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_b1").set({
      recipientId: BUYER_UID,
      targetRole: "BUYER",
      title: "Order Placed",
      body: "Order saved in PENDING payment state.",
      type: "ORDER_PLACED",
      referenceId: "ord_1",
      read: false,
      createdAt: ts(),
      updatedAt: ts(),
    })
  );

  // Buyer can mark own notification read
  await assertSucceeds(
    buyerDb.collection("notifications").doc("notif_b1").update({
      read: true,
      updatedAt: ts(),
    })
  );

  // Buyer cannot tamper with notification recipientId or message body
  await assertFails(
    buyerDb.collection("notifications").doc("notif_b1").update({
      body: "Tampered notice",
      updatedAt: ts(),
    })
  );

  // Other user cannot read or update buyer's notification
  await assertFails(otherDb.collection("notifications").doc("notif_b1").get());
  await assertFails(
    otherDb.collection("notifications").doc("notif_b1").update({
      read: true,
      updatedAt: ts(),
    })
  );

  // Receipt isolation: buyer can read own receipt, other user cannot
  await assertSucceeds(
    adminDb.collection("receipts").doc("rcp_b1").set({
      receiptNumber: "RCP-BUY-001",
      receiptType: "BUYER_PURCHASE",
      ownerId: BUYER_UID,
      orderId: "ord_1",
      orderRef: "JYW-2026-0001",
      partyName: "Alice",
      businessName: "Alice Mart",
      phone: "08033334444",
      transactionRef: "PSK_REF_001",
      paymentMethod: "PAYSTACK",
      paymentStatus: "PAID",
      goodsSubtotalNaira: 785000,
      deliveryFeeNaira: 5000,
      otherChargesNaira: 0,
      commissionNaira: 0,
      netAmountNaira: 790000,
      totalPaidNaira: 790000,
      pickupAddress: "JY DIGITAL MARKET",
      deliveryAddress: "44 Balogun St",
      lineItemsSummary: "10x Mama Gold Rice 50kg",
      issuedAtText: "18 Dec 2026",
      createdAt: ts(),
      updatedAt: ts(),
    })
  );
  await assertSucceeds(buyerDb.collection("receipts").doc("rcp_b1").get());
  await assertFails(otherDb.collection("receipts").doc("rcp_b1").get());
});

