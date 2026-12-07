'use strict';

const express = require('express');
const { query } = require('../db');
const { asyncHandler } = require('../utils/asyncHandler');
const { ApiError } = require('../utils/errors');
const { ok, created, noContent, paginationMeta } = require('../utils/response');
const { intQuery, stringQuery } = require('../utils/validate');
const { toCafeResponse } = require('../models/cafe.model');
const { toReviewResponse } = require('../models/review.model');
const { authenticate, optionalAuth } = require('../middleware/auth.middleware');
const { requireRole } = require('../middleware/role.middleware');

const router = express.Router();

/**
 * Ekspresi SQL untuk menghitung jarak (km) memakai rumus Haversine.
 * Indeks parameter dibuat dinamis agar rumus yang sama bisa dipakai pada
 * query dengan urutan parameter berbeda.
 */
function distanceSql(latParam = '$1', lngParam = '$2') {
  return `
  (6371 * ACOS(
    GREATEST(-1.0, LEAST(1.0,
      COS(RADIANS(${latParam})) * COS(RADIANS(c.latitude)) *
      COS(RADIANS(c.longitude) - RADIANS(${lngParam})) +
      SIN(RADIANS(${latParam})) * SIN(RADIANS(c.latitude))
    ))
  ))`;
}

/** Mengambil koordinat pengguna dari query string (opsional). */
function readCoordinate(req) {
  const lat = Number.parseFloat(req.query.lat);
  const lng = Number.parseFloat(req.query.lng);
  const valid =
    Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
  return valid ? { lat, lng } : null;
}

/** Memvalidasi payload kafe dan mengubahnya menjadi pasangan kolom-nilai. */
function buildCafeValues(body, { requireCore = true } = {}) {
  const data = {};
  const errors = [];

  const name = body.name !== undefined ? String(body.name).trim() : undefined;
  if (requireCore && !name) errors.push({ field: 'name', message: 'Nama kafe wajib diisi' });
  if (name !== undefined) {
    if (name.length < 3) errors.push({ field: 'name', message: 'Nama kafe minimal 3 karakter' });
    else data.name = name;
  }

  const address = body.address !== undefined ? String(body.address).trim() : undefined;
  if (requireCore && !address) errors.push({ field: 'address', message: 'Alamat wajib diisi' });
  if (address !== undefined && address) data.address = address;

  const latitude = body.latitude !== undefined ? Number(body.latitude) : undefined;
  if (latitude !== undefined) {
    if (!Number.isFinite(latitude) || Math.abs(latitude) > 90) {
      errors.push({ field: 'latitude', message: 'Latitude harus angka antara -90 dan 90' });
    } else {
      data.latitude = latitude;
    }
  } else if (requireCore) {
    errors.push({ field: 'latitude', message: 'Latitude wajib diisi' });
  }

  const longitude = body.longitude !== undefined ? Number(body.longitude) : undefined;
  if (longitude !== undefined) {
    if (!Number.isFinite(longitude) || Math.abs(longitude) > 180) {
      errors.push({ field: 'longitude', message: 'Longitude harus angka antara -180 dan 180' });
    } else {
      data.longitude = longitude;
    }
  } else if (requireCore) {
    errors.push({ field: 'longitude', message: 'Longitude wajib diisi' });
  }

  if (body.priceRange !== undefined) {
    const priceRange = String(body.priceRange).toUpperCase();
    if (!['MURAH', 'SEDANG', 'MAHAL'].includes(priceRange)) {
      errors.push({ field: 'priceRange', message: 'Rentang harga harus MURAH, SEDANG, atau MAHAL' });
    } else {
      data.priceRange = priceRange;
    }
  }

  if (body.district !== undefined) data.district = String(body.district).trim() || null;
  if (body.description !== undefined) data.description = String(body.description).trim() || null;
  if (body.photoUrl !== undefined) data.photoUrl = String(body.photoUrl).trim() || null;

  for (const field of ['openTime', 'closeTime']) {
    if (body[field] !== undefined) {
      const value = String(body[field]).trim();
      if (value === '') {
        data[field] = null;
      } else if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(value)) {
        errors.push({ field, message: `${field} harus berformat HH:mm` });
      } else {
        data[field] = value;
      }
    }
  }

  if (body.facilities !== undefined) {
    if (!Array.isArray(body.facilities)) {
      errors.push({ field: 'facilities', message: 'Fasilitas harus berupa array' });
    } else {
      data.facilities = body.facilities
        .map((item) => String(item).trim())
        .filter(Boolean)
        .join(',');
    }
  }

  if (errors.length > 0) {
    throw ApiError.badRequest('Data kafe belum valid', errors);
  }
  return data;
}

/** Pemetaan nama properti JS ke nama kolom database. */
const COLUMN_BY_FIELD = {
  name: 'name',
  address: 'address',
  district: 'district',
  latitude: 'latitude',
  longitude: 'longitude',
  priceRange: 'price_range',
  openTime: 'open_time',
  closeTime: 'close_time',
  facilities: 'facilities',
  description: 'description',
  photoUrl: 'photo_url',
};

/**
 * GET /api/cafes
 * Daftar kafe dengan pencarian, filter, pengurutan, dan paginasi.
 * Bila lat & lng dikirim, setiap kafe menyertakan jarak dari posisi pengguna.
 */
router.get(
  '/',
  asyncHandler(async (req, res) => {
    const page = intQuery(req.query.page, 1, 1, 10_000);
    const limit = intQuery(req.query.limit, 10, 1, 100);
    const search = stringQuery(req.query.q);
    const district = stringQuery(req.query.district);
    const priceRange = stringQuery(req.query.priceRange);
    const sort = (stringQuery(req.query.sort) || 'name').toLowerCase();
    const coords = readCoordinate(req);

    const conditions = [];
    const values = [];

    let selectDistance = 'NULL::double precision AS distance_km';
    if (coords) {
      values.push(coords.lat, coords.lng);
      selectDistance = `${distanceSql('$1', '$2')} AS distance_km`;
    }

    if (search) {
      values.push(`%${search.toLowerCase()}%`);
      conditions.push(
        `(LOWER(c.name) LIKE $${values.length} OR LOWER(c.address) LIKE $${values.length}
          OR LOWER(COALESCE(c.district, '')) LIKE $${values.length})`,
      );
    }
    if (district) {
      values.push(district);
      conditions.push(`LOWER(COALESCE(c.district, '')) = LOWER($${values.length})`);
    }
    if (priceRange) {
      values.push(priceRange.toUpperCase());
      conditions.push(`c.price_range = $${values.length}`);
    }

    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';

    const orderBy = (() => {
      switch (sort) {
        case 'distance':
          return coords ? 'distance_km ASC' : 'c.name ASC';
        case 'rating':
          return 'c.rating_avg DESC, c.rating_count DESC';
        case 'newest':
          return 'c.created_at DESC';
        default:
          return 'c.name ASC';
      }
    })();

    const offset = (page - 1) * limit;
    const listValues = [...values, limit, offset];

    // COUNT(*) OVER() menghitung total baris sebelum LIMIT diterapkan,
    // sehingga tidak perlu query COUNT terpisah (yang akan menyisakan
    // parameter koordinat tanpa tipe).
    const listResult = await query(
      `SELECT c.*, ${selectDistance}, COUNT(*) OVER() AS total_count
       FROM cafes c
       ${whereClause}
       ORDER BY ${orderBy}
       LIMIT $${values.length + 1} OFFSET $${values.length + 2}`,
      listValues,
    );

    const total = listResult.rows.length > 0 ? Number(listResult.rows[0].total_count) : 0;

    return ok(res, listResult.rows.map(toCafeResponse), 'Daftar kafe berhasil dimuat', paginationMeta({
      page,
      limit,
      total,
    }));
  }),
);

/**
 * GET /api/cafes/nearby
 * Kafe dalam radius tertentu dari posisi pengguna, diurutkan dari yang terdekat.
 */
router.get(
  '/nearby',
  asyncHandler(async (req, res) => {
    const coords = readCoordinate(req);
    if (!coords) {
      throw ApiError.badRequest('Parameter lat dan lng wajib dikirim dengan nilai yang valid');
    }
    const radiusKm = Number.parseFloat(req.query.radiusKm) || 25;
    const limit = intQuery(req.query.limit, 20, 1, 50);

    const result = await query(
      `SELECT * FROM (
         SELECT c.*, ${distanceSql('$1', '$2')} AS distance_km
         FROM cafes c
       ) sub
       WHERE distance_km <= $3
       ORDER BY distance_km ASC
       LIMIT $4`,
      [coords.lat, coords.lng, radiusKm, limit],
    );
    return ok(
      res,
      result.rows.map(toCafeResponse),
      `Kafe dalam radius ${radiusKm} km berhasil dimuat`,
      { radiusKm, origin: coords },
    );
  }),
);

/** GET /api/cafes/:id */
router.get(
  '/:id',
  asyncHandler(async (req, res) => {
    const coords = readCoordinate(req);
    const values = [req.params.id];
    let selectDistance = 'NULL::double precision AS distance_km';
    if (coords) {
      values.push(coords.lat, coords.lng);
      selectDistance = `${distanceSql('$2', '$3')} AS distance_km`;
    }

    const result = await query(
      `SELECT c.*, ${selectDistance} FROM cafes c WHERE c.id = $1`,
      values,
    );
    if (result.rowCount === 0) {
      throw ApiError.notFound('Kafe tidak ditemukan');
    }
    return ok(res, toCafeResponse(result.rows[0]), 'Detail kafe berhasil dimuat');
  }),
);

/** POST /api/cafes (ADMIN) */
router.post(
  '/',
  authenticate,
  requireRole('ADMIN'),
  asyncHandler(async (req, res) => {
    const data = buildCafeValues(req.body);
    const result = await query(
      `INSERT INTO cafes (name, address, district, latitude, longitude, price_range,
                          open_time, close_time, facilities, description, photo_url, created_by)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12)
       RETURNING *`,
      [
        data.name,
        data.address,
        data.district || null,
        data.latitude,
        data.longitude,
        data.priceRange || 'MURAH',
        data.openTime || null,
        data.closeTime || null,
        data.facilities || null,
        data.description || null,
        data.photoUrl || null,
        req.user.id,
      ],
    );
    return created(res, toCafeResponse(result.rows[0]), 'Kafe berhasil ditambahkan');
  }),
);

/** PUT /api/cafes/:id (ADMIN) */
router.put(
  '/:id',
  authenticate,
  requireRole('ADMIN'),
  asyncHandler(async (req, res) => {
    const existing = await query('SELECT id FROM cafes WHERE id = $1', [req.params.id]);
    if (existing.rowCount === 0) {
      throw ApiError.notFound('Kafe tidak ditemukan');
    }

    const data = buildCafeValues(req.body, { requireCore: false });

    const fields = [];
    const values = [];

    for (const [field, column] of Object.entries(COLUMN_BY_FIELD)) {
      if (data[field] !== undefined) {
        values.push(data[field]);
        fields.push(`${column} = $${values.length}`);
      }
    }

    if (fields.length === 0) {
      throw ApiError.badRequest('Tidak ada data yang diubah');
    }

    values.push(req.params.id);
    const result = await query(
      `UPDATE cafes SET ${fields.join(', ')} WHERE id = $${values.length} RETURNING *`,
      values,
    );
    return ok(res, toCafeResponse(result.rows[0]), 'Kafe berhasil diperbarui');
  }),
);

/** DELETE /api/cafes/:id (ADMIN) */
router.delete(
  '/:id',
  authenticate,
  requireRole('ADMIN'),
  asyncHandler(async (req, res) => {
    const result = await query('DELETE FROM cafes WHERE id = $1 RETURNING id', [req.params.id]);
    if (result.rowCount === 0) {
      throw ApiError.notFound('Kafe tidak ditemukan');
    }
    return noContent(res, 'Kafe berhasil dihapus');
  }),
);

/**
 * GET /api/cafes/:id/reviews
 * Daftar ulasan sebuah kafe, mendukung pencarian komentar.
 */
router.get(
  '/:id/reviews',
  optionalAuth,
  asyncHandler(async (req, res) => {
    const page = intQuery(req.query.page, 1, 1, 10_000);
    const limit = intQuery(req.query.limit, 20, 1, 100);
    const search = stringQuery(req.query.q);

    const values = [req.params.id];
    let searchClause = '';
    if (search) {
      values.push(`%${search.toLowerCase()}%`);
      searchClause = `AND (LOWER(COALESCE(r.comment, '')) LIKE $${values.length}
                       OR LOWER(u.name) LIKE $${values.length})`;
    }

    const offset = (page - 1) * limit;
    const listValues = [...values, limit, offset];

    const result = await query(
      `SELECT r.*, u.name AS user_name, u.avatar_url AS user_avatar_url, c.name AS cafe_name
       FROM reviews r
       JOIN users u ON u.id = r.user_id
       JOIN cafes c ON c.id = r.cafe_id
       WHERE r.cafe_id = $1 ${searchClause}
       ORDER BY r.created_at DESC
       LIMIT $${values.length + 1} OFFSET $${values.length + 2}`,
      listValues,
    );

    const countResult = await query(
      `SELECT COUNT(*)::int AS total, COALESCE(AVG(r.rating), 0)::numeric(3,2) AS average
       FROM reviews r JOIN users u ON u.id = r.user_id
       WHERE r.cafe_id = $1 ${searchClause}`,
      values,
    );

    return ok(
      res,
      result.rows.map(toReviewResponse),
      'Daftar ulasan berhasil dimuat',
      {
        ...paginationMeta({ page, limit, total: countResult.rows[0].total }),
        averageRating: Number(countResult.rows[0].average),
      },
    );
  }),
);

/**
 * POST /api/cafes/:id/reviews
 * Menambahkan ulasan. Satu pengguna hanya boleh satu ulasan per kafe,
 * dan rating kafe langsung dihitung ulang.
 */
router.post(
  '/:id/reviews',
  authenticate,
  asyncHandler(async (req, res) => {
    const data = validateReview(req.body);
    const cafeResult = await query('SELECT id FROM cafes WHERE id = $1', [req.params.id]);
    if (cafeResult.rowCount === 0) {
      throw ApiError.notFound('Kafe tidak ditemukan');
    }

    const duplicate = await query('SELECT id FROM reviews WHERE cafe_id = $1 AND user_id = $2', [
      req.params.id,
      req.user.id,
    ]);
    if (duplicate.rowCount > 0) {
      throw ApiError.conflict('Anda sudah memberi ulasan untuk kafe ini. Silakan ubah ulasan lama.');
    }

    const inserted = await query(
      `INSERT INTO reviews (cafe_id, user_id, plan_id, rating, comment)
       VALUES ($1, $2, $3, $4, $5)
       RETURNING *`,
      [req.params.id, req.user.id, data.planId || null, data.rating, data.comment || null],
    );

    await recalculateCafeRating(req.params.id);

    const full = await query(
      `SELECT r.*, u.name AS user_name, u.avatar_url AS user_avatar_url, c.name AS cafe_name
       FROM reviews r
       JOIN users u ON u.id = r.user_id
       JOIN cafes c ON c.id = r.cafe_id
       WHERE r.id = $1`,
      [inserted.rows[0].id],
    );

    return created(res, toReviewResponse(full.rows[0]), 'Ulasan berhasil dikirim');
  }),
);

/** Validasi payload ulasan, dipakai juga oleh route update di review.routes.js. */
function validateReview(body) {
  const errors = [];
  const rating = Number(body.rating);
  if (!Number.isInteger(rating) || rating < 1 || rating > 5) {
    errors.push({ field: 'rating', message: 'Rating harus bilangan bulat 1 sampai 5' });
  }
  const comment = body.comment !== undefined ? String(body.comment).trim() : '';
  if (comment.length > 500) {
    errors.push({ field: 'comment', message: 'Komentar maksimal 500 karakter' });
  }
  if (errors.length > 0) {
    throw ApiError.badRequest('Data ulasan belum valid', errors);
  }
  return {
    rating,
    comment: comment || null,
    planId: body.planId ? Number(body.planId) : null,
  };
}

/** Menghitung ulang rating agregat sebuah kafe dari tabel reviews. */
async function recalculateCafeRating(cafeId) {
  await query(
    `UPDATE cafes c
     SET rating_avg = COALESCE(agg.avg_rating, 0), rating_count = COALESCE(agg.total, 0)
     FROM (
       SELECT ROUND(AVG(rating)::numeric, 2) AS avg_rating, COUNT(*) AS total
       FROM reviews WHERE cafe_id = $1
     ) agg
     WHERE c.id = $1`,
    [cafeId],
  );
}

module.exports = router;
module.exports.validateReview = validateReview;
module.exports.recalculateCafeRating = recalculateCafeRating;
module.exports.readCoordinate = readCoordinate;
