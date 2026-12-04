# Kostolany Project — AGENT

**영역5 현재 진척 — 2026-12-04:** [알림·발송·통계](DESIGN/DB_API_DETAIL/NOTIFICATIONS_STATS.md)의 상세 문서6개·테이블14개(조건부2 포함)·HTTP13개를 작성하고 별도 검토했다. 작성24/24·계약 대조19/24·조건부5행, 품질9/9·규칙23/23(비대상2)이며 실제 실행 검증은 별도다. 현재 유효 저장 후보70개(기본68·조건부2)·조회7개, HTTP115개(조건부 STA003 포함). 작성/검토 판정·잔여는 [영역5 체크리스트](../TODO/DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음은 미확정 영향 정리와 전체 DDL/OpenAPI 통합 준비다. Facebook/P01 제외 및 MM-P01·CA-P03·MM-U01은 유지한다. 실제 연결·발송·제품 변경·전체 설계 완료가 아니다. 아래 영역1~4의 현재/다음/집계는 당시 이력이다.

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**현재 설계 진척 — 2026-12-04:** [목록·소통·탐색·공유](DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md)의 20개 테이블·61개 API와 기기 공유 경계를 작성·검토했다. 기능 체크62/62·공통 품질9/9·적용 규칙23/23(비대상2)이며 실제 실행 검증과 구분한다. [작성·검토 기록](../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)이 최신 판정 원본이다. 계정 P01은 Facebook 제외로 종결했고 남은 계정 메뉴 계약은 재대조했다. 콘텐츠16/17·Unsplash 영속 오프라인 CA-P03 및 실제 연동 검증은 별도 잔여다. 현재 서비스10단계의5 내부 영역3이며 모바일 재현7단계와 구분한다. 다음은 결제·구독·혜택·미디어 상세 설계다. 전체 DB/API·통합 DDL/OpenAPI·실제 연동은 미완료이며 아래 이전 시점의 기록은 당시 이력이다.

<a id="progress-entry"></a>

## 진행 문서 안내 — 2026-12-03

현재 단계와 다음 작업은 [실행 계획](../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#current-progress)을 기준으로 확인한다. 1~6단계와 추가 iOS 안내 검사 순회는 종료됐다. **7단계의 요구사항·[전체 기능 명세](DESIGN/FUNCTIONAL_SPEC.md) 작성/검토에 이어 [데이터 관계 초안](DESIGN/DATA_MODEL.md)을 작성·문서 대조 검토했다. [전체 API 윤곽](DESIGN/API_OUTLINE.md)에 이어 DB·API 상세 설계의 첫 작업인 [공통 기준·전체 테이블 구성](DESIGN/DB_API_FOUNDATION.md)을 작성·대조 검토했다. 다음은 영역별 DB·API 상세 설계이며 전체 상세 설계는 미완료다.** 멤버십·구독·결제·혜택 조건도 재현 대상이다. 문서 검토와 DB/API·실제 연동 완료를 구분하고 세부 검사 결과를 중복 누적하지 않는다.

**진행 방식 — 2026-12-03:** [전체 기능 명세 → 전체 검토 → DB·API 설계·검토 → 기능별 구현·연동 → 전체 통합 검증 → 수정·재검증 → 출시 준비 → 배포·심사·출시 → 운영·개선](../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261203)을 따른다. 누락은 어느 단계에서든 발견될 수 있으므로 [지속 검증 규칙](SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md#continuous-verification)에 따라 관련 요구사항·명세·설계·코드와 검증 근거를 함께 갱신한다. [작성·검토 체크리스트](../TODO/FUNCTIONAL_SPEC_CHECKLIST.md)에 근거를 기록했으며 이 서비스 순서의 번호와 기존 모바일 재현 1~7단계를 구분한다.

**기존 Web 작업:** [당시 결정](PROJECT_SCOPE.md#public-web-20261202)에 따라 루트 `Web/`의 React 홈·콘텐츠·출시 안내·정책/지원을 구현했다. 현재 사이트는 유지하며 실행·운영 경계는 [Web 결과](../TODO/WEB_SUPPORT_01_RESULT.md)를 따른다. 무료 `contents` 전환·AI 추가는 재현 후 별도 작업이며 현재 앱의 멤버십/결제를 제외하는 근거가 아니다.

**현재 제품 결정:** [원복 후 재확정한 FE·Medium 전체 재현](PROJECT_SCOPE.md#reproduction-baseline-20261202)을 따른다. 멤버십·구독·결제·혜택을 포함하며 화면이나 기능을 먼저 변경하지 않는다. 원본 미확인 추가 동작의 [필수 범위 여부](PROJECT_SCOPE.md#optional-scope-20261202)는 구현 상태와 별도로 기록한다.

| 문서 | 책임 |
| --- | --- |
| [요구사항 정의서](DESIGN/REQUIREMENTS.md), [작성 결과](../TODO/REQUIREMENTS_01_RESULT.md) | 현재 FE·Medium 기능과 멤버십/결제·혜택·수용 기준, 원본/구현 연결 |
| [전체 기능 명세](DESIGN/FUNCTIONAL_SPEC.md), [체크리스트](../TODO/FUNCTIONAL_SPEC_CHECKLIST.md) | 요구 ID별 상세 행동·수용 기준·원본/FE 역대조·기술 인계·검토/재개 기록 |
| [데이터 관계 초안](DESIGN/DATA_MODEL.md), [체크리스트](../TODO/DATA_MODEL_CHECKLIST.md) | 논리 객체·소유권·관계·공개/삭제·저장 위치와 요구 ID별 추적; 물리 스키마/API 상세와 구분 |
| [전체 API 윤곽](DESIGN/API_OUTLINE.md), [체크리스트](../TODO/API_OUTLINE_CHECKLIST.md) | 조회·명령·권한·데이터 효과·API 불필요 경계·외부 계약·요구별 검토; 최종 DTO/DDL과 구분 |
| [공통 설계 기준·전체 테이블 구성](DESIGN/DB_API_FOUNDATION.md), [체크리스트](../TODO/DB_API_FOUNDATION_CHECKLIST.md) | 사용자 진행표5번 첫 작업; 원본/관계/집계/보조·조건부/비서버 저장과 전체 요구·API 연결. 전체 컬럼/DDL/최종JSON은 후속 |
| [구현 현황](SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md#current-implementation) | FE 구현·모의 기능·미연결 서비스의 경계와 결과 문서 연결 |
| [모바일 결과](../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#current-mobile-status) | Android·iOS 실행과 사용자 확인, 별도 결함·미확인 |
| [6단계 판정](../TODO/FE_MEDIUM_PARITY_22_RESULT.md#decision) | 원본/FE 연결 감사와 7단계 인계 입력 |
| [잔여 관리](../TODO/FE_MEDIUM_PARITY_BACKLOG.md#current-residuals) | 현재 판정·근거·다음 조치·처리 단계 |
| [Web 안내](../Web/README.md), [작업 결과](../TODO/WEB_SUPPORT_01_RESULT.md) | React 공개 안내 페이지의 실행·검증·운영 설정 및 미완료 경계 |

아래 제품·개발 규칙은 유지한다. 문서 하단의 날짜별 진행 기록과 최초 출발점은 과거 이력이며 현재 작업 지시로 사용하지 않는다.

작성일: 2026-11-17

금융 뉴스를 이해하기 쉽게 전달하는 모바일 앱의 제품 범위, 개발 규칙, 검증 상태를 관리한다. 현재는 Medium의 기능·흐름·UX/UI를 충분히 재현한 뒤 서비스에 맞게 축소하는 순서다. Kotlin/Spring Boot·React Native와 Supabase Auth·PostgreSQL·Storage의 기술 방향은 유지한다.

## 먼저 읽기

1. [제품 범위와 결정](PROJECT_SCOPE.md)
2. [현재 단계와 다음 작업](../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#current-progress), [구현과 연동 경계](SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md#current-implementation)
3. [요구사항 정의서](DESIGN/REQUIREMENTS.md), [전체 기술 구성](SOFTWARE_AGENT/README.md)
4. 담당 영역의 Backend·DB·Frontend·UX 문서
5. API 변경 시 [계약 규칙](SOFTWARE_AGENT/COMMON/API_CONTRACT.md), 구현 시 [검증·작업 규칙](SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md)

## 문서 지도

| 영역 | 문서 | 책임 |
| --- | --- | --- |
| 제품 | [PROJECT_SCOPE](PROJECT_SCOPE.md) | 현재 재현 범위, 후속 서비스 방향과 초기 이력 |
| 공통 설계 | [REQUIREMENTS](DESIGN/REQUIREMENTS.md) | UXUI·Software·FE·Medium을 연결한 요구사항과 수용 기준 |
| 전체 구성 | [SOFTWARE_AGENT](SOFTWARE_AGENT/README.md) | 서비스 경계와 기술 선택 |
| 공통 | [API_CONTRACT](SOFTWARE_AGENT/COMMON/API_CONTRACT.md) | 모바일과 서버가 공유하는 계약 |
| 공통 | [QUALITY_AND_WORKFLOW](SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md) | 테스트, 관측, 작업·완료 기준 |
| 현황 | [IMPLEMENTATION_STATUS](SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md) | 문서·코드·외부 설정·실동작 구분 |
| 백엔드 | [BACKEND_AGENT](SOFTWARE_AGENT/BACKEND_AGENT/README.md) | 구조와 모듈 책임 |
| Kotlin | [KOTLIN_SPRING](SOFTWARE_AGENT/BACKEND_AGENT/KOTLIN_SPRING.md) | 언어·Spring·JPA 코드 규칙 |
| 트랜잭션 | [TRANSACTION](SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md) | 원자성, 동시성, 외부 호출 |
| 콘텐츠 | [CONTENT_PIPELINE](SOFTWARE_AGENT/BACKEND_AGENT/CONTENT_PIPELINE.md) | RSS 수집, AI 생성, 재처리 |
| 데이터베이스 | [DB_AGENT](SOFTWARE_AGENT/DB_AGENT/README.md) | 스키마·마이그레이션·데이터 규칙 |
| Supabase | [SUPABASE_SETUP](SOFTWARE_AGENT/DB_AGENT/SUPABASE_SETUP.md) | Auth·DB·Storage·접속 설정 |
| 모바일 | [FRONT_AGENT](SOFTWARE_AGENT/FRONT_AGENT/README.md) | React Native 구현·세션·화면 상태 |
| UX | [UXUI_AGENT](UXUI_AGENT/README.md) | Medium 모바일 참고와 화면 흐름 |

## 문서와 작업의 원칙

- 최신 사용자 지시를 우선한다. 사용자가 정하지 않은 사업 정책을 확정 사실로 만들지 않는다.
- `확정 방향`, `구현 기본안`, `미정`, `실제 확인 결과`를 구분한다. 기본안은 구현을 위한 제안이며 사용자 확정 이력이 아니다.
- 현재 프로젝트의 규칙은 이 폴더가 기준이다. OneHandSales에서는 계약·모듈 소유권·트랜잭션·검증 원칙을 참고했으며, CRM 도메인과 기존 구현 기술은 가져오지 않는다.
- 작성 전 기존 파일과 Git 상태를 확인한다. 사용자 변경을 보존하고, 검색은 `rg`, 수정은 가능한 경우 `apply_patch`를 사용한다.
- 요청된 작업을 끝까지 수행한다. 이미 승인된 범위 안의 가역적 구현 선택 때문에 승인을 반복해서 요청하지 않는다.
- 문서 작성 요청을 실제 DB 변경·배포·비밀 값 변경으로 확대하지 않는다. 파괴적 작업과 커밋은 명시적인 요청 없이 수행하지 않는다.
- 실행하지 않은 테스트·배포·로그인·외부 연결을 완료로 기록하지 않는다.
- 모든 함수의 내용을 반복하는 주석보다 설계 이유, 원자성, 예외 처리 이유를 설명한다.
- 문서 수나 패턴 수를 늘리는 것보다 실제 사용자 흐름과 검증 가능한 결과를 우선한다.

<a id="현재-출발점"></a>

## 최초 문서 작성 당시의 출발점 — 2026-11-17

사용자가 Supabase 프로젝트 생성을 완료했다고 알렸다. 이 문서 작업에서는 실제 프로젝트에 접속하지 않았다. 설정 값, 인증 공급자, DB 연결, 버킷, 정책은 아직 확인하지 않았다.

문서 작성 전 대상 폴더에는 역할별 빈 디렉터리만 있었다. 실행 코드는 아직 없다. 문서 작성 후 사용자의 커밋 요청에 따라 2026-11-17 로컬 Git 저장소를 `main` 브랜치로 초기화했다. 이번 산출물은 `AGENT` 내부 문서이며, 저장소 루트나 앱 코드에 자동 적용되는 설정 파일을 생성한 것은 아니다.

## 과거 진행 결정과 인계 기록

아래 '현재·최신·다음·미착수'는 기록 당시 상태다. 최신 단계는 [실행 계획](../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#current-progress)을 따른다.

**2026-11-27 최신 진행 결정 — iOS 우선 확인:** 사용자가 iOS를 먼저 진행하기로 했다. [기존 실행 계획의8개 검사 묶음](../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#ios-checklist-20261127)에 따라 Android에서 확인한31개 시나리오와 후속 수정 부분을 iOS에서 확인하고, 필요한 보완→6단계 근거 추가→7단계 요구사항 정의서·기능 명세서·DB 설계·API 설계로 진행한다. 기존 Android 통과와6단계 종료는 유지하며 iOS 결과를 별도로 기록한다. 실제 휴대폰을 필수 대기로 추가하지 않고 실제 인증·결제·서버 연동은 관련 설계 이후 구현 범위로 둔다. 새 문서 없이 기존 문서만 갱신했으며 iOS 실행·FE 수정·7단계 설계는 미착수다.

**2026-11-27 현재 판정 — 6단계 전수 감사 완료:** [Parity22 결과](../TODO/FE_MEDIUM_PARITY_22_RESULT.md#decision)의 S200/F63/T273/R1395/U263/C72/G53 및 D/Q/V59 연결과 항목별 판정을 우선한다. Android 현 화면/조작은 사용자 확정 상태이며 같은 검사·iOS/실기기 필수 대기를 만들지 않는다. FE 코드/디자인/아이콘은 유지하고 Android 기본 선택 메뉴 제거는 보류한다. 모의/외부 미연결·미지원·원본 차이/미확인은 완료로 올리지 않았다. **7단계는 인계 입력만 정리했으며 설계 미착수다.** 아래 이전 ‘현재/다음/미착수/기기 대기’와 검사 수치는 당시 이력이다.


**현재 인계 — 사용자 확인 완료·다음6단계 전수 판정(2026-11-27):** 사용자가 [지금까지 안내한 항목을 직접 모두 확인했고 에뮬레이터로 충분하다](../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#emulator-acceptance-20261127)고 확정했다.2단계 종료를 유지하고3·4단계 안내 기능의 사용자 확인과5단계 에뮬레이터 종합 실행 검증을 마무리한다. 실제 휴대폰/Mac/iOS 확인은 현재 완료의 필수 조건에서 제외하며 같은31개/후속 항목을 다시 검사하도록 요구하지 않는다. 기존 미실행 사실과 알려진 미지원/디자인 차이는 보존하며 전수 동일성 통과로 확대하지 않는다. [현재 진행표](../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#stage-status-20261127)에 따라 다음은 에이전트가 코드·원본·검증 결과를 연결하는6단계, 이후7단계 공식 기능/요구사항/DB/API다. 아이콘 변경 금지·Android 기본 메뉴 제거 보류·사용자 데이터/실행 세션 보존을 유지한다. 아래3단계 재확인/실기기·iOS 필수 대기는 이번 결정 전 이력이며 새 검사 대기로 만들지 않는다.

**현재 인계 — 인용/사진 간격 후속(2026-11-27):** [인용 본문46→28dp·사진 위 여백24→48dp와 빈 행 결함2개](../TODO/FE_COMMON_DESIGN_02_RESULT.md#quote-layout-20261127)를 보완했다. 빈 인용의 줄 증가와 마지막 사진 뒤 반복 저장을 수정했고 타입/lint·최종72 tests·별도 Android의 서식/Undo/Redo·사진 포함 Cut/Undo·초안 재개를 확인했다. [실행 기록](../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#quote-layout-native-20261127)을 따른다. 기존 사용자 앱은 PID3015/HMR 중지 상태로 보존하며 Reload하지 않는다. 현재 아이콘·31개 사용자 통과·7단계 순서·기본 선택 메뉴 제거 보류를 유지한다. 원본 서체·인용선18dp 바깥 배치·선택 모드 사진 여백은 미해결 근거를 기록했고, 다음은 다크/큰 글자 시각 대조 및 읽기 사진 경계/혼합 빈 인용 서식 뒤 선택 접힘의3단계 검토다. 실제 iOS/실기기·전수 판정·요구사항/DB/API를 완료로 올리지 않는다. 아래 다음 작업은 각 당시 이력이다.

**현재 인계·아이콘 디자인 확정(2026-11-27):** 사용자가 현재 아이콘 전체를 확정했으므로 교체·통일·원본 벡터 확보를 잔여에서 제외한다. [타이포3곳](../TODO/FE_COMMON_DESIGN_02_RESULT.md#representative-typography-20261127)에 이어 [사진/멘션16 PNG·인용 동일 콘텐츠 비교](../TODO/FE_COMMON_DESIGN_02_RESULT.md#editor-reference-assets-20261127)를 적용했다. 타입/lint·관련46 tests·최종 사진 선택16 tests와 별도 Android 사진 삽입/초안 재개/멘션을 확인했다. [기존 사용자 세션 보존과 별도 실행](../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#reference-assets-native-20261127)을 따르며 사용자 앱은 자동 갱신을 멈춘 이전 자산 상태다. Reload로 데이터를 초기화하지 않는다. [잔여6개 표](../TODO/FE_COMMON_DESIGN_02_RESULT.md#visual-residual-status-20261127)의 다음은 인용선18dp 위치의 지원 범위와 서체/줄바꿈·배치다.31개 사용자 통과·Undo/Redo·사진 경계 선택·7단계 순서·Android 기본 선택 메뉴 제거 보류를 유지한다. 원본 폰트/가려진 사진·읽기 사진 경계·다크/큰 글자·실제 iOS/실기기·전수 동일성은 미완료다. 아래 아이콘 보류/추가 검사/다음 작업은 당시 이력이다.

**최신 지정 아이콘 변경(2026-11-27):** 전체 아이콘 통일 요청은 취소됐으며 새 요청은 박수→반응 시 빨간색으로 채워지는 하트와 편집기 사진 삽입 SVG 두 종류만이다. [구현·자동 검사·Android 실행 결과](../TODO/FE_COMMON_DESIGN_02_RESULT.md#heart-photo-icons-20261127)를 따른다. 기존 반응 집계/취소와 사진 선택 동작,31개 사용자 통과,7단계 순서 및 나머지 보류/잔여를 유지한다. 사용자에게 같은 검사 묶음을 다시 요청하지 않는다.

**최신 사용자 확인(2026-11-27):** [Undo/Redo·사진 경계 선택 추가2개](../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#editor-history-user-pass-20261127)까지 모두 정상으로 보고했다. 기존29개와 합쳐31개 안내 시나리오의 Android 에뮬레이터 사용자 확인을 마무리하며 현재 요청한 검사 결과 대기는0개다. 같은 검사를 반복 요청하지 않는다. 클립보드 미리보기 미표시는 실패가 아니다. 다음 담당은 에이전트의 원본 시각 차이·남은 구현/비교 정리이며,7단계 순서·전체 아이콘/기본 메뉴 제거 보류와 iOS·실기기 근거·전수 판정·요구사항/DB/API 잔여는 유지한다. 아래 사용자 추가 확인 요청은 당시 이력이다.

**최신 구현·Git 범위(2026-11-26):** 사용자가7단계를 유지하며 Undo/Redo→사진 경계 선택→폰트·배치·자산 보정을 RN/TypeScript로 구현·검증하고 문서 갱신 후 커밋하도록 요청했고, 후속으로 Push도 명시했다. [구현·검증·실행 데이터 사고와 변경 부분만 확인할 절차](../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#editor-history-20261126), [공통 디자인](../TODO/FE_COMMON_DESIGN_02_RESULT.md#editor-history-design-20261126)을 우선한다. 기존29개 통과 기록을 유지하며 반복 요청하지 않는다. 문서 이력·사진 이력 수명·명시적 사진 연속 선택 모드와 Android Cut 중간 HTML 차단을 구현했다. 기본 선택 메뉴 제거/전체 아이콘 통일 보류와 원본 서체·자산·인용선 위치/읽기 사진 경계/실제 iOS/전수 판정 잔여를 유지한다. 개발 메뉴 Fast Refresh 비활성화 예외로 실행 중 메모리 검사 데이터가 소실됐으며 복구했다고 주장하지 않는다. 아래 구현 부재·Push 제외 문구는 이전 작업 시점의 기록이다.

**최신 사용자 확인(2026-11-26):** 기존24개와 [추가 N1~N5](../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#residual-review-20261126)를 모두 정상으로 보고했다. 안내한29개 시나리오의 Android 에뮬레이터 수동 확인은 마무리했으며 같은 검사를 반복 요청하지 않는다. 현재 추가 사용자 검사 요청은 없고 다음은 에이전트 담당 Undo/Redo·이미지 경계 선택 구현 잔여와 원본 시각 차이 처리다. 사용자 보류 항목과 iOS·실기기·전수 판정은 별도로 유지한다.

**현재 진행 순서(2026-11-26 사용자 확정):** [모바일 실행 환경→공통 디자인→핵심 조작→나머지 흐름→실기기 검증→전수 판정→요구사항·DB·API 설계](../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md). 기존 구현을 기반으로 잔여를 순서대로 진행한다. [Android 실행과3·4단계 대표 검사24개](../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#manual-batch-20261126)는 사용자 확인 통과로 마무리했으며 같은 검사를 반복 요청하지 않는다. 다음은 에이전트 담당 Undo/Redo·이미지 경계 선택 지원 확인과 [2단계 시각 잔여](../TODO/FE_COMMON_DESIGN_02_RESULT.md#stage-2-handoff)의 보완/미해결 정리다. 기본 선택 메뉴 제거·Copy 재확인·전체 아이콘 통일은 사용자 보류로 유지한다. 아래21/22 별도 요청 대기는 과거 작업 범위이며 실제 iOS·실기기·원본 전수 동일성은 미완료다. 기존 웹 미리보기·원본·사용자 변경을 보존한다.

**이번 Git 범위(2026-11-26 후속):** 사용자가 현재까지의 Android 실행 환경·공통 디자인·편집기 보정과 기록을 로컬 커밋하도록 요청했다. 아래 이전 작업의 push 승인을 이번 변경에 확대하지 않는다. 참고용 사용자 image.png와 로컬 빌드·캐시는 커밋에 포함하지 않는다.

**Git 요청(2026-11-26):** 사용자가 이번 Medium 흐름·RN 리치텍스트·읽기 기능 보완의 커밋과 푸시를 요청했다. 현재 변경을 `main`에 커밋해 `origin/main`으로 푸시하는 범위에 적용한다. 아래 커밋·push 미수행 문구는 구현 당시 기록이며 실제 기기 미검증과 원본 차이 판정은 유지한다.

**현재 편집기 방향(2026-11-26):** [Medium 원본 재대조·연속 리치텍스트 입력·검증](../TODO/FE_MEDIUM_PARITY_01_20_REVIEW.md#medium-editor-followup). 문단별 입력을 `react-native-enriched-html` 기반의 연속 입력으로 교체했다. 이미지 없는 구간 안에서 혼합 문단 서식과 문단 간 OS 선택을 함께 제공하는 구조이며 기존 schemaVersion3·UTF-16·초안/발행 계약은 유지한다. Swift·Kotlin을 직접 작성하지 않았지만 라이브러리에 native 구현이 포함되어 새 development build가 필요하다. Expo Go 지원이나 실제 iOS·Android 실행 완료를 뜻하지 않는다. 읽기 메뉴의 줄 단위 위치와 이미지 경계 선택 등 남은 차이는 연결 문서에 구분한다. 아래 문단별 입력 방식은 이전 이력이다.

**이전 RN 구현 기록(2026-11-25, 아래 방식은 11월26일 교체):** [혼합 문단 입력·본문 선택 메뉴·검증과 제약](../TODO/FE_MEDIUM_PARITY_01_20_REVIEW.md#rn-only-followup). 최신 사용자 지시는 FE를 React Native/TypeScript로 구현하고 Swift·Kotlin을 추가하지 않는 것이다. 문단별 서식과 선택 줄 기준 메뉴를 보완했으며, 문단 간 OS 연속 선택 제한·정확한 글자 선택 좌표·기기 검증은 별도로 기록한다. 현재 작업은 로컬 수정이며 아래 과거 Git 승인에 포함하지 않는다.

**Flow 후속 보완(2026-11-25, macOS):** [응답창 이동 오류·발행 글 읽기 도구와 검증](../TODO/FE_MEDIUM_PARITY_01_20_REVIEW.md#flow-followup). 홈·Explore의 남은 응답창을 닫고 발행 글에 Highlight·구절 응답·무음 Listen을 연결했다. 아래 Q11 미지원 기록은 이전 상태이며 native9/11·Q06·자산 차이는 남아 있다. 현재 사용자 요청에 따른 로컬 수정이며 아래 과거 Git 승인에 새 변경을 포함하지 않는다.

**최신 Git 지시(2026-11-25):** 사용자가 Parity1~20 잔여 통합 보완의 커밋·`origin/main` 푸시를 요청했다. 아래 최초 작업의 Git 제외 경계 이후에 주어진 승인으로 적용하며 잔여 구현·21/22 착수 승인은 아니다.

**Parity1~20 잔여 통합 검토(2026-11-25):** [현재 분류·보완·검증·다음 조건](../TODO/FE_MEDIUM_PARITY_01_20_REVIEW.md). D/Q/V 59개 항목의 기존 담당을 유지하고 사진 우선 삽입 후 앞쪽 입력의 문서 경계·초안 저장 결함을 수정했다. native9/11 구현 잔여, 자산·원본 미확인, 브라우저 연결 제한과 기기 대기를 구분한다. 이번 요청은 로컬 보완·문서 갱신이며 커밋·push·21/22 착수 승인이 아니다. 아래 기록은 각 당시 결과다.

**Parity16~20 추가 재검토(2026-11-25):** [발견·수정·이번 검증과 한계](../TODO/FE_MEDIUM_PARITY_16_20_REVIEW.md). 차단 저장과 알림 응답 조회가 같은 렌더 배치에서 완료될 때 이전 정책으로 이동/읽음을 확정하는 결함을 수정했다. 이전 결과와 이번 자동 검사를 구분하며, 이번 브라우저 연결 부재·원본/시각/native 잔여를 유지한다. 사용자 요청 범위는 로컬 커밋까지이며 push·배포·21/22 시작은 제외한다. 아래 기록은 각 당시 결과다.

**Parity20 현재 결과:** [글 통계·날짜 선택·미집계와 현재 검사](../TODO/FE_MEDIUM_PARITY_20_RESULT.md). V34의3화면·15 R/3 T/4 U/15 C를 대조하고 웹 그래프/포커스·부분집계 안내·원형 범례를 보완했다. 실제8081 고정 UTC snapshot 부분 비교·자동 검사·원본/시각/native 잔여를 구분한다.9~19 잔여는 기존 담당에 유지한다. 승인 조건 충족 후20 로컬 커밋으로16~20 연속 작업 종료;21·22/push/배포 제외. 아래는 각 당시 이력이다.

**Parity19 현재 결과:** [멤버십 확정·source 수명·포커스와 현재 검사](../TODO/FE_MEDIUM_PARITY_19_RESULT.md). V31의5화면·24 R/6 T/7 U/15 C를 대조하고 모의 확정 검증·이전 자격 무효화·성공 배경/완료 스크롤을 보완했다. 실제8081 부분 비교·자동 검사·원본/시각/native 잔여를 구분하며9~18 잔여는 기존 담당에 유지한다. 승인 조건 충족 후19 로컬 커밋→20 진행; push/배포/21·22 제외. 아래는 각 당시 이력이다.

**Parity18 현재 결과:** [시작·설정·아이콘과 현재 검사](../TODO/FE_MEDIUM_PARITY_18_RESULT.md). D10/V33의5화면·60 R/9 T/11 U/16 C를 대조하고 시작 대체 자산/설정·아이콘 늦은 안내/큰 글자·Email 행을 보완했다. 두 차례 자기 검토·실제8081 부분 비교·최종 자동 검사와 원본/native 잔여를 구분한다.9~17 잔여 기존 담당 유지. 사용자 승인 조건 충족 후18 로컬 커밋→19 진행; push/배포/21·22 제외. 아래 진행 상태는 당시 이력이다.

**Parity17 현재 결과:** [홈·탐색·토픽·공개 목록과 실제 검사](../TODO/FE_MEDIUM_PARITY_17_RESULT.md). V01~04의18화면·139 R/31 T/33 U/21 C를 대조해 알림 점·빈 Featured·차단/개인 정책 실패·공개 조회 수명·목록 초안/메모를 보완했다. 기능·현재 자동 검사·실제8081 부분 비교·원본/시각/native 잔여를 구분한다.9~16 잔여는 기존 담당에 유지한다. 사용자 승인 조건 충족 후17 로컬 커밋→18 진행하며 push·배포·21/22는 제외한다. 아래 진행 상태는 각 당시 이력이다.

**Parity16 현재 결과:** [알림 접근·계정 경계·설정과 실제 검사](../TODO/FE_MEDIUM_PARITY_16_RESULT.md). V05/V28의4화면·43 R/4 T/7 U/19 C를 대조하고 접근 실패·응답 대기 중 차단·동적 사용자 목적지와 좁은 폭을 보완했다. 자동 검사·실제8081 부분 비교·원본/시각/native 잔여를 구분한다.9~15 잔여는 기존 담당에 유지한다. 사용자 승인에 따라 조건 충족 후16 로컬 커밋→17 진행하며 push·배포·21/22는 제외한다. 아래 진행 상태는 각 당시 이력이다.

**Parity15 커밋 전 추가 검토(2026-11-24):** [재검토·현재 검사·커밋 범위](../TODO/FE_MEDIUM_PARITY_15_RESULT.md#pre-commit-review). 추가 코드 결함 없이 타입/lint·관련12 suites/76 tests를 새로 통과했다(40.771초,실패/skip/act 경고0). 앞선 전체1746건 이후 코드 변경·554 codeInputs 해시 불일치0. 사용자 요청으로30파일 로컬 커밋 범위를 확정했다. 원본/시각/native 및9~14 잔여는 유지하며 push·배포·16 구현은 하지 않는다. 아래 미커밋 기록은 최초 실행 이력이다.

**Parity15 현재 결과(2026-11-24):** [구현·검사·원본 차이·잔여](../TODO/FE_MEDIUM_PARITY_15_RESULT.md). D12의 게시 경과 시간/새 발행 조회 시계와 V32의 저장 중 자식 편집 수명을 보완했다. 타입/lint·최종 전체318 suites/1746 tests 통과(실패/skip/이번 act 경고0).18화면·118 R/23 T/25 U/17 C와 실제8081 부분 대조를 구분한다. 원본 시각/fixture·OS/native 대기 및9~14 잔여는 기존 담당에 유지한다. 커밋/push/배포·16 시작 없음. 아래 최신/미착수 표현은 각 당시 이력이다.

**Parity14 커밋 전 추가 검토(2026-11-24):** [재검토·현재 검사·커밋 범위](../TODO/FE_MEDIUM_PARITY_14_RESULT.md#pre-commit-review). 추가 코드 결함 없이 타입/lint·관련12 suites/82 tests를 새로 통과했고 이번 act 경고0이다. 앞선 전체1722건 이후 코드 변경·552개 codeInputs 해시 불일치0. 사용자 요청에 따라36파일 로컬 커밋 범위를 확정했다. 원본/시각·S043/native 및9~13 잔여는 유지하며 push·배포·15 구현은 하지 않는다. 아래 미커밋 기록은 최초 실행 이력이다.

**Parity14 최초 구현·검증(2026-11-24):** [구현·이번 검사·원본 차이·담당](../TODO/FE_MEDIUM_PARITY_14_RESULT.md). V29/V30의16화면·99 R·19 T/U/C를 대조하고 이메일 약관/수명·추천 카탈로그/조회·온보딩 뒤로/source 경계를 보완했다. 타입/lint·최종 전체316 suites/1722 tests 통과, 이번 act 경고0. 실제8081 부분 대조와 자동 검증을 구분하며 S043은18/21, 원본 자산/시각/OS 대기는14 및 관련 담당에 유지한다.9~13의 잔여 이전·전체 종료 승인은 아니다. 커밋·push·배포·15 진행 없음.

**Parity13 커밋 전 추가 검토(2026-11-24):** [추가2건 수정·현재 검사·커밋 범위](../TODO/FE_MEDIUM_PARITY_13_RESULT.md#pre-commit-review). 프로필 목록 재조회 실패 중 공유와 복사 미지원 안내를 보완했다. 타입/lint·전체316 suites/1708 tests 통과, 이번 act 경고0. 앞선1706건/경고1건 이력과 구분하며 과거 경고의 원인 해결을 확정하지 않는다. 사용자 요청에 따른37파일 로컬 커밋 범위이며 push·배포·14 구현은 제외한다.9~13의 원본/시각/native 잔여는 기존 담당에 유지한다. 아래 미커밋 문장은 당시 이력이다.

**Parity13 최초 구현·검증(2026-11-24):** [공유 보완·현재 검사·잔여](../TODO/FE_MEDIUM_PARITY_13_RESULT.md). V23의4화면/5단계/32 R·6 U·18 C를 대조하고 공유 수명·권한·최신 데이터·web 복사 판정을 수정했다. 타입/lint·전체316 suites/1706 tests 통과(iOS act 경고1건)와 실제8081 clipboard/카드 PNG 생성·다운로드 요청을 확인했다. native/시각은 별도 잔여다. 원본 자산/미확인·실제 OS/파일 저장 잔여로13 전체 동일성 완료가 아니다.9~12 잔여는 기존 소유로 유지한다. 이번 시작 HEAD는1ac2baf이고 이전 미착수/미커밋/push 기록은 각 당시 이력이다. 이번 커밋/push/배포·14 시작 없음.

**Parity12 커밋·push 전 재검토(2026-11-24):** [추가 검토·새 검사·Git 범위](../TODO/FE_MEDIUM_PARITY_12_RESULT.md#pre-commit-review). 새 제품 코드 결함 없이 AGENT 진입 문서의12 상태 연결 누락을 수정했다. 새 관련14 suites/98 tests·타입/lint 통과. 사용자 요청에 따라35파일 커밋과 origin main push를 진행하며 실제 식별자/성공 여부는 Git 결과를 따른다.9~12 전체 미완료·실제 웹/기기 대기를 유지하고13/배포는 시작하지 않는다. 아래 미커밋/push 미실행은 각 당시 이력이다.

**Parity11 로컬 커밋 요청(2026-11-24):** [커밋 전 확인·다음 인계](../TODO/FE_MEDIUM_PARITY_11_RESULT.md#pre-commit-review). 기존 검증 코드551개 해시 불일치0, 현재35파일을 사용자 요청의 커밋 범위로 확정했다. 앞선84 tests 등과 이번 문서/해시 검사를 구분한다. 아래 미커밋 기록은 당시 이력이며11 전체 미완료·12 미착수·push/배포 미실행은 유지한다.

**최신 — Parity11 잔여 추가 보완(2026-11-24):** [추가 결과·종료 조건](../TODO/FE_MEDIUM_PARITY_11_RESULT.md#additional-review). 선택 입력의 기존 강조 전달·변조 복원과 웹/기존 선택 메뉴의 실측 경계를 보완했다. native 메뉴는 부모 안 대체 배치이며 다중 문단·정확 플로팅/스크롤·배치 이동은11 구현 잔여다. 타입/lint·18 suites/84 tests·3플랫폼 메모리 JS 통과와 실제 웹/OS 미실행을 구분한다. 원본 미확인·환경 차단·기기 대기 및9/10 소유를 유지하며11 전체 종료 미충족이다. 아래 최신 표기는 각 당시 이력이다.

**최신 — Parity11(2026-11-24):** [변경·현재 검증·자기 재검토·잔여](../TODO/FE_MEDIUM_PARITY_11_RESULT.md). D09/V17의 native 한 문단 본문 선택·UTF-16 보호·접근 철회·강조 톤을 보완했다. 다중 문단/선택 중 서식/메뉴 좌표는11 구현 잔여이며 실제 웹·OS 선택/IME는 미검증이다. Q11 발행 Highlight/구절 선택 인용 미지원 판정과 원본 근거 대기를 구분한다.9/10 잔여는 기존 소유로 유지하며11 전체 완료·12 시작·commit/push/배포는 하지 않았다. 아래 수치/현재 표현은 각 당시 이력이다.

**Parity10 커밋 전 재검토(2026-11-24):** [추가 결함·수정·현재 검사](../TODO/FE_MEDIUM_PARITY_10_RESULT.md#pre-commit-review). 소유자에게 숨겨진 상위 응답의 차단을 놓치는 답글 확정 누락을 수정했다. 새 관련118 tests·타입/lint 통과, 전체/JS 번들은 이번 수정 후 미재실행이며 과거 시간초과/실제 화면 잔여는 유지한다. 이번 사용자 요청으로42파일 로컬 커밋 범위를 확정했다. 아래 미커밋 기록은 당시 이력이며9/10 전체 완료·11 시작·push/배포 승인이 아니다.

**최신 — Parity10(2026-11-24):** [기사·응답 보완·재검토·잔여](../TODO/FE_MEDIUM_PARITY_10_RESULT.md). 사용자 인계에 따라9 잔여를9 소유로 유지한 채 V13/V20을 보완했다. 메타데이터/추천 ID·응답 시간/선택/포커스·늦은 결과/권한을 수정하고 검증했다. 실제 화면 연결 없음·자산/fixture·원본 미확인·기기 대기는 남아10 전체 완료가 아니다. 아래9 미착수/미커밋 문장은 당시 이력이며 선행 커밋은12e0928이다. 이번 커밋/push/배포/11 시작 없음.

**커밋 전 재검토 — 2026-11-24:** [최신 검토](../TODO/FE_MEDIUM_PARITY_09_RESULT.md#pre-commit-review). 추가 코드 결함은 발견하지 못했고 관련90 tests·타입/lint를 새로 통과했다. 후속 사용자 요청으로 이 문서와 추가 보완분을 로컬 커밋 대상으로 확정했다. 아래 미커밋 문구는 이전 실행 이력이며9 전체 미완료·10 미착수·push/배포 미실행은 유지한다.

**최신 — Parity9 추가 보완(2026-11-24):** [추가 검토·종료 판정](../TODO/FE_MEDIUM_PARITY_09_RESULT.md#additional-review). 기존 변경을 `30907e2`에 커밋했고 이후 native 인용/구분선 부분 보완은 미커밋이다. 관련90 tests·타입/lint·메모리 JS 통과와 실제 브라우저 차단·native 구현 잔여/기기 대기를 분리한다. 아래 최초 실행 이력보다 이 판정을 우선하며 묶음9 전체 종료·묶음10 시작·push·배포는 하지 않았다.

**현재 FE 작업 — Parity9(2026-11-24):** [작성·초안·발행 결과](../TODO/FE_MEDIUM_PARITY_09_RESULT.md)와 [현재 상태](SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md)를 따른다. 구현/자동 검증, 브라우저 실행 차단, 원본 미확인·native 구현 잔여/기기 대기를 구분한다. 새 tools/evidence/캡처/로그/manifest는 만들지 않으며 묶음10·커밋·push·배포는 별도 요청 전 진행하지 않는다.
