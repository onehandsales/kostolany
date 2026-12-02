# Q12 — 자체 UI의 노출과 원본 비교 처리

**문서의 역할:** 원본 관찰·비교 조건·계약과 감사 시점의 판정을 보존한다. 현재 단계는 [실행 계획](EXECUTION_PLAN.md#current-progress), 후속 iOS 근거는 [모바일 결과](../FE_MOBILE_EXECUTION_01_RESULT.md#current-mobile-status), 처리할 잔여는 [백로그](../FE_MEDIUM_PARITY_BACKLOG.md#current-residuals)를 따른다. 아래 날짜별 '현재·최신·미실행'은 당시 기록이며 자체 서비스의 7단계 설계 완료를 뜻하지 않는다.

**2026-11-27 감사 시점의 판정 — 6단계 전수 감사 완료:** [Parity22 결과](../FE_MEDIUM_PARITY_22_RESULT.md#decision)의 S200/F63/T273/R1395/U263/C72/G53 및 D/Q/V59 연결과 항목별 판정을 우선한다. Android 현 화면/조작은 사용자 확정 상태이며 같은 검사·iOS/실기기 필수 대기를 만들지 않는다. FE 코드/디자인/아이콘은 유지하고 Android 기본 선택 메뉴 제거는 보류한다. 모의/외부 미연결·미지원·원본 차이/미확인은 완료로 올리지 않았다. **7단계는 인계 입력만 정리했으며 설계 미착수다.** 아래 이전 ‘현재/다음/미착수/기기 대기’와 검사 수치는 당시 이력이다. [현재 구현/차이 표](../FE_MEDIUM_PARITY_22_RESULT.md#boundaries)에 하트·사진/서식 아이콘·Save to 목록 선·모의 안내를 명시했다. 본문 Cancel 행은 제거됐고 Copy/Highlight/Respond/Share/더보기와 바깥 해제로 대체됐다. Android OS 메뉴 공존은 보류 상태다. 과거 Cancel/메뉴 위치 미지원 문구는 현재 정책이 아니다.


**2026-11-27 최종 아이콘 선택:** 사용자가 현재 아이콘 전체에 만족하며 앞으로 변경하지 않도록 확정했다. 하트의 빨간 채움·사진 SVG·도구 상태별 색상을 포함한 현재 디자인을 유지하고, 교체·통일·원본 벡터 확보를 잔여와 후속 제안에서 제외한다. 아래 보류/교체 요청은 과거 이력이며 원본과 다르다는 이유로 수정하지 않는다. [현재 잔여 범위](../FE_COMMON_DESIGN_02_RESULT.md#visual-residual-status-20261127)를 따른다.

**2026-11-27 삽입 도구 색상 후속:** 초기/제목 편집 상태의 `@`와 사진은 다른 본문 도구와 같은 연한 회색으로 표시하고 본문 편집 상태에서는 일반 색상으로 돌린다. 사용자의 색상 보정 요청이며 실제 멘션·사진 삽입 기능은 계속 사용할 수 있다. [변경·검증 기록](../FE_COMMON_DESIGN_02_RESULT.md#editor-insert-tool-colors-20261127)을 따른다.

**2026-11-27 사용자 지정 하트·사진 버튼:** 전체 아이콘 통일은 취소/보류 상태다. 새 지시는 박수 도안을 테두리 하트로 바꾸고 반응 후 빨간색으로 채우며, 편집기 오른쪽 사진 문자만 사진틀 SVG로 교체하는 것이다. 기존 반응 집계와 취소·사진 선택 동작은 유지한다. 이는 Medium과 다른 의도된 사용자 선택이며 원본 대조를 이유로 손뼉 도안으로 복구하지 않는다. 아래11월26일 Phosphor 박수는 이전 이력이다. [구현·검증 범위](../FE_COMMON_DESIGN_02_RESULT.md#heart-photo-icons-20261127)를 따른다.

**2026-11-26 사용자 지정 저장 창 구분선:** 원본 관찰색으로 진하게 했던 변경을 원복한 뒤 사용자가 제거 범위를 구체화했다. Save to 제목 아래와 Create new list 아래 선은 기존 옅은 `colors.divider`로 유지하고, Reading list 등 목록 항목 사이의 선만 제거한다. 나머지 선·여백·버튼은 유지한다. 이는 사용자 선택에 따른 의도된 차이이며 원본 대조를 이유로 목록 선을 복원하거나 나머지 선을 진하게 바꾸지 않는다. [변경 기록](../FE_COMMON_DESIGN_02_RESULT.md#s036-save-sheet-followup)을 따른다.

**2026-11-26 사용자 지정 박수 아이콘:** 사용자가 기존 박수 모양을 다른 형태로 교체하도록 요청했다. 공통 `AppIcon`의 clap을 Phosphor `hands-clapping` regular/fill 벡터로 교체했다. 이 아이콘은 사용자가 요청한 자체 디자인이며 Medium 원본 아이콘과의 차이로 기록한다. 원본 대조를 이유로 기존 도안으로 자동 복구하지 않는다. [변경·검증 기록](../FE_COMMON_DESIGN_02_RESULT.md)을 따른다.

**Parity20 현재 결과:** [글 통계·날짜 선택·미집계와 현재 검사](../FE_MEDIUM_PARITY_20_RESULT.md). V34의3화면·15 R/3 T/4 U/15 C를 대조하고 웹 그래프/포커스·부분집계 안내·원형 범례를 보완했다. 실제8081 고정 UTC snapshot 부분 비교·자동 검사·원본/시각/native 잔여를 구분한다.9~19 잔여는 기존 담당에 유지한다. 승인 조건 충족 후20 로컬 커밋으로16~20 연속 작업 종료;21·22/push/배포 제외. 아래는 각 당시 이력이다.

**Parity19 현재 결과:** [멤버십 확정·source 수명·포커스와 현재 검사](../FE_MEDIUM_PARITY_19_RESULT.md). V31의5화면·24 R/6 T/7 U/15 C를 대조하고 모의 확정 검증·이전 자격 무효화·성공 배경/완료 스크롤을 보완했다. 실제8081 부분 비교·자동 검사·원본/시각/native 잔여를 구분하며9~18 잔여는 기존 담당에 유지한다. 승인 조건 충족 후19 로컬 커밋→20 진행; push/배포/21·22 제외. 아래는 각 당시 이력이다.

**Parity18 현재 결과:** [시작·설정·아이콘과 현재 검사](../FE_MEDIUM_PARITY_18_RESULT.md). D10/V33의5화면·60 R/9 T/11 U/16 C를 대조하고 시작 대체 자산/설정·아이콘 늦은 안내/큰 글자·Email 행을 보완했다. 두 차례 자기 검토·실제8081 부분 비교·최종 자동 검사와 원본/native 잔여를 구분한다.9~17 잔여 기존 담당 유지. 사용자 승인 조건 충족 후18 로컬 커밋→19 진행; push/배포/21·22 제외. 아래 진행 상태는 당시 이력이다.

**Parity17 검토(2026-11-24):** [18 S/139 R/31 T/33 U/21 C의 실제 결과·자체 정책·잔여](../FE_MEDIUM_PARITY_17_RESULT.md). 알림 점/빈 Featured·개인 정책 실패·공개 목록 접근/이탈을 대조했다. 원본18 PNG 직접 열람, 실제8081 메모리 비교이며 캡처 파일/도구 생성 없음.33 U·원본/자산/시각/native 및9~16 잔여 유지. 원본 요구·ID·과거 evidence/readiness를 승격하지 않는다.

**Parity16 수동 검토:** [4 S/43 R·4 T·7 U·19 C의 처리·현재 검사·잔여](../FE_MEDIUM_PARITY_16_RESULT.md#scope). 기존 원본 관찰·ID·과거 증거·readiness는 보존한다. 실제8081 부분 비교와 원본 자산/시각·OS/native 대기를 구분하며 tools 생성기를 실행하지 않았다.

**Parity15 검토(2026-11-24):** [범위·현재 결과](../FE_MEDIUM_PARITY_15_RESULT.md#browser). Continue setup·Drafts·mock 하단 안내·Viewed·대명사 뒤로/검증 메시지의 실제 공간 영향을 기록했다. 원본 요소로 기록하거나 crop해 동일성으로 승격하지 않았다.

**Parity14 커밋 전 추가 검토(2026-11-24):** [재검토·현재 검사·커밋 범위](../FE_MEDIUM_PARITY_14_RESULT.md#pre-commit-review). 추가 코드 결함 없이 타입/lint·관련12 suites/82 tests를 새로 통과했고 이번 act 경고0이다. 앞선 전체1722건 이후 코드 변경·552개 codeInputs 해시 불일치0. 사용자 요청에 따라36파일 로컬 커밋 범위를 확정했다. 원본/시각·S043/native 및9~13 잔여는 유지하며 push·배포·15 구현은 하지 않는다. 아래 미커밋 기록은 최초 실행 이력이다.

**Parity14 최초 구현·검증(2026-11-24):** [구현·이번 검사·원본 차이·담당](../FE_MEDIUM_PARITY_14_RESULT.md). V29/V30의16화면·99 R·19 T/U/C를 대조하고 이메일 약관/수명·추천 카탈로그/조회·온보딩 뒤로/source 경계를 보완했다. 타입/lint·최종 전체316 suites/1722 tests 통과, 이번 act 경고0. 실제8081 부분 대조와 자동 검증을 구분하며 S043은18/21, 원본 자산/시각/OS 대기는14 및 관련 담당에 유지한다.9~13의 잔여 이전·전체 종료 승인은 아니다. 커밋·push·배포·15 진행 없음.

**Parity13 현재 판정(2026-11-24):** [근거·검증·담당](../FE_MEDIUM_PARITY_13_RESULT.md#implementation). kostolany.invalid·외부 미연결 안내,10개 자체 팔레트/이동 버튼,Friend 모의 자격과 web Image download started를 유지한다. 실패/미지원·권한 안내와 긴 카드 스크롤도 자체 정책이다. 원본의 성공 토스트만으로 실제 발급/저장/전송을 확정하지 않는다.

**Parity12 현재 판정(2026-11-24):** [근거·담당·종료 조건](../FE_MEDIUM_PARITY_12_RESULT.md#comparison). 미니 · Mock, 확장 Mock preview · no audio, 취소X·오류/retry·AirPlay 불가 안내를 자체 UI로 유지했다. 비교를 위해 숨기지 않는다.48dp 터치와 glyph·시트 inset 보완은 새 렌더 미확인, Q12 전체 완료 아님.

**Parity11 추가 보완(2026-11-24):** [최신 판정·근거·담당](../FE_MEDIUM_PARITY_11_RESULT.md#additional-review). native 메뉴를 문단 흐름 안에 두는 대체 배치와 그 높이에 따른 문단 이동, 변조 입력 시 선택 종료는 자체 정책이다. 원본 플로팅과 동일하다고 기록하지 않는다. 최초 전체 문단 선택·Cancel·다중 문단 picker·미확인 더보기 경계는 유지.

**Parity11 추가 판정(2026-11-24):** [본문 선택 기본안](../FE_MEDIUM_PARITY_11_RESULT.md#implementation). native 긴 누름의 최초 문단 전체 선택·Cancel 행·다중 문단용 Select across paragraphs/picker·미확인 더보기 안내는 자체 UI다. 저장/실패/retry는 mock 상태이며 원본 실행 관찰이 아니다. 화면 비교에서 임의로 숨겨 동일성을 주장하지 않는다. 로그인 시트/계정 전환/이탈의 선택 폐기와 작성 quote 수명도 구분한다.

**Parity10 상태별 판정(2026-11-24):** [자체 정책과 시각 잔여](../FE_MEDIUM_PARITY_10_RESULT.md#changes). 삭제 확인/취소·로그인·실패 안내·미수록 전문/미수록 집계 안내·Reading tools는 유지한다. 신규 응답은 실제 경과 시간, 보관 fixture는 dateLabel이며 원본의 전체 시간 규칙으로 확정하지 않는다. 비교용832/834는 개발 웹의 명시적 query에서만 적용한다. 인용 편집은 body만 지원하므로 제거 버튼을 노출하지 않고 신규 작성의 제거는 유지한다. 자체 UI 높이와 원본 영역은 실제 비교 시 분리하며 현재 새 렌더가 없어 Q12 전체 완료가 아니다.

**Parity9(2026-11-24):** [작성 흐름의 상태별 판정](../FE_MEDIUM_PARITY_09_RESULT.md). Saved/Retry는 로컬 저장 상태, Edited는 로컬 수정 시각, 사진 선택기의 Local fixture와 발행의 모의 안내·본문 전체 미리보기·Publication mock 안내는 자체 UI로 유지한다. Unlisted는 선택할 때만 해당 상태를 표시한다. 원본 화면의 안내를 지워 일치시키지 않았으며 이번 브라우저 노출/배치 실측은 차단으로 미실행이다.

사진 선택 취소는 직전 제목/본문으로, 준비 성공은 이미지 뒤 본문으로 복귀하도록 요청한다. 이는 현재 앱의 입력 복귀 정책이며 원본에 없는 취소 실행 결과를 관찰했다고 기록하지 않는다. 준비 중 사진의 하단 표시는 기존 mock 정책이고 원본은 중간 삽입 위치를 제공하지 않는다.

**최신 정책 — 2026-11-24:** [잔여 정리](../FE_MEDIUM_PARITY_01_08_REVIEW.md). 일반 모드의 응답은 실제 mock 행을 사용한다. 명시적 개발 웹 `parityResponses=reference-v1`만 미수록 집계272/17/7/11/471을 공급하고 새 루트 응답과 합산한다. 빈 목록 안내 대신 미수록 본문 안내를 표시한다. 이 합산은 자체 비교 정책이며 원본의 답글 포함 규칙을 확정하지 않는다. S116/S132 사진은 원본 crop으로 보완했고 미수록 본문은 계속 생성하지 않는다.

**Parity 6 — Digest 자체 정책:** [결과](../FE_MEDIUM_PARITY_06_RESULT.md). 과거/새 호의 원본 기사 ID는 수정하지 않고 화면 표시 때 최신 Mute/Block을 적용한다. Unmute는 해당 호의 기존 글을 복원하며 Follow·이메일 설정은 바꾸지 않는다. 실제 발행/발송은 없다. June12/8 외 기사 조합·June7 빈 호·08:00Z 발행 시각은 mock fixture다. 원본 과거 호 변경/캐시 정책은 미확인이다. 미수록 본문·사진을 생성하지 않고 기존 안내·placeholder를 유지한다.

**Parity 5 추가 정책 명시:** 차단은 기존 follow를 자동 삭제하지 않는다. 관리 목록에서 사용자가 명시적으로 Unfollow하면 follow/email만 해제하고 mute/block은 유지한다. 기존 mock source가 허용하던 해제 계약을 UI에 연결한 자체 보완이며, 원본에서 확인한 차단 효과로 기록하지 않는다. [추가 재검토](../FE_MEDIUM_PARITY_05_RESULT.md#additional-review).

**Parity 5 갱신:** [관계·추천 관리 실행](../FE_MEDIUM_PARITY_05_RESULT.md)에서 About의 website 줄, 신고의 선택적 설명·Demo 안내, Mute/Block 확인/해제와 관리 목록을 실제 웹에서 확인했다. 원본 미수록 요소로 유지하며 촬영을 위해 숨기지 않았다. 이메일 신규 follow 기본 Off와 차단 시 접근 제한은 기존 mock 정책이다. S049의 On, S093의 다른 프로필 상태, S199의 남아 있는 카드를 하나의 실제 효과로 단정하지 않는다. 아래 코드 확인만 수행했다는 문구는 당시 이력이다.

**Parity 3 갱신:** [정책 기사 실제 실행](../FE_MEDIUM_PARITY_03_RESULT.md)을 추가했다. 아래 표의 Rules/듣기에 대한 Parity 2 코드 확인 기록은 당시 이력이다. 현재 [PolicyArticle](../../FE/src/features/responses/PolicyArticle.tsx)은 발췌 끝에 전문/현재 버전 차이와 mock 상호작용 안내·기존 공식 링크를 유지한다. 초기 응답은 실제 mock 0, 작성 후 1이며 원본272와 차이를 명시한다. 더보기의 표시 설정/현재 링크와 작성자 프로필 이동은 자체 mock 연결이고 원본에서 실행 결과를 관찰한 기능이 아니다. Listen은 기존 무음 mock·권한을 재사용한다. 조건별 캡처의 안내 노출과 남은 차이는 Parity 3 결과를 따른다.

[Parity 2 결과](../FE_MEDIUM_PARITY_02_RESULT.md) · [Q12 요구](../FE_MEDIUM_PARITY_BACKLOG.md#q12) · [실행 계획](EXECUTION_PLAN.md)

2026-11-23. 기존 mock 앱의 비교·기록 기준이다. 새 제품 정책이나 Medium 원본 동작을 확정한 문서가 아니다. 자체 기능과 모의 동작 안내를 유지하고, 현재 상태에서 실제 보이는 요소만 해당 원본의 차이로 기록한다. CSS로 안내를 숨기거나 별도 촬영 전용 제품 화면을 만들지 않는다.

## 상태별 처리

**Parity 4 추가 판정:** [실행 결과](../FE_MEDIUM_PARITY_04_RESULT.md)의 발행 글 표시 설정 메뉴와 자체 글 카드 Viewed는 기존 mock 읽기 기능을 연결한 자체 UI다. 원본 발행 글 상세의 도구 전체를 확인한 것으로 표현하지 않는다. 개발 웹의 `parityHistory=reference-v1`은 명시적 비교용 초기 데이터이며 방문 시각은 합성 값이다. Library 이력 내용과 삭제 확인/취소는 기존 자체 정책, Undo는 원본 미확인이다. 정책 S008 전용 경로도 방문/설정 소비를 검증했지만 P3의 원본 자산·숫자 차이는 남긴다. 아래 P2/P3의 코드 확인/미실행 문구는 당시 증거다.

| 요소·코드 | 실제 노출 조건 | 비교 처리와 이번 확인 | 잔여 담당 |
| --- | --- | --- | --- |
| [프로필](../../FE/src/features/profile/ProfileScreen.tsx) `Continue setup` | 로그인 후 `onboarding.canResume` | 신규 A에서 표시·재개·닫기, 기존 B에서 미표시를 이번 브라우저로 확인. 원본에 없는 재개 진입으로 분류; 모든 프로필에 항상 있다고 쓰지 않음 | 묶음14 온보딩/V30, 15 프로필/V32 |
| 프로필 `Drafts` | 로그인·Stories 탭 | A의 빈 초안 목록 진입/닫기와 B의 Stories 표시·Lists 미표시 확인. 초안 접근 경로 유지 | 묶음9 작성/V06~V10, 15 프로필/V32 |
| 프로필 모의 계정 안내 | guest/로그인별 문구, 스크롤 하단 | 실제 인증 아님을 보존. 첫 viewport에 없으면 그 원본의 가시 차이로 세지 않고 아래쪽 진입 상태를 별도 기록 | 묶음14 인증/V29, 15 프로필 |
| [인증](../../FE/src/features/auth/AuthDialogs.tsx) MOCK 배지·독자/결과 선택 | 인증 모달의 상태에 따라 표시 | A 로그인과 B 선택을 실제 확인. 실제 Google 인증·Medium 계정 선택으로 표현 금지 | 묶음14 |
| [설정](../../FE/src/features/settings/SettingsScreen.tsx) `Mock: member/free/friend` | 로그인·membership 상태에 의존 | A의 초기 Member 표시와 Friend 모의 변경 확인. 이름만 원본 구독 상태처럼 바꾸지 않음 | 묶음19/V31, 18/V33 |
| 설정 `Reading tools · local example`·기본 설명 수준 | 설정 아래 자체 읽기 영역 | 아래로 스크롤해 기본 설명 수준 선택 모달 진입/취소 확인. 원본 설정 섹션과 구분하여 유지 | 묶음4 읽기 정책, 18 설정 |
| [원문 기사](../../FE/src/features/article/ReferenceArticleView.tsx) `Reading tools` | 기사 하단 접힘 버튼; 펼침 때 설명 수준·자체 예시 | 열기/닫기 재검증. 접힌 내용은 원본 첫 viewport 차이로 세지 않음. 자체 설명을 원저자의 본문·Medium 기능으로 기록 금지 | 묶음4/V12·V16, 10/V13 |
| 기사 `[Uncaptured paragraphs omitted]`·응답 unavailable 등 | 보관 발췌의 missing 블록·미수록 응답 확장 | 근거 없는 전문 생성 없이 안내 유지. 가시 위치·문단 높이 차이는 원문 대조 시 잔여로 표시 | 묶음10/V13·V20 |
| [작성 글](../../FE/src/features/editor/WrittenStoryScreen.tsx) `모의 발행`·Unlisted | 로컬 발행 글 표시; Unlisted는 선택값에 의존 | 이번에는 코드 조건 확인. 현재 브라우저 발행·상태별 재촬영은 하지 않음. 실제 발행 효력으로 오인할 안내 삭제 금지 | 묶음9·10 |
| [공개 작성자 About](../../FE/src/features/community/PublicIdentityScreen.tsx) 웹사이트 줄 | About 탭이며 `identity.website` 존재 | 코드 조건 확인. 원본에 같은 줄이 있는 화면만 원본 항목; 없는 경우 추가 항목으로 기록. 모든 작성자/탭에 있는 것으로 일반화 금지 | 묶음5/V14 |
| [Rules](../../FE/src/features/responses/ResponsesPanel.tsx) 발췌 안내·현재 정책 링크 | 응답에서 Rules 분기 진입 | Parity2 당시 D08 기사 도구 연결 잔여는 [Parity3](../FE_MEDIUM_PARITY_03_RESULT.md)에서 보완. V21의 전문/버전·서체·간격과 상태별 비교 잔여는 유지하며 외부 최신 전문을 확보했다고 쓰지 않음 | 묶음3/D08 해결·V21 잔여; [통합 현재 판정](../FE_MEDIUM_PARITY_01_20_REVIEW.md) |
| [듣기](../../FE/src/features/listening/ListeningPlayer.tsx) 작성자 `· Mock` / `Mock preview · no audio` | 플레이어 세션 존재; 미니/확장 상태별 안내 | 이번에는 코드 조건 확인, 실제 재생·네이티브 오디오 미검증. 안내로 늘어난 행·높이는 V18 비교 차이로 유지 | 묶음12/V18·V19; 외부 서비스 Q08 |
| [멤버십](../../FE/src/features/membership/MembershipSheet.tsx) 모의 가격·선택·성공 안내 | 선택/완료/Welcome 단계별 표시 | A Member→Friend 선택·성공·Welcome까지 실행. 실제 결제 없음. S159 `You can now access the best of Medium.`는 원본 문구이므로 자체 추가로 분류하지 않음 | 묶음19/V31, Q08 |
| 검색의 한국어 금융 토픽·홈 미수록 기사 placeholder | 현재 fixture의 추가 토픽·미수록 기사 | 이번 S004/S069에서 확인. 전역 fixture에서 삭제하거나 원본 문구로 위장하지 않음 | 묶음17/V01~V05 |

## 후속 비교의 공통 기준

1. 원본 S/R/T/U/C와 같은 계정·권한·탭·선택·스크롤 조건을 먼저 지정한다. 원본 계정이 미확인이면 대응 fixture는 비교용 기본안으로 표시한다.
2. 자체 요소가 안 보이는 상태와 펼친/스크롤 후 상태를 분리한다. 존재만 확인한 코드, 현재 실행한 상태, 원본에서 관찰한 상태를 혼합하지 않는다.
3. 비교 표에는 원본 영역의 차이와 자체 UI가 차지하는 영역을 각각 적는다. OS 영역 또는 자체 안내를 임의 crop해 동일성 점수를 높이지 않는다.
4. 기능 접근을 유지한 채 위치를 바꿀 필요가 생기면 담당 묶음에서 전후 캡처·접근성·복귀·계정 수명을 재검증한다. 안내 삭제 또는 서비스 정책 변경은 이번에 채택하지 않았다.
5. Q12의 상태별 처리 기준은 정리했지만 모든 기능의 배치 보정은 미완료다. 특히 작성 글·About·Rules·듣기의 이번 판정은 코드 확인이며 실행 통과가 아니다.

원본 폰트·벡터·글꼴 선택 전체·범위 밖 mock 기능의 최종 제품 채택은 미확인이다. 근거 확보 후 보존/이동/별도 진입을 결정할 수 있으며, 현재는 기능 접근과 모의 효력 고지를 유지하는 기존 동작을 따른다.
