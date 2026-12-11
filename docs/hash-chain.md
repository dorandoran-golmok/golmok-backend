# 기금 장부 해시체인 규격 v1

골목상생기금의 모든 전표는 앞 전표의 해시를 포함해 하나의 체인으로 이어집니다. 이 문서는 주민과 심사위원이 서버를 믿지 않고도 전표 해시를 직접 재계산할 수 있도록 계산 규칙을 정의합니다. 서버 구현(`ChainHasher`)과 이 문서가 다르면 버그이며, 문서가 기준입니다.

## 1. 해시 공식

```
h_n = SHA256( prevHashHex + "\n" + canonical(entry_n) )
```

- 입력 문자열은 UTF-8로 인코딩합니다.
- 결과는 소문자 hex 64자입니다.
- `prevHashHex`는 바로 앞 전표의 해시입니다. 첫 전표(seq=1)의 `prevHashHex`는 `0`을 64개 이어 붙인 문자열입니다.

```
0000000000000000000000000000000000000000000000000000000000000000
```

- 체인은 골목과 관계없이 전체 전표에 하나입니다. seq는 1부터 빈 번호 없이 증가합니다.

## 2. canonical(entry)

아래 항목을 이 순서대로 한 줄씩 쓰고 줄바꿈 문자 `\n`(LF, 0x0A) 하나로 잇습니다. 마지막 줄(`approvedBy=`) 뒤에는 줄바꿈을 붙이지 않습니다.

```
v=1
seq=<10진수>
occurredAt=<UTC ISO-8601, 마이크로초 6자리 고정, Z로 끝남>
transactedOn=<YYYY-MM-DD>
alleyId=<10진수>
line=<lineNo>|<ACCOUNT_CODE>|<DEBIT|CREDIT>|<amount>
memo=<memo, 없으면 빈 문자열>
evidenceHash=<hex, 없으면 빈 문자열>
reversalOf=<seq, 없으면 빈 문자열>
recordedBy=<기록자 ID>
approvedBy=<승인자 ID, 없으면 빈 문자열>
```

| 항목 | 규칙 |
|---|---|
| `v` | 규격 버전. 이 문서는 `1` |
| `seq` | 전표 순번. 10진수, 앞에 0을 붙이지 않음 |
| `occurredAt` | 서버가 전표를 체인에 기록한 시각. `yyyy-MM-ddTHH:mm:ss.SSSSSSZ` 형식. 항상 UTC, 소수점 아래 정확히 6자리. 예: `2026-12-08T03:15:30.123456Z` |
| `transactedOn` | 실제 돈이 오간 날짜(거래일). `YYYY-MM-DD`. 아래 "거래일" 참고 |
| `alleyId` | 골목 ID. 10진수 |
| `line` | 분개 1개당 1줄. `lineNo` 오름차순. 구분자는 `\|`. 분개 수만큼 반복 |
| `amount` | 원 단위 정수. 쉼표·소수점·통화 기호 없음 |
| `memo` | 메모 원문. 없으면 `memo=`로 끝남. 역분개 전표는 역분개 사유가 들어감. 줄바꿈(`\n`, `\r`)은 들어갈 수 없음 |
| `evidenceHash` | 증빙 원본(영수증 사진 등)의 SHA-256 소문자 hex 64자. 없으면 빈 문자열 |
| `reversalOf` | 역분개 전표일 때 원 전표의 seq. 아니면 빈 문자열 |
| `recordedBy` | 기록자. 입금은 입금을 기록한 담당자, 지출·역분개는 기안자. 비어 있을 수 없음 |
| `approvedBy` | 승인자. 지출·역분개는 승인한 담당자, 입금은 빈 문자열. 있으면 `recordedBy`와 항상 다름 |

`recordedBy`, `approvedBy`에는 줄바꿈과 `|`가 들어갈 수 없습니다. 서버 도메인과 DB CHECK 제약이 함께 거부하므로 canonical의 줄 구분이 깨지지 않습니다.

### 계정 코드

| ACCOUNT_CODE | 계정 | 구분 |
|---|---|---|
| `FUND_DEPOSIT` | 기금 예치금 | 자산 |
| `MERCHANT_CONTRIBUTION` | 상인 분담금 | 수입 |
| `FINANCIAL_INSTITUTION_CONTRIBUTION` | 금융기관 출연금 | 수입 |
| `SEOUL_MATCHING` | 서울시 매칭 | 수입 |
| `OPEN_RESTROOM` | 개방화장실 | 비용 |
| `CLEANING` | 청소 | 비용 |
| `SOUNDPROOFING` | 방음 | 비용 |

### 시각 정밀도

서버는 `occurredAt`을 저장하기 전에 마이크로초 단위로 자릅니다. PostgreSQL `timestamptz`가 마이크로초까지만 저장하므로, 자르지 않으면 DB에서 다시 읽은 값으로 재계산한 해시가 저장된 해시와 달라집니다. 공개 API가 돌려주는 `occurredAt`은 끝자리 0이 생략될 수 있으니 소수점 아래를 6자리로 채워 씁니다(`...:00Z` → `...:00.000000Z`, `...:30.12Z` → `...:30.120000Z`).

### 거래일

`occurredAt`은 서버 기록 시각이고 `transactedOn`은 실제 거래가 일어난 날짜입니다. 날짜 기준은 모두 한국 시간(Asia/Seoul)입니다.

| 전표 | transactedOn |
|---|---|
| 입금 | 요청 본문의 `transactedOn`. 없으면 기록한 날(KST) |
| 지출 | 기안할 때 정한 날짜. 없으면 기안한 날(KST). 승인 시각과 무관 |
| 역분개 | 승인한 날(KST) |

`transactedOn`은 `occurredAt`의 KST 날짜보다 늦을 수 없습니다. 미래 날짜는 API가 400으로 거부하고 DB CHECK도 막습니다. 과거 날짜에는 하한이 없습니다.

### 기록자 ID

`recordedBy`, `approvedBy`에는 사람 이름이나 로그인 계정이 아니라 협의체 위원의 공개 코드가 들어갑니다. 해시 입력도 이 코드입니다.

| 단계 | 값 | 예 |
|---|---|---|
| 지금(임시 HTTP Basic) | 임시 계정 아이디 = 공개 코드 | `council-01`, `council-02` |
| P1(카카오 로그인) | 협의체가 정한 위원 공개 코드 | `council-01` |

- 카카오 회원 ID나 DB 내부 PK는 넣지 않습니다. 해시 입력은 영원히 공개되고 바꿀 수 없으므로, 외부 서비스 식별자나 내부 번호가 새어 나가면 되돌릴 수 없습니다.
- 위원 이름은 해시 입력에 넣지 않습니다. 이름이 바뀌거나 표기를 고쳐도 과거 전표의 해시가 그대로여야 하기 때문입니다.
- P1부터 공개 API는 이름을 함께 보여 주되, 해시 재계산에는 `id`만 씁니다.

```json
{"recordedBy": {"id": "council-01", "name": "<위원 이름>"}}
```

- 같은 위원의 코드는 바꾸지 않습니다. 위원이 바뀌면 새 코드를 발급합니다.

## 3. 재계산 예시

아래 세 전표는 서버 테스트(`ChainHasherGoldenTest`)의 고정 입력과 같습니다. 전표 2의 증빙 해시는 문자열 `receipt-photo`의 SHA-256입니다.

### 전표 1: 상인 분담금 입금

canonical:

```
v=1
seq=1
occurredAt=2026-12-08T03:15:30.123456Z
transactedOn=2026-12-01
alleyId=1
line=1|FUND_DEPOSIT|DEBIT|150000
line=2|MERCHANT_CONTRIBUTION|CREDIT|150000
memo=12월 상인 분담금
evidenceHash=
reversalOf=
recordedBy=council-01
approvedBy=
```

prevHash: `0000000000000000000000000000000000000000000000000000000000000000`

hash: `a9413f1a3ecf0975cfb1b50935b9bc9a27dd7d625bf797952fc2b1e1302ca0c7`

영수증 번호: `R-1-a9413f1a`

### 전표 2: 청소비 지출 (증빙 해시, 승인자 있음)

canonical:

```
v=1
seq=2
occurredAt=2026-12-08T04:00:00.000000Z
transactedOn=2026-12-07
alleyId=1
line=1|CLEANING|DEBIT|40000
line=2|FUND_DEPOSIT|CREDIT|40000
memo=골목 야간 청소
evidenceHash=5eaf7dd35e0183dfaa7e7f29821adaf3d502ae35d3af99074b6a7c279f89607c
reversalOf=
recordedBy=council-01
approvedBy=council-02
```

prevHash: `a9413f1a3ecf0975cfb1b50935b9bc9a27dd7d625bf797952fc2b1e1302ca0c7`

hash: `fdca9a9130fca7f5c7a009a3a4aa5931b38c2508b97d3b4a30a570d3dcd67cfd`

### 전표 3: 전표 2의 역분개

council-02가 기안하고 council-01이 승인했습니다. 역분개 사유가 `memo`에 들어갑니다.

canonical:

```
v=1
seq=3
occurredAt=2026-12-08T04:30:00.000001Z
transactedOn=2026-12-08
alleyId=1
line=1|CLEANING|CREDIT|40000
line=2|FUND_DEPOSIT|DEBIT|40000
memo=증빙 금액 오기입
evidenceHash=
reversalOf=2
recordedBy=council-02
approvedBy=council-01
```

prevHash: `fdca9a9130fca7f5c7a009a3a4aa5931b38c2508b97d3b4a30a570d3dcd67cfd`

hash: `9555793e765614fce7fb5f0f46595da397eb4922eb5a640e49617102035d60ae`

### 셸로 재계산 (bash, coreutils)

```bash
PREV=0000000000000000000000000000000000000000000000000000000000000000
CANON=$'v=1\nseq=1\noccurredAt=2026-12-08T03:15:30.123456Z\ntransactedOn=2026-12-01\nalleyId=1\nline=1|FUND_DEPOSIT|DEBIT|150000\nline=2|MERCHANT_CONTRIBUTION|CREDIT|150000\nmemo=12월 상인 분담금\nevidenceHash=\nreversalOf=\nrecordedBy=council-01\napprovedBy='
printf '%s\n%s' "$PREV" "$CANON" | sha256sum
```

출력: `a9413f1a3ecf0975cfb1b50935b9bc9a27dd7d625bf797952fc2b1e1302ca0c7  -`

macOS는 `sha256sum` 대신 `shasum -a 256`을 씁니다. 터미널 인코딩이 UTF-8이어야 한글 메모의 해시가 맞습니다.

영수증 조회 응답의 `hashCheck.canonical`을 그대로 쓰면 canonical을 직접 만들지 않아도 됩니다.

```bash
curl -s localhost:8080/api/public/receipts/R-1-xxxxxxxx \
  | jq -j '.entry.prevHash + "\n" + .hashCheck.canonical' | sha256sum
```

### Python으로 공개 API 응답 검증

`GET /api/public/alleys/{id}/fund/entries`의 `items` 원소 하나, 또는 `GET /api/public/receipts/{receiptNo}`의 `entry`를 넣으면 해시를 재계산합니다. 기록자와 승인자는 응답의 `actors` 객체에 들어 있습니다.

```python
import hashlib
from datetime import datetime, timezone

def occurred_at(value: str) -> str:
    dt = datetime.fromisoformat(value.replace("Z", "+00:00")).astimezone(timezone.utc)
    return dt.strftime("%Y-%m-%dT%H:%M:%S.%fZ")

def canonical(entry: dict) -> str:
    rows = [
        "v=1",
        f"seq={entry['seq']}",
        f"occurredAt={occurred_at(entry['occurredAt'])}",
        f"transactedOn={entry['transactedOn']}",
        f"alleyId={entry['alleyId']}",
    ]
    for line in sorted(entry["lines"], key=lambda l: l["lineNo"]):
        rows.append(f"line={line['lineNo']}|{line['account']}|{line['side']}|{line['amount']}")
    rows.append(f"memo={entry.get('memo') or ''}")
    rows.append(f"evidenceHash={entry.get('evidenceHash') or ''}")
    reversal_of = entry.get("reversalOf")
    rows.append(f"reversalOf={'' if reversal_of is None else reversal_of}")
    actors = entry["actors"]
    rows.append(f"recordedBy={actors['recordedBy']}")
    rows.append(f"approvedBy={actors.get('approvedBy') or ''}")
    return "\n".join(rows)

def entry_hash(entry: dict) -> str:
    data = entry["prevHash"] + "\n" + canonical(entry)
    return hashlib.sha256(data.encode("utf-8")).hexdigest()
```

`entry_hash(entry) == entry["hash"]`이면 해당 전표 내용이 해시와 일치합니다. 체인 전체를 검증하려면 seq=1부터 순서대로 다음을 확인합니다.

1. seq가 1부터 빈 번호 없이 이어진다.
2. 첫 전표의 `prevHash`는 `0` × 64, 이후 전표의 `prevHash`는 바로 앞 전표의 `hash`와 같다.
3. 모든 전표에서 `entry_hash(entry) == entry["hash"]`.

## 4. 영수증 번호

```
R-{seq}-{hash 앞 8자}
```

예: `R-1-a9413f1a`. 영수증 조회 API는 형식을 검사하고, 해시 앞 8자가 현재 저장된 전표 해시와 맞는지도 함께 돌려줍니다. 주민이 가진 영수증 번호의 접두어가 현재 해시와 다르면 발급 이후 전표가 다시 계산된 것입니다.

## 5. 일별 앵커

내부 재계산만으로는 DB 권한이 있는 운영자가 체인 전체를 다시 계산해 덮어쓰는 경우를 막을 수 없습니다. 그래서 서버는 매일 00:40(KST)에 그 시점의 체인 끝 seq와 해시를 `GET /api/public/anchors`에 남깁니다. 과거 앵커의 해시가 현재 체인의 같은 seq 해시와 다르면 체인이 다시 계산된 것입니다. 앵커를 외부 공개 저장소에 커밋하는 단계는 이후 작업에서 추가합니다.

## 6. 장부 불변성

- 전표(`journal_entry`)와 분개(`ledger_line`)는 DB 트리거로 UPDATE·DELETE·TRUNCATE를 막습니다.
- 잘못된 기록은 원 전표를 고치지 않고, 차변과 대변을 뒤집은 역분개 전표를 새로 체인에 추가해 바로잡습니다. 역분개도 지출처럼 기안과 다른 담당자의 승인을 거쳐야 전표가 됩니다.
- 애플리케이션은 장부 테이블에 SELECT·INSERT 권한만 가진 계정으로 접속합니다. 트리거를 끄거나 행을 고치는 권한은 마이그레이션 전용 소유자 계정에만 있습니다. 자세한 내용은 [db-roles.md](db-roles.md)에 있습니다.
