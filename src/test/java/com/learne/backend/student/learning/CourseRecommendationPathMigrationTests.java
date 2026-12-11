package com.learne.backend.student.learning;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

class CourseRecommendationPathMigrationTests {
    @Test
    void migrationV36AddsNullableEvidenceSourceAndGuidanceSnapshotColumns() throws Exception {
        TestDatabase database = new TestDatabase("course_recommendation_path_migration_");
        try {
            database.migrateTo("35");
            JdbcTemplate jdbc = database.jdbc();
            jdbc.update("insert into users (id,email,password_hash,full_name,role) "
                    + "values (1,'student@example.com','hash','Student','STUDENT')");
            jdbc.update("insert into course_recommendation_paths "
                    + "(id,user_id,status,active_user_id,source) "
                    + "values (1,1,'ACTIVE',1,'AI_SERVICE')");

            database.migrateTo("36");

            assertThat(jdbc.queryForObject("""
                    select is_nullable from information_schema.columns
                    where table_name = 'course_recommendation_paths' and column_name = 'evidence_source'
                    """, String.class)).isEqualTo("YES");
            assertThat(jdbc.queryForObject("""
                    select is_nullable from information_schema.columns
                    where table_name = 'course_recommendation_paths' and column_name = 'guidance_json'
                    """, String.class)).isEqualTo("YES");
            assertThat(jdbc.queryForObject(
                    "select evidence_source from course_recommendation_paths where id = 1", String.class)).isNull();
            assertThat(jdbc.queryForObject(
                    "select guidance_json from course_recommendation_paths where id = 1", String.class)).isNull();

            jdbc.update("update course_recommendation_paths set evidence_source = 'PLACEMENT', "
                    + "guidance_json = '{\"evidenceSource\":\"PLACEMENT\"}' where id = 1");
            assertThat(jdbc.queryForObject(
                    "select evidence_source from course_recommendation_paths where id = 1", String.class))
                    .isEqualTo("PLACEMENT");
            assertThat(jdbc.queryForObject(
                    "select guidance_json from course_recommendation_paths where id = 1", String.class))
                    .isEqualTo("{\"evidenceSource\":\"PLACEMENT\"}");
        } finally {
            database.close();
        }
    }

    private static final class TestDatabase implements AutoCloseable {
        private final Connection connection;
        private final SingleConnectionDataSource dataSource;

        private TestDatabase(String prefix) throws Exception {
            String databaseName = prefix + UUID.randomUUID().toString().replace("-", "");
            String url = "jdbc:h2:mem:" + databaseName
                    + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1";
            this.connection = DriverManager.getConnection(url, "sa", "");
            this.dataSource = new SingleConnectionDataSource(connection, true);
        }

        private void migrateTo(String version) {
            Flyway.configure()
                    .dataSource(dataSource)
                    .locations("classpath:db/migration-h2")
                    .target(version)
                    .load()
                    .migrate();
        }

        private JdbcTemplate jdbc() {
            return new JdbcTemplate(dataSource);
        }

        @Override
        public void close() throws Exception {
            dataSource.destroy();
            connection.close();
        }
    }
}
