# DB·API 영역별 상세 설계 작성·검토 체크리스트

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
| API-WRITE-001, BE-TX-003 | 유실·중복·동시수정 | §2.1/2.2/5/17 | [x] R9 재대조: 첫 편집 기준·receipt 우선 검증·CAS·재시도 총예산·외부결과조회 | T08 보존/키재사용 정책 미완료 |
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
