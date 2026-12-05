package com.placementcopilot.ai.rag.repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RagVectorJdbcRepository {

    public static final int EMBEDDING_DIMENSION = 768;
    private static final Pattern KEYWORD_TOKEN_PATTERN = Pattern.compile("[a-zA-Z0-9]{2,}");
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "how", "what", "why", "from", "this", "that", "into",
            "are", "was", "were", "can", "you", "your", "about", "using", "use"
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final boolean isPostgres;

    public RagVectorJdbcRepository(DataSource dataSource) {
        this.jdbcTemplate = new NamedParameterJdbcTemplate(dataSource);
        boolean pg = false;
        try (Connection conn = dataSource.getConnection()) {
            pg = "PostgreSQL".equalsIgnoreCase(conn.getMetaData().getDatabaseProductName());
        } catch (SQLException ignored) {
            // Leave fallback false if metadata lookup fails unexpectedly
        }
        this.isPostgres = pg;
    }

    public UUID insertChunkWithVector(
            UUID documentId,
            int chunkIndex,
            String content,
            int tokenEstimate,
            int charCount,
            UUID domainId,
            UUID topicId,
            float[] vector
    ) {
        String vectorLiteral = formatVectorLiteral(vector);
        UUID chunkId = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());

        String sql = isPostgres
                ? """
                  INSERT INTO knowledge_chunks
                      (id, document_id, chunk_index, content, token_estimate, char_count, domain_id, topic_id, embedding, created_at, updated_at)
                  VALUES
                      (:id, :documentId, :chunkIndex, :content, :tokenEstimate, :charCount, :domainId, :topicId, CAST(:embedding AS vector), :now, :now)
                  """
                : """
                  INSERT INTO knowledge_chunks
                      (id, document_id, chunk_index, content, token_estimate, char_count, domain_id, topic_id, embedding, created_at, updated_at)
                  VALUES
                      (:id, :documentId, :chunkIndex, :content, :tokenEstimate, :charCount, :domainId, :topicId, :embedding, :now, :now)
                  """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", chunkId)
                .addValue("documentId", documentId)
                .addValue("chunkIndex", chunkIndex)
                .addValue("content", content)
                .addValue("tokenEstimate", tokenEstimate)
                .addValue("charCount", charCount)
                .addValue("domainId", domainId)
                .addValue("topicId", topicId)
                .addValue("embedding", vectorLiteral, Types.VARCHAR)
                .addValue("now", now);

        jdbcTemplate.update(sql, params);
        return chunkId;
    }

    public List<RetrievedChunkRow> findTopSimilarChunks(
            float[] queryVector,
            UUID domainId,
            UUID topicId,
            double minSimilarity,
            int topK
    ) {
        String vectorLiteral = formatVectorLiteral(queryVector);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("queryVector", vectorLiteral, Types.VARCHAR)
                .addValue("minSimilarity", minSimilarity)
                .addValue("topK", Math.max(1, topK));

        StringBuilder filter = new StringBuilder();
        if (domainId != null) {
            filter.append(" AND c.domain_id = :domainId");
            params.addValue("domainId", domainId);
        }
        if (topicId != null) {
            filter.append(" AND c.topic_id = :topicId");
            params.addValue("topicId", topicId);
        }

        if (isPostgres) {
            String sql = """
                    SELECT c.id AS chunk_id,
                           c.document_id,
                           d.title AS document_title,
                           c.chunk_index,
                           c.content,
                           (1.0 - (c.embedding <=> CAST(:queryVector AS vector))) AS similarity
                    FROM knowledge_chunks c
                    JOIN knowledge_documents d ON d.id = c.document_id
                    WHERE d.status = 'INDEXED'
                      AND c.embedding IS NOT NULL
                    """ + filter + """
                      AND (1.0 - (c.embedding <=> CAST(:queryVector AS vector))) >= :minSimilarity
                    ORDER BY c.embedding <=> CAST(:queryVector AS vector) ASC
                    LIMIT :topK
                    """;
            return jdbcTemplate.query(sql, params, (rs, rowNum) -> new RetrievedChunkRow(
                    rs.getObject("chunk_id", UUID.class),
                    rs.getObject("document_id", UUID.class),
                    rs.getString("document_title"),
                    rs.getInt("chunk_index"),
                    rs.getString("content"),
                    rs.getDouble("similarity")
            ));
        }

        // H2 cosine similarity fallback for in-memory tests
        String sql = """
                SELECT c.id AS chunk_id,
                       c.document_id,
                       d.title AS document_title,
                       c.chunk_index,
                       c.content,
                       c.embedding AS embedding_text
                FROM knowledge_chunks c
                JOIN knowledge_documents d ON d.id = c.document_id
                WHERE d.status = 'INDEXED'
                  AND c.embedding IS NOT NULL
                """ + filter;

        List<RetrievedChunkRow> scored = new ArrayList<>();
        jdbcTemplate.query(sql, params, rs -> {
            float[] vec = parseVectorLiteral(rs.getString("embedding_text"));
            double sim = cosineSimilarity(queryVector, vec);
            if (sim >= minSimilarity) {
                scored.add(new RetrievedChunkRow(
                        rs.getObject("chunk_id", UUID.class),
                        rs.getObject("document_id", UUID.class),
                        rs.getString("document_title"),
                        rs.getInt("chunk_index"),
                        rs.getString("content"),
                        sim
                ));
            }
        });
        scored.sort(Comparator.comparingDouble(RetrievedChunkRow::similarity).reversed());
        return scored.size() > topK ? scored.subList(0, topK) : scored;
    }

    public List<RetrievedChunkRow> findTopKeywordChunks(
            String queryText,
            UUID domainId,
            UUID topicId,
            int topK
    ) {
        List<String> tokens = extractKeywordTokens(queryText);
        if (tokens.isEmpty()) {
            return List.of();
        }

        int limit = Math.max(1, topK);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("topK", limit);

        StringBuilder filter = new StringBuilder();
        if (domainId != null) {
            filter.append(" AND c.domain_id = :domainId");
            params.addValue("domainId", domainId);
        }
        if (topicId != null) {
            filter.append(" AND c.topic_id = :topicId");
            params.addValue("topicId", topicId);
        }

        if (isPostgres) {
            String tsQueryExpr = String.join(" | ", tokens);
            params.addValue("tsQuery", tsQueryExpr);
            String sql = """
                    SELECT c.id AS chunk_id,
                           c.document_id,
                           d.title AS document_title,
                           c.chunk_index,
                           c.content,
                           ts_rank_cd(c.search_tsv, to_tsquery('english', :tsQuery)) AS keyword_score
                    FROM knowledge_chunks c
                    JOIN knowledge_documents d ON d.id = c.document_id
                    WHERE d.status = 'INDEXED'
                      AND c.search_tsv @@ to_tsquery('english', :tsQuery)
                    """ + filter + """
                    ORDER BY keyword_score DESC, c.chunk_index ASC
                    LIMIT :topK
                    """;
            return jdbcTemplate.query(sql, params, (rs, rowNum) -> new RetrievedChunkRow(
                    rs.getObject("chunk_id", UUID.class),
                    rs.getObject("document_id", UUID.class),
                    rs.getString("document_title"),
                    rs.getInt("chunk_index"),
                    rs.getString("content"),
                    rs.getDouble("keyword_score")
            ));
        }

        // H2 keyword overlap fallback matching PostgreSQL lexical coverage behavior cleanly
        String sql = """
                SELECT c.id AS chunk_id,
                       c.document_id,
                       d.title AS document_title,
                       c.chunk_index,
                       c.content
                FROM knowledge_chunks c
                JOIN knowledge_documents d ON d.id = c.document_id
                WHERE d.status = 'INDEXED'
                """ + filter;

        List<RetrievedChunkRow> matched = new ArrayList<>();
        jdbcTemplate.query(sql, params, rs -> {
            String content = rs.getString("content");
            String lowerContent = content != null ? content.toLowerCase(Locale.ROOT) : "";
            int hitCount = 0;
            for (String token : tokens) {
                if (lowerContent.contains(token)) {
                    hitCount++;
                }
            }
            if (hitCount > 0) {
                double coverage = (double) hitCount / tokens.size();
                matched.add(new RetrievedChunkRow(
                        rs.getObject("chunk_id", UUID.class),
                        rs.getObject("document_id", UUID.class),
                        rs.getString("document_title"),
                        rs.getInt("chunk_index"),
                        content,
                        coverage
                ));
            }
        });
        matched.sort(Comparator.comparingDouble(RetrievedChunkRow::similarity).reversed());
        return matched.size() > limit ? matched.subList(0, limit) : matched;
    }

    static List<String> extractKeywordTokens(String queryText) {
        if (queryText == null || queryText.isBlank()) {
            return List.of();
        }
        Set<String> tokens = new LinkedHashSet<>();
        Matcher matcher = KEYWORD_TOKEN_PATTERN.matcher(queryText.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String tok = matcher.group();
            if (!STOP_WORDS.contains(tok)) {
                tokens.add(tok);
                if (tokens.size() >= 12) {
                    break;
                }
            }
        }
        return new ArrayList<>(tokens);
    }

    public static String formatVectorLiteral(float[] vector) {
        if (vector == null || vector.length != EMBEDDING_DIMENSION) {
            throw new IllegalArgumentException(
                    "Embedding vector must have exactly " + EMBEDDING_DIMENSION + " dimensions"
            );
        }
        StringBuilder sb = new StringBuilder(vector.length * 8 + 2);
        sb.append('[');
        for (int i = 0; i < vector.length; i++) {
            float val = vector[i];
            if (Float.isNaN(val) || Float.isInfinite(val)) {
                throw new IllegalArgumentException("Embedding contains non-finite float value at index " + i);
            }
            if (i > 0) {
                sb.append(',');
            }
            sb.append(val);
        }
        sb.append(']');
        return sb.toString();
    }

    private float[] parseVectorLiteral(String literal) {
        if (literal == null || literal.length() < 3) {
            return new float[0];
        }
        String body = literal.trim();
        if (body.startsWith("[") && body.endsWith("]")) {
            body = body.substring(1, body.length() - 1);
        }
        String[] parts = body.split(",");
        float[] vec = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vec[i] = Float.parseFloat(parts[i].trim());
        }
        return vec;
    }

    private double cosineSimilarity(float[] a, float[] b) {
        if (a.length != b.length || a.length == 0) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        return denom == 0.0 ? 0.0 : dot / denom;
    }

    public record RetrievedChunkRow(
            UUID chunkId,
            UUID documentId,
            String documentTitle,
            int chunkIndex,
            String content,
            double similarity
    ) {
    }
}
