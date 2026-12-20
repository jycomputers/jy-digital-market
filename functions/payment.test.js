const test = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");

const {
  PaymentSecurityError,
  nairaToKobo,
  koboToNaira,
  validateOrderIntegrity,
  validateInitializePaymentRequest,
  verifyPaystackResponse,
  verifyFlutterwaveResponse,
  verifyPaystackWebhookSignature,
  verifyFlutterwaveWebhookHeader,
  guardPhoneForReceipt,
  lockOrderInitializedAmount,
  finalizePaidOrderTransactional,
} = require("./paymentLogic");

function createInMemoryFirestore(initialData = {}) {
  const store = new Map();
  for (const [col, docs] of Object.entries(initialData)) {
    const colMap = new Map();
    for (const [id, data] of Object.entries(docs)) {
      colMap.set(id, structuredClone(data));
    }
    store.set(col, colMap);
  }

  function ensureCollection(name) {
    if (!store.has(name)) {
      store.set(name, new Map());
    }
    return store.get(name);
  }

  const FieldValue = {
    serverTimestamp: () => ({ __serverTimestamp: true }),
  };

  function makeDocRef(collectionName, docId) {
    return {
      id: docId,
      path: `${collectionName}/${docId}`,
      _collection: collectionName,
      _id: docId,
    };
  }

  function makeQuery(collectionName, filters = [], limitCount = null) {
    return {
      _isQuery: true,
      _collection: collectionName,
      _filters: filters,
      _limit: limitCount,
      where(field, op, value) {
        return makeQuery(collectionName, [...filters, { field, op, value }], limitCount);
      },
      limit(n) {
        return makeQuery(collectionName, filters, n);
      },
    };
  }

  let txQueue = Promise.resolve();

  const db = {
    _dump(collectionName) {
      return ensureCollection(collectionName);
    },
    collection(name) {
      return {
        doc(id) {
          return makeDocRef(name, id);
        },
        where(field, op, value) {
          return makeQuery(name, [{ field, op, value }], null);
        },
      };
    },
    async runTransaction(fn) {
      const execute = async () => {
        // Snapshot working copy to guarantee atomic rollback on failure
        const working = new Map();
        for (const [cName, cMap] of store.entries()) {
          const copy = new Map();
          for (const [id, doc] of cMap.entries()) {
            copy.set(id, structuredClone(doc));
          }
          working.set(cName, copy);
        }

        const getCol = (name) => {
          if (!working.has(name)) working.set(name, new Map());
          return working.get(name);
        };

        const tx = {
          async get(refOrQuery) {
            if (refOrQuery._isQuery) {
              const col = getCol(refOrQuery._collection);
              const matched = [];
              for (const [id, data] of col.entries()) {
                const ok = refOrQuery._filters.every((f) => {
                  if (f.op !== "==") throw new Error(`Unsupported op: ${f.op}`);
                  return data[f.field] === f.value;
                });
                if (ok) {
                  matched.push({
                    id,
                    ref: makeDocRef(refOrQuery._collection, id),
                    data: () => structuredClone(data),
                  });
                }
                if (refOrQuery._limit && matched.length >= refOrQuery._limit) break;
              }
              return {
                empty: matched.length === 0,
                docs: matched,
              };
            }
            const col = getCol(refOrQuery._collection);
            const data = col.get(refOrQuery._id);
            return {
              id: refOrQuery._id,
              exists: data !== undefined,
              ref: refOrQuery,
              data: () => (data !== undefined ? structuredClone(data) : undefined),
            };
          },
          set(docRef, data) {
            const col = getCol(docRef._collection);
            col.set(docRef._id, structuredClone(data));
          },
          update(docRef, updates) {
            const col = getCol(docRef._collection);
            const existing = col.get(docRef._id);
            if (!existing) {
              throw new Error(`Document not found for update: ${docRef.path}`);
            }
            col.set(docRef._id, { ...existing, ...structuredClone(updates) });
          },
        };

        const result = await fn(tx);
        // Commit working copy
        store.clear();
        for (const [cName, cMap] of working.entries()) {
          store.set(cName, cMap);
        }
        return result;
      };

      const run = txQueue.then(execute, execute);
      txQueue = run.catch(() => {});
      return run;
    },
  };

  return { db, FieldValue };
}

function makeSampleOrder(overrides = {}) {
  return {
    orderRef: "JYW-2026-8801",
    buyerId: "buyer_001",
    buyerName: "Amina Bello",
    buyerShopName: "Bello Mart",
    buyerPhone: "+2348012345678",
    deliveryAddress: "14 Balogun Street",
    deliveryLga: "Lagos Island",
    deliveryState: "Lagos",
    goodsSubtotalNaira: 100000,
    deliveryFeeNaira: 5000,
    platformChargesNaira: 0,
    totalAmountNaira: 105000,
    paymentMethod: "PAYSTACK",
    paymentStatus: "PENDING",
    orderStatus: "PENDING_PAYMENT",
    paymentReference: "PAY-REF-8801",
    itemsSummary: [
      { productId: "prod_rice", productName: "50kg Rice", storeName: "Kano Agro", quantity: 2, totalNaira: 100000 },
    ],
    ...overrides,
  };
}

test("integer kobo conversion avoids floating-point rounding bugs", () => {
  assert.equal(nairaToKobo(19.99), 1999);
  assert.equal(nairaToKobo(105000), 10500000);
  assert.equal(koboToNaira(1999), 19.99);
  assert.throws(() => nairaToKobo(0), PaymentSecurityError);
  assert.throws(() => nairaToKobo(-500), PaymentSecurityError);
  assert.throws(() => nairaToKobo(" "), PaymentSecurityError);
});

test("rejects client payment amount manipulation and computes authoritative kobo from Firestore", () => {
  const order = makeSampleOrder();
  assert.throws(
    () =>
      validateInitializePaymentRequest({
        order,
        orderId: "ord_1",
        reference: "PAY-REF-8801",
        clientAmountNaira: 100, // tampered client amount
        callerUid: "buyer_001",
        gateway: "PAYSTACK",
      }),
    (err) => err instanceof PaymentSecurityError && err.code === "AMOUNT_MANIPULATION_DETECTED"
  );

  const valid = validateInitializePaymentRequest({
    order,
    orderId: "ord_1",
    reference: "PAY-REF-8801",
    clientAmountNaira: undefined,
    callerUid: "buyer_001",
    gateway: "PAYSTACK",
  });
  assert.equal(valid.authoritativeKobo, 10500000);
  assert.equal(valid.authoritativeNaira, 105000);
});

test("locks initializedAmountKobo and rejects post-initialization total tampering", async () => {
  const { db, FieldValue } = createInMemoryFirestore({
    orders: {
      ord_lock: makeSampleOrder(),
    },
  });

  await lockOrderInitializedAmount(db, FieldValue, "ord_lock", 10500000);
  const lockedOrder = db._dump("orders").get("ord_lock");
  assert.equal(lockedOrder.initializedAmountKobo, 10500000);

  // Tamper totalAmountNaira after lock
  lockedOrder.totalAmountNaira = 50000;
  lockedOrder.goodsSubtotalNaira = 45000;
  assert.throws(
    () => validateOrderIntegrity(lockedOrder),
    (err) => err instanceof PaymentSecurityError && err.code === "AMOUNT_LOCKED_MISMATCH"
  );

  // Reject lock attempt at different amount
  await assert.rejects(
    () => lockOrderInitializedAmount(db, FieldValue, "ord_lock", 5000000),
    (err) => err instanceof PaymentSecurityError && err.code === "AMOUNT_LOCKED_MISMATCH"
  );
});

test("rejects Paystack and Flutterwave verification on wrong currency, wrong reference, or mismatched amount", () => {
  const order = makeSampleOrder();

  assert.throws(
    () =>
      verifyPaystackResponse({
        orderId: "ord_1",
        reference: "PAY-REF-8801",
        order,
        verifyData: {
          status: true,
          data: { status: "success", reference: "PAY-REF-8801", currency: "USD", amount: 10500000 },
        },
      }),
    (err) => err instanceof PaymentSecurityError && err.code === "INVALID_CURRENCY"
  );

  assert.throws(
    () =>
      verifyPaystackResponse({
        orderId: "ord_1",
        reference: "PAY-REF-8801",
        order,
        verifyData: {
          status: true,
          data: { status: "success", reference: "PAY-REF-OTHER", currency: "NGN", amount: 10500000 },
        },
      }),
    (err) => err instanceof PaymentSecurityError && err.code === "REFERENCE_MISMATCH"
  );

  assert.throws(
    () =>
      verifyPaystackResponse({
        orderId: "ord_1",
        reference: "PAY-REF-8801",
        order,
        verifyData: {
          status: true,
          data: { status: "success", reference: "PAY-REF-8801", currency: "NGN", amount: 500000 },
        },
      }),
    (err) => err instanceof PaymentSecurityError && err.code === "AMOUNT_MISMATCH"
  );

  assert.throws(
    () =>
      verifyFlutterwaveResponse({
        orderId: "ord_1",
        reference: "PAY-REF-8801",
        order,
        verifyData: {
          status: "success",
          data: { status: "successful", tx_ref: "PAY-REF-8801", currency: "GHS", amount: 105000 },
        },
      }),
    (err) => err instanceof PaymentSecurityError && err.code === "INVALID_CURRENCY"
  );

  assert.throws(
    () =>
      verifyFlutterwaveResponse({
        orderId: "ord_1",
        reference: "PAY-REF-8801",
        order,
        verifyData: {
          status: "success",
          data: { status: "pending", tx_ref: "PAY-REF-8801", currency: "NGN", amount: 105000 },
        },
      }),
    (err) => err instanceof PaymentSecurityError && err.code === "PAYMENT_NOT_SUCCESSFUL"
  );

  assert.equal(
    verifyFlutterwaveResponse({
      orderId: "ord_1",
      reference: "PAY-REF-8801",
      order,
      verifyData: {
        status: "success",
        data: { status: "successful", tx_ref: "PAY-REF-8801", currency: "NGN", amount: 105000, meta: { orderId: "ord_1" } },
      },
    }),
    10500000
  );
});

test("verifies Paystack HMAC-SHA512 webhook signature with timingSafeEqual and rejects tampering", () => {
  const secret = "sk_test_paystack_secret_key_example";
  const rawBody = Buffer.from(JSON.stringify({ event: "charge.success", data: { reference: "PAY-REF-8801", amount: 10500000 } }));
  const validSig = crypto.createHmac("sha512", secret).update(rawBody).digest("hex");

  assert.equal(verifyPaystackWebhookSignature({ rawBody, signature: validSig, secret }), true);
  assert.equal(verifyPaystackWebhookSignature({ rawBody, signature: validSig.slice(0, -1) + (validSig.endsWith("0") ? "1" : "0"), secret }), false);
  assert.equal(verifyPaystackWebhookSignature({ rawBody: Buffer.from('{"tampered":true}'), signature: validSig, secret }), false);
  assert.equal(verifyPaystackWebhookSignature({ rawBody, signature: "", secret }), false);
});

test("verifies Flutterwave webhook header using timingSafeEqual and rejects invalid headers", () => {
  const secretHash = "jy_flw_webhook_secret_hash_2026";
  assert.equal(verifyFlutterwaveWebhookHeader({ verifHash: secretHash, expectedSecretHash: secretHash }), true);
  assert.equal(verifyFlutterwaveWebhookHeader({ verifHash: "wrong_hash", expectedSecretHash: secretHash }), false);
  assert.equal(verifyFlutterwaveWebhookHeader({ verifHash: undefined, expectedSecretHash: secretHash }), false);
});

test("prevents duplicate receipts/commissions on duplicate webhooks and simultaneous verification calls", async () => {
  const { db, FieldValue } = createInMemoryFirestore({
    orders: {
      ord_sim: makeSampleOrder(),
    },
    payments: {
      pay_1: { transactionRef: "PAY-REF-8801", status: "PENDING" },
    },
    seller_orders: {
      sord_1: {
        parentOrderId: "ord_sim",
        sellerId: "seller_01",
        storeName: "Kano Agro",
        storeAddress: "Sabon Gari, Kano",
        deliveryAddress: "14 Balogun Street",
        goodsSubtotalNaira: 100000,
        commissionRatePercent: 2,
        commissionAmountNaira: 2000,
        sellerNetSettlementNaira: 98000,
        paymentStatus: "PENDING",
        fulfillmentStatus: "PENDING_PAYMENT",
        items: [{ productId: "prod_rice", productName: "50kg Rice", quantity: 3, unitPriceNaira: 33333.33 }],
      },
    },
    products: {
      prod_rice: { name: "50kg Rice", stockQuantity: 10 },
    },
  });

  // Simulate simultaneous verify endpoint + Paystack webhook + duplicate replay
  const [resVerify, resWebhook, resReplay] = await Promise.all([
    finalizePaidOrderTransactional({
      db,
      FieldValue,
      orderId: "ord_sim",
      reference: "PAY-REF-8801",
      gateway: "PAYSTACK",
      verifiedAmountKobo: 10500000,
    }),
    finalizePaidOrderTransactional({
      db,
      FieldValue,
      orderId: "ord_sim",
      reference: "PAY-REF-8801",
      gateway: "PAYSTACK",
      verifiedAmountKobo: 10500000,
      webhookEventId: "paystack_PAY-REF-8801",
    }),
    finalizePaidOrderTransactional({
      db,
      FieldValue,
      orderId: "ord_sim",
      reference: "PAY-REF-8801",
      gateway: "PAYSTACK",
      verifiedAmountKobo: 10500000,
      webhookEventId: "paystack_PAY-REF-8801",
    }),
  ]);

  assert.equal(resVerify.alreadyPaid, false);
  assert.equal(resWebhook.alreadyPaid, true);
  assert.equal(resReplay.alreadyPaid, true);

  // Stock decremented strictly once: 10 - 3 = 7
  assert.equal(db._dump("products").get("prod_rice").stockQuantity, 7);
  // Deterministic docs mean exactly 1 commission, 1 settlement, 2 receipts (buyer + seller)
  assert.equal(db._dump("commissions").size, 1);
  assert.equal(db._dump("settlements").size, 1);
  assert.equal(db._dump("receipts").size, 2);
  assert.equal(db._dump("orders").get("ord_sim").paymentStatus, "PAID");
  assert.equal(db._dump("orders").get("ord_sim").orderStatus, "CONFIRMED");
});

test("aborts payment finalization cleanly when product stock is insufficient to prevent negative stock", async () => {
  const { db, FieldValue } = createInMemoryFirestore({
    orders: {
      ord_low_stock: makeSampleOrder({ paymentReference: "PAY-LOW-1" }),
    },
    seller_orders: {
      sord_low: {
        parentOrderId: "ord_low_stock",
        sellerId: "seller_01",
        storeName: "Kano Agro",
        storeAddress: "Sabon Gari",
        deliveryAddress: "Lagos",
        goodsSubtotalNaira: 100000,
        commissionRatePercent: 2,
        commissionAmountNaira: 2000,
        sellerNetSettlementNaira: 98000,
        items: [{ productId: "prod_low", productName: "Vegetable Oil", quantity: 5, unitPriceNaira: 20000 }],
      },
    },
    products: {
      prod_low: { name: "Vegetable Oil", stockQuantity: 2 },
    },
  });

  await assert.rejects(
    () =>
      finalizePaidOrderTransactional({
        db,
        FieldValue,
        orderId: "ord_low_stock",
        reference: "PAY-LOW-1",
        gateway: "PAYSTACK",
        verifiedAmountKobo: 10500000,
      }),
    (err) => err instanceof PaymentSecurityError && err.code === "INSUFFICIENT_STOCK"
  );

  // Transaction rolled back: stock stays 2, order stays PENDING, no receipts/commissions created
  assert.equal(db._dump("products").get("prod_low").stockQuantity, 2);
  assert.equal(db._dump("orders").get("ord_low_stock").paymentStatus, "PENDING");
  assert.equal(db._dump("receipts").size, 0);
  assert.equal(db._dump("commissions").size, 0);
});

test("normalizes blank or short phone numbers for receipt creation", () => {
  assert.equal(guardPhoneForReceipt(""), "N/A");
  assert.equal(guardPhoneForReceipt("  "), "N/A");
  assert.equal(guardPhoneForReceipt("08"), "N/A");
  assert.equal(guardPhoneForReceipt("  +2348012345678  "), "+2348012345678");
});
