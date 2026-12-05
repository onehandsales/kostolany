# 콘텐츠·카탈로그·사진/파일 — DB 상세

[영역 기준/상태/트랜잭션](../CONTENT_ASSETS.md) · [HTTP/DTO](API.md) · [전체 구성표](../../DB_API_FOUNDATION/TABLE_CATALOG.md)

이 문서는 19 개 기존 후보(CAT7·CNT8·AST4)의 컬럼·제약 계약이다. 실제 DDL/DB 적용은 후속이다. 각 표의 역할과 의미는 이후 한국어 한 줄 COMMENT 의 원문이다. 열을 쉼표로 묶은 행은 **열마다 같은 타입/NULL/기본값 규칙**을 적용한다. `N`=NOT NULL, `Y`=nullable, `—`=자동 기본값 없음/명령이 명시한다. 모든 FK 는 별도 기재가 없으면 ON DELETE RESTRICT / ON UPDATE NO ACTION 이다. UUID PK 는 서버 또는 허용된 클라이언트의 v4 를 명령에서 명시하고 DB 가 임의 재발급하지 않는다.

모든 `version`/`stored_version`/`document_version`은 bigint, 범위 1..9007199254740991(편집 document_version 만 0 허용)이다. timestamp 는 timestamptz(3), 생성 기본 CURRENT_TIMESTAMP, 승인된 변경 시 [공통 처리 시각](../ACCOUNT.md#write-protocol)을 명시한다. `updated_at>=created_at` CHECK. 문자열 길이/배열/JSON 제약은 API 와 동일하며 row 내부는 CHECK, 다른 행의 권한/최대 개수/동일 본문 투영은 잠금 아래 application 으로 검증한다. 교차 행 SELECT 를 CHECK 함수로 숨기지 않는다.

<a id="catalog-tables"></a>

## 카탈로그 저장

catalog 원본은 신뢰된 import application 이 검증하여 같은 transaction 에서 교체한다. 새로운 사용자용 관리 API/자동 추천 정책을 만들지 않는다. import 에도 FK·version·자산/명령 불변식을 적용한다. 표시 label 과 실제 관계/집계를 구분한다. 이름/handle/URL 제한은 기술 보호값이며 현재 Medium 제품 제한이라고 주장하지 않는다.

<a id="db-cat-01"></a>

### DB-CAT-01 `app.publication`

독립된 공개 Publication 의 식별·소개를 보관한다. REQ-WRITE-005/006·DISC-001~003·SOC-001~003·SHARE-003; CNT-001/009·DIS/COM/SHR 읽기 port.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | Publication 식별자다. |
| name | text | N | — | 공개 이름이며 trim nonblank·최대 256 codepoint 다. |
| handle | text | Y | null | 제공된 공개 handle 이며 최대 256 codepoint 다. 이름과 ID 를 대체하지 않는다. |
| bio | text | N | '' | 짧은 소개이며 최대 4096 codepoint 다. |
| website | text | Y | null | HTTP/HTTPS 공개 주소이며 최대 4096 codepoint 다. |
| about | text[] | N | '{}' | 순서 있는 소개 문단이며 64 개·각 4096 codepoint 이하, null 원소 금지다. |
| verified | boolean | N | false | 검증된 카탈로그 표시값이다. 멤버십 권한이 아니다. |
| avatar_bundle_key | text | Y | null | 배포 manifest 의 허용 정적 이미지 키이며 최대 256 ASCII 다. URI·임의 경로가 아니다. |
| reference_labels | jsonb | N | '{}' | 보관 자료의 followers/followingCount/memberSince/friendSince/friend/evidenceRef 표시값만 담는 제한된 객체다. |
| active | boolean | N | true | 새 선택/탐색에 노출할 수 있는 카탈로그 상태다. 기존 글 본문을 삭제하지 않는다. |
| version | bigint | N | 1 | 카탈로그 변경 버전이다. |
| created_at, updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 카탈로그 생성·수정 시각이다. |

PK(id). handle 은 전체 사용자 namespace 와 같다고 가정하지 않으며 unique 를 강제하지 않는다. reference_labels 는 허용 key 만, followers/memberSince/friendSince 는 string 최대 256, friend 는 boolean, followingCount는 비음수 안전 정수, evidenceRef는1..512 ASCII이며 비어 있지 않은 객체에 필수다. 전체 4KiB; 생략은 미제공, null 불허다. 실제 팔로워·거래·작성권의 원본으로 사용하지 않는다. 운영 자료에는 실제 projection 을 쓰며 fixture label 은 `reference` 출처로만 반환한다. 인덱스: PK, `(active,name,id)`는 발행 가능 목록 join 이후 정렬 보조 후보, 실제 EXPLAIN 뒤 채택. 이름 substring 에 B-tree 가 해결된다고 주장하지 않는다.

<a id="db-cat-02"></a>

### DB-CAT-02 `app.publication_write_access`

계정의 현재 Publication 발행 자격이다. REQ-WRITE-005/006; CNT-005/006/009.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 자격을 가진 AppUser 다. |
| publication_id | uuid | N | — | 발행 가능한 Publication 이다. |
| active | boolean | N | true | 현재 발행 허용 여부다. |
| version | bigint | N | 1 | 자격 변경 세대다. |
| granted_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 자격 부여 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 마지막 자격 변경 시각이다. |

PK(user_id,publication_id), 양쪽 FK. CHECK updated_at>=granted_at. 목록 조회 인덱스 `(user_id,publication_id) WHERE active`; Publication 별 관리/참조 확인은 `(publication_id,user_id)`. application 은 actor→Publication→access 를 잠근 뒤 현재 active 를 검사한다. import 철회도 Publication→access 순서이며 뒤에 AppUser 를 잠그지 않는다. 철회가 먼저면 발행 실패, 발행이 먼저면 당시 유효한 발행은 유지한다. 자격이 없다고 본인 개인 발행을 금지하지 않는다. 실제 부여 대상은 CA-E02.

<a id="db-cat-03"></a>

### DB-CAT-03 `app.topic`

온보딩·관심사·발행·공개 탐색의 공통 토픽 사전이다. REQ-AUTH-005·DISC-001~004·WRITE-005; CNT-005/006/008·ACC-006·DIS-004~006·COM-002.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 모든 사용처가 공유하는 토픽 ID 다. |
| name | text | N | — | 표시 이름이며 nonblank·256 codepoint 이하, 같은 이름도 다른 ID 일 수 있다. |
| publishing_search_key | text | N | — | 이름의 NFD→U+0300..036F 및 ECMAScript 공백 제거→locale 소문자 변환 파생값이다. |
| catalog_position | integer | N | — | 원본 사전 순서이며 0 이상이다. |
| publishing_default_rank | integer | Y | null | 기본 발행 목록에서 먼저 보여줄 순위이며 0 이상이다. |
| reference_labels | jsonb | N | '{}' | 보관 followers/storyCount(각256 codepoint 문자열)와 evidenceRef(1..512 ASCII, 비어 있지 않은 객체에 필수)만 담는 4KiB 이하 표시 객체다. |
| active | boolean | N | true | 새 선택 가능한지 나타낸다. |
| version | bigint | N | 1 | 사전 행 버전이다. |
| created_at, updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 생성·수정 시각이다. |

PK(id), unique(catalog_position). 이름 unique 없음. 검색 key 는 원본 name 과 함께 import 에서 계산하며 별도 입력 원본이 아니다. locale 은 API 요청 locale 과의 동일성을 위해 기본 `en`을 기술 기준으로 고정하고 FE adapter 도 같은 locale 을 명시한다. 현재 ko/en 보관 자료에서 결과를 대조하며 터키어 등 특이 대소문자 golden vector 를 후속 검사한다. 인덱스 `(active,catalog_position,id)`; 부분문자열 검색은 작은 사전 순회, trigram/FTS 는 성능 근거 전 강제하지 않는다. inactive 는 기존 topic FK 를 삭제하지 않으며 새 저장/발행 시 현재 허용 여부를 확인한다. ACCOUNT 의 관심사 최소 3 은 이 테이블 CHECK 가 아니다.

<a id="db-cat-04"></a>

### DB-CAT-04 `app.related_topic`

방향 있는 관련 토픽 순서다. REQ-DISC-003; DIS-005.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| source_topic_id, target_topic_id | uuid | N | — | 출발·도착 토픽이며 각각 topic FK 다. |
| position | integer | N | — | 출발 토픽 안의 표시 순서이며 0 이상이다. |

PK(source_topic_id,target_topic_id), unique(source_topic_id,position), CHECK source<>target. 대칭/부모자식 관계를 강제하지 않는다. 역참조 인덱스(target_topic_id), 정렬은 position→target ID. 변경 시 source topic.version 을 같은 transaction 에서 증가시킨다. 목록에 없는 대상을 보충 생성하지 않는다.

현재 `TopicScreen`은 선택한 토픽 자신과 related 대상을 합쳐 전체 catalog_position 순으로 칩을 보여준다. seed의 self ID는 관계 행에서 제외하고 query에서 현재 토픽을 union한다. 현재 토픽을 무조건 첫 칩으로 옮기지 않는다. 따라서 CHECK source<>target은 현재 표시를 제거하는 정책이 아니다.

<a id="db-cat-05"></a>

### DB-CAT-05 `app.discovery_placement`

명시적으로 선정된 추천·고정·미리보기와 사전 순서를 보관한다. REQ-DISC-001~004·SOC-001/003·WRITE-003; DIS-001/002/005~010/013·CNT-010. 사용자 행동/클릭로그가 아니다.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 배치 식별자다. |
| context_kind | varchar(16) | N | — | global/topic/writer/publication/curation/story 중 하나다. |
| context_topic_id, context_user_id, context_publication_id, context_curation_id, context_story_id | uuid | Y | null | 문맥에 맞는 소유 대상 FK 하나이며 global 은 모두 null 이다. |
| slot | varchar(32) | N | — | 아래 허용 배치 종류다. |
| target_kind | varchar(16) | N | — | story/writer/publication/topic/list 중 하나다. |
| story_id, writer_id, publication_id, topic_id, list_id | uuid | Y | null | target_kind 와 일치하는 FK 정확히 하나다. |
| position | integer | N | — | 문맥/slot 안의 0 이상 순서다. |
| version | bigint | N | 1 | 배치 행의 변경 버전이다. |
| created_at, updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 배치 생성·수정 시각이다. |

PK(id), 각 typed FK→해당 원본. CHECK context/target XOR·position/enum. global catalog만 `(slot,target_kind,position)`으로 종류별 순서를 나누고, 그 외 context 별 partial unique 로 `(context owner,slot,position)`와 `(context owner,slot,target kind,target ID)` 중복을 금지하며 global 은 owner 없이 적용한다. NULL 포함 unique 하나로 중복을 막았다고 하지 않는다. 각 non-null target FK 역참조 인덱스는 사용처 조회/삭제 검사에 필요하다.

허용 matrix: global 의 `featured/staff_picks/trending`→story, `suggested_writers/mention_directory`→writer, `recommended_publications`→publication, `explore_topics`→topic; topic 의 `stories`→story; writer/publication 의 `pinned`→story; curation 의 `preview`→story. 영역3 추가 matrix는 global `for_you/following_seed/explore_recommended`→story, `catalog`→story/writer/publication/list, `onboarding/refine/explore_suggestions`→writer/publication/topic, story `more_from_author/related`→story다. 각 context_story_id→Story와 list_id→StoryList는 FK RESTRICT/NO ACTION, non-null 역참조 인덱스를 추가한다. 그 외 조합은 import에서 거절한다. topic-curation 은 CAT-07 이 단일 원본이므로 중복 배치하지 않는다. curation 은 미리보기 문맥으로만 사용하며 사용하지 않는 target FK 를 미리 만들지 않는다.

정렬은 position→id 다. profile 의 pinned 와 curation.previewStories 를 본문/목록 구성에 복제하지 않는다. 읽기 port 는 현재 글·목록의 공개/차단 조건을 검사한다. 배치 삭제는 글·사용자의 삭제가 아니다. 선정/정렬은 [영역3 조회 계약](../LIBRARY_COMMUNITY.md#queries)을 따른다. 사용자 발행만으로 홈/토픽에 자동 배치하지 않는다.

<a id="db-cat-06"></a>

### DB-CAT-06 `app.curation`

기존 공개 목록에 연결된 큐레이션 소개다. REQ-DISC-003·LIST-006; DIS-002/005/007.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 큐레이션 ID 다. |
| title | text | N | — | 제목이며 nonblank·4096 codepoint 이하이다. |
| story_list_id | uuid | N | — | 기존 story_list FK 다. 이 목록을 복제하지 않는다. |
| curator_user_id, curator_publication_id | uuid | Y | null | 큐레이터 신원이며 정확히 하나가 채워진다. |
| version | bigint | N | 1 | 소개/연결 변경 버전이다. |
| created_at, updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 생성·수정 시각이다. |

PK(id), FK story_list/앱사용자/Publication, curator XOR. 인덱스(story_list_id),각 curator FK partial. 미리보기 순서는 CAT-05 이고 실제 목록 순서는 LIB-02 다. private/삭제 목록을 가리키는 행을 자동 CASCADE 하지 않고 공개 query 에서 제외한다. 목록삭제 방식/참조 보존은 영역 3 에서 다시 대조한다. `partialImageWidths`는 FE 시각 보정이며 DB 업무 필드가 아니다.

<a id="db-cat-07"></a>

### DB-CAT-07 `app.topic_curation`

토픽에 큐레이션을 순서대로 연결한다. REQ-DISC-003; DIS-005/007.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| topic_id, curation_id | uuid | N | — | 각각 topic/curation FK 다. |
| position | integer | N | — | 토픽 내 0 이상 순서다. |

PK(topic_id,curation_id), unique(topic_id,position), 역참조(curation_id). 변경은 topic.version 증가와 원자적이다. 배열 누락과 관계 삭제를 혼동하지 않으며 import 의 완전 snapshot 만 대체한다.

<a id="content-tables"></a>

## 콘텐츠 저장

<a id="db-cnt-01"></a>

### DB-CNT-01 `app.draft`

작성자 최신 편집 snapshot 또는 발행 종결 경계다. REQ-WRITE-001~007; CNT-003~007.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 최초 save 에서 고정하는 초안 ID 다. |
| author_id | uuid | N | — | 소유 AppUser FK 다. 요청 userId 를 신뢰하지 않는다. |
| state | varchar(16) | N | 'editable' | editable/published 상태다. |
| document | jsonb | Y | null | editable 일 때 필수인 v3 문서이며 published 이면 null 이다. |
| document_version | bigint | N | — | 마지막 편집 version 이며 document.version 의 검증 투영이다. |
| stored_version | bigint | N | 1 | 서버 저장 CAS version 이다. |
| publication_id | uuid | Y | null | 선택 Publication FK 이며미지정 null 이다. |
| unlisted | boolean | N | false | 발행 옵션이다. |
| created_at, updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 최초 저장/마지막 확정 시각이다. |
| terminal_at | timestamptz(3) | Y | null | 발행 종결 시각이다. |

PK(id), unique(id,author_id)로 receipt의 소유 복합 FK를 지원한다. CHECK: editable이면 document 필수·terminal_at null, published이면 document null·terminal_at 필수, 문서 schemaVersion=3·document.version=document_version, 시각/version 범위다. 발행 종결은 stored_version+1이며 document_version은 발행 직전 값이다. publication/unlisted는 결과 연결용으로 남기고 draft 토픽/사진 참조는 해제한다. 인덱스는 `(author_id,updated_at DESC,id ASC) WHERE state='editable'`, non-null publication FK다. 본문 JSON GIN은 조회 근거가 없어 만들지 않는다. 직접 삭제·복구 API는 없다. terminal은 [보존 계약](../CONTENT_ASSETS.md#retention)에 따라 Story/소유 식별자 수명 동안 유지하여 늦은 생성/save를 차단한다.

<a id="db-cnt-02"></a>

### DB-CNT-02 `app.draft_topic`

초안의 선택 토픽과 표시 순서다. REQ-WRITE-005; CNT-004~006.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| draft_id, topic_id | uuid | N | — | 각각 draft/topic FK 다. |
| position | smallint | N | — | 선택 순서 0..4 다. |

PK(draft_id,topic_id), unique(draft_id,position), CHECK position BETWEEN 0 AND 4로 최대5개를 강제한다. 역참조 인덱스(topic_id). 저장 시 현재 토픽 유효성을 확인하고 원자적으로 교체한다. 발행 시 story_topic을 확정한 뒤 이 관계만 삭제하며 topic 원본은 유지한다. draft FK는 ON DELETE CASCADE를 허용하되 물리 draft purge는 T08 확정 이후 관리 작업만 가능하다.

<a id="db-cnt-03"></a>

### DB-CNT-03 `app.story`

공개 읽기 대상의 안정된 신원이다. REQ-READ-001/002·WRITE-006/007·MEM-012,관련 DISC/LIST/SOC/SHARE/MEDIA/STATS; CNT-001/002/006/007.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | canonical 글 ID 다. written: 등 FE 별 alias 를 PK 로 사용하지 않는다. |
| author_id | uuid | N | — | 실제 매핑된 AppUser FK 다. |
| publication_id | uuid | Y | null | 발행 시 선택한 Publication FK 다. |
| current_revision_id | uuid | N | — | 같은 story 의 불변 revision 이다. |
| kind | varchar(16) | N | — | written/reference/leveled 중 하나다. |
| visibility | varchar(16) | N | 'public' | public/unlisted 중 하나다. |
| member_only | boolean | N | false | 읽기 화면의 기존 표시값이며 새 paywall 권한이 아니다. |
| published_at | timestamptz(3) | Y | null | 확인된 발행 시각이다. written 은 필수이고 정확한 시각이 없는 보관 자료만 null 이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 업무 행 생성 시각이다. |

PK(id), unique(id,author_id), 복합 deferred FK(id,current_revision_id)→revision(story_id,id). kind/visibility CHECK, written 이면 published_at NOT NULL CHECK. written 의 member_only=false 는 현재 FE 매핑이며 클라이언트 tier 입력을 받지 않는다. 보관 날짜 label 에서 임의 timestamp 를 만들지 않는다. reference/leveled 의 미상 날짜는 null, publishedLabel 과 선정 순서로 기존 표시를 유지한다. 날짜 정렬이 필요한 query 는 DESC NULLS LAST→id ASC 를 사용한다. 인덱스 `(author_id,visibility,published_at DESC NULLS LAST,id ASC)`, `(published_at DESC NULLS LAST,id ASC) WHERE visibility='public'`, `(publication_id,published_at DESC NULLS LAST,id ASC) WHERE publication_id IS NOT NULL AND visibility='public'`. 관계·혜택·집계는 각 모듈 원본이다.

<a id="db-cnt-04"></a>

### DB-CNT-04 `app.published_revision`

발행 본문과 렌더/선택 표현의 불변 묶음이다. REQ-READ-001~004·WRITE-006/007·MEDIA-001/003; CNT-001/002/006/007,구절/미디어 port.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | revision ID 다. |
| story_id | uuid | N | — | story FK 다. |
| revision_number | integer | N | 1 | 글 안의 1 이상 발행 순서다. 현재 신규 발행은 1 이다. |
| kind | varchar(16) | N | — | 부모 story 와 같은 본문 유형이다. |
| title | text | N | — | 발행 제목 원문이며 10,000 UTF-16 이하·written 은 nonblank 다. |
| payload | jsonb | N | — | written v3 문서 또는 reference/leveled 의 검증된 본문 객체다. |
| presentation | jsonb | N | '{}' | subtitle/sourceName/publishedLabel/caption·hero·digestImageBundleKey·bodyCoverage·referenceDisplay·interactionLabels의 제한된 표시 자료다. |
| content_hash | bytea | N | — | kind/title/payload/presentation/선택 규칙·지원 여부의 canonical SHA-256 32byte다. |
| selection_schema_version | smallint | N | 1 | 선택 표현 알고리즘 버전이며 현재 1 만허용한다. |
| personal_passage_enabled | boolean | N | true | 개인 구절 기능 지원 여부다. 현재 정책 원칙 글은 false, written 은 true 다. |
| reading_minutes | integer | N | — | 1 이상 읽기 시간 표시다. written 은현재 FE 의 200 단어/min 계산 투영이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 불변 snapshot 확정 시각이다. |

PK(id), unique(story_id,id), unique(story_id,revision_number), story FK. 부모 kind 일치는 transaction 검증이며 CHECK 에서 다른 행을 조회하지 않는다. payload 는 API 의 StoryBody 에서 kind 를 제외한 객체이고 written 은 EditorDocument 자체다. presentation은 subtitle/sourceName/publishedLabel/caption(각4096 codepoint), hero, digestImageBundleKey, bodyCoverage, referenceDisplay, interactionLabels만 허용하고 전체64KiB 이하다. digestImageBundleKey는 기존 Digest의 별도 배포 이미지 키(선택,256 ASCII)이며 manifest로 검증한다. 실제 글 수정 입력이 아니고 NOT/DIS 읽기 port로만 제공한다. 저장 Hero는 API Hero에서 파생 caption을 제외한 타입이며 ReferenceDisplay는 API와 같은 타입·한도다. 나머지 규칙은 API와 같으며 생략한 hero/referenceDisplay는 응답에서 null, bodyCoverage 기본값은 written/leveled의 complete다. reference는 captured/summaryOnly를 명시한다. bundleKey는 허용 manifest를 검증하고 Storage asset hero는 document_reference와 함께 확정한다. 고정 강조는 reference text block 의 highlight 필드이며 개인 highlight 와 다르다. written은 title=payload.title, schemaVersion=3, personal_passage_enabled=true를 검사한다. written의 hero는 저장하지 않고 첫 이미지에서 파생한다. hash 는 kind/title/payload/presentation/selection_schema_version/personal_passage_enabled를 포함한 canonical JSON 의 SHA-256 이다. 사진/멘션과 CNT-08 은 같은 transaction 에서 대조한다. interactionLabels는 보관 claps/roots(선택·비음수 안전 정수)와 evidenceRef(필수1..512 ASCII)만 허용하고4KiB 이하, null 금지다. 글 박수/미수록 root의 표시 근거이며 실제 기여/댓글 행을 생성하지 않는다. 신규 written에는 넣지 않는다. 이 객체도 불변 hash 대상이고 기존 revision을 수정하지 않는다. 추가 인덱스는 위 unique 만이며 JSON 전역 GIN 은 만들지 않는다. 본문 UPDATE/DELETE 업무 권한은 없고 표현 변경에는 새 revision 계약 검토가 필요하다.

<a id="db-cnt-05"></a>

### DB-CNT-05 `app.level_content`

선택한 설명 수준의 불변 문단/예시다. REQ-READ-002·MEDIA-001/003; CNT-002 및구절/음원 port.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| revision_id | uuid | N | — | published_revision FK 다. |
| level | varchar(16) | N | — | elementary/middle/high/adult 중 하나다. |
| paragraphs | text[] | N | — | 순서 있는 설명 문단이며 null 원소없음·각 50,000 UTF-16·최대 100 개다. |
| example | text | N | — | 예시본문이며최대 100,000 UTF-16,없는 예시는 빈 문자열이다. |
| content_hash | bytea | N | — | 문단/예시/선택규칙의 SHA-25632byte 다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 표현확정시각이다. |

PK(revision_id,level), level enum CHECK. 총 직렬화2MiB, 배열 개수·원소 null·문자열 한도를 검사한다. import는 자료가 있는 수준만 생성한다. 현재4개를 제공하는 leveled 자료는 전부 보존하고 일반 written은0행이다. GET에서 생성하거나 동일 contentVersion의 문단/예시를 교체하지 않는다. 추가 인덱스는 필요 없다.

<a id="db-cnt-06"></a>

### DB-CNT-06 `app.story_topic`

발행 당시 토픽 순서다. REQ-WRITE-005~007·DISC-001~003; CNT-001/006·DIS.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| story_id, topic_id | uuid | N | — | story/topic FK 다. |
| position | integer | N | — | 발행 토픽의 0 이상 순서다. written 의 최대 5 개는 부모 잠금 아래 application 에서 검사한다. |

PK(story_id,topic_id), unique(story_id,position), CHECK position>=0, 조회 인덱스(topic_id,story_id). written 발행은 draft 의 최대 5 개 선택과 순서를 보존한다. 보관 reference 에도 사용자 편집 제한을 강제로 적용하지 않고 원본 순서를 유지한다. 토픽 관계가 있다는 이유로 Unlisted 를 공개 탐색에 노출하지 않는다.

<a id="db-cnt-07"></a>

### DB-CNT-07 `app.publish_receipt`

초안 발행의 단일 성공 증거다. REQ-WRITE-006/007·NFR-003/007; CNT-003~007.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | receipt 와후속사건의 stableID 다. |
| draft_id, actor_id | uuid | N | — | 초안/작성자이며 복합 소유 FK 다. |
| operation_id | uuid | N | — | 최초 발행 명령 ID 다. |
| request_fingerprint | bytea | N | — | 고정명령 SHA-25632byte 다. |
| expected_stored_version | bigint | N | — | 발행한 편집 가능 저장 version 이다. |
| terminal_stored_version | bigint | N | — | 발행 종결 후 version 이며 expected+1 이다. |
| document_version | bigint | N | — | 확정한 편집 version 이다. |
| story_id, revision_id | uuid | N | — | 확정 발행 결과다. |
| published_at | timestamptz(3) | N | — | story 와 같은 발행 처리 시각이다. |

PK(id), unique(draft_id), unique(actor_id,operation_id), unique(story_id). FK(draft_id,actor_id)→draft(id,author_id), FK(story_id,actor_id)→story(id,author_id), FK(story_id,revision_id)→revision(story_id,id). CHECK: hash32byte·version 범위·terminal=expected+1. 불변 본문 비교 근거는 revision에서 복원하며 응답 JSON을 중복 저장하지 않는다. 실패/processing 행은 없고 commit 전 GET의 미관찰은 unresolved다. [보존 계약](../CONTENT_ASSETS.md#retention)에 따라 Story/revision 수명에 맞춰 최소 결과 연결을 유지하며 시간 기준 purge를 도입하지 않는다.

<a id="db-cnt-08"></a>

### DB-CNT-08 `app.document_reference`

문서 안 사진/멘션의 검증된 occurrence 와 FK 를 보관한다. REQ-WRITE-001~004/006·READ-001/003·NFR-005; CNT-001/004~006·AST-004~006.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 관계행 ID 다. |
| draft_id, revision_id | uuid | Y | null | 정확히 한 문서 소유 FK 다. |
| occurrence_key | text | N | — | 문서 내 고유 위치 키이며 128ASCII 이하다. |
| kind | varchar(16) | N | — | image/mention 중 하나다. |
| asset_id, mentioned_user_id | uuid | Y | null | kind 와 일치하는 FK 정확히 하나다. |
| start_offset | integer | N | — | written은 UTF-16 위치, reference 이미지는 block index다. 별도 hero 참조는 occurrence_key=hero와 start_offset=0을 사용한다. |
| end_offset | integer | Y | null | 멘션의 exclusive 끝이며 image 는 null 이다. |

PK(id), 문서 소유 XOR·대상 XOR·offset>=0·mention end IS NOT NULL AND end>start CHECK. SQL NULL이 CHECK를 우회하지 않도록 mention의 끝 위치를 명시적으로 검사한다. partial unique(draft_id,occurrence_key)/(revision_id,occurrence_key). image key는 `image:<v3 occurrence id>` 또는 `block:<index>`, mention은 `mention:<array index>`다. 문서 JSON과 순서·위치·ID·metadata를 같은 transaction에서 대조하고 독립 원본처럼 수정하지 않는다. 사진 metadata 원본은 asset이고 본문은 당시 snapshot을 유지한다. draft FK는 관리 purge용 CASCADE, revision/asset/user FK는 RESTRICT다. asset_id/mentioned_user_id의 non-null partial index로 사용처·이웃 조회를 지원한다. 같은 asset의 여러 occurrence를 허용한다.

<a id="asset-tables"></a>

## 사진·파일 저장

asset/preparation/hold 의 변경은 모두 [파일프로토콜](../CONTENT_ASSETS.md#assets)을 따른다. 바이트·URLcapability·기기 URI 는 DB 원본과분리한다. 일반첨부파일/음원 구조를 이번 사진 테이블에 임의 추가하지 않는다.

<a id="db-ast-01"></a>

### DB-AST-01 `app.asset`

사진의 소유자·불변 파일 신원·검증 상태·정리 진행이다. REQ-WRITE-002~004/006·READ-001·SOC-001·MEDIA-003·NFR-005; AST-002~007·ACC-004·CNT-005/006.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id, uploader_id | uuid | N | — | 파일과 업로드/선택한 AppUser 의 ID 다. |
| purpose | varchar(16) | N | — | editor/profile 이다. |
| origin | varchar(16) | N | — | camera/library/unsplash 이다. |
| state | varchar(16) | N | 'preparing' | preparing/ready/failed/deleting/deleted 다. |
| version | bigint | N | 1 | 상태/metadata 확정버전이다. ready 본문은 불변이다. |
| storage_bucket, storage_key | text | Y | null | 검증 완료 final 객체 위치이며 각 128/1024ASCII 이하다. |
| provider_asset_id | text | Y | null | Unsplash 원본 ID 이며 128ASCII 이하다. |
| provider_metadata | jsonb | Y | null | imageURL/사진가명/프로필 URL/UnsplashURL/출처 설명 검증값이다. |
| mime_type | varchar(64) | Y | null | localready 이면검증된 image/jpeg/png/webp 다. 외부 표현 포맷이 미정이면 null 이다. |
| byte_size | bigint | Y | null | finalbytes 크기이며 localready 에서 1..6291456 이다. 외부 미측정은 null 이다. |
| width, height | integer | Y | null | 검증 치수이며 ready 에서 양수다. local 은 8192/16MP 한도다. |
| sha256 | bytea | Y | null | localfinalbytes 의 32bytehash 다. 외부 미측정은 null 이다. |
| description | text | N | '' | 대체 설명이며 4096codepoint 이하다. |
| credit | text | N | '' | 표시 출처이며 512codepoint 이하다. 외부링크는 provider_metadata 다. |
| created_at, updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 생성·상태 변경 시각이다. |
| ready_at | timestamptz(3) | Y | null | 검증 완료 시각이며 ready/deleting/deleted 에서 기존 값을 보존한다. |
| delete_token | uuid | Y | null | 현재 정리 실행자의 결과 반영 토큰이다. |
| delete_lease_until, delete_next_attempt_at | timestamptz(3) | Y | null | 삭제 확보 만료·재시도 시각이다. |
| delete_attempts | integer | N | 0 | 외부 삭제 시도 수이며 0 이상이다. |
| delete_error_code | varchar(64) | Y | null | 민감 원문 없는 마지막 정리 오류다. |
| deleted_at | timestamptz(3) | Y | null | 외부 삭제 확인 시각이다. |

PK(id), uploader FK, unique(id,uploader_id,purpose)로 준비/hold의 소유 일치를 강제한다. non-null storage 위치는 unique다. Unsplash는 purpose=editor, provider_asset_id 필수, Storage 위치 null이며 local은 provider 필드가 null이다. ready와 그 이후 deleting/deleted의 local은 검증한 MIME/size/치수/hash/Storage 위치를 유지하고 external은 provider metadata/치수를 유지한다. ready/deleting/deleted의 Unsplash 치수는 width/height IS NOT NULL AND 각각 >0 CHECK로 강제하며 SQL NULL 통과를 허용하지 않는다. provider_metadata는 imageUrl/photographerName/photographerUrl/providerName/providerUrl만 허용하는16KiB 객체다. 문자열 한도는 API와 같고 HTTPS 허용 host만 사용한다. CHECK: state enum, size/hash 범위, ready_at은 ready/deleting/deleted에서 필수, deleted_at은 deleted에서만 필수, deleting이면 delete_token/delete_lease_until 필수다. failed 파일의 부분 객체 정리는 preparation의 예약 위치로 수행한다.

인덱스는 `(uploader_id,created_at,id)`, `(delete_next_attempt_at,id) WHERE state='deleting'`, `id WHERE state='ready'`와 사용처 anti-join이다. reference_count 원본 컬럼은 없다. title/문서 원문도 저장하지 않는다. 바이트 삭제 이후 ID/상태/owner/hash/예약 위치의 최소 증거는 [보존 계약](../CONTENT_ASSETS.md#retention)을 따른다. Unsplash ready metadata는 hold 만료로 삭제하지 않으며 실제 외부 bytes 삭제 API를 호출하지 않는다. 재사용 가능 metadata와 삭제된 local 파일의 표식을 구분한다.

<a id="db-ast-02"></a>

### DB-AST-02 `app.asset_preparation`

선택·업로드·확인의 명령, 외부 준비·부분 실패 복구 근거다. REQ-WRITE-003·SOC-001·NFR-003/005; AST-002/003/007.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id, actor_id, asset_id | uuid | N | — | 준비/소유자/미리 예약한 asset 이다. |
| operation_id | uuid | N | — | 준비 시작 명령 ID 다. |
| recovery_asset_id | uuid | Y | null | 동일 bytes 복구의 이전 local asset. 같은 actor/purpose/origin의 검증 이력이 있는 자산만 허용한다. |
| request_fingerprint | bytea | N | — | 준비 시작 고정 입력 32bytehash 다. |
| purpose | varchar(16) | N | — | asset 과 같은 editor/profile 이다. |
| state | varchar(24) | N | — | awaiting_upload/verifying/ready/failed 다. |
| version | bigint | N | 1 | 준비 상태 관찰 버전이다. |
| staging_bucket, staging_key | text | Y | null | local 전송 전용 위치이며 128/1024ASCII 이하다. |
| upload_not_after | timestamptz(3) | Y | null | 발급된 업로드 권한이 유효할 수 있는 최종 보호 시각이다. |
| declared_mime | varchar(64) | Y | null | local 입력 MIME 이며 ready 의 신뢰 근거가 아니다. |
| declared_size | bigint | Y | null | local 입력 bytes 상한 검사용 크기다. |
| declared_width, declared_height | integer | Y | null | local 입력 치수이며 서버 decode 로 재검증한다. |
| declared_sha256 | bytea | Y | null | confirmation 에서 고정한 업로드 bytes hash 다. |
| transform_version | smallint | Y | null | local 검증/변환 규칙 버전이며 현재1이다. recovery_asset_id가 있으면 검증된 최종 bytes 보존 분기이며 재압축하지 않는다. 외부 사진은 null이다. |
| reserved_final_bucket, reserved_final_key | text | Y | null | 외부 final 쓰기 전에 예약하는 위치이며 128/1024 ASCII 이하다. |
| reserved_final_sha256 | bytea | Y | null | 예약된 최종 바이트의 32byte hash 다. 세 예약 필드는 함께 null/nonnull 이다. |
| confirmation_operation_id | uuid | Y | null | 최초 완료 확인 명령 ID 다. |
| confirmation_fingerprint | bytea | Y | null | 확인 입력/대상 결속 32bytehash 다. |
| provider_selection | jsonb | Y | null | 검증한 UnsplashID/download_location/attribution 의 16KiB 이하 준비 자료다. |
| provider_event_state | varchar(16) | N | 'not_required' | not_required/pending/sending/sent/unknown/blocked 이다. |
| provider_event_token | uuid | Y | null | 사용 기록 호출의 claim 식별자다. |
| provider_event_started_at, provider_event_completed_at | timestamptz(3) | Y | null | event 시작·HTTP200 확인 시각이다. unknown 운영 종결은 completed_at을 채우지 않는다. |
| provider_event_attempts | integer | N | 0 | event worker의 총 호출 시도 횟수이며 0..5다. 수동 재큐잉도 초기화하지 않는다. 준비 attempts와 별개다. |
| provider_event_first_failed_at | timestamptz(3) | Y | null | 최초 미전송 실패/unknown/blocked 시각. 재시도에도 바뀌지 않는 운영 종결 기준이다. |
| provider_event_next_attempt_at | timestamptz(3) | Y | null | 미전송 재시도 또는429 후 허용 최초 시각이다. |
| provider_event_error_code | varchar(64) | Y | null | 전송 오류의 안전한 분류다. URL/응답 원문을 저장하지 않는다. |
| provider_event_closed_at | timestamptz(3) | Y | null | unknown/blocked를 확인 불가로 운영 종결한 시각이다. 성공 시각이 아니다. |
| provider_selection_purged_at | timestamptz(3) | Y | null | event 자료를 정리한 시각이며 상태/명령 표식은 보존한다. |
| protection_state | varchar(16) | N | 'active' | active/transferred/released/expired 다. |
| deadline_at | timestamptz(3) | N | — | 생성+24시간의 준비 마감이며 처음 확정한 값을 유지한다. |
| protection_expires_at | timestamptz(3) | N | — | 진행 중 deadline_at, ready 전이 시 ready 시각+7일이다. 보호 이전/종결 후에도 마지막 기한을 보존한다. |
| lease_token | uuid | Y | null | 현재준비 worker 의 결과 반영 권한이다. |
| lease_until, next_attempt_at | timestamptz(3) | Y | null | worker 확보 만료와 재시도 시각이다. |
| attempts | integer | N | 0 | 준비 외부 단계 시도 수다. |
| error_code | varchar(64) | Y | null | 검증실패/일시장애/stalled 의 안전한 코드다. |
| created_at, updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 시작·마지막 상태 변경 시각이다. |
| completed_at | timestamptz(3) | Y | null | ready/failed 종결 시각이다. |

PK(id), unique(actor_id,operation_id), unique(asset_id), actor FK, 복합 FK(asset_id,actor_id,purpose)→asset(id,uploader_id,purpose). recovery_asset_id는 nullable 복합 FK(recovery_asset_id,actor_id,purpose)→asset(id,uploader_id,purpose) RESTRICT이며 역참조 인덱스를 둔다. CHECK(recovery_asset_id IS NULL OR recovery_asset_id<>asset_id). 같은 local origin·검증 이력/최종 hash 일치·immutable bytes 보존은 application에서 재검증한다. 새 asset의 description/credit은 기존 검증 metadata에서 복사하며 recovery_asset_id는 API recoveryOfAssetId를 저장한다. Unsplash는 recovery_asset_id=null이다. confirmation 은(actor_id,confirmation_operation_id) non-null unique, staging 과 예약 final 위치도 non-null unique 다. CHECK: enum/version/hash32, 선언 size1..6291456·각 변 1..8192·width*height<=16000000, confirmation ID/fingerprint/declared_sha256 셋은 함께 null 또는 nonnull, 예약 위치/hash 셋도 함께 존재, lease token/until 은 쌍이며 terminal⇔completed_at 이다. local 은 선언값·staging·transform_version=1 필수이고 provider_selection=null 이다. Unsplash는 초기 verifying이며 선언/확인/예약 final/transform 필드는 null이다. provider_selection은 Unsplash에서 필요하되 provider_selection_purged_at이 nonnull이면 null이다. local은 둘 다 null이다. deadline_at=created_at+24시간, protection_expires_at>=created_at CHECK. 만료는 awaiting_upload/verifying→failed/PREPARATION_EXPIRED, 보호 expired 및 asset.failed를 같은 잠금 transaction으로 확정한다. 일반 검증 실패는 failed+protection.released+asset.failed이며 만료 실패의 expired와 구분한다. ready 이력은 보호 만료만으로 failed로 바꾸지 않는다. not_required event 는 local 만, 나머지 event 상태는 Unsplash 만 가능하다. sending은 token/started_at 필수, sent만 completed_at 필수, unknown/blocked는 completed_at null이다. pending은 next_attempt_at nonnull·attempts<5이고 closed_at/purged_at은 null이다. sending의 attempts는1..5이고 next_attempt_at=null이다. unknown/blocked는 first_failed_at nonnull이며 최초 실패 이후 상태 변경에도 이를 보존한다. closed_at은 unknown/blocked에서만 허용하며 closed_at>=first_failed_at+30일이다. 미전송 상태에서 장기 지연 종결한 blocked는 started_at이 null일 수 있다. 모든 event 시각은 created_at 이상, first_failed_at은 최초 실패 이후 불변이며 완료/종결 시각은 그보다 작을 수 없다. event 자료 purge 후 token/nextAttemptAt/provider_selection은 null이며 과거 started/completed/closed 시각·상태·횟수·오류 분류는 남긴다. purge 이전 sent/unknown은 원래 token을 유지한다. unknown의 동일 token 늦은200은 closed_at/purged_at 모두 null일 때만 sent로 확정한다. sent는 completed_at+30일, unknown/blocked는 first_failed_at+30일 운영 종결과 함께 자료를 purge하며 preparation은 이미 terminal이어야 한다. local not_required는 event token/시각/selection이 전부 null·attempts=0이다. 준비 state/version과 event 상태를 별도로 취급한다. event/state/version 및 횟수는 [전송 계약](../CONTENT_ASSETS.md#provider-event)과 함께 검증한다. 준비 worker 인덱스 `(next_attempt_at,id) WHERE state='verifying'`, event worker 인덱스 `(provider_event_next_attempt_at,id) WHERE provider_event_state='pending'`, 회수 인덱스 `(provider_event_started_at,id) WHERE provider_event_state='sending'`, 운영 점검용 `(provider_event_first_failed_at,id) WHERE provider_event_state IN ('unknown','blocked') AND provider_event_closed_at IS NULL`이다. 만료 인덱스 `(deadline_at,id) WHERE state IN ('awaiting_upload','verifying')`, `(protection_expires_at,id) WHERE protection_state='active' AND state='ready'`를 두며 staging 정리는 `(upload_not_after,id) WHERE staging_key IS NOT NULL`. sent purge용 `(provider_event_completed_at,id) WHERE provider_event_state='sent' AND provider_selection_purged_at IS NULL`도 둔다. ready 이후에도 pending event 를 처리할 수 있다. 보호 변경은 preparation.version 을 증가시키며 명령 증거 삭제와 분리한다.

<a id="db-ast-03"></a>

### DB-AST-03 `app.asset_hold`

편집·Undo·제출 중 사진을 임시 보호하는 소유 세션이다. REQ-WRITE-002~004·SOC-001·NFR-005; AST-005/006.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| id, actor_id, editing_session_id | uuid | N | — | hold/소유자/화면 또는 제출 세션 ID 다. |
| purpose | varchar(16) | N | — | editor/profile 이다. |
| state | varchar(16) | N | 'active' | active/released/expired 다. |
| version | bigint | N | 1 | CAS 세대이며 해제도 증가한다. |
| created_at, updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 시작·마지막 명령 시각이다. |
| released_at | timestamptz(3) | Y | null | 명시 종료 시각이다. |
| expires_at | timestamptz(3) | N | — | 마지막 승인 PUT+30일의 서버 보유 기한이며 terminal에서도 마지막 값을 유지한다. |
| expired_at | timestamptz(3) | Y | null | 서버가 만료 종결을 확정한 시각이며 expires_at 이상이다. |

PK(id), actor FK, unique(id,actor_id,purpose). CHECK: state/version, expires_at>created_at, released⇔released_at nonnull, expired⇔expired_at nonnull, expired_at>=expires_at. active는 두 종료 시각 모두 null이다. 인덱스 `(actor_id,editing_session_id,id) WHERE state='active'`, `(expires_at,id) WHERE state='active'`. 새 승인 PUT만 기한/version을 갱신한다. 만료는 version+1·item 제거·state=expired를 원자 확정하며 released/expired는 재활성화하지 않는다. version 상한은 상태 전이 실패로 경보하고 GC를 막아 안전하게 보존한다. 수명과 기기 복구는 [보존 계약](../CONTENT_ASSETS.md#retention)을 따른다.

<a id="db-ast-04"></a>

### DB-AST-04 `app.asset_hold_item`

hold 가 보호하는 중복 없는 사진 집합이다. REQ-WRITE-002~004·SOC-001·NFR-005; AST-005/006.

| 컬럼 | 타입 | NULL | 기본 | 의미·검증 |
| --- | --- | --- | --- | --- |
| hold_id, asset_id | uuid | N | — | hold/asset FK 다. |
| actor_id | uuid | N | — | 양쪽 소유자 일치를 제약하기 위한 검증 투영이다. |
| purpose | varchar(16) | N | — | 양쪽 용도 일치를 제약하기 위한 검증 투영이다. |

PK(hold_id,asset_id), 복합 FK(hold_id,actor_id,purpose)→hold(id,actor_id,purpose) ON DELETE CASCADE, 복합 FK(asset_id,actor_id,purpose)→asset의 같은 unique RESTRICT. 역조회 인덱스(asset_id,hold_id). 집합1000개는 hold lock 아래 application에서 검사한다. 문서200개와 Undo 합집합의 크기를 구분한다. active hold·ready asset도 같은 잠금 규약으로 검사한다. 명시 해제/만료는 item 삭제+hold terminal이며 파일 삭제가 아니다. GC는 active 상태를 보호로 간주하고 만료 worker의 원자 전이 후에만 보호가 없다고 판단한다. 시각 비교만으로 item 관계를 무시하지 않는다.

## 저장·삭제·원본 요약

profile/DocumentReference가 확정 사용 원본이고 QRY-01은 이들과 active hold·준비 보호를 합친 조회다. asset에 사용처 JSON을 별도 원본으로 저장하지 않는다. 발행은 revision/사진 참조를 먼저 확정하고 draft payload/관계만 해제한다. 프로필 사진 교체는 이전 파일이 마지막 사용처를 잃을 때만 정리 후보를 만든다. 정적 bundle과 사용자 사진은 GC 대상이 다르다. 실제 DDL 단계에서 이19개 후보의 FK·CHECK·partial unique·인덱스·한국어 COMMENT를 작성하고 PostgreSQL로 실행 검증해야 한다.
