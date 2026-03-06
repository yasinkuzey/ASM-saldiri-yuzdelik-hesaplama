'use client';
import { useState, useEffect } from 'react';
import { api } from '@/lib/api';
import Link from 'next/link';

interface Domain {
  id: number;
  hostname: string;
  classification: 'PRODUCTION' | 'STAGING' | 'EXTERNAL' | 'INTERNAL';
  createdAt: string;
}

export default function DomainsPage() {
  const [domains, setDomains] = useState<Domain[]>([]);
  const [hostname, setHostname] = useState('');
  const [classification, setClassification] = useState<Domain['classification']>('EXTERNAL');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadDomains = async () => {
    try {
      const data = await api.getDomains();
      setDomains(data);
    } catch (e: any) {
      setError('Failed to load domains: ' + e.message);
    }
  };

  useEffect(() => { loadDomains(); }, []);

  const handleAdd = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    setLoading(true);
    try {
      const cleanedHostname = hostname.trim()
        .replace(/^https?:\/\//i, '')
        .replace(/\/+$/, '');
      await api.addDomain(cleanedHostname, classification);
      setSuccess(`"${hostname}" alan adı ${classification} olarak başarıyla eklendi`);
      setHostname('');
      setClassification('EXTERNAL');
      loadDomains();
    } catch (e: any) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="max-w-6xl mx-auto py-10 px-4">
      <div className="flex flex-col md:flex-row md:items-end justify-between mb-10 gap-4">
        <div>
          <h1 className="text-4xl font-extrabold tracking-tight text-white mb-2">
            Varlık Envanteri
          </h1>
          <p className="text-gray-400 text-lg">
            Harici saldırı yüzeyinizi yönetin ve izleyin
          </p>
        </div>
        <div className="text-right">
          <span className="bg-blue-500/10 text-blue-400 border border-blue-500/20 px-4 py-1.5 rounded-full text-sm font-medium">
            {domains.length} Aktif Varlık
          </span>
        </div>
      </div>

      {/* Add Domain Form */}
      <div className="glass-card p-8 mb-12">
        <div className="flex items-center gap-3 mb-6">
          <div className="w-10 h-10 rounded-full bg-blue-600/20 flex items-center justify-center border border-blue-600/30">
            <span className="text-xl">⊕</span>
          </div>
          <h2 className="text-xl font-bold text-white">Yeni Alan Adı Ekle</h2>
        </div>

        <form onSubmit={handleAdd} className="flex flex-col sm:flex-row gap-4">
          <div className="flex-[2] relative">
            <input
              type="text"
              value={hostname}
              onChange={e => setHostname(e.target.value)}
              placeholder="ör. alt.alanadi.com"
              className="w-full bg-black/40 border border-gray-700 rounded-xl px-5 py-3.5 text-white placeholder-gray-500 focus:outline-none focus:ring-2 focus:ring-blue-600 focus:border-transparent transition-all"
              required
              disabled={loading}
            />
          </div>
          <div className="flex-1">
            <select
              value={classification}
              onChange={e => setClassification(e.target.value as any)}
              className="w-full bg-black/40 border border-gray-700 rounded-xl px-4 py-3.5 text-white focus:outline-none focus:ring-2 focus:ring-blue-600 appearance-none cursor-pointer"
              disabled={loading}
            >
              <option value="PRODUCTION">Üretim Varlığı (Production)</option>
              <option value="STAGING">Hazırlık Ortamı (Staging)</option>
              <option value="EXTERNAL">Harici / Üçüncü Taraf</option>
              <option value="INTERNAL">Dahili / Kısıtlı</option>
            </select>
          </div>
          <button
            type="submit"
            disabled={loading || !hostname.trim()}
            className="bg-blue-600 hover:bg-blue-700 disabled:opacity-50 disabled:cursor-not-allowed text-white px-8 py-3.5 rounded-xl font-bold transition-all shadow-lg shadow-blue-900/20 whitespace-nowrap"
          >
            {loading ? 'Ekleniyor...' : 'İzlemeye Başla'}
          </button>
        </form>

        {error && (
          <div className="mt-4 bg-red-500/10 border border-red-500/20 rounded-xl px-5 py-3 text-red-400 text-sm flex items-center gap-2">
            <span>⚠</span> {error}
          </div>
        )}
        {success && (
          <div className="mt-4 bg-green-500/10 border border-green-500/20 rounded-xl px-5 py-3 text-green-400 text-sm flex items-center gap-2">
            <span>✓</span> {success}
          </div>
        )}
      </div>

      {/* Domain Grid */}
      <h2 className="text-xl font-bold text-white mb-6 px-2">İzlenen Varlıklar</h2>
      {domains.length === 0 ? (
        <div className="glass-card py-20 text-center">
          <div className="text-5xl mb-4 opacity-20">🛡</div>
          <p className="text-gray-500 text-lg">Envanteriniz boş. Taramaya başlamak için bir alan adı ekleyin.</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {domains.map(d => (
            <Link
              key={d.id}
              href={`/domains/${d.id}`}
              className="glass-card p-6 hover:bg-gray-800/40 transition-all hover:translate-y-[-4px] group"
            >
              <div className="flex items-center justify-between mb-4">
                <div className="w-12 h-12 rounded-2xl bg-gray-800 flex items-center justify-center group-hover:bg-blue-600/20 transition-colors">
                  <span className="text-xl">🌐</span>
                </div>
                <div className="flex flex-col items-end gap-1">
                  <span className="text-gray-600 text-[10px] font-bold tracking-widest uppercase">ID: #{d.id}</span>
                  <span className={`text-[10px] font-black px-2 py-0.5 rounded border ${d.classification === 'PRODUCTION' ? 'bg-red-500/10 text-red-500 border-red-500/20' :
                    d.classification === 'INTERNAL' ? 'bg-blue-500/10 text-blue-400 border-blue-500/20' :
                      'bg-gray-500/10 text-gray-400 border-gray-500/20'
                    }`}>
                    {d.classification === 'PRODUCTION' ? 'ÜRETİM' :
                      d.classification === 'STAGING' ? 'HAZIRLIK' :
                        d.classification === 'INTERNAL' ? 'DAHİLİ' : 'HARİCİ'}
                  </span>
                </div>
              </div>
              <h3 className="text-xl font-mono text-white mb-2 truncate">{d.hostname}</h3>
              <div className="flex items-center justify-between mt-6">
                <div className="text-xs text-gray-500">
                  {new Date(d.createdAt).toLocaleDateString('tr-TR')} tarihinde eklendi
                </div>
                <div className="text-blue-500 font-bold text-sm group-hover:translate-x-1 transition-transform">
                  İncele →
                </div>
              </div>
            </Link>
          ))}
        </div>
      )}
    </div>
  );
}
