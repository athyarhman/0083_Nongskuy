'use strict';

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const multer = require('multer');
const config = require('../config');
const { ApiError } = require('../utils/errors');

const uploadDir = path.isAbsolute(config.upload.dir)
  ? config.upload.dir
  : path.join(__dirname, '..', '..', config.upload.dir);

fs.mkdirSync(uploadDir, { recursive: true });

const storage = multer.diskStorage({
  destination: (req, file, cb) => cb(null, uploadDir),
  filename: (req, file, cb) => {
    const extension = path.extname(file.originalname || '').toLowerCase() || '.jpg';
    const randomName = `${Date.now()}-${crypto.randomBytes(6).toString('hex')}${extension}`;
    cb(null, randomName);
  },
});

function fileFilter(req, file, cb) {
  if (!config.upload.allowedMimeTypes.includes(file.mimetype)) {
    return cb(ApiError.badRequest('Format file harus JPG, PNG, atau WEBP'));
  }
  return cb(null, true);
}

const upload = multer({
  storage,
  fileFilter,
  limits: { fileSize: config.upload.maxSizeBytes },
});

/** Mengubah nama file tersimpan menjadi URL absolut yang bisa dibuka Android. */
function toPublicUrl(req, filename) {
  const baseUrl = config.publicBaseUrl || `${req.protocol}://${req.get('host')}`;
  return `${baseUrl}/uploads/${filename}`;
}

module.exports = { upload, uploadDir, toPublicUrl };
