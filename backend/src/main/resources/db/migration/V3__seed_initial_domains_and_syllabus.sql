-- =====================================================================
-- PlacementCopilot - Flyway Migration V3
-- Seed Initial Published Syllabus v1.0.0, 8 Domains, Canonical Shared
-- Topics, Subtopics (strictly 2 levels), DAG Prerequisites, Resources
-- =====================================================================

-- 1. Syllabus Version v1.0.0 (PUBLISHED)
INSERT INTO syllabus_versions (id, version_code, title, description, status, published_at)
VALUES (
    '10000000-0000-0000-0000-000000000001',
    'v1.0.0',
    'PlacementCopilot Core Curriculum 2026',
    'Initial published placement curriculum with Common Foundation and 7 career tracks.',
    'PUBLISHED',
    CURRENT_TIMESTAMP
);

-- 2. Eight Core Domains
INSERT INTO domains (id, slug, name, description, is_mandatory, default_readiness_weight, display_order, is_active) VALUES
('20000000-0000-0000-0000-000000000001', 'common-foundation', 'Common Foundation', 'Core CS, OOP, DSA, SQL, Git, OS, and Networking shared across every placement track.', TRUE, 1.00, 1, TRUE),
('20000000-0000-0000-0000-000000000002', 'java-backend-development', 'Java Backend Development', 'Enterprise Java, Spring Boot, JPA, security, APIs, and containerized microservices.', FALSE, 1.25, 2, TRUE),
('20000000-0000-0000-0000-000000000003', 'ai-ml-engineering', 'AI/ML Engineering', 'Python, statistics, supervised learning, deep learning, and production LLM systems.', FALSE, 1.25, 3, TRUE),
('20000000-0000-0000-0000-000000000004', 'full-stack-development', 'Full Stack Development', 'Modern TypeScript, React frontends, REST backends, relational databases, and deployment.', FALSE, 1.25, 4, TRUE),
('20000000-0000-0000-0000-000000000005', 'data-science', 'Data Science', 'Statistical modeling, Python data pipelines, exploratory analysis, and ML experimentation.', FALSE, 1.25, 5, TRUE),
('20000000-0000-0000-0000-000000000006', 'data-analytics', 'Data Analytics', 'SQL analytics, probability, BI dashboards, KPI design, and business storytelling.', FALSE, 1.25, 6, TRUE),
('20000000-0000-0000-0000-000000000007', 'cybersecurity', 'Cybersecurity', 'Network defense, OS internals, cryptography, and OWASP application security.', FALSE, 1.25, 7, TRUE),
('20000000-0000-0000-0000-000000000008', 'cloud-devops', 'Cloud & DevOps', 'Linux automation, containerization, CI/CD pipelines, Kubernetes, and cloud architecture.', FALSE, 1.25, 8, TRUE);

-- 3. Canonical Main Topics (Never duplicated across domains)
INSERT INTO topics (id, slug, title, description, weight, estimated_hours, difficulty, is_active) VALUES
('30000000-0000-0000-0000-000000000001', 'programming-fundamentals-oop', 'Programming Fundamentals & OOP', 'Core control flow, functions, and Object-Oriented Programming principles.', 12.00, 10.00, 'BEGINNER', TRUE),
('30000000-0000-0000-0000-000000000002', 'data-structures-algorithms', 'Data Structures & Algorithms', 'Arrays, linked lists, trees, graphs, hashing, and complexity analysis.', 18.00, 24.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000003', 'git-version-control', 'Git & Version Control', 'Branching, merging, rebasing, pull requests, and clean commit workflows.', 6.00, 4.00, 'BEGINNER', TRUE),
('30000000-0000-0000-0000-000000000004', 'sql-relational-databases', 'SQL & Relational Databases', 'Schema normalization, joins, indexing, transactions, and query tuning.', 12.00, 12.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000005', 'operating-systems-concurrency', 'Operating Systems & Concurrency', 'Processes, threads, scheduling, deadlocks, memory management, and locks.', 10.00, 10.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000006', 'computer-networks-http', 'Computer Networks & HTTP', 'OSI/TCP-IP, DNS, TLS, HTTP semantics, and REST fundamentals.', 10.00, 8.00, 'BEGINNER', TRUE),
('30000000-0000-0000-0000-000000000007', 'java-core-collections', 'Java Core & Collections', 'JVM memory model, generics, Collections framework, Streams, and exceptions.', 14.00, 14.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000008', 'spring-boot-rest-apis', 'Spring Boot & REST APIs', 'Dependency injection, Spring MVC, Spring Data JPA, validation, and Flyway.', 16.00, 18.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000009', 'spring-security-jwt', 'Spring Security & JWT', 'Filter chains, BCrypt hashing, JWT tokens, RBAC, and CORS/CSRF defense.', 12.00, 12.00, 'ADVANCED', TRUE),
('30000000-0000-0000-0000-000000000010', 'linux-shell-scripting', 'Linux & Shell Scripting', 'Filesystem permissions, systemd, process diagnostics, and Bash automation.', 8.00, 8.00, 'BEGINNER', TRUE),
('30000000-0000-0000-0000-000000000011', 'docker-containers', 'Docker & Containers', 'Images, multi-stage builds, Compose networking, volumes, and health checks.', 10.00, 10.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000012', 'python-data-automation', 'Python for Data & Automation', 'Idiomatic Python, NumPy, Pandas data frames, and virtual environments.', 12.00, 12.00, 'BEGINNER', TRUE),
('30000000-0000-0000-0000-000000000013', 'statistics-probability', 'Statistics & Probability', 'Distributions, hypothesis testing, Bayes theorem, variance, and correlation.', 12.00, 12.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000014', 'machine-learning-foundations', 'Machine Learning Foundations', 'Regression, classification, tree ensembles, cross-validation, and feature engineering.', 16.00, 18.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000015', 'deep-learning-neural-nets', 'Deep Learning & Neural Networks', 'Backpropagation, CNNs, transformers, regularization, and PyTorch workflows.', 16.00, 20.00, 'ADVANCED', TRUE),
('30000000-0000-0000-0000-000000000016', 'llm-engineering-rag', 'LLM Engineering & RAG', 'Prompt engineering, structured JSON outputs, embeddings, and vector retrieval.', 14.00, 14.00, 'ADVANCED', TRUE),
('30000000-0000-0000-0000-000000000017', 'modern-typescript-react', 'Modern TypeScript & React', 'Type-safe React components, hooks, routing, TanStack Query, and form validation.', 16.00, 18.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000018', 'backend-apis-persistence', 'Backend APIs & Persistence', 'RESTful endpoint design, authentication flows, ORMs, and error handling.', 14.00, 14.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000019', 'data-wrangling-eda', 'Data Wrangling & Exploratory Analysis', 'Cleaning messy datasets, missing-value imputation, and visualization.', 14.00, 14.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000020', 'applied-predictive-modeling', 'Applied Predictive Modeling', 'Model selection, hyperparameter tuning, calibration, and error analysis.', 16.00, 18.00, 'ADVANCED', TRUE),
('30000000-0000-0000-0000-000000000021', 'bi-dashboards-spreadsheets', 'Spreadsheets & BI Dashboards', 'Pivot tables, Power BI / Tableau modeling, and executive KPI layouts.', 14.00, 14.00, 'BEGINNER', TRUE),
('30000000-0000-0000-0000-000000000022', 'analytics-storytelling-metrics', 'Analytics Storytelling & Metrics', 'Funnel metrics, cohort retention, A/B testing interpretation, and reporting.', 12.00, 10.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000023', 'security-cryptography-basics', 'Security Fundamentals & Cryptography', 'CIA triad, symmetric/asymmetric encryption, hashing, PKI, and TLS.', 14.00, 14.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000024', 'web-security-owasp', 'Web App Security & OWASP Top 10', 'Injection prevention, XSS, CSRF, SSRF, broken access control, and threat modeling.', 16.00, 16.00, 'ADVANCED', TRUE),
('30000000-0000-0000-0000-000000000025', 'cicd-pipelines-automation', 'CI/CD Pipelines & Automation', 'Automated build/test pipelines, artifact versioning, and zero-downtime rollouts.', 12.00, 12.00, 'INTERMEDIATE', TRUE),
('30000000-0000-0000-0000-000000000026', 'kubernetes-cloud-infra', 'Kubernetes & Cloud Infrastructure', 'Pods, services, ingress, IaC basics, observability, and cloud IAM.', 16.00, 18.00, 'ADVANCED', TRUE);

-- 4. Domain <-> Topic Mappings (Shared canonical topics linked across tracks without duplication)
INSERT INTO domain_topics (id, domain_id, topic_id, syllabus_version_id, display_order, is_core) VALUES
-- Common Foundation
('40000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 1, TRUE),
('40000000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', 2, TRUE),
('40000000-0000-0000-0000-000000000003', '20000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 3, TRUE),
('40000000-0000-0000-0000-000000000004', '20000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 4, TRUE),
('40000000-0000-0000-0000-000000000005', '20000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000001', 5, TRUE),
('40000000-0000-0000-0000-000000000006', '20000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000001', 6, TRUE),
-- Java Backend Development (reuses OOP, SQL, Networks, Docker)
('40000000-0000-0000-0000-000000000007', '20000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 1, TRUE),
('40000000-0000-0000-0000-000000000008', '20000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000007', '10000000-0000-0000-0000-000000000001', 2, TRUE),
('40000000-0000-0000-0000-000000000009', '20000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 3, TRUE),
('40000000-0000-0000-0000-000000000010', '20000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000008', '10000000-0000-0000-0000-000000000001', 4, TRUE),
('40000000-0000-0000-0000-000000000011', '20000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000009', '10000000-0000-0000-0000-000000000001', 5, TRUE),
('40000000-0000-0000-0000-000000000012', '20000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000011', '10000000-0000-0000-0000-000000000001', 6, FALSE),
-- AI/ML Engineering
('40000000-0000-0000-0000-000000000013', '20000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000012', '10000000-0000-0000-0000-000000000001', 1, TRUE),
('40000000-0000-0000-0000-000000000014', '20000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000013', '10000000-0000-0000-0000-000000000001', 2, TRUE),
('40000000-0000-0000-0000-000000000015', '20000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000014', '10000000-0000-0000-0000-000000000001', 3, TRUE),
('40000000-0000-0000-0000-000000000016', '20000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000015', '10000000-0000-0000-0000-000000000001', 4, TRUE),
('40000000-0000-0000-0000-000000000017', '20000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000016', '10000000-0000-0000-0000-000000000001', 5, TRUE),
-- Full Stack Development
('40000000-0000-0000-0000-000000000018', '20000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 1, TRUE),
('40000000-0000-0000-0000-000000000019', '20000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000017', '10000000-0000-0000-0000-000000000001', 2, TRUE),
('40000000-0000-0000-0000-000000000020', '20000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 3, TRUE),
('40000000-0000-0000-0000-000000000021', '20000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000018', '10000000-0000-0000-0000-000000000001', 4, TRUE),
('40000000-0000-0000-0000-000000000022', '20000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000011', '10000000-0000-0000-0000-000000000001', 5, FALSE),
-- Data Science
('40000000-0000-0000-0000-000000000023', '20000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000012', '10000000-0000-0000-0000-000000000001', 1, TRUE),
('40000000-0000-0000-0000-000000000024', '20000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000013', '10000000-0000-0000-0000-000000000001', 2, TRUE),
('40000000-0000-0000-0000-000000000025', '20000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 3, TRUE),
('40000000-0000-0000-0000-000000000026', '20000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000019', '10000000-0000-0000-0000-000000000001', 4, TRUE),
('40000000-0000-0000-0000-000000000027', '20000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000020', '10000000-0000-0000-0000-000000000001', 5, TRUE),
-- Data Analytics
('40000000-0000-0000-0000-000000000028', '20000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 1, TRUE),
('40000000-0000-0000-0000-000000000029', '20000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000013', '10000000-0000-0000-0000-000000000001', 2, TRUE),
('40000000-0000-0000-0000-000000000030', '20000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000012', '10000000-0000-0000-0000-000000000001', 3, TRUE),
('40000000-0000-0000-0000-000000000031', '20000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000021', '10000000-0000-0000-0000-000000000001', 4, TRUE),
('40000000-0000-0000-0000-000000000032', '20000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000022', '10000000-0000-0000-0000-000000000001', 5, TRUE),
-- Cybersecurity
('40000000-0000-0000-0000-000000000033', '20000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000001', 1, TRUE),
('40000000-0000-0000-0000-000000000034', '20000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000010', '10000000-0000-0000-0000-000000000001', 2, TRUE),
('40000000-0000-0000-0000-000000000035', '20000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000001', 3, TRUE),
('40000000-0000-0000-0000-000000000036', '20000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000023', '10000000-0000-0000-0000-000000000001', 4, TRUE),
('40000000-0000-0000-0000-000000000037', '20000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000024', '10000000-0000-0000-0000-000000000001', 5, TRUE),
-- Cloud & DevOps
('40000000-0000-0000-0000-000000000038', '20000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000010', '10000000-0000-0000-0000-000000000001', 1, TRUE),
('40000000-0000-0000-0000-000000000039', '20000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000001', 2, TRUE),
('40000000-0000-0000-0000-000000000040', '20000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000011', '10000000-0000-0000-0000-000000000001', 3, TRUE),
('40000000-0000-0000-0000-000000000041', '20000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000025', '10000000-0000-0000-0000-000000000001', 4, TRUE),
('40000000-0000-0000-0000-000000000042', '20000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000026', '10000000-0000-0000-0000-000000000001', 5, TRUE);

-- 5. Subtopics (Strict Level 2 under Main Topics — >= 3 subtopics per topic)
INSERT INTO subtopics (id, topic_id, title, description, display_order, estimated_minutes, is_active) VALUES
-- Topic 1: Programming Fundamentals & OOP
('50000000-0000-0000-0000-000000000101', '30000000-0000-0000-0000-000000000001', 'Loops & Control Flow', 'For, while, do-while loops, nested iteration, and recursion basics.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000000102', '30000000-0000-0000-0000-000000000001', 'Classes, Objects & Encapsulation', 'Constructors, access modifiers, immutability, and state encapsulation.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000000103', '30000000-0000-0000-0000-000000000001', 'Inheritance & Polymorphism', 'Method overriding, dynamic dispatch, interfaces, and composition vs inheritance.', 3, 60, TRUE),
('50000000-0000-0000-0000-000000000104', '30000000-0000-0000-0000-000000000001', 'Abstraction & SOLID Basics', 'Abstract classes, contracts, and single-responsibility design.', 4, 45, TRUE),
-- Topic 2: Data Structures & Algorithms
('50000000-0000-0000-0000-000000000201', '30000000-0000-0000-0000-000000000002', 'Complexity Analysis & Arrays', 'Big-O time/space, two pointers, sliding window, and prefix sums.', 1, 60, TRUE),
('50000000-0000-0000-0000-000000000202', '30000000-0000-0000-0000-000000000002', 'Linked Lists, Stacks & Queues', 'Pointer manipulation, monotonic stacks, and BFS queues.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000000203', '30000000-0000-0000-0000-000000000002', 'Trees, Heaps & Hashing', 'Binary trees, BSTs, priority queues, and hash table collision handling.', 3, 90, TRUE),
('50000000-0000-0000-0000-000000000204', '30000000-0000-0000-0000-000000000002', 'Graphs & Dynamic Programming', 'BFS/DFS, topological sort, shortest paths, and memoization.', 4, 90, TRUE),
-- Topic 3: Git & Version Control
('50000000-0000-0000-0000-000000000301', '30000000-0000-0000-0000-000000000003', 'Commits, Staging & Diffs', 'Working tree, index, meaningful commits, and history inspection.', 1, 30, TRUE),
('50000000-0000-0000-0000-000000000302', '30000000-0000-0000-0000-000000000003', 'Branching, Merging & Rebasing', 'Feature branches, conflict resolution, and interactive rebase.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000000303', '30000000-0000-0000-0000-000000000003', 'Pull Requests & Code Review', 'Collaborative workflows, stash, cherry-pick, and bisect.', 3, 30, TRUE),
-- Topic 4: SQL & Relational Databases
('50000000-0000-0000-0000-000000000401', '30000000-0000-0000-0000-000000000004', 'Relational Modeling & Keys', 'Primary/foreign keys, normalization (1NF-3NF), and constraints.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000000402', '30000000-0000-0000-0000-000000000004', 'Joins, Aggregations & Window Functions', 'INNER/LEFT joins, GROUP BY, CTEs, and ROW_NUMBER/RANK.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000000403', '30000000-0000-0000-0000-000000000004', 'Indexes, ACID & Transactions', 'B-tree indexes, EXPLAIN plans, isolation levels, and deadlocks.', 3, 60, TRUE),
-- Topic 5: Operating Systems & Concurrency
('50000000-0000-0000-0000-000000000501', '30000000-0000-0000-0000-000000000005', 'Processes, Threads & Scheduling', 'Context switching, CPU scheduling algorithms, and IPC.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000000502', '30000000-0000-0000-0000-000000000005', 'Synchronization & Deadlocks', 'Mutexes, semaphores, race conditions, and deadlock prevention.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000000503', '30000000-0000-0000-0000-000000000005', 'Virtual Memory & Paging', 'Page tables, TLB, page replacement, and thrashing.', 3, 45, TRUE),
-- Topic 6: Computer Networks & HTTP
('50000000-0000-0000-0000-000000000601', '30000000-0000-0000-0000-000000000006', 'TCP/IP, UDP & DNS Resolution', '3-way handshake, congestion control, ports, and DNS lookup chain.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000000602', '30000000-0000-0000-0000-000000000006', 'HTTP Methods, Status Codes & Cookies', 'Idempotency, caching headers, CORS, and HttpOnly cookies.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000000603', '30000000-0000-0000-0000-000000000006', 'HTTPS, TLS Handshake & Load Balancing', 'Certificates, L4 vs L7 proxies, and reverse proxies.', 3, 45, TRUE),
-- Topic 7: Java Core & Collections
('50000000-0000-0000-0000-000000000701', '30000000-0000-0000-0000-000000000007', 'JVM Architecture & Memory Model', 'Heap, stack, metaspace, GC fundamentals, and immutability.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000000702', '30000000-0000-0000-0000-000000000007', 'Collections Framework Internals', 'ArrayList, LinkedList, HashMap hashing, and ConcurrentHashMap.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000000703', '30000000-0000-0000-0000-000000000007', 'Generics, Streams & Optional', 'Bounded type parameters, functional pipelines, and null safety.', 3, 60, TRUE),
-- Topic 8: Spring Boot & REST APIs
('50000000-0000-0000-0000-000000000801', '30000000-0000-0000-0000-000000000008', 'IoC Container & Bean Lifecycle', 'Constructor injection, configuration properties, and profiles.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000000802', '30000000-0000-0000-0000-000000000008', 'Controllers, DTOs & Bean Validation', 'REST mapping, @Valid DTOs, and @RestControllerAdvice error handling.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000000803', '30000000-0000-0000-0000-000000000008', 'Spring Data JPA & Flyway Migrations', 'Entity mapping, N+1 prevention, transactions, and schema versioning.', 3, 60, TRUE),
-- Topic 9: Spring Security & JWT
('50000000-0000-0000-0000-000000000901', '30000000-0000-0000-0000-000000000009', 'SecurityFilterChain & BCrypt', 'Stateless filter chains, password hashing, and custom auth entry points.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000000902', '30000000-0000-0000-0000-000000000009', 'JWT Access & Refresh Token Rotation', 'Signed claims, JTI revocation, HttpOnly cookies, and reuse detection.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000000903', '30000000-0000-0000-0000-000000000009', 'RBAC & Method Security', '@PreAuthorize guards, CORS allowlists, and IDOR prevention.', 3, 45, TRUE),
-- Topic 10: Linux & Shell Scripting
('50000000-0000-0000-0000-000000001001', '30000000-0000-0000-0000-000000000010', 'Permissions, Users & Filesystem', 'chmod/chown, symlinks, pipes, and standard streams.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000001002', '30000000-0000-0000-0000-000000000010', 'Process & Network Diagnostics', 'ps, top, ss/netstat, journalctl, and grep/awk log filtering.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000001003', '30000000-0000-0000-0000-000000000010', 'Bash Scripting Automation', 'Variables, exit codes, loops, and cron automation.', 3, 45, TRUE),
-- Topic 11: Docker & Containers
('50000000-0000-0000-0000-000000001101', '30000000-0000-0000-0000-000000000011', 'Images, Layers & Multi-Stage Dockerfiles', 'Layer caching, non-root users, and minimal JRE/Alpine images.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000001102', '30000000-0000-0000-0000-000000000011', 'Docker Compose & Service Healthchecks', 'Bridge networks, persistent volumes, and depends_on healthy conditions.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000001103', '30000000-0000-0000-0000-000000000011', 'Container Debugging & Security', 'Logs, exec, resource limits, and secret hygiene.', 3, 45, TRUE),
-- Topic 12: Python for Data & Automation
('50000000-0000-0000-0000-000000001201', '30000000-0000-0000-0000-000000000012', 'Python Data Structures & Environments', 'Comprehensions, generators, typing, and venv/pip.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000001202', '30000000-0000-0000-0000-000000000012', 'NumPy Vectorization & Broadcasting', 'N-dimensional arrays, slicing, and matrix operations.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000001203', '30000000-0000-0000-0000-000000000012', 'Pandas DataFrames & GroupBy', 'Indexing, merges, aggregations, and time-series slicing.', 3, 60, TRUE),
-- Topic 13: Statistics & Probability
('50000000-0000-0000-0000-000000001301', '30000000-0000-0000-0000-000000000013', 'Descriptive Stats & Distributions', 'Mean, variance, normal/binomial/Poisson distributions.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000001302', '30000000-0000-0000-0000-000000000013', 'Conditional Probability & Bayes Theorem', 'Joint distributions, expectations, and Bayesian updating.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000001303', '30000000-0000-0000-0000-000000000013', 'Hypothesis Testing & Confidence Intervals', 'p-values, t-tests, chi-square, and statistical power.', 3, 60, TRUE),
-- Topic 14: Machine Learning Foundations
('50000000-0000-0000-0000-000000001401', '30000000-0000-0000-0000-000000000014', 'Linear & Logistic Regression', 'Gradient descent, regularization (L1/L2), and log-loss.', 1, 60, TRUE),
('50000000-0000-0000-0000-000000001402', '30000000-0000-0000-0000-000000000014', 'Trees, Random Forests & Gradient Boosting', 'Entropy, Gini, bagging vs boosting, and XGBoost concepts.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000001403', '30000000-0000-0000-0000-000000000014', 'Evaluation Metrics & Cross-Validation', 'ROC-AUC, precision/recall, F1, and leakage-free pipelines.', 3, 60, TRUE),
-- Topic 15: Deep Learning & Neural Networks
('50000000-0000-0000-0000-000000001501', '30000000-0000-0000-0000-000000000015', 'MLPs, Backpropagation & Optimizers', 'Activations, Adam, batch norm, and dropout.', 1, 60, TRUE),
('50000000-0000-0000-0000-000000001502', '30000000-0000-0000-0000-000000000015', 'CNNs & Sequence Models', 'Convolutions, pooling, RNNs, and transfer learning.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000001503', '30000000-0000-0000-0000-000000000015', 'Attention & Transformer Architecture', 'Self-attention, positional encoding, and fine-tuning.', 3, 60, TRUE),
-- Topic 16: LLM Engineering & RAG
('50000000-0000-0000-0000-000000001601', '30000000-0000-0000-0000-000000000016', 'Structured Prompts & JSON Schemas', 'Schema-constrained generation, validation, and injection defense.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000001602', '30000000-0000-0000-0000-000000000016', 'Embeddings & pgvector Retrieval', 'Chunking, cosine similarity, HNSW indexing, and hybrid filters.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000001603', '30000000-0000-0000-0000-000000000016', 'RAG Evaluation & Grounded Citations', 'Recall@K, hallucination checks, and attribution verification.', 3, 45, TRUE),
-- Topic 17: Modern TypeScript & React
('50000000-0000-0000-0000-000000001701', '30000000-0000-0000-0000-000000000017', 'TypeScript Type System & Generics', 'Discriminated unions, generics, and strict compiler checks.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000001702', '30000000-0000-0000-0000-000000000017', 'React Hooks, Router & State', 'Lifecycle correctness, protected routes, and clean component composition.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000001703', '30000000-0000-0000-0000-000000000017', 'TanStack Query & React Hook Form + Zod', 'Server cache invalidation, optimistic updates, and schema validation.', 3, 60, TRUE),
-- Topic 18: Backend APIs & Persistence
('50000000-0000-0000-0000-000000001801', '30000000-0000-0000-0000-000000000018', 'REST API Contracts & Versioning', 'Pagination, filtering, idempotency, and OpenAPI docs.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000001802', '30000000-0000-0000-0000-000000000018', 'Authentication & Session Security', 'JWT access tokens, HttpOnly refresh cookies, and RBAC.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000001803', '30000000-0000-0000-0000-000000000018', 'ORM Modeling & Migration Safety', 'Schema migrations, foreign-key integrity, and query performance.', 3, 45, TRUE),
-- Topic 19: Data Wrangling & EDA
('50000000-0000-0000-0000-000000001901', '30000000-0000-0000-0000-000000000019', 'Data Cleaning & Outlier Handling', 'Null strategies, deduplication, and type normalization.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000001902', '30000000-0000-0000-0000-000000000019', 'Univariate & Multivariate EDA', 'Distributions, correlation matrices, and feature diagnostics.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000001903', '30000000-0000-0000-0000-000000000019', 'Matplotlib & Seaborn Visual Analysis', 'Publication-quality charts and anomaly inspection.', 3, 45, TRUE),
-- Topic 20: Applied Predictive Modeling
('50000000-0000-0000-0000-000000002001', '30000000-0000-0000-0000-000000000020', 'Feature Engineering & Encoding', 'Target encoding, scaling, and domain-derived features.', 1, 60, TRUE),
('50000000-0000-0000-0000-000000002002', '30000000-0000-0000-0000-000000000020', 'Hyperparameter Tuning & Pipelines', 'Grid/Bayesian search and scikit-learn ColumnTransformer.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000002003', '30000000-0000-0000-0000-000000000020', 'Calibration & Error Analysis', 'Threshold tuning, SHAP explainability, and drift monitoring.', 3, 60, TRUE),
-- Topic 21: Spreadsheets & BI Dashboards
('50000000-0000-0000-0000-000000002101', '30000000-0000-0000-0000-000000000021', 'Advanced Spreadsheet Modeling', 'XLOOKUP, pivot tables, dynamic arrays, and data validation.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000002102', '30000000-0000-0000-0000-000000000021', 'Star Schema & BI Data Modeling', 'Fact vs dimension tables and DAX/calculated measures.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000002103', '30000000-0000-0000-0000-000000000021', 'Interactive Dashboard Design', 'Drill-downs, slicers, and clutter-free visual hierarchy.', 3, 45, TRUE),
-- Topic 22: Analytics Storytelling & Metrics
('50000000-0000-0000-0000-000000002201', '30000000-0000-0000-0000-000000000022', 'Product & Growth KPIs', 'DAU/MAU, conversion funnels, LTV, and churn metrics.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000002202', '30000000-0000-0000-0000-000000000022', 'Cohort & Retention Analysis', 'Time-based cohorts and segmentation analysis.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000002203', '30000000-0000-0000-0000-000000000022', 'A/B Experiment Readouts', 'Sample size sanity, guardrail metrics, and stakeholder decks.', 3, 45, TRUE),
-- Topic 23: Security Fundamentals & Cryptography
('50000000-0000-0000-0000-000000002301', '30000000-0000-0000-0000-000000000023', 'Threat Modeling & CIA Triad', 'Confidentiality, integrity, availability, and attack surfaces.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000002302', '30000000-0000-0000-0000-000000000023', 'Symmetric, Asymmetric & Hashing', 'AES-GCM, RSA/ECDSA, SHA-256, and BCrypt/Argon2 password hashing.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000002303', '30000000-0000-0000-0000-000000000023', 'PKI, Certificates & TLS', 'Trust chains, certificate pinning, and mTLS.', 3, 45, TRUE),
-- Topic 24: Web App Security & OWASP Top 10
('50000000-0000-0000-0000-000000002401', '30000000-0000-0000-0000-000000000024', 'Injection & Broken Access Control', 'Parameterized queries, IDOR prevention, and RBAC checks.', 1, 60, TRUE),
('50000000-0000-0000-0000-000000002402', '30000000-0000-0000-0000-000000000024', 'XSS, CSRF & Cookie Hardening', 'CSP, output encoding, HttpOnly/SameSite, and Origin verification.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000002403', '30000000-0000-0000-0000-000000000024', 'SSRF, Security Logging & Audits', 'Allowlisted outbound requests, rate limiting, and audit trails.', 3, 45, TRUE),
-- Topic 25: CI/CD Pipelines & Automation
('50000000-0000-0000-0000-000000002501', '30000000-0000-0000-0000-000000000025', 'Build, Test & Lint Automation', 'GitHub Actions workflows, caching, and quality gates.', 1, 45, TRUE),
('50000000-0000-0000-0000-000000002502', '30000000-0000-0000-0000-000000000025', 'Artifact & Container Registries', 'Semantic tagging, SBOM/image scanning, and immutable releases.', 2, 45, TRUE),
('50000000-0000-0000-0000-000000002503', '30000000-0000-0000-0000-000000000025', 'Blue-Green & Canary Deployments', 'Zero-downtime rollouts, migrations, and automated rollbacks.', 3, 45, TRUE),
-- Topic 26: Kubernetes & Cloud Infrastructure
('50000000-0000-0000-0000-000000002601', '30000000-0000-0000-0000-000000000026', 'Pods, Deployments & Services', 'ReplicaSets, readiness/liveness probes, and ClusterIP/Ingress.', 1, 60, TRUE),
('50000000-0000-0000-0000-000000002602', '30000000-0000-0000-0000-000000000026', 'Cloud IAM, VPC & Terraform Basics', 'Least-privilege IAM, subnets, security groups, and IaC state.', 2, 60, TRUE),
('50000000-0000-0000-0000-000000002603', '30000000-0000-0000-0000-000000000026', 'Observability: Logs, Metrics & Alerts', 'Prometheus, Grafana, structured logging, and SLOs.', 3, 60, TRUE);

-- 6. Main-Topic Prerequisite DAG Edges (Acyclic)
INSERT INTO topic_prerequisites (id, topic_id, prerequisite_topic_id) VALUES
('60000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000001'), -- DSA requires Programming/OOP
('60000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000001'), -- Java Core requires Programming/OOP
('60000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000007'), -- Spring Boot requires Java Core
('60000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000004'), -- Spring Boot requires SQL
('60000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000009', '30000000-0000-0000-0000-000000000008'), -- Spring Security requires Spring Boot
('60000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000011', '30000000-0000-0000-0000-000000000010'), -- Docker requires Linux
('60000000-0000-0000-0000-000000000007', '30000000-0000-0000-0000-000000000014', '30000000-0000-0000-0000-000000000012'), -- ML requires Python
('60000000-0000-0000-0000-000000000008', '30000000-0000-0000-0000-000000000014', '30000000-0000-0000-0000-000000000013'), -- ML requires Stats
('60000000-0000-0000-0000-000000000009', '30000000-0000-0000-0000-000000000015', '30000000-0000-0000-0000-000000000014'), -- Deep Learning requires ML
('60000000-0000-0000-0000-000000000010', '30000000-0000-0000-0000-000000000016', '30000000-0000-0000-0000-000000000015'), -- LLM/RAG requires Deep Learning
('60000000-0000-0000-0000-000000000011', '30000000-0000-0000-0000-000000000017', '30000000-0000-0000-0000-000000000001'), -- TS/React requires Programming/OOP
('60000000-0000-0000-0000-000000000012', '30000000-0000-0000-0000-000000000018', '30000000-0000-0000-0000-000000000004'), -- Backend APIs requires SQL
('60000000-0000-0000-0000-000000000013', '30000000-0000-0000-0000-000000000018', '30000000-0000-0000-0000-000000000006'), -- Backend APIs requires Networks/HTTP
('60000000-0000-0000-0000-000000000014', '30000000-0000-0000-0000-000000000019', '30000000-0000-0000-0000-000000000012'), -- EDA requires Python
('60000000-0000-0000-0000-000000000015', '30000000-0000-0000-0000-000000000019', '30000000-0000-0000-0000-000000000013'), -- EDA requires Stats
('60000000-0000-0000-0000-000000000016', '30000000-0000-0000-0000-000000000020', '30000000-0000-0000-0000-000000000019'), -- Predictive Modeling requires EDA
('60000000-0000-0000-0000-000000000017', '30000000-0000-0000-0000-000000000021', '30000000-0000-0000-0000-000000000004'), -- BI requires SQL
('60000000-0000-0000-0000-000000000018', '30000000-0000-0000-0000-000000000022', '30000000-0000-0000-0000-000000000021'), -- Storytelling requires BI
('60000000-0000-0000-0000-000000000019', '30000000-0000-0000-0000-000000000022', '30000000-0000-0000-0000-000000000013'), -- Storytelling requires Stats
('60000000-0000-0000-0000-000000000020', '30000000-0000-0000-0000-000000000023', '30000000-0000-0000-0000-000000000006'), -- Security Fundamentals requires Networks
('60000000-0000-0000-0000-000000000021', '30000000-0000-0000-0000-000000000024', '30000000-0000-0000-0000-000000000023'), -- OWASP requires Security Fundamentals
('60000000-0000-0000-0000-000000000022', '30000000-0000-0000-0000-000000000025', '30000000-0000-0000-0000-000000000003'), -- CI/CD requires Git
('60000000-0000-0000-0000-000000000023', '30000000-0000-0000-0000-000000000025', '30000000-0000-0000-0000-000000000011'), -- CI/CD requires Docker
('60000000-0000-0000-0000-000000000024', '30000000-0000-0000-0000-000000000026', '30000000-0000-0000-0000-000000000011'), -- Kubernetes requires Docker
('60000000-0000-0000-0000-000000000025', '30000000-0000-0000-0000-000000000026', '30000000-0000-0000-0000-000000000006'); -- Kubernetes requires Networks

-- 7. Sample Curated Learning Resources
INSERT INTO learning_resources (id, topic_id, subtopic_id, title, resource_type, url, difficulty, display_order, is_active) VALUES
('70000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000001', NULL, 'Oracle Java OOP Concepts Tutorial', 'DOCUMENTATION', 'https://docs.oracle.com/javase/tutorial/java/concepts/', 'BEGINNER', 1, TRUE),
('70000000-0000-0000-0000-000000000002', '30000000-0000-0000-0000-000000000002', NULL, 'Visualgo Data Structures & Algorithms', 'PRACTICE', 'https://visualgo.net/en', 'INTERMEDIATE', 1, TRUE),
('70000000-0000-0000-0000-000000000003', '30000000-0000-0000-0000-000000000004', NULL, 'PostgreSQL Official Documentation', 'DOCUMENTATION', 'https://www.postgresql.org/docs/current/', 'INTERMEDIATE', 1, TRUE),
('70000000-0000-0000-0000-000000000004', '30000000-0000-0000-0000-000000000008', NULL, 'Spring Boot Reference Documentation', 'DOCUMENTATION', 'https://docs.spring.io/spring-boot/reference/', 'INTERMEDIATE', 1, TRUE),
('70000000-0000-0000-0000-000000000005', '30000000-0000-0000-0000-000000000011', NULL, 'Docker Multi-Stage Builds Guide', 'DOCUMENTATION', 'https://docs.docker.com/build/building/multi-stage/', 'INTERMEDIATE', 1, TRUE),
('70000000-0000-0000-0000-000000000006', '30000000-0000-0000-0000-000000000024', NULL, 'OWASP Top 10 Security Risks', 'ARTICLE', 'https://owasp.org/www-project-top-ten/', 'ADVANCED', 1, TRUE);
