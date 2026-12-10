'use strict';

const express = require('express');
const { query } = require('../db');
const { asyncHandler } = require('../utils/asyncHandler');
const { ApiError } = require('../utils/errors');
const { ok, created, noContent, paginationMeta } = require('../utils/response');
const { intQuery, stringQuery } = require('../utils/validate');
const { hashPassword } = require('../utils/security');
const { toUserResponse } = require('../models/user.model');
const { authenticate } = require('../middleware/auth.middleware');
const { requireRole } = require('../middleware/role.middleware');

const router = express.Router();

// Seluruh endpoint pada file ini khusus ADMIN.
router.use(authenticate, requireRole('ADMIN'));

/**
 * GET /api/users
 * Daftar pengguna dengan pencarian nama/email dan filter peran.
 */
router.get(
  '/',
  asyncHandler(async (req, res) => {
    const page = intQuery(req.query.page, 1, 1, 10_000);
    const limit = intQuery(req.query.limit, 10, 1, 100);
    const search = stringQuery(req.query.q);
    const role = stringQuery(req.query.role);

    const conditions = [];
    const values = [];

    if (search) {
      values.push(`%${search.toLowerCase()}%`);
      conditions.push(
        `(LOWER(name) LIKE $${values.length} OR LOWER(email) LIKE $${values.length})`,
      );
    }
    if (role) {
      values.push(role.toUpperCase());
      conditions.push(`role = $${values.length}`);
    }

    const whereClause = conditions.length > 0 ? `WHERE ${conditions.join(' AND ')}` : '';
    const offset = (page - 1) * limit;
    const listValues = [...values, limit, offset];

    const result = await query(
      `SELECT id, name, email, phone, bio, avatar_url, role, is_active, created_at
       FROM users ${whereClause}
       ORDER BY created_at DESC
       LIMIT $${values.length + 1} OFFSET $${values.length + 2}`,
      listValues,
    );

    const countResult = await query(`SELECT COUNT(*)::int AS total FROM users ${whereClause}`, values);

    const data = result.rows.map((row) => ({ ...toUserResponse(row), isActive: row.is_active }));

    return ok(res, data, 'Daftar pengguna berhasil dimuat', paginationMeta({
      page,
      limit,
      total: countResult.rows[0].total,
    }));
  }),
);

/** GET /api/users/:id */
router.get(
  '/:id',
  asyncHandler(async (req, res) => {
    const result = await query(
      `SELECT id, name, email, phone, bio, avatar_url, role, is_active, created_at
       FROM users WHERE id = $1`,
      [req.params.id],
    );
    if (result.rowCount === 0) {
      throw ApiError.notFound('Pengguna tidak ditemukan');
    }
    return ok(res, { ...toUserResponse(result.rows[0]), isActive: result.rows[0].is_active }, 'Detail pengguna dimuat');
  }),
);

/** POST /api/users (ADMIN membuat akun baru, termasuk peran ADMIN) */
router.post(
  '/',
  asyncHandler(async (req, res) => {
    const { name, email, password, phone, bio, role } = req.body || {};

    const errors = [];
    if (!name || String(name).trim().length < 3) {
      errors.push({ field: 'name', message: 'Nama minimal 3 karakter' });
    }
    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(String(email))) {
      errors.push({ field: 'email', message: 'Format email tidak valid' });
    }
    if (!password || String(password).length < 8) {
      errors.push({ field: 'password', message: 'Password minimal 8 karakter' });
    }
    const normalizedRole = String(role || 'USER').toUpperCase();
    if (!['ADMIN', 'USER'].includes(normalizedRole)) {
      errors.push({ field: 'role', message: 'Peran harus ADMIN atau USER' });
    }
    if (errors.length > 0) {
      throw ApiError.badRequest('Data pengguna belum valid', errors);
    }

    const duplicate = await query('SELECT id FROM users WHERE email = $1', [
      String(email).toLowerCase(),
    ]);
    if (duplicate.rowCount > 0) {
      throw ApiError.conflict('Email sudah terdaftar');
    }

    const passwordHash = await hashPassword(String(password));
    const result = await query(
      `INSERT INTO users (name, email, password_hash, phone, bio, role)
       VALUES ($1, $2, $3, $4, $5, $6)
       RETURNING id, name, email, phone, bio, avatar_url, role, is_active, created_at`,
      [String(name).trim(), String(email).toLowerCase(), passwordHash, phone || null, bio || null, normalizedRole],
    );

    return created(res, toUserResponse(result.rows[0]), 'Akun pengguna berhasil dibuat');
  }),
);

/** PUT /api/users/:id (ADMIN) */
router.put(
  '/:id',
  asyncHandler(async (req, res) => {
    const existing = await query('SELECT id FROM users WHERE id = $1', [req.params.id]);
    if (existing.rowCount === 0) {
      throw ApiError.notFound('Pengguna tidak ditemukan');
    }

    const fields = [];
    const values = [];
    const body = req.body || {};

    if (body.name !== undefined) {
      const name = String(body.name).trim();
      if (name.length < 3) throw ApiError.badRequest('Nama minimal 3 karakter');
      values.push(name);
      fields.push(`name = $${values.length}`);
    }
    if (body.email !== undefined) {
      const email = String(body.email).trim().toLowerCase();
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(email)) {
        throw ApiError.badRequest('Format email tidak valid');
      }
      const duplicate = await query('SELECT id FROM users WHERE email = $1 AND id <> $2', [
        email,
        req.params.id,
      ]);
      if (duplicate.rowCount > 0) throw ApiError.conflict('Email sudah dipakai pengguna lain');
      values.push(email);
      fields.push(`email = $${values.length}`);
    }
    if (body.phone !== undefined) {
      values.push(String(body.phone).trim() || null);
      fields.push(`phone = $${values.length}`);
    }
    if (body.bio !== undefined) {
      values.push(String(body.bio).trim() || null);
      fields.push(`bio = $${values.length}`);
    }
    if (body.role !== undefined) {
      const role = String(body.role).toUpperCase();
      if (!['ADMIN', 'USER'].includes(role)) throw ApiError.badRequest('Peran harus ADMIN atau USER');
      values.push(role);
      fields.push(`role = $${values.length}`);
    }
    if (body.isActive !== undefined) {
      values.push(Boolean(body.isActive));
      fields.push(`is_active = $${values.length}`);
    }
    if (body.password !== undefined) {
      if (String(body.password).length < 8) throw ApiError.badRequest('Password minimal 8 karakter');
      values.push(await hashPassword(String(body.password)));
      fields.push(`password_hash = $${values.length}`);
    }

    if (fields.length === 0) {
      throw ApiError.badRequest('Tidak ada data yang diubah');
    }

    values.push(req.params.id);
    const result = await query(
      `UPDATE users SET ${fields.join(', ')} WHERE id = $${values.length}
       RETURNING id, name, email, phone, bio, avatar_url, role, is_active, created_at`,
      values,
    );

    return ok(res, toUserResponse(result.rows[0]), 'Data pengguna berhasil diperbarui');
  }),
);

/** DELETE /api/users/:id (ADMIN, tidak boleh menghapus akun sendiri) */
router.delete(
  '/:id',
  asyncHandler(async (req, res) => {
    if (Number(req.params.id) === req.user.id) {
      throw ApiError.badRequest('Anda tidak dapat menghapus akun sendiri');
    }
    const result = await query('DELETE FROM users WHERE id = $1 RETURNING id', [req.params.id]);
    if (result.rowCount === 0) {
      throw ApiError.notFound('Pengguna tidak ditemukan');
    }
    return noContent(res, 'Akun pengguna berhasil dihapus');
  }),
);

module.exports = router;
