# Panduan Demo & Antisipasi Pertanyaan Penguji

Dokumen ini berisi skenario demo 15–30 menit dan jawaban atas pertanyaan teknis yang
paling sering muncul saat presentasi project akhir.

---

## 1. Persiapan 10 Menit Sebelum Masuk Ruangan

```powershell
# 1. Pastikan PostgreSQL berjalan (Windows Service: MySQL84 tidak dipakai)
Get-Service postgresql-x64-18

# 2. Reset data contoh supaya tampilan konsisten
cd E:\PAMM\backend
npm run db:seed

# 3. Jalankan backend, biarkan terminal ini terbuka
npm start
```

```powershell
# 4. Buka Android Studio, jalankan emulator, lalu Run 'app'
#    (backend harus tetap hidup)
```

Checklist:

- [ ] Emulator sudah menyala dan aplikasi sudah terpasang.
- [ ] `http://localhost:3000/api/health` menampilkan `"database":"connected"`.
- [ ] Data contoh sudah di-*seed* (12 kafe, 10 rencana, 20 ulasan).
- [ ] Lokasi emulator sudah disetel: **Extended Controls → Location → Yogyakarta**
      (`-7.7956`, `110.3695`) lalu **Set Location**.
- [ ] Aplikasi dalam keadaan logout (agar demo login terlihat).

---

## 2. Skenario Demo (15 Menit)

### Bagian 1 — Autentikasi & Sesi (3 menit)

1. Buka aplikasi → tampil halaman **Login**.
2. Tekan kartu **“Login sebagai Pengguna”** → email dan password terisi otomatis.
3. Tekan **Masuk** → masuk ke **Beranda**.
4. Jelaskan: *“Setelah login, access token JWT 15 menit dan refresh token 7 hari disimpan
   di DataStore. Kalau token akses kedaluwarsa, aplikasi menukarnya otomatis tanpa saya
   login ulang.”*
5. Tutup aplikasi dari *Recents*, buka lagi → langsung masuk beranda (sesi bertahan).

### Bagian 2 — Location Based Service (3 menit)

1. Di Beranda, tunjukkan kartu **“Lokasi aktif”** beserta koordinat.
2. Tunjukkan daftar **“Kafe terdekat”** dan sebutkan jaraknya (mis. *Moka Coffee 0,7 km*).
3. Tekan **Lihat semua** → halaman **Kafe**, ubah pengurutan ke **Terdekat**.
4. Ubah lokasi emulator ke titik lain, tekan ikon **refresh** → urutan kafe berubah.
5. Jelaskan: *“Jarak dihitung di server memakai rumus Haversine pada query SQL, jadi
   pengurutan tetap akurat walau data kafe ribuan.”*

### Bagian 3 — CRUDS Kafe dan Pencarian (2 menit)

1. Pada halaman Kafe, ketik **“kopi”** pada kolom pencarian → daftar menyempit.
2. Pilih filter **Murah** → hasil menyesuaikan.
3. Buka salah satu kafe → **Detail Kafe**: foto, rating, fasilitas, jam buka, alamat.
4. Tekan **Buka di Maps** → aplikasi peta terbuka di lokasi kafe.

### Bagian 4 — Membuat Rencana Nongkrong (3 menit)

1. Dari Beranda tekan **Buat Rencana**.
2. Isi judul, tekan **Pilih kafe** → dialog pencarian kafe muncul → pilih kafe.
3. Tekan **Besok**, atur jam, jumlah peserta 4, preferensi **Semua**.
4. Coba isi tanggal kemarin → muncul pesan **“Jadwal tidak boleh di masa lalu”**
   (demonstrasi validasi).
5. Perbaiki tanggal, tekan **Buat Rencana** → kembali ke daftar rencana.

### Bagian 5 — Bergabung & Persetujuan Peserta (3 menit)

1. Logout, login sebagai **Sinta** (`sinta@nongskuy.id` / `Sinta123`).
2. Buka tab **Nongkrong** → buka rencana yang baru dibuat → **Ajukan Bergabung** →
   isi catatan → **Kirim**.
3. Tunjukkan status berubah menjadi **Menunggu**.
4. Logout, login kembali sebagai **Gardian** → buka rencana tersebut →
   pada daftar peserta tekan ikon **centang** untuk menyetujui.
5. Tunjukkan kuota bertambah dan status peserta menjadi **Disetujui**.
6. Jelaskan: *“Host tidak bisa bergabung ke rencananya sendiri, dan kuota dijaga dengan
   transaksi database agar tidak terjadi bentrok saat dua orang menyetujui bersamaan.”*

### Bagian 6 — Ulasan (1 menit)

1. Buka detail kafe → tulis ulasan bintang 5 + komentar → **Kirim Ulasan**.
2. Tunjukkan rating kafe berubah dan ulasan muncul di daftar.
3. Buka **Profil → Ulasan Saya** → ubah rating → simpan.

### Bagian 7 — File Lokal (2 menit)

1. Buka detail rencana → kartu **“Simpan detail rencana ke penyimpanan lokal”** →
   tekan **Simpan File**.
2. Buka **Profil → File Lokal** → tekan berkas → isi teks ditampilkan.
3. Tekan ikon **bagikan** → pilih aplikasi (mis. WhatsApp/Drive) atau ikon **salin**
   untuk menyimpan ke folder Download lewat dialog sistem.
4. Jelaskan: *“Berkas disimpan di penyimpanan internal aplikasi, dibaca ulang tanpa
   jaringan, dan bisa dibagikan lewat FileProvider.”*

### Bagian 8 — Peran Admin (1 menit)

1. Logout → login sebagai **Admin** (`admin@nongskuy.id` / `Admin123`).
2. Tunjukkan tab **Admin** muncul (role-based UI) beserta statistik.
3. **Kelola Pengguna** → cari “sinta” → ubah peran menjadi Admin → kembalikan ke Pengguna.
4. Masuk tab **Kafe** → tombol tambah/ubah/hapus terlihat (hanya untuk admin).

---

## 3. Antisipasi Pertanyaan Penguji

**T: Kenapa tidak memakai Room?**
J: Pedoman melarang Room. Seluruh data persisten berada di PostgreSQL dan diakses lewat
REST API. Di perangkat hanya ada DataStore untuk token sesi dan berkas teks untuk ekspor —
keduanya bukan basis data relasional.

**T: Jelaskan alur refresh token.**
J: Login menghasilkan access token (15 menit) dan refresh token (7 hari). Access token
dikirim di header `Authorization: Bearer`. Bila server membalas 401, OkHttp `Authenticator`
memanggil `POST /auth/refresh`, menyimpan pasangan token baru, lalu mengulang request lama.
Refresh token lama langsung dicabut (rotasi); bila token lama dipakai lagi, server mencabut
semua sesi pengguna sebagai tindakan pengamanan. Yang disimpan di database hanya hash
SHA-256 dari refresh token.

**T: Bagaimana MVVM diterapkan?**
J: Composable hanya menggambar `UiState` dan memanggil fungsi ViewModel. ViewModel memegang
`StateFlow<UiState>`, menjalankan `viewModelScope`, dan memanggil repository. Repository
satu-satunya yang menyentuh Retrofit/DataStore. Contoh paling jelas: `CafeListViewModel`
mengatur debounce pencarian 400 ms, filter, pengurutan, dan penghapusan, sementara
`CafeListScreen` hanya menampilkan state.

**T: Di mana Location Based Service-nya?**
J: `LocationProvider` memakai Fused Location Provider dengan fallback `LocationManager`.
Koordinat dikirim sebagai query `lat`/`lng`; server menghitung jarak Haversine di SQL dan
mengurutkan hasilnya (`GET /cafes/nearby`). Di klien ada juga `Coordinates.distanceToKm`
untuk perhitungan jarak lokal.

**T: Kenapa 4 entitas itu yang dipilih?**
J: `users`, `cafes`, `hangout_plans`, `plan_participants` adalah inti alur aplikasi:
pengguna membuat rencana di sebuah kafe, dan pengguna lain bergabung. `reviews` menambah
relasi pengguna–kafe, `refresh_tokens` mendukung autentikasi.

**T: Bagaimana integritas data dijaga?**
J: Foreign key dengan `ON DELETE CASCADE`, `CHECK` untuk enum dan rating 1–5, `UNIQUE`
untuk mencegah peserta ganda dan ulasan ganda, trigger `updated_at`, transaksi
`BEGIN/COMMIT` pada operasi peserta dengan `SELECT ... FOR UPDATE` agar kuota tidak bocor.

**T: Bagaimana aplikasi menangani server mati?**
J: `SafeApiCall` mengubah `IOException`/`UnknownHostException` menjadi pesan berbahasa
Indonesia dan UI menampilkan `ErrorView` dengan tombol **Coba Lagi**; aplikasi tidak crash.

**T: Apakah ada validasi di server juga?**
J: Ya, `validate.js` memeriksa setiap field dan mengembalikan 400 beserta daftar kesalahan
per-field (`errors[]`), yang dipetakan klien ke `FieldError` dan ditampilkan pada field
terkait.

**T: Bagaimana keamanan password?**
J: bcrypt dengan 10 salt rounds; hash tidak pernah dikirim ke klien. Ubah password mencabut
seluruh refresh token pengguna.

---

## 4. Rencana Cadangan Bila Ada Kendala

| Kendala | Solusi cepat |
| --- | --- |
| Server belum jalan | Jalankan `cd backend; npm start`, cek `http://localhost:3000/api/health` |
| Data berubah/hilang | `cd backend; npm run db:seed` |
| Login gagal / “Server tidak merespons” | 1) Pastikan backend hidup. 2) Pastikan emulator menyala sebelum menekan Run agar Gradle mencetak `[nongskuy] adb reverse tcp:3000 aktif`. 3) Bila perlu jalankan manual `adb reverse tcp:3000 tcp:3000` lalu Run lagi. 4) Alamat API yang dipakai aplikasi tertera di bagian bawah halaman login. |
| Lokasi tidak terdeteksi | Emulator: Extended Controls → Location → Set Location `-7.7956, 110.3695` |
| Emulator lambat | Tutup aplikasi lain; beri RAM emulator minimal 2 GB |
| Foto kafe tidak muncul | Emulator tanpa internet akan menampilkan ikon pengganti; data lain tetap normal |
| Upload foto gagal | Folder `backend/uploads` harus dapat ditulis |
