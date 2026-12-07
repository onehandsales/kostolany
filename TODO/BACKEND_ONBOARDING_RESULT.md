# 서비스7 토픽·추천·팔로우·온보딩 구현 기록

**후속 네 번째 묶음 — 2026-12-07:** [COM-003~006 이메일·개인 관계 설정 구현](BACKEND_RELATIONSHIP_RESULT.md#relationship-final-review)이 Follow·추천 공개 계약을 소비하고 기존 온보딩/계정 회귀를 확인했다. 전체check147개·누적 API18개. 아래123개·다음 COM-003 안내는 당시 이력이며 실제 FE/공급자 및 조건부 판정은 유지한다.

**후속 커밋 승인 — 2026-12-07:** 사용자 요청으로 이번 구현·추가 재검토의36파일을 하나의 로컬 커밋으로 기록한다. 최신123개 시험의 입력 해시가 현재 소스와 일치함을 확인했으며 변경 없는 전체 시험은 반복하지 않았다. 아래 커밋 제외/미커밋 표현은 각 작업 당시 이력이다. push·배포·다음 묶음 구현은 수행하지 않는다.

착수: 2026-12-07 KST. HEAD `ab290aaef6d0e45ce0650334c7a6bd60d60814c9`, 미커밋 변경 없음. 적용 경로/상위 AGENTS.md 없음. 다른 프로젝트의 지침은 적용하지 않는다. 기준 해시와 과거 시험 자료는 `BE/build/reports/onboarding-20261207/`에 보존했다.

## 승인 범위와 계획

A DIS-004/008 → B COM-001/002 → C ACC-005/006 → D 연결·회귀·별도 검토. A의 개인화에 필요한 community 읽기는 직접 선행 의존이다. 제품6개 API와 내부 공개 계약만 구현한다. COM-003은 작가 이메일 선택이며 팔로우 해제(COM-002)와 다르다. FE/Web/medium·실제 공급자·보존 Supabase·배포·커밋은 제외한다.

최신 판정: **이번6개 제품 API 구현·일반 PostgreSQL/Spring 검증·추가 검토 완료**, JUnit123개 성공·실패/오류/skip0. 실제 카탈로그 입력·Supabase 프로젝트·FE/기기 연결은 별도다. [추가 재검토](#onboarding-rereview-20261207)와 [최초 최종 실행](#onboarding-final-review)을 구분하며 과거98개나 아래 중간 결과를 이번 최종 수치로 재사용하지 않는다.

## 직접 근거와 적용

- ACCOUNT ACC-005/006·DB-ACC-03의 가상값/flags/전이/선택조건/receipt; LIBRARY_COMMUNITY CONTRACTS·DATABASE·API_COMMUNITY·API_DISCOVERY_SHARING의 typed target/관계/페이지/개인 필터; CONTENT_ASSETS DATABASE의 CAT 원본을 적용한다.
- FE onboardingSource/createOnboardingSession/OnboardingScreen의 same-step·부분 Follow·최소3·notificationChoice·완료/재개, community FollowControl의 이메일 메뉴 별도, 추천 문맥/관계 관리 필터를 직접 대조한다. 공개 정의와 fixture 원문은 운영 원본으로 승격하지 않는다.
- 보관 Onboarding 분석과 원본08 `sc_5843ae43bf154aadb5507c6fa51d150d`,10 `sc_301ef788e5514bb5b8e9c1fc9afcfa61` 직접 열람: 최소3·관심사 선택·작가/Publication 추천·Finish. 전수 화면/실계정 재현 아님.
- ENG-RULE/DESIGN·BE-ARCH/QUERY/SEC/KT/TX/DOC·API-SPEC/LIST/WRITE·DB-MODEL/MIG/DOC·SB-DB/AUTH·QLT-GATE/TEST/LOOP를 코드·시험에 연결한다. RSS/AI 생성·Storage/이메일/구매·기기 규칙은 해당 후속 기능에 적용한다.

## 환경

Docker28.5.1, `unix:///Users/jaegeunsong/.docker/run/docker.sock`, Corretto21.0.5·Wrapper8.14.3. 시험은 고정 postgres17.12-bookworm·loopback 임시 포트와 합성 자료만 사용한다. 보존 Supabase DB/Storage 볼륨2개는 시작/초기화/삭제하지 않는다. 시험 산출물은 BE/build 아래, 시험 종료 시 자신의 서버/worker/컨테이너만 종료한다.

## 기술 선택

- catalog/account/community의 공개 query를 사용하고, 온보딩 조율 모듈은 account 소유 진행 저장 공개 계약을 호출한다. 상호 repository 의존·모듈 순환 없이 transaction 하나에 참여한다. 빈 interface나 전체 Entity 생성은 하지 않는다.
- 초기 자료 규모의 전체 후보 fingerprint는 기존 LC-D07 계약이다. 관련 표시/필터/버전까지 한 REPEATABLE READ에서 계산하고 서명 cursor의 문맥/마지막키/snapshot과 대조한다. 페이지 사이 DB 거래를 유지하지 않는다. 대규모 최적화·운영 부하는 후속 측정이다.

## 보존할 미완료

조건부9행/6사안(CA-P03/MM-P01/MM-U01/NS-U01/02/03), 실제 Auth/Storage·FE/OS·기기·배포 TLS/pooler·실제 카탈로그 입력은 별도다. COM-003·Mute/Block API·알림 발송·멤버십 구매를 이번 완료에 포함하지 않는다.

## 중간 검증 이력

- A: 루트에 Wrapper가 없어 첫 명령127. BE 작업 위치로 수정 후 `formatApply integrationTest --tests ...OnboardingApiIntegrationTest` 성공(2개 사례,49초). 새 토픽·추천 HTTP 표본을 OpenAPI와 대조했다.
- B: wildcard import 포맷 실패1회 후 명시 import 수정. 같은 범위 재실행 성공(6개 사례,22초). 같은 operation 실제 잠금 경합·서로 다른 명령 CAS·표식 실패 rollback·email 보존/해제·상한·페이지/변조·차단 관리 목록을 확인했다. 이 중간 결과는 최종 전체 검사를 대신하지 않는다.
- 공개 DIS-004는 AppUser가 없는 유효 신원도 읽을 수 있도록 계정 초기화 의존을 제거했다. 개인 데이터가 없는 토픽 페이지도 신원별 cursor 문맥은 유지한다.

<a id="onboarding-implementation"></a>

## 구현 추적 — 이번6개 API

아래 요구의 **이번 API 소비 부분**만 구현했다. REQ-DISC/SOC/SET 전체와 온보딩 화면 전체의 FE 연동 완료는 아니다. 모든 새 Controller는 제품 `src/main`에 있고 운영 실행 시 fixture를 넣지 않는다.

| 요구와 직접 FE 근거 | API / 응답 | 원본·직접 의존 | 제품 구현 / 실제 시험 |
| --- | --- | --- | --- |
| AUTH-005·DISC-002/003/004, TopicProvider·topics/types·TopicRelationships | DIS-004 `Page<Topic>` | CAT-03 topic | catalog `CatalogQuery/Repository`, discovery `DiscoveryController/Queries`; `aTopics…`, `dMaximumPage…`, `dNewEndpoints…` |
| AUTH-005·DISC-003/004, OnboardingScreen·RefineRecommendationsScreen·DirectoryProvider | DIS-008 `Page<Recommendation>` | CAT-05 discovery_placement·CAT-01 publication·CAT-03 topic·ACC-02 profile·COM-01/02/03 | catalog/public profile 공개 query와 `Relationships`; `aRecommendation…`, `dPersonalFilter…` |
| AUTH-005·DISC-004·SOC-002·SET-002, createRelationshipStore·FollowControl·Refine | COM-001 `Page<Relationship>` | COM-01 follow·표시 정렬용 CAT/ACC 공개 query | `FollowController/FollowQueries`, `RelationshipRepository`; `bFollowPages…`, `dMaximumPage…`, `dTypedTargets…` |
| AUTH-005·DISC-004·SOC-002, FollowControl·TopicRelationships | COM-002 `Mutation<Relationship>` | COM-01·COM-03·CAT/ACC·SYS-01 command_receipt | `FollowCommands/FollowStorage`; B4개·D 경합/종류/키 범위 시험 |
| AUTH-005/006, onboardingSource·createOnboardingSession·Profile Continue setup | ACC-005 `Onboarding` | ACC-01 app_user·ACC-03 onboarding_progress | `OnboardingController/Service`, account 공개 `OnboardingStore`; `cFullFlow…`, `cInvalidInputs…`, `cFalseFlags…` |
| AUTH-005/006, OnboardingScreen의 Next/Back/알림 선택 | ACC-006 `WriteOnboarding` | ACC-03·SYS-01; 관심사 확인 시 CAT-03/COM-01 | `OnboardingTransitions`, `OnboardingService`, `OnboardingStore/Repository`, `ConfirmedTopics`; C 전체·D 전이96쌍/실제경합 |

위 표의 소스 루트는 [제품 코드](../BE/src/main/kotlin/com/kostolany/server), 시험은 [OnboardingApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/onboarding/OnboardingApiIntegrationTest.kt)와 [OnboardingRulesTest](../BE/src/test/kotlin/com/kostolany/onboarding/OnboardingRulesTest.kt)다. 테스트 이름은 파일의 같은 접두사로 추적한다. [전체 기존 관계 추적](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)의 API/요구/테이블 ID를 유지했다.

DB 조회는 소유 모듈에만 둔다. `account.application.AccountAccess/PublicProfiles/OnboardingStore`가 신원·공개 프로필·진행 저장 계약, `catalog.application.CatalogQuery`가 원본/잠금, `community.application.Relationships/ConfirmedTopics`가 개인 필터/확정 관심사 계약이다. `onboarding`은 이 공개 계약을 조율하는 application 모듈이다. account→community 역의존으로 생길 순환을 피하고 account 저장 소유권을 유지한다. 제품 JPA Entity를 추가하지 않았고 JDBC와 기존 transaction manager를 사용한다.

### FE·보관 근거의 범위

- `onboardingSource.ts`의 전이표, same-step 시작, 표시 false 분기, 완료 후 replay와 `createOnboardingSession.ts`의 사용자/revision·요청 세대·응답 유실 의도를 직접 읽었다. `OnboardingScreen`의 관심사 Next와 개별 Follow 처리, `notificationPermission` 및 관련 시험을 기존 DB/API와 대조했다.
- `community/createRelationshipStore`·시험, `createMockRelationshipSource`, `FollowControl`·시험, `types`, DirectoryProvider, TopicProvider·types·TopicRelationships 시험을 대조했다. FE의 aggregate version·문자열 ID와 서버의 대상별 버전·UUID는 adapter 인계 대상이다.
- `RefineRecommendationsScreen`의 세 종류/탭 필터·Following 정렬·Suggestions 개인 제외를 확인했다. `createMockRecommendationSource`의 숨긴 기사 저장은 이번 추천 배치 조회 자체가 아니므로 COM 숨김 API를 추가하지 않았다.
- 보관 분석: Onboarding, 그 하위 Subscribing to Medium, Following an author, Unfollowing an author의 단계·성공 표시·미수록 경계를 읽었다. 이번 직접 PNG 열람은 Onboarding08/10 및11 `sc_e9f4c426cfb3426d9ca05121dea00ce3`이다.11은 Enable/Skip 안내이며 OS 팝업·실제 권한 부여 증거가 아니다. 분석 파일의 과거 R2 전수 확인을 이번 전수 열람으로 재사용하지 않는다.
- 멤버십 안내와 미구매 Continue reading은 유지한다. 캡처 가격·팔로워 수·email On 표시를 신규 계정 운영 기본값으로 사용하지 않는다. 현재 공식 Medium 동작으로 로컬 계약을 대체할 필요는 발견하지 않았으며 새로운 공식 제품 정책을 도입하지 않았다.

## 기술 선택·검토·수정

| ID | 문제와 선택 | 대안·영향·검증 |
| --- | --- | --- |
| S7-O01 | 두 식별자·typed target·모듈 소유권을 유지하고 공개 application query로 연결 | 다른 모듈 SQL JOIN/저장소 직접 참조 대신 소량 batch projection. 의존 순환/Controller 저장소 의존은 bytecode gate로 검사. writer Auth subject를 공개 ID로 사용하지 않음 |
| S7-O02 | HMAC-SHA256 서명 cursor, 요청 문맥·actor·kind·실제 limit·정렬 버전·마지막 ID·snapshot 결속 | offset만 쓰거나 페이지마다 후보를 다시 섞는 대안을 제외. RR에서 후보/표시/개인 필터를 읽고 변경 시409. 서명 키는 명시 환경 주입32..64bytes; 기본 비밀·임의 TTL 없음. 키 교체는 기존 cursor400·첫 페이지 재조회, 데이터 변경은409 |
| S7-O03 | Follow 관리 목록과 추천 제외를 분리하고 새 Follow만 현재 대상/차단 조건 확인 | 추천 필터를 Following에 재사용하면 해제할 항목이 사라짐. 차단 관계 조회·Unfollow·same-true 이메일 보존·재Follow off를 실제 DB 확인. COM-003은 구현하지 않음 |
| S7-O04 | 무행 v0와 영수증 replay를 현재 상태 조건보다 먼저 판단 | AppUser→progress(해당 시)→catalog→relation→receipt. 선택집합 UUID는 문자열 정규 순서, 잠금 SQL은 UUID 순서. actor 잠금이 무행·관계/온보딩 경쟁을 직렬화. 성공 Follow와 실패 progress는 별도 거래로 보존 |
| S7-O05 | 온보딩 조율과 account 소유 저장 분리, 표시 flags 최초 고정 | 진행 배열·Interest 별도 저장 없이 현재 active topic/Follow만 확인. 순수 전이표·네 flags 조합의96쌍 HTTP 시험·완료 replay·알림 선택 재필수를 검증. 구매·OS 효과 없음 |
| S7-O06 | 추가 검토에서 공개 토픽 초기화 의존, 개인 필터 오류, 누락 원본의 조용한 제외, query 정수 변환 보완 | DIS-004는 유효 미초기화 신원 허용. 개인 필터 DB 실패503 FILTER_UNAVAILABLE. 명시 편성의 필수 원본 누락은 무결성 오류로 실패. `limit=00020`은 공통 십진 정수 계약과 동일20; 범위/타입 오류 거절 |

Follow same-state의 새 명령은 version을 증가시키며 내용·followedAt·updatedAt은 보존하고 receipt.completedAt은 잠금 후 취한 승인 시각이다. 실제 관계 변경에서는 새 시각을 사용한다. 이 구분은 LIBRARY_COMMUNITY/DATABASE의 내용 불변 승인 규칙을 따른다. Onboarding의 시각은 최근 단계 명령 시각이며 최초 startedAt과 완료 completedAt을 구분한다. 시각은 DB 밀리초 clock과 이전 원본/검증 관계 시각 하한을 적용한다.

초기 snapshot은 기존 LC-D07의 전체 후보 digest 방식을 구현했다. 응답 페이지는20기본/100최대이고 `targetIds`는 최대100개 요청 전부를 입력 순서로 반환한다(일반 페이지 limit으로 자르지 않음). 전체 후보를 읽는 메모리/DB 비용은 초기 계약의 선택이며 무제한 규모의 성능 보장이 아니다. BE-QUERY-001의 N+1 방지를 위해 원본을 종류별 batch로 읽고, 운영 자료가 커지면 원본/개인 필터 generation 기반 개선을 측정 후 검토한다. 이번101토픽 표본·limit100→100+1 및 실제 EXPLAIN 확인은 운영 부하 검증이 아니다.

Following 정렬은 고정 PG17 이미지의 `en-x-icu`·typed key C 정렬이며 실제 ICU 버전을 cursor에 결속한다. collation이 없으면 실패하고 다른 locale로 조용히 대체하지 않는다. 서로 다른 배포 ICU 버전에서 같은 cursor가 거절되는 영향은 첫 페이지 재조회로 처리한다.

공식 기술 확인(2026-12-07, PostgreSQL17 적용): [행 잠금](https://www.postgresql.org/docs/17/explicit-locking.html), [격리 수준](https://www.postgresql.org/docs/17/transaction-iso.html), [collation](https://www.postgresql.org/docs/17/collation.html). 이 근거는 우리 구현의 RR/잠금/정렬 선택이며 Medium 내부 DB/API 또는 실제 Supabase 배포 설정의 증거가 아니다.

## 규칙 적용과 후속 범위

| 규칙 | 구현·검증 근거 |
| --- | --- |
| ENG-RULE-001/002·ENG-DESIGN-001 | 최신6개 승인 범위·typed target·snapshot/조율 모듈 선택. 옛 RSS/AI/초기 운영자 정책 미적용 |
| BE-ARCH-001/002·BE-KT-002/003 | 소유 모듈 공개 query, 순수 `OnboardingTransitions`, 실제 proxy `@Transactional`; architectureTest의 제품 bytecode/반례 |
| BE-SEC-001·API-SEC-001 | 기존 verified subject→AccountAccess. 모든6개 policy와 strict JSON/query·UUID·헤더·인증 오류 실제 HTTP. 실제 계정 삭제·원격 로그아웃 즉시 반영은 후속 |
| API-SPEC-001·API-COMPAT-001 | 기존 OpenAPI의6개 입출력·nullable·오류를 실제 HTTP 표본으로 검사. FE adapter 차이를 아래 인계 |
| API-LIST-001·BE-QUERY-001 | RR snapshot/HMAC·타계정/문맥·동률·100개/마지막 페이지·개인 제외·필터 장애 시험. 대규모 실행계획/부하·운영 메모리 예산은 배포 전 측정 |
| API-WRITE-001·BE-TX-001/003/004 | 실제 겹친 연결, actor/대상/명령 종류 격리, 원본+receipt rollback, stale version·상한·정상 replay. 재시도는 기존 database helper의 제한2회 |
| BE-TX-002·SB-AUTH-001 | 새 명령은 외부 Auth/OS/메일/결제 호출 없이 실행. bootstrap/Auth adapter 회귀는 통제된 HTTP/JWKS 대역; 실제 공급자 미실행 |
| DB-MODEL-001·DB-AUTH-001·DB-SCHEMA-001 | 기존 app_user/Auth 구분, follow typed FK·진행 CHECK·command_receipt 사용, 무행/가상값·상태 시각 구분 |
| DB-MIG-001·DB-DOC-001·SB-DB-001 | V1~V4/000~030 미변경, migration/runtime 권한·주석 gate 회귀. 신규 migration·관리 스키마 변경0 |
| BE-KT-001·BE-DOC-001·QLT-GATE-001 | 고정 Wrapper/JDK·한글 KDoc·PSI 반례·format/architecture/필수 검사; 새 설정은 강제 바인딩/오류 시험 |
| QLT-TEST-001/002·QLT-LOOP-001 | A→B→C→D, 실패 원인과 재실행 분리, 가변 데이터/경합/partial-success 검증, 실제 소스 hash 매칭 |
| QLT-OPS-001·QLT-DONE-001 | 기존 요청 로그/MDC·안전 오류 재사용, 원문 토큰·cursor·개인 원문 로그 제외. 운영 p95/경보/배포 복구는 실제 환경 후속 |
| FRONT 상태/비동기·모바일 규칙 | FE source의 의도/확정/계정 세대 차이를 인계. FE 변경·OS/실기기 시험 없음; BE HTTP 성공을 모바일 수용 완료로 사용하지 않음 |

콘텐츠 파이프라인·Storage 준비/정리·MEM/NOT/STA·Supabase 실제 Auth/Storage/Data API 설정·클라이언트 네이티브 규칙은 이번 직접 실행 대상이 아니다. 해당 기능 구현/실제 연결 시 적용하며 조건부를 해소하지 않는다.

## 인계·남은 자료·다음 후보

1. **실제 카탈로그 반영 전:** `FE/src/features/topics/data/topicCatalog.ts`, `community/data/publicDirectory.ts`, Onboarding/Refine/Explore의 현재 표시 순서와 보관 근거를 확인한 입력 manifest가 필요하다. `(kind, 로컬ID)→서버 UUID`를 고정하고 동명이인·같은 UUID의 다른 종류를 합치지 않는다. 토픽 순서·문맥별 discovery_placement·reference/evidenceRef·avatar bundle 근거를 검증한 관리 입력으로 반영한다. 이번에는 관리 import 시스템·운영 seed를 만들거나 실행하지 않았다. writer의 AppUser/Auth FK 조건도 충족해야 하며 보관 인물을 위해 제품이 가짜 Auth 사용자를 자동 생성하지 않는다. 실제 대상 신원/자료 연결과 입력 승인 후 진행한다.
2. **서버 실제 실행 전:** 새 `APP_PAGINATION_SIGNINGKEY`를 승인된 비밀 주입 경로에 준비한다(32..64 random bytes의 표준 Base64, 서버 인스턴스 공유; 값을 채팅/문서에 기재하지 않음). `APP_ONBOARDING_SHOWWELCOME/SHOWMEMBERSHIP` 기본true/true 유지, 기존false 지원. 임의 구매·실험 분기를 추가하지 않는다.
3. **실제 Auth/DB 연결 전:** 기존 계정 인계의 개발 프로젝트 issuer/JWKS/audience/키 종류/publishable key, migration/runtime·TLS/pooler·Data API 비노출을 확인한다. 로컬 Supabase 기존 DB/Storage 볼륨과 신규 설치 시험의 차이를 유지한다.
4. **FE adapter 연결 때:** UUID/대상별 version·`following/email`↔`active/emailEnabled`, accountKind/eligible/step=null, `step`→`nextStep`, `selectedTopicIds`, AccountWriteResult와 Mutation.current union, 현재 snapshot과 과거 appliedVersion, 페이지 합치기/409 초기화, UUID operation 수명, 계정/revision/늦은 응답 폐기를 연결한다. 현재 FE mock의 문자열 operation·집합 version을 그대로 전송할 수 없다. GET 취소·닫기는 서버 commit 취소가 아니며 결과 불명 명령은 같은 ID로 재확인한다.
5. **다음 구현 후보:** COM-003 작가별 이메일 선택과 Mute/Block의 필요한 조회·변경 API 묶음. Follow 참조·차단 중 허용/거절·추천 무효화·영수증/권한·동시성 수용 조건을 기존 상세에서 확정한 범위로 구현한다. 작가 이메일 선택 저장과 실제 발송은 별개이며 발송/NS-U01을 자동 포함하지 않는다. 공개 작가/전체 탐색·콘텐츠 등은 별도 승인 묶음이다. 이번에는 시작하지 않는다.

자료 준비는 실제 입력·연동 시점의 선행 조건이다. 이미 확정된 기능을 다시 선택하는 제품 결정은 요청하지 않는다. 자동 검사·자체 검토를 사용자 모바일 직접 검수로 대신하지 않는다.


<a id="onboarding-final-review"></a>

## D — 최종 연결 검토·실행·종료 판정

2026-12-07, 착수/종료 HEAD `ab290aaef6d0e45ce0650334c7a6bd60d60814c9` 동일. A 카탈로그 → B Follow → C 진행 → D 연결/회귀를 마쳤다. **이번6개 제품 API와 승인된 내부 의존 구현·격리 검증 완료**다. 기존 계정8개 포함 제품 Controller6개·HTTP14개이며 전체115개 구현 완료가 아니다. COM-003은 다음 범위로 남겼다.

### 재실행 이력과 현재 검사

작업 위치는 `BE/`. 명령별로 기존 Corretto21.0.5 `JAVA_HOME`, 확인한 `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 주입했다. 비밀값은 인자·보고서에 포함하지 않았다.

| 차수 / 로그(`build/reports/onboarding-20261207/`) | 실제 명령·결과 |
| --- | --- |
| A `a-test.log` → `a-retest.log` | 첫 루트 Wrapper 호출127 → BE에서 `./gradlew formatApply integrationTest --tests com.kostolany.onboarding.OnboardingApiIntegrationTest --console=plain` 종료0·2사례 |
| B `b-test.log` → `b-retest.log` | wildcard import 포맷 실패 → 명시 import 수정 후 같은 관련 명령 종료0·6사례 |
| C `c-test.log` | 동일 관련 명령 종료0·13사례. 컴파일 경고의 불필요 assertion은 D에서 제거 |
| D `d-check.log` | `./gradlew formatApply check bootJar --console=plain` 종료0·118개. 당시 결과/입력은 `d-first-test-results`, `d-first-verification`에 보존 |
| D 추가 검토 `d-final-check.log` | 100개 페이지·flags/전이 행렬 및 query 정수 보완 후 동일 전체 명령 종료0·120개. `d-matrix-test-results`, `d-matrix-verification` 보존 |
| D 최종 `d-reviewed-check.log` | Publication 저장·동일 UUID의 typed target 구분 시험 추가 후 동일 전체 명령 종료0·**121개**. 실행1분15초,16 tasks 중10실행·6 up-to-date |

최종 Test task 입력 기록은 UTC04:30:02.505715~04:31:04.237631(KST13:30:02~13:31:04)에 생성했다. 이전98·118·120을 최종 수치로 합산하지 않는다. 모든 최종 Test task의103개 입력 파일 SHA-256을 실행 후 현재 파일과 대조해 차이0을 확인했다. 각 task의 시각/입력은 `build/reports/verification/<task>-started-at-utc.txt`, `<task>-inputs.sha256`에 있다. 과거 `supabaseTest` manifest는 이번 실행 증거에서 제외했다.

| 최종 검사 | 현재 결과·범위 |
| --- | --- |
| formatCheck | 성공; formatApply 후 실제 Kotlin 검사 |
| test | 61개 성공, 설정/JWT/전송/원본 migration/OpenAPI·새 순수 규칙3개 포함 |
| koreanDocCheck | 2개 성공; PSI 선언/KDoc 반례. 별도 Python 환경 guard는 정상3/거절12 성공 |
| architectureTest | 3개 성공; 실제 제품 bytecode와 금지 의존 반례 |
| integrationTest | 50개 성공 = 기존 계정25 + 공통 DB5 + 이번 온보딩 묶음20 |
| migrationTest | 4개 성공; 신규/재실행/중간 실패·복구/checksum/기존 app 거절 |
| schemaCommentTest | 1개 성공;73테이블831컬럼·주석 거절 반례 |
| check | **JUnit121개, 실패0·오류0·skip0**, 모든 필수 gate 성공 |
| bootJar | `d-final-check`에서 제품 변경 후 생성, 최종 test-only 변경 뒤 `UP-TO-DATE`. 현재 main class와 jar 내부 class byte 차이0; 테스트 Controller/Entity 미포함 |
| supabaseTest | 이번 미실행. 보존 설치는 신규 설치용 시험 조건과 다르며 첫 묶음의 별도 실행 근거만 유지 |

신규20개 HTTP/DB 시험에서 **7연산(이번6+기존bootstrap)·393응답**을 실제 OpenAPI에 대조했고 오류/nullable/Page/Mutation 포함6반례를 거절했다. 이 수치는 JSON schema 표본 수이며 JUnit 수/사용자 시나리오 수가 아니다. 기존 account HTTP 계약 검사도 전체 gate에서 회귀했다. 네 flags 조합에서 허용/금지96쌍을 실제 HTTP로 확인했으며 나머지 순수 전이 조합은 `OnboardingRulesTest`에서 대조했다.

### 연결·경합·복구의 실제 범위

- 기존 bootstrap → 가상 GET(쓰기 없음) → 활성 토픽/문맥별 추천 → 개별 Follow → 관심사 확인/단계 확정 → 작가 Follow/Unfollow → 알림 선택 → 미구매 완료 → 현재 재조회·성공 replay를 실제 Spring/일반PG로 연결했다. 기존 프로필/읽기/표시/기본 목록의 회귀를 포함한다.
- 추천은3문맥/4종류·현재 mute/block·문맥별 본인 제외·기존 Follow 유지, Following은 해제할 차단 관계 유지다. DB 개인 필터 실패를503으로 확인했고 빈 목록 성공으로 바꾸지 않았다. referenceDisplay와 실제 관계를 분리했다.
- COM-001 명시100개/무행v0/입력 순서와 일반 active목록/ICU 동률, 토픽100+1페이지·HMAC 변조·계정/문맥/limit 바꾸기·원본/관계 변경409를 시험했다. 실제 ICU153.120을 확인했다. 운영 대규모 부하/다른 ICU 호환성 완료가 아니다.
- Follow 최초 생성·same-state·Unfollow·email true 보존/false 전환·typed 종류, operation의 대상/명령/계정 격리, 상한 직전/상한/replay를 확인했다. 프로필/설정 명령과 결과 DTO를 합치지 않았다.
- 최초 진행·same-step 시작·flags 최초 고정/변경 후 재조회·실제 뒤로가기·2개/미저장/비활성 관심사 거절·Follow0개 진행·알림 선택3종/매 전진 필수·완료 이후 replay를 확인했다. OS 권한/구매 효과는 없다.
- 경합은 actor 행을 별도 관리 연결로 잠그고 barrier를 통과한 두 HTTP worker의 **독립 runtime 연결2개가 pg_stat_activity에서 동시에 Lock 대기**하는 것을 확인한 후 해제했다. 동일 operation, 다른 입력, 같은 expectedVersion, 최초/단계/완료, Unfollow와 관심사 확정의 승자/최종 상태를 관측했다. 토픽 비활성화는 catalog 행을 별도 연결로 잠가 진행 확인의 대기·해제 후 거절을 확인했다. 모든 worker의 예외를 수집하고 제한 시간 안에 종료했다.
- receipt insert 실패를 시험 전용 trigger로 유발하여 원본/version/시각/receipt 전체 rollback과 별도 성공 Follow 보존을 확인했다. 제품 trigger·관리 API를 추가하지 않았다. 재시도·권한·migration은 기존 공통 시험도 회귀했다.
- 응답을 소비하지 않고 같은 operation을 다시 보내 성공 receipt와 현재 snapshot을 복구했다. **실제 socket 강제 단절/모바일 늦은 응답 적용 시험은 하지 않았다.**

### 환경·산출물 일치·보존

일반 PostgreSQL17.12-bookworm·UTF8, 전용 `kostolany_integration_stage7`, migration/runtime은 `foundation_migration`/`foundation_runtime`. 합성 auth.users는 시험 관리 fixture다. 이번 새 묶음 최종 DB는127.0.0.1:55030, Spring은127.0.0.1:60891(표시 flags 재시작61583/61589/61602), HTTP/JWKS 대역127.0.0.1:60884였다. 임시 포트는 다음 실행에서 달라진다. 기존 계정·공통 DB 시험은 각자의 별도 일회성 DB/포트를 사용했다. 고정8080이나 외부 bind로 대체하지 않았다.

시험 종료 후 Docker 실행 컨테이너0, 보존 볼륨 `supabase_db_kostolany-stage7`·`supabase_storage_kostolany-stage7`2개 유지. 자신의 Spring/HTTP서버·connection pool·worker·컨테이너만 닫았다. Docker Desktop/기존 서비스는 종료하지 않았다. 임시 컨테이너 안 합성 데이터는 함께 제거됐고 로컬Supabase 프로젝트/볼륨은 시작·초기화하지 않았다. build 결과/이력은 Git 제외 경로에 보존했다.

jar `BE/build/libs/kostolany-server-0.1.0-SNAPSHOT.jar` SHA-256: `d8e884fc37f889d78ec63f53fe495941088f2f154ed5a6dfef618a009ea855e3`. 아래 원본 DDL은 착수 이력과 동일하고 V1~V4 생성문 동등성 gate도 통과했다.

| 원본 DDL | SHA-256 |
| --- | --- |
| 000_prerequisites.sql | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| 010_confirmed_structure.sql | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| 020_conditional_measurement.sql | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| 030_internal_support.sql | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |

제품 변경은 account 공개 조회/진행 저장, catalog/community/discovery/onboarding과 shared 페이지에 한정한다. 기존 계정 시험의 새 필수 페이지키 주입, 아키텍처 검사의 제품 Controller 범위, Gradle 검증 입력에 새 검사기/직접 계약을 추가했다. 원본 DDL/OpenAPI·FE/Web/medium·실제 사용자 데이터 변경0, 새 migration0이다. 기존 계약 수73테이블/831컬럼/115API·조건부9행/6사안은 그대로이며 문서 링크/실행 추적만 추가했다.

### 최종 판정

- **완료:** 승인한6개 제품 API·직접 내부 의존, 정적/단위/실제 HTTP↔일반PG·통제된 Auth/JWKS·합성 카탈로그·별도 추가 검토, 기존8개/공통 기반 회귀. 확인한 범위에서 추가 수정이 필요한 문제 없음.
- **미완료/범위 밖:** 실제 재현용 카탈로그 입력, 실제 Supabase 프로젝트/Auth/Storage·배포TLS/pooler·FE adapter·OS/실기기·실제 socket 단절. 이전 로컬Supabase 검증을 이번 재실행으로 사용하지 않는다.
- **유지:** 서비스5 조건부9행/6사안 및 공급자/보존 자료 잔여. 알림 선택 저장은 NS-U01 해소가 아니며 완료는 구매/혜택 생성이 아니다.
- 다음 후보는 COM-003·관계 관리 API이며 위 준비 자료/수용 조건을 인계하고 **여기서 종료한다.** 커밋·push·외부 실행·다음 묶음 착수 없음.

문서 인계 후 정적 검증(2026-12-07 UTC04:38:10): 기존 추적 검사기로 요구80·테이블73·API115의 양방향 연결/원본 해시와 로컬 링크·앵커11,522개를 확인했다(오류0). 이번 기록·인계 문서6개를 추가 범위로 검사했고 기존 `trace-result.json`은 덮어쓰지 않았다. 새 결과는 `BE/build/reports/onboarding-20261207/documentation-check.json`에 있다. `git diff --check` 통과. 문서 구조 검사를 기능·권한·실행 검증으로 확대하지 않는다.


<a id="onboarding-rereview-20261207"></a>

## 추가 재검토 — 2026-12-07 KST14시대

사용자의 추가 검토 요청으로 HEAD `ab290aaef6d0e45ce0650334c7a6bd60d60814c9`와 앞선 미커밋36파일을 확인·보존했다. 이번 검토 착수의 파일 SHA-256, 기존 시험 XML/입력 기록은 `BE/build/reports/onboarding-rereview-20261207/start.sha256`, `prior-test-results`, `prior-verification`에 별도로 보존했다. 다른 터미널의 변경을 정리하거나 Git 커밋/push하지 않았다.

### 다시 대조한 내용과 판정

- 기존 COMMON/QUALITY·BACKEND/TRANSACTION의 실제 거래·회귀·상태 구분을 재확인하고 ACCOUNT ACC005/006, LC CONTRACTS/API_COMMUNITY/DISCOVERY·원본 DDL의 계약을 제품21개 Kotlin 파일과 연결해 검토했다.
- FE `onboardingSource`의 전이·알림 선택 재필수·성공 replay와 `createMockRelationshipSource`의 desired state·차단·명령 격리를 다시 직접 대조했다. 보관 Medium 기준은 앞선 직접 열람 범위를 유지하며 이번에 화면을 새로 전수 열람하거나 공식 동작으로 대체하지 않았다.
- 페이지의 actor/context/kind/limit·MAC 검증·현재 후보 digest, 개인 필터 오류, Following 관리 목록과 추천의 차이, typed ID/공개 메타데이터 투영을 대조했다.
- actor→진행/카탈로그→관계→receipt의 잠금, 최초 무행 생성, replay 전후 검사, same-state 시각, 완료·비활성화·차단 후 결과, 현재 버전과 과거 appliedVersion을 확인했다. 외부 HTTP가 거래에 들어가지 않고 모듈 간 공개 계약만 소비하는지 대조했다.
- 기존 시험의 assertion·실제 Lock 대기·worker 종료·실패 rollback·JSON Schema 반례를 읽었다. 테스트 성공이나 링크 존재만으로 판단하지 않았다.

**새 제품 코드 결함은 확인하지 못했다.** 다만 서로 다른 기능 변경이 페이지에 미치는 영향과 토픽/Publication 추천 DTO를 직접 확인하는 시험 근거가 부족하여 아래2개 실제 HTTP/DB 시험을 추가했다. 제품 코드·DDL/OpenAPI를 억지로 수정하거나 새 동작을 만들지 않았다.

| 추가 시험 | 근거·실제 결과 |
| --- | --- |
| `eProfileRenameInvalidatesFollowingAndRecommendationPages` | 실제 기존 ACC003/004로 작가 이름을 Alpha→Zulu로 변경. Follow/추천 편성의 version/원본은 그대로인데 이전 COM001·DIS008 cursor는 모두409 COLLECTION_CHANGED, 첫 페이지 재조회는 ICU 정렬/현재 이름을 반영한다. 추천 배치 순서·기존 Follow는 유지된다. |
| `eRecommendationKindsUseCatalogAndCurrentReferences` | topic/publication/all/writers 종류와 guest 관계v0, ReferenceTopic/ReferenceIdentity의 null/필드 구분, 미배치 토픽 제외, Follow 유지, 다른 문맥 cursor400을 확인했다. 토픽 비활성화 후 추천 과거 페이지409·새 추천 제외와 Following 관리 조회/Unfollow 허용을 함께 확인했다. |

이 두 시험은 현재 제품 구현에서 모두 통과했다. 자동 검사와 별개로 위 계약·최종 추가 시험을 다시 읽었으며 확인 범위에서 추가 보완사항은 없다.

### 이번 실행 근거

작업 위치 `BE/`, Corretto21.0.5·Wrapper8.14.3·Docker28.5.1·실제 Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`. 기존 승인대로 PostgreSQL17.12-bookworm의 전용 Testcontainers와 loopback 임시 포트만 사용했다. 사전 Docker 태그 inspect는 한 번 Not Found를 반환했으나 image ls에서 같은 고정 이미지(1eff563f6c86)를 확인했고 실제 시험도 동일17.12/UTF8로 실행했다. Docker 수리·설치·이미지 버전 변경은 하지 않았다.

명령별 환경: 기존 `JAVA_HOME`, `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`. 비밀값 인자 없음.

1. `./gradlew formatApply integrationTest --tests com.kostolany.onboarding.OnboardingApiIntegrationTest --console=plain` — 종료0,38초,22개 성공. 로그 `onboarding-rereview-20261207/targeted.log`.
2. `./gradlew check bootJar --console=plain` — 종료0,1분17초,15 tasks 중8실행/7 up-to-date. 로그 같은 위치의 `check.log`. format/한글 주석/아키텍처/기존 계정·HTTP/JWT/DB/migration/주석 검사를 모두 포함한다.

최종 JUnit: **test61 + koreanDocCheck2 + architectureTest3 + integrationTest52(이번22·계정25·기반5) + migrationTest4 + schemaCommentTest1 = 123개**, 실패/오류/skip 모두0. 환경 guard 정상3/거절12도 통과했다. 이전121개·이번 관련22개·전체123개는 서로 더하지 않는다. 이번 검토에는 시험 실패/계약 완화/skip을 통한 통과가 없다.

Test task 시작 기록은 UTC05:54:13.747723~05:55:25.285769(KST14:54~14:55), 각103개 입력 해시를 현재 파일과 대조해 차이0이다. 여섯 입력 manifest SHA-256은 `30ec7d161e16d4ded2f4e6030288290dbe5e5913a362c284ab8adeffc8011d44`, 상세는 `final-counts.json`과 `BE/build/reports/verification/`에 있다. 새 실제 HTTP 표본은 **9연산·419응답·6거절 반례**(6개 신규 API + 기존bootstrap/profile GET/PUT)이며 이것을123개 JUnit과 혼합하지 않는다.

제품 변경이 없으므로 bootJar는 이번에도 `UP-TO-DATE`; 앞선 SHA-256 `d8e884fc37f889d78ec63f53fe495941088f2f154ed5a6dfef618a009ea855e3`와 일치하고 현재 main class bytes도 일치했다. 이전 jar 생성 성공을 이번 신규 생성으로 기록하지 않는다.

새 묶음 최종 시험 주소: DB127.0.0.1:55006, Spring63543(표시 조건 재시작64258/64265/64278), Auth/JWKS63536. DB명/관리 fixture/migration/runtime 역할은 이전과 같고 각 시험의 전용 컨테이너 안에서만 사용했다. 시험 종료 후 해당 listener/컨테이너가 닫힌 것을 확인했다. 보존 Supabase DB/Storage 볼륨2개는 그대로이며 supabaseTest는 이번에도 미실행이다.

### 영향과 인계

이번 추가 변경은 `OnboardingApiIntegrationTest.kt`의2개 시험과 기존 진행/검토 기록이다. 제품21개 파일·DDL/V1~V4·OpenAPI·FE/Web/medium·실제 사용자 데이터는 재검토 착수 이후 불변이다. 기존6개 API 구현 완료·서비스7 진행 중·조건부9행/6사안 유지 판정을 바꾸지 않는다. 실제 카탈로그 입력·Auth/Storage·FE/OS/기기·배포TLS/pooler·실제 socket 단절은 여전히 후속이다. 다음 COM-003/Mute/Block 묶음은 시작하지 않고 이번 재검토에서 종료한다.

재검토 종료 확인(UTC05:57:16): 위 임시 포트6개 모두 닫힘, 실행 컨테이너0·보존 Supabase 볼륨2개 유지. 요구80/테이블73/API115의 기존 추적·원본 해시와 링크/앵커11,522개 검사 오류0, `git diff --check` 통과. `review-final.json`에 이번 변경6파일(시험1·문서5)과 보호 경로 불변을 기록했다. 기존 미커밋 작업을 포함한 전체 변경을 이번 재검토의 새 변경으로 집계하지 않는다.
