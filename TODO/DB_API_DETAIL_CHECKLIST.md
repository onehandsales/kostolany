# DB·API 영역별 상세 설계 작성·검토 체크리스트

**서비스7 계정 실행 근거 — 2026-12-07:** [ACC-001/002/003/004/007/008/009/010 구현](BACKEND_ACCOUNT_RESULT.md#account-final-review). 정규화 후 길이·DB-SYS-01 물리명·bootstrap 기본 목록 직접 의존을 보완하고 실제 HTTP/일반PG로 검증했다. 이8개 범위 실행은 설계135/135·계약126/135·조건부9행/6사안을 변경하지 않으며 영역1 전체·실제 공급자 완료도 아니다.

**fd77045 실행 후속:** [통합 DDL 실제 검증](../AGENT/DESIGN/DB_API_INTEGRATION/DATABASE_EXECUTION.md). 일반 PostgreSQL의 명시된 검증 범위를 통과하고 DB-CNT-08/DB-AST-01의 상태별 NULL 제약을 보완했다. 상세 작성135/135·계약 검토126/135·조건부9행/6사안은 유지한다. Supabase/서버/공급자 실행 완료 판정은 아니다.

<a id="stage5-full-review-20261205"></a>

## 서비스5 전체 재검토 — b22653b 기준

현재 판정은 [전체 검토 기록](DB_API_STAGE5_REVIEW.md)이다. 공통 기준·영역1~5·통합 명세를 FE/보관 medium·최신1~4단계 입력과 양방향 대조했다. 아래 이전 진척표는 당시 집계 이력이며, 이번에는 완료 표시와 독립적으로 계약과 원본 근거를 확인했다.

| 범위 | 발견·재개방 → 보완·재검토 | 최종 문서 판정 |
| --- | --- | --- |
| 공통 | 현재 저장/HTTP 집계 혼재, DDL 검사기의 원문 타입/NULL 독립 검증 부족 → S5-R05/06 수정·재검사 | 요구 연결80/80, 실행 미완료 |
| 영역1 | AUTH005/006·SOC001·SET001·READ002의 OpenAPI 상태/버전 제한 재개방 → S5-R03 및 공개 표시 연결 재대조 | 작성12·검토12 |
| 영역2 | 본문/발행/파일·영역 간 참조와 통합DDL/API 대조; CA-F17 독립 잔여 유지 | 작성17·검토16·조건부1 |
| 영역3 | 개인 API21곳 권한 문구, DELETE5개, 목록 소속·Follow·삭제 댓글·공개 회원/사진 응답 재개방 → S5-R01/02/04 수정·현재 권한/삭제/Undo·정상/부정 예시 재검토 | 작성62·검토62 |
| 영역4 | MM-F18 공개 회원 port의 통합 제약 재개방 → Free/Member/Friend·Publication·NULL 이력 재검토. 나머지 상품/미디어·사본 계약 대조 | 작성20·검토17·조건부3 |
| 영역5 | NS-F09 NOT007 전송 재개방 → 설치 proof·세대/재시도 보존 확인. NS-F12/17/20/21/22 공개 근거와 기술/공급자/실행 한계 재검토 | 작성24·검토19·조건부5 |
| 내부 순서6 | 전체115operation·256schema·279예시·70표/789컬럼·추적 연결 재검토. 새 정상27/반례36·헤더59사례와 DDL 부정10건 검사 | 작성·정적 대조 수행, 전체 확정/실행 미완료 |

기능표의 최종 체크는 **작성135/135·문서 계약 검토126/135·조건부9행/6사안**으로 유지한다. 조건부를 문서 작성만으로 닫지 않았으며, 0조건부인 영역도 Auth/DB/기기/공급자 실행 검증은 별도다. 개별 요구80·저장70·API115와 원본 근거/영향 연결은 [검토 목록](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage5-review-inventory.json)에 있다. 새로운 제품 기능·정책·실행 성공을 추가하지 않았다.

<a id="stage5-status-20261205"></a>

## 통합 추가 검토 후 서비스 5단계 진척 집계 — 2026-12-05

이번 집계는 아래 기능표의 작성/검토 체크와 조건부 연결을 다시 읽은 결과다. 영역1~5의 모든 기능을 새로 전수 재검토했다는 판정이 아니다. [통합본 추가 검토](DB_API_INTEGRATION_CHECKLIST.md#recheck-20261205)에서 발견된 제약/응답/검사기 결함은 수정했고, 기존 영역별 완료 체크와 독립 실행 잔여는 유지한다.

| 내부 순서 | 작성 | 기존 계약 대조 판정 | 남은 범위 |
| --- | --- | --- | --- |
| 선행 공통 기준·전체 구성 | 요구80개 연결 | 공통 기준의 작성/대조 기록80/80 | 전체 계약 확정·실제 환경 판정과 다름. T/P/E 잔여 유지 |
| 영역1 계정·프로필·온보딩·설정 | 12/12 | 12/12 | 실제 Auth/SDK·기기·관계/파일 연동. Facebook/P01은 N/A |
| 영역2 콘텐츠·카탈로그·파일 | 17/17 | 16/17·조건부1행 | CA-F17→CA-P03, 공급자·파일/외부 효과·실행 검증 |
| 영역3 목록·소통·탐색·공유 | 62/62 | 62/62 | 실제 권한·동시성·기기·성능/실패 복구 검증 |
| 영역4 결제·구독·혜택·미디어 | 20/20 | 17/20·조건부3행 | MM-F08/13/15→MM-U01/MM-P01/CA-P03, 실제 스토어·음성·파일 검증 |
| 영역5 알림·발송·통계 | 24/24 | 19/24·조건부5행 | NS-F12/17/20/21/22→NS-U01/02/03, 실제 수집·집계·발송·기기 검증 |
| 내부 순서6 통합 작성·대조 | 요구80·테이블70·HTTP115 | 작성·정적 대조 및 추가 검토 수행 | 조건부 해소·PG 파싱/적용/제약·경합·실행 미완료 |

영역 기능표의 합계는 작성135/135·기존 계약 대조126/135·조건부9행이다. 이것은 영역별 검토 행의 합이며 고유 요구80개와 다른 단위다. CA-F17/MM-F15는 같은 CA-P03이므로 조건부는 실제6사안으로 관리한다. [집계 자료](../AGENT/DESIGN/DB_API_INTEGRATION/validation/stage5-status.json)와 [남은 사안](DB_API_INTEGRATION_CHECKLIST.md#remaining)을 따른다. 다음의 전체 검토는 공통 기준 → 영역 간 연결과 조건부 → 격리 실행 준비/검증을 대상으로 하며 문서 체크만으로 계약을 동결하지 않는다.

**내부 순서6 통합 — 2026-12-05:** [통합 검토 기록](DB_API_INTEGRATION_CHECKLIST.md)에 요구80·테이블70·컬럼789·HTTP115개의 작성·정적 대조 결과를 기록했다. 영역2의 CA-F17, 영역4의 MM-F08/13/15, 영역5의 NS-F12/17/20/21/22는 9행/6사안으로 유지한다. NS-F20/21의 과거 “공식 정의 미채택”은 최신 5초/30초·사용자/일 기준으로 좁혔으며 실제 식별·누적·집계 완료는 미확정이다. 통합본 작성이 기존 영역의 독립 잔여나 실제 실행을 완료시키지 않는다. 아래 영역별 최초 입력/다음 통합 준비 표현은 당시 이력이다.

<a id="notifications-stats-progress"></a>

## 영역5 알림·발송·통계 — FE/보관 medium 재검증·보완 / 조건부5행 유지(2026-12-05)

최초 작성 입력은 HEAD `6058a43`이며 당시 미커밋 기록은 아래 NS-R1~R4 이력이다. **이번 재검증 입력은 HEAD `b930ef7`, 시작 작업 트리 깨끗함**이다. 앞선 대화에서 설명한 DELIVERY/DATABASE 확장 내용은 현재 파일/diff에 없었다. 현재 파일을 기준으로 근거 있는 보완만 수행한다. 서비스10단계의5 내부 영역5이며 모바일7단계와 구분한다. Facebook/P01 제외·MM-P01/CA-P03/MM-U01 잔여를 유지한다.

- [x] 기존 구조·전체 관련 규칙·요구/기능/관계/API·연결 상세와 관련 FE/Medium 분석 본문 확인.
- [x] 공급자 공식 문서 확인일·조건·미검증 경계를 기록.
- [x] 상세6문서·14테이블(조건부2)·13 API(조건부 STA003 포함) 작성.
- [x] 작성 후 양방향 별도 검토·보완·영향 항목 재검토.
- [x] 링크·앵커·JSON·ID·개수·변경 범위·원본 보존 검사.

작성은 조건/한계까지 기술한 상태다. 검토 수행과 계약 확정 판정은 다르며 미해결 분기는 미체크로 남긴다. 실제 DB/공급자/기기 검증은 전 항목 미실행이다. 근거 실제 경로는 [근거표](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md#evidence), 정책/환경 잔여는 [미해결표](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md#open-items)를 따른다.

### 기능별 작성·대조

| 항목·요구사항·기능 | 테이블/API | 상세 | 작성 | 검토 | 확인 근거·발견·조치·잔여 |
| --- | --- | --- | --- | --- | --- |
| NS-F01 REQ-NOTI-001 알림함·미읽음·순서 | NOT03/07; NOT001 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-001) | [x] | [x] | notifications/types·store·tests/F06; 같은 snapshot의 count와 inboxVersion, unavailable 마스킹; NS-R2~R4 대조 |
| NS-F02 REQ-NOTI-001 현재 대상·개인정보 | NOT03; NOT001/002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-002) | [x] | [x] | NotificationsScreen·LC 접근 port/F06; 차단 writer 프로필과 글/목록 접근 구분; NS-R2~R4 대조 |
| NS-F03 REQ-NOTI-001 목적지 이동 | NOT03; NOT002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-002) | [x] | [x] | onOpen/inactive 검사; 이동 실패에는 읽음 명령 없음; NS-R2~R4 대조 |
| NS-F04 REQ-NOTI-001 읽음만 재시도 | NOT03/07/SYS01; NOT003 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-003) | [x] | [x] | notifications.test read failure; session 결속 proof·동일 명령·대상 철회 후 읽음 복구; NS-R2~R4 대조 |
| NS-F05 REQ-NOTI-002·SET-002 17개 선호 | NOT01/SYS01; NOT004/005 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-004) | [x] | [x] | types default/validPreference·F59; 필드별 version, 한 필드 실패가 다른 성공을 되돌리지 않음; NS-R2~R4 대조 |
| NS-F06 REQ-NOTI-002 Done·취소·빈도 | NOT01; NOT005 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-005) | [x] | [x] | NotificationSettingsScreen/F44/F59; 스위치 즉시·선택 Done·두 빈도 분리; NS-R2~R4 대조 |
| NS-F07 REQ-NOTI-003 OS 권한 | NOT02; NOT006 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#installation) | [x] | [x] | native adapter와 권한 test/F59; 조회는 prompt 없음·provisional/unsupported·OS 원본 보존; NS-R2~R4 대조 |
| NS-F08 REQ-NOTI-003 등록·세대 복구 | NOT02/08/SYS01; NOT006/010 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-010) | [x] | [x] | FE native에는 토큰 등록 없음; server generation/proof·현재 상태 GET·새 token pending; NS-R2~R4 대조 |
| NS-F09 REQ-AUTH-004·NOTI-003 로그아웃·A→B→A | NOT02/08/SYS01; NOT006/007 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#installation) | [x] | [x] | ACCOUNT logout·notification tests; 늦은 해제/응답·Auth revoke 실패와 설치 해제 분리; NS-R2~R4 대조 |
| NS-F10 REQ-NOTI-003 토큰 교체·소유 확인 | NOT02/08/SYS02; NOT006 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md#db-not-08) | [x] | [x] | 공식 Expo token 수명·기기 generation; challenge 전 타 설치 해제 금지, 실제 수신 E02; NS-R2~R4 대조 |
| NS-F11 REQ-NOTI-001/003 사건 전달 | SYS02/NOT03/04; INT01/03 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#events) | [x] | [x] | LC-H02·MM 검증 사건; event/consumer/scope unique, 원본 commit과 outbox 결합; NS-R2~R4 대조; NS-R5~R6: notification/analytics 내부 producer와 소비별 입력을 보완·재검토 |
| NS-F12 REQ-NOTI-001/002 발생·수신자·tailored | NOT01/03/SYS02; INT01/03 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#events) | [x] | [ ] | 6C 재검토: SYS02 원자 수신자 분배·재시작/최신 철회 검사를 보완. 실제 발생/수신자 시점·tailored 근거와 발송 시험 잔여. |
| NS-F13 REQ-NOTI-003 발송·응답 유실 | NOT04/SYS02; INT03 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#dispatch) | [x] | [x] | 공식 Expo/Resend; ticket·receipt·email ID·멱등 창, unknown 신규 발송 금지; NS-R2~R4 대조; NS-R5~R6: queued의 고정 payload/hash·활동/Digest 참조 분리 보완 |
| NS-F14 REQ-NOTI-003 철회·늦은 결과 | NOT01/02/04; INT03 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#dispatch) | [x] | [x] | DB claim과 외부 접수의 비원자 경계·일반 push·현재 접근 재검사; 회수 보장 없음; NS-R2~R4 대조; NS-R5~R6: 철회 후 재POST 금지·현재 기기 세대와 늦은 결과 경계 재대조 |
| NS-F15 REQ-NOTI-004 최근10호·선택 | NOT05; NOT008 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-008) | [x] | [x] | createDigestStore·tests/F43;10호≠10일, 최신 범위 밖의 원본 자동 삭제/접근 제한 없음; NS-R2~R4 대조 |
| NS-F16 REQ-NOTI-004 Digest 내용·필터 | NOT05/06; NOT009 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md#api-not-009) | [x] | [x] | DigestPanel/test/F43; mute/block 현재 필터, Show less 미적용·페이지 전체 검증; NS-R2~R4 대조; NS-R5~R6: Digest push도 본인 NOT009 참조, 새 알림 kind/화면 추가 없음 |
| NS-F17 REQ-NOTI-002/004 Digest 편성·일정 | NOT05/06/SYS02; INT03 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#digest) | [x] | [ ] | 6C 재검토: SYS02 schedule_key UNIQUE·slot 겹침 잠금·정책 변경 중복 방지를 보완. 편성/빈 호/정확한 일정 근거와 실제 scheduler 시험 잔여. |
| NS-F18 REQ-STATS-001/002 Monthly | ANA01/02/05; STA001 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#api-sta-001) | [x] | [x] | statsValidation·storyStats.test/F63; UTC/null/0·부분합·갱신 실패 분리; NS-R2~R4 대조 |
| NS-F19 REQ-STATS-001/002 Lifetime | ANA01/02/05; STA002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#api-sta-002) | [x] | [x] | readLifetime/validator/F63; 정수·전체 firstPublishedAt·snapshot cursor·부분 성공 금지; NS-R2~R4 대조 |
| NS-F20 REQ-STATS-001/002·READ-001 측정 인정 | ANA03/04; STA003 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#measurement) | [x] | [ ] | 6C 재검토: 공개 5초/30초 유지. 접수 순번·독자/작성자 분리·재전송 경계 보완. 실제 식별·시간 누적·중복 범위·일 경계 및 수집 adapter 증거 잔여. |
| NS-F21 REQ-STATS-002 집계·재집계 | ANA01~07/SYS02; INT05 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#aggregation) | [x] | [ ] | 6C 재검토: ANA06/07 입력 cut·미판정/단절 근거·fact/receipt 이중 상한과 새 세대 집계를 보완. 영속 구조 미작성 잔여는 해소, 실제 커버리지/인정 정책·실행 시험 잔여. |
| NS-F22 REQ-NOTI-003·STATS-002 보존·정리 | NOT/ANA/SYS; 공통 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#retention) | [x] | [ ] | 6C 재검토: payload/최소 표식/사실/집계 분리, 접수 종료 경계와 단조 순번·purge 선행 검사를 보완. 목적별 보존 근거·checkpoint/복구 및 실제 폐기 검증 잔여. |
| NS-F23 REQ-NOTI-001/003·STATS-001 영역 인계 | SYS02; INT01/03/05 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#events) | [x] | [x] | LC-H02·MEMBERSHIP_MEDIA·ACCOUNT session port; Facebook/P01·MM 잔여 유지; NS-R2~R4 대조; NS-R5~R6: INT01/03/05 연결 재대조·BOUNDARIES 보완; 다른 영역 독립 잔여 불변 |
| NS-F24 REQ-AUTH-004·NOTI-001/004·STATS-002 화면 수명 | 관련 NOT/ANA; 전체 GET/명령 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md) | [x] | [x] | store/hook/tests; 계정·query/요청 세대 결속·빈 결과와 실패 분리·기존 source adapter 영향; NS-R2~R4 대조 |

### 공통 품질 연결

| 요구 | 적용 API·반영 위치·검토 근거 | 검토 |
| --- | --- | --- |
| NFR-001 | NOT/STA 전체: JWT/owner·current 접근·일반 문구 마스킹·계정 격리 | [x] |
| NFR-002 | NOT003/005/006/007: 원본·기기·가상 기본값·화면 임시 상태 분리 | [x] |
| NFR-003 | 전체 쓰기/INT: receipt·field CAS·token generation·outbox unique·집계 세대 | [x] |
| NFR-004 | NOT/STA: 오류/빈 결과·Done/취소·재진입·개별 Retry·partial 실패 | [x] |
| NFR-005 | NOT002/009·STA003: 현재 본문/불변 revision·본문 사진/원문 복제 없음 | [x] |
| NFR-006 | NOT006/007/010: OS 권한·background 한계·기존 iOS/Android 수명 인계 | [x] |
| NFR-007 | INT/STA: event/task/delivery/measurement ID·비밀 없는 관측 | [x] |
| NFR-008 | NOT001/008/009·STA001/002: snapshot 페이지·잠금 예산·누락 셀 검사·실제 부하 후속 | [x] |
| NFR-009 | 전체: 원본 캡처/fixture/공식문서/실행 구분·조건부 미체크 | [x] |

<a id="ns-rules"></a>

### 규칙 준수

원문: [COMMON](../AGENT/SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md), [API](../AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md), [품질](../AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md), [Backend](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md), [DB](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md). 하위 규칙은 각 규칙 ID/절로 추적한다.

| 규칙 ID/절 | 적용 이유 | 반영 위치 | 검토 결과·근거 | 예외·미해결/비대상 |
| --- | --- | --- | --- | --- |
| ENG-RULE-001/002 | 현재 결정 우선 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/../NOTIFICATIONS_STATS.md#scope) | [x] NS-R3: 전체 재현과 Facebook 제외; 과거 MVP 제한 배제 | 범위 변경 없음 |
| ENG-DESIGN-001 | 선택·대안·영향 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/../NOTIFICATIONS_STATS.md#choices) | [x] NS-R3: NOT07/08·ANA04/05·SYS02·공급자 대안 기록 | 조건부 정책 별도 |
| API-SPEC-001 | HTTP별 완전 계약 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md) | [x] NS-R3: 13 API의 필드/JSON/오류/수용·원격 책임 대조 | 최종 OpenAPI 후속 |
| API-SEC-001/BE-SEC-001 | owner·비밀·현재 접근 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#installation) | [x] NS-R3: session/proof/nonce·masking·미확인 권한 fail closed | 실제 키/role E01~03 |
| API-WRITE-001/BE-TX-003 | 중복·유실·역순 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | [x] NS-R3: 필드 CAS·읽음 receipt·generation·unique·unknown | 실행 경합 후속 |
| API-LIST-001/BE-QUERY-001 | 정렬·페이지 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md#api-sta-002) | [x] NS-R3: inboxVersion·Digest position·통계 세대/manifest | EXPLAIN 후속 |
| API-COMPAT-001 | 기존 FE source 유지 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md) | [x] NS-R3: fieldVersions·unavailable·페이지 전체 조립·통계 validator 인계 | 제품 코드 미수정 |
| BE-ARCH-001/002 | 소유 모듈·public port | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/../NOTIFICATIONS_STATS.md#scope) | [x] NS-R3: notification/analytics/account/content 경계 | 구현 후속 |
| BE-TX-001/002/004 | 외부 호출 분리 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#dispatch) | [x] NS-R3: 짧은 claim→외부→generation 반영·철회 한계 | 분산 원자성 보장 없음 |
| BE-KT-001/003 | 실행/설정 경계 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/../NOTIFICATIONS_STATS.md#contracts) | [x] NS-R3: Spring application TX·worker·정책/비밀 배포 설정 | 코드/환경 변경 비대상 |
| BE-KT-002 | 타입·NULL | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | [x] NS-R3: UUID/UTC/bigint·enum 길이·NULL XOR·JSON 일치 | 컴파일 후속 |
| BE-DOC-001 | 코드 한글 주석 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/../NOTIFICATIONS_STATS.md#scope) | N/A | 클래스/함수 코드 미작성 |
| BE-PIPE-001~004 | RSS/AI 파이프라인 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/../NOTIFICATIONS_STATS.md#scope) | N/A | 현재 재현 이후 범위; 규칙은 읽고 적용 제외 |
| DB-MODEL-001/DB-AUTH-001 | 원본·파생·신원 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | [x] NS-R3: Auth≠AppUser≠installation·통계 사실≠History | 실제 권한 후속 |
| DB-SCHEMA-001 | 컬럼·키·제약 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | [x] NS-R3: 14표·FK/unique/check·NULL·보존 참조 대조 | DDL 통합 후속 |
| DB-DOC-001 | 한글 DB 설명 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | [x] NS-R3: 역할/한글 의미·제약을 COMMENT 원문으로 준비 | 실제 COMMENT 미작성 |
| DB-INDEX-001/DB-MIG-001 | 조회 근거·변경 추적 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DATABASE.md) | [x] NS-R3: due/owner/coverage/position 인덱스 선정 | migration/rollback/부하 후속 |
| SB-CONFIG-001/SB-DB-001 | 미연결·최소 권한 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/PROVIDERS.md) | [x] NS-R3: 실제 Supabase 설정과 조사 구분·최소 schema role | SSL/pool/backup 후속 |
| SB-AUTH-001/SB-FILE-001 | Auth/Storage 책임 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/PROVIDERS.md) | [x] NS-R3: Auth session 존재와 유효성 구분·새 파일 원본 없음 | Storage 실제 설정 비대상 |
| QLT-WORK-001/QLT-LOOP-001 | 영향 재개·별도 검토 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/../NOTIFICATIONS_STATS.md#handoff) | [x] NS-R3: 계정/LC-H02/T05/T08·catalog/trace 재대조 | 영역 전체 재설계 없음 |
| QLT-TEST-001/002/GATE-001 | 의미 있는 검증 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/ANALYTICS.md) | [x] NS-R3: 문서 JSON/링크/ID와 실행 테스트 구분 | FE 무변경·실행 미수행 |
| QLT-OPS-001/DONE-001 | 관측·완료 제한 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#retention) | [x] NS-R3: unknown/지연/집계 완료·비밀 로그 제외 | 운영 성공 미주장 |
| UXUI README/MEDIUM_REFERENCE | 관찰과 기술안 구분 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/../NOTIFICATIONS_STATS.md#evidence) | [x] NS-R3: F06/F43/F44/F59/F63 분석·FE 대조 | PNG 전수/픽셀/새 Gummble 조회 아님 |
| FRONT ARCHITECTURE/STATE_AND_DATA | source/store 수명 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/API_NOTIFICATIONS.md) | [x] NS-R3: A→B→A·요청 세대·필드 실패 독립 | adapter 구현 후속 |
| FRONT CODE_CONVENTIONS/MOBILE_UI_AND_PLATFORM/TESTING_AND_DELIVERY/PERFORMANCE_AND_SECURITY | 플랫폼·타입·검증 범위 | [상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#installation) | [x] NS-R3: OS prompt/권한·보안 저장·순수 화면 상태·native 한계 | UI/빌드/기기 테스트 후속 |

<a id="ns-verification-20261205"></a>

### 2026-12-05 기존 설계 검증·보완

원본 판정과 조건부5행의 세부 분류는 [영역5 재검증](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md#verification-20261205)이 원본이다. 이번에는 사용자에게 새로운 tailored·Digest·측정·보존 정책을 선택하도록 요청하지 않았다. 앞서 철회한 추천안은 채택하지 않았다. 요구·기능 명세와 TABLE_CATALOG/STORAGE_MAP의 테이블 수/소유 관계는 변경하지 않는다. 사용자 동작·테이블/HTTP 수가 그대로이고 물리 필드 보완은 기존 DB 상세에만 반영했기 때문이다.

**영향 재개:** NS-F11/13/14/16/23 및 조건부 F12/17/20/21/22, NFR001/003/007/009, API-SPEC/WRITE/COMPAT·BE-TX/ARCH·DB-SCHEMA·ENG-DESIGN/QLT-LOOP를 다시 대조했다. 이미 체크된 행은 변경 범위 검토 후 체크를 유지하며, 조건부5행은 완료로 올리지 않는다. 보완한 기준은 문서 검토 상태이고 실제 구현/실행 검증은0이다.

| 회차 | 범위·방법 | 발견·수정·판정 |
| --- | --- | --- |
| NS-R5 원본→설계 | FE notifications/digest/story-stats의 types·source/store·화면/hook·관련 테스트 본문; medium F06/F43/F44/F59/F63 분석; 요구·기능·관계·윤곽·공통 기준·기존 ACCOUNT/LC/콘텐츠/MM 연결 | 확정 기능 유지 확인. 방문2열 누락·내부 producer 목록·queued hash 순서·Digest push 참조·unknown 원문 보존·ANA05 소유 표기를 보완. F21 수집 완료 근거의 미작성 범위를 기술 잔여로 명시 |
| NS-R6 보완 후 별도 의미 검토 | 수정한6개 상세 문서↔FE/medium·BOUNDARIES를 다시 대조. 중복·응답 유실·철회·ABA·늦은 측정·재집계·삭제·보존의 아래 경로 검토 | 신규 측정과 이미 접수된 입력의 검증 순서를 분리한 뒤, 요청 필드 표의 기한 검사 및 비활성 상태의 현재 인증 문구도 맞춤. 방문2열/evidence NULL 동시성·pending/quarantined 보호 CHECK 명시. SYS02 generation과 NOT04 lease_generation, last_error_code의 정확한 컬럼명도 재일치. 확인 범위에서 추가 수정 사항 없음; 원본 미확인/기술 잔여는 그대로 |
| NS-R7 구조·범위 검사 | 로컬 링크/앵커·JSON·표·테이블/API/체크 개수·기준 파일 해시·git diff 검사 | 아래 실행 결과 참조. 실제 PG/FE 앱·기기·발송 실행 검증을 대신하지 않음 |

| 검토 경로 | 근거와 결과 |
| --- | --- |
| 중복/응답 유실 | notifications.test의 수신자/event·동일 읽음 명령, SYS01/02 unique, NOT04 고정 payload/hash, STA003 기존 receipt 확인을 대조. 재시도 새 ID/새 payload 생성 없음 |
| 철회/계정 전환 | NotificationsScreen의 현재 접근·이탈 검사, native permission/계정 store 테스트, NOT02/08 generation·session과 늦은 provider 결과를 대조. 공급자 접수 후 회수 보장 없음 |
| 늦은 측정/재집계 | stats source/validator·ANALYTICS↔ANA01~05 대조. observedAt를 receivedAt로 대체하지 않음. 새 fact는 새 generation, 기존 cursor 고정. 입력 완료 근거 미확인 상태에서 완료0 생성 금지 |
| 삭제/보존 | DigestPanel/store의 원본 유지·최신 필터와 최근10호, LC History 삭제 경계, SYS 최소표식·ANA 사실·NOT04 원문을 대조. 원문 정리와 중복 방지/원격 조회 분리. NS-U03 기간·checkpoint/백업 실제 검증 미완료 |
| 범위/출처 | 멤버십·구독·결제·혜택 및 Facebook/P01 제외 유지. 공식 Medium5초/30초·현재 갱신 주기는 비교 기록만 남기고 재현 정책으로 채택하지 않음 |

**구조 검사 결과:** 변경9문서의 로컬 링크/앵커1,037개·JSON34개(문법/중복 키/안전 정수/공통 응답 필드)·표64개의 열 수 검사 통과. 전체 AGENT/TODO191문서의 로컬 링크/앵커34,818개도 통과. 영역14테이블·158컬럼(방문2열 보완)·13 HTTP·기능24행/검토19행/조건부5행 확인. 기준1,488파일 중 삭제0·허용 문서 외 변경0, HEAD 유지 및 git diff --check 통과. 이 검사는 링크/구조·정적 문서 일치 검사이며 링크된 전체 문서의 의미 검토나 FE/DB/공급자 실행 검증이 아니다. 검사 보조 파일은 저장소 밖 임시 경로에만 두었다.

**현재 집계:** 작성24/24·계약 대조 완료19/24·조건부5행, 공통 품질9/9·적용 규칙23/23·비대상2 유지. 이는 확인 범위의 문서 판정이며 원본 미확인 내용/후속 기술 설계/실제 연동까지 끝났다는 뜻이 아니다. 아래 NS-R1~R4 검사 수치와 당시 집계는 역사 기록으로 보존한다.

<a id="ns-review"></a>

### 별도 검토 이력과 영향 재개

| 회차 | 실제 확인 범위·근거 | 발견·수정·재검토 | 한계 |
| --- | --- | --- | --- |
| NS-R1 작성 중 대조 | 요구 NOTI4/STATS2·AUTH/SET/READ·NFR9, 관련 FE source/store/test·보관5개 분석, 기존 영역1~4 연결 | 설치 현재 상태 GET·token challenge·알림 버전·인정 사실·집계 글 manifest 필요성 도출. SYS02 채택, SYS01 재사용. 정책 없는 운영값은 조건부로 분리 | 실제 FE 테스트/PNG 전수·공급자 접속 아님 |
| NS-R2 작성 후 의미 대조 | API↔DB↔기존 콘텐츠/계정, FE Digest/Stats 검증, 공식 공급자 | 집계 hash만으로 고정 글 목록 복원 불가→ANA05 추가. Digest10호를 접근 차단으로 확대한 초안 제거. varchar development/quarantined 길이 수정. Auth session 행 존재≠전체 유효성 반영. 제목 상한은 콘텐츠 원문 기준으로 재일치 | 조건부 발생/인정/보존 정책은 완료 아님 |
| NS-R3 보완 후 재대조 | 수정된 DB↔DTO·API13개·테이블14개, notification fixture/권한 test·DigestPanel test·stats source/validator와 기존 content title/revision | NOT010 경로를 윤곽과 일치시킴. 공개 사진을 asset/bundle 명시 필드로 변경. 제목10,000 UTF-16·고정 revision manifest·outbox nonce 참조만 저장·claim 잠금 순서를 보완. 각 변경의 영향 행을 다시 검토했고 확인 범위에서 추가 보완사항 없음 | 인정/발행·수신자 fan-out/보존 정책5행은 조건부 유지, 실제 환경 미실행 |
| NS-R4 구조·보존 검사 | 변경30문서(신규6), 로컬 링크/앵커7,242개, JSON34개, 표31개·컬럼156개·HTTP13개 및 윤곽 method/path, catalog 유효70개·기능24행·규칙25행 | 링크/앵커/JSON 문법·중복 키·오류/쓰기 형태·17선호·월간 날짜/합계·UUID/안전정수 검사 통과. 기준1,338파일 중 원본 삭제0·AGENT/TODO 밖 변경0, HEAD 유지, git diff --check 통과 | 최종 OpenAPI/DDL·PG 실행·실제 공급자·기기 동작 시험이 아님. 전체 저장/조회 비용과 실패 주입은 후속 |

최종 Markdown 표 검사에서는 검토 이력·새 후보 행 및 기존 MEM07~09 앞의 빈 줄 때문에 표가 분리되는 형식을 보완했다. 새 상세6문서·후보 구성표·영역5 체크리스트의 표 헤더/열 수를 재검사해 통과했다. 기존 멤버십 계약 내용은 변경하지 않았다.

**집계:** 작성24/24, 계약 대조 완료19/24, 조건부5행(NS-F12/17/20/21/22). 공통 품질9/9, 적용 규칙23/23·비대상2. 조건부도 검토는 수행했지만 정책의 완료 조건을 충족하지 않아 미체크다. 실제 구현·연동 검증은0이며 전체 DB/API 상세 설계 완료가 아니다.

**다음:** [2026-12-05 통합 가능 범위](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md#verification-20261205)에 따라 확정된 조회·설정·설치/멱등 계약의 DDL/OpenAPI 통합 준비는 가능하다. NS-U01~03은 원본 미확인으로 유지하고, fan-out/일정 경합/수집 완료 근거의 기술 잔여를 사용자 정책 질문으로 넘기지 않는다. NS-P01 실제 공급자 설정과 NS-E01~03 실행 검증, MM-P01/CA-P03/MM-U01은 독립 잔여다. 전체 최종 명세 동결/실서비스 활성화 전에 영향 분기를 해소해야 한다.

재개 대상: ACCOUNT Auth session/로그아웃 인계, LC-H02, MM 검증 사건 연결, COMMON T05/T08, DATA_MODEL·API_OUTLINE·TABLE_CATALOG·STORAGE_MAP·추적표·진행 안내. 원본 요구/FE 기능 의미는 유지하며 바뀐 연결만 재검토한다. 아래 영역1~4 당시 기록을 삭제하지 않는다.


<a id="membership-media-progress"></a>

## 영역4 결제·구독·혜택·미디어 — 작성·별도 검토 완료 / 조건부3행 유지(2026-12-04)

**최신 보완 — 2026-12-05:** [FE·보관 medium 우선, 미수록 내용은 Medium 공식 문서](../AGENT/PROJECT_SCOPE.md#medium-official-fallback-20261205)라는 사용자 기준으로 조건부를 재대조했다. 제품 재현 방향은 확정이며 MM-U01은 스토어 설정/기술 확인으로 재분류한다. MM-P01·CA-P03도 사용자 제품 선택 대기가 아니다. 공개 자료로 확인되지 않은 분기가 있어 작성20/20·계약 대조17/20·조건부3행은 유지한다. 영역2 CA-F17과 영역4 MM-F15는 같은 CA-P03을 추적하므로 4개 체크 행의 실제 사안은3개다. 근거와 범위는 아래 MM-R7을 따른다.

입력 HEAD `3f0524c`, 작업 시작의 기존 미커밋 문서37개를 보존한다. Facebook/P01 제외를 유지하며 이 작업은 서비스10단계 중5의 영역4다. 모바일 재현7단계와 서비스10단계·이전9단계 기록을 구분한다.

- [x] Git/해시 기준·기존 문서 구조·진행 위치 확인.
- [x] 관련 규칙·요구/기능/데이터/API·기존 상세·FE/보관 분석 본문을 읽고 책임/범위 도출.
- [x] 공식 공급자 조사와 실제 환경 검증을 분리해 출처/확인일 기록.
- [x] DB11개·기존 HTTP14개 및 기기 저장·혜택 계약 작성. 전문 receipt 이중 저장/SHR 중복 API 없음.
- [x] 작성 후 양방향 별도 검토·보완·영향 항목 재검토(MM-R2~R4).
- [x] 링크·JSON·ID·표·집계·원본 보존·변경 범위 검사(MM-R5).

`작성`은 제한/잔여까지 문서화한 상태다. `검토`는 해당 계약의 현재 근거가 충분한지 별도로 판단한다. 조건부 기능도 검토를 수행하되 미해결 분기가 있으면 미체크를 유지한다. 실제 DB/스토어/기기 동작 검증은 모든 행에서 미수행이다.

### 기능별 작성·대조

근거 파일/보관 흐름의 실제 경로는 [근거표](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#evidence), 공급자 계약은 [공식자료](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md)를 따른다. 아래 MEM/MED는 API 접두사, DB-MEM/AUD 등은 테이블 접두사다.

| 항목·요구사항·기능 | 테이블/API | 상세 | 작성 | 검토 | 근거·발견·조치·잔여 |
| --- | --- | --- | --- | --- | --- |
| MM-F01 REQ-MEM-001 멤버십 진입 | MEM-01/03/04/07/08; MEM-001/002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-001) | [x] | [x] | MembershipSheet/Provider·F54/F53/F58; 공통자격·원래행동자동실행없음; MM-R2~R4 대조 |
| MM-F02 REQ-MEM-002 상품·주기·가격 | MEM-01; MEM-001 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-001) | [x] | [x] | F54·session period reset; 실제OS매핑·연간fixture계산금지·표시가격≠청구근거; MM-R2~R4 대조 |
| MM-F03 REQ-MEM-003 대상 검증 | MEM-01/02/03/04/07/08; MEM-003/004 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-003) | [x] | [x] | session/source·F54; 준비/SDK/검증분리·상품/계정/환경일치·미설정판매금지; MM-R2~R4 대조 |
| MM-F04 REQ-MEM-004 구매·성공·환영 | MEM-02/03/04; MEM-003~005 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-004) | [x] | [x] | createMembershipSession.test·F54; verified result/current 일치 후 success/welcome, scheduled 제외; MM-R2~R4 대조 |
| MM-F05 REQ-MEM-005 실패·취소·계정 | MEM-02/07; MEM-003~005 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-005) | [x] | [x] | session test A→B→A/Close/period; UI취소≠거래취소·미확정새청구금지; MM-R2~R4 대조 |
| MM-F06 REQ-MEM-006 확정 기록 대조 | MEM-02/03; MEM-004/005 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-004) | [x] | [x] | source canonical record 검사; 과거origin requestId와현재attempt 구분·시각추정금지; MM-R2~R4 대조 |
| MM-F07 REQ-MEM-007 중복·역순 | MEM-02~09; MEM-003~009 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#verification-matrix) | [x] | [x] | FE stale result+공식이벤트; 거래unique·lease/generation·event ID와order/token분리; MM-R2~R4 대조 |
| MM-F08 REQ-MEM-008 현재 플랜·변경 | MEM-01/04/08; MEM-001~004 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-002) | [x] | [ ] | 6C 재검토: 불변 카탈로그·플랫폼/기간/지역/변경 경로 대조 계약 보완. 실제 상품·가격·변경 구성 및 sandbox 검증 잔여. |
| MM-F09 REQ-MEM-009 기능별 혜택 | MEM-03/04/07/08/QRY-03; MEM-002, MED, SHR-002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement) | [x] | [x] | 듣기/다운로드 Member·Friend, icon Friend, author예외·기존grant 유지. LC-H01 재개 후 재검토 완료; MM-R2~R4 대조 |
| MM-F10 REQ-MEM-010 복원·재조회 | MEM-03~09; MEM-002/005~009 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-006) | [x] | [x] | 현재독립복원화면없음; 공식current/unfinished/query+계정귀속. MM-H01 출시/실제진입 검증; MM-R2~R4 대조 |
| MM-F11 REQ-MEM-011 갱신·만료·환불 | MEM-03~09; MEM-002/006~009 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md#google) | [x] | [x] | 해지≠즉시free·검증효력·ack기한·역순현재조회. 새환불UI/실행없음; MM-R2~R4 대조 |
| MM-F12 REQ-MEM-012 혜택 설명·읽기 | MEM-01/QRY-03; MEM-001/002, CNT 연결 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#scope) | [x] | [x] | F54/Story분석; 공개·Unlisted 직접읽기 유지, 새paywall/정산/Mastodon구현없음; MM-R2~R4 대조 |
| MM-F13 REQ-MEDIA-001 듣기·음성·속도 | AUD-01~03/QRY-03; MED-001~003 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-001) | [x] | [ ] | 6C 재검토: AUD03 전체 본문 분할·세대/lease·unknown 복구·전체 합성 후 ready 설계 완료. 실제 15개 binding/계정 조건·출력 시험 잔여. |
| MM-F14 REQ-MEDIA-002 다운로드 작업 | LIB/CNT/AST/QRY-03; MED-004/005, 기기job | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-004) | [x] | [x] | createDownloadStore/tests·F48; 현재본인body·중단/부분재시도·버전/페이지·서버job없음; MM-R2~R4 대조 |
| MM-F15 REQ-MEDIA-003 오프라인 열람·정리 | LIB/CNT/AST/QRY-03; MED-004/005, 기기file | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#device-storage) | [x] | [ ] | 6C 재검토: 모든 사진과 본문을 포함한 사본 완전성 및 이용 근거/철회 port 보완. CA-F17과 동일 CA-P03만 집계. |
| MM-F16 REQ-MEDIA-004 앱 아이콘 | QRY-03; MEM-002, OS adapter | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#icons-sharing) | [x] | [x] | createAppIconStore/tests·F60;8개ID·Friend·OS확정/실패재조회·로그아웃미초기화; MM-R2~R4 대조 |
| MM-F17 REQ-AUTH-004/005·SET-004 계정/온보딩 연결 | ACC/MEM-07; MEM-002/006, ACC 연결 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#purchase-lifecycle) | [x] | [x] | ACCOUNT 세션revision/초기화·온보딩미구매완료·설정진입; Facebook/P01 종결유지; MM-R2~R4 대조 |
| MM-F18 REQ-SOC-001·DISC-003·SHARE-002 공개표시/공유 | MEM-03/04/07/08·SHR-01; DIS-009/SHR-002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement) | [x] | [x] | LC-H01/PublicMembership·SHRauthor예외·공유카드본문사진없음. 공유API중복생성없음; MM-R2~R4 대조 |
| MM-F19 REQ-READ-001/002·LIST-004·WRITE-006 본문/파일 | CNT/LIB/AST; MED-002~005 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#package-body) | [x] | [x] | CNT 불변본문·LIBincarnation/Undo·CA-T01/T08 최소기록·CA-P02 unknown수명분리; MM-R2~R4 대조 |
| MM-F20 REQ-NOTI-001·STATS-001 다음 영역 인계 | MEM-03/04/07·SYS-02조건부; INT-01/02 | [상세](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement) | [x] | [x] | 검증사실 eventId/version만 인계·다운로드/음원으로Views/Reads/알림자동생성금지; MM-R2~R4 대조 |

### 공통 품질 대조

| 규칙 | 영역4 적용·근거 | 검토 |
| --- | --- | --- |
| NFR-001 | JWT→owner·provider별신원·거래귀속·타인404, MEM-004/006/008/009 | [x] |
| NFR-002 | 화면선택/OS구매/검증거래/원본/기기cache분리, scope·storage 표 | [x] |
| NFR-003 | 고정명령·거래unique·lease/generation·snapshot, transactions·DB | [x] |
| NFR-004 | 취소·응답유실·재진입·계정교체·부분복원, API별 처리 | [x] |
| NFR-005 | 현재참조·자산권리·hash·파일세대·GC·부분download, media본문 | [x] |
| NFR-006 | 양스토어동일계정·기기player/icon/storage·background, providers/media | [x] |
| NFR-007 | secret/JWS/URL미로그·fieldErrors·requestId, contracts/retention | [x] |
| NFR-008 | 짧은TX·외부분리·due인덱스·재시도예산·worker경보, transactions/DB | [x] |
| NFR-009 | 캡처/mock/공식문서/실제환경분리·조건부미체크, open-items/본검토 | [x] |

### 규칙 준수

규칙 원문은 기존 계정 표의 COMMON/BACKEND/DB/Supabase 링크와 같다. 아래 반영 위치는 [영역 기준](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md), [DB](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md), [DTO](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md), [결제 API](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md), [미디어 API](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md)를 가리킨다. 제품 코드 규칙은 구현 미수행 경계를 함께 명시한다.

| 규칙 ID/절 | 적용 이유 | 반영 위치 | 검토 근거/결과 | 예외·남은 일/비대상 |
| --- | --- | --- | --- | --- |
| ENG-RULE-001/002 | 최신사용자범위우선 | [영역§1/7](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#scope) | [x] MM-R4:  전체재현·Facebook제외·미정재개방금지 | 과거MVP예시는범위제한아님 |
| ENG-DESIGN-001 | 기술선택이유/대안 | [영역§2](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#decisions) | [x] MM-R4:  MEM07~09·서버음원·기기캐시선택 | MM-P01/U01미확정분리 |
| API-SPEC-001 | 입력/결과/실패/수용 | [API MEM9/MED5·DTO](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md#types) | [x] MM-R4:  필드타입·JSON·null·FE연결 | 최종OpenAPI후속 |
| API-SEC-001/BE-SEC-001 | 귀속·비밀·공급자서명 | [MEM004/006/008/009](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#api-mem-008) | [x] MM-R4:  소유검증·cross-store·암호문·로그제외 | 실제키/role미검증 |
| API-WRITE-001/BE-TX-003 | 중복/유실/동시성 | [영역§3/5·DB](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#transactions) | [x] MM-R4:  operation/transaction/event별unique·lease | 실행경합MM-E01/02 |
| API-LIST-001/BE-QUERY-001 | 조회정렬/페이지 | [MEM007·MED001/004](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#api-med-004) | [x] MM-R4:  고정사전·versioncursor·전체snapshot | 실제EXPLAIN/부하후속 |
| API-COMPAT-001 | mock→adapter계약 | [MEM004·media](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md#membership-dto) | [x] MM-R4:  canonical requestId·실제음원·bodyDTO재사용 | 제품코드미수정 |
| BE-ARCH-001/002 | 업무소유·공개port | [영역§1/4/5](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#scope) | [x] MM-R4:  membership/media소유·Auth/assets/libraryport | 모듈구현후속 |
| BE-TX-001/002/004 | 외부호출/원자성 | [영역§5·audio lifecycle](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#transactions) | [x] MM-R4:  claim→외부조회→fenceapply·최소receipt | 분산TX보장없음 |
| BE-KT-001/003 | 실행/설정경계 | [DB common·providers](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md#common) | [x] MM-R4:  Spring업무TX·배포구성버전·secret분리 | 빌드/환경설정비대상 |
| BE-KT-002 | 타입/nullable | [DB·DTO](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md#types) | [x] MM-R4:  Long안전정수·decimal문자열·enum/NULL | 컴파일미실행 |
| BE-DOC-001 | 코드주석 | [이번문서범위](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#scope) | N/A | 클래스/함수코드미작성;구현시한글주석 |
| BE-PIPE-001~004 | 수집/AI파이프라인 | [영역§1](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#scope) | N/A | 규칙읽음;RSS/AI생성은현재재현후범위 |
| DB-MODEL-001/DB-AUTH-001 | 원본/파생/신원 | [DB11개·storage](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md#storage) | [x] MM-R4:  Authsubject≠storebuyer·tier파생·기기job | 실제권한검증후속 |
| DB-SCHEMA-001 | 컬럼/키/제약 | [DB 각표](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md#common) | [x] MM-R4:  FK/unique/check·UTC·nullable·C/W실제열 | DDL통합/PG후속 |
| DB-DOC-001 | 한글SQL설명 | [DB 역할/의미열](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md#common) | [x] MM-R4:  COMMENT로옮길한문장원문 | 실제DDLCOMMENT미작성 |
| DB-INDEX-001/DB-MIG-001 | 실제조회/변경추적 | [DB 인덱스·tablecatalog](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md#db-mem-04) | [x] MM-R4:  user/subscription/due/identity조회근거 | migration/롤백/부하미실행 |
| SB-CONFIG-001/SB-DB-001 | 미연결/최소권한 | [영역§7·providers](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#open-items) | [x] MM-R4:  Spring전용role·실제설정미변경 | SSL/pool/backup실검증후속 |
| SB-AUTH-001/SB-FILE-001 | Auth/Storage책임 | [account연결·media](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md#assets) | [x] MM-R4:  JWT소유·private불변key·현재권한URL | bucket/token/기기실행후속 |
| QLT-WORK-001/QLT-LOOP-001 | 영향재검토 | [본MM-R기록](#mm-review) | [x] MM-R4:  LC-H01/T03/T06/CA-P03재개·계약연결 | 이번영역외확장없음 |
| QLT-TEST-001/002/GATE-001 | 의미있는검증 | [API수용/검토기록](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md#verification-matrix) | [x] MM-R4:  JSON/링크/ID대조와실행구분 | 제품무변경FE전체테스트미실행 |
| QLT-OPS-001/DONE-001 | 관측/증거 | [영역§6/7](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#retention) | [x] MM-R4:  미확정나이/ack/부분파일·비밀미노출 | 실제구매/배포성공주장없음 |
| UXUI README/MEDIUM_REFERENCE | 보관관찰/적용구분 | [근거표·providers](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/../MEMBERSHIP_MEDIA.md#evidence) | [x] MM-R4:  flowANALYSIS·관련UI2표본·FE기능대조 | 픽셀/200장전수시각검토없음 |
| FRONT ARCHITECTURE/STATE_AND_DATA | source/store/세션 | [API의FE처리·기기저장](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#device-storage) | [x] MM-R4:  A→B→A·취소/재진입·기기세대 | RNadapter미구현 |
| FRONT CODE_CONVENTIONS/MOBILE_UI_AND_PLATFORM/TESTING_AND_DELIVERY/PERFORMANCE_AND_SECURITY | 타입·플랫폼·검증경계 | [DTO·media·수용표](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#acceptance) | [x] MM-R4:  UTF16·OS원본·키격리·UI/실제효과구분 | 레이아웃/빌드/실기기후속 |

<a id="mm-review"></a>

### 별도 검토 이력·재개 항목

| 차수 | 범위·근거 | 발견·조치 | 결과/한계 |
| --- | --- | --- | --- |
| MM-R1 작성 중 대조 | MEM/Media 기능·현재FE tests·공식Apple/Google/Polly/Azure/Speechify·기존LC/CA | 현재/예약item·복원항목·구매binding누락 보완. Google시작시각을갱신구매일로대체하지않음. 음원generation·nullable시작·partial복원종결 보완 | 전체작성후별도검토는아직미완료. LC-H01/T03/T06/CA-P03·공통구성 검토재개 |
| MM-R2 작성 후 기능/데이터/API 양방향 | 요구 MEM12·MEDIA4와 계정/공유/본문/알림 인계4행, DB11·API14·현재 FE source/tests·Medium7흐름 및 UI2표본 | 원래 confirmation ID/시각 불변, Google 거래 시각 null·RTDN 환경 미상, active/예약 구분, 최신 snapshot/부분 복원, 실제 음성 국가/검색/본문 DTO 누락을 보완 | 해당 기능과 LC-H01·CA-P03/T03/T06를 다시 열고 원본/상세를 대조. 음성/판매/사진 허용3행은 조건부 유지 |
| MM-R3 제약·경합·파일 수명 | DB nullable/FK/unique·JSON/금액/암호화 한도·공급자 유실·만료·FE publishedDownload 관찰 테스트 | 동일 매핑 버전 unique·암호화 overhead 여유·검증 snapshot의 통신 오류 보존·멀티 구독 오프라인 합집합·로그아웃 중 SourceObservation을 보완. 목록 Undo와 미제공 발행 글 삭제/복원 기능을 구분 | DATA_MODEL의 event→거래 단일 연결을 event→선택 subscription/동기화 세대로 수정. 공통 구성/저장 지도·영역3 공개 표시를 함께 재대조 |
| MM-R4 수정 후 독립 재대조 | 아래 경계 시나리오와 기능20행·NFR9·적용 규칙23행 | MM-R2/R3 수정 후 현재 문서의 입력→소유/잠금→검증→저장/파생→응답/기기 효과를 다시 따라감 | 확인한 범위에서 추가 보완사항 없음. 조건부3행·실제 환경/출시 인계는 미해결로 유지하며 실행 성공으로 체크하지 않음 |

미해결 상세는 [MM-P01·CA-P03·MM-U01·H/E](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#open-items). 공급자 답변/실제 구매·음성·비행기모드 검증 없이 조건부를 체크하지 않는다. 다음 영역5는 독립 설계 진행 가능하며 이번 영역의 잔여를 완료로 이전하지 않는다.


### MM-R4 경계 시나리오 재검토 근거

아래는 문서/테스트 본문을 따라간 대조다. SQL·실제 HTTP·스토어·OS 실행 결과가 아니다.

| 경계 | 대조한 계약·결과 |
| --- | --- |
| 청구 뒤 앱/서버 응답 유실 | MEM003 의도·004 증거·005 결과·006 복원, unfinished/current 구매 조회. 새 청구 자동 반복 없음 |
| 같은 거래/다른 명령/중복 event | MEM03 provider/env/거래 unique·원래 confirmation/requestId/first_verified_at 불변. 이벤트 ID와 token/order를 구분 |
| worker 만료·역순 통지·동시 재동기화 | MEM07 단일 lease/세대·현재 공급자 조회 후 동일 claim 검사. 외부 호출은 TX 밖, 마지막 수신 시각으로 상태 덮기 없음 |
| 일시 통신 장애·미확정 신규 증거 | 이미 검증한 snapshot을 unknown으로 덮지 않음. 기존 확인 기간만 허용·미확정 새 혜택 금지 |
| A→B→A·다른 계정 복원 | 검증 binding/기존 owner·predecessor 대조, 계정 이전 없음·다른 사용자 token/정보 미반환·UI 세대 폐기 |
| iOS/Android 복수 구독·해지/만료/환불 | 환경을 필터한 유효 구간 합집합·Friend 우선, 한 근거 종료가 다른 근거를 삭제하지 않음 |
| 같은 기간·하향·예약 변경 | FE 제한 유지, scheduled를 현재 플랜/환영으로 표현하지 않음. 미설정 Google 모드는 MM-U01 조건부 |
| ack/finish 응답 유실·미제공 확정 | 검증/제공 뒤 처리·같은 거래 재조회. 미확정과 미제공 확정 구분, 실제 구매/운영 검증 MM-E02/H01 |
| 공개 표시·Friend Link·본문 읽기 | 검증 월/flag만 공개, author 예외·기존 grant 유지. 새 paywall·SHR 중복 API·본문 사진 공유 추가 없음 |
| TTS start 유실·GC와 새 준비 | taskId/불변 output·lease/resource generation, unknown 자동 유료 start 금지. 공급자별 실제 매핑 MM-P01 |
| 음성 실패·배속·seek·background·close | 기존 옵션/위치 보존과 실제 duration, 속도는 기기·background pause·close 초기화. 타 계정 결과 무시 |
| manifest 페이지 중 목록/본문/자산 변경 | 전체 descriptor snapshot·cursor 결속·409 재시작. 다른 snapshot 페이지 혼합 없음 |
| 일부 사진/byte 손상·앱 kill·디스크 부족 | 전 파일 hash/길이·원자 참조 확정 뒤 complete. CA-P03 미확인/누락을 분모에서 빼지 않음 |
| 목록 제거/Undo·로그아웃 중 관찰한 글 변경 | item incarnation·AccessFence·SourceObservation 세대. 옛 파일/권한 자동 부활 없음, 미관찰 원격 변화의 한계 명시 |
| Friend 만료 후 다른 Member 유지 | 오프라인 grant는 검증된 자격 합집합의 연속 끝까지. tier 투영 validUntil과 구분, 미확인 갱신 연장 없음 |
| 네트워크 단절·시계 역행·재부팅 | 서명/계정/파일 hash·검증된 exp·보호된 시각 확인. 즉시 원격 철회/변조 기기 DRM 보장 없음 |
| Free의 사본 제거·아이콘 OS 결과 | 사본 제거 허용·새 열람 불가, OS에서 확정한 아이콘은 화면 닫기/로그아웃으로 롤백하지 않음 |
| 영역 간 소유·통계/발송 | membership/media 공개 port, 전문 receipt 중복 없음. 다운로드/음원만으로 Views/Reads/알림 자동 증가 없음 |

### MM-R5 집계·정적 검사·완료 제한

- 작성20/20행, 계약 대조17/20행. MM-F08·F13·F15는 검토를 수행했으나 MM-U01·MM-P01·CA-P03의 미확정 분기 때문에 완료 체크를 남겨 두었다.
- 공통 품질9/9, 적용 규칙23/23, 비대상2(제품 코드 주석·RSS/AI 파이프라인). 이는 문서 반영 검토이며 구현/실행 준수 판정이 아니다.
- 전체 공통 저장 구성은 유효66후보(기본64·조건부2)·조회7개. 이 영역11테이블·199실제 컬럼(C/W 전개 포함), 기존 API14개이며 공유 API를 추가하지 않았다.
- 최종 정적 검사: 이번 변경 문서24개의 로컬 링크/앵커5,159건, 새 상세 JSON21블록(중복 key·주요 DTO 필드·UUID/시간/버전/상태 조건), 표31개·API14개의 ID/method/path·DB11개의199컬럼 중복/집계·요구사항 ID를 확인했고 오류0건이다. 전체 최종 OpenAPI/DDL을 검증한 결과는 아니다. `git diff --check`도 통과했다.
- 작업 시작 파일1,332개 누락0·AGENT/TODO 밖 내용 변경0·HEAD 동일을 확인했다. 새 상세6개/기존18개만 이번 변경으로 집계했다. 기존 미커밋 문서37개의 작업을 원복하지 않았으며 FE·medium·Web·환경변수·실제 DB/스토어 설정·Git 커밋을 변경하지 않았다.
- 계정 P01은 Facebook 제외로 종결(N/A), CA-T01/T08·CA-P02 보존/복구 계약 유지. LC-H01은 영역4 문서 계약 반영/재대조 완료, 실제 연동은 MM-E01/02로 분리한다. 영역2 CA-F17의 Unsplash 조건부 체크는 닫지 않는다.
- 다음 알림·발송·통계 상세 설계는 진행 가능하다. 실제 판매값/변경 모드·15개 음성 매핑/긴 본문·Unsplash 허용, MM-H01/02 운영 인계와 MM-E01~03 실제 검증은 남는다. 전체 상세 설계·DDL/OpenAPI·구현 완료가 아니다.

### MM-R6 최종 제약 대조

R5 이후 DB↔DTO 상태의 역방향 조건을 다시 확인하며 MEM-02의 `confirmed이면 결과 필수`가 반대 방향 NULL 제약까지 명시하지 않았음을 발견했다. MM-F04/06·DB-SCHEMA-001을 다시 열어 confirmed일 때만 결과 거래/시각을 저장하고 subscription이 필수임을 명시했다. prepared/verifying/pending/unknown/scheduled/rejected의 결과 NULL과 API result 직렬화를 재대조해 완료 체크를 유지한다. 같은 수정으로 과거 confirmed에 현재 환불/만료를 덮지 않는 계약은 바뀌지 않는다. 이 보완 이후 확인한 상태 조합에서는 추가 보완사항을 발견하지 않았다. 실제 CHECK/복합 FK 실행은 후속 DDL 단계다.

### MM-R7 재현 근거 보완·조건부 재분류 — 2026-12-05

최신 사용자 지시는 FE·보관 medium을 먼저 재현하고 없는 내용은 Medium 공식 문서로 보완하는 것이다. [공식 근거표](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md#medium-baseline-20261205)에 직접 연4개 도움말의 출처·확인일·적용 조건·차이를 기록했다. 기존 제품 방향을 다시 선택받아야 한다는 설명을 정정했다.

- **근거 대조:** MembershipSheet의 SGD 월 가격/연간 미수록, mock source/session tests의 같은 플랜/Friend 직접 하향 제한, listeningOptions와 보관 음성 분석의15개 메뉴/Speechify 표시, 다운로드 분석과 기존 파일 완전성 계약을 공식 자료와 대조했다. 웹 USD 가격을 앱 SGD로 대체하지 않고 최신 Pro Writer Tools·변경 화면/혜택을 기존 FE에 추가하지 않는다.
- **영향 재검토:** MM-F02/03/08/13/14/15 및 CA-F17을 다시 대조했다. MM-F02/03/14의 기존 완료 판정은 유지, MM-F08/13/15·CA-F17은 남은 분기 때문에 미체크 유지다. MM-U01은 사용자 가격/청구 정책 대기에서 재현 기준 확정·스토어 설정/기술 확인으로 좁혔다. MM-P01의 실제 음성 매핑/긴 본문 상세, CA-P03의 외부 자산 적용 조건도 제품 선택과 분리한다.
- **수정 후 별도 대조:** 상품→실제 가격 조회→구매 준비→검증된 현재/예약 효력, 논리 음성→공급자 매핑→준비 오류/기존 재생 보존, 자산 조건→manifest→전 파일 완전성→완료 표시를 양방향 확인했다. 미설정/미확인 오류를 Medium의 정상 동작이나 재현 완료로 오인하지 않도록 API_MEDIA에 명시했다. DB 열·DTO·API 경로·기존 경합/수명 규칙은 변경하지 않았다. 확인 범위에서 추가 계약 충돌은 발견하지 않았다.
- **판정/한계:** 영역2는16/17, 영역4는17/20이며 체크 행4개가 사안3개를 추적한다. 사용자에게 새 제품 선택을 요청할 항목은 이번 대조에서 없다. 공개 자료에 없는 공급자 매핑/적용 조건과 실제 실행은 미확인으로 유지한다. 확인된 계약의 DDL/OpenAPI 통합 준비는 독립 진행 가능하며 전체 설계 완료는 아니다. 영역1/3/5 판정과 기존 미커밋 변경을 보존했다.
- **변경 범위:** PROJECT_SCOPE, 영역4 목차·PROVIDERS·API_MEMBERSHIP·API_MEDIA, CONTENT_ASSETS, 본 체크리스트의7개 기존 문서다. 제품 코드·환경·실제DB/공급자 설정·결제/합성/발송·전체DDL/최종OpenAPI·커밋은 수행하지 않았다. 제품 테스트는 실행하지 않았으며 본문 대조와 실행 검증을 구분한다.
- **정적 검사:** 현재 누적 미커밋15개 문서의 로컬 링크/앵커1,209건·JSON54블록·표94개 검사와 `git diff --check` 통과. 이번 시작 시점의 추적 파일1,344개 해시와 대조해 위7개 문서 외 변경 없음. 체크리스트의 수정 행은 MM-F08/13/15·CA-F17뿐이며 모든 완료 체크 값과 기존 영역5 검토 내용은 보존됐다. 이는 문서 구조/변경 범위 검사이며 실제 연동 검증이 아니다.

### 영역4 최초 작성 작업의 변경 문서 — 2026-12-04 이력

작업 시작 해시 대비24개(새 상세6개·기존18개)다. 시작 시 이미 변경된37개 문서는 별도 작업으로 보존했으며 아래 목록은 이번 작업의 추가 변경만 나타낸다.

| 문서 | 변경 |
| --- | --- |
| [AGENT/DESIGN/API_OUTLINE.md](../AGENT/DESIGN/API_OUTLINE.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DATA_MODEL.md](../AGENT/DESIGN/DATA_MODEL.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DB_API_DETAIL.md](../AGENT/DESIGN/DB_API_DETAIL.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/CONTRACTS.md](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/CONTRACTS.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md) | 신규 상세 |
| [AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md) | 신규 상세 |
| [AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEMBERSHIP.md) | 신규 상세 |
| [AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/CONTRACTS.md) | 신규 상세 |
| [AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md) | 신규 상세 |
| [AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md) | 신규 상세 |
| [AGENT/DESIGN/DB_API_FOUNDATION.md](../AGENT/DESIGN/DB_API_FOUNDATION.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DB_API_FOUNDATION/STORAGE_MAP.md](../AGENT/DESIGN/DB_API_FOUNDATION/STORAGE_MAP.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md](../AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/README.md](../AGENT/README.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md](../AGENT/SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md) | 기존 연결·계약·검토 갱신 |
| [AGENT/SOFTWARE_AGENT/README.md](../AGENT/SOFTWARE_AGENT/README.md) | 기존 연결·계약·검토 갱신 |
| [TODO/DB_API_DETAIL_CHECKLIST.md](DB_API_DETAIL_CHECKLIST.md) | 기존 연결·계약·검토 갱신 |
| [TODO/DB_API_FOUNDATION_CHECKLIST.md](DB_API_FOUNDATION_CHECKLIST.md) | 기존 연결·계약·검토 갱신 |
| [TODO/FE_MEDIUM_BACKEND_HANDOFF.md](FE_MEDIUM_BACKEND_HANDOFF.md) | 기존 연결·계약·검토 갱신 |
| [TODO/MEDIUM_PARITY/EXECUTION_PLAN.md](MEDIUM_PARITY/EXECUTION_PLAN.md) | 기존 연결·계약·검토 갱신 |

<a id="facebook-scope-review-20261204"></a>

## Facebook 범위 변경 검토 — FB-R1/FB-R2(2026-12-04)

사용자 결정으로 REQ-AUTH-001·REQ-SET-002의 검토를 다시 열고 변경 범위만 대조했다. FB-R1에서 가입/로그인 선택지에도 Facebook이 남고 REQ-SET-002가 다른 계정 메뉴를 함께 포함함을 확인했다. Facebook만 제외하고 계정 정보·이메일 수신·차단·로그아웃은 유지했다. 전용 API3개·DB2개·논리 객체의 상태를 제외/보관으로 맞췄다.

- [x] 작성: 제품 결정→요구→기능→데이터→API→저장 구성→계정 상세·진행표에 제외 상태와 기존 ID 보관을 반영.
- [x] FB-R2 대조: AuthDialogs 가입/로그인 배열, auth/types, SettingsScreen/SettingsExtrasScreen/accountConnectionSource 본문과 변경된 REQ-AUTH-001/SET-002·ACC-001/003·COM-001/003/004/006을 대조. 일반 인증/계정 메뉴에 Facebook 전용 API/테이블 의존성이 필요하지 않음을 확인.
- [x] 규칙 대조: PROJECT_SCOPE 최신 지시 우선, API-SPEC-001의 요구/소유 기능 연결, QLT 변경 영향 재개·실행 증거 분리. 변경으로 전체 서비스·공급자 실행 검증을 완료 처리하지 않음.
- [x] 현재 계정 기능 작성12/12·문서 대조12/12(REQ-SET-002의 남은 메뉴 포함). 제외된 Facebook 실행 분기는 N/A이며 구현 통과가 아님. 과거11/12·P01 대기 기록은 아래 이력으로 보존.
- [ ] 후속 FE 제거·관련 테스트 수정/실행. [구현 인계](FE_MEDIUM_BACKEND_HANDOFF.md#facebook-removal-20261204)의 대상·수용 기준을 따른다.

문서 구조 검사에서 로컬 링크/앵커·기존 JSON 예시·ID 연결 오류를 발견하지 않았고 `git diff --check`를 통과했다. 이번 범위의30개 문서는 AGENT/TODO 안에 있으며 FE·medium·Web·환경 파일의 내용 변경은 없다. CA-P03·계정 P02/P03·실제 연동 검증은 유지한다.


**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../AGENT/PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**목록·소통·탐색·공유 최신 판정 — 2026-12-04, 입력 HEAD `3f0524c`:** 세 번째 영역의 작성62/62·문서 계약 대조62/62, 공통 품질9/9·적용 규칙23/23(비대상2)을 완료했다. 61개 HTTP 계약과 기기 공유1경계의 검사 수이며 전체 DB·API 상세 설계 완료가 아니다. 아래 과거 수치는 각 영역 당시 결과다. 현재 FE·보관 Medium 전체 재현을 유지했고 제품 코드·실제 DB·설정·커밋은 변경하지 않았다.

- [x] 이번 Git 시작 상태 clean·기존 상세 구조 확인. 추적 파일1,326개 해시 기록.
- [x] 기준 규칙·관련 FE/medium 본문 대조와 기능·데이터·API 범위 도출. 근거는 아래 영역별 표에 연결.
- [x] 목록·소통·탐색·공유의 DB/API 상세와 작성·규칙 체크리스트 작성.
- [x] 별도 계약 검토·발견 사항 수정·영향 항목 재검토. LC-R1~R4에 범위·조치·한계를 기록했다.
- [x] 링크·JSON·ID·진행 상태·변경 범위·파일 보존 검사. 최종 결과와 완료 제한은 LC-R4/LC-R5에 기록.

**콘텐츠 후속 판정(당시 기록) — 2026-12-04, 입력 HEAD `571908f`:** CA-T01/T08의 현재 파일·명령 수명과 CA-P02의 제한된 복구 계약을 보완·재검토했다. CA-P03은 현재 공유 카드 범위를 해소했으며 Unsplash 영속 오프라인 허용만 공급자 확인 잔여다. 콘텐츠 작성17/17·계약 대조16/17, CA-F17은 미체크다. [후속 검토 기록](#content-followup)이 최신 판정이며 실제 환경 검증·제품/DB 변경·커밋은 미수행이다.

**최초 작성 당시 — 콘텐츠·카탈로그·사진/파일(2026-12-04, HEAD `5405fd5`):** 19개 테이블·17개 API를 작성하고 별도 대조 검토했다. 콘텐츠 기능은 작성17/17·계약 대조14/17,3행은 기술/공급자 조건부다. 아래 계정의12/12·11/12는 계정 영역의 판정이며 새 영역의 완료 수치가 아니다. 새 영역은 [진행 항목](#content-assets-progress)에 작성·검토를 구분해 기록한다.

기준일: 2026-12-04 · 최초 시작 HEAD: `5b1cb46` · 이번 대조 HEAD: `f5fafbf` · 상태: U01~03 분류 정정·영향 항목 재대조 완료. 작성12/12·기능 계약 대조11/12, SET-002의 P01 기술 상세 미완료. 이전 R1~R9는 당시 기록이다.

이번 범위는 계정·프로필·온보딩·표시/읽기 설정·인증 연결의 문서 설계다. 전체 상세 설계·DDL/OpenAPI 통합·제품 구현·실제 DB/공급자 검증은 완료하지 않았다. 작성과 기능 대조, 규칙 준수 검토는 각각 근거가 있을 때만 체크한다.

## 작업 중 진행

- [x] Git 시작 상태와 기존 문서 위치 확인: `main`, `5b1cb46`, 미커밋 변경 없음. 시작 파일 1,320개 SHA-256 기록.
- [x] 기준 문서·개발 규칙·FE·Medium 대조 및 범위/의존성 정리. 아래 상세 근거 표를 작성 중이며 미결정 분기는 별도 유지한다.
- [x] 공식 공급자 자료 확인과 실제 설정 미확인 경계 기록. Supabase 공식 Auth/OTP/identity/signOut 자료 확인; 실제 프로젝트는 미접속이다.
- [x] DB 컬럼·제약·인덱스와 API JSON·오류·상태 전이 작성. 외부 연결 handoff·일부 초기 계정 정책은 조건부 초안으로 명시.
- [x] 요구사항/기능/데이터/API 양방향 문서 검토 및 보완. 기능 계약3개 미확정은 아래 미체크 유지.
- [x] 규칙 준수 별도 검토 및 예외·후속 검증 기록. 25행 중23행 문서 반영 확인,2행 이번 범위 비대상.
- [x] 수정 후 재검토, 링크·ID·JSON·파일 보존 검사. 아래 최종 결과 참조.

## 검토 운영

설계 변경으로 이전 판단이 달라지면 해당 검토를 미완료로 다시 열고, 발견 원인·영향·조치·재검토 근거를 기록한다. 후속 환경 검증을 문서 체크로 대신하지 않는다. 기능별·규칙별 표와 실제 검토 기록은 작성 과정에서 이 문서에 추가한다.

작성 중 발견: OTP 5분·예시 계정 이름·가입 월은 fixture이며 운영 값으로 채택하지 않는다. Supabase local signOut의 로컬 선삭제는 현재 FE의 실패 시 세션 유지와 다르므로 adapter 순서를 별도로 설계한다. U01~03을 사용자 결정 대기로 분류한 것은 근거 확인 부족이었다. 현재 FE·공식 Medium·Supabase 자료를 대조해 정정하며 후속 기술/실제 환경 과제와 구분한다.

## 기능별 작성·대조

R7 재개 이력: AUTH-004/005/006·SOC-001·READ-002·SET-001과 API-WRITE/API-COMPAT/BE-TX/DB-SCHEMA/FRONT 상태 규칙을 미완료로 열었다. 첫 편집 기준·재시도 총예산·replay 검증 순서·연결 동시성을 보완하고 R8/R9에서 재대조해 체크를 복구했다. 당시 기능12행 판정은 작성12/검토9였다. 현재 판정은 아래 기능표와 R10 이후 결과를 따른다.

R5 추가 검토에서 AUTH-004·SOC-001·READ-002·SET-001과 API-SEC·API-WRITE·BE-TX-001/002/004 검토를 다시 열었다. 공급자 장애 시 작업 복구, 대기 중 쓰기의 버전 재사용,401 재시도의 계정 결속을 보완한 뒤 R6에서 재대조해 해당 체크를 복구했다. 당시 AUTH-001/002·SET-002는 미체크였다. R1~R9의 기록·수치는 과거 결과로 보존하며 최신 분류/판정은 R10 이후를 따른다.

원본: [상세 목차](../AGENT/DESIGN/DB_API_DETAIL.md), [계정 상세](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md), [근거 파일](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#evidence). 아래 `작성`은 미결정 영향까지 문서화한 상태다. `검토`는 현재 근거로 완결된 기능 계약의 대조이며, 일부 분기 미정은 체크하지 않는다. 실제 환경 실행은 모든 행에서 미수행이다. F번호는 기존 Medium 흐름 ID, 코드명은 연결된 근거 절의 파일이다.

| 요구사항·기능 | 테이블 / API | 상세 링크 | 작성 | 검토 | FE·Medium·기존 문서 근거 / 발견·조치·잔여 |
| --- | --- | --- | --- | --- | --- |
| REQ-AUTH-001 가입·로그인 | DB-ACC-01/02 / ACC-001/002, Auth N01 | [인증](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#auth) | [x] | [x] | FB-R1/R2: Facebook 제외 후 가입 Google/Apple/Email·로그인 Google/Apple/X/Email로 재대조. R10/R11의 이름 오류·Signup/Login 분리 계약 유지. FE 선택지 제거·실제 Auth 실행은 후속 |
| REQ-AUTH-002 이메일 코드 | DB-ACC-01/02 / ACC-002, Auth N01 | [초기화](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-002) | [x] | [x] | R10/R11 대조: createEmailAttempt/emailAuthSource·F52·공식 Medium 로그인·Supabase OTP 대조. Login 미가입 자동 생성 없음/Signup 분리, fixture allowlist 제외. 실제 템플릿/오류 매핑·기기 검증은 P02/E01 |
| REQ-AUTH-003 원래 맥락 복귀 | DB-ACC-01 / ACC-001 | [조회](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-001) | [x] | [x] | createAuthStore·AUTH-003. 취소 유지·로그인 후 자동 변경 재실행 없음·늦은 결과 격리 |
| REQ-AUTH-004 로그아웃·복원 | DB-ACC-01/02, NOT 인계 / ACC-001/002 | [인증/로그아웃](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#auth) | [x] | [x] | createAuthStore.test·F61·AUTH-004. local 선삭제 충돌 보완, 외부 revoke 불명 구별. R5/R6:401 재시도 session_id/revision 결속 대조. P03/E01 실제 SDK·기기 검증 별도 |
| REQ-AUTH-005 온보딩 진행 | DB-ACC-03, CAT/COM 참조 / ACC-005/006 | [전이](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-006) | [x] | [x] | onboarding source/session/test·F53/54·AUTH-005. same-step 시작·flags·관심사 부분성공·추천0·미구매완료, T-PORT 실제 관계 잠금 인계 |
| REQ-AUTH-006 알림 선택 | DB-ACC-03, NOT 참조 / ACC-005/006 | [전이](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-006) | [x] | [x] | OnboardingScreen/test·F53·AUTH-006. enabled/denied/skipped, OS 오류는 Retry/Skip, 선택≠기기등록≠발송 |
| REQ-SOC-001 프로필 편집·표시 | DB-ACC-02, AST/CAT 조회 / ACC-003/004 | [프로필 Save](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-004) | [x] | [x] | profileValidation/editor/store/photo·F55~57·SOC. 50/160·대명사·자식Done/Save·제출후Close·사진참조 atomic. R5/R6:유실 뒤 대기 편집과 다른 기기 변경을 구분. 공개 전체 DTO는 DIS/AST 후속 |
| REQ-READ-002 기본 설명 수준 | DB-ACC-05 / ACC-007/008 | [기본 수준](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-008) | [x] | [x] | DefaultLevelSheet/store·READ-002. 본문 임시값과4개기본값·Close후저장·가상0→1. R5/R6:기준값을 잃은 대기 Save의 자동 덮어쓰기 금지. Medium 미수록인 자체 요소 |
| REQ-SET-001 표시 설정 | DB-ACC-04 / ACC-009/010 | [전체 저장](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-010) | [x] | [x] | displayTypes/store.test·F24/F62·SET-001. 초기GET중patch·5필드snapshot·테마상속·하이라이트미삭제. R5/R6:원래 편집 기준으로 충돌 없는 필드만 병합, 충돌은 재확정 |
| REQ-SET-002 계정·관계 설정(Facebook 제외) | DB-ACC-01/02 / ACC-001/003; NOT/COM·AUTH-004 연결 | [현재 계정 메뉴](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#account-settings) | [x] | [x] | FB-R1에서 재개 후 SettingsExtrasScreen account 분기·SettingsScreen·COM-001/003/004/006과 대조. Facebook 분기는 N/A, FE 제거는 미실행. 기존 P01 미체크를 외부 연동 성공으로 승격한 것이 아님 |
| REQ-SET-003 외부 안내 | 추가 테이블/API 없음 / N03 | [비서버](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#non-server) | [x] | [x] | SettingsExtras·F58·SET-003. 내부안내→명시적외부열기·허용목적지·오류·복귀, 운영URL은출시후속 |
| REQ-SET-004 More controls | 추가 테이블/API 없음 / N03, MEM-002 | [비서버](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#non-server) | [x] | [x] | SettingsExtras·F58·SET-004. OS앱/알림/아이콘진입·혜택조건, 계정삭제기능추가없음 |

**현재 문서 판정:** Facebook 제외 후 적용 기능 작성12/12·기능 계약 대조12/12. AUTH-001·SET-002는 FB-R1/R2로 재검토했고 Facebook 전용 분기/P01은 비대상(N/A)이다. 유효10개 API·5개 테이블과 보관3개 API·2개 테이블을 구분한다. 계정 전체 구현 준비 완료 또는 실제 연동 통과로 표시하지 않는다.

## 공통 품질 대조

NFR-001~009 각각 [품질 대응표](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#quality)의 유효10개 API/5개 테이블 적용·후속 시나리오를 유지한다. 인증/소유권, 영속/임시, 멱등/충돌, 취소/재진입, 파일수명, 플랫폼, 추적/비밀, 성능/복구, 증거구분을 연결했다. **문서 적용 대조9/9, 실제 환경 검증0/9**이며 Facebook/P01 분기는 범위 제외다. 아래 R1~R11의 공급자 조건부 기록은 변경 전 이력이다.

## 규칙 준수 체크리스트

각 행의 `문서 반영 확인`은 구현의 준수 검사 통과와 다르다. 규칙 원문은 [COMMON](../AGENT/SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md), [API](../AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md), [QUALITY](../AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md), [BACKEND](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md), [TX](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md), [Kotlin](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/KOTLIN_SPRING.md), [DB](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md), [Supabase](../AGENT/SOFTWARE_AGENT/DB_AGENT/SUPABASE_SETUP.md)를 읽고 대조했다.

| 규칙 ID/절 | 적용 이유 | 반영 위치 | 준수 검토 결과·근거 | 예외·미해결/비대상 이유 |
| --- | --- | --- | --- | --- |
| ENG-RULE-001/002 | 지시 우선·규칙 예외·상태 | ACCOUNT §1/19/22 | [x] 현재 전체 재현이 초기 Google/MVP 예시보다 우선, 조건부·실제 미검증 표시 | 규칙 위반을 숨기는 예외 승인 없음 |
| ENG-DESIGN-001 | 선택 이유·대안·영향 | §19 D01~15 | [x] R11: U01~03 근거 보충/분류 정정·현 FE 유지와 최신 Medium 차이·identity linking 기술 대응의 이유/영향 대조. 기존 D01~15 유지 | P01 기술 상세·P02/E01 실행 검증 잔여 |
| API-SPEC-001 | 기능과 상세 계약 | §6~18 | [x] 기능/DB/API/FE·JSON·실패·수용 연결 | ACC-011~013 handoff는 조건부이며 미완료 명시 |
| API-SEC-001, BE-SEC-001 | 본인·JWT·안전 오류 | §2/4/6/17 | [x] R6 재대조: sub/owner·401 세션 결속·타인작업404·민감원문미노출 | E01 실제 토큰/키설정 미검증 |
| API-WRITE-001, BE-TX-003 | 유실·중복·동시수정 | §2.1/2.2/5/17 | [x] R9 재대조: 첫 편집 기준·receipt 우선 검증·CAS·재시도 총예산·외부결과조회 | 계정4종 receipt는 후속 T08 계약으로 해소. Facebook P01 수명은 별도 |
| API-LIST-001, BE-QUERY-001 | 단건조회·권한·인덱스 | §2/3/7~17 | [x] 검색/정렬/페이지 N/A 이유, PK/unique/worker partial 근거 | 공개 목록/검색 전체 계약은 다른 영역 |
| API-COMPAT-001 | 기존 FE mock→실제 DTO | §2.1/6/19 | [x] R9:첫 편집 version 전달·WriteResult ID/결과 불명·온보딩 완료 replay·과거 연결 결과 대조 | 아직 제품 코드 변경 안 함, 통합 OpenAPI 후속 |
| BE-ARCH-001/002 | 모듈·계층·교체 경계 | §5 | [x] account application TX·Auth/assets/community public port·repository 격리 | 실제 모듈/port 구현은 후속 |
| BE-TX-001/002/004 | 원자성·외부호출·복구 | §5/17/21 | [x] R9:DB와Auth/Storage 분리·claim/접수 후 중복 재확인·관찰 token·종결 불변·부분follow보존 | PG/공급자 실행은 E01/02 |
| BE-KT-001/003 | 빌드·Spring실행·설정 | §5/22 | [x] 설계 경계 반영, 실행 검증 비대상 | 문서 작업에 Gradle/DB설치 안 함; 실제 버전·connection budget은 초기화 단계 |
| BE-KT-002 | 타입·상태·NULL | §2/3/6 | [x] Kotlin Long/JS안전정수·enum·nullable·조건부결과 | 코드 컴파일은 비대상 |
| BE-DOC-001 | 클래스/함수 한글 주석 | §5/19 | N/A 코드/클래스/함수 미작성 | 구현 때 한글 한 문장·한 줄 규칙 적용 |
| BE-PIPE-001~004 | 수집/생성/발행 파이프라인 | §1/19 D01 | N/A RSS/AI를 이번 영역에 추가하지 않음 | 문서는 읽었으며 현재 범위 예시로 강제하지 않음 |
| DB-MODEL-001/DB-AUTH-001 | 소유권·Auth수명 | §3/4/5 | [x] 앱 UUID·Auth PK FK·사진참조·권한/집계 원본분리 | 삭제/보존 새 정책 미정, RESTRICT가무기한보존승인아님 |
| DB-SCHEMA-001 | 컬럼타입·키·제약·시각 | §2/3/6 | [x] R9:7테이블+receipt·observation_token UUID/비null·API 연결 version 분리·DB/DTO수치대조 | 실제CHECK/DDL실행 E02 |
| DB-DOC-001 | 테이블/컬럼 한글 한 줄 주석 | §3 | [x] 각 역할/의미를 COMMENT 원문으로 작성 | SQL COMMENT 적용 검사는 DDL후속 |
| DB-INDEX-001/DB-MIG-001 | 조회근거·재현 가능한 배포 | §3/22 | [x] PK/unique/partial조회근거, migration생성/적용하지않음 | 실행계획·통합migration·롤백검증후속 |
| SB-CONFIG-001/SB-DB-001 | 실제연결과문서분리 | §5/20/22 | [x] 미접속·최소권한·환경변경없음 | 프로젝트/SSL/접속예산/backup는 E01/02 |
| SB-AUTH-001/SB-FILE-001 | Auth와파일외부계약 | §4/5/20 | [x] R11: Auth 원본/앱 snapshot·Login/Signup 옵션·초기화 실패 경계·공식 출처/날짜 대조. 사진참조 경계 유지 | P01~03·T-PORT 실제실행미검증 |
| QLT-WORK-001/QLT-LOOP-001 | 범위/추적/재검토 | 본 체크리스트·실행계획 | [x] 시작상태·발견/수정·재개·10단계/과거9단계분리 | 마지막 파일검사 결과는 아래 추가 |
| QLT-TEST-001/002/GATE-001 | 의미 있는 검증·격리 | §21/22·검토기록 | [x] 문서JSON/링크/소유권대조와후속PG테스트분리 | 제품무변경으로FE/BE전체테스트미실행;과거통과재사용없음 |
| QLT-OPS-001/DONE-001 | 진단/완료증거 | §2.2/21/22 | [x] requestId·retry·비밀미노출·환경잔여보고 | 수치기술초기값을운영성능달성으로표현안함 |
| UXUI README/MEDIUM_REFERENCE 기준·화면조사 | 관찰/채택/미확인 분리 | §1/20 | [x] FE행동+보관ANALYSIS+관련PNG표본대조 | Gummble재조사·전수픽셀비교미실행 |
| FRONT ARCHITECTURE/STATE_AND_DATA | store·화면·source·수명 | §2.1/4/7~17 | [x] R11: 기존 오류/입력 보존·시도 격리·provider 재시도와 bootstrap 재시도 경계 대조. 편집 기준/세션revision·Close 뒤 저장·늦은결과격리 유지 | store/adapter실제변경후관련테스트필요 |
| FRONT CODE_CONVENTIONS/MOBILE_UI_AND_PLATFORM/TESTING_AND_DELIVERY/PERFORMANCE_AND_SECURITY | 필드명·폼·기기·증거 | §2/4/18/21 | [x] UTF-16/codepoint·허용callback·보안저장·플랫폼별후속 | 레이아웃/코드주석/빌드검사는제품무변경으로비대상 |

<a id="review-log"></a>

## 별도 검토·수정·재검토 기록

| 차수 | 실제 범위·근거 | 발견·보완 | 재검토 결과 |
| --- | --- | --- | --- |
| 작성 중 대조 | REQUIREMENTS 12기능+NFR9, FUNCTIONAL AUTH/SOC/READ/SET/COMMON, DATA_MODEL account, API-ACC-001~013, FOUNDATION 본문/구성/저장/추적, COMMON/BACKEND/DB 전체 규칙, 관련 FE본문/테스트·Medium분석 | mock OTP5분/이름/가입월을운영정책과분리;무행설정v0·Facebook미확인null·전체snapshot·사진참조/후속port 반영 | 문서 근거 확인. 제품/공급자 미정 U01~03/P01~03은 체크 미완료로 유지 |
| R1 독립 계약 검토 | 상세 초안 작성 후 DB↔DTO, receipt 순서, FE Save/Close/재진입, 온보딩전이표를 다시 읽음 | 같은명령 동시 도착 시 두 번째가 lock 대기 후 version409가 될 빈틈 발견. §2.1 잠금 후 receipt 재조회 추가 | 완료명령 replay를 CAS/terminal검사보다 먼저 처리하도록 재대조. 실제경쟁테스트는AC06/E02 |
| R1 공급자/범위 검토 | 공식 JS signOut·Auth REST·identity linking, F52/F53/F58, 기존REQ-AUTH-004 | local 선삭제와FE실패보존 충돌, OTP재사용불가, identity마지막수단제약·연결의미미정,새계정이름/로그인미가입분기 발견 | §4 REST확인→로컬정리 기술안·candidate격리·U01~03/P01~03 기록. 미확정을기능검토통과로표시안함 |
| R1 진행·원본 역대조 | 실행계획·COMMON흐름·후속백로그·foundation후보 | 7/9/10단계 혼재 및onboarding accountKind 중복보관가능성 | 현재10단계+과거9단계보존, AppUser원본/진행조회파생으로정리;확인한기존설계의미유지 |
| R2 타입·시간·복구 재검토 | 7개 컬럼표↔13개 요청/DTO↔공통 오류·transaction·worker 설명 | public_metadata DB형식CHECK 설명 부족, 검증시각이 최초행생성보다앞설수있음, pending의next_check_at 기본null이면회수누락, 잠금전transaction시작시각을updated_at으로사용하면역전가능, INITIAL_NAME_REQUIRED 공통오류행누락 | §2/3에 잠금후DB시각/단조값·JSON제약·verifiedAt조건·pending스케줄 명시, 오류표 보완. 해당 기능/규칙을 R4에서 재대조 완료 |
| R2 원본 이미지/공식자료 | F52-04/F53-07/F56-06/F58-02 PNG직접확인, SupabaseOTP/signOut 및 PostgreSQL문자열공식본문 재확인 | F53 업데이트환영문구를신규전용증거로혼동하지않도록구분,공식문서와실제DB버전분리 | §20 관찰화면ID/한계·PostgreSQL출처추가. FE/기능명세의채택결정 유지 |

## 변경에 따른 재개 기준

재현 범위/공식 근거 변경→REQ-AUTH-001/002·SET-002 및 ACC-002/011~013·DB-ACC-06/07의 영향 항목 재개. U02 이름 화면을 범위에 추가할 경우 현 FE·기능·상세를 함께 재검토한다. P01 handoff 변경→연결/보안/외부TX 재개. assets/community상세→SOC-001/AUTH-005·T-PORT 재개. T08확정→모든계정쓰기·API-WRITE/BE-TX-003 재개. SDK/provider변경→AUTH-004·SB-AUTH·기기검증 재개. 이전 체크는 변경 영향 검토가 끝날 때까지 해제한다.

R3 재개: onboardingSource 원문을 다시 대조해 notifications 전진에는 기존 선택이 있어도 이번 요청의 notificationChoice가 필수임을 확인했다. AUTH-005/006 검토를 다시 열었고 상세 입력표를 수정했다. 기존 step 비nullable DTO와 새 eligible/step=null, 사진 Asset 참조, selectedTopicIds 전달 차이도 adapter 소비자 표로 명시했다. 이때 AUTH-005/006 체크를 해제하고 집계를 잠정 무효화했다. 아래 R4에서 재검토 후 다시 체크하여 최종9/12로 복구했다.


### R4 최종 범위 검토

R3 수정 이후 onboardingSource의 실제 전이표·notifications 전진 입력, profileValidation의 NFC/공백/길이/제어문자, displayTypes의 기본값/enum/80~200 경계를 다시 대조했다. DB-ACC-01~07의 타입·NULL·기본값·FK/unique/check·조회 인덱스와 DTO/쓰기 입력을 역대조하고, 잠금 후 receipt 재조회·시각 하한·외부 호출 분리·사진/팔로우 원자성·미확정 작업 복구와 adapter 소비자 표를 확인했다. 이 **확인 범위에서는 추가 설계 보완사항이 발견되지 않았다**. U/P/T/E의 미해결을 해소했다는 뜻은 아니다.

- 작성12/12(조건부 포함), 완결된 기능 계약 대조9/12, 공통 품질의 문서 적용 대조9/9.
- 규칙25행 중23행 문서 반영 확인,2행 비대상(제품 코드 주석·RSS/AI 파이프라인). 실제 환경 검증은 미수행이다.
- 7개 DB ID·13개 API ID가 기존 후보와 일치하며 중복 없음. 38개 JSON 블록 파싱과 정상 응답의 버전/enum/operation결과 조건을 검사했다. 의도적으로 잘못된 요청6개는 각 설명한 형식/중복/최소개수/enum/간격/type 위반과 대조했다.
- 변경 문서의 로컬 링크·앵커 검사, Git diff whitespace 검사, 시작 SHA-256 대비 파일 보존 검사를 수행했다. 검사 스크립트와 결과는 저장소 밖 임시 폴더에 두었으며 실행 근거의 요약을 이 문서에 남긴다.
- 최종 기계 검사: 로컬 링크/앵커2,936건 오류0, JSON38블록 파싱 오류0, 의도적 실패 요청6개 조건 대조, DB7/API13 ID 검사 통과. 신규3문서 UTF-8/후행 공백 검사 및 기존 서비스9단계 표의 Git 원본 대비 내용 보존 검사도 통과했다. 기능 체크 행12개/검토 체크9개를 기계 집계했다.
- FE·medium·Web·환경변수·실제 Supabase 설정/DB는 변경하지 않았다. 시작1,320파일 중 삭제0, AGENT/TODO 밖 변경0, HEAD 유지·커밋 없음. DDL/OpenAPI 통합·FE/BE 실행 테스트·native/provider 연동은 이번 검사에 포함하지 않았다.

### R5 추가 검토·발견·조치 — 2026-12-04

이번 재검토 시작 상태는 이전 문서 작업의 미커밋16파일을 포함한다. HEAD `5b1cb46`과 시작1,323파일의 SHA-256을 별도로 기록하고 기존 변경을 보존했다. 위 R4의 ‘미커밋 없음·1,320파일’은 최초 작성 시작 시점이며 이번 검토 시작 상태가 아니다.

| 발견 | 실제 근거·영향 | 수정·재검토 기준 |
| --- | --- | --- |
| 401 재시도가 새 로그인 계정의 bearer를 사용할 여지 | 공통 재시도 문구는 동일 명령을 요구했지만 전송 전 인증 수명 결속이 빠졌다. FE auth revision·owner 격리는 응답 폐기만으로 요청 오발송을 막지 못한다. | ACCOUNT §2.1/2.2, adapter 표·D13·AC14. issuer/sub/userId/session_id/revision 캡처와 refresh 전후 검사; 같은 세션 토큰 갱신만 동일 명령 재전송. A→B·A 재로그인은 자동 재실행 금지 |
| 대기 중 전체 snapshot이 다른 기기의 변경을 덮을 여지 | profile/reading/display store의 최신 대기 저장과 제출값 동등성 검사를 서버 WriteResult에 그대로 적용할 수 없다. 첫 응답 유실 뒤 다른 기기의 v3을 읽고 오래된 payload에 v3만 붙이면 CAS도 통과한다. onboarding session의 step 동등성 검사도 정상 replay를 실패로 오인할 수 있다. | §2.1·adapter 표·D13·AC13. 편집 기준 snapshot/변경 필드를 보존하고 타기기 변경은 재확정 또는 충돌 없는 필드 병합. current/appliedVersion 구분, 온보딩의 최신 단계/완료 반영. same-step 명령은 미변경 Save 생략과 구분 |
| 공급자 장애가 진행 작업 ID 복구까지 막음 | ACC-011은 외부 확인 실패 시 전체 실패했으나 앱 재시작은 이 API의 activeOperationId에 의존했다. DB-ACC-07/ACC-013은 외부 확인 없이도 작업 조회가 가능하다. API 윤곽의 ‘false 성공 금지’는 유지해야 한다. | §6/17·D12·AC15. DB 작업 발견을 우선하고 verified/pending/unavailable을 명시.200을 연결 성공으로 오인하지 않으며 null/v0·activeOperationId·오류 code 조합을 정의.404 재접수도 원래 승인 payload가 있는 경우로 제한 |
| worker 잠금 순서·상태 종결·폴링 역행 조건 부족 | DB-ACC-07의 lease만으로 접수 transaction과 worker의 잠금 순서 또는 외부 중복 호출 방지가 보장되지 않는다. 요청이 겹치면 terminal 뒤 늦은 pending이 도착할 수 있다. BE-TX-002/003과 대조했다. | DB-ACC-07·§5/17·AC16. AppUser→ExternalConnection→ConnectionOperation으로 통일, claim 뒤 외부 호출, 유효 lease만 DB 반영. 상태 전이표·종결 불변·단일 폴링·늦은 응답 폐기. 외부 재실행·미복귀 회수는 P01 미완료 유지 |
| 가입 초기 이름의 필수 조건·검증 출처 혼동 | bootstrap은 가입 화면/공급자를 증명하는 입력이 없는데 initialName을 이메일 가입에 조건부 필수처럼 설명했다. 수정 가능한 Auth metadata를 공급자가 검증한 실명처럼 해석할 여지도 있었다. | §8. 이메일 가입 화면에서 필수, API에서는 선택으로 구분. 제공한 값은 검증하고 신규의 이름 후보 부재는 U02 그대로 보류. 기존 계정의 이름을 초기화 입력으로 덮지 않으며 표시 이름을 권한 증거로 사용하지 않음 |

공식 Supabase sessions/JWT claims와 PostgreSQL 명시적 잠금 문서를 확인하고 ACCOUNT §20에 출처·확인일을 추가했다. Medium Settings/Logging out 보관 분석은 Connect 메뉴·Cancel/Confirm만 관찰했고 연결·동의·해제 결과는 수록하지 않았음을 재확인했다. U01을 추정으로 닫지 않았다. 기존 F52~62 이미지 검토 기록은 과거 근거로 보존하며 이번 검토에서 새 이미지 전수 검사를 수행했다고 표시하지 않는다.

### R6 수정 후 재검토

R5 수정 후 공통 쓰기·오류, DB-ACC-01~07, bootstrap/온보딩, Connection DTO·ACC-011~013·adapter·AC13~16을 다시 대조했다. 실제 FE의 `createProfileStore`, `createReadingSettingsStore`, `createDisplaySettingsStore`, `createOnboardingSession`, `accountConnectionSource`, `SettingsExtrasScreen`, auth 타입/세션 수명과 연결했고, API 윤곽의 소유권·false 성공 금지·현재 연결/과거 작업 구분 및 BE-TX-001~004 원칙과 충돌하지 않는지 확인했다.

재검토 중 같은 Connection version에서도 verifiedAt 외에 activeOperationId/verification이 바뀔 수 있음을 더 명시했다. 이는 connected 저장 버전과 조회 메타데이터의 구분이며 DB에 중복 저장하는 새 상태가 아니다. version0/null·pending/작업 ID·unavailable/오류 code의 조합을 JSON 예시와 재대조했다. 또한 onboarding의 same-step과 저장 replay 결과 해석을 명시해 제출 step이 현재 step과 반드시 같아야 한다는 오해를 제거했다. 이 보완 이후 **위에서 실제 확인한 문서·코드 범위에서는 추가 보완사항을 발견하지 않았다**. 실제 네트워크·DB 경쟁·provider 성공을 검증했다는 뜻은 아니다.

- 작성12/12(조건부 포함), 기능 계약 대조9/12. AUTH-001/002·SET-002의 제품/공급자 분기는 미완료 유지. 품질 요구9개의 문서 적용과 규칙25행 중23행 반영·2행 비대상은 그대로다.
- 정상/실패 JSON40블록, 의도적 실패 요청6개, DB7/API13 ID를 검사했다. Connection의 검증 결과/nullable/작업 ID 조합과 WriteResult·작업 결과 조건을 추가 검사했다.
- 최종 기계 검사: 로컬 링크/앵커2,937건·JSON40블록 오류0, 의도적 실패 요청6개 및 DB7/API13 ID 검사 통과. 기능 행12/작성12/검토9를 집계했다. UTF-8/후행 공백·Git diff whitespace 검사 통과. 이번 시작1,323파일 중 삭제0·허용한 두 문서 밖 변경0·신규 파일0·HEAD 유지. DDL/OpenAPI 통합·FE 테스트 실행·iOS/Android·Supabase 연동은 이번 검증에 포함하지 않았다.
- 이번 재검토의 수정은 `AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md`, `TODO/DB_API_DETAIL_CHECKLIST.md` 두 문서다. 기존16파일의 미커밋 작업을 보존했으며 제품 코드·환경·실제 DB 변경과 Git 커밋은 없다.

### R7 반복 검토·발견·조치 — 2026-12-04

시작 HEAD `5b1cb46`, 기존 미커밋16문서와1,323파일 SHA-256을 새로 기록했다. R5/R6를 그대로 통과 처리하지 않고 첫 편집→저장·응답 유실→주변 상태 변경·외부 확인의 동시 도착 경로를 다시 대조했다.

| 발견·근거 | 영향·조치 | 재대조 위치 |
| --- | --- | --- |
| 첫 Save의 기준 version 전달 누락. ProfileEditorSheet는 initialProfile로 draft를 만들지만 store.save에는 fields만 전달하고, DefaultLevelSheet도 initialLevel만 보관한다. 기존 상세는 주로 대기 명령의 기준값을 다뤘다. | 최초 편집부터 snapshot/version을 함께 전달하도록 adapter 계약 보완. 편집 중 캐시만v2가 된 경우 v1초안에v2를 자동 부착하지 않음. 명시적 재확정과 자기 저장 성공 뒤의 추가 편집을 구분 | ACCOUNT §2.1·adapter·D14·AC17; SOC-001/READ-002/SET-001 |
| 재전송의 상태 검증 순서가 부분적으로만 명시됨. onboardingSource는 receipt를 현재 step/완료보다 먼저 확인하지만 상세의 조건부 필드·follow/asset 검증을 먼저 적용할 여지가 있었다. | 정적 형식/인증과 현재 업무 상태 검증을 분리. 기존 성공은 새 단계/관계/파일 상태로 다시 거절하지 않음. 연결 접수도 잠금 후 동일 operation 재확인 및 기존 작업 조회를 공급자 설정 검사보다 먼저 수행. 응답 ID/DTO 불일치도 결과 불명으로 분리 | §2.1/12/17·AC18. 온보딩 완료 뒤 옛 성공의 replay.current=complete JSON 추가 |
| 401·일시 장애·HTTP library·poll 재시도의 중첩 상한이 모호함. BE-TX-003은 소유 계층과 전체 예산을 요구한다. | 업무 adapter가 GET 총3/쓰기 총2회를 소유하고401 재전송도 포함. 요청30초/자동 묶음60초 초기 deadline·Retry-After 하한·DB 실행 요청당2회·poll 별도 중첩 금지 명시. OTP/외부 실행은 P01~03 별도 | §2.2·D14·AC19. Close와 계정 전환의 수명은 R8에서 추가 대조 |
| 연결 확인에서 같은 version/밀리초 verifiedAt이 반복되면 오래된 관찰을 구분하지 못함. ACC-012에는 과거 성공으로 connected를 바로 갱신하는 문구도 남아 있었다. | DB-ACC-06에 내부 observation_token UUID를 두고 모든 검증 상태 반영 때 교체/비교. API의 연결 version과 분리하며 최초 무행 경쟁도 구분. 과거 operation 성공은 최신 연결 표시와 분리해 ACC-011로 확인 | DB-ACC-06·§17·D15·AC20. DB7/API13 유지; 제품/인증 token 추가가 아님 |
| FOUNDATION에 ‘현재 추가 사용자 결정 없음’이 남아 계정 상세 U01~03과 충돌함 | 2026-12-03 당시 판정으로 명시하고 이후 식별한 계정 미정3개와 현재 체크리스트 연결. 과거 검토 기록 보존 | DB_API_FOUNDATION 공식 확인/제품 결정 절. 제품 정책을 새로 확정하지 않음 |

FE 기능 근거는 위 editor/sheet/store 본문, onboardingSource의 receipt 우선 처리, onboarding.test의 완료 뒤 중복 재요청, profile store 테스트의 늦은 조회/잘못된 응답/최신 제출 보존을 직접 읽어 대조했다. 테스트 실행 통과로 기록하지 않는다. 요구사항·기능 명세 AUTH-004~006/SOC-001/READ-002/SET-001~002, BASE-03/04 및 API-WRITE-001/BE-TX-001~004와 연결했다. 기존 Medium 분석의 화면/동작 범위를 유지하며 이 서버 동시성 계약이 Medium 내부 구현을 관찰한 결과라고 설명하지 않는다.

### R8 보완 후 경계 재검토

- 화면 Close와 인증 세션 종료의 범위를 재대조했다. 닫기만으로 이미 제출한 쓰기의 계정 store 처리까지 중단하는 오해를 없애고, 화면 조회/poll 종료와 계정 변경 시 자동 재전송 금지를 분리했다. OS 백그라운드 중단은 결과 불명으로 복귀 확인한다.
- 온보딩의 version0은 저장행이 아닌 가상값이므로 시작 전 flags 변경을 동일 저장 version 오류로 처리하지 않도록 구분했다. 저장한 flags는 계속 고정이고 새 제품 표시 정책은 추가하지 않았다.
- 관찰 token의 컬럼 타입/NULL/생성·교체 규칙과 ACC-011/worker 저장 경로, 기존 AppUser→ExternalConnection 잠금 순서, no-store/외부 호출 분리를 대조했다. 실제 공급자 callback·lease 회수 검증은 P01/E02에 유지한다.

### R9 최종 대조·검사 결과

R8 이후 아래 순서를 다시 읽어 현재 계약을 추적했다: v1 첫 편집→캐시v2→Save 충돌, 자기 저장 후 추가 편집, 성공한 명령→주변 상태 변경→동일 ID replay,401→refresh→503의 총2회, 화면 Close→계정 store 결과 확인, 같은 시각의 두 공급자 관찰→token 불일치, 과거 연결 성공v2→현재v3, 온보딩 가상v0→최초 저장/완료. 이 확인 범위에서 **추가 문서 보완사항을 발견하지 않았다**. 사용자 결정과 실제 환경 검증을 해결했다는 의미는 아니다.

- 기능 작성12/12(조건부 포함), 기능 계약 대조9/12. 기존 AUTH-001/002·SET-002 미정 분기는 그대로 보류. 규칙25행 중23행 문서 반영·2행 비대상, 공통 품질9개의 적용 범위 유지.
- JSON41블록 파싱·의도적 실패 요청6개·DB7/API13 ID 검사 통과. API 윤곽과 상세의13개 method/path가 모두 일치하며 중복 없음. 온보딩 예시3개의 eligible/started/completed 조건과 작업 예시3개의 failureCode/result 조건도 검사했다.
- 로컬 링크/앵커2,939건 오류0, UTF-8/후행 공백·Git diff whitespace 검사 통과. 시작1,323파일 대비 삭제0·허용한3문서 밖 변경0·신규 파일0·HEAD 유지. 이전 미커밋 작업을 보존했다.
- 이번 변경은 ACCOUNT.md, DB_API_FOUNDATION.md, 본 체크리스트3문서다. 제품 코드·환경변수·실제 Supabase/DB·Git 커밋은 변경하지 않았으며 DDL/OpenAPI·native/provider 실행은 검증하지 않았다.

### 최초 작성에서 변경한 문서 — R1~R4 기록

신규3개: `AGENT/DESIGN/DB_API_DETAIL.md`, `AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md`, `TODO/DB_API_DETAIL_CHECKLIST.md`.

기존13개: `AGENT/README.md`, `AGENT/PROJECT_SCOPE.md`, `AGENT/SOFTWARE_AGENT/README.md`, `AGENT/SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md`, `AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md`, `AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md`, `AGENT/DESIGN/API_OUTLINE.md`, `AGENT/DESIGN/DB_API_FOUNDATION.md`, `AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md`, `TODO/DB_API_FOUNDATION_CHECKLIST.md`, `TODO/FE_MEDIUM_BACKEND_HANDOFF.md`, `TODO/FE_MEDIUM_PARITY_BACKLOG.md`, `TODO/MEDIUM_PARITY/EXECUTION_PLAN.md`. 기존 요구사항·기능 명세·Medium 원본 의미는 변경하지 않고 상세/현재 진행을 연결했다.

### 미해결·다음 작업

원본은 [계정 상세22절](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#open-items)이다. U01~03은 현재 FE와 공식 자료로 분류를 정정했으며 사용자 답변 대기가 아니다. P01 로그인 연결 handoff 기술 상세, P02~03 인증 설정/SDK, T08 명령 보존, T-PORT 이웃 영역, E01~02 실제 환경은 각각 담당 단계에서 검증한다. 다음 독립 상세 설계는 콘텐츠·카탈로그·파일이다. 현재는 서비스5/기존 모바일7 진행 중이며 전체 상세 설계 완료가 아니다.


### R10 — 사용자 결정 대기 분류 정정(2026-12-04)

시작 HEAD `f5fafbf`, 작업 트리 clean, 추적/비무시 파일1323개 해시를 임시 기준으로 보관했다. 기존 U01~03을 다시 결정하라는 질문이 PROJECT_SCOPE의 현 FE·보관 Medium 재현 방침에 맞는지 검토했다. AUTH-001/002·SET-002와 ENG-DESIGN/SB-AUTH/FRONT의 영향 부분을 다시 열었다. 최초 분류를 과거 기록에서 지우지 않고 현재 근거로 정정한다.

| 발견 | 이번에 읽은 근거 | 정정·영향·남은 제한 |
| --- | --- | --- |
| Facebook 의미를 선택해야 한다고 분류 | 현 SettingsExtras/accountConnectionSource는 모의 연결; 보관 Settings는 Social Facebook Connect까지만 있음. 공식 Medium 소셜 연결은 같은 앱 경로와 로그인 수단임을 명시 | U01 의미 확인. DB-ACC-06은 Auth identity의 마지막 검증 snapshot, 독립 Meta 연동 제외. Supabase link/unlink 대응은 기술 선택. P01 handoff/취소/회수는 여전히 상세 미완료 |
| 이름 없는 공급자를 기본 이름/새 화면 선택으로 질문 | createAuthStore는 빈 이름 응답을 거부하고 기존 로그인 error로 전환. 이메일 Signup에는 기존 필수 이름 입력이 있음. 최신 Medium 계정 생성 도움말에는 Almost there!가 존재 | U02는 현 FE 오류 경로 유지. ACC-002 신규 이름 부재409, 앱 사용자/프로필 미생성, 기존 Profile 유지. 새 이름 화면/기본 이름 미도입. 최신 Medium과의 차이 및 가입 불가 한계 공개 |
| 미가입 이메일 Login을 새 제품 선택으로 분류 | emailAuthSource fixture는 가입·로그인 모두 두 예시만 허용하므로 실제 가입 정책 근거가 아님. 공식 Medium 로그인은 미가입 주소 오류; Supabase OTP는 shouldCreateUser=false 제공 | U03 Login 자동 생성 금지/명시적 Signup 허용 분리. Auth 성공 후 AppUser 실패는 bootstrap 재시도로 구분. 별도 주소 조회API 없음. 실제 프로젝트 오류 매핑·SMTP/기기 실행은 P02/E01 |

공식 출처·확인일은 [계정 근거20절](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#evidence)에 기록했다. 이번에는 기존 소스/분석 본문을 읽고 공식 웹 문서를 확인했으며 Gummble 재조회·새 이미지 전수검사·FE 테스트 실행·Supabase 연결을 수행하지 않았다. 상위 안내와 구성표의 현재 사용자 결정 대기 표현도 함께 정정한다.

### R11 — 분류 정정 후 영향 대조·최종 확인

R10 수정 후 AUTH-001/002·SET-002의 기능 명세와 createAuthStore/AuthDialogs/createEmailAttempt/emailAuthSource 및 기존 테스트의 실패·재시도·입력 보존을 다시 읽었다. 이름 없는 신규/이름 있는 기존 Profile, 미가입 이메일 Login/명시적 Signup, Auth 성공 뒤 bootstrap 실패, Facebook 상태 조회/로그인 identity 연결을 각각 추적했다. 오류표·DB-ACC-01/02/06/07·ACC-002/011~013·D11·AC02/AC02-E/AC10·잔여 표의 설명을 대조했다. 최신 Medium 이름 입력 화면과 현 FE의 차이를 없었던 것으로 처리하지 않았다.

ENG-DESIGN-001의 선택 이유/대안/영향, SB-AUTH-001의 신원과 앱 권한·초기화 실패 분리, FRONT의 기존 오류·시도 수명 유지와 대조해 영향받은 규칙 체크를 복구했다. 검토 중 남아 있던 품질 표의 ‘위 세 행 미정’ 표현을 SET-002/P01로 수정하고 추가 공식 출처 표의 헤더를 보완했다. 재대조한 이번 변경 범위에서 추가 문서 모순을 발견하지 않았다. P01 기술 상세와 실제 환경 검증을 완료한 판정은 아니다.

- 현재 작성12/12·기능 계약 대조11/12. AUTH-001/002는 현 기준의 근거가 확보되어 검토 체크, SET-002는 P01 미완료로 미체크. 규칙25행 중23행 문서 반영·2행 비대상, 품질9행 문서 적용/실제 실행0 유지.
- 변경13개 Markdown의 로컬 링크/앵커2586개와 계정 JSON41블록 파싱을 확인했다. 의도적 잘못된 요청6개는 별도 음성 사례로 분리했다. API13개의 method/path를 윤곽과 대조했고 DB7개/API13개 식별자, 온보딩3·외부 작업3개 예시 및 observation_token 컬럼 중복 검사를 통과했다.
- `git diff --check` 통과. 시작1323개 파일 해시와 대조해 지정한 AGENT/TODO13개 외 변경·추가·삭제 없음. FE·medium·Web·제품 코드·환경변수·Supabase 설정/DB는 그대로이며 Git HEAD도 `f5fafbf` 그대로다. 이번 커밋은 하지 않았다.
- 이번 확인은 세 항목의 근거 보충·분류 정정과 그 영향 범위다. 전체 설계를 새로 전수 검증하거나 실제 앱/메일/OAuth/PostgreSQL 실행을 검증한 결과로 확대하지 않는다. 다음 독립 영역은 콘텐츠·카탈로그·파일 상세 설계이며 P01·T08 및 실제 환경 과제는 관련 구현 전까지 별도로 닫아야 한다.

<a id="content-assets-progress"></a>

## 콘텐츠·카탈로그·사진/파일 — 작성·검토 진행

시작 HEAD `5405fd5`, 작업 트리 clean. 추적/비무시 파일1323개의 변경 전 해시를 임시 검증 자료로 보관했다. 이번 범위는 문서 설계이며 코드·환경·DB·Supabase·Git 커밋은 변경하지 않는다. 기준 문서/현재 FE/보관 Medium·공식 공급자 자료를 읽고 기능별 표와 규칙별 표를 아래 확장한다.

| 작업 | 작성 | 별도 검토 | 근거·잔여 |
| --- | --- | --- | --- |
| 범위·요구사항·API·테이블·비서버 동작 대조 | [x] | [x] | 현재 직접 초안 삭제 추가 없음; 발행 종결과 목록 제외를 구분 |
| 콘텐츠·초안·발행·분류 DB/API 상세 | [x] | [x] | 본문/저장/발행 버전과 원자성·응답 유실을 함께 설계 |
| 사진·파일·외부 검색 DB/API 상세 | [x] | [ ] | CA-T01/P02 보완·재검토 완료. CA-P03의 Unsplash 영속 오프라인 분기만 조건부여서 전체 행은 미체크 |
| 계정 사진·관심사 및 다른 영역 계약 | [x] | [x] | 계정 P01은 별도 기술 잔여; T08/자산 port 영향 재검토 |
| 규칙 준수·양방향 대조·문서 검사 | [x] | [x] | 실제 DB/공급자/기기 실행은 이번 완료에 포함하지 않음 |

### 콘텐츠 기능별 체크리스트

작성은 상세 항목과 미해결 영향까지 기록한 상태다. 검토는 근거를 대조해 해당 계약이 완결된 경우에만 체크한다. T08·공급자 조건 때문에 완결하지 못한 행은 별도 유지한다. 각 DB 접두사는 `DB-`, API 접두사는 `API-`다.

| 항목·요구사항 | 기능 | 테이블 / API | 상세 | 작성 | 검토 | 근거·조치·잔여 |
| --- | --- | --- | --- | --- | --- | --- |
| CA-F01 REQ-READ-001/003/004·REQ-WRITE-007·REQ-MEM-012 | 공개·Unlisted 본문 | CNT-03/04/06/08·CAT-01/03 / CNT-001 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-001) | [x] | [x] | article/types·articleSelectionDocument·READING·본문 흐름; 정책 글 구절 기능, missing, 공개 권한과 표시를 구분 |
| CA-F02 REQ-READ-002 | 수준별 설명·기본 수준 연결 | CNT-05·ACC-05 / CNT-002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-002) | [x] | [x] | explanationTypes·useExplanation·ACCOUNT READ-002; 설명 없는 written에 생성/자동 기본값 저장 없음 |
| CA-F03 REQ-WRITE-004/007 | 초안 목록·재개 | CNT-01/02/07 / CNT-003/004 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-003) | [x] | [x] | draftSource·draftSession.test·Drafts 분석; 처음 빈 화면과 기존 빈 저장, 발행 종결을 구분 |
| CA-F04 REQ-WRITE-001/002/003/004/005 | 본문·서식·사진·멘션 저장 | CNT-01/02/08·SYS-01 / CNT-005 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-005) | [x] | [x] | editorModel·createDraftSession·Changing text format 분석; UTF-16·JSONB·정규 참조·CAS와 저장 receipt ; 후속 RF2: 옛 receipt 우선·alias 교체의 새 document.version, 전송 payload 불변 대조 |
| CA-F05 REQ-WRITE-002/003/004 | 편집 Undo·Redo·선택·이탈 | AST-03/04, 기기/세션 / CNT-005·AST-005/006 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#document) | [x] | [x] | editorModel/history·기기 사진 테스트·WRITING; Undo 이력 서버 저장 없음, 사진 합집합 보유 ; 후속 RF2: 30일 중단 복귀·기기 final bytes·Undo 합집합·무손실 복구 대조 |
| CA-F06 REQ-WRITE-005/006/007 | 발행·중복·유실 결과 확인 | CNT-01~08 / CNT-006/007 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-006) | [x] | [x] | publishing·draftSource·publishing.test·Publishing 분석; 원자 발행·종결 draft·동일 명령 조회 ; 후속 RF2: 결과 불명 발행 선확인·published terminal/receipt 보존 대조 |
| CA-F07 REQ-WRITE-005·REQ-AUTH-005·REQ-DISC-003/004 | 토픽·온보딩 사전 | CAT-03/04/07·CNT-02/06 / CNT-008·ACC-006 연결 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-008) | [x] | [x] | PublishTopics·Topic types·Adding topics·ACCOUNT; 발행0~5와 관심사 최소3은 서로 다른 조건 |
| CA-F08 REQ-WRITE-005/006 | Publication 자격·선택 | CAT-01/02 / CNT-009·CNT-005/006 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-009) | [x] | [x] | PublishPreview·publishing·발행 분석; 모의2곳을 실제 권한으로 사용하지 않음 |
| CA-F09 REQ-WRITE-003 | 멘션 후보·신원 | ACC-02·CAT-05·CNT-08 / CNT-010 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-010) | [x] | [x] | MentionSuggestions·Mentioning a user 분석; writer만, 이름 snapshot과 현재 신원 구분 |
| CA-F10 REQ-DISC-001/002/003/004·REQ-SOC-001/003·REQ-LIST-006 | 추천·관련 토픽·큐레이션 | CAT-01~07 / CNT-008/009/010·DIS 연결 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md#catalog-tables) | [x] | [x] | community/types·topics/types·Topic detail/curated list 분석; typed FK·목록/미리보기 순서·표시 label 분리 |
| CA-F11 REQ-WRITE-003 | 외부 사진 검색·선택 | AST-01/02 / AST-001/002 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-001) | [x] | [x] | imageSource·ImagePicker·Unsplash 공식 자료; fixture 검색과 공급자 검색, 선택 사용 기록 분리; 후속 RF2: 미전송/unknown·총5회·30일 종결·purge를 대조해 CA-P02 기술 계약 해소. 실전달 보장/production 검증은 별도 |
| CA-F12 REQ-WRITE-003·REQ-SOC-001 | 업로드·검증·준비 결과 | AST-01/02 / AST-002/003/007 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-003) | [x] | [x] | device image/profilePhoto·Storage 공식 자료; staging/final·확인 명령·worker fence·늦은 결과 ; 후속 RF2: 24h 준비·7d 보호·서명 기한·recoveryOfAssetId/실제 hash 검증 대조 |
| CA-F13 REQ-READ-001·REQ-WRITE-003·REQ-SOC-001 | 파일 접근·소유권 | AST-01/02·CNT-08·ACC-02 / AST-004 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-004) | [x] | [x] | NFR-001/005·Storage 권한·ACCOUNT photo; 현재 참조 문맥, private URL 수명과 철회 한계 ; 후속 RF2: 복구 원본 same owner/purpose/origin·현재 문맥 접근 대조 |
| CA-F14 REQ-WRITE-002/003/004·REQ-SOC-001 | 파일 보유·참조 확정·명시 해제 | AST-01~04·CNT-08·ACC-02 / AST-005/006·ACC-004 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-005) | [x] | [x] | 기기 사진/프로필 사진 테스트·ACCOUNT; 제출 중 Close·Undo·GC 경합 잠금 ; 후속 RF2: 만료 CAS·active 참조/GC 순서·terminal 재활성화 금지 대조 |
| CA-F15 NFR-002/003/005/007/008 | 방치 파일·증거 보존과 자동 정리 | AST-01~04·SYS-01 / AST-002~007·INT-04 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#open-items) | [x] | [x] | 공통 T08·QRY-01·파일 수명 계약; 후속 RF2: CA-T01/현재 T08 최소 표식·만료·기기 복구·정리 계약 해소. CA-E01 실행 전 자동 만료 활성화 금지 |
| CA-F16 REQ-SOC-001·REQ-AUTH-005/006 | 계정 사진·관심사 port 영향 | ACC-02/03·CAT-03·AST / ACC-004/006·CNT-008·AST | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#catalog) | [x] | [x] | ACCOUNT·profilePhoto·온보딩 자료; 사진/토픽 인계만 갱신, P01·Follow 상세 잔여 ; 후속 RF2: 프로필 복구/제출 후 Close·기존 관심사와 Facebook 범위 불변 대조 |
| CA-F17 REQ-MEDIA-001/002/003·REQ-SHARE-004·REQ-MEM-009 | 미디어·공유·혜택 경계 | CNT-03~05·AST-01 / AST-004·MED/SHR 연결 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#open-items) | [x] | [ ] | 6C 재검토: origin별 영속 사본 근거·전달 시 철회·전체 파일 완전성 계약 보완. 실제 Unsplash 적용 근거/기기 시험 잔여; MM-F15와 한 사안. |

### CA-R1 — 초안 작성 후 별도 계약 검토 시작

계정 오류 DTO, 준비 결과의 가용성, 확인 명령의 중복 처리, 준비 보호를 hold로 넘기는 잠금 순서, final 객체의 재시도 식별, 보관 글 날짜/토픽 제약을 대조했다. 이 기록을 시작한 시점에는 새 기능표의 검토 체크를 모두 열어 두었다. 기존 계정 SOC-001/AUTH-005의 사진·토픽 연결 및 공통 SYS-01/QRY-01/CAT-05 추적 항목도 영향 재검토 대상으로 열었으며 아래 CA-R1/R2에 조치 결과를 기록한다.

### 콘텐츠 규칙 준수 대조

원문은 위 계정 규칙표의 COMMON·BACKEND·DB 문서와 UXUI/FRONT 규칙이다. 각 행은 이번 상세의 적용 이유와 실제 대조 위치를 별도로 기록한다. 문서 반영 확인23행·코드/파이프라인 비대상2행이며 실제 구현 준수 검사 통과를 뜻하지 않는다.

| 규칙 ID/절 | 적용 이유 | 반영 위치 | 문서 대조 결과·근거 | 예외·미해결/비대상 |
| --- | --- | --- | --- | --- |
| ENG-RULE-001/002 | 현재 전체 재현이 오래된 MVP/RSS 예시보다 우선 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | [x] 멤버십·결제 유지, 기능 추가/삭제 없음 | 없음 |
| ENG-DESIGN-001 | 이번 기술 선택의 근거·대안·영향 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#choices) | [x] CA-D01~14와 기존 결정 구분, 후속 보존/복구 대안 대조 | CA-P03 오프라인 공급자 확인 잔여 |
| API-SPEC-001 | 행동에서 DB/API로 추적 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol) | [x] 17 API의 입력/결과/실패/수용 기준,19 테이블 연결 | 최종 OpenAPI 후속 |
| API-SEC-001·BE-SEC-001 | 공개/본인·사진 context·안전 오류 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#assets) | [x] JWT/owner, 현재 참조, 서명 URL·token 로그 제외 | 실제 RLS/SDK 미검증 |
| API-WRITE-001·BE-TX-003 | 유실·중복·저장 경합 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol) | [x] receipt 재검사, 저장/문서 version, 확인 명령 고정 | 현재 명령 최소 표식 보존·오래된 요청 차단 재대조. 다른 영역 T08 별도 |
| API-LIST-001·BE-QUERY-001 | 정렬·페이지·현재 권한 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#catalog) | [x] 초안 keyset, 사전 fingerprint, 선택값 보존 | 실제 EXPLAIN/사전 규모 검증 후속 |
| API-COMPAT-001 | mock와 실제 adapter 차이 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#document) | [x] v3·UTF-16·canonical UUID·저장 version, 보관 표지/요약 표현 | 현재 제품 코드 미수정 |
| BE-ARCH-001/002 | 모듈/원본과 공개 port | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#catalog) | [x] content/catalog/assets/account 책임, 타 repository 직접 호출 없음 | 구현 구조 검증 후속 |
| BE-TX-001/002/004 | DB 확정과 외부 작업 분리 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#transactions) | [x] 발행 원자성, 보호 이전, worker fence, GC 경합 | 실제 실패 주입 미수행 |
| BE-KT-001/003 | Spring MVC/JPA·설정 경계 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#transactions) | [x] application의 짧은 transaction과 외부 호출 분리 | 빌드/연결 예산 검증 후속 |
| BE-KT-002 | 타입·NULL·상태 구분 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol) | [x] 안전 정수·UTC·판별 union, 준비 성공/현재 가용성 분리 | 컴파일 비대상 |
| BE-DOC-001 | 코드 한글 주석 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | N/A 클래스·함수 코드를 작성하지 않음 | 구현 때 적용 |
| BE-PIPE-001~004 | 수집·AI 파이프라인 규칙 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | N/A 이번은 현재 콘텐츠 재현이며 RSS/생성 파이프라인 미추가 | 관련 규칙을 새 제품 요구로 적용하지 않음 |
| DB-MODEL-001·DB-AUTH-001 | 소유·관계·인증 수명 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#transactions) | [x] 앱 UUID, typed FK/XOR, Auth fixture를 실계정으로 만들지 않음 | 보관 작성자 이관 CA-E02 |
| DB-SCHEMA-001 | 컬럼/제약과 DTO 일치 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#document) | [x] 19개 컬럼표·nullable/enum·deferred FK·본문 hash·안전 버전 | DDL/PG 실행 후속 |
| DB-DOC-001 | 테이블/컬럼 한글 의미 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | [x] DB 표의 역할/의미를 이후 COMMENT 원문으로 정의 | 실제 SQL COMMENT 미작성 |
| DB-INDEX-001·DB-MIG-001 | 조회 근거·재현 가능한 변경 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#catalog) | [x] PK/역참조/partial worker 인덱스, 불필요한 JSON GIN 배제 | DDL·migration·rollback 후속 |
| SB-CONFIG-001·SB-DB-001 | 문서와 실제 Supabase 분리 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#evidence) | [x] 실제 미연결 명시, 환경/키/DB 변경 없음 | CA-E01 |
| SB-AUTH-001·SB-FILE-001 | Auth·Storage의 별도 권한 경계 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#assets) | [x] signed upload·private final·Storage API 삭제·공식 출처/날짜 | CA-P01/CA-E01 실제 구성 미확인 |
| QLT-WORK-001·QLT-LOOP-001 | 범위·반복 검토·진척 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#scope) | [x] CA-R1/R2/R3, 영향 항목 재개방·10단계와 모바일7단계 구분 | 검토 밖 실행 결과를 포함하지 않음 |
| QLT-TEST-001/002·QLT-GATE-001 | 의미 있는 문서 검사 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#acceptance) | [x] JSON 타입/범위·URI/ID·DB/API 대조·파일 보존 검사 | FE/DB/기기 실제 실행 미수행 |
| QLT-OPS-001·QLT-DONE-001 | 관측과 완료 기준 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#open-items) | [x] requestId/operation 추적·민감 원문 제외·unknown 유지 | 운영값을 성능 달성으로 표시하지 않음 |
| UXUI README/MEDIUM_REFERENCE | 관찰·기존 결정·미수록 구분 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#evidence) | [x] 보관 ANALYSIS 입력/취소/표시 대조, 없는 원문 생성 금지 | 이번 PNG 시각 대조/Gummble 재조회 없음 |
| FRONT ARCHITECTURE/STATE_AND_DATA | source·세션·화면 수명 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#protocol) | [x] 저장 중 입력·Close·A→B→A·늦은 결과·Undo hold | adapter 구현 후 관련 테스트 후속 |
| FRONT CODE_CONVENTIONS/MOBILE_UI_AND_PLATFORM/TESTING_AND_DELIVERY/PERFORMANCE_AND_SECURITY | 명명·Unicode·OS·증거 | [상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#acceptance) | [x] camelCase·UTF-16/codepoint·picker 권한·계정 캐시 분리 | 코드/레이아웃/네이티브 빌드 비대상 |

### 콘텐츠 공통 품질 대조

NFR-001~009를 [수용 기준 CA-AC01~18](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#acceptance)에 연결했다. 001 인증/공개,002 원본/세션,003 멱등/경합,004 실패/취소,005 본문/파일,006 기기,007 추적/비밀,008 성능/복구,009 증거 구분 각각의 적용 위치를 대조했다. **문서 적용9/9, 실제 환경 실행0/9**다. 후속 CA-AC15~18은 만료/복구/event/오프라인 경계를 보완한다. CA-P03과 실제 환경 검증이 남아 전체 구현 준비 완료는 주장하지 않는다.

### CA-R1 결과 — DB/API·동시성·파일 수명 보완

초안 작성 후 API17개·DB19개와 ACCOUNT의 공통 DTO/명령을 다시 읽고 다음을 수정했다.

1. 오류 형식을 계정의 최상위 code/message/requestId/fieldErrors/retry로 통일했다.
2. ready 준비 이력과 현재 asset 가용성이 다른 경우를 assetAvailability로 분리했다. 이미 정리된 파일을 새로 붙일 수 없다.
3. local 확인 명령의 첫 ID/hash를 고정했다. 다른 ID 합류를 허용하던 설명을 제거하고409·기존 명령 조회로 변경했다. 외부 사진의 확인 요청은 별도로 거절한다.
4. 준비 보호를 hold/최종 참조로 옮길 때 preparation→asset 잠금 순서를 맞췄다. 제출 후 Close·아직 미확정인 hold 생성의 역순 DELETE도 보완했다.
5. final 객체를 외부 쓰기 전에 key/hash로 예약하고 변환 버전을 고정했다. worker 교체·응답 유실로 중복 객체를 만들지 않으며 정리 worker에도 token/lease/재시도 예산을 정의했다.
6. signed upload 재발급을 awaiting_upload에만 허용했다. upsert는 서명 생성에서 제어하며 실제 SDK transport method를 근거 없이 앱 DTO에 고정하지 않았다.
7. ready 이후에도 Unsplash 사용 event를 처리할 별도 인덱스/claim 상태를 추가했다. sending 유실은 unknown이며 자동 중복 호출을 막는다.
8. 미상 보관 발행일의 null, 작성 글에만 적용되는 토픽5개 제한, 사용하지 않는 curation target FK 제거를 반영했다.
9. 공통 SYS-01의 초안 저장 receipt, CAT-05 멘션 순서, QRY-01 준비 보호를 원본 추적표에 연결했다. ACCOUNT SOC-001/AUTH-005와 관련 잠금/파일 규칙을 영향 재검토 대상으로 열었다.

### CA-R2 결과 — FE·보관 자료와 재대조

R1 변경을 실제 editorModel/draftSource/createDraftSession·publishing·imageSource·기기 사진/프로필 사진·선택 문서의 본문과 연결된 테스트 기대값에 다시 대조했다. article/types·fixtures·ReferenceArticleView·mediumPolicyArticle·topicCatalog·TopicScreen을 추가 대조하면서 다음 누락을 수정했다.

- Story의 표지/삽화·sourceName·보관 작성자 label·summaryOnly 표현이 빠져 있었다. 제한된 presentation/응답 필드를 추가하고 Storage hero의 document_reference 보호를 연결했다. 원문이 없는 글의 미수록 안내와 선택 표현 fallback, 정책 글의 본문/구절 미지원을 구분했다.
- 토픽 칩은 현재 토픽 자신과 related의 합집합을 catalog 순서로 보여준다. self FK를 만들지 않고 query에서 현재 토픽을 합치도록 보완했다.
- 첫 빈 편집은 발행 옵션만 바꿔도 저장하지 않는 FE 조건을 명시했다. 초안 목록의 편집 version, 본문 최상위 contentVersion도 추가했다.
- 사전 fingerprint와 cursor의 q/선택 ID/limit·정렬 버전 결속을 구체화했다.
- AppUser의 배타 잠금이 타인 멘션/자격 FK 잠금과 불필요하게 충돌하지 않도록 비키 잠금을 선택하고 ACCOUNT에 연결했다. PostgreSQL 공식 잠금 문서를 확인했으며 실제 DB 경합 시험으로 표현하지 않았다.
- 명시 해제 후 무참조 파일 정리와 T08 미완료인 방치 보호 만료·증거 purge를 구분했다. 모든 파일 정리가 막혀 있다는 모호한 표현을 제거했다.

17개 기능 행과19개 테이블/17개 API 모두 대조 대상이었다. 외부 사용 event 복구(CA-F11), 방치 파일/증거 수명(CA-F15), 오프라인·캡처 권리(CA-F17)는 조건부 계약으로 남겨 검토 완료 체크를 하지 않는다. 나머지14행은 이 범위의 계약 대조를 마쳤다. 원본19후보/17경로를 유지한 것은 대조 결과이며 수량을 맞추기 위해 계약을 제외한 것이 아니다.


### CA-R3 — 영역 인계·표시 자료·문서 형식 재검토

CA-R2 변경 후 Story/ReferenceBlock/EditorDocument/Preparation/Hold와19개 DB 표의 타입·필수/null·제약을 다시 대조했다. 표지와 Digest의 별도 이미지가 같은 원본으로 잘못 합쳐질 여지를 확인하여 digestImageBundleKey를 별도 표시 metadata로 보완했다. 표지 캡션은 presentation.caption 한 원본에서 Hero 응답으로 투영하고, 편집 줄바꿈 보정은 FE에 남겼다. CA-F01/F10 및 API-COMPAT/DB-SCHEMA를 다시 열어 이 저장/조회 경계와 FE의 DigestPanel·feed/types·ReferenceArticleView를 재대조했다.

추가로 서명/정리/준비의 상태 전이, receipt replay와 종결 draft, profile 사진 교체의 old/new asset 잠금, 카탈로그 권한 철회와 발행 경쟁을 문서상 순서별로 추적했다. 계정 SOC-001/AUTH-005·SYS-01/CAT-05/QRY-01의 영향 검토는 수정된 상세·추적표와 맞춰 복구했다. 기존 계정 P01은 그대로 미완료다. 보관 Story detail/Onboarding 분석의 표지·작성자 표시·최소3개 관심사·멤버십 연결도 다시 대조했으며 관찰로 입증되지 않은 서버 정책은 추가하지 않았다.

이 마지막 대조 범위에서 기록한 조건부3개 외 추가 계약 보완사항을 발견하지 않았다. 이는 전체 서비스·공급자·DB의 실행 보증이 아니다. 구현 전에는 실제 Supabase bucket/RLS·서명 업로드·바이트 변환·PostgreSQL FK/잠금·실패 복구를 검증해야 한다.

이번 변경 문서:
- 신규3개: CONTENT_ASSETS.md, CONTENT_ASSETS/DATABASE.md, CONTENT_ASSETS/API.md.
- 설계 연결: DB_API_DETAIL.md, ACCOUNT.md, DATA_MODEL.md, API_OUTLINE.md와 CONTENT_ASSETS 하위 윤곽, DB_API_FOUNDATION.md와 TABLE_CATALOG/STORAGE_MAP/TRACEABILITY.
- 안내/진척: AGENT README·PROJECT_SCOPE·SOFTWARE_AGENT README·COMMON IMPLEMENTATION_STATUS, TODO의 상세/공통 체크리스트·백엔드 인계·잔여 백로그·EXECUTION_PLAN.
- 요구사항·기능 명세 원본의 제품 범위는 유지했다. 이전 계정/공통 검토 기록과 서비스9단계의 과거 표도 보존했다.

**CA-R3 당시 판정:** 콘텐츠 작성17/17, 기능 계약 대조14/17·조건부3(CA-F11/F15/F17), 규칙 문서 반영23/25·비대상2, NFR 문서 적용9/9·실제 실행0/9. 다음 독립 영역은 목록·소통·탐색·공유이며 T08·공급자 조건은 해당 구현 전에 별도로 닫는다. 전체 상세 설계·DDL/OpenAPI·연동 구현 완료는 아니다.

### 최초 작성 최종 문서 검사 — 2026-12-04

- 변경 문서21개(신규3·기존18)의 로컬 링크/앵커5,412건을 검사했고 깨진 대상은 없었다. HTTP 공급자 링크의 실제 환경 동작을 검사했다는 뜻은 아니다.
- 신규 상세3개 문서의 JSON 예시28개를 파싱하고 중복 키·UUID·오류 코드·버전·편집 좌표·준비 상태별 필드를 검사했다. 테이블/API 후보19개/17개의 ID·경로를 기존 윤곽과 대조했고 오류는 없었다.
- 기능 체크리스트17행과 규칙 체크리스트25행의 완료/조건부/비대상 구분을 현재 판정과 대조했다. 문서에 명시한 모든 미래 실행 시나리오를 실행한 것은 아니다.
- `git diff --check` 통과. 시작 시점 파일1,323개의 해시와 비교하여 허용한 문서 변경 외 기존 파일 변경·누락이 없음을 확인했다. 추가 파일은 위 상세3개뿐이다.
- 입력 HEAD `5405fd5`를 유지했다. FE·medium·Web·제품 코드·환경변수·실제 DB/Supabase 설정 변경, DDL/OpenAPI 실행, Git 커밋은 하지 않았다.

<a id="content-followup"></a>

## 콘텐츠 잔여 후속 — 2026-12-04, HEAD `571908f`

시작은 clean이며 추적 파일1,326개의 SHA-256을 임시 검증 자료로 보관했다. 이전 CA-R1~R3 기록은 보존한다. CA-F11/F15/F17의 미완료 원인을 먼저 확인했고, 변경 영향의 CA-F04/F05/F06/F12/F13/F14/F16·계정 SOC-001/공통 receipt·SYS-01/QRY-01·INT-04·MED-004/005 인계를 다시 열어 별도 대조했다. 이전 완료 체크를 이번 실행 증거로 세지 않는다.

| 항목 | 미완료 원인·기존 결정 | 이번 보완·근거 | 작성 | 계약 대조 | 남은 완료 조건 |
| --- | --- | --- | --- | --- | --- |
| CA-T01 / 현재 T08 | 준비 보호/hold에 방치 만료가 없었고 UUID v4 명령 증거 purge 후 옛 요청 거절 기준이 없었음. Undo·저장·발행·프로필 사진 보존은 기존 결정 | [§5.4](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#retention), DB-AST-01~04/SYS-01, AST-002~007·CNT-005~007·ACC-004. 24h/7d/30d 기술 임대+기기 final bytes·최소 표식 ID 수명 | [x] | [x] | CA-E01에서 기기 자료·복구·DB/Storage 경합 실행 검증. 다른 영역 T08 미포함 |
| CA-P02 | event unknown은 있었으나 전송 여부별 재시도·운영 종결·자료 정리 불명확 | [§5.5](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#provider-event), DB-AST-02, AST-002/007. 공식 GET 효과/조회 한계와 총5회·늦은200·30일 정리 대조 | [x] | [x] | CA-P01/CA-E01의 통신 분류·production 승인·운영 경보 검증. 정확히1회 외부 집계 보장 없음 |
| CA-P03 | 모든 캡처/오프라인을 한 공급자 조건으로 묶었음 | [§5.6](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md#offline-sharing), AST-004·MED-004/005·SHARE-004. 현재 카드는 본문 사진 미포함, offlineDisposition/evidenceRef 인계 | [x] | [ ] | Unsplash 원본 영속 오프라인의 사용 조건을 공식 설명 또는 우리 사용 사례의 공급자 답변으로 확인. 현재 카드/다음 독립 상세는 진행 가능 |

### RF1 — 보완안 작성 후 별도 검토·수정

1. **오래된 요청:** 계정4종/draft.save/hold 명령의 receipt를 임의 TTL로 지우면 UUID 요청이 새로 실행될 수 있다. 본문/응답 전문과 최소 표식을 분리해 ID 수명 동안 유지하고 logout/파일 GC가 ID를 되살리지 않게 했다. publish terminal·receipt를 같은 기준으로 재대조했다.
2. **만료와 Undo:** 서버 hold만 만료하면 장기 offline의 Undo/프로필 복구가 깨진다. 기기 검증 final bytes와 임대 갱신을 필수 동반 계약으로 정의하고 자동 만료 활성화의 선행조건으로 기록했다. 새 영구 Undo 기능/사용자 보존 정책은 추가하지 않았다.
3. **복구 품질:** 새 업로드가 JPEG를 반복 변환할 수 있었다. recoveryOfAssetId·같은 actor/purpose/origin·이전 검증 hash/FK를 추가하고 동일 bytes·새 key로 복구하도록 수정했다. 원본이 ready인 경합에서도 복구 가능하되 정상 재사용을 우선한다. 전송된 Save/Publish payload는 불변이다.
4. **GC 경합:** 외부 ready metadata까지 local 정리에 들어갈 여지, active hold를 시간만으로 무시할 여지를 수정했다. 원자 만료 전에는 active 보호를 존중하고 Unsplash metadata는 보존한다. 기한은 잠금 후 DB 실제 시각으로 판정한다. version 상한은 보호 유지/경보이며 다른 작업을 막지 않는다.
5. **event 불명:** 부분 전송/timeout/5xx/worker 소실은 unknown·재전송 중지, 입증된 미전송만 제한 재시도로 구체화했다. 4xx/429도 자동 미집계 보장으로 삼지 않는다. 수동 재큐잉이 총5회 예산을 리셋하지 않게 했다.
6. **event 보존 모순:** 종결 후30일과 실패 후30일 표현을 통일했다. 최초 실패 시각은 불변, unknown/blocked는 그때부터30일 후 종결·자료 정리, sent는 완료+30일이다. 준비 진행 중 자료 삭제를 금지하고 상태/시각/claim/부분 인덱스를 DB와 맞췄다. unknown 운영 종결을 sent/completedAt으로 위장하지 않는다.
7. **캡처 범위:** articleShareTarget→ShareSheet→ShareCard의 avatar 경로와 사진 picker를 확인했다. 현재 SHARE-004는 본문/표지 사진을 내보내지 않아 해당 공급자 확인과 분리했다. Unsplash의 창작 합성 예외를 원본 오프라인 허용으로 확대하지 않았다.
8. **타입·오류·진척:** expired/deadlineAt/protectionExpiresAt·복구 요청/실패 JSON을 DB/API에 반영했다. release 경합은 E-CONFLICT 예시의 실제 code=VERSION_CONFLICT를 사용한다. 계정/공통/윤곽과 현재 진행표를 갱신하고 과거 판정은 과거 기록으로 남겼다.

### RF2 — 수정 후 양방향 대조

검토 입력: REQUIREMENTS의 WRITE-002~007/SOC-001/MEDIA-003/SHARE-004와 NFR-001~009, FUNCTIONAL_SPEC의 WRITING/MEDIA/SHARING/COMMON, DATA_MODEL의 ownership/asset/receipt, API_OUTLINE의 CONTENT_ASSETS·MEMBERSHIP_MEDIA·INT-04, FOUNDATION의 SYS-01/QRY-01·보존/잠금, ACCOUNT의 ACC-004와 receipt/P01. 콘텐츠 상세3개 문서의 바뀐 타입·제약·17 API 경로·19 DB 후보 및 연결 범위를 대조했다. 미변경된 전체 기능/전 서비스의 새 전수 검토로 확대하지 않는다.

실제 FE 근거: editor의 createDeviceEditorImageSource·동명 test·imageSource, profile/profilePhoto.test, sharing/ShareCard·articleShareTarget·ShareSheet, downloads/publishedDownload·동명 test의 본문. 보관 medium은 Publishing a story, Downloading a list, Downloading an image의 ANALYSIS에 있는 관찰/취소/미수록을 읽었다. fixture의 메모리 이미지 참조가 실제 bytes 보관/사용권 확인이라는 뜻이 아님을 대조했다. PNG 신규 시각 검증·Gummble 재조회·앱 테스트 실행은 하지 않았다.

순서별 추적: 준비 기한 직전/직후 재서명·늦은 upload/worker →7일 미인수 정리; active hold30일 경계의 갱신/Save/GC; 장기 중단→Undo/프로필의 기기 자료→새 asset/alias; Save/발행 응답 유실→원래 명령 확인→확정 결과 채택; event의 미전송/200 후 DB 실패/불명/늦은200/429/예산 소진/정리; offline 권리 미확인→부분 실패/Retry/remove. 모든 흐름에서 새 명령 ID와 새 asset ID의 역할을 분리했다. 수정한 범위에서 추가 계약 보완사항은 발견하지 않았다. CA-P03의 공급자 확인과 CA-E01 실제 실행은 여전히 완료하지 않았다.

### 후속 규칙 준수·완료 제한

| 규칙·적용 이유 | 반영 위치·검토 근거 | 결과·한계 |
| --- | --- | --- |
| ENG-RULE-001/002·ENG-DESIGN-001: 재현 범위와 기술 기본값 구분 | §5.4~5.6·CA-D12~14, 임대/복구 대안과 공급자 미확인 구분 | 문서 준수. 새 사용자 결정 대기 없음 |
| API-SPEC/WRITE/SEC·BE-SEC/TX: 동일 요청·소유·부분 실패 | AST-002~007, ACC-004, receipt·외부 호출/DB 분리·늦은 응답·epoch 대신 최소 표식 | 문서 준수. HTTP/DB 실제 실행 미수행 |
| DB-MODEL/SCHEMA/INDEX·SB-FILE: 데이터/JSON·원본·삭제 경계 | recovery FK·hash, event 시각/CAS/인덱스, active 보호와 local만 GC, 공식 Storage API 삭제 | 문서 준수. DDL·EXPLAIN·RLS·버킷/SDK는 후속 |
| FRONT STATE_AND_DATA·UXUI 근거: 기기/세션과 관찰 구분 | final bytes·alias/Undo·제출 snapshot, ShareCard 입력·실제 다운로드 fixture 한계 | 문서 준수. adapter 이행/OS 검증 전 자동 만료 활성화 금지 |
| QLT-LOOP/DONE/OPS: 반복 검토·증거·실패 보존 | RF1→RF2·CA-AC15~18, event unknown/경보/종결, P03와 환경 검증 분리 | 문서 준수. 코드 주석/AI pipeline 규칙은 기존 비대상 유지 |

최신 판정: 콘텐츠 **작성17/17·기능 계약 대조16/17**, CA-F11/F15를 닫고 영향7행/계정 사진·공통 receipt를 재검토했다. CA-F17은 Unsplash 영속 오프라인 확인 잔여로 미체크다. 콘텐츠 규칙25행 중23행 문서 반영·2행 비대상, NFR9행 문서 적용·실제 실행0은 유지한다. 계정은11/12(P01 잔여)이며 서비스5단계 진행 중이다. 다음 **목록·소통·탐색·공유** 상세 설계는 진행 가능하다. 공급자 확인이 필요한 offline 구현 완료/출시까지 가능하다는 뜻은 아니다.

### RF3/RF4 — 최종 필드 대조와 재검토

RF3에서 복구 자산의 bytes뿐 아니라 origin/credit/description도 기존 문서 metadata 검증과 일치해야 한다는 점을 명시했다. 기존 자산 검증값을 복사하고 문서 description snapshot은 보존한다. 오류 예시 이름 E-CONFLICT와 JSON code VERSION_CONFLICT를 구분하고 released/expired 각각의 오류를 공통 표에 맞췄다. 해당 변경으로 CA-F04/F12/F14와 API-SPEC/DB-SCHEMA를 다시 열어 관련 원본·복구 요청/실패·저장 검증·만료 응답에 재대조했다(RF4). 이 최종 변경 영향 범위에서 추가 보완사항은 발견하지 않았다. 앞의 공급자/실제 환경 완료 제한은 유지한다.

### 후속 정적 문서 검사

- 기존 문서23개를 갱신했으며 새 파일은 만들지 않았다. 핵심은 CONTENT_ASSETS 본문/DB/API, ACCOUNT, FOUNDATION 4개 문서, DATA_MODEL/API 윤곽, 상세/공통 체크리스트와 안내·백엔드 인계다.
- 변경 문서의 로컬 링크/앵커5,682건과 콘텐츠 상세 JSON31개를 검사했다. 중복 키·UUID·준비/hold 만료 필드·복구 요청·오류·버전·편집 좌표를 확인했고 오류는 없었다. 이 검사는 원격 공급자 응답 검증이 아니다.
- 기존 API17개 method/path·DB19개 식별자·추가 컬럼/중복 여부를 대조했다. 작성17/검토16·조건부 CA-F17, 규칙23/비대상2 집계를 검사했다.
- git diff --check 통과. 시작 파일1,326개 해시 대조에서 위 AGENT/TODO 문서 외 변경·누락·추가가 없고 HEAD는571908f 그대로다.
- 실제 Supabase/Storage·Unsplash event·iOS/Android·에뮬레이터 실행은 미수행이다. FE·medium·Web·환경변수·제품 코드·실제 DB/설정·DDL·최종 OpenAPI·Git 커밋은 변경하지 않았다.

<a id="library-community-progress"></a>

## 목록·소통·탐색·공유 — 작성·검토 (2026-12-04)

입력 HEAD `3f0524c`, clean 시작. 아래는 **61개 HTTP 계약과 기기 공유 1경계**를 검사하는 62행이며 요구사항62개를 새로 만든 것이 아니다. API별 요구사항·기능 명세·FE 경로는 상세 링크에 연결되어 있다. 작성과 별도 검토를 분리한다. 계정11/12·콘텐츠16/17의 이전 조건부 결과를 이번 수치에 합치지 않는다.

### 기능별 작성·검토

| 검사 ID·요구사항·기능명 | 테이블 / API | 상세 | 작성 | 검토 | FE·보관 medium·기존 문서 근거 / 조치·잔여 |
| --- | --- | --- | --- | --- | --- |
| LC-F01 REQ-LIST-001 · REQ-LIST-002 · REQ-LIST-006 — 내 목록과 북마크 상태 조회 | LIB-01/02, QRY-02 / API-LIB-001 | [API-LIB-001](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-001) | [x] | [x] | bookmarks/LibraryScreen.tsx · bookmarks/SaveToListSheet.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F02 REQ-LIST-002 · REQ-LIST-005 · REQ-LIST-006 — 목록 상세·현재 권한 조회 | LIB-01/02/03, COM-03 / API-LIB-002 | [API-LIB-002](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-002) | [x] | [x] | bookmarks/LibraryScreen.tsx · public-lists/PublicListScreen.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F03 REQ-LIST-001 · REQ-LIST-003 · REQ-LIST-004 · REQ-LIST-005 · REQ-LIST-006 — 목록 항목·메모·순서 조회 | LIB-01/02 / API-LIB-003 | [API-LIB-003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-003) | [x] | [x] | bookmarks/ReorderListEditor.tsx · public-lists/PublicListScreen.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F04 REQ-LIST-001 · REQ-LIST-002 — 일반 목록 생성 | LIB-01, SYS-01 / API-LIB-004 | [API-LIB-004](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-004) | [x] | [x] | bookmarks/ListEditorSheet.tsx · bookmarks/validateListName.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F05 REQ-LIST-002 — 목록 이름·설명 저장 | LIB-01, SYS-01 / API-LIB-005 | [API-LIB-005](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-005) | [x] | [x] | bookmarks/ListEditorSheet.tsx · bookmarks/validateListName.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F06 REQ-LIST-002 · REQ-LIST-005 · REQ-MEDIA-002 · REQ-MEDIA-003 — 일반 목록 삭제 | LIB-01~04, SYS-01 / API-LIB-006 | [API-LIB-006](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-006) | [x] | [x] | bookmarks/LibraryScreen.tsx · public-lists/createPublicListStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F07 REQ-LIST-005 · REQ-LIST-006 — 목록 공개 범위 변경 | LIB-01/03, SYS-01 / API-LIB-007 | [API-LIB-007](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-007) | [x] | [x] | bookmarks/LibraryScreen.tsx · public-lists/createPublicListStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F08 REQ-LIST-001 · REQ-LIST-004 — 목록에 글 추가 | LIB-01/02/04, SYS-01 / API-LIB-008 | [API-LIB-008](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-008) | [x] | [x] | bookmarks/SaveToListSheet.tsx · bookmarks/createUserListStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F09 REQ-LIST-001 · REQ-LIST-004 — 목록 항목 제거·복구 근거 발급 | LIB-01/02/04/09, SYS-01 / API-LIB-009 | [API-LIB-009](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-009) | [x] | [x] | bookmarks/createUserListStore.ts · bookmarks/LibraryScreen.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F10 REQ-LIST-004 — 동일 항목 제거 Undo | LIB-01/02/04/09, SYS-01 / API-LIB-010 | [API-LIB-010](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-010) | [x] | [x] | bookmarks/createUserListStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F11 REQ-LIST-003 — 목록 항목 메모 저장 | LIB-01/02, SYS-01 / API-LIB-011 | [API-LIB-011](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-011) | [x] | [x] | bookmarks/ListNoteSheet.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F12 REQ-LIST-003 — 목록 전체 순서 저장 | LIB-01/02, SYS-01 / API-LIB-012 | [API-LIB-012](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-012) | [x] | [x] | bookmarks/ReorderListEditor.tsx · bookmarks/createUserListStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F13 REQ-LIST-005 · REQ-LIST-006 — 타인 저장 목록 조회·설정 | LIB-01/03, COM-03 / API-LIB-013 | [API-LIB-013](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-013) | [x] | [x] | public-lists/createPublicListStore.ts · bookmarks/LibraryScreen.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F14 REQ-LIST-001 · REQ-READ-001 · REQ-DISC-001 — 여러 카드의 개인 목록 소속 요약 | LIB-01/02, QRY-02 / API-LIB-014 | [API-LIB-014](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-014) | [x] | [x] | bookmarks/ArticleBookmarkControl.tsx · bookmarks/SaveToListSheet.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F15 REQ-LIST-005 · REQ-LIST-006 — 타인 공개 목록 저장·해제 | LIB-01/03, SYS-01 / API-LIB-015 | [API-LIB-015](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-015) | [x] | [x] | public-lists/createPublicListStore.ts · public-lists/PublicListScreen.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F16 REQ-READ-003 · REQ-READ-004 — 개인 하이라이트 조회 | LIB-05/07 / API-LIB-016 | [API-LIB-016](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-016) | [x] | [x] | highlights/HighlightList.tsx · highlights/types.ts · highlights/HighlightProvider.tsx · highlights/data/createMockHighlightSource.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F17 REQ-READ-003 · REQ-READ-004 · NFR-005 — 개인 하이라이트 저장 | LIB-05/07, SYS-01, CNT revision / API-LIB-017 | [API-LIB-017](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-017) | [x] | [x] | highlights/PassageMenu.tsx · highlights/types.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F18 REQ-READ-003 — 개인 하이라이트 제거 | LIB-05/07, SYS-01 / API-LIB-018 | [API-LIB-018](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-018) | [x] | [x] | highlights/HighlightList.tsx · highlights/PassageMenu.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F19 REQ-READ-005 · REQ-DISC-004 — 읽기 기록 조회 | LIB-06~08, CNT/COM access / API-LIB-019 | [API-LIB-019](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-019) | [x] | [x] | reading-history/createReadingHistoryStore.ts · reading-history/ReadingHistoryProvider.tsx; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F20 REQ-READ-001 · REQ-READ-005 — 활성 본문 방문 기록 | LIB-06~08, SYS-01 / API-LIB-020 | [API-LIB-020](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-020) | [x] | [x] | reading-history/ReadingHistoryProvider.tsx · reading-history/createReadingHistoryStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F21 REQ-READ-005 — 개별 읽기 기록 삭제 | LIB-06~08, SYS-01 / API-LIB-021 | [API-LIB-021](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-021) | [x] | [x] | reading-history/createReadingHistoryStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F22 REQ-READ-005 · REQ-DISC-004 — 전체 읽기 기록 삭제 | LIB-06~08, SYS-01 / API-LIB-022 | [API-LIB-022](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-022) | [x] | [x] | reading-history/createReadingHistoryStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F23 REQ-LIST-004 · REQ-DISC-005 · NFR-002 · NFR-003 — Undo 작업 수명 시작·종료 | LIB-09/04, SYS-01 / API-LIB-023 | [API-LIB-023](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_LIBRARY.md#api-lib-023) | [x] | [x] | bookmarks/createUserListStore.ts · recommendations/createRecommendationStore.ts; LIBRARY·Library/Highlight/History; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F24 REQ-SOC-002 · REQ-DISC-004 · REQ-AUTH-005 · REQ-SET-002 — 내 팔로우·이메일 구독 조회 | COM-01, CAT/ACC / API-COM-001 | [API-COM-001](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-001) | [x] | [x] | community/createRelationshipStore.ts · recommendations/RefineRecommendationsScreen.tsx; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F25 REQ-SOC-002 · REQ-AUTH-005 · REQ-DISC-004 — 팔로우 설정·해제 | COM-01, SYS-01 / API-COM-002 | [API-COM-002](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-002) | [x] | [x] | community/FollowControl.tsx · community/createRelationshipStore.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F26 REQ-SOC-002 · REQ-SET-002 · REQ-NOTI-002 — 팔로우 작가 이메일 선택 | COM-01, SYS-01 / API-COM-003 | [API-COM-003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-003) | [x] | [x] | community/FollowControl.tsx · community/createRelationshipStore.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F27 REQ-SOC-003 · REQ-DISC-005 · REQ-DISC-004 · REQ-SET-002 — 개인 음소거·차단·숨긴 글 조회 | COM-02~04 / API-COM-004 | [API-COM-004](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-004) | [x] | [x] | moderation/types.ts · moderation/articleModeration.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F28 REQ-SOC-003 · REQ-DISC-004 — 작가·Publication 음소거 설정 | COM-02, SYS-01 / API-COM-005 | [API-COM-005](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-005) | [x] | [x] | moderation/types.ts · recommendations/RefineRecommendationsScreen.tsx; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F29 REQ-SOC-003 · REQ-SOC-007 · REQ-SET-002 — 작가 차단·해제 | COM-03, SYS-01 / API-COM-006 | [API-COM-006](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-006) | [x] | [x] | moderation/types.ts · moderation/articleModeration.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F30 REQ-DISC-005 · REQ-DISC-001 — Show less·Undo | COM-04, LIB-09, SYS-01 / API-COM-007 | [API-COM-007](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-007) | [x] | [x] | moderation/types.ts · feed/HomeFeedScreen.tsx; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F31 REQ-SOC-004 · REQ-READ-001 · REQ-LIST-006 — 글·목록 박수 집계 조회 | COM-05, CNT/LIB access / API-COM-008 | [API-COM-008](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-008) | [x] | [x] | reactions/types.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F32 REQ-SOC-004 — 박수 1회·내 기여 Undo | COM-05, SYS-01 / API-COM-009 | [API-COM-009](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-009) | [x] | [x] | reactions/types.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F33 REQ-SOC-005 · REQ-SOC-006 · REQ-LIST-006 · REQ-READ-001 — 토론 상태·관리 권한 조회 | COM-06, CNT/LIB access / API-COM-010 | [API-COM-010](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-010) | [x] | [x] | responses/types.ts · responses/ResponsesPanel.tsx; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F34 REQ-SOC-005 · REQ-SOC-006 · REQ-SOC-009 · REQ-READ-001 — 응답 루트·미리보기 조회 | COM-06~09, COM-03 / API-COM-011 | [API-COM-011](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-011) | [x] | [x] | responses/responseRows.ts · responses/responseVisibility.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F35 REQ-SOC-005 · REQ-SOC-009 — 특정 부모 답글 조회 | COM-06~09, COM-03 / API-COM-012 | [API-COM-012](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-012) | [x] | [x] | responses/responseRows.ts · responses/ResponsesPanel.tsx; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F36 REQ-SOC-005 · REQ-SOC-009 · REQ-NOTI-001 — 특정 응답·이동 맥락 조회 | COM-06~09 / API-COM-013 | [API-COM-013](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-013) | [x] | [x] | responses/ResponsesPanel.tsx · notifications/types.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F37 REQ-SOC-005 · REQ-READ-004 — 댓글·답글 작성 | COM-06~08, SYS-01 / API-COM-014 | [API-COM-014](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-014) | [x] | [x] | responses/ResponsesPanel.tsx · responses/types.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F38 REQ-SOC-005 · REQ-SOC-006 — 본인 응답 편집 | COM-06~08, SYS-01 / API-COM-015 | [API-COM-015](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-015) | [x] | [x] | responses/ResponsesPanel.tsx · responses/data/createMockResponseSource.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F39 REQ-SOC-005 · REQ-SOC-006 · REQ-SOC-008 — 본인 응답 삭제 | COM-06~09, SYS-01 / API-COM-016 | [API-COM-016](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-016) | [x] | [x] | responses/data/createMockResponseSource.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F40 REQ-SOC-008 · REQ-SOC-006 — 타인 응답 반응 설정 | COM-06/07/09, SYS-01 / API-COM-017 | [API-COM-017](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-017) | [x] | [x] | responses/types.ts · responses/data/createMockResponseSource.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F41 REQ-SOC-006 — 토론 open·closed·hidden 변경 | COM-06, SYS-01 / API-COM-018 | [API-COM-018](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-018) | [x] | [x] | responses/types.ts · responses/ResponsesPanel.tsx; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F42 REQ-SOC-006 · REQ-SOC-009 — 응답 숨김·해제 | COM-06/07, SYS-01 / API-COM-019 | [API-COM-019](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-019) | [x] | [x] | responses/responseVisibility.ts · responses/ResponsesPanel.tsx; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F43 REQ-SOC-006 — Hidden responses 조회 | COM-06/07 / API-COM-020 | [API-COM-020](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-020) | [x] | [x] | responses/ResponsesPanel.tsx · responses/responseVisibility.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F44 REQ-SOC-007 · REQ-SOC-003 — 신고와 선택적 차단 접수 | COM-03/10 / API-COM-021 | [API-COM-021](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-021) | [x] | [x] | moderation/types.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F45 REQ-SOC-007 — 신고 명령 확정 결과 조회 | COM-10 / API-COM-022 | [API-COM-022](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-022) | [x] | [x] | moderation/types.ts; SOCIAL·Author/Responses; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F46 REQ-DISC-001 · REQ-DISC-004 · REQ-DISC-005 — 홈 탭 피드 | CAT-05, CNT, COM, LIB read ports / API-DIS-001 | [API-DIS-001](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-001) | [x] | [x] | feed/types.ts · feed/HomeFeedScreen.tsx · feed/useFeed.ts; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F47 REQ-DISC-002 · REQ-DISC-003 — Explore 섹션 조회 | CAT-01~07, CNT/COM / API-DIS-002 | [API-DIS-002](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-002) | [x] | [x] | search/SearchScreen.tsx · topics/types.ts; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F48 REQ-DISC-002 — 종류별 검색 | QRY-04: CAT/CNT/ACC/LIB/COM / API-DIS-003 | [API-DIS-003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-003) | [x] | [x] | search/catalogSearch.ts · search/SearchScreen.tsx · search/useSearch.ts · search/CatalogSearchResults.tsx; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F49 REQ-AUTH-005 · REQ-DISC-002 · REQ-DISC-003 · REQ-DISC-004 — 탐색·관심사 토픽 사전 | CAT-03 / API-DIS-004 | [API-DIS-004](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-004) | [x] | [x] | topics/types.ts · onboarding/OnboardingScreen.tsx · recommendations/RefineRecommendationsScreen.tsx; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F50 REQ-DISC-003 — 토픽 상세 | CAT-03/04/06/07, CNT/LIB/COM / API-DIS-005 | [API-DIS-005](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-005) | [x] | [x] | topics/TopicScreen.tsx · topics/types.ts; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F51 REQ-DISC-003 · REQ-READ-001 — 토픽의 글 목록 | CAT-05, CNT-06/03, COM / API-DIS-006 | [API-DIS-006](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-006) | [x] | [x] | topics/TopicScreen.tsx; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F52 REQ-DISC-003 — 큐레이션 미리보기 | CAT-05~07, LIB-01/02, CNT / API-DIS-007 | [API-DIS-007](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-007) | [x] | [x] | topics/types.ts · topics/TopicScreen.tsx; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F53 REQ-DISC-003 · REQ-DISC-004 · REQ-AUTH-005 — 추천 대상과 더 보기 | CAT-05, COM-01~03, ACC / API-DIS-008 | [API-DIS-008](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-008) | [x] | [x] | recommendations/RefineRecommendationsScreen.tsx · topics/DiscoveryScreen.tsx · onboarding/OnboardingScreen.tsx · community/types.ts; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F54 REQ-SOC-001 · REQ-DISC-003 · REQ-SHARE-001 — 작가·Publication 공개 프로필 | ACC-02, CAT-01/05, MEM public port, COM / API-DIS-009 | [API-DIS-009](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-009) | [x] | [x] | community/types.ts · community/PublicIdentityScreen.tsx; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F55 REQ-SOC-001 · REQ-WRITE-007 · REQ-DISC-003 — 작가·Publication 글 목록 | CNT-03/04, CAT-05, COM / API-DIS-010 | [API-DIS-010](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-010) | [x] | [x] | community/types.ts · editor/draftSource.ts · profile/ProfileScreen.tsx; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F56 REQ-SOC-001 · REQ-LIST-005 · REQ-LIST-006 — 공개 신원의 목록 목록 | LIB-01, COM-03, CAT-05 / API-DIS-011 | [API-DIS-011](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-011) | [x] | [x] | community/types.ts · public-lists/types.ts; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F57 REQ-SOC-001 · REQ-SOC-002 — 공개 Followers·Following 목록 | COM-01, ACC/CAT public query / API-DIS-012 | [API-DIS-012](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-012) | [x] | [x] | community/types.ts · community/ConnectionsScreen.tsx; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F58 REQ-READ-001 · REQ-DISC-003 — 본문 하단 관련 글 조회 | CAT-05, CNT, COM / API-DIS-013 | [API-DIS-013](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-013) | [x] | [x] | article/ReferenceArticleFooter.tsx · recommendations/useRecommendedArticles.ts; DISCOVERY·Explore/Refine/Author; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F59 REQ-SHARE-001 · REQ-SHARE-003 · REQ-SHARE-004 · REQ-READ-004 — 검증된 일반 공유 주소 조회 | QRY-06, CNT/LIB/ACC/CAT / API-SHR-001 | [API-SHR-001](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-shr-001) | [x] | [x] | sharing/ShareSheet.tsx · sharing/types.ts; SHARING·Sharing story/image; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F60 REQ-SHARE-002 · REQ-SHARE-003 · REQ-MEM-009 — Friend Link 발급 | SHR-01, CNT, MEM entitlement / API-SHR-002 | [API-SHR-002](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-shr-002) | [x] | [x] | sharing/ShareSheet.tsx · membership/types.ts; SHARING·Sharing story/image; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F61 REQ-SHARE-001 · REQ-SHARE-002 · REQ-SHARE-003 — 공유 링크 해석·접근 검증 | SHR-01, QRY-06, CNT/LIB/ACC/CAT / API-SHR-003 | [API-SHR-003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-shr-003) | [x] | [x] | sharing/types.ts · sharing/ShareSheet.tsx; SHARING·Sharing story/image; 기존 API 윤곽의 요구/흐름 연결. LC-R1~R4 수정 후 양방향 대조 완료; 실제 실행 LC-E01~03 별도 |
| LC-F62 REQ-SHARE-004 — 공유 카드·이미지 저장·OS 공유 | 기기 임시파일·ACC/AST 읽기 / N05·SHR-001 | [공유 경계](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#sharing) | [x] | [x] | ShareCard/ShareSheet/types·Sharing as image 분석; 본문 사진 미포함·native 저장과 Web 전달·취소 구분. CA-P03 영속 오프라인 잔여와 독립 |

### 공통 품질 대조

| 요구 | 이번 반영·검사 기준 | 검토 |
| --- | --- | --- |
| NFR-001 | 모든 API의 로그인/guest/owner·현재 Block/private·public identity 분리 | [x] |
| NFR-002 | 저장과 SaveTo 선택·reply 펼침·색상/캡처·scope/DB 원본 분리 | [x] |
| NFR-003 | 모든 변경 receipt/CAS·재추가/Undo·반응/clear·권한 철회 replay | [x] |
| NFR-004 | 모든 API 공통 취소/복귀/재진입/재시도·query 세대·부분 성공 | [x] |
| NFR-005 | LIB-017/COM-014의 불변 revision/UTF-16·SHR-001 구절·카드 파일 경계 | [x] |
| NFR-006 | 공유/앨범 권한·Web/native 효과·현재 플랫폼 adapter 재사용; 실제 기기 미검증 | [x] |
| NFR-007 | requestId/operationId·최소 receipt·신고/quote/token 로그 제외·신고 운영 인계 | [x] |
| NFR-008 | page fingerprint·query byte/숫자 한계·enum/DTO 호환·부하 실행 잔여 | [x] |
| NFR-009 | 현 FE/보관 자료·공식 문서·기술 제안·실제 미연동 증거 분리 | [x] |

### 규칙 준수

| 규칙 ID/절 | 적용 이유 | 상세 반영 위치 | 검토 근거·결과 | 예외·미해결/비대상 이유 |
| --- | --- | --- | --- | --- |
| ENG-RULE-001/002 | 현재 지시·과거 상태 분리 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#scope) | [x] LC-R4 대조: 현재 전체 재현·멤버십 유지, 오래된 MVP/9단계는 이력 | 제품/환경 변경 없음 |
| ENG-DESIGN-001 | 기술 선택·대안·영향 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#decisions) | [x] LC-R4 대조: LC-D01~09:typed FK/epoch/incarnation/scope/방문서명/digest/HMAC | 제품 정책 추가 없음 |
| API-SPEC-001 | 전 기능 상세 필드·실패·수용 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#protocol) | [x] LC-R4 대조: 61 계약·공통 DTO·정상/실패 JSON·REQ/FE 대응 | 최종 통합 OpenAPI 후속 |
| API-SEC-001·BE-SEC-001 | 소유/공개·권한 철회 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#access) | [x] LC-R4 대조: Block 방향·본인 메모/Highlight·private·replay current 은닉 | 실제 JWT/RLS 미검증 |
| API-WRITE-001·BE-TX-003 | 중복/유실/경합 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#transactions) | [x] LC-R4 대조: actor/target 잠금·CAS·receipt 재검사·Undo/incarnation·history 세대 | 실제 동시 테스트 LC-E01 |
| API-LIST-001·BE-QUERY-001 | 정렬/페이지/집계 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#queries) | [x] LC-R4 대조: 필터 후 count·서명 cursor·COLLECTION_CHANGED·fixture 숫자 분리 | 실행 계획/비용 LC-E01 |
| API-COMPAT-001 | FE adapter 호환 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#protocol) | [x] LC-R4 대조: JS 안전 정수·UTF16·초안 보존·세션 경계·current 판별형 | 구현 adapter는 후속 |
| BE-ARCH-001/002 | 모듈·공개 port·원본 소유 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#transactions) | [x] LC-R4 대조: library/community/catalog/sharing application, 타 모듈 repository 직접쓰기 없음 | 실제 패키지 미작성 |
| BE-TX-001/002/004 | 원자성/외부 호출/복구 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#transactions) | [x] LC-R4 대조: list 공개전환·response/quote·report+block·friend grant, 네트워크 밖 | outbox 최종 상세 영역5 |
| BE-KT-001/003 | 빌드·실행·설정 구분 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#handoff) | [x] LC-R4 대조: Kotlin/Spring 전제·DB/외부 실행 제외·후속 환경 검사 | 문서 작업에서 Gradle/환경 미변경 |
| BE-KT-002 | 타입/NULL/상태 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#protocol) | [x] LC-R4 대조: 안전 bigint·nullable·enum·판별 current·조건부 결과 | 코드 컴파일 후속 |
| BE-DOC-001 | 한글 코드 주석 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#scope) | N/A — N/A | 코드·클래스·함수 미작성; 구현 때 적용 |
| BE-PIPE-001~004 | 수집/생성 파이프라인 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#scope) | N/A — N/A | RSS/AI를 현재 재현 범위에 추가하지 않음 |
| DB-MODEL-001·DB-AUTH-001 | 앱 신원·소유·Auth 경계 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#undo) | [x] LC-R4 대조: Auth session 읽기 account adapter·신원 수명·사진 TTL 분리 | 실제 권한/삭제 검증 LC-E02 |
| DB-SCHEMA-001 | 컬럼/키/제약/시각 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#transactions) | [x] LC-R4 대조: 20표176열·SYS/CAT 확장·FK XOR/partial unique·API 필드 대조 | 전체 DDL/실행 후속 |
| DB-DOC-001 | 한글 SQL COMMENT 원문 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#scope) | [x] LC-R4 대조: DB 각 표 역할·열 의미 명시 | 실제 COMMENT 적용 후속 |
| DB-INDEX-001·DB-MIG-001 | 조회 근거와 이관 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#queries) | [x] LC-R4 대조: FK 역참조·순서/사용자/공개 partial·조합 unique·snapshot | migration/롤백 실행 후속 |
| SB-CONFIG-001·SB-DB-001 | 문서 조사와 연결 구분 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#evidence) | [x] LC-R4 대조: PostgreSQL/Supabase 공식 출처와 확인일·실접속 안 함 | 실제 role/SSL/프로젝트 설정 미검증 |
| SB-AUTH-001·SB-FILE-001 | 인증/사진·기기 경계 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#sharing) | [x] LC-R4 대조: JWT session_id·auth.sessions 확인 경계, AST public profile·현재 ShareCard | P01·CA-P03 독립 잔여 |
| QLT-WORK-001·QLT-LOOP-001 | 계획/추적/재검토 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#scope) | [x] LC-R4 대조: 본 체크리스트·LC-R1~후속 기록·변경 시 항목 재개 | 과거 완료를 신규 검토로 계산 안 함 |
| QLT-TEST-001/002·GATE-001 | 의미 있는 검사·격리 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#handoff) | [x] LC-R4 대조: DB↔API↔FE 시나리오·링크/JSON/ID·변경범위 검사 | 문서 검토와 실제 테스트 구분 |
| QLT-OPS-001·DONE-001 | 진단·완료 제한 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#handoff) | [x] LC-R4 대조: LC-E/H와 공급자 잔여·원문 로그 제외·전체 설계 미완료 | 운영 성능/출시 완료 선언 안 함 |
| UXUI README/MEDIUM_REFERENCE | 관찰·채택·미확인 구분 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#evidence) | [x] LC-R4 대조: 보관 ANALYSIS 단계/관찰과 현재 FE 우선·시각 규칙 비대상 | PNG/Gummble 새 전수 조사 없음 |
| FRONT ARCHITECTURE/STATE_AND_DATA | store/세션·실패/재진입 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#undo) | [x] LC-R4 대조: setScope·SaveTo 부분성공·요청세대·오류초안·메모리 상태 | 실제 source 교체/FE 테스트 후속 |
| FRONT CODE_CONVENTIONS/MOBILE_UI_AND_PLATFORM/TESTING_AND_DELIVERY/PERFORMANCE_AND_SECURITY | 입력·기기·민감값·증거 | [상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#sharing) | [x] LC-R4 대조: 문자 단위·native/Web 캡처·cancel·토큰/계정 격리 | 레이아웃/제품 코드/빌드 이번 비대상 |

<a id="lc-review"></a>

### LC-R1 — 초안 뒤 별도 대조·수정

- API 전체61개와20개 DB 표의 입력·결과·권한·버전 단위를 대조한다. 완료 표시는 아래 수정 후 재검토를 마친 때만 갱신한다.
- 발견: Follow PK 문구 충돌, scope ID 발급 주체, 제거 receipt의 미존재 필드 설명, History 동일 시각 tie-breaker 불일치. 표/프로토콜을 일치시켰다.
- 발견: 공개 About의 배열을 문자열로 쓴 오류·verified 누락, Explore 글 섹션의 미존재 더보기 연결, Friend grant 재응답의 접근 철회 결과형 누락. 현재 FE·기존 계정/카탈로그 타입과 대조해 수정했다.
- 발견: 삭제 응답 자리 판정을 전체 live descendant로 단순화할 가능성. responseRows의 직접 자식 판정과 root/row/child count를 분리해 명시했다.
- 재개: 콘텐츠 CA-F09/10/16과 계정 온보딩/공개 신원, 공통 T04/T05/T07/T08의 이번 영역 영향. CAT-05 배치 및 LIB-023/scope 표 추가를 원본에 반영하고 다시 대조할 때까지 미검토다.
- 공식 문서 확인은 실제 연결이 아니다. 실제 PG/SDK/기기 실행, 계정 P01, CA-P03은 완료로 바꾸지 않는다.


### LC-R2 — FE·기존 설계 재대조 및 보완

API61개/DB20개를 기능 명세의 LIBRARY·SOCIAL·DISCOVERY·SHARING 및 READ/AUTH 관련 절과 다시 대조했다. API별 FE 사용 지점은 기능표에, 주요 실제 분기 근거는 [영역 근거 표](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#evidence)에 연결했다. Medium ANALYSIS의 단계·관찰·미수록 분기와 FE의 보완은 구분했다. PNG 시각 검사/FE 테스트 실행 결과는 아니다.

- 공개 신원 About 배열·verified·bundle avatar·보관 가입월/관계 표시가 DTO/저장 원본에서 빠진 것을 보완했다. profile.reference와 Publication label은 실제 회원 자격을 대체하지 않는다. LC-F47~58·CA-F09/10/16·계정 SOC-001을 다시 열었다.
- 목록의 capturedStoryCount·baselineSaves/Claps·날짜 label과 글 반응 표시의 저장 위치가 없었다. LIB-01 reference_display 및 기존 CNT-04 interactionLabels로 제한하고 숫자로 허위 관계/응답을 생성하지 않도록 했다. LC-F02/03/13/31/32를 다시 열었다.
- Explore의 미등록 칩·부분 Staff Pick은 기존 UI bundle로 보존한다. 미등록 토픽을 실제 사전 행으로 생성하지 않는다. 홈/토픽에 신규 글을 자동 추가하는 초안 설명을 제거하고 현재 배치와 검색/자기 프로필을 구분했다. Following 빈 상태에 Featured 전용 추천 진입을 붙인 설명도 수정했다.
- CAT-05에 story 문맥·list 대상·ForYou/Explore/refine 등의 배치 matrix를 확장하고 기존 컬럼표/추적표도 같이 변경했다. 미완성 상세를 기존 문서에 조용히 덮어쓴 것이 아니라 영향 항목을 열고 재검토했다.

### LC-R3 — 권한·DB/DTO·예시 정합성 보완

- PublicListScreen의 Unlisted 조건을 다시 읽어 내 Library와 public 목록 조회 문맥을 명시했다. 공개 목록은 글 저자에게만 해당 Unlisted 카드를 보여주며 직접 원문 URL 허용과 혼동하지 않는다. LC-F02/03/52/56 및 NFR-001/008을 다시 열어 query·count·cursor·메모 노출을 대조했다.
- nullable CHECK의 UNKNOWN 우회 방지를 명시하고, response relevance를 현재 정수값과 일치시켰다. dateLabel·카드 sourceName·추천 avatar 누락도 보완했다.
- 목록 항목 JSON을 생성v1→추가v2→제거v3→Undo v4로 맞췄다. 메모/동일순열은 compositionVersion 불변, 저장 리스트의 saved 표시와 History/항목 카드의 viewed/bookmarked 상태를 수정했다.
- grant 재응답은 현재 권한 철회 시 current=unavailable만 반환한다. 검증에 grant.keyId/token_digest/MAC 대조를 명시했다. 메뉴 Share via의 실제 이미지 첨부나 본문 사진 캡처를 새로 추가하지 않았다.
- 초기 체크리스트 생성 과정에서 상세 본문이 행에 섞인 형식 문제를 발견해 기능·근거 한 행 구조로 교정했다. 실제 파일의 표 열 수/ID/checkbox를 다시 검사했다.

### LC-R4 — 수정 후 별도 반례 대조

아래는 **문서와 소스의 수작업 논리 대조 결과**다. 서버 요청/SQL/실기기 시뮬레이션을 실행했다는 뜻이 아니다. DB 열·제약과 API 입력/응답을 다시 따라가며 이전 발견 사항이 해결됐는지 확인했다.

| 반례·범위 | 대조한 계약과 판정 |
| --- | --- |
| 공개→private→public와 늦은 save | metadata CAS·publicEpoch·saved epoch·list 잠금; 옛 저장 부활 없음 |
| remove→새 add→옛 Undo/메모 | active removal 무효화·새 incarnation·item CAS; 새 메모 보존 |
| remove→이웃 이동→Undo | next 앞→prev 뒤→old index 상한, 전체 목록 과거 snapshot 복원 안 함 |
| 전체 목록 삭제→Undo/reorder/share | terminal list·payload 제거·현재 권한 확인; 모든 새 변경/공개 접근 거절 |
| active/end 역순·다른 Auth 세션 | 첫 end tombstone·scope/actor/session 결속; 재활성/타 세션 Undo 없음 |
| 프로세스 중단·Auth 확인 실패 | 명시 종료와 계정 adapter 폐기 확인 분리; 시간만으로 삭제 안 함 |
| 같은 범위 Highlight 재저장·삭제 후 옛 create | 불변 revision/UTF16·집합 CAS·새 UUID, snapshot 삭제와 현재 원문 접근 분리 |
| clear 전 visit 늦게 도착·clear replay 후 새 방문 | 서명 세대/개별 경계·최소 receipt, 옛 방문 부활·새 방문 삭제 없음 |
| Follow/email과 Unfollow·refollow | 같은 관계 version·새 Follow email off, off 전역 설정과 개인 선택 분리 |
| Block/Mute와 공개 About·댓글 | Block 방향·owner 화면의 하위 필터·mute 직접 읽기·공개 소개 예외 보존 |
| 반복 clap/react와 reset/delete | 개인 기여 CAS+receipt·실제 합계·삭제된 반응 효력0; baseline은 별도 |
| 부모 삭제 후 기존 자식·정상 하위 답글 | same-discussion FK·직접 부모 검사·author/parent 유지; 조상 삭제만으로 새 정상 하위 답글 금지 안 함 |
| deleted leaf·deleted parent·Relevant·Recent | responseRows의 직접 자식 판정·rootCount/row total 분리·본인 root 우선/신규 relevance0 |
| close/hidden과 edit/delete/react/hide | create/edit의 open 조건, delete/react의 별도 현재 조건, 관리자의 개별 숨김 해제 구분 |
| report+Block→Unblock→report replay | 원자 접수/최초 blockedWriterId만 조회, 재차단 없음 |
| query 중 공개/차단/순서 변경 | 같은 권한 snapshot으로 filter/count/page, cursor 불일치409·전체 ID 수집 후 reorder |
| 검색어/종류/탭 전환·미수록 카탈로그 | 첫 ID/현재 배열 순서·빈 검색/칩 경로·요청 세대, fixture8/500 정책 미채택 |
| 공개 목록 Unlisted와 직접 글 링크 | library/public view별 명시 조건·현재 글 저자 검사, 링크가 목록 노출 권한을 확대하지 않음 |
| Friend 발급/응답 유실/자격·접근 변경 | 본인 저자 또는 Friend·고정 grant/HMAC 복구·현재 접근 철회 시 URL 은닉, 새 만료 정책 없음 |
| Share image/OS 취소·권한·본문 사진 | 기기 adapter·제목/작성자/구절 카드·본문사진 미포함, 전달과 저장 성공 분리 |
| 계정/콘텐츠·후속 미디어/알림 | 사진/불변 revision·토픽/Follow·public profile 포트·목록 접근 version 인계. P01/CA-P03 별도 |
| DB·API 양방향과 규칙 | 20표176열, 61 API의 path/ID·타입/NULL/JSON·원본/파생값·잠금/제약·보존, COMMON/BACKEND/DB 적용 규칙23행 재대조 |

이 대조에서 추가 보완사항은 발견하지 않았다. LC-R1~R3에서 연 항목과 CA-F09/10/16·계정 SOC-001/온보딩 연결을 다시 확인했으며 기존 체크를 유지한다. 계정 SET-002/P01과 콘텐츠 CA-F17/CA-P03의 미완료 체크는 그대로다. 실제 데이터·실행 환경에서 발견되는 문제는 영향받은 행을 다시 열어 수정한다.

### LC-R5 — 최종 정적 검사·완료 제한

- 작성 **62/62**, 기능 계약 대조 **62/62**: 61 HTTP 계약+기기 공유1경계. 추가 요구사항 수가 아니다.
- 공통 품질 **9/9**, 적용 규칙 **23/23**, 비대상 **2**: 제품 코드 주석·RSS/AI 파이프라인은 이번 작업에 적용하지 않았다.
- JSON 예시183개 파싱·중복 key·공통 오류/버전/UUID/시간/주요 DTO 전 필드 검사를 통과했다. 61 API ID/method/path와 윤곽,20 DB ID/176컬럼 중복·링크/앵커·표 구조를 검사했다. 변경 문서29개(새 상세6·기존23), 로컬 링크7,875개·상세 표94개 검사 오류0건, `git diff --check` 통과다. 이 숫자는 문서 구조 검사 범위이며 실제 API 호출 수/제품 테스트 수가 아니다.
- 시작 파일1,326개 보존·HEAD 동일·AGENT/TODO 밖 변경 없음. 제품/환경/실제 Supabase 설정·DB 변경, 전체 DDL/OpenAPI, Git 커밋은 수행하지 않았다.
- 남은 것은 LC-E01(PG/API 동시성·Unicode·query 비용), LC-E02(Auth 세션 adapter 실제 권한/종결), LC-E03(운영 주소·키·딥링크/기기), LC-H01(회원 자격/표시 port), LC-H02(발송/통계), LC-H03(신고 운영 종결/보존 정책)이다. 상세 이유·영향·완료 조건은 [영역 인계](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#handoff)에 있다. 기존 Facebook P01·Unsplash 영속 오프라인 CA-P03을 해소했다고 하지 않는다.
- 재현 범위에 관한 새 사용자 의사결정은 요구하지 않는다. 다음 **결제·구독·혜택·미디어 상세**로 진행할 수 있으나 현재 서비스5단계 전체 완료·실제 연동 완료는 아니다.

## 조건부 6사안 보완 — 2026-12-05

[기술 계약·이유·대안·영향](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md) · [사안별 확인 자료](../AGENT/DESIGN/DB_API_INTEGRATION/validation/conditional-register.json) · [별도 재검토 기록](DB_API_STAGE5_REVIEW.md#six-conditions-20261205).

기존 검토를 그대로 승계하지 않고 AUD02/03, ANA02/03/04/06/07, SYS02 및 연결 MED/STA/NOT/MEM/AST 계약과 추적·DDL·OpenAPI 검사를 다시 열어 대조했다. 현재 통합은 저장73개·831컬럼·HTTP115개·요구80개다. 6사안의 기술 보완은 작성했으나 9개 조건부 행을 실제 검증 완료로 바꾸지 않았다. 상세 작성135/135·기존 계약 검토126/135·조건부9행/6사안이며 CA-F17과 MM-F15는 중복 집계하지 않는다. 다른 영역의 독립 잔여는 유지한다.

통계의 접수 완료 구조, 긴 본문 분할, 알림 분배·일정 키, 최소 원본 정리 순서는 문서로 보완했다. 실제 공급자 카탈로그·상품·자산 조건, 공개 자료로 확인되지 않는 제품 세부 동작, 실제 수집/발송/DB/기기 실행은 구분하여 남긴다. 이번 표는 전체80개 FE 동작의 재실사나 실제 실행 통과 기록이 아니다.

<a id="stage6-20261206"></a>

## 서비스6 전체 상세 설계 검토 — 2026-12-06

기준3699379. [전체 검토·요구/테이블/API별 판정·구현 인계](DB_API_STAGE6_REVIEW.md)에서 상세 영역1~5을 재검토했다. 음원 분할 설계의 최신 설명을 연결하고 권한·확정·중복·응답 유실·삭제·통계·수명을 대조했다. 작성135/135·계약 검토126/135·조건부9행/6사안과73테이블·831컬럼·115HTTP를 유지한다. 이번 검토 수행과 서비스5 전체 완료/계약 동결을 구분한다. 제품 구현·Supabase 설정·커밋은 하지 않았으며 정적/FE 시험·기존 일반PG 실행·이번 미실행은 연결 기록을 따른다.
