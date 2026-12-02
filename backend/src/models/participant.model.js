'use strict';

function toParticipantResponse(row) {
  if (!row) return null;
  return {
    id: Number(row.id),
    planId: Number(row.plan_id),
    planTitle: row.plan_title || null,
    planScheduledAt: row.plan_scheduled_at || null,
    cafeName: row.cafe_name || null,
    userId: Number(row.user_id),
    userName: row.user_name || null,
    userEmail: row.user_email || null,
    userAvatarUrl: row.user_avatar_url || null,
    userBio: row.user_bio || null,
    status: row.status,
    note: row.note || null,
    joinedAt: row.joined_at,
  };
}

module.exports = { toParticipantResponse };
