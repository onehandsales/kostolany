# Medium 원본 동일 재현을 위한 보완 작업

Facebook 제외 결정은 문서에 반영됐으며 현재 FE 모의 기능 제거는 [후속 구현 잔여](FE_MEDIUM_BACKEND_HANDOFF.md#facebook-removal-20261204)다. P01을 공급자 대기로 다시 열지 않는다. 현재 상세 설계의 다음 영역은 결제·구독·혜택·미디어이며 CA-P03 확인은 별도 진행한다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../AGENT/PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**현재 설계 진척 — 2026-12-04:** [목록·소통·탐색·공유](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md)의 20개 테이블·61개 API와 기기 공유 경계를 작성·검토했다. 기능 체크62/62·공통 품질9/9·적용 규칙23/23(비대상2)이며 실제 실행 검증과 구분한다. [작성·검토 기록](DB_API_DETAIL_CHECKLIST.md#library-community-progress)이 최신 판정 원본이다. 계정 P01은 Facebook 제외로 종결했고 남은 계정 메뉴 계약은 재대조했다. 콘텐츠16/17·Unsplash 영속 오프라인 CA-P03 및 실제 연동 검증은 별도 잔여다. 현재 서비스10단계의5 내부 영역3이며 모바일 재현7단계와 구분한다. 다음은 결제·구독·혜택·미디어 상세 설계다. 전체 DB/API·통합 DDL/OpenAPI·실제 연동은 미완료이며 아래 이전 시점의 기록은 당시 이력이다.

<a id="current-residuals"></a>

## 현재 잔여와 처리 방향 — 2026-12-02

전체 단계는 [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md#current-progress), 제품 범위는 [Medium 재현 후 축소 결정](../AGENT/PROJECT_SCOPE.md#medium-first-20261202)을 따른다. 이 문서는 남은 문제와 지원 경계를 관리한다. 6단계 감사와 추가 iOS 안내 검사 순회는 종료했으며, 아래 잔여를 새 사용자 검사 결과 대기로 계산하지 않는다.

**최신 재현 기준:** [현재 FE·보관 Medium의 멤버십·구독·결제·혜택까지 유지](../AGENT/PROJECT_SCOPE.md#reproduction-baseline-20261202)하는 [요구사항](../AGENT/DESIGN/REQUIREMENTS.md)을 작성했다. Q08의 실제 결제/서버 연동은 후속 설계·구현 대상이다. 무료화·혜택 해제·AI·새 문의/탈퇴 정책을 현재 잔여로 추가하지 않는다.

**기능 명세 진척:** [전체 명세](../AGENT/DESIGN/FUNCTIONAL_SPEC.md)의 작성·문서 검토를 마쳤다. 요구별 상태·발견/보완·재개는 [전용 체크리스트](FUNCTIONAL_SPEC_CHECKLIST.md), 후속 기술 계약은 [T01~T09](../AGENT/DESIGN/FUNCTIONAL_SPEC/COMMON.md#design-handoff)에서 관리하며 기존 Q08의 실제 연동 미완료는 유지한다.

**DB·API 설계 진척 — 2026-12-03:** [공통 기준·전체 테이블 구성](../AGENT/DESIGN/DB_API_FOUNDATION.md) 작성·문서 검토를 마쳤다. [전용 체크리스트](DB_API_FOUNDATION_CHECKLIST.md)의 남은 영역별 컬럼/JSON·공급자/운영값을 이어 처리한다. 전체 상세 설계·Q08 실제 연동은 미완료이며 이 문서에 같은 작업표를 복제하지 않는다.

**분류 기준:** `구현 상태`와 `현재 필수 범위 여부`를 분리한다. 발행·공유·편집 Undo/Redo·작성 사진 선택은 이미 구현된 FE 동작이다. 읽기 기록 삭제 후 Undo는 현재 요구에서 제외하며, 초안 직접 삭제·읽기 사진 경계 선택 등 원본 미확인 추가 동작도 자동 개발 과제로 삼지 않는다. [항목별 제품 결정](../AGENT/PROJECT_SCOPE.md#optional-scope-20261202)에 따라 범위 제외와 실제 구현 완료를 구분한다. 아래 과거 판정은 해당 시점의 근거로 보존한다.

| 항목 | 구현·검증 상태 | 근거 | 현재 필수 범위·다음 조치 | 처리 시점 |
| --- | --- | --- | --- | --- |
| Q07 모바일 안내 검사 | Android·iOS 순회 종료, 새 결과 대기 0개 | [모바일 요약](FE_MOBILE_EXECUTION_01_RESULT.md#current-mobile-status) | 기존 결과 보존. 수정 영향이나 새 결함이 있을 때 해당 조작만 확인 | 1·3~6단계 종료 근거 |
| V07 편집기 기준선 | iOS Bold·부제 약 1.45pt 움직임 미해결 | [기준선 관찰](FE_MOBILE_EXECUTION_01_RESULT.md#ios-editor-format-fix-20261130) | 재현 조건·원인을 바탕으로 해당 부분 보완 및 검증 | 시각 차이 보존. 현재 설계 진입의 필수 선행 조건 아님 |
| V09/V28 간헐 경고 | 애니메이션 listener 경고의 원인·재발 방지 미해결 | [Close 경고](FE_MOBILE_EXECUTION_01_RESULT.md#ios-draft-reopen-warning-20261201), [알림 검사 재현](FE_MOBILE_EXECUTION_01_RESULT.md#ios-notification-saving-warning-20261201) | 기능 통과와 분리해 재현·원인·보완 범위를 기록 | 별도 FE 보완. 경고 숨김으로 해결 처리하지 않음 |
| 초기 iOS 세부 조작 | 개별 기록의 미보고/미확인 유지 | [모바일 별도 잔여](FE_MOBILE_EXECUTION_01_RESULT.md#mobile-residuals-20261202) | 기존 보고의 적용 범위를 확인하고 필요한 조작만 구분 | 관련 기능 변경·검증 범위를 정할 때 |
| Q02/Q06 및 화면별 차이 | 원본 서체·일부 자산/배치, 사진 선택 모드 차이 유지 | [공통 디자인 종료표](FE_COMMON_DESIGN_02_RESULT.md#stage-2-closeout-20261127), [Q06](#q06) | 새 원본 근거·결함·제품 결정이 있는 항목만 재검토 | 2단계 종료 경계 및 필요 시 개별 보완 |
| Q12 사용자 수용 차이·보류 | 현재 아이콘·Save to 구분선 선택 유지. Android 기본 메뉴 제거 보류 | [사용자 확정 차이](FE_MEDIUM_PARITY_22_RESULT.md#boundaries) | 완료한 선택을 재수정 과제로 등록하지 않음 | 사용자 결정이 바뀔 때만 재검토 |
| Q03 및 U 질문 | 원본 정책·미수록 동작의 미확인 유지 | [미확인 목록](MEDIUM_PARITY/UNKNOWN.md), [H01~H11](FE_MEDIUM_PARITY_22_RESULT.md#handoff) | 현재 기능 명세에 필요한 질문을 선별. 263묶음을 모두 필수 개발·선행 결정으로 계산하지 않음 | 7단계 요구사항·기능 명세 |
| Q04/Q05/Q06/Q11/V19 | 초안 직접 삭제·읽기 기록 삭제 후 Undo·읽기 사진 경계·정책 개인 선택·AirPlay/큐 미지원. 편집 Undo/Redo·작성 사진 선택은 구현 | [지원 경계](FE_MEDIUM_PARITY_22_RESULT.md#boundaries), [제품 결정](../AGENT/PROJECT_SCOPE.md#optional-scope-20261202) | 읽기 기록 복구는 현재 요구 제외. 그 밖의 미확인 추가 동작은 현 필수 범위에 자동 포함하지 않음 | 설계 진입 전 구현 조건 아님. 새 근거·추가 요구 시 해당 기능 재검토 |
| Q08 실제 서비스 | 서버/DB·OAuth·발송·결제·업로드·TTS·영속 캐시 미연결/미구현 | [FE 계약 인계](FE_MEDIUM_BACKEND_HANDOFF.md), [Q08](#q08) | 조회/명령·소유권·저장·오류 계약을 설계한 뒤 구현 | 7단계 설계 이후 구현 |

### 판정 갱신 방법

아래 기존 D/Q/V ID와 최초 작업 정의·검증 수치는 보존한다. 현재 판정은 해결됨, 미해결 결함, 미확인/정책 미정, 미지원, 사용자 수용/보류, 외부 미연결을 구분하고 근거·다음 조치·처리 시점을 함께 적는다. 복수 경계를 가진 항목을 하나의 완료 표시로 합치지 않는다. 위 표는 후속 처리할 항목의 색인이며 아래 59개 감사 판정을 대체하거나 새 과제 59개를 만드는 목록이 아니다.

<a id="service-followups"></a>

서비스7 구매 검증 `MEM-004·005` — 2026-12-14. [구매 검증 인계](BACKEND_PURCHASE_VERIFICATION_RESULT.md#purchase-verification-adapter)에 원래 구매 의도 복구, 현재 자격과 확인 이력 구분, Apple finish, MEM-006·007 연결 선행 조건을 기록한다.

서비스7 구매 준비 `MEM-003` — 2026-12-13. [구매 준비 인계](BACKEND_PURCHASE_PREPARATION_RESULT.md#purchase-preparation-adapter)에 OS의 승인 표시 조건, 계정별 UUID 보존, 같은 의도 복구와 MEM-004·005·006 연결 조건을 기록한다. [커밋 전 재검토](BACKEND_PURCHASE_PREPARATION_RESULT.md#purchase-preparation-precommit-20261213)에서 재전송의 확인 거래와 예약 구독 결속을 보완했다.

서비스7 멤버십 `MEM-001·002` — 2026-12-13. 기존 상품 선택·현재 플랜 화면을 [멤버십 읽기 인계](BACKEND_MEMBERSHIP_READ_RESULT.md#membership-read-adapter)와 연결한다. 배포 매핑과 OS 현지화 가격을 대조하고 로그인·재진입·만료 경계에서 재조회하며, 이전 세션의 응답을 폐기한다.

서비스7 공유 `SHR-001~003` — 2026-12-13. [커밋 전 입력·응답·자격 재검토](BACKEND_SHARING_RESULT.md#sharing-precommit-review-20261213)에 제목·구절의 공백, 큰 링크 해석 응답, Member 증명과 Friend 항목의 결속 검증을 기록한다. 기존 공유 UI와 실제 HTTPS origin·키·딥링크·기기 전달의 연결 조건은 [공유 인계](BACKEND_SHARING_RESULT.md#sharing-implementation-20261213)를 따른다.

서비스7 작성 초안 `CNT-003~005` — 2026-12-11. [초안과 FE adapter 인계](BACKEND_DRAFT_RESULT.md#drafts-20261211). 기존 초안 화면에 UUID·저장 버전·명령 ID·유실 재확인을 연결하고 Close/Next와 계정·세션 수명을 실제 기기에서 검증한다.

서비스7 홈·Explore·검색 `DIS-001~003` — 2026-12-11. [탐색 제품 구현과 FE adapter 인계](BACKEND_DISCOVERY_RESULT.md#discovery-20261211). 기존 탭/검색 종류, 토픽 fallback·추천 진입, 계정·검색 전환에 따른 cursor와 늦은 응답 처리, total/showTotal은 실제 연결에서 검증한다.

서비스7 토픽 탐색 `DIS-005~007` — 2026-12-11. [토픽·큐레이션 구현과 FE adapter 인계](BACKEND_TOPIC_DISCOVERY_RESULT.md#topic-discovery-20261211). 토픽/큐레이션/목록의 UUID, 같은 listId의 공개 목록 진입, 미리보기와 전체 목록 순서, 실제 집계와 보관 표시, 계정·탭·토픽 전환의 cursor 및 늦은 응답 폐기를 실제 연결에서 검증한다.

서비스7 공개 신원 `DIS-009~012` — 2026-12-11: [제품 구현·격리 검증 및 FE adapter 인계](BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-20261211). 기존 About·Stories·Lists·Connections 화면의 UUID 매핑·cursor·계정/탭 수명·실제 공급자 연동은 이 인계를 따른다.

서비스7 신고 `COM-021/022` — 2026-12-11: [접수와 확정 결과 검증 및 FE adapter 인계](BACKEND_REPORT_RESULT.md#report-backend-20261211). 기존 신고 UI의 typed UUID·표시 사유·본인 차단 버전·같은 operationId 및 늦은 결과 처리는 실제 연결에서 검증한다.

서비스7 토론 관리 재검토 `S7-D06` — 2026-12-11: [삭제 후 현재 결과·최초 생성 실패·동시 표시 검증](BACKEND_DISCUSSION_RESULT.md#discussion-management-rereview-20261211). 제품/FE 계약은 유지하며 기존 관리 UI와 adapter 후속은 S7-D05를 따른다. 서버 격리 검증을 FE 취소·계정 전환·늦은 응답 폐기나 실제 기기 검증으로 확대하지 않는다.

서비스7 토론 관리 `S7-D05` — 2026-12-11: [COM017~020 구현·검증과 FE adapter 인계](BACKEND_DISCUSSION_RESULT.md#discussion-management-20261210). 기존 반응/관리 UI는 구현되어 있으며 변경하지 않는다. UUID·operationId·개인 반응/응답/상태/조회 버전과 FE 집합 version을 구분하고, 일반/관리 표시·충돌 재조회·취소/계정 전환/늦은 응답은 실제 연결에서 검증한다. 신고·운영 심사·알림 발송은 이번 완료 범위가 아니다.

서비스7 응답 재검토 `S7-D04` — 2026-12-10: [FE trim과 서버 원문/지문 경계 차이 수정](BACKEND_DISCUSSION_RESULT.md#response-commands-rereview-20261210). NEL 앞 공백 보존을 기존 FE 계약에 맞췄으며 FE/UI는 변경하지 않았다. 기존 응답 adapter·계정/화면 수명·실제 연결 검증은 후속으로 유지한다.

서비스7 응답 명령 `S7-D03` — 2026-12-10: [COM014~016 구현·검증과 FE adapter 조건](BACKEND_DISCUSSION_RESULT.md#response-commands-20261210). 기존 작성/답글/편집/삭제 UI는 유지한다. UUID·operationId·Response.version·responsesVersion을 임시 ID·집합 version과 구분하고, 실패 초안·동일 명령 재확인·취소/늦은 응답·계정 수명은 실제 연결에서 검증한다. 응답 반응·토론 관리·알림 발송은 별도 후속이다.

서비스7 토론 조회 `S7-D01` — 2026-12-10: [COM010~013 제품 구현과 FE adapter 조건](BACKEND_DISCUSSION_RESULT.md#discussion-final-20261210). 기존 응답 UI/store는 유지한다. typed target/UUID, 상태·응답·반응 버전, Relevant/Recent·preview·직접 자식 페이지와 첫1/+5 표시, 삭제 자리/실제 루트/보관 수, 직접 이동·현재 권한·계정 수명·늦은 응답 폐기는 실제 연결 단계에서 검증한다. 응답 변경·관리·알림 읽음 API를 완료로 집계하지 않는다.

서비스7 박수 `S7-R01~02` — 2026-12-10: [COM008/009 구현·추가 재검토와 FE adapter 인계](BACKEND_REACTION_RESULT.md#reactions-rereview-20261210). 기존 아이콘/연타/Undo UI는 유지한다. article→story UUID, 기여 version·operationId·순차 addOne/resetMine, 결과 불명 재확인·충돌 재조회·계정 전환/늦은 응답 폐기와 보관 baseline의 별도 표시를 실제 연결 단계에서 검증한다. FE/기기·실제 공급자 성공으로 집계하지 않는다.

서비스7 읽기 이력 추가 재검토 `S7-L14` — 2026-12-10: [문맥 페이지·명령 종류별 receipt·독립 집합 상한 시험](BACKEND_LIBRARY_RESULT.md#history-rereview-20261210)을 보강했다. 제품/FE 계약은 불변이며 S7-L13의 서버 문맥/버전 변환·실제 활성 화면·계정 전환/늦은 응답·실제 연결 후속을 유지한다.

서비스7 읽기 이력 `S7-L13` — 2026-12-10: [LIB019~022 구현·검증과 FE adapter 인계](BACKEND_LIBRARY_RESULT.md#history-20261210). 기존 이력/삭제/활성 방문/Viewed UI 구현은 유지한다. 서버 UUID·서명 방문 문맥·인증 session·집합/글별/clear 버전, 동일 token/operation 재확인과 계정/화면 수명이 지난 응답 폐기는 실제 연결 후속이다. 최근500·클라이언트 시각을 서버 보존 정책으로 사용하지 않으며 방문 저장을 실제 읽기 측정으로 집계하지 않는다. FE/medium·기존 timeout/기기 판정은 변경하지 않았다.

서비스7 개인 하이라이트 `S7-L11` — 2026-12-10: [LIB016~018 제품 구현·실제 HTTP/PG 검증과 adapter 인계](BACKEND_LIBRARY_RESULT.md#highlights-20261210). 기존 강조 UI/계정 수명 구현은 유지한다. 서버 UUID/contentVersion·생성 Highlight ID·item/collection version·DELETE 헤더, 부분 페이지와 전체 집합, canOpen과 원문 선택 재검증·늦은 응답 폐기의 실제 연결은 후속이다. FE/medium은 변경하지 않았으며 기존 간헐 경고/timeout·실제 기기 잔여를 해결 처리하지 않는다.

추가 재검토 `S7-L12` — 2026-12-10: [응답 조회 실패·잠금 timeout 복구·필터 페이지 집합 버전 검증](BACKEND_LIBRARY_RESULT.md#highlights-rereview-20261210)을 보강했다. 제품/FE 계약은 불변이며 기존 adapter·실제 연결 후속 조건을 유지한다.

서비스7 타인 공개 목록 저장 추가 재검토 `S7-L10` — 2026-12-10: [실제 HTTP/PG 시험4개 보강](BACKEND_LIBRARY_RESULT.md#library-saved-rereview-20261210). 제품/FE 불변이며 타인 집계 변경·옛 해제 replay·commit 실패·실제 숨김의 독립성을 확인했다. 아래 FE adapter·계정 전환/늦은 응답·실제 기기 후속은 그대로 남는다.

서비스7 타인 공개 목록 저장 `S7-L09` — 2026-12-10: [LIB013/015 구현·검증 및 FE adapter 인계](BACKEND_LIBRARY_RESULT.md#library-saved-20261210). 이미 구현된 저장 UI는 유지하며 SavedList 대상 version/publicEpoch/operationId·Page snapshot·현재 접근 철회·계정 전환/늦은 응답 변환이 실제 연결 후속이다. 합성 일반PG 성공을 실제 프로젝트/기기 성공으로 확대하지 않는다.

서비스7 목록 편집 추가 재검토 `S7-L08` — 2026-12-10: [실제 HTTP/PG 시험3개 보강·전체check304개](BACKEND_LIBRARY_RESULT.md#library-editing-rereview-20261210). 제품/FE 불변, 항목 집합 변경 후 현재 결과와 공백 정규 지문·DB 조회 실패 복구를 검증했다. 아래 adapter·수명·실제 기기 후속은 그대로 남는다.

서비스7 목록 편집 `S7-L07` — 2026-12-10: [메모/순서 제품 API와 실제 HTTP·PG 검증](BACKEND_LIBRARY_RESULT.md#library-editing-20261210). 기존 FE UI는 구현된 상태로 유지하며 itemVersion/incarnation·전체 ids/compositionVersion·NFC UTF-8 한도·operation 재시도·늦은 응답 폐기의 실제 adapter 연결은 후속이다. 제품36개·전체check301개이며 실제 FE/기기·LIB-013/015·조건부9행/6사안은 남았다.

서비스7 목록 관리 `S7-L06` — 2026-12-09: [추가 재검토·기능 간 회귀 보강](BACKEND_LIBRARY_RESULT.md#library-management-rereview-20261209). 제품 코드 불변·시험3개 추가·전체check276개. 생성/이름 수정 경쟁·삭제 뒤 이름 재사용과 옛 receipt·공개 철회 실패 뒤 saved/cursor 보존을 확인했다. 제품34개·FE 불변, 실제 연결/메모·재정렬·조건부 잔여는 유지한다.

서비스7 목록 관리 `S7-L05` — 2026-12-09: [LIB-005/007/006 제품 구현·검증·후속](BACKEND_LIBRARY_RESULT.md#library-management-20261209). 전체check273개·제품34개. FE 구현은 유지하며 PATCH 생략/null·metadata CAS와 DELETE 전체 CAS·헤더·publicEpoch 철회 뒤 캐시/과거 명령 current 처리는 실제 adapter 연결 시 검증한다. 메모/재정렬→타인 목록 저장, 실제 자료/Supabase·기기·조건부9행/6사안은 후속이다.

서비스7 목록 `S7-L04` — 2026-12-09: [추가 재검토·Restore receipt 수정](BACKEND_LIBRARY_RESULT.md#library-rereview-20261209). 내부 결과를 복구 incarnation과 결속하고 상한·후속 제거 뒤 replay·다른 인증 세션 차단 시험3개를 보강했다. 최신check251개, 제품31개·FE 불변. 기존 mock/실제 서버 adapter·기기·실제 자료 잔여는 그대로다.

서비스7 목록 `S7-L01~03` — 2026-12-09: [목록 조회·생성·저장·Remove/Restore 구현과 후속](BACKEND_LIBRARY_RESULT.md#library-final-review). 제품8개 추가·누적31개·전체check248개 성공. FE는 기존 mock 구현을 유지하며 UUID/전체 membership union/버전·incarnation·DELETE 헤더·인증 session scope/결과 불명 재확인 adapter가 후속이다. 실제 자료·FE/기기·Supabase 연결, 목록 관리/메모/재정렬/타인 목록 저장 쓰기와 조건부9행/6사안은 남는다.

서비스7 읽기 `S7-RD01~10` — 2026-12-09: [본문·설명·관련 글 구현·실행·후속](BACKEND_READING_RESULT.md#reading-rereview-20261209). 전체check214개·제품23개. FE 문자열 ID→UUID, cv1/revisionId·UTF-16 선택·body union/nullable·bundle manifest·늦은 응답 폐기 adapter는 후속이며 FE는 미수정이다. 실제 자료/Friend 발급·Storage/기기·측정·조건부9행/6사안을 유지한다.

서비스7 숨김/작업 수명 `S7-H01~06` — 2026-12-09: [LIB-023·COM-007 제품 구현·실행·인계](BACKEND_HIDDEN_STORY_RESULT.md). scope actor/session 결속·종결/removal 원문 정리·현재 특정 hide의 Undo·과거 성공 replay·실제 종료/Block 선행 경합을 검증했다. FE 집합 version/readScope 변환·새 로그인/늦은 응답·실제 Auth 폐기·방치 scope worker 및 목록/피드 소비는 후속이다. 조건부9행/6사안은 유지한다.

서비스7 관계 `S7-M07` — 2026-12-07: [최종 추가 검토](BACKEND_RELATIONSHIP_RESULT.md#relationship-finalpass-20261207)는 Block이 먼저 actor를 잠근 상태에서 대기한 Follow/email이 확정 뒤 거절되는 순서를 실제로 검증했다. JUnit1개/2경우 추가·최신check150개 성공. 제품/FE 불변, 마지막 별도 검토의 새 결함0·실제 연결/조건부 잔여 유지.

서비스7 관계 `S7-M06` — 2026-12-07: [추가 검토](BACKEND_RELATIONSHIP_RESULT.md#relationship-rereview-20261207)에서 숨긴 글 페이지/해제 표식/scope 종료와 기존 Mute/Block 수정 rollback 시험2개를 보강했다. 새 fixture의 필수 state 누락은 수정·실패 이력 보존. 최신check149개 성공, 제품 코드·FE·원본 설계와 조건부 판정 불변.

서비스7 개인 관계 `S7-M01~05` — 2026-12-07: [COM-003~006 구현·최종 검토](BACKEND_RELATIONSHIP_RESULT.md#relationship-final-review). 시험 SQL/배열 비교/합성 필수값3건과 제품 카탈로그 대상/최대 순서2건을 수정·재실행했다. 전체check147개 성공, FE 미수정·기존 수명/timeout 기록 유지. Show less/Undo·scope·본문/목록/댓글 권한 소비, 실제 카탈로그·메일·FE adapter/기기와 조건부9행/6사안은 후속이다.

서비스7 토픽·추천·팔로우·온보딩 `S7-O01~06` — 2026-12-07: [추가 재검토](BACKEND_ONBOARDING_RESULT.md#onboarding-rereview-20261207)는 제품 변경 없이 경계2시험을 보강했고 전체123개 통과했다. [제품6개 API·현재 실행·후속 조건](BACKEND_ONBOARDING_RESULT.md#onboarding-final-review). typed target·서명 페이지·개인 필터·Follow/진행 영수증과 전이를 구현했다. COM-003/실제 이메일·카탈로그 입력·FE adapter/기기·조건부9행/6사안은 별도다. 기존 FE timeout/미확인 판정을 바꾸지 않는다.

서비스7 계정 후속 `S7-A01~06` — 2026-12-07: [8개 API 구현·검증](BACKEND_ACCOUNT_RESULT.md#account-final-review). 명령 표식 물리명·정규화 길이·bootstrap 기본 목록 의존·시험 fixture를 보완했다. 실제 Auth/Storage·FE 연결·기기 수명은 후속이며 FE 기존 구현/timeout 이력·조건부9행/6사안을 변경하지 않는다.

서비스7 C/D 후속 `S7-C01~05` — 2026-12-06: [DB 실행·재검토](BACKEND_FOUNDATION_RESULT.md#service7-database-execution-20261206)에 fixture JDBC URL·migration 거절 원인·독립version경합·loopback 바인딩·실제 로컬Supabase 관리객체 대조를 기록했다. 담당은 백엔드 공통 기반이며 이번71시험/전체check 성공으로 승인된 C/D 실행 범위를 마쳤다. 기존 S7-R07 실제 권한 거절도 확인했다. 원격프로젝트/Auth발급·Storage/Data API·TLS/pooler·업무 권한은 기능/배포별 후속이며 조건부9행/6사안은 유지한다. 아래 환경 대기는 이전 기록이다.

서비스7 공통 기반 후속 `S7-R01~R10` — 2026-12-06: UTF8·입력/반환 오류·JWKS redirect·시각/설정·격리 환경·runtime 권한·아키텍처 검사·firewall/응답 협상의 발견과 수정은 [공통 기반 추가 재검토](BACKEND_FOUNDATION_RESULT.md#service7-foundation-recheck-20261206)에서 관리한다. 담당은 백엔드 공통 기반이며 일반/HTTP56·주석2·아키텍처3시험 통과와 DB9시험 승인 사전조건 실패를 구분한다. 특히 R07 권한 SQL과 실제 Spring/DB·Docker/Supabase 실행은 미검증이다. 승인한 격리 환경의 전체check·실제 허용/거절·commit/rollback·복구 재현이 완료 조건이며 조건부9행·6사안과 FE 기존 판정은 유지한다.

영역5 기존 항목 `NS-F12/17/20/21/22` 후속 — 2026-12-05, 서비스5단계: FE/보관 medium 기준 재검증에서 발견한 기술 누락·모순과 수정/영향 재개·검증은 [상세 체크리스트](DB_API_DETAIL_CHECKLIST.md#ns-verification-20261205), 원본 미확인/기술 잔여·통합 범위는 [영역5 판정](../AGENT/DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md#verification-20261205)에서 관리한다. 담당은 후속 notification/analytics 설계·구현이며 조건부5행 및 실제 연동 미완료를 유지한다. 별도 제품 정책 선택이나 다른 영역 잔여 완료로 확장하지 않는다.

계정 상세 후속 추적 `DETAIL-ACC-01`: U01~03의 분류 정정과 P01~03/T08/T-PORT/E01~02의 근거·영향·완료 제한은 [계정 잔여](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#open-items), 발견/조치 이력은 [상세 체크리스트](DB_API_DETAIL_CHECKLIST.md#review-log) 한 곳에서 관리한다. 현재 단계는5이며 실제 연동 미해결 상태다.

### 설계·구현·운영에서 발견한 후속 항목 — 2026-12-03

[서비스 순서 1~10](MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261204)의 어느 단계에서 발견하든 [QLT-LOOP-001](../AGENT/SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md#continuous-verification)에 따라 이곳에서 추적한다. 기존 항목에 해당하면 기존 ID·원래 근거를 유지하고 최신 상태와 후속 검증을 연결한다. 새로운 항목에는 중복되지 않는 ID를 부여하고, 아래 정보를 항목별로 기록한다. 이번에는 관리 방식을 정했으며 새 제품 결함을 발견하거나 기존 잔여를 해결 처리한 것은 아니다.

| 기록 구분 | 필수 내용 |
| --- | --- |
| 식별·근거 | 항목 ID, 발견 일자·서비스 순서, 연결 요구 ID/기능 명세, 원본·FE 또는 실제 로그/재현 근거 |
| 현상·영향 | 기대 결과·실제 결과·재현 조건, 분류, 현재 필수 범위 여부, 관련 화면·API·데이터·플랫폼·사용자 영향 |
| 처리 | 담당, 다음 조치, 영향받는 문서/설계/코드, 완료 조건, 보류 시 이유와 후속 처리 시점 |
| 상태·검증 | 발견/분석 중/보완 중/수정됨·재검증 대기/해결/재개/보류, 검증한 버전·환경·명령/조작·결과, 실패·skip·미검증과 다음 조치 |

처리 상태와 실제 구현·검증 상태는 구분한다. `수정됨`은 검증 통과가 아니고, 외부 환경 미확인이나 보류는 해결이 아니다. 재발하면 기존 항목을 재개한다. 상세 실행 결과는 해당 기능의 결과 문서에 두고 여기서는 링크와 현재 판정을 관리한다. 새로운 범위 변경은 사용자의 제품 결정과 연결하며 이미 제외·수용한 차이를 자동 필수 작업으로 되살리지 않는다.

**API 윤곽 검토 — 2026-12-03:** [API-R01~R12의 발견·수정·재검토](API_OUTLINE_CHECKLIST.md#findings)를 연결한다. API 윤곽 문서의 누락/부정확한 설명을 보완하고 데이터 관계의 이력 삭제 경계 검토를 재개했다. 실제 제품 코드 결함 수정·외부 연동 완료와 구분한다. 상세 설계 미결은 기존 T01~T09를 유지하며 새 제품 기능을 추가하지 않는다.

## 과거 진행 요약

아래 '최신·현재·다음·대기'는 각 작성일의 상태다. 항목별 11월27일 판정은 그대로 보존하고, 후속 iOS 결과와 잔여는 위 표와 Q07을 함께 읽는다.

**2026-11-27 현재 판정 — 6단계 전수 감사 완료:** [Parity22 결과](FE_MEDIUM_PARITY_22_RESULT.md#decision)의 S200/F63/T273/R1395/U263/C72/G53 및 D/Q/V59 연결과 항목별 판정을 우선한다. Android 현 화면/조작은 사용자 확정 상태이며 같은 검사·iOS/실기기 필수 대기를 만들지 않는다. FE 코드/디자인/아이콘은 유지하고 Android 기본 선택 메뉴 제거는 보류한다. 모의/외부 미연결·미지원·원본 차이/미확인은 완료로 올리지 않았다. **7단계는 인계 입력만 정리했으며 설계 미착수다.** 아래 이전 ‘현재/다음/미착수/기기 대기’와 검사 수치는 당시 이력이다. 아래 재현/최초 작업 정의는 감사 이력으로 유지하며 최신 상태는 각 D/Q/V의 판정 행이다. 초안 사용자 삭제·이력 Undo·읽기 사진 경계 등 미지원은 여전히 남고, 현재 아이콘은 잔여에서 제외한다.


**최신 잔여표(2026-11-25):** [59개 대상의 상태·담당·종료 조건](FE_MEDIUM_PARITY_01_20_REVIEW.md). V08/V09 사진 우선 입력의 이미지 문단 경계와 저장 결함을 수정했다. D09/V17·V07 native 차이는 구현 잔여이며 Q04/Q05/Q06/Q11의 근거·범위 판정과 Q02 자산·화면 차이를 유지한다. 후속에서 해결된 D08·D10 등의 과거 문구는 현재 판정 링크와 함께 읽는다.21/22와 실제 외부 서비스는 이번 범위가 아니다.

**Parity16~20 추가 재검토(2026-11-25):** [발견·수정·이번 검증과 한계](FE_MEDIUM_PARITY_16_20_REVIEW.md). 차단 저장과 알림 응답 조회가 같은 렌더 배치에서 완료될 때 이전 정책으로 이동/읽음을 확정하는 결함을 수정했다. 이전 결과와 이번 자동 검사를 구분하며, 이번 브라우저 연결 부재·원본/시각/native 잔여를 유지한다. 사용자 요청 범위는 로컬 커밋까지이며 push·배포·21/22 시작은 제외한다. 아래 기록은 각 당시 결과다.

**Parity20 현재 결과:** [글 통계·날짜 선택·미집계와 현재 검사](FE_MEDIUM_PARITY_20_RESULT.md). V34의3화면·15 R/3 T/4 U/15 C를 대조하고 웹 그래프/포커스·부분집계 안내·원형 범례를 보완했다. 실제8081 고정 UTC snapshot 부분 비교·자동 검사·원본/시각/native 잔여를 구분한다.9~19 잔여는 기존 담당에 유지한다. 승인 조건 충족 후20 로컬 커밋으로16~20 연속 작업 종료;21·22/push/배포 제외. 아래는 각 당시 이력이다.

**Parity19 현재 결과:** [멤버십 확정·source 수명·포커스와 현재 검사](FE_MEDIUM_PARITY_19_RESULT.md). V31의5화면·24 R/6 T/7 U/15 C를 대조하고 모의 확정 검증·이전 자격 무효화·성공 배경/완료 스크롤을 보완했다. 실제8081 부분 비교·자동 검사·원본/시각/native 잔여를 구분하며9~18 잔여는 기존 담당에 유지한다. 승인 조건 충족 후19 로컬 커밋→20 진행; push/배포/21·22 제외. 아래는 각 당시 이력이다.

**Parity18 현재 결과:** [시작·설정·아이콘과 현재 검사](FE_MEDIUM_PARITY_18_RESULT.md). D10/V33의5화면·60 R/9 T/11 U/16 C를 대조하고 시작 대체 자산/설정·아이콘 늦은 안내/큰 글자·Email 행을 보완했다. 두 차례 자기 검토·실제8081 부분 비교·최종 자동 검사와 원본/native 잔여를 구분한다.9~17 잔여 기존 담당 유지. 사용자 승인 조건 충족 후18 로컬 커밋→19 진행; push/배포/21·22 제외. 아래 진행 상태는 당시 이력이다.

**Parity17 현재 결과:** [홈·탐색·토픽·공개 목록과 실제 검사](FE_MEDIUM_PARITY_17_RESULT.md). V01~04의18화면·139 R/31 T/33 U/21 C를 대조해 알림 점·빈 Featured·차단/개인 정책 실패·공개 조회 수명·목록 초안/메모를 보완했다. 기능·현재 자동 검사·실제8081 부분 비교·원본/시각/native 잔여를 구분한다.9~16 잔여는 기존 담당에 유지한다. 사용자 승인 조건 충족 후17 로컬 커밋→18 진행하며 push·배포·21/22는 제외한다. 아래 진행 상태는 각 당시 이력이다.

**Parity16 현재 결과:** [알림 접근·계정 경계·설정과 실제 검사](FE_MEDIUM_PARITY_16_RESULT.md). V05/V28의4화면·43 R/4 T/7 U/19 C를 대조하고 접근 실패·응답 대기 중 차단·동적 사용자 목적지와 좁은 폭을 보완했다. 자동 검사·실제8081 부분 비교·원본/시각/native 잔여를 구분한다.9~15 잔여는 기존 담당에 유지한다. 사용자 승인에 따라 조건 충족 후16 로컬 커밋→17 진행하며 push·배포·21/22는 제외한다. 아래 진행 상태는 각 당시 이력이다.

**Parity15 커밋 전 추가 검토(2026-11-24):** [재검토·현재 검사·커밋 범위](FE_MEDIUM_PARITY_15_RESULT.md#pre-commit-review). 추가 코드 결함 없이 타입/lint·관련12 suites/76 tests를 새로 통과했다(40.771초,실패/skip/act 경고0). 앞선 전체1746건 이후 코드 변경·554 codeInputs 해시 불일치0. 사용자 요청으로30파일 로컬 커밋 범위를 확정했다. 원본/시각/native 및9~14 잔여는 유지하며 push·배포·16 구현은 하지 않는다. 아래 미커밋 기록은 최초 실행 이력이다.

**Parity15 현재 결과(2026-11-24):** [구현·검사·원본 차이·잔여](FE_MEDIUM_PARITY_15_RESULT.md). D12의 게시 경과 시간/새 발행 조회 시계와 V32의 저장 중 자식 편집 수명을 보완했다. 타입/lint·최종 전체318 suites/1746 tests 통과(실패/skip/이번 act 경고0).18화면·118 R/23 T/25 U/17 C와 실제8081 부분 대조를 구분한다. 원본 시각/fixture·OS/native 대기 및9~14 잔여는 기존 담당에 유지한다. 커밋/push/배포·16 시작 없음. 아래 최신/미착수 표현은 각 당시 이력이다.

**Parity14 커밋 전 추가 검토(2026-11-24):** [재검토·현재 검사·커밋 범위](FE_MEDIUM_PARITY_14_RESULT.md#pre-commit-review). 추가 코드 결함 없이 타입/lint·관련12 suites/82 tests를 새로 통과했고 이번 act 경고0이다. 앞선 전체1722건 이후 코드 변경·552개 codeInputs 해시 불일치0. 사용자 요청에 따라36파일 로컬 커밋 범위를 확정했다. 원본/시각·S043/native 및9~13 잔여는 유지하며 push·배포·15 구현은 하지 않는다. 아래 미커밋 기록은 최초 실행 이력이다.

**Parity14 최초 구현·검증(2026-11-24):** [구현·이번 검사·원본 차이·담당](FE_MEDIUM_PARITY_14_RESULT.md). V29/V30의16화면·99 R·19 T/U/C를 대조하고 이메일 약관/수명·추천 카탈로그/조회·온보딩 뒤로/source 경계를 보완했다. 타입/lint·최종 전체316 suites/1722 tests 통과, 이번 act 경고0. 실제8081 부분 대조와 자동 검증을 구분하며 S043은18/21, 원본 자산/시각/OS 대기는14 및 관련 담당에 유지한다.9~13의 잔여 이전·전체 종료 승인은 아니다. 커밋·push·배포·15 진행 없음.

**Parity13 커밋 전 추가 검토(2026-11-24):** [추가2건 수정·현재 검사·커밋 범위](FE_MEDIUM_PARITY_13_RESULT.md#pre-commit-review). 프로필 목록 재조회 실패 중 공유와 복사 미지원 안내를 보완했다. 타입/lint·전체316 suites/1708 tests 통과, 이번 act 경고0. 앞선1706건/경고1건 이력과 구분하며 과거 경고의 원인 해결을 확정하지 않는다. 사용자 요청에 따른37파일 로컬 커밋 범위이며 push·배포·14 구현은 제외한다.9~13의 원본/시각/native 잔여는 기존 담당에 유지한다. 아래 미커밋 문장은 당시 이력이다.

**Parity13 최초 구현·검증(2026-11-24):** [공유 보완·현재 검사·잔여](FE_MEDIUM_PARITY_13_RESULT.md). V23의4화면/5단계/32 R·6 U·18 C를 대조하고 공유 수명·권한·최신 데이터·web 복사 판정을 수정했다. 타입/lint·전체316 suites/1706 tests 통과(iOS act 경고1건)와 실제8081 clipboard/카드 PNG 생성·다운로드 요청을 확인했다. native/시각은 별도 잔여다. 원본 자산/미확인·실제 OS/파일 저장 잔여로13 전체 동일성 완료가 아니다.9~12 잔여는 기존 소유로 유지한다. 이번 시작 HEAD는1ac2baf이고 이전 미착수/미커밋/push 기록은 각 당시 이력이다. 이번 커밋/push/배포·14 시작 없음.

**Parity12 커밋·push 전 재검토(2026-11-24):** [추가 검토·새 검사·Git 범위](FE_MEDIUM_PARITY_12_RESULT.md#pre-commit-review). 새 제품 코드 결함 없이 AGENT 진입 문서의12 상태 연결 누락을 수정했다. 새 관련14 suites/98 tests·타입/lint 통과. 사용자 요청에 따라35파일 커밋과 origin main push를 진행하며 실제 식별자/성공 여부는 Git 결과를 따른다.9~12 전체 미완료·실제 웹/기기 대기를 유지하고13/배포는 시작하지 않는다. 아래 미커밋/push 미실행은 각 당시 이력이다.

**최신 — Parity12(2026-11-24):** [변경·원본 대조·최종 검증·자기 재검토](FE_MEDIUM_PARITY_12_RESULT.md). 연속 이동/play·속도 입력 누락을 수정하고 옵션 취소·늦은 응답·권한 철회·A→B→A를 보강했다. 최종 타입/lint·14 suites/98 tests 통과와 실제 웹/기기 미실행을 구분한다. 발행 Listen은 알려진 미지원, 원본15 U는 근거 대기이며 자산/배치·비교 조건·환경 잔여로12 전체 종료 미충족이다.9/10/11 잔여 소유 유지,13·커밋/push/배포 미실행. 아래 최신/미착수 문구는 각 당시 이력이다.

**최신 — Parity11 잔여 추가 보완(2026-11-24):** [추가 결과·종료 조건](FE_MEDIUM_PARITY_11_RESULT.md#additional-review). 선택 입력의 기존 강조 전달·변조 복원과 웹/기존 선택 메뉴의 실측 경계를 보완했다. native 메뉴는 부모 안 대체 배치이며 다중 문단·정확 플로팅/스크롤·배치 이동은11 구현 잔여다. 타입/lint·18 suites/84 tests·3플랫폼 메모리 JS 통과와 실제 웹/OS 미실행을 구분한다. 원본 미확인·환경 차단·기기 대기 및9/10 소유를 유지하며11 전체 종료 미충족이다. 아래 최신 표기는 각 당시 이력이다.

**최신 — Parity11(2026-11-24):** [변경·현재 검증·자기 재검토·잔여](FE_MEDIUM_PARITY_11_RESULT.md). D09/V17의 native 한 문단 본문 선택·UTF-16 보호·접근 철회·강조 톤을 보완했다. 다중 문단/선택 중 서식/메뉴 좌표는11 구현 잔여이며 실제 웹·OS 선택/IME는 미검증이다. Q11 발행 Highlight/구절 선택 인용 미지원 판정과 원본 근거 대기를 구분한다.9/10 잔여는 기존 소유로 유지하며11 전체 완료·12 시작·commit/push/배포는 하지 않았다. 아래 수치/현재 표현은 각 당시 이력이다.

**최신 — Parity10(2026-11-24):** [기사·응답 결과](FE_MEDIUM_PARITY_10_RESULT.md). V13/V20의 알려진 기능 차이를 보완했다. Goodbye Notion 구분자는 해결, 응답/추천 연결 회귀도 수정했다. 원본 수/미수록 본문·자산 차이와 실제 렌더 차단은10에 남는다.9 잔여는9 소유이며 아래 과거 판정과 구분한다.

**추가 실행 — Parity9(2026-11-24):** [잔여별 근거·담당·종료 조건](FE_MEDIUM_PARITY_09_RESULT.md#additional-review). 기존 작업 `30907e2` 커밋 후 V07 native 인용 전용 구간/구분선 부분 보완과 관련90 tests 검증을 수행했다. 혼합 인용선·목록 내어쓰기·Android 혼합 정렬은 구현 잔여, 웹은 환경 차단, 실제 기기·자산·Q04/Q06는 별도다.9 전체 완료 및10의 전체 선행 충족은 아직 아니다. 아래 최초 실행 판정은 이력으로 보존한다.

**최신 실행 — Parity9(2026-11-24):** [결과·요구별 상태·잔여](FE_MEDIUM_PARITY_09_RESULT.md). Q04 원본 근거 대기, Q06 알려진 연속 선택 미지원 유지. V06~V10의 보정·자동 검증을 수행했으나 현재 브라우저는 자동 승인 차단으로 미실행이며 원본 자산·native 편집 배치 차이가 남는다. 전체 완료로 처리하지 않는다.

**최신 판정 — 2026-11-24:** [Parity1~8 잔여별 분류와 검증](FE_MEDIUM_PARITY_01_08_REVIEW.md). D04/D11의 목록 소비는7, Q11의 발행 다운로드는8에서 이미 해결했다. V21 로고/아바타·비교272 및 V27 사진/아바타/crop·비교17을 이번 보완했다. 서체/반올림 집계/원본 미수록 정책·native는 별도 잔여다. 기존7·8 추가 변경은59602be에 포함되며 아래 미커밋 문구는 당시 이력이다.

**최신 — Parity 7·8 추가 검토:** [결함·회귀·실행 결과](FE_MEDIUM_PARITY_08_RESULT.md#additional-review). 비활성 계정의 제거된 사본 복원과 목록/프로필/발행 글의 이탈 시트·초안 누락을 수정하고 Save to 검사를 보강했다. 현재 타입/lint·전체302 suites/1590 tests 통과. 원본 차이·native 대기 유지, 묶음7 기존 커밋41aebaa 보존, 추가 수정과 묶음8은 미커밋이다. 아래 수치는 각 최초 실행의 이력이다.

**현재 — Parity 8:** [목록 다운로드 결과](FE_MEDIUM_PARITY_08_RESULT.md). 묶음7은 `41aebaa`로 로컬 커밋했다. 묶음8의 일반/발행 혼합 사본·버전/권한·reader 연결과 두 검토/브라우저·타입/lint·전체302 suites/1578 tests·web/iOS/Android export를 통과했다. 묶음8은 미커밋, 묶음9/push/배포는 진행하지 않는다. 원본 차이·미확인·native 대기와 메모리 사본의 한계를 구분한다. 아래 기록은 당시 이력이다.

**현재 — Parity 7:** [저장·목록·메모·순서 결과](FE_MEDIUM_PARITY_07_RESULT.md). 구현·두 차례 검토·브라우저·타입/lint·전체298 suites/1560 tests·양 플랫폼 Hermes export를 통과했다. 사용자 사전 승인으로 이 묶음만 로컬 커밋하고 묶음8을 시작한다. 아래 현재/다음 문구는 과거 이력이다.

**Parity 5 추가 재검토:** [팔로우/신고 화면 이탈·차단 중 해제·사용자 이름 조회 실패의 누락 수정](FE_MEDIUM_PARITY_05_RESULT.md#additional-review). 최초 실행과 추가 검사를 구분하며 원본 시각 차이·U/native 대기는 유지한다.

**현재 — Parity 5:** [D06 공통 카탈로그·이름·해제와 V11/V14/V15 검증 결과](FE_MEDIUM_PARITY_05_RESULT.md). 동적 B의 검색→Follow/Mute→Following/Muted/Blocked→해제와 이름 변경·A→B→A를 연결했다. 시각 동일성·U 미확인·native 대기는 남는다. 다음 순서는 묶음 6이며 자동 시작하지 않는다. 사용자 지시로 evidence를 생성/복원하지 않았다. 아래 과거 판정은 당시 이력이다.

**Parity 4 당시:** [읽기 설정·이력·발행 링크 구현과 자기 재검토](FE_MEDIUM_PARITY_04_RESULT.md). D01/D03/D05의 mock 연결·수명 보호를 보완했다. Q05 Undo는 미확인, Q11은 도구별 판정 후 11/12 후속, V12/V16 원본 데이터·서체·플랫폼 차이는 잔여다. 다음은 [묶음 5 D06/V11/V14/V15](MEDIUM_PARITY/EXECUTION_PLAN.md#batch-05)이며 미착수다. 아래 과거 판정은 삭제하지 않고 당시 증거로 유지한다.

**Parity 3 추가 재검토:** [정책 View story 이동 시 잔존 모달과 접근권 상실 시 응답 초안 노출 수정](FE_MEDIUM_PARITY_03_RESULT.md#additional-review). D08의 수명 연결을 보완하며 V21/U/Q07 잔여와 다음 묶음4 범위는 유지한다. 최초 증거와 추가 실행은 별도 manifest로 구분한다.

**현재 — Parity 3(2026-11-23):** [D08/V21 구현·검증·재검토 결과](FE_MEDIUM_PARITY_03_RESULT.md). D08의 보이는 기사 영역과 기존 mock 도구/복귀를 연결했다. V21 자산·서체·272 응답 동일 재현은 잔여, U-S008/U-F34 미확인과 Q07 기기 대기는 유지한다. 다음은 [묶음4](MEDIUM_PARITY/EXECUTION_PLAN.md#batch-04), 미착수다. 아래 Parity 2 이전의 현재/미착수/다음 문구는 당시 이력이며 원본 요구·증거를 삭제하지 않는다.

**Parity 2 추가 재검토:** [포커스 복귀·검사기 누락 수정과 새 검증](FE_MEDIUM_PARITY_02_RESULT.md#additional-review)을 반영했다. Q02/C03의 공통 메뉴 복귀를 보완했으며 원본200화면 전체·Q02/Q12 전체 완료로 승격하지 않는다. 다음은 여전히 묶음3(D08/V21)이다.

**현재 — Parity 2(2026-11-23):** [공통 UI 보정·재검토 결과](FE_MEDIUM_PARITY_02_RESULT.md), [자체 UI 처리 기준](MEDIUM_PARITY/OWN_UI_POLICY.md)을 반영했다. Q02의 본문 폭/이미지 비율/표시 설정/팝오버와 Q12의 상태별 기준을 보완했다. Q02/Q12의 각 화면 잔여·Q01 전수 재현·Q07 기기 대기는 미완료다. 다음은 [묶음3 D08/V21](MEDIUM_PARITY/EXECUTION_PLAN.md#batch-03)이며 미착수다. 아래 감사·Parity 1의 미착수/다음 작업 문구는 당시 이력으로 보존한다.

[검토 결론](FE_MEDIUM_PARITY_AUDIT.md) · [재검토 결과](FE_MEDIUM_PARITY_REVIEW.md) · [63흐름](MEDIUM_PARITY/FLOWS.md) · [미확인 목록](MEDIUM_PARITY/UNKNOWN.md)

**Parity 1 후속 기록(2026-11-23):** [200화면 비교 조건](MEDIUM_PARITY/COMPARISON_BASELINE.md), [비교 프로토콜](MEDIUM_PARITY/COMPARISON_PROTOCOL.md), [공통 자산 기준](MEDIUM_PARITY/ASSET_BASELINE.md), [22개 실행 묶음·D/Q/V 전 항목 배정](MEDIUM_PARITY/EXECUTION_PLAN.md), [이번 실행 결과](FE_MEDIUM_PARITY_01_RESULT.md)를 추가했다. 200화면의 조건·추적 연결과 10개 웹 진단 캡처를 확보했으며, 동일 fixture/플랫폼의 전수 재현은 미완료다. Q01은 미완료, Q02는 기준 정리만 진행했다. 아래 기능 보완 FE 코드는 아직 수정하지 않았다. 다음 실행 대상은 묶음2의 공통 UI 기반이며 자동 착수하지 않는다.

**상태: 현재 확인한 잔여의 작업 정의 반영, FE 수정 미착수.** 작업 정의 자체도 재검토 대상이다. 아래 ID는 이번 감사의 보완 작업 ID이며 기존 Goal1~53의 번호/승인/완료 이력을 변경하지 않는다. 실제 구현 차이(D), 근거·범위·검증(Q), 원본 화면별 보정(V)을 구분한다. V는 화면 전체를 다시 만드는 지시가 아니라 각 R 요구의 차이를 확인하고 필요한 부분을 고치는 단위다.

우선 Q01/Q02로 비교 기준을 고정하고 D08의 정책 화면 잔여, D11의 Digest·내 목록 회원용 글 표시, D12의 게시 경과 시간, D13의 목록 상대 시간 및 각 V의 원본 차이를 보정한다. D01~D07의 상태/연결 결함도 같은 대상에서 함께 해결한다. D09/D10 구현과 Q07 실제 기기 검증은 구별한다. Q03~Q06/Q11은 근거 없는 기능 추가를 막기 위한 범위 작업이고, Q12는 현재 앱의 자체 추가 UI를 원본 비교에서 어떻게 처리할지 정하는 작업이다. 마지막은 Q10이다.

공통 완료 조건: 원본 PNG와 동일 데이터/상태의 비교, 관찰된 조작의 시작/종료·복귀·확정/취소, 관련 전역 상태의 연결을 기록한다. 상태를 바꾸는 구현은 의미 있는 실패·늦은 응답·A→B→A·source 교체·계정 격리 회귀를 검사한다. 단순 시각 수정마다 구현을 복사한 테스트를 추가하지 않는다. 필요한 타입/lint/기능 검사는 실제 수정 후 새 결과로 기록한다.

## 항목별 판정과 최초 작업 정의

이하 D/Q/V의 원본 범위·최초 작업·과거 검사와 판정 근거는 보존한다. 후속 처리 방향은 [현재 잔여](#current-residuals)를 따른다.

<a id="d01"></a>

## D01 — 발행 본문 링크의 늦은 실패 차단

- 최신 실행: [Parity 4](FE_MEDIUM_PARITY_04_RESULT.md)에서 문서/공급부/포커스 수명과 최신 요청 순번 보호·현재 오류 재시도를 보완했다. 아래 재현 기록은 수정 전 근거다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: DocumentReader의 문서/공급부/포커스·최신 요청 수명 보호. Parity4 및 읽기 회귀 근거; 과거 늦은 실패 재현은 수정 전 이력. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d01).

- 원본 맥락: [F08](MEDIUM_PARITY/FLOWS.md#f08), [F16](MEDIUM_PARITY/FLOWS.md#f16)

- 코드: [DocumentReader.tsx](<../FE/src/features/editor/DocumentReader.tsx>)

- 근거: 첫 링크 요청 대기 → 두 번째 성공 → 첫 번째 실패에서 이미 성공한 화면에 오류가 다시 뜬다. 작성자 웹사이트/정책 외부 링크의 후속 수정은 이 경로를 포함하지 않는다.

- 최초 작업 정의(이력): 현재 문서·화면 수명·최신 요청에만 성공/실패를 반영한다. 문서 교체와 unmount 때 이전 결과를 무효화한다.

- 최초 완료·검증 조건(현재 적용은 위 판정): 성공→이전 실패, 실패→최신 성공, 문서 A→B→A, 이탈 후 완료를 검증한다. 최신 요청이 실제 실패할 때의 오류/재시도는 유지한다.

- 증거 구분: A01: browser-results.json, stale-body-link-error.png; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d02"></a>

## D02 — 음소거의 기존/새 Digest 적용 정책과 연결

- 최신 실행: [Parity 6](FE_MEDIUM_PARITY_06_RESULT.md). 기존/새 호 원본 ID 배열은 보존하고 표시 시 현재 사용자 Mute/Block을 적용하는 자체 mock 정책으로 연결했다. Unmute는 원본에 있는 글을 다시 표시한다. 원본의 과거 호 정책은 미확인이다. 아래 근거·판정은 수정 전 이력이다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 기존/새 Digest 조회에 최신 Mute/Block 정책 적용. 실제 발송/원본 캐시 정책은 미확인. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d02).

- 원본 맥락: [F22](MEDIUM_PARITY/FLOWS.md#f22), [F43](MEDIUM_PARITY/FLOWS.md#f43)

- 코드: [DigestPanel.tsx](<../FE/src/features/digest/DigestPanel.tsx>)

- 근거: Home에서는 작가 글이 제외되나 날짜 변경 후 Digest 재조회에도 남는다. 코드는 blocked만 검사한다. 원본에는 mute 이후 Digest 화면이 없으므로 기존 호까지 무조건 숨기라고 단정할 수 없다.

- 최초 작업 정의(이력): 보관 SOURCES의 음소거 설명과 화면 관찰을 나누어 기존 발행분/다음 발행분/Unmute의 적용 시점을 명시한다. 해당 정책을 Digest 조회/필터 및 관계 상태와 연결한다.

- 최초 완료·검증 조건(현재 적용은 위 판정): Mute·Unmute, 날짜 왕복, 늦은 조회, A/B 전환을 검사한다. Home와 Digest의 차이가 의도적이면 이유와 적용 시점을 표시하고 최종 범위 판정을 남긴다.

- 증거 구분: A02: browser-results.json, digest-muted-refetched.png; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d03"></a>

## D03 — 발행 글의 읽기 이력·Viewed·읽기 설정 연결

- 최신 실행: [Parity 4](FE_MEDIUM_PARITY_04_RESULT.md)에서 공통 카탈로그/이력·카드 Viewed·직접/Article 경유 reader 설정을 연결했다. 아래 수정 전 근거는 보존하고 native/원본 동일성은 별도 잔여다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 발행 글 이력·Viewed·표시 설정 연결. Q11 후속에서 Highlight·인용 응답·무음 Listen도 연결. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d03).

- 원본 맥락: [F08](MEDIUM_PARITY/FLOWS.md#f08), [F14](MEDIUM_PARITY/FLOWS.md#f14), [F24](MEDIUM_PARITY/FLOWS.md#f24), [F41](MEDIUM_PARITY/FLOWS.md#f41), [F55](MEDIUM_PARITY/FLOWS.md#f55), [F62](MEDIUM_PARITY/FLOWS.md#f62)

- 코드: [ArticleRouteScreen.tsx](<../FE/src/app/navigation/ArticleRouteScreen.tsx>), [WrittenStoryScreen.tsx](<../FE/src/features/editor/WrittenStoryScreen.tsx>), [DocumentReader.tsx](<../FE/src/features/editor/DocumentReader.tsx>)

- 근거: 발행 글은 일반 기사 방문 처리를 우회한다. 읽은 뒤 이력은 비어 있고, 120%/Sans 설정 후에도 본문은 별도 18px serif다. 반응·저장 연결 완료를 이력/설정 완료로 확대할 수 없다.

- 최초 작업 정의(이력): 본인/타인·Public/Unlisted별 방문/Viewed/글자 크기·글꼴·테마 적용 범위를 확정하고 공통 계약에 연결한다. D05의 ID 해석도 함께 해결한다.

- 최초 완료·검증 조건(현재 적용은 위 판정): 발행→읽기→이력→재열기, 이력 삭제 후 Viewed, 설정 변경/재진입, 권한 철회·계정 전환을 확인한다. 작성 편집 화면 설정과 읽기 설정을 혼동하지 않는다.

- 증거 구분: A03: browser-results.json, browser-notes-font-results.json, written-history.png, written-font-settings.png; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d04"></a>

## D04 — 미확인 읽기 시간 0의 표시 통일

- **2026-11-24 잔여 판정:** Digest의 양수 시간만 표시하는 소비는6, 목록 카드/메모는7에서 해결. 이전 소비 누락을 새로 구현하지 않는다. [현재 결과](FE_MEDIUM_PARITY_01_08_REVIEW.md).

- 최신 실행: [Parity 7](FE_MEDIUM_PARITY_07_RESULT.md). 배정 소비자/연결 보완, 자체 정책·현재 검사·원본 차이/U/native는 결과 문서로 분리한다. 아래 판정은 수정 전 이력이다.

- 최신 실행: [Parity 6](FE_MEDIUM_PARITY_06_RESULT.md). Digest의 0·누락 읽기 시간을 숨기고 확인된 양수만 표시했다. 날짜 재조회·기사 복귀 후 동일하다. 메모 소비자는 묶음7 잔여이며 항목 전체 완료가 아니다. 아래 근거·판정은 수정 전 이력이다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 읽기 시간 0을 미확인 값으로 구분해 표시. 전문이 없는 글의 실제 읽기 시간은 미확인. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d04).

- 원본 맥락: [F41](MEDIUM_PARITY/FLOWS.md#f41), [F43](MEDIUM_PARITY/FLOWS.md#f43), [F45](MEDIUM_PARITY/FLOWS.md#f45)

- 코드: [DigestPanel.tsx](<../FE/src/features/digest/DigestPanel.tsx>), [ListNoteSheet.tsx](<../FE/src/features/bookmarks/ListNoteSheet.tsx>)

- 근거: fixture의 0은 미확인값인데 Digest와 Add a note의 미리보기에 0 min read가 표시된다.

- 최초 작업 정의(이력): 미확인 시간을 숨기거나 확인된 공통 미확인 표현으로 처리한다. 같은 필드의 카드/검색/탐색 소비자도 확인한다. 임의 시간을 채우지 않는다.

- 최초 완료·검증 조건(현재 적용은 위 판정): 0·확인된 양수·누락값을 분리해 검증하고, 메모 작성/취소 및 Digest 날짜 전환 후에도 가짜 시간이 생기지 않음을 확인한다.

- 증거 구분: A05: browser-notes-font-results.json, zero-minute-note.png; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d05"></a>

## D05 — 일반 기사 읽기 이력의 ID 해석 누락

- 최신 실행: [Parity 4](FE_MEDIUM_PARITY_04_RESULT.md)에서 일반 fixture·발행·정책 기사를 reactive 카탈로그로 해석하고 unavailable/차단/실패 재시도를 구분했다. 아래 기록은 수정 전 근거다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 일반/정책/발행 기사 ID를 카탈로그에서 해석해 읽기 이력과 연결. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d05).

- 원본 맥락: [F06](MEDIUM_PARITY/FLOWS.md#f06), [F14](MEDIUM_PARITY/FLOWS.md#f14), [F41](MEDIUM_PARITY/FLOWS.md#f41)

- 코드: [ReadingHistoryList.tsx](<../FE/src/features/reading-history/ReadingHistoryList.tsx>), [notificationFixtures.ts](<../FE/src/features/notifications/notificationFixtures.ts>)

- 근거: 알림으로 열 수 있는 example-latest-rates 기사가 이력에서는 Story unavailable이다. 조회가 mediumArticles에 한정된다. 작성 글과 별개인 기존 일반 기사 결함이다.

- 최초 작업 정의(이력): 이력의 기사 식별자를 실제 읽기 화면이 지원하는 카탈로그/발행 글 조회와 일치시킨다. 실제 삭제·차단·접근 불가 상태와 구분한다.

- 최초 완료·검증 조건(현재 적용은 위 판정): 알림→기사→이력→재열기 및 일반 Medium 기사를 대조한다. 삭제/차단/Unlisted 접근 철회와 실제 unavailable 복구/삭제도 확인한다.

- 증거 구분: A07: browser-additional-results.json, browser-reference-results.json, ordinary-fixture-history.png; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d06"></a>

## D06 — 동적 mock 사용자의 관계 관리 목록 누락

- 최신 실행: [Parity 5](FE_MEDIUM_PARITY_05_RESULT.md). D06 mock 연결 완료: 공통 카탈로그로 검색·공개 프로필·Following/Muted/Blocked를 연결하고 이름 변경·계정 전환·각 해제를 검증했다. 아래 판정은 수정 전/당시 기록이다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 동적 mock A/B 사용자 관계 관리 연결. 실제 사용자/서버 관계는 미연결. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d06).

- 원본 맥락: [F02](MEDIUM_PARITY/FLOWS.md#f02), [F12](MEDIUM_PARITY/FLOWS.md#f12), [F19](MEDIUM_PARITY/FLOWS.md#f19), [F21](MEDIUM_PARITY/FLOWS.md#f21), [F22](MEDIUM_PARITY/FLOWS.md#f22), [F55](MEDIUM_PARITY/FLOWS.md#f55)

- 코드: [RefineRecommendationsScreen.tsx](<../FE/src/features/recommendations/RefineRecommendationsScreen.tsx>), [ConnectionsScreen.tsx](<../FE/src/features/community/ConnectionsScreen.tsx>), [CatalogSearchResults.tsx](<../FE/src/features/search/CatalogSearchResults.tsx>)

- 근거: 검색에서 예시 독자 B를 Follow/Mute하면 내 프로필은 1 following이지만 My following/Refine Following/Muted에 B가 없다. 검색은 동적 사용자를 지원하고 관리 목록은 정적 directory/topics만 열거한다.

- 최초 작업 정의(이력): 관계·음소거 ID를 검색/공개 프로필과 같은 사용자 카탈로그로 해석한다. 관리 목록에서 실제 해제까지 연결한다.

- 최초 완료·검증 조건(현재 적용은 위 판정): A가 B 검색→Follow/Mute→세 관리 목록 확인→해제, B 이름 변경, 로그아웃/A↔B 전환을 검증한다. 숫자만 고치는 것으로 닫지 않는다.

- 증거 구분: A08: browser-connections-results.json, mock-user-own-following.png, mock-user-refine-following.png, mock-user-refine-muted.png; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d07"></a>

## D07 — 발행 글이 들어간 목록의 mock 다운로드

- **2026-11-24 잔여 판정:** 발행 문서/이미지 참조·버전·접근 철회는8 및 추가 검토에서 해결. 디스크/영속 offline은Q08 제외. [현재 결과](FE_MEDIUM_PARITY_01_08_REVIEW.md).

- 최신 Parity 8: [일반/발행 혼합 사본·version/권한·진행/완료 표시 및 실제 검사](FE_MEDIUM_PARITY_08_RESULT.md). 기능/mock 구현·두 검토/웹·타입/lint·전체302 suites/1578 tests·export 통과. 메모리 사본만 지원하며 원본 시각/U·native 대기는 유지한다. 아래는 기존 감사 이력이다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 발행 문서·사진을 포함한 목록의 메모리 다운로드 지원. 파일 다운로드/재시작 복원은 미지원. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d07).

- 원본 맥락: [F08](MEDIUM_PARITY/FLOWS.md#f08), [F41](MEDIUM_PARITY/FLOWS.md#f41), [F48](MEDIUM_PARITY/FLOWS.md#f48)

- 코드: [publishedArticle.ts](<../FE/src/features/editor/publishedArticle.ts>), [DownloadControl.tsx](<../FE/src/features/downloads/DownloadControl.tsx>)

- 근거: 기존 mock 다운로드는 발행 본문을 제공하지 않아 해당 글이 들어간 목록에서 본문 조회 실패/재시도 경로가 된다. 실제 영속 오프라인 여부와 별개다.

- 최초 작업 정의(이력): 발행 문서/이미지를 현재 다운로드 사본 계약에 공급하고 접근 권한·삭제·버전 정책을 연결한다. 실제 디스크 영속화는 Q08의 별도 범위다.

- 최초 완료·검증 조건(현재 적용은 위 판정): 일반/발행 혼합 목록의 다운로드 진행·완료·취소·실패 복구, 본문 열기, 원본 수정/삭제·권한 변경을 확인한다.

- 증거 구분: FE_GOAL_53_FOLLOWUP_RESULT.md 115행; 이번 새 다운로드 실행 아님; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d08"></a>

## D08 — Medium Rules의 원본 기사 요소·기능 연결

- **Parity 3 현재 판정:** [이번 결과](FE_MEDIUM_PARITY_03_RESULT.md)의 범위에서 헤더/작성자/강조/도구와 기존 mock 상태·복귀 연결 완료. 실제 Medium 도구 결과·전문은 미확인, 원본 자산/서체/응답272는 V21 잔여다. 아래는 감사 당시 근거/요구를 보존한 것이다.

- 판정: **Parity22 현재 판정.** 연결 보완 확인: 정책 발췌·작성자·반응/응답·저장/공유·무음 Listen. 전문/현재 정책 미확인, 개인 본문 선택/Highlight 저장은 미지원. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d08).

- 원본 맥락: [F34](MEDIUM_PARITY/FLOWS.md#f34)

- 코드: [ResponsesPanel.tsx](<../FE/src/features/responses/ResponsesPanel.tsx>), [ResponsePolicyLink.tsx](<../FE/src/features/responses/ResponsePolicyLink.tsx>)

- 근거: S008 원본에는 Medium Policy 로고, 듣기/더보기, Medium 아바타·작성자·Follow, 첫 문단 강조·세 번째 문단 시작, 하단 54K 박수·272 응답·북마크·공유가 보인다. Goal26에는 정책 진입과 원본 참조 계약이 있고 Goal53 S008/후속 결과도 기사 화면과의 차이를 이미 기록했다. 현재 분기는 두 발췌문과 안내·공식 링크다. 이 항목은 기존에 알려진 차이의 요소별 작업화이며 완전히 새 원본 누락은 아니다.

- 최초 작업 정의(이력): S008의 보이는 영역과 도구를 개별 구현 대상으로 명시한다. 정책 문서 식별자를 일반 기사 반응/관계/저장/듣기/공유 계약에 연결할 범위를 정한다. 원본에 없는 버튼 실행 결과나 정책 전문은 생성하지 않는다.

- 최초 완료·검증 조건(현재 적용은 위 판정): S008 비교 fixture의 헤더·본문·하단 도구, Responses→Rules→복귀를 검증한다. 추가 동작의 원본 미수록 여부·mock 정책·연결 결과를 각각 기록한다. 공식 외부 링크의 오류 보호는 별도 유지한다.

- 증거 구분: 이번 원본 PNG 재열람 + ResponsesPanel.tsx 246~286행 정적 확인. 새 앱 실행 결과 아님; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d09"></a>

## D09 — native 본문 안 선택·하이라이트 UX

- **Parity11 최신:** 한 문단 inline 선택과 메뉴/저장/인용 보완. 다중 문단은 별도 picker, 선택 중 rich 표현/좌표 보정은 알려진 구현 잔여다. [근거·담당·종료 조건](FE_MEDIUM_PARITY_11_RESULT.md#unknowns). 아래 별도 화면 설명은 이전 상태이며 Q07만 남았다는 뜻이 아니다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 본문 내 선택 손잡이·Copy/Highlight/Respond/Share·바깥 해제. 다중 문단 picker/읽기 사진 경계 제한, Android 기본 메뉴 제거 보류. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d09).

- 원본 맥락: [F25](MEDIUM_PARITY/FLOWS.md#f25), [F29](MEDIUM_PARITY/FLOWS.md#f29)

- 코드: [NativePassagePicker.tsx](<../FE/src/features/highlights/NativePassagePicker.tsx>), [PassageReader.tsx](<../FE/src/features/highlights/PassageReader.tsx>)

- 근거: S122는 읽는 본문 위 선택 핸들/메뉴다. native는 별도 Select a passage 화면과 Done을 사용한다.

- 최초 작업 정의(이력): 원본의 본문 안 선택·핸들·Highlight/Respond/Share 메뉴 흐름에 맞는 native 선택 구현을 설계/연결한다. web의 선택 통과로 native를 닫지 않는다.

- 최초 완료·검증 조건(현재 적용은 위 판정): 선택 범위·스크롤·한글/다중 문단·취소·기존 강조·인용 응답, 메뉴 위치와 복귀를 검사한다. 실제 기기 검증은 Q07에 별도로 남긴다.

- 증거 구분: S122 PNG, NativePassagePicker.tsx, FE_GOAL_53_FOLLOWUP_RESULT.md 27행; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d10"></a>

## D10 — 브랜드 시작 화면과 앱 자산 차이

- 판정: **Parity22 현재 판정.** 대체 자산 및 시작 UI 적용·사용자 수용으로 보정 종료. Medium 원본 시작 자산과 동일하지 않음; 실제 iOS 미실행은 필수 대기 아님. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d10).

- 과거 묶음18 상태: mock 보완·당시 검사/실제 웹 부분 비교. 당시 원본 독립 자산/정확 시각·native21/Q07 잔여; [결과](FE_MEDIUM_PARITY_18_RESULT.md). 현재 기기 완료 기준은 위 Parity22 판정을 따른다. 기존 담당 Goal23·41·49·52.

- 원본 맥락: [F53](MEDIUM_PARITY/FLOWS.md#f53), [F60](MEDIUM_PARITY/FLOWS.md#f60)

- 코드: [app.json](<../FE/app.json>), [SOURCES.md](<../FE/assets/app-icons/SOURCES.md>)

- 근거: S043은 검은 화면 중앙 Medium 워드마크다. 현재 app.json에는 대응 splash 설정이 없고 앱 아이콘은 자체 K 도형이라고 SOURCES에 명시한다. Goal53의 웹 Home 캡처는 브랜드 시작 화면 증거가 아니다.

- 최초 작업 정의(이력): 원본 동일 재현용 브랜드 시작/아이콘 자산과 적용 설정을 확정한다. 자체 K 자산은 동일 자산으로 세지 않는다. 파일 존재, 앱 선택 UI, 실제 런처/시작 적용을 각각 확인한다.

- 최초 완료·검증 조건(현재 적용은 위 판정): 원본 S043/S075의 크기·위치·색·선택 상태를 비교하고 cold start/아이콘 변경 결과는 Q07의 실제 플랫폼 실행에서 판정한다.

- 증거 구분: 이번 app.json·아이콘 SOURCES 확인 + 과거 Goal53 S043 비동등 판정; [증거 위치·시점](FE_MEDIUM_PARITY_AUDIT.md#evidence).

<a id="d11"></a>

## D11 — Digest·내 목록 카드의 회원용 글 표시

- **2026-11-24 잔여 판정:** Digest 및 내 목록의 memberOnly 별표 소비는6/7에서 해결. 회원 등급/다운로드/Viewed와 독립이다. [현재 결과](FE_MEDIUM_PARITY_01_08_REVIEW.md).

- 최신 실행: [Parity 7](FE_MEDIUM_PARITY_07_RESULT.md). 배정 소비자/연결 보완, 자체 정책·현재 검사·원본 차이/U/native는 결과 문서로 분리한다. 아래 판정은 수정 전 이력이다.

- 최신 실행: [Parity 6](FE_MEDIUM_PARITY_06_RESULT.md). Digest에서 memberOnly=true에만 금색 별표를 표시하고 false/미확인은 생략한다. 내 목록 카드 소비자는 묶음7 잔여이며 항목 전체 완료가 아니다. 아래 근거·판정은 수정 전 이력이다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: Digest·내 목록 카드의 회원용 글 표시. 실제 구독 자격/서버 paywall은 미연결. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d11).
- 원본: [S116](MEDIUM_PARITY/REQUIREMENTS_05.md#s116)의 `2 min read` 앞, [S132](MEDIUM_PARITY/REQUIREMENTS_06.md#s132)의 `3 min read` 앞에 금색 별표가 보인다. Goal53의 S132에도 “회원 표시 차이”가 기록되어 있었다.
- 코드: [DigestPanel.tsx](../FE/src/features/digest/DigestPanel.tsx) 86~104행의 `DigestStory`는 읽기 시간·박수·응답·저장·더보기를 렌더하지만 `memberOnly` 별표 분기가 없다. [mediumFixtures.ts](../FE/src/features/feed/data/mediumFixtures.ts)의 `medium-love`는 이미 `memberOnly: true`다. [IdentityLink.tsx](../FE/src/features/community/IdentityLink.tsx)의 작성자 인증 배지는 다른 의미다.
- 최초 작업 정의(이력): 원본과 같은 카드 위치·색·크기의 회원용 글 표시를 해당 기사 메타데이터에 연결한다. 현재 계정의 멤버십 등급, 작성자의 인증 배지, 프로필의 Friend 배지와 구분한다. S116 원본 기사와 현재 해당 날짜 fixture가 다른 문제는 Q01/V27에서 따로 맞춘다.
- 완료 조건: `memberOnly`가 참인 글과 거짓/미확인인 글을 나누어 표시 조건을 확인하고, 원본 읽기 시간·반응 행과 비교한다. 날짜 전환·320/393폭·Light/Dark에서 빠지거나 반응/저장 버튼을 밀어 겹치지 않는지 확인한다. 새 UI 실행 증거 없이 완료로 닫지 않는다.
- 이번 근거: 원본 S116/S132 PNG 재열람, 현재 JSX와 fixture의 정적 대조. 새 FE 캡처·브라우저 재현 결과는 아니다.

- 4차 검토에서 확장한 대상: [S077](MEDIUM_PARITY/REQUIREMENTS_04.md#s077)의 첫 기사 `How Useful is Mind Fullness on an Empty Stomach?`는 다운로드 아이콘과 `3 min read` 사이에 금색 별표가 있다. [mediumLibraryFixtures.ts](../FE/src/features/feed/data/mediumLibraryFixtures.ts)의 `medium-horse.reference.memberOnly`도 true지만 [ListStoryCard.tsx](../FE/src/features/bookmarks/ListStoryCard.tsx)의 메타데이터 행에는 별표 분기가 없다. Goal53 S011의 “회원표시 차이”와 같은 소비자에 해당하며, 기존 D11을 Digest에만 한정한 범위가 부족했다.
- 내 목록 완료 조건: S077 원본의 회원용 글과 같은 목록의 일반 글을 각각 비교하고, 순서 편집 전후에도 기사 ID에 맞는 별표를 유지한다. 다운로드 상태·Viewed·읽기 시간·날짜·저장·더보기와 겹치지 않는지 확인한다. [PublicListStoryCard.tsx](../FE/src/features/public-lists/PublicListStoryCard.tsx)는 이미 별표 분기가 있으므로 같은 미구현으로 집계하지 않는다. 공유 데이터에 별표가 있다고 모든 카드의 표시가 구현된 것으로 처리하지 않는다.

<a id="d12"></a>

## D12 — 발행 글 카드의 게시 경과 시간

- **Parity15 현재 판정:** [결과·검증·잔여](FE_MEDIUM_PARITY_15_RESULT.md). 실제 publishedAt의 Just now/m ago/h ago/기존 날짜와 미래값 방어를 보완하고 새 조회/체류·복귀 시계를 검증했다. 분/시간/일 경계는 자체 계약이며 native background는 대기. 아래 최초 조사 문장은 당시 코드의 이력이다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 발행 카드에 현재 발행 시각의 상대 시간 적용. 원본의 전체 시간·시차 정책은 미확인. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d12).
- 원본: [S169](MEDIUM_PARITY/REQUIREMENTS_07.md#s169)은 `23h ago`, [S178](MEDIUM_PARITY/REQUIREMENTS_08.md#s178)은 `Just now`다. 반응 수의 차이와 게시 경과 시간 표기를 독립 비교한다.
- 코드: [ProfileStories.tsx](../FE/src/features/profile/ProfileStories.tsx) 29행은 1분 미만이면 `Just now`, 그 밖에는 `new Date(item.publishedAt).toLocaleDateString()`을 출력한다. 원본과 게시 시각을 맞춰도23시간 경과를 `23h ago`로 렌더할 분기가 없다. 기존 기록의 날짜/fixture 차이만으로 닫을 수 없다.
- 최초 작업 정의(이력): 발행 글 카드의 관찰된 상대 시간 표현을 지원하고 동일 카드 재진입·시간 경과 시 갱신한다. 원본에 없는 분/시간/일 경계와 반올림 규칙은 자체 계약으로 명시하며 실제 Medium 정책으로 단정하지 않는다.
- 완료 조건: 게시 시각과 현재 시각을 고정한 `Just now`/`23h ago` 상태, 시간이 흐른 뒤 갱신, 화면 이탈/복귀, 미래/잘못된 시각의 처리까지 검증한다. 통계의 UTC 기간이나 초안 Edited 시각과 같은 포맷으로 강제 통합하지 않는다.
- 이번 근거: 원본 S169/S178 PNG와 JSX 조건의 정적 대조. 새 앱 실행·회귀 테스트 결과는 아니다.

<a id="d13"></a>

## D13 — 내 목록 상세의 상대 시간·글 개수 표시

- 최신 실행: [Parity 7](FE_MEDIUM_PARITY_07_RESULT.md). 배정 소비자/연결 보완, 자체 정책·현재 검사·원본 차이/U/native는 결과 문서로 분리한다. 아래 판정은 수정 전 이력이다.

- 판정: **Parity22 현재 판정.** 보완 구현 확인: 내 목록 상대 시간·글 수 표시. 빈 상세와 Library 빈 카드를 구분; 원본 전체 시간 정책 미확인. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#d13).
- 원본: [S106](MEDIUM_PARITY/REQUIREMENTS_05.md#s106)은 소유자 아래 `14 seconds ago`이고 `No stories`는 없다. [S011](MEDIUM_PARITY/REQUIREMENTS_01.md#s011)은 `6 seconds ago · 4 stories`, [S077](MEDIUM_PARITY/REQUIREMENTS_04.md#s077)은 `1 second ago · 4 stories`다. Library 카드의 `No stories`와 상세 화면의 빈 목록 메타데이터는 다른 상태다.
- 코드: [ReadingListScreen.tsx](../FE/src/features/bookmarks/ReadingListScreen.tsx)의 소유자 아래에는 글 개수 또는 `No stories`만 있다. [listTypes.ts](../FE/src/features/bookmarks/listTypes.ts)의 `UserListContent`/`UserList`에는 시간 필드가 없다. [createUserListStore.ts](../FE/src/features/bookmarks/createUserListStore.ts)의 `Date.now()`는 명령 범위·ID 생성용이며 화면 시간의 근거로 사용하면 안 된다.
- 최초 작업 정의(이력): 목록 상대 시간의 표시와 데이터 공급을 연결하고 빈 목록/채워진 목록의 메타데이터 조합을 나눈다. 생성·내용 변경·재정렬 중 어떤 시각을 표시하는지는 원본만으로 확정되지 않으므로 mock 계약을 명시한다. 상대 시간을 단순 고정 문자열로 넣거나 ID에서 추정하지 않는다. S106→S011은 기사 추가가 미수록이고14초→6초로 역행하므로 하나의 연속 성공 시나리오로 만들지 않는다.
- 완료 조건: 시각을 고정한 세 독립 비교 조건에서 원본 문구와 구분점·개수 표시를 확인한다. 자체 계약에 따라 재정렬 확정/취소·실패·재진입 시 시간과 내용이 일치하는지 검증하고, 계정 전환 시 다른 목록의 시각이 섞이지 않도록 한다. 초/분 등의 미수록 경계는 실제 Medium 규칙으로 단정하지 않는다. 기본 Reading list 및 공개 목록의 적용 범위도 별도로 판정한다.
- 이번 근거: 원본 PNG3장과 현재 JSX·타입·store 정적 대조. FE 실행·수정·회귀 테스트는 이번에 수행하지 않았다.

<a id="q01"></a>

## Q01 — 동일 비교 조건 고정

- 판정: **Parity22 현재 판정.** 기준 정리 완료: 원본 ID/조건/콘텐츠/수명과 기존 비교 기록 연결. 현재 200개 FE 상태의 신규 동일 조건 캡처는 없으며 원본과 1:1 픽셀 일치 판정 아님. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q01).

- 최초 작업 정의(이력): 원본 1179×2556 PNG, MCP 390×844 메타데이터, 과거 비교용 393×852 정규화/앱 영역 crop을 서로 구분한다. 실제 기기/DPR를 역산해 확정하지 않는다. 화면별 계정·권한·데이터·시간·스크롤·키보드·테마·크기·플랫폼을 고정하고 OS 영역 포함/제외를 기록한다.

- 최초 종료 조건(현재 적용은 위 판정): 원본200장에 대해 비교 가능한 fixture와 실제 FE 경로가 정리되어야 한다. 원본 데이터 fixture는 운영 숫자를 강제로 고정하는 수단이 아니다.

<a id="q02"></a>

## Q02 — 공통 서체·아이콘·자산·레이아웃 계약 보정

- Parity 2: [공통 보정·실행·재검토](FE_MEDIUM_PARITY_02_RESULT.md) 완료. 원본 폰트/vector 미확보와 각 V의 서체·간격·색·아이콘/crop 차이는 계속 미완료. 묶음2 결과를 화면 전체 완료로 전파하지 않는다.

- 판정: **Parity22 현재 판정.** 2단계 보정·차이 정리 종료 및 Android 사용자 수용 유지. 원본 서체 0개·102 crop 자산·인용선/미수록 자산 차이 기록. 아이콘은 확정되어 잔여에서 제외. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q02).

- 최초 작업 정의(이력): System/Georgia/Times 등 대체 폰트, 원본과 다른 아이콘·아바타·표지·앱 자산을 목록화하고 확보/대체/미확인을 나눈다. 글꼴 크기·행간·굵기·자간·줄바꿈·색·좌표·crop을 비교한다. 48×48 터치 영역과 보이는 아이콘 크기를 분리한다.

- 최초 종료 조건(현재 적용은 위 판정): 각 V 작업에서 원본과 다른 이유/남은 자산을 기록한다. 허용치가 정해지지 않은 상태에서 유사도를 임의 완료 기준으로 삼지 않는다.

<a id="q03"></a>

## Q03 — 원본 미확인 263개 묶음의 개별 종료 판정

- 판정: **Parity22 현재 판정.** 263개 U 질문 묶음 모두 재분류·연결 완료. 남은 원본 정책 질문은 미확인 유지; 현재 mock 정책/자동 검사로 원본의 답을 확정하지 않음. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q03).

- 최초 작업 정의(이력): UNKNOWN.md의 화면200+흐름63개 묶음을 각각 확인 근거/자체 mock 보완/명시적 제외/추가 근거 대기로 판정한다. 한 문장 안의 여러 질문을 모두 처리한다. 원본 미수록과 수집 누락을 혼동하지 않는다.

- 최초 종료 조건(현재 적용은 위 판정): 목록을 빈칸 없이 만들었다는 이유로 완료하지 않는다. 원본이 없으면 동일 여부는 미확인으로 남긴다. 공식 설명과 구현 후보는 SCOPE.md의 경계를 따른다.

<a id="q04"></a>

## Q04 — 초안 사용자 삭제의 범위 판정

**2026-12-02 제품 결정:** 원본에 실행이 없는 초안 목록 직접 삭제는 현재 필수 범위에서 제외한다. 새 원본 근거·명시적 추가 요구가 있을 때 재검토하며, 발행 후 초안 제거는 이미 동작하는 별도 기능이다. 아래 자료 대기/미지원 이력을 설계 전 필수 구현으로 읽지 않는다.

- Parity9: [F10 재확인·판정](FE_MEDIUM_PARITY_09_RESULT.md#unknowns). 삭제 실행 근거/명령이 없으며 발행 후 초안 제거와 구분했다. 임의 삭제 UI 추가 없음, 자료 또는 제품 결정 대기 유지.

- 판정: **Parity22 현재 판정.** 미지원 유지: 초안 사용자 삭제 명령/버튼 없음. 발행 후 자동 초안 제거와 구분. 원본 삭제 동작 미확인, 7단계 범위 결정 입력. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q04).

- 최초 작업 정의(이력): F10의 삭제 질문은 보관 PNG에 실행이 없다. DraftSource/초안 목록에 삭제 명령은 없으며 발행 때 초안 제거는 다르다. 정확 재현 우선 기준으로 삭제 UI를 임의 추가하지 않는다. 자료 확인 후 구현 대상 또는 명시적 제외로 갱신한다.

- 최초 종료 조건(현재 적용은 위 판정): 현재 결론은 기능 구현 완료가 아니라 자료 대기다. 사용자 삭제가 필요해지면 삭제/취소/실패/계정 격리 계약과 별도 검증을 작업으로 추가한다.

<a id="q05"></a>

## Q05 — 읽기 이력 삭제 후 Undo의 범위 판정

**2026-12-02 제품 결정:** 사용자가 삭제한 읽기 기록은 삭제 상태로 끝낸다. 삭제 후 복구는 현재 요구에서 제외하며 미결정 과제로 계속 남기지 않는다. 편집 Undo/Redo·목록에서 제거한 기사 Undo는 구현된 다른 기능으로 유지한다. 아래 원본 미확인/미지원 기록은 실제 관찰과 구현 상태의 이력이다.

- 최신 판정: [Parity 4](FE_MEDIUM_PARITY_04_RESULT.md)의 F14/F15 대조에서도 Undo는 미확인이다. 확인/취소는 자체 mock 정책이며 다른 기능 Undo를 근거로 사용하지 않는다. 근거 대기는 완료가 아니다.

- 판정: **Parity22 현재 판정.** 미지원 유지: 읽기 이력 삭제 후 Undo 없음. 확인/취소만 지원; 원본 Undo 근거 미확인. 편집기 Undo와 목록 Remove Undo는 별개. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q05).

- 최초 작업 정의(이력): F14의 Undo 질문과 현재 삭제 전 확인/취소를 구분한다. 원본 이력 Undo 실행은 미수록이며 Show less/목록 글 제거 Undo를 근거로 재사용하지 않는다.

- 최초 종료 조건(현재 적용은 위 판정): 자료 확인 전에는 삭제 후 Undo를 원본 필수 기능/완료로 세지 않는다. 채택 시 삭제한 이력과 Viewed 복구·동시 변경·계정 경계를 검증한다.

<a id="q06"></a>

## Q06 — 이미지 경계를 넘는 편집 선택

**2026-12-02 범위 명확화:** 작성기의 `Select across photos`는 구현·사용자 확인된 기능이다. 읽기 화면의 사진/구분선을 가로지르는 구절 선택과 구분한다. 읽기 추가 선택은 원본 근거나 명시적 요구 없이 필수 잔여로 삼지 않으며 일반 모드와의 시각/조작 차이를 이번 설계 진입 조건으로 재등록하지 않는다.

- Parity9: [현행 모델과 영향](FE_MEDIUM_PARITY_09_RESULT.md#unknowns). 이미지 앞뒤 독립 입력의 연속 선택 미지원 확인. 원본 실행 미수록과 native IME 대기는 별개이며 모델 전체 확장 안 함.

- 판정: **Parity22 현재 판정.** 편집기 구현·사용자 통과: 명시적 Select across photos 모드. 일반 모드와 동일 조작은 아니며 읽기의 사진/구분선 경계 선택은 미지원. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q06).

- 최초 작업 정의(이력): 현재 이미지 앞뒤가 별도 입력 구간이라 하나의 연속 선택을 지원하지 않는다. 보관본은 이미지 삽입/삭제를 보여 주지만 경계를 넘는 선택은 미수록이다. 지원 여부와 native IME 검증을 별개로 기록한다.

- 최초 종료 조건(현재 적용은 위 판정): 원본 근거 또는 명시적 제품 범위 결정 후 편집 모델 확장 여부를 결정한다. 현재 지원한다고 표기하지 않는다.

<a id="q07"></a>

## Q07 — 실제 iOS/Android 기기 검증

- 판정: **Parity22 현재 판정.** 기존 Android 사용자 확인과 [추가 iOS 안내 검사 순회](FE_MOBILE_EXECUTION_01_RESULT.md#ios-user-checks-finished-20261202) 종료. 새 사용자 검사 결과 대기 0개. 실제 휴대폰·전체 접근성·외부 효과는 별도 미검증이며 기존 결함·세부 미확인은 유지한다. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q07).

- 최초 작업 정의(이력): OS picker/권한/공유/사진 저장/앱 아이콘/알림 권한, Safe Area·키보드·Dynamic Type·VoiceOver/TalkBack·native drag/selection을 실제 빌드에서 검증한다. JS export/Jest/web 결과와 구분한다.

- 최초 종료 조건(현재 적용은 위 판정): D09의 구현 차이를 기기 미검증으로 축소하지 않는다. 이번 문서 작업에서 빌드/기기 실행을 시작하지 않으며 이미 구현된 adapter도 실제 기기 통과로 기록하지 않는다.

<a id="q08"></a>

## Q08 — 실제 외부 서비스와 mock 경계

- 판정: **Parity22 현재 판정.** 실제 구현·모의·외부 미연결 경계 기록 완료. 서버/DB/OAuth/발송/업로드/결제/TTS/영속 캐시는 미구현; 실제 OS 어댑터와 구분. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q08).

- 최초 작업 정의(이력): 실제 OAuth/메일/서버 저장·발행/결제/신고 처리/Push·Digest 발송/추천 알고리즘/링크 발급/TTS·AirPlay·백그라운드 재생/영속 오프라인을 mock 결과와 구분한다. 현재 UI 동일 재현 검토가 새 서비스 구축 승인은 아니다.

- 최초 종료 조건(현재 적용은 위 판정): mock UI·상태의 완료와 실제 외부 효력의 완료를 별도 판정한다. 이를 제외하고 제품 전체가 완전히 동일하다고 결론 내리지 않는다.

<a id="q09"></a>

## Q09 — Goal53 세 중간 증거 문구의 최종 판정

- **2026-11-24 잔여 판정:** 과거 완료 문구 판정과 실제 시각 보정은 별도다.7/8 추가 수정은59602be에 포함되었고 tools/evidence 경로는 현재 실행 입력이 아니다. [현재 결과](FE_MEDIUM_PARITY_01_08_REVIEW.md).

- 판정: **Parity22 현재 판정.** 기존 Goal53 중간 증거 문구의 최종 판정 연결 완료. 과거 실행·현재 코드·현존하지 않는 캡처를 구분하고 오래된 증거를 새 실행으로 승격하지 않음. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q09).

- 최초 작업 정의(이력): S015/S068/S125의 기존 PNG와 당시 해시를 대조한 기록을 요약 문서에 보존한다. 세 항목은 차이 잔여이며 S068의 정확 참조 fixture는 미검증이다. 촬영 예정 등의 과거 문장을 새 실행 기록으로 바꾸지 않는다.

- 최초 종료 조건(현재 적용은 위 판정): 이번 문서의 증거 표를 현재 해석으로 읽는다. 실제 시각 수정/재촬영은 V10/V05/V16에서 별도로 수행한다.

<a id="q10"></a>

## Q10 — 보완 구현 뒤 전수 종료 판정

- 판정: **Parity22 현재 판정.** 6단계 전수 판정 작업 완료: S200/F63/T273/R1395/U263/C72/G53 및 D/Q/V59 모두 연결. 미지원/차이/미확인 잔존을 포함한 감사 종료이며 전체 동일성 통과 아님. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q10).

- 최초 작업 정의(이력): 각 R 요구,273개 T 맥락,263개 U 질문,72개 기존 C 작업을 다시 역대조한다. 하나의 대표 캡처나 테스트 통과를 다른 상태의 완료로 전파하지 않는다.

- 최초 종료 조건(현재 적용은 위 판정): 200화면 각각의 원본/현재 비교·세부 차이·실행 조건과 주요 조작/연결 검증을 남긴다. 미확인·차이 잔여·플랫폼 대기가 있으면 전체 동일 완료를 선언하지 않는다.

<a id="q11"></a>

## Q11 — 발행 글과 일반 기사의 읽기 기능 적용 범위
- **Parity12 최신:** [근거·검증·잔여](FE_MEDIUM_PARITY_12_RESULT.md#support). 일반/정책 무음 mock과 발행 본인·타인×Public/Unlisted 미지원을 구분했다. 미지원 구현과 원본/제품 결정 대기를 분리하며 Highlight11/다운로드8 등 Q11 전체 완료로 합치지 않는다.


- **Parity11 최신:** [본인/타인×Public/Unlisted 지원표](FE_MEDIUM_PARITY_11_RESULT.md#support). 발행 Highlight/구절 선택 인용은 현재 미지원으로 명시, 원본 근거·제품 확장 결정은 대기다. 정책 기사도 개인 강조 미지원이다. 이 판정은 Listen12/다운로드8과 별도이며 Q11 전체 완료 아님.

- **2026-11-24 잔여 판정:** 발행 글 다운로드는8에서 해결. Highlight/인용은11, Listen은12에서 기능별 판정한다. [현재 결과](FE_MEDIUM_PARITY_01_08_REVIEW.md).

- 최신 부분 판정: [Parity 4 도구별 지원표](FE_MEDIUM_PARITY_04_RESULT.md)에서 이력/표시 설정과 미지원 Highlight·인용·Listen을 구분했다. 묶음 4의 판정만 반영하며 묶음 11/12의 채택·구현·검증은 미완료다.

- 판정: **Parity22 현재 판정.** 일반·발행 글의 표시 설정/이력/반응/저장·Highlight/인용 응답/무음 Listen 연결. 정책 발췌 개인 선택과 읽기 사진 경계는 미지원, 실제 음성은 없음. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q11).

- 최초 작업 정의(이력): WrittenStoryScreen은 별도 제목/작성자/반응·저장·본문 경로다. 기존 후속 보완은 설명 수준·Highlight·오디오까지 동일 도메인으로 확장하지 않았다고 명시한다. 이력/표시(D03),다운로드(D07) 외에 읽기 도구의 적용 대상을 각각 명시한다.

- 최초 종료 조건(현재 적용은 위 판정): 본인/타인·Public/Unlisted별로 Highlight/인용/Listen/관련 본문 도구를 지원·미지원·자료 대기로 판정한다. 게시 후 모든 읽기 기능이 연결됐다고 묶어서 완료하지 않는다. 원본에 없는 자체 동작은 구분한다.

<a id="q12"></a>

## Q12 — 원본에 없는 자체 추가 UI의 처리

- Parity 2: [상태별 기준](MEDIUM_PARITY/OWN_UI_POLICY.md)·[실행 결과](FE_MEDIUM_PARITY_02_RESULT.md)를 추가했다. A/B·탭·펼침·모달 단계에 따른 노출을 구분하고 기능 접근/mock 고지를 유지한다. 작성 글·About·Rules·듣기의 이번 확인은 코드 조건이며 각 담당 묶음의 실제 배치 검증은 남았다.

- 판정: **Parity22 현재 판정.** 자체 UI·사용자 지정 차이 기록 완료 및 현 Android 수용. 하트/사진/도구 아이콘·Save to 목록 선 제거·모의 안내/추가 진입 유지; 원본과 동일하다고 주장하지 않음. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#q12).
- 근거: [ProfileScreen.tsx](../FE/src/features/profile/ProfileScreen.tsx)의 `Continue setup`/`Drafts`/모의 계정 안내, [SettingsScreen.tsx](../FE/src/features/settings/SettingsScreen.tsx)의 `Mock:`·`Reading tools · local example`, [ReferenceArticleView.tsx](../FE/src/features/article/ReferenceArticleView.tsx)의 Reading tools, [WrittenStoryScreen.tsx](../FE/src/features/editor/WrittenStoryScreen.tsx)의 `모의 발행` 등은 보관 원본과 다른 현재 UI다. 작성자 About의 추가 웹사이트 줄과 정책 발췌 안내도 기존 후속 결과에 차이로 기록되어 있다.
- 4차 범위 보강: [ListeningPlayer.tsx](../FE/src/features/listening/ListeningPlayer.tsx)의 작성자 옆 `· Mock`/확장 화면 `Mock preview · no audio`, [MembershipSheet.tsx](../FE/src/features/membership/MembershipSheet.tsx)의 모의 결제 안내/성공 문구도 각각 V18/V31에 연결한다. 이 기능들의 외부 서비스 미연동(Q08)과 자체 안내가 배치에 미치는 영향(Q12)은 별도 판정이다. S159의 `You can now access the best of Medium.`는 원본에도 있으므로 자체 추가 문구로 분류하지 않는다.
- 노출 판정: `Continue setup`은 온보딩 재개 가능 상태에 의존하고 Reading tools 내용도 펼침 상태에 의존한다. 코드에 요소가 있다는 사실을 모든 원본 상태에서 항상 노출된다는 뜻으로 일반화하지 않는다. 비교 fixture의 실제 노출 조건부터 맞춘다.
- 최초 작업 정의(이력): 원본에 있는 요소를 추가하는 검사와 함께, 현재 앱에만 있는 요소·추가 진입점·문구를 화면별로 목록화한다. 각 요소의 필요성·노출 조건·배치·원본 화면에 미치는 영향을 정하고 원본 재현 경로에서 어떻게 처리할지 기록한다. 문서에서 이름만 언급한 채 원본 동일 완료로 처리하지 않는다.
- 최초 종료 조건(현재 적용은 위 판정): V13/V14/V18/V21/V31/V32/V33과 발행 글 상세에서 자체 요소가 원본 제목/필터/본문/카드/스크롤 위치를 바꾸는지 비교한다. 이 목록 외 화면도 같은 기준을 적용한다. 별도 배치나 노출 조건 변경 후에도 초안·온보딩·설명 기능의 접근 경로가 끊기지 않음을 확인한다. 모의/실제 서비스의 차이를 숨기거나 실제 계정·결제·발행이 완료된 것처럼 표시하지 않는다.
- 경계: 이번 작업은 검토 문서 보완이다. 기존 기능 삭제나 원본에 없는 새 화면 설계는 아직 실행하지 않았다. 유지하기로 한 자체 UI는 명시적인 원본 차이로 남는다.

<a id="v01"></a>

## V01 — 홈

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 피드 탭·빈 Featured·알림 점·기사/작성/추천 이동이 로컬 카탈로그와 연결됨. 한계: 추천·개인화·페이지 데이터는 fixture; 원본 시점별 기사·집계·스크롤과 현재 상태의 일치는 별도 미확인. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v01).

- 전체 대상: [S026](MEDIUM_PARITY/REQUIREMENTS_02.md#s026), [S061](MEDIUM_PARITY/REQUIREMENTS_03.md#s061), [S069](MEDIUM_PARITY/REQUIREMENTS_03.md#s069), [S086](MEDIUM_PARITY/REQUIREMENTS_04.md#s086), [S176](MEDIUM_PARITY/REQUIREMENTS_08.md#s176)

- FE 조사 경로: [HomeFeedScreen.tsx](<../FE/src/features/feed/HomeFeedScreen.tsx>), [FollowingFeed.tsx](<../FE/src/features/community/FollowingFeed.tsx>)

- 개별 완료 조건: For you의 원형 −와 Featured의 북마크를 구분한다. 헤더 접힘, 탭 가로 위치, New 배지, 알림 점, 빈 Featured CTA와 채워진 목록을 각각 비교한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v02"></a>

## V02 — 탐색·검색

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Stories/People/Publications/Topics/Lists 검색과 빈 결과·유형별 목적지 연결. 한계: 검색 정렬·카테고리 계층은 자체 정책; 일부만 캡처된 Staff Pick은 안내로 처리하고 본문을 생성하지 않음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v02).

- 전체 대상: [S004](MEDIUM_PARITY/REQUIREMENTS_01.md#s004), [S021](MEDIUM_PARITY/REQUIREMENTS_01.md#s021), [S053](MEDIUM_PARITY/REQUIREMENTS_03.md#s053), [S070](MEDIUM_PARITY/REQUIREMENTS_03.md#s070), [S079](MEDIUM_PARITY/REQUIREMENTS_04.md#s079), [S098](MEDIUM_PARITY/REQUIREMENTS_04.md#s098), [S174](MEDIUM_PARITY/REQUIREMENTS_07.md#s174), [S185](MEDIUM_PARITY/REQUIREMENTS_08.md#s185)

- FE 조사 경로: [SearchScreen.tsx](<../FE/src/features/search/SearchScreen.tsx>), [CatalogSearchResults.tsx](<../FE/src/features/search/CatalogSearchResults.tsx>), [ExploreSections.tsx](<../FE/src/features/search/ExploreSections.tsx>)

- 개별 완료 조건: 검색 빈 화면의 토픽 행, Stories 결과, 다섯 탭과 X를 분리한다. Trending 순위, Staff Picks 가로 카드, Recommended 세로 카드, Who to follow 가로 이동을 원본 상태별로 비교한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v03"></a>

## V03 — 토픽·큐레이션 미리보기

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 토픽 Follow/해제·관련 칩·추천 기사·curated list 이동. 한계: 토픽 집계·연관·추천은 보관 fixture/자체 정책, 실제 추천 서비스 미연결. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v03).

- 전체 대상: [S057](MEDIUM_PARITY/REQUIREMENTS_03.md#s057), [S091](MEDIUM_PARITY/REQUIREMENTS_04.md#s091), [S107](MEDIUM_PARITY/REQUIREMENTS_05.md#s107)

- FE 조사 경로: [TopicScreen.tsx](<../FE/src/features/topics/TopicScreen.tsx>)

- 개별 완료 조건: Life와 Self Improvement는 별도 대상이다. Follow/Following·집계·관련 칩·헤더 축소와 See the full list의 대상 보존을 확인한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v04"></a>

## V04 — 공개 목록

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 공개 목록 저장·반응·응답·소유자/글 이동·비공개/삭제 접근 철회. 한계: 목록/기사 저장과 반응은 서로 다른 메모리 자원; 타 계정 서버 권한·업데이트 알림 미연결. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v04).

- 전체 대상: [S014](MEDIUM_PARITY/REQUIREMENTS_01.md#s014), [S135](MEDIUM_PARITY/REQUIREMENTS_06.md#s135)

- FE 조사 경로: [PublicListScreen.tsx](<../FE/src/features/public-lists/PublicListScreen.tsx>), [SavePublicListControl.tsx](<../FE/src/features/public-lists/SavePublicListControl.tsx>), [PublicListStoryCard.tsx](<../FE/src/features/public-lists/PublicListStoryCard.tsx>), [ArticleBookmarkControl.tsx](<../FE/src/features/bookmarks/ArticleBookmarkControl.tsx>)

- 개별 완료 조건: 목록 전체 Save와 개별 기사 저장, 목록 박수·응답·Share를 구분한다. 8 stories/108 saves와 98 claps/1 response는 비교 화면 데이터이며 현재 사용자 수를 위조하지 않는다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v05"></a>

## V05 — 알림

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 알림 대상 해석·읽음·Follow·닫힌/차단된 대상 오류·복귀. 한계: 알림 목록은 fixture; 녹색선의 원본 의미·실제 이벤트 전달 미확인. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v05).

- 전체 대상: [S068](MEDIUM_PARITY/REQUIREMENTS_03.md#s068)

- FE 조사 경로: [NotificationsScreen.tsx](<../FE/src/features/notifications/NotificationsScreen.tsx>)

- 개별 완료 조건: 원본 네 행의 사용자·목록·글 이벤트, Follow가 있는 행, 녹색선, 날짜·아이콘을 고정 fixture에서 비교한다. 녹색선을 원본 읽음 정책으로 단정하지 않는다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v06"></a>

## V06 — 발행·토픽

- Parity9: [결과](FE_MEDIUM_PARITY_09_RESULT.md). 설명/검색/선택 칩 스크롤 보정, 0개 Save·선택/취소·발행/초안 제거의 navigation 검증. 웹 새 렌더·원본 이미지/서체/정확 간격은 잔여이며 전체 동일성 완료 아님.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Topics 최대 5개·취소/Save·Publication 선택·Unlisted·미리보기·모의 발행. 한계: 실제 Publication 심사/제출·공개 URL·서버 발행 없음; 유효성·멱등성은 현재 mock 계약. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v06).

- 전체 대상: [S023](MEDIUM_PARITY/REQUIREMENTS_01.md#s023), [S029](MEDIUM_PARITY/REQUIREMENTS_02.md#s029), [S044](MEDIUM_PARITY/REQUIREMENTS_02.md#s044), [S065](MEDIUM_PARITY/REQUIREMENTS_03.md#s065), [S115](MEDIUM_PARITY/REQUIREMENTS_05.md#s115), [S118](MEDIUM_PARITY/REQUIREMENTS_05.md#s118), [S146](MEDIUM_PARITY/REQUIREMENTS_06.md#s146)

- FE 조사 경로: [PublishTopics.tsx](<../FE/src/features/editor/PublishTopics.tsx>), [StoryEditorScreen.tsx](<../FE/src/features/editor/StoryEditorScreen.tsx>)

- 개별 완료 조건: 검색 X와 chip X, 0/5·3/5·최대5, 빈값 Save의 모양, 미리보기 Edit/Publication/Unlisted/Publish now와 스크롤 헤더를 각각 확인한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v07"></a>

## V07 — 편집기 서식

- 추가 보완: [최신 부분 구현·재검증](FE_MEDIUM_PARITY_09_RESULT.md#additional-review). 전체 quote 구간의 선/여백, iOS 문단 정렬 및 구분선 자간/색을 연결했다. 혼합 인용선·native 목록 내어쓰기·Android 혼합 정렬은9의 구현 잔여이고 실제 native 입력/IME는 별도 대기다. 아래 인용선 부재는 최초 실행 시점이다.

- Parity9: [결과·알려진 native 차이](FE_MEDIUM_PARITY_09_RESULT.md#review). 기존 서식/선택/링크/문서 보존 자동 검증, 코드 실행 원본 미확인 유지. native 인용선/목록 들여쓰기/구분선 배치는 구현 잔여, 실제 입력/IME는 별도 기기 대기.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 리치텍스트·한글 조합·서식·커서·Undo/Redo·명시적 사진 연속 선택 모드. 한계: 인용선 18dp·사진 선택 모드 여백/모드 전환 재선택 차이; 원본의 사진 경계 선택 방식은 미수록. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v07).

- 전체 대상: [S017](MEDIUM_PARITY/REQUIREMENTS_01.md#s017), [S018](MEDIUM_PARITY/REQUIREMENTS_01.md#s018), [S031](MEDIUM_PARITY/REQUIREMENTS_02.md#s031), [S042](MEDIUM_PARITY/REQUIREMENTS_02.md#s042), [S060](MEDIUM_PARITY/REQUIREMENTS_03.md#s060), [S137](MEDIUM_PARITY/REQUIREMENTS_06.md#s137), [S183](MEDIUM_PARITY/REQUIREMENTS_08.md#s183)

- FE 조사 경로: [RichDocumentBody.tsx](<../FE/src/features/editor/RichDocumentBody.tsx>), [editorModel.ts](<../FE/src/features/editor/editorModel.ts>), [StoryEditorScreen.tsx](<../FE/src/features/editor/StoryEditorScreen.tsx>)

- 개별 완료 조건: 제목과 본문, 회색 문자 스타일, 이탤릭 인용선, bullet, 점3개 구분선, 선택 중 도구 색과 키보드 위 툴바를 비교한다. 코드 도구의 실행 후 모습은 원본 미확인이다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v08"></a>

## V08 — 편집기 이미지

- Parity9: [결과](FE_MEDIUM_PARITY_09_RESULT.md). 로컬 사진 독립2열/키보드 회피와 취소/성공 후 입력 복귀 보정, 검색/실패/재시도/삽입/삭제/늦은 응답과 계정 격리 검증. 원본 사진/credit·실제 렌더/키보드는 잔여; pending 중간 위치는 확인된 자체 정책이며 원본 미수록/제품 판정으로 분리한다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Camera/Library 기기 선택·로컬 이미지 수명, Unsplash 형식 fixture 검색/삽입/삭제. 한계: 서버 업로드/Unsplash API 없음; 보관 이미지 7개+기존 예시 4개, 가려진 원본 2카드 미확보. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v08).

- 전체 대상: [S087](MEDIUM_PARITY/REQUIREMENTS_04.md#s087), [S126](MEDIUM_PARITY/REQUIREMENTS_06.md#s126), [S148](MEDIUM_PARITY/REQUIREMENTS_06.md#s148)

- FE 조사 경로: [StoryEditorScreen.tsx](<../FE/src/features/editor/StoryEditorScreen.tsx>), [ImagePickerSheet.tsx](<../FE/src/features/editor/ImagePickerSheet.tsx>)

- 개별 완료 조건: 사진 소스 시트, Unsplash 2열 가변 높이와 작가 표시, 준비 중 덮개·스피너·녹색 테두리·X, 삽입 후 키보드 상태를 각각 비교한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v09"></a>

## V09 — 초안·작성 메뉴

- Parity9: [결과·추가 재검토](FE_MEDIUM_PARITY_09_RESULT.md#review). 실제 Drafts 재개→발행 연결, 네 메뉴/자동 저장/실패 보존 검증. 열린 목록의 Edited 시간 갱신 누락 수정, 재조회/재저장 없이 타이머 정리 회귀 통과. 서버 영속성 증거 아님, 실제 시트 렌더 대기.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 자동 저장·재시도·Close·초안 목록/재개·모의 발행 후 초안 제거. 한계: 메모리 source 수명; 프로세스 재실행 복원·동기화 없음. 사용자가 기존 초안을 삭제하는 명령은 미지원(Q04). [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v09).

- 전체 대상: [S030](MEDIUM_PARITY/REQUIREMENTS_02.md#s030), [S139](MEDIUM_PARITY/REQUIREMENTS_06.md#s139)

- FE 조사 경로: [DraftsScreen.tsx](<../FE/src/features/editor/DraftsScreen.tsx>), [createDraftSession.ts](<../FE/src/features/editor/createDraftSession.ts>)

- 개별 완료 조건: 더보기 네 메뉴의 순서·각 목적지, Drafts 제목/Edited 시각/Close/재개를 확인한다. 목록의 시각 표시는 서버 동기화 완료 표시가 아니다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v10"></a>

## V10 — 멘션

- Parity9: [결과](FE_MEDIUM_PARITY_09_RESULT.md). @ 안내/후보가 툴바 자리를 차지하고 선택 후 복원하도록 수정. 제공된 avatar 표시와 target 저장 분리, 동명이인/커서/초안·발행 보존 검증. 원본 후보2명 사진과 실제 렌더/키보드는 잔여, 알림 제외.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. @ 검색·동명이인 핸들·대상 ID 삽입·멘션 프로필 이동. 한계: 후보는 fixture; 실제 사용자 검색·알림 전송 없음. 멘션 삽입 중 Undo/Redo 숨김/복귀 보정. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v10).

- 전체 대상: [S015](MEDIUM_PARITY/REQUIREMENTS_01.md#s015), [S180](MEDIUM_PARITY/REQUIREMENTS_08.md#s180), [S196](MEDIUM_PARITY/REQUIREMENTS_08.md#s196)

- FE 조사 경로: [MentionSuggestions.tsx](<../FE/src/features/editor/MentionSuggestions.tsx>), [DocumentReader.tsx](<../FE/src/features/editor/DocumentReader.tsx>)

- 개별 완료 조건: @만 있는 안내, samlee 검색의 이름·아바타·핸들 세 행, 녹색 이름 삽입과 커서·툴바·키보드 위치를 비교한다. 실제 알림 발송은 별도다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v11"></a>

## V11 — 추천 관리

- 최신 실행: [Parity 5](FE_MEDIUM_PARITY_05_RESULT.md). 추천 행 소개 폭·동적 사용자 목록을 보완하고 탭/필터/빈 상태/See all·See more·해제를 확인했다. 원본 서체·정확 배치/추가 데이터는 잔여다. 아래 판정은 수정 전/당시 기록이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Suggestions/Following/Muted/Reading history·필터·동적 A/B 사용자 관리 연결. 한계: 추천 알고리즘·개인화 영속성 없음. 별도 원본 시점의 계정 상태를 한 세션 결과로 합치지 않음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v11).

- 전체 대상: [S022](MEDIUM_PARITY/REQUIREMENTS_01.md#s022), [S033](MEDIUM_PARITY/REQUIREMENTS_02.md#s033), [S099](MEDIUM_PARITY/REQUIREMENTS_04.md#s099), [S104](MEDIUM_PARITY/REQUIREMENTS_05.md#s104), [S151](MEDIUM_PARITY/REQUIREMENTS_07.md#s151), [S194](MEDIUM_PARITY/REQUIREMENTS_08.md#s194)

- FE 조사 경로: [RefineRecommendationsScreen.tsx](<../FE/src/features/recommendations/RefineRecommendationsScreen.tsx>)

- 개별 완료 조건: 네 탭, All/Writers/Publications/Topics, 빈 Following, 종류별 count/See all, Follow/Following, See more suggestions를 개별 확인한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v12"></a>

## V12 — 읽기 이력

- 최신 실행: [Parity 4](FE_MEDIUM_PARITY_04_RESULT.md)에서 S190/S052/S045 웹 촬영과 삭제·재열기·Explore를 확인했다. 부분 노출 원본 카드/집계·원본 서체·OS 영역·정확 스크롤 차이는 남아 동일 재현 완료가 아니다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 일반·발행·정책 글 이력/Viewed·개별/전체 삭제·확인/취소. 한계: 이력 삭제 후 Undo는 미지원이며 원본 실행 근거도 없음(Q05); 보존 기간/기기 동기화 미정. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v12).

- 전체 대상: [S045](MEDIUM_PARITY/REQUIREMENTS_02.md#s045), [S052](MEDIUM_PARITY/REQUIREMENTS_03.md#s052), [S190](MEDIUM_PARITY/REQUIREMENTS_08.md#s190)

- FE 조사 경로: [ReadingHistoryList.tsx](<../FE/src/features/reading-history/ReadingHistoryList.tsx>)

- 개별 완료 조건: 전체 Clear history와 개별 휴지통을 분리하고 빈 상태 Explore·목록 스크롤을 확인한다. 발행일을 읽은 시각으로 바꾸지 않는다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v13"></a>

## V13 — 기사 읽기·반응

- **최신 Parity10:** Goodbye Notion 구분자와 추천 ID 결합 수정, 개발 비교 집계 분리. 서체/미수록 본문/실제 렌더는 잔여. [현재 결과](FE_MEDIUM_PARITY_10_RESULT.md). 아래 최초 조사/이전 잔여 기록과 구분하며 전체 동일성 완료가 아니다.

- 1~8 잔여 검토 인계: Goodbye Notion을 열면 빈 발행일 뒤 구분자가 남는다. 원본 미확인이 아닌 `ReferenceArticleView`의 알려진 UI 잔여이며 묶음10에서 존재하는 메타데이터만 연결해 수정·검증한다. [현재 판정](FE_MEDIUM_PARITY_01_08_REVIEW.md).

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 본문·반응·작성자·관련글·응답 미리보기·공유·읽기 도구 연결. 한계: 일부 기사는 전체 본문 미수록 안내만 제공. 누적 반응 모델은 유지하고 하트 모양은 사용자 확정; 서버 집계 없음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v13).

- 전체 대상: [S007](MEDIUM_PARITY/REQUIREMENTS_01.md#s007), [S037](MEDIUM_PARITY/REQUIREMENTS_02.md#s037), [S102](MEDIUM_PARITY/REQUIREMENTS_05.md#s102), [S140](MEDIUM_PARITY/REQUIREMENTS_06.md#s140), [S147](MEDIUM_PARITY/REQUIREMENTS_06.md#s147), [S164](MEDIUM_PARITY/REQUIREMENTS_07.md#s164), [S175](MEDIUM_PARITY/REQUIREMENTS_07.md#s175), [S179](MEDIUM_PARITY/REQUIREMENTS_08.md#s179), [S187](MEDIUM_PARITY/REQUIREMENTS_08.md#s187), [S189](MEDIUM_PARITY/REQUIREMENTS_08.md#s189)

- FE 조사 경로: [ArticleDetailScreen.tsx](<../FE/src/features/article/ArticleDetailScreen.tsx>), [ReferenceArticleView.tsx](<../FE/src/features/article/ReferenceArticleView.tsx>), [ClapControl.tsx](<../FE/src/features/reactions/ClapControl.tsx>)

- 개별 완료 조건: 제목/부제/작가/읽기시간/표지 출처, 본문 강조·링크·삽입 이미지·토픽·작성자·응답 미리보기·관련 글·고정 반응 바를 각각 비교한다. +16은 입력 피드백이며 터치 횟수 증거가 아니다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v14"></a>

## V14 — 작성자·관계

- 최신 실행: [Parity 5](FE_MEDIUM_PARITY_05_RESULT.md). 공개 프로필·관계 목록·follow/email과 이름 반영을 검증하고 메뉴 수명·행 배치를 보완했다. S093 별도 snapshot·원본 반응 수/서체·About 자체 website 차이는 남는다. 아래 판정은 수정 전/당시 기록이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 공개 프로필·Follow/Unfollow·이메일 옵션·관계 목록. 한계: 원본 미수록 followers 명단·집계/배지 정책은 자체 범위; 실제 이메일 구독·서버 관계 없음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v14).

- 전체 대상: [S025](MEDIUM_PARITY/REQUIREMENTS_01.md#s025), [S038](MEDIUM_PARITY/REQUIREMENTS_02.md#s038), [S048](MEDIUM_PARITY/REQUIREMENTS_02.md#s048), [S049](MEDIUM_PARITY/REQUIREMENTS_02.md#s049), [S083](MEDIUM_PARITY/REQUIREMENTS_04.md#s083), [S090](MEDIUM_PARITY/REQUIREMENTS_04.md#s090), [S103](MEDIUM_PARITY/REQUIREMENTS_05.md#s103), [S130](MEDIUM_PARITY/REQUIREMENTS_06.md#s130)

- FE 조사 경로: [PublicIdentityScreen.tsx](<../FE/src/features/community/PublicIdentityScreen.tsx>), [FollowControl.tsx](<../FE/src/features/community/FollowControl.tsx>), [ConnectionsScreen.tsx](<../FE/src/features/community/ConnectionsScreen.tsx>)

- 개별 완료 조건: Stories/Lists/About, Pinned, member/Friend 시작 월, Follow 성공·메뉴·해제 토스트, Email on/off, 작가와 publication 관계 목록을 각각 확인한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v15"></a>

## V15 — 음소거·차단·신고

- 최신 실행: [Parity 5](FE_MEDIUM_PARITY_05_RESULT.md). 메뉴·확인/취소·신고 선택/실패/재시도/초안 수명을 검증했다. 원본에서 미확인한 차단 효과·실제 신고 효력을 완료로 판정하지 않는다. 아래 판정은 수정 전/당시 기록이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Mute/Block/Report·해제·차단 대상 접근 제한·신고 실패/중복 보호. 한계: 앱 메모리 정책만 적용; 원본 차단 캡처의 글 잔존과 구현 접근 제한 차이, 실제 신고 접수/제재 없음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v15).

- 전체 대상: [S093](MEDIUM_PARITY/REQUIREMENTS_04.md#s093), [S127](MEDIUM_PARITY/REQUIREMENTS_06.md#s127), [S143](MEDIUM_PARITY/REQUIREMENTS_06.md#s143), [S152](MEDIUM_PARITY/REQUIREMENTS_07.md#s152), [S161](MEDIUM_PARITY/REQUIREMENTS_07.md#s161), [S170](MEDIUM_PARITY/REQUIREMENTS_07.md#s170), [S199](MEDIUM_PARITY/REQUIREMENTS_08.md#s199)

- FE 조사 경로: [ModerationDialogs.tsx](<../FE/src/features/moderation/ModerationDialogs.tsx>), [articleModeration.ts](<../FE/src/features/moderation/articleModeration.ts>)

- 개별 완료 조건: 메뉴 순서·파랑/빨강·Cancel, 성공 토스트, 신고 radio와 Also block checkbox, 사유 전후 Report 상태를 비교한다. 차단 후 원본 카드 잔존과 자체 접근 제한의 충돌을 기록한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v16"></a>

## V16 — 읽기 설정

- 최신 실행: [Parity 4](FE_MEDIUM_PARITY_04_RESULT.md)에서 S001/S063/S119/S125/S168/S198과 일반/발행/정책 소비를 대조하고 큰 글자의 하위 메뉴 위치를 보완했다. 원본 서체·세부 간격·실제 OS/native 검증은 잔여다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 앱 테마와 별도 reader 테마·80~200%·서체 선택·타인 강조 설정. 한계: 선택 옵션/80~200 경계는 자체 정책, 원본 실제 서체 파일 0개. 기사 확대와 OS 확대 구분. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v16).

- 전체 대상: [S001](MEDIUM_PARITY/REQUIREMENTS_01.md#s001), [S063](MEDIUM_PARITY/REQUIREMENTS_03.md#s063), [S119](MEDIUM_PARITY/REQUIREMENTS_05.md#s119), [S125](MEDIUM_PARITY/REQUIREMENTS_05.md#s125), [S168](MEDIUM_PARITY/REQUIREMENTS_07.md#s168), [S198](MEDIUM_PARITY/REQUIREMENTS_08.md#s198)

- FE 조사 경로: [ArticleDisplayPopover.tsx](<../FE/src/features/settings/ArticleDisplayPopover.tsx>), [useReaderTypography.ts](<../FE/src/features/settings/useReaderTypography.ts>)

- 개별 완료 조건: 100→120과 배경 제목 줄바꿈, Font family 행, Appearance 하위 선택, 타인 Highlight on/off와 어두운 팝오버를 비교한다. 본인 저장 강조 삭제와 분리한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v17"></a>

## V17 — 본문 선택·하이라이트

- **Parity11 최신:** [직접2화면·3T·4U·18R 판정](FE_MEDIUM_PARITY_11_RESULT.md#requirements). S012 색상 구분 관찰을 R-S012-V로 추가했다. 기능 보완/자동 검증은 수행했으나 실제 렌더·OS 핸들 미검증과 D09 구현 잔여로 전체 동일성 미완료.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 본문 내 선택 손잡이·Copy/Highlight/Respond/Share·바깥 터치 해제·발행 글 강조. 한계: 다중 문단은 별도 picker; 읽기 사진/구분선 경계는 미지원. Android 기본 선택 메뉴 제거 보류; 정확 앵커 동일성 미확인. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v17).

- 전체 대상: [S012](MEDIUM_PARITY/REQUIREMENTS_01.md#s012), [S122](MEDIUM_PARITY/REQUIREMENTS_05.md#s122)

- FE 조사 경로: [PassageReader.tsx](<../FE/src/features/highlights/PassageReader.tsx>), [NativePassagePicker.tsx](<../FE/src/features/highlights/NativePassagePicker.tsx>)

- 개별 완료 조건: 원본 본문 위 시작/끝 핸들과 선택 영역·플로팅 Highlight/Respond/Share/더보기, 메뉴 종료 후 강조 잔존을 확인한다. 별도 선택 화면은 동일 조작 완료가 아니다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v18"></a>

## V18 — 오디오 플레이어
- **Parity12 최신:** [근거·검증·잔여](FE_MEDIUM_PARITY_12_RESULT.md#changes). 빠른 상대 이동/play 입력 손실과 compact/Safe Area를 보완했다. 준비·미니/확장·시계·권한/계정/이탈 회귀는 통과, 자산/시각·실제 웹/기기는 잔여다.


- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 일반·정책·발행 글의 무음 Listen·미니/확장·seek·일시정지·닫기. 한계: silent-mock; 실제 TTS/음원·백그라운드/오프라인 재생 없음, 이전/다음 큐 버튼 비활성. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v18).

- 전체 대상: [S050](MEDIUM_PARITY/REQUIREMENTS_02.md#s050), [S055](MEDIUM_PARITY/REQUIREMENTS_03.md#s055), [S128](MEDIUM_PARITY/REQUIREMENTS_06.md#s128), [S141](MEDIUM_PARITY/REQUIREMENTS_06.md#s141), [S160](MEDIUM_PARITY/REQUIREMENTS_07.md#s160), [S192](MEDIUM_PARITY/REQUIREMENTS_08.md#s192)

- FE 조사 경로: [ListeningPlayer.tsx](<../FE/src/features/listening/ListeningPlayer.tsx>)

- 개별 완료 조건: 준비 중 두 spinner, mini/expanded 동일 기사, 커버·배경·시간·진행선·10초/30초·희미한 이전/다음·닫기·Speechify 표시를 비교한다. 무음 timer는 실제 재생과 구분한다. Q12에서 미니/확장 플레이어의 모의 안내가 원본 배치에 미치는 영향을 판정한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v19"></a>

## V19 — 오디오 속도·음성
- **Parity12 최신:** [근거·검증·잔여](FE_MEDIUM_PARITY_12_RESULT.md#comparison). 연속 배속 증가를 수정하고 Emma→Hans/Done·취소·재진입·늦은 옵션을 검증했다.270/287초는 독립 합성 입력이며 일반280 기본값 유지. WPM 공식/실음성은 미확인·제외로 분리한다.


- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 속도·WPM·음성 목록/검색·임시 선택·Done/취소, 기사 이동·추천 줄이기·음소거 확인·신고창 연결. 한계: 속도/음성 선택은 무음 mock 메타데이터; 기사 이동·추천·음소거·신고는 별도 로컬/모의 기능. 실제 발화/번역·AirPlay·재생 큐 미지원, WPM 산식은 자체 비교값. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v19).

- 전체 대상: [S003](MEDIUM_PARITY/REQUIREMENTS_01.md#s003), [S016](MEDIUM_PARITY/REQUIREMENTS_01.md#s016), [S046](MEDIUM_PARITY/REQUIREMENTS_02.md#s046), [S088](MEDIUM_PARITY/REQUIREMENTS_04.md#s088), [S131](MEDIUM_PARITY/REQUIREMENTS_06.md#s131), [S154](MEDIUM_PARITY/REQUIREMENTS_07.md#s154)

- FE 조사 경로: [ListeningSpeedPanel.tsx](<../FE/src/features/listening/ListeningSpeedPanel.tsx>), [ListeningVoicePanel.tsx](<../FE/src/features/listening/ListeningVoicePanel.tsx>)

- 개별 완료 조건: 세로 slider·1x/200 WPM·2.5x/490 WPM·145% 문구, voice 언어 section/국기/성별/나라/선택색, Emma→Hans와 Done, 더보기6행을 비교한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v20"></a>

## V20 — 응답·답글

- **커밋 전 재검토:** 소유자에게 숨겨진 상위 스레드의 차단까지 답글 확정 권한에 반영했다. 비소유자의 기존 가시성/허용 범위를 보존했다. [새 검사·한계](FE_MEDIUM_PARITY_10_RESULT.md#pre-commit-review).

- **최신 Parity10:** 시간/배지/스레드·포커스·편집/삭제 경합·부모 권한 보완. 추가4답글/원본 정책·실제 렌더는 잔여. [현재 결과](FE_MEDIUM_PARITY_10_RESULT.md). 아래 최초 조사/이전 잔여 기록과 구분하며 전체 동일성 완료가 아니다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 응답/인용·답글·수정/삭제·정렬·숨김/닫힘·수명/권한 보호. 한계: source 메모리 저장·자체 깊이/정렬/집계; 실제 타 사용자 조회·서버 소유권 검증·알림 없음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v20).

- 전체 대상: [S009](MEDIUM_PARITY/REQUIREMENTS_01.md#s009), [S010](MEDIUM_PARITY/REQUIREMENTS_01.md#s010), [S019](MEDIUM_PARITY/REQUIREMENTS_01.md#s019), [S032](MEDIUM_PARITY/REQUIREMENTS_02.md#s032), [S062](MEDIUM_PARITY/REQUIREMENTS_03.md#s062), [S071](MEDIUM_PARITY/REQUIREMENTS_03.md#s071), [S072](MEDIUM_PARITY/REQUIREMENTS_03.md#s072), [S092](MEDIUM_PARITY/REQUIREMENTS_04.md#s092), [S097](MEDIUM_PARITY/REQUIREMENTS_04.md#s097), [S100](MEDIUM_PARITY/REQUIREMENTS_04.md#s100), [S111](MEDIUM_PARITY/REQUIREMENTS_05.md#s111), [S112](MEDIUM_PARITY/REQUIREMENTS_05.md#s112), [S124](MEDIUM_PARITY/REQUIREMENTS_05.md#s124), [S142](MEDIUM_PARITY/REQUIREMENTS_06.md#s142), [S158](MEDIUM_PARITY/REQUIREMENTS_07.md#s158), [S181](MEDIUM_PARITY/REQUIREMENTS_08.md#s181), [S197](MEDIUM_PARITY/REQUIREMENTS_08.md#s197)

- FE 조사 경로: [ResponsesPanel.tsx](<../FE/src/features/responses/ResponsesPanel.tsx>), [responseRows.ts](<../FE/src/features/responses/responseRows.ts>), [ResponseManagement.tsx](<../FE/src/features/responses/ResponseManagement.tsx>)

- 개별 완료 조건: 들여쓰기·세로선·부모 강조, Hide replies/Read more/See more replies, 빈/채운 전송, YOU·edited·Cancel, 정렬·수정·삭제 토스트·인용을 각각 비교한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v21"></a>

## V21 — 정책 기사

- **2026-11-24 잔여 판정:** 원본 로고/아바타 crop과 개발 비교272를 보완. 일반 모드0/작성 후1과 비교 모드272/273은 별도 계약이다. 서체·정확 간격·전문/U/native는 남는다. [현재 결과](FE_MEDIUM_PARITY_01_08_REVIEW.md).

- **Parity 3 현재 판정:** [S008 구조·도구·F34 연결과 전후 캡처](FE_MEDIUM_PARITY_03_RESULT.md)를 확보했다. 로고/아바타 M 대체, 원본 서체/정확 간격/아이콘·수치 크기, 272→실제 mock 0/1 차이가 남아 전체 완료가 아니다. 잔여는 묶음3 소유로 유지하고 최종22에서 재대조한다. 아래 원본 수용 조건은 유지한다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 응답→정책 기사·작성자/반응/Listen/공유·원래 화면 복귀. 한계: 보관 발췌·원본 강조 표시·공식 링크만 제공. 전문·현재 정책·실제 집계 미확인; PolicyArticle의 정적 Text에는 개인 구절 선택/Highlight 저장 경로가 없음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v21).

- 전체 대상: [S008](MEDIUM_PARITY/REQUIREMENTS_01.md#s008)

- FE 조사 경로: [ResponsesPanel.tsx](<../FE/src/features/responses/ResponsesPanel.tsx>), [ResponsePolicyLink.tsx](<../FE/src/features/responses/ResponsePolicyLink.tsx>)

- 개별 완료 조건: S008에서 보이는 정책 기사 헤더·작성자·Follow·본문 강조·세 번째 문단 시작·상하단 도구를 개별 재현한다. 정책 전문의 미확인 영역과 보이는 요소의 누락을 혼동하지 않는다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v22"></a>

## V22 — 기사 저장

- 최신 실행: [Parity 7](FE_MEDIUM_PARITY_07_RESULT.md). 배정 소비자/연결 보완, 자체 정책·현재 검사·원본 차이/U/native는 결과 문서로 분리한다. 아래 판정은 수정 전 이력이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Save to 복수 목록 선택·Done 확정·새 목록·취소/실패 복구. 한계: 사용자 결정대로 목록 사이 구분선만 제거, 헤더/Create new list 구분선 유지; 실제 서버 저장 없음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v22).

- 전체 대상: [S036](MEDIUM_PARITY/REQUIREMENTS_02.md#s036), [S172](MEDIUM_PARITY/REQUIREMENTS_07.md#s172)

- FE 조사 경로: [ArticleBookmarkControl.tsx](<../FE/src/features/bookmarks/ArticleBookmarkControl.tsx>), [SaveToListSheet.tsx](<../FE/src/features/bookmarks/SaveToListSheet.tsx>)

- 개별 완료 조건: Save to, Reading list 체크/잠금, Create new list, Done, 복귀한 채운 북마크를 비교한다. 체크와 확정 시점을 자체 계약으로 명시한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v23"></a>

## V23 — 공유

- 최신 실행: [Parity13](FE_MEDIUM_PARITY_13_RESULT.md). 공유 연결·권한·web 복사와 현재 검사/실제 웹 부분 비교 수행. 원본 자산·6 U·OS/실제 파일 저장 잔여는13/Q02/Q03 및 Q07/21 소유로 유지한다. 아래 기존 조건 정의는 이력이며 동일성 완료 판정이 아니다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 실제 Clipboard·OS Share 호출·카드 PNG capture·사진 보관함 저장 adapter. 한계: OS 복귀 returned는 전달 완료 증거가 아님. 공유 URL은 kostolany.invalid 모의 주소이며 Friend 링크도 실제 발급하지 않음. 파일 이미지 저장과 목록 메모리 다운로드는 다름. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v23).

- 전체 대상: [S028](MEDIUM_PARITY/REQUIREMENTS_02.md#s028), [S051](MEDIUM_PARITY/REQUIREMENTS_03.md#s051), [S073](MEDIUM_PARITY/REQUIREMENTS_03.md#s073), [S163](MEDIUM_PARITY/REQUIREMENTS_07.md#s163)

- FE 조사 경로: [ShareSheet.tsx](<../FE/src/features/sharing/ShareSheet.tsx>), [ShareCard.tsx](<../FE/src/features/sharing/ShareCard.tsx>)

- 개별 완료 조건: blur 배경·카드 테두리·회전 주소·페이지 점·행동 가로 이동, Copy link·Friend Link·Share via·Save image와 각 성공 토스트를 비교한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v24"></a>

## V24 — Library·목록 카드

- 최신 실행: [Parity 7](FE_MEDIUM_PARITY_07_RESULT.md). 배정 소비자/연결 보완, 자체 정책·현재 검사·원본 차이/U/native는 결과 문서로 분리한다. 아래 판정은 수정 전 이력이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Your/Saved lists·Digest·Highlighted·Reading history·빈/저장/다크 카드. 한계: 목록/강조/다운로드는 메모리 상태; 원본 계정·집계·콘텐츠 snapshot과 현재 사용자 데이터는 다름. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v24).

- 전체 대상: [S039](MEDIUM_PARITY/REQUIREMENTS_02.md#s039), [S058](MEDIUM_PARITY/REQUIREMENTS_03.md#s058), [S066](MEDIUM_PARITY/REQUIREMENTS_03.md#s066), [S085](MEDIUM_PARITY/REQUIREMENTS_04.md#s085), [S095](MEDIUM_PARITY/REQUIREMENTS_04.md#s095), [S108](MEDIUM_PARITY/REQUIREMENTS_05.md#s108), [S145](MEDIUM_PARITY/REQUIREMENTS_06.md#s145)

- FE 조사 경로: [LibraryScreen.tsx](<../FE/src/features/bookmarks/LibraryScreen.tsx>), [HighlightList.tsx](<../FE/src/features/highlights/HighlightList.tsx>)

- 개별 완료 조건: 가로5탭, 초기 배너/닫기·Digest New, New list, 빈/3개/4개 카드 썸네일/잠금/다운로드/메뉴, Highlighted 구절·작성자·원문 링크를 비교한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v25"></a>

## V25 — 내 목록·편집

- 최신 실행: [Parity 7](FE_MEDIUM_PARITY_07_RESULT.md). 배정 소비자/연결 보완, 자체 정책·현재 검사·원본 차이/U/native는 결과 문서로 분리한다. 아래 판정은 수정 전 이력이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 목록 생성/편집/메모·드래그/접근성 순서 이동·취소/Done·비공개·삭제·Remove/Undo. 한계: 자체 소유권/충돌/시간 정책; 기본 Reading list 삭제 제한. 실제 공유/다른 기기 정합성 미연결. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v25).

- 전체 대상: [S002](MEDIUM_PARITY/REQUIREMENTS_01.md#s002), [S011](MEDIUM_PARITY/REQUIREMENTS_01.md#s011), [S056](MEDIUM_PARITY/REQUIREMENTS_03.md#s056), [S076](MEDIUM_PARITY/REQUIREMENTS_04.md#s076), [S077](MEDIUM_PARITY/REQUIREMENTS_04.md#s077), [S078](MEDIUM_PARITY/REQUIREMENTS_04.md#s078), [S081](MEDIUM_PARITY/REQUIREMENTS_04.md#s081), [S101](MEDIUM_PARITY/REQUIREMENTS_05.md#s101), [S105](MEDIUM_PARITY/REQUIREMENTS_05.md#s105), [S106](MEDIUM_PARITY/REQUIREMENTS_05.md#s106), [S109](MEDIUM_PARITY/REQUIREMENTS_05.md#s109), [S114](MEDIUM_PARITY/REQUIREMENTS_05.md#s114), [S121](MEDIUM_PARITY/REQUIREMENTS_05.md#s121), [S155](MEDIUM_PARITY/REQUIREMENTS_07.md#s155), [S157](MEDIUM_PARITY/REQUIREMENTS_07.md#s157), [S177](MEDIUM_PARITY/REQUIREMENTS_08.md#s177), [S191](MEDIUM_PARITY/REQUIREMENTS_08.md#s191), [S195](MEDIUM_PARITY/REQUIREMENTS_08.md#s195), [S200](MEDIUM_PARITY/REQUIREMENTS_08.md#s200)

- FE 조사 경로: [ReadingListScreen.tsx](<../FE/src/features/bookmarks/ReadingListScreen.tsx>), [ListActions.tsx](<../FE/src/features/bookmarks/ListActions.tsx>), [ListEditorSheet.tsx](<../FE/src/features/bookmarks/ListEditorSheet.tsx>), [ReorderListEditor.tsx](<../FE/src/features/bookmarks/ReorderListEditor.tsx>), [ListNoteSheet.tsx](<../FE/src/features/bookmarks/ListNoteSheet.tsx>), [ListStoryCard.tsx](<../FE/src/features/bookmarks/ListStoryCard.tsx>), [listTypes.ts](<../FE/src/features/bookmarks/listTypes.ts>), [createUserListStore.ts](<../FE/src/features/bookmarks/createUserListStore.ts>)

- 개별 완료 조건: 생성60/280·optional, 빈 목록 CTA, Add note/메뉴/메모, 제목만4행 inline reorder와 Cancel/Done, 비공개 경고/공유 잔존, 삭제 영향 문구, Remove와Undo를 개별 확인한다. S106의14 seconds ago와 S011/S077의 상대 시간·4 stories 조합을 D13으로, S077 기사 별표를 D11로 연결한다. 빈 상세의 시간 표시를 Library 카드의 No stories와 혼동하지 않는다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v26"></a>

## V26 — 다운로드

- 최신 Parity 8: [일반/발행 혼합 사본·version/권한·진행/완료 표시 및 실제 검사](FE_MEDIUM_PARITY_08_RESULT.md). 기능/mock 구현·두 검토/웹·타입/lint·전체302 suites/1578 tests·export 통과. 메모리 사본만 지원하며 원본 시각/U·native 대기는 유지한다. 아래는 기존 감사 이력이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 일반+발행 문서/사진의 메모리 사본·진행/완료/취소/실패·철회·제거. 한계: 파일 Downloads 저장·디스크 영속화·실제 네트워크 단절 보장 없음. 앱 재시작 보존도 미지원. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v26).

- 전체 대상: [S089](MEDIUM_PARITY/REQUIREMENTS_04.md#s089), [S165](MEDIUM_PARITY/REQUIREMENTS_07.md#s165)

- FE 조사 경로: [DownloadControl.tsx](<../FE/src/features/downloads/DownloadControl.tsx>)

- 개별 완료 조건: 목록 시작 아이콘→정지 사각형→목록/각 기사 채운 아이콘을 확인한다. 메모리 사본과 실제 비행기 모드/재시작 캐시를 구분한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v27"></a>

## V27 — Digest

- **2026-11-24 잔여 판정:** S116 커버/아바타와 S132 전용 crop, 개발 비교17을 보완. 반올림 집계·원본 과거 호/주기 정책·서체/native는 남는다. [현재 결과](FE_MEDIUM_PARITY_01_08_REVIEW.md).

- 최신 실행: [Parity 6](FE_MEDIUM_PARITY_06_RESULT.md). June12/June8 기사 구성·최근10발행분·임시 선택/Done·취소·이탈/계정 수명·관련 행동을 보완했다. S116 사진/아바타, 반응 수·서체·OS 영역 차이는 남아 전체 시각 동일성은 미완료다. 아래 근거·판정은 수정 전 이력이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 최근 10호 날짜 초안/Done·기사/작성자/반응·설정 이동·Mute 필터. 한계: fixture 호/날짜·자체 필터 정책; 실제 배포/이메일 Digest 생성·전송 없음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v27).

- 전체 대상: [S096](MEDIUM_PARITY/REQUIREMENTS_04.md#s096), [S116](MEDIUM_PARITY/REQUIREMENTS_05.md#s116), [S132](MEDIUM_PARITY/REQUIREMENTS_06.md#s132), [S193](MEDIUM_PARITY/REQUIREMENTS_08.md#s193)

- FE 조사 경로: [DigestPanel.tsx](<../FE/src/features/digest/DigestPanel.tsx>), [NotificationSettingsScreen.tsx](<../FE/src/features/notifications/NotificationSettingsScreen.tsx>), [LibraryScreen.tsx](<../FE/src/features/bookmarks/LibraryScreen.tsx>), [IdentityLink.tsx](<../FE/src/features/community/IdentityLink.tsx>), [ClapControl.tsx](<../FE/src/features/reactions/ClapControl.tsx>), [ResponseButton.tsx](<../FE/src/features/responses/ResponseButton.tsx>)

- 개별 완료 조건: June12→June8의 임시 radio/Done·확정 날짜·바뀐 기사, last10 안내와 제목/카드 반응/저장을 비교한다. 날짜10일과 발행10개를 구분한다. S116/S132의 작성자·기사 열기·박수·응답·New list·설정은 각각의 담당 계약으로 연결하고, 회원용 글 별표는 D11을 적용한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v28"></a>

## V28 — Digest·Push 설정

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Push/Email/Digest 선호·옵션 저장/복원·OS 알림 권한 adapter. 한계: OS 권한과 원격 토큰 등록/푸시 전송은 별개; 실제 메일/Push 미연결, 원본 잘린 하단 항목 미확인. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v28).

- 전체 대상: [S040](MEDIUM_PARITY/REQUIREMENTS_02.md#s040), [S162](MEDIUM_PARITY/REQUIREMENTS_07.md#s162), [S186](MEDIUM_PARITY/REQUIREMENTS_08.md#s186)

- FE 조사 경로: [NotificationSettingsScreen.tsx](<../FE/src/features/notifications/NotificationSettingsScreen.tsx>)

- 개별 완료 조건: Daily/Push On/Email On의 선택·chevron·외부 화살표를 구분한다. 여섯 토글과 다섯 Tailored 행, Top story/Editors만Off를 비교한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v29"></a>

## V29 — 인증·로그아웃

- Parity14: [실행 결과](FE_MEDIUM_PARITY_14_RESULT.md#screens). mock 기능 보완·실제 웹 부분 검증. 원본 자산/정확 시각/native 및 U 미확인 잔여 유지; 기존 상태 문장은 이력.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 소셜 모의 로그인 A/B·이메일/코드·오류/재전송·로그아웃/취소/계정 격리. 한계: 실제 OAuth·메일 발송/소유권 확인·Supabase 세션·프로세스 재시작 복원 없음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v29).

- 전체 대상: [S013](MEDIUM_PARITY/REQUIREMENTS_01.md#s013), [S024](MEDIUM_PARITY/REQUIREMENTS_01.md#s024), [S034](MEDIUM_PARITY/REQUIREMENTS_02.md#s034), [S054](MEDIUM_PARITY/REQUIREMENTS_03.md#s054), [S064](MEDIUM_PARITY/REQUIREMENTS_03.md#s064), [S117](MEDIUM_PARITY/REQUIREMENTS_05.md#s117), [S134](MEDIUM_PARITY/REQUIREMENTS_06.md#s134), [S166](MEDIUM_PARITY/REQUIREMENTS_07.md#s166), [S171](MEDIUM_PARITY/REQUIREMENTS_07.md#s171), [S182](MEDIUM_PARITY/REQUIREMENTS_08.md#s182)

- FE 조사 경로: [AuthDialogs.tsx](<../FE/src/features/auth/AuthDialogs.tsx>), [EmailLogin.tsx](<../FE/src/features/auth/EmailLogin.tsx>), [createEmailAttempt.ts](<../FE/src/features/auth/createEmailAttempt.ts>)

- 개별 완료 조건: 가입4/로그인5 제공자, 이메일/이름/약관/뒤로·6칸 코드와Validate·Resend·닫기, Sign out Cancel/Confirm→intro를 비교한다. 빈 폼의 녹색 버튼과 실제 입력 검증은 별개다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v30"></a>

## V30 — 온보딩·시작

- Parity14: [실행 결과](FE_MEDIUM_PARITY_14_RESULT.md#screens). mock 기능 보완·실제 웹 부분 검증. 원본 자산/정확 시각/native 및 U 미확인 잔여 유지; 기존 상태 문장은 이력.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 시작 자산/StartupBoundary·가입·관심사 최소 3개·추천 Follow·Skip/OS 권한·온보딩 재개. 한계: 시작은 대체 워드마크, 온보딩 저장은 mock; 캡처를 신규 가입 전용으로 단정하지 않음. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v30).

- 전체 대상: [S006](MEDIUM_PARITY/REQUIREMENTS_01.md#s006), [S035](MEDIUM_PARITY/REQUIREMENTS_02.md#s035), [S041](MEDIUM_PARITY/REQUIREMENTS_02.md#s041), [S043](MEDIUM_PARITY/REQUIREMENTS_02.md#s043), [S067](MEDIUM_PARITY/REQUIREMENTS_03.md#s067), [S184](MEDIUM_PARITY/REQUIREMENTS_08.md#s184)

- FE 조사 경로: [OnboardingScreen.tsx](<../FE/src/features/onboarding/OnboardingScreen.tsx>), [createOnboardingSession.ts](<../FE/src/features/onboarding/createOnboardingSession.ts>)

- 개별 완료 조건: 브랜드 시작, 새 경험 소개, 최소3개 안내와 관찰5개 선택, Follow/Finish, Enable/Skip와 다음 목적지를 확인한다. 모든 계정에 동일 순서를 강제하지 않는다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v31"></a>

## V31 — 멤버십

- 판정: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. Member/Friend·월/연 선택·모의 확정/실패·혜택 자격·Welcome. 한계: 실제 스토어 구매/영수증/복원/갱신/해지 없음. 사용자 20번은 기간 선택/닫기이며 구매 Select 성공 증거가 아님. [개별 근거](FE_MEDIUM_PARITY_22_RESULT.md#v31).

- 과거 묶음19 상태: mock 확정/수명/포커스 보완·자동 검사/실제 웹 부분 비교, 당시 원본/native 잔여. [결과](FE_MEDIUM_PARITY_19_RESULT.md). 현재 판정은 위 Parity22를 따른다.
- 이전 상태: 개별 원본 조건 정의 완료 / 현재 동일성 완료 아님. 주 담당 Goal 48, 공통 Goal23/50/51/53.

- 전체 대상: [S059](MEDIUM_PARITY/REQUIREMENTS_03.md#s059), [S084](MEDIUM_PARITY/REQUIREMENTS_04.md#s084), [S129](MEDIUM_PARITY/REQUIREMENTS_06.md#s129), [S133](MEDIUM_PARITY/REQUIREMENTS_06.md#s133), [S159](MEDIUM_PARITY/REQUIREMENTS_07.md#s159)

- FE 조사 경로: [MembershipSheet.tsx](<../FE/src/features/membership/MembershipSheet.tsx>)

- 개별 완료 조건: 월/년 선택, SGD 가격·Save up to $39·혜택·Friend 카드, loading 덮개, 성공 팝업 OK와Start reading을 비교한다. 실제 구매 완료로 표시하지 않는다. Q12에서 모의 결제 안내의 노출·배치 차이를 함께 판정한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v32"></a>

## V32 — 내 프로필·편집

- **Parity15 현재 판정:** [결과·검증·잔여](FE_MEDIUM_PARITY_15_RESULT.md). 이전 Save 성공이 새 사진/Pronouns 편집을 닫는 결함을 수정했다. 프로필/사진/부모 초안·계정·연결 회귀와 웹 부분 대조를 수행했으며 원본 fixture/시각·OS picker 대기는 유지. 아래 최초 조사 문장은 당시 코드의 이력이다.

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 프로필 이름/bio·사진 기기 선택·대명사 최대 4개·부모 Save/Cancel·Stories/Lists/About. 한계: 사진은 로컬 URI/수명 관리, 업로드·서버 프로필 영속 저장 없음. 원본 OS 앨범과 Android picker 모습은 다름. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v32).

- 전체 대상: [S005](MEDIUM_PARITY/REQUIREMENTS_01.md#s005), [S020](MEDIUM_PARITY/REQUIREMENTS_01.md#s020), [S027](MEDIUM_PARITY/REQUIREMENTS_02.md#s027), [S047](MEDIUM_PARITY/REQUIREMENTS_02.md#s047), [S074](MEDIUM_PARITY/REQUIREMENTS_03.md#s074), [S080](MEDIUM_PARITY/REQUIREMENTS_04.md#s080), [S082](MEDIUM_PARITY/REQUIREMENTS_04.md#s082), [S094](MEDIUM_PARITY/REQUIREMENTS_04.md#s094), [S113](MEDIUM_PARITY/REQUIREMENTS_05.md#s113), [S120](MEDIUM_PARITY/REQUIREMENTS_05.md#s120), [S123](MEDIUM_PARITY/REQUIREMENTS_05.md#s123), [S136](MEDIUM_PARITY/REQUIREMENTS_06.md#s136), [S138](MEDIUM_PARITY/REQUIREMENTS_06.md#s138), [S144](MEDIUM_PARITY/REQUIREMENTS_06.md#s144), [S156](MEDIUM_PARITY/REQUIREMENTS_07.md#s156), [S167](MEDIUM_PARITY/REQUIREMENTS_07.md#s167), [S169](MEDIUM_PARITY/REQUIREMENTS_07.md#s169), [S178](MEDIUM_PARITY/REQUIREMENTS_08.md#s178)

- FE 조사 경로: [ProfileScreen.tsx](<../FE/src/features/profile/ProfileScreen.tsx>), [ProfileEditorSheet.tsx](<../FE/src/features/profile/ProfileEditorSheet.tsx>), [PronounsEditor.tsx](<../FE/src/features/profile/PronounsEditor.tsx>), [useProfilePhotoSelection.ts](<../FE/src/features/profile/useProfilePhotoSelection.ts>), [ProfileStories.tsx](<../FE/src/features/profile/ProfileStories.tsx>), [WrittenStoryCardReactions.tsx](<../FE/src/features/editor/WrittenStoryCardReactions.tsx>), [WrittenStoryActions.tsx](<../FE/src/features/editor/WrittenStoryActions.tsx>)

- 개별 완료 조건: Stories/Lists/About·Public·빈 CTA·편집/통계, 사진 미리보기·부모Save/Cancel, name50/bio160·pronouns0/4→2/4·Done, desktop About 안내를 각각 비교한다. S169의 반응 있는 카드와 S178의 발행 직후 카드는 별도 상태로 검증한다. 박수/응답/저장·관계 수·작성·설정의 연결, D12의 경과 시간, Q12의 자체 추가 UI를 함께 확인한다. OS picker는 실제 어댑터 검증으로 분리한다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v33"></a>

## V33 — 설정·앱 아이콘

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 설정 목적지·외부 링크·앱 테마·아이콘 선택과 native adapter. 한계: 계정/Facebook은 mock; 앱 아이콘 어댑터는 모듈 가용성에 따름. 현재 아이콘 모양 확정으로 수정 대상 아님. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v33).

- 전체 대상: [S075](MEDIUM_PARITY/REQUIREMENTS_03.md#s075), [S110](MEDIUM_PARITY/REQUIREMENTS_05.md#s110), [S149](MEDIUM_PARITY/REQUIREMENTS_06.md#s149), [S173](MEDIUM_PARITY/REQUIREMENTS_07.md#s173)

- FE 조사 경로: [SettingsScreen.tsx](<../FE/src/features/settings/SettingsScreen.tsx>), [SettingsExtrasScreen.tsx](<../FE/src/features/settings/SettingsExtrasScreen.tsx>), [AppIconScreen.tsx](<../FE/src/features/app-icon/AppIconScreen.tsx>)

- 개별 완료 조건: 모든 행과 섹션·외부 화살표·Facebook 안내·버전·Appearance 선택, 2열 아이콘8종·Wordmark Black선택·Friend잠금·하단잘림을 비교한다. 자체 K 자산을 원본과 동일로 세지 않는다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.

<a id="v34"></a>

## V34 — 글 통계

- 상태: **Parity22 현재 판정.** 현 구현/근거 연결·Android 사용자 수용. 월간/일자 그래프·Lifetime·Latest/Views/Reads·빈/미집계·글 이동. 한계: 통계 fixture/자체 UTC 정책; 실제 이벤트 수집·분석/정산 없음, 과거 11/2와 현재 0/미집계 차이 유지. [코드/기존 검사/차이](FE_MEDIUM_PARITY_22_RESULT.md#v34).

- 전체 대상: [S150](MEDIUM_PARITY/REQUIREMENTS_06.md#s150), [S153](MEDIUM_PARITY/REQUIREMENTS_07.md#s153), [S188](MEDIUM_PARITY/REQUIREMENTS_08.md#s188)

- FE 조사 경로: [StoryStatsScreen.tsx](<../FE/src/features/story-stats/StoryStatsScreen.tsx>)

- 개별 완료 조건: Monthly 기간UTC/Updated daily, 11/2·그래프 축/범례/색/면·날짜선·점, Lifetime Latest/글0/0을 독립 비교 fixture로 확인한다. 원본 집계 모순을 운영 계산식으로 만들지 않는다. Lifetime 자체의 시작일–Today·Updated daily와 글의23 hours ago도 별도로 비교한다. 현재 코드에 이 분기가 있다는 사실을 새 실행 통과로 표시하지 않는다.

- 실행 범위: 위 화면의 모든 R-ID와 FLOWS.md의 해당 T-ID를 대조하고 필요한 UI/상태/연결을 보정한다. 표면의 색/크기만 맞추고 원본 메뉴·입력·선택·복귀를 남기지 않는다.

- 검증: Q01 조건의 원본/현재 비교와 관찰된 전후 상태 확인. 원본에 없는 동작은 U 항목 판정 후 검증한다. 과거 Goal53의 부분 대조를 이번 보정 완료 증거로 사용하지 않는다.
