'use strict';

const { ApiError } = require('./errors');

/**
 * Validator ringan berbasis skema.
 *
 * Contoh:
 *   const data = validate(req.body, {
 *     name: { type: 'string', required: true, min: 3, max: 100 },
 *     email: { type: 'email', required: true },
 *     rating: { type: 'int', min: 1, max: 5 },
 *   });
 *
 * Nilai yang dikembalikan sudah dikonversi (trim, Number, Date) sehingga
 * route tidak perlu melakukan parsing manual lagi.
 */
function validate(source, schema) {
  const result = {};
  const details = [];
  const body = source && typeof source === 'object' ? source : {};

  for (const [field, rule] of Object.entries(schema)) {
    const raw = body[field];
    const isEmpty = raw === undefined || raw === null || (typeof raw === 'string' && raw.trim() === '');

    if (isEmpty) {
      if (rule.required) {
        details.push({ field, message: `${rule.label || field} wajib diisi` });
      } else if (rule.default !== undefined) {
        result[field] = rule.default;
      }
      continue;
    }

    switch (rule.type) {
      case 'email': {
        const value = String(raw).trim().toLowerCase();
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(value)) {
          details.push({ field, message: 'Format email tidak valid' });
          break;
        }
        result[field] = value;
        break;
      }
      case 'string': {
        const value = String(raw).trim();
        if (rule.min && value.length < rule.min) {
          details.push({ field, message: `${rule.label || field} minimal ${rule.min} karakter` });
          break;
        }
        if (rule.max && value.length > rule.max) {
          details.push({ field, message: `${rule.label || field} maksimal ${rule.max} karakter` });
          break;
        }
        result[field] = value;
        break;
      }
      case 'password': {
        const value = String(raw);
        if (value.length < (rule.min || 8)) {
          details.push({ field, message: `Password minimal ${rule.min || 8} karakter` });
          break;
        }
        if (!/[A-Za-z]/.test(value) || !/[0-9]/.test(value)) {
          details.push({ field, message: 'Password harus memuat huruf dan angka' });
          break;
        }
        result[field] = value;
        break;
      }
      case 'int': {
        const value = Number(raw);
        if (!Number.isInteger(value)) {
          details.push({ field, message: `${rule.label || field} harus bilangan bulat` });
          break;
        }
        if (rule.min !== undefined && value < rule.min) {
          details.push({ field, message: `${rule.label || field} minimal ${rule.min}` });
          break;
        }
        if (rule.max !== undefined && value > rule.max) {
          details.push({ field, message: `${rule.label || field} maksimal ${rule.max}` });
          break;
        }
        result[field] = value;
        break;
      }
      case 'float': {
        const value = Number(raw);
        if (!Number.isFinite(value)) {
          details.push({ field, message: `${rule.label || field} harus berupa angka` });
          break;
        }
        if (rule.min !== undefined && value < rule.min) {
          details.push({ field, message: `${rule.label || field} minimal ${rule.min}` });
          break;
        }
        if (rule.max !== undefined && value > rule.max) {
          details.push({ field, message: `${rule.label || field} maksimal ${rule.max}` });
          break;
        }
        result[field] = value;
        break;
      }
      case 'enum': {
        const value = String(raw).trim().toUpperCase();
        if (!rule.values.includes(value)) {
          details.push({ field, message: `${rule.label || field} harus salah satu dari: ${rule.values.join(', ')}` });
          break;
        }
        result[field] = value;
        break;
      }
      case 'datetime': {
        const value = new Date(raw);
        if (Number.isNaN(value.getTime())) {
          details.push({ field, message: `${rule.label || field} bukan tanggal yang valid` });
          break;
        }
        result[field] = value;
        break;
      }
      case 'time': {
        const value = String(raw).trim();
        if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(value)) {
          details.push({ field, message: `${rule.label || field} harus berformat HH:mm` });
          break;
        }
        result[field] = value;
        break;
      }
      case 'array': {
        if (!Array.isArray(raw)) {
          details.push({ field, message: `${rule.label || field} harus berupa array` });
          break;
        }
        result[field] = raw;
        break;
      }
      case 'boolean': {
        result[field] = raw === true || raw === 'true' || raw === 1 || raw === '1';
        break;
      }
      default:
        result[field] = raw;
    }
  }

  if (details.length > 0) {
    throw ApiError.badRequest('Data yang dikirim belum lengkap atau tidak valid', details);
  }
  return result;
}

/** Membaca query integer dengan batas aman. */
function intQuery(value, fallback, min, max) {
  const parsed = Number.parseInt(value, 10);
  if (Number.isNaN(parsed)) return fallback;
  return Math.min(Math.max(parsed, min), max);
}

/** Membaca query string, mengembalikan null bila kosong. */
function stringQuery(value) {
  if (value === undefined || value === null) return null;
  const trimmed = String(value).trim();
  return trimmed === '' ? null : trimmed;
}

/** Mengubah '?mine=true' atau '?mine=1' menjadi boolean. */
function boolQuery(value) {
  return value === true || value === 'true' || value === '1';
}

module.exports = { validate, intQuery, stringQuery, boolQuery };
