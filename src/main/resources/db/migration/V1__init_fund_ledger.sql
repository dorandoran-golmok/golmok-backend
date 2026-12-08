CREATE TABLE alley (
    id         BIGINT       PRIMARY KEY,
    name       VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

INSERT INTO alley (id, name) VALUES
    (1, '창동역상점가'),
    (2, '을지로3가');

CREATE TABLE journal_entry (
    id            BIGSERIAL    PRIMARY KEY,
    seq           BIGINT       NOT NULL,
    alley_id      BIGINT       NOT NULL REFERENCES alley (id),
    occurred_at   TIMESTAMPTZ  NOT NULL,
    transacted_on DATE         NOT NULL,
    memo          VARCHAR(200),
    evidence_hash VARCHAR(64),
    reversal_of   BIGINT,
    recorded_by   VARCHAR(50)  NOT NULL,
    approved_by   VARCHAR(50),
    prev_hash     VARCHAR(64)  NOT NULL,
    hash          VARCHAR(64)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uk_journal_entry_seq UNIQUE (seq),
    CONSTRAINT uk_journal_entry_hash UNIQUE (hash),
    CONSTRAINT ck_journal_entry_seq CHECK (seq > 0),
    CONSTRAINT ck_journal_entry_prev_hash CHECK (prev_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_journal_entry_hash CHECK (hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_journal_entry_evidence_hash CHECK (evidence_hash IS NULL OR evidence_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_journal_entry_memo CHECK (memo IS NULL OR (memo <> '' AND position(E'\n' IN memo) = 0 AND position(E'\r' IN memo) = 0)),
    CONSTRAINT ck_journal_entry_transacted_on CHECK (transacted_on <= (occurred_at AT TIME ZONE 'Asia/Seoul')::date),
    CONSTRAINT ck_journal_entry_recorded_by CHECK (recorded_by ~ '^[^|\r\n]+$'),
    CONSTRAINT ck_journal_entry_approved_by CHECK (approved_by IS NULL OR approved_by ~ '^[^|\r\n]+$'),
    CONSTRAINT ck_journal_entry_maker_checker CHECK (approved_by IS NULL OR approved_by <> recorded_by),
    CONSTRAINT ck_journal_entry_reversal_approved CHECK (reversal_of IS NULL OR approved_by IS NOT NULL),
    CONSTRAINT ck_journal_entry_reversal_of CHECK (reversal_of IS NULL OR reversal_of < seq),
    CONSTRAINT fk_journal_entry_reversal_of FOREIGN KEY (reversal_of) REFERENCES journal_entry (seq)
);

CREATE UNIQUE INDEX uk_journal_entry_reversal_of ON journal_entry (reversal_of) WHERE reversal_of IS NOT NULL;
CREATE INDEX ix_journal_entry_alley_seq ON journal_entry (alley_id, seq DESC);
CREATE INDEX ix_journal_entry_alley_transacted_on ON journal_entry (alley_id, transacted_on);

CREATE TABLE ledger_line (
    id               BIGSERIAL   PRIMARY KEY,
    journal_entry_id BIGINT      NOT NULL REFERENCES journal_entry (id),
    line_no          INTEGER     NOT NULL,
    account_code     VARCHAR(50) NOT NULL,
    side             VARCHAR(10) NOT NULL,
    amount           BIGINT      NOT NULL,
    CONSTRAINT uk_ledger_line_entry_line_no UNIQUE (journal_entry_id, line_no),
    CONSTRAINT ck_ledger_line_line_no CHECK (line_no > 0),
    CONSTRAINT ck_ledger_line_amount CHECK (amount > 0),
    CONSTRAINT ck_ledger_line_side CHECK (side IN ('DEBIT', 'CREDIT')),
    CONSTRAINT ck_ledger_line_account_code CHECK (account_code IN (
        'FUND_DEPOSIT',
        'MERCHANT_CONTRIBUTION',
        'FINANCIAL_INSTITUTION_CONTRIBUTION',
        'SEOUL_MATCHING',
        'OPEN_RESTROOM',
        'CLEANING',
        'SOUNDPROOFING'))
);

CREATE INDEX ix_ledger_line_account ON ledger_line (account_code, side);

CREATE TABLE chain_tail (
    id         INTEGER     PRIMARY KEY,
    last_seq   BIGINT      NOT NULL,
    last_hash  VARCHAR(64) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_chain_tail_single_row CHECK (id = 1),
    CONSTRAINT ck_chain_tail_last_seq CHECK (last_seq >= 0),
    CONSTRAINT ck_chain_tail_last_hash CHECK (last_hash ~ '^[0-9a-f]{64}$')
);

INSERT INTO chain_tail (id, last_seq, last_hash)
VALUES (1, 0, '0000000000000000000000000000000000000000000000000000000000000000');

CREATE TABLE approval_request (
    id               BIGSERIAL    PRIMARY KEY,
    type             VARCHAR(10)  NOT NULL,
    alley_id         BIGINT       NOT NULL REFERENCES alley (id),
    expense_account  VARCHAR(50),
    amount           BIGINT,
    memo             VARCHAR(200),
    evidence_hash    VARCHAR(64),
    transacted_on    DATE,
    target_seq       BIGINT       REFERENCES journal_entry (seq),
    drafter_id       VARCHAR(50)  NOT NULL,
    approver_id      VARCHAR(50),
    status           VARCHAR(10)  NOT NULL,
    rejection_reason VARCHAR(200),
    journal_seq      BIGINT       REFERENCES journal_entry (seq),
    requested_at     TIMESTAMPTZ  NOT NULL,
    decided_at       TIMESTAMPTZ,
    CONSTRAINT uk_approval_request_journal_seq UNIQUE (journal_seq),
    CONSTRAINT ck_approval_request_type CHECK (type IN ('EXPENSE', 'REVERSAL')),
    CONSTRAINT ck_approval_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT ck_approval_request_expense_fields CHECK (
        type <> 'EXPENSE' OR (
            expense_account IN ('OPEN_RESTROOM', 'CLEANING', 'SOUNDPROOFING')
            AND amount > 0
            AND transacted_on IS NOT NULL
            AND target_seq IS NULL)),
    CONSTRAINT ck_approval_request_reversal_fields CHECK (
        type <> 'REVERSAL' OR (
            target_seq IS NOT NULL
            AND memo IS NOT NULL
            AND expense_account IS NULL
            AND amount IS NULL
            AND evidence_hash IS NULL
            AND transacted_on IS NULL)),
    CONSTRAINT ck_approval_request_maker_checker CHECK (approver_id IS NULL OR approver_id <> drafter_id),
    CONSTRAINT ck_approval_request_decision CHECK ((status = 'PENDING') = (approver_id IS NULL AND decided_at IS NULL)),
    CONSTRAINT ck_approval_request_journal CHECK ((status = 'APPROVED') = (journal_seq IS NOT NULL)),
    CONSTRAINT ck_approval_request_rejection CHECK ((status = 'REJECTED') = (rejection_reason IS NOT NULL)),
    CONSTRAINT ck_approval_request_drafter_id CHECK (drafter_id ~ '^[^|\r\n]+$'),
    CONSTRAINT ck_approval_request_approver_id CHECK (approver_id IS NULL OR approver_id ~ '^[^|\r\n]+$'),
    CONSTRAINT ck_approval_request_evidence_hash CHECK (evidence_hash IS NULL OR evidence_hash ~ '^[0-9a-f]{64}$')
);

CREATE INDEX ix_approval_request_status_type ON approval_request (status, type, id);
CREATE UNIQUE INDEX uk_approval_request_pending_reversal
    ON approval_request (target_seq)
    WHERE type = 'REVERSAL' AND status = 'PENDING';

CREATE TABLE chain_anchor (
    id          BIGSERIAL   PRIMARY KEY,
    anchor_date DATE        NOT NULL,
    last_seq    BIGINT      NOT NULL,
    last_hash   VARCHAR(64) NOT NULL,
    anchored_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_chain_anchor_anchor_date UNIQUE (anchor_date),
    CONSTRAINT ck_chain_anchor_last_seq CHECK (last_seq >= 0),
    CONSTRAINT ck_chain_anchor_last_hash CHECK (last_hash ~ '^[0-9a-f]{64}$')
);

CREATE FUNCTION reject_ledger_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'ledger is append-only: % on % is not allowed', TG_OP, TG_TABLE_NAME
        USING ERRCODE = 'restrict_violation';
END;
$$;

CREATE TRIGGER trg_journal_entry_append_only
    BEFORE UPDATE OR DELETE ON journal_entry
    FOR EACH ROW EXECUTE FUNCTION reject_ledger_mutation();

CREATE TRIGGER trg_journal_entry_no_truncate
    BEFORE TRUNCATE ON journal_entry
    FOR EACH STATEMENT EXECUTE FUNCTION reject_ledger_mutation();

CREATE TRIGGER trg_ledger_line_append_only
    BEFORE UPDATE OR DELETE ON ledger_line
    FOR EACH ROW EXECUTE FUNCTION reject_ledger_mutation();

CREATE TRIGGER trg_ledger_line_no_truncate
    BEFORE TRUNCATE ON ledger_line
    FOR EACH STATEMENT EXECUTE FUNCTION reject_ledger_mutation();
