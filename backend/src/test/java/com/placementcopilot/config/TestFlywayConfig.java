package com.placementcopilot.config;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.flywaydb.core.Flyway;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

/**
 * Allows live PostgreSQL 16 tests to execute the native pgvector V8 migration untouched,
 * while H2 in-memory tests run V1-V7 and create an H2-compatible knowledge schema without
 * failing on pgvector DDL syntax (`VECTOR(768)` / `USING hnsw`).
 */
@Configuration
public class TestFlywayConfig {

    @Bean
    public FlywayMigrationStrategy testFlywayMigrationStrategy() {
        return flyway -> {
            String dbName;
            try (Connection conn = flyway.getConfiguration().getDataSource().getConnection()) {
                dbName = conn.getMetaData().getDatabaseProductName();
            } catch (SQLException ex) {
                throw new IllegalStateException("Failed to inspect datasource metadata", ex);
            }

            if (!"H2".equalsIgnoreCase(dbName)) {
                flyway.migrate();
                return;
            }

            Flyway h2Flyway = Flyway.configure()
                    .configuration(flyway.getConfiguration())
                    .target("7")
                    .load();
            h2Flyway.migrate();

            try (Connection conn = flyway.getConfiguration().getDataSource().getConnection();
                 Statement st = conn.createStatement()) {
                st.execute("""
                        CREATE TABLE IF NOT EXISTS knowledge_documents (
                            id UUID PRIMARY KEY,
                            title VARCHAR(255) NOT NULL,
                            source_type VARCHAR(30) NOT NULL,
                            sha256_checksum VARCHAR(64) NOT NULL,
                            domain_id UUID NULL,
                            topic_id UUID NULL,
                            chunk_count INTEGER NOT NULL DEFAULT 0,
                            status VARCHAR(20) NOT NULL DEFAULT 'INDEXED',
                            uploaded_by UUID NULL,
                            created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            CONSTRAINT uq_knowledge_documents_checksum UNIQUE (sha256_checksum)
                        )
                        """);
                st.execute("""
                        CREATE TABLE IF NOT EXISTS knowledge_chunks (
                            id UUID PRIMARY KEY,
                            document_id UUID NOT NULL,
                            chunk_index INTEGER NOT NULL,
                            content TEXT NOT NULL,
                            token_estimate INTEGER NOT NULL,
                            char_count INTEGER NOT NULL,
                            domain_id UUID NULL,
                            topic_id UUID NULL,
                            embedding TEXT NULL,
                            created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            CONSTRAINT fk_knowledge_chunks_doc_h2 FOREIGN KEY (document_id) REFERENCES knowledge_documents (id) ON DELETE CASCADE,
                            CONSTRAINT uq_knowledge_chunks_doc_idx UNIQUE (document_id, chunk_index)
                        )
                        """);
                try (ResultSet rs = st.executeQuery(
                        "SELECT COUNT(*) FROM information_schema.tables WHERE UPPER(table_name) = 'JOB_APPLICATIONS'")) {
                    if (rs.next() && rs.getInt(1) == 0) {
                        ScriptUtils.executeSqlScript(conn,
                                new ClassPathResource("db/migration/V9__applications_notifications.sql"));
                    }
                }
                ScriptUtils.executeSqlScript(conn,
                        new ClassPathResource("db/migration/V10__audit_logs_indexes.sql"));
                ScriptUtils.executeSqlScript(conn,
                        new ClassPathResource("db/migration/V11__rich_curriculum_and_resources.sql"));
                st.execute("""
                        CREATE TABLE IF NOT EXISTS user_topic_blueprints (
                            id UUID PRIMARY KEY,
                            user_id UUID NOT NULL,
                            topic_id UUID NOT NULL,
                            blueprint_json JSON NOT NULL,
                            user_notes TEXT NULL,
                            generated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            CONSTRAINT fk_user_topic_blueprints_user_h2 FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
                            CONSTRAINT fk_user_topic_blueprints_topic_h2 FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE CASCADE,
                            CONSTRAINT uq_user_topic_blueprints_user_topic_h2 UNIQUE (user_id, topic_id)
                        )
                        """);
            } catch (SQLException ex) {
                throw new IllegalStateException("Failed to initialize H2 RAG & Phase 7-11 schema", ex);
            }
        };
    }
}
