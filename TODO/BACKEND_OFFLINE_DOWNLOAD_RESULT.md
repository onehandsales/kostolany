# 오프라인 목록 스냅샷과 자료 전달 검증

<a id="offline-download-20261214"></a>

## A. 착수와 사용 근거

서비스7 서른아홉 번째 묶음이다. 착수 HEAD는 `3d69fa658e6248d29af16e0781e5df045f74690f`(`feat: add audio preparation and playback authorization`)였고 인덱스·미커밋·미추적 상태가 비어 있었다. 최근 커밋과 적용 범위의 AGENTS.md를 확인하고 대상 파일의 상태를 편집 전에 확인했다. 제품 경로 100/115개와 전체 검사 824개는 이전 묶음의 실행 기록이다. [직전 MED-002·003 인계](BACKEND_AUDIO_PREPARATION_RESULT.md#audio-preparation-precommit-20261214), [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md)

| 요구·원본 | 구현에 사용한 근거 |
| --- | --- |
| REQ-MEDIA-002/003, REQ-MEM-009, REQ-READ-001, NFR-005 | 현재 소유 목록과 검증한 연속 자격 구간을 판정한다. 서버의 자료 전달, 오프라인 자격, 기기 파일 저장·완료는 각각 별도의 결과다. [미디어 요구](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md), [제품 범위](../AGENT/PROJECT_SCOPE.md) |
| FE 다운로드의 상태와 기기 범위 | DownloadControl은 진행 중 정지, 완료 시 제거, 그 외에는 시작을 요청한다. DownloadProvider와 createDownloadStore는 계정·작업 세대와 취소를 확인한다. publishedDownload와 관련 시험에는 현재 기기 모의 자료·이전 사본 보존·늦은 응답 폐기가 있다. [FE 다운로드](../FE/src/features/downloads), [세대·실패 시험](../FE/src/features/downloads/createDownloadStore.test.ts) |
| 보관 medium 원본 | 화면 01에서 4 stories와 다운로드 버튼, 02에서 정지 사각형, 03에서 채워진 목록·글 다운로드 표시를 확인했다. 중단 결과·실패·부분 다운로드·캐시 만료·비행기 모드의 범위는 FE 계약과 후속 기기 검증을 따른다. [원본 분석과 세 화면](../medium/flows/Library/List%20detail/Downloading%20a%20list/ANALYSIS.md) |
| 원본과 응답 계약 | MED-004에서 DB-LIB-01/02와 현재 CNT 본문·QRY-03·AST 상태를 결속한다. MED-005에서 동일 스냅샷과 소속, 완전한 Story와 모든 파일의 검증 자료를 확인한다. [API와 상태](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md), [DTO](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md), [추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md), [CA-P03](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#offline-sharing) |

2026-12-14 Medium 공식 도움말에서 목록 다운로드·버튼 재탭 제거와 앱의 오프라인 읽기 혜택을 대조했다. 상품 구성과 가격은 기존 Kostolany 계약을 따른다. [목록 관리](https://help.medium.com/hc/en-us/articles/214993247-Create-and-manage-lists), [Medium 혜택](https://help.medium.com/hc/en-us/articles/115004545567-Medium-plans)

## B. MED-004 목록 승인과 스냅샷

- media의 `OfflineDownloadQueries`가 반복 가능한 읽기에서 본인 활성 목록, 확정 소속, 현재 검증 자격과 공개 읽기 접근을 결합한다. 차단된 글은 소속 식별자와 위치만 표시한다. 전체 스냅샷에 소속 버전·incarnation·정렬 위치·UTF-8 메모 지문, 불변 revision, 현재 공개 작성자·Publication·토픽 표시 및 파일 검증 근거를 결속한다. 발급 시각과 URL·서명은 제외한다.
- 목록 소유 모듈이 PostgreSQL에서 메모의 SHA-256만 일괄 투영한다. 읽기 모듈은 전체 후보의 작은 표시 값과 참조만 일괄 조회하고, 현재 페이지의 본문·메모는 최대 8개씩 조립한다. 전체 순서의 JCS SHA-256은 다른 페이지의 변경도 감지한다. 커서는 별도 목적의 기존 HMAC 키로 사용자·목록·페이지 크기·버전·스냅샷·위치를 결속한다. 응답은 2MiB 안에서 항상 완전한 항목까지만 반환한다.
- `MembershipReads.offlineEntitlement`는 QRY-03 현재 검증 구간을 재사용한다. 현재 구간에서 시작해 연결된 검증 구간만 연장하며 공백·미확정·철회된 구간은 승인을 연장하지 않는다. ES256 grant의 exp는 확인된 종료 시각을 UTC 초로 내린다. grant와 cursor는 서버 작업행 없이 발급한다.

## C. MED-005 본문과 파일 승인

- 일반 계정 인증과 별도로 issuer·audience·typ·ES256·kid·manifest scope, 사용자·목록·스냅샷과 유효 시각을 검사한다. 현재 글·목록 및 소속 버전을 재조회한다. 기존 Story DTO를 ContentPackage에 담아 JCS bodyHash를 계산하고, 정렬한 전체 렌더 파일의 assetSetHash와 함께 story grant에 결속한다.
- 읽기 모듈에서 본문 사진·표지·작성자 프로필·Publication 및 참조 표시를 대조한다. 사진 모듈은 현재 검증된 ready metadata를 제공한다. bundle은 명시 배포 catalog의 길이·SHA-256·MIME로 확인하고 URL과 만료는 null이다. CA-P03 근거를 보유하지 않은 Unsplash는 manifest에서 rightsUnverified, package에서 ASSET_OFFLINE_RIGHTS_UNVERIFIED다. 필수 자산 하나라도 미검증·누락·전달 실패면 전체 package를 거절한다.
- 파일 URL은 현재 승인 기한 이내, 최대 60초로 비공개 final 객체에 발급한다. 최대 10초의 묶음 Storage 호출 예산을 적용한다. 서명 중 DB 거래를 닫고, 외부 발급 후 별도 읽기 스냅샷으로 현재 목록·접근·자격과 파일 위치를 확인한다. 이미 전달된 URL은 남은 유효 시간 동안 사용할 수 있다. 단절된 기기는 마지막 유효 grant까지만 서비스를 이용할 수 있고, 서버에서 확인한 철회는 온라인 재조정 때 반영한다. [Supabase 비공개 다운로드](https://supabase.com/docs/guides/storage/serving/downloads)
- JCS는 이 계약의 안전 정수와 구조·nullable을 UTF-8로 해시하며 키의 UTF-16 순서·제어 문자 이스케이프·Unicode 원문을 보존한다. 오프라인 전용 JWT 유형·서명 알고리즘·목적을 고정한다. 배포는 `app.offline-grants`의 issuer·현재 P-256 JWK·회전 전 공개 JWK와 `app.offline-bundles`의 버전·검증 파일 자료를 제공한다. 합성 구성은 시험에만 주입한다. Tomcat 수신 헤더 상한은 32KiB로 두고 서버 계약의 개별 grant 상한 16,384자는 Controller에서 검사한다. [RFC 8785](https://www.rfc-editor.org/rfc/rfc8785), [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725), [RFC 7518](https://www.rfc-editor.org/rfc/rfc7518)

## D. 규칙과 시험 연결

| 규칙 | 구현·실행 위치 |
| --- | --- |
| BE-ARCH-001/002 | media 조합, library·reading·assets·membership의 공개 조회 계약, Storage 어댑터 재사용 및 아키텍처 검사 |
| BE-SEC-001, API-SEC-001, SB-FILE-001 | `OfflineDownloadController`·`OfflineGrants`·`AssetReads`와 본인·타인·변조·만료·키 회전·서명 중 철회 HTTP 사례 |
| BE-TX-001/002 | 읽기 반복가능 스냅샷과 Storage 호출 중 별도 PostgreSQL 연결로 확인한 열린 거래 및 커밋 후 재검증 |
| BE-QUERY-001, API-LIST-001, DB-INDEX-001 | `Lists.offlineItems`와 페이지 단위 본문·메모, 소량·101개 후보 JDBC/바이트·실행 계획, 페이지 밖 변경과 바이트 경계 |
| BE-DOC-001, API-COMPAT-001, DB-MIG-001, DB-DOC-001 | 한글 KDoc·기존 OpenAPI 실제 응답/반례·원본 DDL·Flyway 및 스키마 검사 |

## E. 실행과 검증 기록

`BE/build/reports/offline-download-stage7`에 실행별 명령·검증 입력·종료 코드를 저장한다. Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1과 승인한 소켓 `/Users/jaegeunsong/.docker/run/docker.sock`을 사용했다. 대상은 `docker.io/library/postgres:17.12-bookworm`, digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`다. 전용 DB `kostolany_integration_stage7`는 Docker의 `/var/lib/postgresql/data` 전용 볼륨을 사용하고 Spring·Auth/JWKS·Storage·PostgreSQL 포트는 루프백으로 열린다. `fixture_admin`으로 준비하고 `foundation_migration`으로 적용하며 `foundation_runtime`으로 요청을 시험한다.

`BE`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행하며 확인한 `DOCKER_HOST`, Corretto `JAVA_HOME`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 주입한다. 실행 시각은 UTC다.

| 기록 | UTC | 명령과 결과 |
| --- | --- | --- |
| `compile-01` | 07:13:24–07:14:14 | `formatApply compileKotlin` 종료 0. |
| `focus-01` | 07:16:47–07:17:24 | 포맷·문서·구조·단위·읽기 통합 집중 실행. 새 시험의 JUnit 단언과 latch import 누락으로 시험 컴파일 실패. 종료 1. |
| `focus-02` | 07:18:29–07:19:49 | import 수정 후 같은 집중 실행. 테스트 앱의 제한된 설정 스캔에 media를 등록하고 국지 함수의 한글 KDoc을 추가했다. 종료 1. |
| `focus-03` | 07:20:22–07:23:25 | 같은 집중 실행. 실제 manifest 성공 경로에서 공통 시각 직렬화 실패가 발생했다. 신규 HTTP 사례 7건과 성공 표본 부재로 인한 계약 검사 1건이 실패했다. 종료 1. |
| `diagnostic-01` | 07:23:50–07:24:25 | `integrationTest --tests '*ReadingApiIntegrationTest.offlineDownloadRequiresOwnerAndMembership'` 종료 1. 예외 유형과 코드 위치만 기록해 manifest의 발급 시각 정밀도를 원인으로 확인했다. 진단 변경을 제거하고 공통 UTC 밀리초 포맷에 맞췄다. 단일 시험 필터에서는 기존 전체 계약 표본이 없어 계약 검사도 실패했다. |
| `focus-04` | 07:26:18–07:29:24 | 포맷·한글 문서·아키텍처·정규 해시 단위·읽기 통합 검사 종료 0. 읽기 통합 139개 통과. |
| `format-01` | 07:30:41–07:31:02 | `formatApply` 종료 0. 실제 목록 제거·복구와 파일 수명 및 package 실행 계획 시험을 포함했다. |
| `full-01` | 07:31:02–07:40:01 | 전체 검사와 JAR 빌드를 요청했다. 읽기 통합 139개와 계약 표본 1,465개·반례 77개는 통과했다. PostgreSQL 통합 743개 중 기존 AST-004 단건 계획 시험 1개가 실패했다. 실행 SQL의 기존 단건 조회가 일괄 조회로 바뀌어 측정 대상이 누락됐다. 종료 1, `check`는 통합 실패로 미실행. SQL의 행 투영을 공유하면서 기존 단건 기본 키 조건과 오프라인 일괄 조회를 분리한 뒤 다시 실행했다. |
| `format-02` | 07:40:12–07:40:37 | AST-004 단건 조건 복원 뒤 `formatApply` 종료 0. |
| `full-02` | 07:40:37–07:41:14 | 추가 계약 검토에서 자격 종료 직전의 마지막 부분 초에는 초 단위 grant를 발급해도 즉시 만료된다는 점을 확인했다. 이 시간 경계와 오류 응답을 추가하기 위해 컴파일·DB 시작 전에 전체 실행을 중단했다. 종료 143. 이 경우 MED-004는 `MEMBERSHIP_REQUIRED`를 반환한다. |
| `format-03` | 07:41:36–07:41:57 | 마지막 시간 경계 시험 추가 뒤 `formatApply` 종료 0. |
| `full-03` | 07:41:57–07:51:59 | 요청한 9개 작업을 모두 `--rerun`으로 실행했다. 종료 0. 실행 전후 검증 입력이 일치했다. |

집중 명령은 `--continue formatApply koreanDocCheck architectureTest test --tests '*OfflineJsonTest' integrationTest --tests '*ReadingApiIntegrationTest'`다. 전체 명령은 `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`이다. 실행별 `execution.json`과 Gradle 및 JUnit 기록에는 실제 작업 결과를 보관한다.

최종 **833개 통과**이며 단위·일반 80개, PostgreSQL 통합 743개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 모두 0이다. 읽기 HTTP 통합 139개에는 이번 다운로드 기능 7개가 포함된다. 기존 100개 경로와 두 신규 경로를 회귀해 중복 없이 **102/115개 등록**을 확인했다. 실제 읽기 HTTP 표본 1,466개를 기존 OpenAPI에 대조했고 위반 반례 77개를 거절했다. 의존 작업 3개는 `UP-TO-DATE`, Kotlin 플러그인 구성 확인은 Gradle `SKIPPED`, Java 컴파일은 `NO-SOURCE`였다.

| 대표 실제 요청 | JDBC 조회 | 응답 바이트 | 외부 호출 |
| --- | ---: | ---: | ---: |
| 전체 101개 후보, manifest 요청 limit 1 | 14 | 페이지 한도 내 | 0 |
| 같은 후보, manifest 요청 limit 100 | 38 | 32,055 | 0 |
| 비공개 로컬 사진 2개·bundle 1개 package | 28 | 4,794 | Storage 서명 2 |

같은 101개 목록의 대용량 메모에서는 2MiB 안에서 페이지를 줄이고 다음 위치부터 재개했다. 목록 소속 조회의 실제 계획은 `db_lib_02_6` bitmap 경로 뒤 정렬로 101행·shared hit 9였다. 단건 본문은 `db_cnt_03_2`·`db_cnt_04_2` 인덱스의 nested loop로 1행·shared hit 4였다. AST-004 단건은 인덱스로 1행을 읽었고 기존 문맥별 호출은 4~10회였다. `full-03/query-plans.json`과 `full-03/asset-access-query-plans.json`에 실행 계획을 보관한다. 수치는 합성 자료에서 측정한 요청 비용이다.

실제 HTTP 검증은 JCS bodyHash와 파일 집합 해시를 별도 ECMAScript 구현으로 대조했다. 두 로컬 사진 중 뒤쪽 객체가 없으면 먼저 서명된 주소도 응답에 포함되지 않았다. 실제 목록 제거·Undo는 새 incarnation을 발급했고 옛 manifest의 자료를 거절했다. 별도 PostgreSQL 연결로 Storage 서명 대기 중 열린 읽기 거래가 없음을 관측하고 같은 구간에 구성 변경과 자격 철회를 각각 커밋했다. 늦은 응답은 `COLLECTION_CHANGED` 또는 `MEMBERSHIP_REQUIRED`였다.

검증 입력 303개와 각 SHA-256을 `verified-inputs.sha256`에 기록했다. 목록 SHA-256은 `2adf3d67f6d87e82f422bb3605554d229815c7aa5fc388fad0ed4992b3756bb7`이다. `bootJar` SHA-256은 `d1fce6b2083395eb56246179079d9c73bb6bfe57101f882d6b73179cb20a11ed`이며 제품 클래스 853개가 컴파일 결과와 바이트 단위로 일치했다. DDL 원본 네 개·JAR 속 Flyway V1~V4·OpenAPI의 해시가 직전 결과와 일치했다. 개별 해시와 실행별 전용 자원은 `final-audit.json`에 기록했다.

전용 PostgreSQL은 `17.12 (Debian 17.12-1.pgdg12+1)`·UTF8이었다. 최종 실행에서 만든 전용 DB 18개가 모두 종료됐고 루프백 임시 포트 112개에 리스너가 남지 않았다. 기록 전체의 고유 포트 353개, Docker 전용 컨테이너·볼륨과 음원 변환 임시 파일을 검사했다. 기존 `BE/build/supabase-stage7` inode `73614874`를 확인했다. 실제 Supabase 시험은 후속 범위다.

## F. 실제 연결과 기기 후속

- 이어지는 백엔드 묶음의 알림함·이동·읽음 격리 검증은 별도 기록에 연결한다. [NOT-001~003 인계](BACKEND_NOTIFICATION_INBOX_RESULT.md#notification-inbox-20261214)
- FE는 같은 스냅샷의 전 페이지를 받는다. Retry에서 snapshot/incarnation/content/hash가 같은 성공분만 다시 사용한다. 목록·자격 변경이나 CURSOR_STALE에서는 새 manifest를 확인한다. 부적격·미확인·누락 항목이 있으면 전체 완료를 표시하지 않는다.
- 계정과 작업 세대를 결속해 취소·제거·계정 전환 이후 늦은 결과를 폐기한다. 파일 길이·MIME·해시를 검증하고 atomic 저장과 로컬 transaction이 완료된 뒤에만 사본을 확정한다. grant나 URL의 만료에는 현재 서버 권한을 다시 확인한다. 재시도·계정 전환·오프라인 재시작·실기기 저장은 MM-E03 후속 범위다.
- 실제 비공개 Storage 및 운영 키·번들 검증은 합성 대역 결과와 별개다. 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10의 상태를 유지한다.

<a id="offline-download-precommit-20261214"></a>

## G. 커밋 전 재검토

2026-12-14 재검토의 시작 HEAD는 `3d69fa658e6248d29af16e0781e5df045f74690f`였다. 스테이징은 비어 있었고 이전 작업에 속한 29개 경로의 상태를 확인했다. 시험과 제품 파일은 각 편집 직전에 다시 확인했다. E절의 833개 검사와 실패·재실행 기록은 첫 구현의 근거로 보존했다.

| 재현된 결함과 판정 | 수정 및 확인 |
| --- | --- |
| 공개 좌표와 비공개 값이 서로 다른 P-256 JWK를 읽고 발급 설정을 승인했다. 이 구성에서 받은 grant는 설정된 공개키로 검증할 수 없다. | `OfflineGrants`가 시작 시 한 번, 실제 ES256 서명 경로로 고정 문구를 서명하고 같은 JWK의 공개키로 검증한다. 불일치 시 원문 없는 설정 오류로 시작을 거절한다. 정상 발급과 이전 공개키 회전 경로도 확인한다. BE-KT-001, BE-SEC-001, API-SEC-001을 적용했다. |
| MED-004 조회 중 자격 종료 경계에 도달했을 때 이미 만료된 grant를 담아 200을 돌려줬다. | 읽기 거래가 끝난 뒤 초 단위 만료를 다시 확인한다. 실제 JDBC 읽기 완료 지점의 latch로 시각을 옮겨 `403 MEMBERSHIP_REQUIRED`를 확인한다. 같은 DB 스냅샷과 기존 발급 시각을 유지하면서 추가 DB 조회 없이 만료 응답을 막는다. BE-TX-001, BE-QUERY-001을 적용했다. |
| 로컬 사진의 최종 키가 검증 해시와 다른데도 MED-004에서 `eligible`로 응답했다. | `AssetReads`가 일괄 자산 원본을 만들 때부터 동일하게 적용되는 final 버킷과 경로, 해시·MIME 확장자 결속을 검사한다. 해시가 다른 키와 staging 버킷을 두 HTTP 경로에서 재현해 `503 ASSET_METADATA_UNAVAILABLE` 및 Storage 호출 0회를 확인한다. BE-ARCH-002, BE-SEC-001, SB-FILE-001을 적용했다. |

JWT 만료와 ES256 공개·비공개 키의 역할은 표준과 대조했다. 합성 키와 로컬 대역을 사용했으며 운영 키 배포와 실제 Storage 연결은 F절에 인계한다. [RFC 7519 §4.1.4](https://www.rfc-editor.org/rfc/rfc7519#section-4.1.4), [RFC 7518 §3.4](https://www.rfc-editor.org/rfc/rfc7518#section-3.4)

호출 제한은 실제 HTTP에서 두 경로의 각 계정 120회 허용과 초과 요청의 `429 RATE_LIMITED`, `Retry-After` 60초·1초, 다른 계정 허용과 다음 분 복구를 대조한다. 이 검증은 한 서버 인스턴스의 기존 기술 예산에 해당한다. [결제·미디어 공통 계약](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md#types)

`precommit-repro-01`은 UTC 08:11:54–08:16:19에 `--continue test --tests '*OfflineGrantsTest' integrationTest --tests '*ReadingApiIntegrationTest'`로 실행했다. 종료 코드는 1이었다. 단위 1개에서 설정 승인 결함, 읽기 통합 141개 중 두 사례에서 각각 기존 200 응답을 재현했다. 전후 검증 입력은 같았다. 실행 명령, XML 및 입력 해시는 E절과 같은 경로에 보관한다.

`precommit-format-01`은 UTC 08:17:31–08:17:58에 `formatApply`로 실행했다. 종료 코드는 0이며 포맷으로 바뀐 입력은 없다. `precommit-full-01`은 UTC 08:18:11–08:27:28에 E절의 전체 명령을 실행했고 종료 코드는 0이었다. 요청한 9개 작업을 실제 실행했으며 부수 작업 3개는 `UP-TO-DATE`였다. Kotlin 플러그인 구성 확인의 Gradle `SKIPPED`와 Java 작업의 `NO-SOURCE`는 JUnit 결과와 구분한다. 실제 운영 설정과 `supabaseTest`는 이번 실행의 후속 범위다.

**837개 통과.** 단위·일반 81개, PostgreSQL 통합 746개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 모두 0이다. 읽기 HTTP 통합 142개에는 다운로드 사례 10개가 포함된다. 기존 100개 경로를 회귀하고 두 신규 경로를 포함해 102/115개 실제 등록을 확인했다. 읽기 HTTP 표본 1,724개가 기존 OpenAPI에 일치했고 위반 반례 77개를 거절했다. 대표 목록의 JDBC 14·38회 및 자료 전달의 JDBC 28회·Storage 서명 2회는 E절과 같았다. 두 파일이 포함된 대표 응답 4,794바이트와 목록 최대 페이지 32,055바이트를 다시 확인했다. 읽기 거래·파일 승인 검사와 함께 새 SQL과 인덱스가 추가되지 않았음을 확인했다. 실행 계획은 `precommit-full-01/query-plans.json`에 보존한다.

`precommit-verified-inputs.sha256`에는 검증 입력 304개의 SHA-256을 보존한다. 목록 해시는 `93d4ab15171c64ae154791500703c0f948d490e1f08afa27a68e03bde7415a19`다. `bootJar` 해시는 `85cd9a32b4c9941e472fb5ee5ed710287586d2af21bcb1e05843ec09fd5af34f`이며 제품 클래스 853개가 컴파일 결과와 바이트 단위로 일치했다. 원본 DDL·Flyway V1~V4·OpenAPI 개별 해시는 기존 검증본과 일치하며 `precommit-final-audit.json`에 기록했다.

재현 실행의 전용 DB 1개와 전체 실행의 전용 DB 18개가 모두 종료됐다. 두 실행에서 확인한 루프백 임시 포트와 이전 시험 포트를 정리 상태에 대조했다. 종료 확인 시 리스너·Docker 컨테이너·볼륨·음원 변환 임시 파일이 없었으며 기존 `BE/build/supabase-stage7` 자료 위치의 inode `73614874`는 착수와 같았다. 운영 키·Storage 및 FE·기기 검증과 조건부 9행·6사안은 F절에 인계한다.
