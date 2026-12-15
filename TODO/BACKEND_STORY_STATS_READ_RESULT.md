# 작성자 월간·누적 글 통계 조회와 집계 스냅샷 검증

<a id="story-stats-read-20261215"></a>

## A. 착수와 계약 근거

서비스7 마흔네 번째 묶음의 착수 HEAD는 `cb22359dd90da0fe7835e3cb1bb0c2809477c731` (`feat: add digest issue read APIs`)였다. 최근 커밋은 `cb22359`, `9c89a67`, `8f2854f`, `a52d84f`, `ecebf3b` 순이었다. `main`은 `origin/main`보다 46개 앞섰고 스테이징·미커밋·미추적 변경은 없었다. 상위 및 적용 경로의 `AGENTS.md`를 확인하고 COMMON·BACKEND_AGENT·DB_AGENT·FRONT_AGENT 규칙을 대조했다. 편집 전에 대상 파일의 상태를 확인했다. 112/115개 경로와 검사 880개는 직전 묶음의 실행 근거다. [Digest 커밋 전 재검토](BACKEND_DIGEST_RESULT.md#digest-reads-precommit-20261215)

- REQ-STATS-001·002, STA-001·002, QRY-05의 소유 글·UTC 기간·정렬·0과 미집계·완료 근거를 확인했다. 입력의 계정은 JWT에서 매핑한 활성 AppUser이며 현재 원본에 있는 본인 발행 `written` Public/Unlisted만 대상이다. [기능 요구](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) · [QRY-05](../AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md#qry-05) · [상세 API](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#api-sta-001)
- 보관 Medium의 Profile 진입, UTC Monthly와 날짜 선택, Lifetime의 Latest 및 글별 Views/Reads 네 원본을 열었다. 표시 수치와 Updated daily는 화면 관찰이다. 현재 FE의 `statsValidation`은 월별 일자 전체, 쌍으로 비는 수치, 완료일 합계, 총 글 정렬과 전체 최초 발행 시각을 검사한다. `useStoryStats`와 시험은 독립 재시도 및 월·정렬·계정·새 발행 이후 늦은 응답 처리를 확인한다. [보관 화면](../medium/flows/Profile/Story%20stats/ANALYSIS.md) · [FE 데이터 검사](../FE/src/features/story-stats/statsValidation.ts) · [FE 세대 시험](../FE/src/features/story-stats/useStoryStats.test.tsx)
- 읽기는 기존 DB-ANA-01·02·05·07을 사용한다. 측정 입력, 인정·집계 수행, 수집·보존 운영 정책은 NS-U02·03의 후속이다. [DB 원본](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md#db-ana-01) · [조건부 계약](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md#5-ns-u02--입력-범위와-집계-완료의-분리)

## B. 구현과 규칙 대응

| 계약 | 적용과 확인 |
| --- | --- |
| BE-ARCH-001/002 · BE-SEC-001 · API-SEC-001 | analytics의 얇은 Controller가 공통 인증·GET 본문·query·캐시 정책을 적용한다. 조회 거래 안에서 계정을 다시 확인하고 공통 계정당 분당 조회 예산을 사용한다. 동일 요청의 DB 재시도는 예산을 한 번만 차감한다. |
| BE-TX-001·003 · API-LIST-001 | 요청 단위 읽기 전용 `REPEATABLE READ`로 현재 소유권과 보고서·집계 셀을 확인한다. 누적 커서의 계정·정렬·limit·보고서 ID·마지막 수치·발행 시각·글 ID·기한에 목적이 분리된 서명을 적용한다. 이어 읽을 때 처음 15분과 대체 세대의 종료 시각 중 이른 기한을 적용한다. |
| BE-QUERY-001 · DB-INDEX-001 | 월간은 요청 월에 해당하는 최대 31일의 필요한 셀을 DB에서 대조한다. 누적은 전체 세대의 완료·합계를 DB에서 검증하고 정렬에 필요한 키까지 일치하는 최대 `limit+1`행을 선택한다. 기존 조회 인덱스와 실제 실행 계획을 기록한다. |
| API-COMPAT-001 · BE-DOC-001 · DB-MIG-001 | UTC 날짜·paired null·JSON 안전 정수·커서와 오류를 OpenAPI HTTP 표본에 연결했다. Kotlin 선언에 한글 KDoc을 적용한다. 기존 DDL·Flyway V1~V4를 재사용한다. |

- 최신 보고서에서는 ANA05의 글 ID·당시 revision·발행 시각·공개 범위와 DB-CNT-03 현재 원본의 양쪽 집합을 직접 비교한다. 저장 hash의 바이트 구성 규약은 이번 읽기에서 새로 정의하지 않았다. 읽기 전용 교차 모듈 projection의 책임은 analytics에 있으며 콘텐츠 원본을 수정하거나 모듈 내부 저장소를 호출하지 않는다. 콘텐츠 소유 범위가 바뀌면 이 projection과 통합 시험을 함께 검토한다.
- 월간은 `period.asOf`에 요청 시각과 현재 UTC 날짜를 적용하고 `calculatedAsOf`에는 공개된 보고서의 계산 시각을 사용한다. 선언된 완료 셀 외에 작성자와 결속된 봉인 cut, 조회 날짜의 수집 범위, 모든 대상 글의 완료 셀을 확인한다. `app.story-stats.story-day-policy-versions`는 확인된 글·검증 독자·일 단위 중복 범위에 대한 읽기 허용 설정이며 기본 목록은 비어 있다. 테스트 값은 격리 시험에서만 주입한다. 보고서가 없으면 unavailable·일별 null이다. 월간 완료 합계나 누적 글의 합계가 안전 정수 상한을 넘으면 `STATS_UNAVAILABLE`을 반환한다.
- 누적은 전체 manifest·필요 셀·실제 셀·유효한 수집 범위가 일치할 때 동일 세대의 제목·시각·지표를 제공한다. 고정 세대의 후속 요청은 현재 소유권을 점검한다. 새 발행으로 집합이 달라지면 새 조회는 최신 집계의 준비를 기다리며, 기존 커서는 자기 세대의 기준 시각을 유지한다.
- 상세 계약은 확인된 글 0건에 200을 요구하고 OpenAPI는 빈 결과에도 UUIDv4 `snapshotId`를 요구한다. 저장된 빈 보고서가 있으면 그 ID를 사용한다. 해당 보고서가 없을 때에는 읽기 스냅샷으로 확인한 빈 결과에 응답용 UUIDv4를 부여한다. 이 ID는 발행된 보고서가 아니며 다음 커서나 저장 레코드를 생성하지 않는다.

## C. 실행 환경과 검증

Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1을 사용한다. 확인한 Unix 소켓은 `unix:///Users/jaegeunsong/.docker/run/docker.sock`이며 `docker.io/library/postgres:17.12-bookworm`의 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. 전용 DB `kostolany_integration_stage7`과 Spring·Auth/JWKS는 루프백 임시 포트에 연결한다. 데이터는 컨테이너 내부 `/var/lib/postgresql/data`에 두고 시험이 생성한 자원을 정리한다. 기존 `BE/build/supabase-stage7`은 보존한다.

`BE/build/reports/story-stats-stage7`에 명령·UTC 시각·종료 코드·JUnit·입력 해시를 보존한다. `BE`에서 Corretto의 `JAVA_HOME`, 승인한 `DOCKER_HOST`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 적용해 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행한다.

| 실행 | UTC | 종료 | 확인 |
| --- | --- | ---: | --- |
| `format-01` · `formatApply` | 00:27:36–00:27:58 | 0 | 신규 Kotlin과 통합 시험 포맷 적용 |
| `focus-01` · `--continue formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest'` | 00:27:58–00:28:28 | 1 | 새 누적 쿼리의 JDBC 오버로드가 `RowCallbackHandler`로 선택되어 컴파일에 실패했다. `ResultSetExtractor`를 명시해 수정했다. |
| `focus-02` · 같은 집중 명령 | 00:29:10–00:32:43 | 0 | 읽기 HTTP 및 PostgreSQL 192개와 한글 문서·아키텍처 각 검사를 통과했다. |
| `regression-before` · 두 통계 메서드만 `integrationTest --tests`로 지정 | 00:33:20–00:34:07 | 1 | 빈 보고서에서 계산 이후 날짜가 완료 0이었다. 고정 revision과 다른 사본 제목도 HTTP 200이었다. 공통 `AfterAll`의 기존 경로 표본이 빠졌다는 추가 실패는 두 메서드만 선택한 결과다. |
| `full-01` · 아래 전체 명령 | 00:34:41–00:34:59 | 143 | 월간의 명시적 빈 `month`에 공통 값 getter를 적용하면 `INVALID_MONTH`가 일반 query 오류로 바뀌는 것을 확인했다. 전용 DB 시작 전에 이 실행의 Gradle만 종료하고 월간 필드 오류 경로를 복구했다. |
| `full-02` · 아래 전체 명령 | 00:35:09–00:43:39 | 0 | 앞서 재현한 두 결함과 월 필드 오류를 포함해 요청한 아홉 작업을 실제 실행했다. |
| `audit.py full-02` | 00:43:54 완료 | 0 | 시험 수·OpenAPI·실행 계획·입력 해시·부트 JAR·전용 자원 종료를 대조했다. |

전체 명령은 `--continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`이다.

별도 재검토의 두 재현에 따라 공개 기간의 끝을 계산 시각의 UTC 다음 날과 대조하고, 제목 사본을 해당 불변 revision 제목과 비교한다. 잘못된 세대에서 월간 값은 미집계로 유지하고 누적은 `STATS_NOT_READY`로 처리한다. 두 경우의 최종 HTTP 재검증이 통과했다.

**전체 888개 통과, 제품 API 114/115개.** PostgreSQL 통합 796개, 단위·일반 82개, 한글 문서 2개, 아키텍처 3개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 0건이다. 보조 Gradle 작업 4개는 `UP-TO-DATE`였다. Kotlin 구성 확인의 `SKIPPED`와 Java `NO-SOURCE`는 JUnit 건너뜀과 구분한다. 읽기 통합 192개에 통계 시험 8개가 포함됐다. Spring의 실제 매핑에서 기존 112개와 새 두 GET의 등록을 확인했다. 실제 읽기 HTTP 응답 2,430개를 OpenAPI와 대조했고 위반 반례 124개를 거절했다.

- 월간은 로그인·본인 범위, UTC 자정·윤년·월말, 무보고서·일부 집계·완료 0, 미확인 정책·짧은 수집 구간·미봉인과 안전 정수 초과를 확인했다. 누적은 작성 글 0건·미집계·DB 장애, 전체 최초 발행일과 세 정렬의 동률, 새 세대 이전의 커서 유지, 계정·정렬·limit·변조·만료, 소유권 철회를 확인했다.
- 집계 조회 뒤 첫 요청을 latch로 멈추고 다른 DB 연결에서 새 글 데이터를 커밋했다. 진행 중 응답은 읽기 시작 때의 완결 세대를 반환했고 새 조회는 `STATS_NOT_READY`였다. 기한 내 시작해 기한이 지난 응답도 반환 직전에 거절했다. 응답의 공통 인증·요청 ID·`no-store`와 DB 권한 회수 시 `STATS_UNAVAILABLE`을 대조했다.
- 101개 글 합성 자료에서 월간과 누적 최대 페이지는 각각 JDBC 조회 4회·쓰기 0회였다. 응답은 1,722·15,492바이트였다. `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`에서 세대·cut은 `db_ana_02_ix_1`·`ix_ana_07_author_cut`, 현재 글 범위는 `db_cnt_03_ix_1`, 날짜·누적 셀은 `db_ana_01_ix_1`과 ANA05 인덱스를 사용했다. 누적은 매 페이지에서 고정 세대 셀의 무결성과 수치 합계를 검증하므로 계획 비용에는 그 세대 전체 계산이 포함된다. 구조·인덱스 변경 없이 측정했으며 운영 부하를 판단할 정도의 자료는 아니다. [실행 계획](../BE/build/reports/story-stats-stage7/full-02/query-plans.json)

검증 입력 332개의 목록 SHA-256은 `14c0ecf60170f1046677189675ac4134043b96dbcbfe892d8ad1371268b6d5eb`이다. `bootJar` SHA-256 `cf06e82dfe53dedf5e1ed6c0a8732b809e96cb863c4175b12d8c6809dc888731`의 제품 클래스 963개가 컴파일 결과와 바이트 단위로 일치했다. DDL 네 원본과 Flyway V1~V4 포장본, OpenAPI의 해시가 Digest 검증본과 일치했다. [자동 대조](../BE/build/reports/story-stats-stage7/final-audit.json) · [검증 입력 해시](../BE/build/reports/story-stats-stage7/verified-inputs.sha256)

전용 DB에서 17.12·UTF8과 부트스트랩 역할 `fixture_admin`을 확인했다. 제품 요청은 권한을 제한한 `foundation_runtime`을 사용했다. 집중·재현·전체 검사가 생성한 DB 20개를 종료했고 확인한 루프백 임시 포트 204개와 전용 컨테이너·볼륨이 남지 않았다. 기존 Supabase 경로의 inode `73614874`와 직전 Digest 검증 이력을 보존했다. 최종 HEAD는 `cb22359`이며 스테이징은 비어 있다.

## D. FE와 운영 인계

- 월간과 누적은 독립 요청으로 관리한다. 월을 바꾸면 선택 날짜를 초기화하고 새 기간의 `period.asOf`와 `aggregation.calculatedAsOf`를 별개로 보존한다. 완료되지 않은 날짜는 미집계로 표시한다. 기존 상세·월간 오류의 재시도는 서로 간섭하지 않는다.
- 누적은 계정·정렬·limit·`snapshotId`·`asOf`·전체 `firstPublishedAt`이 같은 모든 페이지를 수신하고 중복 ID와 전체 정렬을 검증한 뒤 기존 FE 원본에 반영한다. 도중 실패는 조회 오류로 유지하고 만료(`STATS_SNAPSHOT_EXPIRED`) 뒤에는 새 첫 페이지에서 다시 시작한다. 화면·월·정렬·계정의 요청 세대 또는 발행 원본이 바뀌면 늦은 응답을 폐기한다. [기존 FE 검증](../FE/src/features/story-stats/statsValidation.ts)
- STA-003과 독자 식별·인정 정책·집계 worker·수집기 단절 판정·운영 보존, Supabase·FE·기기 연결은 후속이다. 합성 셀과 봉인 자료의 성공은 운영 집계의 증명이 아니다. 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10의 미착수 상태를 유지한다.

<a id="story-stats-read-precommit-20261215"></a>

## E. 커밋 전 백엔드 재검토

착수 HEAD `cb22359dd90da0fe7835e3cb1bb0c2809477c731`, 빈 스테이징과 마흔네 번째 묶음의 변경만 확인했다. 직전 실행의 입력 332개를 대조하고 BE-ARCH-001/002·보호 경로 BE-SEC-001·읽기 정합성 BE-TX-001·조회 비용 BE-QUERY-001·문서 BE-DOC-001·API-SEC/LIST/COMPAT·DB-INDEX/MIG를 다시 확인했다. 상위와 적용 경로에 별도 `AGENTS.md`가 없었고 대상 파일 편집 전에 상태를 재확인했다.

**발견과 수정.** ANA05 최초 발행 시각이 ANA02 계산 기준 시각과 같은 글은 해당 세대의 읽기·조회 인정 가능 시간이 없다. 기존 SQL은 봉인 근거와 완료 표시가 있을 때 이 글의 양수 셀을 월간과 누적에 모두 포함했다. 두 쿼리에서 그 경계의 Views와 Reads가 모두 0일 때에만 완료 셀로 인정한다. 문제가 있는 월간 날짜는 paired null을 반환하고 앞선 완료 날짜는 합계에 유지한다. 누적은 `503 STATS_NOT_READY`로 보고한다. 최초 발행 시각의 검증된 0은 수집 범위가 그 시각과 정확히 일치해도 그대로 제공한다. 기존 승인 정책·역할·커서 결속과 읽기 전용 트랜잭션을 사용한다.

`precommit-repro-01`은 같은 격리 환경에서 `integrationTest --tests '*ReadingApiIntegrationTest.storyStatsRejectsPositiveCountsAtFirstPublicationCut'`을 00:47:17–00:48:05 UTC에 실행해 종료 1이었다. 월간에서 계산일이 완료 날짜로 들어갔고 누적은 예상 503 대신 200을 반환했다. 단일 메서드 실행 때문에 공통 OpenAPI 대조에 기존 경로 표본이 빠졌다는 추가 실패도 있었다. Gradle 명령·DB 종료 이력은 `BE/build/reports/story-stats-stage7/precommit-repro-01`에 보존했다.

`precommit-full-01`은 00:48:43–00:56:47 UTC에 C절의 전체 명령으로 실행해 종료 0이었다. 요청한 아홉 작업을 실행했고 부수 Gradle 작업 3개가 `UP-TO-DATE`였다. PostgreSQL 17.12·UTF8, Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1과 같은 Unix 소켓·고정 이미지를 사용했다. **전체 889개 통과**이며 PostgreSQL 통합 797개, 읽기 193개, 통계 9개다. 실패·오류·JUnit skip은 모두 0건이다. 두 신규 GET과 기존 112개를 실제 등록에서 확인해 제품 API **114/115개**로 기록했다. 실제 HTTP 응답 2,437개를 OpenAPI와 대조하고 위반 반례 124개를 거절했다.

101개 글의 월간·누적 최대 페이지는 각각 JDBC 조회 4회·쓰기 0회였으며 응답은 1,722·15,492바이트다. 동일 격리 자료로 세대·소유자 범위·월간·누적의 실제 계획을 다시 기록했다. 합성 자료의 쿼리 결과를 운영 수집과 부하 검증과 구분한다. [실행 계획](../BE/build/reports/story-stats-stage7/precommit-full-01/query-plans.json)

00:57:00 UTC 자동 대조가 종료 0으로 완료됐다. 재현과 전체 검사에서 생성한 전용 DB 19개를 종료했다. 관측한 루프백 임시 포트 127개의 리스너와 시험 컨테이너·볼륨을 모두 정리했고 기존 Supabase 자료 경로의 inode `73614874`를 보존했다. DDL 원본 네 개, Flyway V1~V4 포장본, OpenAPI가 이전 해시와 일치했다. 검증 입력 332개의 목록 SHA-256은 `5b7656983c018ea1fedaa4adb8001b15e6640502c6bffa3a0c5d7abe56b5e69c`다. 새 `bootJar` SHA-256은 `7c2d52dd76cace54a370174b54e0cb1bbb847346b32afb898a9523dda7de46bf`이며 제품 클래스 963개가 컴파일 결과와 바이트 단위로 일치했다. [자동 대조](../BE/build/reports/story-stats-stage7/precommit-final-audit.json) · [검증 입력 해시](../BE/build/reports/story-stats-stage7/precommit-verified-inputs.sha256)

후속 STA-003의 조건부 관찰 접수와 운영 선행 조건은 별도 기록에서 이어진다. [STA-003 구현과 격리 검증](BACKEND_MEASUREMENT_INTAKE_RESULT.md#measurement-intake-20261215)
