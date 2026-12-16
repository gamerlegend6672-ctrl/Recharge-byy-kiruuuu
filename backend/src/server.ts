import "dotenv/config";
import express, { Request, Response, NextFunction } from "express";
import cors from "cors";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import { Pool } from "pg";
import admin from "firebase-admin";
import { z } from "zod";
import { MPay4UProviderAdapter } from "./adapters/rechargeProvider";
import { RazorpayService } from "./services/razorpayService";

if (!admin.apps.length) {
  admin.initializeApp();
}

const pool = new Pool({
  connectionString: process.env.DATABASE_URL,
  ssl: process.env.PG_SSL === "true" ? { rejectUnauthorized: false } : undefined,
});

const providerAdapter = new MPay4UProviderAdapter();
const razorpayService = new RazorpayService();

const app = express();
app.use(helmet());
app.use(cors({ origin: process.env.ALLOWED_ORIGINS?.split(",") || false }));

// Preserve raw body for webhook HMAC signature verification
app.use(
  express.json({
    limit: "256kb",
    verify: (req: Request & { rawBody?: string }, _res, buf) => {
      req.rawBody = buf.toString("utf8");
    },
  })
);

const apiLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 60,
  standardHeaders: true,
  legacyHeaders: false,
});
app.use("/api/", apiLimiter);

interface AuthenticatedRequest extends Request {
  authUid?: string;
  authEmail?: string;
  authRole?: string;
  rawBody?: string;
}

async function requireAuth(req: AuthenticatedRequest, res: Response, next: NextFunction) {
  const header = req.headers.authorization;
  if (!header?.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Bearer token" });
    return;
  }
  try {
    const token = header.slice(7);
    const decoded = await admin.auth().verifyIdToken(token);
    req.authUid = decoded.uid;
    req.authEmail = decoded.email || "";

    const userRow = await pool.query(
      "SELECT role FROM users WHERE firebase_uid = $1 LIMIT 1",
      [decoded.uid]
    );
    req.authRole = userRow.rows[0]?.role || "CUSTOMER";
    next();
  } catch {
    res.status(401).json({ error: "Invalid or expired Firebase ID token" });
  }
}

function requireAdmin(req: AuthenticatedRequest, res: Response, next: NextFunction) {
  if (req.authRole !== "ADMIN" && req.authRole !== "SUPER_ADMIN") {
    res.status(403).json({ error: "Admin privileges enforced on server" });
    return;
  }
  next();
}

app.get("/health", (_req, res) => {
  res.json({
    status: "ok",
    service: "Recharge Hub API",
    sandboxMode: process.env.RECHARGE_SANDBOX_MODE !== "false",
  });
});

// --- PAYMENT ORDERS & VERIFICATION ---
const createOrderSchema = z.object({
  amountPaise: z.number().int().min(100).max(10000000),
  purpose: z.enum(["WALLET_TOPUP", "DIRECT_RECHARGE"]),
  idempotencyKey: z.string().min(8).max(128),
});

app.post("/api/v1/payments/orders", requireAuth, async (req: AuthenticatedRequest, res: Response) => {
  const parsed = createOrderSchema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid request", details: parsed.error.flatten() });
    return;
  }

  const { amountPaise, purpose, idempotencyKey } = parsed.data;
  const existing = await pool.query(
    "SELECT id, gateway_order_id, amount_paise, status FROM payment_orders WHERE idempotency_key = $1",
    [idempotencyKey]
  );
  if (existing.rows.length > 0) {
    res.json({ idempotent: true, order: existing.rows[0] });
    return;
  }

  const userRes = await pool.query("SELECT id FROM users WHERE firebase_uid = $1", [req.authUid]);
  if (userRes.rows.length === 0) {
    res.status(404).json({ error: "User profile not found" });
    return;
  }

  const order = await razorpayService.createOrder(amountPaise, idempotencyKey.slice(0, 40));
  const inserted = await pool.query(
    `INSERT INTO payment_orders (user_id, gateway_order_id, amount_paise, purpose, idempotency_key)
     VALUES ($1, $2, $3, $4, $5) RETURNING id, gateway_order_id, amount_paise, status`,
    [userRes.rows[0].id, order.gatewayOrderId, amountPaise, purpose, idempotencyKey]
  );
  res.status(201).json({ mode: order.mode, order: inserted.rows[0] });
});

const verifyPaymentSchema = z.object({
  gatewayOrderId: z.string().min(4),
  gatewayPaymentId: z.string().min(4),
  gatewaySignature: z.string().min(8),
});

app.post("/api/v1/payments/verify", requireAuth, async (req: AuthenticatedRequest, res: Response) => {
  const parsed = verifyPaymentSchema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid verification payload" });
    return;
  }
  const { gatewayOrderId, gatewayPaymentId, gatewaySignature } = parsed.data;

  // Never mark a payment successful without server-side cryptographic signature verification
  if (!razorpayService.verifyCheckoutSignature(gatewayOrderId, gatewayPaymentId, gatewaySignature)) {
    res.status(400).json({ error: "Signature verification failed" });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const orderRes = await client.query(
      "SELECT * FROM payment_orders WHERE gateway_order_id = $1 FOR UPDATE",
      [gatewayOrderId]
    );
    if (orderRes.rows.length === 0) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "Payment order not found" });
      return;
    }
    const order = orderRes.rows[0];
    if (order.status === "VERIFIED") {
      await client.query("COMMIT");
      res.json({ idempotent: true, status: "VERIFIED" });
      return;
    }

    await client.query(
      `UPDATE payment_orders SET status = 'VERIFIED', gateway_payment_id = $1, gateway_signature = $2,
       verified_at = NOW(), updated_at = NOW() WHERE id = $3`,
      [gatewayPaymentId, gatewaySignature, order.id]
    );

    if (order.purpose === "WALLET_TOPUP") {
      const walletRes = await client.query(
        `UPDATE wallets SET balance_paise = balance_paise + $1, updated_at = NOW()
         WHERE user_id = $2 RETURNING balance_paise`,
        [order.amount_paise, order.user_id]
      );
      await client.query(
        `INSERT INTO wallet_ledger (user_id, entry_type, amount_paise, balance_after_paise, reference_id, idempotency_key, description)
         VALUES ($1, 'CREDIT_ADD_MONEY', $2, $3, $4, $5, 'Verified Razorpay Wallet Top-up')`,
        [order.user_id, order.amount_paise, walletRes.rows[0].balance_paise, gatewayPaymentId, `pay_${gatewayOrderId}`]
      );
    }

    await client.query("COMMIT");
    res.json({ status: "VERIFIED", gatewayOrderId, gatewayPaymentId });
  } catch (err) {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "Payment verification transaction failed" });
  } finally {
    client.release();
  }
});

// --- RAZORPAY & PROVIDER WEBHOOKS ---
app.post("/api/v1/webhooks/razorpay", async (req: AuthenticatedRequest, res: Response) => {
  const signature = req.headers["x-razorpay-signature"] as string;
  if (!razorpayService.verifyWebhookSignature(req.rawBody || "", signature)) {
    res.status(401).json({ error: "Invalid Razorpay webhook signature" });
    return;
  }
  res.json({ received: true });
});

app.post("/api/v1/webhooks/provider", async (req: AuthenticatedRequest, res: Response) => {
  const signature = req.headers["x-provider-signature"] as string;
  if (!providerAdapter.verifyCallbackSignature(req.rawBody || "", signature)) {
    res.status(401).json({ error: "Invalid provider callback signature" });
    return;
  }
  res.json({ received: true });
});

// --- RECHARGE EXECUTION WITH IDEMPOTENCY & ATOMIC WALLET DEBIT ---
const rechargeSchema = z.object({
  serviceType: z.enum(["MOBILE_PREPAID", "MOBILE_POSTPAID", "DTH", "DATA_CARD", "ELECTRICITY", "GAS", "BROADBAND"]),
  operatorCode: z.string().min(2).max(32),
  circleCode: z.string().max(32).optional(),
  subscriberNumber: z.string().min(4).max(32),
  planTitle: z.string().max(120).optional(),
  amountPaise: z.number().int().min(100).max(10000000),
  paymentMethod: z.enum(["WALLET", "RAZORPAY_UPI", "RAZORPAY_CARD", "RAZORPAY_NETBANKING"]),
  idempotencyKey: z.string().min(8).max(128),
});

app.post("/api/v1/recharges", requireAuth, async (req: AuthenticatedRequest, res: Response) => {
  const parsed = rechargeSchema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid recharge payload", details: parsed.error.flatten() });
    return;
  }

  const data = parsed.data;
  const existingTx = await pool.query(
    "SELECT * FROM recharge_transactions WHERE idempotency_key = $1",
    [data.idempotencyKey]
  );
  if (existingTx.rows.length > 0) {
    res.json({ idempotent: true, transaction: existingTx.rows[0] });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const userRes = await client.query("SELECT id FROM users WHERE firebase_uid = $1", [req.authUid]);
    if (userRes.rows.length === 0) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "User not found" });
      return;
    }
    const userId = userRes.rows[0].id;

    if (data.paymentMethod === "WALLET") {
      const debitRes = await client.query(
        `UPDATE wallets SET balance_paise = balance_paise - $1, updated_at = NOW()
         WHERE user_id = $2 AND balance_paise >= $1 RETURNING balance_paise`,
        [data.amountPaise, userId]
      );
      if (debitRes.rows.length === 0) {
        await client.query("ROLLBACK");
        res.status(409).json({ error: "Insufficient wallet balance" });
        return;
      }
      await client.query(
        `INSERT INTO wallet_ledger (user_id, entry_type, amount_paise, balance_after_paise, reference_id, idempotency_key, description)
         VALUES ($1, 'DEBIT_RECHARGE', $2, $3, $4, $5, $6)`,
        [userId, data.amountPaise, debitRes.rows[0].balance_paise, data.idempotencyKey, `debit_${data.idempotencyKey}`, `${data.operatorCode} ${data.serviceType}`]
      );
    }

    const txInsert = await client.query(
      `INSERT INTO recharge_transactions
       (user_id, service_type, operator_code, circle_code, subscriber_number, plan_title, amount_paise, payable_paise, payment_method, provider_name, idempotency_key, status)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $7, $8, $9, $10, 'PENDING') RETURNING *`,
      [
        userId,
        data.serviceType,
        data.operatorCode,
        data.circleCode || null,
        data.subscriberNumber,
        data.planTitle || null,
        data.amountPaise,
        data.paymentMethod,
        providerAdapter.providerName,
        data.idempotencyKey,
      ]
    );
    await client.query("COMMIT");

    const txRow = txInsert.rows[0];
    const providerRes = await providerAdapter.executeRecharge({
      txId: txRow.id,
      idempotencyKey: data.idempotencyKey,
      serviceType: data.serviceType,
      operatorCode: data.operatorCode,
      circleCode: data.circleCode,
      subscriberNumber: data.subscriberNumber,
      amountPaise: data.amountPaise,
    });

    await pool.query(
      `UPDATE recharge_transactions SET status = $1, provider_tx_ref = $2, status_message = $3, updated_at = NOW()
       WHERE id = $4`,
      [providerRes.status, providerRes.providerRef, providerRes.message, txRow.id]
    );

    res.status(201).json({
      transactionId: txRow.id,
      status: providerRes.status,
      mode: providerRes.mode,
      providerRef: providerRes.providerRef,
      message: providerRes.message,
    });
  } catch (err) {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "Failed to process recharge" });
  } finally {
    client.release();
  }
});

// --- SERVER-ENFORCED ADMIN RECONCILIATION ---
app.post("/api/v1/admin/recharges/:txId/reconcile", requireAuth, requireAdmin, async (req: AuthenticatedRequest, res: Response) => {
  const { txId } = req.params;
  const { targetStatus, reason } = req.body as { targetStatus?: "SUCCESS" | "FAILED" | "REVERSED"; reason?: string };
  if (!targetStatus || !["SUCCESS", "FAILED", "REVERSED"].includes(targetStatus)) {
    res.status(400).json({ error: "Invalid targetStatus" });
    return;
  }

  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const txRes = await client.query("SELECT * FROM recharge_transactions WHERE id = $1 FOR UPDATE", [txId]);
    if (txRes.rows.length === 0) {
      await client.query("ROLLBACK");
      res.status(404).json({ error: "Transaction not found" });
      return;
    }

    await client.query(
      "UPDATE recharge_transactions SET status = $1, status_message = $2, updated_at = NOW() WHERE id = $3",
      [targetStatus, reason || `Admin reconciled to ${targetStatus}`, txId]
    );

    await client.query(
      `INSERT INTO audit_logs (actor_email, action, target_table, target_id, metadata)
       VALUES ($1, 'MANUAL_RECONCILE', 'recharge_transactions', $2, $3::jsonb)`,
      [req.authEmail || "admin", txId, JSON.stringify({ targetStatus, reason })]
    );

    await client.query("COMMIT");
    res.json({ txId, status: targetStatus });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "Reconciliation failed" });
  } finally {
    client.release();
  }
});

const port = Number(process.env.PORT || 8080);
app.listen(port, () => {
  console.log(`Recharge Hub backend listening on port ${port}`);
});
