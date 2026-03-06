# 🛡️ Attack Surface Monitor (ASM)

Web panelden domain ekleyin, sisteminiz güvenliğinizi otomatik tarasın.

## Mimari

```
Browser (Next.js :3000)
    │  HTTP/REST
    ▼
Backend (Spring Boot :8080)  ──── PostgreSQL :5432
    │  Redis LPUSH
    ▼
Redis :6379
    │  BLPOP
    ▼
Worker (Python)
    │  SSRF Guard → Scanners → Internal API
    ▼
Backend /internal/* (token korumalı)
```

**Bileşenler:**
- **Frontend**: Next.js 14 + App Router + Tailwind CSS
- **Backend**: Spring Boot 3.2 + Java 17 + Maven + Flyway (PostgreSQL)
- **Queue**: Redis List (`asm:scan_queue`)
- **Worker**: Python 3.12 – SSRF Guard, Headers, TLS, Nmap tarayıcıları
- **Veritabanı**: PostgreSQL 16

---

## Hızlı Başlangıç (Docker Compose)

```bash
# 1. Projeyi klonlayın/indirin
git clone <repo> && cd asm

# 2. (Opsiyonel) .env dosyası oluşturun
cp .env.example .env
# Düzenleyin: DISCORD_WEBHOOK_URL, INTERNAL_API_TOKEN, vs.

# 3. Başlatın
docker compose up --build

# Frontend: http://localhost:3000
# Backend:  http://localhost:8080
```

---

## .env.example

```env
INTERNAL_API_TOKEN=changeme_super_secret_token_change_in_prod
DISCORD_WEBHOOK_URL=https://discord.com/api/webhooks/YOUR_ID/YOUR_TOKEN
MAIL_ENABLED=false
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your@gmail.com
MAIL_PASSWORD=yourpassword
MAIL_FROM=your@gmail.com
MAIL_TO=alert@yourcompany.com
```

---

## Geliştirme Komutları

### Backend (Java / Maven)
```bash
cd backend

# Önce PostgreSQL ve Redis çalışıyor olmalı
docker compose up postgres redis -d

# Çalıştır
mvn spring-boot:run

# Test
mvn test

# Build JAR
mvn package -DskipTests
```

### Worker (Python)
```bash
cd worker
pip install -r requirements.txt

# Worker'ı çalıştır (Redis ve Backend ayakta olmalı)
python worker.py

# SSRF testleri
pip install pytest
pytest test_ssrf_guard.py -v
```

### Frontend (Next.js)
```bash
cd frontend
npm install
npm run dev        # http://localhost:3000
npm run build      # Production build
```

---

## API Örnekleri (curl)

### Domain Ekle
```bash
curl -X POST http://localhost:8080/api/domains \
  -H "Content-Type: application/json" \
  -d '{"hostname": "example.com"}'
```

### Domainleri Listele
```bash
curl http://localhost:8080/api/domains
```

### Scan Başlat
```bash
curl -X POST http://localhost:8080/api/domains/1/scans
```

### Scan Sonuçlarını Görüntüle
```bash
curl http://localhost:8080/api/scans/1
```

### PDF Rapor İndir
```bash
curl -o report.pdf http://localhost:8080/api/scans/1/report.pdf
```

---

## Veri Modeli

```sql
domains       -- id, hostname, created_at
scans         -- id, domain_id, status, created_at, started_at, finished_at, error
findings      -- id, scan_id, severity, finding_type, title, evidence, recommendation
ports         -- id, scan_id, port, protocol, service, banner, state
audit_logs    -- id, user_id, action, meta_json, created_at
```

---

## Skorlama (0–100)

Başlangıç: **100 puan**

| Severity | Puan Kaybı |
|----------|-----------|
| CRITICAL | -25       |
| HIGH     | -10       |
| MEDIUM   | -4        |
| LOW      | -1        |

Minimum: 0, Maksimum: 100

**Örnek:**
- 1 CRITICAL + 2 HIGH + 1 MEDIUM = 100 - 25 - 10 - 10 - 4 = **51**

---

## 🔒 Security Notes (SSRF ve Güvenlik)

### SSRF (Server-Side Request Forgery) Koruması

Kullanıcı domain eklediğinde, kötü niyetli kullanıcılar iç ağa erişmek için özel IP'ye resolve olan domainler girebilir.

**Uygulanan Önlemler:**

1. **Hostname validasyonu (Backend - Java `SsrfGuard.java`):**
   - Sadece hostname kabul edilir (URL değil)
   - `http://`, `/path`, `@`, `:` gibi karakterler `@Pattern` regex ile reddedilir
   - Validation sonrası tüm IP'ler kontrol edilir

2. **IP Bloklama:**
   - `127.0.0.0/8` – loopback
   - `10.0.0.0/8` – private class A
   - `172.16.0.0/12` – private class B
   - `192.168.0.0/16` – private class C
   - `169.254.0.0/16` – link-local
   - `100.64.0.0/10` – CGNAT
   - IPv6: `::1`, `fc00::/7`, `fe80::/10`

3. **Worker seviyesinde tekrar validasyon (`ssrf_guard.py`):**
   - Scan yapmadan hemen önce hostname tekrar resolve edilir
   - Tüm dönen IP'ler bloklama listesinden geçer

4. **Internal API Token:**
   - Worker backend'e sadece `X-Internal-Token` header ile erişebilir
   - `/internal/*` endpoint'leri public API'den izole

5. **Port Allowlist:**
   - Nmap yalnızca belirlenmiş port listesini tarar (21, 22, 80, 443, vs.)
   - Keyfi port taraması yapılamaz

6. **Timeout:**
   - HTTP: 10 saniye
   - TLS: 10 saniye
   - Nmap: 120 saniye

7. **Audit Log:**
   - Tüm domain ekleme ve scan işlemleri `audit_logs` tablosuna kaydedilir

### Rate Limiting
Production için backend'e `spring-boot-starter-security` + rate limiter (ör. `bucket4j`) eklenmesi önerilir.

---

## Diff Engine

Her scan sonucunda önceki DONE scan ile karşılaştırma yapılır:

- **newFindings**: Bu scan'da olan ama öncekinde olmayan finding_type'lar
- **resolvedFindings**: Önceki scan'da olan ama bu scan'da olmayan finding_type'lar

---

## Notifications

**Discord Webhook:**
- `DISCORD_WEBHOOK_URL` env değişkeni set edilirse HIGH/CRITICAL bulgular otomatik gönderilir

**Email:**
- `MAIL_ENABLED=true` + SMTP ayarları set edilirse email gönderilir

---

## Troubleshooting

### Backend başlamıyor
```bash
docker compose logs backend
# Flyway migration hatası -> postgres container'ının hazır olmasını bekle
# "Connection refused" -> postgres healthcheck'i kontrol et
```

### Worker scan yapmıyor
```bash
docker compose logs worker
# "SSRF blocked" -> Domain private IP'ye resolve oluyor
# "Cannot resolve" -> DNS sorunu
# "nmap not found" -> Worker Dockerfile'da nmap yüklü olmalı
```

### Redis bağlantı sorunu
```bash
docker compose logs redis
redis-cli -h localhost ping  # PONG dönmeli
redis-cli -h localhost llen asm:scan_queue  # Queue uzunluğu
```

### PDF oluşturulmuyor
```bash
docker compose logs backend | grep "PDF"
# iText bağımlılık hatası -> pom.xml'de itext7-core versiyonu kontrol et
```

### Nmap yetki hatası
```bash
# docker-compose.yml'de worker service'e şu eklenmiş olmalı:
# cap_add: [NET_RAW, NET_ADMIN]
```

---

## Runbook: Baştan Sona Çalıştırma

```
1.  docker compose up --build
2.  Tarayıcıda http://localhost:3000 aç
3.  "Add Domain" alanına domain gir: örn. example.com
4.  "View Scans" linkine tıkla
5.  "Start New Scan" butonuna tıkla
6.  Scan durumu QUEUED -> RUNNING -> DONE olarak güncellenir (5sn'de bir sayfa yenilenir)
7.  "View Results" linkine tıkla
8.  Score, Findings ve Diff görünür
9.  "Download PDF Report" butonu ile rapor indir
10. Discord webhook varsa HIGH/CRITICAL bulgular otomatik gönderilir
```

### Beklenen Akış (örnek domain: example.com)

```
POST /api/domains {"hostname": "example.com"}
  -> SSRF check passed (93.184.216.34 - public IP)
  -> Domain kaydedildi (id: 1)

POST /api/domains/1/scans
  -> Scan oluşturuldu (id: 1, status: QUEUED)
  -> Redis'e push: "1"

Worker:
  -> BLPOP "1"
  -> SSRF tekrar validate
  -> Status: RUNNING
  -> Headers scan: 6 finding (HSTS, CSP, X-Frame-Options, etc.)
  -> TLS scan: 0 finding (cert valid, expires in 200 days)
  -> Nmap scan: 2 port open (80, 443), 0 risky finding
  -> POST /internal/scans/1/findings (6 findings)
  -> POST /internal/scans/1/ports (2 ports)
  -> Status: DONE

GET /api/scans/1
  -> score: 79 (100 - 10 HIGH - 4 MEDIUM - 4 MEDIUM - 1 LOW - 1 LOW - 1 LOW)
  -> findings: [...]
  -> diff: {newFindings: [...], resolvedFindings: []}
```
