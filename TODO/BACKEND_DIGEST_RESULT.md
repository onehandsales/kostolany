# Digest 최근 발행분·선택 호 조회와 현재 접근 검증

<a id="digest-reads-20261214"></a>

## A. 착수와 계약 근거

서비스7 마흔세 번째 묶음의 착수 HEAD는 `9c89a67fa6f0df228958986c5649f7b32ab322b4` (`feat: add notification device registration APIs`)였다. 최근 커밋은 `9c89a67`, `8f2854f`, `a52d84f`, `ecebf3b`, `3d69fa6` 순이었다. `main`은 `origin/main`보다 45개 앞섰고 스테이징·미커밋·미추적 변경은 없었다. 상위 경로 및 적용 경로에 `AGENTS.md`가 있는지 확인하고 COMMON·BACKEND_AGENT·DB_AGENT·FRONT_AGENT에서 해당 규칙을 대조했다. 편집 전에 대상 파일 상태를 확인했다. 제품 API 110/115개와 전체 검사 872개는 직전 묶음의 실행 근거다. [기기 등록 재검토](BACKEND_NOTIFICATION_DEVICE_RESULT.md#notification-device-precommit-20261214)

- REQ-NOTI-004와 READ-001에 따라 최근 발행분·선택 호·현재 글 접근을 연결한다. 최근 10호는 목록 조회의 한도다. DB의 안정 정렬은 `published_at DESC,id ASC`이며 표시 날짜는 저장된 `issue_date`다. 최신 목록을 벗어난 호도 자기 소유 원본을 조회할 수 있다. [요구사항](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-004) · [NOT-008·009 계약](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-008)
- 보관 원본 네 PNG에서 June 12 본문, 최근 열 호의 날짜 시트, June 8 임시 선택, 적용 후 June 8 게시물 화면을 직접 확인했다. 발행 주기·보존 수명·날짜 시간대·오래된 호의 직접 접근은 해당 화면에서 확인되지 않았다. 현재 FE는 선택 ID, 두 요청의 세대, 화면 수명을 관리한다. navigation 시험은 Done·Cancel, 계정 전환 뒤 지연 응답, 필터 조회 실패 뒤 재시도와 기사 왕복을 다룬다. [원본 분석과 PNG](../medium/flows/Library/Filtering%20digest/ANALYSIS.md) · [Digest 저장소](../FE/src/features/digest/createDigestStore.ts) · [화면 이동 시험](../FE/src/app/navigation/DigestNavigation.test.tsx)
- NS-U01의 편성·일정 및 NS-U03의 원본 보존은 후속이다. 두 GET은 기존 발행 데이터만 조회한다. [발행과 조회의 경계](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#digest) · [조건부 계약](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)

## B. 구현과 규칙 대응

| 계약 | 적용과 확인 |
| --- | --- |
| BE-ARCH-001/002 · BE-SEC-001 · API-SEC-001 | `DigestController`에서 공통 GET 정책과 정규 UUID·query를 적용한다. `DigestQueries`는 기존 `NotificationRequests`를 통해 검증된 AppUser와 계정 읽기 예산을 확인한다. 타인 호와 없는 호는 같은 404를 반환한다. 캐시 금지와 요청 ID는 기존 경계를 사용한다. |
| BE-QUERY-001 · API-LIST-001 · DB-INDEX-001 | `DigestRepository`는 DB-NOT-05의 수신자·시각·ID 인덱스와 DB-NOT-06의 호·편성 위치 인덱스를 사용한다. 상세 페이지에는 현재 발행 원본과 차단 및 두 음소거 범위를 필터한 뒤 `limit+1`개의 ID와 위치만 가져온다. |
| BE-TX-001 · BE-TX-003 | 본인 호와 접근 필터를 같은 `REPEATABLE READ` 조회 스냅샷에서 평가한다. 각 후속 페이지는 새로운 스냅샷에서 접근을 확인한다. 호·버전·계정·마지막 위치·첫 발급 시각은 용도가 분리된 HMAC 커서로 보장한다. 기존 15분 유효 창은 후속 페이지에서 연장하지 않는다. |
| API-COMPAT-001 · BE-DOC-001 · DB-MIG-001 | 기존 OpenAPI의 필수/nullable 필드와 반례를 제품 HTTP 시험에 연결한다. Kotlin 선언에 한글 KDoc을 적용한다. 원본 DDL과 Flyway V1~V4를 사용한다. |

상세 페이지는 DB가 처리하는 단일 읽기 전용 projection을 사용한다. 이는 BE-ARCH-001의 교차 모듈 조회 예외다. 소유자는 notification이며 읽는 원본은 `digest_issue`, `digest_entry`, 콘텐츠의 `story`·`published_revision`, 커뮤니티의 `block`·`mute`다. 타 모듈 repository의 내부 API를 호출하지 않는다. `ReadingQueries.accessibleDestinations`의 같은 글·종류·선택 스키마에 속한 현재 revision과 읽는 계정의 작가 차단을 대조했다. Digest는 여기에 본인 Unlisted 범위와 작가·Publication 음소거를 적용한다. 따라서 필터 후 정확한 페이지를 얻으면서 제외 후보를 배치마다 애플리케이션으로 옮기는 추가 조회를 피한다. 콘텐츠의 권한 원본이나 관계 스키마가 바뀌면 상세 projection과 직접 글 조회의 HTTP 대조 시험도 함께 검토한다. 결과에 본문·제목·이미지를 복제하지 않는다.

조회 위치 이전의 항목은 접근이나 음소거 상태가 바뀌어도 다음 페이지에서 보충하지 않는다. 새로고침은 첫 위치에서 최신 필터로 다시 시작한다. `HiddenStory`는 Digest 필터에서 제외한다. 정상 빈 목록, 빈 호, 현재 모두 필터링된 호는 각각 계약의 응답으로 표현하고 저장 실패는 `READ_UNAVAILABLE`로 보고한다.

## C. 실행 환경과 검증

Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1을 사용한다. 확인한 소켓은 `unix:///Users/jaegeunsong/.docker/run/docker.sock`이며 `docker.io/library/postgres:17.12-bookworm`의 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. 시험 DB `kostolany_integration_stage7`와 Spring·Auth/JWKS는 루프백 동적 포트에 연결한다. DB 데이터는 컨테이너의 `/var/lib/postgresql/data`에 두고 시험이 만든 컨테이너와 볼륨만 종료한다. 기존 Supabase 경로는 보존한다.

`BE/build/reports/digest-stage7`에 각 실행의 명령·UTC 시각·종료 코드·JUnit·입력 해시를 보존한다. `BE`에서 Corretto의 `JAVA_HOME`, 위 `DOCKER_HOST`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 전달해 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행했다.

| 실행 | UTC 시각과 결과 |
| --- | --- |
| `format-01` | 14:43:44–14:44:05 `formatApply` 종료 0. 커서 파일의 포맷을 적용했다. |
| `focus-01` | 14:44:15–14:44:53 `--continue formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest'` 종료 1. 시험의 JSON 노드에 사용할 수 없는 `takeLast` 호출로 시험 컴파일에서 멈췄다. 포맷 검사를 실제 실행했으며 문서·아키텍처·HTTP 시험은 실행되지 않았다. |
| `focus-02` | 14:45:38–14:49:06 같은 집중 명령으로 배열 처리와 알림 공통 `CURSOR_INVALID` 오류명 수정본을 검사했다. 포맷·문서·아키텍처 검사를 통과했다. HTTP 182개 중 한 시험이 실패해 종료 1이었다. HTTP 409 응답의 계약 코드 `DIGEST_SELECTION_CHANGED`를 공통 오류 검사기가 SQL 원문으로 오인했다. 기존 응답 상태·코드·요청 ID 검증을 유지하고 SQL 검사 조건을 실제 `SELECT` 토큰과 뒤 공백으로 좁혔다. |

`focus-02`의 OpenAPI 대조 자체는 HTTP 2,328개 및 위반 반례 114개에서 통과했다. 두 집중 실행의 제품·시험 입력 해시는 각 실행 전후 일치했다.

`full-01`은 14:49:33–14:57:52 UTC에 `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`을 실행해 종료 0이었다. 요청한 아홉 작업을 실제 실행했다. 부수 작업 5개는 `UP-TO-DATE`였고 클래스 집계, Kotlin 구성 검사 `SKIPPED`, Java 컴파일 `NO-SOURCE`는 JUnit 결과와 구분한다.

**전체 검사 878개 통과.** PostgreSQL 통합 786개, 단위·일반 82개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 모두 0건이다. 기존 110개 경로 회귀와 두 Digest GET의 제품 등록을 확인해 **112/115개**로 기록한다. 실제 읽기 통합 182개에는 Digest 시험 6개가 포함되며 HTTP 표본 2,332개를 대조하고 위반 반례 114개를 거절했다.

- 같은 시각·날짜를 가진 여러 호, 불연속 날짜, 열한 번째 호가 생긴 뒤 이전 호 직접 조회, 본인/타인·부재·처음 발행 없음·빈 호·입력 경계를 확인했다.
- 필터한 뒤 편성 위치 순서, 본인/타인 Unlisted, 직접 글 조회와 Digest 표시의 차이, Block·Mute 변경과 Show less 적용 경계를 확인했다. 이전 위치에서 음소거가 풀려도 후속 페이지로 보충하지 않고 새로고침으로 다시 읽었다.
- 실제 JDBC 호출을 두 쿼리 사이에서 일시 정지하고 별도 DB 연결에서 접근 범위를 변경했다. 진행 중 요청과 다음 요청의 서로 다른 스냅샷을 확인했다. 커서 서명·계정·호·버전 오류, 만료 직전·동일 시각·처리 중 만료도 확인했다. DB 권한을 시험에서 잠시 철회해 조회 장애와 빈 성공을 구분하고 권한을 복구했다.

| 대표 HTTP | JDBC 조회 | JDBC 갱신 | 응답 바이트 |
| --- | ---: | ---: | ---: |
| 최근 발행분 1호 | 2 | 0 | 167 |
| 기본 상세 20건 | 3 | 0 | 1174 |
| 최대 상세 100건 | 3 | 0 | 4295 |

상세 시험은 편성 106건에서 타인 Unlisted 5건을 제외하고 101건을 계획에서 확인했다. 최대 응답에 100건이 포함됐고 다음 페이지에 마지막 1건을 반환했다. 최근 목록의 인덱스는 `db_not_05_ix_1`, 상세 계획에 관측된 인덱스는 `db_cnt_04_2, db_com_02_ix_1, db_com_02_ix_3, db_com_03_ix_1, db_not_05_2, db_not_06_3`다. PostgreSQL이 대표 자료에서 선택한 필터·정렬·버퍼의 실제 계획은 `full-01/query-plans.json`에 남겼다.

검증 입력 327개가 전체 검사 전후 일치했다. `verified-inputs.sha256`의 SHA-256은 `69f8320ba818b52c8b2c744ee21223b5c63b967591debc76b688897e0f8e3475`이다. 재생성한 `bootJar`의 SHA-256은 `b870e0aa7f93a526b5086759ab45ee2521c08647550a99a64c406178739a01e7`이며 제품 클래스 939개가 컴파일 결과와 바이트 단위로 일치했다. 통합 OpenAPI·원본 DDL·패키지의 Flyway V1~V4 해시는 선행 묶음과 일치했고 각 해시는 `final-audit.json`에 기록했다.

전용 DB에서 PostgreSQL 17.12·UTF8·`fixture_admin`을 확인했다. `foundation_migration`은 마이그레이션 전용이며 `foundation_runtime`은 제품 시험 연결 역할이다. 집중 검사와 전체 검사에서 만든 전용 DB 19개를 모두 정리했다. 확인한 임시 포트 198개에 리스너가 남지 않았고 해당 컨테이너와 볼륨은 종료됐다. `BE/build/supabase-stage7`의 inode `73614874`를 확인했다.

## D. FE와 운영 인계

FE adapter는 최신 열 호에서 선택 ID가 유효하면 유지하고, 없으면 최신 호를 선택한다. 표시 날짜가 같아도 호 ID를 키로 사용한다. Done은 임시 선택을 적용하고 다른 호의 스크롤 위치를 초기화한다. Cancel과 화면 이탈은 미적용 선택을 폐기한다. 같은 호에서 기사로 이동했다 돌아오는 위치는 기존 화면이 관리한다.

상세는 같은 계정·호·버전에서 모든 페이지와 중복 없는 ID를 확인한 뒤 기존 `DigestSource`에 전달한다. 중간 페이지 실패는 내용 오류로 보존한다. 커서 만료·버전 변경 뒤 새로고침하고 화면·선택·계정 요청 세대가 바뀐 뒤에는 A→B→A의 첫 A 응답까지 폐기한다. 전체 수신 뒤 카드와 본문은 기존 접근 경로에서 현재 권한을 다시 확인한다. 이미 표시한 카드의 접근 철회·Mute 변경을 관측하면 해당 카드를 제거한다. Digest GET으로 읽음이나 Reads를 생성하지 않는다. [기존 화면과 선택 흐름](../FE/src/features/digest/DigestPanel.tsx)

운영 편성·발행 일정, 실제 푸시·이메일, FE·Supabase·기기 연결과 통계는 후속이다. 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10 미착수 상태를 유지한다. 커밋과 배포는 별도 범위다.

<a id="digest-reads-precommit-20261215"></a>

## E. 커밋 전 백엔드 재검토

2026-12-15 KST 재검토 착수 HEAD는 `9c89a67fa6f0df228958986c5649f7b32ab322b4`였다. 스테이징은 비어 있었고 작업 트리의 10개 파일은 마흔세 번째 묶음에 해당했다. 직전 검증 입력 327개의 해시를 수정 전에 다시 대조했다. 대상 파일의 상태를 재확인하고 재현 시험을 먼저 적용했다.

| 계약과 재현 | 수정과 검증 |
| --- | --- |
| **BE-KT-002 · API-COMPAT-001 · DB-SCHEMA-001.** DB에 저장된 다섯 자리 연도 표시 날짜가 두 GET에서 200으로 노출됐고 무한 발행 시각은 응답 직렬화에서 500을 냈다. | 조회 중 저장 날짜와 UTC 발행 시각이 공개 날짜 형식으로 표현되는지 확인한다. 거절한 값은 원문을 응답에 넣지 않고 공통 `503 READ_UNAVAILABLE`로 변환한다. 타인에게는 같은 404를 반환하고 타인 목록에는 그 행을 읽지 않는다. |
| **BE-SEC-001 · BE-QUERY-001 · BE-TX-001.** 접근 가능한 글의 현재 본문 종류가 글 원본과 다르면 기존 본문 GET은 오류를 반환했지만 Digest는 해당 항목을 빠뜨린 200 빈 페이지를 반환했다. | 현재 공개 범위·Block·Mute를 적용한 후보의 revision 무결성도 같은 SQL에서 확인한다. 접근 가능한 원본 이상은 상세 `503 READ_UNAVAILABLE`로 보고한다. 접근 범위 밖인 글의 이상은 페이지나 오류로 드러내지 않는다. 한 페이지에 사용하는 쿼리 수와 원본 편성 순서는 유지한다. |
| **API-COMPAT-001.** 계약 검사기의 기본 날짜 검증이 `2026-02-30`과 `1900-02-29`를 받아들였다. | 날짜에는 달력 유효성을 검사하는 Ajv 형식을 사용한다. 실제 HTTP 목록·상세에서 변형한 날짜 반례와 윤년 정상값을 대조했다. |
| **API-SEC-001.** 두 Digest 경로가 알림 계정의 공통 조회 예산을 사용하는지 확인한다. | 기존 알림함 거래 재시도 시험에 두 Digest GET을 포함했다. 공통 한도, 별도 계정, 다음 분의 복구를 실제 HTTP로 대조한다. |

`precommit-repro-01`은 15:45:32–15:48:43 UTC에 `integrationTest --tests '*ReadingApiIntegrationTest'`로 실행해 종료 1이었다. 새 두 반례와 잘못된 날짜를 감지한 OpenAPI 종료 검사가 실패했다. 저장 날짜·발행 시각에 대한 상태는 기대한 네 503 대신 200·200·500·500이었고, 손상된 본문을 담은 상세 페이지는 200이었다. 185개라는 Gradle 집계에는 클래스 종료 검사 실패가 포함됐다. 제품·시험 입력 해시는 실행 전후 일치했고 수정 전 실패 JUnit과 로그를 해당 실행 디렉터리에 보존했다.

`precommit-full-01`은 15:49:38–15:57:47 UTC에 C절과 같은 전체 명령으로 실행해 종료 0이었다. 요청한 아홉 작업을 실제 실행했다. 캐시를 재사용한 부수 작업은 4개였으며 Kotlin 구성 확인의 Gradle `SKIPPED`와 Java `NO-SOURCE`는 JUnit 건너뜀과 구분한다.

**재검토 전체 검사 880개 통과.** PostgreSQL 통합 788개, 단위·일반 82개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 0건이다. 읽기 HTTP 통합 184개에는 Digest 시험 8개가 포함됐다. 제품 API는 112/115개다. 실제 HTTP 응답 2,353개를 OpenAPI와 대조하고 위반 반례 116개를 거절했다.

최근 호와 기본·최대 상세의 JDBC 조회 수는 각각 2·3·3회다. 업무 갱신은 각각 0회였으며 응답은 167·1174·4295바이트였다. 최근 호 목록의 실제 계획은 `db_not_05_ix_1`를 활용했다. 상세 계획에서 관측한 인덱스는 `db_cnt_04_2, db_com_02_ix_1, db_com_02_ix_3, db_com_03_ix_1, db_not_05_2, db_not_06_3`다. `precommit-full-01/query-plans.json`에 계획을 남겼다.

검증 입력 327개의 목록 SHA-256은 `6b2080a6577cf797a52e3f94e5eab8c42381b7de45cbd6941cf6444cdce58e36`이다. `bootJar` SHA-256은 `eb8f74fae00dbb6a85a0e4ec0f6052a12b84c67b6e2592e00cf0215787d6f911`이며 제품 클래스 939개가 컴파일 결과와 바이트 단위로 일치했다. 원본 DDL·Flyway V1~V4·OpenAPI가 직전 검증본과 일치했다. 해시는 `precommit-final-audit.json`과 `precommit-verified-inputs.sha256`에 기록했다.

Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1과 C절의 동일한 Unix 소켓·고정 이미지를 사용했다. 재현과 전체 검사에서 생성한 전용 DB 19개를 모두 종료했다. 확인한 임시 포트 199개의 리스너와 해당 컨테이너·볼륨은 남지 않았다. 기존 Supabase 경로의 inode `73614874`를 보존했다.

후속 작성자 통계 조회의 구현과 검증은 별도 기록에서 이어진다. [STA-001·002 구현과 격리 검증](BACKEND_STORY_STATS_READ_RESULT.md#story-stats-read-20261215)
