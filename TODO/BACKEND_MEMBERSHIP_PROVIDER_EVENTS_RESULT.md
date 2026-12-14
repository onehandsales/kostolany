# 서비스7 서른여섯 번째 묶음 멤버십 공급자 통지

<a id="membership-provider-events-20261214"></a>

## A. 착수와 근거

- 2026-12-14 KST 착수 HEAD는 `df1ae64dc8dfad5ec1b9bb85601ad6d366115a26` (`feat: reconcile membership purchases`)였다. `git log -5 --oneline`, `git status --short --untracked-files=all`, `git diff --cached --stat`으로 확인한 최근 커밋과 인덱스·작업 트리·미추적 상태를 기준으로 편집했다. 직전 790개 검사와 95개 제품 경로의 근거는 [복원 커밋 전 기록](BACKEND_MEMBERSHIP_RECONCILIATION_RESULT.md#membership-reconciliation-precommit-20261214)에 있다.
- [공통 규칙](../AGENT/SOFTWARE_AGENT/README.md), [거래 규칙](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md), [DB 규칙](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md), [멤버십 API](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-008), [수신함·거래 원장](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md#db-mem-05), [멤버십 계약](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md), [공급자 근거](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md)를 대조했다. MEM-003~007이 사용하는 거래 원장·검증 임대·QRY-03을 연결했다. [FE MembershipProvider](../FE/src/features/membership/MembershipProvider.tsx)와 [계정·화면 수명 시험](../FE/src/features/membership/createMembershipSession.test.ts)에서는 계정·화면 세대를 확인하는 기존 자격 소비 경계를 확인했다.
- 2026-12-14에 공식 문서를 열어 Apple V2의 envelope 및 서버 응답을 확인했다. 운영은 마지막 시도로부터 1·12·24·48·72시간 간격의 재전달을 문서화하고, 샌드박스는 한 번 전달한다. 운영과 샌드박스의 누락 조사는 Get Notification History와 현재 구독 상태 조회를 함께 대조한다. [Apple V2 payload](https://developer.apple.com/documentation/appstoreservernotifications/responsebodyv2decodedpayload), [Apple 응답과 재전달](https://developer.apple.com/documentation/appstoreservernotifications/responding-to-app-store-server-notifications), [Apple 통지 이력](https://developer.apple.com/documentation/appstoreserverapi/get-notification-history).
- 같은 날 Google RTDN의 기저 데이터와 메시지 식별자, authenticated push의 Google 서명·audience·서비스 계정 이메일, Publisher의 현재 구독·확인 통지 경계를 확인했다. [Google RTDN](https://developer.android.com/google/play/billing/rtdn-reference), [Pub/Sub 인증](https://docs.cloud.google.com/pubsub/docs/authenticate-push-subscriptions), [현재 구독 조회](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptionsv2/get), [Google acknowledge](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptions/acknowledge).

## B. API와 검증 원본

| ID | 수신·인증 | 영속 원본과 후속 확인 |
| --- | --- | --- |
| MEM-008 | `POST /v1/provider-events/apple/subscriptions`, 2MiB UTF-8 V2 envelope, Apple 공식 Java 검증기 5.2.0, 허용 신뢰 루트·ES256·앱·환경. 거래 없는 TEST와 지원 외 유형을 분리 | `notificationUUID`와 JWS SHA-256. 검증한 구독 계열을 사용해 Server API의 현재 상태를 읽으며 통지 종류·시각을 최종 자격으로 삼지 않는다. |
| MEM-009 | `POST /v1/provider-events/google/subscriptions`, Pub/Sub 전용 RS256·Google issuer·정확한 audience·서비스 계정·검증된 이메일·만료·subscription·앱. 본문과 base64 UTF-8 JSON에서 중복 필드를 거절하고 확장 필드를 수용 | `messageId`와 해제한 UTF-8 payload SHA-256. 환경은 수신 시 null이며 Publisher의 `testPurchase`에서만 결정한다. 이후 검증한 스토어 범위·상품·구매자 결속을 적용한다. |

두 경로 모두 영속 접수에만 `200 {"received":true}`를 반환한다. 서명·앱·환경·JWT 실패는 정상 수신함에 쌓지 않는다. 정상 재전달은 같은 수신 행을 유지한다. 같은 ID의 다른 payload는 별도 처리 대상으로 넘기지 않고 원래 행에 `EVENT_ID_COLLISION` 조사 표시만 보존한다. 테스트·일회성 상품은 구독 권한을 생성하지 않는다. 알려지지 않은 유형과 판정할 수 없는 사건은 격리 사유로 운영에서 구분한다. 적용·무관으로 확정한 행의 전문은 제거하며, 미확정·격리 전문은 기존 AEAD 키로 보호하고 보존 종료는 운영 인계에 남긴다.

- API-SEC-001·BE-SEC-001은 정확한 두 POST 전용 보안 경로와 공급자 adapter에 적용했다. 앱 JWT·계정 호출량과 별도로 JVM당 영속 접수 4개를 제한하고 초과 시 503으로 재전달을 요청한다. 공급자 400/403/503의 코드와 2MiB 초과 413·JSON 이외 415를 구분한다. 통합 OpenAPI의 두 응답 목록에는 413·415가 없어 두 상태는 공통 계약을 직접 시험하는 방식으로 기록한다.
- BE-ARCH-001/002·API-WRITE-001·API-COMPAT-001을 `ProviderEventsController`, membership application 및 공급자 adapter의 경계에 적용했다. MEM-001~007과 공개 회원·Friend Link의 권한 원본을 공유한다. 실제 회원 자격 변화는 원장에 반영하며 현재 이를 소비하는 구매 알림 계약이 없어 SYS-02 전달 행을 만들지 않는다.

## C. 임대·역순과 복구

- BE-TX-001~004·DB-DOC-001을 기존 AppUser → MEM-07 → 구독 UUID 순 → 수신함 행 순서에 적용한다. 수신함 유일 키는 공급자·앱·전달 ID다. 구독 및 확인 거래의 유일 키와 역할이 다르다. 이미 확인된 구독의 신호가 들어오면 계정 요청 세대를 올린다. 미결속 사건은 수신함 임대로 조회한 뒤 검증된 구매자·기존 구독·검증된 교체 토큰을 대조해 결속한다. 이 조회의 결과는 혜택에 반영하지 않고 계정 임대를 확보한 새 조회에서만 적용한다.
- 외부 조회 중 DB 거래를 종료한다. 동일 사건과 계정 임대·세대·범위를 재확인한 뒤 확인 거래·구독 항목·자격 버전·통지 상태를 함께 기록한다. 임대 교체 또는 새 신호로 세대가 바뀌면 이전 관측을 버린다. 기존 거래 합류는 첫 경제 기록을 유지하고, 독립 갱신 주문은 새 거래로 기록한다.
- Publisher가 확인한 sandbox 구매는 해당 환경 전용 배포에서만 적용된다. 운영 배포의 유효 sandbox 통지는 sandbox로 분류해 권한 없이 종료한다. Google의 실제 신호에 적힌 종료·가격·tier는 적용하지 않는다. 공급자 재조회에서 pending은 작업만 유지한다.
- 외부 단일 HTTP 전체 기한 10초, DB 임대 60초, 1/5/30/300초 후 15분의 재시도 간격을 기존 처리와 공유한다. 429의 Retry-After와 확정된 Google 조회 종료는 별도 분류한다. DB 실패는 같은 확인 거래를 추가하지 않고 기존 사건을 재조회할 수 있게 보존한다. 공급자 오류 또는 미확정이 10회/1시간에 이르면 안전한 코드와 사건 내부 ID로 경보한다. 확인된 신규 Google 구매에만 원장 커밋 이후 기존 acknowledge 작업을 연결하고 발송 직전 세대와 최신 확인 상태를 재검사한다.
- BE-QUERY-001·DB-INDEX-001·DB-MIG-001은 전달 수신의 유일 제약 및 due 인덱스를 사용하고, 조회를 24개로 제한한다. 실행 계획은 아래 증거에 롤업한다. 원본 DDL·Flyway V1~V4는 기존 파일을 사용한다.

## D. 실행 근거

### 실행 환경

- Corretto 21.0.5와 Gradle Wrapper 8.14.3. Docker client/server 28.5.1, 검증된 `unix:///Users/jaegeunsong/.docker/run/docker.sock`만 `DOCKER_HOST`로 지정했다. 고정 이미지 `docker.io/library/postgres:17.12-bookworm`의 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다.
- 전용 PostgreSQL 17.12 Debian, `kostolany_integration_stage7`·UTF8, bootstrap `fixture_admin`, migration `foundation_migration`, 제한된 제품 실행 `foundation_runtime`을 사용했다. DB·Spring·App/JWKS·Apple/Google 대역의 포트는 실제 로컬 루프백에 할당했다. DB 데이터는 전용 컨테이너의 `/var/lib/postgresql/data`에 두었다.
- 실행 디렉터리는 `BE/`다. `KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true`와 확인한 `JAVA_HOME`·`DOCKER_HOST`를 넣고 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행했다. 실행별 명령·UTC·종료 코드·검증 입력 해시는 `BE/build/reports/membership-provider-events-stage7/<실행>/execution.json`에 남긴다.

### 재현과 수정

| 실행 | UTC | 종료 | 실제 결과 |
| --- | --- | --- | --- |
| `focus-01` | 02:36:04~02:36:52 | 1 | Kotlin 제품 컴파일을 마친 뒤 신규 시험의 worker helper 이름이 틀려 시험 컴파일에서 종료했다. 기존 구매 worker helper를 사용하도록 수정했다. 앞선 제품 컴파일에서 Nimbus 헤더 접근자와 내부 범위 import도 수정했다. |
| `focus-02` | 02:37:21~02:38:16 | 1 | 시험 내 지역 함수 2개에 한글 KDoc 누락을 검출했다. 두 선언 바로 위에 추가했다. 통합 시험은 미실행이다. |
| `focus-03` | 02:38:42~02:40:05 | 1 | 제공자 시험 6개가 통과했다. 두 시험에서 활성 매핑 유일 제약이 중복 fixture를 거절했다. 기존 시험 정리 helper를 적용했다. 선택 실행으로 전체 읽기 표본을 요구하는 종료 검사도 실패해 전체 읽기 클래스로 재실행했다. |
| `focus-04` | 02:41:04~02:41:38 | 1 | 작업 버전 상한 분기에 null 가능성 컴파일 오류가 생겼다. 계정의 존재와 버전을 명시적으로 검사했다. |
| `focus-05` | 02:42:16~02:44:47 | 1 | 읽기 통합 109개 본문이 통과했다. 실행 중 바뀐 OpenAPI 검사기는 이후 버전에서 마스킹하는 provider request 표본을 요구해 종료 검사에서 실패했다. 이 실행의 입력 해시가 바뀌어 최종 증거에서 제외했다. |
| `focus-06` | 02:45:16~02:47:46 | 0 | 읽기 통합 109개와 한글 문서·아키텍처 5개 통과. 실제 HTTP OpenAPI 표본 935개와 위반 반례 59개를 확인했다. 뒤이어 Google 조회 실패 환경 결속과 공식 RTDN plan transition(21) 처리를 보완해 이 실행은 중간 근거로 보관한다. |

재검토는 수신 지문과 비밀 처리도 확인했다. 이미 커밋된 동일 전달은 원래 지문을 먼저 읽어 현재 암호화 키에 의존하지 않고 재확인한다. 조회 장애가 난 Google 사건은 알려진 구독으로 연결되어 있어도 성공한 Publisher 관측 전까지 환경을 채우지 않는다. 공급자 `publishTime`과 `attributes`가 있으면 공식 envelope 형식을 검사하고, 미지 확장 필드는 기존 호환 규칙을 적용한다. 기존 HTTP 대역 원점 설정은 로컬·시험 프로필의 숫자 루프백으로 제한해 운영에서 Apple 온라인 검사를 꺼 두는 구성으로 사용할 수 없게 했다.


### 최종 검증

`format-01`은 02:47:53~02:48:13 UTC에 종료 0으로 마지막 변경의 포맷을 적용했다. `full-01`은 02:48:14~02:56:46 UTC에 종료 0이었다. 최종 제품 코드를 검증한 전체 검사에서 실행 전후 입력 282개의 해시가 일치했다.

```sh
/usr/bin/caffeinate -di ./gradlew --no-daemon --continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun
```

| 검사 | 실제 실행·통과 |
| --- | ---: |
| 단위 `test` | 76 |
| Kotlin 한글 KDoc | 2 |
| 아키텍처 | 3 |
| PostgreSQL 통합 | 713 |
| migration | 4 |
| schema comment | 1 |
| **합계** | **799** |

- 실패·오류·JUnit skip 각각 0건. 실행 가능한 Gradle 태스크 16개 중 13개를 실행했다. `prepareMigrations`, `processResources`, `processTestResources`는 `UP-TO-DATE`였다. 설정 단계 `SKIPPED`와 Java `NO-SOURCE`는 JUnit 집계와 별개다. `supabaseTest`와 실제 외부 공급자 호출은 이번 범위에서 미실행이다.
- 실제 등록 97/115개와 기존 95개 회귀를 검증했다. 읽기 통합 109개 중 통지 시험 9개가 통과했다. 읽기 HTTP 표본 936개와 OpenAPI 위반 반례 59개를 대조했다. 공급자 표본에서 JWS와 구매 토큰이 든 `data`는 구조만 남겨 검사기에 전달했다. 인증·서명·본문 길이는 원래 합성 요청으로 시험했다.
- TCP RST 이후 재전달 복구, PostgreSQL 실제 AppUser 잠금 대기, 접수와 적용의 지연 제약 커밋 실패, 상태 변경과 이전 임대 결과 폐기, 공급자 응답 유실과 acknowledge 재조회, sandbox 격리, 429 Retry-After 및 미확정 원문 보존을 확인했다. 앱의 대기 호출이 공급자 접수 용량을 대신하지 않는지 네 개 수신을 보류한 뒤 다섯 번째 요청의 503과 DB 행 부재로 검증했다.
- 전달 중복 조회는 JDBC 조회 1회·쓰기 0회·스토어 호출 0회이며 ACK는 17바이트다. 동시 동일 전달 두 건에는 조회 5회·쓰기 시도 2회가 관측됐고 유일 행 한 건을 유지했다. Google 미확정→적용 구간에서 읽기 37회·쓰기 15회로 Publisher 호출 3회를 관측했다. 미결속 소유 발견, 계정 임대에서의 pending 확인, active 재검증을 각각 수행한 조건이다.
- 합성 수신함 1,600행에서 40개 due를 만든 뒤 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`을 실제 런타임 역할로 실행했다. 전달 키는 `db_mem_05_9` Index Scan, 반환 1행·shared hit 3이다. due는 `db_mem_05_ix_1`과 `db_mem_07_8`, 반환 24행·shared hit 6으로 나타났다. 운영 처리량과 지연은 후속 환경에서 측정한다.
- JAR SHA-256은 `aa5260bd2be5b80057259f493d8f5a0edcb7f97006e717762443551a0baaa3a7`이다. 제품 클래스 765개를 컴파일 결과와 바이트 대조했다. 원본 DDL 4개와 JAR의 V1~V4는 인계와 해시가 일치한다. OpenAPI SHA-256은 `e54065a9f550e811d724e260fa51d88aefeb7187a626659d44183bd00dd2f237`, 전체 검사 입력 manifest SHA-256은 `b0163e1b5d32b991e4e24f48905090acee1dfddb0f2c26d09cb8150c80baa861`이다. 개별 DDL·Flyway·소스 해시는 `final-audit.json`과 `verified-inputs.sha256`에 있다.
- 전체 실행까지 전용 DB 21개 종료와 사용 포트 88개의 listener 부재를 확인했다. Docker 조회의 남은 컨테이너·볼륨은 0개였고 `BE/build/supabase-stage7`의 inode 73614874와 Git 인계 HEAD를 확인했다. 산출물은 `BE/build/reports/membership-provider-events-stage7`에 있다.


### 별도 경합 재검토

- `supplement-format`은 02:56:51~02:57:14 UTC에 종료 0이었다. `supplement-01`은 02:57:14~02:59:44 UTC에 종료 0이었으며 `formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest'`를 실행했다. 읽기 통합 110개 중 신규 공급자 시험 10개와 한글 문서·아키텍처 5개가 통과했다. 실패·오류·JUnit skip은 0건이다. HTTP 표본 949개와 위반 반례 59개를 확인했다. 전체 실행과 중복 합산하지 않는다.
- MEM-004의 검증 응답을 공급자 대역에서 보류한 상태에서 MEM-009와 MEM-006을 접수했다. 새 세대가 이전 관측을 무효화했고, 세 경로의 재처리가 한 확인 ID와 경제 거래로 합류했다. Google 교체 토큰의 검증된 선행 소유, 옛 토큰의 늦은 active 통지, 새 토큰의 구매자 모순에 대한 격리와 기존 혜택 유지도 확인했다. Apple은 신뢰한 인증서의 JWS라도 서명을 바꾸면 거절함을 추가 검증했다.
- 별도 검증 전에 바뀐 입력은 `ReadingApiIntegrationTest.kt` 한 파일이었다. 같은 제품 JAR·클래스 765개의 바이트를 다시 확인했다. 현재 검증 입력 282개의 manifest SHA-256은 `32af71fd0e5a67dd6d21a7b95a493002a7f24a6d2c7f978005cac1c142145adb`이며 `latest-verified-inputs.sha256` 및 `supplement-audit.json`에 연결한다. 추가 컨테이너 1개와 포트 13개를 닫아 총 전용 컨테이너 22개의 종료를 확인했다. 다른 자원 및 작업 트리·스테이징의 인계 경계를 보존했다.

## E. 실제 연동 인계

- Apple은 허용 앱·환경·Apple root·공식 자격 증명으로 운영/샌드박스의 통지 URL을 설정하고 환경별 TEST, 재전달·서명 키/신뢰 루트 전환, Get Notification History의 누락 페이지와 현재 상태를 비교한다. Google은 올바른 push audience 및 서비스 계정 IAM, RTDN topic/subscription 식별자, Publisher 권한, 양쪽 환경의 주문·linked token·ack 응답 유실을 실제 sandbox에서 확인한다.
- Google push 설정은 `app.membership.google-push.audience`, `email`, `subscription`을 사용한다. `local-origin`은 로컬/시험 루프백 전용이다. 실제 프로젝트·통지 URL·운영 비밀값의 발급과 등록은 후속이다. 구매 증거의 암호화 키와 검색 digest 키는 회전·기존 원장 조회의 이행을 각각 확인한다.
- FE는 서버 간 통지 API를 호출하지 않는다. 기존 MEM-002·005·007로 현재 자격과 확인된 결과를 읽고, 계정/화면 세대가 종료된 요청의 응답을 폐기한다. 위기 복구에서 Apple 이력, Google 현재 조회 및 MEM-006을 사용한 운영 대조와 기기 재설치·StoreKit finish 시험이 남아 있다.
- 후속 [MED-001 듣기 음성 후보 조회](BACKEND_AUDIO_VOICES_RESULT.md#audio-voices-20261214)는 이 묶음의 멤버십 원장과 QRY-03에서 현재 듣기 자격을 읽는다.
- 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10 판정은 [기존 실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md)에 남아 있다.


<a id="membership-provider-events-precommit-20261214"></a>

## F. 커밋 전 재검토

### 발견과 수정

| 규칙·계약 | 재현 | 수정·회귀 |
| --- | --- | --- |
| BE-TX-001/002·MEM-004/006/009 | Google의 결제 대기 취소가 일반 `pending`에 합류했다. 단독 통지가 종결되지 않았고, 교체 결제 취소 후 연결된 이전 구독 상태도 갱신되지 않았다. | 확인된 단독 취소 통지는 `ignored`로 종결하고 제출된 구매 증거는 `rejected`로 정리한다. 이전 토큰이 있으면 임대 거래 밖에서 동일 앱·환경의 최신 상태를 확인한다. 취소 토큰에 새 혜택이나 acknowledge를 만들지 않는다. 복원도 같은 취소 판정을 사용한다. [Google 구독 상태 계약](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptionsv2) |
| BE-TX-003·DB-MEM-05 | 늦은 응답을 폐기하고 작업을 재임대할 때 수신 행의 최초 세대가 실제 PostgreSQL에서 3에서 4로 바뀌었다. | 최초 접수 세대는 수신함에서 보존하고, 실행 시점 세대는 MEM-07 임대에서 검사한다. 이전 임대 폐기 뒤에도 실제 재처리와 원본 보존을 대조했다. |
| BE-SEC-001·API-SEC-001 | 두 공급자 경로의 폼 요청에서 Servlet 파싱이 먼저 실행되어 기대 415를 400으로 반환했다. | query 문자열 확인이 본문 파싱을 실행하지 않게 바꿨다. 인증된 Google 요청과 Apple 요청에 같은 미디어 유형 경계와 2MiB 제한을 재검증했다. |

`precommit-repro-01`은 03:03:41~03:05:34 UTC에 종료 1이었다. `integrationTest --tests '*ReadingApiIntegrationTest'`로 112개 중 위 네 반례의 실패를 확인했다. 오류·JUnit skip은 0건이었으며 검증 입력은 실행 중 일치했다. 공급자별 서명·앱 식별자·계정 결속, 잠금 순서, 커밋 전 ACK 차단, 거래 유일성, AEAD 전문 정리, DB 인덱스·migration을 함께 재검토했다. API 명세의 공통 413·415 목록 차이와 공식 스토어 연결 잔여는 앞 절에 기록한 범위를 따른다.


`precommit-format-01`은 03:05:45~03:06:03 UTC에 종료 0이었다. `precommit-focus-01`은 03:06:03~03:08:20 UTC에 종료 1이었다. 읽기 통합 112개, OpenAPI 표본 961개와 위반 반례 59개는 통과했다. 한글 문서 검사는 신규 상태 getter의 인접 KDoc을 지적했다. 불변 속성 초기화로 정리한 뒤 같은 범위와 전체 검사를 다시 실행했다. 기존 공급자 대역·전용 DB를 재사용하고 소스 변경 전후 실행을 각각 저장했다.


### 최종 전체 검사와 커밋 입력

`precommit-full-01`은 03:08:22~03:16:39 UTC에 확인한 Unix socket과 Corretto 21.0.5·PostgreSQL 17.12 전용 환경에서 실행했고 종료 0이다. 실행 전후 검증 입력 282개의 해시가 일치했다.

```sh
/usr/bin/caffeinate -di ./gradlew --no-daemon --continue formatCheck --rerun koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check --rerun bootJar --rerun
```

- 실제 JUnit 802개 통과. PostgreSQL 통합 716개, 단위 76개, 한글 KDoc 2개, 아키텍처 3개, migration 4개, schema comment 1개다. 실패·오류·JUnit skip은 각 0건이다. 읽기 통합 112개 중 공급자 시험 12개를 실행했고 실제 제품 매핑 97개, HTTP 표본 961개, OpenAPI 위반 반례 59개를 대조했다.
- 표시된 `UP-TO-DATE` 태스크는 `:prepareMigrations`, `:processResources`, `:processTestResources`, `:classes`, `:testClasses`다. 필수 게이트와 `bootJar`를 실제 실행했다. 자동 원격 환경 검사와 실제 공급자 접속은 별도 범위다.
- `bootJar` SHA-256은 `3809279f227acbf63e532ed0b81615f5c794a6d2657a01681c75cc584885f49c`이다. 제품 클래스 765개와 컴파일 결과를 바이트 대조했다. 원본 DDL·Flyway V1~V4 및 OpenAPI는 인계 해시와 일치한다. `precommit-final-audit.json`과 `precommit-verified-inputs.sha256`에 경로별로 기록했다. 검증 입력 manifest SHA-256은 `bf85d7db6fa581eeacaa159986db305270e87d7ae2fbe641688827b94869193b`이다. Git에 담는 입력 해시도 이 검증 근거로 사용했다.
- 이번 재검토 전용 DB 20개 종료, 사용 포트 84개의 리스너 부재, 전용 컨테이너 종료와 기존 Supabase 자료 보존을 확인했다. 조건부 9행·6사안과 실제 스토어·Supabase·FE·기기 연결 잔여는 앞 절의 범위를 유지한다.
