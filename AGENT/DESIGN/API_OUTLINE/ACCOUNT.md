# 계정·프로필·온보딩·표시 설정 API 윤곽

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

기준일: 2026-12-03 · 기준 HEAD: `49751cb` · 상태: API 윤곽 작성 / 문서 대조 검토 완료

[전체 윤곽·공통 규칙](../API_OUTLINE.md#rules) · [품질 요구](../API_OUTLINE.md#quality) · [진행·검토](../../../TODO/API_OUTLINE_CHECKLIST.md) · [역대조](TRACEABILITY.md)

아래 경로는 설계 후보이며 실행 API/최종 DTO가 아니다. iOS·Android가 동일 계약을 소비하고 플랫폼별 외부 adapter는 별도다. 공통 G-R/G-C/G-V/G-X/G-L와 NFR-001~009를 함께 적용한다. 정확한 숫자 제한·상태 코드·JSON 예제는 연결된 T항목의 상세 설계에서 확정한다.

<a id="api-acc-001"></a>

## API-ACC-001 — 현재 앱 계정 조회

`GET /v1/me`

요구·기능: [REQ-AUTH-001](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-001) · [REQ-AUTH-003](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-003) · [REQ-AUTH-004](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004) · [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002) · [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001)

FE 사용 지점: [auth/createAuthStore.ts](../../../FE/src/features/auth/createAuthStore.ts) · [profile/ProfileScreen.tsx](../../../FE/src/features/profile/ProfileScreen.tsx)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. 인증 subject를 앱 ID로 매핑; body의 userId를 신뢰하지 않음. |
| 주요 입력·검증 | 검증 토큰. 이메일은 표시 정보이며 변경 입력 없음. |
| 성공 결과 | userId·프로필 요약·계정 상태·초기화 필요 여부. 구독 원본은 MEM-002 후보를 별도 조회. |
| 논리 데이터·상태·함께 확정할 효과 | 읽기만 수행; 조회로 계정을 암묵 생성하거나 원래 저장/댓글 행동을 실행하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R 적용. 인증 실패와 앱 초기화 필요를 구분; A→B 후 늦은 응답 폐기. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | Supabase Auth의 실제 서명/issuer/audience 설정은 E01/T01 검증 대상. |

<a id="api-acc-002"></a>

## API-ACC-002 — 앱 사용자 최초 연결

`PUT /v1/me/bootstrap`

요구·기능: [REQ-AUTH-001](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-001) · [REQ-AUTH-002](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-002) · [REQ-AUTH-004](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-004) · [REQ-AUTH-005](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005)

FE 사용 지점: [auth/createAuthStore.ts](../../../FE/src/features/auth/createAuthStore.ts) · [onboarding/onboardingSource.ts](../../../FE/src/features/onboarding/onboardingSource.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 인증 성공 후 앱 초기화가 필요한 본인. |
| 주요 입력·검증 | 가입 맥락·가입 이름(trim 후 비어 있지 않음, 입력 최대40 UTF-16 코드 단위)과 명령 ID. 이름 안의 공백을 일괄 금지하지 않음. accountKind/권한은 서버 판정; 기존 프로필 덮어쓰기 금지. |
| 성공 결과 | 안정된 AppUser ID·Profile·신규/기존 판단 및 진행 조회 경로. |
| 논리 데이터·상태·함께 확정할 효과 | account 소유: 같은 authSubject의 AppUser/Profile 초기화를 한 번 확정. 여러 로그인 수단의 동일 subject는 동일 앱 사용자; 이메일만 같은 다른 subject를 병합하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 동시 초기화는 하나로 수렴. Auth 성공 후 앱 저장 실패만 재시도; 기존 계정 이름·설정 유지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | Auth 호출과 앱 DB는 별개. 신규/이관 식별 근거·초기 기본값 저장 방식 T01/T08. |

<a id="api-acc-003"></a>

## API-ACC-003 — 본인 프로필 편집값 조회

`GET /v1/me/profile`

요구·기능: [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)

FE 사용 지점: [profile/types.ts](../../../FE/src/features/profile/types.ts) · [profile/ProfileEditorSheet.tsx](../../../FE/src/features/profile/ProfileEditorSheet.tsx)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. 공개 프로필 조회와 구분. |
| 주요 입력·검증 | 현재 계정. |
| 성공 결과 | name·bio·photoAsset/null·pronouns·version. |
| 논리 데이터·상태·함께 확정할 효과 | Profile 원본 읽기, 사진은 본인 편집 허용 참조. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 실패를 빈 프로필로 저장하지 않음; 재진입은 확정값. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 사진 읽기/수명은 API-AST-004~006; 공개 프로필은 API-DIS-009. |

<a id="api-acc-004"></a>

## API-ACC-004 — 프로필 최종 Save

`PUT /v1/me/profile`

요구·기능: [REQ-SOC-001](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001) · [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)

FE 사용 지점: [profile/profileValidation.ts](../../../FE/src/features/profile/profileValidation.ts) · [profile/ProfileEditorSheet.tsx](../../../FE/src/features/profile/ProfileEditorSheet.tsx) · [profile/profilePhoto.ts](../../../FE/src/features/profile/profilePhoto.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 최종 Save 시점. |
| 주요 입력·검증 | name NFC/공백 정리 1~50 코드 포인트, bio NFC/CRLF·CR을 LF로 정리/trim 후 ≤160 코드 포인트, 허용 대명사 중복 없이 ≤4, photoAsset/null, expectedVersion·operationId. 정규화 후 U+0000~001F 중 TAB(U+0009)·LF(U+000A)를 제외한 문자와 DEL(U+007F)을 거부. 소개의 줄바꿈·탭을 일괄 거부하지 않음. |
| 성공 결과 | 확정 프로필·version. 사진 없음/대명사 빈 배열은 명시; 부분 생략 의미는 최종 DTO에서 결정. |
| 논리 데이터·상태·함께 확정할 효과 | account가 Profile과 사진 사용 참조를 함께 확정. assets 원본을 별도로 중복 수정하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 제출 전 취소는 없음, 제출 후 닫기는 저장 지속. 저장 중 새 편집은 별도 Save; 늦은 결과로 새 초안 닫지 않음. |
| 검색·정렬·페이지 | 단건. 대명사 후보 접두 검색은 로컬 사전, 별도 API 없음. |
| 외부 의존·관련 영향·상세 설계 | 파일 준비 실패면 기존 프로필 유지. 최종 파일/참조 검증은 T02/T06. |

<a id="api-acc-005"></a>

## API-ACC-005 — 온보딩 진행 조회

`GET /v1/me/onboarding`

요구·기능: [REQ-AUTH-005](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) · [REQ-AUTH-006](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-006)

FE 사용 지점: [onboarding/onboardingSource.ts](../../../FE/src/features/onboarding/onboardingSource.ts) · [onboarding/createOnboardingSession.ts](../../../FE/src/features/onboarding/createOnboardingSession.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. 신규·미완료일 때만 시작/이어가기. |
| 주요 입력·검증 | 현재 계정. |
| 성공 결과 | accountKind·started·step·showWelcome·showMembership·notificationChoice/null·version. |
| 논리 데이터·상태·함께 확정할 효과 | 진행 읽기만 수행; 기존/완료 계정에 진행을 새로 만들지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 조회 실패 재시도, 저장된 진행으로 재개. 표시 조건은 서버 기록이며 UI가 권한으로 조작하지 못함. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | OS 권한은 별도 N03; 회원 자격은 API-MEM-002. |

<a id="api-acc-006"></a>

## API-ACC-006 — 온보딩 단계 확정

`POST /v1/me/onboarding/transitions`

요구·기능: [REQ-AUTH-005](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005) · [REQ-AUTH-006](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-006)

FE 사용 지점: [onboarding/onboardingSource.ts](../../../FE/src/features/onboarding/onboardingSource.ts) · [onboarding/OnboardingScreen.tsx](../../../FE/src/features/onboarding/OnboardingScreen.tsx)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 본인 신규 미완료 진행. |
| 주요 입력·검증 | operationId·expectedVersion·다음 step·필요한 notificationChoice(enabled/denied/skipped). interests 완료 전 선택한 유효 topic ID ≥3의 관계 반영 확인. |
| 성공 결과 | 확정 단계·선택·version. |
| 논리 데이터·상태·함께 확정할 효과 | Follow 변경은 API-COM-002로 개별 확정한 뒤 진행 저장. 진행 실패가 성공 Follow를 롤백하지 않음. welcome/membership 생략 조건·허용 앞/뒤 단계는 현재 source 표 유지. 완료는 유료 자격 부여 아님. 단계 순서는 welcome→interests→following→notifications→membership/complete, showWelcome=false는 interests 시작, showMembership=false는 notifications 다음 complete. Follow0개·미구매 Continue reading 완료 허용. 같은 step 저장으로 처음 started=true를 확정하는 경로도 포함한다. GET으로 started를 바꾸지 않으며 서버가 계산한 showWelcome/showMembership/accountKind를 클라이언트가 수정하지 못한다. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 결과 불명은 동일 단계 명령 또는 ACC-005로 확인; 다른 단계 새 명령으로 덮지 않음. 닫기 전 확정 관계 보존. |
| 검색·정렬·페이지 | 단건. 관심사 후보는 DIS-004, 추천은 DIS-008. |
| 외부 의존·관련 영향·상세 설계 | 알림 선택과 OS 실제 상태·기기 등록·발송 분리; 필요한 후속 API는 NOT-006. |

<a id="api-acc-007"></a>

## API-ACC-007 — 기본 설명 수준 조회

`GET /v1/me/preferences/reading`

요구·기능: [REQ-READ-002](../FUNCTIONAL_SPEC/READING.md#req-read-002)

FE 사용 지점: [settings/types.ts](../../../FE/src/features/settings/types.ts) · [article/useEntryExplanationPreference.ts](../../../FE/src/features/article/useEntryExplanationPreference.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. 게스트 기본 adult는 앱 로컬. |
| 주요 입력·검증 | 현재 계정. |
| 성공 결과 | elementary/middle/high/adult 중 defaultLevel·version. |
| 논리 데이터·상태·함께 확정할 효과 | ReadingPreference 읽기; 현재 글에서 고른 수준은 저장하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 늦은 기본값이 이미 수동 선택한 수준을 덮지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 외부 호출 없음. |

<a id="api-acc-008"></a>

## API-ACC-008 — 기본 설명 수준 저장

`PUT /v1/me/preferences/reading`

요구·기능: [REQ-READ-002](../FUNCTIONAL_SPEC/READING.md#req-read-002)

FE 사용 지점: [settings/DefaultLevelSheet.tsx](../../../FE/src/features/settings/DefaultLevelSheet.tsx) · [settings/data/createMockReadingSettingsSource.ts](../../../FE/src/features/settings/data/createMockReadingSettingsSource.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, Save. |
| 주요 입력·검증 | 허용 level·expectedVersion·operationId. |
| 성공 결과 | 확정 기본값·version. |
| 논리 데이터·상태·함께 확정할 효과 | ReadingPreference만 갱신; 이후 본문 진입에 반영. 나이/학교 데이터 생성 없음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 실패는 선택 유지; 미제출 Cancel과 제출 후 Close 구분. 저장 중 추가 선택은 다시 Save. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 외부 호출 없음. |

<a id="api-acc-009"></a>

## API-ACC-009 — 표시 설정 조회

`GET /v1/me/preferences/display`

요구·기능: [REQ-SET-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-001)

FE 사용 지점: [settings/displayTypes.ts](../../../FE/src/features/settings/displayTypes.ts) · [settings/createDisplaySettingsStore.ts](../../../FE/src/features/settings/createDisplaySettingsStore.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. guest는 로컬 별도 소유. |
| 주요 입력·검증 | 현재 계정. |
| 성공 결과 | appTheme·readerTheme·fontScale·fontFamily·showHighlights·version. |
| 논리 데이터·상태·함께 확정할 효과 | DisplayPreference 전체 snapshot 읽기. 조회 중 선택한 필드만 FE가 보존/병합. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 미조회/실패를 서버 기본값 확정으로 대체하지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | OS 테마 상속과 Web 테마는 N03/N05. |

<a id="api-acc-010"></a>

## API-ACC-010 — 표시 설정 전체값 저장

`PUT /v1/me/preferences/display`

요구·기능: [REQ-SET-001](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-001)

FE 사용 지점: [settings/displayTypes.ts](../../../FE/src/features/settings/displayTypes.ts) · [settings/createDisplaySettingsStore.ts](../../../FE/src/features/settings/createDisplaySettingsStore.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인, 변경 즉시 제출. |
| 주요 입력·검증 | 전체 snapshot, 두 theme system/light/dark, fontScale 정수80~200/20간격, fontFamily default/serif/sans, showHighlights boolean; expectedVersion·operationId. |
| 성공 결과 | 확정 전체값·version. |
| 논리 데이터·상태·함께 확정할 효과 | DisplayPreference 전체값 순차 확정. 개인 Highlight를 삭제/숨김하지 않음. NOT-005의 필드별 저장과 구분. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-V. 저장 중 후속 선택은 최신 전체값으로 이어 저장; 충돌은 재조회 후 로컬 변경 필드 재대조. 무조건 마지막 값 덮어쓰기 금지. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 외부 호출 없음; guest/A/B 설정 혼합 금지. |

<a id="api-acc-011"></a>

## API-ACC-011 — Facebook 연결 결과 조회 — 범위 제외·보관

> 2026-12-04 사용자 결정으로 폐기한 설계다. 아래 형식·경로·검증 규칙은 당시 기록이며 구현·DDL·최종 OpenAPI 대상에서 제외한다.

`GET /v1/me/connections/facebook`

요구·기능: [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)

FE 사용 지점: [settings/accountConnectionSource.ts](../../../FE/src/features/settings/accountConnectionSource.ts) · [settings/SettingsExtrasScreen.tsx](../../../FE/src/features/settings/SettingsExtrasScreen.tsx)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 로그인 본인. |
| 주요 입력·검증 | 현재 계정. |
| 성공 결과 | 확인된 connected 상태·version·진행 중 작업 식별(있을 때). |
| 논리 데이터·상태·함께 확정할 효과 | ExternalConnection 조회. 앱 로그인 identity와 동일 저장 행이라고 확정하지 않음. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R. 실제 연결 조회 실패를 false 성공이나 mock success로 바꾸지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | T01: 기존 화면의 연결 의미에 맞는 제공자 연결 계약 검증 필요; 실제 설정 미확인. |

<a id="api-acc-012"></a>

## API-ACC-012 — Facebook 연결·해제 조율 — 범위 제외·보관

> 2026-12-04 사용자 결정으로 폐기한 설계다. 아래 형식·경로·검증 규칙은 당시 기록이며 구현·DDL·최종 OpenAPI 대상에서 제외한다.

`POST /v1/me/connections/facebook/operations`

요구·기능: [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)

FE 사용 지점: [settings/accountConnectionSource.ts](../../../FE/src/features/settings/accountConnectionSource.ts) · [settings/SettingsExtrasScreen.tsx](../../../FE/src/features/settings/SettingsExtrasScreen.tsx)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 본인, 확인창에서 확정 후. |
| 주요 입력·검증 | desiredConnected·operationId·expectedVersion 및 선택한 제공자 절차의 검증 자료. boolean만으로 외부 연결 성공을 만들지 않음. |
| 성공 결과 | operationId·처리 상태·필요한 외부 인증 행동 또는 확정 연결 결과. |
| 논리 데이터·상태·함께 확정할 효과 | account가 검증 결과를 반영. 제공자 연결/해제와 DB commit은 분리; 글·댓글·수신 설정 보존. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-C/G-X. 취소 전 미제출은 무변경; 요청 후 닫힘은 화면 수명 종료. 불명은 ACC-013 조회 후 같은 작업 재확인. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | T01에서 SDK/redirect/callback·보호 nonce·연결 해제의 실제 책임 확정. 기존 수단 손실이나 계정 통합이 필요한 경우 제품 영향 별도 제시. |

<a id="api-acc-013"></a>

## API-ACC-013 — Facebook 변경 결과 확인 — 범위 제외·보관

> 2026-12-04 사용자 결정으로 폐기한 설계다. 아래 형식·경로·검증 규칙은 당시 기록이며 구현·DDL·최종 OpenAPI 대상에서 제외한다.

`GET /v1/me/connections/facebook/operations/{operationId}`

요구·기능: [REQ-SET-002](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002)

FE 사용 지점: [settings/accountConnectionSource.ts](../../../FE/src/features/settings/accountConnectionSource.ts)

논리 관계: [DATA_MODEL / account](../DATA_MODEL.md#account) · 품질: [NFR-001~009 공통 적용](../API_OUTLINE.md#quality)

| 항목 | API 후보 계약 |
| --- | --- |
| 진입·인증·권한·소유권 | 해당 작업 소유 계정만. |
| 주요 입력·검증 | operationId. |
| 성공 결과 | 진행/결과 불명/확정 실패/확정 연결 상태와 재시도 가능 여부. |
| 논리 데이터·상태·함께 확정할 효과 | 조회는 새로운 연결을 시작하지 않음. 과거 작업의 결과와 현재 연결 version을 구분. |
| 실패·취소·복귀·재시도·중복·동시 변경 | G-R/G-X. 타 계정 작업은 은닉; 반복 조회로 재연결/해제하지 않음. |
| 검색·정렬·페이지 | 단건. |
| 외부 의존·관련 영향·상세 설계 | 공급자 재조정은 account 내부 작업; 공개 임의 callback 접수 엔드포인트로 쓰지 않음. |
