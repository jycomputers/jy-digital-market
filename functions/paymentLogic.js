const crypto = require("crypto");

class PaymentSecurityError extends Error {
  constructor(statusCode, code, message) {
    super(message);
    this.name = "PaymentSecurityError";
    this.statusCode = statusCode;
    this.code = code;
  }
}

function nairaToKobo(amountNaira) {
  if (typeof amountNaira === "string" && amountNaira.trim() === "") {
    throw new PaymentSecurityError(400, "INVALID_AMOUNT", "Amount cannot be blank.");
  }
  const num = typeof amountNaira === "number" ? amountNaira : Number(amountNaira);
  if (!Number.isFinite(num) || num <= 0) {
    throw new PaymentSecurityError(400, "INVALID_AMOUNT", "Amount must be a positive number.");
  }
  const kobo = Math.round(Number(num.toFixed(2)) * 100);
  if (!Number.isSafeInteger(kobo) || kobo <= 0) {
    throw new PaymentSecurityError(400, "INVALID_AMOUNT", "Amount overflow or invalid precision.");
  }
  return kobo;
}

function koboToNaira(kobo) {
  if (!Number.isSafeInteger(kobo) || kobo <= 0) {
    throw new PaymentSecurityError(400, "INVALID_KOBO", "Kobo value must be a positive safe integer.");
  }
  return kobo / 100;
}

function isValidReferenceFormat(reference) {
  return typeof reference === "string" && /^[A-Za-z0-9_-]{4,120}$/.test(reference);
}

function normalizeGateway(gateway) {
  const normalized = String(gateway || "PAYSTACK").trim().toUpperCase();
  if (normalized !== "PAYSTACK" && normalized !== "FLUTTERWAVE") {
    throw new PaymentSecurityError(400, "UNSUPPORTED_GATEWAY", `Unsupported payment gateway: ${gateway}`);
  }
  return normalized;
}

function validateOrderIntegrity(order) {
  if (!order) {
    throw new PaymentSecurityError(404, "ORDER_NOT_FOUND", "Order not found.");
  }
  const totalKobo = nairaToKobo(order.totalAmountNaira);
  const goodsKobo = nairaToKobo(order.goodsSubtotalNaira);
  const deliveryKobo = order.deliveryFeeNaira === 0 ? 0 : nairaToKobo(order.deliveryFeeNaira || 0);
  const platformKobo = !order.platformChargesNaira ? 0 : nairaToKobo(order.platformChargesNaira);

  if (goodsKobo + deliveryKobo + platformKobo !== totalKobo) {
    throw new PaymentSecurityError(
      400,
      "ORDER_TOTAL_MISMATCH",
      "Authoritative order line totals do not match order totalAmountNaira."
    );
  }
  if (
    order.initializedAmountKobo !== undefined &&
    order.initializedAmountKobo !== null &&
    Number(order.initializedAmountKobo) !== totalKobo
  ) {
    throw new PaymentSecurityError(
      409,
      "AMOUNT_LOCKED_MISMATCH",
      "Order payment amount cannot be modified after payment initialization."
    );
  }
  return totalKobo;
}

function validateInitializePaymentRequest({ order, orderId, reference, clientAmountNaira, callerUid, gateway }) {
  if (!order) {
    throw new PaymentSecurityError(404, "ORDER_NOT_FOUND", `Order not found: ${orderId}`);
  }
  if (order.buyerId !== callerUid) {
    throw new PaymentSecurityError(403, "FORBIDDEN_ORDER", "Order is not owned by authenticated buyer.");
  }
  if (order.orderStatus === "CANCELLED") {
    throw new PaymentSecurityError(409, "ORDER_CANCELLED", "Cannot initialize payment for a cancelled order.");
  }
  if (order.paymentStatus === "PAID") {
    throw new PaymentSecurityError(409, "ALREADY_PAID", "Order has already been paid.");
  }
  if (order.paymentStatus !== "PENDING") {
    throw new PaymentSecurityError(409, "INVALID_PAYMENT_STATUS", `Order payment status is ${order.paymentStatus}.`);
  }
  if (!isValidReferenceFormat(reference) || reference !== order.paymentReference) {
    throw new PaymentSecurityError(400, "INVALID_REFERENCE", "Payment reference does not match stored order reference.");
  }

  const normalizedGateway = normalizeGateway(gateway);
  const authoritativeKobo = validateOrderIntegrity(order);

  if (clientAmountNaira !== undefined && clientAmountNaira !== null) {
    const clientKobo = nairaToKobo(clientAmountNaira);
    if (clientKobo !== authoritativeKobo) {
      throw new PaymentSecurityError(
        400,
        "AMOUNT_MANIPULATION_DETECTED",
        "Client-supplied payment amount does not match authoritative order total."
      );
    }
  }

  return {
    authoritativeKobo,
    authoritativeNaira: koboToNaira(authoritativeKobo),
    gateway: normalizedGateway,
  };
}

function verifyPaystackResponse({ verifyData, order, orderId, reference }) {
  if (!order) {
    throw new PaymentSecurityError(404, "ORDER_NOT_FOUND", "Order not found.");
  }
  if (!isValidReferenceFormat(reference) || reference !== order.paymentReference) {
    throw new PaymentSecurityError(400, "REFERENCE_MISMATCH", "Transaction reference does not match order.");
  }
  if (!verifyData || verifyData.status !== true || !verifyData.data) {
    throw new PaymentSecurityError(402, "GATEWAY_VERIFY_FAILED", "Paystack verification unsuccessful.");
  }
  const data = verifyData.data;
  if (data.status !== "success") {
    throw new PaymentSecurityError(402, "PAYMENT_NOT_SUCCESSFUL", `Paystack transaction status is ${data.status}.`);
  }
  if (data.reference !== order.paymentReference) {
    throw new PaymentSecurityError(400, "REFERENCE_MISMATCH", "Paystack returned mismatched reference.");
  }
  if (String(data.currency || "").toUpperCase() !== "NGN") {
    throw new PaymentSecurityError(400, "INVALID_CURRENCY", `Invalid transaction currency: ${data.currency}.`);
  }
  const expectedKobo = validateOrderIntegrity(order);
  const paidKobo = Number(data.amount);
  if (!Number.isSafeInteger(paidKobo) || paidKobo !== expectedKobo) {
    throw new PaymentSecurityError(
      400,
      "AMOUNT_MISMATCH",
      `Verified Paystack amount (${paidKobo} kobo) does not match order total (${expectedKobo} kobo).`
    );
  }
  if (data.metadata?.orderId && data.metadata.orderId !== orderId) {
    throw new PaymentSecurityError(400, "ORDER_METADATA_MISMATCH", "Transaction metadata orderId mismatch.");
  }
  return expectedKobo;
}

function verifyFlutterwaveResponse({ verifyData, order, orderId, reference }) {
  if (!order) {
    throw new PaymentSecurityError(404, "ORDER_NOT_FOUND", "Order not found.");
  }
  if (!isValidReferenceFormat(reference) || reference !== order.paymentReference) {
    throw new PaymentSecurityError(400, "REFERENCE_MISMATCH", "Transaction reference does not match order.");
  }
  if (!verifyData || verifyData.status !== "success" || !verifyData.data) {
    throw new PaymentSecurityError(402, "GATEWAY_VERIFY_FAILED", "Flutterwave verification unsuccessful.");
  }
  const data = verifyData.data;
  if (data.status !== "successful") {
    throw new PaymentSecurityError(402, "PAYMENT_NOT_SUCCESSFUL", `Flutterwave transaction status is ${data.status}.`);
  }
  if (data.tx_ref !== order.paymentReference) {
    throw new PaymentSecurityError(400, "REFERENCE_MISMATCH", "Flutterwave returned mismatched tx_ref.");
  }
  if (String(data.currency || "").toUpperCase() !== "NGN") {
    throw new PaymentSecurityError(400, "INVALID_CURRENCY", `Invalid transaction currency: ${data.currency}.`);
  }
  const expectedKobo = validateOrderIntegrity(order);
  const paidKobo = nairaToKobo(data.amount);
  if (paidKobo !== expectedKobo) {
    throw new PaymentSecurityError(
      400,
      "AMOUNT_MISMATCH",
      `Verified Flutterwave amount (${paidKobo} kobo) does not match order total (${expectedKobo} kobo).`
    );
  }
  if (data.meta?.orderId && data.meta.orderId !== orderId) {
    throw new PaymentSecurityError(400, "ORDER_METADATA_MISMATCH", "Transaction meta orderId mismatch.");
  }
  return expectedKobo;
}

function timingSafeStringEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  const bufA = Buffer.from(a, "utf8");
  const bufB = Buffer.from(b, "utf8");
  if (bufA.length === 0 || bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

function verifyPaystackWebhookSignature({ rawBody, signature, secret }) {
  if (!secret || typeof secret !== "string") return false;
  if (!rawBody || (!Buffer.isBuffer(rawBody) && typeof rawBody !== "string")) return false;
  if (typeof signature !== "string" || !/^[0-9a-f]{128}$/i.test(signature.trim())) return false;

  const expectedHex = crypto.createHmac("sha512", secret).update(rawBody).digest("hex");
  return timingSafeStringEqual(expectedHex.toLowerCase(), signature.trim().toLowerCase());
}

function verifyFlutterwaveWebhookHeader({ verifHash, expectedSecretHash }) {
  if (!expectedSecretHash || typeof expectedSecretHash !== "string") return false;
  if (typeof verifHash !== "string" || verifHash.length === 0) return false;
  return timingSafeStringEqual(expectedSecretHash, verifHash);
}

function guardPhoneForReceipt(phone) {
  const cleaned = typeof phone === "string" ? phone.trim() : "";
  return cleaned.length >= 3 ? cleaned.slice(0, 30) : "N/A";
}

async function lockOrderInitializedAmount(db, FieldValue, orderId, authoritativeKobo) {
  const orderRef = db.collection("orders").doc(orderId);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(orderRef);
    if (!snap.exists) {
      throw new PaymentSecurityError(404, "ORDER_NOT_FOUND", `Order not found: ${orderId}`);
    }
    const data = snap.data();
    if (data.paymentStatus === "PAID") {
      throw new PaymentSecurityError(409, "ALREADY_PAID", "Order has already been paid.");
    }
    if (data.initializedAmountKobo !== undefined && data.initializedAmountKobo !== null) {
      if (Number(data.initializedAmountKobo) !== authoritativeKobo) {
        throw new PaymentSecurityError(
          409,
          "AMOUNT_LOCKED_MISMATCH",
          "Order amount was locked at a different total during prior initialization."
        );
      }
      return;
    }
    tx.update(orderRef, {
      initializedAmountKobo: authoritativeKobo,
      amountLockedAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
  });
}

async function finalizePaidOrderTransactional({
  db,
  FieldValue,
  orderId,
  reference,
  gateway,
  verifiedAmountKobo,
  webhookEventId = null,
}) {
  const orderDocRef = db.collection("orders").doc(orderId);

  return db.runTransaction(async (tx) => {
    let webhookDocRef = null;
    if (webhookEventId) {
      webhookDocRef = db.collection("webhook_events").doc(webhookEventId);
      const webhookSnap = await tx.get(webhookDocRef);
      if (webhookSnap.exists) {
        return { alreadyPaid: true, replayedWebhook: true };
      }
    }

    const orderSnap = await tx.get(orderDocRef);
    if (!orderSnap.exists) {
      throw new PaymentSecurityError(404, "ORDER_NOT_FOUND", `Order not found: ${orderId}`);
    }
    const order = orderSnap.data();

    if (order.paymentReference !== reference) {
      throw new PaymentSecurityError(400, "REFERENCE_MISMATCH", "Reference does not match stored order reference.");
    }

    const expectedKobo = validateOrderIntegrity(order);
    if (verifiedAmountKobo !== expectedKobo) {
      throw new PaymentSecurityError(
        400,
        "AMOUNT_MISMATCH",
        `Verified amount (${verifiedAmountKobo} kobo) does not match order total (${expectedKobo} kobo).`
      );
    }

    if (order.paymentStatus === "PAID") {
      if (webhookDocRef) {
        tx.set(webhookDocRef, {
          orderId,
          reference,
          gateway,
          outcome: "IDEMPOTENT_ALREADY_PAID",
          processedAt: FieldValue.serverTimestamp(),
        });
      }
      return { alreadyPaid: true, idempotent: true };
    }

    const payQuery = db.collection("payments").where("transactionRef", "==", reference).limit(1);
    const sellerOrdersQuery = db.collection("seller_orders").where("parentOrderId", "==", orderId);

    const [paySnap, sellerOrdersSnap] = await Promise.all([tx.get(payQuery), tx.get(sellerOrdersQuery)]);

    // Aggregate product quantities across all split seller orders
    const productQtyMap = new Map();
    for (const sDoc of sellerOrdersSnap.docs) {
      const sOrder = sDoc.data();
      for (const item of sOrder.items || []) {
        const pid = item.productId;
        const qty = Number(item.quantity || 0);
        if (pid && Number.isInteger(qty) && qty > 0) {
          productQtyMap.set(pid, (productQtyMap.get(pid) || 0) + qty);
        }
      }
    }

    // Perform ALL product reads before ANY writes
    const productUpdates = [];
    for (const [productId, qtyOrdered] of productQtyMap.entries()) {
      const productRef = db.collection("products").doc(productId);
      const productSnap = await tx.get(productRef);
      if (!productSnap.exists) {
        throw new PaymentSecurityError(409, "PRODUCT_NOT_FOUND", `Product ${productId} no longer exists.`);
      }
      const productData = productSnap.data();
      const currentStock = Number(productData.stockQuantity ?? 0);
      if (!Number.isFinite(currentStock) || currentStock < qtyOrdered) {
        throw new PaymentSecurityError(
          409,
          "INSUFFICIENT_STOCK",
          `Insufficient stock for ${productData.name || productId}: available ${currentStock}, requested ${qtyOrdered}.`
        );
      }
      productUpdates.push({
        ref: productRef,
        nextStock: currentStock - qtyOrdered,
      });
    }

    // ALL reads complete -> execute atomic writes
    const nowText = new Date().toLocaleString("en-NG", { dateStyle: "medium", timeStyle: "short" });

    tx.update(orderDocRef, {
      paymentStatus: "PAID",
      orderStatus: "CONFIRMED",
      verifiedAmountKobo,
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (!paySnap.empty) {
      tx.update(paySnap.docs[0].ref, {
        status: "VERIFIED_PAID",
        verifiedAmountKobo,
        gateway,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    for (const pu of productUpdates) {
      tx.update(pu.ref, {
        stockQuantity: pu.nextStock,
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    const buyerPhoneSafe = guardPhoneForReceipt(order.buyerPhone);

    for (const sDoc of sellerOrdersSnap.docs) {
      const sOrder = sDoc.data();
      tx.update(sDoc.ref, {
        paymentStatus: "PAID",
        fulfillmentStatus: "PENDING_ACCEPTANCE",
        updatedAt: FieldValue.serverTimestamp(),
      });

      // Deterministic document IDs guarantee no duplicate commission, settlement, or receipt records
      tx.set(db.collection("commissions").doc(`comm_${sDoc.id}`), {
        orderId,
        sellerOrderId: sDoc.id,
        sellerId: sOrder.sellerId,
        type: "GOODS_COMMISSION",
        grossAmountNaira: sOrder.goodsSubtotalNaira,
        ratePercent: sOrder.commissionRatePercent,
        commissionAmountNaira: sOrder.commissionAmountNaira,
        status: "RECORDED",
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.set(db.collection("settlements").doc(`stl_${sDoc.id}`), {
        recipientId: sOrder.sellerId,
        recipientType: "SELLER",
        recipientName: sOrder.storeName,
        orderRef: order.orderRef,
        grossAmountNaira: sOrder.goodsSubtotalNaira,
        deductionNaira: sOrder.commissionAmountNaira,
        netPayoutNaira: sOrder.sellerNetSettlementNaira,
        status: "PENDING",
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.set(db.collection("receipts").doc(`rcp_slr_${sDoc.id}`), {
        receiptNumber: `RCP-SLR-${order.orderRef}-${sDoc.id.slice(0, 6).toUpperCase()}`,
        receiptType: "SELLER_SALES",
        ownerId: sOrder.sellerId,
        orderId,
        orderRef: order.orderRef,
        partyName: order.buyerName,
        businessName: sOrder.storeName,
        phone: buyerPhoneSafe,
        transactionRef: reference,
        paymentMethod: gateway,
        paymentStatus: "PAID",
        goodsSubtotalNaira: sOrder.goodsSubtotalNaira,
        deliveryFeeNaira: 0,
        otherChargesNaira: 0,
        commissionNaira: sOrder.commissionAmountNaira,
        netAmountNaira: sOrder.sellerNetSettlementNaira,
        totalPaidNaira: sOrder.goodsSubtotalNaira,
        pickupAddress: sOrder.storeAddress,
        deliveryAddress: sOrder.deliveryAddress,
        lineItemsSummary: (sOrder.items || [])
          .map((it) => `${it.quantity}x ${it.productName} @ ₦${it.unitPriceNaira}`)
          .join("\n") || "Wholesale goods",
        issuedAtText: nowText,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.set(db.collection("notifications").doc(`notif_slr_${sDoc.id}`), {
        recipientId: sOrder.sellerId,
        targetRole: "SELLER",
        title: `New Paid Order: ${order.orderRef}`,
        body: `${order.buyerShopName} placed a verified paid wholesale order (₦${sOrder.goodsSubtotalNaira}).`,
        type: "NEW_PAID_ORDER",
        referenceId: sDoc.id,
        read: false,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    tx.set(db.collection("receipts").doc(`rcp_buy_${orderId}`), {
      receiptNumber: `RCP-BUY-${order.orderRef}`,
      receiptType: "BUYER_PURCHASE",
      ownerId: order.buyerId,
      orderId,
      orderRef: order.orderRef,
      partyName: order.buyerName,
      businessName: order.buyerShopName,
      phone: buyerPhoneSafe,
      transactionRef: reference,
      paymentMethod: gateway,
      paymentStatus: "PAID",
      goodsSubtotalNaira: order.goodsSubtotalNaira,
      deliveryFeeNaira: order.deliveryFeeNaira,
      otherChargesNaira: order.platformChargesNaira || 0,
      commissionNaira: 0,
      netAmountNaira: order.totalAmountNaira,
      totalPaidNaira: order.totalAmountNaira,
      pickupAddress: "JY DIGITAL MARKET",
      deliveryAddress: `${order.deliveryAddress}, ${order.deliveryLga}, ${order.deliveryState}`,
      lineItemsSummary: (order.itemsSummary || [])
        .map((it) => `${it.quantity}x ${it.productName} (${it.storeName}) = ₦${it.totalNaira}`)
        .join("\n") || "Wholesale order items",
      issuedAtText: nowText,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (webhookDocRef) {
      tx.set(webhookDocRef, {
        orderId,
        reference,
        gateway,
        outcome: "FINALIZED_PAID",
        verifiedAmountKobo,
        processedAt: FieldValue.serverTimestamp(),
      });
    }

    return { alreadyPaid: false };
  });
}

module.exports = {
  PaymentSecurityError,
  nairaToKobo,
  koboToNaira,
  isValidReferenceFormat,
  normalizeGateway,
  validateOrderIntegrity,
  validateInitializePaymentRequest,
  verifyPaystackResponse,
  verifyFlutterwaveResponse,
  verifyPaystackWebhookSignature,
  verifyFlutterwaveWebhookHeader,
  guardPhoneForReceipt,
  lockOrderInitializedAmount,
  finalizePaidOrderTransactional,
};
