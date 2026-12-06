# 서비스7 첫 묶음 — 백엔드 공통 기반

**계정 후속 구현 — 2026-12-07:** [두 번째 묶음8개 API 결과](BACKEND_ACCOUNT_RESULT.md#account-final-review). 공통 기반을 실제 계정 Controller·Auth 조회 adapter·명령 영수증·사진 참조·기본 목록 초기화가 소비한다. 이번 일반PG/Spring 실행과 첫 묶음 로컬Supabase 이력은 분리한다. 아래 첫 묶음의 업무 API 미착수·시험 수치는 당시 기록이다.

**최신 C/D 판정 — 2026-12-06:** [a7fb1f0 기준 실제 실행·인계](#service7-database-execution-20261206). 일반PG·실제Spring·고정 로컬Supabase와 전체check를 확인해 승인된 첫 묶음A~D를 마쳤다. JUnit71/71이며 실제 프로젝트·업무 API/FE·기기/공급자 및 조건부9행/6사안은 남는다. 아래 b307c4a 환경 승인 대기는 당시 이력이다.

2026-12-06 · 착수 HEAD `b307c4ae61d6c4668eed42f615e54359e1a5b991` · 시작 작업 트리 깨끗함.

**상태: A/B 구현·검사 수행, C 실행 기반/시험 작성·실제 DB 실행 대기, D 자동 검사 연결·검토/인계. 첫 묶음 전체 완료는 아니다.** A 빌드/구조 → B 설정/인증/전송 → C DB/트랜잭션 → D 검사/인계 순서다. [서비스6 인계](DB_API_STAGE6_REVIEW.md#stage6-followup-20261206)를 입력으로 사용한다. 업무 API·FE·공급자 기능·커밋/push는 범위 밖이다. 조건부9행/6사안은 유지한다.

최신 추가 검토는 [서비스7 첫 묶음 재검토](#service7-foundation-recheck-20261206)를 따른다. 아래 최초 구현의 실행 수치·해시는 당시 이력이며 최신 결과와 구별한다.

## 착수 환경과 변경 범위

- macOS arm64, 기존 Corretto21.0.5 사용. 시스템 기본 Java23이나 다른 JDK 설치를 변경하지 않는다.
- 제품 Backend 없음. FE Android/native module Gradle은 별도 제품이므로 보존한다. 새 코드 루트는 `BE/`, 패키지는 `com.kostolany.server`다.
- Docker Desktop 설치됨, daemon 정지. Supabase CLI/PostgreSQL 실행 파일은 PATH에 없음. 과거 임시 PG 실행을 현재 환경으로 재사용하지 않는다.
- 시작 tracked 파일 해시를 저장소 밖 작업 전용 임시 경로에 보관했다. 기존 파일 편집 전 대조하고 제품 FE/Web/medium을 보존한다.

## 승인 대기: 격리 환경 계획

사용자 요청 §8에 따라 아래 설치·시작은 승인 전 실행하지 않는다.

1. 기존 Docker Desktop 시작만 요청한다. helper·시스템 보안·daemon 설정 복구는 포함하지 않는다. 실패하면 원인을 기록하고 멈춘다.
2. `BE/build/tools` 아래 전용 npm cache를 사용해 Supabase CLI3.5.0을 실행 준비한다. 전역 설치·FE lockfile 변경·원격 프로젝트 login/link는 하지 않는다.
3. 검증 프로젝트 `kostolany-stage7`의 로컬 설정은 `BE/build/supabase-stage7`에 둔다. PostgreSQL17을 지정하고 CLI가 선택한 이미지 버전/실제 PG 버전을 기록한다. major가17이 아니면 앱 DDL 적용을 중지한다.
4. 로컬 API/DB/관리 도구는 충돌 검사 후55431~55439 범위를 사용하며 외부 네트워크 노출을 제한한다. loopback 제한을 지원하지 않으면 시작 전에 추가 대안을 확인한다. 시험 HTTP/JWKS 서버는 loopback 임시 포트다.
5. 데이터는 위 프로젝트 전용 Docker 볼륨/컨테이너에만 생성한다. 합성 데이터만 사용한다. 기존 볼륨·컨테이너·실제 Supabase 프로젝트는 건드리지 않는다.
6. 완료 후 해당 프로젝트만 정지하고 환경·이미지·데이터 위치를 기록한다. 기존 Docker Desktop 전체를 종료하거나 다른 작업 자원을 정리하지 않는다. 전용 볼륨의 폐기는 별도 명시된 범위에서만 한다.
7. Docker가 기동되면 추가 일반 PostgreSQL17.12 시험은 전용 Testcontainers의 임시 DB/포트/자원으로 실행할 수 있다. 종료 시 생성한 컨테이너만 정리한다. 일반PG와 Supabase 결과를 분리한다.

독립 코드·문서·단위/정적 검사는 승인과 무관하게 진행한다. 환경 미준비 검사를 skip한 뒤 전체 check 통과로 표시하지 않는다.

## 선택과 검증 기록

### 적용 범위와 직접 근거

- 적용 경로의 `AGENTS.md`는 발견되지 않았다. AGENT/README·PROJECT_SCOPE의 FE/보관 medium 우선, 멤버십/구독/결제/혜택 유지·Facebook/P01 제외를 적용했다. 현재 서비스 단계는 EXECUTION_PLAN의 서비스10단계이며 모바일 재현7단계와 구분한다.
- COMMON의 ENGINEERING_RULES·API_CONTRACT·QUALITY_AND_WORKFLOW·IMPLEMENTATION_STATUS, BACKEND의 README·KOTLIN_SPRING·TRANSACTION·CONTENT_PIPELINE, DB의 README·SUPABASE_SETUP을 이번 기반의 책임·검증 경계로 사용했다. FRONT의 README·STATE_AND_DATA·PERFORMANCE_AND_SECURITY는 토큰 원본·계정 전환·응답 유실을 서버 기반이 대신 완료하지 않는 경계에 적용했다.
- 요구/기능/관계/API와 최신 체크리스트·서비스5/6 검토에서 **이번 공통 기반이 직접 소비하는 인증·입력·오류·transaction·권한·검증 인계**를 확인했다. 전체80개 요구/73개 테이블/115개 API의 설계 재검토를 새로 완료했다고 주장하지 않는다. SCOPE/COMPARISON_BASELINE/UNKNOWN·후속 backlog의 기존 모의/외부 미연결·미관찰 경계는 승격하지 않았다.
- 직접 계약은 DB_API_FOUNDATION BASE-01~05, ACCOUNT의 공통 타입/오류·Auth/AppUser 경계, 통합 OpenAPI Error/FieldError/UUID·오류 헤더, 네 원본 DDL·validate_database.sql이다. FE `features/auth/types.ts`, Auth source/store·관련 시험과 보관 `medium/flows/Onboarding/ANALYSIS.md`의 로컬/실제 인증 경계를 확인했다. FE userId와 모의 로그인 성공을 Supabase subject/JWT 성공으로 사용하지 않는다. 이번에는 UI를 바꾸지 않아 원본 화면 전수 재열람이나 최신 Medium 기능 조사로 범위를 확대하지 않았다.
- 기존 서비스6 S6-R01~06, 제한된26개 DML 시험 대상, FE 최초 timeout2건/변경 없는 파일 재실행 이력은 그대로 보존한다. 이번 FE 시험은0건이다.

### A — 구조·버전

`BE/`를 독립 코드 루트로 선택했다. 대안인 FE/android 재사용은 React Native 실행기와 서버 배포 단위를 섞으므로 제외했다. 패키지 `com.kostolany.server` 아래 현재 shared/api·application·infrastructure만 필요한 코드가 있다. 업무 모듈·빈 domain·불필요한 port/repository/Entity는 생성하지 않았다. 하나의 실행 jar, MVC/blocking JPA/JDBC, application transaction 방향은 유지한다.

| 구성 | 실제 고정/선택 | 이유·대안·한계 |
| --- | --- | --- |
| JDK / Gradle | 기존 Corretto21.0.5 / Wrapper8.14.3 | JDK21 범위에서 컴파일/시험. 시스템 Java23 변경 없음. Gradle9 대신 선택한 Kotlin 지원 범위의8.14 사용 |
| Kotlin | compiler/plugins/stdlib2.2.21 | Gradle8.14와 PSI 검사 도구의 동일 버전 사용. Boot BOM 기본1.9.25만 명시적으로 override, 컴파일러·plugin·stdlib·PSI를 맞춤 |
| Spring Boot / Framework / Security | 3.5.16 /6.2.19 /6.5.11 | 공식 지원 Java/Gradle 조합과 기존 Jackson2 경계. 최신4.x를 자동 채택하지 않음. JWT 실제 서명/HTTP 검증 수행 |
| Jackson / Hibernate / Hikari | 2.21.4 /6.6.53.Final /6.3.3 | Boot dependency management. Kotlin nullability·jpa no-arg·all-open 설정 연결. 실제 JPA/PostgreSQL 동작은 대기 |
| Flyway / JDBC |11.7.2 /42.7.11 | Boot BOM. PostgreSQL 별도 Flyway 모듈 포함. 원본 외곽 transaction만 제거하여 파일 transaction/history 소유 일원화 |
| JUnit / Testcontainers | Jupiter5.12.2 /1.21.4 | Boot BOM. 일반 PostgreSQL17.12-bookworm 전용 수단. Docker 태그 metadata의 arm64 제공 확인, 이미지 pull/실행은 아직0 |
| 검사 | ktlint1.7.1 /ArchUnit1.4.1 /Kotlin PSI2.2.21 | 실제 syntax/bytecode 및 위반 반례. PSI의 K1 API는2.3에서 변경 예정 경고가 있으므로 Kotlin 업그레이드 전에 검사기 이관 필요 |

Wrapper는 Gradle v8.14.3 배포본의 생성 파일이다. 제외는 `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` 세 파일뿐이며 수동 Kotlin·테스트·빌드 로직은 제외하지 않는다. distribution SHA-256은 `bd71102213493060956ec229d946beee57158dbd89d0e62b91bca0fa2c5f3531`, Wrapper jar는 `7d3a4ac4de1c32b59bc6a4eb8ecb8e612ccd0cf1ae1e99f66902da64df296172`이다. 정상 빌드 의존성 다운로드 외 전역 설치·JDK 설정 변경·CLI 설치는 하지 않았다.

### B — 설정·인증·전송

- typed Auth/DB 설정, 필수 누락/범위/미지 필드 거절, 안전한 Boot 실패 진단을 구현했다. 기본 profile은 원격 TLS 조건이며 명시 local/test+loopback에서만 비TLS 허용이다. 설정 단위·기본값·환경 이름·연결 예산은 [BE 안내](../BE/README.md#설정-계약)에 있다.
- Nimbus/Spring Security로 RS256/ES256 실제 서명, issuer/audience/exp/nbf·canonical sub/session·authenticated 사용자 토큰을 검증한다. HS256 대체·검증 생략·토큰 jku 신뢰 없음. 고정 JWKS·키 교체·unknown kid·형식/timeout/5xx/1MiB 초과 실패를 시험한다. 캐시/키 서버 시험은 실제 Supabase 프로젝트 검증이 아니다.
- 인증 문맥은 VerifiedIdentity의 subject/session만 가진다. 이메일/metadata/role을 AppUser·소유권·관리자로 사용하지 않는다. 선택 인증에서도 잘못된 Bearer를 guest로 낮추지 않는다. 원격 로그아웃/삭제 즉시 반영·실제 로그인 복귀·bootstrap은 후속이다.
- 앱 endpoint별 등록 정책, 엄격한 JSON·UTF8 본문 크기·UUID/UTC 밀리초/안전 정수·Bean Validation·nullable 필수 구분을 구현했다. 문자열을 공통 trim/정규화하지 않는다. 원문에 정한 UUID 대소문자 정규화만 적용한다. 업무 endpoint별 fieldErrors·PATCH presence·권한/버전 검사는 후속 소비 기능에 남긴다.
- Security와 MVC 오류가 같은 code/message/requestId/fieldErrors/retry 및 X-Request-Id/private,no-store를 사용한다. 200 자원 미가용 상태와 HTTP 오류를 구분한다. 422/502를 임의400/503으로 합치지 않는다. Retry-After는 지정한429/502/503에만 양의 초로 허용하고 영구 오류·복구 미확인에는 만들지 않는다.
- 서버 UUID·상태·공개 오류 코드·소요 시간만 로그에 기록한다. MDC 정상/예외 정리와 요청 A/B/후속 guest 격리를 확인한다. 토큰·개인 원문·DB 비밀은 로그에 넣지 않는다. 아직 바이트가 전송되지 않은 직렬화 실패는 부분 버퍼를 지우고 오류만 반환한다. 이미 전송된 네트워크 응답을 되돌린다는 보장은 하지 않는다.
- 실제 제품 Controller는0개다. test 전용 Controller와 정책만 실제 loopback HTTP에서 소비했다. MEM-008/009 공급자 인증/확장 JSON은 등록하지 않았고, 이후 별도 chain/parser가 필요하다.

### C — DB 실행 기반과 아직 실행하지 않은 시험

Runtime Hikari 설정/최소 권한 시작 검사와 별도 migration 실행 명령을 작성했다. API 프로세스는 Flyway 자동 실행을 하지 않는다. runtime의 DB/schema CREATE·관리 속성·관련 owner/high privilege 역할을 거절하고 필요한 앱 DML만 사용하는 방향이다. 원격 verify-full과 선택 CA 경로를 지원하지만 배포 TLS/pooler는 실제 검증하지 않았다. 단순 접속 성공을 권한 통과로 표시하지 않는다.

원본000→010→020→030은 수정하지 않았다. `prepareMigrations`가 V1~V4를 build 경로에 생성하며 원본 BEGIN/COMMIT만 제거한다. 생성/원본 동등성은 빠른 시험에서 확인했다. 신규 설치·checksum/history·기존 app 거절·실패 파일 rollback/먼저 확정한 파일 보존은 실행 시험으로 작성했지만 **DB에 적용하지 않았다**. 관리 auth/storage 객체나 실제 Supabase 설정을 변경하지 않았다.

작성한 DB 시험은 다음을 수행하도록 되어 있다. 현재 컴파일 성공이며 실제 결과는 미확인이다.

| 실행군 | 코드상 대상 | 현재 판정 |
| --- | --- | --- |
| integrationTest 4개(추가 검토에서1개 추가) | 실제 Spring bean/proxy, JPA+JDBC 두 쓰기 commit, RuntimeException/Error/명시 checked rollback, flush UNIQUE/commit 지연 FK 실패, 별도 연결 관측; barrier로 겹친 UNIQUE/version, worker 종료; runtime DML/함수·DDL/Auth/history 거절; 관리 스키마 CREATE/함수 owner의 시작 거절 | 환경 승인 전 사전조건 거절. Spring DB transaction 검증0 |
| migrationTest 4개 |73/831 실제 생성·네 history·동일 재실행0개·원본 validate_database.sql(Unix socket)·V2 중간 실패/V1 보존·재실행·checksum 거절·기존 app 데이터 보존·clean 금지 | 환경 승인 전 사전조건 거절. 실제 migration0 |
| schemaCommentTest 1개 | 전체 app table/column 한글 주석, null/빈/영문/여러 줄 반례와 rollback 복원 | 환경 승인 전 사전조건 거절. 실제 catalog 검사0 |

Testcontainers는 전용 loopback DB만 생성하며 외부 JDBC URL을 시험 입력으로 받지 않는다. fixture 관리자가 별도 Auth FK 객체와 migration/runtime 역할을 만들고 앱 migration은 관리 객체를 생성하지 않는다. 이 fixture 성공도 Supabase 플랫폼 성공이 아니다. readOnly를 권한 검사로, thread 간 transaction 전파를 자동으로, SQL receipt 시험을 실제 업무 멱등성으로 해석하지 않는다.

### 적용 규칙 → 코드 → 검증

| 규칙 | 실제 구현/근거 | 검증·후속 경계 |
| --- | --- | --- |
| ENG-RULE-001/002, ENG-DESIGN-001, QLT-WORK-001 | 착수 hash·이 문서의 이유/대안·BE 독립 루트 | 기존 변경0에서 시작, 기존 파일 편집 직전 hash 비교, 최종 보존 검사. 커밋 없음 |
| BE-ARCH-001/002 | shared/api·application·infrastructure, 업무 모듈/포트 남발 없음 | ArchitectureTest의 제품 bytecode·실제 금지 fixture·순환/내부 접근 반례. 업무 모듈 간 공개 application/query 구현은 실제 모듈 도입 시 |
| BE-KT-001/002/003 | build.gradle.kts, Auth/RuntimeDatabaseProperties, Json/Security/DatabaseConfiguration | Wrapper 컴파일/Boot jar·설정 시작 실패·실제 MVC. Entity/no-arg/proxy는 시험 소스와 설정만 작성, DB 실행 대기 |
| BE-DOC-001 | 모든 Kotlin/KDoc와 빌드 로직 | KoreanDocumentationTest PSI. private/local/override/annotation/constructor/init/accessor/함수형 값·반례 검사. enum 항목과 body 없는 자동 accessor는 class/자동 선언과 구별 |
| API-SPEC-001, API-SEC-001, API-COMPAT-001, BASE-01/02/04 | AppEndpointPolicy, AppScalarModule, ApiError/Writer/Advice, VerifiedIdentity | HttpBoundaryTest 실제 HTTP, FoundationContractTest 원본 OAS·예시·전체 baseline 대조 |
| API-WRITE-001, BE-TX-001/003/004, BASE-03/05 | DatabaseIntegrationTest의 test service/실제 manager·같은 DS | 실행 대기. 업무별 명령 키/지문/receipt·소유권·잠금 순서·응답 유실은 다음 실제 소비 기능에서 구현 |
| BE-SEC-001, SB-AUTH-001 | 서명 검증·최소 신원·권한 승격 금지 | 시험 키/JWKS·인증 필수/선택·401/403/503·동시 요청. 실제 Supabase key/원격 세션/현재 계정 상태는 미검증 |
| DB-SCHEMA-001, DB-MIG-001, DB-DOC-001 | 원본 SQL 생성/동등성·Flyway 별도 runner·Migration/SchemaCommentTest | 소스 동등성 통과, DB 제약·주석·실패/재실행 실제 실행 대기 |
| SB-CONFIG-001, SB-DB-001 | direct JDBC·runtime/migration 분리, Hikari/driver timeout·verify-full | 설정 거절 시험 통과. 실제 DB role·권한·TLS·pooler·Data API/Auth/Storage 구성은 대기 |
| QLT-TEST-001/002, QLT-GATE-001 |8개 필수 task, 시험별 입력 hash/UTC, DB 승인 guard | 빠른 검사와 DB 사전조건 실패 분리. 전체check 미완료·skip0. H2/mock DB 없음 |
| QLT-OPS-001 | RequestContextFilter, ApiErrorWriter, 안전한 설정 실패 분석 | 요청 ID·오류 코드·시간·MDC 정리·비밀 원문 미노출. 운영 지표/부하/알람은 운영 준비 단계 |
| QLT-LOOP-001, QLT-DONE-001 | 아래 발견/수정/실패 이력과 문서 연결 | 같은 검사 무한 반복 대신 새 변경/실패 범위만 재실행. 미실행 조건을 완료로 바꾸지 않음 |
| FRONT STATE_AND_DATA/PERFORMANCE_AND_SECURITY | 원문 문자열 보존·인증 세션 구분·재시도 힌트 | FE source를 변경하거나 세션 복구/실기기 시험을 수행하지 않음. FE 연결 묶음에서 적용 |

N/A/후속: BE-QUERY-001·API-LIST-001의 업무 pagination/lazy query·조회 수, DB-MODEL-001/DB-AUTH-001의 실제 AppUser 수명/소유권, DB-INDEX-001의 실데이터 EXPLAIN은 이번 업무 구현이 없어 해당 기능에서 검증한다. BE-TX-002·SB-FILE-001 외부 효과/Storage는 이번 실행 금지이며 해당 어댑터 묶음에서 적용한다. BE-PIPE-001~004의 RSS/AI/초기 작성자 예시는 현재 재현 범위로 추가하지 않는다. 발행/작업 소유권에 공통되는 부분은 콘텐츠 구현 때만 소비한다. 이 N/A를 기존 독립 잔여 완료로 세지 않는다.

### 발견·수정과 별도 재검토

| ID | 실제 발견/수정 전 | 수정·재검토 |
| --- | --- | --- |
| S7-B01 | Jackson customizer가 모듈 목록을 대체하여 안전 정수 상한/UTC 밀리초 검증3건 실패 | KotlinModule을 Boot module bean으로 등록하여 AppScalarModule 보존. 초과 정수·시각 형식·응답 형식 HTTP 재검증 |
| S7-B02 | JWKS 실패가 Spring 기본 AuthenticationServiceException 재전파→container error 경로에서401로 변환됨 | 실제 Bearer 필터 failure handler에 같은 오류 변환 적용. 5xx/형식/timeout/크기503와 invalid token401·no Retry-After 재검증 |
| S7-B03 | PSI 초안이 enum 항목·body 없는 자동 setter를 수동 선언으로 과검출하고 인자 위치의 익명 객체 KDoc을 놓침 | 실제 선언/자동 accessor 구분·인접 PSI leaf 주석 연결. 기존 누락/빈/영문/지역/override 등 거절 반례 유지하고 통과 재검증 |
| S7-B04 | ACCOUNT38의 UUID 대소문자 정규화와 OpenAPI UUID 소문자 전용 pattern 충돌 | OpenAPI 공통 pattern 한 곳만 대문자 허용. v4/variant/36자 조건과 응답 정규형 유지. 수정 전 새 회귀1건 실패 확인 후 수정. b307c4a 대비 OAS 나머지 전체 JSON 동일성·279예시/256부정 사례 검사 |
| S7-B05 | 정상 응답 직렬화 실패 때 오류 본문에 미확정 버퍼가 섞일 가능성 | 미전송 버퍼 reset과 기존 Retry-After 제거, 실제 HTTP 응답/민감 조각 미노출 회귀. 이미 전송된 바이트 복구 보장은 별도 한계 |
| S7-B06 | parameter 부정 시험에서 다른 필수 헤더 누락도400을 만들 수 있었음 | 나머지 입력을 유효하게 고정하여 해당 path/query 변환 실패를 확인. primitive 누락/enum/Boolean 잘못된 타입도 추가 대조 |
| S7-B07 | 강화한 B06 시험에서 축약 path UUID가200으로 수용됨. ConversionService가 거절해도 Spring 기본 PropertyEditor가 다시 관대한 변환을 수행함 | 등록한 앱 정책에만 요청별 `ScalarParameterBinding` custom editor를 적용하여 fallback 차단. 정상 대문자 UUID·필수 header/query·10진 정수·잘못된 UUID/숫자를 실제 HTTP에서 재검증 |

S7-B04는 신규 기능/제품 정책이 아니라 기존 문서 의미의 기계 계약 보완이다. 1~4단계·DDL·API 수·요구 ID·조건부를 바꾸지 않았다. 서비스6 검사기도 이 단일 pattern 예상값과 대문자 거절 반례를 추가하고 기존 전체 wire 비교를 보존했다. 해당 오류 코드/상태/헤더·UUID predicate **2,848 assertions + 이전 pattern 거절1개**만 별도로 직접 실행했다. 서비스6 전체 수동 검토나 과거5,057건을 이번 실행 수치로 재사용하지 않는다.

별도 최종 코드 검토에서 고정 JWKS 주소/응답 크기·원문 토큰 폐기·로그 ID 누락·runtime DB CREATE/owner 권한·검사 입력 파일 의존성·시작 시각/hash를 보완했다. 설정→실제 HTTP/JWT→입력/오류→요청 문맥 정리는 시험했다. 그다음 실제 DB transaction과 사용자별 업무 권한/외부 효과는 환경/다음 기능 시험이 필요하다.

### 실행·실패 이력과 최신 판정

작업 위치는 `BE/`. 모든 Gradle 명령은 기존 JDK21을 명령별로 지정하고 Wrapper `--no-daemon`으로 실행했다. 정상 build/test 산출물만 BE/build·로컬 Gradle cache에 생성했으며 FE/Web/medium 원본을 변경하지 않았다.

1. Wrapper 다운로드/초기 compileKotlin 성공. 이후 첫 HTTP35시험 중3실패(S7-B01), 수정 뒤35시험 중JWKS1실패(S7-B02). 이 실패를 없었던 것으로 기록하지 않는다.
2. wildcard import6건 포맷 실패는 명시 import로 수정했다. 한 번의 compileTestKotlin 실패는 import 정리 중 assertNull 누락, 한 번의 build script compile 실패는 Gradle `java` DSL과 Java package 한정 이름 충돌이었다. 각각 import 보완 후 실제 재컴파일했다.
3. HTTP helper의 positional argument 순서 오류1건은 named argument로 수정했다. KDoc 과검출/익명 객체 주석 실패는 S7-B03으로 수정했다. 테스트 기대값을 느슨하게 하지 않았다.
4. OpenAPI 대문자 회귀는 수정 전 `FoundationContractTest.onlyReviewedUuidInputCorrectionChangesTheSpecification`1건 실패를 확인했다. 이후 기존 입력 계약에 맞춘 pattern만 수정했다.
5. 2026-12-06 10:51 UTC 전체 `KOSTOLANY_DB_TEST_APPROVED=false TESTCONTAINERS_RYUK_DISABLED=true ./gradlew --no-daemon check bootJar --continue`: formatCheck·test45/45·koreanDocCheck2/2·architectureTest3/3·bootJar 성공. DB8시험은 모두 `Dedicated Docker database test approval required`에서 실패했고 **DB/컨테이너 실행0, skip0, 전체check 실패(exit1)**다. Docker 승인 없이 시작하거나 DB 검사를 생략해 전체 성공으로 만들지 않는 것을 확인했다.
6. 위 실행 뒤 B06의 parameter/primitive 반례를 보강한46시험 중1건이 실패하여 B07의 축약 UUID 재변환을 발견했다. 401/400 같은 다른 오류에 가려진 시험을 통과 근거로 유지하지 않았다. 실제6.2.19 TypeConverterDelegate 소스를 확인하고 등록한 앱 요청의 custom editor로 보완했다. 최종 빠른 검사 결과는 아래 최신 결과에 기록한다. DB8시험의 미실행 판정은 변경하지 않는다.

최신 결과는 test XML·`build/reports/verification/*-inputs.sha256`·UTC 기록·`build/reports/contracts/openapi-result.json`과 연결한다. 이 build 산출물은 Git에 넣지 않는다. 기존 통합 validation 결과 JSON·서비스6/일반PG 실행 근거는 덮어쓰지 않았다. 기존 OpenAPI 정적 검사기의 결과 쓰기만 이번 build 경로로 제한하고 실행일은 실제 UTC로 기록했다.

**최종 빠른 검사: 2026-12-06 11:00 UTC(20:00 KST), BUILD SUCCESSFUL.** B07 수정 뒤 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test bootJar --continue`를 실행했다. `test`46/46, `koreanDocCheck`2/2, `architectureTest`3/3이며 실패/skip은0이다. formatCheck·bootJar도 성공했다. 세 시험군 입력 manifest는 각각50파일이며 최종 파일과 SHA-256 불일치0이다. 이 명령은 DB 시험을 포함하지 않으므로 이전 전체check의 미완료를 해소하지 않는다.

- OpenAPI 정적 검사:115 operations·279예시·256부정 사례·12,263 assertions 통과, 실제 실행 시각 `2026-12-06T11:00:45.521Z`. 대상 SHA-256 `4c2ab5f4d79ab68f4cce2647ae468aa116a768ca99f76af4510a90118939ccae`.
- 기존 양방향 추적/참조 검사:80요구·73테이블·115API·305요구/API 연결·원본63/기존 검토15해시·69문서·10,485링크/앵커 오류0. 새 BE/구현 기록2문서의 추가 로컬 링크4개도 오류0이다. 구조 검사이며 전체 내용 재검토나 실행 검증을 대체하지 않는다.
- 최신 실행 jar의 제품 패키지 class38개, 테스트 fixture 유출0. SHA-256 `5f9182f7bac2e0765b77efe72c1e0c1c19fdf977567e8ceef587f2ac9d0aa70c`. 제품 Controller/Entity0을 별도로 확인했다.
- 최신 시험 HTTP `127.0.0.1:63991`, JWKS `127.0.0.1:63990`은 시험 프로세스 수명만 사용했다. 기존 앱/서버를 종료하지 않았다. DB 컨테이너·Supabase CLI·실제 프로젝트 접속은 실행0이다.
- 착수 tracked 해시와 대조해 기존 변경은 의도한 문서·OpenAPI·검사기7파일뿐이다. FE/Web/medium·원본 DDL4파일·기존 검증 결과 JSON은 변경0, HEAD는 착수 커밋과 같다. 새 BE 정식 파일44개와 이 기록만 추가했으며 build/cache는 Git 대상에서 제외했다.

최종 연결 판정은 설정→안전한 시작/실패→실제 시험 서명/요청 문맥→입력/오류/헤더→문맥 정리까지 확인이다. application proxy→runtime JDBC/JPA→실제 commit/rollback·권한→migration 실패/재실행은 작성·컴파일된 시험만 있고 실행 근거가 없다. 이 구간이 끝날 때까지 첫 묶음은 **부분 완료·환경 승인 대기**로 유지한다.

### 공식 확인 — 2026-12-06

| 출처 | 적용·선택 이유 | 한계 |
| --- | --- | --- |
| [Boot3.5 system requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html), [Kotlin 지원](https://docs.spring.io/spring-boot/3.5/reference/features/kotlin.html), [Kotlin Gradle 호환](https://kotlinlang.org/docs/gradle-configure-project.html) | JDK21·Gradle8.14·Kotlin2.2.21 조합, proxy/JSON module | 빌드/HTTP 시험 근거이며 실제 Hibernate DB 동작은 대기 |
| [Security6.5 JWT](https://docs.spring.io/spring-security/reference/6.5/servlet/oauth2/resource-server/jwt.html), [Supabase JWT](https://supabase.com/docs/guides/auth/jwts) | 고정 JWKS·issuer/audience·알고리즘·키 교체, 신원과 앱 권한 분리 | 실제 프로젝트 signing key/issuer/audience 미확인. 최신7.2 문서를6.5 실행 증거로 사용하지 않음 |
| [Spring6.2.19 Transactional](https://docs.spring.io/spring-framework/docs/6.2.19/javadoc-api/org/springframework/transaction/annotation/Transactional.html) | 기본 RuntimeException/Error, checked는 명시 rollbackFor, thread-bound 경계 | 실제 Spring DB transaction은 환경 준비 뒤 확인 |
| [Spring6.2.19 TypeConverterDelegate 원본](https://raw.githubusercontent.com/spring-projects/spring-framework/v6.2.19/spring-beans/src/main/java/org/springframework/beans/TypeConverterDelegate.java) | ConversionService 실패 후 기본 editor fallback을 직접 확인하여 B07의 custom editor 경계를 선택 | 실제 HTTP 실패/정상 재검증과 연결. 단순 converter 등록만으로 입력 거절 완료로 판단하지 않음 |
| [Flyway executeInTransaction](https://documentation.red-gate.com/flyway/reference/configuration/flyway-namespace/flyway-execute-in-transaction-setting) | runner 소유 transaction으로 외곽 BEGIN/COMMIT만 제거 | 실제 PostgreSQL 실패/history 원자성 시험 대기 |
| [Supabase DB 연결](https://supabase.com/docs/guides/database/connecting-to-postgres) | direct 기본·session/transaction pooler 차이와 최소 권한/접속 증거 분리 | 실제 project/TLS/pooler 설정을 확인한 것으로 표현하지 않음 |
| [Supabase 로컬 CLI](https://supabase.com/docs/guides/local-development/cli/getting-started), [공식 npm package metadata](https://registry.npmjs.org/supabase/latest) | CLI3.5.0 로컬 설치 준비 계획, 기존 Docker 우선 | 설치/시작 승인 대기. CLI3 설정·노출 범위 실제 확인 전 실행하지 않음 |
| [PostgreSQL Docker tag metadata](https://hub.docker.com/v2/namespaces/library/repositories/postgres/tags/17.12-bookworm) | 고정17.12-bookworm·arm64 metadata 직접 확인 | image pull/실행 version/encoding 확인은 대기 |

공식 자료는 기술 계약에만 사용했다. 현재 공식 Medium 동작으로 로컬 FE/medium의 기능을 바꾸지 않았다.

### 남은 조건과 다음 순서

| 판정 구분 | 이번 상태 |
| --- | --- |
| 코드·시험 작성 | 공통 기반과 DB 시험 작성. 실제 업무 API/Entity0 |
| 정적·단위·실제 Spring HTTP/JWT | 실행 근거 있음. 실제 Spring 애플리케이션을 쓴 HTTP와 DB transaction은 구분 |
| 일반 PostgreSQL | 과거17.12 근거 유지, 이번 적용·제약·권한·경합 실행0 |
| 실제 Spring + DB | 미실행. DB 시험 컴파일이나 @Transactional 존재를 실행 성공으로 세지 않음 |
| 격리/실제 Supabase | 모두 이번 미실행. Auth/Storage·Data API·RLS·실제 관리 객체·TLS/pooler 확인 필요 |
| 서비스5/6·조건부 | 상세135/135·검토126/135·조건부9행/6사안 유지. 서비스6 문서 조건부 인계 유지 |
| 서비스7 | 첫 묶음 진행 중. DB 실행 및 전체check 성공 전 첫 묶음 완료로 표시하지 않음 |

CA-P03·MM-P01·MM-U01·NS-U01·NS-U02·NS-U03은 해결0/유지6사안이다. CA-F17/MM-F15는 같은 CA-P03이며9행 집계는 그대로다. 공통 JWT/SQL 시험으로 Unsplash 사용 조건·15음성/긴 본문·스토어 상품·알림 편성/일정·실측/중복·보존/복구를 완료하지 않는다.

바로 필요한 사용자 준비는 **위 전용 로컬 환경 준비 승인**뿐이다. 비밀키/토큰/DB 비밀번호를 대화에 보내지 않는다. 승인 후 Docker 동작/충돌/loopback·PG17/UTF8를 확인하고 일반PG8시험→실패 보완→깨끗한 재현→격리 Supabase 관리 객체/role 적용 차이를 검증한다. Docker helper 실패 시 시스템 수리로 확대하지 않고 범위를 보고한다.

다음 후보는 **계정/bootstrap·프로필·설정의 기능별 구현**이다. 현재는 시작하지 않는다. 선행 조건은 기반 DB 실행·필수check, 실제/격리 Supabase 접속·관리 Auth FK/역할·signing key 종류/공개 설정 근거다. 승인 범위는 ACC-001~010과 직접 연결된 프로필/설정 계약을 요구 ID로 나누어 정한다. bootstrap 원자성/동시 unique·같은 결과 재조회·Auth 성공/DB 실패 분리, 본인/타인 권한과 현재 계정 상태, expectedVersion/operationId·응답 유실·설정의 저장 단위를 수용 조건으로 둔다. 실제 OAuth/OTP·FE 교체·기기 복귀까지 포함하려면 그 실행 범위를 별도로 명시한다. 기존 FE timeout2건은 그때 관련 Auth/프로필 묶음·개별 실행 차이를 다시 진단한다.

<a id="service7-foundation-recheck-20261206"></a>

## 서비스7 첫 묶음 추가 재검토 — 2026-12-06

### 범위와 기존 작업 보존

이번 재검토도 HEAD `b307c4ae61d6c4668eed42f615e54359e1a5b991`에서 시작했다. 앞선 미커밋 BE/문서 변경 전체를 기준으로 별도1436파일 SHA-256을 확보했다. 이 검토의 수정은 BE 코드·시험·빌드/README와 이 기록, QLT-LOOP-001에 따른 [후속 색인](FE_MEDIUM_PARITY_BACKLOG.md#service-followups)의 연결1문단이다. 이전7개 tracked 변경·FE/Web/medium·통합 DDL/OpenAPI·과거 검토 JSON을 다시 수정하지 않는다. 다른 터미널 변경의 정리/되돌림·커밋·환경 시작은 없다.

실제 대조는 전체 main Kotlin 설정·Security/MVC/JSON·DB/migration 코드, HTTP/configuration/transaction/migration/architecture/KDoc 시험, Gradle gate, ACCOUNT 공통 전송·Auth 경계, OpenAPI Error/Time/UUID, 원본000~030과 validate_database.sql이다. BE-KT-001~003·BE-DOC-001·BE-ARCH·API-SEC·DB/SB 역할 경계·QLT-TEST-001/002·QLT-GATE-001·QLT-LOOP-001을 적용했다. FE 화면이나80개 업무 설계를 새로 검토한 것으로 확대하지 않는다.

### 발견·수정·검증 연결

| ID | 수정 전 문제와 직접 근거 | 수정·대안·영향·검증 |
| --- | --- | --- |
| S7-R01 | `application/json;charset=ISO-8859-1` 요청을200으로 수용하며 UTF8 원문이 다른 문자로 바뀜. ACCOUNT의 UTF8 전송·원문 보존과 충돌 | RequestBodyLimitFilter에서 정확한 JSON media type/UTF8 확인. charset 무시 후 해석하는 대안 대신415 거절. 실제 HTTP 정상 UTF8·비UTF8·미지 charset·wildcard 반례. 제품 문자열 제한은 변경 없음 |
| S7-R02 | HandlerMethodValidationException을 모두400으로 변환해 서버 반환값 제약 실패를 입력 오류로 숨김 | ApiExceptionHandler에서 `isForReturnValue`로500/입력400 구분. 반환0에 `@Min(1)`을 둔 test 전용 경로로 수정 전400 재현, 수정 후500 확인. application 오류·422/502·정상 자원 실패 분류 유지 |
| S7-R03 | 고정 JWKS를 설정해도 기본 HTTP factory가302를 따라 다른 경로에서 받은 키로200 인증 | FixedJwksRequestFactory에서 redirect만 끄고 기존 timeout/TLS 유지. redirect503·다른 목적지 호출0을 실제 loopback HTTP로 검증. 자동 추적 대신 신뢰한 최종 주소를 환경 근거로 명시하는 선택이며 실제 공급자 주소 확인은 대기 |
| S7-R04 | Instant.parse가24시 입력을 다음 날로, 윤초를 다른 초로 보정할 수 있음. serializer는 네 자리 연도 밖 시각도 출력 가능 | 기존 밀리초 UTC 형식으로 round-trip 비교, 응답 연도/정밀도 검사. 조용한 보정/잘라내기 대신 입력400·서버 값500. 실제 HTTP24시·윤초·연도 초과·마이크로초 반례. Time 스키마·DB 정밀도는 그대로 |
| S7-R05 | URI 파서가0/65536 포트를 받아 시작 검증을 통과. migration 모드 오타는 false로 조용히 변환되고 CA 디렉터리도 readable이면 허용 | Auth/JDBC 명시 포트1~65535, MIGRATION_LOCAL 미지정/false/true만 허용, CA regular/readable 파일 검사. 포트 반례는 수정 전 실패 확인. 설정 이름만 포함하는 오류·기존 정상값 회귀. 제품 정책·인증 방식 변경 없음 |
| S7-R06 | 로컬 host 확인이 container.start 뒤여서 원격 Docker에 먼저 자원을 만들 수 있음. 라이브러리는 사용자 홈에 선택 전략을 자동 저장할 수 있음 | 명시된 Unix socket을 탐색 전에 검사하고 선택 transport/loopback을 start 전에 대조. Test JVM user.home/DOCKER_CONFIG를 build/tmp에 격리. DB task UP-TO-DATE 재사용 금지. 메모리 callback 반례로 탐색 순서 확인; Docker 자체는 실행0. 실제 로컬 승인 socket·생성/정리는 후속 실행 확인 |
| S7-R07 | runtime 시작 SQL이 app CREATE/관련 relation owner를 확인하지만 auth/storage/history CREATE·schema/function owner는 빠짐 | DatabaseConfiguration에 관리 스키마 CREATE/owner·pg_proc owner 추가. 계정명을 블랙리스트로만 막는 대안 대신 실제 권한 확인 유지. integrationTest에 auth CREATE와 함수 owner 거절을 추가했으나 **실제 SQL/권한 결과는 미검증** |
| S7-R08 | domain 의존 검사에 Spring/Jakarta는 있으나 직접 Hibernate Session 의존 반례가 빠짐 | ArchitectureTest에서 org.hibernate 의존 금지와 해당 부정 fixture 추가. 같은 모듈 application→repository 허용 유지. 실제 bytecode/기존 순환·내부 접근 반례와 함께 검증. 모든 임의 SDK의 의미까지 자동 판정하는 검사는 아님 |
| S7-R09 | firewall이 거절한 경로가 컨테이너 error dispatch를 거치며400 대신 AUTH_REQUIRED401로 변환됨 | WebSecurityCustomizer의 RequestRejectedHandler에서 공통400을 직접 기록. 실제 HTTP 세미콜론 경로로 수정 전401 확인 후400/요청ID/cache/공개 오류 검증. firewall을 완화하거나 오류 경로를 공개하지 않음. 공급자 업무 endpoint는 여전히 미구현이며 해당 수신 계약을 완료하지 않음 |
| S7-R10 | Accept: application/xml처럼 지원하지 않는 응답 형식 요구가500 INTERNAL_ERROR로 변환됨 | HttpMediaTypeNotAcceptableException을406/NOT_ACCEPTABLE로 분리. 실제 HTTP 수정 전500 반례를 보존했다. 공통 프로토콜 거절이며 업무 오류·제품 정책을 추가하지 않는다. 실제 endpoint의 구현 명세에 공통 응답을 연결하는 후속 범위 유지 |

R01~05는 수정 전 새 반례5개가 모두 실패했다. R01은 실제 문자 손상, R02는400, R03은200, R04는다음 날200, R05는잘못된 포트의 검증 통과였다. 실패 XML은 `BE/build/reports/review-20261206/before-fix`에 보존했다. 이후 실제 Spring HTTP/configuration 재검증에서 통과했다. 인접 필터 경계를 다시 검토하며 R09의1개 반례가401로 실패한 근거도 `firewall-before-fix`에 보존하고 수정했다. R06~08은 직접 코드/공식 소스 검토로 발견했으며 DB에서 수정 전 실패를 재현한 것으로 기록하지 않는다.

R09 수정 뒤 오류 분류의 인접 HTTP 협상을 확인해 R10을 추가로 재현했다. 이 실패 XML은 `negotiation-before-fix`에 보존했다. R07은 구현과 거절 시험을 보완했지만 환경 승인 전이므로 실행 검증 대기다. 나머지 수정의 정상·부정·인접 계약 시험은 아래 최종 결과와 연결한다. 조건부6사안과 실제 사용자 기능은 이 수정으로 확정/완료 처리하지 않는다.

### 추가 공식 근거

확인일은2026-12-06이며 선택한 버전의 소스/API를 사용했다.

- [Spring6.2.19 HandlerMethodValidationException](https://docs.spring.io/spring-framework/docs/6.2.19/javadoc-api/org/springframework/web/method/annotation/HandlerMethodValidationException.html): 입력과 반환값의400/500 구분. 실제 HTTP 시험과 함께 사용했다.
- [Spring6.2.19 SimpleClientHttpRequestFactory](https://raw.githubusercontent.com/spring-projects/spring-framework/v6.2.19/spring-web/src/main/java/org/springframework/http/client/SimpleClientHttpRequestFactory.java): GET 자동 redirect 기본 동작. 신뢰한 고정 주소만 조회하는 기술 경계를 보완했다.
- [Security6.5.11 WebSecurity](https://raw.githubusercontent.com/spring-projects/spring-security/6.5.11/config/src/main/java/org/springframework/security/config/annotation/web/builders/WebSecurity.java): chain 이전 요청 거절 handler 연결. 실제 Supabase 인증이나 proxy/parser 오류 검증으로 확대하지 않는다.
- [Spring6.2.19 HttpMediaTypeNotAcceptableException](https://raw.githubusercontent.com/spring-projects/spring-framework/v6.2.19/spring-web/src/main/java/org/springframework/web/HttpMediaTypeNotAcceptableException.java): 지원하지 않는 Accept 형식의406을 확인했다. application/json 정상 소비는 기존대로 유지한다.
- [Testcontainers1.21.4 DockerClientFactory](https://raw.githubusercontent.com/testcontainers/testcontainers-java/1.21.4/core/src/main/java/org/testcontainers/DockerClientFactory.java), [ProviderStrategy](https://raw.githubusercontent.com/testcontainers/testcontainers-java/1.21.4/core/src/main/java/org/testcontainers/dockerclient/DockerClientProviderStrategy.java), [Configuration](https://raw.githubusercontent.com/testcontainers/testcontainers-java/1.21.4/core/src/main/java/org/testcontainers/utility/TestcontainersConfiguration.java): 선택 transport 조회와 사용자 설정 저장 위치를 확인했다. 실제 Docker 탐색/생성/종료는 승인 뒤 검증 대상이다.

### 최신 실행 결과와 종료 범위

최종 실행은2026-12-06 11:30 UTC(20:30 KST), 작업 위치 `BE/`, 기존 Corretto21.0.5이며 다음 명령을 사용했다. 앞선46개/55개 통과나 과거 DB 실행을 이후 수정의 실행 근거로 재사용하지 않는다.

```sh
KOSTOLANY_DB_TEST_APPROVED=false TESTCONTAINERS_RYUK_DISABLED=true ./gradlew --no-daemon check bootJar --continue
```

| 검사 | 최신 결과 |
| --- | --- |
| formatCheck·컴파일·bootJar | 성공 |
| test |56/56 통과, 실패/skip0 |
| koreanDocCheck |2/2 통과, 실패/skip0 |
| architectureTest |3/3 통과, 실패/skip0 |
| integrationTest / migrationTest / schemaCommentTest |4/4/1개 전부 승인 사전조건에서 실패. 각 실패 메시지가 `Dedicated Docker database test approval required`임을 직접 확인. DB 실행0·skip0 |
| check 전체 |exit1, 위 DB3개 task 미충족. 전체 통과로 기록하지 않음 |
| OpenAPI 정적 |12,263 assertions·279예시·256부정 사례 통과. 115 API, 실행 시각11:30:40.592 UTC |
| 검증 입력 대조 |6개 실행군 각각50파일 manifest와 최종 소스 일치, 불일치0 |
| 문서·추적·보존 |기존80요구/73테이블/115API·305연결·원본63/검토15해시·10,485링크 검사 오류0. 이번 문서/후속 색인 링크7개 오류0, diff 공백 오류0. 재검토 변경17파일 외 기존 작업 해시 불변 |

R01~05 수정 뒤 정상/부정 시험 통과 → 인접 firewall 검토 중 R09 발견/수정 → 응답 협상 검토 중 R10 발견/수정 → 위 최종 검사/별도 소스·계약 대조 순서로 마쳤다. 새 결함을 발견했을 때만 관련 검사와 최종 집계를 갱신했다. 실패 XML3묶음과 최신 `final-summary.json`은 build/reports/review-20261206에 두며 Git에 포함하지 않는다. Gradle의 불필요한 Kotlin plugin 설정 검사 SKIPPED와 JUnit 시험 skip은 구분하며 필수 DB 검사를 skip하지 않았다.

최신 jar SHA-256은 `4fff1952c0d82f18cd42fc750744d1aa04a8344f3f63f377cb5763293ad0283b`, 제품 패키지 class39개·test fixture 유출0이다. 제품 Controller/Entity는 여전히0개다. OpenAPI SHA-256은 이전과 같은 `4c2ab5f4d79ab68f4cce2647ae468aa116a768ca99f76af4510a90118939ccae`다.

마지막 시험의 loopback JWKS64647·HTTP64648 포트는 종료 후 listener0을 확인했다. 실제 사용자 홈의 Docker/Testcontainers 설정은 전후 해시가 같고 Docker socket도 준비되지 않은 상태다. 컨테이너·Supabase CLI·실제 DB/공급자 접속·환경 시작은0이다. 운영/공유 DB나 기존 다른 프로세스를 사용/정리하지 않았다.

이번에 확인 가능한 코드·HTTP·설정·검사기 범위의 최종 재검토에서는 추가 결함을 찾지 못했다. 다만 **R07의 실제 권한 거절, Spring commit/rollback·경합·migration 복구, R06의 실제 Docker 생성/종료, Supabase 호환성은 여전히 미검증**이다. 과거 일반PG17.12 근거나 이번 컴파일을 해당 수정의 실행 성공으로 재사용하지 않는다.

서비스7 첫 묶음은 부분 완료·환경 승인 대기를 유지한다. 조건부9행·6사안은 변경0이며 계정/bootstrap·프로필·설정의 다음 묶음을 시작하지 않았다. 먼저 승인한 로컬 socket·전용 DB 환경에서9개 DB 시험과 전체check를 실행하고, 발견 사항/깨끗한 재현/격리 Supabase 차이를 확인해야 한다. 환경 준비 승인은 앞선 요청의8절에 따라 대기하며 이번 재검토 요청을 환경 변경 승인으로 해석하지 않는다.


<a id="service7-database-execution-20261206"></a>

## 서비스7 C/D 실제 DB 실행·재검토 — 2026-12-06

### 기준·범위·실제 환경

인계/실제 착수 HEAD는 `a7fb1f079f699c26f652d20be56a838a2ee98824`, 시작 작업 트리는 깨끗했다. 착수1436개 tracked 파일의 SHA-256을 보관하고 편집 직전 대상과 비교했다. 이번 범위는 기존 공통 기반의 C DB 실행과 D 검사/인계다. 제품 업무 Controller/Entity·FE/Web/medium·원본 DDL/OpenAPI·관리 정책을 새로 구현하거나 바꾸지 않는다. 아래 결과는 앞선 b307c4a 기준 미실행 기록을 대체하는 **새 실행 근거**이며 과거 기록 자체는 보존한다.

기존 범위/서비스10단계, COMMON ENGINEERING_RULES·API_CONTRACT·QUALITY_AND_WORKFLOW·IMPLEMENTATION_STATUS, BACKEND README·KOTLIN_SPRING·TRANSACTION·CONTENT_PIPELINE의 외부 효과 경계, DB README·SUPABASE_SETUP, ACCOUNT 공통 계약, 통합000~030/validate_database.sql·OpenAPI·서비스5/6 및 본 구현 기록을 직접 소비했다. 상위80개 요구와 FE 화면 전체의 재검토는 이번 범위가 아니다. 충돌은 제품 동작이 아니라 시험 연결 URL·환경 바인딩·검증 강도에서 발견됐다.

| 구분 | 실제 환경과 확인 범위 |
| --- | --- |
| 빌드 | macOS arm64, 기존 Corretto21.0.5, Wrapper8.14.3, Kotlin2.2.21, Boot3.5.16, Hibernate6.6.53.Final, Flyway11.7.2, JDBC42.7.11, Testcontainers1.21.4. 전역 설치/교체 없음 |
| Docker | Desktop4.49.0 / Engine28.5.1 Linux arm64, `unix:///Users/jaegeunsong/.docker/run/docker.sock`. 초기 helper 오류 뒤 사용자가 Desktop을 열어 엔진 응답 복구. helper/보안/시스템 서비스를 수정하지 않음 |
| 일반 PostgreSQL | `postgres:17.12-bookworm`, digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`, PG17.12/UTF8. 매 시험 신규 컨테이너·`kostolany_integration_stage7`, 127.0.0.1 임시 포트. 실제 ID/포트는 XML stdout에 기록 |
| 격리 Supabase | 공식 CLI3.5.0, `BE/build/tools/supabase-3.5.0/supabase`; 프로젝트 `kostolany-stage7`, `BE/build/supabase-stage7/supabase/config.jsonc`. DB 이미지 `public.ecr.aws/supabase/postgres:17.12.0.006`, digest `sha256:1fe65f6411963e7aee04b9bbf4dbec784879cf179e447ca54b040454bb01e6a7` |
| Supabase 관리 객체 | DB `postgres`, PG17.12/UTF8. auth/storage schema owner는 supabase_admin, auth.users owner는 supabase_auth_admin, storage.objects owner는 supabase_storage_admin. 실제 관리 객체를 앱 migration이 재생성하지 않음 |
| 연결·역할 | 일반PG bootstrap fixture_admin, 로컬Supabase bootstrap supabase_admin(컨테이너 내부 psql), migration foundation_migration, runtime foundation_runtime. migration history는 app_migrations. 임시 역할 비밀은 메모리/SQL stdin으로만 전달 |
| 포트·서비스 | 최종 DB127.0.0.1:55432, Kong127.0.0.1:55431. Auth/PostgREST/Storage는 내부 네트워크. Studio·메일·Realtime·Edge·analytics·pooler는 시험에 불필요해 시작 제외. Auth/Storage 관리 서비스·정책을 제거하지 않음 |

CLI archive SHA-256은 `cb2a3640d496c20ad376b4a7bae709c228ef22d95bd6860c9c250f0dd35ba282`이며 release checksum과 대조했다. CLI 설정/캐시는 build/tmp로 격리했다. Test JVM의 설정 저장도 기존 build/tmp/<task>/testcontainers-home 안으로 제한했다. 실제 사용자 홈의 Docker/Testcontainers 설정을 변경하지 않았다.

작업 도중 기존 Docker 이미지/볼륨이 사라져 해당 실행만 중단했다. 사용자가 “전부 삭제했어 내가”라고 확인한 뒤 승인된 시험 자원만 다시 준비했다. 착수 당시 다른 프로젝트의 볼륨3개가 있었으나 **사용자가 삭제한 이후 보존되어 있다고 주장하지 않는다**. 이 작업이 전체 삭제·초기화·복원 명령을 실행한 것은 아니다.

### 발견·수정과 선택 근거

| ID / 분류 | 발견과 직접 근거 | 수정·대안·영향 |
| --- | --- | --- |
| S7-C01 / fixture 오류 | Testcontainers1.21.4의 getJdbcUrl이 붙이는 loggerLevel=OFF를 제품의 엄격한 JDBC query 검증이 거절. 최초 DB9시험 모두 migration 전에 실패 | 검증한 컨테이너의 loopback/매핑 포트/전용 DB로 시험 JDBC URL을 구성. 제품 URL 허용 목록을 넓히는 대안은 불필요하므로 채택하지 않음. ConfigurationTest에 loggerLevel 거절 유지, 일반PG 실제 실행으로 재확인 |
| S7-C02 / 검사 강도 | migration 거절을 포괄적인 예외만으로 검사하면 다른 원인도 통과 가능 | FlywayException·P0001/42P07·checksum mismatch·cleanDisabled를 각각 확인. 기존 app 데이터7 보존, 실패 파일 rollback/V1 history 보존도 함께 관측. 계약/기대값 완화 없음 |
| S7-C03 / 동시성 근거 | UNIQUE 경합과 달리 version 경합의 독립 backend PID 근거가 없었음 | version 시험도 barrier 내부에서 PID를 수집하고 서로 다른2개 연결·영향 행0/1·최종version2를 확인. 순차 시험으로 대체하지 않음 |
| S7-C04 / 로컬 환경 노출 | 전용 bridge의 default host binding 옵션을 줬어도 CLI3.5.0의 `-p host:container`가 실제 Desktop에서0.0.0.0/[::] 바인딩됨 | 해당 전용DB를 즉시 정지해 첫 bootstrap 실패로 기록. 이후 `BE/validation/docker`를 **해당 CLI 명령의 PATH에만** 넣어55431~55439를 명시적127.0.0.1로 변환. 실제 inspect로 DB/Kong 바인딩 확인. 시스템/홈 설정 변경 대안은 사용하지 않음. 최초 짧은 wildcard 바인딩을 처음부터 loopback이었다고 숨기지 않음 |
| S7-C05 / 검증 범위 | 합성 auth.users만으로 실제 Supabase 관리 소유권/FK/권한 차이는 확인 불가 | 별도 supabaseTest에서 고정 프로젝트·이미지·workdir label·네트워크·포트·새 앱 스키마 여부를 검사한 뒤 실제 관리 객체와 Spring 시험 구성 재사용. 제품 경로/임의 원격URL 우회 추가 없음 |

C05 작성 중 Docker inspect labels의 Kotlin nullable map 접근 컴파일 실패1회가 있었다. checkNotNull로 누락도 실행 전 거절하게 보완했다. 실패 시 DB 시험이 실행됐다고 기록하지 않는다. S7-B01~07·S7-R01~10·S6-R01~06과 원본 계약은 유지한다.

### 공식 기술 근거

확인일2026-12-06. 사용자 재현 기준을 바꾸는 Medium 최신 기능 조사는 필요하지 않았다.

- [Testcontainers1.21.4 PostgreSQLContainer](https://raw.githubusercontent.com/testcontainers/testcontainers-java/1.21.4/modules/postgresql/src/main/java/org/testcontainers/containers/PostgreSQLContainer.java): loggerLevel URL 추가를 확인했다. 애플리케이션 허용 정책과 fixture 변환의 근거다.
- [Supabase CLI3.5.0 릴리스](https://github.com/supabase/cli/releases/tag/v3.5.0), [로컬 실행](https://supabase.com/docs/guides/local-development/cli/getting-started), [CLI 설정](https://supabase.com/docs/guides/local-development/cli/config): 고정 바이너리/설정과 전용 로컬 환경만 사용했다. 원격 프로젝트 상태의 근거가 아니다.
- [CLI3.5.0 포트 생성 소스](https://raw.githubusercontent.com/supabase/cli/v3.5.0/apps/cli/src/command-internal/db-bootstrap/docker-create-args.ts), [Docker bridge 기본 바인딩](https://docs.docker.com/engine/network/drivers/bridge/): 실제 CLI 포트 인자와 확인된 엔진 바인딩을 대조했다. bridge 옵션만으로 이 Desktop 환경에서 loopback을 보장할 수 없었으므로 명시적 IP와 inspect를 사용했다.

### 실행 결과·실패 이력·검사 한계

최종 명령은 `BE/`에서 기존 JDK21을 명령별 JAVA_HOME으로 선택하고 아래처럼 실행했다. 실제 socket을 확인한 뒤 승인 플래그를 지정했다.

```sh
DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true ./gradlew --no-daemon check supabaseTest bootJar --continue
```

| 검사 | 이번 최종 결과 / 직접 근거 |
| --- | --- |
| formatCheck / 컴파일 | 성공. 새 Kotlin 시험 코드 포함 |
| localEnvironmentGuardTest | 포트 변환 정상3·거절12, Python AST 선언 주석과 누락/공백/영문 반례 성공. 알려진 CLI3.5.0 호출의 포트 제한이며 임의 Docker 명령 전체를 샌드박스하는 도구가 아님 |
| test |56/56. 설정·HTTP/JWT·MDC·원본 migration 동등성·OpenAPI 회귀 |
| koreanDocCheck / architectureTest |2/2·3/3. 실제 PSI/bytecode 및 위반 fixture 검사 |
| integrationTest |4/4. 일반PG 실제 권한·S7-R07 거절 원인·Spring proxy/JPA+JDBC 원자성·독립 연결 UNIQUE/version 경합 |
| migrationTest |4/4. 신규000→030/재실행0·원본 validate_database.sql·기존app 거절/데이터 보존·중간V2 실패와V1 history 보존/보완 재실행3·checksum 변경 거절/cleanDisabled |
| schemaCommentTest |1/1.73테이블·831컬럼의 실제 catalog 주석과 null/빈/영문/여러 줄 반례·rollback 복원 |
| supabaseTest |1/1. 관리 스키마/테이블 소유권·실제Auth FK·73/831·migration4/재실행0·runtime DML/함수/권한 거절·실제 Spring commit/5종류 rollback·합성Auth행 제거 |
| check / bootJar |exit0, BUILD SUCCESSFUL 1m20s. 모든 필수 gate 실행. bootJar는 제품 소스/자원 불변으로 UP-TO-DATE이며 산출물 해시·내용을 별도 대조 |
| 총계 |JUnit71/71, 실패0·오류0·skip0. Gradle Kotlin plugin 설정 검사 SKIPPED/Java NO-SOURCE는 JUnit skip이나 필수DB 생략과 다름 |
| OpenAPI |13:19:16.632 UTC 실제 재실행,115연산·12,263 assertions·279예시·256부정 사례 성공. 실제115업무 HTTP 구현 검증이 아님 |
| 입력/패키지 |7개 Test 실행군 각각52파일 SHA-256 manifest와 최종 소스 일치, 불일치0. manifest SHA `c5cd9b62a7cbcbb36604b73c7acb5b6678f14c52fbf9934e604cc3a8183d0415`. jar `4fff1952c0d82f18cd42fc750744d1aa04a8344f3f63f377cb5763293ad0283b`, 제품class39·test fixture 유출0 |

최종 JUnit 시작 범위는2026-12-06 13:19:14~13:20:09 UTC(22:19~22:20 KST)다. 일반PG9시험은 매번 새 전용 컨테이너에서 실행됐고 최종 임시 포트는55018~55026이었다. 로컬Supabase는13:20:09 UTC에 별도로 실행했다. 각 test-case·시각·ID·포트·최종 상태는 `BE/build/test-results/<task>/TEST-*.xml`, 실행 입력은 `build/reports/verification/`, 이번 보존 결과는 `build/reports/db-execution-20261206/final-result.json`과 `final-test-results/`, `final-verification/`에 있다. 이 산출물은 Git 제외다.

실패/재실행은 합치지 않는다.

1. 최초 승인 후 DB9시험은 C01 URL 오류로 모두 실패(exit1), 실제 migration0. 실패 XML은 first-db-failure에 보존했다.
2. 사용자의 Docker 전체 삭제를 감지해 두 번째 DB 실행과 CLI 준비를 중단(exit130). 중단을 검증 성공으로 세지 않는다. 사용자 확인 뒤 다시 준비했다.
3. 첫 Supabase bootstrap은 wildcard 바인딩 발견으로 해당 컨테이너를 정지했고 DbSetupError/exit1이었다. 승인 범위의 loopback 변환 후 start가 성공했다. 최초 외부 바인딩 시간에는 제품 데이터/시험을 투입하지 않았다.
4. 수정 후 일반PG9시험은 third-db-run에서 성공했다. 독립 설정/소스 검사도 성공했으나 최종 변경의 근거는 위 전체 실행이다.
5. 새 Supabase 시험 labels nullable 접근으로 첫 전체 명령 compileTestKotlin 실패(exit1). 보완 후 최종 전체 명령 exit0이다. 변경/실패 원인이 없는데 같은 전체 검사를 반복하지 않았다.

일반PG에서는 원본 validate_database.sql을 **변경 없이** Unix socket으로 실행했다. 이 SQL의 DB 이름 guard는 kostolany_integration_* 전용이므로 DB명이 postgres인 Supabase에 guard를 완화해 실행하지 않았다. Supabase는 위 별도 assertion 범위만 확인했다. 일반PG의 과거1,764 assertions/5경합/26테이블 기록을 이번 Spring9시험이나 Supabase1시험의 검증 수로 합치지 않는다.

Supabase 합성 Auth 행1개는 전용 로컬DB bootstrap SQL로만 준비했다. Auth API 발급/로그인 성공이 아니며 시험 뒤 해당UUID만 삭제했다. 최종 auth.users/storage.objects/app.app_user는 각각0행, 시험전용 foundation_fixture.probe는 성공commit2행이다. 앱 테이블·인덱스 등 catalog 객체 및 함수7개 소유자는 foundation_migration, 두 역할의 고권한 flag/role membership은 모두0이었다. 관리 auth/storage 소유자는 전후 그대로다. runtime으로 JDBC를 연결하는 것이 사용자JWT 신원을 DB에 자동 전달하지 않는다.

### 규칙 적용·재검토·인계 판정

| 규칙 | 구현/실제 검증 근거 | 한계·다음 소비 |
| --- | --- | --- |
| BE-DOC-001·BE-KT·BE-ARCH | 새 시험/공유 fixture의 KDoc, PSI2·아키텍처3·포맷 및 Python AST 보조 검사 | 업무 모듈은 미구현. 다음 기능의 계층/소유권도 다시 검사 |
| BE-TX-001/003/004 | transactionFixtureContext→실제 Spring proxy→같은 JPA/JDBC 연결·독립 관측. RuntimeException/Error/checked·flush23505·commit23503 rollback | 시험전용 service의 근거다. 계정/발행/결제 transaction이나 실제 사용자별 권한 완료가 아님 |
| DB-MIG-001·DB-DOC-001·DB-SCHEMA-001 | 원본000~030/생성물 동등성·Flyway history/checksum/실패복구·catalog/주석 | 기존 데이터 업그레이드는 비지원. 적용한 migration을 덮어쓰지 않음 |
| SB-DB-001·SB-CONFIG-001 | 실제 로컬 관리객체 소유권·Auth FK·role 분리·고정loopback 검사 | 원격 프로젝트 Data API/RLS/Storage·Auth 설정·TLS/pooler/연결 예산은 미검증 |
| QLT-TEST-001/002·QLT-GATE-001 | 필수8task+별도supabaseTest·반례·52파일 manifest·71시험·실제 겹친 연결과worker종료 | supabaseTest는 새 전용 프로젝트 사전조건을 요구하며 check에 자동 포함하지 않음. 이번 완료 명령에는 명시 포함 |
| QLT-LOOP-001·QLT-DONE-001 | C01~05 원인→수정→실제 재실행→별도 코드/결과/소유권 대조와 후속 색인 연결 | FE/기기/공급자·실제 업무 흐름은 다음 기능별 수용 조건 |

최종 별도 검토는 변경된 fixture/검사기 → 제품 URL/역할/transaction 계약, 제품 계약 → 실제 실패 원인/저장 관측, 새Supabase 환경 → 관리객체/권한/입력 hash 방향으로 대조했다. 다른 원인의 예외를 기대한 거절로 세지 않았고, version 경합도 독립backend PID를 확인했다. 현재 확인 범위에서 추가 수정할 결함은 발견하지 못했다. 제품 main 코드·DDL·OpenAPI·FE/Web/medium의 변경은0이며 사용자 화면·운영 정책을 바꾸지 않았다. 이전 FE timeout2건 및 변경 없는 재실행 이력은 해결했다고 판정하지 않는다.

| 완료 구분 | 최신 판정 |
| --- | --- |
| 공통 코드·정적/단위/실제HTTP | 작성·이번 회귀 통과 |
| 일반PostgreSQL·실제Spring↔PG | 이번 신규 적용·제약·권한·경합·commit/rollback·migration 복구 실행 완료 |
| 격리Supabase | 위 고정 로컬17.12의 실제 관리객체/역할·Auth FK·신규migration·runtime Spring 범위 완료 |
| 실제Supabase 프로젝트·배포/기기/공급자 | 미검증. 로컬호환성 결과를 프로젝트 전체 성공으로 확대하지 않음 |
| 서비스7 첫 묶음A~D | 승인된 공통 기반과 로컬 실행 검증 범위 완료. 서비스7 전체/업무 기능 완료는 아님 |
| 서비스5/6·조건부 | 작성135/135·계약126/135·조건부9행/6사안 유지, 해결0. CA-F17/MM-F15는 같은CA-P03 |

CA-P03·MM-P01·MM-U01·NS-U01·NS-U02·NS-U03의 실제 외부사진 조건·음성/긴본문·상품·알림편성·실측·보존/복구는 이번 DB기반 시험으로 해소하지 않는다.

다음 후보는 **계정/bootstrap·프로필·설정 구현**이며 이번에는 시작하지 않았다. 확정 계약의 로컬 구현은 진행할 수 있다. ACC-001~010과 프로필/설정의 실제 승인 범위를 기능별로 정하고, bootstrap 원자성/동시 동일Auth 신원·결과 재조회, Auth 신원과 AppUser/현재계정 상태 구분, 본인/타인 권한, 설정의 확정 단위·version충돌·응답 유실, 삭제/철회 수명을 시험한다. 실제 로그인·FE mock 교체·기기 복귀는 별도 범위다.

사용자가 준비할 것은 실제 연동 직전에 사용할 **개발용 Supabase 프로젝트의 공개 URL·signing key 종류/issuer/audience/JWKS·PG버전/접속 방식·migration/runtime 역할 계획**이다. 비밀값은 대화/문서에 보내지 않고 승인한 환경으로 주입한다. Storage 정책·업로드는 파일 기능 전, 스토어/음성/발송 자료는 각 조건부 기능 전, 배포 TLS/pooler/연결 예산과 실제 Data API 노출 확인은 원격 연결/배포 전에 필요하다. 지금 일반 계정 기능 코드를 작성하기 위해 운영 계정/실제 구매 자료까지 먼저 요구하지 않는다.


### 자원 종료·최종 보존 확인

13:21:44 UTC에 `supabase stop --workdir BE/build/supabase-stage7 --project-id kostolany-stage7`가 exit0/backup=true로 완료됐다.13:25:11 UTC 최종 확인에서 실행/잔존 컨테이너0,55431/55432 listener0이며 Docker Engine28.5.1은 계속 응답했다. 일반PG 시험은 각자 생성한 컨테이너만 종료했다.

전용 named volume `supabase_db_kostolany-stage7`·`supabase_storage_kostolany-stage7`과 연결 컨테이너0인 `kostolany-stage7-local` network를 보존했다. Docker VM 내부 데이터 위치는 각각 `/var/lib/docker/volumes/<volume-name>/_data`다. 도구/설정/이미지 cache/검증 결과도 재현을 위해 보존하며 Git에는 포함하지 않는다. 전용 자원의 재사용·별도 승인 후 이름별 정리 절차는 [BE 안내](../BE/README.md#local-supabase-stage7)에 있다. 전체 prune/reset·Docker 종료는 하지 않았다.

실제 홈 Docker config SHA-256은 착수/종료 모두 `7b2ec346b548b5bdf0bcd95923e800fe50ac50f0b2678e874fc18124ac5b22b6`, 홈 `.testcontainers.properties`는 양쪽 모두 없었다. 기존 다른 프로젝트 network를 건드리지 않았다. 사용자가 직접 삭제한 기존 볼륨은 복원하거나 이 작업의 보존 성과로 표시하지 않는다.

최종 보존 대조는 tracked14파일과 새 검증 소스2개만 이번 변경임을 확인했다. FE/Web/medium·제품 main·DDL/OpenAPI·기존 validation 결과는 착수 해시와 같고 커밋/push는 수행하지 않았다. 문서 링크 검사 첫 시도에서 공백을 포함한 `<...>` 경로7개를 잘못 자른 임시 검사식 오류가 있었으며 원문 링크를 변경하지 않고 파서를 보완했다. 최종1,457개 로컬 링크/앵커·diff 공백 검사와52입력×7실행군의 해시 대조가 통과했다. 문서 링크 존재 검사를 업무 계약 검증으로 확대하지 않는다.


<a id="service7-cd-request-reconciliation-20261206"></a>

### C/D 재요청의 현재 상태·실행 근거 대조 — 2026-12-06

같은 C/D 요청을 다시 받은 뒤 실제 HEAD가 여전히 `a7fb1f079f699c26f652d20be56a838a2ee98824`임을 확인했다. 착수 시 앞선 C/D의 tracked14파일·새 소스2개 미커밋 변경이 이미 있었고 이를 보존했다. 요청에 적힌 “DB9시험 사전조건 실패·실제DB0·전체check 미통과”는 이전 상태다. 이번에는 완료 표기만 읽지 않고 소스·원본SQL·실제 XML·명령 로그·입력 해시·jar·현재 Docker 자원을 다시 대조했다.

- 7개 실행군의52파일 manifest를 현재 파일과 직접 비교해 불일치0을 확인했다. 실제 XML의 시험 이름·성공/실패/skip 수·시각도 final-result.json과 일치한다. 기록된71/71과 전체check exit0은 **13:19~13:20 UTC의 직전 실제 실행**이며 이번 새 DB 실행 수치로 바꾸지 않는다.
- 원본000~030과 생성된V1~V4의 본문·주석을 줄 단위로 별도 비교해 외곽BEGIN/COMMIT만 다름을 확인했다. PK/FK/CHECK와 서비스6 수정은 완화되지 않았다. jar 해시·제품class39·test fixture 유출0도 유지된다.
- S7-R07은 관리schema CREATE/함수소유의 별도 실패 원인을 검사하고, commit/5종류rollback은 Spring proxy와 별도 연결 관측을 사용한다. UNIQUE/version 경합은 각각 실제2개 backend PID·barrier·worker종료·최종 상태를 검사한다. migration 시험은 신규/재실행0·V2실패/V1보존·checksum/기존app거절과 보존 데이터를 각각 확인한다.
- 일반PG 합성auth.users와 로컬Supabase 실제 관리객체를 구분한 assertion·적용 역할·fixture정리 범위를 재검토했다. 신규 설치용 supabaseTest를 이미 적용된 보존 볼륨에 다시 강제하지 않았다. 보존 볼륨 삭제·초기화·새환경 시작/재설치는0이다.
- 현재 Engine28.5.1 정상응답, 컨테이너0, 전용DB/Storage 볼륨2개 보존을 재확인했다. 실제 Unix socket을 명시한 읽기 명령만 사용했다. 보조CLI의 명령별 전송 설정도 확인했으며 이번 범위에서 새 결함은 재현되지 않았다.

이번 추가 대조의 산출물은 `BE/build/reports/db-execution-recheck-20261206/evidence-reconciliation.json`이며 기존 결과/실패 이력을 덮어쓰지 않는다. 소스·DDL·시험 동작 변경이 없고 새 실패/미해결 우려가 확인되지 않아 같은 전체 검사를 반복하지 않았다. 이번 수정은 이 기존 결과 문서의 대조 기록뿐이다. 코드 검토와 입력 동일성 확인을 새PostgreSQL/Supabase 실행으로 표현하지 않는다.

승인된 첫 묶음A~D 완료 판정과 실제프로젝트/업무API/FE·기기/공급자 미검증, 조건부9행/6사안 유지 판정은 같다. 계정/bootstrap·프로필·설정은 다음 후보로만 남겼고 착수하지 않았다. 실제 개발프로젝트 URL·signing key 종류/issuer/audience/JWKS·DB접속/역할/TLS 자료는 해당 원격연동 전에 준비하며 비밀값은 승인된 주입 경로를 사용한다. 커밋/push·외부 효과는 수행하지 않았다.


<a id="service7-postcommit-review-20261206"></a>

### 공통 기반 커밋 후 추가 검토 — 2026-12-06

사용자의 로컬 커밋·추가 검토 요청에 따라 `c68c25ced29c3a962887b5d424724d2fdd662376`에 C/D 코드·시험·문서16파일을 먼저 커밋했다. build/temp/도구/이미지·비밀·실행 산출물은 포함하지 않았다. 이후 커밋된 내용과 전체 DB fixture·Spring transaction/역할 검사·migration 생성/거절·Supabase 선행 확인/합성행 정리·Gradle gate·포트 보조 검사·README의 재실행/보존 제한을 다시 검토했다.

검토 관점은 예상과 다른 예외를 거절 성공으로 세는지, JPA/JDBC 원자성과 실제 독립 연결을 확인하는지, 시험 경로가 제품 jar에 포함되는지, 신규 설치와 기존 보존 데이터가 구분되는지, 실행 범위/시각/hash를 확대 해석하는지였다. S7-C01~05와 기존 S7-R07/S6 계약은 유지됐고 이번 확인 범위에서 새 수정 대상은 발견하지 못했다.

이번 실행은 `BE/`·기존Corretto21.0.5에서 `./gradlew --no-daemon formatCheck localEnvironmentGuardTest`이며 exit0,12초였다. 포맷과 포트 변환 정상3/거절12 및 Python AST 선언 주석 반례가 통과했다. 전체DB·Supabase를 새로 실행한 것은 아니다.7개 Test 실행군의52파일 manifest·71개 실제 XML·원본/생성SQL·jar와 커밋된 파일을 재대조해 불일치0, test fixture 유출0을 확인했다. 기존13:19~13:20 UTC의71시험/전체check 성공은 당시 실행 근거로 유지한다.

검토 증거는 `BE/build/reports/foundation-commit-review-20261206/`의 commit-inputs.json·post-commit-evidence.json·static-check.log에 분리했다. 코드/DDL 변경·새 실패/미해결 우려가 없어 같은 전체 검사를 반복하지 않았다. Docker 전용 컨테이너0·보존 Supabase 볼륨2개도 확인했으며 재시작/초기화/삭제하지 않았다. 이번 검토 뒤 문서 기록만 추가 커밋한다.

공통 기반A~D의 승인된 완료 범위, 실제 프로젝트/업무/기기/공급자 미검증과 조건부9행/6사안은 그대로다. 다음 계정/bootstrap·프로필·설정 구현은 시작하지 않았으며 원격push도 하지 않았다.
