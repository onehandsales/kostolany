# 탐색·카탈로그·공개 신원 API 윤곽

기준일: 2026-12-03 · 기준 HEAD: `49751cb` · 상태: API 윤곽 작성 / 문서 대조 검토 완료

[전체 윤곽·공통 규칙](../API_OUTLINE.md#rules) · [품질 요구](../API_OUTLINE.md#quality) · [진행·검토](../../../TODO/API_OUTLINE_CHECKLIST.md) · [역대조](TRACEABILITY.md)

아래 경로는 설계 후보이며 실행 API/최종 DTO가 아니다. iOS·Android가 동일 계약을 소비하고 플랫폼별 외부 adapter는 별도다. 공통 G-R/G-C/G-V/G-X/G-L와 NFR-001~009를 함께 적용한다. 정확한 숫자 제한·상태 코드·JSON 예제는 연결된 T항목의 상세 설계에서 확정한다.

<a id="api-dis-001"></a>

## API-DIS-001 — 홈 탭 피드

`GET /v1/feed`

요구·기능: [REQ-DISC-001](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) · [REQ-DISC-005](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005)

FE 사용 지점: [feed/types.ts](../../../FE/src/features/feed/types.ts) · [feed/HomeFeedScreen.tsx](../../../FE/src/features/feed/HomeFeedScreen.tsx) · [feed/useFeed.ts](../../../FE/src/features/feed/useFeed.ts)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 읽기 + 로그인 시 개인 관계/제외 적용. |
| 주요 입력·검증 | view=forYou/following/featured·cursor·limit. FE latest/popular/recommended는 탭 별칭이며 실제 정렬 알고리즘 이름으로 확정하지 않음. |
| 성공 결과 | 글 카드·nextCursor·정렬/필터 문맥. 개인 저장/박수/Viewed는 같은 원본의 투영 또는 공통 일괄 조회. |
| 논리 데이터·상태·함께 확정할 효과 | catalog/discovery 소유 조회가 content/community/library 공개 query를 조합. Public만, 초안/Unlisted 제외. Following은 세 종류 Follow. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 개인 차단/음소거 상태 검증 실패면 필터 없는 목록으로 fallback하지 않음. 탭 전환 후 늦은 응답 버림. |
| 검색·정렬·페이지 | 페이지 필요. 현재 탭 의미 보존, 실서비스 추천 순위/동률/변동 snapshot·크기 T05/T08. FE의 중복 제거 유지. |
| 외부 의존·관련 영향·상세 설계 | 외부 추천 모델·RSS/AI 호출 없음; 권한 필터는 색인보다 최신 원본으로 재검사. |

<a id="api-dis-002"></a>

## API-DIS-002 — Explore 섹션 조회

`GET /v1/explore`

요구·기능: [REQ-DISC-002](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002) · [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003)

FE 사용 지점: [search/SearchScreen.tsx](../../../FE/src/features/search/SearchScreen.tsx) · [topics/types.ts](../../../FE/src/features/topics/types.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 탐색, 로그인 개인 제외 반영. |
| 주요 입력·검증 | 선택 계정 문맥; 검색 화면 열림 상태는 보내지 않음. |
| 성공 결과 | 토픽 칩·인기 글·Staff picks·추천 작가/Publication 요약·더 보기 대상. |
| 논리 데이터·상태·함께 확정할 효과 | DiscoveryPlacement 읽기. 표시용 숫자/미수록 카드를 실제 상세 데이터로 생성하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 섹션 실패와 빈 섹션 구분. 없는 토픽 칩은 같은 이름 검색으로 이동. |
| 검색·정렬·페이지 | 섹션 요약은 제한 개수, 더 보기는 DIS-008/카탈로그 조회. 개수·정렬 상세 T05. |
| 외부 의존·관련 영향·상세 설계 | 편성/추천 공급은 내부 책임, 운영 관리자 API 추가 없음. |

<a id="api-dis-003"></a>

## API-DIS-003 — 종류별 검색

`GET /v1/search`

요구·기능: [REQ-DISC-002](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002)

FE 사용 지점: [search/catalogSearch.ts](../../../FE/src/features/search/catalogSearch.ts) · [search/SearchScreen.tsx](../../../FE/src/features/search/SearchScreen.tsx) · [search/useSearch.ts](../../../FE/src/features/search/useSearch.ts) · [search/CatalogSearchResults.tsx](../../../FE/src/features/search/CatalogSearchResults.tsx)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개, 개인 차단 검증 및 현재 대상 접근 적용. |
| 주요 입력·검증 | q 입력≤100 UTF-16, kind=stories/people/publications/topics/lists, cursor·limit. NFC/trim/공백 통합/소문자 후 모든 단어 포함. 검색 필드는 현재 보관 글의 title/summary/sourceName, 사용자가 발행한 글의 title/body/현재 작가 이름, People·Publications의 name/bio, Topics의 name, Lists의 title/description이다. 표시되지 않는 핸들·토픽 설명 등으로 검색 범위를 임의 확대하지 않음. |
| 성공 결과 | 종류에 맞는 결과·query 조건·nextCursor·전체 일치 수와 수치 표시 가능 여부. 전체 수는 같은 query/kind/공개·개인 차단 조건의 페이지 분할 전 결과이며 현재 페이지 개수가 아님. 현재 Stories는 보관 reference 카드가 섞이면 수치 표시를 생략하고, 조회 미완료/실패를 0으로 확정하지 않음. 빈 검색은 Explore topics 경로. |
| 논리 데이터·상태·함께 확정할 효과 | SearchView 읽기. private/Unlisted/초안 제외. 검색 자체로 Follow/History 쓰기 없음. 직접 Stories 검색/people/list 검색의 Block 경계는 유지하되 추천 전용 Mute/HiddenStory를 모든 검색 결과에 적용하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 조건 바뀐 응답 폐기. 개인 필터 실패 시 무필터 결과 노출 금지. |
| 검색·정렬·페이지 | 각 카탈로그 순서·동일 ID 첫 항목 유지라는 현 계약 보존. 현재 Stories는 직접 발행 글 결과 다음 보관 카탈로그 결과를 표시한다. 서버 통합 색인/순위·전체 수 산출·페이지 snapshot 상세는 T05에서 이 표시 의미와 맞춤. FE 8개 표시는 서버 page size가 아님. |
| 외부 의존·관련 영향·상세 설계 | 색인 최신성/공개 철회 재검증 T05. 새 검색 학습 수집 API 없음. |

<a id="api-dis-004"></a>

## API-DIS-004 — 탐색·관심사 토픽 사전

`GET /v1/topics`

요구·기능: [REQ-AUTH-005](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) · [REQ-DISC-002](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002) · [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004)

FE 사용 지점: [topics/types.ts](../../../FE/src/features/topics/types.ts) · [onboarding/OnboardingScreen.tsx](../../../FE/src/features/onboarding/OnboardingScreen.tsx) · [recommendations/RefineRecommendationsScreen.tsx](../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 토픽 사전. 개인 Following은 COM-001/002. |
| 주요 입력·검증 | cursor·limit; 유효 ID 선택, 동명이인/동일 이름 토픽을 ID로 구분. |
| 성공 결과 | topicId·name·관련 표시 정보·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | Topic 읽기. 관심사 임시 배열이나 검색어를 저장하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 미조회 선택값을 유효 ID로 확정하지 않음. |
| 검색·정렬·페이지 | 사전 크기 제한/페이지 상세 필요. 발행 토픽의 별도 검색/순서는 CNT-008. |
| 외부 의존·관련 영향·상세 설계 | 외부 호출 없음; 관련 토픽은 계층 아님. |

<a id="api-dis-005"></a>

## API-DIS-005 — 토픽 상세

`GET /v1/topics/{topicId}`

요구·기능: [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003)

FE 사용 지점: [topics/TopicScreen.tsx](../../../FE/src/features/topics/TopicScreen.tsx) · [topics/types.ts](../../../FE/src/features/topics/types.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 토픽 존재 검사. |
| 주요 입력·검증 | topicId. |
| 성공 결과 | 토픽 이름·집계·related topic IDs·curation IDs·글 조회 경로. |
| 논리 데이터·상태·함께 확정할 효과 | Topic/RelatedTopic/Curation 읽기. 표시 수를 가짜 관계로 채우지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 없는 토픽과 조회 실패 구분; 복귀는 FE 문맥. |
| 검색·정렬·페이지 | 상세 단건; 관련 배열의 제한과 더 보기 필요 여부 상세에서 확정. |
| 외부 의존·관련 영향·상세 설계 | 외부 호출 없음. |

<a id="api-dis-006"></a>

## API-DIS-006 — 토픽의 글 목록

`GET /v1/topics/{topicId}/stories`

요구·기능: [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001)

FE 사용 지점: [topics/TopicScreen.tsx](../../../FE/src/features/topics/TopicScreen.tsx)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 토픽 + 읽을 수 있는 Public 글, 개인 제외 적용. |
| 주요 입력·검증 | topicId·cursor·limit. |
| 성공 결과 | 카드·nextCursor·조회 조건. |
| 논리 데이터·상태·함께 확정할 효과 | StoryTopic/Story 및 개인 필터의 읽기 투영. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 토픽 변경·차단 변경에 이전 결과를 합치지 않음. |
| 검색·정렬·페이지 | 페이지 필요, 현재 토픽 카탈로그 순서 의미 보존; 실제 순위/동률 T05. |
| 외부 의존·관련 영향·상세 설계 | 외부 호출 없음. |

<a id="api-dis-007"></a>

## API-DIS-007 — 큐레이션 미리보기

`GET /v1/curations/{curationId}`

요구·기능: [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003)

FE 사용 지점: [topics/types.ts](../../../FE/src/features/topics/types.ts) · [topics/TopicScreen.tsx](../../../FE/src/features/topics/TopicScreen.tsx)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 큐레이션과 대상 목록 현재 접근. |
| 주요 입력·검증 | curationId. |
| 성공 결과 | curator의 종류/ID·제목·listId·previewStories 순서. |
| 논리 데이터·상태·함께 확정할 효과 | Curation/DiscoveryPlacement 읽기. 미리보기 순서와 실제 목록 순서를 각각 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 비공개/삭제 대상 내용을 과거 preview로 노출하지 않음. |
| 검색·정렬·페이지 | 단건, 미리보기 제한 있음; 전체 목록은 LIB-002/003. |
| 외부 의존·관련 영향·상세 설계 | 별도 큐레이션 생성/관리 API 없음. |

<a id="api-dis-008"></a>

## API-DIS-008 — 추천 대상과 더 보기

`GET /v1/recommendations`

요구·기능: [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) · [REQ-AUTH-005](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005)

FE 사용 지점: [recommendations/RefineRecommendationsScreen.tsx](../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx) · [topics/DiscoveryScreen.tsx](../../../FE/src/features/topics/DiscoveryScreen.tsx) · [onboarding/OnboardingScreen.tsx](../../../FE/src/features/onboarding/OnboardingScreen.tsx) · [community/types.ts](../../../FE/src/features/community/types.ts)

논리 관계: [DATA_MODEL / analytics](../DATA_MODEL.md#analytics) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 추천 또는 로그인 개인 추천. Following/Muted/History는 각각 원본 API 재사용. |
| 주요 입력·검증 | context=explore/onboarding/refine·kind=all/writers/publications/topics·cursor·limit. |
| 성공 결과 | 종류별 추천 대상·관계 상태 연결·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | DiscoveryPlacement+Follow/Mute/Block 투영. 세 문맥 모두 Mute·차단 작가를 제외하며 onboarding/refine Suggestions는 본인 writer도 제외한다. Explore 더 보기에는 현재 FE에 없는 본인 제외를 추가하지 않음. 이미 Follow한 대상을 추천에서 일괄 제거하지 않음. Following/Muted는 COM-001/004의 본인 관계·설정 관리 목록이며 추천용 제외 필터를 재적용하여 해제할 대상을 숨기지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 필터 변경은 새 조회, 이미 확정 Follow를 닫기로 취소하지 않음. |
| 검색·정렬·페이지 | 페이지/더 보기 필요. 현재 explore는 suggestedTargets 우선·나머지 카탈로그 순서, onboarding/refine Suggestions는 각각의 추천 편성 순서를 따른다. Following은 표시명→typed target key 순, Muted는 카탈로그 순서다. 위 문맥별 필터 의미를 유지하고 운영 편성·서버 문자열 비교/동률·cursor 상세는 T05에서 확정. fixture를 학습 모델로 확정하지 않음. |
| 외부 의존·관련 영향·상세 설계 | 외부 추천 공급자 선정 없음. |

<a id="api-dis-009"></a>

## API-DIS-009 — 작가·Publication 공개 프로필

`GET /v1/identities/{kind}/{identityId}`

요구·기능: [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) · [REQ-SHARE-001](../FUNCTIONAL_SPEC/SHARING.md#req-share-001)

FE 사용 지점: [community/types.ts](../../../FE/src/features/community/types.ts) · [community/PublicIdentityScreen.tsx](../../../FE/src/features/community/PublicIdentityScreen.tsx)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | kind=writer/publication. 공개 소개는 차단 작가도 진입 가능; 글/목록은 별도 제한. |
| 주요 입력·검증 | 종류·ID. |
| 성공 결과 | 이름·핸들·사진·소개·웹사이트·About·멤버십 표시/회원 이력·관계 집계·고정 글 참조. writer에는 저장된 pronouns 배열도 포함하며 미선택은 빈 배열로 표시를 생략한다. Publication에 개인 대명사를 요구하지 않음. |
| 논리 데이터·상태·함께 확정할 효과 | writer Profile/account, Publication catalog 소유 조회. writer의 이름·사진·소개·대명사는 ACC-003/004와 같은 Profile 원본을 사용하여 편집 후 공개 프로필에 반영한다. 거래 비밀·인증 이메일 노출 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 정체성 종류 불일치 거부, 표시명으로 매칭하지 않음. |
| 검색·정렬·페이지 | 단건. 고정 글/글·목록 본문은 후속 권한 조회. |
| 외부 의존·관련 영향·상세 설계 | writer 회원 이력은 membership 확인 근거, Publication 메타데이터를 개인 권한으로 사용하지 않음. |

<a id="api-dis-010"></a>

## API-DIS-010 — 작가·Publication 글 목록

`GET /v1/identities/{kind}/{identityId}/stories`

요구·기능: [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-WRITE-007](../FUNCTIONAL_SPEC/WRITING.md#req-write-007) · [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003)

FE 사용 지점: [community/types.ts](../../../FE/src/features/community/types.ts) · [editor/draftSource.ts](../../../FE/src/features/editor/draftSource.ts) · [profile/ProfileScreen.tsx](../../../FE/src/features/profile/ProfileScreen.tsx)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개는 Public만. writer 본인의 visibility=unlisted만 소유자 허용. 차단 작가 글 접근 제한. |
| 주요 입력·검증 | kind·identityId·visibility=public/unlisted·cursor·limit. |
| 성공 결과 | 글 카드·고정 표시·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | Story/DiscoveryPlacement 읽기, 본인 Drafts는 CNT-003 별도. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 타인 Unlisted 목록 거부. 본문 직접 Unlisted 접근과 목록 노출 조건 구분. |
| 검색·정렬·페이지 | 본인 발행 글 publishedAt 내림차순→ID 오름차순. 보관 고정/카탈로그 순서 구분, 혼합 순위 T05 상세. |
| 외부 의존·관련 영향·상세 설계 | 새 고정/발행 글 수정·삭제 명령 없음. |

<a id="api-dis-011"></a>

## API-DIS-011 — 공개 신원의 목록 목록

`GET /v1/identities/{kind}/{identityId}/lists`

요구·기능: [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-LIST-005](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006)

FE 사용 지점: [community/types.ts](../../../FE/src/features/community/types.ts) · [public-lists/types.ts](../../../FE/src/features/public-lists/types.ts)

논리 관계: [DATA_MODEL / library](../DATA_MODEL.md#library) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 목록 조회, 차단/공개 철회 재검사. 본인 private는 LIB-001. |
| 주요 입력·검증 | kind·identityId·cursor·limit. |
| 성공 결과 | 동일 StoryList의 공개 카드·owner(kind,id)·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | 공개 투영이며 내 목록 복사본을 만들지 않음. Publication 소유 XOR 유지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 접근 철회 시 저장 투영과 함께 무효화. |
| 검색·정렬·페이지 | 페이지 필요; 기존 표시 순서 대응·동률 T04/T05. |
| 외부 의존·관련 영향·상세 설계 | Publication 운영/타인 목록 다운로드 추가 없음. |

<a id="api-dis-012"></a>

## API-DIS-012 — 공개 Followers·Following 목록

`GET /v1/identities/{kind}/{identityId}/relationships`

요구·기능: [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-SOC-002](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002)

FE 사용 지점: [community/types.ts](../../../FE/src/features/community/types.ts) · [community/ConnectionsScreen.tsx](../../../FE/src/features/community/ConnectionsScreen.tsx)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 공개 신원에 허용된 관계 목록. 집계 대상 소유자와 현재 누른 Follow 주체 분리. |
| 주요 입력·검증 | kind·identityId·direction=followers/following·cursor·limit. |
| 성공 결과 | 관계 대상 종류/ID·표시 프로필·현재 조회자의 Follow 상태. 현재 ConnectionsScreen의 followers는 미수록/빈 상태이고 following 디렉터리만 연결되어 있다. fixture 표시 수로 follower 상세 행을 생성하지 않으며 실제 역관계 결과는 서버 Follow 원본으로 조회한다. |
| 논리 데이터·상태·함께 확정할 효과 | Follow 공개 투영. 개인 이메일 수신 선택·차단 목록 비공개. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 미수록 fixture 수만큼 실제 사용자 행을 만들지 않음. |
| 검색·정렬·페이지 | 목록 추가 조회 필요; 제공 가능한 방향/대상 종류·동률 T04/T05에서 실제 자료로 확정. |
| 외부 의존·관련 영향·상세 설계 | 외부 호출 없음; 조회 자체는 Follow를 쓰지 않음. |

<a id="api-dis-013"></a>

## API-DIS-013 — 본문 하단 관련 글 조회

`GET /v1/stories/{storyId}/related-stories`

요구·기능: [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-DISC-003](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003)

FE 사용 지점: [article/ReferenceArticleFooter.tsx](../../../FE/src/features/article/ReferenceArticleFooter.tsx) · [recommendations/useRecommendedArticles.ts](../../../FE/src/features/recommendations/useRecommendedArticles.ts)

논리 관계: [DATA_MODEL / content](../DATA_MODEL.md#content) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 현재 본문 읽기 가능, 로그인 개인 필터 확인. |
| 주요 입력·검증 | storyId·section=moreFromAuthor/related 중 실제 화면에서 쓰는 영역·cursor·limit. 새 영역을 UI에 추가하지 않음. |
| 성공 결과 | 공개 관련 Story 카드·표시 영역/제목·순서·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | DiscoveryPlacement/Story·작가 원본 조회. 현재 More from 작가와 고정 카드 순서를 조회 입력으로 표현; 일반 추천 학습 정책 미확정. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 원문 없음/차단/비공개 및 개인 Mute/HiddenStory에 따른 표시 경계 적용. 오래된 추천 카드로 권한 우회 금지. |
| 검색·정렬·페이지 | 현재 보관 편성 순서 보존. 운영 후보 선정/순위/페이지 상세 T05. Unlisted 공개 추천 제외. |
| 외부 의존·관련 영향·상세 설계 | DIS-010 작가 글 조회 또는 DIS-008 복합 조회로 합칠 수 있으나 본문별 편성·필터·순서를 잃지 않아야 함. |
