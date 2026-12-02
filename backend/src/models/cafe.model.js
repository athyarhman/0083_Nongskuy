'use strict';

/** Memotong nilai TIME PostgreSQL ('08:00:00') menjadi 'HH:mm'. */
function toHourMinute(value) {
  if (!value) return null;
  return String(value).slice(0, 5);
}

/** Kolom `facilities` disimpan sebagai teks dipisah koma di database. */
function toFacilityList(value) {
  if (!value) return [];
  return String(value)
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean);
}

function toCafeResponse(row) {
  if (!row) return null;
  return {
    id: Number(row.id),
    name: row.name,
    address: row.address,
    district: row.district || null,
    latitude: Number(row.latitude),
    longitude: Number(row.longitude),
    priceRange: row.price_range,
    openTime: toHourMinute(row.open_time),
    closeTime: toHourMinute(row.close_time),
    facilities: toFacilityList(row.facilities),
    description: row.description || null,
    photoUrl: row.photo_url || null,
    ratingAvg: Number(row.rating_avg || 0),
    ratingCount: Number(row.rating_count || 0),
    distanceKm: row.distance_km !== undefined && row.distance_km !== null ? Number(row.distance_km) : null,
    createdBy: row.created_by ? Number(row.created_by) : null,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

module.exports = { toCafeResponse, toFacilityList };
