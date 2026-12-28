# Software Requirements Specification (SRS)
## Aplikasi Nongskuy — Pencarian Kafe dan Teman Nongkrong Berbasis Lokasi di Yogyakarta

| Item | Keterangan |
| --- | --- |
| Nama aplikasi | Nongskuy |
| Jenis | Aplikasi Android (native) |
| Mata kuliah | Pengembangan Aplikasi Mobile |
| Penyusun | Gardian Athoya Rahman |
| Repository | `0083_Nongskuy` |
| Versi dokumen | 1.0 |
| Stack | Kotlin, Jetpack Compose, MVVM, Navigation Compose, Retrofit, Node.js + Express, PostgreSQL 18 |

---

## 1. Pendahuluan

### 1.1 Tujuan
Dokumen ini menjadi acuan kebutuhan perangkat lunak Aplikasi Nongskuy. Seluruh fitur yang
diimplementasikan pada kode program harus dapat ditelusuri kembali ke dokumen ini
(lihat Bagian 9 — Matriks Ketertelusuran), sesuai ketentuan pedoman bahwa *project harus
sama/selaras dengan SRS*.

### 1.2 Latar Belakang Masalah
Mahasiswa di Yogyakarta sering ingin menghabiskan waktu di kafe, tetapi tidak memiliki
teman yang sedang luang pada waktu yang sama. Di sisi lain, banyak kafe di Yogyakarta
yang belum terdokumentasi dengan baik sehingga calon pengunjung kesulitan memilih kafe
yang sesuai (lokasi, harga, fasilitas). Nongskuy hadir sebagai satu aplikasi yang
menggabungkan dua kebutuhan tersebut:

1. **Menemukan kafe terdekat** berdasarkan posisi pengguna (*Location Based Service*).
2. **Menemukan teman nongkrong** melalui mekanisme ajakan (rencana nongkrong) dengan
   persetujuan pembuat rencana.

### 1.3 Ruang Lingkup
Aplikasi terdiri atas dua bagian yang dikembangkan bersama:

| Bagian | Teknologi | Tanggung jawab |
| --- | --- | --- |
| Klien Android | Kotlin + Jetpack Compose | Seluruh antarmuka, Location Based Service, penyimpanan token dan file lokal |
| Layanan REST API | Node.js + Express + PostgreSQL | Autentikasi JWT, otorisasi peran, penyimpanan data, agregasi statistik |

Aplikasi **tidak** mencakup: pembayaran, pemesanan meja, chat real-time, dan moderasi
konten otomatis.

### 1.4 Definisi dan Singkatan
| Istilah | Arti |
| --- | --- |
| LBS | *Location Based Service* — layanan yang memanfaatkan posisi pengguna |
| JWT | *JSON Web Token* — token bertanda tangan untuk autentikasi |
| Access token | Token berumur pendek (15 menit) untuk mengakses endpoint terproteksi |
| Refresh token | Token berumur panjang (7 hari) untuk memperbarui access token |
| Rencana nongkrong | Ajakan berkumpul di sebuah kafe pada waktu tertentu (*hangout plan*) |
| Host | Pengguna pembuat rencana nongkrong |
| MVVM | *Model–View–ViewModel*, pola arsitektur pemisahan state dari UI |
| CRUDS | *Create, Read, Update, Delete, Search* |
| SRS | *Software Requirements Specification* |

---

## 2. Deskripsi Umum Sistem

### 2.1 Perspektif Produk
Nongskuy adalah aplikasi mandiri (*standalone*) yang berkomunikasi dengan satu layanan
REST API. Tidak ada integrasi ke sistem akademik atau layanan pihak ketiga, kecuali
aplikasi peta (Google Maps) yang dibuka melalui *intent* untuk navigasi ke lokasi kafe.

### 2.2 Aktor
| Aktor | Deskripsi | Hak akses |
| --- | --- | --- |
| **Pengunjung** (belum login) | Pengguna yang baru membuka aplikasi | Registrasi, login |
| **Pengguna** (`USER`) | Pengguna terdaftar | Semua fitur pencarian, membuat rencana, mengajukan bergabung, menulis ulasan, mengubah profil, mengelola file lokal |
| **Admin** (`ADMIN`) | Pengelola data | Seluruh hak Pengguna ditambah CRUD kafe, CRUD akun pengguna, dan dasbor statistik |

Pemisahan peran ini memenuhi ketentuan *Authorization: role-based UI, minimal 1 level peran*
(pedoman mengizinkan lebih dari satu peran; Nongskuy memakai dua peran).

### 2.3 Lingkungan Operasional
- Android 11 (API 30) sampai Android 16 (API 37), `compileSdk 37`, `targetSdk 37`.
- Emulator atau perangkat fisik dengan layanan Google Play (untuk Fused Location Provider).
- Server REST API berjalan di jaringan lokal; dari emulator diakses melalui `10.0.2.2`.
- PostgreSQL 18 sebagai basis data.

### 2.4 Batasan Perancangan
- Basis data **hanya** PostgreSQL melalui REST API. **Room dilarang** oleh pedoman dan
  tidak dipakai sama sekali; tidak ada penyimpanan relasional di perangkat.
- Seluruh navigasi halaman memakai **Navigation Compose**; aplikasi hanya memiliki satu
  `Activity`.
- Seluruh antarmuka memakai **Jetpack Compose** dengan **Material 3**.
- State setiap layar dikelola **ViewModel** dan diekspos sebagai `StateFlow`.

---

## 3. Kebutuhan Fungsional

Setiap kebutuhan diberi kode `FR-xx`. Prioritas: **W** (wajib), **S** (sebaiknya).

### 3.1 Autentikasi dan Sesi

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-01 | Pengguna dapat mendaftar dengan nama, email, password, dan nomor telepon opsional. Validasi dilakukan di klien dan server. | W |
| FR-02 | Pengguna dapat login dengan email dan password. Password disimpan sebagai hash bcrypt. | W |
| FR-03 | Server menerbitkan **access token JWT** (15 menit) dan **refresh token** (7 hari) setiap login/registrasi berhasil. | W |
| FR-04 | Klien menyimpan kedua token pada DataStore sehingga sesi bertahan setelah aplikasi ditutup. | W |
| FR-05 | Ketika access token kedaluwarsa (HTTP 401), klien otomatis menukar refresh token menjadi pasangan token baru lalu mengulang permintaan tanpa mengganggu pengguna. | W |
| FR-06 | Setiap refresh token hanya dapat dipakai satu kali (rotasi). Pemakaian ulang token lama ditolak dan seluruh sesi pengguna dicabut. | W |
| FR-07 | Pengguna dapat logout; refresh token dicabut di server dan seluruh data sesi dihapus dari perangkat. | W |
| FR-08 | Pengguna dapat mengubah password. Setelah berhasil, semua sesi dicabut dan pengguna harus login ulang. | S |
| FR-09 | Aplikasi menampilkan halaman login/registrasi sebagai tujuan awal ketika belum ada sesi, dan beranda ketika sesi tersedia. | W |

### 3.2 Otorisasi

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-10 | Server menolak permintaan tanpa token dengan HTTP 401 dan menolak peran yang tidak berhak dengan HTTP 403. | W |
| FR-11 | UI menyesuaikan diri dengan peran: menu **Dasbor Admin** dan aksi tambah/ubah/hapus kafe hanya tampil untuk `ADMIN`. | W |
| FR-12 | Hanya host rencana atau `ADMIN` yang dapat mengubah, menghapus, dan menyetujui peserta rencana. | W |
| FR-13 | Hanya pemilik ulasan atau `ADMIN` yang dapat mengubah dan menghapus ulasan. | W |

### 3.3 Pencarian Kafe Berbasis Lokasi

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-14 | Aplikasi meminta izin lokasi dan mengambil posisi perangkat melalui Fused Location Provider, dengan cadangan lokasi terakhir yang diketahui. | W |
| FR-15 | Server menghitung jarak pengguna ke setiap kafe memakai rumus Haversine dan mengisi `distanceKm`. | W |
| FR-16 | Endpoint `GET /cafes/nearby` mengembalikan kafe dalam radius tertentu, terdekat lebih dahulu. | W |
| FR-17 | Pengguna dapat mencari kafe berdasarkan nama, alamat, atau kecamatan (fitur *Search*). | W |
| FR-18 | Pengguna dapat memfilter kafe berdasarkan rentang harga (`MURAH`, `SEDANG`, `MAHAL`) dan mengurutkan berdasarkan jarak, rating, atau nama. | W |
| FR-19 | Detail kafe menampilkan foto, alamat, fasilitas, jam operasional, rating, dan tombol untuk membuka lokasi di Google Maps. | S |

### 3.4 Rencana Nongkrong

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-20 | Pengguna dapat membuat rencana nongkrong: judul, kafe, jadwal, jumlah maksimal peserta, preferensi peserta, dan deskripsi. | W |
| FR-21 | Jadwal rencana tidak boleh berada di masa lalu (validasi klien dan server). | W |
| FR-22 | Host dapat mengubah dan menghapus rencananya sendiri. | W |
| FR-23 | Host dapat mengubah status rencana (`OPEN`, `FULL`, `CANCELLED`, `COMPLETED`). | S |
| FR-24 | Pengguna dapat mencari rencana berdasarkan judul, deskripsi, atau nama kafe, serta memfilter berdasarkan status. | W |
| FR-25 | Pengguna dapat melihat rencana yang ia buat dan rencana yang ia ikuti. | S |

### 3.5 Keikutsertaan Peserta

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-26 | Pengguna lain dapat mengajukan diri bergabung dengan catatan opsional; status awal `PENDING`. | W |
| FR-27 | Host menyetujui (`APPROVED`) atau menolak (`REJECTED`) permintaan bergabung. | W |
| FR-28 | Host tidak dapat bergabung ke rencananya sendiri. | W |
| FR-29 | Pengajuan ditolak bila kuota sudah penuh atau pengguna sudah pernah mengajukan. | W |
| FR-30 | Status rencana otomatis menjadi `FULL` ketika jumlah peserta disetujui mencapai kuota, dan kembali `OPEN` bila peserta berkurang. | S |
| FR-31 | Peserta dapat membatalkan keikutsertaan; host/admin dapat mengeluarkan peserta. | W |

### 3.6 Ulasan Kafe

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-32 | Pengguna dapat menulis satu ulasan (rating 1–5 dan komentar) untuk setiap kafe. | W |
| FR-33 | Pengguna dapat mengubah dan menghapus ulasannya sendiri. | W |
| FR-34 | Setiap perubahan ulasan memperbarui `ratingAvg` dan `ratingCount` kafe secara otomatis. | W |
| FR-35 | Pengguna dapat melihat daftar "Ulasan Saya". | S |

### 3.7 Manajemen Data oleh Admin

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-36 | Admin dapat menambah, mengubah, dan menghapus kafe beserta koordinatnya. | W |
| FR-37 | Admin dapat mengisi koordinat kafe dari posisi perangkat saat ini. | S |
| FR-38 | Admin dapat mencari pengguna, mengubah peran, menonaktifkan akun, dan menghapus akun. | W |
| FR-39 | Admin dapat melihat ringkasan statistik: jumlah pengguna, kafe, rencana, ulasan, permintaan menunggu, sebaran status rencana, kafe rating tertinggi, dan rencana terbaru. | S |

### 3.8 Profil dan Penyimpanan File Lokal

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-40 | Pengguna dapat mengubah nama, nomor telepon, dan bio. | W |
| FR-41 | Pengguna dapat mengunggah foto profil dari galeri; berkas dikirim sebagai `multipart/form-data` dan disimpan server. | S |
| FR-42 | Aplikasi dapat **menyimpan** ringkasan rencana nongkrong menjadi berkas teks di penyimpanan internal (`files/exports`). | W |
| FR-43 | Aplikasi dapat **membaca kembali** berkas tersebut, menampilkan isinya, membagikannya, menyalinnya ke folder pilihan pengguna (Storage Access Framework), dan menghapusnya. | W |

### 3.9 Pencarian Data Pendukung (CRUDS)

| Kode | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-44 | Host/admin dapat mencari peserta rencana berdasarkan nama, email, atau catatan (fitur *Search*); pengguna non-host tetap hanya menerima peserta `APPROVED` yang cocok. | W |
| FR-45 | Pengguna dapat mencari ulasan berdasarkan komentar atau nama pengulas di detail kafe, serta berdasarkan nama kafe atau komentar di halaman "Ulasan Saya" (fitur *Search*). | W |

---

## 4. Kebutuhan Non-Fungsional

| Kode | Kebutuhan | Cara pemenuhan |
| --- | --- | --- |
| NFR-01 | Arsitektur MVVM: state terpisah dari UI | Setiap layar memiliki ViewModel dengan `StateFlow<UiState>`; Composable hanya membaca state dan meneruskan aksi |
| NFR-02 | Pemisahan lapisan data | `data/remote` (Retrofit), `data/local` (DataStore, file), `data/repository` (sumber data tunggal), `ui` (Composable + ViewModel) |
| NFR-03 | Kesalahan ditangani tanpa crash | `SafeApiCall` mengubah exception jaringan/HTTP menjadi `ApiResult.Failure`; UI menampilkan `ErrorView` dengan tombol coba lagi |
| NFR-04 | Validasi ganda | Validator di `core/Validators.kt` (diuji unit test) dan validator server di `backend/src/utils/validate.js` |
| NFR-05 | Keamanan kata sandi | bcrypt (10 salt rounds); hash tidak pernah dikirim ke klien |
| NFR-06 | Keamanan token | Access token berumur 15 menit; refresh token disimpan sebagai hash SHA-256 dan dirotasi setiap pemakaian |
| NFR-07 | Konsistensi visual | Tema Material 3 (`ui/theme`) dengan palet hijau–kopi, mode terang dan gelap |
| NFR-08 | Keterbacaan kode | Penamaan `camelCase` untuk variabel/fungsi, `PascalCase` untuk kelas, komentar berbahasa Indonesia pada alur non-trivial |
| NFR-09 | Responsif | Semua daftar memakai `LazyColumn` berkunci `id`; pemuatan beranda memakai `async` paralel |
| NFR-10 | Kualitas API | Format respons seragam, kode status HTTP tepat, pesan kesalahan berbahasa Indonesia |

---

## 5. Arsitektur Sistem

```
+-------------------------------------------------------------+
|                        ANDROID (Kotlin)                     |
|                                                             |
|  ui/screens/*  ──(event)──▶  ViewModel  ──▶ Repository      |
|       ▲                         │                │          |
|       └─────(StateFlow)─────────┘                │          |
|                                                  ▼          |
|                        data/remote (Retrofit)  data/local    |
|                         │  OkHttp + JWT          │          |
|                         │  Authenticator         │          |
+-------------------------┼────────────────────────┼----------+
                          │ HTTPS/HTTP             │ DataStore
                          ▼                        │ File I/O
+-------------------------------------------------------------+
|                    REST API (Node.js + Express)             |
|  routes ─▶ middleware (auth, role, upload) ─▶ services/utils |
|                              │                              |
|                              ▼                              |
|                        PostgreSQL 18                        |
+-------------------------------------------------------------+
```

Alur satu permintaan:
1. Composable memanggil fungsi ViewModel.
2. ViewModel memperbarui `UiState` (loading) dan memanggil repository pada `viewModelScope`.
3. Repository memanggil `NongskuyApi` (Retrofit). `AuthInterceptor` menambahkan access token.
4. Bila server membalas 401, `TokenAuthenticator` memakai refresh token untuk mendapatkan
   token baru dan mengulang permintaan.
5. Hasil dipetakan menjadi `ApiResult`, lalu `UiState` diperbarui sehingga UI direkomposisi.

---

## 6. Rancangan Antarmuka

| No | Layar | Rute Navigation Compose | Fungsi utama |
| --- | --- | --- | --- |
| 1 | Login | `login` | Autentikasi, akun demo |
| 2 | Registrasi | `register` | Pendaftaran akun + validasi |
| 3 | Beranda | `home` | Kafe terdekat, rencana mendatang, status izin lokasi |
| 4 | Daftar Kafe | `cafes` | Pencarian, filter harga, pengurutan |
| 5 | Detail Kafe | `cafes/{cafeId}` | Fasilitas, peta, ulasan, ajakan nongkrong |
| 6 | Form Kafe | `cafes/form?cafeId=` | Tambah/ubah kafe (admin) |
| 7 | Daftar Rencana | `plans` | Cakupan semua/saya/ikuti + filter status |
| 8 | Detail Rencana | `plans/{planId}` | Kuota, peserta, aksi bergabung, ekspor file |
| 9 | Form Rencana | `plans/form?planId=&cafeId=` | Buat/ubah rencana dengan pemilih kafe |
| 10 | Ulasan Saya | `reviews` | Ubah/hapus ulasan |
| 11 | Profil | `profile` | Identitas, foto, menu, logout |
| 12 | Ubah Profil | `profile/edit` | Nama, telepon, bio |
| 13 | File Lokal | `files` | Daftar, baca, bagikan, salin, hapus berkas |
| 14 | Dasbor Admin | `admin` | Statistik dan pintasan |
| 15 | Kelola Pengguna | `admin/users` | Pencarian, filter peran, hapus |
| 16 | Form Pengguna | `admin/users/form?userId=` | Tambah/ubah akun & peran |

---

## 7. Rancangan Basis Data (ringkas)

Enam tabel: `users`, `refresh_tokens`, `cafes`, `hangout_plans`, `plan_participants`, `reviews`.

Empat entitas utama yang saling terhubung dan tampil di UI:
1. **users** — identitas dan peran.
2. **cafes** — data kafe beserta koordinat (dasar fitur LBS).
3. **hangout_plans** — ajakan nongkrong, terhubung ke `users` (host) dan `cafes`.
4. **plan_participants** — relasi banyak-ke-banyak `users` × `hangout_plans` dengan status.
5. **reviews** — ulasan `users` terhadap `cafes` (entitas pendukung keempat utama).

Detail kolom, tipe, constraint, dan diagram ERD ada pada `docs/ERD.md`.

---

## 8. Ketentuan Pedoman vs Implementasi

| No | Ketentuan Pedoman | Implementasi di Nongskuy | Bukti (berkas) |
| --- | --- | --- | --- |
| 1 | Login & register, access token JWT, refresh token | `AuthRepository`, `auth.service.js`, `refresh_tokens` | `data/repository/AuthRepository.kt`, `backend/src/services/auth.service.js` |
| 2 | Role-based UI, minimal 1 level peran | Peran `ADMIN`/`USER`; menu admin bersyarat | `middleware/role.middleware.js`, `ui/navigation/MainNavHost.kt` |
| 3 | Multi-page hanya Navigator Compose | 16 rute pada 2 NavHost (autentikasi & utama) | `ui/navigation/Routes.kt`, `MainNavHost.kt` |
| 4 | Wajib MVVM | 16 ViewModel dengan `StateFlow` | `ui/screens/**/*ViewModel.kt` |
| 5 | Minimal 4 entitas utama saling terhubung + field dinamis | 4 entitas utama (+2 pendukung), relasi FK | `backend/sql/schema.sql` |
| 6 | Minimal 5 fitur CRUDS penuh | 5 modul: kafe, rencana, peserta, ulasan, pengguna (masing-masing Create, Read, Update, Delete, Search) | `docs/API.md` |
| 7 | Request & parsing JSON REST API | Retrofit + kotlinx.serialization | `data/remote/NongskuyApi.kt` |
| 8 | Database minimal MySQL (Postgres diizinkan) | PostgreSQL 18 | `backend/sql/schema.sql` |
| 9 | Simpan & baca file lokal | Ekspor rencana ke `files/exports`, baca/bagikan/salin/hapus | `data/local/LocalFileRepository.kt`, `ui/screens/profile/LocalFilesScreen.kt` |
| 10 | UI/UX hanya Jetpack Compose | 100% Compose + Material 3 | `app/src/main/java/com/nongskuy/app/ui` |

---

## 9. Matriks Ketertelusuran (SRS → Kode)

| Kebutuhan | Modul kode utama |
| --- | --- |
| FR-01, FR-02 | `LoginScreen`, `RegisterScreen`, `AuthViewModel`, `auth.routes.js` |
| FR-03 … FR-06 | `auth.service.js`, `ApiProvider.kt` (`AuthInterceptor`, `TokenAuthenticator`), `SessionManager` |
| FR-07 … FR-09 | `ProfileViewModel` (`logout`), `NongskuyApp` (pemilihan alur berdasarkan sesi) |
| FR-10 … FR-13 | `auth.middleware.js`, `role.middleware.js`, pemeriksaan kepemilikan di `plan.routes.js` & `review.routes.js` |
| FR-14 … FR-19 | `LocationProvider`, `HomeViewModel`, `CafeListViewModel`, `CafeDetailScreen`, `cafe.routes.js` (`distanceSql`) |
| FR-20 … FR-25 | `PlanFormViewModel`, `PlanListViewModel`, `plan.routes.js` |
| FR-26 … FR-31 | `PlanDetailViewModel`, `plan.routes.js` (transaksi peserta) |
| FR-32 … FR-35 | `CafeDetailViewModel`, `MyReviewsViewModel`, `review.routes.js` |
| FR-36 … FR-39 | `CafeFormViewModel`, `AdminDashboardViewModel`, `UserManagementViewModel`, `user.routes.js`, `stats.routes.js` |
| FR-40 … FR-43 | `ProfileEditViewModel`, `AuthRepository.uploadAvatar`, `LocalFileRepository`, `LocalFilesScreen` |
| FR-44 | `PlanDetailViewModel`, `plan.routes.js` (pencarian peserta) |
| FR-45 | `CafeDetailViewModel`, `MyReviewsViewModel`, `cafe.routes.js`, `review.routes.js` (pencarian ulasan) |

---

## 10. Rencana Pengujian

| Jenis | Alat | Cakupan |
| --- | --- | --- |
| Unit test klien | JUnit 4 (`./gradlew testDebugUnitTest`) | `Validators` (email, password, koordinat, peserta), `Coordinates` (Haversine) |
| Uji integrasi API | `npm run smoke-test` | 45 pemeriksaan: autentikasi, rotasi refresh token, otorisasi peran, CRUDS lima modul (termasuk pencarian peserta & ulasan), paginasi, validasi |
| Uji manual | Emulator Android 37 | Alur login → beranda (kafe terdekat) → detail kafe → buat rencana → ajukan bergabung → setujui → ulasan → ekspor file |
