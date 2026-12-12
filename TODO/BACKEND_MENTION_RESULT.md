<a id="mentions-20261212"></a>

# 서비스7 스물네 번째 묶음 · 편집기 멘션 후보

## A. 착수와 계약 대조

- 착수 HEAD `77ca844c7b4d4660ef543a6e580e3228e5da55ec`의 제목은 `feat: add draft publication and result lookup APIs`다. `main...origin/main [ahead 26]`였고 스테이징·미커밋 변경은 없었다. 이어지는 최근 커밋은 `b276b268`, `c9b39fc`, `3d2234e`다. 편집 직전에 대상의 Git 상태를 다시 확인했다. 직전 전체 639개·추가 107개는 발행 묶음의 근거다. [직전 발행 재검토](BACKEND_PUBLISH_RESULT.md#publish-rereview-20261212)
- 보관 PNG 02의 `@` 단독 입력 안내, 03의 이름·handle·사진을 표시한 동명이인 후보, 04의 본문 이름 삽입을 직접 열어 확인했다. 서버의 정렬·페이지·오류·영속성, Close·계정 전환 뒤의 늦은 응답, 발행·알림은 이 세 화면에 수록되지 않았다. [보관 분석 및 원본](<../medium/flows/Home/Publishing a story/Mentioning a user/ANALYSIS.md>)
- FE는 `editorModel.mentionQuery`의 UTF-16 범위, `MentionSuggestions`의 공개 Directory와 타이머 정리, `DirectoryProvider`의 실패·재시도와 소스 수명, `StoryEditorScreen`의 현재 문서·선택 대조, `DocumentReader`의 작가 ID 이동을 구현해 둔다. 삽입·편집의 위치와 동명이인은 `editorMentions.test.ts`·`editorModel.test.ts`, 저장·발행과 종료 수명은 `draftSession.test.ts`·`publishing.test.ts`로 대조했다. 180ms는 기존 화면의 debounce다. [멘션 UI](../FE/src/features/editor/MentionSuggestions.tsx) · [삽입 모델](../FE/src/features/editor/editorModel.ts) · [본문 이동](../FE/src/features/editor/DocumentReader.tsx)

## B. CNT-010 제품 경로와 설계 판단

- `REQ-WRITE-003`의 멘션 → `GET /v1/mention-candidates` → `MentionCandidatesPage`·`MentionCandidate` → DB-ACC-02 `profile`, DB-ACC-01 `app_user.created_at`, DB-CAT-05 `global/mention_directory` → `content` Controller/서비스와 `account`·`catalog` 공개 query → 실제 HTTP/PostgreSQL 시험을 연결한다. JWT subject는 기존 `AccountAccess`에서 AppUser로 확인하고 `account` SQL은 공개 표시·가입 시각·버전만 선택한다. [기능 요구](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [상세 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-010) · [제품 Controller](../BE/src/main/kotlin/com/kostolany/server/content/api/MentionCandidatesController.kt) · [조회 서비스](../BE/src/main/kotlin/com/kostolany/server/content/application/MentionCandidateQueries.kt)
- 원시 `q`의 1~100 UTF-16 경계와 ECMAScript 공백·`@`를 검사한다. 영어 소문자 변환 뒤 `.`과 `-`만 제거하고 리터럴 부분 일치를 적용한다. 원시 빈 문자열에는 `QUERY_REQUIRED`를, 원시 `.-`에는 빈 비교 키에 대한 부분 일치 결과를 적용한다. 후자는 기존 FE의 `includes`와 일치한다. DB 제약이 허용하는 빈 handle은 OpenAPI와 저장의 nonempty 요건을 맞추기 위해 누락과 동일하게 UUID로 대체하며 CNT-005도 같은 규칙을 사용한다. [공개 계정 계약](../BE/src/main/kotlin/com/kostolany/server/account/application/PublicProfiles.kt) · [초안 저장](../BE/src/main/kotlin/com/kostolany/server/content/application/DraftCommands.kt)
- `REPEATABLE_READ`에서 계정·공개 프로필·배치를 읽는다. 전체 공개 후보의 ID·가입 시각·프로필 버전·이름·handle·사진과 전체 멘션 배치의 ID·대상·위치·버전을 고정 순서로 SHA-256 처리한다. 검색 조건과 무관한 공개 변경도 동일 사전의 다음 페이지를 만료시킨다. 정렬 기준은 배치 위치·배치 ID, 이후 미배치 가입 시각·작가 UUID이며 이름 collation을 사용하지 않는다. 기존 HMAC 커서는 경로·actor·원래 `q`·limit과 지문을 사용한다. 커서에는 비교 문맥 해시·사전 해시·마지막 UUID만 들어간다. 다른 문맥에는 `INVALID_CURSOR`, 같은 문맥에서 사전이 바뀌면 `CATALOG_CHANGED`와 `reload`를 보낸다. [공개 투영 SQL](../BE/src/main/kotlin/com/kostolany/server/account/infrastructure/PublicProfileRepository.kt) · [공통 커서](../BE/src/main/kotlin/com/kostolany/server/shared/infrastructure/SnapshotPages.kt)

## C. 저장·발행·읽기와 경합

- 후보 응답으로 얻은 공개 이름·UUID·대체 handle과 이모지가 앞선 UTF-16 범위를 CNT-005에 보내 `app.document_reference`의 동일 값을 확인했다. 프로필 이름·handle 변경 뒤 새 검색은 현재 표시를 반환했고, 기존 문서의 문자·위치와 draft 참조는 유지됐다. 변경 전 표시로 새로운 멘션을 추가하면 `MENTION_TARGET_CHANGED`였다. 이 동안 `notification`·`outbox_event` 행 수는 동일했다.
- CNT-006은 같은 멘션을 발행 리비전에 옮겼고 CNT-007은 `committed`로 같은 문서를 복원했다. 실제 본문 응답과 발행 참조에 동일 UUID·UTF-16 범위가 있었고, 본문에 있는 UUID로 공개 작가 경로를 조회하면 이름 변경이 반영됐다. [HTTP 및 PostgreSQL 통합 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)
- 독립 관리 연결의 프로필·배치 변경을 애플리케이션 JDBC의 실제 다음 SELECT 직전에서 latch로 겹쳐 실행했다. 진행 중 요청은 계정 조회에서 시작한 기존 스냅샷을 사용했고 다음 요청은 같은 커서를 만료시켰다. 새 요청·별도 연결에서 커밋된 이름·순서를 재확인했다. 잠금으로 쓰기를 지연시키지 않았으며 응답 도착 순서를 커밋 근거로 사용하지 않았다. 전용 DB에서 공개 프로필 SELECT 권한을 회수하면 빈 검색 성공과 달리 503이 반환됐고 권한을 복구했다.

## 규칙과 검증 범위

| 규칙·수용 기준 | 구현과 확인 근거 |
| --- | --- |
| `BE-ARCH-001`, `BE-SEC-001` | Controller → content application → account/catalog 공개 query, 인증·미초기화·다른 계정 커서·공개 필드 테스트와 아키텍처 검사 |
| `API-LIST-001`, `API-COMPAT-001`, `CA-AC05·06` | 정렬·동명이인·페이지 끝·독립 연결 스냅샷·오류, 실제 OpenAPI 응답과 스키마 위반 반례, 초안에서 발행 원문 및 현재 공개 신원까지 연결 |
| `BE-QUERY-001`, `DB-INDEX-001`, `CA-E01` | 실제 제품 JDBC 시도·성공, 응답 바이트, 지문 시간, 전용 PostgreSQL의 실행 계획을 사용한다. 실제 카탈로그 및 운영 부하 검증은 CA-E01에 남는다. |
| `BE-DOC-001`, `DB-MIG-001`, `DB-DOC-001` | 한글 KDoc 검사, PostgreSQL migration·스키마 주석 검사, 기존 DDL·OpenAPI·패키징 migration 및 해시 대조 |

## 실행 환경과 단계별 기록

- `BE/`에서 Corretto 21.0.5와 Gradle Wrapper 8.14.3을 사용했다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`의 Docker Engine 28.5.1과 고정 `docker.io/library/postgres:17.12-bookworm` 이미지 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`을 확인했다. Docker context 환경 변수는 제거했다. `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`로 전용 컨테이너를 생성·직접 정리했다. 시작 전 컨테이너와 볼륨 각각 0개였으며 `BE/build/supabase-stage7`이 존재했다.
- 전용 DB `kostolany_integration_stage7`은 PostgreSQL 17.12·UTF8이며 데이터는 컨테이너의 `/var/lib/postgresql/data`에 둔다. `fixture_admin`은 합성 선행 자료를 구성하고 `foundation_migration`이 Flyway를 적용한다. HTTP 실행은 `foundation_runtime`을 사용한다. Spring·JDBC·JWKS는 loopback 임시 포트다.

| 실행 | 2026-12-12 UTC | 명령과 결과 |
| --- | --- | --- |
| `b-01` | 00:28:28~00:31:26 | `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest integrationTest --tests 'com.kostolany.content.DraftApiIntegrationTest.mentionCandidates*'` 종료 0. 실제 멘션 HTTP/PG 2개, OpenAPI 표본 52개·위반 반례 165개. DB 55000·Spring 64457·JWKS 64431을 전용으로 사용하고 종료했다. |
| FE 기준선 | 00:31:00~00:31:55 | `FE/`의 기존 `node_modules/.bin/jest --runInBand --no-cache --watchman=false --runTestsByPath`로 `editorMentions`, `editorModel`, `draftSession`, `publishing`, `DocumentReader`, `DirectoryProvider` 기존 시험을 실행했다. iOS·Android 설정의 12개 스위트·58개 통과, 종료 0이다. 물리 기기와 실제 HTTP adapter 검증은 후속이다. |
| `c-01` | 00:32:01~00:33:25 | `b-01`과 같은 Gradle gate에서 `--tests 'com.kostolany.content.DraftApiIntegrationTest.mentionCandidateFlowsThroughSnapshotAndPublication'`을 실행해 종료 0. 저장·발행·읽기 통합 1개, OpenAPI 표본 9개·위반 반례 35개. DB 55001·Spring 64613·JWKS 64601을 종료했다. |
| `d-01` | 00:33:55~00:35:08 | 같은 Gradle gate에서 `--tests 'com.kostolany.content.DraftApiIntegrationTest'`를 실행해 종료 0. 조회 비용을 포함한 초안·발행·멘션 통합 35개, OpenAPI 표본 390개·위반 반례 812개. DB 55002·Spring 64681·JWKS 64673을 종료했다. |
| `full-01` | 00:35:16~00:40:52 | `./gradlew --no-daemon --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar` 종료 0. 제품 78개 등록을 확인했다. 초안·발행·멘션 시험의 DB 55005·Spring 57329·JWKS 57303을 종료했다. |

`BE/build/reports/mention-stage7/`에 각 Gradle 명령·시각·종료 코드·소스 파일별 SHA-256·JUnit XML·HTTP 검사 결과를 보관하고 FE 기준선은 `fe-reference.json`에 보관한다.

## D. 조회 비용과 별도 재검토

`d-01`은 소량 프로필 52개·멘션 배치 2개에 합성 프로필 1,200개와 배치 720개를 추가했다. `ANALYZE` 뒤 프로필 1,252개 중 799개가 검색에 맞았고 전체 배치 722개 중 멘션 배치는 242개였다. 전용 runtime의 SELECT 권한과 app CREATE·auth USAGE 권한 부재를 확인했다. HTTP의 성공 JDBC 쿼리 텍스트와 바인딩으로 같은 runtime 역할의 읽기 전용 연결에서 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`을 실행했다.

| 요청 | 항목 | JDBC 시도/성공 | HTTP 본문 | 전체 지문 | 프로필 SQL | 배치 SQL |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 소량 첫 페이지 | 1 | 3/3 | 265 B | 0.34 ms | 0.161 ms | 0.055 ms |
| 대표 기본 | 20 | 3/3 | 2,987 B | 5.55 ms | 1.517 ms | 0.230 ms |
| 대표 최대 | 100 | 3/3 | 13,387 B | 4.33 ms | 1.689 ms | 0.226 ms |
| 대표 최대 후속 | 100 | 3/3 | 13,387 B | 4.49 ms | 1.726 ms | 0.234 ms |

- 3회는 AppUser 조회, 공개 프로필 일괄 조회, 멘션 배치 일괄 조회다. 응답 크기는 반환 항목에 따라 늘고 항목별 JDBC 호출은 없었다. 사전 지문을 보장하려면 매 페이지에서 전체 원본을 읽고 해시해야 하므로 기본·최대·후속에서 전체 사전 비용이 남는다.
- 프로필은 `profile`·`app_user`의 순차 스캔, Hash Join, 가입 시각·UUID 정렬을 사용했다. 대표 SQL의 공유 버퍼 hit 40, 소량 hit 8, read 0이었다. 배치는 소량에서 `db_cat_05_ix_31`(대표 자료에서 49,152 B)과 증분 정렬을 사용했다. 대표 자료에서 722행 중 480행을 제외한 뒤 242행을 정렬했고 hit 18, read 0이었다. 검색 인덱스나 별도 캐시를 추가해도 지문의 전체 읽기 비용은 남으므로 현 자료에서는 기존 인덱스를 유지했다. 실제 카탈로그 규모·운영 p95는 `CA-E01`에서 다시 확인한다. 실행 계획 원본은 `d-01/measurement.json`이다.
- 별도 재검토에서 DB가 허용하는 빈 handle과 OpenAPI·저장의 nonempty 조건, 원시 `.-`와 원시 빈값의 차이를 대조했다. 빈 handle은 조회와 저장의 공통 대체 규칙을 적용해 실제 발행까지 검증했다. 검색에 나타나지 않는 공개 프로필 변경의 커서 만료와 인증 원본 노출, 항목별 쿼리·새 데이터 원본·잠금 추가 여부도 확인했다.

### 전체 검사와 자원 종료

- JUnit 646개를 이번에 실제 실행했다. 단위 71개, 통합 565개, migration 4개, schemaComment 1개, 아키텍처 3개, 한글 문서 2개이며 실패·오류·JUnit skip은 각각 0이다. 단계별 Gradle 실행은 모두 종료 0이었다. `full-01`은 `bootJar`를 실제 재생성했다. Gradle 플러그인 설정 검사의 `SKIPPED`, Java `NO-SOURCE`, `testClasses` 라이프사이클의 `UP-TO-DATE`, 기존 Kotlin K1 API 폐기 예정 경고는 JUnit 결과와 구분한다. 승인 범위의 일반 PostgreSQL 검사는 모두 실행했고 `supabaseTest`는 미실행이다.
- 전체 재실행에서도 초안·발행·멘션 통합 35개와 실제 HTTP OpenAPI 표본 390개·위반 반례 812개를 확인했다. `node --check BE/validation/draft-contract.cjs`와 `git diff --check`는 종료 0이었다. 기본·최대·후속 페이지는 각각 3회와 같은 응답 크기를 재현했고 전체 지문 계산은 약 3.16·2.77·2.62 ms였다. [비용 원본](../BE/build/reports/mention-stage7/full-01/measurement.json)
- 실행 전후와 현재 소스 입력 219개가 일치한다. 파일별 SHA-256과 원본 DDL 4개·OpenAPI·기존 V1~V4의 해시는 `final-audit.json`에 기록했다. 소스 매니페스트는 `471525f39282909d670d0642453a9d68d1f52921a39d39c6fd0b9ad4693139ed`, 재생성 JAR은 `75e579768c63488c9b07aaad828f9582c993ce02e3aa57d2fbc0a761023e5eed`다. 패키지 제품 클래스 492개가 컴파일 결과와 바이트 단위로 일치했다. 기존 DDL·OpenAPI·Flyway V1~V4·FE/Web/보관 medium은 착수본과 일치한다.
- 단계별·전체 전용 DB 20개를 명시 종료했으며 관측한 loopback 포트 48개에 남은 리스너는 0이다. 실행 중 Docker inspect에서 `127.0.0.1` 포트 바인딩과 `/var/lib/postgresql/data` 전용 볼륨을 확인했다. 종료 후 로컬 엔진의 컨테이너와 볼륨은 각각 0개였고 기존 `BE/build/supabase-stage7` 디렉터리를 보존했다. 착수 HEAD·빈 스테이징을 유지하고 변경은 작업 트리에 둔다. [파일·자원 감사](../BE/build/reports/mention-stage7/final-audit.json)

## 실제 연결과 후속

- FE adapter는 현재 `@` 문맥과 UTF-16 위치, 문서 세대, 계정·화면 수명을 선택 시 다시 비교한다. 빈 원시 검색은 입력 안내로 표시한다. 후보의 canonical UUID, 이름·handle을 문서 snapshot으로 저장하고 nullable 사진은 공개 자산 참조 경로로 연결한다. 검색어·계정이 바뀌면 커서를 초기화한다. `CATALOG_CHANGED`는 첫 페이지부터 다시 읽고 닫힌 화면 또는 옛 편집 위치·계정의 응답은 폐기한다. 기존 UI는 보존했다.
- 실제 카탈로그 반입, Supabase 프로젝트·Auth/Storage, FE 연결·기기 검증은 후속이다. 사진 후보·준비·업로드·hold·정리 등 AST는 별도 묶음이며 먼저 기존 파일 계약과 공급자·파일 수명 경계를 대조한다. 서비스8~10은 미착수다. 조건부 9행·6사안 `CA-P03`, `MM-P01`, `MM-U01`, `NS-U01`, `NS-U02`, `NS-U03`을 유지한다. `CA-F17`과 `MM-F15`는 같은 `CA-P03`이다.

<a id="mentions-rereview-20261212"></a>

## 추가 재검토와 커밋 인계 · 2026-12-12 KST

- 착수 HEAD `77ca844`에서 빈 스테이징과 기존 13개 작업 경로를 확인했다. `BE-ARCH-001`·`BE-SEC-001`에 따른 공개 모듈 계약과 인증·조회 투영, `API-LIST-001`·`API-COMPAT-001`의 커서·입출력, `BE-QUERY-001`·`DB-INDEX-001`의 쿼리와 실행 계획, `BE-DOC-001`과 `DB-MIG-001`·`DB-DOC-001`의 KDoc·패키지 migration·스키마 경계를 대조했다.
- SQL로만 재현하던 프로필 변경 검증에 실제 `PUT /v1/me/profile` 사진 제거를 추가했다. 앞 페이지 커서로 다음 페이지를 조회하던 중 공개 프로필 SQL 직전에서 요청을 멈추고, 별개 HTTP 쓰기와 독립 DB 읽기로 사진 제거의 커밋을 확인했다. 진행 중인 응답은 기존 지문과 사진 ID를 반환했고, 커밋 뒤 옛 커서는 `409 CATALOG_CHANGED`로 거절했다. 첫 페이지부터 다시 조회해 같은 작가 UUID와 `photoAssetId=null`, 마지막 페이지를 확인했다. 정상 커서의 페이로드를 유지한 채 서명만 바꾸면 `400 INVALID_CURSOR`였다. [회귀 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)
- `rereview-01`은 `BE/`에서 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test bootJar integrationTest --tests com.kostolany.content.DraftApiIntegrationTest --tests com.kostolany.account.AccountApiIntegrationTest`를 2026-12-12 01:01:38~01:04:12 UTC에 실행해 종료 0이었다. 단위 71·한글 문서 2·아키텍처 3·실제 HTTP/PostgreSQL 통합 62개로 총 138개를 실행했고 실패·오류·JUnit skip은 0이었다. 초안·발행·멘션의 HTTP 표본 396개와 반례 844개를 대조했다. `node --check`와 `git diff --check`도 통과했다. 이전 전체 646개와 migration·스키마 주석 검사의 근거는 위 `full-01`에 보존한다.
- 전체 실행 대비 검사 입력 219개 중 초안 통합 시험 파일 하나가 달라졌다. 제품 코드·DDL·OpenAPI는 전체 검증본과 일치한다. `bootJar`는 `UP-TO-DATE`이고 기존 JAR SHA-256·제품 클래스 492개·V1~V4를 바이트 단위로 대조했다. 이번 입력 매니페스트 SHA-256은 `5b132a1ec717d7bfe250a7b0e16d1a41f97feb37899e766c8bc1f0fd41df9687`이다.
- 같은 Corretto·Gradle Wrapper·로컬 Docker 소켓과 고정 PostgreSQL을 사용했다. 계정 시험은 DB 55000·Spring 61630·Auth/JWKS 61615, 콘텐츠 시험은 DB 55001·Spring 61907·JWKS 61900을 loopback으로 사용했다. 전용 DB 2개를 종료했고 컨테이너·볼륨·관측 포트 리스너는 각각 0이었다. `BE/build/supabase-stage7`을 보존했다. [이번 실행 감사](../BE/build/reports/mention-stage7/rereview-01/audit.json)
- 실제 카탈로그 규모의 비용과 공통 분산 호출량 제한·429는 운영 검증 항목으로 남긴다. [계정 운영 경계](BACKEND_ACCOUNT_RESULT.md#account-final-review)

다음 묶음의 사진 후보 조회와 공급자 격리 검증은 [AST-001 결과](BACKEND_ASSET_CANDIDATES_RESULT.md#asset-candidates-20261212)를 따른다.
