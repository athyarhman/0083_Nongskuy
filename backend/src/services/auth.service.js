'use strict';

const config = require('../config');
const { query } = require('../db');
const { ApiError } = require('../utils/errors');
const { signAccessToken, signRefreshToken, verifyRefreshToken, secondsUntilExpiry } = require('../utils/jwt');
const { hashToken, randomToken } = require('../utils/security');
const { toUserResponse } = require('../models/user.model');

/**
 * Membuat satu sesi baru:
 *  - access token JWT berumur pendek (15 menit)
 *  - refresh token JWT berumur panjang yang hash-nya dicatat di database
 *
 * Refresh token disimpan sebagai hash SHA-256 sehingga isi tabel tidak bisa
 * dipakai langsung bila database bocor.
 */
async function createSession(userRow) {
  const jti = randomToken(16);
  const refreshToken = signRefreshToken(userRow, jti);
  const expiresAt = new Date(Date.now() + config.jwt.refreshExpiresDays * 24 * 60 * 60 * 1000);

  await query(
    `INSERT INTO refresh_tokens (user_id, jti, token_hash, expires_at)
     VALUES ($1, $2, $3, $4)`,
    [userRow.id, jti, hashToken(refreshToken), expiresAt],
  );

  const accessToken = signAccessToken(userRow);
  return {
    user: toUserResponse(userRow),
    tokenType: 'Bearer',
    accessToken,
    refreshToken,
    expiresIn: secondsUntilExpiry(accessToken),
    refreshExpiresAt: expiresAt.toISOString(),
  };
}

/**
 * Memutar refresh token: token lama dicabut, sesi baru diterbitkan.
 *
 * Bila tanda tangan token valid tetapi token tidak ada di database, itu
 * indikasi token dipakai ulang (kemungkinan dicuri), sehingga seluruh sesi
 * pengguna tersebut dicabut.
 */
async function rotateRefreshToken(refreshToken) {
  let payload;
  try {
    payload = verifyRefreshToken(refreshToken);
  } catch (error) {
    throw ApiError.unauthorized('Refresh token tidak valid atau sudah kedaluwarsa');
  }

  const result = await query(
    'SELECT id, user_id, revoked_at, expires_at FROM refresh_tokens WHERE token_hash = $1',
    [hashToken(refreshToken)],
  );

  if (result.rowCount === 0) {
    await query(
      'UPDATE refresh_tokens SET revoked_at = NOW() WHERE user_id = $1 AND revoked_at IS NULL',
      [payload.sub],
    );
    throw ApiError.unauthorized('Refresh token tidak dikenali. Silakan login ulang.');
  }

  const stored = result.rows[0];
  if (stored.revoked_at) {
    throw ApiError.unauthorized('Refresh token sudah dicabut. Silakan login ulang.');
  }
  if (new Date(stored.expires_at).getTime() < Date.now()) {
    throw ApiError.unauthorized('Refresh token sudah kedaluwarsa. Silakan login ulang.');
  }

  // Rotasi: token lama tidak boleh dipakai lagi.
  await query('UPDATE refresh_tokens SET revoked_at = NOW() WHERE id = $1', [stored.id]);

  const userResult = await query('SELECT * FROM users WHERE id = $1 AND is_active = TRUE', [
    stored.user_id,
  ]);
  if (userResult.rowCount === 0) {
    throw ApiError.unauthorized('Akun sudah tidak aktif');
  }

  return createSession(userResult.rows[0]);
}

/** Mencabut satu refresh token (dipakai saat logout). */
async function revokeRefreshToken(refreshToken) {
  await query('UPDATE refresh_tokens SET revoked_at = NOW() WHERE token_hash = $1 AND revoked_at IS NULL', [
    hashToken(refreshToken),
  ]);
}

/** Mencabut seluruh sesi milik satu pengguna. */
async function revokeAllSessions(userId) {
  await query('UPDATE refresh_tokens SET revoked_at = NOW() WHERE user_id = $1 AND revoked_at IS NULL', [
    userId,
  ]);
}

module.exports = { createSession, rotateRefreshToken, revokeRefreshToken, revokeAllSessions };
