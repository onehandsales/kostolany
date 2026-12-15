# STA-003 읽기 관찰 후보 접수의 조건부 백엔드 구현과 격리 검증

<a id="measurement-intake-20261215"></a>

## A. 착수와 계약

서비스7 마흔다섯 번째 묶음의 착수 HEAD는 `0a9464a1f8956b0e441d66d90aa30c100a668f42` (`feat: add author story statistics read APIs`)였다. 최근 커밋은 `0a9464a`, `cb22359`, `9c89a67`, `8f2854f`, `a52d84f` 순이었고 `main`은 `origin/main`보다 47개 앞섰다. 스테이징과 작업 트리는 비어 있었다. 적용 경로와 상위에 별도 `AGENTS.md`가 없음을 확인하고 COMMON·BACKEND_AGENT·DB_AGENT의 해당 규칙을 대조했다. 직전 제품 114/115개와 검사 889개는 이전 실행 근거다. [직전 통계 검증](BACKEND_STORY_STATS_READ_RESULT.md#story-stats-read-precommit-20261215)

STA-003은 관찰 후보의 접수·중복만 `202`로 반환한다. 승인 정책과 키가 있어야 새 발급과 접수가 가능하다. 제품 애플리케이션에는 활성 `MeasurementIntakePolicy` 구현이 들어 있지 않다. 로그인 계정의 신규 후보는 기본 구성에서 `503 MEASUREMENT_NOT_CONFIGURED`이며, 승인되지 않은 guest는 `403 MEASUREMENT_SCOPE_UNAVAILABLE`, 잘못된 Bearer는 공통 `401`이다. [STA-003 상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#measurement) · [입력과 보존 조건](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)

## B. 구현과 규칙 대응

| 규칙 | 적용 |
| --- | --- |
| BE-ARCH-001/002 · BE-SEC-001 · API-SEC-001 | analytics가 접수·토큰을 소유하고 account·content·reading의 공개 application 계약을 호출한다. reading은 선택적 발급 인터페이스만 소유한다. JWT로 검증한 계정·세션을 사용하며 서명에 본문·revision·정책 버전·유효 시간을 결속한다. 토큰에 원래 계정·세션 식별자를 넣지 않는다. |
| BE-TX-001~004 · API-WRITE-001 | 신규 요청에서 독자·작성자 AppUser를 UUID 정렬로 잠근 뒤 현재 원문을 잠그고 접근을 확인한다. ANA06 순번과 ANA03 `pending` 접수는 한 거래에서 수행한다. 같은 eventId 경합은 일반 중복 복구 경로로 합류한다. 전역 키 경합의 패자는 순번을 포함한 거래 전체를 롤백한 뒤 최대 한 번 다시 확인한다. |
| BE-QUERY-001 · DB-INDEX-001 · DB-MIG-001 | 기존 ANA03 PK·ANA06 PK와 복합 FK·제약을 사용한다. 기존 접수는 범위 HMAC과 정규 입력 SHA-256만 조회한다. DDL·Flyway·OpenAPI를 그대로 적용한다. |
| API-COMPAT-001 · BE-DOC-001 | 공통 JSON·인증·본문 한도·오류·캐시를 사용한다. 온라인 CNT-001에만 선택 필드를 평평하게 붙이고 정책이 꺼져 있으면 생략한다. `Story`·오프라인 자료에는 해당 필드가 없다. Kotlin 선언의 한글 문서와 실제 HTTP JSON을 검사한다. |

- `readerContext`는 이미 접근을 허용한 온라인 CNT-001의 현재 작성 글 응답에서만 발급한다. 이때 어떤 후보도 저장하지 않는다. 발급 시각·만료·허용 지연은 주입된 정책을 따른다. 시험의 시각 수치와 키는 합성 구성을 위한 값이다.
- 동일 입력은 검증된 같은 독자 범위와 원래 서명의 무결성을 확인해 복구한다. 토큰이 만료됐거나 같은 계정으로 세션을 바꾸거나 글 접근이 철회된 경우에도 이미 저장된 접수는 다시 쓰지 않는다. 다른 입력은 `MEASUREMENT_CONFLICT`, 다른 범위의 결과는 일반 자원 오류로 처리한다. 신규 요청에는 현재 세션과 본문 접근 및 revision을 재검사하고 기존 ANA06의 접수 종료 경계를 적용한다. 토큰·Bearer·계정 식별자의 원문은 접수 근거에 복제하지 않는다.
- 이 경로의 쓰기는 ANA03의 최소 근거와 ANA06의 접수 순번까지다. ANA04 인정 사실, SYS02 예약, ANA01·02의 공개 수치 및 읽기 이력은 접수와 독립적이다. 운영에서 승인된 접수를 유지하려면 만료된 서명 문맥도 재확인할 수 있는 검증 키 수명과 독자 범위 HMAC 키의 유지·회전 계약을 먼저 정해야 한다.

## C. 실행 환경과 검증

Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1과 `unix:///Users/jaegeunsong/.docker/run/docker.sock`을 사용한다. 고정 이미지는 `docker.io/library/postgres:17.12-bookworm`, digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. 전용 DB `kostolany_integration_stage7`, Spring, Auth/JWKS는 루프백 임시 포트에만 연결한다. 컨테이너 데이터 위치는 `/var/lib/postgresql/data`이며 시험 종료 뒤 시험이 생성한 DB 자원을 정리한다. 기존 `BE/build/supabase-stage7` 자료를 보존한다.

명령·UTC 시각·종료 코드·JUnit·검증 입력 해시는 `BE/build/reports/measurement-stage7`에 남긴다. Corretto의 `JAVA_HOME`, 확인한 `DOCKER_HOST`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`와 `/usr/bin/caffeinate -di ./gradlew --no-daemon`을 사용한다.

| 실행 | UTC | 종료 | 확인 |
| --- | --- | ---: | --- |
| `format-01` · `formatApply` | 01:09:01–01:09:20 | 0 | 구현·HTTP 시험의 포맷을 적용했다. |
| `focus-01` · `--continue formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest'` | 01:09:50–01:13:19 | 1 | 합성 작성 글에 `captured` 표시가 있어 본문 GET이 무결성 오류를 반환했다. STA-003의 합성 원본을 확인된 작성 글 표시로 수정했다. |
| `repro-01` · `integrationTest --tests '*ReadingApiIntegrationTest.measurement*'` | 01:13:45–01:14:34 | 1 | 기존 접수 시험 8개 통과. 실제 PostgreSQL 잠금 대기 중 정책을 내리면 이미 읽은 정책으로 202를 반환하는 결함을 재현했다. 제한 실행에서 기존 CNT-002 표본이 없다는 공통 OpenAPI 검사의 실패도 기록했다. |
| `format-02` · `formatApply` | 01:15:33–01:15:54 | 0 | 수정한 소스와 시험의 포맷을 확인했다. |
| `full-01` · 아래 전체 명령 | 01:16:12–01:24:38 | 0 | 요청한 아홉 작업을 실제 실행했다. 부수 Gradle 작업 3개는 `UP-TO-DATE`였다. |
| `audit.py full-01` | 01:24:56 완료 | 0 | 시험 결과·OpenAPI·실행 계획·입력·JAR 해시·자원 종료를 대조했다. |

정책 철회 재현 뒤 신규 접수는 잠금을 얻어 현재 본문을 읽고 나서도 정책을 다시 확인하도록 수정했다. 잠금 중 비활성화는 신규 저장 없이 `503 MEASUREMENT_NOT_CONFIGURED`로 처리하고 이미 커밋된 접수 확인은 먼저 처리한다.

전체 명령은 `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`이다.

**전체 898개 통과.** PostgreSQL 통합 806개, 단위·일반 82개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 모두 0건이다. 읽기 통합 202개에 STA-003 시험 9개가 포함됐다. 실제 읽기 HTTP 응답 2,588개를 OpenAPI와 대조하고 위반 반례 132개를 거절했다. Kotlin 구성 `SKIPPED`와 Java `NO-SOURCE`는 Gradle의 해당 작업 상태다.

| 확인 항목 | 결과 |
| --- | --- |
| Spring 등록과 기존 회귀 | `POST /v1/measurement-events`를 포함해 `/v1/` 매핑 **115/115개**와 기존 114개 경로 회귀를 확인했다. |
| 정책 미설정 | 유효 로그인 신규 입력은 `503 MEASUREMENT_NOT_CONFIGURED`였다. 접수·순번·인정·집계 행 수는 그대로였다. PostgreSQL 잠금 대기 중 정책을 껐을 때도 같은 결과를 확인했다. |
| 합성 접수·복구 | 첫 입력 `202 received`, 같은 입력 `202 duplicate`, 변경 입력 `409`, 다른 독자·세션의 신규 제출과 변조·만료·본문 변경·읽기 철회·접수 종료 경계의 신규 제출은 거절됐다. 본문 GET·새로고침은 접수와 인정·집계에 쓰지 않았다. |
| 동시·장애 | 실제 PostgreSQL 대기를 확인했다. 동일 입력 경합에서 한 행과 한 순번만 저장됐다. 다른 작성자끼리 전역 eventId가 충돌하면 패자의 순번도 롤백됐다. 지연 제약으로 커밋 실패를 유발한 뒤 같은 입력을 재접수했다. 독자 분당 60회 제한과 다음 구간 재개를 확인했다. |
| 운영 활성화 | 제품 구성에는 승인된 실사용 정책이 없다. 합성 정책·키는 시험 서버 설정이며 제품 JAR에는 시험 정책이 없다. |

첫 접수의 JDBC 호출은 `query` 11회(순번 `UPDATE … RETURNING` 포함)와 `update` 2회였고 응답 크기는 107바이트였다. 접수 재확인의 실제 계획에서 기존 ANA03 기본 키 `db_ana_03_4` 인덱스로 한 행을 조회했다. [실행 계획](../BE/build/reports/measurement-stage7/full-01/query-plans.json)

검증 입력 337개의 목록 SHA-256은 `e62aae336c9b50c612e2ef9a41556da5db9c374c3dbf63e1a97b324a5cbb8bbc`다. `bootJar` SHA-256은 `293d50ab7afe88d11eae01c52b0abc9f11138e7a3b7385ee6894193c592b0180`이며 제품 클래스 983개가 컴파일 결과와 바이트 단위로 일치했다. DDL 네 원본·Flyway V1~V4 포장본·OpenAPI의 해시가 직전 검증본과 일치했다. [자동 대조](../BE/build/reports/measurement-stage7/final-audit.json) · [검증 입력 해시](../BE/build/reports/measurement-stage7/verified-inputs.sha256)

전용 DB는 PostgreSQL 17.12·UTF8이며 제품 요청은 `foundation_runtime`을 사용했다. 이번 실행에서 생성한 DB 20개와 관측한 루프백 포트 204개의 리스너를 정리했다. 시험 컨테이너·볼륨은 모두 종료했고 기존 Supabase 자료 경로의 inode `73614874`를 보존했다. HEAD는 `0a9464a`이고 스테이징은 비어 있다.

## D. 운영·FE 선행 조건

| 조건 | 필요한 결정과 영향 |
| --- | --- |
| 실제 독자·guest 식별 | guest 방문 지속성·고지·만료·로그인 연결 범위를 확정해야 guest 서명 문맥을 발급할 수 있다. 추후 FE와 Auth 세션 전환을 연결할 때 A→B→A의 요청 세대를 함께 확인한다. |
| 인정 시간·자기 글·봇 | 확정된 View 5초·Read 30초 의미를 유지한다. 누적 시간과 구간 입력의 해석, 화면·백그라운드·오프라인, 일 경계와 지연, 자기 글·봇 처리에 운영 정책이 필요하다. |
| 중복 범위·완료 근거 | 글과 독자·일의 포함 범위가 확인돼야 작성자 합산을 승인할 수 있다. 수집기 상태와 단절 근거 및 ANA06·07 cut이 확인되기 전 미집계 날짜는 기존 null 계약을 유지한다. 접수 성공률은 수집 완전성을 입증하지 않는다. |
| 보존·폐기 | NS-U03의 목적별 보존 주기, 재전송 키 수명, 최소 접수 근거, 종료 경계·복구 계획이 필요하다. 승인된 정리 전에 운영 삭제나 자동 폐기를 시작할 수 없다. |

조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10의 미착수 판정을 유지한다. 실사용 계측·FE·인정/집계 worker·운영 정리·운영 DB·배포는 후속이다.

<a id="measurement-intake-precommit-20261215"></a>

## E. 커밋 전 백엔드 재검토

착수 HEAD `0a9464a1f8956b0e441d66d90aa30c100a668f42`, 빈 스테이징과 마흔다섯 번째 묶음 변경을 확인했다. 직전 실행의 검증 입력 337개가 현재 파일과 일치했다. 상위·적용 경로의 `AGENTS.md`와 BE-ARCH-001/002·BE-SEC-001·BE-TX-001~004·BE-QUERY-001·BE-DOC-001, API-SEC-001·API-WRITE-001·API-COMPAT-001, DB-INDEX-001·DB-MIG-001을 다시 대조했다.

- 이전 코드는 확인값과 접수 범위의 HMAC을 Auth 주체에만 결속했다. 격리 PostgreSQL에서 같은 Auth 주체를 다른 AppUser로 연결한 뒤 과거 접수와 옛 문맥의 새 입력으로 각각 202를 재현했다. 잠금 대기 중 연결을 바꾼 신규 접수도 202를 반환했다. 온라인 본문의 기존 읽기 스냅샷에서 얻은 AppUser ID를 Auth 주체와 함께 서명 문맥 및 접수 범위에 결속한다. 잠근 뒤 현재 AppUser를 한 번 다시 조회하고 변경됐으면 `404 RESOURCE_NOT_FOUND`를 반환한다. 동일 AppUser의 새 세션을 통한 기존 접수 확인은 유지한다. 계정·세션 원문은 토큰과 접수 행에 담지 않는다.
- 새 내부 서명 영역은 `analytics.reader-context.v2`이며 독자 범위 확인값도 새 영역을 사용한다. 기존 승인 접수는 종료된 전용 시험 자료에만 있으므로 운영 자료의 변환은 없다. 실제 운영을 시작하기 전 검증 키 수명·버전 교체는 NS-U03에서 확정한다. 읽기 경계는 네트워크 호출 없이 서명한다. 공통 DB의 문장 5초·잠금 2초 기본값과 거래 전체 재시도 최대 1회의 범위를 사용한다.
- 위 재현의 수정 검증 외에 실제 응답 유실 시험을 보강했다. DB 지연 제약으로 첫 커밋을 실패시킨 뒤 같은 입력을 전송하고, PostgreSQL 잠금 대기를 관측한 상태에서 TCP 연결을 끊었다. 잠금 해제 후 저장된 접수를 독립 연결로 확인하고 같은 입력의 `202 duplicate`와 단일 순번을 검사한다.

`precommit-repro-01`은 01:43:30–01:44:23 UTC에 두 계정 연결 시험만 `integrationTest --tests`로 실행해 종료 1이었다. 두 결함의 202와 전체 표본이 없는 제한 실행의 공통 OpenAPI 검사 실패를 기록했다. 저장소 루트에서 포맷 실행 경로를 지정한 한 차례는 Gradle 시작 전에 실패했다. `BE`에서 다시 실행한 `precommit-format-01`은 01:45:41–01:46:01 UTC에 종료 0이었다.

`precommit-full-01`은 C절의 전체 명령을 01:46:07–01:56:46 UTC에 실행해 종료 0이었다. 요청한 아홉 작업을 실제 실행했고 부수 작업 3개는 `UP-TO-DATE`였다. **전체 900개 통과**이며 PostgreSQL 통합 808개, 읽기 통합 204개, STA-003 시험 11개다. 실패·오류·JUnit skip은 모두 0건이다. 계정 연결이 바뀐 두 경우에 404와 무변경을 확인했고 실제 응답 유실에서 커밋된 한 행을 `202 duplicate`로 복구했다. Spring 매핑은 **115/115개**이며 운영 측정은 비활성이다. 실제 HTTP 응답 2,602개를 OpenAPI와 대조하고 위반 반례 132개를 거절했다.

첫 접수는 JDBC `query` 12회와 `update` 2회, 응답 107바이트였다. 새 조회 1회는 잠금 후 현재 Auth 연결을 재확인한다. 접수 조회는 기존 `db_ana_03_4` 인덱스를 사용했다. [실행 계획](../BE/build/reports/measurement-stage7/precommit-full-01/query-plans.json)

01:57:10 UTC 자동 대조가 종료 0으로 완료됐다. 재현과 전체 검사에서 생성한 전용 DB 19개, 관측한 루프백 포트 127개의 리스너, 시험 컨테이너·볼륨을 정리했다. 기존 Supabase 자료의 inode `73614874`를 보존했다. DDL 네 원본·Flyway V1~V4 포장본·OpenAPI는 직전 검증본과 해시가 일치했다. 검증 입력 337개의 목록 SHA-256은 `f64c799dadd4b500fab9462e2b634394e7b9eafc5808469b13f1e314c7fddbf7`이다. `bootJar` SHA-256은 `577759a0597b5137305afb4af455e341de0d2199c73943eef1536331fd8b6aeb`이며 제품 클래스 983개가 컴파일 결과와 바이트 단위로 일치했다. [자동 대조](../BE/build/reports/measurement-stage7/precommit-final-audit.json) · [검증 입력 해시](../BE/build/reports/measurement-stage7/precommit-verified-inputs.sha256)
