import Navbar from '@/components/Navbar'; import CaseBillsPage from '@/components/client/billing/CaseBillsPage';
export default async function BillsRoute({ params }: { params: Promise<{ id: string }> }) { const { id } = await params; return <><Navbar /><main className="min-h-screen bg-gray-50"><CaseBillsPage caseId={id} /></main></>; }
