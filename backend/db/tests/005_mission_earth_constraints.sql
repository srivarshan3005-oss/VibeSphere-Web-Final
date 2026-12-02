-- Constraint tests for 005. Each block must be rejected (expect_fail) or accepted (expect_ok). Runs in a rolled-back transaction.
-- Usage: psql -v ON_ERROR_STOP=1 -q -f backend/db/tests/005_mission_earth_constraints.sql   (exit 0 = all pass)
BEGIN;
CREATE TEMP TABLE _t(name text, passed boolean);
-- The result is decided inside the sub-transaction but RECORDED after it ends, so the rollback of the probe
-- statement can never erase a result (an earlier draft lost failures this way).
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

INSERT INTO users (id, username, email, password_hash, display_name, created_at) OVERRIDING SYSTEM VALUE
  VALUES (9001, 'me_t_a', 'me_t_a@example.test', 'not-a-real-hash', 'ME Test A', now());
INSERT INTO users (id, username, email, password_hash, display_name, created_at) OVERRIDING SYSTEM VALUE
  VALUES (9002, 'me_t_b', 'me_t_b@example.test', 'not-a-real-hash', 'ME Test B', now());
INSERT INTO me_missions (id, owner_id, title, created_at, updated_at) OVERRIDING SYSTEM VALUE VALUES (9100, 9001, 'Test mission', now(), now());

SELECT pg_temp.expect_ok('mission valid',            $$INSERT INTO me_missions (owner_id,title,created_at,updated_at) VALUES (9001,'ok',now(),now())$$);
SELECT pg_temp.expect_fail('mission blank title',    $$INSERT INTO me_missions (owner_id,title,created_at,updated_at) VALUES (9001,'   ',now(),now())$$);
SELECT pg_temp.expect_fail('mission bad status',     $$INSERT INTO me_missions (owner_id,title,status,created_at,updated_at) VALUES (9001,'x','DONE',now(),now())$$);
SELECT pg_temp.expect_fail('mission bad visibility', $$INSERT INTO me_missions (owner_id,title,visibility,created_at,updated_at) VALUES (9001,'x','WORLD',now(),now())$$);
SELECT pg_temp.expect_fail('member bad role',        $$INSERT INTO me_members VALUES (9100,9002,'ADMIN',now())$$);
SELECT pg_temp.expect_fail('member duplicate',       $$INSERT INTO me_members VALUES (9100,9002,'MEMBER',now()),(9100,9002,'REVIEWER',now())$$);
SELECT pg_temp.expect_fail('milestone DONE needs completed_at', $$INSERT INTO me_milestones (mission_id,created_by,title,status,created_at) VALUES (9100,9001,'m','DONE',now())$$);
SELECT pg_temp.expect_fail('milestone PENDING with completed_at', $$INSERT INTO me_milestones (mission_id,created_by,title,completed_at,created_at) VALUES (9100,9001,'m',now(),now())$$);
SELECT pg_temp.expect_fail('update blank body',      $$INSERT INTO me_updates (mission_id,author_id,body,created_at) VALUES (9100,9001,' ',now())$$);
SELECT pg_temp.expect_fail('evidence http link',     $$INSERT INTO me_evidence (mission_id,submitted_by,label,url,created_at) VALUES (9100,9001,'e','http://example.test',now())$$);
SELECT pg_temp.expect_fail('evidence javascript url',$$INSERT INTO me_evidence (mission_id,submitted_by,label,url,created_at) VALUES (9100,9001,'e','javascript:alert(1)',now())$$);
SELECT pg_temp.expect_fail('evidence path traversal',$$INSERT INTO me_evidence (mission_id,submitted_by,label,url,created_at) VALUES (9100,9001,'e','/uploads/../etc/passwd',now())$$);
SELECT pg_temp.expect_fail('evidence empty',         $$INSERT INTO me_evidence (mission_id,submitted_by,label,created_at) VALUES (9100,9001,'e',now())$$);
SELECT pg_temp.expect_ok('evidence https',           $$INSERT INTO me_evidence (mission_id,submitted_by,label,url,created_at) VALUES (9100,9001,'e','https://example.test/r',now())$$);
SELECT pg_temp.expect_ok('evidence note only',       $$INSERT INTO me_evidence (mission_id,submitted_by,label,note,created_at) VALUES (9100,9001,'e','field notes',now())$$);
SELECT pg_temp.expect_ok('impact REPORTED',          $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,explanation,created_at,updated_at) VALUES (9100,9001,'trees',120,'count','Counted by volunteers',now(),now())$$);
SELECT pg_temp.expect_fail('impact negative value',  $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,explanation,created_at,updated_at) VALUES (9100,9001,'trees',-1,'count','x',now(),now())$$);
SELECT pg_temp.expect_fail('impact bad status',      $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,status,explanation,created_at,updated_at) VALUES (9100,9001,'t',1,'c','CONFIRMED','x',now(),now())$$);
SELECT pg_temp.expect_fail('impact ESTIMATED needs method', $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,status,explanation,created_at,updated_at) VALUES (9100,9001,'t',1,'c','ESTIMATED','x',now(),now())$$);
SELECT pg_temp.expect_ok('impact ESTIMATED with method',    $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,status,method,explanation,created_at,updated_at) VALUES (9100,9001,'t',1,'c','ESTIMATED','Model X, assumptions listed','x',now(),now())$$);
SELECT pg_temp.expect_fail('impact VERIFIED without verifier', $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,status,method,explanation,created_at,updated_at) VALUES (9100,9001,'t',1,'c','VERIFIED','m','x',now(),now())$$);
SELECT pg_temp.expect_fail('impact VERIFIED by reporter',      $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,status,method,explanation,verified_by,verified_at,created_at,updated_at) VALUES (9100,9001,'t',1,'c','VERIFIED','m','x',9001,now(),now(),now())$$);
SELECT pg_temp.expect_fail('impact VERIFIED without method',   $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,status,explanation,verified_by,verified_at,created_at,updated_at) VALUES (9100,9001,'t',1,'c','VERIFIED','x',9002,now(),now(),now())$$);
SELECT pg_temp.expect_ok('impact VERIFIED by other user',      $$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,status,method,explanation,verified_by,verified_at,created_at,updated_at) VALUES (9100,9001,'t',1,'c','VERIFIED','Site visit 2026-05-01','x',9002,now(),now(),now())$$);
SELECT pg_temp.expect_fail('REPORTED cannot carry verified_at',$$INSERT INTO me_impacts (mission_id,reported_by,category,value,unit,explanation,verified_at,created_at,updated_at) VALUES (9100,9001,'t',1,'c','x',now(),now(),now())$$);
SELECT pg_temp.expect_fail('review bad decision',    $$INSERT INTO me_impact_reviews (impact_id,reviewer_id,decision,note,created_at) SELECT 1,9002,'APPROVED','n',now()$$);

-- cascade: deleting a mission removes its children
INSERT INTO me_updates (mission_id,author_id,body,created_at) VALUES (9100,9001,'hello',now());
DELETE FROM me_missions WHERE id = 9100;
INSERT INTO _t VALUES ('cascade removes updates', NOT EXISTS (SELECT 1 FROM me_updates WHERE mission_id = 9100));

SELECT name, CASE WHEN passed THEN 'PASS' ELSE 'FAIL' END AS result FROM _t ORDER BY passed, name;
DO $$ BEGIN IF EXISTS (SELECT 1 FROM _t WHERE NOT passed) THEN RAISE EXCEPTION 'constraint tests failed: %', (SELECT string_agg(name, '; ') FROM _t WHERE NOT passed); END IF; END $$;
SELECT count(*) AS total, count(*) FILTER (WHERE passed) AS passed FROM _t;
ROLLBACK;
