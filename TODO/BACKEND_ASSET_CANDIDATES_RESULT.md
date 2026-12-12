<a id="asset-candidates-20261212"></a>

# 서비스7 스물다섯 번째 묶음 · Unsplash 사진 후보

## A. 착수와 근거

- 착수 HEAD `8be1b7635261b4c19e95eb60a93deba5c0886f2f`는 `feat: add editor mention candidate API`다. `main...origin/main [ahead 27]`에서 스테이징·작업 트리가 비어 있었다. 최근 선행 커밋은 `77ca844`, `b276b26`, `c9b39fc`다. 파일을 편집하기 전에 대상의 Git 상태를 확인했다. 직전 전체 646개와 별도 재검토 138개는 멘션 인계의 근거다. [멘션 재검토](BACKEND_MENTION_RESULT.md#mentions-rereview-20261212)
- `Publishing a story`의 보관 PNG 04에서 Camera·Library·Unsplash 선택과 Cancel, 05에서 빈 검색과 사진가명이 있는 두 열의 탐색 목록, 06에서 선택 뒤 본문의 로딩을 직접 확인했다. 검색어가 들어간 공급자 응답, 페이지 전환, 오류·재시도, 사용 기록 성공은 세 화면에 수록되지 않았다. [보관 분석과 PNG](<../medium/flows/Home/Publishing a story/ANALYSIS.md>)
- FE `ImagePickerSheet`는 빈 입력에서 최초 조회하고 검색어·source·재시도 및 AbortSignal로 늦은 응답을 구분한다. `imageSource`의 로컬 비교와 임시 ID는 합성 표시 자료다. `StoryEditorScreen`은 선택 이후 별도 삽입 흐름을 시작한다. [FE 후보 선택](../FE/src/features/editor/ImagePickerSheet.tsx) · [삽입 흐름](../FE/src/features/editor/StoryEditorScreen.tsx)
- 공식 문서에서 `/photos`·`/search/photos`, Client-ID 헤더, 최대 30개, 목록의 Link와 검색 `total_pages`, demo 시간당 50건·승인 production 시간당 1,000건의 설명을 대조했다. 실제 프로젝트의 승인과 할당량은 CA-P01의 확인 범위다. [Unsplash API 문서](https://unsplash.com/documentation#pagination) · [공급자 한도 안내](https://help.unsplash.com/en/articles/3887917-when-should-i-apply-for-a-higher-rate-limit)
- 공식 안내의 핫링크·사진가 및 Unsplash 출처 연결·삽입 시 별도 사용 기록을 구분했다. 공급자 사진을 읽어 온 실제 자료나 공급자 키는 시험 자료로 사용하지 않았다. [핫링크](https://help.unsplash.com/en/articles/2511271-guideline-hotlinking-images) · [출처](https://help.unsplash.com/en/articles/2511315-guideline-attribution) · [사용 기록](https://help.unsplash.com/en/articles/2511258-guideline-triggering-a-download)

## B. 구현과 설계

- `REQ-WRITE-003`의 외부 사진 탐색 → AST-001 → `ImageCandidatesPage`·`ImageCandidate` → 초기화된 AppUser 확인 → assets application → Unsplash adapter → 실제 Spring/PostgreSQL·공급자 대역 시험을 연결한다. 원시 100 UTF-16 한도와 공통 중복 query·본문 정책을 적용한 뒤 NFC와 ECMAScript 공백 제거를 거친다. Spring HTTP·PostgreSQL의 계정 조회는 1회이며 외부 대기 전에 끝난다. [제품 Controller](../BE/src/main/kotlin/com/kostolany/server/assets/api/ImageCandidatesController.kt) · [조회 서비스](../BE/src/main/kotlin/com/kostolany/server/assets/application/ImageCandidates.kt) · [상세 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-001)
- 서버는 고정 공식 origin에 `/photos` 또는 `/search/photos`를 조합한다. 공급자 Link의 `next` 관계는 목록의 다음 페이지 존재 신호로만 쓰고 번호는 직접 증가시킨다. 검색은 정수 `total_pages`를 사용한다. 순서와 중복은 공급자 원본을 보존한다. 기존 페이지의 HMAC 바이트 형식을 유지하며 `unsplash-page-v1`은 정규화 q·계정·limit 해시와 번호를 결속한다. 공급자 자료가 변동할 수 있으므로 고정 스냅샷을 약속하지 않는다. [공급자 adapter](../BE/src/main/kotlin/com/kostolany/server/assets/infrastructure/UnsplashPhotosAdapter.kt) · [커서와 선택 토큰](../BE/src/main/kotlin/com/kostolany/server/assets/infrastructure/UnsplashCapabilities.kt)
- `account`가 프로필 사진 참조를 위해 이미 `assets`를 호출하므로, 검토 과정에서 반대 방향의 직접 참조를 제거했다. `assets`가 정의한 `AssetActorAccess`를 `account`의 어댑터가 구현하고 기존 `AccountAccess`를 호출한다. 이 방식은 기존 scope 통합과 같은 방향을 유지한다. [계정 연결](../BE/src/main/kotlin/com/kostolany/server/account/application/AccountAssetAccess.kt)
- `unsplash-selection-v1`은 기존 주입 서명 키를 사용한다. actor·editor 용도·검증된 제공자 ID·미리보기·치수·설명·출처·download_location 및 10분 만료를 결속한다. 사진 표시·사용 주소는 지정 HTTPS 호스트와 해당 ID의 공식 사용 경로를 확인한다. `download_location`의 원래 query는 서명 대상에 보존된다. 후보 DTO에는 별도의 사용 주소 필드를 두지 않는다. 공급자 메타데이터 크기로 토큰 상한 8,192자를 맞출 수 없는 경우 `502`로 거절한다. AST-002의 결과 재조회와 이미 접수된 명령의 replay가 처음 선택의 토큰 만료에 소급 영향을 받지 않는 조건은 후속 구현에서 검증한다.
- 앱 검색은 인스턴스별·계정별 UTC 고정 분 구간에 30건을 제한한다. 분 경계 양쪽에서는 연속 호출이 가능하며 여러 인스턴스를 합산하는 공통 읽기 제한은 운영 잔여다. 공급자 `429`는 확인 가능한 초 또는 HTTP-date를 초로 올림하고 유효한 헤더가 없으면 공식 시간당 한도에 근거해 3,600초를 안내한다. `503`에는 공급자가 제공한 유효한 대기 값을 보존한다. 응답 크기 1MiB, 연결 3초·전체 10초, 리다이렉트 금지와 서버의 명시적 추가 재시도 0회로 보호한다. 요청·응답 원문은 노출하지 않는다. [공통 제한 인계](BACKEND_ACCOUNT_RESULT.md#account-final-review)

## 규칙과 검증 범위

| 규칙·수용 기준 | 구현과 검증 근거 |
| --- | --- |
| `BE-ARCH-001`, `BE-SEC-001`, `API-SEC-001` | Controller → assets application → account 공개 권한 및 고정 Unsplash adapter, 실제 인증·입력·외부 요청·응답 및 거래 경계 시험 |
| `API-LIST-001`, `API-COMPAT-001`, `CA-AC11` | 원본 순서·페이지 신호·커서 변경·서명 호환, 소유자·용도·만료, 0건과 장애·429·OpenAPI 표본과 위반 반례 |
| `BE-QUERY-001`, `DB-INDEX-001` | 실제 제품 조회 횟수·공급자 호출 수 및 전송 바이트, 기존 AppUser 자연 키 조회 사용과 DB 무변경 |
| `BE-DOC-001`, `DB-MIG-001`, `DB-DOC-001` | 첫 줄 한글 KDoc, V1~V4 마이그레이션·스키마 주석, 원본 및 JAR 대조 |

## 실행 환경과 중간 수정

- `BE/`의 Corretto 21.0.5 및 Gradle Wrapper 8.14.3을 사용했다. 로컬 Docker 28.5.1의 `unix:///Users/jaegeunsong/.docker/run/docker.sock`을 `DOCKER_HOST`로 지정하고 `DOCKER_CONTEXT`를 해제했다. 사용한 `docker.io/library/postgres:17.12-bookworm`의 이미지 ID는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. 최초 확인에서 컨테이너·볼륨은 각각 0개였고 `BE/build/supabase-stage7`이 존재했다.
- `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`로 시험이 전용 `kostolany_integration_stage7` DB를 띄우고 명시적으로 종료한다. 전용 컨테이너의 `/var/lib/postgresql/data`를 사용하고 DB·Spring·Auth/JWKS·Unsplash 대역은 loopback 임시 포트에 바인딩한다. `fixture_admin`이 합성 시험 행과 선행 Auth 객체를 준비하고 `foundation_migration`과 `foundation_runtime`의 역할을 분리한다.

| 실행 | 2026-12-12 UTC | 결과 |
| --- | --- | --- |
| `b-01` | 02:08:30~02:09:08 | `formatCheck compileKotlin` 중 공유 수집기 추출 후 기존 Auth 파일 끝의 공백 오류로 종료 1. 불필요한 빈 줄을 제거했다. |
| `b-02` | 02:09:25~02:10:05 | 같은 명령에서 포맷 통과. 페이지 키 검증에 쓰는 Base64 import 누락으로 컴파일 종료 1. import를 복구했다. |
| `c-01` | 02:13:51~02:17:27 | `formatCheck koreanDocCheck architectureTest test integrationTest`에서 단위 시험 통과. 시각을 제어하는 익명 객체의 인접 한글 KDoc 검사 실패로 종료 1. 문서화한 명명 클래스와 계정 port 방향을 적용했다. 실제 DB 시험은 이 실행에서 미실행이다. |
| `c-02` | 02:17:53~02:21:17 | 같은 gate에서 assets·account·draft 통합 클래스 3개를 선택해 종료 0. 단위 74, 통합 69, 아키텍처 3, 한글 문서 2로 JUnit 148개가 통과했다. 실패·오류·JUnit skip은 각각 0이다. AST-001 대역의 DB 55001·Spring 63681/63685·JWKS 63670·Unsplash 63671을 종료했다. |
| FE 기준선 | 02:14:09~02:15:30, 02:21:25~02:21:36 | `FE/`에서 `node_modules/.bin/jest --runInBand --no-cache --watchman=false --runTestsByPath src/features/editor/ImagePickerSheet.test.tsx src/features/editor/editorImages.test.ts` 실행. BE 검사와 겹친 첫 실행에 5초 timeout 2건과 예정된 비동기 결과를 찾지 못한 실패 1건이 있어 23/26·종료 1이었다. 옵션·FE 소스·제한 시간을 유지하고 BE 검사 종료 후 재실행해 26/26·종료 0이었다. 최초 실패의 원인은 확정하지 않았다. |
| `full-01` | 02:22:06~02:30:42 | `./gradlew --no-daemon --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar` 종료 0. Spring에 등록된 제품 API 79/115개를 확인했다. AST-001의 DB 55004·Spring 64914/64917·JWKS 64905·Unsplash 64906을 종료했다. |

명령 원문·입력별 SHA-256·JUnit XML·비용은 `BE/build/reports/asset-candidates-stage7/`에 저장한다.

## C. 기능별 격리 증거와 비용

- AST-001 Spring HTTP 시험 7개가 실제 PostgreSQL과 통제 공급자 대역으로 통과했다. 75개 HTTP 표본과 OpenAPI 반례 113개를 확인했다. Auth·전송 오류와 설정 누락에서 대역 호출이 늘지 않았다. 목록과 정규화 검색·다음 번호 재구성, 순서와 중복 유지, 커서 변조·계정·검색 조건 불일치, 선택의 변조·계정·용도·만료를 대조했다. [HTTP 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt) · [만료 및 기존 커서 호환 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidateRulesTest.kt)
- 빈 결과, 429의 정수 초와 누락 시 대체 값, 503의 HTTP-date, 비정상 응답과 제한 초과, 리다이렉트 금지, 부분 본문 지연에 대한 전체 timeout을 실제 HTTP로 확인했다. 부분 본문을 멈춘 동안 별도 DB 연결에서 `foundation_runtime`에 열린 대기 트랜잭션 0건을 확인했다. 한 계정의 31번째 요청은 공급자를 호출하지 않고 429를 반환했고, 별개 계정의 첫 조회는 허용했다. 조회 전후 자산·준비·hold·참조·receipt·outbox 행 수는 일치했다.
- PostgreSQL 17.12·UTF8의 runtime에서 기본 20개는 29,209B, 최대 30개는 43,829B였다. 둘 다 JDBC 시도·성공 각각 1회와 Unsplash HTTP 1회였다. 호출한 DB SQL은 기존 AppUser 자연 키 조회이며 새 SQL·인덱스 판단은 없었다. `foundation_runtime`에 계정 SELECT 권한이 있고 `app` CREATE·`auth` USAGE 권한은 없음을 확인했다. 이 수치는 합성 대역의 한 차례 측정이며 운영 지연 시간과 처리량은 CA-E01에서 확인한다. [측정 원본](../BE/build/reports/asset-candidates-stage7/c-02/measurement.json)

## D. 회귀·패키지·정리

- `full-01`에서 JUnit 657개를 실제 실행했다. 단위 74개, 통합 573개, 아키텍처 3개, 한글 문서 2개, migration 4개, schemaComment 1개이며 실패·오류·JUnit skip은 각각 0이다. 이전 646개 및 재검토 138개는 별도 이력이다. 계정 사진 보호, 초안/발행 사진 참조, 멘션 후보와 기존 커서 호환도 확인했다. AST-001의 HTTP 표본 75개·위반 반례 113개와 기본·최대 페이지 비용을 재현했다. 변경한 검사기의 `node --check`와 `git diff --check`가 통과했다. Gradle 플러그인 설정 검사의 `SKIPPED` 및 Java `NO-SOURCE`와 `testClasses`의 `UP-TO-DATE`를 JUnit 실행과 구별했다. 기존 K1 API 폐기 예정 경고가 있었다. `supabaseTest`는 실행 범위 밖이다.
- `bootJar`를 재생성해 제품 클래스 512개를 컴파일 결과와 바이트 단위로 확인했다. 실행 전후와 현재 입력 228개가 일치했으며 매니페스트 SHA-256은 `63f1d9c2d77ed7baffe22a394f7a20e3ed92c7ce56b3f1578e94b319ac8a7d44`, JAR SHA-256은 `d9fe3d94839b574e6f1eca194d83b518f04e5d7a0284453ea84ab44165ce31e3`다. 원본 DDL·OpenAPI·FE/Web/보관 medium은 착수본과 일치하고 패키지 V1~V4는 기존 해시와 일치한다. [파일 및 실행 감사](../BE/build/reports/asset-candidates-stage7/final-audit.json)
- 기능별 전용 DB 3개와 전체 실행의 18개를 모두 종료했다. 실행 중 `docker inspect`로 127.0.0.1 포트와 `/var/lib/postgresql/data` 볼륨을 확인했다. 종료 후 관측 임시 포트 57개에 리스너가 없었고 로컬 Docker 컨테이너와 볼륨은 각각 0개이며 기존 `BE/build/supabase-stage7`을 보존했다. HEAD는 인계 커밋이며 스테이징은 비어 있다.

## 실제 연결과 후속

- FE adapter는 검색어 변경·Cancel·계정 전환에 요청 세대를 결속하고 늦은 응답을 폐기한다. provider ID로 페이지 중복을 제거하고 0건·오류·Retry-After를 구분한다. 현재 선택의 토큰이 만료되면 검색과 선택을 다시 진행한다. 후보 ID는 앱의 Asset ID와 수명이 다르며 실제 본문 삽입은 AST-002 이후 준비·검증된 ID에 연결한다. 미리보기의 공급자 URL과 사진가·Unsplash 링크를 표시한다.
- AST-002는 토큰 검증 후 준비 키·Asset·선택 사용 기록의 원자성, 같은 명령의 재확인, 로컬 준비·Storage 권한 경계를 별도로 구현한다. 공급자 승인 요청·실제 키·전송 결과·Supabase/Auth/Storage·FE·기기 연결 및 운영 합산 제한은 후속 근거가 필요하다. 영속 오프라인 권리인 CA-P03과 조건부 9행·6사안 `CA-P03`, `MM-P01`, `MM-U01`, `NS-U01`, `NS-U02`, `NS-U03`을 유지한다. `CA-F17`과 `MM-F15`는 같은 `CA-P03`이다. 서비스8~10은 미착수다.

<a id="asset-candidates-rereview-20261212"></a>

## 추가 재검토와 커밋 인계 · 2026-12-12 KST

- 재검토 착수 HEAD는 `8be1b7635261b4c19e95eb60a93deba5c0886f2f`였다. 스테이징 없이 작업 트리에 남아 있던 AST-001의 20개 파일을 확인했다. 편집 직전에 대상 상태를 다시 확인했고 제품 수정은 Unsplash adapter, 시험 수정은 AST-001 통합 시험에 적용했다.
- 공급자가 `429`와 `Retry-After`를 먼저 전송하고 본문을 닫지 않으면 기존 구현이 본문 완료를 기다리다가 `503`으로 바꾸는 현상을 실제 HTTP에서 재현했다. `rereview-repro`는 `BE/`에서 `./gradlew --no-daemon integrationTest --tests 'com.kostolany.assets.ImageCandidatesIntegrationTest.preservesRetryAfterWhenProviderErrorBodyStalls'`를 실행했고 02:34:02~02:34:37 UTC에 종료 코드 1이었다. 같은 실행에서 성공 표본이 없어 클래스 종료 시 OpenAPI 검사기도 실패했다. 재검토 시험에는 유효한 빈 목록 응답을 추가했다.
- 실패 응답은 헤더를 확보하면 본문 스트림을 닫는다. `429`와 `503` 양쪽에서 대역이 본문을 열어 둔 동안 `Retry-After`와 응답 코드를 확인한다. 성공 본문의 바이트 제한과 전체 대기 제한은 계속 시험한다. `API-SEC-001`과 `CA-AC11`의 오류 분기를 대조했다. [JDK 응답 본문 처리 계약](https://docs.oracle.com/en/java/javase/21/docs/api/java.net.http/java/net/http/HttpResponse.BodySubscribers.html#ofInputStream())
- `API-LIST-001`의 목록 페이지 신호를 다시 대조했다. 인용된 쉼표와 이스케이프가 있어도 실제 `rel=next`를 읽으며 인용된 설명 속 문구와 다른 자원에 적용되는 `anchor`의 관계는 페이지 신호에서 제외한다. 외부 링크 주소는 실행하지 않고 기존 로컬 페이지 번호와 서명 문맥을 사용한다. [RFC 8288의 Link 계약](https://www.rfc-editor.org/rfc/rfc8288.html#section-3) · [재현 및 회귀 시험](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt)
- `rereview-01`은 같은 `BE/`와 고정 JDK·Docker 설정에서 `formatCheck koreanDocCheck architectureTest test integrationTest`를 실행했다. integrationTest는 `ImageCandidatesIntegrationTest`, `AccountApiIntegrationTest`, `DraftApiIntegrationTest`를 지정했다. 02:36:44~02:39:18 UTC에 종료 코드 0이었고 단위 74개·통합 70개·아키텍처 3개·한글 문서 2개가 통과했다. 실패·오류·JUnit skip은 각각 0이다. AST-001의 실제 HTTP 표본 78개를 기존 OpenAPI와 대조했고 위반 반례 115개를 거절했다. 명령 원문과 XML은 `BE/build/reports/asset-candidates-stage7/rereview-01/`에 있다.
- `rereview-full`은 `full-01`과 동일한 전체 명령으로 02:39:32~02:51:01 UTC에 실행했다. `integrationTest`의 574개 중 1개가 실패해 종료 코드 1이었다. 본문 지연 회귀에서 `429`가 다시 `503`으로 나타났다. format·문서·아키텍처·단위는 통과했고 `bootJar`는 생성됐으며 `migrationTest`·`schemaCommentTest`·`check`는 미실행이다.
- 첫 수정의 `BodySubscriber` 변환 콜백에서 스트림을 닫으면 HTTP 응답 객체가 완성되기 전에 chunked 전송 오류가 발생할 수 있었다. 동일 Corretto의 독립 loopback 재현에서 콜백 안에서 닫을 때 `IOException`으로 32개 중 12개가 실패했다. 응답 객체를 먼저 받은 뒤 닫는 경우 32개가 통과했다. 제품에서 헤더 분류와 본문 정리 순서를 바꾸고, 잘못된 미디어 타입의 `200`은 본문이 멈춰도 `502`가 되는 분기를 추가했다. 시험 대역은 본문 일부를 내려보낸 뒤 latch로 완료를 막는다. 진단 명령은 해당 JDK의 `bin/java BE/build/reports/asset-candidates-stage7/SupplierTransportProbe.java`이며 출력은 `supplier-transport-probe.log`에 있다.
- `rereview-full-02`는 `BE/`에서 `./gradlew --no-daemon --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`를 02:51:11~03:01:11 UTC에 실행해 종료 코드 0을 얻었다. 단위 74개·통합 574개·아키텍처 3개·한글 문서 2개·migration 4개·schemaComment 1개로 총 658개가 통과했다. 실패·오류·JUnit skip은 각각 0이다. Gradle의 `checkKotlinGradlePluginConfigurationErrors`는 `SKIPPED`, `testClasses`는 `UP-TO-DATE`였고 실제 DB 시험과 `bootJar`는 실행했다. 이전 전체 657개와 이번 실행을 구분한다.
- 등록 제품 API 79/115개와 AST-001 통합 시험 8개를 확인했다. 실제 HTTP 표본 79개와 OpenAPI 위반 반례 115개를 대조했다. 원본 순서·계정에 결속한 커서·용도와 만료가 있는 토큰·권한 오류·쓰기 부작용을 회귀했다. `BE-QUERY-001`·`DB-INDEX-001` 대조에서 기본 20개와 최대 30개는 JDBC 시도·성공이 각 1회, 공급자 HTTP 대역 호출 1회이며 응답 크기는 각각 29,209B·43,829B였다. 기존 계정 조회를 재사용했고 SQL·인덱스 변경은 없다. [격리 측정 원본](../BE/build/reports/asset-candidates-stage7/rereview-full-02/measurement.json)
- 이전 전체 실행의 검증 입력과 비교해 제품 adapter와 AST-001 통합 시험만 달라졌다. 이번 실행 전후 및 현재의 입력 228개가 일치한다. 입력 매니페스트 SHA-256은 `e980ac99882dfe56776a6f81ecbfaaf9a4b1012fdfe858d9a793f05fb27d5b56`, 재생성한 JAR SHA-256은 `c7161715494fce305fd1fa8a82d221f3cd96d6420d008003db753d964d4d5fb5`다. 제품 클래스 513개가 컴파일 결과와 바이트 단위로 일치한다. 원본 DDL·OpenAPI·FE/Web/보관 medium을 보존했으며 패키지의 V1~V4도 기존 적용 파일과 해시가 같다. [소스·DDL·패키지 감사](../BE/build/reports/asset-candidates-stage7/rereview-final-audit.json)
- 최종 실행의 전용 DB 18개를 모두 종료했다. 이번 및 이전 AST-001 실행에서 관측한 임시 포트 157개에 리스너가 없고 로컬 Docker 컨테이너와 볼륨은 각각 0개다. `BE/build/supabase-stage7`은 보존했다. 실제 Unsplash·Supabase/Auth/Storage·FE·기기 및 운영 인스턴스 간 합산 제한은 후속 검증 범위다.

다음 묶음의 준비 접수, 로컬 서명 업로드 권한, Unsplash 선택 증거는 [AST-002 사진 자산 준비](BACKEND_ASSET_PREPARATION_RESULT.md#asset-preparation-20261212)를 따른다.
