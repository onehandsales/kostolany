# 콘텐츠·카탈로그·사진/파일 — HTTP 상세 계약

[영역 기준](../CONTENT_ASSETS.md) · [DB 상세](DATABASE.md) · [기존 윤곽](../../API_OUTLINE/CONTENT_ASSETS.md)

17 개 기존 API 후보의 상세 초안이다. 실제 endpoint·최종 OpenAPI 구현을 뜻하지 않는다. 아래 모든 API 에는 영역 기준 §2 의 인증·요청 형식·크기·멱등·세션 결속·재시도·현재 권한을 적용한다. 같은 계약을 endpoint 마다 다른 의미로 복사하지 않는다. 성공 JSON 의 ID/시각/본문은 설명용 예제이며 운영 계정/실제 결과가 아니다.

<a id="dto"></a>

## 1. 공통 DTO

`UUID`는 36 자 UUID v4 문자열, `Version`은 JSON 안전 정수, `UTC`는 밀리초 ISO8601 Z 문자열이다. nullable 표기가 없으면 non-null 이며 필드 제한은 DB/문서 표와 같다. 응답 필드는 별도 선택 표기가 없으면 항상 반환한다. null·빈 배열·빈 문자열은 다른 값이다. 요청의 authorId/userId 로 인증된 행위자를 대체할 수 없다.

<a id="dto-document"></a>

### EditorDocument / PublishOptions

| 필드 | 타입·필수/null | 검증·의미 |
| --- | --- | --- |
| schemaVersion | integer·필수 | 정확히 3 이며 DB 포맷 버전이다. |
| version | Version·필수 | 0 이상 편집 version 이며 storedVersion 과 다르다. |
| title, body | string·필수 | 원문 보존,10,000/500,000 UTF-16 상한. LF 줄바꿈·NUL/단독 surrogate 금지. |
| blocks | BlockKind[]·필수 | body 의 LF 분리 줄 수와 일치한다. paragraph/heading/subheading/quote/pullquote/bullet/numbered/divider/code 만허용한다. |
| marks | Mark[]·필수 | `{kind:'bold'\|'italic',start,end}` 또는`{kind:'link',start,end,url}`. link 만 url 필수,나머지는생략. 범위 0<=start<end<=body.length·surrogate 경계·안전 http/https 링크. |
| images | EditorImage[]·필수 | `{id,offset,assetId,source,description,credit,width,height}` 전부 필수. id 는문서 내 unique ASCII64 자,assetId UUID,source camera/library/unsplash,offset 은 UTF-16 정수. U+FFFC 개수/위치와 1:1·줄시작·뒤 LF. 치수는 준비 결과와 같은 양의 정수. |
| mentions | Mention[]·필수 | `{start,end,target:{id,name,handle}}` 전부 필수. id UUID 작가, name1..256/handle1..256codepoint,body.slice(start,end)=name. 현재 프로필 이름과 동일해야 한다는 조건은 없다. |
| publishing.topicIds | UUID[]·필수 | 순서있는 0..5 선택,중복없음·현재유효토픽. null 불가. |
| publishing.publicationId | UUID 또는 null·필수 | null 은 Publication 미지정이다. |
| publishing.unlisted | boolean·필수 | false=public,true=unlisted 다. |

서버는 이미지 source·치수·credit 을 해당 asset 의 확인값과 대조한다. 불일치는 400 INVALID_ASSET_METADATA 이며 입력을 조용히 바꿔 성공 echo 로 반환하지 않는다. description 은 선택 당시 설명 snapshot 을 한도 안에서 보존한다. trusted reference 의 bundle 이미지는 사용자 쓰기 DTO 에 들어오지 않는다. 새 멘션의 name/handle 은 현재 공개 프로필과, 기존 멘션은 현재 프로필 또는 이전 저장 문서의 같은 target·name·handle snapshot 과 대조한다. 위치가 이동한 기존 멘션도 허용하되 임의의 다른 계정 이름을 신뢰하지 않는다. 조회 후 이름이 바뀐 새 멘션은 400 MENTION_TARGET_CHANGED 로 입력을 보존하고 후보를 다시 선택한다.

### 응답 값 객체

스토리 표시 계약의 세부는 [보관 표현](../CONTENT_ASSETS.md#document)을 따른다. Hero는 `{kind:'asset',assetId,description,caption}` 또는 `{kind:'bundle',bundleKey,description,caption}` 또는 `{kind:'illustration',variant:'city'|'coins',description,caption}`이다. ReferenceDisplay는 `{authorFollowers:string|null,authorFollowing:string|null,authorBio:string|null,avatarBundleKey:string|null}`이며 실제 집계/사진 원본과 다르다. 각 label은256 codepoint, bio4096, bundleKey256 ASCII, 설명/캡션4096 codepoint다. Hero의 asset은 본문과 같은 접근·참조 검증을 받는다.

| 이름 | 필수 필드·타입·NULL 의미 |
| --- | --- |
| TopicSummary | id:UUID,name:string,referenceFollowers:string\|null. referenceFollowers 는표시 참고값이며 실제 숫자 집계 아님 |
| PublicationSummary | id:UUID,name:string,avatarBundleKey:string\|null |
| AuthorSummary | id:UUID,name:string,handle:string\|null,photoAssetId:UUID\|null. 현재 profile 투영 |
| EditableDraft | state:'editable',draftId:UUID,ownerId:UUID,storedVersion:Version>=1,document:EditorDocument,publishing:PublishOptions,createdAt:UTC,updatedAt:UTC |
| PublishedDraft | state:'published',draftId:UUID,ownerId:UUID,storedVersion:Version>=2,storyId:UUID,revisionId:UUID,publishedAt:UTC. document/publishing 미반환 |
| DraftState | EditableDraft 또는 PublishedDraft 의 판별 union |
| DraftSummary | draftId:UUID,title:string,preview:string,storedVersion:Version,documentVersion:Version,updatedAt:UTC. preview 는 body 의사진 placeholder 제거 후 첫 160 codepoint,원문아님 |
| SelectionDocument | contentVersion:string<=96,text:string,blocks:{text:string,selectable:boolean,start:integer,end:integer}[]. 범위/연결은 영역 기준 §3 |
| StoryBody | kind:'written',document:EditorDocument 또는 kind:'reference',blocks:ReferenceBlock[] 또는 kind:'leveled',facts:string[],interpretation:string[] |
| ReferenceBlock | text:{kind:'text',text,bold:boolean,highlight:string\|null}; divider/missing:{kind}; image:{kind:'image',assetId:UUID\|null,bundleKey:string\|null,description,caption,width:integer,height:integer}. image 는 assetId/bundleKey XOR 이며양수치수 |
| Story | id:UUID,revisionId:UUID,kind:written/reference/leveled,title:string,subtitle:string,sourceName:string,contentVersion:string,hero:Hero\|null,bodyCoverage:complete/captured/summaryOnly,referenceDisplay:ReferenceDisplay\|null,author:AuthorSummary,publication:PublicationSummary\|null,visibility:public/unlisted,memberOnly:boolean,publishedAt:UTC\|null,publishedLabel:string\|null,readingMinutes:integer>=1,topics:TopicSummary[],body:StoryBody,selection:SelectionDocument\|null,availableLevels:Level[],capabilities:{personalPassage:boolean}. 정책 원칙 글은 personalPassage=false |
| PublishResult | operationId:UUID,receiptId:UUID,draftId:UUID,storyId:UUID,revisionId:UUID,ownerId:UUID,publishedAt:UTC,sourceStoredVersion:Version,terminalStoredVersion:Version,document:EditorDocument,publishing:PublishOptions,replayed:boolean. immutable 결과본문은 revision 에서읽음 |
| AssetMetadata | assetId:UUID,version:Version,state:'ready',purpose:editor/profile,origin:camera/library/unsplash,width:integer,height:integer,mimeType:string\|null,byteSize:integer\|null,sha256:string64hex\|null,description:string,credit:string,attribution:{photographerName,photographerUrl,providerName,providerUrl}\|null. 외부 미측정 bytes/hash/MIME 은 null,attribution 은 Unsplash 필수 |
| Preparation | preparationId:UUID,operationId:UUID,confirmationOperationId:UUID\|null,assetId:UUID,purpose:editor/profile,state:awaiting_upload/verifying/ready/failed,version:Version,assetAvailability:pending/available/unavailable,asset:AssetMetadata\|null,errorCode:string\|null,retryAt:UTC\|null,protection:active/transferred/released/expired,deadlineAt:UTC,protectionExpiresAt:UTC. 두 기한은 조회/replay로 연장하지 않으며 만료 시각을 클라이언트가 변경할 수 없다. 준비 성공 이력 state 와 현재 파일 가용성을 분리한다. available 일 때만 asset 필수이며 pending/unavailable 이면 null 이다. |
| UploadCapability | adapter:'supabaseSignedUpload',bucket:string,path:string,token:string,expiresAt:UTC,upsert:false. SDK uploadToSignedUrl(path,token,bytes)를 사용하는 일시 capability 다. transport HTTP method/URL 은 선택 SDK 가 관리하며 앱 API 가 추측해 확정하지 않는다. |
| Hold | holdId:UUID,editingSessionId:UUID,purpose:editor/profile,state:active/released/expired,version:Version,assetIds:UUID[],expiresAt:UTC,updatedAt:UTC. active 승인 PUT+30일이며 terminal에서도 마지막 기한을 반환한다. terminal의 assetIds는[]이다. 기기 복구 자료와 함께 적용하는 기술 임대다 |
| Page<T> | items:T[],nextCursor:string\|null. 끝/빈값모두 nextCursor=null |

**통합 전송 경계 — 2026-12-05:** CNT-001은 위 Story에 조건부 `readerContext?:string1..4096 ASCII`를 더한 StoryRead로 직렬화할 수 있다. [측정 계약](../NOTIFICATIONS_STATS/ANALYTICS.md#measurement)의 NS-U02/03 활성 조건을 만족할 때만 제공하며, 토큰 발급은 읽기 인정이 아니다. 이 일시 capability는 Story 원본·ContentPackage·본문 hash·오프라인 사본에 포함하지 않는다. Story를 재사용하는 다른 DTO에 추적 토큰을 확산하지 않는다.

Reference text 는 각 50,000 UTF-16·본문 총 2MiB 다. presentation은 DB-CNT-04의 허용 key/64KiB 및 Hero/ReferenceDisplay의 한도를 따른다. text 의 고정 highlight 는 해당 text 의 부분문자열이어야 한다. level 은 DB-CNT-05 한도, AuthorSummary/TopicSummary 는 원본 필드 한도를 따른다. signed capability/token 은 secret 로 취급하고 응답 전문을 로그에 남기지 않는다. Preparation 의 가용성 규칙은 awaiting_upload/verifying→pending, failed→unavailable, ready+asset.ready→available, ready+asset.deleting/deleted→unavailable 이다. personalPassage=false 면 Story.selection=null 이며 본문 자체는 그대로 읽을 수 있다.

<a id="errors"></a>

## 2. 공통 실패 JSON·상태와 FE 처리

아래 오류 예시 E-*는각 endpoint 의 실패 응답으로 참조한다. HTTPstatus 와 code/필드 오류의 범위를 endpoint 에서 추가한다. body 필드오류는 JSON Pointer,query 는`/query/q`,path 는`/path/draftId`처럼입력 위치를 명시한다.

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력값을 확인해 주세요.",
  "requestId": "10000000-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/publishing/topicIds",
      "code": "MAX_ITEMS",
      "message": "토픽은 5개까지 선택할 수 있어요."
    }
  ],
  "retry": "none"
}
```

E-VALIDATION400. 문서·선택을 보존하고 입력을 수정한 새 명령으로 제출한다. 오류 JSON 은 입력 원문을 echo 하지 않는다.

```json
{
  "code": "AUTH_REQUIRED",
  "message": "로그인이 필요해요.",
  "requestId": "10000000-0000-4000-8000-000000000002",
  "fieldErrors": [],
  "retry": "reauthenticate"
}
```

E-AUTH401. 토큰 불량은 AUTH_INVALID 다. 같은 세션의 refresh1 회 후 재시도하며 세션 교체 시 전송을 중단하고 로그인으로 안내한다. 초기화 전은 409 ACCOUNT_NOT_INITIALIZED, 확인된 사용 불가 계정은 403 ACCOUNT_UNAVAILABLE 이다.

```json
{
  "code": "RESOURCE_NOT_FOUND",
  "message": "자료를 찾을 수 없어요.",
  "requestId": "10000000-0000-4000-8000-000000000003",
  "fieldErrors": [],
  "retry": "none"
}
```

E-NOTFOUND404. 없거나 타인 소유인 private 자원은 같은 응답이다. 공개 접근 제한은 403 STORY_ACCESS_DENIED 로 구분하되 차단 관계·작성자 민감정보는 노출하지 않는다.

```json
{
  "code": "VERSION_CONFLICT",
  "message": "다른 변경이 있어요. 최신 내용을 확인해 주세요.",
  "requestId": "10000000-0000-4000-8000-000000000004",
  "fieldErrors": [],
  "retry": "reload"
}
```

E-CONFLICT409. 같은 키의 다른 입력은 OPERATION_CONFLICT(none), 낡은 본문은 DOCUMENT_VERSION_CONFLICT(reload), 종결 초안은 DRAFT_ALREADY_PUBLISHED(checkOperation), 붙일 수 없는 사진은 ASSET_NOT_ATTACHABLE(reload), 종결 hold는 released일 때 HOLD_RELEASED(none), expired일 때 HOLD_EXPIRED(reload), 사전 변경은 CATALOG_CHANGED(reload), Publication 자격 상실은 PUBLICATION_NOT_ALLOWED(reload)다. version 상한은 VERSION_EXHAUSTED(none)다. 최신 원본과 미제출 입력을 대조하며 숫자만 새로 붙여 덮어쓰지 않는다.

```json
{
  "code": "PROVIDER_UNAVAILABLE",
  "message": "사진 준비 상태를 다시 확인해 주세요.",
  "requestId": "10000000-0000-4000-8000-000000000005",
  "fieldErrors": [],
  "retry": "checkOperation"
}
```

E-PROVIDER503. 외부 형식 불량은 502 PROVIDER_RESPONSE_INVALID, 미설정은 503 PROVIDER_NOT_CONFIGURED 다. 검색 GET 은 retry=later, 접수된 준비는 checkOperation 이다. 기능 미설정을 빈 목록 성공으로 바꾸지 않는다. 500 INTERNAL_ERROR/503 WRITE_RETRY_REQUIRED 는 결과 불명일 때 sameOperation/checkOperation 을 사용한다. 429 RATE_LIMITED 는 Retry-After 정수 초와 retry=later,413 PAYLOAD_TOO_LARGE/415 UNSUPPORTED_MEDIA_TYPE 는 none 이다. DB rollback 이면 기존 저장본을 유지하지만 HTTP timeout 만으로 rollback 을 단정하지 않는다.

<a id="api-cnt-001"></a>

## API-CNT-001 — GET `/v1/stories/{storyId}`

기준 요구사항: [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-READ-003](../../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../../FUNCTIONAL_SPEC/READING.md#req-read-004) · [REQ-WRITE-007](../../FUNCTIONAL_SPEC/WRITING.md#req-write-007) · [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-SHARE-003](../../FUNCTIONAL_SPEC/SHARING.md#req-share-003) · [REQ-MEM-012](../../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-012)

REQ-READ-001/003/004·WRITE-007·MEM-012·SHARE-002/003; [READING](../../FUNCTIONAL_SPEC/READING.md),[WRITING](../../FUNCTIONAL_SPEC/WRITING.md). FE ArticleDetailScreen/ReferenceArticleView/WrittenStoryScreen 및 publishedArticle adapter. DB-CNT-03~06/08·CAT-01/03·ACC-02 read port,현재 block/FriendLink 권한 query.

입력: path storyId UUID 필수, query friendLinkToken(string 최대 4096) 선택. 생략은 일반 경로이며 문자열 'null'은 허용하지 않는다. 검증한 공유 문맥에만 사용한다. 게스트·Unlisted 직접 접근을 허용하며 memberOnly 표시로 새 paywall 을 만들지 않는다. 본문/사진 metadata 는 현재 접근권을 검사하고 사진 URL 은 AST-004 에서 발급한다. 정상 200 Story, 검색·정렬·페이지 없음. 조회 실패를 빈 본문으로 위장하지 않는다.

```json
{
  "id": "20000000-0000-4000-8000-000000000001",
  "revisionId": "21000000-0000-4000-8000-000000000001",
  "kind": "written",
  "title": "첫 글",
  "subtitle": "",
  "author": {
    "id": "30000000-0000-4000-8000-000000000001",
    "name": "작성자",
    "handle": null,
    "photoAssetId": null
  },
  "publication": null,
  "visibility": "public",
  "memberOnly": false,
  "publishedAt": "2026-12-04T01:00:00.000Z",
  "publishedLabel": null,
  "readingMinutes": 1,
  "topics": [],
  "body": {
    "kind": "written",
    "document": {
      "schemaVersion": 3,
      "version": 2,
      "title": "첫 글",
      "body": "본문",
      "blocks": [
        "paragraph"
      ],
      "marks": [],
      "images": [],
      "mentions": []
    }
  },
  "selection": {
    "contentVersion": "cv1:21000000-0000-4000-8000-000000000001:body",
    "text": "본문",
    "blocks": [
      {
        "text": "본문",
        "selectable": true,
        "start": 0,
        "end": 2
      }
    ]
  },
  "availableLevels": [],
  "capabilities": {
    "personalPassage": true
  },
  "sourceName": "작성자",
  "contentVersion": "cv1:21000000-0000-4000-8000-000000000001:body",
  "hero": null,
  "bodyCoverage": "complete",
  "referenceDisplay": null
}
```

실패 입력: UUID 가 아닌 경로→400 E-VALIDATION `/path/storyId`, 없는 글→404 E-NOTFOUND, 제한 403·토큰 401·DB 장애 503. Cancel/뒤로는 조회를 종료하고 이미 선택한 다른 글에 늦은 결과를 적용하지 않는다. 재진입/Retry 는 같은 ID 의 현재 확정값이다. GET 은 방문 이력·View/Read·개인 강조·댓글을 만들지 않는다. 수용: 세 본문 유형·missing·public/unlisted·차단·사진 문맥·정책 글의 구절 미지원(CA-AC01/05/14).

<a id="api-cnt-002"></a>

## API-CNT-002 — GET `/v1/stories/{storyId}/explanations/{level}`

기준 요구사항: [REQ-READ-002](../../FUNCTIONAL_SPEC/READING.md#req-read-002) · [REQ-READ-003](../../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../../FUNCTIONAL_SPEC/READING.md#req-read-004)

REQ-READ-002; FE useExplanation/ExplanationSection/useEntryExplanationPreference. DB-CNT-03/04/05,ACC-05 는 다음 진입 기본값의 별도 원본이다. CNT-001 과 같은 읽기 권한.

path storyId UUID 와 4 개 level enum, query revisionId UUID 는 필수다. friendLinkToken 은 CNT-001 과 같다. 본문에서 확인한 revision 과 다르면 409 CONTENT_VERSION_CHANGED(reload)다. 정상 200 필수 필드는 storyId/revisionId/level/contentVersion/paragraphs:string[]/example:string/selection:SelectionDocument 다. paragraphs 뒤 example 을 두 LF 로 연결하되 빈 example 은 블록을 추가하지 않는다. 현재 화면의 설명 선택이 계정 기본 수준을 자동 저장하지 않는다.

```json
{
  "storyId": "20000000-0000-4000-8000-000000000002",
  "revisionId": "21000000-0000-4000-8000-000000000002",
  "level": "adult",
  "contentVersion": "cv1:21000000-0000-4000-8000-000000000002:adult",
  "paragraphs": [
    "설명"
  ],
  "example": "예시",
  "selection": {
    "contentVersion": "cv1:21000000-0000-4000-8000-000000000002:adult",
    "text": "설명\n\n예시",
    "blocks": [
      {
        "text": "설명",
        "selectable": true,
        "start": 0,
        "end": 2
      },
      {
        "text": "예시",
        "selectable": true,
        "start": 4,
        "end": 6
      }
    ]
  }
}
```

실패 입력: level='child'→400 E-VALIDATION `/path/level`, 해당 수준 자료 없음→404 EXPLANATION_NOT_FOUND(none). 권한·DB 오류는 공통이다. 없는 행을 생성하거나 다른 수준으로 fallback 하지 않는다. 빠른 수준 변경의 옛 응답을 무시하고 같은 조합으로 Retry 한다. 공통 facts 는 유지하며 뒤로/재진입 시 계정 기본값과 화면의 수동 선택 우선순위를 보존한다. 페이지·쓰기 없음. CA-AC01/05/14.

<a id="api-cnt-003"></a>

## API-CNT-003 — GET `/v1/me/drafts`

기준 요구사항: [REQ-WRITE-004](../../FUNCTIONAL_SPEC/WRITING.md#req-write-004) · [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001)

REQ-WRITE-004/007; FE DraftsScreen/draftSource.list; DB-CNT-01/07. initialized 본인만. query limit integer1..100 기본 20,cursor 선택문자열 2048 이하,다른필터/owner 입력불허. 저장된 editable 만 updatedAtDESC→draftIdASC. 정상 200 Page<DraftSummary>.

```json
{
  "items": [
    {
      "draftId": "40000000-0000-4000-8000-000000000001",
      "title": "첫 글",
      "preview": "본문",
      "storedVersion": 1,
      "updatedAt": "2026-12-04T00:59:00.000Z",
      "documentVersion": 2
    }
  ],
  "nextCursor": null
}
```

빈/마지막 페이지는 200 `{"items":[],"nextCursor":null}`이다. limit=0 또는 다른 actor 의 cursor 는 400 E-VALIDATION/INVALID_CURSOR,401/503 은 공통이다. GET 으로 초안을 생성하지 않으며 Close 는 목록만 닫는다. 편집기를 떠나는 경로라면 FE flush 를 먼저 한다. 실패는 목록 Retry, 계정 변경은 결과 격리, 복귀 새로고침은 발행 종결을 제외한다. 변동 목록의 ID 중복을 제거한다(CA-AC02/12).

<a id="api-cnt-004"></a>

## API-CNT-004 — GET `/v1/me/drafts/{draftId}`

기준 요구사항: [REQ-WRITE-001](../../FUNCTIONAL_SPEC/WRITING.md#req-write-001) · [REQ-WRITE-002](../../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-004](../../FUNCTIONAL_SPEC/WRITING.md#req-write-004) · [REQ-WRITE-005](../../FUNCTIONAL_SPEC/WRITING.md#req-write-005)

REQ-WRITE-001~005/007; FE createDraftSession.reload/draftSource.read. DB-CNT-01/02/07/08. path UUID·본인권한,query 없음. 정상 200 DraftState. editable 은전체문서/옵션/저장 version,발행 종결은 결과 참조를 반환한다.

```json
{
  "state": "editable",
  "draftId": "40000000-0000-4000-8000-000000000001",
  "ownerId": "30000000-0000-4000-8000-000000000001",
  "storedVersion": 1,
  "document": {
    "schemaVersion": 3,
    "version": 2,
    "title": "첫 글",
    "body": "본문",
    "blocks": [
      "paragraph"
    ],
    "marks": [],
    "images": [],
    "mentions": []
  },
  "publishing": {
    "topicIds": [],
    "publicationId": null,
    "unlisted": false
  },
  "createdAt": "2026-12-04T00:59:00.000Z",
  "updatedAt": "2026-12-04T00:59:00.000Z"
}
```

```json
{
  "state": "published",
  "draftId": "40000000-0000-4000-8000-000000000001",
  "ownerId": "30000000-0000-4000-8000-000000000001",
  "storedVersion": 2,
  "storyId": "20000000-0000-4000-8000-000000000001",
  "revisionId": "21000000-0000-4000-8000-000000000001",
  "publishedAt": "2026-12-04T01:00:00.000Z"
}
```

타인 초안은 404 E-NOTFOUND,401/503 은 공통이다. 재개는 Undo/커서를 초기화하고 저장 문서만 복원하며 사진 접근을 새로 확인한다. 조회 실패를 새 빈 초안으로 대체하지 않는다. published 는 편집 불가와 결과 열기로 연결한다. 뒤로·Retry·늦은 응답에는 세션 규칙을 적용한다. CA-AC02/03/04.

<a id="api-cnt-005"></a>

## API-CNT-005 — PUT `/v1/me/drafts/{draftId}`

기준 요구사항: [REQ-WRITE-001](../../FUNCTIONAL_SPEC/WRITING.md#req-write-001) · [REQ-WRITE-002](../../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-WRITE-004](../../FUNCTIONAL_SPEC/WRITING.md#req-write-004) · [REQ-WRITE-005](../../FUNCTIONAL_SPEC/WRITING.md#req-write-005) · [REQ-WRITE-007](../../FUNCTIONAL_SPEC/WRITING.md#req-write-007)

REQ-WRITE-001~005/007; FE draftSource.save/createDraftSession. DB-CNT-01/02/08+DB-SYS-01,asset/catalogport. pathUUID,initialized 본인,최초 없는 ID 는 expectedStoredVersion=0. 다른 사용자의 기존 ID 는 404 이며 덮지 않는다.

필수 body 는 operationId UUID, expectedStoredVersion(0 이상), document, publishing 이다. null/생략은 허용하지 않는다. 신규 empty document 와 기본 options 는 FE 가 전송하지 않으며 직접 전송하면 400 EMPTY_NEW_DRAFT 다. 기존 저장본은 빈 내용으로 저장할 수 있다. 최초 document.version=0 도 비어 있지 않은 유효 문서면 가능하지만 이후 새 저장은 편집 version 증가를 검사한다. 새 명령은 사진의 ready/본인/purpose=editor, 토픽과 Publication 의 현재 자격을 확인한다.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000001",
  "expectedStoredVersion": 0,
  "document": {
    "schemaVersion": 3,
    "version": 2,
    "title": "첫 글",
    "body": "본문",
    "blocks": [
      "paragraph"
    ],
    "marks": [],
    "images": [],
    "mentions": []
  },
  "publishing": {
    "topicIds": [],
    "publicationId": null,
    "unlisted": false
  }
}
```

정상 200,필수 operationId/appliedStoredVersion/replayed/current. current 는 DraftState 다.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000001",
  "appliedStoredVersion": 1,
  "replayed": false,
  "current": {
    "state": "editable",
    "draftId": "40000000-0000-4000-8000-000000000001",
    "ownerId": "30000000-0000-4000-8000-000000000001",
    "storedVersion": 1,
    "document": {
      "schemaVersion": 3,
      "version": 2,
      "title": "첫 글",
      "body": "본문",
      "blocks": [
        "paragraph"
      ],
      "marks": [],
      "images": [],
      "mentions": []
    },
    "publishing": {
      "topicIds": [],
      "publicationId": null,
      "unlisted": false
    },
    "createdAt": "2026-12-04T00:59:00.000Z",
    "updatedAt": "2026-12-04T00:59:00.000Z"
  }
}
```

실패 예: body='본문'인데 blocks=[]→400 VALIDATION_FAILED 의 `/document/blocks`·LINE_COUNT 오류. 저장 경합은 409 VERSION_CONFLICT, 같은 편집 version 의 다른 내용은 409 DOCUMENT_VERSION_CONFLICT, 타인 사진은 409 ASSET_NOT_ATTACHABLE, 비활성 토픽은 400 INVALID_TOPIC, Publication 은 409 PUBLICATION_NOT_ALLOWED 다. 늦은 새 save 는 409 DRAFT_ALREADY_PUBLISHED 다. 과거 성공 명령의 replay 는 재실행 없이 published current 와 당시 적용 version 을 반환한다.

본문·옵션·토픽·참조·receipt 는 한 transaction 이며 실패하면 이전 snapshot 을 보존한다. FE 는 저장 중 후속 입력을 직렬화하고 600ms debounce, Close/Next flush 를 유지한다. 실패 시 Retry and leave / Continue editing / Discard unsaved and close 세 선택을 유지하며 마지막 선택은 저장된 초안 삭제가 아니다. 유실은 같은 ID/input 으로 확인하고 다른 기기의 변경은 입력을 보존한 뒤 재조회·재확정한다. CA-AC02/03/04/09.

<a id="api-cnt-006"></a>

## API-CNT-006 — POST `/v1/me/drafts/{draftId}/publications`

기준 요구사항: [REQ-WRITE-005](../../FUNCTIONAL_SPEC/WRITING.md#req-write-005) · [REQ-WRITE-006](../../FUNCTIONAL_SPEC/WRITING.md#req-write-006) · [REQ-WRITE-007](../../FUNCTIONAL_SPEC/WRITING.md#req-write-007)

REQ-WRITE-005/006/007; FE PublishPreview/session.publish/publishing. DB-CNT-01~08·CAT-02/03·AST 사용참조. 로그인본인만,tier 무관. path UUID. body operationId UUID,expectedStoredVersion>=1,document,publishing 전부 필수/non-null. authorName/userId 입력없음;서버 owner 와현재공개 profile 을확인한다.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000002",
  "expectedStoredVersion": 1,
  "document": {
    "schemaVersion": 3,
    "version": 2,
    "title": "첫 글",
    "body": "본문",
    "blocks": [
      "paragraph"
    ],
    "marks": [],
    "images": [],
    "mentions": []
  },
  "publishing": {
    "topicIds": [],
    "publicationId": null,
    "unlisted": false
  }
}
```

제목 trim 결과가 비어 있지 않아야 한다. 본문은 U+FFFC 제거 후 trim 한 text 또는 이미지 1 개 이상이 필요하다. 유효한 v3·0~5 토픽·현재 Publication 자격, 저장된 document/options 와의 완전 일치를 검사한다. 토픽 0 개/Publication null 은 허용하고 자동 보정 발행은 없다. 최초 성공 201, 같은 명령 확인 200 PublishResult 다.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000002",
  "receiptId": "51000000-0000-4000-8000-000000000001",
  "draftId": "40000000-0000-4000-8000-000000000001",
  "storyId": "20000000-0000-4000-8000-000000000001",
  "revisionId": "21000000-0000-4000-8000-000000000001",
  "ownerId": "30000000-0000-4000-8000-000000000001",
  "publishedAt": "2026-12-04T01:00:00.000Z",
  "sourceStoredVersion": 1,
  "terminalStoredVersion": 2,
  "document": {
    "schemaVersion": 3,
    "version": 2,
    "title": "첫 글",
    "body": "본문",
    "blocks": [
      "paragraph"
    ],
    "marks": [],
    "images": [],
    "mentions": []
  },
  "publishing": {
    "topicIds": [],
    "publicationId": null,
    "unlisted": false
  },
  "replayed": false
}
```

제목=' '은 400 E-VALIDATION 의 `/document/title`·REQUIRED 다. 저장 불일치는 409 VERSION_CONFLICT/UNSAVED_DOCUMENT, 권한/사진은 공통 409 다. 다른 명령이 이미 발행한 초안은 409 DRAFT_ALREADY_PUBLISHED 이며 본인에게만 기존 오류 객체에 existingStoryId:UUID 를 추가한다. 같은 operation 의 다른 payload 는 409 OPERATION_CONFLICT 이며 성공 결과로 취급하지 않는다.

영역 기준 §4 의 원자 발행을 적용한다. 성공 시 초안 목록에서 제외하고 같은 story 를 본문/검색/프로필에 연결한다. Unlisted 는 공개 탐색에서 제외한다. pending/uncertain 에서는 편집·닫기·새 발행을 막는다. 확정 실패는 입력 보존·수정·Retry, timeout 은 CNT-007/같은 명령으로 확인한다. 소유권·내용·옵션·operation 의 응답 불일치도 uncertain 이며 새 글을 자동 생성하지 않는다. CA-AC04/06/08.

<a id="api-cnt-007"></a>

## API-CNT-007 — GET `/v1/me/drafts/{draftId}/publications/{operationId}`

기준 요구사항: [REQ-WRITE-006](../../FUNCTIONAL_SPEC/WRITING.md#req-write-006) · [REQ-WRITE-007](../../FUNCTIONAL_SPEC/WRITING.md#req-write-007)

REQ-WRITE-006/007; FE uncertain 결과확인용 draftSourceadapter. DB-CNT-07/01/03/04. path 두 UUID·본인만. query 없음. 성공 200 `{state:'committed',result:PublishResult}` 또는`{state:'unresolved',result:null}`. committed.result 의 replayed=true. 미관찰은 rollback/미접수 증거가 아니다.

```json
{
  "state": "unresolved",
  "result": null
}
```

committed.result 는 CNT-006 성공 예시와 같고 replayed=true 다. 다른 명령으로 발행됐다면 409 DRAFT_ALREADY_PUBLISHED, 타인/없는 draft 는 404 E-NOTFOUND 다. 본인 editable 초안에서 operation 이 미관찰이면 unresolved 다. GET 은 receipt 나 queue 를 만들지 않는다. 뒤로/재진입 후에도 결과 불명은 같은 명령으로 확인하며 편집 재개 허가로 추측하지 않는다. CNT-004 의 terminal 결과와 대조한다. CA-AC04.

<a id="api-cnt-008"></a>

## API-CNT-008 — GET `/v1/publishing/topics`

기준 요구사항: [REQ-WRITE-005](../../FUNCTIONAL_SPEC/WRITING.md#req-write-005)

REQ-WRITE-005,연결 REQ-AUTH-005/DISC-003/004; FE PublishTopics·TopicProvideradapter. DB-CAT-03. 로그인회원. query q 선택 string 최대 100UTF-16(생략=''),selectedIds 반복 UUID 최대 5·중복불가(생략=[]),limit/cursor 공통. 현재선택 ID 를 별도로 반환하여 검색 결과/첫 페이지에 없다는 이유로 선택을 지우지 않는다.

q 는 NFD→U+0300..036F/공백 제거→en locale 소문자로 변환해 이름 부분일치를 찾는다. 빈 q 는 defaultRank NULLS LAST→이름 en collation→ID, nonempty 는 catalogPosition→ID 다. 초기 기본 8 개는 검증된 FE seed 이며 모든 회원의 Follow 관계를 만들지 않는다. 정상 200 필수 필드는 items:TopicSummary[], nextCursor, catalogVersion:64hex, selected:[{id:UUID,status:valid/unavailable,topic:TopicSummary|null}]이다.

```json
{
  "items": [
    {
      "id": "60000000-0000-4000-8000-000000000001",
      "name": "Music",
      "referenceFollowers": null
    }
  ],
  "nextCursor": null,
  "catalogVersion": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "selected": []
}
```

공백 q 는 200 기본 목록,0 건은 items=[]이며 selected 는 유지한다. selectedIds6 개는 400 E-VALIDATION, 사전 변경 cursor 는 409 CATALOG_CHANGED,401/503 은 공통이다. 초기/페이지 실패를 빈 성공과 구분하고 ready+선택 valid 일 때만 Save 한다. 시트 Cancel/뒤로는 임시 선택 폐기, Save 는 로컬 options 갱신 후 CNT-005 로 저장한다. GET 은 Follow/관심사를 변경하지 않는다. CA-AC06/12.

<a id="api-cnt-009"></a>

## API-CNT-009 — GET `/v1/me/publishing/publications`

기준 요구사항: [REQ-WRITE-005](../../FUNCTIONAL_SPEC/WRITING.md#req-write-005) · [REQ-WRITE-006](../../FUNCTIONAL_SPEC/WRITING.md#req-write-006)

REQ-WRITE-005/006; FE PublishPreview/publishing. DB-CAT-01/02. 로그인본인. querylimit/cursor 만. currentactive 자격+activePublication,정렬 name locale en→id,사전/자격 fingerprint 가 cursor 에포함된다. 정상 200 `{items:PublicationSummary[],nextCursor,allowNoPublication:true,catalogVersion:string64hex}`. null 을가짜 Publication 행으로 저장하지 않는다.

```json
{
  "items": [],
  "nextCursor": null,
  "allowNoPublication": true,
  "catalogVersion": "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"
}
```

잘못된 cursor 는 400 INVALID_CURSOR(E-VALIDATION 형태), 변경은 409 CATALOG_CHANGED,401/503 은 공통이다. 빈 목록도 개인 발행은 가능하다. Cancel 은 원래 options, Select 는 CNT-005 로 연결한다. 조회 뒤 자격 철회는 Save/발행에서 재검증하며 자동 null 발행을 금지한다. 실제 권한 미설정을 mock2 곳으로 채우지 않는다. CA-AC06.

<a id="api-cnt-010"></a>

## API-CNT-010 — GET `/v1/mention-candidates`

기준 요구사항: [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003)

REQ-WRITE-003; FE MentionSuggestions/editorModel/StoryEditorScreen. ACC-02 공개 query+CAT-05 mention_directory. 로그인본인. q 필수 1..100UTF-16·공백/@불가,limit/cursor 공통.빈 q 는 FE 에서조회하지 않고 입력 안내,직접빈호출은 400 QUERY_REQUIRED 다. q/`name+' '+(handle??id)`를 enlocale 소문자→마침표/하이픈 제거 후 부분일치. Explore AND/토픽 악센트 제거를 적용하지 않는다.

정렬은 mention_directory 배치 먼저, 미등록 회원은 createdAt→UUID 다. 현재 directory 의 이식 순서를 보존한다. 정상 200 은 Page<{writerId:UUID,name:string,handle:string,photoAssetId:UUID|null}>와 catalogVersion:64hex 다. handle 이 없으면 ID 문자열이며 Publication·이메일·인증 정보는 제외한다.

```json
{
  "items": [
    {
      "writerId": "30000000-0000-4000-8000-000000000002",
      "name": "Sam Lee",
      "handle": "sam.lee",
      "photoAssetId": null
    }
  ],
  "nextCursor": null,
  "catalogVersion": "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc"
}
```

q='sam lee'는 400 E-VALIDATION 의 `/query/q`다.401/503·cursor 는 공통,0 건은 빈 성공, 검색 실패는 Retry 다. 문서 위치 변경·시트 Close·계정 변경 후 옛 후보를 삽입하지 않는다. 선택은 로컬 본문/target ID 를 변경한 뒤 CNT-005 에 저장한다. 동명이인을 같은 계정으로 추정하거나 즉시 알림을 만들지 않는다. CA-AC05/06.

<a id="api-ast-001"></a>

## API-AST-001 — GET `/v1/assets/image-candidates`

기준 요구사항: [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003)

REQ-WRITE-003; FE ImagePickerSheet/imageSource.search. DB 쓰기없음,Unsplash adapter. 로그인본인. queryprovider='unsplash'필수,q 선택 string0..100UTF-16,NFC/trim,limit 기본 20 최대 30,cursor 선택 2048 이하. 빈 q→providerlist,그외 providersearch. 공급자 결과 순서 보존,page 번호를 actor/q/limit 에결속한 서명 cursor 로 감싼다. 공급자 데이터 변동 중 완전 snapshot 보장은 없고 providerID 중복은 FE 에서제거한다.

응답 200 `{items:ImageCandidate[],nextCursor}`. ImageCandidate 필수:provider,providerAssetId string<=128,previewUrl HTTPS<=4096,width/height 양수 integer,description<=4096,credit<=512,attribution 객체,selectionToken string<=8192,selectionExpiresAt UTC. 서명 token 은검색 q 가아닌실제 선택 provider 자료·actor/purpose 를결속한다.

```json
{
  "items": [
    {
      "provider": "unsplash",
      "providerAssetId": "sample-photo",
      "previewUrl": "https://images.unsplash.com/example",
      "width": 1200,
      "height": 800,
      "description": "산",
      "credit": "Example Photographer",
      "attribution": {
        "photographerName": "Example Photographer",
        "photographerUrl": "https://unsplash.com/@example?utm_source=kostolany&utm_medium=referral",
        "providerName": "Unsplash",
        "providerUrl": "https://unsplash.com/?utm_source=kostolany&utm_medium=referral"
      },
      "selectionToken": "example-only-signed-token",
      "selectionExpiresAt": "2026-12-04T01:10:00.000Z"
    }
  ],
  "nextCursor": null
}
```

예시 URL/token 은 작동 자료가 아니다. 다른 provider/임의 URL query 는 400 E-VALIDATION, 미설정 503·공급자 502/503/429 는 E-PROVIDER 다.0 건은 200 빈 Page 다. q 변경/Cancel 후 응답을 무시하고 같은 q 로 Retry 한다. 검색만으로 Asset 이나 선택 사용 event 를 만들지 않는다. CA-AC11.

<a id="api-ast-002"></a>

## API-AST-002 — POST `/v1/me/asset-preparations`

기준 요구사항: [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

REQ-WRITE-003·SOC-001·NFR-005; FE imageSource.prepare/pick·profilePhotoadapter. DB-AST-01/02. 로그인본인. body 필수 operationId UUID,purpose editor/profile,origin camera/library/unsplash. local 이면 file 객체필수 `{mimeType:string,byteSize:integer,width:integer,height:integer}`;외부이면 selectionToken string 필수. 두가지 XOR,다른필드생략. bucket/path/userId/URL 은받지않는다. DB 의 local 선언 한도 검사 후 실제 바이트는 확인 단계에서 검증한다. local 전용 선택 필드 recoveryOfAssetId:UUID는 생략하면 일반 신규 준비, null은400 E-VALIDATION이다. 타인/존재하지 않는 원본은404, 동일 소유지만 purpose/origin 불일치·미검증 원본은400 E-VALIDATION(field=recoveryOfAssetId), Unsplash와 함께 입력하면400이다. 준비 fingerprint에 포함한다. 복구의 file은 이전 검증 final의 MIME/size/치수와 같아야 하며 확인 시 실제 hash/bytes도 대조한다. 이전 ready/deleting/deleted 원본의 immutable 검증 이력을 사용하고 새 asset/key에 동일 bytes를 보존한다. 재압축/옛 key 부활은 하지 않는다. origin/description/credit은 원본 asset의 검증값을 유지하고 새 assetId/version을 반환한다. 문서의 description snapshot은 덮어쓰지 않는다.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000003",
  "purpose": "editor",
  "origin": "library",
  "file": {
    "mimeType": "image/jpeg",
    "byteSize": 120000,
    "width": 1600,
    "height": 900
  }
}
```

신규 201·replay200 `{preparation:Preparation,upload:UploadCapability|null,replayed:boolean}`. external 은 upload=null·verifying 이며 local 은 awaiting_upload 에서만 capability 를 발급한다. verifying/ready/failed 에서는 replay 도 upload=null 이다. capability 발급503에도 같은 명령으로 준비를 찾는다. deadlineAt 경과 시 failed/PREPARATION_EXPIRED 결과와 upload=null이다. 유효2시간 서명을 준비 기한 안에 발급할 수 없으면409 UPLOAD_WINDOW_CLOSED(retry=none), 기존 준비 결과 확인/새 선택을 제공한다. 같은 POST replay는 deadline/protection 기한을 연장하지 않는다.

```json
{
  "preparation": {
    "preparationId": "70000000-0000-4000-8000-000000000001",
    "operationId": "50000000-0000-4000-8000-000000000003",
    "assetId": "71000000-0000-4000-8000-000000000001",
    "purpose": "editor",
    "state": "awaiting_upload",
    "version": 1,
    "asset": null,
    "errorCode": null,
    "retryAt": null,
    "protection": "active",
    "confirmationOperationId": null,
    "assetAvailability": "pending",
    "deadlineAt": "2026-12-05T01:00:00.000Z",
    "protectionExpiresAt": "2026-12-05T01:00:00.000Z"
  },
  "upload": {
    "token": "example-only-token",
    "path": "staging/70000000-0000-4000-8000-000000000001/source",
    "expiresAt": "2026-12-04T03:00:00.000Z",
    "upsert": false,
    "adapter": "supabaseSignedUpload",
    "bucket": "private-staging"
  },
  "replayed": false
}
```

file.byteSize=0, 지원하지 않는 MIME, profile+unsplash 는 400 E-VALIDATION 이다. 만료 token 은 400 SELECTION_EXPIRED(reload), 변조 token 은 400 INVALID_SELECTION 이다. 같은 operation 의 다른 선택은 409 OPERATION_CONFLICT 다. 서버 접수 후 Cancel 은 로컬 선택을 종료하고 늦은 ready 를 새 선택에 삽입하지 않는다. 준비 ID 를 보관해 완료 후 hold 생성→명시 해제로 정리한다. 응답 유실은 같은 POST, ID 를 알면 AST-007 로 확인한다. 새 사용자 선택은 새 operation/asset 이며 진행 중 선택의 Retry 는 기존 결과부터 확인한다. CA-AC07/08/11.

복구 요청 예시(응답은 위와 같은 Preparation/UploadCapability 계약, 새 asset ID):

```json
{
  "operationId": "50000000-0000-4000-8000-000000000013",
  "purpose": "editor",
  "origin": "library",
  "recoveryOfAssetId": "71000000-0000-4000-8000-000000000001",
  "file": {
    "mimeType": "image/jpeg",
    "byteSize": 118000,
    "width": 1600,
    "height": 900
  }
}
```

확인 단계에서 복구 bytes가 다른 경우 AST-007의 HTTP200 실패 상태 예시다. HTTP 수신 성공을 복구 성공으로 처리하지 않는다.

```json
{
  "preparationId": "70000000-0000-4000-8000-000000000013",
  "operationId": "50000000-0000-4000-8000-000000000013",
  "assetId": "71000000-0000-4000-8000-000000000013",
  "purpose": "editor",
  "state": "failed",
  "version": 3,
  "asset": null,
  "errorCode": "RECOVERY_BYTES_MISMATCH",
  "retryAt": null,
  "protection": "released",
  "confirmationOperationId": "50000000-0000-4000-8000-000000000014",
  "assetAvailability": "unavailable",
  "deadlineAt": "2027-01-05T01:00:00.000Z",
  "protectionExpiresAt": "2027-01-05T01:00:00.000Z"
}
```

<a id="api-ast-003"></a>

## API-AST-003 — POST `/v1/me/asset-preparations/{preparationId}/confirmation`

기준 요구사항: [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

REQ-WRITE-003·REQ-SOC-001·NFR-005; FE 원격 사진 준비 adapter. DB-AST-02/01. path UUID·본인만. body operationId UUID 와 sha256(64 자 lowercase hex) 모두 필수다. camera/library 만 확인 명령을 받는다. unsplash 는 서버가 준비하므로 409 CONFIRMATION_NOT_REQUIRED(retry=checkOperation)이며 AST-007 로 확인한다. 최초 확인 ID 와 입력을 고정한다. 같은 ID·같은 입력은 현재 결과, 같은 ID·다른 입력은 409 OPERATION_CONFLICT, 다른 ID 는 409 CONFIRMATION_ALREADY_STARTED(retry=checkOperation)다. GET 에 최초 confirmationOperationId 를 반환하여 이미 시작된 명령을 식별한다. 이 별도 명령에서 사진 bytes 를 바꾸지 않는다.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000004",
  "sha256": "dddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddd"
}
```

정상202 Preparation(verifying), 이미 ready/failed이면200 Preparation이다. deadlineAt 이후 미확정 준비는 failed/PREPARATION_EXPIRED로 종결한다. 과거 확인 명령 replay는 이 결과를 읽으며 새로운 검증 worker를 만들지 않는다. 필드 누락/형식 불량 400 E-VALIDATION, 타인 404, 외부 503 이다. 완전한 업로드가 아직 없으면 verifying·UPLOAD_NOT_OBSERVED 로 대기하며 ready 로 추측하지 않는다. hash/decode 불일치는 failed·FILE_INVALID 이며 새 준비가 필요하다. 복구 입력이 기존 asset의 검증 hash/metadata와 다르면 failed·RECOVERY_BYTES_MISMATCH이고 원본 참조/사진을 변경하지 않는다. 복구가 일치하면 decode 보안 검증 후 재압축 없이 같은 bytes를 새 final key에 저장한다. 정상 pending 예시는 다음과 같다.

```json
{
  "preparationId": "70000000-0000-4000-8000-000000000001",
  "operationId": "50000000-0000-4000-8000-000000000003",
  "assetId": "71000000-0000-4000-8000-000000000001",
  "purpose": "editor",
  "state": "verifying",
  "version": 2,
  "asset": null,
  "errorCode": null,
  "retryAt": "2026-12-04T01:00:01.000Z",
  "protection": "active",
  "confirmationOperationId": "50000000-0000-4000-8000-000000000004",
  "assetAvailability": "pending",
  "deadlineAt": "2026-12-05T01:00:00.000Z",
  "protectionExpiresAt": "2026-12-05T01:00:00.000Z"
}
```

DB claim→외부 검증/final 쓰기→같은 token 의 DB ready 확정 순서다. ready 전에는 본문 삽입/부모 Save 성공으로 판정하지 않는다. 이탈/취소는 늦은 결과를 무시하며 서버 결과 불명은 AST-007 로 확인한다. 재확인으로 새 asset/final 객체를 만들지 않는다. CA-AC07/08.

<a id="api-ast-004"></a>

## API-AST-004 — GET `/v1/assets/{assetId}/access`

기준 요구사항: [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-MEDIA-003](../../FUNCTIONAL_SPEC/MEDIA.md#req-media-003) · [REQ-SHARE-004](../../FUNCTIONAL_SPEC/SHARING.md#req-share-004) · [NFR-005](../../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

REQ-WRITE-003·READ-001·SOC-001·MEDIA-003·SHARE-004·NFR-005; FE 사진 resolve/profile 표시/download 연계. DB-AST-01·준비/hold/문서/profile 참조 query. pathUUID;query context 필수 profile/story/draft/preparation,contextIdUUID 필수,expectedAssetVersion 선택 integer>=1,story 면 contentVersion 필수 string<=96. friendLinkToken 선택은 CNT-001 문맥검증그대로. 생략한버전은현재 ready,버전지정불일치 409 ASSET_VERSION_CHANGED.

공개 profile/story 는 guest 가능, private context 는 본인이다. 해당 참조의 실제 포함 여부를 검사한다. hold ID 를 공개 context 로 받아 권한을 우회하지 않는다. 준비된 사진의 편집 표시는 본인 preparation context 를 쓴다.200 응답은 {asset:AssetMetadata,access:{kind:signed/external,url:string,expiresAt:UTC|null}}이다. external 만 expiresAt=null 이며 공급자 영구 가용성을 보장하는 값이 아니다.

```json
{
  "asset": {
    "assetId": "71000000-0000-4000-8000-000000000001",
    "version": 2,
    "state": "ready",
    "purpose": "editor",
    "origin": "library",
    "width": 1600,
    "height": 900,
    "mimeType": "image/jpeg",
    "byteSize": 118000,
    "sha256": "eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee",
    "description": "선택한 사진",
    "credit": "",
    "attribution": null
  },
  "access": {
    "kind": "signed",
    "url": "https://example.invalid/storage/read-capability",
    "expiresAt": "2026-12-04T01:01:00.000Z"
  }
}
```

없는/타인 context 는 404 E-NOTFOUND, 미준비 409 ASSET_NOT_READY, 정리 중/삭제 404, 현재 글 접근 제한 403, 서명 실패 503 E-PROVIDER 다. GET 은 참조·hold·준비 수명을 연장하지 않는다. 만료 후 재발급은 현재 권한을 다시 검사하고 계정/화면 변경 뒤 이미지를 다른 대상에 적용하지 않는다. 이미 발급된 URL 의 최대 60 초 철회 지연과 캐시 격리는 영역 기준 §5 다. 이 응답만으로 오프라인 성공을 판정하지 않는다. CA-AC01/10.

<a id="api-ast-005"></a>

## API-AST-005 — PUT `/v1/me/asset-holds/{holdId}`

기준 요구사항: [REQ-WRITE-002](../../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-WRITE-004](../../FUNCTIONAL_SPEC/WRITING.md#req-write-004) · [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

REQ-WRITE-002~004·SOC-001·NFR-005; FEhistoryAssetIds/retainHistory/제출사진 lease 원격 adapter. DB-AST-03/04/01/02+SYSreceipt. pathUUID·본인. body operationIdUUID,expectedVersion>=0,editingSessionIdUUID,purposeeditor/profile,assetIdsUUID[]0..1000 중복없음전부 필수. 최초 expected0,이후세션/purpose 변경불허·released/expired 재활성화금지. 모든 asset 본인/같은 purpose/ready 검사,입력 순서는 의미 없는 집합이므로 ID 정렬 후 지문에 결속한다.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000005",
  "expectedVersion": 0,
  "editingSessionId": "73000000-0000-4000-8000-000000000001",
  "purpose": "editor",
  "assetIds": [
    "71000000-0000-4000-8000-000000000001"
  ]
}
```

200 {operationId:UUID,appliedVersion:Version,replayed:boolean,current:Hold}. 신규/승인 PUT은 expiresAt=DB 처리 시각+30일을 설정하고 version을 증가시킨다. 현재 시각>=기존 expiresAt이면 만료를 먼저 확정하고409 HOLD_EXPIRED(retry=reload)다. 동일 operation replay는 당시 appliedVersion과 현재 Hold를 반환하고 기한을 연장하지 않는다. terminal current를 active 성공으로 해석하지 않는다. 갱신은 별도 endpoint 없이 같은 집합·새 operation·현재 expectedVersion으로 한다. 처음 보유하는 asset 의 preparation 보호가 active 면 같은 transaction 에서 transferred 로 넘겨 보호 공백을 없앤다. 잠금 순서는 owner→hold→해당 preparations→assets 이며 모두 ID 순이다.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000005",
  "appliedVersion": 1,
  "replayed": false,
  "current": {
    "holdId": "72000000-0000-4000-8000-000000000001",
    "editingSessionId": "73000000-0000-4000-8000-000000000001",
    "purpose": "editor",
    "state": "active",
    "version": 1,
    "assetIds": [
      "71000000-0000-4000-8000-000000000001"
    ],
    "expiresAt": "2027-01-03T01:00:01.000Z",
    "updatedAt": "2026-12-04T01:00:01.000Z"
  }
}
```

중복 assetIds 는 400 E-VALIDATION 이다. 문서의 200 개와 Undo 를 포함한 hold 합집합 1000 개를 구분한다. version409·종결 HOLD_RELEASED/HOLD_EXPIRED·타인 파일 ASSET_NOT_ATTACHABLE을 반환한다. 실패하면 이전 hold 를 유지하고 새 집합 확정 전 로컬 파일을 해제하지 않는다. Undo/Redo/제출 중 사진을 보유하며 AST-006 은 제출 결과가 해소된 뒤 수행한다. Retry는 same operation, 늦은 응답은 version/세션을 대조한다. 임대 만료의 새 hold·local bytes 재준비·alias 교체와 제출 불명 해소 순서는 [보존 계약](../CONTENT_ASSETS.md#retention)을 따른다. 검색·페이지 없음. CA-AC09/15.

만료 오류 예시(409). 같은 ID의 재활성화 대신 현재 문서/제출 결과 확인 후 새 hold를 준비한다.

```json
{
  "code": "HOLD_EXPIRED",
  "message": "사진 보유 상태를 다시 확인해 주세요.",
  "requestId": "10000000-0000-4000-8000-000000000002",
  "fieldErrors": [],
  "retry": "reload"
}
```

<a id="api-ast-006"></a>

## API-AST-006 — DELETE `/v1/me/asset-holds/{holdId}`

기준 요구사항: [REQ-WRITE-002](../../FUNCTIONAL_SPEC/WRITING.md#req-write-002) · [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

REQ-WRITE-002/003·SOC-001·NFR-005; FElease 최종 release. DB-AST-03/04·SYSreceipt. 본인 pathUUID,body 없는 DELETE. 필수 headers `Idempotency-Key:UUID`, `If-Match:"<version>"`(양의 안전 정수 문자열). 헤더 없음 400 VALIDATION_FAILED(`/headers/If-Match`),body 있음 400. 헤더값도 fingerprint 에결속한다.

예: `Idempotency-Key:50000000-0000-4000-8000-000000000006`, `If-Match:"1"`. 200 `{operationId,appliedVersion,replayed,current:Hold}`.

```json
{
  "operationId": "50000000-0000-4000-8000-000000000006",
  "appliedVersion": 2,
  "replayed": false,
  "current": {
    "holdId": "72000000-0000-4000-8000-000000000001",
    "editingSessionId": "73000000-0000-4000-8000-000000000001",
    "purpose": "editor",
    "state": "released",
    "version": 2,
    "assetIds": [],
    "expiresAt": "2027-01-03T01:00:01.000Z",
    "updatedAt": "2026-12-04T01:01:00.000Z"
  }
}
```

잘못된 version은 HTTP409·code=VERSION_CONFLICT(E-CONFLICT 예시), 타인/없는 hold는404다. 같은 명령은 receipt 를 반환한다. 다른 새 명령으로 이미 released/expired인 hold를 해제할 때 current version이 맞으면 동일 terminal 결과를 receipt에 남기며 version은 증가하지 않는다. active지만 기한이 지난 경우 만료 전이를 먼저 확정하므로 옛 If-Match는409 VERSION_CONFLICT다. 늦은 release가 새 hold ID에 적용되지 않는다. item 삭제와 hold 종결은 원자적이며 실제 파일 즉시 삭제를 보장하지 않는다. 다른 hold/profile/revision 참조는 유지한다. 실패는 같은 명령으로 Retry, Cancel 은 서버 rollback 이 아니다. 새 편집은 새 hold ID 다. CA-AC09.

<a id="api-ast-007"></a>

## API-AST-007 — GET `/v1/me/asset-preparations/{preparationId}`

기준 요구사항: [REQ-WRITE-003](../../FUNCTIONAL_SPEC/WRITING.md#req-write-003) · [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [NFR-005](../../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

REQ-WRITE-003·SOC-001·NFR-005; FE 사진 pending/유실재확인 adapter. DB-AST-02/01. pathUUID·본인만,query/body 없음.200 Preparation,uploadURL 미반환·재발급은동일 AST-002. 상태조회는 worker 실행/lease 연장/부모 Save 를수행하지않는다.

```json
{
  "preparationId": "70000000-0000-4000-8000-000000000001",
  "operationId": "50000000-0000-4000-8000-000000000003",
  "assetId": "71000000-0000-4000-8000-000000000001",
  "purpose": "editor",
  "state": "ready",
  "version": 3,
  "asset": {
    "assetId": "71000000-0000-4000-8000-000000000001",
    "version": 2,
    "state": "ready",
    "purpose": "editor",
    "origin": "library",
    "width": 1600,
    "height": 900,
    "mimeType": "image/jpeg",
    "byteSize": 118000,
    "sha256": "eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee",
    "description": "선택한 사진",
    "credit": "",
    "attribution": null
  },
  "errorCode": null,
  "retryAt": null,
  "protection": "active",
  "confirmationOperationId": "50000000-0000-4000-8000-000000000004",
  "assetAvailability": "available",
  "deadlineAt": "2026-12-05T01:00:00.000Z",
  "protectionExpiresAt": "2026-12-11T01:00:00.000Z"
}
```

타인 ID404 E-NOTFOUND, 형식 400/401/503 공통. failed 는 200 에 state=failed, assetAvailability=unavailable, asset=null, errorCode 를 반환한다. HTTP 수신 성공과 사진 준비 성공을 구분한다. 준비 완료 후 자산이 deleting/deleted 이면 state=ready 인 이력은 유지하되 assetAvailability=unavailable, asset=null, errorCode=ASSET_UNAVAILABLE 이다. FE 는 새 삽입/Save 를 허용하지 않는다. 준비 version 은 현재 asset 가용성까지 포함한 read model version 이 아니므로 늦은 응답은 요청 세대도 검사한다. 확정 참조가 남은 asset 은 정리되면 안 된다.

FE 는 retryAt 또는 1 초→2 초→최대 5 초 간격으로 화면이 열려 있는 동안 조회한다.30 초 뒤 자동 poll 을 멈추고 명시 Check result 를 제공한다. back/Cancel 은 poll 과 로컬 선택을 종료하며 늦은 ready 를 삽입하지 않는다. 재진입은 같은 준비를 확인하고 신원·버전·상태 역전을 거부한다. CA-AC07/08/11.

## 3. FE 이행과 완료 제한

기존 FE 의 모의 draftID/operationID/written: alias/local asset URI 와 실제 DTO 는 다르다. 새 선택의 ready final bytes 확보, hold 임대 갱신, 만료 후 recoveryOfAssetId 재준비와 현재/Undo/Redo/제출 snapshot alias 처리는 후속 adapter의 필수 이행이다. 이미 전송한 operation은 원래 payload로 먼저 결과를 확인한다. source/adapter 에서 canonical UUID·storedVersion·준비 metadata·상태 union 을 매핑한다. 표시 authorName 와 권한 ID 를 구분하고 fixture 숫자를 운영 원본으로 복사하지 않는다. 이번 작업에서는 FE 코드를 수정하지 않았다.

17개 API의 작성/대조 판정은 체크리스트를 따른다. 현재 수명/중복 표식과 event 복구는 보완했으며 Unsplash 영속 오프라인 허용은 CA-P03 잔여다. 계정 원본·편집 version·사진 alias의 이행과 실제 환경 검증은 별도다. 전체 DB/API·공급자 연동 완료를 뜻하지 않는다.

## 조건부 기술 보완 — 2026-12-05

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)을 함께 적용한다. 실제 자산 이용 근거·음성/스토어 구성은 검증된 자료에만 연결한다. AUD03 전체 본문 분할, SYS02 영속 분배/일정 키, ANA06/07 입력 cut·순번과 목적별 정리 순서를 구체화했다. 이 문서의 기존 API·화면·성공/오류 형태는 유지하며, 기술 설계 보완을 실제 실행 또는 미공개 제품 규칙 확인으로 판정하지 않는다.
