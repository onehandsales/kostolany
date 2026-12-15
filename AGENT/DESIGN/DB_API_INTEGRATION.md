# 전체 DDL·OpenAPI 통합 — 서비스 5단계 내부 순서6

**서비스7 R01 확장 — 2026-12-15:** 사용자 승인으로 [040/V5](DB_API_INTEGRATION/ddl/040_membership_refresh.sql)에 구독 재조회 4열과 DB-MEM-10 이력 진행 19열을 추가했다. 현재 74테이블·854컬럼이며 HTTP 115개는 유지한다. 기존 000~030/V1~V4와 아래 과거 실행 기록은 보존한다. 신규 순서는 000→010→020→030→040이고, V4 원본 검증 후 V5 이행·제약·데이터 보존은 제품 MigrationTest에서 확인한다. [R01 실행·운영 잔여](../../TODO/BACKEND_MEMBERSHIP_REFRESH_RESULT.md)를 따른다.

**서비스6 전체 검토 — 2026-12-06, 기준 3699379:** [검토·조건부·구현 인계](../../TODO/DB_API_STAGE6_REVIEW.md). 오류 코드의 응답 내 위치, 기존 DB 실행 대상 26개와 추적표의 정합성, 음원 분할 설계의 최신 설명을 보완했다. 73테이블·831컬럼·115HTTP 및 조건부9행/6사안을 유지한다. 이번 검토와 기존 일반 PostgreSQL 실행·미실행 Supabase/서버/공급자 검증은 별도다.

**fd77045 기준 실제 DB 검증:** [격리 실행 결과](DB_API_INTEGRATION/DATABASE_EXECUTION.md). 일반 PostgreSQL 17.12에서 신규 적용·전체 카탈로그/주석·SQL 제약·실제5경합·파일 실패 복구와 재적용을 검증하고 NULL 우회2건을 보완했다. Supabase 플랫폼/서버/공급자 연동은 미실행이며 조건부9행/6사안은 유지한다. 아래 과거 미실행 설명은 당시 기록이다.

**6사안 보완 — 2026-12-05:** 현재 통합 저장 구조는 **73개(기존 70 + 내부 복구 3)**, HTTP 115개·요구 80개다. AUD03·ANA06/07과 기존 6개 열을 보완했다. 원래 9행·6사안은 실제 구성/공개 근거/실행 잔여가 있어 조건부를 유지한다. [결정·대안·영향](DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)과 [검토 기록](../../TODO/DB_API_STAGE5_REVIEW.md#six-conditions-20261205)을 따른다. 아래 이전 70개/검사 집계는 당시 이력이며 신규 설치 DDL은 000→010→020→030 순서다.

**b22653b 기준 전체 재검토 — 2026-12-05:** [검토 결과·영역별 판정·잔여](../../TODO/DB_API_STAGE5_REVIEW.md). DELETE6개 전송·개인 권한 문구·상태별 DTO 제한을 보완하고 전체 추적/예시/원문 타입·NULL을 다시 대조했다. 조건부9행/6사안과 실제 실행 미완료는 유지한다.

2026-12-05. **통합 산출물 작성과 정적 대조를 수행했다. 전체 계약 확정·PostgreSQL 실행 검증·서비스 5단계 완료를 뜻하지 않는다.** 기존 조건부 9행은 6개 사안으로 추적하며, 실제 측정과 공급자 설정은 활성화하지 않았다.

**추가 검토:** [사용자 요청 재검토](../../TODO/DB_API_INTEGRATION_CHECKLIST.md#recheck-20261205)는 중복 집합·상태별 응답·본문 버전 형식의 누락 제약과 같은 인덱스2개를 보완했다. 정상24건을 유지하고 수정 전 허용되던 모순40건을 거절하는 회귀 검사를 추가했다. 테이블70·컬럼789·HTTP115·기존 조건부9행/6사안은 유지하며, 서비스5단계 전체 기능의 신규 전수 재검토와 구분한다.

| 산출물 | 범위 |
| --- | --- |
| [통합 추적표](DB_API_INTEGRATION/TRACEABILITY.md) | 요구 80개 → 기능/논리 관계 → 저장 70개·HTTP 115개. 조회 7개·비HTTP 6개·내부 처리 5개 별도 |
| [DDL 선행 조건·검증 함수](DB_API_INTEGRATION/ddl/000_prerequisites.sql) | 새 app 스키마, UTF8, 한글 설명, 제한된 JSON·UTF-16 검증 함수. 관리 Auth 선행 조건만 확인 |
| [기본 구조 DDL](DB_API_INTEGRATION/ddl/010_confirmed_structure.sql) | 68개 테이블. 파일명의 confirmed는 기존에 채택된 저장 구조를 뜻하며 모든 제품/실행 계약의 확정을 뜻하지 않음 |
| [조건부 측정 DDL](DB_API_INTEGRATION/ddl/020_conditional_measurement.sql) | ANA03/04 두 구조. NS-U02/03 해소 전 수집·인정·원본 정리 활성화 금지 |
| [OpenAPI 3.0.4](DB_API_INTEGRATION/openapi/openapi.json) | 115개 operation의 입력·응답·공통 스키마·오류·인증·조건부·원본 연결 |
| [적용·검증 절차](DB_API_INTEGRATION/VALIDATION.md) | 정적 검사 결과, 미실행 범위, 격리 PG 검증, 기존 데이터 제한·복구 |
| [통합 검토 기록](../../TODO/DB_API_INTEGRATION_CHECKLIST.md) | 발견·수정·별도 검토·조건부 사안·후속 순서 |

## 기준과 현재 판정

FE와 보관 medium의 동작을 우선하고, 로컬 공백만 Medium 공식 자료로 보완한다. 멤버십·구독·결제·혜택 유지, Facebook/P01 제외를 유지한다. 2026-12-05의 [요구 검토](../../TODO/REQUIREMENTS_01_RESULT.md), [기능 명세 검토](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md), [관계 검토](../../TODO/DATA_MODEL_CHECKLIST.md), [API 윤곽 검토](../../TODO/API_OUTLINE_CHECKLIST.md)를 입력으로 사용했다. 상세 문서의 과거 완료 표시를 새 통합본의 실행 근거로 승계하지 않았다.

요구 80개를 모두 연결했고 테이블 70개·컬럼 789개의 타입/NULL/기본값·주석 및 HTTP 115개를 작성했다. **이것은 작성·추적 범위의 집계다.** 3·4단계의 78개 적합/통계 2개 조건부, API 윤곽의 112개 적합/STA 3개 조건부는 그 단계 판정으로 보존한다. 이를 이번 통합본의 최종 계약 확정 112개로 바꾸지 않는다. 다른 영역의 공급자·음성·발송·보존 잔여도 그대로 추적한다.

OpenAPI의 `x-contract-status`는 구조 통합/통계 조건부, `x-conditions`는 영향을 주는 사안, `x-runtime-validation`은 실행 미검증을 나타낸다. `x-contract-source`의 원본에서 권한·잠금·확정 시점·응답 유실·취소·수명을 함께 읽는다. 각 operation의 `x-requirements`와 추적 JSON은 양방향 대조 대상이다. 원본 계약을 통합 명세와 다르게 변경하면 양쪽 및 관련 검토를 다시 연다.

## DDL의 적용 범위

설계 목표는 PostgreSQL 17·UTF8이다. 실제 Supabase 프로젝트 버전·확장·역할·권한·노출 schema는 확인하지 않았다. UUID v4는 애플리케이션이 발급하므로 `uuid-ossp` 확장이나 임의 DB 기본 UUID 함수를 요구하지 않는다. 관리 `auth.users(id)`는 FK 대상일 뿐 여기서 생성/수정하지 않는다. `auth.sessions`에는 FK를 만들지 않는다.

PostgreSQL 17 고정은 문법·함수의 공식 확인과 격리 재현에 같은 기준을 쓰기 위한 기술 선택이다. 최신/실제 운영 버전이라는 주장이 아니다. 실제 프로젝트 major를 먼저 확인해 그 버전에 맞추는 대안도 가능하며, 다르면 선행 검사만 풀지 않고 함수·제약·권한·validator를 함께 재검토한다. 제품 동작에는 영향을 주지 않는다.

000 → 010 → 필요 조건 검토 후 020 순서다. 모든 테이블을 먼저 만들고 FK를 뒤에 연결한다. Story→현재 Revision은 지연 검사 FK, Revision→Story는 기존 행 참조다. 발행 트랜잭션은 ID 예약 → Story 삽입 → Revision·참조 삽입 → receipt·초안 종결 → commit 순서를 사용한다. 목록 위치 unique는 트랜잭션 끝에 검사하여 원자적인 순서 교환을 허용한다. 다른 FK는 기본 RESTRICT/NO ACTION이다. CASCADE는 명시된 소유 자식과 통제된 파생 집계 정리에 한정한다.

구매 의도와 검증 거래의 순환 연결은 nullable 결과 참조를 활용한다. 먼저 의도 생성, 검증 거래 삽입, 같은 transaction에서 의도의 확정 결과를 연결한다. 구독·거래·복원 항목은 같은 사용자 복합 FK를 적용하며 외부 SKU/환경의 의미와 현재 자격은 검증 adapter가 함께 확인한다. 로컬 표시 가격을 검증된 청구 금액으로 복사하지 않는다.

제약이 application의 원자적 처리를 대신하지 않는다. 다음은 SQL CHECK로 다른 행을 읽는 함수로 가장하지 않고, 기존 application port·잠금·트랜잭션의 의무로 남긴다.

| 관계·불변식 | SQL 방어 | application에서 함께 검증할 사항 |
| --- | --- | --- |
| Auth ↔ AppUser ↔ Profile | auth_subject unique/FK, profile PK/FK | 초기 AppUser·Profile·Reading list를 원자 생성. GET 무행 생성 금지 |
| 초안·발행·파일 | 소유 복합 FK, 발행 receipt unique, current revision 지연 FK, 문서 참조 XOR | 문서 JSON과 정규화 참조 완전 일치, 현재 Publication/asset 자격, 문서 봉인·receipt 동시 확정 |
| 목록·저장·Undo | owner XOR, active 이름 unique, position 지연 unique, scope/actor FK, 활성 removal unique | 공개 epoch와 SavedList 효력, Remove/Undo incarnation, 삭제/새 소속 시 이전 Undo 무효화 |
| 응답·토론·신고 | 같은 discussion의 parent 복합 FK, 삭제 body NULL, typed 대상 | 직접 부모·조상 표시, 삭제 자리·자식 유지, 숨김/Block과 현재 토론 상태, 신고+선택 차단 원자성 |
| 구매·현재 혜택 | 거래 업무 키 unique, 동일 소유 구독/거래/복원 FK, 금액 NULL 묶음 | 서명·binding·SKU·환경·현재 공급자 상태, 외부 효과를 DB 잠금 밖에서 처리하고 generation 확인 |
| 기기·알림·발송 | 설치 세대·현재 연결/토큰 NULL 묶음, recipient/event unique, task/channel/destination unique | 계정 교체·이전 토큰 연결 해제·challenge 소비·receipt 동시 확정, 발송 당시 fence·현재 수신 허용 재검사 |
| 통계·완료 근거 | receipt/fact/coverage/manifest 분리, 지표 키 unique, count NULL 묶음 | 실제 인정 정책·입력 범위/완료 증거, 같은 세대 글 집합·소유·발행일·해시·셀 수, 늦은 입력의 다음 세대 반영 |

인덱스 수와 검사 집계는 [정적 결과](DB_API_INTEGRATION/validation/ddl-static-result.json)를 따른다. 추가한 인덱스는 명세의 조회·작업 예정 시각·역참조 근거에 한정한다. EXPLAIN/부하 검증 전 성능 확보로 판정하지 않는다. QRY-01~07은 SQL view나 중복 원본 테이블로 강제하지 않았다.

## OpenAPI와 전송 경계

OpenAPI 3.0.4를 목표 버전으로 고정했다. 기존 AJV 6의 draft-04 지원과 공식 3.0 스키마를 사용하여 새 환경 설치 없이 구조를 검사할 수 있다. 최신 버전이라는 뜻이 아니다. 대안인 3.1/3.2 전환은 validator/client 생성기 호환을 별도로 검토한 뒤 진행한다. NULL은 nullable 분기, 생략은 required 배열로 구별하며 빈 객체로 계약 공백을 감추지 않는다.

113개 앱 API와 2개 공급자 수신을 구분한다. Apple 수신은 HTTP bearer 대신 body JWS를 검증하므로 `security: []`이지만 무인증 처리 허용이 아니다. Google은 전용 OIDC bearer 검증이며 앱 JWT를 받지 않는다. 공개 조회의 선택 bearer도 잘못된 토큰이면 401로 처리한다. 앱 body의 userId/가격/역할은 권한의 근거가 아니다.

앱 시각은 밀리초 UTC, 공급자 Pub/Sub publishTime은 RFC3339 원형을 허용한다. Decimal은 문자열과 DB numeric(24,9)를 대응한다. UTF-16·UTF-8 byte 상한은 `x-length-unit`과 설명으로 연결하고 검증 도구에서 별도로 검사한다. 일반 OpenAPI 도구가 이 확장 검증을 자동 수행한다고 가정하지 않는다. 전체 body byte 한도·JSON 중복 key·본문 substring·페이지 간 일관성·현재 권한은 애플리케이션 검사 대상이다.

`x-error-codes`는 각 연산의 HTTP `Error.code` 설명 목록이며 공통 오류 전체를 열거한 enum이 아니다. `x-field-error-codes`는 `fieldErrors[].code`, `x-result-error-codes`는 정상 자원 응답의 `errorCode`다. 문서명·예시 서명은 오류 코드가 아니다. 실제 허용 HTTP 상태·오류 처리·재시도는 공통 오류 계약과 해당 연산 원문을 함께 적용하며 이 확장 목록만으로 분기/검증 코드를 생성하지 않는다.

계정 WriteResult, 목록 Mutation의 Current available/deleted/unavailable, 구매의 과거 result와 현재 Membership을 분리한다. 결과 유실은 같은 operationId/payload/세션 문맥으로 재확인하고 새 ID의 자동 재실행으로 바꾸지 않는다. Close/뒤로/계정 변경은 UI 적용을 중지하며 이미 접수된 서버 변경이나 외부 과금을 취소했다는 증거가 아니다.

StoryRead의 조건부 readerContext는 온라인 본문 응답에만 추가한다. Story 원본·ContentPackage·본문 hash·오프라인 사본에서는 제외한다. 이 분리는 새 추적 정책이 아니라 이미 제안된 일시 수집 capability가 재사용 DTO를 통해 저장 원본에 섞이지 않게 하는 기술 경계다.

## 통계와 조건부 활성화

View 5초 이상·Read 30초 이상, 공개 사용자/일 중복 제거 의미를 최신 기준으로 적용한다. FE의 UTC·Updated daily·정렬·0/null을 유지하며 공식 최신 시간별 갱신·추가 탭으로 확대하지 않는다. 작성자 소유 ID와 독자 범위, 전송 eventId와 인정 중복 키, 관찰 주장·접수·인정 사실·집계·완료 근거는 각각 다르다.

공개 정의만으로 실제 로그인/guest 식별·누적 시각·허용 지연·일 경계·글을 포함한 중복 범위는 확정되지 않는다. 글별 인정 합계가 작성자 전체 지표가 되는 조건을 확인하기 전 단순 SUM을 확정하지 않는다. 현재 ANA02의 fact watermark만으로 미판정 입력과 수집 단절이 없음을 증명할 수 없다. 입력 범위/수집 coverage의 영속 완료 구조가 필요한 잔여를 NS-U02에 유지한다.

Lifetime은 고정 manifest 전체의 제목·Unlisted·최초 발행일·범위와 같은 세대의 수치를 사용한다. publishedAt<=asOf, 전체 firstPublishedAt, 정렬과 cursor를 고정하고 현재 소유/접근은 매 페이지 재검사한다. FE adapter는 전체 페이지를 모은 후 기존 전체 집합 검증을 수행해야 한다. 원본 삭제/철회가 과거 snapshot의 원문 접근을 되살리지 않는다. 미집계를 0으로 채우거나 부분 Lifetime을 완료로 공개하지 않는다.

## 후속 순서와 단계 이동

남은 조건부는 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03의 6개다. [검토 기록](../../TODO/DB_API_INTEGRATION_CHECKLIST.md#remaining)에서 영향과 필요한 근거를 묶었다. CA-F17/MM-F15를 서로 다른 문제로 중복 집계하지 않았다. 기존 기능을 새 제품 선택 대기로 바꾸지 않는다.

다음 작업은 통합본을 기준으로 조건부·미완료를 검토하는 것이다. 먼저 NS-U02의 측정/중복/완료 관계와 NS-U03의 수명 의존성을 정리하고, NS-U01의 발생·수신자·편성·일정, CA-P03의 공급자 권리, MM-P01/MM-U01의 실제 매핑을 검토한다. 독립적인 공급자·환경 확인은 병행할 수 있다. 공개 자료로 확인되지 않는 내용을 임의 숫자로 채우지 않는다.

서비스 6단계는 전체 상세 설계 검토다. 통합 DDL/OAS/추적표가 존재하고, 조건부의 영향·차단 범위·검토 근거가 식별되면 **검토에 착수할 수 있다**. 그 착수가 서비스 5단계의 모든 계약·실행 검증 완료를 뜻하지 않는다. 구현 계약을 동결하고 서비스 7단계 구현으로 넘기려면 조건부 구조의 결정, 격리 PG 적용·제약·주석 검사, 전체 계약 충돌 해결과 승인된 검증 경계를 갖춰야 한다. 실제 공급자·기기·성능·장애 검증은 해당 구현/통합 단계의 미실행 항목으로 계속 관리한다.
