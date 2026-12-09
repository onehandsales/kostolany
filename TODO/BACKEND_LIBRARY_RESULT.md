# 서비스7 목록·저장·Remove/Restore 구현 기록

착수: 2026-12-09, HEAD `0900c58381405d129d60675d4c2f7a9f5b53c41c`, 작업 트리 clean. 인계 기준과 일치. 기준 해시는 `BE/build/reports/library-20261209/baseline.json`에 보관한다. 커밋·push는 이번 승인 범위가 아니다.

확인한 최근 커밋은0900c58(본문/설명/관련 글)→1cd624e(숨김/scope)→5fe5e84(이메일/개인 관계)→aa6c45d(카탈로그/팔로우/온보딩)→ab290aa(계정 추가 검토)다. 최종 HEAD도 착수 값 그대로이며 기존 미커밋 변경은 없었다. 편집 전 대상 파일 상태·착수 해시를 재확인했고 다른 작업의 되돌리기/정리를 하지 않았다.

현재 상태: 승인된 A~E와 [S7-L04 추가 재검토](#library-rereview-20261209)를 완료했다. Restore receipt 결과 참조를 기존 설계에 맞춰 수정하고 시험3개를 추가했다. 최신 전체check는251개 통과·실패/오류/JUnit skip0, 제품 API는31개다. 아래248개·기존214개·과거 로컬Supabase 결과는 당시 근거로 보존한다. 서비스7 전체 완료는 아니다.

## 범위와 순서

A LIB-001/002/003/014 읽기 → B LIB-004 생성 → C LIB-008/009 추가·제거 → D LIB-010 복구 → E 연결·회귀·인계. LIB-023/COM-007은 기존 구현을 재사용한다. 제외된 목록 관리·메모·재정렬·타인 목록 저장 쓰기는 합성 원본의 직접 읽기·보존 시험만 수행한다.

## 의존 방향 선택

기존 account→library, reading→library 방향을 유지한다. `collections`의 API/application이 목록 표시·현재 신원·StoryCard와 library 공개 계약을 조율한다. library는 목록·항목·removal·receipt의 원본 소유와 DB 실행을 담당한다. 현재 카드 투영은 reading의 공개 StoryCards로 추출해 재사용하며 본문 전체를 읽지 않는다. library→reading/account 역방향과 shared 업무 권한은 만들지 않는다. 대안인 library 내부의 카드/계정 조회 port 증설보다 현재 공개 query 재사용을 택했다. collections에는 빈 domain/infrastructure 계층을 만들지 않는다.

## 환경

Docker 28.5.1, Corretto 21.0.5, 기존 Wrapper 사용. Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`. PostgreSQL `17.12-bookworm` arm64 이미지 digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`. 시험별 전용 DB·loopback 임시 포트·종료 정리. 보존된 `supabase_db_kostolany-stage7`, `supabase_storage_kostolany-stage7`는 변경하지 않는다. 신규 프로젝트용 supabaseTest는 이번에 실행하지 않는다.

## 선행 근거와 구분

FE createUserListStore의 임시 선택·scope·이웃 기반 Undo와 validateListName의 NFC/ECMAScript 공백/codepoint 검증을 소비한다. 서버에는 operationId·incarnation·대상별 버전·인증 세션 결속이 추가되므로 기존 mock이 이미 서버 계약을 전송한다고 보지 않는다. 보관 Removing a story에는 제거 안내와 Undo 링크가 있지만 실제 Undo 결과·시간·메모 복구는 미수록이다. 임의 TTL을 추가하지 않는다.

조건부9행·6사안과 실제 공급자·FE·기기 잔여는 유지한다. 원본 DDL과 적용된 V1~V4는 변경하지 않는다.

## A 구현·검토

Lists/ListRepository는 실제 소유 목록·항목·saved 관계를 일괄 읽는다. ListQueries는 REPEATABLE_READ에서 개인/공개 view·ids/cards·전체 membership을 조율한다. StoryCards 추출은 기존 카드 투영을 공유하고 본문 전문을 읽지 않는다. 초기 컴파일의 total 타입을 기존 nullable Long에 맞췄고, formatter의 명시 import/KDoc 오류, 시험 스캔에 반례 Controller가 포함된 오류, 조회 POST 본문 한도 누락을 수정했다. `a-expanded.log`: formatApply/koreanDocCheck/architectureTest/전용 HTTP 시험4개 성공(2026-12-09T05:48:36Z 시험 시작). 이는 A의 최초 확인이며 전체 범위 판정은 최종 회귀에서 한다.

## B 구현·검토

ListNames는 ECMAScript 공백·NFC·코드 포인트·locale 독립 소문자 비교를 제공한다. ListCommands는 actor 잠금→receipt 재확인→unique INSERT→결과 ID/receipt를 같은 거래로 확정한다. domain 직접 모듈 의존 대신 library 공개 normalize 계약을 사용한다. `b-test.log`: 실제 HTTP 시험7개 성공. 동명 동시 생성은200/409 하나씩이며 타인의 같은 이름은 허용한다. 같은 활성 add는 전체 승인 version만 증가, composition/item/metadata/epoch/실제 변경 시각은 보존한다(API-LIB-008의 명시 예외).

## C 구현·검토

ItemCommands와 ListMutations는 actor→scope(있을 때)→list→Story→removal/receipt 순서를 적용한다. 원문이 차단돼도 본인 제거는 허용한다. DELETE body는 금지하고 필수3헤더/선택scope의 단일값·UUID·안전정수를 검사한다. scope 없는 제거는 payload 없이 receipt만 남긴다. scope 있는 제거는 직전 메모·이웃·위치를 기록하고 항목 삭제·위치 재배치·버전을 함께 확정한다. `c-test.log`: 실제 HTTP10개 성공. 컴파일의 배열 교차 타입 경고는 명시적 Any 배열로 수정한다. 위치는 compositionVersion으로 보호하며 기존 다른 항목의 note/incarnation/itemVersion을 보존한다.

## D와 E 집중 검증

`d-test.log`: HTTP13개·주석2개·아키텍처3개 성공. 복구는 next→prev→index, 새 incarnation, payload 즉시 제거를 구현했다. 이미 restored인 제거에 새 operation이 오면 최초 restore receipt의 적용 버전을 확인하고 새 최소 확인 receipt만 기록한다. 원본 재삽입·버전 증가는 없으며 같은 operation의 replay와 구분한다. 새 operation에는 활성 scope가 필요하고 같은 operation의 과거 성공에는 같은 세션 결속만 필요하다.

`e-focused.log`: 실제 HTTP22개와 OpenAPI 표본·반례 성공. create/add/remove/restore의 receipt 실패, removal 저장 실패, 상한, 삭제 current, 실제 bookmarked union, 독립 연결의 경합과 scope 종료/Block 선행 Lock 대기를 확인했다. 원문 소유자의 배타 잠금은 추가하지 않았다.

S7-L01 별도 코드 재검토: Publication ownerUser=null과 guest actor=null을 단순 비교하면 개인 소유권으로 오인할 수 있었다. 로그인 ID가 존재할 때만 owns가 성립하도록 수정하고 Publication public/private/library/ids 경계 시험을 추가했다. ids 투영은 본문 표시 metadata를 읽지 않고 소유 구성 전체만 읽도록 정리했다. 기존 DDL 변경은 없다.

S7-L02 입력·시각 재검토: PostgreSQL 문자열로 전달할 수 없는 NUL과 짝 없는 surrogate를 이름/설명에서400으로 거절한다. 유효한 이모지·한글 조합형은 보존한다. scope를 사용하는 제거·복구의 처리 시각에는 scope timeFloor도 반영하여 이미 시작한 수명보다 앞선 시각이 생기지 않게 했다. `eInvalidUnicodeNeverCreatesList`와 실제 scope/명령 연결 시험을 추가했다.

S7-L03 HTTP 계약 재검토: COMPOSITION_CHANGED/ITEM_CHANGED는 기존 `retry=reload`를 반환하도록 보완했다. 읽기 응답의1MiB 상한을 적용하고 큰 메모 페이지를 잘라내는 대신413을 반환한다. `eResponseLimitNeverTruncatesNotes`에서 원본 메모/구성 보존과 작은 page 성공을 확인했다. OPERATION_CONFLICT/UNDO_INVALIDATED/VERSION_EXHAUSTED에 임의 재시도 시각을 만들지 않는다.

`e-review.log`는28개, `e-final-focused.log`는33개, `e-contract-review.log`는34개 목록 통합 시험 성공이다. 동일 시험을 이유 없이 반복한 것이 아니라 각 검토의 수정/추가 경계를 재검증한 이력이다. 이후 전체check를 한 번 실행했고 현재 코드/계약 입력 해시168개가6개 시험 task의 실행 manifest와 모두 일치한다.

## 요구·행동·원본·구현·시험 추적

아래 시험은 `BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt`의 실제 제품 HTTP 시험이다. FE는 읽기만 했으며 FE 시험을 이번 실행으로 집계하지 않는다.

| 요구·행동 근거 | API·DTO | 논리/물리 원본·구현 | 직접 검증 |
| --- | --- | --- | --- |
| REQ-LIST-001/002/006, LibraryScreen·ReadingListScreen·createLibraryStore의 Reading 우선/전체 저장 표시 | LIB-001 ListsPage/ListMembership | DB-LIB-01/02 `story_list/list_item`, ListQueries.owned·Lists.owned | aReadingAndMembershipsDoNotWrite, aSavedEpochAndPageInvalidation |
| REQ-LIST-002/005/006, PublicListScreen·ownedPublicList의 현재 공개 표시 | LIB-002 ListView | DB-LIB-01/03 `story_list/saved_list`, ListQueries.detail/project | aPublicAndLibraryViewsUseDifferentVisibility, aSavedEpochAndPageInvalidation, ePublicationOwnershipIsNeverGuestOwnership |
| REQ-LIST-001/003/004/005/006, ListStoryCard·listContent·공개/개인 항목 표시 | LIB-003 ItemsPage/ListItemView | DB-LIB-02, StoryCards·PublishedContents·PublicProfiles·ReadingCatalog·StoryInteractions·StoryLibraryStates | aPublicAndLibraryViewsUseDifferentVisibility, eItemPageBindsContextAndMetadata, eHundredCardsUseBoundedQueries, eReadOverlapsMetadataCommit |
| REQ-LIST-001/READ-001/DISC-001, ArticleBookmarkControl·BookmarkProvider·createLibraryStore의 전체 union | LIB-014 MembershipsView/MembershipSummary | DB-LIB-01/02, Lists.memberships | aReadingAndMembershipsDoNotWrite, eStrictInputsAndHundredMemberships, eSavedUnionConnectsRelatedCards |
| REQ-LIST-001/002, SaveToListSheet·validateListName·createUserListStore 생성/취소 분리 | LIB-004 CreateListRequest/Mutation<List> | DB-LIB-01/SYS-01 `story_list/command_receipt`, ListNames·ListCommands.create | bCreateNormalizationReplayAndIsolation, bCreateInputBoundaries, bConcurrentNameCreation, eDiscardedCreateResponseRecoversSameId |
| REQ-LIST-001/004, SaveTo의 원하는 최종 소속·다른 목록 독립성 | LIB-008 AddItemRequest/Mutation<ItemChange> | DB-LIB-01/02/04/SYS-01, ItemCommands.add·ListMutations | cAddSameStateAndHeaderRemove, cCompositionAndIncarnationAreIndependent, eConcurrentAddAndOperationConflict |
| REQ-LIST-001/004, createUserListStore.removeStory·목록 메뉴 Remove | LIB-009 DELETE 헤더/Mutation<ItemChange> | DB-LIB-01/02/04/09/SYS-01, ItemCommands.remove·ScopeAccess | cScopedRemovalAndCurrentAccess, eRemovalFailureDoesNotDeleteItem, eScopeEndPrecedesWaitingRemoveAndRestore |
| REQ-LIST-004, createUserListStore.undoRemove·listEditing.test의 next/prev/index·작업 수명 | LIB-010 RestoreItemRequest/Mutation<ItemChange> | DB-LIB-04/09·DB-SYS-01, ItemCommands.restore·ListMutations.restored | dRestoreNeighborsNotesAndOldReplay, dRestoreFallbacksPreserveOtherIncarnations, dNewAddInvalidatesUndoAndSessionBinding, eConcurrentRestorationsInsertOnce |

공통 실패·원자성: eReceiptFailureRollsBackEveryCommand, eVersionLimitAndReplay, eDeletedAndUnavailableCurrent, eFilterReadFailureIsClosed. 실제 순서 고정 경합: eBlockPrecedesWaitingAddAndRestore, eAddPrecedesRestoreAndRemovePrecedesAdd, eRemovalAndRestorePrecedeScopeEnd, eRestorePrecedesSameStateAdd. 모든 worker를 종료·수집한 뒤 별도 JDBC 연결에서 최종 상태를 확인한다.

보관 원본은 Library/Creating a list/List detail/Removing a story 및 Home/Story detail/Saving a story의 분석·직접 관련 화면을 대조하는 범위다. 실제 열람한 원본 화면은 다음3개이며 전수 확인·실제 Medium 계정 실행으로 기록하지 않는다.

- `medium/flows/Library/Creating a list/screens/03_sc_ca3b32e4373a40fc84405838671eab27.png`: 이름60/설명280 표시, optional description, Private 선택과 Create/Cancel.
- `medium/flows/Home/Story detail/Saving a story/screens/02_sc_31edfd53d2874259a6ed5ecbc756d10b.png`: Save to의 새 목록 진입·선택된 private Reading list·Done. 보관 제목/이름/날짜를 운영 자료로 넣지 않았다.
- `medium/flows/Library/List detail/Removing a story/screens/02_sc_a79a8c62cfd64776ae74f84e0d98b5c3.png`: 제거 안내와 Undo 링크·다른 항목·메모 표시. 실제 Undo 클릭 결과·복구 시간은 미수록이다.

## 적용 규칙과 구현 근거

| 규칙 | 이번 적용 | 실행/검토 근거·후속 |
| --- | --- | --- |
| BE-ARCH-001/002 | collections API/application 조율, library 원본 소유, StoryCards 공개 재사용. 외부 모듈 repository/entity 직접 접근 없음 | ArchitectureTest의 실제 bytecode·금지 의존/순환 반례. 새 Entity/빈 계층/범용 엔진 없음 |
| BE-SEC-001, API-SEC-001 | 검증된 신원으로 actor 결정, Publication null 소유권 수정, 헤더·JSON/query 엄격 검증, 현재 접근 재검사 | 실제 HTTP 인증/권한/주입/duplicate/null/상한·세션·오류 헤더 시험 |
| BE-KT-001/002/003 | 기존 고정 Wrapper/JDK/Boot와 JDBC 재사용, typed DTO/명시 current union, application proxy transaction | 기존 ConfigurationTest/DatabaseIntegrationTest 회귀 및 새 실제 HTTP↔PG 시험 |
| BE-TX-001/003/004 | actor→scope→list→Story→removal/receipt, rollbackFor Exception, 잠금 뒤 DB 밀리초 시각, 제한된 기존 database 재시도 | receipt/removal 실패 rollback, 실제 Lock 대기·중복/CAS/상한·최종 commit 관측 |
| BE-TX-002 | 외부 Auth/Storage를 잠금 중 호출하지 않음 | 이번 명령은 기존 AccountAccess의 앱 DB 매핑만 사용. 외부 효과/worker는 후속 |
| BE-QUERY-001 | 카드와 공개 신원·집계 일괄 읽기, 원문 전문 미조회, RR snapshot·페이지/전체 union 구분, 1MiB 응답 한도 | 2개/100개 카드 모두 JDBC 호출16회, 실행 계획을 build에 보관. 대규모 성능 보장은 아님 |
| BE-DOC-001 | 제품/시험/private 함수·보조 코드 선언의 한글 KDoc | koreanDocCheck의 PSI 검사·양성/음성 반례. 의미 정확성은 별도 코드 대조 |
| DB-MODEL-001/DB-SCHEMA-001/DB-AUTH-001 | 기존 물리 원본·PK/FK/unique/CHECK, AppUser/Auth subject/session 분리, 관리 객체 제품 쓰기 없음 | 원본 DDL 적용·migration/runtime·schemaComment 회귀, 합성 Auth fixture만 사용 |
| DB-DOC-001/DB-MIG-001 | 원본 SQL/주석 불변, 새 migration 없음 | schemaCommentTest·MigrationSourceTest. 이미 적용한 V1~V4 불변 |
| DB-INDEX-001 | 기존 목록 PK/owner-name unique/position 정렬 인덱스를 재사용 | 실제 EXPLAIN 자료 보관, 근거 없는 인덱스 추가 없음. 운영 규모 부하 확인은 후속 |
| SB-CONFIG-001/SB-DB-001/SB-AUTH-001 | 승인된 Unix socket·고정 일반PG·분리 역할·검증JWT 재사용 | 일반PG 합성 Auth와 과거 로컬Supabase 근거를 구분. 실제 TLS/pooler/Data API 설정은 미검증 |
| QLT-GATE-001/QLT-LOOP-001/QLT-TEST-001 | 단계별 구현→실행→별도 계약 검토→수정, 실제 HTTP OpenAPI와 작은 반례, 기존23개 회귀 | 아래 실행 이력·최종 manifest·check 결과. 미실행 Supabase를 skip 통과로 합치지 않음 |
| API-SPEC-001/API-WRITE-001/API-LIST-001/API-COMPAT-001, FRONT STATE_AND_DATA의 상태/수명 규칙 | 기존 DTO·DELETE 헤더·HMAC 페이지·Mutation 유지. FE 집합 version과 서버 대상 version·incarnation·scope/operation 구분, 완료/취소/결과 불명 분리 | 실제 HTTP261표본·OpenAPI 반례21개, FE adapter와 늦은 응답·계정 전환은 후속 실제 FE 연결 시험. 이번 FE 수정 없음 |

비대상: BE-PIPE의 RSS/AI 생성·발행, SB-FILE의 실제 Storage 정책/업로드, 공급자 구매/메일/측정은 이번 업무에 외부 효과가 없다. 각 기능 구현·실제 환경 승인 시 적용한다. 메모 편집·재정렬·목록 공개 변경/전체 삭제·타인 목록 저장 쓰기 규칙은 합성 원본 읽기/보존만 시험했으며 해당 API 단계에 적용한다. 방치 scope worker는 기존 account 소유 Auth 세션 확인 계약과 공급자 조회 실패 보류를 유지하며 이번에 가동하지 않는다.

### 조회 비용의 한계와 선택

기존 SnapshotPages는 전체 후보의 값·근거를 HMAC snapshot에 결속한다. 따라서 목록 수/항목 수에 비례하는 원본 읽기·직렬화 비용이 있으며 page limit이 DB 후보 전체 비용의 상한은 아니다. 이번에는 본문 전문 조회와 카드별 N+1을 피하고 기존 강한 페이지 변경 검출 계약을 유지했다. BE-QUERY-001의 페이지 범위 원칙에서 이 전체 digest 계산은 기술적 예외다. 대안인 DB keyset+별도 집합 세대는 schema/현재 계약 영향이 있어 이번에 도입하지 않았다. 담당은 후속 backend 조회 성능 검토이며 실제 자료 import/운영 부하 시험 전에 후보 규모·메모 크기·실행 계획·timeout을 확인하고 재검토한다. 응답 한도 초과는413이며 항목/메모를 잘라내지 않는다.

<a id="library-final-review"></a>

## E 최종 실행·연결 재검토 — 2026-12-09

전체 실행의 작업 위치는 저장소 root다. 현재 Wrapper8.14.3와 Corretto21.0.5를 사용했다. 아래 명령은 실제 확인한 로컬 Unix socket과 전용 시험 guard를 통과한 뒤 실행했다. 각 Testcontainers는 고정17.12-bookworm·UTF8·신규 `kostolany_integration_stage7` DB를 사용하며 bootstrap=`fixture_admin`, migration=`foundation_migration`, runtime=`foundation_runtime`, history=`app_migrations`로 분리한다. 일반PG의 `auth.users`는 합성 PK fixture다.

```sh
JAVA_HOME=/Users/jaegeunsong/Library/Java/JavaVirtualMachines/corretto-21.0.5/Contents/Home \
DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock \
KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true \
BE/gradlew -p BE formatCheck koreanDocCheck architectureTest test \
  integrationTest migrationTest schemaCommentTest check bootJar --console=plain
```

실행 로그 생성~마지막 기록: **2026-12-09 06:05:47~06:07:26 UTC** (15:05:47~15:07:26 KST), 종료코드0, Gradle1분39초. `full-check.log`와 `final-execution.json`은 `BE/build/reports/library-20261209/`에 있다. task별 실제 시작 UTC·입력168개 해시·JUnit XML·현재 main class별 해시를 같은 폴더의 `final-verification/`, `final-test-results/`와 manifest에 보존했다. 명령별 임시 포트가 바뀌므로 고정 운영 주소로 사용하지 않는다.

최종 목록 시험의 실제 주소는 PG `127.0.0.1:55011`, Spring `127.0.0.1:62435`, Auth/JWKS 대역 `127.0.0.1:62426`이었다. fixture에서 실제 loopback bind/포트를 확인했고8080/외부 bind를 사용하지 않았다. 각 기존 회귀의 다른 임시 주소는 manifest의 endpoints에 있다. 시험 종료 뒤 연결·Spring·대역·자기 컨테이너를 정리했다.

| 필수 검사 | 이번 결과 |
| --- | --- |
| formatCheck | 실행 성공 |
| koreanDocCheck | 2개 통과, PSI 선언/주석 반례 포함 |
| architectureTest | 3개 통과, Controller 금지 의존·모듈 순환/내부 접근·domain 반례 포함 |
| test | 67개 통과, 기존 설정/HTTP/JWT/표현·migration source 회귀 |
| integrationTest | 171개 통과: 기존137개와 새 목록34개를 이번에 모두 실행 |
| migrationTest | 4개 통과: 신규 적용·재실행·checksum/실패/복구 등 기존 실DB 검사 |
| schemaCommentTest | 1개 통과, 실제 전체 schema/주석 및 반례 |
| check | 위 필수 검사를 집계해 성공. 전체 JUnit248개, 실패/오류/skip0 |
| bootJar | 이번 재생성. 현재 main262개와 JAR 내262개 모두 byte 일치 |
| localEnvironmentGuardTest | 실제 실행, 정상3/거절12·Python 선언 문서 검사 성공 |
| library-contract.cjs | 실제 HTTP261표본·8개 API·형식 위반 반례21개 통과 |
| supabaseTest | **이번 미실행**. 남아 있는 과거 XML1개를248에 합치지 않음 |

Gradle15 actionable task 중10개 실행·5개 UP-TO-DATE였다. 컴파일/일부 자원 생성은 직전 집중 시험의 같은 입력 결과를 사용했다. `checkKotlinGradlePluginConfigurationErrors SKIPPED`는 Kotlin 플러그인의 해당 오류가 없는 보조 task이며 JUnit/필수DB 검사를 건너뛴 것이 아니다. Java NO-SOURCE도 Kotlin 전용 프로젝트의 상태다. 제품 JAR 해시는 `9cdfcfa4e174c6ce5391da626a0ce64401b667d4caa78265cac5ef30971dbdb3`이다.

최종 문서 연결 뒤 기존 정적 검사도 실행했다. `validate_ddl.py`(73테이블/831컬럼·반례10개), `validate_openapi.cjs`(115연산·279예시·거절256개·검토64개), `validate_traceability.py`(양방향/로컬 링크10509개·오류0), `validate_conditional_contracts.py`(6사안/9행·반례8개) 모두 종료0이다. 과거 validation JSON을 덮어쓰지 않도록 결과 파일 쓰기만 `BE/build/reports/library-20261209/contracts/`로 전환했으며 검사 본문·판정은 변경하지 않았다. 원래 검사기의 고정 date 문자열은 당시 작성 메타데이터이고 이번 실제 시각/명령은 같은 폴더 `executions.json`에 별도 기록했다. 이 정적 검사는 실제 HTTP/DB 결과와 구분한다. 수정 문서6개의 상대 링크971개도 존재를 확인했다.

### 실패·수정·재실행 이력

모두 같은 작업 위치/고정 환경이다. 아래 시각은 각 로그 생성~최종 기록 UTC이며 실패 실행을 성공 수치에 합치지 않는다. 집중 시험 명령은 `BE/gradlew -p BE integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest --console=plain`을 중심으로 소스 변경 때 formatApply/koreanDocCheck/architectureTest를 함께 실행했다. 정확히 수행된 task는 각 로그의 `> Task`와 결과를 따른다.

| 로그 | UTC | 종료 | 원인/변경·결과 |
| --- | --- | --- | --- |
| a-compile.log | 05:45:40~43 | 1 | 기존 Page.total의 nullable Long과 새 DTO Int 불일치. DTO를 기존 계약에 맞춤 |
| a-test.log | 05:46:27~33 | 1 | star import와 KDoc 배치 formatter 오류. 명시 import/선언 직전 주석 수정 |
| a-test-fixed.log | 05:46:47~05:47:04 | 1 | 시험 스캔이 기존 검사기 반례 Controller까지 등록. 실제 모듈만 명시 스캔 |
| a-test-context-fixed.log | 05:47:18~31 | 1 | LIB-014 policy의 body 한도 누락으로 정상 조회 POST400. 명시64KiB 허용 |
| a-expanded.log | 05:48:14~39 | 0 | A HTTP4개와 주석/아키텍처 확인 |
| b-test.log | 05:50:37~05:51:02 | 0 | B 포함 HTTP7개 |
| c-test.log | 05:53:30~47 | 0 | C 포함 HTTP10개. 이후 배열 Any 명시로 컴파일 경고 제거 |
| d-test.log | 05:55:27~49 | 0 | D 포함 HTTP13개·주석/아키텍처 |
| e-focused.log | 05:58:45~05:59:25 | 0 | E 연결/실패/순서 경합 HTTP22개 |
| e-review.log | 06:01:02~29 | 0 | 소유권·100개/페이지/실패·쿼리 수 보강 HTTP28개 |
| e-final-focused.log | 06:03:18~47 | 0 | Unicode·양방향 종료 경합·응답 미소비·조회 snapshot HTTP33개 |
| e-contract-review.log | 06:05:02~32 | 0 | 충돌 retry/큰 응답 경계 HTTP34개 |
| full-check.log | 06:05:47~06:07:26 | 0 | 최종 전 영역248개·bootJar 성공 |

응답 유실 시험은 HTTP 응답 body를 소비하지 않고 commit 후 같은 operation을 재전송한 경우다. 실제 socket 강제 단절·모바일 통신 복구를 시험한 것은 아니다. 경합은 barrier 및 DB advisory/row 잠금으로 독립 연결을 겹쳤고 종료/Block/재추가의 핵심 순서는 `pg_stat_activity`의 실제 Lock 대기를 관측했다. 임의 sleep이나 응답 순서를 commit 증거로 쓰지 않는다. 시험용 trigger/함수는 전용 DB에서 finally로 제거했다.

### 코드·산출물·보존 대조

- A: `collections/api/ListController.kt`, `collections/application/ListQueries.kt`, `library/application/Lists.kt`·`ListRecords.kt`, `library/infrastructure/ListRepository.kt`. `reading/application/StoryCards.kt` 추출과 `RelatedStories.kt`의 동일 소비 연결.
- B: `collections/api/ListCommandController.kt`, `collections/application/ListCommands.kt`, `library/domain/ListNames.kt`, `library/application/ListMutations.kt`·`infrastructure/ListMutationRepository.kt`.
- C/D: `collections/api/ItemController.kt`, `collections/application/ItemCommands.kt`와 위 library 저장 계약. LIB-023의 기존 ScopeAccess/종료 처리 재사용; scope 제품 코드는 변경하지 않았다.
- E: `collections/LibraryApiIntegrationTest.kt`, 기존 `ArchitectureTest.kt`의 실제 Controller 허용 목록과 `ReadingApiIntegrationTest.kt`의 모듈 스캔/31개 연산 확인. `BE/validation/library-contract.cjs` 및 `BE/build.gradle.kts`의 검사 입력 manifest 연결. 경로의 Kotlin 루트는 `BE/src/main/kotlin/com/kostolany/server/`, 시험은 `BE/src/test/kotlin/com/kostolany/`다.
- 문서: 이 결과 하나를 원본으로 EXECUTION_PLAN·BACKEND_READING_RESULT·BE/README·FE 후속 색인·DB_API_INTEGRATION_CHECKLIST에서 연결했다. 이전 S7-RD10/각 묶음·S6-R01~06·FE timeout2건 이력은 보존한다.

착수 manifest의 FE/Web/medium/DDL/OpenAPI/기존 validation 대상1191개 tracked 파일은 모두 같은 해시다. 새 migration/Entity는 없으며 자동 DDL·clean/baseline/repair를 사용하지 않았다. 원본4파일의 SHA-256은 다음과 같고 생성된 V1~V4의 외곽 BEGIN/COMMIT 제거 동등성을 이번 MigrationSourceTest로 확인했다.

| 원본 | SHA-256 |
| --- | --- |
| 000_prerequisites.sql | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| 010_confirmed_structure.sql | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| 020_conditional_measurement.sql | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| 030_internal_support.sql | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |

최종 Docker 컨테이너0개. Docker Desktop 자체는 종료하지 않았다. 보존된 Supabase DB/Storage 볼륨2개와 `BE/build/supabase-stage7`는 재시작/삭제/초기화하지 않았다. 데이터는 Docker VM의 `/var/lib/docker/volumes/supabase_db_kostolany-stage7/_data`, `/var/lib/docker/volumes/supabase_storage_kostolany-stage7/_data`에 남아 있다. 이 둘의 제거는 이번 승인이 아니며 향후 별도 승인·백업 판단 후 이름으로 한정한다. 전체 prune/reset을 하지 않는다. 이번 시험의 일회성 컨테이너·임시 DB는 종료 시 정리됐고 build의 도구·로그·해시·계획 근거는 재현 자료로 보존했다.

### 완료와 후속 경계

| 구분 | 판정 |
| --- | --- |
| 이번8개 제품 API | 구현·정상/실패/권한·page/전체소속·중복/CAS·실DB 경합 검증 완료 |
| 원자성/수명 | 목록/항목/removal/receipt 함께 commit/rollback, 새 incarnation·메모/이웃 복구·scope 종료 원문 정리 연결 완료 |
| 실제 Spring↔일반PG | 승인된 전용 환경에서 완료. 단순 mock/H2 시험 아님 |
| Auth/공개 목록/메모/saved | 통제된 JWT/Auth 대역·합성 상태로 검증. 실제 로그인/사용자 자료 성공은 아님 |
| 로컬Supabase | 첫 묶음 관리 객체·migration/runtime 근거 유지. 이번 재실행 없음 |
| 실제 Supabase/Storage·TLS/pooler/Data API 설정 | 미검증. 일반PG·로컬 비TLS 결과로 대체하지 않음 |
| FE/기기·실제 재현 자료 | 미연결. 기존 FE 구현을 다시 미구현으로 분류하지 않으며 실제 서버 adapter/실행이 잔여 |
| 목록 영역 전체 | 미완료. LIB-005/006/007/011/012/013/015와 하이라이트/이력 등 제외 API는 미착수 |
| 서비스 전체 | 서비스7 진행 중(31/115). 서비스8~10 미착수·조건부9행/6사안 유지 |

이번 최종 검토 범위에서 발견한 미해결 제품 오류는 없다. 이 판정은 현재 합성 자료·통제된 대역·일반PG에서의 계약/실행 범위이며 실제 공급자·기기·운영 전체 무결함 보장이 아니다. 후보 전체 digest의 운영 성능, 실제 socket 단절·기기 취소/계정 전환, 방치 scope 정리와 자료 보존/복구 운영은 후속 검증이다.

FE adapter에서는 문자열 fixture ID를 검증된 UUID 매핑으로 바꾸고 list.version/metadataVersion/compositionVersion/itemVersion/publicEpoch/incarnation을 각각 보관해야 한다. LIB-001의 page memberships는 해당 page만 의미하며 전체 bookmark는 LIB-014 또는 모든 목록의 확정 자료로 계산한다. DELETE는3개 필수 헤더와 선택 scope 헤더를 사용한다. Remove 응답의 removalId와 현재 인증 session의 scope가 있어야 Undo를 제출할 수 있고, 생략 scope 제거는 Undo가 없다. 실패/결과 불명은 같은 operation·같은 입력으로 확인하며 새 사용자 의도의 operation과 섞지 않는다. 오래된 appliedVersion을 최신 current로 덮어쓰기 근거로 사용하지 않고 화면/계정 세대가 바뀐 늦은 응답을 버린다. 공개 목록의 현재 접근/epoch와 캔슬·생성·저장의 별도 transaction 의미를 유지한다.

다음 구현 후보의 순서는 다음과 같으며 이번에 시작하지 않았다.

1. **목록 관리 LIB-005/006/007**: 이름/설명 수정·전체 삭제·공개 범위 변경. Reading list 보호, metadata/전체 version과 공개 epoch, 저장 관계 무효화, 삭제 후 current/receipt·removal 원문 정리·현재 접근을 먼저 대조한다.
2. **메모/재정렬 LIB-011/012**: incarnation/itemVersion CAS와 UTF-8 메모 한도, composition snapshot의 전체 ID 순열, 메모와 순서의 독립 버전·동시 Remove/Restore 경합을 검증한다.
3. **타인 목록 저장 LIB-013/015**: 개인 저장 version·현재 public epoch·owner Block·공개 철회 후 최소 표식과 실제 count. 이번의 최소 읽기를 재사용하며 새로운 관리 권한을 만들지 않는다.

위 후속 백엔드 구현 자체에는 실제 공급자 계정 준비가 선행 차단 조건이 아니다. 실제 자료/FE 연결에 착수하기 전에는 Story·작성자·Publication·목록의 안정적 UUID 매핑과 사용 가능한 원본/공개 상태, 검증된 배포 bundle manifest를 준비한다. 실제 Auth 연결 단계에는 테스트 전용 프로젝트의 issuer/audience/JWKS·signing key 종류·session_id 갱신/재로그인 조건을 보안 주입 경로와 함께 확인한다. 키/비밀번호/개인 원문을 문서나 채팅으로 받을 필요는 없다. 방치 scope worker는 account 소유 Auth 세션 폐기 확인의 권한·조회 실패 보류·재시도/정리 범위를 별도로 승인한 단계에서 검증한다.

조건부는 CA-P03(CA-F17/MM-F15 같은 사안), MM-P01, MM-U01, NS-U01, NS-U02, NS-U03의6사안/9행 그대로다. Undo 원문 정리는 NS-U03 전체 보존/폐기/복구 완료가 아니며 목록 저장은 다운로드·방문·읽기 측정이 아니다. 커밋·push·배포·외부 문의·실제 공급자 호출·다음 묶음은 수행하지 않았다.


<a id="library-rereview-20261209"></a>

## S7-L04 추가 재검토 — 2026-12-09

사용자의 재검토 요청으로 현재 코드·상세 계약·시험을 별도로 다시 대조했다. 착수 HEAD는0900c58381405d129d60675d4c2f7a9f5b53c41c 그대로이며 이전25개 미커밋 파일은 직전 최종 manifest와 모두 같았다. 이들을 기존 작업으로 보존하고 그 위에서 필요한 수정만 했다. 재검토 근거는 `BE/build/reports/library-rereview-20261209/`에 구분하여 남긴다.

**확인한 결함:** `LIBRARY_COMMUNITY/DATABASE.md`의 DB-LIB-04/공통 저장 계약은 Restore의 SYS receipt 결과를 복구 incarnation으로 정한다. 기존 ItemCommands.restore는 `result_kind=removal/result_id=removalId`를 기록하여 제거 자료와 복구 결과의 식별자를 혼용했다. HTTP 결과의 removalId는 맞았지만 내부 최소 결과 참조가 계약과 달랐다. 실제 HTTP/DB 회귀 `rRestoreReceiptKeepsOriginalIncarnation`을 먼저 추가했고 수정 전35개 중 해당1개가 `expected item / actual removal`로 실패했다. 실패 로그와 XML을 보존했으며 이를 통과로 집계하지 않는다.

**수정:** 첫 Restore와 이미 restored 상태의 새 확인 명령 모두 `result_kind=item/result_id=restoredIncarnation`을 기록한다. 최초 적용 버전 조회는 actor·target list·명령 종류·복구 incarnation을 모두 결속한다. HTTP의 removalId·current union·과거 appliedVersion, 정상 replay의 무재적용, 새 명령의 scope 활성 조건은 유지한다. 제거 기록의 restored_incarnation과 SYS receipt는 같은 transaction에서 확정한다. 과거 본문/메모를 receipt에 복제하지 않는다.

제품 수정은 `collections/application/ItemCommands.kt`, `library/application/ListMutations.kt`, `library/infrastructure/ListMutationRepository.kt`의3파일이다. 새 schema/DDL/forward migration은 필요하지 않다. 이번 미배포 구현의 앞선 잘못된 receipt는 종료된 일회성 시험 DB에서만 생성했으며 운영/공유 DB나 보존 Supabase 데이터의 repair·변환을 수행하지 않았다. API 형식과 원본 상세/DDL은 변경하지 않았다.

**시험 보강3개:**

- `rRestoreReceiptKeepsOriginalIncarnation`: 실제 성공의 receipt/removal incarnation 일치, 복구 후 다시 제거한 상태에서 같은 operation과 다른 확인 operation 모두 재삽입 없음, 최초 appliedVersion과 현재 version 분리.
- `rRemovalAndRestoreVersionCeilings`: remove/restore 각각 상한 직전 성공·상한 새 변경 거절·성공 replay, 거절 시 메모/payload/항목/version 불변, 이미 restored 확인은 버전 증가 없이 허용.
- `rCompletedReceiptKeepsScopeSessionBoundary`: scope 종료 뒤 같은 인증 세션의 과거 remove/restore 확인은 허용, 다른 세션·다른 계정에는 성공 receipt도 미공개, 같은 operation을 다른 목록에 재사용하면 OPERATION_CONFLICT.

BE-TX-001/003·API-WRITE-001·QLT-LOOP-001/TEST-001의 계약→실패 재현→최소 수정→독립 DB 관측을 적용했다. BE-DOC-001/BE-ARCH-001/002 검사를 새 시험과 변경 코드에 다시 적용했다. 수정 후37개 목록 통합 시험·주석2개·아키텍처3개가 통과했다. 명령은 기존 고정 환경의 `BE/gradlew -p BE formatApply koreanDocCheck architectureTest integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest --console=plain`이며 로그는 receipt-fixed.log다.

인접 재검토에서는 create/add/remove/restore의 명령 종류·지문/결과 참조, 삭제/권한 철회 current, same-state 버전·처리 시각, scope 잠금과 actor 직렬화, 페이지 및 전체 membership union을 대조했다. List.itemCount는 DTO의 명시 규칙대로 public view의 표시 가능 수/library view의 소유 구성수를 구분한다. API 절의 간략한 owner/visitor 설명을 이유로 공개 Unlisted 노출이나 count 정책을 바꾸지 않았다. 기존23개·S7-RD10 회귀, profile/관계 표시 snapshot과 무행/오류 구분을 유지한다.


### S7-L04 실행 결과·종료 판정

작업 위치는 저장소 root, Corretto21.0.5·Wrapper8.14.3·Docker28.5.1·고정PG17.12-bookworm을 재사용했다. DOCKER_HOST는 확인된 `unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`·`TESTCONTAINERS_RYUK_DISABLED=true`다. 전용 Testcontainers/loopback만 사용했고 설치·전역 설정 변경·Supabase 시작은 없었다.

| 실행 | UTC 시작~종료 | 결과 |
| --- | --- | --- |
| receipt-red.log: formatApply + 목록 integrationTest | 07:21:12~07:21:44 | 종료1,35개 중 새 회귀1개 실패. receipt 결과 종류 불일치 재현 |
| receipt-fixed.log: formatApply/koreanDocCheck/architectureTest + 목록 integrationTest | 07:22:48~07:23:24 | 종료0,목록37개·주석2개·아키텍처3개 성공 |
| full-check.log: formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar | 07:23:54~07:25:39 | 종료0,전체251개 성공·실패/오류/JUnit skip0,1분45초 |

최종 JUnit 구성은 test67 + koreanDocCheck2 + architectureTest3 + integrationTest174 + migrationTest4 + schemaCommentTest1 =251이다. integrationTest는 기존137개와 목록37개를 실제 실행했다. 주석/아키텍처는 이번 집중 검증에서 같은 최종 입력으로 실행했고 전체 명령에서는 UP-TO-DATE였다. 전체 task15개 중8개 실행·7개 UP-TO-DATE이며 필수DB 검사를 건너뛰지 않았다. supabaseTest는 이번 미실행이며 과거 XML을 집계에서 제외했다.

bootJar는 이번에 재생성했고 SHA-256은 `9cf8614b04e6bd5135362a150d936e13abb306e33d67dd878553a9193d28e90b`다. 현재 main262개와 JAR 클래스262개가 byte 단위로 일치한다. 실제 HTTP292표본/8개 API와 OpenAPI 대조·반례21개가 통과했다. 최종6개 task의 검증 입력168개 해시가 현재 소스/계약과 모두 일치한다. `final-execution.json`·`final-verification/`·`final-test-results/`에 보존했다. DDL/OpenAPI·전체 추적의 정적 검사는 앞선 실행 이후 입력이 같으므로 다시 통과 수치를 만들지 않았다.

수정 후 별도 최종 대조에서 scope 소유권 확인→receipt 비교→actor/scope/list 잠금→재확인→새 명령의 현재 상태→원본/제거 소비/receipt의 원자 확정을 다시 확인했다. 후속 제거·새 추가·상한·scope 종료 후 replay가 원본을 재적용하지 않는 점과 현재 result의 공개 범위를 재검증했다. 확인 범위의 미해결 발견 오류는0이다. 실제 공급자·운영·기기 전체에 대한 무결함 보장은 아니다.

FE/Web/보관medium·기존 원본 DDL/OpenAPI/validation·보존 Supabase는 불변이다. 이번 생성한 시험 컨테이너/서버는 종료하고 기존 DB/Storage 볼륨2개는 보존했다. 조건부9행/6사안과 실제 프로젝트·FE/기기·운영 성능·방치 scope worker 잔여는 유지한다. 사용자 요청의 재검토·필요 수정까지만 수행했으며 commit/push·다음 기능 묶음은 진행하지 않았다.


## 후속 로컬 커밋 승인 — 2026-12-09

사용자의 명시적 커밋 요청에 따라 일곱 번째 묶음의 제품 구현·시험·문서와 S7-L04 수정을 로컬 커밋에 포함한다. 직전 검증본의25개 변경 파일·검증 입력168개·bootJar 해시 일치를 확인했다. 제품/시험은 마지막251개 통과본 그대로이며 변경 없는 전체 검사를 반복하지 않았다. 이 커밋 인계를 위해 이 문서와 EXECUTION_PLAN에 승인 이력만 추가했다. 위 커밋 제외 표현은 각 작업 당시 이력이다. push·배포·다음 묶음 착수는 수행하지 않는다. 다음 요청 후보는 LIB-005/006/007 목록 관리3개이며 메모/재정렬·타인 목록 저장은 별도 후속이다.
