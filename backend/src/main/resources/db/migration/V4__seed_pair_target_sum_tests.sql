INSERT INTO problem_test_suites
    (problem_id, version, status, time_limit_ms, memory_limit_mb, comparison_mode)
SELECT id, 1, 'ACTIVE', 2000, 256, 'IGNORE_TRAILING_WHITESPACE'
FROM problems
WHERE slug = 'pair-with-target-sum';

INSERT INTO problem_test_cases (suite_id, case_number, input_data, expected_output, is_sample)
SELECT s.id, c.case_number, c.input_data, c.expected_output, c.is_sample
FROM problem_test_suites s
JOIN problems p ON p.id = s.problem_id
CROSS JOIN (VALUES
    (1, E'4 9\n2 7 11 15\n',        E'0 1\n', TRUE),
    (2, E'3 6\n3 2 4\n',            E'1 2\n', TRUE),
    (3, E'2 6\n3 3\n',              E'0 1\n', FALSE),
    (4, E'5 0\n-4 1 5 -2 4\n',      E'0 4\n', FALSE),
    (5, E'6 -8\n10 -3 7 -5 2 1\n',  E'1 3\n', FALSE),
    (6, E'5 20\n1 2 3 9 11\n',      E'3 4\n', FALSE)
) AS c(case_number, input_data, expected_output, is_sample)
WHERE p.slug = 'pair-with-target-sum'
  AND s.version = 1;