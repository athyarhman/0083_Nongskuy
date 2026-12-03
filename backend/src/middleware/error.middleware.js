'use strict';

const { ApiError } = require('../utils/errors');
const config = require('../config');

/** Handler untuk endpoint yang tidak dikenal. */
function notFoundHandler(req, res, next) {
  next(ApiError.notFound(`Endpoint ${req.method} ${req.originalUrl} tidak ditemukan`));
}

/**
 * Error handler pusat.
 *
 * Semua error diterjemahkan menjadi bentuk { success:false, message } agar
 * sisi klien memiliki satu jalur penanganan error.
 */
// eslint-disable-next-line no-unused-vars
function errorHandler(error, req, res, next) {
  let statusCode = error.statusCode || 500;
  let message = error.message || 'Terjadi kesalahan pada server';
  let details = error.details;

  // Pelanggaran constraint unik PostgreSQL.
  if (error.code === '23505') {
    statusCode = 409;
    message = 'Data sudah ada. Gunakan nilai lain.';
    details = [{ field: error.constraint, message: error.detail }];
  }

  // Pelanggaran foreign key.
  if (error.code === '23503') {
    statusCode = 409;
    message = 'Data masih terhubung dengan data lain sehingga tidak bisa diproses.';
  }

  if (error.code === '22P02') {
    statusCode = 400;
    message = 'Format identifier tidak valid.';
  }

  if (error.name === 'MulterError') {
    statusCode = 400;
    message =
      error.code === 'LIMIT_FILE_SIZE'
        ? 'Ukuran file melebihi batas 5 MB'
        : `Upload gagal: ${error.message}`;
  }

  if (error.type === 'entity.parse.failed') {
    statusCode = 400;
    message = 'Body request bukan JSON yang valid';
  }

  if (statusCode >= 500) {
    console.error('[error]', error);
  }

  res.status(statusCode).json({
    success: false,
    message,
    ...(details ? { errors: details } : {}),
    ...(config.nodeEnv === 'development' && statusCode >= 500 ? { stack: error.stack } : {}),
  });
}

module.exports = { notFoundHandler, errorHandler };
