ALTER TABLE problems ADD COLUMN statement_markdown TEXT;

UPDATE problems
SET statement_markdown = $statement$Find two distinct positions in an array whose values add up to a given target.
Exactly one pair of positions satisfies this condition.

## Input

The first line contains two integers, `n` and `target`.
The second line contains `n` space-separated integers, the elements of the array.

## Output

Print the two zero-based indices `i` and `j` separated by a space, with `i < j`.
The values at these indices must satisfy `a[i] + a[j] = target`.

## Constraints

- `2 <= n <= 100000`
- `-1000000000 <= a[i] <= 1000000000`
- `-2000000000 <= target <= 2000000000`$statement$
WHERE slug = 'pair-with-target-sum';
