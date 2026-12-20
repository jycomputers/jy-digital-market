# JY DIGITAL MARKET — Setup & Deployment Guide

## 1. Firebase Spark Plan vs Blaze Plan Capabilities

### Features Active on Firebase Spark (No Billing Upgrade Required)
- **Authentication:** Google Sign-In via Jetpack Credential Manager and Firebase Authentication.
- **Database & Security Rules:** Cloud Firestore CRUD, real-time listeners, and zero-trust role rules across buyers, sellers, drivers, and `jycomputers2019@gmail.com`.
- **Android Marketplace Workflows:** Multi-seller cart & order creation (`PENDING` status), catalog browsing/filtering/comparison, seller inventory/price-proposal workflows, driver delivery tracking, support disputes, and in-app notification inbox.
- **Offline/Local Document Generation:** PDF/A4 receipts, CSV & PDF financial statements, and 58mm/80mm Bluetooth ESC/POS thermal receipt printing.
- **TEST Checkout Preview:** When Cloud Functions are not deployed, checkout saves the order safely as `PENDING` and displays a clearly labelled **TEST Checkout Preview (Spark Mode)** without simulating paid status.

### Features Requiring Firebase Blaze Plan (Production Cloud Functions)
- **Cloud Functions v2 Deployment (`functions/index.js`):**
  - `initializePayment`, `verifyPayment`, `paystackWebhook`, `flutterwaveWebhook`
  - `onOrderConfirmedNotify` and `onDeliveryUpdatedNotify` (server-triggered FCM pushes)
  - `assignAdminClaim`
- **Live / Online Paystack & Flutterwave Secret Handling:** `PAYSTACK_SECRET_KEY`, `FLUTTERWAVE_SECRET_KEY`, `FLUTTERWAVE_WEBHOOK_HASH` stored in Firebase Secret Manager.

## 2. Local Development & Emulator Testing (No Blaze Needed)
1. Run local payment security unit tests:
   ```bash
   node --test functions/payment.test.js
   ```
2. Run Firestore security rules tests against the local emulator:
   ```bash
   firebase emulators:exec --only firestore --project gen-lang-client-0290305203 "node --test firestore.test.js"
   ```
3. Optional Android Emulator local testing:
   - Start local Firestore Emulator on `127.0.0.1:8085` (configured in `firebase.json`), and set `USE_FIREBASE_EMULATOR=true` in local debug Secrets (never in release builds).

## 3. Firebase Console & Cloud Functions Deployment (Deferred Until Blaze Upgrade)
1. Enable Firebase **Blaze (Pay-as-you-go)** plan on project `gen-lang-client-0290305203` when ready for production payment processing.
2. Confirm your Firestore database location (`ai-studio-android-jywholes-15334bd5-3fec-4a0c-a198-dbc86bfbe9ac`) and ensure `onOrderConfirmedNotify` / `onDeliveryUpdatedNotify` in `functions/index.js` align with that region.
3. Configure Paystack and Flutterwave server-side secrets (NEVER put secret keys or webhook hashes in the Android APK):
   ```bash
   firebase functions:secrets:set PAYSTACK_SECRET_KEY
   firebase functions:secrets:set FLUTTERWAVE_SECRET_KEY
   firebase functions:secrets:set FLUTTERWAVE_WEBHOOK_HASH
   ```
4. Install dependencies and deploy the Cloud Functions, Firestore rules, and Firestore indexes:
   ```bash
   cd functions && npm install && cd ..
   firebase deploy --only functions,firestore:rules,firestore:indexes
   ```
5. If your Cloud Functions deploy to a region other than `us-central1`, set `CLOUD_FUNCTIONS_BASE_URL` in AI Studio **Secrets** (see `.env.example`).

## 4. Administrator Console Access
- Only the verified Google account **`jycomputers2019@gmail.com`** can activate or access the Administrator Console (enforced in `firestore.rules`, `functions/index.js` `assignAdminClaim`, and `AuthRepository.isAuthorizedAdmin`).
- On first sign-in as `jycomputers2019@gmail.com`, tap **Activate Administrator Console**, then open the **Console** tab and tap **Initialize Categories & Config** to seed the 11 wholesale product categories and default Naira fee configuration (`2%` goods commission, `₦5,000` delivery fee, `₦4,000` driver allocation, `₦1,000` delivery commission).

## 5. Payment Gateway Webhook & Callback Configuration
- **Paystack Dashboard** -> Settings -> API Keys & Webhooks:
  - Set Webhook URL to `https://us-central1-gen-lang-client-0290305203.cloudfunctions.net/paystackWebhook`
  - Paystack webhook requests are verified server-side via raw-body HMAC SHA-512 (`x-paystack-signature`) and `crypto.timingSafeEqual`.
- **Flutterwave Dashboard** -> Settings -> Webhooks:
  - Set Webhook URL to `https://us-central1-gen-lang-client-0290305203.cloudfunctions.net/flutterwaveWebhook`
  - Set the **Secret Hash** to the exact same value stored in Firebase Secret `FLUTTERWAVE_WEBHOOK_HASH` (verified server-side against the `verif-hash` header plus direct transaction verification).
- **Android Deep Link Callback URL Scheme:** `jywholesale://payment-callback`

## 6. Bluetooth Thermal Printing (58mm & 80mm)
- Pair your ESC/POS Bluetooth thermal printer in Android **Settings -> Connected Devices -> Bluetooth** before tapping **58mm BT** or **80mm BT** on any Buyer Purchase, Seller Sales, or Delivery Driver receipt.
- A4 printing uses Android's native `PrintManager`, and PDF receipts/reports are generated via Android `PdfDocument` and shared via `FileProvider`.

## 7. Building Signed Release APK / AAB for Google Play
```bash
./gradlew bundleRelease
```
