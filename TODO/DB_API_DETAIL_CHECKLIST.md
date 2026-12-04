# DB·API 영역별 상세 설계 작성·검토 체크리스트

**현재 후속 판정 — 2026-12-04, 입력 HEAD `571908f`:** CA-T01/T08의 현재 파일·명령 수명과 CA-P02의 제한된 복구 계약을 보완·재검토했다. CA-P03은 현재 공유 카드 범위를 해소했으며 Unsplash 영속 오프라인 허용만 공급자 확인 잔여다. 콘텐츠 작성17/17·계약 대조16/17, CA-F17은 미체크다. [후속 검토 기록](#content-followup)이 최신 판정이며 실제 환경 검증·제품/DB 변경·커밋은 미수행이다.

**최초 작성 당시 — 콘텐츠·카탈로그·사진/파일(2026-12-04, HEAD `5405fd5`):** 19개 테이블·17개 API를 작성하고 별도 대조 검토했다. 콘텐츠 기능은 작성17/17·계약 대조14/17,3행은 기술/공급자 조건부다. 아래 계정의12/12·11/12는 계정 영역의 판정이며 새 영역의 완료 수치가 아니다. 새 영역은 [진행 항목](#content-assets-progress)에 작성·검토를 구분해 기록한다.

기준일: 2026-12-04 · 최초 시작 HEAD: `5b1cb46` · 이번 대조 HEAD: `f5fafbf` · 상태: U01~03 분류 정정·영향 항목 재대조 완료. 작성12/12·기능 계약 대조11/12, SET-002의 P01 기술 상세 미완료. 이전 R1~R9는 당시 기록이다.

이번 범위는 계정·프로필·온보딩·표시/읽기 설정·인증 연결의 문서 설계다. 전체 상세 설계·DDL/OpenAPI 통합·제품 구현·실제 DB/공급자 검증은 완료하지 않았다. 작성과 기능 대조, 규칙 준수 검토는 각각 근거가 있을 때만 체크한다.

## 작업 중 진행

- [x] Git 시작 상태와 기존 문서 위치 확인: `main`, `5b1cb46`, 미커밋 변경 없음. 시작 파일 1,320개 SHA-256 기록.
- [x] 기준 문서·개발 규칙·FE·Medium 대조 및 범위/의존성 정리. 아래 상세 근거 표를 작성 중이며 미결정 분기는 별도 유지한다.
- [x] 공식 공급자 자료 확인과 실제 설정 미확인 경계 기록. Supabase 공식 Auth/OTP/identity/signOut 자료 확인; 실제 프로젝트는 미접속이다.
- [x] DB 컬럼·제약·인덱스와 API JSON·오류·상태 전이 작성. 외부 연결 handoff·일부 초기 계정 정책은 조건부 초안으로 명시.
- [x] 요구사항/기능/데이터/API 양방향 문서 검토 및 보완. 기능 계약3개 미확정은 아래 미체크 유지.
- [x] 규칙 준수 별도 검토 및 예외·후속 검증 기록. 25행 중23행 문서 반영 확인,2행 이번 범위 비대상.
- [x] 수정 후 재검토, 링크·ID·JSON·파일 보존 검사. 아래 최종 결과 참조.

## 검토 운영

설계 변경으로 이전 판단이 달라지면 해당 검토를 미완료로 다시 열고, 발견 원인·영향·조치·재검토 근거를 기록한다. 후속 환경 검증을 문서 체크로 대신하지 않는다. 기능별·규칙별 표와 실제 검토 기록은 작성 과정에서 이 문서에 추가한다.

작성 중 발견: OTP 5분·예시 계정 이름·가입 월은 fixture이며 운영 값으로 채택하지 않는다. Supabase local signOut의 로컬 선삭제는 현재 FE의 실패 시 세션 유지와 다르므로 adapter 순서를 별도로 설계한다. U01~03을 사용자 결정 대기로 분류한 것은 근거 확인 부족이었다. 현재 FE·공식 Medium·Supabase 자료를 대조해 정정하며 후속 기술/실제 환경 과제와 구분한다.

## 기능별 작성·대조

R7 재개 이력: AUTH-004/005/006·SOC-001·READ-002·SET-001과 API-WRITE/API-COMPAT/BE-TX/DB-SCHEMA/FRONT 상태 규칙을 미완료로 열었다. 첫 편집 기준·재시도 총예산·replay 검증 순서·연결 동시성을 보완하고 R8/R9에서 재대조해 체크를 복구했다. 당시 기능12행 판정은 작성12/검토9였다. 현재 판정은 아래 기능표와 R10 이후 결과를 따른다.

R5 추가 검토에서 AUTH-004·SOC-001·READ-002·SET-001과 API-SEC·API-WRITE·BE-TX-001/002/004 검토를 다시 열었다. 공급자 장애 시 작업 복구, 대기 중 쓰기의 버전 재사용,401 재시도의 계정 결속을 보완한 뒤 R6에서 재대조해 해당 체크를 복구했다. 당시 AUTH-001/002·SET-002는 미체크였다. R1~R9의 기록·수치는 과거 결과로 보존하며 최신 분류/판정은 R10 이후를 따른다.

원본: [상세 목차](../AGENT/DESIGN/DB_API_DETAIL.md), [계정 상세](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md), [근거 파일](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#evidence). 아래 `작성`은 미결정 영향까지 문서화한 상태다. `검토`는 현재 근거로 완결된 기능 계약의 대조이며, 일부 분기 미정은 체크하지 않는다. 실제 환경 실행은 모든 행에서 미수행이다. F번호는 기존 Medium 흐름 ID, 코드명은 연결된 근거 절의 파일이다.

| 요구사항·기능 | 테이블 / API | 상세 링크 | 작성 | 검토 | FE·Medium·기존 문서 근거 / 발견·조치·잔여 |
| --- | --- | --- | --- | --- | --- |
| REQ-AUTH-001 가입·로그인 | DB-ACC-01/02 / ACC-001/002, Auth N01 | [인증](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#auth) | [x] | [x] | R10/R11 대조: createAuthStore 빈 이름 거부·기존 error/Retry 유지; 기본 이름/새 화면 없음. U01 공식 로그인 연결 의미 확인. 최신 Medium 이름 화면 차이는 U02에 기록. P01 외부 연결은 SET-002 별도 |
| REQ-AUTH-002 이메일 코드 | DB-ACC-01/02 / ACC-002, Auth N01 | [초기화](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-002) | [x] | [x] | R10/R11 대조: createEmailAttempt/emailAuthSource·F52·공식 Medium 로그인·Supabase OTP 대조. Login 미가입 자동 생성 없음/Signup 분리, fixture allowlist 제외. 실제 템플릿/오류 매핑·기기 검증은 P02/E01 |
| REQ-AUTH-003 원래 맥락 복귀 | DB-ACC-01 / ACC-001 | [조회](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-001) | [x] | [x] | createAuthStore·AUTH-003. 취소 유지·로그인 후 자동 변경 재실행 없음·늦은 결과 격리 |
| REQ-AUTH-004 로그아웃·복원 | DB-ACC-01/02, NOT 인계 / ACC-001/002 | [인증/로그아웃](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#auth) | [x] | [x] | createAuthStore.test·F61·AUTH-004. local 선삭제 충돌 보완, 외부 revoke 불명 구별. R5/R6:401 재시도 session_id/revision 결속 대조. P03/E01 실제 SDK·기기 검증 별도 |
| REQ-AUTH-005 온보딩 진행 | DB-ACC-03, CAT/COM 참조 / ACC-005/006 | [전이](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-006) | [x] | [x] | onboarding source/session/test·F53/54·AUTH-005. same-step 시작·flags·관심사 부분성공·추천0·미구매완료, T-PORT 실제 관계 잠금 인계 |
| REQ-AUTH-006 알림 선택 | DB-ACC-03, NOT 참조 / ACC-005/006 | [전이](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-006) | [x] | [x] | OnboardingScreen/test·F53·AUTH-006. enabled/denied/skipped, OS 오류는 Retry/Skip, 선택≠기기등록≠발송 |
| REQ-SOC-001 프로필 편집·표시 | DB-ACC-02, AST/CAT 조회 / ACC-003/004 | [프로필 Save](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-004) | [x] | [x] | profileValidation/editor/store/photo·F55~57·SOC. 50/160·대명사·자식Done/Save·제출후Close·사진참조 atomic. R5/R6:유실 뒤 대기 편집과 다른 기기 변경을 구분. 공개 전체 DTO는 DIS/AST 후속 |
| REQ-READ-002 기본 설명 수준 | DB-ACC-05 / ACC-007/008 | [기본 수준](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-008) | [x] | [x] | DefaultLevelSheet/store·READ-002. 본문 임시값과4개기본값·Close후저장·가상0→1. R5/R6:기준값을 잃은 대기 Save의 자동 덮어쓰기 금지. Medium 미수록인 자체 요소 |
| REQ-SET-001 표시 설정 | DB-ACC-04 / ACC-009/010 | [전체 저장](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-010) | [x] | [x] | displayTypes/store.test·F24/F62·SET-001. 초기GET중patch·5필드snapshot·테마상속·하이라이트미삭제. R5/R6:원래 편집 기준으로 충돌 없는 필드만 병합, 충돌은 재확정 |
| REQ-SET-002 계정·Facebook | DB-ACC-06/07 / ACC-011~013; NOT/COM/MEM 인계 | [조건부 연결](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#connections) | [x] | [ ] | accountConnectionSource/test/SettingsExtras·F58·공식 Medium 소셜 연결 대조. U01 의미 확인; 미확인을 false로 바꾸지 않음. P01 handoff·마지막수단·복구 상세가 남아 미체크 유지 |
| REQ-SET-003 외부 안내 | 추가 테이블/API 없음 / N03 | [비서버](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#non-server) | [x] | [x] | SettingsExtras·F58·SET-003. 내부안내→명시적외부열기·허용목적지·오류·복귀, 운영URL은출시후속 |
| REQ-SET-004 More controls | 추가 테이블/API 없음 / N03, MEM-002 | [비서버](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#non-server) | [x] | [x] | SettingsExtras·F58·SET-004. OS앱/알림/아이콘진입·혜택조건, 계정삭제기능추가없음 |

**현재 문서 판정:** 작성12/12(조건부 포함)·기능 계약 대조11/12. AUTH-001/002는 R10의 근거 보충 후 현 FE 기준으로 재대조했고 SET-002는 P01 기술 상세 미완료다. U01~03을 사용자 답변 대기로 보지 않는다. 모든13개 API·7개 테이블에 상세 항목이 있어도 ACC-011~013의 외부 handoff는 최종 구현 계약이 아니다. 계정 전체 구현 준비 완료 또는 실제 연동 통과로 표시하지 않는다.

## 공통 품질 대조

NFR-001~009 각각 [품질 대응표](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#quality)의13개 API/7개 테이블 적용·후속 시나리오를 검토했다. 인증/소유권, 영속/임시, 멱등/충돌, 취소/재진입, 파일수명, 플랫폼, 추적/비밀, 성능/복구, 증거구분을 연결했다. **문서 적용 대조9/9, 실제 환경 검증0/9**이며 SET-002의 P01 기술 상세는 미완료로 유지한다.

## 규칙 준수 체크리스트

각 행의 `문서 반영 확인`은 구현의 준수 검사 통과와 다르다. 규칙 원문은 [COMMON](../AGENT/SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md), [API](../AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md), [QUALITY](../AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md), [BACKEND](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md), [TX](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md), [Kotlin](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/KOTLIN_SPRING.md), [DB](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md), [Supabase](../AGENT/SOFTWARE_AGENT/DB_AGENT/SUPABASE_SETUP.md)를 읽고 대조했다.

| 규칙 ID/절 | 적용 이유 | 반영 위치 | 준수 검토 결과·근거 | 예외·미해결/비대상 이유 |
| --- | --- | --- | --- | --- |
| ENG-RULE-001/002 | 지시 우선·규칙 예외·상태 | ACCOUNT §1/19/22 | [x] 현재 전체 재현이 초기 Google/MVP 예시보다 우선, 조건부·실제 미검증 표시 | 규칙 위반을 숨기는 예외 승인 없음 |
| ENG-DESIGN-001 | 선택 이유·대안·영향 | §19 D01~15 | [x] R11: U01~03 근거 보충/분류 정정·현 FE 유지와 최신 Medium 차이·identity linking 기술 대응의 이유/영향 대조. 기존 D01~15 유지 | P01 기술 상세·P02/E01 실행 검증 잔여 |
| API-SPEC-001 | 기능과 상세 계약 | §6~18 | [x] 기능/DB/API/FE·JSON·실패·수용 연결 | ACC-011~013 handoff는 조건부이며 미완료 명시 |
| API-SEC-001, BE-SEC-001 | 본인·JWT·안전 오류 | §2/4/6/17 | [x] R6 재대조: sub/owner·401 세션 결속·타인작업404·민감원문미노출 | E01 실제 토큰/키설정 미검증 |
| API-WRITE-001, BE-TX-003 | 유실·중복·동시수정 | §2.1/2.2/5/17 | [x] R9 재대조: 첫 편집 기준·receipt 우선 검증·CAS·재시도 총예산·외부결과조회 | 계정4종 receipt는 후속 T08 계약으로 해소. Facebook P01 수명은 별도 |
| API-LIST-001, BE-QUERY-001 | 단건조회·권한·인덱스 | §2/3/7~17 | [x] 검색/정렬/페이지 N/A 이유, PK/unique/worker partial 근거 | 공개 목록/검색 전체 계약은 다른 영역 |
| API-COMPAT-001 | 기존 FE mock→실제 DTO | §2.1/6/19 | [x] R9:첫 편집 version 전달·WriteResult ID/결과 불명·온보딩 완료 replay·과거 연결 결과 대조 | 아직 제품 코드 변경 안 함, 통합 OpenAPI 후속 |
| BE-ARCH-001/002 | 모듈·계층·교체 경계 | §5 | [x] account application TX·Auth/assets/community public port·repository 격리 | 실제 모듈/port 구현은 후속 |
| BE-TX-001/002/004 | 원자성·외부호출·복구 | §5/17/21 | [x] R9:DB와Auth/Storage 분리·claim/접수 후 중복 재확인·관찰 token·종결 불변·부분follow보존 | PG/공급자 실행은 E01/02 |
| BE-KT-001/003 | 빌드·Spring실행·설정 | §5/22 | [x] 설계 경계 반영, 실행 검증 비대상 | 문서 작업에 Gradle/DB설치 안 함; 실제 버전·connection budget은 초기화 단계 |
| BE-KT-002 | 타입·상태·NULL | §2/3/6 | [x] Kotlin Long/JS안전정수·enum·nullable·조건부결과 | 코드 컴파일은 비대상 |
| BE-DOC-001 | 클래스/함수 한글 주석 | §5/19 | N/A 코드/클래스/함수 미작성 | 구현 때 한글 한 문장·한 줄 규칙 적용 |
| BE-PIPE-001~004 | 수집/생성/발행 파이프라인 | §1/19 D01 | N/A RSS/AI를 이번 영역에 추가하지 않음 | 문서는 읽었으며 현재 범위 예시로 강제하지 않음 |
| DB-MODEL-001/DB-AUTH-001 | 소유권·Auth수명 | §3/4/5 | [x] 앱 UUID·Auth PK FK·사진참조·권한/집계 원본분리 | 삭제/보존 새 정책 미정, RESTRICT가무기한보존승인아님 |
| DB-SCHEMA-001 | 컬럼타입·키·제약·시각 | §2/3/6 | [x] R9:7테이블+receipt·observation_token UUID/비null·API 연결 version 분리·DB/DTO수치대조 | 실제CHECK/DDL실행 E02 |
| DB-DOC-001 | 테이블/컬럼 한글 한 줄 주석 | §3 | [x] 각 역할/의미를 COMMENT 원문으로 작성 | SQL COMMENT 적용 검사는 DDL후속 |
| DB-INDEX-001/DB-MIG-001 | 조회근거·재현 가능한 배포 | §3/22 | [x] PK/unique/partial조회근거, migration생성/적용하지않음 | 실행계획·통합migration·롤백검증후속 |
| SB-CONFIG-001/SB-DB-001 | 실제연결과문서분리 | §5/20/22 | [x] 미접속·최소권한·환경변경없음 | 프로젝트/SSL/접속예산/backup는 E01/02 |
| SB-AUTH-001/SB-FILE-001 | Auth와파일외부계약 | §4/5/20 | [x] R11: Auth 원본/앱 snapshot·Login/Signup 옵션·초기화 실패 경계·공식 출처/날짜 대조. 사진참조 경계 유지 | P01~03·T-PORT 실제실행미검증 |
| QLT-WORK-001/QLT-LOOP-001 | 범위/추적/재검토 | 본 체크리스트·실행계획 | [x] 시작상태·발견/수정·재개·10단계/과거9단계분리 | 마지막 파일검사 결과는 아래 추가 |
| QLT-TEST-001/002/GATE-001 | 의미 있는 검증·격리 | §21/22·검토기록 | [x] 문서JSON/링크/소유권대조와후속PG테스트분리 | 제품무변경으로FE/BE전체테스트미실행;과거통과재사용없음 |
| QLT-OPS-001/DONE-001 | 진단/완료증거 | §2.2/21/22 | [x] requestId·retry·비밀미노출·환경잔여보고 | 수치기술초기값을운영성능달성으로표현안함 |
| UXUI README/MEDIUM_REFERENCE 기준·화면조사 | 관찰/채택/미확인 분리 | §1/20 | [x] FE행동+보관ANALYSIS+관련PNG표본대조 | Gummble재조사·전수픽셀비교미실행 |
| FRONT ARCHITECTURE/STATE_AND_DATA | store·화면·source·수명 | §2.1/4/7~17 | [x] R11: 기존 오류/입력 보존·시도 격리·provider 재시도와 bootstrap 재시도 경계 대조. 편집 기준/세션revision·Close 뒤 저장·늦은결과격리 유지 | store/adapter실제변경후관련테스트필요 |
| FRONT CODE_CONVENTIONS/MOBILE_UI_AND_PLATFORM/TESTING_AND_DELIVERY/PERFORMANCE_AND_SECURITY | 필드명·폼·기기·증거 | §2/4/18/21 | [x] UTF-16/codepoint·허용callback·보안저장·플랫폼별후속 | 레이아웃/코드주석/빌드검사는제품무변경으로비대상 |

<a id="review-log"></a>

## 별도 검토·수정·재검토 기록

| 차수 | 실제 범위·근거 | 발견·보완 | 재검토 결과 |
| --- | --- | --- | --- |
| 작성 중 대조 | REQUIREMENTS 12기능+NFR9, FUNCTIONAL AUTH/SOC/READ/SET/COMMON, DATA_MODEL account, API-ACC-001~013, FOUNDATION 본문/구성/저장/추적, COMMON/BACKEND/DB 전체 규칙, 관련 FE본문/테스트·Medium분석 | mock OTP5분/이름/가입월을운영정책과분리;무행설정v0·Facebook미확인null·전체snapshot·사진참조/후속port 반영 | 문서 근거 확인. 제품/공급자 미정 U01~03/P01~03은 체크 미완료로 유지 |
| R1 독립 계약 검토 | 상세 초안 작성 후 DB↔DTO, receipt 순서, FE Save/Close/재진입, 온보딩전이표를 다시 읽음 | 같은명령 동시 도착 시 두 번째가 lock 대기 후 version409가 될 빈틈 발견. §2.1 잠금 후 receipt 재조회 추가 | 완료명령 replay를 CAS/terminal검사보다 먼저 처리하도록 재대조. 실제경쟁테스트는AC06/E02 |
| R1 공급자/범위 검토 | 공식 JS signOut·Auth REST·identity linking, F52/F53/F58, 기존REQ-AUTH-004 | local 선삭제와FE실패보존 충돌, OTP재사용불가, identity마지막수단제약·연결의미미정,새계정이름/로그인미가입분기 발견 | §4 REST확인→로컬정리 기술안·candidate격리·U01~03/P01~03 기록. 미확정을기능검토통과로표시안함 |
| R1 진행·원본 역대조 | 실행계획·COMMON흐름·후속백로그·foundation후보 | 7/9/10단계 혼재 및onboarding accountKind 중복보관가능성 | 현재10단계+과거9단계보존, AppUser원본/진행조회파생으로정리;확인한기존설계의미유지 |
| R2 타입·시간·복구 재검토 | 7개 컬럼표↔13개 요청/DTO↔공통 오류·transaction·worker 설명 | public_metadata DB형식CHECK 설명 부족, 검증시각이 최초행생성보다앞설수있음, pending의next_check_at 기본null이면회수누락, 잠금전transaction시작시각을updated_at으로사용하면역전가능, INITIAL_NAME_REQUIRED 공통오류행누락 | §2/3에 잠금후DB시각/단조값·JSON제약·verifiedAt조건·pending스케줄 명시, 오류표 보완. 해당 기능/규칙을 R4에서 재대조 완료 |
| R2 원본 이미지/공식자료 | F52-04/F53-07/F56-06/F58-02 PNG직접확인, SupabaseOTP/signOut 및 PostgreSQL문자열공식본문 재확인 | F53 업데이트환영문구를신규전용증거로혼동하지않도록구분,공식문서와실제DB버전분리 | §20 관찰화면ID/한계·PostgreSQL출처추가. FE/기능명세의채택결정 유지 |

## 변경에 따른 재개 기준

재현 범위/공식 근거 변경→REQ-AUTH-001/002·SET-002 및 ACC-002/011~013·DB-ACC-06/07의 영향 항목 재개. U02 이름 화면을 범위에 추가할 경우 현 FE·기능·상세를 함께 재검토한다. P01 handoff 변경→연결/보안/외부TX 재개. assets/community상세→SOC-001/AUTH-005·T-PORT 재개. T08확정→모든계정쓰기·API-WRITE/BE-TX-003 재개. SDK/provider변경→AUTH-004·SB-AUTH·기기검증 재개. 이전 체크는 변경 영향 검토가 끝날 때까지 해제한다.

R3 재개: onboardingSource 원문을 다시 대조해 notifications 전진에는 기존 선택이 있어도 이번 요청의 notificationChoice가 필수임을 확인했다. AUTH-005/006 검토를 다시 열었고 상세 입력표를 수정했다. 기존 step 비nullable DTO와 새 eligible/step=null, 사진 Asset 참조, selectedTopicIds 전달 차이도 adapter 소비자 표로 명시했다. 이때 AUTH-005/006 체크를 해제하고 집계를 잠정 무효화했다. 아래 R4에서 재검토 후 다시 체크하여 최종9/12로 복구했다.


### R4 최종 범위 검토

R3 수정 이후 onboardingSource의 실제 전이표·notifications 전진 입력, profileValidation의 NFC/공백/길이/제어문자, displayTypes의 기본값/enum/80~200 경계를 다시 대조했다. DB-ACC-01~07의 타입·NULL·기본값·FK/unique/check·조회 인덱스와 DTO/쓰기 입력을 역대조하고, 잠금 후 receipt 재조회·시각 하한·외부 호출 분리·사진/팔로우 원자성·미확정 작업 복구와 adapter 소비자 표를 확인했다. 이 **확인 범위에서는 추가 설계 보완사항이 발견되지 않았다**. U/P/T/E의 미해결을 해소했다는 뜻은 아니다.

- 작성12/12(조건부 포함), 완결된 기능 계약 대조9/12, 공통 품질의 문서 적용 대조9/9.
- 규칙25행 중23행 문서 반영 확인,2행 비대상(제품 코드 주석·RSS/AI 파이프라인). 실제 환경 검증은 미수행이다.
- 7개 DB ID·13개 API ID가 기존 후보와 일치하며 중복 없음. 38개 JSON 블록 파싱과 정상 응답의 버전/enum/operation결과 조건을 검사했다. 의도적으로 잘못된 요청6개는 각 설명한 형식/중복/최소개수/enum/간격/type 위반과 대조했다.
- 변경 문서의 로컬 링크·앵커 검사, Git diff whitespace 검사, 시작 SHA-256 대비 파일 보존 검사를 수행했다. 검사 스크립트와 결과는 저장소 밖 임시 폴더에 두었으며 실행 근거의 요약을 이 문서에 남긴다.
- 최종 기계 검사: 로컬 링크/앵커2,936건 오류0, JSON38블록 파싱 오류0, 의도적 실패 요청6개 조건 대조, DB7/API13 ID 검사 통과. 신규3문서 UTF-8/후행 공백 검사 및 기존 서비스9단계 표의 Git 원본 대비 내용 보존 검사도 통과했다. 기능 체크 행12개/검토 체크9개를 기계 집계했다.
- FE·medium·Web·환경변수·실제 Supabase 설정/DB는 변경하지 않았다. 시작1,320파일 중 삭제0, AGENT/TODO 밖 변경0, HEAD 유지·커밋 없음. DDL/OpenAPI 통합·FE/BE 실행 테스트·native/provider 연동은 이번 검사에 포함하지 않았다.

### R5 추가 검토·발견·조치 — 2026-12-04

이번 재검토 시작 상태는 이전 문서 작업의 미커밋16파일을 포함한다. HEAD `5b1cb46`과 시작1,323파일의 SHA-256을 별도로 기록하고 기존 변경을 보존했다. 위 R4의 ‘미커밋 없음·1,320파일’은 최초 작성 시작 시점이며 이번 검토 시작 상태가 아니다.

| 발견 | 실제 근거·영향 | 수정·재검토 기준 |
| --- | --- | --- |
| 401 재시도가 새 로그인 계정의 bearer를 사용할 여지 | 공통 재시도 문구는 동일 명령을 요구했지만 전송 전 인증 수명 결속이 빠졌다. FE auth revision·owner 격리는 응답 폐기만으로 요청 오발송을 막지 못한다. | ACCOUNT §2.1/2.2, adapter 표·D13·AC14. issuer/sub/userId/session_id/revision 캡처와 refresh 전후 검사; 같은 세션 토큰 갱신만 동일 명령 재전송. A→B·A 재로그인은 자동 재실행 금지 |
| 대기 중 전체 snapshot이 다른 기기의 변경을 덮을 여지 | profile/reading/display store의 최신 대기 저장과 제출값 동등성 검사를 서버 WriteResult에 그대로 적용할 수 없다. 첫 응답 유실 뒤 다른 기기의 v3을 읽고 오래된 payload에 v3만 붙이면 CAS도 통과한다. onboarding session의 step 동등성 검사도 정상 replay를 실패로 오인할 수 있다. | §2.1·adapter 표·D13·AC13. 편집 기준 snapshot/변경 필드를 보존하고 타기기 변경은 재확정 또는 충돌 없는 필드 병합. current/appliedVersion 구분, 온보딩의 최신 단계/완료 반영. same-step 명령은 미변경 Save 생략과 구분 |
| 공급자 장애가 진행 작업 ID 복구까지 막음 | ACC-011은 외부 확인 실패 시 전체 실패했으나 앱 재시작은 이 API의 activeOperationId에 의존했다. DB-ACC-07/ACC-013은 외부 확인 없이도 작업 조회가 가능하다. API 윤곽의 ‘false 성공 금지’는 유지해야 한다. | §6/17·D12·AC15. DB 작업 발견을 우선하고 verified/pending/unavailable을 명시.200을 연결 성공으로 오인하지 않으며 null/v0·activeOperationId·오류 code 조합을 정의.404 재접수도 원래 승인 payload가 있는 경우로 제한 |
| worker 잠금 순서·상태 종결·폴링 역행 조건 부족 | DB-ACC-07의 lease만으로 접수 transaction과 worker의 잠금 순서 또는 외부 중복 호출 방지가 보장되지 않는다. 요청이 겹치면 terminal 뒤 늦은 pending이 도착할 수 있다. BE-TX-002/003과 대조했다. | DB-ACC-07·§5/17·AC16. AppUser→ExternalConnection→ConnectionOperation으로 통일, claim 뒤 외부 호출, 유효 lease만 DB 반영. 상태 전이표·종결 불변·단일 폴링·늦은 응답 폐기. 외부 재실행·미복귀 회수는 P01 미완료 유지 |
| 가입 초기 이름의 필수 조건·검증 출처 혼동 | bootstrap은 가입 화면/공급자를 증명하는 입력이 없는데 initialName을 이메일 가입에 조건부 필수처럼 설명했다. 수정 가능한 Auth metadata를 공급자가 검증한 실명처럼 해석할 여지도 있었다. | §8. 이메일 가입 화면에서 필수, API에서는 선택으로 구분. 제공한 값은 검증하고 신규의 이름 후보 부재는 U02 그대로 보류. 기존 계정의 이름을 초기화 입력으로 덮지 않으며 표시 이름을 권한 증거로 사용하지 않음 |

공식 Supabase sessions/JWT claims와 PostgreSQL 명시적 잠금 문서를 확인하고 ACCOUNT §20에 출처·확인일을 추가했다. Medium Settings/Logging out 보관 분석은 Connect 메뉴·Cancel/Confirm만 관찰했고 연결·동의·해제 결과는 수록하지 않았음을 재확인했다. U01을 추정으로 닫지 않았다. 기존 F52~62 이미지 검토 기록은 과거 근거로 보존하며 이번 검토에서 새 이미지 전수 검사를 수행했다고 표시하지 않는다.

### R6 수정 후 재검토

R5 수정 후 공통 쓰기·오류, DB-ACC-01~07, bootstrap/온보딩, Connection DTO·ACC-011~013·adapter·AC13~16을 다시 대조했다. 실제 FE의 `createProfileStore`, `createReadingSettingsStore`, `createDisplaySettingsStore`, `createOnboardingSession`, `accountConnectionSource`, `SettingsExtrasScreen`, auth 타입/세션 수명과 연결했고, API 윤곽의 소유권·false 성공 금지·현재 연결/과거 작업 구분 및 BE-TX-001~004 원칙과 충돌하지 않는지 확인했다.

재검토 중 같은 Connection version에서도 verifiedAt 외에 activeOperationId/verification이 바뀔 수 있음을 더 명시했다. 이는 connected 저장 버전과 조회 메타데이터의 구분이며 DB에 중복 저장하는 새 상태가 아니다. version0/null·pending/작업 ID·unavailable/오류 code의 조합을 JSON 예시와 재대조했다. 또한 onboarding의 same-step과 저장 replay 결과 해석을 명시해 제출 step이 현재 step과 반드시 같아야 한다는 오해를 제거했다. 이 보완 이후 **위에서 실제 확인한 문서·코드 범위에서는 추가 보완사항을 발견하지 않았다**. 실제 네트워크·DB 경쟁·provider 성공을 검증했다는 뜻은 아니다.

- 작성12/12(조건부 포함), 기능 계약 대조9/12. AUTH-001/002·SET-002의 제품/공급자 분기는 미완료 유지. 품질 요구9개의 문서 적용과 규칙25행 중23행 반영·2행 비대상은 그대로다.
- 정상/실패 JSON40블록, 의도적 실패 요청6개, DB7/API13 ID를 검사했다. Connection의 검증 결과/nullable/작업 ID 조합과 WriteResult·작업 결과 조건을 추가 검사했다.
- 최종 기계 검사: 로컬 링크/앵커2,937건·JSON40블록 오류0, 의도적 실패 요청6개 및 DB7/API13 ID 검사 통과. 기능 행12/작성12/검토9를 집계했다. UTF-8/후행 공백·Git diff whitespace 검사 통과. 이번 시작1,323파일 중 삭제0·허용한 두 문서 밖 변경0·신규 파일0·HEAD 유지. DDL/OpenAPI 통합·FE 테스트 실행·iOS/Android·Supabase 연동은 이번 검증에 포함하지 않았다.
- 이번 재검토의 수정은 `AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md`, `TODO/DB_API_DETAIL_CHECKLIST.md` 두 문서다. 기존16파일의 미커밋 작업을 보존했으며 제품 코드·환경·실제 DB 변경과 Git 커밋은 없다.

### R7 반복 검토·발견·조치 — 2026-12-04

시작 HEAD `5b1cb46`, 기존 미커밋16문서와1,323파일 SHA-256을 새로 기록했다. R5/R6를 그대로 통과 처리하지 않고 첫 편집→저장·응답 유실→주변 상태 변경·외부 확인의 동시 도착 경로를 다시 대조했다.

| 발견·근거 | 영향·조치 | 재대조 위치 |
| --- | --- | --- |
| 첫 Save의 기준 version 전달 누락. ProfileEditorSheet는 initialProfile로 draft를 만들지만 store.save에는 fields만 전달하고, DefaultLevelSheet도 initialLevel만 보관한다. 기존 상세는 주로 대기 명령의 기준값을 다뤘다. | 최초 편집부터 snapshot/version을 함께 전달하도록 adapter 계약 보완. 편집 중 캐시만v2가 된 경우 v1초안에v2를 자동 부착하지 않음. 명시적 재확정과 자기 저장 성공 뒤의 추가 편집을 구분 | ACCOUNT §2.1·adapter·D14·AC17; SOC-001/READ-002/SET-001 |
| 재전송의 상태 검증 순서가 부분적으로만 명시됨. onboardingSource는 receipt를 현재 step/완료보다 먼저 확인하지만 상세의 조건부 필드·follow/asset 검증을 먼저 적용할 여지가 있었다. | 정적 형식/인증과 현재 업무 상태 검증을 분리. 기존 성공은 새 단계/관계/파일 상태로 다시 거절하지 않음. 연결 접수도 잠금 후 동일 operation 재확인 및 기존 작업 조회를 공급자 설정 검사보다 먼저 수행. 응답 ID/DTO 불일치도 결과 불명으로 분리 | §2.1/12/17·AC18. 온보딩 완료 뒤 옛 성공의 replay.current=complete JSON 추가 |
| 401·일시 장애·HTTP library·poll 재시도의 중첩 상한이 모호함. BE-TX-003은 소유 계층과 전체 예산을 요구한다. | 업무 adapter가 GET 총3/쓰기 총2회를 소유하고401 재전송도 포함. 요청30초/자동 묶음60초 초기 deadline·Retry-After 하한·DB 실행 요청당2회·poll 별도 중첩 금지 명시. OTP/외부 실행은 P01~03 별도 | §2.2·D14·AC19. Close와 계정 전환의 수명은 R8에서 추가 대조 |
| 연결 확인에서 같은 version/밀리초 verifiedAt이 반복되면 오래된 관찰을 구분하지 못함. ACC-012에는 과거 성공으로 connected를 바로 갱신하는 문구도 남아 있었다. | DB-ACC-06에 내부 observation_token UUID를 두고 모든 검증 상태 반영 때 교체/비교. API의 연결 version과 분리하며 최초 무행 경쟁도 구분. 과거 operation 성공은 최신 연결 표시와 분리해 ACC-011로 확인 | DB-ACC-06·§17·D15·AC20. DB7/API13 유지; 제품/인증 token 추가가 아님 |
| FOUNDATION에 ‘현재 추가 사용자 결정 없음’이 남아 계정 상세 U01~03과 충돌함 | 2026-12-03 당시 판정으로 명시하고 이후 식별한 계정 미정3개와 현재 체크리스트 연결. 과거 검토 기록 보존 | DB_API_FOUNDATION 공식 확인/제품 결정 절. 제품 정책을 새로 확정하지 않음 |

FE 기능 근거는 위 editor/sheet/store 본문, onboardingSource의 receipt 우선 처리, onboarding.test의 완료 뒤 중복 재요청, profile store 테스트의 늦은 조회/잘못된 응답/최신 제출 보존을 직접 읽어 대조했다. 테스트 실행 통과로 기록하지 않는다. 요구사항·기능 명세 AUTH-004~006/SOC-001/READ-002/SET-001~002, BASE-03/04 및 API-WRITE-001/BE-TX-001~004와 연결했다. 기존 Medium 분석의 화면/동작 범위를 유지하며 이 서버 동시성 계약이 Medium 내부 구현을 관찰한 결과라고 설명하지 않는다.

### R8 보완 후 경계 재검토

- 화면 Close와 인증 세션 종료의 범위를 재대조했다. 닫기만으로 이미 제출한 쓰기의 계정 store 처리까지 중단하는 오해를 없애고, 화면 조회/poll 종료와 계정 변경 시 자동 재전송 금지를 분리했다. OS 백그라운드 중단은 결과 불명으로 복귀 확인한다.
- 온보딩의 version0은 저장행이 아닌 가상값이므로 시작 전 flags 변경을 동일 저장 version 오류로 처리하지 않도록 구분했다. 저장한 flags는 계속 고정이고 새 제품 표시 정책은 추가하지 않았다.
- 관찰 token의 컬럼 타입/NULL/생성·교체 규칙과 ACC-011/worker 저장 경로, 기존 AppUser→ExternalConnection 잠금 순서, no-store/외부 호출 분리를 대조했다. 실제 공급자 callback·lease 회수 검증은 P01/E02에 유지한다.

### R9 최종 대조·검사 결과

R8 이후 아래 순서를 다시 읽어 현재 계약을 추적했다: v1 첫 편집→캐시v2→Save 충돌, 자기 저장 후 추가 편집, 성공한 명령→주변 상태 변경→동일 ID replay,401→refresh→503의 총2회, 화면 Close→계정 store 결과 확인, 같은 시각의 두 공급자 관찰→token 불일치, 과거 연결 성공v2→현재v3, 온보딩 가상v0→최초 저장/완료. 이 확인 범위에서 **추가 문서 보완사항을 발견하지 않았다**. 사용자 결정과 실제 환경 검증을 해결했다는 의미는 아니다.

- 기능 작성12/12(조건부 포함), 기능 계약 대조9/12. 기존 AUTH-001/002·SET-002 미정 분기는 그대로 보류. 규칙25행 중23행 문서 반영·2행 비대상, 공통 품질9개의 적용 범위 유지.
- JSON41블록 파싱·의도적 실패 요청6개·DB7/API13 ID 검사 통과. API 윤곽과 상세의13개 method/path가 모두 일치하며 중복 없음. 온보딩 예시3개의 eligible/started/completed 조건과 작업 예시3개의 failureCode/result 조건도 검사했다.
- 로컬 링크/앵커2,939건 오류0, UTF-8/후행 공백·Git diff whitespace 검사 통과. 시작1,323파일 대비 삭제0·허용한3문서 밖 변경0·신규 파일0·HEAD 유지. 이전 미커밋 작업을 보존했다.
- 이번 변경은 ACCOUNT.md, DB_API_FOUNDATION.md, 본 체크리스트3문서다. 제품 코드·환경변수·실제 Supabase/DB·Git 커밋은 변경하지 않았으며 DDL/OpenAPI·native/provider 실행은 검증하지 않았다.

### 최초 작성에서 변경한 문서 — R1~R4 기록

신규3개: `AGENT/DESIGN/DB_API_DETAIL.md`, `AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md`, `TODO/DB_API_DETAIL_CHECKLIST.md`.

기존13개: `AGENT/README.md`, `AGENT/PROJECT_SCOPE.md`, `AGENT/SOFTWARE_AGENT/README.md`, `AGENT/SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md`, `AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md`, `AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md`, `AGENT/DESIGN/API_OUTLINE.md`, `AGENT/DESIGN/DB_API_FOUNDATION.md`, `AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md`, `TODO/DB_API_FOUNDATION_CHECKLIST.md`, `TODO/FE_MEDIUM_BACKEND_HANDOFF.md`, `TODO/FE_MEDIUM_PARITY_BACKLOG.md`, `TODO/MEDIUM_PARITY/EXECUTION_PLAN.md`. 기존 요구사항·기능 명세·Medium 원본 의미는 변경하지 않고 상세/현재 진행을 연결했다.

### 미해결·다음 작업

원본은 [계정 상세22절](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#open-items)이다. U01~03은 현재 FE와 공식 자료로 분류를 정정했으며 사용자 답변 대기가 아니다. P01 로그인 연결 handoff 기술 상세, P02~03 인증 설정/SDK, T08 명령 보존, T-PORT 이웃 영역, E01~02 실제 환경은 각각 담당 단계에서 검증한다. 다음 독립 상세 설계는 콘텐츠·카탈로그·파일이다. 현재는 서비스5/기존 모바일7 진행 중이며 전체 상세 설계 완료가 아니다.


### R10 — 사용자 결정 대기 분류 정정(2026-12-04)

시작 HEAD `f5fafbf`, 작업 트리 clean, 추적/비무시 파일1323개 해시를 임시 기준으로 보관했다. 기존 U01~03을 다시 결정하라는 질문이 PROJECT_SCOPE의 현 FE·보관 Medium 재현 방침에 맞는지 검토했다. AUTH-001/002·SET-002와 ENG-DESIGN/SB-AUTH/FRONT의 영향 부분을 다시 열었다. 최초 분류를 과거 기록에서 지우지 않고 현재 근거로 정정한다.

| 발견 | 이번에 읽은 근거 | 정정·영향·남은 제한 |
| --- | --- | --- |
| Facebook 의미를 선택해야 한다고 분류 | 현 SettingsExtras/accountConnectionSource는 모의 연결; 보관 Settings는 Social Facebook Connect까지만 있음. 공식 Medium 소셜 연결은 같은 앱 경로와 로그인 수단임을 명시 | U01 의미 확인. DB-ACC-06은 Auth identity의 마지막 검증 snapshot, 독립 Meta 연동 제외. Supabase link/unlink 대응은 기술 선택. P01 handoff/취소/회수는 여전히 상세 미완료 |
| 이름 없는 공급자를 기본 이름/새 화면 선택으로 질문 | createAuthStore는 빈 이름 응답을 거부하고 기존 로그인 error로 전환. 이메일 Signup에는 기존 필수 이름 입력이 있음. 최신 Medium 계정 생성 도움말에는 Almost there!가 존재 | U02는 현 FE 오류 경로 유지. ACC-002 신규 이름 부재409, 앱 사용자/프로필 미생성, 기존 Profile 유지. 새 이름 화면/기본 이름 미도입. 최신 Medium과의 차이 및 가입 불가 한계 공개 |
| 미가입 이메일 Login을 새 제품 선택으로 분류 | emailAuthSource fixture는 가입·로그인 모두 두 예시만 허용하므로 실제 가입 정책 근거가 아님. 공식 Medium 로그인은 미가입 주소 오류; Supabase OTP는 shouldCreateUser=false 제공 | U03 Login 자동 생성 금지/명시적 Signup 허용 분리. Auth 성공 후 AppUser 실패는 bootstrap 재시도로 구분. 별도 주소 조회API 없음. 실제 프로젝트 오류 매핑·SMTP/기기 실행은 P02/E01 |

공식 출처·확인일은 [계정 근거20절](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#evidence)에 기록했다. 이번에는 기존 소스/분석 본문을 읽고 공식 웹 문서를 확인했으며 Gummble 재조회·새 이미지 전수검사·FE 테스트 실행·Supabase 연결을 수행하지 않았다. 상위 안내와 구성표의 현재 사용자 결정 대기 표현도 함께 정정한다.

### R11 — 분류 정정 후 영향 대조·최종 확인

R10 수정 후 AUTH-001/002·SET-002의 기능 명세와 createAuthStore/AuthDialogs/createEmailAttempt/emailAuthSource 및 기존 테스트의 실패·재시도·입력 보존을 다시 읽었다. 이름 없는 신규/이름 있는 기존 Profile, 미가입 이메일 Login/명시적 Signup, Auth 성공 뒤 bootstrap 실패, Facebook 상태 조회/로그인 identity 연결을 각각 추적했다. 오류표·DB-ACC-01/02/06/07·ACC-002/011~013·D11·AC02/AC02-E/AC10·잔여 표의 설명을 대조했다. 최신 Medium 이름 입력 화면과 현 FE의 차이를 없었던 것으로 처리하지 않았다.

ENG-DESIGN-001의 선택 이유/대안/영향, SB-AUTH-001의 신원과 앱 권한·초기화 실패 분리, FRONT의 기존 오류·시도 수명 유지와 대조해 영향받은 규칙 체크를 복구했다. 검토 중 남아 있던 품질 표의 ‘위 세 행 미정’ 표현을 SET-002/P01로 수정하고 추가 공식 출처 표의 헤더를 보완했다. 재대조한 이번 변경 범위에서 추가 문서 모순을 발견하지 않았다. P01 기술 상세와 실제 환경 검증을 완료한 판정은 아니다.

- 현재 작성12/12·기능 계약 대조11/12. AUTH-001/002는 현 기준의 근거가 확보되어 검토 체크, SET-002는 P01 미완료로 미체크. 규칙25행 중23행 문서 반영·2행 비대상, 품질9행 문서 적용/실제 실행0 유지.
- 변경13개 Markdown의 로컬 링크/앵커2586개와 계정 JSON41블록 파싱을 확인했다. 의도적 잘못된 요청6개는 별도 음성 사례로 분리했다. API13개의 method/path를 윤곽과 대조했고 DB7개/API13개 식별자, 온보딩3·외부 작업3개 예시 및 observation_token 컬럼 중복 검사를 통과했다.
- `git diff --check` 통과. 시작1323개 파일 해시와 대조해 지정한 AGENT/TODO13개 외 변경·추가·삭제 없음. FE·medium·Web·제품 코드·환경변수·Supabase 설정/DB는 그대로이며 Git HEAD도 `f5fafbf` 그대로다. 이번 커밋은 하지 않았다.
- 이번 확인은 세 항목의 근거 보충·분류 정정과 그 영향 범위다. 전체 설계를 새로 전수 검증하거나 실제 앱/메일/OAuth/PostgreSQL 실행을 검증한 결과로 확대하지 않는다. 다음 독립 영역은 콘텐츠·카탈로그·파일 상세 설계이며 P01·T08 및 실제 환경 과제는 관련 구현 전까지 별도로 닫아야 한다.

<a id="content-assets-progress"></a>

## 콘텐츠·카탈로그·사진/파일 — 작성·검토 진행

시작 HEAD `5405fd5`, 작업 트리 clean. 추적/비무시 파일1323개의 변경 전 해시를 임시 검증 자료로 보관했다. 이번 범위는 문서 설계이며 코드·환경·DB·Supabase·Git 커밋은 변경하지 않는다. 기준 문서/현재 FE/보관 Medium·공식 공급자 자료를 읽고 기능별 표와 규칙별 표를 아래 확장한다.

| 작업 | 작성 | 별도 검토 | 근거·잔여 |
| --- | --- | --- | --- |
| 범위·요구사항·API·테이블·비서버 동작 대조 | [x] | [x] | 현재 직접 초안 삭제 추가 없음; 발행 종결과 목록 제외를 구분 |
| 콘텐츠·초안·발행·분류 DB/API 상세 | [x] | [x] | 본문/저장/발행 버전과 원자성·응답 유실을 함께 설계 |
| 사진·파일·외부 검색 DB/API 상세 | [x] | [ ] | CA-T01/P02 보완·재검토 완료. CA-P03의 Unsplash 영속 오프라인 분기만 조건부여서 전체 행은 미체크 |
| 계정 사진·관심사 및 다른 영역 계약 | [x] | [x] | 계정 P01은 별도 기술 잔여; T08/자산 port 영향 재검토 |
| 규칙 준수·양방향 대조·문서 검사 | [x] | [x] | 실제 DB/공급자/기기 실행은 이번 완료에 포함하지 않음 |

### 콘텐츠 기능별 체크리스트

작성은 상세 항목과 미해결 영향까지 기록한 상태다. 검토는 근거를 대조해 해당 계약이 완결된 경우에만 체크한다. T08·공급자 조건 때문에 완결하지 못한 행은 별도 유지한다. 각 DB 접두사는 `DB-`, API 접두사는 `API-`다.

| 항목·요구사항 | 기능 | 테이블 / API | 상세 | 작성 | 검토 | 근거·조치·잔여 |
| --- | --- | --- | --- | --- | --- | --- |
| CA-F01 REQ-READ-001/003/004·REQ-WRITE-007·REQ-MEM-012 | 공개·Unlisted 본문 | CNT-03/04/06/08·CAT-01/03 / CNT-001 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-001) | [x] | [x] | article/types·articleSelectionDocument·READING·본문 흐름; 정책 글 구절 기능, missing, 공개 권한과 표시를 구분 |
| CA-F02 REQ-READ-002 | 수준별 설명·기본 수준 연결 | CNT-05·ACC-05 / CNT-002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-002) | [x] | [x] | explanationTypes·useExplanation·ACCOUNT READ-002; 설명 없는 written에 생성/자동 기본값 저장 없음 |
| CA-F03 REQ-WRITE-004/007 | 초안 목록·재개 | CNT-01/02/07 / CNT-003/004 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-003) | [x] | [x] | draftSource·draftSession.test·Drafts 분석; 처음 빈 화면과 기존 빈 저장, 발행 종결을 구분 |
| CA-F04 REQ-WRITE-001/002/003/004/005 | 본문·서식·사진·멘션 저장 | CNT-01/02/08·SYS-01 / CNT-005 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-005) | [x] | [x] | editorModel·createDraftSession·Changing text format 분석; UTF-16·JSONB·정규 참조·CAS와 저장 receipt ; 후속 RF2: 옛 receipt 우선·alias 교체의 새 document.version, 전송 payload 불변 대조 |
| CA-F05 REQ-WRITE-002/003/004 | 편집 Undo·Redo·선택·이탈 | AST-03/04, 기기/세션 / CNT-005·AST-005/006 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#document) | [x] | [x] | editorModel/history·기기 사진 테스트·WRITING; Undo 이력 서버 저장 없음, 사진 합집합 보유 ; 후속 RF2: 30일 중단 복귀·기기 final bytes·Undo 합집합·무손실 복구 대조 |
| CA-F06 REQ-WRITE-005/006/007 | 발행·중복·유실 결과 확인 | CNT-01~08 / CNT-006/007 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-006) | [x] | [x] | publishing·draftSource·publishing.test·Publishing 분석; 원자 발행·종결 draft·동일 명령 조회 ; 후속 RF2: 결과 불명 발행 선확인·published terminal/receipt 보존 대조 |
| CA-F07 REQ-WRITE-005·REQ-AUTH-005·REQ-DISC-003/004 | 토픽·온보딩 사전 | CAT-03/04/07·CNT-02/06 / CNT-008·ACC-006 연결 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-008) | [x] | [x] | PublishTopics·Topic types·Adding topics·ACCOUNT; 발행0~5와 관심사 최소3은 서로 다른 조건 |
| CA-F08 REQ-WRITE-005/006 | Publication 자격·선택 | CAT-01/02 / CNT-009·CNT-005/006 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-009) | [x] | [x] | PublishPreview·publishing·발행 분석; 모의2곳을 실제 권한으로 사용하지 않음 |
| CA-F09 REQ-WRITE-003 | 멘션 후보·신원 | ACC-02·CAT-05·CNT-08 / CNT-010 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-010) | [x] | [x] | MentionSuggestions·Mentioning a user 분석; writer만, 이름 snapshot과 현재 신원 구분 |
| CA-F10 REQ-DISC-001/002/003/004·REQ-SOC-001/003·REQ-LIST-006 | 추천·관련 토픽·큐레이션 | CAT-01~07 / CNT-008/009/010·DIS 연결 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md#catalog-tables) | [x] | [x] | community/types·topics/types·Topic detail/curated list 분석; typed FK·목록/미리보기 순서·표시 label 분리 |
| CA-F11 REQ-WRITE-003 | 외부 사진 검색·선택 | AST-01/02 / AST-001/002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-001) | [x] | [x] | imageSource·ImagePicker·Unsplash 공식 자료; fixture 검색과 공급자 검색, 선택 사용 기록 분리; 후속 RF2: 미전송/unknown·총5회·30일 종결·purge를 대조해 CA-P02 기술 계약 해소. 실전달 보장/production 검증은 별도 |
| CA-F12 REQ-WRITE-003·REQ-SOC-001 | 업로드·검증·준비 결과 | AST-01/02 / AST-002/003/007 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-003) | [x] | [x] | device image/profilePhoto·Storage 공식 자료; staging/final·확인 명령·worker fence·늦은 결과 ; 후속 RF2: 24h 준비·7d 보호·서명 기한·recoveryOfAssetId/실제 hash 검증 대조 |
| CA-F13 REQ-READ-001·REQ-WRITE-003·REQ-SOC-001 | 파일 접근·소유권 | AST-01/02·CNT-08·ACC-02 / AST-004 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-004) | [x] | [x] | NFR-001/005·Storage 권한·ACCOUNT photo; 현재 참조 문맥, private URL 수명과 철회 한계 ; 후속 RF2: 복구 원본 same owner/purpose/origin·현재 문맥 접근 대조 |
| CA-F14 REQ-WRITE-002/003/004·REQ-SOC-001 | 파일 보유·참조 확정·명시 해제 | AST-01~04·CNT-08·ACC-02 / AST-005/006·ACC-004 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-005) | [x] | [x] | 기기 사진/프로필 사진 테스트·ACCOUNT; 제출 중 Close·Undo·GC 경합 잠금 ; 후속 RF2: 만료 CAS·active 참조/GC 순서·terminal 재활성화 금지 대조 |
| CA-F15 NFR-002/003/005/007/008 | 방치 파일·증거 보존과 자동 정리 | AST-01~04·SYS-01 / AST-002~007·INT-04 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#open-items) | [x] | [x] | 공통 T08·QRY-01·파일 수명 계약; 후속 RF2: CA-T01/현재 T08 최소 표식·만료·기기 복구·정리 계약 해소. CA-E01 실행 전 자동 만료 활성화 금지 |
| CA-F16 REQ-SOC-001·REQ-AUTH-005/006 | 계정 사진·관심사 port 영향 | ACC-02/03·CAT-03·AST / ACC-004/006·CNT-008·AST | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#catalog) | [x] | [x] | ACCOUNT·profilePhoto·온보딩 자료; 사진/토픽 인계만 갱신, P01·Follow 상세 잔여 ; 후속 RF2: 프로필 복구/제출 후 Close·기존 관심사와 Facebook 범위 불변 대조 |
| CA-F17 REQ-MEDIA-001/002/003·REQ-SHARE-004·REQ-MEM-009 | 미디어·공유·혜택 경계 | CNT-03~05·AST-01 / AST-004·MED/SHR 연결 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#open-items) | [x] | [ ] | MEDIA·SHARING·MEMBERSHIP·Unsplash 공식 자료; 후속 RF2: 현재 카드의 본문 사진 미포함 확인. Unsplash 영속 오프라인만 공급자 확인 잔여·사용자 결정 대기 아님; 미완료 유지 |

### CA-R1 — 초안 작성 후 별도 계약 검토 시작

계정 오류 DTO, 준비 결과의 가용성, 확인 명령의 중복 처리, 준비 보호를 hold로 넘기는 잠금 순서, final 객체의 재시도 식별, 보관 글 날짜/토픽 제약을 대조했다. 이 기록을 시작한 시점에는 새 기능표의 검토 체크를 모두 열어 두었다. 기존 계정 SOC-001/AUTH-005의 사진·토픽 연결 및 공통 SYS-01/QRY-01/CAT-05 추적 항목도 영향 재검토 대상으로 열었으며 아래 CA-R1/R2에 조치 결과를 기록한다.

### 콘텐츠 규칙 준수 대조

원문은 위 계정 규칙표의 COMMON·BACKEND·DB 문서와 UXUI/FRONT 규칙이다. 각 행은 이번 상세의 적용 이유와 실제 대조 위치를 별도로 기록한다. 문서 반영 확인23행·코드/파이프라인 비대상2행이며 실제 구현 준수 검사 통과를 뜻하지 않는다.

| 규칙 ID/절 | 적용 이유 | 반영 위치 | 문서 대조 결과·근거 | 예외·미해결/비대상 |
| --- | --- | --- | --- | --- |
| ENG-RULE-001/002 | 현재 전체 재현이 오래된 MVP/RSS 예시보다 우선 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | [x] 멤버십·결제 유지, 기능 추가/삭제 없음 | 없음 |
| ENG-DESIGN-001 | 이번 기술 선택의 근거·대안·영향 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#choices) | [x] CA-D01~14와 기존 결정 구분, 후속 보존/복구 대안 대조 | CA-P03 오프라인 공급자 확인 잔여 |
| API-SPEC-001 | 행동에서 DB/API로 추적 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol) | [x] 17 API의 입력/결과/실패/수용 기준,19 테이블 연결 | 최종 OpenAPI 후속 |
| API-SEC-001·BE-SEC-001 | 공개/본인·사진 context·안전 오류 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#assets) | [x] JWT/owner, 현재 참조, 서명 URL·token 로그 제외 | 실제 RLS/SDK 미검증 |
| API-WRITE-001·BE-TX-003 | 유실·중복·저장 경합 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol) | [x] receipt 재검사, 저장/문서 version, 확인 명령 고정 | 현재 명령 최소 표식 보존·오래된 요청 차단 재대조. 다른 영역 T08 별도 |
| API-LIST-001·BE-QUERY-001 | 정렬·페이지·현재 권한 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#catalog) | [x] 초안 keyset, 사전 fingerprint, 선택값 보존 | 실제 EXPLAIN/사전 규모 검증 후속 |
| API-COMPAT-001 | mock와 실제 adapter 차이 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#document) | [x] v3·UTF-16·canonical UUID·저장 version, 보관 표지/요약 표현 | 현재 제품 코드 미수정 |
| BE-ARCH-001/002 | 모듈/원본과 공개 port | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#catalog) | [x] content/catalog/assets/account 책임, 타 repository 직접 호출 없음 | 구현 구조 검증 후속 |
| BE-TX-001/002/004 | DB 확정과 외부 작업 분리 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#transactions) | [x] 발행 원자성, 보호 이전, worker fence, GC 경합 | 실제 실패 주입 미수행 |
| BE-KT-001/003 | Spring MVC/JPA·설정 경계 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#transactions) | [x] application의 짧은 transaction과 외부 호출 분리 | 빌드/연결 예산 검증 후속 |
| BE-KT-002 | 타입·NULL·상태 구분 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol) | [x] 안전 정수·UTC·판별 union, 준비 성공/현재 가용성 분리 | 컴파일 비대상 |
| BE-DOC-001 | 코드 한글 주석 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | N/A 클래스·함수 코드를 작성하지 않음 | 구현 때 적용 |
| BE-PIPE-001~004 | 수집·AI 파이프라인 규칙 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | N/A 이번은 현재 콘텐츠 재현이며 RSS/생성 파이프라인 미추가 | 관련 규칙을 새 제품 요구로 적용하지 않음 |
| DB-MODEL-001·DB-AUTH-001 | 소유·관계·인증 수명 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#transactions) | [x] 앱 UUID, typed FK/XOR, Auth fixture를 실계정으로 만들지 않음 | 보관 작성자 이관 CA-E02 |
| DB-SCHEMA-001 | 컬럼/제약과 DTO 일치 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#document) | [x] 19개 컬럼표·nullable/enum·deferred FK·본문 hash·안전 버전 | DDL/PG 실행 후속 |
| DB-DOC-001 | 테이블/컬럼 한글 의미 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | [x] DB 표의 역할/의미를 이후 COMMENT 원문으로 정의 | 실제 SQL COMMENT 미작성 |
| DB-INDEX-001·DB-MIG-001 | 조회 근거·재현 가능한 변경 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#catalog) | [x] PK/역참조/partial worker 인덱스, 불필요한 JSON GIN 배제 | DDL·migration·rollback 후속 |
| SB-CONFIG-001·SB-DB-001 | 문서와 실제 Supabase 분리 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#evidence) | [x] 실제 미연결 명시, 환경/키/DB 변경 없음 | CA-E01 |
| SB-AUTH-001·SB-FILE-001 | Auth·Storage의 별도 권한 경계 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#assets) | [x] signed upload·private final·Storage API 삭제·공식 출처/날짜 | CA-P01/CA-E01 실제 구성 미확인 |
| QLT-WORK-001·QLT-LOOP-001 | 범위·반복 검토·진척 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | [x] CA-R1/R2/R3, 영향 항목 재개방·10단계와 모바일7단계 구분 | 검토 밖 실행 결과를 포함하지 않음 |
| QLT-TEST-001/002·QLT-GATE-001 | 의미 있는 문서 검사 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#acceptance) | [x] JSON 타입/범위·URI/ID·DB/API 대조·파일 보존 검사 | FE/DB/기기 실제 실행 미수행 |
| QLT-OPS-001·QLT-DONE-001 | 관측과 완료 기준 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#open-items) | [x] requestId/operation 추적·민감 원문 제외·unknown 유지 | 운영값을 성능 달성으로 표시하지 않음 |
| UXUI README/MEDIUM_REFERENCE | 관찰·기존 결정·미수록 구분 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#evidence) | [x] 보관 ANALYSIS 입력/취소/표시 대조, 없는 원문 생성 금지 | 이번 PNG 시각 대조/Gummble 재조회 없음 |
| FRONT ARCHITECTURE/STATE_AND_DATA | source·세션·화면 수명 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol) | [x] 저장 중 입력·Close·A→B→A·늦은 결과·Undo hold | adapter 구현 후 관련 테스트 후속 |
| FRONT CODE_CONVENTIONS/MOBILE_UI_AND_PLATFORM/TESTING_AND_DELIVERY/PERFORMANCE_AND_SECURITY | 명명·Unicode·OS·증거 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#acceptance) | [x] camelCase·UTF-16/codepoint·picker 권한·계정 캐시 분리 | 코드/레이아웃/네이티브 빌드 비대상 |

### 콘텐츠 공통 품질 대조

NFR-001~009를 [수용 기준 CA-AC01~18](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#acceptance)에 연결했다. 001 인증/공개,002 원본/세션,003 멱등/경합,004 실패/취소,005 본문/파일,006 기기,007 추적/비밀,008 성능/복구,009 증거 구분 각각의 적용 위치를 대조했다. **문서 적용9/9, 실제 환경 실행0/9**다. 후속 CA-AC15~18은 만료/복구/event/오프라인 경계를 보완한다. CA-P03과 실제 환경 검증이 남아 전체 구현 준비 완료는 주장하지 않는다.

### CA-R1 결과 — DB/API·동시성·파일 수명 보완

초안 작성 후 API17개·DB19개와 ACCOUNT의 공통 DTO/명령을 다시 읽고 다음을 수정했다.

1. 오류 형식을 계정의 최상위 code/message/requestId/fieldErrors/retry로 통일했다.
2. ready 준비 이력과 현재 asset 가용성이 다른 경우를 assetAvailability로 분리했다. 이미 정리된 파일을 새로 붙일 수 없다.
3. local 확인 명령의 첫 ID/hash를 고정했다. 다른 ID 합류를 허용하던 설명을 제거하고409·기존 명령 조회로 변경했다. 외부 사진의 확인 요청은 별도로 거절한다.
4. 준비 보호를 hold/최종 참조로 옮길 때 preparation→asset 잠금 순서를 맞췄다. 제출 후 Close·아직 미확정인 hold 생성의 역순 DELETE도 보완했다.
5. final 객체를 외부 쓰기 전에 key/hash로 예약하고 변환 버전을 고정했다. worker 교체·응답 유실로 중복 객체를 만들지 않으며 정리 worker에도 token/lease/재시도 예산을 정의했다.
6. signed upload 재발급을 awaiting_upload에만 허용했다. upsert는 서명 생성에서 제어하며 실제 SDK transport method를 근거 없이 앱 DTO에 고정하지 않았다.
7. ready 이후에도 Unsplash 사용 event를 처리할 별도 인덱스/claim 상태를 추가했다. sending 유실은 unknown이며 자동 중복 호출을 막는다.
8. 미상 보관 발행일의 null, 작성 글에만 적용되는 토픽5개 제한, 사용하지 않는 curation target FK 제거를 반영했다.
9. 공통 SYS-01의 초안 저장 receipt, CAT-05 멘션 순서, QRY-01 준비 보호를 원본 추적표에 연결했다. ACCOUNT SOC-001/AUTH-005와 관련 잠금/파일 규칙을 영향 재검토 대상으로 열었다.

### CA-R2 결과 — FE·보관 자료와 재대조

R1 변경을 실제 editorModel/draftSource/createDraftSession·publishing·imageSource·기기 사진/프로필 사진·선택 문서의 본문과 연결된 테스트 기대값에 다시 대조했다. article/types·fixtures·ReferenceArticleView·mediumPolicyArticle·topicCatalog·TopicScreen을 추가 대조하면서 다음 누락을 수정했다.

- Story의 표지/삽화·sourceName·보관 작성자 label·summaryOnly 표현이 빠져 있었다. 제한된 presentation/응답 필드를 추가하고 Storage hero의 document_reference 보호를 연결했다. 원문이 없는 글의 미수록 안내와 선택 표현 fallback, 정책 글의 본문/구절 미지원을 구분했다.
- 토픽 칩은 현재 토픽 자신과 related의 합집합을 catalog 순서로 보여준다. self FK를 만들지 않고 query에서 현재 토픽을 합치도록 보완했다.
- 첫 빈 편집은 발행 옵션만 바꿔도 저장하지 않는 FE 조건을 명시했다. 초안 목록의 편집 version, 본문 최상위 contentVersion도 추가했다.
- 사전 fingerprint와 cursor의 q/선택 ID/limit·정렬 버전 결속을 구체화했다.
- AppUser의 배타 잠금이 타인 멘션/자격 FK 잠금과 불필요하게 충돌하지 않도록 비키 잠금을 선택하고 ACCOUNT에 연결했다. PostgreSQL 공식 잠금 문서를 확인했으며 실제 DB 경합 시험으로 표현하지 않았다.
- 명시 해제 후 무참조 파일 정리와 T08 미완료인 방치 보호 만료·증거 purge를 구분했다. 모든 파일 정리가 막혀 있다는 모호한 표현을 제거했다.

17개 기능 행과19개 테이블/17개 API 모두 대조 대상이었다. 외부 사용 event 복구(CA-F11), 방치 파일/증거 수명(CA-F15), 오프라인·캡처 권리(CA-F17)는 조건부 계약으로 남겨 검토 완료 체크를 하지 않는다. 나머지14행은 이 범위의 계약 대조를 마쳤다. 원본19후보/17경로를 유지한 것은 대조 결과이며 수량을 맞추기 위해 계약을 제외한 것이 아니다.


### CA-R3 — 영역 인계·표시 자료·문서 형식 재검토

CA-R2 변경 후 Story/ReferenceBlock/EditorDocument/Preparation/Hold와19개 DB 표의 타입·필수/null·제약을 다시 대조했다. 표지와 Digest의 별도 이미지가 같은 원본으로 잘못 합쳐질 여지를 확인하여 digestImageBundleKey를 별도 표시 metadata로 보완했다. 표지 캡션은 presentation.caption 한 원본에서 Hero 응답으로 투영하고, 편집 줄바꿈 보정은 FE에 남겼다. CA-F01/F10 및 API-COMPAT/DB-SCHEMA를 다시 열어 이 저장/조회 경계와 FE의 DigestPanel·feed/types·ReferenceArticleView를 재대조했다.

추가로 서명/정리/준비의 상태 전이, receipt replay와 종결 draft, profile 사진 교체의 old/new asset 잠금, 카탈로그 권한 철회와 발행 경쟁을 문서상 순서별로 추적했다. 계정 SOC-001/AUTH-005·SYS-01/CAT-05/QRY-01의 영향 검토는 수정된 상세·추적표와 맞춰 복구했다. 기존 계정 P01은 그대로 미완료다. 보관 Story detail/Onboarding 분석의 표지·작성자 표시·최소3개 관심사·멤버십 연결도 다시 대조했으며 관찰로 입증되지 않은 서버 정책은 추가하지 않았다.

이 마지막 대조 범위에서 기록한 조건부3개 외 추가 계약 보완사항을 발견하지 않았다. 이는 전체 서비스·공급자·DB의 실행 보증이 아니다. 구현 전에는 실제 Supabase bucket/RLS·서명 업로드·바이트 변환·PostgreSQL FK/잠금·실패 복구를 검증해야 한다.

이번 변경 문서:
- 신규3개: CONTENT_ASSETS.md, CONTENT_ASSETS/DATABASE.md, CONTENT_ASSETS/API.md.
- 설계 연결: DB_API_DETAIL.md, ACCOUNT.md, DATA_MODEL.md, API_OUTLINE.md와 CONTENT_ASSETS 하위 윤곽, DB_API_FOUNDATION.md와 TABLE_CATALOG/STORAGE_MAP/TRACEABILITY.
- 안내/진척: AGENT README·PROJECT_SCOPE·SOFTWARE_AGENT README·COMMON IMPLEMENTATION_STATUS, TODO의 상세/공통 체크리스트·백엔드 인계·잔여 백로그·EXECUTION_PLAN.
- 요구사항·기능 명세 원본의 제품 범위는 유지했다. 이전 계정/공통 검토 기록과 서비스9단계의 과거 표도 보존했다.

**CA-R3 당시 판정:** 콘텐츠 작성17/17, 기능 계약 대조14/17·조건부3(CA-F11/F15/F17), 규칙 문서 반영23/25·비대상2, NFR 문서 적용9/9·실제 실행0/9. 다음 독립 영역은 목록·소통·탐색·공유이며 T08·공급자 조건은 해당 구현 전에 별도로 닫는다. 전체 상세 설계·DDL/OpenAPI·연동 구현 완료는 아니다.

### 최초 작성 최종 문서 검사 — 2026-12-04

- 변경 문서21개(신규3·기존18)의 로컬 링크/앵커5,412건을 검사했고 깨진 대상은 없었다. HTTP 공급자 링크의 실제 환경 동작을 검사했다는 뜻은 아니다.
- 신규 상세3개 문서의 JSON 예시28개를 파싱하고 중복 키·UUID·오류 코드·버전·편집 좌표·준비 상태별 필드를 검사했다. 테이블/API 후보19개/17개의 ID·경로를 기존 윤곽과 대조했고 오류는 없었다.
- 기능 체크리스트17행과 규칙 체크리스트25행의 완료/조건부/비대상 구분을 현재 판정과 대조했다. 문서에 명시한 모든 미래 실행 시나리오를 실행한 것은 아니다.
- `git diff --check` 통과. 시작 시점 파일1,323개의 해시와 비교하여 허용한 문서 변경 외 기존 파일 변경·누락이 없음을 확인했다. 추가 파일은 위 상세3개뿐이다.
- 입력 HEAD `5405fd5`를 유지했다. FE·medium·Web·제품 코드·환경변수·실제 DB/Supabase 설정 변경, DDL/OpenAPI 실행, Git 커밋은 하지 않았다.

<a id="content-followup"></a>

## 콘텐츠 잔여 후속 — 2026-12-04, HEAD `571908f`

시작은 clean이며 추적 파일1,326개의 SHA-256을 임시 검증 자료로 보관했다. 이전 CA-R1~R3 기록은 보존한다. CA-F11/F15/F17의 미완료 원인을 먼저 확인했고, 변경 영향의 CA-F04/F05/F06/F12/F13/F14/F16·계정 SOC-001/공통 receipt·SYS-01/QRY-01·INT-04·MED-004/005 인계를 다시 열어 별도 대조했다. 이전 완료 체크를 이번 실행 증거로 세지 않는다.

| 항목 | 미완료 원인·기존 결정 | 이번 보완·근거 | 작성 | 계약 대조 | 남은 완료 조건 |
| --- | --- | --- | --- | --- | --- |
| CA-T01 / 현재 T08 | 준비 보호/hold에 방치 만료가 없었고 UUID v4 명령 증거 purge 후 옛 요청 거절 기준이 없었음. Undo·저장·발행·프로필 사진 보존은 기존 결정 | [§5.4](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#retention), DB-AST-01~04/SYS-01, AST-002~007·CNT-005~007·ACC-004. 24h/7d/30d 기술 임대+기기 final bytes·최소 표식 ID 수명 | [x] | [x] | CA-E01에서 기기 자료·복구·DB/Storage 경합 실행 검증. 다른 영역 T08 미포함 |
| CA-P02 | event unknown은 있었으나 전송 여부별 재시도·운영 종결·자료 정리 불명확 | [§5.5](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#provider-event), DB-AST-02, AST-002/007. 공식 GET 효과/조회 한계와 총5회·늦은200·30일 정리 대조 | [x] | [x] | CA-P01/CA-E01의 통신 분류·production 승인·운영 경보 검증. 정확히1회 외부 집계 보장 없음 |
| CA-P03 | 모든 캡처/오프라인을 한 공급자 조건으로 묶었음 | [§5.6](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#offline-sharing), AST-004·MED-004/005·SHARE-004. 현재 카드는 본문 사진 미포함, offlineDisposition/evidenceRef 인계 | [x] | [ ] | Unsplash 원본 영속 오프라인의 사용 조건을 공식 설명 또는 우리 사용 사례의 공급자 답변으로 확인. 현재 카드/다음 독립 상세는 진행 가능 |

### RF1 — 보완안 작성 후 별도 검토·수정

1. **오래된 요청:** 계정4종/draft.save/hold 명령의 receipt를 임의 TTL로 지우면 UUID 요청이 새로 실행될 수 있다. 본문/응답 전문과 최소 표식을 분리해 ID 수명 동안 유지하고 logout/파일 GC가 ID를 되살리지 않게 했다. publish terminal·receipt를 같은 기준으로 재대조했다.
2. **만료와 Undo:** 서버 hold만 만료하면 장기 offline의 Undo/프로필 복구가 깨진다. 기기 검증 final bytes와 임대 갱신을 필수 동반 계약으로 정의하고 자동 만료 활성화의 선행조건으로 기록했다. 새 영구 Undo 기능/사용자 보존 정책은 추가하지 않았다.
3. **복구 품질:** 새 업로드가 JPEG를 반복 변환할 수 있었다. recoveryOfAssetId·같은 actor/purpose/origin·이전 검증 hash/FK를 추가하고 동일 bytes·새 key로 복구하도록 수정했다. 원본이 ready인 경합에서도 복구 가능하되 정상 재사용을 우선한다. 전송된 Save/Publish payload는 불변이다.
4. **GC 경합:** 외부 ready metadata까지 local 정리에 들어갈 여지, active hold를 시간만으로 무시할 여지를 수정했다. 원자 만료 전에는 active 보호를 존중하고 Unsplash metadata는 보존한다. 기한은 잠금 후 DB 실제 시각으로 판정한다. version 상한은 보호 유지/경보이며 다른 작업을 막지 않는다.
5. **event 불명:** 부분 전송/timeout/5xx/worker 소실은 unknown·재전송 중지, 입증된 미전송만 제한 재시도로 구체화했다. 4xx/429도 자동 미집계 보장으로 삼지 않는다. 수동 재큐잉이 총5회 예산을 리셋하지 않게 했다.
6. **event 보존 모순:** 종결 후30일과 실패 후30일 표현을 통일했다. 최초 실패 시각은 불변, unknown/blocked는 그때부터30일 후 종결·자료 정리, sent는 완료+30일이다. 준비 진행 중 자료 삭제를 금지하고 상태/시각/claim/부분 인덱스를 DB와 맞췄다. unknown 운영 종결을 sent/completedAt으로 위장하지 않는다.
7. **캡처 범위:** articleShareTarget→ShareSheet→ShareCard의 avatar 경로와 사진 picker를 확인했다. 현재 SHARE-004는 본문/표지 사진을 내보내지 않아 해당 공급자 확인과 분리했다. Unsplash의 창작 합성 예외를 원본 오프라인 허용으로 확대하지 않았다.
8. **타입·오류·진척:** expired/deadlineAt/protectionExpiresAt·복구 요청/실패 JSON을 DB/API에 반영했다. release 경합은 E-CONFLICT 예시의 실제 code=VERSION_CONFLICT를 사용한다. 계정/공통/윤곽과 현재 진행표를 갱신하고 과거 판정은 과거 기록으로 남겼다.

### RF2 — 수정 후 양방향 대조

검토 입력: REQUIREMENTS의 WRITE-002~007/SOC-001/MEDIA-003/SHARE-004와 NFR-001~009, FUNCTIONAL_SPEC의 WRITING/MEDIA/SHARING/COMMON, DATA_MODEL의 ownership/asset/receipt, API_OUTLINE의 CONTENT_ASSETS·MEMBERSHIP_MEDIA·INT-04, FOUNDATION의 SYS-01/QRY-01·보존/잠금, ACCOUNT의 ACC-004와 receipt/P01. 콘텐츠 상세3개 문서의 바뀐 타입·제약·17 API 경로·19 DB 후보 및 연결 범위를 대조했다. 미변경된 전체 기능/전 서비스의 새 전수 검토로 확대하지 않는다.

실제 FE 근거: editor의 createDeviceEditorImageSource·동명 test·imageSource, profile/profilePhoto.test, sharing/ShareCard·articleShareTarget·ShareSheet, downloads/publishedDownload·동명 test의 본문. 보관 medium은 Publishing a story, Downloading a list, Downloading an image의 ANALYSIS에 있는 관찰/취소/미수록을 읽었다. fixture의 메모리 이미지 참조가 실제 bytes 보관/사용권 확인이라는 뜻이 아님을 대조했다. PNG 신규 시각 검증·Gummble 재조회·앱 테스트 실행은 하지 않았다.

순서별 추적: 준비 기한 직전/직후 재서명·늦은 upload/worker →7일 미인수 정리; active hold30일 경계의 갱신/Save/GC; 장기 중단→Undo/프로필의 기기 자료→새 asset/alias; Save/발행 응답 유실→원래 명령 확인→확정 결과 채택; event의 미전송/200 후 DB 실패/불명/늦은200/429/예산 소진/정리; offline 권리 미확인→부분 실패/Retry/remove. 모든 흐름에서 새 명령 ID와 새 asset ID의 역할을 분리했다. 수정한 범위에서 추가 계약 보완사항은 발견하지 않았다. CA-P03의 공급자 확인과 CA-E01 실제 실행은 여전히 완료하지 않았다.

### 후속 규칙 준수·완료 제한

| 규칙·적용 이유 | 반영 위치·검토 근거 | 결과·한계 |
| --- | --- | --- |
| ENG-RULE-001/002·ENG-DESIGN-001: 재현 범위와 기술 기본값 구분 | §5.4~5.6·CA-D12~14, 임대/복구 대안과 공급자 미확인 구분 | 문서 준수. 새 사용자 결정 대기 없음 |
| API-SPEC/WRITE/SEC·BE-SEC/TX: 동일 요청·소유·부분 실패 | AST-002~007, ACC-004, receipt·외부 호출/DB 분리·늦은 응답·epoch 대신 최소 표식 | 문서 준수. HTTP/DB 실제 실행 미수행 |
| DB-MODEL/SCHEMA/INDEX·SB-FILE: 데이터/JSON·원본·삭제 경계 | recovery FK·hash, event 시각/CAS/인덱스, active 보호와 local만 GC, 공식 Storage API 삭제 | 문서 준수. DDL·EXPLAIN·RLS·버킷/SDK는 후속 |
| FRONT STATE_AND_DATA·UXUI 근거: 기기/세션과 관찰 구분 | final bytes·alias/Undo·제출 snapshot, ShareCard 입력·실제 다운로드 fixture 한계 | 문서 준수. adapter 이행/OS 검증 전 자동 만료 활성화 금지 |
| QLT-LOOP/DONE/OPS: 반복 검토·증거·실패 보존 | RF1→RF2·CA-AC15~18, event unknown/경보/종결, P03와 환경 검증 분리 | 문서 준수. 코드 주석/AI pipeline 규칙은 기존 비대상 유지 |

최신 판정: 콘텐츠 **작성17/17·기능 계약 대조16/17**, CA-F11/F15를 닫고 영향7행/계정 사진·공통 receipt를 재검토했다. CA-F17은 Unsplash 영속 오프라인 확인 잔여로 미체크다. 콘텐츠 규칙25행 중23행 문서 반영·2행 비대상, NFR9행 문서 적용·실제 실행0은 유지한다. 계정은11/12(P01 잔여)이며 서비스5단계 진행 중이다. 다음 **목록·소통·탐색·공유** 상세 설계는 진행 가능하다. 공급자 확인이 필요한 offline 구현 완료/출시까지 가능하다는 뜻은 아니다.

### RF3/RF4 — 최종 필드 대조와 재검토

RF3에서 복구 자산의 bytes뿐 아니라 origin/credit/description도 기존 문서 metadata 검증과 일치해야 한다는 점을 명시했다. 기존 자산 검증값을 복사하고 문서 description snapshot은 보존한다. 오류 예시 이름 E-CONFLICT와 JSON code VERSION_CONFLICT를 구분하고 released/expired 각각의 오류를 공통 표에 맞췄다. 해당 변경으로 CA-F04/F12/F14와 API-SPEC/DB-SCHEMA를 다시 열어 관련 원본·복구 요청/실패·저장 검증·만료 응답에 재대조했다(RF4). 이 최종 변경 영향 범위에서 추가 보완사항은 발견하지 않았다. 앞의 공급자/실제 환경 완료 제한은 유지한다.

### 후속 정적 문서 검사

- 기존 문서23개를 갱신했으며 새 파일은 만들지 않았다. 핵심은 CONTENT_ASSETS 본문/DB/API, ACCOUNT, FOUNDATION 4개 문서, DATA_MODEL/API 윤곽, 상세/공통 체크리스트와 안내·백엔드 인계다.
- 변경 문서의 로컬 링크/앵커5,682건과 콘텐츠 상세 JSON31개를 검사했다. 중복 키·UUID·준비/hold 만료 필드·복구 요청·오류·버전·편집 좌표를 확인했고 오류는 없었다. 이 검사는 원격 공급자 응답 검증이 아니다.
- 기존 API17개 method/path·DB19개 식별자·추가 컬럼/중복 여부를 대조했다. 작성17/검토16·조건부 CA-F17, 규칙23/비대상2 집계를 검사했다.
- git diff --check 통과. 시작 파일1,326개 해시 대조에서 위 AGENT/TODO 문서 외 변경·누락·추가가 없고 HEAD는571908f 그대로다.
- 실제 Supabase/Storage·Unsplash event·iOS/Android·에뮬레이터 실행은 미수행이다. FE·medium·Web·환경변수·제품 코드·실제 DB/설정·DDL·최종 OpenAPI·Git 커밋은 변경하지 않았다.
