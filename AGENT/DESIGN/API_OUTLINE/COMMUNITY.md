# 관계·개인 표시 제어·박수·토론·신고 API 윤곽

기준일: 2026-12-03 · 기준 HEAD: `49751cb` · 상태: API 윤곽 작성 / 문서 대조 검토 완료

[전체 윤곽·공통 규칙](../API_OUTLINE.md#rules) · [품질 요구](../API_OUTLINE.md#quality) · [진행·검토](../../../TODO/API_OUTLINE_CHECKLIST.md) · [역대조](TRACEABILITY.md)

아래 경로는 설계 후보이며 실행 API/최종 DTO가 아니다. iOS·Android가 동일 계약을 소비하고 플랫폼별 외부 adapter는 별도다. 공통 G-R/G-C/G-V/G-X/G-L와 NFR-001~009를 함께 적용한다. 정확한 숫자 제한·상태 코드·JSON 예제는 연결된 T항목의 상세 설계에서 확정한다.

<a id="api-com-001"></a>

## API-COM-001 — 내 팔로우·이메일 구독 조회

`GET /v1/me/follows`

요구·기능: [REQ-SOC-002](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) · [REQ-AUTH-005](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) · [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)

FE 사용 지점: [community/createRelationshipStore.ts](../../../FE/src/features/community/createRelationshipStore.ts) · [recommendations/RefineRecommendationsScreen.tsx](../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. |
| 주요 입력·검증 | kind=writer/publication/topic 또는 전체·cursor·limit·선택 대상 ID 집합. |
| 성공 결과 | typed target·following·작가 emailEnabled·version·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | Follow/Follow의 작가 이메일 수신 값 읽기. 표시되는 관계 수와 실제 목록 자료 구분. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 조회 실패는 관계 없음 아님. 차단 설정 미확인이면 변경 금지. |
| 검색·정렬·페이지 | 종류 필터·페이지 필요, 원래 표시 순서와 정렬 T04/T05. |
| 외부 의존·관련 영향·상세 설계 | 전역 이메일 선호 NOT-004와 개별 작가 수신은 별개. |

<a id="api-com-002"></a>

## API-COM-002 — 팔로우 설정·해제

`PUT /v1/me/follows/{kind}/{targetId}`

요구·기능: [REQ-SOC-002](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) · [REQ-AUTH-005](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004)

FE 사용 지점: [community/FollowControl.tsx](../../../FE/src/features/community/FollowControl.tsx) · [community/createRelationshipStore.ts](../../../FE/src/features/community/createRelationshipStore.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인, 본인 writer 불가. 신규 Follow는 차단 검사, 차단 중 기존 Unfollow는 허용. |
| 주요 입력·검증 | kind·targetId·following boolean·expectedVersion·operationId. |
| 성공 결과 | 확정 관계·작가 emailEnabled·집계 갱신 근거·version. |
| 논리 데이터·상태·함께 확정할 효과 | Follow 확정, 새 writer Follow 이메일 off; Unfollow와 이메일 off는 같은 경계. Topic 선택 최소3은 온보딩 진행 조건이지 일반 Unfollow 제한 아님. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 메뉴 닫기로 제출한 Follow 취소 없음. 재시도는 원하는 상태, 토글 반복 아님. 관심사 다중 변경의 성공분 보존. |
| 검색·정렬·페이지 | 단건; 묶음 최적화 시 대상별 결과 유지. |
| 외부 의존·관련 영향·상세 설계 | Following 피드·추천·공개 관계 투영 무효화. Block/Mute가 Follow 원본을 삭제하지 않음. |

<a id="api-com-003"></a>

## API-COM-003 — 팔로우 작가 이메일 선택

`PUT /v1/me/writer-email-subscriptions/{writerId}`

요구·기능: [REQ-SOC-002](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) · [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002) · [REQ-NOTI-002](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-002)

FE 사용 지점: [community/FollowControl.tsx](../../../FE/src/features/community/FollowControl.tsx) · [community/createRelationshipStore.ts](../../../FE/src/features/community/createRelationshipStore.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인·팔로우 중인 차단하지 않은 타 작가. Publication/topic 거부. |
| 주요 입력·검증 | enabled·expectedRelationshipVersion·operationId. |
| 성공 결과 | 작가 수신 선택·version. |
| 논리 데이터·상태·함께 확정할 효과 | Follow의 작가 이메일 수신 값만 변경. Follow 해제와 경합이면 on 단독 존속 금지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 닫기 변경 유지, 실패 기존 상태/선택 의도 분리. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 실제 발송은 개별 선택+전역 이메일 선호와 유효 주소/동의 경계를 함께 검사; 공급자 T05 미정. |

<a id="api-com-004"></a>

## API-COM-004 — 개인 음소거·차단·숨긴 글 조회

`GET /v1/me/moderation-preferences`

요구·기능: [REQ-SOC-003](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) · [REQ-DISC-005](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) · [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)

FE 사용 지점: [moderation/types.ts](../../../FE/src/features/moderation/types.ts) · [moderation/articleModeration.ts](../../../FE/src/features/moderation/articleModeration.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. |
| 주요 입력·검증 | kind=mutes/blocks/hiddenStories·cursor·limit 또는 제한된 target 집합. |
| 성공 결과 | Mute/Block/HiddenStory typed 상태·version·조회 완전성·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | 개인 제어 원본 읽기. 계정의 설정을 전역 제재로 노출하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 목록 페이지 일부만으로 차단 없음 판단 금지; 서버 각 조회/쓰기에서도 권한 검사. 설정 실패 fail-closed. |
| 검색·정렬·페이지 | 종류별 페이지·대상 상태 조회 필요, 검색 요구 없음. |
| 외부 의존·관련 영향·상세 설계 | 전역 설정 snapshot 원격 다운로드 여부/캐시 version T04/T08. |

<a id="api-com-005"></a>

## API-COM-005 — 작가·Publication 음소거 설정

`PUT /v1/me/mutes/{kind}/{targetId}`

요구·기능: [REQ-SOC-003](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) · [REQ-DISC-004](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004)

FE 사용 지점: [moderation/types.ts](../../../FE/src/features/moderation/types.ts) · [recommendations/RefineRecommendationsScreen.tsx](../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인, 유효한 writer/publication. |
| 주요 입력·검증 | muted·expectedVersion·operationId. |
| 성공 결과 | 확정 음소거 상태·version. |
| 논리 데이터·상태·함께 확정할 효과 | Mute 변경·추천 투영 무효화. 직접 글 읽기/Follow/저장 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 확인 취소 미제출, 실패 동일 의도 재시도, 해제 후 최신 추천 조회. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 음소거의 피드 진입별 적용은 REQUIREMENTS의 기존 경계, 모든 직접 접근 금지로 확대하지 않음. |

<a id="api-com-006"></a>

## API-COM-006 — 작가 차단·해제

`PUT /v1/me/blocks/{writerId}`

요구·기능: [REQ-SOC-003](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) · [REQ-SOC-007](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) · [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)

FE 사용 지점: [moderation/types.ts](../../../FE/src/features/moderation/types.ts) · [moderation/articleModeration.ts](../../../FE/src/features/moderation/articleModeration.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인·타 작가, 본인 차단 금지. |
| 주요 입력·검증 | blocked·expectedVersion·operationId. |
| 성공 결과 | 확정 Block·개인 접근 version. |
| 논리 데이터·상태·함께 확정할 효과 | Block 변경. 글/공개 목록·새 관계·응답 쓰기 검사에 반영. 조회자가 토론 소유자일 때 그 조회자가 차단한 작성자와 하위 답글을 해당 조회자 화면에서 가림. 다른 독자에게 소유자의 개인 차단을 전역 숨김으로 적용하지 않음. 기존 Follow/저장/댓글 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 이전 결과로 새 해제를 덮어쓰지 않음. 해제 뒤 최신 권한 조회. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 신고+차단은 COM-021에서 함께 확정, 별도 두 요청 성공으로 가장하지 않음. |

<a id="api-com-007"></a>

## API-COM-007 — Show less·Undo

`PUT /v1/me/hidden-stories/{storyId}`

요구·기능: [REQ-DISC-005](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005) · [REQ-DISC-001](../FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001)

FE 사용 지점: [moderation/types.ts](../../../FE/src/features/moderation/types.ts) · [feed/HomeFeedScreen.tsx](../../../FE/src/features/feed/HomeFeedScreen.tsx)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 대상 글. |
| 주요 입력·검증 | hidden boolean·operationId·expectedVersion/기존 숨김 명령 맥락. |
| 성공 결과 | 확정 숨김 상태·version. |
| 논리 데이터·상태·함께 확정할 효과 | HiddenStory 개인 추천/피드 표시만 변경, 원문/북마크/이력 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. Undo는 같은 숨김을 해제하는 새 명령이며 늦은 hide 재전송이 Undo를 뒤집지 않음. 닫기는 자동 Undo 아님. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 어느 진입에서 필터되는지는 기존 articleModeration/요구사항 표 적용. 기록 삭제와 혼동 금지. |

<a id="api-com-008"></a>

## API-COM-008 — 글·목록 박수 집계 조회

`GET /v1/reaction-targets/{kind}/{targetId}/claps`

요구·기능: [REQ-SOC-004](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-004) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006)

FE 사용 지점: [reactions/types.ts](../../../FE/src/features/reactions/types.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 읽기 가능한 story/list. 개인 기여는 로그인 본인만. |
| 주요 입력·검증 | typed kind·ID. |
| 성공 결과 | total·mine(0~50)·기여 version. |
| 논리 데이터·상태·함께 확정할 효과 | ClapContribution 집계+본인 기여 읽기. 글/목록 ID namespace 분리. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. fixture 기본 수를 임의의 실제 독자 명단으로 만들지 않음. |
| 검색·정렬·페이지 | 단건. 전체 박수 사용자 명단 API 없음. |
| 외부 의존·관련 영향·상세 설계 | 하트 아이콘/legacy likes 디렉터리는 단일 like 서버 정책 근거가 아님. |

<a id="api-com-009"></a>

## API-COM-009 — 박수 1회·내 기여 Undo

`POST /v1/reaction-targets/{kind}/{targetId}/clap-commands`

요구·기능: [REQ-SOC-004](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-004)

FE 사용 지점: [reactions/types.ts](../../../FE/src/features/reactions/types.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인·현재 읽기 가능한 대상. |
| 주요 입력·검증 | action=addOne/resetMine·operationId·expectedContributionVersion. 한 명령 addOne은 1회, 계정별 최대50. |
| 성공 결과 | 확정 mine·total·version. |
| 논리 데이터·상태·함께 확정할 효과 | 본인 기여와 집계 일관 갱신, Undo는 본인 전체 기여만0. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 동일 명령 재시도 추가 증가 없음. 다른 사용자의 박수 보존. 역순 add/Undo는 충돌/명령 순서로 보호. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | FE가 절대 mine를 쓰더라도 서버에서 total을 클라이언트 값으로 덮어쓰지 않음; 명령 adapter T04. |

<a id="api-com-010"></a>

## API-COM-010 — 토론 상태·관리 권한 조회

`GET /v1/discussions/{kind}/{targetId}`

요구·기능: [REQ-SOC-005](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-LIST-006](../FUNCTIONAL_SPEC/LIBRARY.md#req-list-006) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001)

FE 사용 지점: [responses/types.ts](../../../FE/src/features/responses/types.ts) · [responses/ResponsesPanel.tsx](../../../FE/src/features/responses/ResponsesPanel.tsx)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 상위 story/list 현재 접근 가능. |
| 주요 입력·검증 | kind·targetId. |
| 성공 결과 | discussionId·open/closed/hidden·owner(kind,id)·루트/답글 집계 구분·관리/작성 가능 여부·version. |
| 논리 데이터·상태·함께 확정할 효과 | Discussion 읽기. private 목록도 소유자 내부 토론 대상일 수 있으나 공개하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. closed 기존 응답 유지, hidden 일반 목록 비노출. 표시 권한과 실제 쓰기 재검사 별도. |
| 검색·정렬·페이지 | 단건; 응답 본문은 COM-011~013. |
| 외부 의존·관련 영향·상세 설계 | Publication 토론 관리권은 실제 소유/관리 포트 T04; 일반 방문자에게 부여하지 않음. |

<a id="api-com-011"></a>

## API-COM-011 — 응답 루트·미리보기 조회

`GET /v1/discussions/{kind}/{targetId}/responses`

요구·기능: [REQ-SOC-005](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-SOC-009](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) · [REQ-READ-001](../FUNCTIONAL_SPEC/READING.md#req-read-001)

FE 사용 지점: [responses/responseRows.ts](../../../FE/src/features/responses/responseRows.ts) · [responses/responseVisibility.ts](../../../FE/src/features/responses/responseVisibility.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 대상 접근·토론/숨김/차단에 따른 표시 가능 응답. |
| 주요 입력·검증 | sort=relevant/recent·cursor·limit·preview 맥락. |
| 성공 결과 | 루트 본문/인용·작성자·deleted 자리·자식 수·반응 상태·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | Relevant: 본인 루트 우선→relevance DESC→createdAt DESC→ID ASC. Recent: createdAt DESC→ID ASC. 개별 hidden과 그 하위는 일반 응답에서 제외. 조회자=토론 소유자인 경우에만 그 조회자의 Block에 가려진 작성자/하위도 비노출하며, 다른 독자에게 소유자의 Block을 적용하지 않음. 일반 독자 본인의 Block도 모든 응답을 자동 숨기는 정책으로 확대하지 않고 응답 쓰기 검사와 구분. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 계정/정렬 변경 시 cursor 재시작. fixture excerptOnly 뒷부분 창작 금지. |
| 검색·정렬·페이지 | 미리보기 표시 가능한 최상위 최대3. 답글 별도; relevance 산출 T05 미정이나 관찰된 정렬 축 보존. |
| 외부 의존·관련 영향·상세 설계 | 부모 삭제는 작성자 표시가 남은 자리와 기존 답글 유지; 작성자 익명화 정책을 새로 넣지 않음. |

<a id="api-com-012"></a>

## API-COM-012 — 특정 부모 답글 조회

`GET /v1/responses/{responseId}/replies`

요구·기능: [REQ-SOC-005](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-009](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009)

FE 사용 지점: [responses/responseRows.ts](../../../FE/src/features/responses/responseRows.ts) · [responses/ResponsesPanel.tsx](../../../FE/src/features/responses/ResponsesPanel.tsx)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 상위 대상과 조상 스레드의 현재 표시 허용. COM-011과 같은 조회자별 hidden/Block 경계 적용. |
| 주요 입력·검증 | responseId·cursor·limit·snapshot. |
| 성공 결과 | 직접 답글·parentId·자식 수·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | Response parent 관계 조회. createdAt DESC→ID ASC. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 삭제 부모의 남은 답글 조회 가능; hidden/차단 조상을 펼침 상태로 우회하지 않음. |
| 검색·정렬·페이지 | UI 첫1개·더보기+5는 표시 한도; 실제 데이터 pagination과 연결하되 미수록 답글 생성 금지. |
| 외부 의존·관련 영향·상세 설계 | 현재 FE는 임의 깊이 관계를 표현하므로 서버가 근거 없이 1단계 제한하지 않음. 최대 깊이/페이로드 T04. |

<a id="api-com-013"></a>

## API-COM-013 — 특정 응답·이동 맥락 조회

`GET /v1/responses/{responseId}`

요구·기능: [REQ-SOC-005](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-009](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) · [REQ-NOTI-001](../FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001)

FE 사용 지점: [responses/ResponsesPanel.tsx](../../../FE/src/features/responses/ResponsesPanel.tsx) · [notifications/types.ts](../../../FE/src/features/notifications/types.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 상위 대상/조상/응답 현재 접근 및 표시 가능. COM-011과 같은 조회자별 hidden/Block 경계 적용. |
| 주요 입력·검증 | responseId. |
| 성공 결과 | 응답·상위 typed target·조상 ID·해당 위치 탐색 정보·반응 상태. |
| 논리 데이터·상태·함께 확정할 효과 | 알림/직접 이동에서 같은 Response 원본 조회. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. inaccessible면 대상 이동 성공으로 처리하지 않음. 일반 목록 페이지에 없다고 없는 응답으로 오인하지 않음. |
| 검색·정렬·페이지 | 단건; 본문 전체/부분 응답 규격 T04, excerptOnly 예시와 구분. |
| 외부 의존·관련 영향·상세 설계 | NOT-002의 대상 검증에 동일 공개 query 재사용. |

<a id="api-com-014"></a>

## API-COM-014 — 댓글·답글 작성

`POST /v1/discussions/{kind}/{targetId}/responses`

요구·기능: [REQ-SOC-005](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-READ-004](../FUNCTIONAL_SPEC/READING.md#req-read-004)

FE 사용 지점: [responses/ResponsesPanel.tsx](../../../FE/src/features/responses/ResponsesPanel.tsx) · [responses/types.ts](../../../FE/src/features/responses/types.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인, 접근 가능·open 토론. 직접 답글 부모는 같은 토론의 존재하는 비삭제·비숨김 응답이고 현재 표시 가능해야 함. 조상은 hidden/조회자별 Block 표시 경계를 검사하며, 삭제된 조상이라는 이유만으로 보존된 정상 자식에 답글을 금지하지 않음. 행위자의 상위 대상/직접 부모 작성자 Block을 검사하고, 행위자=토론 소유자이면 조상 작성자 Block도 검사. |
| 주요 입력·검증 | 원시 body ≤5000 UTF-16·trim 후 비어있지 않음; parentId/null·선택 quote(storyId,version,범위,text)·operationId. author ID/이름은 서버에서 생성. 인용 story는 해당 토론 Story와 동일해야 하며 목록 토론/다른 글 인용으로 바꿔 끼우지 않음. 서로게이트 쌍을 쪼개는 UTF-16 범위 거부. |
| 성공 결과 | responseId·확정 body/quote·작성자·시각·version·집계 변경. |
| 논리 데이터·상태·함께 확정할 효과 | Response 생성과 유효 부모/인용 검사 같은 경계. 저장 시 body trim. 부모는 반드시 같은 토론. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 같은 제출 재시도 중복 없음. 제출 뒤 토론 닫힘/부모 삭제 경합 검증, 실패 초안 보존. 인용만 제거는 제출 전 로컬. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 알림 대상 이벤트는 내부 INT-01. 생성→외부 푸시를 하나의 DB transaction으로 묶지 않음. |

<a id="api-com-015"></a>

## API-COM-015 — 본인 응답 편집

`PATCH /v1/responses/{responseId}`

요구·기능: [REQ-SOC-005](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006)

FE 사용 지점: [responses/ResponsesPanel.tsx](../../../FE/src/features/responses/ResponsesPanel.tsx) · [responses/data/createMockResponseSource.ts](../../../FE/src/features/responses/data/createMockResponseSource.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 작성자 본인·접근 가능·open 토론·편집 가능한 응답. |
| 주요 입력·검증 | body 원시 ≤5000 UTF-16·trim 유효·expectedVersion·operationId. quote/author/parent 수정 거부. |
| 성공 결과 | 확정 body·원래 quote·version. |
| 논리 데이터·상태·함께 확정할 효과 | 본문만 수정, 인용 유지. 토론 소유권만으로 타인 편집 불가. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 실패 편집 보존, Cancel 미제출. 삭제/숨김/종료 경합이면 거절 후 최신 상태. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 표시용 작성자 정보와 인증 principal 분리. |

<a id="api-com-016"></a>

## API-COM-016 — 본인 응답 삭제

`DELETE /v1/responses/{responseId}`

요구·기능: [REQ-SOC-005](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) · [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-SOC-008](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-008)

FE 사용 지점: [responses/data/createMockResponseSource.ts](../../../FE/src/features/responses/data/createMockResponseSource.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 작성자 본인·상위 대상 접근/개별 쓰기 권한·비삭제·개별 hidden이 아닌 응답. 토론 전체 closed/hidden만으로 모든 삭제를 금지하지 않되, 개별 응답 hidden에는 현재 source의 제거 불가 조건을 유지한다. 최초 삭제와 이미 확정된 같은 삭제 명령 재전송을 구분. |
| 주요 입력·검증 | operationId·expectedVersion. |
| 성공 결과 | 삭제 상태·유지되는 자식 수·새 집계. |
| 논리 데이터·상태·함께 확정할 효과 | 본문/인용/내 반응 제거. 자식이 있으면 작성자 표시가 남은 삭제 자리 유지, 없으면 표시에서 제외. 타인 답글 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 확인 취소 미제출, 반복 삭제 안전. 늦은 편집/새 답글로 삭제 부모 복원 금지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 논리 tombstone/반응 원본 정리·보존은 T04/T08; 작성자 계정 삭제 정책과 결합하지 않음. |

<a id="api-com-017"></a>

## API-COM-017 — 타인 응답 반응 설정

`PUT /v1/responses/{responseId}/my-reaction`

요구·기능: [REQ-SOC-008](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-008) · [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006)

FE 사용 지점: [responses/types.ts](../../../FE/src/features/responses/types.ts) · [responses/data/createMockResponseSource.ts](../../../FE/src/features/responses/data/createMockResponseSource.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인·접근 가능한 타인 응답, 본인/삭제/숨긴 대상 거부. 토론 closed/hidden blanket 금지 대신 개별 접근 검사. |
| 주요 입력·검증 | active boolean·operationId·expectedContributionVersion. |
| 성공 결과 | active·total·version. |
| 논리 데이터·상태·함께 확정할 효과 | ResponseReaction on/off, ClapContribution과 별개. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. pending 중 동일 의도 재시도; 실패 후 반대 토글 금지. 동시 타인 반응 보존. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 응답 삭제/숨김 경합 때 실제 target 상태 재검사. |

<a id="api-com-018"></a>

## API-COM-018 — 토론 open·closed·hidden 변경

`PUT /v1/discussions/{kind}/{targetId}/state`

요구·기능: [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006)

FE 사용 지점: [responses/types.ts](../../../FE/src/features/responses/types.ts) · [responses/ResponsesPanel.tsx](../../../FE/src/features/responses/ResponsesPanel.tsx)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 실제 토론 소유자/허용 관리 주체. |
| 주요 입력·검증 | state enum·expectedVersion·operationId. |
| 성공 결과 | 확정 상태·version·허용 행동. |
| 논리 데이터·상태·함께 확정할 효과 | Discussion 상태 변경, Response 원본 삭제 없음. closed는 읽기 유지·작성/편집 금지, hidden 일반 목록 숨김. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 확인 취소 보존, 재시도 동일 state. 재개는 최신 개별 숨김/차단을 무시하지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 이용 원칙은 기존 content 조회/공통 행동 연결, 별도 정책 글 관리 API 없음. |

<a id="api-com-019"></a>

## API-COM-019 — 응답 숨김·해제

`PUT /v1/responses/{responseId}/visibility`

요구·기능: [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) · [REQ-SOC-009](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009)

FE 사용 지점: [responses/responseVisibility.ts](../../../FE/src/features/responses/responseVisibility.ts) · [responses/ResponsesPanel.tsx](../../../FE/src/features/responses/ResponsesPanel.tsx)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 현재 토론 소유자, 존재·비삭제 응답. |
| 주요 입력·검증 | hidden boolean·expectedVersion·operationId. |
| 성공 결과 | 확정 숨김·version·하위 표시 영향. |
| 논리 데이터·상태·함께 확정할 효과 | 개별 응답 숨김과 그 아래 표시 제어, 삭제 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 하위 숨김과 차단은 독립, 하나 해제했다고 모두 노출하지 않음. 삭제 경합 거부. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | writer Block 자체를 타인의 global hide로 바꾸지 않음. |

<a id="api-com-020"></a>

## API-COM-020 — Hidden responses 조회

`GET /v1/discussions/{kind}/{targetId}/hidden-responses`

요구·기능: [REQ-SOC-006](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006)

FE 사용 지점: [responses/ResponsesPanel.tsx](../../../FE/src/features/responses/ResponsesPanel.tsx) · [responses/responseVisibility.ts](../../../FE/src/features/responses/responseVisibility.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 실제 토론 소유자. |
| 주요 입력·검증 | cursor·limit. |
| 성공 결과 | 관리 가능한 숨긴 응답·parent 관계·현재 상태·nextCursor. |
| 논리 데이터·상태·함께 확정할 효과 | 관리 투영 읽기; 일반 독자 목록으로 노출 금지. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-L. 삭제된 항목을 해제 버튼만으로 복원하지 않음. |
| 검색·정렬·페이지 | 페이지 필요, 관리 정렬 T04. |
| 외부 의존·관련 영향·상세 설계 | 차단으로만 비노출된 하위를 개별 hidden 원본으로 만들지 않음. |

<a id="api-com-021"></a>

## API-COM-021 — 신고와 선택적 차단 접수

`POST /v1/me/reports`

요구·기능: [REQ-SOC-007](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) · [REQ-SOC-003](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003)

FE 사용 지점: [moderation/types.ts](../../../FE/src/features/moderation/types.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인·유효 대상·본인 신고 불가. Also block은 실제 대상 작성자가 있을 때만. |
| 주요 입력·검증 | target(kind,id)·reason=spam/harassment/rulesViolation/aiGenerated의 DTO 매핑·details ≤2000 UTF-16·alsoBlock·operationId. 실제 FE enum 철자는 상세 DTO에서 명시. response 신고는 parent(kind,id)가 실제 Discussion 대상과 같아야 하며 writerId는 서버가 확인한 작성자. Publication 목록을 임의 개인 writer로 바꾸지 않음. |
| 성공 결과 | reportId·접수 상태·선택 차단 확정·operationId. |
| 논리 데이터·상태·함께 확정할 효과 | 신고와 선택적 Block을 하나의 application transaction에서 확정. target/부모/실제 작성자 관계 검증. 공개 내용 삭제/자동 제재 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C. 접수+차단 부분 성공 금지. 같은 신고 재시도는 첫 결과; 사용자가 나중에 차단 해제했다면 이전 신고 재전송이 다시 차단하지 않음. |
| 검색·정렬·페이지 | 단건. 신고 내역 목록/관리 콘솔 추가 없음. |
| 외부 의존·관련 영향·상세 설계 | 외부 신고 안내 링크는 N03. 실제 운영 심사 절차는 현재 UI 밖; 신고 접수 계약과 구분. |

<a id="api-com-022"></a>

## API-COM-022 — 신고 명령 확정 결과 조회

`GET /v1/me/report-operations/{operationId}`

요구·기능: [REQ-SOC-007](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007)

FE 사용 지점: [moderation/types.ts](../../../FE/src/features/moderation/types.ts)

논리 관계: [DATA_MODEL / community](../DATA_MODEL.md#community) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 신고자 본인. |
| 주요 입력·검증 | operationId. |
| 성공 결과 | 접수 확정/미확인과 최초 결과; 신고 내용을 타인에게 노출하지 않음. |
| 논리 데이터·상태·함께 확정할 효과 | Report/명령 결과 읽기. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 결과 불명 때 조회 또는 같은 명령 재전송; 조회 자체가 Block 재적용하지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 보존/결과 조회 수명 T04/T08. 공급자 사건 처리 완료가 아니라 앱 신고 접수 결과. |
