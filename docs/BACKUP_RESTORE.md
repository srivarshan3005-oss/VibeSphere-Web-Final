# Backup and restore (PostgreSQL + uploads)

**Not executed during authoring (no PostgreSQL/Docker available). A backup only counts once a restore has been proven.**

```bash
# Backup (custom format, compressed)
pg_dump -Fc -h HOST -U USER -d vibesphere_db -f vibesphere_$(date +%Y%m%d_%H%M).dump
# Uploads
tar czf uploads_$(date +%Y%m%d_%H%M).tgz -C /path/to/uploads .
# Schema only (needed to create a truthful Flyway V1 later)
pg_dump --schema-only --no-owner -h HOST -U USER -d vibesphere_db -f schema.sql

# Prove the restore on a SCRATCH database
createdb -h HOST -U USER vibesphere_restore_test
pg_restore --no-owner -h HOST -U USER -d vibesphere_restore_test vibesphere_YYYYMMDD_HHMM.dump
psql -h HOST -U USER -d vibesphere_restore_test -c "select count(*) from users; select count(*) from posts;"
```
Compare counts with production. Only then apply `backend/db/postgres/001_milestone1_additive.sql` to the scratch copy, start the app with `SPRING_PROFILES_ACTIVE=prod` against it, and test login. Keep dumps outside the server being backed up. Rollback of the schema change: `001_milestone1_rollback.sql`, or restore the dump.
