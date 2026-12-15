# R01 — 멤버십 주기 재검증과 Apple 이력 복구

## A. 착수·범위

기준 HEAD는 `947e2c336ff63afe6daa8da0f04899e6d286e7af`이며 착수 작업 트리와 index는 깨끗했다. 적용 AGENTS.md는 저장소·상위 경로에서 발견되지 않았다. Medium 재현의 확정 계약 누락을 보완하며 운영 활성화·실제 공급자/FE 연결·커밋/push는 범위 밖이다. 이전 909개 검사는 이번 성공 근거로 사용하지 않는다. 1,772개 추적 파일 hash와 착수 상태는 `BE/build/reports/membership-refresh-stage7/baseline.json`에 보존했다.

## B. 저장 구조 변경 제안과 승인

MEM-07은 계정별 공급자 적용을 직렬화할 임대·세대와 계정 오류를 이미 갖고 있다. MEM-04는 공급자 관측 시각과 Google ack 전용 시도/예약을 갖지만 구독별 재조회 실패·Retry-After·진행 순서는 없다. ack 열에 재조회 상태를 섞지 않는다. 계정 전체를 하나의 긴 작업으로 처리하면 구독 수에 비례한 외부 호출 동안 다른 계정이 지연되고, 제한한 앞쪽 구독이 반복 실패하면 뒤쪽 구독이 진행하지 못할 수 있다. 한 구독당 한 claim·최대 10초 HTTP·별도 반영 거래를 사용하기 위해 아래 확장을 제안한다.

### B.1 V5 초안의 구체적 변경

기존 000/010/020/030 및 Flyway V1~V4 checksum은 보존한다. 신규 원본 `040_membership_refresh.sql`을 V5로 생성하는 확장안을 적용 대상으로 제안하며, 제안 당시 아래 SQL은 미실행이었다. 이후 사용자가 “너가 추천하는 방향으로 하자”로 V5 확장과 격리 검증을 승인했다. 실제 명명 제약·한글 주석을 포함한 원본은 `040_membership_refresh.sql`이다.

```sql
ALTER TABLE app.subscription
  ADD COLUMN refresh_next_at timestamptz(3),
  ADD COLUMN refresh_attempts integer NOT NULL DEFAULT 0 CHECK (refresh_attempts >= 0),
  ADD COLUMN refresh_first_failed_at timestamptz(3),
  ADD COLUMN refresh_error_code varchar(64);
CREATE INDEX subscription_refresh_due_idx
  ON app.subscription(refresh_next_at,id) WHERE refresh_next_at IS NOT NULL;

CREATE TABLE app.apple_history_scan (
  id uuid PRIMARY KEY,
  app_identifier varchar(255) NOT NULL,
  environment varchar(16) NOT NULL CHECK (environment IN ('sandbox','production')),
  kind varchar(16) NOT NULL CHECK (kind IN ('notifications','transactions')),
  subscription_id uuid,
  user_id uuid,
  window_start timestamptz(3),
  window_end timestamptz(3),
  completed_through timestamptz(3),
  cursor_ciphertext bytea CHECK (octet_length(cursor_ciphertext) <= 16384),
  version bigint NOT NULL DEFAULT 1 CHECK (version BETWEEN 1 AND 9007199254740991),
  lease_token uuid,
  lease_until timestamptz(3),
  attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  first_failed_at timestamptz(3),
  next_attempt_at timestamptz(3),
  last_error_code varchar(64),
  created_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at timestamptz(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE NULLS NOT DISTINCT (app_identifier,environment,kind,subscription_id),
  FOREIGN KEY (subscription_id,user_id) REFERENCES app.subscription(id,user_id)
    ON DELETE NO ACTION,
  CHECK ((kind='notifications' AND subscription_id IS NULL AND user_id IS NULL)
      OR (kind='transactions' AND subscription_id IS NOT NULL AND user_id IS NOT NULL)),
  CHECK (num_nonnulls(lease_token,lease_until) IN (0,2)),
  CHECK (num_nonnulls(window_start,window_end) IN (0,2)),
  CHECK (window_end IS NULL OR window_end > window_start),
  CHECK (updated_at >= created_at)
);
CREATE INDEX apple_history_scan_due_idx
  ON app.apple_history_scan(next_attempt_at,id) WHERE next_attempt_at IS NOT NULL;
```

**제안 후 비용 검토:** 위 초안의 `subscription_refresh_due_idx`는 최초 발견 OR 조건을 포함한 실제 후보 계획에서 사용되지 않았다. 대표 2,000개 미래 구독에서 실제 순차 검사 비용을 기록하고 최종 V5에서는 이 불필요한 인덱스를 제외했다. `apple_history_scan_due_idx`는 실제 후보 계획에 사용되어 유지한다. 운영 대용량의 성능 보장으로 해석하지 않는다.

적용 시 전체 신규 열/테이블에 DB-DOC-001 한글 COMMENT와 명명된 제약을 포함한다. 별도의 자격·거래·receipt를 만들지 않는다. subscription 재조회는 MEM-07 임대를 그대로 사용하고 현재 관측은 기존 VerifiedSubscriptionLedger로 반영한다. 주기 재조회 신규 열은 `null` 예약으로 추가하고 명시적으로 활성화한 실행에서만 기존 구독을 작은 batch로 예약한다. 최초 대상은 검증된 active/grace/pending/unknown과 조회 종료 표식이 없는 배포 범위의 구독이다. 정상 갱신은 15분 또는 유효 종료 직전의 이른 시각, 실패는 1/5/30/300초 뒤 15분과 Retry-After를 적용한다. 버전 상한·확정 조회 종료는 원본 보존과 경보/정지로 구분한다.

Apple notifications scan은 앱·환경별 고정 조회 구간과 페이지 token을 저장한다. 각 서명 통지를 기존 inbox로 영속 접수한 뒤에만 페이지 checkpoint를 진행한다. 중간 실패 시 같은 페이지를 재조회하여 기존 event 유일 키로 합류한다. transactions scan은 이미 소유가 검증된 구독 계열에만 연결하고 revision을 보존한다. 과거 거래의 검증 기록 보충과 현재 상태 재조회/자격 반영을 분리한다. cursor는 기존 암호화 키 경계로 저장하며 로그/공개 응답에 노출하지 않는다.

### B.2 데이터 영향·초기화·전환·복구

- 기존 구독·거래·명령·자격 값을 덮어쓰지 않는 additive migration이다. 새 열의 기존 행 값은 null/0이며 새 scan 테이블은 비어 있다. 운영 초기 스캔 시작일·이력 범위는 명시 설정으로 제공해야 하고 운영 작업은 기본 비활성이다.
- PostgreSQL의 ALTER TABLE과 신규 partial index는 짧은 DB DDL 거래에서 적용된다. 격리 V4→V5 이행과 대표 조회 비용을 검증한다. 운영 데이터 규모는 미확인이다. 실제 적용 전 행 수·부하를 확인하고 필요하면 index를 별도 concurrent migration으로 분리한다.
- 구버전 서버는 신규 nullable/default 열을 무시할 수 있다. 신규 worker를 비활성한 상태로 확장한 뒤 검증하고, 명시적 예약 batch를 켜는 순서다. 신규 worker를 끄면 기존 API/검증 경로로 복귀하며 추가된 진행 기록은 보존한다. 적용된 V5를 삭제하거나 repair하지 않는다.
- 구독별 최초 작업은 배포 범위·상태에 맞는 예약 시각/ID 순 후보 최대24개에서 발견하고 계정·구독 잠금 후 한 건씩 확보한다. 별도 데이터 backfill 없이 재시작하며 이미 예약한 원본을 덮지 않는다. Apple notification 초기 구간은 공급자 조회 가능 기간과 명시 설정을 대조하며 기간 이전 누락을 복구했다고 주장하지 않는다. history의 페이지 완료와 전체 구간 완료를 구분한다.
- 빈 DB V1~V5, V4 합성 기존 데이터→V5, 제약 위반 반례·FK·한글 주석·index 계획·migration 재검증과 데이터 보존을 시험한다. 실제 운영 DB에는 적용하지 않는다.

**확인 사유:** 사용자 지시의 “새 스키마가 필요하면 … 구체적인 신규 migration 안·기존 데이터 영향·초기화·복구·검증 방안을 먼저 준비해서 별도 확인”에 따른다. 승인 전에는 공급자 adapter만 수정했다. 승인 후 신규 V5를 제품 migration에 연결했으며 운영 DB 적용이나 worker 운영 활성화는 승인 범위에 포함하지 않는다.

## C. 공식 근거와 독립 작업

2026-12-15 Apple 공식 문서에서 notification history는 원래 전송 당시 상태이며 현재 상태와 다를 수 있고, 페이지 token/revision을 다음 요청에 전달해야 함을 확인했다. 공식 문서 열람은 실제 공급자 API 접속과 별개다.

- [Get Notification History](https://developer.apple.com/documentation/appstoreserverapi/get-notification-history)
- [NotificationHistoryResponse](https://developer.apple.com/documentation/appstoreserverapi/notificationhistoryresponse)
- [Get Transaction History](https://developer.apple.com/documentation/appstoreserverapi/get-transaction-history)
- [HistoryResponse](https://developer.apple.com/documentation/appstoreserverapi/historyresponse)

## D. 실행·실패·수정·잔여

최종 수정본 검증까지 완료했다. 실행 산출물은 `BE/build/reports/membership-refresh-stage7`에 보존한다.

- `compile`: 05:36:39~05:37:17 UTC, exit 0. 제품과 시험 컴파일 성공·실행 전후 기록 입력 차이0. 이후 기능/시험 변경 전 실행이므로 최종 검증으로 사용하지 않는다.
- `targeted`: 2026-12-15 05:40:41~05:41:18 UTC, exit 1. 새 시험에서 전용 DB 변수 `db`를 `database`로 잘못 참조하여 compileTestKotlin 실패. 제품 통합·migration·schema 검사는 미실행. 원래 컴파일 오류 로그를 보존하고 이름을 수정했다. 별도 검토에서 이력 응답의 합성 appAppleId도 기존 서명 설정 4321과 일치시켰다.
- `format`: 05:46:36~05:48:43 UTC, exit 0. 신규 제품/시험 형식을 적용했고 실행 중 Supabase 호환 시험의 V5 카탈로그 기대도 변경된 입력6개에 기록했다. 실제 supabaseTest는 실행하지 않았다.
- `targeted2`: 05:41:37~05:46:02 UTC, exit 1. 신규 기능 10개 중 9개 통과, Google 종료 오류 fixture가 adapter가 인정하는 `subscriptionNoLongerAvailable` 대신 `subscriptionExpired`를 사용해 종료 표식 기대가 실패했다. fixture를 확정된 기존 계약에 맞췄다. 또한 클래스 종료 검사가 전체 읽기 경로 표본을 요구하므로 메서드 필터 실행의 OpenAPI 검사도 실패했다. 검사기를 완화하지 않고 후속은 읽기 클래스 전체를 실행했다. 이 실행의 migration/schema gate는 선행 실패로 미실행이다.
- `focused`: 05:49:14~05:58:55 UTC, exit 1. 단위83·architecture3·문서2·migration5·schema1 통과, 읽기 통합222개 중221 통과. R01 신규15개는 모두 통과했으나 기존 음원 임대 복구에서 expected ready/actual preparing 실패가 있었다. 전용 DB의 조각 sending/attempts1/검증 bytes 부재와 안전한 지연 경보를 `audio-failure-observation.json`에 남겼다. 대역의 최초 MP3 생성(최대10초)이 HTTP 조회(4초) 안에 들어가던 시험 장치 경계를 발견해 시작 전에 동일 합성 bytes를 준비하도록 변경했다. 제품 timeout·ready 기대·합성 중복 방지 검증은 변경하지 않는다. 이 수정과 재실행으로 영향 여부를 별도 확인한다.
- `review-reproduction`: 05:59:35~06:01:01 UTC, exit 1. 음원 시험 장치 수정 뒤 기존 임대 복구는 통과했다. worker 소실 2회 뒤 attempts 기대2/실제0, 최대20건 매핑 조회 기대1/실제20의 제품 결함을 재현했다. 메서드 필터 실행의 전체 OpenAPI 표본 부족 실패도 그대로 보존했다.
- `review-boundaries`: 06:06:37~06:07:25 UTC, exit 1. 시도 선기록과 배치 매핑 수정 뒤 매핑 조회1회(총읽기34·쓰기25·HTTP1)를 확인했다. 새 요청 세대로 넘길 때 최초 실패 시각이 null로 소실되고, 2^64+4321 앱 ID가 4321로 절삭되어 통과하는 추가 결함 2건을 실제 대역/PG로 재현했다. 전체 표본 부족의 종료 검사 실패는 동일한 제한이며 기대값을 완화하지 않았다.
- `format-final`: 06:07:44~06:08:02 UTC, exit 0. 신규 repository 형식 적용. 후속 최종 검사는 모든 필터를 제거하고 전체 세트로 실행한다.

- `final` 1차 전체 검사: 06:08:15~06:16:26 UTC, exit 0. JUnit928(단위83·문서2·architecture3·통합834·migration5·schema1), 실패/오류/skip0. R01 통합18개와 신규 V5 이행1개를 포함한다. 입력343개 실행 전후 차이0, 클래스999개/JAR 바이트 일치. 후속 연결 검토에서 같은 구독의 복원 성공 뒤 주기 실패 표시 해소를 추가 재현하므로 이 실행을 최종 수정본의 근거로 승격하지 않는다. `final-summary.json`에 당시 결과를 보존한다.

- `restoration-reproduction`: 06:17:38~06:18:38 UTC, exit 1. 실제 MEM-006 복원 complete와 Member 효력 유지 뒤 MEM-002의 refreshStatus 기대idle/실제error를 재현했다. 동일 구독을 공통 경로에서 다시 검증해도 새 주기 오류 열을 정리하지 않던 연결 누락이다. 선택 실행의 전체 HTTP 표본 부족도 별도 실패로 보존한다.

실행 환경은 Corretto21.0.5.11.1, Wrapper8.14.3, Docker client/server28.5.1, 확인한 `unix:///Users/jaegeunsong/.docker/run/docker.sock`다. 고정 이미지 `docker.io/library/postgres:17.12-bookworm` pull 성공, digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`. DB는 기존 IsolatedDatabase의 loopback 임시 포트·`kostolany_integration_stage7`·전용 컨테이너 볼륨이며 finally에서 생성한 컨테이너/볼륨만 제거한다. Auth/JWKS/공급자 대역도 loopback 임시 포트다. 아직 실제 공급자 호출은 없다.

 조건부 9행·6사안 CA-P03·MM-P01·MM-U01·NS-U01·NS-U02·NS-U03은 유지한다. CA-F17과 MM-F15는 동일 CA-P03이며 이번 작업으로 해소하지 않는다.


### D.1 별도 재검토의 제품 발견과 수정

| 발견 | 영향·규칙 | 수정 전 근거 → 수정 |
| --- | --- | --- |
| R01-F01 중간: 프로세스 소실의 시도 누락 | 반복 소실 때 10회/1시간 경보 판단 누락, BE-PIPE-004·영역 §5 | claim2회/attempts0. 구독·history 모두 호출 전에 attempts를 확정하고 소실 임대의 기한을 최초 미확정 기준으로 보존 |
| R01-F02 중간: 이력 페이지 상품 N+1 | 공급자 최대20건에서 같은 매핑 SQL20회, BE-QUERY-001 | `review-reproduction` reads53/writes25/HTTP1/mapping20 → `mapHistory`로 한 번에 매핑, 동일 20건 `review-boundaries` reads34/writes25/HTTP1/mapping1 |
| R01-F03 중간: 세대 교체 시 최초 실패 소실 | 이전 claim snapshot으로 새 실패 진단을 덮음, BE-TX-003·§5 | lost worker 뒤 요청 generation 증가 시 nonnull→null. `defer`가 next/error만 변경하여 이미 확정된 attempts/firstFailed를 보존 |
| R01-F04 중간: Apple 앱 ID 정수 절삭 | 큰 응답 정수를 Long으로 축소해 앱 metadata 결속 검사를 통과, BE-SEC-001 | production 빈 이력에서 2^64+4321 허용. 현재 상태·이력 모두 integral+canConvertToLong+정확한 ID 대조 적용. 정상4321/잘못된 큰 정수를 구별하는 대역 반례 |
| R01-F05 중간: 다른 현재 검증 경로의 실패 해소 누락 | 복원 성공 후에도 이전 주기 오류 표시 유지, QRY-03·API-COMPAT-001·BE-TX-001 | MEM-006 complete 후 MEM-002 idle 기대/error 실제. 공통 현재 관측 거래가 해당 구독의 실패/횟수와 정상 예약을 갱신한다. 다른 구독과 과거 이력 페이지는 이 실패를 해소하지 않음 |

실패는 별도 디렉터리에 보존한다. 기존 공급자 종료 분류와 음원 fixture의 문제는 위 실행 이력대로 구분하며, 제품의 서명 검증·HTTP 기한·전체 OpenAPI 검사·ready 기대를 완화하지 않았다. 같은 함수의 수정본 재검토에서는 호출 전/후 거래, 현재 임대·세대, 실제 공급자 호출1회, 원래 거래·다른 구독 보존과 진단 수명에 초점을 맞췄다.

## E. 원본과 규칙 추적

| 요구/규칙 | 제품 위치 | 검증 근거 및 경계 |
| --- | --- | --- |
| REQ-MEM-007/010/011·영역 §5·BE-PIPE-004 | MembershipRefreshWorker·SubscriptionRefreshTransactions, AppleHistoryWorker·AppleHistoryTransactions | 기존 구매 HTTP→검증 구독→현재 재조회 및 이력 대역. 명시 활성화 전 예약 실행 없음 |
| BE-ARCH-001/002 | membership application이 트랜잭션, 같은 모듈 repository와 기존 AccountTransactions 공개 경계 사용 | architectureTest, 기존 reading→membership 등 방향 유지, 새 HTTP/receipt/자격 원본 없음 |
| BE-TX-001~004 | claim/apply/failed와 기존 VerifiedSubscriptionLedger·PurchaseWorkRepository | AppUser→MEM07→구독 UUID→history. 짧은 claim 커밋→거래 밖 HTTP→임대/요청 세대 재검사. 독립 연결의 실제 PG 대기·commit trigger rollback |
| BE-SEC-001·API-SEC-001 | ApplePurchaseVerifier·StoreProviderHttp·PurchaseEvidenceVault | 공식 SignedDataVerifier 및 합성 신뢰 체인. 고정 host/앱/환경·인증 헤더·10초 전체 HTTP 기한·redirect/retry 차단. 페이지·공급자 키는 AES-GCM 암호문과 전용 digest 사용 |
| API-WRITE-001·API-COMPAT-001 | 기존 provider_event 유일 키, verified_transaction 유일 키, QRY-03 | 페이지 재전송은 기존 원본 합류. 기존 HTTP 115개를 늘리거나 공개 상태/DTO 계약을 바꾸지 않음. refreshStatus의 기존 error 의미에 구독별 실패 연결 |
| API-LIST-001·BE-QUERY-001·DB-INDEX-001 | 고정 이력 구간/revision, 후보24·공급자 페이지20, due SQL | 원래 필터를 매 페이지 보존. 대표2000개 미래 예약과 실제 plan/JDBC/HTTP 수 측정. 과거 이력은 현재 혜택 조회로 사용하지 않음 |
| DB-MIG-001·DB-DOC-001·SB-DB-001 | 신규040/V5, MigrationTest, SchemaCommentTest | V4 기존 데이터→V5, 이전 checksum·원본 값 유지, 실제 FK/CHECK/unique 반례, 한글 주석, 전용 migration/runtime 역할 |
| BE-DOC-001·QLT-DONE-001 | 신규 Kotlin 선언 KDoc·본 문서·runner 입력 manifest | 한글 선언 검사·형식 검사와 성공/실패/미실행 분리. 대역 성공을 실사용 공급자 성공으로 표현하지 않음 |
| SB-FILE-001·FE 상태 경계 | 기존 Storage 경로 불변, FE 변경 없음 | 새 파일 업로드·읽기 서명 없음. FE는 기존 MEM-002/005/007을 재조회하며 계정/요청 세대가 다른 늦은 응답을 폐기하는 인계 유지 |
| DB-MODEL-001·DB-AUTH-001·DB-SCHEMA-001 | MEM-04 확장·MEM-10 복합 FK/범위 CHECK | 자격/거래 원본을 중복하지 않고 Auth 사용자를 갱신하지 않음. owner 일치·NULL 쌍·안전 버전·고정 시각의 실제 SQL 위반11개 |
| BE-KT-001~003·SB-CONFIG-001·SB-AUTH-001 | 고정 JDK/Wrapper·Spring 프록시·기존 Auth 경계 | 새 의존성 없음. 실제 프록시의 짧은 JDBC 거래와 거래 밖 대역 HTTP. 일반 앱/공급자 인증 회귀 및 키 기본값 없음 |
| ENG-DESIGN-001·QLT-WORK/LOOP/TEST/GATE/OPS-001·QLT-TEST-002 | B절 승인·runner·실패 디렉터리·WORK 로그 | 편집 전 상태 확인, 수정 전 실패→변경→영향 회귀. 전용 DB/루프백·정리·경보 검증과 운영 부하/경보 수신 미검증 분리 |

주기 재조회 성공은 검증된 현재 구독과 전체 항목·거래·현재 자격 버전을 함께 확정한다. 연속 10회 또는 1시간 미확정은 경보 기준이며 결제를 확정 거절로 바꾸는 기준이 아니다. 확정 조회 종료·소유 모순·버전 상한은 보류하고, 일시적 읽기 실패는 기존 1/5/30/300초 뒤 15분 간격과 Retry-After로 계속 확인한다. 일부 공급자 실패는 해당 예약/진단만 변경하며 다른 구독의 성공분을 롤백하지 않는다. 과거 확인 결과는 기존 MEM-005에서 보존하고 현재 만료/철회 여부는 QRY-03으로 평가한다.

Apple 통지 이력의 구간 완료는 실제 페이지 접수의 완료이며 운영 이전 모든 통지의 누락 없음을 보장하지 않는다. 거래 이력은 이미 검증된 계열의 누락된 최초 기록을 보충한다. 기존 거래의 최초 확인·소유·상품·현재 구독 snapshot을 역사적 페이지로 덮지 않으며 과거 페이지의 재서명은 신규 구매나 청구가 아니다. 현재 혜택은 별도 최신 상태 조회로 수렴시킨다. `history_from`이나 공개 가입일의 완전성을 임의로 확정하지 않는다.

## F. 실제 연결 전 인계

실제 공급자 통신·키·운영 작업은 미활성이다. 배포 환경별 Apple 앱/환경·공식 신뢰 루트·서버 API 권한·Google Publisher 권한, 운영 초기 이력 시작 구간과 Apple 보존 기간 이전 누락 처리, 부하에 따른 worker 수·경보 수신·오류 조사 절차를 실제 환경에서 검증해야 한다. 재전송은 조회/동일 원본 합류이며 새 청구를 시작하지 않는다. 공급자 자체의 최신성 지연이나 통지 완전 수신을 절대 보장하지 않는다.

인증·계정 FE 연결에 앞서 개발 환경에 승인된 V5 적용과 역할/마이그레이션 이력 검증(새 `apple_history_scan`의 runtime DML 포함), 실제 Auth issuer/JWKS·앱/API origin·세션 및 초기화 계정 계약을 확인한다. 구매/공급자 실연동과 FE 로그인 기능의 완료 기준은 구분한다. 계정 A→B→A·로그아웃·늦은 응답 폐기, 기존 operationId 복구와 현재 Membership 재조회가 필요하다. 운영 활성화는 별도 요청이다. 서비스8~10·조건부9행6사안·FE/기기/실제 Supabase 검증 잔여는 유지한다.


## G. 최종 수정본 실행과 판정

`final2`: **2026-12-15 06:19:11~06:30:13 UTC, 종료 코드0**. 실제 명령·시각·343개 검증 입력 hash는 `BE/build/reports/membership-refresh-stage7/final2/execution.json`, JUnit과 전체 출력은 같은 디렉터리, 집계·JAR 대조는 `final2-summary.json`에 있다. `final`의 928개 성공 뒤 F05 재현·수정이 있어 전체 검사를 다시 실행했으며 근거 없는 동일 검사 반복이 아니다.

```sh
JAVA_HOME=/Users/jaegeunsong/Library/Java/JavaVirtualMachines/corretto-21.0.5/Contents/Home DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true python3 build/reports/membership-refresh-stage7/run.py final2 --continue formatCheck koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check bootJar --rerun
```

| 검사 | 실제 결과 |
| --- | --- |
| formatCheck | 통과 |
| koreanDocCheck | 2/2 통과 |
| architectureTest | 3/3 통과 |
| test | 83/83 통과 |
| integrationTest | 835/835 통과, R01 신규19개 포함 |
| migrationTest | 5/5 통과, V4 합성 기존 데이터→V5·반례11개 포함 |
| schemaCommentTest | 1/1 통과, 전체74테이블·854컬럼 |
| check·bootJar | 통과·JAR 재생성 |
| 총 JUnit | **929 통과, 실패0·오류0·skip0** |

기존 Spring 제품 매핑115개가 OpenAPI의 method/path 집합과 정확히 일치하는 `gGetBodyAndProductMappings`를 실제 재실행했다. 기존 구매·복원·통지·현재 자격·공개 표시·Friend Link·듣기·오프라인·사진 등 전체 통합 회귀를 실행했다. 새 HTTP 경로는 없다. 읽기 계열 실제 HTTP 표본2,707개/위반 반례132개, 사진755개/3,450개를 포함한 기존 계약 검사 모두 통과했다. 검사기별 표본은 중복 가능하므로 고유 HTTP 요청 전체 건수로 합산하지 않는다.

이번 실행은 검사 task를 실제로 수행했다. `prepareMigrations`·`processResources`·`processTestResources`는 동일 입력으로 UP-TO-DATE이며 compile/검증/JAR 생성을 대체하지 않았다. `classes`·`testClasses`는 집계 상태, Java는 NO-SOURCE다. `checkKotlinGradlePluginConfigurationErrors`의 SKIPPED는 플러그인 내부 조건이며 JUnit skip은0이다. `localEnvironmentGuardTest`의 양성3·음성12와 Python 선언 검사도 통과했다. 수정한 migration 검증은 유효 V4→V5와 실제 CHECK/FK/unique 위반을 함께 확인했다. `supabaseTest`는 미실행이며 기대 카탈로그 수만 V5로 갱신했다. 실제 Supabase 호환 검증으로 표시하지 않는다.

### G.1 비용·보존·자원

- 주기 재조회 한 건: 제품 JDBC 읽기13·쓰기6·공급자 HTTP1. 같은 관측의 경제 거래와 자격 버전은 증가하지 않는다.
- 이력 최대20건: 제품 읽기34·쓰기25·공급자 HTTP1·상품 매핑 조회1. 수정 전 동일 반례의 읽기53·매핑20을 보존했다. 시험 자료 준비/최종 확인 연결은 제품 JdbcTemplate 관측 밖이다.
- 각 2,000개 미래 예약 자료를 사용한 최종 due 계획은 구독0.705ms(순차 검사·1건 반환), history0.105ms(`apple_history_scan_due_idx`·1건 반환)였다. 원본 JSON은 `final2/query-plans.json`이다. 구독의 제안 단일 예약 인덱스는 최초 발견 OR 조건의 실제 계획에서 효용을 입증하지 못해 최종 V5에 넣지 않았다. 전체 운영 규모·부하 SLA를 이 합성 자료로 보장하지 않는다. 기존 계정별 구독 조회에는 `db_mem_04_ix_1(user_id,environment,id)`를 재사용한다.
- 환경 관측은 `final-resource-observations.json`, 종료 확인은 `cleanup.json`이다. `kostolany_integration_stage7`, PostgreSQL17.12, UTF8, `foundation_migration`/`foundation_runtime`의 superuser/createdb/createrole=false를 확인했다. 관측 포트는127.0.0.1:55001 및 후속55021 등 임시 할당이며 각 JUnit에 실제 DB 포트를 남겼다. 데이터는 전용 anonymous volume의 `/var/lib/postgresql/data`였다.
- 이번 실행 기록에서 식별한 컨테이너49개는 모두 없어졌고 관측한 볼륨2개도 제거됐다. 종료 시 실행 중 컨테이너0·Docker 볼륨0이다. 전체 삭제/prune 명령을 사용하지 않았다. 기존 `BE/build/supabase-stage7`·다른 터미널 자원은 건드리지 않았다.
- 실행 전후 검증 입력343개 변경0. 원본000~030·기존 V1~V4 생성 내용·OpenAPI·FE/Web/medium은 보존했다. 최종 제품 클래스999개가 JAR와 바이트 일치한다. 원본/생성 migration별 SHA-256은 `final2-summary.json`에 모두 기록했다.

| 최종 산출물 | SHA-256 |
| --- | --- |
| 검증 입력343개 정렬 JSON manifest | `c42858fc6a6fc01324ded3971d042ea0cb1d42ede0d2b56f6cfb0a1c4be4ff08` |
| bootJar | `90a013ec7ad8d09deb4376fcfd6ed87fb4f92ec69a2b1226760dc56b450839a1` |
| 신규040 원본 | `29d6f2883b603eeb9fcc8f5f9fdadc4f45d6364aed96293e1706ab6a9bafb4a7` |
| 생성 V5 | `426b88c8956b46efe5a2db9b713bb56316866279d43bfd7376894ba248bd58db` |

### G.2 해결 범위와 다음 단계

- **R01 구현 누락: 승인된 설계·백엔드·격리 검증 범위에서 해결.** 주기 현재 상태 재조회와 Apple 통지/거래 페이지 복구가 제품 worker·V5 원본에 연결됐다. 재현된 F01~F05를 수정했고 수정본의 해당 사례와 전체 회귀에서 추가 실패는 없었다. 절대적인 무결함 또는 전체 운영 이력 완전성을 보장하는 판정은 아니다.
- **부분 해결/실제 연결 잔여:** 공급자 공식 계약과 통제 대역까지 확인했다. 실제 Apple/Google API·운영 키·과거 보존 범위·부하·경보 수신·장애 대응과 V5 운영 적용은 미검증이다. 운영 worker는 기본 비활성이다. 실제 이력이 공급자 보존 범위를 벗어나면 자동으로 성공/완료시키지 않고 별도 조사해야 한다.
- **이번 범위의 미해결:** 검증 범위에서 재현된 미수정 결함은 없다. 운영 범위/키/경보 수신·이전 기간의 누락 처리 결정은 F절대로 남는다. 조건부9행6사안과 서비스8~10 미착수를 유지한다.
- **인증·계정 FE 연결 선행:** 비운영 Auth/JWKS·origin·redirect/딥링크와 비밀 공급 경계, V5 적용 이력/runtime 권한을 확인한 뒤 기존 `/v1/me`·bootstrap·계정 조회를 실제 adapter로 연결한다. 계정/세션/요청 세대·동일 operationId 복구·늦은 응답 폐기를 기기에서 검증한다. 이 작업을 실제 결제·주기 worker 운영 활성화와 합치지 않는다.

최종 문서를 포함한 변경 파일 hash·작업 트리 상태는 `final-worktree.json`에 기록했다. HEAD는 착수 기준 `947e2c336ff63afe6daa8da0f04899e6d286e7af` 그대로이며 index는 비어 있다. 기존 수정 이력은 보존했고 Git commit/push·배포·운영 연결은 실행하지 않았다.


## H. 사용자 요청에 따른 로컬 커밋

구현 종료 뒤 사용자가 R01 변경의 Git 커밋을 명시적으로 요청했다. 커밋 직전 검증 입력343개와 JAR hash가 `final2`의 929개 통과 결과와 같고, 검토한26개 파일에 추가 변경이 없음을 확인했다. 이번 절의 기록만 추가하고 같은 전체 검사를 반복하지 않았다. 검토한 R01 파일만 커밋 대상으로 지정하며 push·배포·운영 활성화는 하지 않는다. G절의 미커밋 문구는 구현 종료 당시 상태로 보존한다. 커밋 제목은 `feat: add membership revalidation and Apple history recovery`이며 실제 식별자는 Git 이력과 사용자 보고에서 확인한다.
