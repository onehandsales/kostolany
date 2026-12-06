# 적용·검증·복구 범위

**서비스7 계정 검증 — 2026-12-07:** [현재8개 제품 API의 실행/정적 결과](../../../TODO/BACKEND_ACCOUNT_RESULT.md#account-final-review). 실제 요청·응답을 OpenAPI와 대조하고 정규화 후 길이 확장을 검사했다. 이번 정적 재실행 출력은 BE/build/reports/account-20261206/static에 있으며 아래 과거 결과 JSON/DB 실행을 덮어쓰지 않았다.

**서비스7 후속 실행 — 2026-12-06:** [a7fb1f0 기준 C/D 실행](../../../TODO/BACKEND_FOUNDATION_RESULT.md#service7-database-execution-20261206)에서 원본DDL을 사용하는 실제Spring/일반PG·전용 로컬Supabase 시험을 수행했다. 기존 JSON은 수정하지 않았으며 이번 결과는BE/build에 분리했다. 원격프로젝트·공급자·실제 업무 연동 및 조건부9행/6사안은 미완료다. 아래 환경 승인 전 기록은 이력이다.

**최신 실행 판정:** [fd77045 기준 PostgreSQL 실제 검증](DATABASE_EXECUTION.md)과 [결과 JSON](validation/database-execution-result.json)을 따른다. 일반 PG 17.12에서 적용/카탈로그/제약/5개 독립 연결 경합/복구를 실행했다. Supabase 관리 객체는 FK 전용 fixture로 대체했으므로 플랫폼 호환성은 미검증이다. 이하 최초 통합·b22653b·6사안 보완 당시의 “미실행/환경 미변경” 기록은 과거 이력이다. 이번에는 사전 범위 안내 후 임시 prefix 빌드와 전용 cluster 검증을 수행했다.

[통합 기준](../DB_API_INTEGRATION.md) · [검토 체크리스트](../../../TODO/DB_API_INTEGRATION_CHECKLIST.md)

## 이번에 실행한 검사

작업 디렉터리는 프로젝트 루트다. 기존 Python 3과 FE의 AJV 6.15.0을 사용했으며 설치·패키지·환경 설정을 변경하지 않았다.

```sh
python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_ddl.py
node AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_openapi.cjs
python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_traceability.py
node AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_stage5_review.cjs
python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_conditional_contracts.py
```

| 검사 | 결과·범위 |
| --- | --- |
| [DDL 정적 결과](validation/ddl-static-result.json) | 원문 컬럼 대조, 추적표의 타입/NULL/default·제약/인덱스 개수, PK/FK 참조 키·삭제/지연 속성, 한 줄 한국어 주석, 식별자/괄호/인용부·동일 정의 인덱스 검사. 서비스5 재검토에서728컬럼 타입/NULL을 원문과 독립 대조하고 DDL+manifest 동시 오류2건을 추가해 부정 대조10건 |
| [OpenAPI 결과](validation/openapi-result.json) | 공식 OAS 3.0 스키마, operation/경로/parameter/ref, 요구 추적, 예시 및 누락/미지 필드·NULL/enum/단위 부정 입력 |
| [예시 279개](validation/examples.json) | 기존 상세 문서 JSON. API 본문·응답·query·오류 및 Google 해제 payload를 구별. AST-002 절의 AST-007 예시는 실제 응답 스키마에 연결 |
| [추적 JSON](validation/traceability.json) | 요구 80개·저장 73개·API 115개, 소유 참조와 원본 hash. 조회 7·비HTTP 6·내부 5는 별도 |
| [문서·추적 검사](validation/trace-result.json) | 원본 hash 변경, 요구↔API/테이블·API↔테이블 연결, Markdown/OAS 설명의 로컬 링크와 원본 앵커 검사 |
| [추가 검토 사례](validation/review-cases.json)·[수정 전후 결과](validation/review-regression-result.json) | 기존 동작에 맞는 정상24건 유지, 기존 통합본이 허용했던 모순된40건 거절. 중복·오프라인 마스킹/파일·혜택·기기·통계 상태 및 본문 버전 식별자 검사. 합성 자료이며 실제 실행 증거가 아님 |
| [서비스5 전체 재검토 사례](validation/stage5-review-cases.json)·[기준 커밋 대비 결과](validation/stage5-review-result.json) | b22653b 원본 OpenAPI를 Git에서 읽어 새63사례의 수정 전후 비교: 정상27 유지·반례36 거절. DELETE6개에 명령 필드 누락/숫자/Undo 없는 제거 등59사례. 요구80·테이블70·API115 및132개 직접 근거 파일의 현재 hash/연결은 [검토 목록](validation/stage5-review-inventory.json)에 별도 기록 |

**DDL 검사는 PostgreSQL 파서가 아니다.** 단순 구문 경계·구조 대조의 성공을 서버 문법 검사·CREATE 성공·CHECK/FK 실제 강제 성공으로 표현하지 않는다. JSON 예시가 스키마를 통과해도 서명·스토어 거래·push 수신·파일 무결성·실제 측정 성공은 검증되지 않았다. 예시의 ID·금액·날짜·`e30=`·토큰은 실행 자료가 아니다.

OpenAPI 확장 `x-length-unit`은 검증 도구에서 UTF-16/UTF-8 byte 길이를 추가 확인한다. 일반 OpenAPI validator·생성 client가 이 확장을 자동 적용하지는 않는다. 현재 권한·소유권, query와 body의 조건부 조합, JSON 중복 key, 전체 직렬화 byte 한도·페이지/집계 합계는 별도 서버 검증 의무다. 8MiB package와 최대 허용 본문/모든 자산의 실제 직렬화·기기 메모리·부하 검증은 MM-E01/LC-E01에 남긴다. 일부 자산을 빼서 성공시키지 않는다.

## 실행하지 못한 검사

2026-12-05 환경 확인에서 `psql`, `postgres`, `initdb`, `pg_ctl`이 없었고 Docker 클라이언트의 이미지 조회는 데몬 미실행으로 실패했다. Docker를 시작하거나 PostgreSQL/validator를 설치하지 않았다. 운영·공유 DB 접속과 provider 호출도 하지 않았다.

따라서 PG 17 SQL 파싱·함수 컴파일·신규 적용·실제 CHECK/unique/FK·COMMENT 카탈로그·두 세션 경합·실행 계획·역할/Data API/Storage·복구는 미실행이다. Supabase 실제 관리 Auth·RLS·서비스 역할 권한도 확인하지 않았다. 제품 FE 테스트를 다시 실행하거나 제품 코드를 바꾸지 않았다. FE/medium은 기존 1~4단계 직접 검토 기록을 사용하고 충돌 지점의 코드를 다시 확인했다.

**b22653b 기준 전체 재검토 추가:** FE27영역에 연결된 정의·검증·source/store와 관련 테스트 코드, 보관63흐름의 업무 관찰/한계까지 검토 범위를 넓혔다. [전체 결과](../../../TODO/DB_API_STAGE5_REVIEW.md)를 따른다. PostgreSQL 실행 파일 부재를 다시 확인했으며 Docker/환경을 시작·변경하지 않았다. 위 미실행 범위는 그대로다. DELETE 헤더 검사는 합성 변환 검사이며 실제 HTTP 클라이언트·서버·프록시·중복 헤더 처리 성공은 아니다.

## 재현 가능한 격리 실행 절차

다음 명령은 **이번에 실행하지 않은 절차**다. 사전에 PostgreSQL 17·UTF8과 관리 `auth.users(id uuid)`가 제공된 전용 로컬 격리 DB를 준비해야 한다. 관리 schema를 이 DDL로 흉내 내거나 실제 프로젝트를 대상으로 시험하지 않는다. 환경이 없으면 설치·설정의 필요성과 범위를 먼저 알리고 별도 작업으로 준비한다.

1. 현재 서버 주소·DB 이름·버전·UTF8·관리 Auth 선행 조건과 빈 app schema를 확인한다. 데이터가 있는 DB는 아래 신규 생성 경로를 사용하지 않는다.
2. 000과 010을 순서대로 적용한다. 020과 030은 이어서 내부 구조 검사용으로 적용하며 수집/인정/공급자 worker를 시작하지 않는다. 변경된 010/020이 있으므로 기존 DB에 030만 적용하는 upgrade 절차가 아니다.
3. [격리 DB 검증 SQL](validation/validate_database.sql)을 실행한다. 함수 Unicode/JSON 벡터, 실제 CHECK NULL 반례, unique/FK 반례, 주석의 긍정·부정 검사를 실행하고 전체 검증 데이터를 rollback한다. 73개 테이블이 없는 빈 스키마는 실패한다.
4. 아래 동시성·원자성 시나리오와 EXPLAIN을 실제 application 구현에서 검증한다. SQL 파일 존재만으로 해당 검사를 완료하지 않는다.

예시 연결은 고정된 loopback과 전용 DB 이름만 사용한다. 포트는 실제로 준비한 **격리 환경의 포트**로 확인해야 한다. 비밀번호·service key를 명령/문서에 기록하지 않는다.

```sh
psql -X 'host=127.0.0.1 port=54322 dbname=kostolany_integration_review' -v ON_ERROR_STOP=1 -f AGENT/DESIGN/DB_API_INTEGRATION/ddl/000_prerequisites.sql
psql -X 'host=127.0.0.1 port=54322 dbname=kostolany_integration_review' -v ON_ERROR_STOP=1 -f AGENT/DESIGN/DB_API_INTEGRATION/ddl/010_confirmed_structure.sql
psql -X 'host=127.0.0.1 port=54322 dbname=kostolany_integration_review' -v ON_ERROR_STOP=1 -f AGENT/DESIGN/DB_API_INTEGRATION/ddl/020_conditional_measurement.sql
psql -X 'host=127.0.0.1 port=54322 dbname=kostolany_integration_review' -v ON_ERROR_STOP=1 -f AGENT/DESIGN/DB_API_INTEGRATION/ddl/030_internal_support.sql
psql -X 'host=127.0.0.1 port=54322 dbname=kostolany_integration_review' -v ON_ERROR_STOP=1 -f AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_database.sql
```

검증 SQL의 로컬 주소/DB 이름 검사는 보조 장치이며 운영자가 환경 격리를 확인해야 한다. 서버 역할은 아직 생성·부여하지 않는다. 실제 배포 시 전용 migration owner와 runtime 역할의 최소 권한, app 비노출/Data API 설정과 Storage 별도 권한을 확인한다. 앱 소유 함수의 PUBLIC EXECUTE는 생성 후 실제 함수에서 회수한다. 스키마별 기본 REVOKE만으로 전역 기본 권한을 회수했다고 판단하지 않는다.

## 미실행 시나리오와 통과 조건

| 시나리오 | 필요한 확인 |
| --- | --- |
| 발행·응답 유실 | 같은 draft/operation 동시 발행 1건, Story/Revision/참조/receipt/초안 종결 전부 확정 또는 전부 rollback, 유실 재조회가 동일 글 반환 |
| 파일·Undo·삭제 | hold/참조 확정과 GC 경합, 준비 만료·recovery hash·외부 unknown·늦은 worker, 목록 Remove/Undo와 목록 전체 삭제/원문 접근 철회 구별 |
| 관계·응답 | 복합 parent FK, 다른 토론 부모 거절, 삭제 자리·직접 자식 표시, 개인 Block/전역 hidden, 신고+선택 차단 원자성 |
| 결제·외부 효과 | 동일 거래의 여러 명령 합류, 원래 confirmation 유지, 복원 부분 성공, 역순 통지·현재 조회 generation, 검증 전 binding 위조 격리 |
| 설치·발송 | A→B→A에서 늦은 해제/confirm/발송 결과 차단, 동일 목적지 활성 연결 1개, 발송 응답 유실 unknown·재POST 안전 범위 |
| 통계 | 동일 입력 재전송과 사용자/일 인정 중복 분리, 글별→작가 합산 조건, 미판정 입력/수집 단절 coverage, late 입력의 새 generation, 소유/철회·전체 manifest·0/null |
| 권한·성능·복구 | 실제 runtime role의 금지 쓰기/직접 Data API/Storage 접근, 페이지 크기/큰 본문 직렬화, 인덱스 EXPLAIN, DB/외부 장애·재시도·백업 복원 |

## 적용 순서·실패 복구·기존 데이터

이 SQL은 신규 스키마 생성용 통합 설계다. 이미 적용한 migration이나 기존 DB에 덮어쓰는 upgrade가 아니다. `CREATE ... IF NOT EXISTS`로 잘못된 이전 구조를 성공으로 숨기지 않는다. 기존 app schema가 있으면 000이 실패한다.

각 파일은 transaction 단위다. 010 실패는 그 파일의 생성/FK/주석을 rollback하며 이미 성공한 000은 남는다. 오류를 확인하고 아직 적용되지 않은 010을 수정·재검증한 뒤 해당 단계부터 재시도한다. 020 실패는 기본 68개를 제거하지 않는다. 이미 데이터/서비스가 붙은 뒤에는 임의 DROP CASCADE나 전체 역마이그레이션으로 복구하지 않는다.

실제 backend/Flyway 도입 시 적용 이력이 없는 통합본을 검토된 versioned migration으로 옮긴다. runner가 transaction을 관리하면 이 파일의 BEGIN/COMMIT과 중복되지 않도록 runner 단위와 조건부 적용을 정한다. 적용 후 파일을 수정하지 않고 새 forward migration을 추가한다. 기존 데이터가 있으면 별도 schema diff·중복/NULL/참조/enum 검사·backfill·구버전 호환·constraint 검증·롤백 가능한 앱 범위·백업 복원 계획을 작성한다. 현재 파일에는 이관 대상 데이터가 없으므로 데이터 이관 성공 판정도 없다.

## 공식 확인 — 2026-12-05

| 공식 자료 | 적용 버전·확인 범위 | 한계 |
| --- | --- | --- |
| [PostgreSQL 제약](https://www.postgresql.org/docs/17/ddl-constraints.html) | 17. FK/unique/CHECK·NULL·지연 검사, 다른 행을 CHECK로 검증하지 않는 경계 | 서버 파싱·강제·경합 미실행 |
| [PostgreSQL unique index](https://www.postgresql.org/docs/17/indexes-unique.html), [OpenAPI Schema Object](https://spec.openapis.org/oas/v3.0.4.html#schema-object) | 2026-12-05 추가 확인. unique 인덱스도 B-tree 인덱스이므로 같은 키/조건의 일반 인덱스2개 제거. OAS3.0.4 uniqueItems·oneOf/allOf로 원문 제약 표현 | 인덱스 수153→151. 실제 성능/실행 계획 미검증. 스키마 상태 일치가 권한·파일 검증·측정 실행을 대신하지 않음 |
| [문자열 함수](https://www.postgresql.org/docs/17/functions-string.html), [JSON 함수](https://www.postgresql.org/docs/17/functions-json.html) | 17 UTF8 normalize·codepoint/byte·JSON 타입/키 검증 | 작성한 검증 함수의 PG 컴파일/Unicode 실행은 별도 |
| [COMMENT](https://www.postgresql.org/docs/17/sql-comment.html), [schema](https://www.postgresql.org/docs/17/ddl-schemas.html), [기본 권한](https://www.postgresql.org/docs/17/sql-alterdefaultprivileges.html) | 17. 객체 주석·소유·PUBLIC 권한과 스키마별 기본 revoke의 한계 | 실제 Supabase 역할·관리 객체 권한 미확인 |
| [OpenAPI 3.0.4](https://spec.openapis.org/oas/v3.0.4.html), [공식 3.0 스키마](https://spec.openapis.org/oas/3.0/schema/2024-10-18.html) | 고정 OAS 버전, nullable/required/ref/security 및 draft-04 구조 검사. 공식 JSON을 validation 아래 보관하고 SHA 기록 | schema 검사가 모든 명세 위반·현재 권한을 판정하지는 않음. 최신 버전으로 자동 전환하지 않음 |
| [Operation Object](https://spec.openapis.org/oas/v3.0.4.html#operation-object) | 2026-12-05 전체 검토에서 DELETE requestBody를 소비 도구가 무시하는 규칙 확인. 해당6개 API를 명시적 헤더로 보완; 기존 AST006 포함7개 DELETE body 없음 | 최상위 공식 JSON schema 통과만으로 발견되지 않는 의미 규칙. 새 검사기에서 GET/HEAD/DELETE body 회귀 차단 |
| [Google PubsubMessage](https://docs.cloud.google.com/pubsub/docs/reference/rest/v1/PubsubMessage), [RTDN](https://developer.android.com/google/play/billing/rtdn-reference) | Pub/Sub v1, RFC3339/base64 envelope·해제 notification·후속 구매 API 확인 | 실제 OIDC/상품/환경/청구 검증 없음 |
| [Apple responseBodyV2](https://developer.apple.com/documentation/appstoreservernotifications/responsebodyv2) | App Store Server Notifications V2, signedPayload 수신 경계 | 실제 체인·서명·상품·sandbox 미검증 |
| [Expo 발송](https://docs.expo.dev/push-notifications/sending-notifications/) | 2026-12-05 확인. ticket·receipt와 실제 수신을 구별하는 기존 계약 | 새 SDK 설치·credential·push·기기 수신 검증 없음 |
| [Medium Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats), [Stats FAQ](https://help.medium.com/hc/en-us/articles/360024113314-Frequently-asked-questions-about-Medium-Stats) | Web/App 공개 정의, 5초/30초·사용자/일 의미, 현재 집계 안내 | 내부 식별/키/완료/보존은 공개 자료만으로 확정 불가. 로컬 Updated daily·UTC를 유지 |

다른 공급자 정책은 기존 영역별 PROVIDERS의 확인 범위와 CA-P03/MM-P01/MM-U01 잔여를 그대로 연결한다. 이번 공식 문서 확인을 실제 공급자 승인·문의·연동 결과로 표현하지 않는다.

## 6사안 보완의 독립 검증

[추가 검사](validation/validate_conditional_contracts.py)는 source/DDL/OAS 연결과 합성 메타의 계약 불변식을 별도로 검사한다. 주요 반례는 낮은 fact 순번이지만 입력 cut 뒤의 receipt인 경우, 수집 단절 미확인 NULL, 격리 입력 잔존, 음원 범위 누락/겹침/unknown/옛 generation, 정책 버전만 바뀐 같은 Digest slot이다. SQL의 핵심 제약을 잘못 바꾸는 8개 부정 변형도 거절해야 한다. 이 검사는 서버 구현이나 PostgreSQL 실행을 모사해 성공으로 표시하는 테스트가 아니다.

[실행용 SQL](validation/validate_database.sql)에 sealed cut의 NULL gap·quarantine, coverage FK, ready 음원 불완전·lease 누락·중복 조각, 서로 다른 event ID로 같은 일정 예약, slot 근거 제거의 실제 PG 반례를 추가했다. TEMP LIKE는 CHECK/unique를 복사하고 FK는 복사하지 않으므로 원본 테이블의 FK 실패를 별도 검사한다. 전체 ROLLBACK하며 이번에는 실행하지 않았다. 실제 두 세션 잠금/롤백, 처리 중 purge, 긴 음원 합성·기기 재생, 공급자 결과 불명 복구는 구현 이후 별도 실행해야 한다.

## 서비스6 전체 검토 — 2026-12-06

[전체 판정과 범위](../../../TODO/DB_API_STAGE6_REVIEW.md), [전용 회귀 검사](validation/validate_stage6_review.py), [이번 실행 결과](validation/stage6-review-result.json), [FE 시험](validation/stage6-fe-test-result.json)을 함께 읽는다. OpenAPI의 최상위/필드/자원 오류 위치를 원문과 대조하고, 실행 결과의26개 테이블과 추적을 일치시켰다. 기준 커밋3699379의 잘못된 메타데이터/누락 추적을 거절하는 반례와 정상 오류 보존 검사를 포함한다. `x-error-codes`는 공통 오류까지 열거한 enum이 아니며 공식 OAS 검사만으로 이 의미를 검증할 수 없다.

2026-12-06 추가 패스에서는 개별 원문에 명시된 HTTP 오류 상태와 `responses`도 대조한다. AST-001의502 PROVIDER_RESPONSE_INVALID와 MED-002의422 AUDIO_INPUT_UNSUPPORTED 누락을 보완했고, 두 상태의 삭제 및 오류 응답을 정상 음원 DTO로 바꾸는 반례를 거절한다. 기준 커밋 대비 전송 계약 비교는 이 두 응답 추가만 명시적으로 허용한다. 테이블→API 역방향 반례 검사와 함께 수행하며, 형식/예시 검사를 실제 서버 오류 처리 검증으로 확대하지 않는다. 상세 근거와 최신 판정은 [서비스6 후속 재검토](../../../TODO/DB_API_STAGE6_REVIEW.md#stage6-followup-20261206)를 따른다.

```sh
python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_stage6_review.py
```

기존5개 정적 검사와 이번 전용 검사를 함께 수행한다. 기존 검사 결과의 고정 date와 이번 실행 시각은 구분하며 실제 명령/종료 코드는 stage6-review-result의 validationRuns에 남긴다. DDL·DB 실행기·검증 SQL을 바꾸지 않았고 당시 실행 해시와 일치한다. 과거 DB 결과의 traceability 해시는 보존했다. 이후 추적 설명/검사 도구의 변경을 새 PostgreSQL 실행으로 표시하지 않으며 실제 Supabase/Spring/공급자/기기 검증도 미실행이다.

같은 후속 검토의 S6-R06은 앱 오류의 X-Request-Id/Cache-Control과 일시502/503의 선택 Retry-After를 통합했다. 공급자 수신2개 연산과 기존429 정의는 보존하며, 헤더 삭제3건/일시 대기의 무조건 필수화1건 반례를 추가한다. 원문과 연결한 헤더 정의 검사이며 실제 Spring/프록시/기기의 전달·값 일치·재시도 준수 시험은 아니다. 최신 결과는 서비스6 결과 JSON의 시각·해시를 따른다.


## 서비스7 공통 기반의 후속 검증 — 2026-12-06

[BE 안내](../../../BE/README.md)와 [이번 실행 기록](../../../TODO/BACKEND_FOUNDATION_RESULT.md)을 따른다. 기존 결과 JSON은 그 당시 파일 해시/검사 범위로 보존한다. ACCOUNT의 대소문자 정규화와 OpenAPI UUID pattern 차이를 한 곳 보완했으며, 나머지 OAS 전체 JSON은 b307c4a와 동일함을 별도 시험한다. 기존 AJV 검사 결과는 BE/build/reports/contracts/openapi-result.json에만 기록하고 sourceValidatorDate와 이번 executedAtUTC를 분리한다. 서비스6 검사기의 UUID 예상값/반례도 후속 계약으로 연결하되 과거 service6-review-result.json을 새 실행처럼 덮어쓰지 않는다.

원본 DDL은 그대로다. Flyway는000→010→020→030을 V1~V4로 생성할 때 외곽 BEGIN/COMMIT만 제거하여 파일 transaction/history를 소유한다. 생성 본문 동등성은 검사했지만 이번 실제 DB 적용·Spring transaction·Supabase 호환성은 환경 승인 전 미실행이다. DB 필수 task는 사전조건에서 실패하며 silent skip/전체 check 통과로 처리하지 않는다.
