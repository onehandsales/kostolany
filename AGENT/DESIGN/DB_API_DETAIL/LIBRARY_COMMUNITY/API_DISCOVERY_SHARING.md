# 탐색·공개 신원·공유 — API 상세

[영역 기준](../LIBRARY_COMMUNITY.md) · [공통 타입/DTO](CONTRACTS.md#dto) · [오류·수명](CONTRACTS.md#errors) · [DB](DATABASE.md)

모든 필드는 [필수·null·생략 규약](CONTRACTS.md#types)을 적용한다. 아래 정상/실패 JSON은 설명 예시이며 실제 호출 결과가 아니다. `.invalid` 주소·EXAMPLE_SIGNATURE·REDACTED는 비운영 예시다. GET 예시 입력 JSON은 **query 설명**이지 GET body가 아니다. 전송 body가 없는 조회는 빈 객체를 보내지 않는다. 모든 변경은 기본200, 조회200.

<a id="api-dis-001"></a>

## API-DIS-001 — 홈 탭 피드

`GET /v1/feed`

요구/기능: [REQ-DISC-001](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) · [REQ-DISC-005](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-001).

FE: [feed/types.ts](../../../../FE/src/features/feed/types.ts) · [feed/HomeFeedScreen.tsx](../../../../FE/src/features/feed/HomeFeedScreen.tsx) · [feed/useFeed.ts](../../../../FE/src/features/feed/useFeed.ts). DB/읽기 포트: CAT-05, CNT, COM, LIB read ports.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | guest/회원 public 피드,로그인개인필터확인. |
| 입력·검증·생략/null | query view?:forYou/following/featured 기본forYou; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<StoryCard>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | ForYou는 for_you 배치, Featured는 featured 배치만 사용한다. Following은현재writer/publication/topic Follow union에일치하는public글;후보는 현재 카탈로그 following_seed 배치 순서다. 발행만으로 홈에 자동 편입하지 않는다. guest Following은 빈 목록이다. Block/Mute/Hidden적용후dedup. |
| 검색·정렬·페이지 | 문맥 배치 position→id, query fingerprint. 정렬 알고리즘을 새로 생성하지 않는다. |
| 수용·후속 실행 시나리오 | 다른tab늦은결과폐기·Unlisted/draft미노출·Featured의 빈 상태만 기존 View recommended publications 진입을 사용한다. Following은 현재 빈 안내를 유지한다. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "view": "forYou",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000002-0000-4000-8000-000000000001",
      "kind": "written",
      "title": "경제 이야기",
      "subtitle": "",
      "sourceName": "작성자",
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "publication": null,
      "memberOnly": false,
      "visibility": "public",
      "publishedAt": "2026-12-04T05:00:00.000Z",
      "publishedLabel": null,
      "readingMinutes": 1,
      "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
      "hero": null,
      "claps": 0,
      "rootResponses": 0,
      "referenceDisplay": null,
      "bookmarked": false,
      "viewed": false
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: 개인필터조회실패. HTTP 503; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "FILTER_UNAVAILABLE",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "later"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-002"></a>

## API-DIS-002 — Explore 섹션 조회

`GET /v1/explore`

요구/기능: [REQ-DISC-002](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002) · [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-002).

FE: [search/SearchScreen.tsx](../../../../FE/src/features/search/SearchScreen.tsx) · [topics/types.ts](../../../../FE/src/features/topics/types.ts). DB/읽기 포트: CAT-01~07, CNT/COM.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 공개탐색,개인추천필터현재검사. |
| 입력·검증·생략/null | query없음. |
| 성공 필드 | Explore; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | topics는 칩과 대응할 현재 토픽 사전 전체다. 화면의 discoveryTopics/searchTopics 라벨과 미수록 Staff Pick 조각은 기존 배포 UI 자료이며 서버에 허위 Topic/Story를 생성하지 않는다. 정확한 이름이 사전에 있으면 ID로 상세 진입, 없으면 같은 라벨로 기존 검색을 연다. 이름이 같은 후보는 catalogPosition 첫 항목을 사용한다. 글·추천 섹션은 현재 편성 전체를 반환하며 임의6개 절단/새 더보기 기능을 만들지 않는다. 응답1MiB 초과는413이고 콘텐츠를 몰래 누락하지 않는다. recommended는 explore_recommended, Staff Picks/trending은 각각 기존 slot이다. See all은 DIS-008 context=explore kind=all, Recommended publications는 kind=publications다. more는 해당 요약 밖 접근 가능한 후보 존재 여부이며 화면의 기존 진입을 없애는 권한값이 아니다. 실패 섹션을 빈 성공으로 채우지 않는다. |
| 검색·정렬·페이지 | 각slot position→id,검색없음. |
| 수용·후속 실행 시나리오 | Staffpicks편집선정과추천구분,원본없는카드생성금지. |

정상 입력 (query; path ID는 경로에 포함):

```json
{}
```

정상 200:

```json
{
  "topics": [
    {
      "id": "00000009-0000-4000-8000-000000000001",
      "name": "경제",
      "catalogPosition": 0,
      "version": 1
    }
  ],
  "trending": [
    {
      "id": "00000002-0000-4000-8000-000000000001",
      "kind": "written",
      "title": "경제 이야기",
      "subtitle": "",
      "sourceName": "작성자",
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "publication": null,
      "memberOnly": false,
      "visibility": "public",
      "publishedAt": "2026-12-04T05:00:00.000Z",
      "publishedLabel": null,
      "readingMinutes": 1,
      "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
      "hero": null,
      "claps": 0,
      "rootResponses": 0,
      "referenceDisplay": null,
      "bookmarked": false,
      "viewed": false
    }
  ],
  "staffPicks": [],
  "recommended": [],
  "writers": [
    {
      "target": {
        "kind": "writer",
        "id": "00000031-0000-4000-8000-000000000001"
      },
      "name": "추천 작가",
      "bio": "소개",
      "photoAssetId": null,
      "avatarBundleKey": null,
      "relationship": {
        "target": {
          "kind": "writer",
          "id": "00000031-0000-4000-8000-000000000001"
        },
        "active": true,
        "emailEnabled": false,
        "version": 1
      },
      "referenceDisplay": null
    }
  ],
  "publications": [],
  "more": {
    "recommendations": false,
    "publications": false,
    "topics": false
  }
}
```

실패 사례: 개인추천필터실패. HTTP 503; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "FILTER_UNAVAILABLE",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "later"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-003"></a>

## API-DIS-003 — 종류별 검색

`GET /v1/search`

요구/기능: [REQ-DISC-002](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-003).

FE: [search/catalogSearch.ts](../../../../FE/src/features/search/catalogSearch.ts) · [search/SearchScreen.tsx](../../../../FE/src/features/search/SearchScreen.tsx) · [search/useSearch.ts](../../../../FE/src/features/search/useSearch.ts) · [search/CatalogSearchResults.tsx](../../../../FE/src/features/search/CatalogSearchResults.tsx). DB/읽기 포트: QRY-04: CAT/CNT/ACC/LIB/COM.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 공개검색·로그인Block및현재공개필터. |
| 입력·검증·생략/null | query q:Text raw<=100UTF16 필수, kind:stories/people/publications/topics/lists 필수; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<해당kind DTO>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | NFC/trim/공백통합/소문자 후 모든단어contains. 빈정규화q면items[]/total0,FEExploretopics로전환. Stories reference=title/subtitle(source summary)/sourceName, written=title/선택용아닌저장본문text/현재작가이름;people/pub=name/bio,topic=name,list=name/description. 핸들·토픽설명검색추가없음. Mute/Hidden검색전역적용금지. |
| 검색·정렬·페이지 | written publishedAt DESC→id 다음reference catalog순,나머지catalog position→id;자체생성목록createdAt ASC→id후미배치fallback. |
| 수용·후속 실행 시나리오 | q/kind바뀐latepage폐기·현재허용count·reference있으면showTotal=false·동일ID첫항목. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "q": "경제",
  "kind": "stories",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000002-0000-4000-8000-000000000001",
      "kind": "written",
      "title": "경제 이야기",
      "subtitle": "",
      "sourceName": "작성자",
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "publication": null,
      "memberOnly": false,
      "visibility": "public",
      "publishedAt": "2026-12-04T05:00:00.000Z",
      "publishedLabel": null,
      "readingMinutes": 1,
      "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
      "hero": null,
      "claps": 0,
      "rootResponses": 0,
      "referenceDisplay": null,
      "bookmarked": false,
      "viewed": false
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: q가101UTF16. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/q",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-004"></a>

## API-DIS-004 — 탐색·관심사 토픽 사전

`GET /v1/topics`

요구/기능: [REQ-AUTH-005](../../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) · [REQ-DISC-002](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002) · [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-004).

FE: [topics/types.ts](../../../../FE/src/features/topics/types.ts) · [onboarding/OnboardingScreen.tsx](../../../../FE/src/features/onboarding/OnboardingScreen.tsx) · [recommendations/RefineRecommendationsScreen.tsx](../../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx). DB/읽기 포트: CAT-03.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 공개active토픽사전. |
| 입력·검증·생략/null | query cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<Topic>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 관심사/탐색공통원본. name동일해도다른ID허용,Follow는COM. publishing검색의NFD변환과일반탐색NFC검색을혼동하지않음. |
| 검색·정렬·페이지 | catalogPosition ASC→id ASC. |
| 수용·후속 실행 시나리오 | 온보딩Next서버확인현재activeFollow와같은토픽ID. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000009-0000-4000-8000-000000000001",
      "name": "경제",
      "catalogPosition": 0,
      "version": 1
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: 다른사전versioncursor. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "COLLECTION_CHANGED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-005"></a>

## API-DIS-005 — 토픽 상세

`GET /v1/topics/{topicId}`

요구/기능: [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-005).

FE: [topics/TopicScreen.tsx](../../../../FE/src/features/topics/TopicScreen.tsx) · [topics/types.ts](../../../../FE/src/features/topics/types.ts). DB/읽기 포트: CAT-03/04/06/07, CNT/LIB/COM.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 공개active토픽,연결리스트현재권한. |
| 입력·검증·생략/null | path topicId:UUID. |
| 성공 필드 | TopicDetail; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | related는현재토픽과방향관련ID의합집합을catalogPosition순으로표시. 큐레이션은현재publiclist접근되는것만;계층아님. 관련배열무한확대시응답1MiB초과오류,관계없음을가짜로보충안함. |
| 검색·정렬·페이지 | 단건,related catalog순·curations topic_curation.position. |
| 수용·후속 실행 시나리오 | 다른토픽Following표시를동일토픽성공으로해석안함. |

정상 입력 (query; path ID는 경로에 포함):

```json
{}
```

정상 200:

```json
{
  "topic": {
    "id": "00000009-0000-4000-8000-000000000001",
    "name": "경제",
    "catalogPosition": 0,
    "version": 1
  },
  "storyCount": 1,
  "followerCount": 0,
  "related": [
    {
      "id": "00000009-0000-4000-8000-000000000001",
      "name": "경제",
      "catalogPosition": 0,
      "version": 1
    }
  ],
  "curationIds": [],
  "referenceDisplay": null
}
```

실패 사례: 다른 계정의 private/삭제 대상 ID로 요청. HTTP 404; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "RESOURCE_UNAVAILABLE",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-006"></a>

## API-DIS-006 — 토픽의 글 목록

`GET /v1/topics/{topicId}/stories`

요구/기능: [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) · [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-006).

FE: [topics/TopicScreen.tsx](../../../../FE/src/features/topics/TopicScreen.tsx). DB/읽기 포트: CAT-05, CNT-06/03, COM.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 토픽존재·public글·현재개인추천필터. |
| 입력·검증·생략/null | path topicId:UUID; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<StoryCard>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | topic stories 배치의 명시 순서만 사용한다. 토픽을 붙여 발행했다고 자동 편성하는 새 정책을 넣지 않는다. Block/Mute/Hidden검사,중복StoryID첫배치. |
| 검색·정렬·페이지 | 배치 position→id. |
| 수용·후속 실행 시나리오 | 관심사변경도queryfingerprint에반영,unlisted제외. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000002-0000-4000-8000-000000000001",
      "kind": "written",
      "title": "경제 이야기",
      "subtitle": "",
      "sourceName": "작성자",
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "publication": null,
      "memberOnly": false,
      "visibility": "public",
      "publishedAt": "2026-12-04T05:00:00.000Z",
      "publishedLabel": null,
      "readingMinutes": 1,
      "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
      "hero": null,
      "claps": 0,
      "rootResponses": 0,
      "referenceDisplay": null,
      "bookmarked": false,
      "viewed": false
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: 비활성/없는토픽. HTTP 404; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "RESOURCE_UNAVAILABLE",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-007"></a>

## API-DIS-007 — 큐레이션 미리보기

`GET /v1/curations/{curationId}`

요구/기능: [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-007).

FE: [topics/types.ts](../../../../FE/src/features/topics/types.ts) · [topics/TopicScreen.tsx](../../../../FE/src/features/topics/TopicScreen.tsx). DB/읽기 포트: CAT-05~07, LIB-01/02, CNT / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | publiccuration와대상list현재접근. |
| 입력·검증·생략/null | path curationId:UUID. |
| 성공 필드 | Curation; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 미리보기는curation preview배치,실제목록순서별도. 현재 목록에 없는/비접근 글은 미리보기 제외하고 public 목록의 Unlisted 저자 조건도 적용한다,원본누락가짜항목없음. preview최대6/나머지는full list. |
| 검색·정렬·페이지 | preview position→id. |
| 수용·후속 실행 시나리오 | listprivate후과거preview본문노출없음,See full list는동일listId. |

정상 입력 (query; path ID는 경로에 포함):

```json
{}
```

정상 200:

```json
{
  "id": "00000061-0000-4000-8000-000000000001",
  "title": "경제 읽기",
  "curator": {
    "kind": "writer",
    "id": "00000003-0000-4000-8000-000000000001",
    "name": "작성자",
    "handle": null,
    "photoAssetId": null,
    "avatarBundleKey": null,
    "verified": false
  },
  "listId": "00000004-0000-4000-8000-000000000001",
  "previewStories": [
    {
      "id": "00000002-0000-4000-8000-000000000001",
      "kind": "written",
      "title": "경제 이야기",
      "subtitle": "",
      "sourceName": "작성자",
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "publication": null,
      "memberOnly": false,
      "visibility": "public",
      "publishedAt": "2026-12-04T05:00:00.000Z",
      "publishedLabel": null,
      "readingMinutes": 1,
      "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
      "hero": null,
      "claps": 0,
      "rootResponses": 0,
      "referenceDisplay": null,
      "bookmarked": false,
      "viewed": false
    }
  ]
}
```

실패 사례: 다른 계정의 private/삭제 대상 ID로 요청. HTTP 404; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "RESOURCE_UNAVAILABLE",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-008"></a>

## API-DIS-008 — 추천 대상과 더 보기

`GET /v1/recommendations`

요구/기능: [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) · [REQ-AUTH-005](../../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-008).

FE: [recommendations/RefineRecommendationsScreen.tsx](../../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx) · [topics/DiscoveryScreen.tsx](../../../../FE/src/features/topics/DiscoveryScreen.tsx) · [onboarding/OnboardingScreen.tsx](../../../../FE/src/features/onboarding/OnboardingScreen.tsx) · [community/types.ts](../../../../FE/src/features/community/types.ts). DB/읽기 포트: CAT-05, COM-01~03, ACC / [DB-COM-01](DATABASE.md#db-com-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 공개추천또는회원,개인필터조회실패failclosed. |
| 입력·검증·생략/null | query context?:explore/onboarding/refine 기본explore, kind?:all/writers/publications/topics 기본all; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<Recommendation>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 세문맥모두mute/blockedwriter제외;onboarding/refine본인writer제외,explore본인제외추가안함. Follow중인대상일괄제외안함. Following/Muted/History는COM/LIB관리조회재사용. |
| 검색·정렬·페이지 | 문맥 추천 slot position→id. 미배치 신원을 자동 추천에 추가하지 않는다. refine/onboarding별선정배치구분. |
| 수용·후속 실행 시나리오 | 해제할Muted/Following대상을추천필터로숨기지않음. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "context": "refine",
  "kind": "writers",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "target": {
        "kind": "writer",
        "id": "00000031-0000-4000-8000-000000000001"
      },
      "name": "추천 작가",
      "bio": "소개",
      "photoAssetId": null,
      "avatarBundleKey": null,
      "relationship": {
        "target": {
          "kind": "writer",
          "id": "00000031-0000-4000-8000-000000000001"
        },
        "active": true,
        "emailEnabled": false,
        "version": 1
      },
      "referenceDisplay": null
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: kind="authors". HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/kind",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-009"></a>

## API-DIS-009 — 작가·Publication 공개 프로필

`GET /v1/identities/{kind}/{identityId}`

요구/기능: [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) · [REQ-SHARE-001](../../FUNCTIONAL_SPEC/SHARING.md#req-share-001). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-009).

FE: [community/types.ts](../../../../FE/src/features/community/types.ts) · [community/PublicIdentityScreen.tsx](../../../../FE/src/features/community/PublicIdentityScreen.tsx). DB/읽기 포트: ACC-02, CAT-01/05, MEM public port, COM.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | writer/publication 공개소개. Block이어도About허용. |
| 입력·검증·생략/null | path kind:writer/publication,identityId:UUID. |
| 성공 필드 | PublicIdentity; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 계정사진/name/bio/pronouns동일원본. profile Save반영. writer의 실제 회원 표시 port가 실패하면503 MEMBERSHIP_UNAVAILABLE이며 Free/null로 성공하지 않는다. Publication만 membership=null(비대상)이다,결제정보/Auth이메일없음. pinnedIDs도현재접근검사. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | BlockedAbout는읽고Stories/Lists false,Publication개인대명사/회원일자요구없음. |

정상 입력 (query; path ID는 경로에 포함):

```json
{}
```

정상 200:

```json
{
  "identity": {
    "kind": "writer",
    "id": "00000003-0000-4000-8000-000000000001",
    "name": "작성자",
    "handle": null,
    "photoAssetId": null,
    "avatarBundleKey": null,
    "verified": false
  },
  "bio": "소개",
  "about": [],
  "website": null,
  "pronouns": [],
  "membership": {
    "member": false,
    "friend": false,
    "memberSince": null,
    "friendSince": null
  },
  "followers": 0,
  "following": 0,
  "pinnedStoryIds": [],
  "referenceDisplay": null,
  "canReadStories": true,
  "canReadLists": true
}
```

실패 사례: kind="topic". HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/kind",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-010"></a>

## API-DIS-010 — 작가·Publication 글 목록

`GET /v1/identities/{kind}/{identityId}/stories`

요구/기능: [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-WRITE-007](../../FUNCTIONAL_SPEC/WRITING.md#req-write-007) · [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-010).

FE: [community/types.ts](../../../../FE/src/features/community/types.ts) · [editor/draftSource.ts](../../../../FE/src/features/editor/draftSource.ts) · [profile/ProfileScreen.tsx](../../../../FE/src/features/profile/ProfileScreen.tsx). DB/읽기 포트: CNT-03/04, CAT-05, COM.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | public조회,writer본인만unlisted목록. |
| 입력·검증·생략/null | path kind:writer/publication,identityId:UUID; query visibility?:public/unlisted 기본public; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<StoryCard> + pinnedIds:UUID[]; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | public pinned접근후먼저,나머지written최신→referencecatalog. 본인unlisted도동일Story원본,Publicationunlisted조회거절. Drafts는CNT-003. 고정관리명령신설없음. |
| 검색·정렬·페이지 | pinned position→written publishedAt DESC NULLS LAST,id→보관catalog. |
| 수용·후속 실행 시나리오 | 자기Unlisted와직접링크Unlisted허용은다른조건,Block후Stories거절. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "visibility": "public",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000002-0000-4000-8000-000000000001",
      "kind": "written",
      "title": "경제 이야기",
      "subtitle": "",
      "sourceName": "작성자",
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "publication": null,
      "memberOnly": false,
      "visibility": "public",
      "publishedAt": "2026-12-04T05:00:00.000Z",
      "publishedLabel": null,
      "readingMinutes": 1,
      "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
      "hero": null,
      "claps": 0,
      "rootResponses": 0,
      "referenceDisplay": null,
      "bookmarked": false,
      "viewed": false
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true,
  "pinnedIds": []
}
```

실패 사례: 타작가visibility=unlisted. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "ACTION_NOT_ALLOWED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-011"></a>

## API-DIS-011 — 공개 신원의 목록 목록

`GET /v1/identities/{kind}/{identityId}/lists`

요구/기능: [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-LIST-005](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-011).

FE: [community/types.ts](../../../../FE/src/features/community/types.ts) · [public-lists/types.ts](../../../../FE/src/features/public-lists/types.ts). DB/읽기 포트: LIB-01, COM-03, CAT-05 / [DB-LIB-01](DATABASE.md#db-lib-01) · [DB-COM-03](DATABASE.md#db-com-03).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | public활성목록,ownerBlock검사. |
| 입력·검증·생략/null | path kind:writer/publication,identityId:UUID; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<List>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 같은StoryList의공개투영. 내private는LIB-001,타인save는LIB-015. PublicationownerXOR그대로. |
| 검색·정렬·페이지 | 보관catalog배치position→신규createdAt ASC,id. |
| 수용·후속 실행 시나리오 | private 전환 뒤 공개 프로필 카드/count/saved query 일치. List.itemCount는 view=public 규칙으로 계산한다. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000004-0000-4000-8000-000000000001",
      "owner": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "kind": "custom",
      "name": "경제 읽기",
      "description": "",
      "visibility": "public",
      "version": 2,
      "metadataVersion": 1,
      "compositionVersion": 2,
      "publicEpoch": 1,
      "itemCount": 1,
      "updatedAt": "2026-12-04T05:00:00.000Z",
      "canManage": false,
      "saved": false,
      "savedVersion": 0,
      "saveCount": 0,
      "referenceDisplay": null
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: 다른 계정의 private/삭제 대상 ID로 요청. HTTP 404; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "RESOURCE_UNAVAILABLE",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-012"></a>

## API-DIS-012 — 공개 Followers·Following 목록

`GET /v1/identities/{kind}/{identityId}/relationships`

요구/기능: [REQ-SOC-001](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-SOC-002](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-012).

FE: [community/types.ts](../../../../FE/src/features/community/types.ts) · [community/ConnectionsScreen.tsx](../../../../FE/src/features/community/ConnectionsScreen.tsx). DB/읽기 포트: COM-01, ACC/CAT public query / [DB-COM-01](DATABASE.md#db-com-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 공개신원의관계목록,개인이메일/차단원본비공개. |
| 입력·검증·생략/null | path kind:writer/publication,identityId:UUID; direction:followers/following필수; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<Recommendation>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | followers는target을따르는AppUser역관계;writerfollowing은그AppUser활성typed관계. Publicationfollowing은현재수집원본/acting주체없어빈결과,가짜AppUser생성금지. 조회자Follow버튼상태는본인관계이며조회신원과분리. |
| 검색·정렬·페이지 | catalog순서→미배치관계followedAt ASC→typedkey. 현재Block로소개행일괄삭제정책추가안함. |
| 수용·후속 실행 시나리오 | fixturefollowers문자열로행생성안함;반환 relationship은 조회자 본인의 현재 관계이며 emailEnabled도 본인 값만 허용한다. 공개 대상 사용자의 이메일 선택은 반환하지 않는다. guest는 active=false/emailEnabled=false/version=0이다. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "direction": "followers",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 0,
  "showTotal": true
}
```

실패 사례: direction="all". HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/direction",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-dis-013"></a>

## API-DIS-013 — 본문 하단 관련 글 조회

`GET /v1/stories/{storyId}/related-stories`

요구/기능: [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-DISC-003](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003). [기존 윤곽](../../API_OUTLINE/DISCOVERY.md#api-dis-013).

FE: [article/ReferenceArticleFooter.tsx](../../../../FE/src/features/article/ReferenceArticleFooter.tsx) · [recommendations/useRecommendedArticles.ts](../../../../FE/src/features/recommendations/useRecommendedArticles.ts). DB/읽기 포트: CAT-05, CNT, COM.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 원문현재읽기와개인추천필터. |
| 입력·검증·생략/null | path storyId:UUID; section:moreFromAuthor/related필수; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<StoryCard>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 원문별story context슬롯의선정순서. 그외글을임의추천생성하지않음. 자기글중복카드제외,public현재Block/Mute/Hidden적용. |
| 검색·정렬·페이지 | context slot position→id. |
| 수용·후속 실행 시나리오 | Unlisted본문직접읽기라도관련추천은public만,기준본문접근철회면전체거절. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "section": "related",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000022-0000-4000-8000-000000000001",
      "kind": "written",
      "title": "다음 이야기",
      "subtitle": "",
      "sourceName": "작성자",
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "publication": null,
      "memberOnly": false,
      "visibility": "public",
      "publishedAt": "2026-12-04T05:00:00.000Z",
      "publishedLabel": null,
      "readingMinutes": 1,
      "contentVersion": "cv1:00000023-0000-4000-8000-000000000001:body",
      "hero": null,
      "claps": 0,
      "rootResponses": 0,
      "referenceDisplay": null,
      "bookmarked": false,
      "viewed": false
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: 다른 계정의 private/삭제 대상 ID로 요청. HTTP 404; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "RESOURCE_UNAVAILABLE",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-shr-001"></a>

## API-SHR-001 — 검증된 일반 공유 주소 조회

`POST /v1/share-addresses/query`

요구/기능: [REQ-SHARE-001](../../FUNCTIONAL_SPEC/SHARING.md#req-share-001) · [REQ-SHARE-003](../../FUNCTIONAL_SPEC/SHARING.md#req-share-003) · [REQ-SHARE-004](../../FUNCTIONAL_SPEC/SHARING.md#req-share-004) · [REQ-READ-004](../../FUNCTIONAL_SPEC/READING.md#req-read-004). [기존 윤곽](../../API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-001).

FE: [sharing/ShareSheet.tsx](../../../../FE/src/features/sharing/ShareSheet.tsx) · [sharing/types.ts](../../../../FE/src/features/sharing/types.ts). DB/읽기 포트: QRY-06, CNT/LIB/ACC/CAT.

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 공유허용현재대상;privateList/Draft는소유자도거절. |
| 입력·검증·생략/null | body target:Target(story/writer/publication/topic/list)필수, passage:Passage?필수. passage는story에서만. |
| 성공 필드 | ShareAddress; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 매공유행저장없음. title/text/cardmetadata서버원본,quote정확검증. 실제origin미설정503. card본문사진미포함,avatar는현재profile출처. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | OS copy/share직전현재대상재확인,조회성공과OS전달성공구분. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "target": {
    "kind": "story",
    "id": "00000002-0000-4000-8000-000000000001"
  },
  "passage": null
}
```

정상 200:

```json
{
  "target": {
    "kind": "story",
    "id": "00000002-0000-4000-8000-000000000001"
  },
  "url": "https://example.invalid/article/00000002-0000-4000-8000-000000000001",
  "title": "경제 이야기",
  "text": "경제 이야기",
  "card": {
    "title": "경제 이야기",
    "subtitle": "",
    "authorName": "작성자",
    "photoAssetId": null,
    "readingMinutes": 1,
    "avatarBundleKey": null,
    "bodyImagesIncluded": false
  },
  "passage": null
}
```

실패 사례: private list공유조회. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "SHARING_NOT_ALLOWED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-shr-002"></a>

## API-SHR-002 — Friend Link 발급

`POST /v1/stories/{storyId}/friend-links`

요구/기능: [REQ-SHARE-002](../../FUNCTIONAL_SPEC/SHARING.md#req-share-002) · [REQ-SHARE-003](../../FUNCTIONAL_SPEC/SHARING.md#req-share-003) · [REQ-MEM-009](../../FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009). [기존 윤곽](../../API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-002).

FE: [sharing/ShareSheet.tsx](../../../../FE/src/features/sharing/ShareSheet.tsx) · [membership/types.ts](../../../../FE/src/features/membership/types.ts). DB/읽기 포트: SHR-01, CNT, MEM entitlement / [DB-SHR-01](DATABASE.md#db-shr-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 로그인·memberOnly·현재접근·저자본인또는검증Friend. |
| 입력·검증·생략/null | operationId:UUID 필수. |
| 성공 필드 | FriendGrantResult; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 고정HMAC/grant/키버전/issuedOrigin으로동일URL복구. author예외는freeauthor허용,타인Member는불가. emit신규거래/결제없음. 재시도 시 현재 대상 권한이 철회됐으면 current={status:unavailable,id:grantId}로 최소 성공 사실만 반환한다. operationId/replayed/grantId는 항상 필수이며 과거 URL/제목은 반환하지 않는다. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 자격거절기존멤버십진입·copy실패URL재복사·유실동일grant·preview=friend거절. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "replayed": false,
  "grantId": "00000011-0000-4000-8000-000000000001",
  "current": {
    "status": "available",
    "value": {
      "id": "00000011-0000-4000-8000-000000000001",
      "storyId": "00000002-0000-4000-8000-000000000001",
      "url": "https://example.invalid/article/00000002-0000-4000-8000-000000000001?friend=fl1.example.00000011-0000-4000-8000-000000000001.REDACTED",
      "issuedAt": "2026-12-04T05:00:00.000Z"
    }
  }
}
```

실패 사례: Member가타인의memberOnly Friend Link발급. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "FRIEND_LINK_NOT_ALLOWED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-shr-003"></a>

## API-SHR-003 — 공유 링크 해석·접근 검증

`POST /v1/share-links/resolve`

요구/기능: [REQ-SHARE-001](../../FUNCTIONAL_SPEC/SHARING.md#req-share-001) · [REQ-SHARE-002](../../FUNCTIONAL_SPEC/SHARING.md#req-share-002) · [REQ-SHARE-003](../../FUNCTIONAL_SPEC/SHARING.md#req-share-003). [기존 윤곽](../../API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-003).

FE: [sharing/types.ts](../../../../FE/src/features/sharing/types.ts) · [sharing/ShareSheet.tsx](../../../../FE/src/features/sharing/ShareSheet.tsx). DB/읽기 포트: SHR-01, QRY-06, CNT/LIB/ACC/CAT / [DB-SHR-01](DATABASE.md#db-shr-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | guest/로그인수신자의현재access,보낸token은실제검증. |
| 입력·검증·생략/null | body url:Text(<=8192codepoint)필수,fragment포함전체주소. 허용HTTPSorigin/route/query만. |
| 성공 필드 | ResolvedLink; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 원격URLfetch없음. friendtoken의MAC/grant/story일치검사,서명은다른개인권한부여안함. fragment구절은동일contentVersion해석. CNT/LIB/DIS후속조회현재권한재검사. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | private변경/삭제/Block후기존링크불가,token변조/다른Story404. 설치/미설치OS실제환경LC-E03. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "url": "https://example.invalid/article/00000002-0000-4000-8000-000000000001"
}
```

정상 200:

```json
{
  "target": {
    "kind": "story",
    "id": "00000002-0000-4000-8000-000000000001"
  },
  "friendLinkToken": null,
  "passage": null,
  "destination": "story"
}
```

실패 사례: 허용되지않은origin의URL. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "INVALID_SHARE_URL",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/url",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.
