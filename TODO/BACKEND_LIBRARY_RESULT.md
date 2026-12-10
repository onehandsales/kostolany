# 서비스7 목록·저장·Remove/Restore·개인 강조·읽기 이력 구현 기록

**후속 박수 구현 — 2026-12-10:** [S7-R02 COM008/009 추가 재검토](BACKEND_REACTION_RESULT.md#reactions-rereview-20261210)에서 현재 목록 접근·공개 철회/삭제·Reading 보호와 실제 박수 기여의 연결을 재확인했다. S7-L04~14의 원본/receipt·페이지·실패 복구 회귀를 유지하며 이 문서의 아래 수치는 각 실행 당시 이력이다.

**열두 번째 묶음 커밋 인계 — 2026-12-10:** 사용자 요청으로 LIB019~022 구현과 S7-L14 추가 검토를 로컬 커밋에 포함한다. 대상19파일은 마지막 `final-preservation.json`과 모두 일치했으며 제품/시험 변경 없이 이 승인 기록과 실행 계획 인계만 추가했다. 전체check408개 통과·실패/오류/JUnit skip0, bootJar UP-TO-DATE·기존 해시/main305개 byte 일치는 직전 실행 근거이며 이번에 검사를 재실행한 것은 아니다. 아래 구현/검토 당시의 커밋 제외 조건은 당시 이력이다. push·배포·다음 박수 묶음은 수행하지 않는다.

**최신 — S7-L14 추가 재검토(2026-12-10):** [읽기 이력 문맥 페이지·명령 종류·독립 집합 상한 검증](#history-rereview-20261210)을 보강했다. 실제 HTTP/PG 시험3개 추가·전체check408개 성공·실패/오류/JUnit skip0이다. 제품/DDL 불변·bootJar UP-TO-DATE·기존 해시/main305개 byte 일치, 제품45개와 실제 프로젝트/FE/기기·조건부9행/6사안 잔여를 유지한다. 아래405개는 최초 구현 실행이며 이번에 커밋/push하지 않는다.

**최신 — S7-L13 열두 번째 묶음(2026-12-10):** [읽기 이력·서명 방문·개별/전체 삭제](#history-20261210)의 네 제품 API와 승인된 격리 검증을 완료했다. 제품45개·이번 전체check405개 성공(실패/오류/JUnit skip0), bootJar는 이번 작업에서 재생성했고 최종 실행은 UP-TO-DATE·현재 main305개 byte 일치다. 방문/Viewed와 실제 View/Read 측정을 구분하며 실제 프로젝트/FE/기기·조건부9행/6사안은 남는다. 착수/종료 HEAD는 `4bd62d37f8e9eb413b266cf0a439483953251bcf`이며 이번에는 커밋/push하지 않는다. 아래369개 등은 과거 실행 기록이다.

**최신 — S7-L12 추가 재검토(2026-12-10):** [개인 강조 실패 복구·페이지 경계 재검증](#highlights-rereview-20261210)을 완료했다. 실제 HTTP/PG 시험3개 보강·전체check369개 성공·실패/오류/JUnit skip0. 제품/DDL은 직전 S7-L11과 같고 bootJar는 UP-TO-DATE·기존 해시/main287개 byte 일치다. 제품41개·실제 FE/프로젝트/기기 및 조건부9행/6사안 잔여를 유지한다. 검증 종료 HEAD는 `bc21ff8c1e17b24fdda172dacc1df10b0c2287db`이며 아래 사용자 승인으로 하이라이트 구현·재검토를 로컬 커밋에 인계한다. 아래366개/332개는 과거 실행 근거다.

**열한 번째 묶음 커밋 인계 — 2026-12-10:** 사용자 요청으로 LIB-016/017/018 구현과 S7-L12 추가 재검토를 로컬 커밋에 포함한다. 대상17파일은 마지막 검증본과 SHA-256이 모두 같았으며, 제품/시험 변경 없이 이 승인 기록과 최신 상태 문구만 갱신했다. 전체check369개 통과·실패/오류/JUnit skip0과 bootJar 기존 해시/main287개 일치는 직전 실행 근거이며 이번에 시험을 새로 실행한 것은 아니다. 이전 구현/검토 당시의 커밋 제외 조건은 당시 기록으로 보존한다. push·배포·다음 읽기 이력 묶음은 수행하지 않는다.

**열 번째 묶음 커밋 인계 — 2026-12-10:** 사용자 요청으로 LIB-013/015 구현과 S7-L10 추가 검토를 로컬 커밋에 포함한다. 현재19개 변경 파일은 마지막332개 통과 검증본과 해시가 모두 같고 HEAD도 일치한다. 제품/시험 변경 없이 이 인계 기록과 실행 계획의 승인 이력만 추가했다. 아래 각 구현 당시의 커밋 제외 조건과 이번 기존 작업 커밋 승인을 구분한다. push/배포는 하지 않으며 이후 하이라이트 묶음은 별도의 미커밋 작업으로 진행한다.

**최신 — S7-L10 추가 재검토(2026-12-10):** [타인 저장 집계·과거 해제 replay·commit 실패·실제 숨김 연결](#library-saved-rereview-20261210)에 HTTP/PG 시험4개를 보강했다. 제품 코드/DDL 불변·전체check332개 성공·실패/오류/JUnit skip0. bootJar UP-TO-DATE·기존 해시/main272개 byte 일치. 제품38개와 실제 프로젝트/FE/기기·조건부 잔여는 유지하며 아래328개는 최초 구현 실행 근거다.

**열 번째 묶음 완료 — 2026-12-10:** [S7-L09 타인 공개 목록 저장](#library-saved-20261210)의 두 제품 API와 승인된 격리 검증을 마쳤다. 누적38개·전체check328개 성공, 실제 프로젝트/FE/기기·조건부9행/6사안은 후속이다. 아래36개/304개 등은 직전 실행 근거다.

**아홉 번째 묶음 커밋 인계 — 2026-12-10:** 사용자 요청으로 메모·전체 순서 제품 구현과 S7-L08 추가 검토를 로컬 커밋에 포함한다. 마지막 검증본의 변경21파일·필수6개 시험 입력168개·bootJar 해시/main267개 byte 일치를 재확인했다. 제품/시험은 전체check304개 통과본 그대로이며 변경 없는 전체 검사는 반복하지 않았다. 이 인계 문구와 EXECUTION_PLAN의 승인 이력만 추가했다. 아래 커밋 제외 문장은 각 구현/검토 당시의 범위이며 이번 요청은 로컬 커밋을 승인한다. push·배포·다음 LIB-013/015 묶음은 수행하지 않는다.

**최신 — S7-L08 추가 재검토(2026-12-10):** [메모/순서 replay·정규 지문·결과 조회 실패 경계](#library-editing-rereview-20261210)를 시험3개로 보강했다. 제품 코드·DDL 불변, 전체check304개 성공·실패/오류/JUnit skip0. bootJar UP-TO-DATE·기존 해시/main267개 byte 일치. 아래301개는 최초 구현 실행 근거이며 실제 환경/FE/기기 잔여는 유지한다.

**최신 — 아홉 번째 묶음 S7-L07(2026-12-10):** [항목 메모·전체 순서 저장 구현·검증](#library-editing-20261210)을 완료했다. LIB-011/012 제품 API 추가·누적36개, 실제 Spring HTTP↔일반PG를 포함한 전체check301개 성공·실패/오류/JUnit skip0. NFC 길이 계약 불일치와 공통 보존 시험 누락을 수정했다. 최종 bootJar는 UP-TO-DATE이며 이번 작업 중 생성본/main267개 byte 일치다. 실제 FE/프로젝트/기기·조건부9행/6사안은 남는다. 아래276개·기존 Supabase 보존 설명은 과거 실행 근거다. 현재 엔진에는 기존 Supabase 볼륨이 조회되지 않고 디렉터리는 남아 있다. 커밋/push·다음 묶음은 수행하지 않는다.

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


<a id="library-editing-20261210"></a>

## 아홉 번째 묶음 — 항목 메모·전체 순서 저장 (2026-12-10)

### A 착수·수용 기준·원본 대조

재개 착수 HEAD는 `000849ed411cd452d4710599127ee6978dfb9391`이며 직전 제품 커밋은 `2c8f3f48dc4a99d85b40376932a21eed09917eb7`이다. 재개 직전 tracked/untracked 변경은 없었다. `BE/build/reports/library-editing-20261210/resume-baseline.json`에 원본 해시와 상태를 보관한다. 앞선 Docker 시작 조사와 문서 대조는 제품 구현 완료로 집계하지 않는다. 적용 AGENTS.md는 저장소/상위 경로에 없었다. 이번에도 파일 편집 직전 status/diff를 확인한다.

프로젝트 목적은 금융권·은행권·핀테크 백엔드 이직을 위한 구현·검증 경험이다. 현재 FE와 보관 Medium 재현 → BE 기능별 검증 → 별도 승인된 실제 FE/Auth/Storage 연결 → 기능 간/기기 검증 → 재현 완료·잔여 판정 → 별도 UX/UI/기능 변경 순서를 유지한다. 운영 금융 업무·성능·배포 경험을 이번 로컬 시험으로 주장하지 않는다.

| 요구 | 직접 행동 근거 | API·DTO | 원본·구현 | 수용 시험 |
| --- | --- | --- | --- | --- |
| REQ-LIST-003 | `ListNoteSheet` 임시 편집/Cancel/Done, `createUserListStore.setNote` NFC·공백 판정, `listContent` 내용 동일성, `listEditing.test` 공개 메모/Undo/응답 유실 | LIB-011, NoteItemRequest → Mutation<ItemChange> | DB-LIB-01/02·SYS-01 → app.story_list/list_item/command_receipt; ItemController/ItemCommands → ListMutations/ListMutationRepository | noteNormalizationSameStateAndReplay, noteByteLimitsWhitespaceAndInvalidUnicode, noteNfcByteBoundary, noteRemoveRestoreAndOldReplayPreserveNewIncarnation |
| REQ-LIST-003 | `ReorderListEditor` 전체 임시 배열/취소, `createUserListStore.reorderList`, 공개 목록의 동일 항목 메모 표시 | LIB-012, OrderItemsRequest → Mutation<OrderChange> | 동일 원본, position deferred unique·composition CAS; 기존 LIB-003 ids와 Lists 공개 query | 아래 C/D 실제 HTTP/경합 실행에서 확정 |
| REQ-LIST-001/004/005/006 직접 영향 | Reading list, 공개 방문자·현재 접근, Remove/Undo의 note/이웃·scope 수명 | 기존 LIB-001~010/014/023, COM-007, 읽기 카드 | list_item_removal/library_undo_scope 및 기존 공개 모듈 계약 | 기존 목록/읽기/숨김 회귀와 D 연결 시험 |

현재 FE는 이미 메모/재정렬 UI를 구현했다. FE 문자열 ID·집합 version/commandId와 서버 UUID·itemVersion/incarnation/compositionVersion/operationId는 같은 값이 아니다. 실제 adapter는 메모 대상 수명과 버전을 함께 보관하고, 순서는 동일 compositionVersion의 LIB-003 ids 모든 페이지를 확보해야 한다. cards 필터 결과나 부분 page로 순열을 만들지 않는다. 실패 초안/결과 불명 같은 operation 재전송/닫기 뒤 늦은 응답 폐기는 후속 FE 연결 수용 조건이다.

Medium은 Library/List detail와 Adding a note, Reordering items, Removing a story ANALYSIS의 관찰/미수록을 구분했다. 직접 원본 확인은 Adding a note 03(빈 폼)·05(해당 카드 위 메모), Reordering items 04(순서 핸들)·05(변경 순서의 일반 카드), Removing a story 02(제거 안내/Undo 링크)의 필요한 표본으로 제한하며 전체 화면 전수 재확인을 주장하지 않는다. 원본 Undo 실행 결과·TTL·저장 실패·동시 편집은 미수록이고 현재 FE/승인된 상세 계약으로 구현한다.

### 환경과 과거 근거 구분

Docker Desktop 4.49.0, client/engine 28.5.1, `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`를 재확인했다. 시작 시 컨테이너와 kostolany-stage7 볼륨은 현재 엔진에서 조회되지 않았고 `BE/build/supabase-stage7`은 존재한다. 과거 보존 기록과 현재 부재를 구분하며 보존 성공·삭제 원인을 단정하지 않는다. 다른 context 탐색/복원/초기화/Supabase 실행은 하지 않는다. 이전 vmnetd privileged port AppleScript 오류는 조사 이력이며 엔진 정상 이후 helper/설정 수리를 하지 않았다.

사용자가 명시 승인한 `docker.io/library/postgres:17.12-bookworm`을 내려받았다. digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`, 종료0, 기록 `image-pull.log`. 기존 Corretto 21.0.5/Wrapper 8.14.3을 사용한다. 격리 DB의 데이터는 자기 컨테이너의 PostgreSQL volume에 있고 IsolatedDatabase.close에서 자기 컨테이너/volume을 정리한다. PostgreSQL·Spring·Auth/JWKS는 127.0.0.1 임시 포트다. 일반PG의 합성 auth.users와 실제 Supabase 관리 객체는 다르다. 실제 bind·DB/UTF8/역할은 각 실행 manifest와 XML stdout으로 확인한다.

### B 메모 구현·별도 검토

ItemCommands가 actor→list 잠금, receipt 전/후 확인, incarnation+itemVersion CAS, 항목/목록 승인 version과 receipt를 한 transaction으로 소유한다. Reading 항목도 허용하며 현재 Story 차단/미가용은 자기 메모 관리의 금지 사유로 추가하지 않았다. current 카드만 현재 권한으로 투영한다. library는 정규화와 SQL 원본을 소유한다. 다른 모듈 repository 직접 접근/순환/새 scope 입력은 없다.

NFC 뒤 UTF-8 32768bytes를 검사하고 ECMAScript 공백뿐인 값만 null로 저장한다. 공백/CRLF를 일반 메모에서 보존하며 NUL/고립 surrogate는400이다. 같은 내용의 새 승인도 item/list version을 증가시키지만 composition/metadata/epoch/incarnation/position과 표시 시각은 보존한다. 실제 내용 변경만 item/list 시각을 같은 잠금 후 DB 밀리초 값으로 갱신한다. receipt는 메모 원문 대신 정규 지문·결과 참조만 가진다.

첫 `b-note-01` 실행은 실제 목록 HTTP/PG 70개를 통과했다. 별도 계약 검토에서 OpenAPI의 원문 UTF-8 한도가 NFC 이후 한도와 충돌함을 발견했다. `nfc-counterexample-before.json`: 조합형 원문65534bytes→NFC32768bytes는 기존 검사기가 잘못 거절했다. LIB011Request의 길이를 기존 정규화 keyword로 명시하고 프로필 규칙과 분리된 note-utf8 분기를 추가했다. 정규화/한도 확장 반례를 검사하며 DDL·wire 필드·저장 정책은 바꾸지 않는다. 실제 HTTP 경계 시험을 추가하여 영향 재검증한다.


### C 전체 순서 구현·별도 검토

B 보완 `b-note-02`는 목록 HTTP/PG 71개·실패/오류/skip0이다. 그 뒤 C를 구현했다. `OrderItemsRequest`는 중복 UUID를400으로, 같은 구성 버전에서 빠진/외부/부분 배열은409 COMPOSITION_CHANGED로 구분한다. ItemCommands.order는 actor→list 직렬화와 잠금 전/후 receipt 확인을 재사용한다. Lists.items의 전체 원본 ID와 정확한 순열을 비교하고 지연 position unique 안에서 교환한다. 본문 미가용 필터는 순열에서 제외하지 않는다.

현재 79개 목록 HTTP/PG 시험을 `c-order-01`에서 통과했다. 별도 검토는 배열 순서를 유지하는 지문, 전체 항목 ID 정렬, 같은 순열의 승인 version만 증가/구성·표시 시각 불변, itemVersion/note/incarnation 불변, 상한과 과거 replay의 순서를 대조했다. 기존 positions/advance를 재사용해 새 엔진·테이블·migration을 만들지 않는다. currentOrder는 현재 자기 목록의 전체 ID 또는 deleted/unavailable만 반환하고 과거 순열은 재적용하지 않는다.

새 입력·응답은 기존 OpenAPI Mutation<ItemChange>/Mutation<OrderChange>와 실제 HTTP 표본으로 대조한다. 전체 등록 경로 검사도 36개 제품 경로로 갱신하되 API 개수를 성과 목표로 쓰지 않는다. D에서는 실제 명령끼리의 경합·페이지·Remove/Restore 연결을 추가 검증한다.


### D 연결·E 최종 코드 검토

`d-connected-01`은 실제 HTTP/PG 87개를 통과했다. 독립 요청은 actor 잠금 대기를 실제 확인하고, 핵심 선행 순서는 첫 거래의 시험 전용 trigger/advisory lock과 뒤 거래의 `pg_stat_activity.wait_event_type=Lock`으로 확정했다. 메모↔메모, 메모↔Remove/재추가/Restore, 순서↔순서/add/remove/restore, 메모↔순서, 각각↔삭제/공개 범위 변경, 변경↔조회/후속 cursor를 검증했다. 모든 장치·worker는 finally에서 정리하고 최종 저장은 별도 연결에서 확인한다. 동일 operation 동일/다른 입력과 계정/대상/명령 종류도 분리했다.

성공 본문을 `BodyHandlers.discarding()`으로 버린 뒤 같은 operation과 현재 조회로 복구한다. HTTP 상태는 수신했으며 실제 socket 단절 시험은 아니다. FE Cancel/제출 후 닫기/늦은 응답 적용은 이번 시험 범위가 아니다.

E 별도 코드 검토에서 전체 순열 확인이 메모 전문까지 읽을 필요가 없음을 확인했다. 기존 Lists 공개 계약에 단건 item과 식별자 itemIds query를 추가해 순서 명령은 ID만, 메모/항목 current는 대상 한 행만 읽는다. 기존 positions/정렬/권한/결과형은 유지하고 전체 후보 ID 비용은 항목 수에 비례한다. 새로운 범용 query 계층이나 인덱스는 만들지 않았다. 영향은 기존 add/remove/restore current까지 전체 회귀로 확인한다. 작은 합성 자료로 운영 성능을 보장하지 않는다.

보조 검사는 과거 JSON 결과를 덮지 않도록 BE/build의 shadow 복사본에서 실행했다. `static-01` 실패는 shadow에 Web 참조 경로를 빠뜨린 실행 준비 오류이며 제품/계약 오류가 아니다. 필요한 읽기 참조를 보완한 `static-02`에서 stage6·OpenAPI·양방향 추적·DDL·조건부·stage5 반례 검사가 성공했다. NFC 길이32769로 확장하는 반례도 실패함을 확인했다. 원래 검토 산출물은 보존했다.


`e-full-01`은 일반 test67개 중 공통 OpenAPI 보존 비교1개가 실패하여 종료1이다. 제품 메모 계약과 stage6 검사에는 정규화 길이 변경을 연결했지만 FoundationContractTest의 허용 변경 목록에서 LIB011Request 한 필드를 빠뜨렸다. 전체 비교를 제거하지 않고 그 필드의 정확한 NFC/32768bytes 계약만 예상값에 추가했다. OpenAPI 검사기에 조합형/이모지 경계 양성2·초과/명시 null 음성3도 추가했다. 이 실행에서 뒤의 필수 DB tasks는 미실행이며 과거 XML을 이번 성공으로 집계하지 않는다. 다음 전체 실행에서 변경 영향을 확인한다.


### 적용 규칙과 이번 검증 연결

| 규칙 ID | 이번 구현 위치·판단 | 실제 근거·한계 |
| --- | --- | --- |
| BE-ARCH-001/002, BE-KT-001~003 | collections ItemController/ItemCommands → library Lists/ListMutations → 자기 Repository, domain ListNames 순수 정규화 | architectureTest의 bytecode/순환 반례, 기존 account→library·reading→library 보존 |
| BE-SEC-001, API-SEC-001 | 서버 VerifiedIdentity→AccountAccess actor, 활성 본인 목록/항목만 관리, Reading 항목 허용/Publication 거절 | noteStrictInputAuthenticationAndOwnership, orderStrictInputsAndAuthentication, orderEmptyReadingAndPublicationOwnership |
| BASE-03/05/07, API-WRITE-001, BE-TX-001/003/004 | actor→list 잠금·receipt 전/후 재확인·대상별 CAS·정규 지문·한도·DB시각·원자 transaction | note/orderConcurrentReplayConflictAndCompareAndSet, editingReceiptActorTargetAndKindIsolation, rollback/ceilings 및 ordered 실제 Lock 대기 |
| BE-TX-002 | 메모·순서 DB transaction 안에 Auth/Storage HTTP 없음 | 기존 AppUser 매핑 재사용. 외부 효과·분산 transaction은 이번 범위가 아님 |
| API-SPEC-001/API-COMPAT-001, BASE-02/04 | NoteItemRequest/OrderItemsRequest, Mutation/current union, 안전정수·UUID·null·2MiB, NFC후 bytes | 실제 HTTP 표본 library-contract.cjs, FoundationContractTest, 정규화/한도/nullable 작은 반례. 스키마만으로 업무 검증을 대신하지 않음 |
| API-LIST-001, BE-QUERY-001 | LIB-003 전체 ids/composition, itemIds는 메모 없이 읽고 item은 한 행, 기존 SnapshotPages 무효화 | orderRequiresAllIdPagesAndKeepsUnavailableItems, editingCommitBoundaryAndCursorInvalidation; 전체 ID/후보 digest 비용은 O(N), 운영 부하 미검증 |
| DB-MODEL-001/DB-SCHEMA-001/DB-INDEX-001 | story_list/list_item PK·deferred unique·note byte CHECK·command_receipt 재사용 | 실제 PG 자리 교환·경합·rollback, 새 index/entity/migration 없음 |
| DB-MIG-001/DB-DOC-001, SB-DB-001/DB-AUTH-001 | 기존000→010→020→030/V1~V4, 일반PG 분리 역할·합성 Auth | migrationTest/schemaCommentTest/runtime 권한 회귀. 실제 프로젝트 TLS/pooler/RLS/Data API 상태는 미확인 |
| BE-DOC-001, QLT-GATE-001/QLT-LOOP-001/QLT-TEST-001 | 선언 바로 위 한글 KDoc·단계별 실행/별도 검토·실패 원인 수정 | koreanDocCheck와 helper 자체 반례, 아래 명령별 이력·최종 입력 manifest |
| FRONT STATE_AND_DATA 수명·초안 규칙 | FE 읽기만 수행, 서버 대상 CAS와 FE 집합 version/임시 편집을 구분 | ListNoteSheet/ReorderListEditor/createUserListStore/listEditing/public-lists 직접 대조. 실제 UI 취소·드래그·늦은 응답·기기 검증은 후속 |

BE-PIPE-001~004(수집/생성/발행), SB-FILE 실제 Storage, 실제 Auth 세션 폐기·방치 scope worker, 결제/발송/측정은 이번 두 API에 외부 효과가 없으므로 비대상이다. 해당 업무 구현·실제 환경 연결 단계에서 적용한다. LIB-013/015는 다음 별도 묶음이다. 조건부9행·6사안(CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03)을 유지하고 CA-F17/MM-F15는 같은 CA-P03이다. 메모/removal 정리로 NS-U03 전체 보존 정책을 완료하지 않는다.

### 실제 연결 전 준비와 다음 묶음

지금은 사용자에게 새 제품 결정을 요구할 차단 사안이 없다. 실제 자료 반영 단계에서 안정적인 Story/AppUser/Publication UUID 매핑·보관 원본/미수록·사진 bundle와 권리 근거를 확보한다. 실제 FE 연결 전에 개발용 Supabase 프로젝트의 Auth issuer/JWKS·로그인 공급자/redirect·업무 DB 최소권한/TLS·Storage 정책과 테스트 계정을 별도 승인 범위로 준비한다. 비밀값은 저장소/채팅/로그에 넣지 않고 환경 비밀 관리 경로로 주입한다. Data API 미사용 설계와 실제 콘솔 설정 확인은 별도다.

FE adapter는 메모 NFC/UTF-8 32768bytes·항목 incarnation/itemVersion, 전체 ids/compositionVersion·배열 순서, operation 고정/현재 결과·충돌 재조회, 공개 철회·삭제 뒤 페이지 폐기를 연결해야 한다. 현재 FE 입력에 이 바이트 한도가 이미 구현됐다고 주장하지 않는다. 실제 scope 종료·Auth 세션 폐기·앱 종료 후 방치 정리는 별도이며 임의 TTL을 추가하지 않는다.

다음 후보는 **LIB-013 GET /v1/me/saved-lists → LIB-015 PUT /v1/me/saved-lists/{listId}**다. 기존 SavedList 원본/버전·publicEpoch·현재 공개/삭제/owner Block 판정·자기 목록 저장 금지·해제 가능 경계와 receipt를 대조해야 한다. 기존 목록 카드/개인 저장 수 읽기를 재사용하고 private→public이 옛 저장을 부활시키지 않는 경합을 검증한다. 이번에는 착수하지 않는다.

직접 설명할 기술 사례는 ① incarnation+itemVersion으로 제거/재추가의 늦은 메모 방지, ② 구성 버전과 항목 버전을 분리해 메모/순서 동시 성공, ③ NFC 이전/이후 길이의 계약 불일치 재현·수정, ④ deferred 위치 unique와 전체 순열의 원자 교환, ⑤ 원본/receipt rollback 및 과거 appliedVersion/현재 결과 분리, ⑥ 실제 PostgreSQL Lock 대기로 확정 순서를 증명한 경합 시험이다. 이 근거는 로컬 격리 환경이며 실제 금융 운영·대규모 성능 경험은 아니다.


### E 실제 최종 검사·파일·원본 일치

명령 cwd는 `/Users/jaegeunsong/Desktop/workplace/kostolany/BE`다. 실행 환경은 위 고정 JAVA_HOME/DOCKER_HOST와 `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`다. 각 실행의 정확한 인자·UTC 시작/종료·exit·소스 해시는 `BE/build/reports/library-editing-20261210/<실행>/execution.json`, 로그/XML/입력 manifest는 같은 실행 디렉터리에 있다.

| 실행 | UTC 시작 → 종료 (2026-12-10) | 실제 명령·결과 |
| --- | --- | --- |
| b-note-01 | 01:45:03 → 01:46:09 | `./gradlew --no-daemon formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`; 목록70개, exit0 |
| b-note-02 | 01:50:05 → 01:51:06 | 같은 단계 명령; NFC 경계 보완 후71개, exit0 |
| c-order-01 | 01:53:46 → 01:55:10 | 같은 단계 명령; 순서 구현 후79개, exit0 |
| d-connected-01 | 01:57:16 → 01:58:18 | 같은 단계 명령; 연결 경합 보강 후87개, exit0 |
| e-full-01 | 01:59:01 → 01:59:40 | 아래 전체 명령; test67 중 공통 계약 보존 비교1실패, exit1. 뒤 필수 DB task 미실행 |
| e-full-02 | 02:00:12 → 02:02:24 | `./gradlew --no-daemon formatApply formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`; 전체 성공, exit0 |

최종 JUnit은 **test67 + koreanDocCheck2 + architectureTest3 + integrationTest224 + migrationTest4 + schemaCommentTest1 = 301**, 실패/오류/skip0이다. 통합224개에는 목록87개와 기존 계정26·DB4·숨김25·온보딩22·읽기33·관계27개가 포함된다. 마지막 실행에서 필수6개 시험 task는 실제 실행했다. formatCheck·check 성공이며 `checkKotlinGradlePluginConfigurationErrors SKIPPED`는 Gradle의 오류 없음 조건 task이고 DB/JUnit skip이 아니다. compileKotlin/resources/bootJar 등 UP-TO-DATE와 실제 시험 실행을 구분한다.

bootJar는 e-full-01에서 현재 제품 소스로 생성됐고 e-full-02에서는 제품 불변으로 UP-TO-DATE다. 현재 main class267개와 JAR의 BOOT-INF/classes267개가 모두 byte 일치한다. SHA-256은 `6e5a8bee9eabc4d175168ecf5395804ca97337b61df6256caa9eeebd054fff3e`다. 각 시험 입력168개가 현재 소스와 차이0이며 동일 manifest SHA-256 `b27dab3a515d649233491806c566925310489b579f6d51891b88012467936811`이다. 최종 확인은 `final-audit.json`에 기록했다. 이 이후 결과/진행 문서만 갱신하고 제품/시험/검사 입력 변경 없이 전체 검사를 반복하지 않는다.

실제 HTTP OpenAPI 검사 결과는 `e-full-02/library-contract-result.txt`와 합성 요청/응답 표본에 보관한다. 정적 OpenAPI는115연산·256schema·279예시·259음성·64review·12268assertions 통과이며, 고정 sourceValidatorDate와 이번 실행 UTC를 분리했다. schema 검사는 권한/업무/경합 시험을 대체하지 않는다. 역사적 전체276개와 이번301개, 과거 Supabase1개는 서로 다른 실행 근거다. `supabaseTest`는 이번에 실행하지 않았다.

| 단위 | 변경 파일·책임 |
| --- | --- |
| A/B/C 제품 | `collections/api/ItemController.kt` DTO·전송 정책, `collections/application/ItemCommands.kt` note/order와 현재 결과; `library/application/ListMutations.kt` 정규화·원자 저장 계약, `Lists.kt` 최소 공개 조회; `library/domain/ListNames.kt` ECMAScript 공백; `library/infrastructure/ListMutationRepository.kt` note CAS/승인 시각, `ListRepository.kt` 단건/ID 조회 |
| B/C 계약 보완 | 통합 `openapi/openapi.json` LIB011Request 한 필드의 정규화 후 길이, `account-profile-keyword.cjs`, `validate_openapi.cjs`, `validate_stage6_review.py`, `BE/validation/library-contract.cjs` 실제 입력/응답/반례 |
| D/E 시험 | `LibraryApiIntegrationTest.kt` 신규25개 및 기존62개 회귀, `FoundationContractTest.kt` 허용 변경의 정확한 전체 비교, `ReadingApiIntegrationTest.kt` 실제 등록 endpoint36개 검사 |
| 인계 | 이 문서와 EXECUTION_PLAN·BE/README·IMPLEMENTATION_STATUS·service-followups·DB_API_STAGE6_REVIEW, EXECUTION_PLAN의 최신 목적/재현 순서 |

기존 000/010/020/030은 HEAD와 byte 일치하며 새 migration과 V1~V4 checksum 변경이 없다. 원본/생성 SQL 동등성과 runtime 권한·마이그레이션 실패 경로도 이번 필수 시험으로 확인했다. DDL SHA는 다음과 같다.

- `000_prerequisites.sql`: `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246`
- `010_confirmed_structure.sql`: `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1`
- `020_conditional_measurement.sql`: `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0`
- `030_internal_support.sql`: `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda`

최종 목록 시험의 DB는 `127.0.0.1:55005/kostolany_integration_stage7`, PostgreSQL17.12/UTF8, fixture_admin bootstrap·foundation_migration DDL·foundation_runtime 업무 역할이다. Spring은127.0.0.1:56457, Auth/JWKS는127.0.0.1:56450으로 실제 bind를 확인했다. 전체 실행에서 관측한 DB/HTTP/JWKS 포트와 생성/종료 container ID는 final-audit에 있다. 최종 컨테이너0·volume0·관측한 시험 포트 LISTEN0이다. Docker Desktop과 승인하여 받은 이미지 캐시는 유지했다. 다른 서비스 종료·prune·홈 설정·helper·시스템 수리·새 도구 설치는 하지 않았다.

보존된 Supabase의 과거 DB/Storage 볼륨2개 기록은 첫 묶음 당시 근거다. 현재 엔진에서 해당 볼륨은 조회되지 않는다. `BE/build/supabase-stage7` 디렉터리는 유지했고 추가 삭제/복원/초기화·다른 context/원격 엔진 접근을 하지 않았다. FE/Web/medium·DDL의 Git diff는0이고 기존 사용자 자료를 변경하지 않았다.

A~E 승인 범위와 이번 두 제품 API/격리 검증은 완료했다. 최종 계약·코드 대조에서 발견한 미해결 오류는 없다. 이는 실제 공급자·기기·운영 전체의 무결함 보장이 아니다. 실제 카탈로그/프로젝트·Auth/Storage·FE·OS·기기, 방치 scope 정리, LIB-013/015 및 다른 제외 API는 미완료다. 목록 영역 전체나 Medium 전체 재현 완료로 표시하지 않는다. 최종 보고 후 정지하며 다음 묶음·Git 커밋/push·배포는 하지 않는다.


최종 문서 검사 `static-final`은 PROJECT_SCOPE의 기존 고정 source hash 보호에서 종료1이었다. 사용자 목적 설명은 재현 범위를 바꾸지 않는 진행 방향이므로 EXECUTION_PLAN의 별도 앵커로 옮겼다. PROJECT_SCOPE는 착수 원문 byte/해시 그대로 복원하고 추적 해시 검사를 느슨하게 하거나 역사적 JSON을 재작성하지 않았다. 이후 문서/추적 검사만 재확인하며 제품/시험/DDL 입력168개는 그대로다.


최종 문서/보조 검사 `static-final-02`는 종료0이다. 고정 source63개·80요구/73테이블/115API 양방향 추적과 로컬 링크 오류0, stage6 assertion5065·음성 반례18개를 확인했다. 이번 목록 HTTP934표본과 반례48개도 통과했다. 착수 tracked1551개 대조에서 변경21파일은 위 승인된 제품/시험/계약/진행 문서뿐이며 FE/Web/medium·DDL·역사적 JSON 산출물 변경0, 신규 untracked0이다. 최종 검증 입력168개는 여전히 해시 차이0이다. 전체 검사 후 문서 보완만 했으므로 DB/전체check를 반복하지 않는다.

<a id="library-editing-rereview-20261210"></a>

## S7-L08 — 메모·전체 순서 추가 재검토 (2026-12-10)

사용자의 추가 검토 요청으로 기존 S7-L07의 제품·시험·실행 근거를 별도로 대조했다. HEAD는 `000849ed411cd452d4710599127ee6978dfb9391`이며 기존 미커밋21파일은 직전 최종 해시와 모두 일치했다. 착수1551 tracked 파일 해시는 `BE/build/reports/library-editing-rereview-20261210/baseline.json`에 보관했다. 제품 기능·공개 계약·DDL을 바꾸는 오류는 발견하지 않았으며, 기존 성공/경합 시험에서 독립적으로 고정하지 않았던 아래 실패·replay 경계를 실제 제품 HTTP 회귀 시험3개로 보강했다.

| 재검토 경계·규칙/요구 | 구현 위치·판단 | 추가 실제 시험 |
| --- | --- | --- |
| REQ-LIST-003, LIB-011/012, BE-TX-003: 항목 집합 변경 뒤 옛 명령 | `ItemCommands.note/order/current/currentOrder`: receipt 재확인이 CAS/현재 순열 검사보다 먼저이며, 당시 appliedVersion과 현재 null 항목/새 ID집합을 분리 | `editingReplayAfterMembershipChangeKeepsCurrentAbsenceAndOrder`: Remove와 다른 글 add 후 메모/순서 replay, 원본·시각·receipt 수 불변 |
| REQ-LIST-003, 공통 canonical fingerprint | `ListMutations.normalizeNote`, `ListNames.blank`, `listFingerprint`: 공백뿐인 메모는 null로 정규화하되 내용 있는 메모의 공백/CRLF는 그대로 지문에 포함 | `noteFingerprintUsesBlankNormalizationWithoutTrimmingContent`: NBSP/FEFF/CRLF와 빈 문자열의 정상 replay, NEL 및 내용 앞뒤 공백 차이의 OPERATION_CONFLICT |
| BE-TX-001/003, QLT-DONE-001: 쓰기 후 현재 결과 조회 실패 | `ItemCommands.note`가 원본·receipt 저장과 `ListQueries.currentItem`을 같은 transaction에 포함하고 DB 장애를 성공 기본값으로 바꾸지 않음 | `noteResultQueryFailureRollsBackAndPreservesSuccessfulReplay`: 전용 DB에서 Story SELECT 권한을 일시 회수해 결과 조회503, 원본/receipt rollback, 같은 operation 재확정, 성공 replay 조회 장애 후 기존 성공 보존 |

권한 오류 주입은 전용 Testcontainers DB의 `foundation_runtime`에만 적용하고 `finally`에서 복구한다. 제품 SQL/migration이나 실제 Supabase 권한은 수정하지 않는다. 기존 독립 연결·실제 Lock 대기·worker 종료·receipt 실패 시험도 함께 회귀한다. 원본 불변·조건부9행/6사안과 실제 FE/공급자/기기 잔여는 S7-L07 그대로다. FE/medium은 기존 직접 열람 근거와 현재 메모 trim/NFC·전체 순열/Remove 보존 소비를 재대조했으며 이번 추가 검토에서 원본 화면을 전수 재열람했다고 주장하지 않는다.

실행 환경은 동일 Corretto21.0.5·Gradle8.14.3·Docker client/engine28.5.1이다. 실제 Unix socket `/Users/jaegeunsong/.docker/run/docker.sock` 및 기존 고정 PostgreSQL17.12-bookworm digest를 다시 확인했다. 시작 전 컨테이너0·volume0, Supabase 디렉터리 존재를 확인했다. 명령 cwd는 `BE`, 승인 플래그/DOCKER_HOST는 S7-L07과 동일하며 loopback 임시 포트의 자기 전용 DB/HTTP/JWKS만 사용한다. 과거 Supabase 보존 기록과 현재 볼륨 미조회는 구분하며 복원·초기화·다른 context 접근은 하지 않는다.

### 이번 실행·별도 재검토 결과

검증 산출물은 `BE/build/reports/library-editing-rereview-20261210/` 아래에만 남긴다. 기존 S7-L07 산출물과 실제 실행 결과를 섞지 않는다.

| 실행 | UTC 시작 → 종료 (2026-12-10) | 명령·판정 |
| --- | --- | --- |
| focused-01 | 02:19:31 → 02:20:55 | `./gradlew --no-daemon formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`; 목록90개·KDoc2개 실제 통과, 종료0 |
| full-01 | 02:21:12 → 02:23:14 | `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`; 전체check 성공, 종료0 |

최신 JUnit 결과는 **test67 + KDoc2 + architecture3 + integration227 + migration4 + schemaComment1 = 304**, 실패·오류·skip0이다. 통합227개는 목록90·기존 계정26·DB4·숨김25·온보딩22·읽기33·관계27개다. full-01에서 KDoc은 focused-01의 동일 입력 통과본 UP-TO-DATE이고 나머지 필수 시험5개는 실제 실행했다. 환경 guard 양성3/음성12도 통과했다. Gradle plugin의 조건부 SKIPPED/Java NO-SOURCE는 DB/JUnit skip이 아니다. 이번 실행 실패·재시작은0이며, 시험 안에서 의도한 503/409 및 rollback은 통과한 수용 사례다. `supabaseTest`는 실행하지 않았고 과거 Supabase 결과를 이 수치에 포함하지 않는다.

제품 코드가 불변이므로 bootJar는 UP-TO-DATE다. SHA-256 `6e5a8bee9eabc4d175168ecf5395804ca97337b61df6256caa9eeebd054fff3e`가 직전 결과와 일치하며 현재 main267개/패키지267개가 모두 byte 일치한다. 필수6개 시험 입력168개 manifest는 동일 SHA-256 `6327598bba846c11fcc3a2b3fb40f999d83e5a7b4d772a70790bb030138ddcd9`이며 현재 입력과 불일치0이다. 실제 HTTP952표본과 OpenAPI 반례48개도 통과했다. 코드·시험·해시·DDL·환경·역할/주소·종료 확인은 각 `execution.json`, XML stdout, `final-audit.json`에 보관한다.

추가 검토는 제품 변경 없이 시험과 인계 문서만 보완했다. 기존 원본000→010→020→030은 HEAD와 byte 일치하고 V1~V4 생성/적용 계약과 이전 S7-L04~07 보완을 유지했다. FE/Web/medium·기존 사용자 자료·실제 프로젝트는 변경하지 않았다. 최종 확인에서 컨테이너0·volume0·관측 시험 포트 LISTEN0이며 Supabase 디렉터리는 존재한다. Docker Desktop과 고정 이미지 캐시는 유지했다. scope/목록 운영 worker·실제 공급자·FE·기기와 LIB-013/015는 이번에 착수하지 않는다.

확인한 계약·제품 코드·보강 시험 범위에서 미해결 오류나 누락된 수용 항목은 발견하지 못했다. 실제 공급자·기기·운영 전체의 무결함 보장은 아니며 S7-L07의 실제 연결/조건부 잔여와 다음 묶음 선행 조건은 그대로다. 추가 소스 변경·실패·미해결 우려가 없으므로 동일 전체 검사를 반복하지 않고 문서 연결 검사를 마친 뒤 보고한다. Git 커밋/push·배포는 하지 않는다.


마지막 문서/추적 검사 `static-01`은 02:24:32~02:24:54 UTC, 종료0이다. 역사적 검증 JSON을 덮어쓰지 않도록 `BE/build` 아래 문서 사본에서 실행했고 assertion5065·음성 반례18개 및 원본/링크/양방향 추적을 통과했다. 이 정적 검사 자체의 DB/Supabase/provider 미실행 표기와 위 실제 `full-01` Spring/PG 실행 근거는 별개다. 최종 `git diff --check` 성공·untracked0이며 추가 검토에서 바뀐 것은 시험1파일과 진행/인계6문서뿐이다. 제품·DDL·OpenAPI·보조 검사기는 S7-L07 최종본과 일치한다.

<a id="library-saved-20261210"></a>

## S7-L09 — 타인 공개 목록 저장 조회·저장/해제 (2026-12-10)

### A 착수·수용 기준·직접 근거

착수 HEAD는 `9acfe1b87057d94888ab21648d553389c3a972b1`, 작업 트리는 clean이었다. 적용 AGENTS.md는 저장소/상위 경로에서 발견되지 않았다. tracked1551개 기준 해시와 시작 상태는 `BE/build/reports/library-saved-20261210/baseline.json`에 보관한다. 편집 전 대상 diff를 재확인한다. 사용자 승인 범위는 LIB-013/015 제품·시험·필요 문서·전용 일반PG 검증이며 커밋/push·FE 연결·다음 묶음은 제외다.

현재 FE와 보관 medium을 우선하고 이직 목적 때문에 재현 범위를 바꾸지 않는다. 규칙의 과거 RSS/AI 예시는 이번 기능의 선행 요구가 아니다. 상세 LIB013 제목의 ‘조회·설정’은 GET의 쓰기 권한이 아니며 변경은 LIB015만 담당한다.

| 요구 → 실제 소비/원본 | API·DTO | 논리/물리 원본 → 구현 → 검증 기준 |
| --- | --- | --- |
| REQ-LIST-005/006 → SavedLists·LibraryScreen Saved lists 탭, createPublicListStore의 실패/재시도·공급부 수명 | LIB013 Page<List> | DB-LIB-03 saved_list + DB-LIB-01 story_list; ListController/ListQueries.saved→Lists/ListRepository.savedCandidates; 유효 epoch·Block·저장 순서·현재 프로필·집계·페이지·GET 무변경 |
| REQ-LIST-005 → SavePublicListControl의 목표 상태, PublicListScreen의 별도 목록 저장 버튼 | LIB015 Mutation<SavedState> | saved_list + DB-SYS-01 command_receipt; 기존 collections 조율/library 원본 경계를 사용; 관계 CAS·epoch CAS·same-state·replay·rollback |
| REQ-LIST-005/006 → ownedPublicList·mock source의 공개 철회, provider A→B→A/늦은 응답 시험 | LIB002/007/006·COM006와 직접 연결 | 공개 epoch 무효화와 개인 Block 표시 제한을 구분; 다른 saver·목록 구성·메모·Story·bookmarked 보존 |

직접 읽은 FE는 `public-lists/createPublicListStore.ts`와 시험, SavePublicListControl/SavedLists/PublicListScreen/PublicListProvider와 시험, types/data/createMockPublicListSource/ownedPublicList, bookmarks/LibraryScreen의 연결이다. FE의 문자열 별칭·집합 version·commandId·baselineSaves+본인 선택은 서버 UUID·SavedList 대상 version·operationId·실제 전체 saveCount가 아니다. 실제 adapter는 아래 후속으로 남긴다.

보관 분석은 `Explore/Topic detail/Browse curated list`, `Library`, `Library/List detail/Making a list private`, `Deleting a list`의 관련 관찰·미수록 분기를 대조했다. 이번 직접 시각 열람은 curated list 화면04(`sc_15a122b14ac84b3d80c37fb84dfae4c7`: 목록108 saves와 개별 글 저장 분리), Library 화면03(`sc_57450c38bf994be18d95fcaf712c56ba`: Saved lists 탭), Making a list private 화면03(`sc_95e504331794455fb4776bd322254c76`: 타인 Library 제거 안내)이다. 목록 저장 버튼과 탭의 존재를 실제 저장/해제 실행·실패·재공개 결과가 모두 수록됐다는 뜻으로 확대하지 않는다. 최신 외부 동작으로 로컬 원본을 덮어쓰지 않았다.

기술 선택: 기존 collections→library/account/community/content 공개 계약을 재사용한다. library에서 타 모듈 repository를 참조하지 않는다. 읽기는 짧은 REPEATABLE READ로 savedAt ASC→listId ASC 후보·현재 접근·표시/집계를 결합하고 기존 HMAC SnapshotPages에 결속한다. 새 offset/캐시 엔진 대신 기존 후보 전체 digest를 사용하며 비용은 후보/소속 수에 비례한다. 새 저장 목록 집계는 최소 `(list_id,story_id)`만 읽어 메모 전문을 불러오지 않는다. 운영 규모 성능은 별도 측정 대상이다.

환경 재확인: Docker Client/Engine28.5.1, Corretto21.0.5, 고정 postgres17.12-bookworm 이미지 digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`가 존재했다. Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`을 DOCKER_HOST로 명시한다. 현재 엔진의 container/volume은0, `BE/build/supabase-stage7`은 존재한다. 과거 Supabase 볼륨 보존 기록과 현재 부재를 구분하며 원인을 추측하지 않는다. 기존 디렉터리·다른 context·홈 설정·helper를 변경하지 않는다. 시험의 DB/HTTP/JWKS는 loopback 임시 포트, 자기 컨테이너만 종료 정리한다.

### B 조회 구현·첫 검증

ListController의 정식 LIB013과 ListQueries.saved를 연결했다. 공개 epoch와 현재 유효 관계를 repository에서 먼저 선택하고 개인 Block은 community 공개 query로 필터링한다. Mute/HiddenStory를 목록 접근 금지로 사용하지 않는다. List DTO·actual saveCount·현재 소유자 정보·공개 Unlisted itemCount는 기존 투영을 재사용하며 순서/표시/관계 snapshot이 변하면 과거 cursor를 거절한다.

`b-01`은 새 목록 시험96개 중 시험 fixture2개가 실패했다. profile 이름을 app_user로 잘못 지정한 SQL과 ReferenceList 필수 필드가 빠진 합성 JSON이 원인이며 각각 실제 profile 원본과 완전한 ReferenceList로 수정했다. 제품 조회의 빈 성공 fallback이나 DB 제약 완화로 해결하지 않았다. 후속 실행/최종 판정은 아래에 기록한다.


`b-02`은 02:52:48~02:54:08 UTC 종료0, 실제 목록 HTTP/PG 시험96개·실패/오류/skip0·한글 선언 검사 성공이다. B의 별도 검토에서 전체 후보와 공개 itemCount·소유자 표시·savedVersion/saveCount를 같은 RR로 읽는 점, 명시 Block과 공개 epoch의 서로 다른 효력, GET의 무변경 및 query 장애의 fail-closed 처리를 대조했다.

### C 저장 명령·별도 검토

`ListCommandController.saved`→`SavedListCommands.set`→library의 `ListMutations.savedRelation/saveRelation`로 LIB015를 구현했다. SavedState는 관계 version이며 목록 전체/메타/구성 version은 변경하지 않는다. body expectedPublicEpoch는 true일 때 양의 안전 정수 필수, false에는 생략만 허용하며 null은 둘 다 거절한다. 현재 목록 잠금 아래 공개 epoch와 개인 관계 CAS를 검사한다. 다른 소유자의 AppUser를 배타 잠그지 않는다.

처리 순서: 검증된 신원→초기화 actor 조회→잠금 전 receipt 지문 확인→saver AppUser NO KEY UPDATE→StoryList NO KEY UPDATE→잠금 후 receipt 재확인→새 명령의 현재 접근/CAS→saved 관계→receipt. Block 명령은 같은 saver actor에서, 공개 철회/삭제는 같은 list에서 직렬화한다. 외부 HTTP를 기다리는 DB 잠금은 없다. 기존 제한된 DB 재시도·오류 변환을 재사용한다.

기술 선택과 경계:
- 저장 시각은 실제 새 유효 저장(무행/false→true 또는 옛 epoch→현재 epoch)에만 새로 취한다. 같은 유효 상태의 새 승인도 관계 version은 증가하고 savedAt/표시 updatedAt은 유지한다. 상태/epoch가 바뀌면 잠금 뒤 DB 처리 시각을 관계와 receipt에 함께 사용한다. 같은 상태를 새 저장처럼 정렬 끝으로 옮기거나 중복 receipt로 취급하는 대안을 배제했다. 이 선택은 LIBRARY_COMMUNITY/DATABASE 서두의 내용 불변 승인 시 updated_at 보존 계약을 따르며 사용자 TTL이나 보존 정책을 도입하지 않는다.
- false·무행의 공개 목록은 v1 최소 표식을 만든다. 접근 불가이고 본인 참조도 없다면 404로 숨기며, 기존 본인 참조가 있으면 private/삭제/Block에서도 해제한다. 후자는 available SavedState(false, 새 관계 version, publicEpoch=null)만 반환한다. 접근 불가 상태의 **과거 성공 replay**는 공통 LC receipt 계약에 따라 current=unavailable이고 옛 내용을 재공개하지 않는다.
- SHA-256 지문은 actor·library.saved.set·listId·saved·expectedVersion·expectedPublicEpoch의 정규 값을 묶는다. 토큰/HTTP requestId·응답 전문을 저장하지 않는다. 같은 UUID가 다른 명령 종류나 다른 actor에서 사용되는 것은 별도 키이며 같은 actor/명령에서 다른 대상·입력은 충돌한다.
- 조회/해제 성공을 글 복사·bookmarked·다운로드·읽기 인정으로 확대하지 않는다. 공개 철회는 기존 publicEpoch로 효력을 끝내며 saver 전수 UPDATE/DELETE를 추가하지 않았다.

`c-01`: 03:00:48~03:02:23 UTC, `formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`, 종료0. 목록 HTTP/PG105개·실패/오류/skip0. 실제 표본1146개를 OpenAPI LIB001~015에 대조하고 형식 반례64개를 거절했다. 같은 상태/버전 상한·NULL/조건부 필수·Publication/Reading 보호·계정/명령 격리·private/삭제/Block 뒤 해제/replay·receipt INSERT 오류의 전체 rollback을 확인했다. 첫 저장 응답을 업무 판정에 사용하지 않고 같은 operation으로 다시 확인한 시험은 응답 결과 미적용이며 **실제 socket 단절 시험이 아니다**.

C 코드 재검토에서는 공개 접근 실패를 빈 성공으로 낮추지 않는 점, 해제 후 최소 version 유지, 같은 명령 재전송이 새 접근/CAS를 재적용하지 않는 점, 생성 시각·변경 시각과 receipt의 transaction 참여, 다른 모듈 저장소 직접 접근 없음 및 정상 current/nullable을 대조했다. D에서는 독립 연결의 실제 잠금 대기와 조회 snapshot을 추가 검증한다.


### D 연결·실제 경합·조회 비용

`d-01`은 03:04:28~03:05:50 UTC 종료0, 목록 HTTP/PG114개·실패/오류/skip0·한글 선언 검사 성공이다. SQL 관측은 목록2개/100개 모두12회였고 본문/메모 전문 없이 현재 참조와 공개 투영을 batch 조회했다. `library-saved-explain.json`에 실제 작은 합성 DB의 계획을 남겼다. 후보 전체·최소 글 참조를 읽고 digest하는 비용은 O(후보+항목)이며 이 결과가 운영 대규모 처리량/지연 보장은 아니다. 새 인덱스/캐시는 추가하지 않았다.

| 수용 경계 | 실제 제품 HTTP/PG 시험 (`LibraryApiIntegrationTest`) |
| --- | --- |
| 유효 epoch·savedAt 동률·Page/List·보관 표시/실제 count·GET 무변경 | savedQueryReadsCurrentEpochAndStablePagesWithoutWrites, savedQueryPublicationAndUnlistedCounts |
| 입력/인증·초기화·unsupported identity·64KiB/Content-Type·실패 구분 | savedQueryStrictInputsAndAuthentication, savedCommandStrictInputAndAuthentication, savedReadFailureAndWriteTransportLimits, savedQueryFilterFailureIsNotEmptySuccess, savedCommandFilterFailureIsClosed |
| 최초v1·same-state·재저장·응답 결과 미적용 후 재전송·다른 목록 원본/bookmarked 보존 | savedCommandLifecycleAndReceiptRecovery, savedCommandOwnershipPublicationAndZeroMarkers |
| 공개 철회/재공개·옛 epoch 행 보존·새 승인만 활성·Block/Mute 의미 분리 | savedCommandRequiresNewEpochAfterRepublication, savedQueryBlockAndPrivateHaveDifferentLifetimes, savedCommandBlockAndMuteHaveDifferentEffects |
| private/삭제/차단 후 본인 해제·과거 성공 current 은닉 | savedCommandUnsaveAfterAccessWithdrawal |
| actor/명령/대상 지문 격리·최대 버전·원본 변경 후 receipt 오류 전체 rollback | savedCommandOperationAndAccountIsolation, savedCommandVersionCeilingAndAtomicRollback |
| 동일 관계 최초/같은 operation/다른 본문·저장↔해제 CAS | savedConcurrentFirstCommandsAndConflictingIntent |
| 여러 saver와 같은 list·집계·소유자 actor 불필요한 배타 잠금 없음 | savedConcurrentMultipleActorsAndOwnerLockIndependence |
| 저장↔공개 철회/재공개·삭제·Block의 선행 commit 순서 | savedRacesVisibilityInBothCommitOrders, savedRacesDeleteInBothCommitOrders, savedRacesBlockInBothCommitOrders |
| 계정/limit/변조·프로필·저장/해제/공개/삭제/Block/제목 변경 후 cursor | savedQueryCursorRejectsChangedContextAndSnapshot, savedPagesInvalidateAfterProductCommands |
| 조회 중 해제 commit과 snapshot/다음 페이지 구분 | savedReadOverlapsUnsaveCommit |
| query 수/EXPLAIN | savedHundredListsUseBatchedReferences |

경합은 독립 HTTP worker/DB 연결과 CountDownLatch·guard transaction·시험 전용 advisory-lock trigger를 사용했다. 실제 `pg_stat_activity.wait_event_type=Lock`을 확인한 뒤 guard를 해제하며 응답 순서/sleep으로 commit을 추측하지 않는다. 제한 시간·Future 예외 수집·worker 종료·finally trigger/guard 정리와 별도 runtime 연결의 최종 상태 검사를 포함한다. 첫 read-only 요청은 첫 DB snapshot 시점의 일관된 결과를 반환할 수 있고, commit 후 새 조회/후속 cursor는 변경된 상태를 반영하거나409로 거절한다. 이미 전송된 화면을 원격 회수하는 보장은 하지 않는다.

D 환경 표본: DB `kostolany_integration_stage7`, PostgreSQL17.12·UTF8, `127.0.0.1:55001`, Spring `127.0.0.1:55783`, Auth/JWKS `127.0.0.1:55775`. 고정8080/외부 bind가 아니라 실제 connector/컨테이너 매핑을 검사했다. fixture_admin으로 합성 Auth 원본만 준비하고 foundation_migration/Flyway와 foundation_runtime 제품 연결을 분리한다. 비밀번호는 런타임 생성·비노출이다. 이 컨테이너는 시험 종료 시 정리됐다.

### 규칙·구현·실행 근거 및 후속

| 규칙 | 구현/판단 위치 | 이번 검증 또는 제외 이유·시점 |
| --- | --- | --- |
| ENG-RULE-001/002, ENG-DESIGN-001, API-SPEC-001 | A/C의 FE·상세 대조, collections 조율 선택 | 요구 LIST005/006→두 API→LIB01/03/SYS01→위 시험 연결. 최신 재현 범위 유지 |
| API-SEC-001, BE-SEC-001, SB-AUTH-001 | 엄격한 EndpointPolicy/PageParameters·VerifiedIdentity→AccountAccess | 입력·JWT·초기화·권한·Block·오류/header·타인 원문 비노출 실제 HTTP |
| API-WRITE-001, BE-TX-001/003/004 | SavedListCommands + ListMutations/ListMutationRepository | CAS/epoch·최소 receipt·동일/다른 operation·실제 잠금 경쟁·주입 rollback |
| API-LIST-001, API-COMPAT-001 | ListQueries.saved·기존 SnapshotPages·ListView/SavedState | stable order·RR·현재 접근·cursor 변조/문맥·OpenAPI actual HTTP/반례. 기존36개 형식 유지 |
| BE-ARCH-001/002, BE-KT-001, BE-DOC-001 | api→application→library persistence; domain 의존 추가 없음 | architectureTest·formatCheck·koreanDocCheck; public query 경계와 한글 KDoc |
| BE-QUERY-001, DB-INDEX-001 | 최소 itemReferences·batch project·기존 partial indexes | 2/100 목록12 SQL·EXPLAIN. 운영 크기/지연/플랜은 실제 자료 반영 뒤 별도 |
| DB-MODEL-001, DB-SCHEMA-001, DB-AUTH-001 | saved_list FK/active-null/안전 version·epoch·명령 원자성 | 실제PG·권한 회귀. Auth 관리 객체 제품 쓰기 없음 |
| DB-MIG-001, DB-DOC-001, SB-DB-001, SB-CONFIG-001 | 기존000→010→020→030/Flyway V1~V4·역할 분리·환경 guard | 신규 migration 없음, migration/schemaComment gate. 실제 Supabase Data API 설정·TLS/pool은 미확인 |
| QLT-WORK-001/LOOP-001/TEST-001/002/GATE-001/DONE-001 | A→B→C→D→E와 실행별 로그/입력 manifest | fixture 실패 원인/수정/재실행 보존·전체 회귀·패키지 byte/원본 해시 확인 |
| BE-TX-002, SB-FILE-001, CONTENT_PIPELINE 외부 생성/발행, QLT-OPS-001 운영 항목 | 이번 두 API에 외부 부수 효과 없음 | 실제 파일/발송/결제/운영 모니터링·부하·worker는 해당 기능 및 실제 연결 단계. 가짜 성공 adapter 없음 |

### 실제 연결 전에 준비할 자료·다음 후보

- 실제 자료 반영 전: 공개 개인/Publication 목록의 안정적 UUID·소유자 매핑·공개 범위·현재 항목/순서·본문 및 사진 manifest, 보관 reference 표시의 출처/미수록 부분을 준비한다. 합성 saved 행과 보관108 saves를 운영 사용자의 저장 이력으로 수입하지 않는다. 운영 import는 별도 승인 범위다.
- FE 실제 연결 전: 현재 구현된 Saved lists/저장 UI를 재작성 대상으로 등록하지 않는다. 문자열 별칭을 UUID로 매핑하고 단건 List.savedVersion/publicEpoch를 읽어 저장 true에만 epoch를 넣는다. 새 의도에는 새 UUID operationId, 결과 불명에는 같은 입력/ID로 재확인한다. CAS/epoch 충돌은 현재 조회→입력 보존→사용자 재확정이며 자동 덮어쓰지 않는다. Page 전체/부분 수명을 구분하고 current unavailable은 캐시 원문을 철회한다. 계정·수명·요청 세대/버전으로 늦은 응답을 폐기하는 실제 FE 시험은 후속이다.
- 실제 Supabase/Auth/Storage 연결 전: 대상 비운영 프로젝트·환경 URL/권한 역할·안전한 비밀 주입 경로·로그인 테스트 신원·카탈로그/파일 준비를 확인한다. 비밀은 대화/소스/명령 인자 대신 해당 환경에 주입한다. 이번 일반PG 합성 Auth/JWKS는 실제 공급자 로그인/원격 세션 폐기를 검증하지 않았다. 이전 Supabase 자료의 복원/재준비 여부도 별도 범위에서 확인해야 한다.
- 다음 구현 후보는 **LIB-016/017/018 개인 하이라이트 조회·추가·삭제**다. 기존 SelectionDocument/contentVersion·UTF-16/Unicode 좌표·현재 Story 접근·저장 snapshot/현재 canOpen·강조 집합 버전/중복 경계가 선행 계약이다. 그 다음 LIB-019~022 읽기 이력은 방문 문맥·clear/글별 세대·실제 읽기 측정(NS-U02/03)과의 분리를 별도로 대조한다. 이번에는 시작하지 않는다.
- 설명할 수 있는 사례: 공개 epoch로 대량 saver 갱신 없이 영구 효력 종료를 표현한 이유, 개인 Block의 가역 표시와 구분한 이유, saver/list 두 잠금으로 다른 사용자 경합을 제어한 이유, 관계 CAS와 공개 epoch CAS가 각각 막는 낡은 요청, 최소 receipt로 응답 유실/역순 재전송을 복구하는 방법, RR+서명 snapshot의 일관성과 전체 digest 비용의 한계다. 운영·금융 업무 실적이나 실측 성능으로 확대하지 않는다.


### E 전체 검사·최종 재검토·종료 판정

2026-12-10 UTC03:06:21~03:08:35, BE에서 고정 JDK·명시 Unix DOCKER_HOST·전용 DB 승인 플래그로 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`를 실행했다. **종료0, 전체check328개 성공·실패/오류/JUnit skip0**이다. 단위67·KDoc2·아키텍처3·실제 통합251·migration4·schema comment1이며 목록 통합114개가 포함된다. 과거 S7-L08의304개를 이번 결과로 재사용하지 않았다.

formatCheck·architectureTest·test·integrationTest·migrationTest·schemaCommentTest·check가 이번 실행에서 수행됐고 bootJar는 재생성됐다. koreanDocCheck는 같은 소스의 D 실행(UTC03:05:02)에 성공한 뒤 full-01에서는 UP-TO-DATE다. compileKotlin/compileTestKotlin·prepareMigrations도 입력 불변으로 UP-TO-DATE였고, `checkKotlinGradlePluginConfigurationErrors SKIPPED`는 구성 오류 없음에 따른 Gradle 조건부 task다. 필수 DB 시험을 skip한 것은 아니다. supabaseTest는 이번 미실행이며 첫 묶음의 로컬 Supabase 실행은 별도 과거 근거다.

실제 HTTP 표본1277개를 LIB001~015의 기존 OpenAPI 요청/오류/nullable/Page/Mutation current union에 대조했고 위반 반례64개를 실제 거절했다. 성공 스키마만으로 권한·정합성 검증을 대신하지 않았으며 위 SQL 상태/경합/rollback 시험을 별도로 수행했다. 기존 bootstrap/프로필/설정·Follow/이메일/추천·온보딩·Mute/Block/숨김·scope/removal·본문/설명/관련 글·목록 메모/순서/삭제와 S7-L04~08 회귀를 전체check에 포함했다.

이번 최종 재검토는 계약/현재 코드/시험을 별도로 대조해 공개 철회 후 epoch, Block 후 원본 보존, 접근 불가 해제와 replay current의 차이, 같은 상태 시각, saver→list 잠금·FK KEY SHARE, RR/후속 cursor, 최소 receipt와 입력 지문, 기존 Restore incarnation 결속 및 타 모듈 소유권을 다시 확인했다. 초기 b-01의 합성 fixture2건을 수정한 뒤 승인 범위에서 발견한 미해결 제품 오류/누락은 없었다. 새 변경·실패·미해결 우려가 없어 같은 전체 검사를 반복하지 않았다. 이 판정은 실제 공급자·기기·운영 전체의 무결함 보장이 아니다.

실행 입력/산출물: `BE/build/reports/library-saved-20261210/` 아래 baseline, 각 실행의 execution.json/gradle.log/XML/verification manifest, actual HTTP/contract 결과, EXPLAIN, final-audit.json을 보관했다. 여섯 JUnit task의 입력169파일이 현재 파일과 전부 일치하고 신규 SavedListCommands 소스도 manifest에 포함된다. 입력 manifest SHA-256은 `d3899b501d4c19e35e684fbbaadc520b5da763196768988509cff762d46d5585`다. bootJar SHA-256은 `107213ecbf59e4fae7f5936e6e72266ad4657934bae787fcc05f39336fb35508`, 현재 main272개와 jar272개 클래스가 byte 단위로 일치한다.

신규 migration은 없다. 원본000/010/020/030 및 생성 V1~V4를 그대로 사용했고 기존 원본 SHA-256은 다음과 같다. 실제 migration 신규 적용/반복 검증과 runtime 최소 권한·Auth 관리 객체 보호 회귀가 성공했다.

| 원본 | SHA-256 (착수 HEAD와 동일) |
| --- | --- |
| 000_prerequisites.sql | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| 010_confirmed_structure.sql | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| 020_conditional_measurement.sql | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| 030_internal_support.sql | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |

현재 제품 HTTP는38개이며 이번2개는 LIB013/015다. 목록 LIB001~015와 기존 LIB023의 승인된 제품/격리 검증이 연결됐고 LIB016~022 하이라이트/이력 등은 아직 후속이다. BE 구현을 Medium 전체 재현·FE 실제 연결 완료로 집계하지 않는다. 조건부9행/6사안 CA-P03·MM-P01·MM-U01·NS-U01/02/03은 유지하고 CA-F17/MM-F15는 같은 CA-P03이다.

FE/Web/medium·기존 사용자 자료·DDL/OpenAPI 및 과거 실행 결과 파일은 변경하지 않았다. 제품10파일(신규 SavedListCommands 포함), 기존 시험2파일, HTTP 계약 검사기1파일 및 인계/색인 문서만 변경했다. Git HEAD는 착수와 같고 커밋/push/배포는 하지 않았다. 시험용 trigger는 finally에서 제거했고 자기 컨테이너·관측한 임시 DB/Spring/Auth 포트는 모두 종료됐다. 최종 현재 엔진의 container/volume은0이다. Docker Desktop 엔진 자체는 남겨 두었으며 다른 프로세스를 종료하지 않았다.

`BE/build/supabase-stage7` 디렉터리는 존재하고 변경/초기화/복원하지 않았다. 현재 엔진에서 과거 Supabase 볼륨을 확인할 수 없으므로 보존 또는 삭제 원인을 단정하지 않는다. 다른 context/원격 엔진에 접속하지 않았다. 실제 프로젝트/Auth/Storage/FE/OS/기기 연결·방치 scope worker·운영 자료 반영은 미완료이며 위 준비 시점과 후속 범위를 따른다. 최종 보고 후 다음 요청까지 멈춘다.

최종 문서/추적 검사 `static-01`은 03:10:13~03:10:35 UTC 종료0, assertion5065·음성 반례18개를 통과했다. 역사적 JSON을 덮어쓰지 않도록 BE/build의 문서 사본에서 실행했다. 변경한6문서의 추가 링크/앵커1,443개도 오류0이다. 정적 검사 결과의 DB/provider 미실행 표기는 해당 정적 실행의 범위이며 위 full-01의 실제 HTTP/PG 실행과 구분한다. 최종 diff 공백 검사와 보호 파일 해시 대조를 확인하고 종료했다.

<a id="library-saved-rereview-20261210"></a>

## S7-L10 — 타인 공개 목록 저장 추가 재검토 (2026-12-10)

사용자의 추가 검토 요청으로 S7-L09의 두 제품 API와 기존 목록·공개 철회·삭제·Block·숨김 연결을 재대조했다. 착수 UTC03:13:09, HEAD `9acfe1b87057d94888ab21648d553389c3a972b1`이며 기존 미커밋18파일과 신규 SavedListCommands를 보존했다. 착수 manifest와 편집 직전 파일 해시를 확인했다. 이번 추가 변경은 아래 시험1파일과 결과/후속 색인6문서이며 제품 코드·빌드 설정·계약 검사기·DDL/OpenAPI는 S7-L09 검증본 그대로다.

### 검토에서 보강한 근거

추가 제품 결함은 발견하지 못했지만, 기존 검증만으로 직접 입증하지 못했던 다음 네 경계를 [LibraryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)에 추가했다. 기존 FE/medium의 재현 기준과 실제 열람 범위는 S7-L09를 재사용하며 이번에 새 원본 화면을 열람했다고 집계하지 않는다.

| 추적·경계 | 실제 보강 시험 | 확인한 결과 |
| --- | --- | --- |
| REQ-LIST-005/006 → LIB013/015·LIB002 → Page&lt;List&gt; → DB-LIB-01/03 → ListQueries.saved/project·ListRepository.saved | `rSavedOtherSaverChangesCountAndSnapshot` | 다른 saver의 실제 저장/해제가 집계와 기존 cursor를 변경한다. 본인 관계 version/원본은 불변이며 다른 saver의 owner Block은 전체 saveCount 삭제가 아니다. |
| REQ-LIST-006 → LIB015·LIB007 → Mutation&lt;SavedState&gt; → DB-LIB-03/SYS-01 → SavedListCommands | `rSavedOldUnsaveReplayAfterNewEpochSave` | 저장→해제→공개 철회/재공개→새 저장 뒤 옛 저장/해제 replay는 appliedVersion1/2와 current version3/epoch2를 구분한다. 옛 operation의 epoch 변경은 OPERATION_CONFLICT이고 현재 관계/receipt는 불변이다. |
| REQ-LIST-006 → LIB015 → SavedState·오류 → DB-LIB-03/SYS-01 → SavedListCommands·ListMutationRepository | `rSavedDeferredCommitFailureRollsBackAndRetries` | 전용 DB의 INITIALLY DEFERRED constraint trigger로 commit 시점에 실패시켰다. 최초 저장과 기존 해제 모두 관계/receipt가 함께 rollback되고 같은 operation 재시도가 새 승인으로 성공한다. 관계 시각과 receipt 시각도 일치한다. |
| REQ-LIST-005/006 → LIB013/015·LIB003·COM007/004·LIB023 → Page/ModerationEntry → DB-LIB-02/03·COM-04 → 기존 공개 application 연결 | `rSavedListAndHiddenStoryRemainIndependent` | 실제 scope/Show less 명령 뒤에도 저장 목록 snapshot·공개 카드·메모가 유지된다. 목록 해제/재저장이 HiddenStory를 지우지 않고 내 글 bookmarked를 만들지 않는다. |

규칙 API-WRITE-001·BE-TX-001/003/004는 SavedListCommands의 actor→list→SavedList/receipt 잠금, 관계 CAS/epoch CAS와 원자 commit에 연결했다. API-LIST-001·API-SEC-001은 현재 접근·집계·snapshot 및 정상 replay의 current 공개 경계에 연결했다. BE-ARCH-001/002·BE-DOC-001·QLT-LOOP-001/TEST-001/GATE-001은 기존 공개 application 의존, 선언 위 한글 KDoc, 보강 후 전체 회귀와 입력 manifest로 확인했다. 나머지 적용/제외 규칙과 실제 연결 선행 조건은 S7-L09의 표를 유지한다.

기존 receipt 삽입 직전 실패만으로 commit 실패까지 확인했다고 하지 않도록 지연 제약 반례를 선택했다. trigger는 시험용 DB에만 설치하고 finally에서 제거하며 제품 migration에는 넣지 않았다. 제품 실패 처리를 바꾸거나 새 엔진을 만들지 않고 실제 transaction 종료 경계를 검증했다. 기존 독립 worker·실제 잠금 대기·제한 시간·별도 연결 최종 상태 검사도 전체 회귀에서 재실행했다. 응답 미소비와 실제 socket 단절, FE 늦은 응답 폐기의 구분은 그대로 유지한다.

### 이번 실행과 산출물

위치 `/Users/jaegeunsong/Desktop/workplace/kostolany/BE`. Corretto21.0.5·Wrapper8.14.3·Docker Client/Engine28.5.1과 기존 `postgres:17.12-bookworm` 이미지를 재확인했다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, 기존 DB 승인 플래그와 전용 Testcontainers만 사용했다. DB는 loopback 임시 포트·`kostolany_integration_stage7`·17.12·UTF8이며 fixture_admin/migration/runtime 역할 분리를 재검증했다. 실제 Spring/Auth/JWKS connector의 loopback 임시 bind도 각 XML 실행 출력에 남았다. 새 설치·이미지 교체·환경 수리는 하지 않았다.

| 실행 | 명령 (`./gradlew --no-daemon` 뒤) | UTC 시각 | 종료·결과 |
| --- | --- | --- | --- |
| focused-01 | `formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest` | 03:14:32~03:15:46 | 0, 목록 실제 HTTP/PG118개 통과 |
| full-01 | `formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar` | 03:17:53~03:20:46 | 0, 전체check332개 통과 |

전체 합계는 test67·KDoc2·architecture3·integration255(목록118)·migration4·schemaComment1이며 실패/오류/JUnit skip은 모두0이다. formatCheck·architectureTest·test·integrationTest·migrationTest·schemaCommentTest·check는 full-01에서 실행했다. koreanDocCheck는 동일 입력의 focused-01 성공 후 full-01에서 UP-TO-DATE다. bootJar·compileKotlin·compileTestKotlin·prepareMigrations도 UP-TO-DATE였다. 구성 오류가 없어 생략된 Gradle `checkKotlinGradlePluginConfigurationErrors`와 필수 DB 시험을 혼동하지 않는다. 이번 focused/full 실행의 실패·수정 후 재실행은 없고, S7-L09의 fixture 실패 이력은 별도 과거 기록이다.

실제 HTTP1329표본을 기존 OpenAPI 요청·오류·nullable·Page/Mutation current union에 대조했고 기존 위반 반례64개도 거절했다. 소유권·상태 의미·원자성은 별도 HTTP/SQL 시험으로 확인했다. supabaseTest는 미실행이다. 복사된 이전 XML이 있어도 이번 합계/환경 근거에는 명시한6개 JUnit task만 포함하며 과거 Supabase 결과는 재사용하지 않는다.

정상 산출물은 `BE/build/reports/library-saved-rereview-20261210/`의 baseline·focused-01/full-01 execution/log/XML·HTTP 표본·검사 결과·final-audit에 있다. 여섯 task 입력169파일과 현재 소스가 전부 일치하고 manifest SHA-256은 `1c7f91dc258feb2767d9a5f9a0112fff385c1cefd2beadb9d91260965e52d645`다. bootJar SHA-256은 S7-L09와 같은 `107213ecbf59e4fae7f5936e6e72266ad4657934bae787fcc05f39336fb35508`이며 현재 main272개와 패키지272개가 byte 단위로 일치한다. 새 jar 생성으로 기록하지 않는다. 원본000/010/020/030 해시는 위 표 및 착수 HEAD와 동일하고 신규 migration·V1~V4 checksum 변경은 없다.

### 최종 판정과 잔여

보강한 시험과 최종 코드/계약을 다시 대조한 범위에서 미해결 오류나 확인된 누락은 없다. 이 판정은 실제 공급자·기기·운영 전체의 무결함 보장이 아니다. 제품38개·Medium 전체 재현/실제 FE 연결 미완료·조건부9행/6사안은 유지한다. 다음 개인 하이라이트 후보와 실제 자료/FE adapter/Auth·Storage 준비 시점은 S7-L09 인계를 따르며 이번에 시작하지 않았다.

자기 시험 컨테이너·관측한 DB/Spring/HTTP 대역 임시 포트는 종료됐고 현재 엔진의 컨테이너/볼륨은0이다. Docker Desktop 엔진은 유지했다. `BE/build/supabase-stage7` 디렉터리는 남아 있고 변경하지 않았다. 과거 Supabase 볼륨의 현재 부재에 대해 보존 여부나 삭제 원인을 추정하지 않으며 복원/초기화·다른 context 접속도 하지 않았다. FE/Web/medium·기존 사용자 자료·과거 검증 원본을 보존했다. HEAD는 착수와 같고 커밋/push/배포는 하지 않았다. 최종 보고 후 다음 요청까지 멈춘다.

문서/추적 회귀는 `static-01` 사본에서 UTC03:23:13~03:23:37에 실행해 종료0·assertion5065·음성 반례18개를 통과했다. 변경6문서의 추가 링크/앵커1450개도 오류0이다. 과거 검사 JSON을 덮어쓰지 않았으며 정적 실행의 DB/provider 미실행 표기는 full-01의 실제 HTTP/PG 결과와 구분한다. 이후 추가한 이 실행 기록은 링크·계약·코드를 바꾸지 않는다. 최종 소스/문서 diff·공백·보존 해시를 재확인했고 새 변경이나 미해결 우려 없이 같은 전체 검사를 반복하지 않았다.


<a id="highlights-20261210"></a>

## S7-L11 — 개인 하이라이트 조회·저장·삭제 (2026-12-10)

요청 최초 확인 HEAD는 `9acfe1b87057d94888ab21648d553389c3a972b1`이며 이전 열 번째 묶음/S7-L10의 변경19개가 미커밋이었다. 마지막 검증본과 대조한 뒤 사용자 요청으로 `bc21ff8c1e17b24fdda172dacc1df10b0c2287db`에 커밋했다. 하이라이트 구현 착수 HEAD는 이 값이며 그 시점 작업 트리는 깨끗했다. 이번 묶음은 커밋하지 않는다. 이전332개 결과와 이번 실행은 구분한다. 착수 해시는 `BE/build/reports/highlights-20261210/baseline.json`에 보존했다.

### A — 직접 계약과 선택

REQ-READ-003/004·NFR-005 → FE highlights의 store/provider·PassageMenu/PassageReader/HighlightList·selectionDocument → LIB-016/017/018 → Passage/Highlight/Page+version/Mutation<CollectionChange<Highlight>> → DB-LIB-05 `app.highlight`, DB-LIB-07 `app.library_user_state`, DB-SYS-01 `app.command_receipt`로 연결한다. collections가 현재 신원·읽기 표현과 library 저장을 조율하고 reading/content 공개 query를 사용하여 library→reading/account 순환을 피한다. 기존 snapshot pagination과 제한된 DB 재시도를 재사용한다.

저장 당시 quote/title/authorName은 개인 원본이며 현재 Block 후에도 조회·삭제한다. `canOpen`은 현재 글 접근 판정이고 옛 선택 좌표의 복원 성공이 아니다. 새 저장은 현재 revision/표현/UTF-16 substring·선택 가능한 블록을 재검증한다. 집합 승인 version과 개별 Highlight version, 과거 appliedVersion과 현재 item을 구분한다. GET은 집합 무행을 가상0으로 읽고 생성하지 않는다. 개인 자료를 현재 추천 필터로 제거하거나 Mute/Hidden을 직접 읽기 금지로 확대하지 않는다.

FE는 문자열 article/version·범위 기반 ID·집합 상태 및 선택/해제 명령을 사용한다. 실제 서버의 UUID/contentVersion·생성 Highlight ID·collectionVersion·DELETE 헤더와 별도 adapter가 필요하다. 기존 취소·재시도·readScope/계정 세대·늦은 응답 폐기는 유지하며 이번에 FE를 수정하지 않는다.

실제로 본 보관 원본은 `Home/Story detail/Highlighting a phrase` 분석과 screens02/03(선택 메뉴·초록 강조), `Library` 분석 및 screens05(Highlighted 개인 구절·글 제목·작가 표시)다. 해당 흐름의 전체 화면이나 제거 실행 결과를 확인했다고 하지 않는다. 제거·실패·재시도는 현재 FE와 API 계약으로 대조한다. 실제 native 선택·공급자 저장 성공은 미검증이다.

Docker Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`, Client/Engine28.5.1, Corretto21.0.5, 기존 고정 postgres17.12-bookworm 이미지를 재확인했다. 컨테이너/볼륨0, Supabase 디렉터리 존재를 확인했으며 과거 볼륨 보존 여부·부재 원인은 추정하지 않는다. 시험은 기존 loopback 임시 bind·전용 역할·자기 컨테이너 정리 경로만 사용한다. 조회용 image inspect의 출력 템플릿 오류를 json 형식으로 바로잡았으며 Docker 설정 변경은 없었다.


### B — 조회 단위 검증

`HighlightController/Queries → Highlights/HighlightRepository`와 content `StoryReferences.read`를 연결했다. 저장 snapshot은 현재 프로필로 덮지 않으며 Block은 canOpen만 바꾼다. 전체 집합 version·필터·현재 canOpen·정렬 후보를 REPEATABLE READ에서 계산하고 기존 서명 cursor에 결속한다. 글 참조는 일괄 읽으며 본문 전문을 항목마다 조회하지 않는다.

b-01(UTC03:37:08~03:38:54, 종료1)에서124개 중2개 시험 실패: fixture가 Profile.name을 AppUser.display_name으로 잘못 지정했고, 개인 필터 장애의 기존 FILTER_UNAVAILABLE을 WRITE_RETRY_REQUIRED로 기대했다. fixture/기대값을 수정했으며 제품 오류 정책을 완화하지 않았다. DDL에 없는 Story.visibility=deleted 가정도 실행 전에 해당 시험에서 제거했다. 실제 차단으로 현재 canOpen을 검증하고 삭제/정지 컬럼을 창작하지 않는다.

b-02(UTC03:39:13~03:40:56, 종료0): `formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`, 실제 HTTP/PG124개·실패/오류/skip0. 새 조회6개는 가상0/무쓰기·계정 격리·저장 표시 보존·Block·필터/동률/페이지·권한 변경과 cursor·입력/인증·DB 장애를 검증했다. 별도 자기 검토에서 query→transaction→batch 참조 및 cursor 근거를 계약과 대조했고 이 범위의 남은 오류를 발견하지 않았다.

### C — 저장 단위 검증과 revision 경합 수정

`HighlightCommands → PassageReading → Highlights`는 actor 직렬화 후 Story 현재 revision을 잠그고 기존 본문/설명 표현·UTF-16 일치를 검증한다. 개인 구절은 trim/NFC 변형 없이 저장하고 제목/작가는 서버 snapshot이다. 동일 범위는 기존 ID/createdAt을 보존하되 새 승인마다 집합 version을 증가시키며 replay는 최초 result ID만 조회한다.

c-01(UTC03:44:45~03:46:28, 종료0)은134개 통과였다. 별도 검토에서 본문 조회가 수행하던 사진 참조·bodyCoverage 검사를 새 선택 조율에도 적용하고 두 회귀를 보강했다. c-02(UTC03:47:21~03:49:07, 종료1)는136개 중 revision 경합1개 실패였다. Story 갱신 transaction을 보류하고 실제 저장 HTTP의 잠금 대기를 확인한 결과, 기존 JOIN+FOR NO KEY UPDATE 조회가 대기 뒤 새 revision을 재결합하지 못해404를 반환했다. `StoryReferenceRepository.find`를 Story 행 잠금 후 별도 현재 참조 조회로 변경했다. 새 제품 정책·작성 API·DDL은 추가하지 않았다.

c-03(UTC03:49:45~03:51:13, 종료0)은같은 명령으로136개·실패/오류/skip0. 먼저 확정된 revision 변경 뒤 옛 구절은409 PASSAGE_CHANGED/reload, 새 구절은 정상 저장을 확인했다. 세 본문·네 설명 수준·Unicode/비선택 영역·정책·인증/엄격 입력·상한·중복/경합·Block·receipt rollback도 통과했다. 기존 참조 소비(add/hide)의 연결 회귀는 E에서 추가 확인한다. 이후 삭제 단위를 진행한다.

### D — 삭제 단위 계약과 검증

LIB-018은 body 없이 Idempotency-Key·X-Expected-Version·X-Expected-Collection-Version을 사용한다. actor 잠금 뒤 receipt를 재확인하고 소유 Highlight/항목 CAS/집합 CAS를 검사한다. 원문 접근은 새 삭제의 조건이 아니며 snapshot 물리 삭제·집합 증가·최소 receipt를 함께 확정한다. 같은 구절의 재저장은 새 ID이므로 과거 add/delete 결과는 item=null이고 새 행을 삭제/복원하지 않는다. scope/session 입력은 추가하지 않고 기존 JWT 검증을 재사용한다.

d-01(UTC03:56:23~03:58:30, 종료1): 실제144개 중1개 실패는 보존 검증 SQL이 Block.actor_id를 viewer_id로 잘못 참조한 시험 오류였다. 실제 DDL에 맞춰 고쳤으며 제품 코드는 불변이다. 명령 헤더를 비밀값 없이 수집하여 LIB-018의 기존 OpenAPI x-command-schema와 대조하고 누락·null·상한·비정규 숫자 반례를 검사기에 추가했다. d-02 재검증 결과는 최종 실행표에 기록한다.

d-02(UTC03:58:59~04:01:10, 종료0): 같은 단위 명령144개·실패/오류/skip0. 삭제8개 시험은 snapshot 제거/새 ID 재저장·옛 명령 replay·소유권/Block·엄격 헤더/인증·항목/집합 CAS·상한·receipt rollback·동일 명령/다른 입력/집합 경합·저장/삭제 실제 선행 잠금·actor/명령 종류 격리를 확인했다. 별도 자기 검토에서 삭제 후 결과가 정확한 옛 ID만 참조하고 원문 접근을 새 삭제 조건으로 요구하지 않음을 대조했다. 이후 연결 검증 E를 진행한다.

### 설계 선택·규칙 적용과 인접 기능 경계

| 규칙 | 구현·검증 근거 | 선택 이유·대안·영향 |
| --- | --- | --- |
| API-SPEC-001 / API-COMPAT-001 | REQ-READ-003/004 → FE highlights·Library → LIB016/017/018 → HighlightsPage/HighlightPassage/HighlightChange → app.highlight·library_user_state·command_receipt → HighlightController/Queries/Commands; LibraryApiIntegrationTest의 hQuery/hSave/hDelete | 기존 DTO/OpenAPI를 유지한다. FE 집합 mock을 서버 원본으로 복제하지 않고 후속 adapter에서 변환한다. |
| BE-ARCH-001/002 / DB-MODEL-001 | collections 조율 → reading.PassageReading/content.StoryReferences → library.Highlights; architectureTest | library→reading/account 역참조나 shared 업무 권한을 추가하지 않았다. 콘텐츠 전체 API·범용 권한/멱등 엔진 대신 현재 소비에 필요한 공개 계약만 추가했다. |
| API-SEC-001 / BE-SEC-001 / SB-AUTH-001 | 기존 VerifiedIdentity/AccountAccess + 엄격 DTO/PageParameters/헤더; hQueryRejectsInvalidIdentityAndInput·hSaveStrictTransportAndIdentity·hDeleteStrictHeadersAndIdentity | Auth subject·AppUser·강조 ID를 구분한다. 기본 JWT의 session 검증은 유지하지만 강조 요청에 scope/session 입력을 신설하지 않았다. Block은 새 저장/원문 열기를 제한하며 개인 snapshot 조회/삭제를 막지 않는다. |
| BE-TX-001/003/004 / API-WRITE-001 | HighlightCommands의 Spring transaction·actor 잠금·범위 unique·CAS·receipt; hSaveConcurrentRangeOperationAndVersion·hDeleteConcurrentOperationAndCollection·hDeleteAndSaveRealLockOrder | 쓰기는 actor→Story(새 저장)→강조/집합→receipt 순서다. 같은 actor의 Block 및 다른 개인 명령과 직렬화하며 상대 작성자를 배타 잠그지 않는다. 개별 JVM mutex나 전역 SERIALIZABLE로 대체하지 않는다. |
| API-LIST-001 / BE-QUERY-001 / DB-INDEX-001 | HighlightQueries REPEATABLE_READ·SnapshotPages·StoryReferences.read batch; hQueryOrderingFiltersAndCursor·hQueryBlockInvalidatesCursor | 조회는 actor 배타 잠금 없이 한 snapshot에서 집합·필터·저장 표시·canOpen을 읽는다. 전체 후보 digest의 O(N) 비용은 남으며 운영 규모 성능을 보장하지 않는다. 새 캐시/인덱스는 추가하지 않았다. |
| BE-KT-001/002/003 / BE-DOC-001 / QLT-TEST-001 | 기존 고정 빌드/설정·formatCheck/koreanDocCheck·실제 Spring HTTP; 모든 새 선언의 한글 KDoc | Entity/lazy proxy·외부 SDK 응답을 노출하지 않는다. 선언 존재나 repository mock을 실행 검증으로 대체하지 않는다. |
| DB-SCHEMA-001 / DB-MIG-001 / DB-DOC-001 / SB-DB-001 | DB-LIB-05/07·DB-SYS-01 기존 제약/역할; migrationTest/schemaCommentTest·DDL 해시 | 원본000→010→020→030 및 V1~V4를 그대로 사용한다. 신규 migration·자동 DDL/clean/baseline/repair는 없다. 원문 snapshot은 삭제하고 receipt에는 지문·결과 ID·승인 버전·시각만 둔다. |
| ENG-DESIGN-001 / QLT-WORK-001 / QLT-LOOP-001 | 단위별 실패·수정·재검증 기록과 최종 source manifest | JOIN 잠금 대기 오류를 먼저 재현한 시험을 보존하고 기존 Add/Hide 소비까지 회귀한다. 과거332개/제품272 class 근거는 이번 실행과 분리한다. |

신규 선택은 immutable revision과 `cv1:<revision>:<representation>`을 기준으로 기존 ReadingPresentation/SelectionDocument를 재사용한다. UTF-16 두 LF 연결, surrogate 경계, 사진 caption/placeholder·divider/missing의 선택 불가, 정책 글·summaryOnly/captured 및 네 설명 수준을 대조했다. quote는 NFC/trim 하지 않으며 exact substring만 저장한다. 동일 활성 범위는 기존 Highlight 행/createdAt/version을 유지하고 새 승인 집합 version만 증가한다. 삭제 후 새 저장은 새 ID이므로 성공 receipt는 항상 그 명령의 정확한 ID에 결속한다.

`canOpen`은 현재 Story 직접 접근 가능 여부다. 저장 당시 revision이 현재 revision과 달라도 개인 snapshot을 삭제하지 않으며 현재 본문에서 구절을 다시 해석해야 한다. Mute/Hidden은 직접 읽기 금지가 아니고 memberOnly 표시를 새 paywall로 만들지 않는다. 개인 강조는 보관 본문의 고정 강조와 별도다. GET/POST 강조를 방문·Viewed·View/Read 측정으로 처리하지 않는다.

범위 밖 규칙: BE-PIPE-001/002/004의 수집·생성·작업 worker, BE-TX-002의 실제 외부효과/outbox, SB-FILE-001의 업로드/파일 전달, FRONT의 실제 adapter·native 선택·계정 전환 늦은 응답 검증은 해당 기능/FE 연결 단계에 적용한다. BE-PIPE-003의 불변 발행 revision 경계는 이번 읽기/선택에서 적용했다. 자료 보존/폐기 NS-U03은 강조 삭제 원문 정리만으로 완료하지 않는다. 실제 Data API 비활성 설정·공급자/운영 권한은 이번 일반PG 실행으로 확인하지 않았다.

### 요구·실제 열람 근거·구현·시험 연결

| 요구·행동 | FE/보관 원본 | API·DTO·논리/물리 원본 | 구현·대표 시험 |
| --- | --- | --- | --- |
| REQ-READ-003/004 개인 강조 목록·원문 이동 | [HighlightList](../FE/src/features/highlights/HighlightList.tsx)·[HighlightProvider](../FE/src/features/highlights/HighlightProvider.tsx)·Library/Highlighted | LIB016 / Page&lt;Highlight&gt;+version / DB-LIB-05 app.highlight·DB-LIB-07 app.library_user_state | [HighlightQueries](../BE/src/main/kotlin/com/kostolany/server/collections/application/HighlightQueries.kt)·[Highlights](../BE/src/main/kotlin/com/kostolany/server/library/application/Highlights.kt) / hQuerySnapshotAndCurrentAccess·hQueryOrderingFiltersAndCursor·hQuerySnapshotOverlapsDeleteAndBlock |
| REQ-READ-003/004·NFR-005 구절 선택/저장·재시도 | [PassageMenu](../FE/src/features/highlights/PassageMenu.tsx)·[PassageReader](../FE/src/features/highlights/PassageReader.tsx)·[selectionDocument](../FE/src/features/highlights/selectionDocument.ts)·선택 메뉴/강조 화면 | LIB017 / Passage→Mutation&lt;CollectionChange&lt;Highlight&gt;&gt; / LIB05/07·DB-SYS-01 app.command_receipt·현재 Story/revision | [HighlightController](../BE/src/main/kotlin/com/kostolany/server/collections/api/HighlightController.kt)·[PassageReading](../BE/src/main/kotlin/com/kostolany/server/reading/application/PassageReading.kt) / hSaveUnicodeAndParagraphBoundaries·hSaveWrittenAndFourExplanationLevels·hSaveWaitsForRevisionCommit |
| REQ-READ-003 개인 강조 제거·실패 복구 | [createHighlightStore](../FE/src/features/highlights/createHighlightStore.ts)·[mock source](../FE/src/features/highlights/data/createMockHighlightSource.ts); 제거 실행의 보관 원본은 미수록 | LIB018 / 명령 헤더→동일 Mutation·item=null / LIB05 snapshot 제거·LIB07 집합·SYS01 최소 표식 | [HighlightCommands](../BE/src/main/kotlin/com/kostolany/server/collections/application/HighlightCommands.kt)·[HighlightRepository](../BE/src/main/kotlin/com/kostolany/server/library/infrastructure/HighlightRepository.kt) / hDeleteRecreateAndOldCommands·hDeleteReceiptRollbackAndHistoryIsolation·hDeferredCommitFailureRollsBackAndRetries |

위 시험은 모두 [LibraryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)의 실제 제품 HTTP와 독립 PostgreSQL 연결이다. [StoryReferences](../BE/src/main/kotlin/com/kostolany/server/content/application/StoryReferences.kt)와 [StoryReferenceRepository](../BE/src/main/kotlin/com/kostolany/server/content/infrastructure/StoryReferenceRepository.kt)의 공유 수정은 hRevisionLockFixPreservesAddAndHide와 기존 전체 회귀에 연결했다. [ReadingApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/reading/ReadingApiIntegrationTest.kt)는 실제 제품 경로 집합을41개로 확인하며 API 개수만으로 업무 완료를 판정하지 않는다.

원본 화면의 실제 열람은 아래 세 PNG다. 별도 제거 확인/실패·전체 보관 화면 전수를 실행했다고 집계하지 않는다.

- [구절 선택 메뉴02](<../medium/flows/Home/Story detail/Highlighting a phrase/screens/02_sc_a8112b7354bb44908f9359e95ba3c288.png>)
- [개인 강조03](<../medium/flows/Home/Story detail/Highlighting a phrase/screens/03_sc_0da01c48dbc9483798e4c2286a11237f.png>)
- [Library Highlighted05](<../medium/flows/Library/screens/05_sc_c37aefd0916548dda3cb46d61cc25193.png>)

e-01(UTC04:02:58~04:05:02, 종료0): 동일 단위 명령152개·실패/오류/skip0. 새 연결8개는 commit 지연 실패의 저장/삭제 전체 rollback, 실제 조회↔삭제/Block overlap, 기존 Add/Hide의 revision 잠금 재조회, Mute/Hidden·종료 scope·Unlisted/memberOnly와 직접 강조, 다른 업무 원본/이력/목록 메모 보존, 응답 본문 미소비 뒤 동일 명령 확인, batch/응답 한도, 서로 다른 구절 경쟁/늦은 최초 요청을 검증했다. 응답 본문을 버린 시험이며 실제 socket 단절·기기 timeout 시험은 아니다.

조회 SQL 관측은2개와100개 모두7회였다. `highlights-explain.json`은 같은 작은 합성 DB에서 실제 실행한 계획이다. 현재 저장 snapshot 전체를 digest하는 비용은 남으며 운영 처리량·지연·개인 데이터 대규모 성능을 보장하지 않는다. 1MiB 초과 페이지는413이고 limit을 줄이면 보존된 원본으로 재조회한다.

### E — 전체 검사·최종 재검토·실행 근거

최종 코드와 규칙/DTO/DDL을 별도로 다시 대조했다. 새 명령과 replay의 처리 순서, 자연 중복/집합 CAS, 결과 ID의 수명, 원문 잠금/Block 직렬화, private snapshot과 canOpen, 조회 transaction/페이지, 수치/Unicode/nullable 및 외부 호출 부재를 확인했다. C에서 발견한 제품 결함은 재현 시험과 인접 Add/Hide 시험으로 수정·검증했고, 확인한 범위에 발견된 미해결 오류는 없다. 독립 외부 검토자나 실제 운영 무결함을 주장하지 않는다.

실행 디렉터리는 `BE/`이며 모든 Gradle 실행은 `./gradlew --no-daemon`이다. 재현 runner는 `BE/build/reports/highlights-20261210/run.py`, 각 단계의 원본 명령/UTC 시각/종료 코드/로그/XML/입력 해시는 해당 하위 디렉터리다. b/c/d/e는 `formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`, 마지막 full-01은 아래 전체 명령이다.

```sh
./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar
```

full-01은 **2026-12-10 04:06:09~04:08:53 UTC(13:06:09~13:08:53 KST), 종료0**이다.

| gate | 이번 확인 결과 |
| --- | --- |
| formatCheck | 성공 |
| test | 67개 성공·이번 재실행 |
| koreanDocCheck | 2개 성공·e-01에서 실제 실행, full-01은 UP-TO-DATE·최종 입력175개 해시 일치 |
| architectureTest | 3개 성공·이번 재실행 |
| integrationTest | 289개 성공·이번 전체 재실행; 목록/강조152개 포함 |
| migrationTest | 4개 성공·이번 재실행 |
| schemaCommentTest | 1개 성공·이번 재실행 |
| check | 성공·위 JUnit 합계366, 실패/오류/skip0 |
| bootJar | 이번 재생성·현재 main287개와 packaged287개 byte 일치 |
| 실제 HTTP/OpenAPI | library 검사기1658표본·LIB001~018 성공 표본, 응답/입력/nullable/current/DELETE 헤더 및85개 위반 반례 거절 |
| 환경 guard | 기존3개 정상·12개 반례 성공 |
| supabaseTest | 이번 미실행; 복사된 과거 XML은366개 합계에서 제외 |

Gradle의 `checkKotlinGradlePluginConfigurationErrors SKIPPED`, Java/시험 resource의 NO-SOURCE는 JUnit skip이나 DB 검사 생략이 아니다. 전체 실행에서 한글 선언 검사는 직전 e-01 결과를 재사용했음을 별도로 명시한다. 기존332개는 S7-L10 과거 근거이며 이번 결과로 복사하지 않았다.

최종 감사는 `final-audit.json`에서 여섯 task 각각의 입력175개·현재 hash 불일치0을 확인했다. `bootJar` SHA-256은 `b6b96471cf370e3c0f5291311fc486da37dc3ec4095026e13955458a4c005fc9`다. 원본 DDL과 현재 HEAD의 byte가 모두 같고 신규 migration은 없다. 적용 V1~V4의 입력 계약과 checksum은 변경하지 않았다.

| 원본 DDL | SHA-256 |
| --- | --- |
| 000_prerequisites.sql | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| 010_confirmed_structure.sql | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| 020_conditional_measurement.sql | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| 030_internal_support.sql | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |

최종 Library HTTP 실행 표본은 DB `127.0.0.1:55004` / `kostolany_integration_stage7` / PostgreSQL17.12·UTF8, Spring `127.0.0.1:59432`, 통제 Auth/JWKS `127.0.0.1:59424`다. 각 실제 bind는 fixture에서 확인했다. fixture_admin은 합성 준비, foundation_migration은 Flyway, foundation_runtime은 제품 DML/조회로 분리하고 runtime 관리 권한 금지 검사를 회귀했다. 데이터는 전용 컨테이너 내부이며 실제 공급자/공유DB 입력 경로가 없다. 전용 DB·Spring/JWKS/worker는 종료했고 감사 시 관측 임시 포트 listener0, 현재 엔진의 컨테이너/볼륨0이다. Docker 엔진 자체의 설정·설치는 변경하지 않았다.

`BE/build/supabase-stage7`은 여전히 존재한다. 현재 엔진에서 과거 Supabase 볼륨이 조회되지 않는 사실만 기록하며 보존 여부나 부재 원인을 추정하지 않는다. 이번에는 Supabase 실행·복원/초기화·다른 context 접속을 하지 않았다. FE/Web/medium·기존 원본 DDL/OpenAPI·서비스6 검증 산출물은 보존했다. 정적 추적/문서 링크 검사는 원본을 덮지 않는 `static-01` 사본에서 04:11:12~04:11:35 UTC에 실행해 종료0이었다. 서비스6 검사5065assertion·18개 반례와 변경 문서6개의 링크1477개 검사(오류0)를 확인했다. 이후 진행 중 표기만 완료로 바로잡았으며 새 링크/계약/코드 변경은 없다. 최종 제품/시험/보조 검사/DDL153파일의 목록 해시는 `97bbf4d4d24d1da4d2f0a7263f1bd892b8d4943a27bccfaff62b0d3f586114e2`이고 실제 목록은 `final-source-ddl.sha256`이다.

### 완료 판정·후속 준비·다음 후보

- 완료: LIB016/017/018 실제 제품 API, 세 본문/네 설명 수준의 선택 검증, 개인 snapshot·집합·receipt 원자성, 별도 연결의 경합/rollback·현재 조회, 승인된 정적/단위/일반PG/Spring 검증. 제품 API41개는 서비스7의 부분 진행이며 Medium 전체 재현 완료가 아니다.
- 미완료: 실제 재현용 Story/revision/level/asset·카탈로그 입력, Supabase 프로젝트 Auth/Storage·실제 세션 폐기·FE/native 선택/OS/기기·운영 배포. 합성 원본/통제 JWT 성공은 이를 대체하지 않는다. 실제 socket 단절은 이번에 실행하지 않았다.
- FE 연결 전에 준비: Story UUID↔FE 식별자와 불변 revision/representation/contentVersion 매핑, 실제 원문·사진 metadata/bundle 자료 및 개인 선택 허용 근거. FE adapter는 서버 생성 Highlight ID/항목 version/집합 version·DELETE 헤더·원본 재조회/PASSAGE_CHANGED와 query 페이지를 보관한다. 임시 UI 집합의 version이나 부분 페이지를 전체 집합으로 취급하지 않는다. 계정 전환·취소·재진입·늦은 응답 폐기는 실제 연결 시 검증한다.
- 실제 프로젝트 검증 직전 준비: 별도 비운영 프로젝트/시험 계정, 승인된 연결 대상과 역할·JWKS/issuer/audience·비밀 주입 경로, 실행/보존/정리 범위. 키·토큰·비밀번호를 대화·문서·Git에 넣지 않는다. 현재 BE 격리 구현을 위해 추가 공급자 자료를 요구하지 않는다.
- 다음 후보: LIB-019~022 읽기 이력 조회·방문 기록·개별/전체 삭제. 현재 Story/카드·개인 Block, library_user_state의 독립 history collection/clearGeneration, history_story_boundary, 서명 VisitContext와 receipt/시간/CAS 계약을 먼저 대조한다. 방문 저장과 실제 View/Read 인정·측정 활성은 구분하며 읽기 기록 Undo·측정 정책·방치 scope worker를 자동 추가하지 않는다. 이번에는 착수하지 않았다.
- 조건부9행/6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03을 유지한다. CA-F17/MM-F15는 같은 CA-P03이다. 강조 삭제를 전체 보존/폐기/복구 정책 완료로 확대하지 않는다.

이직 자료로 설명할 수 있는 직접 근거는 (1) 잠금 대기 후 JOIN snapshot이 오래된 revision을 결합한 오류의 재현과 두 단계 조회 수정, (2) 집합 CAS·범위 unique·명령 receipt를 함께 써서 삭제 후 옛 요청이 새 자료를 되살리거나 제거하지 못하게 한 처리, (3) UTF-16 선택 좌표와 서버 원문 검증, (4) read snapshot과 후속 cursor의 현재 접근 일관성, (5) commit 지연 실패까지 포함한 rollback/복구 시험이다. 실제 운영 부하·공급자 장애·금융 업무 경험으로 확대하지 않는다.

<a id="highlights-rereview-20261210"></a>

## S7-L12 — 개인 하이라이트 추가 재검토 (2026-12-10)

사용자의 추가 검토 요청으로 S7-L11 최종 구현과 LIB016/017/018 상세·공통 DTO·DB-LIB-05/07·SYS-01, 현재 FE selectionDocument를 다시 대조했다. 착수 HEAD는 `bc21ff8c1e17b24fdda172dacc1df10b0c2287db`이며 미커밋17개 파일은 직전 `final-preservation.json`의 SHA-256과 모두 일치했다. 적용 AGENTS.md는 저장소·상위 경로에서 발견되지 않았다. 새 baseline은 `BE/build/reports/highlights-rereview-20261210/baseline.json`이다. 열 번째 묶음의 기존 커밋과 현재 하이라이트 미커밋 작업을 구분하며 이번 검토에서도 커밋·push하지 않는다.

이번 검토에서 제품 코드 수정이 필요한 새 결함은 발견하지 않았다. 다만 기존 receipt 저장 실패/commit 실패 시험과 별개로 **성공 표식 저장 뒤 현재 응답을 구성하는 조회의 실패**, **실제 잠금 시간 초과 후 동일 명령 복구**, **글별 필터 페이지와 전체 집합 버전의 연결**을 직접 입증하는 시험을 보강했다. 제품·DDL·OpenAPI·보조 검사기는 변경하지 않고 [LibraryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)에 실제 HTTP/PG 시험3개를 추가했다.

| 규칙·요구/계약 | 추가 시험 | 확인 결과 |
| --- | --- | --- |
| BE-TX-001/003, API-WRITE-001, REQ-READ-003/004, LIB017/018 | hCurrentProjectionFailureRollsBackAndReplayPreservesCommit | receipt INSERT 뒤 집합 SELECT 권한 오류를 주입한다. 저장/삭제의 현재 응답 조회가503이면 강조·집합·receipt와 시험용 권한 변경까지 rollback된다. 이미 commit한 성공의 replay 조회가 실패한 경우에는 기존 commit을 유지하며, 복구 뒤 같은 operation은 같은 appliedVersion/current로 확인된다. |
| BE-TX-003/004, API-SEC-001, QLT-TEST-001, LIB017/018 | hLockTimeoutPreservesStateAndSameOperationRecovers | 독립 연결로 actor를 잠그고 실제 pg_stat_activity Lock 대기를 관측한 후 기존2초 lock_timeout을 발생시킨다. 저장/삭제 모두503·retry=sameOperation·원본 무변경이며 잠금 해제 후 같은 operation은 한 번 확정되고 다음 제출은 replay다. worker는 제한 시간 내 종료한다. |
| API-LIST-001, BE-QUERY-001, REQ-READ-004, LIB016 | hFilteredPageKeepsGlobalVersionAndSnapshotIsolation | 현재 작가명 변경과 타인의 저장은 개인 snapshot 페이지를 바꾸지 않는다. 본인이 다른 글에 실제 강조를 저장하면 해당 글 필터의 항목 수가 같아도 전체 집합 version이 증가하여 옛 cursor를409로 거절한다. 현재 이름과 저장 당시 작가명, 필터 결과와 개인 전체 집합을 구분한다. |

권한 오류 장치는 이번 전용 DB의 시험 함수/trigger에만 있으며 fixture_admin 소유 SECURITY DEFINER로 해당 transaction의 runtime SELECT만 철회한다. `finally`에서 trigger/함수 제거·권한 원복을 수행한다. 제품 migration·운영 권한·Supabase 관리 객체에는 적용하지 않는다. 잠금 시험은 응답 순서나 sleep으로 선행 순서를 추측하지 않으며 최종 상태는 별도 연결로 확인한다.

별도 코드 대조에서는 actor 잠금 전후 receipt 확인, 가변 Story 검증보다 성공 replay 우선, 정확한 결과 ID 결속, UTF-16/surrogate/비선택 블록·원문 비정규화, 자연 중복과 집합 CAS, Block 후 snapshot 조회/삭제, Mute/Hidden과 직접 접근의 분리, read snapshot·canOpen·응답 한도, 현재 revision 잠금 재조회와 기존 Add/Hide 소비를 확인했다. 새 범용 엔진·scope 입력·권한 정책은 도입하지 않았다. S7-L11의 요구/FE/실제 열람 화면/규칙 추적을 재사용하며 이번에 보관 화면을 추가 열람했다고 집계하지 않는다.

### 실행 근거와 현재 경계

명령 위치는 `BE/`, runner는 `BE/build/reports/highlights-rereview-20261210/run.py`다. Docker Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`, Client/Engine28.5.1, Corretto21.0.5, Wrapper8.14.3, 기존 `postgres:17.12-bookworm` 이미지(id `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`)를 확인했다. 시작 시 현재 엔진 컨테이너/볼륨0, `BE/build/supabase-stage7` 존재를 확인했다. 과거 Supabase 자료의 보존 여부와 부재 원인은 단정하지 않으며 이번에 복원/초기화하지 않았다.

`focused-01`: `./gradlew --no-daemon formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`, **04:36:25~04:38:46 UTC, 종료0**. 목록/강조155개·한글 문서2개 성공·실패/오류/skip0. 실제 HTTP/OpenAPI1690표본·85개 위반 반례 거절이다. 테스트3개 추가에 따른 전체 필수 검사 결과는 아래 최종 기록으로 연결한다.

`full-01`: `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`, **04:39:01~04:45:31 UTC(13:39:01~13:45:31 KST), 종료0**. 이번 검증은 실패한 gate나 통과를 위한 재실행 없이 완료했다. 새 시험의 연결·전체 회귀를 한 차례 실행했으며 S7-L11의366개 결과를 이번 수치로 재사용하지 않았다.

| 검사 | 이번 결과 |
| --- | --- |
| formatCheck·check | 성공 |
| test / architectureTest | 실제 재실행67개 / 3개 성공 |
| integrationTest | 실제 전체 재실행292개 성공, 목록/강조155개 포함 |
| migrationTest / schemaCommentTest | 실제 재실행4개 / 1개 성공 |
| koreanDocCheck | 집중 실행에서2개 성공; 전체 실행은 UP-TO-DATE·입력 해시 일치 |
| JUnit 합계 | **369개·실패0·오류0·skip0** |
| bootJar | UP-TO-DATE, 기존 SHA-256과 현재 main/packaged287개 byte 일치 |
| HTTP/OpenAPI | 실제1690표본·기존85개 위반 반례 거절; 검사기 소스는 불변 |
| 로컬 환경 guard | 정상3개·반례12개 성공 |
| supabaseTest | 이번 미실행; 복사된 과거 XML은 이번 집계에서 제외 |

`final-audit.json`은 여섯 task 각각의 실행 입력175개와 현재 hash의 불일치0을 확인했다. JAR SHA-256은 `b6b96471cf370e3c0f5291311fc486da37dc3ec4095026e13955458a4c005fc9`로 S7-L11과 동일하다. `final-source-ddl.sha256`은 제품/시험/검사기/DDL153파일이며 목록 SHA-256은 `ba07d40bf04673358ac45e3b1c0b630a8f9050857ac6a7348079e4424051b78d`다. 원본 DDL4개·V1~V4·제품 소스·FE/Web/medium·상위 계약·OpenAPI는 이번 검토에서 변경하지 않았다. 신규 migration은 없다.

이번 Library 실행의 실제 DB는 `127.0.0.1:55002` / `kostolany_integration_stage7` / PostgreSQL17.12·UTF8, Spring `127.0.0.1:52014`, 통제 Auth/JWKS `127.0.0.1:52002`였다. fixture_admin/migration/runtime 역할 분리와 실제 bind 검사를 유지했다. 자기 DB·Spring·HTTP/JWKS·worker는 종료되었고 감사에서 관측 포트 listener0·현재 엔진 컨테이너/볼륨0이다. Docker 엔진 설정은 바꾸지 않았으며 Supabase 디렉터리는 남아 있다. 과거 Supabase 관리 객체 검증과 이번 일반PG 실행은 별도 근거다.

새 시험과 그 실패 주입·cleanup 코드도 다시 검토했고, 확인한 범위에서 발견한 미해결 오류는 없다. 제품 결함 수정과 시험 증거 보강을 구분한다. 실제 Supabase/Auth/Storage·FE/native 선택·기기·운영 전체의 무결함을 보장하는 판정은 아니다. 실제 socket 단절은 새로 실행하지 않았고 기존 응답 본문 미소비 시험의 한계를 유지한다. 조건부9행/6사안 및 S7-L11의 FE adapter/실제 자료 준비 조건은 그대로다. 다음 LIB019~022는 착수하지 않았으며 최종 보고 후 중단한다.

최종 문서·정적 추적 검사는 원본 산출물을 덮지 않는 `static-01` 사본에서04:47:06~04:48:06 UTC에 실행하여 종료0이었다. 변경 문서6개의 링크1480개에서 오류0을 확인했다. 검사 이후 추가한 이 실행 결과 문장은 새 링크·계약·제품 코드 변경을 포함하지 않는다.


<a id="history-20261210"></a>

## S7-L13 — 읽기 이력·방문·개별/전체 삭제 (2026-12-10, 승인 범위 완료)

착수 HEAD는 `4bd62d37f8e9eb413b266cf0a439483953251bcf`이며 작업 트리는 깨끗했다. 상위/저장소 AGENTS.md는 발견되지 않았다. `BE/build/reports/history-20261210/baseline.json`에 착수 해시를 보존한다. 이전369개는 과거 근거이며 이번 검증 결과가 아니다. A→B→C→D→E→F 순서로 진행하며 커밋/push·다음 묶음·FE 연결은 제외한다.

| 요구/원본 행동 | API/DTO | 논리/물리 원본 | 구현/시험 연결 |
| --- | --- | --- | --- |
| REQ-READ-005, REQ-DISC-004; ReadingHistoryList의 이력/Viewed·미가용 글 | LIB019 HistoryPage/HistoryEntry/ViewedState/VisitContext | LIB06 reading_history, LIB07 library_user_state, LIB08 history_story_boundary | HistoryController→HistoryQueries→Histories; LibraryApiIntegrationTest historyQuery* |
| REQ-READ-001/005; RecordArticleVisit의 활성 본문 진입 | LIB020 Mutation<HistoryChange> | 위 세 원본+SYS01 command_receipt | HistoryCommands 방문 조율; 실제 HTTP/PG 시험은 단위별 기록 |
| REQ-READ-005; 개별 삭제 확인/취소·새 방문 | LIB021 DELETE 명령 헤더 | 방문 원문 삭제+글별 경계+집합+receipt | 원문 접근과 본인 기록 관리 분리 |
| REQ-READ-005, REQ-DISC-004; 전체 삭제/빈 화면 | LIB022 expectedHistoryGeneration | 전체 활성 방문 삭제+clear 세대+집합+receipt | 강조/목록/통계 원본은 보존 |

현재 FE store/provider/list/mock/preview와 본문 활성 호출을 대조했다. FE 집합 저장·숫자 commandId·클라이언트 시각·최근500 창은 서버 계약/보존 정책이 아니다. 보관 `Home/Refine recommendations/Reading history/Clearing history`의 01/02 원본 화면을 직접 열어 목록·휴지통·Clear 버튼과 빈 상태를 확인했다. 개별 삭제 실행·확인/취소/실패·서버 영속성은 미수록이며 FE 구현과 구분한다.

기술 선택: collections가 계정·콘텐츠·관계·카드를 조율하고 library는 세 이력 원본을 소유한다. query는 REPEATABLE_READ로 현재 표시/필터/집합을 결속하며 actor 배타 잠금을 추가하지 않는다. 후보 전체 digest는 기존 SnapshotPages를 재사용하고 운영 대규모 성능을 보장하지 않는다. 문맥 관측 시각/토큰은 매 조회마다 달라지므로 페이지 digest에는 넣지 않고, 안정된 삭제 경계·개인 접근·실제 카드 표시를 결속한다.

방문 서명은 독립 `app.visit-context.active-key-id`와 `keys`를 사용한다. wire `visit-v1.keyId.base64url(payload).base64url(HMAC-SHA256)`의 payload는 actor|session|story|observedAt(epoch밀리초)|clearGeneration|boundary의 ASCII 정규값이다. 전체 앞 세 부분을 MAC에 포함하고 검증 전 payload를 해석하지 않는다. JWT/cursor/Friend 키 재사용·임의 TTL은 없다. keyId 교체 시 기존 검증 키를 유지해야 옛 문맥/동일 명령 확인이 가능하며, 제거는 그 문맥을 거절하는 설정 변경이다. 키 미설정은 일반 조회를 막지 않지만 문맥 발급/방문은 fail-closed다. 토큰 자체는 receipt/보고 산출물에 저장하지 않고 HTTP 표본에서는 문자열 형태만 가린다.

규칙 연결: API-SEC/WRITE/LIST-001→엄격한 HTTP·명령 지문·snapshot, BE-TX-001/003/004→동일 거래·actor 직렬화·독립 연결 실패/경합, BE-DOC-001→모든 선언 KDoc/koreanDocCheck, DB-SCHEMA/MIG-001→기존 세 원본과 V1~V4 재사용, SB-AUTH-001→검증 신원/session 결속. 외부 Auth/Storage·콘텐츠 생성/운영 worker·기기 수명은 이번 비대상이며 실제 연결 단계에서 적용한다. NS-U02/03 및 조건부9행/6사안은 유지한다.

B 최초 실행 `b-01`(05:05:21~05:10:14 UTC, 종료1): 실제158시험 중1건의 새 시험 기대값 오류(`INVALID_SESSION` 기대, 기존 JWT 오류는 `AUTH_INVALID`)를 확인했다. 제품 인증 계약은 바꾸지 않고 시험만 수정했다. 나머지157개 및 한글 문서2개는 성공했다. 재실행은 해당 입력 시험의 남은 DB 오류 분기와 인접 조회 계약 확인을 위한 것이다.

B `b-02`(05:10:30~05:12:43 UTC, 종료0): 실제158시험 및 한글 문서2개 성공·실패/오류/skip0. query/가상0/100대상/카드·Block/cursor를 별도 대조했으며 GET 쓰기 없음과 실제 읽기 실패의503을 확인했다. 이후 C 방문 구현으로 진행한다.

C `c-01`(05:15:47~05:18:03 UTC, 종료1): 새 방문6시험이500으로 실패했고 성공 HTTP 표본 부재로 검사기도 실패했다(총166 중7실패). 원인은 Kotlin 기본 인자가 Spring CGLIB proxy의 초기화되지 않은 private 의존 필드를 직접 읽은 NPE다. HistoryQueries의 접근/현재 카드 기본 인자를 상수 null로 바꾸고 실제 의존 조회를 proxy가 위임한 메서드 본문 안으로 옮겼다. B의 같은 bean 내부 조회에서는 드러나지 않았던 모듈 조율 호출 경계이며 HTTP 방문 시험으로 재검증한다. 별도 계약 대조에서 `HISTORY_BOUNDARY_CHANGED`의 retry=reload도 기존 충돌 함수에 명시했다. 오류 은닉이나 항상 허용하는 접근 adapter로 우회하지 않았다.

C `c-02`(05:18:36~05:20:07 UTC, 종료0): 실제165시험·한글 문서2개 성공. 새 방문7시험의 정상·MAC/session·CAS·same operation·Block 선행·rollback·상한을 확인했다. D의 삭제 경계 생성은 Story FK 생존만 공개 `lockIdentity`로 확인하며 공개 상태/본문 접근은 요구하지 않는다. FK가 없는 임의 UUID는404이며 실제 미가용 Story의 개인 삭제는 허용한다.

D `d-01`(05:22:27~05:23:20 UTC, 종료1): 경합 시험의 지역 함수형 값 first/second에 선언 바로 위 KDoc이 없어 koreanDocCheck가 실패했다. 두 설명을 추가했다. integrationTest는 이 실행에서 시작하지 않았으며 복사된 이전 XML을 새 실행으로 집계하지 않는다. 컴파일 전 대조에서 DELETE 본문 오류 기대값을 기존 VALIDATION_FAILED로 맞추고, NOT NULL revision을 null로 만드는 잘못된 합성 자료를 제거했다. 미가용 원문은 실제 Block으로 검증한다.

D `d-02`(05:23:45~05:24:04 UTC, 종료1)는 새 KDoc 앞 빈 줄 두 곳의 formatCheck 위반으로 DB 시험을 시작하지 못했다. formatApply로 줄 간격만 보정한 `d-03`(05:27:57~05:30:17 UTC, 종료0)은 formatCheck·한글 문서2개·실제 HTTP/PG170개를 통과했다. 삭제의 무행 경계 생성·현재 원문 접근 분리·헤더·실제 방문 경합·rollback·상한·과거 replay를 별도 검토하고 E로 진행했다.

E `e-01`(05:32:07~05:39:39 UTC, 종료1): 실제 HTTP/PG175시험은 모두 성공했지만 종료 후 OpenAPI 검사기가 `/reading-history/clear`를 앞의 `/{storyId}`로 매칭해 실행 오류1건을 냈다. 고정 경로·HTTP 메서드를 먼저 확인하도록 검사기를 수정했다. `e-02-contract.json`은 저장된 실제1942표본과93위반 반례를 재검증하여 종료0이며 DB 시험 재실행으로 세지 않는다. 전체 삭제의 빈 집합·전체 범위·세대·경계 보존·과거 replay·실제 방문/개별 삭제 경합·rollback·상한을 별도 검토하고 F 연결 검증으로 진행했다.

### S7-L13 구현 경계·선택 이유·후속 소비

| 단위 | 실제 제품 위치 | 확인 책임 |
| --- | --- | --- |
| A 신원·서명·Story | `collections/infrastructure/VisitContexts.kt`, 기존 AccountAccess/VerifiedIdentity, `content/application/StoryReferences.kt`의 최소 lockIdentity | JWT subject와 AppUser·session 구분, 독립 서명, 삭제 FK 확인과 본문 접근 분리 |
| B 조회 | `collections/api/HistoryController.kt`→`collections/application/HistoryQueries.kt` | 일반/명시/context, Page·ViewedStates·가상0, 현재 카드/Block, 읽기 snapshot |
| C 방문 | `collections/application/HistoryCommands.kt` visit | MAC→주체/session→receipt 전후 확인→현재 접근/두 경계 CAS→방문·경계·집합·receipt |
| D/E 삭제 | 같은 Commands의 delete/clear | 현재 원문 없이 개인 삭제, 빈 삭제도 새 경계/세대, 전체 범위, 현재 결과 null 구분 |
| 원본 | `library/application/Histories.kt`→`library/infrastructure/HistoryRepository.kt` | reading_history/library_user_state/history_story_boundary만 소유; 기존 ListMutations의 command_receipt 재사용 |
| F 검증 | `LibraryApiIntegrationTest.kt` history* 및 `VisitContextsTest.kt`, 기존 ReadingApiIntegrationTest·library-contract.cjs | 실제 HTTP/PG·서명/키 교체·실패·경합·현재 카드·OpenAPI 반례; 최종 실행 결과는 아래에 기록 |

위 제품 위치는 모두 `BE/src/main/kotlin/com/kostolany/server/` 아래이며 시험은 `BE/src/test/kotlin/com/kostolany/` 아래다. API-SEC-001/API-WRITE-001/API-LIST-001은 Controller/VisitContexts·HistoryCommands·HistoryQueries에 각각 적용한다. BE-TX-001/003/004는 Commands의 rollback 경계·actor 잠금과 독립 연결 시험으로, BE-DOC-001은 제품/시험 선언 KDoc 및 koreanDocCheck로, DB-SCHEMA-001/DB-MIG-001은 원본 제약/최초0/상한·기존 DDL 재사용으로 연결한다. SB-AUTH-001은 검증된 신원/session만 사용하는 경계에 적용한다. BE-TX-002의 외부 공급자 후속 처리, 실제 Auth 폐기 조회·Storage·방치 scope worker는 이번 대상이 아니며 해당 실제 연동 단계가 수용 시점이다.

기술 선택과 대안:

- receipt에 방문 token을 저장하는 대신 token을 포함한 정규 입력의 SHA-256만 저장한다. operationId를 새로 만들어 충돌을 자동 덮는 방식도 사용하지 않는다. 동일 명령 확인은 MAC와 현재 actor/session 결속을 통과한 후 가변 Story/세대 검사보다 먼저 수행한다. 키 교체에서 옛 검증 키를 제거하면 옛 token의 replay도 검증할 수 없으므로 키 배포/보존은 미래 발급자와 함께 관리해야 한다.
- 방문/개별 삭제는 actor→Story 원본(또는 FK 식별자)→글별 경계/집합→receipt 순서다. 전체 삭제는 actor→활성 방문/집합→receipt이며 글별 경계를 잠그거나 지우지 않는다. actor 잠금이 같은 사용자의 방문·삭제·강조를 직렬화하지만 SQL은 자기 집합 열만 변경한다. 상대 작성자의 AppUser를 배타 잠그지 않는다. 별도 scope나 Undo 수명도 추가하지 않았다.
- 빈 이력에서도 명시 삭제는 사용자의 삭제 의도를 표현하므로 경계를 증가시킨다. 행 유무만 확인해 no-op으로 끝내면 아직 도착하지 않은 방문이 부활할 수 있다. 전체 삭제는 페이지 일부가 아니라 user_id 범위 전체를 지우고 clearGeneration을 증가시킨다. 무행/비활성 상태를0으로 리셋하지 않는다.
- 방문 시각은 서명 observedAt이고 receipt completed_at은 잠금 후 처리 시각이다. 두 시각을 같다고 가정하지 않는다. 같은 경계를 관측한 서로 다른 방문은 한 명령만 승인되고 후속은 충돌한다. 경과 시간 TTL·자동 재발급/재방문·추천 학습·완독 인정은 도입하지 않았다.
- 조회는 배타 actor 잠금 대신 REPEATABLE_READ를 사용한다. 동시 변경 전 snapshot의 일관된 응답은 허용하고 다음 페이지에서는 현재 digest를 재검사한다. 원문 접근 철회 뒤에는 본인 ID/시각/경계만 허용하며 Highlight의 과거 제목/quote snapshot 예외를 복사하지 않는다. 현재 접근/DB 실패는 빈 이력·viewed=false로 치환하지 않는다.

실제 열람한 FE는 `reading-history/{types,createReadingHistoryStore,ReadingHistoryProvider,ReadingHistoryList,ReadingHistoryDeletion.test,ReadingHistoryCatalog.test}`와 `data/{createMockReadingHistorySource,historyPreview}`, store/preview 시험 및 ArticleDetailScreen의 RecordArticleVisit·카드 useHasViewed·Library 소비다. 보관 분석은 `medium/flows/Home/Refine recommendations/Reading history/ANALYSIS.md`, 그 아래 `Clearing history/ANALYSIS.md`, `medium/flows/Library/ANALYSIS.md`를 대조했다. 직접 연 화면은 Clearing history의 `01_sc_f4bb3fa34f32466b9bd12eea57ea518f.png`·`02_sc_3ab5043fa7b649908c6dde30faf290ab.png`, Reading history의 `02_sc_4239d69cbdce4194a5a34c7472131dfd.png`, Library의 `01_sc_5e0ba0e498ff49579bf838096aec4b5e.png`(Home 진입 전)·`02_sc_84e0421de98041bbb014822fc05dd3fb.png`(Your library)다. Library 전체 탭 내용이나 개별 삭제 실행/서버 결과를 이 다섯 화면으로 확인했다고 하지 않는다.

FE adapter 후속은 다음과 같다. 기존 메모리 이력 UI는 구현되어 있으며 이번에 다시 미구현으로 분류하지 않는다. 서버 UUID와 집합/글별/clear 버전을 별도로 보관하고, 실제 활성 본문 진입마다 현재 계정/session을 캡처해 contextStoryId 문맥을 얻은 후 새 operation으로 방문을 기록한다. 실패/결과 불명은 같은 operation과 같은 token으로 확인하며 옛 실패를 새 token으로 재포장하지 않는다. 삭제에는 확인한 boundary와 clearGeneration을 사용한다. 명시 viewedStates 전체와 페이지 items를 구분하고 계정 전환/진입 수명이 달라진 늦은 응답을 버린다. A→B→새 A 로그인에서 이전 session token을 새 bearer로 복구하지 않는다. UI 닫기·Cancel은 이미 보낸 거래의 취소 증거가 아니며 실제 활성 화면 여부·native 복귀/취소는 FE 연결 후 검증한다.

실제 연결 전 준비 시점: FE adapter 착수 전에 실제 Story/revision/작성자 대응 카탈로그, 인증된 테스트 계정과 session 갱신/새 로그인 시나리오, 독립 방문 서명 키의 비밀 주입·keyId 교체 방식, 로컬/검증 프로젝트 API 주소를 준비한다. 실제 Auth/Storage와 프로젝트 권한·Data API 설정은 별도 승인 검증 대상이다. 이번 일반PG 성공은 Supabase 실제 설정이나 원격 로그아웃 즉시 확인의 증거가 아니다. 과거 Supabase 실행 근거와 현재 엔진 컨테이너/볼륨 부재를 구분하고 남아 있는 build/supabase-stage7 자료는 변경하지 않는다.

F `f-01`(05:40:41~05:45:04 UTC, 종료1): 단위70개·한글 문서2개는 성공했고 실제 Library184시험 중 새 시험2개가 상태 비교에서 실패했다. receipt fingerprint의 JDBC byte[]가 Map 안에서 내용이 아닌 객체 identity로 비교된 시험 결함이었다. 두 실패 모두 byte[] identity 표기를 제외하면 전후 값이 같음을 확인했고, helper를 DB의 정규 jsonb 전체값 비교로 바꿨다. 실패 이후 실행되지 않은 해당 메서드의 나머지 분기를 재검증한다. 제품 코드 변경 없이 조회 중 clear 문맥 발급·새 인증 세션·필터 실패·개별 삭제 같은 operation 경합·키 미설정 HTTP 경계도 최종 검토 보강에 포함한다. OpenAPI 검사기는1942개 과거 표본에 새 반례를 적용한 별도 실행에서131개 반례를 거절했다.

F 전체 `full-01`은 통합325개 중 새 필터 장애 시험1개가 실패했다. 관계 공개 query는 기존대로503 FILTER_UNAVAILABLE/retry=later를 반환하는데 시험이 일반 DB 오류 WRITE_RETRY_REQUIRED를 기대했다. 기존 제품 오류를 바꾸지 않고 네 기대값을 바로잡았다. 최초 실패 뒤 미실행된 방문/성공 replay의 fail-closed 분기도 다시 확인한다. 같은 글의 최초 방문 경쟁은 서로 따로 발급한 문맥을 사용하도록 보강하고 실제 승자의 서명 observedAt과 DB visitedAt 일치도 검사한다. 나머지324개와 단위70·아키텍처3·문서2개는 성공했다. 이 실행에서 bootJar는 재생성됐지만 check/migration/schemaComment는 앞선 실패로 완료되지 않았으므로 성공으로 집계하지 않는다.

| 추가 적용 규칙 | 이번 적용·검증 근거 | 제외/후속 |
| --- | --- | --- |
| ENG-RULE-001/002, ENG-DESIGN-001 | 착수 hash·현재 계약 대조·서명/삭제 경계/RR 대안과 영향 기록 | 재현 범위·금융 업무·보존 정책을 새로 정하지 않음 |
| BE-KT-001/002/003 | 고정 JDK/Wrapper, typed 방문 설정·DTO, 실제 Spring proxy/application 거래와 엄격한 입력 검사 | JPA entity 전체 생성·coroutine/reactive 전환 없음 |
| QLT-WORK-001/QLT-LOOP-001 | A~F의 실패 원인·수정·재실행 및 최종 hash 대조 | 실패 원인 없는 반복 실행 없음 |
| QLT-TEST-001/002, QLT-GATE-001/QLT-DONE-001 | 실제 전용PG·HTTP, 제한 시간/worker 종료/오류 주입 finally, 필수 gate와 완료 경계 | Supabase/provider/기기를 일반PG 성공으로 집계하지 않음 |
| QLT-OPS-001 | requestId/오류 헤더, token 표본 마스킹, query13회·EXPLAIN, receipt/commit/응답 복구 | 부하·운영 트래픽 성능은 미검증 |
| BE-PIPE-003 | 기존 현재 revision 잠금 재조회의 소비와 대기 경합 회귀 | BE-PIPE-001/002/004 수집·생성·worker는 해당 묶음에서 적용 |

FRONT_AGENT/STATE_AND_DATA의 조회 수명·쓰기 명령·결과 불명 규칙은 위 FE adapter 인계에 연결한다(이 파일의 해당 절에는 별도 규칙 ID가 없다). ArticleDetailScreen뿐 아니라 WrittenStoryScreen의 `RecordArticleVisit` 호출과 Provider의 `active/revision`·계정 scope 소비도 직접 확인했다. 실제 FE를 수정하거나 새 서버 문맥을 이미 전송한다고 기록하지 않는다.

### S7-L13 최종 검증·별도 재검토·실행 근거

최종 코드와 직접 계약을 별도로 대조했다. MAC 검증/주체 결속과 가변 접근·경계 검사의 순서, actor 잠금 전후 receipt 확인, GET 가상0·쓰기 없음, 현재 응답 조회까지 포함한 거래, 과거 appliedVersion과 현재 집합/경계, 시간·정렬·카드 null·입력의 정확성을 확인했다. S7-L11의 Story 잠금 대기 후 revision 재조회와 S7-L12의 실패 복구를 유지한다. 새 범용 엔진·scope·측정·보존 정책은 추가하지 않았다. 확인한 범위에서 발견한 미해결 오류는 없다. 독립 외부 검토자나 실제 운영 전체의 무결함을 주장하지 않는다.

실행 위치는 `BE/`, runner는 `BE/build/reports/history-20261210/run.py`다. 단계별 명령·UTC 시작/종료·종료 코드·로그/XML/입력 해시는 각 실행 디렉터리의 `execution.json`에 있다. b/c/d/e는 `./gradlew --no-daemon formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest` 계열이며 실제 각 명령은 해당 기록을 따른다. `b-01` sourceHashes는 당시 tracked 파일만 수집했으므로 신규 소스 전체의 최종 해시 증거로 쓰지 않는다. 이후 실행은 신규 파일도 포함하며 마지막 여섯 task의 입력 해시를 현재 소스와 대조했다.

Docker Client/Engine28.5.1과 Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`을 확인하고 `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`을 명시했다. 고정 Corretto21.0.5·Wrapper8.14.3, `docker.io/library/postgres:17.12-bookworm`(image id `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`)를 사용했다. 실제 로컬 대상/전용 컨테이너 생성 경로 확인 후 기존 `KOSTOLANY_DB_TEST_APPROVED=true`를 사용했다. DB 데이터는 자기 전용 컨테이너 내부이며 Spring/PG/HTTP·JWKS는 loopback 임시 포트다. 홈 설정·helper·서비스·전역 설치·Docker context를 변경하지 않았다.

`full-01`은05:45:58~05:53:28 UTC, 종료1이다. 위의 새 시험 기대값 오류를 수정한 뒤 다음 최종 실행을 수행했다. 오류를 남긴 채 skip하거나 성공할 때까지 원인 없이 반복하지 않았다.

```sh
./gradlew --no-daemon formatApply formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar
```

`full-02`는 **2026-12-10 05:54:03~05:57:31 UTC(14:54:03~14:57:31 KST), 종료0**이다.

| 검사 | 이번 최종 결과 |
| --- | --- |
| formatApply / formatCheck / check | 성공 |
| test | 이번 실제 실행70개 성공 |
| koreanDocCheck / architectureTest | 이번 실제 실행2개 / 3개 성공 |
| integrationTest | 이번 실제 전체 실행325개 성공; Library187개 포함 |
| migrationTest / schemaCommentTest | 이번 실제 실행4개 / 1개 성공 |
| JUnit 합계 | **405개·실패0·오류0·skip0**; 과거369개와 분리 |
| bootJar | full-01에서 재생성, 제품 불변인 full-02는 UP-TO-DATE; 현재 main305개/packaged305개 byte 일치 |
| 실제 HTTP/OpenAPI | 2095개 표본·LIB001~022 성공 표본·131개 위반 반례 거절 |
| 환경 guard | 정상3개·반례12개 성공 |
| supabaseTest | 이번 미실행; runner가 복사한 과거 XML은405개에서 제외 |

Gradle의 `checkKotlinGradlePluginConfigurationErrors SKIPPED` 및 NO-SOURCE는 JUnit skip이나 필수 DB 검사 생략이 아니다. `final-audit.json`에서 여섯 task 각각의 입력182파일과 현재 hash 불일치0을 확인했다. 실행 입력 목록 SHA-256은 `17c00f6ce004e15d26cc0d8f7993518f0eba80fef44dc654738093e59235f0f3`이다. 최종 제품/시험/검사기/DDL160파일은 `final-source-ddl.sha256`에 있으며 목록 SHA-256은 `f1325e5173f834169a7e060e9d900f38d880742a5a4f290673e08d5d284569a8`이다. JAR SHA-256은 `030399ffa5e51533972486469ebc7144a4ae052abf9c24dfcb8e393530d56d2a`로 full-01 생성본과 같다.

원본000/010/020/030의 SHA-256은 위 S7-L11 DDL 표와 각각 같으며 HEAD byte와도 일치한다. V1~V4 생성/적용 계약과 checksum은 불변이고 신규 migration은 없다. FE/Web/medium·기존 서비스6 검증 산출물·상위 상세/OpenAPI는 변경하지 않았다.

API별 실제 HTTP/PG 확인 범위:

- LIB019: 일반/명시/context 모드·100개 요청 순서·limit 독립 viewedStates·가상0·GET 무변경, visitedAt 동률/페이지·다른 문맥/계정/변조 cursor, Block의 unavailable 카드·Mute/Hidden/Unlisted 직접 접근, read snapshot 중 방문/삭제/Block/프로필 변경과 다음 페이지 무효화, 필터/DB 오류 fail-closed를 확인했다.
- LIB020: MAC·정규 wire·미설정/회전 키·현재 session·같은 session 토큰 갱신·새 session 거절, 서명 observedAt과 저장 시각 일치, 최초/재방문·중복/본문 충돌·경계/세대 충돌·상한, 삭제 전 미도착 문맥과 과거 성공 replay의 구분, 현재 Block/revision 잠금 대기, 결과 불명 재확인을 확인했다.
- LIB021: DELETE body/세 헤더·정규 안전 정수·중복 입력, 원문 미가용 삭제·무행 명시 삭제의 새 경계, 새 방문 뒤 옛 delete replay·상한·다른 계정, 방문/전체 삭제 양방향 경합과 같은 operation 동일/다른 대상 경쟁을 확인했다.
- LIB022: clearGeneration CAS와 history collection version의 구분, 빈 이력·현재 limit1과 무관한22개 전체 삭제, 글별 경계/강조 집합 보존, 새 세대 방문 뒤 옛 clear replay·상한, clear/visit/delete와 두 clear의 실제 경쟁을 확인했다.
- 공통: 인증/주입/unknown·중복/누락/null/타입·전송 한도·캐시/requestId/retry, 원본 변경 후 receipt 실패·현재 응답 조회 실패·지연 commit 실패의 전체 rollback과 동일 명령 복구, actor 실제 lock_timeout, 다른 계정/목록/강조/관계/설정/측정 원본 보존을 확인했다. 서명 원문은 HTTP 표본에서 마스킹하며 SQL/토큰/개인 원문을 오류로 노출하지 않는다.

경합은 독립 JDBC 연결과 HTTP worker·barrier/latch·제한 시간·예외 수집·finally 종료를 사용한다. 핵심 선행 경우는 pg_stat_activity의 실제 Lock 대기를 관측한 뒤 선행 거래를 확정하고 별도 연결로 최종 상태를 확인했다. 같은 글의 별도 문맥 경쟁, 같은 operation 경쟁, 방문↔개별/전체 삭제, Block/Story 변경↔방문, 강조↔이력 독립 집합을 검증했다. 조회 겹침은 시험 JDBC 관측 지점에서 RR snapshot을 고정한 후 다른 연결의 실제 명령을 확정했다. 제품의 읽기에 배타 actor 잠금을 추가하지 않았다. 오류 trigger/권한/관측 장치는 전용 DB/시험 코드에만 두고 finally로 해제했다.

기존41개 제품 API 회귀와 함께 관련 글 카드 Viewed의 실제 이력 반영·bookmark 보존을 확인했다. 본문 GET은 방문을 만들지 않는다. 저장/실패/replay 응답을 소비하지 않은 뒤 같은 operation과 현재 조회로 복구한 시험이며 실제 socket 단절은 실행하지 않았다. 클라이언트 화면이 실제 활성인지, Cancel/계정 전환 뒤 늦은 응답이 UI를 바꾸지 않는지는 실제 FE 연결 후 검증 대상이다.

조회 SQL은 작은 합성 fixture의2개/100개 모두13회였다. `history-explain.json`의 실제 계획은 `db_lib_06_ix_1` Bitmap Index Scan→Heap→Sort를 사용한다. 후보 전체 카드/digest 비용은 남으며 이 결과를 운영 규모의 지연·처리량 보장으로 확대하지 않는다. 신규 인덱스·캐시 체계는 추가하지 않았다.

최종 Library HTTP 실행의 실제 DB는 `127.0.0.1:55013` / `kostolany_integration_stage7` / PostgreSQL17.12·UTF8, Spring `127.0.0.1:55315`, 통제 Auth/JWKS `127.0.0.1:55307`이었다. fixture_admin·foundation_migration·foundation_runtime의 합성 준비/migration/제품 권한 분리와 실제 bind를 시험에서 확인했다. 자기 컨테이너·Spring/JWKS·worker는 종료됐고 관측 포트 listener0, 현재 엔진 컨테이너/볼륨0을 확인했다. `BE/build/supabase-stage7`은 존재하며 변경하지 않았다. 과거 Supabase 볼륨의 보존 여부나 부재 원인은 단정하지 않는다. 이번 Supabase 실행/복원/초기화·다른 context/실제 프로젝트 접속은 없다.

### S7-L13 완료 판정·다음 후보

- 완료: 네 제품 API·독립 서명 문맥·집합/글별/clear 경계·receipt·실제 Viewed 연결, 승인된 정적/단위·실제 Spring HTTP↔일반PG 검증과 기존41개 API 회귀. 누적45개는 백엔드 부분 진행이며 Medium 전체 재현 완료가 아니다.
- 미완료: 실제 자료/카탈로그 반영·Supabase 프로젝트/Auth/Storage·원격 세션 폐기 확인·FE 활성 화면/계정 전환·OS/기기·운영 부하. 로컬 Supabase 관리 객체 검증은 첫 묶음의 별도 과거 근거다. 방문 저장은 실제 View/Read 인정·완독·통계·추천 학습이 아니다.
- 다음 후보: COM-008 박수 조회와 COM-009 박수 명령. 기존 story/list typed target·현재 읽기/공개 epoch/Block·실제 기여 집계/보관 baseline 구분, addOne/resetMine·본인 기여 version·receipt/상한/경합을 먼저 대조한다. 댓글·구절 응답·신고는 해당 독립 묶음으로 남기며 이번에 어떤 다음 구현도 착수하지 않았다.
- 조건부9행/6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03은 유지한다. CA-F17/MM-F15는 같은 CA-P03이다. 이력 삭제와 최소 경계 보존은 전체 자료 보존/폐기/복구 정책의 완료가 아니다.

설명할 수 있는 직접 문제 해결 사례는 (1) 삭제 후 늦은 최초 방문과 옛 성공 replay를 두 삭제 경계·receipt로 분리한 설계, (2) 서명 관측 시각/현재 인증 session과 명령 처리 시각의 분리, (3) 응답 구성과 commit 실패까지 원자성을 검증한 복구, (4) RR 조회와 actor 직렬화의 역할 분리, (5) 실제 Spring proxy 경계에서 발생한 기본 인자 NPE의 재현·수정이다. 실제 운영·공급자 장애·금융 업무 경험으로 확대하지 않는다. 최종 보고 후 중단하고 다음 사용자 요청을 기다린다.

최종 문서·정적 추적 검사는 기존 산출물을 덮지 않는 `static-01/project` 사본에서 **06:03:33~06:04:02 UTC, 종료0**이었다. 변경 문서6개의 링크1486개에서 오류0을 확인했다. 이 결과 문장은 새 링크·계약·제품 코드를 변경하지 않는다. 최종 변경 파일19개(기존12개 수정·신규7개)의 해시와 Git 상태는 `final-preservation.json`에 남긴다. 착수 이후 다른 기존 파일의 변경·보호 범위 변경은 없으며 커밋/push는 수행하지 않았다.

<a id="history-rereview-20261210"></a>

## S7-L14 — 읽기 이력 추가 재검토 (2026-12-10, 완료)

사용자의 추가 검토 요청으로 LIB019~022와 직접 소비 원본·공통 명령/페이지·인증 계약, 최종 제품/시험 코드를 다시 대조했다. 착수 HEAD는 `4bd62d37f8e9eb413b266cf0a439483953251bcf`이며 미커밋19파일은 직전 S7-L13 `final-preservation.json`의 SHA-256과 모두 일치했다. 적용 AGENTS.md는 상위/저장소에서 발견되지 않았다. 이번 baseline과 실행 근거는 `BE/build/reports/history-rereview-20261210/`에 보존하며 S7-L13의 실행 산출물은 덮지 않는다. 커밋/push·다른 묶음·FE 연결은 수행하지 않는다.

별도 코드 대조에서 새로운 제품 결함은 발견하지 않았다. 다만 일반 페이지·개별 명령·동시에 여러 상한에 도달하는 기존 시험과 별도로 아래 세 경계를 직접 입증하는 실제 HTTP/PG 시험을 보강했다. 제품·DDL·OpenAPI·보조 검사기는 변경하지 않으며 `BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt`에만 시험3개를 추가한다.

| 규칙·요구/계약 | 추가 시험 | 직접 확인할 경계 |
| --- | --- | --- |
| API-LIST-001, BE-TX-001, REQ-READ-005, LIB019/020 | historyContextPagesKeepSnapshotAndBindStory | context 페이지별 문맥 발급과 안정된 snapshot을 분리한다. 전체3페이지·마지막 cursor·GET 무변경, 일반 조회/다른 contextStory cursor 재사용 거절, 실제 방문 뒤 cursor와 이전 문맥 무효화를 확인한다. |
| API-WRITE-001, BE-TX-003/004, LIB020/021/022 | historyReceiptKindsStayIndependent | 같은 actor·operation UUID로 visit/delete/clear를 각각 확정한다. 명령 종류별 receipt3개와 과거 appliedVersion을 구분하고 새 세대 방문 뒤 세 성공 replay가 현재 방문을 지우거나 다시 생성하지 않음을 확인한다. |
| API-WRITE-001, DB-SCHEMA-001, LIB019~022/DB-LIB-07 | historyIndependentCollectionCapacity | 강조 집합 상한이 이력 변경을 막지 않음을 확인한다. 글별 경계/clear 세대는 낮고 history collection만 상한인 경우 세 새 명령을 거절하면서 기존 성공 replay와 원본/receipt를 보존한다. |

검토 범위는 MAC 검증 전 payload 비신뢰, 독립 키·회전/미설정 실패, 현재 actor/session 결속과 가변 경계 검사 분리, actor 잠금 전후 receipt 확인, 관측 시각/처리 시각 구분, 빈 삭제·clear 전체 범위·가상0 GET, library 독립 집합, 현재 카드/Block·Mute/Hidden 차이, RR 조회와 후속 cursor, FK/제약·rollback/retry다. S7-L13의 실제 동시성·현재 응답/commit 실패·timeout/복구 시험과 S7-L11 revision 재조회도 회귀한다. 기존 FE types/Provider/store의 활성 화면·계정 수명과 서버 문맥의 차이를 다시 확인했으며 새 화면 열람이나 FE 실행은 하지 않았다. S7-L13의 보관 원본5화면 근거와 미수록 경계를 재사용한다.

실행 전에 Docker Client/Engine28.5.1·Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`·기존 고정 `postgres:17.12-bookworm` image id를 재확인했다. 현재 엔진 컨테이너/볼륨0·`BE/build/supabase-stage7` 존재 상태였다. `DOCKER_HOST`에 이 socket을 명시하고 기존 Corretto21.0.5·Wrapper8.14.3·승인 플래그로 전용 DB를 실행한다. 모든 DB/Spring/Auth·JWKS는 loopback 임시 포트·합성 자료이며 제품/시험 역할과 데이터 위치/종료 방식은 S7-L13을 유지한다. Supabase 복원/초기화·다른 context·helper/설정 변경은 없다.

`focused-01`: 위치 `BE/`, `./gradlew --no-daemon formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`, **06:10:45~06:12:54 UTC, 종료0**. 실제 HTTP/PG190개·한글 문서2개 성공·실패/오류/skip0이다. HTTP/OpenAPI2126표본·기존131개 반례 거절을 확인했다. 새 세 시험과 인접 이력/목록 회귀가 모두 통과했으며 오류 수정이나 통과를 위한 반복 실행은 없었다. 이번 보강은 순차 계약의 직접 증거이며 기존 독립 연결/실제 잠금 대기 시험의 회귀와 구분한다.

`full-01`: 위치 `BE/`, `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`, **06:13:04~06:15:45 UTC(15:13:04~15:15:45 KST), 종료0**. 추가 시험을 포함한 전체 회귀를 한 차례 실행했다. 이번 검토에는 실패한 gate나 실패 수정 후 재실행이 없으며 S7-L13의405개 결과를 이번 수치로 재사용하지 않았다.

| 검사 | 이번 결과 |
| --- | --- |
| formatCheck / check | 성공 |
| test / architectureTest | 실제 재실행70개 / 3개 성공 |
| integrationTest | 실제 전체 재실행328개 성공; Library190개 포함 |
| migrationTest / schemaCommentTest | 실제 재실행4개 / 1개 성공 |
| koreanDocCheck | 집중 실행2개 성공; 전체 실행 UP-TO-DATE·최종 입력 해시 일치 |
| JUnit 합계 | **408개·실패0·오류0·skip0** |
| bootJar | UP-TO-DATE·S7-L13 기존 해시/현재 main305개 byte 일치 |
| 실제 HTTP/OpenAPI | 2126개 표본·기존131개 반례 거절; 검사기 소스 불변 |
| 로컬 환경 guard | 정상3개·반례12개 성공 |
| supabaseTest | 이번 미실행; 복사된 과거 XML은408개에서 제외 |

`final-audit.json`은 여섯 task 각각의 입력182파일과 현재 해시 불일치0을 확인했다. 입력 목록 SHA-256은 `57d767467386a717af4040c2f4d823d390b94141be67c2ea5d402c93abca5bee`다. 최종 제품/시험/검사기/DDL160파일의 목록은 `final-source-ddl.sha256`, 목록 SHA-256은 `8319550850958d201beba64692e21500f7e69ed6fd93bb610665bad7428afd9c`다. JAR SHA-256은 `030399ffa5e51533972486469ebc7144a4ae052abf9c24dfcb8e393530d56d2a`로 S7-L13과 같으며 현재 main/packaged305개 byte가 일치한다. 제품·원본 DDL4개·V1~V4·OpenAPI·FE/Web/medium과 보조 검사기는 불변이다.

실제 최종 Library DB는 `127.0.0.1:55002` / `kostolany_integration_stage7` / PostgreSQL17.12·UTF8, Spring `127.0.0.1:50192`, 통제 Auth/JWKS `127.0.0.1:50185`였다. 실제 bind와 fixture_admin/migration/runtime 역할 분리를 확인했다. 자기 시험 컨테이너·Spring/JWKS·worker는 종료됐고 관측 포트 listener0·현재 엔진 컨테이너/볼륨0이다. `BE/build/supabase-stage7`은 존재하며 변경하지 않았다. 과거 Supabase 볼륨 보존 여부나 부재 원인을 추정하지 않고 이번 Supabase 실행/복원도 수행하지 않았다.

추가한 시험의 assertion·원본 비교·실제 HTTP 호출과 변경 범위를 다시 검토했으며 확인한 범위에서 발견한 미해결 오류는 없다. 제품 결함 수정과 검증 근거 보강을 구분한다. 실제 socket 단절·공급자/FE/기기·운영 전체의 무결함을 보장하지 않으며 S7-L13의 실제 연결 준비·FE adapter·조건부9행/6사안·측정/보존 정책 경계는 그대로다. 다음 묶음은 시작하지 않고 최종 보고 후 중단한다.

최종 정적 추적·문서 검사는 원본을 덮지 않는 `static-01/project`에서 **06:17:00~06:17:22 UTC, 종료0**이었다. 변경 문서6개의 링크1492개에서 오류0을 확인했다. 검사 이후 이 결과 문장만 추가했으며 새 링크·계약·코드 변경은 없다. `final-preservation.json`에는 누적 미커밋19파일의 해시와 HEAD를 보존하고, 이번 재검토의 직접 변경은 시험1파일·문서6파일로 한정한다.
