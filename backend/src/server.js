'use strict';

const path = require('path');
const express = require('express');
const cors = require('cors');

const config = require('./config');
const { query, closePool } = require('./db');
const { uploadDir } = require('./middleware/upload.middleware');
const { notFoundHandler, errorHandler } = require('./middleware/error.middleware');
const { ok } = require('./utils/response');

const authRoutes = require('./routes/auth.routes');
const userRoutes = require('./routes/user.routes');
const cafeRoutes = require('./routes/cafe.routes');
const planRoutes = require('./routes/plan.routes');
const reviewRoutes = require('./routes/review.routes');
const statsRoutes = require('./routes/stats.routes');

const app = express();

app.use(cors());
app.use(express.json({ limit: '2mb' }));
app.use(express.urlencoded({ extended: true }));

// Logger request ringkas (tanpa dependensi tambahan).
app.use((req, res, next) => {
  const startedAt = Date.now();
  res.on('finish', () => {
    const duration = Date.now() - startedAt;
    console.log(`${req.method} ${req.originalUrl} -> ${res.statusCode} (${duration}ms)`);
  });
  next();
});

// File hasil upload dapat diakses langsung lewat URL.
app.use('/uploads', express.static(uploadDir));

// Endpoint pemeriksaan kesehatan sekaligus bukti koneksi database.
app.get('/api/health', async (req, res, next) => {
  try {
    const result = await query('SELECT NOW() AS now');
    return ok(res, { status: 'up', database: 'connected', time: result.rows[0].now }, 'Server sehat');
  } catch (error) {
    next(error);
  }
});

app.use('/api/auth', authRoutes);
app.use('/api/users', userRoutes);
app.use('/api/cafes', cafeRoutes);
app.use('/api/plans', planRoutes);
app.use('/api/reviews', reviewRoutes);
app.use('/api/stats', statsRoutes);

app.use(notFoundHandler);
app.use(errorHandler);

const server = app.listen(config.port, '0.0.0.0', () => {
  console.log('====================================================');
  console.log('  Nongskuy REST API');
  console.log(`  Mode      : ${config.nodeEnv}`);
  console.log(`  Port      : ${config.port}`);
  console.log(`  Database  : ${config.db.database} @ ${config.db.host}:${config.db.port}`);
  console.log(`  Lokal     : http://localhost:${config.port}/api`);
  console.log(`  Emulator  : http://10.0.2.2:${config.port}/api`);
  console.log('====================================================');
});

/** Menutup server dan pool dengan rapi saat proses dihentikan. */
async function shutdown(signal) {
  console.log(`\n[server] menerima ${signal}, menutup...`);
  server.close(async () => {
    await closePool();
    process.exit(0);
  });
  setTimeout(() => process.exit(1), 5000);
}

process.on('SIGINT', () => shutdown('SIGINT'));
process.on('SIGTERM', () => shutdown('SIGTERM'));

module.exports = app;
