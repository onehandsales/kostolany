# 기능 명세 대조 색인

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

기준일: 2026-12-03 · 코드 HEAD: `3c905ea`

[전체 명세](../FUNCTIONAL_SPEC.md) · [검토 기록](../../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md#review-evidence)

요구사항의 연결을 이어받되 보관 ANALYSIS의 업무 규칙·상태·미수록 경계와 현재 FE를 대조했다. 여러 요구에 걸친 원본 흐름은 관련 명세를 함께 읽는다. 아래 연결은 실제 실행 성공이나 원본 이미지 재검사 완료 판정이 아니다.

<a id="medium-flows"></a>

## Medium 63개 흐름

| ID | 원본 ANALYSIS | 기능 명세 | 대조 경계 |
| --- | --- | --- | --- |
| F01 | [Explore](<../../../medium/flows/Explore/ANALYSIS.md>) | [REQ-DISC-001](DISCOVERY.md#req-disc-001) · [REQ-DISC-002](DISCOVERY.md#req-disc-002) · [REQ-DISC-003](DISCOVERY.md#req-disc-003) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F02 | [Explore/Searching Medium](<../../../medium/flows/Explore/Searching Medium/ANALYSIS.md>) | [REQ-DISC-001](DISCOVERY.md#req-disc-001) · [REQ-DISC-002](DISCOVERY.md#req-disc-002) · [REQ-DISC-003](DISCOVERY.md#req-disc-003) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F03 | [Explore/Topic detail](<../../../medium/flows/Explore/Topic detail/ANALYSIS.md>) | [REQ-DISC-001](DISCOVERY.md#req-disc-001) · [REQ-DISC-002](DISCOVERY.md#req-disc-002) · [REQ-DISC-003](DISCOVERY.md#req-disc-003) | 토픽·Publication 관계/공유는 SOCIAL·SHARING으로 연결. |
| F04 | [Explore/Topic detail/Browse curated list](<../../../medium/flows/Explore/Topic detail/Browse curated list/ANALYSIS.md>) | [REQ-DISC-001](DISCOVERY.md#req-disc-001) · [REQ-DISC-002](DISCOVERY.md#req-disc-002) · [REQ-DISC-003](DISCOVERY.md#req-disc-003) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F05 | [Home](<../../../medium/flows/Home/ANALYSIS.md>) | [REQ-DISC-001](DISCOVERY.md#req-disc-001) · [REQ-DISC-002](DISCOVERY.md#req-disc-002) · [REQ-DISC-003](DISCOVERY.md#req-disc-003) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F06 | [Home/Notifications](<../../../medium/flows/Home/Notifications/ANALYSIS.md>) | [REQ-NOTI-001](NOTIFICATIONS.md#req-noti-001) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F07 | [Home/Publishing a story/Adding topics](<../../../medium/flows/Home/Publishing a story/Adding topics/ANALYSIS.md>) | [REQ-WRITE-001](WRITING.md#req-write-001) · [REQ-WRITE-002](WRITING.md#req-write-002) · [REQ-WRITE-003](WRITING.md#req-write-003) · [REQ-WRITE-004](WRITING.md#req-write-004) · [REQ-WRITE-005](WRITING.md#req-write-005) · [REQ-WRITE-006](WRITING.md#req-write-006) · [REQ-WRITE-007](WRITING.md#req-write-007) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F08 | [Home/Publishing a story](<../../../medium/flows/Home/Publishing a story/ANALYSIS.md>) | [REQ-WRITE-001](WRITING.md#req-write-001) · [REQ-WRITE-002](WRITING.md#req-write-002) · [REQ-WRITE-003](WRITING.md#req-write-003) · [REQ-WRITE-004](WRITING.md#req-write-004) · [REQ-WRITE-005](WRITING.md#req-write-005) · [REQ-WRITE-006](WRITING.md#req-write-006) · [REQ-WRITE-007](WRITING.md#req-write-007) | 원본 실행 미수록과 FE 모의 발행을 구분; 실제 서버 성공은 향후 검증. |
| F09 | [Home/Publishing a story/Changing text format](<../../../medium/flows/Home/Publishing a story/Changing text format/ANALYSIS.md>) | [REQ-WRITE-001](WRITING.md#req-write-001) · [REQ-WRITE-002](WRITING.md#req-write-002) · [REQ-WRITE-003](WRITING.md#req-write-003) · [REQ-WRITE-004](WRITING.md#req-write-004) · [REQ-WRITE-005](WRITING.md#req-write-005) · [REQ-WRITE-006](WRITING.md#req-write-006) · [REQ-WRITE-007](WRITING.md#req-write-007) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F10 | [Home/Publishing a story/Drafts](<../../../medium/flows/Home/Publishing a story/Drafts/ANALYSIS.md>) | [REQ-WRITE-001](WRITING.md#req-write-001) · [REQ-WRITE-002](WRITING.md#req-write-002) · [REQ-WRITE-003](WRITING.md#req-write-003) · [REQ-WRITE-004](WRITING.md#req-write-004) · [REQ-WRITE-005](WRITING.md#req-write-005) · [REQ-WRITE-006](WRITING.md#req-write-006) · [REQ-WRITE-007](WRITING.md#req-write-007) | 초안 재개·자동 저장을 유지; 초안 목록 직접 삭제는 추가하지 않음. |
| F11 | [Home/Publishing a story/Mentioning a user](<../../../medium/flows/Home/Publishing a story/Mentioning a user/ANALYSIS.md>) | [REQ-WRITE-001](WRITING.md#req-write-001) · [REQ-WRITE-002](WRITING.md#req-write-002) · [REQ-WRITE-003](WRITING.md#req-write-003) · [REQ-WRITE-004](WRITING.md#req-write-004) · [REQ-WRITE-005](WRITING.md#req-write-005) · [REQ-WRITE-006](WRITING.md#req-write-006) · [REQ-WRITE-007](WRITING.md#req-write-007) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F12 | [Home/Refine recommendations](<../../../medium/flows/Home/Refine recommendations/ANALYSIS.md>) | [REQ-DISC-004](DISCOVERY.md#req-disc-004) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F13 | [Home/Refine recommendations/Filtering suggestions](<../../../medium/flows/Home/Refine recommendations/Filtering suggestions/ANALYSIS.md>) | [REQ-DISC-004](DISCOVERY.md#req-disc-004) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F14 | [Home/Refine recommendations/Reading history](<../../../medium/flows/Home/Refine recommendations/Reading history/ANALYSIS.md>) | [REQ-READ-005](READING.md#req-read-005) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F15 | [Home/Refine recommendations/Reading history/Clearing history](<../../../medium/flows/Home/Refine recommendations/Reading history/Clearing history/ANALYSIS.md>) | [REQ-READ-005](READING.md#req-read-005) | 삭제 확인/취소 유지, Reading history Undo 제외. |
| F16 | [Home/Story detail](<../../../medium/flows/Home/Story detail/ANALYSIS.md>) | [REQ-READ-001](READING.md#req-read-001) · [REQ-READ-002](READING.md#req-read-002) | 현재 수준별 읽기 FE 보완 유지, 새 생성 시스템 추가 없음. |
| F17 | [Home/Story detail/Author detail](<../../../medium/flows/Home/Story detail/Author detail/ANALYSIS.md>) | [REQ-SOC-001](SOCIAL.md#req-soc-001) · [REQ-SOC-002](SOCIAL.md#req-soc-002) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F18 | [Home/Story detail/Author detail/Blocking an author](<../../../medium/flows/Home/Story detail/Author detail/Blocking an author/ANALYSIS.md>) | [REQ-SOC-003](SOCIAL.md#req-soc-003) · [REQ-SOC-007](SOCIAL.md#req-soc-007) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F19 | [Home/Story detail/Author detail/Following an author](<../../../medium/flows/Home/Story detail/Author detail/Following an author/ANALYSIS.md>) | [REQ-SOC-001](SOCIAL.md#req-soc-001) · [REQ-SOC-002](SOCIAL.md#req-soc-002) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F20 | [Home/Story detail/Author detail/Following an author/Unfollowing an author](<../../../medium/flows/Home/Story detail/Author detail/Following an author/Unfollowing an author/ANALYSIS.md>) | [REQ-SOC-001](SOCIAL.md#req-soc-001) · [REQ-SOC-002](SOCIAL.md#req-soc-002) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F21 | [Home/Story detail/Author detail/Following list](<../../../medium/flows/Home/Story detail/Author detail/Following list/ANALYSIS.md>) | [REQ-SOC-001](SOCIAL.md#req-soc-001) · [REQ-SOC-002](SOCIAL.md#req-soc-002) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F22 | [Home/Story detail/Author detail/Muting an author](<../../../medium/flows/Home/Story detail/Author detail/Muting an author/ANALYSIS.md>) | [REQ-SOC-003](SOCIAL.md#req-soc-003) · [REQ-SOC-007](SOCIAL.md#req-soc-007) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F23 | [Home/Story detail/Author detail/Reporting an author](<../../../medium/flows/Home/Story detail/Author detail/Reporting an author/ANALYSIS.md>) | [REQ-SOC-003](SOCIAL.md#req-soc-003) · [REQ-SOC-007](SOCIAL.md#req-soc-007) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F24 | [Home/Story detail/Changing display](<../../../medium/flows/Home/Story detail/Changing display/ANALYSIS.md>) | [REQ-SET-001](SETTINGS_STATS.md#req-set-001) · [REQ-DISC-005](DISCOVERY.md#req-disc-005) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F25 | [Home/Story detail/Highlighting a phrase](<../../../medium/flows/Home/Story detail/Highlighting a phrase/ANALYSIS.md>) | [REQ-READ-003](READING.md#req-read-003) · [REQ-READ-004](READING.md#req-read-004) · [REQ-SOC-005](SOCIAL.md#req-soc-005) | 읽기 사진/구분선 경계 선택 및 정책 글 개인 선택 미지원 보존. |
| F26 | [Home/Story detail/Listening to a story](<../../../medium/flows/Home/Story detail/Listening to a story/ANALYSIS.md>) | [REQ-MEDIA-001](MEDIA.md#req-media-001) · [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) · [REQ-DISC-005](DISCOVERY.md#req-disc-005) | mock 타이머와 실제 음성 구분; 미니/확장 상태 일치. |
| F27 | [Home/Story detail/Listening to a story/Changing playback speed](<../../../medium/flows/Home/Story detail/Listening to a story/Changing playback speed/ANALYSIS.md>) | [REQ-MEDIA-001](MEDIA.md#req-media-001) · [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) · [REQ-DISC-005](DISCOVERY.md#req-disc-005) | 속도 전체 범위·음성 목록은 FE 보완, WPM 운영 산식 추정 금지. |
| F28 | [Home/Story detail/Listening to a story/Changing voice](<../../../medium/flows/Home/Story detail/Listening to a story/Changing voice/ANALYSIS.md>) | [REQ-MEDIA-001](MEDIA.md#req-media-001) · [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) · [REQ-DISC-005](DISCOVERY.md#req-disc-005) | AirPlay·재생 큐 미지원 경계 유지. |
| F29 | [Home/Story detail/Responding to a phrase](<../../../medium/flows/Home/Story detail/Responding to a phrase/ANALYSIS.md>) | [REQ-READ-003](READING.md#req-read-003) · [REQ-READ-004](READING.md#req-read-004) · [REQ-SOC-005](SOCIAL.md#req-soc-005) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F30 | [Home/Story detail/Responses](<../../../medium/flows/Home/Story detail/Responses/ANALYSIS.md>) | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) · [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F31 | [Home/Story detail/Responses/Commenting a story](<../../../medium/flows/Home/Story detail/Responses/Commenting a story/ANALYSIS.md>) | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) · [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 작성자 표시가 남는 삭제 자리와 타인 답글 보존. |
| F32 | [Home/Story detail/Responses/Commenting a story/Deleting a response](<../../../medium/flows/Home/Story detail/Responses/Commenting a story/Deleting a response/ANALYSIS.md>) | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) · [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 원칙 글 공통 기능 재사용; 개인 하이라이트로 확대하지 않음. |
| F33 | [Home/Story detail/Responses/Commenting a story/Editing a response](<../../../medium/flows/Home/Story detail/Responses/Commenting a story/Editing a response/ANALYSIS.md>) | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) · [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F34 | [Home/Story detail/Responses/Medium policy](<../../../medium/flows/Home/Story detail/Responses/Medium policy/ANALYSIS.md>) | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) · [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F35 | [Home/Story detail/Responses/Replying a response](<../../../medium/flows/Home/Story detail/Responses/Replying a response/ANALYSIS.md>) | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) · [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 댓글 반응 on/off와 글 박수 50회를 구분. |
| F36 | [Home/Story detail/Responses/Sorting responses](<../../../medium/flows/Home/Story detail/Responses/Sorting responses/ANALYSIS.md>) | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) · [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F37 | [Home/Story detail/Saving a story](<../../../medium/flows/Home/Story detail/Saving a story/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F38 | [Home/Story detail/Sending claps](<../../../medium/flows/Home/Story detail/Sending claps/ANALYSIS.md>) | [REQ-SOC-004](SOCIAL.md#req-soc-004) | 내 기여/총수 제공, 미수록 전체 독자 명단 생성 금지. |
| F39 | [Home/Story detail/Sharing a story](<../../../medium/flows/Home/Story detail/Sharing a story/ANALYSIS.md>) | [REQ-SHARE-001](SHARING.md#req-share-001) · [REQ-SHARE-002](SHARING.md#req-share-002) · [REQ-SHARE-003](SHARING.md#req-share-003) · [REQ-SHARE-004](SHARING.md#req-share-004) | 미리보기 URL·OS 전달·실제 공개 링크 구분. |
| F40 | [Home/Story detail/Sharing a story/Downloading an image](<../../../medium/flows/Home/Story detail/Sharing a story/Downloading an image/ANALYSIS.md>) | [REQ-SHARE-001](SHARING.md#req-share-001) · [REQ-SHARE-002](SHARING.md#req-share-002) · [REQ-SHARE-003](SHARING.md#req-share-003) · [REQ-SHARE-004](SHARING.md#req-share-004) | 이미지 저장과 Share via의 텍스트/URL 전달 구분. |
| F41 | [Library](<../../../medium/flows/Library/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F42 | [Library/Creating a list](<../../../medium/flows/Library/Creating a list/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F43 | [Library/Filtering digest](<../../../medium/flows/Library/Filtering digest/ANALYSIS.md>) | [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) · [REQ-NOTI-004](NOTIFICATIONS.md#req-noti-004) | 최근 10개 발행분, 10일이 아님. |
| F44 | [Library/Filtering digest/Digest settings](<../../../medium/flows/Library/Filtering digest/Digest settings/ANALYSIS.md>) | [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) · [REQ-NOTI-004](NOTIFICATIONS.md#req-noti-004) | Push/Email의 현재 내부 설정 연결 유지. |
| F45 | [Library/List detail/Adding a note](<../../../medium/flows/Library/List detail/Adding a note/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F46 | [Library/List detail](<../../../medium/flows/Library/List detail/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F47 | [Library/List detail/Deleting a list](<../../../medium/flows/Library/List detail/Deleting a list/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F48 | [Library/List detail/Downloading a list](<../../../medium/flows/Library/List detail/Downloading a list/ANALYSIS.md>) | [REQ-MEDIA-002](MEDIA.md#req-media-002) · [REQ-MEDIA-003](MEDIA.md#req-media-003) · [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) | 현재 메모리 사본과 실제 영속 오프라인 요구 구분. |
| F49 | [Library/List detail/Making a list private](<../../../medium/flows/Library/List detail/Making a list private/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F50 | [Library/List detail/Removing a story](<../../../medium/flows/Library/List detail/Removing a story/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 비공개/삭제 후 타인 저장 철회, 재공개 자동 복원 금지. |
| F51 | [Library/List detail/Reordering items](<../../../medium/flows/Library/List detail/Reordering items/ANALYSIS.md>) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F52 | [Logging in](<../../../medium/flows/Logging in/ANALYSIS.md>) | [REQ-AUTH-001](AUTH_ONBOARDING.md#req-auth-001) · [REQ-AUTH-002](AUTH_ONBOARDING.md#req-auth-002) · [REQ-AUTH-003](AUTH_ONBOARDING.md#req-auth-003) · [REQ-AUTH-004](AUTH_ONBOARDING.md#req-auth-004) · [REQ-AUTH-005](AUTH_ONBOARDING.md#req-auth-005) · [REQ-AUTH-006](AUTH_ONBOARDING.md#req-auth-006) | 제공자별 실제 인증은 후속 연동, mock 성공과 구분. |
| F53 | [Onboarding](<../../../medium/flows/Onboarding/ANALYSIS.md>) | [REQ-AUTH-001](AUTH_ONBOARDING.md#req-auth-001) · [REQ-AUTH-002](AUTH_ONBOARDING.md#req-auth-002) · [REQ-AUTH-003](AUTH_ONBOARDING.md#req-auth-003) · [REQ-AUTH-004](AUTH_ONBOARDING.md#req-auth-004) · [REQ-AUTH-005](AUTH_ONBOARDING.md#req-auth-005) · [REQ-AUTH-006](AUTH_ONBOARDING.md#req-auth-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F54 | [Onboarding/Subscribing to Medium](<../../../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>) | [REQ-MEM-001](MEMBERSHIP.md#req-mem-001) · [REQ-MEM-002](MEMBERSHIP.md#req-mem-002) · [REQ-MEM-003](MEMBERSHIP.md#req-mem-003) · [REQ-MEM-004](MEMBERSHIP.md#req-mem-004) · [REQ-MEM-005](MEMBERSHIP.md#req-mem-005) · [REQ-MEM-006](MEMBERSHIP.md#req-mem-006) · [REQ-MEM-007](MEMBERSHIP.md#req-mem-007) · [REQ-MEM-008](MEMBERSHIP.md#req-mem-008) · [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) · [REQ-MEM-010](MEMBERSHIP.md#req-mem-010) · [REQ-MEM-011](MEMBERSHIP.md#req-mem-011) · [REQ-MEM-012](MEMBERSHIP.md#req-mem-012) | 월간 원본 가격과 실제 상품·연간 가격·복원/갱신 계약 구분; 설명만 있는 혜택 유지. |
| F55 | [Profile](<../../../medium/flows/Profile/ANALYSIS.md>) | [REQ-SOC-001](SOCIAL.md#req-soc-001) | 프로필 Save/Cancel 및 50 코드 포인트 제한, 가입 이름 40 UTF-16과 구분. |
| F56 | [Profile/Editing profile information/Adding pronouns](<../../../medium/flows/Profile/Editing profile information/Adding pronouns/ANALYSIS.md>) | [REQ-SOC-001](SOCIAL.md#req-soc-001) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F57 | [Profile/Editing profile information](<../../../medium/flows/Profile/Editing profile information/ANALYSIS.md>) | [REQ-SOC-001](SOCIAL.md#req-soc-001) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F58 | [Profile/Settings](<../../../medium/flows/Profile/Settings/ANALYSIS.md>) | [REQ-SET-002](SETTINGS_STATS.md#req-set-002) · [REQ-SET-003](SETTINGS_STATS.md#req-set-003) · [REQ-SET-004](SETTINGS_STATS.md#req-set-004) · [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) · [REQ-NOTI-003](NOTIFICATIONS.md#req-noti-003) | 계정 표시·Facebook mock·허용 외부 목적지 구분. |
| F59 | [Profile/Settings/Changing notification settings](<../../../medium/flows/Profile/Settings/Changing notification settings/ANALYSIS.md>) | [REQ-SET-002](SETTINGS_STATS.md#req-set-002) · [REQ-SET-003](SETTINGS_STATS.md#req-set-003) · [REQ-SET-004](SETTINGS_STATS.md#req-set-004) · [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) · [REQ-NOTI-003](NOTIFICATIONS.md#req-noti-003) | More controls 하위 동작은 현재 FE 보완; 삭제/초기화 기능 추가 없음. |
| F60 | [Profile/Settings/Custom app icon](<../../../medium/flows/Profile/Settings/Custom app icon/ANALYSIS.md>) | [REQ-MEDIA-004](MEDIA.md#req-media-004) · [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) | Friend 자격과 설치 단위 실제 아이콘 적용 구분. |
| F61 | [Profile/Settings/Logging out](<../../../medium/flows/Profile/Settings/Logging out/ANALYSIS.md>) | [REQ-AUTH-001](AUTH_ONBOARDING.md#req-auth-001) · [REQ-AUTH-002](AUTH_ONBOARDING.md#req-auth-002) · [REQ-AUTH-003](AUTH_ONBOARDING.md#req-auth-003) · [REQ-AUTH-004](AUTH_ONBOARDING.md#req-auth-004) · [REQ-AUTH-005](AUTH_ONBOARDING.md#req-auth-005) · [REQ-AUTH-006](AUTH_ONBOARDING.md#req-auth-006) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F62 | [Profile/Settings/Switching to dark mode](<../../../medium/flows/Profile/Settings/Switching to dark mode/ANALYSIS.md>) | [REQ-SET-001](SETTINGS_STATS.md#req-set-001) | 기존 사용자 행동·취소/복귀·소유권을 명세에 연결. 미수록 동작은 추가하지 않음. |
| F63 | [Profile/Story stats](<../../../medium/flows/Profile/Story stats/ANALYSIS.md>) | [REQ-STATS-001](SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](SETTINGS_STATS.md#req-stats-002) | 현재 UTC·정렬·0/미집계 표시 유지, 실제 집계 정의는 T05. |

<a id="fe-features"></a>

## 현재 FE 27개 기능 영역

| 영역 | 기능 명세 | 역할/경계 |
| --- | --- | --- |
| [app-icon](../../../FE/src/features/app-icon/) | [REQ-MEDIA-004](MEDIA.md#req-media-004) · [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [article](../../../FE/src/features/article/) | [REQ-READ-001](READING.md#req-read-001) · [REQ-READ-002](READING.md#req-read-002) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [auth](../../../FE/src/features/auth/) | [REQ-AUTH-001](AUTH_ONBOARDING.md#req-auth-001) · [REQ-AUTH-002](AUTH_ONBOARDING.md#req-auth-002) · [REQ-AUTH-003](AUTH_ONBOARDING.md#req-auth-003) · [REQ-AUTH-004](AUTH_ONBOARDING.md#req-auth-004) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [bookmarks](../../../FE/src/features/bookmarks/) | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) · [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [community](../../../FE/src/features/community/) | [REQ-SOC-001](SOCIAL.md#req-soc-001) · [REQ-SOC-002](SOCIAL.md#req-soc-002) · [REQ-SOC-003](SOCIAL.md#req-soc-003) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [digest](../../../FE/src/features/digest/) | [REQ-NOTI-004](NOTIFICATIONS.md#req-noti-004) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [downloads](../../../FE/src/features/downloads/) | [REQ-MEDIA-002](MEDIA.md#req-media-002) · [REQ-MEDIA-003](MEDIA.md#req-media-003) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [editor](../../../FE/src/features/editor/) | [REQ-WRITE-001](WRITING.md#req-write-001) · [REQ-WRITE-002](WRITING.md#req-write-002) · [REQ-WRITE-003](WRITING.md#req-write-003) · [REQ-WRITE-004](WRITING.md#req-write-004) · [REQ-WRITE-005](WRITING.md#req-write-005) · [REQ-WRITE-006](WRITING.md#req-write-006) · [REQ-WRITE-007](WRITING.md#req-write-007) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [feed](../../../FE/src/features/feed/) | [REQ-DISC-001](DISCOVERY.md#req-disc-001) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [highlights](../../../FE/src/features/highlights/) | [REQ-READ-003](READING.md#req-read-003) · [REQ-READ-004](READING.md#req-read-004) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [likes](../../../FE/src/features/likes/) | [REQ-SOC-004](SOCIAL.md#req-soc-004) | 기존 잔존 코드. 현재 공통 글/목록 반응 계약은 reactions이며 별도 단일 like 기능으로 추가하지 않음. |
| [listening](../../../FE/src/features/listening/) | [REQ-MEDIA-001](MEDIA.md#req-media-001) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [membership](../../../FE/src/features/membership/) | [REQ-MEM-001](MEMBERSHIP.md#req-mem-001) · [REQ-MEM-002](MEMBERSHIP.md#req-mem-002) · [REQ-MEM-003](MEMBERSHIP.md#req-mem-003) · [REQ-MEM-004](MEMBERSHIP.md#req-mem-004) · [REQ-MEM-005](MEMBERSHIP.md#req-mem-005) · [REQ-MEM-006](MEMBERSHIP.md#req-mem-006) · [REQ-MEM-007](MEMBERSHIP.md#req-mem-007) · [REQ-MEM-008](MEMBERSHIP.md#req-mem-008) · [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) · [REQ-MEM-010](MEMBERSHIP.md#req-mem-010) · [REQ-MEM-011](MEMBERSHIP.md#req-mem-011) · [REQ-MEM-012](MEMBERSHIP.md#req-mem-012) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [moderation](../../../FE/src/features/moderation/) | [REQ-SOC-003](SOCIAL.md#req-soc-003) · [REQ-SOC-007](SOCIAL.md#req-soc-007) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [notifications](../../../FE/src/features/notifications/) | [REQ-NOTI-001](NOTIFICATIONS.md#req-noti-001) · [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) · [REQ-NOTI-003](NOTIFICATIONS.md#req-noti-003) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [onboarding](../../../FE/src/features/onboarding/) | [REQ-AUTH-005](AUTH_ONBOARDING.md#req-auth-005) · [REQ-AUTH-006](AUTH_ONBOARDING.md#req-auth-006) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [profile](../../../FE/src/features/profile/) | [REQ-SOC-001](SOCIAL.md#req-soc-001) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [public-lists](../../../FE/src/features/public-lists/) | [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-LIST-006](LIBRARY.md#req-list-006) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [reactions](../../../FE/src/features/reactions/) | [REQ-SOC-004](SOCIAL.md#req-soc-004) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [reading-history](../../../FE/src/features/reading-history/) | [REQ-READ-005](READING.md#req-read-005) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [recommendations](../../../FE/src/features/recommendations/) | [REQ-DISC-004](DISCOVERY.md#req-disc-004) · [REQ-DISC-005](DISCOVERY.md#req-disc-005) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [responses](../../../FE/src/features/responses/) | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) · [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [search](../../../FE/src/features/search/) | [REQ-DISC-002](DISCOVERY.md#req-disc-002) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [settings](../../../FE/src/features/settings/) | [REQ-SET-001](SETTINGS_STATS.md#req-set-001) · [REQ-SET-002](SETTINGS_STATS.md#req-set-002) · [REQ-SET-003](SETTINGS_STATS.md#req-set-003) · [REQ-SET-004](SETTINGS_STATS.md#req-set-004) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [sharing](../../../FE/src/features/sharing/) | [REQ-SHARE-001](SHARING.md#req-share-001) · [REQ-SHARE-002](SHARING.md#req-share-002) · [REQ-SHARE-003](SHARING.md#req-share-003) · [REQ-SHARE-004](SHARING.md#req-share-004) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [story-stats](../../../FE/src/features/story-stats/) | [REQ-STATS-001](SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](SETTINGS_STATS.md#req-stats-002) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |
| [topics](../../../FE/src/features/topics/) | [REQ-DISC-003](DISCOVERY.md#req-disc-003) | 해당 화면·상태 저장소·source·검증/권한을 명세 근거로 사용. |

앱 조합·탐색은 [navigation](../../../FE/src/app/navigation/)과 [공통 탐색](COMMON.md#navigation-state), 공통 UI/플랫폼 어댑터는 NFR-004~006에 연결한다. 기존 Web은 [별도 명세](WEB.md)이며 FE 27개 수에 포함하지 않는다.

<a id="control-coverage"></a>

## 기존 C01~C72 조작 범위 역대조

C 분류는 [기존 comparisonBaseline](../../../TODO/MEDIUM_PARITY/comparisonBaseline.json)을 보존하는 추적 단위다. 제목에 등장한 원본 메뉴가 모두 현재 지원된다는 뜻이 아니며 아래 경계를 우선한다.

| ID | 기존 조작 범위 | 연결 명세 | 판정 경계 |
| --- | --- | --- | --- |
| C01 | 공통: 글꼴·본문 serif·아이콘·토큰·좌표·행간·줄바꿈·이미지 crop | [NFR-006](COMMON.md#nfr-006) | 기존 시각 판정 보존; 픽셀 재검사 제외. |
| C02 | 공통: Light/Dark/System·OS 추종·시트/입력/카드 테마 | [REQ-SET-001](SETTINGS_STATS.md#req-set-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C03 | 공통: 48×48 터치·큰 글자·Safe Area·키보드·VoiceOver/TalkBack | [NFR-006](COMMON.md#nfr-006) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C04 | 홈: For you/Following/Featured·+·알림·Write·하단 탭 | [REQ-DISC-001](DISCOVERY.md#req-disc-001) · [REQ-AUTH-003](AUTH_ONBOARDING.md#req-auth-003) · [REQ-NOTI-001](NOTIFICATIONS.md#req-noti-001) · [REQ-WRITE-001](WRITING.md#req-write-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C05 | 홈: For you 카드 −·더보기·Show less·관심사 편집 | [REQ-DISC-004](DISCOVERY.md#req-disc-004) · [REQ-DISC-005](DISCOVERY.md#req-disc-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C06 | 탐색: 토픽 가로 이동·Trending·Staff Picks·Recommended for you·Who to follow | [REQ-DISC-001](DISCOVERY.md#req-disc-001) · [REQ-DISC-003](DISCOVERY.md#req-disc-003) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C07 | 검색: 검색어·clear·취소·Stories/People/Publications/Topics/Lists·결과 이동 | [REQ-DISC-002](DISCOVERY.md#req-disc-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C08 | 토픽: Follow/Following·토픽 공유·큐레이션 미리보기·publication 관계 | [REQ-DISC-003](DISCOVERY.md#req-disc-003) · [REQ-SOC-002](SOCIAL.md#req-soc-002) · [REQ-SHARE-001](SHARING.md#req-share-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C09 | 기사: 원문/읽기 도구·유료 배지·관련 글·작성자·토픽·반응 영역 | [REQ-READ-001](READING.md#req-read-001) · [REQ-READ-002](READING.md#req-read-002) · [REQ-MEM-012](MEMBERSHIP.md#req-mem-012) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C10 | 기사: 누적 claps·내 기여·피드백 수·다른 카드 수 동기화·Undo claps·박수 사용자 목록 | [REQ-SOC-004](SOCIAL.md#req-soc-004) | Claps 총수/내 기여; 미수록 전체 명단 제외. |
| C11 | 기사: Viewed·읽은 제목 색·읽기 이력 발생 | [REQ-READ-005](READING.md#req-read-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C12 | 기사 메뉴: Show less / Display / Follow / Mute / Report story | [REQ-DISC-005](DISCOVERY.md#req-disc-005) · [REQ-SET-001](SETTINGS_STATS.md#req-set-001) · [REQ-SOC-002](SOCIAL.md#req-soc-002) · [REQ-SOC-003](SOCIAL.md#req-soc-003) · [REQ-SOC-007](SOCIAL.md#req-soc-007) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C13 | 읽기 설정: Font size 100%/120%·Font·Theme·Show highlights | [REQ-SET-001](SETTINGS_STATS.md#req-set-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C14 | 응답: Responses 열기·수/목록·Most relevant/Most recent·policy | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-006](SOCIAL.md#req-soc-006) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C15 | 응답: 작성·수정·삭제 확인·Cancel/Save/Publish·실패 입력 유지 | [REQ-SOC-005](SOCIAL.md#req-soc-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C16 | 응답: 부모 댓글·답글 작성·Hide replies·See more replies | [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SOC-009](SOCIAL.md#req-soc-009) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C17 | 응답: 댓글/답글 claps·Read more·작성자 메뉴 | [REQ-SOC-008](SOCIAL.md#req-soc-008) · [REQ-SOC-009](SOCIAL.md#req-soc-009) · [REQ-SOC-007](SOCIAL.md#req-soc-007) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C18 | 응답 관리: 이야기 작성자의 응답 숨김·토론 종료·권한/확인 | [REQ-SOC-006](SOCIAL.md#req-soc-006) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C19 | 선택: 문구 선택 핸들·Highlight/Respond/Share/더보기 | [REQ-READ-003](READING.md#req-read-003) · [REQ-READ-004](READING.md#req-read-004) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C20 | 선택: highlight 저장/해제·타인 표시·Library Highlights·인용 응답 | [REQ-READ-003](READING.md#req-read-003) · [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SET-001](SETTINGS_STATS.md#req-set-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C21 | 작성자: Stories/Lists/About·고정 이야기·Member/Friend 정보·웹사이트 | [REQ-SOC-001](SOCIAL.md#req-soc-001) | 고정 글은 표시, 관리 명령 아님. |
| C22 | 작성자: Follow/Following/Unfollow·팔로워/Following list·이메일 수신 | [REQ-SOC-002](SOCIAL.md#req-soc-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C23 | 작성자 메뉴: Share author / Mute / Block / Report / Cancel | [REQ-SHARE-001](SHARING.md#req-share-001) · [REQ-SOC-003](SOCIAL.md#req-soc-003) · [REQ-SOC-007](SOCIAL.md#req-soc-007) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C24 | 신고: 작가/기사 대상·이유·추가 설명·Also block·정책/권리 링크·Report this item·Blocked users | [REQ-SOC-007](SOCIAL.md#req-soc-007) · [REQ-SOC-003](SOCIAL.md#req-soc-003) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C25 | 추천: Following/Reading history/Muted/Suggestions·See all/See more | [REQ-DISC-004](DISCOVERY.md#req-disc-004) · [REQ-READ-005](READING.md#req-read-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C26 | 추천: All/Writers/Publications/Topics·follow·mute 해제 | [REQ-DISC-004](DISCOVERY.md#req-disc-004) · [REQ-SOC-002](SOCIAL.md#req-soc-002) · [REQ-SOC-003](SOCIAL.md#req-soc-003) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C27 | 이력: 개별 기록 제거·Clear history·확인/취소·Library 이력 진입 | [REQ-READ-005](READING.md#req-read-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C28 | 저장: Save to·여러 목록·선택 초안·Done·새 목록 생성 | [REQ-LIST-001](LIBRARY.md#req-list-001) · [REQ-LIST-002](LIBRARY.md#req-list-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C29 | 공개 목록: 전체 목록 Save/해제·저장 수·Saved lists·소유자/방문자 | [REQ-LIST-005](LIBRARY.md#req-list-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C30 | 공개 목록: 목록 claps·목록 responses·소유자 Follow·Share·Undo claps·박수 사용자 목록 | [REQ-LIST-006](LIBRARY.md#req-list-006) · [REQ-SOC-004](SOCIAL.md#req-soc-004) · [REQ-SOC-005](SOCIAL.md#req-soc-005) · [REQ-SHARE-001](SHARING.md#req-share-001) | 목록 박수의 미수록 전체 명단 제외. |
| C31 | 내 목록: 목록 제목/설명 편집·읽기 목록·새 목록·행별 더보기 | [REQ-LIST-002](LIBRARY.md#req-list-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C32 | 내 목록: Add/Edit note·취소/저장·빈값 Done·기존 메모 지우기·공개 범위 | [REQ-LIST-003](LIBRARY.md#req-list-003) · [REQ-LIST-005](LIBRARY.md#req-list-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C33 | 내 목록: Reorder·드래그·Cancel/Done·확정 순서 | [REQ-LIST-003](LIBRARY.md#req-list-003) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C34 | 내 목록: Make private 확인·타인 저장 목록 경고·잠금·공유 아이콘 | [REQ-LIST-005](LIBRARY.md#req-list-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C35 | 내 목록: Remove story·Undo·Delete list·확인/취소 | [REQ-LIST-004](LIBRARY.md#req-list-004) · [REQ-LIST-002](LIBRARY.md#req-list-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C36 | 다운로드: Download list·진행/완료·개별 기사 상태·취소/제거/실패 | [REQ-MEDIA-002](MEDIA.md#req-media-002) · [REQ-MEDIA-003](MEDIA.md#req-media-003) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C37 | Library: Your lists/Saved lists/Highlights/Reading history·Digest | [REQ-LIST-005](LIBRARY.md#req-list-005) · [REQ-READ-003](READING.md#req-read-003) · [REQ-READ-005](READING.md#req-read-005) · [REQ-NOTI-004](NOTIFICATIONS.md#req-noti-004) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C38 | Digest: 날짜 선택/Done·해당 이야기·last 10 digests | [REQ-NOTI-004](NOTIFICATIONS.md#req-noti-004) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C39 | Digest: Daily 빈도·Push chevron·Email 외부 링크·설정 복귀 | [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) · [REQ-NOTI-004](NOTIFICATIONS.md#req-noti-004) | 현재 FE 내부 설정 연결. |
| C40 | 편집기: 제목/본문·서식 툴바·헤더/강조/링크/인용/목록/구분선/코드 | [REQ-WRITE-001](WRITING.md#req-write-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C41 | 편집기: 이미지 메뉴·Camera/Library·Unsplash 검색/로딩/선택·삭제 X | [REQ-WRITE-002](WRITING.md#req-write-002) · [REQ-WRITE-003](WRITING.md#req-write-003) | 사진 삽입/삭제와 편집 Undo·사진 경계 선택을 함께 대조. |
| C42 | 편집기: Drafts 메뉴·초안 목록/재개·자동 저장/실패 | [REQ-WRITE-004](WRITING.md#req-write-004) | 목록 직접 초안 삭제 없음. |
| C43 | 편집기: @ 검색·핸들/아바타·동명이인·선택/삭제·멘션 대상 | [REQ-WRITE-003](WRITING.md#req-write-003) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C44 | 발행: 토픽 검색·최대 5개·chip 제거·검색 X·완료 | [REQ-WRITE-005](WRITING.md#req-write-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C45 | 발행: 미리보기 Edit/Topics/Publication/Unlisted/Publish now·내 Stories | [REQ-WRITE-005](WRITING.md#req-write-005) · [REQ-WRITE-006](WRITING.md#req-write-006) · [REQ-WRITE-007](WRITING.md#req-write-007) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C46 | 인증: 가입 제공자 4개·로그인 X 포함 5개·intro/로그인 전환 | [REQ-AUTH-001](AUTH_ONBOARDING.md#req-auth-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C47 | 인증: 이메일·이름·6자리 코드·재전송·활성 상태·닫기/뒤로 | [REQ-AUTH-002](AUTH_ONBOARDING.md#req-auth-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C48 | 인증: 세션 복구·mock A/B·로그아웃 확인→intro·계정 데이터 정리 | [REQ-AUTH-004](AUTH_ONBOARDING.md#req-auth-004) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C49 | 온보딩: 관심사 최소 3개·Continue·Follow/Finish·재진입 | [REQ-AUTH-005](AUTH_ONBOARDING.md#req-auth-005) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C50 | 온보딩: 알림 Enable/Skip·새 경험 안내·멤버십 제안 | [REQ-AUTH-006](AUTH_ONBOARDING.md#req-auth-006) · [REQ-MEM-001](MEMBERSHIP.md#req-mem-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C51 | 프로필: 사진 Camera/Library·부모 Save·이름·short bio·50/160 표시 | [REQ-SOC-001](SOCIAL.md#req-soc-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C52 | 프로필: pronouns 최대 4개·검색/선택·Done→부모 Save/Cancel | [REQ-SOC-001](SOCIAL.md#req-soc-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C53 | 프로필: About 데스크톱 안내·내 Stories/Public 필터·Lists·팔로우 진입 | [REQ-SOC-001](SOCIAL.md#req-soc-001) | 현재 About 소개 편집 연결 유지; 데스크톱 문구만으로 새 기능 추가 없음. |
| C54 | 통계: Monthly/Lifetime·날짜/월·Views/Reads·그래프·Stories·Latest | [REQ-STATS-001](SETTINGS_STATS.md#req-stats-001) · [REQ-STATS-002](SETTINGS_STATS.md#req-stats-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C55 | 알림: 유형별 목록·팔로우 버튼·작가/기사/목록/응답 대상·복귀 | [REQ-NOTI-001](NOTIFICATIONS.md#req-noti-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C56 | 알림 설정: Digest/Top stories/Editors/Featured/Applause/Saves 토글 | [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C57 | 알림 설정: Tailored for you·새 글/박수/highlight/응답/mentions·Email | [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) · [REQ-NOTI-003](NOTIFICATIONS.md#req-noti-003) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C58 | 오디오: Listen 로딩·미니/확장·play/pause/close·시간·10초/30초 이동 | [REQ-MEDIA-001](MEDIA.md#req-media-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C59 | 오디오: 속도 1→2.5·WPM·선택 확인/취소·이전/다음 상태 | [REQ-MEDIA-001](MEDIA.md#req-media-001) | FE 속도 범위 보완; WPM/이전·다음 원본 미확인 동작 추정 금지. |
| C60 | 오디오: Emma→Hans·음성 언어/메타데이터·검색·선택 | [REQ-MEDIA-001](MEDIA.md#req-media-001) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C61 | 오디오 메뉴: AirPlay/Select voice/View story/Show less/Mute/Report·Share | [REQ-MEDIA-001](MEDIA.md#req-media-001) · [REQ-DISC-005](DISCOVERY.md#req-disc-005) · [REQ-SOC-003](SOCIAL.md#req-soc-003) · [REQ-SOC-007](SOCIAL.md#req-soc-007) · [REQ-SHARE-001](SHARING.md#req-share-001) | AirPlay/큐 미지원 유지. |
| C62 | 공유: 기사 카드·스타일 페이지 점·Copy link 토스트·Friend link | [REQ-SHARE-001](SHARING.md#req-share-001) · [REQ-SHARE-002](SHARING.md#req-share-002) · [REQ-SHARE-004](SHARING.md#req-share-004) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C63 | 공유: Share via OS sheet·Save image·앨범 권한/실패/취소 | [REQ-SHARE-004](SHARING.md#req-share-004) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C64 | 공유: 인용·작성자·토픽·공개/내 목록의 대상별 공유 | [REQ-SHARE-001](SHARING.md#req-share-001) · [REQ-SHARE-003](SHARING.md#req-share-003) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C65 | 멤버십: Member/Friend·월간/연간·가격/혜택·loading/success/Welcome | [REQ-MEM-001](MEMBERSHIP.md#req-mem-001) · [REQ-MEM-002](MEMBERSHIP.md#req-mem-002) · [REQ-MEM-003](MEMBERSHIP.md#req-mem-003) · [REQ-MEM-004](MEMBERSHIP.md#req-mem-004) · [REQ-MEM-005](MEMBERSHIP.md#req-mem-005) · [REQ-MEM-006](MEMBERSHIP.md#req-mem-006) · [REQ-MEM-007](MEMBERSHIP.md#req-mem-007) · [REQ-MEM-008](MEMBERSHIP.md#req-mem-008) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C66 | 멤버십: 구독 상태·오디오/오프라인 혜택·Friend link/아이콘 자격·기사 paywall 진입 | [REQ-MEM-009](MEMBERSHIP.md#req-mem-009) · [REQ-MEM-010](MEMBERSHIP.md#req-mem-010) · [REQ-MEM-011](MEMBERSHIP.md#req-mem-011) · [REQ-MEM-012](MEMBERSHIP.md#req-mem-012) · [REQ-SHARE-002](SHARING.md#req-share-002) · [REQ-MEDIA-004](MEDIA.md#req-media-004) | 현재 읽기 경계 유지, 새 차단 UI/무료 횟수 금지. |
| C67 | 설정: Account/Membership & payment/Email/Facebook 연결 | [REQ-SET-002](SETTINGS_STATS.md#req-set-002) · [REQ-MEM-001](MEMBERSHIP.md#req-mem-001) · [REQ-NOTI-002](NOTIFICATIONS.md#req-noti-002) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C68 | 설정: Help/Terms/Privacy/Rate/More controls·외부 링크·복귀 | [REQ-SET-003](SETTINGS_STATS.md#req-set-003) · [REQ-SET-004](SETTINGS_STATS.md#req-set-004) | More controls 하위는 FE 보완. |
| C69 | 앱 아이콘: Wordmark/Founders black·white/Friend/Throwback 2012·2015·2017 | [REQ-MEDIA-004](MEDIA.md#req-media-004) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C70 | 통합: 모든 진입·소유권·수/선택 동기화·실패/재시도·A→B→A | [NFR-001](COMMON.md#nfr-001) · [NFR-002](COMMON.md#nfr-002) · [NFR-003](COMMON.md#nfr-003) · [NFR-004](COMMON.md#nfr-004) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C71 | 플랫폼: native 선택/사진/클립보드/공유/저장/알림/아이콘/오디오 | [NFR-005](COMMON.md#nfr-005) · [NFR-006](COMMON.md#nfr-006) | 현재 요구사항·FE의 동작/지원 범위를 적용. |
| C72 | 최종: 63흐름·273단계 연결·200고유 시각 비교·계약 인계 | [NFR-009](COMMON.md#nfr-009) | 기존 273단계/200시각 이력 연결만 유지; 이번 전수 이미지 재검사 아님. |

## 역대조 방법

요구 ID의 존재 여부뿐 아니라 검증 단위·기본값·저장 시점·순서·삭제/공개 철회·권한 변경·실패/재시도 조건을 대조했다. 원본 자료만으로 알 수 없는 서버/공급자 조건은 [T01~T09](COMMON.md#design-handoff)로 연결한다. 상세 검토 결과와 발견·보완 사항은 TODO 체크리스트에 한 번만 기록한다.
