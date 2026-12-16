-- Recharge Hub PostgreSQL Schema & Initial Migration (001_init.sql)
-- All monetary amounts are stored as BIGINT in paise (1 INR = 100 paise)

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TYPE user_role AS ENUM ('CUSTOMER', 'SUPPORT', 'ADMIN', 'SUPER_ADMIN');
CREATE TYPE service_type AS ENUM (
  'MOBILE_PREPAID', 'MOBILE_POSTPAID', 'DTH', 'DATA_CARD',
  'ELECTRICITY', 'GAS', 'BROADBAND'
);
CREATE TYPE payment_method AS ENUM ('WALLET', 'RAZORPAY_UPI', 'RAZORPAY_CARD', 'RAZORPAY_NETBANKING');
CREATE TYPE tx_status AS ENUM ('INITIATED', 'PENDING', 'SUCCESS', 'FAILED', 'REVERSED');
CREATE TYPE refund_status AS ENUM ('REQUESTED', 'APPROVED', 'PROCESSED', 'REJECTED');
CREATE TYPE ledger_entry_type AS ENUM ('CREDIT_ADD_MONEY', 'DEBIT_RECHARGE', 'CREDIT_REFUND', 'ADMIN_ADJUSTMENT');

CREATE TABLE users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  firebase_uid VARCHAR(128) UNIQUE NOT NULL,
  email VARCHAR(160) UNIQUE NOT NULL,
  phone_number VARCHAR(20),
  display_name VARCHAR(80) NOT NULL,
  role user_role NOT NULL DEFAULT 'CUSTOMER',
  phone_verified BOOLEAN NOT NULL DEFAULT FALSE,
  kyc_verified BOOLEAN NOT NULL DEFAULT FALSE,
  preferred_circle VARCHAR(60) DEFAULT 'Delhi NCR',
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE wallets (
  user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE RESTRICT,
  balance_paise BIGINT NOT NULL DEFAULT 0 CHECK (balance_paise >= 0),
  locked_paise BIGINT NOT NULL DEFAULT 0 CHECK (locked_paise >= 0),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE wallet_ledger (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  entry_type ledger_entry_type NOT NULL,
  amount_paise BIGINT NOT NULL CHECK (amount_paise > 0),
  balance_after_paise BIGINT NOT NULL CHECK (balance_after_paise >= 0),
  reference_id VARCHAR(128) NOT NULL,
  idempotency_key VARCHAR(128) UNIQUE NOT NULL,
  description VARCHAR(240) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE payment_orders (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  gateway VARCHAR(40) NOT NULL DEFAULT 'RAZORPAY',
  gateway_order_id VARCHAR(128) UNIQUE NOT NULL,
  gateway_payment_id VARCHAR(128),
  gateway_signature VARCHAR(256),
  amount_paise BIGINT NOT NULL CHECK (amount_paise >= 100),
  currency VARCHAR(8) NOT NULL DEFAULT 'INR',
  purpose VARCHAR(40) NOT NULL, -- WALLET_TOPUP | DIRECT_RECHARGE
  status VARCHAR(32) NOT NULL DEFAULT 'CREATED', -- CREATED | VERIFIED | FAILED | REFUNDED
  idempotency_key VARCHAR(128) UNIQUE NOT NULL,
  verified_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE recharge_transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
  service_type service_type NOT NULL,
  operator_code VARCHAR(32) NOT NULL,
  circle_code VARCHAR(32),
  subscriber_number VARCHAR(32) NOT NULL,
  plan_title VARCHAR(120),
  amount_paise BIGINT NOT NULL CHECK (amount_paise >= 100),
  discount_paise BIGINT NOT NULL DEFAULT 0 CHECK (discount_paise >= 0),
  payable_paise BIGINT NOT NULL CHECK (payable_paise >= 0),
  commission_bps INT NOT NULL DEFAULT 0,
  coupon_code VARCHAR(24),
  payment_method payment_method NOT NULL,
  payment_order_id UUID REFERENCES payment_orders(id),
  provider_name VARCHAR(60) NOT NULL,
  provider_tx_ref VARCHAR(128),
  idempotency_key VARCHAR(128) UNIQUE NOT NULL,
  status tx_status NOT NULL DEFAULT 'INITIATED',
  status_message VARCHAR(240),
  reconciled_by UUID REFERENCES users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE provider_configs (
  id VARCHAR(40) PRIMARY KEY,
  provider_name VARCHAR(60) NOT NULL,
  sandbox_mode BOOLEAN NOT NULL DEFAULT TRUE,
  sandbox_base_url VARCHAR(255) NOT NULL,
  live_base_url VARCHAR(255) NOT NULL,
  updated_by UUID REFERENCES users(id),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE commission_rules (
  operator_code VARCHAR(32) PRIMARY KEY,
  commission_bps INT NOT NULL CHECK (commission_bps BETWEEN 0 AND 1500),
  utility_fee_paise BIGINT NOT NULL DEFAULT 0 CHECK (utility_fee_paise >= 0),
  updated_by UUID REFERENCES users(id),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE coupons (
  code VARCHAR(24) PRIMARY KEY,
  title VARCHAR(80) NOT NULL,
  description VARCHAR(240) NOT NULL,
  discount_paise BIGINT NOT NULL CHECK (discount_paise >= 0),
  min_order_paise BIGINT NOT NULL CHECK (min_order_paise >= 0),
  service_scope VARCHAR(40) NOT NULL DEFAULT 'ALL',
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE refund_requests (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id),
  recharge_id UUID NOT NULL REFERENCES recharge_transactions(id),
  amount_paise BIGINT NOT NULL CHECK (amount_paise >= 100),
  reason VARCHAR(300) NOT NULL,
  status refund_status NOT NULL DEFAULT 'REQUESTED',
  processed_by UUID REFERENCES users(id),
  admin_note VARCHAR(300),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE audit_logs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  actor_user_id UUID REFERENCES users(id),
  actor_email VARCHAR(160) NOT NULL,
  action VARCHAR(80) NOT NULL,
  target_table VARCHAR(80) NOT NULL,
  target_id VARCHAR(128) NOT NULL,
  metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_recharges_user_created ON recharge_transactions(user_id, created_at DESC);
CREATE INDEX idx_recharges_status ON recharge_transactions(status);
CREATE INDEX idx_ledger_user_created ON wallet_ledger(user_id, created_at DESC);
CREATE INDEX idx_audit_created ON audit_logs(created_at DESC);
