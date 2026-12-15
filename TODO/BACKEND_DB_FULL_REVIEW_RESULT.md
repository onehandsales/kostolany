# 서비스7 백엔드·DB 전체 재검수

<a id="backend-db-full-review-20261215"></a>

## A. 범위와 착수 근거

2026-12-15 사용자 승인 범위는 서비스7 전체 백엔드·DB의 독립 재검수, 확정 계약 안의 수정과 격리 검증이다. 마지막 STA-003만 검토하지 않는다. 실제 공급자·운영 DB·FE/기기 연결, 정책 확정, 배포, Git commit/push는 수행하지 않는다. 과거의 115개·900개 수치를 이번 실행 결과로 전용하지 않는다.

- 착수 HEAD `5ad2da89b7f24770358ae9298876d985c2ce6a19`, `feat: add conditional reading measurement intake`. 착수 스테이징·미커밋·미추적 변경 없음. `main`의 기존 로컬 커밋과 원본 이력을 보존한다. 각 수정 직전 대상의 상태와 diff를 다시 확인한다.
- 적용 `AGENTS.md`는 저장소와 상위 경로에서 발견되지 않았다. COMMON·BACKEND_AGENT·DB_AGENT와 관련 FRONT_AGENT 규칙, PROJECT_SCOPE의 승인 범위, 상세 계약을 적용한다.
- 착수 추적 파일 1,771개의 SHA-256과 상태는 `BE/build/reports/full-review-stage7/baseline.json`에 보존했다. 이전 결과 문서의 실패·수정·재실행 기록은 삭제하거나 현재 수치로 치환하지 않는다.
- 전수 목록은 `inventory.json`, `api-inventory.tsv`, `source-boundaries.json`, `test-inventory.json`이다. API 115개, 원본 DB 테이블 73개·컬럼 831개, 제품 Kotlin 파일 282개를 목록화했다. 아래 별도 표에서 경로·업무·DB·실제 시험과 미구현 운영 작업을 구분한다.

이 검수의 전수 범위는 API 계약/등록/실제 성공 표본, 소스의 모듈·계층·선언·SQL 원본 연결, DB catalog와 적용 이력이다. 보안·상태 전이·경합은 아래 명시한 부정·경계·실패 시험과 소스 검토 범위에서 판정한다. 모든 입력 조합·모든 CHECK의 독립 반례·운영 부하·모든 원본 화면을 재실행했다고 해석하지 않는다.

## B. 설계·업무 경계 대조

요구/계약 원본은 `AGENT/DESIGN/FUNCTIONAL_SPEC`, `API_OUTLINE`, `DB_API_DETAIL`, 통합 `openapi.json`, 원본 DDL, `validation/traceability.json`이다. 각 API의 요구 ID·DB ID·상세 문서·Controller/handler·통합 시험을 전수 목록에 결속했다. 요구 80개 중 공통 NFR 9개는 개별 보관 화면과 일대일 대응하지 않으며, REQ-WEB-001~003은 모바일 FE 원본 링크를 만들지 않고 WEB.md의 별도 범위를 유지한다. 제품 JPA Entity는 없으며 업무 저장은 blocking JDBC다. migration 검증용 Entity와 `/_test/*` 경로는 제품 등록에서 제외한다.

| 검토 영역 | 구현의 원본·조율 경계 | 실제 회귀와 검토 초점 |
| --- | --- | --- |
| 인증·계정·프로필·온보딩 | shared 검증 신원 → account application → account 원본; Auth HTTP는 adapter | Account/Onboarding HTTP, 잘못된 Bearer·미초기화·동시 bootstrap·가상 기본값·현재 이메일; JWT의 subject/session과 AppUser 권한을 분리 |
| 관계·차단·음소거·숨김 | community 공개 계약, actor 잠금, 최소 receipt; scope는 library | Relationship/HiddenStory, 동시 최초 저장·CAS·세션별 Undo·차단/Follow 원자성·응답 유실 |
| 목록·항목·메모·강조·이력 | collections 조율 → library 원본, reading의 현재 접근 | Library HTTP, incarnation·전체 순서·집합 CAS·삭제 세대·현재 결과 replay; 방문 이력과 통계 인정 분리 |
| 토론·댓글·반응·신고 | collections → community 원본, content/library 대상 잠금 | Library HTTP의 실제 FK 대기·deferred commit 실패·최소 receipt·서버 작성자 판정·부모/자식 보존 |
| 공개 신원·피드·검색·토픽 | discovery → 공개 application/query·catalog; batch projection | PublicIdentity HTTP, Block/Mute/Unlisted 경계·정렬·snapshot cursor·공개 회원 표시·응답 상한 |
| 초안·발행·본문 | content가 revision/문서 참조 원본, reading 조율 | Draft/Reading HTTP, 불변 표현·구절 UTF-16·본문 버전·발행 receipt·프로필/초안/발행 사진 보호 이전과 rollback |
| 사진 | assets가 preparation/asset/hold, reading이 참조 문맥 조율 | ImageCandidates HTTP, 실제 바이트·metadata 제거·hash·서명·lease·hold·만료 커밋·권한 철회 뒤 늦은 서명 폐기 |
| 공유 | sharing 조율, FriendLink 검증 공개 interface | Reading HTTP, 일반 주소·5종 대상·구절·현재 접근·원래 grant/key/origin으로 결과 복구·Member의 Friend 오인 차단 |
| 멤버십 | membership의 단일 QRY-03·검증 거래·구독 원본 | Reading/PublicIdentity HTTP, 구매/복원/inbox 합류·세대·부분 성공·현재 자격과 과거 confirmed 분리·다른 스토어 구간 보존 |
| 듣기·음원·오프라인 | media 조율 → membership/reading/assets 공개 경계 | Reading HTTP, 논리 음성 설정·불변 입력/분할·유료 작업 unknown 복구·검증 파일·JCS·권한/전체 snapshot 재검사·완전 전달 |
| 알림·선호·기기·Digest | notification 원본, 목적지 공개 계약 | Reading HTTP, inbox snapshot·readProof/세션·읽음 단일 감소·17필드 CAS·설치 proof/세대·challenge 원자성·각 페이지 현재 접근 |
| 통계·조건부 관찰 | analytics 읽기 snapshot/접수 원본, 인정/집계와 분리 | Reading HTTP, UTC 경계·null/검증 0·고정 집계 세대·미설정 503/무행·합성 관찰 접수·본문 GET 무변경 |

소스 전체의 import·transaction 선언·SQL 참조는 `source-boundaries.json`, 실제 bytecode 의존 방향과 순환 및 금지 의존의 반례는 `ArchitectureTest`에서 검증한다. application의 같은 모듈 repository 사용과 다른 모듈 공개 application/query 사용을 구분한다. 소유 모듈의 읽기 projection SQL은 테이블 복제나 다른 모듈 repository 직접 호출로 표현하지 않는다.

FE의 AuthProvider, MembershipProvider, ListeningProvider, DownloadProvider, NotificationProvider와 관련 세대/계정 경계를 현재 소스에서 확인했다. 실제 공급자 adapter 대신 mock source를 쓰는 기존 경로는 FE 기능의 부재가 아니라 실제 연결 잔여다. 이번 직접 시각 대조는 보관 `Logging in` 로그인 화면과 `Subscribing to Medium` 구매 완료 화면이다. 나머지 화면 근거는 전수 요구 추적 및 이전 결과의 원본 링크를 대조한 범위이며, 200개 고유 화면을 이번에 전부 다시 열었다고 주장하지 않는다. 보관 Facebook은 PROJECT_SCOPE의 명시 제외, 보관 가격·성공 팝업은 실제 결제 근거가 아니다.

## C. DB와 적용 상태

원본 `000_prerequisites` → `010_confirmed_structure` → `020_conditional_measurement` → `030_internal_support`를 새 격리 DB에 적용했다. 실제 catalog에서 모든 831개 컬럼의 이름·타입·nullable·기본값·collation, 173개 FK의 열/대상/삭제 동작·deferral을 대조했다. 73개 테이블의 PK/UNIQUE/CHECK 합계 616개와 명시 인덱스 154개의 개수를 확인했다. 이 개수 대조 자체를 모든 CHECK 논리의 독립 반례라고 부르지 않는다.

- 원본 검증 도구를 Docker 실행 adapter로 연결한 `database_audit.py`는 전용 DB만 사용했다. 42개 SQLSTATE 부정 사례, 실제 PostgreSQL 대기를 관측한 독립 연결 경합 5개, 검증 장치 mutation 반례 6개를 실행했다. 복구 DB에서 처음부터 다시 적용한 catalog 검사를 포함해 assertion 1,762개가 통과했다. 중복 catalog assertion을 독립 기능 시험 수로 세지 않는다.
- 핵심 반례: NOT NULL/NFC/배열 null·unknown JSON, 다른 소유 revision/FK, 잘못된 사진 상태, 오디오 lease·부분 완료·늦은 세대, 토큰 활성화 조건, 측정 sequence/coverage·집계 완료 근거. 실제 FK·CHECK·UNIQUE 오류와 commit rollback을 사용했다.
- 경합: 동일 digest slot, sequence 할당/rollback, CAS, 발행 잠금/결과 복구, 작업 부모 잠금/삭제 경합. `pg_blocking_pids`와 별도 최종 조회를 확인했고 sleep 또는 응답 순서를 commit 근거로 사용하지 않았다.
- Spring의 Flyway V1~V4 적용은 `DatabaseIntegrationTest`·`MigrationTest`·`MigrationSourceTest`로 별도 실행했다. 원본 SQL을 준비한 migration과 비교하고 적용 이력·checksum·런타임 역할·변경 불허를 확인한다. 원본 DDL과 기존 checksum은 수정하지 않았다. 신규 migration도 만들지 않았다.
- 정규화된 원본과 파생 자료를 분리한다. `command_receipt`는 최소 명령 증거, `verified_transaction`은 경제 거래, `provider_event`는 전달 수신함이다. `recognized_measurement`·집계 테이블의 존재는 인정/집계 worker의 운영 구현 근거가 아니다. DB 객체별 제품 참조와 운영 후속 여부는 전수 목록에 남긴다.

DB 설계와 실제 격리 적용은 수행된 상태다. DB 설계만 또는 API 명세만 존재하는 상태가 아니다. 실제 Supabase schema/role/RLS/Storage 및 운영 migration 배포는 이번 검수의 증거에 포함되지 않는다.

## D. 발견·재현·수정 이력

| ID·심각도 | 재현 및 영향 | 규칙/계약 | 조치와 검증 |
| --- | --- | --- | --- |
| F01 중간 | 실행 중인 `public-identity-contract.cjs`가 Test 입력/해시 목록에서 빠져 변경 후 UP-TO-DATE 판정과 검증 provenance가 부정확 | QLT-GATE-001·QLT-TEST-002·API-COMPAT-001 | 검사기 fileTree와 전체 상세/규칙 문서를 입력에 포함. 누락 반례 시험의 수정 전 실패와 수정 후 통과를 `repro-01`/`repro-02`에 보존 |
| F02 중간 | 최대 version 구매 의도 24개가 매번 같은 due 창을 차지해 다음 계정 구매 검증이 시작되지 않음 | BE-TX-002/004·BE-PIPE-004, MEMBERSHIP_MEDIA §5 버전 상한 | 원문·상태·버전 보존, 임대/다음 시도 제거와 안전한 내부 경보로 보류. `repro-01`에서 다음 계정 진행 실패, `repro-02`에서 실제 거래 확정 통과 |
| F03 중간 | 정상 대기 조회 횟수가 첫 공급자 실패의 연속 실패 횟수로 취급되어 첫 실패가 10회로 저장됨. 구매 경로의 10회/1시간 및 Google ack 기한 불명/경과·실패 경보 누락 | QLT-OPS-001·MEMBERSHIP_MEDIA §5 | 마지막 오류 유무로 연속 실패를 구분하고 장기 미확정 및 ack 경보를 추가. 공급자 기한을 관측 시각+3일로 추정하지 않고 현재 상태 재조회와 원래 구매 결과는 유지. `repro-02`에서 기대 1/실제 10 실패. 수정 후 검증은 아래 실행 기록에 연결 |
| F04 중간 | 로컬/Unsplash의 버전 상한 준비·자산 16개가 후보를 차지해 다음 계정은 verifying에 머묾. 로컬 사진의 개별 claim commit 실패도 다음 후보를 막음 | BE-TX-002/004·BE-PIPE-004 | `repro-03`의 신규 3개 실패 중 로컬 시험은 staging fixture를 보완하고 `repro-local-corrected`에서 수정 전 코드로 다시 검증했다. due 조회에서 상한 원본을 제외하고 보호/선택 event를 보존. 로컬 claim 실패는 rollback 후 다음 후보의 별도 거래로 진행. 기존 1,500행 계획과 새 원본 보존 시험으로 영향 재검증 |
| F05 낮음 | README 구조 설명이 25 Controller·70 API 및 worker 후속 상태로 남아 최신 구현과 모순 | ENG-DESIGN-001·QLT-DONE-001 | 현재 역할·48개 제품 Controller·115개 경로·격리 worker와 운영 미연결 경계를 갱신하고 과거 실행 이력은 보존 |
| F06 중간·추가 재검토 | 로컬/Unsplash 준비가 5회 소진돼도 경보 없음 | CONTENT_ASSETS §5.4·QLT-OPS-001 | K절의 수정 전 실패·보호 보존·무추가 호출·안전 로그 검증 참조 |
| R01 높음·미해결 | 활성/유예 구독 주기 재조회와 Apple 누락 이력 보충이 현재 worker에 연결되지 않음. 통지 누락 시 최신 상태 수렴 공백 | MEMBERSHIP_MEDIA §5·BE-PIPE-004·QLT-DONE-001 | F절에 제품 미구현과 영속 진행 원본/migration 결정안을 기록. 실제 키 연결만 남은 것으로 분류하지 않고 전체 업무·운영 완료 판정 보류 |

수정 위치와 직접 회귀(제품은 `BE/src/main/kotlin/com/kostolany/server`, 시험은 `BE/src/test/kotlin/com/kostolany` 기준):

| 발견 | 제품·검사 위치 | 실패를 재현한 시험 |
| --- | --- | --- |
| F01 | `BE/build.gradle.kts`의 `verificationSources` | `foundation/FoundationContractTest.executedContractScriptsAreRecordedInputs` |
| F02 | `membership/application/PurchaseVerificationWork.kt`의 `claim`, `membership/infrastructure/PurchaseWorkRepository.kt`의 `parkVersionExhausted` | `reading/ReadingApiIntegrationTest.purchaseVerificationParksExhaustedVersionsWithoutStarvingOtherAccounts` |
| F03 | 같은 파일의 `failed`/`reportUnresolved`/`claimAcknowledgement`/`acknowledgeOnce`, 저장소의 작업 투영/실패 기록 | `purchaseVerificationReportsRetryAgeAndAttemptsWithoutLeakingEvidence`, `purchaseAcknowledgementReportsUnknownDeadlineAndProviderFailure` |
| F04 | `assets/infrastructure/LocalPhotoWorkRepository.due`, `UnsplashPreparationRepository.due/expired`, `assets/application/LocalPhotoVerificationWorker.claim` | `assets/ImageCandidatesIntegrationTest.localPhotoExhaustedCandidatesDoNotStarveOtherAccounts`, `unsplashExhaustedCandidatesDoNotStarveOtherAccounts`, `localPhotoClaimFailureDoesNotBlockOtherPreparations` |
| F05 | `BE/README.md` 구조·현재 상태와 EXECUTION_PLAN 연결 | 전체 등록 집합·282파일 inventory와 문서 대조 |
| F06 | `assets/application/LocalPhotoVerification.stall`, `UnsplashPreparation.stall` | `localPhotoRetryExhaustionEmitsSafeAlert`, `unsplashPhotoRetryExhaustionEmitsSafeAlert`; 실제 실패 5회와 소실 claim 회수 |
| R01 | `membership/application/PurchaseVerificationWork.kt`·`MembershipReconciliationWork.kt`·`ProviderEventWork.kt`의 현재 due 소비 범위, `MEMBERSHIP_MEDIA.md` §5 | 코드/원본 필드/후속 기록 대조에서 미구현 확인. 없는 worker의 성공 시험을 만들거나 있다고 주장하지 않음 |

API 등록 검사는 과거처럼 개수만 세지 않고 실제 Spring의 메서드/경로 집합을 OpenAPI 전체 집합과 비교한다. 테스트 기대값을 완화하거나 제품 검증 우회 설정을 추가하지 않는다. 부정 시험은 합성 원본과 전용 DB의 실패 주입을 사용하고 trigger·worker·연결은 종료한다.

## E. 실행 환경·검사 기록

실행 전에 확인한 Unix socket은 `/Users/jaegeunsong/.docker/run/docker.sock`이며 `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`만 사용했다. Docker client/server 28.5.1, 고정 이미지 `docker.io/library/postgres:17.12-bookworm`, 이미지 ID `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`다. Corretto 21.0.5와 Gradle Wrapper 8.14.3을 명령별로 선택했다.

- Spring 통합 DB는 `kostolany_integration_stage7`, 별도 DDL 검증 DB는 `kostolany_integration_review`. PostgreSQL 17.12·UTF8, `fixture_admin`/`ddl_owner`/`foundation_migration`/`foundation_runtime` 역할의 목적과 실제 권한을 분리했다. 제품 runtime은 superuser·DDL 권한이 없다.
- PostgreSQL 데이터는 이번 container의 `/var/lib/postgresql/data`, 원본 검증 container는 tmpfs다. DB·Spring·JWKS·공급자 대역은 127.0.0.1 임시 포트다. DDL 검증 DB의 실제 포트는 51513이었으며 종료했다. Spring 시험의 실제 각 포트는 suite XML의 fixture endpoint 로그에 남긴다.
- 명령은 BE에서 `JAVA_HOME=<Corretto21.0.5> DOCKER_HOST=<확인한 Unix socket> KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true python3 build/reports/full-review-stage7/run.py <label> ...`로 실행했다. runner는 caffeinate로 검사 중 절전을 방지하고 정확한 argv·UTC 시작/종료·종료 코드·전후 입력 해시를 남긴다. `.gradle` 캐시·기존 Supabase 자료·다른 프로세스는 정리 대상이 아니다.

| 실행 | UTC 시각·종료 | 실제 결과 |
| --- | --- | --- |
| baseline-full | 02:19:15~02:31:02 · 0 | 요청한 전체 검사 세트 새 실행, JUnit 900/900, 실패·오류·skip 0. PostgreSQL 통합 808. 16 task 중 9 실행·7 UP-TO-DATE. Kotlin plugin SKIPPED와 NO-SOURCE는 JUnit skip과 별개 |
| database | 02:26:44 기록 · 0 | 원본 DDL 별도 적용·catalog·부정/경합·복구/검사기 mutation 통과. 전용 자원 정리 |
| repro-01 | 02:32:19~02:37:33 · 1 | Foundation 1개 중 누락 반례 실패, Reading 205개 중 버전 상한 후보 독점 시험 실패. 기존 나머지 회귀 통과 |
| repro-02 | 02:38:58~02:43:04 · 1 | Foundation 누락 시험 통과, Reading 206개 중 첫 실패 횟수 시험 실패. 버전 상한 수정 및 실제 전체 경로 대조 통과 |
| repro-03 | 02:44:38~02:46:57 · 1 | 사진 74개 중 신규 3개 실패. Unsplash 후보 독점과 local deferred claim commit 실패를 확인. 로컬 정상 바이트 fixture 누락이 있어 다음 보완 실행으로 재현을 확정 |
| focus-04 | 02:50:09~02:56:41 · 1 | 줄바꿈 format 3건·Google ack 경보 1건 실패. Foundation/KDoc/Architecture 및 구매 후보·실패 횟수 수정 통과. 사진의 정상 준비 2건은 staging 누락으로 실패하여 시험 장치를 보완 |
| repro-local-corrected | 02:57:48~03:00:13 · 1 | format 통과. staging을 채운 74개 사진 시험 중 수정 전 local 코드에서 2개만 실패: 자산 버전 상한의 `finish` check와 claim commit `INTERNAL_ERROR`. Unsplash 수정 포함 나머지 72개 통과. 저장한 해시와 일치하는 local 수정본을 복원 |

`focus-04`에서는 format 인자 줄바꿈 3건과 새 ack 경보 누락을 확인했다. 로컬 사진 시험 두 건은 합성 파일의 staging 적재가 빠져 `UPLOAD_NOT_OBSERVED`를 정상 반환한 것이므로 제품 실패로 세지 않는다. `preparePhoto`는 선언 접수만 한다는 기존 계약에 따라 `stage`를 추가하고, 관련 제품 수정 두 파일을 보존한 뒤 착수 HEAD로만 일시 되돌려 실패를 다시 확인했다. 원본 고장 재현 뒤 수정본으로 복원한다. 자산 초기 상태의 시험 기대값도 원본 DDL의 `preparing`과 대조했다. 기대값을 완화하거나 실제 Storage 읽기를 생략하지 않았다.

최종 `final-full`은 03:00:32~03:10:02 UTC, 종료 0이며 아래 G절의 907개·실제 HTTP/등록·JAR 근거에 연결한다.

전체 검사의 동일 반복은 새 변경/실패가 있을 때만 한다. 최종 수정본 전체 검사·JAR 일치·실행 결과와 소스/DDL 해시는 이 문서의 최종 실행 부분에 기록한다. 과거 900개 통과와 위 새 baseline 900개 통과를 같은 실행으로 합치지 않는다.

## F. 미구현 확인과 운영 잔여·다음 연결 조건

| 구분 | 현재 확인과 후속 |
| --- | --- |
| API 구현 | 115개 계약/제품 경로를 전수 대조한다. STA-003은 정책 미설정 503과 무접수, 승인된 격리 설정의 합성 접수만 검증한다. 운영 활성화·Views/Reads 인정/집계 성공이 아님 |
| R01 미구현: 주기 재검증·누락 보충 | MEMBERSHIP_MEDIA §5의 활성 구독 15분/종료 직전 재조회와 Apple 누락 통지/거래 이력 보충은, 기존 구매/복원/inbox의 due 재시도와 다른 작업이다. 현재 원본의 `membership_account.next_attempt_at` 후보를 소비하는 주기 구독 작업·Apple 이력 수집 제품 경로는 확인되지 않았다. **이 항목은 실제 키만 넣으면 끝나는 연결 잔여가 아니라 설계 대비 구현 누락이다.** 기존 결과의 실제 운영 후속을 완료로 승격하지 않는다. 활성 구독 15분/종료 직전 재조회 자체는 확정 요구다. 다만 Apple 누락 이력의 영속 checkpoint·페이지 재시작/환경별 적용 범위는 현 DB 원본에 없으며, 기존 사용자 복원 명령이나 수신하지 않은 provider_event를 임의 생성하는 방식으로 대체하지 않는다. 계정 due 작업과 이력 checkpoint의 책임·필요한 신규 migration/기존 데이터 초기화 방안을 별도 결정한 뒤 제품 worker와 격리 시험을 추가해야 한다. 통지 누락 때 종료 전 환불 반영이 늦거나 갱신 직후 일시 free가 될 수 있으므로 전체 업무 구현/운영 완료 판정을 보류한다 |
| 정책·생성 작업 | 알림 생성/수신자 선정·Digest 편성/발행, 통계 독자 식별·인정/집계·수집 완료/보존은 이번 읽기·접수 API와 별도. 임의로 활성화하지 않음 |
| 외부 공급자 | 실제 Auth/JWKS·Storage/RLS·스토어·서버 통지·Unsplash·TTS·푸시/이메일, 운영 키 회전/복구·공개 origin/딥링크 검증은 미실행. 로컬 대역 성공과 구분 |
| 수명·부하 | 사진/hold 자동 만료·GC·기기 bytes 복구, 미확정 증거 보존/폐기, 운영 동시 사용자·대규모 후보/전체 snapshot 메모리·쿼리 비용은 후속. 기존 소량/최대 페이지 합성 비용을 운영 용량 보장으로 쓰지 않음 |
| 조건부 | 9행·6사안 CA-P03·MM-P01·MM-U01·NS-U01·NS-U02·NS-U03 유지. CA-F17/MM-F15는 같은 CA-P03. 서비스8~10 미착수 |

R01의 별도 결정안(미적용): (1) MEM-07 계정 due가 기존 MEM-04의 각 검증 구독을 소유 임대/세대에서 재조회하게 하고, 현재 접근 종료 직전과 15분 간격을 구독별로 어떻게 영속 예약할지 확정한다. 일부 구독 성공 뒤 다른 구독 실패가 성공분을 취소하지 않도록 처리 단위를 명시해야 한다. (2) Apple 이력 페이지의 provider/environment/app 범위·완료 watermark·진행 cursor·재시작 범위를 영속화하는 원본을 정한다. 수신하지 않은 통지를 가짜 inbox로 만들어 진행 상태를 대신하지 않는다. (3) 신규 migration이 필요하면 V1~V4는 보존하고 다음 버전의 기존 자료 초기 예약·backfill·검증·복구 방안을 먼저 승인 대상으로 준비한다. 이번에는 설계/DDL을 변경하거나 주기 작업을 운영 활성화하지 않았다. 이 결정은 API 115개 등록 여부와 별개이며 잔여 구현 결함으로 계속 추적한다.

공식 문서는 2026-12-15에 [Supabase Storage 접근 제어](https://supabase.com/docs/guides/storage/security/access-control), [읽기 URL 수명](https://supabase.com/docs/reference/javascript/storage-from-createsignedurl), [Apple ACK/재전달](https://developer.apple.com/documentation/appstoreservernotifications/responding-to-app-store-server-notifications.md), [Google authenticated push](https://docs.cloud.google.com/pubsub/docs/authenticate-push-subscriptions)를 열었다. 60초는 파일 한 경로에 서버가 정하는 수명이고, Google JWT의 audience·서비스 계정·email_verified는 실제 서명 검증과 함께 확인한다. 문서 열람은 실제 프로젝트 설정·발송·공급자 통과 증거가 아니다.

다음 인증·계정 FE 연결 전에는 사용할 비운영 Auth 프로젝트·issuer/audience/JWKS·redirect/딥링크와 비밀 공급 경계를 확인한다. Auth 성공 → `/v1/me` → 미초기화일 때 명시 bootstrap → 현재 계정/온보딩 조회를 실제 source adapter로 연결한다. API 실패를 mock 성공으로 바꾸지 않고 계정·세션·요청 세대 변경 시 캐시/늦은 응답을 폐기한다. 같은 operationId/payload로 결과 불명을 복구하고 인증 갱신·로그아웃·계정 A→B→A, 다른 사용자의 개인 자료 비노출을 기기에서 검증한다. 현재 백엔드 격리 검증과 실제 Auth/FE 연결은 별도 종료 기준이다.

### 이번 SQL 변경의 비용 근거

최종 실행에서 다시 생성한 사진 계획은 로컬 준비 2,400행의 `claimDue` 0.051ms·상태 조회 0.110ms, Unsplash 미래 후보 1,500행의 준비 후보 0.112ms였다. `db_ast_02_ix_4`/`db_ast_02_ix_7` 및 자산 유일 인덱스 `db_ast_01_7`을 사용했고, 상한 검사 때문에 음성/사진별 HTTP 호출을 추가하지 않았다. 측정 시점의 반환 행 수와 synthetic 분포가 제한되므로 운영 p95·대규모 처리량으로 해석하지 않는다. 기존 구매 후보 쿼리는 유지하고 상한 보류 UPDATE는 PK와 본인/상한 조건으로 한 행을 처리한다. 새 인덱스·테이블·DDL은 추가하지 않았다. 전체 주요 조회의 새 JDBC/응답 바이트/실행 계획은 최종 실행 `evidence.json`과 `cost-artifacts`에 보존한다.

## G. 1차 최종 실행과 검수 판정

최종 수정본은 2026-12-15 **03:00:32.753~03:10:02.953 UTC**(12:00:32~12:10:02 KST)에 아래 명령으로 실제 재실행했고 종료 코드 0이다. 실행 도중 제품·시험·검사 입력 변경은 없었다.

```text
caffeinate -di ./gradlew --no-daemon --continue formatCheck
  koreanDocCheck --rerun architectureTest --rerun test --rerun
  integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun
  check bootJar --rerun
```

- 요청한 전체 gate 통과. JUnit **907개**, 실패·오류·skip **0**. 단위 83, 아키텍처 3, 한글 문서 2, PostgreSQL 통합 **814**, migration 4, schema comment 1이다. Gradle 16 actionable task 중 13 실행·3 UP-TO-DATE이며 준비된 migration/resource 재사용과 테스트 실행을 구분한다. Kotlin plugin SKIPPED·Java NO-SOURCE를 JUnit skip으로 세지 않는다.
- 실제 Spring 메서드/경로 **115개**가 OpenAPI 전체 집합과 일치하며, 실제 정상 HTTP 응답에서도 **115개 모두** 관측했다. API가 등록만 되고 정상 업무 표본이 없는 경로는 이 검증에서 없었다. STA-003의 정상 표본은 승인된 격리 정책이며 제품 기본 미설정 503/무행과 별도로 확인했다.
- 실제 HTTP 표본 **10,082개**, schema/상태 위반 반례 **4,683개**를 대조/거절했다. 9개 기능별 검사기의 집계이며 서로 다른 요청 실행을 합산한다. 위반 반례를 독립 HTTP 요청 또는 JUnit test 수로 바꿔 부르지 않는다. 변경한 검사기 6개도 각자의 기존 반례를 실제 재실행했다.
- 추가 회귀 7개: 검증 입력 누락 1, 구매 상한·실패 경보·ack 기한 3, 사진 상한/claim rollback 3이다. 수정 전 실패와 fixture 오류는 E절에 보존했다. 최종 F01~F05 수정 및 영향 범위에서 재현된 결함은 해소됐으며 새 실패는 없었다. **R01 구현 누락은 미해결**이므로 전체 업무의 무결함/운영 완료 판정은 하지 않는다.
- 검증 입력 **388개**를 6개 JUnit task가 동일 SHA-256 manifest로 기록했고 현재 파일과 전부 일치했다. 최종 JAR의 제품 클래스 **983개**는 현재 컴파일 산출물과 경로 집합·바이트가 양방향 일치한다. 제품 Kotlin 소스 282개와 생성 class 수를 혼동하지 않는다.
- 비용은 실제 JDBC·응답 바이트 관측 **88줄**, 별도 새 실행 계획/측정 파일 **17개**, Reading suite의 실제 출력에서 추출한 계획 **39개**에 남았다. 예: 사진 최초 준비 6 read/3 write/Storage 1회, replay 5/1/1; 구매 증거 접수 13 read/2 write/공급자 0회, 확정 16/7/1, 종결 replay 11/0/0; 선호 조회 2/0, 선호 replay 3/0. 관측한 경로·합성 분포의 수치이고 운영 처리량 보장이 아니다.
- 최종 통합·migration/schema 시험의 PostgreSQL container **18개**가 제거됐고 기록된 loopback 포트 **119개**가 닫힌 것을 추가 확인했다. 원본 DDL 별도 container/tmpfs도 종료됐다. 시험 JVM 종료와 각 fixture의 finally/close로 Spring·Auth/JWKS·공급자 대역·worker가 종료됐다. 이번 Python import가 만든 `__pycache__`만 제거했다. 기존 Supabase 자료·다른 터미널 자원은 종료하지 않았다.
- 최종 index는 비어 있고 HEAD는 착수와 같다. 기존 추적 파일 수정 17개와 신규 결과 문서 1개를 남긴다. commit/push·운영 접속·FE/Web/medium·원본 DDL/Flyway/OpenAPI 변경은 없다. `EXECUTION_PLAN`과 `BE/README`에서 이 결과와 R01에 연결한다.

| 재현 식별 | SHA-256 |
| --- | --- |
| 388개 검증 입력 manifest | `d806f27fd6c9737649b3f921ed905aadd59255a698621271adf64f12aafc8f65` |
| runner의 정렬된 소스 해시 목록 | `f59fa80c881c26ad9890cd199256370acbd8c790433ec964544c1263b6d1f5c7` |
| 최종 bootJar | `996bf4c13736b0b10ffea72dbb3176f7ccd346b056b043f4808812dd09c97bf4` |
| `000_prerequisites.sql` | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| `010_confirmed_structure.sql` | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| `020_conditional_measurement.sql` | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| `030_internal_support.sql` | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |

명령별 정확한 argv·시각·종료 코드·소스 해시, JUnit 원문, 실제 등록/성공 목록, query 계획 및 자원 종료는 `BE/build/reports/full-review-stage7/final-full/{execution,evidence,cleanup,database-environment}.json`과 같은 폴더 XML, `inventory.json`/TSV에 있다. 원본 파일 hash는 착수와 대조했다. 운영 트래픽·실제 Supabase/공급자/기기·전체 화면 재열람·모든 CHECK의 모든 상태 조합은 미검증이다. 이 구분과 F절의 미해결 사항을 유지한 상태로 이번 검수 기록을 종료한다.


## H. 규칙 ID와 실행 근거

`격리 충족`은 이 문서에 명시한 입력·상태·실패 및 합성 규모에서의 판정이다. 운영 규칙의 미실행 부분은 별도 표시한다. 아래 경로는 `BE/src/main/kotlin/com/kostolany/server` 기준이며 시험은 `BE/src/test/kotlin/com/kostolany` 기준이다.

| 규칙 | 적용 대상·구현 위치 | 실제 검증 근거 | 판정/한계 |
| --- | --- | --- | --- |
| ENG-RULE-001 | PROJECT_SCOPE·최신 사용자 승인·전체 파일 목록 | 착수/수정 전 git 상태·원본 hash | 적용 범위 유지 |
| ENG-RULE-002 | application/query 및 읽기 SQL projection 소유 경계 | source-boundaries·ArchitectureTest·기능별 결과 | 공개 경계와 허용 projection 구분 |
| ENG-DESIGN-001 | API/DDL/DTO/구현/시험 추적 | 전수 API/DB 표·F05 최신 문서 수정 | 운영 후속을 구현 완료로 합치지 않음 |
| BE-ARCH-001 | 전체 모듈의 API/application/domain/infrastructure | 실제 제품 bytecode와 금지 의존 fixture | 격리 충족 |
| BE-ARCH-002 | AccountAccess·PublishedContents·StorePurchaseVerifier·PrivateAudioStorage | 동일 제품 경로에 통제 대역 주입·아키텍처 순환 검사 | 교체 경계 확인; 실제 adapter 연결 별도 |
| BE-SEC-001 | shared IdentityAuthentication/SecurityConfiguration·소유 모듈 권한 | 계정/세션/타인·guest/잘못된 JWT·공개/Block/현재 혜택 부정 시험 | 격리 충족 |
| BE-TX-001 | 각 application의 transaction·최소 receipt | bootstrap/발행/hold/구매/알림의 실제 DB rollback·commit 실패 | 격리 충족 |
| BE-TX-002 | 외부 호출 전 접수/claim commit, 결과 별도 반영 | Storage/TTS/스토어 지연 시 독립 연결·잠금 종료, F02/F04 수정 | 격리 충족; 주기 운영 작업 잔여 |
| BE-TX-003 | actor→aggregate→관련 행 순서·CAS·지문·2회 전체 재시도 | 동시 최초 생성·FK 대기·동일/다른 명령·deadlock/serialization 재현 | 시험한 잠금 경로 충족 |
| BE-TX-004 | 실패 주입·독립 연결·별도 최종 상태 | 전체 PG 통합 및 DDL 경합 5개·mutation 6개 | mock만으로 atomicity 판정하지 않음 |
| BE-QUERY-001 | batch projection·snapshot/page·응답 상한 | 실제 JDBC/최대 페이지·EXPLAIN/BUFFERS·GET 무변경 | 합성 규모 충족; 전체 후보/snapshot의 운영 규모 비용 미검증 |
| BE-KT-001 | build.gradle·Wrapper·application 설정 | Corretto/Gradle 실측·StartupConfigurationTest | 재현 빌드; 실제 배포 값 별도 |
| BE-KT-002 | DTO·불변 입력·타입/상태/nullable | OpenAPI 실응답·직접 위반 반례·실제 DB CHECK | Kotlin 선언만으로 업무 상태 보장이라고 판단하지 않음 |
| BE-KT-003 | Spring MVC·blocking JDBC·OSIV false·application transaction | ArchitectureTest·DatabaseIntegrationTest | 제품 JPA Entity 없음; 테스트 JPA는 기반 검증 |
| BE-DOC-001 | 모든 제품/시험 Kotlin 선언 | KoreanDocumentationTest의 실제 선언 검사·자체 반례 | 최종 검사 기준 판정 |
| BE-PIPE-001·BE-PIPE-002 | 수집·AI 생성·품질 파이프라인 | 서비스8~10·출처/생성 계약 범위 대조 | 이번 제품 구현 범위 밖; 통과로 기재하지 않음 |
| BE-PIPE-003 | content Draft/Publication·revision·설명 표현 | 발행 재전송·불변 본문·버전/구절 경계 | 격리 충족 |
| BE-PIPE-004 | 사진/음원/공급자 worker 소유권·재처리·예산 | lease/generation·유료 unknown 무재시작·후보 독점 F02/F04 | 구현된 worker 격리 충족; 운영 비용/재동기화 별도 |
| API-SPEC-001 | 80개 요구·115개 API·73개 테이블 추적 | FUNCTIONAL_SPEC/TRACEABILITY→전수 현재 경로/실제 시험 | FE/보관 근거와 서버 실행 근거를 구분 |
| API-SEC-001 | BodyLimit·JsonConfiguration·ScalarBinding·ErrorHandler | duplicate/unknown/null/타입·UTF-16/바이트·인증·안전 오류 반례 | 격리 충족 |
| API-WRITE-001 | operationId·지문·최소 receipt·세션/버전 | 응답 유실·replay 현재 상태/당시 적용 버전·충돌 | 격리 충족 |
| API-LIST-001 | SnapshotPages·개별 cursor 구현 | 동률·limit·계정/필터/호/버전/TTL·페이지 밖 변경 | 격리 충족; 운영 자료 규모 별도 |
| API-COMPAT-001 | 원본 OpenAPI와 DTO·등록·안전 정수 | Foundation 원본 차이 허용 목록·115개 실제 등록 집합·실응답/반례 | 공개 계약 변경 없음 |
| DB-MODEL-001 | 73개 테이블의 소유·원본/파생 책임 | SQL 참조 전수 목록·중복 원장/receipt 테이블 부재 | 구조 대조 충족; 후속 worker 없는 객체 별도 |
| DB-AUTH-001 | auth.users FK·AppUser 매핑·runtime 역할 | Auth 부재/다른 subject·FK/delete 정책·실제 role 권한 | 격리 충족; 실제 Auth 사용자 수명 별도 |
| DB-SCHEMA-001 | PK/FK/CHECK/null·상태·시각·안전 정수 | 831컬럼/173FK catalog·42 SQLSTATE 반례·제품 PG 사례 | 전수 catalog, 중요 반례; 모든 가능한 상태 조합 증명 아님 |
| DB-DOC-001 | 원본 DDL·DB COMMENT | SchemaCommentTest·DB catalog 한글 주석 검사 | 격리 충족 |
| DB-INDEX-001 | 기존 154개 명시 인덱스·due/page/참조 SQL | DB catalog·대표 자료 EXPLAIN/BUFFERS·최대 페이지 비용 | 신규 인덱스 없음; 운영 분포 검증 별도 |
| DB-MIG-001 | 원본 DDL/Flyway V1~V4·checksum | MigrationSource/Test·일반 PG 실제 적용·별도 원본 복구 DB | checksum/자동 DDL/clean/baseline/repair 변경 없음 |
| SB-CONFIG-001 | Auth/Storage/스토어/TTS 설정 경계 | 미설정 차단·합성 값·Startup 검사 | 실제 프로젝트 설정 미실행 |
| SB-DB-001 | foundation_migration/runtime·연결/lock 예산 | PostgreSQL 실제 권한 부정 시험·풀/거래 종료 관측 | 일반 PG 격리 충족; Supabase pool/RLS 별도 |
| SB-AUTH-001 | 검증된 JWT와 DB 권한 분리 | 신원·세션·audience/issuer·provider 별도 chain | 통제 JWKS 검증; 실제 로그인 미연결 |
| SB-FILE-001 | 서버 경로·실제 decode/hash·짧은 서명·외부 쓰기 | 사진/음원/오프라인 HTTP·Storage 대역·DB 실패 복구 | 대역 검증; 실제 bucket/RLS·GC 미실행 |
| QLT-WORK-001 | 기존 작업·인계·검증 산출물 | baseline·수정 직전 diff·전용 BE/build·종료 목록 | 원본/다른 작업 보존 |
| QLT-LOOP-001 | 검수→재현→수정→재검증→재검토 | repro-01~03와 후속 실행 | 새 실패/변경 없이 전체 검사를 반복하지 않음 |
| QLT-TEST-001 | 부정·경계·경합·실패 시험 | 실제 HTTP/PG·대역 호출 수·F01~04/F06 신규 회귀 | 기대값 완화/검증 우회 없음 |
| QLT-TEST-002 | 격리·시간 제한·worker 종료·검증 입력 | Testcontainers·loopback·finally·manifest 누락 F01 수정 | 실제 서비스/사용자 자료 사용 없음 |
| QLT-GATE-001 | 전체 검사·검사기 자체 반례 | format/KDoc/Arch/test/integration/migration/schema/check/bootJar | 최종 실행 결과 참조 |
| QLT-OPS-001 | requestId·안전 로그·예산·지연/재시도 | NotificationLogSafety·HTTP 경계·F03/F06 경보·JDBC/계획 | 격리 진단 확인; 운영 p95/경보 전달·대응 책임자·부하 미검증 |
| QLT-DONE-001 | 실행/미실행·소스/JAR·잔여 구분 | 이 문서와 최종 audit JSON | 무결함·운영 완료를 과장하지 않음 |
| FRONT_AGENT STATE_AND_DATA / PERFORMANCE_AND_SECURITY | 계정/화면/요청 세대·민감한 capability·캐시 | 기존 FE 소스/시험 대조 및 인증·계정 인계 | FE 코드 수정/실기기 실행 안 함 |

## I. API 전수 대조 목록

각 행은 실제 등록 경로와 handler다. 요구·FE/보관 흐름·상세 계약·DTO schema·공개 application import·DB ID·성공 suite는 `BE/build/reports/full-review-stage7/inventory.json` 및 `api-inventory.tsv`에 보존한다. 각 API의 최종 성공 표본이 존재함을 확인했으며 전체 수치는 G절에 기록했다. 아래 handler 파일 경로는 `BE/src/main/kotlin/com/kostolany/server`에서 찾을 수 있다.

| API | 메서드·경로 | 제품 handler | 계약 DB |
| --- | --- | --- | --- |
| ACC-001 | `GET /v1/me` | `AccountController.me` | ACC-01, ACC-02, ACC-03 |
| ACC-002 | `PUT /v1/me/bootstrap` | `AccountController.bootstrap` | ACC-01, ACC-02, ACC-03, LIB-01 |
| ACC-003 | `GET /v1/me/profile` | `ProfileController.read` | ACC-01, ACC-02 |
| ACC-004 | `PUT /v1/me/profile` | `ProfileController.save` | ACC-01, ACC-02, AST-01, SYS-01 |
| ACC-005 | `GET /v1/me/onboarding` | `OnboardingController.read` | ACC-01, ACC-03 |
| ACC-006 | `POST /v1/me/onboarding/transitions` | `OnboardingController.transition` | ACC-01, ACC-03, COM-01, SYS-01 |
| ACC-007 | `GET /v1/me/preferences/reading` | `PreferenceController.reading` | ACC-01, ACC-05 |
| ACC-008 | `PUT /v1/me/preferences/reading` | `PreferenceController.saveReading` | ACC-01, ACC-05, SYS-01 |
| ACC-009 | `GET /v1/me/preferences/display` | `PreferenceController.display` | ACC-01, ACC-04 |
| ACC-010 | `PUT /v1/me/preferences/display` | `PreferenceController.saveDisplay` | ACC-01, ACC-04, SYS-01 |
| AST-001 | `GET /v1/assets/image-candidates` | `ImageCandidatesController.read` | 배포 설정/공개 조회 |
| AST-002 | `POST /v1/me/asset-preparations` | `AssetPreparationController.prepare` | AST-01, AST-02 |
| AST-003 | `POST /v1/me/asset-preparations/{preparationId}/confirmation` | `AssetPreparationController.confirm` | AST-01, AST-02 |
| AST-004 | `GET /v1/assets/{assetId}/access` | `AssetAccessController.read` | ACC-02, AST-01, CNT-08 |
| AST-005 | `PUT /v1/me/asset-holds/{holdId}` | `AssetHoldController.put` | AST-01, AST-02, AST-03, AST-04, CNT-08, SYS-01 |
| AST-006 | `DELETE /v1/me/asset-holds/{holdId}` | `AssetHoldController.release` | AST-01, AST-03, AST-04, CNT-08, SYS-01 |
| AST-007 | `GET /v1/me/asset-preparations/{preparationId}` | `AssetPreparationController.status` | AST-01, AST-02 |
| CNT-001 | `GET /v1/stories/{storyId}` | `ReadingController.story` | ACC-02, AST-01, CAT-01, CAT-03, CNT-03, CNT-04, CNT-05, CNT-06, CNT-08, COM-03, COM-05, LIB-05 |
| CNT-002 | `GET /v1/stories/{storyId}/explanations/{level}` | `ReadingController.explanation` | ACC-05, CNT-03, CNT-04, CNT-05, COM-03, LIB-05 |
| CNT-003 | `GET /v1/me/drafts` | `DraftController.list` | CNT-01, CNT-07 |
| CNT-004 | `GET /v1/me/drafts/{draftId}` | `DraftController.read` | AST-01, CNT-01, CNT-02, CNT-07, CNT-08 |
| CNT-005 | `PUT /v1/me/drafts/{draftId}` | `DraftController.save` | AST-01, CAT-02, CAT-03, CNT-01, CNT-02, CNT-07, CNT-08, SYS-01 |
| CNT-006 | `POST /v1/me/drafts/{draftId}/publications` | `PublicationController.publish` | AST-01, CAT-02, CAT-03, CNT-01, CNT-02, CNT-03, CNT-04, CNT-05, CNT-06, CNT-07, CNT-08, SYS-02 |
| CNT-007 | `GET /v1/me/drafts/{draftId}/publications/{operationId}` | `PublicationController.outcome` | CNT-01, CNT-03, CNT-04, CNT-07 |
| CNT-008 | `GET /v1/publishing/topics` | `PublishingOptionsController.topics` | CAT-03 |
| CNT-009 | `GET /v1/me/publishing/publications` | `PublishingOptionsController.publications` | CAT-01, CAT-02 |
| CNT-010 | `GET /v1/mention-candidates` | `MentionCandidatesController.candidates` | ACC-02, CAT-05 |
| COM-001 | `GET /v1/me/follows` | `FollowController.read` | CAT-01, CAT-03, COM-01 |
| COM-002 | `PUT /v1/me/follows/{kind}/{targetId}` | `FollowController.set` | CAT-01, CAT-03, COM-01, COM-03, SYS-01, SYS-02 |
| COM-003 | `PUT /v1/me/writer-email-subscriptions/{writerId}` | `EmailController.set` | COM-01, COM-03, SYS-01 |
| COM-004 | `GET /v1/me/moderation-preferences` | `ModerationController.read` | CAT-01, COM-02, COM-03, COM-04 |
| COM-005 | `PUT /v1/me/mutes/{kind}/{targetId}` | `ModerationController.mute` | CAT-01, COM-02, SYS-01 |
| COM-006 | `PUT /v1/me/blocks/{writerId}` | `ModerationController.block` | COM-03, SYS-01 |
| COM-007 | `PUT /v1/me/hidden-stories/{storyId}` | `HiddenStoryController.set` | COM-04, LIB-09, SYS-01 |
| COM-008 | `GET /v1/reaction-targets/{kind}/{targetId}/claps` | `ClapController.read` | CNT-03, COM-03, COM-05, LIB-01 |
| COM-009 | `POST /v1/reaction-targets/{kind}/{targetId}/clap-commands` | `ClapController.command` | CNT-03, COM-03, COM-05, LIB-01, SYS-01, SYS-02 |
| COM-010 | `GET /v1/discussions/{kind}/{targetId}` | `DiscussionController.read` | CNT-03, COM-03, COM-06, LIB-01 |
| COM-011 | `GET /v1/discussions/{kind}/{targetId}/responses` | `DiscussionController.roots` | CNT-03, COM-03, COM-06, COM-07, COM-08, COM-09, LIB-01 |
| COM-012 | `GET /v1/responses/{responseId}/replies` | `DiscussionController.replies` | CNT-03, COM-03, COM-06, COM-07, COM-08, COM-09 |
| COM-013 | `GET /v1/responses/{responseId}` | `DiscussionController.detail` | CNT-03, COM-03, COM-06, COM-07, COM-08, COM-09 |
| COM-014 | `POST /v1/discussions/{kind}/{targetId}/responses` | `ResponseCommandController.create` | CNT-03, CNT-04, CNT-05, COM-03, COM-06, COM-07, COM-08, LIB-01, SYS-01, SYS-02 |
| COM-015 | `PATCH /v1/responses/{responseId}` | `ResponseCommandController.edit` | COM-03, COM-06, COM-07, COM-08, SYS-01 |
| COM-016 | `DELETE /v1/responses/{responseId}` | `ResponseCommandController.delete` | COM-03, COM-06, COM-07, COM-08, COM-09, SYS-01 |
| COM-017 | `PUT /v1/responses/{responseId}/my-reaction` | `DiscussionManagementController.react` | COM-03, COM-06, COM-07, COM-09, SYS-01, SYS-02 |
| COM-018 | `PUT /v1/discussions/{kind}/{targetId}/state` | `DiscussionManagementController.state` | COM-03, COM-06, COM-07, LIB-01, SYS-01 |
| COM-019 | `PUT /v1/responses/{responseId}/visibility` | `DiscussionManagementController.visibility` | COM-03, COM-06, COM-07, LIB-01, SYS-01 |
| COM-020 | `GET /v1/discussions/{kind}/{targetId}/hidden-responses` | `DiscussionManagementController.hidden` | COM-03, COM-06, COM-07, LIB-01 |
| COM-021 | `POST /v1/me/reports` | `ReportController.submit` | CNT-03, COM-03, COM-07, COM-10, LIB-01 |
| COM-022 | `GET /v1/me/report-operations/{operationId}` | `ReportController.result` | COM-03, COM-10 |
| DIS-001 | `GET /v1/feed` | `BrowseController.feed` | CAT-01, CAT-03, CAT-05, CNT-03, CNT-06, COM-01, COM-02, COM-03, COM-04, COM-05 |
| DIS-002 | `GET /v1/explore` | `BrowseController.explore` | CAT-01, CAT-02, CAT-03, CAT-04, CAT-05, CAT-06, CAT-07, CNT-03, COM-02, COM-03 |
| DIS-003 | `GET /v1/search` | `BrowseController.search` | ACC-02, CAT-01, CAT-03, CNT-03, CNT-06, COM-03, LIB-01 |
| DIS-004 | `GET /v1/topics` | `DiscoveryController.topics` | CAT-03, CNT-06, COM-01 |
| DIS-005 | `GET /v1/topics/{topicId}` | `TopicDiscoveryController.detail` | CAT-03, CAT-04, CAT-05, CAT-06, CAT-07, CNT-06 |
| DIS-006 | `GET /v1/topics/{topicId}/stories` | `TopicDiscoveryController.stories` | CAT-03, CAT-05, CNT-03, CNT-06, COM-05 |
| DIS-007 | `GET /v1/curations/{curationId}` | `TopicDiscoveryController.curation` | CAT-05, CAT-06, CAT-07, LIB-01, LIB-02 |
| DIS-008 | `GET /v1/recommendations` | `DiscoveryController.recommendations` | ACC-02, CAT-01, CAT-03, CAT-05, COM-01, COM-02, COM-03 |
| DIS-009 | `GET /v1/identities/{kind}/{identityId}` | `PublicIdentityController.profile` | ACC-02, CAT-01, CAT-05, COM-01, COM-03 |
| DIS-010 | `GET /v1/identities/{kind}/{identityId}/stories` | `PublicIdentityController.stories` | ACC-02, CAT-01, CAT-05, CNT-03, CNT-04, COM-03, COM-05 |
| DIS-011 | `GET /v1/identities/{kind}/{identityId}/lists` | `PublicIdentityController.lists` | ACC-02, CAT-01, CAT-05, COM-03, LIB-01 |
| DIS-012 | `GET /v1/identities/{kind}/{identityId}/relationships` | `PublicIdentityController.relationships` | ACC-02, CAT-01, COM-01, COM-03 |
| DIS-013 | `GET /v1/stories/{storyId}/related-stories` | `RelatedStoriesController.read` | ACC-02, CAT-05, CNT-03, CNT-06, COM-02, COM-03, COM-04 |
| LIB-001 | `GET /v1/me/lists` | `ListController.owned` | LIB-01, LIB-02 |
| LIB-002 | `GET /v1/lists/{listId}` | `ListController.detail` | CNT-03, COM-03, COM-05, LIB-01, LIB-02, LIB-03 |
| LIB-003 | `GET /v1/lists/{listId}/items` | `ListController.items` | CNT-03, COM-03, LIB-01, LIB-02 |
| LIB-004 | `POST /v1/me/lists` | `ListCommandController.create` | LIB-01, SYS-01 |
| LIB-005 | `PATCH /v1/lists/{listId}` | `ListCommandController.edit` | LIB-01, SYS-01 |
| LIB-006 | `DELETE /v1/lists/{listId}` | `ListCommandController.delete` | LIB-01, LIB-02, LIB-03, LIB-04, SYS-01 |
| LIB-007 | `PUT /v1/lists/{listId}/visibility` | `ListCommandController.visibility` | LIB-01, LIB-03, SYS-01 |
| LIB-008 | `PUT /v1/lists/{listId}/items/{storyId}` | `ItemController.add` | CNT-03, LIB-01, LIB-02, LIB-04, SYS-01, SYS-02 |
| LIB-009 | `DELETE /v1/lists/{listId}/items/{storyId}` | `ItemController.remove` | LIB-01, LIB-02, LIB-04, LIB-09, SYS-01 |
| LIB-010 | `POST /v1/lists/{listId}/item-restorations` | `ItemController.restore` | LIB-01, LIB-02, LIB-04, LIB-09, SYS-01 |
| LIB-011 | `PUT /v1/lists/{listId}/items/{storyId}/note` | `ItemController.note` | LIB-01, LIB-02, SYS-01 |
| LIB-012 | `PUT /v1/lists/{listId}/item-order` | `ItemController.order` | LIB-01, LIB-02, SYS-01 |
| LIB-013 | `GET /v1/me/saved-lists` | `ListController.saved` | COM-03, LIB-01, LIB-02, LIB-03 |
| LIB-014 | `POST /v1/me/story-memberships/query` | `ListController.memberships` | CNT-03, LIB-01, LIB-02 |
| LIB-015 | `PUT /v1/me/saved-lists/{listId}` | `ListCommandController.saved` | LIB-01, LIB-03, SYS-01, SYS-02 |
| LIB-016 | `GET /v1/me/highlights` | `HighlightController.read` | LIB-05, LIB-07 |
| LIB-017 | `POST /v1/me/highlights` | `HighlightController.add` | CNT-03, CNT-04, CNT-05, COM-03, LIB-05, LIB-07, SYS-01 |
| LIB-018 | `DELETE /v1/me/highlights/{highlightId}` | `HighlightController.delete` | LIB-05, LIB-07, SYS-01 |
| LIB-019 | `GET /v1/me/reading-history` | `HistoryController.read` | CNT-03, COM-03, LIB-06, LIB-07, LIB-08 |
| LIB-020 | `POST /v1/me/reading-visits` | `HistoryController.visit` | CNT-03, COM-03, LIB-06, LIB-07, LIB-08, SYS-01 |
| LIB-021 | `DELETE /v1/me/reading-history/{storyId}` | `HistoryController.delete` | LIB-06, LIB-07, LIB-08, SYS-01 |
| LIB-022 | `POST /v1/me/reading-history/clear` | `HistoryController.clear` | LIB-06, LIB-07, LIB-08, SYS-01 |
| LIB-023 | `PUT /v1/me/library-scopes/{scopeId}` | `ScopeController.set` | LIB-04, LIB-09, SYS-01 |
| MED-001 | `GET /v1/audio/voices` | `AudioVoicesController.list` | MEM-07, MEM-08 |
| MED-002 | `POST /v1/me/audio-preparations` | `AudioPreparationController.prepare` | AUD-01, AUD-02, CNT-03, CNT-04, CNT-05, MEM-07, AUD-03 |
| MED-003 | `GET /v1/me/audio-preparations/{preparationId}` | `AudioPreparationController.status` | AUD-01, AUD-02, CNT-03, CNT-04, CNT-05, AUD-03 |
| MED-004 | `GET /v1/me/lists/{listId}/download-manifest` | `OfflineDownloadController.manifest` | CNT-03, CNT-04, CNT-05, LIB-01, LIB-02 |
| MED-005 | `GET /v1/me/lists/{listId}/download-stories/{storyId}` | `OfflineDownloadController.download` | AST-01, CNT-03, CNT-04, CNT-05, LIB-01, LIB-02 |
| MEM-001 | `GET /v1/membership/offers` | `MembershipReadController.offers` | MEM-01 |
| MEM-002 | `GET /v1/me/membership` | `MembershipReadController.current` | MEM-03, MEM-04, MEM-07, MEM-08 |
| MEM-003 | `POST /v1/me/purchase-operations` | `PurchasePreparationController.prepare` | MEM-01, MEM-02, MEM-07 |
| MEM-004 | `POST /v1/me/purchase-operations/{purchaseOperationId}/verification` | `PurchaseVerificationController.submit` | MEM-01, MEM-02, MEM-03, MEM-04, SYS-02 |
| MEM-005 | `GET /v1/me/purchase-operations/{purchaseOperationId}` | `PurchaseVerificationController.result` | MEM-02, MEM-03 |
| MEM-006 | `POST /v1/me/membership-reconciliations` | `MembershipReconciliationController.submit` | MEM-03, MEM-04, MEM-06, MEM-07, MEM-09, SYS-02 |
| MEM-007 | `GET /v1/me/membership-reconciliations/{reconciliationId}` | `MembershipReconciliationController.find` | MEM-03, MEM-04, MEM-06 |
| MEM-008 | `POST /v1/provider-events/apple/subscriptions` | `ProviderEventsController.apple` | MEM-03, MEM-04, MEM-05, SYS-02 |
| MEM-009 | `POST /v1/provider-events/google/subscriptions` | `ProviderEventsController.google` | MEM-03, MEM-04, MEM-05, SYS-02 |
| NOT-001 | `GET /v1/me/notifications` | `NotificationInboxController.inbox` | ACC-02, NOT-03, NOT-07 |
| NOT-002 | `GET /v1/me/notifications/{notificationId}/destination` | `NotificationInboxController.destination` | ACC-02, COM-03, COM-07, NOT-03 |
| NOT-003 | `PUT /v1/me/notifications/{notificationId}/read` | `NotificationInboxController.read` | NOT-03, NOT-07, SYS-01 |
| NOT-004 | `GET /v1/me/notification-preferences` | `NotificationPreferencesController.read` | NOT-01 |
| NOT-005 | `PUT /v1/me/notification-preferences/{field}` | `NotificationPreferencesController.set` | NOT-01, SYS-01 |
| NOT-006 | `PUT /v1/me/device-registrations/{installationId}` | `DeviceRegistrationController.put` | ACC-01, NOT-02, NOT-08, SYS-01, SYS-02 |
| NOT-007 | `DELETE /v1/me/device-registrations/{installationId}` | `DeviceRegistrationController.remove` | ACC-01, NOT-02, NOT-08, SYS-01 |
| NOT-008 | `GET /v1/me/digest-issues` | `DigestController.issues` | NOT-05 |
| NOT-009 | `GET /v1/me/digest-issues/{issueId}` | `DigestController.issue` | COM-02, COM-03, NOT-03, NOT-05, NOT-06 |
| NOT-010 | `GET /v1/me/device-registrations/{installationId}` | `DeviceRegistrationController.get` | NOT-02, NOT-08 |
| SHR-001 | `POST /v1/share-addresses/query` | `ShareController.address` | ACC-02, CAT-01, CAT-03, CNT-03, CNT-04, CNT-05, LIB-01 |
| SHR-002 | `POST /v1/stories/{storyId}/friend-links` | `ShareController.issue` | CNT-03, MEM-07, MEM-08, SHR-01, SYS-01 |
| SHR-003 | `POST /v1/share-links/resolve` | `ShareController.resolve` | ACC-02, CAT-01, CAT-03, CNT-03, CNT-04, CNT-05, COM-03, COM-07, LIB-01, SHR-01 |
| STA-001 | `GET /v1/me/story-stats/monthly` | `StoryStatsController.monthly` | ANA-01, ANA-02, ANA-03, ANA-04, ANA-05, CNT-03, ANA-06, ANA-07 |
| STA-002 | `GET /v1/me/story-stats/lifetime` | `StoryStatsController.lifetime` | ANA-01, ANA-02, ANA-05, CNT-03, ANA-06, ANA-07 |
| STA-003 | `POST /v1/measurement-events` | `MeasurementController.submit` | ANA-01, ANA-02, ANA-03, ANA-04, CNT-03, SYS-02, ANA-06, ANA-07 |

## J. DB 객체 전수 대조 목록

모든 행의 catalog 열·FK·제약/인덱스 개수는 이번 격리 DB와 대조했다. `직접 시나리오`는 별도 원본 DDL 검증기의 dataScenarioTables 26개를 뜻하며, `제품 회귀`는 실제 Spring/PG 시험에서도 사용한 테이블이다. 직접 시나리오가 없는 객체를 미검수로 숨기거나 모든 CHECK 반례를 수행했다고 표시하지 않는다. 상세 타입·기본값·삭제 동작과 SQL 위치는 `inventory.json`/`db-inventory.tsv`에 남긴다.

| DB | 테이블 | 소유 | 열 | PK/UQ/CHECK | 명시 index | 원본 DDL 직접 시나리오 |
| --- | --- | --- | ---: | ---: | ---: | --- |
| DB-ACC-01 | `app_user` | account | 4 | 3 | 0 | 실행 |
| DB-ACC-02 | `profile` | account | 9 | 9 | 1 | 실행 |
| DB-ACC-03 | `onboarding_progress` | account | 9 | 8 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-ACC-04 | `display_preference` | account | 9 | 7 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-ACC-05 | `reading_preference` | account | 5 | 4 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-ANA-01 | `story_day_aggregate` | analytics | 6 | 4 | 1 | 실행 |
| DB-ANA-02 | `aggregation_coverage` | analytics | 15 | 12 | 2 | 실행 |
| DB-ANA-03 | `measurement_receipt` | analytics | 15 | 12 | 3 | 실행 |
| DB-ANA-04 | `recognized_measurement` | analytics | 10 | 6 | 1 | 실행 |
| DB-ANA-05 | `aggregation_story` | analytics | 6 | 3 | 1 | 실행 |
| DB-AST-01 | `asset` | assets | 26 | 20 | 3 | 실행 |
| DB-AST-02 | `asset_preparation` | assets | 45 | 41 | 12 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-AST-03 | `asset_hold` | assets | 11 | 8 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-AST-04 | `asset_hold_item` | assets | 4 | 1 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-AUD-01 | `audio_preparation` | media | 19 | 15 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-AUD-02 | `audio_resource` | media | 27 | 22 | 1 | 실행 |
| DB-CAT-01 | `publication` | catalog | 13 | 14 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-CAT-02 | `publication_write_access` | catalog | 6 | 2 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-CAT-03 | `topic` | catalog | 10 | 11 | 1 | 실행 |
| DB-CAT-04 | `related_topic` | catalog | 3 | 4 | 1 | 실행 |
| DB-CAT-05 | `discovery_placement` | catalog | 18 | 7 | 42 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-CAT-06 | `curation` | catalog | 8 | 6 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-CAT-07 | `topic_curation` | catalog | 3 | 3 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-CNT-01 | `draft` | content | 11 | 8 | 1 | 실행 |
| DB-CNT-02 | `draft_topic` | content | 3 | 4 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-CNT-03 | `story` | content | 9 | 5 | 2 | 실행 |
| DB-CNT-04 | `published_revision` | content | 12 | 11 | 1 | 실행 |
| DB-CNT-05 | `level_content` | content | 6 | 6 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-CNT-06 | `story_topic` | content | 3 | 3 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-CNT-07 | `publish_receipt` | content | 11 | 9 | 0 | 실행 |
| DB-CNT-08 | `document_reference` | content | 9 | 5 | 4 | 실행 |
| DB-COM-01 | `follow` | community | 11 | 6 | 6 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-COM-02 | `mute` | community | 8 | 3 | 4 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-COM-03 | `block` | community | 5 | 3 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-COM-04 | `hidden_story` | community | 7 | 3 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-COM-05 | `clap_contribution` | community | 7 | 4 | 4 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-COM-06 | `discussion` | community | 9 | 7 | 2 | 실행 |
| DB-COM-07 | `response` | community | 12 | 8 | 2 | 실행 |
| DB-COM-08 | `response_quote` | community | 7 | 3 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-COM-09 | `response_reaction` | community | 4 | 2 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-COM-10 | `report` | community | 15 | 9 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-LIB-01 | `story_list` | library | 16 | 18 | 5 | 실행 |
| DB-LIB-02 | `list_item` | library | 8 | 7 | 1 | 실행 |
| DB-LIB-03 | `saved_list` | library | 7 | 4 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-LIB-04 | `list_item_removal` | library | 16 | 8 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-LIB-05 | `highlight` | library | 12 | 5 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-LIB-06 | `reading_history` | library | 6 | 3 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-LIB-07 | `library_user_state` | library | 4 | 4 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-LIB-08 | `history_story_boundary` | library | 4 | 2 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-LIB-09 | `library_undo_scope` | library | 7 | 5 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-01 | `product_offer` | membership | 15 | 19 | 4 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-02 | `purchase_operation` | membership | 24 | 21 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-03 | `verified_transaction` | membership | 21 | 14 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-04 | `subscription` | membership | 22 | 20 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-05 | `provider_event` | membership | 22 | 19 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-06 | `membership_reconciliation` | membership | 9 | 8 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-07 | `membership_account` | membership | 15 | 14 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-08 | `subscription_item` | membership | 12 | 5 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-MEM-09 | `membership_reconciliation_item` | membership | 16 | 11 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-NOT-01 | `notification_preference` | notification | 6 | 3 | 0 | 실행 |
| DB-NOT-02 | `device_registration` | notification | 17 | 16 | 3 | 실행 |
| DB-NOT-03 | `notification` | notification | 17 | 6 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-NOT-04 | `delivery_attempt` | notification | 25 | 12 | 3 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-NOT-05 | `digest_issue` | notification | 7 | 4 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-NOT-06 | `digest_entry` | notification | 3 | 3 | 1 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-NOT-07 | `notification_account_state` | notification | 3 | 2 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-NOT-08 | `device_binding_challenge` | notification | 12 | 9 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-SHR-01 | `friend_link_grant` | sharing | 11 | 11 | 2 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-SYS-01 | `command_receipt` | command owner / shared technical support | 9 | 8 | 0 | catalog + 해당 제품 경로; 독립 반례 전수 아님 |
| DB-SYS-02 | `outbox_event` | command owner / shared technical support | 19 | 15 | 2 | 실행 |
| DB-ANA-06 | `measurement_author_state` | analytics | 8 | 4 | 0 | 실행 |
| DB-ANA-07 | `measurement_intake_cut` | analytics | 12 | 7 | 1 | 실행 |
| DB-AUD-03 | `audio_segment` | media | 16 | 8 | 1 | 실행 |

## K. 추가 재검토 — 사진 준비 재시도 소진 경보

2026-12-15 추가 요청으로 직전 수정 파일·원본 계약·회귀의 누락을 다시 검토했다. HEAD와 스테이징은 그대로이며, 착수 시 직전 `worktree-final.json`의 18개 파일 hash가 현재 파일과 전부 일치했다. 기록은 `review2-start/baseline.json`에 보존한다. 무근거 전체 반복 대신 새 경계의 실패를 먼저 확인한다.

- **F06 중간:** `LocalPhotoVerification.claim/fail`, `UnsplashPreparation.claim/fail`은 5회 소진 후 `PREPARATION_STALLED`와 `next_attempt_at=null`을 저장하지만 경보가 없다. `CONTENT_ASSETS.md` §5.4의 준비 실패 5회 경보·제한된 재처리와 QLT-OPS-001에 미달하여 운영자가 멈춘 준비를 추적할 신호를 놓칠 수 있다.
- 신규 `localPhotoRetryExhaustionEmitsSafeAlert`·`unsplashPhotoRetryExhaustionEmitsSafeAlert`는 실제 Storage 404/Unsplash 503을 5회 관측하고 첫 4회 경보 없음·다섯 번째 경보를 확인한다. 소실된 다섯 번째 claim 회수에서도 추가 외부 호출 없이 경보/보류하는 분기를 검사한다. 원래 deadline·보호·Unsplash 선택 event와 안전한 로그를 함께 확인한다.
- 수정 전 `review2-repro`에서 두 시험이 모두 경보 기대 1/실제 0으로 실패했다. 신규 함수형 지역 변수 `run`·`calls`·`prepare`의 한글 KDoc 3건도 검출되어 보완했다. 이 문서 오류를 제품 동작 결함 수에 합치지 않는다.
- R01은 유지한다. **주기 구독 재조회는 확정 설계 대비 제품 구현 잔여이고, Apple 이력의 영속 진행 지점은 원본/migration 검토가 필요한 별도 문제다.** 두 항목 모두 단순 운영 키 등록만으로 완성된다고 설명하지 않는다. 모든 주기 재조회에 반드시 새 테이블이 필요하다고 단정하지 않는다.

수정은 두 준비 application의 기존 `retry` 뒤 안전한 WARN을 남기는 공통 `stall`로 한정했다. 상태 전이·실패 예산·보호 기한·DB SQL·공급자 호출·OpenAPI와 DDL은 변경하지 않는다. 기존 잠금/임대 검사 안에서만 경보 경로에 진입한다. 이 WARN은 소진 관측 기록이며 외부 경보 서비스에 전달됐다는 증거나 DB commit의 대체 증거가 아니다.

### K.1 실패 보존과 최종 실행

동일 Corretto 21.0.5·Gradle Wrapper 8.14.3·확인한 `unix:///Users/jaegeunsong/.docker/run/docker.sock`와 PostgreSQL 17.12 이미지를 사용했다. `JAVA_HOME`, `DOCKER_HOST`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 지정하고 BE에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon`으로 실행했다. 최종 전용 DB의 `kostolany_integration_stage7`·17.12·UTF8·foundation_migration/runtime의 nonsuperuser/no-createdb/no-createrole과 loopback 임시 포트 55020을 직접 조회했다. tmpfs 전용 자료와 모든 대역은 이번 실행에 한정한다.

| 실행 | 2026-12-15 UTC | 종료 코드 | 실제 결과 |
| --- | --- | ---: | --- |
| `review2-repro` | 03:18:09~03:20:19 | 1 | 사진 76개 중 새 경보 시험 2개 실패. KDoc 2개 중 1개가 신규 지역 함수 문서 3건을 검출. JUnit 총 78개·실패 3·오류/skip 0 |
| `review2-full` | 03:21:00~03:30:03 | 1 | 제품 수정 후 JUnit 909개·실패/오류/skip 0. 그러나 신규 시험의 공백/줄바꿈 8건 때문에 formatCheck 실패. 전체 성공으로 판정하지 않음 |
| `review2-format` | 03:30:49~03:31:12 | 0 | 위 8건 수정 뒤 formatCheck 단독 통과. JUnit 미실행 |
| `review2-final` | 03:32:18~03:42:54 | 0 | 최종 형식 수정본으로 전체 검사 실제 재실행. JUnit 909개·실패/오류/skip 0, PG 통합 816개 |

중간 응답에서 format까지 통과했다고 먼저 말한 오류는 전체 로그의 종료 코드 1을 확인한 뒤 정정했다. 당시 로그와 실패를 삭제하지 않았다. 형식만 수정한 뒤 최종 소스와 시험 입력을 일치시키기 위해 한 차례 전체 재실행했고, 최종 통과 후 추가 전체 실행은 하지 않았다.

최종 argv는 `--continue formatCheck koreanDocCheck --rerun architectureTest --rerun test --rerun integrationTest --rerun migrationTest --rerun schemaCommentTest --rerun check bootJar --rerun`이다. 16 actionable tasks 중 **10 executed·6 UP-TO-DATE**를 구분했다. 여섯 JUnit 검사 task는 이번에 모두 실행됐다. `compileKotlin` 등 입력이 변하지 않은 빌드 단계의 UP-TO-DATE, Java NO-SOURCE, Kotlin 설정 점검 task의 조건부 SKIPPED를 JUnit skip과 혼동하지 않는다. bootJar는 재생성했다.

### K.2 수정본 재검토와 실행 근거

- 사진 통합 **76개** 통과. 각 새 시험에서 대역 실제 요청 5회, 소실 claim 회수 추가 요청 0회, 정상 소진/회수 경보 각 1회를 관측했다. 원본 보호·deadline·선택 event와 5회 이후 미재전송도 검증했다. WARN에 token·Storage key/경로·공급자 URL을 넣지 않는다.
- API **115개 실제 Spring 등록 집합**과 **115개 실제 성공 표본**을 전수 다시 대조했다. 전체 HTTP 표본 **10,090개**, OpenAPI 위반 반례 **4,745개**를 검증했다. STA-003의 미설정 차단/승인된 합성 접수와 운영 활성화는 계속 분리한다.
- 여섯 검사 task가 각각 기록한 **388개 검증 입력**을 현재 파일과 전부 대조했다. 실행 도중 제품/시험/DDL/OpenAPI 입력 변경은 0건이다. 최종 제품 **983개 class**의 JAR/컴파일 결과가 양방향 바이트 일치한다.
- JDBC 비용 기록 88행, 출력 SQL 계획 39개, 새 실행에서 생성한 비용 산출물 17개를 보존했다. F06은 SQL이나 인덱스를 추가하지 않았다. 이번에는 이전 원본 DDL 독립 반례 42개·경합 5개의 별도 장치를 재실행하지 않았으며, 그 근거는 이전 G절 실행과 분리한다. 이번 migrationTest·schemaCommentTest와 전체 제품 PG 회귀는 새로 실행했다.
- 최종 실행에서 전용 컨테이너 **18개** 제거·관측 포트 **119개** 닫힘을 확인했다. 이번 추가 재검토의 재현/실패/최종 실행을 합쳐 컨테이너 **37개**, 서로 다른 관측 포트 **246개**의 잔여가 0이다. 기존 Supabase 자료·다른 터미널 자원은 종료하지 않았다.
- HEAD·index는 그대로이며 추적 파일 수정 18개와 신규 결과 문서 1개를 남긴다. 원본 DDL/Flyway/OpenAPI·FE/Web/medium·과거 결과 기록은 보존했다. 커밋/push·실제 공급자 호출·정책 활성화는 하지 않았다.

| 최종 식별 | SHA-256 |
| --- | --- |
| bootJar | `25abc735cbd8a56b82f8c2f1edd295070ce48b88636152ad1ec81f7118cf05e3` |
| 실행 소스 manifest | `7e603aef83fae256ad02f5a2ea8b126474a21c4525c95dd99cc07d2b2a90cc49` |
| 각 검사 task의 388입력 manifest | `24022e549afd74e5cb2b44b3c4b74e7b071fd4da7af7fbcb95212071a20e0e0c` |

상세 argv·시각·종료 코드·JUnit·hash·실제 API 표본·비용·자원 종료는 `BE/build/reports/full-review-stage7/review2-final/{execution,evidence,database-environment,cleanup,worktree-final}.json`과 XML에 있다. 전수 inventory는 `executionLabel=review2-final`로 갱신하고 직전 사본은 `review2-start`에 보존했다.

**추가 재검토 판정:** F06과 신규 시험의 문서/형식 위반은 수정·재검증했다. 이번 수정 범위에서 추가 미해결 결함은 확인하지 못했으나, 전체 검수에서 발견한 **R01은 여전히 미해결**이다. 주기 재조회 구현과 Apple 영속 이력 복구를 별도로 추적하며, 실제 공급자·FE·기기·운영 경보/부하·정책 검증도 미실행이다. 115개 API 등록·909개 검사 통과를 전체 업무 완성이나 절대적 무결함으로 표현하지 않는다. F절의 인증·계정 FE 연결 선행 조건과 조건부 9행·6사안을 유지한다.


## L. R01 후속 — 2026-12-15

F·K절의 R01 미구현 판단과 기존 검수 근거는 수정 전 이력으로 보존한다. 이후 사용자 승인으로 구독별 재조회 예약 4열과 Apple 이력 진행 원본을 신규 V5에 추가하고, 현재 상태 worker와 통지/거래 페이지 복구를 구현했다. 설계·승인·새 실패 재현·수정·격리 검증 및 실제 연결 잔여는 [R01 결과](BACKEND_MEMBERSHIP_REFRESH_RESULT.md)를 따른다. 신규 schema는 별도 자격 원본이 아니라 진행 상태이며 기존 V1~V4를 변경하지 않는다. R01의 최종 해결 범위와 실제 실행 수치는 연결된 결과의 최종 판정에서 확인한다. 운영 worker 활성화·실제 공급자·Auth/FE·기기 완료로 확대하지 않는다.

R01 최종 후속: 제품 구현과 승인 V5의 격리 검증 범위는 해결했다. 최종929개 통과(실패/오류/JUnit skip0), 제품 API115개 유지. 추가 발견 F01~F05의 재현/수정·운영 미검증 경계는 [R01 최종 판정](BACKEND_MEMBERSHIP_REFRESH_RESULT.md#g-최종-수정본-실행과-판정)을 따른다. 당시 전체 검수 F·K절의 미구현 기록을 삭제하지 않는다.
