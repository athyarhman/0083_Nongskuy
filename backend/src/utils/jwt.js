'use strict';

const jwt = require('jsonwebtoken');
const config = require('../config');

/**
 * Access token: JWT berumur pendek yang dikirim di header Authorization.
 * Payload sengaja ringkas (id, role, nama) supaya tidak perlu query DB
 * pada setiap request.
 */
function signAccessToken(user) {
  return jwt.sign(
    { sub: String(user.id), role: user.role, name: user.name },
    config.jwt.accessSecret,
    { expiresIn: config.jwt.accessExpiresIn, issuer: 'nongskuy-api' },
  );
}

/**
 * Refresh token: juga JWT, tetapi ditandatangani dengan secret berbeda,
 * berumur panjang, dan selalu dicatat (hash-nya) di tabel refresh_tokens
 * sehingga bisa dicabut saat logout atau saat token diputar.
 */
function signRefreshToken(user, tokenId) {
  return jwt.sign(
    { sub: String(user.id), jti: tokenId, type: 'refresh' },
    config.jwt.refreshSecret,
    { expiresIn: `${config.jwt.refreshExpiresDays}d`, issuer: 'nongskuy-api' },
  );
}

function verifyAccessToken(token) {
  return jwt.verify(token, config.jwt.accessSecret, { issuer: 'nongskuy-api' });
}

function verifyRefreshToken(token) {
  return jwt.verify(token, config.jwt.refreshSecret, { issuer: 'nongskuy-api' });
}

/**
 * Sisa umur access token dalam detik. Dipakai agar klien bisa menjadwalkan
 * refresh sebelum token kedaluwarsa.
 */
function secondsUntilExpiry(token) {
  const decoded = jwt.decode(token);
  if (!decoded || !decoded.exp) return 0;
  return Math.max(0, decoded.exp - Math.floor(Date.now() / 1000));
}

module.exports = {
  signAccessToken,
  signRefreshToken,
  verifyAccessToken,
  verifyRefreshToken,
  secondsUntilExpiry,
};
