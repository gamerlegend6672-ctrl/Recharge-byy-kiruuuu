import crypto from "node:crypto";

export interface RazorpayOrderResult {
  gatewayOrderId: string;
  amountPaise: number;
  currency: string;
  mode: "DEMO_SANDBOX" | "LIVE_VERIFIED";
}

export class RazorpayService {
  private readonly keyId = process.env.RAZORPAY_KEY_ID || "";
  private readonly keySecret = process.env.RAZORPAY_KEY_SECRET || "";
  private readonly webhookSecret = process.env.RAZORPAY_WEBHOOK_SECRET || "";

  get isLiveConfigured(): boolean {
    return Boolean(this.keyId && this.keySecret);
  }

  async createOrder(amountPaise: number, receipt: string): Promise<RazorpayOrderResult> {
    if (!this.isLiveConfigured) {
      return {
        gatewayOrderId: `order_demo_${crypto.randomBytes(8).toString("hex")}`,
        amountPaise,
        currency: "INR",
        mode: "DEMO_SANDBOX",
      };
    }

    const authHeader = Buffer.from(`${this.keyId}:${this.keySecret}`).toString("base64");
    const response = await fetch("https://api.razorpay.com/v1/orders", {
      method: "POST",
      headers: {
        Authorization: `Basic ${authHeader}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        amount: amountPaise,
        currency: "INR",
        receipt,
        payment_capture: 1,
      }),
    });

    if (!response.ok) {
      throw new Error(`Razorpay order creation failed: HTTP ${response.status}`);
    }

    const payload = (await response.json()) as { id: string; amount: number; currency: string };
    return {
      gatewayOrderId: payload.id,
      amountPaise: payload.amount,
      currency: payload.currency,
      mode: "LIVE_VERIFIED",
    };
  }

  verifyCheckoutSignature(orderId: string, paymentId: string, signature: string): boolean {
    if (!this.keySecret) return false;
    const expected = crypto
      .createHmac("sha256", this.keySecret)
      .update(`${orderId}|${paymentId}`)
      .digest("hex");
    const a = Buffer.from(expected, "utf8");
    const b = Buffer.from(signature, "utf8");
    return a.length === b.length && crypto.timingSafeEqual(a, b);
  }

  verifyWebhookSignature(rawBody: string, signatureHeader: string): boolean {
    if (!this.webhookSecret || !signatureHeader) return false;
    const expected = crypto.createHmac("sha256", this.webhookSecret).update(rawBody).digest("hex");
    const a = Buffer.from(expected, "utf8");
    const b = Buffer.from(signatureHeader, "utf8");
    return a.length === b.length && crypto.timingSafeEqual(a, b);
  }
}
