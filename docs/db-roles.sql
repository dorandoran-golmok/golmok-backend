REVOKE ALL ON ALL TABLES IN SCHEMA public FROM golmok_app;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM golmok_app;

GRANT USAGE ON SCHEMA public TO golmok_app;

GRANT SELECT ON alley TO golmok_app;
GRANT SELECT, INSERT ON journal_entry, ledger_line TO golmok_app;
GRANT SELECT, INSERT, UPDATE ON chain_tail, approval_request TO golmok_app;
GRANT SELECT, INSERT ON chain_anchor TO golmok_app;
GRANT UPDATE (published_at, publish_attempts, last_publish_error) ON chain_anchor TO golmok_app;
GRANT SELECT ON sdot_sensor, alley_sensor TO golmok_app;
GRANT SELECT, INSERT, UPDATE ON noise_reading TO golmok_app;
GRANT SELECT, INSERT ON noise_daily_grade TO golmok_app;
GRANT SELECT, INSERT ON member, council_member, temporary_login TO golmok_app;
GRANT UPDATE (role, kakao_id, last_login_at) ON member TO golmok_app;
GRANT UPDATE (active, updated_at) ON council_member TO golmok_app;

GRANT USAGE, SELECT ON SEQUENCE
    journal_entry_id_seq,
    ledger_line_id_seq,
    approval_request_id_seq,
    chain_anchor_id_seq,
    noise_reading_id_seq,
    noise_daily_grade_id_seq,
    member_id_seq,
    council_member_id_seq
TO golmok_app;
