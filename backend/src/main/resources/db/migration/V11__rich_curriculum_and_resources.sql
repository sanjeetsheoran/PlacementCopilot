-- =====================================================================
-- PlacementCopilot - Flyway Migration V11
-- Additive Curriculum Depth (7-9 Sequential Subtopics across core topics),
-- AI/ML Applied MLOps Expansion, Curated Learning Resources, & Blueprint AI Config
-- Preserves V1-V10 untouched and maintains Topic 1 (OOP) 4-subtopic compatibility.
-- =====================================================================

-- 1. Seed TOPIC_BLUEPRINT AI configuration safely
INSERT INTO ai_configs (id, feature_key, model_name, fallback_model_name, temperature, max_output_tokens, daily_user_limit, is_enabled)
SELECT '60000000-0000-0000-0000-000000000009', 'TOPIC_BLUEPRINT', 'gemini-2.5-flash', 'gemini-2.5-flash-lite', 0.30, 3072, 40, TRUE
WHERE NOT EXISTS (SELECT 1 FROM ai_configs WHERE feature_key = 'TOPIC_BLUEPRINT');

-- 2. Additional AI/ML Engineering Canonical Topic: MLOps, Model Serving & Evaluation
INSERT INTO topics (id, slug, title, description, weight, estimated_hours, difficulty, is_active)
SELECT '30000000-0000-0000-0000-000000000027', 'mlops-model-serving', 'MLOps, Experiment Tracking & Serving', 'MLflow tracking, FastAPI model serving, quantization, batch vs real-time inference, and drift monitoring.', 14.00, 14.00, 'ADVANCED', TRUE
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE id = '30000000-0000-0000-0000-000000000027' OR slug = 'mlops-model-serving');

INSERT INTO domain_topics (id, domain_id, topic_id, syllabus_version_id, display_order, is_core)
SELECT '40000000-0000-0000-0000-000000000043', '20000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000027', '10000000-0000-0000-0000-000000000001', 6, TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM domain_topics
    WHERE domain_id = '20000000-0000-0000-0000-000000000003'
      AND topic_id = '30000000-0000-0000-0000-000000000027'
      AND syllabus_version_id = '10000000-0000-0000-0000-000000000001'
);

INSERT INTO topic_prerequisites (id, topic_id, prerequisite_topic_id)
SELECT '60000000-0000-0000-0000-000000000026', '30000000-0000-0000-0000-000000000027', '30000000-0000-0000-0000-000000000014'
WHERE NOT EXISTS (
    SELECT 1 FROM topic_prerequisites
    WHERE topic_id = '30000000-0000-0000-0000-000000000027'
      AND prerequisite_topic_id = '30000000-0000-0000-0000-000000000014'
);

-- 3. Expand Core Topics 2..27 with 7-9 Granular Sequential Subtopics (Strict Level 2)

-- Topic 2: Data Structures & Algorithms (existing 1..4 + new 5..9 = 9 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000000205', '30000000-0000-0000-0000-000000000002', 'Binary Search on Answer & Rotated Arrays', 'Lower/upper bound templates, monotonic predicate search, and median-of-two-arrays patterns.', 5, 75),
    ('51000000-0000-0000-0000-000000000206', '30000000-0000-0000-0000-000000000002', 'Recursion, Backtracking & Subsets', 'Permutations, N-Queens, Sudoku pruning, and recursion tree complexity analysis.', 6, 75),
    ('51000000-0000-0000-0000-000000000207', '30000000-0000-0000-0000-000000000002', 'Tries, Disjoint Set Union (DSU) & Segments', 'Prefix trees, Union-Find with path compression/rank, and cycle detection in Kruskal.', 7, 75),
    ('51000000-0000-0000-0000-000000000208', '30000000-0000-0000-0000-000000000002', 'Greedy Intervals & Two-Heap Scheduling', 'Activity selection, merge intervals, jump game, and task scheduler priority queues.', 8, 60),
    ('51000000-0000-0000-0000-000000000209', '30000000-0000-0000-0000-000000000002', 'Dynamic Programming Patterns (1D, 2D & Knapsack)', '0/1 Knapsack, LIS, LCS, edit distance, and state-compression transitions.', 9, 90)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 3: Git & Version Control (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000000304', '30000000-0000-0000-0000-000000000003', 'Remotes, Fetch vs Pull & Reflog Recovery', 'Tracking branches, upstream refs, fast-forward pulls, and recovering lost commits with reflog.', 4, 30),
    ('51000000-0000-0000-0000-000000000305', '30000000-0000-0000-0000-000000000003', 'Interactive Rebase, Squash & Commit Hygiene', 'Cleaning local commit graphs before PR review without rewriting shared main history.', 5, 45),
    ('51000000-0000-0000-0000-000000000306', '30000000-0000-0000-0000-000000000003', 'Tags, Semantic Versioning & Releases', 'Annotated tags, changelog generation, and hotfix release branching strategies.', 6, 30),
    ('51000000-0000-0000-0000-000000000307', '30000000-0000-0000-0000-000000000003', 'Git Hooks, .gitignore & Secret Prevention', 'Pre-commit linting hooks, ignoring build artifacts, and keeping credentials out of Git history.', 7, 30)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 4: SQL & Relational Databases (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000000404', '30000000-0000-0000-0000-000000000004', 'Subqueries, Correlated Queries & EXISTS vs IN', 'Comparing EXISTS, IN, and JOIN execution plans for semi-join placement SQL rounds.', 4, 60),
    ('51000000-0000-0000-0000-000000000405', '30000000-0000-0000-0000-000000000004', 'Advanced Window Functions & Running Metrics', 'LAG/LEAD, PARTITION BY frames, top-N per group, and moving averages in PostgreSQL.', 5, 60),
    ('51000000-0000-0000-0000-000000000406', '30000000-0000-0000-0000-000000000004', 'Composite Indexes, Covering Scans & EXPLAIN ANALYZE', 'Leftmost prefix rule, index-only scans, and diagnosing sequential scan bottlenecks.', 6, 60),
    ('51000000-0000-0000-0000-000000000407', '30000000-0000-0000-0000-000000000004', 'MVCC, Isolation Levels & Lock Contention', 'Dirty/non-repeatable/phantom reads, Read Committed vs Serializable, and SELECT FOR UPDATE.', 7, 60),
    ('51000000-0000-0000-0000-000000000408', '30000000-0000-0000-0000-000000000004', 'Partitioning, Views & Schema Migration Safety', 'Range/hash partitioning, materialized views, and zero-downtime column migrations.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 5: Operating Systems & Concurrency (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000000504', '30000000-0000-0000-0000-000000000005', 'CPU Scheduling Deep Dive & Starvation', 'FCFS, SJF, Round Robin quantum tuning, MLFQ, and turnaround/waiting calculations.', 4, 45),
    ('51000000-0000-0000-0000-000000000505', '30000000-0000-0000-0000-000000000005', 'Classic Concurrency Problems & Condition Variables', 'Producer-consumer bounded buffers, readers-writers, dining philosophers, and spurious wakeups.', 5, 60),
    ('51000000-0000-0000-0000-000000000506', '30000000-0000-0000-0000-000000000005', 'Bankers Algorithm & Resource Allocation Graphs', 'Coffman 4 deadlock conditions, safe sequence detection, and lock ordering conventions.', 6, 45),
    ('51000000-0000-0000-0000-000000000507', '30000000-0000-0000-0000-000000000005', 'Segmentation, Copy-on-Write & mmap', 'Multi-level page tables, fork() CoW semantics, and memory-mapped I/O tradeoffs.', 7, 45),
    ('51000000-0000-0000-0000-000000000508', '30000000-0000-0000-0000-000000000005', 'File Systems, Inodes & Disk I/O Scheduling', 'Inode structure, journaling vs log-structured FS, system calls, and user/kernel mode switch.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 6: Computer Networks & HTTP (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000000604', '30000000-0000-0000-0000-000000000006', 'OSI vs TCP/IP Layers & Packet Encapsulation', 'Framing, MAC/ARP, IP subnetting/CIDR masks, NAT traversal, and ICMP diagnostics.', 4, 45),
    ('51000000-0000-0000-0000-000000000605', '30000000-0000-0000-0000-000000000006', 'TCP Congestion Control, Flow Control & TIME_WAIT', 'Sliding window, slow start, AIMD, 4-way FIN teardown, and socket exhaustion.', 5, 45),
    ('51000000-0000-0000-0000-000000000606', '30000000-0000-0000-0000-000000000006', 'HTTP/1.1 Keep-Alive, HTTP/2 Multiplexing & HTTP/3 QUIC', 'Head-of-line blocking, HPACK header compression, and WebSockets vs SSE.', 6, 45),
    ('51000000-0000-0000-0000-000000000607', '30000000-0000-0000-0000-000000000006', 'CDNs, Caching Headers & Conditional Requests', 'Cache-Control, ETag, If-None-Match, edge invalidation, and stale-while-revalidate.', 7, 45),
    ('51000000-0000-0000-0000-000000000608', '30000000-0000-0000-0000-000000000006', 'What Happens When You Type a URL (Interview Walkthrough)', 'End-to-end trace: browser cache, DNS, TCP+TLS handshake, reverse proxy, and response rendering.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 7: Java Core & Collections (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000000704', '30000000-0000-0000-0000-000000000007', 'equals(), hashCode() Contract & Treeify Internals', 'HashMap bucket collisions, Java 8 red-black treeification, load factor, and Comparable vs Comparator.', 4, 60),
    ('51000000-0000-0000-0000-000000000705', '30000000-0000-0000-0000-000000000007', 'Records, Sealed Classes & Modern Java 21 Features', 'Pattern matching, switch expressions, text blocks, and immutable data carriers.', 5, 45),
    ('51000000-0000-0000-0000-000000000706', '30000000-0000-0000-0000-000000000007', 'Threads, Executors, CompletableFuture & Virtual Threads', 'Thread pools, happens-before volatile semantics, async pipelines, and Java 21 Project Loom.', 6, 75),
    ('51000000-0000-0000-0000-000000000707', '30000000-0000-0000-0000-000000000007', 'Garbage Collection Algorithms (G1GC & ZGC)', 'Young/old generations, stop-the-world pauses, WeakReference, and heap dump leak diagnosis.', 7, 45),
    ('51000000-0000-0000-0000-000000000708', '30000000-0000-0000-0000-000000000007', 'Checked vs Unchecked Exceptions & Try-With-Resources', 'AutoCloseable deterministic cleanup, custom domain exceptions, and stack-trace hygiene.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 8: Spring Boot & REST APIs (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000000804', '30000000-0000-0000-0000-000000000008', 'JPA N+1 Query Problem, JOIN FETCH & Projections', 'Lazy vs eager traps, open-in-view=false best practices, and DTO projections.', 4, 60),
    ('51000000-0000-0000-0000-000000000805', '30000000-0000-0000-0000-000000000008', 'Transaction Propagation, Rollback Rules & Locking', '@Transactional proxy boundaries, self-invocation pitfalls, and optimistic @Version locking.', 5, 60),
    ('51000000-0000-0000-0000-000000000806', '30000000-0000-0000-0000-000000000008', 'RestClient, Timeouts, Retries & External API Resilience', 'Configuring connect/read timeouts, exponential backoff, and structured fallback responses.', 6, 45),
    ('51000000-0000-0000-0000-000000000807', '30000000-0000-0000-0000-000000000008', 'Pagination, Sorting & OpenAPI / Swagger Contracts', 'Pageable slices, deterministic sorting, custom filters, and documented REST schemas.', 7, 45),
    ('51000000-0000-0000-0000-000000000808', '30000000-0000-0000-0000-000000000008', 'Testing Spring Boot: Unit, Slice & MockMvc Integration', '@WebMvcTest vs @SpringBootTest, Mockito isolation, and Flyway test container verification.', 8, 60)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 9: Spring Security & JWT (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000000904', '30000000-0000-0000-0000-000000000009', 'Custom OncePerRequestFilter & SecurityContextLifecycle', 'Parsing Bearer headers safely, clearing context per request, and handling expired tokens cleanly.', 4, 45),
    ('51000000-0000-0000-0000-000000000905', '30000000-0000-0000-0000-000000000009', 'CSRF Origin Defense & Secure Cookie Attributes', 'Why stateless bearer endpoints pair with Origin/Referer guards on cookie refresh endpoints.', 5, 45),
    ('51000000-0000-0000-0000-000000000906', '30000000-0000-0000-0000-000000000009', 'Rate Limiting, Brute-Force Protection & Audit Trails', 'Sliding-window counters per IP/user, 429 Retry-After headers, and immutable security logs.', 6, 45),
    ('51000000-0000-0000-0000-000000000907', '30000000-0000-0000-0000-000000000009', 'OAuth2 / OIDC Concepts & Passwordless Flows', 'Authorization code + PKCE, ID vs access tokens, and short-lived verification links.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 10: Linux & Shell Scripting (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001004', '30000000-0000-0000-0000-000000000010', 'Text Processing Mastery: sed, awk, jq & xargs', 'Parsing nginx/application logs cleanly with pipelines without loading huge files into memory.', 4, 45),
    ('51000000-0000-0000-0000-000000001005', '30000000-0000-0000-0000-000000000010', 'SSH Keys, SCP, Port Forwarding & Firewalls', 'Ed25519 key pairs, ssh-agent, local/remote tunnels, and ufw/iptables basics.', 5, 45),
    ('51000000-0000-0000-0000-000000001006', '30000000-0000-0000-0000-000000000010', 'Systemd Services, Env Files & Boot Targets', 'Writing unit files, Restart=always policies, memory quotas, and journald log inspection.', 6, 45),
    ('51000000-0000-0000-0000-000000001007', '30000000-0000-0000-0000-000000000010', 'Defensive Bash Scripts (set -euo pipefail)', 'Quoting paths with spaces, trap cleanup handlers, and idempotent automation checks.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 11: Docker & Containers (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001104', '30000000-0000-0000-0000-000000000011', 'Linux Namespaces, cgroups & UnionFS Internals', 'How containers isolate PID/network/mount namespaces without full hypervisor overhead.', 4, 45),
    ('51000000-0000-0000-0000-000000001105', '30000000-0000-0000-0000-000000000011', 'BuildKit Cache Mounts & Distroless Images', 'Reducing image attack surface from 800MB to <80MB and speeding up Maven/npm CI builds.', 5, 45),
    ('51000000-0000-0000-0000-000000001106', '30000000-0000-0000-0000-000000000011', 'Container Networking, DNS & Bind vs Named Volumes', 'Service discovery across Compose networks, host port mapping, and database persistence.', 6, 45),
    ('51000000-0000-0000-0000-000000001107', '30000000-0000-0000-0000-000000000011', 'Graceful Shutdown (SIGTERM) & Entrypoint Design', 'Exec form vs shell form CMD/ENTRYPOINT so JVM/Node apps handle SIGTERM cleanly.', 7, 30)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 12: Python for Data & Automation (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001204', '30000000-0000-0000-0000-000000000012', 'Memory Model, Mutability, GIL & Asyncio', 'Pass-by-object-reference, shallow vs deep copy, GIL tradeoffs, and async HTTP I/O.', 4, 45),
    ('51000000-0000-0000-0000-000000001205', '30000000-0000-0000-0000-000000000012', 'Decorators, Context Managers & Dataclasses', 'Writing clean @contextmanager wrappers, Pydantic validation models, and type hints.', 5, 45),
    ('51000000-0000-0000-0000-000000001206', '30000000-0000-0000-0000-000000000012', 'Linear Algebra in NumPy: Dot Products & Norms', 'Cosine similarity, matrix multiplication, SVD intuition, and avoiding Python loops.', 6, 60),
    ('51000000-0000-0000-0000-000000001207', '30000000-0000-0000-0000-000000000012', 'Advanced Pandas: Reshaping, Pivot & Memory Optimization', 'Categorical dtypes, .loc vs .iloc, vectorizing string ops, and handling Parquet files.', 7, 60),
    ('51000000-0000-0000-0000-000000001208', '30000000-0000-0000-0000-000000000012', 'Testing & Automation with Pytest & FastAPI Scripts', 'Fixtures, parametrization, mocking API calls, and CLI scripting with argparse.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 13: Statistics & Probability (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001304', '30000000-0000-0000-0000-000000000013', 'Central Limit Theorem & Sampling Bias', 'Why sample means converge to normal, selection/survivorship bias, and bootstrap resampling.', 4, 45),
    ('51000000-0000-0000-0000-000000001305', '30000000-0000-0000-0000-000000000013', 'Correlation vs Causation & Confounding Variables', 'Pearson vs Spearman rank correlation, Simpson paradox, and collinearity diagnostics.', 5, 45),
    ('51000000-0000-0000-0000-000000001306', '30000000-0000-0000-0000-000000000013', 'Maximum Likelihood Estimation (MLE) & MAP', 'Deriving log-likelihood objectives for Gaussian, Bernoulli, and logistic regression models.', 6, 60),
    ('51000000-0000-0000-0000-000000001307', '30000000-0000-0000-0000-000000000013', 'Information Theory: Entropy, Cross-Entropy & KL Divergence', 'Connecting Shannon entropy to decision tree splits and neural network loss functions.', 7, 60),
    ('51000000-0000-0000-0000-000000001308', '30000000-0000-0000-0000-000000000013', 'Experimental Design, Sample Size & Multiple Testing', 'MDE, Bonferroni correction, Type I/II errors, and avoiding p-hacking in A/B tests.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 14: Machine Learning Foundations (existing 1..3 + new 4..9 = 9 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001404', '30000000-0000-0000-0000-000000000014', 'Bias-Variance Tradeoff & Learning Curves', 'Diagnosing underfitting vs overfitting cleanly from train/validation error gaps.', 4, 45),
    ('51000000-0000-0000-0000-000000001405', '30000000-0000-0000-0000-000000000014', 'Support Vector Machines, Margins & Kernel Trick', 'Soft-margin hinge loss, RBF kernels, and high-dimensional separation geometry.', 5, 60),
    ('51000000-0000-0000-0000-000000001406', '30000000-0000-0000-0000-000000000014', 'XGBoost, LightGBM & CatBoost Deep Dive', 'Second-order gradients, shrinkage, column subsampling, and handling missing categorical values.', 6, 75),
    ('51000000-0000-0000-0000-000000001407', '30000000-0000-0000-0000-000000000014', 'Unsupervised Learning: K-Means, DBSCAN & PCA', 'Elbow/silhouette scores, density clustering for outliers, and PCA variance retention.', 7, 60),
    ('51000000-0000-0000-0000-000000001408', '30000000-0000-0000-0000-000000000014', 'Handling Imbalanced Datasets & PR-AUC vs ROC-AUC', 'Class weights, focal loss, threshold tuning, and avoiding synthetic data leakage.', 8, 60),
    ('51000000-0000-0000-0000-000000001409', '30000000-0000-0000-0000-000000000014', 'Scikit-Learn Pipelines & Data Leakage Audit', 'Wrapping StandardScaler/OneHotEncoder strictly inside CV folds using Pipeline.', 9, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 15: Deep Learning & Neural Networks (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001504', '30000000-0000-0000-0000-000000000015', 'PyTorch Tensors, Autograd & Training Loops', 'Computation graphs, zero_grad(), mixed precision (AMP), and DataLoader bottlenecks.', 4, 60),
    ('51000000-0000-0000-0000-000000001505', '30000000-0000-0000-0000-000000000015', 'Normalization, Residual Connections & Gradient Flow', 'BatchNorm vs LayerNorm vs RMSNorm, ResNet skip connections, and gradient clipping.', 5, 60),
    ('51000000-0000-0000-0000-000000001506', '30000000-0000-0000-0000-000000000015', 'Tokenization (BPE), Word Embeddings & Cross-Entropy', 'Subword vocabularies, embedding lookups, and causal next-token language modeling loss.', 6, 60),
    ('51000000-0000-0000-0000-000000001507', '30000000-0000-0000-0000-000000000015', 'Parameter-Efficient Fine-Tuning: LoRA & QLoRA', 'Low-rank adapter matrices, 4-bit quantization, and memory math for consumer GPUs.', 7, 60),
    ('51000000-0000-0000-0000-000000001508', '30000000-0000-0000-0000-000000000015', 'Vision & Multimodal Foundations (ViT & CLIP)', 'Patch embeddings, contrastive pretraining, and embedding alignment across text/images.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 16: LLM Engineering & RAG (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001604', '30000000-0000-0000-0000-000000000016', 'Chunking Strategies & Overlap Tuning', 'Semantic/markdown-aware splitting, token budgets, metadata filtering, and parent-child chunks.', 4, 45),
    ('51000000-0000-0000-0000-000000001605', '30000000-0000-0000-0000-000000000016', 'Hybrid Search (BM25 + Dense Vectors) & Reranking', 'Reciprocal Rank Fusion (RRF), cross-encoder rerankers, and similarity threshold tuning.', 5, 60),
    ('51000000-0000-0000-0000-000000001606', '30000000-0000-0000-0000-000000000016', 'Tool Calling, Function Schemas & Agent Loops', 'Deterministic JSON tool invocations, retry repair passes, and bounded execution state.', 6, 60),
    ('51000000-0000-0000-0000-000000001607', '30000000-0000-0000-0000-000000000016', 'Prompt Injection Defense & PII Redaction', 'Delimiter isolation of untrusted user text, output sanitization, and API key boundaries.', 7, 45),
    ('51000000-0000-0000-0000-000000001608', '30000000-0000-0000-0000-000000000016', 'Latency, Caching & Token Cost Optimization', 'Streaming SSE responses, prompt caching, model routing (Flash vs Pro), and quota guards.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 17: Modern TypeScript & React (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001704', '30000000-0000-0000-0000-000000000017', 'Rendering Lifecycle, Reconciliation & Keys', 'Virtual DOM diffing, stable list keys, useMemo/useCallback tradeoff, and stale closures.', 4, 45),
    ('51000000-0000-0000-0000-000000001705', '30000000-0000-0000-0000-000000000017', 'Auth Token Lifecycle & Protected Routing', 'In-memory JWT storage, silent 401 refresh deduplication, and role-gated route wrappers.', 5, 60),
    ('51000000-0000-0000-0000-000000001706', '30000000-0000-0000-0000-000000000017', 'Accessibility (ARIA), Semantic HTML & Responsive UI', 'Keyboard navigation, dialog focus containment, form labels, and Tailwind layout tokens.', 6, 45),
    ('51000000-0000-0000-0000-000000001707', '30000000-0000-0000-0000-000000000017', 'Code Splitting, Vite Bundles & Web Performance', 'React.lazy route splitting, Core Web Vitals (LCP/INP/CLS), and debounced search.', 7, 45),
    ('51000000-0000-0000-0000-000000001708', '30000000-0000-0000-0000-000000000017', 'Testing with Vitest, Testing Library & Playwright', 'Query/user-event assertions, fetch isolation, and full-stack Chromium E2E checks.', 8, 60)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 18: Backend APIs & Persistence (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001804', '30000000-0000-0000-0000-000000000018', 'Idempotency Keys, Concurrency & Optimistic Locking', 'Preventing duplicate writes on retries and resolving concurrent edits safely.', 4, 45),
    ('51000000-0000-0000-0000-000000001805', '30000000-0000-0000-0000-000000000018', 'Caching Strategies with Redis (Cache-Aside & TTL)', 'Read-through invalidation, stampede mitigation, and sliding-window rate limiters.', 5, 60),
    ('51000000-0000-0000-0000-000000001806', '30000000-0000-0000-0000-000000000018', 'Secure File Uploads & Binary Streaming', 'Magic-byte inspection, UUID storage keys, path normalization, and private downloads.', 6, 45),
    ('51000000-0000-0000-0000-000000001807', '30000000-0000-0000-0000-000000000018', 'Structured Logging, Correlation IDs & Health Checks', 'MDC request IDs, non-leaking error payloads, and liveness/readiness probes.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 19: Data Wrangling & Exploratory Analysis (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000001904', '30000000-0000-0000-0000-000000000019', 'Missingness Mechanisms (MCAR, MAR, MNAR) & Imputation', 'Choosing median, KNN, or indicator-flag imputation without distorting target distributions.', 4, 45),
    ('51000000-0000-0000-0000-000000001905', '30000000-0000-0000-0000-000000000019', 'Date-Time, Text & Semi-Structured JSON Normalization', 'Timezone alignment, regex extraction, flattening nested API payloads cleanly.', 5, 45),
    ('51000000-0000-0000-0000-000000001906', '30000000-0000-0000-0000-000000000019', 'Skewness, Power Transforms & Outlier Bounds', 'IQR vs Z-score vs Isolation Forest, log/Box-Cox transforms, and winsorization.', 6, 45),
    ('51000000-0000-0000-0000-000000001907', '30000000-0000-0000-0000-000000000019', 'Reproducible EDA Notebooks & Data Quality Assertions', 'Schema checks, null-rate thresholds, and summarizing insights cleanly for stakeholders.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 20: Applied Predictive Modeling (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000002004', '30000000-0000-0000-0000-000000000020', 'Time-Series Splitting & Temporal Feature Engineering', 'Rolling lags, expanding windows, TimeSeriesSplit, and preventing look-ahead leakage.', 4, 60),
    ('51000000-0000-0000-0000-000000002005', '30000000-0000-0000-0000-000000000020', 'Bayesian Optimization with Optuna & Pruning', 'Efficient search spaces, early stopping unpromising trials, and logging experiments.', 5, 60),
    ('51000000-0000-0000-0000-000000002006', '30000000-0000-0000-0000-000000000020', 'Global & Local Explainability (SHAP & Permutation)', 'Interpreting tree feature attributions, partial dependence plots, and sanity-checking bias.', 6, 60),
    ('51000000-0000-0000-0000-000000002007', '30000000-0000-0000-0000-000000000020', 'Business Cost Matrices & Expected Value Decisions', 'Translating confusion matrices into ROI thresholds and segment-level slice audits.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 21: Spreadsheets & BI Dashboards (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000002104', '30000000-0000-0000-0000-000000000021', 'Power Query ETL & Automated Data Refresh', 'Unpivoting wide sheets, merging sources cleanly, and type-safe query steps.', 4, 45),
    ('51000000-0000-0000-0000-000000002105', '30000000-0000-0000-0000-000000000021', 'DAX Filter Context, CALCULATE & Time Intelligence', 'YoY, MoM, running totals, and avoiding circular filter ambiguity.', 5, 60),
    ('51000000-0000-0000-0000-000000002106', '30000000-0000-0000-0000-000000000021', 'Row-Level Security (RLS) & Performance Tuning', 'Minimizing high-cardinality columns and optimizing DirectQuery vs Import modes.', 6, 45),
    ('51000000-0000-0000-0000-000000002107', '30000000-0000-0000-0000-000000000021', 'Case Study: End-to-End Sales & Operations Dashboard', 'Designing actionable executive KPIs with clear anomaly callouts and drill-through pages.', 7, 60)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 22: Analytics Storytelling & Metrics (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000002204', '30000000-0000-0000-0000-000000000022', 'Metric Trees & Root-Cause Diagnosis (RCA Interviews)', 'Decomposing revenue/engagement drops into internal bugs, seasonality, and funnel steps.', 4, 45),
    ('51000000-0000-0000-0000-000000002205', '30000000-0000-0000-0000-000000000022', 'North Star Metric & Counter-Metrics Design', 'Balancing growth goals against quality/spam guardrails to prevent metric gaming.', 5, 45),
    ('51000000-0000-0000-0000-000000002206', '30000000-0000-0000-0000-000000000022', 'SQL Business Case Drills (Marketplace & SaaS)', 'Calculating D7/D30 retention, take-rate cohorts, and marketplace liquidity bottlenecks.', 6, 60),
    ('51000000-0000-0000-0000-000000002207', '30000000-0000-0000-0000-000000000022', 'Executive Pyramid Communication & Recommendations', 'Leading with quantified impact, assumptions, and clear next experiments.', 7, 30)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 23: Security Fundamentals & Cryptography (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000002304', '30000000-0000-0000-0000-000000000023', 'Authenticated Encryption (AEAD), Nonces & HMAC', 'Why ECB is broken, why AES-GCM prevents tampering, and timing-safe HMAC checks.', 4, 45),
    ('51000000-0000-0000-0000-000000002305', '30000000-0000-0000-0000-000000000023', 'Key Management, Envelope Encryption & Secret Rotation', 'KMS hierarchy, key rotation without downtime, and zero-trust env secret hygiene.', 5, 45),
    ('51000000-0000-0000-0000-000000002306', '30000000-0000-0000-0000-000000000023', 'Network Defense: Firewalls, IDS/IPS & Zero Trust', 'Network segmentation, bastion hosts, TLS 1.3 cipher suites, and lateral movement defense.', 6, 45),
    ('51000000-0000-0000-0000-000000002307', '30000000-0000-0000-0000-000000000023', 'Incident Response Lifecycle & Forensics Basics', 'Detection, containment, eradication, preserving chain-of-custody logs, and post-mortems.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 24: Web App Security & OWASP Top 10 (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000002404', '30000000-0000-0000-0000-000000000024', 'JWT Attack Vectors & Signature Verification Flaws', 'None-algorithm rejection, key confusion, short expiry, and refresh family revocation.', 4, 60),
    ('51000000-0000-0000-0000-000000002405', '30000000-0000-0000-0000-000000000024', 'File Upload, XXE & Path Traversal Prevention', 'Magic-byte inspection, disabling XML external entities, and canonical path validation.', 5, 60),
    ('51000000-0000-0000-0000-000000002406', '30000000-0000-0000-0000-000000000024', 'Security Headers: HSTS, CSP & Referrer-Policy', 'Hardening HTTP responses cleanly against clickjacking, MIME sniffing, and inline scripts.', 6, 45),
    ('51000000-0000-0000-0000-000000002407', '30000000-0000-0000-0000-000000000024', 'Supply Chain Security (SCA, SAST & Dependency Audits)', 'Lockfile integrity, CVE triage, container scanning, and least-privilege CI tokens.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 25: CI/CD Pipelines & Automation (existing 1..3 + new 4..7 = 7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000002504', '30000000-0000-0000-0000-000000000025', 'Ephemeral Test Databases & Integration Gates', 'Running Flyway migrations and integration suites against PostgreSQL containers in CI.', 4, 45),
    ('51000000-0000-0000-0000-000000002505', '30000000-0000-0000-0000-000000000025', 'Environment Promotion & GitHub Environments Secrets', 'Separating dev/staging/prod credentials, manual approvals, and OIDC cloud federation.', 5, 45),
    ('51000000-0000-0000-0000-000000002506', '30000000-0000-0000-0000-000000000025', 'Backward-Compatible Database Rollouts (Expand/Contract)', 'Ensuring old app replicas stay healthy while Flyway adds columns cleanly.', 6, 45),
    ('51000000-0000-0000-0000-000000002507', '30000000-0000-0000-0000-000000000025', 'Playwright E2E Smoke Gates & Artifact Reporting', 'Verifying built production bundles automatically with trace retention on failure.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 26: Kubernetes & Cloud Infrastructure (existing 1..3 + new 4..8 = 8 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000002604', '30000000-0000-0000-0000-000000000026', 'ConfigMaps, Secrets, Requests/Limits & HPA Autoscaling', 'CPU/memory QoS classes, OOMKilled debugging, and HorizontalPodAutoscaler metrics.', 4, 60),
    ('51000000-0000-0000-0000-000000002605', '30000000-0000-0000-0000-000000000026', 'StatefulSets, PersistentVolumes & Managed Databases', 'Why stateless app pods differ from stateful storage and managed RDS/Cloud SQL backups.', 5, 45),
    ('51000000-0000-0000-0000-000000002606', '30000000-0000-0000-0000-000000000026', 'Cloud Storage, Load Balancers & TLS Termination', 'S3/GCS object permissions, ALB/NLB health probes, and private subnet routing.', 6, 45),
    ('51000000-0000-0000-0000-000000002607', '30000000-0000-0000-0000-000000000026', 'Terraform Modules, Remote State & Plan/Apply Workflows', 'Declarative infrastructure state locking, drift checks, and reusable VPC/cluster modules.', 7, 60),
    ('51000000-0000-0000-0000-000000002608', '30000000-0000-0000-0000-000000000026', 'Distributed Tracing, Incident Runbooks & Cost Controls', 'OpenTelemetry spans, p95/p99 latency budgets, and tagging cloud resources.', 8, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- Topic 27: MLOps, Experiment Tracking & Serving (7 subtopics)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), v.title, v.description, v.display_order, v.estimated_minutes, TRUE
FROM (VALUES
    ('51000000-0000-0000-0000-000000002701', '30000000-0000-0000-0000-000000000027', 'Experiment Tracking & Model Registry (MLflow / W&B)', 'Logging parameters, metrics, datasets hashes, and staging -> production promotion.', 1, 45),
    ('51000000-0000-0000-0000-000000002702', '30000000-0000-0000-0000-000000000027', 'FastAPI Inference Services & Pydantic Schemas', 'Validating tensor/feature payloads, batching requests, and async health checks.', 2, 60),
    ('51000000-0000-0000-0000-000000002703', '30000000-0000-0000-0000-000000000027', 'ONNX Runtime, Quantization & Latency Profiling', 'Exporting PyTorch/sklearn models, INT8/FP16 quantization tradeoffs, and p95 latency.', 3, 60),
    ('51000000-0000-0000-0000-000000002704', '30000000-0000-0000-0000-000000000027', 'Feature Stores & Online/Offline Parity', 'Preventing training-serving skew across batch historical features and live APIs.', 4, 45),
    ('51000000-0000-0000-0000-000000002705', '30000000-0000-0000-0000-000000000027', 'Data Drift, Concept Drift & PSI Alerting', 'Detecting distribution shifts (KS test / Population Stability Index) before accuracy drops.', 5, 45),
    ('51000000-0000-0000-0000-000000002706', '30000000-0000-0000-0000-000000000027', 'Shadow Deployments & Canary Rollbacks for ML', 'Comparing new model predictions live without impacting users prior to traffic shift.', 6, 45),
    ('51000000-0000-0000-0000-000000002707', '30000000-0000-0000-0000-000000000027', 'CI/CD for ML: Automated Data & Regression Tests', 'Validating model inference invariants, latency thresholds, and reproducible Docker builds.', 7, 45)
) AS v(id, topic_id, title, description, display_order, estimated_minutes)
WHERE NOT EXISTS (SELECT 1 FROM subtopics s WHERE s.id = CAST(v.id AS UUID) OR (s.topic_id = CAST(v.topic_id AS UUID) AND s.title = v.title));

-- 4. Seed Rich Curated Learning Resources Across All 27 Topics
-- Allowed types per V2 ck_resources_type: ARTICLE, VIDEO, DOCUMENTATION, PRACTICE, NOTES
INSERT INTO learning_resources (id, topic_id, subtopic_id, title, resource_type, url, difficulty, display_order, is_active)
SELECT CAST(v.id AS UUID), CAST(v.topic_id AS UUID), NULL, v.title, v.resource_type, v.url, v.difficulty, v.display_order, TRUE
FROM (VALUES
    -- Topic 1: Programming Fundamentals & OOP
    ('71000000-0000-0000-0000-000000000102', '30000000-0000-0000-0000-000000000001', 'CS50 & OOP Foundations Lecture Series (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=SiBw7os-_zI', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000000103', '30000000-0000-0000-0000-000000000001', 'SOLID & Composition Interview Notes', 'NOTES', 'https://refactoring.guru/design-patterns', 'INTERMEDIATE', 3),
    ('71000000-0000-0000-0000-000000000104', '30000000-0000-0000-0000-000000000001', 'Exercism Language OOP Tracks', 'PRACTICE', 'https://exercism.org/', 'BEGINNER', 4),

    -- Topic 2: DSA
    ('71000000-0000-0000-0000-000000000202', '30000000-0000-0000-0000-000000000002', 'MIT 6.006 Introduction to Algorithms (YouTube)', 'VIDEO', 'https://www.youtube.com/playlist?list=PLUl4u3cNGP63EdVPNLG3ToM6LaEUuStEY', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000000203', '30000000-0000-0000-0000-000000000002', 'NeetCode 150 Placement Roadmap', 'PRACTICE', 'https://neetcode.io/practice', 'INTERMEDIATE', 3),
    ('71000000-0000-0000-0000-000000000204', '30000000-0000-0000-0000-000000000002', 'CP-Algorithms Handbook', 'ARTICLE', 'https://cp-algorithms.com/', 'ADVANCED', 4),

    -- Topic 3: Git
    ('71000000-0000-0000-0000-000000000301', '30000000-0000-0000-0000-000000000003', 'Pro Git Official Book (PDF/Web)', 'DOCUMENTATION', 'https://git-scm.com/book/en/v2', 'BEGINNER', 1),
    ('71000000-0000-0000-0000-000000000302', '30000000-0000-0000-0000-000000000003', 'Learn Git Branching Interactive Sandbox', 'PRACTICE', 'https://learngitbranching.js.org/', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000000303', '30000000-0000-0000-0000-000000000003', 'Git Crash Course & Rebase Deep Dive (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=RGOj5yH7evk', 'BEGINNER', 3),

    -- Topic 4: SQL & Relational Databases
    ('71000000-0000-0000-0000-000000000402', '30000000-0000-0000-0000-000000000004', 'CMU 15-445 Intro to Database Systems (YouTube)', 'VIDEO', 'https://www.youtube.com/playlist?list=PLSE8ODhjZXjbohkNBWQs_otTrBTrjyohi', 'ADVANCED', 2),
    ('71000000-0000-0000-0000-000000000403', '30000000-0000-0000-0000-000000000004', 'SQLBolt & Window Function Drills', 'PRACTICE', 'https://sqlbolt.com/', 'BEGINNER', 3),
    ('71000000-0000-0000-0000-000000000404', '30000000-0000-0000-0000-000000000004', 'Use The Index, Luke! Indexing Guide', 'ARTICLE', 'https://use-the-index-luke.com/', 'INTERMEDIATE', 4),

    -- Topic 5: OS & Concurrency
    ('71000000-0000-0000-0000-000000000501', '30000000-0000-0000-0000-000000000005', 'OSTEP Free Operating Systems Textbook (PDF)', 'DOCUMENTATION', 'https://pages.cs.wisc.edu/~remzi/OSTEP/', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000000502', '30000000-0000-0000-0000-000000000005', 'Operating Systems Placement Revision (YouTube)', 'VIDEO', 'https://www.youtube.com/playlist?list=PLBlnK6fEyqRiVhbXDGLXDk_OQAeuVcp2O', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000000503', '30000000-0000-0000-0000-000000000005', 'LeetCode Concurrency Problem Set', 'PRACTICE', 'https://leetcode.com/problemset/concurrency/', 'INTERMEDIATE', 3),

    -- Topic 6: Computer Networks
    ('71000000-0000-0000-0000-000000000601', '30000000-0000-0000-0000-000000000006', 'MDN HTTP Overview & Security Semantics', 'DOCUMENTATION', 'https://developer.mozilla.org/en-US/docs/Web/HTTP/Overview', 'BEGINNER', 1),
    ('71000000-0000-0000-0000-000000000602', '30000000-0000-0000-0000-000000000006', 'Computer Networking Complete Course (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=IPvYjXCsTg8', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000000603', '30000000-0000-0000-0000-000000000006', 'High Performance Browser Networking Book', 'NOTES', 'https://hpbn.co/', 'ADVANCED', 3),

    -- Topic 7: Java Core & Collections
    ('71000000-0000-0000-0000-000000000701', '30000000-0000-0000-0000-000000000007', 'Official Java 21 API & Language Specs', 'DOCUMENTATION', 'https://docs.oracle.com/en/java/javase/21/', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000000702', '30000000-0000-0000-0000-000000000007', 'Java Collections & HashMap Internals (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=c3RVW3KGIIE', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000000703', '30000000-0000-0000-0000-000000000007', 'Baeldung Java Concurrency & Streams Exercises', 'PRACTICE', 'https://www.baeldung.com/java-streams', 'INTERMEDIATE', 3),

    -- Topic 8: Spring Boot & REST APIs
    ('71000000-0000-0000-0000-000000000802', '30000000-0000-0000-0000-000000000008', 'Spring Boot Masterclass & JPA Best Practices (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=9SGDpanrc8U', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000000803', '30000000-0000-0000-0000-000000000008', 'Spring Official Guides (REST + Data JPA)', 'PRACTICE', 'https://spring.io/guides', 'BEGINNER', 3),

    -- Topic 9: Spring Security & JWT
    ('71000000-0000-0000-0000-000000000901', '30000000-0000-0000-0000-000000000009', 'Spring Security Official Reference', 'DOCUMENTATION', 'https://docs.spring.io/spring-security/reference/', 'ADVANCED', 1),
    ('71000000-0000-0000-0000-000000000902', '30000000-0000-0000-0000-000000000009', 'Spring Security Architecture Explained (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=b9O9NI-RJ3o', 'INTERMEDIATE', 2),

    -- Topic 10: Linux & Shell Scripting
    ('71000000-0000-0000-0000-000000001001', '30000000-0000-0000-0000-000000000010', 'The Linux Command Line (Free PDF Book)', 'DOCUMENTATION', 'https://linuxcommand.org/tlcl.php', 'BEGINNER', 1),
    ('71000000-0000-0000-0000-000000001002', '30000000-0000-0000-0000-000000000010', 'OverTheWire Bandit Linux Wargames', 'PRACTICE', 'https://overthewire.org/wargames/bandit/', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000001003', '30000000-0000-0000-0000-000000000010', 'Linux & Bash Scripting Full Course (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=sWbUDq4S6Y8', 'BEGINNER', 3),

    -- Topic 11: Docker & Containers
    ('71000000-0000-0000-0000-000000001102', '30000000-0000-0000-0000-000000000011', 'Docker & Compose Full Tutorial (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=3c-iBn73dDE', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000001103', '30000000-0000-0000-0000-000000000011', 'Play With Docker Interactive Labs', 'PRACTICE', 'https://labs.play-with-docker.com/', 'INTERMEDIATE', 3),

    -- Topic 12: Python for Data & Automation
    ('71000000-0000-0000-0000-000000001201', '30000000-0000-0000-0000-000000000012', 'NumPy & Pandas Official User Guides', 'DOCUMENTATION', 'https://pandas.pydata.org/docs/user_guide/', 'BEGINNER', 1),
    ('71000000-0000-0000-0000-000000001202', '30000000-0000-0000-0000-000000000012', 'Python for Data Science Complete Course (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=LHBE6Q9XlzI', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000001203', '30000000-0000-0000-0000-000000000012', '100 NumPy Exercises Repository', 'PRACTICE', 'https://github.com/rougier/numpy-100', 'INTERMEDIATE', 3),

    -- Topic 13: Statistics & Probability
    ('71000000-0000-0000-0000-000000001301', '30000000-0000-0000-0000-000000000013', 'StatQuest Statistics Fundamentals (YouTube)', 'VIDEO', 'https://www.youtube.com/playlist?list=PLblh5JKOoLUK0FLuzwntyYI10UQFUhsY9', 'BEGINNER', 1),
    ('71000000-0000-0000-0000-000000001302', '30000000-0000-0000-0000-000000000013', 'Seeing Theory Interactive Probability', 'PRACTICE', 'https://seeing-theory.brown.edu/', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000001303', '30000000-0000-0000-0000-000000000013', 'Stanford CS229 Probability & LinAlg Notes (PDF)', 'DOCUMENTATION', 'https://cs229.stanford.edu/section/cs229-prob.pdf', 'INTERMEDIATE', 3),

    -- Topic 14: Machine Learning Foundations
    ('71000000-0000-0000-0000-000000001401', '30000000-0000-0000-0000-000000000014', 'Scikit-Learn Official User Guide', 'DOCUMENTATION', 'https://scikit-learn.org/stable/user_guide.html', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000001402', '30000000-0000-0000-0000-000000000014', 'Andrew Ng Machine Learning Specialization (YouTube)', 'VIDEO', 'https://www.youtube.com/playlist?list=PLkDaE6sCZn6FNC6YRfRQc_FbeQrF8BwGI', 'BEGINNER', 2),
    ('71000000-0000-0000-0000-000000001403', '30000000-0000-0000-0000-000000000014', 'Kaggle Intro & Intermediate ML Micro-Courses', 'PRACTICE', 'https://www.kaggle.com/learn', 'INTERMEDIATE', 3),
    ('71000000-0000-0000-0000-000000001404', '30000000-0000-0000-0000-000000000014', 'An Introduction to Statistical Learning (Free PDF)', 'NOTES', 'https://www.statlearning.com/', 'INTERMEDIATE', 4),

    -- Topic 15: Deep Learning & Neural Networks
    ('71000000-0000-0000-0000-000000001501', '30000000-0000-0000-0000-000000000015', 'Andrej Karpathy Zero to Hero Neural Networks (YouTube)', 'VIDEO', 'https://www.youtube.com/playlist?list=PLAqhIrjkxbuWI23v9cThsA9GvCAUhRvKZ', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000001502', '30000000-0000-0000-0000-000000000015', 'PyTorch Official Tutorials', 'DOCUMENTATION', 'https://pytorch.org/tutorials/', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000001503', '30000000-0000-0000-0000-000000000015', 'The Illustrated Transformer (Visual Guide)', 'ARTICLE', 'https://jalammar.github.io/illustrated-transformer/', 'ADVANCED', 3),

    -- Topic 16: LLM Engineering & RAG
    ('71000000-0000-0000-0000-000000001601', '30000000-0000-0000-0000-000000000016', 'Google Gemini API Structured Outputs & Embeddings Docs', 'DOCUMENTATION', 'https://ai.google.dev/gemini-api/docs', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000001602', '30000000-0000-0000-0000-000000000016', 'pgvector HNSW Indexing & Cosine Retrieval Guide', 'ARTICLE', 'https://github.com/pgvector/pgvector', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000001603', '30000000-0000-0000-0000-000000000016', 'Intro to LLMs & RAG Architecture (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=zjkBMFhNj_g', 'INTERMEDIATE', 3),

    -- Topic 17: Modern TypeScript & React
    ('71000000-0000-0000-0000-000000001701', '30000000-0000-0000-0000-000000000017', 'React Official Documentation (react.dev)', 'DOCUMENTATION', 'https://react.dev/learn', 'BEGINNER', 1),
    ('71000000-0000-0000-0000-000000001702', '30000000-0000-0000-0000-000000000017', 'TypeScript Handbook & Type Challenges', 'PRACTICE', 'https://github.com/type-challenges/type-challenges', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000001703', '30000000-0000-0000-0000-000000000017', 'TanStack Query Complete Walkthrough (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=novnyCaa7To', 'INTERMEDIATE', 3),

    -- Topic 18: Backend APIs & Persistence
    ('71000000-0000-0000-0000-000000001801', '30000000-0000-0000-0000-000000000018', 'Google API Design Guide', 'DOCUMENTATION', 'https://cloud.google.com/apis/design', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000001802', '30000000-0000-0000-0000-000000000018', 'Designing Data-Intensive Applications Summary Notes', 'NOTES', 'https://dataintensive.net/', 'ADVANCED', 2),

    -- Topic 19: Data Wrangling & EDA
    ('71000000-0000-0000-0000-000000001901', '30000000-0000-0000-0000-000000000019', 'Kaggle Data Cleaning & EDA Guide', 'PRACTICE', 'https://www.kaggle.com/learn/data-cleaning', 'BEGINNER', 1),
    ('71000000-0000-0000-0000-000000001902', '30000000-0000-0000-0000-000000000019', 'Seaborn Official Statistical Visualization Gallery', 'DOCUMENTATION', 'https://seaborn.pydata.org/examples/index.html', 'BEGINNER', 2),

    -- Topic 20: Applied Predictive Modeling
    ('71000000-0000-0000-0000-000000002001', '30000000-0000-0000-0000-000000000020', 'XGBoost & Feature Engineering Guide (Article)', 'ARTICLE', 'https://xgboost.readthedocs.io/en/stable/tutorials/model.html', 'ADVANCED', 1),
    ('71000000-0000-0000-0000-000000002002', '30000000-0000-0000-0000-000000000020', 'SHAP Explainable AI Documentation', 'DOCUMENTATION', 'https://shap.readthedocs.io/en/latest/', 'ADVANCED', 2),

    -- Topic 21: Spreadsheets & BI Dashboards
    ('71000000-0000-0000-0000-000000002101', '30000000-0000-0000-0000-000000000021', 'Microsoft Power BI Modeling & DAX Guide', 'DOCUMENTATION', 'https://learn.microsoft.com/en-us/power-bi/guidance/star-schema', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000002102', '30000000-0000-0000-0000-000000000021', 'Power BI Full Dashboard Project Tutorial (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=AGrl-H87pRU', 'BEGINNER', 2),

    -- Topic 22: Analytics Storytelling & Metrics
    ('71000000-0000-0000-0000-000000002201', '30000000-0000-0000-0000-000000000022', 'Trustworthy Online Controlled Experiments (Notes)', 'NOTES', 'https://experimentguide.com/', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000002202', '30000000-0000-0000-0000-000000000022', 'Mode SQL Business Analytics Case Studies', 'PRACTICE', 'https://mode.com/sql-tutorial/sql-business-analytics-training/', 'INTERMEDIATE', 2),

    -- Topic 23: Security Fundamentals & Cryptography
    ('71000000-0000-0000-0000-000000002301', '30000000-0000-0000-0000-000000000023', 'Stanford Boneh Applied Cryptography Course (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=2aHkqB2-46k', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000002302', '30000000-0000-0000-0000-000000000023', 'CryptoHack Interactive Cryptography Challenges', 'PRACTICE', 'https://cryptohack.org/', 'INTERMEDIATE', 2),

    -- Topic 24: OWASP Top 10
    ('71000000-0000-0000-0000-000000002402', '30000000-0000-0000-0000-000000000024', 'PortSwigger Web Security Academy Labs', 'PRACTICE', 'https://portswigger.net/web-security', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000002403', '30000000-0000-0000-0000-000000000024', 'OWASP Cheat Sheet Series', 'NOTES', 'https://cheatsheetseries.owasp.org/', 'ADVANCED', 3),

    -- Topic 25: CI/CD Pipelines & Automation
    ('71000000-0000-0000-0000-000000002501', '30000000-0000-0000-0000-000000000025', 'GitHub Actions Official Documentation', 'DOCUMENTATION', 'https://docs.github.com/en/actions', 'BEGINNER', 1),
    ('71000000-0000-0000-0000-000000002502', '30000000-0000-0000-0000-000000000025', 'GitHub Actions & Docker CI/CD Tutorial (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=R8_veQiYBjI', 'INTERMEDIATE', 2),

    -- Topic 26: Kubernetes & Cloud Infrastructure
    ('71000000-0000-0000-0000-000000002601', '30000000-0000-0000-0000-000000000026', 'Kubernetes Official Concepts Docs', 'DOCUMENTATION', 'https://kubernetes.io/docs/concepts/', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000002602', '30000000-0000-0000-0000-000000000026', 'TechWorld with Nana Kubernetes Complete Course (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=X48VuDVv0do', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000002603', '30000000-0000-0000-0000-000000000026', 'KillerCoda Kubernetes Practice Scenarios', 'PRACTICE', 'https://killercoda.com/areas/kubernetes', 'INTERMEDIATE', 3),

    -- Topic 27: MLOps, Experiment Tracking & Serving
    ('71000000-0000-0000-0000-000000002701', '30000000-0000-0000-0000-000000000027', 'Made With ML End-to-End MLOps Curriculum', 'DOCUMENTATION', 'https://madewithml.com/', 'INTERMEDIATE', 1),
    ('71000000-0000-0000-0000-000000002702', '30000000-0000-0000-0000-000000000027', 'FastAPI + Docker ML Serving Walkthrough (YouTube)', 'VIDEO', 'https://www.youtube.com/watch?v=tLJJB_kA5i4', 'INTERMEDIATE', 2),
    ('71000000-0000-0000-0000-000000002703', '30000000-0000-0000-0000-000000000027', 'Evidently AI Data Drift & ML Monitoring Tutorials', 'PRACTICE', 'https://www.evidentlyai.com/ml-system-design', 'ADVANCED', 3)
) AS v(id, topic_id, title, resource_type, url, difficulty, display_order)
WHERE NOT EXISTS (SELECT 1 FROM learning_resources r WHERE r.id = CAST(v.id AS UUID));
