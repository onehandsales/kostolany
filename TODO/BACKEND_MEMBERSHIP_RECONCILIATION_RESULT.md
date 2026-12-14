# 서비스7 멤버십 구매 복원·재동기화

<a id="membership-reconciliation-20261214"></a>

## A. 착수와 근거

2026-12-14 KST에 `6546fa33f5cbde1a268788f0c11f9446465383e5`에서 착수했다. 최근 구매 검증·구매 준비·자격 조회의 커밋과 함께 확인했다. 착수 당시 index, 추적 작업과 미추적 작업이 비어 있었다. 이전 인계에 보존했던 별도 `.DS_Store`는 착수 당시 없었다. `BE/build/supabase-stage7`의 inode 73614874를 확인했다. 적용 파일과 상위 디렉터리에서 별도 `AGENTS.md`를 찾지 못했으며 AGENT의 공통·BE·DB·FE 규칙을 적용했다.

- [프로젝트 범위](../AGENT/PROJECT_SCOPE.md) · [서비스 실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md) · [선행 검증과 복원 인계](BACKEND_PURCHASE_VERIFICATION_RESULT.md#purchase-verification-adapter)
- [REQ-MEM-007·010·011](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md) · [API 윤곽](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md) · [MEM-006·007 상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-006)
- [구매·복원 수명, 현재 자격 및 작업 임대](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#purchase-lifecycle) · [DB-MEM-06/09](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md#db-mem-06) · [통합 OpenAPI](../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json) · [추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)

FE의 `MembershipSheet`, `MembershipProvider`, `createMembershipSession`, `types`와 시험에서 닫기 시 세션 폐기, 현재 계정·세대 확인, 같은 계정의 확정값을 대조한 뒤에만 성공을 표시하는 흐름을 확인했다. [보관 분석](<../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>)의 원본 PNG 01~06을 열어 상품 소개·처리·성공 팝업·환영·홈 복귀를 대조했다. 복원 화면과 실제 거래 증거는 캡처에 수록되지 않았다.

2026-12-14 KST에 공식 문서를 열람했다. Apple의 현재 효력 스트림과 미완료·외부 거래 스트림은 관측 용도가 다르며 `AppStore.sync()`는 사용자의 명시적 요청에서 사용한다. [현재 효력](https://developer.apple.com/documentation/storekit/transaction/currententitlements) · [미완료 거래](https://developer.apple.com/documentation/storekit/transaction/unfinished) · [거래 갱신](https://developer.apple.com/documentation/storekit/transaction/updates) · [명시적 동기화](https://developer.apple.com/documentation/storekit/appstore/sync()) · [서버의 구독 상태 조회](https://developer.apple.com/documentation/appstoreserverapi/get-all-subscription-statuses)

Google은 재실행·재연결 때 SDK가 제공한 거래를 조회하고, 서버 측 구매 API로 현재 상태를 검증한 다음 유효한 초기 구독의 서비스 제공을 확인한다. 이 프로젝트의 계정 결속 규칙은 다른 앱 계정의 거래를 자동 연결하지 않는다. [Play Billing SDK](https://developer.android.com/google/play/billing/integrate) · [서버 검증](https://developer.android.com/google/play/billing/backend) · [구독 상태 조회](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptionsv2/get)

## B. 구현과 판단 근거

| 계약과 규칙 | 근거 |
| --- | --- |
| MEM-006 · REQ-MEM-007/010/011 · API-SEC-001/API-WRITE-001 | `MembershipReconciliationController`에서 엄격한 증거 배열을 확인하고 `MembershipReconciliations`에서 로그인 계정으로 정규 지문을 구성한다. DB-MEM-06/09에 부모·항목을 같은 거래로 접수한다. |
| MEM-007 · API-LIST-001/API-COMPAT-001 · BE-QUERY-001 | `ReconciliationResults`의 반복 읽기 스냅샷에서 부모·UUID keyset 페이지·QRY-03을 읽는다. HMAC에 계정·작업·버전·크기·마지막 ID를 결속한다. |
| BE-ARCH-001/002 · BE-SEC-001 | 공급자 adapter에서 증거를 검증한다. 구매·복원은 `VerifiedSubscriptionLedger`의 소유 검사와 DB-MEM-03/04/08을 공유한다. 타인의 키는 귀속 검사에만 사용한다. |
| BE-TX-001~004 | `ReconciliationWorkTransactions`에서 AppUser→MEM-07→구독 UUID 순→부모·항목을 잠근다. 외부 호출은 거래 밖이며 계정 세대와 항목 임대가 모두 유효할 때만 반영한다. 계정 임대 60초, 공급자 단일 호출 전체 10초, 기존 DB 잠금 2초 경계를 사용한다. |
| DB-DOC-001/DB-MIG-001/DB-INDEX-001 · BE-DOC-001 | 기존 통합 DDL 및 Flyway를 재사용한다. API 적용·잠금·실행 계획을 PostgreSQL에서 검증하고 새 Kotlin 선언에 한글 KDoc을 적용한다. |

재전송 지문에는 정렬한 증거 identity만 넣고 원문은 AEAD로 행·용도에 결속한다. 이미 아는 구독을 추가하는 시점은 최초 접수다. 검증한 제출 계열과 기존 구독의 중복 조회를 줄이되 서로 다른 경제 거래의 항목을 보존한다. 검증 이전에 증거가 주장한 소유자를 원본으로 채택하지 않는다. 신규 명령은 202이며 항목이 0개면 즉시 complete가 된다. 종결된 명령의 재전송은 200으로 당시 영속 결과와 현재 자격을 읽는다.

부모 상태는 자식의 합산이며 변경 버전만 저장한다. 양 스토어 작업을 하나의 큰 거래로 묶으면 일시 장애가 다른 항목의 성공까지 되돌릴 수 있어 항목 단위 확정을 사용했다. 성공 시 경제 거래·구독 항목·현재 자격 버전·결과 버전을 한 거래에 기록한다. 이미 제공한 Google 초기 구독만 기존 acknowledge 작업에 연결하며 MEM-004에서 검증한 임대·전체 호출 제한을 재사용한다. 열려 있던 FE 화면은 서버의 검증 사실 수명과 별개다.

확인한 Google 조회 종료는 현재 유효하던 구독을 지우는 판단으로 사용할 수 없다. 복원 항목의 조회 종료 이유만 표시하며, 다른 항목의 확정이나 기존 검증 기간은 유지한다. 일반 공급자 장애는 미확정 항목의 재시도 시각을 반영한다. 현재 혜택은 MEM-002와 같은 기준을 다시 평가한다.

## C. 격리 검증

검증 산출물은 `BE/build/reports/membership-reconciliation-stage7`에 보관한다. Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker 28.5.1과 Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`을 사용한다. PostgreSQL은 `docker.io/library/postgres:17.12-bookworm` 고정 digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`의 전용 컨테이너다. PGDATA는 컨테이너 전용 볼륨의 `/var/lib/postgresql/data`, Spring·JWKS·공급자 대역과 DB는 루프백 임시 포트다.

집중 검증은 `BE/`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon formatApply koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest' --rerun`으로 진행했다. 다음은 개별 실행의 UTC 기록이다.

| 실행 | 시각 UTC | 종료 코드 | 결과와 원인 |
| --- | --- | ---: | --- |
| `focus-01` | 01:30:12.327~01:32:35.612 | 1 | 새 복원 통합 3개와 스키마 검사 통과. 기존 비용 계측의 SQL 필터가 현재 자격의 복원 집계 SQL까지 중복 포착해 구매 준비 응답 503을 유발했다. 계측을 미확정 구매 차단 SQL에 정확히 결속했다. |
| `focus-02` | 01:33:56.244~01:34:42.192 | 1 | 새 경합 시험에서 UUID 전용 카운터에 공급자 주문 문자열을 전달한 컴파일 오류. 주문 열을 실제 문자열 JDBC 파라미터로 조회하도록 수정했다. |
| `focus-03` | 01:35:00.806~01:37:21.618 | 0 | 읽기 통합 95개, 신규 복원 8개, OpenAPI HTTP 표본 839개와 위반 반례 51개. AppUser 실제 잠금 대기, 늦은 작업 결과 폐기, TCP RST 뒤 복구, 지연 제약으로 인한 적용 커밋 실패, 결과 스냅샷과 Google 확인 통지 재조회를 검증했다. |
| `focus-04-repro` | 01:37:48.818~01:39:51.383 | 1 | 읽기 96개 중 추가한 철회 반례 1개가 재현됐다. 동일 거래의 최신 Apple 서명으로 철회를 기록한 뒤 오래된 제출 서명이 주문을 다시 써서 철회 시각이 지워졌다. 제출 증거는 최초 거래를 추가하거나 기존 canonical 거래를 확인하고, 기록 갱신은 최신 공급자 검증에 맡기도록 수정했다. |
| `format-01` | 01:40:06.766~01:40:29.825 | 0 | 철회 수정 및 호출량·인증 시험의 포맷 적용. |
| `full-01` | 01:40:29.889~01:48:51.666 | 1 | PostgreSQL 통합 701개 중 호출 제한 시험 1개 실패. API는 정확한 429와 `Retry-After`를 반환했다. 공용 시험 함수가 이 헤더의 부재를 일괄 가정한 문제를 확인해, 필요한 사례에서 계약의 값을 명시하도록 수정했다. 철회 회귀·나머지 통합과 migration·schema comment는 통과했다. |
| `full-02` | 01:49:02.950~01:57:22.050 | 0 | 전체 합격. 실행 전후 검증 입력 해시가 일치했다. |

`BE/`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon --continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun`을 실행했다. 필수 검사는 모두 실행했다. 실행 가능 태스크 16개 중 10개 실행, `compileKotlin`, `prepareMigrations`, `processResources`, `resolveMainClassName`, `jar`, `processTestResources` 6개는 `UP-TO-DATE`였다. Gradle의 설정 검사 `SKIPPED` 및 Java 태스크 `NO-SOURCE`는 JUnit 결과에 포함하지 않았다.

- JUnit 787개 통과. 단위 76개, KDoc 2개, 아키텍처 3개, PostgreSQL 통합 701개, migration 4개, schema comment 1개다. 신규 복원 10개와 직전 MEM-004·005 12개를 포함한다. 실패·오류·JUnit skip은 각각 0건이다.
- 기존 93개를 포함한 Spring 제품 경로 95개의 매핑을 확인했다. 실제 HTTP OpenAPI 표본 863개 대조와 위반 반례 51개 거절을 확인했다. 신규 반례는 필수·타입·판별 상태·타인 또는 증거 필드 노출 가능성을 검사한다.
- 저장소 루트의 `python3 BE/build/reports/membership-reconciliation-stage7/audit.py full-02`가 01:57:38.276 UTC 종료 0으로 확인됐다. `bootJar` SHA-256은 `4863a1dbefeb38d782a9951cdf2f2a73bfb2b8e49aeccabc792e8dddf8b8393d`이며 제품 클래스 743개가 컴파일 결과와 바이트 일치했다. 입력 277개의 `verified-inputs.sha256` SHA-256은 `62636b027f5b8f0de42c73d13eef8a0a39a2058647efa5609eed30a0e50c4f2a`다. 원본 DDL·Flyway V1~V4·OpenAPI는 직전 기준 해시와 일치한다. `final-audit.json`과 `full-02/query-plans.json`에서 값을 재조회할 수 있다.
- 최종 전체 실행 전용 PostgreSQL 18개 및 앞선 실패 재현·집중 실행 21개의 시작과 종료 기록을 대조했다. 이번 전용 컨테이너·볼륨과 루프백 포트 153개의 리스너가 모두 종료됐다. 기존 `BE/build/supabase-stage7`을 보존했다.

### 복원 요청·조회 비용

실제 읽기 통합에서 활성 작업 후보 121개를 구성했다. 그중 20개는 제출 증거, 101개는 전용 DB에 저장한 합성 기존 구독이다. 공급자 작업을 실행하지 않고 조회 비용만 측정한 구독 자료다. 첫 최대 페이지 100건, 다음 페이지 21건과 두 페이지에 중복이 없음을 확인했다. 실행 역할은 `foundation_runtime`, DB는 `kostolany_integration_stage7`이며 서버에서 PostgreSQL 17.12·UTF8을 확인했다. 시험은 상품 읽기 허용, `app` 생성과 `auth` 사용 차단을 함께 검증했다.

| 실제 요청 | JDBC 읽기 | JDBC 쓰기 | 배치 | 공급자 호출 | UTF-8 응답 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 신규 접수 202 | 14 | 3 | 1 | 0 | 3,888 B |
| 동일 입력 역순 replay 202 | 12 | 0 | 0 | 0 | 3,888 B |
| 결과 1건 200 | 8 | 0 | 0 | 0 | 933 B |
| 기본 결과 20건 200 | 8 | 0 | 0 | 0 | 3,888 B |
| 최대 결과 100건 200 | 8 | 0 | 0 | 0 | 16,099 B |

페이지 쿼리는 `db_mem_09_6`에서 해당 명령의 121행을 읽고 UUID로 정렬해 101행을 반환했다. 버퍼 hit 94, 실행 노드 0.115ms였다. due 쿼리는 전체 121행이 기한에 도달한 자료에서 순차 스캔과 `db_mem_07_8` 계정 조회를 사용해 24개만 골랐다. 버퍼 hit 252, 실행 노드 0.198ms였다. 기존 due 인덱스 `db_mem_09_ix_1`이 있는 상태에서 이 소규모 분포에서는 순차 스캔을 선택했다. 조회 횟수와 페이지·배치 비용을 근거로 기존 인덱스를 유지했다. 운영 후보 분포와 부하는 실제 연동 단계의 검증 범위에 남긴다.

<a id="membership-reconciliation-adapter"></a>

## D. FE·공급자 인계

- 복원 증거는 수집 당시의 계정과 함께 보관한다. 계정 전환 뒤 이전 결과를 버리고 알 수 없는 응답은 같은 operationId 또는 MEM-007로 확인한다.
- 20개 이하 단위로 각각 다른 명령을 사용한다. 모든 배치와 모든 페이지의 결과를 확인해 일부 성공·미확정·거절을 구별한다. `CURSOR_STALE`이면 해당 명령을 첫 페이지부터 조회한다. 과거 완료와 현재 권한을 따로 표시한다.
- Apple의 강제 동기화는 사용자 명시 요청에서만 연결하고 서버가 권한 제공을 확인한 뒤 기기에서 finish한다. 현재 표시·계정 전환·재설치 검증과 실제 상점·기기 연결은 후속에 둔다.
- MEM-008·009는 기존 거래 유일 키, 계정의 요청 세대와 공급자 검증을 재사용한다. 공급자 inbox 원본과 복원 명령은 별개이며, 공급자별 인증·누락 복구·역순 이벤트의 수렴은 다음 묶음에서 검증한다. [공급자 통지 수신과 재검증 결과](BACKEND_MEMBERSHIP_PROVIDER_EVENTS_RESULT.md#membership-provider-events-20261214)에서 후속 실행을 확인할 수 있다.
- 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10 미착수를 유지한다.

<a id="membership-reconciliation-precommit-20261214"></a>

## E. 커밋 전 백엔드 규칙 재검토

실제 HEAD `6546fa33f5cbde1a268788f0c11f9446465383e5`와 빈 index, 이번 묶음의 수정 및 미추적 파일을 확인했다. 원본 DDL·Flyway·OpenAPI·FE 및 기존 Supabase 자료를 보존했다. 아래 추가 실행은 C절과 같은 Corretto·Gradle·로컬 Unix socket과 고정 PostgreSQL 이미지 및 루프백 대역을 사용했다.

| 계약·규칙 | 수정 전 재현 | 보완 및 회귀 |
| --- | --- | --- |
| MEM-007 오류 계약 · API-COMPAT-001 | 런타임 DB 역할의 항목 조회 권한을 전용 DB에서 잠시 거두자 503의 코드가 `WRITE_RETRY_REQUIRED`였다. | 기존 멤버십 읽기의 장애 변환을 공유해 503 `MEMBERSHIP_UNAVAILABLE`과 `later`를 반환한다. 권한 복구 뒤 본인 결과 조회와 공급자 무호출을 다시 확인한다. |
| 안전 정수와 작업 임대 · BE-TX-002/003 · BE-QUERY-001 | 버전 상한에 도달한 부모의 오래된 항목 24개가 계속 후보를 차지해 다른 계정의 정상 항목이 처리되지 않았다. | 같은 계정·부모·항목 잠금 아래 기한과 임대만 비우고 `VERSION_EXHAUSTED`를 기록한다. 상한 버전·미확정 상태·암호문을 보존하며 다음 후보가 처리되도록 검증한다. |
| §5 재확인 예산 · BE-TX-002/004 | 장기 미확정과 누적 실패에서 안전한 경보가 생성되지 않았다. | 새 실패 구간은 1회에서 시작하며 기존 작업 횟수 열에 기록한다. 연속 실패 10회 또는 접수 후 한 시간 동안 미확정이면 작업 ID·횟수·시각 차이·오류 코드만 WARN으로 남긴다. 재시도는 기존 지연과 `Retry-After`를 사용하고 미확정 상태를 보존한다. 정상적으로 받은 공급자 pending은 장기 미확정 경보만 적용한다. |

`precommit-repro-01`은 02:04:38.185~02:06:36.736 UTC 종료 1이다. 실제 HTTP·PostgreSQL 읽기 통합 100개 중 위 세 반례가 실패했다. `BE/`에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon formatApply integrationTest --tests '*ReadingApiIntegrationTest' --rerun`으로 실행했다.


`precommit-focus-01`은 02:07:18.850~02:09:41.903 UTC 종료 0이다. `formatApply koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest' --rerun`을 실행했다. 실제 읽기 통합 100개 중 복원 13개, 한글 문서·아키텍처 5개, 실제 HTTP OpenAPI 표본 877개와 위반 반례 51개를 검증했다. 공급자 호출 전 버전 상한 보류, 다른 계정 후보 진행, 연속 실패 10회·미확정 61분의 비밀 없는 WARN, DB 장애 해소 뒤 본인 결과 복구를 실제 시험에서 확인했다.

`precommit-full-01`은 C절의 전체 명령으로 02:09:42.017~02:18:18.116 UTC 실행해 종료 0을 확인했다. 실행 전후 검증 입력이 일치했다. Gradle 실행 가능 태스크 16개 중 필수 게이트와 `bootJar`를 포함해 10개를 실행했다. `compileKotlin`, `prepareMigrations`, `processResources`, `jar`, `compileTestKotlin`, `processTestResources` 6개는 `UP-TO-DATE`였다.

- JUnit 790개 통과. PostgreSQL 통합은 704개이며 신규 복원 13개와 기존 구매 검증 12개를 포함한다. 실패·오류·JUnit skip은 각각 0건이다. 제품 매핑 95개를 확인하고, 실제 HTTP 표본 877개를 기존 OpenAPI와 대조해 위반 반례 51개를 거절했다.
- 저장소 루트의 `python3 BE/build/reports/membership-reconciliation-stage7/precommit-audit.py precommit-full-01`은 02:18:34.306 UTC 종료 0이다. `precommit-final-audit.json`에 결과를 보관했다. `bootJar` SHA-256 `e82be79f29c558ac5dd892d6812196b8c32cde88c70b9a2f89f5084040da5b45`의 제품 클래스 743개가 컴파일 결과와 일치했다. 277개 검증 입력 목록 `precommit-verified-inputs.sha256`의 SHA-256은 `35be8e8dd0a61ae470200e36f67da93fbbaccef0441f9baa02afbb7eff98eb34`이며 원본 DDL·Flyway V1~V4·OpenAPI 해시는 C절과 같았다.
- 재현·집중·최종 전체의 전용 PostgreSQL 1·1·18개는 시작과 종료 기록이 일치했다. 이전 검증을 포함한 루프백 포트 217개에 남은 리스너가 없으며 전용 컨테이너와 볼륨을 정리했다. 기존 `BE/build/supabase-stage7`은 보존했다.
