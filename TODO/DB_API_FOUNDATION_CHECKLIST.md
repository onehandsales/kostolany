# DB·API 공통 설계 기준·전체 테이블 구성 체크리스트

**실행 후속:** [fd77045 통합 DDL 격리 검증](../AGENT/DESIGN/DB_API_INTEGRATION/DATABASE_EXECUTION.md)에서 PG17/UTF8·migration 비슈퍼유저·app/관리 fixture 분리·전체 주석·제약을 실행 대조했다. 실제 Supabase 프로젝트/역할/Data API/Storage 검증은 별도이며 공통 계약 판정과 다른 영역 잔여는 변경하지 않는다.

**b22653b 기준 서비스5 전체 재검토 — 2026-12-05:** [최신 결과](DB_API_STAGE5_REVIEW.md). 공통 원본/파생·소유권·수명·영역 간 참조와80개 요구의 연결을 재대조했다. 본문에 남은 이전114HTTP/64+2 저장 집계를115/68+2로 통일하고, 원문728컬럼 타입/NULL 독립 검사와 DDL+manifest 동시 오류 반례를 추가했다. 전체70표/789컬럼의 구조·한글 주석·168FK 정적 검사는 통과했다. 기존 T/P/E 및 조건부9행/6사안과 실제 실행 미완료 판정은 유지한다.

**내부 순서6 통합 대조 — 2026-12-05:** [통합 DDL·OpenAPI](../AGENT/DESIGN/DB_API_INTEGRATION.md)에 현재70개 저장 구조·789컬럼·115개 HTTP를 연결했다. TABLE_CATALOG 분류 합계66→70, SET-002의 NOT01/NOT004·005 추적을 보완했다. 한글 주석·FK·공통 타입·원본 대응은 정적 검사했으며 실제 PG 적용/제약/주석/경합·역할·성능은 미실행이다. [별도 검토와 잔여](DB_API_INTEGRATION_CHECKLIST.md)를 따르고 기존 T/P/E 항목의 독립 미완료를 완료하지 않는다.

**영역5 영향 재대조 — 2026-12-04:** NOTI001~004·STATS001/002와 AUTH004/SET002/READ001 연결을 [영역5 상세](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md)에서 확장했다. NOT010 추가로 HTTP115개, NOT07/08·ANA04/05 추가 및 SYS02 채택으로 저장70개(기본68/조건부2)·조회7개다. 새 자료의 작성/재검토 판정은 [영역5 기록](DB_API_DETAIL_CHECKLIST.md#ns-review)을 따른다. 과거 완료 판정으로 새 계약/실제 실행을 자동 완료 처리하지 않는다.

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../AGENT/PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**T08 후속 — 2026-12-04:** 계정4종/콘텐츠/사진 최소 표식 및 파일 만료 계약을 [상세 후속 검토](DB_API_DETAIL_CHECKLIST.md#content-followup)에서 재검토했다. 현재 범위의 기술 계약은 보완했고 실제 파일/기기 검증은 미수행이다. 아래 과거 T08 미완료는 해당 시점의 기록이며 현재 해결 범위는 계정 Facebook·결제·신고·통계 보존 등 전체 T08 완료와 구분한다.

**콘텐츠 영향 재검토 — 2026-12-04:** CAT-05 멘션 순서, SYS-01 초안 저장 receipt, AST-02 예약 asset, QRY-01 준비 보호와 양방향 추적 항목을 다시 열어 상세와 대조했다. 세부 발견/재검토와 T08 잔여는 [콘텐츠 검토 기록](DB_API_DETAIL_CHECKLIST.md#content-assets-progress)을 따른다. 아래 기존 공통 검토 수치는 당시 기록이다.

**후속 연결 — 2026-12-04:** 공통 기준의 기존 검토 결과는 보존한다. 계정 물리 컬럼·가상 기본값·명령 receipt·조건부 연결 구체화는 [계정 상세](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md), 영향 검토는 [상세 체크리스트](DB_API_DETAIL_CHECKLIST.md)에서 관리한다. 현재 계정4종/콘텐츠/사진의 최소 표식·만료 계약은 위 후속에서 보완했다. 다른 영역의 T08 보존과 실제 구현 검증은 별도로 남는다.

기준일: 2026-12-03 · 시작 HEAD: `6d59f9c` · 상태: 작성 80/80 · 반복 검토2 80/80 — 2개 모호함 보완 후 최종 대조 추가 발견 0건

이번 작업은 사용자 진행표 5번의 첫 작업이다. 기존 모바일 로드맵 7단계·실행 계획의 서비스 순서3 안에 해당한다. DB·API 상세 설계 전체, 전체 컬럼·DDL·최종 JSON/OpenAPI·실제 DB 검증은 미완료다.

[입력 요구사항](../AGENT/DESIGN/REQUIREMENTS.md) · [기능 명세](../AGENT/DESIGN/FUNCTIONAL_SPEC.md) · [관계 초안](../AGENT/DESIGN/DATA_MODEL.md) · [API 윤곽](../AGENT/DESIGN/API_OUTLINE.md)

## 완료 판정

작성: 공통 기준·저장 위치·테이블/조회/비서버 구성이 연결되어 있음. 검토: 해당 요구의 기능·API·데이터 및 실제 근거를 대조하고 발견 사항을 보완했음. 각 상태는 독립 기록하고 영향받은 검토를 다시 연다.

<a id="checklist"></a>

## 요구별 진행

| 요구 ID | 기능명 | 설계 연결 | 작성 | 검토 | 발견 사항·남은 작업 |
| --- | --- | --- | --- | --- | --- |
| REQ-AUTH-001 | 가입·로그인 수단 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-auth-001) | [x] | [x] | [대조 근거](#v01): Auth와 AppUser/온보딩·외부 연결 분리 확인; T01 실제 공급자·bootstrap 상세, T05 기기 등록은 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-AUTH-002 | 이메일 입력·인증 코드 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-auth-002) | [x] | [x] | [대조 근거](#v01): Auth와 AppUser/온보딩·외부 연결 분리 확인; T01 실제 공급자·bootstrap 상세, T05 기기 등록은 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-AUTH-003 | 로그인 유도와 원래 맥락 복귀 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-auth-003) | [x] | [x] | [대조 근거](#v01): Auth와 AppUser/온보딩·외부 연결 분리 확인; T01 실제 공급자·bootstrap 상세, T05 기기 등록은 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-AUTH-004 | 로그아웃·계정 전환·복원 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-auth-004) | [x] | [x] | [대조 근거](#v01): Auth와 AppUser/온보딩·외부 연결 분리 확인; T01 실제 공급자·bootstrap 상세, T05 기기 등록은 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-AUTH-005 | 관심사·팔로우·온보딩 재개 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-auth-005) | [x] | [x] | [대조 근거](#v01): Auth와 AppUser/온보딩·외부 연결 분리 확인; T01 실제 공급자·bootstrap 상세, T05 기기 등록은 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-AUTH-006 | 온보딩 알림 선택 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-auth-006) | [x] | [x] | [대조 근거](#v01): Auth와 AppUser/온보딩·외부 연결 분리 확인; T01 실제 공급자·bootstrap 상세, T05 기기 등록은 후속; [최신 반복 검토](#recheck-20261203-2) |
| NFR-001 | 인증·소유권·공개 범위·자격 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-001) | [x] | [x] | [대조 근거](#v13): 인증/소유권·현재 접근·혜택을 전 API/후보에 적용; 실제 A/B 권한 검사 후속; [최신 반복 검토](#recheck-20261203-2) |
| NFR-002 | 확정 데이터·임시 상태·설치 상태 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-002) | [x] | [x] | [대조 근거](#v13): 원본·파생·계정/설치/화면 상태와 조건부 저장 구분; 실제 캐시/초기화 후속; [최신 반복 검토](#recheck-20261203-2) |
| NFR-003 | 중복·동시 수정·응답 유실 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-003) | [x] | [x] | [대조 근거](#v13): 동일명령·새의도·version·삭제후재추가·외부 불명 경계; 실제 경합/rollback 후속; [최신 반복 검토](#recheck-20261203-2) |
| NFR-004 | 로딩·오류·취소·복귀 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-004) | [x] | [x] | [대조 근거](#v13): 400/401/403/404/409·조회/변경/확정 결과·Cancel/Close 구분; 최종 오류JSON 후속; [최신 반복 검토](#recheck-20261203-2) |
| NFR-005 | 본문·선택·파일 수명 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-005) | [x] | [x] | [대조 근거](#v13): JSONB 문서+참조·UTF-16 표현·파일/Undo/오프라인 수명; 실제 파일/선택 검사 후속; [최신 반복 검토](#recheck-20261203-2) |
| NFR-006 | iOS·Android·접근성 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-006) | [x] | [x] | [대조 근거](#v13): OS/Auth/구매/기기 원본 구분; iOS/Android 실제 연동 검사 미수행; [최신 반복 검토](#recheck-20261203-2) |
| NFR-007 | 결과 추적·민감 정보 보호 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-007) | [x] | [x] | [대조 근거](#v13): request/operation 추적·민감값 보호·보존 수치 미확정 표시; 실제 로그/권한 검증 후속; [최신 반복 검토](#recheck-20261203-2) |
| NFR-008 | 성능·호환·복구 조건 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-008) | [x] | [x] | [대조 근거](#v13): cursor/동률·정확한수치·호환·집계/캐시 복구; 수치한도/성능/DDL 검증 후속; [최신 반복 검토](#recheck-20261203-2) |
| NFR-009 | 명세·mock·제품·외부 증거 구분 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#nfr-009) | [x] | [x] | [대조 근거](#v13): 설계/FE mock/보관 원본/공식 문서/실제 설정·실행 근거 분리; 전체 상세 설계 완료 아님; [최신 반복 검토](#recheck-20261203-2) |
| REQ-DISC-001 | 홈 피드와 탭 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-disc-001) | [x] | [x] | [대조 근거](#v02): catalog/discovery 소유·조회 투영/정렬/개인 필터 확인; T05 색인·cursor·실제 선정 기준 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-DISC-002 | 종류별 검색 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-disc-002) | [x] | [x] | [대조 근거](#v02): catalog/discovery 소유·조회 투영/정렬/개인 필터 확인; T05 색인·cursor·실제 선정 기준 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-DISC-003 | Explore·토픽·큐레이션 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-disc-003) | [x] | [x] | [대조 근거](#v02): catalog/discovery 소유·조회 투영/정렬/개인 필터 확인; T05 색인·cursor·실제 선정 기준 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-DISC-004 | 추천 조정·관심사 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-disc-004) | [x] | [x] | [대조 근거](#v02): catalog/discovery 소유·조회 투영/정렬/개인 필터 확인; T05 색인·cursor·실제 선정 기준 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-DISC-005 | Show less와 Undo | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-disc-005) | [x] | [x] | [대조 근거](#v02): catalog/discovery 소유·조회 투영/정렬/개인 필터 확인; T05 색인·cursor·실제 선정 기준 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-LIST-001 | 글 저장·Save to | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-list-001) | [x] | [x] | [대조 근거](#v04): 소유 XOR·소속/메모/순서·공개 철회·특정 제거 Undo 확인; T04 제약·경합·보존 수치 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-LIST-002 | 목록 생성·메타데이터·삭제 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-list-002) | [x] | [x] | [대조 근거](#v04): 소유 XOR·소속/메모/순서·공개 철회·특정 제거 Undo 확인; T04 제약·경합·보존 수치 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-LIST-003 | 메모·항목 순서 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-list-003) | [x] | [x] | [대조 근거](#v04): 소유 XOR·소속/메모/순서·공개 철회·특정 제거 Undo 확인; T04 제약·경합·보존 수치 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-LIST-004 | 항목 제거·Undo | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-list-004) | [x] | [x] | [대조 근거](#v04): 소유 XOR·소속/메모/순서·공개 철회·특정 제거 Undo 확인; T04 제약·경합·보존 수치 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-LIST-005 | 공개 전환·타인 목록 저장 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-list-005) | [x] | [x] | [대조 근거](#v04): 소유 XOR·소속/메모/순서·공개 철회·특정 제거 Undo 확인; T04 제약·경합·보존 수치 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-LIST-006 | 목록 소유자·방문자 행동 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-list-006) | [x] | [x] | [대조 근거](#v04): 소유 XOR·소속/메모/순서·공개 철회·특정 제거 Undo 확인; T04 제약·경합·보존 수치 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEDIA-001 | 글 듣기·재생 제어·옵션 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-media-001) | [x] | [x] | [대조 근거](#v09): 서버 음원 조건부·다운로드/아이콘 기기 원본 확인; T06 엔진·영속 파일·오프라인 자격 미검증; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEDIA-002 | 목록 다운로드 관리 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-media-002) | [x] | [x] | [대조 근거](#v09): 서버 음원 조건부·다운로드/아이콘 기기 원본 확인; T06 엔진·영속 파일·오프라인 자격 미검증; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEDIA-003 | 영속 오프라인 읽기 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-media-003) | [x] | [x] | [대조 근거](#v09): 서버 음원 조건부·다운로드/아이콘 기기 원본 확인; T06 엔진·영속 파일·오프라인 자격 미검증; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEDIA-004 | Friend 커스텀 앱 아이콘 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-media-004) | [x] | [x] | [대조 근거](#v09): 서버 음원 조건부·다운로드/아이콘 기기 원본 확인; T06 엔진·영속 파일·오프라인 자격 미검증; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-001 | 멤버십 진입 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-001) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-002 | 플랜·주기·가격 안내 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-002) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-003 | 실제 구매 대상 검증 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-003) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-004 | 구매·성공·환영 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-004) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-005 | 구매 실패·취소·세션 변경 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-005) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-006 | 구매 응답과 확정 기록 대조 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-006) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-007 | 중복·역순 구매 결과 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-007) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-008 | 현재 플랜·변경 제한 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-008) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-009 | 혜택 자격 검사 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-009) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-010 | 구독 재조회·구매 복원 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-010) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-011 | 갱신·해지·만료·환불 결과 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-011) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-MEM-012 | 혜택 설명·현재 읽기 경계 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-mem-012) | [x] | [x] | [대조 근거](#v08): 명령/거래/구독/이벤트/자격 분리 확인; T03 실제 상품·검증/복원·역순/복수 구독 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-NOTI-001 | 알림함·대상 이동·읽음 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-noti-001) | [x] | [x] | [대조 근거](#v10): 필드별 선호·설치 세대·현재 target·발행/전송 구분 확인; T05 공급자·편성/발송 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-NOTI-002 | 푸시·이메일·Digest 선호 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-noti-002) | [x] | [x] | [대조 근거](#v10): 필드별 선호·설치 세대·현재 target·발행/전송 구분 확인; T05 공급자·편성/발송 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-NOTI-003 | 기기 알림 권한·실제 수신 경계 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-noti-003) | [x] | [x] | [대조 근거](#v10): 필드별 선호·설치 세대·현재 target·발행/전송 구분 확인; T05 공급자·편성/발송 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-NOTI-004 | Digest 최근 발행분·날짜 선택 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-noti-004) | [x] | [x] | [대조 근거](#v10): 필드별 선호·설치 세대·현재 target·발행/전송 구분 확인; T05 공급자·편성/발송 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-READ-001 | 본문과 공통 행동 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-read-001) | [x] | [x] | [대조 근거](#v06): 본문 표현·개인 강조 snapshot·이력 삭제 경계 확인; T02/T04 버전·선택/삭제 프로토콜 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-READ-002 | 설명 수준과 기본 수준 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-read-002) | [x] | [x] | [대조 근거](#v06): 본문 표현·개인 강조 snapshot·이력 삭제 경계 확인; T02/T04 버전·선택/삭제 프로토콜 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-READ-003 | 개인 하이라이트 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-read-003) | [x] | [x] | [대조 근거](#v06): 본문 표현·개인 강조 snapshot·이력 삭제 경계 확인; T02/T04 버전·선택/삭제 프로토콜 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-READ-004 | 구절 Copy·Respond·Share | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-read-004) | [x] | [x] | [대조 근거](#v06): 본문 표현·개인 강조 snapshot·이력 삭제 경계 확인; T02/T04 버전·선택/삭제 프로토콜 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-READ-005 | 읽기 기록과 삭제 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-read-005) | [x] | [x] | [대조 근거](#v06): 본문 표현·개인 강조 snapshot·이력 삭제 경계 확인; T02/T04 버전·선택/삭제 프로토콜 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SET-001 | 앱·본문 표시 설정 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-set-001) | [x] | [x] | [대조 근거](#v01): Display 전체값·Reading 독립값·Auth 이메일·OS 경계 확인; T01/T08 세부 DTO/검증 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SET-002 | 계정 정보·Facebook·관계 설정 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-set-002) | [x] | [x] | [대조 근거](#v01): Display 전체값·Reading 독립값·Auth 이메일·OS 경계 확인; T01/T08 세부 DTO/검증 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SET-003 | Help·Terms·Privacy·앱 평가 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-set-003) | [x] | [x] | [대조 근거](#v01): Display 전체값·Reading 독립값·Auth 이메일·OS 경계 확인; T01/T08 세부 DTO/검증 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SET-004 | More app controls | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-set-004) | [x] | [x] | [대조 근거](#v01): Display 전체값·Reading 독립값·Auth 이메일·OS 경계 확인; T01/T08 세부 DTO/검증 후속; [최신 반복 검토](#recheck-20261203-2) |
| REQ-STATS-001 | 본인 글 Monthly·Lifetime 통계 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-stats-001) | [x] | [x] | [대조 근거](#v11): 개인 이력 독립·UTC/집계 완료/null/정수 확인; T05 실측 인정·중복/guest/집계 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-STATS-002 | 집계 기간·0·미집계·새로고침 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-stats-002) | [x] | [x] | [대조 근거](#v11): 개인 이력 독립·UTC/집계 완료/null/정수 확인; T05 실측 인정·중복/guest/집계 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SHARE-001 | 대상별 링크·OS 공유 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-share-001) | [x] | [x] | [대조 근거](#v09): 일반주소 파생·Friend grant·카드 기기 수명 확인; T07 도메인/토큰·외부열기 검증 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SHARE-002 | Friend Link 자격 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-share-002) | [x] | [x] | [대조 근거](#v09): 일반주소 파생·Friend grant·카드 기기 수명 확인; T07 도메인/토큰·외부열기 검증 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SHARE-003 | 링크 열기·현재 권한 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-share-003) | [x] | [x] | [대조 근거](#v09): 일반주소 파생·Friend grant·카드 기기 수명 확인; T07 도메인/토큰·외부열기 검증 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SHARE-004 | 카드 미리보기·색상·이미지 저장 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-share-004) | [x] | [x] | [대조 근거](#v09): 일반주소 파생·Friend grant·카드 기기 수명 확인; T07 도메인/토큰·외부열기 검증 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-001 | 프로필 편집·작가 상세·관계 목록 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-001) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-002 | 팔로우·작가 이메일 구독 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-002) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-003 | 음소거·차단·해제 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-003) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-004 | 글·목록 박수 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-004) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-005 | 댓글·답글 작성·정렬·편집·삭제 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-005) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-006 | 토론 관리·이용 원칙 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-006) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-007 | 신고·선택적 차단 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-007) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-008 | 댓글·답글 반응 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-008) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-SOC-009 | 긴 댓글·답글 펼침 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-soc-009) | [x] | [x] | [대조 근거](#v05): 관계 종류·공개 프로필/회원이력·토론/삭제/반응/신고 확인; T04 구체 FK/원자성·입력 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WEB-001 | 홈·Contents·Launch·정책·Support | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-web-001) | [x] | [x] | [대조 근거](#v12): 6개 정적 경로·브라우저 설정·mailto 확인; 서버 접수/탈퇴 테이블 없음. T09 운영값/실제 호스팅 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WEB-002 | 푸터 언어·테마 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-web-002) | [x] | [x] | [대조 근거](#v12): 6개 정적 경로·브라우저 설정·mailto 확인; 서버 접수/탈퇴 테이블 없음. T09 운영값/실제 호스팅 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WEB-003 | 문의 작성·메일 전달·삭제 안내 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-web-003) | [x] | [x] | [대조 근거](#v12): 6개 정적 경로·브라우저 설정·mailto 확인; 서버 접수/탈퇴 테이블 없음. T09 운영값/실제 호스팅 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WRITE-001 | 문서 입력·서식 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-write-001) | [x] | [x] | [대조 근거](#v03): 최신 Draft/불변 revision/receipt·참조/hold 확인; T02 업로드·원자 발행·실제 버전/컬럼 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WRITE-002 | Undo/Redo·작성 사진 경계 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-write-002) | [x] | [x] | [대조 근거](#v03): 최신 Draft/불변 revision/receipt·참조/hold 확인; T02 업로드·원자 발행·실제 버전/컬럼 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WRITE-003 | 사진·멘션 삽입 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-write-003) | [x] | [x] | [대조 근거](#v03): 최신 Draft/불변 revision/receipt·참조/hold 확인; T02 업로드·원자 발행·실제 버전/컬럼 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WRITE-004 | 자동 저장·초안 목록·재개 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-write-004) | [x] | [x] | [대조 근거](#v03): 최신 Draft/불변 revision/receipt·참조/hold 확인; T02 업로드·원자 발행·실제 버전/컬럼 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WRITE-005 | 발행 미리보기·옵션 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-write-005) | [x] | [x] | [대조 근거](#v03): 최신 Draft/불변 revision/receipt·참조/hold 확인; T02 업로드·원자 발행·실제 버전/컬럼 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WRITE-006 | 발행 명령·확정 결과 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-write-006) | [x] | [x] | [대조 근거](#v03): 최신 Draft/불변 revision/receipt·참조/hold 확인; T02 업로드·원자 발행·실제 버전/컬럼 상세 남음; [최신 반복 검토](#recheck-20261203-2) |
| REQ-WRITE-007 | 발행 후 초안 종결·노출 | [구성·API·기능 연결](../AGENT/DESIGN/DB_API_FOUNDATION/TRACEABILITY.md#req-write-007) | [x] | [x] | [대조 근거](#v03): 최신 Draft/불변 revision/receipt·참조/hold 확인; T02 업로드·원자 발행·실제 버전/컬럼 상세 남음; [최신 반복 검토](#recheck-20261203-2) |

<a id="review-evidence"></a>

## 작업·검토 기록

- 착수: HEAD `6d59f9c`, clean 확인. 추적/비제외 파일 1,315개 SHA-256 보존 기준 기록. 사용자 범위는 AGENT/TODO 문서이며 실제 DB·제품 코드·Git 커밋은 제외한다.
- 진행: 입력 문서·Backend/Common/DB 규칙과 원본/FE 연결을 읽고 전체 테이블 후보 및 비테이블 배치를 도출 중이다. 작성·검토 완료를 선표시하지 않는다.

- 작성1: 공통 BASE-01~10, 구성 후보71개(기본DB60·조건부DB4·조회7), 논리 객체 저장 지도,80개 요구·116개API 양방향 연결을 작성했다. 아직 검토는0/80이다.
- 작성 중 발견/반영: 알림 선호를 표시 설정과 같은 전체값으로 저장하면 필드별 실패 경계를 잃으므로 필드별 전용행을 제안했다. History 삭제 후 활성행만 남기는 안으로는 늦은 방문을 판정할 수 없어 clear/글별 경계를 배치했다. AssetReference·Entitlement·북마크·NotificationTarget은 별도 원본 테이블을 강제하지 않고 조회/기존행으로 배치했다. 이는 기존 기능 변경이 아닌 이번 저장 설계 선택이다.

- 대조1 보완: DIS009의 writer 멤버십 표시/회원 이력에 QRY-03 연결을 추가했다. AST001은 외부 검색 결과이며 자체 DB행이 필수가 아니라는 경계로 수정했다. 조건부 STA003을 유지 필수처럼 표현한 문구를 고쳐 서버 관측만으로 충분하면 제거 가능함을 보존했다.
- 대조2 보완: DATA_MODEL의 catalog/discovery 소유권과 후보표의 content/discovery 분산 표기가 달라 Publication·작성권·Topic·관련/편성의 소유자를 기존 계약에 맞췄다. 공통 receipt/outbox의 물리 기록 책임과 업무 실행 주체를 구분했다. 알림 typed target은 현재 작가/글/목록/글 응답으로 제한하고, 예시 강조/발췌/축약 수치는 실제 사용자 활동 원본이 아닌 표시 자료로 분류했다.
- 위 항목은 아직 검토가 열린 작성본에서 발견하여 보완했다. 기존 REQUIREMENTS/FUNCTIONAL_SPEC/DATA_MODEL/API_OUTLINE의 기능 계약을 변경하지 않았으므로 과거 기능 검토 전체를 취소하지 않는다. 새 표의 영향 요구는 검토 완료 전에 재대조한다.

<a id="semantic-review"></a>

## 기능·데이터·API·FE/Medium 대조 근거

아래 검토는 실제 코드/문서의 계약과 이번 저장 구성을 대조한 결과다. 표의 사례를 실제 서버나 기기에서 실행한 테스트 결과로 표시하지 않는다. 원본63개는 ANALYSIS의 업무 규칙 요약·미수록 경계와 기존 F01~F63 연결을 확인했고, 27개 FE 영역·C01~C72는 기존 추적표의 누락/연결을 확인했다. 소스는 아래 핵심 구현/타입을 선택하여 확인했으며 FE 모든 파일 전체행·이미지 전수 관찰이나 Gummble 재조회는 이번 검토 범위가 아니다.

| 근거 | 실제 대조한 계약·자료 | 교차 사례와 결과 |
| --- | --- | --- |
| <a id="v01"></a>V01 계정/설정 | [AUTH](../AGENT/DESIGN/FUNCTIONAL_SPEC/AUTH_ONBOARDING.md), [ACCOUNT](../AGENT/DESIGN/API_OUTLINE/ACCOUNT.md), [공개 신원 타입](../FE/src/features/community/types.ts), [규칙/신원](../AGENT/DESIGN/DATA_MODEL.md#account) | Auth성공/DB실패 bootstrap, 이메일 신원병합 금지, 온보딩 관심사와follow, OS선택 구분. 표시 전체값·읽기 기본값·공개프로필/회원이력 원본 분리로 배치 |
| <a id="v02"></a>V02 탐색/카탈로그 | [DISCOVERY](../AGENT/DESIGN/FUNCTIONAL_SPEC/DISCOVERY.md), [DIS](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md), [검색 구현](../FE/src/features/search/catalogSearch.ts), [카드 타입](../FE/src/features/feed/types.ts), [Medium Explore](../medium/flows/Explore/ANALYSIS.md) | 공개/Unlisted/private·kind·정렬/count 필터, 큐레이션 미리보기와목록순서 구분. catalog/discovery 소유권 수정·fixture 표시자료 경계 보완. ML/인기산식·원문 미수록 내용을 새로 확정하지 않음 |
| <a id="v03"></a>V03 문서/발행/파일 | [WRITING](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md), [CNT/AST](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md), [draftSource](../FE/src/features/editor/draftSource.ts), [publishing](../FE/src/features/editor/publishing.ts), [Medium 발행](../medium/flows/Home/Publishing%20a%20story/ANALYSIS.md) | 같은 draft 발행1회·응답유실 결과확인·늦은save 종결, 옵션/참조 원자성·Undo파일 보호. AST001검색에 강제저장 제거. 작성권을 catalog 조회로 연결; 실제 공급자/파일 검증은 미실행 |
| <a id="v04"></a>V04 목록 | [LIBRARY](../AGENT/DESIGN/FUNCTIONAL_SPEC/LIBRARY.md), [LIB001~015](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md), [목록 source](../FE/src/features/bookmarks/data/createMockUserListSource.ts), [목록 제거 원본](../medium/flows/Library/List%20detail/Removing%20a%20story/ANALYSIS.md) | 두목록중하나제거·부분Save to·항목메모/순서·제거뒤재추가·Undo·private→public의SavedList 미복원. 원문/별도파일 보존과receipt/incarnation 배치 일치 |
| <a id="v05"></a>V05 관계/토론 | [SOCIAL](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md), [COMMUNITY](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md), [응답 source](../FE/src/features/responses/data/createMockResponseSource.ts), [관계 타입](../FE/src/features/community/types.ts) | Follow+writer email, countedclap와boolean반응, 동일신고 재전송뒤Unblock 보존. 삭제부모 아래 타인자식/작성자 유지·직접삭제부모 새답글거부·정상자식 경계, viewer가owner일때의차단 적용을 보존 |
| <a id="v06"></a>V06 구절/강조 | [READING](../AGENT/DESIGN/FUNCTIONAL_SPEC/READING.md), [LIB016~018](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-016), [선택 표현](../FE/src/features/highlights/selectionDocument.ts), [강조 source](../FE/src/features/highlights/data/createMockHighlightSource.ts) | UTF-16/두LF/선택지원경계·서로게이트·본문표현 버전, 기존같은구절시각 보존·block후 개인snapshot 조회/삭제와 원문접근 구분. 새저장 incarnation으로옛삭제 영향 차단 |
| <a id="v07"></a>V07 이력/삭제 세대 | [LIB019~022](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-019), [이력 store](../FE/src/features/reading-history/createReadingHistoryStore.ts), [이력 source](../FE/src/features/reading-history/data/createMockReadingHistorySource.ts), [삭제 원본](../medium/flows/Home/Refine%20recommendations/Reading%20history/Clearing%20history/ANALYSIS.md) | 개인 최신방문과삭제경계/통계 독립. clear재시도가이후신규방문삭제하지않음·삭제이전늦은방문복구금지. 전체snapshot모의save를서버전체교체API로복제하지 않음 |
| <a id="v08"></a>V08 결제/자격 | [MEMBERSHIP](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEMBERSHIP.md), [MEM](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md), [관계](../AGENT/DESIGN/DATA_MODEL.md#membership), [Medium 구매](../medium/flows/Onboarding/Subscribing%20to%20Medium/ANALYSIS.md) | 시도/검증거래/series/서버event/복원 결과 분리, 동일거래여러시도·역순·타계정복원·pending미승급·불명후조회. 공개badge는검증projection. 실제상품/가격·JWS/RTDN필드/실거래 미검증 |
| <a id="v09"></a>V09 공유/미디어 | [SHARING](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md), [MEDIA](../AGENT/DESIGN/FUNCTIONAL_SPEC/MEDIA.md), [API경계N03/N05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#n05), [미디어관계](../AGENT/DESIGN/DATA_MODEL.md#media) | Friend발급자격·일반주소파생, grant와일반URL 구분. download는설치+계정 cache·제거Undo가파일복원아님; 현재기기아이콘·OS권한, 서버음성조건부. 미정TTL/유예를새정책으로확정안함 |
| <a id="v10"></a>V10 알림/Digest | [NOTIFICATIONS](../AGENT/DESIGN/FUNCTIONAL_SPEC/NOTIFICATIONS.md), [NOT](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md), [알림 store](../FE/src/features/notifications/createNotificationStore.ts), [원본 설정](../medium/flows/Profile/Settings/Changing%20notification%20settings/ANALYSIS.md) | 서로다른필드성공독립·두빈도분리·설치A→B→A·이동후read만Retry·invalidtarget미읽음·최근10발행분≠보존기간. NotificationTarget병합은현재target제약보존 |
| <a id="v11"></a>V11 통계 | [통계기능](../AGENT/DESIGN/FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001), [STA](../AGENT/DESIGN/API_OUTLINE/NOTIFICATIONS_STATS.md#api-sta-001), [검증코드](../FE/src/features/story-stats/statsValidation.ts), [Medium 통계](../medium/flows/Profile/Story%20stats/ANALYSIS.md) | UTC기간/asOf·일별둘다null 또는정수·월간정수합·Lifetime정수·일부글미집계 구분. history삭제/조회새로고침으로Reads변경안함. STA003/원시receipt조건부 수정, 실제측정정의 T05 유지 |
| <a id="v12"></a>V12 비서버/Web | [WEB](../AGENT/DESIGN/FUNCTIONAL_SPEC/WEB.md), [N01~N06/INT01~05](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md), [기능 추적](../AGENT/DESIGN/FUNCTIONAL_SPEC/TRACEABILITY.md) | Web6경로·언어/테마·문의mailto/복사·삭제안내, 시트/정렬/펼침/OS/설치 상태에 서버테이블 강제없음. SupportTicket·새탈퇴·AI/RSS·payout·paywall 등 범위 확장없음 |
| <a id="v13"></a>V13 공통 규칙 | [NFR001~009](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md), [공통 개발 규칙](../AGENT/SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md), [API규칙](../AGENT/SOFTWARE_AGENT/COMMON/API_CONTRACT.md), [Backend](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md), [Transaction](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md), [DB](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md), [Supabase](../AGENT/SOFTWARE_AGENT/DB_AGENT/SUPABASE_SETUP.md) | BASE01~10·소유모듈/publicport·신원·JSONB/정규화·NULL/단위·400·receipt/version·짧은transaction·외부호출·삭제/보존·민감값/한도·변경추적 확인. 실제스키마/DDL/런타임 검증과분리 |

V01~V13은 이번 검토 묶음이며 신규 요구사항이나 새로운 완료 단계 번호가 아니다. REQ-READ-005·REQ-DISC-004는 V07, REQ-SOC-001은 V01/V02/V08도 함께 적용한다.

<a id="remaining"></a>

## 미해결 사항과 다음 작업

| 구분 | 남은 내용 | 이번 완료와의 관계 |
| --- | --- | --- |
| 영역별 상세 설계 | 컬럼 타입/길이/필수·FK/unique/check/index·version 전달·최종JSON/에러code·정렬/페이지수치·migration/DDL/OpenAPI | 다음 단계. 이번 표를 생성 가능한 최종스키마로 사용하지 않음 |
| 외부 계약·실제 설정 | Auth 공급자/OTP/JWT설정·Facebook, Storage bucket/권한/검증, Apple/Google 상품/가격/거래/복원·역순효력, 사진/음성/발송/도메인 | 일부 공식 일반 경계만 확인. 공급자별 문서/실제값/실행증거 별도 필요 |
| 정책으로 임의 확정하지 않은 값 | 실제 판매가·운영자/연락처·도메인, 측정인정/guest·보존수치·복수구독·링크/오프라인 관련 권리 변화 | 기존 T01~T09의 인계. 현 재현을 막는 새 사용자 결정 발견 없음; 실제 권리변경이 필요해지면 선택지/영향과 함께 사용자 결정 요청 |
| 조건부 구성 | outbox·서버음원·측정receipt, 검색물리화·provider event 연결·파일정리 보조 | 각 조건/대안은 저장지도에 명시; endpoint마다 행/queue를 강제하지 않음 |
| 실제 구현·검증 | 제품코드·DB설정/DDL적용·네트워크/실거래·앱/기기·성능/복구 | 이번에 수행하지 않음. 과거 기기/자동검사 수치를 새 결과로 사용하지 않음 |

다음은 [영역별 순서](../AGENT/DESIGN/DB_API_FOUNDATION.md#handoff)의 계정·프로필·온보딩·설정부터 DB/API를 함께 상세화한다. 이전 검토를 무효화하는 변경이 생기면 해당 요구행의 검토를 `[ ]`로 바꾸고 영향 ID/변경 이유/재검토 근거를 기록한다. 작성 여부는 내용이 여전히 존재하는 경우 유지하며, 검토를 다시 했다는 근거 없이 체크만 복구하지 않는다.

<a id="final-validation"></a>

## 최종 검증

- 구조 검사1: 새 문서5개, 요구80/API116/후보71, 로컬 링크3,389개 오류0. 제품/원본 등 AGENT·TODO 밖 기존파일1,152개 SHA-256 동일, 시작HEAD 유지 확인. 이후 기존 진입·진척 문서10개 연결을 반영하여 최종 재검사를 진행한다.
- 최종 대조3: V01~V13과 보완한 소유권/조건부저장/공개badge/알림target/표시자료를 다시 읽고 확인한 범위에서 추가 기능 누락·소유권 충돌·중복 원본 문제를 발견하지 않았다. 이는 원본 미수록 정책·실제 공급자/DB 검증까지 문제가 없다는 보장이 아니다.
- 최종 구조 검사: 신규5개+기존 연결10개, 총15개 Markdown. 요구80·API116·후보71의 ID/역참조·표 셀 수·중복 anchor 및 로컬 링크4,769개 오류0. AGENT/TODO 밖 기존파일1,152개 SHA-256 동일, 시작HEAD `6d59f9c` 유지. `git diff --check`와 신규5개 문서의 별도 공백 검사 통과. 기존 명시적 앵커, 입력 요구사항/기능/API 상세24개 파일의 착수 시 SHA-256, F01~F63·C01~C72 연결 보존 확인. 기존 문서 변경은 연결/진척·400선택 인계에 한정하며 제품·medium 원본·실제DB는 변경하지 않았다.
- 상태: 공통 기준·전체 구성의 작성/검토만 완료. 전체 DB·API 상세 설계는 진행 중이며 Git 커밋/push는 수행하지 않았다.

<a id="recheck-20261203"></a>

## 사용자 요청 추가 검토 — 2026-12-03

- 이전 최종검토/검사 수치는 이력으로 보존한다. 이번에는80개 요구의 검토를 모두 다시 열었다. 기존 설계와 요구·기능·API·실제 FE 및 Medium 근거의 의미를 다시 대조하고, 새 발견/보완·마지막 검토·실제 확인 범위를 이 절에 기록한다. 전체 상세 설계/제품구현/DB변경/커밋은 범위 밖이다.

### 추가 발견 — 6개 항목 보완·재대조 완료

| 항목 | 확인한 문제 | 근거·영향 | 보완 방향 |
| --- | --- | --- | --- |
| R01 알림 행위자 | 구성표가 actor를 선택으로 기재했으나 현재 알림 계약은 필수 | [논리 알림](../AGENT/DESIGN/DATA_MODEL.md#notifications), [ReaderNotification/validateInbox](../FE/src/features/notifications/types.ts), REQ-NOTI-001 | 현재 다섯 알림 종류의 행위자 필수 관계를 복구. 행위자 없는 시스템 알림 정책은 추가하지 않음 |
| R02 토픽 공유 | 일반 주소의 원본과 API 연결에 Topic 누락 | [공유 대상 타입](../FE/src/features/sharing/types.ts), [SHR-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-001), REQ-SHARE-001/003 | QRY-06·Topic의 발급/해석 연결 보완 |
| R03 호출·저장 연결 | 내부 발송기록이 알림 조회/설정 API에 연결되고, 음성 목록에 준비/음원 기록이 필수처럼 연결됨. 개인 삭제에 현재 원문/차단 의존이 섞이고 신규 Follow의 차단 의존은 빠짐 | [내부 처리](../AGENT/DESIGN/API_OUTLINE/BOUNDARIES.md#internal), [LIB-016~022](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-016), [COM-002/003](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md#api-com-002), [MED-001](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-med-001) | HTTP와 내부 처리 연결 구분, 무관한 연결 제거·현재 권한 연결 보완, 요구/후보/API 양방향 재생성 |
| R04 파일 정리 경합 | 사용처 재조회만으로는 조회 직후 새 참조와 외부 삭제가 겹치는 경우를 막지 못함 | [AST-005](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-ast-005), [트랜잭션 규칙](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md), NFR-003/005 | 새 참조/hold 확정과 정리 확보가 동일한 자산 상태를 원자적으로 검사하도록 공통 기준 보완. 외부 호출은 트랜잭션 밖 |
| R05 발급 링크 응답 유실 | digest와 결과 참조만으로는 발급 token 원문을 복구할 수 없어 기존 링크 재응답 근거 부족 | [SHR-002](../AGENT/DESIGN/API_OUTLINE/MEMBERSHIP_MEDIA.md#api-shr-002), REQ-SHARE-002/003·NFR-003/007 | 같은 발급 결과를 복구하는 서명 재구성 근거 또는 보호된 token 보관 조건 명시. 암호/키/수명 상세는 T07 |
| R06 집계 복구 | 원시 측정 보존은 조건부인데 집계를 무조건 재계산 가능하다고 표현 | [통계 관계](../AGENT/DESIGN/DATA_MODEL.md#analytics), [통계 검증](../FE/src/features/story-stats/statsValidation.ts), REQ-STATS-001/002·NFR-008 | 원본 보존 범위 내 재집계와 그 밖의 집계 복구 근거를 구분. 실제 보존·복구 계약은 T05/T08 |

### 보완 후 재검토 근거

| 항목 | 보완한 문서·관계 | 다시 대조한 결과 |
| --- | --- | --- |
| R01 | DB-NOT-03·저장 지도 | DATA_MODEL의 actor AppUser 1 및 FE의 필수 actorId/actorName 검증과 일치. 현재 종류를 행위자 없는 시스템 알림으로 확장하지 않음 |
| R02 | QRY-06·DB-CAT-03·DB-ACC-02·공유 저장 지도·양방향 색인 | Story/구절·작가·Publication·Topic·공개 List를 모두 원본에 연결. 일반 URL 생성이 저장행을 만들지 않는 계약 유지 |
| R03 | 후보↔HTTP/INT↔요구의 연결, STORAGE_MAP 내부 처리 | 발송기록은 INT-03 전용, 음성 후보는 엔진 사전과 자격 조회 분리. 일반 알림 설정에서 Follow/전송기록 의존 제거. 온보딩 단계와 별도 Follow/기기 등록 분리. 개인 강조·이력 삭제의 원문 접근 의존 제거, 신규 Follow/작가 이메일·박수의 Block 연결 보완. CNT001의 DocumentReference 연결을 추가하고 토픽 사전 CNT008의 불필요한 DraftTopic 연결 제거. 내부 전용 후보의 요구 연결도 유지 |
| R04 | BASE-08·DB-AST-01·QRY-01·INT-04 | 참조 확정→정리 시 참조 보호, 정리 확보→새 참조 시 성공 금지의 양 순서를 설계 수준에서 대조. 삭제 결과 불명 상태·저장 키/세대·외부 호출 경계 포함. 실제 잠금/Storage 경합 시험은 아직 안 함 |
| R05 | BASE-05·DB-SHR-01·저장 지도 | 발급 성공→응답 유실→같은 명령 재조회에서 grant 참조뿐 아니라 기존 URL 복구 근거도 요구. digest 검증과 token 복구 역할 분리. 발급자 자격·수신자 접근 및 미정 만료 정책을 바꾸지 않음 |
| R06 | BASE-09·DB-ANA-01·집계 분류·INT-05·저장 지도 | 재생 가능한 원본 보존 구간과 집계 checkpoint/백업 복구를 구분. 조건부 측정기록을 전량 원시 이벤트로 바꾸지 않음. Monthly null/완료0·Lifetime 정수·이력과 통계 분리 계약 유지 |

- 전체 대조: 기능 71개·공통 품질 9개의 소유/저장/삭제/연계 및 수용 기준, API 116개의 인증/권한·상태 변화, DATA_MODEL의 객체·관계·책임·원자적 효과를 공통 기준/71개 후보/저장 지도와 다시 비교했다. 이 과정에서 발견한 CNT001/CNT008 연결도 R03에 포함해 보완하고 역방향을 다시 검사했다. 상위 요구·기능·논리 관계·API 계약을 변경할 필요는 발견하지 않았다.
- 실제 FE 재확인 지점: [공유 대상/미리보기](../FE/src/features/sharing/types.ts), [공유 실행](../FE/src/features/sharing/ShareSheet.tsx), [사진 준비·보유 인터페이스](../FE/src/features/editor/imageSource.ts), [알림 타입·검증](../FE/src/features/notifications/types.ts), [알림 저장·읽음 재시도](../FE/src/features/notifications/createNotificationStore.ts), [통계 검증](../FE/src/features/story-stats/statsValidation.ts)과 [통계 화면](../FE/src/features/story-stats/StoryStatsScreen.tsx)을 확인했다. 서버 구현이 없는 부분은 기존 기능/API 계약에서 요구한 결과와 이번 저장 근거를 대조한 것이며 FE 모의 동작을 서버 실행 증거로 쓰지 않았다.
- Medium 추가 재확인: [통계의 관찰/미확인 경계](../medium/flows/Profile/Story%20stats/ANALYSIS.md), [알림 설정의 관찰/미확인 경계](../medium/flows/Profile/Settings/Changing%20notification%20settings/ANALYSIS.md). 전체 63개 흐름과 FE 27영역은 기존 추적 연결의 보존을 검사했다. 원본 이미지 전수 재관찰·최신 Gummble 재조회·FE 모든 파일 전체행 재독을 수행한 것으로 표시하지 않는다.
- 마지막 대조: 위 6개 보완과 요구/API/후보/내부 처리의 양방향 연결을 다시 검토한 범위에서 추가 누락·모순은 발견하지 않았다. R04/R05/R06은 공통 불변식과 필요한 저장 근거까지 보완했으며 실제 상태 컬럼·잠금/복구 구현·암호/키·보존 수치는 기존 T02/T05/T07/T08 상세 설계 항목으로 남는다.
- 완료 표시는 이번 **공통 설계 기준·전체 테이블 구성**의 문서 검토에만 적용한다. 전체 DB·API 상세 설계, 실제 외부 계약/DB/기기/결제 검증 완료는 아니다. 다음은 계정·프로필·온보딩·설정의 DB/API 상세 설계이며 Git 커밋은 별도 요청 전까지 진행하지 않는다.
- 추가 검토 최종 검사: 요구80·HTTP116·구성후보71·내부 처리5, 양방향 연결과 후보→요구 역참조 일치. 검토 체크80/80. 현재 변경 문서15개의 로컬 링크4,942개·앵커·표 셀 수 오류0, `git diff --check` 및 신규문서5개의 별도 공백 검사 통과. 15개는 이전 작성 작업을 포함한 전체 미커밋 문서 수이며 **이번 검토에서 변경한 파일은 위 설계4개+체크리스트1개로 총5개**다.
- 보존 검사: 이번 검토 시작 시 파일1,320개 중 변경 허용5개 이외1,315개 SHA-256 동일, 파일 추가/삭제 없음. 최초 설계 착수 기준으로도 AGENT/TODO 밖1,152개 파일과 입력 계약24개 보존, F01~F63·C01~C72 및 기존 앵커 보존. HEAD `6d59f9c` 유지. 제품/원본 자료/실제DB·커밋/push 변경 없음.

<a id="recheck-20261203-2"></a>

## 사용자 요청 반복 검토 2 — 2026-12-03

- 이전 검토 결과를 이력으로 보존하고 공통 기준·전체 구성의 80개 검토 항목을 다시 열었다. 이번에는 생성→변경→삭제→재시도의 수명, 공개/개인 권한, 외부 결과 확정, 원본/파생값 관계를 교차 대조한다. 발견하면 보완 후 영향 관계를 다시 검토하며 새로운 발견이 없는 마지막 대조의 범위와 한계를 기록한다. 전체 상세 설계·제품 코드·실제 DB·Git 커밋은 이번 범위가 아니다.

### 대조 1 — 발견·보완

| 항목 | 발견한 모호함 | 근거·영향 | 반영 |
| --- | --- | --- | --- |
| R2-01 문서/저장 버전 | 공통 버전 표에서 schemaVersion·mutationVersion·공개 contentVersion은 구분했지만 FE의 편집 documentVersion과 서버 expectedStoredVersion의 차이가 빠짐 | [EditorDocument](../FE/src/features/editor/editorModel.ts), [현재 저장 source](../FE/src/features/editor/draftSource.ts), [CNT-005/006](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005), REQ-WRITE-001/002/004/006/007·NFR-003/005 | BASE-03·Draft 후보·저장 지도에 편집 순서와 서버 CAS 기준 분리. payload/옵션 동일성·종결 검사 유지. 상세 컬럼/JSON·충돌 재적용은 기존 T02 |
| R2-02 중복 명령 대상 결속 | fingerprint의 payload가 body만을 뜻하는지 불명확. URL 대상이 다른 빈-body 삭제를 같은 요청으로 잘못 판정할 여지 | [NFR-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#nfr-003), [LIB-006](../AGENT/DESIGN/API_OUTLINE/LIBRARY.md#api-lib-006), [BE-TX-003](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md#be-tx-003--중복-요청동시-수정재시도), 변경 API 공통 | BASE-05·mutation_receipt 후보·저장 지도에 정규 대상/행동/기대 version·세대를 명령과 결속. 토큰 갱신·추적 requestId는 업무 변경과 구분. 공급자 식별 별도 유지 |

두 항목은 새 기능/제품 정책 추가가 아니라 기존 NFR·API 계약을 공통 저장 기준으로 옮길 때 남은 모호함이다. 기존 요구·기능·데이터 관계·API 윤곽의 동작 계약과 후보/연결 ID는 유지한다. 수정 후 다음 대조에서 영향 범위를 다시 확인한다.

### 대조 2 — 보완 후 경계 사례·영향 재검토

아래는 문서/소스의 의미 대조이며 실제 DB·기기에서 실행한 시험이 아니다. 현재 공통 기준 10개·구성 후보 71개·저장 지도를 읽고 API 116개의 입력/검증과 실패/취소/재시도/동시 변경 행을 대조했다. NFR-001~009 및 기존 [X01~X13 통합 수용 기준](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#cross-feature-acceptance)에서 필요한 저장 근거도 다시 확인했다.

| 확인한 경계 | 설계와 다시 비교한 결과 |
| --- | --- |
| 여러 편집 후 한 번 저장·Undo/Redo | 편집 version과 서버 저장 version의 증가 횟수가 달라도 같은 값으로 가정하지 않음. [editorHistory](../FE/src/features/editor/editorHistory.ts)의 Undo 증가와 CNT005의 expectedStoredVersion을 함께 보존 |
| 두 기기의 같은 문서 version·서로 다른 본문 | 숫자만 같다고 중복 성공으로 처리하지 않고 고정 payload/옵션과 저장 기대 버전을 검사. 큰 편집 version이 오래된 서버 기준을 무시하는 근거가 아님 |
| 저장 성공 응답 유실·그 뒤 발행/종결 | 같은 명령의 확정 결과 조회와 최신 상태 재조회 구분. 성공 결과 복구가 늦은 save 재실행/초안 부활이 되지 않음. [draftSource](../FE/src/features/editor/draftSource.ts)의 종결/내용 대조 및 CNT005~007 유지 |
| 동일 명령 ID·다른 대상 또는 의도 | URL의 목록/글/응답/설치 ID, 관계 종류, action, 기대 세대가 판정 자료에 포함됨. [목록 source](../FE/src/features/bookmarks/data/createMockUserListSource.ts)도 listId를 fingerprint에 포함함을 재확인. 토큰 갱신과 추적 requestId 변경은 새 업무가 아님 |
| 개인 삭제·제거 후 재추가·Undo | Highlight incarnation·History clear/글별 경계·ListItem 제거 receipt를 유지. 차단 후 개인 저장 인용 조회/삭제와 원문 열기 구분. 불가능한 History Undo나 삭제 목록 복구를 추가하지 않음 |
| 목록 비공개→재공개·관계 해제 | SavedList의 자동 부활 금지, 원문/다른 목록 보존. Unfollow와 작가 이메일 off는 한 확정, Block/Mute는 Follow 원본 삭제 아님. 목록명 정규화/중복 제한은 LIB004/005의 기존 확정 계약이며 상세 제약을 이번에 누락된 새 제품 정책으로 분류하지 않음 |
| 댓글 삭제·숨김·토론 닫힘·반응 | [응답 source](../FE/src/features/responses/data/createMockResponseSource.ts)와 COM014~020의 작성자/부모/숨김 조건 재대조. 작성자 표시·타인 자식 유지, 인용 제거, 삭제 부모 직접 답글 금지와 보존된 정상 자식의 답글 허용 경계 유지 |
| 구매 불명·복원·역순 결과·자격 철회 | 전문 구매/거래/공급자 이벤트 식별을 앱 공통 명령과 합치지 않음. pending 미승급, 과거 구매 성공과 현재 entitlement 구분. 실제 상품·공급자 필드/ack·복수 구독 상세는 기존 T03 |
| 프로필/본문 파일 교체·정리 경쟁 | 이전 R04의 참조/hold와 정리 확보 상호 배제 유지. 외부 삭제 불명 상태에서 새 참조를 확정하지 않음. 일반 사진·서버 음원·기기 사본의 정리 근거 구분 |
| 알림 설정·읽음·설치 계정 변경 | NOT004/005는 필드별 version, 표시 설정은 전체 snapshot. FE 전역 snapshot을 서버 필드 version으로 그대로 대입하는 구현을 확정하지 않음. 이동 후 읽음만 Retry·A→B→A 등록 세대 유지; 최종 adapter/발송 계약은 T05 |
| 공유·미디어·통계 | 이전 R01~R06 보완 유지. Friend URL 재복구·토픽 공유, 음성 사전의 조건부 서버 경계, 기기 다운로드 소유, UTC·null/0·집계 복구 근거와 이력 분리에서 새 모순 없음 |
| 비서버·Web·현재 범위 | N01~N06의 Auth/OS/화면/설치/정적 책임 유지. 새 SupportTicket·탈퇴 실행·AI/RSS·무료화·paywall 추가 없음. 멤버십/결제/혜택 재현 범위 보존 |

- Medium 재대조: [발행의 미확인 경계](../medium/flows/Home/Publishing%20a%20story/ANALYSIS.md), [목록 항목 제거·Undo의 미확인 경계](../medium/flows/Library/List%20detail/Removing%20a%20story/ANALYSIS.md)를 확인했다. 문서 version·명령 fingerprint는 Medium 내부 구현을 관찰한 결과가 아니라 기존 FE/API 계약을 만족시키기 위한 이번 서버 기준이다.
- 최종 의미 대조 결과: R2-01/02 보완 뒤 위 경계와 영향된 공통 규칙·후보·저장 지도를 다시 비교한 범위에서 **추가 보완사항 0건**. 이전 R01~R06이 되돌아간 부분이나 새 기능 범위 변경도 발견하지 않았다. 새 정책 질문은 추가하지 않았다.
- 한계: 전체 FE 파일/원본 이미지 전수 재관찰·Gummble/외부 공식 문서 재조회·실제 DB 동시 실행은 이번 추가 검토에 포함하지 않았다. 원본의 미수록 분기, 공급자 실설정, 영역별 컬럼/JSON/DDL·실제 연동 검증은 기존 인계로 남으며 이번 문서 검토 완료와 구분한다.
- 최종 구조 검사: 요구80(작성/검토80/80)·HTTP116·구성후보71·내부 처리5의 연결과 역방향 일치. 현재 미커밋 문서15개의 로컬 링크4,958개·앵커·표 구조 오류0. `git diff --check`, 신규문서5개 별도 공백 검사 통과. 이전 검토 수치를 재사용하지 않고 이번 결과로 확인했다.
- 변경·보존 검사: 반복 검토2에서는 공통 기준·구성표·저장 지도·체크리스트 **4개 파일만 변경**했다. 이번 시작 기준 추적/비제외 파일1,320개 중 나머지1,316개 SHA-256 동일, 파일 추가/삭제 없음. 후보/API/요구 연결을 바꾸지 않아 TRACEABILITY는 그대로 보존했다. 최초 착수 기준으로도 입력 계약24개·AGENT/TODO 밖1,152개·기존 앵커/F01~F63/C01~C72 보존 확인. HEAD `6d59f9c` 유지, 제품 코드·실제 DB·커밋/push 변경 없음.
- 판정: 공통 설계 기준·전체 테이블 구성의 반복 문서 검토 완료. 발견한 R2-01/02를 보완하고 최종 대조에서 추가 발견0건을 확인했다. 전체 DB·API 상세 설계 완료로 표시하지 않으며 다음 작업은 계정·프로필·온보딩·설정의 영역별 상세 설계다.

## 영역3 상세 인계 — 2026-12-04

[상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md)와 [검토](DB_API_DETAIL_CHECKLIST.md#lc-review)에 LIB-023/DB-LIB-09·CAT-05 배치 확장·기존 계정 공개 metadata/보관 표시의 영향을 연결했다. T04 목록/소통과 T05 탐색·T07 공유 주소·T08 이번 명령/Undo 최소 수명을 구체화했으며 실제 환경과 다른 영역의 잔여를 닫지 않는다. CA-T01/CA-P02는 유지하고 계정 P01·CA-P03은 별도 잔여다. Friend 자격/public membership 포트는 다음 결제·구독·혜택 상세, 알림/발송/Stats 포트는 그다음 영역에 넘긴다. 제품/DB 미변경·Git 커밋 미실행이다.

## 조건부 6사안 보완 — 2026-12-05

[기술 계약·이유·대안·영향](../AGENT/DESIGN/DB_API_DETAIL/CONDITIONAL_CONTRACTS.md) · [사안별 확인 자료](../AGENT/DESIGN/DB_API_INTEGRATION/validation/conditional-register.json) · [별도 재검토 기록](DB_API_STAGE5_REVIEW.md#six-conditions-20261205).

기존 검토를 그대로 승계하지 않고 AUD02/03, ANA02/03/04/06/07, SYS02 및 연결 MED/STA/NOT/MEM/AST 계약과 추적·DDL·OpenAPI 검사를 다시 열어 대조했다. 현재 통합은 저장73개·831컬럼·HTTP115개·요구80개다. 6사안의 기술 보완은 작성했으나 9개 조건부 행을 실제 검증 완료로 바꾸지 않았다. 상세 작성135/135·기존 계약 검토126/135·조건부9행/6사안이며 CA-F17과 MM-F15는 중복 집계하지 않는다. 다른 영역의 독립 잔여는 유지한다.

통계의 접수 완료 구조, 긴 본문 분할, 알림 분배·일정 키, 최소 원본 정리 순서는 문서로 보완했다. 실제 공급자 카탈로그·상품·자산 조건, 공개 자료로 확인되지 않는 제품 세부 동작, 실제 수집/발송/DB/기기 실행은 구분하여 남긴다. 이번 표는 전체80개 FE 동작의 재실사나 실제 실행 통과 기록이 아니다.

<a id="stage6-20261206"></a>

## 서비스6 전체 상세 설계 검토 — 2026-12-06

기준3699379. [전체 검토·요구/테이블/API별 판정·구현 인계](DB_API_STAGE6_REVIEW.md)에서 공통 기준을 재검토했다. 소유 원본·조회7개·비HTTP6개·내부5개·모듈/TX·앱/관리 스키마와 실제 적용 전제를 대조했다. 작성135/135·계약 검토126/135·조건부9행/6사안과73테이블·831컬럼·115HTTP를 유지한다. 이번 검토 수행과 서비스5 전체 완료/계약 동결을 구분한다. 제품 구현·Supabase 설정·커밋은 하지 않았으며 정적/FE 시험·기존 일반PG 실행·이번 미실행은 연결 기록을 따른다.
