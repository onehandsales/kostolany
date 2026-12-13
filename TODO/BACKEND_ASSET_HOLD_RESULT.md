# 서비스7 스물아홉 번째 묶음 편집 사진 임시 보유

<a id="asset-hold-20261213"></a>

## A. 착수 상태와 계약

- 착수 HEAD는 `8120f8507938886bed293c11aac16148af92c6ef` (`feat: add contextual asset read access`)였다. 최근 커밋은 AST-003/007의 `743850d`, AST-002의 `395fedf`, AST-001의 `95734ee`였다. 스테이징과 추적 작업 트리는 비어 있었다. 미추적 `.vscode/settings.json`은 착수 SHA-256 `360c50b23f3df8c9a098d3cbba79140c35d3267829475759c79459bd89d2e5eb`로 보존했다. 대상 파일 상태는 편집 전에 다시 확인했다.
- 적용 경로에서 별도 `AGENTS.md`를 찾지 않았다. [COMMON·BACKEND_AGENT·DB_AGENT·FRONT_AGENT](../AGENT/SOFTWARE_AGENT/README.md), 프로젝트 범위와 서비스7 실행 계획, [사진 접근 인계](BACKEND_ASSET_ACCESS_RESULT.md), [콘텐츠·자산 계약 §§2.1·5.2~5.4](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md), [AST-005·006 상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-005), DB-AST-01~04, DB-SYS-01, QRY-01, 통합 DDL·OpenAPI·TRACEABILITY를 대조했다. 이전 83개 API와 696개 전체 검사 결과는 착수 근거다.
- [편집 이력](../FE/src/features/editor/editorHistory.ts), [초안 세션](../FE/src/features/editor/createDraftSession.ts), [사진 기기 원본](../FE/src/features/editor/createDeviceEditorImageSource.ts), [편집 화면](../FE/src/features/editor/StoryEditorScreen.tsx), [이미지 삽입](../FE/src/features/editor/useImageInsertion.ts), [이동 시험](../FE/src/app/navigation/EditorImagesNavigation.test.tsx), [프로필 선택](../FE/src/features/profile/useProfilePhotoSelection.ts)과 해당 시험을 대조했다. 현재 문서, Undo/Redo 이력, 제출 snapshot은 독립적으로 사진을 보유한다. 마지막 참조, 취소, 화면 이탈과 늦은 결과의 정리는 각 세션의 생명주기를 따른다.
- 보관 [편집기 삽입 후 화면 07](<../medium/flows/Home/Publishing a story/screens/07_sc_bed3857c8edc4a02b07af1e095ad7fba.png>)에서 문서 사진과 Close/Next를, [프로필 사진 반영 화면 07](<../medium/flows/Profile/Editing profile information/screens/07_sc_be99c4fdcf634190a324ec9820a84f43.png>)에서 확정 사진 표시를 확인했다. 30일 임대, CAS, 미확정 제출 복구의 근거는 서버 계약 §5.3·5.4다.

## B. AST-005 생성·교체·갱신

| 요구·규칙 | 구현 | 검증 |
| --- | --- | --- |
| REQ-WRITE-002~004·REQ-SOC-001, CA-AC09·15, API-WRITE-001·API-SEC-001, BE-SEC-001 | `AssetHoldController` → `AssetHolds.put` → DB-AST-03/04. 본인 AppUser, 신규 expectedVersion=0, 기존 CAS, 세션·용도 불변, 0~1,000개 UUID의 정규 집합을 확인한다. | 실제 HTTP에서 인증 오류·타인 404·잘못된 입력, 빈 집합, 중복·1,001개 거절 및 1,000개 정상 응답을 확인했다. |
| NFR-003/005/006/008, CA-AC15·16, BE-TX-001~004, SB-FILE-001 | `AssetHolds.replace`에서 같은 용도·본인·ready를 검증한다. 현재 집합의 차이만 기록하고 활성 준비 보호를 item과 함께 이전한다. DB 시각+30일과 버전은 새 승인 PUT에서 확정한다. | 보호 이전, 동일 집합 갱신, 덮어쓰기 방지와 중간 실패·DB commit 실패의 롤백을 전용 PostgreSQL에서 확인했다. |
| BE-ARCH-001·002, API-COMPAT-001, DB-MIG-001 | assets application에 권한·트랜잭션을 두고 기존 account 접근과 준비 보호 계약을 재사용했다. 기존 DB-SYS-01의 `assets.hold.put`·`assets.hold.release` receipt에 대상·지문·적용 버전만 기록한다. | OpenAPI의 두 응답, 정상 헤더·요청, 필수 필드·타입·종결 상태 위반 반례를 실제 HTTP 표본과 대조했다. DDL·마이그레이션·OpenAPI 원본 변경은 없다. |

같은 operation의 정규 입력은 접수 당시의 `appliedVersion`과 재전송 시점의 `current`를 함께 반환한다. 정규 집합의 입력 순서는 지문과 결과를 바꾸지 않는다. 명령 키는 본인과 명령 종류를 포함하고 대상·기대 버전·세션·용도·집합을 지문에 포함한다. 권한과 receipt를 먼저 조회하고 소유자와 hold 잠금 뒤 다시 대조한다. 다른 입력의 재사용은 `OPERATION_CONFLICT`다.

## C. AST-006 해제와 만료

본문 없이 UUID `Idempotency-Key`와 인용된 양의 안전 정수 `If-Match`를 받는다. 현재 active hold 해제는 해당 item만 없애고 버전을 증가시킨다. 종결 hold에 현재 버전으로 새 해제 명령을 보내면 마지막 시각과 버전을 보존하면서 receipt를 쓴다. 같은 명령을 재전송하면 첫 명령의 적용 버전과 현재 종결 상태를 반환한다. 늦은 PUT의 재활성화와 새 hold ID에 대한 간섭은 차단된다.

소유자 → hold → 관련 preparation → asset 순서로 잠근다. 대량 자산과 준비는 각각 자신의 ID로 정렬한다. 해제·요청 시 만료는 준비 상태를 수정하는 작업 없이 해당 항목의 asset 잠금을 사용한다. 상태가 바뀐 뒤 기대 버전 불일치로 응답할 때는 트랜잭션 내부에서 값을 반환하고 커밋 이후 HTTP 오류로 변환한다. 이 경계에서 만료된 PUT은 `HOLD_EXPIRED`, 옛 버전 DELETE는 `VERSION_CONFLICT`다. 둘 다 항목 제거와 `expired`를 보존하며 실패 명령 receipt가 없다. 기한과 같은 시각부터 만료가 우선하며 버전 상한에서는 active 보호를 유지한다.

## D. 경합·실패 복구·비용

독립 연결의 `pg_blocking_pids`와 `pg_stat_activity`로 실제 대기와 미완료 HTTP를 먼저 확인한다. 같은 키·같은 입력, 같은 키·다른 입력, 서로 다른 최초 CAS, PUT/DELETE, 기한 경과, 정리 선행과 기존 저장·발행을 제품 경로에서 겹쳐 실행한다. 준비 보호 이전, item, 지연 receipt 제약에서 각각 실패를 주입하고 다른 연결에서 기존 항목·버전·보호·receipt가 보존되는지 판정한다. 실제 TCP 연결을 끊은 뒤 접수된 결과를 같은 명령으로 확인한다. 시험용 trigger는 전용 DB에서 `finally`로 해제한다. 사진 대역 호출 수는 hold 명령 전후에 0 증가를 확인한다.

BE-QUERY-001·DB-INDEX-001 확인은 1장·1,000장 소유자, 다른 소유자의 2,600장, ready 준비 및 분석 통계로 수행한다. 집합 SQL의 입력과 preparation batch의 내부 갱신 행 수는 집합에 따라 늘지만, 제품 JDBC 메서드 호출 수는 일정하다. 아래 수치는 JDBC batch 메서드 호출과 행 수를 구분한다. 같은 역할과 바인딩으로 실행한 계획 출력은 전용 DB에 한정한다.

| 집중 실행 요청 | JDBC 조회 시도·성공 | JDBC 쓰기·batch | 1장 / 1,000장 응답 bytes |
| --- | ---: | ---: | ---: |
| 최초 PUT | 11·11 | 4·1 | 386 / 39,347 |
| 같은 PUT replay | 8·8 | 0·0 | 385 / 39,346 |
| DELETE | 10·10 | 3·0 | 350 / 350 |

1,000장 PUT 계획에서 자산과 준비의 기존 인덱스를 사용한 bitmap scan 뒤 ID 정렬과 `LockRows`가 실행됐다. 잠근 행은 각각 1,000개다. 집중 자료의 hold 부모·item은 한정된 수의 hold에 편중되어 일부 순차 스캔을 선택했다. 제품의 신규 인덱스는 추가하지 않았으며, 운영 비용과 예상 시간은 별도 분포로 재측정한다. EXPLAIN의 집합과 바인딩은 실제 요청에서 가져왔고 계획은 각 요청 직후에 실행했다. 따라서 DELETE 이후 item 조회의 actual rows는 해제된 상태를 반영한다.

## E. 격리 실행과 인계

실행 경로는 `BE`다. Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1, PostgreSQL `docker.io/library/postgres:17.12-bookworm`을 사용한다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 이 실행에만 지정했다. PostgreSQL, 앱 HTTP, Auth/JWKS와 Storage 대역은 `127.0.0.1` 임시 포트에만 바인딩했다. 데이터는 전용 PostgreSQL 컨테이너 볼륨의 `/var/lib/postgresql/data`에 두고 각 시험 종료에서 본인이 시작한 컨테이너를 정리한다. 직접 확인한 DB는 `kostolany_integration_stage7`, 17.12, UTF8이며 `foundation_runtime`은 app USAGE 및 관련 DML 권한을 보유하고 app CREATE·auth USAGE 권한은 없다.

| 실행 기록 | 2026-12-13 UTC, 종료 코드 | 명령과 결과 |
| --- | --- | --- |
| `focused-put-01` | 01:03:37~01:04:47, 0 | `integrationTest --tests 'com.kostolany.assets.ImageCandidatesIntegrationTest.holdPut*'`으로 HTTP/PostgreSQL 2개를 실행했다. |
| `focused-hold-01` | 03:42:27~03:44:05, 0 | `integrationTest --tests 'com.kostolany.assets.ImageCandidatesIntegrationTest.hold*'`으로 HTTP/PostgreSQL 8개를 실행했다. HTTP 표본 127개에서 위반 반례 499개를 거절했다. |
| `format-01` | 03:45:05~03:45:17, 0 | 변경 Kotlin만 `-I build/reports/asset-hold-stage7/format-targets.gradle formatApply`로 정리했다. |
| `full-01` | 03:46:00~03:56:28, 1 | `--continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`. 통합 620개 중 계정·숨김 글의 정적 기대 라우트 목록 두 건이 실패했다. 새 보유 통합 9개는 통과했다. migration·schema는 실행됐고 `check`는 통합 실패로 완료되지 않았다. |
| `format-02` | 03:57:30~03:58:07, 0 | 보완 시험을 포함해 변경 Kotlin의 `formatApply`를 실행했다. 추가 포맷 변경은 없었다. |
| `full-02` | 03:58:07~05:28:43, 1 | 같은 전체 검사를 실행했다. 계정 26개, 숨김 글 25개, 사진 54개가 통과했다. 라이브러리 통합에서 HTTP timeout 2건과 잠금 관측 단언 1건이 실패했다. 이 실행도 `check`는 통합 실패로 완료되지 않았다. |
| `full-03` | 05:29:14~05:37:50, 0 | `/usr/bin/caffeinate -di ./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`. 필수 gate와 기존 실패 사례 3개를 포함한 전체 회귀가 통과했다. |

첫 전체 검사에서 계정·숨김 글의 부분 Spring 애플리케이션이 assets 모듈을 함께 스캔해 AST-005·006을 등록했지만, 시험의 기대 매핑에는 두 경로가 없었다. [계정 시험](../BE/src/test/kotlin/com/kostolany/account/AccountApiIntegrationTest.kt)의 13→15개, [숨김 글 시험](../BE/src/test/kotlin/com/kostolany/hiddenstory/HiddenStoryApiIntegrationTest.kt)의 32→34개 기대 집합에 두 경로를 명시했다. 전체 제품 매핑은 별도의 읽기 통합 시험에서 85개와 중복 부재를 검증한다. 보유 시험에서는 PostgreSQL이 자산 잠금에서 대기하는 동안 기한 전과 기한 도달을 모두 관측하도록 보강했다. 제품 코드·DDL·OpenAPI는 이 재검토에서 그대로 유지했다.

두 번째 전체 실행의 라이브러리 시험은 UTC 04:04:56에 시작했다. macOS 전원 기록은 UTC 04:06:00 덮개 절전과 05:24:20 덮개 복귀를 보여 준다. 이 실행에서 실패한 기존 사례는 `historyVisitConcurrentFirstAndSameOperations`, `responseRetryBudgetAndLockTimeout`, `moderationReactionDeleteOrdered`이며 첫 전체 실행에서는 세 사례가 통과했다. 원래 입력·제품·시험 제한 시간을 보존한 상태에서 실행 프로세스에만 `caffeinate -di`를 적용했다. 해당 보호는 사용자 덮개 닫기를 차단하지 않는다.

최종 실행에서 **706개**를 실제 재실행했다. 단위 76개, 통합 620개, 한글 KDoc 2개, 아키텍처 3개, migration 4개, schema comment 1개가 통과했다. 실패·오류·JUnit skip은 0이다. 두 API의 추가로 제품 HTTP 매핑은 OpenAPI의 115개 가운데 **85개**다. 신규 hold 통합 9개를 포함한 사진 통합 54개에서 실제 HTTP 표본 576개를 대조하고 OpenAPI 및 상태 조합 위반 반례 2,213개를 거절했다. 최종 실행의 JDBC 횟수와 응답 바이트는 집중 실행 표와 일치했다.

최종 실행의 소스 244개는 직전 실행과 동일하고 검사 중 변경이 없었다. 입력 목록 SHA-256은 `a122bc652499ccca8640a18a59770890767c84d796c1976d7736304a4769a005`다. `bootJar`는 다시 생성됐고 SHA-256은 `381ad1407208f3920a40299caef63b2f55e2753637980933a4c2dd7d304904b5`다. 제품 클래스 586개가 JAR과 컴파일 결과에서 바이트 일치했다. 원본 DDL 000→010→020→030, Flyway V1~V4 및 OpenAPI 해시는 AST-004 재검토 기준과 일치한다. 파일별 해시와 실행 기록은 `BE/build/reports/asset-hold-stage7/final-audit.json`과 실행별 `execution.json`에 있다. FE/Web/보관 medium과 별도 `.vscode/settings.json`은 보존했다.

집중 포트는 DB 55000, Spring 52513·52517, JWKS 52498, Storage/Unsplash 대역 52499였다. 최종 사진 검증의 포트는 DB 55020, Spring 55309·55312·56210, JWKS 55300, Storage/Unsplash 대역 55301이었다. 전체 실행과 집중 시험이 만든 컨테이너 56개를 모두 종료했다. 로컬 Docker의 컨테이너와 볼륨은 각 0개이며 관측한 포트 123개의 리스너도 모두 종료됐다. 기존 `BE/build/supabase-stage7`은 보존했다. 설치·시험·전원 기록과 실행 계획의 상세 산출물은 `BE/build/reports/asset-hold-stage7`에 둔다.

실제 FE 후속은 현재 문서·Undo/Redo·제출 snapshot의 합집합, 화면/계정/요청 세대와 현재 hold version의 비교, 동일 명령을 통한 결과 불명 해소다. Foreground에서 마지막 확인 후 24시간이 지났거나 기한까지 24시간 이하일 때 새 operation으로 갱신한다. 기기에서 검증된 최종 local bytes/hash를 확보하고 기한 경과 후 새 hold ID로 전환한다. 기존 사진이 정리됐다면 AST-002의 `recoveryOfAssetId`로 검증된 바이트를 다시 준비해 새 asset ID로 alias를 교체하며, 이미 제출한 명령 payload는 보존한다. 기기 복구 검증은 자동 만료·GC의 선행 조건이다. 실제 Supabase/Auth/Storage·Unsplash·카탈로그와 FE·기기는 후속이다. 조건부 9행·6사안 `CA-P03`, `MM-P01`, `MM-U01`, `NS-U01`, `NS-U02`, `NS-U03`을 유지한다. `CA-F17`과 `MM-F15`는 같은 `CA-P03`이다.

<a id="asset-hold-review-20261213"></a>

## F. 커밋 전 추가 재검토

2026-12-13 UTC에 HEAD `8120f8507938886bed293c11aac16148af92c6ef`, 빈 스테이징과 작업 트리의 묶음 변경을 확인했다. 별도 미추적 `.vscode/settings.json`은 착수 해시로 보존했다. 기존 전체 검증은 E절에 남겨 두고 이번 변경·검증을 아래에 기록한다.

- API-SEC-001·BE-SEC-001과 [AST-006의 404 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-006)을 대조했다. 전에 사용한 DELETE 키를 존재하지 않는 hold에 보내면 receipt가 먼저 불일치를 판단해 409를 반환했다. `AssetHolds`에서 해제 대상의 존재와 현재 소유권을 receipt보다 먼저 확인하도록 고쳤다. 다른 본인 hold에 같은 해제 키를 보내는 경우에는 기존 `OPERATION_CONFLICT`를 적용한다.
- API-WRITE-001과 BE-TX-003·004에 따라 공통 receipt 키의 계정·명령 종류 격리와 DELETE의 커밋 재시도를 통합 시험에 추가했다. 지연 trigger가 전용 DB에서 SQLSTATE `40001`을 반환하도록 하여 전체 트랜잭션 최대 2회, 실패 시 기존 보호·버전·receipt 보존, 승인된 해제의 단일 확정을 확인한다. 적용 잠금·문장 제한은 각각 2초·5초이며 기존 `READ COMMITTED` 경계와 잠금 순서를 사용한다. 조회 가능 범위와 부하 기준은 D절의 합성 자료와 함께 해석한다.
- `review-reproduce-01`은 `BE`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon integrationTest --tests 'com.kostolany.assets.ImageCandidatesIntegrationTest.holdReleasePreservesTerminalHistoryAndCommittedReferences'`를 UTC 05:42:22~05:43:44에 실행했다. 404를 기대한 실제 요청의 409를 관측했고 종료 코드는 1이었다. 전용 DB 소켓을 다시 확인했으며 PostgreSQL 17.12·UTF8, runtime의 app USAGE/업무 DML 및 app CREATE·auth USAGE 제한을 직접 확인했다.
- `review-format-01`은 UTC 05:44:15~05:44:48에 `-I build/reports/asset-hold-stage7/review-format.gradle formatApply`를 실행해 종료 코드 0이었다. 대상 Kotlin 2개에 추가 포맷 변경은 없었다.
- `review-focused-01`은 UTC 05:44:48~05:47:31에 `formatCheck koreanDocCheck architectureTest integrationTest --tests 'com.kostolany.assets.ImageCandidatesIntegrationTest.hold*'`를 실행해 종료 코드 0이었다. 실제 HTTP/PostgreSQL 보유 통합 11개, 한글 KDoc 2개, 아키텍처 3개에서 실패·오류·JUnit skip은 모두 0이었다. HTTP 표본 154개와 위반 반례 666개를 검증했다. 소량·최대 집합의 JDBC 호출 수와 응답 크기는 D절 측정과 일치했다.
- `review-full-01`은 `BE`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`를 UTC 05:47:55~05:59:37에 실행해 종료 코드 0이었다. **708개**를 실제 재실행했다. 단위 76개, 통합 622개, KDoc 2개, 아키텍처 3개, migration 4개, schema comment 1개에서 실패·오류·JUnit skip은 모두 0이었다. 사진 통합 56개에서 실제 HTTP 표본 593개를 확인하고 위반 반례 2,300개를 거절했다. 제품 매핑은 85/115개다.
- 최종 입력 244개의 목록 SHA-256은 `597412e97914cba43694e2cfbcae82324691b1bc8f89e6796ae8a2c560c8c618`이다. E절의 전체 실행에서 바뀐 검사 입력은 `AssetHolds.kt`와 `ImageCandidatesIntegrationTest.kt` 두 개다. 재생성한 JAR SHA-256은 `81d55a4c652571d451deeb685358af42d503e87f5b30a8ff49c6fc20abb388de`이며 제품 클래스 586개가 컴파일 결과와 바이트 일치했다. 사전 기록과 원본 DDL 4개·Flyway V1~V4·OpenAPI의 해시는 일치했다.
- 최종 사진 검증은 DB 55003, Spring 61368·61371·62292, JWKS 61359, 공급자 대역 61360을 사용했다. 이번 재현·집중·전체 실행에서 생성한 전용 컨테이너 20개를 종료했고, 확인 시 컨테이너·볼륨과 관측한 55개 포트의 리스너는 모두 0개였다. 기존 `BE/build/supabase-stage7` 및 FE/Web/보관 원본 파일을 보존했다. 실행별 명령·해시 및 최종 비교 근거는 `BE/build/reports/asset-hold-stage7/review-final-audit.json`과 각 실행 디렉터리에 기록했다.

외부 사진 준비와 사용 기록의 후속은 [Unsplash 준비·전송 결과](BACKEND_UNSPLASH_PREPARATION_RESULT.md#unsplash-preparation-20261213)를 따른다.
