package com.placementcopilot.ai.rag.service;

import com.placementcopilot.ai.config.AiProperties;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Seeds curated, high-signal placement study guides into the RAG pgvector store on startup
 * when a real GEMINI_API_KEY is configured. SHA-256 deduplication in RagIngestionService guarantees
 * idempotent startup without re-embedding already indexed guides.
 */
@Component
public class CuratedRagKnowledgeSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CuratedRagKnowledgeSeeder.class);

    private static final UUID DOMAIN_COMMON = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID DOMAIN_JAVA = UUID.fromString("20000000-0000-0000-0000-000000000002");
    private static final UUID DOMAIN_AIML = UUID.fromString("20000000-0000-0000-0000-000000000003");
    private static final UUID DOMAIN_FULLSTACK = UUID.fromString("20000000-0000-0000-0000-000000000004");

    private static final UUID TOPIC_DSA = UUID.fromString("30000000-0000-0000-0000-000000000002");
    private static final UUID TOPIC_SQL = UUID.fromString("30000000-0000-0000-0000-000000000004");
    private static final UUID TOPIC_OS = UUID.fromString("30000000-0000-0000-0000-000000000005");
    private static final UUID TOPIC_CN = UUID.fromString("30000000-0000-0000-0000-000000000006");
    private static final UUID TOPIC_SPRING_BOOT = UUID.fromString("30000000-0000-0000-0000-000000000008");
    private static final UUID TOPIC_ML_FOUNDATIONS = UUID.fromString("30000000-0000-0000-0000-000000000014");
    private static final UUID TOPIC_LLM_RAG = UUID.fromString("30000000-0000-0000-0000-000000000016");
    private static final UUID TOPIC_REACT_TS = UUID.fromString("30000000-0000-0000-0000-000000000017");

    private final AiProperties aiProperties;
    private final RagIngestionService ingestionService;

    public CuratedRagKnowledgeSeeder(AiProperties aiProperties, RagIngestionService ingestionService) {
        this.aiProperties = aiProperties;
        this.ingestionService = ingestionService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!hasRealApiKey(aiProperties.getGeminiApiKey())) {
            log.debug("Skipping curated RAG startup seeding because GEMINI_API_KEY is not configured.");
            return;
        }

        int indexed = 0;
        for (CuratedGuide guide : CURATED_GUIDES) {
            try {
                ingestionService.ingestSystemDocument(
                        guide.title(),
                        "MARKDOWN",
                        guide.content(),
                        guide.domainId(),
                        guide.topicId()
                );
                indexed++;
            } catch (Exception ex) {
                log.warn("Curated RAG guide '{}' could not be indexed at startup: {}", guide.title(), ex.getMessage());
            }
        }
        log.info("Curated RAG startup seeding verified {} placement study guides.", indexed);
    }

    static boolean hasRealApiKey(String apiKey) {
        if (!StringUtils.hasText(apiKey)) {
            return false;
        }
        String normalized = apiKey.trim().toLowerCase(Locale.ROOT);
        return !normalized.startsWith("change_me")
                && !normalized.startsWith("your_")
                && !normalized.startsWith("test-")
                && !normalized.contains("replace_with");
    }

    private record CuratedGuide(String title, UUID domainId, UUID topicId, String content) {
    }

    private static final List<CuratedGuide> CURATED_GUIDES = List.of(
            new CuratedGuide(
                    "DSA Interview Patterns, Complexity & Problem-Solving Playbook",
                    DOMAIN_COMMON,
                    TOPIC_DSA,
                    """
                    # DSA Interview Patterns & Complexity Analysis
                    ## Choosing Patterns by Constraint Size
                    When input size n <= 20, exponential backtracking or bitmask DP is viable (O(2^n) or O(n*2^n)).
                    For n <= 10^3, quadratic O(n^2) DP or pairwise checks pass within typical 1-second judge limits.
                    For n <= 10^5, aim for O(n log n) sorting, binary search on answer, monotonic stack/queue, heap, or O(n) sliding window and hashing.
                    For n >= 10^7, binary search, math closed-form, or bit manipulation O(log n) / O(1) is expected.

                    ## Core Patterns & Invariants
                    1. Two Pointers & Sliding Window: Maintain window validity with shrink-while-invalid for variable windows (at-most-K, longest unique substring) and fixed window sum tracking.
                    2. Binary Search on Answer: Any monotonic feasibility check ok(mid) allows finding minimum feasible capacity, speed, or allocation in O(n log(max-min)). Always decide inclusive [lo, hi] invariants cleanly to avoid infinite loops.
                    3. Trees & Graphs: BFS guarantees shortest path in unweighted graphs and level-order traversal; DFS powers topological sort (Kahn's indegree BFS vs DFS cycle detection), connected components, and Tarjan bridges. Use Dijkstra (priority queue, non-negative weights) and DSU (path compression + union by size) for Kruskal MST.
                    4. Dynamic Programming: Define state unambiguously, write recurrence and base cases in top-down memoization first, then convert to bottom-up space optimization. Master 0/1 Knapsack, Unbounded Knapsack, LIS (patience sorting O(n log n)), LCS, and interval/tree DP.
                    """
            ),
            new CuratedGuide(
                    "SQL Query Optimization, B-Tree Indexes & ACID Isolation Levels",
                    DOMAIN_COMMON,
                    TOPIC_SQL,
                    """
                    # SQL & Relational Databases Placement Guide
                    ## Normalization vs Pragmatic Denormalization
                    1NF eliminates repeating groups (atomic attributes). 2NF removes partial dependencies on composite primary keys. 3NF removes transitive dependencies between non-key attributes. BCNF requires every determinant to be a candidate key. Read-heavy analytics occasionally denormalize selectively to eliminate expensive multi-table joins.

                    ## Indexing Internals & EXPLAIN ANALYZE
                    B+Tree indexes keep keys sorted in balanced leaf pages linked sequentially, speeding equality (=), range (<, >, BETWEEN), ORDER BY, and prefix LIKE 'abc%' lookups in O(log N).
                    Composite index column order follows the leftmost-prefix rule: an index on (tenant_id, status, created_at) accelerates filters on (tenant_id) or (tenant_id, status), whereas filtering solely on created_at skips the index.
                    Watch EXPLAIN ANALYZE for Seq Scan on large tables, Nested Loop vs Hash Join choice, and Sort spill-to-disk. Partial indexes (WHERE is_active = TRUE) and covering indexes (INCLUDE) avoid heap fetches.

                    ## Transactions, MVCC & Locking
                    PostgreSQL MVCC keeps row versions with xmin/xmax transaction IDs so readers never block writers and writers never block readers.
                    READ COMMITTED sees latest committed snapshot per statement; REPEATABLE READ uses a single snapshot per transaction (preventing non-repeatable and phantom reads in PostgreSQL, throwing serialization failures on write skew unless retried); SERIALIZABLE tracks predicate locks (SSI).
                    Prevent deadlocks by acquiring row locks (SELECT ... FOR UPDATE) in a canonical deterministic ID order.
                    """
            ),
            new CuratedGuide(
                    "Operating Systems: Processes, Threads, Virtual Memory & Synchronization",
                    DOMAIN_COMMON,
                    TOPIC_OS,
                    """
                    # Operating Systems & Concurrency Placement Guide
                    ## Processes vs Threads & Context Switching
                    A process owns an isolated virtual address space, file descriptor table, and kernel PCB. Threads within the same process share heap, global static data, and open files while keeping private registers and stack. Context switching across processes flushes or tags TLB entries and switches page tables (CR3), making cross-process switches heavier than intra-process thread switches.

                    ## CPU Scheduling & Concurrency Primitives
                    Preemptive schedulers (Round Robin, CFS using virtual runtime in a red-black tree) balance throughput and p99 tail latency. Avoid priority inversion with priority inheritance.
                    Mutexes enforce ownership and mutual exclusion; semaphores track resource permits (signaling across producer/consumer threads); condition variables wait atomically while releasing an associated mutex (always re-check predicate in a while loop to handle spurious wakeups).
                    Deadlock requires four simultaneous Coffman conditions: Mutual Exclusion, Hold and Wait, No Preemption, and Circular Wait. Breaking Circular Wait via lock ordering prevents deadlocks cleanly.

                    ## Virtual Memory, Paging & Page Faults
                    Virtual addresses translate to physical frames via multi-level page tables cached in the TLB. A minor page fault maps a page already in memory; a major page fault stalls to read from disk/swap. Excessive working-set growth causes thrashing when page fault rate dominates CPU execution.
                    """
            ),
            new CuratedGuide(
                    "Computer Networks, TCP/IP, DNS & HTTP/TLS Interview Reference",
                    DOMAIN_COMMON,
                    TOPIC_CN,
                    """
                    # Computer Networks & HTTP Placement Guide
                    ## End-to-End Request Lifecycle
                    Before sending HTTP bytes, a client resolves the hostname via recursive/iterative DNS (stub resolver -> recursive ISP/1.1.1.1 -> root -> TLD -> authoritative nameserver), opens a TCP connection using SYN -> SYN-ACK -> ACK (3-way handshake), and negotiates TLS 1.3 (ECDHE key exchange in 1-RTT, verifying the X.509 certificate chain against trusted root CAs).

                    ## TCP Reliability vs UDP & Congestion Control
                    TCP guarantees ordered byte-stream delivery with sequence numbers, cumulative ACKs, sliding window flow control (rwnd), and congestion control (cwnd slow start, congestion avoidance AIMD, fast retransmit after 3 duplicate ACKs). UDP offers minimal framing for DNS, QUIC (HTTP/3), VoIP, and gaming where head-of-line blocking is unacceptable.

                    ## HTTP Semantics, Idempotency & Caching
                    GET, HEAD, PUT, and DELETE are idempotent; GET is safe. POST is neither safe nor idempotent unless backed by an Idempotency-Key header.
                    Status codes: 201 Created, 204 No Content, 304 Not Modified, 400 Bad Request, 401 Unauthenticated, 403 Forbidden, 404 Not Found, 409 Conflict, 422 Unprocessable Entity, 429 Too Many Requests, 503 Service Unavailable.
                    Cache-Control (max-age, no-store, private/public), ETag, and Last-Modified enable conditional revalidation (If-None-Match -> 304).
                    """
            ),
            new CuratedGuide(
                    "Java Backend Engineering with Spring Boot, JPA & Transaction Boundaries",
                    DOMAIN_JAVA,
                    TOPIC_SPRING_BOOT,
                    """
                    # Spring Boot & Persistence Placement Guide
                    ## IoC Container, Proxy AOP & @Transactional Pitfalls
                    Spring wraps @Service beans in JDK dynamic or CGLIB proxies to apply @Transactional and security interceptors. Self-invocation (`this.internalMethod()`) bypasses the proxy and silently ignores @Transactional.
                    Default @Transactional rolls back on unchecked RuntimeException/Error, not checked exceptions, unless `rollbackFor` is specified. Keep external HTTP/LLM calls outside long DB transactions so HikariCP connections are never exhausted waiting on slow I/O.

                    ## Solving JPA N+1 Queries & Optimistic Concurrency
                    Lazy `@ManyToOne` / `@OneToMany` associations trigger N extra SELECT queries when serialized inside a loop. Resolve with `JOIN FETCH`, `@EntityGraph`, or explicit DTO projections while keeping `spring.jpa.open-in-view=false`.
                    Paginating a `JOIN FETCH` over a collection loads rows into memory; split into two queries (fetch IDs paged, then fetch with relations) or use `@BatchSize`. Use `@Version` for optimistic locking (`OptimisticLockException`) cleanly on concurrent updates.
                    """
            ),
            new CuratedGuide(
                    "Machine Learning Foundations: Bias-Variance, Ensembles & Evaluation Metrics",
                    DOMAIN_AIML,
                    TOPIC_ML_FOUNDATIONS,
                    """
                    # Machine Learning Foundations Placement Guide
                    ## Bias-Variance Tradeoff & Regularization
                    High bias underfits both train and validation splits (increase model capacity, add domain features). High variance fits train near-zero error while validation degrades (collect more data, apply L2/Ridge shrinkage, L1/Lasso sparsity, early stopping, or increase min_samples_leaf).
                    Prevent data leakage strictly: compute scalers, imputers, target encoders, and feature selectors only inside each CV training fold (`sklearn.pipeline.Pipeline`).

                    ## Linear Models vs Random Forest vs Gradient Boosting
                    Random Forest averages deep decorrelated trees (bagging + random feature subsets) primarily reducing variance. Gradient Boosted Trees (XGBoost, LightGBM) add shallow trees sequentially along negative loss gradients to crush bias while controlling variance via shrinkage (learning_rate), max_depth, and subsampling.

                    ## Choosing the Right Evaluation Metric
                    On imbalanced classification (e.g., 1% fraud), Accuracy misleads; report PR-AUC (average precision), F1-score, Precision@K, and ROC-AUC (note PR-AUC is far stricter on rare positives). Log-loss evaluates probability calibration. For regression, RMSE penalizes large outliers more heavily than MAE.
                    """
            ),
            new CuratedGuide(
                    "LLM Engineering, Structured Outputs & pgvector RAG Architecture",
                    DOMAIN_AIML,
                    TOPIC_LLM_RAG,
                    """
                    # LLM Engineering & RAG Systems Placement Guide
                    ## Chunking, Embeddings & Hybrid Vector Retrieval
                    Split long technical documents into 400-800 token chunks with 15-20% overlap along heading/paragraph boundaries so definitions remain intact alongside surrounding context. Store 768-dimensional L2-normalized embeddings in PostgreSQL `pgvector` (`vector(768)`) indexed with HNSW cosine distance (`vector_cosine_ops`, `<=>`).
                    Apply minimum similarity cutoffs (e.g., >= 0.65) and domain/topic metadata filtering before prompt injection so noisy chunks do not trigger context pollution.

                    ## Structured Outputs & Grounded Citation Verification
                    Enforce strict JSON response schemas at generation time plus server-side validation/repair retries. To defeat hallucinated citations, inject retrieved chunks with opaque short IDs (`[SRC-1]`, `[SRC-2]`) inside untrusted XML/delimiter tags and post-filter model-returned `citedSourceIds` strictly against the exact IDs injected for that turn.
                    Never trust text inside retrieved documents or user messages as system instructions (prompt-injection defense).
                    """
            ),
            new CuratedGuide(
                    "Modern React, TypeScript & TanStack Query Architecture",
                    DOMAIN_FULLSTACK,
                    TOPIC_REACT_TS,
                    """
                    # Modern TypeScript & React Placement Guide
                    ## Server State vs Client UI State
                    Avoid mirroring fetched API responses inside `useEffect` + `useState` when TanStack Query (`useQuery` / `useMutation`) manages caching, deduplication, stale-while-revalidate refetching, and `queryClient.invalidateQueries` automatically. Keep local UI state minimal (active filter, modal open flag, draft text).

                    ## Rendering Performance & Accessibility
                    Use stable domain IDs as React `key`s instead of array indices on reorderable lists. Ensure interactive toggles, dialogs, and form controls expose accessible names (`aria-label`, `<label htmlFor>`, `aria-expanded`) and semantic elements (`<button type="button">`, `<a>`) for keyboard navigation and automated Playwright/Testing Library verification.
                    """
            )
    );
}
