# 서비스7 서른네 번째 묶음 멤버십 구매 검증

<a id="purchase-verification-20261214"></a>

## A. 착수와 계약

착수 HEAD `fe0035f851f129f1c7857b218bbfb9b0cc1dd7c1` (`feat: add membership purchase preparation API`). 직전 커밋 `038e78e`, `1b518b5`, `8736c79`를 대조했다. 스테이징과 추적 작업 트리는 비어 있었고 루트의 별도 미추적 `.DS_Store`를 보존했다. 적용 경로와 상위 디렉터리에서 `AGENTS.md`는 발견되지 않았다. 91/115개·765개 통과는 [MEM-003 커밋 전 재검토](BACKEND_PURCHASE_PREPARATION_RESULT.md#purchase-preparation-precommit-20261213)의 실행 결과다.

[프로젝트 범위](../AGENT/PROJECT_SCOPE.md#reproduction-baseline-20261202) · [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md) · [REQ-MEM-003~008·010](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md) · [API 윤곽](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md) · [MEM-004·005 상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-004) · [구매 수명·현재 자격·잠금·보존](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#purchase-lifecycle) · [DTO·오류](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md) · [DB-MEM-01/02/03/04/07/08](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) · [공급자 선택](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md) · [통합 OpenAPI](../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json) · [추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)

보관 Medium에서 구매 진행 중 시트, 성공 팝업, 환영 화면의 순서를 대조했다. 캡처의 성공 문구와 월 표시 가격은 화면 관찰값이다. 실제 청구·서명·재시도·현재 가격은 이 캡처에 나타나지 않는다. 현재 FE의 시트는 닫기·주기 변경 시 응답의 세대를 무효화하고, 공급 source와 계정 변경 시 provider 경계를 다시 잡는다. mock은 현재 요청과 새 구매 확인의 ID 일치를 비교한다. 실제 연결에서는 HTTP 요청 ID와 최초 경제 거래 확인의 canonical ID를 구분한다. [보관 플로우](<../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>) · [FE 시트](../FE/src/features/membership/MembershipSheet.tsx) · [계정](../FE/src/features/membership/MembershipProvider.tsx) · [시도](../FE/src/features/membership/createMembershipSession.ts) · [시도 시험](../FE/src/features/membership/createMembershipSession.test.ts)

2026-12-14 공급자 문서 열람에서 Apple의 서명 검증, 고정 환경과 bundle, 서버 인증을 적용한 최신 상태와 갱신 정보, Google의 package별 v2 조회와 Android Publisher OAuth·현재 acknowledge 상태를 확인했다. Apple Java Server Library 5.2.0을 고정하고 정상 ES256·PKIX 체인을 사용했다. 운영 원점의 revocation 확인과 시험 루프백의 합성 신뢰 루트를 구분한다. Google의 변동 가능한 lineItems와 deferred 교체를 분리했다. 공식 문서 확인과 실제 스토어 호출은 별개의 근거다. [Apple Java 서버 라이브러리](https://github.com/apple/app-store-server-library-java) · [Apple 현재 구독 상태](https://developer.apple.com/documentation/appstoreserverapi/get-all-subscription-statuses) · [Google 구독 v2](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptionsv2) · [Google 교체 수명](https://developer.android.com/google/play/billing/subscriptions#deferred) · [Google acknowledge](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptions/acknowledge)

## B. 제품 경로와 불변식

- MEM-004는 초기화된 본인 구매 의도를 찾아 Apple·Google 판별형을 검사한다. 타인과 없는 요청은 동일 404다. Apple의 최초 identity는 검증된 JWS의 거래 ID이며 Google token은 검증 대기로 접수한다. 본인 의도의 최초 증거·요청 세대를 같은 거래에 넣고 202를 반환한다. 동일 identity는 기존 원문과 진행 상태를 보존하며 다른 identity는 409다. 증거는 환경 키를 키 ID로 선택한 AES-256-GCM으로 암호화하고 ID·용도를 인증 데이터에 결속한다. 공급자·앱·환경·용도별 HMAC 검색 키는 암호화 키와 별도다.
- 작업은 AppUser → MEM-07 → 구독 UUID 순 → 구매 의도 순으로 잠근다. 짧은 거래에서 UUID 임대와 claim 세대를 커밋한 뒤 외부 공급자를 호출하고, 별도 트랜잭션에서 두 값을 다시 검사한다. 최신 요청 세대가 다르면 오래된 결과는 적용하지 않고 다시 조회한다. 확정 거절과 일시적 미확정을 분리하고, 미확정에는 기존 DB work 열과 계획된 재시도를 사용한다. 실패한 DB 거래는 전체가 롤백되며 공급자 호출을 묶어 다시 실행하지 않는다.
- 보고된 앱·환경과 준비 상품, 구독 구매자 및 기존 소유권을 함께 대조한다. 공급자의 같은 Apple 거래 ID 또는 Google의 실제 성공 주문 ID는 기존 유일키로 합류한다. 원래 확인 ID·요청 ID·시각은 그대로 사용한다. Google recurringPrice와 startTime을 각 갱신의 실제 결제금액·경제 거래 시각으로 복제하지 않는다. Apple은 서명된 milliunits와 통화가 함께 들어온 경우만 금액을 기록한다.
- 검증 거래, 구독의 현재·예약 항목, 변경된 자격 버전, 결과 및 확인 작업은 같은 거래에 확정한다. 이전 토큰의 거래는 그 토큰 원본에 남기고 검증된 후속 상품이 실제 발효된 시점에만 이전 효력을 닫는다. Google acknowledge는 저장된 서비스 제공 결과를 공급자에게 통지한다. 토큰의 최신 상태와 계정 결속을 확인한 뒤 아직 pending인 경우에만 호출한다. 결과가 유실되면 같은 토큰의 상태부터 재조회한다.
- MEM-005는 같은 스냅샷의 본인 의도와 QRY-03 값을 조회한다. MEM-003 재전송과 같은 확인 거래·예약 구독 결속 기준을 사용한다. 외부 호출·임대 갱신·증거 노출 없이 200 Purchase를 반환한다. 이 시도의 역사적 확인과 현재 자격은 독립적으로 표시한다.

| 적용 규칙 | 구현과 실행 근거 |
| --- | --- |
| BE-ARCH-001/002 · BE-SEC-001 · API-SEC-001 | MVC·application·공급자 adapter·JDBC 경계, 본인·타인 결과, Apple 신뢰 체인과 Google 계정 검증, 엄격 입력과 no-store |
| BE-TX-001~004 · API-WRITE-001 | 계정 세대 및 임대·원자적 검증 거래·유일 키, 별도 DB 연결의 잠금 대기, HTTP 단절과 커밋 실패·외부 성공 유실 시험 |
| BE-QUERY-001 · DB-INDEX-001 | 원본 FK 및 기존 due·계정 구매·구독 인덱스, 실제 HTTP JDBC·공급자 호출·실행 계획 |
| BE-DOC-001 · API-COMPAT-001 · DB-MIG-001 | 한글 KDoc, 실제 HTTP 200/202·nullable과 위반 반례, 원본 DDL과 Flyway V1~V4 해시 대조 |

## C. 격리 실행과 발견

`BE/`에서 Corretto 21.0.5·Gradle Wrapper 8.14.3·Docker 28.5.1을 사용했다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock` 및 `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 지정했다. `docker.io/library/postgres:17.12-bookworm`의 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. DB는 `kostolany_integration_stage7`, PostgreSQL 17.12, UTF8, `foundation_runtime`이었다. DB·Spring·JWKS·Apple/Google 대역은 127.0.0.1 임시 포트이고 전용 DB의 데이터는 `/var/lib/postgresql/data` 임시 볼륨이다. 로그·실행 입력 해시·JUnit·실행 계획은 `BE/build/reports/purchase-verification-stage7/`에 보관한다.

| 실행 | UTC와 종료 코드 | 확인 내용 |
| --- | --- | --- |
| `focus-01` | 00:33:03.868~00:34:36.922 · 0 | `integrationTest --tests '*ReadingApiIntegrationTest' --rerun`. 81개 통과. 실제 HTTP 720개와 위반 반례 45개 대조. |
| `deferred-repro-01` | 00:35:39.375~00:36:55.647 · 1 | 동일 집중 명령. Google 공식 설명대로 기존 항목의 deferred 참조와 만료 시각이 없는 새 항목을 함께 보내면 기대 `scheduled` 대신 `unknown`. 이 분기의 HTTP 표본이 없어 OpenAPI 반례 평가도 별도로 실패했다. |
| `focus-02` | 00:39:29.388~00:41:38.278 · 1 | `formatApply koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest' --tests '*PublicIdentityApiIntegrationTest' --rerun`. 통합 129개·아키텍처 3개·OpenAPI 735개와 위반 반례 45개는 통과했다. 시험 포트 getter의 한글 KDoc 누락이 발견돼 수정했다. |
| `focus-03` | 00:42:57.235~00:44:50.170 · 1 | 같은 게이트에서 읽기 수트 84개 중 다른 상품의 공급자 응답의 기대 `rejected` 대신 `unknown`이 반환되는 경우를 재현했다. 포맷·한글 문서·아키텍처는 통과했다. |
| `format-01` | 00:45:24.753~00:45:38.452 · 0 | 새 Kotlin 시험의 형식을 적용했다. |

예약 항목의 명시적 상품/base plan을 적용하고 이전 항목의 종료 시각을 그 예약에 연결했다. 같은 예정 상품을 두 행으로 해석하지 않으며, 상이한 의미 또는 모호한 후보를 임의로 선택하지 않는다. 검증된 응답에 원래 선택이 없으면 상품 불일치로 판정한다. 원래 선택은 있으나 다른 항목의 응답 형식을 해석할 수 없으면 원본을 유지한 채 작업을 재확인한다. Google 확인 통지에서 새로 조회한 결속이 저장 계정과 불일치하면 전송을 보류하는 반례와 합성 응답 유실 뒤 추가 POST 0회를 검증했다.

## D. 최종 전체 검사와 비용

`full-01`은 2026-12-14 00:46:11.989~00:55:31.784 UTC 종료 0이다. 실행 전후 제품·계약·시험 입력 해시가 일치했다. `BE/`에서 실행한 명령을 기록한다.

```sh
/usr/bin/caffeinate -di ./gradlew --no-daemon --continue \
  formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun \
  test --rerun integrationTest --rerun migrationTest --rerun \
  schemaCommentTest --rerun check --rerun bootJar --rerun
```

- JUnit 774개 통과. 단위 76개, 한글 문서 2개, 아키텍처 3개, PostgreSQL 통합 688개, 마이그레이션 4개, 주석 1개다. 통합에는 이번 구매 검증·조회 9개와 직전 MEM-003의 14개가 포함된다. 실패·오류·JUnit skip은 각각 0이다.
- 실제 Spring 매핑 93개를 확인했다. 이전 91개 경로를 회귀했고 MEM-001~003·공개 신원·Friend Link의 기존 자격과 구매 결과 복구 경계를 대조했다. OpenAPI 실제 HTTP 742개와 위반 반례 45개를 확인했다. 새 반례 6개는 잘못된 증거 판별형, 필수·nullable, 타인에게 노출되면 안 되는 결속 필드, 예약 상태를 검사한다.
- 필수 게이트와 `bootJar`를 실제 실행했다. 실행 가능 태스크 16개 중 13개 실행, `prepareMigrations`, `processResources`, `processTestResources` 3개는 `UP-TO-DATE`다. Kotlin 플러그인 설정 검사의 Gradle `SKIPPED`, Java의 `NO-SOURCE`, 클래스 집계 태스크는 JUnit 결과와 구분한다. 미실행 필수 게이트는 없다.
- `foundation_runtime`의 상품 조회 권한과 `app` 생성 및 `auth` 사용 권한 제한을 실제 PostgreSQL 연결에서 확인했다. 최종 전용 DB 컨테이너 18개와 집중·실패 재현용 5개의 시작과 종료 기록이 일치했다. 사용한 루프백 포트 113개에 남은 리스너가 없고 이번 시험 컨테이너와 볼륨을 정리했다. 기존 `BE/build/supabase-stage7`과 `.DS_Store`를 보존했다.

| 최종 실행에서 측정한 합성 표본 | JDBC 읽기 | JDBC 쓰기 | 공급자 대역 호출 | 실제 응답 |
| --- | ---: | ---: | ---: | --- |
| 미신뢰 Apple 서명 거절 | 2 | 0 | 0 | 278 B |
| Apple 검증 요청 접수 202 | 13 | 2 | 0 | 658 B |
| Apple 확정 작업 | 16 | 7 | 1 | 배경 작업 |
| 확정 증거의 동일 의도 재전송 200 | 11 | 0 | 0 | 1,170 B |
| 본인 결과 조회 200 | 7 | 0 | 0 | 654~905 B |

구매 의도와 결과는 `db_mem_02_ix_1`, 구독·거래·항목의 기존 인덱스를 사용했다. 검증 후보 검색 계획에는 `db_mem_02_ix_2`와 `db_mem_07_8`이 포함됐다. 후보 SQL은 작업을 끝낸 뒤 재실행해 해당 계획의 실제 후보는 0행이었다. 실제 작업의 횟수와 별도 실행 계획을 구분했다. 수치의 범위는 격리 합성 데이터다.

저장소 루트의 `python3 BE/build/reports/purchase-verification-stage7/audit.py full-01`은 처음에 직전 구매 준비 시점의 `build.gradle.kts` 무변경 가정을 적용해 종료 1이었다. 이번에 승인된 Apple 공식 검증 라이브러리 5.2.0과 Bouncy Castle 시험 전용 의존성 1.84의 정확한 추가만 허용하도록 감사 조건을 맞췄고 00:55:52.861 UTC에 종료 0으로 확인했다. `bootJar`에서 Apple 제품 의존성을 확인하고 합성 인증서 fixture와 시험 전용 의존성의 제외를 검사했다.

`bootJar` SHA-256 `4b961ae971abc7036766ff44716fbe623b196c1be0e5d499bb9014adb25d0c9b`의 제품 클래스 713개가 컴파일 결과와 바이트 단위로 일치했다. 입력 272개의 `verified-inputs.sha256` SHA-256은 `4280c927bda72b3901c85c626fcf03327717f2f9b2a03be87eb334744e761819`이다. 기존 통합 OpenAPI SHA-256 `e54065a9f550e811d724e260fa51d88aefeb7187a626659d44183bd00dd2f237`, 네 원본 DDL과 Flyway V1~V4 생성·패키징 해시가 직전 기준과 일치했다. `final-audit.json`과 `full-01/query-plans.json`에 전체 값과 자원 상태를 보관했다.

<a id="purchase-verification-precommit-20261214"></a>

## E. 커밋 전 규칙 재검토

HEAD `fe0035f`, 빈 스테이징, 이번 묶음의 제품·시험·기록과 별도 미추적 `.DS_Store`를 대조했다. `precommit-repro-01`은 2026-12-14 01:00:04.346~01:02:00.329 UTC 종료 1이다. `integrationTest --tests '*ReadingApiIntegrationTest' --rerun`의 87개 중 세 반례를 재현했다.

- Google 현재 상태를 조회하는 동안 다른 증거가 접수되어도 이전 작업이 확인 POST를 한 번 전송했다. BE-TX-002/003과 영역 §5를 적용해, 공급자 응답과 권한 토큰을 얻은 뒤 발송 직전에 짧은 거래에서 동일 임대·세대·계정·구독 및 남은 호출 시간을 다시 확인한다. 외부 POST는 확인 거래가 커밋된 뒤 실행한다.
- 응답 조각이 계속 도착하면 소켓 유휴 제한은 전체 10초 예산을 보장하지 않았다. 사진 공급자 어댑터의 검증된 취소 방식을 적용해 공급자 HTTP의 연결부터 본문 수신까지 전체 10초 제한을 추가했다. 늦은 조각 수신의 결과는 `unknown`으로 남기며 기존 권리를 유지한다.
- Google 구독 조회에서 계약상 조회 종료 사유를 반환한 410도 일반 장애처럼 재시도했다. 공식 사유를 확인한 조회에만 기존 `query_unavailable_at`과 진단을 남겨 자동 확인·폴링을 중단한다. 증거와 이전 거래·검증된 효력은 보존한다. 단순 410·429·5xx는 기존 재확인 규칙을 따른다. [Google 구독 조회 오류 계약](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptionsv2#errors)
- 사용자에게 반환하는 예약 적용 시각과 자동 폴링 종료도 구매 결과의 버전으로 구분한다. 같은 상태로 작업 시각만 바꾼 재시도에 기존 버전을 유지한다. 폴링 종료의 구매 버전과 현재 권리의 `entitlementVersion`을 분리한다.

`precommit-focus-01`은 01:03:53.105~01:06:20.898 UTC 종료 0이다. 변경 파일 포맷 정리 후 한글 문서·아키텍처 5개, 실제 읽기 87개·공개 신원 46개, OpenAPI HTTP 761개와 반례 45개를 통과했다. `precommit-format-01`은 01:07:29.654~01:07:49.965 UTC 종료 0으로 결과 버전 회귀 시험의 형식을 정리했다. 이전 시험과 같은 Corretto·Gradle·Docker 소켓·고정 이미지·루프백 대역을 사용했다.

`precommit-full-01`은 같은 환경에서 D절의 명령으로 01:08:00.314~01:16:03.586 UTC 실행해 종료 0을 확인했다. 필수 게이트와 `bootJar`를 실행했고, 실행 가능 태스크 16개 중 13개 실행과 이전과 같은 3개 `UP-TO-DATE`를 확인했다. JUnit 777개가 통과했다. PostgreSQL 통합 691개 중 MEM-004·005는 12개이며, 실패·오류·JUnit skip은 각각 0이다. 제품 매핑 93개와 OpenAPI의 실제 HTTP 표본 762개를 대조하고 위반 반례 45개를 거절했다. 한글 KDoc, 모듈 의존, 지연 FK·트랜잭션·결과 조회의 회귀를 함께 통과했다. MEM-005 표본의 JDBC 읽기 7회·쓰기 0회와 기존 인덱스를 다시 확인했다.

저장소 루트의 `python3 BE/build/reports/purchase-verification-stage7/precommit-audit.py precommit-full-01`은 01:16:17.502 UTC 종료 0이다. `precommit-final-audit.json`과 `precommit-verified-inputs.sha256`에 증거를 보관했다. `bootJar` SHA-256은 `b90e3148158e1621751fb75fbdac1089fe24f29d48df5369fb8abc8acb81db51`이며 제품 클래스 714개가 컴파일 결과와 바이트 단위로 일치한다. 검증 입력 272개의 목록 SHA-256은 `037e26e2863aa78399df12c8380031795acc9489de2d619290993685db0f7ebd`다. 원본 DDL·Flyway V1~V4·통합 OpenAPI 해시는 D절과 같다.

재검토 전용 PostgreSQL의 재현 1개·집중 2개·최종 전체 18개는 시작과 종료 기록이 일치했다. 초기 검증까지 포함한 루프백 포트 199개, 이번 묶음의 전용 컨테이너와 볼륨이 모두 종료된 상태를 확인했다. 기존 `BE/build/supabase-stage7`과 별도 로컬 파일을 보존했다.

<a id="purchase-verification-adapter"></a>

## FE·공급자 연결 인계

- 기존 계정과 저장한 `operationId`로 증거를 제출한다. 통신 결과가 유실되면 MEM-005의 본인 원본을 확인한 뒤 같은 증거만 재전송한다. 앱이 이미 수행한 구매는 timeout만으로 취소 또는 결제 실패라고 해석하지 않는다.
- 계정과 시트 세대가 일치할 때만 화면에 적용한다. 현재 유효하고 선택과 일치하는 canonical 확인만 열린 시트의 성공·환영과 연결한다. historical confirmed와 현재 free, scheduled 및 pending/unknown은 각각 현재 UI 상태와 분리한다.
- Apple finish는 서버의 서비스 제공 처리를 확인한 뒤 기기에서 수행한다. Google acknowledge는 DB에서 확인한 제공 근거 이후에 서버 작업이 맡는다. 실제 서명 루트·서버 자격·스토어 상품·Google 허용 교체·기기 동작은 격리 시험과 구분한다.
- [MEM-006·007 구현과 검증](BACKEND_MEMBERSHIP_RECONCILIATION_RESULT.md#membership-reconciliation-20261214)에 실제 복원 접수와 현재 자격 조정의 후속 이력을 기록한다.
- MEM-006·007에서 재설치·외부 구매·다른 기기에서 얻은 증거를 기존 소유·경제 거래 유일 키·계정 임대에 연결한다. 계정이 다른 증거는 자동 전송하거나 기존 검증 기록의 소유를 이전하지 않는다. MEM-008·009의 공급자 inbox와 운영 동기화는 별도다.
- CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03의 조건부 9행·6사안을 유지한다. 실제 스토어·Supabase·FE·기기 연결과 서비스8~10은 후속이다.
