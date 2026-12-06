'use strict';

const { ApiError } = require('../utils/errors');

/**
 * Membatasi endpoint berdasarkan peran pengguna.
 * Contoh: router.post('/', authenticate, requireRole('ADMIN'), handler)
 */
function requireRole(...allowedRoles) {
  return function roleGuard(req, res, next) {
    if (!req.user) {
      return next(ApiError.unauthorized());
    }
    if (!allowedRoles.includes(req.user.role)) {
      return next(
        ApiError.forbidden(
          `Akses ditolak. Fitur ini hanya untuk peran: ${allowedRoles.join(', ')}`,
        ),
      );
    }
    return next();
  };
}

module.exports = { requireRole };
