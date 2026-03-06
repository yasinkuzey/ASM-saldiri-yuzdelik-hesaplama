import type { Metadata } from 'next';
import './globals.css';

export const metadata: Metadata = {
  title: 'Saldırı Yüzeyi İzleyici (ASM)',
  description: 'Web saldırı yüzeyinizi izleyin',
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="tr">
      <body className="min-h-screen bg-gray-950 text-gray-100">
        <nav className="bg-gray-900 border-b border-gray-800 px-6 py-4">
          <div className="max-w-7xl mx-auto flex items-center justify-between">
            <a href="/domains" className="flex items-center gap-2">
              <span className="text-blue-400 font-bold text-xl">🛡️ ASM</span>
              <span className="text-gray-300 text-sm hidden sm:block">Saldırı Yüzeyi İzleyici</span>
            </a>
            <div className="flex gap-4 text-sm">
              <a href="/domains" className="text-gray-400 hover:text-white transition-colors">Alan Adları</a>
            </div>
          </div>
        </nav>
        <main className="max-w-7xl mx-auto px-4 sm:px-6 py-8">
          {children}
        </main>
      </body>
    </html>
  );
}
