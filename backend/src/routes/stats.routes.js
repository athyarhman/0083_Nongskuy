'use strict';

const express = require('express');
const { query } = require('../db');
const { asyncHandler } = require('../utils/asyncHandler');
const { ok } = require('../utils/response');
const { authenticate } = require('../middleware/auth.middleware');
const { requireRole } = require('../middleware/role.middleware');

const router = express.Router();

/**
 * GET /api/stats/summary
 * Ringkasan angka untuk dasbor admin.
 */
router.get(
  '/summary',
  authenticate,
  requireRole('ADMIN'),
  asyncHandler(async (req, res) => {
    const [counts, statuses, topCafes, recentPlans] = await Promise.all([
      query(`
        SELECT
          (SELECT COUNT(*)::int FROM users)  AS total_users,
          (SELECT COUNT(*)::int FROM cafes)  AS total_cafes,
          (SELECT COUNT(*)::int FROM hangout_plans) AS total_plans,
          (SELECT COUNT(*)::int FROM reviews) AS total_reviews,
          (SELECT COUNT(*)::int FROM plan_participants WHERE status = 'PENDING') AS pending_requests
      `),
      query(`
        SELECT status, COUNT(*)::int AS total
        FROM hangout_plans GROUP BY status ORDER BY status
      `),
      query(`
        SELECT c.id, c.name, c.district, c.rating_avg, c.rating_count,
               (SELECT COUNT(*)::int FROM hangout_plans p WHERE p.cafe_id = c.id) AS plan_count
        FROM cafes c
        ORDER BY c.rating_avg DESC, c.rating_count DESC
        LIMIT 5
      `),
      query(`
        SELECT p.id, p.title, p.scheduled_at, p.status, c.name AS cafe_name, u.name AS host_name
        FROM hangout_plans p
        JOIN cafes c ON c.id = p.cafe_id
        JOIN users u ON u.id = p.host_id
        ORDER BY p.created_at DESC
        LIMIT 5
      `),
    ]);

    return ok(
      res,
      {
        summary: counts.rows[0],
        plansByStatus: statuses.rows.map((row) => ({ status: row.status, total: row.total })),
        topCafes: topCafes.rows.map((row) => ({
          id: Number(row.id),
          name: row.name,
          district: row.district,
          ratingAvg: Number(row.rating_avg),
          ratingCount: row.rating_count,
          planCount: row.plan_count,
        })),
        recentPlans: recentPlans.rows.map((row) => ({
          id: Number(row.id),
          title: row.title,
          scheduledAt: row.scheduled_at,
          status: row.status,
          cafeName: row.cafe_name,
          hostName: row.host_name,
        })),
      },
      'Ringkasan dasbor berhasil dimuat',
    );
  }),
);

module.exports = router;
