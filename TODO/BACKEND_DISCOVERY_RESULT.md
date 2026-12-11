# 서비스7 스무 번째 묶음 · 홈 피드·Explore·종류별 검색

<a id="discovery-20261211"></a>

2026-12-11 · 착수 HEAD `8409ffb13ee75692d0cf3b08b0ce511d769db382` (`feat: add topic discovery and curation APIs`). 착수 작업 트리와 스테이징은 비어 있었고 편집 대상의 상태를 재확인했다. 상위 경로와 변경 범위에서 적용 가능한 AGENTS.md는 발견하지 못했다. 제품 67/115와 597개의 검사는 [열아홉 번째 묶음의 재검토](BACKEND_TOPIC_DISCOVERY_RESULT.md#topic-discovery-rereview-20261211)의 실행 근거다.

## A. 계약과 실제 열람 범위

- [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md)과 [재현 범위](MEDIUM_PARITY/SCOPE.md), 비교 기준·미확인 항목, 서비스6 DB/API 인계, 토픽·공개 신원·관계·본문·목록의 최신 구현 기록을 확인했다. 직접 계약은 [DISC 요구](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md), [DIS-001~003 상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-001), [공통 DTO](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/CONTRACTS.md), [QRY-04](../AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md#qry-04), CAT-05, 원본 통합 DDL·OpenAPI를 따른다.
- [홈 For you](<../medium/flows/Home/screens/01_sc_5e0ba0e498ff49579bf838096aec4b5e.png>), [Featured 빈 화면](<../medium/flows/Home/screens/03_sc_e1cf4be8210f432098943d8a233d9d72.png>)과 [글이 있는 화면](<../medium/flows/Home/screens/04_sc_4ec0a8b65f954b0984ece5b3b9f258e4.png>)을 열었다. 서로 다른 화면 사이의 Follow 조작과 모든 Following 로딩·실패 동작은 [U-F05](MEDIUM_PARITY/UNKNOWN.md#u-f05)의 미수록 범위다. [Trending 및 칩](<../medium/flows/Explore/screens/03_sc_602f368bf00a46b8b57d68f964ed6c16.png>), [Staff Picks와 Recommended](<../medium/flows/Explore/screens/04_sc_4352273aa0654f939705613dfa224e75.png>), [Who to follow](<../medium/flows/Explore/screens/06_sc_dfdd5f6377a848c59b3512417cb47490.png>), [빈 검색의 Explore topics](<../medium/flows/Explore/Searching Medium/screens/02_sc_047c91d900aa47448d61e4faacd68ad5.png>), [Stories의 검색 결과와 종류 탭](<../medium/flows/Explore/Searching Medium/screens/03_sc_8dc9eeb5f9d244ca9fa6fb7a973de82f.png>)을 대조했다. 전체 캐러셀·추천 갱신·다른 종류 결과의 서버 세부는 [U-F01/F02](MEDIUM_PARITY/UNKNOWN.md#u-f01)의 미수록 상태다.
- FE의 [HomeFeedScreen](../FE/src/features/feed/HomeFeedScreen.tsx)·useFeed·FeedSortTabs·mockFeedSource, [SearchScreen](../FE/src/features/search/SearchScreen.tsx)·ExploreSections·useSearch·catalogSearch·CatalogSearchResults, [DiscoveryScreen](../FE/src/features/topics/DiscoveryScreen.tsx)·[TopicProvider](../FE/src/features/topics/TopicProvider.tsx)·관련 시험, [추천 제외](../FE/src/features/recommendations/useRecommendedArticles.ts)와 [탐색기](../FE/src/app/navigation/AppNavigator.tsx)를 대조했다. 기존 화면이 제공하는 탭·검색 종류·경로와 보관 fixture의 내부 키·8개 표시를 분리한다.

## B~D. 구현과 추적

제품 진입점은 [BrowseController](../BE/src/main/kotlin/com/kostolany/server/discovery/api/BrowseController.kt), 읽기 조율은 [BrowseQueries](../BE/src/main/kotlin/com/kostolany/server/discovery/application/BrowseQueries.kt)와 [SearchQueries](../BE/src/main/kotlin/com/kostolany/server/discovery/application/SearchQueries.kt), 실제 HTTP/PG 검증은 [PublicIdentityApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/discovery/PublicIdentityApiIntegrationTest.kt)다.

| 단계 | 요구와 화면 동작 | DTO와 소유 원본 | 실제 실행에서 확인한 계약 |
| --- | --- | --- | --- |
| B · DIS-001 | DISC-001/004/005, 세 홈 탭과 현재 관심사 | Page<StoryCard>, CAT-05 `discovery_placement`, CNT `story/story_topic/published_revision`, COM `follow/block/mute/hidden_story`, LIB 개인 상태 | 실제 슬롯·typed Follow 합집합·무행 guest·중복/순서·현재 필터 및 탭/계정 cursor |
| C · DIS-002 | DISC-002/003, 토픽 사전·세 글 섹션·추천 더 보기 | Explore, CAT `topic/discovery_placement/publication`, ACC 공개 프로필, CNT/COM/LIB 공개 카드·현재 관계 | 섹션 전체·추천 후보·DIS-004/008 일치·1MiB 보호·빈 결과와 장애 |
| D · DIS-003 | DISC-002, Stories·People·Publication·Topics·Lists | Page<StoryCard/PublicIdentity/Topic/List>, QRY-04 조합, 현재 CNT/ACC/CAT/LIB 원본과 COM Block | 원시 UTF-16, 정규화·리터럴, 타입·공개 권한·실제 total/showTotal·현재 revision·cursor |

### 선택한 읽기 방식

- 홈은 `for_you`, `following_seed`, `featured`를 분리한다. Following은 활성 typed 관계를 기준으로 실제 글 저자·소속 Publication·StoryTopic과 비교한다. 배치, 관계, 필터, 투영을 같은 snapshot에서 적용한다. 새 글의 자동 편성이나 미배치 보충은 도입하지 않았다.
- Explore 작가/Publication 요약은 `suggested_writers/recommended_publications`를 따르고, 더 보기는 DIS-008의 `explore_suggestions`에 같은 현재 추천 조건을 적용한 뒤 요약 밖 typed 후보를 센다. DIS-004와 같은 활성 사전을 전체 제공하므로 `more.topics=false`다. 미수록 Staff Pick은 화면 근거만 남긴다.
- 검색은 공개 후보와 현재 revision의 허용 필드만 사용한다. 보관 leveled 글도 보관 카드의 제목·요약·출처를 검색하고 별도 해설·facts·interpretation은 사용하지 않는다. 전체 검색 결과에 보관 글(`reference` 또는 `leveled`)이 포함되면 일치 수를 유지하고 `showTotal`을 끈다. 목록 순서는 명시 카탈로그 → 미배치 원본 createdAt/UUID를 사용한다.
- 공개 글을 검색할 때 현재 DB 원본을 JDBC fetch size 128로 가져와 후보별 NFC/ECMAScript 공백/로케일 독립 소문자 규칙으로 비교한다. 본문 전문을 응답이나 cursor 후보 투영에 복제하지 않는다. DB ILIKE·FTS는 FE의 리터럴 검색·Unicode 처리와 별도 비용을 검증해야 한다. 현재 선택은 요청마다 접근 가능한 공개 글을 훑으므로 큰 운영 데이터에서는 별도 비용 분석이 필요하다.
- 공개 신원은 기존 단건과 검색이 같은 공개 투영을 사용한다. 관계 집계·고정 글·검증된 회원 자료를 일괄 조회하고 단일 기준 시각으로 조합한다. 조회 오류를 무료 회원이나 내용 없는 성공으로 바꾸지 않는다.
- 쓰기 없는 REPEATABLE READ와 기존 `SnapshotPages`를 사용한다. 문맥 해시에 정규화 검색어·actor/guest·kind/view·limit를 묶고, 결과·배치·현재 접근·표시의 근거를 같은 snapshot에서 계산한다. cursor는 해시와 끝 식별자 및 MAC을 포함한다. JVM 검색과 후보 집계 비용은 격리 측정 범위에서 설명한다.

## E. 규칙·검증·인계

| 규칙 | 구현·검증 경계 |
| --- | --- |
| API-SPEC-001 / API-SEC-001 / API-LIST-001 / API-COMPAT-001 | 실제 화면 추적, 등록된 제품 라우트와 공통 엄격한 query·선택 인증, 실제 HTTP의 OpenAPI 및 위반 반례 |
| BE-ARCH-001 / BE-SEC-001 / BE-QUERY-001 | 소유 모듈의 공개 query, 현재 접근에 따른 원본과 공개 DTO, 일괄 조회 및 응답 경계 |
| BE-TX-001 / BE-TX-004 | 읽기 거래와 HMAC snapshot, 독립 커밋과 겹친 실제 HTTP/PG 회귀 |
| BE-DOC-001 / DB-MODEL-001 / DB-MIG-001 / DB-DOC-001 / QLT-TEST-002 / QLT-GATE-001 | 선언의 한글 KDoc, 기존 원본·마이그레이션·주석, 고정 환경과 필수 gate |

### 단계별 실행

명령 위치는 저장소 `BE/`. Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker Client/Engine 28.5.1을 조회했다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`과 승인된 전용 DB 설정 `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 사용했다. 확인한 로컬 `postgres:17.12-bookworm` 이미지 SHA-256은 `1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. 세 서버는 loopback 임시 포트를 사용한다.

| 실행 | 2026-12-11 UTC | 명령과 종료 |
| --- | --- | --- |
| `feed-01` | 03:34:27~03:35:02 | `./gradlew --no-daemon integrationTest --tests …homeFeedUsesSlotsAndCurrentTypedFollowing`, 0, 1개 통과. |
| `explore-01` | 03:36:11~03:36:50 | 지정 `integrationTest`로 Explore 2개와 홈 1개, 종료 0. |
| `search-01` | 03:42:23~03:42:44 | 종료 1. 컴파일에서 미배치 글의 nullable 배치를 커서 후보의 non-null 근거로 바로 전달한 타입 오류를 발견했다. 이 실행에서는 통합 시험 미실행. |
| `search-02` | 03:43:00~03:44:13 | 미배치 여부를 유지하는 목록 값에 근거를 담아 수정했다. 지정 공개 탐색 `integrationTest` 36개 통과, 종료 0. |
| `format-01` | 03:46:23~03:47:02 | `node --check validation/public-identity-contract.cjs` 및 `./gradlew --no-daemon formatApply` 종료 0. 포맷 반영 실행에서 시험은 미실행. |
| `connections-01` | 03:47:07~03:48:59 | `formatCheck koreanDocCheck architectureTest` 및 지정 `integrationTest`, 종료 1. 조회 계측기가 문자열 기반 JDBC 호출만 관측하는데, 검색 본문 scan은 PreparedStatementCreator를 사용했다. 41개 중 동시성 시험 1개에서 latch 진입을 관측하지 못했다. |
| `connections-02` | 03:49:34~03:51:04 | 같은 거래 안에서 준비된 공개 작성자 ID 조회에 latch를 옮겼다. 종료 0, 지정 실제 HTTP/PG 41개 통과. |
| `full-01` | 03:51:34~03:56:51 | `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --rerun-tasks`, 종료 0. |

- 재검토에서 진행 중 Following·Explore·검색을 실제 조회에서 중단하고 독립 연결의 Follow 해제/글 공개 철회, Block, 불변 revision 발행 및 현재 포인터 변경을 각각 실행했다. 진행 중인 응답에는 기존 snapshot이 유지됐고 새 응답에는 커밋된 권한·원본이 반영됐다. 영향을 받은 예전 페이지는 409였다. 소유 모듈의 원본 조회와 페이지 재검증에 쓰기 잠금을 추가하지 않았다.
- 미완료/잘못된 인증, GET body·unknown/중복 query, 잘못된 view/kind/cursor, 명시 빈 검색과 100/102 UTF-16, 개인 필터/DB 장애를 제품 HTTP로 구분했다. 세 경로 조회 전후 관련 업무 행을 해시로 대조했다.
- [탐색 OpenAPI 검사기](../BE/validation/public-identity-contract.cjs)는 실제 성공·오류 292개를 10개 연산과 대조했다. 검색 종류별 계약 5개를 각각 강제했고, 다른 종류의 DTO와 필수/nullable 위반 등 반례 35개를 거절했다. OpenAPI의 성공 union은 쿼리의 kind와 함께 검증했다.
- 사람 검색 한 후보와 25후보/20개 페이지에서 제품 JDBC 호출이 각각 8회였다. 첫 20개 응답은 9,249바이트였고 후속 페이지 5건은 중복 없이 끝났다. 이 계측은 후보당 JDBC 왕복이 늘지 않음을 확인하며 검색 DB 스캔과 정규화 비용은 후보와 원문 용량의 영향을 받는다.

### 최종 검사와 자원

- 전체 검사를 **607개 실제 재실행**했다. 단위 71·한글 선언 2·아키텍처 3·통합 526·migration 4·schemaComment 1이며 실패·오류·JUnit skip은 0이다. 기존 제품 67개와 신규 3개는 실제 Spring 경로 검사에서 중복 없이 등록됐다. 최종 HTTP/OpenAPI 292표본·위반 반례 35개도 다시 검증했다. Gradle의 Kotlin 설정 task `SKIPPED`와 소스 없는 task `NO-SOURCE`는 JUnit skip과 별개다. 기존 K1 검사기 API의 향후 폐기 경고는 계속 표시됐다.
- 실행 입력 200개 묶음 SHA-256은 `08c10bcc4b984e3330c8fb824e5012db45eb723f8ee349f17ab76831975c8960`, 실행 전후·현재 입력 불일치는 0이다. 재생성 bootJar SHA-256은 `02db963039ac988dc63af9040661bfd2303c94ea678fb70c60d99594dbb4099b`이며 제품 클래스 420개가 패키지와 바이트 일치했다. 원본 000/010/020/030과 Flyway V1~V4의 SHA-256은 직전 검증과 일치했고, 패키지 내 migration도 생성본과 바이트 일치했다. DDL·OpenAPI·FE/Web·보관 medium은 Git 변경이 없다.
- 최종 탐색 시험에서 DB `127.0.0.1:55005`, Spring `127.0.0.1:62186`, JWKS `127.0.0.1:62176`을 사용했다. 별도 전용 DB를 살펴 실제 Docker 매핑 `127.0.0.1:55003→5432`, 볼륨 `/var/lib/postgresql/data`, `kostolany_integration_stage7`의 PostgreSQL 17.12·UTF8 및 역할을 확인했다. migration은 전용 DB CREATE 권한이 있고 runtime은 app USAGE·배치 SELECT가 있으며 app CREATE·auth USAGE는 없다.
- 최종 실행 전용 컨테이너 시작/종료 16/16, 관측 포트 35개 중 남은 listener 0, Docker 컨테이너·볼륨 0이다. `BE/build/supabase-stage7` 디렉터리는 존재한다. `supabaseTest`와 실제 프로젝트 연동은 미실행이다. 이전 로컬 Supabase 볼륨의 보존 여부나 부재 원인은 이 실행으로 판정할 수 없다. 명령·로그·결과와 해시는 `BE/build/reports/discovery-stage7-20261211/` 아래 단계별 `execution.json`, `full-01/runtime-inspect.txt`, `final-audit.json`에 있다.
- 확인한 범위에서 미해결 결함을 발견하지 않았다. 제품 70/115개이며 이번 변경은 작업 트리에 있다. HEAD와 스테이징을 보존했다.

### 실제 연결 후속

- FE의 latest/popular/recommended를 forYou/following/featured에 매핑한다. 탭·계정·검색어·검색 종류 전환과 뒤로가기에서 cursor와 응답 수명을 관리하며 지우기는 검색 종류를 유지하고 닫기 후에는 기본 Stories로 진입한다.
- 검색의 typed UUID와 안전한 오류/빈 결과, 전체 total과 showTotal, Explore 칩의 이름→동명 첫 토픽 ID·미등록 라벨 검색, DIS-008의 기존 추천 경로를 실제 연결에서 검증한다. 이미 존재하는 화면을 유지한다.
- 실제 카탈로그 UUID·Story/revision·StoryTopic·권한·섹션 배치를 준비한 뒤 별도 Supabase 프로젝트·Auth/Storage·FE 및 기기에서 연결한다. 다음 후보는 작성 흐름의 본인 초안·재개·저장(CNT-003~005)이며 EditorDocument·계정 소유권·자동 저장·동시 수정 계약을 먼저 대조한다.
- 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03을 유지한다. CA-F17/MM-F15는 같은 CA-P03이다. 서비스8~10은 미착수다.

<a id="discovery-rereview-20261211"></a>

## 추가 재검토와 커밋 인계 · 2026-12-11

재검토 착수 HEAD는 `8409ffb13ee75692d0cf3b08b0ce511d769db382`였고 스테이징은 비어 있었다. 스무 번째 묶음의 작업 트리 26개 경로와 이전 전체 실행의 입력 파일 200개 해시를 대조했다. 사용자 요청에 따라 이번 묶음과 재검토 변경을 한 로컬 커밋에 담는다.

### 발견과 수정

- **DISC-002 → DIS-003 → Page<StoryCard>**. FE `SearchScreen`은 `reference` 표시가 있는 검색 결과의 전체 수를 감춘다. `mediumPolicyArticle`의 보관 정책 글에는 이 표시가 있으며 서버의 카드 종류는 `leveled`다. 기존 `SearchQueries`는 `kind=reference`만 검사해, 정책 글이 다음 페이지에 있을 때 첫 페이지에서 `showTotal=true`를 반환했다. 현재 접근과 검색어로 필터링한 전체 결과에서 보관 카드가 하나라도 있으면 `showTotal=false`로 판정한다. 전체 개수와 정책 글 해설의 검색 제외는 HTTP로 대조했다. [FE 개수 표시](../FE/src/features/search/SearchScreen.tsx) [보관 정책 글](../FE/src/features/feed/data/mediumPolicyArticle.ts)
- **DISC-002 → DIS-003 → 현재 Story 텍스트 검색 투영**. 입력 `AΣ`와 후보 `AΣ1X`·`AΣ_Π`를 소문자로 바꿀 때 로컬 JavaScript와 저장소의 Corretto 21.0.5가 시그마 앞뒤를 다르게 판정했다. JVM 전용 단어 경계로는 일치해야 할 글이 실제 검색에서 빠졌다. NFC와 공백 정규화 뒤 대문자 시그마에 Unicode `Cased`와 `Case_Ignorable` 문맥을 적용하고 검색어와 후보 모두에 같은 소문자 변환을 사용한다. 대문자 시그마가 없는 문자열은 기존 변환을 그대로 사용한다. 숫자·밑줄 경계와 문장부호의 건너뛰기, 점이 있는 대문자 I의 기존 매핑을 시험했다. 외부 라이브러리나 DB collation 변경 없이 이 경계만 수정했다. [검색 구현](../BE/src/main/kotlin/com/kostolany/server/discovery/application/SearchQueries.kt)
- **API-LIST-001 / BE-TX-004 / QLT-TEST-002**. 목록 검색에서 후속 페이지 대상의 저장 관계가 바뀌면 이전 cursor가 무효화되는지 확인했다. 공개 철회 뒤 소유자의 공개 검색에서도 제외되며, 재공개 뒤 `publicEpoch`가 바뀌고 이전 저장 효력은 복원되지 않는다. 새 검색과 LIB-002의 목록 투영을 대조했다.
- **BE-QUERY-001 / BE-SEC-001**. 공개 작가 검색의 일괄 조회에서 두 작가의 Member·Friend 연속 자격 시작 월을 각자 계산하는지 확인했다. 회원 자격 확인 실패는 503이며, 현재 Block에 의해 그 후보가 제외되면 다른 공개 후보가 정상 조회된다. [실제 HTTP/PostgreSQL 회귀 네 가지](../BE/src/test/kotlin/com/kostolany/discovery/PublicIdentityApiIntegrationTest.kt)

### 이번 재검토 실행

명령 위치는 저장소 `BE/`다. 이전과 같은 Corretto 21.0.5·Gradle Wrapper 8.14.3·로컬 Docker Client/Engine 28.5.1·고정 PostgreSQL 이미지와 전용 시험 승인 플래그를 사용했다.

| 실행 | 2026-12-11 UTC | 명령과 결과 |
| --- | --- | --- |
| `repro-01` | 04:24:01~04:24:50 | `./gradlew --no-daemon integrationTest --tests com.kostolany.discovery.PublicIdentityApiIntegrationTest`, 종료 1. 42개 중 보관 정책 글의 `showTotal` 시험이 실패했다. |
| `repro-02` | 04:26:13~04:27:31 | 같은 명령, 종료 1. 45개 중 보관 정책 글과 시그마 시험 2개가 실패했다. 저장/공개 상태와 공개 회원 일괄 조회 시험은 통과했다. |
| `fixed-01` | 04:28:01~04:29:03 | `formatCheck koreanDocCheck architectureTest`와 지정 `integrationTest`, 종료 0. 지정 HTTP/PostgreSQL 시험 45개 통과, 실패·오류·JUnit skip 0. |
| `full-01` | 04:29:11~04:34:29 | `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --rerun-tasks`, 종료 0. |

04:30:51 UTC에는 재생성된 Kotlin 클래스의 정규화를 로컬 JavaScript 결과와 별도로 비교했다. 그리스어 시그마 앞뒤에 숫자·문장부호·결합 문자·Unicode 공백·보충 평면 문자를 조합한 합성 입력 6,566개에서 차이는 없었다. 이 비교는 JUnit 개수와 별개다. `node --check BE/validation/public-identity-contract.cjs`와 `git diff --check`도 종료 0이었다.

### 최종 확인

- 전체 검사 611개를 실제 재실행해 통과했다. 단위 71·KDoc 2·아키텍처 3·통합 530·migration 4·schemaComment 1이며 실패·오류·JUnit skip은 0이다. Gradle 실행 작업 15개 중 `UP-TO-DATE`는 0이다. Kotlin 설정 검사 task의 `SKIPPED`, 소스가 없는 task의 `NO-SOURCE`, 기존 K1 검사기 API의 사용 중단 예정 경고는 JUnit 결과와 별개다. 실제 Spring 경로 70개의 중복 검사와 탐색 HTTP OpenAPI 표본 310개·10개 연산·검색 다섯 종류·위반 반례 35개를 확인했다.
- 실행 입력 200개 묶음 SHA-256 `02011530b47c85bdad3f83900989932d75e6cb3e77d9a0de759e5c032c66c1bc`. 실행 전후 및 작업 트리의 불일치는 0이다. 다시 생성한 bootJar SHA-256 `6c9af6913ee6ed78f36e2460edd286bad5eb5d1a95ef35bba39ba777a029abb3`. 제품 클래스 420개가 패키지와 바이트 일치했고 패키지 migration V1~V4도 생성본과 일치했다. DDL과 migration 해시는 직전 검증과 동일하다.
- 탐색 HTTP 시험에서 PostgreSQL `127.0.0.1:55005`, Spring `127.0.0.1:61600`, JWKS `127.0.0.1:61593`을 확인했다. 별도의 시험 DB에서 임시 포트 `127.0.0.1:55003→5432`, 컨테이너 볼륨 `/var/lib/postgresql/data`, DB `kostolany_integration_stage7`, PostgreSQL 17.12·UTF8 및 관리·migration·실행 역할을 확인했다. migration에 전용 DB CREATE 권한이 있고 실행 역할에는 app USAGE와 배치 SELECT 권한이 있다. 실행 역할의 app CREATE·auth USAGE는 없다.
- 전용 DB 16개 모두 종료됐다. 관측 포트 35개에 남은 listener는 없었고 로컬 Docker 컨테이너·볼륨 조회 결과는 각각 0이었다. `BE/build/supabase-stage7` 디렉터리는 존재한다. 이번 실행에서 `supabaseTest`와 실제 공급자 연결은 미실행이다. 로그와 단계별 명령·해시·자원 확인은 `BE/build/reports/discovery-rereview-20261211/`에 있다.
- 이번 확인 범위에서 미해결 결함을 발견하지 않았다. 제품은 70/115개다. 보호 범위의 Git 변경은 0이며 OpenAPI·FE/Web·보관 medium이 포함된다. 실제 Supabase·Auth/Storage·FE·기기 검증과 카탈로그 준비는 별도 후속이다. 조건부 9행·6사안과 서비스8~10 미착수 범위는 앞 인계를 따른다.

작성 흐름 인계는 [스물한 번째 묶음 CNT-003~005](BACKEND_DRAFT_RESULT.md#drafts-20261211)를 따른다.
