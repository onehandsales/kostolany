# 서비스7 서른 번째 묶음 Unsplash 외부 사진 준비와 선택 사용 기록

<a id="unsplash-preparation-20261213"></a>

## A. 착수·계약 대조

착수 HEAD는 `93af938348008dcec069ee714c96c87b4346ff8c` (`feat: add asset hold lifecycle APIs`)였다. 앞선 커밋은 `8120f85`, `743850d`, `395fedf`, `95734ee`였으며 초기 스테이징과 작업 트리에 변경 항목은 없었다. 해당 경로의 별도 `AGENTS.md`는 발견되지 않았다. 직전 708개 시험, 85/115개 매핑, 실패·수정 이력은 [AST-005/006 인계](BACKEND_ASSET_HOLD_RESULT.md#asset-hold-review-20261213)에 보존했다.

[프로젝트 범위](../AGENT/PROJECT_SCOPE.md)와 [서비스 실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md), [Software 규칙](../AGENT/SOFTWARE_AGENT/README.md), [기능 명세](../AGENT/DESIGN/FUNCTIONAL_SPEC.md), [API 윤곽](../AGENT/DESIGN/API_OUTLINE.md), [외부 사진·전송·보존 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md), [AST 상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-001), [DB-AST-01/02](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md#db-ast-01), [통합 추적](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)을 대조했다. 기존 AST-001/002의 공급자·서명·재접수와 AST-003/007의 로컬 준비·조회, AST-004 및 hold의 소유권·참조 계약을 각각 확인했다. [후보와 토큰](BACKEND_ASSET_CANDIDATES_RESULT.md) · [준비 접수](BACKEND_ASSET_PREPARATION_RESULT.md) · [로컬 검증](BACKEND_ASSET_CONFIRMATION_RESULT.md) · [읽기 권한](BACKEND_ASSET_ACCESS_RESULT.md)

보관 편집 흐름에서 검색과 사진가 이름(05), 삽입 중 로딩(06), 본문 표시(07)를 실제 화면으로 확인했다. FE 선택은 `ImagePickerSheet`가 처리하고 `useImageInsertion`은 작업 세대와 abort를 검사해 늦게 완료한 결과의 lease를 반납한다. 기기 이미지 원본은 로컬 자료와 fixture를 구분한다. 전송·재시도·회수의 상태는 서버 계약 §5.1·5.2·5.5에서 확인했다. [보관 분석과 화면](<../medium/flows/Home/Publishing a story/ANALYSIS.md>) · [편집기 선택](../FE/src/features/editor/ImagePickerSheet.tsx) · [삽입](../FE/src/features/editor/useImageInsertion.ts) · [기기 원본](../FE/src/features/editor/createDeviceEditorImageSource.ts)

2026-12-13에 Unsplash의 공식 문서를 열람했다. 단일 사진 조회는 `GET /photos/:id`이며 서버 요청에는 Client-ID와 API 버전을 사용한다. 선택 사용 기록은 선택 응답의 `links.download_location` 경로와 원본 query에 요청하고, 편집기 표시는 사진의 `urls`와 사진가·Unsplash 출처 링크를 사용한다. 선택 전 탐색과 사진 수신 URL은 기록 전송과 구분된다. 공식 확인은 문서 열람이며 검증 실행에는 로컬 대역을 사용한다. [Unsplash API](https://unsplash.com/documentation) · [선택 사용 기록](https://help.unsplash.com/en/articles/2511258-guideline-triggering-a-download) · [직접 URL 표시](https://help.unsplash.com/en/articles/2511271-guideline-hotlinking-images) · [출처](https://help.unsplash.com/en/articles/2511315-guideline-attribution)

## B. 외부 사진 준비

`UnsplashPreparation`과 `UnsplashPreparationRepository`는 소유자 → 준비 → 자산 순으로 잠근다. 준비 claim 커밋 뒤 단일 사진 메타데이터를 읽고, 결과 커밋 때 현재 lease token과 DB 시각을 다시 검사한다. 이전 작업 결과와 준비 마감 뒤 결과는 사진을 완료로 만들 수 없다. 24시간 준비 기한과 ready 뒤 7일 준비 보호를 DB 시각으로 적용한다. 외부 사진은 검증된 URL·치수·출처를 저장하고 실제 로컬 바이트를 요구하는 필드는 null로 둔다. 준비 상태·자산은 같은 거래에서 확정한다. 별도 준비와 장기 전송 기록은 현재 AST-002/007/004 계약에서 이어진다.

## C. 선택 사용 기록

`UnsplashUsage`와 `UnsplashUsageRepository`는 기존 `app.asset_preparation.provider_event_*`만 변경한다. owner와 preparation을 직렬화한 뒤 전송 시도와 토큰을 커밋하며 외부 HTTP에는 DB 연결이나 잠금을 유지하지 않는다. 독립 전송 adapter는 Boot 의존 관리대로 Apache HttpClient 5.5.2를 사용한다. 서버 지정 원점·검증된 사진 경로·원본 query에만 한 번 요청하며 자동 재시도·redirect·협상 재전송을 구성에서 끈다. HTTP 응답의 사진 주소나 본문을 사용하지 않고 최종 헤더에서 판정한다. 요청 시간 예산은 기존 설정과 10초 중 작은 값이다. [HTTP 클라이언트 설정 근거](https://hc.apache.org/httpcomponents-client-5.5.x/current/httpclient5/apidocs/org/apache/hc/client5/http/impl/classic/HttpClientBuilder.html)

확인한 200의 DB 쓰기만 같은 토큰으로 재시도한다. 실행 프로세스가 그 확인 증거까지 잃으면 이미 커밋해 둔 sending을 복구 판단에 사용한다. 전송 가능한 장애는 unknown으로 보존하고, 직결 연결에서 미전송을 입증한 장애만 기존 다음 시각과 총 5회 예산을 적용한다. 명확한 응답 거절과 소진은 blocked로 기록한다. 승인된 요청 수와 공급자의 실제 집계 횟수는 서로 다른 지표다.

## D. 결과 불명·보존·검증

보존 판단은 DB 시각과 현재 준비 원본을 사용한다. sending은 전송 시작 후 30초부터 원래 토큰을 보존한 unknown으로 전환한다. 지연 200은 원래 토큰과 열린 증거 상태에서 받는다. sent와 unknown/blocked의 각 30일 보존 기준이 성립하고 사진 준비가 종결됐을 때만 내부 호출 자료를 제거한다. 범위는 해당 전송의 메타데이터 정리까지다. 기기 복구에 선행하는 파일 정리·hold 자동 만료와 실제 공급자 설정은 기존 후속 범위를 따른다.

| 규칙 | 변경과 검증 위치 |
| --- | --- |
| BE-ARCH-001/002·BE-SEC-001·API-SEC-001·API-COMPAT-001 | 기존 AST 경로·계정 소유권·OpenAPI를 유지하고 전송·검증은 assets worker와 공급자 adapter로 분리한다. |
| BE-TX-001~004·SB-FILE-001·CA-AC11 | 준비·사용 기록의 독립 상태, 짧은 DB 거래, 소유자 잠금, 지연 토큰, 실패 복구와 전송 횟수를 HTTP 대역·PostgreSQL로 대조한다. |
| BE-QUERY-001·DB-INDEX-001·DB-MIG-001·BE-DOC-001 | 기존 제약과 후보 인덱스, 측정, Gradle gate, 한글 KDoc으로 검증한다. |

`REQ-WRITE-003`의 사진 선택·삽입은 AST-001의 `ImageCandidate`, AST-002의 `AssetPreparationResult`, AST-007의 `Preparation`, AST-004의 `AssetAccess`로 이어진다. `UnsplashPreparation`은 DB-AST-01의 `asset`과 DB-AST-02의 `asset_preparation`에서 원본을 얻는다. 사진의 URL과 출처가 보유·초안·발행을 지나 본문에서 유지되는 근거는 `unsplashWorkerPreparesExternalAssetForEditingAndReading`이다. `NFR-003/004/005/007/009` 및 `CA-AC17`의 응답 불명·권한·보존은 `UnsplashUsage`와 동일 준비 원본에 있는 event 상태가 담당한다. `unsplashUsageClaimSerializesWithoutHoldingTransactionDuringHttp`, `unsplashUsageRetriesOnlyDatabaseAfterConfirmedReceipt`, `unsplashUsageRecoversOnlyOriginalTokenAndPurgesTerminalEvidence`에서 실제 전송 수와 DB 상태를 함께 확인한다. [쓰기 요구](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [제품 통합 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt)

기존 인덱스의 범위를 확인하기 위해 아직 마감·재시도 시각이 오지 않은 합성 준비 1,500건에 실제 claim 가능한 사진 한 건을 추가했다. 준비·전송·회수 한 차례에서 JDBC 조회 22회, 쓰기 7회와 대역 HTTP 2회를 관측했다. 처리 뒤 같은 SQL에 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`을 적용해 준비 `db_ast_02_ix_4/7`, 전송 `db_ast_02_ix_5`, 회수·정리 `db_ast_02_ix_6/9/11/5` 사용을 확인했다. 이 자료의 세 후보 조회에서 결과는 0건이고 공유 버퍼 hit는 집중 실행에서 9·4·94, 최종 실행에서 8·4·95였다. 이 측정은 해당 합성 분포의 후보 스캔과 한 건 처리 비용을 설명한다.

## E. 실행과 인계

실행은 `BE`에서 Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1로 진행했다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 실행에 지정했다. 고정 PostgreSQL 이미지는 `docker.io/library/postgres:17.12-bookworm`이고 pull digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이었다. 시험 역할로 PostgreSQL 17.12·UTF8·Etc/UTC와 `foundation_runtime`의 app USAGE·준비 UPDATE, app CREATE·auth USAGE 제한을 확인했다. DB는 `kostolany_integration_stage7`, 컨테이너 전용 볼륨은 `/var/lib/postgresql/data`다. DB·Spring·Auth/JWKS·공급자 대역은 `127.0.0.1` 임시 포트에 둔다. 직접 검사 결과는 `BE/build/reports/asset-unsplash-stage7/local-runtime.txt`에 있다.

| 실행 | 2026-12-13 UTC, 종료 코드 | 결과 |
| --- | --- | --- |
| `preparation-01` | 06:07:51~06:09:40, 0 | `integrationTest --tests 'com.kostolany.assets.ImageCandidatesIntegrationTest.unsplashWorkerPreparesExternalAssetForEditingAndReading'`. 실제 토큰·AST-002→007→004, 준비 보호 및 pending 유지 확인. |
| `usage-01` | 06:12:37~06:15:55, 0 | `integrationTest --tests 'com.kostolany.assets.ImageCandidatesIntegrationTest.unsplash*'` 통합 5개. 사용 기록 성공 뒤 DB 재확정, 소켓 단절, 4xx/429/5xx, 미전송 한도와 지연·종결을 확인. |
| `format-01` | 06:17:21~06:17:42, 0 | 지정한 Kotlin·Gradle 파일만 formatApply로 정리. |
| `focused-01` | 06:17:42~06:18:30, 1 | `formatCheck koreanDocCheck architectureTest integrationTest --tests 'com.kostolany.assets.ImageCandidatesIntegrationTest'`. 설정 속성 getter 두 곳의 KDoc 누락으로 중단됐으며 아키텍처·통합 시험은 시작되지 않았다. 불변 설정의 초기화 값으로 고쳤다. |
| `format-02` | 06:19:06~06:19:20, 0 | 바뀐 파일만 `formatApply`. |
| `focused-02` | 06:19:20~06:22:23, 0 | `focused-01`과 같은 명령을 재실행했다. 사진 통합 68개, KDoc 2개, 아키텍처 3개 통과. 실패·오류·JUnit skip 모두 0. |
| `full-01` | 07:06:23~07:13:42, 0 | `--continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`. 720개 통과. 재검토 중 전송 adapter와 통합 시험 소스가 바뀌었으므로 이 실행은 수정 전 컴파일 결과로 집계한다. |
| `format-03` | 07:13:45~07:13:53, 0 | 전송 adapter와 통합 시험을 포함한 지정한 파일만 `formatApply`로 확인. 포맷 변경 없음. |
| `full-02` | 07:13:53~07:23:07, 0 | `full-01`과 같은 명령을 최종 소스로 실행했다. 입력 해시는 실행 전후 일치했다. 실행 항목 15개를 실제로 처리했다. |

추가 검토에서 한 건의 DB 확정 실패가 다른 event의 발송까지 지연시키는 순서를 보완했다. 이전에 받은 응답은 DB 확정만 다시 실행하고, 개별 확정이 계속 실패해도 다음 발송 기회는 유지한다. 미확정 결과가 16건에 이르면 새 시도를 늦춘다. 기록 상태는 기존 사용자용 준비 버전·오류·보호 기한과 분리해 유지한다.

전송 분류를 다시 검토해 TLS 핸드셰이크 예외만 관찰한 경우를 `unknown` 분기로 옮겼다. 그 예외만으로는 요청을 쓰기 전에 실패했다고 입증할 수 없다. 전용 소켓 대역에서는 `GET ` 접두부만 확인한 뒤 연결을 끊고, DB 불명 상태와 두 번째 연결이 생기지 않는지를 별도로 시험한다.

최종 JUnit **721개**가 통과했다. 단위 76개, 정규 PostgreSQL 통합 635개, 아키텍처 3개, 한글 KDoc 2개, migration 4개, schema comment 1개에서 실패·오류·JUnit skip은 모두 0이었다. 통합에는 사진 69개와 이번 Unsplash 시험 13개가 포함된다. 실제 HTTP 표본 657개를 AST-001~007 OpenAPI와 대조하고 위반 반례 2,713개를 거절했다. Spring 제품 매핑은 85/115개다. 필수 gate 전체와 `bootJar`가 실행됐으며 `testClasses` 집계는 `UP-TO-DATE`, Gradle Kotlin 플러그인 진단은 `SKIPPED`로 표시됐다. DB 시험은 모두 실행했다. 계약 검사기는 기존 코드를 사용했다.

| 비교 대상 | SHA-256 |
| --- | --- |
| 소스·Gradle·검사 입력 249개 목록 | `22759b81e883237f7cef2a28e32d244a06283cd04385737cacca572f4bf1256a` |
| 재생성 JAR | `d18f8c7113e6fb325463d14d8084907c540d03832bb335013df72f37757211e4` |
| 원본 `000_prerequisites.sql` | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| 원본 `010_confirmed_structure.sql` | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| 원본 `020_conditional_measurement.sql` | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| 원본 `030_internal_support.sql` | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |
| 통합 OpenAPI | `e54065a9f550e811d724e260fa51d88aefeb7187a626659d44183bd00dd2f237` |

JAR의 제품 클래스 610개는 컴파일 결과와 바이트 일치했다. 원본 DDL·패키지 Flyway V1~V4·OpenAPI의 해시는 인계 검증본과 일치했다. FE/Web/보관 medium과 별도 편집기 설정 경로에는 작업 트리 변경이 없었다. 사진 통합의 PostgreSQL은 55019, 기본 Spring은 58182, JWKS는 58172, 공급자 대역은 58173, 소켓 단절 대역은 59128에서 루프백에 연결됐다. 전체 실행에 걸쳐 만든 전용 DB 39개를 종료했다. 마지막 확인에서 로컬 Docker 컨테이너·볼륨은 각각 0개, 관측 포트 114개의 리스너는 0개였다. 기존 `BE/build/supabase-stage7` 디렉터리는 같은 inode로 보존했다. 비교 근거와 실행별 명령·시각·해시·계획은 `BE/build/reports/asset-unsplash-stage7/final-audit.json`과 실행 디렉터리에 있다.

FE 실제 연결에서는 `AST-002 → AST-007 → AST-004`를 같은 선택 식별자에 결속한다. 성공 응답을 잃으면 같은 operationId로 준비를 복구한다. 취소·계정 전환 이후 늦게 온 결과는 현재 화면에 연결하지 않으며, 편집기에 사진가와 Unsplash 링크를 표시한다. 사용 기록의 `unknown`·`blocked`는 내부에 유지한다. 실제 공급자 승인·표시·전송 실패 분류·부하·기기의 검증은 후속이다. 자동 만료·GC 전에 기기 bytes/hash 보관과 복구를 검증한다. 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03이 유지되며 CA-F17과 MM-F15는 같은 CA-P03이다.

<a id="unsplash-preparation-review-20261213"></a>

## F. 커밋 전 추가 재검토

착수 HEAD는 `93af938348008dcec069ee714c96c87b4346ff8c`였다. 스테이징은 비어 있었고 앞선 구현의 14개 파일만 작업 트리에 있었다. 변경마다 해당 경로를 확인했다. 적재용 PostgreSQL 17.12 이미지는 E절의 고정 digest와 일치했다. 다시 확인한 재현 DB 소켓은 `127.0.0.1:55000`이고 데이터 경로는 전용 볼륨의 `/var/lib/postgresql/data`였다. PostgreSQL 17.12, `UTF8`, `Etc/UTC`, `foundation_runtime`의 app USAGE·준비 UPDATE 및 app CREATE·auth USAGE 제한을 직접 재확인했다.

- **BE-TX-001~004와 CA-AC17.** 기존 흐름에서는 후보 한 건의 임대 또는 회수 거래가 커밋 시 실패하면 이후 후보 처리도 종료됐다. 준비·발송 작업자가 후보별 실패를 해당 거래의 경계에서 기록하고 다음 후보를 검사하도록 수정했다. 실패한 claim의 토큰·횟수는 롤백되며 공급자 호출 권한은 해당 거래의 성공 커밋 뒤에만 생긴다. 회수는 다음 행으로 계속하고 발송 작업과 별도의 예약 메서드에서 수행한다. 중단된 배치를 그대로 재시작하는 방식은 선두 행의 동일 장애에 반복해서 막혀 채택하지 않았다. 로그는 준비 식별자와 안전한 오류 코드만 남긴다.
- `unsplashClaimFailureLeavesOtherSelectionsRunnable`과 `unsplashUsageMaintenanceContinuesAfterOneFailedRecovery`는 한 행에만 지연 제약 trigger를 적용한다. 첫 사례에서는 롤백한 행의 공개 준비·횟수·전송 상태, 다음 행의 실제 메타데이터 및 기록 송신, 제약 제거 후 원래 행의 처리까지 확인한다. 두 번째 사례에서는 다른 `sending` 행이 `unknown`으로 회수되고 외부 요청이 발생하지 않는지 확인한다. 예약 실행 시험에는 30일 지난 pending의 무호출 종결을 추가했다.
- **BE-ARCH-001/002·BE-SEC-001·API-SEC-001·API-COMPAT-001·SB-FILE-001.** 작업자와 Unsplash 전송 adapter의 책임, 본인 준비·참조 검증, AST 공개 매핑, 외부 URL의 유효 범위 및 Storage 권한을 다시 대조했다. **BE-QUERY-001·DB-INDEX-001·DB-MIG-001·BE-DOC-001**은 E절의 계획 분석, 이번 반복 측정, 마이그레이션 바이트 비교와 정적 gate에 연결했다. 사진 조회 adapter의 한글 KDoc은 단건 조회까지 실제 책임에 맞게 고쳤다.

`rereview-reproduce-01`은 `BE`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon integrationTest --tests '*unsplashClaimFailureLeavesOtherSelectionsRunnable' --tests '*unsplashUsageMaintenanceContinuesAfterOneFailedRecovery'`로 실행했다. 2026-12-13 UTC 08:05:45~08:08:58, 종료 코드 1이었다. 두 시험 모두 기존의 `ApiFailure`에서 중단됐으며 오류·JUnit skip은 0개였다.

`rereview-format-01`은 같은 실행 경로에서 `-I build/reports/asset-unsplash-stage7/format-targets.gradle formatApply`로 08:09:49~08:10:18 UTC에 실행했다. 종료 코드는 0이고 추가 포맷 변경은 없었다.

`rereview-full-01`은 E절의 전체 `--continue --rerun-tasks` 명령을 08:10:19~08:39:02 UTC에 실행했다. 종료 코드 1이었다. 통합 637개 중 저장한 목록·읽기 이력·멘션 후보의 JDBC 횟수 비교 3개가 실패했다. 각각 기대 12·15·3회와 관측 14·13·5회가 달랐다. 구현에서 개별 실패를 격리하는 회귀 2개는 통과했다. 단위·아키텍처·KDoc·migration·schema comment에서 실패·오류·JUnit skip은 0이었다. `check`는 통합 시험 실패로 완료되지 않았고 `bootJar`는 재생성됐다.

세 SQL 시험의 공용 JDBC 관측기는 HTTP 요청 사이의 전체 조회를 센다. 이 구간에 별도 Unsplash 예약의 후보·보존 조회가 겹쳤다. `BE/src/test/resources/application-test.yml`에서 관련 예약을 기본 비활성화해 일반 HTTP 회귀의 측정 구간을 격리했다. 기존 사진 예약 실행 시험은 실행 인자로 이 값을 켠다. 운영 설정과 측정 assertion은 그대로 적용한다.

`rereview-full-02`는 `BE`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon -I build/reports/asset-unsplash-stage7/rereview-fresh-tests.gradle --continue formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`로 08:39:05~08:53:25 UTC에 실행했다. 종료 코드는 0이고 실행 전후 입력 해시는 일치했다. 제품 컴파일·JAR는 `UP-TO-DATE`였으며 시험 task는 명시적으로 다시 실행했다. 단위 76개, PostgreSQL 통합 637개, 아키텍처 3개, KDoc 2개, migration 4개, schema comment 1개로 **723개가 통과**했고 실패·오류·JUnit skip은 모두 0이었다. 사진 통합 71개에는 이번 묶음의 Unsplash 시험 15개가 포함된다. 실제 사진 HTTP 표본 671개와 OpenAPI 반례 2,803개를 대조했다. 읽기·저장·멘션의 실패 사례가 통과했고 저장 목록은 2개와 100개 모두 JDBC 조회 12회였다. 제품 매핑은 85/115개였다.

합성 준비 1,500건 측정은 JDBC 조회 22회·쓰기 7회·공급자 대역 호출 2회였다. E절의 기존 인덱스를 사용했고 후보 SQL의 버퍼 hit는 8·4·92였다. 최종 입력 250개 목록 SHA-256은 `b37cf682b26013d198df0943129e680312e1888f105b6f61fa79f66c1e32861e`이고 JAR SHA-256은 `ef36a637c783d5b8b9638c07b2e4a7f4092abd072daa9d91c0f7ba3428960598`이다. 이전 재검토 실행에서 재생성한 JAR와 SHA가 같고 제품 클래스 610개는 컴파일 결과와 바이트 일치했다. 테스트 프로필 설정은 제품 JAR에 들어가지 않았다. DDL·Flyway V1~V4·OpenAPI의 해시는 E절과 일치했다.

재검토의 재현·전체 실행에서 만든 전용 DB 37개를 종료했다. 마지막 확인에서 로컬 컨테이너·볼륨은 각각 0개였으며 관측 포트 104개에 남은 리스너는 없었다. `BE/build/supabase-stage7`은 기존 inode를 보존했다. 세 실행의 명령·시각·실패·성공 기록은 각 실행 디렉터리와 `BE/build/reports/asset-unsplash-stage7/rereview-final-audit.json`에 있다.
