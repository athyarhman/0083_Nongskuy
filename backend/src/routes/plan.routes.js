'use strict';

const express = require('express');
const { query, withTransaction } = require('../db');
const { asyncHandler } = require('../utils/asyncHandler');
const { ApiError } = require('../utils/errors');
const { ok, created, noContent, paginationMeta } = require('../utils/response');
const { intQuery, stringQuery, boolQuery } = require('../utils/validate');
const { toPlanResponse } = require('../models/plan.model');
const { toParticipantResponse } = require('../models/participant.model');
const { authenticate, optionalAuth } = require('../middleware/auth.middleware');

const router = express.Router();

const PLAN_STATUSES = ['OPEN', 'FULL', 'CANCELLED', 'COMPLETED'];
const GENDER_PREFERENCES = ['ANY', 'PRIA', 'WANITA'];

/** Subquery jumlah peserta yang sudah disetujui. */
const APPROVED_COUNT_SQL = `(
  SELECT COUNT(*)::int FROM plan_participants pp
  WHERE pp.plan_id = p.id AND pp.status = 'APPROVED'
)`;

/** Ekspresi jarak Haversine terhadap kafe rencana. */
function distanceSql(latParam, lngParam) {
  return `
  (6371 * ACOS(
    GREATEST(-1.0, LEAST(1.0,
      COS(RADIANS(${latParam})) * COS(RADIANS(c.latitude)) *
      COS(RADIANS(c.longitude) - RADIANS(${lngParam})) +
      SIN(RADIANS(${latParam})) * SIN(RADIANS(c.latitude))
    ))
  ))`;
}

function readCoordinate(req) {
  const lat = Number.parseFloat(req.query.lat);
  const lng = Number.parseFloat(req.query.lng);
  const valid =
    Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180;
  return valid ? { lat, lng } : null;
}

/**
 * Query dasar untuk rencana nongkrong, sudah menyertakan data kafe, host,
 * jumlah peserta, status keikutsertaan pengguna, dan jarak (opsional).
 *
 * @param {object} options
 * @param {number} options.viewerId id pengguna yang sedang login (0 bila anonim)
 * @param {object|null} options.coords koordinat pengguna
 */
function planSelect({ viewerId, coords, withTotal = false }) {
  const params = [];
  let distanceColumn = 'NULL::double precision AS distance_km';
  if (coords) {
    params.push(coords.lat, coords.lng);
    distanceColumn = `${distanceSql(`$${params.length - 1}`, `$${params.length}`)} AS distance_km`;
  }
  params.push(viewerId);
  const viewerParam = `$${params.length}`;

  // COUNT(*) OVER() dihitung sebelum LIMIT/OFFSET sehingga kolom ini berisi
  // total seluruh baris yang cocok (dipakai untuk meta paginasi).
  const totalColumn = withTotal ? 'COUNT(*) OVER() AS total_count,' : '';

  const select = `
    SELECT p.*, c.name AS cafe_name, c.address AS cafe_address, c.photo_url AS cafe_photo_url,
           c.latitude AS cafe_latitude, c.longitude AS cafe_longitude, c.facilities AS cafe_facilities,
           u.name AS host_name, u.avatar_url AS host_avatar_url,
           ${APPROVED_COUNT_SQL} AS approved_count,
           (p.host_id = ${viewerParam}) AS is_host,
           (SELECT pp2.status FROM plan_participants pp2
             WHERE pp2.plan_id = p.id AND pp2.user_id = ${viewerParam}) AS my_participant_status,
           ${totalColumn}
           ${distanceColumn}
    FROM hangout_plans p
    JOIN cafes c ON c.id = p.cafe_id
    JOIN users u ON u.id = p.host_id
  `;

  return { select, params, viewerParam };
}

/**
 * GET /api/plans
 * Pencarian + filter daftar rencana nongkrong.
 * Filter: q, status, cafeId, mine, joined, hostId, upcoming, sort.
 */
router.get(
  '/',
  optionalAuth,
  asyncHandler(async (req, res) => {
    const page = intQuery(req.query.page, 1, 1, 10_000);
    const limit = intQuery(req.query.limit, 10, 1, 100);
    const search = stringQuery(req.query.q);
    const status = stringQuery(req.query.status);
    const cafeId = req.query.cafeId ? Number(req.query.cafeId) : null;
    const hostId = req.query.hostId ? Number(req.query.hostId) : null;
    const mine = boolQuery(req.query.mine);
    const joined = boolQuery(req.query.joined);
    const upcoming = boolQuery(req.query.upcoming);
    const sort = (stringQuery(req.query.sort) || 'soonest').toLowerCase();
    const coords = readCoordinate(req);
    const viewerId = req.user ? req.user.id : 0;

    const { select, params, viewerParam } = planSelect({ viewerId, coords, withTotal: true });
    const conditions = [];

    if (search) {
      params.push(`%${search.toLowerCase()}%`);
      conditions.push(
        `(LOWER(p.title) LIKE $${params.length} OR LOWER(COALESCE(p.description, '')) LIKE $${params.length}
          OR LOWER(c.name) LIKE $${params.length})`,
      );
    }
    if (status) {
      const normalized = status.toUpperCase();
      if (!PLAN_STATUSES.includes(normalized)) {
        throw ApiError.badRequest(`Status harus salah satu dari: ${PLAN_STATUSES.join(', ')}`);
      }
      params.push(normalized);
      conditions.push(`p.status = $${params.length}`);
    }
    if (cafeId) {
      params.push(cafeId);
      conditions.push(`p.cafe_id = $${params.length}`);
    }
    if (hostId) {
      params.push(hostId);
      conditions.push(`p.host_id = $${params.length}`);
    }
    if (mine) {
      conditions.push(`p.host_id = ${viewerParam}`);
    }
    if (joined) {
      conditions.push(
        `EXISTS (SELECT 1 FROM plan_participants pj
                 WHERE pj.plan_id = p.id AND pj.user_id = ${viewerParam}
                   AND pj.status IN ('PENDING', 'APPROVED'))`,
      );
    }
    if (upcoming) {
      conditions.push('p.scheduled_at >= NOW()');
    }

    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';

    const orderBy = (() => {
      switch (sort) {
        case 'newest':
          return 'p.created_at DESC';
        case 'distance':
          return coords ? 'distance_km ASC NULLS LAST' : 'p.scheduled_at ASC';
        case 'popular':
          return 'approved_count DESC, p.scheduled_at ASC';
        default:
          return 'p.scheduled_at ASC';
      }
    })();

    const offset = (page - 1) * limit;
    const listParams = [...params, limit, offset];

    // COUNT(*) OVER() memberi total baris sebelum LIMIT, sehingga parameter
    // koordinat & id pengguna tetap terpakai walaupun tanpa filter apa pun.
    const listResult = await query(
      `${select}
       ${whereClause}
       ORDER BY ${orderBy}
       LIMIT $${params.length + 1} OFFSET $${params.length + 2}`,
      listParams,
    );

    const total = listResult.rows.length > 0 ? Number(listResult.rows[0].total_count) : 0;

    return ok(
      res,
      listResult.rows.map(toPlanResponse),
      'Daftar rencana nongkrong berhasil dimuat',
      paginationMeta({ page, limit, total }),
    );
  }),
);

/** GET /api/plans/:id */
router.get(
  '/:id',
  optionalAuth,
  asyncHandler(async (req, res) => {
    const coords = readCoordinate(req);
    const { select, params } = planSelect({ viewerId: req.user ? req.user.id : 0, coords });
    params.push(req.params.id);

    const result = await query(`${select} WHERE p.id = $${params.length}`, params);
    if (result.rowCount === 0) {
      throw ApiError.notFound('Rencana nongkrong tidak ditemukan');
    }
    return ok(res, toPlanResponse(result.rows[0]), 'Detail rencana berhasil dimuat');
  }),
);

/** Memvalidasi payload rencana, dipakai untuk create dan update. */
function buildPlanValues(body, { partial = false } = {}) {
  const data = {};
  const errors = [];

  if (body.title !== undefined || !partial) {
    const title = String(body.title || '').trim();
    if (title.length < 5) errors.push({ field: 'title', message: 'Judul minimal 5 karakter' });
    else if (title.length > 150) errors.push({ field: 'title', message: 'Judul maksimal 150 karakter' });
    else data.title = title;
  }

  if (body.description !== undefined) {
    data.description = String(body.description).trim() || null;
  }

  if (body.cafeId !== undefined || !partial) {
    const cafeId = Number(body.cafeId);
    if (!Number.isInteger(cafeId) || cafeId <= 0) {
      errors.push({ field: 'cafeId', message: 'Kafe wajib dipilih' });
    } else {
      data.cafeId = cafeId;
    }
  }

  if (body.scheduledAt !== undefined || !partial) {
    const scheduledAt = new Date(body.scheduledAt);
    if (Number.isNaN(scheduledAt.getTime())) {
      errors.push({ field: 'scheduledAt', message: 'Tanggal dan jam wajib diisi dengan format valid' });
    } else if (!partial && scheduledAt.getTime() < Date.now() - 60_000) {
      errors.push({ field: 'scheduledAt', message: 'Jadwal nongkrong tidak boleh di masa lalu' });
    } else {
      data.scheduledAt = scheduledAt;
    }
  }

  if (body.maxParticipants !== undefined || !partial) {
    const maxParticipants = Number(body.maxParticipants);
    if (!Number.isInteger(maxParticipants) || maxParticipants < 2 || maxParticipants > 20) {
      errors.push({ field: 'maxParticipants', message: 'Jumlah peserta harus 2 sampai 20' });
    } else {
      data.maxParticipants = maxParticipants;
    }
  }

  if (body.genderPreference !== undefined) {
    const genderPreference = String(body.genderPreference).toUpperCase();
    if (!GENDER_PREFERENCES.includes(genderPreference)) {
      errors.push({ field: 'genderPreference', message: 'Preferensi gender tidak dikenal' });
    } else {
      data.genderPreference = genderPreference;
    }
  }

  if (body.status !== undefined) {
    const status = String(body.status).toUpperCase();
    if (!PLAN_STATUSES.includes(status)) {
      errors.push({ field: 'status', message: `Status harus salah satu dari: ${PLAN_STATUSES.join(', ')}` });
    } else {
      data.status = status;
    }
  }

  if (errors.length > 0) {
    throw ApiError.badRequest('Data rencana belum valid', errors);
  }
  return data;
}

/** POST /api/plans */
router.post(
  '/',
  authenticate,
  asyncHandler(async (req, res) => {
    const data = buildPlanValues(req.body);

    const cafeResult = await query('SELECT id FROM cafes WHERE id = $1', [data.cafeId]);
    if (cafeResult.rowCount === 0) {
      throw ApiError.badRequest('Kafe yang dipilih tidak ditemukan');
    }

    const inserted = await query(
      `INSERT INTO hangout_plans (title, description, host_id, cafe_id, scheduled_at,
                                  max_participants, status, gender_preference)
       VALUES ($1, $2, $3, $4, $5, $6, 'OPEN', $7)
       RETURNING id`,
      [
        data.title,
        data.description || null,
        req.user.id,
        data.cafeId,
        data.scheduledAt,
        data.maxParticipants,
        data.genderPreference || 'ANY',
      ],
    );

    const coords = readCoordinate(req);
    const { select, params } = planSelect({ viewerId: req.user.id, coords });
    params.push(inserted.rows[0].id);
    const full = await query(`${select} WHERE p.id = $${params.length}`, params);

    return created(res, toPlanResponse(full.rows[0]), 'Rencana nongkrong berhasil dibuat');
  }),
);

/**
 * PUT /api/plans/:id
 * Hanya host pemilik rencana atau ADMIN yang boleh mengubah.
 */
router.put(
  '/:id',
  authenticate,
  asyncHandler(async (req, res) => {
    const existing = await query('SELECT * FROM hangout_plans WHERE id = $1', [req.params.id]);
    if (existing.rowCount === 0) {
      throw ApiError.notFound('Rencana nongkrong tidak ditemukan');
    }
    const plan = existing.rows[0];
    if (plan.host_id !== req.user.id && req.user.role !== 'ADMIN') {
      throw ApiError.forbidden('Hanya pembuat rencana yang boleh mengubah data ini');
    }

    const data = buildPlanValues(req.body, { partial: true });

    if (data.cafeId) {
      const cafeResult = await query('SELECT id FROM cafes WHERE id = $1', [data.cafeId]);
      if (cafeResult.rowCount === 0) {
        throw ApiError.badRequest('Kafe yang dipilih tidak ditemukan');
      }
    }

    const columnByField = {
      title: 'title',
      description: 'description',
      cafeId: 'cafe_id',
      scheduledAt: 'scheduled_at',
      maxParticipants: 'max_participants',
      genderPreference: 'gender_preference',
      status: 'status',
    };

    const fields = [];
    const values = [];
    for (const [field, column] of Object.entries(columnByField)) {
      if (data[field] !== undefined) {
        values.push(data[field]);
        fields.push(`${column} = $${values.length}`);
      }
    }

    if (fields.length === 0) {
      throw ApiError.badRequest('Tidak ada data yang diubah');
    }

    values.push(req.params.id);
    await query(`UPDATE hangout_plans SET ${fields.join(', ')} WHERE id = $${values.length}`, values);

    const coords = readCoordinate(req);
    const { select, params } = planSelect({ viewerId: req.user.id, coords });
    params.push(req.params.id);
    const full = await query(`${select} WHERE p.id = $${params.length}`, params);

    return ok(res, toPlanResponse(full.rows[0]), 'Rencana nongkrong berhasil diperbarui');
  }),
);

/** DELETE /api/plans/:id (host atau ADMIN) */
router.delete(
  '/:id',
  authenticate,
  asyncHandler(async (req, res) => {
    const existing = await query('SELECT host_id FROM hangout_plans WHERE id = $1', [req.params.id]);
    if (existing.rowCount === 0) {
      throw ApiError.notFound('Rencana nongkrong tidak ditemukan');
    }
    if (existing.rows[0].host_id !== req.user.id && req.user.role !== 'ADMIN') {
      throw ApiError.forbidden('Hanya pembuat rencana yang boleh menghapus data ini');
    }

    await query('DELETE FROM hangout_plans WHERE id = $1', [req.params.id]);
    return noContent(res, 'Rencana nongkrong berhasil dihapus');
  }),
);

/** PATCH /api/plans/:id/status (host atau ADMIN) */
router.patch(
  '/:id/status',
  authenticate,
  asyncHandler(async (req, res) => {
    const status = String(req.body.status || '').toUpperCase();
    if (!PLAN_STATUSES.includes(status)) {
      throw ApiError.badRequest(`Status harus salah satu dari: ${PLAN_STATUSES.join(', ')}`);
    }

    const existing = await query('SELECT host_id FROM hangout_plans WHERE id = $1', [req.params.id]);
    if (existing.rowCount === 0) {
      throw ApiError.notFound('Rencana nongkrong tidak ditemukan');
    }
    if (existing.rows[0].host_id !== req.user.id && req.user.role !== 'ADMIN') {
      throw ApiError.forbidden('Hanya pembuat rencana yang boleh mengubah status');
    }

    await query('UPDATE hangout_plans SET status = $1 WHERE id = $2', [status, req.params.id]);
    return ok(res, { id: Number(req.params.id), status }, 'Status rencana berhasil diperbarui');
  }),
);

/**
 * GET /api/plans/:id/participants
 * Host dan ADMIN melihat semua pengaju; pengguna lain hanya melihat peserta
 * yang sudah disetujui.
 */
router.get(
  '/:id/participants',
  authenticate,
  asyncHandler(async (req, res) => {
    const planResult = await query('SELECT id, host_id FROM hangout_plans WHERE id = $1', [req.params.id]);
    if (planResult.rowCount === 0) {
      throw ApiError.notFound('Rencana nongkrong tidak ditemukan');
    }
    const plan = planResult.rows[0];
    const canManage = plan.host_id === req.user.id || req.user.role === 'ADMIN';

    const statusFilter = canManage ? '' : `AND pp.status = 'APPROVED'`;
    const result = await query(
      `SELECT pp.*, u.name AS user_name, u.email AS user_email,
              u.avatar_url AS user_avatar_url, u.bio AS user_bio
       FROM plan_participants pp
       JOIN users u ON u.id = pp.user_id
       WHERE pp.plan_id = $1 ${statusFilter}
       ORDER BY (pp.status = 'PENDING') DESC, pp.joined_at ASC`,
      [req.params.id],
    );

    return ok(res, result.rows.map(toParticipantResponse), 'Daftar peserta berhasil dimuat', {
      canManage,
    });
  }),
);

/**
 * POST /api/plans/:id/participants
 * Mengajukan diri ikut nongkrong.
 */
router.post(
  '/:id/participants',
  authenticate,
  asyncHandler(async (req, res) => {
    const note = req.body && req.body.note ? String(req.body.note).slice(0, 255) : null;

    const result = await withTransaction(async (client) => {
      const planResult = await client.query(
        'SELECT * FROM hangout_plans WHERE id = $1 FOR UPDATE',
        [req.params.id],
      );
      if (planResult.rowCount === 0) {
        throw ApiError.notFound('Rencana nongkrong tidak ditemukan');
      }
      const plan = planResult.rows[0];

      if (plan.host_id === req.user.id) {
        throw ApiError.badRequest('Anda adalah pembuat rencana ini');
      }
      if (plan.status !== 'OPEN') {
        throw ApiError.badRequest(`Rencana ini sudah berstatus ${plan.status} sehingga tidak bisa diikuti`);
      }

      const duplicate = await client.query(
        'SELECT status FROM plan_participants WHERE plan_id = $1 AND user_id = $2',
        [plan.id, req.user.id],
      );
      if (duplicate.rowCount > 0 && ['PENDING', 'APPROVED'].includes(duplicate.rows[0].status)) {
        throw ApiError.conflict('Anda sudah mengajukan diri pada rencana ini');
      }

      const countResult = await client.query(
        `SELECT COUNT(*)::int AS total FROM plan_participants
         WHERE plan_id = $1 AND status = 'APPROVED'`,
        [plan.id],
      );
      if (countResult.rows[0].total >= plan.max_participants) {
        throw ApiError.conflict('Kuota rencana ini sudah penuh');
      }

      const inserted = await client.query(
        `INSERT INTO plan_participants (plan_id, user_id, status, note)
         VALUES ($1, $2, 'PENDING', $3)
         ON CONFLICT (plan_id, user_id)
         DO UPDATE SET status = 'PENDING', note = EXCLUDED.note, joined_at = NOW()
         RETURNING *`,
        [plan.id, req.user.id, note],
      );

      return inserted.rows[0];
    });

    const full = await query(
      `SELECT pp.*, u.name AS user_name, u.email AS user_email,
              u.avatar_url AS user_avatar_url, u.bio AS user_bio
       FROM plan_participants pp JOIN users u ON u.id = pp.user_id
       WHERE pp.id = $1`,
      [result.id],
    );

    return created(res, toParticipantResponse(full.rows[0]), 'Permintaan bergabung berhasil dikirim');
  }),
);

/**
 * PATCH /api/plans/:id/participants/:participantId
 * Host menyetujui atau menolak permintaan bergabung.
 */
router.patch(
  '/:id/participants/:participantId',
  authenticate,
  asyncHandler(async (req, res) => {
    const status = String(req.body.status || '').toUpperCase();
    if (!['APPROVED', 'REJECTED'].includes(status)) {
      throw ApiError.badRequest('Status harus APPROVED atau REJECTED');
    }

    const result = await withTransaction(async (client) => {
      const planResult = await client.query(
        'SELECT * FROM hangout_plans WHERE id = $1 FOR UPDATE',
        [req.params.id],
      );
      if (planResult.rowCount === 0) {
        throw ApiError.notFound('Rencana nongkrong tidak ditemukan');
      }
      const plan = planResult.rows[0];
      if (plan.host_id !== req.user.id && req.user.role !== 'ADMIN') {
        throw ApiError.forbidden('Hanya pembuat rencana yang boleh menyetujui peserta');
      }

      const participantResult = await client.query(
        'SELECT * FROM plan_participants WHERE id = $1 AND plan_id = $2',
        [req.params.participantId, req.params.id],
      );
      if (participantResult.rowCount === 0) {
        throw ApiError.notFound('Peserta tidak ditemukan pada rencana ini');
      }

      if (status === 'APPROVED') {
        const countResult = await client.query(
          `SELECT COUNT(*)::int AS total FROM plan_participants
           WHERE plan_id = $1 AND status = 'APPROVED'`,
          [plan.id],
        );
        if (countResult.rows[0].total >= plan.max_participants) {
          throw ApiError.conflict('Kuota peserta sudah penuh, tidak bisa menyetujui lagi');
        }
      }

      const updated = await client.query(
        'UPDATE plan_participants SET status = $1 WHERE id = $2 RETURNING *',
        [status, req.params.participantId],
      );

      // Sinkronkan status rencana dengan jumlah peserta yang disetujui.
      const finalCount = await client.query(
        `SELECT COUNT(*)::int AS total FROM plan_participants
         WHERE plan_id = $1 AND status = 'APPROVED'`,
        [plan.id],
      );
      const total = finalCount.rows[0].total;
      if (plan.status === 'OPEN' && total >= plan.max_participants) {
        await client.query(`UPDATE hangout_plans SET status = 'FULL' WHERE id = $1`, [plan.id]);
      } else if (plan.status === 'FULL' && total < plan.max_participants) {
        await client.query(`UPDATE hangout_plans SET status = 'OPEN' WHERE id = $1`, [plan.id]);
      }

      return updated.rows[0];
    });

    const full = await query(
      `SELECT pp.*, u.name AS user_name, u.email AS user_email,
              u.avatar_url AS user_avatar_url, u.bio AS user_bio
       FROM plan_participants pp JOIN users u ON u.id = pp.user_id
       WHERE pp.id = $1`,
      [result.id],
    );

    return ok(
      res,
      toParticipantResponse(full.rows[0]),
      status === 'APPROVED' ? 'Peserta berhasil disetujui' : 'Permintaan peserta ditolak',
    );
  }),
);

/**
 * DELETE /api/plans/:id/participants/:participantId
 * Peserta dapat keluar sendiri; host atau ADMIN dapat mengeluarkan peserta.
 */
router.delete(
  '/:id/participants/:participantId',
  authenticate,
  asyncHandler(async (req, res) => {
    await withTransaction(async (client) => {
      const planResult = await client.query(
        'SELECT * FROM hangout_plans WHERE id = $1 FOR UPDATE',
        [req.params.id],
      );
      if (planResult.rowCount === 0) {
        throw ApiError.notFound('Rencana nongkrong tidak ditemukan');
      }
      const plan = planResult.rows[0];

      const participantResult = await client.query(
        'SELECT * FROM plan_participants WHERE id = $1 AND plan_id = $2',
        [req.params.participantId, req.params.id],
      );
      if (participantResult.rowCount === 0) {
        throw ApiError.notFound('Peserta tidak ditemukan pada rencana ini');
      }
      const participant = participantResult.rows[0];

      const isSelf = participant.user_id === req.user.id;
      const canManage = plan.host_id === req.user.id || req.user.role === 'ADMIN';
      if (!isSelf && !canManage) {
        throw ApiError.forbidden('Anda tidak berhak mengeluarkan peserta ini');
      }

      await client.query('DELETE FROM plan_participants WHERE id = $1', [participant.id]);

      const finalCount = await client.query(
        `SELECT COUNT(*)::int AS total FROM plan_participants
         WHERE plan_id = $1 AND status = 'APPROVED'`,
        [plan.id],
      );
      if (plan.status === 'FULL' && finalCount.rows[0].total < plan.max_participants) {
        await client.query(`UPDATE hangout_plans SET status = 'OPEN' WHERE id = $1`, [plan.id]);
      }
    });

    return noContent(res, 'Peserta berhasil dikeluarkan dari rencana');
  }),
);

module.exports = router;
