<a id="asset-preparation-20261212"></a>

# 서비스7 스물여섯 번째 묶음 · 사진 자산 준비

## A. 착수와 범위

- 착수 HEAD `95734ee750b509b4c0b2fcf67695d2f44cd7c362`는 `feat: add Unsplash image candidate API`다. `main...origin/main [ahead 28]`에서 스테이징과 작업 트리가 비어 있었다. 적용 경로의 `AGENTS.md`는 검색 결과 없었다. 대상 파일을 편집하기 전에 Git 상태를 확인했다. 직전 전체 658개는 AST-001의 별도 근거다. [직전 인계](BACKEND_ASSET_CANDIDATES_RESULT.md#asset-candidates-rereview-20261212)
- 편집기 보관 화면 04~07에서 Take photo·Choose from library·Unsplash, 후보 선택 후 사진 삽입 로딩과 본문 반영을 직접 확인했다. 프로필 편집 03~05에서 Camera·Choose from library·OS 선택기·저장 전 사진 반영을 확인했다. 두 보관 흐름에서 API 접수·서명 응답·업로드 완료를 확인할 수 있는 네트워크 자료는 수록되지 않았다. 편집기와 프로필 FE 시험에서는 취소·실패·재시도·늦은 선택의 해제와 참조별 보유를 확인했다. [편집기 보관 근거](<../medium/flows/Home/Publishing a story/ANALYSIS.md>) · [프로필 보관 근거](<../medium/flows/Profile/Editing profile information/ANALYSIS.md>) · [기기 편집기 adapter](../FE/src/features/editor/createDeviceEditorImageSource.ts) · [프로필 자원 관리](../FE/src/features/profile/useProfilePhotoSelection.ts)
- Corretto 21.0.5·Gradle Wrapper 8.14.3을 사용했다. Docker Desktop 28.5.1의 기존 `unix:///Users/jaegeunsong/.docker/run/docker.sock`을 `DOCKER_HOST`로 지정하고 `DOCKER_CONTEXT`를 해제했다. 컨테이너·볼륨은 착수 시 0개였고 `BE/build/supabase-stage7`이 존재했다. PostgreSQL 17.12-bookworm 이미지 ID는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`다. 시험 데이터는 각 전용 컨테이너의 `/var/lib/postgresql/data`에 둔다. 시험이 전용 DB와 loopback 임시 포트 자원을 명시적으로 종료한다.

## B. 준비 명령과 서명 경계

| 요구와 화면 흐름 | 계약과 구현 | 적용 규칙 |
| --- | --- | --- |
| REQ-WRITE-003·REQ-SOC-001·NFR-005, 편집기/프로필의 기기 사진 선택 | AST-002 → LocalPhotoRequest → DB-AST-01/02에 로컬 선언·준비·보호 → 전용 staging 서명 | BE-ARCH-001·002, BE-SEC-001, API-SEC-001, SB-FILE-001 |
| CA-AC07/08의 접수·발급 실패와 재확인 | 본인·operation·지문, 접수와 `upload_not_after` 커밋 → Storage HTTP → 현재 준비 재확인 | BE-TX-001~004, API-WRITE-001 |
| CA-AC11의 Unsplash 선택 | AST-001 선택 서명 → AST-002 검증 → Asset·verifying Preparation·pending 사용 기록 커밋 | BE-SEC-001, BE-TX-001~004, §5.5 |
| CA-AC07의 검증 이력 있는 로컬 복구 | `recoveryOfAssetId`의 owner·purpose·origin·검증 이력·선언 metadata → 새 준비·자산·경로 | BE-SEC-001, BE-TX-001·003 |

- Controller는 요청 JSON·인증 경계를 맡는다. assets application은 확인된 계정과 유일 명령 지문을 소유하고 같은 actor의 트랜잭션을 기존 계정 잠금 계약으로 직렬화한다. 새 접수 직전에만 선택 만료와 복구 자산의 자격을 확인한다. 준비·Asset·event는 한 거래에서 확정한다. 별도 명령 receipt를 넣지 않는다. [API](../BE/src/main/kotlin/com/kostolany/server/assets/api/AssetPreparationController.kt) · [application](../BE/src/main/kotlin/com/kostolany/server/assets/application/AssetPreparations.kt) · [자산 저장소](../BE/src/main/kotlin/com/kostolany/server/assets/infrastructure/AssetPreparationRepository.kt)
- 서명은 DB 거래 밖에서 수행한다. 준비 마감 안에 2시간 권한과 최대 10초의 발급 예산을 확보할 수 있을 때만 동일 staging 경로의 가능 만료 시각을 먼저 저장한다. 응답 `expiresAt`은 DB 예약 시점에 2시간을 더한 보수적인 안내 시각이다. Storage 응답 뒤 준비 상태나 버전이 바뀌면 이미 받은 토큰을 반환하지 않는다. 앞서 발급한 권한의 철회나 외부 요청 효과를 DB 상태 변경으로 가정하지 않는다. 단일 인스턴스 계정별 준비 제한은 분당 10회이며 전체 서버 합산 호출량은 별도 검증 범위다. [Supabase 서명 업로드](https://supabase.com/docs/reference/javascript/storage-from-createsigneduploadurl)
- Storage adapter는 서버가 설정한 프로젝트 원점에만 요청한다. `app.storage-signing.origin`과 `app.storage-signing.api-key`는 기본 미설정이고 `app.storage-signing.bucket` 기본값은 `private-staging`이다. 서버 API 키를 앱 응답에 반환하지 않는다. 실제 발급 요청에 `x-upsert: false`를 적용하고 공급자 응답의 상대 경로와 토큰을 확인한다. 반환받은 URL을 호출하지 않는다. 실제 private bucket과 서명 자격·정책 검증은 프로젝트 연결 단계에 남긴다. [Storage adapter](../BE/src/main/kotlin/com/kostolany/server/assets/infrastructure/StorageUploadAdapter.kt) · [Storage 서명 권한](https://supabase.com/docs/guides/storage/security/permissions) · [Supabase API 키](https://supabase.com/docs/guides/getting-started/api-keys)
- 상세 공통 계약의 `502 PROVIDER_RESPONSE_INVALID`가 AST-002의 OpenAPI 응답 목록에 빠져 있었다. 접수된 명령을 재확인하는 이 응답 한 항목을 추가했다. 준비 및 권한 DTO와 다른 endpoint의 스키마는 기존 계약을 따른다. [상세 오류 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#errors) · [통합 OpenAPI](../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json)

## C. 실제 실행과 별도 재검토

- 실행 위치는 `BE/`이며 고정 Java와 확인한 Unix socket을 사용했다. 실제 DB gate에 `KOSTOLANY_DB_TEST_APPROVED=true`와 `TESTCONTAINERS_RYUK_DISABLED=true`를 적용했다. Gradle 전체 명령·UTC 시각·종료 코드·실행 전후 입력 SHA-256·JUnit XML은 `BE/build/reports/asset-preparation-stage7/`의 실행별 디렉터리에 보존한다.

| 실행 | UTC와 결과 | 발견과 조치 |
| --- | --- | --- |
| 제품 포맷·컴파일 | `formatCheck compileKotlin`은 03:14:43에 종료 1, `--continue formatCheck compileKotlin`은 03:16:24에 종료 0 | 첫 실행의 줄바꿈·괄호·블록 형식을 수정했다. 이 두 실행에서 실제 DB 시험은 미실행이다. |
| `focused-01` | 03:20:15~03:23:48, 종료 1 | 신규 `502`가 기존 명세 보존 검사에서 차단됐다. AST-002의 `502` 응답을 기존 공통 오류 스키마로 조립해 비교하고 나머지 전체 명세 일치를 계속 검사하도록 고쳤다. 아키텍처·문서·DB gate는 이 실행에서 미실행이다. |
| `focused-02` | 03:24:44~03:27:34, 종료 1 | `--continue`로 단위 75개·아키텍처 3개·실제 사진 후보/준비 통합 19개가 통과했다. 포맷에서 상수 이름 1건, 한글 문서 검사에서 접근자 1건이 실패했다. 상수 표기를 교정하고 고정 버킷을 초기화 필드로 바꿨다. |
| `full-01` | 03:29:08~03:37:03, 종료 0 | `./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`를 실행했다. |

- 별도 검토에서 Storage HTTP-date의 대기 시각도 AST-001과 같은 규칙으로 처리하도록 재사용했다. 서명과 동시에 확인이 시작되면 늦은 업로드 권한을 응답에서 제외하고, 이후 준비 이력이 ready여도 자산이 삭제됐으면 unavailable로 읽는 분기를 추가했다. 업로드 예산은 정확히 마감에 닿는 경우를 허용하고 일 밀리초를 넘는 경우를 거절하는 단위 반례도 포함했다. [실제 HTTP·DB 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt) · [시간 경계 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidateRulesTest.kt)
- 기존 AJV OpenAPI 검사에서 115개 경로·예시 279개·위반 반례 259개를 확인했다. 실행 결과를 `BE/build/`에 별도로 기록하고 기존 정적 검사 결과 파일은 보존했다. 수정한 실제 HTTP 표본 검사에는 로컬·외부 payload의 혼용, 준비 가용성·시각, upsert=true 반례를 포함했다. [실제 HTTP 검사기](../BE/validation/draft-contract.cjs)
- 최종 JUnit 670개가 통과했다. 단위 75개·통합 585개·아키텍처 3개·한글 문서 2개·migration 4개·schemaComment 1개이며 실패·오류·JUnit skip은 각각 0이다. Gradle 플러그인 검사 `SKIPPED`, Java `NO-SOURCE`, `testClasses UP-TO-DATE`를 실제 시험과 구분했다. 기존 79개 제품 경로를 회귀하고 실제 Spring 매핑 80개를 확인했다. 사진 후보/준비 통합 19개 중 AST-002 신규 시험은 11개다. 두 API의 실제 HTTP 표본 168개를 대조해 위반 반례 362개를 거절했고 `node --check`도 통과했다. `supabaseTest`는 실행 범위 밖이다.
- 실제 PostgreSQL의 다른 연결에서 동일/상이 입력의 최초 요청 두 건이 actor 잠금을 기다리는 것을 관측했다. 같은 입력은 하나의 준비로 수렴하고 다른 입력은 409가 됐다. 준비 INSERT 및 지연 commit 실패에서 Asset와 준비·선택 event가 모두 롤백됐다. Storage 응답 단절과 성공 본문 지연은 커밋된 같은 준비로 재확인했다. 발급을 막은 동안 별도 연결에서 유휴 트랜잭션 0건을 관측하고 actor·준비 상태를 갱신했다. 갱신 뒤 늦은 권한은 반환되지 않았다. [경합·복구 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt)
- `BE-QUERY-001`·`DB-INDEX-001` 대조에서 대표 로컬 최초 접수는 JDBC 조회 6회·쓰기 3회·Storage 대역 HTTP 1회·699B, 동일 준비의 재발급은 조회 5회·쓰기 1회·Storage 대역 HTTP 1회·698B였다. 합성 준비 2,400건을 더하고 통계를 갱신한 뒤 실제 조회 SQL의 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`은 `db_ast_02_11`과 `db_ast_01_7`을 사용했다. 결과 1행, 공유 hit 6·read 0이며 합성 자료의 측정치다. [실행 계획](../BE/build/reports/asset-preparation-stage7/full-01/lookup-plan.json)
- `bootJar`를 실제 재생성해 제품 클래스 535개가 현재 컴파일 결과와 바이트 단위로 일치함을 확인했다. 실행 전후와 현재의 입력 233개가 일치했다. 소스 매니페스트 SHA-256은 `0d47e0b9c5c874f7a5c9a775ac8d0953cb7fcac4713d53e826739b499d6897d0`, OpenAPI는 `02ef0a28cec0504f1be252683b5651b4872af569d825a240a648e3f4f2203687`, JAR은 `c60a1d104bd48b5cdf6512961d47821439fc53c4cc9bf243b334b8b118785f69`다. 원본 DDL의 개별 해시는 감사에 기록했고 Flyway V1~V4는 직전 패키지와 일치한다. FE/Web/보관 medium을 보존했다. [최종 감사](../BE/build/reports/asset-preparation-stage7/final-audit.json)
- PostgreSQL 17.12·UTF8의 `kostolany_integration_stage7`과 `foundation_runtime` 및 별도 이행 역할을 사용했다. 최종 AST-002 전용 DB 포트는 55002, 두 Spring 포트는 55538·55541, JWKS 55529, 공급자 대역 55530이었다. 이 실행의 전용 컨테이너 18개와 집중 실행의 1개를 모두 종료했다. 관측한 임시 포트 51개에 리스너가 없고 Docker 컨테이너·볼륨은 각각 0개다. 기존 Supabase 디렉터리를 보존했고 HEAD·스테이징을 유지했다.

## D. 실제 연결과 후속

외부 사진 준비 완료와 선택 사용 기록 worker의 후속 구현은 [Unsplash 외부 사진 준비 결과](BACKEND_UNSPLASH_PREPARATION_RESULT.md#unsplash-preparation-20261213)를 따른다.

- FE는 새 선택에 새 operationId를 사용하고 불명 결과는 같은 payload와 operationId로 확인한다. 로컬은 준비→서명 업로드→AST-003 확인을 연결한다. 실제 검증 바이트·hash·MIME·치수·복구 bytes 일치와 업로드 중복의 확인은 AST-003에 남긴다. Unsplash는 선택 토큰→verifying→AST-007 준비 상태로 연결한다. 두 흐름에서 화면·계정이 바뀌면 늦은 응답을 폐기한다. 준비 접수 뒤 Cancel은 서버 취소로 해석하지 않고 후속 hold/해제와 준비 만료 계약을 따른다.
- 다음 AST-003은 소유자와 준비 경로·선언/복구 원본을 재확인하고 confirmationOperationId·실제 저장 바이트의 확인 절차를 정해야 한다. AST-007은 가용성·실패 상태를 읽기만 하며 업로드 권한 재발급은 같은 AST-002가 담당한다. 선택 사용 기록 전송과 불명 결과 조정은 CA-P02의 후속 worker 범위다.
- 조건부 9행·6사안 `CA-P03`, `MM-P01`, `MM-U01`, `NS-U01`, `NS-U02`, `NS-U03`을 유지한다. `CA-F17`과 `MM-F15`는 같은 `CA-P03`이다. 실제 Unsplash·Supabase/Auth/Storage·FE·기기 연결과 서비스8~10은 후속이다.

<a id="asset-preparation-rereview-20261212"></a>

## 추가 재검토와 커밋 인계 · 2026-12-12 KST

- 착수 HEAD는 `95734ee750b509b4c0b2fcf67695d2f44cd7c362`였다. AST-002 작업 21개 파일이 스테이징 없이 작업 트리에 있었고, 직전 전체 실행의 입력 해시 233개와 모두 일치했다. 편집 직전 대상 파일 상태를 다시 확인했다.
- `BE-TX-002`·`BE-TX-004`·`API-WRITE-001`과 상세 오류 계약을 다시 대조했다. Storage 서명 응답부터 최종 준비 조회까지의 구간에서 DB 조회에 실패하면 이미 접수한 쓰기 명령에 일반 읽기 힌트 `later`가 반환됐다. 전용 DB에서 서명 응답 직전의 조회 권한만 철회해 오류를 재현했다. 권한을 복구한 뒤 같은 operationId로 준비 ID·자산 ID·경로가 같고 준비 행이 1개인 것을 확인했다. [상세 오류 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#errors)
- `rereview-repro`는 `BE/`에서 `./gradlew --no-daemon --continue formatCheck integrationTest`에 `reportsCommandRecoveryAfterSuccessfulSigningAndFailedReadback`와 `recoversCommittedPreparationAfterClientDisconnects`를 지정해 03:41:23~03:44:10 UTC에 실행했다. 포맷은 통과했고 첫 시험이 `expected checkOperation, actual later`로 실패해 종료 코드 1이었다. 앱 연결을 끊은 뒤 같은 준비를 복구하는 시험은 통과했다. DB 조회 권한과 시험 자원은 복구·종료했다.
- 발급 후 조회에서 기존 DB 오류 매핑과 재시도 한도를 사용하면서 `503 WRITE_RETRY_REQUIRED`의 안내를 `checkOperation`으로 지정했다. 앱 연결 유실 시험은 DB의 커밋된 staging 보호를 별도 연결로 읽고, Storage 대역이 서명 응답을 쓰기 전에 실제 클라이언트 소켓을 끊는다. 같은 POST로 새 행 없이 최초 준비를 다시 확인한다. [애플리케이션](../BE/src/main/kotlin/com/kostolany/server/assets/application/AssetPreparations.kt) · [DB 오류 처리](../BE/src/main/kotlin/com/kostolany/server/shared/application/DatabaseExecution.kt) · [HTTP 회귀 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt)
- `rereview-full`은 같은 `BE/`와 Corretto 21.0.5, Docker 28.5.1 Unix socket, 고정 PostgreSQL 17.12 이미지에서 `./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`를 03:44:34~03:57:07 UTC에 실행해 종료 코드 0을 얻었다. 실제 DB 통합 587개·단위 75개·아키텍처 3개·한글 문서 2개·migration 4개·schemaComment 1개로 JUnit 672개가 통과했다. 실패·오류·JUnit skip은 각각 0이다. 플러그인 검사 `SKIPPED`와 클래스 lifecycle의 `testClasses UP-TO-DATE`는 JUnit 결과와 구분했다. 이전 전체 670개는 별도 실행 이력이다.
- 실제 Spring 경로 80개를 확인했다. 사진 후보·준비 통합 21개 중 재검토용 신규 시험 2개가 통과했다. 실제 HTTP 표본 171개를 OpenAPI와 대조하고 위반 반례 378개를 거절했다. 대표 로컬 준비의 JDBC 조회·쓰기와 Storage 대역 호출도 재현했다. `BE-DOC-001` 및 공통 아키텍처·권한·트랜잭션 규칙을 재확인했다.
- 직전 233개 실행 입력 중 준비 서비스·DB 실행 헬퍼·통합 시험만 달라졌다. 이번 실행 전후와 현재의 233개 입력이 모두 일치한다. 소스 매니페스트 SHA-256은 `ea114afbd2e65d4f510d32b78dfe30e52384afe69eae8a9e33ebcfcd205265a7`, 재생성한 JAR SHA-256은 `1ed6cb39a9a259e62dbdb6dce9d1b134769069d887e17b0b98d117af88e4f51e`다. 제품 클래스 535개가 컴파일 결과와 바이트 단위로 일치했다. DDL·OpenAPI·Flyway V1~V4는 직전 해시와 일치하고 FE/Web/보관 medium은 보존했다. [재검토 입력·패키지·자원 감사](../BE/build/reports/asset-preparation-stage7/rereview-final-audit.json)
- 재현 전용 DB 1개와 전체 실행 전용 DB 18개를 모두 종료했다. 최종 사진 시험의 DB 55020·Spring 51630/51633·JWKS 51617·공급자 대역 51618을 포함해 관측한 임시 포트 100개에 리스너가 없었다. 로컬 Docker 컨테이너·볼륨은 각 0개이며 `BE/build/supabase-stage7`을 보존했다. 공급자·FE·기기 실제 연결과 AST-003·007은 D절의 후속 범위를 따른다.

- AST-003·007의 제품 구현과 검증은 [로컬 사진 확인과 준비 상태 조회 결과](BACKEND_ASSET_CONFIRMATION_RESULT.md#asset-confirmation-20261212)에 기록한다.
