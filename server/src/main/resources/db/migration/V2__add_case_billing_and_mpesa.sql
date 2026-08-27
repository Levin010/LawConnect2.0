CREATE TABLE case_bills (
    id varchar(255) PRIMARY KEY,
    case_id varchar(255) NOT NULL REFERENCES legal_cases (id),
    client_id varchar(255) NOT NULL REFERENCES users (id),
    advocate_id varchar(255) NOT NULL REFERENCES users (id),
    amount numeric(19,2) NOT NULL,
    currency varchar(3) NOT NULL DEFAULT 'KES',
    description text NOT NULL,
    status varchar(32) NOT NULL,
    idempotency_key varchar(64) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    paid_at timestamp with time zone,
    CONSTRAINT ck_case_bills_amount CHECK (amount >= 1000 AND amount = trunc(amount)),
    CONSTRAINT ck_case_bills_currency CHECK (currency = 'KES'),
    CONSTRAINT ck_case_bills_status CHECK (status IN ('PENDING', 'PAID')),
    CONSTRAINT uk_case_bills_advocate_idempotency UNIQUE (advocate_id, idempotency_key)
);

CREATE INDEX idx_case_bills_case_created ON case_bills (case_id, created_at DESC);
CREATE INDEX idx_case_bills_client_status_created ON case_bills (client_id, status, created_at DESC);
CREATE INDEX idx_case_bills_advocate_status_created ON case_bills (advocate_id, status, created_at DESC);

CREATE TABLE mpesa_payment_attempts (
    id varchar(255) PRIMARY KEY,
    bill_id varchar(255) NOT NULL REFERENCES case_bills (id),
    client_id varchar(255) NOT NULL REFERENCES users (id),
    provider varchar(32) NOT NULL,
    status varchar(32) NOT NULL,
    bill_principal_amount numeric(19,2) NOT NULL,
    client_collection_charge_amount numeric(19,2) NOT NULL,
    estimated_client_total_debit_amount numeric(19,2) NOT NULL,
    requested_amount numeric(19,2) NOT NULL,
    tariff_version varchar(64) NOT NULL,
    phone_number varchar(32) NOT NULL,
    idempotency_key varchar(64) NOT NULL,
    merchant_request_id varchar(255),
    checkout_request_id varchar(255),
    mpesa_receipt_number varchar(255),
    provider_result_code varchar(64),
    provider_result_description varchar(512),
    initiated_at timestamp with time zone NOT NULL,
    completed_at timestamp with time zone,
    last_reconciled_at timestamp with time zone,
    reconciliation_attempts integer NOT NULL DEFAULT 0,
    CONSTRAINT ck_payment_provider CHECK (provider = 'MPESA'),
    CONSTRAINT ck_payment_status CHECK (status IN ('CREATED', 'SUBMITTED', 'SUCCESSFUL', 'FAILED', 'CANCELLED', 'TIMED_OUT')),
    CONSTRAINT ck_payment_amount_match CHECK (requested_amount = bill_principal_amount),
    CONSTRAINT ck_payment_total_match CHECK (estimated_client_total_debit_amount = bill_principal_amount + client_collection_charge_amount),
    CONSTRAINT uk_payment_client_idempotency UNIQUE (client_id, idempotency_key),
    CONSTRAINT uk_payment_checkout UNIQUE (checkout_request_id),
    CONSTRAINT uk_payment_receipt UNIQUE (mpesa_receipt_number)
);

CREATE UNIQUE INDEX uk_payment_one_success_per_bill
    ON mpesa_payment_attempts (bill_id) WHERE status = 'SUCCESSFUL';
CREATE UNIQUE INDEX uk_payment_one_active_per_bill
    ON mpesa_payment_attempts (bill_id) WHERE status IN ('CREATED', 'SUBMITTED', 'TIMED_OUT');
CREATE INDEX idx_payment_reconciliation
    ON mpesa_payment_attempts (status, initiated_at) WHERE status IN ('SUBMITTED', 'TIMED_OUT');

CREATE TABLE payment_allocations (
    id varchar(255) PRIMARY KEY,
    payment_attempt_id varchar(255) NOT NULL UNIQUE REFERENCES mpesa_payment_attempts (id),
    bill_id varchar(255) NOT NULL UNIQUE REFERENCES case_bills (id),
    advocate_id varchar(255) NOT NULL REFERENCES users (id),
    gross_amount numeric(19,2) NOT NULL,
    platform_fee_bps integer NOT NULL,
    platform_fee_amount numeric(19,2) NOT NULL,
    advocate_net_amount numeric(19,2) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    CONSTRAINT ck_allocation_amounts CHECK (platform_fee_amount + advocate_net_amount = gross_amount),
    CONSTRAINT ck_allocation_fee_bps CHECK (platform_fee_bps BETWEEN 0 AND 10000)
);

CREATE TABLE advocate_payouts (
    id varchar(255) PRIMARY KEY,
    advocate_id varchar(255) NOT NULL REFERENCES users (id),
    amount numeric(19,2) NOT NULL,
    advocate_b2c_charge_amount numeric(19,2) NOT NULL,
    wallet_debit_amount numeric(19,2) NOT NULL,
    tariff_version varchar(64) NOT NULL,
    phone_number varchar(32) NOT NULL,
    status varchar(32) NOT NULL,
    idempotency_key varchar(64) NOT NULL,
    conversation_id varchar(255),
    originator_conversation_id varchar(255),
    transaction_id varchar(255),
    provider_result_code varchar(64),
    provider_result_description varchar(512),
    requested_at timestamp with time zone NOT NULL,
    completed_at timestamp with time zone,
    last_reconciled_at timestamp with time zone,
    reconciliation_attempts integer NOT NULL DEFAULT 0,
    CONSTRAINT ck_payout_amount CHECK (amount >= 100 AND amount = trunc(amount)),
    CONSTRAINT ck_payout_wallet_debit CHECK (wallet_debit_amount = amount + advocate_b2c_charge_amount),
    CONSTRAINT ck_payout_status CHECK (status IN ('REQUESTED', 'SUBMITTED', 'SUCCESSFUL', 'FAILED', 'TIMED_OUT')),
    CONSTRAINT uk_payout_advocate_idempotency UNIQUE (advocate_id, idempotency_key),
    CONSTRAINT uk_payout_conversation UNIQUE (conversation_id),
    CONSTRAINT uk_payout_originator UNIQUE (originator_conversation_id),
    CONSTRAINT uk_payout_transaction UNIQUE (transaction_id)
);

CREATE INDEX idx_advocate_payouts_advocate_requested
    ON advocate_payouts (advocate_id, requested_at DESC);
CREATE INDEX idx_advocate_payouts_reconciliation
    ON advocate_payouts (status, requested_at) WHERE status IN ('SUBMITTED', 'TIMED_OUT');

CREATE TABLE advocate_ledger_entries (
    id varchar(255) PRIMARY KEY,
    advocate_id varchar(255) NOT NULL REFERENCES users (id),
    entry_type varchar(32) NOT NULL,
    amount numeric(19,2) NOT NULL,
    payment_allocation_id varchar(255) REFERENCES payment_allocations (id),
    payout_id varchar(255) REFERENCES advocate_payouts (id),
    created_at timestamp with time zone NOT NULL,
    description varchar(255) NOT NULL,
    CONSTRAINT ck_ledger_type CHECK (entry_type IN ('EARNING_CREDIT', 'PAYOUT_DEBIT', 'PAYOUT_RELEASE')),
    CONSTRAINT ck_ledger_sign CHECK (
        (entry_type IN ('EARNING_CREDIT', 'PAYOUT_RELEASE') AND amount > 0)
        OR (entry_type = 'PAYOUT_DEBIT' AND amount < 0)
    )
);

CREATE UNIQUE INDEX uk_ledger_earning_allocation
    ON advocate_ledger_entries (payment_allocation_id) WHERE payment_allocation_id IS NOT NULL;
CREATE UNIQUE INDEX uk_ledger_payout_type
    ON advocate_ledger_entries (payout_id, entry_type) WHERE payout_id IS NOT NULL;
CREATE INDEX idx_advocate_ledger_balance
    ON advocate_ledger_entries (advocate_id, created_at DESC);
