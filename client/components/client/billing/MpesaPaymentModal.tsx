'use client';

import { useEffect, useState } from 'react';
import type { CaseBill, PaymentStatus } from '@/store/api/billingApi';
import { useGetLatestPaymentQuery, useGetPaymentQuoteQuery, useLazyGetPaymentStatusQuery, useInitiateMpesaPaymentMutation } from '@/store/api/billingApi';

const money = (value: number) => new Intl.NumberFormat('en-KE', { style: 'currency', currency: 'KES' }).format(value);
const terminal: PaymentStatus[] = ['SUCCESSFUL', 'FAILED', 'CANCELLED'];
function errorMessage(error: unknown) { const value = error as { data?: { message?: string; error?: string } }; return value?.data?.message || value?.data?.error || 'Unable to send the M-Pesa prompt.'; }

export default function MpesaPaymentModal({ bill, onClose, onTerminal }: { bill: CaseBill; onClose: () => void; onTerminal: () => void }) {
  const { data: quote, isLoading: quoteLoading } = useGetPaymentQuoteQuery(bill.id);
  const { data: latest } = useGetLatestPaymentQuery(bill.id);
  const [phone, setPhone] = useState(''); const [attemptId, setAttemptId] = useState<string>(); const [localError, setLocalError] = useState('');
  const [pollCount, setPollCount] = useState(0); const [pollExpired, setPollExpired] = useState(false);
  const [initiate, { isLoading: sending }] = useInitiateMpesaPaymentMutation();
  const recovered = latest && ['CREATED', 'SUBMITTED', 'TIMED_OUT'].includes(latest.status) ? latest : undefined;
  const effectiveAttemptId = attemptId || recovered?.id;
  const [fetchStatus, { data: status }] = useLazyGetPaymentStatusQuery();
  const resolvedPhone = phone || quote?.profilePhone || '';
  const displayStatus = status || recovered;
  useEffect(() => {
    if (!effectiveAttemptId || status && terminal.includes(status.status) || status?.status === 'TIMED_OUT' || pollCount >= 48) return;
    const timer = window.setTimeout(async () => { await fetchStatus({ billId: bill.id, attemptId: effectiveAttemptId }); setPollCount((count) => count + 1); }, pollCount === 0 ? 0 : 2500);
    return () => window.clearTimeout(timer);
  }, [bill.id, effectiveAttemptId, fetchStatus, pollCount, status]);
  useEffect(() => { if (status && terminal.includes(status.status)) onTerminal(); }, [status, onTerminal]);
  useEffect(() => { if (pollCount < 48 || !effectiveAttemptId || status && terminal.includes(status.status)) return; const timer = window.setTimeout(() => setPollExpired(true), 0); return () => window.clearTimeout(timer); }, [effectiveAttemptId, pollCount, status]);
  const submit = async () => { setLocalError(''); setPollExpired(false); setPollCount(0); try { const result = await initiate({ billId: bill.id, phoneNumber: resolvedPhone, idempotencyKey: crypto.randomUUID() }).unwrap(); setAttemptId(result.id); } catch (error) { setLocalError(errorMessage(error)); } };
  const stateText = sending ? 'Sending prompt...' : pollExpired ? 'Payment is still processing. Refresh this page later to recover its saved status.' : displayStatus?.status === 'SUBMITTED' || displayStatus?.status === 'CREATED' ? 'Prompt sent. Complete payment on your phone. Payment processing...' : displayStatus?.status === 'SUCCESSFUL' ? 'Payment successful.' : displayStatus?.status === 'CANCELLED' || displayStatus?.status === 'FAILED' ? 'Payment cancelled or failed. Try again.' : displayStatus?.status === 'TIMED_OUT' ? 'Payment is still being reconciled. Do not submit another payment yet.' : null;
  return <div className="fixed inset-0 z-[80] flex items-center justify-center bg-black/50 p-4" role="dialog" aria-modal="true" aria-labelledby="mpesa-title"><div className="max-h-[90vh] w-full max-w-lg overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl">
    <div className="flex justify-between"><div><h2 id="mpesa-title" className="text-xl font-bold text-[#8B0000]">Pay with M-Pesa</h2><p className="mt-1 text-xs font-semibold text-amber-700">SANDBOX TEST — no real-money promise</p></div><button onClick={onClose} className="text-2xl text-gray-500" aria-label="Close">×</button></div>
    <p className="mt-4 text-sm text-gray-600">{bill.description}</p>
    {quoteLoading ? <p className="mt-6 text-gray-500">Loading backend tariff quote...</p> : quote && <div className="mt-5 space-y-2 rounded-xl bg-gray-50 p-4 text-sm"><div className="flex justify-between"><span>Bill amount</span><strong>{money(quote.billPrincipalAmount)}</strong></div><div className="flex justify-between"><span>Estimated Safaricom PayBill charge</span><strong>{money(quote.clientCollectionChargeAmount)}</strong></div><div className="flex justify-between border-t pt-2"><span>Estimated total M-Pesa debit</span><strong>{money(quote.estimatedClientTotalDebitAmount)}</strong></div><p className="pt-1 text-xs text-gray-500">Official Safaricom estimate ({quote.tariffVersion}). The phone confirmation is authoritative. The STK request contains only the bill amount.</p></div>}
    {!effectiveAttemptId && <label className="mt-5 block text-sm font-semibold text-gray-700">Enter number to be prompted<input value={resolvedPhone} onChange={(e) => setPhone(e.target.value)} placeholder="0712345678" className="mt-2 w-full rounded-xl border border-gray-300 px-4 py-3 outline-none focus:border-[#8B0000]" /></label>}
    {localError && <p className="mt-4 text-sm text-red-600" role="alert">{localError}</p>}{stateText && <p className={`mt-5 rounded-xl p-4 text-sm font-semibold ${status?.status === 'SUCCESSFUL' ? 'bg-green-50 text-green-700' : status && ['FAILED','CANCELLED'].includes(status.status) ? 'bg-red-50 text-red-700' : 'bg-amber-50 text-amber-800'}`} aria-live="polite">{stateText}{status?.receiptNumberMasked ? ` Receipt ${status.receiptNumberMasked}` : ''}</p>}
    <div className="mt-6 flex justify-end gap-3"><button onClick={onClose} className="rounded-xl px-4 py-2 text-gray-600">Close</button>{!effectiveAttemptId && <button onClick={submit} disabled={sending || quoteLoading || !quote || !resolvedPhone.trim()} className="rounded-xl bg-green-700 px-5 py-2 font-semibold text-white disabled:opacity-60">{sending ? 'Sending...' : 'Send M-Pesa Prompt'}</button>}</div>
  </div></div>;
}
