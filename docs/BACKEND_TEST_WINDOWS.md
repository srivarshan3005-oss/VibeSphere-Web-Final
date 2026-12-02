# Running the backend tests on Windows 11 (PowerShell)

**Status of these scripts:** written but NOT executed on Windows (the sandbox that produced them has no PowerShell,
Maven Central access or GitHub credentials). The SQL they apply was run on PostgreSQL 16 on Linux. If a script fails, paste
the error back; do not edit the tests to make them pass.

## 1. Prerequisites (versions)

| Tool | Version | Check |
|---|---|---|
| JDK | 21 (Temurin 21 recommended) | `java -version` shows `21.` |
| Maven | 3.9+ | `mvn -v` |
| PostgreSQL | 16 | `psql --version`, service `postgresql-x64-16` running |
| Node.js | 22 LTS (web tests only) | `node -v` |
| Git | any recent | `git --version` |

Add `C:\Program Files\PostgreSQL\16\bin` to `PATH`. Set `JAVA_HOME` to the JDK 21 folder.

```powershell
cd C:\path\to\VibeSphere-2.0-COMPLETE-PROJECT
powershell -ExecutionPolicy Bypass -File scripts\windows\check-environment.ps1
```

## 2. Create the isolated test database (one time)

```powershell
powershell -ExecutionPolicy Bypass -File scripts\windows\setup-test-db.ps1
```

What it does (read it before running; it is about 70 lines):

- prompts for the local `postgres` superuser password (not stored);
- drops and recreates database **`vibesphere_test`** (refuses any name without `test`; your real `vibesphere_db` is never touched);
- creates role **`vs_test`** with a random password, owner of that database only (no superuser);
- applies `backend\db\postgres\000…004*.sql` in order (rollback files skipped), then applies them all a second time to prove idempotence;
- writes `.local\backend-test-env.ps1` (git-ignored) with the variables below.

### Manual equivalent (if you prefer typing it)

```powershell
$env:PGPASSWORD = '<your postgres password>'
psql -U postgres -h localhost -c "CREATE ROLE vs_test LOGIN PASSWORD 'choose-a-local-test-password';"
psql -U postgres -h localhost -c "CREATE DATABASE vibesphere_test OWNER vs_test;"
$env:PGPASSWORD = 'choose-a-local-test-password'
Get-ChildItem backend\db\postgres\*.sql | Where-Object { $_.Name -notmatch 'rollback' } | Sort-Object Name |
  ForEach-Object { psql -U vs_test -h localhost -d vibesphere_test -v ON_ERROR_STOP=1 -q -f $_.FullName }
```

## 3. Environment variables the backend and tests read

| Variable | Test value | Notes |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/vibesphere_test` | default is `vibesphere_db`; never point tests at it |
| `DB_USERNAME` | `vs_test` | |
| `DB_PASSWORD` | the generated value | never commit |
| `JWT_SECRET` | random, at least 32 bytes | required; the app refuses to start without it |
| `SCHEMA_VALIDATION` | `true` | enables `SchemaValidationTest` (Hibernate `ddl-auto=validate` against the migrated DB) |

Optional (defaults are fine for tests): `JWT_EXPIRATION_MS`, `CORS_ALLOWED_ORIGINS`, `UPLOAD_DIR`, `BOOTSTRAP_OWNER_EMAIL`.

## 4. Run the verification

```powershell
powershell -ExecutionPolicy Bypass -File scripts\windows\run-backend-tests.ps1
```

It runs, in order, with real exit codes:

1. `mvn -B -ntp -DskipTests compile`
2. `mvn -B -ntp test` (all JUnit classes)
3. `mvn -B -ntp test -Dtest=SchemaValidationTest` (Hibernate validate against PostgreSQL)

and writes `.local\backend-test-report.txt` with the summary lines and `.local\*.log` with full output.
**Paste back the report** and any failing test output. Surefire XML is in `backend\target\surefire-reports`.

Manual equivalent:

```powershell
. .\.local\backend-test-env.ps1
cd backend
mvn -B -ntp -DskipTests compile
mvn -B -ntp test
mvn -B -ntp test -Dtest=SchemaValidationTest
```

## 5. Frontend (already verified in the sandbox; re-run if you like)

```powershell
cd web
npm ci
npm run typecheck ; npm run lint ; npm test ; npm run build
```

## 6. Troubleshooting

| Symptom | Fix |
|---|---|
| `psql` not found | Add the PostgreSQL `bin` folder to `PATH`, open a new terminal |
| `password authentication failed for user "postgres"` | use the password chosen at PostgreSQL install |
| `JWT_SECRET` / "Could not resolve placeholder" | run `. .\.local\backend-test-env.ps1` in the same terminal first |
| `release version 21 not supported` | Maven is using an older JDK; fix `JAVA_HOME` |
| Maven cannot download dependencies | check proxy/VPN; Maven Central must be reachable |
| `SchemaValidationTest`: "missing table/column" | entity and migration disagree; that is a real bug, send the message back |
| Port 5432 differs | pass `-PgPort` to `setup-test-db.ps1` and edit `DB_URL` |

## 7. What this does not prove

Passing these steps proves compilation, the JUnit tests that exist, and entity-to-schema agreement. It does not prove
end-to-end behaviour in a browser, Windows service startup of the whole app, or Mission Earth, notifications and
cross-system integration (not built yet). See `docs/REMAINING_WORK.md`.
