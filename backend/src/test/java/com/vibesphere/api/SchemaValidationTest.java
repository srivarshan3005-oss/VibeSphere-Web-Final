package com.vibesphere.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Starts the full application with Hibernate ddl-auto=validate against a real PostgreSQL that has had every migration in
 * backend/db/postgres applied. It fails if any entity maps a table or column the migrations do not create (or with a
 * different type). Opt-in because it needs a database: CI sets SCHEMA_VALIDATION=true plus DB_URL, DB_USERNAME,
 * DB_PASSWORD and JWT_SECRET. Locally: see docs/TESTING.md.
 */
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@EnabledIfEnvironmentVariable(named = "SCHEMA_VALIDATION", matches = "true")
class SchemaValidationTest {
    @Test
    void entitiesMatchTheMigratedSchema() {
        // The assertion is the context starting: Hibernate validates every mapped table and column on startup.
    }
}
