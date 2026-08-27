'use client';

import { useState } from 'react';
import { useCreateCaseBillMutation } from '@/store/api/billingApi';
import type { LegalCase } from '@/store/api/advocateApi';
import { buildFullName } from '@/lib/user';

function message(error: unknown) {
  const value = error as { data?: { message?: string; error?: string } };
  return value?.data?.message || value?.data?.error || 'Unable to create the bill.';
}

export default function BillClientModal({ legalCase, onClose }: { legalCase: LegalCase; onClose: () => void }) {
  const [amount, setAmount] = useState(''); const [description, setDescription] = useState(''); const [error, setError] = useState('');
  const [createBill, { isLoading }] = useCreateCaseBillMutation();
  const submit = async (event: React.FormEvent) => {
    event.preventDefault(); setError(''); const numeric = Number(amount);
    if (!Number.isInteger(numeric) || numeric < 1000) { setError('Enter a whole KES amount of at least 1,000.'); return; }
    if (!description.trim()) { setError('Enter a bill description.'); return; }
    try { await createBill({ caseId: legalCase.id, amount: numeric, description: description.trim(), idempotencyKey: crypto.randomUUID() }).unwrap(); onClose(); }
    catch (value) { setError(message(value)); }
  };
  return <div className="fixed inset-0 z-[70] flex items-center justify-center bg-black/50 p-4" role="dialog" aria-modal="true" aria-labelledby="bill-client-title">
    <form onSubmit={submit} className="w-full max-w-lg rounded-2xl bg-white p-6 shadow-2xl">
      <h2 id="bill-client-title" className="text-xl font-bold text-[#8B0000]" style={{ fontFamily: 'Georgia, serif' }}>Bill Client</h2>
      <p className="mt-2 text-sm text-gray-500">{legalCase.caseName} · {legalCase.client ? buildFullName(legalCase.client) : 'No client assigned'}</p>
      <label className="mt-5 block text-sm font-semibold text-gray-700">Amount (KES)
        <input autoFocus type="number" min="1000" step="1" value={amount} onChange={(e) => setAmount(e.target.value)} className="mt-2 w-full rounded-xl border border-gray-300 px-4 py-3 outline-none focus:border-[#8B0000]" />
      </label>
      <label className="mt-4 block text-sm font-semibold text-gray-700">Description
        <textarea maxLength={1000} rows={4} value={description} onChange={(e) => setDescription(e.target.value)} className="mt-2 w-full rounded-xl border border-gray-300 px-4 py-3 outline-none focus:border-[#8B0000]" />
      </label>
      {error && <p className="mt-3 text-sm text-red-600" role="alert">{error}</p>}
      <div className="mt-6 flex justify-end gap-3"><button type="button" onClick={onClose} disabled={isLoading} className="rounded-xl px-4 py-2 text-gray-600">Cancel</button><button disabled={isLoading} className="rounded-xl bg-[#8B0000] px-5 py-2 font-semibold text-white disabled:opacity-60">{isLoading ? 'Creating...' : 'Create Bill'}</button></div>
    </form>
  </div>;
}
