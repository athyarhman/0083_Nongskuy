'use strict';

/**
 * Skrip pembuatan database.
 *
 * 1. Terhubung ke database bawaan `postgres`.
 * 2. Membuat database aplikasi bila belum ada.
 * 3. Menjalankan sql/schema.sql.
 *
 * Jalankan dengan: npm run db:setup
 */

const fs = require('fs');
const path = require('path');
const { Client } = require('pg');
const config = require('../src/config');

async function ensureDatabaseExists() {
  const adminClient = new Client({
    host: config.db.host,
    port: config.db.port,
    user: config.db.user,
    password: config.db.password,
    database: 'postgres',
  });

  await adminClient.connect();
  const check = await adminClient.query('SELECT 1 FROM pg_database WHERE datname = $1', [
    config.db.database,
  ]);

  if (check.rowCount === 0) {
    await adminClient.query(`CREATE DATABASE "${config.db.database}"`);
    console.log(`[setup] database "${config.db.database}" dibuat`);
  } else {
    console.log(`[setup] database "${config.db.database}" sudah ada`);
  }

  await adminClient.end();
}

async function runSchema() {
  const schemaPath = path.join(__dirname, '..', 'sql', 'schema.sql');
  const sql = fs.readFileSync(schemaPath, 'utf8');

  const client = new Client({
    host: config.db.host,
    port: config.db.port,
    user: config.db.user,
    password: config.db.password,
    database: config.db.database,
  });

  await client.connect();
  await client.query(sql);
  await client.end();
  console.log('[setup] skema tabel berhasil dijalankan');
}

(async () => {
  try {
    await ensureDatabaseExists();
    await runSchema();
    console.log('[setup] selesai. Lanjutkan dengan: npm run db:seed');
    process.exit(0);
  } catch (error) {
    console.error('[setup] gagal:', error.message);
    process.exit(1);
  }
})();
