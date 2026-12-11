# 서비스6 전체 상세 설계 검토

**서비스7 후속 — 2026-12-11:** [DIS-009~012 공개 신원 조회와 제품 검증](BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-20261211). 기존 ACC/CAT/CNT/LIB/COM/MEM 원본과 OpenAPI를 소비한다. 서비스6 조건부 9행/6사안은 현재 인계를 따른다.

**서비스7 후속 — 2026-12-11:** [신고 접수/결과 COM-021/022의 제품 검증](BACKEND_REPORT_RESULT.md#report-backend-20261211). 기존 DB-COM-03/10과 OpenAPI를 소비한다. 제품 격리 검증과 아래 서비스6 상세 설계는 별개 근거다.

**서비스7 추가 재검토 — 2026-12-11:** [S7-D06 현재 결과·최초 commit 실패·관리 조회 snapshot 보강](BACKEND_DISCUSSION_RESULT.md#discussion-management-rereview-20261211). COM017~020의 제품 코드·원본 DDL/OpenAPI는 유지하며 실제 HTTP/PG 추가 검증과 커밋 인계는 위 기록을 따른다. 조건부9행/6사안과 실제 연결 잔여는 불변이다.

**서비스7 후속 — 2026-12-11:** [S7-D05 응답 반응·토론 상태·숨김 관리](BACKEND_DISCUSSION_RESULT.md#discussion-management-20261210). 기존 COM017~020·DB-COM06~09/SYS01을 소비하며 원본 DDL/OpenAPI와 조건부9행/6사안을 유지한다. 실제 제품 실행과 아래 서비스6 설계 검토 근거는 구분한다.

**서비스7 후속 — 2026-12-10:** [S7-D03 응답 작성·편집·삭제와 조회 연결](BACKEND_DISCUSSION_RESULT.md#response-commands-20261210). 기존 COM014~016·DB-COM06~09/SYS01을 소비하며 원본 DDL/OpenAPI와 조건부9행/6사안은 유지한다. 제품 실행·실패/수정·후속 조건은 단일 구현 기록에서 관리한다.

**서비스7 후속 — 2026-12-10:** [S7-D01 토론·응답 조회4개 API](BACKEND_DISCUSSION_RESULT.md#discussion-final-20261210). 기존 COM010~013·DB-COM06~09와 공개 모듈 계약을 소비한다. 원본 DDL/OpenAPI 및 서비스6 조건부9행/6사안은 유지하고, 실제 제품 실행과 아래 서비스6 설계 검토 이력을 구분한다.

**서비스7 후속 — 2026-12-10:** [S7-R02 박수 조회·명령의 추가 재검토](BACKEND_REACTION_RESULT.md#reactions-rereview-20261210). 기존 COM008/009·DB-COM-05/DB-SYS-01 계약을 소비하며 제품 코드·원본 DDL/OpenAPI와 서비스6 조건부9행/6사안은 유지한다. 최신 제품 실행 근거는 위 기록을 따르고 아래 서비스6 설계 검토 이력과 구분한다.

2026-12-06 · 기준/시작 HEAD `36993799e5cc538b60467667595f6cea8a99dfa0` · 서비스5 내부 순서6과 별개의 검토다.

**최신 판정:** [13절](#stage6-followup-20261206). 이전 수정4건을 유지하고, 원문에는 있으나 통합 OpenAPI에 빠진 HTTP 상태2건(S6-R05)과 앱 오류 응답의 공통 헤더(S6-R06)를 보완했다. 조건부9행/6사안과 구현 인계 경계는 유지한다. 아래1~11절은 첫 검토,12절은 첫 추가 재검토의 시작 상태·시험·판정 이력이다.

**판정: 전체 문서 대조·보완 후 조건부 인계.** 80개 요구·73개 테이블/831개 컬럼·115개 HTTP의 추적과 아래 기능 경계를 검토했다. 상세 작성135/135·계약 검토126/135·조건부9행/6사안을 유지한다. 이번 문서 검토 작업은 종료할 수 있으나 **서비스5 전체 완료·전체 계약 동결·서비스7 전체 기능의 무조건 착수 승인**은 아니다. 확정된 부분의 구현은 아래 순서로 진행할 수 있다. 제품 구현은 이번에 시작하지 않았다.

[서비스 단계](MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261204) · [5단계 검토](DB_API_STAGE5_REVIEW.md) · [상세 체크리스트](DB_API_DETAIL_CHECKLIST.md) · [통합 체크리스트](DB_API_INTEGRATION_CHECKLIST.md) · [통합 추적](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md) · [이번 검사 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage6-review-result.json)

## 1. 기준·규칙·실제 확인 범위

- 시작 작업 트리는 깨끗했고 HEAD와 기준 커밋이 일치했다. tracked 파일1,387개의 SHA-256을 저장소 밖에 보관하고 편집 직전에 대상 파일을 대조했다. 다른 터미널 변경을 되돌리는 작업은 하지 않았다.
- 적용 범위와 상위 경로에서 별도 AGENTS.md는 발견하지 못했다. [AGENT 안내](../AGENT/README.md), [프로젝트 범위](../AGENT/PROJECT_SCOPE.md), [재현 범위](MEDIUM_PARITY/SCOPE.md), [비교 기준](MEDIUM_PARITY/COMPARISON_BASELINE.md), [원본 미확인](MEDIUM_PARITY/UNKNOWN.md), [후속 항목](FE_MEDIUM_PARITY_BACKLOG.md)을 함께 적용했다. 옛 7단계/9단계와 현재 서비스10단계를 구별했다.
- [소프트웨어 규칙](../AGENT/SOFTWARE_AGENT/README.md), COMMON의 [엔지니어링](../AGENT/SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md)·[API](../AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md)·[품질/검증](../AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md)·[구현 상태](../AGENT/SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md), BACKEND의 [README](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md)·[Kotlin/Spring](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/KOTLIN_SPRING.md)·[트랜잭션](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md)·[콘텐츠 파이프라인](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/CONTENT_PIPELINE.md), [DB 규칙](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md)·[Supabase 방향](../AGENT/SOFTWARE_AGENT/DB_AGENT/SUPABASE_SETUP.md)을 적용했다. RSS/AI 파이프라인은 현 재현에 도입하지 않았다.
- FE 연결에는 FRONT의 [책임/구조](../AGENT/SOFTWARE_AGENT/FRONT_AGENT/ARCHITECTURE.md), [상태/데이터](../AGENT/SOFTWARE_AGENT/FRONT_AGENT/STATE_AND_DATA.md), [플랫폼](../AGENT/SOFTWARE_AGENT/FRONT_AGENT/MOBILE_UI_AND_PLATFORM.md), [보안](../AGENT/SOFTWARE_AGENT/FRONT_AGENT/PERFORMANCE_AND_SECURITY.md), [검증](../AGENT/SOFTWARE_AGENT/FRONT_AGENT/TESTING_AND_DELIVERY.md)을 적용했다. 보조 검사 코드에 한글 함수 설명을 작성했다.
- [요구](../AGENT/DESIGN/REQUIREMENTS.md)·[기능 및 하위 문서](../AGENT/DESIGN/FUNCTIONAL_SPEC.md)·[관계](../AGENT/DESIGN/DATA_MODEL.md)·[API 윤곽 및 하위 문서](../AGENT/DESIGN/API_OUTLINE.md), [요구 재검토](REQUIREMENTS_01_RESULT.md)·[기능 재검토](FUNCTIONAL_SPEC_CHECKLIST.md)·[관계 재검토](DATA_MODEL_CHECKLIST.md)·[윤곽 재검토](API_OUTLINE_CHECKLIST.md)의 12월5일 인계를 사용했다. 관계/윤곽의78적합·STATS2조건부를 전체80확정으로 바꾸지 않았다.
- [공통 기준](../AGENT/DESIGN/DB_API_FOUNDATION.md)과 저장/전체 구성/추적, [상세 영역1~5](../AGENT/DESIGN/DB_API_DETAIL.md)와 하위 DB/API/권한·공급자·발송·집계, [6사안 기술 보완](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md), [통합](../AGENT/DESIGN/DB_API_INTEGRATION.md) 및 validation 자료를 연결했다. 문서의 과거 현재/미실행 표시는 날짜와 후속 기록에 따라 해석했다.

직접 근거는 기존 [근거 목록](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage5-review-inventory.json)의14그룹 FE/Web 코드·테스트와 F01~F63 보관 ANALYSIS다. 이번에는 각 기능의 타입/검증·저장 source·상태 전이·수용 사례와 관련 관찰 절을 대조했다. 63흐름의 모든 원본 화면을 새로 시각 감사한 것은 아니다. 원본 이미지는 F63 [Monthly](<../medium/flows/Profile/Story stats/screens/02_sc_eece99396c944a4fac5e50820715f00a.png>)와 [Lifetime](<../medium/flows/Profile/Story stats/screens/04_sc_c6580d2d071a4f079981013ccc658af4.png>)를 직접 다시 확인했다. 최신 공식 갱신 주기로 로컬 UTC·Updated daily를 덮지 않았다.

링크/해시 검사는 근거의 위치·버전·추적 누락을 확인할 뿐 의미 일치의 단독 증거로 쓰지 않았다. 아래 기능별 대조와 별도 재검토를 수행했으며, **동일 에이전트의 별도 검토 패스**다. 제3자 독립 리뷰나 실제 Medium 계정 재현으로 표시하지 않는다.

## 2. 발견·수정·검증

| ID / 분류 | 직접 근거·수정 전 | 보완·이유·대안·영향 |
| --- | --- | --- |
| S6-R01 / 통합 메타데이터 오류 | OpenAPI 96개 연산의 x-error-codes에 문서명·EXAMPLE_SIGNATURE·필드 코드 등이 섞였다. ACC-006의 MIN_ITEMS, MEM-004의 INVALID_PROOF, STA-001의 INVALID_MONTH는 원문상 fieldErrors다. MED-003의 AUDIO_RESOURCE_UNAVAILABLE은 정상 자원 응답 errorCode다 | 잘못된 위치의187항목을 정리하고 top-level/field/resource 위치를 구분했다. 원문 오류 예시의 코드도 연결했다. AST-002의 INVALID_SELECTION처럼 실제 최상위 오류인 값은 보존했다. 이 목록은 비포괄 설명이며 Error.code enum이나 전역 차단기로 쓰지 않는다. 필드 코드를 HTTP 오류로 구현하는 위험을 줄이며 method/path·인증·DTO·HTTP 응답 스키마는 동일하다. 확장을 전부 삭제하는 대안보다 위치를 명시해 원문 추적을 유지했다 |
| S6-R02 / 실행 근거와 안내·추적 불일치 | 최신 database-execution-result의 dataScenarioTables는26개인데 DATABASE_EXECUTION/TRACEABILITY/체크리스트와 JSON의 covered는23개였다. validate_database.sql에 topic 정상/중복 순번, related_topic 없는 대상 FK, story_day_aggregate의 완료 수치 반쪽 NULL 거절이 존재한다 | 3개 테이블의 **제한된 SQL 사례**를 연결하고26개로 교정했다. 모든 테이블의 정상 업무 흐름 통과로 확대하지 않았다. 과거 DB 결과/입력 해시는 보존하고 현재 추적표 변경과 분리했다. 이전 숫자를 유지하는 대안은 실제 수행 범위를 누락하므로 채택하지 않음 |
| S6-R03 / 최신 기술 설계와 본문 설명 불일치 | API_MEDIA의 합성 절에 ‘분할 상세 추가 필요·현재11개 테이블’이 남았으나 같은 파일 후속 절, CONDITIONAL_CONTRACTS, AUD03/030 DDL에는 분할 계획·조각 receipt·세대/순서가 이미 있다 | 해당 한 문단을 최신 상세로 연결했다. 분할 설계 작성과 실제15음성 매핑·긴 본문 합성/seek·응답 유실 시험을 분리했다. 옛 문장을 그대로 두면 동일 설계를 다시 요구할 수 있다. MM-P01은 유지하며 공급자·사용자 동작·DDL은 변경하지 않았다 |

S6-R01 직접 원문: [계정 오류/연산](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md), [콘텐츠/파일](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md), [구매 증거](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md), [통계](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md), [음원](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md). 새 검사는 기준 커밋의 잘못된 메타데이터와23개 추적이 실제로 실패하는지 대조한다. 운영 정책·새 endpoint·기능을 추가하지 않았다.

S6-R01의96개 연산은 오류 메타데이터 판정을 다시 열어 원문과 재대조했고, S6-R03은 MM-F13의 기술 설계 설명을 재검토했다. 수정 후 해당 설명 범위만 적합으로 판정했으며 기존 업무 계약·조건부 체크 값은 확대하지 않았다.

기존 DBE-01/02도 확인했다. [원본 DB](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md)의 mention 끝 위치 필수와 ready/deleting/deleted Unsplash 치수 필수가 010의 db_cnt_08_4/db_ast_01_17 및 현재 실행 SQL에 일치한다. image의 end NULL과 preparing의 미검증 치수는 유지한다. DDL4파일·DB 실행기·검증 SQL 해시는 과거 실제 통과 입력과 같다. 이번에는 추가 DDL 결함을 확인하지 않았으며 원본 설계/상위1~4단계를 다시 작성하지 않았다.

## 3. 영역 간 의미 대조와 서버 책임

| 연결 / 직접 FE·보관 근거 | 요구→통합, 통합→사용자 동작 대조 | 남는 실행 의무 |
| --- | --- | --- |
| 인증·프로필·온보딩 / auth types·emailAuthSource·onboardingSource·ProfileDetails, F52/53/56/57/61 | Auth sub→별도 AppUser UUID, auth.users PK만 FK, 본인 Profile Save·대명사 Done 분리, 최초 bootstrap 동시 생성 수렴, 온보딩 확정 단계/버전·로그아웃 세대. Facebook 전용 API/테이블 제외 | 실제 Auth 공급자·6자리 이메일/재전송·세션 철회·동시 bootstrap·A→B→A. FE에 남은 Facebook 제거는7단계 |
| 작성·발행·파일 / editorModel·draftSource·publishing, F07~11 | 문서/참조/토픽 동시 저장, 초안당 최대1발행·종결+receipt, 늦은 save 재생성 금지, 불변 본문 표현/UTF-16·사진/멘션 참조. hold/preparation 보호가 원자 종료되기 전 GC 제외 | 서버의 실제 트랜잭션·파일 검증/전송·응답 유실·orphan 정리. Auth/Storage를 JDBC rollback으로 취소하지 않음 |
| 목록·저장·Undo / listTypes·createMockUserListSource·publicListStore, F37/42/45~51 | 북마크는 본인 목록 합집합, Save to의 목록별 부분 확정, 공개 투영은 같은 목록, private 전환이 타인 저장을 무효화하고 재공개가 자동 복원하지 않음. Remove snapshot·scope/순서와 목록/원문/사본 삭제 구분 | 권한 변경 중 페이지/공유/사본 재조회, 재정렬 지연 UNIQUE·복구 경쟁. 목록 전체 복원/History Undo는 추가하지 않음 |
| 댓글·관계·신고 / responseVisibility·ResponseModeration·moderation types, F18~23/29~36/38 | 삭제 tombstone·자식 답글 보존, 숨김 조상과 직접 부모의 쓰기 제한, owner 토론 조작과 본인 편집 구분, 박수50/응답 반응 별도, 신고와 선택적 block 원자 확정 | 역할별 전체 경로·동시 작성/삭제/숨김·반복 신고·현재 접근 재검사. FK만으로 순환/모든 권한이 해결되지 않음 |
| 읽기·개인 이력·강조 / article/explanation/highlight/history, F14~16/24/25/29 | 본문/설명 버전과 선택 구절 결속, 본인 강조와 보관 타인 표시 구분, 개인 이력 삭제가 통계 삭제/감소 아님. guest 설정/로그인 설정·Web 테마 분리 | 본문 canonical text와 클라이언트 선택 대응, 접근 철회·늦은 이력 입력, native 선택/재실행 |
| 탐색·공유 / search/catalogSearch·topics·sharing, F01~05/12/13/17/21/39/40 | stable typed ID와 검색 정규화·기준 순서·현재 접근 검사. 큐레이션 preview와 실제 목록 순서 분리. 공개/Unlisted URL, 본인 또는 Friend의 회원 글 Friend Link, 카드 이미지와 원본 파일 구분 | 실제 딥링크/서명·권한 철회·native 공유/파일 저장·운영 성능. 추천 fixture 순서를 미공개 알고리즘으로 주장하지 않음 |
| 구매·혜택·음원 / membership source/session·listeningOptions·downloads, F26~28/48/54/60 | 요청/검증 거래/구독/현재 혜택 분리, 기존 자격과 새 unknown 분리, 본인 작성 Friend Link 예외 유지.15개 논리 음성/Done·Cancel·기기 재생, source의 transient 성공은 스토어/음원 성공 아님 | MM-P01/MM-U01/CA-P03. 현재 조회·메뉴까지 전역 차단하지 않고 유료 호출/완전 사본 활성화에 필요한 근거 검사 |
| 선호·알림·발송 / notifications types/tests·Digest store, F06/43/44/58/59 | 17개 선호의 필드별 저장과 표시 설정 전체 저장 구분. 설치 proof/generation·현재 계정 결속, 목적지 검사→이동→읽음, 읽음은 발송/Read와 별개. 최근10호는 조회 범위 | APNs/FCM·이메일·OS 및 NS-U01/03. 실제 계정 전환 수신·발송 unknown·provider 재조회 검증 |
| 통계 / statsValidation·storyStats/useStoryStats, F63 원본2장 | 공개5초/30초 의미, UTC/Updated daily/0/null, 입력 receipt→인정→cut/fact→집계/완료. Lifetime 전체 글 manifest·발행일/제목·동률·페이지 고정. late 입력은 새 세대, 미판정/수집 단절은0/완료가 아님 | NS-U02/03. author fixture는 reader가 아님. 글별→작가 SUM은 중복 대상 범위 확인 후 가능. 조회/Refresh·본문GET·알림읽음은 인정이 아님 |
| Web·공통 품질 / Web support/contact·ThemeSwitcher, FRONT/COMMON | 6개 정적 경로·mailto/복사·브라우저 설정은 비HTTP 경계. 지원 메일 열림은 접수 아님. N01~06·INT01~05·QRY01~07을 모두 endpoint/테이블로 강제하지 않음 | 실제 호스팅·OS·접근성·운영 연락처/정책. UI 테스트와 실기기 검증을 구분 |

책임 분리는 React Native → Kotlin/Spring application → JPA/JDBC → Supabase PostgreSQL이다. Auth·Storage는 별도 관리 경계다. 모듈형 모놀리스·api/application/domain/infrastructure, application의 권한/흐름/TX 소유, 순수 domain, 다른 모듈 repository 직접 변경 금지와 단순 CRUD의 자기 repository 접근 허용을 유지한다. 새 계층/포트나 별도 서비스 분리를 강제하지 않았다.

공통 잠금 순서는 AppUser → 해당 계정 aggregate(MEM-07 등) → library scope/list/catalog/discussion 등 기존 모듈 순서 → 하위 관계/receipt다. 동일 단계 복수 ID는 정렬하며 기기 교체 중 이전 계정 잠금을 역순 획득하지 않는다. outbox·업무 결과는 같은 DB commit, 공급자 호출은 commit 밖이다. 외부 unknown을 새 명령/과금/발송으로 무조건 반복하지 않는다. SQL 시험의 WHERE/version·잠금·generation 절차는 제품 application을 대신하지 않는다.

## 4. 영역·테이블·API 판정

| 영역 | 작성 / 계약 검토 | 이번 판정 |
| --- | --- | --- |
| 공통 기준 | 기존80/80 작성·대조 | 소유/저장 위치·모듈·TX·에러/멱등·권한/운영 책임 대조. 실제 Supabase 권한 구성은 별도 |
| 영역1 계정·프로필·온보딩·설정 | 12/12 · 12/12 | 문서 적합. S6-R01 오류 위치 보완. Auth 실제 연동 미실행 |
| 영역2 콘텐츠·카탈로그·파일 | 17/17 · 16/17 | 문서 적합 범위 유지. CA-F17/CA-P03 유지, 이전 NULL2건 정합성 확인 |
| 영역3 목록·소통·탐색·공유 | 62/62 · 62/62 | 문서 적합. 시트 확정·공개 철회·tombstone·오류 위치 재대조. 실제 API 권한/동시성은 구현 후 |
| 영역4 결제·구독·혜택·미디어 | 20/20 · 17/20 | MM-F08/13/15 유지. 최신 분할 설계 설명과 자원/HTTP 오류 구분 보완 |
| 영역5 알림·발송·통계 | 24/24 · 19/24 | NS-F12/17/20/21/22 유지. 공개 정의와 수집/인정/집계 완료·수명 경계 보존 |
| 통합 | 73테이블·831컬럼·115HTTP | 구조/참조/예시·추적 대조. DDL 변경 없음. 115HTTP 실제 실행은 미검증 |

요구80개는 아래에서 각각 문서 판정과 남는 범위를 기록한다. 기존 1~4단계의78/80과 단계5의126/135는 다른 분모다. 단순히 조건부 사안과 연결된 API/테이블 수를9행 또는6사안과 더하지 않는다. 테이블의 `conditional`도 구조 적용 표식이지 공급자 없이 업무 기능 전체를 활성화해도 된다는 뜻이 아니다.

## 5. 조건부6사안: 차단 범위·필요 근거·완료 조건

| 사안 / 기존 행 | 이미 정리된 문서·기술 계약 | 구현 전 남는 계약·자료와 차단 범위 | 다음 조치·실행 완료 조건 |
| --- | --- | --- | --- |
| CA-P03 / CA-F17+MM-F15 | 본문과 모든 사진의 동일 버전/완전성, 권한·출처·다운로드 이벤트·사본 재조정 경계 | 실제 앱의 Unsplash 적용 근거와 해당 자산의 영속 오프라인 저장/출처/삭제 조건. **외부 사진이 포함된 완전 오프라인 사본**의 활성화 차단. 일반 본문·카메라/라이브러리 업로드·목록 관리는 독립 | 적용 계정/앱·자료 버전·조건을 정리한 뒤 기기에서 다운로드→종료→offline 재실행→사진 전체·철회/삭제 확인. 사진을 빼고 성공시키지 않음 |
| MM-P01 / MM-F13 | AUD02/03의 불변 binding·분할 전체 계획·조각 receipt·세대 fence·unknown 재시작 금지 | 인증된 공급자 전체 카탈로그, 실제15개 ID/model/API 버전·지원 언어·계정 한도/산출물 조건. **실제 음원 준비/출력** 차단.15개 논리 메뉴·옵션 계약은 유지 | 매핑 자료 확보 후 경계/아주 긴 본문 전체 합성, 조각 누락·응답 유실·세대 교체, 실제 duration/seek/위치·기기 재생 대조. 미매핑 음성을 임의 대체하지 않음 |
| MM-U01 / MM-F08 | 구매 요청/거래/구독/혜택, 안정된 계정 binding·검증/재동기화·역순 수렴 | 실제 Apple/Google 상품·group/base plan·국가/통화/가격·허용 플랜 변경 효력/설정·수신 인증 자료. **신규 구매/플랜 변경 및 실판매** 차단 | 샌드박스 자료로 표시 상품=요청 상품=검증 거래 확인. 취소/응답 유실/복원/갱신/해지·만료/환불·계정 혼동 대조. 보관 SGD 예시는 판매 가격 아님 |
| NS-U01 / NS-F12+NS-F17 | 설정17필드, 이벤트/수신자 중복 키, SYS02 원자 분배·예약 키, 발송 attempt/unknown/기기세대 | 로컬/공식 자료로 확인되지 않은 정확한 발생 대상·수신자 제외·tailored 산정·Digest 편성/빈 호·시각/일 경계. 실제 채널의 인증/재조회 계약도 필요. **새 알림 생산·자동 편성/발송** 차단 | 먼저 관찰/공식/공급자 근거의 적용 범위를 확정하고 해당 producer만 활성화. 중복 slot·채널 off·접근 철회·A→B→A·응답 유실/실제 수신 검증. 선호 저장·기존 알림 읽음/조회까지 막지 않음 |
| NS-U02 / NS-F20+NS-F21 | View5초/Read30초, 주장/접수/인정 분리, ANA06 순번·ANA07 input cut, 미판정/단절 차단·고정 manifest | 실제 reader/guest 범위·누적 방식·지표별 중복 대상·일 경계·글별→작가 합산 가능성·수집 범위/완료 증거가 미확인. **신규 실측 접수/인정과 실측으로 채운 완료 통계** 차단 | 수집/인정 계약을 근거에 따라 version으로 고정한 후4,999/5,000·29,999/30,000ms, 재전송/별도방문·계정 전환·날짜 경계·늦은 입력·cut/재집계 시험. 기초 조회 DTO/0-null 표시·기존 검증 snapshot은 독립 |
| NS-U03 / NS-F22 | payload·원본 사실·집계·최소 영수증 분리, 진행 중 build/발송 보호, 접수 종료 경계·purge 순서·재집계 한계 | 목적별 보존/폐기 근거·복구 가능 구간·키/백업/공급자 잔존 자료의 처리 계약 미확인. **자료 자동 purge 및 운영 수집/발송의 수명 확정** 차단 | 대상별 자료·용도·소유자·시작/종료·최소 근거·복구 범위를 작성하고 공급자 자료와 대조. 삭제/FK/진행 작업·백업 복원·재집계 불가 구간 시험.10호 조회·기술 TTL을 제품 보존 기간으로 대체하지 않음 |

**6사안 해결0·유지6, 조건부 행 해소0·유지9.** ‘문서로 더 정리할 기술 구조’와 ‘근거 없이는 제품 의미를 정할 수 없는 부분’, ‘실제 계정 자료’, ‘구현 뒤 시험’을 위와 같이 구분했다. 구현 후 시험을 못 했다는 이유로 관계·조회·설정·안전한 명령 계약을 모두 미완료로 되돌리지 않았다. 반대로503/미설정 응답을 구현할 수 있다는 이유로 해당 최종 기능을 완료 처리하지 않는다. 공개 자료에 없는 Medium 내부 알고리즘/스키마가 필요하다고 추측하거나 사용자에게 이미 정한 기능을 다시 선택하라고 요구하지 않았다.

## 6. 이번 검사·기존 실행·미실행

이번 결과는 [서비스6 검사](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage6-review-result.json)와 [FE 시험 요약](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage6-fe-test-result.json)에 기록한다. 기존 검사의 고정 date 필드는 작성 당시 날짜일 수 있으므로, 이번 실행 시각·종료 코드는 서비스6 결과의 executedAtUTC/validationRuns로 구별한다.

| 구분 | 결과 / 한계 |
| --- | --- |
| 이번 정적·회귀 | DDL·공식 OAS 구조/예시·추적/링크·서비스5 회귀·6사안 및 새 서비스6 반례/보존 검사를 수행. 최종 집계는 연결 결과에 기록 |
| 이번 FE 기존 시험 | 23개 파일×iOS/Android Jest 설정=46 suites,298 tests. 최초44 suites/296 tests 통과, 프로필 대명사 사례가 양쪽에서5초 timeout. 코드·설정/timeout 변경 없는 해당 파일 재실행2 suites/12 tests 통과. 최초 실패를 삭제하지 않았고 원인을 확정하지 않음. 실제 iOS/Android 기기 실행은 아님 |
| 기존 일반 PostgreSQL | 기존17.12에서73/831 카탈로그·173FK·616제약·154별도 인덱스,1,764 assertions·실제 독립 연결5경합·DB 부정 대조6건·복구. 제한된 DML26테이블. 별도 도구 실패 시험9건을 DB9회 시험으로 세지 않음 |
| 이번 PostgreSQL | **미재실행**. PATH에 postgres/psql/initdb/pg_ctl 없음, 이전 임시 빌드·전용 socket 정리 상태. DDL/DB 실행기/SQL 변경 없음과 당시 입력 hash 동일성을 확인했다. 추적표 변경은 검사 대상 물리 속성을 바꾸지 않았음을 별도 비교했다. 이를 새 DB 실행으로 표시하지 않음 |
| 실제 Supabase | 미실행. 기존 auth.users(id PK) fixture는 실제 Auth/Storage/관리 역할·RLS/Data API·TLS/풀러 호환성의 증거가 아님 |
| Spring·HTTP·공급자·기기 | 미실행. 제품 백엔드 구현 없음. API 권한·트랜잭션 프록시·외부 효과·실제 발송/구매/합성·offline 파일·실기기·운영 성능/복구는 별도 |

최종 정적 집계: DDL10,340 assertions/반례10건, OpenAPI7,501 assertions/279예시/256부정 사례, 추적69문서/10,457개 로컬 링크·앵커/305요구-API 연결, 기존 서비스5 회귀1,344 assertions,6사안140 assertions/반례8건, 서비스6 전용926 assertions/부정 대조6건 통과. 이 수치는 각 검사기의 서로 다른 검사 단위이며 하나의 전체 실행 시험 수로 더하지 않는다.

재현: 저장소 루트에서 `python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_stage6_review.py`를 실행한다. 필요한 기존 정적 도구는 [검증 안내](../AGENT/DESIGN/DB_API_INTEGRATION/VALIDATION.md)에 있다. 향후 격리 PostgreSQL을 준비한 뒤 [기존 실행 명령/전제](../AGENT/DESIGN/DB_API_INTEGRATION/DATABASE_EXECUTION.md)를 따른다. 기존 데이터 DB에000~030을 upgrade처럼 적용하지 않는다. 새 환경 설치·Docker 기동·설정 변경은 이번에 하지 않았으며 별도 승인 후 진행할 대상이다.

## 7. 공식 자료 재확인

확인일2026-12-06. 아래 자료를 직접 조회했다. 공급자 계정/환경 확인이나 원본 Medium의 실제 실행을 대신하지 않는다.

| 자료·버전/플랫폼 | 적용·로컬과의 차이·한계 |
| --- | --- |
| [OpenAPI3.0.4](https://spec.openapis.org/oas/v3.0.4.html#specification-extensions) | x-확장은 허용되지만 의미 지원은 도구마다 선택적이다. 공식 구조 검사 통과가 잘못된 오류 메타데이터를 잡아주지 않으므로 별도 회귀 추가. 현재 버전 유지 |
| [PostgreSQL17 제약](https://www.postgresql.org/docs/17/ddl-constraints.html) | CHECK의NULL 수용·다른 행 검증 한계 확인. 기존 두NULL 보완 및 행별 제약과 application 전체 계획/권한 검사의 구분에 적용 |
| [Supabase 관리 사용자](https://supabase.com/docs/guides/auth/managing-user-data) | auth.users의PK 참조 경계 확인. 안내의public/profile cascade 예제를 우리 app 스키마·RESTRICT·application bootstrap으로 자동 대체하지 않음 |
| [Supabase API 보안](https://supabase.com/docs/guides/api/securing-your-api) | Data API 노출·grants/RLS·비활성 설정을 실제 환경에서 별도 확인해야 함. Spring JDBC 구조는 유지하며 현재 프로젝트에 설정이 적용됐다고 주장하지 않음 |
| [Spring @Transactional](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html) | 조회 문서7.1.0의 proxy/self-invocation 경계를 참고. 프로젝트 Spring 버전을 새로 채택한 것이 아니며 실제 사용할 Boot/Framework 조합에서 재검증. SQL TX 성공은 프록시 시험이 아님 |
| [Medium Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats) | Web/App 안내,2026-11-13 갱신.5초/30초와 사용자/일 중복 제거 공개 의미 확인. 최신 시간별 갱신·추가 지표/상세 화면을 F63의UTC/Updated daily·두 지표/현재 정렬로 덮어쓰지 않음. 내부 reader 키/시간 누적/수집 완료까지 설명하지 않음 |

나머지 공급자 자료의 과거 확인일·적용 조건은 [6사안 원문](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md#7-공식-근거적용-조건)에 유지한다. 이번에 실제 계정 카탈로그/상품/발송 설정을 조회했다고 표시하지 않는다.

## 8. 서비스7 인계 순서·수용 조건·사용자 준비

| 순서 | 지금 넘길 수 있는 범위 | 선행 조건 / 완료 증거 |
| --- | --- | --- |
| 1 | 모듈 경계·오류/검증·권한 문맥·명령 receipt·TX/관측 기반 구현 | 실제 backend 버전·개발 환경 확인. domain 순수성·다른 모듈 직접 repository 접근 방지. 실제 application 통합 시험에서 rollback/멱등/교착 재시도/늦은 응답 검증 |
| 2 | 격리 Supabase 호환성·migration/runtime 역할 검증 | 로컬 격리 환경 또는 명시 승인된 전용 비운영 프로젝트 필요. PostgreSQL17/UTF8/관리 Auth PK·Storage·권한·Data API 비노출·접속/풀러/TLS 대조. 환경 준비는 사전 승인, 운영/공유 DB 사용 금지 |
| 3 | 계정/bootstrap·프로필·설정·카탈로그 → 초안/파일/발행 → 목록·소통·탐색·공유 | 공급자 SDK를 대역 처리한 단위 시험과 실제Auth/Storage 시험 구분. 요구별 현재 접근·확정/취소·응답 유실·계정 교체·삭제/철회·페이지 수용 조건을 실제API로 확인. CA-P03이 일반 업로드/발행 전체를 막는 것은 아님 |
| 4 | 선호/기기 연결·기존 알림/Digest 조회·통계 조회 형식, 구매/음원/발송/집계의 내부 상태 기계 | 기존 verified 자료와 명시적 미설정/결과 불명 분기 구현은 가능. ‘실제 자료 준비 전인 기능’의 정상 성공을 합성하지 않음. 기기 proof/권한·원문 접근·current entitlement 재검사 |
| 5 | 조건부 기능 활성화와 공급자/기기 검증 | 위6사안의 해당 계약/자료를 먼저 확보한 기능부터 진행. 새 실측·자동 편성/발송·구매/합성·영속 오프라인·자동purge는 각 선행 조건 해소 후. 전체 통합/출시 판정은 서비스8/9의 별도 증거 필요 |

사용자가 준비할 것은 새 기능 선택이 아니라 **실제 사용할 환경·계정과 비밀값을 제외한 설정 근거**다. Supabase 호환 시험 전에 격리 방식과 프로젝트/PG버전·접속 방식·역할/노출 설정 현황, Auth/Storage 연결 전에 공급자 활성화/redirect·버킷 정책 현황이 필요하다. 구매 구현 전 Apple/Google 샌드박스·상품 매핑/변경 설정, 음원 연결 전 전체 음성 카탈로그/계정 한도, 외부 사진 offline 연결 전 적용 조건 자료, 발송 전 채널 설정/대상·일정 근거가 필요하다. 토큰·서비스 키·결제 비밀은 보고서/채팅/저장소에 붙이지 않고 후속 승인된 비밀 관리 경로에서 사용한다.

NS-U01/02/03의 공개 자료 공백은 계정만 준비하면 자동 해결되는 문제가 아니다. 확인 가능한 근거와 자체 기술 구현으로 정할 수 있는 범위를 먼저 대조하고, 동일성을 입증할 수 없는 부분은 그대로 표시한다. 현재 독립 구현을 막는 새 사용자 결정 질문은 없다. 조건부를 후속으로 이름만 옮겨 닫지 않았으며 실제 활성화 전 차단 범위를 위 표로 유지한다.

## 9. 수정 후 별도 검토

1. 코드·보관 관찰→상위 계약→상세/통합 방향에서 각 요구의 소유/확정/복구 의미를 대조했다. 반대로73테이블·115연산의 요구 연결과 비HTTP/내부 처리 이유를 검사했다.
2. 보완 뒤 HTTP 오류/필드 오류/자원 상태 코드를 재대조하고, 정상 INVALID_SELECTION과 기존 입력/응답/권한 스키마가 유지되는지 확인했다. 기준 커밋과 변형 반례가 실패하는 별도 검사도 추가했다.
3. 기존 DB결과→SQL→추적, 추적→SQL→결과로26개 범위를 확인했다. physical trace·DDL·실행 SQL 동일성과 이전 결과 파일 미변경을 검사했다. 데이터 시나리오 표식은 모든 동작 실행을 뜻하지 않는다.
4. 최신 AUD03 설명과 원본 API/조건부/DDL을 다시 대조했다. 15음성·전체 본문·unknown 복구의 실제 시험 대기는 그대로다.
5. 인접 계약의 권한·private/재공개·계정세대·late 측정·재집계·삭제/보존을 확인하고, 조건부9행/6사안·미실행 Supabase/Spring/기기/공급자를 재집계했다. 확인 범위에서 추가 수정할 문서 모순은 발견하지 못했다. 전체 실서비스 동일성·무결함을 보증하는 판정은 아니다.

최종 보존 확인: 시작 tracked1,387개와 비교해 수정15개는 이 검토의 문서·OpenAPI 메타데이터·추적/검사 결과에 한정되며 추가4개는 본 기록·서비스6 검사기/결과·FE 시험 요약이다. FE·Web·medium·제품/환경 파일·DDL·기존 DB 실행 결과는 변경하지 않았다. HEAD3699379 유지, 커밋·push·외부 문의/발송·배포 없음.

## 10. 요구 ID별 판정

각 행의 ‘대조’는 문서/현재 FE 계약 검토 수행을 뜻한다. 실행 완료 여부는6절, 조건부 차단 범위는5절을 함께 읽는다. API·테이블·상세 source의 개별 연결은 기존 [추적 JSON](../AGENT/DESIGN/DB_API_INTEGRATION/validation/traceability.json)의 동일 ID를 재사용한다. 아래 ‘조건부 연결’은 기존 명시 연결14개이며 그 밖의 요구도 실제Auth/Storage/기기/공급자 검증이 완료된 것은 아니다.

| 요구 ID | 문서 판정 | 대조한 핵심 / 남는 경계 |
| --- | --- | --- |
| [NFR-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-001) | 대조 | 인증/현재 권한·비공개 마스킹·외부 서명·민감값 비노출; 실행 별도 |
| [NFR-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-002) | 대조 | 확정 데이터·화면 임시값·설치 상태와 계정별 지속/재실행 범위 분리 |
| [NFR-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-003) | 대조 | 멱등/버전/원자 확정·영속 순번/cut; DB와application책임 구분 |
| [NFR-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-004) | 대조 | 로딩/빈 결과/오류/결과 불명·제출 전후 취소·복귀/재진입·입력 유지 |
| [NFR-005](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-005) | 대조 | 공유/저장/파일/사본 수명·계정 격리·진행 작업 보호 |
| [NFR-006](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-006) | 대조 | iOS/Android·OS권한·뒤로가기/키보드·Safe Area·큰 글자/접근성·native 결과 별도 |
| [NFR-007](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-007) | 대조 | 주체/명령/상관 ID·최종 결과/재처리 추적·인증/결제 비밀 비노출; 실연동 별도 |
| [NFR-008](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-008) | 대조 | 성능/관측·운영 재시도/복구; 작은 합성 EXPLAIN은 부하 보장 아님 |
| [NFR-009](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-009) | 대조 | 지원/미지원·최신결정·공식/보관 차이·Facebook 제외 |
| [REQ-AUTH-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-001) | 대조 | 가입3수단·로그인X 추가; Facebook은 사용자 결정으로 제외 |
| [REQ-AUTH-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-002) | 대조 | email challenge와 업무 bootstrap 분리;6자리·재전송/옛 시도 무효화 |
| [REQ-AUTH-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-003) | 대조 | 로그인 취소/실패·원래 맥락 복귀; 개인 명령 자동 재실행 없음 |
| [REQ-AUTH-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004) | 대조 | 로그아웃 실패의 기존 세션·성공 후 계정/설치 세대 분리 |
| [REQ-AUTH-005](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) | 대조 | 신규 계정 단계·관심사3개와 실제 Follow 확정 분리 |
| [REQ-AUTH-006](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-006) | 대조 | 권한 안내/선택은 온보딩, 실제 OS 허용은 설치 원본 |
| [REQ-DISC-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001) | 대조 | For you/Following/Featured와 현재 접근·개인 추천 제외; 새 알고리즘 확정 없음 |
| [REQ-DISC-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002) | 대조 | 정규화 검색·빈 입력·탭/토픽·최신 요청·페이지 |
| [REQ-DISC-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) | 대조 | 토픽/큐레이션/추천의 typed ID·기준 순서·미리보기와 실제 목록 분리 |
| [REQ-DISC-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) | 대조 | 관계/읽기 기록 기반 추천 조정과 표시 원본 분리 |
| [REQ-DISC-005](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005) | 대조 | Show less와 현재 scope의Undo·늦은 복원/다른명령 구별; mute/block/이력 삭제와 별개 |
| [REQ-LIST-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) | 대조 | Save to의 목록별 변경/부분 확정·북마크 합집합 |
| [REQ-LIST-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) | 대조 | 이름60/설명280·Reading list 보호·목록 삭제가 원문 삭제 아님 |
| [REQ-LIST-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-003) | 대조 | 메모의 항목 소속·재정렬 Done/Cancel·현재 구성 version |
| [REQ-LIST-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-004) | 대조 | Remove와 Undo scope/명령·인접 순서·접근 재검사 |
| [REQ-LIST-005](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) | 대조 | private 전환은 타인 저장 해제; 재공개 자동 복원 없음 |
| [REQ-LIST-006](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-006) | 대조 | 소유 목록과 방문자 투영의 동일 ID/owner·조회/공유/반응 연결 |
| [REQ-MEDIA-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-001) | 대조·조건부 연결 MM-P01 | 15개 논리 음성·0.5~4배속·Done·닫기·background 정지; 실제 합성 MM-P01 |
| [REQ-MEDIA-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-002) | 대조·조건부 연결 CA-P03 | 기기 job/취소/부분 재사용·변경된 manifest·자격 상실 후 사본 제거 |
| [REQ-MEDIA-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-003) | 대조·조건부 연결 CA-P03 | 완전 본문+사진·계정/버전/권한·실기기 영속성·CA-P03 |
| [REQ-MEDIA-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-004) | 대조 | Friend 자격과 설치 단위8아이콘·Apply/실제 OS 결과 분리 |
| [REQ-MEM-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-001) | 대조 | 모든 진입점의 같은 계정 자격·원래 명령 자동 재실행 없음 |
| [REQ-MEM-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-002) | 대조·조건부 연결 MM-U01 | 임시 등급/월연 선택·보관 가격과 실제 offer 분리; MM-U01 |
| [REQ-MEM-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-003) | 대조·조건부 연결 MM-U01 | 표시/선택/검증 상품·소유 계정 일치; 실제 상품 설정 미확인 |
| [REQ-MEM-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-004) | 대조·조건부 연결 MM-U01 | 요청→검증 거래→자격과 success/welcome 분리; 실구매 미검증 |
| [REQ-MEM-005](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-005) | 대조 | 닫기/주기/세션 변경이 외부 거래 취소 증명 아님; 결과 재확인 |
| [REQ-MEM-006](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-006) | 대조 | 응답 요청/계정/상품/확정 시각과 검증 사실 대조 |
| [REQ-MEM-007](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) | 대조 | 동일 명령·별도 명령의 같은 거래·역순 이벤트 구분 |
| [REQ-MEM-008](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-008) | 대조·조건부 연결 MM-U01 | 동일 플랜 비활성·Friend→Member 제한·변경 효력 MM-U01 |
| [REQ-MEM-009](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009) | 대조 | 현재 audio/offline·Friend icon·작성자 Friend Link 예외 |
| [REQ-MEM-010](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010) | 대조 | 복원/재조회는 검증 거래와 동일 계정에 결속; 실제 스토어 시험 별도 |
| [REQ-MEM-011](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-011) | 대조 | 갱신/해지 요청/만료/환불의 효력 구간·역순 수렴; 실연동 별도 |
| [REQ-MEM-012](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-012) | 대조 | 회원 글 표시·현재 읽기 유지; 안내만 있는 혜택·새 paywall 확장 없음 |
| [REQ-NOTI-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001) | 대조·조건부 연결 NS-U01, NS-U03 | 본인 알림의 목적지 확인→이동→읽음·가림·발송과 독립 |
| [REQ-NOTI-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-002) | 대조·조건부 연결 NS-U01 | 17필드별 저장·두 Digest 빈도·Done/Cancel·master off 비삭제 |
| [REQ-NOTI-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-003) | 대조·조건부 연결 NS-U03 | OS 권한·계정 선호·설치 token/proof/generation·발송 결과 분리 |
| [REQ-NOTI-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-004) | 대조·조건부 연결 NS-U01, NS-U03 | 최근10개 발행분·선택 Done/Cancel·목록/내용 오류·보존과 분리 |
| [REQ-READ-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-001) | 대조·조건부 연결 NS-U02 | Public/Unlisted/보관 본문 접근과 개인 이력·실측 별도 |
| [REQ-READ-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-002) | 대조 | 현재 글 수준과 defaultLevel 저장·본문 표현 version 분리 |
| [REQ-READ-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-003) | 대조 | 개인 강조 원본과 보관 타인 강조 표시·저장시점 제목/작성자 |
| [REQ-READ-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-004) | 대조 | UTF-16 인용 범위·같은 표현/버전·서로게이트·사진 경계 |
| [REQ-READ-005](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-005) | 대조 | visit/삭제 경계·late 입력·전체 clear; 통계 원본/계수와 독립 |
| [REQ-SET-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-001) | 대조 | guest/계정 테마·본문 설정 전체 저장과 알림 필드 저장의 차이 |
| [REQ-SET-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002) | 대조 | 계정 이메일 표시·프로필/관계/수신 설정 연결; Facebook 제외 |
| [REQ-SET-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-003) | 대조 | 내부 안내→명시 외부 열기·복귀; 실제 서비스 주소는 출시 준비 |
| [REQ-SET-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-004) | 대조 | 기기 설정/앱 알림/아이콘 목적지; 진입만으로 저장/OS허용 안 함 |
| [REQ-SHARE-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-001) | 대조 | typed ID의 안정 URL·공개/Unlisted·현재 권한·외부 창 복귀 |
| [REQ-SHARE-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-002) | 대조 | 회원 전용 글 작성자 또는 Friend·grant/혜택/현재 원문 접근 |
| [REQ-SHARE-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-003) | 대조 | 링크 해석/공유 후 현재 원문 권한 재검사·private/삭제/철회·Friend grant·인용 범위 |
| [REQ-SHARE-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-004) | 대조 | 공유 카드 캡처/저장·실제 OS 결과; 원본 사진 다운로드와 다름 |
| [REQ-SOC-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) | 대조 | 본인/타인 Profile·대명사 Done과 Save·프로필 사진 수명 |
| [REQ-SOC-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) | 대조 | Follow/Unfollow와 writer email·현재 주체/대상 종류 |
| [REQ-SOC-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) | 대조 | mute/block/hide의 효과·본인 차단 금지·원문/목록/댓글 접근 |
| [REQ-SOC-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-004) | 대조 | 박수의 본인 기여0~50·합계·중복 명령·관련도 정렬과 구분 |
| [REQ-SOC-005](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) | 대조 | 본문/목록 discussion·인용·직접 부모/조상·본문 수정/삭제 |
| [REQ-SOC-006](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) | 대조 | 토론 owner의 상태/숨김과 작성자 수정 권한·정책 안내 |
| [REQ-SOC-007](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) | 대조 | 신고 사유/대상·선택적 block 같은 commit·접수와 제재 분리 |
| [REQ-SOC-008](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-008) | 대조 | 본인 응답 반응 제한·삭제 tombstone·자식 답글/인용/반응 제거 구분 |
| [REQ-SOC-009](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) | 대조 | 긴 댓글 더보기/접기·인라인 답글 펼침·페이지/맥락·숨김 조상/삭제 자리 |
| [REQ-STATS-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) | 대조·조건부 연결 NS-U02, NS-U03 | 5초/30초·user/day 공개 의미·본인 Public/Unlisted·Lifetime 전체 manifest/정렬; NS-U02/03 |
| [REQ-STATS-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002) | 대조·조건부 연결 NS-U02, NS-U03 | UTC·Updated daily·0/null·Refresh 독립·cut/완료/재집계 분리; NS-U02/03 |
| [REQ-WEB-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-001) | 대조 | 정적6경로·더미 콘텐츠/본문 dialog·실제호스팅 별도 |
| [REQ-WEB-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-002) | 대조 | Kor/Eng·브라우저 저장/실패·OS테마·앱 계정 설정과 독립 |
| [REQ-WEB-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-003) | 대조 | 문의 검증·mailto/복사·삭제 안내; 서버 접수/탈퇴 API 없음 |
| [REQ-WRITE-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-001) | 대조 | 편집기 로컬 상태와 확정 문서 snapshot·본문/선택 표현 보존 |
| [REQ-WRITE-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-002) | 대조 | Undo/Redo·사진 경계·임시 hold·제출/정리 보호 |
| [REQ-WRITE-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-003) | 대조 | 사진/멘션 stable ID·준비/확정·늦은 선택 폐기 |
| [REQ-WRITE-004](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-004) | 대조 | 600ms mock 자동 저장을 운영 SLA로 확정하지 않음; 초안 재진입/충돌 |
| [REQ-WRITE-005](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-005) | 대조 | 미리보기·토픽0~5·Publication 자격·Unlisted·Save/Cancel |
| [REQ-WRITE-006](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-006) | 대조 | 발행 권한/본문/파일/토픽·Story+revision+receipt+종결 원자성 |
| [REQ-WRITE-007](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-007) | 대조 | 늦은 자동 저장/중복 발행·결과 유실 재조회·완료 draft 재생성 금지 |

## 11. 테이블·API별 판정 목록

아래 전수 목록은 개별 source·요구·열·FK·연산과 기존 실행 근거를 가진 추적표의 ID를 그대로 사용한다. ‘구조 대조’는 물리 구조 정합성, ‘조건부 구조’는020/030의 조건부 내부 저장 구조다. 나머지 구조도 사용하는 업무의 실제 공급자 계약 확정과 동일하지 않다. API의 조건부 연결은 자동 비활성 목록이 아니며 기존 조회/메뉴까지 막지 않는다.

### 테이블73개

| ID / 원본 상세 | 이름 / 컬럼 | 구조 판정 | 기존 일반PG 데이터 시나리오 |
| --- | --- | --- | --- |
| [DB-ACC-01](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md) | app_user / 4 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-ACC-02](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md) | profile / 9 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-ACC-03](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md) | onboarding_progress / 9 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-ACC-04](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md) | display_preference / 9 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-ACC-05](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md) | reading_preference / 5 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-ANA-01](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | story_day_aggregate / 6 | 구조 대조 | 특정 거절 SQL만; 전체 정상 흐름 아님 |
| [DB-ANA-02](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | aggregation_coverage / 15 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-ANA-03](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | measurement_receipt / 15 | 조건부 구조 | 제한된 SQL 사례 있음 |
| [DB-ANA-04](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | recognized_measurement / 10 | 조건부 구조 | 제한된 SQL 사례 있음 |
| [DB-ANA-05](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | aggregation_story / 6 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-AST-01](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | asset / 26 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-AST-02](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | asset_preparation / 45 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-AST-03](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | asset_hold / 11 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-AST-04](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | asset_hold_item / 4 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-AUD-01](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | audio_preparation / 19 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-AUD-02](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | audio_resource / 27 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-CAT-01](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | publication / 13 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-CAT-02](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | publication_write_access / 6 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-CAT-03](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | topic / 10 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-CAT-04](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | related_topic / 3 | 구조 대조 | 특정 거절 SQL만; 전체 정상 흐름 아님 |
| [DB-CAT-05](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | discovery_placement / 18 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-CAT-06](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | curation / 8 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-CAT-07](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | topic_curation / 3 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-CNT-01](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | draft / 11 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-CNT-02](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | draft_topic / 3 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-CNT-03](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | story / 9 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-CNT-04](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | published_revision / 12 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-CNT-05](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | level_content / 6 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-CNT-06](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | story_topic / 3 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-CNT-07](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | publish_receipt / 11 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-CNT-08](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) | document_reference / 9 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-COM-01](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | follow / 11 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-COM-02](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | mute / 8 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-COM-03](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | block / 5 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-COM-04](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | hidden_story / 7 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-COM-05](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | clap_contribution / 7 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-COM-06](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | discussion / 9 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-COM-07](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | response / 12 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-COM-08](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | response_quote / 7 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-COM-09](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | response_reaction / 4 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-COM-10](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | report / 15 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-LIB-01](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | story_list / 16 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-LIB-02](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | list_item / 8 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-LIB-03](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | saved_list / 7 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-LIB-04](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | list_item_removal / 16 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-LIB-05](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | highlight / 12 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-LIB-06](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | reading_history / 6 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-LIB-07](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | library_user_state / 4 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-LIB-08](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | history_story_boundary / 4 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-LIB-09](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | library_undo_scope / 7 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-01](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | product_offer / 15 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-02](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | purchase_operation / 24 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-03](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | verified_transaction / 21 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-04](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | subscription / 22 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-05](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | provider_event / 22 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-06](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | membership_reconciliation / 9 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-07](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | membership_account / 15 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-08](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | subscription_item / 12 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-MEM-09](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | membership_reconciliation_item / 16 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-NOT-01](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | notification_preference / 6 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-NOT-02](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | device_registration / 17 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-NOT-03](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | notification / 17 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-NOT-04](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | delivery_attempt / 25 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-NOT-05](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | digest_issue / 7 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-NOT-06](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | digest_entry / 3 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-NOT-07](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | notification_account_state / 3 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-NOT-08](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | device_binding_challenge / 12 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-SHR-01](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) | friend_link_grant / 11 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-SYS-01](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md) | command_receipt / 9 | 구조 대조 | 카탈로그만; DML 미포함 |
| [DB-SYS-02](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | outbox_event / 19 | 구조 대조 | 제한된 SQL 사례 있음 |
| [DB-ANA-06](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | measurement_author_state / 8 | 조건부 구조 | 제한된 SQL 사례 있음 |
| [DB-ANA-07](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | measurement_intake_cut / 12 | 조건부 구조 | 제한된 SQL 사례 있음 |
| [DB-AUD-03](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | audio_segment / 16 | 조건부 구조 | 제한된 SQL 사례 있음 |

### HTTP115개

| API ID / 원본 상세 | method / path | 문서 판정 / 조건부 설명 연결 |
| --- | --- | --- |
| [API-ACC-001](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-001) | GET `/v1/me` | 대조 |
| [API-ACC-002](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-002) | PUT `/v1/me/bootstrap` | 대조 |
| [API-ACC-003](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-003) | GET `/v1/me/profile` | 대조 |
| [API-ACC-004](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-004) | PUT `/v1/me/profile` | 대조 |
| [API-ACC-005](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-005) | GET `/v1/me/onboarding` | 대조 |
| [API-ACC-006](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-006) | POST `/v1/me/onboarding/transitions` | 대조 |
| [API-ACC-007](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-007) | GET `/v1/me/preferences/reading` | 대조 |
| [API-ACC-008](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-008) | PUT `/v1/me/preferences/reading` | 대조 |
| [API-ACC-009](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-009) | GET `/v1/me/preferences/display` | 대조 |
| [API-ACC-010](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-010) | PUT `/v1/me/preferences/display` | 대조 |
| [API-AST-001](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-001) | GET `/v1/assets/image-candidates` | 대조 |
| [API-AST-002](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-002) | POST `/v1/me/asset-preparations` | 대조 |
| [API-AST-003](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-003) | POST `/v1/me/asset-preparations/{preparationId}/confirmation` | 대조 |
| [API-AST-004](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-004) | GET `/v1/assets/{assetId}/access` | 대조; CA-P03 |
| [API-AST-005](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-005) | PUT `/v1/me/asset-holds/{holdId}` | 대조 |
| [API-AST-006](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-006) | DELETE `/v1/me/asset-holds/{holdId}` | 대조 |
| [API-AST-007](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-007) | GET `/v1/me/asset-preparations/{preparationId}` | 대조 |
| [API-CNT-001](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-001) | GET `/v1/stories/{storyId}` | 대조; NS-U02 |
| [API-CNT-002](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-002) | GET `/v1/stories/{storyId}/explanations/{level}` | 대조 |
| [API-CNT-003](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-003) | GET `/v1/me/drafts` | 대조 |
| [API-CNT-004](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-004) | GET `/v1/me/drafts/{draftId}` | 대조 |
| [API-CNT-005](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-005) | PUT `/v1/me/drafts/{draftId}` | 대조 |
| [API-CNT-006](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-006) | POST `/v1/me/drafts/{draftId}/publications` | 대조 |
| [API-CNT-007](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-007) | GET `/v1/me/drafts/{draftId}/publications/{operationId}` | 대조 |
| [API-CNT-008](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-008) | GET `/v1/publishing/topics` | 대조 |
| [API-CNT-009](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-009) | GET `/v1/me/publishing/publications` | 대조 |
| [API-CNT-010](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-010) | GET `/v1/mention-candidates` | 대조 |
| [API-COM-001](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-001) | GET `/v1/me/follows` | 대조 |
| [API-COM-002](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-002) | PUT `/v1/me/follows/{kind}/{targetId}` | 대조 |
| [API-COM-003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-003) | PUT `/v1/me/writer-email-subscriptions/{writerId}` | 대조 |
| [API-COM-004](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-004) | GET `/v1/me/moderation-preferences` | 대조 |
| [API-COM-005](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-005) | PUT `/v1/me/mutes/{kind}/{targetId}` | 대조 |
| [API-COM-006](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-006) | PUT `/v1/me/blocks/{writerId}` | 대조 |
| [API-COM-007](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-007) | PUT `/v1/me/hidden-stories/{storyId}` | 대조 |
| [API-COM-008](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-008) | GET `/v1/reaction-targets/{kind}/{targetId}/claps` | 대조 |
| [API-COM-009](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-009) | POST `/v1/reaction-targets/{kind}/{targetId}/clap-commands` | 대조 |
| [API-COM-010](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-010) | GET `/v1/discussions/{kind}/{targetId}` | 대조 |
| [API-COM-011](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-011) | GET `/v1/discussions/{kind}/{targetId}/responses` | 대조 |
| [API-COM-012](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-012) | GET `/v1/responses/{responseId}/replies` | 대조 |
| [API-COM-013](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-013) | GET `/v1/responses/{responseId}` | 대조 |
| [API-COM-014](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-014) | POST `/v1/discussions/{kind}/{targetId}/responses` | 대조 |
| [API-COM-015](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-015) | PATCH `/v1/responses/{responseId}` | 대조 |
| [API-COM-016](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-016) | DELETE `/v1/responses/{responseId}` | 대조 |
| [API-COM-017](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-017) | PUT `/v1/responses/{responseId}/my-reaction` | 대조 |
| [API-COM-018](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-018) | PUT `/v1/discussions/{kind}/{targetId}/state` | 대조 |
| [API-COM-019](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-019) | PUT `/v1/responses/{responseId}/visibility` | 대조 |
| [API-COM-020](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-020) | GET `/v1/discussions/{kind}/{targetId}/hidden-responses` | 대조 |
| [API-COM-021](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-021) | POST `/v1/me/reports` | 대조 |
| [API-COM-022](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-022) | GET `/v1/me/report-operations/{operationId}` | 대조 |
| [API-DIS-001](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-001) | GET `/v1/feed` | 대조 |
| [API-DIS-002](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-002) | GET `/v1/explore` | 대조 |
| [API-DIS-003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-003) | GET `/v1/search` | 대조 |
| [API-DIS-004](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-004) | GET `/v1/topics` | 대조 |
| [API-DIS-005](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-005) | GET `/v1/topics/{topicId}` | 대조 |
| [API-DIS-006](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-006) | GET `/v1/topics/{topicId}/stories` | 대조 |
| [API-DIS-007](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-007) | GET `/v1/curations/{curationId}` | 대조 |
| [API-DIS-008](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-008) | GET `/v1/recommendations` | 대조 |
| [API-DIS-009](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-009) | GET `/v1/identities/{kind}/{identityId}` | 대조 |
| [API-DIS-010](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-010) | GET `/v1/identities/{kind}/{identityId}/stories` | 대조 |
| [API-DIS-011](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-011) | GET `/v1/identities/{kind}/{identityId}/lists` | 대조 |
| [API-DIS-012](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-012) | GET `/v1/identities/{kind}/{identityId}/relationships` | 대조 |
| [API-DIS-013](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-013) | GET `/v1/stories/{storyId}/related-stories` | 대조 |
| [API-LIB-001](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-001) | GET `/v1/me/lists` | 대조 |
| [API-LIB-002](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-002) | GET `/v1/lists/{listId}` | 대조 |
| [API-LIB-003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-003) | GET `/v1/lists/{listId}/items` | 대조 |
| [API-LIB-004](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-004) | POST `/v1/me/lists` | 대조 |
| [API-LIB-005](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-005) | PATCH `/v1/lists/{listId}` | 대조 |
| [API-LIB-006](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-006) | DELETE `/v1/lists/{listId}` | 대조 |
| [API-LIB-007](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-007) | PUT `/v1/lists/{listId}/visibility` | 대조 |
| [API-LIB-008](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-008) | PUT `/v1/lists/{listId}/items/{storyId}` | 대조 |
| [API-LIB-009](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-009) | DELETE `/v1/lists/{listId}/items/{storyId}` | 대조 |
| [API-LIB-010](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-010) | POST `/v1/lists/{listId}/item-restorations` | 대조 |
| [API-LIB-011](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-011) | PUT `/v1/lists/{listId}/items/{storyId}/note` | 대조 |
| [API-LIB-012](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-012) | PUT `/v1/lists/{listId}/item-order` | 대조 |
| [API-LIB-013](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-013) | GET `/v1/me/saved-lists` | 대조 |
| [API-LIB-014](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-014) | POST `/v1/me/story-memberships/query` | 대조 |
| [API-LIB-015](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-015) | PUT `/v1/me/saved-lists/{listId}` | 대조 |
| [API-LIB-016](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-016) | GET `/v1/me/highlights` | 대조 |
| [API-LIB-017](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-017) | POST `/v1/me/highlights` | 대조 |
| [API-LIB-018](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-018) | DELETE `/v1/me/highlights/{highlightId}` | 대조 |
| [API-LIB-019](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-019) | GET `/v1/me/reading-history` | 대조 |
| [API-LIB-020](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-020) | POST `/v1/me/reading-visits` | 대조 |
| [API-LIB-021](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-021) | DELETE `/v1/me/reading-history/{storyId}` | 대조 |
| [API-LIB-022](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-022) | POST `/v1/me/reading-history/clear` | 대조 |
| [API-LIB-023](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-023) | PUT `/v1/me/library-scopes/{scopeId}` | 대조 |
| [API-MED-001](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-001) | GET `/v1/audio/voices` | 대조; MM-P01 |
| [API-MED-002](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-002) | POST `/v1/me/audio-preparations` | 대조; MM-P01 |
| [API-MED-003](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-003) | GET `/v1/me/audio-preparations/{preparationId}` | 대조; MM-P01 |
| [API-MED-004](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-004) | GET `/v1/me/lists/{listId}/download-manifest` | 대조; CA-P03 |
| [API-MED-005](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-005) | GET `/v1/me/lists/{listId}/download-stories/{storyId}` | 대조; CA-P03 |
| [API-MEM-001](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-001) | GET `/v1/membership/offers` | 대조; MM-U01 |
| [API-MEM-002](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-002) | GET `/v1/me/membership` | 대조; MM-U01 |
| [API-MEM-003](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-003) | POST `/v1/me/purchase-operations` | 대조; MM-U01 |
| [API-MEM-004](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-004) | POST `/v1/me/purchase-operations/{purchaseOperationId}/verification` | 대조; MM-U01 |
| [API-MEM-005](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-005) | GET `/v1/me/purchase-operations/{purchaseOperationId}` | 대조; MM-U01 |
| [API-MEM-006](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-006) | POST `/v1/me/membership-reconciliations` | 대조; MM-U01 |
| [API-MEM-007](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-007) | GET `/v1/me/membership-reconciliations/{reconciliationId}` | 대조; MM-U01 |
| [API-MEM-008](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-008) | POST `/v1/provider-events/apple/subscriptions` | 대조; MM-U01 |
| [API-MEM-009](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-009) | POST `/v1/provider-events/google/subscriptions` | 대조; MM-U01 |
| [API-NOT-001](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-001) | GET `/v1/me/notifications` | 대조; NS-U01, NS-U03 |
| [API-NOT-002](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-002) | GET `/v1/me/notifications/{notificationId}/destination` | 대조; NS-U01, NS-U03 |
| [API-NOT-003](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-003) | PUT `/v1/me/notifications/{notificationId}/read` | 대조; NS-U01, NS-U03 |
| [API-NOT-004](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-004) | GET `/v1/me/notification-preferences` | 대조; NS-U01, NS-U03 |
| [API-NOT-005](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-005) | PUT `/v1/me/notification-preferences/{field}` | 대조; NS-U01, NS-U03 |
| [API-NOT-006](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-006) | PUT `/v1/me/device-registrations/{installationId}` | 대조; NS-U03 |
| [API-NOT-007](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-007) | DELETE `/v1/me/device-registrations/{installationId}` | 대조; NS-U03 |
| [API-NOT-008](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-008) | GET `/v1/me/digest-issues` | 대조; NS-U01, NS-U03 |
| [API-NOT-009](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-009) | GET `/v1/me/digest-issues/{issueId}` | 대조; NS-U01, NS-U03 |
| [API-NOT-010](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-010) | GET `/v1/me/device-registrations/{installationId}` | 대조; NS-U03 |
| [API-SHR-001](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-shr-001) | POST `/v1/share-addresses/query` | 대조 |
| [API-SHR-002](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-shr-002) | POST `/v1/stories/{storyId}/friend-links` | 대조 |
| [API-SHR-003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-shr-003) | POST `/v1/share-links/resolve` | 대조 |
| [API-STA-001](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#api-sta-001) | GET `/v1/me/story-stats/monthly` | 대조; NS-U02, NS-U03 |
| [API-STA-002](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#api-sta-002) | GET `/v1/me/story-stats/lifetime` | 대조; NS-U02, NS-U03 |
| [API-STA-003](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#measurement) | POST `/v1/measurement-events` | 대조; NS-U02, NS-U03 |

조회 QRY-01~07은 파생 조회 책임, N01~06은 Auth/OS/기기/Web·미지원 경계, INT-01~05는 producer/worker 책임으로 대조했다. 위 API115개는 실제 HTTP 미실행이며 반복 조회·고정 snapshot·현재 접근·멱등 결과 재확인 등을7단계에서 실행해야 한다.

<a id="stage6-recheck-20261206"></a>

## 12. 추가 재검토 — 2026-12-06

### 기준·보존·실제 범위

HEAD는3699379와 같고 시작 시 이전 서비스6의 수정15개·신규4개가 미커밋 상태였다. 현재 tracked/untracked1,391파일의 SHA-256과 기존 diff를 저장소 밖에 별도로 보관했다. 편집 직전 대상 파일을 다시 대조했으며 이전 변경을 되돌리거나 커밋하지 않았다. 이번 변경은 본 기록, 기존 추적/서비스6 검사기와 그 실행 결과에 한정한다. DDL·OpenAPI·추적 계약 JSON·FE/Web/medium·과거 PostgreSQL/FE 결과는 이번에 변경하지 않는다.

이전 결과 시각은 `2026-12-06T06:41:34.404106+00:00`, 당시 `stage6-review-result.json`의 SHA-256은 `4fa4b5354657dd3d14d2acf01c6f9e3d86442228fb6424d95a3506dd21cf8001`이었다. 당시926검사/부정 대조6건과 첫 FE 실행 이력은6절에 보존한다. 연결된 결과 JSON은 이번 실행으로 갱신하며 이전 성공을 이번 성공으로 재사용하지 않는다.

1절의 프로젝트/COMMON/BACKEND/DB/FRONT 규칙과 최신 사용자 결정을 유지했다. 전체80요구·73테이블·115API의 기존 행·추적·원본 연결을 재사용하고, 각 목록의 누락/중복 및 양방향 관계를 다시 대조했다. 원본 코드/관찰과의 의미 대조에는14기능 그룹의 기존 직접 근거를 사용했다. 특히 발행 후 늦은 저장, 비공개 목록의 타인 저장 해제, 댓글 조상/직접 부모, 전체 사진 사본, 결제 결과와 현재 혜택,17개 선호, 통계 입력/완료/페이지 경계를 다시 읽었다. 이번에63흐름의 모든 원본 이미지를 새로 시각 검토하거나 모든 사용자 흐름을 실행한 것은 아니다.

직접 재확인한 주요 근거는 [발행 시험](../FE/src/features/editor/publishing.test.ts), [타인 목록 시험](../FE/src/features/public-lists/createPublicListStore.test.ts), [응답 표시](../FE/src/features/responses/responseVisibility.ts)·[조상 차단/관리 시험](../FE/src/features/responses/ResponseModeration.test.ts), [완전한 다운로드 시험](../FE/src/features/downloads/publishedDownload.test.ts), [구매 세션](../FE/src/features/membership/createMembershipSession.test.ts), [알림 타입/기본값](../FE/src/features/notifications/types.ts)·[Digest 시험](../FE/src/features/digest/createDigestStore.test.ts), [통계 검증](../FE/src/features/story-stats/statsValidation.ts)과 [보관 F63 관찰](<../medium/flows/Profile/Story stats/ANALYSIS.md>)이다. fixture의 저장/취소 결과를 실제 외부 거래·발송 취소로 확대하지 않는다.

### 이전 수정3건의 재판정

| 항목 | 추가 확인 결과 | 판정 |
| --- | --- | --- |
| S6-R01 | 기준 커밋과 현재115연산을 비교했다. 삭제187항목/96연산은 문서명·예시 서명179개, 필드 전용7개, 정상 음원 결과 코드1개다. 계정의 INVALID_FORMAT/REQUIRED/MIN_ITEMS/INVALID_ENUM/INVALID_STEP/INVALID_TYPE, 본문의 LINE_COUNT, 구매의 INVALID_PROOF, 통계의 INVALID_MONTH 위치를 원문과 대조했다. AST-002 INVALID_SELECTION의 정상 최상위 오류는 유지된다. MED-003 unavailable은200 자원 상태다. 설명 확장 외 method/path·인증·DTO·응답 스키마는 기준 커밋과 동일하다 | 유지. 유효한 최상위 오류를 잘못 제거한 사례 없음. 코드 목록은 비포괄 설명이며 공통 오류 전체 enum이 아님 |
| S6-R02 | 실행기 sql/reject의 대상 수집, 실제 결과의 dataScenarioTables, validate_database.sql과73개 추적 행을 대조했다.26개 집합이 일치한다. topic은 정상/중복 순번, related_topic은 없는 대상 FK 거절, story_day_aggregate는 완료 수치 반쪽NULL 거절이다 | 유지.26개 모두의 정상 업무·집계 흐름 통과가 아니며 남은47개는 카탈로그 대조와 구별 |
| S6-R03 | API_MEDIA의 수정 문단을 CONDITIONAL_CONTRACTS의 분할 전체 계획·receipt·세대 보호, AUD03과030 DDL에 대조했다.15개 실제 binding·계정 한도 자료와 긴 본문 실제 음원 검증은 여전히 필요하다 | 유지. 작성된 기술 설계를 다시 미작성으로 돌리지 않고 MM-P01도 해소하지 않음 |

### 새 발견·수정 — S6-R04

**검증 도구의 역방향 연결 검사 누락.** `validate_traceability.py`는 API가 선언한 table→table의 API 목록을 검사했지만, table의 API 목록에만 남은 연결은 검사하지 않았다. 원본 파일을 변경하지 않고 메모리에서 DB-ACC-01의 apis에 API-AST-001을 추가했을 때 기존 검사기가 종료0/통과를 반환했다. API-AST-001은 저장 테이블이 없는 외부 검색 경계이므로 이 추가 연결은 잘못됐다.

테이블→API 방향에서 API 존재와 반대쪽 tables 포함을 확인하도록 보완했다. 현재 실제 추적표에는 이러한 불일치가0건이어서 계약·테이블/API 수나126/135 판정을 변경하지 않는다. 이전 서비스6 검사의 기준 커밋 대비 물리 추적 보존 비교도 같은 변형을 거절하므로, 이 누락을 이전 전체 검토가 잘못된 추적표를 통과시켰다는 의미로 확대하지 않는다. 독립 실행되는 추적 검사기의 책임을 보완한 것이다.

별도 회귀는 기존 `validate_stage6_review.py`에서 **실제 추적 검사기**를 호출한다. 정상 추적의 통과를 먼저 확인한 뒤 한쪽에만 있는 API-AST-001과 존재하지 않는 API-REVIEW-NOT-FOUND의 두 반례가 각각 AssertionError로 거절됨을 확인한다. 추적 입력은 메모리에서만 대체하고 시험 결과 쓰기도 차단하여 정상 파일에 반례가 남지 않는다. 실제 검사기를 호출하는 대안을 선택해 검사 조건을 시험 안에 복사하지 않았다. 검사 결과에 이번 두 검사기의 SHA-256도 기록한다. 서버/FE 동작·DDL·OpenAPI를 완화한 변경은 없다.

### 영역 간 계약·조건부·구현 인계 재확인

- Auth 신원/앱 사용자, application의 권한·TX와 관리 Auth/Storage를 구별한다. API 인증만으로 소유권을 대신하지 않으며 SQL 시험을 Spring 프록시 시험으로 승격하지 않는다.
- 발행의 본문/파일 참조/초안 종결/receipt는 같은 확정 경계다. 기존 명령의 결과 유실과 새 명령을 구별하고 늦은 저장·계정 전환 결과가 현재 상태를 복구시키지 않는다. 외부 업로드/과금/발송은 JDBC rollback으로 취소되지 않는다.
- 목록별 Save to 부분 확정, Remove/Undo와 목록 전체 삭제, private 전환의 타인 저장 해제, 재공개 자동 복원 금지가 일치한다. 댓글 삭제 자리·자식 관계 보존과 숨김 조상의 표시 제한, 직접 부모/일반 조상에 대한 작성 검사는 서로 다르다.
- 수신 선호/OS 권한/설치 연결/읽음/발송을 분리하고 A→B→A의 기기 세대·현재 접근을 검사한다. Digest 최근10호는 조회 경계이며 원본 삭제 기간이 아니다.
- 공개 View5초·Read30초/사용자·일 의미와 reader 식별·시간 누적·지표 대상·일 경계·수집 완료를 분리한다. UTC·Updated daily, 두 수치의 동시NULL/완료0, Lifetime 전체 대상 manifest와 고정 페이지/전체 최초 발행일을 유지한다. 늦은 입력·미판정/단절·삭제/정리 뒤의 재집계를 완료로 합성하지 않는다.

[6사안 원문](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)과5·8절의 활성 조건을 다시 대조했다. **해소0·유지6사안/9행**, CA-F17/MM-F15는 같은 CA-P03이다. CA-P03은 외부 사진 영속 사본, MM-P01은 실제 합성, MM-U01은 실제 구매/플랜 변경, NS-U01은 알림 생산/자동 편성·발송, NS-U02는 신규 실측/인정·완료 통계, NS-U03은 운영 수명 확정/자동 원본 purge의 해당 분기를 막는다. 새 조건부를 만들거나 기존 조건을 다른 단계로 이름만 옮겨 닫지 않는다.

기본 계정/프로필/설정·카탈로그·초안/발행·목록/소통/탐색/공유의 확정 계약과 기존 검증 자료의 조회는 독립 구현할 수 있다. 기존 혜택·알림 읽음/선호·Digest·통계 snapshot을 조건부 메타데이터만 보고 모두 차단하지 않는다. 준비 자료가 필요한 실제 기능을 미설정 응답이나 fixture 성공만으로 완료하지 않는다.

### 검사 결과·근거의 한계

이번 재현 명령은 기존과 동일한 `python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_stage6_review.py`다. [최신 실행 결과](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage6-review-result.json)의 시각·exitCode·입력/기록/검사기 해시를 사용한다. DDL·OAS·추적·서비스5·6사안 검사와 서비스6 부정 대조를 실행하며, 이전 집계926/6과 새 역방향 시험을 포함한 최신 집계를 구별한다. 별도 후속 패스에서는 수정이 실제 추적 계약을 변경하지 않았는지, 정상 대조와 두 반례의 실패 원인이 의도한 연결인지, 인접 요구/테이블/API 및 조건부 집계가 유지되는지 확인한다.

FE는 이번에 재실행하지 않았다. 기존 요약의23개 시험 파일 해시가 현재 파일과 일치하며 저장소 밖 최초/재실행 원본 JSON과 집계를 직접 대조했다. 최초46 suites/298 tests 중2건 timeout·296통과, 변경 없는 프로필 파일 재실행2 suites/12 tests 통과 기록이 일치한다. 원인 미확인과 최초 묶음의 실패는 그대로 남긴다. **서비스7에서 프로필/Auth 어댑터를 연결할 때 해당 timeout의 묶음/개별 실행 차이를 재현·진단하고 완료 근거를 확보한다.** 현재 문서 재검토를 이유로 FE 코드/timeout을 수정하거나 전체298건 재실행 통과라고 보고하지 않는다.

일반 PostgreSQL은 이번에 재실행하지 않았다. postgres/psql/initdb/pg_ctl/Supabase CLI가 PATH에 없으며 설치·Docker 시작·실제 DB 접속을 하지 않았다. DDL4개·DB 실행기·검증 SQL은 당시 실행 입력 해시와 동일하다. 이전 PostgreSQL17.12의1,764검사·독립 연결5경합·제한된26테이블 결과만 기존 근거로 유지한다. 실제 Supabase·Spring·기기·공급자 검증과 전체 계약 확정은 미완료다.

공식 자료는2026-12-06 [OpenAPI3.0.4 확장](https://spec.openapis.org/oas/v3.0.4.html#specification-extensions)과 [Medium Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats)를 다시 열어 확인했다. 확장 문법 허용이 업무 오류 의미 검증을 대신하지 않으며, 현재 Stats의 공개 임계값/중복 의미만 채택한다. 현재 시간별 갱신/추가 지표로 보관 화면을 변경하지 않는다. 나머지 공식/공급자 자료의 기존 확인일과 한계는7절 및6사안 원문에 유지한다.

**최종 판정:** 서비스6의 문서 검토는 조건부 인계를 남기고 종료할 수 있다. 서비스5 전체 완료·전체 기능 구현 가능·실제 Supabase 호환성 완료로 바꾸지 않는다. 다음 순서는8절의 backend 기반/격리 Supabase 호환성 준비→확정 기능 구현→근거가 확보된 조건부 기능 활성화다. 사용자는 격리 Supabase 검증 전에 환경·버전·역할/접속·Data API/Auth/Storage 설정 현황을, 구매/합성/오프라인/발송 연결 전에 해당 앱·계정의 상품/음성/이용 조건/채널 자료를 준비하면 된다. NS-U01/02/03의 미관찰 의미는 계정 확보만으로 해결되지 않으므로 적용 근거와 완료 조건을 함께 확인한다. 비밀키 제출이나 이미 정한 기능의 재선택은 요청하지 않는다.

<a id="stage6-followup-20261206"></a>

## 13. 후속 재검토 — 2026-12-06

### 기준·범위와 이전 판정

HEAD3699379, 기존 미커밋19파일과12절의 변경을 보존하고 시작1,391파일의 해시·diff·직전 검토 기록/검사 결과를 저장소 밖에 별도 보관했다. 편집 직전에 대상 파일을 확인했다. 이번 패스는 이전 검사 성공을 전제하지 않고 **HTTP 응답 상태의 원문→OpenAPI 대조**, 앱/공급자 인증 경계, 정상 자원 상태와 오류, 이전 검사기 수정/반례, 조건부 활성 경계에 초점을 맞췄다.

전체80요구·73테이블/831컬럼·115API의 추적을 유지하며, HTTP115개의 개별 원문에서 상태 후보를 추출한 뒤 문맥을 읽어 비교하고, 공통 응답 헤더를 오류 응답까지 대조했다. 추가로 개별 절의 명시적 `HTTP 상태 + 오류 코드`107곳을 검사기에 연결했다. 정규식으로 잡히지 않는 공통 표·슬래시 병기·암묵적 권한/실패 계약은 수동 대조가 필요하다. 링크나 이107곳의 존재만으로 모든 업무 의미를 자동 검증했다고 주장하지 않는다. FE/medium과 최신 범위·아키텍처·규칙은1·12절 그대로다.

### S6-R05 — 알려진 HTTP 오류 상태의 통합 누락

| 직접 근거 | 수정 전 | 보완·영향 |
| --- | --- | --- |
| [음원 준비 MED-002](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-002)의 입력 크기/언어 미지원 | 본문 및 x-error-codes에는422 AUDIO_INPUT_UNSUPPORTED가 있지만 OpenAPI responses에422가 없었다 | 422→공통 Error와 retry=none을 연결하고 [미디어 공통 오류 표](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md#errors)에도 기존 개별 오류를 표시했다. 본문 잘라내기·자동 재합성·새 지원 범위를 도입하지 않음 |
| [사진 검색 AST-001](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-001) 및 같은 파일 E-PROVIDER 공통 표의502 PROVIDER_RESPONSE_INVALID | 연산 설명에502/503/429가 있으나 responses에502가 없었다 | 502→공통 Error, retry=later와 코드 설명을 연결했다. 공급자 형식 불량을 빈 검색 성공으로 바꾸지 않고, 외부 상태를 무조건 그대로 중계하는 계약도 추가하지 않음 |

문법상 유효한 OpenAPI라도 알려진 오류 응답이 빠질 수 있다. [OpenAPI3.0.4 Responses Object](https://spec.openapis.org/oas/v3.0.4.html#responses-object)를2026-12-06 직접 확인했다. 이 자료는 HTTP 응답 기술의 근거이며 Medium 동작·공급자 실제 호출의 증거가 아니다.

이전 S6-R01의 오류 **코드 위치** 수정과 이번 HTTP **상태 응답 매핑** 누락은 다른 검사 대상이다. 앞선 ‘추가 불일치 없음’을 이번 두 연산의 통합 응답 판정에 그대로 승계하지 않고 다시 열어 보완했다. 원문 기능 계약은 이미 존재했으므로 요구/API ID·상세126/135·조건부9행의 판정을 바꾸지 않는다. S6-R01~04는 유지한다.

대안인 원문의 오류를 삭제하거나 임의400/503으로 통일하는 방식은 기존 기술 계약을 바꾸므로 채택하지 않았다. 알려진2개 응답을 추가하는 최소 수정으로 처리했다. 입력·성공 DTO·method/path·operationId·인증·DDL은 유지한다. OpenAPI 기준선 비교는 이 두 응답과 아래 S6-R06 헤더만 명시적으로 추가한 기대값과 비교하며, 모든 responses/headers를 검사에서 제외하지 않는다. 변경된 공통 문서의 source/reviewEvidence 해시와 통합 추적 메타데이터, 검증 안내·통합 체크리스트도 함께 갱신했다.

### S6-R06 — 앱 오류 응답의 공통 헤더 누락

마지막 공통 전송 계약 대조에서 [ACCOUNT §2/2.2](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#contract-common)의 오류 JSON과 같은 `X-Request-Id`, `Cache-Control: private, no-store`, 일시 장애의 정수 초 `Retry-After`가 통합본에는 성공 응답/429에만 일부 기술된 것을 확인했다. [콘텐츠 §2](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol), [목록/공개 조회 §2](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#protocol), [미디어 공통](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md#types), [알림 공통](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md)의 동일 전송·캐시·오류 경계와 대조했다. 성공 DTO의 헤더 정의만으로 오류 응답의 헤더가 OpenAPI에 자동 상속되지는 않는다.

앱113개 API의 오류1,132개 응답에 요청 식별자/캐시 제한을 연결하고, 그중502/503의 일시 대기를 선택 헤더로 연결했다. 세 Header Object를 재사용해2,378곳의 추가 참조가 서로 다른 정의로 흩어지지 않게 했다. 미설정/영구 오류까지 복구 시각을 만들거나 모든503에 대기를 강제하지 않는다. 오류 requestId와 헤더의 값 일치·캐시 지시 준수는 Spring/HTTP 실행에서 별도 확인한다. 공급자 수신 MEM-008/009의 인증·응답·재전달 규약과 기존429의 정의는 변경하지 않았다.

전체 오류를 성공 응답 헤더로 간주하거나 설명 링크만으로 누락을 덮는 대안 대신 실제 응답 `headers`에 연결했다. [OpenAPI3.0.4 Header Object](https://spec.openapis.org/oas/v3.0.4.html#header-object)를2026-12-06 확인하여 응답 헤더/공통 참조·필수와 선택을 구별했다. 사용자 동작이나 새로운 재시도 횟수/보존 정책은 추가하지 않는다. 실제 기기·서버·프록시가 이 헤더를 보내거나 준수하는지는 미검증이다.

### 수정 후 별도 패스·검증

1. 수정 전 통합본에 새 원문 상태 검사를 실행해 MED-002의422 누락이 실제로 실패함을 확인했다. 수정 후 같은 검사가 통과했다.
2. 회귀 반례로 AST-001의502 삭제, MED-002의422 삭제,422의 Error 참조를 정상 AudioPreparation으로 바꾼 경우를 각각 검사한다. 기존8개 반례와 함께 실행한다. S6-R06은 수정 전 헤더 검사의 실패/수정 후 통과를 확인하고, 요청 식별자·캐시·503 대기 헤더 삭제 및 영구 오류에도 대기 시각을 강제하는4개 반례를 추가한다. 총15개 반례이며 원문 계약/기대 결과를 완화하지 않는다.
3. 별도 후속 대조에서115개 연산의 명시 상태 후보를 다시 읽고 누락0건을 확인했다. 앱 인증 필수87개·선택26개·공급자 수신2개이며, 앱 Bearer/Google OIDC/Apple signedPayload의 검증 책임을 서로 바꾸지 않았다. guest 허용은 잘못된 bearer를 guest로 강등해도 된다는 뜻이 아니다.
4. 정상 음원 준비/결과의200·202와422 입력 거절, MED-003의200 unavailable/errorCode, 공급자 검색의200 빈 목록과502 형식 오류를 다시 구분했다. 공급자 worker의 unknown·외부 응답 유실을 동기 요청의 실패/rollback으로 바꾸지 않는다. 본문 GET/Refresh·알림 읽음은 측정 인정이 아니며, 통계 null/0·Lifetime 전체 manifest·늦은 입력/cut·재집계·삭제/보존 경계도 유지한다.
5. 성공/오류 헤더의 적용 범위와3개 공유 정의를 다시 대조했다. 오류 헤더 보완 뒤에도 입력/본문/성공 응답/공급자2개 API가 그대로인지 기준선과 비교한다.
6. 이전 S6-R04의 정상 추적/한쪽 연결/없는 API 반례를 유지하고 실제 추적표의 역방향 불일치0건을 확인했다. 요구·테이블·API의 기존 ID/조건부 연결은 바뀌지 않았다. 확인한 문서/통합/검증 범위에서 위 보완 외 추가 수정할 모순은 발견하지 못했다.

최신 실행 시각·검사 집계·반례·종료 코드·파일 해시는 [서비스6 결과 JSON](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage6-review-result.json)에 기록한다. 재현 명령은 기존 `python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/validate_stage6_review.py`이며 DDL·OpenAPI·추적·서비스5·조건부 회귀를 포함한다. 직전929검사/반례8건 결과는12절의 이력이고 이번 응답 보완 이후 성공으로 재사용하지 않는다. 헤더 보완 직전1,323검사/11반례의 성공도 최종 성공으로 재사용하지 않고 전체 정적 회귀를 다시 실행한다.

### 남는 범위·종료 판정

이번에는 DDL·DB 실행기·SQL을 변경하지 않았고 PostgreSQL을 다시 실행하지 않았다. 기존17.12 실행 입력/결과와의 동일성만 검사한다. FE/Web/medium·제품 backend·환경·실제 Supabase/공급자 설정도 변경하지 않았으며 외부 발송/구매/배포·커밋·push는 없다. FE 최초2건 timeout과 변경 없는 프로필12건 재실행의 한계/후속 진단은 그대로 유지한다.

**조건부9행/6사안 유지.** CA-P03 공유2행을 중복 사안으로 세지 않는다. 두 HTTP 오류를 문서화했다고 실제 Unsplash·음성 공급자 검증이나 미공개 정책 확인을 완료한 것이 아니다. 서비스6 문서 검토는 보완 후 조건부 인계로 종료할 수 있으며, 서비스7은 확정 계약의 기반/기능 구현부터 진행할 수 있다. 해당 기능 활성화에 필요한 실제 Supabase·상품·음성·외부 사진 조건·발송·측정·보존 근거는5·8·12절의 선행 조건을 따른다. 문서 검토의 종료를 전체 기능 무결함이나 실제 연동 완료로 표현하지 않는다.


<a id="service7-foundation-handoff-20261206"></a>

## 서비스7 첫 묶음 착수 연결 — 2026-12-06

인계 커밋 `b307c4a`에서 [백엔드 공통 기반](BACKEND_FOUNDATION_RESULT.md)을 구현했다. 이 링크 이후의 코드/HTTP 시험은 서비스7 근거이며 위 서비스6 문서 검토와 과거 DB 결과를 대체하지 않는다. 공통 UUID 입력의 대소문자 정규화 누락만 OpenAPI에 보완했고, 기존 S6 오류/헤더 검사와 전체 wire 비교의 나머지 범위는 보존했다. 실제 업무 API·FE 연결은0, 이번 DB/Supabase 실행은 환경 승인 대기로0이다. 서비스5 전체 완료·조건부9행/6사안 해소로 올리지 않는다.


서비스7 C/D 최신 인계 — 2026-12-06: [a7fb1f0 이후 실제 DB 실행](BACKEND_FOUNDATION_RESULT.md#service7-database-execution-20261206)에서 일반PG·실제Spring·전용 로컬Supabase 범위를 별도로 확인했고 전체check가 통과했다. 위 서비스6 검토/과거SQL 실행의 판정을 바꾸거나 실제 프로젝트·업무 API·기기/공급자 전체 완료로 확대하지 않는다. 조건부9행/6사안은 유지한다.


## 서비스7 계정 구현 소비 인계 — 2026-12-07

[계정8개 API 구현 결과](BACKEND_ACCOUNT_RESULT.md#account-final-review)에서 S6-R01~06과 공통 기반을 실제 제품 HTTP로 소비했다. 정규화 후 길이2필드와 bootstrap→Reading list 직접 의존 누락을 근거에 따라 보완했다. 기존 서비스6 전수 검토를 새로 수행한 것은 아니며, 아래/이전 완료 집계의 실제 공급자·FE/기기 미검증 및 조건부9행/6사안은 유지한다. 신규 DB 구조나 migration 변경은 없다.


## 서비스7 토픽·추천·팔로우·온보딩 소비 인계 — 2026-12-07

[세 번째 묶음6개 API 결과](BACKEND_ONBOARDING_RESULT.md#onboarding-final-review)는 기존6단계 계약을 실제 제품 HTTP/일반PG에서 소비한 근거다. 이번121개 검사와 서비스6 당시 정적/DB 시험을 구분한다. DDL/OpenAPI·상세 판정은 변경하지 않았고 서비스5 조건부9행/6사안·실제 카탈로그 입력·Supabase/FE/기기 잔여는 유지한다. 다음 COM-003 및 관계 API는 별도 승인 범위다.

## 서비스7 목록 관리 소비 인계 — 2026-12-09

[여덟 번째 묶음 LIB-005/007/006 구현·S7-L05 검증](BACKEND_LIBRARY_RESULT.md#library-management-20261209)으로 기존 목록 관리 계약을 실제 Spring HTTP/일반PG에서 소비했다. 누적 제품34개·전체check273개는 이번 서비스7 근거이며 위 서비스6 문서 검토·과거 Supabase 실행을 대체하지 않는다. 통합 DDL/OpenAPI·V1~V4·S6-R01~06·조건부9행/6사안은 보존했다. 삭제 payload 정리는 NS-U03 전체 정책 완료가 아니며 실제 프로젝트/FE/기기와 메모/재정렬 등 미구현 API는 후속이다.


### 서비스7 아홉 번째 묶음 후속 — 2026-12-10

[S7-L07 LIB-011/012 메모·순서 구현과 검증](BACKEND_LIBRARY_RESULT.md#library-editing-20261210)을 연결했다. 전체check301개·제품36개는 이번 일반PG/Spring 실행이며 과거 Supabase 근거와 구분한다. LIB011Request의 NFC 이후 UTF-8 길이를 기존 정규화 확장으로 명확히 하고 정적/실제 HTTP 검사 및 전체 wire 보존 비교에 연결했다. 필드·DTO·DDL/V1~V4·S6-R01~06·조건부9행/6사안은 유지한다. 실패·수정·재실행·현재 자원/실제 FE 잔여는 결과 원본을 따른다.


서비스7 추가 재검토(2026-12-10): [S7-L08 메모/순서 회귀3개](BACKEND_LIBRARY_RESULT.md#library-editing-rereview-20261210), 전체check304개 성공·실패/오류/JUnit skip0. 이번 재검토에서 제품·DDL·OpenAPI·검사기는 불변이며 원본/receipt rollback과 과거 성공의 현재 결과를 추가 검증했다. S6-R01~06·조건부9행/6사안과 실제 프로젝트/FE 잔여를 유지한다.


서비스7 열 번째 묶음 인계 소비 — 2026-12-10: [S7-L09 LIB013/015 제품 구현·격리 검증](BACKEND_LIBRARY_RESULT.md#library-saved-20261210). 기존 DB-LIB-01/03·DB-SYS-01과 공개 epoch 계약을 실제 저장/해제·페이지·경합에 연결했다. 서비스6 원본 DDL/OpenAPI·과거 실행 근거·조건부9행/6사안은 변경하지 않으며 실제 연결 잔여는 해당 구현 기록을 따른다.

서비스7 열 번째 묶음 추가 재검토 — 2026-12-10: [S7-L10 저장 집계·replay·commit 실패·숨김 연결](BACKEND_LIBRARY_RESULT.md#library-saved-rereview-20261210). 제품/DDL/OpenAPI 불변이며 일반PG 시험4개를 보강했다. 이번 실행과 과거 Supabase 근거·실제 연결 잔여를 분리했고 서비스6 계약/조건부 판정은 유지한다.


서비스7 열한 번째 묶음 인계 소비 — 2026-12-10: [S7-L11 LIB016~018 개인 강조 구현·검증](BACKEND_LIBRARY_RESULT.md#highlights-20261210). DB-LIB-05/07·DB-SYS-01과 기존 SelectionDocument/현재 접근 계약을 실제 HTTP/일반PG에서 소비했다. Story 참조의 잠금 대기 후 revision 재조회 결함을 수정하고 기존 Add/Hide도 회귀했다. 원본 DDL/OpenAPI·V1~V4·S6-R01~06·조건부9행/6사안·실제 프로젝트/FE 잔여는 보존한다. 이번 실행과 과거 Supabase 근거는 결과 원본에서 구분한다.

서비스7 하이라이트 추가 재검토 — 2026-12-10: [S7-L12 실제 HTTP/PG 실패 복구·페이지 검증](BACKEND_LIBRARY_RESULT.md#highlights-rereview-20261210). 시험3개 보강·전체check369개 성공, 제품/DDL/OpenAPI 불변·bootJar UP-TO-DATE다. 기존 S6 조건부 인계와 실제 연결 잔여는 유지한다.

서비스7 열두 번째 묶음 인계 소비 — 2026-12-10: [S7-L13 LIB019~022 읽기 이력·방문·삭제 구현·검증](BACKEND_LIBRARY_RESULT.md#history-20261210). 기존 DB-LIB-06/07/08·DB-SYS-01과 방문 문맥·현재 접근 계약을 실제 Spring HTTP/일반PG에서 소비했다. 서비스6 DDL/OpenAPI·V1~V4·기존 실행 산출물은 불변이다. 조건부9행/6사안·실제 프로젝트/FE/기기·측정 활성 잔여와 과거 Supabase 근거를 이번 격리 실행에서 분리한다.

서비스7 읽기 이력 추가 재검토 — 2026-12-10: [S7-L14 실제 HTTP/PG 시험3개 보강](BACKEND_LIBRARY_RESULT.md#history-rereview-20261210). 전체check408개 성공, 제품·DDL·OpenAPI·검사기 불변이다. 기존 S6 조건부 판정과 실제 연결 잔여를 유지하며 방문/삭제를 읽기 측정·전체 보존 정책 완료로 확대하지 않는다.
