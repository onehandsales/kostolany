# 서비스7 서른세 번째 묶음 멤버십 구매 준비

<a id="purchase-preparation-20261213"></a>

## A. 착수와 계약 대조

착수 HEAD는 `038e78e456f267da6a02c0a96f9578025ec00fb1` (`feat: add membership read APIs`)이었다. 최근 커밋은 `1b518b5`, `8736c79`, `93af938`, `8120f85`였다. 스테이징과 추적 파일에 기존 변경이 없었고 별도 미추적 `.DS_Store`를 보존했다. 적용 경로와 상위 디렉터리에서 `AGENTS.md`는 발견되지 않았다. 이전 제품 90/115개와 전체 751개 검사는 [멤버십 조회 커밋 전 재검토](BACKEND_MEMBERSHIP_READ_RESULT.md#membership-read-precommit-20261213)의 근거다.

[프로젝트 재현 범위](../AGENT/PROJECT_SCOPE.md#reproduction-baseline-20261202), [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md), [REQ-MEM-003~005·007·008](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md), [MEM-003 윤곽](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md), [MEM-003 상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-003), [구매 주기·혜택·잠금·보존](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#purchase-lifecycle), [요청과 DTO](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md), [DB-MEM-01/02/03/04/07/08](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md), [공급자 범위](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md), [QRY-03](../AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md#qry-03), [OpenAPI](../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json), [통합 추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)를 대조했다.

보관 화면에서 월간 플랜 선택과 처리 중 상태를 확인했다. 화면의 SGD 금액은 해당 캡처의 표시값이다. 영수증·결제창 승인·실패·자동 갱신·현재 가격은 운영 근거가 없다. FE 시트는 계정·세션 세대를 대조하고, 주기 변경·닫기·계정 전환 후 늦은 요청의 화면 반영을 차단한다. 현재 FE의 `membership-…` 요청 ID와 확정 레코드는 모의 source의 수명에 속한다. 실제 adapter에서는 전송 전 고정한 UUID 의도와 OS 결과·서버 확인 결과를 각각 보존할 필요가 있다. [보관 플로우](<../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>) · [FE 시트](../FE/src/features/membership/MembershipSheet.tsx) · [계정·세션](../FE/src/features/membership/MembershipProvider.tsx) · [시도 수명](../FE/src/features/membership/createMembershipSession.ts)

## B. 제품 구현과 판단

`POST /v1/me/purchase-operations`는 `PurchasePreparationController → PurchasePreparations → PurchaseRepository`로 흐른다. JWT subject에서 `AccountAccess`로 본인 계정을 결정하고, 공통 엄격 JSON·UUID v4·안전 정수와 가격 decimal·통화·ASCII 필드·64KiB를 검사한다. 검증된 주체 기준 분당 10회 예산은 HTTP 요청마다 한 번만 차감한다. 표시 금액은 `BigDecimal`로 원본 숫자값을 보존하며, 통화와 OS 지역 조건을 함께 의도에 저장한다.

AppUser `FOR NO KEY UPDATE` → 기존 MEM-07 잠금 → 본인 MEM-02 확인 순으로 직렬화한다. 최초 요청은 해당 배포 환경과 앱의 판매 매핑을 `FOR SHARE`로 잠가 비활성화·매핑 변경과 순서를 맞춘다. 직렬화된 계정 안에서 기존 구독·거래는 읽기만 하고, 상품 잠금 이후 DB 기준 시각에 기존 MEM-002 투영과 혜택 정책을 재사용한다. 같은 저장 버전이어도 그 시각에 효력이 끝난 구독은 같은 플랜 활성 상태로 판정하지 않는다. 전역 UUID 충돌은 대상 행을 갱신하지 않는 PK 충돌 처리로 해결하며 상대 계정이나 원본을 노출하지 않는다.

최초 승인에서 필요한 MEM-07과 MEM-02를 함께 커밋한다. Apple UUID와 Google 43자 base64url 난수는 계정마다 고정하고 상품 스토어에 해당하는 값만 응답한다. 전역 key·계정·선택 매핑 및 버전·기대 자격 버전·표시 조건은 SHA-256 지문에 결속한다. JSON 객체 순서와 금액의 뒤따르는 0 차이는 같은 숫자 의도로 판정한다. 원래 의도의 재전송은 200으로 현재 결과를 복구하고, 새로운 의도는 201로 `prepared`를 반환한다. 구매 준비에서 저장하는 권한 관련 값은 최초 MEM-07 생성의 기본 버전 1이다. 구독 효력·확인 거래·증거·공급자 작업·알림은 후속 검증 단계의 책임으로 남는다.

검증 근거가 없는 기존 기간 변경 및 Google 교체는 `PLAN_CHANGE_UNCONFIGURED`로 보류한다. 운영 앱의 교체 모드·기존 구매 token·스토어 설정은 MM-U01의 실제 검증 경계다. 새 요청의 변경 제한은 기존 상품 조회 정책을 공유하며, 제출 증거가 이미 검증 중인 본인 의도에는 `PURCHASE_IN_PROGRESS`를 적용한다. 증거를 아직 제출하지 않은 준비는 이후 의도를 영구 점유하지 않는다. 같은 의도를 복구하는 응답은 최초 판매 매핑과 결속, 현재 구독 자격을 각각 사용한다.

| 적용 규칙 | 구현과 검증 위치 |
| --- | --- |
| BE-ARCH-001/002 · BE-SEC-001 · API-SEC-001 | membership application이 계정 접근·구매를 조율하고 API가 엄격 입력과 cache·응답을 보장한다. 실제 HTTP에서 계정 분리, 권한 필드·잘못된 JSON·미설정 매핑을 검증한다. |
| BE-TX-001~004 · API-WRITE-001 | 계정·결속·명령·판매 행 잠금과 제한된 전체 거래 재시도. 동시 요청, 상품 비활성·만료, 지연 제약 실패, 실제 소켓 단절 뒤 같은 준비 복구를 재현한다. |
| BE-QUERY-001 · DB-INDEX-001 | PK 판매·의도 조회와 계정별 제출 상태 조건을 사용한다. 대표 최초 준비·거절·재전송의 JDBC 및 PostgreSQL 계획을 기록한다. |
| BE-DOC-001 · API-COMPAT-001 · DB-MIG-001 | Kotlin 선언 한글 KDoc, 기존 OpenAPI의 201/200·오류·nullable과 작은 위반 반례, 원본 DDL·생성 및 패키징 Flyway V1~V4 대조. |

## C. 검증 환경

`BE/`에서 Corretto 21.0.5·Gradle Wrapper 8.14.3·Docker Client/Server 28.5.1을 사용했다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 지정했다. 고정 이미지 `docker.io/library/postgres:17.12-bookworm`의 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. PostgreSQL·제품 Spring·Auth/JWKS는 127.0.0.1 임시 포트이며 DB 데이터는 전용 컨테이너 `/var/lib/postgresql/data`의 임시 볼륨이다. 실행 로그·입력 해시·JUnit·실행 계획은 `BE/build/reports/purchase-preparation-stage7/`에 보관한다.

`focus-01`은 13:12:03~13:14:51 UTC 종료 0이었다. 변경 Kotlin에 형식을 적용하고 `koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest' --tests '*PublicIdentityApiIntegrationTest'`를 실행했다. 읽기·공유·구매 준비 통합 72개와 공개 신원 46개, OpenAPI 실제 HTTP 표본 639개 및 위반 반례 39개 거절을 확인했다. 정형화한 입력으로 Apple·Google 신규 준비·결속 유지·ID 충돌, DB 상품 잠금 대기와 버전이 유지된 상태의 효력 종료, 커밋 롤백, SQLSTATE 40001 재시도, 실제 소켓 끊김과 결과 복구를 확인했다.

## D. 별도 재검토 및 재실행

미해결 제출 증거의 경계를 재검토하던 중 기존 구매 행 외에도 복원 항목이 미확정 증거의 원본임을 확인했다. `restore-repro-01`은 13:16:15~13:17:58 UTC 종료 1이었다. `./gradlew --no-daemon integrationTest --tests '*ReadingApiIntegrationTest'`의 73개 중 복원 증거 반례에서 409를 기대했으나 201이 반환됐다. MEM-06·09의 같은 계정 소유와 미종결 상태를 대조하며 전문은 읽지 않고 존재 여부만 확인하도록 수정했다. 빈 복원 명령·증거 없는 오래된 준비·기존 명령의 재전송은 새 증거로 분류하지 않는다. `format-01`은 13:18:45~13:19:04 UTC 종료 0으로 변경 Kotlin의 형식을 정리했다.

`full-01`은 2026-12-13 13:19:10.310~13:34:30.862 UTC 종료 0이었다. `BE/`에서 다음 명령을 실행했다.

```sh
/usr/bin/caffeinate -di ./gradlew --no-daemon --continue \
  formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun \
  test --rerun integrationTest --rerun migrationTest --rerun \
  schemaCommentTest --rerun check --rerun bootJar --rerun
```

- JUnit 763개 통과. 단위·문서·아키텍처 81개, PostgreSQL 통합 677개, 마이그레이션 4개, 스키마 주석 1개다. 실패·오류·JUnit skip은 각각 0이다. 통합 내 구매 준비 12개, 읽기·공유·멤버십 수트 73개와 공개 신원 46개를 포함한다. 상품/자격 조회, 공개 증명 시각과 예약 격리, Friend Link 권한과 재전송을 회귀했다. 실제 제품 매핑 91개가 등록됐으며 제품 전체 계약 대비 91/115다.
- OpenAPI 실제 HTTP 표본 647개를 대조했다. 구매 준비의 201·200·오류와 입력, 플랫폼 결속의 필수·nullable 조합을 포함했다. 반례 39개를 거절했고 그중 6개는 새 구매 준비 검사다.
- 요청한 게이트와 `bootJar`를 모두 실행했다. 보고된 실행 가능 태스크 16개 중 13개를 실행했고 `prepareMigrations`, `processResources`, `processTestResources`는 `UP-TO-DATE`였다. `classes`, `testClasses`는 집계 태스크이며 Java 컴파일은 `NO-SOURCE`, Kotlin 플러그인 설정 검사는 `SKIPPED`였다. 이번에 미실행된 필수 게이트는 없다.
- DB `kostolany_integration_stage7`은 PostgreSQL `17.12 (Debian 17.12-1.pgdg12+1)`, `UTF8`, `Asia/Seoul`이었다. `foundation_runtime`의 `app.product_offer` 조회 가능, `app` 스키마 생성 권한 없음, `auth` 스키마 사용 권한 없음을 실제 연결에서 확인했다.

| 합성 자료 실측 | JDBC 쿼리 | JDBC 쓰기 | 응답 | 대표 PostgreSQL 계획 |
| --- | ---: | ---: | ---: | --- |
| 최초 준비 201 | 10 | 2 | 834 B | 판매 기본 키 `db_mem_01_8`, 1행, shared hit 3 |
| 동일 준비 재전송 200 | 8 | 0 | 834 B | 구매 기본 키 `db_mem_02_9`와 기존 구독·구독 항목 인덱스, 1행, shared hit 6 |
| 기대 자격 버전 불일치 409 | 4 | 0 | 176 B | 적은 판매 자료에서 `LockRows` 아래 순차 탐색, 1행, shared hit 2 |

쿼리 수에는 `INSERT … RETURNING`이 포함되며 최초 준비의 쓰기 두 건 가운데 한 건이다. 재전송·거절은 같은 계정의 오래된 준비 1,000행을 추가하고 `ANALYZE`한 뒤 측정했다. 별도 최초 준비의 미확정 증거 계획에서 계정별 `db_mem_02_ix_1`·`db_mem_06_ix_1`과 복원 항목 인덱스 `db_mem_09_6`을 확인했다. 이 표본에서는 복원 항목 탐색 노드가 실행될 일치 부모가 없었다. 보호 반례의 실제 409는 별도 HTTP 시험으로 확인했다. 측정값은 격리 합성 데이터의 증거다.

`python3 BE/build/reports/purchase-preparation-stage7/audit.py full-01`은 저장소 루트에서 종료 0으로 통과했다. 전체 실행 전후 261개 제품·시험·설정·계약 입력이 일치했다. `verified-inputs.sha256`의 SHA-256은 `18a71545f2b7cf8ddfd58dfcd51a5c694ea89e23ac26abb18e8b12cc157c7695`다. OpenAPI SHA-256은 `e54065a9f550e811d724e260fa51d88aefeb7187a626659d44183bd00dd2f237`이다. 네 원본 DDL과 생성·패키징 Flyway V1~V4의 개별 SHA-256은 `final-audit.json`에 보관했으며 직전 검증본과 일치한다. `bootJar`의 SHA-256은 `431cd810cb7190676ad0443abccaec192e35e48cff2769a56c28f91aa66dddc6`이며 제품 클래스 671개가 실제 컴파일 결과와 바이트 단위로 일치했다.

전체 실행의 전용 컨테이너 18개와 앞선 집중 검사·실패 재현의 3개가 각각 종료 기록과 일치했다. 사용했던 루프백 포트 84개에 남은 리스너가 없었으며 Docker에 시험 컨테이너·볼륨이 남지 않았다. `BE/build/supabase-stage7`의 기존 디렉터리를 보존했다. HEAD와 빈 스테이징, 별도 미추적 `.DS_Store`를 확인했다.

<a id="purchase-preparation-precommit-20261213"></a>

## E. 커밋 전 재검토

착수 HEAD `038e78e`, 빈 스테이징, 이번 묶음의 추적·미추적 변경 및 별도 `.DS_Store`를 대조했다. DB-MEM-02의 구독·거래 FK는 소유권과 존재를 검사하지만 선택한 외부 상품과 확인 시각의 일치까지 보장하지 않는다. 같은 계정이 동일 명령을 복구하는 `200 PreparedPurchase`가 그 불일치를 성공이나 예약으로 반환하는지 제품 HTTP에서 재현했다.

| 실행 | UTC와 종료 코드 | 결과 |
| --- | --- | --- |
| `precommit-repro-01` | 13:40:15.249~13:40:58.676 · 1 | `integrationTest --tests '*ReadingApiIntegrationTest.purchasePreparationRejectsInconsistentConfirmedEvidence' --rerun`. 다른 상품과 다른 확정 시각에 기대 503 대신 각각 200. 단일 메서드 필터로 전체 수트의 HTTP 표본이 없어 종료 시 OpenAPI 검사도 별도로 실패했다. |
| `precommit-focus-01` | 13:42:11.972~13:44:06.919 · 0 | `--continue formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest' --tests '*PublicIdentityApiIntegrationTest' --rerun`. 실제 읽기·구매 74개와 공개 신원 46개, 문서·아키텍처 5개를 통과했다. OpenAPI 표본 653개와 반례 39개를 확인했다. |
| `precommit-full-01` | 13:44:12.939~13:44:53.726 · 143 | 예약 원본의 추가 점검이 필요해 전용 DB 시작 전에 실행을 중단했다. 완료 판정에서 제외했다. |
| `precommit-repro-02` | 13:45:29.949~13:46:41.999 · 1 | `integrationTest --tests '*ReadingApiIntegrationTest' --rerun`. 읽기 수트 75개 중 다른 앱의 예약 반례에서 기대 503 대신 200이 반환됐다. |

`PurchaseRepository.find`에서 명령 소유자의 구독과 원래 매핑의 공급자·환경·앱을 대조한다. 확정 거래는 그 구독과 확인 시각, 외부 상품 키 및 등급·기간이 일치해야 한다. 실제로 같은 외부 상품인 매핑 버전 차이는 허용한다. 예약 구독의 범위가 맞지 않거나 확인 거래가 불일치하면 `503 MEMBERSHIP_UNAVAILABLE`을 반환한다. 명령 지문이 다르면 기존 `409 OPERATION_CONFLICT`가 우선한다. 계약·DDL은 기존 불변식과 일치하며 확인 경계를 코드와 회귀 시험에 추가했다.

`precommit-full-02`는 같은 환경과 D절의 전체 Gradle 명령으로 2026-12-13 13:47:21.105~13:53:55.595 UTC 종료 0이었다. JUnit 765개, PostgreSQL 통합 679개, 그중 구매 준비 14개가 통과했다. 실패·오류·JUnit skip은 각각 0이다. 필수 게이트와 `bootJar`를 실행했다. 실행 가능 태스크 16개 중 12개를 실행했고 4개(`prepareMigrations`, `processResources`, `processTestResources`, `jar`)는 `UP-TO-DATE`였다. 이전과 같은 집계·Java 소스 없음·Kotlin 플러그인 설정 검사 상태를 구분했다. 실제 제품 매핑 91개와 OpenAPI HTTP 표본 657개를 확인했으며 위반 반례 39개를 거절했다.

처음 준비·재전송·거절은 기존과 같은 JDBC 쿼리 10·8·4회, 쓰기 2·0·0회, 응답 834·834·176 B였다. 재전송 계획에서 보강한 구독 검사에 기존 `db_mem_04_ix_1`이 사용됐다. 합성 표본의 재전송 shared hit은 6에서 8로 늘었다. 추가 인덱스 없이 같은 요청 회수와 원본 결속을 확인했다.

저장소 루트의 `python3 BE/build/reports/purchase-preparation-stage7/precommit-audit.py precommit-full-02`는 종료 0이다. 검증한 261개 입력의 `precommit-verified-inputs.sha256` SHA-256은 `51f8ea6b84588a85634931ab5eb0eb80db3aeb780c57cff4c2786bc7986eb037`이다. `bootJar` SHA-256은 `2ccd0085e83ff6d485d2ec64f683a96f32c95df4f0b2d4ad768d3470ac979e1a`이고 제품 클래스 671개가 컴파일 결과와 일치했다. 원본 DDL·Flyway V1~V4·OpenAPI 해시는 D절과 일치했다. 재검토에서 사용한 전용 컨테이너 22개는 모두 종료됐다. 전체 이력에 기록된 루프백 포트 173개의 리스너가 종료됐고 시험 컨테이너와 볼륨이 남지 않았다. 각 실행의 원본 로그와 최신 결과는 `precommit-final-audit.json` 및 실행별 디렉터리에 보관했다.

<a id="purchase-preparation-adapter"></a>

## FE·스토어 연결 인계

MEM-004·005의 제품 격리 결과와 증거 제출·기기 연결은 [구매 검증 후속](BACKEND_PURCHASE_VERIFICATION_RESULT.md#purchase-verification-adapter)에 기록한다.

- 기기 adapter는 MEM-001 상품 매핑에 해당하는 OS 상품을 찾아 현지화 금액·통화·주기·locale·storefront를 대조한다. 사용자가 승인한 입력과 `operationId` v4 UUID는 최초 전송 전에 해당 계정의 의도로 영속 저장한다. MEM-002의 `entitlementVersion`은 같은 계정과 세대의 응답에서 사용한다.
- 같은 의도의 서버 결과가 유실되면 같은 계정의 고정 ID로 MEM-005 확인 후 미접수 의도만 같은 payload로 다시 전송한다. MEM-005가 연결되기 전 격리 범위에서는 MEM-003 동일 명령으로 준비의 재확인을 검증했다. 가격·상품·승인 조건이 달라지면 사용자에게 새 조건을 먼저 제시하고 새 UUID를 발급한다.
- 준비 응답의 계정·상품·스토어별 binding·시도 상태·화면 세대를 대조한 뒤 현재 시도에 대해 OS 구매창 한 번만 실행한다. `prepared` 재응답에 이전 OS 청구의 유무를 추정하는 의미를 부여하지 않는다. 닫힌 시트·계정 전환·timeout 이후 기기의 미확정 청구는 OS의 현재 구매/unfinished와 MEM-006으로 조정한다. `confirmed` 결과의 표시와 현재 자격의 갱신은 MEM-004·005와 MEM-002를 각각 사용한다.
- 이번 묶음의 결과는 구매 준비 HTTP와 같은 의도 복구의 격리 실행이다. 실제 OS 상품·스토어 binding·Google 허용 교체 설정과 token·청구·증거 제출·검증·acknowledge와 기기 실행은 후속 연결 항목이다. CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03의 조건부 9행·6사안을 유지하며 서비스8~10은 후속이다.
