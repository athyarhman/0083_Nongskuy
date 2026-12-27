# Nongskuy 🍵

**Aplikasi pencarian kafe terdekat dan teman nongkrong di Yogyakarta berbasis lokasi.**

Tugas akhir mata kuliah **Pengembangan Aplikasi Mobile** — dibangun dengan
**Jetpack Compose + MVVM + Navigation Compose** dan **REST API Node.js + PostgreSQL**.

| | |
| --- | --- |
| **Nama** | Gardian Athoya Rahman |
| **Repository** | `0083_Nongskuy` |
| **Aplikasi** | Nongskuy (`com.nongskuy.app`) |
| **Basis data** | PostgreSQL 18 (Room tidak dipakai) |
| **Min SDK / Target SDK** | 30 / 37 |

---

## 1. Deskripsi Aplikasi

Aplikasi ini dirancang untuk memfasilitasi aktivitas nongkrong bagi pengguna yang ingin
menghabiskan waktu di kafe namun tidak memiliki teman yang tersedia. Dengan memanfaatkan
fitur berbasis lokasi (*Location Based Service*), pengguna dapat menemukan kafe terdekat di
Yogyakarta sekaligus terhubung dengan pengguna lain yang memiliki waktu luang dan ingin
nongkrong bersama.

Dua masalah utama yang diselesaikan:

1. **Sulit menemukan kafe terdekat yang sesuai** → daftar kafe diurutkan berdasarkan jarak
   dari posisi pengguna, dilengkapi pencarian, filter harga, rating, dan fasilitas.
2. **Tidak ada teman nongkrong** → pengguna membuat *rencana nongkrong*, pengguna lain
   mengajukan diri, dan pembuat rencana menyetujui siapa yang ikut.

---

## 2. Pemenuhan Ketentuan Pedoman

| No | Ketentuan Minimal | Status | Implementasi |
| --- | --- | --- | --- |
| 1 | Login & register, **access token JWT**, **refresh token** | ✅ | Access token JWT 15 menit + refresh token 7 hari yang **dirotasi** setiap dipakai dan disimpan sebagai hash SHA-256 di tabel `refresh_tokens`. Klien memperbarui token otomatis lewat OkHttp `Authenticator`. |
| 2 | **Role-based UI**, minimal 1 level peran | ✅ | Dua peran: `USER` dan `ADMIN`. Tab **Dasbor Admin**, tombol tambah/ubah/hapus kafe, dan menu kelola pengguna hanya muncul untuk `ADMIN`. Server menolak dengan 403 bila peran tidak berhak. |
| 3 | Multi-page **hanya Navigator Compose** | ✅ | 16 rute (2 di alur autentikasi + 14 di alur utama) memakai NavHost dari Navigation Compose (`ui/navigation/Routes.kt`). Aplikasi hanya punya satu `Activity`. |
| 4 | Wajib **MVVM** | ✅ | 16 ViewModel, tiap layar mengekspos `StateFlow<UiState>`; Composable tidak menyimpan logika bisnis. |
| 5 | Minimal **4 entitas utama** saling terhubung + field dinamis | ✅ | `users`, `cafes`, `hangout_plans`, `plan_participants` (+`reviews`, `refresh_tokens`). Semua relasi memakai foreign key. |
| 6 | Minimal **5 fitur CRUDS penuh** | ✅ | 1) Kafe, 2) Rencana nongkrong, 3) Peserta rencana, 4) Ulasan, 5) Pengguna (admin) — masing-masing Create, Read, Update, Delete, Search. |
| 7 | Request & parsing **JSON REST API** | ✅ | Retrofit 3 + kotlinx.serialization; 30+ endpoint pada `NongskuyApi.kt`. |
| 8 | Database minimal MySQL (Postgres/Cloud diizinkan) | ✅ | PostgreSQL 18, 6 tabel, index, CHECK constraint, trigger `updated_at`. |
| 9 | **Simpan dan baca file lokal** | ✅ | Ekspor detail rencana ke `files/exports/*.txt`; layar **File Lokal** untuk membaca isi, membagikan, menyalin ke folder pilihan (SAF), dan menghapus. |
| 10 | UI/UX **hanya Jetpack Compose** | ✅ | 100% Compose + Material 3, tema terang & gelap, tanpa satu pun layout XML. |

---

## 3. Fitur Utama

### Autentikasi & Sesi
- Registrasi dengan validasi (nama, email, password memuat huruf+angka, konfirmasi password).
- Login, sesi tetap tersimpan setelah aplikasi ditutup (DataStore).
- Refresh token otomatis ketika access token kedaluwarsa — pengguna tidak perlu login ulang.
- Logout mencabut refresh token di server.
- Ubah password (semua sesi dicabut setelah berhasil).

### Location Based Service
- Izin lokasi + Fused Location Provider (`play-services-location`) dengan fallback lokasi terakhir.
- Jarak kafe dihitung dengan **rumus Haversine** di PostgreSQL (`GET /cafes/nearby`).
- Beranda menampilkan kafe terdekat; daftar kafe dapat diurutkan berdasarkan jarak.
- Tombol **Buka di Maps** membuka lokasi kafe di aplikasi peta.

### Kafe (CRUDS — admin)
- Tambah, lihat, ubah, hapus, dan cari kafe (nama/alamat/kecamatan).
- Filter rentang harga, pengurutan (jarak/rating/nama).
- Koordinat dapat diisi dari posisi perangkat saat ini.

### Rencana Nongkrong (CRUDS)
- Buat rencana: judul, kafe, jadwal, kuota, preferensi peserta, deskripsi.
- Validasi jadwal tidak boleh di masa lalu.
- Pencarian + filter status + cakupan (semua / rencana saya / yang saya ikuti).
- Ubah, hapus, dan ubah status (`OPEN`, `FULL`, `CANCELLED`, `COMPLETED`).

### Peserta (CRUDS)
- Ajukan bergabung dengan catatan → status `PENDING`.
- Host menyetujui/menolak; kuota otomatis menjadi `FULL` saat penuh.
- Peserta dapat membatalkan; host dapat mengeluarkan peserta.

### Ulasan (CRUDS)
- Satu ulasan per pengguna per kafe, rating 1–5 + komentar.
- Rating agregat kafe dihitung ulang otomatis.
- Layar **Ulasan Saya** untuk mengubah dan menghapus.

### Profil & File Lokal
- Ubah nama, telepon, bio; unggah foto profil dari galeri (multipart upload).
- Ekspor detail rencana ke file teks lokal, baca kembali, bagikan, salin, hapus.

### Dasbor Admin
- Jumlah pengguna/kafe/rencana/ulasan, permintaan menunggu persetujuan.
- Sebaran status rencana, kafe rating tertinggi, rencana terbaru.
- Manajemen akun: cari, ubah peran, nonaktifkan, hapus.

---

## 4. Arsitektur

```
app/src/main/java/com/nongskuy/app/
├── core/                     # fondasi lintas fitur
│   ├── AppContainer.kt        # manual dependency injection
│   ├── ApiResult.kt           # Success / Failure
│   ├── SafeApiCall.kt         # exception -> ApiResult
│   ├── Validators.kt          # aturan validasi form (diuji unit test)
│   ├── DateTimeUtils.kt       # parsing ISO-8601 -> format Indonesia
│   ├── LocationProvider.kt    # Fused Location Provider + fallback
│   └── Coordinates.kt         # Haversine sisi klien
├── data/
│   ├── model/                 # model @Serializable (Cafe, HangoutPlan, ...)
│   ├── remote/                # NongskuyApi (Retrofit), ApiProvider (OkHttp, JWT)
│   ├── local/                 # SessionManager (DataStore), LocalFileRepository
│   └── repository/            # Auth, Cafe, Plan, Review, User
├── ui/
│   ├── navigation/            # Routes + MainNavHost (NavHost & bottom bar)
│   ├── components/            # komponen Compose yang dipakai ulang
│   ├── theme/                 # Material 3 (warna, tipografi, tema)
│   └── screens/               # auth, home, cafe, plan, review, profile, admin
└── MainActivity.kt            # satu-satunya Activity
```

Alur data (MVVM):

```
Composable ──event──▶ ViewModel ──▶ Repository ──▶ Retrofit ──▶ REST API
    ▲                    │                                        │
    └──── StateFlow ─────┘◀────────────── ApiResult ◀────────────┘
```

**Lapisan:** `ui` (View) → `ViewModel` (state + aksi) → `repository` (sumber data) →
`remote`/`local` (implementasi). ViewModel tidak pernah memanggil Retrofit secara langsung,
dan Composable tidak pernah memanggil repository.

---

## 5. Teknologi

| Komponen | Versi |
| --- | --- |
| Kotlin | 2.2.10 |
| Android Gradle Plugin | 9.4.1 |
| Jetpack Compose BOM | 2026.02.01 (Material 3) |
| Navigation Compose | 2.9.8 |
| Lifecycle / ViewModel Compose | 2.11.0 |
| Retrofit + kotlinx.serialization | 3.0.0 / 1.9.0 |
| OkHttp | 4.12.0 |
| DataStore Preferences | 1.1.1 |
| Coil | 2.7.0 |
| Play Services Location | 21.3.0 |
| Node.js + Express | 24 / 4.19 |
| PostgreSQL | 18 |

---

## 6. Struktur Repository

```
0083_Nongskuy/
├── app/                      # aplikasi Android (Kotlin + Compose)
├── backend/                  # REST API (Node.js + Express + PostgreSQL)
│   ├── src/routes/           # auth, users, cafes, plans, reviews, stats
│   ├── src/middleware/       # auth (JWT), role, upload, error
│   ├── src/services/         # auth.service (sesi & rotasi token)
│   ├── sql/schema.sql        # DDL 6 tabel
│   └── scripts/              # setup-db, seed, smoke-test
├── docs/
│   ├── SRS.md                # Software Requirements Specification
│   ├── API.md                # dokumentasi seluruh endpoint
│   ├── ERD.md                # rancangan basis data
│   └── PANDUAN-DEMO.md       # skenario demo 15 menit
├── screenshots/              # tangkapan layar aplikasi
└── README.md
```

---

## 7. Cara Menjalankan

### 7.1 Prasyarat
- Android Studio (AGP 9.4.1), JDK 17+, Android SDK 37
- Node.js 18+
- PostgreSQL 18 (berjalan di `127.0.0.1:5432`)

### 7.2 Menyiapkan basis data & backend

```bash
cd backend
npm install

# salin konfigurasi lalu sesuaikan password PostgreSQL
cp .env.example .env      # Windows: copy .env.example .env

npm run db:setup          # membuat database "nongskuy" + 6 tabel
npm run db:seed           # mengisi 6 pengguna, 12 kafe, 10 rencana, 20 ulasan
npm start                 # server berjalan di http://localhost:3000
```

Verifikasi cepat:

```bash
npm run smoke-test        # 40 pemeriksaan otomatis seluruh endpoint
```

### 7.3 Menjalankan aplikasi Android

1. Pastikan backend berjalan (`npm start` di folder `backend`) — biarkan terminalnya terbuka.
2. Pastikan emulator sudah menyala di Android Studio.
3. Tekan **Run ▶** pada konfigurasi `app`.

Tidak ada langkah tambahan. Saat build, Gradle otomatis menjalankan task
`adbReverseBackend` yang meneruskan port 3000 emulator ke komputer:

```
[nongskuy] adb reverse tcp:3000 aktif untuk emulator-5554
```

Karena itu alamat API bawaan aplikasi adalah `http://127.0.0.1:3000/api/` dan tidak
bergantung pada aturan Windows Firewall.

> **Bila baris `[nongskuy]` tidak muncul** atau tertulis *“Tidak ada emulator/perangkat
> aktif”*, jalankan emulator lebih dulu lalu tekan Run lagi. Bisa juga dijalankan manual:
> `adb reverse tcp:3000 tcp:3000`.

#### Memakai alamat lain (opsional)

Masih didukung bila ingin memakai alamat emulator standar atau IP komputer (mis. untuk
perangkat fisik):

```bash
./gradlew assembleDebug -PapiBaseUrl=http://10.0.2.2:3000/api/
./gradlew assembleDebug -PapiBaseUrl=http://192.168.1.10:3000/api/
```

Untuk perangkat fisik, alamat IP komputer juga harus diizinkan di Windows Firewall
(port TCP 3000).

### 7.4 Akun demo

| Peran | Email | Password |
| --- | --- | --- |
| Admin | `admin@nongskuy.id` | `Admin123` |
| Pengguna | `gardian@nongskuy.id` | `Gardian123` |
| Pengguna | `sinta@nongskuy.id` | `Sinta123` |
| Pengguna | `bagas@nongskuy.id` | `Bagas123` |
| Pengguna | `nabila@nongskuy.id` | `Nabila123` |
| Pengguna | `rangga@nongskuy.id` | `Rangga123` |

Halaman login menyediakan tombol isi otomatis untuk akun Pengguna dan Admin.

---

## 8. Pengujian

| Jenis | Perintah | Hasil |
| --- | --- | --- |
| Unit test klien (validator & Haversine) | `./gradlew testDebugUnitTest` | ✅ lulus |
| Uji integrasi API (40 pemeriksaan) | `cd backend && npm run smoke-test` | ✅ 40/40 lulus |
| Build APK | `./gradlew assembleDebug` | ✅ `BUILD SUCCESSFUL` |
| Uji manual emulator | Android 37 (Google Play, x86_64) | ✅ seluruh alur utama berjalan |

Cakupan `npm run smoke-test`: health check, login pengguna & admin, rotasi refresh token,
penolakan token lama, 401 tanpa token, 403 untuk peran yang salah, kafe terdekat terurut,
pencarian kafe, CRUD kafe, CRUD rencana, pengajuan bergabung, penolakan pengajuan ganda,
penolakan host bergabung ke rencananya, persetujuan peserta, CRUD ulasan, larangan ulasan
ganda, statistik admin, CRUD pengguna, dan validasi input.

---

## 9. Tangkapan Layar

Seluruh tangkapan layar diambil dari emulator Android 17 (API 37) saat aplikasi terhubung
ke REST API dan PostgreSQL yang berjalan lokal.

| Layar | Berkas |
| --- | --- |
| Login (akun demo) | [`screenshots/01-login.png`](screenshots/01-login.png) |
| Beranda — kafe terdekat | [`screenshots/02-home.png`](screenshots/02-home.png) |
| Daftar kafe + pencarian & filter | [`screenshots/03-cafe-list.png`](screenshots/03-cafe-list.png) |
| Detail kafe + ulasan | [`screenshots/04-cafe-detail.png`](screenshots/04-cafe-detail.png) |
| Daftar rencana nongkrong | [`screenshots/05-plan-list.png`](screenshots/05-plan-list.png) |
| Detail rencana + peserta + ekspor file | [`screenshots/06-plan-detail.png`](screenshots/06-plan-detail.png) |
| Form buat rencana | [`screenshots/07-plan-form.png`](screenshots/07-plan-form.png) |
| Profil pengguna | [`screenshots/08-profile.png`](screenshots/08-profile.png) |
| File lokal (baca/bagikan/hapus) | [`screenshots/09-local-files.png`](screenshots/09-local-files.png) |
| Dasbor admin | [`screenshots/10-admin.png`](screenshots/10-admin.png) |
| Kelola pengguna | [`screenshots/11-admin-users.png`](screenshots/11-admin-users.png) |

---

## 10. Log Progres Mingguan

Sesuai ketentuan pedoman: *“Wajib ada update progress setiap minggu minimal 1 progress ke
dalam github yang dicantumkan ke dalam .readme dan wajib commit.”*

Rekap tahapan pengerjaan beserta commit terkait:

| Minggu | Tanggal | Progres | Commit terkait |
| --- | --- | --- | --- |
| 1 | 2026-11-25 | Analisis kebutuhan (SRS, ERD, kontrak REST API) dan setup proyek Compose (Gradle, tema Material 3, struktur paket) | `tambah SRS aplikasi nongskuy` |
| 2 | 2026-11-30 | Backend: skema PostgreSQL, seed data kafe Yogyakarta, registrasi & login dengan JWT + refresh token | `bikin schema database 6 tabel + constraint & index` |
| 3 | 2026-12-07 | Backend: endpoint kafe, rencana nongkrong, ulasan, pengguna, statistik, server Express + smoke test; klien: model data, Retrofit, SessionManager, refresh token otomatis | `tambah endpoint kafe (search + kafe terdekat)` |
| 4 | 2026-12-14 | Klien: repository, navigasi & login/registrasi, beranda LBS, daftar & detail kafe + ulasan, rencana nongkrong + peserta, profil & file lokal | `bikin halaman beranda + kafe terdekat (LBS)` |
| 5 | 2026-12-21 | Klien: dasbor admin, unit test, perbaikan UI, README & log progres, screenshot, perbaikan koneksi adb reverse, pemisahan backend ke repositori 0083_API_Nongskuy | `tambah README + log progres mingguan` |

---

## 11. Catatan Menjalankan Demo

- Jalankan `cd backend && npm start` **sebelum** membuka aplikasi. Tanpa backend, beranda
  menampilkan pesan “Tidak dapat menghubungi server”.
- Bila data contoh sudah berubah, kembalikan dengan `npm run db:seed`.
- Pastikan emulator menyala sebelum menekan Run agar Gradle mencetak baris
  `[nongskuy] adb reverse tcp:3000 aktif untuk emulator-5554`.
- Alamat API yang sedang dipakai aplikasi tertera di bagian bawah halaman login.
- Urutan demo yang saya pakai: login → beranda (kafe terdekat) → cari kafe → detail & ulasan →
  buat rencana → ajukan bergabung & setujui → simpan file lokal → login admin & dasbor.
- Skenario lengkap ada di [`docs/PANDUAN-DEMO.md`](docs/PANDUAN-DEMO.md).

---

## 12. Lisensi

Proyek ini dibuat untuk keperluan akademik (tugas akhir mata kuliah Pengembangan Aplikasi
Mobile). Data kafe pada `seed` hanya contoh untuk demonstrasi.
