-- V62: close the unused invite and password-reset links of users who are already deleted.
--
-- Deleting a user closes them since InviteTokenService.closeOpen /
-- PasswordResetTokenService.closeOpen; links of users deleted before that stayed usable
-- until they expired. Same marks as those methods: an invite gets used_at, a reset token
-- gets mark = 0 (its used_at means "this account really set a password with it").

UPDATE core_user_invite i
   SET used_at = CURRENT_TIMESTAMP, update_time = CURRENT_TIMESTAMP
 WHERE i.mark = 1
   AND i.used_at IS NULL
   AND NOT EXISTS (SELECT 1 FROM core_auth_user u WHERE u.id = i.user_id AND u.mark = 1);

UPDATE core_password_reset_token p
   SET mark = 0, update_time = CURRENT_TIMESTAMP
 WHERE p.mark = 1
   AND p.used_at IS NULL
   AND NOT EXISTS (SELECT 1 FROM core_auth_user u WHERE u.id = p.user_id AND u.mark = 1);
