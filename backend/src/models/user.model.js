'use strict';

/**
 * Pemetaan baris tabel `users` menjadi bentuk JSON yang dipakai API.
 * Kolom sensitif seperti password_hash tidak pernah keluar dari lapisan ini.
 */
function toUserResponse(row) {
  if (!row) return null;
  return {
    id: Number(row.id),
    name: row.name,
    email: row.email,
    phone: row.phone || null,
    bio: row.bio || null,
    avatarUrl: row.avatar_url || null,
    role: row.role,
    createdAt: row.created_at,
  };
}

module.exports = { toUserResponse };
