# golmok-backend

골목상생장부 백엔드입니다. 골목 상생기금을 복식부기 전표로 기록하고, 모든 전표를 해시체인으로 이어 주민이 영수증 번호로 위변조 여부를 확인할 수 있게 합니다.

- Java 17, Spring Boot 4.0, Gradle
- PostgreSQL 16, Redis 7 (멱등키, ShedLock)
- 해시 계산 규격 v1: [docs/hash-chain.md](docs/hash-chain.md)
- DB 계정 분리: [docs/db-roles.md](docs/db-roles.md)
- S-DoT 소음 연동: [docs/sdot-api.md](docs/sdot-api.md)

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
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL 접속 정보 (운영은 `golmok_app`) |
| `FLYWAY_USER`, `FLYWAY_PASSWORD` | 마이그레이션 계정 (운영은 `golmok_owner`). 비우면 DB 계정을 그대로 씀 |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Redis 접속 정보 |
| `COUNCIL1_PASSWORD`, `COUNCIL2_PASSWORD` | 임시 협의체 계정 `council-01`, `council-02`의 비밀번호 |
| `SHEDLOCK_ENV` | ShedLock Redis 키 접두어 |
| `NOISE_GRADE_THRESHOLDS` | 소음 등급 경계 dB, 오름차순 4개. 사용하는 값은 `52,55,58,61`(근거는 [docs/sdot-api.md](docs/sdot-api.md) 5절). **비어 있으면 애플리케이션이 뜨지 않음** |
| `NOISE_WINDOW_START_HOUR`, `NOISE_WINDOW_END_HOUR` | 등급 시간대(KST). 기본 18, 24 |
| `SEOUL_OPENAPI_KEY` | 서울 열린데이터광장 인증키. URL 경로에 들어가므로 로그에 남기지 않음 |
| `SDOT_COLLECTOR_ENABLED` | S-DoT 수집 스케줄러. 기본 `true` |
| `SDOT_FAKE` | `true`면 실제 API 대신 가짜 값으로 수집. `prod`에서는 기동 실패 |
| `NOISE_DASH_MAX_LAG` | 대시 형식 S-DoT 행의 지연 상한(예: `PT26H`). 기본은 비어 있어 상한 없음 |
| `ANCHOR_GITHUB_TOKEN` | 일별 앵커를 golmok-anchor 저장소에 커밋할 토큰(그 저장소 Contents 쓰기만). 비우면 발행하지 않음 |
| `SPRING_PROFILES_ACTIVE` | `local`(기본), `prod`, `import`, `demo` |

## API

| 권한 | 메서드 · 경로 | 설명 |
|---|---|---|
| 공개 | `GET /api/public/alleys` | 골목 목록, 골목별 소음 센서 수, 측정 안내와 출처 |
| 공개 | `GET /api/public/alleys/{id}/noise?from=&to=` | 시간별 소음(센서 에너지 평균), 센서별 시간값, 일별 등급. 기본 최근 7일, 최대 31일 |
| 공개 | `GET /api/public/alleys/{id}/fund/summary?from=&to=` | 기금 잔액, 계정별 합계, 전표 수, 최근 거래일, 기간 입금·지출·역분개 합계 |
| 공개 | `GET /api/public/alleys/{id}/fund/entries?from=&to=&page=0&size=20` | 전표 목록 (seq 최신순, `from`·`to`는 거래일 `YYYY-MM-DD`) |
| 공개 | `GET /api/public/receipts/{receiptNo}` | 영수증 전표와 해시·체인 검증 결과 |
| 공개 | `GET /api/public/anchors?page=0&size=30` | 일별 체인 앵커와 GitHub 발행 여부(`publishedAt`, `fileUrl`) |
| COUNCIL | `POST /api/admin/fund/deposits` | 입금 전표 (요청자가 기록자) |
| COUNCIL | `POST /api/admin/fund/expenses` | 지출 기안 |
| COUNCIL | `POST /api/admin/fund/entries/{seq}/reversals` | 역분개 기안 (사유 필수) |
| COUNCIL | `GET /api/admin/fund/approvals?status=PENDING&type=` | 결재 목록 (`type`: `EXPENSE`, `REVERSAL`) |
| COUNCIL | `POST /api/admin/fund/approvals/{id}/approve` | 승인 (기안자 본인 불가). 승인되면 전표가 생김 |
| COUNCIL | `POST /api/admin/fund/approvals/{id}/reject` | 반려 (사유 필수, 기안자 본인 불가) |

- 관리자 API는 지금은 HTTP Basic(`council-01`, `council-02`)으로 인증합니다. 카카오 로그인과 JWT로 바뀔 예정입니다.
- 관리자 쓰기 API는 모두 `Idempotency-Key` 헤더가 필요합니다. 같은 키로 다시 보내면 전표를 새로 만들지 않고 처음 응답을 돌려주며 `Idempotent-Replayed: true` 헤더가 붙습니다. 같은 키에 다른 본문을 보내면 422입니다.
- 입금과 지출 기안은 `transactedOn`(거래일, `YYYY-MM-DD`)을 받습니다. 없으면 오늘(KST)이고, 미래 날짜는 400입니다. 역분개 전표의 거래일은 승인한 날입니다.
- 전표 응답의 `actors.recordedBy`는 기록자(입금 담당자 또는 기안자), `actors.approvedBy`는 승인자입니다. 각각 `{"id": "council-01", "name": "협의체 1"}` 형태이고, `id`는 협의체 위원의 공개 코드입니다. 회원 내부 번호는 장부와 공개 응답에 나오지 않습니다. 해시에는 `id`만 들어갑니다.
- 역분개 기안은 원 전표가 없으면 404, 원 전표가 역분개 전표이거나 이미 역분개됐거나 대기 중인 역분개 기안이 있으면 409입니다. 승인할 때 골목 잔액이 음수가 되면 409 `INSUFFICIENT_FUND`입니다.
- 계정 코드: 수입 `MERCHANT_CONTRIBUTION`, `FINANCIAL_INSTITUTION_CONTRIBUTION`, `SEOUL_MATCHING` / 비용 `OPEN_RESTROOM`, `CLEANING`, `SOUNDPROOFING`
- 시드 골목: `1` 창동역상점가, `2` 을지로3가
- 기금 요약의 `period`는 거래일이 `from`~`to`인 전표의 합계입니다. 둘 다 없으면 전체 기간이고, `balance`는 항상 전체 잔액입니다. `from`이 `to`보다 늦으면 400입니다.

| 필드 | 뜻 |
|---|---|
| `depositTotal`, `expenseTotal` | 원 전표(역분개가 아닌 전표)의 입금·지출 합계 |
| `depositReversal`, `expenseReversal` | 그 기간에 승인된 역분개가 취소한 입금·지출 금액(양수) |
| `reversalTotal` | 두 역분개 금액의 합 |
| `netDeposit`, `netExpense` | 원 전표 합계 − 역분개 금액 |

  역분개 전표는 승인한 날의 거래일로 잡힙니다. 지난달 지출을 이번 달에 역분개하면 이번 달 `expenseTotal`은 그대로이고 `expenseReversal`에 잡히며, `netExpense`는 음수가 될 수 있습니다.
- `GET /api/public/alleys`와 기금 요약 응답의 `demoData`는 `demo` 프로필로 시드한 시연용 데이터일 때 `true`입니다.
- 소음 API는 `from`이 `to`보다 늦거나 기간이 31일을 넘으면 400, 없는 골목이면 404입니다. 소음 값은 S-DoT 간이측정기 기준 비교 지표이고 법정 측정값이 아닙니다.
- 소음 응답의 `hourly`는 골목 센서들의 에너지 평균, `sensorHourly`는 센서별 `serial`, `hour`, `avgNoise`, `maxNoise`, `format`(`COLON`/`DASH`)입니다. 일별 등급에는 대시 칸 비율 `dashShare`, 센서 정보에는 상태 안내 `notice`가 붙습니다.

## 소음 데이터

매시 25분에 지난 3시간의 S-DoT 소음을 다시 받아 등록 센서 값만 저장합니다. 대시 형식 행은 하루치가 다음 날 00:18~00:21에 올라오므로, 00:35에 어제 하루치를 다시 받고 00:50에 어제 등급을 확정합니다. 00:05에는 그제를 다시 받아 시간별 값을 보충합니다. 지난 주간 CSV는 `import` 프로필로 넣습니다.

```bash
./gradlew bootJar
```

```bash
java -jar build/libs/golmok-backend-*-SNAPSHOT.jar --spring.profiles.active=local,import --golmok.import.files=/path/a.csv,/path/b.csv
```

모든 파일을 넣은 뒤 파일들이 18~24시를 다 덮는 날짜만 한 번에 등급을 매깁니다. 범위를 직접 정하려면 `--golmok.import.grade-from=2026-11-03 --golmok.import.grade-to=2026-11-30`을 붙입니다. 끝나면 건너뛴 날짜와 이유, 버린 행 수, 골목별 저녁 소음 분포를 로그로 남깁니다.

자세한 규칙은 [docs/sdot-api.md](docs/sdot-api.md)에 있습니다.

## 시연 데이터

`demo` 프로필은 장부가 비어 있을 때만 골목 1, 2에 2026-09~12월 입금·지출 전표를 넣습니다. 지출은 `council-01`이 기안하고 `council-02`가 승인하며, 골목 1의 10월 청소비 오기입 1건을 역분개하고 바로잡은 전표가 들어 있습니다. 오늘 이후 날짜는 넣지 않습니다. `prod` 프로필과 함께 켜면 기동하지 않습니다.

```bash
java -jar build/libs/golmok-backend-*-SNAPSHOT.jar --spring.profiles.active=local,demo
```

## curl 예시: 입금 → 지출 기안·승인 → 영수증 조회 → 역분개 기안·승인

`.env`의 비밀번호를 셸로 불러옵니다.

```bash
set -a; . ./.env; set +a
```

1. council-01이 상인 분담금 15만 원 입금 (거래일 12월 1일)

```bash
curl -s -X POST localhost:8080/api/admin/fund/deposits \
  -u council-01:$COUNCIL1_PASSWORD \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: deposit-2026-12-001' \
  -d '{"alleyId":1,"account":"MERCHANT_CONTRIBUTION","amount":150000,"memo":"12월 상인 분담금","transactedOn":"2026-12-01"}'
```

2. council-01이 청소비 4만 원 지출 기안 (응답의 `id`가 기안 번호)

```bash
curl -s -X POST localhost:8080/api/admin/fund/expenses \
  -u council-01:$COUNCIL1_PASSWORD \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: expense-2026-12-001' \
  -d '{"alleyId":1,"account":"CLEANING","amount":40000,"memo":"골목 야간 청소"}'
```

3. 결재 대기 목록 확인

```bash
curl -s localhost:8080/api/admin/fund/approvals -u council-02:$COUNCIL2_PASSWORD
```

4. council-01이 직접 승인하면 403 `SELF_APPROVAL_NOT_ALLOWED`

```bash
curl -s -X POST localhost:8080/api/admin/fund/approvals/1/approve \
  -u council-01:$COUNCIL1_PASSWORD \
  -H 'Idempotency-Key: approve-1-a'
```

5. council-02가 승인하면 지출 전표가 생기고 `entry.receiptNo`가 나옵니다

```bash
curl -s -X POST localhost:8080/api/admin/fund/approvals/1/approve \
  -u council-02:$COUNCIL2_PASSWORD \
  -H 'Idempotency-Key: approve-1-b'
```

6. 영수증 조회 (`R-2-xxxxxxxx`를 5번 응답의 `entry.receiptNo`로 바꿉니다)

```bash
curl -s localhost:8080/api/public/receipts/R-2-xxxxxxxx
```

`valid`가 `true`면 영수증 번호의 해시 접두어, 저장된 해시와 재계산 해시, 1번 전표부터 이 전표까지의 체인 연결이 모두 맞는 것입니다. `hashCheck.canonical`에 해시 계산에 쓴 v1 원문이 들어 있습니다.

7. council-02가 지출 전표(seq 2)의 역분개를 기안합니다. 이 단계에서는 전표가 생기지 않습니다

```bash
curl -s -X POST localhost:8080/api/admin/fund/entries/2/reversals \
  -u council-02:$COUNCIL2_PASSWORD \
  -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: reversal-2-001' \
  -d '{"reason":"증빙 금액 오기입"}'
```

8. council-01이 승인하면 역분개 전표(seq 3)가 생깁니다

```bash
curl -s -X POST localhost:8080/api/admin/fund/approvals/2/approve \
  -u council-01:$COUNCIL1_PASSWORD \
  -H 'Idempotency-Key: approve-2-a'
```

9. 잔액과 거래일별 목록 확인 (역분개로 15만 원 복구)

```bash
curl -s localhost:8080/api/public/alleys/1/fund/summary
```

```bash
curl -s 'localhost:8080/api/public/alleys/1/fund/entries?from=2026-12-01&to=2026-12-31'
```

## 테스트

Docker가 실행 중이어야 합니다. 통합 테스트는 Testcontainers로 PostgreSQL 16과 Redis 7을 띄우고, 운영과 같이 `golmok_app` 계정으로 접속합니다.

```bash
./gradlew build
```

## 컨테이너 이미지

`main`에 push되면 CI가 테스트를 통과한 뒤 `ghcr.io/dorandoran-golmok/golmok-backend`에 `:sha-<짧은 sha>`와 `:latest`를 올립니다. 운영 compose와 배포는 golmok-infra 레포에서 관리합니다.

```bash
docker build -t golmok-backend .
```
