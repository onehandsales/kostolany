# 전체 기능 명세 작성·검토 체크리스트

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../AGENT/PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

기준일: 2026-12-05 · 대조 HEAD: `24cd7c2` · 상태: 작성 80/80 · 문서 검토 80/80 — 기존 계약 유지 78개·통계 보완 2개, 실제 연동 별도

[요구사항](../AGENT/DESIGN/REQUIREMENTS.md)의 기능 71개·공통 품질 9개를 대상으로 [기능 명세 색인](../AGENT/DESIGN/FUNCTIONAL_SPEC.md)을 작성한다. 시작 시 존재하던 AGENT·TODO 6개 미커밋 문서 변경은 보존한다. 작성·검토 체크는 문서에 한정하며 제품 구현·실제 외부 연동 성공을 뜻하지 않는다.

2026-12-05 재검토에서 기존 80개 검토 체크를 모두 다시 열었고, 최신 통계 정의가 미반영된 STATS-001/002는 작성 체크도 다시 열었다. 아래 양방향 대조·보완·별도 검토 후 문서 범위의 80개 체크를 다시 완료했다. 이전 기록은 당시 판정으로 보존하며 기술 계약·공급자/실행 잔여는 완료로 옮기지 않았다.

## 체크 기준과 재개 방법

- 작성: 해당 ID의 진입·권한, 입력/검증, 처리/상태, 성공·실패·취소·복귀·재진입·재시도, 소유권/저장/삭제, 다른 기능 영향, 수용 기준과 근거를 명세했다.
- 검토: 요구사항에서 명세로, 현재 코드·보관 원본에서 명세로 역대조하고 기능 간 조건과 원본 미수록/후속 기술 결정을 확인했다. 검토 근거는 아래 기록에 연결한다.
- 문서·코드·원본 기준이 바뀌면 영향받은 행의 검토를 `[ ]`로 되돌리고 사유·재검토 범위를 적는다. 아직 명세에 반영하지 못한 변경이면 작성 체크도 다시 연다.
- 미완료 행부터 이어서 작업한다. 기술 인계 항목은 문서 누락과 구분하며, 제품 동작을 정할 수 없는 항목은 해결 전 검토 완료로 표시하지 않는다.
- 상세 DB/API 설계·코드 변경·앱 실행·실제 결제/발송 검증·커밋은 이번 작업에 포함하지 않는다.

<a id="requirement-checklist"></a>

## 요구사항별 진행

| 요구 ID | 기능 | 명세 | 작성 | 검토 | 누락·모순·남은 작업 |
| --- | --- | --- | --- | --- | --- |
| REQ-AUTH-001 | 현재 가입·로그인 수단과 선택 흐름을 유지해 실제 인증으로 연결한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-001) | [x] | [x] | [대조 근거](#review-auth) · 상세 계약 T01 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-AUTH-002 | 이메일 입력·6자리 코드 확인·재전송·만료·재시도를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-002) | [x] | [x] | [대조 근거](#review-auth) · 상세 계약 T01 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-AUTH-003 | 로그인 유도 후 원래 행동의 맥락으로 복귀한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-003) | [x] | [x] | [대조 근거](#review-auth) · 상세 계약 T01 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-AUTH-004 | 로그아웃·계정 전환·세션 복원에서 개인 상태를 분리한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004) | [x] | [x] | [대조 근거](#review-auth) · 상세 계약 T01 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-AUTH-005 | 관심사·추천 대상 선택과 온보딩 진행을 저장·재개한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) | [x] | [x] | [대조 근거](#review-auth) · 상세 계약 T01 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-AUTH-006 | 온보딩 알림 선택과 실제 OS 권한을 분리한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-006) | [x] | [x] | [대조 근거](#review-auth) · 상세 계약 T01 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-001 | 온보딩·설정·혜택 제한 지점에서 같은 멤버십 선택으로 연결한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-001) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-002 | Member/Friend와 월간/연간 선택, 가격·혜택 안내를 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-002) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-003 | 실제 구매에서는 조회한 상품·주기·통화·가격과 구매 대상을 일치시킨다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-003) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-004 | 선택→처리 중→성공 확인→환영→읽기/원래 화면 복귀를 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-004) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-005 | 구매 오류·닫기·취소·계정 전환을 처리한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-005) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-006 | 구매 응답과 확정된 계정별 구독 기록이 일치한 뒤 성공을 표시한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-006) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-007 | 같은 구매의 중복 처리와 오래된 결과의 덮어쓰기를 막는다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-008 | 현재 플랜 표시와 변경 제한을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-008) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-009 | 구독 혜택을 로그인·현재 세션·확정 등급으로 검증한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-010 | 재로그인·앱 재실행·구매 복원에서 확정 구독을 다시 조회한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-011 | 갱신·해지·만료·취소/환불 등 실제 구독 결과와 혜택 상태를 동기화한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-011) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEM-012 | 혜택 설명과 실제 구현 범위를 구분한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-012) | [x] | [x] | [대조 근거](#review-membership) · 상세 계약 T03·T06·T07 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-DISC-001 | Home의 For you·Following·Featured와 글 이동을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001) | [x] | [x] | [대조 근거](#review-discovery) · 상세 계약 T05 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-DISC-002 | Stories·People·Publications·Topics·Lists 검색을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002) | [x] | [x] | [대조 근거](#review-discovery) · 상세 계약 T05 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-DISC-003 | Explore 추천·토픽·Publication 상세, 관련 글·큐레이션 목록과 관계 조작을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) | [x] | [x] | [대조 근거](#review-discovery) · 상세 계약 T05 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-DISC-004 | 추천 조정·대상 필터·관심/관계 변경을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) | [x] | [x] | [대조 근거](#review-discovery) · 상세 계약 T05 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-DISC-005 | Show less like this의 글 숨김과 Undo를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005) | [x] | [x] | [대조 근거](#review-discovery) · 상세 계약 T05 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-READ-001 | 현재 읽기 화면의 제목·작성자·발행 정보·본문·사진·회원 전용 표시와 관련 행동을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-001) | [x] | [x] | [대조 근거](#review-reading) · 상세 계약 T02·T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-READ-002 | 현재 예시 콘텐츠의 사실/해석·설명 수준 선택과 기본 읽기 수준을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-002) | [x] | [x] | [대조 근거](#review-reading) · 상세 계약 T02·T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-READ-003 | 구절 선택·개인 하이라이트 저장/해제·목록 재진입을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-003) | [x] | [x] | [대조 근거](#review-reading) · 상세 계약 T02·T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-READ-004 | 구절 복사·인용 댓글·공유를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-004) | [x] | [x] | [대조 근거](#review-reading) · 상세 계약 T02·T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-READ-005 | 읽기 기록·개별 삭제·전체 삭제·삭제 전 확인/취소를 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-005) | [x] | [x] | [대조 근거](#review-reading) · 상세 계약 T02·T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WRITE-001 | 제목·본문·블록과 인라인 서식을 편집·저장한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-001) | [x] | [x] | [대조 근거](#review-writing) · 상세 계약 T02 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WRITE-002 | Undo/Redo와 작성기의 사진 경계 선택을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-002) | [x] | [x] | [대조 근거](#review-writing) · 상세 계약 T02 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WRITE-003 | 카메라·기기 사진·Unsplash 검색 경로의 사진 삽입과 사용자 멘션을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-003) | [x] | [x] | [대조 근거](#review-writing) · 상세 계약 T02 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WRITE-004 | 초안을 자동 저장·목록 조회·재개하고 이탈 시 저장 결과를 확인한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-004) | [x] | [x] | [대조 근거](#review-writing) · 상세 계약 T02 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WRITE-005 | 발행 전 입력·0~5개 토픽·Publication·Public/Unlisted 선택을 검증한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-005) | [x] | [x] | [대조 근거](#review-writing) · 상세 계약 T02 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WRITE-006 | 작성자의 발행 결과를 내 글·프로필·읽기·통계에 연결한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-006) | [x] | [x] | [대조 근거](#review-writing) · 상세 계약 T02 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WRITE-007 | 발행 후 초안 종결과 공개 탐색을 일관되게 처리한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-007) | [x] | [x] | [대조 근거](#review-writing) · 상세 계약 T02 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-LIST-001 | 글을 하나 이상의 목록에 저장·해제한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) | [x] | [x] | [대조 근거](#review-library) · 상세 계약 T04·T06 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-LIST-002 | 목록 생성·이름/설명 편집·삭제를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) | [x] | [x] | [대조 근거](#review-library) · 상세 계약 T04·T06 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-LIST-003 | 목록 항목의 메모·순서 변경과 저장/취소를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-003) | [x] | [x] | [대조 근거](#review-library) · 상세 계약 T04·T06 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-LIST-004 | 항목 제거와 해당 제거의 Undo를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-004) | [x] | [x] | [대조 근거](#review-library) · 상세 계약 T04·T06 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-LIST-005 | 일반 목록의 공개/비공개와 타인 공개 목록 읽기·저장을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) | [x] | [x] | [대조 근거](#review-library) · 상세 계약 T04·T06 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-LIST-006 | 소유자 관리와 방문자 반응·댓글·공유 권한을 분리한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-006) | [x] | [x] | [대조 근거](#review-library) · 상세 계약 T04·T06 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-001 | 내 프로필 편집과 작가 상세·글·관계 목록을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-002 | 작가·Publication·토픽의 팔로우/해제와 작가 이메일 구독을 구분한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-003 | 작가/Publication 음소거·해제와 작가 차단·해제·차단 목록을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-004 | 글·목록 박수와 총수/내 기여 조회·기여 취소를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-004) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-005 | 글·목록 댓글·답글 작성, 정렬, 본인 편집·삭제를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-006 | 토론 소유자의 개별 숨김/해제·숨긴 응답 조회·토론 종료/재개·전체 숨김과 이용 원칙 안내를 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-007 | 글·작가·목록·응답의 신고 사유 선택·제출·취소와 선택적 차단을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-008 | 댓글·답글 자체의 박수 반응과 취소를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-008) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SOC-009 | 긴 댓글 펼치기/접기와 답글 표시/접기·추가 표시를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) | [x] | [x] | [대조 근거](#review-social) · 상세 계약 T04 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SHARE-001 | 글·발행 글·작가·Publication·토픽·공개 목록·구절을 공유한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-001) | [x] | [x] | [대조 근거](#review-sharing) · 상세 계약 T07·T06 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SHARE-002 | Friend Link 생성·실행 시 대상과 자격을 재검사한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-002) | [x] | [x] | [대조 근거](#review-sharing) · 상세 계약 T07·T06 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SHARE-003 | 링크를 열 때 공개·삭제·권한 상태를 검사한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-003) | [x] | [x] | [대조 근거](#review-sharing) · 상세 계약 T07·T06 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SHARE-004 | 공유 대상/구절 카드의 이미지 미리보기·색상 선택·이미지 저장을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-004) | [x] | [x] | [대조 근거](#review-sharing) · 상세 계약 T07·T06 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-NOTI-001 | 계정별 알림 목록·읽음 처리·대상 이동을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001) | [x] | [x] | [대조 근거](#review-notifications) · 상세 계약 T05 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-NOTI-002 | 알림·이메일·Digest 설정을 공통 상태로 관리한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-002) | [x] | [x] | [대조 근거](#review-notifications) · 상세 계약 T05 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-NOTI-003 | 설치 기기 권한과 계정 수신 선호를 분리한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-003) | [x] | [x] | [대조 근거](#review-notifications) · 상세 계약 T05 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-NOTI-004 | Digest 최근 발행분 조회·날짜 선택·설정 이동을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-004) | [x] | [x] | [대조 근거](#review-notifications) · 상세 계약 T05 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEDIA-001 | 글 듣기의 시작·일시정지·재개·탐색·종료·속도·음성 선택을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-001) | [x] | [x] | [대조 근거](#review-media) · 상세 계약 T06·T03 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEDIA-002 | 목록 다운로드·진행·완료·취소·삭제·갱신을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-002) | [x] | [x] | [대조 근거](#review-media) · 상세 계약 T06·T03 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEDIA-003 | 실제 다운로드 자료를 영속 보관해 오프라인에서 읽는다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-003) | [x] | [x] | [대조 근거](#review-media) · 상세 계약 T06·T03 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-MEDIA-004 | Friend의 커스텀 앱 아이콘 선택과 실제 적용 결과를 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-004) | [x] | [x] | [대조 근거](#review-media) · 상세 계약 T06·T03 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SET-001 | 앱 테마와 본문 표시 설정을 구분해 보존한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-001) | [x] | [x] | [대조 근거](#review-settings-stats) · 상세 계약 T01·T05·T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SET-002 | 계정 정보·이메일 수신·차단 목록·로그아웃 진입을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002) | [x] | [x] | [대조 근거](#review-settings-stats) · 상세 계약 T01·T05·T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SET-003 | Help·Terms·Privacy·앱 평가 및 OS 설정 이동을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-003) | [x] | [x] | [대조 근거](#review-settings-stats) · 상세 계약 T01·T05·T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-SET-004 | More app controls의 기기 앱 설정·앱 알림 설정·앱 아이콘 설정 진입을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-004) | [x] | [x] | [대조 근거](#review-settings-stats) · 상세 계약 T01·T05·T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-STATS-001 | 자신의 글에 대한 Monthly/Lifetime·Views/Reads·정렬을 제공한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) | [x] | [x] | [대조 근거](#review-settings-stats) · 상세 계약 T01·T05·T09 · [반복 검토](#repeat-review-20261203) · [12/05 보완·재검토](#review-20261205) |
| REQ-STATS-002 | 기간·집계 시각·0·미집계·빈 결과와 새로고침을 구분한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002) | [x] | [x] | [대조 근거](#review-settings-stats) · 상세 계약 T01·T05·T09 · [반복 검토](#repeat-review-20261203) · [12/05 보완·재검토](#review-20261205) |
| REQ-WEB-001 | 홈·Contents·Launch·Privacy·Terms·Support의 현재 경로와 구성을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-001) | [x] | [x] | [대조 근거](#review-web) · 상세 계약 T09 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WEB-002 | 푸터의 Kor/Eng와 아이콘 테마 선택을 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-002) | [x] | [x] | [대조 근거](#review-web) · 상세 계약 T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| REQ-WEB-003 | 현재 문의 작성·검증·메일 앱 전달/복사와 계정 삭제 안내를 유지한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-003) | [x] | [x] | [대조 근거](#review-web) · 상세 계약 T09 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-001 | 인증·소유권·공개 범위·멤버십 자격을 서버에서도 강제한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-001) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-002 | 확정한 개인/공개 데이터를 영속 저장한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-002) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-003 | 중복·충돌·응답 유실·역순 결과에 정합성을 보장한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-003) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-004 | 로딩·빈 상태·오류·취소·뒤로가기·재진입을 명세한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-004) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-005 | 파일·본문·선택 범위의 소유권과 수명을 관리한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-005) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-006 | 현재 iOS·Android 동작과 접근성을 보존한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-006) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-007 | 거래·요청·발행·발송의 결과를 추적할 수 있게 한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-007) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-008 | 성능·호환·복구를 실제 환경에서 검증한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-008) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |
| NFR-009 | 문서·mock·제품 동작·외부 효과의 증거를 구분한다. | [명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-009) | [x] | [x] | [대조 근거](#review-common) · 상세 계약 T01~T09 · [추가 재검토](#recheck-20261203) · [반복 검토](#repeat-review-20261203) · [12/05 일치·재검토](#review-20261205) |

<a id="review-20261205"></a>

## 전체 기능 명세 재검토 — 2026-12-05

입력: [최신 요구사항](../AGENT/DESIGN/REQUIREMENTS.md), [1단계 12월 5일 재검토·인계](REQUIREMENTS_01_RESULT.md#handoff-20261205), [프로젝트 범위](../AGENT/PROJECT_SCOPE.md), [공통 규칙](../AGENT/SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md), [변경 보존·별도 검토 규칙](../AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md). 재현 기준은 현재 FE·보관 medium 우선, 로컬 공백은 공식 Medium 보완, 최신 사용자 결정 적용이다. 멤버십·구독·결제·혜택 유지와 Facebook/P01 제외를 유지한다. 3~5단계는 영향 확인에만 사용했으며 그 설명을 원본 행동의 정답으로 사용하지 않았다.

검토 대상은 색인 1개·하위 14개·이 체크리스트의 총 16개 문서, 기능 요구 71개·품질 요구 9개다. 현재 FE의 화면/handler·검증·상태 저장소/source와 관련 테스트의 기대값, 보관 63개 ANALYSIS의 관찰·규칙·미수록 경계를 읽고 F01~F63·C01~C72·FE 27개 영역 연결을 대조했다. 기존 Web 3개 요구도 현재 Web 코드로 확인했다. F63의 프로필 진입·Monthly·Lifetime 원본 이미지 3개를 직접 확인했으며, 보관 이미지 200개 전체의 새 시각 검사를 뜻하지 않는다.

### 요구 ID별 판정과 직접 대조 범위

위 80행의 최신 판정 링크가 개별 ID의 판정이다. 아래는 동일 검토를 영역별로 묶은 근거다. 기존 근거 절의 파일 경로를 재사용하되 과거 완료 문구를 이번 대조의 증거로 대체하지 않았다. ‘일치’는 확인한 재현 동작과 명세의 일치이며 해당 행의 T 항목까지 구현·연동이 끝났다는 뜻이 아니다.

| 요구 ID 범위 | 수 | 이번 직접 대조·판정 |
| --- | --- | --- |
| REQ-AUTH-001~006 | 6 | [인증 근거](#review-auth)의 EmailLogin/createEmailAttempt/createAuthStore·onboardingSource와 [온보딩 테스트](../FE/src/features/onboarding/onboarding.test.ts): 40 UTF-16·6자리·늦은 challenge 취소, 로그인 후 행동 자동 실행 없음, 신규/중단 단계 재개·같은 명령 유실 재시도 확인. 동작 일치, Facebook 제외가 현재 mock에 구현됐다고 판정하지 않음 |
| REQ-MEM-001~012 | 12 | [멤버십 근거](#review-membership)의 session/source·혜택 및 [테스트](../FE/src/features/membership/createMembershipSession.test.ts): 선택/제출/확정 기록, 닫기/주기 변경과 이미 확정된 권한, 거래 중복/응답 일치, 복원/갱신의 실제 연동 경계 확인. 동작 일치, 현재 Friend 하향 제한·혜택 유지 |
| REQ-DISC-001~005 | 5 | [탐색 근거](#review-discovery)의 HomeFeedScreen/SearchScreen·mockSearchSource·추천 상태: Featured 빈 화면, 5종 검색·NFC/공백 정규화·clear와 Cancel 차이, follow/mute/Show less·Undo 확인. 동작 일치, fixture 순위를 운영 추천 알고리즘으로 확정하지 않음 |
| REQ-READ-001~005 | 5 | [읽기 근거](#review-reading)와 [강조 테스트](../FE/src/features/highlights/createHighlightStore.test.ts): 수준 임시 선택/Save, 버전·UTF-16 범위, 접근 철회 후 새 저장 거부와 기존 강조 제거, 이력 삭제/새 방문·Unavailable 확인. 동작 일치, 이력/Viewed와 통계 인정 분리 |
| REQ-WRITE-001~007 | 7 | [작성 근거](#review-writing)의 editorHistory/createDraftSession/draftSource/PublishTopics: schemaVersion 3·750ms/100 Undo·600ms 자동 저장은 현재 FE 동작으로 확인, 저장 version과 편집 이력 분리. 토픽 0~5/Save·발행 uncertain 재시도·종결 초안 부활 금지·Public/Unlisted 확인. 동작 일치, 운영 재시도/보존 시간으로 전용하지 않음 |
| REQ-LIST-001~006 | 6 | [목록 근거](#review-library)의 SaveToListSheet/createUserListStore·공개 목록 source: 이름60/설명280·메모 제한과 분리, Done/Cancel·Undo 인접 순서/메모, 공개 철회 후 타인 저장 정리·재공개 비복원 확인. 동작 일치 |
| REQ-SOC-001~009 | 9 | [소통 근거](#review-social)의 ProfileEditorSheet/FollowControl·응답 source/rows/visibility: 부모 Save·저장 중 후속 입력, 작가 이메일/Following 메뉴, 차단 프로필과 본문 접근 차이, 삭제 자리/자식 답글·응답 정렬·토론 닫기·박수/신고 확인. 동작 일치, 삭제/정책 글 원본 색인 설명은 FS-R41로 정정 |
| REQ-SHARE-001~004 | 4 | [공유 근거](#review-sharing)의 types/ShareSheet/native·Web 어댑터: 대상 공개 범위·Friend와 자기 글 예외, 미리보기 URL, returned/cancelled·이미지 capture/release·실제 수신/저장 경계 확인. 동작 일치, 현재 공식 플랜의 확대된 Friend Link 자격으로 덮어쓰지 않음 |
| REQ-NOTI-001~004 | 4 | [알림 근거](#review-notifications)와 [테스트](../FE/src/features/notifications/notifications.test.ts): 17개 기본값·필드별 독립 저장, 목적지별 접근 뒤 읽음/읽음만 Retry·계정 전환, OS 권한 조회와 요청 분리, 최근 10개 발행분·날짜 Done/Cancel 확인. 동작 일치, 편성/발송 시각·보존 기한 미확인 유지 |
| REQ-MEDIA-001~004 | 4 | [미디어 근거](#review-media)와 [음성 검색](../FE/src/features/listening/useListeningVoices.ts), [아이콘 테스트](../FE/src/features/app-icon/createAppIconStore.test.ts): 실제 비동기 검색 실패/Retry·Done, 재생 상태, 동일 내용/버전 사본 재사용·철회 정리, OS 아이콘 확정과 계정 자격 분리 확인. 동작 일치, 영속 오프라인/실제 음성 미검증 |
| REQ-SET-001~004 | 4 | [설정 근거](#review-settings-stats): 표시 설정 전체값 순차 저장과 알림 필드 저장 차이, 내부 안내→명시적 외부 열기, More controls 세 목적지·계정 메뉴 확인. 동작 일치, T01의 제외 기능 잔존 표현은 FS-R40으로 정정 |
| REQ-STATS-001~002 | 2 | StoryStatsScreen/useStoryStats·source/validator와 [집계 테스트](../FE/src/features/story-stats/storyStats.test.ts), [늦은 응답 테스트](../FE/src/features/story-stats/useStoryStats.test.tsx), F63 이미지/공식 자료 직접 대조. FS-R39로 공개 인정 기준 보완. UTC·Updated daily·소유 글·동률 정렬·null/0·독립 Retry 유지, 실제 측정 수집 없음 확인 |
| REQ-WEB-001~003 | 3 | [Web 근거](#review-web)의 App/언어/테마·문의 처리: 여섯 경로·/#app 이동·본문 dialog, 254/1000 입력 제한·mailto/복사·삭제 주제의 실제 의미 확인. 동작 일치, 운영 주소·공개 무료 문구 정합성은 T09 유지 |
| NFR-001~009 | 9 | [공통 명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md)의 권한·영속성·중복/유실·화면 수명·파일·플랫폼·추적·복구·증거 구분을 위 source/adapter 및 X01~X13과 연결. 기능 명세 일치, 실제 서버 강제/성능/기기/복구 실행은 미검증 |

### 발견·수정 전후

| ID | 분류·수정 전 | 수정·이유·대안·영향 |
| --- | --- | --- |
| FS-R38 | 기존 근거 반영 누락: 색인의 기준이 로컬 자료만 기술하고 최신 1단계/공식 보완을 연결하지 않음. 현재 상태가 12월 3일 검토·과거 다음 단계로 표시됨 | 최신 입력·우선순위·공식 차이 처리와 이번 판정 위치 추가, 다음은 3단계 데이터 관계 재검토로 명시. 과거 기록을 지우는 대신 당시 이력으로 보존. 기존 ID/기능 확대 없음 |
| FS-R39 | 기존 근거 반영 누락: STATS-001/002·T05가 인정 정의 전체를 후속으로 남겨 5초/30초·사용자/일 의미와 최신 요구를 연결하지 못함 | 통계 본문·수용 기준·X10/T05·F63/C54 보완. fixture userId는 작성자이며 독자 dedup 증거가 아님을 명시. 정의 전체 미정 유지/현재 공식 화면 전체 도입 대안은 각각 최신 요구/로컬 범위와 충돌하므로 채택하지 않음. 실제 식별/누적/집계 완료/수명 잔여 유지 |
| FS-R40 | 최신 제외 결정의 연결 표현 누락: AUTH/SET 본문과 달리 T01에 포괄적 ‘연결/해제 유지·계정 연결 계약’이 잔존. F58/C46/C67도 원본 Facebook을 현 대상으로 읽을 여지 | T01은 허용 인증 수단의 계정 식별 대응으로 한정하고 Facebook/P01 N/A 명시. 색인은 보관 메뉴/종류 수와 현 대상 구분. 상단 제외 공지만 의존하는 대안보다 인계 행 자체의 오독 방지. 새 계정 연결 기능 없음 |
| FS-R41 | 원본 추적 설명 오배치: F32 삭제 흐름에 ‘원칙 글 재사용’ 설명, F50 항목 제거에 ‘비공개 전환·타인 저장 철회’ 설명 | F32/F34는 삭제와 정책 글, F49/F50은 비공개 전환과 항목 Remove/Undo로 설명 정정. 삭제 자리/자식 답글·Undo 순서 등 FE 보완을 원본 캡처 사실과 구분. 원본 경로·요구 ID·기능 계약은 보존 |

### 발견 사항의 판정 경계

| 분류 | 이번 판정 |
| --- | --- |
| 재현 기준과 일치 | 78개 요구의 기존 기능/품질 계약 유지. 통계 2개도 화면 동작은 유지하고 최신 요구의 공개 인정 의미만 보완 |
| 기존 근거 누락·잘못 해석 | FS-R38~R41. 본문·인계·색인·검토 기록에 반영 후 별도 재대조 완료 |
| 임의 추가 기능·정책 | 이번에 새 제품 정책을 확정하지 않음. 현 공식 추가 지표/플랜/이메일 메뉴, 조회 수를 보존 기간으로 바꾸는 확장은 채택하지 않음. T01 잔존 문구는 제외 결정에 맞게 좁힘 |
| 서버 내부 기술 설계 | 실제 권한/세션 검증·중복 명령·동시 저장·발행 종결·접근 철회, 측정 접수/인정/집계 분리·늦은 입력/재집계·완료 증거는 기존 T01~T08의 필요 조건. 새 사용자 화면/권리 정책과 구분 |
| 확인한 공개 자료로 미확인 | 독자/guest 식별·정확한 시간 누적·중복 범위/일 경계, tailored/수신자 선정·Digest 편성 시각, 보존/폐기 상세. 모든 공개 자료에 없다고 단정하지 않음 |
| 실제 구현·연동 후 검증 | 인증·결제·발송·실측·음성·영속 파일·OS 동작·성능/복구. 현재 코드/테스트 기대값과 공식 문서 확인으로 통과 처리하지 않음 |

### 공식 자료 직접 확인

아래 6개는 **2026-12-05 직접 열람**했다. 로컬 근거와 우선순위를 바꾸지 않으며, 기존 [1단계 공식 자료 기록](REQUIREMENTS_01_RESULT.md)과 함께 적용한다.

| 자료·문서 갱신일 | 플랫폼·적용 범위 | 로컬 차이·한계·처리 |
| --- | --- | --- |
| [Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats), 2026-11-13 | Web/App, 총괄 통계의 인정 정의 | [통계 경계](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#stats-definition-boundary)에 반영. 새 지표·탭·현재 공식 갱신 간격은 도입하지 않음 |
| [Stats FAQ](https://help.medium.com/hc/en-us/articles/360024113314-Frequently-asked-questions-about-Medium-Stats), 2026-11-13 | 통계 공통, 단기/안정 수치의 차이 | 중복/오류 정리 설명은 참고. 정확한 수집 완료·늦은 자료 마감·보존 계약을 입증하지 않음 |
| [Story’s detailed stats page](https://help.medium.com/hc/en-us/articles/34831991136151-Story-s-detailed-stats-page), 2026-11-13 | 개별 글 상세 통계 | Read 정의 확인. 별도 화면의 갱신 간격/추가 분석을 로컬 총괄 화면에 혼합하지 않음 |
| [Medium plans](https://help.medium.com/hc/en-us/articles/115004545567-Medium-plans), 2026-11-26 | Web 가격·App 스토어 차이와 플랜/혜택 | 현재 공식 Pro Writer Tools/TK Pro·Member의 Friend Link 확대는 로컬 기능에 추가하지 않음. 로컬 Member/Friend·기존 Friend Link 자격/자기 글 예외 유지. 공식 Web 가격으로 앱 상품/연간 가격을 확정하지 않음 |
| [Adjust email preferences](https://help.medium.com/hc/en-us/articles/115004745947-Adjust-email-preferences), 2026-11-13 | Web/App 이메일 선호·Digest 의미 | 관심사/편집 추천·작가 이메일/사회 활동을 참고하되 현 공식 이메일 변경·추가 종류를 메뉴에 도입하지 않음. FE 17개 값·Push/Email 독립성과 채널 차이 유지 |
| [What happens when you publish](https://help.medium.com/hc/en-us/articles/360018677974-What-happens-to-your-story-when-you-publish-on-Medium), 2026-11-13 | Web/App 배포·이메일 Digest | 관심/팔로우/이력 기반 개인화 설명과 모든 팔로워의 Digest 수록을 보장하지 않는 경계 확인. 정확한 순위·편성량·발송 시각/Push 대응은 미확인, mailing list·새 발송 UI 추가 없음 |

<a id="handoff-20261205"></a>

### 남은 미확인 사항과 3단계 인계

다음은 **3단계 데이터 관계 초안의 처음부터 재검토**다. 아래는 영향과 후속 확인만 기록한 것이며 1단계 또는 3~5단계 문서/체크리스트는 수정하지 않았다.

| 연결 | 다음 검토에서 확인할 내용·완료로 넘기지 않은 범위 |
| --- | --- |
| 1단계 | 새 요구 ID·범위 변경 없음. 이번 통계 보완은 이미 채택된 요구의 전파. 추가 요구사항 수정 필요를 발견하지 못함 |
| 3단계 전체 관계 | 80개 요구 기준으로 계정/세션·소유권/공개 범위, 임시 선택/확정 저장/OS 효과, 삭제 자리/자식 답글·목록 철회/사본·Undo·발행 종결·파일 수명을 재대조. 목록 삭제와 원문 삭제, 이력 삭제와 측정 자료 삭제를 혼용하지 않음 |
| 3단계 통계 | 작성자 소유와 독자 식별, 측정 주장/검증된 인정/집계 결과/완료 근거를 구분. 5초/30초 의미를 보존하되 식별/시간 누적·중복 키 범위/일 경계·늦은 입력/재집계·보존을 이미 정해진 것으로 읽지 않음. 이번에는 컬럼·키·관계를 재설계하지 않음 |
| 4단계 API 윤곽 | STA001~003의 조회/접수/인정·0/null/지연·중복 설명에 최신 정의의 영향 확인. 조회/Refresh가 측정 발생 명령이 되지 않도록 대조 |
| 5단계 영역5 | NS-U02·NS-F20/21 및 ANA03/04·STA003의 과거 ‘공식 정의 미채택’ 설명은 후속 재검토 필요. 정의가 채택돼도 실제 판정·집계 완료 계약은 미해결. NS-U01/03·NS-F12/17/22와 다른 영역의 독립 잔여도 완료로 처리하지 않음 |
| T05·T08 공개 한계 | 정확한 tailored/수신자 선정·편성/발송 일정·자료 보존/폐기, 독자/guest/시간 누적/일 경계는 확인 범위를 기록하고 기술적으로 구현할 부분과 추가 근거가 필요한 부분을 나눌 것. 최근 10개/500개/fixture 시각을 TTL로 전용하지 않음 |
| 공급자·실행 | 상품/지역 가격·거래/갱신·인증 콜백/메일·실제 음성/파일/토큰/공개 링크, OS·성능·복구는 T01~T09 및 기존 CA-P03/MM-P01/MM-U01 등 인계 유지. DB/API 전체 통합 착수/완료 승인으로 읽지 않음 |

지금 추가 사용자 답변이 있어야만 검토를 진행할 수 있는 기준 충돌은 발견되지 않았다. 공개 자료로 확인할 수 있는 내용을 새 제품 정책 선택으로 돌리지 않았다.

### 수정 후 별도 검토와 검사

1회차에서 전체 80개와 원본/FE를 대조해 FS-R38~R41을 보완했다. 이후 2회차는 수정된 문서에서 FE/원본으로 거꾸로 따라가며 통계 2개와 아래 연결 조건을 다시 대조했다. 나머지 78개 기능/품질 계약의 6개 본문 필드가 시작 상태와 같고 새 공통 인계/기준과 충돌하지 않는지 확인했다. 기존 완료 체크를 근거로 삼지 않았다.

| 재검토 조건 | 대조·결과 |
| --- | --- |
| 임시 선택/저장/복귀 | Save to·프로필 하위 Done/부모 Save·토픽 Save·음성 Done·Digest 날짜, 즉시 제출인 스위치·Stats 월/정렬과 비교. 기존 확정 시점 유지 |
| 중복/응답 유실/동시 변경 | 초안 발행 receipt와 종결·박수 Undo·구매 확정 기록·알림 필드별 실패 복구의 source/테스트 기대값과 NFR-003/X02/X06/X09를 대조. 제출 후 닫기를 거래 롤백으로 읽지 않음 |
| 계정 전환/늦은 응답 | auth/온보딩·프로필·알림·Stats의 owner/session/request 경계와 재진입을 대조. OS 권한/아이콘은 설치 단위, 개인 선호는 계정 단위 유지 |
| 공개 철회/접근 | 공개 목록→타인 저장→비공개→재공개의 저장 비복원, 사본 조정·반응 거부·알림 이동을 LIST/MEDIA/SHARE/NOTI와 대조. 차단 작가 프로필 자체 진입과 글/목록 제한을 구분 |
| 삭제/Undo | 댓글 본문·인용 제거와 삭제 자리/자식 답글, 항목 Remove의 메모·인접 순서 Undo, 목록 삭제·History 삭제·원문을 구분. 색인 F32/F34/F49/F50도 해당 원본과 재대조 |
| 측정/늦은 입력/재집계 | 공개 5초/30초·사용자/일 의미와 FE의 작성자별 집계 fixture를 분리. 재전송 중복과 독자/일 중복을 구분하며 source에 실제 체류 수집이 없음을 확인. 집계 완료/재집계 프로토콜은 남은 기술 검증 |
| 자료 수명 | Digest 최근 10개·이력 500개 창·UI debounce/Undo 묶음·예시 날짜를 서버 보존 기한으로 바꾸지 않음. 삭제/권한 철회와 발송/측정 근거의 보존·폐기를 분리한 T05/T08 인계 유지 |
| 원본/공식 차이·지원 경계 | F63 원본의 UTC/Updated daily를 유지하고 최신 공식 화면/플랜/메뉴 확장을 제외. 멤버십/혜택 유지, Facebook/P01 제외, 읽기 History Undo·발행 글 수정/삭제 등 기존 미지원 보존 |

예비 문서 검사에서 새 통계→요구사항 링크의 존재하지 않는 `req-stats` 앵커 1개를 발견해 실제 `req-settings`로 수정했다. 수정문과 해당 연결을 재검사했으며, 이번 확인 범위에서 추가로 보완할 기능 명세 모순은 발견하지 못했다. 자동 구조 검사는 의미 검토를 대신하지 않는다.

최종 집계: 작성 80/80·문서 검토 80/80(기능 71·품질 9). 기능/품질 계약 본문은 78개 유지·STATS-001/002 두 개 보완. FS-R38~R41은 이 문서 범위에서 보완·재검토 완료이며 **DB/API 상세 계약 및 실제 연동의 완결성 판정은 아니다**. 그 조건부 수를 이번 체크리스트의 완료 수에 합산하지 않는다.

문서 구조·보존 검사 결과는 최종 파일 기준으로 아래에 기록한다.

- 요구 ID/명세 절/체크리스트 80개 일치, 각 명세의 6개 필수 필드·개별 최신 판정 80개 확인. F01~F63·C01~C72·FE 27개 디렉터리 연결 유지.
- 상대 링크 1,314개(앵커 참조 879개 포함)·표 100개·기존 명시 앵커 108개 보존 검사 통과. 새 링크 오류 1개 수정 후 오류 0개, `git diff --check` 통과.
- 시작 대비 변경은 기능 명세/검토 기록 5개 문서에 한정. 추적 파일 1,344개 중 나머지 1,339개 동일, FE·medium·Web 1,151개 SHA-256 동일. 1단계와 3~5단계·다른 영역의 잔여 체크를 보존.
- 수행한 실행은 문서 구조/보존 검사다. 제품 테스트 실행·앱/기기 실행·실제 DB/인증/결제/발송/측정·배포는 수행하지 않았다. 테스트 소스를 읽은 것은 기대 동작 근거이며 이번 실행 통과 증거가 아니다.
- 제품 코드·환경·공급자 설정·DDL/OpenAPI·커밋/push·외부 문의/발송 변경 없음. HEAD `24cd7c2` 유지. 원본 이미지 검사는 F63의 3개 표본에 한정하며 200개 전수 시각·접근성 검사는 하지 않았다.

---

<a id="review-evidence"></a>

## 검토 근거와 발견 사항

문서 검토 기준: HEAD `3c905ea`의 제품 코드, 작업 시작 시 요구사항 71개·NFR 9개, 보관 Medium ANALYSIS 63개, comparisonBaseline C01~C72. 사용자 작업으로 이미 존재하던 진행 방식 변경을 함께 보존했다.

이번 작업은 **문서 작성·정합성 검토**다. 각 영역의 핵심 화면·handler·검증·저장소/source를 읽고 요구사항과 원본의 업무 규칙/상태/미수록 경계를 대조했다. 테스트 파일은 기대 행동의 참고일 뿐 이번 실행 통과 증거가 아니다. 앱 실행·원본 이미지 전수 재관찰·Gummble 재조회·실제 공급자 호출은 수행하지 않았다.

<a id="review-auth"></a>

### 인증·온보딩 — 문서 검토 완료

대상: REQ-AUTH-001, REQ-AUTH-002, REQ-AUTH-003, REQ-AUTH-004, REQ-AUTH-005, REQ-AUTH-006.

가입 4종/로그인 5종, 이름·6자리 코드·재전송 세대, 자동 개인 행동 재실행 없음, A→B→A 격리, 관심사 최소 3개와 단계 저장, 알림 Enable/Skip을 대조했다.

근거: [AuthDialogs.tsx](../FE/src/features/auth/AuthDialogs.tsx) · [EmailLogin.tsx](../FE/src/features/auth/EmailLogin.tsx) · [createEmailAttempt.ts](../FE/src/features/auth/createEmailAttempt.ts) · [createAuthStore.ts](../FE/src/features/auth/createAuthStore.ts) · [OnboardingScreen.tsx](../FE/src/features/onboarding/OnboardingScreen.tsx) · [createOnboardingSession.ts](../FE/src/features/onboarding/createOnboardingSession.ts) · [onboardingSource.ts](../FE/src/features/onboarding/onboardingSource.ts). 원본: F52, F53, F61 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T01의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-membership"></a>

### 멤버십·구독·결제 — 문서 검토 완료

대상: REQ-MEM-001, REQ-MEM-002, REQ-MEM-003, REQ-MEM-004, REQ-MEM-005, REQ-MEM-006, REQ-MEM-007, REQ-MEM-008, REQ-MEM-009, REQ-MEM-010, REQ-MEM-011, REQ-MEM-012.

선택/구매/환영 상태, pending 주기 변경, 응답과 확정 기록, 동일 플랜·Friend 하향 제한, 혜택 표, 실제 복원/갱신 미수록을 대조했다. FE 새 요청 ID와 공급자 거래 중복 방지를 구분했다.

근거: [types.ts](../FE/src/features/membership/types.ts) · [MembershipSheet.tsx](../FE/src/features/membership/MembershipSheet.tsx) · [MembershipProvider.tsx](../FE/src/features/membership/MembershipProvider.tsx) · [createMembershipSession.ts](../FE/src/features/membership/createMembershipSession.ts) · [createMockMembershipSource.ts](../FE/src/features/membership/createMockMembershipSource.ts) · [ShareSheet.tsx](../FE/src/features/sharing/ShareSheet.tsx). 원본: F54, F53, F58, F26, F39, F48, F60 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T03·T06·T07의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-discovery"></a>

### 홈·탐색·추천 — 문서 검토 완료

대상: REQ-DISC-001, REQ-DISC-002, REQ-DISC-003, REQ-DISC-004, REQ-DISC-005.

홈/탐색 구역, 검색 5종·clear/Cancel·페이지/역순, 토픽·큐레이션, 추천 탭/필터, Show less와 해당 Undo를 대조했다. 음소거와 직접 글 접근을 분리했다.

근거: [HomeFeedScreen.tsx](../FE/src/features/feed/HomeFeedScreen.tsx) · [useFeed.ts](../FE/src/features/feed/useFeed.ts) · [SearchScreen.tsx](../FE/src/features/search/SearchScreen.tsx) · [useSearch.ts](../FE/src/features/search/useSearch.ts) · [catalogSearch.ts](../FE/src/features/search/catalogSearch.ts) · [TopicScreen.tsx](../FE/src/features/topics/TopicScreen.tsx) · [RefineRecommendationsScreen.tsx](../FE/src/features/recommendations/RefineRecommendationsScreen.tsx) · [RecommendationProvider.tsx](../FE/src/features/recommendations/RecommendationProvider.tsx). 원본: F01, F02, F03, F04, F05, F12, F13, F24, F28 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T05의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-reading"></a>

### 읽기·하이라이트·이력 — 문서 검토 완료

대상: REQ-READ-001, REQ-READ-002, REQ-READ-003, REQ-READ-004, REQ-READ-005.

원본/현재 수준별 본문·기본 수준 Save, 하이라이트 버전/UTF-16·정렬, Copy/Respond/Share, active 방문·삭제 확인·Undo 제외를 대조했다. 500개 메모리 창은 보존 기한으로 확정하지 않았다.

근거: [ArticleDetailScreen.tsx](../FE/src/features/article/ArticleDetailScreen.tsx) · [ReferenceArticleView.tsx](../FE/src/features/article/ReferenceArticleView.tsx) · [useEntryExplanationPreference.ts](../FE/src/features/article/useEntryExplanationPreference.ts) · [PassageReader.tsx](../FE/src/features/highlights/PassageReader.tsx) · [PassageMenu.tsx](../FE/src/features/highlights/PassageMenu.tsx) · [HighlightList.tsx](../FE/src/features/highlights/HighlightList.tsx) · [types.ts](../FE/src/features/highlights/types.ts) · [ReadingHistoryProvider.tsx](../FE/src/features/reading-history/ReadingHistoryProvider.tsx) · [createReadingHistoryStore.ts](../FE/src/features/reading-history/createReadingHistoryStore.ts) · [DefaultLevelSheet.tsx](../FE/src/features/settings/DefaultLevelSheet.tsx). 원본: F14, F15, F16, F25, F29, F34, F41 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T02·T04의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-writing"></a>

### 작성·초안·발행 — 문서 검토 완료

대상: REQ-WRITE-001, REQ-WRITE-002, REQ-WRITE-003, REQ-WRITE-004, REQ-WRITE-005, REQ-WRITE-006, REQ-WRITE-007.

schemaVersion 3 서식·safeLink, Undo/Redo와 사진 경계, 사진 메뉴/삭제/실패, 멘션, 자동 저장·flush, 토픽/Publication/Unlisted, 발행 uncertain·초안 종결을 대조했다. Publication 승인 UI나 발행 글 수정/삭제는 추가하지 않았다.

근거: [editorModel.ts](../FE/src/features/editor/editorModel.ts) · [editorHistory.ts](../FE/src/features/editor/editorHistory.ts) · [StoryEditorScreen.tsx](../FE/src/features/editor/StoryEditorScreen.tsx) · [createDraftSession.ts](../FE/src/features/editor/createDraftSession.ts) · [draftSource.ts](../FE/src/features/editor/draftSource.ts) · [ImagePickerSheet.tsx](../FE/src/features/editor/ImagePickerSheet.tsx) · [imageSource.ts](../FE/src/features/editor/imageSource.ts) · [PublishPreview.tsx](../FE/src/features/editor/PublishPreview.tsx) · [PublishTopics.tsx](../FE/src/features/editor/PublishTopics.tsx) · [publishing.ts](../FE/src/features/editor/publishing.ts). 원본: F07, F08, F09, F10, F11 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T02의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-library"></a>

### 목록·저장·메모·Undo — 문서 검토 완료

대상: REQ-LIST-001, REQ-LIST-002, REQ-LIST-003, REQ-LIST-004, REQ-LIST-005, REQ-LIST-006.

북마크 진입 차이·Save to 변경분·새 목록 보존, 이름/설명 코드 포인트 검증, 메모 길이 제한 없음·빈값 제거, 순서 충돌, Remove Undo, 공개 철회 후 타인 저장 정리·재공개 비복원을 대조했다.

근거: [LibraryScreen.tsx](../FE/src/features/bookmarks/LibraryScreen.tsx) · [ArticleBookmarkControl.tsx](../FE/src/features/bookmarks/ArticleBookmarkControl.tsx) · [SaveToListSheet.tsx](../FE/src/features/bookmarks/SaveToListSheet.tsx) · [validateListName.ts](../FE/src/features/bookmarks/validateListName.ts) · [ListEditorSheet.tsx](../FE/src/features/bookmarks/ListEditorSheet.tsx) · [ListNoteSheet.tsx](../FE/src/features/bookmarks/ListNoteSheet.tsx) · [ReorderListEditor.tsx](../FE/src/features/bookmarks/ReorderListEditor.tsx) · [createUserListStore.ts](../FE/src/features/bookmarks/createUserListStore.ts) · [PublicListScreen.tsx](../FE/src/features/public-lists/PublicListScreen.tsx) · [createPublicListStore.ts](../FE/src/features/public-lists/createPublicListStore.ts). 원본: F37, F41, F42, F45, F46, F47, F49, F50, F51 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T04·T06의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-social"></a>

### 프로필·관계·반응·토론 — 문서 검토 완료

대상: REQ-SOC-001, REQ-SOC-002, REQ-SOC-003, REQ-SOC-004, REQ-SOC-005, REQ-SOC-006, REQ-SOC-007, REQ-SOC-008, REQ-SOC-009.

프로필 50/160·대명사 4·부모 Save, 작가 이메일 전제, 음소거/차단, 글 50 박수/댓글 toggle, 루트/답글 정렬·삭제 자리, closed/hidden 관리, 신고+차단, 응답 미리보기/인용 제거/5개 추가 표시를 대조했다.

근거: [profileValidation.ts](../FE/src/features/profile/profileValidation.ts) · [ProfileEditorSheet.tsx](../FE/src/features/profile/ProfileEditorSheet.tsx) · [FollowControl.tsx](../FE/src/features/community/FollowControl.tsx) · [articleModeration.ts](../FE/src/features/moderation/articleModeration.ts) · [types.ts](../FE/src/features/moderation/types.ts) · [types.ts](../FE/src/features/reactions/types.ts) · [createMockResponseSource.ts](../FE/src/features/responses/data/createMockResponseSource.ts) · [responseRows.ts](../FE/src/features/responses/responseRows.ts) · [ResponseCard.tsx](../FE/src/features/responses/ResponseCard.tsx) · [ResponsesPanel.tsx](../FE/src/features/responses/ResponsesPanel.tsx) · [responseVisibility.ts](../FE/src/features/responses/responseVisibility.ts). 원본: F17, F18, F19, F20, F21, F22, F23, F25, F29, F30, F31, F32, F33, F34, F35, F36, F38, F55, F56, F57 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T04의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-sharing"></a>

### 공유·접근·이미지 — 문서 검토 완료

대상: REQ-SHARE-001, REQ-SHARE-002, REQ-SHARE-003, REQ-SHARE-004.

대상 종류·공개/Unlisted·구절, Friend 작성자 예외, invalid 미리보기 링크, OS returned/cancelled, 카드 ready·색상·capture/release·native library/Web download를 대조했다. 이미지 첨부 공유로 확대하지 않았다.

근거: [types.ts](../FE/src/features/sharing/types.ts) · [ShareSheet.tsx](../FE/src/features/sharing/ShareSheet.tsx) · [ShareCard.tsx](../FE/src/features/sharing/ShareCard.tsx) · [shareAdapter.ts](../FE/src/features/sharing/shareAdapter.ts) · [shareAdapter.web.ts](../FE/src/features/sharing/shareAdapter.web.ts). 원본: F39, F40 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T07·T06의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-notifications"></a>

### 알림·선호·Digest — 문서 검토 완료

대상: REQ-NOTI-001, REQ-NOTI-002, REQ-NOTI-003, REQ-NOTI-004.

목적지 접근 확인 뒤 이동/읽음, 읽음 실패만 Retry, 전 항목 기본값·두 빈도 독립성·필드별 저장, OS 권한, 최근 10개 발행분·날짜 Done/Cancel·스크롤·내부 설정 연결을 대조했다.

근거: [types.ts](../FE/src/features/notifications/types.ts) · [NotificationsScreen.tsx](../FE/src/features/notifications/NotificationsScreen.tsx) · [createNotificationStore.ts](../FE/src/features/notifications/createNotificationStore.ts) · [NotificationSettingsScreen.tsx](../FE/src/features/notifications/NotificationSettingsScreen.tsx) · [NotificationPermissionProvider.tsx](../FE/src/features/notifications/NotificationPermissionProvider.tsx) · [DigestPanel.tsx](../FE/src/features/digest/DigestPanel.tsx) · [createDigestStore.ts](../FE/src/features/digest/createDigestStore.ts). 원본: F06, F43, F44, F58, F59 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T05의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-media"></a>

### 듣기·오프라인·아이콘 — 문서 검토 완료

대상: REQ-MEDIA-001, REQ-MEDIA-002, REQ-MEDIA-003, REQ-MEDIA-004.

동일 플레이어 상태·10/30초 탐색·속도/음성 Done, 부분 다운로드/취소/버전/사본 제거, 영속 오프라인 목표, Friend 아이콘 선택과 실제 설치 결과를 대조했다. 실제 음성·영속 캐시 성공은 별도 미검증으로 남겼다.

근거: [createListeningStore.ts](../FE/src/features/listening/createListeningStore.ts) · [ListeningPlayer.tsx](../FE/src/features/listening/ListeningPlayer.tsx) · [ListeningOptionSheet.tsx](../FE/src/features/listening/ListeningOptionSheet.tsx) · [listeningOptions.ts](../FE/src/features/listening/listeningOptions.ts) · [createDownloadStore.ts](../FE/src/features/downloads/createDownloadStore.ts) · [DownloadControl.tsx](../FE/src/features/downloads/DownloadControl.tsx) · [DownloadProvider.tsx](../FE/src/features/downloads/DownloadProvider.tsx) · [createAppIconStore.ts](../FE/src/features/app-icon/createAppIconStore.ts) · [AppIconScreen.tsx](../FE/src/features/app-icon/AppIconScreen.tsx) · [types.ts](../FE/src/features/app-icon/types.ts). 원본: F26, F27, F28, F48, F60 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T06·T03의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-settings-stats"></a>

### 설정·통계 — 문서 검토 완료

대상: REQ-SET-001, REQ-SET-002, REQ-SET-003, REQ-SET-004, REQ-STATS-001, REQ-STATS-002.

앱/본문 system 상속·80~200/20·guest 분리, Facebook 확인/취소·mock, 외부 허용 목적지/More controls, UTC 통계·즉시 월/일자·동률 정렬·0/null/Refresh를 대조했다. 로그아웃 연결 ID와 앱 내부 Push 목적지를 수정했다.

근거: [displayTypes.ts](../FE/src/features/settings/displayTypes.ts) · [createDisplaySettingsStore.ts](../FE/src/features/settings/createDisplaySettingsStore.ts) · [SettingsExtrasScreen.tsx](../FE/src/features/settings/SettingsExtrasScreen.tsx) · [settingsDestinations.ts](../FE/src/features/settings/settingsDestinations.ts) · [accountConnectionSource.ts](../FE/src/features/settings/accountConnectionSource.ts) · [StoryStatsScreen.tsx](../FE/src/features/story-stats/StoryStatsScreen.tsx) · [useStoryStats.ts](../FE/src/features/story-stats/useStoryStats.ts) · [statsValidation.ts](../FE/src/features/story-stats/statsValidation.ts) · [statsDates.ts](../FE/src/features/story-stats/statsDates.ts) · [createMockStoryStatsSource.ts](../FE/src/features/story-stats/createMockStoryStatsSource.ts). 원본: F24, F58, F59, F62, F63 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T01·T05·T09의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-web"></a>

### 기존 Web — 문서 검토 완료

대상: REQ-WEB-001, REQ-WEB-002, REQ-WEB-003.

6개 경로·/#app·not-found·더미 dialog Close/Escape, 푸터 Kor/Eng/아이콘·저장 차단, 문의 254/1000·mailto/복사·연락처 미설정·삭제 주제 입력 보존을 대조했다. 무료 계획 문구와 현재 앱 재현 범위를 분리했다.

근거: [App.tsx](../Web/src/app/App.tsx) · [LanguageProvider.tsx](../Web/src/shared/LanguageProvider.tsx) · [ThemeSwitcher.tsx](../Web/src/shared/ThemeSwitcher.tsx) · [siteConfig.ts](../Web/src/shared/siteConfig.ts) · [contact.ts](../Web/src/features/support/contact.ts) · [ContactForm.tsx](../Web/src/features/support/ContactForm.tsx) · [SupportPage.tsx](../Web/src/features/support/SupportPage.tsx). 기존 Web 구현을 별도 입력으로 사용.

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T09의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-common"></a>

### 공통 품질·연결 — 문서 검토 완료

대상: NFR-001, NFR-002, NFR-003, NFR-004, NFR-005, NFR-006, NFR-007, NFR-008, NFR-009.

권한/소유·임시/확정/설치 상태·중복/충돌·제출 전후 Close·파일 수명·플랫폼·로그·측정·증거 구분을 대조했다. X01~X12의 연결 조건과 기존 9단계 진행을 검토하고 범위 밖 발행 글 수정/삭제 예시를 고쳤다.

근거: [MainTabs.tsx](../FE/src/app/navigation/MainTabs.tsx) · [createAuthStore.ts](../FE/src/features/auth/createAuthStore.ts) · [createDraftSession.ts](../FE/src/features/editor/createDraftSession.ts) · [createMembershipSession.ts](../FE/src/features/membership/createMembershipSession.ts) · [createNotificationStore.ts](../FE/src/features/notifications/createNotificationStore.ts). 원본: F01, F05, F52, F53, F54, F58, F59, F61, F62 — [ANALYSIS 연결](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows).

잔여: 현재 재현 동작의 미해결 명세 누락은 이번 대조 범위에서 발견되지 않았다. T01~T09의 상세 계약·실제 연동 검증은 다음 단계다.

<a id="review-findings"></a>

## 발견·보완 기록

| ID | 발견한 누락·모순 | 보완과 재대조 | 상태 |
| --- | --- | --- | --- |
| FS-R01 | 가입 이름과 프로필 이름을 같은 길이 제한으로 읽을 위험 | AUTH-002는 가입 UI 40 UTF-16, SOC-001은 NFC 50 코드 포인트로 분리. EmailLogin/profileValidation 대조 | 보완·검토 완료 |
| FS-R02 | 목록 메모와 설명의 상한을 혼용할 위험 | LIST-003에 메모 상한 미정이 아니라 현재 FE 제한 없음 명시. 이름60/설명280과 분리하고 새 전송 제한은 T04로 인계 | 보완·검토 완료 |
| FS-R03 | 구매 UI 재시도·시트 닫기를 실제 거래 중복 방지/취소로 확대할 위험 | MEM-003/005/006/007에 UI 새 requestId, source의 같은 명령 처리, 응답/확정 기록, 실제 공급자 검증 차이를 명시 | 보완·검토 완료 |
| FS-R04 | 초안에 응답 미리보기·인용 제거·답글 추가 표시의 상세 조건 누락 | SOC-005에 최상위 3개·새 인용 제거·제출 불가 이유, SOC-009에 기본1/추가5/다시 Show1 추가. ResponsePreview/ResponsesPanel/responseRows 대조 | 보완·검토 완료 |
| FS-R05 | 사진 삽입 명세에 사진 자체 삭제·표시 실패 조작 설명 부족, C41 연결 불충분 | WRITE-003에 선택/삭제·Retry/삭제 추가, WRITE-002의 Undo와 연결. RichDocumentBody 및 C41 대조 | 보완·검토 완료 |
| FS-R06 | 설정 명세 초안의 로그아웃 연결 ID와 알림 설정 목적지가 부정확 | SET-002를 AUTH-004로 수정, SET-004는 앱 내부 Push 설정으로 구체화. SettingsExtrasScreen 대조 | 보완·검토 완료 |
| FS-R07 | Web 본문을 독립 경로로 오해할 수 있는 복귀 설명 | WEB-001에 dialog Close/Escape·카드 초점 복귀와 실제 브라우저 경로 이력 분리. ContentFeed/ExampleReader 대조 | 보완·검토 완료 |
| FS-R08 | 기존 지속 검증 예시의 발행 글 수정·삭제가 현재 제외 범위와 모순 | QUALITY_AND_WORKFLOW의 예시를 공개 목록→타인 저장→비공개→접근 철회로 수정. REQUIREMENTS 범위·LIST-005·X03 재대조 | 보완·검토 완료 |
| FS-R09 | 기존 Web 무료 계획 문구와 현재 앱 유료 재현 범위의 해석 충돌 | WEB 서문·T09에 출시 문구 정합성 인계. 기존 Web 유지와 멤버십 전체 재현을 함께 보존하며 제품 코드 미변경 | 경계 명시·문서 검토 완료, 출시 정합성 T09 |
| FS-R10 | 명세의 사회 기능 근거 anchor가 존재하지 않음 | 기존 req-social anchor로 수정하고 전체 링크/anchor 검사 재수행 | 수정·검사 완료 |

발견 항목은 검토 완료 체크 전에 보완했고 해당 행을 검토 대기로 유지했다. 이후 해당 명세·코드·기준이 바뀌면 영향받는 행의 검토를 다시 열고 여기에 원인·수정·재검토 결과를 추가한다.

<a id="validation-results"></a>

## 문서 검사 결과

- 요구 ID 80개: 명세의 고유 절 80개·체크리스트 80개와 일치. 각 절의 6개 필수 필드와 수용 기준 확인.
- Medium F01~F63, 실제 FE 기능 디렉터리 27개, C01~C72 역대조 표 확인. 단순 연결 여부 외에 위 영역별 검토와 발견 사항을 별도 기록.
- 상대 링크/anchor·표 열 수·기존 anchor 보존 검사 통과. 최초 검사에서 FS-R10을 발견해 수정 후 재검사.
- 작업 시작 시 요구사항의 71개 기능·9개 품질 본문 행은 변경하지 않음. 기존 범위 결정과 과거 실행 기록을 보존.
- 작업 시작 대비 추적된 FE·medium·Web 1,151개 파일의 SHA-256 일치. 이번 변경은 AGENT·TODO 문서뿐이며 기존 6개 미커밋 문서 변경을 보존.
- `git diff --check` 통과. 제품 코드 테스트·앱/기기 실행·실제 결제/발송·배포는 이번에 수행하지 않음.

<a id="remaining-work"></a>

## 완료 범위·미해결 사항·다음 작업

전체 기능 71개·공통 품질 9개를 작성하고 위 근거로 문서 검토했다. **현재 자료로 정의할 수 있는 재현 동작에서 열린 명세 결함은 0개**다. 이는 이후 기술 설계·구현에서 새 누락이 없다는 보장이 아니다.

다음 단계의 [T01~T09 DB·API/외부 연동 확인 항목](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#design-handoff)은 기존 요구사항 5절과 WEB·SET 요구에서 이어진다. 실제 상품/가격·공급자 이벤트 적용·권한 검증·통계 이벤트·영속 파일·공개 링크 검증·운영 연락처/공개 문구를 실제 서비스에 연결할 정보가 남아 있다. 현재 동작의 명세 누락이나 지금 답해야 할 새 정책 설문과 구분한다. 자료에 없는 링크 만료/회수 등을 필수 기능으로 추가하지 않았고, 운영 값의 확정이나 상세 설계 완료를 주장하지 않는다.

다음은 서비스 순서 **3번: 전체 DB·API 설계 및 검토**다. 같은 요구 ID와 T 항목을 데이터 관계·명령/조회·권한·오류·중복/충돌·검증 시나리오에 연결한다. 상세 설계·제품 코드 수정·실제 연동은 이번에 시작하지 않았다.



<a id="recheck-20261203"></a>

## 추가 재검토 — 2026-12-03

사용자 요청으로 요구사항 80개와 전체 기능/품질 명세를 다시 읽고 현재 코드·기존 결정을 대조했다. 이전 80/80은 최초 검토 시점의 결과다. 이번에는 아래 17개 ID의 검토를 다시 열어 보완했으며, 관련 코드와 변경 후 명세를 재대조했다. 문서 구조·보존 검사도 통과하여 해당 17개 체크를 다시 완료로 갱신했다. 아래 FS-R11~R21의 11개 보완 묶음은 문서·코드 대조 완료이며 제품 실행 통과를 뜻하지 않는다.

| ID | 영향 요구·발견 | 보완·재대조 근거 |
| --- | --- | --- |
| FS-R11 | AUTH-005: 온보딩 자동 진입/재개 조건과 응답 유실 중 다른 단계 제출 제한이 불명확 | 신규·미완료·가입/started 조건, welcome/membership 생략, 같은 명령 재시도를 구체화. [createOnboardingSession](../FE/src/features/onboarding/createOnboardingSession.ts)·[onboardingSource](../FE/src/features/onboarding/onboardingSource.ts)와 대조. 신규 전용은 FE 근거이며 F53 캡처에서 추정하지 않음. |
| FS-R12 | DISC-001/002/003: 빈 Featured 이동, 탭 초기화, 개인 표시 설정 실패, 검색 정규화·토픽 칩 분기 설명 부족 | [HomeFeedScreen](../FE/src/features/feed/HomeFeedScreen.tsx)·[FollowingFeed](../FE/src/features/community/FollowingFeed.tsx)·[SearchScreen](../FE/src/features/search/SearchScreen.tsx)·[mockSearchSource](../FE/src/features/search/data/mockSearchSource.ts)에서 확인. 일반 조회 실패와 개인 설정 확인 전 결과 접근 차단을 구분. |
| FS-R13 | WRITE-002: Undo/Redo가 저장 버전까지 과거 값으로 되돌리는 것으로 오해 가능 | 내용/선택/서식 복원과 현재 version+1 증가를 분리. [editorHistory](../FE/src/features/editor/editorHistory.ts)와 대조하고 기존 사진 경계·자동 저장 수용 기준 보존. |
| FS-R14 | LIST-004: Undo 복구 순서의 우선순위 부족 | 원래 다음 항목 앞→원래 이전 항목 뒤→원래 index/현재 길이의 작은 위치, 메모 복구·중복 방지 명시. [createUserListStore](../FE/src/features/bookmarks/createUserListStore.ts)의 undoRemove과 대조. |
| FS-R15 | SOC-002/003: 작가/Publication Following을 즉시 토글로 잘못 설명, 차단 시 기존 관계 해제 예외 부족 | 일반 Following은 메뉴 열기, 토픽은 즉시 토글. 차단한 기존 작가는 Unfollow 버튼으로 직접 해제하며 새 Follow는 거부. [FollowControl](../FE/src/features/community/FollowControl.tsx)과 대조하고 COMMON 즉시 제출 설명도 수정. |
| FS-R16 | SOC-005: 댓글 trim과 5,000 길이 검증 순서 모호 | 빈값은 trim 결과, 길이는 trim 전 UTF-16 입력, 저장 때 trim으로 명시. [createMockResponseSource](../FE/src/features/responses/data/createMockResponseSource.ts)의 validateBody/저장과 대조. |
| FS-R17 | NOTI-002/004: Digest 하위 선택·Push/Email의 뒤로가기 목적지 설명 부족 | 임시 선택 취소→부모 설정, Push/Email→Digest, 루트 닫기→시트 종료를 구분. [NotificationSettingsScreen](../FE/src/features/notifications/NotificationSettingsScreen.tsx)의 ScopedDigestSettingsSheet와 대조. |
| FS-R18 | NOTI-003: 권한 조회와 OS 팝업 요청의 자동 실행 여부 불명확 | 진입·복귀·계정 전환은 조회이고 요청은 사용자 행동으로 구분. [NotificationPermissionProvider](../FE/src/features/notifications/NotificationPermissionProvider.tsx)·[권한 설정 화면](../FE/src/features/notifications/NotificationSettingsScreen.tsx)과 대조. |
| FS-R19 | MEDIA-001: loading/error/ended·탐색 경계·background·close 상태 누락 | 중복 준비 방지·오류 재준비·끝에서 다시 재생·0~길이 제한·background 정지/수동 재개·close 초기화 추가. [createListeningStore](../FE/src/features/listening/createListeningStore.ts)·[types](../FE/src/features/listening/types.ts)와 대조. 실제 음원 출력은 후속 검증으로 유지. |
| FS-R20 | WEB-001/003: Launch 세부 경로 누락, 운영자 미설정이면 메일 버튼도 비활성이라는 오류 | Launch 준비 중/Contents·Support 연결, 유효 문의 이메일에 의한 메일 활성과 운영자 표시를 분리. [LaunchPage](../Web/src/features/launch/LaunchPage.tsx)·[ContactForm](../Web/src/features/support/ContactForm.tsx)·[siteConfig](../Web/src/shared/siteConfig.ts)와 대조. |
| FS-R21 | NFR-009·SHARE-002: ‘후속 결정’의 기존 요구 출처가 불분명하고 가정 정책을 새 필수 결정으로 오해 가능 | `git show HEAD:AGENT/DESIGN/REQUIREMENTS.md`의 5절과 현재 문서가 같음을 확인. T01~T08은 기존 5절/H01~H11, T09는 WEB·SET에서 연결. 새 T 분류와 기존 요구 ID를 구분하고 임의 정책 질문을 제거. Friend Link 생성 자격은 본문에서 확정하고 실제 발급/접근 검증만 후속 구현으로 연결. |

원본은 기존 63개 연결을 보존하고, 이번 보완과 관련된 F05·F19·F20·F27·F43·F53·F54·F59의 ANALYSIS 업무 규칙·미수록 경계를 다시 확인했다. [원본 연결표](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md#medium-flows)를 사용했다. 63개 원본 이미지 전수 재검사나 기기 실행을 새로 했다는 뜻은 아니다. F19의 이메일 on 화면을 기본값으로, F43의 최근 10개 발행분을 10일로, F54의 상품 표시를 실제 결제 성공으로 확대하지 않았다.

보완 후에는 공통 탐색 규칙·관련 기능·새 문구를 다시 대조해 일반 Following과 차단 작가 Unfollow 예외, Listen 오류 재준비를 함께 반영했다. 첫 수정본의 표현까지 재확인했으며 요구사항 원문을 바꾸어 모순을 숨기지 않았다.

재검토 검증 결과:

- 요구 ID·명세 고유 절·체크리스트 각각 80개 일치, 필수 6개 필드·80개 작성/검토 체크 확인. 변경 영향 17개에는 이 재검토 기록을 별도로 연결.
- Medium 63개·FE 27개 영역·C72 연결표 유지. 기존 anchor·문서 링크·표 열 수·인코딩·공백 검사 통과.
- 이번 재검토 시작 대비 REQUIREMENTS.md 전체 바이트 동일. FE·medium·Web 1,151개 추적 파일의 SHA-256 동일. 이전 작업의 다른 문서 변경도 그대로 보존.
- 이번 재검토 수정은 기능 명세 색인·상세 명세·체크리스트 12개 Markdown 파일. `git diff --check` 통과, HEAD `3c905ea` 유지. 제품 코드·앱 실행·DB/API 상세 설계·실제 외부 연동 검증·커밋 없음.

이번 대조에서 발견한 명세 결함은 모두 보완했다. 다음 설계에 필요한 실제 설정값·서버/공급자 계약은 위 T 항목에 남아 있으며, 현재 FE의 동작을 다시 선택하도록 요구하는 목록이 아니다. 새 누락이나 기준 변경이 발견되면 같은 ID의 검토를 다시 연다.

<a id="repeat-review-20261203"></a>

## 추가 반복 검토 — 2026-12-03

사용자의 추가 요청으로 80개 검토 체크를 모두 다시 열고 대조한 뒤 완료로 갱신했다. 이번 작업의 기준은 직전 재검토가 끝난 파일 상태와 HEAD `3c905ea`다. 앞 절들의 완료 표시는 당시 검토 이력이며 최신 결과는 이 절과 맨 위 체크리스트를 따른다. 요구사항 원문·제품 코드·원본 자료는 변경하지 않았다.

| 회차 | 대조 범위 | 발견·처리 | 상태 |
| --- | --- | --- | --- |
| 1 | 요구사항 80개와 기능·품질 명세 전체, 현재 FE 처리 코드, 보관된 Medium 63개 ANALYSIS의 업무 규칙·미수록 경계 | FS-R22~R30의 9개 보완 묶음 발견·수정 | 수정 후 재대조로 진행 |
| 2 | 수정 문장과 관련 상태 저장·조회·화면 코드 역대조 | FS-R31~R34의 4개 보완 묶음 추가 발견·수정. 1회차 통계 수정문에 남은 잘못된 추정도 교정 | 수정 후 재대조로 진행 |
| 3 | 수정된 명세의 코드 역대조·관련 기능 간 조건, 문서 구조·파일 보존 예비 검사 | FS-R35~R37의 3개 보완 추가 발견·수정. 공통 재진입 규칙 충돌과 수정문 자체의 구현 경계·기존 표시 설명 교정 | 수정 후 재대조로 진행 |
| 4 | 최종 수정문·연결 기능 재대조, 요구 ID·원본/FE 연결·문서 구조·파일 보존 최종 검사 | 추가 명세 누락·부정확한 설명 발견 0건. 아래 검사 통과 | 문서 검토 완료 |

| ID | 영향 요구·발견 | 보완과 직접 근거 |
| --- | --- | --- |
| FS-R22 | DISC-002: 검색어 지우기와 검색 닫기의 상태 효과가 불명확 | 지우기는 검색 모드·선택 분류 유지, 닫기는 검색 종료·Stories 복원으로 구분. 빈 검색 모드의 Explore topics 표시도 명시. [SearchScreen](../FE/src/features/search/SearchScreen.tsx)·[catalogSearch](../FE/src/features/search/catalogSearch.ts) 대조. |
| FS-R23 | READ-005: 접근 불가 기록 표시와 개인 접근 설정 실패 처리 누락 | Story unavailable 행은 원문 제목 없이 삭제 가능, 접근 설정 실패는 카드 대신 Retry. 삭제 제출과 확정 결과도 구분. [ReadingHistoryList](../FE/src/features/reading-history/ReadingHistoryList.tsx)·[createReadingHistoryStore](../FE/src/features/reading-history/createReadingHistoryStore.ts) 대조. |
| FS-R24 | WRITE-002: Undo 묶음과 조작 비활성 조건 부족 | 같은 필드의 연속 입력 750ms 조건, 구성 중·사진 삽입 대기·발행 진행 상태 제한을 명시. [editorHistory](../FE/src/features/editor/editorHistory.ts)·[StoryEditorScreen](../FE/src/features/editor/StoryEditorScreen.tsx) 대조. |
| FS-R25 | WRITE-004: dirty를 저장 상태값처럼 설명 | dirty 불리언과 idle/pending/saving/saved/error 저장 상태를 분리. [createDraftSession](../FE/src/features/editor/createDraftSession.ts) 대조. |
| FS-R26 | WRITE-005: 발행 토픽 검색·초기 추천·조회 오류와 Save 조건 설명 부족 | 검색 정규화·이름 부분 일치, 빈 검색의 초기 추천 8개, 조회/검색 대기와 선택 ID 검증을 구분. [PublishTopics](../FE/src/features/editor/PublishTopics.tsx) 대조. |
| FS-R27 | SET-001·NFR-003/004: 표시 설정을 알림 설정과 같은 필드별 독립 저장으로 설명 | 표시 설정 전체값의 순차 저장·최신 선택 병합을 명시. 공통 X09는 알림 설정, X13은 표시 설정으로 분리. 메모/순서의 Done 명칭도 정정. [createDisplaySettingsStore](../FE/src/features/settings/createDisplaySettingsStore.ts)·[createNotificationStore](../FE/src/features/notifications/createNotificationStore.ts)·[ListNoteSheet](../FE/src/features/bookmarks/ListNoteSheet.tsx) 대조. |
| FS-R28 | SET-003: 내부 안내 화면과 외부 열기의 실행 시점 혼동 | 설정 메뉴→내부 안내→명시적 외부 열기로 구분하고 복귀 목적지 명시. [SettingsExtrasScreen](../FE/src/features/settings/SettingsExtrasScreen.tsx) 대조. |
| FS-R29 | STATS-002: asOf가 화면 표시값이라는 오류와 null 집계 설명 부족 | asOf는 검증/발행 경과 계산용이고 화면 문구는 Updated daily임을 명시. 전체 null과 일부 null의 합산을 구분. [StoryStatsScreen](../FE/src/features/story-stats/StoryStatsScreen.tsx)·[statsValidation](../FE/src/features/story-stats/statsValidation.ts) 대조. |
| FS-R30 | MEDIA-002: 다운로드 재시도의 사본 재사용·혜택 상실 후 정리 조건 부족 | 동일 목록 내용·버전의 유효 사본만 재사용하고 변경된 내용은 다시 조회. 멤버십 상실 후 다운로드 접근과 기존 사본 제거를 구분. [createDownloadStore](../FE/src/features/downloads/createDownloadStore.ts)·[DownloadProvider](../FE/src/features/downloads/DownloadProvider.tsx) 대조. |
| FS-R31 | STATS-002: 새로고침 중 이전 통계값을 유지한다는 1회차 수정문이 실제 hook과 불일치 | 요청 키가 바뀌면 이전 값 대신 loading, 새 실패는 오류로 표시. 월별/전체 기간은 독립 결과. [useStoryStats](../FE/src/features/story-stats/useStoryStats.ts)와 화면 재대조. |
| FS-R32 | MEDIA-001: 음성 검색 길이와 저장 중 입력 제한 누락 | 100 UTF-16 입력 상한과 저장 중 검색 불가 명시. [ListeningVoicePanel](../FE/src/features/listening/ListeningVoicePanel.tsx)·[listeningOptions](../FE/src/features/listening/listeningOptions.ts) 대조. |
| FS-R33 | SOC-001: 대명사 검색/선택·하위 편집과 저장 중 추가 입력 처리 부족 | 후보 접두 검색·칩 제거·Done의 부모 초안 반영, 중복 제출과 변경 후 재저장을 구분. 차단 작가 소개와 Stories/Lists 접근도 분리. [ProfileEditorSheet](../FE/src/features/profile/ProfileEditorSheet.tsx)·[PronounsEditor](../FE/src/features/profile/PronounsEditor.tsx)·[pronouns](../FE/src/features/profile/pronouns.ts)·[PublicIdentityScreen](../FE/src/features/community/PublicIdentityScreen.tsx) 대조. |
| FS-R34 | NOTI-001: 목적지 종류별 접근 검사와 알림함 재진입을 일괄 설명 | 작가 프로필·목록·글·응답 검사 구분. 같은 세션 재진입은 기존 알림함 사용, 당겨서 새로고침/Retry/새 세션의 조회와 분리. [NotificationsScreen](../FE/src/features/notifications/NotificationsScreen.tsx)·[createNotificationStore](../FE/src/features/notifications/createNotificationStore.ts) 대조. |
| FS-R35 | NFR-004: 모든 재진입을 새 조회로 규정해 NOTI-001의 상태 재사용과 충돌 | 공통 규칙은 소유자·세션·현재 상태 확인, 실제 새 조회 시점은 개별 계약을 따르도록 수정. NOTI-001·SET-004 및 [createNotificationStore](../FE/src/features/notifications/createNotificationStore.ts)의 ensureInbox/activate 대조. |
| FS-R36 | SET-001: 1회차 수정문의 ‘서버에서 읽은’이 현재 mock의 실제 서버 연결을 암시 | 현재 구현의 설정 source 조회로 정정하고 실제 영속 저장 목표 NFR-002와 분리. [createDisplaySettingsStore](../FE/src/features/settings/createDisplaySettingsStore.ts) 대조. |
| FS-R37 | SOC-001: 2회차 수정문에서 공개 작가/Publication의 멤버십 표시 설명이 축약됨 | 기존 표시·소개·회원 이력·웹사이트 연결을 명시적으로 보존. [PublicIdentityScreen](../FE/src/features/community/PublicIdentityScreen.tsx)의 header/About와 수정 전 명세를 역대조. |

FS-R22~R37의 16개 보완 항목은 수정문 자체의 재검토에서 찾은 오류를 포함하며 14개 요구 ID에 영향을 준다. 나머지 66개도 1회차에서 요구사항·해당 기능 명세·연결 근거를 대조했으며, 최종 회차에서 변경 영향과 추적 연결을 다시 확인했다. 변경 없음만으로 자동 완료 처리하지 않았다.

| 대조 영역 | 요구 수 | 이번 확인 내용·근거 연결 |
| --- | --- | --- |
| 인증·온보딩 | 6 | 이메일 입력/검증/복귀·세션·온보딩 재개와 기존 제한. [인증 근거](#review-auth)·AUTH_ONBOARDING 명세 재대조 |
| 멤버십 | 12 | 상품/주기·구매 상태·응답 일치·복원·혜택과 실제 거래 경계. [멤버십 근거](#review-membership)·MEMBERSHIP 명세 재대조 |
| 탐색 | 5 | 홈·토픽·추천·차단·검색 정규화·지우기/닫기. [탐색 근거](#review-discovery)·FS-R22 |
| 읽기 | 5 | 읽기 수준·구절/하이라이트·읽기 기록·삭제/접근 실패. [읽기 근거](#review-reading)·FS-R23 |
| 작성·발행 | 7 | 문서/이미지·Undo·자동 저장·발행 옵션/결과·초안 종결. [작성 근거](#review-writing)·FS-R24~R26 |
| 목록 | 6 | 저장 선택·이름/메모·순서·삭제/Undo·소유/공개 철회. [목록 근거](#review-library)·LIBRARY 명세 재대조 |
| 소통 | 9 | 프로필·팔로우/음소거/차단·박수·응답·토론·신고. [소통 근거](#review-social)·FS-R33/R37 |
| 공유 | 4 | 대상별 공유·Friend 자격·현재 URL과 실제 공개 링크·이미지 자원. [공유 근거](#review-sharing)·SHARING 명세 재대조 |
| 알림·Digest | 4 | 대상별 접근·읽음·조회·수신 설정·권한·Digest 발행분. [알림 근거](#review-notifications)·FS-R34 |
| 미디어 | 4 | 듣기 상태/음성 검색·다운로드 재시도·사본 정리·오프라인/아이콘 경계. [미디어 근거](#review-media)·FS-R30/R32 |
| 설정·통계 | 6 | 표시 저장 방식·외부 이동·통계 집계/미집계·개별 Refresh. [설정·통계 근거](#review-settings-stats)·FS-R27~R29/R31/R36 |
| Web | 3 | 여섯 경로·본문 dialog·언어/테마 저장·문의 이메일 전달/복사. [Web 근거](#review-web)·WEB 명세 재대조 |
| 공통 품질 | 9 | 소유권·상태 수명·확정 시점·재진입·연결 시나리오 X01~X13·기술 확인 출처. [공통 근거](#review-common)·FS-R27/R35 |

원본 재대조는 보관된 Medium 63개 ANALYSIS의 업무 규칙·미수록 경계를 모두 읽는 방식으로 수행했다. 원본 이미지 200개/273단계의 새 전수 관찰이나 Gummble 재조회·기기 실행을 주장하지 않는다. [추적표](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md)의 63개 흐름·FE 27개 기능 영역·기존 C01~C72 연결도 보존했다.

최종 검사 및 보존 결과:

- 요구사항 ID·명세 고유 절·체크리스트 각각 80개 일치. 기능별 필수 6개 필드와 수용 기준, 작성/검토 80개 완료 및 이번 반복 검토 연결 확인.
- 수정문을 직접 코드와 대조한 4회차에서 추가 명세 결함 0건. FS-R22~R37은 모두 보완 후 관련 기능과 다시 대조했으며 이번에 발견한 열린 명세 결함은 0건.
- 상대 링크/anchor·표 열 수·기존 anchor 보존·UTF-8·공백 검사 통과. 보존된 TRACEABILITY 전체 내용과 요구 ID 연결 확인.
- 이번 요청 시작 대비 REQUIREMENTS.md 전체 바이트 동일. FE·medium·Web 1,151개 추적 파일 SHA-256 동일. 기존 미커밋 변경을 포함해 기능 명세/체크리스트 밖의 파일을 보존.
- 이번 수정은 기능 명세 색인·상세 명세·체크리스트 총 10개 Markdown 파일. `git diff --check` 통과, HEAD `3c905ea` 유지.
- 앱/기기 실행·제품 코드 테스트·실제 결제/메일·배포·DB/API 상세 설계·커밋은 수행하지 않음.

현재 자료를 기준으로 발견한 명세 결함은 모두 해결했다. 이후 자료·코드·기술 설계에서 새 문제가 확인되면 영향 ID의 검토를 다시 연다. 기존 T01~T09는 실제 연동을 위한 다음 단계의 구현 정보이며 새 제품 정책을 임의로 정한 항목이 아니다. 다음 작업은 전체 DB·API 설계 및 검토다.
