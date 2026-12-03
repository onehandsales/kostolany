# 홈·검색·토픽·추천 기능 명세

기준일: 2026-12-03 · 코드 HEAD: `3c905ea`

[전체 색인](../FUNCTIONAL_SPEC.md) · [작성·검토 체크리스트](../../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md) · [공통 계약](COMMON.md)

현재 카탈로그·검색·추천은 fixture와 로컬 처리다. UI의 결과 종류·빈 상태·현재 FE 검색 규칙을 유지하되 예시 순서를 운영 추천 모델로 확정하지 않는다. 검색/추천·색인 지연은 T05로 인계한다.

근거 코드: [HomeFeedScreen.tsx](../../../FE/src/features/feed/HomeFeedScreen.tsx) · [useFeed.ts](../../../FE/src/features/feed/useFeed.ts) · [SearchScreen.tsx](../../../FE/src/features/search/SearchScreen.tsx) · [useSearch.ts](../../../FE/src/features/search/useSearch.ts) · [catalogSearch.ts](../../../FE/src/features/search/catalogSearch.ts) · [TopicScreen.tsx](../../../FE/src/features/topics/TopicScreen.tsx) · [RefineRecommendationsScreen.tsx](../../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx) · [RecommendationProvider.tsx](../../../FE/src/features/recommendations/RecommendationProvider.tsx)

원본 연결: F01, F02, F03, F04, F05, F12, F13, F24, F28 — [흐름별 대조](TRACEABILITY.md#medium-flows). 원본의 관찰·미수록 경계와 현재 FE 보완을 구분한다.

<a id="req-disc-001"></a>

## REQ-DISC-001 — 홈 피드와 탭

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | Home 기본 진입. For you/Following/Featured에서 읽기 가능한 글을 제공한다. |
| 입력·검증 | 선택 탭과 현재 계정·팔로우·차단/음소거·숨긴 글 상태를 사용한다. |
| 처리·성공 상태 | 탭별 로딩 → 목록/빈 목록/오류. Following은 작가·Publication·토픽 관계로 구성한다. 제공되는 추가 조회는 ID 중복 없이 합친다. 글 선택은 같은 ID의 본문으로 이동한다. Featured 빈 상태의 View recommended publications는 Publication 추천 목록으로 연결한다. 탭 변경 시 목록/스크롤과 접힌 헤더 상태를 새로 시작한다. |
| 실패·취소·복귀·재진입 | 피드/팔로우 조회 실패는 해당 조회를 재시도하고 확인된 목록과 오류를 구분한다. 다만 개인 차단/음소거 설정이 미조회·조회 실패이면 카드와 열린 카드 메뉴를 가리고 해당 설정 재조회를 제공한다. 탭 전환/계정 변경 뒤 이전 요청이 새 목록을 덮지 않는다. 본문 뒤로는 기존 탐색 맥락으로 복귀한다. |
| 소유·저장·삭제·연계 | 탭 선택은 화면 상태, 팔로우·추천 제외는 계정 상태다. 초안·Unlisted를 공개 피드에 노출하지 않는다. |
| 수용 기준 | 탭별 빈값/실패/다음 페이지, Featured 빈 상태의 Publication 추천 이동, 탭 변경 초기화와 본문 왕복, 관계 변경 후 Following, 개인 표시 설정 조회 실패 중 카드 접근 차단·재시도를 확인한다. 빈 상태를 임의 콘텐츠로 채우지 않는다. |

<a id="req-disc-002"></a>

## REQ-DISC-002 — 종류별 검색

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | Explore 검색창. 공개 탐색은 비로그인 가능하며 개인 조작에는 인증을 요구한다. |
| 입력·검증 | 검색어 입력 최대 100 UTF-16 단위. Stories/People/Publications/Topics/Lists. 현재 FE는 NFC 정규화·trim·연속 공백 통합·소문자 변환 후 모든 검색 단어를 포함하는 항목을 찾는다. 카탈로그의 기존 순서를 유지하며 같은 ID는 첫 항목을 기준으로 중복 제거한다. |
| 처리·성공 상태 | Explore 첫 화면과 검색을 연 화면을 구분한다. 검색을 연 뒤 정규화한 검색어가 비면 Explore topics 목록을 표시하고, 값이 있으면 선택 종류의 로딩/결과/빈 결과를 표시한다. 카탈로그 추가 표시는 8개 단위이며 서버 page 계약으로 고정하지 않는다. |
| 실패·취소·복귀·재진입 | 지우기는 검색어만 비우고 입력창에 초점을 돌린다. 검색 화면과 선택한 결과 종류는 유지한다. 닫기/기기 뒤로는 키보드·검색 화면을 닫고 검색어·종류를 초기화해 Explore 첫 화면으로 돌아간다. 실패는 Retry, 이전 검색 응답은 새 조건을 덮지 않는다. 개인 차단 설정 미조회/실패 시 확인 전 결과 접근을 허용하지 않는다. |
| 소유·저장·삭제·연계 | 검색 자체는 팔로우·읽기 기록 변경이 아니다. Stories 직접 접근은 차단을 검사하고 음소거와 구분한다. |
| 수용 기준 | 100자 경계, 빈/공백/다중 단어, 종류 변경 중 느린 응답, 중복 ID 제거를 확인한다. People 선택→검색어 지우기→새 검색은 People 유지, 검색 닫기→다시 열기는 Stories 초기값인지 확인한다. 비공개 목록/Unlisted는 공개 검색에서 제외한다. |

<a id="req-disc-003"></a>

## REQ-DISC-003 — Explore·토픽·큐레이션

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | Explore의 토픽·인기 글·Staff picks·Who to follow·Recommended publications에서 진입한다. |
| 입력·검증 | 토픽·작가·Publication·목록의 종류와 ID를 구분한다. 같은 표시명으로 동일 대상을 추정하지 않는다. |
| 처리·성공 상태 | 더 보기 → 해당 추천 목록, 토픽 → 관련 글/관련 토픽/큐레이션, See the full list → 공개 목록. Explore의 토픽 칩이 현재 토픽 사전에 있으면 그 토픽 상세로, 없으면 같은 표시명으로 검색을 연다. Follow/저장/공유는 각 공통 기능으로 연결한다. |
| 실패·취소·복귀·재진입 | 조회 오류·없는 대상·접근 불가는 안내/재시도한다. 닫기·뒤로는 이전 탐색으로 복귀하며 타인의 비공개 목록을 표시하지 않는다. |
| 소유·저장·삭제·연계 | 같은 대상의 관계 상태를 홈·검색·상세가 공유한다. 관련 토픽 칩을 상하위 분류로 바꾸지 않고 미수록 카드 내용을 만들지 않는다. |
| 수용 기준 | 더 보기·토픽→목록→글 왕복, 팔로우 동기화, 접근 철회, 원본 미수록 결과의 FE 보완 경계를 확인한다. |

<a id="req-disc-004"></a>

## REQ-DISC-004 — 추천 조정·관심사

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | Refine recommendations와 Settings의 Your interests. 개인 상태 변경은 로그인 계정만 가능하다. |
| 입력·검증 | Following/Reading history/Muted/Suggestions와 All/Writers/Publications/Topics 필터를 구분한다. |
| 처리·성공 상태 | 탭·필터에 맞는 목록, See all/추가 추천을 표시한다. Your interests는 토픽 Follow를 즉시 확정한다. 관계·음소거·차단은 SOC, 읽기 기록은 READ-005를 사용한다. |
| 실패·취소·복귀·재진입 | 조회/관계 저장 실패는 해당 작업 Retry. 필터 닫기/뒤로가기로 이미 확정된 Follow를 취소하지 않는다. 계정 변경은 이전 개인 결과를 폐기한다. |
| 소유·저장·삭제·연계 | 온보딩의 임시 관심사 선택/Next와 Settings의 즉시 Follow를 합치지 않는다. 피드·추천 토픽은 최신 제외 상태를 반영한다. |
| 수용 기준 | 필터별 대상 종류, 비어 있는 Following/Muted, 관심사 변경의 홈 반영, 알림 구독과 토픽 팔로우의 분리를 확인한다. |

<a id="req-disc-005"></a>

## REQ-DISC-005 — Show less와 Undo

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | 글 더보기·플레이어 더보기의 Show less like this. 로그인 개인 추천 상태에 적용한다. |
| 입력·검증 | 대상 글 ID와 현재 세션, 확인/취소를 사용한다. |
| 처리·성공 상태 | 확인 → saving → saved 안내 및 추천에서 숨김. Undo → 같은 숨김 해제 → 복구 안내. 실패 상태는 해당 숨김/복구 명령을 재시도한다. |
| 실패·취소·복귀·재진입 | 확인 전 취소는 변경 없음. 닫은 뒤 늦은 결과가 다른 대상 안내로 표시되지 않는다. 재진입은 확정 숨김 상태를 따른다. |
| 소유·저장·삭제·연계 | 글 숨김은 저장 목록·기존 댓글/반응·원문 삭제가 아니다. 작가 mute/block과 읽기 기록 삭제 Undo와 별개다. |
| 수용 기준 | 숨기기·취소·실패/Retry·Undo·Undo 실패를 확인하고 저장 목록/원문/반응이 보존되는지 확인한다. |
