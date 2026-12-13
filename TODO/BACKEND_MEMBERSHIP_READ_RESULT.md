# 서비스7 서른두 번째 묶음 멤버십 상품과 현재 자격 조회

<a id="membership-read-20261213"></a>

## A. 착수와 계약 대조

착수 HEAD는 `1b518b5d331458bd1fb66d9abd33cd8eecb26047` (`feat: add sharing and friend link APIs`)이었다. 최근 커밋은 `8736c79`, `93af938`, `8120f85`, `743850d`였다. 스테이징과 기존 추적 파일에는 변경이 없었다. 작업 중 별도 미추적 디렉터리의 상태가 바뀌고 루트 `.DS_Store`가 나타난 것을 관측했다. 두 경로 모두 편집 대상에서 제외했다. 적용 경로와 상위 디렉터리에서 `AGENTS.md`는 발견되지 않았다. 이전 737개 검사·88개 제품 경로와 실패·수정 이력은 [공유 커밋 검증](BACKEND_SHARING_RESULT.md#sharing-precommit-review-20261213)에 보존한다.

[프로젝트 범위](../AGENT/PROJECT_SCOPE.md), [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md), [서비스6 검토](DB_API_STAGE6_REVIEW.md), [멤버십 기능 명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md), [MEM API 윤곽](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md), [MEM 영역 계약](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement), [MEM-001·002 상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-001), [DTO](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md#membership-dto), [DB-MEM-01·03·04·07·08](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md), [QRY-03](../AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md#qry-03), [OpenAPI](../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json)와 [통합 추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)를 대조했다.

공개 신원의 미래 시작·앱 결속 및 공유의 등급 검증을 같은 자격 원본에 연결했다. [공개 신원 재검토](BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-rereview-20261211) · [공유 재검토](BACKEND_SHARING_RESULT.md#sharing-precommit-review-20261213)

보관 PNG의 월간 상품 선택(01), 구매 완료 팝업과 두 플랜의 SGD 월 표시(04), 환영(05)을 직접 확인했다. 보관 월 Member 6.98 SGD와 Friend 19.98 SGD는 표시 근거다. 연간 앱 가격, 실제 상품 식별자, 청구나 거래 수신의 근거는 확인되지 않았다. FE는 `MembershipSheet`에서 등급·주기·혜택과 현재 플랜을 표시하고 `MembershipProvider`와 세션에서 계정의 수명과 모의 결과를 구분한다. 제품 GET에는 OS 표시 가격을 넣지 않는다. [보관 분석](<../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>) · [FE 화면](../FE/src/features/membership/MembershipSheet.tsx) · [세션](../FE/src/features/membership/createMembershipSession.ts) · [공급자 설정 조건](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md#medium-baseline-20261205)

## B. MEM-001 상품·혜택

`MembershipReadController → MembershipReads.offers → PublicMembershipRepository.offers`는 검증 JWT의 AppUser, 플랫폼과 선택적 표시 문맥을 검증한다. 배포의 공급자·환경·앱 식별자 및 `sale_enabled`에 해당하는 MEM-01 매핑을 고정된 플랜 순으로 읽는다. `offerVersion`은 계정이나 locale·storefront가 제외된 canonical 판매 매핑의 SHA-256이다. 상품의 불변 매핑과 사용자의 `selection`을 따로 계산한다. 같은 플랜, Friend 직접 하향, 다른 스토어가 관리하는 구독, 확인되지 않은 변경 조합을 구분한다. 승인된 변경 경로가 연결되기 전 기존 동종 스토어의 다른 플랜은 `changeUnavailable`로 표시한다. 미설정 플랫폼은 빈 카탈로그를 반환하고 잘못된 설정 및 DB 오류는 `MEMBERSHIP_UNAVAILABLE`로 전달한다.

설정된 환경과 앱 범위를 조회 전체에서 공유한다. 한 공급자의 배포 앱 식별자만 비어 있을 때 그 공급자의 신규 카탈로그는 비어 있다. 이미 저장된 기존 구독은 같은 배포 환경 내에서 구독·상품·검증 거래의 앱 결속을 확인해 계속 평가한다. 이 경계는 카탈로그 설정 누락이 검증된 기존 자격을 일괄 철회하는 상황을 방지한다.

MEM-001 단계의 아키텍처 및 집중 통합 `offers-01`은 11:27:33~11:29:00 UTC 종료 0이었다. 실제 Spring HTTP/PostgreSQL 읽기 50개와 공개 신원 45개, HTTP 표본 367개와 스키마 위반 29개를 확인했다.

## C. MEM-002 본인 구독과 현재 자격

`MembershipReads.current`는 본인 계정, MEM-07의 버전·동기화 상태, MEM-04/08의 검증된 항목과 MEM-03의 불변 거래를 한 읽기 트랜잭션에서 조합한다. Spring의 repeatable read로 커밋 시점이 다른 원본이 섞이지 않게 하고, UTC 밀리초 `asOf`를 한 번 고정한다. 공개 프로필과 Friend Link, MEM-001 선택 상태, MEM-002는 `MembershipTerm.activeAt`과 동일한 증명 결속 조회를 사용한다. 계정·구독·환경·앱과 증명 상품의 등급을 교차 검사한다. 시작·검증 시각은 포함하고 효력 종료는 제외하며, 일반 활성 상태에는 검증 거래 종료도 적용한다. 공급자가 확인한 유예는 기존 종료와 구분하고 거래·항목 철회 시각을 우선한다. 시작을 모르는 기존 공개 회원 시작 월의 null 표현도 유지한다.

현재 유효 항목의 합집합을 보고 Friend 우선, 늦은 종료, 구독 UUID 순으로 대표 플랜을 고른다. 같은 구독의 여러 항목을 별도 활성 구독으로 세지 않는다. 유료 `validUntil`은 남은 효력 종료, 검증된 다음 시작, 예약 예정 시각 중 가장 이른 미래 경계다. 무료 응답의 `validUntil`은 null이다. 예약은 현재 플랜으로 승격하지 않는다. `confirmedAt`은 최초 검증 시각이다. `requestId`는 원래 구매 작업 ID이며, 갱신·복원·통지 선도착처럼 작업 ID가 없는 거래는 필수 응답 필드에 그 거래 UUID를 사용한다. 조회 시각과 별도다.

확인된 무행에는 free/version0을 투영한다. 공급자 처리 대기, 미확정 읽기 오류, 유효한 구간 안의 마지막 확인 결과와 오류 상태를 분리한다. 읽기 도중 구매, 복원, grant, binding, receipt 또는 공급자 조회를 생성하지 않는다. 공유 작성자 예외와 이전 grant 재확인은 sharing 원본을 사용한다.

집중 통합 `current-01`은 11:31:17~11:33:00 UTC 종료 0이었다. 읽기 53개와 공개 신원 45개, 실제 HTTP 표본 389개 및 OpenAPI 위반 33개를 확인했다. 같은 version의 효력 종료, 유예·철회, 스토어 간 합집합, pending/unknown, 기존 확인 거래와 예약 상태를 검증했다.

## D. 별도 재검토와 비용 검증

`review-01`은 11:34:43~11:38:49 UTC 종료 0이었다. Kotlin 변경 대상 형식을 교정하고 형식·한글 문서·아키텍처와 읽기 58개·공개 신원 45개를 재실행했다. AppUser 또는 자격 조회가 끝난 지점에 latch를 두고 다른 DB 연결에서 상품이나 자격 변경을 커밋했다. 진행 중 요청은 기존 스냅샷, 다음 HTTP는 새 원본을 사용했다. 읽기 쪽에서 쓰기 잠금을 확보했다는 판정은 하지 않았다. 판매 원본 SELECT 권한을 제한했을 때 503, 원복 뒤 빈 카탈로그와 현재 자격 복구를 구분했다. 두 GET에 분당 120회 예산을 적용해 계정 격리, 다음 분까지 `Retry-After`, 분 경과 후 재시도를 확인했다. 이 호출 예산은 기존 사진 API의 인스턴스 내 계정별 제한을 재사용하며 운영 분산 제한은 별도 환경 검증 대상이다.

`review-repro-01`은 11:39:43~11:41:08 UTC 종료 1이었다. 통합 59개 중 3개가 실패했다. 시작 전의 확인 거래가 무료 `validUntil`에 시각을 드러낸 결함과 거래 시작 실패가 공통 `WRITE_RETRY_REQUIRED`로 변환된 결함을 재현했다. 읽기 transaction 밖에서 공통 DB 실패를 멤버십 계약에 맞춰 변환하고, 무료 반환에는 시간 경계를 붙이지 않았다. 세 번째 실패는 전용 DB의 LOGIN 복구 뒤 기존 연결 풀의 재연결 지연이 공유 fixture 초기화에 영향을 준 사례였다. 시험은 권한 복원 후 컨텍스트와 pool을 재생성해 정상 경로를 확인하도록 고쳤다.

`review-fix-01`은 11:41:46~11:44:20 UTC 종료 0이었다. 읽기 59개와 공개 신원 45개를 재실행했다. 두 결함과 공유 fixture가 모두 정상화됐고, 읽기 시험의 실제 HTTP 표본 541개와 위반 반례 33개를 검증했다.

| 기능 요구와 표시 | 제품 응답·원본 | 통합 검증 위치 |
| --- | --- | --- |
| REQ-MEM-001/002/003/008/012 · 상품 시트와 보관 선택 화면 | MEM-001 `MembershipOffers` → MEM-01과 QRY-03. 정확한 판매 매핑, 실행/안내 혜택, 선택 제한, 매핑 지문 | `membershipOffersFilterAndClassifyVerifiedPlans`, `membershipOffersRejectInvalidRequest`, `membershipOffersRejectOversizedCatalog` |
| REQ-MEM-001/004~012 · 현재 구독, 예약, 기기 혜택 | MEM-002 `Membership` → MEM-03/04/07/08와 QRY-03. 현재 대표 플랜, 버전, 원래 확정 거래, UTC 경계와 예약 | `membershipCurrentIsPrivateAndUsesVerifiedFacts`, `membershipCurrentUsesOneTimeAndPreservesConfirmedPurchase`, `membershipCurrentKeepsRemainingProviderAndLastKnownRights` |
| REQ-SHARE-002 · 공개 회원 표시와 Friend Link 발급 | DIS·SHR의 `PublicMemberships` → 같은 `MembershipTerm`, 검증 이력과 자격 버전 | `reviewMembershipWaitsForVerifiedStart`, `reviewMembershipRejectsCrossAppProof`, `sharingFriendGrantUsesVerifiedEligibilityAndReplay`, `sharingFriendGrantRejectsMismatchedTierProof` |

| 적용 규칙 | 제품 경계와 실행 근거 |
| --- | --- |
| BE-ARCH-001/002 | `MembershipReadController` → `MembershipReads` → 멤버십 SQL. AppUser는 `AccountAccess` 공개 계약, 공유·공개 프로필은 `PublicMemberships`로 접근. 아키텍처 및 기존 실제 HTTP 매핑 검사 |
| BE-SEC-001 · API-SEC-001 | 검증 JWT·초기화 계정, platform/locale/storefront 경계, 본문·미등록 query 거절, no-store·요청 ID·안전한 오류. 스토어 토큰과 purchase binding은 조회 DTO에 없음 |
| BE-TX-001~004 | 조회 거래 `REPEATABLE_READ`·readOnly, UTC `asOf` 한 번, 독립 연결 동시 변경 검증, GET의 원본 행 무변경. SQL 실패 시 공통의 제한된 전체 거래 재시도만 사용 |
| API-COMPAT-001 | 기존 OpenAPI 응답 표본을 스토어별 nullable, 조회 필수 데이터 및 오류와 대조. `reading-contract.cjs`에서 누락·잘못된 판별/타입 및 비공개 필드 반례 확인 |
| BE-QUERY-001 · DB-INDEX-001 | 합성 활성/비활성 분포로 준비한 요청의 JDBC 횟수·응답 바이트와 실제 runtime 역할의 EXPLAIN 확인. 기존 인덱스 사용 |
| BE-DOC-001 · DB-MIG-001 | Kotlin 선언의 한글 KDoc 검증, 원본 DDL과 생성·패키징 V1~V4의 해시 대조, 일반 PostgreSQL migration·주석 gate |

## E. 최종 실행·환경·종료

- 실행 디렉터리는 저장소의 `BE/`이고, 결과는 `BE/build/reports/membership-read-stage7/`에 보관했다. 각 실행의 `execution.json`에는 인자·UTC 시각·종료 코드·실행 전 소스 SHA-256을, `gradle.log`와 JUnit XML에는 실행·실패·UP-TO-DATE 상태를 보관했다. `offers-01`, `current-01`, `review-fix-01`은 읽기 및 공개 신원의 실제 통합을 선택했고 `review-repro-01`은 읽기 통합을 선택했다.
- Corretto 21.0.5와 Wrapper 8.14.3, Docker Client/Server 28.5.1, `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 사용했다. 고정 이미지 `docker.io/library/postgres:17.12-bookworm`의 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다.
- Testcontainers의 `kostolany_integration_stage7`, PostgreSQL 17.12, UTF8을 확인했다. 데이터 위치는 전용 컨테이너의 `/var/lib/postgresql/data` 임시 볼륨이고 해당 시험의 종료에서 정리한다. 독립 연결 `foundation_runtime`에 `app.product_offer SELECT`가 있고 `app CREATE`와 `auth USAGE`가 없는 것을 확인했다. JVM runtime 연결에서 관측한 시간대는 `Asia/Seoul`이며 snapshot의 `asOf`는 UTC Instant다. DB·Spring·Auth/JWKS는 `127.0.0.1`의 임시 포트였고 개별 포트·컨테이너 ID는 실행 기록과 감사 JSON에 남겼다.

필수 gate의 전체 실행 명령은 `./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`였다. 전용 환경변수는 위와 같고 macOS 시험 중 절전을 피하려고 `caffeinate -di`를 이 프로세스에만 적용했다.

`full-01`은 11:44:59~11:46:55 UTC 종료 130이었다. 예약 fixture 호출의 인자 줄바꿈에서 `formatCheck`가 4건을 보고했다. 해당 실행의 Gradle 클라이언트를 중단해 필수 DB/JUnit 시험 전에 종료했고, 인자를 한 줄씩 배치한 소스를 `full-02`에서 다시 검사했다. 중단된 실행은 전체 통과 수에 포함하지 않는다.

`full-02`는 11:47:10~12:03:48 UTC 종료 1이었다. `formatCheck`, 한글 문서·아키텍처·단위·migration·schema comment 및 JAR 생성은 성공했다. 통합 593개 중 사진 시험 초기화 1개가 실패했다. 공용 `ReadingTestApplication`에 붙인 멤버십 시계와 사진 시험의 기본 시계가 함께 등록돼 두 `@Primary Clock`이 충돌했다. 읽기 통합 60개, 복수 예약·2MiB 응답 상한과 OpenAPI 표본 544개·위반 반례 33개는 통과했다. 시각 고정은 읽기 통합만 명시적으로 가져오는 `ReadingMembershipTimeConfiguration`으로 이동했다. 수정 범위는 시험 설정이며 제품 코드와 DB 계약은 `full-02` 결과와 같다.

`full-03`은 12:04:07~12:20:12 UTC 종료 0이었다. `./gradlew --no-daemon --continue`에 `formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`을 지정했다. 위 필수 gate가 모두 실행됐다. 제품 Kotlin·migration 준비 등 의존 작업 6개는 `UP-TO-DATE`였고 Kotlin 플러그인 설정 점검 1개가 Gradle `SKIPPED`였다. JUnit 실패·오류·skip은 각각 0이다. 실제 Supabase를 사용하는 `supabaseTest`는 실행 범위에서 제외됐다.

| 최종 실행 | 개수 | 근거 |
| --- | ---: | --- |
| JUnit 전체 | 749 | 단위 76, 한글 문서 2, 아키텍처 3, PostgreSQL 통합 663, migration 4, schema comment 1 |
| 제품 HTTP 경로 | 90/115 | 실제 제품 매핑 검사에 기존 88개와 MEM-001·002 등록을 확인 |
| 읽기·공유 통합 | 60 | 멤버십 신규 시험 12개 포함. 실제 HTTP OpenAPI 표본 544개와 형식·타입·필수 필드 위반 33개 거절 |
| 사진 및 공개 신원 회귀 | 71 / 45 | 기존 사진과 공개 신원 suite가 각각 전수 실행됐다. 공유의 작성자 예외·Member와 Friend 증명 경계·grant replay도 읽기 통합에서 통과 |

### 조회 비용

전용 PostgreSQL에 비활성 판매 매핑 1,200개와 다른 계정의 비활성 구독 1,200개를 준비하고 `ANALYZE` 뒤 실제 제품 SQL과 바인딩으로 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`을 실행했다. 한 요청씩 관측했다. PostgreSQL 역할·포트·호출 순서와 전체 계획은 [최종 감사](../BE/build/reports/membership-read-stage7/final-audit.json)와 [실행 계획](../BE/build/reports/membership-read-stage7/full-03/query-plans.json)에 있다.

| 실제 HTTP 요청 | JDBC 시도·성공 / 쓰기 | 응답 bytes | 대표 계획과 공유 버퍼 hit/read |
| --- | --- | ---: | --- |
| MEM-001 iOS 상품 1개 | 4·4 / 0 | 725 | `db_mem_01_ix_1`과 정렬, 결과 1행, 11/0 |
| MEM-002 유효 구독 1개 | 4·4 / 0 | 662 | `db_mem_04_ix_1`과 상품·거래 기본키 조인, 결과 1행, 12/0 |
| MEM-002 유효 구독 9개 | 4·4 / 0 | 661 | 같은 인덱스와 조인, 결과 9행, 85/0 |

두 경로에서 구독이나 상품마다 추가 JDBC 호출이 발생하지 않았다. 현재 항목 테이블은 합성 표본에서 작아 계획에 순차 스캔이 선택됐고, 구독 후보 수가 늘면 조인과 버퍼 비용이 증가했다. 기존 인덱스를 사용했으며 운영 규모의 부하와 분산 호출량은 MM-E01의 실제 연결 검증 항목이다.

### 소스·패키지 및 종료

- 실행 전후 동일한 소스·설정·계약 입력 258개를 대조했다. [입력 해시 목록](../BE/build/reports/membership-read-stage7/verified-inputs.sha256)의 SHA-256은 `af4f0e1a6c11a5639e50f55b8ed30ab411c67642bd395bc996873080ce7cd985`다. JAR SHA-256은 `2f6c0883e65728ccdf7e8b22478b96ed94ba31ab9a63bc76f67dd8be3a7feaa5`이고 제품 클래스 657개가 실제 컴파일 결과와 바이트 일치했다. 원본 DDL 000/010/020/030, Flyway V1~V4, OpenAPI SHA-256은 직전 전체 검증과 일치하며 각 값은 최종 감사 JSON에 있다.
- 최종 실행의 전용 컨테이너 18개가 모두 종료됐고, 이번 묶음의 전체 실행에서 확인한 컨테이너 시작·종료 ID가 모두 일치했다. 관측한 임시 포트 158개에 종료 후 남은 리스너는 0개였다. 확인한 Docker socket의 남은 컨테이너와 볼륨은 각각 0개다. 기존 `BE/build/supabase-stage7` 디렉터리 inode `73614874`를 재확인했다. 운영·공유 DB와 실제 스토어·프로젝트 연결은 후속이다.
- 종료 HEAD는 `1b518b5d331458bd1fb66d9abd33cd8eecb26047`이고 스테이징은 비어 있다. 제품·시험·문서 변경은 작업 트리에 있다. DDL·OpenAPI·FE/Web·보관 medium은 착수 상태를 유지한다.

<a id="membership-read-adapter"></a>

## FE 연결과 MEM-003 선행 조건

구매 준비 제품 경로와 격리 시험은 [MEM-003 구매 준비 결과](BACKEND_PURCHASE_PREPARATION_RESULT.md#purchase-preparation-20261213)에 기록한다.

- MEM-001의 provider·상품 ID·Apple group 또는 Google base plan/offer를 실제 스토어의 상품과 대조한다. 현지화 통화·금액·기간은 정확하게 일치하는 OS 상품에서 표시한다. 지역, 앱/환경, 활성 SKU 및 허용된 플랜 변경은 실제 스토어에서 검증해야 한다.
- 로그인·세션 전환·재진입·`validUntil` 경계에서 MEM-002를 다시 읽는다. 화면·계정·세션 세대가 달라지면 늦은 응답을 폐기한다. 과거 성공 화면과 현재 유효 플랜을 별개로 보존하며 실제 구매 완료와 환영 안내는 이후에 연결한다.
- MEM-003은 계정의 현재 자격과 매핑을 잠금 아래 재확인한다. 입력에는 선택 `offerId`·`mappingVersion`, `expectedEntitlementVersion`, OS의 가격 표시·locale·storefront 및 최초 전송 전에 보존한 `operationId`가 필요하다. `offerVersion`은 매핑 집합을 새로고침하는 데 사용한다. 같은 자격 버전이어도 처리 시각의 효력을 다시 판단하고, 확인된 변경 조합만 준비한다.
- CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03의 조건부 9행·6사안과 CA-F17/MM-F15의 동일 CA-P03 근거를 유지한다. 실제 공급자·프로젝트·FE 및 기기 검증과 서비스8~10은 후속이다.

<a id="membership-read-precommit-20261213"></a>

## F. 커밋 전 추가 재검토

착수 HEAD는 `1b518b5d331458bd1fb66d9abd33cd8eecb26047`이고 스테이징은 비어 있었다. 이전 묶음의 제품·시험·인계 변경을 그대로 검토했다. 루트 `.DS_Store`는 별도 미추적 파일이다. 적용 경로의 `AGENTS.md`를 다시 확인하고, 기존 `SOFTWARE_AGENT`의 계층·트랜잭션·권한·입력·조회 비용·스키마 호환 규칙을 대조했다.

| 수정 전 실제 HTTP 재현 | 수정한 범위와 재검증 기준 |
| --- | --- |
| 다른 앱의 예약 행이 현재 플랜과 유효한 예약을 함께 가리고 `GET /v1/me/membership` 전체를 503으로 실패시켰다. | 예약 투영은 구독과 공급자·환경·앱이 같은 매핑만 조인한다. `membershipCurrentIsolatesIncompatibleScheduledOffer`에서 현재 확인 거래·버전과 유효 예약을 보존하고, 유효 예약 제거 뒤에는 다른 앱의 행이 응답이나 `validUntil`에 반영되지 않으며 DB 행은 남는지 확인한다. MEM-002와 미지원 예약 분리 계약에 근거한다. |
| 현재 Friend를 증명하는 정상 구간이 있어도, 조회 시각 이후에 처음 확인된 과거 거래가 공개 시작 월을 2026-11에서 2026-08로 앞당겼다. | 공개 이력에 `first_verified_at <= asOf` 조건을 적용한다. `reviewMembershipHistoryIgnoresUnobservedProof`에서 현재 자격은 유지하고 실제 관측 이후에만 두 공개 시작 월이 이어지는지 확인한다. QRY-03의 동일 시각·확인된 연속 이력 규칙에 근거한다. |

`precommit-repro-01`은 12:25:27~12:25:46 UTC 종료 130이었다. 읽기 스키마 검사가 suite 전체의 HTTP 표본을 요구하므로 단일 메서드 필터를 철회했다. 이 실행은 DB·JUnit에 진입하기 전 종료했다. `precommit-repro-02`는 12:25:54~12:29:59 UTC 종료 1이었다. `./gradlew --no-daemon --continue integrationTest --tests '*ReadingApiIntegrationTest' --tests '*PublicIdentityApiIntegrationTest'`에서 107개 중 위 두 반례가 실패했다. 같은 Docker socket·고정 이미지·일회용 DB와 로컬 JWKS를 사용했다.

`precommit-format-01`은 12:30:34~12:31:06 UTC 종료 0이었다. 변경한 Kotlin 세 파일에 지정한 `formatApply`를 실행했으며 추가 포맷 변경은 없었다. `precommit-full-01`은 12:31:17~12:48:31 UTC 종료 0이었다. `./gradlew --no-daemon --continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`로 필수 gate를 다시 실행했다. 리소스·migration 준비 의존 작업 3개는 `UP-TO-DATE`였고 Kotlin 플러그인 진단만 Gradle `SKIPPED`였다. 범위 밖인 `supabaseTest`는 미실행이다.

최종 **751개 통과**, 실패·오류·JUnit skip 각각 0이다. PostgreSQL 통합 665개 중 읽기·공유 61개, 공개 신원 46개, 사진 71개가 실행됐다. 제품 매핑 90/115개, 읽기 OpenAPI 표본 547개·반례 33개 거절을 확인했다. 대표 요청의 JDBC 시도·성공은 각 4회, 쓰기는 0회였다. 상품 1개 및 유효 구독 1개·9개 응답은 각각 725·662·661 bytes였다. 기존 인덱스와 계획은 [재검토 실행 계획](../BE/build/reports/membership-read-stage7/precommit-full-01/query-plans.json)에 보관했다.

재검토 입력 258개를 실행 전후 대조했다. [해시 목록](../BE/build/reports/membership-read-stage7/precommit-verified-inputs.sha256)의 SHA-256은 `b6357c5094ba3be4f691c019e023afc553856593de4a013e835fdb3a08ea7911`이다. `bootJar` SHA-256은 `a010848a97ab05d9995e2a68f527577ca70ca80818fd38ec0f93c86f88c1355a`이고 컴파일한 제품 클래스 657개와 패키징 내 바이트가 일치했다. 네 원본 DDL·Flyway V1~V4·OpenAPI는 E절의 실행본과 해시가 같다. [커밋 전 감사](../BE/build/reports/membership-read-stage7/precommit-final-audit.json)에 대조 결과를 보존했다.

재검토 전용 컨테이너 20개의 시작·종료 ID를 모두 대조했다. 관측 포트 72개에서 남은 리스너는 0개이며 확인한 Docker socket의 남은 컨테이너·볼륨도 0개다. 기존 Supabase 경로, FE/Web과 보관 자료를 보존했다. 사용자 요청에 따라 멤버십 구현과 재검토를 한 로컬 커밋에 담는다.
