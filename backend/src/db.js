'use strict';

const { Pool, types } = require('pg');
const config = require('./config');

/**
 * PostgreSQL mengembalikan BIGINT (OID 20) sebagai string agar tidak kehilangan
 * presisi. Untuk aplikasi ini semua id dan COUNT(*) berada jauh di bawah
 * Number.MAX_SAFE_INTEGER, sehingga dibuat menjadi number.
 *
 * Tanpa pengaturan ini, perbandingan seperti `plan.host_id === req.user.id`
 * akan selalu salah (string vs number) dan pemeriksaan hak akses gagal.
 */
types.setTypeParser(types.builtins.INT8, (value) => (value === null ? null : Number(value)));

/**
 * Pool koneksi PostgreSQL.
 *
 * Semua query di aplikasi memakai pool ini agar koneksi dapat dipakai ulang
 * dan jumlah koneksi tetap terkendali.
 */
const pool = new Pool({
  host: config.db.host,
  port: config.db.port,
  user: config.db.user,
  password: config.db.password,
  database: config.db.database,
  max: 10,
  idleTimeoutMillis: 30_000,
  connectionTimeoutMillis: 10_000,
});

pool.on('error', (error) => {
  console.error('[db] koneksi idle bermasalah:', error.message);
});

/** Menjalankan satu query dan mengembalikan seluruh result pg. */
async function query(text, params) {
  const startedAt = Date.now();
  const result = await pool.query(text, params);
  const duration = Date.now() - startedAt;
  if (config.nodeEnv === 'development' && duration > 200) {
    console.warn(`[db] query lambat ${duration}ms: ${text.slice(0, 90)}`);
  }
  return result;
}

/**
 * Menjalankan beberapa query di dalam satu transaksi.
 * Callback menerima satu client yang wajib dipakai untuk semua query.
 */
async function withTransaction(callback) {
  const client = await pool.connect();
  try {
    await client.query('BEGIN');
    const result = await callback(client);
    await client.query('COMMIT');
    return result;
  } catch (error) {
    await client.query('ROLLBACK');
    throw error;
  } finally {
    client.release();
  }
}

/** Menutup pool saat server berhenti. */
async function closePool() {
  await pool.end();
}

module.exports = { pool, query, withTransaction, closePool };
