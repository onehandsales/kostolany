# 관계·반응·토론·신고 — API 상세

[영역 기준](../LIBRARY_COMMUNITY.md) · [공통 타입/DTO](CONTRACTS.md#dto) · [오류·수명](CONTRACTS.md#errors) · [DB](DATABASE.md)

모든 필드는 [필수·null·생략 규약](CONTRACTS.md#types)을 적용한다. 아래 정상/실패 JSON은 설명 예시이며 실제 호출 결과가 아니다. `.invalid` 주소·EXAMPLE_SIGNATURE·REDACTED는 비운영 예시다. GET 예시 입력 JSON은 **query 설명**이지 GET body가 아니다. 전송 body가 없는 조회는 빈 객체를 보내지 않는다. 모든 변경은 기본200, 조회200.

<a id="api-com-001"></a>

## API-COM-001 — 내 팔로우·이메일 구독 조회

`GET /v1/me/follows`

요구/기능: [REQ-SOC-002](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) · [REQ-AUTH-005](../../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) · [REQ-SET-002](../../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-001).

FE: [community/createRelationshipStore.ts](../../../../FE/src/features/community/createRelationshipStore.ts) · [recommendations/RefineRecommendationsScreen.tsx](../../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx). DB/읽기 포트: COM-01, CAT/ACC / [DB-COM-01](DATABASE.md#db-com-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 Follow 관계 조회. |
| 입력·검증·생략/null | query kind?:writer/publication/topic; targetIds?:UUID[] (1..100, 중복 금지, kind 필수, cursor 금지); cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<Relationship>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 일반은active관계목록, targetIds모드는부재version0/false도전부반환. 이메일값은본인조회에만,토픽최소3제한없음. |
| 검색·정렬·페이지 | Following 표시명 ICU en sort→typedkey;targetIds는입력순서. |
| 수용·후속 실행 시나리오 | 전체수/필터가같은순서,미조회target을inactive로추측하지않음. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "kind": "writer",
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
      "active": true,
      "emailEnabled": false,
      "version": 1
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: targetIds와kind누락. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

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

<a id="api-com-002"></a>

## API-COM-002 — 팔로우 설정·해제

`PUT /v1/me/follows/{kind}/{targetId}`

요구/기능: [REQ-SOC-002](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) · [REQ-AUTH-005](../../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-002).

FE: [community/FollowControl.tsx](../../../../FE/src/features/community/FollowControl.tsx) · [community/createRelationshipStore.ts](../../../../FE/src/features/community/createRelationshipStore.ts). DB/읽기 포트: COM-01, SYS-01 / [DB-COM-01](DATABASE.md#db-com-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 Follow 관계 변경. 본인writer금지;새Follow차단검사·차단중Unfollow허용. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. path kind:writer/publication/topic,targetId:UUID; following:boolean필수. |
| 성공 필드 | Mutation<Relationship>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | false→true writeremail=false,unfollowemail=false같은TX. activewriter의same-true는기존email보존. 최초무행v0. 활성토픽과온보딩전이port연결. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | unfollow와emailOn경합에서email만존속불가.온보딩부분성공보존. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 0,
  "following": true
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 1,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "target": {
        "kind": "writer",
        "id": "00000031-0000-4000-8000-000000000001"
      },
      "active": true,
      "emailEnabled": false,
      "version": 1
    }
  }
}
```

실패 사례: 본인writer에following=true. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "SELF_FOLLOW_NOT_ALLOWED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-003"></a>

## API-COM-003 — 팔로우 작가 이메일 선택

`PUT /v1/me/writer-email-subscriptions/{writerId}`

요구/기능: [REQ-SOC-002](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) · [REQ-SET-002](../../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002) · [REQ-NOTI-002](../../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-002). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-003).

FE: [community/FollowControl.tsx](../../../../FE/src/features/community/FollowControl.tsx) · [community/createRelationshipStore.ts](../../../../FE/src/features/community/createRelationshipStore.ts). DB/읽기 포트: COM-01, SYS-01 / [DB-COM-01](DATABASE.md#db-com-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 작가 이메일 수신 관계 변경. 현재팔로우중인차단하지않은타writer. |
| 입력·검증·생략/null | operationId:UUID 필수. expectedRelationshipVersion:V; enabled:boolean필수. |
| 성공 필드 | Mutation<Relationship>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | writerFollow행만변경·version+1. 전역emailPreference/실제발송은다른책임. Follow=false이면on/off변경거절. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 처음Follow off,Refollow off,전역email off여도개별선택보존. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedRelationshipVersion": 1,
  "enabled": true
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 2,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "target": {
        "kind": "writer",
        "id": "00000031-0000-4000-8000-000000000001"
      },
      "active": true,
      "emailEnabled": true,
      "version": 2
    }
  }
}
```

실패 사례: unfollow된writer에enabled=true. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "FOLLOW_REQUIRED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-004"></a>

## API-COM-004 — 개인 음소거·차단·숨긴 글 조회

`GET /v1/me/moderation-preferences`

요구/기능: [REQ-SOC-003](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) · [REQ-DISC-005](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) · [REQ-SET-002](../../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-004).

FE: [moderation/types.ts](../../../../FE/src/features/moderation/types.ts) · [moderation/articleModeration.ts](../../../../FE/src/features/moderation/articleModeration.ts). DB/읽기 포트: COM-02~04 / [DB-COM-02](DATABASE.md#db-com-02).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 moderation 설정 조회. |
| 입력·검증·생략/null | query kind:mutes/blocks/hiddenStories 필수; targetKind?:writer/publication/story와targetIds?:UUID[] 묶음(1..100,cursor금지); cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<ModerationEntry> + complete:boolean; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 일반page complete는nextCursor=null일때true이나전체설정snapshot이라는뜻은아님. 명시 target query는 모든 ID 상태(version0 포함)를 반환한다. mutes는 writer/publication, blocks는 writer, hiddenStories는 story만 허용한다. 불일치 kind/targetKind는400이다. 개인필터판정은서버각query에서직접검사. |
| 검색·정렬·페이지 | mutes는catalog순서,blocks/hiddenStories는updatedAt ASC→typedkey,대상batch입력순서. |
| 수용·후속 실행 시나리오 | 부분page로차단없음오판금지;서버failclosed. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "kind": "blocks",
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
      "active": true,
      "version": 1,
      "hideOperationId": null,
      "scopeId": null
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true,
  "complete": true
}
```

실패 사례: kind="all". HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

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

<a id="api-com-005"></a>

## API-COM-005 — 작가·Publication 음소거 설정

`PUT /v1/me/mutes/{kind}/{targetId}`

요구/기능: [REQ-SOC-003](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-005).

FE: [moderation/types.ts](../../../../FE/src/features/moderation/types.ts) · [recommendations/RefineRecommendationsScreen.tsx](../../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx). DB/읽기 포트: COM-02, SYS-01 / [DB-COM-02](DATABASE.md#db-com-02).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 Mute 관계 변경. 유효writer/publication. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. muted:boolean; path kind:writer/publication,targetId:UUID. |
| 성공 필드 | Mutation<ModerationEntry>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 상태/version변경,추천무효화. 직접읽기/Follow/저장보존. 해제같은요청은토글아닌desiredfalse. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 음소거→직접본문허용→추천제외→해제후현재조회. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 0,
  "muted": true
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 1,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "target": {
        "kind": "writer",
        "id": "00000031-0000-4000-8000-000000000001"
      },
      "active": true,
      "version": 1,
      "hideOperationId": null,
      "scopeId": null
    }
  }
}
```

실패 사례: kind=topic. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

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

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-006"></a>

## API-COM-006 — 작가 차단·해제

`PUT /v1/me/blocks/{writerId}`

요구/기능: [REQ-SOC-003](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) · [REQ-SOC-007](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) · [REQ-SET-002](../../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-006).

FE: [moderation/types.ts](../../../../FE/src/features/moderation/types.ts) · [moderation/articleModeration.ts](../../../../FE/src/features/moderation/articleModeration.ts). DB/읽기 포트: COM-03, SYS-01 / [DB-COM-03](DATABASE.md#db-com-03).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 Block 관계 변경. 자기차단금지. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. blocked:boolean필수. |
| 성공 필드 | Mutation<ModerationEntry>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | Block/version원자. 해당viewer개인접근만변경,기존관계/저장/댓글보존. actorLock으로새상호작용과차단선형화. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | owner의응답subtree숨김은owner화면만,다른독자화면에전파하지않음. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 0,
  "blocked": true
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 1,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "target": {
        "kind": "writer",
        "id": "00000031-0000-4000-8000-000000000001"
      },
      "active": true,
      "version": 1,
      "hideOperationId": null,
      "scopeId": null
    }
  }
}
```

실패 사례: 본인writer차단. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "SELF_BLOCK_NOT_ALLOWED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-007"></a>

## API-COM-007 — Show less·Undo

`PUT /v1/me/hidden-stories/{storyId}`

요구/기능: [REQ-DISC-005](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005) · [REQ-DISC-001](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-007).

FE: [moderation/types.ts](../../../../FE/src/features/moderation/types.ts) · [feed/HomeFeedScreen.tsx](../../../../FE/src/features/feed/HomeFeedScreen.tsx). DB/읽기 포트: COM-04, LIB-09, SYS-01 / [DB-COM-04](DATABASE.md#db-com-04) · [DB-LIB-09](DATABASE.md#db-lib-09).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 HiddenStory 관계 변경. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. hidden:boolean,scopeId:UUID 필수; hidden=false일때 hideOperationId:UUID필수,true일때생략. |
| 성공 필드 | Mutation<ModerationEntry>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 동일scope/current hide명령을Undo하는새operation. ended는Undo불가지만hidden원본유지. scopeUUID만맞춘다른인증수명거절. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | hide→Undo→옛hide재전송=미복원,showless가bookmark/history삭제하지않음. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 0,
  "hidden": true,
  "scopeId": "00000012-0000-4000-8000-000000000001"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 1,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "target": {
        "kind": "story",
        "id": "00000002-0000-4000-8000-000000000001"
      },
      "active": true,
      "version": 1,
      "hideOperationId": "00000006-0000-4000-8000-000000000001",
      "scopeId": "00000012-0000-4000-8000-000000000001"
    }
  }
}
```

실패 사례: 옛hideOperationId의Undo. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "UNDO_INVALIDATED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-008"></a>

## API-COM-008 — 글·목록 박수 집계 조회

`GET /v1/reaction-targets/{kind}/{targetId}/claps`

요구/기능: [REQ-SOC-004](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-004) · [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-008).

FE: [reactions/types.ts](../../../../FE/src/features/reactions/types.ts). DB/읽기 포트: COM-05, CNT/LIB access / [DB-COM-05](DATABASE.md#db-com-05).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | guest/회원의현재story/list읽기. |
| 입력·검증·생략/null | path kind:story/list,targetId:UUID. |
| 성공 필드 | Clap; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 합계는모든실제기여SUM,mine만현재actor. Referencebaseline은StoryCard/referenceDisplay별도. ReadingList도본인만. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 총수와내기여분리;회원수/미수록독자명단추측없음. |

정상 입력 (query; path ID는 경로에 포함):

```json
{}
```

정상 200:

```json
{
  "target": {
    "kind": "story",
    "id": "00000002-0000-4000-8000-000000000001"
  },
  "mine": 1,
  "total": 1,
  "version": 1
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

<a id="api-com-009"></a>

## API-COM-009 — 박수 1회·내 기여 Undo

`POST /v1/reaction-targets/{kind}/{targetId}/clap-commands`

요구/기능: [REQ-SOC-004](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-004). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-009).

FE: [reactions/types.ts](../../../../FE/src/features/reactions/types.ts). DB/읽기 포트: COM-05, SYS-01 / [DB-COM-05](DATABASE.md#db-com-05).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 로그인·현재story/list읽기. |
| 입력·검증·생략/null | operationId:UUID 필수. expectedContributionVersion:V; action:addOne/resetMine. |
| 성공 필드 | Mutation<Clap>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 한operation당+1 또는mine전체0. version+1/receipt원자,다른actor총수보존. 빠른연속tap은FE순차명령/CAS,실패후반대toggle아님. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 동일operation100회재전송에도+1,reset뒤옛add미복원·타인기여보존. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedContributionVersion": 0,
  "action": "addOne"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 1,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "target": {
        "kind": "story",
        "id": "00000002-0000-4000-8000-000000000001"
      },
      "mine": 1,
      "total": 1,
      "version": 1
    }
  }
}
```

실패 사례: mine=50에서addOne. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "CLAP_LIMIT_REACHED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-010"></a>

## API-COM-010 — 토론 상태·관리 권한 조회

`GET /v1/discussions/{kind}/{targetId}`

요구/기능: [REQ-SOC-005](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006) · [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-010).

FE: [responses/types.ts](../../../../FE/src/features/responses/types.ts) · [responses/ResponsesPanel.tsx](../../../../FE/src/features/responses/ResponsesPanel.tsx). DB/읽기 포트: COM-06, CNT/LIB access / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | guest/회원,상위현재읽기가능. |
| 입력·검증·생략/null | path kind:story/list,targetId:UUID. |
| 성공 필드 | Discussion; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 무행가상open/idnull/version0,GET쓰지않음. owner도출,PublicationlistcanManage=false. rootCount는 현재 표시 경계의 미삭제 root 수다. 삭제 자리 row의 수와 분리한다. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | closed읽기유지/hidden일반0·관리권분리. |

정상 입력 (query; path ID는 경로에 포함):

```json
{}
```

정상 200:

```json
{
  "id": "00000008-0000-4000-8000-000000000001",
  "target": {
    "kind": "story",
    "id": "00000002-0000-4000-8000-000000000001"
  },
  "owner": {
    "kind": "writer",
    "id": "00000003-0000-4000-8000-000000000001",
    "name": "작성자",
    "handle": null,
    "photoAssetId": null,
    "avatarBundleKey": null,
    "verified": false
  },
  "state": "open",
  "version": 1,
  "responsesVersion": 1,
  "rootCount": 1,
  "referenceMissingRootCount": 0,
  "canWrite": true,
  "canManage": true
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

<a id="api-com-011"></a>

## API-COM-011 — 응답 루트·미리보기 조회

`GET /v1/discussions/{kind}/{targetId}/responses`

요구/기능: [REQ-SOC-005](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-SOC-009](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) · [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-011).

FE: [responses/responseRows.ts](../../../../FE/src/features/responses/responseRows.ts) · [responses/responseVisibility.ts](../../../../FE/src/features/responses/responseVisibility.ts). DB/읽기 포트: COM-06~09, COM-03 / [DB-COM-06](DATABASE.md#db-com-06) · [DB-COM-03](DATABASE.md#db-com-03).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 현재상위접근·조회자별응답표시조건. |
| 입력·검증·생략/null | path kind:story/list,targetId:UUID; query sort?:relevant/recent 기본relevant, preview?:boolean 기본false; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<Response> + discussion:Discussion; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | root만조회,삭제 root의 자리는 FE responseRows의 직접 자식 판정으로 유지한다(CONTRACTS의 표시 규칙 참조). hidden전체는items=[]/count0. preview=true는최대3,응답본문excerptOnly뒷부분창작없음. |
| 검색·정렬·페이지 | Relevant본인root→relevanceDESC→createdAtDESC→idASC,Recent시간/ID. discussionresponsesVersion와개인필터fingerprint. |
| 수용·후속 실행 시나리오 | ownerBlock과일반독자차이·deleted자리/childCount·rootcount를별도대조. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "sort": "relevant",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000005-0000-4000-8000-000000000001",
      "discussionId": "00000008-0000-4000-8000-000000000001",
      "parentId": null,
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "body": "잘 읽었습니다.",
      "quote": null,
      "deleted": false,
      "hidden": false,
      "createdAt": "2026-12-04T05:00:00.000Z",
      "editedAt": null,
      "dateLabel": null,
      "relevance": 0,
      "excerptOnly": false,
      "referenceClaps": null,
      "version": 1,
      "reaction": {
        "active": false,
        "total": 0,
        "version": 0
      },
      "childCount": 0,
      "canReply": true,
      "canEdit": true,
      "canDelete": true
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true,
  "discussion": {
    "id": "00000008-0000-4000-8000-000000000001",
    "target": {
      "kind": "story",
      "id": "00000002-0000-4000-8000-000000000001"
    },
    "owner": {
      "kind": "writer",
      "id": "00000003-0000-4000-8000-000000000001",
      "name": "작성자",
      "handle": null,
      "photoAssetId": null,
      "avatarBundleKey": null,
      "verified": false
    },
    "state": "open",
    "version": 1,
    "responsesVersion": 1,
    "rootCount": 1,
    "referenceMissingRootCount": 0,
    "canWrite": true,
    "canManage": true
  }
}
```

실패 사례: sort="popular". HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/sort",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-com-012"></a>

## API-COM-012 — 특정 부모 답글 조회

`GET /v1/responses/{responseId}/replies`

요구/기능: [REQ-SOC-005](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-009](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-012).

FE: [responses/responseRows.ts](../../../../FE/src/features/responses/responseRows.ts) · [responses/ResponsesPanel.tsx](../../../../FE/src/features/responses/ResponsesPanel.tsx). DB/읽기 포트: COM-06~09, COM-03 / [DB-COM-06](DATABASE.md#db-com-06) · [DB-COM-03](DATABASE.md#db-com-03).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 상위/조상의현재표시권한,삭제부모의기존자식읽기허용. |
| 입력·검증·생략/null | path responseId:UUID; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<Response>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 직접답글page,하위는별도동일API. FE첫1/+5·접기후1은표시상태. parent삭제는기존자식허용,hidden조상은404. |
| 검색·정렬·페이지 | createdAt DESC→id ASC;discussionresponsesVersion+개인필터fingerprint. |
| 수용·후속 실행 시나리오 | 접기로서버데이터삭제없음,숨긴조상우회없음. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "limit": 5
}
```

정상 200:

```json
{
  "items": [
    {
      "id": "00000052-0000-4000-8000-000000000001",
      "discussionId": "00000008-0000-4000-8000-000000000001",
      "parentId": "00000005-0000-4000-8000-000000000001",
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "body": "잘 읽었습니다.",
      "quote": null,
      "deleted": false,
      "hidden": false,
      "createdAt": "2026-12-04T05:00:00.000Z",
      "editedAt": null,
      "dateLabel": null,
      "relevance": 0,
      "excerptOnly": false,
      "referenceClaps": null,
      "version": 1,
      "reaction": {
        "active": false,
        "total": 0,
        "version": 0
      },
      "childCount": 0,
      "canReply": true,
      "canEdit": true,
      "canDelete": true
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

<a id="api-com-013"></a>

## API-COM-013 — 특정 응답·이동 맥락 조회

`GET /v1/responses/{responseId}`

요구/기능: [REQ-SOC-005](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-009](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) · [REQ-NOTI-001](../../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-013).

FE: [responses/ResponsesPanel.tsx](../../../../FE/src/features/responses/ResponsesPanel.tsx) · [notifications/types.ts](../../../../FE/src/features/notifications/types.ts). DB/읽기 포트: COM-06~09 / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 현재상위·조상·응답표시권한. |
| 입력·검증·생략/null | path responseId:UUID. |
| 성공 필드 | ResponseContext; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | rootpage에없어도직접ID로조회. 부모체인은root부터,삭제조상은자리로이동가능. NOT-002동일publicqueryport;조회자체알림read처리없음. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 차단/hidden직접이동거절;삭제부모아래정상응답목적지허용. |

정상 입력 (query; path ID는 경로에 포함):

```json
{}
```

정상 200:

```json
{
  "response": {
    "id": "00000005-0000-4000-8000-000000000001",
    "discussionId": "00000008-0000-4000-8000-000000000001",
    "parentId": null,
    "author": {
      "kind": "writer",
      "id": "00000003-0000-4000-8000-000000000001",
      "name": "작성자",
      "handle": null,
      "photoAssetId": null,
      "avatarBundleKey": null,
      "verified": false
    },
    "body": "잘 읽었습니다.",
    "quote": null,
    "deleted": false,
    "hidden": false,
    "createdAt": "2026-12-04T05:00:00.000Z",
    "editedAt": null,
    "dateLabel": null,
    "relevance": 0,
    "excerptOnly": false,
    "referenceClaps": null,
    "version": 1,
    "reaction": {
      "active": false,
      "total": 0,
      "version": 0
    },
    "childCount": 0,
    "canReply": true,
    "canEdit": true,
    "canDelete": true
  },
  "target": {
    "kind": "story",
    "id": "00000002-0000-4000-8000-000000000001"
  },
  "ancestorIds": []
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

<a id="api-com-014"></a>

## API-COM-014 — 댓글·답글 작성

`POST /v1/discussions/{kind}/{targetId}/responses`

요구/기능: [REQ-SOC-005](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-READ-004](../../FUNCTIONAL_SPEC/READING.md#req-read-004). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-014).

FE: [responses/ResponsesPanel.tsx](../../../../FE/src/features/responses/ResponsesPanel.tsx) · [responses/types.ts](../../../../FE/src/features/responses/types.ts). DB/읽기 포트: COM-06~08, SYS-01 / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 로그인·open·상위접근·직접부모비삭제/비숨김/동일discussion. owner조상Block경계. |
| 입력·검증·생략/null | operationId:UUID 필수. body:Text raw<=5000UTF16·trimnonblank; parentId:UUID? 필수(rootnull), quote:Passage? 필수. bodyNFC변경없음. |
| 성공 필드 | Mutation<Response>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | discussion없으면생성,현재state/parent검증후response+선택quote원자. quote는같은Storydiscussion만. 생성id서버발급/receipt연결,notificationevent후속. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 같은create유실재전송1개;parent삭제/토론closed먼저확정시409 RESPONSE_NOT_WRITABLE;삭제조상아래정상child새답글허용. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "body": "잘 읽었습니다.",
  "parentId": null,
  "quote": null
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 1,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "id": "00000005-0000-4000-8000-000000000001",
      "discussionId": "00000008-0000-4000-8000-000000000001",
      "parentId": null,
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "body": "잘 읽었습니다.",
      "quote": null,
      "deleted": false,
      "hidden": false,
      "createdAt": "2026-12-04T05:00:00.000Z",
      "editedAt": null,
      "dateLabel": null,
      "relevance": 0,
      "excerptOnly": false,
      "referenceClaps": null,
      "version": 1,
      "reaction": {
        "active": false,
        "total": 0,
        "version": 0
      },
      "childCount": 0,
      "canReply": true,
      "canEdit": true,
      "canDelete": true
    }
  }
}
```

실패 사례: body="   ". HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/body",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-015"></a>

## API-COM-015 — 본인 응답 편집

`PATCH /v1/responses/{responseId}`

요구/기능: [REQ-SOC-005](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-015).

FE: [responses/ResponsesPanel.tsx](../../../../FE/src/features/responses/ResponsesPanel.tsx) · [responses/data/createMockResponseSource.ts](../../../../FE/src/features/responses/data/createMockResponseSource.ts). DB/읽기 포트: COM-06~08, SYS-01 / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 본인응답·상위접근·open·개별비삭제/비숨김. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. body:Text필수raw<=5000UTF16·trimnonblank. quote/author/parent필드제공거절. |
| 성공 필드 | Mutation<Response>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | body만trim저장·editedAt·responseversion/responseQueryversion증가. quote고정. Cancel은미제출,닫힌토론에서재시도자동새create없음. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 편집시원래quote유지,타인편집403·closed/hidden409. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 1,
  "body": "내용을 고쳤습니다."
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 2,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "id": "00000005-0000-4000-8000-000000000001",
      "discussionId": "00000008-0000-4000-8000-000000000001",
      "parentId": null,
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "body": "내용을 고쳤습니다.",
      "quote": null,
      "deleted": false,
      "hidden": false,
      "createdAt": "2026-12-04T05:00:00.000Z",
      "editedAt": "2026-12-04T05:00:00.000Z",
      "dateLabel": null,
      "relevance": 0,
      "excerptOnly": false,
      "referenceClaps": null,
      "version": 2,
      "reaction": {
        "active": false,
        "total": 0,
        "version": 0
      },
      "childCount": 0,
      "canReply": true,
      "canEdit": true,
      "canDelete": true
    }
  }
}
```

실패 사례: quote=null추가제출. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/quote",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-016"></a>

## API-COM-016 — 본인 응답 삭제

`DELETE /v1/responses/{responseId}`

요구/기능: [REQ-SOC-005](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-SOC-008](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-008). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-016).

FE: [responses/data/createMockResponseSource.ts](../../../../FE/src/features/responses/data/createMockResponseSource.ts). DB/읽기 포트: COM-06~09, SYS-01 / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 본인·상위접근·개별비삭제/비숨김. 전체closed/hidden만으로금지하지않음. |
| 입력·검증·생략/null | body 없음. 헤더 매핑: operationId → `Idempotency-Key`, expectedVersion → `X-Expected-Version`. [전송 규약](CONTRACTS.md#delete-transport)을 적용한다. operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. |
| 성공 필드 | Mutation<Response>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | body=null·quote삭제·reaction모든유효기여false/version증가. parent/author/자식보존. 자식없으면일반row제외. 기존성공receipt먼저처리. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 동시새reply는discussionlock후직접parent현재삭제검사;삭제자리작성자남음. |

정상 입력 (전송 헤더를 JSON 객체로 표기; 실제 DELETE body는 없음):

```json
{
  "Idempotency-Key": "00000006-0000-4000-8000-000000000001",
  "X-Expected-Version": 1
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 2,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "id": "00000005-0000-4000-8000-000000000001",
      "discussionId": "00000008-0000-4000-8000-000000000001",
      "parentId": null,
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "body": null,
      "quote": null,
      "deleted": true,
      "hidden": false,
      "createdAt": "2026-12-04T05:00:00.000Z",
      "editedAt": null,
      "dateLabel": null,
      "relevance": 0,
      "excerptOnly": false,
      "referenceClaps": null,
      "version": 2,
      "reaction": {
        "active": false,
        "total": 0,
        "version": 0
      },
      "childCount": 0,
      "canReply": false,
      "canEdit": false,
      "canDelete": false
    }
  }
}
```

실패 사례: 타인응답삭제. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "ACTION_NOT_ALLOWED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-017"></a>

## API-COM-017 — 타인 응답 반응 설정

`PUT /v1/responses/{responseId}/my-reaction`

요구/기능: [REQ-SOC-008](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-008) · [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-017).

FE: [responses/types.ts](../../../../FE/src/features/responses/types.ts) · [responses/data/createMockResponseSource.ts](../../../../FE/src/features/responses/data/createMockResponseSource.ts). DB/읽기 포트: COM-06/07/09, SYS-01 / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 로그인·타인응답·상위접근·개별비삭제/비숨김. 전체closed/hidden일괄금지안함. |
| 입력·검증·생략/null | operationId:UUID 필수. expectedContributionVersion:V; active:boolean필수. |
| 성공 필드 | Mutation<ResponseReaction>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | reaction자연키+CAS,discussionresponsesVersion증가. 본인반응금지;응답version자체는본문/visibility변경때만증가. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 글50회clap과구분;반복동일on1개·삭제경합후active효력0. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedContributionVersion": 0,
  "active": true
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 1,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "active": true,
      "total": 1,
      "version": 1
    }
  }
}
```

실패 사례: 본인응답에active=true. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "SELF_REACTION_NOT_ALLOWED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-018"></a>

## API-COM-018 — 토론 open·closed·hidden 변경

`PUT /v1/discussions/{kind}/{targetId}/state`

요구/기능: [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-018).

FE: [responses/types.ts](../../../../FE/src/features/responses/types.ts) · [responses/ResponsesPanel.tsx](../../../../FE/src/features/responses/ResponsesPanel.tsx). DB/읽기 포트: COM-06, SYS-01 / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | Story author/개인List owner,Publication관리없음. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. state:open/closed/hidden필수. |
| 성공 필드 | Mutation<Discussion>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | discussionstateCAS,무행은expected0/생성. Response삭제없음. open재개가개별hidden/ownerBlock를해제하지않음. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | closed기존표시유지·create/edit금지·delete/react별도허용,hidden목록비노출. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 1,
  "state": "closed"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 2,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "id": "00000008-0000-4000-8000-000000000001",
      "target": {
        "kind": "story",
        "id": "00000002-0000-4000-8000-000000000001"
      },
      "owner": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "state": "closed",
      "version": 2,
      "responsesVersion": 1,
      "rootCount": 1,
      "referenceMissingRootCount": 0,
      "canWrite": false,
      "canManage": true
    }
  }
}
```

실패 사례: 일반방문자state변경. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "ACTION_NOT_ALLOWED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-019"></a>

## API-COM-019 — 응답 숨김·해제

`PUT /v1/responses/{responseId}/visibility`

요구/기능: [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-SOC-009](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-019).

FE: [responses/responseVisibility.ts](../../../../FE/src/features/responses/responseVisibility.ts) · [responses/ResponsesPanel.tsx](../../../../FE/src/features/responses/ResponsesPanel.tsx). DB/읽기 포트: COM-06/07, SYS-01 / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 현재토론owner·존재비삭제response. ownerBlock와관리권분리. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. hidden:boolean필수. |
| 성공 필드 | Mutation<Response>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 개별hidden/version+discussionresponsesVersion. 하위표시제외는파생이며각child.hidden원본을true로복제안함. 해제는자식독립hidden보존. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | parentunhide뒤자식개별hidden유지;Block이관리해제를막지않음. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 1,
  "hidden": true
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 2,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "id": "00000005-0000-4000-8000-000000000001",
      "discussionId": "00000008-0000-4000-8000-000000000001",
      "parentId": null,
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "body": "잘 읽었습니다.",
      "quote": null,
      "deleted": false,
      "hidden": true,
      "createdAt": "2026-12-04T05:00:00.000Z",
      "editedAt": null,
      "dateLabel": null,
      "relevance": 0,
      "excerptOnly": false,
      "referenceClaps": null,
      "version": 2,
      "reaction": {
        "active": false,
        "total": 0,
        "version": 0
      },
      "childCount": 0,
      "canReply": false,
      "canEdit": false,
      "canDelete": false
    }
  }
}
```

실패 사례: 삭제된response숨김해제. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "RESPONSE_REMOVED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-020"></a>

## API-COM-020 — Hidden responses 조회

`GET /v1/discussions/{kind}/{targetId}/hidden-responses`

요구/기능: [REQ-SOC-006](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-020).

FE: [responses/ResponsesPanel.tsx](../../../../FE/src/features/responses/ResponsesPanel.tsx) · [responses/responseVisibility.ts](../../../../FE/src/features/responses/responseVisibility.ts). DB/읽기 포트: COM-06/07 / [DB-COM-06](DATABASE.md#db-com-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 현재토론owner만. |
| 입력·검증·생략/null | path kind:story/list,targetId:UUID; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<Response>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | explicit hidden=true·nondeleted항목만관리목록. parent관계제공하되Block으로만가려진row를hidden원본으로만들지않음. 전체discussionhidden이어도관리허용. |
| 검색·정렬·페이지 | createdAt DESC→id ASC;responsequeryversion. |
| 수용·후속 실행 시나리오 | 숨긴parent아래별도hiddenchild관리/해제,소유자작성자권한교차금지. |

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
      "id": "00000005-0000-4000-8000-000000000001",
      "discussionId": "00000008-0000-4000-8000-000000000001",
      "parentId": null,
      "author": {
        "kind": "writer",
        "id": "00000003-0000-4000-8000-000000000001",
        "name": "작성자",
        "handle": null,
        "photoAssetId": null,
        "avatarBundleKey": null,
        "verified": false
      },
      "body": "잘 읽었습니다.",
      "quote": null,
      "deleted": false,
      "hidden": true,
      "createdAt": "2026-12-04T05:00:00.000Z",
      "editedAt": null,
      "dateLabel": null,
      "relevance": 0,
      "excerptOnly": false,
      "referenceClaps": null,
      "version": 1,
      "reaction": {
        "active": false,
        "total": 0,
        "version": 0
      },
      "childCount": 0,
      "canReply": false,
      "canEdit": false,
      "canDelete": false
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: 일반독자관리조회. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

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

<a id="api-com-021"></a>

## API-COM-021 — 신고와 선택적 차단 접수

`POST /v1/me/reports`

요구/기능: [REQ-SOC-007](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) · [REQ-SOC-003](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-021).

FE: [moderation/types.ts](../../../../FE/src/features/moderation/types.ts). DB/읽기 포트: COM-03/10 / [DB-COM-03](DATABASE.md#db-com-03).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 로그인·현재유효대상·noself. alsoBlock은실제writer존재시만. |
| 입력·검증·생략/null | operationId:UUID 필수. target:Target(story/writer/list/response); parent?:Target(story/list)는response만필수; reason:spam/harassment/rulesViolation/aiGenerated; details?:Text raw<=2000UTF16 기본빈문자열; alsoBlock:boolean; expectedBlockVersion?:V는alsoBlock=true일때필수. |
| 성공 필드 | ReportResult + replayed:boolean; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | FE Spam/Harassment/Rules violation/AI-generated를명시enum매핑. parent실제discussion검사,writer서버도출. report와원하는Block(true)같은TX,새차단CAS경합은전부rollback. 중복전송최초차단결과만조회. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 다른parent응답신고거절·신고후Unblock뒤replay재차단없음·접수≠제재. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "target": {
    "kind": "story",
    "id": "00000022-0000-4000-8000-000000000001"
  },
  "reason": "spam",
  "details": "",
  "alsoBlock": false
}
```

정상 200:

```json
{
  "id": "00000051-0000-4000-8000-000000000001",
  "operationId": "00000006-0000-4000-8000-000000000001",
  "state": "accepted",
  "blockedWriterId": null,
  "createdAt": "2026-12-04T05:00:00.000Z",
  "replayed": false
}
```

실패 사례: alsoBlock=true인데Publication소유목록. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/alsoBlock",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-com-022"></a>

## API-COM-022 — 신고 명령 확정 결과 조회

`GET /v1/me/report-operations/{operationId}`

요구/기능: [REQ-SOC-007](../../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007). [기존 윤곽](../../API_OUTLINE/COMMUNITY.md#api-com-022).

FE: [moderation/types.ts](../../../../FE/src/features/moderation/types.ts). DB/읽기 포트: COM-10 / [DB-COM-10](DATABASE.md#db-com-10).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인이 접수한 신고의 결과 조회. report.actor만. |
| 입력·검증·생략/null | path operationId:UUID. |
| 성공 필드 | ReportResult; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 없거나타인명령404 OPERATION_NOT_FOUND. 아직없다는조회는늦은POST실패확정이아니므로원래명령으로재전송. details/대상원문반환안함. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 조회로차단/접수재실행없음,최초blockedWriterId와현재Block구분. |

정상 입력 (query; path ID는 경로에 포함):

```json
{}
```

정상 200:

```json
{
  "id": "00000051-0000-4000-8000-000000000001",
  "operationId": "00000006-0000-4000-8000-000000000001",
  "state": "accepted",
  "blockedWriterId": null,
  "createdAt": "2026-12-04T05:00:00.000Z"
}
```

실패 사례: 존재하지않는신고operation. HTTP 404; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "OPERATION_NOT_FOUND",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "checkOperation"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

## 서비스7 COM-007 실행 연결 — 2026-12-09

[구현·검증 기록](../../../../TODO/BACKEND_HIDDEN_STORY_RESULT.md)을 따른다. 새 명령은 actor→scope→현재 Story→HiddenStory→receipt 순서로 잠금/확정하며 Block과 같은 actor 잠금을 사용한다. 새 hidden=true 승인 명령은 같은 active 상태라도 새로운 hideOperationId/scopeId를 갖고 버전·시각을 갱신한다. Undo는 현재 특정 숨김과 같은 scope를 검사한다. replay는 같은 인증 수명 안에서 종료 후에도 과거 성공을 확인하지만 재적용하지 않는다. 현재 Story 접근 불가면 current.unavailable, 개인 필터 장애면503이며 memberOnly 표시·Mute/Hidden 자체로 새 읽기 금지를 만들지 않는다. 공통 SCOPE_ENDED/RESOURCE_UNAVAILABLE·기존 UNDO_INVALIDATED와 원본 OpenAPI를 유지한다. COM-004 관리 조회는 Undo 권한과 별개다.
