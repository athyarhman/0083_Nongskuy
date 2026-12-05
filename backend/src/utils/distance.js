'use strict';

const EARTH_RADIUS_KM = 6371;

function toRadians(degree) {
  return (degree * Math.PI) / 180;
}

/**
 * Jarak dua titik di permukaan bumi (rumus Haversine) dalam kilometer.
 * Dipakai untuk mengurutkan kafe terdekat dari posisi pengguna.
 */
function haversineKm(lat1, lng1, lat2, lng2) {
  const dLat = toRadians(lat2 - lat1);
  const dLng = toRadians(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRadians(lat1)) * Math.cos(toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return EARTH_RADIUS_KM * c;
}

/** Membulatkan jarak agar enak ditampilkan (2 desimal). */
function roundDistance(km) {
  return Math.round(km * 100) / 100;
}

module.exports = { haversineKm, roundDistance };
