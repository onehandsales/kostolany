# 서비스7 목록·저장·Remove/Restore 구현 기록

**여덟 번째 묶음 커밋 인계 — 2026-12-09:** 사용자 요청으로 목록 관리3개 API와 S7-L06 추가 검토를 로컬 커밋에 포함한다. 직전 검증본의15개 변경 파일·검사 입력168개·bootJar 해시/main264개 일치를 확인했다. 제품/시험은 마지막276개 통과본 그대로이며 변경 없는 전체 검사를 반복하지 않았다. 이 인계 기록과 EXECUTION_PLAN의 승인 이력만 추가했다. 아래 커밋 제외 문장은 각 작업 당시 범위이며 이번 요청은 로컬 커밋을 승인한다. push·배포·다음 메모/재정렬 묶음은 수행하지 않는다.

**최신 — S7-L06 추가 재검토(2026-12-09):** [이름 경쟁·이름 재사용 뒤 replay·공개 철회 rollback 검증](#library-management-rereview-20261209)에 시험3개를 추가했다. 제품 코드 불변·전체check276개 통과·실패/오류/JUnit skip0, bootJar UP-TO-DATE·기존 해시/현재 main264개 일치. 제품34개·실제 연결/조건부 잔여는 유지한다. 아래273개는 최초 구현 실행 이력이다.

**여덟 번째 묶음 최초 구현(2026-12-09):** [목록 이름·설명/공개 범위/전체 삭제3개 API](#library-management-20261209)의 제품 구현·격리 검증·별도 검토를 완료했다. 전체check273개 통과·실패/오류/JUnit skip0, 제품 HTTP34개다. 최종 bootJar는 UP-TO-DATE이며 이번 생성본과 현재 main class264개의 byte 일치를 확인했다. 아래31개/251개와 일곱 번째 묶음 착수·커밋 승인은 이전 이력이다. 이번 착수/최종 HEAD는 `7d50b539475bfc959cdf89c55cc8a433ebbd9259`이며 커밋·push는 하지 않았다. 서비스7 전체·실제 프로젝트/FE/기기 연결은 미완료다.

착수: 2026-12-09, HEAD `0900c58381405d129d60675d4c2f7a9f5b53c41c`, 작업 트리 clean. 인계 기준과 일치. 기준 해시는 `BE/build/reports/library-20261209/baseline.json`에 보관한다. 커밋·push는 이번 승인 범위가 아니다.

확인한 최근 커밋은0900c58(본문/설명/관련 글)→1cd624e(숨김/scope)→5fe5e84(이메일/개인 관계)→aa6c45d(카탈로그/팔로우/온보딩)→ab290aa(계정 추가 검토)다. 최종 HEAD도 착수 값 그대로이며 기존 미커밋 변경은 없었다. 편집 전 대상 파일 상태·착수 해시를 재확인했고 다른 작업의 되돌리기/정리를 하지 않았다.

일곱 번째 묶음 당시 상태: 승인된 A~E와 [S7-L04 추가 재검토](#library-rereview-20261209)를 완료했다. Restore receipt 결과 참조를 기존 설계에 맞춰 수정하고 시험3개를 추가했다. 당시 전체check는251개 통과·실패/오류/JUnit skip0, 제품 API는31개다. 아래248개·기존214개·과거 로컬Supabase 결과는 당시 근거로 보존한다. 서비스7 전체 완료는 아니다.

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

<a id="library-management-20261209"></a>

## 여덟 번째 묶음 — 목록 메타·공개 범위·삭제

착수 HEAD는 인계와 같은 `7d50b539475bfc959cdf89c55cc8a433ebbd9259`, main·미커밋 변경0이다. 적용 범위/상위 경로 AGENTS.md는 없다. 착수 파일 해시는 `BE/build/reports/library-management-20261209/baseline.json`에 기록했다. 앞선251개 시험·262개 class·커밋 승인은 일곱 번째 묶음의 이력이며 이번 실행·커밋 승인으로 사용하지 않는다. 이번은 LIB-005→007→006 순서, 다음 LIB-011/012는 미착수다.

### A 계약·원본·구조 판단

- REQ-LIST-002 → FE `ListEditorSheet`/`validateListName`/`createUserListStore.renameList`/`listEditing.test` → LIB-005 `EditListRequest` → DB-LIB-01 `app.story_list`/DB-SYS-01 `app.command_receipt` → `collections.ListCommands.edit`/`library.ListMutations` → `managementPatch*` 실제 HTTP 시험.
- REQ-LIST-005/006 → `LibraryScreen`/공개 목록 store의 private 전환·저장 효력 → LIB-007 → 같은 목록+DB-LIB-03 `saved_list` 현재 epoch 투영. saver 행 삭제·새 저장 API는 제외한다.
- REQ-LIST-002/005 → FE delete·공개 목록 무효화 → LIB-006 → 목록 tombstone/DB-LIB-02 항목/DB-LIB-04 removal. Story·discussion/report·다른 목록은 보존한다.
- 보관 `Library/List detail`·`Making a list private`·`Deleting a list` 분석과 [private 확인 화면](../medium/flows/Library/List%20detail/Making%20a%20list%20private/screens/03_sc_95e504331794455fb4776bd322254c76.png), [delete 확인 화면](../medium/flows/Library/List%20detail/Deleting%20a%20list/screens/03_sc_a1562b1931fc4650a544861094934588.png)을 직접 확인했다. 각각 타인 Library에서의 제거와 Story 보존 안내다. 편집 화면 전체·타인 계정·네트워크 실패 전수 실행을 주장하지 않는다. FE는 이름/설명과 공개 선택을 하나의 mock 저장 모델로 다루지만 서버는 metadata CAS PATCH/visibility와 전체 CAS DELETE를 분리한다. adapter는 각 commandKind/operation/조회 버전을 구분해야 하며 전송 후 닫기를 rollback으로 해석하지 않는다.
- 기존 `collections→library` 조율을 유지한다. API는 DTO·전송 검사, ListCommands의 실제 Spring transaction은 actor→list→removal(ID순)→receipt, library 공개 MANDATORY 계약이 저장을 소유한다. 삭제가 scope를 역순 잠그지 않으며 같은 actor의 scope 종료/remove/restore와 직렬화한다. discussion을 잠그거나 수정하지 않는다. 새 범용 엔진·구조·migration은 필요 없다.
- PATCH는 입력한 필드만 정규화·지문에 반영하고 생략은 null 내부 표식으로 구분한다(HTTP 명시 null은 거절). 현재 DB 값을 지문에 합치지 않아 이후 다른 필드 수정 뒤에도 정상 replay를 확인할 수 있다. 메타 승인마다 metadata/전체 버전 증가, 동일 내용은 표시 updatedAt 유지. 공개 same-state도 epoch/표시 시각 유지, public→private에서만 epoch 증가. 삭제는 네 version/epoch 상한을 먼저 검사한다.
- 삭제로 무효가 된 **active** removal은 `invalidated`로 종결하고 payload를 지운다. scope 자체 종료인 `ended`와 구분하며 이미 restored/invalidated/ended인 결과는 보존한다. 이는 기존 terminal+payload 삭제 계약의 내부 상태 선택이며 새 복구 정책이 아니다.

### 환경·검증 계획

Docker28.5.1·Corretto21.0.5·Wrapper8.14.3·기존 PostgreSQL17.12-bookworm arm64 이미지(digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`)를 확인했다. Unix socket은 `/Users/jaegeunsong/.docker/run/docker.sock`, 전용 DB는 `kostolany_integration_stage7`/UTF8, admin/migration/runtime은 기존 `fixture_admin`/`foundation_migration`/`foundation_runtime`이다. DB·Spring·HTTP/JWKS는127.0.0.1 임시 포트로 시험하며 자동 bind assertion·접속 guard를 재사용한다. 자원은 시험마다 close, 산출물은 위 build 경로에 보관한다. 기존 컨테이너0, Supabase DB/Storage 볼륨2개와 `build/supabase-stage7`는 보존한다. 실제 공급자·TLS/pooler·Supabase 신규설치 검사는 이번 실행하지 않는다.

### B~D 구현·단계별 별도 대조

B는 `EditListRequest`의 `@param:JsonSetter(nulls=FAIL)`을 실제 HTTP로 확인했다. 누락은 유지·null은400, 둘 다 생략도400이다. 생성과 같은 ListNames 정규화를 재사용하고 단독 surrogate/NUL·길이/예약어를 검사한다. actor 잠금과 기존 이름 unique를 함께 사용하며 UPDATE의 NOT EXISTS가 다른 활성 목록 이름 충돌을 LIST_NAME_CONFLICT로 반환한다. 실패한 PostgreSQL transaction에서 후속 조회로 복구하지 않는다. 메타 CAS와 전체 승인 버전·표시 시각·epoch/항목 보존을 대조했다. B 집중41개 성공.

C는 공개 명령과 메타 수정이 metadataVersion을 공유함을 실제 경쟁으로 확인했다. active saver 행/version/시각은 그대로 두고 publicEpoch 불일치로 효력을 제거한다. 재공개 뒤 saved=false·savedVersion 기존값·saveCount=0, 과거 cursor와 다른 계정 접근을 검사했다. same-state는 metadata/전체 버전만 증가, 새 epoch와 표시 시각을 만들지 않는다. C 집중44개 성공.

D는 목록 전체 version CAS와4개 증가값(version/metadata/composition/epoch)의 상한을 확인했다. tombstone과 항목 삭제·active removal invalidated/payload 정리·receipt가 같은 transaction에 있다. restored/invalidated/ended의 최소 결과, 특히 S7-L04 incarnation 결속은 변경하지 않는다. scope·Story·다른 목록·saved·합성 discussion/report 전체 원본을 보존한다. 목록 삭제는 source scope를 종료하지 않으며 scope 종료와는 actor 잠금으로 직렬화한다. D 수정 후53개 성공. `ordered`는 첫 transaction의 시험 전용 trigger/advisory lock과 두 runtime 연결의 pg_stat_activity Lock 대기를 확인하고, finally에서 장치·연결·worker를 정리한다. 삭제 선행/기존 명령 선행, scope 종료/삭제 양방향 결과와 commit 전후 guest 읽기를 확인했다.

### 규칙 → 구현 → 실제 검증

| 적용 규칙 | 이번 적용 위치 | 확인 근거 |
| --- | --- | --- |
| ENG-RULE-001/002, API-SPEC-001·API-COMPAT-001 | 기존 상세/DDL/OpenAPI와 ListEditorSheet·LibraryScreen·공개 목록 계약 대조, 기존 endpoint 의미 유지 | 위 요구 추적, LibraryApiIntegrationTest 실제 표본과 `library-contract.cjs`의11개 API·위반 반례 |
| API-SEC-001, BE-SEC-001, SB-AUTH-001 | ListCommandController의 엄격 DTO/헤더·AccountAccess, `managed` 소유자/custom 검사 | managementAllRoutesEnforceAuthenticationAndTransport·PatchStrictInputsAndOwnership·DeletionHeadersAndProtection |
| API-WRITE-001, BE-TX-001/003/004 | ListCommands transaction·actor/list 잠금·canonical 지문·receipt 전후 확인·capacity, library MANDATORY | metadata CAS/전체 CAS·same-state/replay·각 버전 상한·PayloadRaces·삭제/기존 명령 선행 경합·receipt/removal 실패 rollback |
| API-LIST-001, BE-QUERY-001 | 기존 ListQueries REPEATABLE READ·SnapshotPages·saved epoch 투영 재사용 | VisibilityRevokesSavedEpochAndPages·ReadersObserveCommitBoundaryAndCurrentAccess·MetadataPageInvalidation, 기존100개 카드 query 시험 |
| BE-ARCH-001/002, BE-KT-002/003, DB-MODEL-001 | collections 조율→library 공개 계약, API에서 repository 접근 없음, 최소 JDBC 원본만 사용 | architectureTest 실제 bytecode·금지 의존 반례, 실제 HTTP→proxy→runtime PG |
| BE-KT-001, DB-MIG-001, SB-DB-001 | 기존 고정 빌드·원본000~030·역할 분리·IsolatedDatabase 재사용 | 전체 migration/runtime 권한·Spring transaction·schemaComment 회귀, source manifest/DDL 해시 |
| BE-DOC-001, DB-DOC-001 | 추가 제품/시험/검사기 선언 주석, DDL 주석 불변 | koreanDocCheck PSI·자체 반례, schemaCommentTest 실제 catalog/누락 반례 |
| QLT-WORK-001·QLT-LOOP-001·QLT-TEST-001·QLT-TEST-002·QLT-GATE-001·QLT-DONE-001 | 단계별 결과·실패 보존·독립 연결·실행 대상 guard·최종 gate와 본 기록 | B/C/D/E 로그·XML·실행 입력 manifest·별도 재검토 |

DB-AUTH-001은 기존 synthetic Auth와 앱 신원/FK를 회귀하고 관리 Auth 객체 수정은 하지 않는다. DB-SCHEMA-001·DB-INDEX-001은 기존 제약/색인·쿼리 재사용 범위이며 새 구조/색인은 없다. BE-TX-002·CONTENT_PIPELINE의 외부 효과/수집/생성, SB-FILE-001의 실제 Storage는 해당 기능 구현/실제 연동 시 적용한다. FRONT_AGENT의 상태/비동기 수명은 adapter 인계에 적용하고 FE 코드는 변경하지 않는다. 삭제 원문 정리를 운영 보존 정책 확정으로 확대하지 않는다.

### 실패 기록과 수정 이유

1. `b-edit.log` 종료1: 새 시험이 `failReceipt`의 HttpResponse 반환 callback에 Unit을 반환하여 compileTestKotlin 실패. 시험 호출을 기존 helper 계약에 맞췄고, 작성 중 잘못 적은401 예상 코드를 실제 AUTH_REQUIRED로 바로잡았다. `b-edit-fixed.log` 종료0·41개. 제품 계약 완화 없음.
2. `d-delete.log` 종료1:49개 중1개 실패. JDBC bytea의 Kotlin ByteArray가 Map.equals에서 객체 참조로 비교되어 보존된 removal에도 false였다. `to_jsonb(row)::text`로 전체 값을 비교하도록 수정하고 report도 열 이름 비교에서 전체 값 비교로 강화했다. 실패 XML은 `d-failure`에 보존한다. `d-delete-fixed.log` 종료0·53개(추가 순서 고정 경합4개 포함). 제품 SQL/상태 기대값은 바꾸지 않았다.
3. E는 각 route의 인증·전송·Publication 보호, 다른 payload 동시 제출, 계정/명령 종류 격리, 삭제 후 메타 replay, 페이지 무효화를 추가했다. `e-focused.log` 종료0, 목록56개·주석2·아키텍처3 및 환경 guard 통과. 이후 별도 검토에서 메타/구성 독립성·응답 미적용 후 재확인·결과 조회 실패 rollback의 직접 증거를3개 보강했다. 최종 전체 실행 결과는 아래에 구분한다.
4. 첫 `full-check.log` 종료1: integration196개 중 새 projection 장애 시험1개 실패. 실제503 FILTER_UNAVAILABLE/later를 일반 DB 쓰기 오류 WRITE_RETRY_REQUIRED/sameOperation으로 잘못 예상한 시험 오류다. 기존 Relationships의 명시적 fail-closed 계약과 CONTRACTS의503을 재대조하고 기대값만 수정했다. 원본/receipt rollback과 같은 operation 재시도 assertion은 유지한다. 실패 XML은 `full-failure`, 명령 시각/종료는 `full-command.json`에 보존한다. 이 실패로 migration/schemaComment/check는 그 명령에서 실행되지 않았으며 통과로 집계하지 않는다.

실제 socket 단절은 시험하지 않았다. HTTP client가 받은 응답을 업무 상태에 적용하지 않고 동일 operation으로 확인한 시험이며, 네트워크/FE 취소·늦은 응답·기기 연결 완료로 부르지 않는다. 운영 대량 목록 삭제의 지연·DB 연결 예산은 부하 자료로 별도 확인해야 한다. 작은 fixture의 bounded 성공으로 운영 성능을 보증하지 않는다.

### S7-L05 최종 실행·독립 재검토·완료 판정

작업 위치는 `/Users/jaegeunsong/Desktop/workplace/kostolany`다. 2026-12-09T07:48:24Z에 clean HEAD를 확인했고, 편집 전 각 대상 상태/해시를 다시 확인했다. 기존 미커밋 변경은 없었으며 다른 터미널의 파일·자원을 정리하지 않았다. 제품/시험 검증 후 인계 문서만 갱신하고 최종 입력 manifest를 다시 대조했다.

다음 환경과 Wrapper 명령을 사용했다. 플래그만으로 대상을 승인하지 않고 실제 socket·고정 이미지·loopback bind·신규 DB/역할·UTF8 guard를 먼저 확인했다.

```sh
JAVA_HOME=/Users/jaegeunsong/Library/Java/JavaVirtualMachines/corretto-21.0.5/Contents/Home \
DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock \
KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true \
BE/gradlew -p BE formatCheck koreanDocCheck architectureTest test \
  integrationTest migrationTest schemaCommentTest check bootJar --console=plain
```

아래 시각은 UTC(한국 시각은+9시간)다. 개별 B~E 집중 명령은 같은 환경에서 `integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`를 사용했다. E는 formatApply/formatCheck·koreanDocCheck·architectureTest도 연결했다. B~E 로그 시각은 파일 생성/마지막 기록 구간이며 전체 명령 시각은 실행기의 시작/종료 기록이다. 각 로그·XML·당시 manifest는 `BE/build/reports/library-management-20261209/`에 보존한다.

| 로그/명령 | UTC 시작~종료 | 종료 | 결과 |
| --- | --- | --- | --- |
| b-edit | 07:50:53~07:50:56 | 1 | 새 시험 callback 컴파일 오류, DB 미실행 |
| b-edit-fixed | 07:51:11~07:51:34 | 0 | 목록41개 |
| c-visibility | 07:53:20~07:53:43 | 0 | 목록44개 |
| d-delete | 07:56:07~07:56:33 | 1 | 목록49개 중 bytea 비교 시험1개 실패 |
| d-delete-fixed | 07:58:03~07:58:27 | 0 | 목록53개 |
| e-focused | 08:00:17~08:00:56 | 0 | 목록56개·KDoc2·아키텍처3 |
| full-check | 08:02:20~08:04:05 | 1 | 새 시험의 오류 코드 예상 불일치, 전체 gate 미완료 |
| e-projection-fixed | 08:04:30~08:05:11 | 0 | 목록59개·KDoc2·아키텍처3 |
| full-final | 08:05:28~08:07:15 | 0 | 전체check 성공, 아래273개·bootJar 확인 |

| 최종 필수 검사 | 결과·실행 구분 |
| --- | --- |
| formatCheck | 최종 명령에서 실행·성공 |
| koreanDocCheck | 이번 수정 후08:04:38Z 실행2개 성공; 최종 명령은 UP-TO-DATE |
| architectureTest | 이번 수정 후08:04:40Z 실행3개 성공; 최종 명령은 UP-TO-DATE |
| test | 최종 명령에서67개 성공 |
| integrationTest | 최종 명령에서196개 성공, 그중 목록59개(이번22개 추가) |
| migrationTest | 최종 명령에서4개 성공 |
| schemaCommentTest | 최종 명령에서1개 성공 |
| localEnvironmentGuardTest | 최종 명령에서 양성3/음성12·Python 선언 검사 성공, JUnit 수에는 미포함 |
| check | 필수 task 집계 성공; JUnit 합계273·실패/오류/skip0 |
| bootJar | 이번 첫 full-check에서 생성; 최종은 UP-TO-DATE. 현재 main264개와 jar class 전체 byte 일치 |

Kotlin plugin의 조건부 `checkKotlinGradlePluginConfigurationErrors SKIPPED`와 Java 소스 없는 task의 NO-SOURCE는 로그 그대로이며 필수 DB/JUnit 미실행을 숨긴 것이 아니다. 별도 supabaseTest는 실행하지 않았고 예전 XML1개는273개에 포함하지 않았다. 로컬Supabase 관리 객체·권한 근거는 공통 기반 당시 결과로만 유지한다.

최종6개 시험 task의 입력168개가 모두 현재 소스/계약/DDL과 일치한다. 공통 manifest SHA-256은 `c99c749079d5aa4c5a8567f4732dba2a7d26aff0bb6e7d6a4308dad0f535f871`, jar SHA-256은 `0446cff309525a6b92c225bff53677a55d99328d0e51d04d7619a2a606834565`다. `final-verification.json`에 task별 시각·집계·원본4개 DDL SHA-256·보존 파일 비교를 기록하고 `final-evidence/`에 XML/manifest/OpenAPI 결과를 복사했다. 원본000→010→020→030/V1~V4는 불변이며 신규 migration은 없다.

문서 인계 후 기존 `validate_traceability.py`를 실행하여 소스 해시·요구/API/테이블 양방향 연결·원본 링크/앵커10511개를 검사했고, 변경 문서 링크/앵커1459개도 같은 검사 함수로 확인했다(종료0·오류0). 전체80개 요구의 설계를 새로 검토한 결과가 아닌 정적 연결 검사다. 원본 결과 JSON은 덮지 않고 write 목적지만 이번 build 경로로 제한했다. 실제 시각/명령·대상은 `documentation-verification.json`에 남겼으며 검사기 내부의 고정 과거 날짜를 이번 실행 날짜로 사용하지 않는다. `git diff --check`도 성공했다. 이 문서 갱신은 제품/시험 입력168개를 바꾸지 않아 변경 없는 전체 gate를 다시 실행하지 않았다.

최종 목록 시험의 실제 DB는 `127.0.0.1:55017/kostolany_integration_stage7`, Spring은 `127.0.0.1:64030`, Auth/JWKS 대역은 `127.0.0.1:64022`였다. 다른 suite는 별도 임시 포트를 사용하며 각 XML에 실제 전용 DB/바인딩 근거가 있다. DB는 PostgreSQL17.12/UTF8·synthetic auth.users이며 실제 Supabase Auth/Storage 객체가 아니다. HTTP 원문 token/비밀번호는 결과에 남기지 않았다.

제품 변경은 `collections/api/{ListCommandController,ItemController}.kt`, `collections/application/ListCommands.kt`, `library/application/ListMutations.kt`, `library/infrastructure/ListMutationRepository.kt`의5개다. `LibraryApiIntegrationTest`에22개를 추가하고 `ReadingApiIntegrationTest`의 실제 mapping 수를34개로 검증한다. `validation/library-contract.cjs`는 기존11개 목록 API의 실제 HTTP630표본·작은 위반35개를 확인했다. nullable·Mutation current union·입력 거절은 형식 검증이고 의미·권한·저장 상태는 HTTP/DB assertion으로 따로 확인했다. 기존31개 제품 API를 빈 성공으로 교체하지 않았다.

별도 최종 코드/계약 재검토에서 다음을 대조했다: PATCH 생략/명시 null·정규 지문·metadata CAS → visibility same-state/epoch·saved 현재 효력 → DELETE 전체 CAS·tombstone/항목/active payload·terminal 결과 보존 → 과거 add/remove/restore/관리 명령 current → scope 종료·기존 명령의 잠금 순서와 결과 조회 실패 rollback. 실제 Lock 대기로 삭제/종료 선행 뒤 늦은 명령 거절을 검증했다. 메타 변경은 add/remove/restore·scope 종료와 각 버전 단위를 보존하며 함께 확정될 수 있고, 전체 CAS 삭제는 선행 변경 뒤 충돌한다. S7-L04 restore-incarnation과 기존 본문 표현/카드·개인 필터 회귀도 통과했다. 확인 범위에서 발견한 미해결 제품 오류는 없으며 실제 공급자/기기/운영 전체 무결함을 보증하지 않는다.

FE/Web/medium/통합 DB_API_INTEGRATION의 추적 파일1194개는 착수 SHA와 모두 같다. 사용자 데이터·운영/공유 DB에 접속하지 않았다. 시험 컨테이너는 모두 종료/제거돼 `docker ps -a`는0개다. 기존 `supabase_db_kostolany-stage7`/`supabase_storage_kostolany-stage7` 볼륨2개와 `BE/build/supabase-stage7`는 보존했고 Docker Desktop은 종료하지 않았다. 볼륨은 Docker VM의 `/var/lib/docker/volumes/<볼륨명>/_data`이며 Mac의 build 폴더에 DB 원문을 옮기지 않았다. 보존 볼륨 삭제·신규 설치 시험은 별도 승인 없이는 수행하지 않는다. 이번 검증 산출물은 ignored build에 남기며 Git에 포함하지 않는다.

승인된 여덟 번째 묶음 A~E·3개 제품 API·일반PG/Spring 검증은 완료다. 제품 HTTP는34개이며 서비스7 전체 완료가 아니다. 실제 Supabase 프로젝트·Auth/Storage·FE/기기·실제 자료·방치 scope worker·목록 나머지 API는 후속이고 조건부9행/6사안을 유지한다. 최종 보고 후 정지하며 다음 묶음·커밋·push·배포는 하지 않는다.

### 후속 적용 조건

다음 후보는 LIB-011 메모 편집 → LIB-012 전체 순서 저장이다. 현재 항목의 incarnation/itemVersion과 목록 compositionVersion/전체 version을 구분하고, 메모 NFC·UTF-8 한도·null 의미와 전체 ID 순열/중복/누락 검사를 기존 상세·FE에 대조해야 한다. 이번 삭제·private epoch·Remove/Restore·scope 종료와의 경합, terminal payload 정리, 과거 receipt/current 및 조회 페이지를 회귀한다. 기존 목록 원본·공개 query를 재사용하며 이번에는 이 두 API를 시작하지 않았다. LIB-013/015 타인 목록 저장은 그다음 별도 승인 묶음이다.

로컬 다음 묶음에는 추가 실계정 자료가 필요하지 않다. 실제 FE 연결 전에는 UUID 매핑·metadata/전체/구성/항목 버전 adapter·고정 operation과 DELETE 헤더 전달·현재 권한 철회 시 캐시 제거·A→B→A 응답 수명 검증이 필요하다. 실제 프로젝트 연결 단계에는 승인된 개발 환경의 Supabase issuer/JWKS·publishable 설정, runtime/migration/TLS 접속 방식·연결 예산, 재현용 카탈로그와 시험 계정을 비밀 관리 경로로 준비한다. 채팅/문서에 토큰·비밀번호를 붙이지 않는다. Storage·기기·실제 Auth 세션 폐기 확인/방치 scope worker는 해당 후속 범위에서 검증한다.

조건부9행·6사안(CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03)은 불변이며 CA-F17/MM-F15는 같은 CA-P03이다. 이번 payload 정리는 NS-U03 전체 보존·폐기·복구 완료가 아니다. service7 전체·목록 전체 API·실제 프로젝트/FE/기기 연결의 완료도 아니다.

<a id="library-management-rereview-20261209"></a>

## S7-L06 추가 재검토 — 2026-12-09

사용자의 추가 검토 요청으로 LIB-005/007/006과 생성/항목/scope/조회 소비를 다시 대조했다. 시작은08:19:10 UTC, HEAD `7d50b539475bfc959cdf89c55cc8a433ebbd9259`·기존 미커밋15개다. 직전 `final-state.json`의15개 변경 파일 SHA가 모두 현재와 일치했고 이번 편집 직전에도 대상 해시를 확인했다. 기존 구현·다른 터미널 변경을 되돌리지 않았다. 기준은 `BE/build/reports/library-management-rereview-20261209/baseline.json`이다.

### 판정과 보강한 검증

제품 코드의 계약 위반은 발견하지 않았다. 기존 시험의 독립 사례를 연결했을 때 직접 증거가 부족했던3개 흐름을 `LibraryApiIntegrationTest`에 보강했다. 이번 변경은 제품 동작을 바꾸기 위한 수정이 아니라 QLT-LOOP-001/QLT-TEST-001/002·BE-TX-003/004의 기능 간 회귀 보완이다.

| 시험 | 연결한 계약·검증 |
| --- | --- |
| managementCreateAndRenameShareNormalizedNameLock | LIB-004↔005. NFC·ECMAScript 공백·대소문자가 다른 같은 name_key를 생성/수정이 경쟁한다. 양방향 선행을 trigger와 실제 runtime Lock 대기로 고정해 먼저 확정한1개만 성공, 뒤 명령은 LIST_NAME_CONFLICT·receipt 없음, 기존 다른 원본 보존을 확인한다. 단순 동시 시작/응답 순서로 판정하지 않는다. |
| managementReusedNameNeverRetargetsOldReceipts | LIB-004/005/007/008/006. 삭제한 이름으로 새 목록을 생성한 뒤 옛 생성/수정/공개/추가/삭제 operation을 재전송한다. 모두 원래 tombstone의 deleted ID를 반환하고 새 목록/항목/메모/receipt 수를 바꾸지 않는다. 같은 삭제 operation을 새 listId로 돌리면 OPERATION_CONFLICT다. 이름은 식별자나 receipt 대상이 아니다. |
| managementFailedRevocationPreservesSavedAndCursor | LIB-007↔002/003. epoch 변경 뒤 receipt 실패를 주입하면 metadata/전체/epoch·saved 효력과 이전 cursor snapshot이 모두 유지된다. 같은 operation의 정상 재시도에서만 접근이 철회되고 옛 cursor도404가 된다. 합성 saved 행은 전체 값이 보존되며 LIB-015를 구현한 것은 아니다. |

API-WRITE-001/API-LIST-001의 지문·버전·현재 결과·페이지, BE-ARCH-001/002의 collections 조율/공개 library 계약, BE-DOC-001의 함수형 변수까지 포함한 KDoc을 다시 적용했다. ListCommands/ItemCommands→ListMutations→ListMutationRepository와 ScopeCommands/ScopeRepository의 actor→scope→list→removal/receipt 잠금, saved epoch 투영·현재 권한, S7-L04 restore-incarnation을 코드/상세/DDL과 대조했다. `createUserListStore.renameList/deleteList`·`validateListName`도 읽어 기존 FE 정규화·삭제 수명과 서버 대상별 명령을 구분했다. FE 실행·새 화면 전수 검토로 기록하지 않는다. 나머지 규칙 적용과 범위 밖 후속은 S7-L05의 규칙 표를 유지한다.

### 실제 실행과 실패 보존

작업 위치/환경은 위 S7-L05와 같으며 Docker28.5.1·Corretto21.0.5·Wrapper8.14.3·Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`를 다시 확인했다. 축약 이미지명 inspect는 이름을 찾지 못했지만 `docker.io/library/postgres:17.12-bookworm`에서 기존 arm64 digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`를 확인했다. 다른 이미지/도구 설치·환경 변경 없이 기존 Testcontainers guard로 실행했다. DB·Spring·Auth/JWKS는 실제 loopback 임시 포트, 신규 전용 DB·분리 역할·UTF8 검사와 합성 Auth를 사용했다.

집중 명령은 같은 승인 환경에서 `BE/gradlew -p BE formatCheck koreanDocCheck architectureTest integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest --console=plain`이다. 첫 명령만 formatCheck 대신 formatApply였다. 최종 명령은 위 전체 gate와 동일하며 정확한 명령/UTC/종료 코드는 각 `*-command.json`, 출력은 같은 이름의 log에 기록했다.

| 실행 | UTC 시작~종료 | 종료·결과 |
| --- | --- | --- |
| focused | 08:21:35~08:21:46 | 1. 새 시험의 이름 있는 람다 create/rename2곳 KDoc 누락. 주석 검사2개 중1개 실패, 아키텍처/DB 본문 미실행. 실패 XML을 focused-failure에 보존. |
| focused-fixed | 08:22:21~08:22:27 | 1. 추가 KDoc 앞 빈 줄2곳의 포맷 위반. formatCheck에서 중단, DB 미실행. 위반 위치 확인 후 공백만 수정. |
| focused-documented | 08:22:59~08:23:40 | 0. format·KDoc2·아키텍처3·목록 HTTP/PG62개 성공. 실패를 skip/통과로 합치지 않음. |
| full-check | 08:24:04~08:25:50 | 0. 최종 필수 전체check276개 통과·실패/오류/JUnit skip0. |

최종 JUnit은 test67·integration199(목록62 포함)·migration4·schemaComment1·KDoc2·아키텍처3이다. 최종 명령에서 formatCheck/test/integration/migration/schemaComment/check를 실행했고 KDoc/아키텍처는08:23:06Z/08:23:10Z 실행본의 UP-TO-DATE다. 환경 guard 양성3/음성12도 통과했다. Kotlin plugin 조건부 SKIPPED·Java NO-SOURCE를 필수 DB 검사 skip으로 집계하지 않는다. supabaseTest는 이번 실행하지 않으며 과거 결과를276개에 포함하지 않았다.

실제 목록 HTTP662표본과 OpenAPI 위반 반례35개가 통과했다. 검사기 소스는 불변이다. 최종6개 task의 입력168개 SHA가 모두 현재와 일치하며 manifest SHA-256은 `c7dbb8e3edda35eef3d11f2df8ed00abbd59ef5cdbb42d647899314a8040a7e6`이다. bootJar는 UP-TO-DATE, SHA-256 `0446cff309525a6b92c225bff53677a55d99328d0e51d04d7619a2a606834565`로 직전과 같으며 현재 main class264개 전체 byte 일치를 확인했다. 재생성했다고 기록하지 않는다. 원본4개 DDL SHA도 이전과 같다. `final-verification.json`과 `final-evidence/`에 XML·manifest·현재 소스 대조·OpenAPI 결과를 보관했다.

최종 목록 suite의 실제 주소는 DB `127.0.0.1:55002/kostolany_integration_stage7`, Spring `127.0.0.1:52459`, Auth/JWKS `127.0.0.1:52451`이었다. fixture_admin/foundation_migration/foundation_runtime과 app_migrations history 분리는 기존 guard로 재확인했다. 각 포트는 시험 종료로 해제됐다. 문서 인계 뒤 원본 추적표 검사(링크/앵커10511개)와 이번 변경 문서 링크/앵커1068개, `git diff --check`가 통과했다. 구조 검증이며 전체80개 요구의 재설계 검토가 아니다. 기존 validation 결과를 덮지 않고 이번 build 경로에만 결과/시각/종료0을 기록했다. 문서만 갱신한 뒤6개 task의 현재 입력 일치를 다시 확인하고 전체 시험을 불필요하게 반복하지 않았다.

### 종료와 남는 범위

추가 시험 통과 뒤 정규화 이름의 unique/actor 잠금, 대상 ID에 결속한 receipt, 공개 철회의 transaction rollback/epoch/cursor를 다시 대조했다. 이번 확인 범위에서 발견된 미해결 제품 오류는 없다. 제품 main112개와 FE/Web/medium/통합 DDL·OpenAPI·기존 근거1194개, 합계1306개 추적 파일은 재검토 착수본과 같다. 새 migration·제품 endpoint 추가·설정 변경은 없다. 시험 컨테이너는 모두 종료/제거하고 기존 Supabase DB/Storage 볼륨2개·작업 폴더는 보존했다.

제품 HTTP34개·조건부9행/6사안은 유지한다. 일반PG/Spring·통제Auth/JWKS·합성 저장 자료의 검증이며 실제 Supabase 프로젝트·Storage·FE/기기·운영 성능까지 무결함을 보증하지 않는다. NS-U03 전체 정책·방치 scope worker·메모/재정렬·타인 목록 저장과 실제 연결의 후속 조건은 위 인계를 유지한다. 커밋/push/배포·다음 묶음은 수행하지 않고 최종 보고 후 정지한다.
