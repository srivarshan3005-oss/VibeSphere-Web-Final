-- Constraint tests for 006. Results are recorded outside the probe's rollback. Exit code 0 = all pass.
BEGIN;
CREATE TEMP TABLE _t(name text, passed boolean);
CREATE OR REPLACE FUNCTION pg_temp.expect_fail(name text, sql text) RETURNS void LANGUAGE plpgsql AS $$
DECLARE ok boolean := false;
BEGIN
  BEGIN EXECUTE sql; RAISE EXCEPTION 'probe_accepted' USING ERRCODE = 'P0001';
  EXCEPTION WHEN check_violation OR not_null_violation OR foreign_key_violation OR unique_violation THEN ok := true;
            WHEN OTHERS THEN ok := false; END;
  INSERT INTO _t VALUES (name, ok);
END $$;
CREATE OR REPLACE FUNCTION pg_temp.expect_ok(name text, sql text) RETURNS void LANGUAGE plpgsql AS $$
DECLARE ok boolean := false; msg text := '';
BEGIN
  BEGIN EXECUTE sql; RAISE EXCEPTION 'probe_accepted' USING ERRCODE = 'P0001';
  EXCEPTION WHEN SQLSTATE 'P0001' THEN ok := (SQLERRM = 'probe_accepted'); WHEN OTHERS THEN ok := false; msg := ' (' || SQLERRM || ')'; END;
  INSERT INTO _t VALUES (name || msg, ok);
END $$;

INSERT INTO users (id, username, email, password_hash, display_name, created_at) OVERRIDING SYSTEM VALUE VALUES (9101, 'nt_a', 'nt_a@example.test', 'not-a-real-hash', 'NT A', now());
INSERT INTO users (id, username, email, password_hash, display_name, created_at) OVERRIDING SYSTEM VALUE VALUES (9102, 'nt_b', 'nt_b@example.test', 'not-a-real-hash', 'NT B', now());

SELECT pg_temp.expect_ok('valid notification',      $$INSERT INTO notifications (user_id,actor_id,type,scope_type,scope_id,created_at) VALUES (9101,9102,'ME_JOINED','ME_MISSION',5,now())$$);
SELECT pg_temp.expect_ok('system notification without actor', $$INSERT INTO notifications (user_id,type,scope_type,scope_id,created_at) VALUES (9101,'ME_CONTENT_REMOVED','ME_MISSION',5,now())$$);
SELECT pg_temp.expect_ok('with target',             $$INSERT INTO notifications (user_id,actor_id,type,scope_type,scope_id,target_type,target_id,created_at) VALUES (9101,9102,'ME_UPDATE_REPLY','ME_MISSION',5,'ME_UPDATE',8,now())$$);
SELECT pg_temp.expect_fail('self notification',     $$INSERT INTO notifications (user_id,actor_id,type,scope_type,scope_id,created_at) VALUES (9101,9101,'ME_JOINED','ME_MISSION',5,now())$$);
SELECT pg_temp.expect_fail('unknown type',          $$INSERT INTO notifications (user_id,actor_id,type,scope_type,scope_id,created_at) VALUES (9101,9102,'SOMETHING','ME_MISSION',5,now())$$);
SELECT pg_temp.expect_fail('unknown scope',         $$INSERT INTO notifications (user_id,actor_id,type,scope_type,scope_id,created_at) VALUES (9101,9102,'ME_JOINED','PRIVATE_THING',5,now())$$);
SELECT pg_temp.expect_fail('target type without id',$$INSERT INTO notifications (user_id,actor_id,type,scope_type,scope_id,target_type,created_at) VALUES (9101,9102,'ME_JOINED','ME_MISSION',5,'ME_UPDATE',now())$$);
SELECT pg_temp.expect_fail('target id without type',$$INSERT INTO notifications (user_id,actor_id,type,scope_type,scope_id,target_id,created_at) VALUES (9101,9102,'ME_JOINED','ME_MISSION',5,8,now())$$);
SELECT pg_temp.expect_fail('missing recipient',     $$INSERT INTO notifications (user_id,type,scope_type,scope_id,created_at) VALUES (999999,'ME_JOINED','ME_MISSION',5,now())$$);

INSERT INTO notifications (user_id,actor_id,type,scope_type,scope_id,created_at) VALUES (9101,9102,'ME_JOINED','ME_MISSION',5,now());
DELETE FROM users WHERE id = 9102;
INSERT INTO _t VALUES ('deleting the actor keeps the notification with actor NULL', EXISTS (SELECT 1 FROM notifications WHERE user_id = 9101 AND actor_id IS NULL));
DELETE FROM users WHERE id = 9101;
INSERT INTO _t VALUES ('deleting the recipient removes their notifications', NOT EXISTS (SELECT 1 FROM notifications WHERE user_id = 9101));

SELECT name, CASE WHEN passed THEN 'PASS' ELSE 'FAIL' END AS result FROM _t ORDER BY passed, name;
DO $$ BEGIN IF EXISTS (SELECT 1 FROM _t WHERE NOT passed) THEN RAISE EXCEPTION 'constraint tests failed: %', (SELECT string_agg(name, '; ') FROM _t WHERE NOT passed); END IF; END $$;
SELECT count(*) AS total, count(*) FILTER (WHERE passed) AS passed FROM _t;
ROLLBACK;
