'use strict';

/**
 * Format respons API yang seragam.
 *
 * Semua endpoint sukses mengembalikan bentuk:
 *   { success: true, message, data, meta? }
 * sehingga sisi Android cukup memiliki satu kelas pembungkus generik.
 */

function ok(res, data = null, message = 'OK', meta = undefined) {
  const body = { success: true, message, data };
  if (meta) body.meta = meta;
  return res.status(200).json(body);
}

function created(res, data = null, message = 'Data berhasil dibuat') {
  return res.status(201).json({ success: true, message, data });
}

function noContent(res, message = 'Data berhasil dihapus') {
  return res.status(200).json({ success: true, message, data: null });
}

/**
 * Membuat objek meta untuk endpoint yang memakai paginasi.
 */
function paginationMeta({ page, limit, total }) {
  const totalPages = limit > 0 ? Math.ceil(total / limit) : 0;
  return {
    page,
    limit,
    total,
    totalPages,
    hasNext: page < totalPages,
    hasPrev: page > 1,
  };
}

module.exports = { ok, created, noContent, paginationMeta };
