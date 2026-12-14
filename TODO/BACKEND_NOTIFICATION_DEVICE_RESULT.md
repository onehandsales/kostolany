# 알림 기기 연결·소유 확인·해제와 상태 복구

<a id="notification-device-20261214"></a>

## A. 착수와 계약 근거

서비스7 마흔두 번째 묶음의 착수 HEAD는 `8f2854f5332393241b38807b8c8d62234812ef52` (`feat: add notification preference APIs`)였다. 최근 커밋은 `8f2854f`, `a52d84f`, `ecebf3b`, `3d69fa65` 순이다. `main`은 `origin/main`보다 44개 앞섰고 인덱스·미커밋·미추적 작업은 없었다. 작업 경로와 상위 경로의 `AGENTS.md` 및 COMMON·BACKEND_AGENT·DB_AGENT·FRONT_AGENT 규칙을 적용 범위에 맞춰 확인했다. 편집 전 대상의 Git 상태를 확인했다. 107/115개 및 전체 검사 859개는 이전 묶음의 실행 근거다. [수신 선호 재검토](BACKEND_NOTIFICATION_PREFERENCES_RESULT.md#notification-preferences-precommit-20261214)

- REQ-NOTI-003과 AUTH-004·006에 따라 OS 관찰, 설치 비밀, 현재 AppUser, 별도 Auth 세션, 토큰 소유 확인을 구분한다. FE native 권한 adapter는 foreground 조회와 명시 요청의 수명을 관리한다. 인증 저장소와 알림 흐름 시험은 계정 재진입과 늦은 결과를 별도로 다룬다. 기존 화면에서 보고한 OS 권한이나 계정 선호만으로 서버 결속을 활성화하지 않는다. [알림 요구](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-003) · [권한 adapter](../FE/src/features/notifications/notificationPermissionAdapter.native.ts) · [계정 시험](../FE/src/features/auth/createAuthStore.test.ts) · [알림 이동 시험](../FE/src/app/navigation/NotificationNavigation.test.tsx)
- 저장 원본은 DB-NOT-02·08과 DB-SYS-01·02다. 유효 확인으로 기존 설치의 토큰을 옮길 때는 DELIVERY의 구체 전이대로 이전 설치를 `invalid`로 바꾸고 새 세대와 버전을 부여한다. DB 설명의 “이전 연결을 unbound”는 목적지·소유자 제거로 적용하며 전송 상태는 DELIVERY와 NOT006의 전이 의미를 따른다. [설치 API](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-006) · [설치 프로토콜](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#installation) · [DB 상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md#db-not-02) · [추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)
- Expo 공식 문서는 2026-12-14에 열람했다. 현 단계의 대역은 제목과 본문이 없는 데이터 메시지 및 TTL을 사용한다. ticket은 수신 서비스가 접수한 결과이고, 기기 소유 확인은 앱이 nonce를 돌려보낼 때 처리한다. 실제 공급자 전송과 발송 자격 증명 설정은 후속이다. [Expo Push 메시지와 접수 결과](https://docs.expo.dev/push-notifications/sending-notifications/) · [Expo 백그라운드 데이터 메시지](https://docs.expo.dev/push-notifications/what-you-need-to-know/)

## B. 구현과 규칙 대응

| 경로·작업 | 처리 |
| --- | --- |
| NOT-006 register | JWT의 AppUser와 현재 인증 세션에 결속한다. 설치의 32바이트 proof를 버전 있는 HMAC으로 검증하고 새 세대만 받는다. 새 토큰은 설치를 pending으로 기록하고 같은 커밋에서 10분 challenge·검증 작업·최소 receipt를 만든다. 기존에 검증한 같은 설치·환경·토큰은 새 세대로 다시 연결할 수 있다. OS가 거부·미결정·미지원이면 수신자와 토큰을 비운다. |
| NOT-006 confirm | 설치 proof와 계정·Auth 세션·세대·기한 및 nonce 해시를 재검사한다. AppUser 뒤 관련 설치를 UUID 오름차순으로 잠근다. 대상 토큰의 활성 연결을 다시 읽고 기존 연결이 있다면 검증된 확인 안에서만 무효화한다. 활성 토큰 유일 키 경합은 새 거래에서 전체를 한 번 다시 시도한다. 확인 후 대기 암호문을 지우고 결과와 receipt를 같이 커밋한다. |
| NOT-007 DELETE | 본문 없는 요청, 단일 필수 헤더, 본인·동일 Auth 세션·기대 세대와 더 높은 새 세대를 확인한다. 해제 시 수신자·토큰·대기 암호문을 제거한다. 설치 proof의 검증값과 새 세대는 보존한다. 같은 명령은 당시 적용 버전과 현재 상태를 반환한다. |
| NOT-010 GET | 초기화된 사용자와 설치 proof를 같은 읽기 스냅샷에서 검증한다. 현재 설치 상태와 같은 세션의 유효한 challenge 참조만 보여 준다. 다른 계정에는 사용자 ID·토큰·challenge가 없으며 `belongsToCurrentUser`·`canDispatch`는 false다. GET은 상태·기한·업무 행을 변경하지 않는다. |
| 검증 전송 | SYS02에는 `challengeId`만 저장한다. 원본 결속과 lease를 확인한 뒤 읽은 보호 자료를 로컬 HTTP 대역으로만 보낸다. 전송 성공은 설치 상태를 바꾸지 않는다. 재시도는 동일 nonce·10분 기한·최대 8회에 결속한다. 교체·해제·확인으로 취소된 작업에 늦은 결과가 들어와도 lease와 세대 조건으로 차단한다. |

- **BE-ARCH-001/002 · BE-SEC-001 · API-SEC-001.** 컨트롤러는 입력을 검증하고 알림 application으로 위임한다. 계정의 공개 계약과 기존 JWT·조회 스냅샷·쓰기 예산을 재사용한다. 쓰기 한도 외에 계정별 등록·확인 분당 10회 상한을 적용한다. 일반 해제는 공통 쓰기 상한으로 처리한다. 입력, 현재 소유, 헤더 중복, 비노출과 `private, no-store`는 실제 HTTP로 대조한다.
- **BE-TX-001~004 · API-WRITE-001.** 설치 잠금과 challenge·receipt·작업 기록의 원자성을 유지한다. 인증된 계정·Auth 세션 및 정규 JSON 지문으로 이미 확정된 명령을 비교하고 현재 결과를 읽는다. 미확정 명령은 잠금 획득 뒤 다시 확인한다. 보호값은 설치의 최신 시각보다 이른 시각으로 갱신하지 않는다. 소켓 단절·제약 실패·같은 토큰 경쟁을 독립 연결로 검증한다.
- **BE-QUERY-001 · DB-INDEX-001 · DB-MIG-001 · DB-DOC-001.** 기존 설치 PK·활성 token digest 인덱스·pending challenge 인덱스와 원본 DDL·Flyway V1~V4를 사용한다. JDBC 실행 수와 실행 계획, 실제 마이그레이션 및 주석 검사를 구분한다.
- **BE-DOC-001 · API-COMPAT-001.** Kotlin 선언의 한글 KDoc을 검사하고 기존 OpenAPI의 실제 HTTP 응답과 작은 위반 반례를 대조한다.

설치 HMAC 및 AES-GCM의 용도별 파생 키에는 버전을 둔다. 기존 암호문 확인을 위해 회전 시 이전 키를 함께 보존한다. 토큰 검색 키는 암호화 키와 별개이며, 유일 키가 모든 기존 연결을 계속 찾을 수 있도록 별도 운영 절차에서만 교체한다. 실제 키와 푸시 공급자 연결은 후속이다. 배포 환경과 비밀 설정이 없으면 안전한 오류로 처리한다. 통제 대역은 `local`·`test` 프로필의 숫자 루프백과 지정된 경로에서만 사용한다.

## C. 실행 환경과 검증

Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1을 사용했다. 확인한 소켓은 `unix:///Users/jaegeunsong/.docker/run/docker.sock`, 이미지 `docker.io/library/postgres:17.12-bookworm`의 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. `kostolany_integration_stage7` 데이터는 컨테이너 내부 `/var/lib/postgresql/data`에 두고 DB·Spring·JWKS·대역은 루프백 임시 포트를 사용한다. `fixture_admin`, `foundation_migration`, `foundation_runtime`을 분리한다.

`BE/build/reports/notification-device-stage7`에 각 실행의 UTC 시각·명령·종료 코드·JUnit·입력 해시를 보존한다. `BE`에서 `JAVA_HOME`, `DOCKER_HOST`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 전달해 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행한다.

| 실행 | UTC 시각과 결과 |
| --- | --- |
| `compile-01` | 13:43:22–13:44:43 `formatApply compileKotlin` 성공, 종료 0. |
| `format-01` | 13:47:19–13:47:45 `formatApply` 성공, 종료 0. 통합 시험의 포맷을 적용했다. |
| `focus-01` | 13:47:45–13:52:15 `--continue formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest'` 종료 1. 포맷·한글 문서·HTTP/PostgreSQL 읽기 시험 171개 통과. 아키텍처 검사에서 컨트롤러가 인프라 패키지의 proof 형식 검증 함수에 직접 의존하는 위반 1건을 검출했다. 검증 입력은 실행 전후 일치했다. |

집중 실행에는 신규 기기 시험 8개가 포함됐다. 실제 HTTP 표본 2,225개와 OpenAPI 위반 반례 106개를 대조했다. 컨트롤러의 Base64url 검증은 알림 application의 순수 입력 검증 함수로 옮겼다. 기존 저장 시각을 하한으로 쓰는 처리 시각과 실제 DB 현재 시각을 분리해 challenge의 10분 기한을 보존한다. 루프백 adapter는 프록시 없이 연결하고 성공 응답의 JSON 미디어 타입을 확인한다. 시각 하한을 앞선 날짜로 적재한 DB 시험과 계정별 등록 한도에서 해제가 가능한 시험을 추가했다.

| 실행 | UTC 시각과 결과 |
| --- | --- |
| `format-02` | 13:52:59–13:53:19 `formatApply` 성공, 종료 0. |
| `full-01` | 13:53:19–14:04:47 전체 검사 성공, 종료 0. 실행 입력은 전후 일치했다. |

전체 명령은 `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`이다. 요청한 9개 작업을 실제 실행했고 부수 작업 3개는 `UP-TO-DATE`였다. Kotlin 구성 확인의 Gradle `SKIPPED` 및 Java의 `NO-SOURCE`는 JUnit 결과와 별개다.

**전체 869개 통과.** PostgreSQL 통합 777개, 단위·일반 82개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 모두 0건이다. 읽기 HTTP 통합 173개 중 기기 시험은 10개다. 이전 107개 경로 회귀와 NOT-006·007·010의 Spring 등록을 확인해 **110/115개**로 기록했다. 최종 읽기 HTTP 표본 2,245개를 OpenAPI와 대조했고 위반 반례 106개를 거절했다.

| 대표 HTTP | JDBC 조회 | JDBC 갱신 | 응답 바이트 |
| --- | ---: | ---: | ---: |
| 새 토큰 검증 접수 | 9 | 4 | 383 |
| 설치 복구 조회 | 4 | 0 | 282 |
| 같은 등록 명령 재확인 | 6 | 0 | 382 |

기기 조회는 설치 PK `db_not_02_5`, 대기 challenge 조회는 `db_not_08_ix_2`를 사용해 각각 1행을 읽었다. 격리 자료의 실행 계획은 `full-01/query-plans.json`에 남겼다. TCP 단절 시험은 AppUser 잠금 대기를 PostgreSQL에서 직접 관측하고 연결 종료 후 같은 명령으로 기존 커밋을 찾았다. 지연 receipt 제약 실패로 설치·challenge·작업이 함께 롤백되는지 확인했다. 같은 토큰 확인 경쟁과 늦은 공급자 결과에는 최종 설치와 작업 상태를 확인했다.

`verified-inputs.sha256`에 입력 323개의 해시를 기록했다. 목록 SHA-256은 `3b714c58e58b833a15a2da359ab9c44813d9e65b145ca7b4a8daf644171e5996`다. `bootJar` SHA-256은 `a26ae74ae09b65adb2e2e493be7288c3d19a5ddedff0d735b38f9581a0aea040`이며 제품 클래스 924개를 실제 컴파일 결과와 바이트 단위로 대조했다. 원본 DDL·Flyway V1~V4·OpenAPI 해시는 이전 검증과 일치한다. 개별 해시는 `final-audit.json`에 남겼다.

전용 DB에서 PostgreSQL 17.12·UTF8·컨테이너 데이터 볼륨·루프백 포트 55002 및 역할을 별도 확인했다. 제품 역할 `foundation_runtime`에는 app 스키마 CREATE 권한이 없다. 집중 실행 DB 1개와 전체 실행 DB 18개를 모두 종료했고, 고유 임시 포트 196개의 리스너와 해당 컨테이너·볼륨은 남지 않았다. 기존 `BE/build/supabase-stage7` inode `73614874`를 보존했다. 스테이징은 비어 있고 변경은 작업 트리에 있다.

## D. 후속 범위

FE는 설치 ID와 proof를 함께 보안 저장하고 등록 세대를 요청 전에 영속 증가시킨다. 로그인 전환에서는 현재 세션의 새 의도만 다음 세대로 보낸다. 응답 유실은 같은 operationId와 입력 또는 NOT-010으로 복구한다. proof를 잃은 경우 새 설치로 진행한다. 권한 관찰과 기기 활성 상태, push 실제 수신을 각각 표시하고 계정·세션·세대가 달라진 응답을 폐기한다. 실제 로그아웃 및 Auth 폐기와 발송 당시 세션의 활성 검사 연결은 후속이다.

마흔세 번째 묶음에서는 기존에 발행된 Digest의 목록과 본인 호 상세 조회를 다룬다. [NOT-008·009 인계](BACKEND_DIGEST_RESULT.md#digest-reads-20261214)

실제 Expo/APNs/FCM 자격 증명·전송·receipt 검증, 기기와 FE·Supabase 연결, 일반 알림 생성·발송과 Digest·통계는 후속이다. 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10 미착수 상태를 유지한다. [기술 계약](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)

<a id="notification-device-precommit-20261214"></a>

## E. 커밋 전 백엔드 재검토

재검토 착수 HEAD는 `8f2854f5332393241b38807b8c8d62234812ef52`였다. 스테이징은 비어 있었고 작업 트리의 17개 파일은 마흔두 번째 묶음에 해당했다. 이 묶음에서 마지막으로 검증한 입력 323개의 해시를 수정 전에 다시 대조했다. 변경 직전에 대상 파일의 상태를 확인하고 먼저 회귀 시험을 추가했다.

| 계약과 재현 | 수정과 검증 |
| --- | --- |
| **BE-TX-002, DELIVERY §1·3.** 8 KiB를 넘는 429 본문을 받으면 대역의 `Retry-After`가 사라졌다. | 오류의 상태와 재시도 헤더를 본문보다 먼저 처리한다. 200 본문만 8 KiB 제한과 JSON 검증을 적용한다. 기존 HTTP 의존성에서 POST 자동 재시도, 리디렉션과 쿠키를 끄고 전체 5초 예산을 유지한다. 실제 429 응답의 60초 제한과 그 작업의 단일 전송 시도를 검증한다. |
| **BE-TX-002·003.** 한 계정의 행 잠금으로 만료 정리가 실패하면 다른 계정의 대기 전송도 중단됐다. | 만료 거래 실패의 안전한 분류를 기록하고 별도 거래에서 due 작업을 확보한다. 독립 연결의 PostgreSQL 대기 중 다른 계정의 요청이 대역에 도착하며, 잠금 해제 뒤 만료 암호문이 정리되는지 확인한다. |
| **BE-TX-002·003, BE-QUERY-001.** 외부 접수 결과의 행 갱신이 잠금을 기다리는 중에 임대가 끝나도 대기 전 시각으로 결과가 기록됐다. | 기존 작업 PK의 동일 세대를 잠근 뒤 DB 현재 시각으로 임대를 검사하여 한 SQL에서만 결과를 반영한다. 실제 PostgreSQL 대기와 별도 연결의 만료 관측 뒤에도 오래된 ticket이 작업을 완료시키지 못함을 확인한다. |

`precommit-repro-01`은 14:15:04–14:19:30 UTC에 `integrationTest --tests '*ReadingApiIntegrationTest'`로 실행했다. 176개 중 추가한 세 반례가 실패해 종료 코드는 1이었다. 429 재시도와 만료된 임대의 작업 상태가 예상과 달랐으며 한 계정의 만료 정리에서 `WRITE_RETRY_REQUIRED`가 다른 계정의 전송까지 전파됐다. 제품·시험 입력은 실행 전후 일치했다. 실패 JUnit과 이전 소스 해시는 해당 실행 폴더에 보존했다.

`precommit-format-01`은 14:19:40–14:20:10 UTC에 `formatApply`로 실행해 종료 0이었다. `precommit-full-01`은 14:20:17–14:32:31 UTC에 C절과 같은 전체 명령을 실행해 종료 0이었다. 요청한 9개 작업과 로컬 환경 보조 검사기가 실제 실행됐고 부수 작업 3개는 `UP-TO-DATE`였다. 클래스 집계 작업과 Kotlin 플러그인 확인, Java `NO-SOURCE`는 JUnit 결과와 별개다. 제품·시험 검증 입력의 해시는 실행 전후 일치했다.

**재검토 전체 검사 872개 통과.** PostgreSQL 통합 780개, 단위·일반 82개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 0건이다. 읽기 통합 176개 중 기기 시험은 13개다. 기존 107개 경로와 신규 세 경로의 등록을 확인해 제품 API **110/115개**를 검증했다. 실제 읽기 HTTP 표본 2,257개를 OpenAPI와 대조했고 위반 반례 106개를 거절했다.

등록·조회·명령 복구의 JDBC 조회/갱신은 각각 9/4, 4/0, 6/0이며 응답은 383·282·382바이트였다. 설치 PK와 기존 대기 challenge 인덱스의 계획은 `precommit-full-01/query-plans.json`에 남겼다. 작업 완료 쿼리는 PK로 잠금 대상 한 행을 찾고 같은 문장에서 결과를 조건부 갱신한다.

`precommit-verified-inputs.sha256`과 `precommit-final-audit.json`에 입력 323개와 대조 결과를 보존했다. 입력 목록 SHA-256은 `05fa0ba7bfaf7f811f9a6faec37cb81d8d09a5b39002559f826cc87c203f78c0`이다. `bootJar` SHA-256은 `55cef481e1c42b2fc413eef539af9bc75835abf155a0b55a92863d0faa73ff83`이며 제품 클래스 924개가 컴파일 결과와 바이트 단위로 일치했다. 기존 DDL·Flyway V1~V4·OpenAPI 해시도 직전과 일치했다.

재현 DB 1개와 전체 검사 DB 18개를 종료했다. 고유 임시 포트 199개의 리스너와 시험 컨테이너·볼륨은 남지 않았다. `BE/build/supabase-stage7`의 inode `73614874`를 확인했다. 실제 공급자 푸시·FE·기기 연결은 D절의 후속 범위다.
