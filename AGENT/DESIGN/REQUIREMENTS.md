# 요구사항 정의서 — 현재 FE·Medium 재현

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

기준일: 2026-12-02 · 구현 기준: Git `16ce5ac` · 원본 기준: 저장소 `medium/`의 보관 자료

재검토일: 2026-12-03 · 대조 HEAD: `1cae5a1` · 기능 요구 71개 / 공통 품질 요구 9개. 최초 작성 이후의 재검토 결과는 [작성·재검토 결과](../../TODO/REQUIREMENTS_01_RESULT.md#review-20261203)에 기록한다.

추가 반복 검토는 [행동·권한·확정 시점 대조 결과](../../TODO/REQUIREMENTS_01_RESULT.md#iterative-review-20261203)를 따른다. 같은 요구의 세부 동작을 보완한 경우 기존 ID를 유지한다.

**최신 재검토 — 2026-12-05:** HEAD `664fa09`에서 FE·보관 Medium을 다시 대조하고, FE 구현·보관 화면/흐름에 없는 통계 인정 정의를 공식 자료로 보완했다. 기능 71개·품질 9개와 기존 ID를 유지한다. [이번 판정·공식 출처·후속 영향](../../TODO/REQUIREMENTS_01_RESULT.md#review-20261205)을 현재 검토 기록으로 읽으며, 과거 완료 표시는 당시 범위의 결과로 보존한다.

**목표는 현재 FE와 Medium 원본의 멤버십·구독·결제 흐름·혜택·이용 조건을 포함한 기능 전체를 유지하면서 실제 서버로 연결하는 것이다.** 무료화·멤버십 안내 주석 처리·AI 콘텐츠 생성·새 문의/탈퇴 정책은 재현 이후 별도 작업이다.

제품 범위는 [현재 결정](../PROJECT_SCOPE.md#reproduction-baseline-20261202), 진행 상태는 [실행 계획](../../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#current-progress)을 따른다. 이번 산출물은 요구사항 정의서이며 기능 명세·DB/API 설계·실제 연동 완료와 구분한다.

## 1. 목적·근거·적용 방법

재현 대상은 독자가 글을 발견하고 읽고 저장하며, 회원이 글을 작성·발행하고 다른 사람과 소통하는 모바일 서비스다. Member·Friend 구독과 결제, 등급별 혜택과 제한도 같은 서비스의 일부다. 기존 화면·메뉴·진입·입력·성공·오류·취소·복귀 동작을 보존하는 요구사항을 기준으로 기능 명세와 서버 계약을 작성한다.

| 근거 | 용도 | 해석 범위 |
| --- | --- | --- |
| [현재 FE](../../FE/src/features/), [탐색 연결](../../FE/src/app/navigation/AppNavigator.tsx) | 실제 화면·동작·상태·권한 조건의 기준 | mock 성공과 실제 인증·결제·서버 저장을 구분 |
| [Medium 원본 색인](../../medium/README.md), [R2](../../medium/REVIEW_R2.md) | 보관된 63개 흐름·273개 단계·고유 화면 200장 | 2026-11-18 조사 자료. 최신 Medium의 모든 기능으로 범위를 자동 확대하지 않음 |
| [공식 자료 보완 결정](../PROJECT_SCOPE.md#medium-official-fallback-20261205), [이번 직접 확인 기록](../../TODO/REQUIREMENTS_01_RESULT.md#official-evidence-20261205) | FE·보관 원본에 없는 기존 기능의 정의 보완 | 출처·확인일·플랫폼·차이를 기록. 로컬에 이미 있는 동작의 교체나 새 기능 추가 근거로 사용하지 않음 |
| [원본 비교 요구](../../TODO/MEDIUM_PARITY/REQUIREMENTS_01.md), [비교 기준 데이터](../../TODO/MEDIUM_PARITY/comparisonBaseline.json) | S/F/T/R/U/C 식별자와 관찰 근거 | 원본 관찰 R 1,395개를 서비스 기능 1,395개로 세지 않음 |
| [UXUI_AGENT](../UXUI_AGENT/README.md) | 화면/동작 재현 기준과 사용자 수용 차이 | 관찰되지 않은 Medium 내부 동작을 추측해 확정하지 않음 |
| [SOFTWARE_AGENT](../SOFTWARE_AGENT/README.md), [FE 인계](../../TODO/FE_MEDIUM_BACKEND_HANDOFF.md) | 데이터 소유권·일관성·외부 연동의 설계 입력 | FE 타입을 그대로 DB 테이블·HTTP 계약으로 확정하지 않음 |
| [6단계 결과](../../TODO/FE_MEDIUM_PARITY_22_RESULT.md#boundaries), [모바일 결과](../../TODO/FE_MOBILE_EXECUTION_01_RESULT.md#current-mobile-status), [백로그](../../TODO/FE_MEDIUM_PARITY_BACKLOG.md#current-residuals) | 구현/검증 상태, 미지원·수용·보류의 경계 | 기존 검사 결과를 이번 작업의 새 실행 증거로 재사용하지 않음 |
| [Web](../../Web/README.md) | 기존 공개 안내 사이트의 유지 범위 | 현재 사이트를 서버 문의 접수·새 운영 정책으로 변경하는 근거로 사용하지 않음 |

### 기준 충돌과 완료의 의미

1. 최신 사용자 지시인 **현재 FE·보관 Medium의 전체 재현**을 우선한다. 과거 무료 출시·최소 뉴스 MVP 계획으로 현재 기능을 축소하지 않는다.
2. FE에서 동작이 확인되면 그 입력·상태·권한을 보존한다. 원본과 차이가 있으면 기존 판정을 링크하고 차이를 숨기지 않는다. 차이를 발견했다는 이유만으로 현재 화면을 다시 설계하지 않는다.
3. 원본에만 확인된 기능은 재현 근거로 기록한다. 가격·분기·동작이 자료에 없으면 만들어 낸 값을 ‘Medium과 동일’이라고 확정하지 않는다.
4. 아래 요구는 현재 구현 사실과 후속 연동의 목표를 함께 기록한다. 수용 기준은 **실제 연동을 완료했다고 판정할 때 확인할 결과**이며, 문서 작성 자체의 테스트 통과를 뜻하지 않는다.
5. 요구 ID는 `REQ-영역-번호`, 공통 품질 ID는 `NFR-번호`를 사용한다. 기존 원본 R ID와 구분하고, 후속 기능 명세·DB/API 계약·검증에서 같은 ID를 연결한다.
6. 누락·모호함은 **현재 FE 코드와 보관 Medium 자료를 우선하고, 둘에 없는 내용은 Medium 공식 문서를 직접 확인해 보완**한다. 최신 공식 동작이 로컬과 다르면 차이를 기록하고 로컬 기준을 유지한다. 공개되지 않은 내부 규칙은 확인 범위와 영향을 남기며 새 사용자 정책 선택으로 돌리지 않는다. fixture 계정·예시 수치·모의 처리 지연은 운영 정책으로 확정하지 않는다. 멤버십·구독·결제·혜택 유지와 Facebook/P01 제외 등 최신 사용자 결정은 이 자료 해석에도 우선한다.

## 2. 사용자·권한·범위

| 사용자·주체 | 현재 재현할 행동 | 경계 |
| --- | --- | --- |
| 비로그인 방문자 | 현재 허용된 홈·탐색·본문·공개 대상 읽기 | 개인 저장·반응·댓글·작성 등은 기존 로그인 유도를 유지. 비로그인에게 모든 멤버십 혜택을 열지 않음 |
| Free 회원 | 개인 읽기·저장·목록·반응·댓글·팔로우·프로필·작성/발행 | 작성자와 독자는 별도 가입 유형으로 나누지 않음. 다른 사용자의 관리 권한을 얻지 않음 |
| Member | Free의 기능과 Member 혜택 | 듣기·오프라인 등의 자격을 확인. 단순 로그인과 유료 멤버십을 구분 |
| Friend | Member 혜택과 Friend 혜택 | 다른 작가의 회원 전용 글 Friend Link·커스텀 아이콘 등 기존 조건 유지 |
| 대상 소유자 | 자신의 초안·글·목록·댓글·프로필 관리 | 자신의 글 발행권과 Publication 제출/관리 권한을 구분. 자신의 회원 전용 글 Friend Link는 작성자 조건 적용 |
| 결제·인증·발송 공급자 | 거래·세션·발송의 실제 결과 제공 | 클라이언트 성공 문구만으로 권한·거래 확정을 만들지 않음 |

현재 기능은 모두 설계 대상이다. 구현 순서는 의존성에 따라 정하되 일부 기능을 최소 MVP에서 제외하는 순서로 해석하지 않는다. 멤버십·결제 안내와 기존 혜택 제한을 제거하거나 주석 처리하지 않는다.

### 공통 탐색과 개인 공간

| 진입 | 현재 유지할 동작 | 연결 요구·근거 |
| --- | --- | --- |
| 하단 탐색 | Home·Explore·Library·Profile 네 탭, 기본 Home, 방문 이력에 따른 뒤로가기를 유지한다. Library/Profile의 개인 화면은 로그인 상태와 계정 수명에 맞게 전환한다. | REQ-AUTH-003/004, NFR-004, [MainTabs](../../FE/src/app/navigation/MainTabs.tsx) |
| Library | Your lists·Saved lists·Digest·Highlighted·Reading history를 구분한다. 내 목록 생성과 타인 목록 저장은 별개이며 각 탭에서 해당 글/목록/구절로 이동한다. 빈 상태의 탐색 안내·목록 생성·안내 배너 닫기를 유지한다. | REQ-LIST-001/002/005, REQ-READ-003/005, REQ-NOTI-004, [LibraryScreen](../../FE/src/features/bookmarks/LibraryScreen.tsx) |
| 내 Profile | Stories·Lists·About, Stories의 Public/Unlisted 필터와 Drafts, 통계·편집·설정, 미완료 온보딩의 Continue setup을 유지한다. About의 소개가 없으면 소개 작성으로 연결한다. | REQ-SOC-001, REQ-WRITE-004/007, REQ-AUTH-005, REQ-STATS-001, [ProfileScreen](../../FE/src/features/profile/ProfileScreen.tsx) |
| 공개 작가/Publication | Stories·Lists·About, 고정 글 표시·관계 목록·공개 목록·소개/웹사이트·공유/관계 메뉴를 유지한다. 내 프로필의 Unlisted 필터를 타인의 공개 조회에 제공하지 않는다. | REQ-SOC-001/002/003/007, REQ-LIST-005, REQ-SHARE-001, [PublicIdentityScreen](../../FE/src/features/community/PublicIdentityScreen.tsx) |

공개 프로필의 고정 글은 현재 조회 데이터의 표시이며 고정/해제 관리 기능의 추가 요구가 아니다. [관계 목록](../../FE/src/features/community/ConnectionsScreen.tsx)의 팔로워 예시 목록이 비어 있거나 About의 가입 월이 고정 예시인 것을 실제 운영 집계/가입일 정책으로 사용하지 않는다.

### 현재 범위 밖과 기존 지원 경계

| 항목 | 처리 |
| --- | --- |
| 무료 서비스 전환·멤버십 안내 주석 처리 | 재현 후 별도 작업. 현재 구독·결제 연동 요구를 없애는 근거가 아님 |
| RSS/AI 수집·생성·운영자 검수 시스템 | 재현 후 별도 도메인. 이미 존재하는 수준별 읽기 UI/예시 데이터는 유지 |
| 새 서버 문의·새 계정 삭제 정책·앱 다국어 확대 | 이번 재현 요구에 추가하지 않음. 기존 Web·앱의 동작을 유지하고 후속 서비스 전환에서 다룸 |
| 읽기 기록 삭제 후 Undo | 기존 범위 제외 유지. 삭제 전 확인·취소와 구분 |
| 초안 목록 직접 삭제 | 현재 FE 명령 없음·보관 원본 실행 미수록. 현재 필수 과제로 추가하지 않음 |
| 발행 글 수정·삭제·Publication 생성/운영 | 현재 작성·발행·내 글 조회와 구분. 실행 흐름이 없는 관리 명령을 ‘자신의 글 관리’라는 표현만으로 추가하지 않음 |
| 사진/구분선 경계를 넘는 읽기 선택 | 기존 미지원 경계 유지. 작성기의 사진 경계 선택은 유지 |
| AirPlay·재생 큐·정책 본문 개인 선택 등 | 기존 미지원·미확인 판정 보존. 보이는 메뉴/설명만으로 새 구현 범위를 만들지 않음 |
| 픽셀·폰트·크기, 이미 수용한 아이콘/차이 | 기존 판정 유지. 이번 서버 설계의 선행 재작업으로 요구하지 않음 |
| 최신 Medium의 신규 상품·기능 | 보관된 원본과 현재 FE에 없는 기능을 자동 추가하지 않음 |

## 3. 기능 요구사항

<a id="req-auth"></a>

### 3.1 인증·계정·온보딩

현재 FE 관찰(변경 전): Google·Facebook·Apple·X·Email의 모의 로그인, 이메일 코드, 로그아웃, 계정별 온보딩. 실제 OAuth·인증 메일·세션 영속 저장은 미연결이다. [인증 선택 화면](../../FE/src/features/auth/AuthDialogs.tsx)의 가입은 Google/Facebook/Apple/Email, 로그인은 여기에 X를 포함한다. [onboarding](../../FE/src/features/onboarding/)의 계정별 진행을 유지한다.

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-AUTH-001 | Facebook을 제외한 가입 Google/Apple/Email·로그인 Google/Apple/X/Email의 선택 흐름을 실제 인증으로 연결한다. | 제공자 선택→처리→성공/취소/실패를 구분. 성공한 인증 주체만 세션이 되고 제공자·앱 계정의 연결을 확인한다. UI 범위를 임의로 Google만으로 축소하지 않는다. |
| REQ-AUTH-002 | 이메일 입력·6자리 코드 확인·재전송·만료·재시도를 제공한다. | 이메일 가입의 이름 입력과 Terms/Privacy 열람·입력 화면 복귀를 유지한다. 잘못된 코드·만료·이전 재전송 세대의 결과를 성공으로 처리하지 않는다. 실패 후 수정·재시도가 가능하고 실제 발송/검증 결과를 반영한다. 모의 계정 목록과 코드 유효 시간 설정을 운영 가입 제한·고정 만료 정책으로 오인하지 않는다. |
| REQ-AUTH-003 | 로그인 유도 후 원래 행동의 맥락으로 복귀한다. | 취소하면 기존 화면이 유지된다. 로그인 성공만으로 저장·댓글 등 개인 변경을 자동 재실행하지 않는 현재 동작을 보존한다. |
| REQ-AUTH-004 | 로그아웃·계정 전환·세션 복원에서 개인 상태를 분리한다. | 로그아웃 전 확인·취소를 제공하고 실패 시 기존 세션을 유지한다. A→B→A 및 같은 계정 재로그인 때 오래된 초안·시트·오류·응답을 새 세션에 노출하지 않는다. 서버의 확정 데이터는 다시 조회할 수 있다. |
| REQ-AUTH-005 | 관심사·추천 대상 선택과 온보딩 진행을 저장·재개한다. | 최소 3개 관심사→추천 팔로우→알림→멤버십 안내/완료를 유지한다. 환영·멤버십 단계는 계정 기록의 표시 조건을 따른다. 관심사는 Next로 확정하고 추천 팔로우는 개별 조작 시 저장하며 필수 팔로우 수를 추가하지 않는다. 닫기/재진입과 프로필의 이어 하기를 지원한다. |
| REQ-AUTH-006 | 온보딩 알림 선택과 실제 OS 권한을 분리한다. | Enable Notifications와 Skip this step을 구분한다. OS 거부도 선택 결과로 저장하고 계속 진행할 수 있으며 조회/요청 실패·미지원에는 재시도/건너뛰기를 제공한다. 앱 선택 저장을 OS 허용·기기 등록·발송 성공으로 간주하지 않는다. |

[OnboardingScreen](../../FE/src/features/onboarding/OnboardingScreen.tsx)의 Continue reading은 구매 없이 온보딩을 완료하는 경로다. 멤버십 구매 경로도 유지하며, 이 우회 경로를 유료 혜택의 무료 개방으로 해석하지 않는다. 단계/응답 유실 복구는 [계정별 진행 source](../../FE/src/features/onboarding/onboardingSource.ts)를 따른다.

<a id="req-membership"></a>

### 3.2 멤버십·구독·결제·혜택

현재 구현: `free / member / friend`, `monthly / annually`, 계정별 모의 구매와 혜택 검사. 실제 청구·영수증 검증·구독 영속 상태·복원/갱신/해지는 미연결이다. **실제 연동은 후속 구현 대상이며 무료화 이유로 제외하지 않는다.** 근거: [F54 원본](<../../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>), [types](../../FE/src/features/membership/types.ts), [선택 화면](../../FE/src/features/membership/MembershipSheet.tsx), [상태 전이](../../FE/src/features/membership/createMembershipSession.ts), [현재 source](../../FE/src/features/membership/createMockMembershipSource.ts).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-MEM-001 | 온보딩·설정·혜택 제한 지점에서 같은 멤버십 선택으로 연결한다. | 로그인 필요 시 기존 로그인 안내를 표시한다. 진입점에 따라 동일한 계정의 플랜·혜택 상태가 다르게 보이지 않는다. |
| REQ-MEM-002 | Member/Friend와 월간/연간 선택, 가격·혜택 안내를 유지한다. | 기본 월간 선택, 주기 변경 시 선택/진행 상태 초기화를 유지한다. 보관본 Member 6.98 SGD/월·Friend 19.98 SGD/월은 재현 표시값이다. 연간 가격은 원본/FE에 없어 임의 계산하지 않는다. |
| REQ-MEM-003 | 실제 구매에서는 조회한 상품·주기·통화·가격과 구매 대상을 일치시킨다. | 외부 상품의 가격과 계정·상품 식별자를 검증하고 잘못된/미확인 상품을 청구하지 않는다. 보관본 가격을 모든 국가의 실제 판매가로 사용하지 않는다. 실제 상품 설정은 연동 명세의 책임이다. |
| REQ-MEM-004 | 선택→처리 중→성공 확인→환영→읽기/원래 화면 복귀를 유지한다. | `choosing → pending → success → welcome` 순서를 보존한다. 성공 안내만 만들고 자격은 바뀌지 않는 불일치를 허용하지 않는다. |
| REQ-MEM-005 | 구매 오류·닫기·취소·계정 전환을 처리한다. | 실패 시 선택을 유지해 재시도할 수 있다. 처리 중 중복 선택을 막고, 닫기/로그아웃 후 늦은 결과가 다른 화면·계정의 성공으로 나타나지 않는다. |
| REQ-MEM-006 | 구매 응답과 확정된 계정별 구독 기록이 일치한 뒤 성공을 표시한다. | 사용자·등급·주기·요청 식별·확정 시각을 검사한다. 화면이 닫혔다는 이유로 이미 확정된 외부 거래까지 취소됐다고 판단하지 않으며 재조회로 확인한다. |
| REQ-MEM-007 | 같은 구매의 중복 처리와 오래된 결과의 덮어쓰기를 막는다. | 동일 요청의 재처리는 동일 결과를 확인하고 다른 상품/주기와 같은 요청 키를 재사용하면 충돌로 처리한다. 과거 결과가 최신 계정의 확정 플랜을 되돌리지 않는다. |
| REQ-MEM-008 | 현재 플랜 표시와 변경 제한을 유지한다. | 같은 등급·주기의 선택은 비활성화한다. 현재 FE의 Friend→Member 직접 선택 제한을 유지하며 새 다운그레이드 UI를 임의로 추가하지 않는다. 다른 주기/상위 플랜의 실제 적용 시점은 공급자 결과와 일치시킨다. |
| REQ-MEM-009 | 구독 혜택을 로그인·현재 세션·확정 등급으로 검증한다. | 아래 혜택 표를 유지한다. 버튼 표시뿐 아니라 실제 실행 시에도 재검사하고 계정/자격 변경으로 권한을 잃은 작업을 계속 실행하지 않는다. |
| REQ-MEM-010 | 재로그인·앱 재실행·구매 복원에서 확정 구독을 다시 조회한다. | 계정과 거래의 소유권을 확인하고 이미 구매한 동일 거래를 재청구하지 않는다. 클라이언트 저장값만으로 Member/Friend를 부여하지 않는다. |
| REQ-MEM-011 | 갱신·해지·만료·취소/환불 등 실제 구독 결과와 혜택 상태를 동기화한다. | 제공자가 확정한 유효 기간·취소 효력을 반영하고 중복/역순 이벤트에도 같은 최종 권한으로 수렴한다. 해지 요청과 즉시 권한 박탈을 같은 것으로 추정하지 않는다. 현재 원본에는 해당 화면/순서가 미수록이므로 실제 연동 명세에서 공급자 계약을 확인한다. |
| REQ-MEM-012 | 혜택 설명과 실제 구현 범위를 구분한다. | 아래 ‘설명만 있는 혜택’은 안내를 유지하되 실행 기능의 구현 완료로 표시하지 않는다. FE·보관 원본에 없는 새 실행 흐름은 추가하지 않는다. 회원 전용 글의 표시는 유지하고, 현재 허용된 본문 진입에 자료에 없는 차단 화면·무료 열람 횟수를 추가하지 않는다. |

#### 현재 실행 혜택의 권한 표

아래는 [hasMembershipBenefit](../../FE/src/features/membership/types.ts)와 [Friend Link의 작성자 예외](../../FE/src/features/sharing/ShareSheet.tsx)를 함께 반영한 현재 재현 계약이다.

| 실행 혜택 | 비로그인 | Free | Member | Friend |
| --- | --- | --- | --- | --- |
| 오디오 듣기 | 불가·로그인 유도 | 멤버십 유도 | 허용 | 허용 |
| 목록 오프라인 다운로드/읽기 | 불가·로그인 유도 | 멤버십 유도 | 허용 | 허용 |
| 다른 작가의 회원 전용 글 Friend Link | 불가 | Friend 유도 | Friend 유도 | 허용 |
| 자신의 회원 전용 글 Friend Link | 불가 | 작성자 조건으로 허용 | 작성자 조건으로 허용 | 허용 |
| 커스텀 앱 아이콘 | 불가·로그인 유도 | Friend 유도 | Friend 유도 | 허용·플랫폼 지원 검사 |

일반 공개 글은 일반 공유 링크를 사용한다. Friend Link는 회원 전용 대상 여부와 작성자/구독 자격을 함께 확인한다. 혜택 표를 ‘모든 로그인 회원 무료’로 바꾸지 않는다.

#### 관찰값과 미구현 설명의 경계

- F54에는 월간 선택·로딩·구매 성공·환영·홈 복귀가 있다. 스토어 확인창·영수증·복원·갱신·해지는 수록되지 않았다. REQ-MEM-003/010/011은 실제 구독 연동을 위한 요구이며 이미 원본 화면에서 검증한 동작이 아니다.
- FE는 연간 선택과 `Annual plan · price unrecorded` 안내, `Save up to $39` 문구를 보존한다. 이를 연간 가격·할인 계산식의 근거로 쓰지 않는다.
- Member 안내의 회원 전용 글 읽기·작가 지원/수익화·Mastodon·커스텀 도메인·Publication 생성은 **안내 문구**다. 현재 FE에 없는 정산·Mastodon 서버·도메인 연결·Publication 생성 화면까지 구현됐다고 기록하지 않는다. 현 재현에서는 안내와 현재 실행 가능한 혜택을 유지하며 설명 문구만으로 새 기능을 추가하지 않는다.
- 현재 본문은 회원 전용 표시를 갖지만 실제 paywall 차단은 연결돼 있지 않다. 이는 모든 글을 무료화한다는 제품 결정이 아니다. 연동 명세는 현재 읽기 진입과 Friend Link 자격을 기준으로 작성하며, 자료에 없는 새 차단 화면이나 무료 열람 횟수를 지어내지 않는다.

<a id="req-discovery"></a>

### 3.3 홈·검색·토픽·추천

현재 구현: fixture 카탈로그·로컬 검색/페이지·관계에 따른 탐색. 실제 검색/추천 서버는 미연결이다. 근거: [feed](../../FE/src/features/feed/), [search](../../FE/src/features/search/), [topics](../../FE/src/features/topics/), [recommendations](../../FE/src/features/recommendations/).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-DISC-001 | Home의 For you·Following·Featured와 글 이동을 유지한다. | Following은 팔로우한 작가·Publication·토픽의 글을 연결한다. 탭별 로딩·빈 목록·오류·재시도·제공되는 추가 조회를 구분한다. 기존 항목을 중복 누적하지 않고 탭 복귀 맥락을 유지한다. |
| REQ-DISC-002 | Stories·People·Publications·Topics·Lists 검색을 제공한다. | 현재 검색창의 100자 입력 제한·지우기·결과 추가 조회를 유지한다. 검색 닫기/기기 뒤로가기는 검색어와 종류를 초기화해 Explore로 복귀한다. 검색어/종류 변경 후 이전 결과가 덮지 않으며 빈 결과·조회 실패를 구분한다. |
| REQ-DISC-003 | Explore 추천·토픽·Publication 상세, 관련 글·큐레이션 목록과 관계 조작을 제공한다. | 토픽·인기 글·Staff picks, Who to follow·Recommended publications의 더 보기, 관련 토픽과 See the full list 이동을 유지한다. 미수록 카드 내용을 만들어 채우지 않고 동일 대상의 상태를 공유한다. 관련 토픽을 계층형 분류로 바꾸지 않는다. |
| REQ-DISC-004 | 추천 조정·대상 필터·관심/관계 변경을 유지한다. | Following·Reading history·Muted·Suggestions와 All/Writers/Publications/Topics 필터, See all/추가 추천을 유지한다. Your interests의 토픽 팔로우 변경은 즉시 반영한다. Follow·Mute·Block을 반영하되 fixture 순서를 실제 추천 알고리즘으로 확정하지 않는다. |
| REQ-DISC-005 | Show less like this의 글 숨김과 Undo를 제공한다. | 확인 후 해당 글을 추천에서 숨기고 Undo로 숨김을 해제한다. 실패 시 재시도하며 저장 목록·기존 반응은 삭제하지 않는다. 작가 음소거·차단이나 읽기 기록 삭제 Undo와 구분한다. |

Show less의 제출·실패·복구 기준은 [RecommendationProvider](../../FE/src/features/recommendations/RecommendationProvider.tsx)의 현재 명령과 상태를 따른다.

검색 진입/닫기는 [SearchScreen](../../FE/src/features/search/SearchScreen.tsx), 발견 메뉴는 [ExploreSections](../../FE/src/features/search/ExploreSections.tsx), 추천 조정과 관심사 진입은 [RefineRecommendationsScreen](../../FE/src/features/recommendations/RefineRecommendationsScreen.tsx)이 근거다. 설정의 Your interests와 가입 온보딩의 임시 관심사 선택을 같은 저장 시점으로 합치지 않는다.

<a id="req-reading"></a>

### 3.4 본문·표시·하이라이트·읽기 기록

현재 구현: 원본/자체 예시/발행 글의 읽기와 메모리 개인 상태. 실제 콘텐츠 저장·접근권·영속 이력은 미연결이다. 근거: [article](../../FE/src/features/article/), [highlights](../../FE/src/features/highlights/), [reading-history](../../FE/src/features/reading-history/).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-READ-001 | 현재 읽기 화면의 제목·작성자·발행 정보·본문·사진·회원 전용 표시와 관련 행동을 유지한다. | 홈·목록·검색·내 글에서 같은 콘텐츠로 이동한다. 읽기 가능한 대상·오류·삭제/접근 불가를 구분하고 회원 전용 표시를 제거하지 않는다. |
| REQ-READ-002 | 현재 예시 콘텐츠의 사실/해석·설명 수준 선택과 기본 읽기 수준을 유지한다. | 초등·중등·고등·성인 선택이 같은 사건과 연결된다. 본문에서 바꾼 수준은 해당 읽기의 임시값이며 설정의 기본값을 바꾸지 않는다. 기본 수준은 저장으로 확정하며 제출 후 닫아도 저장을 계속한다. 실제 AI 생성·나이 수집을 추가하지 않는다. |
| REQ-READ-003 | 구절 선택·개인 하이라이트 저장/해제·목록 재진입을 제공한다. | 본문과 Highlighted 탭 양쪽에서 자신의 하이라이트를 제거할 수 있다. 목록은 저장 시각 내림차순·ID 순이며 선택 시 원문 구절 위치로 이동한다. 글 ID·본문 버전·UTF-16 범위·문자열을 검증하고 유효하지 않은 원문 위치는 안내하며 다른 구절에 표시하지 않는다. |
| REQ-READ-004 | 구절 복사·인용 댓글·공유를 제공한다. | 현재 읽을 수 있는 구절의 Copy는 로그인 없이 가능하며 실패 시 선택을 유지해 재시도한다. 개인 하이라이트·댓글 작성의 로그인 조건과 구분한다. 인용/공유에 같은 버전·구절을 전달한다. 읽기 사진 경계 선택과 정책 본문의 개인 선택 미지원은 보존한다. |
| REQ-READ-005 | 읽기 기록·개별 삭제·전체 삭제·삭제 전 확인/취소를 유지한다. | 로그인 계정의 활성 본문 진입을 기록하고 재방문 시 같은 글의 방문 시각을 갱신한다. 완독 판정과 구분한다. 삭제하면 기록과 Viewed 표시를 갱신하고 취소하면 유지한다. 삭제 후 Undo를 추가하지 않으며 이후 새 방문은 새 기록으로 처리한다. |

기록 시점은 [ReadingHistoryProvider](../../FE/src/features/reading-history/ReadingHistoryProvider.tsx), 계정별 변경은 [읽기 기록 store](../../FE/src/features/reading-history/createReadingHistoryStore.ts)를 따른다. 백그라운드 미리보기를 열람 완료·통계의 Reads로 간주하지 않는다.

구절 메뉴는 [PassageMenu](../../FE/src/features/highlights/PassageMenu.tsx)·[PassageReader](../../FE/src/features/highlights/PassageReader.tsx), 목록 제거/정렬은 [HighlightList](../../FE/src/features/highlights/HighlightList.tsx), 기본 수준 저장은 [DefaultLevelSheet](../../FE/src/features/settings/DefaultLevelSheet.tsx)가 근거다. 구절 메뉴의 더보기는 미수록 항목 안내이며 새로운 선택 행동을 뜻하지 않는다.

<a id="req-editor"></a>

### 3.5 작성·초안·사진·발행

현재 구현: 문서 편집·자동 저장·재개·발행과 앱 내부 읽기 연결. 저장소는 메모리이며 실제 업로드·영속 발행은 미연결이다. 근거: [editor](../../FE/src/features/editor/), [문서 모델](../../FE/src/features/editor/editorModel.ts), [draftSource](../../FE/src/features/editor/draftSource.ts).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-WRITE-001 | 제목·본문·블록과 인라인 서식을 편집·저장한다. | 문단·제목·부제·인용·목록·구분선·코드, 굵게·기울임·링크를 재개 후 유지한다. FE 문서 모델의 구조/버전을 보존하며 전부 평문으로 손실시키지 않는다. |
| REQ-WRITE-002 | Undo/Redo와 작성기의 사진 경계 선택을 유지한다. | 텍스트·서식·사진을 포함한 되돌리기/다시 실행이 같은 문서 상태를 복원한다. native의 Select across photos/Finish photo selection과 기존 Copy/Cut/Paste 입력 경로를 보존한다. 읽기 기록 Undo나 읽기 본문 사진 경계 지원과 혼동하지 않는다. |
| REQ-WRITE-003 | 카메라·기기 사진·Unsplash 검색 경로의 사진 삽입과 사용자 멘션을 제공한다. | 권한 거부·선택 취소·파일 준비 실패를 구분하고 오래된 선택이 최신 삽입을 덮지 않는다. 사진을 포함한 선택 영역의 삭제·대체와 이미지 설명/출처 데이터 보존을 유지한다. 별도의 사진 설명 편집 화면이 있다고 간주하지 않는다. 멘션은 표시 이름과 별개로 대상을 식별한다. |
| REQ-WRITE-004 | 초안을 자동 저장·목록 조회·재개하고 이탈 시 저장 결과를 확인한다. | 저장 실패 시 다시 저장하고 나가기·계속 작성·저장하지 않은 변경 버리고 닫기를 구분한다. 마지막 선택은 초안 전체 삭제가 아니다. 서버 연동 후 재실행에도 자신의 저장 초안을 복원하며 다른 계정 초안을 열지 못한다. |
| REQ-WRITE-005 | 발행 전 입력·0~5개 토픽·Publication·Public/Unlisted 선택을 검증한다. | 공백이 아닌 제목과 본문 텍스트 또는 이미지가 필요하다. 토픽은 중복 없이 선택하며 기본은 토픽 없음·Publication 없음·Public이다. mock Publication 두 곳의 허용 목록을 운영자의 실제 작성권으로 오인하지 않는다. |
| REQ-WRITE-006 | 작성자의 발행 결과를 내 글·프로필·읽기·통계에 연결한다. | 기존 회원의 개인 작성/발행을 운영자 전용으로 축소하지 않는다. 같은 발행 명령 재시도는 같은 결과를 확인하며 응답 유실 때문에 중복 글을 만들지 않는다. |
| REQ-WRITE-007 | 발행 후 초안 종결과 공개 탐색을 일관되게 처리한다. | 성공한 초안을 늦은 자동 저장으로 되살리지 않는다. 초안·Unlisted는 공개 검색/피드에서 제외하고 Unlisted의 링크 읽기와 소유자 목록 조회를 구분한다. |

사진 경로는 [ImagePickerSheet](../../FE/src/features/editor/ImagePickerSheet.tsx), 미저장 이탈은 [작성 화면](../../FE/src/features/editor/StoryEditorScreen.tsx), 발행 기본값/검증은 [publishing](../../FE/src/features/editor/publishing.ts)과 [발행 미리보기](../../FE/src/features/editor/PublishPreview.tsx)가 근거다. 현재 Unsplash 검색은 로컬 예시 source이며 실제 외부 검색·업로드 성공과 구분한다.

| 작성/발행 조작 | 현재 보존할 조건 |
| --- | --- |
| 링크 서식 | [safeLink](../../FE/src/features/editor/editorModel.ts)는 http/https와 호스트를 검사하고 스킴이 없으면 https를 보완한다. 인증정보가 든 URL·실행 스킴·공백이 든 주소는 거부한다. 발행 본문의 링크 열기 실패/재시도는 [useDocumentLink](../../FE/src/features/editor/useDocumentLink.ts)를 따른다. |
| 사진 삭제 | [RichDocumentBody](../../FE/src/features/editor/RichDocumentBody.tsx)의 사진 선택→삭제와 표시 실패→재시도/삭제를 유지한다. Undo는 문서 상태를 복원하며 삭제된 외부 파일이 복구됐다는 뜻이 아니다. |
| 발행 옵션·미리보기 | [PublishTopics](../../FE/src/features/editor/PublishTopics.tsx)는 검색·지우기·칩 제거·최대 5개 선택 후 Save, Publication은 No publication 포함 선택 후 Select로 적용한다. 제출 전 뒤로가기는 임시 선택을 버린다. Unlisted는 토글 시 초안 설정에 반영되며 Edit·본문 전체 미리보기로 이동해도 작성 내용을 유지한다. |
| 발행 확정 | 실패는 문서/선택을 보존해 재시도한다. 결과 불명 상태는 새 발행을 만들지 않고 Check publish result로 같은 요청 결과를 확인한다. 처리 중/결과 불명에는 편집·닫기·옵션 변경을 제한한다. Publication 선택은 현재 모의 작성권으로 바로 발행하는 경로이며 별도의 제출 심사·승인 UI를 추가하지 않는다. |

<a id="req-library"></a>

### 3.6 저장·개인/공개 목록·메모·순서

현재 구현: 계정별 목록과 공개 투영, 충돌 처리·Remove Undo. 실제 DB·오프라인 파일 영속성은 미연결이다. 근거: [bookmarks](../../FE/src/features/bookmarks/), [public-lists](../../FE/src/features/public-lists/).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-LIST-001 | 글을 하나 이상의 목록에 저장·해제한다. | Save to에서 선택한 변경은 Done으로 적용하고 제출 전 닫기는 취소한다. 저장 여부는 전체 목록 소속을 기준으로 한다. 한 목록에서 제거해도 다른 목록 소속·원문·반응은 유지한다. |
| REQ-LIST-002 | 목록 생성·이름/설명 편집·삭제를 제공한다. | 정규화한 이름은 필수·60자 이내·대소문자 구분 없는 중복 금지, 설명은 선택·280자 이내다. 새 일반 목록은 기본 공개이며 생성 시 비공개를 선택할 수 있다. 기본 Reading list는 이름/설명 편집·공개 전환·삭제를 제공하지 않는다. 일반 목록 삭제는 확인 후 실행하며 원문 글은 삭제하지 않는다. |
| REQ-LIST-003 | 목록 항목의 메모·순서 변경과 저장/취소를 제공한다. | 메모는 목록 항목에 귀속되며 공백뿐인 메모 제출은 기존 메모를 제거한다. 미제출 변경 취소는 기존 상태를 유지한다. 이미 제출한 저장과 단순 시트 닫기를 구분하고 충돌 시 다른 변경을 조용히 덮어쓰지 않는다. |
| REQ-LIST-004 | 항목 제거와 해당 제거의 Undo를 제공한다. | 메모·가능한 인접 순서까지 복구한다. 원문이나 별도로 삭제한 오프라인 캐시까지 복구했다고 표시하지 않는다. |
| REQ-LIST-005 | 일반 목록의 공개/비공개와 타인 공개 목록 읽기·저장을 제공한다. | 공개/비공개 변경은 안내·확인/취소를 거치며 공개 시 목록 메모도 방문자에게 보인다. 자신의 목록은 Saved lists에 중복 저장하지 않는다. 타인 목록 저장/해제와 개별 글 저장을 구분하며 비공개/삭제 후 접근·저장 투영을 갱신한다. 다시 공개해도 이전 저장을 자동 복원하지 않는다. |
| REQ-LIST-006 | 소유자 관리와 방문자 반응·댓글·공유 권한을 분리한다. | 공개 방문자가 소유자의 메모·순서·공개 설정을 바꾸지 못한다. 기본 비공개 목록을 공통 반응 모델에 표시해도 타인 공개 대상으로 취급하지 않는다. |

목록 조작의 확정 시점은 다음과 같이 구분한다.

| 조작 | 현재 동작과 근거 |
| --- | --- |
| Save to 선택 | [SaveToListSheet](../../FE/src/features/bookmarks/SaveToListSheet.tsx)의 Done은 사용자가 변경한 목록 소속만 반영한다. 도중에 새 목록 생성을 완료했다면 Save to를 취소해도 그 목록 자체는 삭제하지 않는다. |
| 북마크 진입 차이 | [ArticleBookmarkControl](../../FE/src/features/bookmarks/ArticleBookmarkControl.tsx)의 compact 버튼 또는 일반 목록 소속이 있는 글은 Save to를 연다. 그 외 일반 버튼은 기본 Reading list 저장/해제를 바로 실행하며 별도 더보기로 Save to를 연다. 모든 북마크를 동일한 즉시 토글로 바꾸지 않는다. |
| 목록 생성/이름·설명 편집, 메모 | [ListEditorSheet](../../FE/src/features/bookmarks/ListEditorSheet.tsx)·[ListNoteSheet](../../FE/src/features/bookmarks/ListNoteSheet.tsx)는 제출 후 닫아도 저장을 계속한다. 제출 전 취소와 다르다. |
| 문자열 검증 | [이름 검증](../../FE/src/features/bookmarks/validateListName.ts)은 NFC 정규화·앞뒤 공백 제거·연속 공백 통합 후 유니코드 코드 포인트 60개를 센다. 설명은 NFC 정규화 후 코드 포인트 280개를 센다. |
| 순서 변경 | [ReorderListEditor](../../FE/src/features/bookmarks/ReorderListEditor.tsx)는 드래그와 위/아래 이동을 지원한다. Done 전 취소는 임시 순서를 버린다. 항목 구성이 바뀌면 최신 항목 재조회 후 편집하며 이미 제출한 저장은 화면 닫기로 취소하지 않는다. |
| 공개 전환·삭제 | [ListPrivacyDialog](../../FE/src/features/bookmarks/ListPrivacyDialog.tsx)의 확인 전 취소와 제출 후 Close를 구분한다. [ListActions](../../FE/src/features/bookmarks/ListActions.tsx)의 목록 삭제는 항목 제거 Undo와 별개이며 새 목록 복구 Undo를 추가하지 않는다. 공개 메모 표시는 [PublicListScreen](../../FE/src/features/public-lists/PublicListScreen.tsx)을 따른다. |

<a id="req-social"></a>

### 3.7 프로필·관계·반응·댓글·신고

현재 구현: 공통 상태/모의 source와 대상별 권한. 실제 신고 검토·제재 운영은 미연결이다. 근거: [profile](../../FE/src/features/profile/), [community](../../FE/src/features/community/), [reactions](../../FE/src/features/reactions/), [responses](../../FE/src/features/responses/), [moderation](../../FE/src/features/moderation/).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-SOC-001 | 내 프로필 편집과 작가 상세·글·관계 목록을 제공한다. | 이름 50자·소개 160자·대명사 최대 4개와 사진 편집의 Save/Cancel을 유지한다. 변경한 표시 정보가 새 사용자/인증 세션으로 해석되지 않는다. |
| REQ-SOC-002 | 작가·Publication·토픽의 팔로우/해제와 작가 이메일 구독을 구분한다. | 이메일 구독은 팔로우 중인 작가에만 허용하며 Publication·토픽에는 부여하지 않는다. 처음 팔로우할 때 이메일 구독은 꺼져 있고 팔로우 해제 시 함께 해제한다. 본인 작가 팔로우를 제공하지 않는다. 대상 종류/ID로 상태를 공유한다. |
| REQ-SOC-003 | 작가/Publication 음소거·해제와 작가 차단·해제·차단 목록을 유지한다. | 음소거는 추천 노출 제어이며 본문 직접 접근 거부와 다르다. 차단은 현재 글/목록 접근과 관계·응답 권한에 반영한다. 본인 차단은 거부하며 음소거/차단으로 기존 팔로우·저장·댓글을 삭제하지 않는다. 아래 진입별 기준을 따른다. |
| REQ-SOC-004 | 글·목록 박수와 총수/내 기여 조회·기여 취소를 제공한다. | 누를 때마다 1회·계정별 최대 50회, 길게 누르기/집계 버튼의 Claps 시트, 내 박수 전체 취소를 유지한다. 다른 사람의 기여를 삭제하지 않으며 미수록 독자 명단을 만들지 않는다. 사용자 수용 하트 아이콘을 단일 like 정책으로 바꾸지 않는다. |
| REQ-SOC-005 | 글·목록 댓글·답글 작성, 정렬, 본인 편집·삭제를 제공한다. | 공백만인 입력을 거부하고 현재 최대 5,000 UTF-16 코드 단위 제한과 앞뒤 공백 제거를 유지한다. 타인의 댓글 편집·삭제를 거부하고 아래 삭제/정렬 규칙을 따른다. 인용 댓글 본문 편집이 원래 인용을 변경하지 않는다. |
| REQ-SOC-006 | 토론 소유자의 개별 숨김/해제·숨긴 응답 조회·토론 종료/재개·전체 숨김과 이용 원칙 안내를 유지한다. | 댓글 작성자 편집권과 토론 소유자 관리권을 구분한다. 종료는 기존 표시를 유지하면서 새 작성·편집을 막고, 전체 숨김은 응답 목록도 숨긴다. 숨김은 삭제가 아니며 아래 상태 규칙을 따른다. |
| REQ-SOC-007 | 글·작가·목록·응답의 신고 사유 선택·제출·취소와 선택적 차단을 제공한다. | Spam/Harassment/Rules violation/AI-generated 중 사유가 필수다. 추가 설명은 선택·최대 2,000 UTF-16 코드 단위이며 작성자 ID가 있을 때 Also block을 제공한다. 본인 대상 신고를 거부한다. 신고와 선택한 차단은 함께 확정하고 실패를 접수 완료로 표시하지 않는다. 자동 제재를 추가하지 않는다. |
| REQ-SOC-008 | 댓글·답글 자체의 박수 반응과 취소를 제공한다. | 현재 댓글 반응은 계정별 켜기/끄기이며 글·목록의 최대 50회 박수와 다르다. 본인 댓글에는 반응하지 못하고 비로그인은 로그인으로 안내한다. 처리 중 중복 실행을 막으며 실패 후 같은 작업을 재시도한다. |
| REQ-SOC-009 | 긴 댓글 펼치기/접기와 답글 표시/접기·추가 표시를 제공한다. | Read more/Read less는 댓글 본문, Show/Hide replies는 답글 묶음을 제어한다. See more replies로 나머지 답글을 표시한다. 서로의 상태를 혼동하거나 접기로 데이터를 삭제하지 않는다. 원본에 없는 예시 댓글 뒷내용을 만들어 채우지 않는다. |

댓글·관계에서 모호하게 해석하지 않을 현재 규칙은 다음과 같다.

| 항목 | 현재 FE 기준 | 근거 |
| --- | --- | --- |
| 댓글 삭제 | 본문·인용을 비우고 삭제 상태로 표시한다. 답글이 없는 삭제 댓글은 목록에서 빠지며, 남은 답글이 있으면 부모 자리에 삭제 안내와 기존 작성자 표시를 유지한다. 작성자 익명화 정책으로 바꾸지 않는다. 삭제된 부모에 새 답글은 붙이지 않는다. | [모의 source](../../FE/src/features/responses/data/createMockResponseSource.ts), [ResponseCard](../../FE/src/features/responses/ResponseCard.tsx), [행 구성](../../FE/src/features/responses/responseRows.ts) |
| 정렬 | Most relevant는 최상위 댓글의 본인 작성 우선→관련도 내림차순→작성 시각 내림차순→ID 순이다. Most recent는 작성 시각 내림차순→ID 순이다. 답글은 작성 시각 내림차순→ID 순으로 부모 아래 표시한다. 관련도 예시값을 실제 추천 알고리즘으로 확정하지 않는다. | [responseRows](../../FE/src/features/responses/responseRows.ts) |
| 토론 상태 | open은 작성·편집을 허용한다. closed는 기존 응답을 표시하면서 작성·편집을 막는다. hidden은 일반 응답 목록을 숨기고 작성·편집을 막는다. 소유자의 숨김 관리와 재개를 유지하며 종료를 모든 변경의 일괄 금지로 해석하지 않는다. | [관리 UI](../../FE/src/features/responses/ResponseManagement.tsx), [모의 source](../../FE/src/features/responses/data/createMockResponseSource.ts) |
| 개별 숨김 | 부모 응답을 숨기면 하위 답글도 일반 목록에서 보이지 않는다. 데이터를 삭제하지 않으며 소유자의 Hidden responses에서 숨김 해제를 제공한다. | [표시 규칙](../../FE/src/features/responses/responseVisibility.ts), [관리 UI](../../FE/src/features/responses/ResponseManagement.tsx) |
| 작가 이메일 구독 | 작가 팔로우가 전제이며 전체 이메일 수신 설정과 개별 작가 구독 관계를 구분한다. 차단된 대상의 새 팔로우/이메일 구독은 거부한다. | [관계 타입](../../FE/src/features/community/types.ts), [FollowControl](../../FE/src/features/community/FollowControl.tsx) |
| 프로필 하위 편집 | 대명사는 후보 검색·중복 없는 최대 4개 선택·칩 제거를 제공한다. 하위 Done은 프로필 편집 중 값에 반영하고 최종 Save로 확정한다. 카메라/라이브러리 사진 선택도 상위 Save 전에는 임시값이다. 미제출 취소와 이미 제출한 저장 후 닫기를 구분한다. | [ProfileEditorSheet](../../FE/src/features/profile/ProfileEditorSheet.tsx), [PronounsEditor](../../FE/src/features/profile/PronounsEditor.tsx), [ProfilePhotoMenu](../../FE/src/features/profile/ProfilePhotoMenu.tsx) |
| 음소거와 차단 | 추천 피드/추천 토픽은 음소거·차단·글 숨김을 반영한다. 직접 Stories 검색·저장 글/읽기 기록의 본문 접근은 차단을 검사하며 음소거와 같게 처리하지 않는다. 토론 소유자가 차단한 작성자의 응답/하위 스레드 숨김도 보존한다. 타인의 모든 응답까지 일괄 삭제하는 정책은 아니다. | [기사 접근 구분](../../FE/src/features/moderation/articleModeration.ts), [추천 제외](../../FE/src/features/recommendations/useRecommendedArticles.ts), [검색](../../FE/src/features/search/SearchScreen.tsx), [응답 표시](../../FE/src/features/responses/responseVisibility.ts) |
| 응답 진입·집계 | 본문 하단은 최상위 응답 최대 3개 미리보기와 See all responses로 전체 시트를 연결한다. 댓글 수는 표시 가능한 미삭제 최상위 응답과 미수록 예시 집계를 합친 값이며 답글 수와 구분한다. 미수록 수치를 맞추기 위해 가짜 댓글을 만들지 않는다. | [ResponsePreview](../../FE/src/features/responses/ResponsePreview.tsx), [집계 규칙](../../FE/src/features/responses/responseVisibility.ts) |
| 응답 입력 취소·인용·삭제 | 답글/편집의 Cancel은 미제출 입력을 버리고 새 응답 입력으로 돌아간다. 새 인용 응답은 전송 전 인용만 제거할 수 있지만 저장된 인용 응답의 본문 편집은 인용을 변경하지 않는다. 댓글 삭제는 확인창의 Delete/Cancel을 구분한다. 대상 삭제/숨김·토론 종료로 제출이 불가능해지면 이유를 표시한다. | [ResponsesPanel](../../FE/src/features/responses/ResponsesPanel.tsx), [모의 source](../../FE/src/features/responses/data/createMockResponseSource.ts) |
| 신고 보조 링크 | 추가 설명 펼치기/접기, 이용 규칙과 저작권/상표권 등 별도 신고 안내 링크를 유지한다. 외부 링크 열기 실패는 재시도하며 외부 페이지 진입을 앱 내 신고 접수로 처리하지 않는다. | [ModerationDialogs](../../FE/src/features/moderation/ModerationDialogs.tsx), [신고 검증](../../FE/src/features/moderation/types.ts) |
| 박수·목록 소유권 | Claps 시트는 총수와 내 기여를 표시하고 자신의 기여만 취소한다. 타인 공개 목록 저장은 비로그인에게 로그인 안내, 소유자에게는 저장 버튼 미제공이다. | [ClapControl](../../FE/src/features/reactions/ClapControl.tsx), [SavePublicListControl](../../FE/src/features/public-lists/SavePublicListControl.tsx) |

응답의 정책 링크는 [PolicyArticle](../../FE/src/features/responses/PolicyArticle.tsx)·[정책 화면](../../FE/src/features/responses/PolicyArticleScreen.tsx)으로 이어지며 기존 본문·듣기·표시 설정·작성자 팔로우·박수·응답·저장·공유 진입과 뒤로가기를 유지한다. 이 재사용 경로를 정책 본문의 개인 하이라이트 지원으로 확대하지 않는다.

<a id="req-sharing"></a>

### 3.8 일반 링크·Friend Link·OS 공유·이미지

현재 구현: 링크 생성/복사·OS 공유·이미지 캡처/저장. `kostolany.invalid` 주소와 로컬 미리보기는 공개 서비스 주소가 아니다. 근거: [sharing](../../FE/src/features/sharing/), [로컬 링크 처리](../../FE/src/app/navigation/previewLinks.ts).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-SHARE-001 | 글·발행 글·작가·Publication·토픽·공개 목록·구절을 공유한다. | 대상 종류·ID와 목적지가 일치한다. 실제 연결 후 외부에서 열면 같은 대상 또는 접근 불가 안내로 연결하며 기존 앱 내 복사/OS 공유 동작을 유지한다. |
| REQ-SHARE-002 | Friend Link 생성·실행 시 대상과 자격을 재검사한다. | 회원 전용 글이고 작성자 본인 또는 Friend일 때 현재 동작을 허용한다. 자격이 없으면 기존 안내/멤버십 진입을 유지하며 공개 글에는 일반 링크를 사용한다. |
| REQ-SHARE-003 | 링크를 열 때 공개·삭제·권한 상태를 검사한다. | 개인 초안·비공개 목록을 일반 공개 링크로 노출하지 않는다. 링크 보유만으로 모든 개인 데이터에 접근할 수 없으며 Friend Link의 실제 권한은 서버가 판정한다. |
| REQ-SHARE-004 | 공유 대상/구절 카드의 이미지 미리보기·색상 선택·이미지 저장을 제공한다. | 구절은 본문 버전/범위를 검증하며 준비 완료된 카드만 저장한다. native 사진 보관함 저장과 Web 다운로드 전달을 구분하고 준비 실패·권한 거부·미지원을 처리한다. Share via의 링크·텍스트 공유와 이미지 파일 저장은 별개다. |

[ShareSheet](../../FE/src/features/sharing/ShareSheet.tsx)와 [공유 어댑터 타입](../../FE/src/features/sharing/types.ts)의 현재 Share via 입력은 제목·텍스트·URL이다. 생성 이미지가 외부 앱에 첨부되는 흐름으로 확대 해석하지 않는다. 공유 시트 복귀나 파일 다운로드 전달만으로 상대방 수신·파일 영구 보관을 확정하지 않는다.

<a id="req-notifications"></a>

### 3.9 알림·이메일·Digest

현재 구현: 알림 목록·읽음·수신 선호·Digest, 일부 OS 권한 어댑터. 실제 Push/Email 발송과 기기 토큰 등록은 미연결이다. 근거: [notifications](../../FE/src/features/notifications/), [digest](../../FE/src/features/digest/).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-NOTI-001 | 계정별 알림 목록·읽음 처리·대상 이동을 제공한다. | 홈의 미읽음 표시와 알림 목록은 같은 상태를 사용한다. 목적지 존재·공개 범위·댓글 상태를 확인한 뒤 이동하고 읽음 처리한다. 접근 불가면 미읽음을 유지하고, 읽음 저장 실패는 별도 재시도한다. 이벤트 중복을 막고 알림 행의 Follow와 본문 이동을 구분한다. |
| REQ-NOTI-002 | 알림·이메일·Digest 설정을 공통 상태로 관리한다. | 아래 항목·기본값·빈도를 유지한다. 스위치는 변경 즉시 제출하고 선택 시트는 Done으로 적용하며 제출 전 닫기는 취소한다. 다른 진입 화면에 같은 값을 표시하고 한 항목 실패로 다른 항목의 확정값을 롤백하지 않는다. |
| REQ-NOTI-003 | 설치 기기 권한과 계정 수신 선호를 분리한다. | 거부/미지원과 설정 복귀를 안내한다. 실제 발송에서는 현재 수신 계정·기기·선호를 확인하고 중복 전송을 방지한다. |
| REQ-NOTI-004 | Digest 최근 발행분 조회·날짜 선택·설정 이동을 제공한다. | 현재 최근 10개 발행분을 유지하며 10일과 혼동하지 않는다. Done 이전 날짜 선택은 임시이고 빈도 변경으로 과거 발행분을 삭제하지 않는다. |

[현재 선호 타입/기본값](../../FE/src/features/notifications/types.ts)과 [설정 화면](../../FE/src/features/notifications/NotificationSettingsScreen.tsx)을 아래와 같이 보존한다. 이메일 전체 수신 해제는 개별 작가 팔로우/구독 관계 삭제가 아니다.

| 설정 종류 | 현재 항목·선택·초기값 |
| --- | --- |
| Push 스위치 | Digest·Top stories·Editors·Featured·Applause·Saves, 초기값 모두 켜짐 |
| 활동 알림 | Writers·Claps·Highlights·Responses·Mentions는 각각 tailored/all/off, 초기값 tailored |
| Email 스위치 | 전체 Email·Digest·Writers·Social, 초기값 모두 켜짐 |
| 빈도 | Digest frequency와 Email frequency는 각각 daily/weekly/off, 초기값 daily. Digest 빈도·Digest Push 스위치·Email 빈도를 서로 다른 설정으로 유지 |

현재 [DigestPanel](../../FE/src/features/digest/DigestPanel.tsx)은 새로고침·확정 날짜/복귀 위치·날짜 변경 시 목록 처음으로 이동을 제공한다. Digest 설정의 Push/Email 행은 각각 같은 앱 내 선호 화면으로 연결된다. 보관 원본의 Email 외부 링크 모양만으로 새 외부 설정 웹사이트를 추가하지 않는다. 빈도 저장이 실제 Digest 생성이나 푸시/메일 발송을 실행했다는 뜻은 아니다.

<a id="req-media"></a>

### 3.10 듣기·다운로드·앱 아이콘

현재 구현: `silent-mock` 재생, 메모리 다운로드, native 아이콘 어댑터. 실제 음성·디스크 오프라인 캐시는 미연결이다. 혜택 제한은 REQ-MEM-009를 따른다. 근거: [listening](../../FE/src/features/listening/), [downloads](../../FE/src/features/downloads/), [app-icon](../../FE/src/features/app-icon/).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-MEDIA-001 | 글 듣기의 시작·일시정지·재개·탐색·종료·속도·음성 선택을 유지한다. | 미니/확장 플레이어가 같은 재생 상태를 사용하며 플레이어 접기와 재생 종료를 구분한다. 속도·음성은 Done으로 적용하고 취소는 기존값 유지, 실패는 선택 보존·재시도한다. 글·계정·자격 변경을 검사하며 실제 음원/엔진 연결 후에만 음성 재생 완료로 판정한다. |
| REQ-MEDIA-002 | 목록 다운로드·진행·완료·취소·삭제·갱신을 제공한다. | 부분 실패와 완료를 구분하고 목록/글 버전 변경의 오래됨을 표시한다. 다운로드 시작·읽기 때 Member/Friend 권한을 검사한다. |
| REQ-MEDIA-003 | 실제 다운로드 자료를 영속 보관해 오프라인에서 읽는다. | 연동 후 앱 재실행·네트워크 단절에서도 허용된 글/사진을 읽을 수 있다. 목록 삭제·접근권 소멸·계정/구독 변경 시 현재 권한과 캐시를 재조정하고 다른 계정 캐시를 노출하지 않는다. |
| REQ-MEDIA-004 | Friend의 커스텀 앱 아이콘 선택과 실제 적용 결과를 제공한다. | 플랫폼 미지원·적용 실패와 성공을 구분한다. 설치 단위 아이콘과 계정별 구독 자격을 구분하고 적용 시 최신 자격을 재검사한다. |

| 미디어 조작 | 현재 보존할 조건·근거 |
| --- | --- |
| 듣기 상세 | [ListeningPlayer](../../FE/src/features/listening/ListeningPlayer.tsx)의 10초 뒤로·30초 앞으로·탐색 바·현재 글 공유/본문 이동을 유지한다. 앞/뒤 기사 버튼은 재생 큐 미지원 상태다. [속도/음성 설정](../../FE/src/features/listening/listeningOptions.ts)의 기본 1배·Emma, 속도 0.5~4배/0.5단위와 음성 검색·선택은 현재 FE 보완값이며 Medium 전체 상품의 규격으로 단정하지 않는다. |
| 다운로드 | [DownloadControl](../../FE/src/features/downloads/DownloadControl.tsx)은 빈 목록/미확정 목록의 새 다운로드를 막는다. 진행 중 누르기는 취소, 완료 후 누르기는 다운로드 제거다. 부분 성공·취소 후 이용 가능한 사본 수, Retry/Download again/Remove download를 구분한다. 사본 제거는 원문/목록 소속 삭제가 아니다. |
| 앱 아이콘 | [AppIconScreen](../../FE/src/features/app-icon/AppIconScreen.tsx)의 카드 선택은 임시값이며 적용 버튼으로 기기에 요청한다. 선택 취소는 실제 적용값으로 돌아간다. 동일 적용값·적용 중·미지원 상태의 재적용을 막고 실패 시 선택 보존·기기 상태 재확인을 제공한다. |

<a id="req-settings"></a>

### 3.11 표시·계정 설정·통계

현재 구현: 표시/읽기·연결 상태·통계 source, 외부 목적지 어댑터. 통계 수집·실제 계정 연결은 미연결이다. 근거: [settings](../../FE/src/features/settings/), [story-stats](../../FE/src/features/story-stats/).

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-SET-001 | 앱 테마와 본문 표시 설정을 구분해 보존한다. | 앱 system은 OS 테마, 본문 system은 현재 앱 테마를 따른다. 본문 서체 default/serif/sans·글자 크기 80~200/20단위·타인 하이라이트 표시를 유지한다. 타인 표시 해제는 자신의 하이라이트 삭제/숨김이 아니다. 변경 즉시 저장하며 계정별 상태와 guest 상태를 분리한다. |
| REQ-SET-002 | 계정 정보·이메일 수신·차단 목록·로그아웃 진입을 유지한다. | 계정 정보 표시는 프로필 편집과 구분하며 현재 없는 로그인 이메일 변경 기능을 추가하지 않는다. Facebook 가입·로그인·연결/해제는 사용자 결정으로 제외한다. 인증 계정과 프로필 표시값을 분리하고 나머지 메뉴의 기존 목적지를 유지한다. |
| REQ-SET-003 | Help·Terms·Privacy·앱 평가 및 OS 설정 이동을 유지한다. | 허용된 대상만 열고 실패/미지원/복귀를 처리한다. 현재 Medium 참고 주소를 재현 근거로 보존하며 우리 서비스 주소로의 전환은 후속 출시 범위다. |
| REQ-SET-004 | More app controls의 기기 앱 설정·앱 알림 설정·앱 아이콘 설정 진입을 유지한다. | 각 항목을 해당 OS 설정 또는 기존 앱 화면에 연결하고 실패·미지원·복귀를 처리한다. 이 메뉴를 계정 삭제·데이터 초기화 기능으로 해석하지 않는다. |
| REQ-STATS-001 | 자신의 글에 대한 Monthly/Lifetime·Views/Reads·정렬을 제공한다. | Monthly의 월 선택·그래프 날짜 선택·월 전체 집계 복귀, Lifetime의 Latest/Views/Reads 정렬과 글 이동을 유지한다. 타인의 비공개 통계를 거부하고 읽기 기록·박수·조회·읽기를 서로 다른 값으로 관리한다. FE 구현·보관 화면에 없는 인정 정의는 아래 공식 보완 기준인 View 5초 이상·Read 30초 이상을 적용한다. |
| REQ-STATS-002 | 기간·집계 시각·0·미집계·빈 결과와 새로고침을 구분한다. | 현재 UTC 기간·정렬 표시·더보기의 Refresh를 유지한다. 공식 자료의 사용자·일 단위 중복 제거를 기본 의미로 보완하되, 실제 식별·시간 측정·집계 완료 계약과 공개 자료의 한계는 아래와 같이 구분한다. 예시 수치나 통계 화면 재진입을 실측 통계로 기록하지 않는다. |

**통계 정의의 공식 보완 — 2026-12-05:** [Medium Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats)의 Web/App·Monthly 지표 설명에서 Views는 글 체류 5초 이상, Reads는 읽기 30초 이상이며 사용자·일 단위로 중복을 제거한다고 설명한다. FE의 [모의 통계 source](../../FE/src/features/story-stats/createMockStoryStatsSource.ts)는 주입 수치만 집계하고 [보관 F63](<../../medium/flows/Profile/Story stats/ANALYSIS.md>)에는 계산식이 없으므로, 이 정의를 후속 측정의 요구 기준으로 보충한다. 과거 캡처의 수치를 이 계산식으로 검증했다는 뜻은 아니다.

보관 화면과 현재 FE의 **UTC·Updated daily 표시**는 유지한다. 공식 문서의 현재 갱신 간격·추가 지표로 교체하지 않으며, 기존 표시만으로 실제 배치 실행 시각이나 수집 완료를 보증하지 않는다. 공개 설명에는 guest 식별, 자기 글/봇 처리, 비활성·재진입 시간의 누적 방법, 일 경계의 시간대, Monthly 합계와 글별 Lifetime 사이의 중복 키 대응, 늦은/offline 입력·완료 판정·보존 기간이 없다. 이 부분은 임의의 숫자나 스크롤 비율로 채우지 않고 [기술 인계와 미확인 범위](../../TODO/REQUIREMENTS_01_RESULT.md#handoff-20261205)로 남긴다. UTC 조회 기간과 공식 문구만으로 Medium 내부 중복 키의 시간대까지 확인했다고 주장하지 않는다.

통계는 [월 선택](../../FE/src/features/story-stats/StatsChoiceModal.tsx)의 연도 이동·미래 월 비활성, 월 변경 시 일자 선택 초기화를 유지한다. 그래프의 날짜 선택 외에 더보기→날짜별 수치→월 전체/일자 선택 경로도 제공한다. 월·정렬·일자 행 선택은 즉시 적용하며 별도 Done을 추가하지 않는다.

설정의 진입·연결/해제 근거는 [SettingsExtrasScreen](../../FE/src/features/settings/SettingsExtrasScreen.tsx), 통계 조작 근거는 [StoryStatsScreen](../../FE/src/features/story-stats/StoryStatsScreen.tsx)이다. More app controls의 하위 세 항목은 보관 원본에 미수록된 부분을 현재 FE가 연결한 동작이며 Medium에서 직접 관찰한 하위 메뉴로 기록하지 않는다. 앱 테마와 본문 테마는 각각 system/light/dark로 저장하며 선택 의미를 합치지 않는다. 듣기의 선택 제출/취소는 [ListeningOptionSheet](../../FE/src/features/listening/ListeningOptionSheet.tsx)를 따른다.

표시 설정의 기본값은 앱/본문 system·크기 100·서체 default·타인 하이라이트 켜짐이다. [DisplaySettingsProvider](../../FE/src/features/settings/DisplaySettingsProvider.tsx)의 guest와 계정별 소유 범위, [ArticleDisplayPopover](../../FE/src/features/settings/ArticleDisplayPopover.tsx)의 즉시 적용·오류 재시도를 유지한다. 본문 system의 앱 테마 상속과 세 서체 선택지는 현재 FE 보완 정책이다.

<a id="req-web"></a>

### 3.12 기존 공개 Web 유지

현재 Web은 이미 만들어진 별도 산출물이며 Medium 모바일 재현 흐름에 합치지 않는다. [Web 안내](../../Web/README.md)의 여섯 페이지와 구현을 유지하고 새로운 운영 방식을 추가하지 않는다.

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| REQ-WEB-001 | 홈·Contents·Launch·Privacy·Terms·Support의 현재 경로와 구성을 유지한다. | 사진·간결한 소개·공유 더미 피드/본문과 출시 안내가 기존 경로로 동작한다. 더미 글을 실제 발행/AI 결과로 표시하지 않는다. |
| REQ-WEB-002 | 푸터의 Kor/Eng와 아이콘 테마 선택을 유지한다. | Kostolany 아래 언어, 그 아래 테마 아이콘 순서와 브라우저 저장을 보존한다. 이 요구로 앱에 새 언어 선택을 추가하지 않는다. |
| REQ-WEB-003 | 현재 문의 작성·검증·메일 앱 전달/복사와 계정 삭제 안내를 유지한다. | 메일 전달을 서버 접수로 표시하지 않고 삭제 안내를 실제 데이터 삭제 성공으로 표시하지 않는다. 새 문의 저장 API나 탈퇴 처리 정책을 이번 범위로 끌어오지 않는다. |

<a id="nonfunctional-requirements"></a>

## 4. 공통 품질·데이터 요구사항

상세 규칙은 [API 계약](../SOFTWARE_AGENT/COMMON/API_CONTRACT.md), [트랜잭션](../SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md), [DB](../SOFTWARE_AGENT/DB_AGENT/README.md), [검증](../SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md)을 따른다.

| ID | 요구 | 수용 기준 |
| --- | --- | --- |
| NFR-001 | 인증·소유권·공개 범위·멤버십 자격을 서버에서도 강제한다. | 비로그인/A/B/free/member/friend 조합에서 허용/거부를 확인한다. 버튼 숨김이나 FE userId만으로 권한 검증을 대신하지 않는다. |
| NFR-002 | 확정한 개인/공개 데이터를 영속 저장한다. | 앱 재실행·재조회에 글·초안·목록·반응·설정·구독 상태가 보존되고 다른 계정과 섞이지 않는다. 화면 임시 상태·설치 단위 상태와 구분한다. |
| NFR-003 | 중복·충돌·응답 유실·역순 결과에 정합성을 보장한다. | 재시도가 중복 발행/청구/저장/신고를 만들지 않는다. 삭제·최신 변경을 늦은 응답으로 되살리거나 덮지 않는다. |
| NFR-004 | 로딩·빈 상태·오류·취소·뒤로가기·재진입을 명세한다. | 실패 때 필요한 입력을 보존하며 클라이언트 요청 취소와 이미 확정된 서버 쓰기/외부 결제 취소를 구분한다. |
| NFR-005 | 파일·본문·선택 범위의 소유권과 수명을 관리한다. | 이미지 임시 선택·확정 저장·업로드 실패·교체·cleanup을 구분한다. 본문 버전과 구절 범위를 검증하고 권한 없는 파일을 읽지 못한다. |
| NFR-006 | 현재 iOS·Android 동작과 접근성을 보존한다. | 권한 거부·키보드·뒤로가기·큰 글자·라이트/다크 등 변경 영향 시나리오를 검증한다. 기존 사용자 검사 전체를 근거 없이 다시 요구하지 않는다. |
| NFR-007 | 거래·요청·발행·발송의 결과를 추적할 수 있게 한다. | 처리 주체·명령·대상·실패 원인을 연결한다. 인증 코드·토큰·결제 비밀·불필요한 개인정보를 로그에 노출하지 않는다. |
| NFR-008 | 성능·호환·복구를 실제 환경에서 검증한다. | 페이지 처리·이미지·긴 본문·집계·동시 요청의 측정 조건을 명세한다. 근거 없는 운영 응답 수치나 실제 외부 서비스 처리량을 만들어내지 않는다. |
| NFR-009 | 문서·mock·제품 동작·외부 효과의 증거를 구분한다. | 각 요구에 코드·검사·플랫폼·실제 공급자 결과를 연결한다. 실제 로그인/결제/발송/음성/공개 링크/오프라인 성공은 해당 환경에서 별도 확인한다. |

<a id="integration-inputs"></a>

## 5. 기능·기술 명세로 넘기는 확인 항목

이 절은 재현 범위를 다시 고르는 제품 설문이 아니다. 위의 사용자 행동·혜택은 유지하며, 화면에 없는 서버/공급자 정보를 확인해 기능 명세·DB/API 계약으로 구체화한다. 공급자 설정값이 아직 없다는 이유로 해당 기능을 빼거나 기능 정의 전체를 ‘정책 미정’으로 두지 않는다.

| 항목 | 정해진 요구 | 후속 명세에서 확인할 것 | 근거 |
| --- | --- | --- | --- |
| 인증 | 현재 제공자·이메일·세션·계정 전환 유지 | 제공자별 실제 토큰/콜백·계정 연결·메일 검증·세션 복원 계약 | REQ-AUTH-001~006, H01 |
| 콘텐츠/파일 | 현재 문서·자동 저장·발행·공개 범위 유지 | 영속 ID·버전·업로드·소유권·충돌·접근 계약. Publication 권한은 현재 허용 동작과 분리 확인 | REQ-WRITE-001~007, H02/H03 |
| 구독/결제 | 월/연·Member/Friend·혜택 검사·구매 흐름 유지 | 실제 상품 ID/지역 가격, 거래 검증·복원·유효 기간·갱신/해지/환불 이벤트와 적용 시점 | REQ-MEM-001~012, H08 |
| 회원 전용 읽기 | 회원 전용 표시와 현재 본문 진입·구독/작성자/Friend Link 구분 유지 | 현재 FE의 허용 경로와 자격 검사를 서버 계약으로 연결. 보관 자료에 없는 차단 UI·무료 횟수·새 접근 정책은 추가하지 않음 | REQ-MEM-012, REQ-SHARE-002/003 |
| 관계/목록/응답 | 현재 소유권·순서·공개 철회·삭제 부모/답글 동작 유지 | 동시 수정·집계·접근 철회·신고 접수 저장·서버 오류 의미 | H04/H05, REQ-LIST·REQ-SOC |
| 알림/통계/추천 | 현재 항목·수신 설정·기간·정렬·결과 종류 및 위 통계 공식 보완 기준 유지 | 공개 정의와 수집·중복 식별·완료 판정의 기술 계약 구분. 발송/색인/집계 지연·조회·보존은 근거 한계와 함께 구체화하며 fixture 값으로 알고리즘을 확정하지 않음 | H06/H07/H10, REQ-STATS-001/002 |
| 기기/미디어/공유 | 현재 OS 조작·혜택 제한·목적지 유지 | 실제 음원·영속 캐시·공개 URL·자격 재검증과 공급자 실패 대응 | H08/H09, REQ-MEDIA·REQ-SHARE |
| 공통 서버 설계 | 기존 모듈 책임·보안·정합성 규칙 적용 | DB/API·트랜잭션·오류 형식·명령 식별·관측·배포 설정과 검증 | H11, NFR-001~009 |

H01~H11은 [기존 인계](../../TODO/FE_MEDIUM_PARITY_22_RESULT.md#handoff)를 가리킨다. 원본 U 질문 263묶음 전체를 사용자 결정이나 새 개발 과제로 전환하지 않는다. API 계약의 구체화에 필요한 항목을 기능별로 선별한다. 자료 부족과 제품 정책 변경을 구분하며, 이미 정한 현재 FE 기준을 반복해서 묻지 않는다.

<a id="traceability"></a>

## 6. 원본·구현 추적

이 표는 요구사항 범위의 연결표다. 원본 R별 상세 판정과 구현 검증은 기존 문서를 보존한다. 연결이 있다는 이유로 전수 동일성이나 실제 서버 성공을 통과 처리하지 않는다.

### Medium 63개 흐름

| 원본 흐름 ID | 내용 | 연결 요구 |
| --- | --- | --- |
| F01, F02, F03, F04, F05 | Explore·검색·토픽·큐레이션·Home | REQ-DISC-001, REQ-DISC-002, REQ-DISC-003 |
| F06 | 알림 | REQ-NOTI-001 |
| F07, F08, F09, F10, F11 | 토픽·발행·서식·초안·멘션 | REQ-WRITE-001, REQ-WRITE-002, REQ-WRITE-003, REQ-WRITE-004, REQ-WRITE-005, REQ-WRITE-006, REQ-WRITE-007 |
| F12, F13 | 추천 조정·필터 | REQ-DISC-004 |
| F14, F15 | 읽기 기록·삭제 | REQ-READ-005 |
| F16 | 글 상세 | REQ-READ-001, REQ-READ-002 |
| F17, F19, F20, F21 | 작가·팔로우/해제·관계 목록 | REQ-SOC-001, REQ-SOC-002 |
| F18, F22, F23 | 차단·음소거·신고 | REQ-SOC-003, REQ-SOC-007 |
| F24 | 표시 설정·글 더보기 | REQ-SET-001, REQ-DISC-005 |
| F62 | 다크 모드 | REQ-SET-001 |
| F25, F29 | 하이라이트·구절 응답 | REQ-READ-003, REQ-READ-004, REQ-SOC-005 |
| F26, F27, F28 | 듣기·속도·음성·플레이어 더보기 | REQ-MEDIA-001, REQ-MEM-009, REQ-DISC-005 |
| F30, F31, F32, F33, F34, F35, F36 | 댓글·편집·삭제·정책·답글·정렬·박수·펼치기 | REQ-SOC-005, REQ-SOC-006, REQ-SOC-008, REQ-SOC-009 |
| F37, F41, F42, F45, F46, F47, F49, F50, F51 | 저장·Library·목록·메모·삭제·공개·제거·순서 | REQ-LIST-001, REQ-LIST-002, REQ-LIST-003, REQ-LIST-004, REQ-LIST-005, REQ-LIST-006 |
| F38 | 박수 | REQ-SOC-004 |
| F39, F40 | 공유·이미지 다운로드 | REQ-SHARE-001, REQ-SHARE-002, REQ-SHARE-003, REQ-SHARE-004 |
| F43, F44 | Digest·설정 | REQ-NOTI-002, REQ-NOTI-004 |
| F48 | 목록 다운로드 | REQ-MEDIA-002, REQ-MEDIA-003, REQ-MEM-009 |
| F52, F53, F61 | 로그인·온보딩·로그아웃 | REQ-AUTH-001, REQ-AUTH-002, REQ-AUTH-003, REQ-AUTH-004, REQ-AUTH-005, REQ-AUTH-006 |
| F54 | 구독 선택·구매·완료 | REQ-MEM-001, REQ-MEM-002, REQ-MEM-003, REQ-MEM-004, REQ-MEM-005, REQ-MEM-006, REQ-MEM-007, REQ-MEM-008, REQ-MEM-009, REQ-MEM-010, REQ-MEM-011, REQ-MEM-012 |
| F55, F56, F57 | 내 프로필·대명사·편집 | REQ-SOC-001 |
| F58, F59 | 설정·More app controls·알림 선호 | REQ-SET-002, REQ-SET-003, REQ-SET-004, REQ-NOTI-002, REQ-NOTI-003 |
| F60 | 앱 아이콘 | REQ-MEDIA-004, REQ-MEM-009 |
| F63 | 글 통계 | REQ-STATS-001, REQ-STATS-002 |

### 현재 FE 전체와 기존 Web

| 구현 영역 | 연결 요구 | 주의할 경계 |
| --- | --- | --- |
| `auth`, `onboarding` | [인증](#req-auth) | 현재 화면별 제공자 구성을 유지 |
| `membership` | [멤버십](#req-membership) | 실제 구독/결제도 연동 대상, 현재는 mock |
| `feed`, `search`, `topics`, `recommendations` | [탐색](#req-discovery) | 로컬 순서를 실제 추천 알고리즘으로 단정하지 않음 |
| `article`, `highlights`, `reading-history` | [읽기](#req-reading) | 자체 예시 UI 유지와 실제 AI 생성 추가를 구분 |
| `editor` | [작성](#req-editor) | 발행·문서 버전·저장 실패/복구를 함께 연결 |
| `bookmarks`, `public-lists` | [목록](#req-library) | 개인 글 저장과 타인 공개 목록 저장을 구분 |
| `profile`, `community`, `reactions`, `responses`, `moderation` | [소통](#req-social) | 기존 권한·반응·신고 동작 유지 |
| `likes` | REQ-SOC-004 | 남아 있는 코드 영역. 현재 AppNavigator는 reactions의 박수 상태를 사용하므로 새 독립 좋아요 요구를 만들지 않음 |
| `sharing` | [공유](#req-sharing) | 작성자 예외와 Friend 혜택을 함께 적용 |
| `notifications`, `digest` | [알림](#req-notifications) | 앱 설정·OS 권한·실제 발송은 별도 상태 |
| `listening`, `downloads`, `app-icon` | [미디어](#req-media) | 모의/메모리/native와 실제 연동을 구분 |
| `settings`, `story-stats` | [설정·통계](#req-settings) | 현재 표시 언어/설정 유지, 실측 집계와 구분 |
| `Web` | [기존 Web 유지](#req-web) | 현재 mailto·더미 콘텐츠·안내 페이지 유지 |

<a id="behavior-coverage"></a>

### 공통 행동 72개와 요구사항 연결

[비교 기준의 C01~C72](../../TODO/MEDIUM_PARITY/comparisonBaseline.json)는 여러 원본 흐름에서 재사용되는 행동이다. 흐름 번호만 연결하고 메뉴·취소·권한을 빠뜨리지 않도록 함께 대조한다. 아래 연결은 현재 실행 요구, 설명/미지원 경계, 기존 시각 판정을 구분하며 실행 테스트 통과표가 아니다.

| 행동 ID | 대조 내용 | 연결 요구·경계 |
| --- | --- | --- |
| C01 | 글꼴·아이콘·배치 등 시각 | 기존 수용/잔여 판정 유지, 이번 기능 재검토 제외 |
| C02, C03 | 테마·기기 접근성·키보드 | REQ-SET-001, NFR-006 |
| C04, C05 | 홈 탭·탐색 진입·관심사·글 숨김 | REQ-DISC-001, REQ-DISC-004, REQ-DISC-005, REQ-NOTI-001, REQ-WRITE-001 |
| C06, C07, C08 | 발견·검색·토픽·큐레이션 | REQ-DISC-002, REQ-DISC-003, REQ-SOC-002, REQ-SHARE-001 |
| C09, C11 | 본문·관련 행동·Viewed | REQ-READ-001, REQ-READ-005 |
| C10 | 글 박수·집계·내 기여·Undo·조회 시트 | REQ-SOC-004. 다른 독자 명단은 현재 예시 미수록 |
| C12, C13 | 본문 더보기·표시 설정 | REQ-DISC-005, REQ-SET-001, REQ-SOC-002, REQ-SOC-003, REQ-SOC-007 |
| C14, C15, C16, C17, C18 | 응답 진입·정렬·편집/삭제·답글·반응·관리 | REQ-SOC-005, REQ-SOC-006, REQ-SOC-008, REQ-SOC-009 |
| C19, C20 | 구절 선택·개인/타인 하이라이트·인용 | REQ-READ-003, REQ-READ-004, REQ-SET-001. 읽기 사진 경계/정책 개인 선택은 기존 미지원 |
| C21, C22, C23, C24 | 공개 프로필·관계·음소거/차단·신고 | REQ-SOC-001, REQ-SOC-002, REQ-SOC-003, REQ-SOC-007, REQ-SHARE-001 |
| C25, C26, C27 | 추천 조정·대상 필터·읽기 기록 삭제 | REQ-DISC-004, REQ-READ-005. 이력 삭제 Undo 없음 |
| C28, C29, C30 | Save to·공개 목록 저장/반응·소유권 | REQ-LIST-001, REQ-LIST-005, REQ-LIST-006, REQ-SOC-004, REQ-SOC-005, REQ-SHARE-001 |
| C31, C32, C33, C34, C35 | 내 목록 편집·메모·순서·공개·삭제/항목 Undo | REQ-LIST-002, REQ-LIST-003, REQ-LIST-004, REQ-LIST-005 |
| C36 | 목록 다운로드·부분 결과·제거 | REQ-MEDIA-002, REQ-MEDIA-003, REQ-MEM-009 |
| C37, C38, C39 | Library 탭·Digest 날짜/빈도/설정 | REQ-LIST-005, REQ-READ-003, REQ-READ-005, REQ-NOTI-002, REQ-NOTI-004. Email 행은 현재 FE 내부 설정 연결 |
| C40, C41, C42, C43 | 작성 서식·사진·초안·멘션 | REQ-WRITE-001, REQ-WRITE-002, REQ-WRITE-003, REQ-WRITE-004 |
| C44, C45 | 토픽·Publication·발행 옵션/결과 | REQ-WRITE-005, REQ-WRITE-006, REQ-WRITE-007 |
| C46, C47, C48 | 가입/로그인 제공자·이메일·세션·로그아웃 | REQ-AUTH-001, REQ-AUTH-002, REQ-AUTH-003, REQ-AUTH-004 |
| C49, C50 | 온보딩·선택 확정·알림·멤버십 안내 | REQ-AUTH-005, REQ-AUTH-006, REQ-MEM-001 |
| C51, C52, C53 | 프로필 입력·사진·대명사·탭/공개 필터 | REQ-SOC-001, REQ-WRITE-004, REQ-WRITE-007 |
| C54 | 통계 기간·집계·날짜/월·정렬 | REQ-STATS-001, REQ-STATS-002 |
| C55, C56, C57 | 알림 목적지·수신 항목/빈도·OS 권한 | REQ-NOTI-001, REQ-NOTI-002, REQ-NOTI-003 |
| C58, C59, C60, C61 | 플레이어·탐색·속도·음성·메뉴 | REQ-MEDIA-001, REQ-MEM-009, REQ-SHARE-001, REQ-DISC-005, REQ-SOC-003, REQ-SOC-007. 재생 큐/AirPlay 미지원, WPM 예시는 운영 계산식 아님 |
| C62, C63, C64 | 대상별 링크·카드·Friend Link·OS 공유/저장 | REQ-SHARE-001, REQ-SHARE-002, REQ-SHARE-003, REQ-SHARE-004 |
| C65, C66 | 구독·결제 흐름·실행 혜택/설명 구분 | REQ-MEM-001~012. 현재 미연결 paywall을 새 차단 UI/열람 횟수로 정의하지 않음 |
| C67, C68, C69 | 계정·외부 목적지·More controls·앱 아이콘 | REQ-SET-002, REQ-SET-003, REQ-SET-004, REQ-MEDIA-004 |
| C70, C71 | 진입 통합·계정·실패·플랫폼 어댑터 | NFR-001~009. mock 성공과 실제 외부 효과를 구분 |
| C72 | 원본 전체 연결·기존 비교·설계 인계 | 이 문서의 추적과 기존 6단계 판정 연결. 200개 화면의 새 시각 검사를 실행했다는 뜻이 아님 |

<a id="delivery-sequence"></a>

## 7. 다음 산출물과 검증

**2026-12-05 현재 작업 순서:** 이번 1단계 요구사항 재검토 다음은 **2단계 전체 기능 명세 재검토 → 3단계 데이터 관계 초안 재검토 → 4단계 API 윤곽 재검토**다. 이번에는 [영향·후속 항목](../../TODO/REQUIREMENTS_01_RESULT.md#handoff-20261205)만 기록하며 2~5단계 문서를 수정하거나 기존 조건부 항목을 완료 처리하지 않는다. 단계 번호는 [현재 서비스 10단계](../../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261204)를 따른다. 전체 DDL·최종 OpenAPI 통합은 이번 재검토 다음 작업으로 착수하지 않는다.

2026-12-03 당시 후속 산출물: [전체 기능 명세](FUNCTIONAL_SPEC.md)와 [작성·검토 체크리스트](../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md)를 작성해 기능 71개·품질 9개의 문서 대조를 마쳤다. 당시 다음 작업을 DB·API 설계 및 검토로 정했으며, 그 기록을 이번 재검토의 현재 진척으로 해석하지 않는다.

2026-12-03 당시 진행 방식은 **전체 기능 명세 작성 → 전체 기능 명세 검토 → DB·API 설계 및 검토 → 기능별 구현·연동 검증 → 전체 서비스 통합 검증 → 수정·재검증 → 출시 준비 → 배포·심사·출시 → 운영·개선**이었다. [이전 9단계 기록](../../TODO/MEDIUM_PARITY/EXECUTION_PLAN.md#service-delivery-20261203)은 이력으로 보존한다. 아래 묶음은 전체 기능 명세의 작성·검토 순서이며, 앞 묶음의 명세만 끝낸 뒤 곧바로 DB/API 구현으로 넘어가는 순서가 아니다.

| 순서 | 기능 명세 묶음 | 연결할 핵심 계약 |
| --- | --- | --- |
| 1 | 인증·계정·프로필·공개/개인 조회·멤버십 자격 | 사용자·세션·소유권·구독 상태와 권한 표 |
| 2 | 멤버십·구독·결제, 작성·파일·초안·발행 | 거래/발행 멱등성·확정 결과·영속 저장·복구 |
| 3 | 본문·목록·관계·반응·댓글·신고·공유 | 공개 접근·변경 충돌·반응 집계·Friend Link·삭제 효과 |
| 4 | 검색·추천·알림·Digest·통계·미디어·설정 | 조회/집계·발송·음성·오프라인·기기 어댑터 |

각 기능 명세에는 요구 ID, 진입 조건, 입력/검증, 상태 전이, 성공/오류/취소/재진입, 데이터 소유권, 원본 차이와 실제 연동 검증을 기록한다. 전체 범위의 명세와 상호 검토를 마친 뒤 DB와 API를 함께 설계한다. 명세 작성 중 기술적 실현 가능성은 확인할 수 있지만 이를 상세 DB/API 설계 완료로 기록하지 않는다.

문서 검토 완료는 이후 누락이 전혀 없다는 보장이 아니다. 설계·구현·통합 검증·운영에서 누락이나 모순을 발견하면 [지속 검증 규칙](../SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md#continuous-verification)에 따라 근거와 영향을 기록하고, 해당 요구 ID에 연결된 명세·DB/API·코드·검증을 보완한다. 현재 FE·보관 Medium과 기존 범위 결정을 기준으로 판단하며 재현 후 무료화·AI 추가 같은 새 제품 변경과 구분한다.

이번 문서의 검토는 FE의 화면/명령·상태·권한과 보관 원본의 행동 대조를 포함한다. 문서 검사는 요구 ID·F01~F63·FE 기능 영역·링크/앵커·기존 자료 보존을 확인한다. [작성·재검토 결과](../../TODO/REQUIREMENTS_01_RESULT.md)에 실제 결과를 남긴다. 제품 코드나 앱 실행을 바꾸지 않으며, 요구사항 작성 자체로 기능 명세·DB/API·실제 결제/배포를 완료 처리하지 않는다.
