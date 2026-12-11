package com.learne.backend.student.learning;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

class PlacementSnapshotMigrationTests {
    @Test
    void migrationV35VersionsExistingAttemptsAsLegacyAndAddsSnapshots() throws Exception {
        TestDatabase database = new TestDatabase("placement_snapshot_migration_");
        try {
            database.migrateTo("34");
            JdbcTemplate jdbc = database.jdbc();
            jdbc.update("insert into users (id,email,password_hash,full_name,role) "
                    + "values (1,'student@example.com','hash','Student','STUDENT')");
            jdbc.update("insert into courses (id,teacher_id,name,type,level,order_index,status) "
                    + "values (1,1,'Legacy Course','COMPREHENSIVE','A1',1,'APPROVED')");
            jdbc.update("insert into topics (id,course_id,name,order_index) values (1,1,'Topic',1)");
            jdbc.update("insert into lessons (id,topic_id,teacher_id,title,content,skill_type,order_index,"
                    + "xp_reward,is_placement_test,status) "
                    + "values (1,1,1,'Legacy Lesson','Content','WRITING',1,10,true,'APPROVED')");
            jdbc.update("insert into questions (id,lesson_id,teacher_id,type,question_text,order_index,"
                    + "xp_reward,status) values (1,1,1,'MULTIPLE_CHOICE','Legacy question',1,5,'APPROVED')");
            jdbc.update("insert into question_options (id,question_id,option_text,is_correct,order_index) "
                    + "values (1,1,'Option A',true,1), (2,1,'Option B',false,2)");
            jdbc.update("insert into placement_attempts (id,user_id,status,started_at,expires_at) "
                    + "values (1,1,'IN_PROGRESS',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            jdbc.update("insert into placement_attempt_questions (id,placement_attempt_id,question_id,"
                    + "sequence_order,skill) values (1,1,1,1,'WRITING')");

            database.migrateTo("35");

            assertThat(jdbc.queryForObject(
                    "select format_version from placement_attempts where id = 1", Integer.class)).isEqualTo(1);
            assertThat(jdbc.queryForObject(
                    "select skill from placement_attempt_questions where id = 1", String.class)).isEqualTo("WRITING");

            assertThat(snapshotColumns(jdbc)).containsExactlyInAnyOrder(
                    "question_text_snapshot", "question_type_snapshot", "cefr_level_snapshot",
                    "knowledge_point_snapshot", "correct_answer_snapshot", "listening_audio_url_snapshot",
                    "listening_audio_public_id_snapshot");
            assertThat(jdbc.queryForObject("""
                    select count(*) from information_schema.tables
                    where table_name = 'placement_attempt_question_options'
                    """, Integer.class)).isEqualTo(1);
            assertThat(jdbc.queryForObject("""
                    select delete_rule from information_schema.referential_constraints
                    where constraint_name = 'fk_placement_attempt_questions_question'
                    """, String.class)).isEqualTo("NO ACTION");
            assertThat(jdbc.queryForObject("""
                    select delete_rule from information_schema.referential_constraints
                    where constraint_name = 'fk_placement_attempt_question_options_question'
                    """, String.class)).isEqualTo("CASCADE");

            // The legacy skill check must keep WRITING while allowing the new LISTENING skill.
            jdbc.update("insert into lessons (id,topic_id,teacher_id,title,content,skill_type,audio_url,"
                    + "audio_public_id,order_index,xp_reward,is_placement_test,status) "
                    + "values (2,1,1,'Listening Lesson','Content','LISTENING','https://media.test/listen.mp3',"
                    + "'learne/listening-audio/listen',1,10,true,'APPROVED')");
            jdbc.update("insert into questions (id,lesson_id,teacher_id,type,question_text,order_index,"
                    + "xp_reward,status) values (2,2,1,'MULTIPLE_CHOICE','Listening question',1,5,'APPROVED')");
            jdbc.update("insert into placement_attempt_questions (id,placement_attempt_id,question_id,"
                    + "sequence_order,skill,question_text_snapshot,question_type_snapshot,cefr_level_snapshot,"
                    + "knowledge_point_snapshot,listening_audio_public_id_snapshot) "
                    + "values (2,1,2,2,'LISTENING','Listening question','MULTIPLE_CHOICE','A2',"
                    + "'listening gist','learne/listening-audio/listen')");
            jdbc.update("insert into placement_attempt_question_options "
                    + "(placement_attempt_question_id,source_option_id,option_text,is_correct,order_index) "
                    + "values (2,2,'Snapshot option',true,1)");

            assertThat(jdbc.queryForObject("""
                    select count(*) from placement_attempt_question_options
                    where placement_attempt_question_id = 2 and option_text = 'Snapshot option'
                    """, Integer.class)).isEqualTo(1);
        } finally {
            database.close();
        }
    }

    private java.util.List<String> snapshotColumns(JdbcTemplate jdbc) {
        return jdbc.queryForList("""
                select column_name from information_schema.columns
                where table_name = 'placement_attempt_questions'
                """, String.class).stream()
                .filter(column -> column.endsWith("_snapshot"))
                .toList();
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
            connection.close();
        }
    }
}
