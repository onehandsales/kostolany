# 알림 수신 선호 조회와 필드별 저장 검증

<a id="notification-preferences-20261214"></a>

## A. 착수와 재현 근거

서비스7 마흔한 번째 묶음의 착수 HEAD는 `a52d84f67798df61bb2ebc07c4a2efc7f394a273` (`feat: add notification inbox and read APIs`)다. 최근 세 커밋은 `a52d84f`, `ecebf3b`, `3d69fa6` 순이었다. **main은 origin/main보다 43개 앞서 있었고 스테이징·미커밋·미추적 변경은 0건이었다.** 적용 범위와 상위 디렉터리에서 `AGENTS.md`를 확인했고, COMMON·BACKEND_AGENT·DB_AGENT와 FRONT_AGENT의 상태·비동기·테스트 규칙을 대조했다. 편집 전 대상 상태를 확인했다. 105/115개와 전체 검사 848개는 이전 묶음의 결과다. [서비스 범위](../AGENT/PROJECT_SCOPE.md) · [직전 검증과 재현 기록](BACKEND_NOTIFICATION_INBOX_RESULT.md#notification-inbox-precommit-20261214)

- **REQ-NOTI-002·003.** 설정과 Digest의 진입이 같은 계정 선호 저장소를 사용한다. 기존 FE는 토글을 즉시 제출하고 시트에서 선택을 마친 Done에만 저장한다. Cancel은 시트 초안을 폐기하며 제출 뒤 화면을 닫아도 이미 시작한 명령은 남는다. 계정·저장 수명이 끝날 때 늦은 응답을 폐기한다. OS 권한은 별도 조회한다. 현재 FE의 모의 source는 전체 `version`을 사용하며 실제 API 연결에는 필드별 버전 병합이 필요하다. [요구](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-002) · [설정 화면과 Digest 시트](../FE/src/features/notifications/NotificationSettingsScreen.tsx) · [저장소](../FE/src/features/notifications/createNotificationStore.ts) · [타입](../FE/src/features/notifications/types.ts) · [상태 시험](../FE/src/features/notifications/notifications.test.ts) · [이동 시험](../FE/src/app/navigation/NotificationNavigation.test.tsx)
- **보관 원본.** Changing notification settings의 PNG 세 장에서 Push/Email 진입, 여러 Tailored for you 표시, Top story와 Editors만 끈 상태를 확인했다. Digest settings 두 장에서 라이브러리 Digest 진입과 Frequency Daily, Push/Email On 표시를 확인했다. 복수 열거값의 선택지, 기기 권한 변경, 이메일 세부 항목, 서버 저장과 재전송은 확정 계약 및 FE 동작을 근거로 삼았다. [Changing notification settings](<../medium/flows/Profile/Settings/Changing notification settings/ANALYSIS.md>) · [Digest settings](<../medium/flows/Library/Filtering digest/Digest settings/ANALYSIS.md>)
- **원본 계약.** NOT-004·005 요청과 응답은 통합 OpenAPI, 권한·정규화·버전·실패 처리는 알림 영역 및 ACCOUNT 공통 계약과 대조했다. DB-NOT-01의 복합 PK와 키별 값 제약, DB-SYS-01의 명령 유일 키를 그대로 쓴다. [API 상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-004) · [영역 계약](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md) · [DB 상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md#db-not-01) · [통합 추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)

## B. 제품 동작과 적용 규칙

| 경로 | 구현과 판단 |
| --- | --- |
| **NOT-004** `GET /v1/me/notification-preferences` | 초기화된 AppUser와 본인 저장 행을 단일 `REPEATABLE READ` 거래에서 읽는다. 모든 17개 키를 `preferences`, `fieldVersions`에 포함한다. 누락 필드만 종류별 `true`, `tailored`, `daily` 및 버전 0을 사용한다. GET의 선호·receipt 쓰기는 0이다. DB 장애는 `503 READ_UNAVAILABLE/later`로 반환한다. |
| **NOT-005** `PUT /v1/me/notification-preferences/{field}` | 초기화된 본인, UUID v4, 안전 정수, 정확한 필드 및 값 종류를 검사한다. AppUser `FOR NO KEY UPDATE`로 무행 경쟁부터 직렬화한다. 같은 계정의 receipt 지문을 비교한 뒤 대상 필드를 잠근다. 새 명령의 버전이 다르면 `409 VERSION_CONFLICT/reload`다. 일치하면 해당 필드만 한 단계 올린다. 가상값과 같은 값도 새 명령으로 승인되면 버전 1을 확정한다. DB 처리 시각과 선호 변경, 최소 receipt를 같은 거래에서 저장한다. |
| **동일 명령 복구** | 정규 명령 종류·계정·필드·기대 버전·값을 SHA-256으로 결속한다. DB-SYS-01 유일 키는 계정·명령 종류·operationId다. 결과 종류는 `preference`, 대상과 결과 ID는 AppUser ID다. 같은 지문은 원래 `appliedVersion`과 최신 `current`를 반환한다. 같은 ID에서 지문이 다르면 `409 OPERATION_CONFLICT`로 거절한다. 복구 시 필드 버전·시각·receipt는 유지한다. 기존 버전 상한도 보존한다. |
| **독립 범위** | `emailEnabled`는 계정의 master 값으로만 저장한다. 개별 이메일 플래그 및 작가 Follow의 `writer_email_enabled`를 그대로 둔다. Digest 빈도와 이메일 빈도의 값·버전을 각각 저장한다. 알림함 버전, 기기 등록, OS 권한, Digest 발행 및 두 채널 발송에는 효과가 없다. |

| 규칙 | 변경 위치와 실행 근거 |
| --- | --- |
| BE-ARCH-001/002 · BE-SEC-001 · API-SEC-001 | 알림 컨트롤러는 application을 호출하고 계정 공개 경계로 검증된 JWT의 AppUser를 찾는다. 두 경로에 기존 `AppEndpointPolicy`, 본문·쿼리·타입 검증, 요청 ID, `private, no-store`를 적용한다. 읽기 120회/분·쓰기 60회/분의 같은 프로세스 내 계정별 예산을 NOT-001~005가 공유한다. 계정 격리, 잘못된 입력, 같은 계정의 다음 구간 복구와 다른 계정의 성공을 실제 HTTP로 검증한다. |
| BE-TX-001~004 · API-WRITE-001 | `NotificationRequests`가 읽기 시점과 제한된 전체 거래 재시도를 소유한다. `NotificationPreferences`의 AppUser 및 필드 잠금과 `NotificationRepository`의 최소 receipt로 원자성을 보장한다. 독립 연결의 잠금 관측·지연 제약 실패·소켓 단절·동일 명령 재확인으로 검증한다. |
| BE-QUERY-001 · DB-INDEX-001 | `NotificationPreferenceRepository`가 기존 `(user_id,preference_key)`를 사용해 본인 필드 최대 17개를 한 번에 읽는다. 한 필드 저장과 복구도 같은 키와 receipt PK를 사용한다. 실제 JDBC 횟수, 응답 바이트, `EXPLAIN (ANALYZE, BUFFERS)` 근거는 C절에 기록한다. |
| BE-DOC-001 · API-COMPAT-001 · DB-MIG-001 · DB-DOC-001 | 한글 KDoc, 실제 성공과 오류의 기존 OpenAPI 대조 및 반례, 기존 DDL·마이그레이션·스키마 주석 검사를 적용한다. 키-값 조합은 상세 계약과 DB 제약에 맞춰 HTTP에서도 별도로 검증한다. |

## C. 격리 환경과 실행 근거

Corretto 21.0.5·Gradle Wrapper 8.14.3·Docker 28.5.1을 사용했다. `DOCKER_HOST`는 `unix:///Users/jaegeunsong/.docker/run/docker.sock`이다. 이미지 `docker.io/library/postgres:17.12-bookworm` digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`다. `kostolany_integration_stage7`의 데이터 위치는 컨테이너 내부 `/var/lib/postgresql/data`다. `fixture_admin`은 시험 자료와 초기 역할, `foundation_migration`은 V1~V4 적용, `foundation_runtime`은 제품 요청을 담당한다. DB·Spring·통제 Auth/JWKS는 루프백 임시 포트다.

`BE/build/reports/notification-preferences-stage7`에 실행별 UTC·명령·종료 코드·JUnit·검증 입력 해시를 보존한다. `BE`에서 `JAVA_HOME`, `DOCKER_HOST`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 전달하고 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행했다.

| 실행 | UTC 시각과 결과 |
| --- | --- |
| `format-01` | 12:26:51–12:27:44 `formatApply compileTestKotlin` 종료 0. 포맷을 적용했고 시험 코드의 deprecated Jackson iterator 경고를 후속 편집에서 제거했다. |
| `focus-01` | 12:28:29–12:32:06 `--continue formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest'` 종료 1. 포맷·아키텍처와 읽기 통합 160개가 통과했다. `PreferenceField`의 companion object 한글 KDoc 누락 1건을 확인해 보완했다. 전체 게이트에서 다시 통과했다. 실행 입력은 전후 일치했다. |
| `full-01` | 12:32:27–12:41:10 종료 0. `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`을 실행했다. 검증 입력은 전후 일치했다. |

집중 실행에서 실제 HTTP 표본 2,129개를 기존 OpenAPI와 대조했고 위반 반례 98개를 거절했다. 이 중 추가한 11개 반례는 필수 필드 누락, 타입·열거값·버전 경계, OS 정보 주입을 포함한다. 키-값 결속, 다른 계정의 같은 ID 격리, 공유 호출 예산은 HTTP 동작으로도 확인했다. 초기 경합은 `pg_blocking_pids`로 관측했다. 지연 constraint trigger로 커밋을 실패시킨 뒤 필드와 receipt가 모두 남지 않았고, 소켓 단절 뒤 같은 명령으로 커밋 결과를 복구했다.

| 대표 HTTP | 제품 JDBC 조회 | 제품 JDBC 갱신 | 응답 바이트 |
| --- | ---: | ---: | ---: |
| 기본값 17개 | 2 | 0 | 660 |
| 저장된 값 17개 | 2 | 0 | 660 |
| 최초 필드 반영 | 5 | 2 | 192 |
| 저장 필드 갱신 | 5 | 2 | 191 |
| 이전 명령 복구 | 4 | 0 | 190 |

집중 실행의 `EXPLAIN (ANALYZE, BUFFERS)`에서 계정 조회는 `db_not_01_2`의 bitmap scan으로 선호 17행을, 단일 필드 잠금은 같은 인덱스로 1행을, receipt 조회는 `db_sys_01_3`으로 1행을 읽었다. GET의 JDBC 2회는 본인 해석과 저장 선호 일괄 조회다. 각 필드 값이나 관계를 개별 조회하는 호출은 없다. 전용 DB의 합성 자료에서 측정한 값이다. 동일 명령 재확인은 저장이나 시각 조회를 실행하지 않는다.

집중 실행의 전용 DB에서 PostgreSQL 17.12, UTF8, 컨테이너 데이터 볼륨, `127.0.0.1:55000`과 세 역할을 확인했다. `foundation_runtime`에는 app 스키마 CREATE 권한이 없었다. 관련 판정은 `focus-01/database.txt`와 `focus-01/container-mounts.txt`에 남긴다.

**첫 전체 검사 856개 통과.** 단위·일반 82개, PostgreSQL 통합 764개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 각각 0건이다. 읽기 HTTP 통합 160개에 수신 선호 시험 8개와 기존 알림함 시험 10개를 포함한다. 기존 105개 경로의 회귀와 신규 두 경로의 Spring 등록을 확인해 **107/115개**로 기록한다. 첫 전체 실행의 OpenAPI 대조는 실제 표본 2,129개와 거절한 위반 반례 98개다. 17개 키의 코드·OpenAPI·DB 제약 대조는 `contract-alignment.json`, 최종 실행 계획 세 건은 `full-01/query-plans.json`에 남겼다. 전체 실행에서 요청한 9개 작업은 실제 실행했고 부수 작업 4개는 `UP-TO-DATE`였다. Kotlin 플러그인 구성 확인의 Gradle `SKIPPED`와 Java의 `NO-SOURCE`는 JUnit 건너뜀과 별개다.

`verified-inputs.sha256`에 입력 315개를 기록했다. 목록 SHA-256은 `0342758c1c60cad7abd31527188b1d732aa880cc57dd1b3698ea4987634202c6`이다. `bootJar` SHA-256은 `8a3cbdeeaf57f4fcf2d0698eead15378e7f650fbb59aaba288a0def06caa20f9`이며 제품 클래스 894개가 컴파일 결과와 바이트 단위로 일치했다. DDL 원본·패키징한 Flyway V1~V4·OpenAPI의 해시는 직전 검증본과 일치한다. 개별 해시와 전체 감사 결과는 `final-audit.json`에 남겼다.

집중 실행의 전용 DB 1개와 전체 실행의 전용 DB 18개를 모두 종료했다. 관측한 고유 임시 포트 199개의 리스너, 해당 Docker 컨테이너·볼륨 및 음원 시험 임시 파일은 각각 0개였다. 기존 `BE/build/supabase-stage7`의 inode `73614874`를 보존했다. `supabaseTest`와 실제 공급자·기기 연결은 후속 범위다.

## D. FE와 서비스7 후속

기기 등록·토큰 소유 확인·해제와 복구는 마흔두 번째 묶음에 기록한다. [NOT-006·007·010 인계](BACKEND_NOTIFICATION_DEVICE_RESULT.md#notification-device-20261214) · [커밋 전 재검토](BACKEND_NOTIFICATION_DEVICE_RESULT.md#notification-device-precommit-20261214)

FE adapter는 읽기 결과를 `fieldVersions[key]`에 따라 각 필드별로 병합한다. 서로 다른 필드의 응답 순서가 뒤바뀌어도 각 확정값을 유지한다. 같은 필드에는 하나의 진행 명령과 최신 사용자 의도를 구분한다. `current.version > appliedVersion`이면 현재 값을 받아들이고 대기 선택의 의도를 다시 확인한다. `VERSION_CONFLICT`는 최신값 조회와 의도 재확인으로 연결한다. 응답 유실 시 계정·필드·값·기대 버전·operationId를 그대로 보내 복구한다. Done은 확정 명령을 제출하고 Cancel은 미제출 초안만 폐기한다. 화면/계정 세대가 달라진 뒤 늦게 도착한 성공과 실패는 현재 UI에서 폐기한다.

설치 등록·해제·복구, Digest 발행·조회와 실제 푸시·이메일, Supabase·FE·기기 연결은 후속이다. 후속 설치 API는 설치 비밀·등록 세대·OS 권한·공급자 토큰 검증 및 계정 전환을 기준으로 이어간다. 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10 미착수 상태를 유지한다. [조건부 기술 계약](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)


<a id="notification-preferences-precommit-20261214"></a>

## E. 커밋 전 백엔드 재검토

착수 HEAD는 `a52d84f67798df61bb2ebc07c4a2efc7f394a273`이었다. 인덱스는 비어 있었고 변경은 마흔한 번째 묶음의 12개 파일이었다. 수정 전 제품 소스와 DDL·OpenAPI의 해시는 C절에서 검증한 입력과 일치했다. 재현 시험에서만 먼저 테스트 파일을 변경했다.

| 계약과 발견 | 수정과 검증 |
| --- | --- |
| **BE-TX-001·003, ACCOUNT 공통 처리 시각.** 저장된 시각을 DB 시계보다 앞서게 한 경우, 신규 필드 변경이 이전 `updated_at`보다 이른 시각을 기록했다. | 모든 필수 잠금 뒤 읽은 DB 시각과 해당 필드의 기존 `updated_at` 중 큰 값을 사용한다. 필드와 receipt에 같은 밀리초 시각을 저장한다. 별도 연결에서 `updated_at`과 `completed_at`을 비교한다. |
| **BE-TX-003, API-WRITE-001.** 이미 완료한 명령의 replay가 AppUser 잠금 대기 끝에 `503 WRITE_RETRY_REQUIRED`를 반환했다. | 본인과 명령 근거를 먼저 확인한다. 완료 기록은 새 쓰기용 행 잠금을 잡기 전에 현재 커밋값과 반환한다. 기록을 찾지 못한 명령은 AppUser 잠금 직후 receipt를 재확인한다. 쓰기 거래의 격리 수준을 READ COMMITTED로 명시해 잠금 대기 중 완료된 기록을 다음 문장에서 볼 수 있다. 두 행을 실제로 잠근 동안 적법한 replay와 다른 지문의 충돌을 확인한다. 최초 생성 시험에서는 네 요청의 DB 대기 연쇄를 모두 관측한 뒤 잠금을 푼다. |
| **API-WRITE-001, ACCOUNT §2.1 정규 지문.** 줄바꿈으로 붙인 입력의 SHA-256이 정렬 키의 UTF-8 JSON과 일치하지 않았다. | 명령 종류·대상 UUID·필드·기대 버전·정규화한 값을 키 순서대로 JSON으로 만들고 이를 해시한다. 별도로 만든 JSON의 지문을 실제 receipt와 비교한다. UUID 대소문자와 요청 키 순서를 정규화한 복구도 확인한다. 이 변경 전 선호 쓰기는 격리 DB에서 검증했다. |

`precommit-repro-01`은 12:44:33–12:49:17 UTC에 `integrationTest --tests '*ReadingApiIntegrationTest'`로 실행했다. 읽기 통합 163개에서 추가한 세 반례가 실패했고 종료 코드는 1이었다. 제품·시험 입력은 실행 전후 일치했다. 상세 실패·수정 전 입력 해시는 해당 실행 폴더에 보존했다.


완료 명령은 별도의 필드 쓰기 잠금 없이 저장된 적용 버전과 MVCC의 최신 확정값을 함께 읽는다. 재확인에도 같은 계정별 쓰기 예산을 적용한다. 새 명령의 잠금 전 receipt 조회가 한 번 추가되며, 경쟁 명령은 기존 복합 키와 같은 거래의 필드·receipt 갱신을 사용한다. 재검증에서 기본값·전체 저장값 GET은 각각 조회 2회·갱신 0회, 최초 반영과 기존 갱신은 각각 조회 6회·갱신 2회, 완료 명령 복구는 조회 3회·갱신 0회였다. 응답 크기는 660·660·192·191·190바이트였다.

`precommit-format-01`은 12:49:59–12:50:31 UTC에 `formatApply`로 실행해 종료 0이었다. `precommit-full-01`은 12:50:31–13:01:42 UTC에 C절과 같은 전체 명령을 실행해 종료 0이었다. 요청한 9개 작업을 실제 실행했고 부수 작업 3개는 `UP-TO-DATE`였다. Kotlin 플러그인 확인의 Gradle `SKIPPED`와 Java의 `NO-SOURCE`는 JUnit 결과와 별개다. 제품·시험 검증 입력 해시는 실행 전후 일치했다.

**재검토 전체 검사 859개 통과.** PostgreSQL 통합 767개, 단위·일반 82개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 0건이다. 수신 선호 시험 11개를 포함한 읽기 통합 163개와 기존 105개 경로의 회귀를 확인했다. 제품 경로는 **107/115개**다. 실제 읽기 HTTP 표본 2,140개를 OpenAPI에 대조했고 위반 반례 98개를 거절했다. 선호 일괄 조회·필드 잠금·현재값 조회는 `db_not_01_2`, receipt 조회는 `db_sys_01_3`을 사용했다. 네 실행 계획은 `precommit-full-01/query-plans.json`에 남겼다.

`precommit-verified-inputs.sha256`과 `precommit-final-audit.json`에 입력 315개와 검증 결과를 보존했다. 입력 목록 SHA-256은 `1907a5cad97fe1dae0852baeb77572635a00be847851e77d0e1556a0e1481ff2`이다. `bootJar` SHA-256은 `b40cc57d5344cf9dc1d958cdedc50ff750fc35549addf90d0cfdcc0da10bac6d`이며 제품 클래스 895개가 컴파일 결과와 바이트 단위로 일치했다. 기존 DDL·Flyway V1~V4·OpenAPI 해시도 직전과 일치했다. 재현 DB 1개와 전체 검사 DB 18개를 모두 종료했고 고유 임시 포트 199개의 리스너 및 시험 컨테이너·볼륨은 남지 않았다. 기존 Supabase 경로 inode `73614874`를 보존했다.
