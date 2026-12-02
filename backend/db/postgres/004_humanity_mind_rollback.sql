-- Rollback for 004. DESTROYS all Humanity Mind data. Back up first. Reports rows with target_type HM_* are left in place.
BEGIN;
DROP TABLE IF EXISTS hm_sources, hm_votes, hm_comments, hm_entries, hm_space_members, hm_spaces CASCADE;
COMMIT;
