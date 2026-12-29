UPDATE problems SET statement_markdown = $text$A signal repeats whenever the same letter appears twice. Find the length of the longest contiguous part of the signal with no repeated letter.

## Input

One line containing a nonempty string of lowercase English letters.

## Output

Print the maximum length. For example, in `abba` both `ab` and `ba` have length 2.

## Constraints

- Length from 1 to 100000.$text$
WHERE slug = 'longest-unique-window';

UPDATE problems SET statement_markdown = $text$Travel from station 1 to station n along directed routes. You have one voucher that must be used on exactly one route you travel. It replaces that route's fare w with floor(w / 2). Find the lowest possible total fare.

## Input

The first line gives n and m. Each of the next m lines gives three integers u, v and w for a one-way route from u to v with fare w. Routes can repeat. There is a path from 1 to n.

## Output

Print the minimum total after using the voucher. Use 64-bit arithmetic.

## Constraints

- `2 <= n <= 100000`, `1 <= m <= 200000`
- `1 <= u, v <= n`, `1 <= w <= 1000000000`$text$
WHERE slug = 'minimum-path-cost';

INSERT INTO problem_test_suites (problem_id, version, status, time_limit_ms, memory_limit_mb)
SELECT id, 1, 'ACTIVE', 2000, 256 FROM problems
WHERE slug IN ('longest-unique-window', 'minimum-path-cost');

INSERT INTO problem_test_cases (suite_id, case_number, input_data, expected_output, is_sample)
SELECT s.id, c.num, c.stdin, c.answer || chr(10), c.sample
FROM (VALUES
    ('longest-unique-window', 1, E'abba\n', '2', true),
    ('longest-unique-window', 2, E'riverbend\n', '5', true),
    ('longest-unique-window', 3, E'z\n', '1', false),
    ('longest-unique-window', 4, E'qqqqq\n', '1', false),
    ('longest-unique-window', 5, E'tmmzuxt\n', '5', false),
    ('longest-unique-window', 6, repeat('abcdefghijklmnopqrstuvwxyz', 3846) || E'abcd\n', '26', false),
    ('minimum-path-cost', 1, E'3 3\n1 2 4\n2 3 4\n1 3 11\n', '5', true),
    ('minimum-path-cost', 2, E'4 4\n1 2 9\n2 4 1\n1 3 6\n3 4 6\n', '5', true),
    ('minimum-path-cost', 3, E'2 1\n1 2 1\n', '0', false),
    ('minimum-path-cost', 4, E'4 3\n1 2 1000000000\n2 3 1000000000\n3 4 1000000000\n', '2500000000', false),
    ('minimum-path-cost', 5, E'3 5\n1 2 3\n1 2 7\n2 1 1\n2 3 11\n3 1 1\n', '8', false),
    ('minimum-path-cost', 6, E'4 3\n1 2 3\n2 3 12\n3 4 2\n', '11', false)
) AS c(slug, num, stdin, answer, sample)
JOIN problems p ON p.slug = c.slug
JOIN problem_test_suites s ON s.problem_id = p.id AND s.version = 1;
