# 데이터 관계 초안 작성·검토

**3단계 전체 재검토 — 2026-12-05:** 입력 HEAD `3b9b304`, 시작 작업 트리 깨끗함. 작성 80/80·대조 수행 80/80·관계 적합 78/80·조건부 2개(STATS-001/002). 기존 체크를 다시 열어 보완 후 판정했으며 통계의 미확인 집계 관계는 완료 처리하지 않았다. 최신 근거·판정·4단계 인계는 [이번 재검토](#recheck-20261205)에 기록한다. 아래 영역별 진척과 과거 완료 수치는 당시 이력이며 이번 실행 검증 결과가 아니다.

**영역5 영향 재대조 — 2026-12-04:** NOTI001~004·STATS001/002와 AUTH004/SET002/READ001 연결을 [영역5 상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md)에서 확장했다. NOT010 추가로 HTTP115개, NOT07/08·ANA04/05 추가 및 SYS02 채택으로 저장70개(기본68/조건부2)·조회7개다. 새 자료의 작성/재검토 판정은 [영역5 기록](DB_API_DETAIL_CHECKLIST.md#ns-review)을 따른다. 과거 완료 판정으로 새 계약/실제 실행을 자동 완료 처리하지 않는다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../AGENT/PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

최초 기준일: 2026-12-03 · 당시 시작 HEAD: `83432a8` · 상태: 논리 초안 작성 80/80 · 검토 80/80 완료(API 5차 추가 대조 포함)

[데이터 관계 초안](../AGENT/DESIGN/DATA_MODEL.md) · [현재 진행](MEDIUM_PARITY/EXECUTION_PLAN.md#current-progress) · [기능 명세 검토](FUNCTIONAL_SPEC_CHECKLIST.md)

2026-12-05 이전 검토는 [API 5차 대조에 따른 관계 재검토](#api-outline-fifth-review)를 따른다. [앞선 댓글 관계 재검토](#api-outline-recheck)도 보존한다. 앞선 [이력 삭제 경계 재검토](#api-outline-review)도 보존한다. 이전 [사용자 요청 추가 재검토](#recheck-20261203)는 이력으로 보존한다. 아래 최초 작성의 1·2차 검토 및 검사 수치는 당시 이력으로 보존한다.

이번 작업은 전체 기능 명세를 논리 데이터·관계·소유권·수명으로 연결하는 단계다. 테이블 수, DDL, endpoint, 실제 외부 연동 완료를 확정하지 않는다.

## 작업 진행

- [x] 현재 Git 상태, 요구사항·기능 명세 및 Backend/Common/DB 규칙 확인
- [x] FE의 문서·목록·관계·구독·알림 등 데이터 계약과 보관 Medium의 연결 확인
- [x] 논리 데이터 관계·소유권·공개 범위·저장 위치 작성
- [x] 요구사항 80개에 데이터 또는 DB 저장 불필요 사유 연결
- [x] 삭제·공개 철회·중복·동시 변경과 기능 간 모순 검토
- [x] 링크·앵커·요구 ID·제품 파일 보존 검사 및 진행 문서 갱신

<a id="requirements"></a>

## 요구사항별 관계 추적

작성은 관계/저장 불필요 사유와 한계가 문서화됐을 때 표시한다. 검토 [x]는 기능 계약·FE 근거·교차 관계를 대조한 범위에서 논리 관계가 적합하다는 뜻이며 물리/실행 완료가 아니다. 통계 2개는 대조를 수행했지만 집계 관계의 합산/완료 조건이 남아 [ ] 조건부로 유지한다. 아래 후속 항목은 논리 초안의 누락과 DB/API 상세 설계의 남은 작업을 구분한다. 요구 ID의 링크가 원래 기능 계약이다.

| 요구사항 ID·기능명 | 관계 초안·데이터/저장 경계 | 작성 | 검토 | 남은 상세 작업·범위 경계 |
| --- | --- | --- | --- | --- |
| [REQ-AUTH-001 — 가입·로그인 수단](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-001) | [AppUser↔Auth 신원·프로필; 제공자 로그인은 Auth 경계](../AGENT/DESIGN/DATA_MODEL.md#account) | [x] | [x] | T01 실제 인증 계약; [재검토 DM-R12](#recheck-20261203) |
| [REQ-AUTH-002 — 이메일 입력·인증 코드](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-002) | [인증 challenge는 Auth 원본; 앱 OTP 중복 테이블 없음](../AGENT/DESIGN/DATA_MODEL.md#account) | [x] | [x] | T01 코드/만료·시도·발송; [재검토 DM-R12](#recheck-20261203) |
| [REQ-AUTH-003 — 로그인 유도와 원래 맥락 복귀](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-003) | [로그인 복귀 맥락은 세션 임시값; 원래 명령 자동 실행 없음](../AGENT/DESIGN/DATA_MODEL.md#storage) | [x] | [x] | API 인증 후 대상 재검증 |
| [REQ-AUTH-004 — 로그아웃·계정 전환·복원](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004) | [AppUser 원본 유지·세션/개인 캐시 격리](../AGENT/DESIGN/DATA_MODEL.md#account) | [x] | [x] | T01 세션 복원; T06 캐시; [재검토 DM-R12](#recheck-20261203) |
| [REQ-AUTH-005 — 관심사·팔로우·온보딩 재개](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) | [OnboardingProgress+토픽 Follow; 독립 Interest 중복 원본 없음](../AGENT/DESIGN/DATA_MODEL.md#account) | [x] | [x] | T01/T04 단계·관계 재시도; [재검토 DM-R11](#recheck-20261203) |
| [REQ-AUTH-006 — 온보딩 알림 선택](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-006) | [진행의 알림 선택·설치 OS 상태·DeviceRegistration 분리](../AGENT/DESIGN/DATA_MODEL.md#notifications) | [x] | [x] | T01/T05 실제 등록 |
| [REQ-MEM-001 — 멤버십 진입](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-001) | [계정의 공통 EntitlementView와 진입 맥락](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | T03 확정 구독 조회 |
| [REQ-MEM-002 — 플랜·주기·가격 안내](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-002) | [ProductOffer와 임시 등급/주기 선택 분리](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | 실제 상품/가격은 미확정 |
| [REQ-MEM-003 — 실제 구매 대상 검증](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-003) | [ProductOffer·PurchaseOperation 검증 snapshot](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | T03 제공자 상품 대조; [재검토 DM-R07](#recheck-20261203) |
| [REQ-MEM-004 — 구매·성공·환영](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-004) | [구매 명령→검증 거래→Subscription; 성공/welcome은 화면 상태](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | T03 실제 확정 계약; [재검토 DM-R07, DM-R16](#recheck-20261203) |
| [REQ-MEM-005 — 구매 실패·취소·세션 변경](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-005) | [실패/결과 불명 구매 명령·계정 소유·확정 거래 보존](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | T03 취소/재조정; [재검토 DM-R07, DM-R16](#recheck-20261203) |
| [REQ-MEM-006 — 구매 응답과 확정 기록 대조](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-006) | [명령·검증 거래·구독 응답의 같은 확정 근거](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | T03 요청/거래 일치; [재검토 DM-R07, DM-R16](#recheck-20261203) |
| [REQ-MEM-007 — 중복·역순 구매 결과](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-007) | [거래 unique·명령 payload 비교·역순 이벤트 수렴](../AGENT/DESIGN/DATA_MODEL.md#consistency) | [x] | [x] | T03/T08 중복/순서 제약; [재검토 DM-R07, DM-R16](#recheck-20261203) |
| [REQ-MEM-008 — 현재 플랜·변경 제한](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-008) | [현재 구독과 허용된 상품 변경 관계](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | T03 효력/복수 구독 충돌; [재검토 DM-R07](#recheck-20261203) |
| [REQ-MEM-009 — 혜택 자격 검사](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-009) | [EntitlementView; 본인 글 Friend Link 예외](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | 혜택 실행/읽기 자격 검증 |
| [REQ-MEM-010 — 구독 재조회·구매 복원](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-010) | [Subscription·VerifiedTransaction 소유·복원 매핑](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | T03 실제 복원 계약; [재검토 DM-R07](#recheck-20261203) |
| [REQ-MEM-011 — 갱신·해지·만료·환불 결과](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-011) | [ProviderEvent와 구독 계열·효력 시각](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | T03 실제 이벤트 계약 |
| [REQ-MEM-012 — 혜택 설명·현재 읽기 경계](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md#req-mem-012) | [memberOnly 표시와 현재 열람; 설명만 있는 혜택은 새 테이블 없음](../AGENT/DESIGN/DATA_MODEL.md#membership) | [x] | [x] | 새 paywall/정산 제외 |
| [REQ-DISC-001 — 홈 피드와 탭](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-001) | [Story·Follow·DiscoveryPlacement·개인 제외 투영](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T05 전체 조회/페이지 |
| [REQ-DISC-002 — 종류별 검색](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-002) | [다섯 검색 대상 원본과 SearchView; 검색어는 화면값](../AGENT/DESIGN/DATA_MODEL.md#analytics) | [x] | [x] | T05 색인·정규화·정렬 |
| [REQ-DISC-003 — Explore·토픽·큐레이션](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-003) | [Topic·RelatedTopic·Curation·공개 StoryList](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T05 카탈로그/추천 입력 |
| [REQ-DISC-004 — 추천 조정·관심사](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-004) | [Follow/Mute/Block·ReadingHistory 공통 조회](../AGENT/DESIGN/DATA_MODEL.md#community) | [x] | [x] | T04/T05 최신 개인 상태 |
| [REQ-DISC-005 — Show less와 Undo](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md#req-disc-005) | [HiddenStory와 해당 숨김 해제; 원문 삭제 아님](../AGENT/DESIGN/DATA_MODEL.md#community) | [x] | [x] | T04 명령/Undo 계약 |
| [REQ-READ-001 — 본문과 공통 행동](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-001) | [Story·PublishedRevision·작성자/토픽/이미지·읽기 이력](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T02 본문 투영; [재검토 DM-R14](#recheck-20261203) |
| [REQ-READ-002 — 설명 수준과 기본 수준](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-002) | [LevelContent·ReadingPreference; 기사 선택은 임시값](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T02 표현 version; [재검토 DM-R14](#recheck-20261203) |
| [REQ-READ-003 — 개인 하이라이트](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-003) | [Highlight의 계정·글·표현 버전·UTF-16 범위](../AGENT/DESIGN/DATA_MODEL.md#library) | [x] | [x] | T02/T04 선택 무결성; [재검토 DM-R13, DM-R15](#recheck-20261203); [API 5차 관계 재검토 완료](#api-outline-fifth-review) |
| [REQ-READ-004 — 구절 Copy·Respond·Share](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-004) | [선택은 임시; 제출 인용은 ResponseQuote·공유 카드 별개](../AGENT/DESIGN/DATA_MODEL.md#sharing) | [x] | [x] | T02/T07 버전/범위 검증; [재검토 DM-R13](#recheck-20261203); [API 5차 관계 재검토 완료](#api-outline-fifth-review) |
| [REQ-READ-005 — 읽기 기록과 삭제](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md#req-read-005) | [ReadingHistory user+story 최근 방문; 통계와 별도](../AGENT/DESIGN/DATA_MODEL.md#library) | [x] | [x] | T04 삭제/불가 원문·T08 보존; [API-R05 영향 재검토 완료](#api-outline-review) |
| [REQ-WRITE-001 — 문서 입력·서식](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-001) | [Draft 문서 payload·version·이미지/멘션 참조](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T02 문서/저장 형식; [재검토 DM-R13](#recheck-20261203) |
| [REQ-WRITE-002 — Undo/Redo·작성 사진 경계](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-002) | [편집 Undo/Redo는 세션; 복원 문서는 새 version·Asset 수명](../AGENT/DESIGN/DATA_MODEL.md#storage) | [x] | [x] | T02 임시 파일/참조 정리; [재검토 DM-R10](#recheck-20261203) |
| [REQ-WRITE-003 — 사진·멘션 삽입](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-003) | [Asset·DocumentReference의 이미지/멘션 occurrence](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T02 업로드/권한/정리; [재검토 DM-R10](#recheck-20261203) |
| [REQ-WRITE-004 — 자동 저장·초안 목록·재개](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-004) | [소유 Draft 최신 snapshot; dirty/saving은 화면 상태](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T02 version·저장 충돌; [재검토 DM-R10, DM-R13](#recheck-20261203) |
| [REQ-WRITE-005 — 발행 미리보기·옵션](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-005) | [DraftTopic·선택 Publication·unlisted 옵션](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T02 Publication 작성권; [재검토 DM-R13](#recheck-20261203) |
| [REQ-WRITE-006 — 발행 명령·확정 결과](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-006) | [PublishReceipt·Story·PublishedRevision·확정 참조](../AGENT/DESIGN/DATA_MODEL.md#consistency) | [x] | [x] | T02 발행 원자성/조회; [재검토 DM-R10, DM-R13](#recheck-20261203) |
| [REQ-WRITE-007 — 발행 후 초안 종결·노출](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md#req-write-007) | [Draft 종결과 receipt 보존·Story 노출 조건](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T02 늦은 save 차단; [재검토 DM-R10, DM-R13](#recheck-20261203) |
| [REQ-LIST-001 — 글 저장·Save to](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-001) | [StoryList/ListItem이 저장 원본·북마크는 합집합](../AGENT/DESIGN/DATA_MODEL.md#library) | [x] | [x] | T04 부분 소속 변경; [재검토 DM-R06, DM-R11, DM-R16](#recheck-20261203) |
| [REQ-LIST-002 — 목록 생성·메타데이터·삭제](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-002) | [StoryList 종류·소유·이름/설명·삭제 효과](../AGENT/DESIGN/DATA_MODEL.md#library) | [x] | [x] | T04 unique/권한·T08 보존; [재검토 DM-R06](#recheck-20261203) |
| [REQ-LIST-003 — 메모·항목 순서](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-003) | [ListItem의 목록별 note·순서](../AGENT/DESIGN/DATA_MODEL.md#library) | [x] | [x] | T04 순열/동시 수정; [재검토 DM-R06, DM-R11](#recheck-20261203) |
| [REQ-LIST-004 — 항목 제거·Undo](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-004) | [제거 문맥 snapshot과 현재 목록의 중복 없는 복구](../AGENT/DESIGN/DATA_MODEL.md#library) | [x] | [x] | T04 복구 자료 검증; [재검토 DM-R06](#recheck-20261203) |
| [REQ-LIST-005 — 공개 전환·타인 목록 저장](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-005) | [SavedList 참조·공개 철회/재공개 세대](../AGENT/DESIGN/DATA_MODEL.md#library) | [x] | [x] | T04 재공개 자동 부활 방지; [재검토 DM-R16](#recheck-20261203) |
| [REQ-LIST-006 — 목록 소유자·방문자 행동](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md#req-list-006) | [user/publication 소유 XOR·Discussion 대상 관리권](../AGENT/DESIGN/DATA_MODEL.md#library) | [x] | [x] | T04 소유권/FK; [재검토 DM-R06, DM-R16](#recheck-20261203) |
| [REQ-SOC-001 — 프로필 편집·작가 상세·관계 목록](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) | [Profile·공개 신원·Story/목록/관계 투영·프로필 Asset](../AGENT/DESIGN/DATA_MODEL.md#account) | [x] | [x] | T01/T02/T04 공개 표시; [재검토 DM-R10](#recheck-20261203) |
| [REQ-SOC-002 — 팔로우·작가 이메일 구독](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-002) | [Follow typed target·작가 이메일; topic 관심사 공통 원본](../AGENT/DESIGN/DATA_MODEL.md#community) | [x] | [x] | T04 제약/해제 원자성 |
| [REQ-SOC-003 — 음소거·차단·해제](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) | [Mute/Block 별도 개인 관계·하위 스레드 접근 투영](../AGENT/DESIGN/DATA_MODEL.md#community) | [x] | [x] | [API 추가 대조](#api-outline-recheck) 완료: 직접 부모/조상·개인 Block·hidden 경계. 상세 인계 T04/T08. |
| [REQ-SOC-004 — 글·목록 박수](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-004) | [ClapContribution 계정+대상 0..50·집계](../AGENT/DESIGN/DATA_MODEL.md#community) | [x] | [x] | T04 증가/중복/전체 취소; [재검토 DM-R16](#recheck-20261203) |
| [REQ-SOC-005 — 댓글·답글 작성·정렬·편집·삭제](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) | [Discussion·Response 부모/작성자·ResponseQuote·삭제 자리](../AGENT/DESIGN/DATA_MODEL.md#community) | [x] | [x] | [API 추가 대조](#api-outline-recheck) 완료: 직접 부모/조상·개인 Block·hidden 경계. 상세 인계 T04/T08. |
| [REQ-SOC-006 — 토론 관리·이용 원칙](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-006) | [토론 상태·개별 숨김·소유자와 작성자 권한 구분](../AGENT/DESIGN/DATA_MODEL.md#community) | [x] | [x] | [API 추가 대조](#api-outline-recheck) 완료: 직접 부모/조상·개인 Block·hidden 경계. 상세 인계 T04/T08. |
| [REQ-SOC-007 — 신고·선택적 차단](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) | [Report와 선택적 Block을 함께 확정](../AGENT/DESIGN/DATA_MODEL.md#consistency) | [x] | [x] | T04 신고 재시도/원자성; [재검토 DM-R08, DM-R16](#recheck-20261203) |
| [REQ-SOC-008 — 댓글·답글 반응](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-008) | [ResponseReaction 계정별 on/off; 박수와 독립](../AGENT/DESIGN/DATA_MODEL.md#community) | [x] | [x] | T04 삭제/숨김 접근 검증 |
| [REQ-SOC-009 — 긴 댓글·답글 펼침](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-009) | [Read more/답글 펼침·개수는 화면 상태; 원본 Response 유지](../AGENT/DESIGN/DATA_MODEL.md#storage) | [x] | [x] | [API 추가 대조](#api-outline-recheck) 완료: 직접 부모/조상·개인 Block·hidden 경계. 상세 인계 T04/T08. |
| [REQ-SHARE-001 — 대상별 링크·OS 공유](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-001) | [ShareAddress·typed 대상·현재 공개 범위](../AGENT/DESIGN/DATA_MODEL.md#sharing) | [x] | [x] | T07 실제 주소/경로; [재검토 DM-R13, DM-R16](#recheck-20261203) |
| [REQ-SHARE-002 — Friend Link 자격](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-002) | [FriendLinkGrant의 발급자·Story·자격 근거](../AGENT/DESIGN/DATA_MODEL.md#sharing) | [x] | [x] | T07 실제 발급/검증 방식 |
| [REQ-SHARE-003 — 링크 열기·현재 권한](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-003) | [현재 존재/공개·차단·소유권 재검증](../AGENT/DESIGN/DATA_MODEL.md#sharing) | [x] | [x] | T07 대상 해석/접근; [재검토 DM-R16](#recheck-20261203) |
| [REQ-SHARE-004 — 카드 미리보기·색상·이미지 저장](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md#req-share-004) | [QuoteShareValue·ShareImageFile; 색상은 임시값](../AGENT/DESIGN/DATA_MODEL.md#sharing) | [x] | [x] | T06 임시/OS 파일 수명; [재검토 DM-R13](#recheck-20261203) |
| [REQ-NOTI-001 — 알림함·대상 이동·읽음](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-001) | [Notification의 recipient+eventId·목적지·읽음](../AGENT/DESIGN/DATA_MODEL.md#notifications) | [x] | [x] | T05 목적지 무결성/전송; [재검토 DM-R16](#recheck-20261203) |
| [REQ-NOTI-002 — 푸시·이메일·Digest 선호](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-002) | [NotificationPreference 필드별 저장·두 빈도 분리](../AGENT/DESIGN/DATA_MODEL.md#notifications) | [x] | [x] | T05 저장/발송 판정 |
| [REQ-NOTI-003 — 기기 알림 권한·실제 수신 경계](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-003) | [DeviceRegistration·OS 권한·DeliveryAttempt](../AGENT/DESIGN/DATA_MODEL.md#notifications) | [x] | [x] | T05 토큰/채널·계정 전환 |
| [REQ-NOTI-004 — Digest 최근 발행분·날짜 선택](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md#req-noti-004) | [개인 DigestIssue·순서 있는 DigestEntry](../AGENT/DESIGN/DATA_MODEL.md#notifications) | [x] | [x] | T05 발행 편성/전송/보존 |
| [REQ-MEDIA-001 — 글 듣기·재생 제어·옵션](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-001) | [AudioResource·PlaybackSession·선택 표현 version](../AGENT/DESIGN/DATA_MODEL.md#media) | [x] | [x] | T06 실제 음원/voice |
| [REQ-MEDIA-002 — 목록 다운로드 관리](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-002) | [설치/계정/목록 DownloadManifest와 Entry·본문/파일 version](../AGENT/DESIGN/DATA_MODEL.md#media) | [x] | [x] | T06 저장/재시도/정리; [재검토 DM-R16](#recheck-20261203) |
| [REQ-MEDIA-003 — 영속 오프라인 읽기](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-003) | [영속 기기 사본·검증된 자격 근거·접근 재조정](../AGENT/DESIGN/DATA_MODEL.md#media) | [x] | [x] | T06 오프라인 검증 방식; [재검토 DM-R10, DM-R16](#recheck-20261203) |
| [REQ-MEDIA-004 — Friend 커스텀 앱 아이콘](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md#req-media-004) | [InstalledAppState 실제 아이콘·Friend 자격](../AGENT/DESIGN/DATA_MODEL.md#media) | [x] | [x] | T06 플랫폼 적용 확인 |
| [REQ-SET-001 — 앱·본문 표시 설정](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-001) | [DisplayPreference 전체 snapshot·guest 로컬 값](../AGENT/DESIGN/DATA_MODEL.md#account) | [x] | [x] | T08 version/저장 병합; [재검토 DM-R15](#recheck-20261203) |
| [REQ-SET-002 — 계정 정보·관계 설정](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002) | [Profile/Auth 신원·수신/차단 관계; Facebook 제외](../AGENT/DESIGN/DATA_MODEL.md#account) | [x] | [x] | T01 인증 신원/프로필 경계; Facebook/P01 N/A. [DM-R19](#recheck-20261205) |
| [REQ-SET-003 — Help·Terms·Privacy·앱 평가](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-003) | [허용 목적지 설정과 내부 안내; 별도 개인 데이터 쓰기 없음](../AGENT/DESIGN/DATA_MODEL.md#web) | [x] | [x] | T09 실제 서비스 URL |
| [REQ-SET-004 — More app controls](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-004) | [OS 설정/앱 알림/아이콘 목적지; 계정 초기화 명령 없음](../AGENT/DESIGN/DATA_MODEL.md#media) | [x] | [x] | T06 플랫폼 어댑터 |
| [REQ-STATS-001 — 본인 글 Monthly·Lifetime 통계](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001) | [작성자 소유·측정 주장/인정·집계/조회 투영 분리](../AGENT/DESIGN/DATA_MODEL.md#analytics) | [x] | [ ] 조건부·대조 완료 | T05 5초/30초 인정 구현·독자 식별·합산 범위. [DM-R17/18](#recheck-20261205) |
| [REQ-STATS-002 — 집계 기간·0·미집계·새로고침](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-002) | [전송/독자 중복·Coverage/manifest·세대·미집계 null/0](../AGENT/DESIGN/DATA_MODEL.md#analytics) | [x] | [ ] 조건부·대조 완료 | T05/T08 시간 누적·일 경계·완료·늦은 입력/재집계·보존. [DM-R17/18](#recheck-20261205) |
| [REQ-WEB-001 — 홈·Contents·Launch·정책·Support](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-001) | [기존 정적 경로/안내/더미 콘텐츠; 서버 Story 쓰기 없음](../AGENT/DESIGN/DATA_MODEL.md#web) | [x] | [x] | T09 정책/출시 설정 |
| [REQ-WEB-002 — 푸터 언어·테마](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-002) | [브라우저 ko/en·테마; AppUser 설정과 별개](../AGENT/DESIGN/DATA_MODEL.md#web) | [x] | [x] | 제품 기능 변경 없음 |
| [REQ-WEB-003 — 문의 작성·메일 전달·삭제 안내](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md#req-web-003) | [브라우저 폼→메일/복사; 문의/삭제 신청 테이블 없음](../AGENT/DESIGN/DATA_MODEL.md#web) | [x] | [x] | T09 운영 연락처 |
| [NFR-001 — 인증·소유권·공개 범위·자격](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-001) | [각 객체의 소유자/수신자·typed 대상·공개/자격](../AGENT/DESIGN/DATA_MODEL.md#ownership) | [x] | [x] | [API 추가 대조](#api-outline-recheck) 완료: 직접 부모/조상·개인 Block·hidden 경계. 상세 인계 T04/T08.; [API 5차 관계 재검토 완료](#api-outline-fifth-review) |
| [NFR-002 — 확정 데이터·임시 상태·설치 상태](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-002) | [서버 확정·화면 임시·설치/브라우저 데이터 분리](../AGENT/DESIGN/DATA_MODEL.md#storage) | [x] | [x] | T06/T08 영속성·보존; [재검토 DM-R09, DM-R14, DM-R15](#recheck-20261203); [API-R05 영향 재검토 완료](#api-outline-review); [API 5차 관계 재검토 완료](#api-outline-fifth-review) |
| [NFR-003 — 중복·동시 수정·응답 유실](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-003) | [명령 식별·unique·version·receipt·이벤트 근거](../AGENT/DESIGN/DATA_MODEL.md#consistency) | [x] | [x] | T08 SQL/동시성/재처리; [재검토 DM-R07, DM-R08, DM-R10, DM-R11, DM-R13, DM-R16](#recheck-20261203); [API-R05 영향 재검토 완료](#api-outline-review); [API 5차 관계 재검토 완료](#api-outline-fifth-review) |
| [NFR-004 — 로딩·오류·취소·복귀](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-004) | [pending/결과 불명과 확정 데이터 분리](../AGENT/DESIGN/DATA_MODEL.md#consistency) | [x] | [x] | API 오류/복귀/재조회; [재검토 DM-R11](#recheck-20261203) |
| [NFR-005 — 본문·선택·파일 수명](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-005) | [본문 표현 version·Asset/Reference·임시/확정/기기 파일](../AGENT/DESIGN/DATA_MODEL.md#content) | [x] | [x] | T02/T06 참조/파일 정리; [재검토 DM-R10, DM-R13](#recheck-20261203); [API 5차 관계 재검토 완료](#api-outline-fifth-review) |
| [NFR-006 — iOS·Android·접근성](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-006) | [설치 상태/OS 효과와 계정 데이터 분리](../AGENT/DESIGN/DATA_MODEL.md#media) | [x] | [x] | 후속 iOS/Android 실제 검증 |
| [NFR-007 — 결과 추적·민감 정보 보호](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-007) | [명령/이벤트의 결과·상관 식별; 민감 payload 로그 제외](../AGENT/DESIGN/DATA_MODEL.md#consistency) | [x] | [x] | T08 로그 접근/보존 |
| [NFR-008 — 성능·호환·복구 조건](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-008) | [query/index·문서 호환·복구는 물리/API 설계에서 구체화](../AGENT/DESIGN/DATA_MODEL.md#decisions) | [x] | [x] | T08 부하/마이그레이션; [API-R05 영향 재검토 완료](#api-outline-review) |
| [NFR-009 — 명세·mock·제품·외부 증거 구분](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-009) | [요구→명세→관계와 변경 영향/검토 재개 연결](../AGENT/DESIGN/DATA_MODEL.md#review) | [x] | [x] | API·DDL·실행 근거 후속 |

<a id="recheck-20261205"></a>

## 전체 데이터 관계 재검토 — 2026-12-05

입력 HEAD `3b9b304`, 시작 작업 트리 깨끗함. 추적 파일 1,344개의 SHA-256을 수정 전에 확보했다. [최신 요구사항](../AGENT/DESIGN/REQUIREMENTS.md), [1단계 결과](REQUIREMENTS_01_RESULT.md#review-20261205), [기능 명세와 하위 문서](../AGENT/DESIGN/FUNCTIONAL_SPEC.md), [2단계 결과·인계](FUNCTIONAL_SPEC_CHECKLIST.md#handoff-20261205), [범위](../AGENT/PROJECT_SCOPE.md)와 관계 문서의 Common/Backend/DB 규칙을 적용했다. 기능 71개·품질 9개 전부를 대상으로 기존 검토 80개를 다시 열고, SET-002·STATS-001/002의 작성도 재개했다. 상세 설계는 기존 연결과 영향 확인에만 사용했다.

### 직접 근거와 전체 요구 대조

각 행의 요구 ID 범위는 빠짐없는 포함 범위다. 개별 판정·관계 링크는 [80개 추적표](#requirements)에 유지한다. 대상 종류/식별·필수/선택·중복·소유/권한·확정 시점·삭제/철회·재전송/경쟁·외부 효과를 관계 본문과 양방향 대조했다. 화면 동작은 FE 처리와 보관 관찰을 근거로 삼고, 실제 Auth 신원 매핑·영수증·집계 원본 등 FE mock에 없는 서버 구조는 동작을 보존하기 위한 기술 제안으로 판정했다.

| 요구 ID 범위·개수 | 직접 FE 근거와 확인한 관계/저장 경계 | 판정·후속 |
| --- | --- | --- |
| AUTH-001~006 · 6 | [인증](../FE/src/features/auth/createAuthStore.ts), [인증 타입](../FE/src/features/auth/types.ts), [온보딩](../FE/src/features/onboarding/OnboardingScreen.tsx): 인증/프로필 구분, 복귀 문맥은 세션, topic Follow 개별 확정 후 진행 저장, 계정/OS 알림 구분 | 기존 관계 유지. 실제 subject·challenge·세션 계약 T01 |
| MEM-001~012 · 12 | [상품/혜택 타입](../FE/src/features/membership/types.ts), [구매 처리](../FE/src/features/membership/createMockMembershipSource.ts), [세션 테스트](../FE/src/features/membership/createMembershipSession.test.ts): 임시 플랜/요청/확정 기록/현재 혜택 구분, 응답 소유 대조·중복·역순·복원 | 기존 기술 관계 유지. 실제 거래·구독 계열·공급자 효력은 T03 |
| DISC-001~005 · 5 | [토픽](../FE/src/features/topics/types.ts), [검색](../FE/src/features/search/data/mockSearchSource.ts), [추천](../FE/src/features/recommendations/createRecommendationStore.ts): typed 대상·관련 토픽·큐레이션·순서, 검색/피드는 투영, Follow/Mute/Block/HiddenStory 분리 | 기존 관계 유지. 추천/검색 입력·정렬/페이지 기술 계약 T04/T05 |
| READ-001~005 · 5 | [본문](../FE/src/features/article/types.ts), [강조](../FE/src/features/highlights/createHighlightStore.ts), [이력](../FE/src/features/reading-history/createReadingHistoryStore.ts): 표현 version·UTF-16·개인 snapshot, 선택/기본 수준 구분, History 삭제 경계와 측정 독립 | 기존 관계 유지. 파일/표현·삭제 재시도 T02/T04/T06 |
| WRITE-001~007 · 7 | [문서](../FE/src/features/editor/editorModel.ts), [발행/저장](../FE/src/features/editor/draftSource.ts), [파일 수명 테스트](../FE/src/features/editor/createDeviceEditorImageSource.test.tsx): 같은 초안 receipt·봉인, 늦은 save 차단, 불변 공개 snapshot·이미지/멘션 참조, Publication 권한 | 기존 관계 유지. 발행 글 재편집/삭제 기능 추가 없음. 실제 원자성/파일 정리 T02 |
| LIST-001~006 · 6 | [소유 목록](../FE/src/features/bookmarks/createUserListStore.ts), [목록 source](../FE/src/features/bookmarks/data/createMockUserListSource.ts), [타인 저장 source](../FE/src/features/public-lists/data/createMockPublicListSource.ts), [공개 alias](../FE/src/features/public-lists/ownedPublicList.ts): per-list Save to, note/순서, Remove/Undo, private→public 저장 부활 금지 | 기존 관계 유지. 삭제/Undo 수명·동시성은 T04/T08, 기기 파일은 별도 |
| SOC-001~009 · 9 | [관계 타입](../FE/src/features/community/types.ts), [박수 source](../FE/src/features/reactions/data/createMockClapSource.ts), [댓글 source](../FE/src/features/responses/data/createMockResponseSource.ts), [가시성](../FE/src/features/responses/responseVisibility.ts), [신고](../FE/src/features/moderation/createModerationStore.ts): typed Follow·50회 기여/응답 반응, 삭제 자리·직접 부모·개인 Block/토론 상태·신고 결과 | 기존 관계 유지. 보관 집계 숫자로 사용자를 생성하지 않음. 실제 제약·보존 T04/T08 |
| SHARE-001~004 · 4 | [공유 타입](../FE/src/features/sharing/types.ts): 대상+권한으로 주소 해석, Friend 자격/작성자 예외, 인용 임시값·실제 댓글 인용·OS 저장 파일 구분 | 기존 관계 유지. 단순 Copy/OS Share마다 업무 행 불필요. 실제 링크/파일 T06/T07 |
| NOTI-001~004 · 4 | [알림 타입](../FE/src/features/notifications/types.ts), [알림 store](../FE/src/features/notifications/createNotificationStore.ts), [Digest store](../FE/src/features/digest/createDigestStore.ts): recipient/actor/target/eventId·읽음, 17개 필드별 선호·OS/기기 등록·발송 독립, 최신 10호 조회 | 기존 관계 유지·후속 요약의 Digest 선택성 표기 일치. 발송/편성/기기/보존 T05/T08 |
| MEDIA-001~004 · 4 | [다운로드 타입](../FE/src/features/downloads/types.ts), [사본 store](../FE/src/features/downloads/createDownloadStore.ts), [듣기](../FE/src/features/listening/createListeningStore.ts), [아이콘](../FE/src/features/app-icon/createAppIconStore.ts): 계정/설치/본문 version·manifest, 수동 다시 받기, 자격 상실과 사본 제거, OS 적용 | 기존 관계 유지. 실제 음원/영속 파일/OS·오프라인 권한 T06 |
| SET-001~004 · 4 | [읽기 설정](../FE/src/features/settings/createReadingSettingsStore.ts), [최신 SET-002](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)와 사용자 범위 결정: 전체 표시 snapshot, 인증 이메일/표시 이름/수신·차단, 외부 안내·OS 이동 | SET-002 보완, 나머지 유지. Facebook/P01 제외. 메뉴 이동만으로 새 쓰기 원본 없음 |
| STATS-001~002 · 2 | [통계 source](../FE/src/features/story-stats/createMockStoryStatsSource.ts), [검증](../FE/src/features/story-stats/statsValidation.ts), [테스트](../FE/src/features/story-stats/storyStats.test.ts), [화면](../FE/src/features/story-stats/StoryStatsScreen.tsx): 작성자별 Public/Unlisted, UTC·합계·0/null·정렬·조회, fixture는 실제 측정 아님 | 두 항목 보완·조건부 유지. 공개 정의와 내부 식별/중복/완료·수명 미결 분리 |
| WEB-001~003 · 3 | [Web 앱](../Web/src/app/App.tsx)와 기존 정적 페이지/문의 처리: 안내·더미 콘텐츠·ko/en/테마·mailto/복사 | 기존 무저장 경계 유지. SupportTicket/탈퇴/새 Web 결제 추가 없음; T09 |
| NFR-001~009 · 9 | 위 FE 소유/세션·명령·버전·파일 근거와 [공통 수용 기준](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md): 서버 원본/화면 임시/설치 상태, 권한·민감정보·재시도·복구 경계 | 공통 9개 재대조. 논리 관계/인계 적합성과 물리·성능·접근성·기기 검증 구분 |

보관 medium **63개 ANALYSIS의 관찰된 상태/값·근거 한계와 미수록 분기**를 전체 대조했다. [추적 색인](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md)의 흐름/FE 영역 연결도 확인했다. 발행·목록 비공개/삭제·댓글·Digest와 같은 화면 관찰은 서버 성공/실제 영속성의 증거로 사용하지 않았다. 이번에 직접 연 원본 이미지는 F63 [Monthly](<../medium/flows/Profile/Story stats/screens/02_sc_eece99396c944a4fac5e50820715f00a.png>)와 [Lifetime](<../medium/flows/Profile/Story stats/screens/04_sc_c6580d2d071a4f079981013ccc658af4.png>) **2장**이다. UTC·Updated daily와 두 지표를 확인했으며, 모든 원본 이미지를 다시 검토했다고 주장하지 않는다. 보관 월간 11/2와 글별 0/0 차이의 원인은 여전히 미확인이다.

### 발견 사항·수정 전후·선택 이유

| ID·분류 | 수정 전 → 보완 | 영향·대안·판정 |
| --- | --- | --- |
| DM-R17 · 기존 근거 누락/잘못된 해석 | MeasurementInput을 이미 인정된 사실로 설명하고 체류 기준을 전부 미정으로 남김 → 5초/30초 공개 정의 반영, 주장·receipt·검증된 인정·집계 투영 구분 | STATS-001/002·READ-001/005·NOTI-001·NFR-002/003/007/009 재대조. 기존 이름 재사용. 입력 직접 가산 대안은 검증/중복 경계를 잃으므로 채택하지 않음 |
| DM-R18 · 기술 설계의 근거/조건 누락 | 글별 수치 합산과 완료 범위만 설명 → 작성자/독자, 전송 중복/독자·일 중복, 정확한 합산 범위 미확인, 같은 집계 세대·빈 글 manifest·늦은 입력/재집계·삭제/보존 근거를 분리 | FE fixture의 작성자 키를 운영 독자 키로 쓰지 않음. 스칼라 카운터만 보존하는 대안은 재판정/재집계 근거를 잃음. 검증 비용은 남기되 화면 합계·0/null 의미는 유지. 실제 구현은 T05/T08 |
| DM-R19 · 범위 결정 미전파 | SET-002 추적표에 Facebook·ExternalConnection·실제 연결 잔여가 남음 → 계정 정보·수신/차단 관계로 정정, account/T01의 모호한 외부 연결 표현 정리 | 최신 사용자 결정 전파. Auth 신원 매핑·프로필은 유지, 과거 Facebook 이력은 보관. 새 결정 요청/제품 코드 제거 작업은 하지 않음 |
| DM-R20 · 검토/진척 기록 혼동 | 오래된 ‘최신 검토’와 ‘다음 상세/통합’ 표현 → 이번 80개 재검토와 다음 4단계 API 재검토를 명시 | 과거 상세 작성/집계 기록은 삭제하지 않음. 다른 단계의 완료/조건부 판정에 영향 없음 |
| DM-R21 · 본문/후속 요약 선택성 | Digest의 본문/ERD는 항목 0..N이나 후속 요약은 1:N 약기 → 1 → 0..N으로 일치 | FE Digest 배열 검증은 빈 배열을 배제하지 않음. 빈 issue를 반드시 생성한다는 정책을 추가하지 않으며 발행 편성은 미확인 유지 |

추가 기능/불필요한 데이터 여부도 역대조했다. 수동 초안 삭제·발행 글 수정/삭제·새 paywall·문의/탈퇴 접수·공유 이력·모든 토글용 범용 명령 테이블은 추가하지 않는다. Auth/AppUser 분리·PublishReceipt·종결 표식·불변 본문 참조·구독/거래/자격 분리·외부 효과 기록은 기존 동작을 지키기 위한 **내부 기술 설계**이며 Medium 내부 테이블을 확인했다는 뜻이 아니다. 기존 기본 Reading list/목록 note·순서/댓글 삭제 자리 등 근거가 있는 기능을 새 정책 대기로 되돌리지 않았다.

### 공식 자료·공개 한계

| 직접 확인 자료·확인일 | 플랫폼·적용 범위 | 로컬 차이·확인할 수 없는 것 |
| --- | --- | --- |
| [Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats) · 2026-12-05, 문서 갱신 2026-11-13 | Web/App. 5초/30초와 사용자/일 중복 제거 의미로 로컬 공백 보완 | 현재 공식 갱신 간격/추가 지표는 로컬에 도입하지 않음. 독자 식별·정확한 글별/총괄 중복 범위·일 경계·내부 스키마 미확인 |
| [Stats FAQ](https://help.medium.com/hc/en-us/articles/360024113314-Frequently-asked-questions-about-Medium-Stats) · 2026-12-05, 문서 갱신 2026-11-13 | 통계 공통. 단기 값과 중복/오류 정리 후 값의 차이 | 특정 마감/완료 SLA·재집계 가능 기간·자료 보존 기간을 제공하지 않음. 원본/집계 분리는 우리 논리 제안 |

위 자료 밖의 이전 공식 조사 기록은 해당 단계의 날짜·범위 그대로 참조했다. 이번에 모든 공급자 계약을 재검증한 것으로 계산하지 않는다. 확인 가능한 공개 정의를 새 사용자 제품 선택으로 돌리지 않았다.

<a id="handoff-20261205"></a>

### 남은 미확인 범위와 4단계 인계

| 구분 | 남은 내용·영향 | 다음 대조 범위 |
| --- | --- | --- |
| 내부 기술 계약 | 검증된 독자/guest 식별·시간 누적·비활성/재진입·전송 범위·정확한 중복 키/일 경계·월간/누적 합산·입력 완료·늦은 입력/재집계 | STA001~003의 조회/접수/인정·완료 설명. 정의 반영과 실제 수집기/영속 키/계수 성공은 별개 |
| 공개 자료 한계 | tailored·수신자 선정·Digest 편성/실제 발송 일정, 알림·발송·측정 자료의 보존/폐기, 자기 글/봇/오디오 인정의 정확한 범위 | T05/T08 및 NS-U01/02/03. 최근 10호·fixture 500개·예시 날짜로 TTL을 만들지 않음. 기술 재시도/만료 수명과 제품 보존 분리 |
| 기존 기능 연결 | 발행/자동 저장 종결·자료 참조, Save to 부분 확정·목록 private/republic·Undo, 댓글 부모/조상/토론/차단, 구매/검증 거래/자격, 선호/기기 binding/발송 | API 윤곽의 command/result/조회 권한·취소/결과 불명·버전/세션·참조 관계를 기존 FE 근거와 다시 대조. 상세 설계의 설명을 정답으로 대용하지 않음 |
| 공급자·실행 | 인증/콜백/메일, 상품·지역 가격·거래·갱신/복원, 실제 음성/파일·토큰/권한·기기·링크·성능/복구 | T01~T09·CA-P03/MM-P01/MM-U01 등 기존 잔여 유지. 실제 외부 연동 또는 물리 제약 성공 증거 없음 |
| 다른 단계 영향 | 1~2단계의 새 기능/요구 변경 필요는 발견하지 못함. 4~5단계에는 최신 통계 정의 및 주장/인정·집계 조건 전파 필요 | NS-F20/21·ANA03/04·STA003의 과거 ‘공식 정의 미채택’ 등 후속 재검토. NS-F12/17/22와 다른 영역 조건부를 완료로 바꾸지 않음 |

**다음에 진행 가능한 범위:** 전체 80개를 입력으로 **4단계 API 윤곽 재검토**를 시작할 수 있다. 통계도 공개 정의·기존 조회/표시·필요한 논리 역할을 기준으로 대조할 수 있으나, 미확인 키/인정/완료/수명 조건은 조건부로 유지해야 한다. 전체 DDL·최종 OpenAPI 통합 착수/완료를 승인하는 판정은 아니다. 이번 문서 검토를 막는 새 사용자 결정 충돌은 발견하지 않았다.

### 수정 후 별도 검토

1회차의 원본/명세→관계 대조 뒤, 2회차는 관계→FE/보관 medium/최신 명세로 역대조했다. 요구 80개, 논리 책임 표와 5개 ERD, 후속 상세 연결 설명을 다시 확인했다. 구조가 유지된 항목도 이전 완료 표시에 의존하지 않고 아래 교차 조건을 대조했다.

| 조건 | 재검토 결과·한계 |
| --- | --- |
| 식별/개수/소유 | Auth subject 1→0..1 AppUser와 Profile 1:1, List 소유자 XOR·Discussion 대상 XOR·같은 토론 부모, receipt의 소유 초안/확정 Story, 문서 참조의 소유/대상 XOR 유지. Digest/빈 통계 manifest의 선택성 요약을 보완 |
| 중복/응답 유실/늦은 결과 | 발행 receipt/종결·구매 요청/검증 거래·신고 당시 결과·목록 tombstone/Undo 범위 유지. 측정 receipt 재전송과 독자/일 중복을 분리. FE 로컬 카운터를 영속 전역 키로 채택하지 않음 |
| 계정 전환 | 개인 상태/임시 화면/기기 사본 격리, 현재 기기 수신 계정 0..1, 늦은 이전 계정 결과 차단. OS 권한과 계정 선호를 동일한 사실로 저장하지 않음 |
| 삭제/철회 | private→public 이후 SavedList 자동 복구 없음. 목록/항목/원문/오프라인 파일의 서로 다른 삭제, 직접 삭제 부모 답글 금지와 정상 자식 보존, 개인 Block과 전역 토론 hidden 분리. 실제 FK/cascade는 미검증 |
| 늦은 측정/재집계/완료 | 주장 접수는 인정/완료가 아님. 같은 인정 재가산·서로 다른 집계 세대/대상 혼합 금지. 빈 글 집합/행 부재와 확정 0·미집계를 구분. 5초/30초 경계·일 경계의 실제 실행은 미검증 |
| 수명/외부 효과 | 이력 삭제와 통계 자료 삭제 독립, 사본 Undo가 삭제 파일을 복구하지 않음, 최근 10호 조회와 자료 보존 독립. DB 확정과 외부 전달/구매/OS 성공은 원자적이라고 가정하지 않음 |

**최종 판정:** 작성 80/80, 대조 수행 80/80(기능 71·품질 9), 관계 적합 78/80(기능 69·품질 9), 조건부 2개(STATS-001/002). 80개 추적 행 중 관계/후속 설명을 수정한 것은 SET-002·STATS-001/002의 3개이며 나머지 77개 추적 설명은 보존했다. 조건부는 제품 정책 선택 요청이 아니라 실제 독자 중복 범위에 따른 합산 관계·완료 근거가 아직 확정되지 않았다는 판정이다. 공급자/물리/실행 잔여가 있는 다른 행의 [x]도 그 잔여 완료를 뜻하지 않는다.

정적 검사: 수정 문서 2개의 로컬 링크/앵커 430개, 표 27개, 기존 명시 앵커 25개 보존, 요구 ID 80개 일치·중복 없음, ERD 5개/관계선 50개 구조·본문 대조, `git diff --check` 통과. ERD 렌더링이나 물리 제약 실행 검사가 아니다. 추적 파일 1,344개 중 대상 2개만 변경했고 나머지 1,342개 및 FE·medium·Web 1,151개는 시작 해시와 일치한다. 별도 검토에서 Digest 요약 선택성·측정 내부 자료 조회 경계를 보완하고 잘못 기재한 Web 근거 경로를 수정한 뒤 영향 범위를 다시 확인했다. **명시한 조건부/미확인 범위 외에 추가 오류·누락은 이번 확인 범위에서 발견하지 못했다.**

제품 테스트는 코드를 읽었으며 이번에 실행하지 않았다. 문서 검사와 실제 DB·공급자·OS·발송·측정 검증은 별개다. 1~2·4~5단계 문서/독립 잔여, 제품 코드·환경·실제 DB·공급자 설정은 변경하지 않았고, 물리 설계·DDL·최종 OpenAPI·외부 문의/발송·Git 커밋/push도 수행하지 않았다.

<a id="review-evidence"></a>

## 작성·검토 근거 — 2026-12-03

시작 시 `main`, HEAD `83432a8709ca83effde457804f2ab8386a4c8d88`, 미커밋 변경 없음이었다. 현재 REQUIREMENTS의 기능 71개·품질 9개, 기능 명세 13개 영역 문서와 대조 색인을 입력으로 사용했다. Backend/Common/DB 규칙을 적용하고 실제 FE의 데이터 타입·저장/권한 처리를 확인했다. Medium 63개 흐름은 기존 명세의 원본 연결을 이어받고, 발행·Library 원본 ANALYSIS에서 관찰/실행 미확인 경계를 다시 확인했다. 63개 원본 이미지 전체를 다시 보거나 Gummble/공식 사이트를 새 조회한 작업은 아니다.

주요 코드 근거는 관계 초안의 각 절에 연결했다. 특히 다음을 실제 코드와 직접 대조했다.

| 근거 | 이번 관계 검토에서 확인한 사실 |
| --- | --- |
| [onboardingSource](../FE/src/features/onboarding/onboardingSource.ts), [OnboardingScreen](../FE/src/features/onboarding/OnboardingScreen.tsx) | 진행 version/단계·알림 선택, 관심사를 Follow로 개별 저장한 뒤 단계 진행, 카탈로그 밖 관계 보존 |
| [editorModel](../FE/src/features/editor/editorModel.ts), [draftSource](../FE/src/features/editor/draftSource.ts), [publishing](../FE/src/features/editor/publishing.ts) | schemaVersion 3·이미지/멘션, 동일 명령/버전 대조·발행 receipt·늦은 저장 차단·Unlisted와 토픽/Publication |
| [listTypes](../FE/src/features/bookmarks/listTypes.ts), [public-lists/types](../FE/src/features/public-lists/types.ts) | 소유 목록의 note/순서·버전 기대값·항목 Undo 문맥, 공개 목록 소유자의 writer/publication 구분·Saved 참조 |
| [community/types](../FE/src/features/community/types.ts), [responses/types](../FE/src/features/responses/types.ts), [응답 source](../FE/src/features/responses/data/createMockResponseSource.ts) | 대상 종류·작가 이메일 조건, 토론/부모/인용·삭제 자리/숨김·반응의 서로 다른 의미 |
| [membership/types](../FE/src/features/membership/types.ts), [sharing/types](../FE/src/features/sharing/types.ts) | 등급/주기/확정 요청·혜택, 일반 대상과 구절·private 공유 제한·preview 링크 경계 |
| [notifications/types](../FE/src/features/notifications/types.ts), [digest/types](../FE/src/features/digest/types.ts) | 수신자/행위자/목적지·eventId·필드별 선호/두 빈도, 계정별 발행 ID/글 순서 |
| [downloads/types](../FE/src/features/downloads/types.ts), [story-stats/types](../FE/src/features/story-stats/types.ts) | 본인 UserList source·버전/사본/job 구분, 본인 월/누적 통계·UTC 기간·미집계 null/asOf |

### 1차 대조에서 발견·보완한 사항

| ID | 발견 내용 | 반영과 재검토 |
| --- | --- | --- |
| DM-R01 | 알림 모델에 수신자/대상은 있었으나 행위자 관계가 명시되지 않음 | Notification actor를 recipient/대상 소유자와 별개로 추가. NOTI-001·NFR-001 재대조 |
| DM-R02 | 온보딩 관심사의 일부 성공 및 현재 카탈로그 밖 기존 관계 보존이 불명확 | 개별 Follow 확정 후 단계 저장, 실패 시 확정 관계 보존과 재시도 경계 추가. AUTH-005·NFR-003 재대조 |
| DM-R03 | 다운로드 관계가 타인/Publication 공개 목록으로도 확장된다고 읽힐 여지 | 현재 source의 본인 UserList 범위를 명시. MEDIA-002/003·LIST-005 재대조 |
| DM-R04 | 읽기 불가 원문의 이력·알림·신고 참조를 물리 삭제와 어떻게 구분할지 설명 부족 | 최소 대상 식별 보존 기본안, unavailable 투영과 실제 purge/FK 후속 설계 분리. READ-005·NOTI-001·SOC-007 재대조 |
| DM-R05 | 초안 목록 제거 후 receipt→Draft 필수 관계가 무엇을 참조하는지 모호 | 종결 Draft의 ID/소유/version/종결 근거 보존과 편집 payload 정리 분리. WRITE-006/007·ERD·NFR-003 재대조 |

### 2차 교차 대조

아래 결과는 **문서와 코드의 정적 대조**다. 서버/DB/공급자/기기에서 시나리오를 실행한 결과가 아니다. 보완한 다섯 항목과 연결 영역을 다시 확인했고, 이번 논리 초안 범위에서 추가 관계 누락·설명 모순은 발견하지 않았다.

| 대조 사례 | 확인한 관계/경계 | 문서 대조 |
| --- | --- | --- |
| 두 사용자와 로그인/계정 전환 | Auth·AppUser unique, 개인 초안/목록/선호/캐시 분리 | 완료 |
| 온보딩 일부 저장 성공 후 실패·재진입 | Follow와 진행 저장의 확정 시점, 화면 선택과 관계 원본 분리 | 완료 |
| 자동 저장 중 발행·응답 유실·늦은 save | version·PublishReceipt·종결 Draft·공개 snapshot 동일성 | 완료 |
| 네 수준 예시와 일반 작성 글 공존 | 선택적 LevelContent·공개 revision·표현별 UTF-16 참조 | 완료 |
| 두 목록에 저장한 같은 글, 한 목록만 제거/Undo | ListItem unique·북마크 합집합·note/인접 순서 복원 | 완료 |
| 작가 소유/Publication 소유 공개 목록 | 소유 XOR·기존 읽기·사용자 관리 범위·다운로드 범위 | 완료 |
| 공개→비공개→재공개·목록 삭제 | 접근 철회·SavedList 소멸/세대·원문 유지·이전 저장 미복원 | 완료 |
| 댓글 삭제·자식 답글·숨김·토론 closed/hidden | 작성자 표시·인용/본문 삭제·자식 유지·관리권·신규 쓰기 제한 | 완료 |
| Follow·작가 이메일·Mute·Block·Show less | 서로 다른 원본/효과, 차단 후 기존 Unfollow 허용 | 완료 |
| 박수 반복과 댓글 반응, 신고+차단 | counted/on-off 구분·같은 명령 재시도·복합 확정 | 완료 |
| 구매 실패/응답 유실·복원·갱신·역순/환불 | 명령·검증 거래·구독·효력·자격 투영·공급자 경계 | 완료 |
| 일반/Unlisted/private/Friend 링크·구절 카드 | 현재 접근·발급 자격·표현 버전·OS 임시 파일, 새 paywall 없음 | 완료 |
| 알림의 수신자/행위자/목적지와 두 기기 | 읽음·발송·OS 권한·계정 선호·등록·채널 분리 | 완료 |
| Digest 최근 10개, 빈도 off | 개인 발행분/순서 유지·화면 선택과 선호·발송 경계 | 완료 |
| 오프라인 일부 사본·버전 변경·구독/목록 접근 상실 | 설치별 manifest·파일 참조·remove 허용·재검증 미결 분리 | 완료 |
| 이력 삭제·통계 새로고침·0/미집계 | 개인 방문과 측정/집계 분리·UTC 기간·asOf·완료 범위 | 완료 |
| Web 문의·삭제 안내·테마·외부 목적지 | 정적/브라우저/메일 범위·새 접수/탈퇴 테이블 없음 | 완료 |

### 기계 검사와 파일 보존

문서 검사 스크립트로 아래 결과를 확인했다. 검사는 시작 HEAD의 파일 hash와 현재 파일을 비교했으며 검사 도구/중간 결과는 작업용 임시 폴더에만 두었다.

| 검사 | 결과 |
| --- | --- |
| 요구 ID와 체크리스트 | 80개 일치·중복/누락 0, 작성 80/80·문서 대조 검토 80/80 |
| 문서 링크·앵커·표·문자 | 변경/신규 8개 Markdown의 로컬 링크 758개 확인, 누락 링크/앵커·중복 명시 앵커·표 열 오류·인코딩/공백 오류 0 |
| ERD | Mermaid 5개·관계 44개 정적 문법 검사, 본문의 선택 관계/XOR/수명과 대조 |
| 기존 원본 연결 | 기존 대조 색인의 Medium 63개·FE 27개 영역 연결 보존; 새로운 전수 이미지 검사 의미 아님 |
| 파일 보존 | 변경 허용 문서 밖 기존 1,296개 파일 hash 일치. 이 중 FE·medium·Web 1,151개 모두 보존; REQUIREMENTS와 기능 상세 14개 파일 보존 |
| 변경 범위 | 신규 2개·기존 연결/진행 문서 6개, 모두 AGENT·TODO Markdown. `git diff --check` 통과·새 파일의 마지막 개행 별도 확인 |
| Git/실행 경계 | HEAD/브랜치 유지·stage/commit/push 없음. DB 생성·migration/API 상세 작성·제품 코드 수정 없음 |

제품 테스트·실제 DB/서버·결제·메일·음원·OS 어댑터 실행은 이번 작업 범위가 아니다. ERD는 관계 문법/본문의 정적 대조이며 이미지 렌더러를 통한 시각 검사는 별도로 실행하지 않았다.

<a id="recheck-20261203"></a>

## 사용자 요청 추가 재검토 — 2026-12-03

요청: 데이터 관계 초안을 요구사항·기능 명세·FE와 다시 꼼꼼히 대조. 시작 HEAD는 `83432a8`이며 이전 작업의 미커밋 문서 8개를 그대로 둔 상태에서 시작했다. 이전 완료 체크를 근거 없이 재사용하지 않고 요구 ID 80개의 검토를 모두 다시 열었다. 이번 수정은 **DATA_MODEL.md와 이 체크리스트 두 파일**에 한정한다. 요구 동작 변경이 아니라 관계 초안의 설명/설계 보완이므로 REQUIREMENTS·기능 상세·제품 코드를 변경하지 않는다.

### 발견 사항과 보완

| ID | 누락·부정확한 설명 | 현재 근거·반영 내용 | 영향 요구 |
| --- | --- | --- | --- |
| DM-R06 | Reading list를 통째로 수정 불가로 표현 | [목록 관리 메뉴](../FE/src/features/bookmarks/ListActions.tsx), [저장 명령](../FE/src/features/bookmarks/createUserListStore.ts): 이름/설명·공개 전환·목록 삭제만 금지, 항목/메모/순서는 허용. AppUser 소유 기본 목록 조건 명시 | LIST-001~004/006, NFR-001 |
| DM-R07 | 구매 명령과 확정 거래를 1:1로 제한 | [구매 session](../FE/src/features/membership/createMembershipSession.ts), [mock source](../FE/src/features/membership/createMockMembershipSource.ts), MEM-006/007: 새 요청도 검증 후 같은 거래를 결과로 참조 가능. 거래 1→확인 요청 0..N으로 표/ERD 수정, 최초 요청 근거와 이후 확인 요청 분리 | MEM-003~008/010, NFR-003 |
| DM-R08 | 응답 신고의 소속 글/목록과 당시 차단 결과 누락 | [신고 타입](../FE/src/features/moderation/types.ts), [신고 source](../FE/src/features/moderation/data/createMockModerationSource.ts): parent와 Discussion 대상 일치, 실제 작성자 검사, blockedWriterId와 현재 Block 관계 분리, 재시도 재차단 금지 | SOC-003/005/007, NFR-001/003 |
| DM-R09 | 월간 화면의 미집계를 합계 필드/Lifetime의 null과 혼동할 여지 | [통계 검증](../FE/src/features/story-stats/statsValidation.ts), [표시](../FE/src/features/story-stats/StoryStatsScreen.tsx): 월간 합계 DTO는 정수·전체 날짜 미집계면 표시만 미집계, Lifetime 글별 값은 정수. 글별 집계→작가 하루 집계의 완료 범위 명시 | STATS-001/002, NFR-002 |
| DM-R10 | content와 assets 양쪽이 확정 참조를 소유하는 것으로 읽힘; 파일 접근 범위 불분명 | [문서 이미지 수명](../FE/src/features/editor/imageSource.ts), [프로필 사진 수명](../FE/src/features/profile/profilePhoto.ts), NFR-005 및 모듈 소유 규칙: Profile/DocumentReference가 사용 관계 원본, AssetReference는 재구축 가능한 투영. 공개 참조/초안 권한과 정리 경쟁 분리 | WRITE-002~004/006/007, SOC-001, MEDIA-003, NFR-001/003/005 |
| DM-R11 | 모든 흐름을 단일 원자성 단위처럼 소개 | [Save to](../FE/src/features/bookmarks/SaveToListSheet.tsx), [Library store](../FE/src/features/bookmarks/createLibraryStore.ts), [온보딩](../FE/src/features/onboarding/OnboardingScreen.tsx): 개별 확정/일부 실패와 한 DB 명령의 원자성을 구분. 성공한 다른 목록/토픽을 실패로 롤백하지 않음 | AUTH-005, LIST-001/003, NFR-003/004 |
| DM-R12 | Auth 신원이 Supabase 사용자 subject인지 개별 로그인 제공자 identity인지 모호 | [Backend 인증 경계](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md), [DB 인증 규칙](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md): AppUser는 검증된 Supabase 사용자 ID에 연결. 제공자 ID·이메일·Facebook 설정 연결과 구분하고 임의 병합 없음 | AUTH-001/002/004, SET-002, NFR-001 |
| DM-R13 | 각각 존재하는 ID 사이의 동일 소유자/본문·선택 표현 일치 조건 설명 부족 | [발행 source](../FE/src/features/editor/draftSource.ts), [선택 문서](../FE/src/features/highlights/selectionDocument.ts): Story-current revision 귀속, Draft/receipt/작성자 일치, 문서 참조 XOR·구절 토론 일치, 두 줄바꿈·selectable 경계·서로게이트 검사 보존 | READ-003/004, WRITE-001/004~007, SOC-005, SHARE-001/004, NFR-001/003/005 |
| DM-R14 | 수준별 모델에서 공통 facts/interpretation과 설명 paragraphs/example을 충분히 구분하지 않음 | [본문 타입](../FE/src/features/article/types.ts), [설명 타입](../FE/src/features/article/explanationTypes.ts): 공통 본문은 revision, 수준별 문단과 예시는 LevelContent로 명시. 새 AI 생성/모든 글 네 수준 강제 없음 | READ-001/002, NFR-002 |
| DM-R15 | 타인 강조 표시의 데이터 출처가 개인 Highlight와 혼동될 여지 | [본문 보관 데이터](../FE/src/features/article/data/referenceArticleContent.ts), [표시 화면](../FE/src/features/article/ReferenceArticleView.tsx): block.highlight의 표시 데이터와 개인 원본 구분. 개인 강조 공개/새 인기 구절 집계 정책 추가 없음 | READ-003, SET-001, NFR-001/002 |
| DM-R16 | 로컬 목록 ID·공개 투영 ID·세션 명령 ID의 서로 다른 범위 설명 부족 | [ownedPublicList](../FE/src/features/public-lists/ownedPublicList.ts), [목록 source](../FE/src/features/bookmarks/data/createMockUserListSource.ts), 구매 session: 내 목록/방문자 투영은 같은 StoryList, A/B 같은 로컬 ID는 별개. 앱 재시작 시 숫자 requestId를 그대로 영속 멱등 키로 쓰지 않음 | LIST-001/005/006, SOC-004~007, SHARE-001/003, NOTI-001, MEDIA-002/003, MEM-004~007, NFR-001/003 |

### 재검토 순회와 종료 기준

| 순회 | 범위·방법 | 결과 |
| --- | --- | --- |
| 3차 — 전체 재개 | 요구 80개와 논리 모델 16개 절·ERD의 관계/소유/데이터 수명을 대조. 기능 명세의 입력·성공·실패/취소·소유·수용 기준 및 관련 FE 타입/처리를 확인 | DM-R06~15의 10건을 보완. 이전 DM-R01~05 보존 |
| 4차 — 보완의 연결 영향 | 기본 목록 실제 설정, 구매 requestId/기존 확정 반환, 신고 재실행, 통계 DTO/표시, Asset 원본 소유, public/private·구절·발행을 다시 대조 | DM-R16 식별 범위 1건 추가 보완. 위 10건 재대조 |
| 5차 — 최종 문서 대조 | 아래 경계 사례와 기능 간 명세를 대조하고 80개 요구의 연결·저장 불필요 사유를 재확인 | 추가 누락·부정확한 설명 미발견. 이번 논리 초안 범위의 정적 검토 결과이며 후속 구현 검증을 대체하지 않음 |

최종 경계 사례:

- A/B가 같은 로컬 listId를 사용해도 다른 목록이며, 소유자 화면·공개 화면·박수/토론·SavedList는 각각 올바른 하나의 목록으로 수렴한다.
- Reading list는 이름/공개 전환/삭제를 막으면서 항목·메모·순서 변경을 허용한다. Save to 일부 실패는 성공한 다른 목록을 되돌리지 않는다.
- 다른 requestId가 같은 검증 거래에 도달해도 거래/자격 중복이 없고, 같은 키/다른 payload·타 계정/다른 상품 대조는 별도로 실패한다. 공급자 실제 처리는 미검증이다.
- 신고 후 Unblock하고 같은 신고 명령을 재전송해도 당시 신고 결과를 유지하며 자동으로 다시 차단하지 않는다. 다른 글/목록의 응답 ID로 바꿔 넣는 참조는 거부 대상이다.
- 월간 전체 일별 null은 미집계 표시, 실제 완료된 0은 0 표시다. Lifetime 정수와 월간 DTO의 합계 검증을 유지한다.
- 공개 revision·발행 receipt·문서 참조의 소유/대상 일치, 구절의 줄바꿈/선택 경계·표현 version·UTF-16 일치와 다른 토론으로의 인용 주입 제한을 대조했다.
- 프로필/문서 참조가 Asset 사용의 원본이며, 임시/Undo/제출 중 사용까지 고려해 정리한다. 초안 사진과 공개 글 사진의 읽기 권한을 업로더 하나로 판단하지 않는다.
- 개인 Highlight와 보관 타인 표시, 공통 사실/해석과 수준별 문단/예시, Auth subject와 제공자 identity를 분리했다.
- 기존 17개 교차 사례와 기능 명세 X01~X13의 목록 공개 철회·댓글 삭제/답글·차단·구독/기기·알림 읽음·두 필드 저장·이력/통계·오프라인·Web 경계를 다시 대조했다.

### 이번 검사와 보존 결과

| 검사 | 결과 |
| --- | --- |
| 요구 ID·체크 상태 | 80개 일치·중복/누락 0, 작성 80/80·추가 검토 80/80 |
| 문서 구조 | 미커밋 문서 8개의 로컬 링크 844개·앵커·표 열·UTF-8·마지막 개행·공백 검사 통과 |
| ERD | Mermaid 5개·관계 44개 정적 문법 검사 통과, DM-R07 관계 변경을 본문과 대조 |
| 기존 자료 연결 | Medium 63개 흐름·FE 27개 기능 영역 연결 보존 |
| 이번 변경·파일 보존 | 두 문서만 수정. 이번 시작 시점 대비 나머지 1,302개 파일 hash 일치; 이 중 FE·medium·Web 1,151개 모두 보존. 이전 작업의 연결/진행 문서 6개·REQUIREMENTS·기능 상세도 그대로 유지 |
| Git | HEAD `83432a8` 유지·stage/commit/push 없음, `git diff --check` 통과 |

검사 스크립트와 시작 파일 사본은 작업용 임시 폴더에만 두었다. 이번에 제품 테스트·에뮬레이터·실제 DB/결제/외부 공급자·Mermaid 이미지 렌더링을 실행하지 않았다. 기존 63개 Medium·27개 FE 영역 연결을 보존했고 관련 보관 ANALYSIS의 범위를 확인했으며 원본 200장 재검사라고 확대하지 않는다.

<a id="next"></a>

## 완료 범위·남은 작업·재개 규칙

- 완료 범위: 현재 기능 71개·품질 9개에 논리 관계 또는 서버 저장 불필요 사유 연결, 개수/선택·소유권·공개/삭제·저장 위치·확정 단위와 다섯 ERD 작성·문서 대조.
- 남은 작업: 전체 API 윤곽 작성·추가 대조는 완료했다. 다음은 DB 물리 스키마와 API 상세 계약·외부 공급자 계약·전체 설계 검토다. 실제 상품/가격·운영 주소 등 미확정 운영 값은 그대로 남긴다.
- 자료가 없는 정책을 새로 채택하지 않았다. 이번 초안 완성을 위해 새로 받아야 하는 제품 결정은 발견하지 않았으며 기존 T01~T09의 기술/운영 사항은 관계 초안 15절에서 연결한다.
- 관계/공개 범위/삭제/버전/외부 계약 변경 시 영향받는 요구 ID의 검토를 `[ ]`로 되돌리고 원인·근거·보완·재검토 결과를 남긴다. 요구 동작이 달라지는 경우 기능 명세 체크리스트도 함께 재개한다.
- FE·medium·Web과 기존 요구사항/기능 상세는 보존한다. 문서 작성 완료를 실제 저장·권한·동시성·결제·출시 완료로 올리지 않는다.

<a id="api-outline-review"></a>

## API 윤곽 대조에 따른 관계 재검토 — 2026-12-03

REQ-READ-005·NFR-002/003/008의 검토를 다시 열었다. API-LIB-020~022에서 삭제 전 방문의 늦은 재전송과 삭제 뒤 새로운 방문을 구분해야 하나, 기존 ReadingHistory 행 삭제 후 유지할 판정 근거가 관계 설명에 명시되지 않았다. 해당 논리 경계를 보완하고 재검토한다. 상세 ID·저장 기간·DDL은 확정하지 않는다.

**재검토 완료:** HistoryMutationBoundary의 사용자/글·세대 범위와 이력 원본/통계 분리, 삭제 이전 방문 재전송·삭제 이후 새 방문·같은 clear 재전송을 [LIB-020~022](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-020) 및 현재 source와 대조했다. 4개 요구의 검토를 다시 완료로 표시했다. 기존 관계의 cardinality/ERD·삭제 자리·발행/구매 관계 변경은 없다. 실제 동시성/DB 구현 검증은 T04/T08에 남기고, 전체 API 재검토 근거는 [API 체크리스트](API_OUTLINE_CHECKLIST.md#cross-review)에 연결한다.

<a id="api-outline-recheck"></a>

## API 윤곽 추가 검토에 따른 관계 재검토 — 2026-12-03

REQ-SOC-003/005/006/009·NFR-001의 검토를 재개했다. 삭제된 직접 부모에 새 답글을 금지하는 조건과 삭제된 조상 아래 정상 자식의 상태를 분리하고, 토론 소유자의 개인 Block을 조회자 본인에게 적용하는 경계를 명시했다. 논리 객체·관계 개수·ERD의 변경은 없으며 기존 기능의 권한 설명을 명확히 한다. **재검토 완료:** [API-R14/R15와 최종 사례](API_OUTLINE_CHECKLIST.md#fourth-review)를 responseVisibility·응답 source·기능 명세와 다시 대조했다. 기존 댓글 테스트의 Android/iOS Jest 4 suites·32 tests도 통과했으며 실제 DB/서버 검증과 구분한다. 5개 요구를 다시 완료로 표시했고 관계 80/80 상태를 유지한다. 삭제된 조상 아래 정상 자식의 추가 답글은 source 분기 대조 근거이며 신규 테스트를 작성하지 않았다.

<a id="api-outline-fifth-review"></a>

## API 5차 추가 검토에 따른 개인 강조 관계 재검토 — 2026-12-03

REQ-READ-003/004·NFR-001/002/003/005의 검토 6개를 다시 열었다. HighlightList/types/source에서 쓰는 저장 당시 제목·작가명을 논리 값에 보충하고, 작가 차단 이후 본인 저장 인용 조회/제거와 현재 원문 접근·새 강조 저장의 권한을 구분했다. 표시 이름을 작성자 식별 키로 사용하지 않고, 같은 범위를 제거 후 다시 저장할 때 범위 기반 ID가 재사용될 수 있어 옛 삭제 명령의 중복 판정/세대 경계를 보존하도록 설명했다. 원문 삭제·공개 철회의 새 보존 정책이나 실제 컬럼·키·기간은 확정하지 않았다.

**재검토 완료:** [API-R19 및 5차 최종 사례](API_OUTLINE_CHECKLIST.md#fifth-review)를 LIB-016~018·CNT-001/002·FE source·기능 명세와 다시 대조했다. 본인 인용 저장과 원문/타인 강조의 소유권, 현재 접근, 반복 저장의 기존 내용/시각, 제거 후 재저장의 명령 수명을 재확인했다. 관계 객체/cardinality/ERD의 변경은 없다. 6개 요구를 다시 완료로 표시하여 관계 작성·검토 80/80을 유지한다. 기존 테스트 실행과 단독 재실행 결과, source로만 확인한 사례는 연결된 API 검토 기록에서 구분한다.

## 영역3 상세 인계 — 2026-12-04

[상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md)와 [검토](DB_API_DETAIL_CHECKLIST.md#lc-review)에 LIB-023/DB-LIB-09·CAT-05 배치 확장·기존 계정 공개 metadata/보관 표시의 영향을 연결했다. T04 목록/소통과 T05 탐색·T07 공유 주소·T08 이번 명령/Undo 최소 수명을 구체화했으며 실제 환경과 다른 영역의 잔여를 닫지 않는다. CA-T01/CA-P02는 유지하고 계정 P01·CA-P03은 별도 잔여다. Friend 자격/public membership 포트는 다음 결제·구독·혜택 상세, 알림/발송/Stats 포트는 그다음 영역에 넘긴다. 제품/DB 미변경·Git 커밋 미실행이다.
