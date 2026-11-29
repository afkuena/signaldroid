# SignalDroid — Prediksi XAUUSD + WhatsApp + MT5

Aplikasi Android untuk menghasilkan sinyal trading **XAUUSD** dari analisis indikator
teknikal, lalu:

- 📲 **Kirim sinyal otomatis ke WhatsApp** (via CallMeBot, gratis ke nomor pribadi),
- 🤖 **Eksekusi langsung di MetaTrader 5** (via HTTP Bridge + Expert Advisor).

> ⚠️ **Disclaimer**: Sinyal dihasilkan algoritma teknikal, **bukan nasihat investasi**.
> Selalu uji di akun demo dulu. Trading membawa risiko kehilangan modal.

---

## Arsitektur

```
┌──────────────────────────┐
│  Android (SignalDroid)   │
│  ┌────────────────────┐  │
│  │ MarketDataRepository│ │  ← Twelve Data (API key) atau Yahoo Finance (gratis)
│  └─────────┬──────────┘  │
│            ▼             │
│  ┌────────────────────┐  │
│  │  PredictionEngine  │  │  ← EMA, RSI, MACD, Stoch, ATR (confluence)
│  └─────────┬──────────┘  │
│            ▼             │
│  ┌────────────────────┐  │
│  │ RiskCalculator     │  │  ← Lot dari balance × risk%
│  └─────────┬──────────┘  │
│            ▼             │
│     TradeSignal ────────┐│
└─────────────┬───────────┘│
              │            │
      ┌───────▼──────┐     │
      │ CallMeBot    │     │  (WhatsApp)
      └──────────────┘     │
                           ▼
                 ┌───────────────────┐
                 │ bridge_server.py  │  ← PC/VPS Windows, HTTP :8787
                 └────────┬──────────┘
                          ▼ tulis file JSON
              MQL5\Files\signals\cmd_*.json
                          ▼ dibaca tiap 2 dtk
                 ┌───────────────────┐
                 │ SignalReceiverEA  │  ← MetaTrader 5, OrderSend()
                 └───────────────────┘
```

---

## Struktur Proyek

```
signaldroid/
├── app/                          # Aplikasi Android (Kotlin + Compose)
│   └── src/main/java/com/signaldroid/
│       ├── domain/
│       │   ├── indicators/Indicators.kt       # matematika indikator
│       │   ├── engine/PredictionEngine.kt     # mesin prediksi
│       │   ├── risk/RiskCalculator.kt         # position sizing
│       │   └── model/Models.kt
│       ├── data/
│       │   ├── market/MarketDataSource.kt     # Twelve Data + Yahoo
│       │   ├── delivery/WhatsAppSender.kt     # CallMeBot
│       │   ├── delivery/Mt5BridgeClient.kt    # HTTP ke bridge
│       │   ├── delivery/SignalDispatcher.kt
│       │   ├── settings/SettingsRepository.kt # DataStore
│       │   └── signal/SignalStore.kt          # riwayat JSON
│       ├── work/                              # WorkManager scan berkala
│       └── ui/                                # Compose screens
├── mt5/SignalReceiverEA.mq5      # Expert Advisor MT5
└── bridge/bridge_server.py       # HTTP bridge Python
```

---

## 1. Build Aplikasi Android

**Prasyarat:** Android Studio (Ladybug+), JDK 17, Android SDK 35.

1. Buka folder `signaldroid/` di Android Studio.
2. Sesuaikan `local.properties` → `sdk.dir` ke lokasi Android SDK Anda.
3. Sinkronkan Gradle, lalu jalankan di device/emulator (minSdk 26).
4. Build APK: **Build → Build Bundle(s)/APK(s) → Build APK(s)**.

> Tidak ada toolchain di mesin ini, jadi proyek ini belum di-compile. Buka di
> Android Studio untuk build pertama.

---

## 2. Konfigurasi Data Harga (gratis)

Aplikasi butuh data OHLC XAUUSD. Ada dua pilihan:

### A. Twelve Data (disarankan untuk akurasi)
1. Daftar gratis di <https://twelvedata.com> → dapat API key.
2. Di aplikasi → **Pengaturan → Sumber Data** → isi *Twelve Data API Key*.
3. Simbol internal: `XAU/USD`.

### B. Yahoo Finance (fallback otomatis, tanpa key)
- Jika API key dikosongkan, aplikasi memakai `GC=F` (gold futures) dari Yahoo.
- Tanpa registrasi, tapi kadang dibatasi/di-throttle Yahoo.

---

## 3. Kirim ke WhatsApp (CallMeBot)

1. Simpan nomor bot CallMeBot ke kontak (cek di <https://www.callmebot.com/blog/free-api-whatsapp-messages/>).
2. Kirim pesan WhatsApp ke bot: **`I allow callmebot to send me messages`**
3. Anda akan dibalas: `API Activated for your phone number. Your APIKEY is 123456`.
4. Di aplikasi → **Pengaturan → WhatsApp (CallMeBot)**:
   - *Nomor WhatsApp*: `+6281234567890` (format internasional)
   - *CallMeBot API Key*: key dari langkah 3
   - Nyalakan **Kirim otomatis**.
5. Simpan. Sinyal berikutnya akan otomatis terkirim.

---

## 4. Eksekusi Otomatis di MetaTrader 5

Eksekusi dilakukan oleh **EA MT5** yang menerima perintah lewat **bridge** lokal.
Bridge menulis file perintah; EA membacanya dan memanggil `OrderSend()`.

### 4a. Pasang Expert Advisor
1. Buka MT5 → **File → Open Data Folder** → `MQL5\Experts`.
2. Copy `mt5/SignalReceiverEA.mq5` ke folder tadi.
3. Di MT5 → **Tools → MetaQuotes Language Editor (F4)** → buka file → **Compile**.
4. Seret EA ke chart XAUUSD. Pada dialog:
   - Centang **Allow Algo Trading**.
   - `InpAllowTrading = true`, `InpMaxLot` sesuai keinginan.
5. Pastikan tombol **Algo Trading** di toolbar MT5 aktif (hijau).

### 4b. Jalankan Bridge (Python)
Di PC/VPS yang sama dengan MT5 (Windows):

```bat
cd bridge
python bridge_server.py --token RAHASIA_ANDA --port 8787
```

Atau edit lalu jalankan `start_bridge.bat`.

Bridge otomatis mendeteksi folder `...\MetaQuotes\Terminal\<instance>\MQL5\Files`.
Jika gagal, tentukan manual:

```bat
python bridge_server.py --token RAHASIA_ANDA --mt5-files "C:\Users\TECNO\AppData\Roaming\MetaQuotes\Terminal\ABC123\MQL5\Files"
```

Uji bridge dari browser: `http://localhost:8787/health` → `{"status":"ok", ...}`.

> **Simbol broker berbeda?** Banyak broker memakai `XAUUSDm`, `GOLD`, atau `XAUUSD.raw`.
> Gunakan `--symbol XAUUSDm` agar bridge memaksa simbol tersebut.

### 4c. Hubungkan Aplikasi ke Bridge
1. Cari IP PC di jaringan lokal (mis. `192.168.1.10`). Pastikan HP & PC satu WiFi.
2. Di aplikasi → **Pengaturan → MetaTrader 5 Bridge**:
   - *URL Bridge*: `http://192.168.1.10:8787`
   - *Token*: sama dengan `--token`
   - Nyalakan **Auto-eksekusi** (hanya setelah uji sukses!)
3. Tap **Tes Koneksi** → harus muncul "Bridge aktif".
4. Setelah aktif, setiap sinyal yang lolos threshold akan dikirim ke MT5.

> **Keamanan jaringan**: bridge membuka port HTTP. Jangan expose ke internet publik
> tanpa reverse proxy + HTTPS. Cukup untuk LAN/VPS pribadi.

---

## 5. Cara Kerja Prediksi

Setiap candle, mesin menghitung 5 indikator dan memberi suara berbobot:

| Indikator | Logika | Bobot |
|-----------|--------|-------|
| EMA 20/50 + harga | Stack tren | 1.4 |
| RSI(14) | >50 bull, <30 oversold | 1.0 |
| MACD (12,26,9) | Histogram vs sinyal | 1.2 |
| Stochastic %K/%D | Zona crossover 20/80 | 0.8 |
| SMA 20/50 | Tren menengah | 1.0 |

Skor ternormalisasi → arah (BUY/SELL/NEUTRAL) + **confidence 0–100%**.
SL = 1.5×ATR, TP = 3×ATR (RR 1:2). Sinyal hanya dibuat bila:
- arah ≠ NEUTRAL, **dan**
- confidence ≥ *threshold* (default 60%), **dan**
- hanya dikirim sesuai toggle WhatsApp / MT5.

Position sizing: `lot = (balance × risk%) / (|entry − SL| × 100 oz)`.

---

## 6. Pengaturan Penting di Aplikasi

| Field | Arti |
|-------|------|
| Balance | Saldo akun untuk hitung lot |
| Risk per Trade | Risiko maksimum per sinyal (disarankan 0.5–2%) |
| Threshold Confidence | Minimum confidence agar sinyal dipakai |
| Timeframe | M5 / M15 / H1 / H4 |
| Scan Otomatis | Pemindaian latar belakang (WorkManager, min 15 menit) |

---

## 7. Pengujian Aman (Rekomendasi)

1. **Akun demo MT5** dulu. `InpMaxLot = 0.01` untuk membatasi.
2. Uji CallMeBot dengan satu sinyal manual (tombol **Analisis Sekarang**).
3. Uji bridge dengan `curl`:

   ```bat
   curl -X POST http://localhost:8787/order -H "Content-Type: application/json" ^
     -d "{\"token\":\"RAHASIA_ANDA\",\"symbol\":\"XAUUSD\",\"action\":\"BUY\",\"lot\":0.01,\"sl\":0,\"tp\":0}"
   ```

   Cek log EA di tab **Experts** MT5.
4. Baru nyalakan **Auto-eksekusi** setelah semua uji hijau.

---

## 8. Troubleshooting

| Gejala | Solusi |
|--------|--------|
| "Data kurang" | API key salah/limit; coba kosongkan → fallback Yahoo |
| WhatsApp gagal | Aktifkan CallMeBot dulu, cek format nomor `+62...` |
| "Bridge membalas" gagal | Bridge belum jalan / IP salah / firewall blok port |
| EA tidak eksekusi | Algo Trading MT5 mati, atau EA tidak di chart |
| Order simbol gagal | Simbol broker beda → jalankan bridge dengan `--symbol` |
| Sinyal tidak muncul | Confidence di bawah threshold → turunkan di Pengaturan |

---

## Lisensi & Tanggung Jawab

Proyek contoh untuk edukasi. Gunakan dengan risiko sendiri. Penulis tidak
bertanggung jawab atas kerugian trading.
