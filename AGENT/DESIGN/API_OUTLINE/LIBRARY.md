# 개인·공개 목록·하이라이트·읽기 기록 API 윤곽

기준일: 2026-12-03 · 기준 HEAD: `49751cb` · 상태: API 윤곽 작성 / 문서 대조 검토 완료

[전체 윤곽·공통 규칙](../API_OUTLINE.md#rules) · [품질 요구](../API_OUTLINE.md#quality) · [진행·검토](../../../TODO/API_OUTLINE_CHECKLIST.md) · [역대조](TRACEABILITY.md)

아래 경로는 설계 후보이며 실행 API/최종 DTO가 아니다. iOS·Android가 동일 계약을 소비하고 플랫폼별 외부 adapter는 별도다. 공통 G-R/G-C/G-V/G-X/G-L와 NFR-001~009를 함께 적용한다. 정확한 숫자 제한·상태 코드·JSON 예제는 연결된 T항목의 상세 설계에서 확정한다.

<a id="api-lib-001"></a>

## API-LIB-001 — 내 목록과 북마크 상태 조회

`GET /v1/me/lists`

요구·기능: [REQ-LIST-001](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-002](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006)

FE 사용 지점: [bookmarks/LibraryScreen.tsx](../../../FE/src/features/bookmarks/LibraryScreen.tsx) · [bookmarks/SaveToListSheet.tsx](../../../FE/src/features/bookmarks/SaveToListSheet.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. |
| 주요 입력·검증 | 선택 storyId·cursor·limit. |
| 성공 결과 | Reading list/일반 목록·소속 여부·집계·version·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | StoryList/ListItem 읽기. 타인 SavedList와 구분; 기본 목록 초기화는 account bootstrap 또는 library 명령 포트로 설계, GET 부작용 금지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 조회 실패를 미저장 상태로 오인해 전체 소속을 덮어쓰지 않음. |
| 검색·정렬·페이지 | 현재 UI 전체 목록과 페이지 분할을 연결해야 함. 전체 소속 union을 한 페이지의 결과로 계산하지 않음. |
| 외부 의존·관련 영향·상세 설계 | 선택 글 소속 요약은 LIB-014; 회원 자격은 목록 생성 권한으로 임의 제한하지 않음. |

<a id="api-lib-002"></a>

## API-LIB-002 — 목록 상세·현재 권한 조회

`GET /v1/lists/{listId}`

요구·기능: [REQ-LIST-002](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) · [REQ-LIST-005](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006)

FE 사용 지점: [bookmarks/LibraryScreen.tsx](../../../FE/src/features/bookmarks/LibraryScreen.tsx) · [public-lists/PublicListScreen.tsx](../../../FE/src/features/public-lists/PublicListScreen.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 소유자는 private 포함, 방문자는 현재 public만. 차단 검사; Reading list 비공개. |
| 주요 입력·검증 | 정규 listId. FE owned: 별칭은 같은 ID로 변환. |
| 성공 결과 | 이름·설명·owner(kind,id)·visibility·기본 목록 여부·version·항목 수·허용 행동·내 저장 상태. |
| 논리 데이터·상태·함께 확정할 효과 | 동일 StoryList 조회. Publication 소유와 writer 소유 XOR; 박수/토론은 별도 공통 API. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. private/삭제/차단은 접근 철회, 저장된 예전 카드로 내용 복원 금지. |
| 검색·정렬·페이지 | 단건. 항목은 LIB-003. |
| 외부 의존·관련 영향·상세 설계 | canManage 표시는 편의이며 각 변경 때 실제 소유권 재검사. |

<a id="api-lib-003"></a>

## API-LIB-003 — 목록 항목·메모·순서 조회

`GET /v1/lists/{listId}/items`

요구·기능: [REQ-LIST-001](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-003](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-003) · [REQ-LIST-004](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004) · [REQ-LIST-005](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006)

FE 사용 지점: [bookmarks/ReorderListEditor.tsx](../../../FE/src/features/bookmarks/ReorderListEditor.tsx) · [public-lists/PublicListScreen.tsx](../../../FE/src/features/public-lists/PublicListScreen.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 목록 현재 읽기 허용. 소유자 편집용 전체 집합 조회도 같은 권한. |
| 주요 입력·검증 | cursor·limit·목록 snapshot/version. |
| 성공 결과 | storyId·position·공개 메모·현재 읽기 가능한 카드·목록 구성 version·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | ListItem 원본 순서와 메모. 원문 권한은 content/moderation 재검사; 공개 목록이 비공개 글 권한을 부여하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 페이지 도중 구성 변경은 재조회 안내, 서로 다른 version을 전체 순열로 합치지 않음. |
| 검색·정렬·페이지 | 정렬은 저장 순서. Reorder는 전 항목 ID+동일 version을 얻은 뒤 제출; 부분 페이지 정렬을 전체 대체하지 않음. |
| 외부 의존·관련 영향·상세 설계 | T04: 전 항목 ID 스냅샷 전달 방식/크기와 상세 카드 페이지의 분리 결정. |

<a id="api-lib-004"></a>

## API-LIB-004 — 일반 목록 생성

`POST /v1/me/lists`

요구·기능: [REQ-LIST-001](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-002](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002)

FE 사용 지점: [bookmarks/ListEditorSheet.tsx](../../../FE/src/features/bookmarks/ListEditorSheet.tsx) · [bookmarks/validateListName.ts](../../../FE/src/features/bookmarks/validateListName.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. |
| 주요 입력·검증 | name NFC/trim/연속공백 통합 1~60 코드 포인트·계정 내 대소문자 무시 중복 금지; description NFC 후 ≤280 코드 포인트, 앞뒤 공백·줄바꿈 보존; visibility 기본 public 또는 private; operationId. |
| 성공 결과 | 새 listId·정규화 메타데이터·version. |
| 논리 데이터·상태·함께 확정할 효과 | StoryList 생성. 생성 시트가 Save to 안에 있어도 별도 확정 자원. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C. 중복 생성 재전송은 같은 목록; 정규화 이름 충돌은 안내. 생성 성공 뒤 Save to 취소로 삭제하지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 목록명 비교와 초기 Reading list 중복 제약을 T04/T08에서 일치시킴. |

<a id="api-lib-005"></a>

## API-LIB-005 — 목록 이름·설명 저장

`PATCH /v1/lists/{listId}`

요구·기능: [REQ-LIST-002](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002)

FE 사용 지점: [bookmarks/ListEditorSheet.tsx](../../../FE/src/features/bookmarks/ListEditorSheet.tsx) · [bookmarks/validateListName.ts](../../../FE/src/features/bookmarks/validateListName.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 본인 일반 목록, 기본 Reading list 거부. |
| 주요 입력·검증 | name/description·expectedVersion·operationId; LIB-004와 동일 정규화·중복 검사. visibility는 LIB-007. |
| 성공 결과 | 확정 필드·version. |
| 논리 데이터·상태·함께 확정할 효과 | 목록 메타데이터만 수정, 항목/메모/소속 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 제출 전 취소 없음; 제출 후 닫아도 지속. 다른 필드 수정 충돌은 최신값과 사용자 입력 구분. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 저장 필드 생략/null/빈 문자열 의미를 최종 DTO에서 명확화. |

<a id="api-lib-006"></a>

## API-LIB-006 — 일반 목록 삭제

`DELETE /v1/lists/{listId}`

요구·기능: [REQ-LIST-002](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) · [REQ-LIST-005](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-MEDIA-002](../FUNCTIONAL_SPEC/MEDIA.md#req-media-002) · [REQ-MEDIA-003](../FUNCTIONAL_SPEC/MEDIA.md#req-media-003)

FE 사용 지점: [bookmarks/LibraryScreen.tsx](../../../FE/src/features/bookmarks/LibraryScreen.tsx) · [public-lists/createPublicListStore.ts](../../../FE/src/features/public-lists/createPublicListStore.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 본인 일반 목록, 삭제 확인 후. Reading list 거부. |
| 주요 입력·검증 | operationId·expectedVersion. |
| 성공 결과 | 삭제 확정 및 관련 투영 무효화 정보. |
| 논리 데이터·상태·함께 확정할 효과 | StoryList/ListItem/메모 사용 종료·타인 SavedList 철회. 원문/다른 목록/박수 원본을 원문 삭제로 확대하지 않음. 캐시는 현재 접근에 맞춰 제거/차단. 삭제된 목록의 토론/박수/신고 참조도 일반 공개 접근을 막고 실제 purge는 보존 계약에 따른다. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 반복 삭제는 같은 결과, 이미 삭제된 목록 복구 API 없음. 확인 취소는 미제출. 삭제 후 오래된 저장/Undo 거부. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 논리 삭제와 보존/정리 방식은 T04/T08; 물리 CASCADE 미확정. 권한 철회는 후속 투영 지연과 무관하게 즉시 검사. |

<a id="api-lib-007"></a>

## API-LIB-007 — 목록 공개 범위 변경

`PUT /v1/lists/{listId}/visibility`

요구·기능: [REQ-LIST-005](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006)

FE 사용 지점: [bookmarks/LibraryScreen.tsx](../../../FE/src/features/bookmarks/LibraryScreen.tsx) · [public-lists/createPublicListStore.ts](../../../FE/src/features/public-lists/createPublicListStore.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 본인 일반 목록, 공개 변경 확인 완료. |
| 주요 입력·검증 | visibility=public/private·expectedVersion·operationId. |
| 성공 결과 | 확정 visibility·version·저장/공유 접근 변경. |
| 논리 데이터·상태·함께 확정할 효과 | private 전환과 SavedList 유효성 철회를 하나의 일관성 경계로 확정. 재공개는 이전 저장을 되살리지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 연속 private→public 뒤 이전 요청 재시도로 다시 private 되지 않음. 전환 전 방문자의 쓰기는 제출 때 거부. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 기본 목록 public 거부. 저장 투영 정리 방식과 동시 save 경합은 T04/T08. |

<a id="api-lib-008"></a>

## API-LIB-008 — 목록에 글 추가

`PUT /v1/lists/{listId}/items/{storyId}`

요구·기능: [REQ-LIST-001](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-004](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004)

FE 사용 지점: [bookmarks/SaveToListSheet.tsx](../../../FE/src/features/bookmarks/SaveToListSheet.tsx) · [bookmarks/createUserListStore.ts](../../../FE/src/features/bookmarks/createUserListStore.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 목록 소유자, 읽기 가능한 글. |
| 주요 입력·검증 | present=true·operationId·기대 소속 상태/version; 삭제는 LIB-009. |
| 성공 결과 | 확정 소속·목록 version·북마크 union 반영 자료. |
| 논리 데이터·상태·함께 확정할 효과 | 한 ListItem을 현재 순서 끝에 추가(Set 삽입 순서 근거); 기존 항목이면 메모/위치 보존. 추가/별도 소속 변경은 이전 제거 Undo 근거를 무효화해 예전 메모/위치 복원이 새 의도를 덮지 않게 함. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. Save to는 바꾼 목록별 명령만 제출; 일부 성공은 보존하고 실패한 목록만 재시도. 다른 목록 소속을 전체 교체하지 않음. |
| 검색·정렬·페이지 | 단건, 다중 제출의 batch 최적화는 개별 결과 유지 조건. |
| 외부 의존·관련 영향·상세 설계 | 전체 Save to 원자 롤백 정책을 새로 도입하지 않음. |

<a id="api-lib-009"></a>

## API-LIB-009 — 목록 항목 제거·복구 근거 발급

`DELETE /v1/lists/{listId}/items/{storyId}`

요구·기능: [REQ-LIST-001](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-LIST-004](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004)

FE 사용 지점: [bookmarks/createUserListStore.ts](../../../FE/src/features/bookmarks/createUserListStore.ts) · [bookmarks/LibraryScreen.tsx](../../../FE/src/features/bookmarks/LibraryScreen.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 목록 소유자. 원문이 없어도 자기 소속 제거는 가능. |
| 주요 입력·검증 | operationId·기대 소속 version·현재 작업/세션 맥락. |
| 성공 결과 | 제거 결과·목록 version·Undo 가능한 경우 검증 가능한 removalReceipt. |
| 논리 데이터·상태·함께 확정할 효과 | ListItem/메모 제거와 원래 메모·인접 ID·index의 복구 근거를 함께 확정. 원문·다른 목록 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 같은 제거 재시도는 같은 근거. 이미 별도로 제거/복구된 상태를 낡은 명령으로 덮어쓰지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 서버 영수증/서명된 복구 증거 등 구현 방식 T04/T08. 수명 숫자 임의 확정 없음; 사용자가 조작한 메모 스냅샷을 무검증 복원 금지. |

<a id="api-lib-010"></a>

## API-LIB-010 — 동일 항목 제거 Undo

`POST /v1/lists/{listId}/item-restorations`

요구·기능: [REQ-LIST-004](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004)

FE 사용 지점: [bookmarks/createUserListStore.ts](../../../FE/src/features/bookmarks/createUserListStore.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 제거 계정·현재 유효한 동일 작업 수명·존재하는 소유 목록. |
| 주요 입력·검증 | removalReceipt·operationId; 복원 글/메모/위치는 검증된 제거 근거에서 복구. |
| 성공 결과 | 확정 항목·메모·순서·version 또는 이미 복구됨. |
| 논리 데이터·상태·함께 확정할 효과 | 남은 원래 다음 항목 앞→이전 항목 뒤→min(원래 index, 현재 길이). 이미 소속이면 중복 추가/현재 메모 덮어쓰기 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 두 번 Undo 동일 결과. 다른 계정/세션·삭제된 목록·무효화된 제거 근거 거부. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 오프라인 사본 삭제를 Undo로 복원하지 않음. 복구 증거 수명과 소비 시점 T04. |

<a id="api-lib-011"></a>

## API-LIB-011 — 목록 항목 메모 저장

`PUT /v1/lists/{listId}/items/{storyId}/note`

요구·기능: [REQ-LIST-003](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-003)

FE 사용 지점: [bookmarks/ListNoteSheet.tsx](../../../FE/src/features/bookmarks/ListNoteSheet.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 현재 존재하는 본인 목록 항목. |
| 주요 입력·검증 | text NFC·공백뿐이면 제거·expectedItemVersion·operationId. 280자 목록 설명 제한을 재사용하지 않음. |
| 성공 결과 | 확정 메모/null·항목 version. |
| 논리 데이터·상태·함께 확정할 효과 | 해당 목록+글 메모만 변경. public 목록 방문자에게 표시됨. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 제거된 항목을 메모 저장으로 재생성하지 않음. 제출 전 Cancel 보존, 제출 후 저장 지속. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 실제 요청 크기 상한은 T04; 현재 무제한 FE 입력을 무제한 서버 자원으로 확정하지 않음. |

<a id="api-lib-012"></a>

## API-LIB-012 — 목록 전체 순서 저장

`PUT /v1/lists/{listId}/item-order`

요구·기능: [REQ-LIST-003](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-003)

FE 사용 지점: [bookmarks/ReorderListEditor.tsx](../../../FE/src/features/bookmarks/ReorderListEditor.tsx) · [bookmarks/createUserListStore.ts](../../../FE/src/features/bookmarks/createUserListStore.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 목록 소유자. |
| 주요 입력·검증 | 현재 모든 storyId의 중복 없는 순열·expectedCompositionVersion·operationId. |
| 성공 결과 | 확정 순서·version. |
| 논리 데이터·상태·함께 확정할 효과 | 항목 순서만 원자 변경, 항목 정체성과 메모 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 추가/제거 경합이면 최신 목록을 받고 편집, 부분 순열 수락/조용한 누락 금지. Cancel은 미제출. |
| 검색·정렬·페이지 | 전체 ID 집합 필요; 페이지 수와 무관. |
| 외부 의존·관련 영향·상세 설계 | 전체 스냅샷 수신 방식 LIB-003/T04; DB position 제약은 상세 설계. |

<a id="api-lib-013"></a>

## API-LIB-013 — 타인 저장 목록 조회·설정

`GET /v1/me/saved-lists`

요구·기능: [REQ-LIST-005](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006)

FE 사용 지점: [public-lists/createPublicListStore.ts](../../../FE/src/features/public-lists/createPublicListStore.ts) · [bookmarks/LibraryScreen.tsx](../../../FE/src/features/bookmarks/LibraryScreen.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. |
| 주요 입력·검증 | cursor·limit. |
| 성공 결과 | 현재 접근 가능한 저장 목록 참조·owner(kind,id)·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | SavedList와 StoryList 현재 접근 조회. 원문 복사 아님. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. private/삭제/차단은 내용 비노출. private/삭제는 저장 투영 철회, 차단을 저장 데이터 삭제로 확대하지 않음. |
| 검색·정렬·페이지 | 페이지 필요; 저장 순서·동점은 T04/T05. |
| 외부 의존·관련 영향·상세 설계 | 저장 변경은 LIB-015, 내 목록 생성/소속 변경과 별개. |

<a id="api-lib-014"></a>

## API-LIB-014 — 여러 카드의 개인 목록 소속 요약

`POST /v1/me/story-memberships/query`

요구·기능: [REQ-LIST-001](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-DISC-001](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001)

FE 사용 지점: [bookmarks/ArticleBookmarkControl.tsx](../../../FE/src/features/bookmarks/ArticleBookmarkControl.tsx) · [bookmarks/SaveToListSheet.tsx](../../../FE/src/features/bookmarks/SaveToListSheet.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 한 요청의 제한된 유효 storyIds. |
| 주요 입력·검증 | storyIds; 조회 전용 POST는 긴 ID 집합을 URL에 노출/초과하지 않기 위한 초안. |
| 성공 결과 | 글별 전체 내 목록 소속·Reading list 소속·북마크 union·version. |
| 논리 데이터·상태·함께 확정할 효과 | ListItem 읽기만; public 캐시와 개인 결과 분리. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 취소/재시도 부작용 없음. 일부 목록 페이지를 전체 union으로 오인하지 않음. |
| 검색·정렬·페이지 | ID 집합 상한 T04, 목록 전체는 LIB-001. |
| 외부 의존·관련 영향·상세 설계 | GET/batch 집계의 최종 형태는 T08; 쓰기 API로 취급하지 않음. |

<a id="api-lib-015"></a>

## API-LIB-015 — 타인 공개 목록 저장·해제

`PUT /v1/me/saved-lists/{listId}`

요구·기능: [REQ-LIST-005](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006)

FE 사용 지점: [public-lists/createPublicListStore.ts](../../../FE/src/features/public-lists/createPublicListStore.ts) · [public-lists/PublicListScreen.tsx](../../../FE/src/features/public-lists/PublicListScreen.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 비소유자, 저장은 현재 공개·접근 가능; 해제는 본인 참조. |
| 주요 입력·검증 | saved boolean·operationId·expectedVersion. |
| 성공 결과 | 현재 저장 여부·version. |
| 논리 데이터·상태·함께 확정할 효과 | SavedList 참조만 설정. private 전환과 경합 시 접근 철회가 우선, 재공개 후 새 명령으로만 저장. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 같은 saved 값 재시도, 반전 토글 금지. 취소/닫기 이미 제출한 명령 유지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | Publication 소유도 typed owner로 본인 여부 판단; publication 관리를 새로 도입하지 않음. |

<a id="api-lib-016"></a>

## API-LIB-016 — 개인 하이라이트 조회

`GET /v1/me/highlights`

요구·기능: [REQ-READ-003](../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../FUNCTIONAL_SPEC/READING.md#req-read-004)

FE 사용 지점: [highlights/HighlightList.tsx](../../../FE/src/features/highlights/HighlightList.tsx) · [highlights/types.ts](../../../FE/src/features/highlights/types.ts) · [highlights/HighlightProvider.tsx](../../../FE/src/features/highlights/HighlightProvider.tsx) · [highlights/data/createMockHighlightSource.ts](../../../FE/src/features/highlights/data/createMockHighlightSource.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인의 저장 Highlight 조회. 원문을 다시 여는 권한 및 새 강조 저장 권한과 구분한다. |
| 주요 입력·검증 | 선택 storyId·contentVersion·cursor·limit. |
| 성공 결과 | highlightId·storyId·본문 표현 버전·범위·저장한 인용/제목/작가명·저장 시각·원문 위치·nextCursor. 원문 이동 가능 여부를 함께 주는 경우 개인 저장 내용과 구분하고, 이동 시 CNT-001/002의 현재 권한/표현을 다시 검사한다. |
| 논리 데이터·상태·함께 확정할 효과 | 개인 Highlight 읽기. 현재 FE는 저장된 제목·작가명·인용을 표시하며 이후 작가 차단만으로 자신의 강조를 숨기거나 삭제하지 않는다. 타인 강조 block.highlight·원문 전체 조회와 별개다. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 원문 접근/위치 실패는 원문 이동을 중단·안내하고 기존 개인 인용 조회와 본인 제거 권한을 일괄 취소하지 않음. 저장 인용으로 원문 권한을 우회하여 전체 본문·새 선택을 제공하지 않음. 개인 강조 자체의 삭제와 다른 계정 캐시 차단은 계속 적용한다. |
| 검색·정렬·페이지 | createdAt 내림차순→ID 순, 본문용 필터와 Library 전체 공통. |
| 외부 의존·관련 영향·상세 설계 | 원문 위치 실패는 자동 다른 버전 매핑 금지; T02. 현재 범위에 없는 발행 후 삭제/공개 철회 정책을 인용 일괄 삭제나 무기한 보존 규칙으로 신설하지 않음. 실제 보존·정리 계약은 T02/T08에서 구분하며 기존 사용자 동작 변경은 별도 결정 대상. |

<a id="api-lib-017"></a>

## API-LIB-017 — 개인 하이라이트 저장

`POST /v1/me/highlights`

요구·기능: [REQ-READ-003](../FUNCTIONAL_SPEC/READING.md#req-read-003) · [REQ-READ-004](../FUNCTIONAL_SPEC/READING.md#req-read-004) · [NFR-005](../FUNCTIONAL_SPEC/COMMON.md#nfr-005)

FE 사용 지점: [highlights/PassageMenu.tsx](../../../FE/src/features/highlights/PassageMenu.tsx) · [highlights/types.ts](../../../FE/src/features/highlights/types.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인·읽기 가능·선택 지원 본문. |
| 주요 입력·검증 | storyId·contentVersion·start/end UTF-16 정수·text 원문 일치·operationId. 정책 본문/사진 경계 미지원 유지. 서로게이트 쌍 중간 경계 거부; 본문 두 줄바꿈·selectable 경계를 포함한 버전 일치. |
| 성공 결과 | highlightId·확정 범위·인용/제목/작가명·시각·version. |
| 논리 데이터·상태·함께 확정할 효과 | 계정·글·본문 표현 버전·범위의 Highlight 생성. LIB-016에 필요한 저장 당시 제목·작가명도 권한 확인한 원본에서 구성하고 클라이언트 문자열을 그대로 신뢰하지 않음. 같은 강조가 남아 있는 동안 반복 저장은 기존 내용/시각을 유지한다. 원문 변경 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C. 같은 범위 재전송 중복 없음. 오래된 버전/변조 텍스트 거부, 선택 보존 후 재조회. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 원문 모델/범위는 T02; 본문 문자열 정규화 이후 다른 offset으로 조용히 변경 금지. |

<a id="api-lib-018"></a>

## API-LIB-018 — 개인 하이라이트 제거

`DELETE /v1/me/highlights/{highlightId}`

요구·기능: [REQ-READ-003](../FUNCTIONAL_SPEC/READING.md#req-read-003)

FE 사용 지점: [highlights/HighlightList.tsx](../../../FE/src/features/highlights/HighlightList.tsx) · [highlights/PassageMenu.tsx](../../../FE/src/features/highlights/PassageMenu.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 소유자. 원문 접근 실패와 자기 강조 제거 권한 구분. |
| 주요 입력·검증 | operationId·expectedVersion. |
| 성공 결과 | 삭제 확인. |
| 논리 데이터·상태·함께 확정할 효과 | 개인 Highlight만 제거, 본문·타인 강조 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 반복 삭제 안전, 다른 계정 ID 거부. 같은 범위를 제거 후 다시 저장해도 완료한 이전 삭제의 재전송은 새 저장을 지우지 않음. FE의 범위 기반 highlightId는 재사용될 수 있으므로 새 ID라는 가정 대신 명령 영수증·저장 세대/version 경계를 T04/T08에서 구체화한다. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 표시 설정 off는 삭제 요청 아님. |

<a id="api-lib-019"></a>

## API-LIB-019 — 읽기 기록 조회

`GET /v1/me/reading-history`

요구·기능: [REQ-READ-005](../FUNCTIONAL_SPEC/READING.md#req-read-005) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004)

FE 사용 지점: [reading-history/createReadingHistoryStore.ts](../../../FE/src/features/reading-history/createReadingHistoryStore.ts) · [reading-history/ReadingHistoryProvider.tsx](../../../FE/src/features/reading-history/ReadingHistoryProvider.tsx)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 개인 차단 설정을 확인할 수 있어야 카드 표시. |
| 주요 입력·검증 | cursor·limit·선택 storyIds(카드 Viewed 요약은 별도 묶음 조회 가능). |
| 성공 결과 | storyId·visitedAt·Viewed·현재 허용 카드 또는 Story unavailable·historyGeneration·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | ReadingHistoryEntry 읽기. 삭제된/차단 원문 제목·썸네일 숨김; 기록 삭제 가능. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 설정 조회 실패면 원문 카드를 반환하지 않음. 네트워크 실패와 기록 없음 구분. |
| 검색·정렬·페이지 | 방문 시각 내림차순, 동점 T04. FE 최근500 창은 서버 보존 기간/개수 계약 아님. |
| 외부 의존·관련 영향·상세 설계 | 통계 Views/Reads API와 분리. |

<a id="api-lib-020"></a>

## API-LIB-020 — 활성 본문 방문 기록

`POST /v1/me/reading-visits`

요구·기능: [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-READ-005](../FUNCTIONAL_SPEC/READING.md#req-read-005)

FE 사용 지점: [reading-history/ReadingHistoryProvider.tsx](../../../FE/src/features/reading-history/ReadingHistoryProvider.tsx) · [reading-history/createReadingHistoryStore.ts](../../../FE/src/features/reading-history/createReadingHistoryStore.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 현재 활성·읽기 가능한 본문. |
| 주요 입력·검증 | storyId·유효 방문 시각·visitOperationId·기록 세대/동시 삭제 판정 근거. 서버 수신 시각과 클라이언트 시각을 구분. |
| 성공 결과 | 최신 방문 기록·Viewed·historyGeneration. |
| 논리 데이터·상태·함께 확정할 효과 | 같은 글의 최근 방문 갱신. 글별 이력 중복 없음, 통계 완독 이벤트 아님. 서버 세대/삭제 경계는 ReadingHistory 행 삭제 후에도 필요한 동안 검증 가능해야 하며 보호 근거를 지운 뒤 옛 방문을 새 것으로 인정하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 응답 유실 재시도는 같은 방문. 삭제 이전 방문의 늦은 재전송이 삭제 기록을 부활시키지 않도록 세대/삭제 경계 적용; 삭제 이후 실제 새 방문은 새 ID로 생성. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | T04/T08에서 삭제 경계와 방문 순서/시각 신뢰 계약 확정. FE 전체 snapshot 교체를 서버 쓰기로 복제하지 않음. |

<a id="api-lib-021"></a>

## API-LIB-021 — 개별 읽기 기록 삭제

`DELETE /v1/me/reading-history/{storyId}`

요구·기능: [REQ-READ-005](../FUNCTIONAL_SPEC/READING.md#req-read-005)

FE 사용 지점: [reading-history/createReadingHistoryStore.ts](../../../FE/src/features/reading-history/createReadingHistoryStore.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 확인 후. 원문 unavailable이어도 허용. |
| 주요 입력·검증 | operationId·기대 기록 version/삭제 경계. |
| 성공 결과 | 삭제 확인·새 기록 세대/경계·Viewed 변경. |
| 논리 데이터·상태·함께 확정할 효과 | 해당 방문 기록만 제거. 원문·북마크·통계 원시 이벤트 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 같은 삭제 재시도가 이후의 새 방문을 다시 삭제하지 않음. 확인 Cancel 미제출, 실패 Retry, Undo 없음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | late 방문 재전송 방지는 LIB-020과 공동 설계. |

<a id="api-lib-022"></a>

## API-LIB-022 — 전체 읽기 기록 삭제

`POST /v1/me/reading-history/clear`

요구·기능: [REQ-READ-005](../FUNCTIONAL_SPEC/READING.md#req-read-005) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004)

FE 사용 지점: [reading-history/createReadingHistoryStore.ts](../../../FE/src/features/reading-history/createReadingHistoryStore.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 전체 삭제 확인. |
| 주요 입력·검증 | operationId·expectedHistoryGeneration 또는 동등한 삭제 기준 snapshot. |
| 성공 결과 | 삭제 확정·새 generation·Viewed 무효화. |
| 논리 데이터·상태·함께 확정할 효과 | 확정 삭제 범위의 개인 이력만 제거. 동시 새 방문 포함 여부는 명시적인 선형화 경계로 정의. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 같은 clear 재전송은 최초 결과, 이후 새 방문까지 재삭제 금지. 실패/취소/계정 변경 구분. |
| 검색·정렬·페이지 | 전체 변경 명령, 페이지 일부만 삭제하면 안 됨. |
| 외부 의존·관련 영향·상세 설계 | T04/T08: 기록 세대·동시 삭제 구현. 통계 삭제/계정 삭제로 확장하지 않음. |

<a id="api-lib-023"></a>

## API-LIB-023 — Undo 작업 수명 시작·종료

`PUT /v1/me/library-scopes/{scopeId}`

요구·기능: [REQ-LIST-004](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-004) · [REQ-DISC-005](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005) · NFR-002 · NFR-003

FE 사용 지점: bookmarks/createUserListStore.ts · recommendations/createRecommendationStore.ts

논리 관계: LibraryUndoScope, ListItemRemoval, HiddenStory. 영역3 상세화에서 추가한 기술 계약이며 새 제품 UI가 아니다.

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·권한 | 로그인 actor·검증 JWT session_id와 일치하는 해당 store 수명 |
| 입력·검증 | 클라이언트 생성 scopeId UUID, operationId, expectedVersion, state=active/ended. 처음0, 종료 종결 |
| 결과 | 적용 버전·현재 scope. 같은 명령은 재실행 없음 |
| 함께 확정 | ended와 제거 Undo payload 정리. Show less 숨김은 유지하고 Undo만 종결 |
| 실패·중복·동시 | 첫 end가 active보다 먼저 와도 종결 행을 남김. 다른 세션404, 재활성409, 유실은 같은 명령 확인 |
| 조회·정렬 | 검색/페이지 없음 |
| 외부·인계 | 세션 폐기 확인은 account 읽기 adapter. 고정 시간만으로 종료하지 않음. 실제 권한/worker 검증 후속 |

정확한 필드·JSON·잠금·수명은 [상세](../DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-023), [DB](../DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md#db-lib-09), [검토](../../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)를 따른다.
