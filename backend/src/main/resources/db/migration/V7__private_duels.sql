CREATE TABLE duels (
    id uuid PRIMARY KEY,
    host_hash text NOT NULL,
    guest_hash text,
    invitation_hash text UNIQUE,
    expires_at timestamptz NOT NULL,
    problem_id bigint NOT NULL,
    suite_version integer NOT NULL,
    duration_seconds integer NOT NULL DEFAULT 480 CHECK (duration_seconds = 480),
    host_ready boolean NOT NULL DEFAULT false,
    guest_ready boolean NOT NULL DEFAULT false,
    starts_at timestamptz,
    outcome text CHECK (outcome IN ('EXPIRED', 'CANCELLED', 'SOLVED', 'DRAW', 'FORFEIT')),
    winner integer CHECK (winner IN (1, 2)),
    FOREIGN KEY (problem_id, suite_version) REFERENCES problem_test_suites(problem_id, version),
    CHECK (host_hash <> guest_hash),
    CHECK (guest_hash IS NULL OR invitation_hash IS NULL),
    CHECK (starts_at IS NULL OR (host_ready AND guest_ready AND guest_hash IS NOT NULL)),
    CHECK ((winner IS NOT NULL) = coalesce(outcome IN ('SOLVED', 'FORFEIT'), false))
);

-- A guest can occupy only one seat across all open matches, in either role.
CREATE TABLE active_duel_seats (
    player_hash text PRIMARY KEY,
    duel_id uuid NOT NULL REFERENCES duels(id)
);
CREATE INDEX active_seats_by_duel ON active_duel_seats (duel_id);
