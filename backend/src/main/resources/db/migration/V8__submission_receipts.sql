-- Source and case data never enter the duel history.
CREATE TABLE duel_receipts (
    sequence bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    duel_id uuid NOT NULL REFERENCES duels(id),
    seat integer NOT NULL CHECK (seat IN (1, 2)),
    request_id uuid NOT NULL,
    received_at timestamptz NOT NULL,
    verdict text CHECK (verdict IN ('ACCEPTED', 'WRONG_ANSWER', 'COMPILE_ERROR',
        'RUNTIME_ERROR', 'TIME_LIMIT_EXCEEDED', 'OUTPUT_LIMIT_EXCEEDED', 'INFRASTRUCTURE_ERROR')),
    UNIQUE (duel_id, seat, request_id)
);
CREATE INDEX receipts_by_duel ON duel_receipts(duel_id, sequence);
CREATE UNIQUE INDEX one_pending_per_seat ON duel_receipts(duel_id, seat) WHERE verdict IS NULL;
