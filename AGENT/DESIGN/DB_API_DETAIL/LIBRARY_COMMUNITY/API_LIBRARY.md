# 목록·강조·읽기 기록 — API 상세

[영역 기준](../LIBRARY_COMMUNITY.md) · [공통 타입/DTO](CONTRACTS.md#dto) · [오류·수명](CONTRACTS.md#errors) · [DB](DATABASE.md)

모든 필드는 [필수·null·생략 규약](CONTRACTS.md#types)을 적용한다. 아래 정상/실패 JSON은 설명 예시이며 실제 호출 결과가 아니다. `.invalid` 주소·EXAMPLE_SIGNATURE·REDACTED는 비운영 예시다. GET 예시 입력 JSON은 **query 설명**이지 GET body가 아니다. 전송 body가 없는 조회는 빈 객체를 보내지 않는다. 모든 변경은 기본200, 조회200.

<a id="api-lib-001"></a>

## API-LIB-001 — 내 목록과 북마크 상태 조회

`GET /v1/me/lists`

요구/기능: [REQ-LIST-001](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-002](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-001).

FE: [bookmarks/LibraryScreen.tsx](../../../../FE/src/features/bookmarks/LibraryScreen.tsx) · [bookmarks/SaveToListSheet.tsx](../../../../FE/src/features/bookmarks/SaveToListSheet.tsx). DB/읽기 포트: LIB-01/02, QRY-02 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 소유 목록 조회. |
| 입력·검증·생략/null | query storyId?:UUID; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<List> + memberships:ListMembership[]; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | storyId 미지정이면 memberships=[]; 지정하면 해당 page 목록의 소속을 제공하되 bookmarked union은 LIB-014에서 별도 전체 조회. bootstrap Reading list 초기화, GET 쓰기 없음. |
| 검색·정렬·페이지 | Reading 먼저→custom createdAt ASC,id ASC; snapshot은 목록 구성/메타 fingerprint. |
| 수용·후속 실행 시나리오 | 전체 목록페이지 밖의 소속도 LIB-014 union에 포함; 조회 실패를 전체 미저장으로 바꾸지 않음. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "storyId": "00000002-0000-4000-8000-000000000001",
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
      "canManage": true,
      "saved": false,
      "savedVersion": 0,
      "saveCount": 0,
      "referenceDisplay": null
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true,
  "memberships": [
    {
      "listId": "00000004-0000-4000-8000-000000000001",
      "compositionVersion": 2,
      "incarnation": "00000041-0000-4000-8000-000000000001",
      "itemVersion": 1
    }
  ]
}
```

실패 사례: limit=0. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/limit",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-lib-002"></a>

## API-LIB-002 — 목록 상세·현재 권한 조회

`GET /v1/lists/{listId}`

요구/기능: [REQ-LIST-002](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) · [REQ-LIST-005](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-002).

FE: [bookmarks/LibraryScreen.tsx](../../../../FE/src/features/bookmarks/LibraryScreen.tsx) · [public-lists/PublicListScreen.tsx](../../../../FE/src/features/public-lists/PublicListScreen.tsx). DB/읽기 포트: LIB-01/02/03, COM-03 / [DB-LIB-01](DATABASE.md#db-lib-01) · [DB-COM-03](DATABASE.md#db-com-03).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | guest/회원. 현재 목록 public 또는 본인 private; owner writer Block과 삭제를 검사. |
| 입력·검증·생략/null | path listId:UUID 필수. query view?:library/public; 기본은 owner면library, 그 외public. library는 소유자만. |
| 성공 필드 | List; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | current owner/kind/visibility·개인 savedVersion 제공. canManage는 서버 현재 판정. Reading list는 항상 private. count는 owner 구성수/방문자 접근가능수. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 방문자는 private 정보를 못 받고, 소유자는 기본 목록 항목 편집 가능. canManage=true를 다음 쓰기의 권한 증명으로 재사용하지 않음. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "view": "library"
}
```

정상 200:

```json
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
  "canManage": true,
  "saved": false,
  "savedVersion": 0,
  "saveCount": 0,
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

<a id="api-lib-003"></a>

## API-LIB-003 — 목록 항목·메모·순서 조회

`GET /v1/lists/{listId}/items`

요구/기능: [REQ-LIST-001](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-003](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-003) · [REQ-LIST-004](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004) · [REQ-LIST-005](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-003).

FE: [bookmarks/ReorderListEditor.tsx](../../../../FE/src/features/bookmarks/ReorderListEditor.tsx) · [public-lists/PublicListScreen.tsx](../../../../FE/src/features/public-lists/PublicListScreen.tsx). DB/읽기 포트: LIB-01/02 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | guest/회원. 현재 목록 public 또는 본인 private; owner writer Block과 삭제를 검사. |
| 입력·검증·생략/null | path listId:UUID; query view?:library/public (기본 owner=library/그 외public); projection?:cards/ids 기본cards; cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<ListItem> 또는 Page<UUID>, compositionVersion:V, version:V; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | projection=ids와 view=library는 소유자만, 모든 활성 storyId를 페이지로 제공. view=public은 소유자 조회여도 Unlisted 카드를 해당 글의 저자에게만 표시한다. 직접 Unlisted 링크 읽기와 공개 목록 경로를 구분한다. 카드 page와 무관하게 동일 composition snapshot의 끝까지 수집 후 reorder. owner unavailable은 ID/position/자기 note 유지, 방문자는 해당항목제외. |
| 검색·정렬·페이지 | position ASC→storyId ASC. fingerprint에 compositionVersion·note/version·접근조건 포함. |
| 수용·후속 실행 시나리오 | 추가/제거 뒤 다른 page 혼합 차단, 전체집합 ID 수집 후만 순열제출. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "projection": "cards",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "storyId": "00000002-0000-4000-8000-000000000001",
      "incarnation": "00000041-0000-4000-8000-000000000001",
      "position": 0,
      "note": null,
      "version": 1,
      "story": {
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
        "bookmarked": true,
        "viewed": false
      },
      "availability": "available"
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true,
  "compositionVersion": 2,
  "version": 2
}
```

실패 사례: 다른snapshot의cursor와변경목록으로다음page. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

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

<a id="api-lib-004"></a>

## API-LIB-004 — 일반 목록 생성

`POST /v1/me/lists`

요구/기능: [REQ-LIST-001](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-002](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-004).

FE: [bookmarks/ListEditorSheet.tsx](../../../../FE/src/features/bookmarks/ListEditorSheet.tsx) · [bookmarks/validateListName.ts](../../../../FE/src/features/bookmarks/validateListName.ts). DB/읽기 포트: LIB-01, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인이 새 custom 목록의 소유자가 된다. 기존 목록 소유를 요구하지 않으며 Publication 관리권은 부여하지 않는다. |
| 입력·검증·생략/null | operationId:UUID 필수. name:Text 필수(NFC/trim/공백통합1..60코드포인트); description?:Text 기본빈문자열(NFC<=280); visibility?:public/private 기본public; null불가. |
| 성공 필드 | Mutation<List>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | name_key는locale독립Unicode소문자, 소유자내중복·예약어두개검사. actor잠금과unique경쟁검사. 생성리스트id는receipt.result_id. 시트안성공목록은SaveToCancel뒤유지. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 예약어·정규화·emoji60경계·동시동명409 LIST_NAME_CONFLICT·유실동일ID·생성후SaveToCancel을대조. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "name": "경제 읽기",
  "description": "",
  "visibility": "public"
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
      "version": 1,
      "metadataVersion": 1,
      "compositionVersion": 1,
      "publicEpoch": 1,
      "itemCount": 0,
      "updatedAt": "2026-12-04T05:00:00.000Z",
      "canManage": true,
      "saved": false,
      "savedVersion": 0,
      "saveCount": 0,
      "referenceDisplay": null
    }
  }
}
```

실패 사례: name=" Reading   LIST ". HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/name",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-005"></a>

## API-LIB-005 — 목록 이름·설명 저장

`PATCH /v1/lists/{listId}`

요구/기능: [REQ-LIST-002](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-005).

FE: [bookmarks/ListEditorSheet.tsx](../../../../FE/src/features/bookmarks/ListEditorSheet.tsx) · [bookmarks/validateListName.ts](../../../../FE/src/features/bookmarks/validateListName.ts). DB/읽기 포트: LIB-01, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인. 목록 변경은 현재 ownerUserId=actor인 활성 목록. Publication 관리권 없음. reading 거절. |
| 입력·검증·생략/null | operationId:UUID 필수. expectedVersion:V=metadataVersion; name?:Text, description?:Text; 최소하나필수/null불가. name/description검증LIB-004. |
| 성공 필드 | Mutation<List>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | PATCH 생략필드는유지. metadata CAS 후전체version증가,기존항목/note/epoch보존. 동일내용은updatedAt표시시각유지. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | name만저장해description/소속을덮지않음;다른기기metadata충돌은로컬초안보존. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 1,
  "description": "함께 읽는 글"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 3,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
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
      "description": "함께 읽는 글",
      "visibility": "public",
      "version": 3,
      "metadataVersion": 2,
      "compositionVersion": 2,
      "publicEpoch": 1,
      "itemCount": 1,
      "updatedAt": "2026-12-04T05:00:00.000Z",
      "canManage": true,
      "saved": false,
      "savedVersion": 0,
      "saveCount": 0,
      "referenceDisplay": null
    }
  }
}
```

실패 사례: expectedVersion을 이전 값으로 제출. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VERSION_CONFLICT",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-006"></a>

## API-LIB-006 — 일반 목록 삭제

`DELETE /v1/lists/{listId}`

요구/기능: [REQ-LIST-002](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) · [REQ-LIST-005](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-MEDIA-002](../../FUNCTIONAL_SPEC/MEDIA.md#req-media-002) · [REQ-MEDIA-003](../../FUNCTIONAL_SPEC/MEDIA.md#req-media-003). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-006).

FE: [bookmarks/LibraryScreen.tsx](../../../../FE/src/features/bookmarks/LibraryScreen.tsx) · [public-lists/createPublicListStore.ts](../../../../FE/src/features/public-lists/createPublicListStore.ts). DB/읽기 포트: LIB-01~04, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인. 목록 변경은 현재 ownerUserId=actor인 활성 목록. Publication 관리권 없음. reading 삭제불가. 확인 후 제출. |
| 입력·검증·생략/null | body 없음. 헤더 매핑: operationId → `Idempotency-Key`, expectedVersion → `X-Expected-Version`. [전송 규약](CONTRACTS.md#delete-transport)을 적용한다. operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. |
| 성공 필드 | Mutation<List>(deleted current); 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | expectedVersion=list전체. list tombstone+metadata/composition/전체version+publicEpoch,항목/note/Undo payload종결. 원문·타목록·discussion/report원본보존,모든일반접근차단. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 삭제후reorder/note/Undo거절,동일삭제유실확인은성공1회. 재공개/복원API없음. |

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
    "status": "deleted",
    "id": "00000004-0000-4000-8000-000000000001"
  }
}
```

실패 사례: 기본Reading list 삭제. HTTP 403; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "PROTECTED_READING_LIST",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-007"></a>

## API-LIB-007 — 목록 공개 범위 변경

`PUT /v1/lists/{listId}/visibility`

요구/기능: [REQ-LIST-005](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-007).

FE: [bookmarks/LibraryScreen.tsx](../../../../FE/src/features/bookmarks/LibraryScreen.tsx) · [public-lists/createPublicListStore.ts](../../../../FE/src/features/public-lists/createPublicListStore.ts). DB/읽기 포트: LIB-01/03, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인. 목록 변경은 현재 ownerUserId=actor인 활성 목록. Publication 관리권 없음. custom만. |
| 입력·검증·생략/null | operationId:UUID 필수. expectedVersion:V=metadataVersion; visibility:public/private 필수. |
| 성공 필드 | Mutation<List>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 실제public→private는epoch+1. 같은값명령은epoch불변. 모든SavedList효력은epoch/currentaccess로즉시철회. 대량saver수정lock없음. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | private→public에서옛SavedList표시미복원,전환전started-save는list잠금뒤현재epoch검사. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 1,
  "visibility": "private"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 3,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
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
      "visibility": "private",
      "version": 3,
      "metadataVersion": 2,
      "compositionVersion": 2,
      "publicEpoch": 2,
      "itemCount": 1,
      "updatedAt": "2026-12-04T05:00:00.000Z",
      "canManage": true,
      "saved": false,
      "savedVersion": 0,
      "saveCount": 0,
      "referenceDisplay": null
    }
  }
}
```

실패 사례: expectedVersion을 이전 값으로 제출. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VERSION_CONFLICT",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-008"></a>

## API-LIB-008 — 목록에 글 추가

`PUT /v1/lists/{listId}/items/{storyId}`

요구/기능: [REQ-LIST-001](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-004](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-008).

FE: [bookmarks/SaveToListSheet.tsx](../../../../FE/src/features/bookmarks/SaveToListSheet.tsx) · [bookmarks/createUserListStore.ts](../../../../FE/src/features/bookmarks/createUserListStore.ts). DB/읽기 포트: LIB-01/02/04, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인. 목록 변경은 현재 ownerUserId=actor인 활성 목록. Publication 관리권 없음. Story 현재읽기가능. |
| 입력·검증·생략/null | operationId:UUID 필수. present:boolean 반드시true; expectedCompositionVersion:V 필수. |
| 성공 필드 | Mutation<ItemChange>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 현재순서끝에추가,새incarnation. 이미활성이면note/position유지. 어떤새소속명령도그pair의옛removal무효화. list composition+전체version증가,같은활성값은composition불변. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 서로다른목록성공분독립;같은글재추가뒤옛Undo가메모를덮지않음. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "present": true,
  "expectedCompositionVersion": 1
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
      "version": 2,
      "listId": "00000004-0000-4000-8000-000000000001",
      "compositionVersion": 2,
      "item": {
        "storyId": "00000002-0000-4000-8000-000000000001",
        "incarnation": "00000041-0000-4000-8000-000000000001",
        "position": 0,
        "note": null,
        "version": 1,
        "story": {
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
          "bookmarked": true,
          "viewed": false
        },
        "availability": "available"
      },
      "removalId": null
    }
  }
}
```

실패 사례: present=false. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/present",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-009"></a>

## API-LIB-009 — 목록 항목 제거·복구 근거 발급

`DELETE /v1/lists/{listId}/items/{storyId}`

요구/기능: [REQ-LIST-001](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-004](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-009).

FE: [bookmarks/createUserListStore.ts](../../../../FE/src/features/bookmarks/createUserListStore.ts) · [bookmarks/LibraryScreen.tsx](../../../../FE/src/features/bookmarks/LibraryScreen.tsx). DB/읽기 포트: LIB-01/02/04/09, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인. 목록 변경은 현재 ownerUserId=actor인 활성 목록. Publication 관리권 없음. 원문미가용이어도본인소속제거허용. |
| 입력·검증·생략/null | body 없음. 헤더 매핑: operationId → `Idempotency-Key`, expectedCompositionVersion → `X-Expected-Composition-Version`, incarnation → `X-Item-Incarnation`, scopeId → `X-Library-Scope-Id`. X-Library-Scope-Id 생략=scopeId null(Undo 없음); 빈 값/문자열 null 거절. [전송 규약](CONTRACTS.md#delete-transport)을 적용한다. operationId:UUID 필수. expectedCompositionVersion:V; incarnation:UUID; scopeId:UUID? 필수. null=일반해제/Undo없음. |
| 성공 필드 | Mutation<ItemChange>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 현재incarnation/CAS검사. scope가active인경우메모/이웃/index를LIB-04에저장. 항목삭제/위치재배치/버전/receipt원자. nullscope이면removalId=null. 재시도같은removal을돌려주되종결된snapshot은복원하지않음. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 메모/이웃확정+제거원자,응답유실같은receipt,삭제원문에도제거가능. |

정상 입력 (전송 헤더를 JSON 객체로 표기; 실제 DELETE body는 없음):

```json
{
  "Idempotency-Key": "00000006-0000-4000-8000-000000000001",
  "X-Expected-Composition-Version": 2,
  "X-Item-Incarnation": "00000041-0000-4000-8000-000000000001",
  "X-Library-Scope-Id": "00000012-0000-4000-8000-000000000001"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 3,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "version": 3,
      "listId": "00000004-0000-4000-8000-000000000001",
      "compositionVersion": 3,
      "item": null,
      "removalId": "00000042-0000-4000-8000-000000000001"
    }
  }
}
```

실패 사례: 제거후재추가된다른incarnation으로제거. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "ITEM_CHANGED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-010"></a>

## API-LIB-010 — 동일 항목 제거 Undo

`POST /v1/lists/{listId}/item-restorations`

요구/기능: [REQ-LIST-004](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-010).

FE: [bookmarks/createUserListStore.ts](../../../../FE/src/features/bookmarks/createUserListStore.ts). DB/읽기 포트: LIB-01/02/04/09, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인. 목록 변경은 현재 ownerUserId=actor인 활성 목록. Publication 관리권 없음. receipt의actor/Auth세션/scope현재일치. |
| 입력·검증·생략/null | operationId:UUID 필수. removalId:UUID, scopeId:UUID 필수; note/position/storyId 입력금지. |
| 성공 필드 | Mutation<ItemChange>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | active removal의신뢰snapshot만복구. next앞→prev뒤→oldindex상한,현재다른항목메모보존. 복구새incarnation·receipt소비원자. 같은restore명령은한효과,다른명령으로이미restored면기존결과확인. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 새add우선시기존메모보존,동시Undo1회,다운로드파일복원없음. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "removalId": "00000042-0000-4000-8000-000000000001",
  "scopeId": "00000012-0000-4000-8000-000000000001"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 4,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "version": 4,
      "listId": "00000004-0000-4000-8000-000000000001",
      "compositionVersion": 4,
      "item": {
        "storyId": "00000002-0000-4000-8000-000000000001",
        "incarnation": "00000043-0000-4000-8000-000000000001",
        "position": 0,
        "note": null,
        "version": 1,
        "story": {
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
          "bookmarked": true,
          "viewed": false
        },
        "availability": "available"
      },
      "removalId": null
    }
  }
}
```

실패 사례: 재추가/종료scope의removalId로Undo. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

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

<a id="api-lib-011"></a>

## API-LIB-011 — 목록 항목 메모 저장

`PUT /v1/lists/{listId}/items/{storyId}/note`

요구/기능: [REQ-LIST-003](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-003). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-011).

FE: [bookmarks/ListNoteSheet.tsx](../../../../FE/src/features/bookmarks/ListNoteSheet.tsx). DB/읽기 포트: LIB-01/02, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인. 목록 변경은 현재 ownerUserId=actor인 활성 목록. Publication 관리권 없음. |
| 입력·검증·생략/null | operationId:UUID 필수. incarnation:UUID, expectedItemVersion:V, text:Text 필수. NFC UTF-8<=32768bytes, 공백뿐이면제거/null저장. |
| 성공 필드 | Mutation<ItemChange>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | itemversion CAS+list전체version증가,compositionVersion불변. 원래노트공백/줄바꿈보존,trim은빈여부판정만. 공개목록방문자에게메모표시. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 메모공백제거·Cancel·제출후Close·항목제거경합409 ITEM_CHANGED·타목록노트독립. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "incarnation": "00000041-0000-4000-8000-000000000001",
  "expectedItemVersion": 1,
  "text": "경제 메모"
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 3,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "version": 3,
      "listId": "00000004-0000-4000-8000-000000000001",
      "compositionVersion": 2,
      "item": {
        "storyId": "00000002-0000-4000-8000-000000000001",
        "incarnation": "00000041-0000-4000-8000-000000000001",
        "position": 0,
        "note": "경제 메모",
        "version": 2,
        "story": {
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
          "bookmarked": true,
          "viewed": false
        },
        "availability": "available"
      },
      "removalId": null
    }
  }
}
```

실패 사례: text=null. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/text",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-012"></a>

## API-LIB-012 — 목록 전체 순서 저장

`PUT /v1/lists/{listId}/item-order`

요구/기능: [REQ-LIST-003](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-003). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-012).

FE: [bookmarks/ReorderListEditor.tsx](../../../../FE/src/features/bookmarks/ReorderListEditor.tsx) · [bookmarks/createUserListStore.ts](../../../../FE/src/features/bookmarks/createUserListStore.ts). DB/읽기 포트: LIB-01/02, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인. 목록 변경은 현재 ownerUserId=actor인 활성 목록. Publication 관리권 없음. |
| 입력·검증·생략/null | operationId:UUID 필수. expectedCompositionVersion:V, storyIds:UUID[] 필수. 현재전체항목의중복없는순열. []는빈목록에만. 요청2MiB. |
| 성공 필드 | Mutation<OrderChange>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 전체집합정확일치검사후position을원자대체,incarnation/note보존. deferred list-position unique로중간자리교환충돌방지. 동일순열이면composition/표시시각불변,승인version증가. |
| 검색·정렬·페이지 | 전체ID저장;읽기는LIB-003 projection=ids page완료필요. |
| 수용·후속 실행 시나리오 | 부분page순열·누락·외부추가409 COMPOSITION_CHANGED,초안유지·전ID재조회. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedCompositionVersion": 2,
  "storyIds": [
    "00000002-0000-4000-8000-000000000001"
  ]
}
```

정상 200:

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "appliedVersion": 3,
  "replayed": false,
  "current": {
    "status": "available",
    "value": {
      "version": 3,
      "compositionVersion": 2,
      "storyIds": [
        "00000002-0000-4000-8000-000000000001"
      ]
    }
  }
}
```

실패 사례: storyIds에동일ID2회. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/storyIds",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-013"></a>

## API-LIB-013 — 타인 저장 목록 조회·설정

`GET /v1/me/saved-lists`

요구/기능: [REQ-LIST-005](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-013).

FE: [public-lists/createPublicListStore.ts](../../../../FE/src/features/public-lists/createPublicListStore.ts) · [bookmarks/LibraryScreen.tsx](../../../../FE/src/features/bookmarks/LibraryScreen.tsx). DB/읽기 포트: LIB-01/03, COM-03 / [DB-LIB-01](DATABASE.md#db-lib-01) · [DB-COM-03](DATABASE.md#db-com-03).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 저장 관계 조회. 각 대상 목록의 현재 공개·접근과 publicEpoch를 검사한다. |
| 입력·검증·생략/null | query cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<List>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | active/currentepoch/public/notdeleted만저장표시. ownerBlock은조회제외이지행삭제아님. public재전환으로옛epoch부활없음. |
| 검색·정렬·페이지 | savedAt ASC→listId ASC;현재접근fingerprint. |
| 수용·후속 실행 시나리오 | Unblock으로다시보일수있는관계와private로효력종료된관계구별. |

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
      "saved": true,
      "savedVersion": 1,
      "saveCount": 1,
      "referenceDisplay": null
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true
}
```

실패 사례: cursor에다른계정문맥. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "INVALID_CURSOR",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-lib-014"></a>

## API-LIB-014 — 여러 카드의 개인 목록 소속 요약

`POST /v1/me/story-memberships/query`

요구/기능: [REQ-LIST-001](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-DISC-001](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-014).

FE: [bookmarks/ArticleBookmarkControl.tsx](../../../../FE/src/features/bookmarks/ArticleBookmarkControl.tsx) · [bookmarks/SaveToListSheet.tsx](../../../../FE/src/features/bookmarks/SaveToListSheet.tsx). DB/읽기 포트: LIB-01/02, QRY-02 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 활성 소유 목록에 대한 글 소속 조회. |
| 입력·검증·생략/null | body storyIds:UUID[] 필수,1..100·중복금지. |
| 성공 필드 | items:MembershipSummary[]; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 조회전용POST. 입력순서대로전체내목록소속을반환. 존재확인되지않은글도개인소속없음만반환하며타인Story메타노출없음. 서버쓰기/operation없음. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 원문차단후개인소속존재와본문접근을혼동하지않음. 100개batch순서/중복/부분목록union대조. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "storyIds": [
    "00000002-0000-4000-8000-000000000001"
  ]
}
```

정상 200:

```json
{
  "items": [
    {
      "storyId": "00000002-0000-4000-8000-000000000001",
      "bookmarked": true,
      "inReadingList": false,
      "memberships": [
        {
          "listId": "00000004-0000-4000-8000-000000000001",
          "compositionVersion": 2,
          "incarnation": "00000041-0000-4000-8000-000000000001",
          "itemVersion": 1
        }
      ]
    }
  ]
}
```

실패 사례: storyIds=[]. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/storyIds",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-lib-015"></a>

## API-LIB-015 — 타인 공개 목록 저장·해제

`PUT /v1/me/saved-lists/{listId}`

요구/기능: [REQ-LIST-005](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-015).

FE: [public-lists/createPublicListStore.ts](../../../../FE/src/features/public-lists/createPublicListStore.ts) · [public-lists/PublicListScreen.tsx](../../../../FE/src/features/public-lists/PublicListScreen.tsx). DB/읽기 포트: LIB-01/03, SYS-01 / [DB-LIB-01](DATABASE.md#db-lib-01).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 SavedList 관계 변경. 대상 목록 소유권을 요구하지 않는다. true는비소유자·현재public접근, false는본인참조. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. saved:boolean; expectedPublicEpoch:V는saved=true일때필수,false일때생략. |
| 성공 필드 | Mutation<SavedState>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | SavedState=listId:UUID/saved:boolean/version:V/publicEpoch:V?;접근불가해제에서는epoch=null. false/옛epoch행version은리셋하지않음. true는epochCAS와savedversionCAS같은list잠금. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 재공개후새명령만저장,응답유실뒤해제의최종의도보존. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 1,
  "saved": true,
  "expectedPublicEpoch": 1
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
      "listId": "00000004-0000-4000-8000-000000000001",
      "saved": true,
      "version": 2,
      "publicEpoch": 1
    }
  }
}
```

실패 사례: 비공개→재공개전의expectedPublicEpoch 제출. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "PUBLIC_SCOPE_CHANGED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-016"></a>

## API-LIB-016 — 개인 하이라이트 조회

`GET /v1/me/highlights`

요구/기능: [REQ-READ-003](../../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../../FUNCTIONAL_SPEC/READING.md#req-read-004). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-016).

FE: [highlights/HighlightList.tsx](../../../../FE/src/features/highlights/HighlightList.tsx) · [highlights/types.ts](../../../../FE/src/features/highlights/types.ts) · [highlights/HighlightProvider.tsx](../../../../FE/src/features/highlights/HighlightProvider.tsx) · [highlights/data/createMockHighlightSource.ts](../../../../FE/src/features/highlights/data/createMockHighlightSource.ts). DB/읽기 포트: LIB-05/07 / [DB-LIB-05](DATABASE.md#db-lib-05).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 개인 Highlight 조회. |
| 입력·검증·생략/null | query storyId?:UUID, contentVersion?:Text(최대96,storyId와함께); cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. |
| 성공 필드 | Page<Highlight> + version:V; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 개인snapshot조회는원문Block로제거하지않음. canOpen은현재권한판정,원문이동에서본문표현재검사. |
| 검색·정렬·페이지 | createdAt DESC→id ASC;집합version+filter+현재open조건fingerprint. |
| 수용·후속 실행 시나리오 | Block후quote/title조회·삭제가능,원문전체추가조회는거절. |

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
      "id": "00000007-0000-4000-8000-000000000001",
      "passage": {
        "storyId": "00000002-0000-4000-8000-000000000001",
        "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
        "start": 0,
        "end": 2,
        "text": "경제"
      },
      "title": "경제 이야기",
      "authorName": "작성자",
      "createdAt": "2026-12-04T05:00:00.000Z",
      "version": 1,
      "canOpen": true
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true,
  "version": 1
}
```

실패 사례: storyId없이contentVersion만제공. HTTP 400; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VALIDATION_FAILED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [
    {
      "path": "/contentVersion",
      "code": "INVALID",
      "message": "허용 조건을 확인해 주세요."
    }
  ],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 현재 단건/페이지 재조회는 안전하며, 조회 실패를 빈 성공으로 바꾸지 않는다. 계정/대상/필터 세대가 바뀐 응답은 폐기한다.

<a id="api-lib-017"></a>

## API-LIB-017 — 개인 하이라이트 저장

`POST /v1/me/highlights`

요구/기능: [REQ-READ-003](../../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../../FUNCTIONAL_SPEC/READING.md#req-read-004) · [NFR-005](../../FUNCTIONAL_SPEC/COMMON.md#nfr-005). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-017).

FE: [highlights/PassageMenu.tsx](../../../../FE/src/features/highlights/PassageMenu.tsx) · [highlights/types.ts](../../../../FE/src/features/highlights/types.ts). DB/읽기 포트: LIB-05/07, SYS-01, CNT revision / [DB-LIB-05](DATABASE.md#db-lib-05).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 개인 Highlight 생성. 현재읽기/개인선택허용. |
| 입력·검증·생략/null | operationId:UUID 필수. expectedCollectionVersion:V 필수; passage:Passage 필수. |
| 성공 필드 | Mutation<CollectionChange<Highlight>>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 서버원문에서제목/작가snapshot확정. 같은활성범위는기존row/createdAt유지,집합승인version은증가. 제거이후새저장은새UUID. 미도착옛create는집합CAS로거절. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | UTF16emoji중간·사진교차·타revision·본문정규화왜곡거절,삭제후옛save부활없음. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedCollectionVersion": 0,
  "passage": {
    "storyId": "00000002-0000-4000-8000-000000000001",
    "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
    "start": 0,
    "end": 2,
    "text": "경제"
  }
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
      "version": 1,
      "item": {
        "id": "00000007-0000-4000-8000-000000000001",
        "passage": {
          "storyId": "00000002-0000-4000-8000-000000000001",
          "contentVersion": "cv1:00000021-0000-4000-8000-000000000001:body",
          "start": 0,
          "end": 2,
          "text": "경제"
        },
        "title": "경제 이야기",
        "authorName": "작성자",
        "createdAt": "2026-12-04T05:00:00.000Z",
        "version": 1,
        "canOpen": true
      }
    }
  }
}
```

실패 사례: 본문substring과다른passage.text. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "PASSAGE_CHANGED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-018"></a>

## API-LIB-018 — 개인 하이라이트 제거

`DELETE /v1/me/highlights/{highlightId}`

요구/기능: [REQ-READ-003](../../FUNCTIONAL_SPEC/READING.md#req-read-003). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-018).

FE: [highlights/HighlightList.tsx](../../../../FE/src/features/highlights/HighlightList.tsx) · [highlights/PassageMenu.tsx](../../../../FE/src/features/highlights/PassageMenu.tsx). DB/읽기 포트: LIB-05/07, SYS-01 / [DB-LIB-05](DATABASE.md#db-lib-05).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 개인 Highlight 제거. 강조소유자,원문접근불가도허용. |
| 입력·검증·생략/null | body 없음. 헤더 매핑: operationId → `Idempotency-Key`, expectedVersion → `X-Expected-Version`, expectedCollectionVersion → `X-Expected-Collection-Version`. [전송 규약](CONTRACTS.md#delete-transport)을 적용한다. operationId:UUID 필수. expectedVersion:V=해당Highlight.version; expectedCollectionVersion:V 필수. |
| 성공 필드 | Mutation<CollectionChange<Highlight>>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | snapshot행삭제+collectionversion+receipt. 같은highlightID재사용없음. 반복성공은새범위저장을삭제하지않음. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 타계정404,원문Block후자기삭제허용,삭제유실+새저장+옛delete에서새ID보존. |

정상 입력 (전송 헤더를 JSON 객체로 표기; 실제 DELETE body는 없음):

```json
{
  "Idempotency-Key": "00000006-0000-4000-8000-000000000001",
  "X-Expected-Version": 1,
  "X-Expected-Collection-Version": 1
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
      "version": 2,
      "item": null
    }
  }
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

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-019"></a>

## API-LIB-019 — 읽기 기록 조회

`GET /v1/me/reading-history`

요구/기능: [REQ-READ-005](../../FUNCTIONAL_SPEC/READING.md#req-read-005) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-019).

FE: [reading-history/createReadingHistoryStore.ts](../../../../FE/src/features/reading-history/createReadingHistoryStore.ts) · [reading-history/ReadingHistoryProvider.tsx](../../../../FE/src/features/reading-history/ReadingHistoryProvider.tsx). DB/읽기 포트: LIB-06~08, CNT/COM access / [DB-LIB-06](DATABASE.md#db-lib-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 읽기 기록 조회. |
| 입력·검증·생략/null | query storyIds?:UUID[] (1..100, 중복 금지), contextStoryId?:UUID, cursor?:Text, limit?:integer: PageQuery 기본/한도 적용. storyIds와cursor동시금지;contextStoryId와storyIds동시금지. |
| 성공 필드 | Page<HistoryEntry> + version:V, clearGeneration:V, visitContext:VisitContext?, viewedStates:ViewedState[]; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | contextStoryId가있으면현재본문access검사후서명VisitContext필수(non-null),페이지items는기존이력. 일반조회visitContext=null. storyIds모드는해당글ViewedState={storyId:UUID,viewed:boolean,boundaryVersion:V}를입력순으로전부반환,없는이력false. 카드는Block후unavailable. GET쓰기없음. |
| 검색·정렬·페이지 | visitedAt DESC→storyId ASC,historycollection+개인접근fingerprint. |
| 수용·후속 실행 시나리오 | 빈이력에서도경계/clearGeneration·context확보,최근500을보존상한으로사용하지않음. |

정상 입력 (query; path ID는 경로에 포함):

```json
{
  "contextStoryId": "00000002-0000-4000-8000-000000000001",
  "limit": 20
}
```

정상 200:

```json
{
  "items": [
    {
      "storyId": "00000002-0000-4000-8000-000000000001",
      "visitedAt": "2026-12-04T05:00:00.000Z",
      "viewed": true,
      "boundaryVersion": 1,
      "story": {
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
        "viewed": true
      },
      "availability": "available"
    }
  ],
  "nextCursor": null,
  "snapshot": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "total": 1,
  "showTotal": true,
  "version": 1,
  "clearGeneration": 0,
  "visitContext": {
    "token": "visit-v1.EXAMPLE_SIGNATURE",
    "storyId": "00000002-0000-4000-8000-000000000001",
    "observedAt": "2026-12-04T05:00:00.000Z",
    "clearGeneration": 0,
    "storyBoundaryVersion": 1
  },
  "viewedStates": []
}
```

실패 사례: contextStoryId가현재읽기불가. HTTP 404; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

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

<a id="api-lib-020"></a>

## API-LIB-020 — 활성 본문 방문 기록

`POST /v1/me/reading-visits`

요구/기능: [REQ-READ-001](../../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-READ-005](../../FUNCTIONAL_SPEC/READING.md#req-read-005). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-020).

FE: [reading-history/ReadingHistoryProvider.tsx](../../../../FE/src/features/reading-history/ReadingHistoryProvider.tsx) · [reading-history/createReadingHistoryStore.ts](../../../../FE/src/features/reading-history/createReadingHistoryStore.ts). DB/읽기 포트: LIB-06~08, SYS-01 / [DB-LIB-06](DATABASE.md#db-lib-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 읽기 기록 변경. 현재활성본문방문adapter,현재Story접근. |
| 입력·검증·생략/null | operationId:UUID 필수. visitContext:Text(<=2048) 필수. client visitedAt/userId/별도storyId입력없음. |
| 성공 필드 | Mutation<HistoryChange>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 서명actor/session/story/세대검사. boundary CAS후visitedAt=서명observedAt·historyversion증가,완독통계없음. 토큰재발급으로옛실패방문을새방문으로자동전환금지. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 방문확정→clear→동일visit재전송=부활없음,미도착옛visit도거절;새실제방문만새context. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "visitContext": "visit-v1.EXAMPLE_SIGNATURE"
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
      "version": 1,
      "clearGeneration": 0,
      "storyId": "00000002-0000-4000-8000-000000000001",
      "boundaryVersion": 1,
      "entry": {
        "storyId": "00000002-0000-4000-8000-000000000001",
        "visitedAt": "2026-12-04T05:00:00.000Z",
        "viewed": true,
        "boundaryVersion": 1,
        "story": {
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
          "viewed": true
        },
        "availability": "available"
      }
    }
  }
}
```

실패 사례: clear이전세대서명context전송. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "HISTORY_BOUNDARY_CHANGED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-021"></a>

## API-LIB-021 — 개별 읽기 기록 삭제

`DELETE /v1/me/reading-history/{storyId}`

요구/기능: [REQ-READ-005](../../FUNCTIONAL_SPEC/READING.md#req-read-005). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-021).

FE: [reading-history/createReadingHistoryStore.ts](../../../../FE/src/features/reading-history/createReadingHistoryStore.ts). DB/읽기 포트: LIB-06~08, SYS-01 / [DB-LIB-06](DATABASE.md#db-lib-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 읽기 기록 삭제. 원문미가용이어도허용,확인후. |
| 입력·검증·생략/null | body 없음. 헤더 매핑: operationId → `Idempotency-Key`, expectedBoundaryVersion → `X-Expected-Boundary-Version`, expectedClearGeneration → `X-Expected-Clear-Generation`. [전송 규약](CONTRACTS.md#delete-transport)을 적용한다. operationId:UUID 필수. expectedBoundaryVersion:V, expectedClearGeneration:V 필수. |
| 성공 필드 | Mutation<HistoryChange>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | 현재boundary와cleargeneration비교,방문행삭제·boundary+1·collection+1. 이미무행이어도동일유효경계의명시delete는새boundary확정. receipt는최초결과. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 새방문뒤옛delete재시도가새방문을지우지않음. Cancel무변경·Undo없음. |

정상 입력 (전송 헤더를 JSON 객체로 표기; 실제 DELETE body는 없음):

```json
{
  "Idempotency-Key": "00000006-0000-4000-8000-000000000001",
  "X-Expected-Boundary-Version": 1,
  "X-Expected-Clear-Generation": 0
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
      "version": 2,
      "clearGeneration": 0,
      "storyId": "00000002-0000-4000-8000-000000000001",
      "boundaryVersion": 2,
      "entry": null
    }
  }
}
```

실패 사례: expectedVersion을 이전 값으로 제출. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "VERSION_CONFLICT",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-022"></a>

## API-LIB-022 — 전체 읽기 기록 삭제

`POST /v1/me/reading-history/clear`

요구/기능: [REQ-READ-005](../../FUNCTIONAL_SPEC/READING.md#req-read-005) · [REQ-DISC-004](../../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004). [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-022).

FE: [reading-history/createReadingHistoryStore.ts](../../../../FE/src/features/reading-history/createReadingHistoryStore.ts). DB/읽기 포트: LIB-06~08, SYS-01 / [DB-LIB-06](DATABASE.md#db-lib-06).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 읽기 기록 전체 삭제. 전체삭제확인후. |
| 입력·검증·생략/null | operationId:UUID 필수. expectedHistoryGeneration:V 필수(clearGeneration). |
| 성공 필드 | Mutation<HistoryChange>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | actor잠금에서확정전모든활성방문삭제·generation+1·collection+1. 후속새방문은새generation으로생성. 범위는전체이고page일부아님. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | 동일clear응답유실재전송은새generation방문보존,Stats/북마크/강조변경없음. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedHistoryGeneration": 0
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
      "version": 2,
      "clearGeneration": 1,
      "storyId": null,
      "boundaryVersion": null,
      "entry": null
    }
  }
}
```

실패 사례: 이미clear된이전expectedHistoryGeneration. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "HISTORY_BOUNDARY_CHANGED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "reload"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

<a id="api-lib-023"></a>

## API-LIB-023 — Undo 작업 수명 시작·종료

`PUT /v1/me/library-scopes/{scopeId}`

요구/기능: REQ-LIST-004 · REQ-DISC-005 · NFR-002 · NFR-003. [기존 윤곽](../../API_OUTLINE/LIBRARY.md#api-lib-023) (LIB-023은 이번 추가 계약).

FE: [bookmarks/createUserListStore.ts](../../../../FE/src/features/bookmarks/createUserListStore.ts) · [recommendations/createRecommendationStore.ts](../../../../FE/src/features/recommendations/createRecommendationStore.ts). DB/읽기 포트: LIB-09/04, SYS-01 / [DB-LIB-09](DATABASE.md#db-lib-09).

| 계약 | 상세 |
| --- | --- |
| 권한·소유권 | 초기화된 로그인 본인의 library 작업 수명 변경. JWT session_id에결속. |
| 입력·검증·생략/null | operationId:UUID 필수.expectedVersion:V 필수, 현재 저장 버전. path scopeId:UUID (클라이언트가 이 작업 수명 최초에 생성, 불변); state:active/ended 필수. 최초expectedVersion=0,종료재활성화금지. |
| 성공 필드 | Mutation<Scope>; 필드 전체는 공통 DTO. 추가 결과형은 이 절에서 명시. |
| 처리·동시성·DB 효과 | active는수명시작,ended는그수명의removeUndo/ShowlessUndo차단및removal원문삭제. Showless숨김상태자체는보존. 첫end도tombstone생성하여역순active를거절. 같은state재전송receipt우선. |
| 검색·정렬·페이지 | 단건·검색/페이지 없음 |
| 수용·후속 실행 시나리오 | end먼저도착/중복end/다른JWTsession/프로세스중단·정상Logout인계. 단순상세back은scope종료아님. |

정상 입력 (JSON body; path ID는 경로에 포함):

```json
{
  "operationId": "00000006-0000-4000-8000-000000000001",
  "expectedVersion": 0,
  "state": "active"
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
      "id": "00000012-0000-4000-8000-000000000001",
      "state": "active",
      "version": 1
    }
  }
}
```

실패 사례: ended scope를active로변경. HTTP 409; 최초 실패 요청은 DB 변경 없음(조회도 부작용 없음).

```json
{
  "code": "SCOPE_ENDED",
  "message": "입력 또는 현재 상태를 확인해 주세요.",
  "requestId": "00000001-0000-4000-8000-000000000001",
  "fieldErrors": [],
  "retry": "none"
}
```

성공·실패·취소·뒤로가기·재진입·재시도는 [공통 수명](CONTRACTS.md#errors)을 적용한다. 제출 전 Cancel은 무변경, 제출 후 닫기는 실행 취소 증거가 아니다. 같은 operation 재전송은 재실행하지 않고 현재 권한 아래 결과를 확인한다. version 충돌은 초안을 보존하고 재조회하며 새 ID로 자동 덮어쓰지 않는다.

## 서비스7 LIB-023 실행 연결 — 2026-12-09

[구현·검증 기록](../../../../TODO/BACKEND_HIDDEN_STORY_RESULT.md)을 따른다. actor/session 결속은 replay에도 검사하되 ended 여부는 새 명령의 조건이다. 같은 상태의 새 승인 명령은 version을 증가시키고 최초 createdAt/endedAt은 보존한다. actor→scope→active removal ID 정렬→receipt 순서로 동일 거래에 참여한다. active removal만 ended로 바꾸고 복구 원문4필드를 null로 정리하며 restored/invalidated 및 숨김 원본은 보존한다. Auth 세션 폐기 확인·방치 scope worker·목록 Remove/Restore의 전체 실행은 후속이다. 기존 DDL·HTTP 형식은 변경하지 않는다.
