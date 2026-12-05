# 목록·소통·탐색·공유 — 공통 요청·응답 값

[영역 기준](../LIBRARY_COMMUNITY.md#protocol) · [DB](DATABASE.md) · [목록](API_LIBRARY.md) · [소통](API_COMMUNITY.md) · [탐색·공유](API_DISCOVERY_SHARING.md)

<a id="types"></a>

## 타입·필수·생략 규약

아래 표기 `field:type`는 필수/non-null, `field:type?`는 **필수이지만 null 허용**, `field?:type`만 생략 가능이다. UUID는 정규 소문자 UUID v4, V는0..9007199254740991 JSON integer, Time은UTC ISO8601 밀리초 Z, Text는유효Unicode string, Hash는64자리소문자hex다. 저장 version은1이상, 무행 가상 version0. safe정수 초과 집계는503 COUNT_UNAVAILABLE로 처리하고 반올림하지 않는다. 모든배열은null금지·null원소금지, ID집합은중복금지다. Nullable 응답필드는생략하지않는다. 요청null은해당필드에서명시한경우만허용한다.

Path의 `{listId,storyId,responseId,scopeId,highlightId,topicId,curationId,identityId,targetId,operationId}`는 모두 필수 UUID다. kind는 해당 API의 enum이다. query 배열은 하나의 key에 쉼표로 구분한 UUID를 넣으며 빈 원소/중복/100개 초과/중복 query key를400으로 거절한다.

GET body 없음. Path와query의타입도각API표에기록한다. query생략은명시기본, 문자열`null`/빈cursor는400이다. 요청 JSON의알수없는필드/중복key는400, query의중복single-value key도400이다. 오류메시지는분기키가아니며FE는code/fieldErrors/retry를소비한다.

<a id="delete-transport"></a>

**2026-12-05 서비스5 전체 재검토 — DELETE 전송:** LIB-006/009/018/021·COM-016은 JSON body 없이 각 API에 명시한 헤더로 명령을 전달한다. operationId는 `Idempotency-Key`, 나머지 버전/대상 경계는 해당 `X-Expected-*`·`X-Item-Incarnation`·`X-Library-Scope-Id`다. 숫자 헤더는 정규 십진 문자열을 안전 정수로 파싱한다(부호·소수·지수·앞자리0·상한 초과 거절, 값0은 허용 범위에서만 사용). UUID는 기존 공통 검증을 적용한다. 중복·빈 헤더와 body는400이다. LIB-009의 scope 헤더 생략만 정규 명령의 scopeId=null로 정규화하고 Undo 없는 제거를 뜻한다. 명시한 문자열 `null`은 허용하지 않는다. 예시 JSON은 파싱 후 헤더 값의 표기이며 전송 body가 아니다. path 대상·헤더에서 얻은 정규 명령을 기존 fingerprint에 함께 결속하므로 재시도·CAS·Undo·소유권 의미는 바뀌지 않는다. 기존 AST-006의 If-Match 계약은 그대로 유지한다.

이유: 고정한 [OpenAPI 3.0.4 Operation Object](https://spec.openapis.org/oas/v3.0.4.html#operation-object)는 DELETE requestBody를 소비 도구가 무시하도록 규정한다(2026-12-05 확인). POST 명령 endpoint로 바꾸거나 OAS 버전을 올리는 대안보다 기존 method/path/API ID를 보존하는 scalar header 전송을 택했다. 실제 클라이언트·서버·프록시의 헤더 전달/중복 거절·재전송 검증은 LC-E01 후속이며 정적 검사가 이를 대신하지 않는다. 다른 HTTP의 JSON body 계약은 유지한다.

| 공통 입력 | 필수·검증·의미 |
| --- | --- |
| operationId:UUID | 모든변경필수. 최초전송고정, 같은ID/변경payload409. 조회POST에는없음 |
| expectedVersion:V | 해당API의변경단위CAS. 무행최초0, 후속은조회한실제값. 다른이름의expected필드는API표에기술 |
| PageQuery | cursor?:Text(1..2048ASCII), limit?:integer(1..100,기본20). 기본값도cursor문맥에결속 |
| scopeId:UUID | 기존FE작업수명에결속. body세션ID를권한으로받지않고검증JWT session_id와scope원본비교 |
| Hero | 기존 콘텐츠 [Hero](../CONTENT_ASSETS/API.md)의 null 또는 bundle/asset/illustration 판별 객체를 그대로 사용한다. 속성 이름·variant는 기존 정의를 변경하지 않는다 |
| Passage | storyId:UUID, contentVersion:Text(1..96), start:integer>=0, end:integer>start, text:Text. 원문UTF-16부분문자열/선택가능경계와정확일치. 빈선택·단독surrogate·정책본문거절 |
| Target | kind와id필수. 종류별허용enum은각API. writer/publication/topic/list/story/response를문자열이름으로추측하지않음 |

<a id="dto"></a>

## 응답 DTO 필드

다음은 **전 필드**다. 배열 내부요소도명시타입을따른다. writerID는AppUser, publicName/profile사진은account원본이며Auth이메일/토큰/신고details를공개DTO에포함하지않는다. 참조 사진은 AST-004의 publicProfile/story 문맥으로 조회한다. avatarBundleKey는 검증 배포 manifest의 정적 키(최대256 ASCII)다. asset 사진이 있으면 bundle 키는 null로 투영한다. key는 URL/파일 경로가 아니며 앱의 임의 URL 다운로드를 허용하지 않는다.

| DTO | 필드·타입·의미 |
| --- | --- |
| IdentityRef | kind:writer/publication, id:UUID, name:Text, handle:Text?, photoAssetId:UUID?, avatarBundleKey:Text?, verified:boolean; verified는 공개 표시값이며 멤버십 권한이 아니다. 미선택사진/null handle은정상 |
| Topic | id:UUID, name:Text, catalogPosition:integer>=0, version:V |
| ReferenceCounts | claps:V?, roots:V?, evidenceRef:Text; 보관 글의 표시 숫자이며 실제 관계 수가 아니다 |
| ReferenceIdentity | followers:Text?, followingCount:V?, memberSince:Text?, friendSince:Text?, friend:boolean?, evidenceRef:Text; 보관 공개 신원 표시이며 실제 회원 자격/관계가 아니다 |
| ReferenceList | publishedLabel:Text, capturedStoryCount:V, baselineSaves:V, baselineClaps:V, evidenceRef:Text; 보관 캡처 표시와 누락 안내 근거이며 없는 글/사람을 생성하지 않는다 |
| ReferenceTopic | followers:Text?, storyCount:Text?, evidenceRef:Text; 기존 토픽 표시 문자열 |
| StoryCard | id:UUID, kind:written/reference/leveled, title:Text, subtitle:Text, sourceName:Text, author:IdentityRef(writer), publication:IdentityRef(publication)?, memberOnly:boolean, visibility:public/unlisted, publishedAt:Time?, publishedLabel:Text?, readingMinutes:integer>=1, contentVersion:Text, hero:Hero?, claps:V, rootResponses:V, referenceDisplay:ReferenceCounts?, bookmarked:boolean, viewed:boolean. Hero는[콘텐츠 DTO](../CONTENT_ASSETS/API.md#dto)의동일타입. guest bookmark/viewed=false |
| List | id:UUID, owner:IdentityRef, kind:reading/custom, name:Text, description:Text, visibility:public/private, version:V, metadataVersion:V, compositionVersion:V, publicEpoch:V, itemCount:V, updatedAt:Time, canManage:boolean, saved:boolean, savedVersion:V, saveCount:V, referenceDisplay:ReferenceList?. itemCount는 view=public에서 표시 가능한 항목 수, view=library인 소유자에게는 unavailable을 포함한 구성수다. public의 Unlisted는 해당 글 저자에게만 표시한다 |
| ListMembership | listId:UUID, compositionVersion:V, incarnation:UUID?, itemVersion:V; 부재는incarnation=null/itemVersion=0. 없는항목에도list compositionVersion필수 |
| ListItem | storyId:UUID, incarnation:UUID, position:integer>=0, note:Text?, version:V, story:StoryCard?, availability:available/unavailable. unavailable은story=null;소유자자신의메모는허용,방문자에게불가글항목/메모는제외 |
| MembershipSummary | storyId:UUID, bookmarked:boolean, inReadingList:boolean, memberships:ListMembership[];모든활성소유목록의해당글소속. 페이지일부union아님 |
| Highlight | id:UUID, passage:Passage, title:Text, authorName:Text, createdAt:Time, version:V, canOpen:boolean. 제목/작가/quote는저장snapshot |
| HistoryEntry | storyId:UUID, visitedAt:Time, viewed:boolean(항상true), boundaryVersion:V, story:StoryCard?, availability:available/unavailable |
| VisitContext | token:Text(<=2048ASCII), storyId:UUID, observedAt:Time, clearGeneration:V, storyBoundaryVersion:V. 서명검사전payload신뢰금지 |
| Scope | id:UUID, state:active/ended, version:V. 다른Auth세션에는404 |
| Relationship | target:Target(writer/publication/topic), active:boolean, emailEnabled:boolean, version:V. emailEnabled=true는활성writer만. 무행inactive/version0 |
| ModerationEntry | target:Target(writer/publication/story), active:boolean, version:V, hideOperationId:UUID?, scopeId:UUID?;마지막두필드는hiddenStories만,다른종류null |
| Clap | target:Target(story/list), mine:integer0..50, total:V, version:V. guest mine/version0, total은실제기여. 보관숫자는별도ReferenceCounts |
| Discussion | id:UUID?, target:Target(story/list), owner:IdentityRef, state:open/closed/hidden, version:V, responsesVersion:V, rootCount:V, referenceMissingRootCount:V, canWrite:boolean, canManage:boolean. hidden이면rootCount/reference표시0;관리조회는별도 |
| Response | id:UUID, discussionId:UUID, parentId:UUID?, author:IdentityRef(writer), body:Text?, quote:Passage?, deleted:boolean, hidden:boolean, createdAt:Time, editedAt:Time?, dateLabel:Text?, relevance:integer, excerptOnly:boolean, referenceClaps:V?, version:V, reaction:ResponseReaction, childCount:V, canReply:boolean, canEdit:boolean, canDelete:boolean. deleted면body/quote=null·author유지,반응total0/activefalse. childCount는현재표시가능한직접자식 |
| ResponseReaction | active:boolean, total:V, version:V. 본인반응행version이며Response.version과구분 |
| ResponseContext | response:Response, target:Target(story/list), ancestorIds:UUID[];root부터직접부모까지,현재표시경계검사. 긴조상체인이응답크기초과면413 CONTEXT_TOO_LARGE,일부만정상으로반환금지 |
| ReportResult | id:UUID, operationId:UUID, state:accepted, blockedWriterId:UUID?, createdAt:Time. 당시접수결과이며현재Block상태/운영심사완료아님 |
| Recommendation | target:Target(writer/publication/topic), name:Text, bio:Text?, photoAssetId:UUID?, avatarBundleKey:Text?, relationship:Relationship, referenceDisplay:ReferenceIdentity 또는 ReferenceTopic 또는 null |
| PublicIdentity | identity:IdentityRef, bio:Text, about:Text[], website:Text?, pronouns:Text[], membership:PublicMembership?, followers:V, following:V, pinnedStoryIds:UUID[], referenceDisplay:ReferenceIdentity?, canReadStories:boolean, canReadLists:boolean. Publication pronouns=[]·membership=null |
| PublicMembership | member:boolean, friend:boolean, memberSince:Text?, friendSince:Text?;표시 날짜는 YYYY-MM이고 검증 원본에 날짜가 없으면 null이다. writer는 Free도 non-null 객체이며 port 실패는503이다. 검증된 membership public port만 사용한다. auth가입일로추정금지 |
| TopicDetail | topic:Topic, storyCount:V, followerCount:V, related:Topic[], curationIds:UUID[], referenceDisplay:ReferenceTopic?;related현재자기토픽union 후catalogPosition순 |
| Curation | id:UUID, title:Text, curator:IdentityRef, listId:UUID, previewStories:StoryCard[];배치순서와목록순서분리 |
| Explore | topics:Topic[], trending:StoryCard[], staffPicks:StoryCard[], recommended:StoryCard[], writers:Recommendation[], publications:Recommendation[], more:ExploreMore;미조회실패는전체503,빈배열과구분 |
| ExploreMore | recommendations:boolean, publications:boolean, topics:boolean; 해당 요약 밖 현재 허용 항목 존재 여부. recommendations/publications는 DIS-008, topics는 DIS-004로 연결하며 글 섹션의 새 더보기 UI는 도입하지 않는다 |
| ShareAddress | target:Target(story/writer/publication/topic/list), url:Text, title:Text, text:Text, card:ShareCardData, passage:Passage? |
| ShareCardData | title:Text, subtitle:Text, authorName:Text, photoAssetId:UUID?, readingMinutes:integer?, avatarBundleKey:Text?, bodyImagesIncluded:boolean(항상false). 색상/캡처bytes는없음 |
| FriendGrant | id:UUID, storyId:UUID, url:Text, issuedAt:Time;token은URL안에만있고로그금지 |
| FriendGrantResult | operationId:UUID, replayed:boolean, grantId:UUID, current:Current<FriendGrant>. 현재 접근 불가면 unavailable/id만 반환하며 과거 URL을 복구 응답에 노출하지 않는다 |
| ResolvedLink | target:Target(story/writer/publication/topic/list), friendLinkToken:Text?, passage:Passage?, destination:story/identity/topic/list;본문공통조회에서다시접근검사. token을navigation params나analytics에저장금지 |

검색결과는`kind`별단일DTO배열: stories=StoryCard,people/publications=PublicIdentity,topics=Topic,lists=List. 서로다른종류를무표식혼합하지않는다. 공개 응답의 canX/read flags는 현재 query 판정이며 영구 권한이 아니다.

댓글 표시는 먼저 responseVisibility의 개별 숨김·소유자 Block 하위 필터를 적용한다. 남은 행에서 직접 자식 후보는 `!child.deleted || 그 child에 직접 자식이 존재` 조건이다. 삭제 행은 이 후보가0이면 생략한다. 이는 전체 하위 트리에 살아 있는 자식이 있는지를 재귀적으로 축약하는 새 규칙과 다르다. childCount는 이 직접 후보 수다. rootCount는 미삭제 root만, Page.total은 표시 root 행 수(삭제 자리 포함)로 구분한다. Reference 미수록 수는 별도다.

<a id="envelopes"></a>

## 목록·명령 결과

`Page<T>` = `{items:T[],nextCursor:Text?,snapshot:Hash,total:V?,showTotal:boolean}`. total은같은조건의page분할전수,계산하지않는조회는null/showTotal=false. count만으로부재항목을생성하지않는다. 추가메타(version/clearGeneration등)는API별로명시한다. limit/정렬 변경은기존cursor와혼용금지.

**통합 과정의 결과 값 객체 명시 — 2026-12-05:** 기존 API별 정상 예시·버전 설명·LIB 원본 관계에 흩어져 있던 필드를 아래처럼 명시한다. 새 사용자 행동이나 추가 저장 원본은 없다.

| 값 객체 | 필수 필드 |
| --- | --- |
| ItemChange | version:V>=1, listId:UUID, compositionVersion:V>=1, item:ListItem?, removalId:UUID? |
| OrderChange | version:V>=1, compositionVersion:V>=1, storyIds:UUID[] |
| SavedState | listId:UUID, saved:boolean, version:V>=1, publicEpoch:V>=1? |
| CollectionChange&lt;T&gt; | version:V, item:T?; 제거 후 item=null이며 집합 버전은 유지 |
| ViewedState | storyId:UUID, viewed:boolean, boundaryVersion:V |
| HistoryChange | version:V>=1, clearGeneration:V, storyId:UUID?, boundaryVersion:V?, entry:HistoryEntry?; 전체 삭제는 마지막 세 필드 null |

이영역의 `Mutation<T>` = `{operationId:UUID,appliedVersion:V,replayed:boolean,current:Current<T>}`. `Current<T>`는 `{status:"available",value:T}` 또는 `{status:"deleted"|"unavailable",id:UUID}`의판별union이다. deleted는본인자원삭제확인,unavailable은현재본문공개금지다. 당시승인버전은항상1이상,현재available의version은같은버전단위일때만appliedVersion과비교한다. API별로결과T/버전단위를명시한다. 당시원문echo를저장하지않으므로current가후속상태일수있다. **ACCOUNT의non-null snapshot Current를이영역의삭제자원에그대로강제하지않는확장**이며계정응답형은변경하지않는다. 정상반환상태는변경200(새생성201을섞지않음),조회200이다.

추가결과형: `ItemChange={version:V,listId:UUID,compositionVersion:V,item:ListItem?,removalId:UUID?}`(version=list전체), `CollectionChange<T>={version:V,item:T?}`(강조집합), `HistoryChange={version:V,clearGeneration:V,storyId:UUID?,boundaryVersion:V?,entry:HistoryEntry?}`(이력집합), `OrderChange={version:V,compositionVersion:V,storyIds:UUID[]}`(목록전체). nullitem은제거상태이며원문unavailable은별도availability다. 삭제/전송후권한철회시Current판별로content를은닉한다.

<a id="errors"></a>

## 오류·취소·재진입

오류는최상위`code/message/requestId/fieldErrors/retry`필수. fieldErrors는`{path,code,message}`배열, JSON Pointer. retry는기존none/sameOperation/reload/reauthenticate/later/checkOperation. 각API에실패입력과완전한실패JSON을제공한다. 아래공통오류는모든API에추가적용한다.

| HTTP/code | 효과와FE처리 |
| --- | --- |
| 400 VALIDATION_FAILED/INVALID_CURSOR | 입력유지·필드수정;cursor오류는첫페이지재조회 |
| 401 AUTH_REQUIRED/INVALID_SESSION | 인증확인.기존계정명령을새계정bearer로자동재전송금지 |
| 403 ACTION_NOT_ALLOWED | 접근가능대상에서해당행동권한없음. 로그인/멤버십등API별기존안내 |
| 404 RESOURCE_UNAVAILABLE | private/타인개인자원/삭제/차단의상세존재은닉.캐시내용제거·복귀 |
| 409 VERSION_CONFLICT/OPERATION_CONFLICT | DB변경없음;전자는입력보존+재조회/재확정,후자는동일키변경payload버그수정 |
| 409 COLLECTION_CHANGED | 페이지/순열혼합금지.초안보존하고첫페이지부터동일snapshot재수집 |
| 409 VERSION_EXHAUSTED | 안전정수소진.자동재시도없음·운영진단 |
| 413 PAYLOAD_TOO_LARGE/CONTEXT_TOO_LARGE | 자르지말고명시오류.입력/기존목록보존 |
| 429 RATE_LIMITED | Retry-After 이후제한재시도.요청제한은기존계정budget포함 |
| 500 INTERNAL_ERROR / 503 WRITE_RETRY_REQUIRED | 실패/commit후유실분리.변경은원래operation으로확인,새ID자동실행금지 |
| 503 FILTER_UNAVAILABLE/COUNT_UNAVAILABLE | 개인필터/집계를누락한정상결과로fallback하지않음 |

조회취소는FE응답적용만취소하고DB부작용없다. 변경은확인전Cancel/폼닫기=미제출,전송후Close/OS뒤로가기/네트워크timeout=rollback증거아님. 재진입은확정값재조회;결과불명명령은같은ID/동일payload확인. A→B→A·같은대상재진입도Auth session_id/FErevision/요청세대로늦은응답차단한다. 실패초안은해당화면/계정수명에만유지하며앱재실행영속writequeue를신설하지않는다. 중복성공토스트·계수증가금지. 서버전체TX실패와실제OS외부효과는별도다.


### 표시 메타데이터와 실제 집계

모든 reference 객체는 원본이 없으면 null이며 내부 nullable 필드는 빠짐없이 null로 투영한다. 실제 claps/rootResponses/saveCount/followers는 검증된 관계의 값이다. FE 재현의 보관 숫자는 reference와 명확히 구분한다. 박수의 재현 표시값은 baselineClaps(글은 reference.claps)+현재 실제 기여 합계이며, resetMine은 실제 본인 기여만 제거한다. 목록 저장 표시는 baselineSaves+현재 effectiveSaved 관계 수다. 누락된 글/팔로워/박수 행을 표시 숫자로 생성하지 않는다. Topic 문자열·회원 가입월 같은 label은 계산에 사용하지 않는다. reference 글의 roots와 discussion.referenceMissingRootCount는 각각 캡처 시점 전체 표시와 미수록 차이로 import에서 검증하며 동일 숫자를 두 번 더하지 않는다.

보관 avatar 키는 IdentityRef·Recommendation·ShareCardData의 avatarBundleKey에만 투영하며, referenceDisplay의 다른 숫자/회원 label과 분리한다. topic 추천은 사진/bio=null이며 ReferenceTopic을 사용한다. 목록 소유자/글/응답의 이름·실제 사진은 항상 account 공개 query 원본이다. 저장한 Highlight의 제목·작가 snapshot은 예외다. 초안·본문의 기존 ReferenceDisplay(작가 소개 등)와 이 문서의 반응 표시용 ReferenceCounts는 별도 타입이며 필드를 섞지 않는다.


### 실패·재확정 판정표

| 대상 | 조건과 HTTP/code | 상태·FE 처리 |
| --- | --- | --- |
| 목록 | 이름 충돌409 LIST_NAME_CONFLICT, reading 관리403 PROTECTED_READING_LIST, 구성 변경409 COMPOSITION_CHANGED, 항목 incarnation 변경409 ITEM_CHANGED, 공개 epoch 변경409 PUBLIC_SCOPE_CHANGED | DB 무변경, 해당 입력/순열 보존·현재값 재조회. 최신 버전만 붙여 자동 덮어쓰기 금지 |
| Undo | scope 종결409 SCOPE_ENDED, 제거/숨김 근거 무효409 UNDO_INVALIDATED, 다른 actor/session404 RESOURCE_UNAVAILABLE | 현재 소속·숨김 상태 유지. 이미 복구한 제거에 다른 operation으로 접근해도 재삽입하지 않고 원래 복구 근거와 현재 상태만 조회한다 |
| 선택·이력 | 본문/범위 불일치409 PASSAGE_CHANGED, 형식400 VALIDATION_FAILED, 삭제/방문 경계 변경409 HISTORY_BOUNDARY_CHANGED | 원문 재조회·선택 재확인. 이력 충돌은 읽기 화면을 닫지 않고 기록 실패/현재 이력을 알린다. 같은 명령을 새 token으로 자동 재포장하지 않는다 |
| 관계 | 자기 팔로우403 SELF_FOLLOW_NOT_ALLOWED, 자기 차단403 SELF_BLOCK_NOT_ALLOWED, 이메일에 활성 Follow 없음409 FOLLOW_REQUIRED | 기존 관계 보존. 다른 값으로 자동 전환하지 않음 |
| 토론 | 닫힘/삭제된 부모/개별 숨김409 RESPONSE_NOT_WRITABLE, 삭제된 대상 관리409 RESPONSE_REMOVED, 타인 편집/관리403 ACTION_NOT_ALLOWED | 입력 보존·현재 토론 재조회. 전체 closed/hidden의 delete/react 예외는 접근 표 적용 |
| 반응 | 내 박수50에서 추가409 CLAP_LIMIT_REACHED, 자기 응답 반응403 SELF_REACTION_NOT_ALLOWED | 추가 효과 없음·원래 기여 유지 |
| 공유 | private 목록403 SHARING_NOT_ALLOWED, Friend 자격403 FRIEND_LINK_NOT_ALLOWED, 비회원용 글409 USE_GENERAL_LINK, 잘못된 주소400 INVALID_SHARE_URL, 무효 token404 SHARE_TARGET_UNAVAILABLE | 일반 링크 또는 기존 멤버십 안내만 사용. 새 paywall/상품/무료 횟수 추가 없음 |
| 구성·의존 | origin 미설정503 SHARE_ORIGIN_NOT_CONFIGURED, 공개 회원 port 실패503 MEMBERSHIP_UNAVAILABLE, query/filter/count 실패503 | 빈/Free/가짜 URL로 성공 처리하지 않는다. 실제 설정과 후속 영역 연동 확인 |

정상 예시는 API마다 독립된 초기 상태이며 호출 로그가 아니다. 목록 항목 예시는 생성v1→추가v2→제거v3→Undo v4를 사용하고, 메모 변경은 구성 version을 올리지 않는다. 단건의 version이 다르다는 이유로 전체 목록 snapshot을 임의로 최신이라고 적용하지 않는다.

**LC-H01 영역4 대조(2026-12-04):** PublicMembership 원본/시각/NULL 의미는 [현재 멤버십 투영](../MEMBERSHIP_MEDIA.md#entitlement)을 따른다. free writer의 두 flag=false/날짜null, Publication=null·장애503 유지. 날짜는 검증 이력에서 확인되는 현재 연속 구간이며 fixture/Auth 가입일로 보충하지 않는다.
