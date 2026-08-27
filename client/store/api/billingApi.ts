import { baseApi } from './baseApi';

export type BillStatus = 'PENDING' | 'PAID';
export type PaymentStatus = 'CREATED' | 'SUBMITTED' | 'SUCCESSFUL' | 'FAILED' | 'CANCELLED' | 'TIMED_OUT';
export type PayoutStatus = 'REQUESTED' | 'SUBMITTED' | 'SUCCESSFUL' | 'FAILED' | 'TIMED_OUT';

export interface CaseBill { id: string; caseId: string; amount: number; currency: 'KES'; description: string; status: BillStatus; createdAt: string; paidAt: string | null; receiptNumberMasked: string | null; }
export interface PaymentQuote { billPrincipalAmount: number; clientCollectionChargeAmount: number; estimatedClientTotalDebitAmount: number; tariffVersion: string; profilePhone: string; }
export interface PaymentAttempt { id: string; billId: string; status: PaymentStatus; billPrincipalAmount: number; clientCollectionChargeAmount: number; estimatedClientTotalDebitAmount: number; tariffVersion: string; phoneNumberMasked: string; receiptNumberMasked: string | null; resultDescription: string | null; initiatedAt: string; completedAt: string | null; }
export interface AdvocateWallet { currency: 'KES'; availableBalance: number; processingPayoutAmount: number; totalEarned: number; profilePhone: string; }
export interface LedgerEntry { id: string; entryType: 'EARNING_CREDIT' | 'PAYOUT_DEBIT' | 'PAYOUT_RELEASE'; amount: number; description: string; createdAt: string; }
export interface PayoutQuote { amount: number; advocateB2cChargeAmount: number; walletDebitAmount: number; tariffVersion: string; }
export interface AdvocatePayout { id: string; amount: number; advocateB2cChargeAmount: number; walletDebitAmount: number; tariffVersion: string; phoneNumberMasked: string; status: PayoutStatus; transactionIdMasked: string | null; resultDescription: string | null; requestedAt: string; completedAt: string | null; }

export const billingApi = baseApi.injectEndpoints({
  endpoints: (builder) => ({
    getCaseBills: builder.query<CaseBill[], string>({ query: (caseId) => `/cases/${caseId}/bills`, providesTags: (_r, _e, id) => [{ type: 'CaseBills', id }] }),
    createCaseBill: builder.mutation<CaseBill, { caseId: string; amount: number; description: string; idempotencyKey: string }>({
      query: ({ caseId, idempotencyKey, ...body }) => ({ url: `/cases/${caseId}/bills`, method: 'POST', headers: { 'Idempotency-Key': idempotencyKey }, body }),
      invalidatesTags: (_r, _e, arg) => [{ type: 'CaseBills', id: arg.caseId }],
    }),
    getPaymentQuote: builder.query<PaymentQuote, string>({ query: (billId) => `/bills/${billId}/payments/mpesa/quote` }),
    initiateMpesaPayment: builder.mutation<PaymentAttempt, { billId: string; phoneNumber: string; idempotencyKey: string }>({
      query: ({ billId, idempotencyKey, phoneNumber }) => ({ url: `/bills/${billId}/payments/mpesa`, method: 'POST', headers: { 'Idempotency-Key': idempotencyKey }, body: { phoneNumber } }),
      invalidatesTags: (_r, _e, arg) => [{ type: 'PaymentAttempts', id: arg.billId }],
    }),
    getPaymentStatus: builder.query<PaymentAttempt, { billId: string; attemptId: string }>({
      query: ({ billId, attemptId }) => `/bills/${billId}/payments/${attemptId}`,
      providesTags: (_r, _e, arg) => [{ type: 'PaymentAttempts', id: arg.attemptId }],
    }),
    getLatestPayment: builder.query<PaymentAttempt, string>({ query: (billId) => `/bills/${billId}/payments/latest` }),
    getAdvocateWallet: builder.query<AdvocateWallet, void>({ query: () => '/advocate/wallet', providesTags: ['AdvocateWallet'] }),
    getAdvocateLedger: builder.query<LedgerEntry[], void>({ query: () => '/advocate/wallet/ledger', providesTags: ['AdvocateWallet'] }),
    getPayouts: builder.query<AdvocatePayout[], void>({ query: () => '/advocate/payouts', providesTags: ['AdvocatePayouts'] }),
    getPayoutQuote: builder.query<PayoutQuote, number>({ query: (amount) => ({ url: '/advocate/payouts/quote', params: { amount } }) }),
    createPayout: builder.mutation<AdvocatePayout, { amount: number; phoneNumber: string; idempotencyKey: string }>({
      query: ({ idempotencyKey, ...body }) => ({ url: '/advocate/payouts', method: 'POST', headers: { 'Idempotency-Key': idempotencyKey }, body }),
      invalidatesTags: ['AdvocateWallet', 'AdvocatePayouts'],
    }),
  }),
});

export const {
  useGetCaseBillsQuery, useCreateCaseBillMutation, useGetPaymentQuoteQuery,
  useInitiateMpesaPaymentMutation, useGetPaymentStatusQuery, useLazyGetPaymentStatusQuery, useGetLatestPaymentQuery, useGetAdvocateWalletQuery,
  useGetAdvocateLedgerQuery, useGetPayoutsQuery, useGetPayoutQuoteQuery, useCreatePayoutMutation,
} = billingApi;
