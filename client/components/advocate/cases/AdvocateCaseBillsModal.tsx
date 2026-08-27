'use client';

import { useGetCaseBillsQuery } from '@/store/api/billingApi';

const money = (value: number) => new Intl.NumberFormat('en-KE', { style: 'currency', currency: 'KES' }).format(value);
export default function AdvocateCaseBillsModal({ caseId, onClose }: { caseId: string; onClose: () => void }) {
  const { data = [], isLoading, isError } = useGetCaseBillsQuery(caseId);
  return <div className="fixed inset-0 z-[70] flex items-center justify-center bg-black/50 p-4" role="dialog" aria-modal="true" aria-labelledby="case-bills-title">
    <div className="max-h-[85vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl">
      <div className="flex items-center justify-between"><h2 id="case-bills-title" className="text-xl font-bold text-[#8B0000]" style={{ fontFamily: 'Georgia, serif' }}>Case Bills</h2><button onClick={onClose} className="rounded-lg px-3 py-1 text-2xl text-gray-500" aria-label="Close">×</button></div>
      {isLoading && <p className="py-10 text-center text-gray-500">Loading bills...</p>}
      {isError && <p className="py-10 text-center text-red-600">Unable to load bills.</p>}
      {!isLoading && !isError && data.length === 0 && <p className="py-10 text-center text-gray-500">No bills have been created for this case.</p>}
      <div className="mt-4 space-y-3">{data.map((bill) => <article key={bill.id} className="rounded-xl border border-gray-200 p-4">
        <div className="flex items-start justify-between gap-4"><div><p className="font-bold text-gray-900">{money(bill.amount)}</p><p className="mt-1 text-sm text-gray-600">{bill.description}</p></div><span className={`rounded-full px-3 py-1 text-xs font-semibold ${bill.status === 'PAID' ? 'bg-green-100 text-green-700' : 'bg-amber-100 text-amber-700'}`}>{bill.status === 'PAID' ? 'Paid' : 'Pending'}</span></div>
        <p className="mt-3 text-xs text-gray-400">Created {new Date(bill.createdAt).toLocaleString('en-KE')}{bill.paidAt ? ` · Paid ${new Date(bill.paidAt).toLocaleString('en-KE')}` : ''}{bill.receiptNumberMasked ? ` · Receipt ${bill.receiptNumberMasked}` : ''}</p>
      </article>)}</div>
    </div>
  </div>;
}
