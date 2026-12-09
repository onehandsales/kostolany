# 서비스 5단계 내부 순서6 — 통합 작성·대조

**서비스7 읽기 실행 연결 — 2026-12-09:** [CNT-001/002·DIS-013 구현·검증](BACKEND_READING_RESULT.md#reading-rereview-20261209). 기존 DDL V1~V4/OpenAPI는 불변, 전체check214개·실제 HTTP201표본·17형식 반례를 확인했다. DB/Spring 실행을 실제 Supabase/Storage/공급자·설계 조건부9행/6사안 해소로 확대하지 않는다.

**서비스7 다섯 번째 묶음 실행 연결 — 2026-12-09:** [LIB-023·COM-007 구현·검증](BACKEND_HIDDEN_STORY_RESULT.md). 원본 DDL/Flyway V1~V4·OpenAPI 형식은 불변이며 scope/removal/hidden/receipt의 실제 Spring transaction을 검증했다. 이2개 API 실행을 설계135/135·계약126/135·조건부9행/6사안 및 실제 Supabase/공급자 완료로 확대하지 않는다.

**서비스7 관계 최종 추가 검증 — 2026-12-07:** [S7-M07](BACKEND_RELATIONSHIP_RESULT.md#relationship-finalpass-20261207) 차단 선행 경합 검증 후 최신check150개 성공. 제품·DDL/OpenAPI 불변·Supabase 미실행, 설계/조건부 판정 유지.

**서비스7 관계 추가 검증 — 2026-12-07:** [S7-M06](BACKEND_RELATIONSHIP_RESULT.md#relationship-rereview-20261207)의 조회/기존행 rollback 시험2개 추가 후 최신check149개 성공. 제품/DDL/OpenAPI 불변·Supabase 이번 미실행, 설계·조건부 판정은 바꾸지 않는다.

**서비스7 개인 관계 실행 연결 — 2026-12-07:** [COM-003~006의 실제 HTTP/일반PG와 추가 검토](BACKEND_RELATIONSHIP_RESULT.md#relationship-final-review), 전체check147개 성공. 기존 DDL V1~V4·OpenAPI·상세 체크리스트 판정 불변, 새 migration 없음. 이4개 실행을 Show less/Undo·발송·본문/목록/댓글·실제 Supabase/FE/기기 완료로 확대하지 않는다. 조건부9행/6사안 유지.

**서비스7 온보딩 묶음 실행 연결 — 2026-12-07:** [DIS004/008·COM001/002·ACC005/006의 제품 HTTP/일반PG 검증](BACKEND_ONBOARDING_RESULT.md#onboarding-final-review). 원본DDL/V1~V4·OpenAPI 불변, 새 migration 없음. 이번 전체check121개는 제품 구현의 제한된 실행 근거이며 기존 서비스5 조건부9행/6사안과 실제 Supabase/FE/기기 잔여는 유지한다.

**서비스7 계정 실행 연결 — 2026-12-07:** [8개 제품 API 검증](BACKEND_ACCOUNT_RESULT.md#account-final-review). 기존 V1~V4 불변, ACC004 요청의 정규화 후 길이2필드와 bootstrap→DB-LIB-01 추적만 보완했다. 전체115개 실행 또는 Supabase 재검증으로 승격하지 않는다. 신규 결과는 BE/build에 분리하고 기존 실행 근거를 보존한다.

**서비스7 C/D 실행 연결 — 2026-12-06:** [공통 기반 최신 실행](BACKEND_FOUNDATION_RESULT.md#service7-database-execution-20261206). 원본DDL 불변, Flyway 신규/복구·권한·실제Spring·일반PG9시험 및 로컬Supabase1시험 통과. 전체check 성공이며 실제 원격프로젝트/공급자·서비스5 계약 확정과 구분한다. 조건부9행/6사안은 그대로다. 아래 Supabase/서버 미검증은 각 당시 범위의 기록이다.

**2026-12-06 추가 재검토:** [실행 검증 도구 보완](../AGENT/DESIGN/DB_API_INTEGRATION/DATABASE_EXECUTION.md#rereview-20261206). 목표 제약 분리·실제 변경 결과·SQL NULL 판정·실패 결과 기록을 보강하고 재실행했다. 일반PG1,764 assertions/실제5경합/DB 부정 대조6건과 도구 실패 시험9건은 별도 집계한다. 조건부9행/6사안 및 Supabase/서버/공급자 미검증은 유지한다.

**최신 검증:** [fd77045 일반 PostgreSQL 실행 검증](#database-execution-fd77045). 73테이블·831컬럼·HTTP115, 실제5경합과 파일별 복구 범위 통과. Supabase 플랫폼·Spring·기기·공급자 연동과 조건부9행/6사안은 별도 잔여다. 아래 최초70테이블 집계와 이전 미실행 기록은 당시 이력이며 최신 판정은 이 절을 따른다.

2026-12-05. [통합 목차](../AGENT/DESIGN/DB_API_INTEGRATION.md) · [개별 요구·테이블·API 판정](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md) · [기존 상세 체크리스트](DB_API_DETAIL_CHECKLIST.md)

최신 검토는 **b22653b 기준 [서비스5 전체 재검토](DB_API_STAGE5_REVIEW.md)**다. 이전 [통합본 추가 검토](#recheck-20261205)와 최초 작성 수치/보존 결과는 당시 이력이며, 현재 집계는 [서비스5 전체 판정](DB_API_DETAIL_CHECKLIST.md#stage5-full-review-20261205)을 따른다. DELETE6개 전송·개인 권한 문구21곳·기존 DTO 상태 제약·공통 집계·독립 원문 검사를 보완했다. 조건부9행/6사안은 유지한다.

**판정: 통합 산출물 작성·정적 대조 수행, 전체 계약 확정과 PostgreSQL/공급자 실행 검증은 미완료.** 기존 조건부 9행/6사안을 완료 처리하지 않았다. 서비스 10단계 중 5단계이며, 내부 순서6의 결과를 바탕으로 잔여 검토 및 서비스 6단계 전체 설계 검토에 들어갈 수 있다. 구현 착수·전체 설계 완료 판정은 별도다.

## 검토 입력·변경 보존

시작 HEAD는 `c3424724c971ff4142915966fb445b50612ba395`, Git 상태는 clean이었다. 작업 전 추적 파일 1,344개의 hash와 설계/TODO 원문 사본을 임시 작업 디렉터리에 확보했다. 이 기록은 커밋을 만들었다는 뜻이 아니다. 최종 대조에서 기존 문서17개만 변경했고, 나머지1,327개를 보존했다. FE/medium/Web 파일1,151개는 모두 동일하며 삭제·stage·HEAD 변경은 없다. 신규 산출물과 검사 자료는 통합 경로 및 이 체크리스트에 한정했다. [변경 보존 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/preservation-result.json)를 함께 읽는다.

최신 요구·기능·관계·API의 2026-12-05 재검토와 영역1~5·공통 기준을 연결했다. COMMON ENGINEERING_RULES/API_CONTRACT/QUALITY_AND_WORKFLOW, BACKEND README/TRANSACTION, DB README/SUPABASE_SETUP의 관련 규칙을 적용했다. 기존 1~4단계 FE/보관 medium 대조를 별도 선행 단계로 반복하지 않고, 충돌 지점의 직접 근거를 추가 확인했다.

직접 보완 근거: FE `story-stats/statsValidation.ts`의 UTC 기간·0/null·전체 firstPublishedAt·정렬·publishedAt<=asOf, `SettingsExtrasScreen.tsx`의 email 진입과 `NotificationSettingsScreen.tsx`의 이메일 선호 필드, 기존 listening/draft/library/notification의 1~4단계 검토 기록. 공급자 전송 형식과 최신 통계 정의는 [공식 확인 기록](../AGENT/DESIGN/DB_API_INTEGRATION/VALIDATION.md#공식-확인--2026-12-05)으로 제한했다. fixture 수치·날짜·모의 성공은 운영 정책/실행 근거로 사용하지 않았다.

## 작성·대조 집계

| 대상 | 이번 결과 | 판정 한계 |
| --- | --- | --- |
| 요구 | 80/80 통합 추적 | 기능 71·품질 9. 공통 품질은 전 후보/비HTTP 경계 적용을 별도로 읽음 |
| 저장 | 70/70 구조, 컬럼 789 | 기본 68·측정 조건부 2. 원문 컬럼/타입/NULL/default 대조 |
| 주석 | 테이블 70/70·컬럼 789/789 | 실제 pg_catalog 검증은 미실행 |
| HTTP | 115/115 operation | 앱 113·공급자 2. STA001~003 조건부, 다른 공급자/보존 잔여도 별도 유지 |
| 조회/서버 외 경계 | 조회 7·비HTTP 6·내부 5 | SQL view·불필요 endpoint 강제 없음 |
| 기존 상세 조건부 | 9행/6사안 유지 | CA-F17와 MM-F15는 같은 CA-P03 |
| 실행 | 정적 검사 수행, PG/HTTP/기기/공급자 미실행 | 실제 측정·발송·결제·저장·성능 성공 아님 |

개별 요구 판정은 통합 추적표의 80행, 테이블은 70행, API는 115행으로 남겼다. 3·4단계의 적합 78/조건부 2와 윤곽 API 112/3을 이번 단계의 계약 최종 확정 숫자로 재사용하지 않는다. 새 통합본에 대한 구조 대조와 기존 조건부의 영향은 다른 축이다.

## 수행 체크

- [x] Git·최신 범위·규칙·변경 보존 기준 확인
- [x] 80개 요구·공통/영역 객체·HTTP/비HTTP 통합 목록과 양방향 연결
- [x] 70개 테이블·컬럼·기본값·키·참조 순서·주석 작성
- [x] 버전·멱등·동시성·원자성의 DB/application 경계 기록
- [x] 115개 HTTP의 스키마·필수/null·인증·오류·결과 불명·페이지 연결
- [x] 최신 통계 정의·Lifetime 일관성·실측 조건부 분리
- [x] 6개 조건부 사안의 중복 제거·영향·필요 근거 정리
- [x] PostgreSQL/OpenAPI/필요 공급자 공식 자료와 적용 한계 기록
- [x] 작성 후 별도 정적·문서 대조, 발견 보완, 영향 재검토
- [x] 적용·실패 복구·기존 데이터 제한·격리 검증 재현 절차 작성
- [x] 일반 PostgreSQL 17 적용·제약·주석·실제5경합·합성 SELECT EXPLAIN·파일 복구 실행 — 아래 fd77045 검증 범위로 한정
- [ ] 실제 Supabase 관리 객체/설정 호환성과 Spring transaction/API 연동 검증
- [ ] 실제 공급자·기기·긴 본문·큰 package·부하·장애/복구 실행
- [ ] 남은 조건부의 해소와 전체 계약 동결

최초 정적 수행 항목에 일반 PostgreSQL 실행 근거가 추가되었다. Supabase/서버 연동, 공급자·기기·운영 부하/복구, 전체 조건부 해소는 문서/합성 SQL 통과만으로 체크하지 않는다.

## 발견과 수정

| ID | 발견 | 수정·이유·대안·영향 |
| --- | --- | --- |
| IN-R01 | TABLE_CATALOG의 현재 분류 합계가 66으로 남아 실제 70행과 불일치 | 원본30·관계18·보조17·집계3·조건부 보조1·조건부 원본1로 재집계. 테이블 추가 없이 집계 표기 정정 |
| IN-R02 | 계정 설정의 이메일 수신 진입이 API 추적표의 SET-002 연결에서 누락 | FE email 진입→NotificationSettingsScreen과 상세 NOT004/005를 대조하여 두 추적 edge 보완. endpoint·화면 추가 없음 |
| IN-R03 | 영역5의 과거 “공식 정의 미채택”, 날짜/방문 중복 선택 대기가 최신 요구와 충돌 | 5초/30초·공개 사용자/일 의미 채택을 명시. UTC/Updated daily 유지. 실제 식별·누적·일 경계·글 범위·완료 근거는 NS-U02에 남김 |
| IN-R04 | 글별 집계의 단순 합을 작가 전체 값으로 확정하면 중복 범위에 따라 과대 계산 가능 | 글 포함 인정 범위 확인을 합산 선행 조건으로 명시. 다른 범위이면 작가 집계 관계 재설계 필요. 임의 구현 선택/사용자 질문으로 종결하지 않음 |
| IN-R05 | Story 재사용 DTO에 readerContext를 넣으면 사본/hash에 일시 수집 토큰이 섞일 수 있음 | 온라인 StoryRead와 원본 Story를 스키마로 분리. ContentPackage에는 제외. 별도 새 endpoint 대안보다 기존 응답의 선택 필드로 유지 |
| IN-R06 | ItemChange/OrderChange 등 결과 객체가 예시와 버전 설명에 흩어져 있음 | 기존 예시·논리 관계·API 설명을 대조해 공통 DTO의 필수/null을 명시. 데이터 원본·제품 정책 추가 없음 |
| IN-R07 | 통합 초안에서 필드명·조회 형식이 원문과 달랐던 부분 | nextStep/selectedTopicIds, voices의 items/defaultVoiceId, preparationId, body 없는 AST006 헤더를 원문대로 반영. 279개 JSON과 별도 대조 |
| IN-R08 | 앱 밀리초 Z 규칙을 공급자 publishTime에 적용하면 정상 RFC3339를 거절 | 공급자 시각 타입을 분리하고 공식 Pub/Sub 확인. 앱 시각 계약은 유지 |
| IN-R09 | SQL CHECK의 NULL 결과 때문에 선택형 선호의 양쪽 NULL을 허용할 수 있음 | choice_value IS NOT NULL을 명시하고 PG 부정 fixture 작성. PG 실제 강제는 미실행으로 유지 |
| IN-R10 | 단일 FK/일반 unique만으로 소유·대상·NULL 자연키를 보장할 수 없음 | 같은 사용자/토론 복합 FK, 대상 XOR·partial unique, 순환 FK 지연, 목록 위치 지연 unique 작성. 교차표 의미는 기존 application 검증으로 연결 |
| IN-R11 | schema별 기본 REVOKE만으로 함수의 전역 PUBLIC EXECUTE가 제거되지 않음 | PG 17 공식 자료 확인 후 생성한 app 함수에 실제 REVOKE를 작성. 관리 역할/스키마 변경 없음. 실제 권한 검증은 미실행 |
| IN-R12 | 정상 예시만으로 모순된 NULL·판별 상태·문자 단위가 검증되지 않음 | Me/Notification/Preparation/Purchase/Audio/StatsDay의 조합과 UTF-16/UTF-8 byte 부정 검사를 보완. runtime 구현이 확장 검증을 자동 제공한다고 가정하지 않음 |
| IN-R13 | 최종 역방향 검사에서 오프라인 출처 URL의 상한·전송 문맥 격리·원본 링크를 확인 | 출처 URL을 원문2048자로 맞추고 StoryRead의 문맥이 Story/사본에서 거절되는 반례를 검사. OAS에 옮긴 상대 링크와 STA003의 실제 measurement 앵커를 정정 |

## 작성 후 별도 검토

초안 생성 후 입력 문서를 다시 기준으로 삼아 다음 방향을 대조했다. 같은 agent의 별도 검토 패스이며 외부 검토자·서브에이전트의 독립 승인으로 표현하지 않는다.

| 검토 방향 | 확인·판정 |
| --- | --- |
| 원문 컬럼 → DDL → 원문 | 전체 컬럼명·타입·NULL/default·주석, 공통 C/W 확장, 제외 Facebook 2표, 관리 스키마 비소유 확인 |
| API 윤곽/상세 → OAS → 원문 | method/path/operationId, GET 무body, AST006 헤더와 다른 DELETE body, nullable/required, 공급자 인증, 원문 JSON 대조 |
| 사용자/소유/확정 | Auth→AppUser, Profile bootstrap, 발행/초안 종결, 저장 목록 epoch, response 같은 토론 부모, 구매 결과/현재 혜택 분리 |
| 중복·유실·역순 | 업무 키/receipt, 외부 작업 claim/fence, 동일 명령 확인, provider 200 접수와 실제 확정 차이, 계정 A→B→A 경계 |
| 삭제·철회·수명 | Remove/Undo/목록 삭제 구분, 부모 삭제 자리, 과거 Current 불가 처리, 기기 세대·토큰 폐기, 발송 unknown 원문과 최소표식 분리 |
| late 측정·재집계 | 관찰/접수/인정/coverage 구별, 글 목록 manifest, 전체 firstPublishedAt·현재 소유 확인, 입력 완료 근거 누락을 조건부로 유지 |

IN-R07~13의 초안 결함을 보완한 뒤 영향받은 스키마·DDL·추적을 다시 검사했다. 정적 자동 검사 범위에서 추가 오류는 발견되지 않았다. PostgreSQL 함수 컴파일/진짜 CHECK 평가·전체 직렬화 byte 경계·동시 transaction·공급자 결과까지 문제없음을 주장하지 않는다. 특히 NS-U02 완료 구조 누락은 정적 검사 통과로 해소되지 않는다.

현재 숫자는 [DDL 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/ddl-static-result.json)와 [OpenAPI 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/openapi-result.json)의 최종 파일을 따른다. 공식 스키마 원본 hash, 검사 도구 버전, 예시·부정 검사 수와 미실행 범위를 함께 기록했다.

<a id="remaining"></a>

## 남은 조건부·미완료

| 사안 | 기존 행 | 영향·통합 범위 | 해결에 필요한 근거 |
| --- | --- | --- | --- |
| CA-P03 | CA-F17·MM-F15 | 로컬/bundle 다운로드 구조는 작성. Unsplash 영속 오프라인 포함 package 성공은 차단 | 우리 앱 사용 방식의 공급자 적용 조건·권리 근거와 모든 사진/hash/철회 이행. 다운로드 기능 자체의 재선택 아님 |
| MM-P01 | MM-F13 | 논리 음성15개·서버 preparation/resource 구조 작성, 미매핑은 unconfigured | 실제 음성/언어/엔진 매핑, 긴 본문 분할·합성/복구·실제 음원 검사. 이름/국가/선택 UX 임의 변경 금지 |
| MM-U01 | MM-F08 | 상품 매핑·구매 의도·검증 거래·구독·현재 혜택 구분 작성 | 실제 Apple/Google SKU·앱 현지화 가격/기간·변경 모드·환경 검증. FE SGD 값을 웹 USD로 바꾸지 않음 |
| NS-U01 | NS-F12·NS-F17 | 종류·선호17필드·Digest 최근10호·outbox/발송 unknown 구조 작성 | 발생/수신자/tailored 편성·일정의 확인 가능한 재현 근거, 미공개 범위와 실제 실행. fan-out/스케줄 중복 처리는 6C에서 보완. 예시08:00Z·기사 수를 정책으로 쓰지 않음 |
| NS-U02 | NS-F20·NS-F21 | 공개5초/30초·사용자/일 의미 채택. STA001~003·ANA03/04 및 집계 완료 계약 조건부 | 실제 식별/누적/중복 키·일 경계, 글별→작가 합산 조건, ANA06/07에 연결할 실제 미판정/수집 단절 관측 근거(영속 구조는 6C에서 보완). 공개 도움말만으로 내부 키/스키마 확정 불가 |
| NS-U03 | NS-F22 | 기기 비밀·발송 보호 사본·최소 명령 표식·측정 근거/인정/집계 수명 분리 | 대상별 보존·폐기·정정·재집계 가능 범위, ANA06 high-water/접수 종료 경계에 적용할 목적별 보존·복구 근거(구조/순서는 6C에서 보완). 10호 조회·기술 lease/재시도 만료를 제품 보존 기간으로 대체하지 않음 |

별도 실행 잔여: PG 17 문법/적용·실제 제약/주석, 역할/노출 schema·Storage, Auth·스토어·서명·push/email·기기·TTS·큰 데이터 직렬화·성능·장애 복구. 기존 CA/MM/NS의 P/E 항목 및 계정/목록의 독립 실행 잔여를 임의로 완료하지 않았다. 공개 자료가 부족한 것을 새 제품 정책 질문으로 전환하지 않았다.

후속 검토 순서는 NS-U02↔NS-U03의 측정·완료·수명 → NS-U01의 발생/편성/발송 → CA-P03 → MM-P01/MM-U01이며, 독립 근거 확인은 병행 가능하다. 전체 설계 검토는 이 통합본과 잔여 목록을 입력으로 시작할 수 있지만, 조건부를 완료된 계약으로 취급하거나 실제 실행 검증을 건너뛰어 구현 계약을 동결하지 않는다.

제품 코드·FE·환경·실제 DB·공급자 설정·상품·발송·배포를 변경하지 않았다. 외부 문의·Git 커밋·push도 하지 않았다.

<a id="recheck-20261205"></a>

## 사용자 요청 추가 검토 — 2026-12-05

이번 요청은 직전 통합 작업을 한 번 더 검토하고 서비스5 전체 검토를 준비하는 것이다. 시작 HEAD `c3424724c971ff4142915966fb445b50612ba395`, 기존 미커밋 문서17개·신규 산출물19개를 보존하며 추적/신규 파일1,363개의 시작 hash와 AGENT/DESIGN·TODO 사본을 저장소 밖에 확보했다. 새 제품 기능/정책, 실제 DB/공급자 적용, 커밋/push는 범위 밖이다.

### 대조 범위·직접 근거

70개 테이블/789개 컬럼과 115개 HTTP의 추적·구조는 정적 전수 검사했다. 수동 재검토는 원자 발행/순환 FK, 소유/참조, NULL 묶음, 중복 선택, 상태별 표시/비공개, 오프라인 사본, 현재 혜택, 기기 연결, 통계와 조건부를 중심으로 수행했다. 기존 검사 성공이나 JSON 정상 예시만으로 의미가 맞다고 판단하지 않고 잘못된 상태 조합을 추가했다.

- FE 직접 근거: [대명사](../FE/src/features/profile/pronouns.ts), [프로필 검증](../FE/src/features/profile/profileValidation.ts), [온보딩 선택](../FE/src/features/onboarding/OnboardingScreen.tsx), [다운로드 소유·취소·버전/누락 검사](../FE/src/features/downloads/createDownloadStore.ts), [발행 사본의 모든 사진](../FE/src/features/downloads/publishedDownload.ts), [통계 날짜·제목·0/null 검증](../FE/src/features/story-stats/statsValidation.ts).
- 보관 medium 직접 분석: [대명사 선택](<../medium/flows/Profile/Editing profile information/Adding pronouns/ANALYSIS.md>), [목록 다운로드](<../medium/flows/Library/List detail/Downloading a list/ANALYSIS.md>), [통계](<../medium/flows/Profile/Story stats/ANALYSIS.md>). UI 선택/완료 표시와 실제 저장·파일·집계 성공의 한계를 유지했다. 이번에는 원본 PNG 전수 재검사/계정 재현을 하지 않았다.
- 서버 내부 기술 계약: 기존 ACCOUNT/CONTENT_ASSETS, LIBRARY_COMMUNITY/CONTRACTS, MEMBERSHIP_MEDIA/CONTRACTS·API_MEDIA, NOTIFICATIONS_STATS/API_NOTIFICATIONS·ANALYTICS·DATABASE를 양방향 대조했다. 공급자 내부 구현이나 우리 runtime 실행을 관찰한 것으로 표현하지 않는다.
- 공식 기술 확인: PostgreSQL17 unique index와 OpenAPI3.0.4 Schema Object를 2026-12-05 직접 확인했다. [출처·적용 한계](../AGENT/DESIGN/DB_API_INTEGRATION/VALIDATION.md#공식-확인--2026-12-05)를 따른다. 최신 공식 Medium으로 기존 재현 기준을 변경하지 않았다.

### 발견·보완·영향

| ID | 수정 전 | 수정 후·이유·대안·영향 |
| --- | --- | --- |
| IN-R14 | 선택/ID 집합의 중복 금지가 설명에 있으나 OAS 배열에서 중복을 허용 | 대명사·관심사·발행 토픽·목록 순서·파일 hold·Digest 등19개 배열에 uniqueItems 반영. 서버 설명에만 맡기는 대안보다 정적 도구도 원문 규칙을 검사하도록 함. 배열 순서/선택 UX 변경 없음 |
| IN-R15 | unavailable 사본에 메모/본문 식별자, eligible 자산에 NULL hash/0byte, bundle과 remote URL의 잘못된 조합을 OAS가 허용 | 원문의 origin/신원·eligible 파일 근거·unavailable 마스킹·FileDelivery 조건을 oneOf/allOf로 표현. 현재 권한·실제 byte/hash 일치·모든 파일 존재 검증은 여전히 application/실행 의무. CA-P03 해소 아님 |
| IN-R16 | 유료 Membership에 확인 플랜/검증시각 없음, pending 기기에 canDispatch=true, 미구성 음성의 매핑, snapshot 없는 완료 통계 등을 허용 | 기존 상태별 필수/NULL·소유 표시/발송 가능 조건을 OAS에 반영. 정상24건 유지, 새 반례40건 거절. 새 구매/발송/측정 정책을 만들지 않으며 공급자·NS-U02 잔여 유지 |
| IN-R17 | ContentVersion의36자 hex/hyphen 검사가 잘못된 revision UUID를 허용하고 Lifetime 제목은 공백만 있어도 통과 | 기존 UUID v4 형식과 FE nonblank 제목 검증에 맞춤. 기존 본문 버전/제목 값을 새 정책으로 변경하지 않음 |
| IN-R18 | discussion의 story/list 각각에 같은 키·WHERE의 unique index와 일반 index가 중복 | 일반 인덱스2개만 제거(153→151), unique2개 및 FK/테이블/컬럼 유지. 중복 보관 대안은 같은 검색 경로에 추가 쓰기 비용만 주므로 채택하지 않음. 실제 EXPLAIN/성능은 미실행 |
| IN-R19 | DDL 검사기는 인덱스 이름만 비교하고 CHECK/인덱스 개수 누락을 충분히 잡지 못했음. 상태 표의 오래된 NS-F20 설명도 남아 있었음 | 정의 중복·테이블별 제약/인덱스 개수 대조와 실패 대조2건 추가. NS-F20을 공개5초/30초 채택·실제 식별/누적/인정 조건부로 정정하고 체크 값은 보존. 서비스5 진행표를 실제 행에서 재집계 |

이는 통합본과 검사기의 결함을 수정한 것이며 제품 코드에서 실제 정보 노출·잘못된 과금/발송이 발생했다는 보고가 아니다. 보완한 스키마도 현재 권한·객체 간 값 일치·순서/합계·진짜 외부 효과를 단독 보장하지 않는다.

### 수정 후 확인·잔여

[수정 전후 비교](../AGENT/DESIGN/DB_API_INTEGRATION/validation/review-regression-result.json): 추가64건 중 정상24건은 수정 전후 모두 허용, 모순40건은 수정 전 허용/수정 후 거절했다. [원문 예시279개 및 전체 부정257건](../AGENT/DESIGN/DB_API_INTEGRATION/validation/openapi-result.json)과 [DDL 검사·부정 대조8건](../AGENT/DESIGN/DB_API_INTEGRATION/validation/ddl-static-result.json)을 수행했다. 제약589·FK168·인덱스151이며 수동/정적 확인 범위의 발견은 보완 후 재검사했다. 링크/원본 hash/추적 및 [서비스5 상태 집계](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage5-status.json)도 대조한다.

PostgreSQL 실행 도구(psql/postgres/initdb/pg_ctl)가 이번 확인에서도 없어 파싱/적용/함수 컴파일/실제 제약/경합/성능은 미실행이다. 설치·Docker 시작·공유 DB 접속 없이 기존 정적 도구만 사용했다. FE 테스트/에뮬레이터·기기·공급자·실제 발송/결제/측정도 실행하지 않았다.

기존 영역별 기능 체크는 작성135/135·계약 대조126/135·조건부9행, 실제 사안6개로 유지한다. 이는 고유 요구80개와 다른 집계 단위이며 **기존 기록의 재집계이지 영역1~5 전체 기능의 신규 전수 검토 완료가 아니다**. 다음 전체 검토는 선행 공통 기준 → 영역1~5의 사용자 동작/서버 계약과 영역 간 연결 → 조건부6사안 및 격리 실행 선행 조건 순으로 진행할 수 있다. 실제 환경/공급자 근거가 필요한 부분을 문서 체크로 닫지 않는다.

기존 미커밋 변경을 보존했고 제품/환경/실제 DB/공급자 설정·커밋/push는 변경하지 않았다. [이번 변경 보존 검사](../AGENT/DESIGN/DB_API_INTEGRATION/validation/recheck-preservation-result.json)를 참조한다.

## 조건부 6사안 보완 — 2026-12-05

[기술 계약·이유·대안·영향](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md) · [사안별 확인 자료](../AGENT/DESIGN/DB_API_INTEGRATION/validation/conditional-register.json) · [별도 재검토 기록](DB_API_STAGE5_REVIEW.md#six-conditions-20261205).

기존 검토를 그대로 승계하지 않고 AUD02/03, ANA02/03/04/06/07, SYS02 및 연결 MED/STA/NOT/MEM/AST 계약과 추적·DDL·OpenAPI 검사를 다시 열어 대조했다. 현재 통합은 저장73개·831컬럼·HTTP115개·요구80개다. 6사안의 기술 보완은 작성했으나 9개 조건부 행을 실제 검증 완료로 바꾸지 않았다. 상세 작성135/135·기존 계약 검토126/135·조건부9행/6사안이며 CA-F17과 MM-F15는 중복 집계하지 않는다. 다른 영역의 독립 잔여는 유지한다.

통계의 접수 완료 구조, 긴 본문 분할, 알림 분배·일정 키, 최소 원본 정리 순서는 문서로 보완했다. 실제 공급자 카탈로그·상품·자산 조건, 공개 자료로 확인되지 않는 제품 세부 동작, 실제 수집/발송/DB/기기 실행은 구분하여 남긴다. 이번 표는 전체80개 FE 동작의 재실사나 실제 실행 통과 기록이 아니다.

<a id="database-execution-fd77045"></a>

## fd77045 기준 통합 DDL 실제 실행 검증

[환경·공식 자료·수정 전후·별도 재검토](../AGENT/DESIGN/DB_API_INTEGRATION/DATABASE_EXECUTION.md) · [실행 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/database-execution-result.json) · [재현 도구](../AGENT/DESIGN/DB_API_INTEGRATION/validation/run_postgres_validation.py).

| 항목 | 현재 판정 |
| --- | --- |
| 작성/추적 | 요구80·테이블73·컬럼831·HTTP115 유지 |
| PostgreSQL 적용/카탈로그 | 17.12 UTF8, 000→010→020→030 성공. 73/831 전체 타입/NULL/default/주석·173FK·616테이블 제약·154별도 인덱스 대조 |
| 데이터 실행 범위 | 최신 결과의 26개 테이블에 제한된 정상/거절 입력 및 SQL 절차. 서비스6에서 누락된 topic·related_topic·story_day_aggregate의 개별 SQL 근거를 대조해 23개 표기를 교정. 모든 상태 조합이나 전체80 사용자 흐름의 실행은 아님 |
| 동시성 | 독립 backend 실제 대기 확인5건: 예약 중복·순번 rollback·버전 충돌·발행/재조회·처리 중 삭제 |
| 복구 | 파일별 오류 주입과 rollback/선행 파일 보존, 기존 app 가드, 새 DB 재적용/검증 SQL 반복 |
| 발견/보완 | DBE-01 mention 끝 위치 NULL, DBE-02 준비 완료 외부 이미지 치수 NULL. 기존 요구를 강화하는 상태별 CHECK 보완, 정상 형태 유지. 새 검사 도구의 타입/collation 비교와 fixture ID 충돌도 별도 수정 |
| 정적 대조 | DDL·OAS/279예시·추적/링크·서비스5 회귀·6사안 검사를 다시 실행. OAS의 필수 Positive 계약은 이미 맞아 JSON 구조 변경 없음 |
| 일반PG / Supabase | 일반PG 검증 범위 통과 / Auth PK fixture만 대체. 실제 Supabase Auth/Storage/roles/RLS/Data API/풀러/TLS는 미검증 |
| 상세/조건부 | 작성135/135·계약 검토126/135·조건부9행/6사안 유지. CA-F17/MM-F15 중복 집계 없음 |

- [x] 시작 Git/변경 보존·규칙/아키텍처·실행 전제조건 확인
- [x] 사전 안내한 전용 환경에서 비슈퍼유저 migration, 실제 제약/주석/독립 연결/복구 검증
- [x] 두 DDL 누락의 직접 FE/기존 관계/OAS 대조와 최소 보완, 새 DB 재실행
- [x] 결과·한계·명령·공식 출처·추적/검토 기록 보완
- [ ] 실제 Supabase 플랫폼 호환성·Spring/JPA/JDBC transaction/API 권한 검증
- [ ] 공급자/기기/실제 수집·발송·결제/보존 근거 및 운영 성능·백업 복구
- [ ] 조건부 전체 해소·서비스5 전체 완료/계약 동결

서비스6 전체 상세 설계 검토는 이번 실행 근거와 남은 조건의 분리를 입력으로 사용할 수 있다. 검토 순서는 공통 DB/application 경계와 이번 CHECK 수정 → 영역별 연결/6사안 → Supabase 실제 환경과 구현 후 실행 계획이다. 제품 구현·운영/공유 DB 접속·실제 공급자 변경·외부 문의/발송·배포·커밋/push는 수행하지 않는다.

<a id="stage6-20261206"></a>

## 서비스6 전체 상세 설계 검토 — 2026-12-06

기준3699379. [전체 검토·요구/테이블/API별 판정·구현 인계](DB_API_STAGE6_REVIEW.md)에서 통합 산출물을 재검토했다. 오류 코드의 위치/근거·DB 데이터 시나리오26개·과거 실행 해시와 현재 추적의 구분을 보완했다. 작성135/135·계약 검토126/135·조건부9행/6사안과73테이블·831컬럼·115HTTP를 유지한다. 이번 검토 수행과 서비스5 전체 완료/계약 동결을 구분한다. 제품 구현·Supabase 설정·커밋은 하지 않았으며 정적/FE 시험·기존 일반PG 실행·이번 미실행은 연결 기록을 따른다.

**동일 날짜 후속 재검토:** [S6-R04/05 및 최신 판정](DB_API_STAGE6_REVIEW.md#stage6-followup-20261206). 추적 검사기의 역방향 누락을 보완한 뒤, 원문에는 있으나 통합 응답에 빠진 AST-001의502와 MED-002의422를 연결했다. 해당2연산의 오류 응답 통합 검토를 다시 열어 보완·재검토하며 상세 계약 자체와 조건부9행/6사안의 판정은 유지한다. 신규 HTTP 실행·Supabase 호환성 통과가 아니다.

- 같은 후속 패스의 S6-R06: 앱113개 API의 오류 공통 헤더 누락을 보완하고 공급자 수신2개 API는 보존했다. 정적 반례4건을 추가했으며 실제 HTTP 헤더 전달/값 일치/캐시/재시도는 서비스7 연동 수용 조건이다. 상세126/135·조건부9행/6사안은 유지한다.


## 서비스7 공통 기반 연결 — 2026-12-06

[구현·검증 기록](BACKEND_FOUNDATION_RESULT.md)을 추가했다. ACCOUNT의 기존 대소문자 정규화 의미에 맞춰 OpenAPI UUID pattern 한 곳을 보완했으며 API115/테이블73/컬럼831·조건부9행/6사안은 유지한다. 이번 OpenAPI 정적 결과는 BE/build/reports/contracts에 별도 기록한다. 기존 validation 결과 JSON은 당시 입력 해시의 이력이다. Flyway 실행 자원은 원본 네 DDL의 외곽 transaction만 제거하여 생성/대조했고, 실제 Spring DB·권한·migration·주석 시험은 환경 승인 대기다. 통합/DB/서비스5 전체 완료로 표시하지 않는다.


## 서비스7 목록 원본 소비 연결 — 2026-12-09

[일곱 번째 묶음 구현·실제 실행·한계](BACKEND_LIBRARY_RESULT.md#library-final-review)에서 DB-LIB-01/02/03/04/09·DB-SYS-01을 기존 DDL 그대로 사용했다. 목록8개 제품 API와 실제 Spring HTTP/일반PG를 연결했으며 migration/runtime·제약·한글 주석을 포함한 필수check248개가 통과했다. 새 migration·V1~V4/DDL/OpenAPI 변경은 없고 원본73테이블/831컬럼/115HTTP·조건부9행/6사안은 유지한다. 위 서비스6/공통 기반의 환경 대기 문구는 당시 이력이며 첫 묶음의 제한된 로컬Supabase 근거와 이번 일반PG 실행을 구분한다. 실제 프로젝트·공급자·FE/기기·운영 전체 검증은 여전히 후속이다.

여덟 번째 묶음 후속 — 2026-12-09: [LIB-005/007/006 구현·S7-L05 실행 기록](BACKEND_LIBRARY_RESULT.md#library-management-20261209)에서 목록 메타 CAS·공개 epoch·삭제 tombstone/항목/removal payload·receipt를 같은 기존 원본으로 검증했다. 전체check273개·제품34개이며 DDL/OpenAPI·V1~V4·조건부9행/6사안은 불변이다. 합성 saved/discussion/report 보존 시험은 해당 독립 API 구현이나 NS-U03 전체 완료가 아니다. 상세 결과·명령·해시는 연결한 단일 구현 기록을 따른다.
