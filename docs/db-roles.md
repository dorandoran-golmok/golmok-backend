# DB 계정 분리

장부 테이블의 UPDATE·DELETE는 트리거로 막지만, 테이블 소유자는 트리거를 끌 수 있습니다. 애플리케이션이 소유자 계정으로 접속하면 애플리케이션 취약점 하나로 트리거를 끄고 장부를 고칠 수 있게 됩니다. 그래서 운영에서는 계정을 둘로 나눕니다.

| 계정 | 용도 | 접속 주체 |
|---|---|---|
| `golmok_owner` | 스키마와 모든 테이블의 소유자. 마이그레이션 전용 | Flyway (`FLYWAY_USER`, `FLYWAY_PASSWORD`) |
| `golmok_app` | 애플리케이션 런타임. 아래 권한만 가짐 | 애플리케이션 (`DB_USERNAME`, `DB_PASSWORD`) |

## golmok_app 권한

| 대상 | 권한 | 이유 |
|---|---|---|
| `journal_entry`, `ledger_line` | SELECT, INSERT | 장부는 추가만 한다 |
| `chain_tail` | SELECT, INSERT, UPDATE | 체인 끝을 `FOR UPDATE`로 잡고 전진시킨다 |
| `approval_request` | SELECT, INSERT, UPDATE | 기안 상태를 PENDING에서 APPROVED·REJECTED로 바꾼다 |
| `chain_anchor` | SELECT, INSERT, UPDATE(`published_at`, `publish_attempts`, `last_publish_error`) | 일별 앵커를 추가하고 GitHub 발행 상태만 고친다. 날짜·seq·해시는 바꿀 수 없다 |
| `alley` | SELECT | 골목 존재 확인 |
| `sdot_sensor`, `alley_sensor` | SELECT | 센서와 골목 매핑은 마이그레이션으로만 바꾼다 |
| `noise_reading` | SELECT, INSERT, UPDATE | 시간별 소음 값을 upsert한다. `DATA_NO` 2가 1을 덮어쓴다 |
| `noise_daily_grade` | SELECT, INSERT | 일별 등급은 한 번 확정하면 바꾸지 않는다 |
| `member` | SELECT, INSERT, UPDATE(`role`, `kakao_id`, `last_login_at`) | 회원을 만들고 역할을 바꾼다. 지우지 않는다 |
| `council_member` | SELECT, INSERT, UPDATE(`active`, `updated_at`) | 위원을 지정·해임한다. 공개 코드와 표시 이름은 바꿀 수 없고 행을 지우지 않는다 |
| `temporary_login` | SELECT, INSERT | 임시 HTTP Basic 계정과 회원 연결(카카오 로그인 도입 때 테이블째 삭제) |
| 시퀀스 8개 | USAGE, SELECT | BIGSERIAL id 발급 |

소음 테이블은 장부가 아니므로 불변 트리거를 두지 않습니다.

DELETE, TRUNCATE, ALTER, 트리거 변경 권한은 없습니다. `golmok_app`으로 `UPDATE journal_entry`를 실행하면 `permission denied`, `ALTER TABLE journal_entry DISABLE TRIGGER ALL`을 실행하면 `must be owner` 오류가 납니다. 이 동작은 `DatabaseRoleTest`가 검증합니다.

## 만드는 순서

1. 슈퍼유저로 두 계정과 DB를 만듭니다. 비밀번호는 비밀값 저장소에서 넣고 레포에 커밋하지 않습니다.

```sql
CREATE ROLE golmok_owner LOGIN PASSWORD '<owner-password>';
CREATE ROLE golmok_app LOGIN PASSWORD '<app-password>';
CREATE DATABASE golmok OWNER golmok_owner;
REVOKE ALL ON DATABASE golmok FROM PUBLIC;
GRANT CONNECT ON DATABASE golmok TO golmok_app;
```

2. `golmok` DB에서 public 스키마 생성 권한을 소유자에게만 남깁니다.

```sql
ALTER SCHEMA public OWNER TO golmok_owner;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
```

3. `FLYWAY_USER=golmok_owner`로 애플리케이션을 한 번 띄워 마이그레이션합니다.

4. 소유자 계정으로 [db-roles.sql](db-roles.sql)을 실행해 `golmok_app`에 권한을 줍니다. 테이블이 생긴 뒤에 실행해야 하므로 마이그레이션 다음 단계입니다. 스크립트는 기존 권한을 모두 회수한 뒤 다시 주므로 여러 번 실행해도 결과가 같습니다.

```bash
psql "postgresql://golmok_owner@<host>:5432/golmok" -f docs/db-roles.sql
```

새 테이블을 추가하는 마이그레이션이 생기면 `db-roles.sql`에도 권한을 추가합니다.

## 환경변수

| 이름 | 값 |
|---|---|
| `DB_USERNAME`, `DB_PASSWORD` | `golmok_app` 계정 |
| `FLYWAY_USER`, `FLYWAY_PASSWORD` | `golmok_owner` 계정. 비우면 `DB_USERNAME`, `DB_PASSWORD`를 그대로 씀 |

로컬 개발(`compose.dev.yml`)은 계정 하나로 띄우므로 `FLYWAY_*`를 비워 둡니다. 운영에서 비워 두면 애플리케이션이 소유자 권한으로 접속하게 되니 반드시 채웁니다.

## 테스트

통합 테스트는 운영과 같은 구성으로 돕니다. Testcontainers PostgreSQL의 기본 계정을 소유자로 Flyway를 실행하고, `golmok_app` 계정을 만들어 `db-roles.sql`을 적용한 뒤 애플리케이션은 `golmok_app`으로 접속합니다. 테스트 데이터를 지우거나 위변조를 재현할 때만 소유자 계정을 씁니다.
