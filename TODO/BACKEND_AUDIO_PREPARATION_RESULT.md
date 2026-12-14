# 글 듣기 음원 준비·합성과 재생 권한 결과

<a id="audio-preparation-20261214"></a>

## A. 착수와 계약 근거

서비스7 서른여덟 번째 묶음은 MED-002와 MED-003을 대상으로 한다. 착수 HEAD는 인계 커밋 `c78cb8f44025ada39ee9da04aeaefdad3afc6ba8`(`feat: add audio voice catalog API`)였고 인덱스·작업 트리·미추적 상태가 비어 있었다. 편집할 경로의 상태를 다시 확인했다. 적용 범위의 AGENTS.md를 점검했고 공통·백엔드·DB·FE 규칙을 대조했다. 제품 98/115개·JUnit 808개·통합 722개와 계약 표본 1,143개/반례 66개는 직전 증거다. [MED-001 인계와 최종 재검토](BACKEND_AUDIO_VOICES_RESULT.md#audio-voices-precommit-20261214)

| 근거 | 적용 |
| --- | --- |
| [REQ-MEDIA-001](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md), [REQ-MEM-009](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md), [프로젝트 범위](../AGENT/PROJECT_SCOPE.md) | 글 접근, 현재 듣기 혜택, 재생 자료의 준비, 기기 재생을 독립 단계로 유지한다. |
| [FE 재생 전이와 시험](../FE/src/features/listening/createListeningStore.test.ts), [계정 세대](../FE/src/features/listening/ListeningProvider.tsx), [재생 UI](../FE/src/features/listening/ListeningPlayer.tsx), [옵션 시트](../FE/src/features/listening/ListeningOptionSheet.tsx) | 로딩 요청 중복과 취소·실패 후 확정 선택 및 위치를 보존하고, 계정 전환과 A→B→A의 늦은 응답을 폐기한다. |
| [보관 글 듣기](../medium/flows/Home/Story%20detail/Listening%20to%20a%20story/ANALYSIS.md), [음성 변경](../medium/flows/Home/Story%20detail/Listening%20to%20a%20story/Changing%20voice/ANALYSIS.md), [배속 변경](../medium/flows/Home/Story%20detail/Listening%20to%20a%20story/Changing%20playback%20speed/ANALYSIS.md) | 원본 `04_sc_45ddcc1f43a54523a1314ce563abf5ee` 플레이어의 시간·1×와 Speechify 표기, `05_sc_78bee192bd2041a98f6721240f2352d5`의 Hans 체크, `03_sc_b6f46f91fdc549b790b4e9c1a434afae`의 2.5× 표시를 확인했다. 이 자료는 화면 동작을 보여 주며 실제 음성 매핑과 파일은 통제 시험에서 별도로 검증했다. |
| [API 윤곽](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md), [상세 MED-002·003](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md), [DTO 계약](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md), [AUD 원본](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md), [공급자 경계](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md), [MM-P01](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md), [통합 추적](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md) | AUD-01~03, 불변 CNT 표현, QRY-03과 기존 OpenAPI를 사용한다. |

## B. 준비 접수와 전달 승인

- `AudioPreparations`는 AppUser, 멤버십 원본, 현재 글, AUD 자원·준비 순서로 명령을 처리한다. 본문 revision과 표현, catalog version, 공급자 계정 및 엔진을 가리키는 불변 배포 binding을 결속한다. 글 공개·차단 조건과 QRY-03 검증 구간은 기존 공개 application 경계를 사용한다. 현재 처음 승인한 24시간 보호와 준비 명령의 멱등 복구가 서로 다른 증거다.
- AUD-01의 operation ID와 지문은 계정별 응답에 결속하고 AUD-02의 유일 키로 동일 불변 입력을 공유한다. AUD-03의 순번·경계·해시는 자원 및 준비 접수와 함께 커밋한다. 공급자에 보낼 정확한 입력은 원문·추출/분할 버전·내부 매핑·조각 끝 위치에 결속한다. 내부 매핑 식별자는 공급자 식별자, 배포 버전, 발화 언어 집합을 해시하므로 공급자 ID가 같아도 배포 버전이 바뀌면 새 자원을 사용한다. 화면의 배속과 위치는 저장하지 않는다.
- 파일 권한은 준비 소유권·현재 글 접근·현재 듣기 자격·현재 세대와 기술 보호 내에서 발급한다. 서명은 DB 거래 밖에서 하고 결과를 건네기 전에 현재 범위를 다시 읽는다. 파일 경로는 미리 정한 비공개 음원 버킷과 한 객체에 결속한다. 최대 60초, 보호와 자격 상한을 적용한다. 이미 전달한 주소는 발급 시의 만료까지 사용할 수 있으며 이후 발급에는 현재 권한을 다시 확인한다. 빈 조회·타인·철회·삭제·서명 장애가 서로 다른 상태다. [Supabase 서명 수명](https://supabase.com/docs/reference/javascript/storage-from-createsignedurl)

## C. 합성·파일 검증과 운영 경계

- 작업자는 DB에서 AUD-02의 due와 ownership을 확보하고, 해당 AUD-03 조각을 sending으로 커밋한 뒤 거래 밖에서 공급자 경계를 호출한다. 확인된 task ID나 예약 위치만 다시 조회한다. 요청 유실 뒤 접수 여부가 불명인 조각은 unknown으로 남긴다. 미전송이 증명된 공급자 응답만 제한적으로 재실행한다.
- 세대와 PostgreSQL 시각으로 판정한 lease를 다시 확인한 경우에만 검증한 조각 파일을 반영한다. 저장할 완성 객체의 키·크기·실제 길이·SHA-256을 먼저 예약한다. 저장 후 결과 커밋에 실패하면 예약 객체를 검사하고 기존 결과를 확정한다. 전체 조각의 순서·범위·지문과 마지막 MPEG를 검사하고, MP3는 정규 PCM 시간축으로 디코딩한 뒤 조립하여 재인코딩한다. 공급자와 외부 저장소의 실제 계정은 연결하지 않았다. [FFmpeg 포맷 문서](https://ffmpeg.org/ffmpeg-formats.html)
- 이번 배포 설정은 `app.media.ffmpeg-path`에 설치된 실행 파일의 절대 경로를 받는다. `app.media.audio-worker-enabled`는 배포가 검증된 공급자·파일 경계를 연결했을 때 켠다. 실제 TTS 어댑터의 선정과 운영 연결은 후속 범위다. 현재 실제 HTTP 합성은 시험에만 등록한 루프백 대역으로 검증한다. 제작 음원은 테스트 톤이다. `app.storage-signing.audio-bucket`은 사진 버킷과 분리한 비공개 버킷을 지정한다.
- BE-ARCH-001/002는 media가 조율하고 reading·membership·assets의 공개 타입만 소비하는 모듈 검사로, BE-SEC-001/API-SEC-001/SB-FILE-001은 404 격리·403 철회 및 서명 후 재검사로 확인한다. BE-TX-001~004/API-WRITE-001은 원자적 접수·동일 의도·실제 잠금·fencing·저장 뒤 커밋 실패의 복구로 확인한다. BE-QUERY-001/DB-INDEX-001은 대표 요청 JDBC와 실행 계획으로, DB-MIG-001/DB-DOC-001은 원본 DDL·Flyway 및 스키마 주석 검사로, BE-DOC-001/API-COMPAT-001은 한글 KDoc과 실제 HTTP/OpenAPI 반례로 검증한다.

## D. 실행과 결과

격리 실행 기록은 `BE/build/reports/audio-preparation-stage7`에 저장한다. Corretto 21.0.5·Gradle Wrapper 8.14.3·Docker 28.5.1, 실제 Unix 소켓 `/Users/jaegeunsong/.docker/run/docker.sock`, `docker.io/library/postgres:17.12-bookworm`의 digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`를 확인했다. Spring·Auth/JWKS·TTS·Storage·PostgreSQL은 루프백 임시 포트로 열고 전용 시험 데이터는 컨테이너의 `/var/lib/postgresql/data` 볼륨에 둔다. 이전 Supabase 시험 작업 위치를 보존한다.

Gradle은 `BE`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행했다. 확인한 `DOCKER_HOST`, Corretto `JAVA_HOME`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 사용했다. 두 차례 저장소 루트에서 실행 래퍼를 호출했을 때 보고서 경로를 열지 못해 종료 코드 1·2가 반환됐으며 해당 호출의 Gradle은 미실행이다. 실행 위치를 `BE`로 바로잡았다. `execution.json`의 시작·종료 시각은 UTC다.

| 기록 | UTC 시각 | 범위 | 종료 및 조치 |
| --- | --- | --- | --- |
| `compile-02` | 04:59:30–05:00:09 | `formatApply compileKotlin` | 0. 제품 컴파일 확인. |
| `focus-01` | 05:03:10–05:05:46 | 포맷·한글 문서·아키텍처·읽기 통합 | 1. 통합 124개 및 OpenAPI 표본 1,201개·반례 71개는 통과했다. Storage와 시험 HTTP 객체의 접근자 두 곳에서 한글 KDoc 검사가 실패해 초기화 시 값으로 확정하는 속성으로 정리했다. |
| `focus-02` | 05:08:28–05:11:06 | 포맷·한글 문서·아키텍처·분할 단위·읽기 통합 | 1. 다른 시험에 남은 준비가 worker의 첫 후보를 바꿔 경합/유실 단언 2개가 실패했다. 전용 DB에서 시험 종료 때 대기 작업을 정리했다. 기존 MED-001의 nullable 반례는 첫 항목이 ready인 혼합 사전을 선택해 실패했다. 검사 대상 첫 항목이 실제 unconfigured인 HTTP 표본을 고르도록 수정했다. |
| `focus-03` | 05:12:54–05:15:42 | 포맷·한글 문서·아키텍처·분할 단위·읽기 통합 | 1. 정밀도가 sub-ms인 시각을 `timestamptz(3)`에 넣었을 때 다음 즉시 실행 시각이 올림됐다. 고정 시각의 작업 회차가 예정 시각에 도달하지 못해 유실 복구와 매핑 변경 시험이 실패했다. 접수·due 비교·작업 반영 시각을 DB 열과 같은 밀리초 정밀도로 절삭하고 0.7ms 경계 시계를 시험에 사용했다. OpenAPI 표본 1,356개·반례 71개는 통과했다. |
| `focus-04` | 05:16:55–05:19:45 | `--continue formatApply koreanDocCheck architectureTest test --tests '*AudioPlanTest' integrationTest --tests '*ReadingApiIntegrationTest'` | 0. 읽기 통합 127개, OpenAPI 표본 1,367개·반례 71개, 한글 문서·아키텍처·분할 단위 검사 통과. 입력 해시 일치. |
| `full-01` | 05:19:51–05:28:16 | `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun` | 0. 요청한 9개 작업이 모두 실행됐고 최종 검증 입력의 실행 전후 해시가 일치했다. |

별도 코드 검토에서 같은 공급자 ID의 배포 버전만 달라지면 종전 자원에 합류할 수 있다는 점을 확인했다. 내부 매핑 키에 버전·언어 집합을 포함시키고 실제 HTTP에서 같은 본문이 새 자원으로 처리되는 사례를 추가했다.

최종 파일 경로는 권한 승인 시 resource ID·generation·검증 SHA-256으로 다시 계산한다. 조각 경로를 음원 자원 행에 강제로 연결한 경우 응답은 unavailable이며 Storage 서명 호출은 발생하지 않았다.

| 실제 요청 | JDBC 조회 | JSON UTF-8 바이트 | 외부 호출 |
| --- | ---: | ---: | --- |
| 새 준비 접수 202 | 17 | 326 | 합성 0 |
| 동일 명령 진행 중 복구 200 | 15 | 326 | 합성 0 |
| 준비 완료 결과 200 | 12 | 1,005 | Storage 서명 1, 합성 0 |

대표 합성 자료에서 준비 조회의 실행 계획은 인덱스 `db_aud_01_ix_1`와 자원 PK `db_aud_02_9`를 사용했고 1행·shared hit 4를 기록했다. due 후보 SQL은 이미 첫 claim이 진행된 작은 시험 집합에서 재실행한 결과로 0행·shared hit 7이었다. 해당 계획은 현재 데이터에서 정렬과 순차 조회를 선택했다. 스키마에는 `db_aud_02_ix_1 (next_attempt_at,id)`와 조건부 조각 인덱스가 있으며 이번 실행으로 운영의 후보 밀도나 인덱스 선택을 보장하지 않는다. 조회 전후 JDBC 쓰기는 0이고 재확인으로 보호 기한을 연장하지 않았다.

최초 전체 실행은 **819개 통과**이며 단위·일반 78개, PostgreSQL 통합 731개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 각각 0이다. 신규 음원 HTTP 통합 9개와 긴 입력·grapheme 단위 시험 2개를 포함한다. 기존 98개 경로를 회귀해 Spring에 중복 없이 100/115개 등록을 확인했다. 실제 읽기 HTTP 표본 1,367개가 OpenAPI에 일치했고 위반 반례 71개를 거절했다. 일반 의존 작업 6개는 `UP-TO-DATE`, Kotlin 플러그인 구성 확인은 Gradle `SKIPPED`, Java 소스 관련 작업은 `NO-SOURCE`였다. `supabaseTest`와 실제 공급자·Storage·FE·기기 검증은 미실행 범위다.

합성과 실제 디코딩에는 루프백 스토리지·합성 대역과 로컬 FFmpeg `8.0.1`을 사용했다. PostgreSQL `17.12 (Debian 17.12-1.pgdg12+1)` 전용 DB `kostolany_integration_stage7`가 UTF8이며 `fixture_admin`으로 준비하고 `foundation_migration`으로 적용한 뒤 최소 권한 `foundation_runtime`으로 시험했다. 집중 실행 4개와 전체 실행 18개의 전용 DB 시작·종료가 일치했다. 임시 포트 223개에 리스너가 없고 Docker 컨테이너·볼륨과 음원 변환 임시 경로가 남지 않았다. `BE/build/supabase-stage7` inode `73614874`가 착수와 일치했다.

검증 입력 295개의 개별 SHA-256은 `verified-inputs.sha256`에 기록했다. 목록 SHA-256은 `875ac93220a49f2157644d40ea44ec9d3e81be25e553b0fd061ab0bca00781ba`다. `bootJar` SHA-256은 `e8895297b007ce448468def924e7638bec483a05f2ab6fde33b864aec237eb43`이며 제품 클래스 811개의 바이트가 컴파일 결과와 일치했다. 원본 DDL 000/010/020/030, JAR 속 Flyway V1~V4, OpenAPI의 SHA-256이 직전 검증과 일치했다. 개별 해시·전용 자원 ID와 포트는 `final-audit.json`, 실행 계획은 `full-01/query-plans.json`에 기록했다.

## E. 후속 연결

- MED-004·005 구현과 격리 검증을 이어서 기록한다. [오프라인 목록과 자료 전달 결과](BACKEND_OFFLINE_DOWNLOAD_RESULT.md#offline-download-20261214), [커밋 전 재검토](BACKEND_OFFLINE_DOWNLOAD_RESULT.md#offline-download-precommit-20261214)
- FE는 동일 operationId로 결과를 조회·복구하고, 이전 확정 음성과 위치를 유지한다. 글·계정·요청 세대 변경 이후 도착한 응답을 폐기한다. 배속은 기기 상태이며 서버 합성을 추가로 호출하지 않는다. URL 만료에는 현재 준비 결과를 다시 조회하고 기술 보호가 끝난 뒤에는 명시적 재준비를 요청한다.
- 실제 15개 voice binding의 인증된 카탈로그와 발화 언어·긴 본문 전체 출력, 엔진/계정 한도·보존·결과 복구, 실제 Storage와 기기 테스트는 후속이다. MED-004·005에는 현재 자격과 글 접근의 공용 경계, 파일별 증거와 기술 보호, 오프라인 권한·기간 및 제3자 자산 계약의 검증을 인계한다. 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03 및 서비스8~10 판정을 유지한다.

<a id="audio-preparation-precommit-20261214"></a>

## F. 커밋 전 백엔드 규칙 재검토

착수 HEAD는 `c78cb8f44025ada39ee9da04aeaefdad3afc6ba8`였고 스테이징은 비어 있었다. 작업 트리에는 MED-002·003 제품·시험·기록에 해당하는 21개 경로가 있었다. 적용 범위의 AGENTS.md 및 원본 설계와 대조했고 D절 최초 구현 증거를 유지했다.

| 규칙 | 재현·보완 |
| --- | --- |
| SB-FILE-001, BE-SEC-001, MM-P01 | 전용 DB에서 조각 경로를 다른 자원 UUID가 포함된 형식상 유효한 키로 바꾸면 worker가 해당 경로를 사용하는 대신 실패해야 한다. 수정 전 실제 응답이 `preparing`으로 남았다. 저장과 작업에서 동일한 경로 함수를 사용한다. 외부 읽기·유료 POST·객체 쓰기 전에 음원 ID·세대·순번이 일치하는지 확인한다. |
| BE-TX-002/003/004, BE-PIPE-004 | 공급자가 같은 작업을 계속 `Accepted`로 반환하면 자동 확인 예산이 소진돼도 `preparing`과 예정 시간이 유지됐다. 불명 응답에 적용하던 상한을 계속 접수 중인 응답과 반복 장애에도 적용한다. 40회 연속 복구 회차에도 검증 결과가 없으면 `unknown`과 기존 task ID를 남긴다. 조각 검증 증거를 커밋하면 다음 조각의 예산을 초기화한다. 기존 준비 GET은 작업을 재개하지 않으며 새 명시 준비는 동일한 작업만 확인한다. |
| API-COMPAT-001, SB-FILE-001 | 오디오 버킷이 기존 사진 버킷과 충돌하거나 올바른 이름이 아니면 음원 기능만 사용 불가 상태로 둔다. 기존 사진 설정으로 앱을 초기화하고 일반 조회를 유지한다. |
| BE-TX-001/004, BE-ARCH-001/002 | 공유 음원 신청자의 자격 상실은 해당 계정의 조회 결과로 판정한다. 기존 QRY-03을 그대로 쓰는 `MembershipReads.audioBenefitUntil`이 자격의 부재를 반환하므로 회차의 전체 읽기 거래가 롤백 전용으로 바뀌지 않는다. 다른 신청자의 현재 자격으로 작업을 계속할 수 있다. 두 계정 모두 자격을 잃으면 합성 없이 보류하고 공급자 확인 예산을 유지한다. MED-001·002·003의 요청 계정에 대해서는 기존 권한 오류를 유지한다. [Spring 참여 트랜잭션의 롤백 전파](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html), [Spring 6.2 MANDATORY](https://docs.spring.io/spring-framework/docs/6.2.x/javadoc-api/org/springframework/transaction/annotation/Propagation.html#MANDATORY) |
| BE-ARCH-001/002, BE-QUERY-001, BE-DOC-001, DB-INDEX-001, DB-MIG-001, API-SEC-001/API-WRITE-001 | media의 자격·본문·Storage 공개 경계, 동일 명령 잠금과 세대, 실패 커밋 복구, 서명 뒤 자격 재확인, 조회 SQL과 한글 KDoc를 대조했다. 공급자 한도 판정 인터페이스에는 거래 중 외부 I/O 금지를 명시했다. |

`precommit-repro-01`은 2026-12-14 UTC 05:32:08–05:34:36에 직전 격리 환경에서 `integrationTest --tests '*ReadingApiIntegrationTest'`를 실행했다. 129개 중 조각 경로와 접수 중 자동 확인의 두 반례가 실패했고 종료 코드는 1이었다. `precommit-format-01`에서 `formatApply`를 실행해 종료 코드 0을 확인했다.

`precommit-full-01`은 05:36:02–05:37:21에 실행했다. 정상 조각 진행의 누적 횟수가 뒤쪽 조각의 확인 예산을 조기에 소진할 수 있어 이번 실행을 중단했다(종료 코드 143). 확인한 해당 전용 DB와 볼륨이 종료됐고 포트 55023에 리스너가 남지 않았다. 뒤쪽 조각의 결속·확인 예산이 보존되는 회귀 시험을 추가하고 포맷과 전체 검사를 다시 실행했다.

`precommit-format-02`는 05:38:57–05:39:16에 `formatApply`를 수행했다(종료 코드 0). `precommit-full-02`는 05:39:16–05:42:55에 실행했다. 공유 자원의 신청자 중 자격을 잃은 계정의 예외가 참여 읽기 거래를 롤백 전용으로 만들 수 있어 통합 검사 중단 후 단일 재현으로 전환했다(종료 코드 143). 확인한 전용 DB와 볼륨이 종료됐고 포트 55026에 리스너가 남지 않았다.

`precommit-repro-02`는 05:43:18–05:44:06에 `integrationTest --tests '*ReadingApiIntegrationTest.audioPreparationKeepsWorkingForRemainingEligibleRequester'`를 실행했다(종료 코드 1). 두 계정이 철회됐을 때 보류 회차의 작업 시도 횟수가 0 대신 1이었다. 같은 실행에서 읽기 전체 표본을 요구하는 OpenAPI 검사도 단일 필터로 실행돼 CNT-001 표본 부재를 보고했다. 마지막 실행에서 읽기 시험 전체를 포함해 두 경계를 확인했다.

`precommit-format-03`은 05:44:37–05:44:59에 `formatApply`를 수행했다(종료 코드 0).

`precommit-full-03`은 05:45:00–05:53:37에 D절과 같은 9개 작업을 요청했다(종료 코드 1). PostgreSQL 통합 736개 중 두 신규 사례에서 300초 앞으로 이동한 시계가 180초 수명의 합성 JWT를 만료시켜 `401 AUTH_INVALID`를 반환했다. 다른 통합 사례 734개는 통과했고 `check`는 통합 실패로 실행되지 않았다. 자동 확인 상한 시험은 예정 시간이 지났음을 확인하는 데 충분한 60초만 이동하도록 변경했다. 공유 자격 시험은 300초 보류를 유지하고 해당 시각에 유효한 JWT를 사용하도록 수정했다. 제품 인증 설정과 이 실행에서 빌드한 제품 소스는 그대로 사용했다.

`precommit-format-04`는 05:53:52–05:54:10에 `formatApply`를 수행했다(종료 코드 0). `precommit-full-04`는 05:54:11–06:02:52에 D절의 9개 작업을 모두 `--rerun`으로 실제 실행했다(종료 코드 0). 의존 작업 6개는 `UP-TO-DATE`, Kotlin 플러그인 구성 확인은 Gradle `SKIPPED`, Java 컴파일은 `NO-SOURCE`였다. 실행 전후 검증 입력의 SHA-256은 일치했다.

최종 **824개 통과**다. PostgreSQL 통합 736개에 음원 준비·결과 HTTP 시험 14개가 포함된다. 단위·일반 78개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개였으며 실패·오류·JUnit skip은 각각 0이다. 제품 HTTP 경로 100/115개를 확인했다. 읽기 HTTP 표본 1,394개를 기존 OpenAPI에 대조하고 위반 반례 71개를 거절했다. 대표 신규 접수·동일 명령 복구·완료 조회의 JDBC 호출은 각각 17·15·12회였고 완료 조회의 Storage 서명은 1회였다. 실행 계획은 `precommit-full-04/query-plans.json`에 보관한다.

검증 입력 295개는 `precommit-verified-inputs.sha256`에 기록했다. 목록 SHA-256은 `514d787bd9ed9353b86e32151e4e6812e4a3cf4423590d9a8bcb4d320e0726d0`이다. `bootJar` SHA-256은 `802639a41792ef6779aac80c53fc385cf173d428625143fae44473865ffd0d12`이며 제품 클래스 812개가 컴파일 결과와 바이트 단위로 일치했다. 원본 DDL·Flyway V1~V4·OpenAPI의 SHA-256은 직전 묶음과 일치했다. 개별 해시와 실행별 포트는 `precommit-final-audit.json`에 저장했다.

최종 실행에서 생성한 전용 DB 18개를 모두 종료했고 루프백 임시 포트 94개의 리스너가 제거됐다. 보관한 실행 기록 전체의 고유 포트 463개에도 리스너가 없었다. Docker 시험 컨테이너·볼륨과 음원 변환 임시 디렉터리가 남지 않았고 기존 `BE/build/supabase-stage7` inode `73614874`를 확인했다. 실제 TTS 매핑·Storage·FE·기기 연결과 MM-P01의 공급자 검증은 E절 후속 범위다.
