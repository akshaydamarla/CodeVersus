CREATE TABLE problem_test_suites (
    id              BIGSERIAL PRIMARY KEY,
    problem_id      BIGINT       NOT NULL REFERENCES problems (id),
    version         INTEGER      NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    time_limit_ms   INTEGER      NOT NULL,
    memory_limit_mb INTEGER      NOT NULL,
    comparison_mode VARCHAR(30)  NOT NULL DEFAULT 'IGNORE_TRAILING_WHITESPACE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_suite_problem_version UNIQUE (problem_id, version),
    CONSTRAINT chk_suite_status CHECK (status IN ('DRAFT', 'ACTIVE', 'RETIRED')),
    CONSTRAINT chk_suite_comparison
        CHECK (comparison_mode IN ('EXACT', 'IGNORE_TRAILING_WHITESPACE', 'TOKENS')),
    CONSTRAINT chk_suite_limits CHECK (time_limit_ms > 0 AND memory_limit_mb > 0)
);

CREATE UNIQUE INDEX uq_one_active_suite_per_problem
    ON problem_test_suites (problem_id)
    WHERE status = 'ACTIVE';

CREATE TABLE problem_test_cases (
    id              BIGSERIAL PRIMARY KEY,
    suite_id        BIGINT   NOT NULL REFERENCES problem_test_suites (id) ON DELETE CASCADE,
    case_number     INTEGER  NOT NULL,
    input_data      TEXT     NOT NULL,
    expected_output TEXT     NOT NULL,
    is_sample       BOOLEAN  NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_case_suite_number UNIQUE (suite_id, case_number)
);