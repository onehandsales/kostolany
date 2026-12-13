<a id="asset-confirmation-20261212"></a>

# 서비스7 스물일곱 번째 묶음 — 로컬 사진 확인과 준비 상태 조회

## A. 착수 및 재현 경계

- 2026-12-12 KST 착수 HEAD `395fedf65587e9361d87b35bcecd4f398f70aeb2`는 `feat: add asset preparation and upload signing API`다. `main...origin/main [ahead 29]`에서 스테이징과 작업 트리가 비어 있었고 최근 커밋은 `95734ee`, `8be1b76`, `77ca844`였다. 적용 범위의 `AGENTS.md`는 없었다. 대상 경로 상태를 다시 확인한 뒤 편집했다. 직전 80개 API·672개 JUnit·HTTP 표본 171개·반례 378개는 이전 묶음의 증거로 보존한다. [직전 인계](BACKEND_ASSET_PREPARATION_RESULT.md#asset-preparation-rereview-20261212)
- 편집기 보관 흐름의 06 삽입 대기와 07 완료 화면, 프로필 편집 03 사진 방식 선택과 07 사진 반영 화면을 직접 열었다. 편집기 보관 사진 선택 사례는 Unsplash이며 로컬 업로드·해시·worker·재시도 화면은 수록되지 않았다. 프로필은 Camera·Choose from library·Cancel과 반영 결과를 확인했고 전송·권한 오류·복구 화면은 미수록이다. 현재 FE는 준비 중 로딩, 취소와 요청 세대·작업 소유권 확인, 전달된 자산의 소유 자원 반납을 처리한다. 실제 원격 polling·동일 확인 명령 재전송은 adapter 검증에 남는다. [편집기 분석](<../medium/flows/Home/Publishing a story/ANALYSIS.md>) · [프로필 분석](<../medium/flows/Profile/Editing profile information/ANALYSIS.md>) · [편집기 삽입](../FE/src/features/editor/useImageInsertion.ts) · [기기 사진 공급](../FE/src/features/editor/createDeviceEditorImageSource.ts) · [프로필 사진 선택](../FE/src/features/profile/useProfilePhotoSelection.ts)

## B. API와 규칙 추적

| 요구·계약 | 제품 연결 및 판정 | 검증 위치 |
| --- | --- | --- |
| REQ-WRITE-003·REQ-SOC-001·NFR-005, CA-AC07·08. AST-003 `POST /v1/me/asset-preparations/{preparationId}/confirmation` | 공통 인증/HTTP 입력 → `AssetConfirmationRequest` → `AssetConfirmations` → DB-AST-02 확인 ID·지문·SHA-256과 verifying 접수. 본인만, 동일 입력은 같은 상태, 다른 입력은 충돌. 정상 202와 terminal 200을 분리한다. | 실제 HTTP의 JWT/소유권·오류·스키마·동시 요청·지연 제약 rollback·연결 유실 재확인 |
| DB-AST-01·02, §5.1·5.4, BE-TX-001~004, SB-FILE-001 | `LocalPhotoVerification`이 임대·예약·확정 거래를 관리하고 worker가 거래 밖에서 검증과 Storage 접근을 실행한다. 실패로 보호를 해제할 때 일반 실패는 released, 마감은 expired로 기록한다. | 실제 JPEG·PNG·WebP와 검증 반례, 원본 바이트 복구, 임대 만료/교체·heartbeat, 외부 성공 뒤 DB rollback·같은 키 복구 |
| AST-007 `GET /v1/me/asset-preparations/{preparationId}`, BE-SEC-001·API-SEC-001 | `AssetPreparation`을 본인 키로 준비·자산 조인 한 번에서 조회한다. failed도 200이고, ready 자산 삭제 시 ready 이력과 unavailable을 함께 반환한다. | 실제 HTTP 상태 및 불가용/실패·조회 장애·조인 스키마·부작용 부재 |
| BE-ARCH-001·002, API-WRITE-001, BE-QUERY-001, DB-INDEX-001, DB-MIG-001·DB-DOC-001, BE-DOC-001 | 기존 계정 공개 계약과 지연 재시도·입력·오류 처리를 재사용했다. 작업을 위한 원본은 기존 준비 행이며 별도 receipt가 생기지 않는다. 기존 인덱스와 자료 구조를 재사용한다. | 전체 아키텍처·Kotlin KDoc·format·migration·schema comment 및 실제 JDBC 횟수·PG 실행 계획 |

직접 구현 위치는 [Controller](../BE/src/main/kotlin/com/kostolany/server/assets/api/AssetPreparationController.kt), [확인·조회](../BE/src/main/kotlin/com/kostolany/server/assets/application/AssetConfirmations.kt), [검증 조율과 worker](../BE/src/main/kotlin/com/kostolany/server/assets/application/LocalPhotoVerification.kt), [작업 저장소](../BE/src/main/kotlin/com/kostolany/server/assets/infrastructure/LocalPhotoWorkRepository.kt), [저장소 대역과 실제 HTTP 통합 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt)이다. [상세 API](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-003) · [DB-AST-01·02](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) · [통합 추적](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)

## C. 저장과 복구 결정

- 요청 지문은 준비 UUID와 정규 소문자 SHA-256을 작업 종류에 결속한다. 행위자 잠금 뒤 준비 행을 잠그고 본인 확인 작업의 유일 키를 검증한다. worker도 같은 행위자→준비 순서를 사용하며 자산은 확정에 필요할 때 준비 뒤에 잠근다. 대상 자산 FK와 준비의 복구 FK를 기존 구조대로 유지한다. PostgreSQL의 밀리초 시각으로 기한과 임대를 판단한다.
- 고정 30초 임대를 5초 주기로 갱신하고 각 외부 호출의 예산은 10초다. 현재 토큰과 마감을 짧은 DB 거래마다 재확인한다. 준비는 최대 자동 5회이며 1·5·30·300초의 재시도를 사용한다. 소진 후 `PREPARATION_STALLED`와 null retryAt을 반환한다. 일반 정리·자동 만료 worker는 후속이며 이 worker는 claim 및 결과 확정 경계에서 자신이 처리하는 로컬 작업의 기한을 적용한다.
- JPEG·PNG는 ImageIO로 정적 픽셀을 확인한 뒤 사용자 메타데이터 없이 다시 인코딩한다. WebP는 독립 치수와 RIFF 구조를 확인하고 정적 픽셀·알파 청크만 남긴 뒤 전용 ImageIO decoder로 검사한다. WebP decoder는 순수 Java SPI인 TwelveMonkeys 3.15.0 한 모듈을 런타임에 고정했다. HEIC·애니메이션은 지원 범위 밖이다. 로컬에는 입력과 최종 모두 6 MiB, 각 변 8192 px, 전체 16 MP의 제한을 적용한다. 복구는 원본 검증 메타데이터와 해시를 확인한 바이트를 다시 안전하게 디코드한 뒤 그대로 새 객체에 쓴다. [변환 구현](../BE/src/main/kotlin/com/kostolany/server/assets/infrastructure/LocalPhotoImageIo.kt) · [WebP 공식 RIFF 명세](https://developers.google.com/speed/webp/docs/riff_container) · [TwelveMonkeys ImageIO](https://haraldk.github.io/TwelveMonkeys/)
- 서버가 예약한 `final/<preparationId>/1/<sha256>.<extension>`에만 덮어쓰기 없이 저장한다. 외부 쓰기 뒤 DB 실패나 응답 불명은 같은 예약의 실제 바이트를 읽어 복구한다. 기존 final 해시가 다르면 `TRANSFORM_RESULT_CONFLICT`로 종료한다. 과거 작업자가 뒤늦게 외부 저장을 끝내더라도 현재 임대가 자산 확정을 통제한다. 예약 위치에 남은 고아 객체의 회수는 준비 마감과 실제 참조를 확인하는 후속 inventory/cleanup 범위다. [Storage adapter](../BE/src/main/kotlin/com/kostolany/server/assets/infrastructure/StorageUploadAdapter.kt) · [Supabase 비공개 객체 읽기](https://supabase.com/docs/guides/storage/serving/downloads) · [표준 업로드](https://supabase.com/docs/guides/storage/uploads/standard-uploads)
- 새로운 제품 DDL·Flyway·OpenAPI 변경 없이 원래의 두 API 계약을 구현했다. 제품 scheduler는 Storage 구성이 있을 때 작업을 가져오며 `app.asset-verification.scheduled=false`로 예약 실행을 끌 수 있다. 이 설정은 AST-007에 조회 외 효과를 추가하지 않는다.

## D. 실행 및 회귀

명령은 `BE`에서 고정 Corretto 21.0.5와 Gradle Wrapper 8.14.3으로 실행했다. 표 시각은 2026-12-12 UTC이며 로그와 소스 해시 목록은 `BE/build/reports/asset-confirmation-stage7/<실행>/`에 있다. DB는 기존 Docker 28.5.1의 `unix:///Users/jaegeunsong/.docker/run/docker.sock`을 `DOCKER_HOST`로 지정해 사용했다. `postgres:17.12-bookworm`의 시험 전용 DB는 `kostolany_integration_stage7`, 인코딩 UTF8이다. 초기 부트스트랩은 `fixture_admin`, 이행은 `foundation_migration`, HTTP 제품은 앱 객체 권한을 받은 `foundation_runtime`으로 실행했다. 컨테이너의 `/var/lib/postgresql/data`를 사용했다. 합성 Auth/JWKS·Storage·Spring·DB는 loopback의 임시 포트에만 열었다.

| 실행 | UTC·종료 코드 | 결과와 다음 검증 |
| --- | --- | --- |
| `compile-01`, `compile-02` | 04:23:01~04:23:19, 1 · 04:23:27~04:23:33, 1 | 초기 Gradle 명령의 잘못된 이름 두 개로 task 선택에서 중단했다. |
| `compile-03` | 04:23:46~04:24:19, 0 | `compileKotlin koreanDocCheck`를 바로잡아 통과했다. 실행 중 OpenAPI 검사기 파일을 편집했으므로 전체 검증 근거는 최종 고정 입력에서 다시 수집했다. |
| `focused-01` | 04:26:49~04:27:44, 1 | `integrationTest --tests com.kostolany.assets.ImageCandidatesIntegrationTest`에서 28개 중 1개 실패했다. 만료 준비의 fixture가 앞선 준비와 확인 ID를 공유해 계약대로 409가 반환됐다. 별도 operationId를 사용하도록 고쳤다. |
| `focused-02` | 04:29:54~04:31:06, 1 | `--continue formatCheck koreanDocCheck integrationTest --tests …`에서 실제 PostgreSQL 통합 33개와 KDoc 2개는 통과했다. 형식 검사의 줄바꿈과 import 순서를 대상 파일만 지정해 정리했다. |
| `focused-03` | 04:32:27~04:33:48, 0 | 같은 집중 명령의 통합 37개와 KDoc 2개를 실제 실행했다. OpenAPI에 네 사진 경로의 HTTP 307개를 대조했고 위반 1,120개를 거절했다. 최종 실행 전 정적 알파 WebP·애니메이션 WebP 반례를 추가했다. |
| `full-01` | 04:34:46~05:43:32, 1 | 전체 명령에서 688개 중 1개가 실패했다. 통합 603개 중 `verifiesAllStaticFormatsAndCurrentAvailability`에서 비압축 알파를 포함한 정적 WebP가 ready 대신 failed였다. 나머지 687개는 통과했으며 오류·JUnit skip은 0이다. |
| `focused-04` | 06:19:46~06:22:12, 0 | 알파 수정 뒤 `--continue formatCheck koreanDocCheck integrationTest --tests …`의 통합 37개와 KDoc 2개가 통과했다. OpenAPI 실제 HTTP 318개를 대조하고 위반 1,196개를 거절했다. |
| `full-02` | 06:22:32~06:36:16, 0 | `./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`의 실행 결과다. 검사 도중 제품·시험·DDL·OpenAPI 입력은 바뀌지 않았다. |

`format-apply-01~04`는 변경된 Kotlin 파일에만 적용했고 종료 코드는 모두 0이다. `node --check validation/draft-contract.cjs`도 통과했다. 별도 검토에서 WebP 캔버스와 기저 이미지의 치수를 함께 확인하고, PNG는 청크 검사 뒤 필요한 픽셀·투명도 자료만 디코더에 전달하도록 했다. 관측 전 전송, 완결된 잘못된 파일, 공급자 본문 유실을 분리했다. 최초 검증에서 중복으로 임대를 갱신하던 쿼리를 제거했고, 쓰기 전 예약과 결과 확정에서 동일 토큰을 계속 확인했다.

`full-01`의 알파 결함은 Corretto에서 동일한 합성 파일로 재현했다. TwelveMonkeys가 WebP의 비압축 알파를 지원하지 않는다는 경고를 내면서 불투명 색상만 디코드한 것이 원인이었다. 비압축 알파는 플래그와 픽셀당 한 바이트 길이를 직접 확인한 뒤 최종 WebP에 보존한다. 색상은 알파 청크를 제외한 검증용 바이트로 디코드한다. 압축 알파는 기존 디코더 검증을 유지한다. 실제 HTTP 시험에 최종 파일의 알파 바이트 일치와 잘못된 알파 필드의 실패를 추가했다. 재현 로그는 `alpha-repro-before.txt`, `alpha-repro-after.txt`에 있다. 이 수정에서 Storage·이미지 검증 port의 입력도 application 값 타입과 바이트로 정리했다. [WebP 알파 계약](https://developers.google.com/speed/webp/docs/riff_container#alpha)

공급자 공식 오류 계약 재대조에서 `NoSuchKey`와 `NoSuchBucket`이 모두 HTTP 404라고 확인했다. 명시된 파일 부재와 호환용 오류 형태는 `UPLOAD_NOT_OBSERVED`, 버킷 부재는 `PROVIDER_UNAVAILABLE`로 분리했다. 집중 실행과 연결했던 첫 전체 실행 호출은 이 회귀가 준비되기 전에 runner의 확인에서 중단되어 Gradle을 실행하지 않았다. 이후 전체 실행에는 분리 회귀를 포함했다. [Supabase Storage 오류 코드](https://supabase.com/docs/guides/storage/debugging/error-codes)

최종 소스에서 합성 JPEG·PNG·WebP의 짧은 정상 작업 한 건은 후보 조회·임대·예약·확정을 포함해 제품 JDBC 읽기 12회, 쓰기 4회, Storage 대역 읽기·쓰기 각 1회였다. heartbeat나 재시도가 없었던 조건이다. AST-007 ready 응답은 계정 초기화 확인과 준비·자산 조인을 합쳐 JDBC 읽기 2회, 쓰기 0회 및 752~756바이트였다. 2,400개 합성 준비를 추가하고 `ANALYZE`한 현재 역할의 `EXPLAIN (ANALYZE, BUFFERS)`에서 조회는 `db_ast_02_10`·`db_ast_01_7`로 1행을 조인하고 shared hit 6·read 0이었다. 후보는 `db_ast_02_ix_4`로 1행을 선택하고 다른 행 3개를 여과했으며 shared hit 5·read 0이었다. 정렬 노드 및 새 인덱스는 필요하지 않았다. `query-plans.json`의 warm 격리 자료는 실제 공급자 지연이나 운영 처리량을 판정하지 않는다.

격리 DB의 독립 연결에서 확인 경합의 실제 잠금 대기와 결과를 관찰했다. 앱 소켓을 커밋 전에 끊은 뒤 같은 확인과 GET에서 최초 결과를 재확인했다. 최종 객체 쓰기 후 커밋 제약 실패는 원자 롤백됐고, staging 부재 상태에서도 같은 예약의 실제 final 바이트로 복구했다. 외부 POST를 지연시키는 동안 행위자 잠금을 `NOWAIT`로 확보했고 만료 임대의 늦은 결과가 새 확정을 바꾸지 못했다. 자동 worker로 ready가 된 프로필 자산은 실제 프로필 Save 뒤 준비 보호가 transferred로 바뀌었다. 초안·발행의 기존 참조 이전과 롤백은 전체 실제 HTTP 회귀에 포함했다.

- `full-02`에서 JUnit **688개**를 모두 다시 실행해 통과했다. 단위 75개, 실제 HTTP/PostgreSQL 통합 603개, architecture 3개, 한글 KDoc 2개, migration 4개, schema comment 1개이며 실패·오류·JUnit skip은 0이다. 사진 통합 37개와 기존 제품 80개 API의 회귀를 포함해 제품 Spring 매핑은 **82/115개**다. 네 사진 API의 실제 HTTP 표본 319개를 대조하고 위반 반례 1,201개를 거절했다. Gradle 플러그인의 `SKIPPED`, Java `NO-SOURCE`, 작업을 수행한 의존 태스크에서 구성되는 `testClasses UP-TO-DATE`는 JUnit 결과와 구분한다.
- `bootJar`를 다시 생성했고 제품 클래스 555개가 같은 실행의 컴파일 산출물과 바이트 일치했다. WebP 3.15.0 런타임을 패키지에서 확인했다. 원본 DDL 000→010→020→030, 패키지의 V1~V4와 통합 OpenAPI는 인계 기준과 일치했다. FE/Web/보관 medium과 스테이징에도 변경이 없었다. 237개 실행 입력의 목록 SHA-256은 `151c7f18c9d0340a0861caef43f4fadacc3190fd8bbcb71bd33c47cf378f2768`이고 JAR은 `b3bb33f2246ab773e760620bb882c73d6781a059c58b9e8b1eaa5f267b4a328e`다. 원본 DDL·Flyway·OpenAPI 개별 값과 현재 Git 상태는 `BE/build/reports/asset-confirmation-stage7/final-audit.json`에 있다.
- 마지막 사진 시험은 DB `55002`, Spring `63764`·`63768` 및 자동 worker 시험용 Spring `64250`, JWKS `63753`, 공급자 대역 `63754`에 열렸다. 즉시 관측한 독립 runtime 역할은 앱 schema 사용과 준비 읽기·쓰기가 가능했고 앱 DDL과 관리 Auth schema 사용은 거부됐다. 최종 실행 18개, 첫 전체 실행 18개, 집중 실행 4개의 전용 컨테이너가 모두 종료됐다. 관측한 임시 TCP 포트 93개에 남은 리스너가 없고 로컬 Docker 컨테이너와 볼륨은 각각 0개였다. `BE/build/supabase-stage7`은 보존했고 Supabase 초기화·복원·신규 `supabaseTest`는 이번 실행에 포함하지 않았다.

## E. 실제 연결 및 다음 묶음

- AST-004의 구현과 현재 검증 근거는 [사진 읽기 권한 기록](BACKEND_ASSET_ACCESS_RESULT.md#asset-access-20261213)을 따른다.
- FE adapter는 로컬 준비 → 서명 업로드 → 같은 bytes의 SHA-256 → AST-003 명령을 연결한다. 타임아웃이나 연결 종료 뒤 확인 식별자와 입력을 보존해 AST-007로 현재 결과를 조회하고 필요한 경우 같은 명령을 재전송한다. 화면은 ready/available일 때 편집기 삽입이나 프로필 Save를 진행한다. `retryAt` 또는 1초→2초→최대 5초 간격으로 읽고 30초 뒤 명시 Check result를 제공한다. Back/Cancel·계정 전환과 늦은 응답의 요청 세대를 별도로 처리한다. 준비 상태가 ready라도 unavailable이면 보유 복구 자료로 다시 준비하는 흐름에 연결한다. 업로드 권한 갱신은 같은 AST-002다.
- AST-004는 현재 독자가 접근할 수 있는 공개 프로필·본문·초안·준비 문맥과 자산 버전을 확인한 뒤 한정된 읽기 권한을 발급해야 한다. Supabase 비공개 버킷·RLS·서명 URL 수명·기기에서의 해결 및 취소를 실제 별도 환경에서 확인한다. AST-005/006 hold, 정리·만료·inventory, Unsplash 준비와 사용 기록의 전송 및 운영 재처리는 개별 검증이 남는다.
- 운영 스토어의 권한·업로드 실패·응답 불명, 실제 Unsplash/Auth/Storage·FE·실기기 연결은 후속이다. 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03을 유지한다. CA-F17과 MM-F15는 같은 CA-P03이다.

<a id="asset-confirmation-rereview-20261212"></a>

## F. 추가 재검토와 커밋 인계

- 착수 HEAD는 `395fedf65587e9361d87b35bcecd4f398f70aeb2`였다. 이전 전수 실행의 소스 입력 237개를 다시 해시해 작업 트리와 대조했다. 당시 구현 파일과 인계 문서만 변경 상태였고 스테이징은 비어 있었다. 제품과 시험을 편집하기 직전에 대상 파일 상태 및 재현 실행의 입력 해시를 재확인했다.
- BE-TX-001~004와 DB-AST-02의 §5.1·§5.4를 재대조했다. 준비의 `deadlineAt`이 임대와 백오프보다 가까워도 기존 계산이 각 고정 길이만 더해 준비 마감 뒤 잠금 회수와 재시도를 예약했다. 새 실제 HTTP/PostgreSQL 시험 `boundsVerificationLeaseAndRetryByPreparationDeadline`에서 수정 전 임대가 약 10초, 다음 재시도가 약 4분 40초 마감을 초과했다. `reproduce-01`은 2026-12-12 06:44:23~06:45:18 UTC에 실행했고 종료 코드 1로 두 경계가 모두 실패했다.
- DB에서 읽은 현재 준비의 마감과 계산된 시각 중 빠른 쪽을 최초 임대·heartbeat 갱신·다음 시도에 적용했다. Camera 준비에서 외부 읽기를 latch로 멈춘 채 독립 연결로 임대를 확인했다. 네 번째 자동 시도의 외부 미관찰 뒤 `retryAt`이 마감과 일치하고 마감이 도래하면 추가 Storage 호출 없이 준비와 자산이 함께 종결되는 회귀를 추가했다. 전체 만료·정리 worker와 AST-007의 읽기 효과는 기존 계약을 따른다. [임대와 재시도 조율](../BE/src/main/kotlin/com/kostolany/server/assets/application/LocalPhotoVerification.kt) · [실제 HTTP/PostgreSQL 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt)
- `focused-01`은 06:46:06~06:49:06 UTC에 `formatCheck koreanDocCheck integrationTest --tests com.kostolany.assets.ImageCandidatesIntegrationTest`를 실행해 종료 코드 0이었다. 사진 통합 38개와 한글 KDoc 2개가 통과했고 실제 HTTP 323개를 대조해 OpenAPI 위반 반례 1,227개를 거절했다. 변경 파일에 실행한 `formatApply`와 `node --check validation/draft-contract.cjs`도 종료 코드 0이다. 이번 기록은 `BE/build/reports/asset-confirmation-rereview-stage7`에 보존한다.
- 첫 전체 재실행 `full-01`은 06:49:07~13:31:17 UTC에 진행했고 종료 코드 1이었다. 통합 604개 중 17개가 HTTP 타임아웃·DB 잠금 관측·인증 유효 기간·초안 시간 제약에서 실패했다. macOS 전원 기록에서 첫 통합 시험 시작 시각인 06:53:50 UTC에 절전이 시작됐고, 반복 절전과 13:30:39 UTC 정상 복귀를 확인했다. 실패와 호스트 기록을 따로 보존했다. 다음 재실행은 동일 소스와 제한값을 사용하고 `caffeinate -i`를 시험 프로세스에만 걸었다.
- 최종 `full-02`는 13:32:58~13:44:33 UTC에 `./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`를 실행해 종료 코드 0이었다. 단위 75개, 통합 604개, 아키텍처 3개, 한글 KDoc 2개, migration 4개, schema comment 1개를 합친 **689개**를 모두 재실행해 통과했다. 실패·오류·JUnit skip은 0이다. 제품 매핑은 82/115개이며 실제 HTTP 323개와 위반 반례 1,227개도 다시 확인했다. 실패했던 17개는 같은 소스·제한값에서 모두 통과했고 이 실행 중 절전 진입 기록은 0건이다.
- 이행·OpenAPI·FE/Web·보관 medium은 인계 버전과 일치했다. 최초 전체 검증본과 비교한 소스 변경은 worker와 회귀 시험 두 파일이다. 재생성된 `bootJar`의 제품 클래스 555개는 현재 컴파일 결과와 바이트가 일치했다. JAR SHA-256은 `17a5f0043aad85981be5c156ce034f6b41efec3d23e561cc8c180f82120c384d`, 실행 입력 목록 SHA-256은 `d972d0b75ac2e7df53baa6f9a0a8a56d9df564b2c1b89ed35c08d3a358aa2a22`다. `final-audit.json`에 실행 입력 237개, 원본 DDL과 V1~V4 해시, 종료 증거를 남겼다.
- 고정 PostgreSQL 17.12 이미지의 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`였다. 최종 사진 시험에서 DB `55021`, Spring `57619`·`57622`·`58085`, JWKS `57606`, Storage 대역 `57607`을 loopback에 열었다. 이번 재검토의 전용 컨테이너 38개와 절전 방지 프로세스를 종료했다. 관측 포트 101개에 남은 리스너와 Docker 컨테이너·볼륨은 0개였다. `BE/build/supabase-stage7`을 보존했다.
