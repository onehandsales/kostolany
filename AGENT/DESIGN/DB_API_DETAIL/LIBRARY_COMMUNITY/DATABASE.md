# 목록·소통·탐색·공유 — DB 상세

[영역 기준](../LIBRARY_COMMUNITY.md) · [DTO](CONTRACTS.md) · [체크리스트](../../../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)

## 공통 컬럼·제약 적용

모든 표는 `app` schema의 설계이며 실제 테이블이 아니다. UUID v4/UTC `timestamptz(3)`·안전 bigint 규칙은 ACCOUNT를 따른다. 표의 기본 — 는 자동 기본값 없이 application이 값을 제공함을 뜻한다. nullable Y만 SQL NULL 허용. `version`과 모든 *_version/applied_version/public_epoch/saved_public_epoch/entitlement_version/세대는 bigint 안전 정수 CHECK를 적용한다. 일반 version·applied_version·공개 epoch는1 이상, 명시된 집합/세대/가상 버전·자격 version만0을 허용한다. nullable 값의 NULL은 해당 열 규칙을 따른다. timestamps는 서버 확정값이며 내용 불변의 성공 명령은 version은 증가해도 updated_at 표시 시각을 바꾸지 않는다. 실제 데이터 변경과 명령승인의 버전을 구분한다.

별도 명시 없는 모든 FK는 **ON DELETE RESTRICT / ON UPDATE NO ACTION**, ID 변경/재사용 없음. 상위 권한 철회는 물리 CASCADE로 해결하지 않는다. 여러 행 검증은 CHECK 함수로 다른 테이블을 조회하지 않고 지정된 application transaction/lock에서 검사한다. FK와 같은 행 CHECK/unique는 DB에도 적용한다. nullable 열의 조건부 필수는 IS NOT NULL까지 검사하며, SQL CHECK의 UNKNOWN 통과로 필수값을 우회하게 두지 않는다. 예: active removal은 original_index IS NOT NULL AND original_index>=0, active saved는 epoch/saved_at IS NOT NULL이다. UTF-16 길이는 `utf16_length(text)`의 검증된 불변 함수(보조평면 문자2·나머지1) CHECK와 application 검증을 함께 사용한다. 함수 구현/Unicode golden vector·DDL은 후속이다. JSONB는 허용필드/타입/크기를 제한하고 민감 원문을 범용 EAV로 옮기지 않는다.

DB-COM-01/02는 여러 nullable target을 PK로 삼을 수 없으므로 **id uuid NOT NULL, 서버발급, PK(id)** 를 공통 열로 추가한다. 아래 종류별 partial unique가 업무 자연키다. NULL이 포함된 하나의 일반 unique로 XOR 대상 중복을 막았다고 가정하지 않는다. 모든 row/column의 한글 의미는 후속 SQL COMMENT의 원문이다.

<a id="db-lib-01"></a>

## DB-LIB-01 `app.story_list`

개인/Publication 목록 원본. reading은 고정 private다.

연결: REQ-LIST-001~006; LIB-001~015, DIS-003/007/011, COM-008~020, SHR-001/003.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| owner_user_id | uuid | Y | null | 개인 소유 AppUser FK. Publication 소유와 XOR다. |
| owner_publication_id | uuid | Y | null | Publication FK. 관리 권한을 뜻하지 않는다. |
| kind | varchar(8) | N | — | reading/custom 허용. |
| name | text | Y | null | 활성 이름: NFC·trim·ECMAScript 공백 통합, 1..60 codepoint. 삭제 시 null. |
| name_key | text | Y | null | name의 locale 독립 Unicode 소문자 파생값. DB C 비교, 삭제 시 null. |
| description | text | Y | null | NFC, 0..280 codepoint. 공백/줄바꿈 보존. 활성 미설정은 빈 문자열, 삭제 시 null. |
| visibility | varchar(8) | N | 'public' | public/private 허용. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| metadata_version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| composition_version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| public_epoch | bigint | N | 1 | private 전환/삭제마다 증가하는 공개 수명. 1 이상. |
| reference_display | jsonb | N | '{}' | 보관 publishedLabel/capturedStoryCount/baselineSaves/baselineClaps/evidenceRef만 허용. 신규 목록은 빈 객체. 아래 검증 적용. |
| deleted_at | timestamptz(3) | Y | null | 전체 삭제 확정 시각. 복원 없음. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 생성 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 마지막 실제 내용 변경 시각이다. |

**키·제약·참조:** PK(id), owner 각 FK. owner XOR, reading⇒owner_user_id NOT NULL AND visibility=private AND deleted_at IS NULL. 활성⇒name/name_key/description NOT NULL, 삭제⇒세 필드 NULL. unique(owner_user_id) WHERE kind=reading. 활성 custom의 (owner_user_id,name_key)/(owner_publication_id,name_key) partial unique. reading의 name=읽기 목록·description=빈 문자열; custom은 읽기 목록/Reading list 정규화 예약어 거절. owner/kind/id는 불변. reference_display는 빈 객체 또는 모든 key가 있는 객체이며 null 금지, 숫자는 안전 비음수 정수, publishedLabel은 최대256 codepoint, evidenceRef는1..512 ASCII, JSON4KiB 이하 CHECK다. import에서 capturedStoryCount가 수록 항목 수 이상인지 검증한다. 실제 count와 별개이며 사용자 입력 불가다. 삭제 시 이 표시 객체도 빈 객체로 지운다.

**인덱스·조회 근거:** owner별 (created_at,id) WHERE deleted_at IS NULL; 공개 신원 (owner_user_id,created_at,id) 및 Publication 대응 partial; 공개 검색은 현재 접근 검증 후 후보 순회. unique는 이름 중복 경쟁을 막는다.

**변경·삭제·수명:** 메타5/7은 metadata_version CAS, delete6은 전체 version CAS. 소속/순서 변경은 composition_version+전체, note는 item version+전체. private는 epoch 증가로 모든 옛 saved 효력 종료. 삭제는 tombstone만 유지하고 항목/메모/Undo payload를 제거한다.

<a id="db-lib-02"></a>

## DB-LIB-02 `app.list_item`

목록 소속·순서·메모의 단일 원본.

연결: REQ-LIST-001/003/004; LIB-003/008~012/014.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| list_id | uuid | N | — | StoryList FK. |
| story_id | uuid | N | — | Story FK. |
| incarnation | uuid | N | — | 해당 추가/복구가 만든 새 UUID. 재사용 금지. |
| position | integer | N | — | 목록 내 0부터 시작하는 연속 위치. |
| note | text | Y | null | NFC 메모. whitespace-only 제출은 null. UTF-8 32768bytes 이하. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 생성 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 마지막 실제 내용 변경 시각이다. |

**키·제약·참조:** PK(list_id,story_id), unique(incarnation), unique(list_id,position) DEFERRABLE INITIALLY DEFERRED. CHECK position>=0 및 note 바이트 상한. 삭제/추가/정렬은 목록 잠금 아래 위치를 연속 재배치한다. FK list/story.

**인덱스·조회 근거:** (story_id,list_id)로 내 bookmark union·역참조, PK/list-position unique로 항목 조회. note 전문 GIN 없음.

**변경·삭제·수명:** remove는 이 행을 물리 제거하되 같은 TX에 LIB-04 증거를 남긴다. 기존 add는 위치/메모 불변이고 해당 pair의 active removal만 무효화한다. note CAS에는 incarnation+item version, reorder에는 compositionVersion+전체 storyId 순열.

<a id="db-lib-03"></a>

## DB-LIB-03 `app.saved_list`

타인 목록을 저장한 개인 참조와 최소 세대.

연결: REQ-LIST-005/006; LIB-013/015.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| saver_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| list_id | uuid | N | — | StoryList FK. |
| active | boolean | N | false | 사용자가 저장한 의도. |
| saved_public_epoch | bigint | Y | null | 그 저장이 확인한 list.public_epoch. 미저장은 null. |
| saved_at | timestamptz(3) | Y | null | false→true 실제 저장 시각. 해제 시 null. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 변경 시각. |

**키·제약·참조:** PK(saver_id,list_id), 양쪽 FK. CHECK active⇒epoch>=1 AND saved_at IS NOT NULL; inactive⇒epoch/saved_at NULL. self-save는 현재 owner query로 transaction 검사. effectiveSaved=active AND epoch=currentPublicEpoch AND public AND notDeleted; Block은 effective 표시만 제한.

**인덱스·조회 근거:** (saver_id,saved_at,list_id) WHERE active; (list_id,saved_public_epoch) WHERE active는 역참조·효력 점검.

**변경·삭제·수명:** private→public 뒤 active=true 과거 행이 남아도 epoch 불일치로 저장 아님. false 요청은 private/삭제/차단이어도 본인 참조 해제 가능. 이후 true는 새 operation/expectedVersion/expectedPublicEpoch 필요. 비활성 version 행 유지.

<a id="db-lib-04"></a>

## DB-LIB-04 `app.list_item_removal`

특정 제거의 원복 자료와 최소 명령 근거.

연결: REQ-LIST-004; LIB-009/010/023.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| operation_id | uuid | N | — | 최초 remove 명령. actor와 unique. |
| request_fingerprint | bytea | N | — | 정규화 명령 SHA-25632byte. |
| scope_id | uuid | N | — | LIB-09 FK. Undo 없는 remove는 SYS receipt만 사용. |
| list_id | uuid | N | — | StoryList FK. |
| story_id | uuid | N | — | Story FK. |
| removed_incarnation | uuid | N | — | 제거된 항목 UUID. 행 삭제 후 증거이므로 item FK 아님. |
| state | varchar(16) | N | — | active/restored/invalidated/ended. |
| note_snapshot | text | Y | null | 원래 note. 무메모도 null. active 외에는 null. |
| previous_story_id | uuid | Y | null | 제거 당시 앞 항목 Story FK. 없으면 null. |
| next_story_id | uuid | Y | null | 제거 당시 뒤 항목 Story FK. 없으면 null. |
| original_index | integer | Y | null | 제거 당시 위치. active만 0 이상. |
| applied_version | bigint | N | — | remove 당시 목록 전체 version. |
| restored_incarnation | uuid | Y | null | 복구 결과 항목 UUID. restored일 때만 필수. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 제거 확정 시각. |

**키·제약·참조:** PK(id), unique(actor_id,operation_id), FK actor/scope/list/story 및 이웃Story. CHECK fingerprint32, state enum, active⇒original_index>=0, non-active⇒note/previous/next/original_index NULL, restored와 restored_incarnation 존재 동치. scope actor 일치는 (scope_id,actor_id) 복합 FK. unique(list_id,story_id) WHERE state=active.

**인덱스·조회 근거:** (scope_id,state), (list_id,story_id,state)로 종료·재추가 무효화; actor-operation unique는 유실 remove 복구.

**변경·삭제·수명:** 확정 remove와 snapshot은 원자. restore 명령은 SYS receipt에 결과 incarnation 참조. 소비/무효화 뒤 민감 snapshot 즉시 지우고 최소 표식 유지. 새 추가가 먼저면 옛 restore 거절. source scope 종료는 서버 종결 행으로 판정.

<a id="db-lib-05"></a>

## DB-LIB-05 `app.highlight`

본인 구절·저장 당시 표시 원본.

연결: REQ-READ-003/004; LIB-016~018.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| owner_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| story_id | uuid | N | — | Story FK. |
| revision_id | uuid | N | — | 같은 Story PublishedRevision FK. |
| representation | varchar(16) | N | — | body/elementary/middle/high/adult. |
| start_utf16 | integer | N | — | UTF-16 시작, 0 이상. |
| end_utf16 | integer | N | — | 배타 끝, start보다 큼. |
| quote | text | N | — | 해당 표현 substring과 정확히 같은 원문. 상한은 content 표현 길이. |
| title_snapshot | text | N | — | 서버에서 확인한 저장 당시 제목. |
| author_name_snapshot | text | N | — | 서버에서 확인한 저장 당시 작가명. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 최초 저장 시각. 같은 범위 반복 저장은 유지. |

**키·제약·참조:** PK(id), unique(owner_id,story_id,revision_id,representation,start_utf16,end_utf16). 복합 FK(story_id,revision_id)→published_revision(story_id,id), owner/story FK. representation/범위 CHECK; level 존재·본문 정확 일치·surrogate/선택가능 경계는 content port 검증. ID 자체가 incarnation.

**인덱스·조회 근거:** (owner_id,created_at DESC,id ASC), (owner_id,story_id,revision_id,representation); revision 역참조는 복합 unique의 순서와 별도 (revision_id) 필요.

**변경·삭제·수명:** LIB-017은 highlight_collection_version CAS. 동일 활성 범위는 기존 row/시각 반환. 삭제 때 원문 snapshot 물리 제거+집합 version 증가+SYS receipt. block 후 본인 조회/삭제 허용; 새 저장/원문 열기는 current 접근.

<a id="db-lib-06"></a>

## DB-LIB-06 `app.reading_history`

계정·글별 최신 활성 방문.

연결: REQ-READ-001/005; LIB-019~022.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| story_id | uuid | N | — | Story FK. |
| visit_id | uuid | N | — | 현재 최종 방문의 operation UUID. |
| visited_at | timestamptz(3) | N | — | 서명된 방문 문맥의 서버 관측 시각. |
| clear_generation | bigint | N | — | 해당 방문의 사용자 clear 세대, 0 이상. |
| story_boundary_version | bigint | N | — | 해당 확정 후 글별 경계 version, 1 이상. |

**키·제약·참조:** PK(user_id,story_id); 복합 FK(user_id,story_id)→history_story_boundary. story/user FK. 음수 금지. 클라이언트 timestamp를 직접 저장하지 않는다.

**인덱스·조회 근거:** (user_id,visited_at DESC,story_id ASC), (story_id) 역참조.

**변경·삭제·수명:** 개별/전체 삭제는 행을 물리 제거한다. 경계 행은 보존. 늦은 방문 token은 세대/CAS로 거절, 반복 성공은 현재 상태만 조회. 통계/북마크/반응 쓰기 없음.

<a id="db-lib-07"></a>

## DB-LIB-07 `app.library_user_state`

빈 집합에도 남는 개인 집합/clear 경계.

연결: REQ-READ-003/005; LIB-016~022.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| highlight_collection_version | bigint | N | 0 | 강조 집합 버전. 무행 가상값0. |
| history_collection_version | bigint | N | 0 | 이력 집합 버전. 쓰기/clear에 증가. |
| history_clear_generation | bigint | N | 0 | 전체 삭제 전후 판정. clear에서만 증가. |

**키·제약·참조:** PK/FK(user_id). 각 값 0..안전 정수. GET은 가상0, 최초 명령은 actor 잠금으로 insert. 명령이 바꾸는 집합만 증가한다.

**인덱스·조회 근거:** PK 이외 없음. 계정별 조회/경계 잠금만 필요.

**변경·삭제·수명:** 개인 데이터가0개여도 남는다. 이력 삭제가 강조 version을 바꾸지 않는다. 별도 팔로우·목록 버전을 이 singleton에 합치지 않는다.

<a id="db-lib-08"></a>

## DB-LIB-08 `app.history_story_boundary`

삭제 후에도 남는 글별 방문 CAS.

연결: REQ-READ-005; LIB-019~022.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| story_id | uuid | N | — | Story FK. 제목/본문을 복사하지 않는다. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| last_operation_id | uuid | N | — | 마지막 visit/delete 명령 ID. |

**키·제약·참조:** PK(user_id,story_id), user/story FK. version>=1. 무행 가상0. clear는 사용자 generation을 바꾸므로 이 행들을 삭제/리셋하지 않는다.

**인덱스·조회 근거:** (story_id) 역참조. 사용자 PK prefix로 전체 조회.

**변경·삭제·수명:** visit/delete마다 version+1. history0행이어도 삭제 경계 보존. minimum receipt와 함께 오래된 visit/delete를 차단한다.

<a id="db-lib-09"></a>

## DB-LIB-09 `app.library_undo_scope`

기존 FE scope의 서버 종결 경계. 새 제품 세션 아님.

연결: REQ-LIST-004, NFR-002/003; LIB-009/010/023.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 클라이언트가 작업 수명 시작 시 생성한 UUID v4다. 소유권은 JWT와 서버 최초 결속으로 검증한다. |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| auth_session_id | uuid | N | — | 검증 JWT session_id. Auth 관리표 FK로 세션 삭제와 cascade하지 않는다. |
| state | varchar(8) | N | — | active/ended. ended 종결. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | scope 최초 수신 시각. |
| ended_at | timestamptz(3) | Y | null | 종결 시각. active는 null. |

**키·제약·참조:** PK(id), unique(id,actor_id); actor FK. ended_at 존재와 state=ended 동치. scopeID 소유자/인증세션 불변. 첫 end(expectedVersion=0)도 terminal 행 생성 허용하여 늦은 active 요청을 거절한다.

**인덱스·조회 근거:** (actor_id,auth_session_id,state)로 인증 수명 종료 정리. row-count/time만으로 다른 세션을 종료하지 않는다.

**변경·삭제·수명:** 정상 scope종료/확인된 Auth세션 폐기에서 ended+해당 removal payload 제거. provider 미확인시 보류. minimum ended 표식은 신원 수명. scope당 앱 재시작 복원 UI를 새로 제공하지 않는다.

<a id="db-com-01"></a>

## DB-COM-01 `app.follow`

세 종류 Follow와 작가 이메일 선택.

연결: REQ-SOC-002, REQ-AUTH-005, REQ-DISC-004; COM-001~003, ACC-006, DIS-001/008/012.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 관계 명령 확정 시각. |
| target_kind | varchar(16) | N | — | writer/publication/topic. |
| writer_id | uuid | Y | null | AppUser FK. kind=writer에서만 필수. |
| publication_id | uuid | Y | null | Publication FK. 해당 kind에서만 필수. |
| topic_id | uuid | Y | null | Topic FK. 해당 kind에서만 필수. |
| active | boolean | N | false | 팔로우 여부. |
| writer_email_enabled | boolean | N | false | 활성 writer 관계만 true 가능. |
| followed_at | timestamptz(3) | Y | null | 새 팔로우 시각, 비활성 null. |

**키·제약·참조:** PK(id), 종류별 unique(actor_id,writer_id/publication_id/topic_id) partial이다. CHECK kind/FK XOR, writer_id<>actor_id, email⇒active AND writer_kind. active와 followed_at 존재 동치.

**인덱스·조회 근거:** 종류별 target FK+actor WHERE active는 followers 역조회; actor prefix unique는 본인 관계. 정렬 명칭은 공개 신원 query에서 읽음.

**변경·삭제·수명:** 새 Follow false→true email=false; Unfollow active=false/email=false 원자. 같은 active 값은 version만 새 승인 명령으로 증가하고 followed_at은 보존. topic 최소3은 onboarding 전이 검사이지 Unfollow 제한 아님.

<a id="db-com-02"></a>

## DB-COM-02 `app.mute`

작가/Publication 개인 추천 제외.

연결: REQ-SOC-003, REQ-DISC-004; COM-004/005, DIS 추천.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 관계 명령 확정 시각. |
| target_kind | varchar(16) | N | — | writer/publication. |
| writer_id | uuid | Y | null | AppUser FK. |
| publication_id | uuid | Y | null | Publication FK. |
| active | boolean | N | false | 음소거 여부. |

**키·제약·참조:** kind/FK XOR, 종류별 unique(actor,target) partial, 양쪽 FK. 본인 writer 음소거를 현 자료에 없는 새 금지로 확정하지 않는다.

**인덱스·조회 근거:** actor별 active partial; 각 target FK 역참조.

**변경·삭제·수명:** 해제해도 최소 version행 유지. follow·이메일·직접 읽기·저장 삭제 없음.

<a id="db-com-03"></a>

## DB-COM-03 `app.block`

개인 작가 차단.

연결: REQ-SOC-003/007; COM-004/006/021 및 current 접근.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| writer_id | uuid | N | — | 차단 대상 AppUser FK. |
| active | boolean | N | false | 차단 여부. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 마지막 명령 확정 시각. |

**키·제약·참조:** PK(actor_id,writer_id), AppUser FK 둘, CHECK actor_id<>writer_id.

**인덱스·조회 근거:** PK로 개인 검사; (writer_id,actor_id) FK 역참조. 상대방 전체 Block 목록 공개 없음.

**변경·삭제·수명:** actor 잠금으로 다른 개인 쓰기와 직렬화. report 선택차단도 같은 행/버전. 해제 후 옛 report replay는 Block 재적용하지 않음.

<a id="db-com-04"></a>

## DB-COM-04 `app.hidden_story`

Show less/Undo 상태.

연결: REQ-DISC-001/005; COM-004/007, DIS-001/013.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| story_id | uuid | N | — | Story FK. |
| active | boolean | N | false | 개인 숨김 여부. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| hide_operation_id | uuid | Y | null | 현재 hide의 명령 UUID. false면 null. |
| scope_id | uuid | Y | null | 현재 hide의 LIB-09 수명. false면 null. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 확정 시각. |

**키·제약·참조:** PK(actor_id,story_id), actor/story/scope FK. active⇒hide_operation_id/scope_id 필수, inactive⇒둘 null. scope actor 복합 FK. Undo는 현재 hideOperationId/expectedVersion/same scope 검사.

**인덱스·조회 근거:** (story_id) 역참조, actor active partial은 추천 제외.

**변경·삭제·수명:** scope 종료는 hidden 상태를 해제하지 않는다. Undo 권한만 종결한다. 저장 목록/이력/원문 보존. 새 hide가 과거 Undo에 덮이지 않음.

<a id="db-com-05"></a>

## DB-COM-05 `app.clap_contribution`

actor별 글/목록 박수 기여.

연결: REQ-SOC-004; COM-008/009.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| target_kind | varchar(8) | N | — | story/list. |
| story_id | uuid | Y | null | Story FK. |
| list_id | uuid | Y | null | StoryList FK. |
| count | smallint | N | 0 | 본인 기여0..50. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |

**키·제약·참조:** PK(id), target XOR, 종류별 unique(actor_id,target FK) partial, CHECK count BETWEEN0 AND50. FK actor/story/list.

**인덱스·조회 근거:** (story_id) 또는(list_id)로 SUM; actor-target unique로 mine. 집계 테이블 없이 같은 snapshot에서 합계 계산.

**변경·삭제·수명:** addOne/resetMine은 version CAS+SYS receipt. 50에서 addOne은409 CLAP_LIMIT_REACHED. reset은 내count만0, 다른actor 보존. 0행도 version 유지.

<a id="db-com-06"></a>

## DB-COM-06 `app.discussion`

글/목록의 토론 상태와 조회 변화 버전.

연결: REQ-SOC-005/006/009; COM-010~020.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| target_kind | varchar(8) | N | — | story/list. |
| story_id | uuid | Y | null | Story FK. |
| list_id | uuid | Y | null | StoryList FK. |
| state | varchar(8) | N | 'open' | open/closed/hidden. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| responses_version | bigint | N | 0 | 응답/반응/숨김 변경마다 증가하는 조회 버전. |
| reference_missing_roots | integer | N | 0 | 검증 보관자료의 미수록 root 표시 수. 실제 count와 별도. |
| reference_evidence | text | Y | null | 보관 seed 근거ID. 실제 신규는null. |

**키·제약·참조:** PK(id), story/list 각각 unique partial, XOR. CHECK state/음수금지, reference_missing_roots>0⇒evidence필수. owner 컬럼 없음, 대상에서 도출. 모든 FK RESTRICT.

**인덱스·조회 근거:** story/list unique가 target lookup. 불필요한 state 단독 인덱스 없음.

**변경·삭제·수명:** 무행은 가상open/id=null/version0. 최초 response/state 명령이 상위 target lock/unique로 생성. stateVersion과 responsesVersion 분리. list삭제 후 일반 접근거부; 원본 응답 cascade없음.

<a id="db-com-07"></a>

## DB-COM-07 `app.response`

댓글·답글·삭제 자리와 보관 표시.

연결: REQ-SOC-005/006/008/009; COM-011~021.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| discussion_id | uuid | N | — | Discussion FK. |
| author_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| parent_id | uuid | Y | null | 같은 discussion Response FK, root는null. |
| body | text | Y | null | trim한 본문. 원시 요청5000UTF-16 검사 후 저장. deleted면null. |
| deleted | boolean | N | false | 삭제 자리. |
| hidden | boolean | N | false | 개별 숨김. 전체 discussion 상태와 별개. |
| relevance | integer | N | 0 | 현재 FE의 정수 정렬값. 신규0, import 값은 int32 범위·근거 필요. 새 추천 점수 계산 아님. |
| reference_display | jsonb | N | '{}' | dateLabel/excerptOnly/baselineClaps/evidence만 허용,4KiB이하. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 원래 작성 시각. 수정으로 정렬시각 변경 없음. |
| edited_at | timestamptz(3) | Y | null | 본문 편집 시각, 처음null. |

**키·제약·참조:** PK(id), unique(discussion_id,id), FK(discussion_id,parent_id)→response(discussion_id,id), author/discussion FK. CHECK parent<>id, deleted⇔body IS NULL, 활성 body nonblank 및UTF-16<=5000. parent는 생성후불변·기존부모만 참조하여cycle금지. 숨김은deleted와별개, 삭제시hidden=false. reference_display typed검증·유효 JSON객체, deleted면 baselineClaps key 부재 CHECK다.

**인덱스·조회 근거:** (discussion_id,parent_id,created_at DESC,id ASC) root/reply; root partial (discussion_id,relevance DESC,created_at DESC,id) +author 우선 병합; (author_id) FK/본인검사. parent composite index에 discussion prefix 포함.

**변경·삭제·수명:** 삭제 body/quote 제거·reaction효력 종료, author/parent 유지. 본문편집은quote/parent변경금지. descendants는 재귀query(순환방어), 기술 timeout 초과는503이며 일부 트리를 성공으로 반환하지 않음. 깊이1 제한없음.

<a id="db-com-08"></a>

## DB-COM-08 `app.response_quote`

응답 생성 당시 구절. 개인 highlight와 별개.

연결: REQ-READ-004, REQ-SOC-005; COM-011~016.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| response_id | uuid | N | — | Response PK/FK. |
| story_id | uuid | N | — | 토론 대상 Story FK. |
| revision_id | uuid | N | — | Story의 PublishedRevision FK. |
| representation | varchar(16) | N | — | body 또는 기존4수준. |
| start_utf16 | integer | N | — | 0 이상 시작. |
| end_utf16 | integer | N | — | 배타 끝, start보다 큼. |
| text | text | N | — | 정확한 본문 substring. |

**키·제약·참조:** PK/FK(response_id), 복합 FK(story_id,revision_id)→revision, 범위/enum CHECK. response discussion이같은Story인지 transaction 검증. list discussion quote금지.

**인덱스·조회 근거:** (story_id,revision_id) 역참조. response PK로 조립.

**변경·삭제·수명:** create와같이원자저장. edit에서는불변. delete시물리제거; 본문revision은유지.

<a id="db-com-09"></a>

## DB-COM-09 `app.response_reaction`

타인 응답에 대한 단일 반응.

연결: REQ-SOC-008; COM-011~017.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| response_id | uuid | N | — | Response FK. |
| active | boolean | N | false | 본인 반응 여부. |
| version | bigint | N | 1 | 단조 증가 저장 버전이며 1..9007199254740991이다. |

**키·제약·참조:** PK(actor_id,response_id), 두FK. actor<>response.author cross-row는 transaction검사. current nondeleted/nonhidden검사와변경같은discussion잠금.

**인덱스·조회 근거:** (response_id,actor_id) WHERE active로집계, 별도(response_id) FK역참조.

**변경·삭제·수명:** 삭제응답의active행은false+version증가, 늦은reaction은대상terminal검사거절. 합계는유효active count. 신규반응으로50회clap모델사용금지.

<a id="db-com-10"></a>

## DB-COM-10 `app.report`

신고 원본·확정 결과·선택 차단의 당시 근거.

연결: REQ-SOC-007/003; COM-021/022.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| actor_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| operation_id | uuid | N | — | actor안의신고명령ID. |
| request_fingerprint | bytea | N | — | 32byteSHA-256. |
| target_kind | varchar(8) | N | — | story/writer/list/response. |
| story_id | uuid | Y | null | 종류와 일치하는 실제 대상 FK. |
| writer_id | uuid | Y | null | 종류와 일치하는 실제 대상 FK. |
| list_id | uuid | Y | null | 종류와 일치하는 실제 대상 FK. |
| response_id | uuid | Y | null | 종류와 일치하는 실제 대상 FK. |
| discussion_id | uuid | Y | null | response신고만필수,해당Response와같은Discussion. |
| reason | varchar(16) | N | — | spam/harassment/rulesViolation/aiGenerated. |
| details | text | N | '' | 원시<=2000UTF-16.선택입력기본빈문자열;임의trim안함. |
| also_block | boolean | N | false | 사용자가제출한차단선택. |
| blocked_writer_id | uuid | Y | null | 그신고에서확정한작가ID.AppUserFK. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 접수확정시각. |

**키·제약·참조:** PK(id),unique(actor_id,operation_id);targetkind/FK XOR;fingerprint32;reasonCHECK;UTF-16details검사. response대상은FK(discussion_id,response_id)→response(discussion_id,id). alsoBlock⇔blockedWriterId존재,대상실제작성자일치·noself는transaction검사. 다른대상은discussion_id=null.

**인덱스·조회 근거:** unique(actor,operation)결과조회. 각targetFK partial역참조,신고관리화면을위한추측검색인덱스추가없음.

**변경·삭제·수명:** 원문과차단원자. replay최초report결과만,현재Block과별도. 민감details는본인결과query에기본반환안함. 운영보존/처리종결LC-H03과구분;자동제재없음.

<a id="db-shr-01"></a>

## DB-SHR-01 `app.friend_link_grant`

동일발급명령의URL복구와Story별검증근거.

연결: REQ-SHARE-002/003, REQ-MEM-009; SHR-002/003, CNT-001/002.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 서버가 발급한 UUID v4 식별자다. |
| issuer_id | uuid | N | — | 명령 행위자 AppUser FK다. |
| story_id | uuid | N | — | Story FK. |
| operation_id | uuid | N | — | 발급명령UUID. |
| request_fingerprint | bytea | N | — | 명령SHA-25632byte. |
| key_id | varchar(64) | N | — | 보호된 HMAC 키의 비밀 아닌 식별자. ASCII [A-Za-z0-9_-] 1..64자. |
| token_digest | bytea | N | — | 완성token의SHA-25632byteunique.복구는키와payload. |
| issued_origin | text | N | — | 발급당시허용HTTPSorigin<=4096codepoint. |
| qualification | varchar(8) | N | — | author/friend. |
| entitlement_version | bigint | Y | null | friend일때검증자격version;author면null. |
| issued_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 발급확정시각. |

**키·제약·참조:** PK(id),unique(issuer_id,operation_id),unique(token_digest),issuer/story FK. fingerprint/digest32;qualificationenum,friend⇔entitlement_version>=0,author⇒null. grantimmutable. 임의expired/revoked열을새제품정책으로추가하지않음.

**인덱스·조회 근거:** (story_id),(issuer_id,issued_at,id)역참조/결과확인. token검증은PK조회+constant-timeMAC검사.

**변경·삭제·수명:** 발급시access/author-or-Friend검증. 동일명령기존grant로같은URL재구성. 식별자수명동안최소grant/키보존,운영키폐기/침해대응시LC-E03검토. URLtoken일반로그제외.

<a id="shared-storage"></a>

## 기존 저장 구조와 연결

DB-SYS-01은 ACCOUNT의 최소 열을 재사용한다. 이번 command_kind는 길이32 이하 `library.list.create|edit|delete|visibility`, `library.item.add|remove|restore|note|order`, `library.saved.set`, `library.highlight.add|delete`, `library.history.visit|delete|clear`, `library.scope.set`, `community.follow.set|email.set|mute.set|block.set|hidden.set|clap.command`, `community.response.create|edit|delete|react|visibility`, `community.discussion.state`를 각각 완전한 문자열로 조합한다. report와friend발급은 전문행 자체가 receipt이므로 중복저장하지 않는다. Undo가능 remove는 LIB-04가 원본이나 SYS에도 최소결과참조를 남겨 공통결과형을 사용하고 note원문은 복제하지 않는다.

공통 최소 열에 이번 종류만 `result_id uuid NULL`(생성목록/강조/응답/제거/복구incarnation 참조), `result_kind varchar(24) NULL`(list/item/removal/highlight/history/scope/relationship/clap/discussion/response) 을 더한다. 둘은 함께 null 또는 함께존재. 조회권한은 commandKind의 소유모듈이 검사하며 generic result FK를 가짜로 만들지 않는다. 적용 버전은 각 API 결과형에서 명시한 단위(목록 전체/개인 집합/관계/응답)의 승인 버전이고 receipt 원문body/과거응답 저장 없음. `target_id`는 목록/글/관계target/응답/scope, clear와highlight create는actorID; 경로/typedkind는지문에포함. requestFingerprint를비교할필요없이유실결과조회로명령을재실행하지않는다.

**영역 밖 원본:** ACC profile 사진·공개identity, CAT topic/Publication/curation, CNT story/revision/level은 기존 상세를 참조한다. quote FK는CNTrevision, 사진bytes는Storage, 이영역별asset복사없음. `QRY-02` bookmark union, `QRY-04` feed/search, `QRY-06` 주소/카드, `QRY-07` 현재토론/반응은SQLquery DTO이며추가원본테이블아님. follower/clap/count는실제관계집계와referenceDisplay를구분한다. 세션의scroll/검색어/SaveTo선택/답글펼침/Share색상은DB비대상이다.

<a id="catalog-extension"></a>

## CAT-05 배치 보완과 읽기 책임

기존 [카탈로그 컬럼표](../CONTENT_ASSETS/DATABASE.md#db-cat-05)에 `context_story_id uuid NULL`(Story FK)과 `list_id uuid NULL`(StoryList FK)을 추가한다. context_kind 허용값에 story, target_kind에 list를 추가하고 기존XOR/partialunique/역참조인덱스를같이확장한다. 원래 global/작가/Publication/topic/curation조합은유지한다.

추가 허용 matrix: global의 `for_you/following_seed/explore_recommended`→story, `catalog`→story/writer/publication/list, `onboarding/refine/explore_suggestions`→writer/publication/topic; story의 `more_from_author/related`→story. 기존featured/staff_picks/trending/토픽stories/작가pinned/curationpreview는그대로다. `catalog`는typedkind별position의명시순서이며globalcontext의공간중복을피하려고slot+target_kind+position으로unique범위를구체화한다. 그외mixed추천slot은전체positionunique로교차종류순서를보존한다. 같은target은한문맥/slot에서중복금지.

카탈로그 import가관련원본/배치를한번에확정하고query fingerprint에포함한다. 사용자제품편성UI·clicklog·ML저장소없음. 신규 작성 글은 검색/자기 공개 프로필에서 현재 발행 원본 순서로 제공한다. 홈·토픽·본문 관련 글·추천의 미배치 결과를 자동으로 채우지 않는다. 보관작가/팔로워/반응/미수록본문은운영Auth계정·관계로조작하지않고CA-E02매핑전fixture로남긴다.


### 미디어·반응·조회 소비자 인계

LIB-006/007/009/012는 변경된 listId/version/compositionVersion/publicEpoch를 읽기 포트에 반영한다. MED-004/005는 이 현재 권한·구성을 재검사하며 목록 제거 Undo가 파일 다운로드 복원이라는 뜻은 아니다. 이미 기기에 전달된 bytes의 원격 회수/즉시 삭제를 보장하지 않는다. manifest/캐시 정리·실제 오프라인 재검증은 미디어 상세의 책임이고 이 영역에 새 삭제 큐를 만들지 않는다.

response dateLabel·excerptOnly·baselineClaps는 DB-COM-07.reference_display의 보관 표시다. 허용 key별 타입은 dateLabel:string 최대256 codepoint, excerptOnly:boolean, baselineClaps:비음수 안전 정수, evidence:1..512 ASCII다. 빈 객체 또는 evidence가 있는 제한 객체, null 금지·4KiB 이하 CHECK와 import 검증을 적용한다. 새 응답에는 빈 객체이며 relevance=0이다. 삭제되면 body/quote와 baselineClaps 표시를 제거하고 dateLabel/작성자/자리만 유지한다. 반응 표시에서 baseline을 실제 기여와 합산하되 삭제 자리에는0을 표시한다.

원본 접근 불가 후 목록/History는 개인 소유 ID/경계만 유지하고 다른 사람의 원문 카드/제목을 노출하지 않는다. Highlight는 기존 FE의 개인 저장 snapshot 예외를 그대로 사용한다. 목록/하이라이트의 전체 데이터 보존과 메모리 화면 초기화, 전체 History 삭제와 통계 인정 원본을 분리한다.
