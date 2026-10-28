package com.example.StartOrBenchAPI.it;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.util.UUID;

/**
 * Base for opt-in SQL integration tests. The unit tests in this project mock JDBC and never run a statement, so
 * anything that adds or changes SQL is also checked here against a real Postgres.
 *
 * <p>Enabled only when {@code SOB_IT_PG_URL} is set (for example {@code jdbc:postgresql://localhost:5432/scratch});
 * otherwise JUnit reports the tests as skipped with that reason, so a green {@code ./mvnw test} never silently
 * claims SQL coverage. Credentials come from {@code SOB_IT_PG_USER} / {@code SOB_IT_PG_PASSWORD}. Each test class
 * migrates a throwaway schema (never {@code public}) and drops it afterwards, so it is safe to point at any
 * database you can create schemas in, but use a scratch database, not one holding data you care about.
 *
 * <p>Run: {@code SOB_IT_PG_URL=... SOB_IT_PG_USER=... SOB_IT_PG_PASSWORD=... ./mvnw test -Dtest='*IT'}
 * (the explicit {@code -Dtest} is needed because surefire's default includes do not match {@code *IT}).
 */
@ExtendWith(PostgresIT.RequiresDatabase.class)
public abstract class PostgresIT {

    /**
     * Skips every subclass when SOB_IT_PG_URL is unset, with a visible reason. (JUnit's own
     * {@code @EnabledIfEnvironmentVariable} is not picked up from a superclass, hence this extension.)
     */
    static class RequiresDatabase implements ExecutionCondition {
        @Override
        public org.junit.jupiter.api.extension.ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            String url = System.getenv("SOB_IT_PG_URL");
            return url != null && !url.isBlank()
                    ? org.junit.jupiter.api.extension.ConditionEvaluationResult.enabled("SOB_IT_PG_URL is set")
                    : org.junit.jupiter.api.extension.ConditionEvaluationResult.disabled(
                            "SQL integration tests skipped: set SOB_IT_PG_URL (and SOB_IT_PG_USER/SOB_IT_PG_PASSWORD) to run them");
        }
    }

    protected static String schema;
    protected static SingleConnectionDataSource dataSource;
    protected static JdbcTemplate jdbc;

    private static String url() {
        return System.getenv("SOB_IT_PG_URL");
    }

    private static String user() {
        return System.getenv().getOrDefault("SOB_IT_PG_USER", "postgres");
    }

    private static String password() {
        return System.getenv().getOrDefault("SOB_IT_PG_PASSWORD", "");
    }

    /** Creates a fresh schema and a connection whose search_path is that schema. Call once from a @BeforeAll. */
    protected static void openSchema() {
        schema = "it_" + UUID.randomUUID().toString().replace("-", "");
        dataSource = new SingleConnectionDataSource(url(), user(), password(), true);
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create schema " + schema);
        jdbc.execute("set search_path to " + schema);
    }

    /** Runs the project's Flyway migrations into the schema, up to {@code target} ("latest" for all). */
    protected static void migrate(String target) {
        Flyway.configure()
                .dataSource(url(), user(), password())
                .schemas(schema)
                .locations("classpath:db/migration")
                .baselineOnMigrate(false)
                .target(target)
                .load()
                .migrate();
    }

    /** Drops the schema. Call from an @AfterAll. */
    protected static void dropSchema() {
        if (dataSource == null) {
            return;
        }
        try {
            jdbc.execute("drop schema if exists " + schema + " cascade");
        } finally {
            dataSource.destroy();
        }
    }
}
