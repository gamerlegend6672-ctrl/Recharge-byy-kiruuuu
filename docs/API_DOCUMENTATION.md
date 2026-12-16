# Recharge Hub — Backend & Provider API Documentation

**Brand:** RECHARGE HUB (`com.kiruu.rechargehub`)  
**Tagline:** Recharge. Pay. Enjoy.  
**Owner / Creator:** MADE BY KIRUU

---

## 1. Architecture Overview

Recharge Hub separates **client presentation** (Kotlin + Jetpack Compose + Material 3) from **authoritative transaction & payment execution**:

1. **Identity Layer**: Firebase Authentication (Google Sign-In via Jetpack Credential Manager). Every API call to the backend requires `Authorization: Bearer <Firebase_ID_Token>`.
2. **Database Layer**:
   - **Cloud Firestore** (`ai-studio-android-recharge-303f8bc7-b785-4772-adf6-1d501c9ab6a3`) powers real-time customer sync, wallet ledger display, coupons, support tickets, notifications, and admin console monitoring under zero-trust `firestore.rules`.
   - **PostgreSQL (`backend/migrations/001_init.sql`)** provides ACID wallet transactions (`SELECT ... FOR UPDATE`), idempotency keys, Razorpay payment order verification, and immutable audit logging for live deployments.
3. **Demo Sandbox vs. Live Verified Mode**:
   - When live Razorpay / MPay4U keys are not configured, the app runs in **DEMO SANDBOX MODE**, visibly badged throughout the UI. No simulated operation claims to be a real carrier recharge or real UPI/card settlement.
   - Firestore security rules reject any client-side attempt to write `mode: "LIVE_VERIFIED"`; only verified backend Admin SDK writes can record live-verified transactions.

---

## 2. REST API Endpoints (`backend/src/server.ts`)

### Health Check
`GET /health`
- Response `200`: `{ "status": "ok", "service": "Recharge Hub API", "sandboxMode": true }`

### Create Payment Order
`POST /api/v1/payments/orders`  
Headers: `Authorization: Bearer <ID_TOKEN>`
```json
{
  "amountPaise": 29900,
  "purpose": "WALLET_TOPUP",
  "idempotencyKey": "order_9f8e7d6c5b4a"
}
```
Response `201`:
```json
{
  "mode": "DEMO_SANDBOX",
  "order": {
    "id": "uuid",
    "gateway_order_id": "order_...",
    "amount_paise": 29900,
    "status": "CREATED"
  }
}
```

### Verify Razorpay Checkout Payment
`POST /api/v1/payments/verify`  
Verifies `HMAC-SHA256(orderId + "|" + paymentId, RAZORPAY_KEY_SECRET)` using timing-safe comparison before crediting wallet or marking payment verified.
```json
{
  "gatewayOrderId": "order_...",
  "gatewayPaymentId": "pay_...",
  "gatewaySignature": "hex_hmac"
}
```

### Execute Recharge (Idempotent)
`POST /api/v1/recharges`  
Atomically debits wallet (if `WALLET`), creates transaction with unique `idempotencyKey`, signs outbound request to `MPay4UProviderAdapter`, and records provider status (`PENDING` / `SUCCESS` / `FAILED`).
```json
{
  "serviceType": "MOBILE_PREPAID",
  "operatorCode": "JIO",
  "circleCode": "DELHI_NCR",
  "subscriberNumber": "9876543210",
  "planTitle": "2GB/Day Unlimited 28D",
  "amountPaise": 29900,
  "paymentMethod": "WALLET",
  "idempotencyKey": "rch_20261215_uuid"
}
```

### Webhooks
- `POST /api/v1/webhooks/razorpay` — Validates `X-Razorpay-Signature` HMAC-SHA256.
- `POST /api/v1/webhooks/provider` — Validates `X-Provider-Signature` HMAC-SHA256.

### Admin Manual Reconciliation (Server-Enforced RBAC)
`POST /api/v1/admin/recharges/:txId/reconcile`  
Requires `users.role IN ('ADMIN', 'SUPER_ADMIN')` verified from PostgreSQL on server. Records immutable entry in `audit_logs`.
```json
{
  "targetStatus": "REVERSED",
  "reason": "Provider timeout confirmed; wallet refunded"
}
```
