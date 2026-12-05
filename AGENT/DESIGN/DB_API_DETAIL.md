# DB·API 영역별 상세 설계

**6사안 보완 — 2026-12-05:** 현재 통합 저장 구조는 **73개(기존 70 + 내부 복구 3)**, HTTP 115개·요구 80개다. AUD03·ANA06/07과 기존 6개 열을 보완했다. 원래 9행·6사안은 실제 구성/공개 근거/실행 잔여가 있어 조건부를 유지한다. [결정·대안·영향](DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)과 [검토 기록](../../TODO/DB_API_STAGE5_REVIEW.md#six-conditions-20261205)을 따른다. 아래 이전 70개/검사 집계는 당시 이력이며 신규 설치 DDL은 000→010→020→030 순서다.

**서비스5 전체 재검토 — 2026-12-05, b22653b 기준:** [최신 결과](../../TODO/DB_API_STAGE5_REVIEW.md)와 [영역별 판정](../../TODO/DB_API_DETAIL_CHECKLIST.md#stage5-full-review-20261205). 발견한 문서/통합 계약 오류를 보완하고 재검사했다. 작성135·문서 계약 검토126·조건부9행/6사안을 유지하며 실제 DB/공급자/기기 실행 완료와 구분한다.

**내부 순서6 통합 — 2026-12-05:** [통합 DDL·OpenAPI](DB_API_INTEGRATION.md)에 요구80개·저장70개(컬럼789)·HTTP115개를 연결하고 문서·정적 검사를 수행했다. 기존 조건부9행/6사안과 실제 PostgreSQL·공급자 실행은 미완료다. [통합 검토 기록](../../TODO/DB_API_INTEGRATION_CHECKLIST.md)을 현재 인계로 읽는다. 다음은 통합본의 조건부·실행 잔여 검토이며, 아래 영역별 “다음/미착수” 표현은 해당 작성 시점의 이력이다.

**영역5 현재 진척 — 2026-12-04:** [알림·발송·통계](DB_API_DETAIL/NOTIFICATIONS_STATS.md)의 상세 문서6개·테이블14개(조건부2 포함)·HTTP13개를 작성하고 별도 검토했다. 작성24/24·계약 대조19/24·조건부5행, 품질9/9·규칙23/23(비대상2)이며 실제 실행 검증은 별도다. 현재 유효 저장 후보70개(기본68·조건부2)·조회7개, HTTP115개(조건부 STA003 포함). 작성/검토 판정·잔여는 [영역5 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음은 미확정 영향 정리와 전체 DDL/OpenAPI 통합 준비다. Facebook/P01 제외 및 MM-P01·CA-P03·MM-U01은 유지한다. 실제 연결·발송·제품 변경·전체 설계 완료가 아니다. 아래 영역1~4의 현재/다음/집계는 당시 이력이다.

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

기준일: 2026-12-04 · 영역1~4 당시 대조 HEAD: 3f0524c · 서비스5단계 진행 중. 계정 작성12/계약 대조12(Facebook 분기 제외·비대상), 콘텐츠 작성17/계약 대조16·조건부1. 영역3 작성62/대조62행·적용 규칙23/23(비대상2). 영역4 작성20/20·계약 대조17/20·조건부3, 적용 규칙23/23(비대상2). 실제 DB·공급자 연동 미검증.

이 문서는 전체 상세 설계의 목차다. 기능의 원본은 [요구사항](REQUIREMENTS.md)과 [기능 명세](FUNCTIONAL_SPEC.md), 논리 관계는 [데이터 관계](DATA_MODEL.md), HTTP 작업 목록은 [API 윤곽](API_OUTLINE.md), 공통 원칙과 저장 배치는 [공통 기준](DB_API_FOUNDATION.md)에 둔다. 컬럼·DTO·오류·동시성의 구체 계약은 아래 영역 문서에만 작성한다. 진행·검토·미해결 항목의 원본은 [상세 설계 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md)다.

현재 FE·보관 Medium의 전체 재현 범위이며 멤버십·구독·결제·혜택을 유지한다. 무료화·RSS/AI·새 지원 접수·회원 탈퇴 실행은 추가하지 않는다. Supabase는 프로젝트에 실제 연결되지 않았고 문서 확인은 실제 설정·접속·동작의 검증이 아니다.

<a id="areas"></a>

## 영역과 순서

| 순서 | 영역·문서 | 이번 범위·상태 | 다음 연결 |
| --- | --- | --- | --- |
| 선행 | [공통 기준·전체 테이블](DB_API_FOUNDATION.md) | 기존 작성·문서 대조 완료 | BASE-01~10, 전체 후보·저장 지도·추적 유지 |
| 1 | [계정·프로필·온보딩·설정·인증 연결](DB_API_DETAIL/ACCOUNT.md) | 현재 적용 기능12/12 문서 대조; Facebook 전용 분기·P01은 범위 제외(N/A). 유효5테이블·10 API, 실제 환경 검증 별도 | 사진, 관심사, 수신 기기, 공개 프로필, 혜택 projection |
| 2 | [콘텐츠·카탈로그·사진/파일](DB_API_DETAIL/CONTENT_ASSETS.md) | 19개 테이블·17개 API 작성·대조. 기능17행 중16행 계약 대조 완료,1행 Unsplash 영속 오프라인 공급자 조건부 | [DB 컬럼/제약](DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) · [HTTP/JSON](DB_API_DETAIL/CONTENT_ASSETS/API.md), 현재 파일/명령 수명 T08·event 복구 설계 보완, 공급자/실제 환경 검증 별도 |
| 3 | [목록·소통·탐색·공유](DB_API_DETAIL/LIBRARY_COMMUNITY.md) | 20테이블·61 API + 기기 공유 경계 작성·문서 대조62/62 완료 | [DB](DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md) · [DTO](DB_API_DETAIL/LIBRARY_COMMUNITY/CONTRACTS.md) · [검토](../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress); 영역4 연결 반영 |
| 4 | [결제·구독·혜택·미디어](DB_API_DETAIL/MEMBERSHIP_MEDIA.md) | 11테이블·14 API 작성·대조; 작성20/20·계약 검토17/20·조건부3 | [DB/DTO/API/공급자](DB_API_DETAIL/MEMBERSHIP_MEDIA.md) · [체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress); MM-P01·CA-P03·MM-U01 조건부 |
| 5 | [알림·발송·통계](DB_API_DETAIL/NOTIFICATIONS_STATS.md) | 14테이블·13 API 작성·검토; 작성24/24·계약 대조19/24·조건부5행 | NS-U01~03 정책·NS-P01 공급자 설정·실제 환경은 분리; [체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress) |
| 6 | 전체 DDL·OpenAPI 통합 작성/대조 | 산출물 작성·정적 대조 수행, 조건부·실행 미완료 | [통합본](DB_API_INTEGRATION.md)·[잔여/검증](../../TODO/DB_API_INTEGRATION_CHECKLIST.md). 격리 PostgreSQL 적용·제약·권한·경합 검사는 미실행 |

각 영역에서 DB와 API를 함께 작성하고 즉시 대조한다. 영향이 생기면 이미 검토한 영역을 다시 연다. 위 표의 순서는 서비스 단계 번호가 아니라 **서비스 5단계 내부의 작업 순서**다. 통합 산출물과 미확인 범위를 입력으로 서비스 6단계의 전체 상세 설계 검토에 착수할 수 있다. 착수가 5단계 계약 확정·실행 검증 완료를 뜻하지는 않는다.

<a id="status"></a>

## 단계·완료의 의미

[현재 서비스 10단계](../../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261204)를 기준으로 1 요구사항 → 2 기능 명세 → 3 데이터 관계 → 4 API 윤곽까지 문서 작성·검토를 마쳤고, **5 DB·API 상세 설계 진행 중**이다. 6 전체 상세 설계 검토 → 7 기능별 구현·연동 → 8 전체 통합 검증·수정 반복 → 9 출시 준비·배포·스토어 심사 → 10 운영·유지보수로 이어진다.

기존 [모바일 재현 7단계](../../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#stage-status-20261127)는 다른 분류다. 그 7단계 안에서 요구사항부터 설계를 진행하고 있다. 이전 서비스 9단계 표는 [당시 기록](../../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261203)으로 보존한다.

`작성 완료`는 항목·예시·근거·미확정의 영향이 문서화됐다는 뜻이며 `구현 기준 확정`과 구분한다. 공급자 선택이나 사용자 결정 때문에 계약을 고정할 수 없는 부분은 조건부 초안이다. 문서 검토 통과는 실행 API, 실제 DB 제약, 결제·OAuth, iOS·Android 연결 검증 통과가 아니다. 구현·배포는 이번 범위에 없다.

## 계약 변경 관리

상세에서 기존 기능의 의미를 바꾸지 않고 표현/물리 구조를 구체화한 것은 해당 영역의 기술 선택에 기록한다. 기존 계약의 오류를 발견하면 원본 문서와 해당 체크리스트를 함께 수정하고 영향 항목을 재검토한다. 새 제품 정책은 기존 결정인 것처럼 소급하지 않는다. 전체 DDL/OpenAPI 작성 시 중복 필드 정의는 기계 명세로 옮기고 이 문서군에는 결정·동작·근거와 연결을 유지한다.
