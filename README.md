# golmok-backend

골목상생장부 백엔드입니다. 골목 상생기금을 복식부기 전표로 기록하고, 모든 전표를 해시체인으로 이어 주민이 영수증 번호로 위변조 여부를 확인할 수 있게 합니다.

- Java 17, Spring Boot 4.0, Gradle
- PostgreSQL 16, Redis 7 (멱등키, ShedLock)
- 해시 계산 규격: [docs/hash-chain.md](docs/hash-chain.md)

## 로컬 실행

필요한 것: JDK 17, Docker

1. 환경변수 파일을 만들고 비밀번호를 채웁니다. `.env`는 커밋되지 않습니다.

```bash
cp .env.example .env
```

2. PostgreSQL과 Redis를 띄웁니다.

```bash
docker compose -f compose.dev.yml --env-file .env up -d --wait
```

3. 애플리케이션을 실행합니다. 기본 프로필 `local`은 루트의 `.env`를 읽습니다. 스키마는 Flyway가 만듭니다.

```bash
./gradlew bootRun
```

4. 상태를 확인합니다.

```bash
curl -s localhost:8080/actuator/health
```

## 환경변수

| 이름 | 설명 |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL 접속 정보 |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Redis 접속 정보 |
| `COUNCIL1_PASSWORD`, `COUNCIL2_PASSWORD` | 임시 협의체 계정 `council1`, `council2`의 비밀번호 |
| `SHEDLOCK_ENV` | ShedLock Redis 키 접두어 |
| `SPRING_PROFILES_ACTIVE` | `local`(기본), `prod` |

## API

| 권한 | 메서드 · 경로 | 설명 |
|---|---|---|
| 공개 | `GET /api/public/alleys/{id}/fund/summary` | 기금 잔액, 계정별 합계 |
| 공개 | `GET /api/public/alleys/{id}/fund/entries?page=0&size=20` | 전표 목록 (최신순) |
| 공개 | `GET /api/public/receipts/{receiptNo}` | 영수증 전표와 해시·체인 검증 결과 |
| 공개 | `GET /api/public/anchors?page=0&size=30` | 일별 체인 앵커 |
| COUNCIL | `POST /api/admin/fund/deposits` | 입금 전표 |
| COUNCIL | `POST /api/admin/fund/expenses` | 지출 기안 |
| COUNCIL | `POST /api/admin/fund/expenses/{id}/approve` | 지출 승인 (기안자 본인 불가) |
| COUNCIL | `POST /api/admin/fund/expenses/{id}/reject` | 지출 반려 (사유 필수) |
| COUNCIL | `POST /api/admin/fund/entries/{seq}/reverse` | 역분개 |

- 관리자 API는 지금은 HTTP Basic(`council1`, `council2`)으로 인증합니다. 카카오 로그인과 JWT로 바뀔 예정입니다.
- 관리자 쓰기 API는 모두 `Idempotency-Key` 헤더가 필요합니다. 같은 키로 다시 보내면 전표를 새로 만들지 않고 처음 응답을 돌려주며 `Idempotent-Replayed: true` 헤더가 붙습니다. 같은 키에 다른 본문을 보내면 422입니다.
- 계정 코드: 수입 `MERCHANT_CONTRIBUTION`, `FINANCIAL_INSTITUTION_CONTRIBUTION`, `SEOUL_MATCHING` / 비용 `OPEN_RESTROOM`, `CLEANING`, `SOUNDPROOFING`
- 시드 골목: `1` 창동역상점가, `2` 을지로3가

## curl 예시: 입금 → 지출 기안 → 다른 계정 승인 → 영수증 조회

`.env`의 비밀번호를 셸로 불러옵니다.

```bash
set -a; . ./.env; set +a
```

1. 상인 분담금 15만 원 입금

```bash
curl -s -X POST localhost:8080/api/admin/fund/deposits \
  -u council1:$COUNCIL1_PASSWORD \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: deposit-2026-12-001' \
  -d '{"alleyId":1,"account":"MERCHANT_CONTRIBUTION","amount":150000,"memo":"12월 상인 분담금"}'
```

2. council1이 청소비 4만 원 지출 기안 (응답의 `id`가 기안 번호)

```bash
curl -s -X POST localhost:8080/api/admin/fund/expenses \
  -u council1:$COUNCIL1_PASSWORD \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: expense-2026-12-001' \
  -d '{"alleyId":1,"account":"CLEANING","amount":40000,"memo":"골목 야간 청소"}'
```

3. council1이 직접 승인하면 403 `SELF_APPROVAL_NOT_ALLOWED`

```bash
curl -s -X POST localhost:8080/api/admin/fund/expenses/1/approve \
  -u council1:$COUNCIL1_PASSWORD \
  -H 'Idempotency-Key: approve-expense-1-a'
```

4. council2가 승인하면 지출 전표가 생기고 `entry.receiptNo`가 나옵니다

```bash
curl -s -X POST localhost:8080/api/admin/fund/expenses/1/approve \
  -u council2:$COUNCIL2_PASSWORD \
  -H 'Idempotency-Key: approve-expense-1-b'
```

5. 영수증 조회 (`R-2-xxxxxxxx`를 4번 응답의 `entry.receiptNo`로 바꿉니다)

```bash
curl -s localhost:8080/api/public/receipts/R-2-xxxxxxxx
```

`valid`가 `true`면 영수증 번호의 해시 접두어, 저장된 해시와 재계산 해시, 1번 전표부터 이 전표까지의 체인 연결이 모두 맞는 것입니다. `hashCheck.canonical`에 해시 계산에 쓴 원문이 들어 있습니다.

6. 잔액 확인 (15만 - 4만 = 11만)

```bash
curl -s localhost:8080/api/public/alleys/1/fund/summary
```

## 테스트

Docker가 실행 중이어야 합니다. 통합 테스트는 Testcontainers로 PostgreSQL 16과 Redis 7을 띄웁니다.

```bash
./gradlew build
```

## 컨테이너 이미지

`main`에 push되면 CI가 테스트를 통과한 뒤 `ghcr.io/dorandoran-golmok/golmok-backend`에 `:sha-<짧은 sha>`와 `:latest`를 올립니다. 운영 compose와 배포는 golmok-infra 레포에서 관리합니다.

```bash
docker build -t golmok-backend .
```
