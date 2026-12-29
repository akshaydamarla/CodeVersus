WITH added AS (
    INSERT INTO problems (title, slug, difficulty, topics, source, statement_markdown)
    VALUES
    ('First Beacon', 'first-beacon', 'EASY', ARRAY['array'], 'CODEVERSUS',
     $text$Find the first station to report the brightest signal. Stations are numbered from 1 in arrival order.

## Input

An integer n followed by n signed signal readings.

## Output

Print the smallest station number whose reading is maximal.

## Constraints

1 <= n <= 20000. Each reading is between -1000000000 and 1000000000.$text$),
    ('Night Reserve', 'night-reserve', 'EASY', ARRAY['prefix-sum'], 'CODEVERSUS',
     $text$A rover starts with a nonnegative whole number of energy units. Each step changes its charge by a signed amount. The charge must never drop below zero.

## Input

An integer n followed by the n changes, in order.

## Output

Print the smallest possible starting charge.

## Constraints

1 <= n <= 20000. Each change is between -1000000000 and 1000000000.$text$),
    ('Echo Strips', 'echo-strips', 'EASY', ARRAY['string'], 'CODEVERSUS',
     $text$A printer paints one strip per maximal block of equal consecutive letters. For example, aaba uses three strips.

## Input

One nonempty line of lowercase English letters.

## Output

Print the number of strips needed.

## Constraints

The line has at most 100000 letters.$text$),
    ('Quiet Intervals', 'quiet-intervals', 'MEDIUM', ARRAY['hash-map'], 'CODEVERSUS',
     $text$A sensor adds a signed offset at each tick. Count the nonempty contiguous intervals whose offsets sum to exactly k. Intervals with different endpoints count separately.

## Input

Two integers n and k followed by n offsets.

## Output

Print the number of matching intervals.

## Constraints

1 <= n <= 20000. Each offset and k are between -1000000000 and 1000000000.$text$),
    ('Ferry Manifest', 'ferry-manifest', 'MEDIUM', ARRAY['binary-search'], 'CODEVERSUS',
     $text$A ferry must transport crates in the given order in at most d trips. Each trip carries the next consecutive group of whole crates. All trips use the same capacity.

## Input

Two integers n and d followed by the n crate weights.

## Output

Print the smallest capacity that can ship every crate.

## Constraints

1 <= d <= n <= 20000. Weights range from 1 to 1000000000.$text$),
    ('Loop Lanterns', 'loop-lanterns', 'MEDIUM', ARRAY['sliding-window'], 'CODEVERSUS',
     $text$Lanterns stand in a circle. Choose exactly k consecutive lanterns, moving clockwise and wrapping from the last back to the first if needed.

## Input

Two integers n and k followed by n signed brightness values in clockwise order.

## Output

Print the largest attainable sum of brightness values.

## Constraints

1 <= k <= n <= 20000. Values range from -1000000000 to 1000000000.$text$),
    ('Relay Bookings', 'relay-bookings', 'HARD', ARRAY['dynamic-programming'], 'CODEVERSUS',
     $text$A relay can serve one booking at a time. A booking occupies the half-open interval [start, end) and earns its reward only if served in full. Touching endpoints are allowed.

## Input

An integer n followed by n lines containing start, end and reward.

## Output

Print the maximum total reward of a compatible subset.

## Constraints

1 <= n <= 20000. 0 <= start < end <= 1000000000. Rewards range from 1 to 1000000000.$text$),
    ('Stable Batches', 'stable-batches', 'HARD', ARRAY['monotonic-queue'], 'CODEVERSUS',
     $text$A batch is a nonempty contiguous slice of a temperature log. A batch is stable when its highest reading minus its lowest reading is at most k.

## Input

Two integers n and k followed by n signed readings.

## Output

Print the number of stable batches, counting different endpoints separately.

## Constraints

1 <= n <= 20000. 0 <= k <= 1000000000. Readings range from -1000000000 to 1000000000.$text$),
    ('Cargo Overtakes', 'cargo-overtakes', 'HARD', ARRAY['merge-sort'], 'CODEVERSUS',
     $text$Crates enter a sorter one by one. A later crate overtakes an earlier crate exactly when the later crate has a strictly smaller priority number. Equal priorities keep arrival order.

## Input

An integer n followed by n priority numbers in arrival order.

## Output

Print the total number of overtaking pairs.

## Constraints

1 <= n <= 20000. Priorities range from 1 to 1000000000.$text$)
    RETURNING id
)
INSERT INTO problem_test_suites (problem_id, version, status, time_limit_ms, memory_limit_mb)
SELECT id, 1, 'ACTIVE', 2000, 256 FROM added;

-- Public illustrations
INSERT INTO problem_test_cases (suite_id, case_number, input_data, expected_output, is_sample)
SELECT s.id, c.num, c.stdin, c.answer || chr(10), true
FROM (VALUES
    ('first-beacon', 1, E'5\n2 8 1 8 0\n', '2'),
    ('first-beacon', 2, E'3\n-5 -8 -1\n', '3'),
    ('night-reserve', 1, E'4\n2 -5 1 -4\n', '6'),
    ('night-reserve', 2, E'3\n1 0 5\n', '0'),
    ('echo-strips', 1, E'aaba\n', '3'),
    ('echo-strips', 2, E'bookkeeper\n', '7'),
    ('quiet-intervals', 1, E'5 3\n1 2 1 2 3\n', '4'),
    ('quiet-intervals', 2, E'3 0\n0 0 0\n', '6'),
    ('ferry-manifest', 1, E'5 2\n2 3 4 1 1\n', '6'),
    ('ferry-manifest', 2, E'3 3\n2 9 1\n', '9'),
    ('loop-lanterns', 1, E'4 2\n8 1 2 7\n', '15'),
    ('loop-lanterns', 2, E'3 2\n-1 -4 -3\n', '-4'),
    ('relay-bookings', 1, E'3\n0 3 8\n3 5 4\n1 4 11\n', '12'),
    ('relay-bookings', 2, E'3\n2 4 1\n0 5 10\n1 2 4\n', '10'),
    ('stable-batches', 1, E'4 1\n1 2 4 3\n', '6'),
    ('stable-batches', 2, E'3 0\n5 5 5\n', '6'),
    ('cargo-overtakes', 1, E'4\n3 1 2 1\n', '4'),
    ('cargo-overtakes', 2, E'3\n1 2 3\n', '0')
) AS c(slug, num, stdin, answer)
JOIN problems p ON p.slug = c.slug
JOIN problem_test_suites s ON s.problem_id = p.id AND s.version = 1;

-- Private judging data
INSERT INTO problem_test_cases (suite_id, case_number, input_data, expected_output, is_sample)
SELECT s.id, c.num, c.stdin, c.answer || chr(10), false
FROM (VALUES
    ('first-beacon', 3, E'1\n-1000000000\n', '1'),
    ('first-beacon', 4, E'4\n0 0 0 0\n', '1'),
    ('first-beacon', 5, E'4\n7 7 8 8\n', '3'),
    ('first-beacon', 6, E'20000\n' || repeat('1 ',19999) || E'2\n', '20000'),
    ('night-reserve', 3, E'1\n-8\n', '8'),
    ('night-reserve', 4, E'5\n0 2 -2 4 -4\n', '0'),
    ('night-reserve', 5, E'4\n-3 2 -5 9\n', '6'),
    ('night-reserve', 6, E'20000\n' || repeat('-1000000000 ',20000) || chr(10), '20000000000000'),
    ('echo-strips', 3, E'a\n', '1'),
    ('echo-strips', 4, E'aaaaaa\n', '1'),
    ('echo-strips', 5, E'aabbbccaa\n', '4'),
    ('echo-strips', 6, repeat('ab',50000) || chr(10), '100000'),
    ('quiet-intervals', 3, E'1 1\n0\n', '0'),
    ('quiet-intervals', 4, E'4 0\n2 -2 2 -2\n', '4'),
    ('quiet-intervals', 5, E'3 -1\n-1 0 -1\n', '4'),
    ('quiet-intervals', 6, E'20000 0\n' || repeat('0 ',20000) || chr(10), '200010000'),
    ('ferry-manifest', 3, E'1 1\n7\n', '7'),
    ('ferry-manifest', 4, E'3 1\n1000000000 1000000000 1000000000\n', '3000000000'),
    ('ferry-manifest', 5, E'5 3\n5 5 5 5 5\n', '10'),
    ('ferry-manifest', 6, E'20000 100\n' || repeat('2 ',20000) || chr(10), '400'),
    ('loop-lanterns', 3, E'1 1\n-9\n', '-9'),
    ('loop-lanterns', 4, E'4 4\n3 -1 7 5\n', '14'),
    ('loop-lanterns', 5, E'4 1\n2 5 1 4\n', '5'),
    ('loop-lanterns', 6, E'20000 10000\n' || repeat('1000000000 ',20000) || chr(10), '10000000000000'),
    ('relay-bookings', 3, E'1\n1 2 7\n', '7'),
    ('relay-bookings', 4, E'3\n2 3 1000000000\n1 2 1000000000\n0 1 1000000000\n', '3000000000'),
    ('relay-bookings', 5, E'4\n1 3 5\n1 3 6\n3 4 5\n2 4 9\n', '11'),
    ('relay-bookings', 6, E'20000\n' || repeat(E'0 1 9\n',20000), '9'),
    ('stable-batches', 3, E'1 0\n-5\n', '1'),
    ('stable-batches', 4, E'4 2\n0 2 1 3\n', '9'),
    ('stable-batches', 5, E'5 0\n1 2 2 1 1\n', '7'),
    ('stable-batches', 6, E'20000 0\n' || repeat('1 ',20000) || chr(10), '200010000'),
    ('cargo-overtakes', 3, E'1\n2\n', '0'),
    ('cargo-overtakes', 4, E'4\n3 3 2 2\n', '4'),
    ('cargo-overtakes', 5, E'5\n5 4 3 2 1\n', '10'),
    ('cargo-overtakes', 6, E'20000\n' || repeat('2 ',10000) || repeat('1 ',10000) || chr(10), '100000000')
) AS c(slug, num, stdin, answer)
JOIN problems p ON p.slug = c.slug
JOIN problem_test_suites s ON s.problem_id = p.id AND s.version = 1;
