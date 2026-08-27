'use client';

import { useCallback, useState } from 'react';
import { useGetCaseBillsQuery, type CaseBill } from '@/store/api/billingApi';
import PaymentOptionsModal from './PaymentOptionsModal'; import MpesaPaymentModal from './MpesaPaymentModal';

const money = (value: number) => new Intl.NumberFormat('en-KE', { style: 'currency', currency: 'KES' }).format(value);
export default function CaseBillsPage({ caseId }: { caseId: string }) {
  const { data = [], isLoading, isError, refetch } = useGetCaseBillsQuery(caseId); const [selected, setSelected] = useState<CaseBill>(); const [mpesa, setMpesa] = useState(false);
  const terminal = useCallback(() => { refetch(); }, [refetch]);
  return <div className="mx-auto max-w-4xl px-6 py-10"><div><h1 className="text-2xl font-bold text-[#8B0000]" style={{ fontFamily: 'Georgia, serif' }}>Case Bills</h1><p className="mt-1 text-sm text-gray-500">Review and pay bills issued for this case.</p></div>
    {isLoading && <p className="py-16 text-center text-gray-500">Loading bills...</p>}{isError && <p className="py-16 text-center text-red-600">Unable to load these case bills.</p>}{!isLoading && !isError && data.length === 0 && <p className="mt-8 rounded-2xl bg-white p-10 text-center text-gray-500 shadow-sm">No bills have been issued.</p>}
    <div className="mt-6 space-y-4">{data.map((bill) => <article key={bill.id} className="rounded-2xl border border-gray-100 bg-white p-6 shadow-sm"><div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center"><div><p className="text-xl font-bold text-gray-900">{money(bill.amount)}</p><p className="mt-2 text-gray-600">{bill.description}</p><p className="mt-2 text-xs text-gray-400">Created {new Date(bill.createdAt).toLocaleDateString('en-KE')}{bill.receiptNumberMasked ? ` · Receipt ${bill.receiptNumberMasked}` : ''}</p></div>{bill.status === 'PENDING' ? <button onClick={() => { setSelected(bill); setMpesa(false); }} className="rounded-xl bg-[#8B0000] px-6 py-2.5 font-semibold text-white">Pay</button> : <span className="rounded-xl bg-green-100 px-6 py-2.5 text-center font-semibold text-green-700">Paid</span>}</div></article>)}</div>
    {selected && !mpesa && <PaymentOptionsModal bill={selected} onClose={() => setSelected(undefined)} onMpesa={() => setMpesa(true)} />}{selected && mpesa && <MpesaPaymentModal bill={selected} onClose={() => { setSelected(undefined); setMpesa(false); }} onTerminal={terminal} />}
  </div>;
}
