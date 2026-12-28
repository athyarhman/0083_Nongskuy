# Dokumentasi REST API — Nongskuy

Nongskuy adalah aplikasi mobile (Android) untuk mencari kafe di Yogyakarta, membuat ajakan
nongkrong, mengelola peserta, dan menulis ulasan. Seluruh data dilayani oleh satu REST API
berbasis **Node.js + Express** dengan database **PostgreSQL**, dan diakses aplikasi Android
melalui library HTTP (Retrofit/OkHttp).

| Item | Nilai |
| --- | --- |
| Base URL bawaan aplikasi Android | `http://127.0.0.1:3000/api` (diteruskan ke komputer dengan `adb reverse tcp:3000 tcp:3000`, dijalankan otomatis oleh Gradle saat build) |
| Base URL alternatif emulator | `http://10.0.2.2:3000/api` (pakai `-PapiBaseUrl=http://10.0.2.2:3000/api/` bila tidak memakai adb reverse) |
| Base URL (Postman / browser) | `http://localhost:3000/api` |
| Format data | JSON (`Content-Type: application/json`) |
| Autentikasi | JWT access token pada header `Authorization: Bearer <token>` |
| Upload file | `multipart/form-data`, disajikan kembali pada `/uploads/<nama-file>` |
| Health check | `GET /api/health` (publik, sekaligus bukti koneksi database) |

Semua endpoint `GET` **tidak memiliki request body**: parameternya dikirim sebagai query string
dan dirinci pada tabel **Query** di setiap endpoint. Endpoint `POST`, `PUT`, dan `PATCH`
menerima JSON, kecuali unggah foto profil yang memakai `multipart/form-data`.

> Alamat `10.0.2.2` adalah alias `localhost` komputer host dari dalam emulator Android.
> Bila diuji memakai perangkat fisik, ganti dengan IP LAN komputer, misalnya
> `http://192.168.1.10:3000/api`.
>
> Seluruh contoh respons pada dokumen ini memakai data ilustratif yang strukturnya sama
> persis dengan keluaran API (nama kafe dan pengguna hanya contoh, bukan isi database
> produksi).

---

## 1. Format Respons

API memakai **satu bentuk amplop (envelope)** untuk semua endpoint, sehingga sisi Android
cukup memiliki satu kelas generik (`ApiResponse<T>`) untuk membaca seluruh respons.

### 1.1 Amplop sukses

```json
{
  "success": true,
  "message": "Daftar kafe berhasil dimuat",
  "data": [],
  "meta": {
    "page": 1,
    "limit": 10,
    "total": 24,
    "totalPages": 3,
    "hasNext": true,
    "hasPrev": false
  }
}
```

| Field | Tipe | Wajib | Keterangan |
| --- | --- | --- | --- |
| `success` | boolean | ya | Selalu `true` pada respons sukses. |
| `message` | string | ya | Pesan siap tampil di `Toast`/`Snackbar`. |
| `data` | object \| array \| null | ya | Payload utama; `null` untuk aksi tanpa data (logout, hapus, ubah password). |
| `meta` | object | tidak | Hanya ada pada endpoint berpaginasi dan pada beberapa endpoint yang memberi konteks tambahan (`radiusKm`, `origin`, `canManage`, `averageRating`). |

Bentuk `meta` paginasi dihasilkan satu fungsi (`paginationMeta`) sehingga konsisten:

| Field | Tipe | Keterangan |
| --- | --- | --- |
| `page` | number | Halaman yang diminta (mulai 1). |
| `limit` | number | Jumlah baris per halaman. |
| `total` | number | Total baris yang cocok dengan filter. |
| `totalPages` | number | `ceil(total / limit)`. |
| `hasNext` | boolean | `page < totalPages`. |
| `hasPrev` | boolean | `page > 1`. |

### 1.2 Amplop error

```json
{
  "success": false,
  "message": "Data kafe belum valid",
  "errors": [
    { "field": "name", "message": "Nama kafe minimal 3 karakter" },
    { "field": "latitude", "message": "Latitude harus angka antara -90 dan 90" }
  ]
}
```

| Field | Tipe | Wajib | Keterangan |
| --- | --- | --- | --- |
| `success` | boolean | ya | Selalu `false`. |
| `message` | string | ya | Ringkasan kesalahan. |
| `errors` | array | tidak | Daftar kesalahan per field: `{ field, message }`. Ada bila validator mengumpulkan detail (validasi body, pelanggaran constraint). |
| `stack` | string | tidak | Hanya muncul pada status ≥ 500 ketika `NODE_ENV=development`. |

Catatan: pelanggaran constraint PostgreSQL juga diterjemahkan ke amplop ini. Misalnya
`UNIQUE` (kode `23505`) menjadi `errors: [{ field: "<nama_constraint>", message: "<detail>" }]`
dengan status 409.

### 1.3 Kode status HTTP yang dipakai

| Status | Makna | Contoh kasus |
| --- | --- | --- |
| `200 OK` | Berhasil. | Login, daftar kafe, detail rencana, **semua operasi DELETE**. |
| `201 Created` | Berhasil membuat data. | Register, buat kafe, buat rencana, ajukan bergabung, kirim ulasan, admin membuat akun. |
| `400 Bad Request` | Body/parameter tidak valid. | Field wajib kosong, rating di luar 1–5, `lat`/`lng` tidak dikirim ke `/cafes/nearby`, jadwal di masa lalu, `id` non-numerik. |
| `401 Unauthorized` | Token tidak ada / tidak valid / kedaluwarsa / dicabut. | Header `Authorization` hilang, access token lewat 15 menit, refresh token sudah dipakai. |
| `403 Forbidden` | Terautentikasi tetapi tidak berhak. | Bukan host mengubah rencana, pengguna biasa membuka `/users`, mengubah ulasan orang lain. |
| `404 Not Found` | Resource tidak ada. | Kafe/rencana/peserta/ulasan dengan `id` tertentu tidak ditemukan, endpoint tidak dikenal. |
| `409 Conflict` | Bentrok dengan state/keunikan data. | Email sudah terdaftar, ulasan ganda pada kafe yang sama, kuota peserta penuh, sudah mengajukan diri. |
| `500 Internal Server Error` | Kesalahan tak terduga. | Query gagal, koneksi database putus. |

> **Penting untuk sisi Android:** operasi `DELETE` **tidak** memakai status `204`. Server
> membalas `200` dengan `data: null` agar semua respons tetap melewati amplop yang sama dan
> tidak ada body kosong yang harus ditangani terpisah.

---

## 2. Autentikasi

Nongskuy memakai **dua token** dengan masa hidup berbeda.

| Token | Bentuk | Masa hidup | Disimpan di klien | Disimpan di server |
| --- | --- | --- | --- | --- |
| **Access token** | JWT HS256, klaim `sub`, `role`, `name`, `iss`, `exp` | **15 menit** (`JWT_ACCESS_EXPIRES`, default `15m`) | `SharedPreferences`/`EncryptedSharedPreferences` | Tidak disimpan (stateless) |
| **Refresh token** | JWT HS256 bertanda tangan secret berbeda, klaim `sub`, `jti`, `type: "refresh"` | **7 hari** (`JWT_REFRESH_DAYS`, default `7`) | `EncryptedSharedPreferences` | **Hash SHA-256** di tabel `refresh_tokens` |

Access token dikirim pada setiap request yang butuh login:

```
Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...
```

Refresh token bersifat **opaque bagi klien**: aplikasi tidak membaca isinya, hanya menyimpan
dan menukarkannya. Di server, token ini dicatat sebagai `token_hash` (SHA-256) + `jti` +
`expires_at` pada tabel `refresh_tokens`, sehingga isi tabel tidak bisa dipakai langsung bila
database bocor, dan sesi bisa dicabut kapan saja (`revoked_at`).

### 2.1 Alur refresh token (rotasi)

1. Aplikasi menyimpan `accessToken` beserta `expiresIn` (detik) dan `refreshExpiresAt` dari respons login.
2. Sebelum `expiresIn` habis (disarankan 1–2 menit lebih awal) atau saat menerima `401`, aplikasi memanggil `POST /auth/refresh` dengan `refreshToken` lama.
3. Server memverifikasi tanda tangan **dan** mencari `hash(refreshToken)` di tabel `refresh_tokens`. Bila baris ditemukan, belum `revoked_at`, dan belum kedaluwarsa, baris itu **dicabut** lalu sesi baru diterbitkan (access + refresh baru).
4. Server membalas pasangan token baru; aplikasi **menimpa** token lama. Refresh token lama sudah tidak berlaku (single use).
5. Bila tanda tangan valid tetapi hash **tidak ada** di database (indikasi token dipakai ulang/dicuri), server mencabut **semua** sesi aktif pengguna tersebut dan membalas `401` → aplikasi wajib kembali ke layar login.

Logout (`POST /auth/logout`) mencabut satu refresh token. Ubah password
(`POST /auth/change-password`) mencabut **semua** sesi pengguna, sehingga perangkat lain
terpaksa login ulang.

### 2.2 Objek sesi (dipakai `register`, `login`, `refresh`)

```json
{
  "user": {
    "id": 7,
    "name": "Rizky Ramadhan",
    "email": "rizky@mail.ugm.ac.id",
    "phone": "081234567890",
    "bio": "Mahasiswa Teknologi Informasi UGM, pemburu kopi manual brew.",
    "avatarUrl": "http://10.0.2.2:3000/uploads/avatar-7-1732456789012.jpg",
    "role": "USER",
    "createdAt": "2026-11-05T03:12:44.120Z"
  },
  "tokenType": "Bearer",
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiI3In0...",
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiI3In0...",
  "expiresIn": 900,
  "refreshExpiresAt": "2026-12-01T10:00:00.000Z"
}
```

| Field | Tipe | Keterangan |
| --- | --- | --- |
| `user` | object | Profil pemilik sesi (bentuk sama dengan `GET /auth/me`). |
| `tokenType` | string | Selalu `Bearer`. |
| `accessToken` | string | JWT untuk header `Authorization`. |
| `refreshToken` | string | Token sekali pakai untuk `POST /auth/refresh`. |
| `expiresIn` | number | Sisa umur access token dalam detik (dihitung dari klaim `exp`). |
| `refreshExpiresAt` | string (ISO 8601) | Waktu kedaluwarsa refresh token. |

`password_hash` **tidak pernah** keluar dari server; pemetaan baris database ke JSON dilakukan
di lapisan model (`toUserResponse`, `toCafeResponse`, dst.).

### 2.3 Ringkasan endpoint autentikasi

| Method | Path | Akses | Body | Respons sukses |
| --- | --- | --- | --- | --- |
| POST | `/auth/register` | Publik | `name`, `email`, `password`, `phone?`, `bio?` | `201` + objek sesi |
| POST | `/auth/login` | Publik | `email`, `password` | `200` + objek sesi |
| POST | `/auth/refresh` | Publik | `refreshToken` | `200` + objek sesi baru (rotasi) |
| POST | `/auth/logout` | Publik | `refreshToken?` | `200`, `data: null` |
| GET | `/auth/me` | Login | — | `200` + profil |
| PATCH | `/auth/me` | Login | `name?`, `phone?`, `bio?` | `200` + profil terbaru |
| POST | `/auth/me/avatar` | Login | `multipart/form-data` field `avatar` | `200` + profil terbaru |
| POST | `/auth/change-password` | Login | `currentPassword`, `newPassword` | `200`, `data: null` |

### 2.4 Detail endpoint autentikasi

#### POST /auth/register

**Akses:** Publik
**Body (JSON):**

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `name` | string | ya | 3–100 karakter (di-`trim`). |
| `email` | string | ya | Format email valid; diubah ke huruf kecil; **unik**. |
| `password` | string | ya | Minimal 8 karakter, **harus memuat huruf dan angka**. |
| `phone` | string | tidak | Maksimal 25 karakter. |
| `bio` | string | tidak | Maksimal 500 karakter. |

```json
{
  "name": "Rizky Ramadhan",
  "email": "rizky@mail.ugm.ac.id",
  "password": "nongskuy2026",
  "phone": "081234567890",
  "bio": "Mahasiswa Teknologi Informasi UGM, pemburu kopi manual brew."
}
```

**Respons `201`:** objek sesi (lihat 2.2) dengan `message: "Registrasi berhasil. Selamat bergabung di Nongskuy!"`.
Peran selalu `USER` (tidak bisa diatur dari body).

**Catatan:** email duplikat → `409`. Password tanpa angka/huruf → `400` dengan
`errors[].field = "password"`.

#### POST /auth/login

**Akses:** Publik
**Body (JSON):**

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `email` | string | ya | Format email valid. |
| `password` | string | ya | Tidak boleh kosong (tanpa batas panjang di sisi login). |

```json
{
  "email": "rizky@mail.ugm.ac.id",
  "password": "nongskuy2026"
}
```

**Respons `200`:** objek sesi, `message: "Login berhasil"`.

**Catatan:** email tidak dikenal **dan** password salah sama-sama dibalas `401` dengan pesan
`"Email atau password salah"` (tidak membocorkan email mana yang terdaftar). Akun dengan
`is_active = false` → `403` `"Akun ini sedang dinonaktifkan oleh admin"`.

#### POST /auth/refresh

**Akses:** Publik (cukup dengan refresh token)
**Body (JSON):**

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `refreshToken` | string | ya | Harus token yang pernah diterbitkan server. |

```json
{
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiI3In0..."
}
```

**Respons `200`:** objek sesi baru (access + refresh baru), `message: "Token berhasil diperbarui"`.

**Catatan:** token kedaluwarsa, tanda tangan salah, sudah dicabut, atau tidak dikenali →
`401`. Token lama langsung dicabut saat rotasi, jadi **jangan** memakai `refreshToken` yang
sama dua kali secara paralel (mis. dua `Retrofit` call bersamaan) — gunakan `Mutex`/`synchronized`
di sisi Android.

#### POST /auth/logout

**Akses:** Publik (tidak mewajibkan access token)
**Body (JSON, opsional):**

```json
{
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiI3In0..."
}
```

**Respons `200`:** `data: null`, `message: "Logout berhasil"`.

**Catatan:** idempoten. Body kosong atau token yang sudah dicabut tetap dibalas `200`, karena
tujuan logout adalah memastikan token tidak bisa dipakai lagi. Aplikasi tetap harus menghapus
token dari penyimpanan lokal setelahnya.

#### GET /auth/me

**Akses:** Login
**Query parameter:** tidak ada.

**Respons `200`:**

```json
{
  "success": true,
  "message": "Profil berhasil dimuat",
  "data": {
    "id": 7,
    "name": "Rizky Ramadhan",
    "email": "rizky@mail.ugm.ac.id",
    "phone": "081234567890",
    "bio": "Mahasiswa Teknologi Informasi UGM, pemburu kopi manual brew.",
    "avatarUrl": "http://10.0.2.2:3000/uploads/avatar-7-1732456789012.jpg",
    "role": "USER",
    "createdAt": "2026-11-05T03:12:44.120Z"
  }
}
```

**Catatan:** data pengguna selalu dibaca ulang dari database (bukan hanya dari klaim JWT),
sehingga perubahan nama/role langsung terlihat. `isActive` **tidak** disertakan di sini.

#### PATCH /auth/me

**Akses:** Login
**Body (JSON):**

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `name` | string | tidak | 3–100 karakter. |
| `phone` | string | tidak | Maksimal 25 karakter. |
| `bio` | string | tidak | Maksimal 500 karakter. |

```json
{
  "name": "Rizky R.",
  "bio": "Suka ngopi sore di sekitar Sleman."
}
```

**Respons `200`:** profil terbaru (bentuk sama dengan `GET /auth/me`), `message: "Profil berhasil diperbarui"`.

**Catatan:** hanya `name`, `phone`, dan `bio` yang diproses; field lain (`email`, `role`)
diabaikan. Body kosong / semua field kosong → `400` `"Tidak ada data yang diubah"`. Field
string kosong (`""`) dianggap tidak dikirim, jadi nomor telepon tidak bisa dikosongkan lewat
endpoint ini.

#### POST /auth/me/avatar

**Akses:** Login
**Body:** `multipart/form-data` — **bukan JSON**.

| Field | Tipe | Wajib | Aturan |
| --- | --- | --- | --- |
| `avatar` | file | ya | JPEG/PNG/WebP, maksimal **5 MB**. |

```powershell
curl.exe -X POST "http://localhost:3000/api/auth/me/avatar" `
  -H "Authorization: Bearer $token" `
  -F "avatar=@C:\foto\profil.jpg"
```

**Respons `200`:** profil terbaru dengan `avatarUrl` berisi URL publik, `message: "Foto profil berhasil diperbarui"`.
Field `avatar` tidak dikirim → `400` `"File foto tidak ditemukan. Kirim file pada field "avatar"."`
File > 5 MB atau MIME tidak didukung → `400`.

**Catatan:** nama file dibuat unik oleh server dan disajikan statis pada `/uploads/...`;
`avatarUrl` disusun dari `PUBLIC_BASE_URL` (default `http://10.0.2.2:3000`) agar bisa langsung
dimuat Glide/Picasso di emulator.

#### POST /auth/change-password

**Akses:** Login
**Body (JSON):**

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `currentPassword` | string | ya | Harus cocok dengan password sekarang. |
| `newPassword` | string | ya | Minimal 8 karakter, harus memuat huruf dan angka. |

```json
{
  "currentPassword": "nongskuy2026",
  "newPassword": "kopiKlotok99"
}
```

**Respons `200`:** `data: null`, `message: "Password berhasil diubah. Silakan login kembali."`

**Catatan:** password lama salah → `400` `"Password saat ini tidak sesuai"`. Setelah berhasil,
**semua** refresh token pengguna dicabut, sehingga aplikasi harus mengarahkan pengguna ke
layar login dan menghapus token lokal.

---

## 3. Resource Kafe

Data kafe di Yogyakarta beserta koordinat, jam buka, fasilitas, dan rating agregat. Semua
endpoint baca bersifat publik; penulisan khusus `ADMIN`. Nama field JSON memakai **camelCase**
(`priceRange`, `openTime`, `ratingAvg`), sedangkan nama kolom database memakai **snake_case**
(`price_range`, `open_time`, `rating_avg`).

| Method | Path | Akses | Ringkasan |
| --- | --- | --- | --- |
| GET | `/cafes` | Publik | Daftar + cari + filter + urut + paginasi (opsional jarak). |
| GET | `/cafes/nearby` | Publik | Kafe dalam radius `radiusKm` dari `lat`/`lng`. |
| GET | `/cafes/:id` | Publik | Detail satu kafe (opsional jarak). |
| POST | `/cafes` | Admin | Tambah kafe. |
| PUT | `/cafes/:id` | Admin | Ubah sebagian/seluruh field kafe. |
| DELETE | `/cafes/:id` | Admin | Hapus kafe. |
| GET | `/cafes/:id/reviews` | Publik (opsional login) | Ulasan sebuah kafe + rata-rata rating. |
| POST | `/cafes/:id/reviews` | Login | Kirim ulasan (satu per pengguna per kafe). |

#### GET /cafes

**Akses:** Publik

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `page` | int | `1` | Minimal 1, maksimal 10.000. |
| `limit` | int | `10` | 1–100. |
| `q` | string | — | Cari pada `name`, `address`, dan `district` (case-insensitive, `LIKE %q%`). |
| `district` | string | — | Filter kecamatan persis (case-insensitive), mis. `Sleman`. |
| `priceRange` | string | — | `MURAH` \| `SEDANG` \| `MAHAL` (otomatis di-uppercase). |
| `sort` | string | `name` | `name` \| `distance` \| `rating` \| `newest`. |
| `lat` | number | — | Lintang pengguna (−90…90). Harus dikirim bersama `lng`. |
| `lng` | number | — | Bujur pengguna (−180…180). Harus dikirim bersama `lat`. |

**Contoh request:**

```
GET http://10.0.2.2:3000/api/cafes?lat=-7.7828&lng=110.3671&sort=distance&limit=2&priceRange=MURAH
```

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Daftar kafe berhasil dimuat",
  "data": [
    {
      "id": 12,
      "name": "Kopi Klotok",
      "address": "Jl. Kaliurang KM 16, Pakem, Sleman",
      "district": "Sleman",
      "latitude": -7.6479,
      "longitude": 110.4187,
      "priceRange": "MURAH",
      "openTime": "07:00",
      "closeTime": "20:00",
      "facilities": ["WiFi", "Mushola", "Parkir Luas", "Outdoor"],
      "description": "Kafe bernuansa sawah dengan kopi tubruk dan pisang goreng hangat.",
      "photoUrl": "http://10.0.2.2:3000/uploads/kopi-klotok.jpg",
      "ratingAvg": 4.6,
      "ratingCount": 28,
      "distanceKm": 3.42,
      "createdBy": 1,
      "createdAt": "2026-11-10T02:15:00.000Z",
      "updatedAt": "2026-11-10T02:15:00.000Z"
    },
    {
      "id": 4,
      "name": "Sagan Kopi",
      "address": "Jl. Sagan No. 1, Terban, Gondokusuman",
      "district": "Yogyakarta",
      "latitude": -7.7818,
      "longitude": 110.3785,
      "priceRange": "SEDANG",
      "openTime": "08:00",
      "closeTime": "23:00",
      "facilities": ["WiFi", "AC", "Colokan", "Indoor"],
      "description": "Kedai kopi dekat kampus dengan meja kerja dan colokan di tiap sudut.",
      "photoUrl": null,
      "ratingAvg": 4.3,
      "ratingCount": 41,
      "distanceKm": 1.28,
      "createdBy": null,
      "createdAt": "2026-11-08T04:30:00.000Z",
      "updatedAt": "2026-11-20T09:10:00.000Z"
    }
  ],
  "meta": {
    "page": 1,
    "limit": 2,
    "total": 18,
    "totalPages": 9,
    "hasNext": true,
    "hasPrev": false
  }
}
```

**Catatan:**

- `distanceKm` bernilai `null` bila `lat`/`lng` tidak dikirim atau tidak valid (lihat bagian 10).
- `sort=distance` hanya efektif bila koordinat dikirim; bila tidak, server jatuh ke urutan `c.name ASC`.
- `total` dihitung dengan `COUNT(*) OVER()` pada query yang sama, jadi tidak perlu request `COUNT` terpisah (detail di bagian 10.2). Nilai ini diambil dari baris pertama hasil; bila `page` melewati batas sehingga `data` kosong, `total` yang dikembalikan bernilai `0` — batasi navigasi halaman dengan `meta.totalPages`.
- `facilities` disimpan sebagai teks dipisah koma di database dan diubah menjadi array JSON oleh model.

#### GET /cafes/nearby

**Akses:** Publik

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `lat` | number | **wajib** | Lintang pengguna (−90…90). |
| `lng` | number | **wajib** | Bujur pengguna (−180…180). |
| `radiusKm` | number | `25` | Radius pencarian dalam kilometer. |
| `limit` | int | `20` | 1–50. |

**Contoh request:**

```
GET http://10.0.2.2:3000/api/cafes/nearby?lat=-7.7828&lng=110.3671&radiusKm=5&limit=5
```

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Kafe dalam radius 5 km berhasil dimuat",
  "data": [
    {
      "id": 4,
      "name": "Sagan Kopi",
      "address": "Jl. Sagan No. 1, Terban, Gondokusuman",
      "district": "Yogyakarta",
      "latitude": -7.7818,
      "longitude": 110.3785,
      "priceRange": "SEDANG",
      "openTime": "08:00",
      "closeTime": "23:00",
      "facilities": ["WiFi", "AC", "Colokan", "Indoor"],
      "description": "Kedai kopi dekat kampus dengan meja kerja dan colokan di tiap sudut.",
      "photoUrl": null,
      "ratingAvg": 4.3,
      "ratingCount": 41,
      "distanceKm": 1.28,
      "createdBy": null,
      "createdAt": "2026-11-08T04:30:00.000Z",
      "updatedAt": "2026-11-20T09:10:00.000Z"
    }
  ],
  "meta": {
    "radiusKm": 5,
    "origin": { "lat": -7.7828, "lng": 110.3671 }
  }
}
```

**Catatan:** `lat`/`lng` hilang atau tidak valid → `400`
`"Parameter lat dan lng wajib dikirim dengan nilai yang valid"`. `radiusKm` non-numerik
diam-diam memakai default 25 (dibaca dengan `parseFloat(...) || 25`). Hasil selalu urut dari
yang terdekat dan **tidak** berpaginasi (`meta` berisi `radiusKm` + `origin`, bukan meta paginasi).

#### GET /cafes/:id

**Akses:** Publik

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `lat` | number | — | Untuk menghitung `distanceKm`. |
| `lng` | number | — | Untuk menghitung `distanceKm`. |

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Detail kafe berhasil dimuat",
  "data": {
    "id": 12,
    "name": "Kopi Klotok",
    "address": "Jl. Kaliurang KM 16, Pakem, Sleman",
    "district": "Sleman",
    "latitude": -7.6479,
    "longitude": 110.4187,
    "priceRange": "MURAH",
    "openTime": "07:00",
    "closeTime": "20:00",
    "facilities": ["WiFi", "Mushola", "Parkir Luas", "Outdoor"],
    "description": "Kafe bernuansa sawah dengan kopi tubruk dan pisang goreng hangat.",
    "photoUrl": "http://10.0.2.2:3000/uploads/kopi-klotok.jpg",
    "ratingAvg": 4.6,
    "ratingCount": 28,
    "distanceKm": 3.42,
    "createdBy": 1,
    "createdAt": "2026-11-10T02:15:00.000Z",
    "updatedAt": "2026-11-10T02:15:00.000Z"
  }
}
```

**Catatan:** id tidak ada → `404` `"Kafe tidak ditemukan"`. `id` non-numerik → `400`
`"Format identifier tidak valid."` (error PostgreSQL `22P02` diterjemahkan middleware).

#### POST /cafes

**Akses:** Admin (`role = ADMIN`)

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `name` | string | ya | Minimal 3 karakter. |
| `address` | string | ya | Tidak boleh kosong. |
| `latitude` | number | ya | −90…90. |
| `longitude` | number | ya | −180…180. |
| `district` | string | tidak | Maksimal 80 karakter (batas kolom). |
| `priceRange` | string | tidak | `MURAH` \| `SEDANG` \| `MAHAL`; default `MURAH`. |
| `openTime` | string | tidak | Format `HH:mm` (00:00–23:59). |
| `closeTime` | string | tidak | Format `HH:mm`. |
| `facilities` | array<string> | tidak | Digabung menjadi teks dipisah koma. |
| `description` | string | tidak | Teks bebas. |
| `photoUrl` | string | tidak | URL gambar. |

```json
{
  "name": "Klinik Kopi",
  "address": "Jl. Kaliurang KM 7,8, Ngaglik, Sleman",
  "district": "Sleman",
  "latitude": -7.7005,
  "longitude": 110.4103,
  "priceRange": "SEDANG",
  "openTime": "10:00",
  "closeTime": "22:00",
  "facilities": ["WiFi", "Indoor", "Parkir Motor"],
  "description": "Kedai kopi dengan pendekatan manual brew dan ruang diskusi kecil."
}
```

**Respons `201`:** objek kafe lengkap (`createdBy` terisi id admin), `message: "Kafe berhasil ditambahkan"`.

**Catatan:** kesalahan validasi dikumpulkan sekaligus → `400` dengan `errors[]` per field,
mis. `{"field":"name","message":"Nama kafe minimal 3 karakter"}`. Pengguna dengan
`role = USER` → `403` dari middleware `requireRole('ADMIN')`.

#### PUT /cafes/:id

**Akses:** Admin
**Body:** sama seperti `POST /cafes`, tetapi **semua field opsional** (partial update). Field
yang tidak dikirim tidak diubah.

```json
{
  "priceRange": "MAHAL",
  "facilities": ["WiFi", "AC", "Colokan", "Meeting Room"],
  "closeTime": "23:30"
}
```

**Respons `200`:** objek kafe terbaru, `message: "Kafe berhasil diperbarui"`.

**Catatan:** body kosong → `400` `"Tidak ada data yang diubah"`. Bila `name` dikirim, tetap
harus ≥ 3 karakter. Id tidak ditemukan → `404`.

#### DELETE /cafes/:id

**Akses:** Admin
**Query parameter / body:** tidak ada.

**Respons `200`:**

```json
{
  "success": true,
  "message": "Kafe berhasil dihapus",
  "data": null
}
```

**Catatan:** rencana nongkrong dan ulasan yang menunjuk kafe ini **ikut terhapus** karena
foreign key `ON DELETE CASCADE`. Id tidak ada → `404`.

#### GET /cafes/:id/reviews

**Akses:** Publik; bila mengirim Bearer token, request tetap diproses (`optionalAuth`) —
hasilnya sama.

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `page` | int | `1` | Minimal 1. |
| `limit` | int | `20` | 1–100. |
| `q` | string | — | Cari pada `comment` ulasan **atau** nama pengulas. |

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Daftar ulasan berhasil dimuat",
  "data": [
    {
      "id": 45,
      "cafeId": 12,
      "cafeName": "Kopi Klotok",
      "planId": 31,
      "userId": 9,
      "userName": "Dinda Ayu Lestari",
      "userAvatarUrl": null,
      "rating": 5,
      "comment": "Sore-sore di sini adem banget, pisang gorengnya wajib coba.",
      "createdAt": "2026-11-24T11:45:10.500Z",
      "updatedAt": "2026-11-24T11:45:10.500Z"
    }
  ],
  "meta": {
    "page": 1,
    "limit": 20,
    "total": 28,
    "totalPages": 2,
    "hasNext": true,
    "hasPrev": false,
    "averageRating": 4.64
  }
}
```

**Catatan:** `averageRating` dihitung dari himpunan ulasan **setelah filter `q` diterapkan**,
jadi bila `q` dipakai angkanya adalah rata-rata hasil pencarian, bukan rata-rata seluruh kafe.
`data` diurutkan dari ulasan terbaru.

#### POST /cafes/:id/reviews

**Akses:** Login

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `rating` | int | ya | Bilangan bulat **1–5**. |
| `comment` | string | tidak | Maksimal **500** karakter. |
| `planId` | int | tidak | Referensi rencana asal ulasan (opsional). |

```json
{
  "rating": 5,
  "comment": "Sore-sore di sini adem banget, pisang gorengnya wajib coba.",
  "planId": 31
}
```

**Respons `201`:**

```json
{
  "success": true,
  "message": "Ulasan berhasil dikirim",
  "data": {
    "id": 45,
    "cafeId": 12,
    "cafeName": "Kopi Klotok",
    "planId": 31,
    "userId": 9,
    "userName": "Dinda Ayu Lestari",
    "userAvatarUrl": null,
    "rating": 5,
    "comment": "Sore-sore di sini adem banget, pisang gorengnya wajib coba.",
    "createdAt": "2026-11-24T11:45:10.500Z",
    "updatedAt": "2026-11-24T11:45:10.500Z"
  }
}
```

**Catatan:**

- Kafe tidak ada → `404`. Sudah pernah mengulas kafe ini → `409`
  `"Anda sudah memberi ulasan untuk kafe ini. Silakan ubah ulasan lama."` (aturan
  `UNIQUE (cafe_id, user_id)`).
- Setelah insert, server **menghitung ulang** `rating_avg` dan `rating_count` kafe dari tabel
  `reviews`, sehingga `GET /cafes/:id` langsung menampilkan angka baru.
- `planId` hanya dicatat sebagai referensi; server tidak memvalidasi bahwa rencana itu milik
  pengulas atau berlangsung di kafe tersebut.

---

## 4. Resource Rencana Nongkrong

`hangout_plans` menyimpan ajakan nongkrong: siapa host-nya, di kafe mana, kapan, berapa kuota,
dan statusnya. Respons sudah diperkaya data kafe + host + jumlah peserta agar UI tidak perlu
request tambahan. Endpoint baca memakai `optionalAuth` (hasil berbeda untuk pengguna login:
`isHost`, `myParticipantStatus`).

Status rencana: `OPEN`, `FULL`, `CANCELLED`, `COMPLETED`.

| Method | Path | Akses | Ringkasan |
| --- | --- | --- | --- |
| GET | `/plans` | Publik (opsional login) | Cari/filter daftar rencana + paginasi. |
| GET | `/plans/:id` | Publik (opsional login) | Detail rencana. |
| POST | `/plans` | Login | Buat rencana (otomatis `OPEN`, pembuat menjadi host). |
| PUT | `/plans/:id` | Host / Admin | Ubah rencana. |
| DELETE | `/plans/:id` | Host / Admin | Hapus rencana. |
| PATCH | `/plans/:id/status` | Host / Admin | Ubah status saja (`OPEN`, `FULL`, `CANCELLED`, `COMPLETED`). |

> **Catatan:** tidak ada endpoint `/plans/nearby`. Kafe terdekat diambil lewat
> `GET /cafes/nearby?lat=&lng=&radiusKm=`; untuk mengurutkan **rencana** berdasarkan jarak ke
> kafe-nya, gunakan `GET /plans?lat=&lng=&sort=distance`.

#### GET /plans

**Akses:** Publik; kirim Bearer token agar `isHost` dan `myParticipantStatus` terisi.

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `page` | int | `1` | Minimal 1, maksimal 10.000. |
| `limit` | int | `10` | 1–100. |
| `q` | string | — | Cari pada `title`, `description`, dan **nama kafe**. |
| `status` | string | — | `OPEN` \| `FULL` \| `CANCELLED` \| `COMPLETED`; nilai lain → `400`. |
| `cafeId` | int | — | Filter rencana pada satu kafe. |
| `hostId` | int | — | Filter rencana milik satu host. |
| `mine` | bool | — | `true`/`1` → hanya rencana yang **dibuat** pengguna login. |
| `joined` | bool | — | `true`/`1` → hanya rencana yang **diikuti** (status `PENDING`/`APPROVED`). |
| `upcoming` | bool | — | `true`/`1` → hanya `scheduled_at >= NOW()`. |
| `sort` | string | `soonest` | `soonest` \| `newest` \| `distance` \| `popular`. |
| `lat` | number | — | Untuk `distanceKm` dan `sort=distance`. |
| `lng` | number | — | Untuk `distanceKm` dan `sort=distance`. |

**Contoh request:**

```
GET http://10.0.2.2:3000/api/plans?upcoming=true&status=OPEN&sort=popular&limit=2
```

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Daftar rencana nongkrong berhasil dimuat",
  "data": [
    {
      "id": 31,
      "title": "Nongkrong sore di Kopi Klotok",
      "description": "Ngobrol santai sambil lihat sawah. Bawa jaket, sore di Pakem dingin.",
      "scheduledAt": "2026-11-27T09:00:00.000Z",
      "maxParticipants": 4,
      "approvedCount": 2,
      "status": "OPEN",
      "genderPreference": "ANY",
      "hostId": 7,
      "hostName": "Rizky Ramadhan",
      "hostAvatarUrl": "http://10.0.2.2:3000/uploads/avatar-7-1732456789012.jpg",
      "hostRating": null,
      "cafeId": 12,
      "cafeName": "Kopi Klotok",
      "cafeAddress": "Jl. Kaliurang KM 16, Pakem, Sleman",
      "cafePhotoUrl": "http://10.0.2.2:3000/uploads/kopi-klotok.jpg",
      "cafeLatitude": -7.6479,
      "cafeLongitude": 110.4187,
      "cafeFacilities": ["WiFi", "Mushola", "Parkir Luas", "Outdoor"],
      "distanceKm": 3.42,
      "isHost": true,
      "myParticipantStatus": null,
      "createdAt": "2026-11-24T10:02:11.010Z",
      "updatedAt": "2026-11-24T10:05:48.220Z"
    },
    {
      "id": 28,
      "title": "Diskusi tugas akhir di Sagan Kopi",
      "description": "Ruang indoor, colokan banyak. Target: bab 4 selesai.",
      "scheduledAt": "2026-11-26T05:00:00.000Z",
      "maxParticipants": 4,
      "approvedCount": 3,
      "status": "OPEN",
      "genderPreference": "ANY",
      "hostId": 9,
      "hostName": "Dinda Ayu Lestari",
      "hostAvatarUrl": null,
      "hostRating": null,
      "cafeId": 4,
      "cafeName": "Sagan Kopi",
      "cafeAddress": "Jl. Sagan No. 1, Terban, Gondokusuman",
      "cafePhotoUrl": null,
      "cafeLatitude": -7.7818,
      "cafeLongitude": 110.3785,
      "cafeFacilities": ["WiFi", "AC", "Colokan", "Indoor"],
      "distanceKm": 1.28,
      "isHost": false,
      "myParticipantStatus": "APPROVED",
      "createdAt": "2026-11-22T13:20:00.000Z",
      "updatedAt": "2026-11-23T02:11:00.000Z"
    }
  ],
  "meta": {
    "page": 1,
    "limit": 2,
    "total": 7,
    "totalPages": 4,
    "hasNext": true,
    "hasPrev": false
  }
}
```

**Catatan:**

- `approvedCount` = jumlah peserta berstatus `APPROVED` (host **tidak** dihitung sebagai peserta).
- `hostRating` selalu `null` saat ini: kolomnya tersedia di model, tetapi query tidak mengambil
  agregat rating host.
- `isHost` selalu `false` untuk request anonim; `myParticipantStatus` bernilai `null`,
  `PENDING`, `APPROVED`, `REJECTED`, atau `LEFT`.
- `mine=true`/`joined=true` tanpa token tidak akan cocok dengan baris apa pun.
- `sort=distance` tanpa koordinat jatuh ke `scheduled_at ASC`; bila koordinat ada, rencana tanpa
  jarak diletakkan di akhir (`NULLS LAST`).

#### GET /plans/:id

**Akses:** Publik (opsional login)

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `lat` | number | — | Untuk `distanceKm`. |
| `lng` | number | — | Untuk `distanceKm`. |

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Detail rencana berhasil dimuat",
  "data": {
    "id": 31,
    "title": "Nongkrong sore di Kopi Klotok",
    "description": "Ngobrol santai sambil lihat sawah. Bawa jaket, sore di Pakem dingin.",
    "scheduledAt": "2026-11-27T09:00:00.000Z",
    "maxParticipants": 4,
    "approvedCount": 2,
    "status": "OPEN",
    "genderPreference": "ANY",
    "hostId": 7,
    "hostName": "Rizky Ramadhan",
    "hostAvatarUrl": "http://10.0.2.2:3000/uploads/avatar-7-1732456789012.jpg",
    "hostRating": null,
    "cafeId": 12,
    "cafeName": "Kopi Klotok",
    "cafeAddress": "Jl. Kaliurang KM 16, Pakem, Sleman",
    "cafePhotoUrl": "http://10.0.2.2:3000/uploads/kopi-klotok.jpg",
    "cafeLatitude": -7.6479,
    "cafeLongitude": 110.4187,
    "cafeFacilities": ["WiFi", "Mushola", "Parkir Luas", "Outdoor"],
    "distanceKm": 3.42,
    "isHost": true,
    "myParticipantStatus": null,
    "createdAt": "2026-11-24T10:02:11.010Z",
    "updatedAt": "2026-11-24T10:05:48.220Z"
  }
}
```

**Catatan:** tidak ada → `404` `"Rencana nongkrong tidak ditemukan"`. Detail rencana berstatus
`CANCELLED`/`COMPLETED` tetap bisa dibuka (tidak difilter).

#### POST /plans

**Akses:** Login

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `title` | string | ya | 5–150 karakter. |
| `description` | string | tidak | Teks bebas (boleh kosong → `null`). |
| `cafeId` | int | ya | Bilangan bulat > 0 dan kafe harus ada. |
| `scheduledAt` | string (ISO 8601) | ya | Tanggal valid dan **tidak boleh di masa lalu** (toleransi 60 detik). |
| `maxParticipants` | int | ya | 2–20. |
| `genderPreference` | string | tidak | `ANY` \| `PRIA` \| `WANITA`; default `ANY`. |

```json
{
  "title": "Nongkrong sore di Kopi Klotok",
  "description": "Ngobrol santai sambil lihat sawah. Bawa jaket, sore di Pakem dingin.",
  "cafeId": 12,
  "scheduledAt": "2026-11-27T16:00:00+07:00",
  "maxParticipants": 4,
  "genderPreference": "ANY"
}
```

**Respons `201`:** objek rencana lengkap (bentuk sama dengan detail), `message: "Rencana nongkrong berhasil dibuat"`.

**Catatan:**

- Host diambil dari token (`host_id = req.user.id`); `hostId` di body diabaikan.
- Status **selalu** `OPEN` saat dibuat — `status` di body tidak dipakai walau lolos validasi.
  Gunakan `PATCH /plans/:id/status` untuk mengubahnya.
- `cafeId` tidak ada di database → `400` `"Kafe yang dipilih tidak ditemukan"` (bukan `404`).
- Kirim `lat`/`lng` di query string bila ingin `distanceKm` langsung terisi pada respons.

#### PUT /plans/:id

**Akses:** Host pemilik rencana **atau** Admin
**Body:** semua field opsional (partial update).

| Field | Tipe | Aturan validasi |
| --- | --- | --- |
| `title` | string | 5–150 karakter bila dikirim. |
| `description` | string | Bebas. |
| `cafeId` | int | > 0 dan kafe harus ada. |
| `scheduledAt` | string | Harus tanggal valid; **boleh di masa lalu** pada update. |
| `maxParticipants` | int | 2–20. |
| `genderPreference` | string | `ANY` \| `PRIA` \| `WANITA`. |
| `status` | string | `OPEN` \| `FULL` \| `CANCELLED` \| `COMPLETED`. |

```json
{
  "maxParticipants": 6,
  "scheduledAt": "2026-11-28T17:30:00+07:00",
  "notes": "Titik kumpul di parkiran kafe"
}
```

**Respons `200`:** objek rencana terbaru, `message: "Rencana nongkrong berhasil diperbarui"`.

**Catatan:** bukan host dan bukan admin → `403` `"Hanya pembuat rencana yang boleh mengubah data ini"`.
Body kosong → `400` `"Tidak ada data yang diubah"`. Field tak dikenal (mis. `notes`) diabaikan.
Menaikkan `maxParticipants` **tidak** otomatis mengubah status `FULL` menjadi `OPEN`; status
hanya disinkronkan oleh aksi peserta.

#### DELETE /plans/:id

**Akses:** Host pemilik rencana **atau** Admin
**Query parameter / body:** tidak ada.

**Respons `200`:**

```json
{
  "success": true,
  "message": "Rencana nongkrong berhasil dihapus",
  "data": null
}
```

**Catatan:** peserta rencana ikut terhapus (`ON DELETE CASCADE`), sedangkan ulasan yang
mereferensikan rencana ini tetap ada dengan `plan_id` menjadi `null` (`ON DELETE SET NULL`).
Bukan host/admin → `403`; id tidak ada → `404`.

#### PATCH /plans/:id/status

**Akses:** Host pemilik rencana **atau** Admin

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `status` | string | ya | `OPEN` \| `FULL` \| `CANCELLED` \| `COMPLETED` (case-insensitive). |

```json
{
  "status": "CANCELLED"
}
```

**Respons `200`:**

```json
{
  "success": true,
  "message": "Status rencana berhasil diperbarui",
  "data": {
    "id": 31,
    "status": "CANCELLED"
  }
}
```

**Catatan:** status tidak valid → `400` dengan daftar nilai yang diizinkan. Bukan host/admin →
`403` `"Hanya pembuat rencana yang boleh mengubah status"`. Endpoint ini sengaja mengembalikan
objek ringkas (`id`, `status`), bukan objek rencana penuh.

---

## 5. Resource Peserta

Tabel `plan_participants` adalah relasi many-to-many antara `users` dan `hangout_plans` dengan
status tersendiri: `PENDING` (mengajukan), `APPROVED` (disetujui), `REJECTED` (ditolak), `LEFT`
(tidak dipakai oleh endpoint saat ini — keluar berarti baris dihapus).

| Method | Path | Akses | Ringkasan |
| --- | --- | --- | --- |
| GET | `/plans/:id/participants` | Login | Daftar peserta (host melihat semua, pengguna lain hanya `APPROVED`); mendukung pencarian `q`. |
| POST | `/plans/:id/participants` | Login | Ajukan diri bergabung. |
| PATCH | `/plans/:id/participants/:participantId` | Host / Admin | Setujui atau tolak pengaju. |
| DELETE | `/plans/:id/participants/:participantId` | Peserta sendiri / Host / Admin | Keluarkan peserta (atau keluar sendiri). |

#### GET /plans/:id/participants

**Akses:** Login

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `q` | string | — | Cari pada nama peserta, email, atau catatan pengajuan. |

**Contoh respons (200) — dilihat host:**

```json
{
  "success": true,
  "message": "Daftar peserta berhasil dimuat",
  "data": [
    {
      "id": 88,
      "planId": 31,
      "planTitle": null,
      "planScheduledAt": null,
      "cafeName": null,
      "userId": 9,
      "userName": "Dinda Ayu Lestari",
      "userEmail": "dinda@mail.ugm.ac.id",
      "userAvatarUrl": null,
      "userBio": "Mahasiswa Ilmu Komunikasi UGM, suka kopi manual brew.",
      "status": "PENDING",
      "note": "Ikut ya, bawa kamera buat foto-foto.",
      "joinedAt": "2026-11-24T11:20:00.000Z"
    },
    {
      "id": 85,
      "planId": 31,
      "planTitle": null,
      "planScheduledAt": null,
      "cafeName": null,
      "userId": 11,
      "userName": "Bagas Prasetyo",
      "userEmail": "bagas@mail.ugm.ac.id",
      "userAvatarUrl": "http://10.0.2.2:3000/uploads/avatar-11-1732450000000.jpg",
      "userBio": "Anak DKV yang hobi hunting foto kafe.",
      "status": "APPROVED",
      "note": null,
      "joinedAt": "2026-11-23T08:30:00.000Z"
    }
  ],
  "meta": {
    "canManage": true
  }
}
```

**Catatan:**

- `meta.canManage` = `true` bila pemohon host rencana atau `ADMIN`. Bila `false`, server hanya
  mengembalikan peserta `APPROVED` (permintaan `PENDING` disembunyikan dari pengguna lain).
- Urutan: `PENDING` lebih dulu, lalu berdasarkan `joined_at` paling lama.
- Pencarian `q` tidak membedakan huruf besar/kecil dan tidak mengubah hak akses: pengguna
  non-host tetap hanya menerima peserta `APPROVED` yang cocok.
- `planTitle`, `planScheduledAt`, dan `cafeName` bernilai `null` pada endpoint ini karena query
  hanya menggabungkan tabel `users`; field tersebut disediakan model untuk pemakaian lain.
- Rencana tidak ada → `404`; tanpa token → `401`.

#### POST /plans/:id/participants

**Akses:** Login

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `note` | string | tidak | Dipotong otomatis maksimal **255** karakter. |

```json
{
  "note": "Ikut ya, bawa kamera buat foto-foto."
}
```

**Respons `201`:**

```json
{
  "success": true,
  "message": "Permintaan bergabung berhasil dikirim",
  "data": {
    "id": 88,
    "planId": 31,
    "planTitle": null,
    "planScheduledAt": null,
    "cafeName": null,
    "userId": 9,
    "userName": "Dinda Ayu Lestari",
    "userEmail": "dinda@mail.ugm.ac.id",
    "userAvatarUrl": null,
    "userBio": "Mahasiswa Ilmu Komunikasi UGM, suka kopi manual brew.",
    "status": "PENDING",
    "note": "Ikut ya, bawa kamera buat foto-foto.",
    "joinedAt": "2026-11-24T11:20:00.000Z"
  }
}
```

**Catatan:**

- Host mengajukan diri pada rencananya sendiri → `400` `"Anda adalah pembuat rencana ini"`.
- Status rencana bukan `OPEN` → `400` `"Rencana ini sudah berstatus FULL sehingga tidak bisa diikuti"`.
- Sudah berstatus `PENDING`/`APPROVED` → `409` `"Anda sudah mengajukan diri pada rencana ini"`.
- Kuota `APPROVED` sudah mencapai `max_participants` → `409` `"Kuota rencana ini sudah penuh"`.
- Pengguna yang pernah `REJECTED` boleh mengajukan ulang: baris lama di-`UPSERT`
  (`ON CONFLICT (plan_id, user_id) DO UPDATE`) kembali ke `PENDING` dengan `joined_at` baru.
- Seluruh pengecekan + insert berjalan dalam satu transaksi dengan `SELECT ... FOR UPDATE`
  pada baris rencana, sehingga dua pengguna yang mengajukan bersamaan tidak bisa menembus kuota.

#### PATCH /plans/:id/participants/:participantId

**Akses:** Host pemilik rencana **atau** Admin

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `status` | string | ya | Hanya `APPROVED` atau `REJECTED`. |

```json
{
  "status": "APPROVED"
}
```

**Respons `200`:**

```json
{
  "success": true,
  "message": "Peserta berhasil disetujui",
  "data": {
    "id": 88,
    "planId": 31,
    "planTitle": null,
    "planScheduledAt": null,
    "cafeName": null,
    "userId": 9,
    "userName": "Dinda Ayu Lestari",
    "userEmail": "dinda@mail.ugm.ac.id",
    "userAvatarUrl": null,
    "userBio": "Mahasiswa Ilmu Komunikasi UGM, suka kopi manual brew.",
    "status": "APPROVED",
    "note": "Ikut ya, bawa kamera buat foto-foto.",
    "joinedAt": "2026-11-24T11:20:00.000Z"
  }
}
```

**Catatan:**

- Status selain `APPROVED`/`REJECTED` → `400` `"Status harus APPROVED atau REJECTED"`.
- Bukan host dan bukan admin → `403` `"Hanya pembuat rencana yang boleh menyetujui peserta"`.
- `participantId` bukan milik `:id` tersebut → `404` `"Peserta tidak ditemukan pada rencana ini"`.
- Menyetujui saat kuota sudah penuh → `409` `"Kuota peserta sudah penuh, tidak bisa menyetujui lagi"`.
- **Efek samping:** setelah update, server menghitung ulang peserta `APPROVED`. Bila jumlahnya
  mencapai `max_participants` dan status rencana `OPEN`, status rencana otomatis menjadi `FULL`;
  sebaliknya bila rencana `FULL` dan jumlah turun di bawah kuota, status kembali `OPEN`.

#### DELETE /plans/:id/participants/:participantId

**Akses:** Peserta itu sendiri, Host, atau Admin
**Query parameter / body:** tidak ada.

**Respons `200`:**

```json
{
  "success": true,
  "message": "Peserta berhasil dikeluarkan dari rencana",
  "data": null
}
```

**Catatan:** baris peserta **dihapus** (bukan diubah menjadi `LEFT`), sehingga pengguna dapat
mengajukan diri lagi nanti. Bukan peserta tersebut dan bukan host/admin → `403`
`"Anda tidak berhak mengeluarkan peserta ini"`. Bila rencana berstatus `FULL` dan jumlah
`APPROVED` turun di bawah kuota, status otomatis kembali `OPEN`. Operasi memakai transaksi +
`FOR UPDATE` pada baris rencana.

---

## 6. Resource Ulasan

Ulasan per kafe. Satu pengguna hanya boleh punya **satu** ulasan untuk satu kafe
(`UNIQUE (cafe_id, user_id)`). Penulisan dan pembacaan ulasan sebuah kafe dilakukan lewat
`/cafes/:id/reviews` (bagian 3); file route `/reviews` menangani ulasan milik pengguna sendiri.

| Method | Path | Akses | Ringkasan |
| --- | --- | --- | --- |
| GET | `/reviews/me` | Login | Semua ulasan milik pengguna login; mendukung pencarian `q` (nama kafe / komentar). |
| PUT | `/reviews/:id` | Pemilik ulasan / Admin | Ubah rating & komentar. |
| DELETE | `/reviews/:id` | Pemilik ulasan / Admin | Hapus ulasan. |

#### GET /reviews/me

**Akses:** Login

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `page` | int | `1` | Minimal 1, maksimal 10.000. |
| `limit` | int | `20` | 1–100. |
| `q` | string | — | Cari pada nama kafe **atau** komentar ulasan. |

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Ulasan saya berhasil dimuat",
  "data": [
    {
      "id": 45,
      "cafeId": 12,
      "cafeName": "Kopi Klotok",
      "planId": 31,
      "userId": 9,
      "userName": "Dinda Ayu Lestari",
      "userAvatarUrl": null,
      "rating": 5,
      "comment": "Sore-sore di sini adem banget, pisang gorengnya wajib coba.",
      "createdAt": "2026-11-24T11:45:10.500Z",
      "updatedAt": "2026-11-24T11:45:10.500Z"
    }
  ],
  "meta": {
    "page": 1,
    "limit": 20,
    "total": 3,
    "totalPages": 1,
    "hasNext": false,
    "hasPrev": false
  }
}
```

**Catatan:** hanya ulasan milik `req.user.id`; diurutkan dari yang terbaru. Bila `q` diisi,
`meta.total` mengikuti jumlah hasil pencarian.

#### PUT /reviews/:id

**Akses:** Pemilik ulasan **atau** Admin

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `rating` | int | ya | Bilangan bulat 1–5. |
| `comment` | string | tidak | Maksimal 500 karakter. |

```json
{
  "rating": 4,
  "comment": "Tempatnya enak, tapi sore ini agak ramai."
}
```

**Respons `200`:** objek ulasan terbaru, `message: "Ulasan berhasil diperbarui"`.

**Catatan:** bukan pemilik dan bukan admin → `403` `"Anda hanya dapat mengubah ulasan milik sendiri"`.
`planId` **diabaikan** saat update (hanya `rating` dan `comment` yang ditulis). Setelah update,
`rating_avg`/`rating_count` kafe dihitung ulang.

#### DELETE /reviews/:id

**Akses:** Pemilik ulasan **atau** Admin
**Query parameter / body:** tidak ada.

**Respons `200`:**

```json
{
  "success": true,
  "message": "Ulasan berhasil dihapus",
  "data": null
}
```

**Catatan:** setelah delete, rating agregat kafe dihitung ulang sehingga bisa turun menjadi `0`
bila ulasan terakhir dihapus. Ulasan tidak ada → `404`; bukan pemilik → `403`.

---

## 7. Resource Pengguna (Admin)

Seluruh endpoint pada file route ini dilindungi **dua** middleware sekaligus
(`router.use(authenticate, requireRole('ADMIN'))`): tanpa token → `401`, token milik `USER` →
`403` `"Akses ditolak. Fitur ini hanya untuk peran: ADMIN"`.

| Method | Path | Akses | Ringkasan |
| --- | --- | --- | --- |
| GET | `/users` | Admin | Daftar pengguna + cari + filter role + paginasi. |
| GET | `/users/:id` | Admin | Detail satu pengguna. |
| POST | `/users` | Admin | Buat akun baru (boleh berperan `ADMIN`). |
| PUT | `/users/:id` | Admin | Ubah data pengguna, termasuk role, status aktif, dan password. |
| DELETE | `/users/:id` | Admin | Hapus akun (tidak boleh akun sendiri). |

#### GET /users

**Akses:** Admin

| Query | Tipe | Default | Keterangan |
| --- | --- | --- | --- |
| `page` | int | `1` | Minimal 1, maksimal 10.000. |
| `limit` | int | `10` | 1–100. |
| `q` | string | — | Cari pada `name` **atau** `email` (case-insensitive). |
| `role` | string | — | `ADMIN` \| `USER` (otomatis di-uppercase). |

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Daftar pengguna berhasil dimuat",
  "data": [
    {
      "id": 7,
      "name": "Rizky Ramadhan",
      "email": "rizky@mail.ugm.ac.id",
      "phone": "081234567890",
      "bio": "Mahasiswa Teknologi Informasi UGM, pemburu kopi manual brew.",
      "avatarUrl": "http://10.0.2.2:3000/uploads/avatar-7-1732456789012.jpg",
      "role": "USER",
      "createdAt": "2026-11-05T03:12:44.120Z",
      "isActive": true
    }
  ],
  "meta": {
    "page": 1,
    "limit": 10,
    "total": 23,
    "totalPages": 3,
    "hasNext": true,
    "hasPrev": false
  }
}
```

**Catatan:** khusus endpoint admin ini, tiap item mendapat field tambahan `isActive`
(di luar `toUserResponse` standar). Diurutkan dari `created_at DESC`.

#### GET /users/:id

**Akses:** Admin
**Query parameter:** tidak ada.

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Detail pengguna dimuat",
  "data": {
    "id": 7,
    "name": "Rizky Ramadhan",
    "email": "rizky@mail.ugm.ac.id",
    "phone": "081234567890",
    "bio": "Mahasiswa Teknologi Informasi UGM, pemburu kopi manual brew.",
    "avatarUrl": "http://10.0.2.2:3000/uploads/avatar-7-1732456789012.jpg",
    "role": "USER",
    "createdAt": "2026-11-05T03:12:44.120Z",
    "isActive": true
  }
}
```

**Catatan:** tidak ada → `404` `"Pengguna tidak ditemukan"`.

#### POST /users

**Akses:** Admin

| Field | Tipe | Wajib | Aturan validasi |
| --- | --- | --- | --- |
| `name` | string | ya | Minimal 3 karakter (di-`trim`). |
| `email` | string | ya | Format email valid, diubah ke huruf kecil, **unik**. |
| `password` | string | ya | Minimal 8 karakter. |
| `phone` | string | tidak | Maksimal 25 karakter. |
| `bio` | string | tidak | Maksimal 500 karakter. |
| `role` | string | tidak | `ADMIN` \| `USER`; default `USER`. |

```json
{
  "name": "Admin Nongskuy",
  "email": "admin@nongskuy.id",
  "password": "adminNongskuy1",
  "phone": "0274555123",
  "role": "ADMIN"
}
```

**Respons `201`:** objek pengguna baru, `message: "Akun pengguna berhasil dibuat"`.

**Catatan:** validasi di endpoint ini ditulis manual (bukan `validate()`), sehingga aturan
"harus memuat huruf dan angka" **tidak** berlaku di sini — cukup ≥ 8 karakter. Email duplikat →
`409` `"Email sudah terdaftar"`. Beberapa kesalahan field sekaligus → `400` dengan `errors[]`.

#### PUT /users/:id

**Akses:** Admin
**Body:** semua field opsional.

| Field | Tipe | Aturan validasi |
| --- | --- | --- |
| `name` | string | Minimal 3 karakter. |
| `email` | string | Format valid + unik (kecuali milik sendiri). |
| `phone` | string | Boleh dikirim `""` untuk mengosongkan (`null`). |
| `bio` | string | Boleh dikirim `""` untuk mengosongkan (`null`). |
| `role` | string | `ADMIN` \| `USER`. |
| `isActive` | boolean | `false` mencegah login pengguna tersebut. |
| `password` | string | Minimal 8 karakter; disimpan sebagai hash baru. |

```json
{
  "isActive": false,
  "bio": "Akun dinonaktifkan karena spam."
}
```

**Respons `200`:** objek pengguna terbaru, `message: "Data pengguna berhasil diperbarui"`.

**Catatan:** body kosong → `400` `"Tidak ada data yang diubah"`. Email milik pengguna lain →
`409` `"Email sudah dipakai pengguna lain"`. Id tidak ada → `404`. Menonaktifkan akun tidak
menghapus refresh token yang sudah diterbitkan, tetapi login berikutnya ditolak dan refresh
token tidak bisa menghasilkan sesi baru (pengguna harus `is_active = TRUE`).

#### DELETE /users/:id

**Akses:** Admin
**Query parameter / body:** tidak ada.

**Respons `200`:**

```json
{
  "success": true,
  "message": "Akun pengguna berhasil dihapus",
  "data": null
}
```

**Catatan:** menghapus akun sendiri → `400` `"Anda tidak dapat menghapus akun sendiri"`.
Id tidak ada → `404`. Dampak cascade: kafe yang dibuatnya tetap ada dengan `created_by = null`,
sedangkan rencana, peserta, ulasan, dan refresh token milik pengguna ikut terhapus
(`ON DELETE CASCADE`).

---

## 8. Resource Statistik

#### GET /stats/summary

**Akses:** Admin
**Query parameter:** tidak ada.

**Contoh respons (200):**

```json
{
  "success": true,
  "message": "Ringkasan dasbor berhasil dimuat",
  "data": {
    "summary": {
      "total_users": 23,
      "total_cafes": 18,
      "total_plans": 41,
      "total_reviews": 57,
      "pending_requests": 4
    },
    "plansByStatus": [
      { "status": "CANCELLED", "total": 2 },
      { "status": "COMPLETED", "total": 9 },
      { "status": "FULL", "total": 6 },
      { "status": "OPEN", "total": 24 }
    ],
    "topCafes": [
      {
        "id": 12,
        "name": "Kopi Klotok",
        "district": "Sleman",
        "ratingAvg": 4.64,
        "ratingCount": 28,
        "planCount": 7
      },
      {
        "id": 4,
        "name": "Sagan Kopi",
        "district": "Yogyakarta",
        "ratingAvg": 4.3,
        "ratingCount": 41,
        "planCount": 11
      }
    ],
    "recentPlans": [
      {
        "id": 41,
        "title": "Kopi malam di Sagan Kopi",
        "scheduledAt": "2026-11-25T13:00:00.000Z",
        "status": "OPEN",
        "cafeName": "Sagan Kopi",
        "hostName": "Bagas Prasetyo"
      }
    ]
  }
}
```

**Catatan:**

- Empat query dijalankan paralel (`Promise.all`) agar latensi dasbor tetap rendah.
- `summary` berisi kunci **snake_case** karena merupakan hasil langsung agregasi SQL, berbeda
  dari kunci lain yang camelCase. Sesuaikan nama field pada model Android
  (`@SerializedName("total_users")`) bila memakai Gson/Moshi.
- `plansByStatus` selalu memuat status yang benar-benar ada di tabel, diurutkan alfabetis —
  status tanpa rencana tidak muncul.
- `topCafes` = 5 kafe teratas berdasarkan `rating_avg` lalu `rating_count`; `planCount` adalah
  jumlah rencana di kafe tersebut.
- `recentPlans` = 5 rencana terbaru berdasarkan `created_at`.
- Tanpa token → `401`; token `USER` → `403`.

---

## 9. Contoh Alur Lengkap

Skenario: Rizky membuat rencana nongkrong, Dinda mengajukan bergabung, Rizky menyetujui, lalu
Dinda menulis ulasan. Semua contoh memakai **PowerShell** (`Invoke-RestMethod`) agar bisa
langsung dijalankan di Windows; padanan `curl` disertakan pada langkah 1.

```powershell
# ============================================================
# Persiapan
# ============================================================
$base = 'http://localhost:3000/api'          # ganti 10.0.2.2:3000 untuk emulator
$json = @{ 'Content-Type' = 'application/json' }
```

**1. Login host (Rizky) → simpan access token**

```powershell
$login = Invoke-RestMethod -Method Post -Uri "$base/auth/login" -Headers $json -Body (@{
  email    = 'rizky@mail.ugm.ac.id'
  password = 'nongskuy2026'
} | ConvertTo-Json)

$token  = $login.data.accessToken
$auth   = @{ Authorization = "Bearer $token" }
$me     = $login.data.user
Write-Host "Login sebagai $($me.name) (id=$($me.id), role=$($me.role))"
```

Padanan `curl` (memakai `curl.exe` agar tidak tertukar dengan alias `Invoke-WebRequest`):

```powershell
$body = '{"email":"rizky@mail.ugm.ac.id","password":"nongskuy2026"}'
curl.exe -s -X POST "http://localhost:3000/api/auth/login" `
  -H "Content-Type: application/json" `
  -d $body
```

**2. Ambil kafe terdekat dari posisi pengguna (radius 5 km)**

```powershell
$nearby = Invoke-RestMethod -Method Get `
  -Uri "$base/cafes/nearby?lat=-7.7828&lng=110.3671&radiusKm=5&limit=5" -Headers $auth

$nearby.data | Format-Table id, name, district, ratingAvg, distanceKm -AutoSize
$cafe = $nearby.data | Where-Object { $_.name -eq 'Kopi Klotok' } | Select-Object -First 1
$cafeId = $cafe.id
```

**3. Buat rencana nongkrong (host otomatis = Rizky)**

```powershell
$jadwal = (Get-Date).AddDays(2).Date.AddHours(16).ToString('yyyy-MM-ddTHH:mm:sszzz')

$plan = Invoke-RestMethod -Method Post -Uri "$base/plans" -Headers ($auth + $json) -Body (@{
  title            = 'Nongkrong sore di Kopi Klotok'
  description      = 'Ngobrol santai sambil lihat sawah. Bawa jaket, sore di Pakem dingin.'
  cafeId           = $cafeId
  scheduledAt      = $jadwal
  maxParticipants  = 4
  genderPreference = 'ANY'
} | ConvertTo-Json)

$planId = $plan.data.id
Write-Host "Rencana #$planId dibuat, status=$($plan.data.status), kuota=$($plan.data.maxParticipants)"
```

**4. Pengguna lain (Dinda) login lalu mengajukan bergabung**

```powershell
$login2 = Invoke-RestMethod -Method Post -Uri "$base/auth/login" -Headers $json -Body (@{
  email    = 'dinda@mail.ugm.ac.id'
  password = 'dinda2026'
} | ConvertTo-Json)
$auth2 = @{ Authorization = "Bearer $($login2.data.accessToken)" }

$join = Invoke-RestMethod -Method Post -Uri "$base/plans/$planId/participants" `
  -Headers ($auth2 + $json) -Body (@{
    note = 'Ikut ya, bawa kamera buat foto-foto.'
  } | ConvertTo-Json)

$participantId = $join.data.id
Write-Host "Pengajuan #$participantId dari $($join.data.userName) -> status $($join.data.status)"
```

**5. Host melihat daftar pengaju lalu menyetujui**

```powershell
Invoke-RestMethod -Method Get -Uri "$base/plans/$planId/participants" -Headers $auth |
  Select-Object -ExpandProperty data |
  Format-Table id, userName, status, joinedAt -AutoSize

$approve = Invoke-RestMethod -Method Patch `
  -Uri "$base/plans/$planId/participants/$participantId" `
  -Headers ($auth + $json) -Body (@{ status = 'APPROVED' } | ConvertTo-Json)

Write-Host "Status peserta: $($approve.data.status)"
```

**6. Dinda menulis ulasan untuk kafe tersebut**

```powershell
$review = Invoke-RestMethod -Method Post -Uri "$base/cafes/$cafeId/reviews" `
  -Headers ($auth2 + $json) -Body (@{
    rating  = 5
    comment = 'Sore-sore di sini adem banget, pisang gorengnya wajib coba.'
    planId  = $planId
  } | ConvertTo-Json)

Write-Host "Ulasan #$($review.data.id) tersimpan dengan rating $($review.data.rating)"
```

**7. Verifikasi dampaknya**

```powershell
# rating agregat kafe sudah diperbarui
(Invoke-RestMethod -Uri "$base/cafes/$cafeId" -Headers $auth).data |
  Select-Object name, ratingAvg, ratingCount

# rencana sekarang menampilkan approvedCount dan isHost
(Invoke-RestMethod -Uri "$base/plans/$planId" -Headers $auth).data |
  Select-Object id, status, approvedCount, maxParticipants, isHost
```

Ringkasan urutan endpoint:

| Langkah | Endpoint | Aktor | Status |
| --- | --- | --- | --- |
| 1 | `POST /auth/login` | Host | 200 |
| 2 | `GET /cafes/nearby` | Host | 200 |
| 3 | `POST /plans` | Host | 201 |
| 4 | `POST /plans/:id/participants` | Peserta | 201 |
| 5 | `PATCH /plans/:id/participants/:participantId` | Host | 200 |
| 6 | `POST /cafes/:id/reviews` | Peserta | 201 |
| 7 | `GET /cafes/:id`, `GET /plans/:id` | Host | 200 |

---

## 10. Catatan Implementasi

### 10.1 Jarak memakai rumus Haversine di SQL

`lat`/`lng` tidak disimpan, melainkan dihitung saat query dengan rumus Haversine
(jari-jari bumi 6371 km) dan dialiaskan `distance_km`:

```sql
(6371 * ACOS(
  GREATEST(-1.0, LEAST(1.0,
    COS(RADIANS($1)) * COS(RADIANS(c.latitude)) *
    COS(RADIANS(c.longitude) - RADIANS($2)) +
    SIN(RADIANS($1)) * SIN(RADIANS(c.latitude))
  ))
)) AS distance_km
```

- `GREATEST(-1.0, LEAST(1.0, ...))` mengunci argumen `ACOS` ke rentang validnya; tanpa ini
  galat pembulatan floating point bisa memicu `input is out of range` pada PostgreSQL.
- Koordinat divalidasi dulu (`readCoordinate`): harus numerik, `|lat| ≤ 90`, `|lng| ≤ 180`.
  Bila tidak valid, `distance_km` diisi `NULL::double precision` dan `distanceKm` menjadi `null`.
- Indeks parameter dibuat dinamis (`$1/$2`, `$2/$3`, ...) karena rumus yang sama dipakai pada
  query dengan urutan parameter berbeda (daftar, detail, nearby, rencana).
- `GET /cafes/nearby` membungkus query menjadi subquery (`SELECT * FROM (...) sub WHERE
  distance_km <= $3`) karena alias kolom belum boleh dipakai di `WHERE` pada level yang sama.
- Akurasi rumus ini cukup untuk skala kota; bukan pengganti fungsi PostGIS
  (`ST_DistanceSphere`) yang memakai model bumi lebih presisi.

### 10.2 `COUNT(*) OVER()` untuk paginasi

Endpoint `GET /cafes` dan `GET /plans` memakai **window function** `COUNT(*) OVER()` untuk
mendapatkan total baris pada query yang sama:

```sql
SELECT c.*, COUNT(*) OVER() AS total_count
FROM cafes c
WHERE ...
ORDER BY c.name ASC
LIMIT $n OFFSET $m;
```

Keuntungannya:

- Total dihitung **sebelum** `LIMIT` diterapkan, jadi `meta.total` tetap benar.
- Hanya **satu** round-trip ke database (bukan `SELECT` data + `SELECT COUNT(*)` terpisah).
- Tidak ada masalah parameter menganggur: query `COUNT` terpisah pada dasarnya tidak memakai
  parameter koordinat `lat`/`lng`, sehingga PostgreSQL menolak parameter yang tipenya tidak
  dapat disimpulkan. Dengan satu query, semua parameter tetap terpakai.
- Bila halaman melewati batas, `rows` kosong → `total` dianggap `0` pada implementasi
  (`rows.length > 0 ? Number(rows[0].total_count) : 0`).

Endpoint lain (`/users`, `/cafes/:id/reviews`, `/reviews/me`) memakai query `COUNT(*)` terpisah
karena tidak ada parameter koordinat yang perlu dipertahankan tipenya.

### 10.3 `BIGINT` dipetakan menjadi `number`

Driver `pg` mengembalikan `BIGINT` (OID `INT8 = 20`) sebagai **string** agar presisi 64-bit
tidak hilang. Di sisi Node, `db.js` mendaftarkan pemetaan tipe global:

```js
const { Pool, types } = require('pg');
types.setTypeParser(types.builtins.INT8, (value) => (value === null ? null : Number(value)));
```

Alasannya konkret: kolom `id`, `host_id`, `user_id`, dan hasil `COUNT(*)` adalah `BIGINT`.
Tanpa pemetaan ini, perbandingan hak akses seperti `plan.host_id === req.user.id` akan selalu
`false` (string vs number) sehingga host selalu mendapat `403`. Karena semua id aplikasi jauh di
bawah `Number.MAX_SAFE_INTEGER` (2^53−1), konversi ke `number` aman. Setiap model juga
menormalkan ulang dengan `Number(...)` sebagai lapisan pertahanan kedua, sehingga JSON yang
diterima Android berisi angka (`"id": 31`), bukan string.

### 10.4 Detail implementasi lain yang memengaruhi klien

| Topik | Perilaku |
| --- | --- |
| Format waktu | `TIMESTAMPTZ` dikirim sebagai string ISO 8601 UTC (`2026-11-27T09:00:00.000Z`). Klien mengonversi ke zona `Asia/Jakarta` untuk ditampilkan. |
| Jam buka | Kolom `TIME` dipotong menjadi `HH:mm` (mis. `08:00`), bukan `08:00:00`. |
| Fasilitas | Disimpan sebagai teks dipisah koma; API selalu mengembalikan **array** string. |
| Body kosong | `express.json()` menerima body kosong; endpoint update membalas `400` `"Tidak ada data yang diubah"`. |
| JSON rusak | `entity.parse.failed` diterjemahkan menjadi `400` `"Body request bukan JSON yang valid"`. |
| Batas body | Maksimal 2 MB untuk JSON; upload gambar maksimal 5 MB (JPEG/PNG/WebP). |
| Id non-numerik | Error PostgreSQL `22P02` → `400` `"Format identifier tidak valid."` |
| Constraint unik | Error `23505` → `409` dengan `errors[0].field` berisi nama constraint. |
| Foreign key | Error `23503` → `409` `"Data masih terhubung dengan data lain sehingga tidak bisa diproses."` |
| `optionalAuth` | Tanpa header `Bearer` → `req.user = null` (bukan `401`); token yang ada tetapi tidak valid tetap `401`. |
| Konsistensi transaksi | Aksi peserta memakai `withTransaction` (`BEGIN`/`COMMIT`/`ROLLBACK`) + `SELECT ... FOR UPDATE` pada baris rencana. |
| Static file | Hasil upload disajikan pada `GET /uploads/<nama-file>` (di luar prefix `/api`). |
| CORS | Diaktifkan global (`cors()`) agar mudah diuji dari Postman/browser. |
