# 서비스7 스물세 번째 묶음 · 저장된 초안 발행과 결과 재확인

<a id="publish-20261211"></a>

## A. 착수와 계약

착수 `main`의 HEAD는 `b276b268d78cca7759f116d51dde2d254850974d`이며 로컬 추적 `origin/main`보다 25개 앞섰다. 작업 트리와 스테이징은 비어 있었다. 직전 이력은 `c9b39fc` 초안 목록 비용 검증, `3d2234e` 초안 저장, `32a5797` 홈 피드·탐색·검색이다. 적용 경로의 `AGENTS.md`를 확인했고 저장소 [백엔드 규칙](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md)·[트랜잭션 규칙](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md)·[DB 규칙](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md)을 적용했다. 제품 API 75개·전체 검사 629개·추가 검토 95개는 [직전 인계](BACKEND_PUBLISHING_OPTIONS_RESULT.md#publishing-options-rereview-20261211)의 근거다.

[FE 세션](../FE/src/features/editor/createDraftSession.ts)은 저장 완료를 기다린 뒤 문서·옵션과 명령을 고정한다. [편집 화면](../FE/src/features/editor/StoryEditorScreen.tsx)·[발행 미리보기](../FE/src/features/editor/PublishPreview.tsx)·[토픽 시트](../FE/src/features/editor/PublishTopics.tsx)·[편집 이력](../FE/src/features/editor/editorHistory.ts)과 [발행 공급부](../FE/src/features/editor/draftSource.ts)·[실패 복구 시험](../FE/src/features/editor/publishing.test.ts)을 대조했다. FE mock은 실패와 결과 불명, 같은 명령 재시도, 계정 전환·늦은 응답을 표시하는 근거다. 서버 DTO의 저장 버전과 UUID, 결과 조회는 기존 상세 계약을 따른다.

보관 자료는 실제로 [Story preview](<../medium/flows/Home/Publishing a story/screens/08_sc_1ceed9061b86476ebc7eb5acb9dd89c7.png>)·[Unlisted 안내](<../medium/flows/Home/Publishing a story/screens/10_sc_39fb71a1ee0d43f09bab33c7ef775259.png>)·[공개 프로필의 글](<../medium/flows/Home/Publishing a story/screens/11_sc_e3b2276c9abd4bc7b08e6e4c322dee9e.png>)·[Drafts](<../medium/flows/Home/Publishing a story/Drafts/screens/03_sc_c020fbe7604a43569b5bf77da2725119.png>)·[선택 토픽](<../medium/flows/Home/Publishing a story/Adding topics/screens/05_sc_a4216c4ff1f64bb59bc982a8d0067b6e.png>)을 열어 대조했다. 캡처 사이의 발행 호출·실제 DB 상태, 결과 유실·재시도 및 계정 전환의 화면 근거는 미수록이다. [원본 흐름 분석](<../medium/flows/Home/Publishing a story/ANALYSIS.md>)

## B. CNT-006 저장본 발행

REQ-WRITE-005~007 → 저장 후 Publish now → CNT-006 `PublishRequest`/`PublishResult` → DB-CNT-01·02·03·04·06·07·08 및 DB-CAT-02·03/DB-AST-01·02 → [Controller](../BE/src/main/kotlin/com/kostolany/server/content/api/PublicationController.kt)·[발행 거래](../BE/src/main/kotlin/com/kostolany/server/content/application/PublicationCommands.kt)·[발행 저장소](../BE/src/main/kotlin/com/kostolany/server/content/infrastructure/PublicationRepository.kt)를 연결한다. [API 및 오류 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-006) · [DB 원본 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md#db-cnt-07)

`BE-ARCH-001`·`BE-SEC-001`에 따라 검증된 계정에 명령을 결속하고 콘텐츠 application 서비스가 발행을 조율한다. 저장과 발행이 같은 토픽·작성권·사진 정책을 사용한다. `BE-TX-001~004`는 actor → 본인 draft → preparation → catalog → asset → 성공 기록 순서와 실제 Spring 거래로 검증한다. 명령 지문은 객체 키만 정렬하고 배열 순서와 문자열을 보존한다. 이전에 성공한 명령은 잠금 아래 지문을 다시 비교하고 당시 리비전·토픽을 읽어 결과를 복원한다.

발행 시 같은 UUID·시각을 기준으로 story와 불변 revision, 같은 글 복합 지연 FK, 발행 토픽, 성공 증거와 초안 종결을 확정한다. 확정 문서의 사진·멘션 참조는 잠긴 상태에서 `draft_id`를 `revision_id`로 이전한다. 단일 `UPDATE`로 참조 소유자를 바꾸고 기존 자산 행과 hold를 보존한다. 발행 승인에는 외부 HTTP 호출이 없다.

## C. CNT-007 확정 결과 재확인

REQ-WRITE-006·007 → FE의 결과 불명 복구 → CNT-007의 `PublicationOutcome` → DB-CNT-07·01·03·04 → [조회 거래](../BE/src/main/kotlin/com/kostolany/server/content/application/PublicationQueries.kt)를 연결한다. 본인 초안 소유와 성공 키를 먼저 확인한다. 같은 성공이 보이면 immutable revision과 발행 토픽에서 `committed`를 복원한다. 편집 가능한 초안에서 성공 기록이 보이지 않으면 `unresolved`와 null 결과를 반환한다. 한 번의 읽기 전용 `REPEATABLE READ` 거래가 초안 상태 확인과 발행 결과 복원의 기준이다. [CNT-007 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-007)

## D. 연결과 경합 검증

[연결 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)은 발행 응답과 함께 독립 DB 연결의 초안·발행 증거·사진 및 멘션 참조를 읽는다. `CA-AC04`는 실제 잠금 대기와 같은 명령의 결과, 중간 삽입과 지연 FK 실패, 소켓 단절 후 재확인을 연결한다. `CA-AC06`과 `CA-AC08`의 발행 경계는 작성권과 asset 잠금 대기 중 상태 변경을 관측한다. 초안 목록·종결과 본문·검색·프로필의 공개 및 Unlisted 경계를 실제 제품 조회에 연결한다. `CA-AC12`의 직접 영향은 CNT-007 SQL 호출 수·실행 계획과 기존 초안 목록의 회귀에서 확인한다.

`BE-QUERY-001`·`DB-INDEX-001`을 적용해 `d-02`의 초안 7,216건·발행 증거 8건을 가진 합성 DB에서 제품 HTTP의 JDBC 호출을 관측했다. 미관찰은 계정·초안 상태 2회와 응답 36B였다. 확정 결과는 리비전 투영 1회를 더해 3회와 응답 27,039B였다. 실제 SQL을 `foundation_runtime`에서 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`으로 재실행했다. 상태는 `db_cnt_01_5`·`db_cnt_07_6` 인덱스로 1행을 확인했고 공유 버퍼 hit 5, SQL 실행 0.073ms였다. 확정 결과 복원은 `db_cnt_07_7`과 리비전·글 키, 발행 토픽 인덱스를 사용했고 공유 버퍼 hit 10, SQL 실행 0.130ms였다. 두 계획의 read는 0이며 HTTP와 SQL 실행 시간은 분리한다. 범위는 PostgreSQL 17.12 UTF8 전용 합성 DB의 단발 측정이다. 제품 신규 인덱스를 추가하지 않았다.

## 실행 환경

작업 위치 `BE/`, Corretto 21.0.5·Gradle Wrapper 8.14.3, Docker Client/Engine 28.5.1 arm64를 사용한다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`과 `docker.io/library/postgres:17.12-bookworm`의 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`을 확인했다. 전용 DB/HTTP/JWKS는 loopback 임시 포트를 사용하고 DB의 데이터 위치는 `/var/lib/postgresql/data`다. 전용 `kostolany_integration_stage7`은 PostgreSQL 17.12·UTF8이었다. 초기 자료는 `fixture_admin`으로 준비했고 `foundation_runtime`의 발행 성공 기록 SELECT 권한과 app CREATE·auth USAGE 제한을 확인했다. 사전 확인에서 해당 엔진의 컨테이너와 볼륨은 각각 0개였고 기존 `BE/build/supabase-stage7`이 있었다.

| 실행 | 2026-12-11 UTC | 결과 |
| --- | --- | --- |
| `b-01` | 08:16:31~08:16:50 | `formatCheck koreanDocCheck architectureTest integrationTest`에서 CNT-006 시험 2개를 선택했다. 인자 줄바꿈과 괄호 앞 공백 규칙 위반으로 종료 1. DB는 미실행이다. |
| `b-02` | 08:17:39~08:19:45 | 포맷 수정 후 같은 명령 종료 0. CNT-006 통합 시험 2개를 통과했고 HTTP 표본 39개와 OpenAPI 위반 반례 31개를 대조했다. 전용 DB `127.0.0.1:55000`, Spring `127.0.0.1:63956`, JWKS `127.0.0.1:63942`를 종료했다. |
| `c-01` | 08:21:01~08:22:09 | 같은 정적 검사와 CNT-007 선택 실행. 상태 비교 SQL의 테스트 인자 줄바꿈 오류로 종료 1. DB는 미실행이다. |
| `c-02` | 08:22:23~08:25:10 | 포맷 수정 후 같은 명령 종료 0. CNT-007 통합 시험 1개를 통과했고 HTTP 표본 19개와 위반 반례 26개를 대조했다. 전용 DB `127.0.0.1:55001`, Spring `127.0.0.1:64148`, JWKS `127.0.0.1:64136`을 종료했다. |
| `d-01` | 08:25:34~08:28:32 | 정적 검사와 `DraftApiIntegrationTest` 전체를 실행했다. HTTP/PostgreSQL 시험 메서드 28개 통과 뒤 클래스 종료 검사에서 OpenAPI 경로 판별이 실패해 종료 1. 기존 CNT-009 `/v1/me/publishing/publications`에도 CNT-006·007의 결과 규칙을 적용했다. 초안 경로의 `publications` 세그먼트를 기준으로 수정했다. |
| `d-02` | 08:29:12~08:30:53 | 같은 정적 검사와 초안·발행 통합 시험 28개 통과, 종료 0. 실제 HTTP 표본 307개와 위반 반례 526개를 대조했다. 전용 DB `127.0.0.1:55003`, Spring `127.0.0.1:64863`, JWKS `127.0.0.1:64842`를 종료했다. 비용 원본 경로는 `BE/build/reports/publish-stage7/d-02/measurement.json`이다. |
| `full-01` | 08:30:58~08:47:05 | `./gradlew --no-daemon --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar` 종료 0. 초안·발행 전용 DB `127.0.0.1:55006`, Spring `127.0.0.1:57676`, JWKS `127.0.0.1:57668`을 사용하고 종료했다. |

## E. 전체 검사와 최종 검토

- 실제 Spring 등록 경로 검증에서 기존 75개와 CNT-006·007을 합쳐 77개를 확인했다. JUnit 단위 71·통합 558·migration 4·schemaComment 1·아키텍처 3·KDoc 2로 총 639개를 실제 재실행해 통과했다. 실패·오류·JUnit skip은 각각 0이다. Gradle 플러그인 설정 검사기의 `SKIPPED`, Java `NO-SOURCE`, `testClasses`의 `UP-TO-DATE`는 구분한다. 기존 K1 도구 사용 중단 예정 경고를 확인했다.
- 전체 실행의 초안·발행 통합 시험은 28개다. `node --check`와 실제 HTTP 표본 307개·OpenAPI 위반 반례 526개를 통과했다. 독립 연결에서 잠금 대기를 관측한 발행 경합·작성권 철회·사진 상태 변경과, 중간 쓰기 및 실제 지연 FK 실패의 rollback을 다시 확인했다. 실제 소켓을 DB 잠금 대기 중 닫고 같은 명령의 확정 결과를 회수했다. 단순 응답 미소비는 이 단절 시험의 근거에서 제외했다. CNT-007 재측정은 미관찰 JDBC 2회·36B, 확정 JDBC 3회·27,039B였다. 제품 SQL 단발 실행은 각각 0.263ms·0.290ms였으며 공유 버퍼 hit 5·10과 read 0을 확인했다.
- `bootJar`를 재생성했고 패키지의 제품 클래스 482개가 컴파일 결과와 바이트 단위로 일치했다. JAR SHA-256은 `0f75839715f1a7a15c4f32af2d8575cb43feca9deed0559fa921cb7609fd6b8a`이다. 입력 217개가 실행 전후와 현재 파일에서 일치했고 매니페스트 SHA-256은 `e2a55962fa5f260ba294720300d1ae30963756a920ce5d66e4c4223d203bf574`이다. 원본 DDL·OpenAPI·FE/Web/보관 medium은 착수 커밋과 일치한다. 생성 및 JAR의 Flyway V1~V4는 기존 변환 규칙 및 직전 해시와 일치했다.
- 이번 전체 검사와 단계별 실행의 전용 DB 21개를 모두 종료했다. 관측한 loopback 임시 포트 51개에는 리스너가 없고 로컬 엔진의 컨테이너·볼륨은 각각 0개였다. 기존 `BE/build/supabase-stage7` 디렉터리를 확인했다. 실제 연결과 `supabaseTest`는 이번 실행 범위 밖이다. 명령·시각·JUnit XML·SQL 계획·파일별 해시·자원 대조는 `BE/build/reports/publish-stage7/full-01/` 및 `final-audit.json`에 있다.
- 착수 HEAD `b276b268`과 빈 스테이징을 유지했다. 제품과 검증 변경은 작업 트리에 있다.

## FE 연결과 후속

- 실제 발행 adapter는 CNT-005/CNT-004의 `storedVersion`과 제출 문서·옵션 snapshot을 UUID 명령에 함께 고정한다. 현재 FE mock의 문자열 명령 ID와 요청 작성자 표시는 서버의 권한이나 명령 ID로 사용하지 않는다.
- 성공 결과 불명 동안 제출용 사진 보호와 계정·세션 수명을 유지한다. `unresolved`는 편집 재개 신호로 해석하지 말고 같은 명령을 확인한다. 계정 전환·화면 이탈 뒤 늦은 응답은 폐기하고, 확정 결과를 받은 뒤 초안 목록과 본문/프로필의 캐시를 갱신한다. 서버 원본을 연결한 실제 기기에서 UI의 pending/error/uncertain/done 및 Close 처리를 검증한다.
- 실제 카탈로그·Supabase 프로젝트·Auth/Storage·FE·기기 연결은 후속이다. 다음 후보인 CNT-010은 계정·프로필 공개 표시·작성 중 멘션의 문맥과 검색 커서 계약을 기준으로 검토한다. 사진 준비와 업로드·hold API 및 파일 워커도 각자 승인된 묶음에서 연다.
- 조건부 9행·6사안 `CA-P03`, `MM-P01`, `MM-U01`, `NS-U01`, `NS-U02`, `NS-U03`을 유지한다. `CA-F17`과 `MM-F15`는 같은 `CA-P03`이다.

<a id="publish-rereview-20261212"></a>

## 추가 재검토와 커밋 인계 · 2026-12-12 KST

착수 HEAD `b276b268d78cca7759f116d51dde2d254850974d`, 빈 스테이징과 직전 전체 검사의 입력 217개를 대조했다. `BE-ARCH-001`·`BE-SEC-001`의 모듈 공개 계약과 본인 범위, `BE-TX-001~004`의 잠금·버전·재시도, `BE-DOC-001`의 한글 KDoc, `BE-QUERY-001`·`DB-INDEX-001`의 비용 근거 및 `DB-MIG-001`·`DB-DOC-001`의 DDL과 기존 적용 이력을 다시 확인했다.

- `publicationRejectsStaleVersionAfterConcurrentSave`는 PostgreSQL 잠금 대기를 관측한 뒤 저장을 먼저 확정했다. 대기 중이던 발행은 `VERSION_CONFLICT`를 반환했고 새로 저장한 문서와 편집 가능 상태가 보존됐다. 새 버전과 새 명령으로 발행됐다.
- `distinctPublicationCommandsSerializeAtVersionLimit`는 서로 다른 발행 명령의 잠금 대기를 관측했다. 한 명령만 최종 저장 버전 `9007199254740991`로 확정됐고 나머지는 `DRAFT_ALREADY_PUBLISHED`와 같은 글 ID를 받았다. 원래 명령을 재전송하고 결과를 조회해 동일한 결과를 확인했으며 상한에 도달한 별도 편집 초안에는 `VERSION_EXHAUSTED`가 반환됐다.
- `publicationRetriesCommitSerializationWithinBudget`는 전용 DB의 지연 트리거에서 커밋 직전 `40001`을 주입했다. 비트랜잭션 sequence로 각각의 시도를 세었다. 일회 실패 뒤 새 거래에서 성공해 글과 성공 기록이 하나만 남았다. 반복 실패는 총 두 번 시도하고 `503`·`sameOperation`을 반환했다. 실패한 초안과 관련 원본은 그대로였으며 CNT-007은 `unresolved`였다. 시험용 트리거·함수·sequence를 `finally`에서 제거했다. [회귀 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)

`rereview-01`은 `BE/`에서 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test bootJar integrationTest --tests com.kostolany.content.DraftApiIntegrationTest`를 2026-12-11 16:19:48~16:21:11 UTC에 실행해 종료 0이었다. 단위 71·KDoc 2·아키텍처 3·통합 31개로 총 107개가 통과했고 실패·오류·JUnit skip은 0이었다. 실제 HTTP 표본 325개와 OpenAPI 위반 반례 580개를 대조했다. CNT-007 조회는 `unresolved` JDBC 2회·36B, `committed` JDBC 3회·27,039B였다. 전체 639개와 별도 migration·스키마 주석 검사는 위 `full-01`에 기록했다.

직전 전체 실행과 비교해 Kotlin 통합 시험 파일 한 개를 보강했다. 제품 코드·OpenAPI·DDL은 직전 검증본과 일치한다. 입력 217개의 매니페스트 SHA-256은 `511b5ab8d6e9e917f43a627151921a1fae95eec3e238cfd403ccf9e9e5830cb9`다. `bootJar`는 `UP-TO-DATE`였고 JAR 해시·클래스 482개의 바이트·V1~V4의 해시를 재대조했다.

같은 로컬 소켓·고정 PostgreSQL 이미지·Corretto·Gradle Wrapper를 사용했다. 전용 DB `127.0.0.1:55000`, Spring `127.0.0.1:62584`, JWKS `127.0.0.1:62568`를 종료했다. 관측 포트 3개 모두 리스너가 사라졌고 로컬 엔진의 컨테이너·볼륨은 각각 0개였다. 기존 `BE/build/supabase-stage7` 디렉터리를 확인했다. 실행 및 대조 근거는 `BE/build/reports/publish-stage7/rereview-01/`에 있다.

다음 제품 범위와 검증 근거는 [CNT-010 편집기 멘션 후보](BACKEND_MENTION_RESULT.md#mentions-20261212)에 기록한다.
