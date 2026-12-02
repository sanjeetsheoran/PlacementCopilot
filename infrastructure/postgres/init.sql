-- PostgreSQL initialization script for PlacementCopilot
-- Enables pgvector (for Phase 8 RAG) and pgcrypto extensions

CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pgcrypto;
