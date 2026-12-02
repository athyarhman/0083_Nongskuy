'use strict';

function toReviewResponse(row) {
  if (!row) return null;
  return {
    id: Number(row.id),
    cafeId: Number(row.cafe_id),
    cafeName: row.cafe_name || null,
    planId: row.plan_id ? Number(row.plan_id) : null,
    userId: Number(row.user_id),
    userName: row.user_name || null,
    userAvatarUrl: row.user_avatar_url || null,
    rating: Number(row.rating),
    comment: row.comment || null,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

module.exports = { toReviewResponse };
