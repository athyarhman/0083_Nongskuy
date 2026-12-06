'use strict';

const express = require('express');
const { query } = require('../db');
const { asyncHandler } = require('../utils/asyncHandler');
const { ApiError } = require('../utils/errors');
const { ok, created } = require('../utils/response');
const { validate } = require('../utils/validate');
const { hashPassword, verifyPassword } = require('../utils/security');
const { toUserResponse } = require('../models/user.model');
const { authenticate } = require('../middleware/auth.middleware');
const { upload, toPublicUrl } = require('../middleware/upload.middleware');
const authService = require('../services/auth.service');

const router = express.Router();

/**
 * POST /api/auth/register
 * Mendaftarkan pengguna baru dengan peran USER.
 */
router.post(
  '/register',
  asyncHandler(async (req, res) => {
    const data = validate(req.body, {
      name: { type: 'string', required: true, min: 3, max: 100, label: 'Nama' },
      email: { type: 'email', required: true },
      password: { type: 'password', required: true, min: 8, label: 'Password' },
      phone: { type: 'string', max: 25, label: 'Nomor telepon' },
      bio: { type: 'string', max: 500, label: 'Bio' },
    });

    const existing = await query('SELECT id FROM users WHERE email = $1', [data.email]);
    if (existing.rowCount > 0) {
      throw ApiError.conflict('Email sudah terdaftar. Silakan login atau gunakan email lain.');
    }

    const passwordHash = await hashPassword(data.password);
    const inserted = await query(
      `INSERT INTO users (name, email, password_hash, phone, bio, role)
       VALUES ($1, $2, $3, $4, $5, 'USER')
       RETURNING *`,
      [data.name, data.email, passwordHash, data.phone || null, data.bio || null],
    );

    const session = await authService.createSession(inserted.rows[0]);
    return created(res, session, 'Registrasi berhasil. Selamat bergabung di Nongskuy!');
  }),
);

/**
 * POST /api/auth/login
 */
router.post(
  '/login',
  asyncHandler(async (req, res) => {
    const data = validate(req.body, {
      email: { type: 'email', required: true },
      password: { type: 'string', required: true, label: 'Password' },
    });

    const result = await query('SELECT * FROM users WHERE email = $1', [data.email]);
    if (result.rowCount === 0) {
      throw ApiError.unauthorized('Email atau password salah');
    }

    const user = result.rows[0];
    if (!user.is_active) {
      throw ApiError.forbidden('Akun ini sedang dinonaktifkan oleh admin');
    }

    const passwordMatches = await verifyPassword(data.password, user.password_hash);
    if (!passwordMatches) {
      throw ApiError.unauthorized('Email atau password salah');
    }

    const session = await authService.createSession(user);
    return ok(res, session, 'Login berhasil');
  }),
);

/**
 * POST /api/auth/refresh
 * Menukar refresh token dengan pasangan token baru (rotasi).
 */
router.post(
  '/refresh',
  asyncHandler(async (req, res) => {
    const data = validate(req.body, {
      refreshToken: { type: 'string', required: true, label: 'Refresh token' },
    });

    const session = await authService.rotateRefreshToken(data.refreshToken);
    return ok(res, session, 'Token berhasil diperbarui');
  }),
);

/**
 * POST /api/auth/logout
 * Mencabut refresh token yang dikirim.
 */
router.post(
  '/logout',
  asyncHandler(async (req, res) => {
    const refreshToken = req.body && req.body.refreshToken;
    if (refreshToken) {
      await authService.revokeRefreshToken(refreshToken);
    }
    return ok(res, null, 'Logout berhasil');
  }),
);

/** GET /api/auth/me */
router.get(
  '/me',
  authenticate,
  asyncHandler(async (req, res) => ok(res, req.user, 'Profil berhasil dimuat')),
);

/**
 * PATCH /api/auth/me
 * Memperbarui profil pengguna yang sedang login.
 */
router.patch(
  '/me',
  authenticate,
  asyncHandler(async (req, res) => {
    const data = validate(req.body, {
      name: { type: 'string', min: 3, max: 100, label: 'Nama' },
      phone: { type: 'string', max: 25, label: 'Nomor telepon' },
      bio: { type: 'string', max: 500, label: 'Bio' },
    });

    const fields = [];
    const values = [];
    let index = 1;

    for (const [key, value] of Object.entries(data)) {
      const column = key === 'name' ? 'name' : key;
      fields.push(`${column} = $${index}`);
      values.push(value);
      index += 1;
    }

    if (fields.length === 0) {
      throw ApiError.badRequest('Tidak ada data yang diubah');
    }

    values.push(req.user.id);
    const result = await query(
      `UPDATE users SET ${fields.join(', ')} WHERE id = $${index} RETURNING *`,
      values,
    );

    return ok(res, toUserResponse(result.rows[0]), 'Profil berhasil diperbarui');
  }),
);

/**
 * POST /api/auth/me/avatar
 * Unggah foto profil (multipart/form-data, field: avatar).
 */
router.post(
  '/me/avatar',
  authenticate,
  upload.single('avatar'),
  asyncHandler(async (req, res) => {
    if (!req.file) {
      throw ApiError.badRequest('File foto tidak ditemukan. Kirim file pada field "avatar".');
    }
    const avatarUrl = toPublicUrl(req, req.file.filename);
    const result = await query('UPDATE users SET avatar_url = $1 WHERE id = $2 RETURNING *', [
      avatarUrl,
      req.user.id,
    ]);
    return ok(res, toUserResponse(result.rows[0]), 'Foto profil berhasil diperbarui');
  }),
);

/**
 * POST /api/auth/change-password
 */
router.post(
  '/change-password',
  authenticate,
  asyncHandler(async (req, res) => {
    const data = validate(req.body, {
      currentPassword: { type: 'string', required: true, label: 'Password saat ini' },
      newPassword: { type: 'password', required: true, min: 8, label: 'Password baru' },
    });

    const result = await query('SELECT password_hash FROM users WHERE id = $1', [req.user.id]);
    const matches = await verifyPassword(data.currentPassword, result.rows[0].password_hash);
    if (!matches) {
      throw ApiError.badRequest('Password saat ini tidak sesuai');
    }

    const newHash = await hashPassword(data.newPassword);
    await query('UPDATE users SET password_hash = $1 WHERE id = $2', [newHash, req.user.id]);
    await authService.revokeAllSessions(req.user.id);

    return ok(res, null, 'Password berhasil diubah. Silakan login kembali.');
  }),
);

module.exports = router;
