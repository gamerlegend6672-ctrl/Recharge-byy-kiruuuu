import crypto from "node:crypto";

export interface RechargeProviderRequest {
  txId: string;
  idempotencyKey: string;
  serviceType: string;
  operatorCode: string;
  circleCode?: string;
  subscriberNumber: string;
  amountPaise: number;
}

export interface RechargeProviderResponse {
  status: "PENDING" | "SUCCESS" | "FAILED";
  providerRef: string;
  message: string;
  mode: "DEMO_SANDBOX" | "LIVE_VERIFIED";
  rawStatusCode?: string;
}

export interface RechargeProviderAdapter {
  readonly providerName: string;
  executeRecharge(req: RechargeProviderRequest): Promise<RechargeProviderResponse>;
  checkStatus(txId: string, providerRef: string): Promise<RechargeProviderResponse>;
  verifyCallbackSignature(rawBody: string, signatureHeader: string): boolean;
}

/**
 * MPay4U / Authorized Provider Adapter.
 * Uses process.env credentials ONLY on the backend server.
 * Never invents live provider responses when credentials are absent:
 * explicitly returns a clearly labelled DEMO_SANDBOX simulation when in sandbox/demo mode.
 */
export class MPay4UProviderAdapter implements RechargeProviderAdapter {
  readonly providerName = "MPay4U";

  private readonly apiKey = process.env.MPAY4U_API_KEY || "";
  private readonly apiSecret = process.env.MPAY4U_API_SECRET || "";
  private readonly webhookSecret = process.env.MPAY4U_WEBHOOK_SECRET || "";
  private readonly baseUrl =
    process.env.RECHARGE_SANDBOX_MODE === "false"
      ? process.env.MPAY4U_LIVE_URL || ""
      : process.env.MPAY4U_SANDBOX_URL || "";

  private get isConfigured(): boolean {
    return Boolean(this.apiKey && this.apiSecret && this.baseUrl);
  }

  private signPayload(payloadJson: string, timestamp: string): string {
    return crypto
      .createHmac("sha256", this.apiSecret)
      .update(`${timestamp}.${payloadJson}`)
      .digest("hex");
  }

  async executeRecharge(req: RechargeProviderRequest): Promise<RechargeProviderResponse> {
    if (!this.isConfigured || process.env.RECHARGE_SANDBOX_MODE !== "false") {
      return {
        status: "PENDING",
        providerRef: `DEMO-SANDBOX-${req.txId.slice(0, 8)}`,
        message: "DEMO MODE: Simulated provider submission (no real telecom recharge executed).",
        mode: "DEMO_SANDBOX",
      };
    }

    const timestamp = Date.now().toString();
    const body = JSON.stringify({
      client_ref_id: req.txId,
      idempotency_key: req.idempotencyKey,
      service_type: req.serviceType,
      operator_code: req.operatorCode,
      circle_code: req.circleCode,
      subscriber_number: req.subscriberNumber,
      amount_paise: req.amountPaise,
    });

    const signature = this.signPayload(body, timestamp);
    const response = await fetch(`${this.baseUrl}/v1/recharges`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-Api-Key": this.apiKey,
        "X-Timestamp": timestamp,
        "X-Signature": signature,
        "Idempotency-Key": req.idempotencyKey,
      },
      body,
    });

    if (!response.ok) {
      const errorText = await response.text();
      return {
        status: "FAILED",
        providerRef: "",
        message: `Provider HTTP ${response.status}: ${errorText.slice(0, 160)}`,
        mode: "LIVE_VERIFIED",
      };
    }

    const data = (await response.json()) as {
      status?: string;
      provider_ref?: string;
      message?: string;
    };

    const normalized =
      data.status === "SUCCESS"
        ? "SUCCESS"
        : data.status === "FAILED"
        ? "FAILED"
        : "PENDING";

    return {
      status: normalized,
      providerRef: data.provider_ref || "",
      message: data.message || "Submitted to provider",
      mode: "LIVE_VERIFIED",
    };
  }

  async checkStatus(txId: string, providerRef: string): Promise<RechargeProviderResponse> {
    if (!this.isConfigured || process.env.RECHARGE_SANDBOX_MODE !== "false") {
      return {
        status: "SUCCESS",
        providerRef: providerRef || `DEMO-SANDBOX-${txId.slice(0, 8)}`,
        message: "DEMO MODE: Simulated status check completed.",
        mode: "DEMO_SANDBOX",
      };
    }

    const timestamp = Date.now().toString();
    const signature = this.signPayload(txId, timestamp);
    const response = await fetch(`${this.baseUrl}/v1/recharges/${encodeURIComponent(txId)}`, {
      headers: {
        "X-Api-Key": this.apiKey,
        "X-Timestamp": timestamp,
        "X-Signature": signature,
      },
    });
    const data = (await response.json()) as { status?: string; provider_ref?: string; message?: string };
    return {
      status: data.status === "SUCCESS" ? "SUCCESS" : data.status === "FAILED" ? "FAILED" : "PENDING",
      providerRef: data.provider_ref || providerRef,
      message: data.message || "Status reconciled",
      mode: "LIVE_VERIFIED",
    };
  }

  verifyCallbackSignature(rawBody: string, signatureHeader: string): boolean {
    if (!this.webhookSecret || !signatureHeader) return false;
    const expected = crypto.createHmac("sha256", this.webhookSecret).update(rawBody).digest("hex");
    const a = Buffer.from(expected, "utf8");
    const b = Buffer.from(signatureHeader, "utf8");
    return a.length === b.length && crypto.timingSafeEqual(a, b);
  }
}
