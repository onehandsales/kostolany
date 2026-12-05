# 데이터 관계 초안 — 현재 FE·Medium 전체 재현

**3단계 전체 재검토 — 2026-12-05:** 입력 HEAD `3b9b304`. 작성·대조 수행 80/80, 관계 적합 78/80·통계 조건부 2개. FE·보관 medium을 우선하고 로컬 공백만 공식 문서로 보완한다. [1단계 결과](../../TODO/REQUIREMENTS_01_RESULT.md#handoff-20261205)와 [2단계 결과](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md#review-20261205)를 반영한 최신 판정은 [이번 관계 재검토](../../TODO/DATA_MODEL_CHECKLIST.md#recheck-20261205)를 따른다. View 5초·Read 30초 및 공개 사용자/일 중복 제거 의미를 반영하되, 실제 식별·인정·집계 완료·보존 계약은 미해결 범위를 구분한다. 다음 작업은 **4단계 API 윤곽 재검토**다. 아래 영역별 진척·현재/다음 표현은 당시 이력이며 이번 검토로 4~5단계 또는 실제 실행을 완료 처리하지 않는다.

**영역5 현재 진척 — 2026-12-04:** [알림·발송·통계](DB_API_DETAIL/NOTIFICATIONS_STATS.md)의 상세 문서6개·테이블14개(조건부2 포함)·HTTP13개를 작성하고 별도 검토했다. 작성24/24·계약 대조19/24·조건부5행, 품질9/9·규칙23/23(비대상2)이며 실제 실행 검증은 별도다. 현재 유효 저장 후보70개(기본68·조건부2)·조회7개, HTTP115개(조건부 STA003 포함). 작성/검토 판정·잔여는 [영역5 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음은 미확정 영향 정리와 전체 DDL/OpenAPI 통합 준비다. Facebook/P01 제외 및 MM-P01·CA-P03·MM-U01은 유지한다. 실제 연결·발송·제품 변경·전체 설계 완료가 아니다. 아래 영역1~4의 현재/다음/집계는 당시 이력이다.

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**영역3 상세 반영 — 2026-12-04:** [목록·소통·탐색·공유](DB_API_DETAIL/LIBRARY_COMMUNITY.md)에 현재 컬럼·DTO·소유권·Undo/삭제 경계를 구체화했다. 서버 작업 수명 DB-LIB-09/API-LIB-023과 CAT-05의 문맥별 배치가 추가됐다. 기존 후보는 검토 출발점이며 최신 계약/검토는 이 상세와 [체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)를 따른다.

**파일 수명 후속 — 2026-12-04:** [CA-T01/CA-P02/CA-P03 보완](DB_API_DETAIL/CONTENT_ASSETS.md#retention)은 임시 보호의 만료/기기 복구와 명령 최소 표식을 분리한다. 공개/Unlisted·발행 원본 관계는 유지한다. 현재 공유 카드에는 본문 사진이 없으며 Unsplash 영속 오프라인 허용 확인만 공급자 잔여다.

**콘텐츠 물리 상세 연결 — 2026-12-04:** [콘텐츠·카탈로그·사진/파일](DB_API_DETAIL/CONTENT_ASSETS.md)에서 이 관계의 컬럼·JSON·트랜잭션을 구체화했다. Draft 종결 payload 해제, 별도 저장/편집 version, 필수 예약 Asset과 준비 보호, 보관 표지/미상 날짜, topic self 칩의 query 투영을 명시했다. 사용자 기능 범위 변경이나 실제 DB 적용은 아니다.

최초 기준일: 2026-12-03 · 당시 입력 HEAD: `83432a8` · 당시 상태: 논리 초안 작성·문서 검토 완료 · 추가 재검토 3~5차 및 API 대조 보완 반영(API 기준 HEAD `49751cb`)

[요구사항](REQUIREMENTS.md) → [전체 기능 명세](FUNCTIONAL_SPEC.md) → **데이터 관계 초안** → [API 윤곽](API_OUTLINE.md) → DB·API 상세 설계·전체 검토

[작성·검토 및 요구 ID별 추적](../../TODO/DATA_MODEL_CHECKLIST.md)에서 진행과 발견 사항을 관리한다. 이 문서는 Medium의 내부 DB를 추정한 결과가 아니라, 확인한 사용자 동작을 구현하기 위한 **우리 서비스의 설계 제안**이다. 현재 기능 계약은 유지하고 데이터 구성은 다음 API 설계에서 검증·조정한다.

<a id="scope"></a>

## 1. 범위와 읽는 방법

- 공개 글 읽기, 모든 회원의 작성·발행, 목록·관계·반응·댓글, Member/Friend 월간·연간 구독·결제·혜택을 포함한다. 읽는 사람과 쓰는 사람은 동일한 앱 사용자다.
- 현재 요구에 없는 발행 글 수정/삭제, 초안 직접 삭제, Reading history Undo, Publication 생성·승인 화면, 정산·유료벽 신설, 무료화·RSS/AI 생성, 새 문의 접수·탈퇴 절차를 추가하지 않는다.
- 아래 객체명은 논리 개념이다. 한 객체가 반드시 한 테이블이 되는 것은 아니며 ERD의 관계는 SQL FK가 이미 구현됐다는 뜻이 아니다. 필드 예시는 식별·관계·검증에 필요한 의미만 제시한다.
- `1`, `0..1`, `0..N`으로 개수와 선택 여부를 표시한다. `A 1 → 0..N B`는 B 하나마다 A가 반드시 하나 있고 A에는 B가 없을 수도 있음을 뜻한다. 종류가 다른 대상은 종류+ID로 식별하고 물리 설계에서 참조 무결성을 보장한다.
- 소유자는 변경 권한의 기준, 공개 대상은 조회 범위, 모듈은 원본 데이터를 쓰는 책임이다. 작성자·목록 소유자·팔로우한 사람·신고자·알림 수신자를 같은 `userId` 의미로 뭉치지 않는다.
- 입력은 [기능 명세의 63개 원본 흐름·27개 FE 영역 대조](FUNCTIONAL_SPEC/TRACEABILITY.md), 실제 FE 타입/처리와 보관 ANALYSIS다. 원본 그림의 숫자·표시 문자열·fixture ID를 실제 거래·집계·운영 계정으로 옮기지 않는다.
- FE·보관 medium에 없는 내용은 필요한 Medium 공식 문서로 보완하며 최신 공식 동작과 로컬 동작의 차이를 남긴다. 공식 도움말은 사용자 행동의 근거이지 Medium 내부 스키마의 증거가 아니다. 멤버십·구독·결제·혜택 유지와 Facebook/P01 제외를 적용한다.

적용 규칙: [모듈 소유권](../SOFTWARE_AGENT/BACKEND_AGENT/README.md), [트랜잭션](../SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md), [DB 모델](../SOFTWARE_AGENT/DB_AGENT/README.md), [Supabase 경계](../SOFTWARE_AGENT/DB_AGENT/SUPABASE_SETUP.md), [API 계약](../SOFTWARE_AGENT/COMMON/API_CONTRACT.md). Kotlin/Spring Boot의 단일 배포 구성을 유지하며 아래 책임 구분을 독립 서비스 배포로 해석하지 않는다.

<a id="storage"></a>

## 2. 원본 데이터와 저장 위치

| 위치 | 원본으로 관리할 데이터 | 분리할 데이터 |
| --- | --- | --- |
| Supabase Auth | 인증 신원·제공자 연결·세션·인증 challenge | 앱이 비밀번호/refresh token/OTP 테이블을 중복 운영하지 않음. 실제 제공자 설정은 T01 |
| 앱 PostgreSQL | 프로필·초안/발행 본문·목록·관계·댓글·구독 확인 결과·수신 선호·알림·Digest 등 확정 업무 데이터 | 화면 pending/오류 문자열/시트 선택을 확정 업무 상태로 저장하지 않음 |
| Supabase Storage 또는 확정한 파일 공급자 | 업로드한 이미지와 필요한 실제 미디어 파일 | DB는 파일 식별·소유·참조·확정 상태를 관리. 파일 HTTP 처리와 DB commit은 별개 |
| 설치 기기 | OS 권한·적용된 앱 아이콘·계정별 오프라인 manifest/파일·필요한 로컬 설정 | 서버 계정 선호와 OS 실제 상태는 다른 사실. 계정 전환 시 캐시 접근 분리 |
| 편집/화면 세션 | 검색어·탭/스크롤·선택 범위·Undo/Redo·플레이어 위치·옵션 임시값·삭제 항목 Undo 문맥 | 세션 소멸 후 편집 Undo가 복원된다는 요구 없음. 저장 완료 문서는 서버 원본 |
| Web 브라우저/정적 파일 | ko/en·테마 로컬 설정, 기존 안내/정책/더미 콘텐츠, 제출 전 문의 입력 | 문의는 mailto/복사이며 이번 범위에는 SupportTicket·DeletionRequest 테이블 없음 |

읽기 캐시·검색 색인·집계는 원본에서 도출한 투영이다. `saved`, `following`, `tier`, `Viewed`, 집계 수를 여러 화면별 독립 원본으로 두지 않는다. 실제 공급자 구매 확인과 DB에 반영한 구독 자격은 근거를 연결하되 동일한 시스템이라고 취급하지 않는다.

<a id="ownership"></a>

## 3. 논리 책임 경계

| 책임 | 원본 쓰기 소유 | 다른 책임이 읽는 정보 |
| --- | --- | --- |
| account | AppUser↔검증된 Auth 신원 매핑·프로필·온보딩 진행·표시/읽기 기본 설정 | 안정된 사용자 ID·표시 프로필·계정 상태; Facebook 전용 연결 제외 |
| catalog/discovery | Publication·작성권 조회 근거·Topic·관련 토픽·큐레이션/추천 편성 | 검색 가능한 대상·발행 선택 가능한 Publication/토픽 |
| content | Draft·PublishReceipt·Story·PublishedRevision·LevelContent·본문 참조 | 현재 공개 본문·소유자·공개 범위·버전·토픽 |
| assets | Asset·임시 참조 수명, 확정 사용 관계의 조회/정리 책임 | 접근 가능한 이미지/미디어 식별·준비 상태; 사용 관계의 원본은 Profile/DocumentReference |
| library | StoryList·ListItem·SavedList·Highlight·ReadingHistory | 내 저장 여부·목록 공개 상태·개인 읽기 데이터 |
| community | Follow·Mute·Block·HiddenStory·ClapContribution·Discussion·Response·ResponseReaction·Report | 접근 제어 근거·집계·공개 응답 |
| membership | ProductOffer·PurchaseOperation·VerifiedTransaction·Subscription·ProviderEvent | 현재 계정의 확인된 혜택 자격 |
| sharing | FriendLinkGrant | 검증한 링크의 글·발급자·권한 근거 |
| notification | NotificationPreference·DeviceRegistration·Notification·DeliveryAttempt·DigestIssue/Entry | 수신자별 알림/발행분·읽음 |
| media | 음원 준비 결과, 설치별 DownloadManifest/Entry 경계 | 해당 본문 버전의 재생/오프라인 가능 여부 |
| analytics | 측정 입력/접수·검증된 인정의 경계·StoryDayAggregate·집계 기준/완료 근거 | 본인 글 월간·누적 통계; 독자 식별과 작성자 조회 권한 분리 |

논리 책임을 모두 별도 Gradle 모듈·Repository 추상 계층으로 만들 필요는 없다. 실제 패키지는 API 윤곽과 함께 정한다. 타 책임의 원본을 직접 수정하지 않고 공개 application 기능을 호출한다. 읽기 투영에 필요한 교차 조회는 소유자·허용 열·권한·변경 영향을 명시한다. 발행/신고 같은 복합 명령의 원자성은 [8절](#consistency)에서 정한 효과를 기준으로 설계한다.

<a id="account"></a>

## 4. 계정·프로필·온보딩·설정

근거: [AUTH](FUNCTIONAL_SPEC/AUTH_ONBOARDING.md), [SOC-001](FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001), [SET](FUNCTIONAL_SPEC/SETTINGS_STATS.md), [온보딩 저장](../../FE/src/features/onboarding/onboardingSource.ts), [관심사 반영](../../FE/src/features/onboarding/OnboardingScreen.tsx), [프로필 검증](../../FE/src/features/profile/profileValidation.ts).

| 논리 객체 | 관계·핵심 내용 | 변경 주체·공개 범위·수명 |
| --- | --- | --- |
| AppUser | 서비스 내부 ID, unique Auth subject(검증한 Supabase 사용자 ID). Auth 사용자 1 → 0..1 AppUser, 서비스 이용 가능한 AppUser에는 이 subject 1개 연결 | 인증 검증 후 account가 동시 초기화를 하나로 수렴. Google/Apple 등 제공자 계정 ID, 로그인 이메일·이름은 이 subject나 앱 PK가 아님. 로그아웃은 삭제가 아님 |
| Profile | AppUser 1 → 1 Profile. 이름·소개·0..4개 대명사·선택적 프로필 Asset, 공개 About 메타데이터 | 본인 Save로 확정. 공개 작가 표시를 공통 참조. 가입 이름 40 UTF-16과 편집 이름 50 코드 포인트의 검증 맥락 유지 |
| OnboardingProgress | AppUser 1 → 0..1 진행. 신규 여부·시작 여부·단계·version·welcome/membership 표시 조건·알림 선택 | 계정 소유, 미완료 재개. 알림 선택 null은 미선택, enabled/denied/skipped와 구분. 완료로 유료 자격을 만들지 않음 |
| DisplayPreference / ReadingPreference | 사용자별 논리 singleton. 앱/본문 테마·서체·크기·타인 강조 표시 / 기본 설명 수준 | 미저장 시 명세 기본값을 반환할 수 있음. 전체 표시 snapshot의 버전과 기본 수준 저장을 구분. guest 값은 별도 로컬 영역 |
| ExternalConnection — 범위 제외·보관 | Facebook 전용 논리 객체를 현재 모델에서 제외 | 신규 테이블/API/관계를 만들지 않음. 일반 Auth 신원·AppUser 연결은 유지 |

**초안 선택:** 내부 AppUser ID와 unique `authSubject`를 분리한다. 인증 공급자 식별과 업무 참조가 결합되지 않고 부분 초기화 실패를 다룰 수 있으나 매핑 조회가 추가된다. 동일 UUID 사용안과 비교한 최종 PK/FK 형식은 물리 설계에서 확정한다. 이메일 일치에 의한 계정 병합·재연결은 도입하지 않는다. 보관 fixture의 작가 ID는 테스트/이관 매핑 대상이지 실제 Auth 계정을 확인했다는 근거가 아니다.

여러 로그인 수단이 **동일하게 검증된 Auth subject**로 돌아오면 같은 AppUser를 조회한다. subject가 다르면 이메일/이름만으로 합치지 않는다. 제공자별 identity와 그 연결 결과는 Auth/T01의 계약이며, AppUser와의 1:1 관계를 로그인 수단 한 개 제한으로 해석하지 않는다. Facebook 전용 ExternalConnection은 최신 범위 결정으로 제외했다.

온보딩 관심사 Next는 선택 토픽을 **Follow의 topic 관계**에 반영한 뒤 진행한다. 화면에서 고르는 임시 배열과 확정 Follow는 구분하지만 별도 영구 Interest 원본을 중복 생성하지 않는다. 현재 선택 카탈로그에 없는 기존 토픽 관계를 일괄 해제하지 않는다. 일부 관계 저장 뒤 오류가 나면 이미 확정한 관계를 보존하고 미완료 변경/단계를 재시도한다. Settings의 Your interests는 같은 관계를 즉시 변경한다. 기존 관계를 닫기/뒤로가기로 롤백하지 않는다. 프로필의 공개 멤버십 표시·memberSince/friendSince는 membership의 확인 데이터와 연결하고, Publication 표시 메타데이터를 개인의 유료 권한으로 사용하지 않는다.

<a id="content"></a>

## 5. 콘텐츠·발행·분류·파일

근거: [WRITING](FUNCTIONAL_SPEC/WRITING.md), [READING](FUNCTIONAL_SPEC/READING.md), [문서 구조](../../FE/src/features/editor/editorModel.ts), [초안/발행 저장](../../FE/src/features/editor/draftSource.ts), [발행 옵션](../../FE/src/features/editor/publishing.ts), [본문 종류](../../FE/src/features/article/types.ts), [토픽/큐레이션](../../FE/src/features/topics/types.ts), [보관 발행 흐름](<../../medium/flows/Home/Publishing a story/ANALYSIS.md>).

| 논리 객체 | 관계·핵심 내용 | 변경 주체·공개 범위·수명 |
| --- | --- | --- |
| Publication | 독립 공개 식별자·이름·소개·웹사이트·기존 표시 메타데이터. AppUser와 동일 타입이 아님 | 조회/팔로우/공유/발행 선택 대상. 생성·관리 UI는 이번 범위 밖 |
| PublicationWriteAccess | AppUser ↔ Publication의 N:M 작성 가능 관계 또는 동등한 권한 조회 계약 | content가 발행 직전 검사. FE 두 mock 후보를 전체 운영 사용자 권한으로 고정하지 않음. 권한 부여 UI·승인 단계는 추가하지 않음 |
| Topic / RelatedTopic | Topic ID·이름. Topic ↔ Topic 관련 연결 N:M, 방향·표시 순서를 보존 | 관련 칩은 부모/자식 분류가 아님. 공개 사전; 검색어 자체는 저장하지 않음 |
| Draft | AppUser 1 → 0..N Draft. 현재 문서 snapshot·단조 증가 version·schemaVersion·발행 옵션·수정 시각·편집 가능/종결 상태 | 소유자만 읽기/쓰기. 비어 있는 신규 편집 화면은 저장 행을 강제로 만들지 않음. 직접 삭제 명령 없음 |
| DraftTopic | Draft ↔ Topic N:M, 초안당 0..5개·중복 금지; Publication은 Draft당 0..1 | draft와 함께 저장. 선택 시트의 Save 전 임시값과 구분 |
| PublishReceipt | Draft 1 → 0..1 발행 확정 기록. 작성자·명령 ID·payload 비교 근거·확정 Story ID/시각 | content 소유, 동일 초안의 중복 발행/늦은 자동 저장 차단. 목록에서 초안을 제거해도 종결 근거 유지 |
| Story | 작성자 AppUser 1 → 0..N Story, Publication 0..1, visibility public/unlisted, memberOnly 표시·발행 시각·공개 본문 참조 | 사용자 발행 글·읽기 예시·원칙 글을 같은 읽기 대상 ID 계약으로 연결. 콘텐츠 종류에 따른 지원 기능 차이는 유지. 현재 발행 글 편집/삭제 명령 없음 |
| PublishedRevision | Story 1 → 1..N 공개용 불변 snapshot, 현재 공개 revision은 Story당 정확히 1개 | 현재 발행에서는 1개를 생성. 확장 가능한 관계가 재편집/버전 이력 UI 승인이라는 뜻은 아님. 제목·본문·schemaVersion·revision 식별/문서 version을 함께 보존 |
| LevelContent | PublishedRevision 1 → 0..N 수준별 설명 문단(paragraphs)·예시(example). `(revision, level)` 유일, level은 네 허용 값 | 공통 facts/interpretation은 공개 revision의 본문 데이터이고 수준별 설명/예시와 구분. 기존 수준별 예시는 네 값을 연결하되 일반 사용자 글에 네 버전 생성 강제 없음. AI 작업/나이 정보 생성 없음 |
| StoryTopic | Story ↔ Topic N:M. 현재 사용자 발행은 0..5개, publish 시 DraftTopic을 확정 관계로 연결 | 공개 검색/토픽 조회에 사용. Unlisted 검색 제외는 관계 삭제가 아니라 조회 권한/노출 조건 |
| DocumentReference | Draft 또는 PublishedRevision에 귀속한 이미지·멘션 occurrence, 위치·대상 ID·표시/출처 정보 | 같은 Asset/작가가 문서 여러 위치에서 참조될 수 있음. 각 occurrence는 정확히 한 문서 소유; 원문 범위 및 대상 검증 |
| Asset / AssetReference | 파일 식별·업로더/출처·준비 상태·크기·설명/크레딧. Asset 1 → 0..N 프로필/문서의 사용 관계; AssetReference는 그 사용 현황의 논리 투영 | Profile 사진 참조는 account, DocumentReference는 content가 원본 쓰기 소유. assets가 별도 확정 원본을 중복 수정하지 않음. 임시/Undo 참조 수명과 물리 파일 정리를 관리 |
| DiscoveryPlacement | 귀속 화면/토픽/공개 신원·추천 영역·순서와 글·작가·Publication·토픽·큐레이션 목록 참조 | 현재 Featured/Staff picks/추천 작가·Publication/고정 글 등 읽기 구성을 표현. 새로운 추천 학습 이벤트나 편집 관리자 UI를 뜻하지 않음 |
| Curation | Topic ↔ Curation N:M, Curation은 정확히 1개 공개 StoryList와 큐레이터 공개 신원을 참조 | 토픽의 See the full list와 기존 미리보기 글 순서를 연결. 미수록 글·카드 내용은 만들지 않음 |

```mermaid
erDiagram
    AUTH_SUBJECT ||--o| APP_USER : maps_to
    APP_USER ||--|| PROFILE : has
    APP_USER ||--o{ DRAFT : writes
    DRAFT ||--o| PUBLISH_RECEIPT : closes_with
    STORY ||--o| PUBLISH_RECEIPT : confirmed_by
    APP_USER ||--o{ STORY : authors
    PUBLICATION |o--o{ STORY : groups
    STORY ||--|{ PUBLISHED_REVISION : contains
    PUBLISHED_REVISION ||--o{ LEVEL_CONTENT : varies_by_level
    STORY ||--o{ STORY_TOPIC : classified_by
    TOPIC ||--o{ STORY_TOPIC : classifies
    PUBLISHED_REVISION ||--o{ DOCUMENT_REFERENCE : uses
    ASSET |o--o{ DOCUMENT_REFERENCE : image_target
```

그림의 `DOCUMENT_REFERENCE`는 이미지 또는 멘션 중 하나를 참조한다. 이미지이면 Asset, 멘션이면 AppUser가 필수이며 둘 다 없는 참조는 허용하지 않는다. 그림에는 공개 문서 쪽 관계만 그렸으며 Draft도 같은 참조 규칙을 적용한다.

**본문 버전의 기준:** 발행 revision은 공통 본문·수준별 표현을 한 공개 묶음으로 식별하는 기본안이다. 구절의 `contentVersion`은 글·revision·선택한 표현(일반 본문 또는 level)을 정확히 구분한다. UTF-16 범위는 해당 표현의 평문 투영 기준이며 다른 수준/버전에 임의로 적용하지 않는다. 현재 읽기 사진/구분선 경계를 넘는 선택과 원칙 글 개인 하이라이트 미지원은 그대로다.

[설명 타입](../../FE/src/features/article/explanationTypes.ts)의 `paragraphs`와 `example`, [본문 타입](../../FE/src/features/article/types.ts)의 공통 facts/interpretation을 함께 보존한다. 구절을 지원하는 본문은 [selectionDocument](../../FE/src/features/highlights/selectionDocument.ts)의 문단 연결·선택 가능 경계와 같은 기준 텍스트를 서버와 FE가 공유해야 한다. 현재 문단 사이는 두 줄바꿈이고 선택 버전은 문단 텍스트와 selectable 경계 모두를 반영한다. 같은 화면 문장이라도 정규화/줄바꿈/경계가 달라졌다면 이전 범위를 재사용하지 않는다. 범위는 서로게이트 쌍 중간을 끊지 않고 텍스트와 정확히 일치해야 한다. JSON으로 만든 현재 버전 문자열을 영구 PK로 강제하지 않으며, 서버 버전 표현으로 바꾸더라도 이 동등성 검증을 유지한다.

**저장 형태의 기본안:** 서식 블록·mark·본문 등 한 번에 읽고 저장하는 문서는 검증된 JSON 문서 payload 후보로 두되 관계 ID·이미지/멘션 참조·토픽·소유자·공개 범위·version은 검증 가능한 관계/필드로 드러낸다. JSONB 여부는 물리 설계에서 결정하며 JSON과 참조 투영을 함께 저장할 경우 동일 commit의 일관성을 보장한다. 매 600ms 자동 저장마다 영구 Revision 행을 무한히 쌓는 안은 채택하지 않는다. Draft는 최신 저장본, PublishReceipt는 종결 근거, PublishedRevision은 공개 snapshot이다.

발행 확정 시 기존 편집 Draft의 문서/옵션과 같은 Story·revision·토픽·확정 참조를 만든 뒤 편집 가능 상태를 끝낸다. 이 관계는 **Draft당 최대 1개 Story**로 수렴한다. 기존 보관 콘텐츠는 우리 편집 Draft를 거치지 않았을 수 있으므로 Story의 원초안/receipt는 0..1이다. 참조 이미지가 준비되지 않았을 때 공개 성공으로 처리하지 않는다. 늦은 자동 저장·응답 유실 재시도는 종결 기록을 확인하며 새 Draft나 Story를 만들지 않는다.

초안 목록에서 제거하는 것과 DB에서 모든 초안 식별 근거를 삭제하는 것은 다르다. 기본안은 종결된 Draft의 ID·소유자·version·종결 상태와 receipt 연결을 보존하는 것이다. 공개 snapshot으로 옮긴 편집 payload의 중복 보관/정리 여부는 물리 설계에서 정한다. 따라서 ERD의 receipt→Draft 필수 관계와 초안 목록에서의 제외가 모순되지 않는다.

AssetReference를 저장해 조회를 빠르게 하더라도 Profile/DocumentReference에서 재구축할 수 있는 투영으로 관리한다. 참조 추가와 파일 정리가 경쟁할 때 최신 확정 사용 관계·제출 중 참조·편집 Undo 보유를 확인하고 정리하며, 오래된 참조 수 0만으로 삭제하지 않는다. 파일 읽기는 업로더 ID만으로 판정하지 않고 해당 프로필/문서의 현재 접근 범위를 따른다. 공개 글의 사진은 허용된 독자가 읽고, 초안/개인 자료는 URL을 안다는 이유로 노출하지 않는다. 버킷·서명 URL·임시 참조 계약은 T02/T06에서 정한다.

<a id="library"></a>

## 6. 개인 읽기·목록·공개 목록

근거: [LIBRARY](FUNCTIONAL_SPEC/LIBRARY.md), [READING](FUNCTIONAL_SPEC/READING.md), [소유 목록 타입](../../FE/src/features/bookmarks/listTypes.ts), [공개 목록 타입](../../FE/src/features/public-lists/types.ts), [보관 Library](../../medium/flows/Library/ANALYSIS.md).

| 논리 객체 | 관계·핵심 내용 | 변경 주체·공개 범위·수명 |
| --- | --- | --- |
| StoryList | 소유자 정확히 1개: AppUser 또는 Publication. kind reading/custom, 제목·설명·public/private·version | 개인 생성/수정은 본인 AppUser 목록. Publication 목록은 현재 공개 카탈로그 조회만 지원하며 편집 권한을 자동 부여하지 않음 |
| ListItem | StoryList 1 → 0..N 항목, 각 항목은 Story 1개. `(list, story)` 유일, 목록 내 순서·선택적 note | 소유자가 추가/제거/순서/메모 변경. 한 Story는 여러 목록에 속할 수 있고 메모는 목록별 독립 |
| SavedList | AppUser ↔ 타인 공개 StoryList N:M, `(user, list)` 유일 | 비소유자의 목록 전체 저장. ListItem 복사/내 Reading list 추가와 다름. private/삭제 시 저장 관계 철회; 재공개해도 자동 복원 안 함 |
| Highlight | AppUser 1 → 0..N, Story 및 정확한 본문 표현 버전·UTF-16 start/end·일치 텍스트·저장 당시 제목/작가명·저장 시각 | 본인 강조. 다른 사람 강조 표시 설정과 구분. 동일 소유자/글/버전/범위의 반복 저장은 한 강조로 수렴하며 기존 내용/시각 보존. 표시용 제목/작가명은 소유자 식별 키가 아님 |
| ReadingHistory | `(user, story)`별 최근 방문 0..1, lastVisitedAt | 본인 조회/삭제. 재방문 갱신, 삭제 후 새 방문 가능. 원문 불가 시 제목을 숨기되 이력 삭제는 가능. 삭제 Undo 없음 |
| HistoryMutationBoundary | 사용자 전체 clear 세대와 필요한 글별 방문/삭제 판정 근거의 논리 값. ReadingHistory가 0개여도 이전 명령을 식별할 수 있어야 함 | library 소유. 삭제 이전 방문 재전송과 삭제 이후 새 방문을 구분하고, 같은 삭제 재전송이 새 방문까지 재삭제하지 않게 함. 별도 테이블 여부·실제 수명은 T04/T08 |

```mermaid
erDiagram
    APP_USER |o--o{ STORY_LIST : user_owner
    PUBLICATION |o--o{ STORY_LIST : publication_owner
    STORY_LIST ||--o{ LIST_ITEM : contains
    STORY ||--o{ LIST_ITEM : appears_in
    APP_USER ||--o{ SAVED_LIST : saves
    STORY_LIST ||--o{ SAVED_LIST : saved_by
    APP_USER ||--o{ HIGHLIGHT : marks
    STORY ||--o{ HIGHLIGHT : has_reference
    APP_USER ||--o{ READING_HISTORY : visits
    STORY ||--o{ READING_HISTORY : visited_as
```

StoryList의 두 소유 관계는 **XOR**다. 양쪽 소유자가 모두 있거나 모두 없는 목록은 허용하지 않는다. Reading list는 AppUser 소유로만 사용자당 논리적으로 하나이며 비공개다. 이름/설명 편집·공개 전환·목록 자체 삭제는 금지하지만 **글 추가/제거·항목 메모/순서 변경은 본인에게 허용**한다. 최초 조회 시 가상 기본 목록을 반환할지 초기화 시 저장할지는 구현 선택이며, 저장된 기본 목록은 사용자당 최대 하나여야 한다. 현재 FE의 고정 문자열 `reading-list`는 사용자 간 동일 DB PK로 쓰지 않는다.

[ownedPublicList](../../FE/src/features/public-lists/ownedPublicList.ts)는 `(userId, listId)`를 방문자용 ID로 변환해 **같은 소유 목록의 공개 투영**을 만든다. 서버에서는 소유자용 목록과 공개 투영을 같은 StoryList로 연결하며 별도 복사본을 만들지 않는다. 같은 로컬 listId를 가진 A/B 목록은 서로 다른 대상이다. SavedList·박수·Discussion·공유·알림·다운로드 모두 이 동일성 매핑을 사용하고, 요청의 owner와 실제 소유자를 대조한다. FE의 별칭 형식을 그대로 DB PK로 채택할지는 별도 선택이다.

북마크 표시는 **본인 모든 ListItem의 합집합에서 파생**한다. 별도 Bookmark 원본 boolean을 두지 않는다. Save to는 바뀐 목록 소속만 제출하며 관계 변경을 다른 목록의 최신 상태로 덮어쓰지 않는다. 일반 목록 이름의 정규화·중복 금지는 소유자 범위에서 적용하고, 이름 60/설명 280 코드 포인트와 상한 없는 현재 note를 혼동하지 않는다.

[SaveToListSheet](../../FE/src/features/bookmarks/SaveToListSheet.tsx)는 바꾼 목록별로 명령을 시작하고 닫는다. 여러 목록 중 일부 실패 시 성공한 다른 목록을 되돌리지 않고 실패 대상만 재시도한다. 목록 한 개의 소속/메모/순서 변경은 일관되게 확정하되 전체 Save to를 무조건 하나의 all-or-nothing 트랜잭션으로 바꾸지 않는다. 시트 안에서 이미 생성한 목록도 미제출 선택을 취소했다고 삭제하지 않는다.

개인 Highlight를 타인에게 그대로 공개하는 관계는 만들지 않는다. 현재 타인 강조 표시는 [원본 본문 데이터](../../FE/src/features/article/data/referenceArticleContent.ts)의 `block.highlight`를 [본문 화면](../../FE/src/features/article/ReferenceArticleView.tsx)이 표시 설정에 따라 보여주는 경로다. 이 보관 표시 데이터와 계정 소유 Highlight는 다른 원본이며, 표시 off는 본인 강조를 삭제/숨김 처리하지 않는다. 실제 사용자 강조를 수집해 공개 인기 구절을 만드는 새 집계 정책도 이번 설계에 추가하지 않는다.

개인 강조의 인용·제목·작가명은 [HighlightList](../../FE/src/features/highlights/HighlightList.tsx)가 사용하는 저장 내용이다. [현재 source](../../FE/src/features/highlights/data/createMockHighlightSource.ts)는 본인의 저장 내용을 읽고, 새 저장에만 원문 접근을 검사한다. 이후 작가 차단만으로 개인 강조를 제거/비노출 처리하지 않으며 원문 이동과 새 선택은 현재 권한·버전을 별도로 확인한다. 제목/작가명은 저장 시 확인한 원본에서 구성하고 권한 판단용 author ID와 혼용하지 않는다. 같은 범위의 제거→재저장에서는 범위 기반 ID만으로 저장 세대를 구분할 수 없으므로 이전 삭제의 명령 영수증과 version 경계를 보존한다. 실제 키/수명은 T04/T08이며, 이번 범위에 없는 발행 후 삭제·공개 철회에 대한 별도 인용 보존 정책을 확정하지 않는다. [API 대조에 따른 재검토](../../TODO/DATA_MODEL_CHECKLIST.md#api-outline-fifth-review)를 따른다.

항목 제거 Undo의 임시 snapshot은 해당 계정·목록·제거 명령과 note/인접 항목/위치를 포함한다. 복구는 현재 접근/목록 존재를 확인하고 다음 항목 앞→이전 항목 뒤→이전 index의 순서로 중복 없이 삽입한다. 삭제된 **목록 전체**나 물리 삭제한 오프라인 파일을 복구하는 명령이 아니다. 서버가 클라이언트의 임의 복구 snapshot을 신뢰하지 않도록 제거 영수증 또는 검증 가능한 복구 자료를 둘지는 API 상세 설계에서 정한다.

목록 삭제는 원문 Story·작성자의 프로필을 지우지 않는다. 해당 항목/메모와 SavedList는 더 이상 조회/복구 대상으로 남기지 않고, 목록의 토론/박수/신고 기록은 공개 접근을 막는다. 이 연결 기록을 실제로 언제 purge할지는 보존 계약에서 정한다. ReadingHistory 삭제도 통계 측정 원본·다른 개인 관계 삭제로 확장하지 않는다.

**API 대조 보완:** [방문/삭제 후보](API_OUTLINE/LIBRARY.md#api-lib-020)는 FE 전체 이력 snapshot 저장을 서버에 그대로 복제하지 않는다. 동일 방문 operation의 재전송, 실제 새 방문, 개별 삭제, 전체 clear의 확정 경계를 구분한다. HistoryMutationBoundary는 삭제 뒤에도 필요한 중복/순서 판정을 보존하는 논리 근거이며 전체 읽기 이력을 영구 보존하는 모델이 아니다. 계정 세대·글별 tombstone·명령 결과 등 구현 대안을 T04/T08에서 비교하고 같은 사용자/같은 글/같은 삭제 경계에 결속한다. API 상세 설계에서 보존 수명을 정하기 전에 근거를 지워 과거 요청을 새 방문으로 인정하지 않는다. [재개·재검토 근거](../../TODO/DATA_MODEL_CHECKLIST.md#api-outline-review)를 따른다.

원문을 조회할 수 없어도 남겨야 하는 읽기 이력·알림·신고의 참조를 함께 고려한다. 기본안은 최소한의 대상 식별 근거를 보존하고 unavailable 투영을 반환하는 방식이며, Story의 본문/작성자 정보를 임의 노출하거나 참조 행을 일괄 cascade하지 않는다. 대상 보존과 실제 FK의 삭제 동작은 물리 설계에서 맞춘다. 이는 사용자용 발행 글 삭제 기능을 새로 만드는 결정이 아니다.

<a id="community"></a>

## 7. 관계·박수·댓글·신고

근거: [SOCIAL](FUNCTIONAL_SPEC/SOCIAL.md), [DISCOVERY](FUNCTIONAL_SPEC/DISCOVERY.md), [관계 타입](../../FE/src/features/community/types.ts), [응답 타입](../../FE/src/features/responses/types.ts), [응답 변경](../../FE/src/features/responses/data/createMockResponseSource.ts).

| 논리 객체 | 관계·핵심 내용 | 변경 주체·공개 범위·수명 |
| --- | --- | --- |
| Follow | AppUser → writer(AppUser)/Publication/Topic의 종류별 N:M, `(follower, kind, target)` 유일 | 팔로우한 계정 소유. 작가 관계만 writerEmailEnabled 가능, 처음 off. Unfollow는 그 수신 선택도 해제. 전역 이메일 off·차단·음소거는 Follow 삭제 아님 |
| Mute / Block / HiddenStory | Mute 대상 writer/Publication, Block 대상 writer, HiddenStory 대상 Story; 각각 `(actor, typed target)` 유일 | 개인 제어. Block은 본인 금지. Mute는 직접 접근 금지와 다름. HiddenStory만 해당 Show less Undo로 제거 |
| ClapContribution | `(actor, article 또는 list)`별 0..50 기여. 총수는 유효 기여의 합 | 한 번 누르기는 증가, Undo는 내 기여 전체 0. 댓글 반응 on/off와 다른 모델. 새 누름과 같은 누름의 재전송을 구분 |
| Discussion | Story 또는 StoryList 정확히 하나에 연결, 대상당 논리 1개. 상태 open/closed/hidden | 토론 관리권은 대상 소유 관계에서 판정. 저장 행이 없으면 open 기본 가능. 임의의 소유자 ID를 제출해 관리권을 얻지 못함 |
| Response | Discussion 1 → 0..N. 작성자 1, parent Response 0..1, body·작성/수정 시각·삭제 상태·개별 숨김·정렬 근거 | 작성자 본문 수정/삭제와 토론 소유자의 숨김/상태 변경을 구분. 부모는 같은 Discussion에 있어야 하며 순환 금지 |
| ResponseQuote | Response 1 → 0..1 인용. Story·본문 버전·start/end·인용문 | 제출 전에 제거 가능, 응답 편집은 인용을 바꾸지 않음. 응답 삭제 시 제거. 글 구절 인용을 다른 목록/글의 인용으로 바꿔 끼우지 않음 |
| ResponseReaction | `(actor, response)`별 on/off 관계 | 본인·삭제·숨김 응답에는 새 반응 불가. 개인 반응과 총수 구분; 응답 삭제 후 유효 반응/집계로 노출하지 않음 |
| Report | 신고자 1, 대상 정확히 1개(article/writer/list/response), 선택적 대상 작성자, 응답이면 소속 글/목록 참조 필수, 사유·추가 설명·접수 시각·명령 식별·해당 신고의 차단 결과 | 신고자/처리 책임에만 제한 공개. 본인 대상 금지. Also block은 작가가 식별될 때만 함께 확정. 접수가 자동 삭제/제재를 뜻하지 않음 |

```mermaid
erDiagram
    STORY |o--o| DISCUSSION : article_target
    STORY_LIST |o--o| DISCUSSION : list_target
    DISCUSSION ||--o{ RESPONSE : contains
    APP_USER ||--o{ RESPONSE : writes
    RESPONSE |o--o{ RESPONSE : parent_of
    RESPONSE ||--o| RESPONSE_QUOTE : quotes
    RESPONSE ||--o{ RESPONSE_REACTION : receives
    APP_USER ||--o{ RESPONSE_REACTION : reacts
```

Discussion의 대상도 XOR다. 그림의 0..1은 저장 행의 선택 여부이며 접근 가능한 대상의 토론 조회는 논리 기본 상태를 반환할 수 있다. 답글은 자기 참조로 모델링하고 자료에 없는 한 단계 제한을 새로 만들지 않는다. 새 답글의 **직접 부모**는 같은 토론의 비삭제·비숨김 응답이어야 한다. 삭제된 조상 아래에 보존된 정상 자식은 다른 권한 조건을 만족하면 답글 대상이 될 수 있다. 개별 hidden과 그 하위는 일반 목록에서 제외하며, 조회자=토론 소유자인 경우 그 조회자가 차단한 작성자/하위를 해당 조회자에게만 가린다. 소유자의 개인 Block을 다른 독자에게 전역 숨김으로 적용하지 않는다. 쓰기 시 상위 대상·직접 부모 작성자의 행위자별 Block을 검사하고, 행위자가 토론 소유자이면 조상 작성자의 Block도 검사한다. 근거는 [responseVisibility](../../FE/src/features/responses/responseVisibility.ts)와 [응답 source](../../FE/src/features/responses/data/createMockResponseSource.ts)이며 API의 [조회](API_OUTLINE/COMMUNITY.md#api-com-011)·[작성](API_OUTLINE/COMMUNITY.md#api-com-014)에서 같은 경계를 사용한다.

응답 삭제는 body/quote를 제거하고 삭제 자리로 전환한다. 자식이 있으면 **작성자 표시가 남은 자리 아래 타인 답글 유지**, 없으면 화면에서 제외한다. 전체 답글 cascade 삭제나 무조건 익명화는 현재 계약과 다르다. 자식이 없는 삭제 행을 즉시 물리 삭제할지는 재시도/알림 참조/보존 계약과 함께 결정한다. 개별 숨김과 토론 hidden은 데이터 삭제가 아니며, closed는 기존 읽기를 유지하고 새 작성/편집을 막는다.

박수·응답 수·팔로워 수·Saved 수는 원본 관계에서 계산하거나 검증 가능한 집계로 유지한다. FE의 baselineClaps/capturedStoryCount/uncapturedCount/표시용 followers 문자열을 실제 사용자 기여 행이나 상세 응답으로 만들어 채우지 않는다. Relevant 정렬의 relevance는 순위 입력의 의미와 생성 책임을 T05에서 정하되 명세의 본인 루트 우선·시간·ID 순서를 유지한다.

응답 신고는 [ReportTarget](../../FE/src/features/moderation/types.ts)의 `parent(kind, id)`와 Response가 속한 Discussion의 대상이 일치해야 한다. writerId도 서버가 확인한 작성자와 대조하며, Publication 소유 목록을 임의의 개인 작가로 바꾸어 차단하지 않는다. 신고 당시의 선택적 차단 결과(현재 FE의 blockedWriterId)를 기록해 후일 Unblock해도 당시 접수 결과를 현재 Block 상태로 바꿔 설명하지 않는다. 같은 신고 명령 재시도는 기존 접수 결과를 재확인하며 새로 차단을 덧실행하지 않는다.

<a id="consistency"></a>

## 8. 함께 확정할 효과와 참조 무결성

아래는 명령별 **일관성 조건과 확정 경계**다. 발행·신고+차단처럼 함께 성공해야 하는 DB 변경과, 온보딩·Save to처럼 먼저 확정된 일부 결과를 보존하는 여러 명령의 흐름을 구분한다. 세부 lock·SQL·transaction isolation·outbox 테이블은 이후 설계한다. 하나로 확정해야 하는 DB 복합 명령은 조정 application service가 트랜잭션을 소유하고 참여 책임의 공개 기능을 호출하는 기본안이다. 참여 책임끼리 순환 호출하거나 타 책임 Repository를 직접 쓰지 않는다.

| 명령/변화 | 함께 맞아야 하는 결과 | 중복·충돌·외부 경계 |
| --- | --- | --- |
| 계정 초기화 | unique authSubject의 AppUser·프로필 제공 | Auth 성공/앱 생성 실패 재시도 시 1개로 수렴. Auth HTTP는 DB rollback 대상 아님 |
| 관심사 Next | 선택한 토픽 Follow 확정 뒤 OnboardingProgress 진행 | 진행 저장 실패 시 이미 확정된 관계를 취소하지 않음. 재시도는 같은 관계/단계로 수렴 |
| 초안 저장/발행 | 저장 version 일치, 공개 snapshot·옵션·receipt·초안 종결 일치 | 동일 명령/동일 payload 재조회, 다른 payload 충돌. 종결 후 save 거부. 이미지 외부 준비는 별도 |
| Save to/목록 변경 | 목록 한 개의 소속과 note/순서·version 일치; 여러 목록은 개별 확정 | 바꾸지 않은 소속·이미 성공한 다른 목록 보존. 재정렬은 현재 항목 순열 검사. 오래된 snapshot으로 최신 note/목록 부활 금지 |
| 목록 private/삭제 | 즉시 접근 철회 및 SavedList 무효화, 재공개 시 과거 저장 미복원 | 읽기 시 최신 공개 상태 검사. 대량 정리가 지연돼도 과거 저장의 자동 복원이 불가능하도록 삭제 또는 공개 세대 검증 |
| Unfollow | Follow 해제와 작가 이메일 선택 해제 | 전역 이메일 off와 구분. 차단된 기존 대상 Unfollow 허용 |
| 박수 증가/전체 취소 | 내 기여 0..50과 총수 일치 | 증가 명령 중복은 한 효과. 별도 새 누름은 별도 효과; 증가를 단순 set true로 바꾸지 않음 |
| 댓글 삭제/숨김/상태 변경 | 표시 가능한 본문·인용·반응·자식·집계의 계약 일치 | 삭제와 답글 생성 경쟁 시 부모 상태 재검사. 소유자/작성자 권한 교차 검사 |
| 신고+Also block | 신고 접수와 요청한 Block의 확정 결과 일치 | 일부 성공을 전체 성공으로 응답하지 않음. 같은 신고 명령의 재전송만 중복 제거 |
| 구독 결과 반영 | 검증 거래·소유자·상품/주기·Subscription·현재 자격 일치 | 공급자 HTTP/결제는 DB와 원자적이지 않음. 결과 불명과 중복/역순 이벤트 재조정 |
| 설정 저장 | 표시 설정은 전체 snapshot 버전, 알림은 필드별 변경/버전 | 하나의 전역 설정 JSON 덮어쓰기로 독립 변경을 유실시키지 않음 |
| 알림 읽음/발송 | 읽음은 수신자+알림, 발송은 수신자+이벤트+채널/기기의 중복 범위 | 목적지 실패를 읽음으로 기록하지 않음. 외부 전달 성공과 DB 기록 실패의 재조정 필요 |

**다형 참조:** `(kind, id)` 문자열만 두고 참조가 있다고 간주하지 않는다. 대상 종류별 FK/연관 테이블 또는 제약된 참조 구조 중 하나를 물리 설계에서 선택한다. 소유자 XOR, Discussion 대상 XOR, 부모의 동일 Discussion, 구절의 동일 Story/본문 표현, notification의 목록 owner 일치, 거래의 계정 연결을 검증한다. 논리 ERD의 범용 대상은 물리 무결성 검토를 생략하는 장치가 아니다.

**같은 대상/소유자라는 제약:** Story의 현재 공개 revision은 반드시 그 Story의 revision이어야 한다. PublishReceipt의 Draft 소유자·발행 명령 주체·Story 작성자는 같고, 확정 문서/옵션/version도 같은 발행 입력에 대응해야 한다. DocumentReference는 Draft 또는 PublishedRevision 중 정확히 하나에 속하고, image/mention의 대상도 종류에 맞는 하나를 참조한다. 구절 인용 응답은 그 인용 Story의 Discussion에 속해야 하며 다른 글/목록의 토론으로 바꿔 넣지 않는다. 단순히 각 ID가 따로 존재한다는 것만으로 이 조건을 충족하지 않는다.

**명령/이벤트 기록:** 발행·구매·외부 발송처럼 응답 유실이 중요한 경로는 소유 책임 안에 결과/중복 근거를 둔다. 모든 조회·토글에 범용 Command 테이블을 강제하지 않는다. idempotency 범위는 주체+명령 종류+명령 ID, payload 비교 근거·확정 결과를 포함하며 자연 unique 관계로 충분한 set 명령은 그 제약을 활용한다. 보존 기간을 정하지 않은 상태에서 즉시 영수증을 지워 중복 방지를 무효화하지 않는다.

현재 FE의 로컬 증가 commandId/requestId와 세션 scope는 앱 재실행 뒤에도 전역 유일하다고 보장된 값이 아니다. 서버 연동 명령 ID는 필요한 계정/명령/세대 범위 안에서 충돌하지 않게 발급하고, 같은 논리 명령의 재전송에는 같은 값을 유지해야 한다. `membership-1`이나 화면의 숫자 1을 그대로 영속 멱등 키로 재사용하지 않는다. 목록의 소유자별 ID와 마찬가지로 기존 FE 식별자의 범위를 확인한 뒤 매핑하며, 실제 키 형식은 API/물리 설계에서 정한다.

<a id="membership"></a>

## 9. 멤버십·구매·구독·혜택

근거: [MEMBERSHIP](FUNCTIONAL_SPEC/MEMBERSHIP.md), [현재 구독 타입/혜택](../../FE/src/features/membership/types.ts), [기술 인계 T03](FUNCTIONAL_SPEC/COMMON.md#design-handoff).

| 논리 객체 | 관계·핵심 내용 | 변경 주체·공개 범위·수명 |
| --- | --- | --- |
| ProductOffer | Member/Friend·monthly/annually 조합과 제공자 상품 ID·플랫폼/환경·지역/통화·공급자 확인 가격의 연결 | 서버가 확인한 판매 대상. Free는 구입 거래를 만들지 않는 자격 상태. 캡처 금액은 실제 판매가로 등록하지 않음 |
| PurchaseOperation | AppUser 1 → 0..N 구매 명령. 선택 상품/주기·requestId·검증용 snapshot·진행/결과 불명/확정 결과, 결과 거래 0..1 | 소유 계정만 조회. 화면 choosing/success/welcome과 구분. 같은 명령 재시도로 새 청구를 만들지 않음. 별도 요청도 검증 후 동일 거래 결과를 참조할 수 있음 |
| VerifiedTransaction | 공급자+환경+거래 ID로 식별하는 검증된 사실. 소유 AppUser 1, 상품 1, 효력/확정 시각·거래 연결 근거. 이 거래를 결과로 확인한 PurchaseOperation은 0..N | membership만 공급자 검증 뒤 반영. 최초 청구를 시작한 원래 명령 0..1과 이후 확인 요청들을 구분. 복원/자동 갱신에는 현재 앱 구매 명령이 없을 수 있음 |
| Subscription | AppUser 1 → 0..N 구독 이력/구독 계열. 공급자 구독 식별·등급/주기·확인 상태·유효 구간 | 여러 공급자/복원 이력을 저장할 수 있으나 현재 권한 응답은 일관된 한 계정 자격으로 계산. 임의 중복 청구 허용 의미가 아님 |
| ProviderEvent | 검증 대상 공급자 이벤트 ID·수신/검증/적용 상태·거래/구독 연결·재처리 근거 | 중복/역순 수신 가능. 하나의 거래에 여러 이벤트, 이벤트는 처리 전 연결이 없을 수도 있음. 비밀 영수증을 일반 로그에 노출하지 않음 |
| EntitlementView | 확인된 Subscription/거래에서 계산한 현재 free/member/friend·허용 혜택·판정 기준 | 독립적으로 수정하는 또 하나의 구독 원본이 아님. 캐시를 두면 근거 version/효력 시각과 재검증 필요 |
| MembershipAccount | AppUser당0..1 구매자 binding·동기화 세대·자격 version | 영역4 MEM-07. Auth 계정/이메일 복제 없이 공급자 소유 검증과 계정별 처리를 직렬화 |
| SubscriptionItem | Subscription의 현재/예약 상품·검증 효력 구간 | 영역4 MEM-08. 과거 거래 이력과 현재 항목을 구분하며 예정 변경으로 현재 혜택을 덮지 않음 |
| MembershipReconciliation / ReconciliationItem | 본인 조정 명령과 증거/알려진 구독별 결과 | 영역4 MEM-06/09. 부분 성공·계정 불일치·unknown을 따로 보존하며 복원이 새 구매를 만들지 않음 |

```mermaid
erDiagram
    APP_USER ||--o{ PURCHASE_OPERATION : initiates
    PRODUCT_OFFER ||--o{ PURCHASE_OPERATION : selects
    VERIFIED_TRANSACTION |o--o{ PURCHASE_OPERATION : resolves_to
    APP_USER ||--o{ SUBSCRIPTION : owns
    SUBSCRIPTION ||--o{ VERIFIED_TRANSACTION : supported_by
    PRODUCT_OFFER ||--o{ VERIFIED_TRANSACTION : purchased_as
    SUBSCRIPTION |o--o{ PROVIDER_EVENT : signals
    APP_USER ||--o| MEMBERSHIP_ACCOUNT : binds
    SUBSCRIPTION ||--o{ SUBSCRIPTION_ITEM : current_or_scheduled
    PRODUCT_OFFER ||--o{ SUBSCRIPTION_ITEM : identifies
    APP_USER ||--o{ MEMBERSHIP_RECONCILIATION : requests
    MEMBERSHIP_RECONCILIATION ||--o{ RECONCILIATION_ITEM : contains
    SUBSCRIPTION |o--o{ RECONCILIATION_ITEM : resolves
```

한 PurchaseOperation의 확정 결과 거래는 최대 하나이고, 같은 VerifiedTransaction은 여러 요청의 결과가 될 수 있다. VerifiedTransaction은 구독 계열 하나에 귀속하는 기본안이다. [현재 구매 session](../../FE/src/features/membership/createMembershipSession.ts)은 재시도마다 새 requestId를 만들고 [mock source](../../FE/src/features/membership/createMockMembershipSource.ts)는 같은 현재 등급/주기 요청에 기존 확정 기록을 반환할 수 있다. 따라서 요청 ID와 거래 ID를 같은 키로 간주하거나 거래당 결과 요청을 하나로 제한하지 않는다. 최초 구매 요청과 확정 기록의 requestId를 보존하면서 새 요청의 확인 결과를 연결한다.

동일 명령 ID/다른 payload는 충돌이고, 다른 명령 ID/같은 거래는 계정·상품·주기·확정 근거가 일치할 때 같은 결과로 수렴한다. 등급/주기만 같다는 이유로 검증 없이 새 실제 거래를 기존 거래에 합치는 것은 아니다. pending 구독을 저장할 경우 검증 거래가 0개일 수 있으며 **유료 자격에는 검증 근거가 반드시 필요**하다. 영역4에서 ProviderEvent는 선택 구독 참조와 동기화 세대로 연결하는 방식을 택했다. 거래와 이벤트를 반드시1:1로 연결하는 FK/별도 join 원본은 두지 않는다. 원문 처리 뒤에도 ID/hash/확인 사실과 재처리 근거를 보존한다.

갱신·복원·환불 등을 과거 PurchaseOperation의 화면 재시도로 만들지 않는다. 제공자의 동일 거래는 같은 계정 소유로 수렴하고, 다른 계정이 재사용하면 자동 이전하지 않는다. latest UI 응답 시각이 아니라 검증된 공급자 상태/효력 순서로 최종 자격을 계산한다. 구독 해지 요청, 유효기간 종료, 환불을 같은 즉시 Free 전환으로 단순화하지 않는다. T03의 상태·소유·복수 구독 합집합은 [영역4 상세](DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement)로 구체화했고 실제 판매 설정/스토어 실행은 잔여로 구분한다.

혜택 관계: Member/Friend는 듣기·오프라인, Friend는 커스텀 아이콘, 회원 전용 글 Friend Link는 **작성자 본인 또는 Friend**다. 공개 글은 일반 링크다. 버튼 표시와 실행 시점 모두 현재 자격을 검사한다. 회원 전용 표시만으로 지금 없는 열람 횟수·새 paywall·작가 정산 테이블을 도입하지 않는다.

<a id="sharing"></a>

## 10. 공개 링크·Friend Link

근거: [SHARING](FUNCTIONAL_SPEC/SHARING.md), [공유 대상 타입](../../FE/src/features/sharing/types.ts).

| 논리 객체/값 | 관계·핵심 내용 | 변경 주체·공개 범위·수명 |
| --- | --- | --- |
| ShareAddress | Story/작가/Publication/Topic/공개 StoryList의 종류+ID와 허용된 주소 규칙 | 일반 URL은 대상에서 도출 가능하며 공유 버튼마다 저장 행 불필요. written/article 표현은 같은 Story를 식별하도록 매핑 |
| FriendLinkGrant | 발급 AppUser 1, 대상 Story 1, 실제 검증 가능한 링크 식별과 발급 자격 근거 | sharing 소유. 수신자가 발급자의 계정 권한을 갖는 것이 아니라 해당 글 접근을 검증. 실제 토큰/서명 방식은 T07 |
| QuoteShareValue | 원문 Story·본문 표현 버전·UTF-16 범위·텍스트 | 요청/카드 임시값. 새 댓글 제출 시 ResponseQuote로 저장되며 공유 자체는 댓글을 만들지 않음 |
| ShareImageFile | 렌더링 결과의 임시 파일과 OS 보관함/다운로드 결과 | 임시 파일 해제와 사용자가 저장한 사본의 수명이 다름. 이번 서버 DB에 공유 색상/캡처 이력 강제 없음 |

FriendLinkGrant는 검증 가능한 권한 근거의 논리 모델이다. DB 행을 이용할지 서명된 데이터와 발급 근거를 결합할지는 상세 설계에서 비교한다. 자료에 없는 만료 일수·회수 화면·구독 만료 후 기존 링크 처리 정책을 임의로 추가하지 않는다. 현재 `preview=friend`는 실제 토큰이 아니다.

일반 링크/Friend Link 모두 대상의 현재 존재·공개 범위·차단 등 접근 계약을 적용한다. Unlisted는 직접 읽을 수 있지만 피드/검색/타인 프로필 목록에는 노출하지 않는다. private 목록과 Draft는 링크 보유만으로 열리지 않으며 소유자라도 현재 공유 기능이 금지하는 private 대상을 공유 대상으로 만들지 않는다.

<a id="notifications"></a>

## 11. 알림·수신 선호·기기 등록·Digest

근거: [NOTIFICATIONS](FUNCTIONAL_SPEC/NOTIFICATIONS.md), [알림 타입](../../FE/src/features/notifications/types.ts), [Digest 타입](../../FE/src/features/digest/types.ts).

| 논리 객체 | 관계·핵심 내용 | 변경 주체·공개 범위·수명 |
| --- | --- | --- |
| NotificationPreference | 사용자별 푸시 항목·활동 tailored/all/off·이메일 master/세부 수신·Digest 빈도·이메일 빈도 | 소유자만 변경. 항목별 독립 저장. 마지막 두 빈도는 각각 daily/weekly/off이며 하나로 합치지 않음 |
| DeviceRegistration | 설치 식별자·플랫폼·전송 토큰 참조·현재 수신 계정 0..1·등록/권한 확인 상태 | AppUser 1 → 0..N 활성 등록. 계정 전환/로그아웃 시 이전 계정 대상 발송을 막고 연결 재조정. OS 실제 권한은 기기 원본 |
| Notification | recipient AppUser 1, actor AppUser 1, eventId·발생 시각·읽음 시각(미읽음 null)·종류·허용 대상 참조 | 수신자·행위자·대상 소유자를 구분. `(recipient, eventId)` 중복 금지. 같은 이벤트가 여러 수신자에게 가는 것은 별도 알림. 수신자만 읽음 변경 |
| NotificationTarget | 알림당 명세가 허용한 목적지 1개: 작가/Story/StoryList/글 Response | list는 owner 일치, response는 해당 Story의 응답인지 검증. 존재·현재 공개/숨김/차단 상태를 열 때 재검사 |
| DeliveryAttempt | 실제 전송 대상으로 선정한 이벤트·수신자·채널(email/push)·기기 또는 주소 참조·시도/확인 결과 | notification 소유. 알림함에 행이 있다고 외부 발송 성공 아님. 외부 성공/응답 유실을 구분하고 중복 방지 계약 필요 |
| DigestIssue | recipient AppUser 1 → 0..N 발행분. 발행 ID·날짜·발행 시각 | 계정별 추천 발행 데이터. 공개되는 같은 글을 써도 타 계정 issue를 읽을 권한이 생기지 않음 |
| DigestEntry | DigestIssue 1 → 0..N, 각 항목은 Story 1개·발행분 내 순서 | `(issue, story)` 중복 금지. 날짜 선택/스크롤은 행이 아님. 발행분에서 원문을 복사해 접근 철회를 우회하지 않음 |

```mermaid
erDiagram
    APP_USER ||--o| NOTIFICATION_PREFERENCE : configures
    APP_USER |o--o{ DEVICE_REGISTRATION : current_recipient
    APP_USER ||--o{ NOTIFICATION : receives
    APP_USER ||--o{ DIGEST_ISSUE : receives_issue
    DIGEST_ISSUE ||--o{ DIGEST_ENTRY : orders
    STORY ||--o{ DIGEST_ENTRY : referenced_by
```

활성 기기 한 개에는 현재 수신 계정이 최대 하나인 기본안이다. 여러 기기 사용은 허용하고, 토큰 변경·설치 재등록 중 과거 매핑이 알림을 전달하지 않도록 한다. Push on·온보딩 enabled·OS granted·등록 완료·실제 전송 성공은 서로 다른 상태다. 이메일은 OS 푸시 권한과 독립적이다.

읽음은 대상 이동의 유효성 확인 후 저장하며 실패 시 같은 알림에 재시도한다. 알림 읽음이 ReadingHistory나 Reads 통계를 자동 생성하는 명령은 아니다. 비공개/차단/삭제/숨김 대상은 알림 문구 snapshot으로 내용이 유출되지 않게 조회 때 보호한다. 데이터 정리는 대상 접근 검사와 별개다.

Digest는 최신 **10개 발행분** 조회이며 10일 보존/전체 10개만 저장이라는 뜻이 아니다. 빈도 off는 이전 발행분을 삭제하지 않는다. 발행 편성/전송 스케줄·선호 적용·보존 기간과 전달 영수증은 T05/T08 상세 계약에 남긴다.

<a id="media"></a>

## 12. 듣기·오프라인·설치 상태

근거: [MEDIA](FUNCTIONAL_SPEC/MEDIA.md), [다운로드 타입](../../FE/src/features/downloads/types.ts), [듣기 타입](../../FE/src/features/listening/types.ts), [NFR-005/006](FUNCTIONAL_SPEC/COMMON.md#nfr-005).

| 논리 객체/값 | 관계·핵심 내용 | 변경 주체·공개 범위·수명 |
| --- | --- | --- |
| AudioResource / AudioPreparation | Story 불변 표현+공급자 voice binding의 음원 자원과 사용자별 준비 결과 | 영역4에서 AUD-01/02 서버 파일 방식 채택. 실제15음성/큰 본문 공급자 매핑은 MM-P01. 파일 generation과 명령 수명 분리, 속도·현재 위치를 원문 속성으로 저장하지 않음 |
| PlaybackSession | 현재 계정/Story/자격 문맥, 위치·재생 상태·속도/음성 선택 | 앱 세션 상태. 미니/확장 공통. 계정별 영구 재생 이력/재개 서비스는 새 요구로 추가하지 않음 |
| DownloadManifest | 설치+계정+목록에 귀속한 사본 snapshot, job 식별·목록 버전·진행/완료/실패/중단·자격 검증 근거 | **기기 저장 모델**. 서버는 현재 원본/접근/자격 검증 정보를 제공. 다운로드마다 서버 job 테이블 필수 아님 |
| DownloadEntry | manifest 1 → 0..N, Story/본문 표현 버전·본문/이미지 파일 참조·완전성 | 같은 계정 안에서도 서로 다른 목록 사본의 참조를 구분. 파일 중복 제거 시 다른 manifest가 쓰는 파일을 삭제하지 않음 |
| InstalledAppState | OS 권한·현재 아이콘·설치 식별 정보 | OS 확인 결과가 원본. 사용자 account 행에 실제 적용 아이콘 하나를 넣어 모든 기기를 덮어쓰지 않음 |

다시 받기는 최신 원문/목록 snapshot을 기준으로 하고, 같은 내용 재시도는 유효한 부분 사본만 재사용한다. 내용 변경은 outdated 표시와 사용자의 Download again을 거치며 자동 재다운로드를 새로 넣지 않는다. 목록 항목 제거/목록 삭제/접근권 철회 때 해당 사본을 재조정하고, Undo가 물리 파일을 되살리지 않는다. 자격 상실은 읽기/새 다운로드 제한이며 현재 계정의 사본 제거는 허용한다.

현재 FE의 다운로드 source는 본인 UserList를 받는다. SavedList 참조를 개인 목록 사본으로 복사하거나 Publication/타인 목록 전체 다운로드 기능을 이 관계 초안만으로 추가하지 않는다.

오프라인에서 서버의 최신 변화를 즉시 알 수 있다고 가정하지 않는다. T06의 계정 격리·서명된 검증 자격·온라인 재조정·기기 시각과 전체 파일 hash 계약은 [영역4 미디어 상세](DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md#device-storage)로 구체화했다. Unsplash 영속 보관 CA-P03과 실제 OS 검증은 잔여다. 임의 오프라인 유예 일수/무기한 권한을 채택하지 않는다. 앱 아이콘도 로그아웃 시 강제 초기화하는 새 동작을 만들지 않는다.

<a id="analytics"></a>

## 13. 작가 통계·검색 투영

근거: [최신 STATS 기준](FUNCTIONAL_SPEC/SETTINGS_STATS.md#stats-definition-boundary), [통계 타입](../../FE/src/features/story-stats/types.ts), [mock 집계](../../FE/src/features/story-stats/createMockStoryStatsSource.ts), [소유/합계 검증 테스트](../../FE/src/features/story-stats/storyStats.test.ts), [보관 F63](<../../medium/flows/Profile/Story stats/ANALYSIS.md>), [DISCOVERY](FUNCTIONAL_SPEC/DISCOVERY.md).

**공개 정의:** View는 글에 5초 이상 체류, Read는 30초 이상 읽기이며, 공식 설명의 사용자/일 단위 중복 제거 의미를 반영한다. [공식 Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats)(2026-11-13 갱신, Web/App)를 2026-12-05 직접 확인했다. 이는 로컬 자료의 측정 정의 공백을 보완한 최신 요구이며 과거 캡처의 내부 구현을 입증하지 않는다. 현재 공식 Monthly 시간별·Lifetime 발행 경과에 따른 시간별/일별 갱신과 달라도 기존 **UTC·Updated daily** 표시와 두 지표/정렬을 유지한다. 추가 지표·통계 화면·운영 SLA는 도입하지 않는다.

| 논리 객체/투영 | 관계·핵심 내용 | 소유·공개 범위·수명 |
| --- | --- | --- |
| MeasurementInput | 대상 Story 1개에 관한 **측정 주장**. 독자/시간/재전송 문맥을 검증해야 하는 입력 계약이며 접수만으로 인정하지 않음 | 작성자는 Story 관계에서 확인. 독자 식별·guest·누적 시간 검증은 T05. 원시 입력 전량 영구 저장을 요구하지 않으며 History/박수/본문 GET을 인정 근거로 대체하지 않음 |
| MeasurementReceipt | 같은 전송의 접수 식별·payload 비교 근거·처리 결과를 재확인하는 논리 기록 | 기존 영역5 객체명을 재사용. 전송 중복 범위는 검증된 주체/문맥에 결속하고 계정 전환·같은 ID의 다른 내용 충돌을 구분. 구체 키/수명은 미정이며 클라이언트 ID 하나를 전역 신뢰하지 않음 |
| RecognizedMeasurement | Receipt 1 → 0..N 지표별 인정 결과. 각 결과는 Story 1개·검증된 독자 문맥·지표·인정 기준/시간 범위를 설명 | 주장과 구분한 analytics 원본 후보. 같은 지표 범위의 독자/일 중복은 새 기여로 거듭 계수하지 않음. 중복 입력 receipt를 새 기여에 1:1로 강제하지 않으며 기존 인정과의 중복 판정 근거를 보존할 방식은 후속 설계 |
| StoryDayAggregate | `(story, UTC date)`별 Views/Reads 및 집계 기준·세대의 조회용 투영 후보 | analytics 소유, Story 작성자만 조회. 독자 단위 원본/중복 키가 아님. Monthly로의 합산 가능 조건은 아래와 같이 별도 검증 |
| AggregationCoverage / AggregationStory | 조회 범위·지표 기준·대상 글 manifest·입력 처리 범위·집계 세대의 완료 근거. Coverage 1 → 0..N 대상 글, 각 대상은 Story 1개 | 같은 세대의 수치와 완결성을 대조. 빈 글 집합도 범위 확정 근거가 필요. 별도 테이블/물리 키는 이번에 확정하지 않으며 행 부재나 asOf 하나로 완료를 판정하지 않음 |
| AuthorStatsView | 본인 Public/Unlisted Story의 월간/누적 조회와 명세 정렬 | 월간은 일별 집계 완료 범위와 수치 합계를 함께 전달하고 UI가 미집계를 구분. Lifetime의 글별 Views/Reads는 현재 계약상 0 이상 정수이며 nullable로 확대하지 않음. 날짜 선택은 화면 상태 |
| Search/FeedView | Story·Profile·Publication·Topic·StoryList와 Follow/Mute/Block/HiddenStory의 투영 | 별도 원본 저장소가 아님. 초안/Unlisted 노출 제외, 공개 철회/개인 필터 적용. 구체 색인·페이지 방식은 API 윤곽에서 검토 |

통계 기간은 UTC `[start, end)`이며 모든 완료 수치는 0 이상이다. 일별 미집계는 Views/Reads 모두 null이라는 응답 의미를 보존하되, DB 내부에서는 완료 상태와 수치 컬럼을 어떻게 결합할지 상세 설계한다. 행이 없다는 이유만으로 실제 0인지 미수집인지 판단하지 않는다. `asOf`는 검증/집계 기준이며 FE에 별도 원문 시각 표시를 새로 추가하지 않는다. 현재 `Updated daily` 문구로 운영 실행 주기를 확정하지 않는다.

[현재 검증 코드](../../FE/src/features/story-stats/statsValidation.ts)는 MonthlyStats 합계를 정수로 받고, 일별 null을 제외한 합과 대조한다. [화면](../../FE/src/features/story-stats/StoryStatsScreen.tsx)은 모든 날짜가 null일 때 **월간 합계 표시만 미집계**로 만든다. 합계가 0인 DTO·저장 값 자체를 모두 null로 바꾸거나 이를 Lifetime 글별 값으로 확대하지 않는다. StoryDayAggregate를 합쳐 작가의 하루 집계를 만들려면 **글별/Monthly/Lifetime 중복 제거 범위가 합산 가능한지**부터 검증해야 한다. 현재 FE는 주입된 글별 수치를 더하지만 `StatsMeasurement.userId`는 작성자 소유 범위이며 독자 ID가 아니다. 이 fixture의 `(userId, storyId, date)` 유일성은 실제 독자/일 중복 키의 증거가 아니다. 공개 사용자/일 설명만으로 글 간 중복 범위나 Lifetime 재사용 방식을 확정하지 않는다. 같은 날짜의 대상 글 완료 여부도 함께 확인하며 일부 행 부재를 실제 0으로 채우지 않는다. API 응답의 일별 합계 일관성은 유지하고, 실제 원본에서 그 수치를 만드는 방식은 T05에 남긴다.

같은 측정의 재전송 중복과 서로 다른 측정의 독자/일 중복은 별개다. 독자와 작성자는 별도 역할이며 검증 후 같은 사람일 수는 있지만, 작성자 ID를 독자 식별자로 대용하지 않는다. MeasurementInput/Receipt/RecognizedMeasurement는 analytics가 검증/변경하는 내부 자료이고, 작성자 통계 조회 권한으로 독자 식별이나 원시 payload를 공개하지 않는다. guest·자기 글·봇·기기 간 동일인, 비활성/재진입 시간 누적·오디오 포함, 정확한 중복 키와 일 경계는 확인한 공개 자료만으로 정해지지 않는다. UTC 조회 구간도 공식 중복 제거의 일 경계를 입증하지 않는다. 5초/30초 경계값을 만족한다는 주장을 서버의 검증된 인정으로 자동 승격하지 않는다.

늦은 입력·재집계는 기존 기여에 무조건 더하지 않고 동일 인정의 재적용 여부와 집계 기준/세대를 대조해야 한다. 수치·대상 글 manifest·완료 근거를 같은 범위로 확정하고 새로 발행된 글이나 접근 변경을 옛 완료 범위에 끼워 넣지 않는다. 구체 입력 마감·재집계 방식과 완료 판정은 미정이다. [Stats FAQ](https://help.medium.com/hc/en-us/articles/360024113314-Frequently-asked-questions-about-Medium-Stats)(2026-11-13 갱신, 통계 공통; 2026-12-05 확인)는 단기 수치와 중복/오류 정리 후 수치의 차이를 설명할 뿐 우리 서비스의 완료 시각·수치 단조 증가를 보장하지 않는다.

원문 방문/개인 이력, 측정 주장·접수/인정 근거, 집계 cache는 서로 다른 수명이다. 이력 삭제로 통계를 감소시키거나 통계 조회/Refresh로 Reads를 발생시키지 않는다. 원문 삭제·접근 철회에 따른 현재 노출 제한과 측정/집계 자료 폐기는 별도이며, 임의 cascade로 판정 근거를 지우거나 snapshot으로 철회를 우회하지 않는다. 이는 새 글 삭제 기능을 추가한다는 뜻이 아니다. 최소 재전송/중복 판정 근거를 유지할 필요와 제품 자료 보존 기간을 구분하며, 원본을 정리한 뒤에도 가능한 재집계 범위는 T05/T08에서 설명해야 한다. 근거 없는 스크롤 비율·보존 일수·전량 영구 보존은 확정하지 않는다.

**기술 선택의 이유·대안·영향:** 기존 객체명으로 주장→접수→검증된 인정→집계/완료를 구분하면 응답 유실·중복·늦은 입력을 설명할 수 있다. 입력을 곧바로 카운터에 더하거나 작성자 fixture 키를 독자 키로 쓰는 대안은 이 경계를 잃는다. 검증/재집계 근거 관리 비용은 늘지만 기존 화면·정렬·0/null 의미는 보존한다. 논리 계약의 보완이며 저장 방식·물리 제약·수집 API 확정이나 실제 측정 검증은 아니다.

<a id="web"></a>

## 14. Web·기타 서버 저장이 필요 없는 행동

[WEB](FUNCTIONAL_SPEC/WEB.md)의 홈·Contents·Launch·Privacy·Terms·Support 여섯 페이지와 mailto/복사는 현재 정적 문서/브라우저 범위다. Web 더미 콘텐츠를 실제 Story/AI 발행 기록으로 자동 이관하지 않는다. `SupportTicket`, 계정 삭제 신청, 유료 Web 결제 모델을 추가하지 않는다. 문의 주소·운영자·스토어 URL·정책 정합성은 출시 인계 T09다.

Copy·OS Share·앱 평가/정책 안내로 이동·OS 설정 열기·댓글 펼침·정렬 탭·테마 선택 시트·플레이어 확장·구매 welcome 화면은 그 자체로 업무 테이블이 필요하지 않다. 다만 실행 대상 권한과 그 결과로 확정되는 원래 도메인의 상태는 해당 명세를 따른다. 사용자 확인 없이 분석 이벤트를 전부 저장하는 설계를 여기서 만들지 않는다.

<a id="decisions"></a>

## 15. 이번 초안에서 선택한 구조와 다음 설계 사항

| 선택 | 해결하는 문제·비교한 대안·비용 | 변경/검증 기준 |
| --- | --- | --- |
| AppUser와 Auth subject 분리 | 동일 PK안보다 매핑 비용이 있으나 인증·업무 수명 분리. 별도 비밀번호/세션 체계는 도입하지 않음 | T01/물리 설계에서 동시 생성·부분 실패·기존 fixture 매핑 검증 후 키 확정 |
| 최신 Draft + 불변 PublishedRevision + PublishReceipt | 매 저장 전체 이력안의 보관 부담 없이 자동 저장과 공개 본문/발행 종결을 분리 | 버전 충돌·응답 유실·늦은 save 시나리오에서 같은 공개 결과/종결 보장 |
| 전체 공개 묶음 revision + 선택적 LevelContent | 고정 네 컬럼/모든 글 네 버전 강제 대신 기존 네 수준 예시와 일반 글 공존 | 구절/음원/오프라인이 정확한 표현 버전을 가리키는지 검증 |
| StoryList/ListItem 원본, 북마크 파생 | 독립 bookmark flag와 소속 원본의 불일치 방지. 합집합 조회/집계 비용 발생 | 같은 글을 두 목록에 넣고 하나만 제거해도 저장 표시 유지 |
| SavedList 별도 참조 | 목록 전체 복사안의 권한 철회/메모/순서 불일치 방지 | private/삭제→재공개 시 과거 저장이 자동 부활하지 않음 |
| counted clap과 boolean response reaction 분리 | 단일 like 모델로 잃는 50회/전체 취소 의미 보존 | 중복 누름 재전송과 새로운 누름, 계정별 집계 대조 |
| Response 삭제 자리와 자식 유지 | 전체 cascade/익명화안이 현재 FE 동작을 바꾸는 문제 방지 | 본문·인용 제거, 작성자 표시·타인 답글 보존, 삭제 부모 새 답글 거부 |
| 거래/명령/구독/자격 투영 분리 | UI tier 하나로 실제 구매·복원·역순 결과를 설명할 수 없음. 공급자 매핑 필요 | 같은 거래 재처리·다른 계정 복원·결과 불명·만료/환불 사례 검토 |
| 개인 이력과 통계 측정 분리 | 개인 삭제가 작가 집계를 지우거나 방문을 완독으로 세는 오류 방지 | 이력 삭제/재방문과 독립적인 집계 검증 |
| 설치별 캐시/권한과 계정 선호 분리 | 하나의 사용자 설정에 두 기기 OS 상태가 충돌하는 문제 방지 | 두 기기·계정 전환·구독 상실·오프라인 복구 사례 검토 |

이번 선택은 요구사항 정책의 재확정 요청이 아니라 **기술 초안**이다. API 윤곽에서 조회/명령의 필요 정보와 일치하지 않으면 영향을 받는 관계 및 [체크리스트](../../TODO/DATA_MODEL_CHECKLIST.md)를 다시 연다. 이름·패키지·테이블 분할은 변경 가능하며 소유권·공개 범위·현재 동작은 기능 명세를 기준으로 보존한다.

| 후속 항목 | 이번에 잡은 관계 | 다음 작업에서 결정/확인할 것 |
| --- | --- | --- |
| T01 | Auth↔AppUser·진행·설정 | 지원 인증 제공자의 실제 계약, challenge/세션 검증, 부분 초기화와 신원 매핑; Facebook/P01 제외 |
| T02 | Draft·revision·receipt·Asset·Publication 작성권 | 문서/참조 저장 형식, 버전 충돌, 발행 조회/원자성, 업로드·임시 참조 정리, 작성권 검증 데이터의 공급 |
| T03 | 상품·구매·검증 거래·구독·이벤트·자격 | 실제 판매 상품/가격/계정 설정, 플랫폼 검증, 변경 효력·역순/복원/복수 구독 결과 |
| T04 | 목록·저장·관계·토론·반응·신고 | 종류별 FK와 XOR, 순서/동시 변경, 취소·Undo 검증, 삭제 데이터의 보존과 집계 |
| T05 | 탐색 투영·선호·등록·알림·Digest·측정 주장/인정·집계 | 페이지/정렬/검색, 채택된 5초/30초·사용자/일 의미를 실제 식별/시간/중복/완료 계약으로 구현, 외부 발송·편성·재처리 |
| T06 | 기기 manifest·본문/파일 버전·음원 자료 | 음성 엔진/ID, 영속 파일, 오프라인 자격 검증·정리·플랫폼 제약 |
| T07 | 일반 주소·FriendLinkGrant·구절 | 실제 도메인/딥링크·권한 검증 방식·발급 결과, 공개 범위 재검증 |
| T08 | 소유 책임·확정 단위·명령/이벤트 기록 | PK/FK/unique/check/index, 시간/단위/null, migration, 로그 보호·보존·성능/복구 |
| T09 | Web/외부 목적지의 설정값 경계 | 운영자/문의·정책·스토어 주소와 현재 서비스 상태 일치 |

T01~T09는 [요구사항에서 이어진 기존 기술 인계](FUNCTIONAL_SPEC/COMMON.md#design-handoff)다. 실제 상품·연락처 같은 운영 값은 자료에 없으므로 여전히 미확정이지만 논리 관계 작성을 막는 새로운 제품 질문은 발견하지 않았다. 사용자 권리를 바꾸는 결정이 실제로 필요해질 때 근거와 영향을 제시한다. 최초 관계 초안 당시에는 공급자 공식 계약·실제 설정을 조회하지 않았다. 이번 공개 통계 자료 확인은 [2026-12-05 기록](../../TODO/DATA_MODEL_CHECKLIST.md#recheck-20261205)을 따르며 실제 설정/실거래 검증은 여전히 미완료다. 기존 API의 [E01~E05](API_OUTLINE.md#providers)는 당시 확인 이력이고 4단계 재검토에서 적용 범위를 다시 대조한다.

<a id="review"></a>

## 16. 관계 검토 기준과 다음 순서

1. 71개 기능+9개 공통 요구 각각에 논리 객체/관계 또는 서버 저장 불필요 사유를 연결한다.
2. 각 관계의 양쪽 개수·선택 여부·소유 책임·변경 권한·공개 범위·삭제 효과를 본문과 ERD에서 대조한다.
3. 둘 이상의 사용자·Publication 소유 목록·같은 글의 여러 목록·부모 응답 삭제·public→private→public·중복 발행/구매·계정 전환·만료·오프라인 등 교차 사례를 검토한다.
4. 새 제품 정책·fixture 사실의 운영 데이터화·단순 UI 상태의 영속 테이블화를 찾고 제거한다. API/물리 설계 미결은 명시적으로 남긴다.

최신 수행 결과와 4단계 인계는 [2026-12-05 전체 재검토](../../TODO/DATA_MODEL_CHECKLIST.md#recheck-20261205)를 따른다. [최초 검토](../../TODO/DATA_MODEL_CHECKLIST.md#review-evidence) 및 [추가 재검토 3~5차](../../TODO/DATA_MODEL_CHECKLIST.md#recheck-20261203)는 당시 이력이다. 이 문서만으로 FK/동시성/결제·OS·외부 효과가 검증됐다고 보지 않는다.

**이전 단계 작성 이력:** 전체 API 윤곽을 [별도 문서](API_OUTLINE.md)로 작성·대조했고 이력 삭제 경계·댓글의 직접 부모/조상·조회자별 차단, 개인 강조의 저장 정보/원문 접근·재저장 경계도 보완했다. [당시 API 추가 대조](../../TODO/API_OUTLINE_CHECKLIST.md#fifth-review)와 [관계 재검토](../../TODO/DATA_MODEL_CHECKLIST.md#api-outline-fifth-review)를 따른다. 후속 [공통 설계 기준·전체 테이블 구성](DB_API_FOUNDATION.md) 및 [대조 기록](../../TODO/DB_API_FOUNDATION_CHECKLIST.md)을 작성했다. 논리 객체의 물리 후보/조회/비서버 배치는 당시 후보를 보존하되 이번 수정의 영향은 4단계 API 윤곽부터 재검토한다. 영역별 상세와 전체 통합의 이전 작성 상태를 이번 논리 검토만으로 다시 승인하지 않는다. DB 상세 설계를 완전히 고정한 다음 API가 그 테이블을 그대로 노출하도록 맞추는 순서는 사용하지 않는다.

<a id="library-community-detail"></a>

## 영역3 상세화에서 확정한 관계

LibraryUndoScope(actor, Auth session, active/ended)는 ListItemRemoval 및 HiddenStory의 Undo 권한 수명이다. 논리 객체 하나씩 테이블화한 것이 아니라 옛 명령 부활을 막는 최소 기술 경계다. Scope 종료는 제거 snapshot만 지우고 HiddenStory를 해제하지 않는다. ListItem의 incarnation·목록 compositionVersion, publicEpoch와 SavedList 저장 epoch, Highlight collectionVersion, History clearGeneration/개별 경계, Response same-discussion 부모 FK·삭제 자리, 전문 Report/FriendLinkGrant 명령 근거는 [영역3 상세](DB_API_DETAIL/LIBRARY_COMMUNITY.md)를 따른다. 현재 댓글 삭제는 작성자와 자식을 남긴다.

DiscoveryPlacement는 story context와 list target, global catalog·홈/Explore/추천 조정의 서로 다른 순서를 갖는다. metadata는 실제 관계/회원 권한과 구분된 보관 표시다. 공개 소개 About 배열·avatar bundle·목록 미수록 수·반응 기준 표시를 보존하되 그 숫자로 사용자를 생성하지 않는다. 검색/집계는 query port이며 별도 쓰기 원본을 만들지 않는다.

<a id="notifications-stats-detail"></a>

## 영역5 후속 물리화와 관계 보완 — 2026-12-04

[상세](DB_API_DETAIL/NOTIFICATIONS_STATS.md)가 위 논리 객체를 다음과 같이 구체화한다. NotificationPreference singleton은 저장 시 user/key 행으로 분리한다. Notification→수신자+event unique, NotificationAccountState는 읽음/삽입 버전만 보유한다. DeviceRegistration은 설치 proof·세대·Auth session에 결속하며 새 token의 DeviceBindingChallenge와1:N 이력 관계다. 알림함/발송 결과는 독립이며 DeliveryAttempt는 한 논리 발송의 재시도 횟수를 보유한다.

Outbox 작업은 producer/event/consumer/scope 단위로 unique이고 동일 사건의 서로 다른 소비를 허용한다. DigestIssue 1 → 0..N DigestEntry는 한 발행 transaction이며 최신10호 제한으로 원본을 삭제하지 않는다. MeasurementReceipt→RecognizedMeasurement는0:N(지표별) 조건부 인정 관계다. AggregationCoverage의 대상 글 manifest와 StoryDayAggregate는 동일 집계 세대이고 글 manifest를 통해 날짜 셀 누락을 검증한다. 작성자 통계는 이 파생 자료만 읽으며 본문 GET/알림 읽음/History를 인정 원본으로 대신하지 않는다.

source snapshot·집계 cache·최소 명령 기록·기기 상태의 기존 분리는 [수명표](DB_API_DETAIL/NOTIFICATIONS_STATS/DELIVERY.md#retention)와 연결된다. **2026-12-05 재검토:** 공개 인정 정의는 채택됐으며 위 관계의 현재 의미·빈 대상 글 집합·중복/완료 한계는 [13절](#analytics)을 따른다. 실제 인정/집계 완료·운영 보존 계약은 별도다. 상세 문서의 과거 미채택 표현과 물리 계약은 후속 재검토 대상으로 남기며 이번에 수정/완료 처리하지 않았다.
