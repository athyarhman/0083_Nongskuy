'use strict';

const { toFacilityList } = require('./cafe.model');

/**
 * Rencana nongkrong (hangout plan).
 *
 * Selain kolom milik tabel hangout_plans, query daftar/detail menyertakan
 * hasil join ke cafes, users (host), dan hitungan peserta sehingga response
 * sudah siap dipakai UI tanpa request tambahan.
 */
function toPlanResponse(row) {
  if (!row) return null;
  return {
    id: Number(row.id),
    title: row.title,
    description: row.description || null,
    scheduledAt: row.scheduled_at,
    maxParticipants: Number(row.max_participants),
    approvedCount: Number(row.approved_count || 0),
    status: row.status,
    genderPreference: row.gender_preference || 'ANY',
    hostId: Number(row.host_id),
    hostName: row.host_name || null,
    hostAvatarUrl: row.host_avatar_url || null,
    hostRating: row.host_rating !== undefined && row.host_rating !== null ? Number(row.host_rating) : null,
    cafeId: Number(row.cafe_id),
    cafeName: row.cafe_name || null,
    cafeAddress: row.cafe_address || null,
    cafePhotoUrl: row.cafe_photo_url || null,
    cafeLatitude: row.cafe_latitude !== undefined && row.cafe_latitude !== null ? Number(row.cafe_latitude) : null,
    cafeLongitude: row.cafe_longitude !== undefined && row.cafe_longitude !== null ? Number(row.cafe_longitude) : null,
    cafeFacilities: row.cafe_facilities ? toFacilityList(row.cafe_facilities) : [],
    distanceKm: row.distance_km !== undefined && row.distance_km !== null ? Number(row.distance_km) : null,
    isHost: row.is_host === true || row.is_host === 't',
    myParticipantStatus: row.my_participant_status || null,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

module.exports = { toPlanResponse };
