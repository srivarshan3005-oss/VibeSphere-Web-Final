-- Rollback for 006. Deletes all notifications.
BEGIN;
DROP TABLE IF EXISTS notifications;
COMMIT;
