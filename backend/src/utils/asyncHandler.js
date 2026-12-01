'use strict';

/**
 * Pembungkus handler async agar error yang dilempar otomatis diteruskan
 * ke middleware error handler Express.
 */
function asyncHandler(handler) {
  return function wrapped(req, res, next) {
    Promise.resolve(handler(req, res, next)).catch(next);
  };
}

module.exports = { asyncHandler };
