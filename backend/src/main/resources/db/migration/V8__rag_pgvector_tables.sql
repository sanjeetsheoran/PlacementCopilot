-- =====================================================================
-- PlacementCopilot - Flyway Migration V8
-- Phase 6 (Roadmap Phase 8): RAG Knowledge Pipeline with pgvector
-- =====================================================================

CREATE TABLE knowledge_documents (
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
    CONSTRAINT uq_knowledge_documents_checksum UNIQUE (sha256_checksum),
    CONSTRAINT fk_knowledge_docs_domain FOREIGN KEY (domain_id) REFERENCES domains (id) ON DELETE SET NULL,
    CONSTRAINT fk_knowledge_docs_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT fk_knowledge_docs_uploader FOREIGN KEY (uploaded_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_knowledge_docs_source_type CHECK (source_type IN ('PDF', 'MARKDOWN', 'SYLLABUS')),
    CONSTRAINT ck_knowledge_docs_status CHECK (status IN ('PENDING', 'INDEXED', 'FAILED')),
    CONSTRAINT ck_knowledge_docs_chunks CHECK (chunk_count >= 0)
);

CREATE INDEX idx_knowledge_docs_domain_topic ON knowledge_documents (domain_id, topic_id, created_at DESC);

CREATE TABLE knowledge_chunks (
    id UUID PRIMARY KEY,
    document_id UUID NOT NULL,
    chunk_index INTEGER NOT NULL,
    content TEXT NOT NULL,
    token_estimate INTEGER NOT NULL,
    char_count INTEGER NOT NULL,
    domain_id UUID NULL,
    topic_id UUID NULL,
    embedding VECTOR(768) NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_knowledge_chunks_doc FOREIGN KEY (document_id) REFERENCES knowledge_documents (id) ON DELETE CASCADE,
    CONSTRAINT fk_knowledge_chunks_domain FOREIGN KEY (domain_id) REFERENCES domains (id) ON DELETE SET NULL,
    CONSTRAINT fk_knowledge_chunks_topic FOREIGN KEY (topic_id) REFERENCES topics (id) ON DELETE SET NULL,
    CONSTRAINT uq_knowledge_chunks_doc_idx UNIQUE (document_id, chunk_index),
    CONSTRAINT ck_knowledge_chunks_idx CHECK (chunk_index >= 0),
    CONSTRAINT ck_knowledge_chunks_tokens CHECK (token_estimate >= 0),
    CONSTRAINT ck_knowledge_chunks_chars CHECK (char_count >= 0)
);

CREATE INDEX idx_knowledge_chunks_doc ON knowledge_chunks (document_id, chunk_index);
CREATE INDEX idx_knowledge_chunks_domain ON knowledge_chunks (domain_id);
CREATE INDEX idx_knowledge_chunks_topic ON knowledge_chunks (topic_id);
CREATE INDEX idx_knowledge_chunks_embedding_hnsw ON knowledge_chunks USING hnsw (embedding vector_cosine_ops);
