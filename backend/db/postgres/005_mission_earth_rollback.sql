-- Rollback for 005 (Mission Earth). DESTROYS all Mission Earth data. Reverse dependency order.
BEGIN;
DROP TABLE IF EXISTS me_impact_reviews;
DROP TABLE IF EXISTS me_impact_evidence;
DROP TABLE IF EXISTS me_impacts;
DROP TABLE IF EXISTS me_evidence;
DROP TABLE IF EXISTS me_updates;
DROP TABLE IF EXISTS me_milestones;
DROP TABLE IF EXISTS me_members;
DROP TABLE IF EXISTS me_missions;
COMMIT;
