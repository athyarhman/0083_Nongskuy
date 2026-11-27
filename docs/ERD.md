# Perancangan Basis Data Nongskuy

## 1. Gambaran Umum

Nongskuy menggunakan **PostgreSQL 18** sebagai basis data tunggal untuk seluruh fitur aplikasi
Android. Skema terdiri atas **6 tabel**: **4 entitas utama** — `users`, `cafes`, `hangout_plans`,
`plan_participants` — dan **2 entitas pendukung** — `reviews` (ulasan kafe) serta
`refresh_tokens` (sesi autentikasi).

Seluruh relasi antar tabel dinyatakan dengan **foreign key**, tidak ada relasi yang hanya
"disepakati" di level aplikasi. Kebijakan penghapusan dipilih sesuai makna bisnis:
`ON DELETE CASCADE` untuk data yang hidup-matinya bergantung pada induk (rencana → peserta,
pengguna → rencana/ulasan/token), dan `ON DELETE SET NULL` untuk referensi yang tidak boleh
ikut menghapus data lain (kafe → `created_by`, ulasan → `plan_id`).

Karakter data:

| Aspek | Keputusan desain |
| --- | --- |
| Penamaan | `snake_case` untuk tabel dan kolom; API menerjemahkan ke `camelCase`. |
| Primary key | `BIGSERIAL` (`BIGINT` + sequence) pada semua tabel. |
| Waktu | `TIMESTAMPTZ` (dengan zona waktu) agar tidak ambigu antara server dan perangkat. |
| Koordinat | `DOUBLE PRECISION` untuk `latitude`/`longitude`, dihitung jaraknya dengan Haversine. |
| Enum | `VARCHAR` + `CHECK (... IN (...))`, bukan tipe `ENUM` native, agar mudah ditambah nilai baru. |
| Nilai agregat | `rating_avg` dan `rating_count` didenormalisasi pada `cafes` untuk mempercepat daftar kafe. |

## 2. Diagram Relasi Entitas (ERD)

```mermaid
erDiagram
    users ||--o{ cafes : "created_by"
    users ||--o{ hangout_plans : "host_id"
    cafes ||--o{ hangout_plans : "cafe_id"
    hangout_plans ||--o{ plan_participants : "plan_id"
    users ||--o{ plan_participants : "user_id"
    cafes ||--o{ reviews : "cafe_id"
    users ||--o{ reviews : "user_id"
    hangout_plans |o--o{ reviews : "plan_id"
    users ||--o{ refresh_tokens : "user_id"

    users {
        bigserial id PK
        varchar(100) name
        varchar(150) email UK
        varchar(255) password_hash
        varchar(25) phone
        text bio
        text avatar_url
        varchar(20) role
        bool is_active
        timestamptz created_at
        timestamptz updated_at
    }

    refresh_tokens {
        bigserial id PK
        bigint user_id FK
        varchar(80) jti
        varchar(128) token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
        timestamptz created_at
    }

    cafes {
        bigserial id PK
        varchar(150) name
        text address
        varchar(80) district
        float8 latitude
        float8 longitude
        varchar(20) price_range
        time open_time
        time close_time
        text facilities
        text description
        text photo_url
        numeric rating_avg
        int4 rating_count
        bigint created_by FK
        timestamptz created_at
        timestamptz updated_at
    }

    hangout_plans {
        bigserial id PK
        varchar(150) title
        text description
        bigint host_id FK
        bigint cafe_id FK
        timestamptz scheduled_at
        int4 max_participants
        varchar(20) status
        varchar(20) gender_preference
        timestamptz created_at
        timestamptz updated_at
    }

    plan_participants {
        bigserial id PK
        bigint plan_id FK
        bigint user_id FK
        varchar(20) status
        varchar(255) note
        timestamptz joined_at
    }

    reviews {
        bigserial id PK
        bigint cafe_id FK
        bigint user_id FK
        bigint plan_id FK
        int4 rating
        text comment
        timestamptz created_at
        timestamptz updated_at
    }
```

Catatan pembacaan diagram:

- Simbol `||--o{` berarti **tepat satu** ke **nol atau banyak**; `|o--o{` berarti
  **nol atau satu** ke **nol atau banyak** (relasi opsional).
- Nama di sisi kanan garis adalah kolom foreign key yang menghubungkan kedua tabel.
- Relasi `users → cafes` digambar `||--o{` karena setiap kafe dicatat oleh satu akun admin;
  secara teknis `created_by` boleh `NULL` bila akun tersebut dihapus (`ON DELETE SET NULL`),
  sehingga di level database relasinya bersifat opsional.
- Relasi `hangout_plans → reviews` bersifat opsional: `reviews.plan_id` boleh `NULL` dan
  menjadi `NULL` bila rencana dihapus, sedangkan ulasannya tetap tersimpan.
- `numeric rating_avg` sesungguhnya bertipe `NUMERIC(3,2)`; `float8` adalah alias PostgreSQL
  untuk `DOUBLE PRECISION`; `bigserial`/`int4`/`bool` adalah alias `BIGINT`+sequence,
  `INTEGER`, dan `BOOLEAN`. Panjang kolom teks ditulis lengkap agar sesuai `schema.sql`.

## 3. Rincian Tabel

### 3.1 `users` — akun pengguna

| Kolom | Tipe | Constraint | Keterangan |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identitas pengguna. |
| `name` | `VARCHAR(100)` | `NOT NULL` | Nama tampilan; minimal 3 karakter divalidasi di API. |
| `email` | `VARCHAR(150)` | `NOT NULL`, `UNIQUE` | Login sekaligus identitas unik; disimpan huruf kecil. |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | Hash bcrypt; tidak pernah keluar ke API. |
| `phone` | `VARCHAR(25)` | — | Nomor telepon opsional. |
| `bio` | `TEXT` | — | Deskripsi singkat, maksimal 500 karakter di API. |
| `avatar_url` | `TEXT` | — | URL publik foto profil hasil unggah. |
| `role` | `VARCHAR(20)` | `NOT NULL`, `DEFAULT 'USER'`, `CHECK (role IN ('ADMIN','USER'))` | Hak akses; dipakai middleware `requireRole`. |
| `is_active` | `BOOLEAN` | `NOT NULL`, `DEFAULT TRUE` | `FALSE` = akun dinonaktifkan admin, tidak bisa login. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Waktu pendaftaran. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Diperbarui otomatis oleh trigger. |

Index: `idx_users_role (role)`; trigger `trg_users_updated_at`.

### 3.2 `refresh_tokens` — sesi & rotasi token

| Kolom | Tipe | Constraint | Keterangan |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identitas baris token. |
| `user_id` | `BIGINT` | `NOT NULL`, `FK → users(id) ON DELETE CASCADE` | Pemilik sesi. |
| `jti` | `VARCHAR(80)` | `NOT NULL` | ID unik token (16 byte acak) yang ditanam di klaim JWT. |
| `token_hash` | `VARCHAR(128)` | `NOT NULL`, `UNIQUE` | SHA-256 dari refresh token; token asli tidak disimpan. |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL` | Kedaluwarsa 7 hari sejak diterbitkan. |
| `revoked_at` | `TIMESTAMPTZ` | — | Terisi saat logout, rotasi, atau pencabutan massal. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Waktu token diterbitkan. |

Index: `idx_refresh_tokens_user (user_id)`. Tidak ada trigger `updated_at` karena baris token
hanya di-insert dan di-update satu kali (pencabutan).

### 3.3 `cafes` — data kafe Yogyakarta

| Kolom | Tipe | Constraint | Keterangan |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identitas kafe. |
| `name` | `VARCHAR(150)` | `NOT NULL` | Nama kafe; minimal 3 karakter di API. |
| `address` | `TEXT` | `NOT NULL` | Alamat lengkap. |
| `district` | `VARCHAR(80)` | — | Kecamatan/kota, dipakai filter dan pencarian. |
| `latitude` | `DOUBLE PRECISION` | `NOT NULL`, `CHECK (latitude BETWEEN -90 AND 90)` | Lintang untuk Haversine. |
| `longitude` | `DOUBLE PRECISION` | `NOT NULL`, `CHECK (longitude BETWEEN -180 AND 180)` | Bujur untuk Haversine. |
| `price_range` | `VARCHAR(20)` | `NOT NULL`, `DEFAULT 'MURAH'`, `CHECK (price_range IN ('MURAH','SEDANG','MAHAL'))` | Rentang harga. |
| `open_time` | `TIME` | — | Jam buka (`HH:mm` setelah dipetakan API). |
| `close_time` | `TIME` | — | Jam tutup. |
| `facilities` | `TEXT` | — | Fasilitas sebagai teks dipisah koma (`WiFi,AC,Indoor`). |
| `description` | `TEXT` | — | Deskripsi kafe. |
| `photo_url` | `TEXT` | — | Foto utama kafe. |
| `rating_avg` | `NUMERIC(3,2)` | `NOT NULL`, `DEFAULT 0` | Rata-rata rating; dihitung ulang dari `reviews`. |
| `rating_count` | `INTEGER` | `NOT NULL`, `DEFAULT 0` | Jumlah ulasan; dihitung ulang dari `reviews`. |
| `created_by` | `BIGINT` | `FK → users(id) ON DELETE SET NULL` | Admin pembuat data; `NULL` bila admin dihapus. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Waktu dibuat. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Diperbarui otomatis oleh trigger. |

Index: `idx_cafes_name (name)`, `idx_cafes_district (district)`; trigger `trg_cafes_updated_at`.

### 3.4 `hangout_plans` — ajakan nongkrong

| Kolom | Tipe | Constraint | Keterangan |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identitas rencana. |
| `title` | `VARCHAR(150)` | `NOT NULL` | Judul; 5–150 karakter divalidasi di API. |
| `description` | `TEXT` | — | Detail ajakan. |
| `host_id` | `BIGINT` | `NOT NULL`, `FK → users(id) ON DELETE CASCADE` | Pembuat rencana; satu-satunya pihak yang boleh menyetujui peserta. |
| `cafe_id` | `BIGINT` | `NOT NULL`, `FK → cafes(id) ON DELETE CASCADE` | Lokasi nongkrong. |
| `scheduled_at` | `TIMESTAMPTZ` | `NOT NULL` | Jadwal; tidak boleh masa lalu saat dibuat. |
| `max_participants` | `INTEGER` | `NOT NULL`, `DEFAULT 4`, `CHECK (max_participants BETWEEN 2 AND 20)` | Kuota peserta yang disetujui (host tidak termasuk). |
| `status` | `VARCHAR(20)` | `NOT NULL`, `DEFAULT 'OPEN'`, `CHECK (status IN ('OPEN','FULL','CANCELLED','COMPLETED'))` | Status rencana. |
| `gender_preference` | `VARCHAR(20)` | `NOT NULL`, `DEFAULT 'ANY'`, `CHECK (gender_preference IN ('ANY','PRIA','WANITA'))` | Preferensi gender sebagai informasi; tidak menghalangi pengajuan di API. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Waktu dibuat. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Diperbarui otomatis oleh trigger. |

Index: `idx_plans_host (host_id)`, `idx_plans_cafe (cafe_id)`, `idx_plans_status (status)`,
`idx_plans_scheduled (scheduled_at)`; trigger `trg_plans_updated_at`.

### 3.5 `plan_participants` — peserta & permintaan bergabung

| Kolom | Tipe | Constraint | Keterangan |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identitas baris peserta. |
| `plan_id` | `BIGINT` | `NOT NULL`, `FK → hangout_plans(id) ON DELETE CASCADE` | Rencana yang diikuti. |
| `user_id` | `BIGINT` | `NOT NULL`, `FK → users(id) ON DELETE CASCADE` | Pengguna yang mengajukan. |
| `status` | `VARCHAR(20)` | `NOT NULL`, `DEFAULT 'PENDING'`, `CHECK (status IN ('PENDING','APPROVED','REJECTED','LEFT'))` | Status keikutsertaan. |
| `note` | `VARCHAR(255)` | — | Pesan pengajuan; dipotong 255 karakter di API. |
| `joined_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Waktu pengajuan (diperbarui saat mengajukan ulang). |

Constraint tabel: `UNIQUE (plan_id, user_id)` — satu pengguna maksimal satu baris per rencana.
Index: `idx_participants_plan (plan_id)`, `idx_participants_user (user_id)`.
Tidak ada trigger `updated_at` karena tabel ini tidak memiliki kolom tersebut.

### 3.6 `reviews` — ulasan kafe

| Kolom | Tipe | Constraint | Keterangan |
| --- | --- | --- | --- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Identitas ulasan. |
| `cafe_id` | `BIGINT` | `NOT NULL`, `FK → cafes(id) ON DELETE CASCADE` | Kafe yang diulas. |
| `user_id` | `BIGINT` | `NOT NULL`, `FK → users(id) ON DELETE CASCADE` | Penulis ulasan. |
| `plan_id` | `BIGINT` | `FK → hangout_plans(id) ON DELETE SET NULL` | Rencana asal ulasan (opsional, boleh `NULL`). |
| `rating` | `INTEGER` | `NOT NULL`, `CHECK (rating BETWEEN 1 AND 5)` | Nilai bintang 1–5. |
| `comment` | `TEXT` | — | Komentar; maksimal 500 karakter di API. |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Waktu ulasan dibuat. |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL`, `DEFAULT NOW()` | Diperbarui otomatis oleh trigger. |

Constraint tabel: `UNIQUE (cafe_id, user_id)` — satu pengguna satu ulasan per kafe.
Index: `idx_reviews_cafe (cafe_id)`, `idx_reviews_user (user_id)`; trigger `trg_reviews_updated_at`.

## 4. Kardinalitas & Aturan Bisnis

### 4.1 Kardinalitas

| No | Relasi | Kardinalitas | Implementasi |
| --- | --- | --- | --- |
| 1 | `users` → `hangout_plans` | 1 : N | `hangout_plans.host_id NOT NULL`, FK `CASCADE`. |
| 2 | `cafes` → `hangout_plans` | 1 : N | `hangout_plans.cafe_id NOT NULL`, FK `CASCADE`. |
| 3 | `users` ⇄ `hangout_plans` melalui `plan_participants` | N : M | Tabel pivot dengan `UNIQUE (plan_id, user_id)`. |
| 4 | `users` → `cafes` | 1 : N (opsional) | `cafes.created_by` nullable, FK `SET NULL`. |
| 5 | `cafes` → `reviews` | 1 : N | `reviews.cafe_id NOT NULL`, FK `CASCADE`. |
| 6 | `users` → `reviews` | 1 : N | `reviews.user_id NOT NULL`, FK `CASCADE`; dibatasi `UNIQUE (cafe_id, user_id)` sehingga maksimal 1 ulasan per kafe per pengguna. |
| 7 | `hangout_plans` → `reviews` | 1 : N (opsional) | `reviews.plan_id` nullable, FK `SET NULL`. |
| 8 | `users` → `refresh_tokens` | 1 : N | `refresh_tokens.user_id NOT NULL`, FK `CASCADE`; satu login = satu baris. |

### 4.2 Aturan bisnis

1. **Satu pengguna membuat banyak rencana.** `host_id` wajib terisi dan diambil dari token,
   bukan dari body request. Seorang host boleh membuat rencana di kafe dan waktu mana pun.
2. **Satu kafe memiliki banyak rencana.** Tidak ada batas jumlah rencana per kafe; kafe hanya
   bisa dihapus bila admin menghendakinya, dan penghapusan itu ikut menghapus rencananya.
3. **Satu rencana memiliki banyak peserta, satu peserta satu baris per rencana.**
   Dijaga oleh `UNIQUE (plan_id, user_id)`. Pengguna yang ditolak atau keluar dapat mengajukan
   ulang: API memakai `INSERT ... ON CONFLICT (plan_id, user_id) DO UPDATE` untuk
   mengembalikan baris lama ke `PENDING` (bukan membuat baris ganda).
4. **Satu pengguna hanya boleh satu ulasan per kafe.** Dijaga `UNIQUE (cafe_id, user_id)`.
   Upaya mengulas dua kali dibalas `409`, dengan anjuran mengubah ulasan lama lewat
   `PUT /reviews/:id`.
5. **Host tidak boleh menjadi peserta rencananya sendiri.** Tidak dapat dinyatakan sebagai
   constraint kolom karena membutuhkan perbandingan lintas baris (`host_id` vs `user_id` pada
   rencana yang sama). Aturan ditegakkan di lapisan API: `POST /plans/:id/participants`
   membalas `400` bila `plan.host_id === req.user.id`. Konsekuensinya, jumlah peserta yang
   dihitung untuk kuota **tidak** memasukkan host.
6. **Status rencana otomatis `FULL` saat kuota peserta disetujui terpenuhi.** Dihitung di dalam
   transaksi setelah host menyetujui/menolak peserta atau setelah peserta keluar:
   bila `COUNT(status='APPROVED') >= max_participants` dan status masih `OPEN` → diubah ke
   `FULL`; bila status `FULL` dan jumlah turun di bawah kuota → kembali ke `OPEN`.
   Status `CANCELLED` dan `COMPLETED` tidak pernah diubah otomatis.
7. **`rating_avg` dan `rating_count` kafe dihitung ulang setiap ulasan ditambah, diubah, atau
   dihapus.** Perhitungan dijalankan oleh satu fungsi `recalculateCafeRating(cafeId)` yang
   dipanggil pada ketiga operasi tersebut, sehingga nilai denormalisasi selalu konsisten
   dengan isi tabel `reviews` (termasuk kembali ke `0` bila ulasan terakhir dihapus).
8. **Kuota hanya menghitung peserta `APPROVED`.** Pengajuan `PENDING` tidak memakan kuota,
   tetapi pengajuan ditolak (`409`) bila kuota `APPROVED` sudah penuh. Rencana yang berstatus
   selain `OPEN` tidak dapat diikuti (`400`).
9. **`gender_preference` bersifat informatif.** Nilainya divalidasi (`ANY`/`PRIA`/`WANITA`)
   dan ditampilkan di UI, tetapi API belum memblokir pengajuan berdasarkan gender pengguna.

## 5. Strategi Integritas Data

### 5.1 `CHECK` constraint untuk nilai enum dan rentang

| Tabel | Constraint | Nilai yang diizinkan |
| --- | --- | --- |
| `users` | `role` | `ADMIN`, `USER` |
| `cafes` | `price_range` | `MURAH`, `SEDANG`, `MAHAL` |
| `cafes` | `latitude` | `-90 … 90` |
| `cafes` | `longitude` | `-180 … 180` |
| `hangout_plans` | `status` | `OPEN`, `FULL`, `CANCELLED`, `COMPLETED` |
| `hangout_plans` | `gender_preference` | `ANY`, `PRIA`, `WANITA` |
| `hangout_plans` | `max_participants` | `2 … 20` |
| `plan_participants` | `status` | `PENDING`, `APPROVED`, `REJECTED`, `LEFT` |
| `reviews` | `rating` | `1 … 5` |

Memakai `VARCHAR + CHECK` (bukan `ENUM` native) memudahkan penambahan nilai baru: cukup
`ALTER TABLE ... DROP CONSTRAINT` lalu tambahkan constraint baru, tanpa mengubah tipe kolom
yang dipakai banyak query. Nilai di luar daftar ditolak database, sehingga data tidak bisa
masuk lewat jalur mana pun (termasuk `psql` manual).

### 5.2 Trigger `set_updated_at()`

Satu fungsi PL/pgSQL dipakai ulang oleh empat tabel:

```sql
CREATE FUNCTION set_updated_at() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
```

| Trigger | Tabel | Waktu |
| --- | --- | --- |
| `trg_users_updated_at` | `users` | `BEFORE UPDATE FOR EACH ROW` |
| `trg_cafes_updated_at` | `cafes` | `BEFORE UPDATE FOR EACH ROW` |
| `trg_plans_updated_at` | `hangout_plans` | `BEFORE UPDATE FOR EACH ROW` |
| `trg_reviews_updated_at` | `reviews` | `BEFORE UPDATE FOR EACH ROW` |

Dengan trigger, `updated_at` tidak bergantung pada disiplin kode aplikasi: setiap `UPDATE`
(mis. menyetujui peserta yang memicu perubahan status rencana menjadi `FULL`) otomatis
mencatat waktunya. Tabel `plan_participants` dan `refresh_tokens` tidak memakai trigger karena
tidak memiliki kolom `updated_at`.

### 5.3 `UNIQUE` untuk mencegah duplikasi

| Constraint | Tabel | Mencegah |
| --- | --- | --- |
| `users.email` | `users` | Dua akun dengan email sama. |
| `refresh_tokens.token_hash` | `refresh_tokens` | Hash token yang sama tercatat dua kali. |
| `plan_participants (plan_id, user_id)` | `plan_participants` | Pengajuan ganda pada satu rencana. |
| `reviews (cafe_id, user_id)` | `reviews` | Dua ulasan dari pengguna yang sama untuk satu kafe. |

Pelanggaran `UNIQUE` (kode PostgreSQL `23505`) ditangkap middleware error dan diterjemahkan
menjadi HTTP `409` dengan nama constraint pada `errors[0].field`, sehingga aplikasi Android
bisa menampilkan pesan yang tepat tanpa membaca pesan mentah database.

### 5.4 Index untuk pencarian dan foreign key

| Index | Kolom | Alasan |
| --- | --- | --- |
| `idx_users_role` | `users(role)` | Filter daftar pengguna per peran (endpoint admin). |
| `idx_refresh_tokens_user` | `refresh_tokens(user_id)` | Pencabutan seluruh sesi satu pengguna (`UPDATE ... WHERE user_id`). |
| `idx_cafes_name` | `cafes(name)` | Pencarian/urutan nama kafe pada daftar. |
| `idx_cafes_district` | `cafes(district)` | Filter kecamatan. |
| `idx_plans_host` | `hangout_plans(host_id)` | Daftar rencana milik satu host (`mine=true`). |
| `idx_plans_cafe` | `hangout_plans(cafe_id)` | Daftar rencana per kafe (`cafeId=`). |
| `idx_plans_status` | `hangout_plans(status)` | Filter status (`status=OPEN`) dan agregasi dasbor. |
| `idx_plans_scheduled` | `hangout_plans(scheduled_at)` | Urutan `soonest` dan filter `upcoming`. |
| `idx_participants_plan` | `plan_participants(plan_id)` | Hitung peserta & daftar peserta per rencana. |
| `idx_participants_user` | `plan_participants(user_id)` | Daftar rencana yang diikuti (`joined=true`). |
| `idx_reviews_cafe` | `reviews(cafe_id)` | Daftar ulasan kafe & agregasi rating. |
| `idx_reviews_user` | `reviews(user_id)` | Daftar "ulasan saya". |

Catatan: PostgreSQL **tidak** otomatis membuat index untuk kolom foreign key, sehingga index
di atas dibuat eksplisit. Index pada kolom FK juga mempercepat operasi `DELETE` induk yang
harus memeriksa/menghapus baris anak (`CASCADE`).

### 5.5 Transaksi pada operasi peserta

Kuota peserta adalah sumber *race condition* klasik: dua pengguna menyetujui/mengajukan pada
detik yang sama bisa membuat jumlah peserta melebihi `max_participants` bila pengecekan dan
penulisan tidak atomik. Karena itu seluruh operasi peserta dibungkus satu transaksi dengan
penguncian baris rencana:

```sql
BEGIN;

-- Kunci baris rencana agar dua transaksi tidak memeriksa kuota bersamaan.
SELECT * FROM hangout_plans WHERE id = $1 FOR UPDATE;

-- 1) verifikasi host / status rencana
-- 2) hitung peserta yang sudah disetujui
SELECT COUNT(*)::int AS total
FROM plan_participants
WHERE plan_id = $1 AND status = 'APPROVED';

-- 3) INSERT ... ON CONFLICT (plan_id, user_id) DO UPDATE  (pengajuan)
--    atau UPDATE plan_participants SET status = ...        (persetujuan)

-- 4) sinkronkan status rencana OPEN <-> FULL

COMMIT;
```

Mekanismenya di kode: helper `withTransaction(callback)` melakukan `BEGIN`, memakai satu
`client` untuk semua query, lalu `COMMIT`; bila ada `throw` (mis. kuota penuh → `409`),
dilakukan `ROLLBACK` dan client dikembalikan ke pool. `SELECT ... FOR UPDATE` membuat transaksi
kedua menunggu hingga transaksi pertama selesai, sehingga pengecekan kuota selalu melihat data
terbaru — kuota tidak bisa "bocor". Operasi `DELETE` peserta memakai pola yang sama agar
penurunan status `FULL` → `OPEN` konsisten.

## 6. Contoh Query Analitis

### 6.1 Kafe terdekat dengan rumus Haversine

Menghitung jarak (km) dari titik acuan — misalnya kampus UGM `(-7.7828, 110.3671)` — lalu
mengurutkannya dari yang terdekat. Ini query yang mendasari `GET /cafes/nearby` dan
`GET /cafes?sort=distance`.

```sql
SELECT
    c.id,
    c.name,
    c.district,
    c.price_range,
    c.rating_avg,
    c.rating_count,
    ROUND((
        6371 * ACOS(
            GREATEST(-1.0, LEAST(1.0,
                COS(RADIANS(-7.7828)) * COS(RADIANS(c.latitude)) *
                COS(RADIANS(c.longitude) - RADIANS(110.3671)) +
                SIN(RADIANS(-7.7828)) * SIN(RADIANS(c.latitude))
            ))
        )
    )::numeric, 2) AS distance_km
FROM cafes c
ORDER BY distance_km ASC
LIMIT 10;
```

Di aplikasi, dua angka tersebut diganti parameter `$1`/`$2` dan filter radius ditambahkan
sebagai subquery (alias kolom belum boleh dipakai pada `WHERE` di level yang sama):

```sql
SELECT * FROM (
    SELECT c.*,
           (6371 * ACOS(
               GREATEST(-1.0, LEAST(1.0,
                   COS(RADIANS($1)) * COS(RADIANS(c.latitude)) *
                   COS(RADIANS(c.longitude) - RADIANS($2)) +
                   SIN(RADIANS($1)) * SIN(RADIANS(c.latitude))
               ))
           )) AS distance_km
    FROM cafes c
) sub
WHERE distance_km <= $3   -- radiusKm
ORDER BY distance_km ASC
LIMIT $4;
```

### 6.2 Rencana beserta jumlah peserta disetujui

Menampilkan rencana, kafe, host, serta hitungan peserta `APPROVED` dan `PENDING` dalam satu
query. Ini pola yang dipakai daftar rencana (`approvedCount`) dan dasbor admin.

```sql
SELECT
    p.id,
    p.title,
    p.scheduled_at,
    p.status,
    p.max_participants,
    c.name AS cafe_name,
    u.name AS host_name,
    COUNT(*) FILTER (WHERE pp.status = 'APPROVED') AS approved_count,
    COUNT(*) FILTER (WHERE pp.status = 'PENDING')  AS pending_count
FROM hangout_plans p
JOIN cafes c          ON c.id = p.cafe_id
JOIN users u          ON u.id = p.host_id
LEFT JOIN plan_participants pp ON pp.plan_id = p.id
GROUP BY p.id, c.name, u.name
ORDER BY p.scheduled_at ASC;
```

`LEFT JOIN` dipakai agar rencana tanpa peserta tetap muncul (hitungan menjadi `0`).
`FILTER (WHERE ...)` menghitung subset dalam satu kali pemindaian tabel, lebih ringkas daripada
beberapa subquery `COUNT`. Bila hanya butuh angka peserta tanpa agregasi lain, API memakai
subquery berkorelasi:

```sql
(SELECT COUNT(*)::int FROM plan_participants pp
 WHERE pp.plan_id = p.id AND pp.status = 'APPROVED') AS approved_count
```

### 6.3 Rata-rata rating per kafe

Membandingkan nilai agregat yang disimpan (`cafes.rating_avg`) dengan hasil hitung langsung dari
tabel `reviews` — berguna untuk audit konsistensi data denormalisasi.

```sql
SELECT
    c.id,
    c.name,
    c.district,
    COUNT(r.id)                      AS rating_count_calculated,
    ROUND(AVG(r.rating)::numeric, 2) AS rating_avg_calculated,
    c.rating_count                   AS rating_count_stored,
    c.rating_avg                     AS rating_avg_stored
FROM cafes c
LEFT JOIN reviews r ON r.cafe_id = c.id
GROUP BY c.id
ORDER BY rating_avg_calculated DESC NULLS LAST, rating_count_calculated DESC;
```

`LEFT JOIN` + `COUNT(r.id)` (bukan `COUNT(*)`) memastikan kafe tanpa ulasan tampil dengan
hitungan `0` dan rata-rata `NULL`, bukan hilang dari hasil.

Query sinkronisasi yang dijalankan aplikasi setiap kali ulasan ditambah, diubah, atau dihapus:

```sql
UPDATE cafes c
SET rating_avg   = COALESCE(agg.avg_rating, 0),
    rating_count = COALESCE(agg.total, 0)
FROM (
    SELECT ROUND(AVG(rating)::numeric, 2) AS avg_rating,
           COUNT(*)                       AS total
    FROM reviews
    WHERE cafe_id = $1
) agg
WHERE c.id = $1;
```

`COALESCE` menangani kasus kafe tanpa ulasan (hasil agregasi `NULL`) sehingga kolom kembali ke
`0`, sesuai nilai `DEFAULT` pada skema.
