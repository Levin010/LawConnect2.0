# M-Pesa Case Billing and Advocate Payout Specification

## Status

Approved for implementation by the user on 2026-08-06. The sandbox application implementation was completed locally on 2026-08-06; live Daraja credentials and production transactions remain explicitly out of scope.

## Approved Product Decisions

The following decisions were approved on 2026-08-04:

1. Existing bills remain payable after a case is closed, but advocates cannot create new bills for closed cases.
2. Minimum bill amount is KES 1,000.
3. Minimum advocate withdrawal amount is KES 100.
4. The advocate payout number is prefilled from the advocate's profile and remains editable in the M-Pesa payout form.
5. LawConnect uses Safaricom's customer-pays PayBill tariff (currently named `Business Bouquet Tariff`): the client pays the official PayBill charge and LawConnect's business charge is zero. Advocate payouts use the official standard B2C-to-registered-user charge, which LawConnect pays to Safaricom operationally and recovers from the advocate's internal balance. Neither charge reduces LawConnect's 10% platform share or the advocate's 90% bill earning.
6. Advocate balance appears on the advocate dashboard and on a dedicated billing page. The billing page also contains earnings and payout history.
7. The approved implementation scope includes sandbox B2C advocate payouts, not only STK collection and balance calculation.
8. The Render sandbox backend is deployed before M-Pesa testing. Both Render-initiated and locally initiated STK requests use the Render callback URL. Local payment state is confirmed through M-Pesa Express status queries because Render cannot update the independent local database. Full STK callback and B2C testing occurs on Render, which remains connected to Daraja sandbox credentials until a separate production go-live is approved.

## Feature

Add case-level billing to LawConnect 2.0, collect client payments through Safaricom Daraja M-Pesa Express (STK Push), retain a 10% LawConnect platform fee, credit the remaining 90% to an internal advocate balance, and support sandbox B2C payouts from LawConnect to advocates.

The feature is deliberately separated into billing, collection, accounting, and payout concerns. A bill is not considered paid when an STK Push request is accepted. It becomes paid only after a successful provider callback or a successful server-side reconciliation query has been validated and persisted.

## Goals

- Allow an advocate to create multiple bills under one legal case.
- Tie every bill to the case, assigned client, and owning advocate on the server.
- Let the advocate review all bills for a case and their current status.
- Let the assigned client review and pay their case bills.
- Prefill the M-Pesa number from the client's current profile phone while keeping it editable.
- Initiate full-bill M-Pesa STK Push collection in the Daraja sandbox.
- Mark bills paid only from trusted backend processing of asynchronous provider results.
- Allocate each successful payment as 10% LawConnect revenue and 90% advocate earnings.
- Show each advocate a LawConnect-computed available balance.
- Support sandbox advocate withdrawals through the Daraja B2C API.
- Preserve an auditable, idempotent transaction history.
- Keep all M-Pesa credentials and provider calls on the Spring Boot backend.

## Non-Goals for the First Version

- Live M-Pesa credentials or real-money production transactions.
- Card, bank, PayPal, Airtel Money, or other payment providers.
- Partial payments, instalments, tips, discounts, taxes, coupons, or multi-currency billing.
- Client-entered payment amounts; the amount always comes from the server-side bill.
- Editing or deleting a bill after creation.
- Refunds, reversals, chargebacks, disputes, or advocate negative balances.
- Automatic scheduled payouts without an advocate withdrawal request.
- Paying an advocate immediately after each bill payment.
- An administrator finance console.
- Producing tax invoices or legal escrow/client-account functionality.

These exclusions keep the first sandbox release testable. Refunds, reversals, administrative adjustments, tax treatment, and production settlement rules require a later specification.

## Important Product and Compliance Boundary

The proposed money path is:

```txt
Client
  |
  | M-Pesa Express / STK Push: bill principal
  | Safaricom separately charges client under customer-pays PayBill tariff
  v
LawConnect M-Pesa business account
  |
  | Internal allocation after verified success
  |-- 10% LawConnect platform revenue
  `-- 90% advocate payable balance
          |
          | Advocate requests withdrawal
          v
      M-Pesa B2C payout to advocate
```

This design is technically compatible with an STK collection followed by B2C payout, but a production launch must not assume that sandbox access grants approval to hold, split, or disburse customer funds. Before going live, LawConnect must confirm with Safaricom and qualified Kenyan legal/accounting advisers:

- Which PayBill/Till and Daraja products are approved for this business model.
- Whether LawConnect's role is marketplace collection, agency, escrow, or another regulated arrangement.
- Required customer terms, advocate terms, receipts, tax treatment, withholding, settlement records, and reconciliation.
- The approved/current provider tariff version and how PayBill/B2C charges must be disclosed on receipts.
- Required reversal, refund, dispute, fraud, and dormant-balance processes.

The sandbox implementation must be clearly labelled as test-only and must not imply that real money moved.

## Current LawConnect State

- `LegalCase` already stores the assigned advocate and optional assigned client.
- `User.phone` is the canonical phone field and is returned by `GET /profile/client`.
- The advocate case detail UI is `client/components/advocate/cases/CaseDetail.tsx`.
- The client case detail UI is `client/components/client/cases/CaseDetail.tsx`.
- Case data is exposed through `LegalCaseController`, `LegalCaseService`, and the existing advocate/client RTK Query modules.
- PostgreSQL schema is created by Flyway and Hibernate remains on `ddl-auto: validate`.
- The current migration directory contains `V1__initial_schema.sql`; implementation should add a new migration rather than modify the applied V1 migration.
- No billing, payment, wallet, ledger, or payout model currently exists.
- `GET /cases/{caseId}` currently requires authentication but does not enforce that the caller is the case advocate, assigned client, or an authorized admin. Participant authorization must be fixed before financial information is added to the case experience.

## Product Decisions

### Bill rules

- Only the advocate assigned to a case can create a bill for that case.
- A case must have an assigned client before it can be billed.
- A case may have any number of bills.
- Initial bill status is `PENDING`; the only client-visible statuses in version one are `PENDING` and `PAID`.
- A bill is for one full payment. Partial and excess payments are not supported.
- Amounts are denominated in Kenyan shillings (`KES`).
- The advocate enters a positive whole-KES amount and a required description.
- The minimum bill amount is KES 1,000 and is enforced by the backend. The frontend mirrors this validation for convenience.
- The amount and description become immutable once created. Corrections use a new bill; bill cancellation/voiding is deferred until a safe audit model is specified.
- Billing is permitted only while the case is `OPEN`. Existing bills remain viewable and payable after the case is closed, allowing a final outstanding bill to be settled. If post-closure bill creation is later required, that rule can be changed explicitly.
- The frontend must display amount as well as description and status, even though the original request mentioned only description and status.

### Fee and earnings rules

- The fee rate is stored as basis points and initially configured as `1000` basis points, meaning 10.00%.
- Every successful payment snapshots:
  - Gross amount paid.
  - Fee rate used.
  - LawConnect platform fee.
  - Advocate net earning.
- Calculations use `BigDecimal`, never `double` or `float`.
- Monetary database columns use `numeric(19,2)`.
- The bill principal and resulting STK total must be whole-KES values accepted by the M-Pesa API.
- Allocation uses deterministic two-decimal rounding. The platform fee is rounded to two decimals using `HALF_UP`; advocate net is `gross - platform fee`, ensuring the two values always equal gross.
- The 10% rate is never accepted from the browser. It comes from server configuration and is copied into the successful payment record for auditability.
- LawConnect selects Safaricom's customer-pays PayBill `Business Bouquet Tariff`, under which the customer bears the published PayBill charge and the business charge is zero.
- The STK `Amount` remains the bill principal. LawConnect must not add the PayBill charge to the STK amount because Safaricom applies the customer tariff separately.
- Before confirmation, the UI shows `Bill amount`, `Estimated Safaricom PayBill charge`, and `Estimated total M-Pesa debit`. The charge is labelled as an official Safaricom estimate because the M-Pesa confirmation screen/provider remains authoritative.
- The 10/90 allocation is calculated only from the bill principal. The PayBill charge is excluded from LawConnect revenue and advocate earnings.
- Advocate payouts use the published standard B2C-to-registered-user charge. LawConnect's M-Pesa account is charged operationally, but LawConnect recovers the same snapshotted B2C charge from the advocate's internal balance.
- The amount entered by the advocate is the amount sent through B2C and received in their M-Pesa wallet. The total wallet debit is `receive amount + official B2C charge`.
- Any later cash withdrawal from the advocate's M-Pesa wallet at an agent is a separate personal M-Pesa transaction. Its agent-withdrawal fee is paid directly by the advocate to Safaricom and is not calculated, collected, or recorded by LawConnect.
- The tariff schedule must be backend-controlled, versioned, and snapshotted on every payment attempt and payout. The browser never calculates or supplies a charge.
- Sandbox uses the same currently published live tariff bands for realistic display/accounting even if the Daraja sandbox does not actually debit those charges. The current official tariff must be reverified before every live deployment.

### Safaricom tariff schedule used in sandbox

The following official Safaricom schedules were verified on 2026-08-05. They are configuration/reference data, not permanent business constants. A tariff version/effective date must be stored with every charge snapshot, and the schedules must be rechecked whenever Safaricom changes tariffs or LawConnect changes its PayBill/B2C product agreement.

Client collection uses the PayBill `Business Bouquet Tariff`, where the customer pays the full charge and the business charge is zero:

| Transaction band (KES) | Client PayBill charge (KES) |
| --- | ---: |
| 1-49 | 0 |
| 50-100 | 0 |
| 101-500 | 5 |
| 501-1,000 | 10 |
| 1,001-1,500 | 15 |
| 1,501-2,500 | 20 |
| 2,501-3,500 | 25 |
| 3,501-5,000 | 34 |
| 5,001-7,500 | 42 |
| 7,501-10,000 | 48 |
| 10,001-15,000 | 57 |
| 15,001-20,000 | 62 |
| 20,001-25,000 | 67 |
| 25,001-30,000 | 72 |
| 30,001-35,000 | 83 |
| 35,001-40,000 | 99 |
| 40,001-45,000 | 103 |
| 45,001-50,000 | 108 |
| 50,001-70,000 | 108 |
| 70,001-250,000 | 108 |

Advocate payout recovery uses Safaricom's standard B2C-to-registered-user business charge:

| B2C amount band (KES) | Advocate B2C charge (KES) |
| --- | ---: |
| 1-49 | 0 |
| 50-100 | 0 |
| 101-500 | 5 |
| 501-1,000 | 5 |
| 1,001-1,500 | 5 |
| 1,501-2,500 | 9 |
| 2,501-3,500 | 9 |
| 3,501-5,000 | 9 |
| 5,001-7,500 | 11 |
| 7,501-10,000 | 11 |
| 10,001-15,000 | 11 |
| 15,001-20,000 | 11 |
| 20,001-25,000 | 13 |
| 25,001-30,000 | 13 |
| 30,001-35,000 | 13 |
| 35,001-40,000 | 13 |
| 40,001-45,000 | 13 |
| 45,001-50,000 | 13 |
| 50,001-70,000 | 13 |
| 70,001-250,000 | 13 |

The B2C `withdrawal charges paid` tariff is not selected. Under that separate Safaricom product, the business prepays both B2C and cash-withdrawal charges. LawConnect instead uses standard B2C and leaves any later agent cash withdrawal entirely between the advocate and Safaricom.

### Advocate balance and payout rules

- The advocate balance is a LawConnect internal ledger balance, not the raw balance returned by the M-Pesa business account.
- A successful, verified bill payment creates one immutable advocate earnings credit equal to 90% of gross.
- An advocate requests a withdrawal rather than receiving an automatic payout per bill.
- The requested receive amount plus the official B2C charge cannot exceed the available balance.
- The minimum withdrawal amount is KES 100.
- Creating a payout request atomically deducts/reserves the requested receive amount plus the B2C charge from available balance before calling B2C.
- A successful B2C result leaves the amount deducted and records the payout as successful.
- A failed or timed-out payout creates a compensating release entry so the funds become available again after final reconciliation.
- Payout requests are whole KES amounts. Any fractional balance remains available until it can be combined into a whole-KES withdrawal.
- The payout phone defaults to the advocate's `User.phone` and remains editable in the payout form. The backend normalizes and validates the submitted number, and the confirmation step shows the final masked destination before submission.

## User Experience

### Advocate case detail

In `components/advocate/cases/CaseDetail.tsx`:

- Add `Case Bills` next to `Edit Case` in the top-right header action area.
- `Case Bills` opens an advocate case-bills modal.
- The modal lists every bill for the case with:
  - Amount.
  - Description.
  - Status (`Pending` or `Paid`).
  - Creation date.
  - Paid date and masked M-Pesa receipt when paid.
- Add `Bill Client` beside the existing `Chat` and `Close Case` actions.
- Hide or disable `Bill Client` when no client is assigned.
- Hide or disable `Bill Client` when the case is closed.
- `Bill Client` opens a modal containing:
  - Amount in KES.
  - Description.
  - Client and case summary for confirmation.
  - Submit and cancel actions.
- On success, close the creation modal, show confirmation, and refresh the case-bills query.
- Prevent double submission while creation is pending.

Suggested new components:

- `components/advocate/cases/BillClientModal.tsx`
- `components/advocate/cases/AdvocateCaseBillsModal.tsx`

### Client case detail and bills page

In `components/client/cases/CaseDetail.tsx`:

- Add `Case Bills` in the top-right of the case details header.
- The button navigates to `/client/cases/[id]/bills`.

The new bills page lists each bill with:

- Amount.
- Description.
- Creation date.
- Status.
- A `Pay` button when pending.
- A disabled/display-only `Paid` button or badge when paid.

Selecting `Pay` opens a payment-options modal. Version one shows one prominent M-Pesa option with an approved locally stored logo asset and accessible text. Selecting M-Pesa opens the STK confirmation modal with:

- Bill principal and description.
- Estimated Safaricom customer PayBill charge.
- Estimated total M-Pesa wallet debit; the STK request itself contains only the bill principal.
- `Enter number to be prompted` phone input.
- The current client profile phone prefilled when available.
- An editable phone field.
- Submit and cancel actions.

After submission, the client sees durable states rather than an immediate paid result:

- `Sending prompt...`
- `Prompt sent. Complete payment on your phone.`
- `Payment processing...`
- `Payment successful.`
- `Payment cancelled, failed, or timed out. Try again.`

The page polls a backend payment-status endpoint for a bounded period and stops when the attempt reaches a terminal state. A refresh must recover the current status from PostgreSQL.

Suggested new route/components:

- `app/client/cases/[id]/bills/page.tsx`
- `components/client/billing/CaseBillsPage.tsx`
- `components/client/billing/PaymentOptionsModal.tsx`
- `components/client/billing/MpesaPaymentModal.tsx`

### Advocate balance and withdrawal

Add an advocate balance card to the advocate dashboard in the billing phase that introduces payouts. It shows:

- Available balance.
- Payout currently processing.
- Total earned.
- A `Withdraw via M-Pesa` action.

Add a dedicated `/advocate/billing` page that repeats the available-balance summary and displays earnings history, withdrawals in progress, and payout history. The withdrawal modal is available from this page and may also be launched from the dashboard balance card.

The withdrawal modal shows the amount to receive and payout number, defaults the number from the advocate profile, keeps it editable, and clearly labels the operation as sandbox/test. A confirmation step shows the receive amount, advocate-recovered B2C charge, total balance deduction, and masked final destination. It also explains that later agent cash-withdrawal charges are separate. Payout history shows `Processing`, `Paid`, or `Failed`.

Suggested components:

- `components/advocate/billing/AdvocateBalanceCard.tsx`
- `components/advocate/billing/WithdrawMpesaModal.tsx`
- `components/advocate/billing/PayoutHistory.tsx`
- `app/advocate/billing/page.tsx`
- `components/advocate/billing/AdvocateBillingPage.tsx`

## Data Model

Implementation should add a new Flyway migration using the next unused version at implementation time. With the current repository state, the expected filename is:

```txt
V2__add_case_billing_and_mpesa.sql
```

Do not edit `V1__initial_schema.sql` for an already-initialized local or hosted database.

### `case_bills`

| Column | Type | Rules |
| --- | --- | --- |
| `id` | `varchar(255)` | Java-generated UUID primary key |
| `case_id` | `varchar(255)` | Required FK to `legal_cases` |
| `client_id` | `varchar(255)` | Required FK to `users` |
| `advocate_id` | `varchar(255)` | Required FK to `users` |
| `amount` | `numeric(19,2)` | Required, whole KES and at least 1,000 |
| `currency` | `varchar(3)` | Required, `KES` |
| `description` | `text` | Required, normalized, bounded by application validation |
| `status` | `varchar(32)` | Required, `PENDING` or `PAID` |
| `created_at` | `timestamp with time zone` | Required |
| `paid_at` | `timestamp with time zone` | Nullable |

The client and advocate ids are copied from the case by the backend when the bill is created. The request body must not be allowed to choose either participant.

Indexes:

- `(case_id, created_at DESC)`
- `(client_id, status, created_at DESC)`
- `(advocate_id, status, created_at DESC)`

### `mpesa_payment_attempts`

One bill can have multiple failed or timed-out attempts, but only one successful attempt.

| Column | Type | Rules |
| --- | --- | --- |
| `id` | `varchar(255)` | Java-generated UUID primary key |
| `bill_id` | `varchar(255)` | Required FK to `case_bills` |
| `client_id` | `varchar(255)` | Required FK to `users` |
| `provider` | `varchar(32)` | Required, `MPESA` |
| `status` | `varchar(32)` | `CREATED`, `SUBMITTED`, `SUCCESSFUL`, `FAILED`, `CANCELLED`, `TIMED_OUT` |
| `bill_principal_amount` | `numeric(19,2)` | Server snapshot of bill amount |
| `client_collection_charge_amount` | `numeric(19,2)` | Backend-calculated official customer PayBill charge snapshot |
| `estimated_client_total_debit_amount` | `numeric(19,2)` | Principal plus PayBill charge, for disclosure/audit |
| `requested_amount` | `numeric(19,2)` | Principal submitted as the STK `Amount` |
| `tariff_version` | `varchar(64)` | Required tariff schedule identifier used for the snapshot |
| `phone_number` | `varchar(32)` | Normalized `254...` number; never returned unmasked to other users |
| `merchant_request_id` | `varchar(255)` | Nullable, unique when present |
| `checkout_request_id` | `varchar(255)` | Nullable, unique when present |
| `mpesa_receipt_number` | `varchar(255)` | Nullable, unique when present |
| `provider_result_code` | `varchar(64)` | Nullable |
| `provider_result_description` | `varchar(512)` | Nullable, sanitized |
| `initiated_at` | `timestamp with time zone` | Required |
| `completed_at` | `timestamp with time zone` | Nullable |
| `last_reconciled_at` | `timestamp with time zone` | Nullable |

Do not persist access tokens, passkeys, security credentials, M-Pesa PINs, or full unfiltered callback bodies. Application logs must mask phone numbers and credentials.

Database constraints/indexes should prevent:

- More than one successful payment attempt per bill.
- Duplicate checkout request ids.
- Duplicate M-Pesa receipt numbers.
- More than one active attempt for a bill at the same time, using a transaction/lock and, where suitable, a PostgreSQL partial unique index.
- A requested STK amount that does not equal `bill_principal_amount`.
- An estimated client debit that does not equal `bill_principal_amount + client_collection_charge_amount`.

### `payment_allocations`

One immutable allocation is created for each successful payment.

| Column | Type | Rules |
| --- | --- | --- |
| `id` | `varchar(255)` | Java-generated UUID primary key |
| `payment_attempt_id` | `varchar(255)` | Required unique FK |
| `bill_id` | `varchar(255)` | Required unique FK |
| `advocate_id` | `varchar(255)` | Required FK |
| `gross_amount` | `numeric(19,2)` | Required |
| `platform_fee_bps` | `integer` | Required; initially `1000` |
| `platform_fee_amount` | `numeric(19,2)` | Required |
| `advocate_net_amount` | `numeric(19,2)` | Required |
| `created_at` | `timestamp with time zone` | Required |

A constraint must ensure `platform_fee_amount + advocate_net_amount = gross_amount`. Provider charges are not part of the sandbox allocation model and must not be silently deducted from either share.

### `advocate_ledger_entries`

This is an append-only ledger. Existing entries are never updated or deleted.

| Column | Type | Rules |
| --- | --- | --- |
| `id` | `varchar(255)` | Java-generated UUID primary key |
| `advocate_id` | `varchar(255)` | Required FK |
| `entry_type` | `varchar(32)` | `EARNING_CREDIT`, `PAYOUT_DEBIT`, `PAYOUT_RELEASE`, future adjustment types |
| `amount` | `numeric(19,2)` | Required signed amount; credit positive, debit negative |
| `payment_allocation_id` | `varchar(255)` | Nullable unique FK for earning credits |
| `payout_id` | `varchar(255)` | Nullable FK for payout debit/release |
| `created_at` | `timestamp with time zone` | Required |
| `description` | `varchar(255)` | Required audit description |

Available balance is the sum of ledger entry amounts for the authenticated advocate. The service must never accept an advocate id from the browser when calculating it.

### `advocate_payouts`

| Column | Type | Rules |
| --- | --- | --- |
| `id` | `varchar(255)` | Java-generated UUID primary key |
| `advocate_id` | `varchar(255)` | Required FK |
| `amount` | `numeric(19,2)` | Required amount the advocate receives; whole KES and at least 100 |
| `advocate_b2c_charge_amount` | `numeric(19,2)` | Required official B2C charge recovered from advocate balance |
| `wallet_debit_amount` | `numeric(19,2)` | Required; receive amount plus B2C charge |
| `tariff_version` | `varchar(64)` | Required tariff schedule identifier used for the snapshot |
| `phone_number` | `varchar(32)` | Required normalized `254...` destination |
| `status` | `varchar(32)` | `REQUESTED`, `SUBMITTED`, `SUCCESSFUL`, `FAILED`, `TIMED_OUT` |
| `conversation_id` | `varchar(255)` | Nullable unique provider id |
| `originator_conversation_id` | `varchar(255)` | Nullable unique provider id |
| `transaction_id` | `varchar(255)` | Nullable unique M-Pesa transaction id |
| `provider_result_code` | `varchar(64)` | Nullable |
| `provider_result_description` | `varchar(512)` | Nullable, sanitized |
| `requested_at` | `timestamp with time zone` | Required |
| `completed_at` | `timestamp with time zone` | Nullable |

Creating the payout and its `PAYOUT_DEBIT` ledger entry for the full `wallet_debit_amount` must occur in one database transaction under an advocate-level lock. The B2C request sends the advocate receive `amount`. Failure compensation releases the same full wallet debit through one unique `PAYOUT_RELEASE` entry.

A constraint must ensure `wallet_debit_amount = amount + advocate_b2c_charge_amount`.

## Backend Structure

Use the project's existing controller/service/repository separation. Suggested additions:

```txt
controller/
  BillingController.java
  MpesaCallbackController.java
  AdvocateWalletController.java
dto/
  CreateCaseBillRequest.java
  CaseBillResponse.java
  InitiateMpesaPaymentRequest.java
  PaymentAttemptResponse.java
  AdvocateBalanceResponse.java
  CreatePayoutRequest.java
  AdvocatePayoutResponse.java
model/
  CaseBill.java
  BillStatus.java
  MpesaPaymentAttempt.java
  PaymentAttemptStatus.java
  PaymentAllocation.java
  AdvocateLedgerEntry.java
  LedgerEntryType.java
  AdvocatePayout.java
  PayoutStatus.java
repository/
  CaseBillRepository.java
  MpesaPaymentAttemptRepository.java
  PaymentAllocationRepository.java
  AdvocateLedgerEntryRepository.java
  AdvocatePayoutRepository.java
service/
  BillingService.java
  MpesaClient.java
  MpesaPaymentService.java
  AdvocateWalletService.java
  MpesaPayoutService.java
```

Provider JSON classes should be separate from LawConnect public DTOs so Daraja payload changes do not become frontend contracts.

## API Contracts

All normal endpoints require JWT authentication. Error responses should use structured, production-safe codes/messages rather than exposing raw provider or Java exception text.

### Create a bill

```http
POST /cases/{caseId}/bills
Role: ADVOCATE
Idempotency-Key: <client-generated UUID>
Content-Type: application/json

{
  "amount": 5000,
  "description": "Legal consultation and case preparation"
}
```

The server loads the case, verifies advocate ownership, verifies the case is open and has a client, and copies the client/advocate relationships from the case.

### List case bills

```http
GET /cases/{caseId}/bills
Role: assigned ADVOCATE or assigned CLIENT
```

The response uses DTOs and must not serialize JPA user/entity graphs.

Example response item:

```json
{
  "id": "uuid",
  "caseId": "uuid",
  "amount": 5000.00,
  "currency": "KES",
  "description": "Legal consultation and case preparation",
  "status": "PENDING",
  "createdAt": "2026-08-04T12:00:00Z",
  "paidAt": null,
  "receiptNumberMasked": null
}
```

### Initiate M-Pesa payment

```http
POST /bills/{billId}/payments/mpesa
Role: CLIENT
Idempotency-Key: <client-generated UUID>
Content-Type: application/json

{
  "phoneNumber": "0712345678"
}
```

The server must:

1. Load and lock the bill.
2. Verify the authenticated user is the bill's client.
3. Reject an already-paid bill.
4. Reject or return the existing active attempt if one is still in progress.
5. Normalize and validate the number to Kenyan international form such as `254712345678` or `2541...`.
6. Read the bill principal from the bill, not from the request.
7. Calculate the official customer PayBill charge from the backend-controlled tariff schedule for disclosure.
8. Persist the principal, PayBill charge, estimated total customer debit, tariff version, and STK amount on the attempt before making the provider call.
9. Obtain/cache a Daraja OAuth access token server-side.
10. Submit only the bill principal through M-Pesa Express/STK Push using the sandbox shortcode/passkey; Safaricom applies the customer PayBill charge separately.
11. Persist `MerchantRequestID`, `CheckoutRequestID`, and provider acknowledgement.
12. Return HTTP `202 Accepted` with LawConnect's payment-attempt id, principal, estimated Safaricom charge, estimated total M-Pesa debit, tariff version, and processing status.

### Get payment-attempt status

```http
GET /bills/{billId}/payments/{attemptId}
Role: bill CLIENT or case ADVOCATE
```

The browser polls this LawConnect endpoint; it does not query Safaricom directly.

### STK callback

```http
POST /payments/mpesa/stk-callback/{unguessableEnvironmentToken}
Public provider callback
```

The endpoint must be allowed by Spring Security without JWT but handled as an untrusted internet endpoint. It must:

- Return a prompt HTTP response after safe processing.
- Locate the attempt by provider identifiers.
- Be idempotent for duplicate callbacks.
- Verify the callback amount matches the persisted total requested amount.
- Verify the attempt belongs to the expected bill and is not already terminal in a conflicting state.
- Require a unique receipt number for success.
- Mark payment attempt successful, mark bill paid, create the allocation, and create the advocate earnings ledger entry in one database transaction.
- Never accept a browser call as proof of payment.
- Record safe audit metadata while masking phone numbers and excluding secrets.

Because a secret path is not equivalent to a cryptographic signature, pending/ambiguous attempts must also be reconcilable through the M-Pesa Express status-query API. The implementation must follow the exact Daraja callback/authentication behavior available to the configured product at implementation time.

### Advocate balance

```http
GET /advocate/wallet
Role: ADVOCATE
```

Example:

```json
{
  "currency": "KES",
  "availableBalance": 4500.00,
  "processingPayoutAmount": 0.00,
  "totalEarned": 4500.00
}
```

### Request payout

```http
POST /advocate/payouts
Role: ADVOCATE
Idempotency-Key: <client-generated UUID>
Content-Type: application/json

{
  "amount": 4000,
  "phoneNumber": "0712345678"
}
```

The requested `amount` is the amount the advocate will receive. The backend calculates the official B2C charge, verifies `amount + charge` does not exceed available balance, and reserves that full wallet debit before submitting only the receive amount through B2C. It returns `202 Accepted` with the payout id, receive amount, B2C charge, total wallet debit, tariff version, and processing status.

### List payouts

```http
GET /advocate/payouts
Role: ADVOCATE
```

### B2C result and timeout callbacks

```http
POST /payments/mpesa/b2c-result/{unguessableEnvironmentToken}
POST /payments/mpesa/b2c-timeout/{unguessableEnvironmentToken}
Public provider callbacks
```

Callbacks are idempotent. Success finalizes the payout. A definitive failure creates exactly one compensating `PAYOUT_RELEASE`. A timeout remains subject to provider status reconciliation before funds are released, because a late success must not create a double payout.

## M-Pesa Sandbox Integration

### Provider operations

The backend integration uses:

- Daraja OAuth client-credentials token generation.
- M-Pesa Express/STK Push for client-to-LawConnect collection.
- M-Pesa Express status query for reconciliation.
- B2C for LawConnect-to-advocate sandbox payout.
- B2C result and queue-timeout callbacks.

Daraja operations are asynchronous. A synchronous provider `ResponseCode` acknowledging a request means it was accepted for processing; it does not prove money moved.

### Sandbox limitation

Daraja describes its sandbox as a simulation environment. The implementation and UI must therefore not promise that an arbitrary real phone will receive a genuine prompt or that funds moved. A physical handset prompt is a production/go-live validation unless the current Daraja sandbox explicitly supports that test scenario for the configured app and test number.

### Callback reachability

Safaricom cannot call a backend URL bound only to `localhost`. The approved environment strategy is:

- Local Spring Boot uses outbound M-Pesa Express status queries to confirm local STK attempts.
- The public Render Spring Boot service receives STK and B2C sandbox callbacks over its stable HTTPS URL.
- Render continues using `MPESA_ENVIRONMENT=sandbox`, the sandbox base URL, and sandbox credentials. Deploying to Render does not imply live M-Pesa.
- Full B2C end-to-end tests run on Render because B2C result/timeout handling depends on public callbacks.
- Local B2C development uses mocked provider responses and callback replay tests rather than initiating real sandbox payouts tied to the local database.

Local and Render databases remain independent. A payment attempt created locally is finalized locally by status query; a payment attempt created on Render is finalized in Render's database by callback or reconciliation.

### Local STK callback handling

Daraja still requires a public callback URL in an STK request. For an STK attempt initiated locally, use the Render sandbox callback URL:

```txt
https://<lawconnect-render-sandbox-host>/payments/mpesa/stk-callback/{sandboxToken}
```

Because the corresponding attempt exists only in the local database, the Render callback handler will not find it. The handler must acknowledge an unknown sandbox `CheckoutRequestID` safely, record only minimal masked audit information, and make no bill, payment, allocation, or ledger change. The local backend independently queries M-Pesa Express status using its persisted `CheckoutRequestID` and applies the same transactional success rules used by callback processing.

When the attempt was initiated by Render, the identifier exists in the Render database and the same endpoint performs the normal idempotent callback completion flow. Environment-specific audit fields should distinguish `UNKNOWN_LOCAL_ATTEMPT` from malformed or conflicting callbacks.

The local status-query process must:

- Poll only for a bounded period with backoff.
- Persist the last query time and result.
- Apply the same amount, phone, receipt uniqueness, idempotency, allocation, and ledger validation as a successful callback.
- Stop after a terminal success/failure result.
- Leave ambiguous attempts for later reconciliation rather than marking them paid.
- Never let a browser response determine payment success.

### Configuration

Suggested backend-only environment variables:

```env
MPESA_ENVIRONMENT=sandbox
MPESA_BASE_URL=https://sandbox.safaricom.co.ke
MPESA_CONSUMER_KEY=...
MPESA_CONSUMER_SECRET=...
MPESA_STK_SHORTCODE=...
MPESA_STK_PASSKEY=...
MPESA_CALLBACK_BASE_URL=https://<lawconnect-render-sandbox-host>
MPESA_CALLBACK_TOKEN=high-entropy-random-value
MPESA_CONFIRMATION_MODE=STATUS_QUERY
MPESA_B2C_SHORTCODE=...
MPESA_B2C_INITIATOR_NAME=...
MPESA_B2C_SECURITY_CREDENTIAL=...
BILLING_PLATFORM_FEE_BPS=1000
BILLING_MIN_AMOUNT_KES=1000
BILLING_MIN_WITHDRAWAL_KES=100
MPESA_PAYBILL_TARIFF=BUSINESS_BOUQUET
MPESA_B2C_TARIFF=REGISTERED_USER_STANDARD
MPESA_TARIFF_VERSION=SAFARICOM_2026_08_VERIFIED
```

Requirements:

- No M-Pesa secret is prefixed with `NEXT_PUBLIC_`.
- Secrets are never committed to `.env` examples with real values.
- The base URL is selected from a controlled sandbox/live enum, not accepted from a request.
- Tariff bands/version are backend-controlled configuration or versioned reference data and are never accepted from the browser.
- Local configuration uses `MPESA_CONFIRMATION_MODE=STATUS_QUERY`; Render uses `MPESA_CONFIRMATION_MODE=CALLBACK_WITH_RECONCILIATION`.
- Both environments remain locked to `MPESA_ENVIRONMENT=sandbox` and `https://sandbox.safaricom.co.ke` for this implementation.
- Startup should fail clearly if billing is enabled but required sandbox configuration is missing.
- A feature flag such as `MPESA_ENABLED=false` should keep the integration disabled by default outside the intended sandbox environment.
- OAuth tokens are cached in memory until shortly before expiry and are never persisted in the database.
- HTTP calls use explicit connect/read timeouts and bounded retries only where retry safety is understood.

## Authorization and Security Requirements

- Fix case-detail participant authorization before building bill screens:
  - Assigned advocate may read the case.
  - Assigned client may read the case.
  - Admin access, if desired, must be explicit.
  - Other authenticated users receive `403` or non-enumerating `404` according to the project's chosen error policy.
- Only the assigned advocate creates bills.
- Only the assigned client initiates payment for a bill.
- Advocate/client ids and bill amounts are always derived from persisted records.
- Public callback endpoints are narrowly permitted; all other billing endpoints remain JWT-protected.
- Apply rate limits to payment initiation and payout requests.
- Apply idempotency keys to bill creation, payment initiation, and payout initiation.
- Validate amount boundaries and description length on the backend.
- Normalize phone numbers centrally and never log full numbers.
- Never collect or store the client's M-Pesa PIN.
- Never log OAuth tokens, consumer secrets, passkeys, security credentials, request passwords, or full callback payloads.
- Use response DTOs rather than returning billing entities directly.
- Audit bill creation, payment state changes, allocation creation, payout requests, and payout results.
- Use database transactions and row-level locking around payment completion and balance reservation.

## Idempotency and State Transitions

### Bill

```txt
PENDING -> PAID
```

Only the payment completion service can perform this transition.

### Payment attempt

```txt
CREATED -> SUBMITTED -> SUCCESSFUL
                     -> FAILED
                     -> CANCELLED
                     -> TIMED_OUT
```

Ambiguous/time-out states are reconciled before another attempt is allowed when double collection is possible.

### Payout

```txt
REQUESTED -> SUBMITTED -> SUCCESSFUL
                       -> FAILED -> balance released once
                       -> TIMED_OUT -> reconcile -> SUCCESSFUL or FAILED
```

Provider callbacks may be duplicated, delayed, or arrive out of order. Every transition must be safe under repetition and concurrency.

## Reconciliation and Recovery

- Add a scheduled reconciliation job for non-terminal STK attempts older than a configured threshold.
- Query M-Pesa Express status by `CheckoutRequestID` for attempts missing a callback.
- Add reconciliation for submitted/timeout B2C payouts before releasing funds.
- Keep retry counts and last reconciliation time.
- Never create a second earning credit for the same bill/payment.
- Never create both a successful payout and a released balance for the same final provider result.
- Surface stuck attempts/payouts in logs and metrics without leaking PII.
- A future admin finance console should handle manual investigation; direct database edits are not an operational workflow.

## Error Handling

Use typed domain/provider exceptions and safe error codes, for example:

- `CASE_NOT_BILLABLE`
- `CASE_CLIENT_REQUIRED`
- `BILL_ALREADY_PAID`
- `PAYMENT_ALREADY_PROCESSING`
- `INVALID_MPESA_PHONE`
- `MPESA_TEMPORARILY_UNAVAILABLE`
- `INSUFFICIENT_ADVOCATE_BALANCE`
- `PAYOUT_ALREADY_PROCESSING`

Do not return raw Daraja responses or `ex.getMessage()` to the frontend. Store only safe diagnostic details and correlation ids.

## Frontend Data Layer

Prefer a dedicated `client/store/api/billingApi.ts` injected into the existing `baseApi` rather than further expanding both `advocateApi.ts` and `clientApi.ts`.

Add tag types such as:

- `CaseBills`
- `PaymentAttempts`
- `AdvocateWallet`
- `AdvocatePayouts`

Invalidate/refetch narrowly after bill creation, payment completion, and payout transitions.

The frontend may poll LawConnect status endpoints, but provider access and secrets remain exclusively in the backend.

## Implementation Plan

### Phase 0: Decisions and sandbox provisioning

1. Review and approve this specification.
2. Create a Daraja sandbox application with the required M-Pesa Express and B2C products available.
3. Confirm the current Daraja request/response schemas, test credentials, sandbox phone behavior, B2C credential generation, and callback requirements in the authenticated portal.
4. Configure local STK confirmation through status query and configure the public Render service for sandbox callbacks and callback reconciliation.
5. Configure the approved KES 1,000 minimum bill and KES 100 minimum withdrawal.
6. Configure the verified Safaricom customer-pays PayBill Business Bouquet schedule and standard registered-user B2C schedule while keeping both charges outside the 10/90 bill allocation.
7. Add secret placeholders to documentation only; keep real values in local/deployment environment storage.

Acceptance gate: credentials and callbacks can be tested without changing application billing data.

### Phase 1: Case authorization and billing core

1. Add participant-aware `getCaseById` service/controller behavior.
2. Add the next Flyway migration with `case_bills` and billing indexes.
3. Add bill entity, enum, repository, DTOs, service, controller, validation, and ownership checks.
4. Add billing RTK Query endpoints.
5. Add advocate `Bill Client` and `Case Bills` modals.
6. Add the client `Case Bills` button and bills page.
7. Test multiple pending bills per case without M-Pesa.

Acceptance gate: advocates can create/list bills only for their cases and clients can list only their own bills.

### Phase 2: M-Pesa STK sandbox collection

1. Add `mpesa_payment_attempts` and provider configuration.
2. Implement OAuth token caching and the M-Pesa Express client.
3. Implement phone normalization and validation.
4. Implement idempotent payment initiation using the server-side bill principal as the STK amount and calculate the official customer PayBill charge separately for disclosure/audit.
5. Implement the public callback endpoint and transactional success handling.
6. Implement M-Pesa Express status reconciliation.
7. Add client payment-options and phone-entry modals.
8. Add bounded frontend status polling and retry UX.
9. Verify local attempts complete through status query while Render-initiated attempts complete through public sandbox callbacks.

Acceptance gate: a sandbox success marks exactly one bill paid; failures remain retryable and never create a false paid state.

### Phase 3: Fee allocation and advocate balance

1. Add `payment_allocations` and append-only `advocate_ledger_entries`.
2. Create the 10/90 allocation and earning credit in the same transaction that marks payment successful.
3. Add balance queries scoped to the authenticated advocate.
4. Add the advocate dashboard balance card.
5. Add the dedicated advocate billing page with balance and earnings history.
6. Test rounding, duplicate callbacks, concurrency, and aggregate balances.

Acceptance gate: every paid bill has one allocation and one 90% advocate credit; displayed balances reconcile to the ledger.

### Phase 4: Sandbox B2C advocate payouts

1. Add `advocate_payouts` and payout status transitions.
2. Implement atomic available-balance reservation for the advocate receive amount plus the official B2C charge.
3. Implement sandbox B2C submission.
4. Implement result and queue-timeout callbacks.
5. Implement status reconciliation before releasing ambiguous payouts.
6. Add withdrawal and payout-history UI.
7. Make the payout number prefilled from the advocate profile, editable, normalized, validated, and confirmed before submission.
8. Test successful, failed, duplicate, delayed, and timeout callbacks.
9. Run full sandbox B2C end-to-end testing on Render; keep local B2C provider calls mocked.

Acceptance gate: no advocate can withdraw more than available balance and no callback sequence can double-pay or double-release funds.

### Phase 5: Hardening and end-to-end validation

1. Add typed production-safe error handling.
2. Add rate limiting, audit events, masked structured logs, metrics, and alerts.
3. Run backend unit/integration tests and frontend lint/build.
4. Deploy the sandbox implementation to Render before starting M-Pesa end-to-end testing.
5. Verify Render uses only Daraja sandbox credentials, sandbox base URLs, and sandbox callback tokens.
6. Test STK callbacks and B2C result/timeout callbacks on Render first.
7. Configure the local backend to use the same Render STK callback URL, then test local STK completion through status queries.
8. Verify local backend, local frontend, and PostgreSQL state after each local stage.
9. Update `DEVELOPMENT_CONTEXT.md` only after the implemented architecture is verified.
10. Verify the environment matrix prevents live Daraja credentials or base URLs from being used in either local or Render configuration.

Acceptance gate: all automated and manual sandbox acceptance criteria pass before any production/go-live specification begins.

## Testing Strategy

### Backend unit tests

- Bill validation and advocate/case ownership.
- Client/bill ownership.
- Kenyan phone normalization for `07`, `01`, `254`, and `+254` inputs.
- Whole-KES amount validation.
- 10/90 `BigDecimal` allocation and rounding.
- Bill, attempt, payout, and ledger state transitions.
- Available-balance calculation.

### Backend integration tests

- Use PostgreSQL Testcontainers for Flyway/schema/repository behavior.
- Use a stub HTTP server such as WireMock or MockWebServer for OAuth, STK, query, and B2C responses.
- Do not make Daraja sandbox calls from the normal automated test suite.
- Verify method-level security with advocate, client, unrelated user, and unauthenticated requests.
- Verify duplicate and out-of-order callbacks.
- Verify simultaneous Pay clicks create one active attempt.
- Verify simultaneous withdrawal requests cannot overspend a balance.

### Frontend tests

- Advocate bill creation validation and loading state.
- Advocate modal list for multiple bills.
- Client bill page access and Pay/Paid states.
- Profile-phone prefill with editable input.
- Payment processing, success, failure, timeout, and retry states.
- Balance and payout views.

### Manual sandbox scenarios

1. Create advocate and client profiles with test phone numbers.
2. Create a linked case.
3. Create multiple bills and confirm both participants see the same values.
4. Initiate STK payment and confirm the STK request uses only the persisted bill principal while the official customer PayBill charge is separately snapshotted and displayed.
5. Process a sandbox success and confirm bill, payment, allocation, and ledger rows reconcile.
6. Replay the callback and confirm no duplicate credit.
7. Exercise cancel/fail/timeout and retry behavior.
8. Request a sandbox B2C payout and verify that the advocate receives the requested amount while the wallet reserves that amount plus the snapshotted official B2C charge.
9. Replay success/failure/timeout callbacks and confirm no double payout or release.
10. Confirm unrelated users cannot read or mutate case billing information.

## Acceptance Criteria

- An assigned advocate can create multiple bills for an open case with a client.
- An unrelated advocate cannot create or view those bills.
- The assigned client can view only bills tied to their cases.
- Advocate case detail shows `Case Bills` next to `Edit Case` and `Bill Client` beside Chat/Close actions.
- Client case detail shows `Case Bills` in the top-right and navigates to a case bills page.
- Every bill shows amount, description, and `Pending`/`Paid` status.
- A paid bill cannot be paid again.
- The M-Pesa input is prefilled from the client's current profile phone when present and remains editable.
- Phone numbers are normalized and validated on the backend.
- The browser never supplies the payable amount to the provider integration.
- The client sees bill principal, estimated official Safaricom PayBill charge, and estimated total M-Pesa debit before STK submission.
- The STK requested amount equals the bill principal; LawConnect does not add Safaricom's customer PayBill charge to the request amount.
- STK acknowledgement alone never marks a bill paid.
- A validated successful callback/reconciliation marks the bill paid exactly once.
- Each successful payment stores one unique M-Pesa receipt, one 10/90 allocation, and one advocate earnings credit.
- The advocate balance equals the append-only ledger sum and is not the M-Pesa business account balance.
- A payout request is rejected when the requested receive amount plus official B2C charge exceeds available balance.
- Bills below KES 1,000 and withdrawals below KES 100 are rejected by the backend.
- The payout form prefills the advocate profile number and permits a different valid number after confirmation.
- The client pays the official customer PayBill charge applied separately by Safaricom under the Business Bouquet tariff.
- The advocate's wallet pays/reimburses the official B2C charge on top of the requested receive amount.
- Any later cash withdrawal from an M-Pesa agent is outside LawConnect and charged directly by Safaricom to the advocate.
- Neither charge reduces LawConnect's 10% platform allocation or the advocate's 90% bill earning.
- B2C success, failure, timeout, duplicate, and out-of-order callbacks are idempotent.
- All provider behavior is sandbox-labelled and no production credentials are used.
- Local STK attempts are finalized by provider status query; Render STK attempts are finalized by public callbacks with status-query reconciliation.
- Full B2C end-to-end tests run on Render, while local B2C tests use mocks and callback replay.
- The deployed Render service remains explicitly connected to Daraja sandbox until a separate go-live specification is approved.
- M-Pesa secrets never reach the Next.js client, API responses, logs, or source control.
- Flyway applies the new migration and Hibernate validation passes on a fresh and an existing V1 database.
- Backend tests, frontend lint, and frontend production build pass.

## Implementation Authorization

Explicit implementation authorization was provided on 2026-08-06. Production/go-live authorization was not provided and remains governed by the separate follow-up specification below.

## Production Follow-Up Specification Required

A separate approved production/go-live specification is required after sandbox validation. It must cover Safaricom onboarding, live credentials, legal/compliance approval, fund safeguarding, provider charges, tax/receipts, refunds/reversals, disputes, fraud controls, verified payout destinations, reconciliation operations, observability, incident response, backup/restore, and staged deployment.

## References

- Safaricom Daraja Developer Portal: https://developer.safaricom.co.ke/
- Safaricom Daraja Business to Customer API page: https://developer.safaricom.co.ke/apis/BusinessToCustomer
- Safaricom PayBill Standard Tariff, including Business Bouquet customer-pays bands: https://www.safaricom.co.ke/images/Downloads/paybill-standard-tariff.pdf
- Safaricom M-Pesa B2C Payments to Registered Users tariff: https://www.safaricom.co.ke/images/Downloads/mpesa-b2c-registered-users.pdf
- Safaricom's published M-Pesa SDK reference, including asynchronous callbacks, STK Push, STK status query, and B2C: https://github.com/safaricom/mpesa-php-sdk
