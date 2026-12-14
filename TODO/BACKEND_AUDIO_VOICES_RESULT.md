# 글 듣기 음성 후보 조회 결과

<a id="audio-voices-20261214"></a>

## A. 착수와 근거

서비스7 서른일곱 번째 묶음의 제품 범위는 MED-001 `GET /v1/audio/voices`다. 착수 HEAD `6f49cf0b97a08ae78cf596b4243b16c64787bcab`(`feat: reconcile membership provider events`)는 인계와 일치했다. 최근 이력은 `df1ae64`, `6546fa3`, `fe0035f`, `038e78e` 순이다. 최초 인덱스와 작업 트리 및 미추적 파일이 비어 있었고 편집 직전에는 각 대상의 상태를 다시 확인했다. 적용 범위의 `AGENTS.md` 여부와 `AGENT/SOFTWARE_AGENT`의 공통·백엔드·DB·FE 규칙을 확인했다. 97개 경로, 802개 검사(통합 716개), OpenAPI 표본 961개와 반례 59개, 제품 클래스 765개는 직전 실행 근거다. [직전 재검토](BACKEND_MEMBERSHIP_PROVIDER_EVENTS_RESULT.md#membership-provider-events-precommit-20261214)

| 근거 | 확인·반영 |
| --- | --- |
| [REQ-MEDIA-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md), [REQ-MEM-009](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md), [프로젝트 범위](../AGENT/PROJECT_SCOPE.md) | 현재 로그인 계정의 듣기 혜택, 음성 변경과 재생 설정을 별도로 취급한다. |
| [음성 사전](../FE/src/features/listening/listeningOptions.ts), [Provider](../FE/src/features/listening/ListeningProvider.tsx), [검색 훅과 시험](../FE/src/features/listening/useListeningVoices.test.tsx), [재생 상태와 시험](../FE/src/features/listening/createListeningStore.test.ts) | Emma 기본값과 15개 순서, 이름·섹션·국가를 공백으로 결합한 부분 검색, 최신 검색과 계정 세대, 취소 시 이전 확정 선택·위치 보존을 대조했다. |
| [글 듣기](../medium/flows/Home/Story%20detail/Listening%20to%20a%20story/ANALYSIS.md), [음성 변경](../medium/flows/Home/Story%20detail/Listening%20to%20a%20story/Changing%20voice/ANALYSIS.md), [배속 변경](../medium/flows/Home/Story%20detail/Listening%20to%20a%20story/Changing%20playback%20speed/ANALYSIS.md) | 실제 원본 플레이어 `04_sc_45ddcc1f43a54523a1314ce563abf5ee`, 음성 선택 `03_sc_3b3db04094fe4a189b31e66c28971bcd`·`05_sc_78bee192bd2041a98f6721240f2352d5`, 배속 `03_sc_b6f46f91fdc549b790b4e9c1a434afae`를 열었다. 각각 Speechify 표시, 검색과 Emma·Hans 선택 표시, 2.5×/490 WPM 표시를 확인했다. 화면으로 확인한 표시 및 재생 설정과 FE에서 확인한 취소·실패·늦은 응답 처리의 근거를 구분했다. |
| [API 윤곽](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md), [상세 MED-001~003](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md), [CONTRACTS](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md), [DATABASE](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md), [PROVIDERS](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md), [통합 추적](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md) | 자격·설정·검색 결과의 오류와 nullable 필드, 불변 본문·음원 자료의 후속 경계를 대조했다. 섹션·국가와 보관 표기는 화면 자료다. 발화 언어와 배포 매핑에는 별도의 실제 검증 근거가 필요하다. |

## B. 제품 경계와 판단 근거

- `AudioVoicesController`는 기존 JWT·초기화 계정 계약과 `private, no-store`, 요청 ID, 공통 GET 본문 정책을 적용한다. `q` 이외의 쿼리와 중복 값을 거절한다. 원시 UTF-16 100단위를 정규화 전에 검사한 뒤 NFC → ECMAScript 공백 trim → locale 독립 소문자 → 결합 표시 문자열의 리터럴 포함을 적용한다. 검색 결과는 사전 순서를 따른다. 페이지는 계약에 없다. 계정별 개인 조회 예산은 분당 120회다.
- `AudioVoices`가 read-only `REPEATABLE READ`를 열고 `AccountAccess`로 계정을 확인한 뒤 하나의 UTC 밀리초 `asOf`를 `MembershipReads.requireAudioBenefit`에 넘긴다. QRY-03의 검증 기간과 MEM-002의 `capabilities.audio`를 함께 사용한다. 시작 포함·종료 제외, 공급자 확인 유예, 철회와 두 스토어의 독립 구간을 계승한다. 현재 혜택이 없으면 403 `MEMBERSHIP_REQUIRED`, 미확정 원본 또는 DB 장애는 503 `MEMBERSHIP_UNAVAILABLE`이다. 읽기 범위에서 예약 상세·구매 결과·공개 프로필은 조회할 필요가 없다. [QRY-03 실행 근거](BACKEND_MEMBERSHIP_READ_RESULT.md)
- `AudioVoiceCatalog`는 고정 표시 사전과 배포 설정을 시작 시 하나의 불변 값으로 묶는다. 설정이 없으면 15개 모두 `unconfigured`·빈 `supportedLanguages`·`bindingVersion=null`이다. 검증해 주입한 구성이 있는 항목만 `ready`다. 정상적인 미설정, 검색 결과 0개, 해석할 수 없는 구성의 503 `VOICE_CATALOG_UNAVAILABLE`을 구분한다.
- 이번에 선택한 배포 입력은 `app.media.voice-bindings` 목록이며 항목에는 `voice-id`, `binding-id`, `binding-version`, `supported-languages`가 필요하다. `binding-id`는 검증된 불변 매핑의 내부 식별자다. 알 수 없는 논리 ID, 중복 매핑, 잘못된 언어 태그는 구성 오류로 처리한다. 언어 태그는 BCP 47 형태로 정규화하고 정렬한다. 운영 기본 매핑은 없다. 표시 사전·기본값·공개 매핑 상태·내부 매핑 식별자의 정규 구조에 SHA-256을 적용해 64자리 `catalogVersion`을 만든다. 검색어와 계정은 지문의 입력에서 제외한다. 배포에서 공급자·모델·설정이 실질적으로 바뀌면 불변 매핑의 식별자나 `binding-version`을 갱신한다. 내부 식별자와 공급자 정보는 응답이나 오류에 담지 않는다.

| 규칙 | 구현과 검증 근거 |
| --- | --- |
| BE-ARCH-001/002, BE-TX-001/002 | media API → application, account·membership 공개 application 경계와 단일 읽기 거래. ArchUnit 및 독립 DB 연결에서 커밋한 철회 전후의 스냅샷을 확인한다. [AudioVoices](../BE/src/main/kotlin/com/kostolany/server/media/application/AudioVoices.kt), [MembershipReads](../BE/src/main/kotlin/com/kostolany/server/membership/application/MembershipReads.kt) |
| BE-SEC-001, API-SEC-001 | 공통 JWT·초기화 계정·현재 자격, 응답 캐시 금지 및 로그/오류에 원문 제외. 실제 401·403·409·503, 요청 ID와 제한 헤더 정책을 대조한다. |
| API-LIST-001, API-COMPAT-001, BE-DOC-001 | 고정 순서, 검색과 독립적인 버전, 기존 nullable/타입·오류와 Kotlin 한글 KDoc. 실제 HTTP를 기존 OpenAPI에 대조하고 형식 반례를 넣는다. [카탈로그](../BE/src/main/kotlin/com/kostolany/server/media/infrastructure/AudioVoiceCatalog.kt), [계약 검사](../BE/validation/reading-contract.cjs) |
| FRONT_AGENT 조회 수명·보안 | 검색 응답의 사용자·요청 세대 확인은 FE 후속 어댑터가 담당한다. 현재 권한을 포함한 조회의 캐시 금지와 정상 0건·오류의 구분은 HTTP 시험으로 확인한다. [상태·비동기 규칙](../AGENT/SOFTWARE_AGENT/FRONT_AGENT/STATE_AND_DATA.md), [HTTP 시험](../BE/src/test/kotlin/com/kostolany/reading/ReadingApiIntegrationTest.kt) |
| BE-QUERY-001, DB-INDEX-001, DB-MIG-001 | 기존 QRY-03 재사용. 음성별 DB 조회와 신규 DDL은 필요하지 않으며 전용 DB의 JDBC 횟수와 기존 실행 계획을 확인한다. |

## C. 격리 검증

명령별 로그, 입력 해시, UTC 시각, 종료 코드는 `BE/build/reports/audio-voices-stage7` 아래에 저장한다. 전용 환경은 Corretto `21.0.5`, Gradle Wrapper `8.14.3`, Docker `28.5.1`, 실제 Unix 소켓 `/Users/jaegeunsong/.docker/run/docker.sock`, `docker.io/library/postgres:17.12-bookworm`(`sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`)를 사용한다. Spring, Auth/JWKS, 스토어 대역과 PostgreSQL은 루프백 임시 포트를 사용한다. 전용 `kostolany_integration_stage7`에는 `fixture_admin`으로 시험 자료를 만들고 `foundation_migration`으로 원본 마이그레이션을 적용한 뒤 제한된 `foundation_runtime`으로 업무를 실행한다. 컨테이너 데이터는 전용 `/var/lib/postgresql/data`에 두고 종료 시 컨테이너와 볼륨을 확인한다.

실행에는 확인한 소켓의 `DOCKER_HOST`, 고정 Corretto의 `JAVA_HOME`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 전달했다. 아래 명령은 `BE`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행했다. 표의 시각은 2026-12-14 UTC이며 세부 시작·종료 시각은 `execution.json`에 있다.

| 기록 | 시각 | Gradle 인자 | 종료·근거 |
| --- | --- | --- | --- |
| `compile-01` | 03:42:06–03:42:24 | `compileKotlin` | 1. Spring Boot의 인자 없는 `NoUnboundElementsBindHandler` 생성자가 비공개라 컴파일에 실패했다. 공개 생성자에 `BindHandler.DEFAULT`를 전달하고 다음 확인에서 컴파일했다. |
| `format-01` | 03:45:58–03:46:22 | `formatApply` | 0. 변경된 카탈로그와 통합 시험의 형식을 적용했다. |
| `focused-01` | 03:46:37–03:49:03 | `--continue formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest'` | 1. 한글 주석 2개, 아키텍처 3개 통과. 통합 117개 중 비용 시험 1개 실패. 쿼리 실행 뒤 바인딩 튜플 대신 Spring 콜백까지 `EXPLAIN`의 인자로 넘긴 시험 오류였다. 실제 SQL 파라미터 배열만 추출하도록 수정했다. 이 실행에서도 HTTP 표본 1,015개와 위반 반례 66개 판정은 통과했다. |
| `full-01` | 03:49:26–03:57:27 | `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun` | 0. 요청한 9개 작업 모두 실행했고 검증 입력의 실행 전후 해시가 일치했다. |

별도 정적 대조에서 FE와 서버의 15개 순서, 표시 필드 90개, 기본 Emma가 일치했고 이 문서의 저장소 링크를 확인했다. 증거 파일은 합성 자료를 사용하는 시험 기록이며 실제 고객·공급자 트래픽을 나타내지 않는다.

최종 JUnit은 **807개 통과**다. `test` 76개, `integrationTest` 721개, `migrationTest` 4개, `schemaCommentTest` 1개, `koreanDocCheck` 2개, `architectureTest` 3개이며 실패·오류·JUnit skip은 모두 0이다. 일반 의존 작업 5개(`compileKotlin`, `prepareMigrations`, `processResources`, `jar`, `processTestResources`)는 `UP-TO-DATE`였다. Kotlin 플러그인 구성 확인은 Gradle `SKIPPED`였고 Java 소스 작업은 `NO-SOURCE`였다. `supabaseTest`, 실제 스토어·공급자·FE·기기 연결은 미실행 범위다.

실제 Spring에 중복 없이 **98/115개** 제품 경로가 등록됐다. 음성 통합 5개에서 인증·검색·설정, 같은 버전의 효력 종료, 검증된 유예와 다른 스토어의 현재 권한, 읽는 중 철회, DB 장애 및 업무 무변경을 확인했다. 기존 구매·공개 자격·Friend Link를 포함해 97개 경로를 회귀했고 복원 13개와 공급자 통지 12개를 재실행했다. 통합 읽기 OpenAPI 표본은 1,015개였고, 위반 반례 66개 중 MED-001은 7개다. `bindingVersion` 누락과 상태별 잘못된 null, 논리 음성에 공급자 필드가 들어간 경우 등을 거절했다. 아키텍처 검사도 기존 컴파일 반례와 금지 의존성 반례를 거절했다.

| 실제 HTTP 요청 | JDBC 조회 시도/성공 | JSON UTF-8 바이트 | 대역 호출 |
| --- | --- | --- | --- |
| 15개 전체 | 3/3 | 2,924 | 0 |
| 1개 검색 | 3/3 | 307 | 0 |
| 0개 검색 | 3/3 | 120 | 0 |
| Free 거절 | 4/4 | 172 | 0 |

JDBC 쓰기와 배치는 0회였고 계정·구독·검증 거래·음원 행 수가 조회 전후 일치했다. 현재 유효 구독 하나를 가진 합성 계정의 기존 QRY-03을 같은 실행 역할에서 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`으로 확인했다. 최상위 Nested Loop는 1행, shared hit 9, read 0을 기록했다. `db_mem_04_ix_1`, `db_mem_08_ix_1`, `db_mem_03_6`, `db_mem_01_8`을 사용해 기존 검증 원본을 읽었다. 이 측정은 고정 사전과 대표 계정의 조회 횟수·계획에 대한 근거다. 운영 지연이나 공급자 용량 측정은 후속이다.

검증 입력 285개의 개별 SHA-256은 `verified-inputs.sha256`에 기록했다. 이 목록의 해시는 `ce0ee6bf75eb388f8302d1e879d1c60a89799b11abb4b8fd9b6a41051125b9ff`다. `bootJar` SHA-256은 `6f7aeb48c7114bac81eb98ef378a6fa865b79c60a6515bd79d93ecad69cd2e57`이며 제품 클래스 774개가 컴파일 결과와 바이트 일치했다. 원본 DDL 000/010/020/030과 JAR의 Flyway V1~V4 해시가 직전 검증 근거와 일치했다. OpenAPI 해시는 `e54065a9f550e811d724e260fa51d88aefeb7187a626659d44183bd00dd2f237`로 일치했다. 개별 DDL·Flyway 해시와 전용 컨테이너 ID·포트는 `final-audit.json`, SQL 실행 계획은 `full-01/query-plans.json`에 저장했다. 기능별 실행 1개와 전체 실행 18개 전용 DB의 시작·종료가 대응했고 임시 포트 79개에 남은 리스너가 없었다. 실행 후 Docker 컨테이너·볼륨은 0개이며 `BE/build/supabase-stage7` inode `73614874`를 확인했다.

## D. 실제 연결과 다음 구현 인계

- FE 연결에서 계정 전환, 검색 세대 변경, 취소·닫기 이후 도착한 응답을 폐기한다. 설정 미완료 음성에는 안내를 표시하고 이전 확정 선택과 재생 위치를 유지한다. MED-002는 조회한 `voiceId`와 `voiceCatalogVersion`을 받는다. 속도와 현재 위치는 기존 기기 상태로 유지한다.
- MED-002·003은 불변 `contentVersion`과 현재 글 접근·듣기 자격을 재검사하고, AUD-01~03의 세대·권한·출력 검증을 적용한다. 합성 접수 응답을 잃은 뒤 유료 작업을 자동 재전송하지 않도록 실제 작업·출력 ID 복구 정책을 검증한다. 긴 본문을 전부 합성하는 분할·순서와 확인된 음성/발화 언어 매핑, 실제 TTS 및 Storage 전달, FE·기기 테스트가 남는다. 공급자 매핑과 긴 본문의 선행 조건은 [MM-P01](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)에 남긴다.
- 후속 MED-002·003은 현재 자격과 음성 매핑을 이어 받아 접수·분할·응답 유실 복구·서명 경계에 연결했다. [음원 준비와 재생 권한 검증](BACKEND_AUDIO_PREPARATION_RESULT.md#audio-preparation-20261214)
- 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03 및 서비스8~10 미착수 판정을 유지한다. [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md)

<a id="audio-voices-precommit-20261214"></a>

## E. 커밋 전 백엔드 규칙 재검토

재검토 착수 HEAD는 `6f49cf0b97a08ae78cf596b4243b16c64787bcab`였으며 해당 묶음의 변경 13개가 작업 트리에 있었다. 스테이징은 비어 있었다. `AGENTS.md` 적용 여부를 다시 확인했고, C절의 최초 실행 근거를 보존했다.

| 규칙과 검토 범위 | 발견과 보완 |
| --- | --- |
| BE-ARCH-001/002, BE-SEC-001, API-SEC-001 | Spring Boot의 기본 설정 바인더는 찾지 못한 placeholder를 문자열로 남긴다. printable ASCII 검사만 통과한 미해결 `binding-version`이 `ready` 응답의 버전으로 노출될 수 있었다. 실제 HTTP에서 503 기대에 200이 반환되는 문제를 재현했다. 필수 치환을 마친 배포 입력에만 기존 매핑 검증을 적용한다. 미해결 설정은 원문 없이 `503 VOICE_CATALOG_UNAVAILABLE`로 응답한다. 같은 컨텍스트에서 MEM-002는 정상으로 유지된다. 해석 가능한 값은 공개 `bindingVersion`과 새 카탈로그 버전에 반영된다. |
| API-SEC-001, API-COMPAT-001 | 공통 개인 조회 예산의 실제 HTTP 시험을 추가했다. 한 계정의 120회 성공과 121회째 429, 창 종료까지 `Retry-After` 60·1초, 다른 계정의 성공, 다음 창의 예산 복구를 고정 시각과 실제 요청으로 확인한다. |
| BE-TX-001/002, BE-QUERY-001, DB-INDEX-001, DB-MIG-001, BE-DOC-001, API-LIST-001 | 공통 인증·QRY-03·단일 읽기 스냅샷, 조회 전후 업무 데이터, JDBC 비용, 원본 스키마와 기존 마이그레이션, 고정 정렬과 nullable 응답, 한글 KDoc 및 모듈 경계를 다시 대조했다. |

`precommit-repro-01`은 2026-12-14 UTC 04:29:14–04:31:14에 C절과 같은 격리 환경에서 `integrationTest --tests '*ReadingApiIntegrationTest'`를 실행했다. 종료 코드 1, 118개 중 위 설정 시험 1개 실패다. 새 호출 제한 시험은 통과했다.

`precommit-full-01`은 같은 날 UTC 04:31:34–04:39:04에 C절 전체 검사 명령을 재실행했고 종료 코드 0이었다. 요청한 9개 작업 모두 실행했다. `prepareMigrations`, `processResources`, `processTestResources`, `compileTestKotlin`은 `UP-TO-DATE`, Kotlin 플러그인 구성 확인은 Gradle `SKIPPED`, Java 소스 작업은 `NO-SOURCE`였다. 전체 **808개 통과**, PostgreSQL 통합 722개 및 MED-001 통합 6개, 실패·오류·JUnit skip 0이다. 실제 읽기 HTTP 표본 1,143개가 OpenAPI에 일치했고 위반 반례 66개를 거절했다. 제품 경로 98/115개를 확인했고 조회 성공 3회·Free 거절 4회의 JDBC 측정이 재현됐다. 음원 작업과 외부 호출은 0회였다.

재검토 산출물의 SHA-256은 `bootJar` `6bc7992195ff4e2ce843f91edadd5e98f4e0c021b7ae5640ca9c390a9b75abbd`, 입력 285개 목록 `4ec151bd4cf1d1a5a400a7873109d7f86e65fdce9765c902b9ca43c2c85e40e4`다. JAR 제품 클래스 774개가 컴파일 결과와 바이트 일치했고 원본 DDL·Flyway V1~V4·OpenAPI 해시가 C절과 일치했다. 전용 DB는 재현 1개와 전체 검사 18개를 정리했다. 이번 재검토의 임시 포트 81개에서 남은 리스너가 없고 Docker 컨테이너·볼륨은 0개였다. `BE/build/supabase-stage7` inode `73614874`가 일치했다. 검사·입력·스테이징 및 커밋 대조 근거는 `BE/build/reports/audio-voices-stage7/precommit-*`에 기록한다.
