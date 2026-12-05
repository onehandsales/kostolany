# API 윤곽 작성·검토 체크리스트

**통합 중 추적 보완 — 2026-12-05:** [내부 순서6 기록 IN-R02](DB_API_INTEGRATION_CHECKLIST.md)에서 FE SettingsExtrasScreen의 email 진입과 NotificationSettingsScreen의 선호 변경을 재확인하고, REQ-SET-002→API-NOT-004/005 두 연결을 보완했다. 기존 HTTP115개·윤곽 적합112/조건부STA3과 요구78/2 판정은 변하지 않는다. 통합 산출물 작성·정적 대조를 API 전체 계약 확정/실행 성공으로 올리지 않는다. 현재 후속은 [통합본의 조건부·실행 잔여 검토](DB_API_INTEGRATION_CHECKLIST.md#remaining)다.

**4단계 전체 재검토 — 2026-12-05:** 입력 HEAD `bd349bc`·시작 작업 트리 깨끗함. 작성 80/80·대조 수행 80/80·윤곽 적합 78/80·조건부 STATS-001/002. 유효 HTTP 115개 중 적합 112·통계 조건부 3, 비HTTP 6개·내부 5개 경계를 대조했다. 기존 검토 80개를 다시 열고 보완 후 판정했다. [최신 근거·API별 판정·5단계 인계](#recheck-20261205)를 따르며 아래 과거 완료 수치는 당시 이력이다. 다른 단계의 잔여/실행 검증은 완료하지 않았다.

**영역5 영향 재대조 — 2026-12-04:** NOTI001~004·STATS001/002와 AUTH004/SET002/READ001 연결을 [영역5 상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md)에서 확장했다. NOT010 추가로 HTTP115개, NOT07/08·ANA04/05 추가 및 SYS02 채택으로 저장70개(기본68/조건부2)·조회7개다. 새 자료의 작성/재검토 판정은 [영역5 기록](DB_API_DETAIL_CHECKLIST.md#ns-review)을 따른다. 과거 완료 판정으로 새 계약/실제 실행을 자동 완료 처리하지 않는다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../AGENT/PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**영역3 상세 반영 — 2026-12-04:** LIB-023과 DB-LIB-09로 작업 수명 종료를 명시했다. 현재 HTTP 후보117개(최초116개 이력 보존). 변경 영향/별도 재검토는 [상세 체크리스트](DB_API_DETAIL_CHECKLIST.md#lc-review)를 따른다.

최초 작성 이력: 2026-12-03 · 당시 기준 HEAD: `49751cb` · **작성 80/80, 검토 80/80 — 5차 추가 대조·보완 완료**

[API 윤곽](../AGENT/DESIGN/API_OUTLINE.md) · [요구사항](../AGENT/DESIGN/REQUIREMENTS.md) · [기능 명세](../AGENT/DESIGN/FUNCTIONAL_SPEC.md) · [데이터 관계](../AGENT/DESIGN/DATA_MODEL.md) · [기존 진행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261203)

작성 완료는 해당 요구의 API/비API 및 필수 계약이 기록됨을, 검토 완료는 기능/FE/Medium/논리 관계를 대조하고 발견 사항을 보완함을 뜻한다. 상세 DTO/물리 DB·외부 구현 완료가 아니다. 변경 영향이 생기면 해당 행의 검토를 다시 열고 근거를 추가한다.

<a id="checklist"></a>

## 요구별 진행

아래 80행의 작성/검토 체크는 [2026-12-05 전체 재검토](#recheck-20261205) 판정이다. 전체를 다시 열어 대조한 뒤 78개는 적합으로, STATS-001/002는 대조 수행·계약 조건부로 남겼다. 잔여 열의 이전 날짜/검토 링크는 당시 근거로 보존하고 이번 발견 API-R22~R27과 함께 읽는다. [5차 추가 검토](#fifth-review)의 당시 80/80 및 다른 단계 재개/종료는 이번 판정으로 승계하지 않는다.

| 요구 ID | 기능명 | API 명세/경계 링크 | 작성 | 검토 | 발견한 누락·모순과 남은 작업 |
| --- | --- | --- | --- | --- | --- |
| REQ-AUTH-001 | 가입·로그인 수단 | [API-ACC-001](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-001) · [API-ACC-002](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-002) · [N01](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n01) | [x] | [x] | 12/05 API-R25: N01 가입3/로그인4·Facebook 제외 전파. T01 실제 Auth/OTP 검증 잔여. |
| REQ-AUTH-002 | 이메일 입력·인증 코드 | [API-ACC-002](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-002) · [N01](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n01) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-AUTH-003 | 로그인 유도와 원래 맥락 복귀 | [API-ACC-001](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-001) · [N01](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n01) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T01 |
| REQ-AUTH-004 | 로그아웃·계정 전환·복원 | [API-ACC-001](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-001) · [API-ACC-002](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-002) · [API-NOT-001](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-001) · [API-NOT-006](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-006) · [API-NOT-007](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-007) · [API-NOT-010](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-010) · [N01](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n01) | [x] | [x] | 12/05 API-R24/25: NOT010 복구 추적·N01 현재 연결 보완, 계정/설치 세대 격리. 실제 native proof/token 검증은 후속. |
| REQ-AUTH-005 | 관심사·팔로우·온보딩 재개 | [API-ACC-002](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-002) · [API-ACC-005](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-005) · [API-ACC-006](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-006) · [API-DIS-004](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-004) · [API-DIS-008](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-008) · [API-COM-001](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-001) · [API-COM-002](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-002) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| REQ-AUTH-006 | 온보딩 알림 선택 | [API-ACC-005](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-005) · [API-ACC-006](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-006) · [API-NOT-004](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-004) · [API-NOT-006](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-006) · [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T05 |
| NFR-001 | 인증·소유권·공개 범위·자격 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) · [N01](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n01) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| NFR-002 | 확정 데이터·임시 상태·설치 상태 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| NFR-003 | 중복·동시 수정·응답 유실 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| NFR-004 | 로딩·오류·취소·복귀 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T08 |
| NFR-005 | 본문·선택·파일 수명 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) · [API-AST-002](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-002) · [API-AST-003](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-003) · [API-AST-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-004) · [API-AST-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-005) · [API-AST-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-006) · [API-LIB-017](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-017) · [API-MED-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-005) · [API-AST-007](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-007) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) · [N05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n05) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| NFR-006 | iOS·Android·접근성 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) · [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) · [N04](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n04) · [N05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n05) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T08 |
| NFR-007 | 결과 추적·민감 정보 보호 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T08 |
| NFR-008 | 성능·호환·복구 조건 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| NFR-009 | 명세·mock·제품·외부 증거 구분 | [전 후보 공통 품질](../AGENT/DESIGN/API_OUTLINE/../API_OUTLINE.md#quality) · [N06](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n06) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-DISC-001 | 홈 피드와 탭 | [API-DIS-001](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-001) · [API-LIB-014](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-014) · [API-COM-007](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-007) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T04, T05, T08 |
| REQ-DISC-002 | 종류별 검색 | [API-DIS-002](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-002) · [API-DIS-003](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-003) · [API-DIS-004](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-004) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| REQ-DISC-003 | Explore·토픽·큐레이션 | [API-DIS-002](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-002) · [API-DIS-004](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-004) · [API-DIS-005](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-005) · [API-DIS-006](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-006) · [API-DIS-007](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-007) · [API-DIS-008](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-008) · [API-DIS-009](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-009) · [API-DIS-010](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-010) · [API-DIS-013](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-013) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| REQ-DISC-004 | 추천 조정·관심사 | [API-DIS-001](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-001) · [API-DIS-004](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-004) · [API-DIS-008](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-008) · [API-LIB-019](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-019) · [API-LIB-022](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-022) · [API-COM-001](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-001) · [API-COM-002](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-002) · [API-COM-004](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-004) · [API-COM-005](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-005) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| REQ-DISC-005 | Show less와 Undo | [API-DIS-001](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-001) · [API-COM-004](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-004) · [API-COM-007](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-007) · [API-LIB-023](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-023) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T04, T05, T08 |
| REQ-LIST-001 | 글 저장·Save to | [API-LIB-001](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-001) · [API-LIB-003](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-003) · [API-LIB-004](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-004) · [API-LIB-008](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-008) · [API-LIB-009](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-009) · [API-LIB-014](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-014) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-LIST-002 | 목록 생성·메타데이터·삭제 | [API-LIB-001](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-001) · [API-LIB-002](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-002) · [API-LIB-004](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-004) · [API-LIB-005](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-005) · [API-LIB-006](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-006) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-LIST-003 | 메모·항목 순서 | [API-LIB-003](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-003) · [API-LIB-011](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-011) · [API-LIB-012](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-012) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T04 |
| REQ-LIST-004 | 항목 제거·Undo | [API-LIB-003](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-003) · [API-LIB-008](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-008) · [API-LIB-009](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-009) · [API-LIB-010](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-010) · [API-LIB-023](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-023) | [x] | [x] | [3차 대조](#cross-review) 완료; [API-R04](#findings) 해결; 상세 인계 T04, T08 |
| REQ-LIST-005 | 공개 전환·타인 목록 저장 | [API-DIS-011](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-011) · [API-LIB-002](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-002) · [API-LIB-003](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-003) · [API-LIB-006](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-006) · [API-LIB-007](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-007) · [API-LIB-013](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-013) · [API-LIB-015](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-015) | [x] | [x] | [3차 대조](#cross-review) 완료; [API-R11](#findings) 해결; 상세 인계 T04, T05, T08 |
| REQ-LIST-006 | 목록 소유자·방문자 행동 | [API-DIS-011](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-011) · [API-LIB-001](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-001) · [API-LIB-002](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-002) · [API-LIB-003](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-003) · [API-LIB-007](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-007) · [API-LIB-013](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-013) · [API-LIB-015](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-015) · [API-COM-008](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-008) · [API-COM-010](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-010) | [x] | [x] | [3차 대조](#cross-review) 완료; [API-R11](#findings) 해결; 상세 인계 T04, T05, T08 |
| REQ-MEDIA-001 | 글 듣기·재생 제어·옵션 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MED-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-001) · [API-MED-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-002) · [API-MED-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-003) · [N05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n05) | [x] | [x] | 12/05 API-R26: 현재 서버 음원 선택으로 MED001~003/N05 정렬. 실제15음성/긴본문 MM-P01·기기 재생 미검증은 유지. |
| REQ-MEDIA-002 | 목록 다운로드 관리 | [API-LIB-006](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-006) · [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MED-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-004) · [API-MED-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-005) · [N05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n05) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03, T04, T06, T08 |
| REQ-MEDIA-003 | 영속 오프라인 읽기 | [API-AST-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-004) · [API-LIB-006](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-006) · [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MED-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-004) · [API-MED-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-005) · [N05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n05) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T02, T03, T04, T06, T08 |
| REQ-MEDIA-004 | Friend 커스텀 앱 아이콘 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) · [N05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n05) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-001 | 멤버십 진입 | [API-MEM-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-001) · [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-002 | 플랜·주기·가격 안내 | [API-MEM-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-001) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-003 | 실제 구매 대상 검증 | [API-MEM-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-001) · [API-MEM-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-003) · [API-MEM-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-004) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-004 | 구매·성공·환영 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MEM-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-003) · [API-MEM-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-004) · [API-MEM-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-005) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-005 | 구매 실패·취소·세션 변경 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MEM-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-003) · [API-MEM-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-004) · [API-MEM-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-005) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-006 | 구매 응답과 확정 기록 대조 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MEM-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-004) · [API-MEM-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-005) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-007 | 중복·역순 구매 결과 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MEM-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-003) · [API-MEM-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-004) · [API-MEM-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-005) · [API-MEM-006](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-006) · [API-MEM-008](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-008) · [API-MEM-009](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-009) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-008 | 현재 플랜·변경 제한 | [API-MEM-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-001) · [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MEM-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-003) · [API-MEM-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-004) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-MEM-009 | 혜택 자격 검사 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MED-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-002) · [API-MED-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-004) · [API-SHR-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-002) · [N05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n05) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03, T06, T07 |
| REQ-MEM-010 | 구독 재조회·구매 복원 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MEM-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-004) · [API-MEM-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-005) · [API-MEM-006](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-006) · [API-MEM-007](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-007) · [API-MEM-008](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-008) · [API-MEM-009](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-009) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03, T08 |
| REQ-MEM-011 | 갱신·해지·만료·환불 결과 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-MEM-006](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-006) · [API-MEM-007](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-007) · [API-MEM-008](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-008) · [API-MEM-009](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-009) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03, T08 |
| REQ-MEM-012 | 혜택 설명·현재 읽기 경계 | [API-CNT-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-001) · [API-MEM-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-001) · [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [N06](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n06) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03 |
| REQ-NOTI-001 | 알림함·대상 이동·읽음 | [API-COM-013](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-013) · [API-NOT-001](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-001) · [API-NOT-002](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-002) · [API-NOT-003](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-003) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-NOTI-002 | 푸시·이메일·Digest 선호 | [API-COM-003](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-003) · [API-NOT-004](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-004) · [API-NOT-005](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-005) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-NOTI-003 | 기기 알림 권한·실제 수신 경계 | [API-NOT-004](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-004) · [API-NOT-006](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-006) · [API-NOT-007](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-007) · [API-NOT-010](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-010) · [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) | [x] | [x] | 12/05 API-R24: NOT010 양방향 추적 보완. 선호/OS 권한/연결·발송 결과 분리. 현재 token adapter 미구현·실제 수신 검증 후속. |
| REQ-NOTI-004 | Digest 최근 발행분·날짜 선택 | [API-NOT-008](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-008) · [API-NOT-009](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-009) | [x] | [x] | [3차 대조](#cross-review) 완료; [API-R03](#findings) 해결; 상세 인계 T05 |
| REQ-READ-001 | 본문과 공통 행동 | [API-DIS-006](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-006) · [API-CNT-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-001) · [API-AST-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-004) · [API-LIB-014](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-014) · [API-LIB-020](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-020) · [API-COM-008](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-008) · [API-COM-010](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-010) · [API-COM-011](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-011) · [API-MED-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-005) · [API-STA-003](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-003) · [API-DIS-013](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-013) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-READ-002 | 설명 수준과 기본 수준 | [API-ACC-007](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-007) · [API-ACC-008](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-008) · [API-CNT-002](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-002) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T06, T09 |
| REQ-READ-003 | 개인 하이라이트 | [API-CNT-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-001) · [API-CNT-002](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-002) · [API-LIB-016](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-016) · [API-LIB-017](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-017) · [API-LIB-018](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-018) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| REQ-READ-004 | 구절 Copy·Respond·Share | [API-CNT-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-001) · [API-CNT-002](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-002) · [API-LIB-016](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-016) · [API-LIB-017](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-017) · [API-COM-014](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-014) · [API-SHR-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-001) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) · [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| REQ-READ-005 | 읽기 기록과 삭제 | [API-LIB-019](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-019) · [API-LIB-020](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-020) · [API-LIB-021](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-021) · [API-LIB-022](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-022) | [x] | [x] | [3차 대조](#cross-review) 완료; [API-R05](#findings) 해결; 상세 인계 T04, T08 |
| REQ-SET-001 | 앱·본문 표시 설정 | [API-ACC-009](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-009) · [API-ACC-010](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-010) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T06, T09 |
| REQ-SET-002 | 계정 정보·관계 설정 | [API-ACC-001](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-001) · [API-ACC-003](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-003) · [API-ACC-004](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-004) · [API-COM-001](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-001) · [API-COM-003](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-003) · [API-COM-004](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-004) · [API-COM-006](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-006) · [N01](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n01) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-SET-003 | Help·Terms·Privacy·앱 평가 | [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) · [N06](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n06) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T06, T09 |
| REQ-SET-004 | More app controls | [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T06, T09 |
| REQ-STATS-001 | 본인 글 Monthly·Lifetime 통계 | [API-STA-001](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-001) · [API-STA-002](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-002) · [API-STA-003](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-003) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [ ] | 12/05 조건부: API-R22/23. 공개5초/30초·소유/전체 기간/표시·snapshot 보완. 실제 식별·독자/일 범위에 따른 글별→작가 합산·인정/완료 미확인. STA001~003 조건부. |
| REQ-STATS-002 | 집계 기간·0·미집계·새로고침 | [API-STA-001](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-001) · [API-STA-002](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-002) · [API-STA-003](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-003) | [x] | [ ] | 12/05 조건부: API-R22/23. UTC·Updated daily·0/null·전체 배열 검증 유지. 두 중복/일 경계·수집 완료·늦은 입력/재집계·삭제/보존 미확인. STA001~003 조건부. |
| REQ-SHARE-001 | 대상별 링크·OS 공유 | [API-DIS-009](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-009) · [API-SHR-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-001) · [API-SHR-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-003) · [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| REQ-SHARE-002 | Friend Link 자격 | [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) · [API-SHR-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-002) · [API-SHR-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-003) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T03, T07 |
| REQ-SHARE-003 | 링크 열기·현재 권한 | [API-CNT-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-001) · [API-SHR-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-001) · [API-SHR-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-002) · [API-SHR-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-003) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T07, T09 |
| REQ-SHARE-004 | 카드 미리보기·색상·이미지 저장 | [API-AST-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-004) · [API-SHR-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-001) · [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T02, T06, T07, T09 |
| REQ-SOC-001 | 프로필 편집·작가 상세·관계 목록 | [API-ACC-001](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-001) · [API-ACC-003](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-003) · [API-ACC-004](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-004) · [API-DIS-009](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-009) · [API-DIS-010](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-010) · [API-DIS-011](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-011) · [API-DIS-012](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-012) · [API-CNT-003](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-003) · [API-AST-002](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-002) · [API-AST-003](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-003) · [API-AST-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-004) · [API-AST-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-005) · [API-AST-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-006) · [API-AST-007](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-007) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [5차 보완 후 재대조](#fifth-review) 완료; [API-R18~R21](#findings)의 조회 정보·개인 인용·문맥별 검색/추천 영향 확인. 상세 설계는 관련 T항목 유지. |
| REQ-SOC-002 | 팔로우·작가 이메일 구독 | [API-DIS-012](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-012) · [API-COM-001](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-001) · [API-COM-002](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-002) · [API-COM-003](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-003) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-SOC-003 | 음소거·차단·해제 | [API-COM-004](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-004) · [API-COM-005](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-005) · [API-COM-006](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-006) · [API-COM-021](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-021) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-SOC-004 | 글·목록 박수 | [API-COM-008](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-008) · [API-COM-009](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-009) · [N06](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n06) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T04 |
| REQ-SOC-005 | 댓글·답글 작성·정렬·편집·삭제 | [API-COM-010](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-010) · [API-COM-011](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-011) · [API-COM-012](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-012) · [API-COM-013](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-013) · [API-COM-014](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-014) · [API-COM-015](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-015) · [API-COM-016](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-016) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-SOC-006 | 토론 관리·이용 원칙 | [API-CNT-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-001) · [API-COM-010](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-010) · [API-COM-011](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-011) · [API-COM-015](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-015) · [API-COM-016](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-016) · [API-COM-017](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-017) · [API-COM-018](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-018) · [API-COM-019](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-019) · [API-COM-020](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-020) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-SOC-007 | 신고·선택적 차단 | [API-COM-006](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-006) · [API-COM-021](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-021) · [API-COM-022](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-022) · [N03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n03) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-SOC-008 | 댓글·답글 반응 | [API-COM-016](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-016) · [API-COM-017](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-017) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-SOC-009 | 긴 댓글·답글 펼침 | [API-COM-011](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-011) · [API-COM-012](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-012) · [API-COM-013](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-013) · [API-COM-019](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-019) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) · [N06](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n06) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-WEB-001 | 홈·Contents·Launch·정책·Support | [N04](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n04) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T09 |
| REQ-WEB-002 | 푸터 언어·테마 | [N04](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n04) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T09 |
| REQ-WEB-003 | 문의 작성·메일 전달·삭제 안내 | [N04](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n04) · [N06](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n06) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T09 |
| REQ-WRITE-001 | 문서 입력·서식 | [API-CNT-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-004) · [API-CNT-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T02, T08 |
| REQ-WRITE-002 | Undo/Redo·작성 사진 경계 | [API-CNT-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-004) · [API-CNT-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005) · [API-AST-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-005) · [API-AST-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-006) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T02, T08 |
| REQ-WRITE-003 | 사진·멘션 삽입 | [API-CNT-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005) · [API-CNT-010](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-010) · [API-AST-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-001) · [API-AST-002](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-002) · [API-AST-003](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-003) · [API-AST-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-004) · [API-AST-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-005) · [API-AST-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-006) · [API-AST-007](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-007) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [4차 추가 대조](#fourth-review) 완료; [API-R13~R17](#findings) 보완 영향 확인. 관련 T01~T09 상세 설계는 API별 인계를 따름. |
| REQ-WRITE-004 | 자동 저장·초안 목록·재개 | [API-CNT-003](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-003) · [API-CNT-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-004) · [API-CNT-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005) · [API-AST-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-005) | [x] | [x] | 12/05 API-R26: 최초 저장본 부재 조건과 기존 expectedStoredVersion=0 기술 표현 일치. 늦은 save/발행 종결·실제 동시성 검증 후속. |
| REQ-WRITE-005 | 발행 미리보기·옵션 | [API-CNT-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-004) · [API-CNT-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005) · [API-CNT-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-006) · [API-CNT-008](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-008) · [API-CNT-009](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-009) · [N02](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n02) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T02, T05, T08 |
| REQ-WRITE-006 | 발행 명령·확정 결과 | [API-CNT-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-006) · [API-CNT-007](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-007) · [API-CNT-009](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-009) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T02 |
| REQ-WRITE-007 | 발행 후 초안 종결·노출 | [API-DIS-010](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-010) · [API-CNT-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-001) · [API-CNT-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005) · [API-CNT-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-006) · [API-CNT-007](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-007) | [x] | [x] | [3차 대조](#cross-review) 완료; 상세 인계 T02, T05, T08 |

<a id="review-evidence"></a>

## 검토 근거·발견 기록

- 착수: HEAD `49751cb`, 작업 트리 clean 확인. 요구71+품질9, 기능 명세/관계 검토 완료 상태를 확인하고 신규 API 검토는 모두 미완료로 시작했다.
- 작성: 116개 HTTP 후보·비API 6경계·내부 처리 5경계를 연결했다. 실제 API 개수 확정이나 실행 결과가 아니다.
- 아래 1·2차 진행 수치는 당시 이력이다. 3차 종료 시 80/80이었으며, 이후 사용자 요청의 4·5차 재개·완료 결과는 아래 별도 기록을 따른다.

### 1차 대조 — 보완 및 영향 재검토 진행

- 기능 명세 전체와 API 후보의 진입/입력/결과/취소/재시도/논리 데이터를 대조했다. 관련 글 조회 누락, 준비 결과 조회 누락, 검색·Digest 개인 필터 경계, 목록 재추가 시 이전 Undo 무효화, 응답 인용/신고 parent 일치, 이력 삭제 후 중복 판정 근거를 보완했다.
- 영향받는 17개 요구의 검토는 아직 완료하지 않았고 나머지 63개를 문서 대조 완료로 표시했다. 관계 초안에서는 REQ-READ-005·NFR-002/003/008의 기존 완료 검토를 재개했다.
- 세부 발견 표·교차 시나리오 및 최종 구조 검사는 재대조 후 아래에 기록한다.

### 2차 대조 — 추가 발견으로 검토 재개

- 알림 정렬 초안이 createdAt으로 쓰여 있었으나 실제 notifications/types.ts는 occurredAt 내림차순→ID 오름차순이다. 이벤트 발생 시각으로 교정하고 REQ-NOTI-001의 1차 완료 검토를 다시 열었다.
- onboardingSource.save는 같은 step 저장도 허용하고 started=true를 확정한다. 진행 API가 최초 시작 기록을 빠뜨리지 않도록 설명을 추가하고 REQ-AUTH-005를 다시 열었다.
- 목록 삭제 후 관련 토론/박수/신고의 공개 접근 철회 설명을 DATA_MODEL과 일치시켰다. API 수는 116개이며 변경된 명령/조회만 의미 재검토한다.

<a id="recheck-20261205"></a>

## 4단계 전체 재검토 — 2026-12-05

입력 HEAD `bd349bc`, 시작 작업 트리 깨끗함. 변경 전 추적 파일 1,344개의 해시와 대상 11개 문서를 보관한 뒤 기존 검토 80개를 다시 열었다. 기준은 현재 FE·보관 medium 우선, 미수록 내용의 공식 Medium 보완, 최신 사용자 결정이다. 멤버십·구독·결제·혜택 유지와 Facebook/P01 제외를 적용했다. 1~3단계의 2026-12-05 입력을 읽되, 완료 표시나 5단계 상세 설명을 정답 근거로 사용하지 않았다. 3단계의 STATS-001/002 조건부를 그대로 입력했다.

유효 HTTP 후보 115개의 목적/입력/결과/권한/논리 효과/실패·복구/페이지/외부 경계를 읽고, 요구 80개와 양방향으로 대조했다. 제외된 Facebook 후보 3개는 보관 상태를 확인했다. 비HTTP N01~N06와 내부 INT-01~05도 대조했다. 기존 API ID·method/path는 유지하며 새 기능/endpoint를 추가하지 않았다. COMMON의 API·소유권·증거·검토 규칙, BACKEND_AGENT의 계층/트랜잭션, DB_AGENT의 원본/참조/자격/수명 규칙을 윤곽 수준에 적용했다. 물리 설계/실행 전용 완료 조건은 이번 문서 검토로 충족하지 않는다.

### 직접 근거와 전체 요구 대조

아래 표는 각 요구 묶음의 대표 직접 근거와 대조 결과다. 개별 요구의 API 연결/판정은 위 80행, 각 API의 FE·기능·논리 관계 역연결은 해당 후보 본문이다. 동일 작업 흐름에서 앞선 단계 검토 때 직접 읽은 FE/medium 근거는 파일 해시가 동일함을 확인해 재사용하고, API의 조회/명령 경계는 이번에 다시 대조했다. 이를 모든 파일/원본 화면의 신규 전수 재열람이나 테스트 재실행으로 계산하지 않는다. 이번에 통계 타입/검증/source/화면·기존 테스트, 인증 수단, 기기 연결, 음원 및 초안의 영향 지점을 다시 확인했다.

| 요구 묶음 | 직접 근거·원본 흐름 | API 방향 / 원본 방향에서 확인한 계약 |
| --- | --- | --- |
| AUTH-001~006 | [Auth store](../FE/src/features/auth/createAuthStore.ts)·[테스트](../FE/src/features/auth/createAuthStore.test.ts), [온보딩 source](../FE/src/features/onboarding/onboardingSource.ts); F52/53/61 | Auth subject→AppUser/Profile, 로그인 후 원래 맥락만 복귀, OTP challenge/이전 응답, Follow 성공분 보존, 3개 이상 후 진행, 로그아웃/계정 전환과 설치 연결 격리. N01 수단 수·NOT010 추적 보완 |
| DISC-001~005 | [검색](../FE/src/features/search/catalogSearch.ts)·[검색 테스트](../FE/src/features/search/catalogSearch.test.ts), [추천](../FE/src/features/recommendations/createRecommendationStore.ts); F01~05/12~15 | 공개/개인 필터·종류별 검색 문자열/전체 수·원본 순서, 추천 문맥별 본인 제외/Follow 유지, Show less/Undo 수명. UI 로컬 검색 취소를 서버 저장으로 만들지 않음 |
| WRITE-001~007 | [draftSource](../FE/src/features/editor/draftSource.ts)·[발행 테스트](../FE/src/features/editor/publishing.test.ts)·[초안 테스트](../FE/src/features/editor/draftSession.test.ts); F07~11 | 최초 저장/조건부 변경·불변 발행 결과/종결·늦은 save·본문 표현/참조/파일 준비, Publication 작성권, 사진/멘션 손실 금지. 최초 저장 조건의 기존 기술 표현 정렬 |
| LIST-001~006 | [목록 store](../FE/src/features/bookmarks/createUserListStore.ts)·[테스트](../FE/src/features/bookmarks/createUserListStore.test.ts)·[Save to](../FE/src/features/bookmarks/SaveToListSheet.tsx); F37/41/42/45~51 | 목록별 부분 확정, private/삭제→타인 저장 무효·재공개 자동 부활 없음, note/순서·제거 근거/Undo·종료 세대, 원문/오프라인 파일 삭제와 분리. LIB023 역연결 보완 |
| READ-001~005 | [본문](../FE/src/features/editor/WrittenStoryScreen.tsx), [강조 store](../FE/src/features/highlights/createHighlightStore.ts), [이력 삭제 테스트](../FE/src/features/reading-history/ReadingHistoryDeletion.test.ts); F14~16/25/29 | 본문 GET과 개인 이력/인정 분리, 같은 표현 버전/UTF-16 선택, 강조 저장 당시 인용과 현재 원문 접근 분리, 이력 삭제 경계·늦은 방문 재전송. READ-001의 STA003 참조는 실제 수집 구현 완료를 뜻하지 않음 |
| SOC-001~009 | [프로필 검증](../FE/src/features/profile/profileValidation.ts), [응답 source](../FE/src/features/responses/data/createMockResponseSource.ts)·[관리 테스트](../FE/src/features/responses/ResponseModeration.test.ts), [박수 store](../FE/src/features/reactions/createClapStore.ts); F17~23/30~36/38/55~57 | 프로필 Save/공개 대명사, typed Follow/Mute/Block, 박수 0~50와 응답 boolean 차이, 삭제 자리·자식 보존·직접 부모/조상·개인 차단/토론 관리 권한, 신고+Block 확정/재전송 |
| MEM-001~012 | [세션](../FE/src/features/membership/createMembershipSession.ts)·[테스트](../FE/src/features/membership/createMembershipSession.test.ts)·[타입](../FE/src/features/membership/types.ts); F54 | 구매 시도/검증 거래/구독/현재 혜택 구분, 취소/결과 불명·계정 전환·역순/중복·복원·원래 구매 확인과 현재 entitlement 분리. fixture 가격/모의 성공을 실판매/실거래로 취급하지 않음 |
| MEDIA-001~004 | [듣기 store](../FE/src/features/listening/createListeningStore.ts)·[타입](../FE/src/features/listening/types.ts), [다운로드 테스트](../FE/src/features/downloads/createDownloadStore.test.ts), [아이콘 store](../FE/src/features/app-icon/createAppIconStore.ts); F26~28/48/60 | 재생 UI/설치 사본/실제 음원 구분, 서버 음원은 우리 기술 선택이며 mock은 무음. 파일 완전성·혜택 철회·사본 제거·다시 받기·계정 격리. MM-P01/CA-P03 실확인 잔여 유지 |
| NOTI-001~004 | [알림 store](../FE/src/features/notifications/createNotificationStore.ts)·[테스트](../FE/src/features/notifications/notifications.test.ts), [Digest store](../FE/src/features/digest/createDigestStore.ts)·[패널](../FE/src/features/digest/DigestPanel.tsx); F06/43/44/59 | 대상 확인/이동/읽음 실패 재시도, 필드별 선호와 OS 권한/설치 연결 분리, NOT010은 현재 native 호출 없는 내부 복구 후보. 최근 10개는 조회 범위이며 보존 기간·상세 접근권·발행 일정이 아님 |
| SET-001~004 | [설정 화면](../FE/src/features/settings/SettingsScreen.tsx)·[표시 store](../FE/src/features/settings/createDisplaySettingsStore.ts)·[목적지](../FE/src/features/settings/settingsDestinations.ts); F58~62 | 표시/기본 수준 확정, 로컬 하위 선택과 부모 Save, 계정 정보·관계/선호 유지·Facebook 제외, OS/외부 안내 복귀·권한 조회와 요청 구분 |
| STATS-001/002 | [타입/검증](../FE/src/features/story-stats/statsValidation.ts)·[집계 테스트](../FE/src/features/story-stats/storyStats.test.ts)·[늦은 응답 테스트](../FE/src/features/story-stats/useStoryStats.test.tsx), [보관 F63](<../medium/flows/Profile/Story stats/ANALYSIS.md>), 아래 공식 근거 | UTC·두 지표·정렬·0/null·독립 실패/Refresh, 소유/미래 발행 제외·전체 기간·Unlisted, 페이지 합성 보완. 공개 정의 채택과 실제 독자 식별/인정/완료를 분리하여 조건부 유지 |
| SHARE-001~004 | [공유 타입](../FE/src/features/sharing/types.ts)·[adapter](../FE/src/features/sharing/shareAdapter.ts)·[테스트](../FE/src/features/sharing/shareAdapter.test.ts); F25/39/40 | typed target·private 차단·현재 권한, 작성자 또는 Friend의 링크 발급, 수신 권리와 발급자 전체 자격 분리, query POST는 읽기, OS 전달/앨범 파일과 서버 저장 이력 분리 |
| WEB-001~003 | [라우트](../Web/src/app/App.tsx)·[기존 WEB 근거](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md); Web 6페이지 | 정적 화면/언어/테마, 문의 mailto·복사와 서버 접수 성공 분리. 미수록 SupportTicket/계정 삭제 실행 API를 추가하지 않음 |
| NFR-001~009 | [FE/원본 전체 역색인](../AGENT/DESIGN/API_OUTLINE/TRACEABILITY.md#features), [공통 계약](../AGENT/DESIGN/API_OUTLINE.md#rules)·[품질 연결](../AGENT/DESIGN/API_OUTLINE.md#quality) | 주체/소유권·임시/확정·중복/버전·복구·파일·기기·로그 최소화·페이지/호환·근거 수준을 전 후보에 적용. 최종 제한값/성능·실제 DB 동시성·기기 실행은 후속이며 품질 9개 문서 적합과 구분 |

63개 보관 흐름의 기존 5·8절 관찰/미수록 경계를 API→원본으로 역대조하고 전체 연결을 검사했다. 통계 F63은 이번에 다시 읽었다. 앞선 단계에서 본 원본 화면의 관찰을 재사용했으며 이번에는 캡처 전수/신규 이미지 검사를 수행하지 않았다. 현재 원본의 성공 화면·FE mock의 합계/영수증을 실제 서버/공급자 성공 증거로 쓰지 않는다.

### 발견·수정 전후·이유와 대안

| ID·분류 | 수정 전 → 수정 후 | 직접 근거·이유·대안·영향 |
| --- | --- | --- |
| API-R22 · 최신 근거 미전파 | 통계 인정 전체가 미정처럼 보이고 MeasurementInput→집계로 축약 → 공개 5초/30초·사용자/일 정의 채택, 주장/접수/인정/집계/완료·두 중복 범위·조건부 합산 구분 | 공식 Stats/FAQ·최신 1~3단계·FE fixture 소유 필터. 조회·Refresh·History·알림 읽음으로 인정하는 대안은 근거 없음. STA001~003·INT05·T05·논리 역색인 영향; 실제 식별/완료는 미확인 유지 |
| API-R23 · 화면 정보/페이지 계약 누락 | Lifetime에 ID/발행일/수치만 명시 → 소유/sort·제목/Unlisted·전체 firstPublishedAt·대상/표시/집계 snapshot·전체 배열 합성 조건 보완. 두 조회의 asOf 이후 발행 제외 명시 | types/statsValidation/StoryStatsScreen/storyStats.test. 페이지별 최솟값은 전체 기간 검증과 충돌. 현재 source 전체 배열 보존을 기준안으로 삼고 점진 로딩은 후속 계약 재검토 대안. 미완료 집계는 0/null 신규 정책으로 숨기지 않음 |
| API-R24 · 양방향 추적 누락 | NOT010 본문에는 AUTH004/NOTI003이나 요구 표/FE·논리 역색인 누락; LIB023·음원 준비·새 측정 논리 객체 역색인 불충분 → 양쪽 연결과 DIS 표기 보완 | FE 계정/알림의 늦은 결과 격리·Undo 종료 행동과 DATA_MODEL의 설치 복구/수명·MeasurementReceipt/RecognizedMeasurement. native proof/세대 복구는 필요한 서버 기술 설계이며 현재 FE HTTP 호출 사실로 바꾸지 않음. API 수/경로 변화 없음 |
| API-R25 · 최신 제외 결정 미전파 | N01 가입4/로그인5, 현재 설정/서버 역연결·T01에 Facebook 잔여 → 가입3/로그인4 및 현재 연결에서 제외 | 사용자 결정·최신 AUTH-001/SET-002. FE에 남은 Facebook UI는 후속 구현 대상이지 API 재포함 근거가 아님. ACC011~013의 과거 본문/이력은 보존 |
| API-R26 · 기술 선택의 옛 대안 혼재 | 서버 음원 채택 후에도 MED001~003/N05는 엔진 미선정·native 대체 조건부, CNT005는 최초 expectedStoredVersion 없음 → 현재 서버 음원 선택 및 최초 저장본 부재 조건/기존 0 표현을 일치 | FE의 음원 준비/옵션·초안 최초 save와 최신 논리 관계를 바탕으로 기술 역할 확인. native 엔진은 기존 대안, 음성/긴본문 실제 지원 MM-P01은 미완료. 초안 기대 version 생략을 무조건 덮어쓰기로 해석하지 않도록 구분; 최종 DTO/새 숫자 정책 추가 없음 |
| API-R27 · 판정/인계 시점 혼동 | 과거 80/80 완료와 다음 상세 신규 작성/통합 문구 → 이번 80개 재대조·78개 적합/통계2개 조건부 및 5단계 기존 상세 재검토로 구분 | 최신 3단계 입력·이번 API 계약 대조 결과. 과거 검토 기록/ID 유지, 다른 단계 체크는 변경하지 않음 |

임의 추가 기능/불필요 API도 역대조했다. 미제출 시트·정렬 선택·Undo stack·재생 위치·OS 공유/아이콘·Web 문의에 새 업무 API를 강제하지 않는다. 앱 Auth를 복제한 login/OTP API, 수동 초안/발행 글 삭제, 새 paywall/공유 영구 이력/독자별 통계 공개 API도 추가하지 않는다. 기존 PublishReceipt·기기 세대 복구·외부 결과 조회·Undo 수명 종료는 사용자 동작을 지키는 서버 내부 기술 설계로 판정했다. 공급자/물리/실행 잔여가 있다는 이유로 확정된 기능을 새 제품 선택 대기로 돌리지 않았다.

### 공식 자료·한계

2026-12-05 [Medium Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats)·[Stats FAQ](https://help.medium.com/hc/en-us/articles/360024113314-Frequently-asked-questions-about-Medium-Stats)를 직접 열었다(표시 갱신일 2026-11-13). Web/App 공개 정의는 로컬 공백 보완에 사용했다. 현재 공식의 시간/일별 갱신·추가 지표와 로컬 UTC·Updated daily·두 지표의 차이는 [통계 경계](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#stats-contract)에 기록하고 로컬 재현을 유지했다. 이번에 확인한 두 문서에서는 내부 endpoint/스키마·guest/독자 키·글 사이 중복 범위·수집 완료·보존 기간을 확인할 수 없다. 이전 E01~E05/영역별 공급자 조사는 원래 확인 날짜/범위의 근거로 참조했으며 이번에 전 공급자 문서를 새로 검증한 것으로 세지 않는다.

<a id="second-pass-20261205"></a>

### 수정 후 별도 대조

수정 후 후보→요구/명세/관계→FE/medium과 반대 방향을 다시 확인했다. 이 단계에서 측정 접수/인정·음원 준비 객체의 역연결, DIS 표기와 동일 UTC 날짜의 미래 발행 제외를 추가 보완하고 영향받은 STA001~003·역색인을 재대조했다. 검토/인계 기록을 연결한 뒤 링크/표/추적 구조도 다시 검사했다.

| 교차 사례 | 수정본에서 유지/보완한 판정·한계 |
| --- | --- |
| Auth 성공·bootstrap 실패·A→B·늦은 기기 해제/복구 | ACC001/002와 N01, NOT006/007/010. Auth subject와 업무 user 분리·같은 사용자 재생성 금지. GET 복구는 등록/해제가 아니고 A의 늦은 세대가 B를 탈취하지 않음. 실제 proof/token·OS 검증 별도 |
| 자동 저장 중 발행→응답 유실→재시도→늦은 save | CNT005/006/007·AST 참조. 최초 부재/저장 version·확정 발행 결과와 초안 종결·불변 본문/파일 보호를 함께 대조. 결과 조회가 새 발행을 만들지 않고 확인되지 않은 실패로 종결을 되돌리지 않음 |
| Save to 일부 성공·목록 private→public·Remove/Undo→수명 종료 | LIB008~015/023·COM007. 목록별 성공 보존·타인 저장 자동 부활 없음·현재 구성/접근 검사·종료 세대의 Undo 부활 금지. 목록/원문/사본 삭제는 서로 다른 효과 |
| 삭제된 조상 A→정상 자식 B의 답글·개인 차단·토론 closed/hidden | COM010~020의 직접 부모와 조상 검사 구분. A 직접 새 답글 거부와 B 새 답글 허용 조건 공존, 타인 답글/삭제 자리 보존. 개인 Block을 모든 독자의 삭제로 확대하지 않음 |
| 구매 취소/결과 불명·중복/역순·계정 전환·혜택 철회 | MEM003~009/INT02·MED/SHR. 검증된 거래와 현재 자격 분리·pending은 자격 아님·외부 승인과 DB 반영 분리. 실상품/음성/오프라인 잔여 유지 |
| 알림 대상 철회·이동 후 읽음 실패·선호 저장과 전송 응답 유실 | NOT001~010/INT01/03. 읽음 재시도와 대상 재이동/측정 구분, 필드별 선호·OS 권한·설치 연결·발송 결과 별도. unknown은 성공/미발송으로 단정하지 않으며 공급자 확인과 재처리 상세는 후속 |
| Digest 최근 10개·원문 접근 상실·기록 삭제/보존 | NOT008/009·LIB019~022. 조회 범위≠보존 기간/무제한 사본. 개인 이력 삭제≠통계 삭제. 기술 명령 최소표식과 제품 자료 보존을 분리하고 NS-U01/03 기간을 만들지 않음 |
| 같은 측정 재전송·다른 입력의 같은 독자/일·늦은 측정·재집계 | STA003/INT05. 주장 접수와 인정/완료 별도, 재전송 중복과 계수 중복 별도. 미판정 입력/수집 단절을 fact watermark로 완료 처리하지 않음. 정확한 키/일 경계·합산/완료 관계는 조건부 |
| 같은 수치 snapshot 중 새 발행/정렬·삭제/철회·계정 전환 | STA001/002. asOf 이후 발행 제외·전체 대상의 첫 발행일·표시 정보/순서/수치 결속·현재 권한 우선. 로컬 UTC·Updated daily·0/null·부분 실패/늦은 응답 격리 유지. 커서 만료/재시작의 상세 형식은 후속 |

<a id="api-verdicts-20261205"></a>

### API별 윤곽 판정

아래 적합은 **사용자 동작을 지원하는 조회/명령 책임과 추적 계약의 적합**이며 구현 준비/공급자/최종 상세/실행 완료가 아니다. 모든 행에 G-R/G-C/G-V/G-X/G-L와 관련 NFR을 적용했다. 해당 후보 본문이 입력·권한·효과·실패/페이지 및 직접 근거를 제공한다. 통계 세 행은 미확인 인정/합산/완료 관계를 별도로 남긴다. 다른 영역의 CA-P03/MM-P01/MM-U01 등은 적합 판정으로 해소하지 않는다.

| API | 판정 | 상세/외부/실행 잔여 |
| --- | --- | --- |
| [API-ACC-001](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-001) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-002](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-002) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-003](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-003) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-004](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-004) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-005](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-005) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-006](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-006) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-007](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-007) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-008](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-008) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-009](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-009) | 적합 | T01/T08·Auth/기기 실행 |
| [API-ACC-010](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-010) | 적합 | T01/T08·Auth/기기 실행 |
| [API-AST-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-001) | 적합 | T02/T06/T08·실파일/공급자·CA-P03 해당 분기 |
| [API-AST-002](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-002) | 적합 | T02/T06/T08·실파일/공급자·CA-P03 해당 분기 |
| [API-AST-003](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-003) | 적합 | T02/T06/T08·실파일/공급자·CA-P03 해당 분기 |
| [API-AST-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-004) | 적합 | T02/T06/T08·실파일/공급자·CA-P03 해당 분기 |
| [API-AST-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-005) | 적합 | T02/T06/T08·실파일/공급자·CA-P03 해당 분기 |
| [API-AST-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-006) | 적합 | T02/T06/T08·실파일/공급자·CA-P03 해당 분기 |
| [API-AST-007](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-007) | 적합 | T02/T06/T08·실파일/공급자·CA-P03 해당 분기 |
| [API-CNT-001](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-001) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-002](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-002) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-003](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-003) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-004](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-004) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-006) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-007](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-007) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-008](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-008) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-009](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-009) | 적합 | T02/T08·발행/참조 실행 |
| [API-CNT-010](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-010) | 적합 | T02/T08·발행/참조 실행 |
| [API-COM-001](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-001) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-002](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-002) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-003](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-003) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-004](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-004) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-005](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-005) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-006](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-006) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-007](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-007) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-008](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-008) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-009](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-009) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-010](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-010) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-011](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-011) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-012](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-012) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-013](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-013) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-014](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-014) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-015](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-015) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-016](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-016) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-017](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-017) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-018](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-018) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-019](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-019) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-020](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-020) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-021](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-021) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-COM-022](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-022) | 적합 | T04/T08·권한/동시성/신고 운영 |
| [API-DIS-001](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-001) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-002](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-002) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-003](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-003) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-004](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-004) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-005](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-005) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-006](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-006) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-007](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-007) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-008](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-008) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-009](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-009) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-010](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-010) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-011](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-011) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-012](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-012) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-DIS-013](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-013) | 적합 | T04/T05/T08·운영 순위/페이지 실행 |
| [API-LIB-001](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-001) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-002](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-002) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-003](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-003) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-004](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-004) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-005](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-005) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-006](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-006) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-007](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-007) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-008](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-008) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-009](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-009) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-010](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-010) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-011](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-011) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-012](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-012) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-013](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-013) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-014](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-014) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-015](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-015) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-016](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-016) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-017](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-017) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-018](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-018) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-019](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-019) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-020](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-020) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-021](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-021) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-022](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-022) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-LIB-023](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-023) | 적합 | T04/T08·경합/철회/수명 실행 |
| [API-MED-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-001) | 적합 | T06/T08·MM-P01/CA-P03 해당 분기·실기기 |
| [API-MED-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-002) | 적합 | T06/T08·MM-P01/CA-P03 해당 분기·실기기 |
| [API-MED-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-003) | 적합 | T06/T08·MM-P01/CA-P03 해당 분기·실기기 |
| [API-MED-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-004) | 적합 | T06/T08·MM-P01/CA-P03 해당 분기·실기기 |
| [API-MED-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-005) | 적합 | T06/T08·MM-P01/CA-P03 해당 분기·실기기 |
| [API-MEM-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-001) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-MEM-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-002) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-MEM-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-003) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-MEM-004](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-004) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-MEM-005](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-005) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-MEM-006](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-006) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-MEM-007](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-007) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-MEM-008](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-008) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-MEM-009](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-mem-009) | 적합 | T03/T08·실상품/거래·MM-U01 해당 분기 |
| [API-NOT-001](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-001) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-002](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-002) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-003](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-003) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-004](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-004) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-005](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-005) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-006](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-006) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-007](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-007) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-008](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-008) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-009](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-009) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-NOT-010](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-010) | 적합 | T01/T05/T08·선호/기기/발송 경계·공급자 실행 |
| [API-SHR-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-001) | 적합 | T07/T08·운영 주소/기기/권한 실행 |
| [API-SHR-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-002) | 적합 | T07/T08·운영 주소/기기/권한 실행 |
| [API-SHR-003](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-003) | 적합 | T07/T08·운영 주소/기기/권한 실행 |
| [API-STA-001](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-001) | 조건부 | T05/T08·식별/시간·두 중복·합산/완료/수명 |
| [API-STA-002](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-002) | 조건부 | T05/T08·식별/시간·두 중복·합산/완료/수명 |
| [API-STA-003](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-003) | 조건부 | T05/T08·식별/시간·두 중복·합산/완료/수명 |

**집계:** 작성 80/80·대조 수행 80/80, 윤곽 적합 78/80(기능 69·품질 9), 조건부 STATS-001/002. HTTP 115개(앱 113·공급자 수신 MEM008/009 2), 윤곽 적합 112·통계 조건부 3. STA003은 수집 방식에 따른 endpoint 존재도 조건부, STA001/002는 필요한 조회이며 인정/집계 결과 계약이 조건부다. 제외·보관 Facebook ACC011~013 3개는 집계 밖이다. 비HTTP 6개(N01~N06)와 내부 5개(INT01~05)의 책임 대조를 수행했다. INT01/03의 발생/편성/발송 운영 조건, INT05의 인정/완료 및 각 공급자/실행 잔여는 여전히 미확인이다. 비HTTP/내부 경계 수를 HTTP 완료 수에 합산하지 않는다.

<a id="handoff-20261205"></a>

### 남은 미확인 범위와 5단계 인계 순서

| 구분·선행 순서 | 전달할 항목·재검토 범위 | 완료로 보지 않는 범위 |
| --- | --- | --- |
| 1. 공통 기준/구성 | DB_API_FOUNDATION 및 공통 권한/멱등/버전/참조·외부 효과·조회/명령 경계부터 최신 1~4단계와 대조. 문서의 옛 선택지/현재 선택 구분 | 전체 물리 키/제약·최종 DTO/오류/페이지·DDL/OpenAPI·실제 PostgreSQL 증거 |
| 2. 영역1 계정 → 영역2 콘텐츠 | Facebook/P01 제외, 인증→AppUser/Profile·기기 복구 인계; 최초 저장 조건·발행 영수증/초안 종결·본문 버전·파일 참조/보호 | Auth/메일 실설정·동시성 실행·CA-P03. 이번에 1~3단계를 수정할 새 제품 동작 충돌은 발견하지 못함 |
| 3. 영역3 목록·소통·탐색·공유 | Save to 부분 확정·Undo 종료·private/republic·타인 저장·댓글 부모/조상/토론 권한·검색/페이지/캐시·공유 현재 접근을 대조 | 기존 영역3의 실제 Auth/DB/링크·신고 운영/수명 잔여. 다른 영역 잔여를 임의 완료하지 않음 |
| 4. 영역4 결제·구독·혜택·미디어 | 거래/구독/현재 자격·원래 결과/재조회·서버 음원·설치 캐시·철회 연결. 공급자 매핑/설정은 별도 확인 | MM-U01 실제 SKU/앱 가격/변경 모드, MM-P01 15음성/긴본문, CA-P03 Unsplash 영속 오프라인. 사용자 제품 재선택 대기 아님 |
| 5. 영역5 알림·발송·통계 | 이번 통계 변경을 우선 영향 항목으로 열고 ANA03/04/05·STA001~003·NS-F20/21에 전파. 과거 ‘공식 정의 미채택’ 설명을 최신 입력으로 사용하지 않음. Lifetime 대상/기간/페이지 합성, NOT010 양방향 연결도 확인 | 실제 독자/guest·시간 누적·중복 키/일 경계·글별→작가 합산·수집 완료·늦은 입력/재집계·삭제/철회 계약. NS-F12/17/22와 NS-U01/03의 미공개 선정/편성/발송 일정·자료 보존도 독립 유지 |
| 이후 실행 검증 | 공급자 설정·실거래/발송·OS·서버 권한/동시성·파일·집계/복구 시나리오를 실제 환경에서 검증 | 이번 작업은 자료/문서 대조뿐. fixture 날짜/수치·모의 성공·기술 재시도/만료값은 제품 보존 정책이나 실제 실행 성공이 아님 |

공개 정의로 확인된 범위를 새 제품 질문으로 돌리지 않는다. 자기 글/봇/오디오 인정, 정확한 독자/일 범위와 보존 기간은 확인한 공개 자료의 한계로 남긴다. 기술적으로 결정/검증할 부분은 서버 설계에서 처리하되 원본 동작을 바꾸는 충돌이 확인될 때만 근거와 영향을 제시한다. 현재 독립적인 다음 검토를 막는 새 기준 충돌/사용자 질문은 없다.

**진행 가능한 범위:** 전체 80개를 대상으로 위 순서의 기존 상세 설계 재검토를 시작할 수 있다. 통계도 조회/표시·공개 정의·논리 역할은 대조 가능하나 조건부 계약을 확정된 완료 입력으로 넘기지 않는다. 전체 DDL·최종 OpenAPI 통합으로 바로 건너뛰거나 전체 설계 완료로 표시하는 판정은 아니다.

### 최종 검사·보존·한계

2026-12-05 최종 정적 검사: 대상 문서 11개의 로컬 링크 2,726개 경로/앵커·표 138개 오류 0, 기존 명시 앵커 150개 보존. 요구 ID 80개가 요구사항/기능/관계/API 체크리스트와 일치하고 기능 요구↔API 직접 연결 295개가 양방향 일치한다. 유효 API 115개의 ID·method/path 중복/변경 없음, 제외 Facebook 3개·비HTTP 6개·내부 5개·Medium 63흐름·FE 27영역 연결 유지. 요구 체크 78개 적합/2개 조건부 및 API별 112개 적합/3개 조건부를 문서에서 직접 집계해 확인했다. `git diff --check` 통과. 추적 1,344개 중 4단계 문서 7개만 변경, 나머지 1,337개와 FE·medium·Web 1,151개는 시작 해시와 일치한다. HEAD `bd349bc` 유지, staged 0·새 repo 파일 0. 과거 테스트/검사 수치는 이번 결과로 승계하지 않는다.

문서 의미 대조와 정적 구조 검사를 수행했으며 이번에는 제품 테스트/에뮬레이터·실제 API/DB/기기/발송/결제를 실행하지 않았다. 이전 테스트 결과는 당시 기록으로만 보존했다. 공급자 설정/환경/제품 코드·1~3단계·5단계 문서는 변경하지 않았고 Git commit/push도 하지 않았다. 명시한 조건부/미확인 범위 외에 이번 확인 범위에서 추가 오류·누락은 발견하지 못했다. 후속 설계/구현 증거로 계약이 달라지면 영향 항목을 다시 연다.

<a id="findings"></a>

## 발견·보완 항목

발견일: 2026-12-03 · 단계: 서비스 순서3(API 윤곽) · 담당: 이번 문서 작업 · 분류: API/논리 관계 설명의 누락·부정확성. 아래 해결은 **문서 범위**이며 실제 FE/서버 결함 수정이나 외부 실행 통과가 아니다. 각 행의 완료 조건은 근거와 같은 계약이 후보/관계에 반영되고 영향 요구를 다시 대조하는 것이다.

| ID | 발견한 차이·영향 요구 | 근거와 보완 | 상태 |
| --- | --- | --- | --- |
| API-R01 | 본문 말미 관련 글의 구체 조회가 공통 추천 설명에만 남음. READ-001·DISC-003 | [ReferenceArticleFooter](../FE/src/features/article/ReferenceArticleFooter.tsx)의 작가별 편성·카드 순서/개인 제외를 [DIS-013](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-013)에 연결. 운영 추천 산식은 T05 | 보완 후 3차 대조 해결 |
| API-R02 | 이미지 준비/확인이 pending이면 결과를 읽는 경로가 불명확. WRITE-003·SOC-001·NFR-005 | [imageSource](../FE/src/features/editor/imageSource.ts)의 준비/실패·선택 수명을 입력으로 [AST-007](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-007) 조건부 결과 조회 추가. 준비와 문서/프로필 확정 분리 | 보완 후 3차 대조 해결 |
| API-R03 | 개인 필터를 공통 표현하면 검색과 Digest의 차이를 놓침. DISC-002·NOTI-004 | [SearchScreen](../FE/src/features/search/SearchScreen.tsx), [DigestPanel](../FE/src/features/digest/DigestPanel.tsx), [useRecommendedArticles](../FE/src/features/recommendations/useRecommendedArticles.ts) 대조. 검색은 Block, Digest는 Block+Mute/HiddenStory 미적용, 추천은 관련 제외 적용을 DIS-003/NOT-009에 명시 | 보완 후 3차 대조 해결 |
| API-R04 | 항목을 다시 추가한 뒤 과거 Undo 근거가 남으면 옛 메모/위치로 새 의도를 덮을 수 있음. LIST-001/004·NFR-003 | [createUserListStore](../FE/src/features/bookmarks/createUserListStore.ts)의 setArticleInList/removals·undoRemove 대조. [LIB-008~010](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-008)에 끝 추가·기존 항목 보존·이전 제거 근거 무효화 명시 | 보완 후 3차 대조 해결 |
| API-R05 | 이력 행 삭제 뒤 옛 방문/삭제 재전송 판정 근거가 데이터 관계 설명에 부족. READ-005·NFR-002/003/008 | [현재 snapshot source](../FE/src/features/reading-history/createReadingHistoryStore.ts)와 [LIB-020~022](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-020) 대조. [HistoryMutationBoundary](../AGENT/DESIGN/DATA_MODEL.md#library) 추가. 삭제 이전 방문/이후 새 방문·clear 재전송을 분리; 물리 저장/수명은 T04/T08 | 관계4개 검토 재개 후 해결 |
| API-R06 | 인용/범위 검증만으로는 다른 글/목록 토론에 인용을 붙이는 경우와 서로게이트 중간 경계가 모호. READ-003/004·SOC-005·NFR-005 | [selectionDocument](../FE/src/features/highlights/selectionDocument.ts), [Response 타입](../FE/src/features/responses/types.ts), [관계 무결성](../AGENT/DESIGN/DATA_MODEL.md#consistency) 대조. LIB-017/COM-014/SHR-001에 같은 Story·표현/UTF-16 투영·경계 검사 연결 | 보완 후 3차 대조 해결 |
| API-R07 | 신고의 typed target 설명에 response parent·실제 writer 검증이 덜 드러남. SOC-007 | [ReportTarget](../FE/src/features/moderation/types.ts)·기존 관계 명세와 [COM-021](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-021) 대조. 같은 Discussion 부모·서버 작성자, Publication을 개인 작가로 오인한 차단 금지 명시 | 보완 후 3차 대조 해결 |
| API-R08 | 관계 목록 API 후보를 현재 followers 상세 데이터 구현 증거로 오인할 여지. SOC-001 | [ConnectionsScreen](../FE/src/features/community/ConnectionsScreen.tsx)의 빈 followers/실제 following 경계 확인. [DIS-012](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-012)에 fixture 수로 상세 행을 만들지 않고 실제 Follow 원본만 조회하도록 명시 | 보완 후 3차 대조 해결 |
| API-R09 | 알림 정렬에 createdAt이라는 잘못된 시각명을 사용. NOTI-001 | [sortNotifications](../FE/src/features/notifications/types.ts)의 **occurredAt DESC→ID ASC**로 [NOT-001](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-not-001) 수정. 서버 수신/생성 시각과 분리 | 1차 완료 항목을 2차에 재개, 3차 해결 |
| API-R10 | 온보딩 최초 started 확정의 같은 단계 저장이 명시되지 않음. AUTH-005 | [onboardingSource](../FE/src/features/onboarding/onboardingSource.ts)의 allowed/self-transition·started=true를 [ACC-006](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md#api-acc-006)에 반영. GET은 진행 변경 없음 | 1차 완료 항목을 2차에 재개, 3차 해결 |
| API-R11 | 목록 삭제 설명에 관련 토론/박수/신고의 공개 접근 종료가 덜 명시됨. LIST-002/005/006 | [관계 삭제 효과](../AGENT/DESIGN/DATA_MODEL.md#library)와 [LIB-006](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-006)를 일치시킴. 원문/타인 답글 원본 무조건 cascade와 보존 purge를 구분 | 보완 후 3차 대조 해결 |
| API-R12 | 기존 공통 규칙은 COMMON/API_SPEC 위치를 제안해 이번 사용자 지정과 중복 가능 | [API 계약 규칙](../AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md)을 AGENT/DESIGN/API_OUTLINE·TODO 단일 책임으로 갱신. 기존 진행/다음 작업 문서의 API 미착수 표기도 현재 단계로 연결 | 연결 대조 해결 |
| API-R13 | 공통 품질 표에 없는 COM-023·추가된 AST-007 미반영, 내부 발송 설명에 별도 작가 이메일 원본처럼 읽히는 이름 잔존 | [공통 표](../AGENT/DESIGN/API_OUTLINE.md#quality)를 실제 COM-021/022·AST-007에 연결. [INT-03](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#int-03)은 [Follow.writerEmailEnabled](../AGENT/DESIGN/DATA_MODEL.md#community)로 명확화. 실제 Markdown의 축약 ID·범위와 양방향 연결까지 검사 | 4차 보완 후 최종 대조 해결 |
| API-R14 | 답글의 직접 부모와 모든 조상의 비삭제 조건을 혼합, 본인 삭제의 개별 hidden 거부 조건 생략 | [응답 source](../FE/src/features/responses/data/createMockResponseSource.ts)의 작성 143~157행·삭제 173~186행 및 [기능 명세](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-005) 대조. [COM-014](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-014)는 삭제 조상 아래 정상 자식에 답글 가능, 직접 삭제 부모에는 불가. COM-016은 토론 전체 hidden과 개별 hidden을 구분. [관계 초안](../AGENT/DESIGN/DATA_MODEL.md#community)도 보완 | 관계 검토5개 재개 후 재대조 해결 |
| API-R15 | 토론 소유자의 개인 Block이 모든 독자에게 적용되는 것으로 읽힐 수 있음 | [visibleResponses](../FE/src/features/responses/responseVisibility.ts)의 ownerId===userId 및 [기존 권한 테스트](../FE/src/features/responses/ResponseModeration.test.ts) 대조. [COM-006/011~014](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-011)·관계 초안에 조회자별 차단/전역 개별 hidden/쓰기 검사 차이를 명시 | 4차 보완 후 최종 대조 해결 |
| API-R16 | 제어 문자 일괄 거부로 소개 줄바꿈·탭까지 막을 여지, 가입 이름 공백/소개·목록 설명 길이 단위가 불명확 | [profileValidation](../FE/src/features/profile/profileValidation.ts), [EmailLogin](../FE/src/features/auth/EmailLogin.tsx), [목록 검증](../FE/src/features/bookmarks/hasInvalidListMetadata.ts)·[목록 폼](../FE/src/features/bookmarks/ListEditorSheet.tsx) 대조. ACC-002/004·LIB-004에 빈 이름과 내부 공백 구분, LF/TAB 예외·코드 포인트/UTF-16 단위·설명 공백 보존 명시 | 4차 보완 후 최종 대조 해결 |
| API-R17 | 멘션 후보의 검색/순서를 단순히 FE 기준이라고만 적어 다른 검색 규칙과 혼용 가능 | [MentionSuggestions](../FE/src/features/editor/MentionSuggestions.tsx)·[mentionQuery](../FE/src/features/editor/editorModel.ts)와 [보관 흐름](<../medium/flows/Home/Publishing a story/Mentioning a user/ANALYSIS.md>) 대조. [CNT-010](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-010)에 빈 입력 안내, writer 한정·name/handle·마침표/하이픈 제거·부분 일치·디렉터리 순서 명시. 서버 locale/상한은 T02/T05/T08 | 4차 보완 후 최종 대조 해결 |

| API-R18 | 공개 프로필 저장에는 대명사가 있으나 조회 결과 설명에서 빠짐. SOC-001·DISC-003·SHARE-001 | [PublicIdentityScreen](../FE/src/features/community/PublicIdentityScreen.tsx)·[useIdentityCatalog](../FE/src/features/community/useIdentityCatalog.ts)·[대명사 흐름](<../medium/flows/Profile/Editing profile information/Adding pronouns/ANALYSIS.md>) 대조. [DIS-009](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-009)에 writer pronouns·빈 배열과 같은 Profile 원본을 명시. Publication과 구분 | 5차 보완 후 재대조 해결 |
| API-R19 | 개인 강조의 저장 제목/작가명 누락, 원문 접근 상실과 개인 인용 조회를 일괄 결합, 재저장 시 새 ID 가정. READ-003/004·NFR-001/002/003/005 | [HighlightList](../FE/src/features/highlights/HighlightList.tsx)·[source](../FE/src/features/highlights/data/createMockHighlightSource.ts)·[types](../FE/src/features/highlights/types.ts)·[Provider](../FE/src/features/highlights/HighlightProvider.tsx)를 [LIB-016~018](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-016)·[관계 초안](../AGENT/DESIGN/DATA_MODEL.md#library)에 반영. 저장 인용/표시 정보와 현재 원문 접근 분리, 본인 제거·다른 계정 격리 유지, 같은 범위 재저장의 옛 삭제 재전송 보호. 실제 키/보존 계약은 T04/T08 | 5차 보완 후 재대조 해결 |
| API-R20 | 종류별 검색 대상 필드와 전체 결과 수가 불명확하여 화면/검색 의미가 바뀔 수 있음. DISC-002·NFR-008 | [SearchScreen](../FE/src/features/search/SearchScreen.tsx)·[CatalogSearchResults](../FE/src/features/search/CatalogSearchResults.tsx)·[검색 source](../FE/src/features/search/data/mockSearchSource.ts)·[DiscoveryRow](../FE/src/features/topics/DiscoveryRow.tsx) 대조. [DIS-003](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-003)에 종류별 검색 필드, 발행 글→보관 글 순서, 같은 필터의 전체 수/표시 생략과 페이지 수 구분. 집계/통합 색인 방식은 T05 | 5차 보완 후 재대조 해결 |
| API-R21 | 추천의 본인 제외/필터를 모든 문맥에 동일 적용할 여지. AUTH-005·DISC-003/004 | [DiscoveryScreen](../FE/src/features/topics/DiscoveryScreen.tsx)·[OnboardingScreen](../FE/src/features/onboarding/OnboardingScreen.tsx)·[RefineRecommendationsScreen](../FE/src/features/recommendations/RefineRecommendationsScreen.tsx) 대조. [DIS-008](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-008)에 문맥별 본인/Mute/Block·편성, 이미 Follow한 대상 유지, Following/Muted 관리 목록과 추천 필터의 차이 명시 | 5차 보완 후 재대조 해결 |

<a id="cross-review"></a>

## 3차 의미 재대조 — 추가 발견 없음

2차 보완 이후 아래 사례의 문서 계약을 다시 읽고 실제 source와 맞췄다. 이전 검토를 다시 연 AUTH-005/NOTI-001, 1차 보완 영향17개, 관계 검토4개를 모두 재확인했다. API의 목적·권한·입력·결과·상태·실패/취소/재시도·목록·외부 의존 필드도 역으로 점검했다. **확인한 API 윤곽 범위에서 추가 누락·모순을 발견하지 않았다.** 아래는 실행 테스트가 아닌 설계 대조 결과다.

| 시나리오 | 대조한 API·경계 | 판정 근거 |
| --- | --- | --- |
| X01 게스트 저장→로그인 | N01·ACC-001/002·LIB-008 | 로그인만으로 자동 저장하지 않음, 신규 앱 초기화/기존 계정 구분 |
| X02 자동 저장→발행 응답 유실 | CNT-005~007·AST | schema/version·fixed payload·receipt·Draft 종결, 늦은 save로 부활 없음 |
| X03 A 공개 목록→B 저장→private→public | LIB-002/006/007/015·SHR-003·NOT-002 | 방문 접근 철회와 SavedList 무효화, 재공개 자동 복원 없음. 타인 목록 전체 다운로드 추가 없음 |
| X04 A 댓글→B 답글→A 삭제 | COM-012/014/016/017 | 작성자 표시가 남는 삭제 자리·B 답글 보존, 새 답글/유효 반응 제한 |
| X05 Mute/Block/HiddenStory/토론 hidden | DIS·COM-004~007/010~020·NOT-009 | 직접 읽기·검색·추천·Digest의 서로 다른 필터, 숨김과 삭제 구분 |
| X06 구매→혜택→계정/자격 변경 | MEM-001~009·MED·SHR·N03 | 실제 검증 근거만 자격, pending/불명/중복/역순·원래 거래와 현재 자격 구분 |
| X07 Highlight→인용 응답/공유 | CNT-001/002·LIB-016~018·COM-014·SHR-001 | 같은 Story/표현/범위, 본인 강조/타인 보관 강조 구분·사진 선택 지원 경계 유지 |
| X08 알림 대상 실패/읽음 실패 | NOT-001~003·COM-013·LIB-002 | 검사/이동 실패면 미읽음, 이동 성공 후 읽음만 Retry, occurredAt 정렬 |
| X09 알림 두 필드 중 하나 실패 | NOT-004/005 | 필드별 version/의도 분리, 성공 필드 보존, 전체 표시 snapshot 저장과 구분 |
| X10 History 삭제→늦은 방문→새 방문→Stats | LIB-019~022·STA·HistoryMutationBoundary | 같은 과거 방문 재전송은 복원하지 않음, 실제 새 방문 허용, 통계 원본과 분리 |
| X11 항목 제거/Undo·사본 제거 | LIB-008~012·MED-004/005·N05 | 검증 제거 근거·메모·다음/이전/index 복원, 재추가 후 옛 Undo 무효, 물리 파일 복구 아님 |
| X12 Web 문의→메일 앱→복귀 | N04·WEB 기능 명세 | 실제 mailto/복사, 접수 테이블/탈퇴 endpoint 추가 없음 |
| X13 표시 설정 조회/저장 중 후속 선택 | ACC-009/010·N02 | 선택한 필드와 조회값 병합 후 최신 전체 snapshot 순차 저장, NOT-005와 다른 계약 |
| 온보딩 최초 시작/관심사 부분 실패 | ACC-005/006·COM-002·N01/N03 | 같은 step started 저장, topic Follow 성공분 보존, 최소3/팔로우0/미구매 완료·enabled/denied/skipped 구분 |
| 같은 ID 문자열·다른 자원/주체 | 전 후보 typed target/owner·DATA_MODEL | story/list, writer/publication/topic, AppUser/Auth subject, 로컬 ID/영속 ID를 분리 |
| 삭제·재정렬·페이지 경합 | LIB-003/006/012·G-L/G-V | 전체 항목 순열/같은 구성 version, 부분 페이지를 전체로 덮어쓰지 않음 |
| A→B→A·동일 계정 재로그인 | G-R/G-C/G-V·NOT-006/007·N01 | 계정 ID만으로 오래된 세션/기기 등록 명령을 유효 처리하지 않음 |
| 통계 0/null/기간·Refresh | STA-001/002·NFR | 일별 null과 정수 합계/누적 수치 구분, UTC 범위·coverage·정렬·독립 실패 보존 |
| 외부 준비 성공 후 DB 실패 | AST-002/003/007·MEM-004·INT-02/04 | 외부 효과를 rollback했다고 하지 않음, 동일 작업 확인·참조/정리·중복 방지 |

<a id="fourth-review"></a>

## 사용자 요청 4차 추가 검토 — 2026-12-03

이전 작성 결과와 미커밋 문서를 보존하고 HEAD `49751cb`에서 재검토했다. API 후보 116개의 목적·입력·결과·권한·변경·실패/재시도·페이지·외부 경계를 읽고, 요구사항/기능 명세의 80개 항목과 역대조했다. 실제 FE source의 세부 조건을 확인하여 API-R13~R17을 보완했다. 첫 16개 검토를 재개한 뒤 API→요구 역연결과 내부 발송 영향을 확인하여 **25개 요구**로 재개 범위를 넓혔다. 데이터 관계에서는 별도로 5개 검토를 다시 열었다. 새 endpoint·제품 정책·테이블을 추가하지 않았다.

| 재대조 사례 | 근거와 판정 |
| --- | --- |
| A 삭제 자리→보존된 정상 B 답글→C의 새 답글 | createMockResponseSource·responseVisibility·responseRows 대조. A를 직접 부모로 하는 새 작성은 거부, 정상 B를 부모로 하는 작성은 다른 권한을 만족하면 허용. 모든 조상의 deleted=false를 요구하지 않음 |
| 토론 소유자 O가 A 차단→O/일반 독자 R 조회 | O에게 A/하위가 가려짐. O의 개인 Block을 R에게 적용하지 않음. 개별 hidden은 일반 독자의 하위 표시도 제한. 쓰기의 직접 부모·소유자 조상 차단 검사는 별도 |
| open/closed/hidden 및 개별 hidden | closed/토론 hidden은 create/edit 제한, delete/react는 개별 접근/소유/응답 상태 검사. 개별 hidden 응답의 최초 삭제 금지와 완료 명령 재전송 구분 |
| 이름·소개·목록 설명 입력 | 가입 이름 내부 공백 허용·trim 후 빈값 거부. 소개 LF/TAB 허용, 기타 지정 제어 문자 거부. 40 UTF-16과 50/160/60/280 코드 포인트 구분, 설명 공백 보존 |
| @ 입력→검색→후보 선택 | 빈 q는 입력 안내, writer의 이름/핸들과 마침표·하이픈 제거 부분 일치. 현재 디렉터리 순서, stale 검색/편집 문맥 보호. 검색 서버 locale/한도는 미확정임을 유지 |
| 그 밖의 교차 기능 | 온보딩 관계 성공분/단계, 글 자동 저장/발행 종결, 목록 private·삭제·Undo·페이지, 읽기 기록 삭제와 통계, 구매/자격·외부 불명 결과, 공유/오프라인·알림 수신/읽음·Web 비API 경계는 기존 X01~X13과 후보 설명을 다시 읽고 추가 모순을 찾지 못함 |

이번 Medium 재열람은 멘션·작가 차단·구절 응답·답글·응답 삭제·목록 생성·프로필 편집 **7개 ANALYSIS의 5·8절**이다. 63개 흐름 전체의 연결은 구조 검사로 재확인했으며, 보관 캡처 전수 재검사로 계산하지 않는다. Medium에 없는 댓글 삭제/차단 세부 분기는 현재 FE와 기능 명세를 근거로 삼았다. 외부 공급자 문서를 이번 추가 검토에서 새로 조회하지 않았고 E01~E05의 기존 확인/미확인 경계를 유지했다.

**기존 FE 테스트 확인:** `npm.cmd test -- --runTestsByPath src/features/responses/ResponseModeration.test.ts src/features/responses/createResponseStore.test.ts --watch=false` 실행. Android/iOS Jest 설정에서 **4 suites·32 tests 통과**. 이는 mock/source의 권한·중복·삭제/답글 테스트이며 실제 서버 권한·동시 트랜잭션이나 에뮬레이터 실행 증거가 아니다. 삭제된 조상 아래 정상 자식의 추가 답글 사례는 source 분기 대조 근거이며 별도의 새 실행 테스트를 만들지 않았다.

**보완 후 최종 대조 완료:** 위 5개 발견 사항의 수정 문구를 FE·기능 명세·관계 초안과 다시 읽어 맞췄고, 위 사례와 116개 후보의 연결/필수 계약에서 추가 누락·모순을 발견하지 않았다. API 25개 영향 요구·관계 5개 영향 요구를 완료로 되돌렸다. 이는 확인한 API 윤곽 범위의 결과이며 미확정 상세 설계와 실제 서버 구현의 완전성을 선언하지 않는다.

<a id="fifth-review"></a>

## 사용자 요청 5차 추가 검토 — 2026-12-03

착수 HEAD `49751cb`와 앞선 미커밋 결과를 보존했다. 이번에는 각 조회의 반환 정보로 현재 FE 화면을 재현할 수 있는지, 조회와 새 변경의 권한을 불필요하게 합치지 않았는지 집중 대조했다. 전체 116개 후보의 입력·권한·성공 결과·논리 효과와 공통 G-R/G-C/G-V/G-X/G-L를 다시 읽고 요구·기능·데이터의 연결을 검사했다. API-R18~R21의 **4개 발견 묶음**을 수정했으며 새 endpoint나 제품 기능은 추가하지 않았다.

### 발견 → 검토 재개 → 보완

공개 대명사, 개인 강조, 종류별 검색, 추천 문맥을 보완하면서 API 체크리스트 13개 요구와 관계 체크리스트 6개 요구를 `[ ]`로 다시 열었다. 개인 강조는 저장 당시 제목/작가명과 원문 접근/같은 범위 재저장 설명을 DATA_MODEL에도 반영했다. 관계의 객체 수·cardinality·ERD를 변경하거나 물리 컬럼·DDL을 결정하지 않았다. T01~T09의 미확정 상세 설계는 완료 처리하지 않았다.

### 보완 후 2차 의미 대조 — 추가 발견 없음

| 재대조 사례 | 확인한 근거와 판정 |
| --- | --- |
| 프로필 Save→공개 writer→대명사 전체 제거 | ACC-003/004·DIS-009와 PublicIdentityScreen/useIdentityCatalog/Profile 원본 대조. 저장 배열 표시와 빈 배열 생략, Publication의 별도 정체성 유지 |
| 같은 검색어·다른 결과 종류→추가 페이지 | DIS-003와 SearchScreen/CatalogSearchResults/catalogSearch/DiscoveryRow 대조. Stories의 보관/발행 검색 문자열, People/Publication name/bio, Topic name, List title/description 구분. 정규화·AND·기존 순서/ID 중복 제거 보존 |
| 검색 결과가 8개 이상/0개·보관 reference 혼합·부분 실패 | 전체 수는 페이지 길이와 다르고 같은 공개/개인 필터를 사용. reference 카드의 수치 생략·미완료/실패와 0 구분. 실제 count/cursor 구현은 T05 |
| 강조 저장→작가 차단→Highlighted→원문 이동/제거 | LIB-016~018·CNT-001/002와 HighlightList/Provider/source 대조. 본인 저장 인용·제목·작가명은 유지, 원문/새 선택의 현재 접근은 별도 검사, 본인 제거 허용. Reading history의 unavailable 카드 정책을 강조에 복제하지 않음 |
| 강조 반복 저장→제거→같은 범위 새 저장→옛 제거 재전송 | 같은 범위 ID 재사용과 source의 완료 명령 fingerprint 검사를 확인. 남아 있는 강조는 기존 내용/시각 유지, 옛 제거는 새 저장을 지우지 않음. 서버 명령 영수증·세대/버전·보존은 G-C/G-V 및 T04/T08로 인계 |
| Explore·온보딩·Refine Suggestions·Following·Muted | 세 FE 화면의 필터/정렬 분기를 대조. 추천에서의 Mute/Block 및 본인 제외 조건을 문맥별로 유지. 이미 Follow한 추천 대상과 해제를 위한 Following/Muted 목록을 임의 삭제하지 않음 |
| 다른 영역으로 번지는 영향 | 계정/프로필 원본, 게스트 공개 읽기·Unlisted, 초안/발행·자산 참조, 목록 private/Undo/순서, 응답/토론/차단, 멤버십/거래·혜택/공유, 알림·Digest·통계의 후보 계약과 공통 규칙을 재대조. 인용 보존을 원문 전체 접근권·공유권으로 확대하지 않고 과거 교차 사례의 소유권/효과 경계를 유지 |

수정 문구와 위 사례를 다시 대조한 마지막 검토에서 **확인한 API 윤곽 범위의 추가 누락·모순을 발견하지 않았다.** API 영향13개·관계 영향6개를 다시 완료로 표시했다. 현재 FE에 없는 발행 후 삭제/공개 철회의 인용 처리, 실제 공급자 상품·운영값·최종 DTO/물리 DB 정책은 새로 확정하지 않았다. 기존 상세 설계 항목으로 남기며 사용자 동작 변경이 필요하면 그때 차이와 근거를 제시한다.

### 실제 근거 범위·실행 확인

- 이번 Medium 재열람은 **4개 ANALYSIS의 5·8절**: Adding pronouns, Searching Medium, Highlighting a phrase, Following an author. 검색의 다른 결과 종류·순위, 강조 삭제/원문 변경/동기화 등 보관 자료의 미수록은 FE의 확인된 분기로 보충했다. 63개 흐름의 전체 연결은 구조 검사로 확인했고 이미지 전수 재검사로 계산하지 않는다.
- 기존 테스트 명령: `npm.cmd test -- --runTestsByPath src/features/highlights/createHighlightStore.test.ts src/features/highlights/HighlightProvider.test.tsx src/features/search/catalogSearch.test.ts src/features/search/SearchScreen.test.tsx --watch=false`. Android/iOS **8 suites·44 tests 중 첫 실행 7 suites·43 tests 통과, Android 검색 debounce 1건은 5초 제한 초과**였다.
- 실패한 1건만 `npm.cmd test -- --selectProjects Android --runTestsByPath src/features/search/SearchScreen.test.tsx --testNamePattern "debounces rapid typing to the last normalized query" --watch=false`로 재실행하여 **1건 통과(1,231ms)**. timeout/코드/설정을 바꾸지 않았다. 단일 전체 실행이 모두 통과한 것으로 기록하지 않으며 간헐적 시간 초과의 원인을 확정하지 않는다.
- 테스트는 기존 mock/source/화면 동작 근거다. 원문 접근 상실 뒤 개인 인용 조회와 제거 후 같은 범위 재저장의 오래된 삭제 사례는 source 분기·자료 대조이며 별도 새 테스트를 작성하지 않았다. 실제 API·DB 동시성/영속성/외부 거래/에뮬레이터 실행은 이번에 수행하지 않았다.
- 이번 추가 검토에서 외부 공급자 공식 자료를 새로 조회하지 않았다. E01~E05의 기존 확인/미확인 범위를 유지했다.

<a id="evidence-scope"></a>

## 실제 확인 범위와 근거 수준

- 기준: `49751cb`의 REQUIREMENTS 71+9, FUNCTIONAL_SPEC 색인·13개 상세/공통 및 TRACEABILITY, DATA_MODEL과 기존 검토 결과. Backend/Common/DB의 API·소유권·transaction·Supabase·검증 규칙을 적용했다. 구현 전용 Kotlin/파이프라인 규칙은 적용 범위를 확인했으며 RSS/AI를 현재 재현에 추가하지 않았다.
- FE: 27개 영역의 타입/source/사용 지점을 후보에 연결하고 고위험 흐름의 실제 처리 코드를 대조했다. 특히 draftSource, createUserListStore, createReadingHistoryStore, createMockResponseSource/responseVisibility, createMembershipSession/types, NotificationsScreen/createNotificationStore/types, onboardingSource, SearchScreen/CatalogSearchResults, DigestPanel, ReferenceArticleFooter, profileValidation, 이미지 참조·통계 validation을 사용했다. 모든 FE 파일/테스트를 새로 실행했다고 주장하지 않는다.
- Medium: 63개 `ANALYSIS.md`의 5절 업무 규칙/상태 표와 8절 미수록 경계를 요구·기능 연결과 함께 검토했다. `ui-elements`는 PNG 참고 자산이며 이번 API 작업에서 이미지 전수 재검사를 하지 않았다. 원본의 성공 표시를 실서버 영속성/결제/OS 증거로 사용하지 않았다.
- 외부: [E01~E04](../AGENT/DESIGN/API_OUTLINE.md#providers)의 Supabase·Apple·Google 공식 경계 일부 확인. E05 공급자와 실제 설정/상품/영수증은 미확인. 예전 조사 문서의 URL 존재만으로 이번 공식 확인으로 계산하지 않았다.
- 구조: 요구80개↔후보116개/비API6경계, 원본63흐름, FE27영역, 기존 C01~C72 연결 보존. ID/route 중복·필수 항목·내부 링크/앵커·표 구조·UTF-8/줄 끝·Git 범위·기존 제품 파일 SHA-256을 검사했다. 수치와 최종 Git 검사는 아래 최종 기록을 따른다.

<a id="remaining"></a>

## 남은 작업과 다음 단계

2026-12-03 당시 API 윤곽 작성·검토는 80/80 완료로 판정했다. 현재 결과는 위 2026-12-05 재검토의 78개 적합·2개 조건부를 따른다. 당시 확인 범위의 미해결 누락/모순은 없었으며 **T01~T09 상세 설계·외부 설정 확인은 미완료**로 남긴다. 문서 검토 완료와 구현 기준 확정·운영 증거를 구분한다.

1. [API 윤곽 T01~T09](../AGENT/DESIGN/API_OUTLINE.md#handoff)에 따라 실제 provider/상품/URL·버전·보존/한도·오류·페이지 계약을 구체화한다.
2. DB 물리 키/관계/제약/인덱스/주석/보존·transaction과 API 최종 DTO/JSON/HTTP 오류/명령·페이지/호환성을 함께 작성하고 대조한다.
3. 전체 상세 설계 검토 후 기능별 구현·연동 및 X01~X13/외부 실패 시나리오를 실제 환경에서 검증한다.

이번 작성에 필요한 새 제품 결정을 추가하지 않았다. 실제 공급자 제약 때문에 권한·가격·보존/오프라인 허용·Friend Link 수신 조건이 바뀌어야 하면 현재 계약과의 차이를 제시하고 사용자 결정을 받는다. Git 커밋은 요청 전 수행하지 않는다.

<a id="final-checks"></a>

## 최종 구조·보존 검사

2026-12-03, 당시 5차 보완 후 의미 대조·변경 파일 대상으로 실행한 결과다. 이전 검토의 당시 수치와 구분한다.

| 검사 | 결과 |
| --- | --- |
| 요구 ID·작성/검토 상태 | API 80/80 작성·검토 완료(5차 영향13개 재개 후 종료), 데이터 관계 80/80 완료(이번 영향6개 재개 후 종료) |
| API 후보 구조 | 생성용 자료 대신 실제 Markdown에서 116개 ID·method/path·7개 필수 필드 검사. 중복/누락0, 축약/범위 API 참조872개 유효. 비API6·내부5 경계 유지 |
| 양방향 연결 | 요구사항=기능 명세=체크리스트 80개, 요구↔API 직접 연결302개 일치. 실제 Medium63개 ANALYSIS/FE27개 디렉터리와 매핑 일치. 기존 C01~C72 연결 보존 |
| 내부 문서 링크·형식 | 변경20개 문서의 로컬 링크3,965개 경로/앵커 검사 오류0, 표 열 수·UTF-8·후행 공백·파일 끝 검사 통과 |
| 제품·원본 보존 | 5차 착수의 1,315개 파일 중 문서6개만 변경, 나머지1,309개 SHA-256 일치. FE/medium/Web 1,151개 보존. 원래 API 작업 착수 기준 AGENT/TODO 외 추적 파일1,152개 보존. REQUIREMENTS·기능 상세/공통/역대조15개와 Mermaid5개는 HEAD 내용 유지 |
| Git 범위 | 기존 작업까지 포함한 미커밋 범위는 AGENT/TODO 문서20개(신규11·기존9). 이번 추가 검토에서는 그중6개 문서만 보완. `git diff --check` 통과, HEAD `49751cb` 유지, staged0·커밋 미수행 |
| 실행 검증 경계 | 문서 구조 검사는 작업용 Python. 기존 검색/하이라이트 Android/iOS Jest 첫 실행8 suites·44 tests 중43개 통과·1개 timeout, 해당1개 단독 재실행 통과. 새 테스트·제품 코드/설정 변경 없음. 실제 DB/API·거래·에뮬레이터/브라우저 실행은 미수행 |

5차에서 발견한 4개 묶음을 보완한 뒤 마지막 의미 대조·구조 검사에서 추가 문제가 없어 이번 추가 검토를 종료한다. 테스트 첫 실행의 시간 초과와 단독 재실행 결과는 위 기록대로 남기며 실제 서버 완성으로 확대하지 않는다. 이후 상세 설계에서 계약이 달라지면 영향을 받은 요구의 검토를 다시 연다.
