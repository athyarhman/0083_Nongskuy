'use strict';

const { verifyAccessToken } = require('../utils/jwt');
const { ApiError } = require('../utils/errors');
const { query } = require('../db');
const { toUserResponse } = require('../models/user.model');

/**
 * Memastikan request membawa access token JWT yang valid, lalu menempelkan
 * data pengguna ke `req.user`.
 */
async function authenticate(req, res, next) {
  try {
    const header = req.headers.authorization || '';
    const [scheme, token] = header.split(' ');
    if (scheme !== 'Bearer' || !token) {
      throw ApiError.unauthorized('Header Authorization tidak ditemukan');
    }

    let payload;
    try {
      payload = verifyAccessToken(token);
    } catch (error) {
      throw ApiError.unauthorized('Access token tidak valid atau sudah kedaluwarsa');
    }

    const result = await query(
      'SELECT id, name, email, phone, bio, avatar_url, role, created_at FROM users WHERE id = $1',
      [payload.sub],
    );
    if (result.rowCount === 0) {
      throw ApiError.unauthorized('Akun pemilik token sudah tidak tersedia');
    }

    req.user = toUserResponse(result.rows[0]);
    req.tokenPayload = payload;
    next();
  } catch (error) {
    next(error);
  }
}

/**
 * Sama seperti authenticate tetapi tidak mewajibkan token.
 * Dipakai pada endpoint yang hasilnya berbeda untuk pengguna login
 * (misalnya menyertakan status "sudah digabung" pada daftar rencana).
 */
async function optionalAuth(req, res, next) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) {
    req.user = null;
    return next();
  }
  return authenticate(req, res, next);
}

module.exports = { authenticate, optionalAuth };
