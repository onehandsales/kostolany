# 서비스7 스물두 번째 묶음 · 발행 옵션 조회

<a id="publishing-options-20261211"></a>

## A. 착수와 계약 대조

착수 브랜치는 `main`, HEAD는 `c9b39fca66eadbca0b44da720d4c1ec53a07ede2`였고 로컬 `origin/main` 추적 참조보다 24개 앞서 있었다. 직전 이력은 `3d2234e` 초안 구현, `32a5797` 홈·탐색·검색, `8409ffb` 토픽 탐색, `7550d2b` 공개 신원이었다. 처음 작업 트리와 스테이징은 비어 있었고 편집 전에 대상 파일 상태를 재확인했다. 상위·저장소·대상 경로에 적용되는 `AGENTS.md`는 발견하지 못했다. 직전 묶음의 제품 73/115개와 재검토 90개는 [초안 이력](BACKEND_DRAFT_RESULT.md#draft-query-cost-rereview-20261211)에 보존한다.

- FE의 [발행 토픽 선택](../FE/src/features/editor/PublishTopics.tsx)·[미리보기](../FE/src/features/editor/PublishPreview.tsx)는 선택 시트의 임시 값을 확정한 뒤 [초안 세션](../FE/src/features/editor/createDraftSession.ts)에 전달한다. 토픽 [공급부](../FE/src/features/topics/TopicProvider.tsx)의 사전 상태, [옵션 모델](../FE/src/features/editor/publishing.ts), [편집기](../FE/src/features/editor/StoryEditorScreen.tsx)와 [저장 공급부](../FE/src/features/editor/draftSource.ts)를 대조했다. 실제 연결의 관련 회귀 근거는 [옵션 시험](../FE/src/features/editor/publishing.test.ts)과 [세션 시험](../FE/src/features/editor/draftSession.test.ts)에 있다.
- 보관 PNG의 [미선택 미리보기](<../medium/flows/Home/Publishing a story/screens/08_sc_1ceed9061b86476ebc7eb5acb9dd89c7.png>), [Music 검색](<../medium/flows/Home/Publishing a story/Adding topics/screens/03_sc_234fd58378fc447ba6bc2e6c0033f9c2.png>), [선택 칩](<../medium/flows/Home/Publishing a story/Adding topics/screens/05_sc_a4216c4ff1f64bb59bc982a8d0067b6e.png>), [반영된 미리보기](<../medium/flows/Home/Publishing a story/screens/10_sc_39fb71a1ee0d43f09bab33c7ef775259.png>)를 열어 확인했다. 화면은 토픽 수 제한과 선택 칩, 동명 검색 결과, Publication 미선택 상태의 근거다. 조회 중 자격 철회, 계정 전환, 요청 실패와 cursor는 확정 상세 계약 및 검증으로 다룬다. [상위 분석](<../medium/flows/Home/Publishing a story/ANALYSIS.md>) · [토픽 분석](<../medium/flows/Home/Publishing a story/Adding topics/ANALYSIS.md>)
- [REQ-WRITE-005·006](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-005), [상세 HTTP](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-008), [사전 일관성](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md), [카탈로그 데이터 원본](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md), [통합 추적](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)과 구현을 연결했다. 화면의 보관 팔로워 표시는 `referenceFollowers`로 투영하고 Follow 관계를 업무 원본으로 추가하지 않는다.

## B. CNT-008 발행 토픽

`REQ-WRITE-005` → 검색·선택 칩 → CNT-008 `PublishingTopicsPage`/`SelectedTopic` → `DB-CAT-03 app.topic` → [Controller](../BE/src/main/kotlin/com/kostolany/server/content/api/PublishingOptionsController.kt)·[조회 거래](../BE/src/main/kotlin/com/kostolany/server/content/application/PublishingOptionsQueries.kt)·[카탈로그 SQL](../BE/src/main/kotlin/com/kostolany/server/catalog/infrastructure/PublishingCatalogRepository.kt) → `publishingTopicSearchAndSelection`을 대조했다. 원시 q는 100 UTF-16 단위, 반복 `selectedIds`는 고유한 UUID 5개까지다. NFD·지정 결합 부호·ECMAScript 공백 제거 뒤 저장 키에서 리터럴을 찾는다. Explore가 사용하던 ECMAScript 공백·시그마 변환을 공통 문자열 함수로 옮겨 사용하고, 각 검색의 NFC/NFD·공백 처리·일치 방식을 유지했다. 활성 토픽만 결과와 선택 상세에 나타난다.

기본 정렬은 기존 제품이 사용하던 PostgreSQL `pg_catalog."en-x-icu"`와 ID를 재사용했다. 기본 순위와 카탈로그 순서가 다른 두 조회에서 동일한 전체 사전 버전을 만들기 위해 버전 입력을 `catalog_position`으로 정렬한다. 사전 버전에 비교 규칙과 실제 ICU 버전을 포함한다. 전체 사전과 선택을 같은 `REPEATABLE READ` 읽기로 얻고, 사전 변경은 `CATALOG_CHANGED`, 서명 또는 문맥 불일치는 `INVALID_CURSOR`로 반환한다.

원래 q 문자열은 선택 UUID의 정렬 집합과 함께 문맥 지문에 넣는다. 같은 집합을 다른 순서로 보내도 페이지를 이어 읽을 수 있으며 `selected`는 요청 순서를 따른다. 탭·계정·경로·limit별 문맥 지문과 사전 버전은 기존 HMAC으로 서명한다. 커서에는 문맥 지문·사전 지문·마지막 ID만 담는다.

## C. CNT-009 발행 가능한 Publication

`REQ-WRITE-005·006` → 발행 미리보기에서 Publication 선택 → CNT-009 `PublishingPublicationsPage`/`PublicationSummary` → `DB-CAT-01·02 app.publication`/`app.publication_write_access` → [조회 거래](../BE/src/main/kotlin/com/kostolany/server/content/application/PublishingOptionsQueries.kt)와 [카탈로그 SQL](../BE/src/main/kotlin/com/kostolany/server/catalog/infrastructure/PublishingCatalogRepository.kt) → `publishingPublicationsRequireCurrentWriteAccess`를 대조한다. 본인의 자격에서 출발해 자격과 Publication이 모두 활성인 항목만 `en-x-icu` 이름과 UUID로 정렬한다. 자격이 없어도 `allowNoPublication=true`이고 항목은 빈 배열이다. 본인 자격과 연결된 원본의 활성 상태·표시·버전에서 지문을 얻으며 공개 프로필이나 Follow로 자격을 부여하지 않는다.

## D. 저장 연결, 트랜잭션 및 조회 비용

조회는 [카탈로그 공개 읽기 포트](../BE/src/main/kotlin/com/kostolany/server/catalog/application/PublishingCatalog.kt)로 원본에 접근한다. `content`는 인증된 초기화 계정·조회 트랜잭션·HTTP DTO를 조율하고 `catalog`가 SQL을 소유한다. 두 GET의 선택 결과를 저장 허가로 사용하지 않는다. [CNT-005](../BE/src/main/kotlin/com/kostolany/server/content/application/DraftCommands.kt)는 최신 자격을 잠금 아래 다시 확인한다. 자격·토픽이 철회되면 입력을 수정하지 않고 오류를 반환한다.

통합 시험은 계정 조회가 snapshot을 만든 뒤 카탈로그 SQL 진입을 latch로 멈춘다. 별도 DB 연결에서 토픽과 작성권을 각각 변경·commit한 뒤 읽기를 재개한다. 진행 중인 응답 전체와 이전 버전은 일치하고, 새 요청은 현재 상태를 반영하며 이전 cursor는 409를 받는다. 이 순서는 latch와 DB commit 완료가 보장한다. 전용 DB에서 런타임 SELECT를 회수했을 때 503·`retry=later`를 받았고 권한은 `finally`에서 복원했다. 조회 전후의 토픽·자격·Follow·초안·참조·receipt 지문도 일치했다.

`BE-QUERY-001`에 따라 계약상 필요한 사전 지문용 컬럼과 페이지 DTO용 값만 한 번에 읽고, DTO 직렬화 전에 선택과 페이지를 조합한다. 요청마다 토픽 전체나 본인 자격 전체를 읽는 비용이 있다. 페이지별 지문은 해당 페이지 밖 원본의 변경을 놓치고, 캐시나 별도 버전 행은 쓰기 경로를 추가해야 한다. `DB-INDEX-001`에 따라 기본·최대·후속 페이지의 실제 제품 SQL 계획을 검증하고 쓰기 비용을 늘리는 인덱스는 추가하지 않았다.

`BE-DOC-001`은 신규·변경 Kotlin 선언의 한글 KDoc으로 확인한다. `DB-MIG-001`·`DB-DOC-001`은 기존 원본 DDL·Flyway와 스키마 검사로 확인한다. 공통 HTTP 정책의 인증·GET 본문·오류/캐시는 실제 경로로 시험한다. [시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt) · [OpenAPI 검사](../BE/validation/draft-contract.cjs)

### 실제 조회 비용

macOS 26.7.3 arm64, Corretto 21.0.5.11.1, PostgreSQL 17.12·ICU `153.120`의 전용 DB에서 측정했다. 소량은 토픽 15개·본인 작성권 1개다. 큰 자료는 토픽 655개, 작성권 809개 중 본인 자격 481개다. 토픽 640개를 생성하면서 순위 있는 행과 비활성 행을 섞었고 작성권 800개는 두 계정에 나누었다. `ANALYZE` 뒤 기본·최대·다음 페이지와 검색 정렬을 비교했다. HTTP 9개 모두 JDBC 시도 3회, 성공 3회이며 계정 조회 1회·원본 투영 1회·ICU 버전 읽기 1회다.

| 요청 | HTTP 본문 B | 전체 사전 직렬화·SHA-256 ms | 제품 SQL 실행 ms | 공유 버퍼 hit/read |
| --- | ---: | ---: | ---: | ---: |
| 토픽 소량 limit 1 | 493 | 0.262 | 0.534 | 14/0 |
| Publication 소량 limit 1 | 232 | 0.211 | 0.451 | 13/0 |
| 토픽 기본 20 | 2,373 | 1.251 | 1.729 | 24/0 |
| Publication 기본 20 | 2,493 | 2.848 | 1.872 | 33/0 |
| 토픽 첫 페이지 limit 100 | 10,374 | 2.950 | 1.864 | 24/0 |
| Publication 첫 페이지 limit 100 | 10,813 | 1.809 | 2.404 | 33/0 |
| 토픽 검색 limit 100 | 10,301 | 1.406 | 0.514 | 17/0 |
| 토픽 다음 페이지 limit 100 | 10,390 | 0.869 | 1.608 | 24/0 |
| Publication 다음 페이지 limit 100 | 10,813 | 0.712 | 2.208 | 33/0 |

실제 HTTP에서 포착한 제품 SQL과 바인딩을 `foundation_runtime`으로 재실행해 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`을 수집했다. 토픽 기본과 검색은 각각 해당 컬럼으로 정렬하며 모두 655행을 읽었다. `db_cat_03_ix_1`의 크기는 49,152B이며 선두 `active` 조건을 생략하는 전체 사전 지문은 이 인덱스로 읽기 범위를 줄일 수 없다. Publication의 소량 자격은 `db_cat_02_2`로 1행을 찾았다. 큰 분포에서는 809행 중 본인 자격 481행을 읽고 328행을 필터링했다. 해시 조인과 영어 ICU 정렬을 사용했으며 PK 인덱스 크기는 73,728B였다. 페이지가 커져도 항목별 쿼리는 늘지 않았고 전체 지문에 필요한 원본 행 수는 유지됐다.

지문 시간은 canonical 정렬을 마친 뒤 직렬화·해시 호출만 계측한다. 비교용 HTTP 왕복 관측은 각 요청 1회로 13.61~34.35ms이며 통제 인증·테스트 클라이언트를 포함한다. 공유 버퍼에 데이터가 남은 전용 합성 DB의 단발 결과다. 실제 카탈로그 분포와 운영 부하의 성능 판정은 후속이다. 측정 원본은 `BE/build/reports/publishing-options-stage7/full-01/measurement.json`에 있다.

## 실행 이력

작업 위치 `BE/`, Corretto 21.0.5·Gradle Wrapper 8.14.3, Docker Client/Engine 28.5.1, `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, 고정 `docker.io/library/postgres:17.12-bookworm` manifest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`를 사용했다. 기존 승인 플래그와 시험 전용 자원 정리를 적용했다. 테스트의 DB·Spring·JWKS는 loopback 임시 포트에 바인딩했다. `docker inspect`에서 DB `127.0.0.1` 포트 동적 할당과 `/var/lib/postgresql/data` 볼륨을 확인했다. 전용 DB는 `kostolany_integration_stage7`, PostgreSQL 17.12, UTF8이다. 합성 자료는 `fixture_admin`으로 준비했고, `foundation_runtime`에서 `app.topic` 및 `app.publication_write_access`의 SELECT, app CREATE와 auth USAGE 제한을 확인했다.

| 실행 | 2026-12-11 UTC | 결과 |
| --- | --- | --- |
| `b-01` | 07:26:24~07:27:06 | `formatCheck koreanDocCheck integrationTest`에서 CNT-008 시험만 선택. 신규와 수정 파일의 포맷 위반으로 종료 1. DB 시험 미실행. |
| `b-02` | 07:27:30~07:29:01 | 포맷 수정 후 같은 명령 종료 0. 실제 CNT-008 HTTP 표본 23개·OpenAPI 반례 35개를 대조했다. DB `127.0.0.1:55000`·Spring `127.0.0.1:50036`·JWKS `127.0.0.1:50023`를 종료했다. |
| `c-01` | 07:30:24~07:31:53 | `formatCheck koreanDocCheck architectureTest integrationTest`에서 CNT-009 시험만 선택해 종료 0. 실제 HTTP 표본 19개와 OpenAPI 반례 32개를 대조했다. DB `127.0.0.1:55001`·Spring `127.0.0.1:50123`·JWKS `127.0.0.1:50111`를 종료했다. |
| `d-01` | 07:35:21~07:37:49 | `formatCheck koreanDocCheck architectureTest integrationTest --tests com.kostolany.content.DraftApiIntegrationTest` 종료 0. KDoc 2개·아키텍처 3개·통합 18개, 실제 HTTP 표본 199개와 OpenAPI 반례 289개. DB `127.0.0.1:55002`·Spring `127.0.0.1:50276`·JWKS `127.0.0.1:50260`를 종료했다. |
| `full-01` | 07:38:32~07:51:47 | `./gradlew --no-daemon --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar` 종료 0. 선택 집합의 순서·다른 문맥·서명 위반, 표시값만 바뀐 cursor, 검색 정렬의 실행 계획을 보강한 뒤 전부 실행했다. 초안·발행 옵션 DB `127.0.0.1:55005`·Spring `127.0.0.1:59124`·JWKS `127.0.0.1:59113`을 종료했다. |

## E. 최종 재검토와 종료

- 기존 73개와 이번 두 경로를 합쳐 제품 경로 75개를 확인했다. 단위 71, 통합 548, migration 4, schemaComment 1, 아키텍처 3, KDoc 2로 JUnit 총 629개를 실제 재실행해 통과했다. 실패·오류·JUnit skip은 각각 0이다. Gradle의 플러그인 설정 `SKIPPED`, Java `NO-SOURCE`, 집계 작업 `testClasses`의 `UP-TO-DATE`는 별도다. 변경된 보조 검사기의 `node --check`가 통과했고 초안·발행 옵션 실제 HTTP 표본 211개 및 OpenAPI 위반 반례 316개를 대조했다. 기존 K1 검사기 사용 중단 예정 경고를 확인했다.
- `bootJar`를 재생성했고 제품 클래스 469개가 현재 컴파일 결과와 바이트 단위로 일치했다. 최종 JAR SHA-256은 `dc9963fa2e7f7e25fa08ca6db1ed60d2051c6bccfd97cc7fb7c2f998bd90bbac`이다. 실행 입력 213개의 매니페스트 SHA-256은 `f00d52749db9a16d4e4cf3f1b3e92ee91f1d0157296692a90b39775712d8f64a`이며 실행 전후와 최종 작업 트리에서 일치했다.
- 원본 DDL·OpenAPI와 FE/Web/보관 medium을 착수 HEAD와 대조했다. 추가 JAR 감사의 첫 비교에서 실행용 SQL을 원본 DDL과 직접 비교해 V1에서 실패했다. 기존 `prepareMigrations`가 바깥 `BEGIN`·`COMMIT`을 떼는 것을 반영해 감사 입력을 정정했다. 재비교에서 원본 변환 결과·생성 SQL·패키지 V1~V4가 바이트 단위로 일치했고 직전 초안 기록의 마이그레이션 SHA-256 4개와도 일치했다. 파일별 소스 해시는 `full-01/execution.json`, DDL·OpenAPI·Flyway 해시 대조는 `final-audit.json`에 담았다.
- 전용 DB 20개를 모두 종료했다. 관측한 loopback 임시 포트 48개에 남은 리스너가 없고 확인한 로컬 엔진의 컨테이너·볼륨은 각각 0개였다. `BE/build/supabase-stage7` 디렉터리를 보존했다. 새 검증은 Spring HTTP·일반 PostgreSQL과 통제 로컬 Auth/JWKS를 사용했다. `supabaseTest`와 실제 프로젝트·Auth/Storage·FE·기기 연결은 이번 실행 범위 밖이다.
- 실행 명령·시각·종료 코드·JUnit XML·SQL 계획·자원 대조는 `BE/build/reports/publishing-options-stage7/`에 보존한다. HEAD `c9b39fc`와 빈 스테이징을 확인했고 변경을 작업 트리에 남겼다.

## FE 연결과 발행 후속

- FE adapter에서 기존 TopicProvider와 발행 시트의 ID를 공통 토픽 UUID에 맞춘다. 원래 q, 선택 집합, 계정이 바뀌면 cursor를 초기화한다. `CATALOG_CHANGED` 뒤에는 현재 선택 ID를 보존하고 첫 페이지와 `selected`를 다시 읽는다. 시트 닫기·계정 전환 뒤 늦은 응답은 폐기한다.
- `No publication`은 초안 옵션의 `publicationId=null`로 매핑한다. 작성권 철회로 조회 또는 CNT-005가 실패하면 사용자의 선택과 초안 입력을 보존하고 다시 선택하게 한다. 기존 선택·취소 UI를 실제 API에 연결한 뒤 실제 카탈로그·Auth/Storage·기기에서 실패와 복구를 확인한다.
- 다음 CNT-006/007은 제출한 저장본의 버전·문서·옵션 일치, 현재 토픽 및 Publication 작성권 재검사, 사진의 소유권과 준비·확정 상태, 발행 원본과 명령 결과의 원자적 확정을 먼저 대조한다. CNT-007의 결과 재확인과 응답 유실 뒤 동일 명령 처리를 함께 검증한다.
- 조건부 9행·6사안 `CA-P03`, `MM-P01`, `MM-U01`, `NS-U01`, `NS-U02`, `NS-U03`을 유지한다. `CA-F17`과 `MM-F15`는 같은 `CA-P03`이다.

<a id="publishing-options-rereview-20261211"></a>

## 추가 재검토와 커밋 인계 · 2026-12-11

착수 HEAD는 `c9b39fca66eadbca0b44da720d4c1ec53a07ede2`였고 스테이징은 비어 있었다. 직전 전체 검사 입력 213개를 대조한 뒤 아래 검증을 보강했다. 별도 `.vscode/settings.json`은 사용자 작업으로 취급해 보존했다.

- `API-LIST-001`·`QLT-TEST-001`의 삽입·삭제 및 동률 경계를 실제 HTTP/PostgreSQL 시험에 추가했다. 토픽 삽입·삭제 뒤 이전 cursor는 `CATALOG_CHANGED`를 반환하고, 삭제된 선택 ID는 `unavailable`과 null 상세를 반환했다. 이름이 같은 Publication은 UUID 순서로 이어졌고 다른 계정의 작성권 추가 뒤에도 본인 cursor와 지문을 사용할 수 있었다. [회귀 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)
- `API-COMPAT-001`에 따라 OpenAPI 검사기가 요청 선택 ID의 누락과 선택 상태·상세가 양립하지 않는 조합을 직접 거절하도록 보강했다. 스키마 구성·실행 중 발생한 오류는 위반 반례 통과로 집계되지 않게 했다. [계약 검사](../BE/validation/draft-contract.cjs)
- `BE-QUERY-001`·`DB-INDEX-001`의 대표 자료·기본/최대/후속 페이지 기준으로 다시 측정했다. 요청 9개에서 JDBC 시도와 성공은 각각 3회였다. `BE-DOC-001` 한글 KDoc·포맷 및 모듈 의존 경계도 재검증했다. `DB-MIG-001`·`DB-DOC-001`의 별도 migration·주석 검사는 위 전체 실행 근거를 유지하고, 이번 전용 DB에서도 기존 Flyway V1~V4를 적용했다.
- `rereview-01`은 `BE/`에서 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test bootJar integrationTest --tests com.kostolany.content.DraftApiIntegrationTest`를 08:01:36~08:03:10 UTC에 실행해 종료 0이었다. 단위 71·KDoc 2·아키텍처 3·실제 HTTP/PostgreSQL 통합 19개로 총 95개 통과, 실패·오류·JUnit skip 0이다. OpenAPI 대조 표본 220개와 거절한 위반 반례 386개를 기록했다. 이번 재실행은 추가 검증과 직접 영향 범위에 한정했고 전체 629개는 위 `full-01`의 결과다.
- 제품 코드·OpenAPI·DDL은 직전 전체 검사 입력과 동일하다. 소스 213개의 매니페스트 SHA-256은 `9551547cacfc4b299e8e22ea1d8dcd1c6c6a69bff790994125e95dfec17a86ea`다. `bootJar`는 `UP-TO-DATE`였고 위 JAR 해시, 제품 클래스 469개의 바이트와 V1~V4 해시를 다시 대조했다.
- 같은 로컬 소켓·고정 PostgreSQL 이미지·Corretto·Gradle Wrapper를 사용했다. 전용 DB `127.0.0.1:55000`, Spring `127.0.0.1:63137`, JWKS `127.0.0.1:63123`을 종료했다. 관측한 포트 3개에 남은 리스너가 없고 로컬 엔진의 컨테이너·볼륨은 각각 0개였다. `BE/build/supabase-stage7` 디렉터리를 보존했고 실제 프로젝트·공급자·FE·기기 연결은 후속이다. 시험 기록과 종료 확인은 `BE/build/reports/publishing-options-stage7/rereview-01/`에 있다.

조회한 토픽과 Publication 작성권을 발행 시점에 재검사하는 실행 근거는 [후속 CNT-006·007 결과](BACKEND_PUBLISH_RESULT.md#publish-20261211)에 기록한다.
