'use client';
import { useState, useEffect, useCallback } from 'react';
import { api } from '@/lib/api';
import Link from 'next/link';
import { useParams } from 'next/navigation';

interface Scan {
  id: number;
  domainId: number;
  hostname: string;
  status: string;
  createdAt: string;
  finishedAt?: string;
  score: number;
  previousScore?: number;
  error?: string;
}

const statusConfig: Record<string, { label: string; class: string; animate?: boolean }> = {
  QUEUED: { label: 'Queued', class: 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20' },
  RUNNING: { label: 'Scanning', class: 'bg-blue-500/10 text-blue-400 border-blue-500/20', animate: true },
  DONE: { label: 'Finished', class: 'bg-green-500/10 text-green-400 border-green-500/20' },
  FAILED: { label: 'Failed', class: 'bg-red-500/10 text-red-400 border-red-500/20' },
};

const scoreColor = (s: number) =>
  s >= 80 ? 'text-green-400' : s >= 50 ? 'text-yellow-400' : 'text-red-400';

const getGrade = (score: number) => {
  if (score >= 90) return { grade: 'A', class: 'bg-green-500/10 text-green-400 border-green-500/20 shadow-[0_0_15px_rgba(34,197,94,0.2)]' };
  if (score >= 80) return { grade: 'B', class: 'bg-blue-500/10 text-blue-400 border-blue-500/20' };
  if (score >= 70) return { grade: 'C', class: 'bg-yellow-500/10 text-yellow-500 border-yellow-500/20' };
  if (score >= 60) return { grade: 'D', class: 'bg-orange-500/10 text-orange-500 border-orange-500/20' };
  return { grade: 'F', class: 'bg-red-500/10 text-red-500 border-red-500/20 animate-pulse' };
};

export default function DomainDetailPage() {
  const params = useParams();
  const domainId = Number(params.id);

  const [scans, setScans] = useState<Scan[]>([]);
  const [hostname, setHostname] = useState('');
  const [classification, setClassification] = useState('');
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  const load = useCallback(async (isInitial = false) => {
    if (isInitial) setLoading(true);
    try {
      const domains = await api.getDomains();
      const domain = domains.find((d: any) => d.id === domainId);
      if (domain) {
        setHostname(domain.hostname);
        setClassification(domain.classification);
      }

      const data = await api.getScans(domainId);
      setScans(data);
    } catch (e: any) {
      setError(e.message);
    } finally {
      if (isInitial) setLoading(false);
    }
  }, [domainId]);

  useEffect(() => {
    load(true);
    const iv = setInterval(() => {
      load();
    }, 5000);
    return () => clearInterval(iv);
  }, [load]);

  const handleStartScan = async () => {
    setStarting(true);
    setError('');
    try {
      await api.startScan(domainId);
      load();
    } catch (e: any) {
      setError(e.message);
    } finally {
      setStarting(false);
    }
  };

  if (loading) return (
    <div className="max-w-6xl mx-auto py-10 px-4">
      <div className="animate-pulse space-y-8">
        <div className="h-8 bg-gray-800 rounded w-1/4"></div>
        <div className="h-32 bg-gray-800 rounded-2xl w-full"></div>
        <div className="h-64 bg-gray-800 rounded-2xl w-full"></div>
      </div>
    </div>
  );

  return (
    <div className="max-w-6xl mx-auto py-10 px-4">
      {/* Breadcrumb */}
      <nav className="mb-8 flex items-center gap-2 text-sm">
        <Link href="/domains" className="text-gray-500 hover:text-white transition-colors">Envanter</Link>
        <span className="text-gray-700">/</span>
        <span className="text-blue-400 font-mono tracking-tight">{hostname || `Varlık #${domainId}`}</span>
      </nav>

      <div className="flex flex-col md:flex-row md:items-center justify-between mb-10 gap-6">
        <div>
          <div className="flex items-center gap-3 mb-2">
            <div className={`w-3 h-3 rounded-full ${classification === 'PRODUCTION' ? 'bg-red-500 shadow-[0_0_8px_rgba(239,68,68,0.6)]' : 'bg-green-500 shadow-[0_0_8px_rgba(34,197,94,0.6)]'}`}></div>
            <h1 className="text-4xl font-extrabold text-white font-mono tracking-tight">
              {hostname || `Alan Adı #${domainId}`}
            </h1>
            <span className={`text-[10px] font-black px-2 py-0.5 rounded border ${classification === 'PRODUCTION' ? 'bg-red-500/10 text-red-500 border-red-500/20' : 'bg-blue-500/10 text-blue-400 border-blue-500/20'
              }`}>
              {classification === 'PRODUCTION' ? 'ÜRETİM' :
                classification === 'STAGING' ? 'HAZIRLIK' :
                  classification === 'INTERNAL' ? 'DAHİLİ' : 'HARİCİ'}
            </span>
          </div>
          <p className="text-gray-400 text-lg">Saldırı yüzeyi zafiyet izlemesi ve yapısal risk analizi</p>
        </div>
        <button
          onClick={handleStartScan}
          disabled={starting}
          className="bg-white text-black hover:bg-gray-200 disabled:opacity-50 px-8 py-3.5 rounded-xl font-bold transition-all shadow-xl flex items-center gap-3"
        >
          {starting ? (
            <span className="w-5 h-5 border-2 border-black/20 border-t-black rounded-full animate-spin"></span>
          ) : '⚡'}
          {starting ? 'Başlatılıyor...' : 'Güvenlik Taraması Başlat'}
        </button>
      </div>

      {error && (
        <div className="mb-8 bg-red-500/10 border border-red-500/20 rounded-xl px-5 py-4 text-red-400 flex items-center gap-3">
          <span className="text-xl">!</span> {error}
        </div>
      )}

      {/* Senior Metrics Bar */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-6 mb-10">
        <div className="glass-card p-6 flex flex-col justify-between">
          <div className="text-gray-500 text-[10px] font-black uppercase tracking-widest mb-4">Güvenlik Derecesi</div>
          <div className="flex items-center gap-4">
            {scans.find(s => s.status === 'DONE') ? (
              (() => {
                const latestDone = scans.find(s => s.status === 'DONE')!;
                const gradeInfo = getGrade(latestDone.score);
                return (
                  <>
                    <div className={`w-14 h-14 rounded-2xl flex items-center justify-center text-2xl font-black border-2 ${gradeInfo.class}`}>
                      {gradeInfo.grade}
                    </div>
                    <div className="text-xs text-gray-500 leading-relaxed font-medium">
                      Ağırlıklı varlık risk motoruna <br />dayalı harf notu.
                    </div>
                  </>
                );
              })()
            ) : <span className="text-gray-600 font-mono text-xl">Yok</span>}
          </div>
        </div>

        <div className="glass-card p-6">
          <div className="text-gray-500 text-[10px] font-black uppercase tracking-widest mb-4">Risk Maruziyeti</div>
          <div className="flex items-baseline gap-2">
            {scans.find(s => s.status === 'DONE') ? (
              <>
                <span className={`text-4xl font-black ${scoreColor(scans.find(s => s.status === 'DONE')!.score)}`}>
                  {scans.find(s => s.status === 'DONE')!.score}
                </span>
                <span className="text-sm text-gray-700 font-bold">/ 100</span>

                {/* Trend Indicator */}
                {scans.find(s => s.status === 'DONE')?.previousScore !== undefined && scans.find(s => s.status === 'DONE')?.previousScore !== null && (
                  <div className={`ml-auto flex items-center gap-1 text-xs font-black px-2 py-1 rounded-lg ${scans.find(s => s.status === 'DONE')!.score > (scans.find(s => s.status === 'DONE')!.previousScore || 0)
                    ? 'bg-green-500/10 text-green-500'
                    : scans.find(s => s.status === 'DONE')!.score < (scans.find(s => s.status === 'DONE')!.previousScore || 0)
                      ? 'bg-red-500/10 text-red-500'
                      : 'bg-gray-500/10 text-gray-400'
                    }`}>
                    {scans.find(s => s.status === 'DONE')!.score > (scans.find(s => s.status === 'DONE')!.previousScore || 0) ? '↑' : '↓'}
                    {Math.abs(scans.find(s => s.status === 'DONE')!.score - (scans.find(s => s.status === 'DONE')!.previousScore || 0))}
                  </div>
                )}
              </>
            ) : <span className="text-gray-600 font-mono text-xl">Yok</span>}
          </div>
        </div>

        <div className="glass-card p-6">
          <div className="text-gray-500 text-[10px] font-black uppercase tracking-widest mb-4">Son Olay</div>
          <div className="flex items-center gap-3">
            {scans.length > 0 ? (
              <span className={`px-3 py-1 rounded-full border text-[10px] font-black tracking-tight ${statusConfig[scans[0].status]?.class} ${statusConfig[scans[0].status]?.animate ? 'animate-pulse-soft' : ''}`}>
                {statusConfig[scans[0].status]?.label.toUpperCase()}
              </span>
            ) : <span className="text-gray-600">—</span>}
          </div>
          {scans.length > 0 && (
            <div className="mt-3 text-[10px] text-gray-600 font-mono">
              {new Date(scans[0].createdAt).toLocaleString('tr-TR')}
            </div>
          )}
        </div>

        <div className="glass-card p-6">
          <div className="text-gray-500 text-[10px] font-black uppercase tracking-widest mb-4">Varlık Kritikliği</div>
          <div className="text-2xl font-black text-white">
            {classification === 'PRODUCTION' ? 'ÜRETİM' :
              classification === 'STAGING' ? 'HAZIRLIK' :
                classification === 'INTERNAL' ? 'DAHİLİ' :
                  classification === 'EXTERNAL' ? 'HARİCİ' : 'Bilinmiyor'}
          </div>
          <div className="text-[10px] text-gray-600 mt-2 font-medium">Risk ağırlığı: {classification === 'PRODUCTION' ? '1.5x (Yüksek)' : classification === 'INTERNAL' ? '0.7x (Düşük)' : '1.0x (Standart)'}</div>
        </div>
      </div>

      {/* Risk Timeline */}
      <div className="glass-card p-8 mb-10">
        <h2 className="text-xl font-bold text-white mb-2 flex items-center gap-3">
          <span className="text-blue-500">📈</span> Risk Performans Zaman Çizelgesi
        </h2>
        <p className="text-gray-500 text-xs mb-6 max-w-2xl leading-relaxed">
          Bu grafik, varlığınızın son 10 taramadaki güvenlik puanı değişimini gösterir. Yükselen barlar iyileşen güvenlik yapılandırmasını, düşen barlar ise yeni tespit edilen riskleri temsil eder.
        </p>
        <div className="flex items-end gap-1 h-32 px-4">
          {[...scans].filter(s => s.status === 'DONE').reverse().slice(-10).map((scan, idx) => (
            <div key={scan.id} className="flex-1 flex flex-col items-center gap-2 group relative">
              <div
                className={`w-full rounded-t-lg transition-all duration-500 ${scan.score >= 80 ? 'bg-green-500/40 group-hover:bg-green-500' : scan.score >= 50 ? 'bg-yellow-500/40 group-hover:bg-yellow-500' : 'bg-red-500/40 group-hover:bg-red-500'}`}
                style={{ height: `${scan.score}%` }}
              ></div>
              <div className="text-[8px] font-black text-gray-600 truncate w-full text-center">
                {new Date(scan.finishedAt || scan.createdAt).toLocaleDateString('tr-TR', { month: 'short', day: 'numeric' })}
              </div>

              {/* Tooltip */}
              <div className="absolute bottom-full mb-2 hidden group-hover:block z-20">
                <div className="bg-white text-black text-[10px] font-bold px-2 py-1 rounded shadow-xl whitespace-nowrap">
                  Skor: {scan.score}
                </div>
              </div>
            </div>
          ))}
          {scans.filter(s => s.status === 'DONE').length === 0 && (
            <div className="w-full flex items-center justify-center text-gray-600 italic text-sm">
              Görselleştirme için yetersiz veri
            </div>
          )}
        </div>
      </div>

      <div className="glass-card overflow-hidden">
        <div className="px-8 py-6 border-b border-gray-800 flex justify-between items-center bg-white/5">
          <h2 className="text-xl font-bold text-white">Tarama Geçmişi</h2>
          <div className="text-xs text-gray-500">Her 5 saniyede bir yenilenir</div>
        </div>

        {scans.length === 0 ? (
          <div className="px-8 py-20 text-center text-gray-500">
            Bu varlık için kayıtlı güvenlik taraması bulunmuyor.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full">
              <thead>
                <tr className="text-left text-[10px] text-gray-500 uppercase tracking-[0.2em] border-b border-gray-800 bg-black/20">
                  <th className="px-8 py-4 font-black">Tarama Örneği</th>
                  <th className="px-8 py-4 font-black">Yaşam Döngüsü</th>
                  <th className="px-8 py-4 font-black">Skor</th>
                  <th className="px-8 py-4 font-black">Tetiklendi</th>
                  <th className="px-8 py-4 font-black text-right">Kayıtlar</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-800/50">
                {scans.map(scan => (
                  <tr key={scan.id} className="hover:bg-blue-500/5 transition-colors group">
                    <td className="px-8 py-6 text-gray-300 font-mono text-sm group-hover:text-blue-400">
                      TARAMA-{scan.id.toString().padStart(6, '0')}
                    </td>
                    <td className="px-8 py-6">
                      <span className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full border text-[10px] font-black tracking-tight ${statusConfig[scan.status]?.class} ${statusConfig[scan.status]?.animate ? 'animate-pulse-soft' : ''}`}>
                        {statusConfig[scan.status]?.animate && <span className="w-1.5 h-1.5 rounded-full bg-current animate-pulse"></span>}
                        {statusConfig[scan.status]?.label.toUpperCase()}
                      </span>
                    </td>
                    <td className="px-8 py-6">
                      {scan.status === 'DONE' ? (
                        <div className="flex items-center gap-2">
                          <div className="w-12 bg-gray-800 h-1.5 rounded-full overflow-hidden">
                            <div className={`h-full ${scan.score >= 80 ? 'bg-green-500' : scan.score >= 50 ? 'bg-yellow-500' : 'bg-red-500'}`} style={{ width: `${scan.score}%` }}></div>
                          </div>
                          <span className={`font-black text-sm ${scoreColor(scan.score)}`}>{scan.score}</span>
                        </div>
                      ) : (
                        <span className="text-gray-700">—</span>
                      )}
                    </td>
                    <td className="px-8 py-6 text-gray-500 text-xs">
                      {new Date(scan.createdAt).toLocaleDateString('tr-TR')}
                      <span className="block text-[10px] opacity-50 mt-1">{new Date(scan.createdAt).toLocaleTimeString('tr-TR')}</span>
                    </td>
                    <td className="px-8 py-6 text-right">
                      {scan.status === 'DONE' ? (
                        <Link
                          href={`/scans/${scan.id}`}
                          className="inline-flex items-center gap-2 bg-gray-800 hover:bg-white hover:text-black text-white px-4 py-2 rounded-lg text-xs font-bold transition-all"
                        >
                          Rapor Analizi ↗
                        </Link>
                      ) : scan.status === 'FAILED' ? (
                        <div className="text-red-500/70 text-[10px] font-mono italic max-w-[200px] ml-auto">
                          {scan.error || 'Sistem hatası tespit edildi'}
                        </div>
                      ) : (
                        <span className="text-gray-700 italic text-[10px]">İşleniyor...</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
