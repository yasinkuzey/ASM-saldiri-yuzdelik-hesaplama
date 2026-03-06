'use client';
import { useState, useEffect } from 'react';
import { api } from '@/lib/api';
import Link from 'next/link';
import { useParams } from 'next/navigation';

interface Finding {
  id: number;
  severity: string;
  findingType: string;
  title: string;
  evidence?: string;
  recommendation?: string;
  createdAt: string;
}

interface DiffSummary {
  newFindings: string[];
  resolvedFindings: string[];
}

interface ScanDetail {
  id: number;
  domainId: number;
  hostname: string;
  status: string;
  createdAt: string;
  startedAt?: string;
  finishedAt?: string;
  score: number;
  findings: Finding[];
  diff?: DiffSummary;
  error?: string;
}

const severityConfig: Record<string, { label: string; color: string; bg: string; border: string; order: number }> = {
  CRITICAL: { label: 'KRİTİK', color: 'text-red-400', bg: 'bg-red-500/10', border: 'border-red-500/20', order: 0 },
  HIGH: { label: 'YÜKSEK', color: 'text-orange-400', bg: 'bg-orange-500/10', border: 'border-orange-500/20', order: 1 },
  MEDIUM: { label: 'ORTA', color: 'text-yellow-400', bg: 'bg-yellow-500/10', border: 'border-yellow-500/20', order: 2 },
  LOW: { label: 'DÜŞÜK', color: 'text-blue-400', bg: 'bg-blue-500/10', border: 'border-blue-500/20', order: 3 },
};

const scoreColor = (s: number) =>
  s >= 80 ? 'text-green-400' : s >= 50 ? 'text-yellow-400' : 'text-red-400';

export default function ScanDetailPage() {
  const params = useParams();
  const scanId = Number(params.scanId);

  const [scan, setScan] = useState<ScanDetail | null>(null);
  const [filter, setFilter] = useState<string>('HEPSİ');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const load = async () => {
      setLoading(true);
      try {
        const data = await api.getScan(scanId);
        setScan(data);
      } catch (e: any) {
        setError(e.message);
      } finally {
        setLoading(false);
      }
    };
    load();
  }, [scanId]);

  const filteredFindings = scan?.findings.filter(f =>
    filter === 'HEPSİ' || f.severity === filter
  ).sort((a, b) =>
    (severityConfig[a.severity]?.order ?? 9) - (severityConfig[b.severity]?.order ?? 9)
  ) ?? [];

  const counts = scan?.findings.reduce((acc, f) => {
    acc[f.severity] = (acc[f.severity] || 0) + 1;
    return acc;
  }, {} as Record<string, number>) ?? {};

  if (loading) return (
    <div className="max-w-6xl mx-auto py-10 px-4 animate-pulse space-y-8">
      <div className="h-6 bg-gray-800 w-1/3 rounded"></div>
      <div className="h-48 bg-gray-800 rounded-2xl w-full"></div>
      <div className="h-96 bg-gray-800 rounded-2xl w-full"></div>
    </div>
  );

  if (error) {
    return (
      <div className="max-w-6xl mx-auto py-10 px-4">
        <div className="bg-red-500/10 border border-red-500/20 rounded-2xl p-8 text-center">
          <div className="text-4xl mb-4">⚠</div>
          <h2 className="text-xl font-bold text-white mb-2">Tarama verileri yüklenemedi</h2>
          <p className="text-red-400 text-sm">{error}</p>
          <Link href="/domains" className="inline-block mt-6 text-gray-400 hover:text-white underline underline-offset-4 decoration-gray-700">Envantere Dön</Link>
        </div>
      </div>
    );
  }

  if (!scan) return null;

  return (
    <div className="max-w-6xl mx-auto py-10 px-4">
      {/* Breadcrumb */}
      <nav className="mb-8 flex items-center gap-2 text-sm">
        <Link href="/domains" className="text-gray-500 hover:text-white transition-colors">Envanter</Link>
        <span className="text-gray-700">/</span>
        <Link href={`/domains/${scan.domainId}`} className="text-gray-500 hover:text-white transition-colors font-mono">{scan.hostname}</Link>
        <span className="text-gray-700">/</span>
        <span className="text-blue-400 font-mono tracking-tight">TARAMA-{scan.id.toString().padStart(6, '0')}</span>
      </nav>

      {/* Header */}
      <div className="flex flex-col md:flex-row md:items-end justify-between mb-10 gap-6">
        <div>
          <h1 className="text-4xl font-extrabold text-white mb-2 tracking-tight">Tarama Raporu</h1>
          <p className="text-gray-400 text-lg font-mono">{scan.hostname}</p>
        </div>
        <div className="flex gap-4">
          {scan.status === 'DONE' && (
            <a
              href={api.getReportUrl(scan.id)}
              target="_blank"
              rel="noopener noreferrer"
              className="bg-gray-800 hover:bg-white hover:text-black text-white px-6 py-3 rounded-xl text-sm font-bold transition-all flex items-center gap-2 border border-gray-700"
            >
              📥 PDF RAPORU
            </a>
          )}
        </div>
      </div>

      {/* Summary Section */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 mb-10">
        {/* Score Card */}
        <div className="lg:col-span-4 glass-card p-8 flex flex-col items-center justify-center text-center relative overflow-hidden">
          <div className="absolute top-0 left-0 w-full h-1 bg-gradient-to-r from-transparent via-blue-500/20 to-transparent"></div>
          <div className="text-gray-500 text-[10px] font-black uppercase tracking-[0.2em] mb-4">Güvenlik Skoru</div>
          <div className={`text-7xl font-black mb-2 ${scoreColor(scan.score)}`}>
            {scan.score}
          </div>
          <div className="text-gray-500 font-bold text-sm tracking-tight mb-6">100 ÜZERİNDEN</div>
          <div className={`text-[10px] font-black px-4 py-1.5 rounded-full border shadow-sm mb-4 ${scan.score >= 80 ? 'bg-green-500/10 text-green-400 border-green-500/20' : scan.score >= 50 ? 'bg-yellow-500/10 text-yellow-400 border-yellow-500/20' : 'bg-red-500/10 text-red-400 border-red-500/20'}`}>
            {scan.score >= 80 ? 'KARARLI YAPILANDIRMA' : scan.score >= 50 ? 'UYARI: EKSİKLİKLER' : 'KRİTİK TEHDİTLER TESPİT EDİLDİ'}
          </div>
          <div className="text-[9px] text-gray-600 leading-tight space-y-1">
            <p>Puanlama Metodu: 100 baz puan üzerinden;</p>
            <p>Kritik: -25, Yüksek: -10, Orta: -4, Düşük: -1 ceza puanı.</p>
            <p>Varlık kritikliğine göre (Üretim: 1.5x) ağırlıklandırılır.</p>
          </div>
        </div>

        {/* Severity Breakdown */}
        <div className="lg:col-span-8 glass-card p-8">
          <div className="text-gray-500 text-[10px] font-black uppercase tracking-[0.2em] mb-6">Tehdit Dağılımı</div>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 h-full content-start">
            {(['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as const).map(sev => {
              const cfg = severityConfig[sev];
              const count = counts[sev] || 0;
              return (
                <div key={sev} className={`p-4 rounded-2xl border transition-all ${count > 0 ? `${cfg.bg} ${cfg.border}` : 'bg-transparent border-gray-800/50 opacity-40'}`}>
                  <div className={`text-2xl font-black ${cfg.color}`}>{count}</div>
                  <div className="text-[10px] font-bold text-gray-500 tracking-tighter uppercase">{cfg.label}</div>
                </div>
              );
            })}
          </div>

          {/* Delta Box */}
          {scan.diff && (scan.diff.newFindings.length > 0 || scan.diff.resolvedFindings.length > 0) && (
            <div className="mt-8 flex gap-4 overflow-x-auto pb-2 scrollbar-hide">
              {scan.diff.newFindings.length > 0 && (
                <div className="flex-shrink-0 bg-red-500/5 border border-red-500/10 px-4 py-2 rounded-xl flex items-center gap-2">
                  <span className="w-2 h-2 rounded-full bg-red-500 animate-pulse"></span>
                  <span className="text-[10px] font-black text-red-400 uppercase tracking-tighter">{scan.diff.newFindings.length} YENİ BULGU TESPİT EDİLDİ</span>
                </div>
              )}
              {scan.diff.resolvedFindings.length > 0 && (
                <div className="flex-shrink-0 bg-green-500/5 border border-green-500/10 px-4 py-2 rounded-xl flex items-center gap-2">
                  <span className="w-2 h-2 rounded-full bg-green-500 shadow-[0_0_8px_green]"></span>
                  <span className="text-[10px] font-black text-green-400 uppercase tracking-tighter">{scan.diff.resolvedFindings.length} BULGU GİDERİLDİ</span>
                </div>
              )}
            </div>
          )}
        </div>
      </div>

      {/* Findings Section */}
      <h2 className="text-xl font-bold text-white mb-2 px-2">Detaylı Bulgular</h2>
      <p className="text-gray-500 text-xs px-2 mb-6 max-w-2xl leading-relaxed">
        Bu bölüm, gerçekleştirilen güvenlik testlerinin teknik sonuçlarını içerir. Her bulgu, etkilenen sistem bileşeni, risk seviyesi ve çözüm önerisi ile birlikte sunulmaktadır.
      </p>

      <div className="glass-card overflow-hidden">
        <div className="px-8 py-6 border-b border-gray-800 flex items-center justify-between flex-wrap gap-4 bg-white/5">
          <div className="flex gap-2">
            {(['HEPSİ', 'CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as const).map(sev => (
              <button
                key={sev}
                onClick={() => setFilter(sev)}
                className={`text-[10px] font-black px-4 py-1.5 rounded-full border transition-all tracking-widest ${filter === sev
                  ? 'bg-blue-600 border-blue-500 text-white shadow-lg shadow-blue-900/40'
                  : 'border-gray-700 text-gray-500 hover:border-gray-500'
                  }`}
              >
                {sev === 'HEPSİ' ? 'HEPSİ' : severityConfig[sev as keyof typeof severityConfig]?.label || sev}
              </button>
            ))}
          </div>
          <div className="text-[10px] font-bold text-gray-500 tracking-tighter uppercase">
            {scan.findings.length} KAYIT ARASINDAN {filteredFindings.length} TANESİ GÖSTERİLİYOR
          </div>
        </div>

        {filteredFindings.length === 0 ? (
          <div className="px-8 py-20 text-center text-gray-600">
            {scan.findings.length === 0 ? '🏁 Temiz tarama sonucu. Herhangi bir zafiyet tespit edilmedi.' : 'Kriterlerinize uygun bulgu bulunamadı.'}
          </div>
        ) : (
          <div className="divide-y divide-gray-800/50">
            {filteredFindings.map(f => (
              <FindingItem key={f.id} f={f} />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function FindingItem({ f }: { f: Finding }) {
  const [open, setOpen] = useState(false);
  const cfg = severityConfig[f.severity] || severityConfig.LOW;

  return (
    <div className="transition-all hover:bg-white/[0.02]">
      <button
        onClick={() => setOpen(o => !o)}
        className="w-full text-left px-8 py-6 group"
      >
        <div className="flex items-start gap-4">
          <div className={`mt-1 h-3 w-3 rounded-full shrink-0 ${cfg.bg.replace('/10', '/100')}`}></div>
          <div className="flex-1">
            <div className="flex items-center gap-3 mb-1">
              <span className={`text-[10px] font-black tracking-widest uppercase ${cfg.color}`}>{f.severity}</span>
              <span className="text-gray-700 text-[10px] font-mono">/</span>
              <span className="text-gray-500 text-[10px] font-bold uppercase tracking-tighter">{f.findingType}</span>
            </div>
            <div className="text-gray-100 text-lg font-bold group-hover:text-blue-400 transition-colors uppercase tracking-tight">{f.title}</div>
          </div>
          <div className="mt-2 text-gray-700 group-hover:text-gray-300 transition-colors">
            {open ? (
              <svg xmlns="http://www.w3.org/2000/svg" className="h-5 w-5" viewBox="0 0 20 20" fill="currentColor">
                <path fillRule="evenodd" d="M14.707 12.707a1 1 0 01-1.414 0L10 9.414l-3.293 3.293a1 1 0 01-1.414-1.414l4-4a1 1 0 011.414 0l4 4a1 1 0 010 1.414z" clipRule="evenodd" />
              </svg>
            ) : (
              <svg xmlns="http://www.w3.org/2000/svg" className="h-5 w-5" viewBox="0 0 20 20" fill="currentColor">
                <path fillRule="evenodd" d="M5.293 7.293a1 1 0 011.414 0L10 10.586l3.293-3.293a1 1 0 111.414 1.414l-4 4a1 1 0 01-1.414 0l-4-4a1 1 0 010-1.414z" clipRule="evenodd" />
              </svg>
            )}
          </div>
        </div>
      </button>
      {open && (
        <div className="px-8 pb-8 pl-16 grid grid-cols-1 lg:grid-cols-2 gap-8 animate-in fade-in slide-in-from-top-2 duration-300">
          {f.evidence && (
            <div>
              <div className="text-gray-500 text-[10px] font-black uppercase tracking-wider mb-2">Teknik Kanıt (Evidence)</div>
              <div className="bg-black/50 border border-gray-800 rounded-xl p-4 font-mono text-[11px] text-blue-300/80 leading-relaxed whitespace-pre-wrap overflow-x-auto ring-1 ring-white/5">
                {f.evidence}
              </div>
            </div>
          )}
          {f.recommendation && (
            <div>
              <div className="text-gray-500 text-[10px] font-black uppercase tracking-wider mb-2">Güvenlik Önerisi (Recommendation)</div>
              <div className="text-gray-300 text-sm leading-relaxed border-l-2 border-blue-500/30 pl-4 py-1">
                {f.recommendation}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
