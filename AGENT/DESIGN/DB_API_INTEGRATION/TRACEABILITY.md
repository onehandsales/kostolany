# 통합 추적표

**서비스7 R01 후속 추적 — 2026-12-15:** REQ-MEM-007/010/011·멤버십 상세 §5 → 기존 MEM-002/004~009 및 공개 자격 → `MembershipRefreshWorker`/`AppleHistoryWorker` → DB-MEM-04 재조회 4열·신규 DB-MEM-10(`apple_history_scan`) → 기존 검증 거래 DB-MEM-03·구독 항목 DB-MEM-08·MEM-07 자격 세대. HTTP 경로 추가는 없다. 신규 040/V5를 포함한 현재 구조는 74테이블·854컬럼이며, 아래 기존 73/831 및 이전 추적표는 당시 원본으로 보존한다. [설계·승인·실제 검증](../../../TODO/BACKEND_MEMBERSHIP_REFRESH_RESULT.md)에 요구/규칙과 실행을 연결한다.

**서비스7 개인 관계 구현 추적 — 2026-12-07:** [COM-003~006→FE/요구/저장/제품/시험](../../../TODO/BACKEND_RELATIONSHIP_RESULT.md#relationship-implementation)과 [최종 실행](../../../TODO/BACKEND_RELATIONSHIP_RESULT.md#relationship-final-review). COM-004는 mutes/blocks/hiddenStories 전체 읽기이며 변경 API는 이메일·Mute·Block만이다. 기존 요구/API/테이블 ID·DDL/OpenAPI는 불변, 제품 API18/115와 설계 추적 완료를 구분한다. 조건부9행/6사안 유지.

**서비스7 온보딩 묶음 추적 — 2026-12-07:** [이번6개 API→제품/시험](../../../TODO/BACKEND_ONBOARDING_RESULT.md#onboarding-implementation)·[최종 실행](../../../TODO/BACKEND_ONBOARDING_RESULT.md#onboarding-final-review). 기존 API/요구/테이블 연결은 유지하고6개 API의 제한된 HTTP/일반PG 판정만 갱신했다. 실제 카탈로그·Supabase 프로젝트·FE/기기·전체115개 실행과 구분한다.

**서비스7 계정 추적 보완 — 2026-12-07:** [실제8개 API→제품 소스→시험](../../../TODO/BACKEND_ACCOUNT_RESULT.md#account-final-review). ACCOUNT에 이미 있던 ACC-002→DB-LIB-01(기본 Reading list) 및 연결 AUTH4개 요구의 누락을 양방향 보완했다. 물리 구조/전체 API 수는 그대로다. 기존 execution/데이터 시나리오 표시는 설계·과거 실행 시점이고 이번8개 HTTP 실행 범위는 위 기록을 따른다.

**서비스6 검토 — 2026-12-06:** [요구/테이블/API별 판정](../../../TODO/DB_API_STAGE6_REVIEW.md). 기존 ID/연결을 재사용하고26개 제한된 DB 데이터 시나리오와 추적을 맞췄다. 실제 HTTP·Supabase·서버 연동 및 전체 계약 확정은 별도다.

**DB 실행 추적 추가:** [fd77045 실행 검토](DATABASE_EXECUTION.md). 73테이블/831컬럼 전체 카탈로그·주석을 대조했고, 실제 데이터 시나리오는 [결과](validation/database-execution-result.json)의 26테이블 범위다. 기존23개 표기에서 빠진 topic의 정상/중복 입력·related_topic의 FK 거절·story_day_aggregate의 반쪽NULL 거절을 연결했다. 각 저장 후보의 `databaseExecution`은 카탈로그 대조와 데이터 시나리오 여부를 구분한다. API115의 실제 HTTP 실행이나 요구80 전체 사용자 흐름 완료로 승격하지 않는다. DB-CNT-08/DB-AST-01의 NULL 누락을 기존 FE/상세 계약에 맞춰 보완했다.

**6사안 보완 — 2026-12-05:** 현재 저장 구조73개·조회 구조7개·HTTP115개. 추가3개는 AUD03 음원 분할, ANA06 작성자별 영속 순번, ANA07 집계 입력 cut이다. [기술 계약](../DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)에 소유·권한·수명·조건부 범위를 기록했다. 아래 70개는 직전 통합 이력이다.

[통합 기준](../DB_API_INTEGRATION.md) · [기계 검증용 전체 관계](validation/traceability.json)

**2026-12-05 b22653b 기준 전체 재검토:** [판정·수정·잔여](../../../TODO/DB_API_STAGE5_REVIEW.md) 및 [요구별/API별/테이블별 검토 목록](validation/stage5-review-inventory.json)을 함께 읽는다. 아래80/70/115개 ID와 관계는 유지했다. API 전송·응답의 보완이 관련 문서 계약에 반영됐으며, 추적 대조를 전체 정책 확정·실제 실행 완료로 해석하지 않는다.

이 표의 연결은 원본/조회 의존성이다. 모든 연결을 하나의 JOIN 또는 독립 테이블로 구현한다는 뜻이 아니다. 상세 소유권·비HTTP 경계는 원본을 함께 읽는다. 조건부와 실제 실행 미검증은 전 항목에 별도로 적용한다.

## 요구 80개

| 요구 | 논리 관계 원본 | 테이블 | API/비HTTP | 통합 판정 |
| --- | --- | --- | --- | --- |
| REQ-AUTH-001 | AppUser↔Auth 신원·프로필; 제공자 로그인은 Auth 경계 | DB-ACC-01, DB-ACC-02, DB-ACC-03, DB-LIB-01 | API-ACC-001, API-ACC-002, N01 | 통합 추적 대조 |
| REQ-AUTH-002 | 인증 challenge는 Auth 원본; 앱 OTP 중복 테이블 없음 | DB-ACC-01, DB-ACC-02, DB-ACC-03, DB-LIB-01 | API-ACC-002, N01 | 통합 추적 대조 |
| REQ-AUTH-003 | 로그인 복귀 맥락은 세션 임시값; 원래 명령 자동 실행 없음 | DB-ACC-01, DB-ACC-02, DB-ACC-03 | API-ACC-001, N01 | 통합 추적 대조 |
| REQ-AUTH-004 | AppUser 원본 유지·세션/개인 캐시 격리 | DB-ACC-01, DB-ACC-02, DB-ACC-03, DB-LIB-01, DB-NOT-02, DB-NOT-03, DB-NOT-07, DB-NOT-08, DB-SYS-01, DB-SYS-02 | API-ACC-001, API-ACC-002, API-NOT-001, API-NOT-006, API-NOT-007, API-NOT-010, N01 | 통합 추적 대조 |
| REQ-AUTH-005 | OnboardingProgress+토픽 Follow; 독립 Interest 중복 원본 없음 | DB-ACC-01, DB-ACC-02, DB-ACC-03, DB-CAT-01, DB-CAT-03, DB-CAT-05, DB-CNT-06, DB-COM-01, DB-COM-02, DB-COM-03, DB-LIB-01, DB-SYS-01, DB-SYS-02 | API-ACC-002, API-ACC-005, API-ACC-006, API-COM-001, API-COM-002, API-DIS-004, API-DIS-008 | 통합 추적 대조 |
| REQ-AUTH-006 | 진행의 알림 선택·설치 OS 상태·DeviceRegistration 분리 | DB-ACC-01, DB-ACC-03, DB-COM-01, DB-NOT-01, DB-NOT-02, DB-NOT-08, DB-SYS-01, DB-SYS-02 | API-ACC-005, API-ACC-006, API-NOT-004, API-NOT-006, N03 | 통합 추적 대조 |
| NFR-001 | 각 객체의 소유자/수신자·typed 대상·공개/자격 |  | N01 | 통합 추적 대조 |
| NFR-002 | 서버 확정·화면 임시·설치/브라우저 데이터 분리 |  | N02 | 통합 추적 대조 |
| NFR-003 | 명령 식별·unique·version·receipt·이벤트 근거 |  |  | 통합 추적 대조 |
| NFR-004 | pending/결과 불명과 확정 데이터 분리 |  | N02 | 통합 추적 대조 |
| NFR-005 | 본문 표현 version·Asset/Reference·임시/확정/기기 파일 | DB-ACC-02, DB-AST-01, DB-AST-02, DB-AST-03, DB-AST-04, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-08, DB-COM-03, DB-LIB-01, DB-LIB-02, DB-LIB-05, DB-LIB-07, DB-SYS-01 | API-AST-002, API-AST-003, API-AST-004, API-AST-005, API-AST-006, API-AST-007, API-LIB-017, API-MED-005, N02, N05 | 통합 추적 대조 |
| NFR-006 | 설치 상태/OS 효과와 계정 데이터 분리 |  | N03, N04, N05 | 통합 추적 대조 |
| NFR-007 | 명령/이벤트의 결과·상관 식별; 민감 payload 로그 제외 |  |  | 통합 추적 대조 |
| NFR-008 | query/index·문서 호환·복구는 물리/API 설계에서 구체화 |  |  | 통합 추적 대조 |
| NFR-009 | 요구→명세→관계와 변경 영향/검토 재개 연결 |  | N06 | 통합 추적 대조 |
| REQ-DISC-001 | Story·Follow·DiscoveryPlacement·개인 제외 투영 | DB-CAT-01, DB-CAT-03, DB-CAT-05, DB-CNT-03, DB-CNT-06, DB-COM-01, DB-COM-02, DB-COM-03, DB-COM-04, DB-COM-05, DB-LIB-01, DB-LIB-02, DB-LIB-09, DB-SYS-01 | API-COM-007, API-DIS-001, API-LIB-014 | 통합 추적 대조 |
| REQ-DISC-002 | 다섯 검색 대상 원본과 SearchView; 검색어는 화면값 | DB-ACC-02, DB-CAT-01, DB-CAT-02, DB-CAT-03, DB-CAT-04, DB-CAT-05, DB-CAT-06, DB-CAT-07, DB-CNT-03, DB-CNT-06, DB-COM-01, DB-COM-02, DB-COM-03, DB-LIB-01 | API-DIS-002, API-DIS-003, API-DIS-004, N02 | 통합 추적 대조 |
| REQ-DISC-003 | Topic·RelatedTopic·Curation·공개 StoryList | DB-ACC-02, DB-CAT-01, DB-CAT-02, DB-CAT-03, DB-CAT-04, DB-CAT-05, DB-CAT-06, DB-CAT-07, DB-CNT-03, DB-CNT-04, DB-CNT-06, DB-COM-01, DB-COM-02, DB-COM-03, DB-COM-04, DB-COM-05, DB-LIB-01, DB-LIB-02 | API-DIS-002, API-DIS-004, API-DIS-005, API-DIS-006, API-DIS-007, API-DIS-008, API-DIS-009, API-DIS-010, API-DIS-013 | 통합 추적 대조 |
| REQ-DISC-004 | Follow/Mute/Block·ReadingHistory 공통 조회 | DB-ACC-02, DB-CAT-01, DB-CAT-03, DB-CAT-05, DB-CNT-03, DB-CNT-06, DB-COM-01, DB-COM-02, DB-COM-03, DB-COM-04, DB-COM-05, DB-LIB-06, DB-LIB-07, DB-LIB-08, DB-SYS-01, DB-SYS-02 | API-COM-001, API-COM-002, API-COM-004, API-COM-005, API-DIS-001, API-DIS-004, API-DIS-008, API-LIB-019, API-LIB-022 | 통합 추적 대조 |
| REQ-DISC-005 | HiddenStory와 해당 숨김 해제; 원문 삭제 아님 | DB-CAT-01, DB-CAT-03, DB-CAT-05, DB-CNT-03, DB-CNT-06, DB-COM-01, DB-COM-02, DB-COM-03, DB-COM-04, DB-COM-05, DB-LIB-04, DB-LIB-09, DB-SYS-01 | API-COM-004, API-COM-007, API-DIS-001, API-LIB-023 | 통합 추적 대조 |
| REQ-LIST-001 | StoryList/ListItem이 저장 원본·북마크는 합집합 | DB-CNT-03, DB-COM-03, DB-LIB-01, DB-LIB-02, DB-LIB-04, DB-LIB-09, DB-SYS-01, DB-SYS-02 | API-LIB-001, API-LIB-003, API-LIB-004, API-LIB-008, API-LIB-009, API-LIB-014, N02 | 통합 추적 대조 |
| REQ-LIST-002 | StoryList 종류·소유·이름/설명·삭제 효과 | DB-CNT-03, DB-COM-03, DB-COM-05, DB-LIB-01, DB-LIB-02, DB-LIB-03, DB-LIB-04, DB-SYS-01 | API-LIB-001, API-LIB-002, API-LIB-004, API-LIB-005, API-LIB-006 | 통합 추적 대조 |
| REQ-LIST-003 | ListItem의 목록별 note·순서 | DB-CNT-03, DB-COM-03, DB-LIB-01, DB-LIB-02, DB-SYS-01 | API-LIB-003, API-LIB-011, API-LIB-012, N02 | 통합 추적 대조 |
| REQ-LIST-004 | 제거 문맥 snapshot과 현재 목록의 중복 없는 복구 | DB-CNT-03, DB-COM-03, DB-LIB-01, DB-LIB-02, DB-LIB-04, DB-LIB-09, DB-SYS-01, DB-SYS-02 | API-LIB-003, API-LIB-008, API-LIB-009, API-LIB-010, API-LIB-023 | 통합 추적 대조 |
| REQ-LIST-005 | SavedList 참조·공개 철회/재공개 세대 | DB-ACC-02, DB-CAT-01, DB-CAT-05, DB-CNT-03, DB-COM-03, DB-COM-05, DB-LIB-01, DB-LIB-02, DB-LIB-03, DB-LIB-04, DB-SYS-01, DB-SYS-02 | API-DIS-011, API-LIB-002, API-LIB-003, API-LIB-006, API-LIB-007, API-LIB-013, API-LIB-015 | 통합 추적 대조 |
| REQ-LIST-006 | user/publication 소유 XOR·Discussion 대상 관리권 | DB-ACC-02, DB-CAT-01, DB-CAT-05, DB-CNT-03, DB-COM-03, DB-COM-05, DB-COM-06, DB-LIB-01, DB-LIB-02, DB-LIB-03, DB-SYS-01, DB-SYS-02 | API-COM-008, API-COM-010, API-DIS-011, API-LIB-001, API-LIB-002, API-LIB-003, API-LIB-007, API-LIB-013, API-LIB-015 | 통합 추적 대조 |
| REQ-MEDIA-001 | AudioResource·PlaybackSession·선택 표현 version | DB-AUD-01, DB-AUD-02, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08 | API-MED-001, API-MED-002, API-MED-003, API-MEM-002, N05 | 통합 추적 대조 |
| REQ-MEDIA-002 | 설치/계정/목록 DownloadManifest와 Entry·본문/파일 version | DB-AST-01, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-LIB-01, DB-LIB-02, DB-LIB-03, DB-LIB-04, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SYS-01 | API-LIB-006, API-MED-004, API-MED-005, API-MEM-002, N05 | 통합 추적 대조 |
| REQ-MEDIA-003 | 영속 기기 사본·검증된 자격 근거·접근 재조정 | DB-ACC-02, DB-AST-01, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-08, DB-LIB-01, DB-LIB-02, DB-LIB-03, DB-LIB-04, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SYS-01 | API-AST-004, API-LIB-006, API-MED-004, API-MED-005, API-MEM-002, N05 | 통합 추적 대조 |
| REQ-MEDIA-004 | InstalledAppState 실제 아이콘·Friend 자격 | DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08 | API-MEM-002, N03, N05 | 통합 추적 대조 |
| REQ-MEM-001 | 계정의 공통 EntitlementView와 진입 맥락 | DB-MEM-01, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08 | API-MEM-001, API-MEM-002 | 통합 추적 대조 |
| REQ-MEM-002 | ProductOffer와 임시 등급/주기 선택 분리 | DB-MEM-01 | API-MEM-001, N02 | 통합 추적 대조 |
| REQ-MEM-003 | ProductOffer·PurchaseOperation 검증 snapshot | DB-MEM-01, DB-MEM-02, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SYS-02 | API-MEM-001, API-MEM-003, API-MEM-004 | 통합 추적 대조 |
| REQ-MEM-004 | 구매 명령→검증 거래→Subscription; 성공/welcome은 화면 상태 | DB-MEM-01, DB-MEM-02, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SYS-02 | API-MEM-002, API-MEM-003, API-MEM-004, API-MEM-005, N02 | 통합 추적 대조 |
| REQ-MEM-005 | 실패/결과 불명 구매 명령·계정 소유·확정 거래 보존 | DB-MEM-01, DB-MEM-02, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SYS-02 | API-MEM-002, API-MEM-003, API-MEM-004, API-MEM-005 | 통합 추적 대조 |
| REQ-MEM-006 | 명령·검증 거래·구독 응답의 같은 확정 근거 | DB-MEM-01, DB-MEM-02, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SYS-02 | API-MEM-002, API-MEM-004, API-MEM-005 | 통합 추적 대조 |
| REQ-MEM-007 | 거래 unique·명령 payload 비교·역순 이벤트 수렴 | DB-MEM-01, DB-MEM-02, DB-MEM-03, DB-MEM-04, DB-MEM-05, DB-MEM-06, DB-MEM-07, DB-MEM-08, DB-MEM-09, DB-SYS-02 | API-MEM-002, API-MEM-003, API-MEM-004, API-MEM-005, API-MEM-006, API-MEM-008, API-MEM-009 | 통합 추적 대조 |
| REQ-MEM-008 | 현재 구독과 허용된 상품 변경 관계 | DB-MEM-01, DB-MEM-02, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SYS-02 | API-MEM-001, API-MEM-002, API-MEM-003, API-MEM-004 | 통합 추적 대조 |
| REQ-MEM-009 | EntitlementView; 본인 글 Friend Link 예외 | DB-AUD-01, DB-AUD-02, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-LIB-01, DB-LIB-02, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SHR-01, DB-SYS-01 | API-MED-002, API-MED-004, API-MEM-002, API-SHR-002, N05 | 통합 추적 대조 |
| REQ-MEM-010 | Subscription·VerifiedTransaction 소유·복원 매핑 | DB-MEM-01, DB-MEM-02, DB-MEM-03, DB-MEM-04, DB-MEM-05, DB-MEM-06, DB-MEM-07, DB-MEM-08, DB-MEM-09, DB-SYS-02 | API-MEM-002, API-MEM-004, API-MEM-005, API-MEM-006, API-MEM-007, API-MEM-008, API-MEM-009 | 통합 추적 대조 |
| REQ-MEM-011 | ProviderEvent와 구독 계열·효력 시각 | DB-MEM-03, DB-MEM-04, DB-MEM-05, DB-MEM-06, DB-MEM-07, DB-MEM-08, DB-MEM-09, DB-SYS-02 | API-MEM-002, API-MEM-006, API-MEM-007, API-MEM-008, API-MEM-009 | 통합 추적 대조 |
| REQ-MEM-012 | memberOnly 표시와 현재 열람; 설명만 있는 혜택은 새 테이블 없음 | DB-ACC-02, DB-AST-01, DB-CAT-01, DB-CAT-03, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-08, DB-COM-03, DB-COM-05, DB-LIB-05, DB-MEM-01, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08 | API-CNT-001, API-MEM-001, API-MEM-002, N06 | 통합 추적 대조 |
| REQ-NOTI-001 | Notification의 recipient+eventId·목적지·읽음 | DB-ACC-02, DB-CNT-03, DB-COM-03, DB-COM-06, DB-COM-07, DB-COM-08, DB-COM-09, DB-NOT-03, DB-NOT-07, DB-SYS-01 | API-COM-013, API-NOT-001, API-NOT-002, API-NOT-003 | 통합 추적 대조 |
| REQ-NOTI-002 | NotificationPreference 필드별 저장·두 빈도 분리 | DB-COM-01, DB-COM-03, DB-NOT-01, DB-NOT-04, DB-SYS-01 | API-COM-003, API-NOT-004, API-NOT-005 | 통합 추적 대조 |
| REQ-NOTI-003 | DeviceRegistration·OS 권한·DeliveryAttempt | DB-ACC-01, DB-NOT-01, DB-NOT-02, DB-NOT-04, DB-NOT-08, DB-SYS-01, DB-SYS-02 | API-NOT-004, API-NOT-006, API-NOT-007, API-NOT-010, N03 | 통합 추적 대조 |
| REQ-NOTI-004 | 개인 DigestIssue·순서 있는 DigestEntry | DB-COM-02, DB-COM-03, DB-NOT-03, DB-NOT-04, DB-NOT-05, DB-NOT-06 | API-NOT-008, API-NOT-009 | 통합 추적 대조 |
| REQ-READ-001 | Story·PublishedRevision·작성자/토픽/이미지·읽기 이력 | DB-ACC-02, DB-ANA-01, DB-ANA-02, DB-ANA-03, DB-ANA-04, DB-AST-01, DB-CAT-01, DB-CAT-03, DB-CAT-05, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-08, DB-COM-02, DB-COM-03, DB-COM-04, DB-COM-05, DB-COM-06, DB-COM-07, DB-COM-08, DB-COM-09, DB-LIB-01, DB-LIB-02, DB-LIB-05, DB-LIB-06, DB-LIB-07, DB-LIB-08, DB-SYS-01, DB-SYS-02 | API-AST-004, API-CNT-001, API-COM-008, API-COM-010, API-COM-011, API-DIS-006, API-DIS-013, API-LIB-014, API-LIB-020, API-MED-005, API-STA-003 | 통합 추적 대조 |
| REQ-READ-002 | LevelContent·ReadingPreference; 기사 선택은 임시값 | DB-ACC-01, DB-ACC-05, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-COM-03, DB-LIB-05, DB-SYS-01 | API-ACC-007, API-ACC-008, API-CNT-002, N02 | 통합 추적 대조 |
| REQ-READ-003 | Highlight의 계정·글·표현 버전·UTF-16 범위 | DB-ACC-02, DB-ACC-05, DB-AST-01, DB-CAT-01, DB-CAT-03, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-08, DB-COM-03, DB-COM-05, DB-LIB-05, DB-LIB-07, DB-SYS-01 | API-CNT-001, API-CNT-002, API-LIB-016, API-LIB-017, API-LIB-018, N02 | 통합 추적 대조 |
| REQ-READ-004 | 선택은 임시; 제출 인용은 ResponseQuote·공유 카드 별개 | DB-ACC-02, DB-ACC-05, DB-AST-01, DB-CAT-01, DB-CAT-03, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-08, DB-COM-03, DB-COM-05, DB-COM-06, DB-COM-07, DB-COM-08, DB-LIB-01, DB-LIB-05, DB-LIB-07, DB-SYS-01, DB-SYS-02 | API-CNT-001, API-CNT-002, API-COM-014, API-LIB-016, API-LIB-017, API-SHR-001, N02, N03 | 통합 추적 대조 |
| REQ-READ-005 | ReadingHistory user+story 최근 방문; 통계와 별도 | DB-CNT-03, DB-COM-03, DB-LIB-06, DB-LIB-07, DB-LIB-08, DB-SYS-01 | API-LIB-019, API-LIB-020, API-LIB-021, API-LIB-022 | 통합 추적 대조 |
| REQ-SET-001 | DisplayPreference 전체 snapshot·guest 로컬 값 | DB-ACC-01, DB-ACC-04, DB-SYS-01 | API-ACC-009, API-ACC-010 | 통합 추적 대조 |
| REQ-SET-002 | Profile/Auth 신원·수신/차단 관계; Facebook 제외 | DB-ACC-01, DB-ACC-02, DB-ACC-03, DB-AST-01, DB-CAT-01, DB-CAT-03, DB-COM-01, DB-COM-02, DB-COM-03, DB-COM-04, DB-NOT-01, DB-SYS-01 | API-ACC-001, API-ACC-003, API-ACC-004, API-COM-001, API-COM-003, API-COM-004, API-COM-006, API-NOT-004, API-NOT-005, N01 | 통합 추적 대조 |
| REQ-SET-003 | 허용 목적지 설정과 내부 안내; 별도 개인 데이터 쓰기 없음 |  | N03, N06 | 통합 추적 대조 |
| REQ-SET-004 | OS 설정/앱 알림/아이콘 목적지; 계정 초기화 명령 없음 |  | N03 | 통합 추적 대조 |
| REQ-STATS-001 | 작성자 소유·측정 주장/인정·집계/조회 투영 분리 | DB-ANA-01, DB-ANA-02, DB-ANA-03, DB-ANA-04, DB-ANA-05, DB-CNT-03, DB-SYS-02 | API-STA-001, API-STA-002, API-STA-003, N02 | 조건부(STATS) |
| REQ-STATS-002 | 전송/독자 중복·Coverage/manifest·세대·미집계 null/0 | DB-ANA-01, DB-ANA-02, DB-ANA-03, DB-ANA-04, DB-ANA-05, DB-CNT-03, DB-SYS-02 | API-STA-001, API-STA-002, API-STA-003 | 조건부(STATS) |
| REQ-SHARE-001 | ShareAddress·typed 대상·현재 공개 범위 | DB-ACC-02, DB-CAT-01, DB-CAT-03, DB-CAT-05, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-COM-01, DB-COM-03, DB-COM-07, DB-LIB-01, DB-SHR-01 | API-DIS-009, API-SHR-001, API-SHR-003, N03 | 통합 추적 대조 |
| REQ-SHARE-002 | FriendLinkGrant의 발급자·Story·자격 근거 | DB-ACC-02, DB-CAT-01, DB-CAT-03, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-COM-03, DB-COM-07, DB-LIB-01, DB-MEM-03, DB-MEM-04, DB-MEM-07, DB-MEM-08, DB-SHR-01, DB-SYS-01 | API-MEM-002, API-SHR-002, API-SHR-003 | 통합 추적 대조 |
| REQ-SHARE-003 | 현재 존재/공개·차단·소유권 재검증 | DB-ACC-02, DB-AST-01, DB-CAT-01, DB-CAT-03, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-08, DB-COM-03, DB-COM-05, DB-COM-07, DB-LIB-01, DB-LIB-05, DB-MEM-07, DB-MEM-08, DB-SHR-01, DB-SYS-01 | API-CNT-001, API-SHR-001, API-SHR-002, API-SHR-003 | 통합 추적 대조 |
| REQ-SHARE-004 | QuoteShareValue·ShareImageFile; 색상은 임시값 | DB-ACC-02, DB-AST-01, DB-CAT-01, DB-CAT-03, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-08, DB-LIB-01 | API-AST-004, API-SHR-001, N03 | 통합 추적 대조 |
| REQ-SOC-001 | Profile·공개 신원·Story/목록/관계 투영·프로필 Asset | DB-ACC-01, DB-ACC-02, DB-ACC-03, DB-AST-01, DB-AST-02, DB-AST-03, DB-AST-04, DB-CAT-01, DB-CAT-05, DB-CNT-01, DB-CNT-03, DB-CNT-04, DB-CNT-07, DB-CNT-08, DB-COM-01, DB-COM-03, DB-COM-05, DB-LIB-01, DB-SYS-01 | API-ACC-001, API-ACC-003, API-ACC-004, API-AST-002, API-AST-003, API-AST-004, API-AST-005, API-AST-006, API-AST-007, API-CNT-003, API-DIS-009, API-DIS-010, API-DIS-011, API-DIS-012, N02 | 통합 추적 대조 |
| REQ-SOC-002 | Follow typed target·작가 이메일; topic 관심사 공통 원본 | DB-ACC-02, DB-CAT-01, DB-CAT-03, DB-COM-01, DB-COM-03, DB-NOT-04, DB-SYS-01, DB-SYS-02 | API-COM-001, API-COM-002, API-COM-003, API-DIS-012 | 통합 추적 대조 |
| REQ-SOC-003 | Mute/Block 별도 개인 관계·하위 스레드 접근 투영 | DB-CAT-01, DB-CNT-03, DB-COM-02, DB-COM-03, DB-COM-04, DB-COM-07, DB-COM-10, DB-LIB-01, DB-SYS-01 | API-COM-004, API-COM-005, API-COM-006, API-COM-021 | 통합 추적 대조 |
| REQ-SOC-004 | ClapContribution 계정+대상 0..50·집계 | DB-CNT-03, DB-COM-03, DB-COM-05, DB-LIB-01, DB-SYS-01, DB-SYS-02 | API-COM-008, API-COM-009, N06 | 통합 추적 대조 |
| REQ-SOC-005 | Discussion·Response 부모/작성자·ResponseQuote·삭제 자리 | DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-COM-03, DB-COM-06, DB-COM-07, DB-COM-08, DB-COM-09, DB-LIB-01, DB-SYS-01, DB-SYS-02 | API-COM-010, API-COM-011, API-COM-012, API-COM-013, API-COM-014, API-COM-015, API-COM-016, N02 | 통합 추적 대조 |
| REQ-SOC-006 | 토론 상태·개별 숨김·소유자와 작성자 권한 구분 | DB-ACC-02, DB-AST-01, DB-CAT-01, DB-CAT-03, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-08, DB-COM-03, DB-COM-05, DB-COM-06, DB-COM-07, DB-COM-08, DB-COM-09, DB-LIB-01, DB-LIB-05, DB-SYS-01, DB-SYS-02 | API-CNT-001, API-COM-010, API-COM-011, API-COM-015, API-COM-016, API-COM-017, API-COM-018, API-COM-019, API-COM-020 | 통합 추적 대조 |
| REQ-SOC-007 | Report와 선택적 Block을 함께 확정 | DB-CNT-03, DB-COM-03, DB-COM-07, DB-COM-10, DB-LIB-01, DB-SYS-01 | API-COM-006, API-COM-021, API-COM-022, N03 | 통합 추적 대조 |
| REQ-SOC-008 | ResponseReaction 계정별 on/off; 박수와 독립 | DB-COM-03, DB-COM-06, DB-COM-07, DB-COM-08, DB-COM-09, DB-SYS-01, DB-SYS-02 | API-COM-016, API-COM-017 | 통합 추적 대조 |
| REQ-SOC-009 | Read more/답글 펼침·개수는 화면 상태; 원본 Response 유지 | DB-CNT-03, DB-COM-03, DB-COM-06, DB-COM-07, DB-COM-08, DB-COM-09, DB-LIB-01, DB-SYS-01 | API-COM-011, API-COM-012, API-COM-013, API-COM-019, N02, N06 | 통합 추적 대조 |
| REQ-WEB-001 | 기존 정적 경로/안내/더미 콘텐츠; 서버 Story 쓰기 없음 |  | N04 | 통합 추적 대조 |
| REQ-WEB-002 | 브라우저 ko/en·테마; AppUser 설정과 별개 |  | N04 | 통합 추적 대조 |
| REQ-WEB-003 | 브라우저 폼→메일/복사; 문의/삭제 신청 테이블 없음 |  | N04, N06 | 통합 추적 대조 |
| REQ-WRITE-001 | Draft 문서 payload·version·이미지/멘션 참조 | DB-AST-01, DB-CAT-02, DB-CAT-03, DB-CNT-01, DB-CNT-02, DB-CNT-07, DB-CNT-08, DB-SYS-01 | API-CNT-004, API-CNT-005, N02 | 통합 추적 대조 |
| REQ-WRITE-002 | 편집 Undo/Redo는 세션; 복원 문서는 새 version·Asset 수명 | DB-AST-01, DB-AST-02, DB-AST-03, DB-AST-04, DB-CAT-02, DB-CAT-03, DB-CNT-01, DB-CNT-02, DB-CNT-07, DB-CNT-08, DB-SYS-01 | API-AST-005, API-AST-006, API-CNT-004, API-CNT-005, N02 | 통합 추적 대조 |
| REQ-WRITE-003 | Asset·DocumentReference의 이미지/멘션 occurrence | DB-ACC-02, DB-AST-01, DB-AST-02, DB-AST-03, DB-AST-04, DB-CAT-02, DB-CAT-03, DB-CAT-05, DB-CNT-01, DB-CNT-02, DB-CNT-07, DB-CNT-08, DB-SYS-01 | API-AST-001, API-AST-002, API-AST-003, API-AST-004, API-AST-005, API-AST-006, API-AST-007, API-CNT-005, API-CNT-010, N02 | 통합 추적 대조 |
| REQ-WRITE-004 | 소유 Draft 최신 snapshot; dirty/saving은 화면 상태 | DB-AST-01, DB-AST-02, DB-AST-03, DB-AST-04, DB-CAT-02, DB-CAT-03, DB-CNT-01, DB-CNT-02, DB-CNT-07, DB-CNT-08, DB-SYS-01 | API-AST-005, API-CNT-003, API-CNT-004, API-CNT-005 | 통합 추적 대조 |
| REQ-WRITE-005 | DraftTopic·선택 Publication·unlisted 옵션 | DB-AST-01, DB-CAT-01, DB-CAT-02, DB-CAT-03, DB-CNT-01, DB-CNT-02, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-07, DB-CNT-08, DB-SYS-01, DB-SYS-02 | API-CNT-004, API-CNT-005, API-CNT-006, API-CNT-008, API-CNT-009, N02 | 통합 추적 대조 |
| REQ-WRITE-006 | PublishReceipt·Story·PublishedRevision·확정 참조 | DB-AST-01, DB-CAT-01, DB-CAT-02, DB-CAT-03, DB-CNT-01, DB-CNT-02, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-07, DB-CNT-08, DB-SYS-02 | API-CNT-006, API-CNT-007, API-CNT-009 | 통합 추적 대조 |
| REQ-WRITE-007 | Draft 종결과 receipt 보존·Story 노출 조건 | DB-ACC-02, DB-AST-01, DB-CAT-01, DB-CAT-02, DB-CAT-03, DB-CAT-05, DB-CNT-01, DB-CNT-02, DB-CNT-03, DB-CNT-04, DB-CNT-05, DB-CNT-06, DB-CNT-07, DB-CNT-08, DB-COM-03, DB-COM-05, DB-LIB-05, DB-SYS-01, DB-SYS-02 | API-CNT-001, API-CNT-005, API-CNT-006, API-CNT-007, API-DIS-010 | 통합 추적 대조 |

## 저장 구조 70개

| DB ID | app 테이블 | 컬럼 | DDL | 구조 판정 |
| --- | --- | --- | --- | --- |
| DB-ACC-01 | `app_user` | 4 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-ACC-02 | `profile` | 9 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-ACC-03 | `onboarding_progress` | 9 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-ACC-04 | `display_preference` | 9 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-ACC-05 | `reading_preference` | 5 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-ANA-01 | `story_day_aggregate` | 6 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-ANA-02 | `aggregation_coverage` | 15 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-ANA-03 | `measurement_receipt` | 13 | [020_conditional_measurement.sql](ddl/020_conditional_measurement.sql) | 조건부 구조·수집 활성화 금지 |
| DB-ANA-04 | `recognized_measurement` | 10 | [020_conditional_measurement.sql](ddl/020_conditional_measurement.sql) | 조건부 구조·수집 활성화 금지 |
| DB-ANA-05 | `aggregation_story` | 6 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-AST-01 | `asset` | 26 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-AST-02 | `asset_preparation` | 45 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-AST-03 | `asset_hold` | 11 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-AST-04 | `asset_hold_item` | 4 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-AUD-01 | `audio_preparation` | 19 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-AUD-02 | `audio_resource` | 24 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CAT-01 | `publication` | 13 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CAT-02 | `publication_write_access` | 6 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CAT-03 | `topic` | 10 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CAT-04 | `related_topic` | 3 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CAT-05 | `discovery_placement` | 18 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CAT-06 | `curation` | 8 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CAT-07 | `topic_curation` | 3 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CNT-01 | `draft` | 11 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CNT-02 | `draft_topic` | 3 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CNT-03 | `story` | 9 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CNT-04 | `published_revision` | 12 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CNT-05 | `level_content` | 6 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CNT-06 | `story_topic` | 3 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CNT-07 | `publish_receipt` | 11 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-CNT-08 | `document_reference` | 9 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-01 | `follow` | 11 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-02 | `mute` | 8 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-03 | `block` | 5 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-04 | `hidden_story` | 7 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-05 | `clap_contribution` | 7 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-06 | `discussion` | 9 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-07 | `response` | 12 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-08 | `response_quote` | 7 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-09 | `response_reaction` | 4 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-COM-10 | `report` | 15 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-01 | `story_list` | 16 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-02 | `list_item` | 8 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-03 | `saved_list` | 7 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-04 | `list_item_removal` | 16 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-05 | `highlight` | 12 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-06 | `reading_history` | 6 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-07 | `library_user_state` | 4 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-08 | `history_story_boundary` | 4 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-LIB-09 | `library_undo_scope` | 7 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-01 | `product_offer` | 15 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-02 | `purchase_operation` | 24 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-03 | `verified_transaction` | 21 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-04 | `subscription` | 22 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-05 | `provider_event` | 22 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-06 | `membership_reconciliation` | 9 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-07 | `membership_account` | 15 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-08 | `subscription_item` | 12 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-MEM-09 | `membership_reconciliation_item` | 16 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-NOT-01 | `notification_preference` | 6 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-NOT-02 | `device_registration` | 17 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-NOT-03 | `notification` | 17 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-NOT-04 | `delivery_attempt` | 25 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-NOT-05 | `digest_issue` | 7 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-NOT-06 | `digest_entry` | 3 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-NOT-07 | `notification_account_state` | 3 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-NOT-08 | `device_binding_challenge` | 12 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-SHR-01 | `friend_link_grant` | 11 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-SYS-01 | `command_receipt` | 9 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |
| DB-SYS-02 | `outbox_event` | 18 | [010_confirmed_structure.sql](ddl/010_confirmed_structure.sql) | 구조 통합·실행 미검증 |

## HTTP 115개

| API ID | method/path | 요구 | 판정 |
| --- | --- | --- | --- |
| API-ACC-001 | `GET /v1/me` | REQ-AUTH-001, REQ-AUTH-003, REQ-AUTH-004, REQ-SET-002, REQ-SOC-001 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE 미검증 |
| API-ACC-002 | `PUT /v1/me/bootstrap` | REQ-AUTH-001, REQ-AUTH-002, REQ-AUTH-004, REQ-AUTH-005 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE 미검증 |
| API-ACC-003 | `GET /v1/me/profile` | REQ-SET-002, REQ-SOC-001 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE 미검증 |
| API-ACC-004 | `PUT /v1/me/profile` | REQ-SET-002, REQ-SOC-001 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE 미검증 |
| API-ACC-005 | `GET /v1/me/onboarding` | REQ-AUTH-005, REQ-AUTH-006 | 서비스7 제품 HTTP/일반PG 확인·실제 카탈로그/FE/기기 미검증 |
| API-ACC-006 | `POST /v1/me/onboarding/transitions` | REQ-AUTH-005, REQ-AUTH-006 | 서비스7 제품 HTTP/일반PG 확인·실제 카탈로그/FE/기기 미검증 |
| API-ACC-007 | `GET /v1/me/preferences/reading` | REQ-READ-002 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE 미검증 |
| API-ACC-008 | `PUT /v1/me/preferences/reading` | REQ-READ-002 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE 미검증 |
| API-ACC-009 | `GET /v1/me/preferences/display` | REQ-SET-001 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE 미검증 |
| API-ACC-010 | `PUT /v1/me/preferences/display` | REQ-SET-001 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE 미검증 |
| API-AST-001 | `GET /v1/assets/image-candidates` | REQ-WRITE-003 | 구조 통합·실행 미검증 |
| API-AST-002 | `POST /v1/me/asset-preparations` | NFR-005, REQ-SOC-001, REQ-WRITE-003 | 구조 통합·실행 미검증 |
| API-AST-003 | `POST /v1/me/asset-preparations/{preparationId}/confirmation` | NFR-005, REQ-SOC-001, REQ-WRITE-003 | 구조 통합·실행 미검증 |
| API-AST-004 | `GET /v1/assets/{assetId}/access` | NFR-005, REQ-MEDIA-003, REQ-READ-001, REQ-SHARE-004, REQ-SOC-001, REQ-WRITE-003 | 구조 통합·실행 미검증 |
| API-AST-005 | `PUT /v1/me/asset-holds/{holdId}` | NFR-005, REQ-SOC-001, REQ-WRITE-002, REQ-WRITE-003, REQ-WRITE-004 | 구조 통합·실행 미검증 |
| API-AST-006 | `DELETE /v1/me/asset-holds/{holdId}` | NFR-005, REQ-SOC-001, REQ-WRITE-002, REQ-WRITE-003 | 구조 통합·실행 미검증 |
| API-AST-007 | `GET /v1/me/asset-preparations/{preparationId}` | NFR-005, REQ-SOC-001, REQ-WRITE-003 | 구조 통합·실행 미검증 |
| API-CNT-001 | `GET /v1/stories/{storyId}` | REQ-MEM-012, REQ-READ-001, REQ-READ-003, REQ-READ-004, REQ-SHARE-003, REQ-SOC-006, REQ-WRITE-007 | 구조 통합·실행 미검증 |
| API-CNT-002 | `GET /v1/stories/{storyId}/explanations/{level}` | REQ-READ-002, REQ-READ-003, REQ-READ-004 | 구조 통합·실행 미검증 |
| API-CNT-003 | `GET /v1/me/drafts` | REQ-SOC-001, REQ-WRITE-004 | 구조 통합·실행 미검증 |
| API-CNT-004 | `GET /v1/me/drafts/{draftId}` | REQ-WRITE-001, REQ-WRITE-002, REQ-WRITE-004, REQ-WRITE-005 | 구조 통합·실행 미검증 |
| API-CNT-005 | `PUT /v1/me/drafts/{draftId}` | REQ-WRITE-001, REQ-WRITE-002, REQ-WRITE-003, REQ-WRITE-004, REQ-WRITE-005, REQ-WRITE-007 | 구조 통합·실행 미검증 |
| API-CNT-006 | `POST /v1/me/drafts/{draftId}/publications` | REQ-WRITE-005, REQ-WRITE-006, REQ-WRITE-007 | 구조 통합·실행 미검증 |
| API-CNT-007 | `GET /v1/me/drafts/{draftId}/publications/{operationId}` | REQ-WRITE-006, REQ-WRITE-007 | 구조 통합·실행 미검증 |
| API-CNT-008 | `GET /v1/publishing/topics` | REQ-WRITE-005 | 구조 통합·실행 미검증 |
| API-CNT-009 | `GET /v1/me/publishing/publications` | REQ-WRITE-005, REQ-WRITE-006 | 구조 통합·실행 미검증 |
| API-CNT-010 | `GET /v1/mention-candidates` | REQ-WRITE-003 | 구조 통합·실행 미검증 |
| API-COM-001 | `GET /v1/me/follows` | REQ-AUTH-005, REQ-DISC-004, REQ-SET-002, REQ-SOC-002 | 서비스7 제품 HTTP/일반PG 확인·실제 카탈로그/FE/기기 미검증 |
| API-COM-002 | `PUT /v1/me/follows/{kind}/{targetId}` | REQ-AUTH-005, REQ-DISC-004, REQ-SOC-002 | 서비스7 제품 HTTP/일반PG 확인·실제 카탈로그/FE/기기 미검증 |
| API-COM-003 | `PUT /v1/me/writer-email-subscriptions/{writerId}` | REQ-NOTI-002, REQ-SET-002, REQ-SOC-002 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE/기기 미검증 |
| API-COM-004 | `GET /v1/me/moderation-preferences` | REQ-DISC-004, REQ-DISC-005, REQ-SET-002, REQ-SOC-003 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE/기기 미검증 |
| API-COM-005 | `PUT /v1/me/mutes/{kind}/{targetId}` | REQ-DISC-004, REQ-SOC-003 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE/기기 미검증 |
| API-COM-006 | `PUT /v1/me/blocks/{writerId}` | REQ-SET-002, REQ-SOC-003, REQ-SOC-007 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE/기기 미검증 |
| API-COM-007 | `PUT /v1/me/hidden-stories/{storyId}` | REQ-DISC-001, REQ-DISC-005 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE/기기 미검증 |
| API-COM-008 | `GET /v1/reaction-targets/{kind}/{targetId}/claps` | REQ-LIST-006, REQ-READ-001, REQ-SOC-004 | 구조 통합·실행 미검증 |
| API-COM-009 | `POST /v1/reaction-targets/{kind}/{targetId}/clap-commands` | REQ-SOC-004 | 구조 통합·실행 미검증 |
| API-COM-010 | `GET /v1/discussions/{kind}/{targetId}` | REQ-LIST-006, REQ-READ-001, REQ-SOC-005, REQ-SOC-006 | 구조 통합·실행 미검증 |
| API-COM-011 | `GET /v1/discussions/{kind}/{targetId}/responses` | REQ-READ-001, REQ-SOC-005, REQ-SOC-006, REQ-SOC-009 | 구조 통합·실행 미검증 |
| API-COM-012 | `GET /v1/responses/{responseId}/replies` | REQ-SOC-005, REQ-SOC-009 | 구조 통합·실행 미검증 |
| API-COM-013 | `GET /v1/responses/{responseId}` | REQ-NOTI-001, REQ-SOC-005, REQ-SOC-009 | 구조 통합·실행 미검증 |
| API-COM-014 | `POST /v1/discussions/{kind}/{targetId}/responses` | REQ-READ-004, REQ-SOC-005 | 구조 통합·실행 미검증 |
| API-COM-015 | `PATCH /v1/responses/{responseId}` | REQ-SOC-005, REQ-SOC-006 | 구조 통합·실행 미검증 |
| API-COM-016 | `DELETE /v1/responses/{responseId}` | REQ-SOC-005, REQ-SOC-006, REQ-SOC-008 | 구조 통합·실행 미검증 |
| API-COM-017 | `PUT /v1/responses/{responseId}/my-reaction` | REQ-SOC-006, REQ-SOC-008 | 구조 통합·실행 미검증 |
| API-COM-018 | `PUT /v1/discussions/{kind}/{targetId}/state` | REQ-SOC-006 | 구조 통합·실행 미검증 |
| API-COM-019 | `PUT /v1/responses/{responseId}/visibility` | REQ-SOC-006, REQ-SOC-009 | 구조 통합·실행 미검증 |
| API-COM-020 | `GET /v1/discussions/{kind}/{targetId}/hidden-responses` | REQ-SOC-006 | 구조 통합·실행 미검증 |
| API-COM-021 | `POST /v1/me/reports` | REQ-SOC-003, REQ-SOC-007 | 구조 통합·실행 미검증 |
| API-COM-022 | `GET /v1/me/report-operations/{operationId}` | REQ-SOC-007 | 구조 통합·실행 미검증 |
| API-DIS-001 | `GET /v1/feed` | REQ-DISC-001, REQ-DISC-004, REQ-DISC-005 | 구조 통합·실행 미검증 |
| API-DIS-002 | `GET /v1/explore` | REQ-DISC-002, REQ-DISC-003 | 구조 통합·실행 미검증 |
| API-DIS-003 | `GET /v1/search` | REQ-DISC-002 | 구조 통합·실행 미검증 |
| API-DIS-004 | `GET /v1/topics` | REQ-AUTH-005, REQ-DISC-002, REQ-DISC-003, REQ-DISC-004 | 서비스7 제품 HTTP/일반PG 확인·실제 카탈로그/FE/기기 미검증 |
| API-DIS-005 | `GET /v1/topics/{topicId}` | REQ-DISC-003 | 구조 통합·실행 미검증 |
| API-DIS-006 | `GET /v1/topics/{topicId}/stories` | REQ-DISC-003, REQ-READ-001 | 구조 통합·실행 미검증 |
| API-DIS-007 | `GET /v1/curations/{curationId}` | REQ-DISC-003 | 구조 통합·실행 미검증 |
| API-DIS-008 | `GET /v1/recommendations` | REQ-AUTH-005, REQ-DISC-003, REQ-DISC-004 | 서비스7 제품 HTTP/일반PG 확인·실제 카탈로그/FE/기기 미검증 |
| API-DIS-009 | `GET /v1/identities/{kind}/{identityId}` | REQ-DISC-003, REQ-SHARE-001, REQ-SOC-001 | 구조 통합·실행 미검증 |
| API-DIS-010 | `GET /v1/identities/{kind}/{identityId}/stories` | REQ-DISC-003, REQ-SOC-001, REQ-WRITE-007 | 구조 통합·실행 미검증 |
| API-DIS-011 | `GET /v1/identities/{kind}/{identityId}/lists` | REQ-LIST-005, REQ-LIST-006, REQ-SOC-001 | 구조 통합·실행 미검증 |
| API-DIS-012 | `GET /v1/identities/{kind}/{identityId}/relationships` | REQ-SOC-001, REQ-SOC-002 | 구조 통합·실행 미검증 |
| API-DIS-013 | `GET /v1/stories/{storyId}/related-stories` | REQ-DISC-003, REQ-READ-001 | 구조 통합·실행 미검증 |
| API-LIB-001 | `GET /v1/me/lists` | REQ-LIST-001, REQ-LIST-002, REQ-LIST-006 | 구조 통합·실행 미검증 |
| API-LIB-002 | `GET /v1/lists/{listId}` | REQ-LIST-002, REQ-LIST-005, REQ-LIST-006 | 구조 통합·실행 미검증 |
| API-LIB-003 | `GET /v1/lists/{listId}/items` | REQ-LIST-001, REQ-LIST-003, REQ-LIST-004, REQ-LIST-005, REQ-LIST-006 | 구조 통합·실행 미검증 |
| API-LIB-004 | `POST /v1/me/lists` | REQ-LIST-001, REQ-LIST-002 | 구조 통합·실행 미검증 |
| API-LIB-005 | `PATCH /v1/lists/{listId}` | REQ-LIST-002 | 구조 통합·실행 미검증 |
| API-LIB-006 | `DELETE /v1/lists/{listId}` | REQ-LIST-002, REQ-LIST-005, REQ-MEDIA-002, REQ-MEDIA-003 | 구조 통합·실행 미검증 |
| API-LIB-007 | `PUT /v1/lists/{listId}/visibility` | REQ-LIST-005, REQ-LIST-006 | 구조 통합·실행 미검증 |
| API-LIB-008 | `PUT /v1/lists/{listId}/items/{storyId}` | REQ-LIST-001, REQ-LIST-004 | 구조 통합·실행 미검증 |
| API-LIB-009 | `DELETE /v1/lists/{listId}/items/{storyId}` | REQ-LIST-001, REQ-LIST-004 | 구조 통합·실행 미검증 |
| API-LIB-010 | `POST /v1/lists/{listId}/item-restorations` | REQ-LIST-004 | 구조 통합·실행 미검증 |
| API-LIB-011 | `PUT /v1/lists/{listId}/items/{storyId}/note` | REQ-LIST-003 | 구조 통합·실행 미검증 |
| API-LIB-012 | `PUT /v1/lists/{listId}/item-order` | REQ-LIST-003 | 구조 통합·실행 미검증 |
| API-LIB-013 | `GET /v1/me/saved-lists` | REQ-LIST-005, REQ-LIST-006 | 구조 통합·실행 미검증 |
| API-LIB-014 | `POST /v1/me/story-memberships/query` | REQ-DISC-001, REQ-LIST-001, REQ-READ-001 | 구조 통합·실행 미검증 |
| API-LIB-015 | `PUT /v1/me/saved-lists/{listId}` | REQ-LIST-005, REQ-LIST-006 | 구조 통합·실행 미검증 |
| API-LIB-016 | `GET /v1/me/highlights` | REQ-READ-003, REQ-READ-004 | 구조 통합·실행 미검증 |
| API-LIB-017 | `POST /v1/me/highlights` | NFR-005, REQ-READ-003, REQ-READ-004 | 구조 통합·실행 미검증 |
| API-LIB-018 | `DELETE /v1/me/highlights/{highlightId}` | REQ-READ-003 | 구조 통합·실행 미검증 |
| API-LIB-019 | `GET /v1/me/reading-history` | REQ-DISC-004, REQ-READ-005 | 구조 통합·실행 미검증 |
| API-LIB-020 | `POST /v1/me/reading-visits` | REQ-READ-001, REQ-READ-005 | 구조 통합·실행 미검증 |
| API-LIB-021 | `DELETE /v1/me/reading-history/{storyId}` | REQ-READ-005 | 구조 통합·실행 미검증 |
| API-LIB-022 | `POST /v1/me/reading-history/clear` | REQ-DISC-004, REQ-READ-005 | 구조 통합·실행 미검증 |
| API-LIB-023 | `PUT /v1/me/library-scopes/{scopeId}` | REQ-DISC-005, REQ-LIST-004 | 서비스7 제품 HTTP/일반PG 확인·실제 공급자/FE/기기 미검증 |
| API-MED-001 | `GET /v1/audio/voices` | REQ-MEDIA-001 | 구조 통합·실행 미검증 |
| API-MED-002 | `POST /v1/me/audio-preparations` | REQ-MEDIA-001, REQ-MEM-009 | 구조 통합·실행 미검증 |
| API-MED-003 | `GET /v1/me/audio-preparations/{preparationId}` | REQ-MEDIA-001 | 구조 통합·실행 미검증 |
| API-MED-004 | `GET /v1/me/lists/{listId}/download-manifest` | REQ-MEDIA-002, REQ-MEDIA-003, REQ-MEM-009 | 구조 통합·실행 미검증 |
| API-MED-005 | `GET /v1/me/lists/{listId}/download-stories/{storyId}` | NFR-005, REQ-MEDIA-002, REQ-MEDIA-003, REQ-READ-001 | 구조 통합·실행 미검증 |
| API-MEM-001 | `GET /v1/membership/offers` | REQ-MEM-001, REQ-MEM-002, REQ-MEM-003, REQ-MEM-008, REQ-MEM-012 | 구조 통합·실행 미검증 |
| API-MEM-002 | `GET /v1/me/membership` | REQ-MEDIA-001, REQ-MEDIA-002, REQ-MEDIA-003, REQ-MEDIA-004, REQ-MEM-001, REQ-MEM-004, REQ-MEM-005, REQ-MEM-006, REQ-MEM-007, REQ-MEM-008, REQ-MEM-009, REQ-MEM-010, REQ-MEM-011, REQ-MEM-012, REQ-SHARE-002 | 구조 통합·실행 미검증 |
| API-MEM-003 | `POST /v1/me/purchase-operations` | REQ-MEM-003, REQ-MEM-004, REQ-MEM-005, REQ-MEM-007, REQ-MEM-008 | 구조 통합·실행 미검증 |
| API-MEM-004 | `POST /v1/me/purchase-operations/{purchaseOperationId}/verification` | REQ-MEM-003, REQ-MEM-004, REQ-MEM-005, REQ-MEM-006, REQ-MEM-007, REQ-MEM-008, REQ-MEM-010 | 구조 통합·실행 미검증 |
| API-MEM-005 | `GET /v1/me/purchase-operations/{purchaseOperationId}` | REQ-MEM-004, REQ-MEM-005, REQ-MEM-006, REQ-MEM-007, REQ-MEM-010 | 구조 통합·실행 미검증 |
| API-MEM-006 | `POST /v1/me/membership-reconciliations` | REQ-MEM-007, REQ-MEM-010, REQ-MEM-011 | 구조 통합·실행 미검증 |
| API-MEM-007 | `GET /v1/me/membership-reconciliations/{reconciliationId}` | REQ-MEM-010, REQ-MEM-011 | 구조 통합·실행 미검증 |
| API-MEM-008 | `POST /v1/provider-events/apple/subscriptions` | REQ-MEM-007, REQ-MEM-010, REQ-MEM-011 | 구조 통합·실행 미검증 |
| API-MEM-009 | `POST /v1/provider-events/google/subscriptions` | REQ-MEM-007, REQ-MEM-010, REQ-MEM-011 | 구조 통합·실행 미검증 |
| API-NOT-001 | `GET /v1/me/notifications` | REQ-AUTH-004, REQ-NOTI-001 | 구조 통합·실행 미검증 |
| API-NOT-002 | `GET /v1/me/notifications/{notificationId}/destination` | REQ-NOTI-001 | 구조 통합·실행 미검증 |
| API-NOT-003 | `PUT /v1/me/notifications/{notificationId}/read` | REQ-NOTI-001 | 구조 통합·실행 미검증 |
| API-NOT-004 | `GET /v1/me/notification-preferences` | REQ-AUTH-006, REQ-NOTI-002, REQ-NOTI-003, REQ-SET-002 | 구조 통합·실행 미검증 |
| API-NOT-005 | `PUT /v1/me/notification-preferences/{field}` | REQ-NOTI-002, REQ-SET-002 | 구조 통합·실행 미검증 |
| API-NOT-006 | `PUT /v1/me/device-registrations/{installationId}` | REQ-AUTH-004, REQ-AUTH-006, REQ-NOTI-003 | 구조 통합·실행 미검증 |
| API-NOT-007 | `DELETE /v1/me/device-registrations/{installationId}` | REQ-AUTH-004, REQ-NOTI-003 | 구조 통합·실행 미검증 |
| API-NOT-008 | `GET /v1/me/digest-issues` | REQ-NOTI-004 | 구조 통합·실행 미검증 |
| API-NOT-009 | `GET /v1/me/digest-issues/{issueId}` | REQ-NOTI-004 | 구조 통합·실행 미검증 |
| API-NOT-010 | `GET /v1/me/device-registrations/{installationId}` | REQ-AUTH-004, REQ-NOTI-003 | 구조 통합·실행 미검증 |
| API-SHR-001 | `POST /v1/share-addresses/query` | REQ-READ-004, REQ-SHARE-001, REQ-SHARE-003, REQ-SHARE-004 | 구조 통합·실행 미검증 |
| API-SHR-002 | `POST /v1/stories/{storyId}/friend-links` | REQ-MEM-009, REQ-SHARE-002, REQ-SHARE-003 | 구조 통합·실행 미검증 |
| API-SHR-003 | `POST /v1/share-links/resolve` | REQ-SHARE-001, REQ-SHARE-002, REQ-SHARE-003 | 구조 통합·실행 미검증 |
| API-STA-001 | `GET /v1/me/story-stats/monthly` | REQ-STATS-001, REQ-STATS-002 | 조건부·실행 미검증 |
| API-STA-002 | `GET /v1/me/story-stats/lifetime` | REQ-STATS-001, REQ-STATS-002 | 조건부·실행 미검증 |
| API-STA-003 | `POST /v1/measurement-events` | REQ-READ-001, REQ-STATS-001, REQ-STATS-002 | 조건부·실행 미검증 |

## 조회·서버 외 경계

QRY-01~07은 원본에서 계산하는 조회 구조이며 SQL view를 생성하지 않았다. Auth와 계정 세션(N01), 기기 권한·파일·재생·아이콘·공유·화면 상태(N02~06), 내부 처리(INT-01~05)는 [기존 경계](../API_OUTLINE/BOUNDARIES.md)를 유지한다. 각 요구의 API가 없거나 저장이 필요 없는 이유는 해당 경계와 논리 관계 체크리스트에서 추적한다.

## 6사안 내부 구조 추가 추적

| 구조 | 근거·원본 책임 | 연결 |
| --- | --- | --- |
| DB-AUD-03 audio_segment | 긴 본문 전체 재생·불명 합성 결과 복구. media 소유, 원본 revision에서 파생 | MEDIA-001·MEM-009·NFR-005/007 → MED-002/003 → AUD02/03 |
| DB-ANA-06 measurement_author_state | purge 뒤에도 입력/인정/보고서 순번을 재사용하지 않음. analytics 소유 | STATS-001/002·NFR-003/007 → STA-001~003 → ANA03/04/06 |
| DB-ANA-07 measurement_intake_cut | 인정 사실과 접수/수집 완료를 구별. analytics 소유 | STATS-001/002·NFR-003/007 → STA-001~003 → ANA02/03/06/07 |

새 화면·공급자 API·SQL view는 추가하지 않는다. 물리 구조의 자세한 제약/컬럼은 각 영역 DATABASE 문서와 통합 DDL, 기계 추적은 validation/traceability.json을 따른다.

서비스7 다섯 번째 묶음의 [LIB-023·COM-007 제품 구현 근거](../../../TODO/BACKEND_HIDDEN_STORY_RESULT.md)를 연결한다. COM-003~006은 기존 네 번째 묶음 실행 상태 누락을 정정했으며 새 구현 집계에 넣지 않는다. 원본73테이블/831컬럼/115API·조건부9행/6사안은 불변이다.
