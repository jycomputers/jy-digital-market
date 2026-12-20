/**
 * JY DIGITAL MARKET — Firebase Cloud Functions v2
 * Handles:
 *  1. initializePayment (HTTPS) — authoritative server-side order total & kobo lock; Paystack/Flutterwave checkout URL
 *  2. verifyPayment (HTTPS) — gateway verification (amount, NGN currency, reference, status) + atomic stock/ledger transaction
 *  3. paystackWebhook (HTTPS) — rawBody HMAC SHA-512 + timingSafeEqual + replay protection
 *  4. flutterwaveWebhook (HTTPS) — verif-hash verification + direct Flutterwave verify check + replay protection
 *  5. onOrderConfirmedNotify (Firestore trigger) — sends role-scoped FCM alerts to Buyer, Sellers, and Admin
 *  6. onDeliveryUpdatedNotify (Firestore trigger) — sends role-scoped FCM alerts to Driver, Buyer, and Seller
 *  7. assignAdminClaim (HTTPS) — verifies jycomputers2019@gmail.com and writes /admins/{uid}
 */

const { onRequest } = require("firebase-functions/v2/https");
const { onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
const {
  PaymentSecurityError,
  nairaToKobo,
  verifyPaystackResponse,
  verifyFlutterwaveResponse,
  verifyPaystackWebhookSignature,
  verifyFlutterwaveWebhookHeader,
  validateInitializePaymentRequest,
  lockOrderInitializedAmount,
  finalizePaidOrderTransactional,
  normalizeGateway,
} = require("./paymentLogic");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-jywholes-15334bd5-3fec-4a0c-a198-dbc86bfbe9ac";
const AUTHORIZED_ADMIN_EMAIL = "jycomputers2019@gmail.com";

const PAYSTACK_SECRET_KEY = defineSecret("PAYSTACK_SECRET_KEY");
const FLUTTERWAVE_SECRET_KEY = defineSecret("FLUTTERWAVE_SECRET_KEY");
const FLUTTERWAVE_WEBHOOK_HASH = defineSecret("FLUTTERWAVE_WEBHOOK_HASH");

function getDb() {
  return admin.firestore(DATABASE_ID);
}

async function verifyBearerToken(req) {
  const authHeader = req.headers.authorization || "";
  if (!authHeader.startsWith("Bearer ")) {
    throw new PaymentSecurityError(401, "UNAUTHORIZED", "Missing Authorization Bearer token");
  }
  const idToken = authHeader.slice(7);
  return admin.auth().verifyIdToken(idToken);
}

function sendError(res, err, defaultStatus = 500) {
  if (err instanceof PaymentSecurityError) {
    return res.status(err.statusCode).json({ error: err.message, code: err.code });
  }
  return res.status(defaultStatus).json({ error: err.message || "Internal error" });
}

async function sendRolePush(db, recipientUid, targetRole, title, body, type, referenceId) {
  if (!recipientUid) return;
  try {
    const userDoc = await db.collection("users").doc(recipientUid).get();
    if (!userDoc.exists) return;
    const user = userDoc.data();
    const fcmToken = user?.fcmToken;
    if (!fcmToken || typeof fcmToken !== "string") return;
    if (user.role !== targetRole && !(targetRole === "ADMIN" && user.email === AUTHORIZED_ADMIN_EMAIL)) {
      return;
    }
    await admin.messaging().send({
      token: fcmToken,
      notification: { title, body },
      data: {
        recipientId: String(recipientUid),
        targetRole: String(targetRole),
        type: String(type),
        referenceId: String(referenceId || ""),
        title: String(title),
        body: String(body),
      },
      android: {
        priority: "high",
        notification: {
          channelId: "jy_marketplace_updates",
        },
      },
    });
  } catch (err) {
    console.warn(`FCM dispatch skipped for ${targetRole}:${recipientUid}:`, err.message);
  }
}

exports.initializePayment = onRequest(
  { secrets: [PAYSTACK_SECRET_KEY, FLUTTERWAVE_SECRET_KEY], cors: true },
  async (req, res) => {
    try {
      if (req.method !== "POST") {
        return res.status(405).json({ error: "Method Not Allowed" });
      }
      const decoded = await verifyBearerToken(req);
      const { orderId, reference, amountNaira, email, gateway = "PAYSTACK", callbackUrl } = req.body || {};
      if (!orderId || !reference) {
        return res.status(400).json({ error: "Missing orderId or payment reference" });
      }

      const db = getDb();
      const orderSnap = await db.collection("orders").doc(orderId).get();
      const order = orderSnap.exists ? orderSnap.data() : null;

      // Never trust client amountNaira: authoritative total is validated strictly from Firestore
      const { authoritativeKobo, authoritativeNaira, gateway: normalizedGateway } = validateInitializePaymentRequest({
        order,
        orderId,
        reference,
        clientAmountNaira: amountNaira,
        callerUid: decoded.uid,
        gateway,
      });

      // Lock expected integer kobo amount on the order document before contacting gateway
      await lockOrderInitializedAmount(db, admin.firestore.FieldValue, orderId, authoritativeKobo);

      if (normalizedGateway === "FLUTTERWAVE") {
        const flwSecret = FLUTTERWAVE_SECRET_KEY.value();
        if (!flwSecret) {
          return res.status(500).json({ error: "FLUTTERWAVE_SECRET_KEY secret is not configured." });
        }
        const flwRes = await fetch("https://api.flutterwave.com/v3/payments", {
          method: "POST",
          headers: {
            Authorization: `Bearer ${flwSecret}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            tx_ref: reference,
            amount: authoritativeNaira,
            currency: "NGN",
            redirect_url: callbackUrl || `jywholesale://payment-callback?reference=${encodeURIComponent(reference)}`,
            customer: { email: decoded.email || email },
            meta: { orderId },
          }),
        });
        const flwData = await flwRes.json();
        if (!flwRes.ok || flwData.status !== "success") {
          return res.status(400).json({ error: flwData.message || "Flutterwave initialization failed" });
        }
        return res.json({
          authorizationUrl: flwData.data.link,
          reference,
          gateway: normalizedGateway,
          amountKobo: authoritativeKobo,
        });
      }

      const paystackSecret = PAYSTACK_SECRET_KEY.value();
      if (!paystackSecret) {
        return res.status(500).json({ error: "PAYSTACK_SECRET_KEY secret is not configured." });
      }
      const pskRes = await fetch("https://api.paystack.co/transaction/initialize", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${paystackSecret}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          email: decoded.email || email,
          amount: authoritativeKobo, // Exact integer kobo from Firestore
          currency: "NGN",
          reference,
          callback_url: callbackUrl || `jywholesale://payment-callback?reference=${encodeURIComponent(reference)}`,
          metadata: { orderId, expectedKobo: authoritativeKobo },
        }),
      });
      const pskData = await pskRes.json();
      if (!pskRes.ok || !pskData.status) {
        return res.status(400).json({ error: pskData.message || "Paystack initialization failed" });
      }
      return res.json({
        authorizationUrl: pskData.data.authorization_url,
        reference,
        gateway: normalizedGateway,
        amountKobo: authoritativeKobo,
      });
    } catch (err) {
      return sendError(res, err, 401);
    }
  }
);

exports.verifyPayment = onRequest(
  { secrets: [PAYSTACK_SECRET_KEY, FLUTTERWAVE_SECRET_KEY], cors: true },
  async (req, res) => {
    try {
      if (req.method !== "POST") {
        return res.status(405).json({ error: "Method Not Allowed" });
      }
      const decoded = await verifyBearerToken(req);
      const { orderId, reference, gateway = "PAYSTACK" } = req.body || {};
      if (!orderId || !reference) {
        return res.status(400).json({ error: "Missing orderId or reference" });
      }
      const normalizedGateway = normalizeGateway(gateway);

      const db = getDb();
      const orderSnap = await db.collection("orders").doc(orderId).get();
      if (!orderSnap.exists) {
        return res.status(404).json({ error: "Order not found" });
      }
      const order = orderSnap.data();
      const isCallerAdmin = decoded.email === AUTHORIZED_ADMIN_EMAIL && decoded.email_verified === true;
      if (order.buyerId !== decoded.uid && !isCallerAdmin) {
        return res.status(403).json({ error: "Order not owned by caller" });
      }
      if (order.paymentReference !== reference) {
        return res.status(400).json({ error: "Reference mismatch for order" });
      }
      if (order.paymentStatus === "PAID") {
        return res.json({ status: "VERIFIED_PAID", alreadyPaid: true });
      }

      if (normalizedGateway === "FLUTTERWAVE") {
        const flwSecret = FLUTTERWAVE_SECRET_KEY.value();
        if (!flwSecret) {
          return res.status(500).json({ error: "FLUTTERWAVE_SECRET_KEY secret is not configured." });
        }
        const verifyRes = await fetch(
          `https://api.flutterwave.com/v3/transactions/verify_by_reference?tx_ref=${encodeURIComponent(reference)}`,
          { headers: { Authorization: `Bearer ${flwSecret}` } }
        );
        const verifyData = await verifyRes.json();
        const verifiedKobo = verifyFlutterwaveResponse({ verifyData, order, orderId, reference });
        const result = await finalizePaidOrderTransactional({
          db,
          FieldValue: admin.firestore.FieldValue,
          orderId,
          reference,
          gateway: "FLUTTERWAVE",
          verifiedAmountKobo: verifiedKobo,
        });
        return res.json({ status: "VERIFIED_PAID", alreadyPaid: result.alreadyPaid });
      }

      const paystackSecret = PAYSTACK_SECRET_KEY.value();
      if (!paystackSecret) {
        return res.status(500).json({ error: "PAYSTACK_SECRET_KEY secret is not configured." });
      }
      const verifyRes = await fetch(
        `https://api.paystack.co/transaction/verify/${encodeURIComponent(reference)}`,
        { headers: { Authorization: `Bearer ${paystackSecret}` } }
      );
      const verifyData = await verifyRes.json();
      const verifiedKobo = verifyPaystackResponse({ verifyData, order, orderId, reference });
      const result = await finalizePaidOrderTransactional({
        db,
        FieldValue: admin.firestore.FieldValue,
        orderId,
        reference,
        gateway: "PAYSTACK",
        verifiedAmountKobo: verifiedKobo,
      });
      return res.json({ status: "VERIFIED_PAID", alreadyPaid: result.alreadyPaid });
    } catch (err) {
      return sendError(res, err, 500);
    }
  }
);

exports.paystackWebhook = onRequest(
  { secrets: [PAYSTACK_SECRET_KEY] },
  async (req, res) => {
    try {
      if (req.method !== "POST") {
        return res.status(405).send("Method Not Allowed");
      }
      const secret = PAYSTACK_SECRET_KEY.value();
      const signature = req.headers["x-paystack-signature"];
      const isValidSig = verifyPaystackWebhookSignature({
        rawBody: req.rawBody,
        signature,
        secret,
      });
      if (!isValidSig) {
        return res.status(401).send("Invalid Paystack webhook signature");
      }

      const payload = req.body || {};
      if (payload.event !== "charge.success") {
        return res.status(200).send("Event ignored");
      }

      const data = payload.data || {};
      const reference = data.reference;
      const orderId = data.metadata?.orderId;
      if (!orderId || !reference) {
        return res.status(400).send("Missing orderId or reference in webhook payload");
      }

      const db = getDb();
      const orderSnap = await db.collection("orders").doc(orderId).get();
      if (!orderSnap.exists) {
        return res.status(404).send("Order not found");
      }

      const verifiedKobo = verifyPaystackResponse({
        verifyData: { status: true, data },
        order: orderSnap.data(),
        orderId,
        reference,
      });

      const webhookEventId = `paystack_${reference}_${data.id || "charge_success"}`;
      await finalizePaidOrderTransactional({
        db,
        FieldValue: admin.firestore.FieldValue,
        orderId,
        reference,
        gateway: "PAYSTACK",
        verifiedAmountKobo: verifiedKobo,
        webhookEventId,
      });

      return res.status(200).send("OK");
    } catch (err) {
      if (err instanceof PaymentSecurityError) {
        return res.status(err.statusCode).send(err.message);
      }
      return res.status(500).send("Webhook processing error");
    }
  }
);

exports.flutterwaveWebhook = onRequest(
  { secrets: [FLUTTERWAVE_SECRET_KEY, FLUTTERWAVE_WEBHOOK_HASH] },
  async (req, res) => {
    try {
      if (req.method !== "POST") {
        return res.status(405).send("Method Not Allowed");
      }
      const expectedHash = FLUTTERWAVE_WEBHOOK_HASH.value();
      const verifHash = req.headers["verif-hash"];
      if (!verifyFlutterwaveWebhookHeader({ verifHash, expectedSecretHash: expectedHash })) {
        return res.status(401).send("Invalid Flutterwave webhook signature");
      }

      const payload = req.body || {};
      const event = payload.event;
      const data = payload.data || {};
      if (event !== "charge.completed" || data.status !== "successful") {
        return res.status(200).send("Event ignored");
      }

      const reference = data.tx_ref;
      const txId = data.id;
      if (!reference || !txId) {
        return res.status(400).send("Missing tx_ref or transaction id");
      }

      const db = getDb();
      let orderId = data.meta?.orderId || payload.meta_data?.orderId;
      let orderSnap;
      if (orderId) {
        orderSnap = await db.collection("orders").doc(orderId).get();
      } else {
        const q = await db.collection("orders").where("paymentReference", "==", reference).limit(1).get();
        if (!q.empty) {
          orderSnap = q.docs[0];
          orderId = orderSnap.id;
        }
      }

      if (!orderSnap || !orderSnap.exists) {
        return res.status(404).send("Order not found for transaction reference");
      }

      // Per Flutterwave best practices, always verify transaction directly with Flutterwave server API
      const flwSecret = FLUTTERWAVE_SECRET_KEY.value();
      if (!flwSecret) {
        return res.status(500).send("FLUTTERWAVE_SECRET_KEY not configured");
      }
      const verifyRes = await fetch(
        `https://api.flutterwave.com/v3/transactions/${encodeURIComponent(txId)}/verify`,
        { headers: { Authorization: `Bearer ${flwSecret}` } }
      );
      const verifyData = await verifyRes.json();

      const verifiedKobo = verifyFlutterwaveResponse({
        verifyData,
        order: orderSnap.data(),
        orderId,
        reference,
      });

      const webhookEventId = `flw_${reference}_${txId}`;
      await finalizePaidOrderTransactional({
        db,
        FieldValue: admin.firestore.FieldValue,
        orderId,
        reference,
        gateway: "FLUTTERWAVE",
        verifiedAmountKobo: verifiedKobo,
        webhookEventId,
      });

      return res.status(200).send("OK");
    } catch (err) {
      if (err instanceof PaymentSecurityError) {
        return res.status(err.statusCode).send(err.message);
      }
      return res.status(500).send("Webhook processing error");
    }
  }
);

exports.assignAdminClaim = onRequest({ cors: true }, async (req, res) => {
  try {
    const decoded = await verifyBearerToken(req);
    if (decoded.email !== AUTHORIZED_ADMIN_EMAIL || !decoded.email_verified) {
      return res.status(403).json({ error: "Only jycomputers2019@gmail.com may claim admin privileges." });
    }
    await admin.auth().setCustomUserClaims(decoded.uid, { role: "ADMIN" });
    await getDb().collection("admins").doc(decoded.uid).set({
      email: decoded.email,
      grantedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    return res.json({ status: "ADMIN_GRANTED" });
  } catch (err) {
    return sendError(res, err, 401);
  }
});

exports.onOrderConfirmedNotify = onDocumentUpdated(
  { document: "orders/{orderId}", database: DATABASE_ID },
  async (event) => {
    const before = event.data.before.data();
    const after = event.data.after.data();
    if (before.paymentStatus !== "PAID" && after.paymentStatus === "PAID") {
      const db = getDb();
      const orderId = event.params.orderId;

      await sendRolePush(
        db,
        after.buyerId,
        "BUYER",
        `Payment Confirmed: ${after.orderRef}`,
        "Your wholesale order payment is confirmed and sent to sellers for preparation.",
        "ORDER_PAID",
        orderId
      );

      for (const sellerId of after.sellerIds || []) {
        await sendRolePush(
          db,
          sellerId,
          "SELLER",
          `New Paid Order: ${after.orderRef}`,
          `${after.buyerShopName || "Retail Buyer"} completed payment. Open Orders to accept and prepare goods.`,
          "NEW_PAID_ORDER",
          orderId
        );
      }

      const adminSnap = await db
        .collection("users")
        .where("email", "==", AUTHORIZED_ADMIN_EMAIL)
        .where("role", "==", "ADMIN")
        .limit(1)
        .get();
      if (!adminSnap.empty) {
        await sendRolePush(
          db,
          adminSnap.docs[0].id,
          "ADMIN",
          `Paid Order Ready for Dispatch: ${after.orderRef}`,
          `Verified payment of ₦${after.totalAmountNaira} received (${(after.sellerIds || []).length} seller(s)).`,
          "ADMIN_ORDER_PAID",
          orderId
        );
      }
    }
  }
);

exports.onDeliveryUpdatedNotify = onDocumentUpdated(
  { document: "deliveries/{deliveryId}", database: DATABASE_ID },
  async (event) => {
    const before = event.data.before.data();
    const after = event.data.after.data();
    if (before.status === after.status) return;

    const db = getDb();
    const deliveryId = event.params.deliveryId;

    if (after.status === "ASSIGNED" && after.driverId) {
      await sendRolePush(
        db,
        after.driverId,
        "DRIVER",
        `New Delivery Assigned: ${after.deliveryRef}`,
        `Pickup from ${after.storeName} and deliver to ${after.buyerName}.`,
        "DELIVERY_ASSIGNED",
        deliveryId
      );
    }

    if (after.status === "IN_TRANSIT" || after.status === "DELIVERED") {
      await sendRolePush(
        db,
        after.buyerId,
        "BUYER",
        `Delivery ${after.status === "DELIVERED" ? "Completed" : "In Transit"}: ${after.orderRef}`,
        `${after.storeName} consignment (${after.deliveryRef}) is now ${after.status.replace("_", " ").toLowerCase()}.`,
        "DELIVERY_STATUS",
        deliveryId
      );
      await sendRolePush(
        db,
        after.sellerId,
        "SELLER",
        `Consignment ${after.status === "DELIVERED" ? "Delivered" : "In Transit"}: ${after.orderRef}`,
        `Driver ${after.driverName || "assigned"} marked ${after.deliveryRef} as ${after.status}.`,
        "DELIVERY_STATUS",
        deliveryId
      );
    }
  }
);
