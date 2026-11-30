'use strict';

require('dotenv').config();

/**
 * Nilai konfigurasi server.
 *
 * File ini adalah satu-satunya tempat yang membaca process.env, sehingga
 * bagian lain aplikasi cukup memakai objek `config` dan tidak bergantung
 * langsung pada variabel lingkungan.
 */
const config = {
  port: Number(process.env.PORT || 3000),
  nodeEnv: process.env.NODE_ENV || 'development',

  db: {
    host: process.env.DB_HOST || '127.0.0.1',
    port: Number(process.env.DB_PORT || 5432),
    user: process.env.DB_USER || 'postgres',
    password: process.env.DB_PASSWORD || 'postgres',
    database: process.env.DB_NAME || 'nongskuy',
  },

  jwt: {
    accessSecret: process.env.JWT_ACCESS_SECRET || 'nongskuy-development-access-secret',
    refreshSecret: process.env.JWT_REFRESH_SECRET || 'nongskuy-development-refresh-secret',
    accessExpiresIn: process.env.JWT_ACCESS_EXPIRES || '15m',
    refreshExpiresDays: Number(process.env.JWT_REFRESH_DAYS || 7),
  },

  upload: {
    dir: process.env.UPLOAD_DIR || 'uploads',
    maxSizeBytes: 5 * 1024 * 1024,
    allowedMimeTypes: ['image/jpeg', 'image/png', 'image/webp'],
  },

  publicBaseUrl: process.env.PUBLIC_BASE_URL || 'http://10.0.2.2:3000',
};

module.exports = config;
