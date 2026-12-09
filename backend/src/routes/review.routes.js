'use strict';

const express = require('express');
const { query } = require('../db');
const { asyncHandler } = require('../utils/asyncHandler');
const { ApiError } = require('../utils/errors');
const { ok, noContent, paginationMeta } = require('../utils/response');
const { intQuery } = require('../utils/validate');
const { toReviewResponse } = require('../models/review.model');
const { authenticate } = require('../middleware/auth.middleware');
const { validateReview, recalculateCafeRating } = require('./cafe.routes');

const router = express.Router();

/**
 * GET /api/reviews/me
 * Semua ulasan milik pengguna yang sedang login.
 */
router.get(
  '/me',
  authenticate,
  asyncHandler(async (req, res) => {
    const page = intQuery(req.query.page, 1, 1, 10_000);
    const limit = intQuery(req.query.limit, 20, 1, 100);
    const offset = (page - 1) * limit;

    const result = await query(
      `SELECT r.*, c.name AS cafe_name, u.name AS user_name, u.avatar_url AS user_avatar_url
       FROM reviews r
       JOIN cafes c ON c.id = r.cafe_id
       JOIN users u ON u.id = r.user_id
       WHERE r.user_id = $1
       ORDER BY r.created_at DESC
       LIMIT $2 OFFSET $3`,
      [req.user.id, limit, offset],
    );

    const countResult = await query('SELECT COUNT(*)::int AS total FROM reviews WHERE user_id = $1', [
      req.user.id,
    ]);

    return ok(
      res,
      result.rows.map(toReviewResponse),
      'Ulasan saya berhasil dimuat',
      paginationMeta({ page, limit, total: countResult.rows[0].total }),
    );
  }),
);

/**
 * PUT /api/reviews/:id
 * Pengguna hanya boleh mengubah ulasannya sendiri.
 */
router.put(
  '/:id',
  authenticate,
  asyncHandler(async (req, res) => {
    const existing = await query('SELECT * FROM reviews WHERE id = $1', [req.params.id]);
    if (existing.rowCount === 0) {
      throw ApiError.notFound('Ulasan tidak ditemukan');
    }
    if (existing.rows[0].user_id !== req.user.id && req.user.role !== 'ADMIN') {
      throw ApiError.forbidden('Anda hanya dapat mengubah ulasan milik sendiri');
    }

    const data = validateReview(req.body);
    await query('UPDATE reviews SET rating = $1, comment = $2 WHERE id = $3', [
      data.rating,
      data.comment,
      req.params.id,
    ]);
    await recalculateCafeRating(existing.rows[0].cafe_id);

    const full = await query(
      `SELECT r.*, c.name AS cafe_name, u.name AS user_name, u.avatar_url AS user_avatar_url
       FROM reviews r JOIN cafes c ON c.id = r.cafe_id JOIN users u ON u.id = r.user_id
       WHERE r.id = $1`,
      [req.params.id],
    );

    return ok(res, toReviewResponse(full.rows[0]), 'Ulasan berhasil diperbarui');
  }),
);

/**
 * DELETE /api/reviews/:id
 */
router.delete(
  '/:id',
  authenticate,
  asyncHandler(async (req, res) => {
    const existing = await query('SELECT * FROM reviews WHERE id = $1', [req.params.id]);
    if (existing.rowCount === 0) {
      throw ApiError.notFound('Ulasan tidak ditemukan');
    }
    if (existing.rows[0].user_id !== req.user.id && req.user.role !== 'ADMIN') {
      throw ApiError.forbidden('Anda hanya dapat menghapus ulasan milik sendiri');
    }

    await query('DELETE FROM reviews WHERE id = $1', [req.params.id]);
    await recalculateCafeRating(existing.rows[0].cafe_id);

    return noContent(res, 'Ulasan berhasil dihapus');
  }),
);

module.exports = router;
