# 알림함·목적지·읽음 확정 검증

<a id="notification-inbox-20261214"></a>

## A. 착수와 재현 근거

서비스7 마흔 번째 묶음이다. 착수 HEAD는 `ecebf3b1ff4a93142b0431c5bbbdb74dd0548181` (`feat: add offline download manifests and story packages`)였고 직전 두 커밋은 `3d69fa6`, `c78cb8f`였다. 인덱스·미커밋·미추적 파일은 없었다. 적용 범위의 `AGENTS.md`를 찾고 COMMON·BACKEND_AGENT·DB_AGENT·FRONT_AGENT를 확인했다. 각 편집 전 대상 상태를 다시 확인했다. 기존 102/115개 경로 및 837개 검사는 이전 실행 근거다. [서비스 범위](../AGENT/PROJECT_SCOPE.md), [직전 MED-004·005 커밋 전 확인](BACKEND_OFFLINE_DOWNLOAD_RESULT.md#offline-download-precommit-20261214)

- **REQ-NOTI-001·REQ-AUTH-004.** 홈 알림 진입과 미읽음, 계정 세대, 이동 성공 뒤 읽음을 연결한다. FE의 `NotificationProvider`와 `createNotificationStore`는 계정·인증 revision으로 저장소를 교체하고, `NotificationsScreen`은 목적지와 요청 수명을 확인해 `onOpen`이 끝난 뒤 `markRead`를 호출한다. `NotificationNavigation.test.tsx`의 차단 조회 실패·늦은 응답·계정 교체 분기를 대조했다. [기능 명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001), [FE 소유 경계](../FE/src/features/notifications), [이동 시험](../FE/src/app/navigation/NotificationNavigation.test.tsx)
- **보관 화면.** Home/Notifications 원본 01에서 Home의 알림 벨을, 원본 02에서 팔로우·저장 목록 새 글·박수와 날짜·아바타·일부 왼쪽 녹색선을 직접 확인했다. 캡처에서 읽음 전환, 녹색선 의미, 실패, 빈 알림함, 실제 이동과 DB 저장의 시점은 확인할 수 없다. 이 경계는 확정된 서버 계약 및 FE 상태 수명을 따른다. [보관 분석과 두 원본](../medium/flows/Home/Notifications/ANALYSIS.md)
- **NOT-001~003.** 메서드·경로와 DTO는 OpenAPI, UTC 밀리초·권한·문맥·오류는 알림 상세와 공통 ACCOUNT를 따른다. 소유 원본은 DB-NOT-03/07과 DB-SYS-01이다. 알림 발생과 발송은 별도 집행 조건을 가진다. [상세 계약](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md), [DB 원본](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md), [통합 추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)

## B. 제품 경계와 판정

| 경로 | 처리와 근거 |
| --- | --- |
| **NOT-001** `GET /v1/me/notifications` | `REPEATABLE READ`로 수신자 세대·`occurred_at DESC,id ASC` 페이지·전체 미읽음을 읽는다. 별도의 서명 cursor가 계정·세대·페이지 크기·마지막 위치·첫 페이지 발급 시각을 결속한다. 세대 변경과 15분 조회 창 종료는 `INBOX_CHANGED`, 변조와 다른 계정·조건은 `CURSOR_INVALID`다. 다음 페이지에서도 현재 공개 원본과 차단을 검사한다. 이용 불가 행의 `actor`, `subject`, `target`을 null로 두고 읽음과 순서를 유지한다. |
| **NOT-002** `GET /v1/me/notifications/{notificationId}/destination` | 소유 알림에 대해 공개 작가, 직접 읽을 수 있는 현재 본문, 같은 소유자의 활성 공개 목록, 같은 글에서 표시할 수 있는 미삭제 응답을 각각 확인한다. 공개 작가 프로필은 그대로 열 수 있다. 응답 조회는 선택 응답의 부모 경로만 검사한다. 현재 숨긴 응답·조상·토론과 소유자가 보는 차단을 적용한다. 토론 원문은 내려보내지 않는다. 발급되는 `readProof`의 목적은 `notification.read`이며 현재 계정·Auth 세션·알림 ID·고정 대상 지문과 발급 시각·키 버전을 결속한다. |
| **NOT-003** `PUT /v1/me/notifications/{notificationId}/read` | AppUser `FOR NO KEY UPDATE` → 알림함 상태 → 수신자 알림 행 → receipt 순으로 처리한다. 처음만 DB 시각을 저장하고 알림·알림함 버전을 각각 올린다. 읽음 저장과 최소 receipt가 함께 커밋된다. 같은 명령은 `appliedVersion`과 현재 읽음 상태를 반환하고, 새 유효 명령이 이미 읽은 행에 도착하면 처음 시각과 버전을 유지한다. 재검증 이후 목적지가 철회돼도 유효했던 같은 세션의 증거로 읽음만 확정할 수 있다. 이전 세션의 증거로 새 세션에서 처음 저장을 시도하면 거절한다. 같은 계정의 확정 receipt는 새 세션에서도 복구할 수 있다. |

알림 페이지·대상 조회에 `AppEndpointPolicy`와 본인 JWT를 적용했다. 쓰기 64KiB 상한·공통 JSON 검사·요청 ID·`private, no-store`와 영역 공통 계정별 호출 상한을 사용한다. 조회 실패는 `READ_UNAVAILABLE`이며 개인 정책 조회 실패를 비어 있는 차단 목록으로 처리하지 않는다. `readProof`는 앱 화면의 이동 결과를 보장할 수 없다. JWT의 유효한 세션 ID에 결속하며 실제 빠른 원격 세션 철회와 기기 전환은 Auth 연결 검증에 남긴다. 초기 발급 키는 기존 필수 배포 비밀에서 `notification.read:<keyId>`로 용도를 분리하고, 전용 키와 이전 검증 키는 `app.notification-read-proof` 설정으로 회전할 수 있다.

| 적용 규칙 | 변경·실행 증거 |
| --- | --- |
| BE-ARCH-001/002·BE-SEC-001·API-SEC-001 | 알림 소유 모듈과 `ReadingQueries`, `Lists`, `Discussions`, `PublicProfiles`, `Relationships`의 공개 경계. 본인·타인·차단·숨김·세션 교체·키 회전 HTTP 시험과 아키텍처 검사. |
| BE-TX-001~004·API-WRITE-001 | 서로 다른 읽기 스냅샷과 잠금 대기를 독립 연결에서 확인하는 시험을 둔다. 유일 receipt, 지연 제약 실패, 소켓 단절 이후 원 명령 복구와 읽음 1회 효과를 시험한다. |
| BE-QUERY-001·API-LIST-001·DB-INDEX-001 | 키셋 페이지와 기존 `db_not_03_ix_1`, 미읽음 partial index `db_not_03_ix_2`, 목적지별 일괄 조회·응답 조상 검사. 101행 자료에서 JDBC·실행 계획을 관측한다. |
| BE-DOC-001·API-COMPAT-001·DB-MIG-001·DB-DOC-001 | 한글 KDoc, 성공·실패의 기존 OpenAPI와 변이 반례, Flyway V1~V4 재사용, 기존 소스 계약과 JAR 해시 비교. |

## C. 실행과 발견 사항

Corretto 21.0.5·Gradle Wrapper 8.14.3·Docker 28.5.1을 사용했다. 확인한 `DOCKER_HOST`는 `unix:///Users/jaegeunsong/.docker/run/docker.sock`이다. 시험 이미지 `docker.io/library/postgres:17.12-bookworm`의 로컬 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. DB `kostolany_integration_stage7`는 PostgreSQL 17.12·UTF8이며 전용 데이터 위치는 `/var/lib/postgresql/data`다. `fixture_admin`·`foundation_migration`·`foundation_runtime` 역할을 사용한다. DB·Spring·Auth/JWKS는 임시 루프백 포트에서 실행하고 생성한 컨테이너와 연결만 종료한다.

`BE/build/reports/notification-inbox-stage7`에 실행별 로그·JUnit·명령과 검증 입력 SHA-256을 보존한다. 명령은 `BE`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon`을 사용하며 `JAVA_HOME`, `DOCKER_HOST`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 전달했다. 시각은 UTC다.

| 실행 | 시각과 결과 |
| --- | --- |
| `compile-01` | 08:47:39–08:48:11 `compileKotlin` 성공, 종료 0. |
| `focus-01` | 08:52:27–09:35:04 `--continue formatApply koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest'`, 종료 1. 포맷·문서·아키텍처 통과. 읽기 실행에서 알림 JDBC 비교의 목적지 구성 차이, 잠금 대기 연쇄의 미관측, 기존 멤버십 관련 실패 5건, 성공 표본 부재에 따른 계약 검사 실패가 있었다. 같은 구간의 덮개 닫힘·절전 기록을 `focus-01/power-state.txt`에 남겼다. |
| `format-02` | 09:38:30–09:38:53 `formatApply` 성공, 종료 0. |
| `full-01` | 09:38:53–09:47:41 전체 검사 및 JAR 빌드 성공, 종료 0. 실행 전후 검증 입력이 일치했고 앞선 멤버십 실패와 알림 시험을 포함해 회귀를 통과했다. |

JDBC 비교는 소량과 최대 페이지에 같은 종류의 목적지를 넣도록 시각을 고정했다. 잠금 관측은 직접 막힌 요청뿐 아니라 `pg_blocking_pids`의 대기 연쇄를 확인한다. 차단 원본의 장애는 알림 조회에서 기존 `READ_UNAVAILABLE`로 변환한다.

대표 합성 알림 101개에서 같은 목적지 구성의 limit 3·100 요청은 각각 JDBC 조회 9회였다. limit 100의 실제 HTTP 응답은 48,875바이트였고 다음 페이지에는 남은 한 행이 있었다. 페이지 계획은 `db_not_03_ix_1` 인덱스로 101행을 읽었고, 미읽음 집계는 `db_not_03_ix_2`의 index-only scan을 사용했다. 지정 응답의 조상 확인은 응답·토론 인덱스에서 시작하며 재귀 분기에서 작은 시험 응답 테이블을 순차 조회했다. 세 계획은 `full-01/query-plans.json`에 남긴다. 측정한 값은 전용 DB의 합성 자료 비용이다.

전체 명령은 `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`이다. 요청한 9개 작업을 실제 실행했다. 부수 작업 3개는 `UP-TO-DATE`였고, Gradle의 Kotlin 플러그인 구성 확인 `SKIPPED`와 Java의 `NO-SOURCE`는 JUnit 결과와 구분한다.

**845개 통과.** 단위·일반 81개, PostgreSQL 통합 754개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 각각 0건이다. 읽기 통합 150개에 신규 알림 시험 8개가 포함된다. 기존 102개 경로를 회귀하고 새 세 경로를 포함해 **105/115개** 제품 API 등록을 확인했다. 실제 읽기 HTTP 응답 1,835개를 기존 OpenAPI와 대조했고 필수·nullable·판별형·UTF-16 등 위반 반례 87개를 거절했다. 동시 읽음에서 알림과 알림함 버전은 각각 한 번 증가했다. 지연 제약으로 커밋을 실패시킨 뒤 원본 상태가 돌아왔고, PostgreSQL 잠금 대기가 확인된 연결의 클라이언트 소켓을 끊은 뒤 같은 명령으로 최초 확정 결과를 복구했다.

검증 입력 310개를 보존한 `verified-inputs.sha256`의 해시는 `d5485387decb62b90361bd4413555318f20e037c140fe7fa1981c624fd16c322`다. `bootJar` 해시는 `85ee2f2f28143a297b4516f3fbdbd3700f9d4a944ed2b40dce5a9aaad1c76534`이며 제품 클래스 879개가 컴파일 결과와 바이트 단위로 일치했다. DDL 원본·JAR 속 Flyway V1~V4·OpenAPI 해시는 이전 결과와 같다. 집계와 개별 해시는 `final-audit.json`에 기록했다.

집중 실행의 전용 DB 1개와 전체 실행의 전용 DB 18개를 종료했다. 두 실행에서 확인한 고유 임시 포트 197개에 리스너가 남지 않았으며 전용 컨테이너·볼륨과 음원 시험 임시 파일도 종료 상태를 확인했다. 기존 `BE/build/supabase-stage7`의 inode는 `73614874`로 유지됐다. 실제 Supabase·공급자·기기 연동은 별도 검증 범위이며 `supabaseTest`는 이번 실행 대상에 포함되지 않는다.

## D. 후속 연결

수신 선호 조회·필드별 저장과 동일 명령 복구는 마흔한 번째 묶음에 기록한다. [NOT-004·005 인계](BACKEND_NOTIFICATION_PREFERENCES_RESULT.md#notification-preferences-20261214)

FE adapter는 `story`와 `response.storyId`를 현재 UI 표현에 연결하고, 목록 소유자의 writer/publication 종류를 유지한다. 마스킹된 행은 `actor/subject/target=null`인 상태로 표시한다. 성공적으로 이동한 뒤 같은 세션에서 받은 `readProof`와 새 UUID `operationId`를 묶어 제출한다. 저장 실패나 응답 유실은 이동을 반복하지 않고 같은 요청으로 복구한다. `appliedVersion`과 현재 `inboxVersion`·미읽음 수를 구별하고 최신 세대의 결과만 반영한다. `INBOX_CHANGED`는 첫 페이지부터 다시 읽고 계정 변경·취소·늦은 응답은 기존 요청 세대로 폐기한다. 실제 Auth·FE·기기 연결은 후속이다.

알림 생성·수신자 선정·발송, 수신 설정, 설치 등록, Digest, 통계는 다음 범위에 남긴다. CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03의 조건부 9행과 서비스8~10의 상태를 유지한다.

<a id="notification-inbox-precommit-20261214"></a>

## E. 커밋 전 재검토

착수 HEAD `ecebf3b1ff4a93142b0431c5bbbdb74dd0548181`과 최근 커밋, 비어 있는 인덱스, 직전 알림 작업의 변경 20개 경로를 확인했다. 기존 전체 검증본의 입력 해시와 착수 소스를 대조했고, 편집 전 대상 상태를 다시 확인했다. C절의 실패·복구 이력과 845개 통과 자료는 첫 구현의 증거로 보존한다.

| 재현한 동작 | 수정과 백엔드 규칙 |
| --- | --- |
| 알림 조회의 `40001` 재시도가 계정 예산을 다시 차감해 실제 120번째 HTTP 요청에 `429`를 반환했다. | `NotificationInboxService`가 재시도 거래마다 계정과 현재 원본을 새로 확인하고, 같은 계정의 호출 예산은 HTTP 요청당 한 번 차감한다. 실제 제품 트랜잭션의 조회 위치에서 PostgreSQL `40001`을 한 번 발생시켰다. 120번째 성공, 다음 요청의 `429`와 `Retry-After`, 별도 계정과 다음 분의 복구를 확인한다. BE-TX-001/003, API-SEC-001을 적용했다. |
| 유효 커서로 조회를 시작해 읽기 중 15분 창이 끝나면 만료된 페이지를 `200`으로 반환했다. | `NotificationTokens`의 유효 판정을 읽기 거래가 끝난 뒤 한 번 더 적용한다. 원래 커서의 발급 시각·DB 스냅샷·기존 페이지 정렬을 유지한다. JDBC 완료 지점의 latch에서 시각을 정확히 옮겨 `409 INBOX_CHANGED`와 첫 페이지 복구를 확인한다. API-LIST-001, BE-TX-001을 적용했다. |
| 글 목적지 확인에 카드 표시 JSON과 첫 사진을 읽었다. | 콘텐츠 소유 모듈에 제목·작가·가시성 및 현재 revision 검증에 필요한 최소 일괄 조회를 둔다. `ReadingQueries`는 기존 차단·접근 판정을 그대로 사용한다. 알림 HTTP 요청의 실제 JDBC SQL에서 사진·표시 컬럼을 제외한 것을 검사한다. BE-ARCH-001, BE-QUERY-001, DB-INDEX-001을 적용했다. |
| Spring MVC의 본문 TRACE 포매터가 DTO의 자동 문자열을 통해 요청·응답의 읽음 증거와 알림함 커서를 출력할 수 있었다. | 읽음 요청·목적지·알림함 DTO의 진단 문자열에 필드 값이 들어가지 않도록 했다. Spring 6.2.19의 DEBUG·TRACE 포매터로 증거·커서·제목·작가명이 제외되는지 단위 검사하고 HTTP JSON 계약을 다시 실행한다. BE-SEC-001, API-SEC-001 및 영역 발송 계약의 로그 제외 규칙을 적용했다. |

`precommit-repro-01`은 UTC 09:58:03–10:01:06에 `integrationTest --tests '*ReadingApiIntegrationTest'`로 실행했다. 읽기 통합 152개 중 위 세 반례가 실패해 종료 코드는 1이었다. 검증 입력이 실행 전후 일치했고 실패 증거를 원래 실행 경로에 보존했다.

`precommit-format-01`은 UTC 10:03:00–10:03:22에 `formatApply`를 실행해 종료 0이었다. 대표 알림 101개에서 소량·최대 페이지의 JDBC 조회 수는 각각 9회, 최대 응답은 48,875바이트였다. 새 글 목적지 쿼리는 본문·카드 표시 원본을 읽지 않고 현재 revision을 확인했다. 알림 페이지·미읽음·응답 조상·글 목적지의 실행 계획은 `precommit-full-01/query-plans.json`에 남긴다.

`precommit-full-01`은 UTC 10:03:22–10:12:06에 C절의 전체 명령을 실행해 **847개 통과**, 실패·오류·JUnit skip 0, 종료 0이었다. PostgreSQL 통합 756개와 알림 시험 10개를 포함했다. 읽기 HTTP 응답 1,966개와 위반 반례 87개를 대조했다. `precommit-log-repro.txt`에는 위 실행에 사용한 DTO를 Spring MVC 본문 포매터로 검사해 확인한 노출 여부만 저장했다. 합성 증거와 커서 원문은 기록에서 제외했다. 로그 보완 이후 전체 검사는 별도 실행으로 남긴다.

`precommit-format-02`는 UTC 10:12:42–10:13:02에 `formatApply`를 실행해 종료 0이었다. `precommit-full-02`는 UTC 10:13:02–10:20:56에 C절의 전체 명령을 실행해 종료 0이었다. 요청한 9개 작업을 실제 실행했으며 부수 작업 3개는 `UP-TO-DATE`였다. Kotlin 플러그인 구성 확인의 Gradle `SKIPPED`와 Java 작업의 `NO-SOURCE`는 JUnit 건너뜀과 구분한다. 최종 검증 입력은 실행 전후 일치했다.

**최종 848개 통과.** 단위·일반 82개, PostgreSQL 통합 756개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 모두 0건이다. 읽기 HTTP 통합 152개에 알림 10개를 포함했다. 기존 API 회귀와 **105/115개** 제품 등록 확인을 포함하며, 실제 읽기 응답 1,966개 대조와 OpenAPI 위반 반례 87개 거절 결과는 로그 변경 전 검사와 일치했다. 실제 발송·운영 연결·`supabaseTest`는 이번 검증의 후속 범위다.

`precommit-verified-inputs.sha256`에 검증 입력 311개의 해시를 보존했다. 목록 SHA-256은 `03c9519ae644151cbc3c17aa8e8522c444321dea6f531eff5986425cf28873c8`이다. `bootJar` SHA-256은 `e3675a659aacc93ae903de8b1a9bf4da922752b68433665b7d077c3f67f32f8c`이며 포함된 제품 클래스 880개가 컴파일 결과와 바이트 단위로 일치했다. 원본 DDL·Flyway V1~V4·OpenAPI의 개별 해시는 기존 검증본과 일치했다. 최종 실행의 네 SQL 계획과 전체 감사를 각각 `precommit-full-02/query-plans.json`과 `precommit-final-audit.json`에 보존했다.

재현 실행의 DB 1개와 두 전체 실행의 DB 18개씩 모두 종료됐다. 해당 실행의 임시 포트와 기존 기록의 시험 포트를 대조해 남은 리스너, Docker 컨테이너·볼륨, 음원 시험 임시 파일이 없음을 확인했다. 기존 `BE/build/supabase-stage7`의 inode `73614874`를 보존했다. D절의 실제 연동 잔여와 조건부 9행·6사안은 그대로 인계한다.
