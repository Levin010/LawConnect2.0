'use client';

import Image from 'next/image';
import type { CaseBill } from '@/store/api/billingApi';

export default function PaymentOptionsModal({ bill, onMpesa, onClose }: { bill: CaseBill; onMpesa: () => void; onClose: () => void }) {
  return <div className="fixed inset-0 z-[70] flex items-center justify-center bg-black/50 p-4" role="dialog" aria-modal="true" aria-labelledby="payment-options-title">
    <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-2xl"><div className="flex justify-between"><div><h2 id="payment-options-title" className="text-xl font-bold text-[#8B0000]">Pay KES {bill.amount.toLocaleString('en-KE')}</h2><p className="mt-1 text-sm text-gray-500">Choose a sandbox payment option</p></div><button onClick={onClose} className="text-2xl text-gray-500" aria-label="Close">×</button></div>
      <button onClick={onMpesa} className="mt-6 flex w-full items-center gap-4 rounded-2xl border-2 border-green-600 p-4 text-left transition hover:bg-green-50"><Image src="/images/mpesa-logo.svg" alt="M-Pesa" width={120} height={40} /><span><strong className="block text-gray-900">M-Pesa Express</strong><span className="text-xs text-gray-500">Daraja sandbox / test only</span></span></button>
    </div>
  </div>;
}
