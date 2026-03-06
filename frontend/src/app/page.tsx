'use client';
import AttackPathGraph from '@/components/AttackPathGraph';
import Link from 'next/link';

export default function Home() {
  return (
    <div className="space-y-8">
      <div className="flex justify-between items-center">
        <div>
          <h1 className="text-3xl font-bold text-white">ASM Dashboard</h1>
          <p className="text-gray-400">Genel saldırı yüzeyi ve risk analizi özeti</p>
        </div>
        <Link
          href="/domains"
          className="bg-blue-600 hover:bg-blue-700 text-white px-6 py-2.5 rounded-xl font-bold transition-all"
        >
          Varlıkları Yönet
        </Link>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
        <div className="lg:col-span-2">
          <AttackPathGraph />
        </div>
        <div className="space-y-6">
          <div className="glass-card p-6">
            <h3 className="text-gray-400 text-sm font-bold uppercase tracking-wider mb-2">Genel Risk Skoru</h3>
            <div className="text-5xl font-black text-blue-500">88</div>
            <p className="text-xs text-gray-500 mt-2">Son 24 saat içinde %2 iyileşme</p>
          </div>
          <div className="glass-card p-6 border-l-4 border-red-500">
            <h3 className="text-gray-400 text-sm font-bold uppercase tracking-wider mb-2">Kritik Bulgular</h3>
            <div className="text-4xl font-black text-white">3</div>
            <p className="text-xs text-red-400 mt-2">Derhal müdahale önerilir</p>
          </div>
        </div>
      </div>
    </div>
  );
}
