# Android·iOS 실행 환경과 사용자 검증 결과

<a id="current-mobile-status"></a>

## 현재 검증 상태 — 2026-12-02

| 플랫폼/범위 | 최종 기록 | 근거와 한계 |
| --- | --- | --- |
| Android 에뮬레이터 | 기존 31개 안내 시나리오와 이후 변경/조작의 사용자 확인을 수용하고 종료 | [최종 수용](#emulator-acceptance-20261127). 원본 200화면의 모든 상태 동일성을 뜻하지 않음 |
| iOS 시뮬레이터 | 개발 빌드 실행 및 1~34번 안내 검사 순회 종료 | [마지막 33/34번과 종료](#ios-user-checks-finished-20261202). 아래 별도 결함·세부 미확인의 일괄 해결은 아님 |
| 새 사용자 검사 결과 대기 | 0개 | 완료한 안내 묶음을 다시 요청하지 않음 |
| 실제 휴대폰·외부 서비스 효과 | 별도 미검증/미연결 경계 유지 | 시뮬레이터 통과를 실제 인증·결제·서버 저장·발송·음성의 성공으로 사용하지 않음 |

전체 단계와 다음 작업은 [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md#current-progress), 처리할 잔여의 분류는 [백로그](FE_MEDIUM_PARITY_BACKLOG.md#current-residuals)를 따른다. 이번 문서 정리에서는 앱·기기·테스트를 새로 실행하지 않았다.

**현재 범위 해석:** [Medium 재현 후 축소 결정](../AGENT/PROJECT_SCOPE.md#medium-first-20261202)에 따라 현재 FE 전체가 설계 대상이다. 아래 미지원 경계는 [필수 범위 여부](../AGENT/PROJECT_SCOPE.md#optional-scope-20261202)와 구분하며, 편집 Undo/Redo·작성 사진 선택을 미지원으로 읽지 않는다. 시각 차이는 현재 설계 진입의 필수 선행 조건이 아니고, 간헐 경고·입력 세부 미확인은 해결로 승격하지 않는다. 문서 갱신 직전의 [기능 재검토·Jest 검사](../AGENT/SOFTWARE_AGENT/COMMON/IMPLEMENTATION_STATUS.md#functional-review-20261202)는 새 모바일 실행 검증이 아니다.

<a id="mobile-residuals-20261202"></a>

### 별도 잔여와 근거

| 항목 | 현재 판정 | 상세 근거 |
| --- | --- | --- |
| iOS Bold·부제 기준선 | 약 1.45pt 움직임이 보고된 미해결 결함. 후속 줄 높이/커서 수정과 구분 | [서식 결함 관찰](#ios-editor-format-fix-20261130) |
| 간헐 애니메이션 경고 | 원인·재발 방지 미해결. 기능 통과와 별개 | [초안 Close 경고](#ios-draft-reopen-warning-20261201), [알림 검사 재현·실험 철회](#ios-notification-saving-warning-20261201) |
| 초기 안내의 세부 미확인 | 1~3번 등 개별 기록에서 별도로 미보고로 남긴 조작은 일괄 통과 처리하지 않음. 새 검사 요청 대기와 구분 | [한글 입력 결과](#ios-hangul-event-order-20261130), [최종 종료의 한계](#ios-user-checks-finished-20261202) |
| 지원/원본/외부 연동 경계 | 읽기 사진 경계·초안 삭제 등 미지원, 원본 미확인, 모의 기능 및 외부 미연결 유지 | [6단계 지원 경계](FE_MEDIUM_PARITY_22_RESULT.md#boundaries) |

## 날짜별 실행·수정·사용자 확인 이력

아래 기록의 '다음·대기·미실행·미커밋'은 작성 당시의 상태다. 최종 판정은 위 요약과 연결된 종료 기록을 따른다. 당시 검사 수치·실패·환경·사용자 보고는 보존하며 일부 하위 조작만 확인한 항목을 전체 통과로 바꾸지 않는다.

<a id="ios-git-handoff-20261202"></a>

**2026-12-02 Git 반영·작업 종료 인계:** 사용자가 진행 문서 갱신, 누적 변경의 커밋과 `git push origin main`, iOS 시뮬레이터 종료를 요청했다. 반영 범위는 목록/프로필/멤버십 모달 안전 영역, 작성자 사진과 순서 손잡이 정렬, 플레이어 하단 배경, 저장 상태 표시, iOS 본문 글꼴·줄 높이 및 관련 회귀 테스트와 진행 기록이다. 각 수정의 자동 검사·실행 근거와 미해결 항목은 아래에 보존한다. 이번 인계에서는 제품 코드를 추가로 변경하지 않고 최종 diff와 문서 링크를 점검한다. Git 반영·종료의 실제 결과와 커밋 해시는 완료 보고에서 확인한다.

다음 재개 위치는 **7단계 요구사항 정의서 → 기능 명세서 → DB 설계 → API 설계**다. iOS 1~34번 안내 검사 순회는 종료했고 새 사용자 검사 결과 대기는 0개다. 기존 간헐 경고·편집기 기준선·세부 미확인과 외부 서비스 미연결은 별도 잔여로 유지한다. 7단계 설계와 실제 서버/인증/결제 연동은 이번 반영 범위에 포함하지 않는다.

<a id="ios-user-checks-finished-20261202"></a>

**2026-12-02 사용자 확인 — 33/34번 통과·iOS 안내 검사 순회 종료:** 사용자가 마지막 두 검사에 “전부 다 동작해”라고 확인했다. 33번 OS 큰 글자에서 화면/입력/버튼 조작과 원상 복원, 34번 로그아웃·로그인 요구·취소·모의 재로그인·기존 개인 화면 복귀를 사용자 확인 통과로 기록한다. 안내한 1~34번 검사 순회는 종료하며 새로 요청한 검사 결과 대기는 0개다. 앞서 별도 잔여로 기록한 편집기 기준선, 간헐 애니메이션 경고 및 세부 미확인 항목의 원인 해결을 이번 응답으로 일괄 확정하지 않는다.

전체 실행 계획은 **1~6단계 진행·판정과 추가 iOS 사용자 검사를 마쳤고, 7단계 요구사항 정의·기능 명세·DB·API 설계는 미착수**다. 기존 Android/6단계 감사 결과에 이 기록을 추가하며 전체 200화면 재감사·원본 동일성·실제 외부 서비스 연동·출시 완료로 확대하지 않는다. 이번에는 진행 문서만 갱신하고 앱/설정/사용자 데이터 및 미커밋 변경을 보존했다. 추가 커밋/push와 7단계 설계는 수행하지 않았다.

<a id="ios-reader-font-accepted-last-checks-20261202"></a>

**2026-12-02 사용자 확인 — 32번 통과·마지막 33/34번 안내:** 사용자가 글꼴 변경 및 저장 중 문구 제거에 “오키 동작한다”라고 확인했다. 앞서 나머지 동작 정상 보고와 합쳐 32번을 사용자 확인 통과로 갱신한다. 다음은 33번 시뮬레이터 OS 큰 글자에서 Home·편집기·Library·앱 설정 조작과 원상 복원, 34번 로그아웃→저장 시 로그인 요구→취소→모의 로그인 복귀다. 둘은 아직 대기이며 기존 간헐 경고·편집기 기준선 등 별도 잔여는 그대로 둔다. 이번에는 진행 기록만 갱신하고 앱/설정/데이터 및 미커밋 변경을 보존한다.

<a id="ios-reader-font-saving-20261202"></a>

**2026-12-02 최신 — 27~31번 사용자 통과·32번 글꼴 갱신과 저장 문구 수정:** 사용자가 27번 통계, 28번 Digest, 29번 다운로드, 30/31번 다크 화면 검사를 순서대로 정상 확인했다. 32번은 나머지 동작 정상과 별개로 표시 설정의 저장 중 문구 및 Font 변경 미반영을 보고해 수정했다. 이번 두 항목은 사용자 재확인 대기이며 이후 새 검사는 33/34번 2개다. 기존 애니메이션 경고와 편집기 기준선 등 별도 잔여를 완료로 올리지 않는다.

- **재현·수정:** 실제 iOS에서 Sans serif를 선택하면 JS 스타일은 System으로 바뀌지만 본문은 Georgia로 남았다. 읽기용 NativePassageText를 iOS 글꼴·크기·줄 높이·OS 글자 배율 변경 때만 다시 연결해 새 서식을 적용한다. 하이라이트나 선택 상태 변경에는 같은 native 입력을 유지한다. RN의 같은 문자열 서식 비교에는 한국어 입력 등에서 갱신을 생략하는 경로가 있으나 이번 재현의 정확한 native 분기까지 디버거로 확정하지 않았다. 의존성 패치 없이 읽기 컴포넌트에서 처리했으며 작성 편집기는 변경하지 않았다.
- **본문 높이·저장:** 검증 중 두 줄 문단이 높이 30pt에 잘리고 내용 높이 이벤트가 갱신되지 않는 것도 확인했다. iOS는 기존 숨김 측정 Text의 실제 줄 영역으로 높이를 정해 마지막 줄까지 표시한다. DisplaySettingsFeedback에서 `표시 설정 저장 중…` 문구와 저장 중 행을 제거하고 자동 저장·실패 안내·재시도·초기 조회 안내는 유지한다. 설정 및 하이라이트의 기존 계정별 저장 소유권은 바꾸지 않는다.
- **원본 대조:** 보관된 Changing display 분석과 `sc_557c1fb7c6bf4dcc82ba1d6aba677f94` 원본 PNG를 확인했다. 원본에는 Font Default 행이 있으며 펼친 선택지는 미수록이다. 기존 모의 정책인 Default=Serif, Sans serif는 별도 글꼴이라는 구분을 유지했다. Font family는 기사 본문에 적용하며 제목·부제의 고정 서체는 유지한다.
- **자동 검증:** 타입 검사·변경한 5개 TS/TSX 파일 ESLint·관련 6파일 양 플랫폼 최종 **12 suites/87 tests 통과**, iOS 높이 측정 전용 1건은 Android에서 명시적으로 skip했다. 글꼴 교체 후 원문/강조 보존·이전 입력의 늦은 이벤트 무시·일반 선택 때 뷰 보존·높이 증가/감소·저장 실패/재시도를 검사했다. 최초 실행에서 새 테스트의 잘못 지정한 강조색을 기존 토큰으로 정정했다. ReadingParityNavigation의 다크 제목 기대색도 HEAD부터 사용 중인 흰색 `onAccent`와 달라 실패했으며 해당 기대값만 정정한 뒤 양 플랫폼 10 tests를 재실행해 통과했다. 제품의 제목 색상은 변경하지 않았다.
- **실제 iOS 확인:** 실행 중인 Kostolany iPhone 15/iOS 27.2에서 등록된 UI 콜백으로 Serif→Default→Sans serif, 100%→200%→100%, 설정 재열기를 확인했다. 본문 글꼴·크기·전체 줄이 실제 캡처에서 달라지고 기존 Because 하이라이트는 유지됐다. 저장 중 `isSaving: true`일 때 해당 문구는 없었다. 선택 열기/닫기 전후 같은 native 입력 tag와 60pt 높이를 유지했고 이 짧은 경로의 새 콘솔 경고는 0개였다. 기존 간헐 경고 해결 증거로 사용하지 않는다.
- **증거·한계:** `/tmp/kostolany-reader-font-before-sans.png`, `/tmp/kostolany-reader-font-before-serif.png`, `/tmp/kostolany-reader-font-sans-final.png`, `/tmp/kostolany-reader-font-serif-final.png`, `/tmp/kostolany-reader-font-sans-200.png`. 최종 선택은 작업 시작 때의 Sans serif/100%/밝은 테마로 복원했고 같은 기사 본문을 열어 둔다. 실제 손가락 드래그·OS 큰 글자·Android native·VoiceOver/TalkBack은 이번 미검증이다. 기존 미커밋 변경·사용자 데이터·앱/Metro를 유지하며 새 커밋/push는 없다.

<a id="ios-listening-membership-safe-area-20261202"></a>

**2026-12-02 최신 — 24번 사용자 통과·25/26번 기능 통과와 화면 가장자리 보완:** 사용자가 24번 정상, 25번 재생/속도 등 기능 정상, 26번 멤버십 선택 기능 정상을 보고했다. 별도로 확장 플레이어 하단 회색 띠와 멤버십 X의 상태 표시줄 겹침을 지적해 해당 두 화면만 수정했다. 25/26번 화면 수정의 최종 사용자 확인은 대기이며 다음 새 검사는 27~34번 8개다. 기존 `onAnimatedValueUpdate` 경고와 앞선 별도 잔여는 이번 기능 통과와 구분한다.

- **변경·책임:** ListeningPlayer 모달 내부에 SafeAreaProvider를 추가하고 하단 안전 여백을 회색 배경이 드러나던 시트 padding에서 배경이 있는 푸터의 SafeAreaView로 옮겼다. 스크롤 최소 높이도 하단까지 포함하도록 조정해 그라데이션/푸터 배경이 화면 끝까지 이어진다. MembershipSheet의 독립 모달 내부에도 provider를 추가했으며 내장 MembershipPanel의 여백 계약은 유지한다. 재생/속도 상태와 멤버십 세션·선택·계정 플랜 로직은 변경하지 않았다.
- **원본 비교:** 보관된 Medium iOS Listening to a story의 `sc_45ddcc1f43a54523a1314ce563abf5ee`와 Subscribing to Medium의 `sc_b4e85416681544c9b996826eefa22432` 분석·원본 PNG를 직접 확인했다. 플레이어 배경의 하단 연속성과 멤버십 X의 상태 표시줄 아래 위치를 비교했으며 모의 음성/가격 안내 등 기존 자체 요소는 유지했다. 원본 제품 빌드·기기는 미확인이다.
- **자동 검증:** `npm run typecheck`, 수정한 두 파일 ESLint, ListeningNavigation/MembershipNavigation의 iOS·Android **4 suites/30 tests**, `git diff --check` 통과. 레이아웃 상수를 복제하는 새 테스트는 추가하지 않고 기존 기능 회귀와 실제 iOS 렌더를 확인했다. 이후 들여쓰기만 정리했다.
- **iOS 실행:** 실행 중인 Kostolany iPhone 15/iOS 27.2(393×852pt, 캡처 1179×2556px)에서 Fast Refresh 후 플레이어 하단 회색 띠가 없고 푸터 배경이 끝까지 이어지는 것을 확인했다. 멤버십 X의 실제 영역은 x8/y70/48×48pt다. 등록된 UI 콜백을 통해 속도 창 취소→플레이어 접기, 멤버십 월간→연간→월간, X 닫기→재진입을 확인했다. 월간 선택으로 복원했고 플랜 Select는 실행하지 않았다. 이 짧은 검증 경로의 새 콘솔 경고는 0개지만 기존 간헐 경고 해결 증거로 사용하지 않는다.
- **증거·한계:** `/tmp/kostolany-listening-safearea-after.png`, `/tmp/kostolany-membership-safearea-after.png`. 속도 창의 별도 임시 캡처는 Refresh 안내가 포함되어 최종 화면 증거에서 제외했다. 실제 터치/VoiceOver·Android native 화면·회전/큰 글자는 이번 미검증이다. 사용자 이미지는 보존하고 기존 미커밋 변경·실행 중인 앱/Metro를 유지했다. 커밋/push·의존성/ENV 변경은 없다. 최종 화면은 월간 선택의 멤버십 창이며 두 수정 부위만 사용자 재확인한다.

<a id="ios-notification-saving-warning-20261201"></a>

**2026-12-01 최신 — 24번 진행 중·알림 설정 Saving 표시 제거·전환 경고 미해결:** 사용자가 알림 진입 시 경고와 이메일 `New stories from subscribed writers` 변경 때 작은 `Saving…` 표시를 보고했다. NotificationSettingsScreen의 공통 저장 진행 문구/행을 제거했다. 낙관적 선택·접근성 busy 상태·실제 저장과 실패 안내/Retry는 유지하며 프로필 Save 스피너는 변경하지 않았다. 24번 전체를 사용자 확인 통과로 올리지 않는다.

- **표시·검증:** 타입 검사·수정 파일 ESLint·NotificationNavigation/DigestNavigation/notifications 양 플랫폼 **6 suites/70 tests** 통과. 현재 iPhone 15/iOS 27.2에서 등록된 토글 콜백으로 원래 Off→On을 실행해 저장 중 `busy: true`, 선택 On, `Saving` 텍스트 없음→완료 후 busy false를 확인하고 Off로 복원했다. 최종값도 Off다. `/tmp/kostolany-notification-settings-no-saving.png`는 복원 후 화면이며 저장 중 캡처로 확대하지 않는다. 보관 원본 Changing notification settings의 `sc_368c53cd77e2421e8279124ce03301f4`를 확인했지만 이메일 저장 중 원본은 없으며 이번 삭제는 사용자 요청에 따른다.
- **경고 확인:** 실제 콘솔의 `Sending \`onAnimatedValueUpdate\` with no listeners registered.`를 확인했다. 이메일 설정 뒤로→Home→알림→Jordan→뒤로→Home→Profile/설정/이메일 복귀에서 새 경고 4개가 재현됐다. RN AnimatedValue의 구독 제거와 iOS NativeAnimatedTurboModule의 대기열 기반 값 관찰 중지 사이의 수명/순서가 조사 대상이며 아직 원인을 완전히 확정하지 않았다. 화면의 경고 안내만 보고 저장 실패 또는 무해한 경고라고 판정하지 않는다.
- **실험과 철회:** react-native-screens의 ref/전환 이벤트 연결을 안정화한 실험에서 초기 3회 이동은 새 경고가 없었으나 추가 알림/기사 이동 중 10개가 재발했다. `/tmp/kostolany-notification-animation-verify.log`에 후속 실패를 기록했다. 실험 패치와 변경한 의존성 3파일은 모두 원본 바이트로 복원했다. 매 렌더에 ref 정리가 전혀 없어야 한다고 가정한 임시 테스트도 두 플랫폼에서 실패했으며 정상 Animated props 변경까지 금지하는 부적절한 조건이어서 삭제했다. 실험 중 통과한 8 suites/60 tests·양 플랫폼 Hermes export는 경고 해결 증거로 사용하지 않는다. 경고 필터·빈 전역 리스너·애니메이션 끄기는 적용하지 않았다.
- **보존·다음:** 앱/Metro·이전 변경·사용자 이미지를 보존했고 커밋/push는 없다. Fast Refresh로 하위 탐색 상태가 초기화된 뒤 알림과 설정을 다시 열어 확인했으며 최종 화면은 Email notifications다. 알림 확인 과정에서 Jordan 알림이 읽음 처리됐고 기사 확인은 읽기 기록에 반영될 수 있다. 저장 문구 삭제는 완료, 경고와 24번 사용자 결과는 미완료다. 이전 안내의 Highlights는 실제로 스위치가 아니라 Tailored for you/All/Off 선택 후 Done을 누르는 항목이며, 재진입 후 원래 선택으로 복원한다. Android native·VoiceOver/TalkBack·다른 전환 경로 전체는 이번 미검증이다.

<a id="ios-profile-accepted-save-spinner-20261201"></a>

**2026-12-01 사용자 확인 — 23번 통과·저장 표시를 스피너로 변경:** 사용자가 “다 동작해”라고 확인해 프로필 X/Save 안전 영역 수정과 23번 소개 취소·저장·재진입·원상 복원을 사용자 확인 통과로 갱신했다. 이어 요청한 대로 ProfileEditorSheet의 `Saving…` 표시를 같은 버튼 안의 작은 ActivityIndicator로 교체했다. 원본의 저장 중 화면을 재현했다는 의미가 아니라 사용자가 요청한 표시 변경이다.

- **동작:** 기존 `isDuplicate` 조건에서만 스피너를 표시하므로 같은 내용의 중복 저장 차단과 버튼의 접근성 이름/busy 상태를 유지한다. 저장 중 입력을 더 바꾼 경우 기존 `Save again`, 실패 시 `Retry` 경로를 보존한다. 새 상태·타이머·강제 대기 시간은 추가하지 않았다.
- **검증:** 타입 검사·수정 파일 ESLint·ProfileScreen/ProfileDetailsNavigation 양 플랫폼 **4 suites/36 tests** 통과. 저장 실패·재시도·추가 입력·늦은 응답·자식 편집 수명 회귀를 확인했고 표시 구현만 복제하는 새 테스트는 추가하지 않았다. 이번 스피너의 실제 native 표시/VoiceOver/TalkBack은 미확인이며 직전 안전 영역 캡처를 스피너 검증으로 사용하지 않는다. 사용자 프로필 데이터·화면을 검증용으로 변경하지 않았고 기존 미커밋 변경과 앱/Metro를 유지했다. 커밋/push는 없다.
- **다음:** 24번 알림 열기와 푸시/이메일 설정 변경·재진입·원상 복원이며 아직 사용자 결과는 대기다. 기존 애니메이션 경고 등 별도 잔여는 유지한다.

<a id="ios-profile-editor-safe-area-20261201"></a>

**2026-12-01 최신 — 23번 진행 중·프로필 편집 X/Save 안전 영역 수정:** 사용자가 프로필 편집의 X·Save가 상태 표시줄과 겹친다고 보고했다. 23번 전체는 아직 사용자 확인 대기다.

- **수정·원본:** ProfileEditorSheet 모달 내부에 SafeAreaProvider를 두고 바깥은 상단/좌우, 시트 내부는 하단 안전 여백을 담당하도록 했다. 이름·소개·사진·대명사 초안과 저장/취소 로직은 변경하지 않았다. 같은 모달의 ProfilePhotoMenu도 하단 안전 여백을 적용해 Cancel이 홈 인디케이터 영역으로 내려가지 않게 했다. 보관 원본 Editing profile information의 `sc_a829121c47a444cd8a8fd0d9889edaed` PNG에서 상태 표시줄 아래의 X/Edit profile/Save와 하단까지 이어지는 시트 배경을 확인했다.
- **실제 iOS:** iPhone 15/iOS 27.2, 393×852pt, 세로·밝은 화면에서 X/Save의 72×48pt 영역이 수정 전 y6.667pt에서 수정 후 키보드 닫힘 y69.333pt, 열림 y65pt로 내려왔다. 제목도 완전히 보였다. 대명사 하위 화면의 뒤로/Done은 측정 시 y72.333pt였고 사진 메뉴 Cancel은 y754~810pt로 하단 42pt를 확보했다. 캡처는 `/tmp/kostolany-profile-editor-safe-before.png`, `/tmp/kostolany-profile-editor-safe-after.png`, `/tmp/kostolany-profile-editor-safe-keyboard.png`, `/tmp/kostolany-profile-pronouns-safe.png`, `/tmp/kostolany-profile-photo-menu-safe.png`다.
- **검증·보존:** 타입·수정 파일 ESLint·ProfileScreen/ProfileDetails/ProfileNavigation/ProfileDetailsNavigation 양 플랫폼 **8 suites/64 tests** 통과. 기존 취소/저장/재진입·저장 경합·사진/대명사 회귀 검사를 사용했다. 실제 앱에서 사진/대명사 메뉴는 등록 콜백으로 열고 취소했으며 물리 터치 검증과 구분한다. 수정 직후 이름/소개 입력과 저장 프로필의 전후 일치를 확인했고 저장·새 사진 선택·대명사 변경은 수행하지 않았다. 최종 확인 때는 프로필 편집 창이 닫히고 글쓰기 화면이 관찰되어 추가 화면 조작이나 입력 복원을 하지 않았다. 측정 전역을 제거했고 기존 변경·앱/Metro 실행을 유지했다. 커밋/push는 없다.
- **잔여:** 수정 후 실제 X/Save 터치와 23번 소개 취소·저장·원상 복원을 사용자 확인으로 이어간다. Android native·회전·큰 글자·VoiceOver/TalkBack·실제 사진 선택은 이번 미실행이며 기존 애니메이션 경고 등 별도 잔여는 유지한다.

<a id="ios-library-links-accepted-next-profile-20261201"></a>

**2026-12-01 사용자 확인 — 22번 통과·다음 23번:** 사용자가 “전부 정상동적”이라고 확인했다. Highlighted의 기존 구절과 해당 발행 글/강조 연결, Reading history의 최근 기사 표시·열기·뒤로 복귀를 사용자 확인 통과로 기록한다. 다음은 Profile→Edit your profile→Short bio 원래 값 보관→끝에 ` iOS 검사` 추가(기존 빈 값이면 `iOS 검사`)/Cancel→재진입 시 원래 값 확인→같은 수정/Save→About와 편집 재진입에서 저장 내용 확인→원래 소개로 복원/Save→About 확인이다. 23번 및 기존 별도 경고·미검증은 대기이며, 이번에는 문서만 갱신하고 사용자 프로필이나 앱 상태를 직접 변경하지 않는다.

<a id="ios-delete-sheet-handle-centered-20261201"></a>

**2026-12-01 사용자 확인 — 21번 기능 통과·삭제 확인 창 회색 막대 중앙 정렬:** 사용자가 삭제 검사 나머지는 정상이라고 확인했고, Delete list 위의 회색 막대를 지적했다. 보관 원본 `sc_a1562b1931fc4650a544861094934588` PNG에도 중앙의 회색 막대가 있으므로 표시를 유지하고 왼쪽 치우침을 수정했다.

- **수정:** LibrarySheet confirmation 헤더에서 `left: '50%'`/음수 margin으로 배치하던 막대를 헤더 전체 폭의 절대 위치 컨테이너 안에 중앙 정렬했다. 막대 36×4pt, 제목·×·삭제 버튼·기존 안전 영역 처리는 유지하며 장식 컨테이너는 터치를 받지 않는다. 현재 confirmation variant 소비자는 목록 삭제 확인 창뿐이다.
- **검증:** 실제 iPhone 15/iOS 27.2, 393×852pt, 세로·밝은 화면에서 막대 x178.667/폭36pt로 중심196.667pt, 시트 중심196.5pt와 0.167pt 반올림 차이였다. `/tmp/kostolany-delete-sheet-handle-centered.png`에서 표시를 확인했다. 타입·수정 파일 ESLint·ListManagementNavigation/ListEditingNavigation 양 플랫폼 **4 suites/40 tests** 통과. Android native·회전·큰 글자·스크린리더는 이번 미실행이다.
- **사용자 상태·검증 정리:** 사용자는 이미 시험 목록 삭제 후 Netflix 기사에 있었다. Fast Refresh 후 Home으로 이동해 Library에서 별도 빈 목록 `QA 정렬 확인 20261201 2310`을 만들었다. 등록된 UI 콜백으로 삭제 창을 열어 캡처/측정하고 × 취소 시 목록 유지, 재진입/Delete 시 이 임시 목록만 삭제됨을 확인했다. 물리 터치 검증과 구분한다. 최종 임시 목록 없음·창 닫힘·기존 목록 ID/내용의 전후 일치를 확인하고 측정 전역을 제거했으며 화면은 Library에 두었다. 사용자 목록/기사 추가 삭제·앱/Metro 재시작·커밋/push는 하지 않았다.
- **다음 22번:** Library 상단 가로 탭의 Highlighted에서 기존 구절을 눌러 해당 발행 글과 강조 구절 연결 확인→뒤로→Reading history에서 방금 읽은 기존 기사 제목 확인/열기/뒤로 확인이다. 기존 하이라이트가 없으면 `No highlights yet`를 기록하고 연결 확인을 완료로 올리지 않는다. 22번과 기존 경고 등 별도 잔여는 대기다.

<a id="ios-reorder-accepted-next-delete-20261201"></a>

**2026-12-01 사용자 확인 — 20번 손잡이 수정 수용·다음 21번:** 사용자가 수정 후 “ㅇㅇ 다음은 뭐햐ㅐ?”라고 답해 손잡이 표시 수정도 수용한 것으로 기록하고 20번을 반복하지 않는다. 다음은 시험 목록 `kjkj edit`의 삭제 취소와 확정이다. 순서 편집 화면이면 Cancel로 닫기→목록 상단 …/Delete list→확인 창의 ×로 취소→목록·기사 2개 유지 확인→다시 Delete list/빨간 Delete→Your lists에서 시험 목록만 사라지고 다른 목록 유지→Home에서 기존 두 기사 열림 확인 순으로 안내한다. 21번 결과는 대기이며, 기존 미해결 경고와 별도 미검증은 유지한다. 이번에는 진행 문서만 갱신하며 사용자 목록을 직접 삭제하거나 앱 상태를 바꾸지 않는다.

<a id="ios-reorder-handle-centered-20261201"></a>

**2026-12-01 사용자 확인 — 20번 기능 통과·순서 손잡이 중앙 정렬 수정:** 사용자가 이름 변경과 순서 편집은 정상이라고 확인했고, 기사 행 오른쪽 손잡이가 위에 치우친 표시 결함을 보고했다. 20번 기능은 사용자 확인 통과로 기록한다.

- **수정·근거:** `ReorderListEditor.tsx`의 손잡이를 `top: '50%'`와 고정 이동값으로 배치하던 방식에서 행 위아래를 채우는 영역 내부 중앙 정렬로 바꿨다. 저장·취소·드래그 상태와 행 높이, 제목 위치는 유지한다. 보관된 Medium Reordering items의 `sc_6a1036b35729490195c460e5b934bd68` 원본 PNG에서 한 줄·두 줄 제목 모두 행 중앙의 손잡이를 확인했다.
- **실제 iOS 확인:** Kostolany iPhone 15/iOS 27.2, 393×852pt, 세로·밝은 화면에서 두 줄 행 90pt와 한 줄 행 69pt를 측정했다. 수정 전 손잡이 중심은 행 중심보다 약 24pt 위였고, 수정 후 48pt 폭의 손잡이 영역이 각 행 전체 높이를 채우며 중심이 일치했다. 제목과 행 높이는 그대로다. 시뮬레이터 캡처 `/tmp/kostolany-reorder-grip-before.png`, `/tmp/kostolany-reorder-grip-after.png`로 표시를 대조했다.
- **검증·보존:** 타입 검사·수정 파일 ESLint·기존 ListEditingNavigation 양 플랫폼 **2 suites/16 tests** 통과. 실제 화면의 순서 편집을 다시 열어 측정했으며 사용자 목록 `kjkj edit`의 이름·설명·기사 순서는 수정하지 않았다. 앱/Metro 재시작과 커밋/push는 하지 않았다. Android native·큰 글자·회전·스크린리더·수정 후 실제 손잡이 드래그는 이번 미검증이며 스타일만 복제하는 새 테스트는 추가하지 않았다. 이전 미커밋 변경과 사용자 이미지, 별도 미해결 경고는 유지한다.
- **다음:** 수정된 손잡이 표시 확인 후 21번 시험 목록 삭제의 취소/확정 및 원래 기사 보존 확인으로 이어간다.

<a id="ios-list-create-accepted-next-reorder-20261201"></a>

**2026-12-01 사용자 확인 — 19번 및 Cancel 수정 통과·다음20번:** 사용자가 “ㅇㅇ 동작함 전부”라고 확인했다. 목록 창 Cancel 실제 조작과19번 생성 취소/미생성, 생성 후 목록1개, 서로 다른 기사 두 개 저장 결과를 사용자 확인 통과로 갱신한다. 같은 검사는 반복하지 않는다. 다음20번은 방금 만든 시험 목록(사용자가 직접 입력한 이름 허용)의 목록 관리 …→Edit list info→이름 `iOS 검사 목록 수정`/Save→Library 재진입 후 이름 유지→…/Reorder items→현재 두 번째 기사 오른쪽 세 줄 손잡이를 첫 번째 위로 드래그/Cancel→원래 순서 확인→같은 드래그/Done→재진입 후 변경 순서와 기사2개 유지다. 현재 보이는 첫째/둘째 순서를 기준으로 비교하고 초기 기사 순서를 추측하지 않는다. 목록은21번까지 유지하며20번 결과 및 기존 경고/별도 잔여는 대기다. 이번에는 진행 문서만 갱신하며 앱/사용자 상태 변경·테스트 반복·커밋/push는 하지 않는다.

<a id="ios-library-sheet-safe-area-20261201"></a>

**2026-12-01 최신 — 19번 진행 중·목록 창 Cancel 안전 영역 수정:** 사용자가 새 목록 입력 화면의 Cancel이 상태 표시줄과 겹친다고 보고했다.19번은 진행 중으로 유지하고 같은 묶음에서 이어간다.

- **원인·공통 수정:** LibrarySheet의 모달에 별도 SafeAreaProvider가 없어 native SafeAreaView가 해당 모달의 안전 영역을 반영하지 못했다. 모달 내부 provider를 추가하고 상단/좌우는 바깥 안전 영역, 하단은 시트 내부 SafeAreaView로 처리한다. 목록 생성·수정·Save to와 이 컴포넌트를 쓰는 창에 함께 적용되며 고정 기종 여백은 추가하지 않는다. 폼 상태·저장/취소 계약·키보드 회피 방식은 유지한다. 보관 원본 Creating a list의 `sc_ca3b32e4373a40fc84405838671eab27` PNG에서 상태 표시줄 아래의 Create new list/Cancel과 하단 흰 배경을 대조했다. 기존 투명 배경색 등의 시각 차이는 유지한다.
- **실제 iOS:** Kostolany iPhone15/iOS27.2,393×852pt,세로/밝은 화면에서 Cancel의48×48pt 영역은 수정 전 y14pt→수정 후 키보드 닫힘 y72.333pt,열림 y68pt였다. 제목도 표시되고 화면 키보드가 열린 상태에서 Create까지 보였다. 원본 캡처는 `/tmp/kostolany-library-safe-area-keyboard.png`, `/tmp/kostolany-library-safe-area-closed-keyboard.png`다. 키보드 닫힘 때 시트 배경이 화면 하단까지 이어지는 것을 확인했다.
- **입력·조작 보존:** Fast Refresh로 화면이 Home으로 바뀌어 Library/New list를 다시 열고 직전 이름 `list name`·설명 `Ffggfff`·Private 꺼짐을 복원했다. Cancel 등록 콜백 호출 전후 저장 목록 스냅샷은 같았다. 이후 사용자가 다른 이름/설명을 입력한 상태가 관찰돼 추가 입력 복원·화면 이동은 중단하고 최신 사용자 입력을 그대로 뒀다. 닫기/재진입은 사용자 조작과 겹쳤으므로 물리 Cancel 터치 성공을 에이전트가 확정하지 않는다. 앱/Metro 재시작·새 목록 생성/삭제는 하지 않았고 임시 측정 전역은 제거했다.
- **검증·잔여:** 타입·수정 파일 ESLint와 목록 관리/편집/북마크/알림/Digest/박수·이력/추천 navigation의 iOS·Android **14 suites/110 tests** 통과. 기존 생성 취소·저장·재진입 회귀 검사를 사용하고 스타일 수치만 복제하는 테스트는 추가하지 않았다. 자기 검토와 diff 공백 검사를 완료했다. Android native·가로/큰 글자·VoiceOver/TalkBack·다른 소비 화면의 native 전체 확인은 이번 미실행이다. 이전 프로필 수정과 사용자 첨부 `image.png`를 보존하며 추가 커밋/push는 없다. 기존 애니메이션 경고/진단 중 종료와 다른 미확인 항목을 해결로 올리지 않는다.

<a id="ios-author-accepted-next-list-20261201"></a>

**2026-12-01 사용자 확인 — 18번 작가 통과·다음19번 목록 생성/저장:** 직전 안내한 Kris Gage의 팔로우·옵션 닫기·재진입 유지·Unfollow·해제 유지와 Aleid ter Weel 상태 보존에 사용자가 “정상”이라고 확인했다.18번을 사용자 확인 통과로 기록하고 반복 요청하지 않는다. 다음19번은 Library/Your lists→New list→이름 `iOS 검사 목록`, 설명 `아이폰 저장 확인` 입력/Cancel→목록 미생성 확인→같은 값/Create→목록1개 확인→Home 첫 두 기사를 각각 상세 화면에서 저장 아이콘/Save to로 이 목록에 체크/Done→Library에서 서로 다른 두 기사 확인이다. 다른 저장 목록의 기존 체크와 Private 설정은 유지한다. 새 시험 목록은20번 수정/순서 변경에 이어 사용하므로 남겨 둔다.19번 결과와 기존 경고/앞선 별도 잔여는 아직 대기다. 이번에는 진행 문서만 갱신하며 앱 코드·상태 변경, 테스트 반복, 커밋/push는 하지 않는다.

<a id="ios-topic-accepted-next-author-20261201"></a>

**2026-12-01 사용자 확인 — 17번 토픽 통과·다음18번 작가:** 사용자가 직전 안내한 Life의 Follow→Following 전환, 뒤로/재진입 유지, 추천 기사 열기/복귀, 해제 후 재진입 유지에 “전부 정상”이라고 확인했다.17번을 사용자 확인 통과로 기록하고 반복 요청하지 않는다. 다음은18번 Kris Gage의 팔로우·옵션 닫기·재진입·Unfollow·해제 유지와 다른 작성자 상태 보존이다. Home 두 번째 글 작성자 Aleid ter Weel의 기존 버튼 상태를 먼저 메모하고, 첫 글 작성자 Kris Gage에서 시험한 뒤 Aleid 상태가 같은지 비교한다. 작가는 Following을 누르면 옵션이 열리며 메뉴의 Unfollow를 눌러 해제한다. 처음 팔로우 중이었다면 시험 후 원상 복원한다.18번 결과와 기존 애니메이션 경고/진단 중 종료·앞선 별도 잔여는 대기다. 이번에는 진행 문서만 갱신하며 앱 코드/데이터/실행 상태 변경·테스트 반복·커밋/push는 하지 않는다.

<a id="ios-profile-accepted-next-topic-20261201"></a>

**2026-12-01 사용자 확인 — 작가 사진 잘림 해결·다음17번 토픽:** 사용자가 사진 잘림 해결을 확인했다. 해당 표시 결함은 사용자 확인 통과로 갱신하며 반복 요청하지 않는다. 앞서 보고한16번 기능 동작 확인을 유지하고, 애니메이션 listener 경고와 진단 중 종료의 원인 미확정은 별도 잔여로 남긴다. 다음은17번 토픽 팔로우/재진입/해제와 추천 글 복귀다. 기존 예시 Technology에는 fixture 기사가 없어, 실제 추천 글이 있는 Life를 사용한다. 현재 프로필에서 뒤로→검색어 `Life`/Topics→정확히 Life 선택→Follow/Following→뒤로/재진입 후 Following 유지→Recommended stories의 `How Much Time Do We Have Before the Atlantic Ocean’s Collapse?` 열기/뒤로→Following을 눌러 Follow로 해제→재진입 후 해제 유지 순서로 안내한다. 로그인창이 뜨면 기존 모의 로그인 후 이어가며, 시작 시 팔로우 중이었다면 시험 후 원상 복원한다. 17번 결과는 아직 대기이며 이번에는 진행 기록만 갱신한다.

<a id="ios-search-profile-warning-20261201"></a>

**2026-12-01 최신 — 16번 검색 기능 사용자 확인·프로필 사진 잘림 수정:** 사용자는 검색 기사에서 뒤로가기와 People의 작가 진입 등 기능은 동작하지만 경고 배너와 Jordan Gibbs 사진 윗부분 잘림이 있다고 보고했다. 보고된 기능 동작은 수용하고 표시/경고 재확인만 남긴다. 15번 수정 후 X 실제 터치의 별도 확인과 앞선 입력·편집기 기준선 잔여는 유지한다.

- **사진 원인·수정:** PublicIdentityScreen의 첫 identity 행에 `marginTop: -4`가 있어 FlatList 밖으로 사진이 올라갔다. 실제 iPhone15/iOS27.2의 목록 상단은 y99pt, 사진 상단은 y95.333pt였다. 음수 여백을 제거한 뒤 사진 상단이 y99.333pt로 바뀌고 원형 전체가 보였다. 보관된 Author detail 원본 `sc_3de359a1c13340968c4b733188faa6d1`의 전체 원형 사진과 대조했다. 사진 크기56pt·목록 내용·팔로우 상태 계약은 유지한다. 수정 전/후 캡처는 `/tmp/kostolany-profile-before.png`, `/tmp/kostolany-profile-after.png`다.
- **경고는 미해결:** inspector의 기존 console 기록에서 `Sending onAnimatedValueUpdate with no listeners registered.`를 확인했다. 과거 Close/온보딩에서 기록한 경고와 같은 문구이나 동일 원인이라고 확정하지 않는다. 수신 listener 제거와 native 애니메이션 정리 사이의 경합 가능성을 조사했으며 경고 숨김·빈 전역 listener·의존성 패치는 적용하지 않았다.
- **진단 중 종료·복구:** Fast Refresh와 임시 애니메이션 호출 추적을 사용한 뒤 프로필 뒤로가기 콜백에서 앱이 종료됐다. `Kostolany-2026-12-01-223039.ips`와 시스템 로그에는 `RCTNativeAnimatedNodesManager disconnectAnimatedNodes:childTag:`의 `childNode is a required parameter` assertion이 남았다. 진단의 영향과 제품 재현을 아직 분리하지 못해 사용자가 보고한 경고의 확정 원인으로 기록하지 않는다. 앱만 재실행했으며 메모리 모의 세션/시험 데이터의 자동 복원을 주장하지 않는다. 새 실행에서는 진단용 API 교체 없이 brain 기사 진입/뒤로가기 콜백이 정상 복귀했고 해당 console 경고는 재발하지 않았다. 이 결과를 경고 해결로 올리지 않는다. 이전 프로세스의 임시 추적/측정 전역은 종료와 함께 소멸했다.
- **검증·범위:** 타입 검사, 수정 파일 ESLint, SearchCategoriesNavigation/SearchNavigation/CommunityNavigation의 iOS·Android **6 suites/22 tests** 통과. 사진은 실제 iOS 화면/좌표로 확인했으며 navigation 재확인은 등록 콜백 호출로, 물리 터치와 구분한다. Android native·가로·큰 글자는 이번 미실행이다. 스타일 수치 복제 테스트는 추가하지 않았다. 앱은 다시 실행해 두고 사용자 첨부2파일과 기존 참조 자료를 보존한다. 추가 커밋/push는 하지 않는다.

**2026-12-01 작업 종료·재개 위치:** 사용자가 공유창 수정의 로컬 커밋과 iOS 시뮬레이터 종료를 요청했다. 수정 코드1파일과 기존 진행 문서2파일을 커밋하고 `Kostolany iPhone 15`를 종료한다. 직전 타입·lint·6 suites/76 tests 통과 뒤 실행 코드 추가 변경은 없어 검사를 반복하지 않는다.15번의 나머지 공유 동작은 사용자 확인 완료이며 수정 후 X 실제 터치 결과는 별도로 보고받지 않아 대기를 유지한다. 다음 재개 시 공유창 X 닫기만 확인한 뒤16번 검색으로 이어간다.16~34번은19개이며 앞선 입력 세부 미확인·Bold/부제 기준선·Close 경고는 별도로 유지한다. 시뮬레이터 재시작 시 메모리 모의 로그인/시험 데이터가 자동 복원된다고 가정하지 않고 필요한 상태만 준비한다.

<a id="ios-share-safe-area-20261201"></a>

**2026-12-01 최신 — 15번 공유 기능 사용자 확인·X 안전 영역 수정:** 사용자가 공유 카드/Share via... 등 나머지 조작은 정상이라고 보고했으나 공유 화면의 X와 제목이 상태 표시줄에 겹쳤다.15번은 나머지 동작 확인을 수용하고 수정 후 실제 X 터치만 재확인한다. 아직16번으로 넘기거나15번 전체 통과로 올리지 않는다.

- **원인·변경:** 공유 모달에 별도 SafeAreaProvider가 없어 모달의 안전 여백이 반영되지 않았다. ShareSheet 내부에 provider를 추가해 top/left/right 여백을 적용하고 bottom 여백은 시트와 같은 테마 배경으로 채운다. 검은 상단 배경의 상태 표시줄은 밝은 글자로 표시하고 닫을 때 이전 색으로 복귀한다. 여러 화면에서 내장하는 SharePanel의 배치·공유 계약과 본문/선택 저장 로직은 변경하지 않았다. 보관된 `Sharing a story` 원본 `sc_d1c962cd0a8240ee94769a612a81d64f`의 PNG와 분석을 확인했으며 상단 분리/하단 흰 배경을 기준으로 삼았다. 인용 카드/자체 미리보기 링크 등의 기존 차이는 유지한다.
- **실제 iOS:** Kostolany iPhone15/iOS27.2,393×852pt,밝은 테마/세로/키보드 닫힘에서 X의48×48pt 영역이y18→77pt로 이동했다. 모달 안전 여백은top59/bottom34pt이며 X가 상태 표시줄 아래에 있다. `/tmp/kostolany-share-safe-area-20261201.png`(1179×2556,원본 캡처)에서 헤더·카드·하단 배경과 밝은 상태 표시를 확인했다. 등록된 X 콜백→기사/선택 메뉴 복귀→Share 콜백 재진입 후 같은 공유 대상·선택 문자열·문서 JSON 보존을 확인했다. 닫힌 화면 `/tmp/kostolany-share-closed-20261201.png`에서는 상태 표시가 원래 어두운 글자로 복귀했다. 이는 실제 화면과 콜백 확인이며 물리적인 X 터치 성공은 사용자 재확인 대기다.
- **검증·보존:** `npm run typecheck`, 수정 파일 ESLint와 ShareSheet/SharingNavigation/PassageReader의 iOS·Android **6 suites/76 tests** 통과. 기존 공유 취소/실패/재시도·계정/대상 변경·닫기/부모 복귀 검사를 사용했고 스타일 수치만 복제하는 테스트는 추가하지 않았다. 자기 검토·diff 공백 검사 완료. Android native,VoiceOver/TalkBack,큰 글자/가로는 이번 미검증이다. 코드 Fast Refresh로 반영하고 앱/Metro를 유지했다. 사용자 첨부 `image.png`와 기존 진행 기록을 보존했으며 임시 진단 전역은 제거했다. 외부 전송·추가 커밋/push는 없다. 공유 화면을 다시 열어 둔 상태에서 X 닫기만 안내한다.

<a id="ios-quoted-response-accepted-20261201"></a>

**2026-12-01 최신 — 14번 사용자 확인 통과·다음15번:** 사용자가 직전 안내한 Respond 무입력 취소·상단 X 닫기·기사 말풍선 재진입·기존 댓글/인용문 보존·빈 댓글 미생성·하단 흰 배경·재진입 시 중복/소실 없음에 “ㅇㅇ 전ㅂ누 맞음”이라고 확인했다. 앞선 인용 응답 게시 결과와 합쳐14번을 사용자 확인 통과로 기록하며 같은 조작을 반복 요청하지 않는다. 다음은15번으로, Home의 Kris Gage 기사 `How to *really* know you’re in love`에서 본문 첫 문장을 선택→Share→선택 문장/기사 제목이 맞는 카드 확인→×로 닫기→다시 Share/Share via...→iOS 공유창 취소→앱 공유 화면 ×→기사 복귀를 안내한다. Share via...가 보이지 않으면 카드 아래 가로 버튼 목록을 옆으로 밀어 찾는다. 실제 외부 전송은 검사에 포함하지 않는다.

남은 정규 순서는15~34번20개이며15번 결과는 대기다. 앞선 입력 검사의 미보고 세부 동작·편집기 Bold/부제 기준선·Close 경고는 별도 잔여로 유지한다. 이번에는 진행 문서만 갱신하고 앱 코드/데이터/실행 상태 변경·테스트 재실행·추가 커밋/push는 하지 않는다. 직전 수정 커밋은 `972bff6`이다.

<a id="ios-reading-selection-accepted-20261201"></a>

**2026-12-01 최신 — 하이라이트 글자 위치 사용자 확인·커밋 요청:** 같은 문장을 길게 선택→Remove highlight→다시 선택/Highlight→바깥 터치로 해제하는 재검사 안내에 사용자가 “오 동작한다”라고 확인했다. 이번 읽기/선택 위치 수정은 사용자 확인 통과로 기록하며 해당 조작을 반복 요청하지 않는다. 아래 수정 당시의 사용자 확인 대기 표현은 이 결과로 갱신한다. 사용자 요청에 따라 수정 코드/테스트5파일과 진행 문서2파일을 로컬 커밋한다. 실행 코드는 직전 타입·lint·8 suites/64 tests 통과 이후 바뀌지 않아 재실행하지 않고 diff·문서 연결·staged 범위를 확인한다.

- **다음 사용자 확인:**14번 인용 응답의 남은 취소·닫기·재진입이다. 현재 발행 글에서 `사진 위 문장입니다.` 선택→Respond→입력/전송 없이 X로 닫기, 기사 말풍선으로 재진입해 기존 `Ffff` 등 응답과 인용문 보존/새 응답 미생성 확인, 상단 X로 닫고 다시 열기를 안내한다. 하단 홈 영역까지 흰 배경인지 함께 확인한다. 이미 게시한 응답을 또 만들도록 요구하지 않는다.
- **남은 수:** 앞으로 새로 진행할 번호는15~34의20개이며14번 마무리1개를 합쳐 순서상21개다. 이는 전체 미완료가 정확히21개라는 뜻은 아니다. 앞선1~3번의 명시적으로 보고되지 않은 세부 조작,3~4번과 관련된 편집기 Bold/부제 기준선,10번 Close 경고는 별도로 남긴다. 확인한 조작을 처음부터 반복하지 않고 마지막에 미확인/결함만 정리한다.14번 통과 후15번 공유 카드·iOS 공유창 취소로 이어간다.

<a id="ios-reading-selection-position-20261201"></a>

**2026-12-01 후속 — iOS 읽기/선택 전환의 글자 이동 수정:** 사용자가 Android와 달리 iOS에서 하이라이트를 할 때 글자가 조금 움직인다고 보고했고 수정 작업을 요청했다. 앞선 화면 정렬·안전 영역 변경은 `5ed7dab`에 커밋됐다. 이번 변경은 그 이후의 별도 수정이며 사용자 재확인 전이다.

- **재현·원인:** 같은 iPhone15/iOS27.2에서 `사진 위 문장입니다.`의 저장된 하이라이트 표시만 켜고 끄면 글자 위치가 같았다. 일반 읽기의 Text를 선택용 TextInput으로 교체할 때 글자 상단이821px에서838px로17px(약5.67pt) 내려갔다. 문단 높이는30pt였다. RN0.86.3의 Text 레이아웃은 기준선 보정을 적용하지만 UITextView의 속성에는 해당 보정이 없었으며, LLDB 읽기 조회에서 Georgia18pt·paragraph lineHeight30·inset0·contentOffset0을 확인한 뒤 즉시 detach했다. 원본 `Highlighting a phrase`의 선택→강조 흐름과 현재 구현의 자체 메뉴 차이는 유지한다.
- **구현:** 활성 iOS 읽기도 기존 Android와 같은 NativePassageText를 계속 사용한다. 읽기→범위 선택→저장/해제에서 텍스트 뷰를 교체하지 않으며 글꼴별 고정 이동량을 추가하지 않는다. 기존 UITextView의 기준선으로 읽기 표시도 통일한다. OS가 실제 터치 범위를 선택하도록 iOS의 readOnly/자동 포커스를 제거하고, 화면 키보드 차단·숨긴 커서·기존 원문 변조 복구와 늦은 선택 이벤트 차단을 유지한다. 짧은 탭은 기존 커서 기반 링크/하이라이트 조작으로 연결한다. 발행 글이나 편집기의 저장 데이터·native 라이브러리는 변경하지 않는다.
- **실제 iOS 확인:** Fast Refresh 후 읽기/선택/선택 해제 세 상태에서 같은 문장의 글자 상하 좌표가 모두838~884px였다. `/tmp/kostolany-stable-reading-20261201.png`, `...-selected-20261201.png`, `...-dismissed-20261201.png`는1179×2556 원본 PNG, 밝은 테마/세로/키보드 닫힘 조건이다. 손잡이를 제외한 같은 영역의 어두운 글자 픽셀로 비교했다. 선택→해제에서 native tag10942와 public instance가 같고 문서·하이라이트 JSON이 작업 시작 전과 같았다. 실제 native 입력에 focus와 기존 선택 콜백을 전달했으며 물리적인 길게 누르기/손잡이 드래그 검증으로 확대하지 않는다.
- **자동 검증·남은 확인:** 타입·수정5개 파일 ESLint와 NativePassageText/PassageReader/HighlightsNavigation/PublishedReadingNavigation의 iOS·Android **8 suites/64 tests** 통과. 실제 OS 선택 이벤트 경로로 테스트 진입을 통일하고 기존 저장/취소 사례에 읽기 뷰 유지 검사를 보강했다. 원문 입력 변조·이모지 범위·복사 실패/취소·하이라이트 저장/제거·인용 응답 재시도·링크/서식 보존 검사를 유지했다. 자기 검토·diff 공백 검사 완료. Android native 재실행, VoiceOver/TalkBack, 큰 글자·여러 줄의 실제 드래그는 이번 미검증이다. 앱/Metro 재시작 없이 기존 본문/사진/응답/초안을 보존하고 임시 진단 전역을 정리했다. 사용자에게 같은 문장 선택→Remove highlight→다시 선택/Highlight의 위치 유지 확인만 요청한다. 기존 편집기 Bold/부제 기준선 문제와14번 전체 판정은 별도로 남긴다.

<a id="ios-responses-bottom-background-20261201"></a>

**2026-12-01 후속 — 응답창 하단 배경 연결:** 사용자가 X 위치 수정 후 홈 영역에 남은 회색 띠를 흰색으로 이어 달라고 요청했고 Android에도 같은 현상이 있다고 보고했다. 외부 SafeAreaView의 bottom 처리를 제거하고 배경색이 있는 내부 시트를 bottom 전용 SafeAreaView로 변경했다. 입력창의 안전 여백은 시트 내부에 두므로 흰 배경은 화면 끝까지 채워진다. 양 플랫폼 공통 코드이며 응답/인용 상태나 전송 로직은 바꾸지 않았다.

- 보관된 Medium iOS 구절 응답 원본 `sc_fcdcd471caeb41b8bfa89273d8e29a8d`도 입력창 아래 홈 영역까지 흰색이다. 같은 iPhone15/iOS27.2에서 시트 y69/height783pt가 화면 끝852pt까지 이어지고 X y73/48×48pt를 유지함을 확인했다. `/tmp/kostolany-responses-bottom-filled-20261201.png`는1179×2556, 밝은 테마/세로/키보드 닫힘의 실제 원본 캡처다.
- 실제 입력창 focus/blur와 `Ffff`/인용문 보존을 확인했다. 이번 focus에서는 화면 키보드가 나타나지 않아 키보드가 열린 레이아웃을 재검증한 것으로 기록하지 않는다. 이름에 keyboard가 포함된 `/tmp/kostolany-responses-bottom-keyboard-20261201.png` 역시 입력 포커스만 있는 화면이다. Android native 실행·VoiceOver/TalkBack은 미실행이다.
- 타입·수정 파일 ESLint와 기존 ResponsesPanel/ResponsesNavigation/PolicyNavigation의 iOS·Android **6 suites/52 tests** 통과, 자기 검토 및 diff 공백 검사 완료. 앱/Metro를 재시작하지 않았고 사용자 데이터·기존 변경을 보존했다.14번 전체 사용자 확인은 대기 상태를 유지한다.

<a id="ios-responses-safe-area-20261201"></a>

**2026-12-01 최신 — 14번 인용 응답 진행 중·iOS 응답창 X 위치 수정:** 사용자가 `iOS picture test`에서 `사진 위 문장입니다.`를 인용해 `Ffff`를 게시한 화면을 제공했으나 상단 X가 상태 표시줄과 겹쳐 누를 수 없다고 보고했다. 게시 결과는 확인됐으며 취소/실제 X 터치/재진입의 사용자 확인 전까지14번 전체를 통과로 올리지 않는다.

- **원인·수정:** `ResponsesPanel`의 별도 native Modal 안에 SafeAreaProvider가 없어 SafeAreaView의 상하 안전 영역이 적용되지 않았다. 해당 모달 내부에 공급부를 추가했다. 보관 원본 `Home/Story detail/Responding to a phrase`의 헤더 위치와 대조했으며 공통 모달이나 응답 저장 로직은 변경하지 않는다.
- **실행 확인:** 같은 iPhone15/iOS27.2 실행 앱에 Fast Refresh로 반영했다. native X 영역은 x4/y14에서 x4/y73pt로 이동했고48×48pt를 유지했다. 키보드 열린 상태에서 전송 버튼은 x337/y약468/48×48pt로 키보드 위에 보였다. 실제 입력창을 focus/blur한 뒤 빈 입력임을 확인하고 X의 기존 onPress를 호출해 패널 해제/기사 복귀, 해당 기사의 말풍선 버튼 콜백으로 재진입을 확인했다. 게시된 ResponseCard 데이터의 수정 전후 JSON이 같고 인용문·`Ffff` 응답1개가 그대로였다. 앱 재시작·새 응답 게시·초안/본문 수정은 하지 않았다.
- **근거·한계:** `/tmp/kostolany-responses-safe-area-before-20261201.png`, `...-after-20261201.png`, `/tmp/kostolany-responses-reopened-20261201.png`는1179×2556 원본 PNG, 밝은 테마/세로 조건이다. after는 키보드 열림, 재진입은 키보드 닫힘이다. macOS 자동화 권한 제한으로 실제 마우스 클릭은 수행하지 못해 콜백 검증과 구분한다. 타입·수정 파일 ESLint·ResponsesPanel/ResponsesNavigation/PolicyNavigation의 iOS·Android **6 suites/52 tests** 통과. 자기 검토로 변경을 확인했다. Android native 재실행·VoiceOver는 이번 미실행이다. 임시 측정 전역을 정리하고 같은 응답창을 열어 두며, 다음은 사용자가 X→기사 말풍선→기존 응답 유지 확인이다. 기존 경고·기준선 등 미해결 항목은 유지한다.

<a id="ios-passage-highlight-accepted-20261201"></a>

**2026-12-01 최신 — 13번 하이라이트 사용자 확인 통과·다음14번:** 선택 창의 안전 영역 보완 뒤 사용자가 사진 포함 범위에서 Done이 비활성화되는 동작과 사진 위치 기호의 의미를 질문했다. 사진을 포함하거나 사진 경계를 넘는 읽기 선택은 양 플랫폼의 현재 미지원이며, 별도 평문 선택 창의 사진 기호는 현재 구현의 한계로 Medium 원본의 필수 동작이 아님을 설명했다. 사용자는 “일단 동작은 하니까”라고 확인하고 다음 검사를 요청했다. 안내한13번 사진 아래 두 문장 강조 생성→제거→재생성은 사용자 확인 통과로 기록하고 반복하지 않는다. 사진 경계 선택·실제 사진을 보여 주는 연속 읽기 선택 UI의 구현 완료로 확대하지 않는다. 실행 코드는 추가 변경하지 않고 다음14번은 `iOS picture test`의 `사진 위 문장입니다.` 인용 Respond 취소→`iOS 응답 검사 01` 게시→닫기/재진입 확인이다.

<a id="ios-passage-picker-safe-area-20261201"></a>

**2026-12-01 최신 — 13번 선택 모달 헤더 겹침·X 접근 문제 보완:** 사용자가 `Select across paragraphs`에서 연 선택 창의 제목/X가 시간·노치와 겹치며 X를 누를 수 없다고 보고했다. Android는 정상이라는 기존 보고를 유지한다.13번 강조 생성/제거/재생성은 아직 사용자 확인 대기다.

- **원인·구현:** `NativePassagePicker`의 별도 native Modal 안에 SafeAreaView만 있고 모달 자체의 SafeAreaProvider가 없었다. 앞서 로그인/온보딩에 적용한 것처럼 해당 모달 안에 공급부를 추가해 상하 안전 영역을 측정한다. 전역 모달/상태 표시줄을 바꾸거나 임의 상단 여백을 하드코딩하지 않는다. 이 평문 선택 창은 기존 자체 보완 UI이며, 보관된 F25 본문 위 선택 메뉴와 동일한 원본 화면으로 판정하지 않는다.
- **사진 위치 표시:** iOS 평문 입력에서 사진 내부 대체 문자 U+FFFC가 `OBJ`로 보였다. 표시 문자열에서만 같은 UTF-16 한 자리인 `▧`로 바꾸고 사진 위치·사진 경계 선택 제한을 안내한다. 원래 SelectionDocument/text/version과 사진 앞뒤 문장의 start/end를 유지하며 확정 범위는 기존 `passageAt`으로 원문에서 읽는다. Android 표시 문자열과 양 플랫폼 사진 경계를 가로지르는 선택 거절은 유지한다.
- **실제 iOS 확인:** 같은 iPhone15/iOS27.2 앱에 Fast Refresh로 반영했다. native 측정에서 X 영역은 x0/y59/48×48pt, Done 영역은 x0/y770/393×48pt로 상태 표시줄과 홈 영역 밖에 위치했다. `/tmp/kostolany-passage-picker-after-20261201.png`는 밝은 테마/세로/키보드 닫힘의1179×2556 원본 PNG로, 헤더와 사진 기호·안내를 확인했다. inspector에서 실제 X 버튼의 기존 onPress를 호출해 모달 해제·활성 읽기 화면 복귀를 확인한 뒤 기존 선택 버튼으로 재진입했다. 문서 전체 text가 이전과 같았다. macOS의 System Events 자동화 권한이 허용되지 않아 실제 마우스 좌표 클릭은 수행하지 못했으며, 콜백 검증을 실제 터치 검증으로 확대하지 않는다.
- **검증·보존:** 타입·수정 두 파일 ESLint·NativePassagePicker/PassageReader의 iOS·Android **4 suites/44 tests** 통과. 추가3개 시나리오는 사진 기호 표시 뒤 이모지/사진 다음 두 문단의 원문 좌표, 사진 경계를 넘는 선택 거절 후 텍스트 범위 재선택, 범위 선택 뒤 X 취소 시 확정하지 않음을 검증한다. 자기 검토로 변경을 확인했다. 임시 측정 전역/연결을 정리했고 앱 재시작·발행 글/초안/하이라이트 저장 변경 없이 선택 창을 다시 열어 둔다. Android native 재실행·VoiceOver는 이번 미실행이다.

<a id="ios-passage-menu-alignment-20261201"></a>

**2026-12-01 최신 — 12번 선택·복사 사용자 확인 통과·Highlight 정렬 수정:** 사용자가 읽기 문장의 선택/손잡이·Copy/새 시험 초안에 붙여넣기·다른 문장 선택/바깥 터치 해제는 모두 동작하고 `Highlight`만 다른 메뉴 글자보다 위에 있다고 보고했다.12번 기능은 통과로 기록하고 메뉴 표시 결함을 별도로 수정했다. 다음은13번 여러 문단 Highlight 생성→제거→재생성이다.

- **원본·원인:** `medium/flows/Home/Story detail/Highlighting a phrase/ANALYSIS.md`와 `screens/02_sc_a8112b7354bb44908f9359e95ba3c288.png`에서 Highlight/Respond/Share가 같은 높이에 있는 배치를 확인했다. 자체 Copy가 추가된 현재 메뉴는 각 버튼 폭을20%로 고정한다. iPhone15/iOS27.2 실제 native 측정에서 Highlight의 글자 영역만 높이36pt/y343pt, 다른 항목은18pt/y352pt였다. 화면에는 한 줄이지만 좁은 폭에서 두 줄 높이를 예약해9pt 위로 올라간 상태다.
- **수정·시각 검증:** `PassageMenu`의 고정20% 폭을 글자 길이에 따른 기본 폭과 flexGrow/flexShrink로 바꿨다. 최소48×48 터치 영역과 행 줄바꿈을 유지하고 각 버튼 최대 폭을 메뉴 안으로 제한했다. 변경 뒤 다섯 글자 영역 모두 높이18pt/y352pt로 일치했다. 같은 실행 앱에 Fast Refresh로 반영했으며 실제 캡처는 `/tmp/kostolany-highlight-menu-before-20261201.png`, `/tmp/kostolany-highlight-menu-after-20261201.png`다. 원본 PNG 그대로1179×2556, 세로/밝은 테마/키보드 닫힘 조건이다. 원본의 Copy 부재 등 기존 차이는 유지하며 픽셀 전수 동일성을 뜻하지 않는다.
- **큰 글자·한계:** 시뮬레이터의 원래 content_size=`large`를 읽고 `accessibility-large`로 잠시 변경했다. 이미 열린 메뉴/기사 일부는 글자만 커지고 이전 레이아웃에 잘리는 현상이 관찰됐다(`/tmp/kostolany-highlight-menu-large-20261201.png`). 메뉴를 닫고 다시 열면 다섯 항목이 두 행에 잘림 없이 표시됐다(`/tmp/kostolany-highlight-menu-large-reopen-20261201.png`). 실행 중 시스템 글자 크기 변경 직후의 기존 화면 재배치 문제는 미해결로 남기고33번 화면 조건 검사에 연결한다. 원래 `large`로 복원하고 선택을 해제했다. Android 실제 기기·VoiceOver는 이번에 새로 확인하지 않았다.
- **검증·보존:** 타입 검사, 수정 파일 ESLint, PassageReader/NativePassageText의 iOS·Android **4 suites/50 tests** 통과. 새 스타일을 그대로 비교하는 테스트는 추가하지 않고 실제 화면과 기존 복사/저장/실패·선택 수명 검사를 사용했다. 자기 검토로 수정 범위를 확인했다. 사용자 Drafts 위에 같은 발행 글을 열고 기존 선택 콜백으로 메뉴를 표시했다. 본문·초안·하이라이트 저장은 변경하지 않았고 앱 재시작도 하지 않았다. 임시 native 측정 전역과 inspector 연결을 정리했으며 다음 검사를 위해 발행 글 읽기 화면을 열어 둔다.

<a id="ios-publish-topics-alignment-20261201"></a>

**2026-12-01 최신 — 11번 발행 검사 사용자 확인 통과·iOS 토픽 검색 위치 보완:** 사용자가 발행 검사 묶음의1~6번(미리보기, 토픽 취소/저장, Publication 취소, Unlisted 복원, 모의 발행과 같은 글 열기)이 모두 동작한다고 확인했다. 이를 기존 일괄 검사11번 통과로 기록하며 프로젝트1~6단계 또는 전체34개 통과로 확대하지 않는다. 사용자 글 제목은 `iOS picture test`다. 다음 기능 검사는12번 읽기 문장 선택·Copy다.

- **Drafts 여백 판정:** 사용자 iOS 캡처와 Android에서도 같다는 보고를 보관본 `medium/flows/Home/Publishing a story/Drafts/screens/03_sc_c020fbe7604a43569b5bf77da2725119.png` 및 ANALYSIS와 대조했다. 원본에도 시트 상단부터 Close/Drafts 헤더까지 큰 빈 공간이 있다. 현재 `DraftsScreen`의 헤더 `paddingTop:52`가 이 배치를 따르므로 이번에는 유지한다. 원본 전수 픽셀 일치나 새 Android 실행 검증을 뜻하지 않는다.
- **검색창 수정:** 보관본 `Adding topics/screens/02_sc_a51d0e5d058b47809e1c299e1c28ff0e.png`에서는 안내 문구와 선택 개수가 검색창 중앙에 놓인다. 현재 iOS에서 `Search a topic...`가 아래로 처지는 표시를 재현했다. `PublishTopics`의 iOS TextInput에 상하 padding16을 명시했다. 최소 터치 높이48과 기본 글자 크기14를 유지하고 고정 높이·font scaling 제한을 추가하지 않는다. Android 스타일과 선택/저장 로직은 그대로다.
- **실행 확인:** 같은 Kostolany iPhone15/iOS27.2 개발 앱에 Fast Refresh로 반영했다. 읽던 발행 글 위에 내용 없는 편집기를 열고 inspector에서 기존 화면 콜백으로 토픽 화면에 진입해 안내 문구→임시 검색어 `Music`→지우기 후 안내 문구 복귀를 확인했다. 실제 iOS 렌더 캡처는 `/tmp/kostolany-topics-field-before-20261201.png`, `/tmp/kostolany-topics-field-after-20261201.png`, `/tmp/kostolany-topics-query-after-20261201.png`이며 원본 PNG 그대로1179×2556, 세로/밝은 화면/키보드 닫힘 조건이다. 키보드 타이핑·큰 글자·VoiceOver와 Android 기기 실행을 새로 확인한 것은 아니다. 입력은 기존 onChangeText 콜백을 호출했으며 터치 자동화 검증으로 기록하지 않는다.
- **검증·보존:** `npm run typecheck`, 수정 파일 ESLint, `PublishingNavigation.test.tsx`의 iOS/Android **2 suites/4 tests** 통과. 자기 검토로 수정 범위와 관련 동작을 확인했다. 임시 검색/선택은 취소하고 내용 없는 편집기의 dirty=false를 확인한 뒤 닫았다. 같은 storyId의 읽기 화면이 활성화됐음을 확인하고 임시 진단 전역을 제거했다. 앱 재시작·사용자 글 수정·재발행·의존성/ENV 변경은 없다. 기존 Close 애니메이션 경고와 Bold/부제 기준선 문제는 이번 수정의 해결 대상에 포함하지 않는다.

<a id="ios-draft-reopen-warning-20261201"></a>

**2026-12-01 최신 — 10번 초안 저장·재개 사용자 확인 통과 / Close 경고 미해결:** 사용자가 Saved→Close→Profile/Stories/Drafts→같은 초안 재개, 제목·사진·문장 유지, `재개 후에도 입력됩니다.` 추가 후 다시 저장/재개의 정상 동작을 확인했다. 마지막 Close 때 `Open debugger to view warnings.`가 표시됐으나 이후 조작도 정상이라고 보고했다. 기능10번은 사용자 확인 통과로 기록하며 경고의 해결 판정과 분리한다. 다음 기능 검사는11번 발행 옵션·모의 발행이다.

- **경고 근거:** 실행 중인 iPhone15·iOS27.2 앱을 Reload하지 않고 inspector console 기록을 읽었다. 전체 메시지는 `Sending onAnimatedValueUpdate with no listeners registered.`이며09:43:31.349~.355 KST에 같은 native 애니메이션 경고9회, 해당 console 기록에 error0이었다. LogBox에는 실제 원문 대신 안내 배너1개가 표시됐다. 기존11월28일/30일의 애니메이션 경고와 같은 문구이며, 직전 복원 진단 코드의 Promise 오류와 다르다.
- **확인과 한계:** 설치된 RN의 `RCTNativeAnimatedTurboModule.animatedNode:didUpdateValue:`가 이벤트를 보내고 `RCTEventEmitter`가 관찰자 부재 등의 조건에서 해당 경고를 출력한다. `AnimatedValue`의 listener 제거와 native 노드 관찰 중지는 서로 다른 호출/큐를 사용한다. 사용자 보고의 Close 경로는 `navigation.goBack()`이며 필요한 경우 `session.flush()` 이후 이동한다. 현재 console stack은 native 로그 전달 경로만 담아 어떤 화면의 Animated.Value/구독 해제 순서가 이번9회를 일으켰는지까지 특정하지 못했다. [React Navigation의 유사 iOS 뒤로 이동 보고](https://github.com/react-navigation/react-navigation/issues/12209)는 참고 근거이며 버전/재현이 달라 이번 앱의 원인 확정이나 수정 검증으로 사용하지 않는다.
- **처리 범위:** 제품 코드·애니메이션 설정·전역 경고 필터를 변경하지 않았고 사용자 화면 이동·초안 편집·Reload·앱 재시작도 하지 않았다. 임시 console/LogBox 관찰 연결은 정리했다. 원인 수정 및 재발 방지는 미완료로 유지하며, 자동 검사 통과나 새 native 실행 재현으로 기록하지 않는다. 이번에는 기존 결과/계획 문서만 갱신한다.

<a id="ios-photo-insertion-accepted-20261201"></a>

**후속 — 9번 사진 경계 선택 사용자 확인 통과:** 사용자가 앞 문장·사진·뒤 문장의 연속 선택→Cut→Undo→Redo→Undo→`Finish photo selection` 후 사진 선택까지 안내한 동작이 모두 정상이라고 확인했다. 선택 모드 진입 시 사진이 위 문장에 가까워지는 현상도 Android와 동일하다고 보고했다. 코드 확인 결과 일반 모드의 사진 wrapper에는 위48/아래24 여백이 있고, 연속 선택 모드는 동일 문서를 단일 RichBody로 표시하며 해당 wrapper 여백을 사용하지 않는다. 모드 전환 버튼 자체에 본문 Enter 삭제 명령은 없으나 실제 입력 이벤트 전후 줄바꿈을 새로 측정한 것은 아니다. 이 설명 뒤 사용자가 현 동작을 수용했으므로9번은 통과로 기록하고 모드별 간격을 수정하지 않는다. Medium 원본과 동일한 기능/표시로 확대하지 않는다. 다음은10번 Saved→Close→Profile/Stories/Drafts→같은 초안 재개와 추가 입력 보존 확인이다. 실행 코드·앱 상태 변경 없이 문서만 갱신한다.

**후속 — 8번 사진 삭제·복원 사용자 확인 통과:** 사진 선택 시 녹색 테두리/× 확인→×로 사진만 삭제→Undo로 같은 위치에 복원하고 위아래 문장·기존 간격 보존을 안내했으며 사용자가 “동작해”라고 확인했다. 해당8번은 통과로 기록하고 반복하지 않는다. 다음은9번 `Select across photos`에서 두 문장과 사진을 함께 선택해 Cut→Undo→Redo→Undo 후 `Finish photo selection`으로 종료하는 검사다. 코드 변경·자동 검사 재실행·커밋은 없고 결과 문서만 갱신한다.

**2026-12-01 최신 — 7번 사진 선택·삽입 사용자 확인 통과:** `iOS 사진 검사` 초안에서 사진 선택 취소·기기 사진 선택·Unsplash `sunset` 삽입을 안내한 뒤 사용자가 “동작은 해”라고 확인했다. 이어 두 문장 사이 빈 줄에 사진을 넣었을 때 위쪽 간격이 남는 동작을 질문했으나, 직접 Android도 동일함을 확인하고 “통과해줘. 고칠 필요 없어”라고 결정했다. 안내한7번은 사용자 확인 통과로 기록하며 해당 사진 삽입 간격은 현 동작을 수용하고 수정 대상으로 남기지 않는다. 개별 OS 권한 거절/재허용 결과까지 새로 검증한 것은 아니다. 실행 코드·디자인 변경과 자동 검사 재실행 없이 결과 문서만 갱신한다. 다음은8번 사진 선택 테두리/×→삭제→Undo이며9번 사진 경계 선택과10번 초안 재개는 아직 대기다.

<a id="ios-diagnostic-promise-20261130"></a>

**2026-11-30 후속 — 커서 높이 사용자 확인·임시 진단 오류 정리:** 사용자가 커서 높이 수정 후 “동작은 한다”고 확인했다. 이어 보고한 하단 메시지는 `Uncaught (in promise, id: 0): "Error: Unexpected null or undefined value"`였다. 현재 LogBox에는 해당 오류1건만 있었다. inspector의 console 기록에서 원래 `Error.cause.stack`을 읽어 `nullthrows → requestHTML → getHTML → 임시 평가식의 async 함수(:1:1432)` 경로를 확인했다. 발생 시각은23:13:42 KST이며, 직전 복원 확인용 임시 코드가 해제된 native ref를 가진 입력 인스턴스에 `getHTML()`을 호출하고 rejection을 처리하지 않은 경로다. 앱의 유일한 `getHTML()` 호출인 `RichBody`에는 실패 처리가 있으며, 이번 오류의 호출자는 해당 제품 코드가 아니다.

- **조치·확인:** 이전 `__caret*` 진단 전역이 남아 있지 않음을 확인했다. 현재 마운트된 입력 인스턴스를 새로 읽어 실패 처리를 붙인 `getHTML()` 요청이 정상 응답함을 확인했고, 요청 전후 전체 EditorValue가 동일했다. 해당 메시지의 LogBox 항목1개만 dismiss했으며 전체 경고 숨김 설정은 추가하지 않았다. 이번 읽기용 임시 전역과 구독·디버거 연결도 정리했다. 앱 Reload/재시작·초안 변경 없이 사용자 시뮬레이터와 Metro를 유지한다.
- **범위:** 이번에는 제품 코드·의존성 변경 없이 기존 결과/계획 문서만 갱신한다. 자동 검사를 반복 실행하지 않으며 커서 높이의 사용자 확인을 기존 Bold·부제 기준선 문제나 전체34개 완료로 확대하지 않는다. 과거 애니메이션 listener 경고의 원인 미확정 기록도 유지한다.
- **커밋·다음 검사:** 후속 사용자 요청으로 커서 높이 패치·설치 설정·검증/사용자 확인 기록을 로컬 커밋한다. 다음 묶음은 기존7~10번의 사진 선택/취소→삽입/삭제 복구→사진 경계 선택→초안 저장/재개다. 발행11번은 이 묶음 뒤에 진행한다. 기존1~3번의 미보고 세부 조작과 Bold·부제 기준선 보완은 남겨두며 확인된 멘션·Undo/Redo·커서 높이 검사를 반복 요청하지 않는다.

<a id="ios-line-height-patch-20261130"></a>

**2026-11-30 최신 — iOS 빈 줄/문장 사이 커서 높이 수정·설치 완료:** 라이브러리 iOS 내부 보완이 필요하다는 설명 뒤 사용자가 “해결해봐바”라고 요청해 해당 결함의 패치·재빌드·적용을 진행했다. 아래의 제품 미수정 판정은 조사 당시 이력이다. 이번 수정은 기본 줄 높이 소실에 한정하며 기존 부분 Bold·부제 기준선1.4537pt 문제나 전체34개를 해결/완료로 올리지 않는다.

- **구현:** `InputAttributesManager.mm`에서 `textLists`를 복원할 때 기본 `NSParagraphStyle`의 mutable copy를 사용한다. 최소 줄 높이를 포함한 기본 속성을 보존하고, 이전 인용/목록의 들여쓰기는 그대로 복사하지 않아 활성 문단 스타일에서 다시 계산한다. 숫자30을 native에 하드코딩하거나 입력마다 HTML을 재주입하지 않는다. `FE/patches/react-native-enriched-html+1.2.0.patch`와 개발 도구 `patch-package@8.0.1`, 실패 시 중단하는 postinstall로 설치 후에도 유지한다. 라이브러리 버전·Android 구현·앱 TypeScript 편집 로직은 유지한다.
- **빌드·자동 검사:** `npm run typecheck`, `npm run lint`, RichBody/nativeEditorHtml의 iOS·Android **4 suites/66 tests** 통과. `npm run postinstall` 재적용과 적용된 패치의 `git apply --reverse --check`도 통과했다. Xcode27.2·iOS27.2에서 `xcodebuild -workspace FE/ios/Kostolany.xcworkspace -scheme Kostolany -configuration Debug -sdk iphonesimulator -destination 'platform=iOS Simulator,id=6B92F3CD-DA64-4D34-9B9B-5C2D1E96DAA0' -jobs 2 ONLY_ACTIVE_ARCH=YES CODE_SIGNING_ALLOWED=NO build` 성공. 수정한 InputAttributesManager의 arm64 컴파일을 로그에서 확인했다. 외부 Expo/RN 모듈과 빌드 스크립트 경고가 있으며 경고0으로 기록하지 않는다.
- **실제 native 측정:** 새 binary를 같은 사용자 시뮬레이터에 설치·실행(PID67495)하고 동일 native 클래스의 화면 밖 시험 객체에서14개 관찰값을 수집했다. 문장 끝 Enter1과 Enter2→Backspace1은 동일 문자열/선택에서 커서31.6667pt·본문 전체60pt, 문장 사이 두 경로는 커서31.6667pt·본문 전체90pt로 일치했다. 글자 사이/줄 경계/빈 줄의5개 위치에서도 커서31.6667pt였다. 인용/불릿/번호 목록/제목/일반 복귀의 최소 높이는 모두30pt, 인용 들여쓰기10pt·목록28pt·일반0pt를 유지했다. 제목의 더 큰 글꼴은 커서36pt로 유지돼 모든 서식의 커서를 고정 높이로 강제하지 않았다. 시험은 native delegate·삽입/삭제·선택 경로 호출이며 사용자 OS 키보드 직접 조작 재확인과 구분한다. 실제 Android 재실행·큰 시스템 글자·IME 전체 재검증은 미실행이다.
- **설치와 초안 보존:** 네이티브 패치 적용을 위해 앱 재실행이 필요함을 안내한 뒤 모의 로그인·초안1개·Undo100단계와 현재값을 백업했다. 초기 관찰(version367)은 본문84자였으나 재시작 직전 백업(version398)은 같은 제목 `Ios 테스트 한글😀`·빈 본문·선택0이었다. 조사 중 입력 이력이 달라져 최신 백업을 기준으로 복원했으며, 초기 사본도 별도로 남겼다. 공개 session/source 명령으로 같은 사용자·draft ID·발행 옵션을 복구하고 이력100단계를 순회해 제목/본문/서식/선택/typing 차이0을 확인했다. 이 과정에서 단조 증가하는 문서 버전은 달라졌고 React/native 입력 화면도 최종 빈 본문과 일치했다. 중간의 빈 화면을 복원 불일치로 의심해 재대조했지만 최신 백업 자체가 빈 본문이었음을 확인했다. 앱 재실행 영속 저장 기능을 구현한 것은 아니다.
- **정리·한계:** 추가 시뮬레이터 없이 검사했고 시험 native 객체·디버거를 정리한다. 앱과 Metro는 유지하며 제품 코드에 진단 훅을 추가하지 않는다. OS 임시 폴더 `kostolany-caret-fix-8wfdea_x`에 빌드 로그·14개 native 측정값·캡처·최신 세션 백업·초기 관찰 사본을 두었다. 최종 사용자 확인은 문장 끝/문장 사이에서 같은 Enter·Backspace 비교다. 커밋/push·7단계 작업은 하지 않는다.

<a id="ios-empty-line-height-20261130"></a>

**후속 사용자 보고·Android 설정 대조:** 사용자는 문장 사이에서도 커서 크기가 달라진다고 추가 보고했다. 해당 위치의 정확한 재현·측정은 아직 별도 대기다. 현재 `RichBody`는 양 플랫폼 공통으로 본문 `fontSize:18`, `lineHeight:30`, `allowFontScaling`을 사용한다. 설치된 Android 구현은 시스템 글자 확대를 반영한30sp를 `EnrichedLineHeightSpan`으로 전체 텍스트에 적용하고 실제 글꼴 높이가 더 크면 축소하지 않는다. 커서 높이 자체는 앱/라이브러리에서 숫자로 고정하지 않고 `AppCompatEditText`의 기본 렌더링을 사용한다. 이번에는 Android를 실행하지 않았으므로 실제 커서 높이 측정값이나 동일 입력 순서의 정상 판정으로 기록하지 않는다.

**2026-11-30 최신 — 6번 Undo/Redo 확인·Enter/Backspace 빈 줄 높이 결함 재현:** 직전 안내한 글자 `X`와 `되돌리기 검사`의 Bold Undo/Redo에 대해 사용자가 “전부 다 동작하기는 해”라고 확인했다. 해당 검사 통과를 수용하고 반복 요청하지 않는다. 새 보고인 문장 끝 Enter 한 번과 Enter 두 번→Backspace 한 번의 높이 차이는 아래처럼 재현했다. 전체34개 완료나 이전 Bold·부제 기준선 문제의 해결로 확대하지 않는다.

- **실행:** 추가 시뮬레이터 없이 현재 iPhone15·iOS27.2의 앱 PID85614에 디버거를 연결했다. 사용자 입력 객체는 읽기만 하고, 화면에 붙이지 않은 별도 `EnrichedTextInputView`에 같은 config/default typing attributes와 폭357pt를 적용했다. `오늘은 사과를 먹었습니다.`에서 native 입력 전 delegate·문자 삽입/삭제·변경 처리를 실행했다. OS 키보드 터치 및 React 이벤트 왕복 전체의 검증과는 구분한다.
- **동일 결과 비교:** Enter 한 번 뒤와 Enter 두 번→Backspace 한 번 뒤의 문자열은 모두 `오늘은 사과를 먹었습니다.\n`, 선택은 `{15,0}`, 빈 줄 시작 y=30pt였다. 그러나 전자는 빈 줄 높이30pt·커서31.6667pt, 후자는 빈 줄20.4521pt·커서22.3333pt였다. 커서 y=29pt는 같았고 본문 used height는60→50.4521pt로 줄었다. 이번 보고는 커서 모양만의 착시가 아닌 빈 줄 높이 결함이다. 이전 정적 세 줄 측정은 이 입력 이력 차이를 검사하지 않았으므로 이번 재현을 대체하지 않는다.
- **원인 확인:** 설치된 enriched-html1.2.0의 `ParagraphAttributesUtils.handleResetTypingAttributesOnBackspace`는 빈 줄 삭제 후 기본 typing 속성과 정렬용 `textLists`를 복원한다. 뒤이은 `InputAttributesManager.manageTypingAttributesWithOnlySelection` 일반 경로는 `textLists`가 있으면 새 paragraph style을 만들면서 기본 `minimumLineHeight=30`을 복사하지 않아0이 된다. 시험 객체에서 다른 값과 본문/선택을 유지한 채 최소 높이만30으로 복원하면 빈 줄30pt·커서31.6667pt로 돌아왔고, 같은 관리 함수를 다시 실행하면20.4521pt·22.3333pt로 되돌아갔다. 현재 사용자 입력의 typing 최소 높이0·커서22.3333pt도 읽기 전용으로 관찰했다.
- **수정 상태와 경계:** 원인은 확인했지만 제품 수정은 아직 미적용이다. 기본 paragraph style을 보존하면서 메타데이터를 복원하는 라이브러리 iOS 내부 보완이 필요하다. 현재 공개 TypeScript API에는 typing paragraph style 또는 caret 높이를 직접 설정하는 기능이 없다. 입력마다 HTML 전체를 재주입하거나 커서를 이동시키는 우회는 이미 수정한 한글 조합/선택 문제를 다시 만들 수 있어 적용하지 않았다. 이번 조사는 기존 RN/TypeScript 구현 범위를 유지하며 의존성/native 소스·binary를 변경하지 않았다. 기존 Bold·부제 기준선1.4537pt 변화와 동일 원인이라는 결론은 내리지 않는다.
- **보존·검증:** 사용자 앱의 시작/종료 시 EditorValue 전체가 동일(version366·선택85)이었고 PID85614를 유지했다. Reload·재시작·초안 복원·HMR 설정 변경 없이 시험 객체의 delegate/연결/예약 작업을 정리하고 디버거 detach/종료했다. 사용자 시뮬레이터·Metro는 계속 실행한다. 제품 코드 변경이 없어 자동 검사를 재실행하지 않았으며 기존 통과 수치를 이번 실행으로 기록하지 않는다. 결과 문서만 갱신하고 diff를 검사한다. 커밋/push는 하지 않는다.

**2026-11-30 최신 — 묶음 A의 혼합 선택·5번 멘션 사용자 확인:** `일반 선택 검사`·빈 인용·`마지막 선택 검사`의 세 줄 전체를 선택해 인용→가운데 인용→일반으로 순환하고 내용·빈 줄 수·선택 범위·다른 문단 보존을 확인하도록 안내했다. 사용자가 “다 동작함”이라고 확인해 해당 혼합 선택 검사는 통과로 기록하고 반복 요청하지 않는다. 이는 직전 안내 범위의 확인이며34개 전체 또는 기존 Bold·부제 기준선 문제의 해결을 의미하지 않는다. 이어 셋째 문장 끝 `@Jo`→Jo Sevier 선택→이름 뒤 문장 입력, 다시 `@zzzzzz`→No users found→해당 검색어 삭제→본문 입력과 서식 도구 복귀를 안내했고 사용자가 “전부 동작해”라고 확인했다. 5번의 해당 멘션 흐름과 기존 본문/삽입 이름 보존은 사용자 확인 통과로 기록한다. 다음은6번 같은 편집 세션에서 글자·서식 Undo/Redo이며,1·2·3번의 미보고 세부 결과와 기존 기준선 문제는 그대로 남긴다. 직전 수정과 검사 기록은 `fb0ae35`에 커밋됐으며 이번에는 사용자 확인 문서만 갱신한다.

**2026-11-30 후속 — 빈 줄 인용 입력 현재 정상:** 사용자는 빈 줄에 인용을 적용한 뒤 첫 글자 `빈` 입력 시 인용선이 사라졌다고 보고했지만, 조사 중 “지금은 잘동작해”라고 확인했다. 현재 해당 입력 동작은 사용자 확인을 수용하고 반복 요청하지 않는다. 이번 조사에서는 실행 코드를 변경하지 않았으므로 재발 원인 수정 완료로 판정하지 않는다. 사용자 앱의 같은 초안 session에서 해당 문단이 `quote`이고 새 입력이 유지된 것을 확인했다. 이후 같은 인용 문장에서 ❝ 두 번으로 가운데 인용→일반 문장 복귀와 내용·빈 줄 보존을 확인하도록 안내했고 사용자가 “동작해”라고 확인했다. 해당 전환도 사용자 확인 통과로 수용한다. 혼합 선택 또는4번 전체 통과로 확대하지 않으며 기존 Bold·부제 기준선 문제는 미해결로 유지한다.

- **빈 줄 커서 간격:** 별도 iPhone15·iOS27.2 시험 앱에서 `위 문장입니다.\n\n아래 문장입니다.`의 줄 영역은 y=0/30/60pt, 각각 높이30pt였다. 커서 영역은 y=-1/29/59pt, 높이31.6667pt로 측정됐다. 시험 조건에서 빈 줄 위아래의 문단 간격 증가를 재현하지 않았으며, 커서 영역과 실제 한글 글자 모양의 차이를 구분한다. 앞선 부분 Bold·부제 기준선1.45pt 변화와 같은 원인이라는 결론이나 커서 표시 개선 완료는 아니다.
- **입력 조사 범위:** 별도 시험 초안에서 화면에 등록된 인용 버튼 핸들러를 실행하고 native `insertText`, `setMarkedText`/`unmarkText` 호출을 사용했다. 확인한 직접 입력 경로에서는 인용 문단이 유지됐다. OS 키보드 터치·입력기 전환 전체를 재현한 검사가 아니며, 사용자 보고 당시의 인용 해제 원인은 미확정이다. 커서 이동 후 typing 속성이 비어 있는 관찰은 있었지만 지연된 준비 명령이 섞인 탐색 실행이므로 확정 원인/회귀 증거로 삼지 않는다. 새 자동 검사는 실행하지 않았다.
- **시험 기기 시스템 앱 종료:** 사용자가 제공한 `MobileCal` 보고는 시험용 `Kostolany Quote Check`의 기기 ID `A2C8C792-B7BA-43D5-959B-54FAE259B92D`와 일치했다. `com.apple.mobilecal`이 백그라운드 시작 제한30초를 초과해 FRONTBOARD `0x8BADF00D`로 종료됐으며 Kostolany 충돌 보고가 아니다. VM 할당 실패와 높은 전체 CPU 시간이 함께 기록돼 시험 기기 초기화·디버거 부하 가능성을 설명했다. 이후 관찰의 memory free30%는 종료 당시 메모리 상태를 증명하지 않는다. 디버거 detach/종료와 시험 기기 shutdown·삭제를 완료했고 사용자 기기와 Metro는 유지했다.
- **보존:** 사용자 기기의 Fast Refresh 보류를 해제하고 임시 관찰값을 제거했으며 같은 session·전체 EditorValue 보존을 확인했다. 조사 중 사용자가 추가한 내용은 그대로 유지하며 이전 스냅샷으로 복원하지 않는다. 사용자 `image1.png`·`image2.png`와 기존 미커밋 변경을 보존한다. 측정·시험 캡처는 OS 임시 폴더 `kostolany-quote-hialzhwb`에만 두며 이번 조사로 의존성/native binary/ENV·커밋/push를 변경하지 않는다. 다음은 일반 문장·빈 인용·일반 문장의 혼합 선택이다. 본문 끝에 `일반 선택 검사`와 `마지막 선택 검사`를 빈 줄 하나를 사이에 두고 작성하고, 가운데 빈 줄만 인용으로 설정한 뒤 세 줄 전체 선택→인용/가운데 인용/일반 순환에서 내용·빈 줄 수·선택 범위를 확인한다.

**2026-11-30 묶음 A 진행 — 4번 확인 중:** 빈 줄에서 Tᴛ를 누르고 입력하는 동작은 사용자 확인 완료다. 후속 보고의 목록 점·번호 누락은 iOS 기호 여백을 수정해 별도 시뮬레이터에서 표시를 확인하고 열린 사용자 앱에도 반영했다. 부분 Bold와 부제의 미세한 위아래 움직임은 실제 앱에서 기준선 약1.45pt 차이로 재현했으며 **아직 수정하지 않았다**. 코드 버튼의 가로 간격 변화는 고정폭 글꼴 전환이며 본문 공백 추가는 없었다. [후속 수정·측정·한계](#ios-editor-format-fix-20261130)를 우선한다. 목록 `•→1.→일반` 전환은 수정 후 사용자가 “동작한다”고 확인했다. 다음은 빈 인용·혼합 선택이며 1·3·4번 또는 묶음 A 전체 통과로 확대하지 않는다.

<a id="ios-editor-format-fix-20261130"></a>

### 목록 기호 표시 수정·실제 글자 기준선 측정 — 2026-11-30

- **사용자 보고:** 묶음 A의4번 내부 목록 순환에서 `•`와 `1.`이 보이지 않음, 부제→일반 문장 전환 시 미세한 수직 이동, `한글 끝`에서 코드 버튼을 누르면 간격이 벌어지고 다시 누르면 복원됨. 가로/세로 간격 구분 질문에는 아직 답이 없으므로 측정한 가로 간격 변화만 설명한다.
- **목록 원인·수정:** enriched-html1.2.0의 iOS `LayoutManagerExtension`은 기호를 문단 들여쓰기에서 `gapWidth`를 뺀 위치에 그린다. 기존 `marginLeft: 0`에서는 점이 입력 영역 왼쪽 바깥에, 번호 일부도 경계 밖에 놓였다. `RichBody`의 iOS `ul`을 여백8·간격20, `ol`을 여백20·간격8로 바꾸어 본문 시작을28pt로 맞췄다. Android 기존 설정과 문서/초안 모델은 유지한다. 설치된 의존성·native 코드는 수정하지 않았다.
- **원본·시각 확인:** 보관된 Medium `Home/Publishing a story/Changing text format` 단계04 `sc_1b0cd82ee04a4c8c9d52b9a2d088823b` PNG·분석을 열어 목록의 기호와 본문 들여쓰기를 대조했다. iPhone15·iOS27.2/24B8117·밝은 화면·기본 글자 크기의 별도 `Kostolany Format Check` 시뮬레이터에서 수정 전 점 누락, 수정 후 점과 `1.` 표시를 각각 실제 native 캡처로 확인했다. 화면은1179×2556px이며 캡처는 OS 임시 폴더 `kostolany-format-xlyrcg_t`의 `bullet-before.png`, `bullet-after.png`, `numbered-after.png`에만 보관한다. 원본과 다른 한국어 시험 문장을 썼으므로 화면 전체 동일성 판정은 아니다.
- **위아래 움직임 재현·미해결:** 별도 시뮬레이터의 실제 `EnrichedInputTextView`와 TextKit 값을 읽었다. 일반 문장의 줄 내부 기준선은26.0537109375pt, 둘째 문단 부제 또는 첫 문장 `사과를` 부분 Bold에서는 해당 줄24.6pt로 약1.45pt 차이가 났다. 입력 뷰 위치·contentOffset·30pt 문단 높이는 같았다. Georgia와 한글 대체 글꼴/서식의 배치 경로에서 발생하며 아래 과거 단독 UIKit 측정의 미재현 결과를 실제 앱의 정상 근거로 사용하지 않는다. 이번 변경은 목록 표시만 수정했다. 기준선 문제는 native 글꼴 배치의 후속 보완 항목으로 남긴다. 전체 본문 글꼴 변경이나 문서 재주입 추가로 우회하지 않았다.
- **코드 간격 판정:** 실제 마지막 줄의 공백 글꼴이 Georgia18에서 `.AppleSystemUIFontMonospaced-Regular`18로 바뀌었다. 코드 적용·해제 후 모델의 본문 문자열은 동일했고 마지막 문단은 일반 문장으로 복원됐다. 공백 추가 결함은 재현되지 않았다. 원본 보관 자료에는 코드 적용 화면이 없어 Medium 코드 모양과 동일하다고 판정하지 않는다.
- **자동 검사:** Node24.18.0, `FE`에서 `npm run typecheck`, `node node_modules/eslint/bin/eslint.js src/features/editor/RichBody.tsx --max-warnings=0` 통과. `npm test -- --runTestsByPath src/features/editor/RichBody.test.tsx src/features/editor/nativeEditorHtml.test.ts`는 iOS/Android 합산 **4 suites/66 tests 통과**, 실패/skip0. 단순 스타일 수치를 복제하는 새 단위 검사는 추가하지 않고 실제 native 수정 전/후 화면으로 결함을 검증했다. 이전 한글 수정의94개 결과를 이번 실행 수치로 재사용하지 않는다.
- **검증 한계:** 별도 시험 초안에서 등록된 화면 버튼 핸들러와 준비한 선택 범위를 사용했다. OS 터치로 선택 손잡이를 움직인 검사와는 다르다. 실제 Android 재실행, 큰 글자·긴 번호 목록, 실물 iPhone은 이번에 확인하지 않았다. 수정 후 안내한 목록 `•→1.→일반` 순환에 대해 사용자가 “동작한다 고맙다”고 확인했다. 해당 목록 조작은 사용자 확인 통과로 수용하며 반복 요청하지 않는다. 빈 인용·혼합 선택·나머지 문단 조작은 대기이고 기준선 미해결 판정은 유지한다.
- **사용자 앱 반영·보존:** 검사 중 사용자 앱의 Fast Refresh를 잠시 보류하고 완료 후 다시 켰다. 보류 중 제목·본문·서식은 같았고 선택 위치만82→89로 바뀌어, 적용 직전의 새 선택값을 기준으로 보존 여부를 비교했다. 적용 후 같은 draft session·전체 EditorValue, 새 iOS 목록 설정과 갱신된 RichBody 컴포넌트를 확인했다. 앱 Reload/재시작 없이 반영했으며 사용자 시뮬레이터·Metro는 계속 실행한다. 별도 시험 시뮬레이터와 임시 런타임 관찰값만 정리한다. 기존 작업·사용자 `image.png`·원본 자산·ENV를 보존하고 커밋/push는 하지 않는다.

<a id="ios-editor-format-observation-20261130"></a>

### 서식 도구 활성화·Bold 위치 변화 초기 조사 — 2026-11-30 (후속 실제 앱 측정은 위 기록 우선)

- **현재 런타임:** 사용자 초안을 변경하지 않고 inspector에서 읽은 상태는 `bodyTarget=true`, `focused=true`, `composing=false`, `canUndo=true`였다. B/I·문단 도구·멘션·이미지·Undo는 활성, 선택 범위가 접힌 링크와 실행 이력이 없는 Redo는 비활성이었다. 캡처 순간의 과거 상태까지 증명하지 않으며 사용자도 이후 커서를 놓으면 활성화됨을 확인했다.
- **코드 조건·사용자 확인:** `StoryEditorScreen`은 본문 포커스와 조합 상태로 도구를 제어하며 본문 길이·공백 존재를 활성화 조건으로 사용하지 않는다. 실제 빈 줄에 커서가 있는 상태와 입력 영역 밖 여백을 누른 상태를 구분했다. 사용자는 마지막 문장 끝 Enter→글자/공백 없는 빈 줄에서 Tᴛ→`빈 줄 검사` 입력이 동작한다고 확인했다. 빈 인용·다른 문단과의 혼합 선택은 아직 별도 확인 대기다.
- **Bold 미확정:** iOS27.2의 별도 UIKit/TextKit 측정 프로그램에서 Georgia18·최소 줄 높이30·같은 한국어 문장의 부분 Bold를 비교했다. 글자 기준선24.6pt·줄 높이30pt는 전후 동일했다. 이는 앱의 HTML 재주입·스크롤·입력 이벤트 경로를 포함하지 않으므로 사용자가 본 움직임의 재현 또는 해결 증거가 아니다. 원본 `Changing text format` 단계02 `sc_24b381a199374acb8d2a6a516052c9a7` PNG도 확인했지만 정적 원본으로 미세한 전환 움직임을 판정할 수 없다. 위치 변화는 원인 미확정 보완 항목으로 유지한다.
- **보존·검증 범위:** 이번 조사는 실행 코드·글꼴·사용자 초안·앱 실행 상태를 변경하지 않았다. 측정 파일은 OS 임시 폴더 `kostolany-font-f619n2r_`에만 두었다. 기존 자동 검사94개를 재실행하거나 이번 조사에서 새로 통과한 것으로 기록하지 않는다. 문서 변경은 diff를 확인한다.

**2026-11-30 최신 — iOS 본문 한글 조합 사용자 확인:** 일괄 검사1번에서 맥북 실제 키보드로 제목은 `한글`, 본문은 `ㅎㅏㄴㄱㅡㄹ`로 입력되는 사용자 실패를 확인했다. HTML 이벤트가 텍스트 이벤트보다 먼저 도착할 때 매 자음마다 본문을 다시 설정하는 경로를 자동 검사로 재현·수정했고, 사용자가 수정 후 본문 한글 입력이 동작한다고 확인했다. [변경·검증·남은1번 조작](#ios-hangul-event-order-20261130)을 따른다. 1번 전체 통과나 나머지33개 완료로 올리지 않는다.

<a id="ios-hangul-event-order-20261130"></a>

## iOS 본문 한글 입력과 이벤트 순서 — 2026-11-30

**관찰:** `Kostolany iPhone 15`·iOS27.2/24B8117·기존 development binary에서 사용자가 맥북 실제 키보드로 제목/본문을 비교했다. 제목은 완성형, 본문은 자모로 분리된 캡처를 제공했다. 화면 키보드 입력 결과는 아직 보고받지 않았다. 기존 이미지 `image.png`는 사용자 파일로 보존한다.

**원인 경로·수정:** 설치된 enriched-html1.2.0의 iOS `textViewDidChangeSelection → manageSelectionBasedChanges → tryUpdatingActiveStyles`에서도 HTML을 발행하며, 텍스트는 `anyTextMayHaveBeenModified`에서 별도로 발행한다. 앱은 HTML을 이전 텍스트 이벤트 값과 비교해 보정 대상으로 판단하고 `setValue/setSelection`을 실행했다. 새 검사는 HTML 우선 순서에서 첫 `ㅎ`/`ㅃ`부터 재주입되는 실패4건을 양 플랫폼 대역에서 재현했다. `RichBody`는 같은 HTML에서 파싱한 원문과 정규화 문서만 비교하며, 그 HTML과 일치하는 선택만 사용한다. 파싱 결과에서 선택/서식을 복원하는 함수를 분리해 중복 파싱을 피했다. 실제 이미지 경계 보정·외부 서식/Undo 명령·짧은 HTML 문서 루트 처리는 유지한다.

**검증:** Node24.18.0에서 `npm run typecheck`, 수정4개 코드/테스트 파일 ESLint 통과. `npm test -- --runTestsByPath src/features/editor/RichBody.test.tsx src/features/editor/nativeEditorHtml.test.ts src/features/editor/editorModel.test.ts src/features/editor/draftSession.test.ts`는 iOS/Android 합산 **8 suites/94 tests 통과**, 실패/skip0. 새6개 실행은 텍스트/HTML 양쪽 순서의 한글 입력·삭제와 문장 중간 입력/뒤쪽 굵게/이모지 보존을 검증한다. 기존 이미지 경계 보정·사진 뒤 빈 줄·지연 응답·조합 잠금·서식/초안 검사도 포함한다. 실제 OS IME 검증과는 구분한다.

**실제 앱 반영·보존:** 사용자 앱의 Fast Refresh를 검사 중 잠시 보류했다가 적용했다. 앱 Reload/재시작 없이 같은 draft session과 전체 EditorValue가 유지됨을 inspector로 확인했다. 적용 직전 값은 제목 `한글`·빈 본문이었고, 적용 후에도 같았다. 새 변환 함수 export와 현재 RichBody가 갱신된 module export와 같은 컴포넌트임을 확인했다. 실제 화면 캡처에서 편집기·커서·Saved 표시를 확인했으며 OS 임시 폴더에만 캡처했다. 임시 런타임 관찰값은 제거했다. 의존성/native binary/ENV/원본 자산 변경·커밋/push는 없다.

**사용자 확인·남은 확인:** 수정 반영 뒤 맥북 키보드로 본문 `한글`, `빨간 사과`를 직접 입력하도록 안내했고 사용자가 “동작해”라고 확인했다. 해당 환경의 본문 한글 조합 정상은 사용자 검증으로 수용한다. 중간 삽입/지우기·제목 이모지·Next→Edit 직후 마지막 글자 보존은 아직 별도 결과 대기다. 화면 키보드나 다른 기기까지 통과로 확대하지 않는다. 레이아웃 변경은 없으며 이번에는 Medium 원본 시각 대조를 반복하지 않았다. 1번의 남은 조작 완료 뒤 기존 묶음 A의 나머지 항목으로 이어간다.

**영문 전환 확인:** 이어 사용자가 영어 입력 시 한글 자모가 나온다고 보고했다. 읽기 전용 확인에서 Mac `AppleSelectedInputSources`는 ABC, 시뮬레이터 `KeyboardsCurrentAndNext`는 `ko_KR@sw=Korean;hw=Automatic`이었다. 입력 소실로 확정하지 않고 아이폰 화면 키보드의 지구본 메뉴에서 English로 바꾼 뒤 `abc`를 입력하도록 안내했다. 전환 후 실제 결과는 아직 대기이며 이 확인으로 실행 코드를 추가 변경하지 않았다.

**2026-11-28 오늘 작업 종료·재개 메모:** 사용자 요청으로 `Kostolany iPhone 15`를 shutdown하고 Device Hub와 이 세션에서 실행한 Metro8081을 종료했다. 종료 직전 HEAD는 `a16a71c`이며 작업 트리는 깨끗했다. 이 종료 메모만 추가하고 새 커밋은 하지 않는다. 같은 Mac에서 `codex resume 01a22031-cb6c-7583-b063-3b6cf9e27af2`로 대화를 재개할 수 있도록 로컬 세션 파일 존재와 CLI 사용법을 확인했다. 앱의 메모리 모의 초안/로그인은 대화 재개로 복원되지 않는다. 재개 시 개발 서버·기기를 다시 켜고 필요한 모의 로그인/시험 글을 준비한다. 아래1~34 상세 결과는 아직 보고받지 않았으므로 진행한 번호를 확인해 이어가며 기본4개·표시 개선 수용은 반복 요청하지 않는다. 온보딩 잘림 수정·42개 관련 검사 통과와 애니메이션 경고 원인 미확정 기록을 유지한다.

**2026-11-28 후속 — 온보딩 잘림 수정·검사 예시 구체화:** 신규 사용자 관심사 안내 모달에도 별도 SafeAreaProvider를 적용해 헤더·하단 버튼의 안전 영역을 보완했다. [이번 검증과 애니메이션 경고의 미확정 범위](#ios-onboarding-safe-area-20261128)를 따른다. [기존1~34 검사표](#ios-user-batch-20261128)는 번호를 유지하고 공통 예문·입력값·버튼 순서·기대 결과를 구체화했다. 사용자 상세 검사 결과는 아직 대기다.

**2026-11-28 최신 진행 — iOS 기본 조작 사용자 확인·편집기/로그인 표시 보완:** 사용자가 안내한 기본4개 조작의 정상 동작을 확인했다. 추가로 발견한 빈 본문의 `<p></p>` 노출, 로그인 상단 MOCK 문구, Medium 로고·닫기 버튼의 상태 표시줄 겹침을 수정하고 iOS 실제 표시를 확인했다. [이번 수정·검증·보존 근거](#ios-editor-auth-fix-20261128)를 우선한다. 기본4개를 반복 요청하지 않으며 다음은 글쓰기·한글/키보드 상세 검사다. 기존 Android 1~6단계 판정은 유지하고, 남은 iOS 확인·보완 후7단계로 진행한다. 아래 Xcode 미설치·iOS 미착수·기본 조작 대기 문구는 당시 이력이다.

**iOS 우선 진행·검사 계획 갱신(2026-11-27):** 사용자가 7단계 전에 iOS를 먼저 진행하기로 했다. [기존 실행 계획의8개 검사 묶음](MEDIUM_PARITY/EXECUTION_PLAN.md#ios-checklist-20261127)은 Android에서 확인한31개 시나리오·후속 수정과 iOS 입력/선택/권한/배치를 연결한다. Mac 개발 빌드·시뮬레이터 실행부터 시작하고, 실제 결과는 이 문서에 환경/빌드·기존 항목·조작·판정·근거별로 추가한다. Android 통과 기록을 유지하며 iOS 미실행을 통과로 바꾸지 않는다. 필요한 보완과6단계 근거 추가 후7단계로 진행한다. 실제 로그인/결제/서버 연동 완료나 실제 휴대폰을 일괄 선행 조건으로 추가하지 않는다. 이번에는 기존 문서만 갱신했고 iOS 실행 결과는 없다.

**2026-11-27 현재 판정 — 6단계 전수 감사 완료:** [Parity22 결과](FE_MEDIUM_PARITY_22_RESULT.md#decision)의 S200/F63/T273/R1395/U263/C72/G53 및 D/Q/V59 연결과 항목별 판정을 우선한다. Android 현 화면/조작은 사용자 확정 상태이며 같은 검사·iOS/실기기 필수 대기를 만들지 않는다. FE 코드/디자인/아이콘은 유지하고 Android 기본 선택 메뉴 제거는 보류한다. 모의/외부 미연결·미지원·원본 차이/미확인은 완료로 올리지 않았다. **7단계는 인계 입력만 정리했으며 설계 미착수다.** 아래 이전 ‘현재/다음/미착수/기기 대기’와 검사 수치는 당시 이력이다. 기존31개와 이후 사용자 확인·별도 Android 실행 이력은 변경하지 않았다. 이번 작업은 문서 감사이며 새 기기 조작을 수행하지 않았다.


<a id="ios-onboarding-safe-area-20261128"></a>

## 온보딩 안전 영역과 개발 경고 확인 — 2026-11-28

**2026-11-30 재발 관찰:** 사용자가 묶음 A를 진행하던 작성 화면에서 Jo Sevier 멘션과 `Open debugger to view warnings.` 배너가 함께 보이는 캡처를 제공했다. 현재 Metro 출력에서 `Sending onAnimatedValueUpdate with no listeners registered.` 경고1건을 확인했다. 정확한 직전 조작은 아직 확인되지 않아 멘션 삽입이 원인이라고 단정하지 않는다. 경고 확인을 위해 debugger를 연결하거나 앱을 Reload하지 않았으며, 코드 변경/경고 숨김 처리는 하지 않았다. 사용자는 이후 안내를 전체34개 일괄 나열보다 묶음별 구체적인 조작·예시로 받기를 요청했다. 묶음 A의 조합 확인 외 항목 전체 통과는 아직 보고받지 않았다.

사용자가 `Welcome to your new experience.` 화면에서 헤더가 시간/다이내믹 아일랜드에 가리고 하단에 `Open debugger to view warnings.` 배너가 나타난 캡처를 제공했다. 기준 commit은 `c296ffd`다. 현재 앱의 mock source에서 신규 계정의 관심사 설정으로 진입하는 화면이며, Medium 원본이 신규 사용자 전용이라는 판정은 아니다. 원본 Onboarding 단계07 `sc_3795c955a89d404c85112e637857e74a` PNG와 분석을 다시 열어 제목·본문·하단 Continue를 대조했다.

**수정:** `OnboardingScreen`은 로그인과 별도의 native Modal이며 모달 자체 Safe Area provider가 없었다. 기존 SafeAreaView 바깥에 SafeAreaProvider를 추가했다. 환영·관심사·추천·알림·멤버십 단계와 로딩/오류 화면 모두 같은 모달 안전 영역을 사용한다. 고정 iPhone 여백이나 전체 모달 재설계, 이미지/서체 변경은 추가하지 않았다.

**검증:** Node24.18.0의 `tsc --noEmit`, 변경 파일 `eslint … --max-warnings=0` 통과. `node node_modules/jest/bin/jest.js --runInBand --testTimeout=30000 --runTestsByPath src/app/navigation/OnboardingNavigation.test.tsx src/features/onboarding/onboarding.test.ts`는 iOS/Android 합산 **4 suites/42 tests 통과**, skip/실패0이었다. 새 행동 변경 없이 안전 영역 배치만 바꿔 형식적인 구조 단위 테스트는 추가하지 않았다. 자기 검토로 진행했다.

**실제 iOS 확인:** 같은 iOS27.2/24B8117·iPhone15·세로1179×2556px·light·기본 글자 크기의 임시 `Kostolany Onboarding Check`(`2E15AABD-ED30-42BC-BA89-73D16CA57E6D`)에 기존 Debug binary와 수정 JS를 실행했다. inspector에서 등록된 화면 handler를 호출해 Write→Create account→모의 Google→Welcome→Technology/Writing/Life3개 선택→Next→Finish→알림 Skip→Continue reading→Home을 확인했다. 실제 터치 자동화/OS 권한 요청/결제를 수행한 것은 아니다. 원본과 대조한 환영·관심사 캡처에서 헤더와 하단 버튼의 가림이 해결됐다. 보정 없는 캡처는 기존 OS 임시 폴더의 `onboarding-welcome-safe-area.png`, `onboarding-interests-safe-area.png`에만 저장했다. Android 실제 실행·큰 글자·VoiceOver·다른 모달 전수 확인은 미수행이다.

**경고 조사·남은 범위:** 기존 사용자 앱의 Metro 출력에서 `Sending onAnimatedValueUpdate with no listeners registered.` 경고3건을 확인했다. 설치된 RN0.86.3의 `React/Modules/RCTEventEmitter.m`은 수신 listener 없이 이벤트를 보낼 때 이 경고를 출력한다([공식 소스](https://github.com/react/react-native/blob/main/packages/react-native/React/Modules/RCTEventEmitter.m)). 이것만으로 온보딩 저장 실패나 crash가 발생했다고 판단하지 않는다. 비슷한 탐색 전환 경고는 [React Navigation 공개 이슈](https://github.com/react-navigation/react-navigation/issues/11564)에도 있으나 이 앱의 정확한 발생 조작/수명 경합 원인까지 확정하지 않았다. 이번 별도 기기의 가입→온보딩 완료 경로에서는 console.warn 수집0건이었다. **경고 원인 수정 완료·전체 경고 제거로 기록하지 않는다.** RN LogBoxData는 debugger 연결 시 경고 배너를 정리하므로 배너가 사라진 것 자체는 해결 증거가 아니다. 경고 무시 설정·빈 listener·vendor 수정·의존성 교체로 숨기지 않았다. 재발하면 직전 화면/버튼/복귀 동작을 연결해 별도 재현한다.

**보존·전달:** 사용자 기기의 자동 적용을 잠시 보류하고 별도 기기 확인 후 component Fast Refresh를 반영했다. 앱 Reload/재시작 없이 기존 런타임·9개 store identity·로그인·기존 초안1개 전체 값·초안 source·발행 목록 보존을 확인했다. 임시 검사 기기는 종료·삭제했고 사용자 시뮬레이터와 Metro는 유지했다. 사용자 첨부 `image1.png`는 변경하지 않는다. 기존1~34 번호를 유지하고 공통 시험 글/사과·링크·사진 문장/목록명/응답 예시로 절차를 구체화했다. 이번 수정은 commit/push하지 않았다.

<a id="ios-editor-auth-fix-20261128"></a>

## iOS 기본 조작 확인과 편집기·로그인 표시 수정 — 2026-11-28

기준 commit은 `21a2d6d`이며 아래 변경을 작업 트리에 추가했다. 사용자는 앞서 안내한 **탭 이동, 기사 열기/스크롤/복귀, Save to 열기/닫기, 빈 편집기 열기/제목·본문 포커스/닫기**가 모두 동작한다고 보고했다. 이를 사용자 확인으로 수용한다. 첨부 화면에서 한글 소프트웨어 키보드 표시도 확인했지만 한글 조합·긴 본문·서식/저장 전체를 통과로 확대하지 않는다. 이어 발견한 표시 결함3건을 사용자가 FRONT_AGENT 규칙에 따라 수정하도록 요청했다.

| 문제 | 원인·변경 | 확인 결과 |
| --- | --- | --- |
| 빈 본문에 `<p></p>` 표시 | 설치된 `react-native-enriched-html` 1.2.0의 `ios/htmlParser/HtmlParser.mm` `initiallyProcessHtml`은 공백 제거 후13자 미만인 HTML 조각을 파싱하지 않는다. `EnrichedTextInputView.mm`의 초기값·`setValue`는 이때 일반 문자열로 처리한다. `RichBody`의 두 native 입력 경로에 `<html>…</html>` 문서 경계를 추가했다. | 실제 native `getHTML()`은 빈 문서에서 `<html>\n<p></p>\n</html>`, 모델 본문은 빈 문자열·커서는0이었다. 한 글자 `가`와 빈 문서 복원도 태그 없이 표시됐다. |
| 로그인 상단 MOCK 문구 | `LoginDialog`의 상단 배지와 전용 스타일을 제거하고 닫기 버튼의 오른쪽 정렬을 유지했다. | 실제 캡처에서 상단 문구가 사라졌다. 하단 모의 동작 안내·검사용 선택과 실제 인증 미연결 범위는 유지했다. |
| Medium 로고·닫기 버튼 겹침 | native Modal의 자체 inset을 측정하도록 `LoginDialog` 안의 기존 `SafeAreaView`를 `SafeAreaProvider`로 감쌌다. 기기별 고정 여백이나 공통 모달 전체 변경은 추가하지 않았다. | 실제 로그인 캡처에서 로고·닫기 버튼이 상태 표시줄 아래에 표시됐다. 이메일 화면도 같은 provider 범위다. |

native 입력 경계만 수정하고 저장 문서 스키마·직렬화 함수는 유지했다. 사용자가 의도적으로 쓴 `<p></p>`는 `&lt;p&gt;&lt;/p&gt;`로 전달되며 실제 본문은 원문 그대로 보존된다. 기존 초안의 태그 모양 글자를 임의로 삭제하지 않는다. Safe Area 적용 근거는 [공식 SafeAreaProvider 문서의 modal root 안내](https://github.com/AppAndFlow/react-native-safe-area-context/blob/main/docs/docs/api/safe-area-provider.mdx)다.

**원본·실행 조건:** 저장된 Medium 로그인 `02_sc_e4d414380a1047a2b7970cf7869a0866.png`와 글쓰기 S042 `02_sc_397cb0f05ba54659adac7376f29512dd.png`, 해당 flow 분석을 열어 비교했다. 앞 기록과 같은 Mac/Xcode·iOS 27.2/24B8117·iPhone 15·세로1179×2556px·light·기본 OS 글자 크기 조건이다. 사용 중인 기기를 보존하려고 임시 `Kostolany iOS Check`(`5DA659F8-056B-4071-9040-BB93ADD06056`)에 기존 Debug binary와 수정 JS를 실행했다. 의존성/native 설정 변경이 없어 이번 native 재빌드는 수행하지 않았다.

**실제 검증 방법·한계:** 로컬 React Native inspector에서 화면에 등록된 Write·모의 Google 로그인 handler를 호출해 로그인과 새 편집기에 진입했다. 본문 변경은 편집기 모델의 기존 onChange 경로로 전달하고 실제 native `getHTML()`·모델 본문/선택·시뮬레이터 캡처를 대조했다. 빈 초기값 → `가` → 의도한 `<p></p>` 원문 → 빈 문서 복원을 확인했다. 실제 터치나 한글 자모 키 입력 자동화 결과는 아니다. 네이티브 한글 조합·선택 손잡이·Undo/Redo 제스처, Android 실제 실행, 큰 OS 글자·VoiceOver·전체 화면 비교는 이번에 수행하지 않았다. 새 캡처는 보정 없이 기존 OS 임시 폴더의 `auth-safe-area.png`, `editor-empty-fixed.png`, `editor-short-korean.png`, `editor-empty-restored.png`에만 남겼다. 첫 편집기 캡처에는 새 기기의 OS 키보드 안내가 보였고, 이후 본문 포커스 캡처에서 한글 키보드를 확인했다. 픽셀 단위 원본 동일성이나 전체 iOS 완료로 판정하지 않는다.

**자동 검증·자기 검토:** Node24.18.0으로 `tsc --noEmit` 통과, 변경된 TS/TSX4파일에 `eslint … --max-warnings=0` 통과. `RichBody`, `nativeEditorHtml`, `EditorNavigation`, `DraftsNavigation`, `AuthNavigation`의 관련5파일을 iOS/Android preset으로 검사했다. 수정 전 추가 회귀 검사는8건 실패했고, 이 중1건은 시뮬레이터 최초 준비와 겹친5초 timeout이었다. 수정 후1차 관련 검사는8 suites/88 tests 통과·2 suites/2 tests 실패였으며, 실패 원인은 `EditorNavigation`의 기존 HTML 기대값에 문서 루트가 없었기 때문이다. 그 기대값만 갱신한 뒤 해당2 suites/10 tests가 통과했다. **최종 합산은10 suites/90 tests 통과**이며 단일 전체 재실행 결과가 아니다. 최종 명령은 `node node_modules/jest/bin/jest.js --runInBand --testTimeout=30000 --runTestsByPath …`였다. AuthNavigation Android 실행 중 `VirtualizedList`의 act 경고1건이 출력됐으며 무경고 결과로 기록하지 않는다. 별도 에이전트 리뷰는 수행하지 않았다.

**사용자 환경 보존·반영:** 사용자 기기의 Fast Refresh 적용만 잠시 보류한 뒤 별도 기기 검증을 마치고 JS 갱신을 적용했다. Reload·앱 재시작 없이 PID66980과 런타임,9개 store identity, 로그인 상태·기존 초안1개 전체 값·발행 목록이 유지됨을 확인했다. 사용자 기기에서도 새 편집기의 native 초기값이 `<html><p></p></html>`이고 모델 본문이 빈 문자열인 것을 확인한 뒤 Home으로 돌아왔다. 임시 검사 기기만 종료·삭제했으며 기존 사용자 기기와 Metro8081은 유지했다. 사용자 첨부 `image.png`·`image1.png`, 원본 자산·아이콘·의존성·ENV는 변경하지 않았다. 이번 수정은 아직 commit/push하지 않았다.

**다음 범위:** 기존 [iOS 검사 묶음2](MEDIUM_PARITY/EXECUTION_PLAN.md#ios-checklist-20261127)의 제목·본문 한글 조합/줄바꿈/삭제·긴 본문 마지막 줄·키보드 닫기/재열기·입력 직후 Next/Edit 순서로 진행한다. 이번 표시 수정으로 기존 iOS 1~6단계 전체나7단계 설계가 완료된 것은 아니다.

<a id="ios-user-batch-20261128"></a>

## iOS 사용자 일괄 검사 안내 — 2026-11-28

**보관한 검사 절차:** 안내 순회는 [2026-12-02 종료](#ios-user-checks-finished-20261202)했다. 아래 '결과 대기'는 최초 안내 당시 상태이며 새 검사 요청이 아니다. 별도 세부 미확인은 [현재 잔여](#mobile-residuals-20261202)를 따른다.

사용자가 수정 후 “훨씬 좋다”라고 확인하고 로컬 Git 커밋과 남은 시뮬레이터 검사 전체 안내를 요청했다. 표시 개선에 대한 사용자 수용을 기록하되 아래 상세 조작은 **결과 대기**다. 이번 커밋은 앞 수정의 코드/테스트4파일과 기존 진행 문서2파일에 한정하고 사용자 첨부 이미지2개는 제외한다. commit 식별자는 Git 이력을 따르며 push 요청은 없다. 앞서 검증한 실행 코드는 추가 변경하지 않아 타입·lint·90개 관련 검사는 반복하지 않고 diff·문서 링크·staged 범위를 확인한다.

아래 번호는 기존 Android 대표24개·N1~N5·Undo/Redo와 사진 경계 선택, iOS8개 검사 묶음의 내용을 실제 진행 순서로 재배열한 **이번 iOS 보고용 번호**다. 기존 Android 번호나 프로젝트7단계 번호를 바꾸지 않는다. 이미 확인한 기본4개 조작과 이번 표시 개선은 반복 요청하지 않는다. 새 OS 글자 조건·사진 선택/링크/저장 재개·복사 등 기존 iOS 계획의 세부 확인을 함께 펼쳤으며,200개 원본 화면 전수 검사로 보지 않는다.

준비: 현재 `Kostolany iPhone 15`에서 검사한다. 온보딩 안내가 열려 있으면 `Continue → Technology / Writing / Life` 3개 선택 → `Next → Finish → Skip this step → Continue reading`으로 마친다. 이미 선택된 토픽은 다시 눌러 해제하지 말고 선택된 총개수가3개 이상인지 확인한다. 중간에 나가려면 오른쪽 위 `×`를 누르면 되고 Profile의 `Continue setup`으로 이어갈 수 있다. 온보딩 화면 문제 재확인은 기존34개 번호에 끼워 넣지 않는다.

Home의 초록 연필로 새 글을 만든다. 제목은 `iOS 통합 검사 01`, 본문은 아래5줄로 준비한다. 제목 아래 큰 본문 영역을 누르고 입력한다. 맥북 실제 키보드의 본문 한글 조합은11월30일 수정 후 사용자 확인을 받았으며1번의 남은 조작부터 진행한다. 한글 입력 검사는 붙여넣기만 하지 말고 일부를 직접 입력하며 사용한 키보드를 구분한다. 키보드 가림 검사는 아이폰 화면 키보드를 표시한 상태에서 확인한다. Mac ABC 전환 후에도 한글이 입력되면 아이폰 키보드의 지구본 메뉴에서 English를 선택해 비교한다.

```text
오늘은 사과를 먹었습니다.
둘째 문단은 서식을 확인합니다.
셋째 문단에서 링크와 멘션을 확인합니다.
사진 위 문장입니다.
사진 아래 문장입니다.
```

단어 선택은 길게 누른 뒤 양쪽 손잡이로 범위를 맞춘다. 아래 `B / I / 체인 / 키보드↓`는 첫 도구 줄, `Tᴛ / 인용 / 목록 / … / @ / {} / 사진`은 둘째 줄이다. 상단 `…`는 작성 메뉴이므로 둘째 줄의 구분선 도구 `…`와 구별한다. 사진용 두 문장은7~9번에서 사용한다. Home의 비교용 기존 기사는 첫 글 `How to *really* know you’re in love`(Kris Gage)와 두 번째 글 `10 Things To Do In The Evening Instead Of Watching Netflix`를 사용한다.

원래 앱/기사 테마·글자 크기는 기억해33번에서 복원한다. 검사 중 앱 강제 종료·Reload는 하지 않는다. 현재 모의 데이터의 재시작 영속 저장은 검사 대상이 아니다. 사진은 시험 사진, 삭제는 이번 시험 목록만 대상으로 한다. 아래의 취소/저장/다시 열기까지 모두 수행해야 그 번호 전체를 정상으로 기록한다.

| 번호 | 그대로 따라 할 조작·예시 | 눈으로 확인할 정상 결과 |
| --- | --- | --- |
| 1 | 제목 끝에 ` 한글🙂` 입력. 첫 줄의 `사과` 앞에 `빨간 ` 입력해 `오늘은 빨간 사과를 먹었습니다.`로 만든 뒤 `빨간 `만 삭제. 본문 끝에서 Enter→`한글 끝🙂`을 직접 입력한 직후 상단 Next→Edit | 첫 줄이 원문으로 돌아오고 마지막 `한글 끝🙂`·줄바꿈 유지. 글자 중복/누락 없음 |
| 2 | 본문 끝에서 Enter15회→`마지막 줄입니다. 커서 확인끝` 입력. 첫 도구 줄의 키보드↓로 닫기→마지막 줄을 다시 누르고 ` 추가` 입력 | `커서 확인끝 추가`와 커서를 스크롤해 볼 수 있고 B/I 등 도구를 누를 수 있음 |
| 3 | 첫 줄의 `사과`만 선택→B 켜기/끄기→I 켜기/끄기→B와 I 함께 켜기. 셋째 줄의 `링크`만 선택→체인→`https://example.com` 입력/Cancel→다시 입력/Done | `사과`만 굵게/기울임. 링크 취소는 원문 유지, Done 뒤 `링크`에 링크 서식. 다음 글자는 서식 범위 밖 |
| 4 | 둘째 문단 안에 커서. Tᴛ를3회 눌러 각 표시 확인→인용3회→목록3회→{}2회. 이후 둘째 줄 다음에 빈 줄을 하나 만들고 빈 줄에서 인용 적용, 일반 줄과 빈 인용을 함께 선택해 인용 전환 | 제목/부제/일반, 인용 단계/일반, 글머리/번호/일반, 코드/일반으로 순환. 앞뒤 문장 보존·선택 소실/엉뚱한 문단 변경 없음 |
| 5 | 셋째 줄 끝에서 공백→@ 도구→`Jo` 검색→`Jo Sevier` 선택. 다시 @→`zzzzzz` 검색 후 지우고 본문 복귀 | Jo Sevier 삽입. 없는 검색어에는 후보 없음 안내. 이후 본문 입력 가능 |
| 6 | 본문 끝에 커서를 놓고1초 쉰 뒤 영문 `X` 한 글자 입력→Undo→Redo→Undo. 이어 새 줄에 `되돌리기 검사` 입력, 해당 문구 선택→B로 모양 변경→Undo→Redo→Undo | X가 생김→없어짐→다시 생김→없어짐. 서식은 변경 전/후 모양으로 왕복하고 원문은 유지. 편집기를 닫지 않은 같은 세션에서 수행 |
| 7 | `사진 위 문장입니다.` 끝에서 Enter로 사진 자리 만들기→사진 도구→Choose from library→Cancel. 다시 열어 시험 사진1개 선택 후 선택 사항 확인. 별도로 사진 도구→Search photos on Unsplash→검색창에 `sunset`→첫 결과 선택 | 취소 후 글 유지, 선택 사진 표시. OS 사진이 없으면 `7번 OS 사진 없음`으로 기록하고 Unsplash 부분 진행. 권한창이 있으면 거절 후 본문 복귀/재시도도 확인하며, 거절 뒤 OS 설정이 필요하면 해당 상태 기록 |
| 8 | Unsplash 사진이 `사진 위 문장입니다.`와 `사진 아래 문장입니다.` 사이에 있는지 확인. 사진을 눌러 녹색 테두리/× 표시→×→Undo | 위아래 문장은 남고 사진만 사라졌다 돌아옴 |
| 9 | 상단 …→Select across photos. `사진 위 문장입니다.` 시작부터 사진 아래 문장 끝까지 손잡이로 선택→OS 메뉴 Cut→Undo→Redo→Undo. 상단 …→Finish photo selection→사진 한 번 누르기 | 두 문장+사진이 잘렸다 복원되는 순서. 최종 사진/글 복원, 종료 후 다시 녹색 테두리/×로 사진 선택 가능. 미리보기 팝업은 필수 아님 |
| 10 | 상단 Saved 확인→Close→하단 Profile→Stories→Drafts→`iOS 통합 검사 01`로 시작하는 초안. 내용 확인 후 끝에 `재개 후에도 입력됩니다.` 입력 | 제목·사과 서식·링크·Jo Sevier·사진·위아래 문장 유지, 새 문장 입력·Saved 가능 |
| 11 | Next→Add topics→`Technology` 검색/선택→뒤로 취소. 다시 선택/Save. Publication 선택창에서 보이는 항목 선택 후 취소. Unlisted 켰다 다시 끄기→Publish now→Profile/Stories의 같은 제목 열기 | 취소한 토픽/Publication은 반영되지 않고 Save한 토픽은 반영. Unlisted 원래 상태. 발행 글1개에 본문·사진·서식 유지 |
| 12 | 발행 글 첫 줄 `사과` 길게 눌러 손잡이로 `오늘은 사과를 먹었습니다.` 전체 선택→앱 메뉴 Copy. 새 시험 초안 본문에 Paste해 비교하고 Close. 같은 발행 글로 돌아와 중간·끝 문장에서도 선택/손잡이 이동→선택 밖 여백 누르기 | 복사 문장이 원문과 같고 읽기 원문은 불변. 세 위치에서 메뉴·손잡이 접근 가능, 바깥 터치로 해제. 새 시험 초안과 발행 글을 혼동하지 않음 |
| 13 | 읽기 본문의 `Select across paragraphs` 버튼 열기. 선택 창에서 첫 문장 시작~둘째 문장 끝을 길게 눌러 선택→Done→Highlight. 강조를 다시 눌러 Remove highlight. 같은 범위를 다시 Highlight해 남기기 | 첫째/둘째 문장과 사이 줄바꿈이 포함된 강조 생성·제거·재생성. 사진을 가로지르는 읽기 선택은 이 검사 대상 아님 |
| 14 | 발행 글의 `사과` 선택→Respond→아무 입력 없이 닫기. 다시 같은 구절 Respond→`iOS 응답 검사 01` 입력→전송 화살표→닫기/재진입 | 첫 취소에는 새 응답 없음. 인용이 사과이고 `iOS 응답 검사 01`이1개만 표시 |
| 15 | Home 첫 기존 기사 열기→본문의 짧은 구절 선택→Share→카드에 선택 구절/기사 제목 확인→×. 다시 공유에서 Share via…→iOS 공유창 닫기 | 카드와 선택 구절 일치, 공유창 취소 후 기사 복귀. 대상 앱으로 실제 전송할 필요 없음 |
| 16 | 하단 돋보기→`brain` 입력/Stories→검색 글 열기/뒤로. `Jo`/People로 사람 결과 확인. `zzzzzz`/Stories→검색어 지우기 | 기사 복귀 후 brain 유지, Jo는 사람 결과, zzzzzz는 빈 결과 안내, 지우면 초기 화면 |
| 17 | 검색어 `Life`/Topics→Life 토픽→Follow→뒤로→같은 토픽 재진입→추천 글 `How Much Time Do We Have Before the Atlantic Ocean’s Collapse?` 열기/뒤로→Following을 눌러 해제→재진입 | 같은 토픽 팔로우 유지·해제 유지, 추천 글과 복귀 정상. 시작 시 팔로우 중이었다면 시험 후 원상 복원 |
| 18 | Home 첫 글의 작성자 `Kris Gage`→Follow→옵션이 열리면 닫기→뒤로/같은 작성자 재진입→Following/Unfollow | Kris Gage의 상태 유지·해제. 다른 작성자까지 함께 바뀌지 않음 |
| 19 | Library→New list→이름 `iOS 검사 목록`, 설명 `아이폰 저장 확인` 입력/Cancel. 다시 같은 값/Create. Home 첫 글·두 번째 글 각각 저장 아이콘→Save to→이 목록 체크/Done | 취소 직후에는 목록 없음. 생성 후 목록1개, 그 안에 서로 다른 두 기사 |
| 20 | iOS 검사 목록→…→Edit list info→이름 `iOS 검사 목록 수정`/Save. Reorder items에서 두 번째 글을 첫 번째로 끌기/Cancel→다시 끌기/Done→나갔다 재진입 | 이름 변경, Cancel은 원래 순서, Done은 바뀐 순서 유지 |
| 21 | `iOS 검사 목록 수정`의 …→Delete list→×로 취소. 목록이 남았는지 보고 다시 Delete list→Delete | 첫 취소는 목록 유지, 확정은 시험 목록만 삭제. Home의 원래 두 기사는 그대로 |
| 22 | Library의 가로 탭을 밀어 Highlighted→13번 첫째/둘째 구절 열기. Reading history→방금 읽은 기사 열기 | 올바른 발행 글/구절과 최근 기사로 연결 |
| 23 | Profile→Edit your profile→Short bio 원래 값 메모→끝에 ` iOS 검사`/Cancel→재진입. 다시 추가/Save→About 확인→원래 값/Save | Cancel은 원래 값, Save는 문구 반영, 마지막에는 원래 소개 복원 |
| 24 | Home 종→표시된 알림1개→뒤로. Profile 톱니→Push notifications→Highlights 값을 변경→나갔다 재진입→원래 값. Email notifications도 보이는 항목1개를 같은 방식으로 변경/복원 | 대상 또는 열 수 없는 사유 표시, 선택값 재진입 유지/복원. 실제 푸시/메일 수신 여부와 구분 |
| 25 | Home 기존 기사→Listen→Pause/Play→미니 플레이어 눌러 확장→속도에서 다른 값 선택/×→재진입→같은 값/Done→축소/닫기 | 취소는 이전 속도, Done은 선택한 속도. 재생/정지·확장/축소 상태 연결. 현재 무음 mock이므로 무음 자체는 이상 아님 |
| 26 | Profile 톱니→Membership and payment→Pay monthly 선택→Pay annually 선택→×→재진입 | 기간 선택 표시가 바뀌고 닫기 가능. 선택만으로 계정 플랜 변경 없음. Select/결제 진행은 생략 |
| 27 | Profile→View stats→이전 달→다음 달→그래프 날짜 하나→Latest/Views/Reads 각각 선택→뒤로 | 월/선택 날짜/정렬 표시와 목록 조작 가능.0·미집계·빈 목록은 값 그대로 기록 |
| 28 | Library→Digest→위쪽 날짜→다른 날짜/Done→기사 하나 열기/뒤로. 톱니→Frequency→현재와 다른 Daily 또는 Weekly/Done→닫기/재진입→원래 값 복원 | 선택 날짜·기사 연결, Frequency 유지/복원. 날짜/기사가 없으면 확인 불가로 기록 |
| 29 | Library→기사가 있는 Reading list→다운로드 화살표→완료 대기→기사별 표시 확인→기사 열기/뒤로→같은 다운로드 화살표 다시 누르기 | 완료 시 회색 채움, 제거 시 빈 원. 기사 수/제목 유지. 멤버십 요구는 닫고 확인 불가로 기록 |
| 30 | Profile 톱니→Appearance→Dark→Home 연필로 새 초안 `다크 검사`→본문 `다크에서도 커서가 보입니다.` 입력→문단 인용 적용→키보드 닫기/열기→Saved/Close | 글자·녹색 커서·인용선·도구의 활성/비활성 식별, 키보드 위 조작 가능 |
| 31 | Home 기존 기사→…→Display settings…→Appearance/Dark→닫기→저장→Save to→Create new list…→이름 `다크 목록 검사`/Cancel | 창 제목·목록명·체크·Done·입력/취소 버튼 식별, 취소 후 새 목록 없음 |
| 32 | 같은 기사→…→Display settings…→큰 A를 눌러200%→닫기→제목부터 끝까지 스크롤→다시 설정/Font family 열기/닫기 | 큰 글자가 화면 폭에 맞게 줄바꿈. 뒤로/…/저장/응답과 설정 항목이 가려 조작 불가하지 않음 |
| 33 | 시뮬레이터 안 설정→손쉬운 사용→디스플레이 및 텍스트 크기→더 큰 텍스트에서 슬라이더를 오른쪽으로 이동→앱 복귀→Home·새 편집기·Library·앱 설정 확인. 끝에 OS 글자·앱 Appearance·기사 Appearance·기사 글자 크기를 원래 값으로 복원 | 시스템 큰 글자 조건에서도 헤더/입력/버튼이 겹치거나 잘려 접근 불가하지 않음. 기사200%와 별도 결과 기록. [Apple 안내](https://support.apple.com/ko-kr/guide/iphone/iph3c076905a/27/ios/27) |
| 34 | 모든 검사 뒤 Profile 톱니→Sign out→확인. Home 첫 기사 저장→로그인창 ×→다시 저장→Sign in with Google | 취소하면 기사 복귀·비로그인 저장 보호. 모의 로그인 후 개인 기능 접근. 온보딩이 이어지면 완료/닫기 후 원래 행동 재시도 |

번호별 `정상 / 이상: 화면·조작·실제 결과 / 확인 불가: 이유`로 결과를 받는다. 일부 하위 조작만 실행했다면 번호 전체 통과로 기록하지 않는다. 확인할 메뉴가 없거나 시뮬레이터 제약이 있으면 해당 항목을 표시하고 독립적인 다음 항목을 계속한다. 이 목록 이후 에이전트가 결함 수정·관련 재확인과 기존 원본/지원 범위 근거 대조를 맡아 iOS 결과를5·6단계에 연결한 뒤7단계 산출물로 진행한다. 사용자 조작 통과를200화면 전수 동일성·실제 서비스 연동 완료로 확대하지 않는다.

<a id="ios-first-launch-20261128"></a>

## Xcode·iOS 시뮬레이터 준비와 첫 실행 — 2026-11-28

현재 코드 기준은 `0249228`이며 아래 iOS 설정·의존성 변경을 추가했다. 사용자 요청에 따라 기존 Expo 앱의 iOS 개발 환경을 준비했다. 별도의 새 Xcode 앱 프로젝트를 만들거나 Android 검사를 다시 시작하지 않았다.

| 항목 | 실제 확인 결과 |
| --- | --- |
| Mac·OS | Mac14,2 / arm64 / 16GiB, macOS Tahoe 26.7.3 / 25G342 |
| Xcode | 27.2 / 27B52. 초기 설정 완료 후 `xcodebuild -checkFirstLaunchStatus` exit 0 |
| 개발 도구 선택 | 사용자 Mac의 관리자 인증 후 `/Applications/Xcode.app/Contents/Developer`로 선택; `xcode-select -p` 확인 |
| iOS 런타임 | iOS 27.2 / **24B8117**, arm64. `simctl`에서 Ready·isAvailable 확인 |
| 시뮬레이터 | `Kostolany iPhone 15`, UDID `6B92F3CD-DA64-4D34-9B9B-5C2D1E96DAA0`. 생성·최초 부팅 완료, Device Hub에서 열기 |
| 화면 조건 | 세로 1179×2556px 캡처, OS appearance `light`, content_size `large`(기본 범주). 소프트웨어 키보드·기사 글자 크기·safe inset 수치는 아직 미검증 |
| 빌드 도구 | Node 24.18.0 경로를 명시해서 사용. 패키지 설치·검사는 npm 10.9.0, CocoaPods 1.17.0 사용 |
| 앱 | Expo 57.0.33 / React Native 0.86.3, Debug·iPhoneSimulator, bundle ID `com.kostolany.mobile`, 최소 iOS 16.4 |
| 로컬 산출물 | 무시되는 `FE/ios/`와 `FE/.cache/ios-build/Kostolany.app`. 원본 자산과 기존 TS 화면·아이콘은 변경하지 않음 |
| Metro | `http://127.0.0.1:8081`, `/status`의 `packager-status:running` 확인 |

**다운로드 창의 취소 표시:** 에이전트가 시작한 추가 CLI 다운로드 `xcodebuild -downloadPlatform iOS -buildVersion 27.2`는 다른 빌드 `24B91016s`를 받았다. 이미 설치된 `24B8117`의 사용 가능 상태를 확인한 뒤 추가 다운로드 프로세스만 중단해 exit 70 / `Download was cancelled`가 남았다. 사용자 화면의 빨간 실패 행은 이 취소 이력이며, 사용 중인 `24B8117`의 설치 실패가 아니다. 추가 빌드 다운로드를 성공으로 기록하지 않는다.

사용자의 잔여 파일 확인 요청 후 `DVTDownloads`·시스템 `AssetsV2/downloadDir`·CoreSimulator 임시/Inbox 폴더에서 디스크 사용량 0B를 확인했다. 등록된 런타임은 정상 `24B8117` 한 개이며 약 7.8GB의 실제 asset도 Info.plist의 Build가 일치했다. 확인한 위치에서 취소 건의 대용량 잔여 파일은 발견하지 못했고 삭제 작업은 하지 않았다. 이후 사용자가 첨부한 Device Hub 화면에서도 앱 Home 표시를 확인했다. 추가 `iPhone 18 Pro` 기기 삭제 가능 여부를 안내했지만 실제 삭제를 수행하거나 완료됐다고 판정하지 않았다.

**첫 실행 결함과 수정:** 최초 native 빌드는 오류 0·경고 4로 성공하고 설치·launch 명령도 exit 0이었지만 프로세스가 곧 종료됐다. 실제 캡처는 앱 화면이 아닌 SpringBoard였다. 로컬 crash report `~/Library/Logs/DiagnosticReports/Kostolany-2026-11-28-180811.ips`의 `EXC_BREAKPOINT/SIGTRAP`과 `___UIApplicationEvaluateRuntimeIssueForNoSceneLifecycleAdoption_block_invoke`를 확인했다. 빌드나 launch 명령 성공을 앱 실행 성공으로 간주하지 않았다.

[Expo의 SDK 57·Xcode 27 공식 안내](https://github.com/expo/fyi/blob/main/ios-scene-lifecycle.md#staying-on-sdk-57-with-xcode-27)에 따라 `expo-build-properties` 57.0.24와 `ios.enableSceneSupport: true`를 추가했다. `FE/app.json`에는 Android와 같은 iOS bundle identifier도 명시했다. 기존 Expo/RN 버전은 유지하고 `prebuild --platform ios --no-install --no-clean --skip-dependency-update react,react-native`로 기존 native 프로젝트에 적용했다. 생성된 AppDelegate의 `ExpoReactNativeFactoryProvider`와 Info.plist의 `UIApplicationSceneManifest`·`EXExpoAppSceneDelegate`를 확인했다. 수동 Swift 구현이나 native 폴더 전체 삭제는 하지 않았다. CocoaPods 재설치도 exit 0으로 완료했다(102 dependencies / 101 pods).

재현 명령은 `FE`에서 프로젝트 Node 경로를 사용한다. 빌드 완료 후 같은 시뮬레이터에 설치하며 기존 기기를 지우지 않는다.

```sh
export PATH="/Users/jaegeunsong/.local/share/fnm/node-versions/v24.18.0/installation/bin:/opt/homebrew/bin:$PATH"
CI=1 EXPO_NO_TELEMETRY=1 node node_modules/expo/bin/cli run:ios --device generic --configuration Debug --no-install --no-bundler --output .cache/ios-build
EXPO_NO_TELEMETRY=1 node node_modules/expo/bin/cli start --dev-client --localhost --port 8081
```

**수정 후 실제 결과:** 두 번째 native 빌드는 `Build Succeeded`·exit 0으로 완료했고 Expo CLI 요약은 오류 0·경고 4였다. 이 요약의 경고는 `expo-media-library` 생성 헤더 매크로이며, 원본 `.expo/xcodebuild.log`에는 SVG/screens 등 의존성 컴파일·Swift module의 CloudKit 타입 문맥·빌드 스크립트 관련 경고도 있다. 전체 원본 로그의 경고가 4개뿐이거나 무경고 빌드라고 하지 않으며 vendor 파일은 수정하지 않았다. 같은 기기에 `simctl install` 후 `simctl launch`로 PID 66980을 실행했다. Metro는 `iOS Bundled 8596ms index.ts (1630 modules)`를 출력했고, 1분 50초 뒤 프로세스 유지와 실제 **Home / For you 피드·사진·하단4개 탭·글쓰기 버튼** 표시를 확인했다. 설치/launch 명령 성공과 실제 화면 확인을 모두 갖춘 첫 실행 결과다. 탭·편집기 조작이나 원본과 픽셀 비교한 결과는 아니다.

캡처는 `simctl io ... screenshot`으로 생성해 직접 열어 확인했다. 원본 크기 1179×2556px이며 이미지 보정 없이 OS 임시 폴더 `/var/folders/jg/zn9h2_f91nxfpwz9hzpkqcv80000gn/T/kostolany-ios-check-vf3trkbm/`의 `first-launch.png`(수정 전 SpringBoard), `scene-fix-launch.png`(수정 후 번들 로딩), `scene-fix-ready.png`(Home)에만 남겼다. 새 캡처·로그·검사 도구를 Git 추적 파일로 추가하지 않았다. Device Hub는 `devices://device/open?id=6B92F3CD-DA64-4D34-9B9B-5C2D1E96DAA0`로 열었고 앱·Metro를 실행 상태로 유지했다.

타입 검사와 전체 lint는 각각 exit 0으로 통과했다. `expo install --check`는 기존 5개 패키지의 패치 업데이트 권고로 exit 1이었다: `@expo/metro-runtime` 57.0.18→~57.0.19, `expo` 57.0.33→~57.0.34, `expo-image-manipulator` 57.0.22→~57.0.23, `expo-image-picker` 57.0.21→~57.0.22, `expo-notifications` 57.0.25→~57.0.26. 새 plugin은 이 목록에 없으며 기존 패키지를 일괄 갱신하지 않았다. 앱 기능의 Jest 검사는 이번 native 시작 설정 변경에서 새로 실행하지 않았다. 새 JSON 설정·추가 문서 링크·`git diff --check`도 확인했다.

현재는 **iOS 1단계 진행 중 — 환경·첫 Home 화면 확인 완료**다. 이 결과만으로 [8개 검사 묶음](MEDIUM_PARITY/EXECUTION_PLAN.md#ios-checklist-20261127)이나 기존31개 기능 시나리오를 통과 처리하지 않는다. 다음은 기본 화면 이동·편집기 열기를 확인하고 기존 iOS 순서에 따라 입력/선택/저장/발행 등을 검사하는 것이다. 실제 OAuth·결제·서버 저장·실기기·원본 전수 동일성 및7단계 설계는 이번 준비 범위에 포함하지 않는다.

**후속 커밋 요청·첫 사용자 확인 안내:** 사용자가 현재 변경의 로컬 커밋과 다음 조작 안내를 요청했다. `FE/app.json`·`FE/package.json`·`FE/package-lock.json`·이 문서·`MEDIUM_PARITY/EXECUTION_PLAN.md`의5파일을 대상으로 하며 사용자 첨부 `image.png`는 제외한다. 실제 커밋 식별자·성공 여부는 Git 이력을 따른다. push는 요청 범위에 포함하지 않는다. 이미 검증한 앱 설정은 그대로이며 이번에는 변경 검토·문서/공백 검사를 수행하고 빌드·타입·lint를 반복하지 않는다.

첫 확인은 기존8개 검사 묶음 중1번의 다음4개 조작이다. 로그인 창이 나오면 `Sign in with Google`로 모의 로그인하고 필요하면 원래 버튼을 다시 누른다. 실제 Google 계정 입력은 필요 없다.

1. 하단 Home → 검색 → 라이브러리 → 프로필 → Home으로 이동한다.
2. Home의 글 하나를 열어 위아래로 스크롤하고 앱의 뒤로가기로 Home에 복귀한다.
3. 글의 저장할 목록 `Save to` 창을 열었다가 닫는다.
4. Home의 초록 글쓰기 버튼으로 빈 편집기를 열고 제목·본문을 각각 터치해 포커스를 확인한 뒤 `Close`로 복귀한다.

이동·복귀 가능 여부와 상하단 버튼 가림/잘림·겹침·종료를 확인한다. 소프트웨어 키보드 표시 여부도 보고받되 한글 조합·긴 본문·키보드 회피의 상세 검사는 다음 묶음2에서 수행한다. 이4개는 당시 안내 상태였으며, 이후 사용자 정상 동작 보고와 표시 결함 수정 결과는 [최신 기록](#ios-editor-auth-fix-20261128)에 반영했다. 이후 입력/서식/사진/저장·발행/읽기/나머지 흐름/화면 조건의 기존 순서를 유지한다.

<a id="ios-mac-preparation-20261128"></a>

## Mac 준비 결과와 재부팅 후 재개 순서 — 2026-11-28

사용자가 현재 Mac에서 iOS 환경 준비를 진행하도록 요청했다. 확인한 FE 기준 commit은 `4b3e8d7`이며 작업 시작과 설치 파일 준비 직후 Git 변경 사항은 없었다. 이번 기록 외 FE 코드·의존성·원본 자산·Android 검사 결과는 변경하지 않았다.

| 항목 | 실제 확인 결과 |
| --- | --- |
| Mac | Mac14,2 / arm64 / 메모리 16GiB |
| OS | 준비 당시 Sonoma 14.2 / build 23C64 → 재부팅 후 `sw_vers`로 Tahoe 26.7.3 / build 25G342 확인 |
| 저장 공간 | 다운로드 전 Data 볼륨 여유 약 206GiB, 재부팅 후 확인 시 약 241GiB |
| Xcode·Simulator | 재부팅 후에도 Xcode 앱 미설치. `xcode-select -p`는 `/Library/Developer/CommandLineTools`, `xcrun simctl list devices available`은 도구를 찾지 못해 exit 72 |
| 준비 당시 Node | 기본 셸은 22.21.1. 프로젝트의 `.nvmrc`는 24.18.0이며 해당 바이너리는 `~/.local/share/fnm/node-versions/v24.18.0/installation/bin/node`에 설치되어 있음 |
| 준비 당시 CocoaPods | 당시 PATH에서 `pod`를 찾지 못함. Xcode 설치 후 다시 확인 |
| macOS 설치 파일 | `softwareupdate --fetch-full-installer --full-installer-version 26.7.3`이 `Install finished successfully`, exit 0으로 종료. `/Applications/Install macOS Tahoe.app` 약 17GB와 실행 파일 존재, Apple 서명 정보 확인 |
| 전원·백업 | 다운로드 완료 시 배터리 전원 75%. 충전기 연결을 안내함. `tmutil latestbackup`은 백업 대상 마운트 실패로 최근 백업 여부를 확인하지 못함 |

[Expo SDK 57 공식 지원표](https://docs.expo.dev/versions/v57.0.0/)의 Xcode 26.4 이상 요구와 [Apple의 Xcode/macOS 지원 범위](https://developer.apple.com/xcode/system-requirements/)를 확인해, 이 Mac의 공식 설치 목록에 있는 Tahoe 26.7.3을 준비했다. `softwareupdate`의 전체 설치 파일 다운로드와 실제 OS 설치·재부팅은 별개다. 다운로드 완료를 OS 업데이트나 iOS 실행 통과로 기록하지 않는다.

설치 파일 준비 후 `open '/Applications/Install macOS Tahoe.app'`이 exit 0으로 종료했고 `InstallAssistant`와 해당 설치 앱의 `osinstallersetupd` 프로세스 실행을 확인했다. 에이전트의 직접 조작은 설치 앱 실행까지이며, 이후 사용자가 설치 진행을 마치고 재시동 안내가 표시된다고 보고했다. 사용자 보고와 재부팅 후 실제 OS 버전 확인을 구분한다. 충전기 연결·열린 작업 저장 후 설치 앱의 재시동 안내를 따르도록 안내했다.

**재부팅 후 확인:** 사용자의 재시동 완료 보고 후 위 OS 버전·빌드, 여유 공간, Xcode 개발 도구 선택과 `simctl` 미설치를 직접 확인했다. Git은 `3f3eb4a` 커밋 이후 변경 없는 상태였고 원격 추적 브랜치보다 로컬 1커밋 앞서 있었다. Xcode 공식 App Store 페이지를 여는 명령이 exit 0으로 종료했다. Xcode 다운로드·설치 완료나 시뮬레이터 실행은 아직 확인하지 않았다.

다음 순서로 재개한다.

1. [공식 App Store의 Xcode](https://apps.apple.com/kr/app/xcode/id497799835)에서 설치를 진행한다. 계정·관리자 인증이 필요하면 Mac 화면에 직접 입력하며 채팅으로 받지 않는다.
2. Xcode 설치 후 개발 도구 선택·초기 설정과 iOS Simulator 런타임 설치를 진행하고, `xcodebuild -version` 및 `xcrun simctl list`로 실제 준비 상태를 확인한다. CocoaPods 준비 상태도 확인한다.
3. FE 명령에는 프로젝트 Node 24.18.0을 사용한다. iOS bundle identifier·config plugin·생성될 native 프로젝트 상태를 확인하고 현재 FE의 iOS 개발 빌드를 생성·실행한다. 기존 native 파일이 생겨 있다면 확인 없이 `prebuild --clean`을 실행하지 않는다.
4. 사용한 빌드·OS·시뮬레이터·화면/키보드 조건과 첫 실행 결과를 이 문서에 추가한다. 이후 기존 1~6단계 및 [8개 검사 묶음](MEDIUM_PARITY/EXECUTION_PLAN.md#ios-checklist-20261127)에 따라 Android에서 확인한 항목을 iOS에서 확인·보완하고, 6단계 근거 갱신 후 7단계로 진행한다.

에이전트가 직접 확인한 범위는 환경 조사·macOS 설치 파일 준비·설치 앱 실행·재부팅 후 업데이트된 OS 확인까지다. iOS 개발 빌드·시뮬레이터 실행·화면/입력 검증 및 7단계 설계는 미착수다. 이번 OS 준비 작업에서 앱 자동 테스트를 새로 실행하지 않았다.

<a id="emulator-acceptance-20261127"></a>

## 사용자 최종 확인·에뮬레이터 검증 기준 확정 — 2026-11-27

사용자가 “지금 너가 말한거 전부 다 했어. 내가 직접 다 확인했어. 애뮬레이터로 충분해”라고 확인했다. 기존31개와 이후 안내한 변경 부분/조작까지 사용자 확인 완료로 기록한다. 추가 항목의 개별 개수나 확인한 빌드/기기를 추정해 새 통과 수치를 만들지 않는다. 이번 근거는 사용자 보고이며 에이전트가 같은 검사를 다시 실행한 결과가 아니다.

- 현재 작업의 실행 수용 기준은 Android 에뮬레이터로 확정한다. 실제 휴대폰·Mac·iOS 추가 검증은 필수 완료 조건에서 제외하며 사용자에게 요구하지 않는다. 기존의 실제 iOS/휴대폰 미실행 사실은 이력으로 유지한다.
- 3·4단계에서 안내한 현 구현 범위의 조작/화면 확인은 완료로 수용한다.5단계 종합 검증도 사용자가 확정한 에뮬레이터 기준으로 마무리한다. 같은31개 검사나 이후 안내 항목을 반복 요청하지 않는다.
- 알려진 차이/미지원과 사용자 보류는 그대로 남긴다. 읽기 사진 경계 선택을 구현 완료로 바꾸거나 원본200화면/63흐름/273단계 전수 동일성이 검증됐다고 확대하지 않는다. 현재 아이콘 변경 금지·Android 기본 선택 메뉴 제거 보류를 유지한다.
- 다음은 에이전트 담당6단계 전수 완료 판정이다. 기존 코드/원본/검증 결과를 연결해 완료·차이·미확인을 정리하고, 이후7단계 공식 기능 확인→요구사항·DB·API 설계로 진행한다. 문서 연결 작업을 새로운 사용자 검사 대기로 만들지 않는다.

이 최신 결정은 아래 기록의 실기기/iOS 필수 대기와3단계 재확인 안내보다 우선한다. 이번에는 문서만 갱신했으며 앱 실행·Reload·데이터 변경·새 테스트는 수행하지 않았다. 직전 기록의 HMR 중지 상태와 이번 사용자 확인 보고를 구분하고 확인 빌드를 임의로 특정하지 않는다.

<a id="mention-layout-native-20261127"></a>

## S196 멘션 후보 검증과 2단계 종료 — 2026-11-27

[멘션 보정](FE_COMMON_DESIGN_02_RESULT.md#mention-layout-20261127)과 [2단계 종료 판정/남은 차이](FE_COMMON_DESIGN_02_RESULT.md#stage-2-closeout-20261127)를 따른다. 사용자5556은 JS HMR 중지·PID3015를 유지하고 `kostolany_before_mentions_20261127` 체크포인트를 저장했다. 사용자 메모리 초안/앱/Metro는 재시작하거나 검사 내용으로 덮어쓰지 않았다.

- 별도5558/Kostolany_Asset_Check를 이전 사진 선택창 체크포인트로 시작했다. 부팅 완료 전에 앱 실행이 한 번 실패했으나 sys.boot_completed=1 확인 후 기존 설치 앱을 정상 실행했다. 모의 Google 로그인→빈 편집기→본문 `@samlee` 실제 입력으로 원본과 같은3후보를 열었다. 초기 이름/핸들 크기와 아바타 아래까지 이어진 선, 후보 아래 Undo/Redo 줄을 확인했다.
- Light·OS1.0에서 후보3행은 각각48dp, 패널은 y1188..1623px로 Gboard 위에 붙었다. 이름x156px·핸들x337px,32dp 아바타·이름 시작점부터의 선을 확인했다. 원본은1179×2556을393비교 폭으로 환산했으며 이번 실제390×844/density480과 원본 iOS 키보드의 차이는 유지한다. 후보 패널의 상대 간격을 대조했고 전체 편집기 동일 스크롤 캡처로 주장하지 않는다.
- 제목/문장은 세션의 공개 edit로 원본 내용을 준비했다. `Sam Lee @sam.lee`를 실제 터치해 `mention-sam-lee`/start139/end146, Undo→후보 복귀→`LI Sam @samlee-hk`를 눌러 `mention-samlee-hk`/start139/end145를 확인했다. 후보 종료 후 Undo/Redo·기존 도구가 복귀했다. 동명이인을 표시 이름만으로 저장하지 않았다.
- OS font_scale2.0/야간 모드는5558에만 적용했다. 앱 메모리가 초기화돼 새 모의 로그인/빈 편집기에서 `@samlee`를 입력했다. Dark에서3후보의 확대된 이름/전체 핸들과 키보드 바로 위 배치를 확인했다. 같은 이름의 `sam.lee` 선택→`Mentions final` 제목 입력→Close→Write a story→더보기→Drafts→초안 재개 후 body `Sam Lee `, target `mention-sam-lee`/handle `sam.lee`, start0/end7, schemaVersion3/version22가 보존됐다. 새 편집 세션의 Undo 이력은 기존 정책대로 초기화됐다. 이 결과는 원본 없는 Dark/OS확대의 구현 확인이고 실제 iOS/휴대폰 검증이 아니다.
- 자동 검사는 기존 DraftsNavigation에 후보 중 이력 도구 숨김/선택 후 복귀를 보강했다. 수정 전 Android 대상1건 실패(다른4건은 이름 필터로 미실행), 수정 후 관련6 suites/26 tests 통과(52.523초, 실패/skip0). 마지막 수직 중앙 정렬 보정 후 타입·변경3파일 lint와 실제 화면을 확인했다. 기존 실패/재시도·빈 결과·늦은 조회·멘션 ID·저장/발행 검사는 유지한다.

검사 데이터는 별도5558에만 만들었다. 검증 후 OS1.0/야간 모드 해제로 복원하고 `kostolany_mentions_checked_20261127` 체크포인트 저장 후5558을 종료했다. 마지막 사용자5556 PID3015/font_scale1.0·Metro running 응답을 확인했다. 31개 사용자 통과를 유지하며 같은 검사를 반복 요청하지 않는다.2단계는 공통 디자인 보정/미해결 차이 정리 기준으로 종료하고 다음은3단계의 기존 핵심 흐름 근거와 사진 경계/OS 선택 지원 계약 판정이다. 사용자5556에는 변경을 자동 적용하지 않았으며 Reload로 메모리 데이터를 초기화하지 않는다.

<a id="photo-picker-layout-native-20261127"></a>

## S087 사진 선택창의 Android 확인 — 2026-11-27 후속

[변경·원본 비교·남은 차이](FE_COMMON_DESIGN_02_RESULT.md#photo-picker-layout-20261127). 사용자5556은 체크포인트 `kostolany_before_photo_picker_layout_20261127`을 저장했고 JS HMR 중지·앱 PID3015·Metro8081을 유지했다. Reload/재시작/사용자 초안 변경 없이 검사했으며 이 세션에 새 코드가 반영됐다고 하지 않는다.

- 별도5558/Kostolany_Asset_Check를 이전 체크포인트로 시작한 뒤 앱을 새로 열었다. 모의 Google 로그인→빈 편집기→이미지 삽입→Unsplash로 진입했다. Light·OS1.0·빈 검색·맨 위·키보드 닫힘의 원본과 구현을 메모리 이미지/실제 접근성 bounds로 대조했다.
- 수정 전 첫 사진 y713px, 최종578px였다. 좌우48px·열간48px·카드513px 폭을 확인했다. 최종 시트 y200px·제목 중심584.5px·검색 터치1074×144px이다. 원본1179px를393비교 폭으로 환산한 값과 실제1170px/390dp 화면의 차이를 구분한다.
- 중간 `flex` 배치에서 검색 키보드가 시트를 아래로 밀어 가리는 회귀를 실제 실행에서 발견했다. 바깥 시트/내부 키보드 회피를 분리한 최종 코드에서는 키보드 유무와 관계없이 상단 y200px를 유지했다. 자동 테스트 통과만으로 키보드 검증을 대신하지 않았다.
- `lake`를 실제 키보드 입력으로 검색해 Philipp·Ahmet2개 결과를 확인했다. 키보드를 연 채 Back→소스 메뉴→Unsplash 재진입 시 검색이 빈값으로 초기화됐다. `nomatchzz` 빈 상태→Cancel→편집기 복귀, 다시 `lake`→Philipp 사진을 한 번 눌러 삽입하는 흐름을 확인했다. 세션 조회에서 schemaVersion3/version1·`reference-philipp`/516×264/credit Philipp/offset0을 확인했다.
- 별도5558만 OS font_scale2.0/야간 모드로 변경했다. 앱 메모리가 초기화돼 새 모의 로그인/빈 편집기로 확인했다. 제목은 별도 상단 행으로 이동하고 Cancel/Back/검색이 겹치지 않았다. 검색창의 실제 높이는61dp로 늘었다. 키보드 열린 검색 결과와 끝 안내까지 스크롤 가능했고 OS Back1회는 키보드, 다음1회는 사진창을 닫았다. 이후 font_scale1.0/야간 모드 해제로 복원했다. 원본 없는 Dark/OS확대를 시각 동일성이나 실제 휴대폰 검증으로 기록하지 않는다.
- 최종 타입·단일 변경 TSX lint·관련4 suites/30 tests가 통과했다(50.02초, 실패/skip0). 기존 검색 역전/오류/권한/lease·삽입/초안 이동 검사는 유지했다. 이번 실제 camera/library 권한·웹·iOS 실행은 수행하지 않았다. 새 자산/캡처/로그/도구 파일은 만들지 않았다.

검사 후 별도5558은 `kostolany_photo_picker_checked_20261127` 체크포인트를 저장하고 종료했다. 사용자5556의 PID3015·font_scale1.0과 Metro 응답을 마지막으로 확인했다. 31개 사용자 통과와 기존 검사 데이터는 유지한다. 추가 사용자 검사 대기는 만들지 않으며 다음은 S196 후보 배치다. 사용자5556의 표시 갱신은 메모리 초안 보존 방식을 먼저 정해야 하므로 이번 실행에서 Reload하지 않는다.

<a id="reader-layout-native-20261127"></a>

## 기사 상단·표지 설명의 Android 확인 — 2026-11-27 후속

[보정 범위·원본 수치·검증·잔여](FE_COMMON_DESIGN_02_RESULT.md#reader-layout-20261127). 사용자5556은 체크포인트 `kostolany_before_reader_layout_20261127`을 저장하고 JS HMR 비활성화를 유지했다. 앱 PID3015·Metro를 재시작하지 않았으며 사용자 데이터/초안에 검사 내용을 쓰지 않았다. 사용자 세션에는 이번 변경이 반영되지 않는다.

- 별도5558/Kostolany_Asset_Check를 지난 체크포인트로 시작한 뒤 앱을 새로 열었다. 원본 brain과 같은 검색 결과로 들어가 Light100%·Dark120%의 날짜/작가/Follow·표지 설명을 메모리 이미지로 대조했다. 입력/선택 코드는 이번에 변경하지 않았다.
- Follow 시각 폭75→67dp, 실제 접근성 bounds의 터치 영역72×48dp를 확인했다. Light100% 날짜 끝→작가 글자 시작은 기존77px에서95px로 바뀌었고 원본은97px였다. 설명 글자 폭은507→549px, 원본554px였다. 이 물리 픽셀 수치를 전체 화면 동일성이나 원본 DPR 확정으로 해석하지 않는다.
- 로그아웃 Follow→로그인 닫기→원래 기사 복귀, 다시 모의 Google 로그인 후 Follow→Following 메뉴→닫기→다시 열기→Unfollow를 확인했다. 원래 Follow 표시로 돌아왔다. 별도 모의 계정 관계만 변경했다.
- 5558의 OS font_scale2.0 적용은 앱 메모리를 초기화했다. 새 로그아웃 상태에서 brain 기사100%를 열어 날짜·작가·Follow 표시, 스크롤 후 표지 설명의 두 줄 전체 표시를 확인했다. 이후1.0으로 복원했다. 사용자5556의 OS 설정에는 적용하지 않았으며 실제 휴대폰 접근성 검증은 아니다.
- 타입·변경3파일 lint·관련4 suites/18 tests가 통과했다. 기존31개 사용자 통과는 그대로 두고 같은 검사를 다시 요청하지 않는다. 실제 iOS·전수 완료·서체 동일성은 남는다.

<a id="dark-selection-native-20261127"></a>

## 다크·큰 글자와 선택 범위의 Android 확인 — 2026-11-27 후속

[변경·원본 대조·최종118 tests·남은 차이](FE_COMMON_DESIGN_02_RESULT.md#dark-selection-20261127). 사용자 `emulator-5556`의 체크포인트 `kostolany_before_dark_selection_20261127`을 저장하고 JS HMR 비활성화를 유지했다. 최종 확인에서도 앱 PID3015·OS font_scale1.0이 그대로였고 Metro/사용자 앱을 Reload하거나 사용자 초안을 변경하지 않았다. 해당 세션에는 새 코드가 자동 반영되지 않는다.

- 별도 `Kostolany_Asset_Check`/`emulator-5558`에서만 실행했다. 기존 스냅샷을 불러온 뒤 앱 프로세스는 없어 새 앱/모의 로그인으로 검사했다. 과거 별도 초안을 복구했다고 주장하지 않는다.
- 앱 Dark로 홈·라이브러리·프로필·편집기를 열고 원본3개 화면과 색상/표면을 대조했다. brain 기사120%에서 제목3줄·부제2줄을 확인했고, 제목/부제/멤버 표시 윤곽을 보정한 뒤 실제 다크 기사와 Save to를 확인했다. 기사200%와 메뉴 확인은 OS1.0에서 수행했다.
- OS font_scale2.0은5558에만 적용했다. 이 변경으로 별도 앱이 재시작되어 모의 로그인/검사 초안이 초기화됐다. 로그아웃 홈·love 기사100%·표시 설정의 줄바꿈과 Light→Dark를 확인한 후1.0으로 복원했다. 사용자 에뮬레이터와31개 통과 기록에는 영향이 없다. 대표7화면 전체 OS확대 검증으로 확대하지 않는다.
- 최초 재현은 `Quote before\n\nNormal after`의 quote/빈 quote/paragraph3블록을 native 공개 setValue로 입력한 검사 초안이다. 전체 선택0..26→굵게에서 수정 전에는 선택0..0, 수정 후에는0..26이었다. Undo/Redo 뒤에도 범위와 본문/블록을 확인했다. UI로 Philipp 사진을 삽입한 뒤 첫 본문 선택0..26의 서식/Undo/Redo에서도 이미지 ID·offset27을 유지했다.
- OS 확대 복원 후 새 별도 초안에 같은 본문/사진을 세션의 공개 edit로 준비하고 실제 버튼/OS 선택으로 검사했다. 사진 모드 전환의 기울임 전파는 순서만 바꾼 중간 코드에서 재현됐고, 기존 순서 및 최종 보완 코드와 대조했다. 최종 모드 진입 후 marks:[]·version1이 유지되고 Next/서식/Undo가 활성화됐다. 모드 진입 시 범위는0..0이므로 텍스트에서 다시 선택했다.
- 최종 연속 모드에서 전체 선택0..28→굵게(version2)→Undo/Redo(version4) 뒤 선택0..28·bold0..28·사진 `selection-photo`/offset27이 유지됐다. Cut(version5)로 본문/사진이 비고 Undo(version6)로 같은 사진 ID·본문·서식·선택이 돌아왔다. 커서14에서 굵게 해제 후 실제 키 입력X는 굵게 되지 않았으며 사진 offset이28로 이동했다. Undo로 원문/offset27을 복원했다.
- 모드 종료 후 제목을 `Final selection check`로 구분해 Close→Drafts→해당 초안 재개했다. version9·원문·5개 블록·bold0..28·사진 ID/516×264/offset27이 일치했다. 새로 연 초안의 커서는0..0이며 이전 선택을 저장/복원한 것으로 표시하지 않는다.
- 마지막 색상 조정 후 실제 brain120%·Dark·OS1.0 화면을 원본과 다시 나란히 열고 제목#ffffff·부제#e6e7e6의 주요 픽셀색을 확인했다. 이 재확인은 서체/간격/응답 수 차이를 해소한 것으로 확대하지 않는다.

타입 검사·변경4개 TS/TSX lint·18 suites/118 tests가 최종 통과했다. 테스트에는 포커스의 범위 축소, 실제 native 범위와 늦은 커서 불일치, 사진 끝의 텍스트 이벤트/조합 잠금/선택 수신을 포함한다. 네이티브 화면과 원본은 메모리에서만 열었고 새 캡처/로그/도구 파일을 만들지 않았다. 아이콘·기본 선택 메뉴·31개 사용자 통과를 유지하며 같은 검사 묶음을 사용자에게 요청하지 않는다. 실제 iOS/휴대폰·전수 완료 판정은 별도 잔여다.

<a id="quote-layout-native-20261127"></a>

## 인용/사진 간격과 빈 행의 Android 확인 — 2026-11-27 후속

[구현·최종72 tests·남은 차이](FE_COMMON_DESIGN_02_RESULT.md#quote-layout-20261127). 기존 사용자 `emulator-5556`의 체크포인트 `kostolany_before_quote_layout_20261127`을 저장하고 JS HMR 비활성화를 유지했다. 앱 PID3015·Metro를 재시작하지 않았고 사용자 초안에 검사 내용을 쓰지 않았다. 자동 갱신을 멈춘 사용자 세션에는 이번 코드/앞선 새 자산이 반영되지 않았다.

- 별도 `Kostolany_Asset_Check`/`emulator-5558`을 API36·1170×2532·density480·font_scale1.0·Light로 실행했다. 새 모의 로그인과 `The Silence between Notes` 초안에 원문/산·호수 사진을 넣어 S137/S183을 대조했다. 이 환경은 사용자 세션과 별도이며 실제 iOS/실기기가 아니다.
- 본문·인용·사진의 같은 콘텐츠에서 시작점/행간/사진 위 여백을 확인했다. 한글/영문 혼합 문단 붙여넣기와 인용→가운데 인용→일반 전환 중 빈 인용 행이 늘어나는 결함을 재현했다. native 입력 HTML을 메모리에서 대조하고 빈 인용의 br 표현으로 수정했다.
- 수정 후 `Quote before\n\nNormal after`와 사진을 대상으로 전체 선택→굵게→Undo→Redo→저장/재개에서 본문/블록/사진 ID·offset27이 유지됐다. 굵게/Redo 후 선택0 접힘은 별도 잔여로 기록하며 범위 유지 통과를 주장하지 않는다.
- S183 원문을 복원한 뒤 Select across photos에서 마지막 사진 뒤 빈 행 생략 때문에 Saving/버전 증가가 반복됨을 확인했다. native 텍스트와 저장 모델의 차이는 마지막 `\n`1개였다. 해당 차이의 재주입만 막은 후 version601·Saved가 유지됐다. 원인 확인용 런타임 관찰은 해제했으며 파일 로그/추적 코드는 남기지 않았다.
- 본문에 포커스→Ctrl+A로 native 범위0~140 선택→Cut에서 본문 빈 문자열/사진0개→Undo로 원문·사진 `image-1-1`/`reference-snow-lake`·1071×1188·offset139 복원→Finish photo selection→Close→Drafts 재개를 확인했다. 재개 후 version605와 원문/사진이 같았다. 재개 시 Undo 이력이 초기화되는 기존 세션 범위는 유지한다.

별도 검증 상태는 `kostolany_quote_layout_checked_20261127` AVD 체크포인트에 저장한 뒤 `emulator-5558`만 종료했다. 기존 사용자 에뮬레이터와 Metro는 유지한다. 이 체크포인트는 로컬 실행 상태이며 앱의 재시작 영속 저장 구현이 아니다.

이번 에이전트 검증을 기존31개 사용자 검사 수에 합산하지 않는다. 아이콘·Android 기본 선택 메뉴·실제 서비스 연결·native 의존성은 변경하지 않았다. 원본 글꼴/선 바깥 위치·선택 모드 사진 여백·실제 iOS/다크/큰 글자는 결과 문서의 잔여를 따른다.

<a id="reference-assets-native-20261127"></a>

## 사진·멘션 자산의 별도 Android 실행 — 2026-11-27 후속

[추가16 PNG·구현·한계](FE_COMMON_DESIGN_02_RESULT.md#editor-reference-assets-20261127)를 기존 사용자 메모리 세션과 분리해 검증했다. 아래 과거 자동 갱신 실패를 이번 실행 결과와 혼동하지 않는다.

- 작업 전 기존 `emulator-5556`의 `kostolany_before_assets_20261127` 체크포인트를 저장했다. native 개발 메뉴를 누르지 않고 런타임 HMR만 비활성화해 사진 공급부/공개 사용자 데이터 변경이 기존 provider를 초기화하지 않도록 했다. 사용자 앱·Metro를 재시작하지 않았다.
- 별도 `Kostolany_Asset_Check` AVD를 무창 실행하고 기존 debug APK·같은 Metro의 최신 JS/자산을 사용했다. 별도 사용자 데이터의 `emulator-5558`, API36·1170×2532px/density480·390×844dp·Light 환경이다. AVD 파일은 무시되는 로컬 `FE/.cache/avd`에만 있으며 새 도구/로그/화면 캡처 파일은 없다.
- 새 모의 로그인 후 사진7개 목록 순서/비율·작가명 중복 없음→산/호수 삽입→S183 원문 인용→Saved→Close→Drafts 재개에서 제목/본문/사진 보존을 직접 확인했다. 원본과 같은 제목2줄, 다른 인용문 줄바꿈·18dp 인용선 위치를 구분했다.
- 별도 새 초안의 `@samlee`에서 첫 후보 회색 원·LI Sam 강아지·Sam Lee 얼굴을 확인했다. `Sam Lee @sam.lee` 선택 후 후보가 닫히고 본문에 `Sam Lee `가 삽입됐다. 기존 사용자31개 검사 통과 수는 늘리거나 재검사 대기로 바꾸지 않는다.
- 검증 후 기존 사용자 앱의 PID3015와 Home의 기존 두 Viewed 표시가 유지되는 것을 확인했다. 이번 검사 내용은 사용자 초안에 쓰지 않았다. 이는 관찰된 세션 상태 보존이며 앱 재시작 영속 저장을 검증한 것은 아니다.

검증용 `emulator-5558`만 종료했다. 기존 사용자 에뮬레이터와 Metro는 유지하며 사용자 앱은 자동 갱신을 멈춘 이전 자산 묶음 상태다. 새 사진이 그 세션에 반영됐다고 안내하지 않는다. 사용자 데이터를 보존할 방법 없이 Reload/Fast Refresh 활성화/앱 재시작을 하지 않는다. 실제 iOS·실기기·다크/큰 글자 비교는 이번 실행 범위에 포함하지 않는다.

<a id="visual-refresh-recovery-20261127"></a>

## 시각 보정 중 자동 갱신과 부분 복구 — 2026-11-27

[대표7화면 비교·타이포3곳 보정](FE_COMMON_DESIGN_02_RESULT.md#representative-typography-20261127) 중 에이전트가 공통 글꼴 토큰을 시험 수정한 뒤 개발 자동 갱신으로 앱의 메모리 상태가 초기화됐다. Home의 Viewed와 Netflix 반응이 사라진 것을 직접 확인했다. native PID3015는 유지됐으며 앱 프로세스 재시작으로 단정하지 않는다. 사용자 검사 데이터를 보존하라는 요청을 지키지 못한 실행 실패다.

- 초기화된 상태를 별도 AVD 체크포인트 `kostolany_after_refresh_20261127`에 보존한 뒤 기존 `kostolany_icon_update_20261127` 체크포인트로 복구했다. 이는09:51:01에 저장된 상태이며 작업 시작 직전의 전체 백업은 아니다.
- 복구 후 로그인·Home의 두 Viewed 표시·Netflix 반응30001·기존 초안3개(`ㅁㄴㅇㅁㄴㅇ`, `수정 확인`, `Editor verification`)가 보이는 것을 확인했다. 후자의 두 초안 본문/사진 전체 내용은 이번에 대조하지 않았다.
- 직전 확인 기록에 있던 `ㅁㄴㅇㅁㄴㅇ` 초안의 본문 `ㅁㄴㅇ`는 체크포인트에 없어 재입력했다. Saved와 닫기→초안 재개 뒤 제목/본문 일치를 확인했다. Netflix 반응은 작업 시작에 확인한30002로1회를 복원했다. 이 두 값은 체크포인트 자체 복구와 구분한다.
- 체크포인트 이후 기록되지 않은 입력·반응·일시 선택·Undo 이력 등을 전량 복구했다고 주장하지 않는다. 원본과 비교하기 위한 가짜 사용자 데이터로 대체한 것이 아니며, 기존31개 통과 기록 역시 새 복원 검증으로 확대하지 않는다.
- 공통 토큰 시험 변경은 원복했고 최종 diff는 화면 컴포넌트의 자간·이름 굵기·작성자 색만 포함한다. ADB reverse와 개발 inspector/HMR 연결을 복구해 변경 화면 모듈만 반영했고, 사용자 확정 하트·사진·도구 색도 현재 코드로 유지했다. 앱/Metro를 새로 시작하거나 native Fast Refresh 메뉴를 누르지 않았다. 임시 디버거/8700 포워딩은 해제했다.
- 복구 상태의 AVD 체크포인트 `kostolany_visual_handoff_20261127`을 추가로 저장했다. 이후 공통 provider/토큰처럼 앱 메모리 상태에 전파되는 변경은 실행 직전 체크포인트를 먼저 확보하고, 현재 사용자 세션에 자동 갱신을 바로 적용하지 않는다. 저장소에 캡처/로그/도구/manifest 파일은 추가하지 않았다.

이번 Android 실행 비교와6 suites·58 tests 통과는 시각 수정의 근거다. 데이터 전량 보존, 앱 재시작 영속 복구, 실제 iOS/실기기 검증의 근거는 아니다. 기존31개 사용자 기능 통과는 유지하고 동일 검사를 반복 요청하지 않는다.

<a id="editor-history-user-pass-20261127"></a>

## 변경 부분 사용자 확인 완료 — 2026-11-27

사용자가 클립보드 미리보기 안내를 확인한 뒤 “그러면 전부 다 동작해”라고 보고했다. 이번 추가2개 시나리오인 본문 Undo/Redo와 사진 경계 연속 선택→Cut→Undo 복원→Finish photo selection 후 기존 사진 조작 복귀를 Android 에뮬레이터 사용자 확인 통과로 기록한다. 기존29개와 이번2개, 총31개 안내 시나리오의 사용자 확인을 마무리하며 현재 요청한 검사 결과 대기는0개다. 동일 검사를 다시 요청하지 않는다.

클립보드 미리보기는 통과 조건이 아니다. 직전 에뮬레이터 로그에 `Clipboard overlay suppressed`가 있었고, 미리보기가 없으면 바로 Undo를 누르도록 안내했다. 당시 에이전트가 확인한 화면은 프로필이므로 사용자 Cut 직후와 복원을 직접 재현했다고 기록하지 않는다. 이번 통과 근거는 사용자 보고이며 새 코드 변경·앱 자동 검사·실기기 실행 결과가 아니다. 편집기를 닫고 재진입하면 Undo 이력이 초기화되는 세션 범위는 유지한다.

다음은 에이전트가 [현재 잔여6개 표](FE_COMMON_DESIGN_02_RESULT.md#visual-residual-status-20261127)에 따라 원본 서체·이미지·정밀 배치와 읽기 사진 경계 등 남은 구현/비교 항목을 정리하는 순서다. 아이콘은2026-11-27 사용자 현재 디자인 확정으로 잔여에서 제외한다. 기본 선택 메뉴 제거 보류, 실제 iOS·실기기 근거,200화면·63흐름·273단계 전수 판정, 요구사항·DB·API 설계는 별도로 유지한다. 이번 사용자 검사를7단계 전체 완료나 원본100% 동일성으로 확대하지 않는다. 아래 추가 확인 요청과 실행 화면 위치·아이콘 보류 표현은 당시 기록이다.

<a id="editor-history-20261126"></a>

## Undo/Redo·사진 경계 선택 후속 — 2026-11-26

기존7단계와 사용자 통과29개(대표24개+N1~N5)는 유지한다. 이번 범위는 사용자 지정 순서인 Undo/Redo→사진 경계 연속 선택→서체·배치·자산 검토다. 전체 아이콘 통일, 읽기 화면의 Android 기본 선택 메뉴 제거와 Copy 사용자 재확인은 계속 보류한다. 사용자 후속 요청으로 완료한 변경의 커밋과 `origin/main` Push까지 승인됐다.

### 구현과 지원 범위

- `createDraftSession`의 문서 이력에 제목·본문·서식·사진·선택 범위·입력 서식을 보관한다. 같은 대상의 연속 일반 입력은750ms 안에서 묶고 최대100단계를 보관한다. 새 편집은 Redo를 지우며 발행 옵션 변경은 본문 이력에 섞지 않는다. Undo/Redo와 같은 렌더에서 연달아 들어온 native 입력 모두 현재보다 높은 저장 버전을 사용한다. 본문 조합 입력·사진 준비·발행 잠금 동안 UI 명령을 막는다. 제목의 조합 도중 Undo는 실제 기기 추가 확인 범위다. 이력은 현재 편집 세션 범위이며 초안 재진입/앱 재시작까지 영속 보관하지 않는다.
- 사진 파일의 이력 참조를 편집 route에서 보유해 삭제→자동 저장→미리보기 왕복→Undo에도 파일이 남도록 했다. 새 참조를 먼저 확보하고 이전 참조를 해제하며 이력 탈락/편집 수명 종료 때 정리한다.
- 사진이 있는 편집기의 `… → Select across photos`에서 앞 문장·사진·뒤 문장을 한 `EnrichedTextInput`에 표시한다. 원래 사진 ID·assetId·크기·출처·설명과 schemaVersion3/UTF-16 좌표를 유지하며 표시 크기만 본문 폭에 맞춘다. `… → Finish photo selection`으로 범위를 접고 기존 사진 테두리·× 삭제·실패 재시도 UI로 돌아온다. 웹은 기존 구현을 유지한다.
- 설치된 enriched-html1.2.0의 편집 입력에는 사진 클릭 좌표/사진 전용 선택 이벤트가 없고 `onImagePress`는 읽기 `EnrichedText`에 있다. 기존 사진 조작을 보존하기 위한 명시적 모드이며 Medium의 기본 편집 화면과 완전히 같은 조작이라고 판정하지 않는다. [공식 입력 API](https://docs.swmansion.com/react-native-enriched-html/api-reference/enriched-text-input/)와 설치 패키지 `src/types.ts`/Android `EnrichedParser.java`를 확인했다. Kotlin·Swift·패키지·native 빌드는 변경하지 않았다.
- Android Cut은 최종 삭제 전에 이미지 span만 빠지고 U+FFFC가 남은 HTML을 보낸다. 실제 실행에서 이 중간 상태가 Undo 이력에 들어가는 결함을 발견했다. 이미지 정보 없는 U+FFFC 문서를 유효하지 않은 것으로 판정해 저장/이력 반영을 막고 재현 테스트를 추가했다. 이미지 행의 줄바꿈만 합쳐도 native 입력에 독립 행을 복원한다. 미등록 외부 이미지 URL을 새 자산으로 저장하지 않는다.

### 실행 확인과 검증

동일 프로젝트용 Android16/API36 AVD,1170×2532·density480에서 에이전트의 별도 검사 초안으로 확인했다. 초기 `Editor change check`에서는 일반 본문 Undo→Redo, 사진 포함 단일 입력 표시, 사진 뒤 `After`의 시작 손잡이를 사진 앞 `Before`까지 드래그해 사진과 앞뒤 텍스트가 함께 선택되는 것을 확인했다. 손잡이를 이미지 경계에서 한 번 더 끌어야 했으며 모든 기기/스크롤 조건의 정밀 이동을 보장한 것은 아니다.

최종 코드의 새 `Editor verification`에서는 `Before.`→사진→`After.`를 입력하고 전체 범위 Cut→빈 본문→Undo로 두 문장과 실제 사진 복원→Redo로 빈 본문→Undo로 재복원했다. 화면과 접근성 본문 `Before.\nU+FFFC\nAfter.`를 함께 확인했다. Android 클립보드 미리보기가 도구 위를 가리는 동안에는 미리보기를 닫은 후 조작했다. 개발용 추적 출력을 제거한 코드로 재실행했으며 임시 로그/캡처 파일은 만들지 않았다. 자동 검사와 후속 저장·재진입 결과는 아래 최종 확인에 기록한다.

**최종 확인:** 사진 선택 모드 종료 후 `Before.`/기존 사진 선택 버튼/`After.`가 복원됐고, 사진× 삭제→Undo로 같은 사진이 다시 나타났다. Next 미리보기에서 표지와 두 문장이 유지됐다. 편집기로 복귀→Close 저장→프로필 Drafts→`Editor verification` 재개 후 제목·두 문장·사진을 확인했다. 새 편집 세션의 Undo/Redo는 비활성 상태로 시작한다. 현재 AVD는 창 없는 자동 검사 상태이며 이 초안을 재개한 상태로 유지했다.

검증: 최종 `npm.cmd run typecheck`, 변경18개 TS/TSX 파일 lint, `git diff --check` 통과. 편집기 전체와 Editor/Drafts/PublishedReading 내비게이션을 iOS/Android Jest 설정으로 실행해42 suites·210 tests 통과(106.737초, 실패/skip0). Cut 중간 HTML·같은 렌더의 낮은 버전·사진 삭제 후 미리보기 왕복/Undo·동일 자산 중복 삽입·이미지 행 정규화 재현을 포함한다. 앞선20 suites·120 tests와 수정 뒤12 suites·94 tests는 중간 실행이며 최종210과 더해서 집계하지 않는다. 문서 로컬 링크506개에서 신규 누락0과 새 anchor2개를 확인했다. iOS Jest 설정 통과는 실제 iOS 실행이 아니다.

### 실행 데이터 보존 실패 기록

코드 변경 전 에이전트가 개발 메뉴에서 `Disable Fast Refresh`를 눌렀을 때 기존 앱 프로세스가 종료됐다.17:36:45 logcat의 `BridgelessReactContext$BridgelessJSModuleInvocationHandler.invoke` NullPointerException, `$Proxy5.disable`, `DevSupportManagerBase.kt:488`이 직접 근거다. 이 앱의 mock 초안·발행·개인 상태는 메모리 전용이므로 기존 실행 중 검사 데이터를 복구하지 못했다. 사용자에게 즉시 알렸으며 기존29개 통과 기록·원본·코드·저장 계약을 삭제/초기화하지 않았다. 기존 데이터 보존 요구를 충족했다고 주장하지 않는다.

이후 기존 에뮬레이터 프로세스도 종료된 것을 확인해 동일 AVD를 `-no-window -no-snapshot`으로 실행했다. 앱 데이터 삭제·재설치·AVD wipe·Metro 재시작은 하지 않았다. 위 별도 초안은 기존 검사 데이터를 복구한 것이 아니다. 개발 메뉴 예외 수정과 mock 데이터 영속화는 이번 RN/TypeScript 기능 범위를 넘어 구현하지 않았다.

### 사용자에게 요청할 변경 부분만

1. 새 글에서 한 문장을 입력한 뒤 아래 왼쪽 굽은 화살표(Undo)→오른쪽 화살표(Redo)를 누른다. 문장이 사라졌다 돌아오는지 확인한다.
2. `앞 문장→사진→뒤 문장`을 만든 뒤 상단 `… → Select across photos`를 누른다. 뒤 문장을 길게 눌러 시작 손잡이를 사진 앞까지 올린다. 선택 범위를 잘라낸 뒤 Undo를 누르면 사진과 문장이 돌아와야 한다. 클립보드 미리보기가 도구를 가릴 때만 사라지기를 기다리며 미표시는 실패가 아니다. `… → Finish photo selection`으로 돌아와 사진을 눌러 기존×가 보이는지 확인한다.

기존29개를 다시 요청하지 않는다. 원본 폰트·사진·인용선 위치, 이 모드의 원본 조작 차이, 실제 iOS와 사진을 가로지르는 읽기 화면 선택은 미해결로 유지한다. 공통 디자인 상세는 [이번 보정](FE_COMMON_DESIGN_02_RESULT.md#editor-history-design-20261126)을 따른다.3·4단계 전체 완료나5·6·7단계 완료로 올리지 않는다.

<a id="manual-batch-20261126"></a>

## 후속 사용자 일괄 검사 — 3·4단계, 2026-11-26

**현재 위치 — 대표 검사24개 사용자 확인 완료(2026-11-26):** 사용자가23번 다운로드의 모의 동작과 목록 진입 안내 후 동작을 확인했고, 마지막24번 로그아웃·로그인 취소·모의 재로그인 안내에 “끝 다 동작한다”라고 보고했다. 앞선 진행 및7~22 정상 보고와 합쳐 이번1~24 대표 검사 묶음을 Android 에뮬레이터 사용자 확인 통과로 마무리한다. 이 묶음의 결과 대기는0개이며 같은 검사를 처음부터 다시 요청하지 않는다. 다운로드는 앱 메모리 사본·표시·제거 확인이고 실제 파일 저장·네트워크 단절·프로세스 재시작 보존의 증거가 아니다. 로그인은 모의 인증이며 실제 OAuth 완료로 기록하지 않는다. 기본 선택 메뉴 제거와 Copy 재확인, 전체 아이콘 통일은 사용자 보류로 유지한다. 원본 시각 동일성,3단계 에이전트 담당 잔여, iOS·실기기 및 전수 판정은 별도로 남는다.

24개 완료 기록 당시에는 확인 문서만 갱신했으며 제품 코드·테스트·Git 작업을 하지 않았다. 후속 사용자 요청에 따라 이 기록3파일은 `e2f2c2f`로 로컬 커밋했다. 아래 지원 범위 검토와 N1~N5는 그 커밋 이후 작업이며 이전24개를 다시 시작하는 검사가 아니다.

<a id="residual-review-20261126"></a>

### 편집기 지원 범위 확인과 조건별 검사 N1~N5 — 2026-11-26

**이 표는 구현 전 조사 이력이다:** 아래 Undo/Redo 부재·편집기 사진 경계 미지원은 [후속 구현](#editor-history-20261126)과 [사용자 확인](#editor-history-user-pass-20261127)으로 해소했다. 현재 잔여로 재등록하지 않는다. 명시적 사진 선택 모드의 원본 차이와 읽기 사진 경계 미지원은 별도로 남아 있다.

**최신 사용자 결과 — N1~N5 모두 정상:** 사용자가 “야 전부 동작해. 진짜로.”라고 보고했다. N1 전체 폭 키보드/마지막 줄, N2 사진 삭제 후 텍스트·재개 보존, N3 다크 편집기, N4 다크 저장 창, N5 기사200%를 Android 에뮬레이터 사용자 확인 통과로 기록한다. 앞선24개와 이번5개, 총29개 안내 시나리오의 수동 확인을 마무리하며 현재 사용자 검사 결과 대기는0개다. 같은 조작을 반복 요청하거나 이 보고만으로 새 검사 묶음을 추가하지 않는다. 다음은 에이전트의 Undo/Redo·이미지 경계 선택 구현 잔여와 원본 시각 차이 처리다. 보류된 기본 선택 메뉴 제거·Copy 재확인·아이콘 통일, iOS·실기기·실제 서비스 연동은 이번 통과 범위에 넣지 않는다. 이번 후속은 기록 갱신이며 새 코드·테스트 실행·커밋·push는 없다.

설치된 enriched-html1.2.0의 타입·native command 목록, 앱의 `StoryEditorScreen`·`createDraftSession`·`RichDocumentBody`·`RichBody`·`nativeEditorHtml`, 표시 설정과 자산을 읽었다. S183 원본 PNG와 Changing text format 분석을 다시 확인했다. 현재 에뮬레이터가 기존 love 기사에 있음을 접근성 트리로 읽었으며 조작·설정 변경·재시작은 하지 않았다. 이번 단계는 지원 범위 조사이며 새 구현이나 자동/실기기 테스트 실행이 아니다.

| 항목 | 확인 결과와 후속 |
| --- | --- |
| Undo/Redo | 앱 편집기에는 버튼·명령·문서 이력이 없고 설치된 라이브러리의 공개 타입/native command에도 Undo/Redo가 없다. [공식 웹 지원 문서](https://docs.swmansion.com/react-native-enriched-html/core-functionalities/web-support/)의 브라우저 단축키를 Android/iOS 지원 증거로 사용하지 않는다. OS 자체 조작은 미검증이다. 에이전트 구현 잔여이며 사용자에게 없는 버튼이나 Ctrl+Z를 누르라고 요청하지 않는다. 전체 문서 이력과 한글 조합·이미지·서식·저장 버전의 연동이 후속 검토 대상이다. |
| 이미지 경계 연속 선택 | 사진은 별도 React Native Image이며 앞뒤 텍스트는 각각 다른 RichBody 입력이다. 현재 사진을 가로지르는 OS 연속 선택은 지원하지 않는다. [공식 입력 API](https://docs.swmansion.com/react-native-enriched-html/api-reference/enriched-text-input/)와 설치본에는 setImage가 있지만 앱의 nativeEditorHtml 변환은 img를 버리므로 명령 하나를 연결하는 것만으로 해결되지 않는다. 이미지 ID·URI·선택 offset·삭제·저장/재개를 보존하는 통합 입력 전환 검토가 에이전트 잔여다. 현재 구조의 이미지 선택·X 삭제는 N2로 확인한다. |
| 원본에서 확인 가능한 범위 | S183 원본의 제목·인용선·문단·사진·iOS 키보드를 다시 봤다. Changing text format 마지막 화면의 사진 선택/X는 기록돼 있지만 삭제 되돌리기와 사진 경계를 넘는 실제 선택 동작은 캡처로 확정할 수 없다. |
| 글꼴·자산·배치 | FE/assets와 medium에 ttf/otf/woff/woff2가0개이며 시스템 대체 글꼴을 사용한다. 사진 선택기 fixture4개에는 S183 원본 사진이 없다. 인용선의 시작 x=18 대 원본 화면 끝 차이·줄바꿈·동일 이미지/crop은 기존2단계 잔여다. 원본 폰트나 사진을 확보했다고 처리하지 않으며 사용자 선호 아이콘·Save to 구분선은 유지한다. |
| 큰 글자 검사 범위 | 앱의 기사 글자 크기는80~200%이며 읽기 제목/본문에만 적용된다. N5의200% 통과를 편집기나 Android 시스템 큰 글자·TalkBack 검증으로 확대하지 않는다. 앱 전체 Dark와 기사 Appearance는 별도 설정이므로 N3/N4에서 각각 지정하고 끝에 복원한다. |

**N1~N5의5개는 위 사용자 정상 보고로 모두 확인 완료다.** 아래 표는 수행한 절차와 당시 정상 기준이며 재검사 요청이 아니다. 기존24개와 번호를 분리한다. 기본 선택 메뉴 제거·Copy 재확인·전체 아이콘 통일은 보류를 유지한다. 사용자 검사는 배치·색 대비·입력 접근성 확인이며 원본 픽셀/서체 판정은 에이전트가 맡는다.

준비: 기존 초안은 보존하고 홈의 연필 버튼으로 새 초안 하나를 만든다. 제목은 `잔여 화면 검사 02 — 긴 제목 줄바꿈과 마지막 줄 확인`, 본문 첫 문장은 `사진 위 문장입니다.`로 입력한다. 현재 앱 Appearance·기사 Appearance·기사 글자 비율을 기억해 끝에 원래 값으로 복원한다. 이번에는 발행·로그아웃·앱 강제 종료를 하지 않는다.

| 번호 | 직접 할 일 | 정상 기준과 보고 |
| --- | --- | --- |
| N1 | 새 초안 본문에서 Enter15회 후 `마지막 줄입니다. 커서가 보여야 합니다.` 입력. 화면 하단 전체 폭 키보드가 열린 상태에서 마지막 줄 끝에 `확인` 입력→키보드 닫기→본문을 눌러 다시 열기 | 마지막 입력 글자·커서와 서식 도구가 키보드에 가려지지 않고 스크롤로 접근 가능. 제목 여러 줄이 Saved/Close/Next와 겹치지 않음. 키보드가 작은 떠 있는 창뿐이면 전체 폭 조건은 확인 불가로 보고하고 다음 번호로 진행 |
| N2 | 첫 문장 바로 다음 빈 줄에 커서→하단 사진 도구→Search photos on Unsplash→검색어 sunset→사진 선택. 사진 아래에 `사진 아래 문장입니다.` 입력. 사진 누르기→녹색 테두리/X 확인→X로 삭제→Saved→Close→Profile/Stories/Drafts에서 같은 초안 재개 | 사진만 사라지고 위/아래 문장·제목 유지. 사진 자리의 빈 줄 수 자체는 실패 기준이 아님. 기존24개에서 확인한 삽입 일반 흐름과 달리 이번은 삭제 후 텍스트와 재개 상태 보존을 확인 |
| N3 | 초안을 Saved/Close로 닫기→Profile/톱니/Appearance에서 Dark→Drafts에서 같은 초안 재개→첫 문장 안 커서→하단 인용 도구 한 번→본문 끝에 `다크 입력 확인.` 입력→Saved/Close | 제목·본문·Saved·서식 도구·인용선·커서 식별 가능. 비활성 도구와 활성 도구가 구분되고 배경에 글자가 묻히지 않음 |
| N4 | 홈의 기존 기사→우상단…/Display settings.../Appearance/Dark→설정 닫기→하단 저장 아이콘→Save to→Create new list...→이름에 `다크 검사` 입력 후 Cancel→저장 창 닫기 | 저장 창 제목·목록명·체크·Done 및 생성 창 입력/Cancel/Create가 읽히고 키보드에 가려 접근 불가한 버튼이 없음. 생성 취소이므로 새 목록 없음. 목록 항목 사이 선 없음과 Save to/Create new list 아래 선 유지라는 사용자 지정도 확인 |
| N5 | 같은 기사…/Display settings...→큰 A를 눌러200%→설정 닫기→제목부터 본문까지 스크롤→다시 표시 설정/Font family 열었다 닫기 | 제목·본문이 화면 폭 안에서 줄바꿈되고 잘리거나 겹치지 않음. 상단 뒤로/더보기, 하단 저장·응답, 표시 설정 선택 항목에 접근 가능. 기사200%만 검사하며 OS 전체 글자 크기는 변경하지 않음 |

끝나면 기사 글자 크기·기사 Appearance와 Profile 설정의 앱 Appearance를 검사 전 값으로 돌리고 초안은 남겨둔다. `N1 정상 / N2 이상: ... / N3 확인 불가: ...` 형식으로 결과를 받는다. 항목을 찾지 못하거나 조건을 만들 수 없으면 확인 불가로 표시하며 임의로 다른 경로의 통과로 대체하지 않는다. N1~N5가 통과해도 Undo/Redo·이미지 경계 선택 구현, 원본 서체/자산/정밀 간격, iOS·실기기·전수 판정은 남는다.

**이전 위치 — 22번 Digest까지 사용자 정상 보고(2026-11-26):** 사용자가 기존 검사 순서의22번 Digest까지 전부 정상 동작한다고 보고했다. 앞선1~6 진행 기록을 유지하고7~22번을 Android 에뮬레이터 사용자 확인 통과로 기록했다. 당시23·24번은 결과 대기였으며 위 최종 보고로 이번 대표 검사 묶음을 마무리했다. 이 결과를2·3·4단계 전체 동일성, 실제 서비스 연동, iOS·실기기 또는 전수 판정 완료로 확대하지 않는다. 당시 사용자가 지금까지의 변경을 로컬 Git 커밋하도록 요청했으며 push는 포함하지 않았다.

**23번 안내 정정:** 현재 `DownloadControl`의 정상 완료 표시는 테두리 원에서 회색으로 채워진 원과 밝은 아래 화살표로 바뀌는 것이다. 진행 중에는 원 안에 정지 사각형이 보이며 짧게 지나갈 수 있다. 목록 내부 기사별 작은 다운로드 아이콘도 사본이 있으면 채워진다. 완료된 동일 아이콘을 다시 누르면 사본을 제거하며 원과 기사별 표시가 비워지고 목록 기사 수·제목은 유지돼야 한다. 별도 `Remove download` 문구는 오류·취소·내용 변경 안내에만 표시되므로 정상 완료 후 항상 이 문구를 찾으라는 이전 안내를 정정한다. 현재 사본은 앱 메모리의 모의 데이터이며 휴대폰 Downloads 폴더의 파일이나 실제 네트워크 차단·앱 재시작 후 보존을 확인하는 검사가 아니다. 멤버십 안내가 뜨면 닫고 확인 불가로 구분한다.

**이번 커밋 전 검증:** `FE`에서 `npm.cmd run typecheck`, 수정 TypeScript/TSX 파일과 새 `useDocumentLink.ts`의 ESLint, `NativePassageText`·`PassageReader`·`DocumentReader`·`RichBody`·`PublishedReadingNavigation`의 Jest를 실행했다. iOS/Android Jest 합산10 suites/90 tests 통과, 실패·skip0이며 실제 iOS 실행 증거는 아니다. 이번 다운로드 안내는 현재 코드·기존 테스트의 판정 조건을 확인한 결과로23번 사용자 통과를 대신하지 않는다. 기존 Android 실행 결과와 이번7~22 사용자 보고를 구분한다. 참고용 `image.png`는 커밋에서 제외하고 원본을 유지한다.

문서 검사에서는 이번에 추가한 상대 링크의 누락0과 `git diff --check` 통과를 확인했다. 전체 수정 문서의 기존 상대 링크를 함께 읽었을 때 `COMPARISON_BASELINE.md`의 과거 `EVIDENCE/PARITY_01` 캡처10개가 없었고 모두 HEAD에도 존재하는 기존 링크임을 확인했다. 해당 과거 증거 파일을 새로 생성하거나 전체 문서 링크가 정상이라고 기록하지 않는다.

**이전 위치 — 메뉴 제거 보류, 7번부터 계속(2026-11-26):** 사용자가 Android 기본 메뉴 제거/네이티브 보완 검토를 나중으로 미루고 남은 검사 목록을 요청했다. 이 항목은 사용자 보류이며 앞선 예외 승인 질문에 지금 답할 필요가 없다. 네이티브 예외 승인으로 해석하지 않고 관련 구현·빌드도 진행하지 않는다. Copy 구현과 에이전트 검증은 유지하되 사용자 재확인 결과는 미보고로 구분한다. 당시 기존24개 번호 중6번까지 진행했고7~24번18개가 사용자 결과 대기였다. 기존1~6을 처음부터 반복 요청하지 않고 `선택 재검사` 글로 이어갔다. 최신 결과는 위22번까지 사용자 보고를 따른다.

**최신 후속 — Copy 추가와 기본 메뉴 제거 범위 확인(2026-11-26):** 사용자가 Android 기본 메뉴를 제거하고 Highlight 왼쪽에 Copy를 두는 구성을 제안했다. `Copy / Highlight / Respond / Share / …`를 각각20% 너비로 구현했다. Copy는 기존 공유 어댑터의 클립보드 기능을 사용해 선택 원문만 복사하며 제목·링크·추가 인용부호를 붙이지 않는다. 비로그인에서도 가능하고 성공 시 선택을 닫는다. 실패 시 같은 Copy로 재시도하며 중복 요청을 막는다. 선택 범위·화면·계정·어댑터 수명이 바뀐 뒤의 늦은 결과는 새 메뉴를 변경하지 않는다.

Copy 검증: 타입/lint·선택/발행 이동4 suites/50 tests 통과. Android 에뮬레이터에서 다섯 버튼 폭199~200px(약66.4dp), 높이144px(48dp)을 확인했다. `한글` 선택→Copy→메뉴 해제→빈 응답창에 붙여넣기에서 정확히 `한글`이 들어왔다. 시험 입력은 지우고 응답0건을 유지한 채 닫았다. 한글/이모지·문단 사이 줄바꿈·실패/재시도·새 선택/계정/어댑터/닫기/이탈의 늦은 결과는 자동 검사로 구분했다. 실제 iOS·실기기 결과는 아직 없다.

**기본 메뉴 제거는 미구현, 사용자 보류:** [AGENT의 기존 사용자 지시](../AGENT/README.md)는 React Native/TypeScript 구현과 Swift/Kotlin 직접 작성 금지다. 검토한 [wekor 라이브러리](https://github.com/wekor/react-native-selectable-text)는 일반 문자열만 받으며 혼합 Text/서식과 기본 Copy/Select All 제거를 지원하지 않는다. [majornutcracker 라이브러리](https://github.com/majornutcracker/react-native-selectable-text)는 WebView 기반으로 본문 렌더링 교체가 필요하다. Android 선택 메뉴 제어에 한정한 네이티브 예외를 질문했으나 사용자가 이후 검토로 미뤘다. 사용자가 재개하기 전에는 이 항목의 승인 답변을 재촉하거나 Swift/Kotlin·의존성·APK를 변경하지 않는다.

검토 가능한 제안 범위: Android 전용 작은 로컬 모듈이 읽기용 TextInput의 선택 ActionMode 콜백에 연결되어 기본 항목을 제거하되 선택 모드 자체는 유지한다. React Native 쪽은 이 기능의 사용 가능 여부를 확인하고 기본 메뉴용 간격을 제거하며 Copy/Highlight/Respond/Share/더보기와 바깥 터치 해제를 계속 담당한다. 글쓰기 편집기·DB/API·iOS 네이티브 코드는 대상이 아니다. 승인되면 Android 개발 빌드 및 실제 손잡이/복사/닫기 재검증이 필요하며, 재설치 전 현재 모의 글 데이터 보존 경로도 먼저 확보해야 한다. 이 문단은 구현·승인 완료 기록이 아니다.

**최신 후속 — 선택 메뉴 균등 배치와 Android 기본 메뉴 설명(2026-11-26):** 사용자가 메뉴 표시 정상을 보고하고 Translate/Cut/Copy/Paste의 이유와 제거 가능성을 질문했으며 Highlight/Respond/Share/더보기의 균등 간격을 요청했다. `PassageMenu`의 네 버튼을 각각 메뉴 내부 폭의25%로 배치하고 라벨을 중앙 정렬했다. 재시도 행은 기존 전체 폭을 유지한다. Android390×844 화면에서 네 버튼 경계가 x76~325/325~574/574~823/823~1072 물리 px로 각각249px(83dp), 높이144px(48dp)임을 확인했다. 기존 선택 범위·손잡이·Cancel 없는 표시가 유지됐다.

Android 기본 메뉴는 이번에 제거하지 않았다. 설치된 RN `ReactEditText.kt`의 `contextMenuHidden`은 `onCreateActionMode`에서 false를 반환해 선택 모드 시작까지 막는다. 앞선 에뮬레이터에서 손잡이 소실을 확인했으므로 이 설정을 되돌리지 않는다. [Android TextView 공식 문서](https://developer.android.com/reference/android/widget/TextView#setCustomSelectionActionModeCallback(android.view.ActionMode.Callback))에는 기본 메뉴 항목의 개별 제거가 가능하다고 명시돼 있다. 설치된 `react-native-enriched-html`의 `contextMenuItems`는 항목 추가용이며 기본 항목 제거 API가 아니다. 손잡이를 유지하면서 OS 메뉴를 정리하는 선택 컴포넌트/라이브러리의 지원 확인은3단계 잔여로 기록한다. Android에서 원천적으로 제거 불가능하다는 판정이나 Swift/Kotlin 직접 작성 승인으로 해석하지 않는다.

균등 배치 검증: 최종 코드에서 타입 검사·수정 파일 lint·기존 선택 동작2 suites/22 tests 통과. 새 스타일 단위 테스트는 추가하지 않고 실제 버튼 경계와 시각 상태를 확인했다. iOS·실기기 실행은 미확인이다.

**이전 후속 — 6번 정상 보고와 Cancel 제거(2026-11-26):** 사용자가 선택 동작 정상 확인 후 `Cancel` 줄 제거와 바깥 터치로 메뉴 해제를 요청했다. 본문 선택 메뉴는 Highlight/Respond/Share/더보기 행만 표시한다. 선택 문단·메뉴 안의 터치는 유지하고 그 밖의 화면 터치는 선택을 닫는다. 같은 문단에서 범위가 커서로 접혀도 즉시 해제하며 접근성 해제 동작과 Android 뒤로 가기는 유지한다. 손잡이를 막는 전체 화면 터치 덮개는 추가하지 않았다. 아래 Cancel 버튼 관련 내용은 변경 전 실행 이력이다.

후속 검증: 타입/lint·선택 입력/읽기/발행 이동6 suites·46 tests 통과. 현재 Android 에뮬레이터에서 Cancel 없음→손잡이 드래그 유지→문단 사이 빈 공간 한 번 터치로 메뉴/손잡이 제거→다시 길게 눌러 Highlight 저장→강조 제거→같은 문단의 선택 밖 터치로 해제를 확인했다. 발행 글과 A 로그인은 유지됐고 읽기 화면을 열어 두었다. iOS·실기기 실행은 미확인이다. 기존6번 동작 정상 보고와 이번 표시/닫기 방식 변경을 구분하며7~24의 결과는 확정하지 않는다.

**최신 사용자 보고 — 6번 선택 손잡이 소실(2026-11-26):** 발행 글을 길게 누르면 손잡이가 잠깐 나타났다 사라지고 `Cancel`만 남는 화면을 받았다. 24개 검사 순서를 유지하며 현재 위치는6번 수정/재검사다. 아래5번 보고는 이전 이력이고7~24는 사용자 결과 대기다.1~5를 처음부터 반복 요청하지 않는다.

수정: Android에서 선택을 시작할 때 `Text`를 새 `TextInput`으로 교체하던 경로와 `contextMenuHidden`이 OS 선택 모드를 종료하던 경로를 제거했다. 읽기와 선택에서 같은 입력 뷰를 유지하고 실제 OS 선택 범위로 앱 메뉴를 연다. Android 기본 메뉴 공간을 남기며 Cancel로 원문 읽기에 복귀한다. 본문 입력 변조는 원문/강조로 복구하고 이전 입력의 늦은 선택 이벤트를 버린다. 짧은 탭의 링크·멘션·개인 강조와 접근성 동작을 연결하며 길게 누르기·스크롤에는 링크를 열지 않는다. iOS의 기존 선택 경로는 유지한다.

자동 검증: 타입 검사·변경 코드/테스트 lint와 선택 입력·읽기·발행 글 이동·문서 링크의8 suites/58 tests 통과(iOS/Android Jest 프로젝트 합산). 실제 iOS나 실기기 검증으로 해석하지 않는다.

실행 검증: Android16 에뮬레이터390×844에서 기존 기사와 새 모의 발행 글 `선택 재검사`를 확인했다. 한글 첫 문단을 한 번 길게 누른 뒤 손잡이와 Highlight/Respond/Share 유지→끝 손잡이로 `한글 선택을`까지 확장→Highlight 저장→짧게 눌러 Remove highlight→강조 제거를 확인했다. `Jo Sevier` 짧은 탭은 해당 프로필로 이동하고 뒤로 복귀했다. 중간 한글 문단을 선택해 OS Cut을 눌러도 원문은 복구됐고 앱 선택 메뉴가 닫혔다. 아래 영어 문단의 시작 손잡이를 끌어 `these`에서 `select these`로 확장하고 Cancel로 닫았다. 관측한 세 위치에서 앱 메뉴/Android 기본 메뉴/양쪽 손잡이의 분리와 키보드가 열리지 않음을 확인했다. 재검사용 글은 원래 `통합 검사 01`과 다른 데이터이고 임의의 초안/발행 상태를 복구했다고 보지 않는다. 극단적인 스크롤 경계·큰 글자·다른 Android/iOS 기기·원본 픽셀 동일성은 미확인으로 유지하며6번 사용자 재확인은 대기다.

검증 중 부수 사고: 비선택 문단에서 `nativeBlock.initialHeightDp`를 참조한 임시 렌더 오류로 React 루트가 복구되면서 모의 로그인·메모리 저장 초안/발행 상태가 초기화됐다. 해당 접근은 조건부로 수정했고 사용자에게 즉시 알렸다. 검사 글의 원본 저장 사본은 확보하지 못했으므로 정확한 복구라고 기록하지 않는다.1~5 검토 기록은 유지하며 A로 로그인한 상태에서 별도 `선택 재검사` 글을 만들어 발행했다. 원래 초안/발행 글의 정확한 복구는 불가하다. Metro/에뮬레이터 재시작·앱 강제 종료·커밋은 수행하지 않았다.

사용자가 한 번에 구체적인 검사 목록 전체를 요청해 현재 에뮬레이터에서 할 대표 시나리오24개를 고정한다. 최초 안내 시에는24개 모두 결과 대기였으며 현재 위치는 아래 최신 보고를 따른다. 기존 통과 기록과 합쳐 완료로 처리하지 않는다. 1~9는3단계, 10~24는4단계에 해당하며200화면·63흐름·273단계 전수 검사 수나 전체 잔여 건수가 아니다. 결과는 번호별 `정상 / 이상 / 확인 불가`로 받는다. 하위 동작 일부만 수행했다면 해당 번호 전체 통과로 기록하지 않는다.

**최신 사용자 보고 — 5번까지 진행(2026-11-26):** 사용자가 검사 순서를 기억하도록 요청하고5번 `Add topics`에서 뒤로가기 화살표가 화면 가운데 놓인 이미지를 제공했다.24개 순서와 번호를 유지한다.1~4는 진행한 범위로 기록하되 명시적으로 보고하지 않은 세부 결과를 전부 통과로 확대하지 않는다.5번은 진행 보고와 아래 UI 수정/재확인을 구분하고6~24는 사용자 결과 대기다. 이미 수행한1~4를 처음부터 다시 요청하지 않는다.

뒤로가기 보정: 세로 컨테이너의 기본 stretch 때문에 `IconButton`이 전체 너비를 차지하고 아이콘을 가운데 정렬했다. `PublishTopics`, 같은 발행 흐름의 `PublicationPicker`, `WrittenStoryScreen`의 뒤로가기 버튼에만 `alignSelf: 'flex-start'`를 적용했다. 공통 아이콘 구현·다른 버튼·선택/저장 로직은 변경하지 않았다. 보관된 Adding topics의 `sc_a51d0e5d058b47809e1c299e1c28ff0e` 이미지에서도 왼쪽 화살표를 확인했으며 전체 화면 동일성을 뜻하지 않는다.

검증: 타입 검사·수정3파일 lint·기존 발행 이동/발행 글 화면4 suites·8 tests 통과. 현재 Android에서 발행 글 뒤로가기 영역이 `[0,128][1170,272]`에서 `[0,128][144,272]`로 변경됨을 읽어48×48 논리 단위의 왼쪽 배치를 확인했다. 글/본문·선택 상태는 같은 UI 조회에서 유지됐다. 사용자가 계속 조작 중이므로 화면을 강제로 토픽 선택으로 이동시키지 않았다. Add topics/Publication의 수정 후 native 시각 재확인과 iOS 실행은 아직 미검증이다. 앱 강제 종료·서버 재시작·커밋은 하지 않았다.

준비: 현재 `The silence between notes`는 Saved 상태를 확인하고 Close로 보존한다. Home의 글쓰기 버튼에서 새 초안 `통합 검사 01`을 만든다. 서로 다른5개 문단에 첫째~다섯째 표시를 넣어 서식·선택 범위를 구분하고,4번에서 긴 본문과 최종 한글 입력을 추가한다. 게시·목록·응답은 로컬 모의 데이터이며 앱 강제 종료/새로고침은 이번 검사에 포함하지 않는다. 기본 한글 입력·저장/재개·사진 삽입·기본 Highlight/Respond·런처 아이콘의 기존 통과를 반복 요청하지 않는다.

| 번호 | 조작 | 정상 결과 / 판정 조건 |
| --- | --- | --- |
| 1 | 첫 문단의 단어만 선택→B 켜기/끄기→기울임 켜기/끄기→두 서식 함께 적용 | 선택한 범위에만 적용되고 본문·커서가 보존됨 |
| 2 | 둘째 문단에 커서→Tᴛ3회, 인용3회, 목록3회, 코드2회; 각 회마다 표시 확인 | 각 서식 단계와 일반 문단 복귀, 다른 문단 불변 |
| 3 | 셋째 문단 끝→@→Jo→Jo Sevier 선택; 별도 @zzzzzz 검색 후 지우기 | 후보 선택과 본문 복귀, No users found, 입력/도구 복귀 |
| 4 | 긴 본문 추가→마지막 줄에 한글 직접 입력 직후 Next→Edit | 조합 종료 후 이동, 끝 글자·줄바꿈 보존, 아래 커서가 보이며 조작 가능 |
| 5 | Next→Topics에서1개 선택 후 뒤로 취소→다시 선택/Save; Publication 선택/취소; Unlisted 켰다 끄기→Publish now→Profile/Stories에서 열기 | 취소와 저장 구분, 공개 설정 복귀, 서식 유지·모의 발행 글1개 |
| 6 | 발행 글의 위/중간/아래 위치에서 각각 문구 선택; 손잡이 이동→메뉴/선택 바깥 누르기 | Cancel 줄 없이 동작 메뉴 표시, 바깥 터치로 메뉴/손잡이 해제; 잘림·가림 없이 조작 가능; 정확한 글자 좌표 동일성은 별도 잔여 |
| 7 | Select across paragraphs→두 문단 범위→Done→Highlight; 같은 강조 범위→Remove highlight | 줄바꿈 포함 범위 유지, 정확한 강조/제거. 본문 내 직접 다중 문단 선택과 구분 |
| 8 | 구절 선택→Respond→내용 없이 닫기; 다시 선택→검사 응답 입력→↑→닫기/재진입 | 취소 시 게시 없음; 선택 구절이 맞고 게시 응답이1개 |
| 9 | Home의 기존 기사→구절 선택→Share→카드 확인→×; 다시 Share via...→Android 뒤로 취소 | 구절·제목 일치, 이전 화면 복귀. OS 공유창 미연결/오류는 확인 불가로 보고 |
| 10 | 검색→brain/Stories→기사→뒤로; Jo/People; zzzzzz/Stories; 검색어 지우기 | 검색 조건 유지, 해당 분류 표시, 빈 결과와 복귀 가능 |
| 11 | Explore의 토픽→Follow→나갔다 재진입→팔로우 해제 | 토픽 상태 유지·복원, 추천 글 열기/뒤로 가능 |
| 12 | 기존 기사 작성자→Follow→옵션 닫기→재진입→Following/Unfollow | 동일 작성자 상태 연결, 다른 작성자 상태 오염 없음 |
| 13 | Library/New list→검사 목록/설명 입력→Cancel; 다시 입력/Create→기존 기사2개를 해당 목록에 Save to/Done | 취소 시 생성 없음, 생성 목록1개·서로 다른 기사2개 |
| 14 | 검사 목록/···→Edit list info→검사 목록 수정/Save; Reorder items→순서 변경/Cancel→다시 변경/Done | 이름 반영, 취소 시 원래 순서, 저장 후 재진입 시 새 순서 |
| 15 | 직접 만든 검사 목록 수정/···→Delete list→×; 다시 Delete list/Delete | 첫 취소는 목록 유지, 확정 시 해당 시험 목록만 제거되고 원래 기사 유지 |
| 16 | 발행 검사 글에 강조1개 남기기→Library/Highlighted→해당 구절 열기; Reading history→최근 기사 열기 | 올바른 글·구절 연결과 이력 이동. 가로 탭은 옆으로 스크롤 |
| 17 | Profile/Edit your profile→Short bio 끝에 검사 추가/Cancel; 다시 추가/Save→About 확인→원래 값 복원/Save | 취소 시 불변, 저장 시 반영, 원래 값 복구 |
| 18 | Home/종→알림1개→뒤로; Profile/설정/Push notifications에서 Highlights 토글→재진입/복원; Email notifications도 변경/복원 | 올바른 대상 또는 사유 표시, 설정 유지/복원. 실제 푸시·메일 발송 검증 아님 |
| 19 | 기존 기사 Listen→일시정지/재생→미니 플레이어 확장→속도 변경/×→변경/Done→축소/닫기 | 취소와 적용 구분, 플레이어 상태 연결; 현재 무음 mock |
| 20 | 설정/Membership and payment→Pay monthly/Pay annually→×→재진입 | 기간 선택 표시와 닫기, 선택만으로 기존 플랜 변경 없음. 이번에는 Select를 누르지 않음 |
| 21 | Profile/View stats→월 변경→그래프 날짜→Latest/Views/Reads 정렬→뒤로 | 선택한 조건 표시, 그래프/수치/목록 조작 가능.0·미집계·빈 목록은 실패로 단정하지 않음 |
| 22 | Library/Digest→날짜→다른 날짜/Done→기사/뒤로→톱니/Frequency 변경/Done→닫기/재진입 | 선택 날짜·기사 연결, Frequency 설정 유지. 날짜 없음은 확인 불가로 보고 |
| 23 | Library/기사 있는 Reading list→다운로드 화살표→회색으로 채워진 완료 아이콘 확인→목록 안 기사별 표시와 기사 열기/뒤로→완료된 동일 다운로드 아이콘 다시 누르기 | 원이 다시 비워지고 목록 기사 수·제목은 보존; 정상 완료 시 별도 Remove download 문구는 없음. 멤버십 요구 시 닫고 확인 불가로 보고. 오프라인·프로세스 영속성 검증 아님 |
| 24 | 마지막에 Profile/설정/Sign out→기존 기사 저장 버튼→로그인창 취소→다시 저장/Sign in with Google | 비로그인 시 개인 저장 보호, 취소로 기사 복귀, 모의 로그인 후 개인 화면 진입; 실제 OAuth 검증 아님 |

에이전트 담당으로 분리: Undo/Redo는 앱 도구와 리치텍스트 공개 API에서 명시적 명령을 찾지 못했으며 OS 지원은 미확인이다. 사용자에게 존재가 확인되지 않은 버튼/단축키 검사를 요구하지 않는다. 이미지 경계를 넘는 편집기 연속 선택은 현재 미지원으로 유지한다.2단계 글꼴·세부 배치·비교 자산·콘텐츠 조건·다크/큰 글자5묶음은 [인계 기록](FE_COMMON_DESIGN_02_RESULT.md#stage-2-handoff)에 남긴다. 별도 오류 주입, 원본 전수 대조와 실제 Android/iOS 기기 검증은 이24개 통과로 대체하지 않는다.

검사 준비 당시 근거: UI hierarchy에서 기존 인용 초안·Saved·도구 상태를 읽었고 편집기/발행/읽기/각 화면의 실제 코드에서 조작과 라벨을 확인했다. 최초 안내에서는 사용자 대신 위24개를 실행하거나 코드 변경·자동 테스트·커밋을 수행하지 않았다. 이후5번의 UI 수정과 검증은 위 최신 보고에 구분한다.

2026-11-26. 사용자가 [7단계 진행 순서](MEDIUM_PARITY/EXECUTION_PLAN.md)를 확정하고 진행을 요청했다. 시작 HEAD는 `3332f0c`이며 시작 작업 트리는 깨끗했다. 현재 단계는 실행 환경 준비와 모바일 첫 실행이며 전체 UX/UI 동일성·Parity21/22 완료 판정이 아니다.

<a id="현재-확인"></a>

## 최초 Android 준비 시점의 확인

- Windows 11 Home, Node24.18.0·npm10.9.0으로 프로젝트 요구 버전을 충족한다.
- `D:\Android\Sdk`에 Android SDK36·Build Tools36.0.0·adb37.0.3·emulator37.3.10이 있다. WHPX 사용 가능 판정이다.
- JDK17.0.21.1은 `D:\Android\test-jdk17\jdk-17.0.21.1+2`에 있다. 사용자/시스템 JAVA_HOME·ANDROID_HOME·PATH는 변경하지 않고 명령 프로세스에만 지정한다.
- 시작 시 실제 Android 연결 기기는 없었다. 사용자는 현재 확인 환경이 Windows라고 답했다. 현재 PC에서는 Android 에뮬레이터로 확인하며 iOS 실행 환경은 미확보 상태로 구분한다.
- 설치된 node_modules에는 잠금 파일의 `react-native-enriched-html`이 누락돼 있었다. `npm.cmd ci --no-audit --no-fund`로1078개 패키지를 복원했으며 package.json·package-lock.json 변경은 없다.
- [app.json](../FE/app.json)의 Android application ID를 로컬 개발 빌드용 `com.kostolany.mobile`로 지정했다. 스토어 등록·서명·배포는 수행하지 않는다.
- `expo prebuild --platform android --no-install` 통과. 기존 native 폴더가 없음을 확인하고 생성했으며 `--clean`은 사용하지 않았다. `FE/android`는 기존 gitignore 대상이다. Swift/Kotlin 소스를 직접 작성하지 않았다.
- `npm.cmd run typecheck` 통과. 현재 변경은 앱 식별자와 실행 준비이며 기존 전체 Jest 결과를 이번 실행으로 표시하지 않는다.
- Android x86_64 debug APK 빌드·설치·앱 시작과 아래 기본 흐름을 확인했다. iOS·실제 휴대폰·원본 전수 비교는 미검증이다.
- 첫 빌드에서 NDK27.1.12297006·CMake3.22.1·일부 의존성이 요구한 Build Tools35.0.0을 기존 SDK에 추가 설치했다. 프로젝트 의존성 버전과 잠금 파일은 변경하지 않았다.

## Android 비교 환경

기존 다른 프로젝트의 AVD 데이터를 보존하고 `FE/.cache/avd/Kostolany_API_36.avd`에 별도 가상 기기를 만들었다. SDK의 기존 Android16/API36 Google APIs x86_64 이미지를 사용한다. 앱·빌드 생성물은 기존 제외 경로인 `FE/android`, `FE/.cache`를 사용한다. 첫 native 빌드가 만든 로컬 Expo 모듈의 `modules/*/android/build/`도 FE gitignore에 추가했다.

| 항목 | 현재 값과 해석 |
| --- | --- |
| AVD | Kostolany_API_36, emulator-5556; 최초 자동 검사는 창 없는 실행, 후속 사용자 확인은 창 표시 |
| 화면 | 1170×2532 physical pixels, density480; 전체 화면 기준390×844 논리 단위 |
| 글자 확대 | adb 조회1.0 |
| 언어·시간·테마 | en-US, 재시작 후 실제 시간대 Asia/Seoul, 실제 시계·Light; 원본 촬영 시각이나 CP-WEB-01 고정 시계 재현 아님 |
| 렌더러 | SwiftShader, WHPX 가속; 실제 휴대폰 GPU·터치 증거 아님 |
| 원본 | Medium iOS catalog1419, PNG1179×2556, 메타데이터390×844; 원본 DPR·기기·OS 확정 근거 없음 |
| 비교 한계 | Android 시스템 바·키보드·Safe Area를 iOS 원본과 분리; 실제 앱 viewport/inset·콘텐츠·테마·스크롤은 진입 후 확인 |

기존 `CP-WEB-01`은 웹 비교 조건으로 보존한다. 새 Android 환경을 그 프로필의 재현 완료나 원본과 동일한 DPR로 표시하지 않는다. 가상 기기는 개발 검증이며5단계의 실제 휴대폰 검증과 구분한다.

초기 확인 대상은 기존 baseline의 S069 홈, S037 기사 상단, S042 빈 편집기·S183 인용 서식, S036 저장 시트, S095 Library다. 각 화면의 계정·fixture·테마·키보드·스크롤은 [기존 조건](MEDIUM_PARITY/COMPARISON_BASELINE.md)을 따른다. 이 대상 선정은 실제 화면 대조 완료가 아니다.

## 실행 명령과 보존 범위

현재 PowerShell 프로세스에 아래 경로를 지정하고 생성된 Android 프로젝트에서 빌드한다. 사용자의 전역 환경변수·ENV 파일·기존 앱/가상 기기 데이터를 변경하지 않는다.

```powershell
$env:JAVA_HOME = 'D:\Android\test-jdk17\jdk-17.0.21.1+2'
$env:ANDROID_HOME = 'D:\Android\Sdk'
$env:ANDROID_SDK_ROOT = 'D:\Android\Sdk'
$env:GRADLE_USER_HOME = 'D:\git_repository\kostolany_project\FE\.cache\gradle'
Set-Location D:\git_repository\kostolany_project\FE\android
.\gradlew.bat :app:assembleDebug -PreactNativeArchitectures=x86_64 -PreactNativeDevServerPort=8081 --max-workers=2 --no-daemon --console=plain
```

빌드의 임시 디렉터리는 프로세스 TEMP/TMP를 `FE/.cache/tmp`로 지정했다. SDK·Gradle·에뮬레이터의 일반 생성물과 원본 비교 증거를 구분하며 별도 tools/evidence/캡처/검증 manifest는 생성하지 않는다. 기준 원본과 기존 비교 JSON을 보존한다.

[Expo 공식 로컬 빌드 안내](https://docs.expo.dev/guides/local-app-development/)의 native 생성→컴파일→설치→Metro 실행 단계를 구분한다. iOS는 Xcode 환경에서 별도 실행해야 하며 Android 성공으로 대체하지 않는다.

## 후속 실행 결과

### 빌드와 실행

- `:app:assembleDebug` 성공:23분28초,293 tasks 실행. APK는 `FE/android/app/build/outputs/apk/debug/app-debug.apk`,63,535,121 bytes다. x86_64 에뮬레이터용 debug 서명 빌드이며 실제 ARM 휴대폰·release·스토어 산출물이 아니다.
- native 라이브러리의 deprecated API·일부 Manifest 정리 경고와 첫 실행의 NODE_ENV 미지정 경고가 있었다. 경고0으로 기록하지 않는다. 후속 직접 Gradle 실행에는 프로세스 `NODE_ENV=development`를 명시할 수 있다.
- `adb -s emulator-5556 install -r .../app-debug.apk` 성공. `am start -W -n com.kostolany.mobile/.MainActivity`가 COLD/Status ok를 반환했고 실제 홈 화면을 열람했다.
- Android native 실행에서 모의 로그인→편집기 진입→제목 `Mobile smoke test`·영문 두 문단 입력→둘째 문단 인용선/기울임→Saved→Story preview→Publish now→내 Stories→발행 글 읽기를 실행했다. 미리보기와 읽기 화면에 두 문단이 전달됐다. 서버 발행·재실행 영속성 검증은 아니다.
- 편집기의 실제 키보드·인용선·본문과 홈을 메모리 화면으로 확인했다. UI hierarchy도 stdout으로 읽었으며 캡처/XML/로그를 별도 증거 파일로 저장하지 않았다. 모델 표시용 이미지는 축소 JPEG이며 픽셀 동일성 증거로 사용하지 않는다.
- 해당 앱 PID의 AndroidRuntime/ReactNativeJS/ReactNative error 로그 조회에서 일치하는 항목이 없었다. 다른 기기·다른 흐름 전체의 오류 부재를 뜻하지 않는다.

### 사용자 수동 확인 — 2026-11-26

사용자가 Windows의 표시된 Android 에뮬레이터에서 아래 안내 8개 항목을 실행한 뒤 “다 동작해”라고 보고했다. 판정은 **사용자 수동 확인 통과**이며 에이전트가 같은 8항목을 다시 실행한 결과나 실제 휴대폰 검증으로 기록하지 않는다.

| 번호 | 안내한 확인 내용 | 결과 |
| --- | --- | --- |
| 1 | `Stock` 글의 `First sentence.` 중간에 입력해 `First updated sentence.`로 변경 | 사용자 확인 통과 |
| 2 | `Second sentence.`에만 인용 서식 적용 | 사용자 확인 통과 |
| 3 | `Third sentence.`에만 목록 서식 적용 | 사용자 확인 통과 |
| 4 | Saved→Close→Profile/Stories→Drafts→Stock에서 입력과 서식 유지 | 사용자 확인 통과 |
| 5 | Next→Publish now→Stories→Stock 읽기에서 내용과 서식 유지 | 사용자 확인 통과 |
| 6 | 읽기 화면에서 선택 손잡이로 `updated`만 선택하고 Highlight 적용 | 사용자 확인 통과 |
| 7 | `Second sentence.` 선택→Respond→`This is a test response.` 입력→전송 | 사용자 확인 통과 |
| 8 | Save to→읽기 목록→Done→Library에서 같은 글 다시 열기 | 사용자 확인 통과 |

이 보고는 해당 영문 입력·단일 문단 선택·mock 세션 흐름에 한정한다. 한글 IME, 다중 문단/이미지 경계 선택, Undo/Redo, 앱 재시작 영속성, 실제 서버·실기기·iOS·전체 원본 동일성은 미검증으로 유지한다. 이어서 공통 디자인의 대표 화면 대조를 진행한다.

### 실행 서버 보완

처음 CI 모드의 Android 번들은 성공했지만 일반 감시 모드로 실행한 Metro의 `/status`가5초·15초 조회에서 모두 timeout이었다. 기본 Expo blockList는 이번 `FE/.cache`의 Gradle·AVD·Metro 임시 캐시를 제외하지 않았다. 서버 프로세스의 지속적인 CPU 사용도 확인했다.

[metro.config.js](../FE/metro.config.js)에 Expo 기본 제외 목록을 보존하면서 `.cache` 경로를 제외하도록 추가했다. 감시 서버 재시작 뒤 `/status`가 HTTP200(확인 시0.072초, 후속0.067초)으로 응답했고 앱 요청의 Android 번들이1605 modules/3.520초에 생성됐다. 루트 웹 HTML도 HTTP200이었다. 이 기록은 웹 브라우저의 실제 화면 회귀를 대신하지 않는다.

- `npx.cmd --no-install eslint metro.config.js --max-warnings=0` 통과.
- inline Node 검사에서 Windows/POSIX 캐시 경로 제외와 앱 소스·가상 Metro 진입점·이미지 경로 유지 확인.
- 앱 화면 코드·원본 자료·package.json·package-lock.json은 수정하지 않았다. 이번 저장소 변경은 Android 식별자, Metro 설정, 로컬 native 모듈 빌드 폴더 제외, 현재 작업 순서와 결과 문서다.

### 현재 실행 상태와 다음 조건

- 사용자가 Windows에서 직접 확인하는 방법을 요청해 자동 검사용 에뮬레이터를 종료하고 창이 보이는 모드로 다시 열었다. 창 제목은 `Android Emulator - Kostolany_API_36:5556`이며 `emulator-5556`으로 접근한다. 설치된 APK는 유지하고 앱 시작 `Status: ok`를 확인했다. Metro는 기존 localhost8081 감시 서버를 유지했다. 앱 재실행 시 mock 메모리는 초기화된다.
- 실행 준비에는 프로세스 `ANDROID_HOME=D:\Android\Sdk`, `ANDROID_AVD_HOME=D:\git_repository\kostolany_project\FE\.cache\avd`를 사용한다. 창을 표시하는 가상 기기 실행 명령은 `D:\Android\Sdk\emulator\emulator.exe -avd Kostolany_API_36 -port 5556 -no-audio -no-snapshot -no-boot-anim -gpu swiftshader -scale 0.75`다. `-no-window`는 창 없는 자동 검사에만 사용한다. 이미 실행 중이면 중복 실행하지 않는다.
- Metro는 별도 터미널의 FE에서 `npx.cmd --no-install expo start --localhost --port 8081 --max-workers 2`로 실행한다. `adb -s emulator-5556 reverse tcp:8081 tcp:8081` 후 앱을 연다. Windows 명령 검색 경로에 adb가 없으므로 현재는 `D:\Android\Sdk\platform-tools\adb.exe` 전체 경로를 사용한다.
- 후속 앱 복귀 검사에서 `Cannot connect to Expo CLI` 경고와 번들 주소 `10.0.2.2:8081`을 확인했다. 기존 Metro/ADB reverse를 유지하고 Android Dev Menu→Change Bundle Location을 `localhost:8081`로 변경했다. 다시 불러온 뒤 기사→Android 홈5초→런처 복귀에서 스크롤 위치가 유지되고 경고가 재발하지 않았다. [프로필 보정과 함께 확인한 결과](FE_COMMON_DESIGN_02_RESULT.md)를 참조한다.
- Android 개발 실행의 첫 확인은 완료했다. 현재 Windows에서 Android 화면·공통 UI 작업을 진행하고 iOS 실행 검증을 별도 미완료로 유지한다. iOS 빌드·실행과 대표 화면의 동일 fixture 원본 대조가 남아 있어1단계 전체 완료로 판정하지 않는다.
- 단일 문단 선택 손잡이·강조·응답·목록 저장의 사용자 확인은 위8항목에 반영했다. 한글 IME·Undo/Redo·다중 문단/이미지 경계 선택·사진·공유·접근성·실제 휴대폰 종합 검증과 전체 원본 동일성은 이후 단계에 유지한다. [2단계 공통 디자인 첫 보정](FE_COMMON_DESIGN_02_RESULT.md)은 별도 기록하며2~7단계 종료를 이번 기본 흐름 검사로 대신하지 않는다.

### 한글 입력 환경 보완 — 2026-11-26

사용자가 수동 검사1에서 한글을 입력할 수 없다고 보고했다. 시작 시 Gboard는 English (US)만 등록돼 있었고, Physical keyboard의 Show on-screen keyboard는 꺼져 있었다. Android Settings→On-screen keyboard→Gboard→Languages에서 한국어 두벌식을 추가하고 화면 자판을 활성화했다. Windows 입력기·프로젝트 ENV·OS 표시 언어는 변경하지 않았다.

추가 직후에는 실제 자판으로 입력한 `한글`이 제목·본문뿐 아니라 Android Settings 검색창에서도 `ㅎㅏㄴㄱㅡㄹ`로 분리됐다. 사용자도 설정 검색창에서 직접 클릭한 결과가 같다고 확인했다. Gboard 로그에서 한국어 사전 다운로드가12:14:02에 완료된 것을 확인하고, Kostolany/Metro/에뮬레이터를 유지한 채 Gboard 프로세스만 재시작했다. 이후 본문에서 물리 키 이벤트 `gksrmf`→`한글`, 화면 자판 클릭 `ㄱ+ㅏ`→`가`, 화면 자판 클릭 `ㅎ+ㅏ+ㄴ+ㄱ+ㅡ+ㄹ`→`한글`을 실제로 확인했다. 재시작 전후 결과이며 언어팩 내부 결함의 정확한 원인을 확정한 것은 아니다.

Gboard의 PC 키보드용 Show toolbar는 껐으며, 입력 위치 옆 언어 메뉴의 터치 키보드 표시로 한국어 자판을 펼쳤다. 이 에뮬레이터에서는 떠 있는 자판으로 표시되므로 실제 휴대폰의 키보드 배치 증거와 구분한다. 확인용으로 직접 입력한 제목·본문만 일치 여부를 검사한 뒤 비워 사용자 검사를 다시 시작할 수 있게 했다. 편집기 진단용 임시 변경은 제거했으며 최종 제품 코드 변경은 없다. 앱 테스트를 재실행하지 않았고 문서 diff만 검사한다.

환경 보완 직후 판정은 **한국어 키보드 준비와 짧은 조합 입력의 에이전트 확인 통과**였다. 이후 사용자 확인 결과는 아래에 구분한다.

### 한글·선택·사진·초안 재개 사용자 확인 — 2026-11-26

로컬 커밋 `2b84a7b` 이후 안내한8개 검사에 대해 사용자가 “전부 다 동작한다”고 보고했다. 각 항목은 **Android 에뮬레이터 사용자 수동 확인 통과**이며 이번에 에이전트가 같은 조작을 재실행한 결과는 아니다.

| 번호 | 안내한 동작과 정상 결과 | 판정 |
| --- | --- | --- |
| 1 | Windows 영문 A/Gboard 한국어에서 `gksrmf`→`한글`, 제목 `모바일 2차 검사`와 본문3문장 직접 입력; 조합·줄바꿈 및 누락/중복 없음 | 사용자 확인 통과 |
| 2 | 첫 문장 `오늘은 ` 뒤에 `모바일 ` 삽입, 해당 단어 선택·삭제·재입력; 앞뒤 문장과 커서 유지 | 사용자 확인 통과 |
| 3 | 첫 문장 `모바일`부터 두 번째 문장 `링크`까지 손잡이로 연속 선택하고 해제 | 사용자 확인 통과 |
| 4 | `링크` 선택→체인 버튼→`https://example.com`→Cancel 후 본문 유지, 반복→Done으로 링크 서식 적용 | 사용자 확인 통과 |
| 5 | Choose from library→Android 뒤로 취소; 편집기 복귀와 기존 문장 유지 | 사용자 확인 통과 |
| 6 | 마지막 문장 뒤 Enter→Search photos on Unsplash→`sunset` 예시 사진 삽입, 아래에 `사진 아래에도 입력됩니다.` 입력 | 사용자 확인 통과 |
| 7 | Saved→Close→Profile→Stories→Drafts에서 `모바일 2차 검사` 재개; 제목·본문·링크·사진 유지 및 `재개 후 입력도 됩니다.` 추가 | 사용자 확인 통과 |
| 8 | 새 글 `사진 먼저 검사`의 빈 본문에 사진부터 삽입, 사진 위/아래 문장 입력→저장·재개; 위 문장→사진→아래 문장 순서 유지 | 사용자 확인 통과 |

이번 확인은 실행 중인 mock 세션의 작성·취소·저장·재개와 문단 간 텍스트 선택 범위다. 사진 위아래 입력 성공을 이미지 경계를 가로지르는 연속 선택 성공으로 확대하지 않는다. 실제 Unsplash 검색/업로드, 링크 대상 외부 브라우저 열기, 앱 강제 종료 후 영속 복구, Undo/Redo, 빠른 조합 스트레스, 실제 휴대폰·iOS·전체 원본 동일성은 이번 검사에 포함하지 않았다.2단계 진행 중이며3단계의 일부 선행 검증으로 기록한다.

이후 프로필 Continue setup 정렬과 재개/닫기, Settings→Custom app icon의8개 카드 배치, 기사 스크롤→Android 홈→10초 후 복귀의3항목을 안내했다. 결과는 아래에 기록한다.

### 프로필·아이콘 화면·기사 복귀 사용자 확인 — 2026-11-26

직전 안내한3개 검사에 대해 사용자가 “전부 다 동작해”라고 보고했다. 기존 한글·편집8항목과 구분해 **Android 에뮬레이터 사용자 수동 확인 통과**로 기록한다.

| 번호 | 안내한 동작과 정상 결과 | 판정 |
| --- | --- | --- |
| 1 | Saved→Close→Profile에서 Continue setup의 왼쪽 여백 확인, 가입 설정 열기→닫기→프로필 복귀 | 사용자 확인 통과 |
| 2 | 프로필 톱니바퀴→Custom app icon,8개 카드의 두 열 배치와 이름 잘림/겹침 없음 확인→뒤로 | 사용자 확인 통과 |
| 3 | Home 기사 본문 중간→Android Home→10초 대기→최근 앱에서 복귀; 같은 기사·스크롤 위치 유지 및 개발 경고 배너 없음 | 사용자 확인 통과 |

아이콘 선택 화면 배치 확인은 실제 런처 아이콘 적용·영속성 검사가 아니다. 기사 복귀는 실행 중인 앱의 짧은 백그라운드 복귀이며 cold start·프로세스 종료 후 복원을 포함하지 않는다. 실제 휴대폰·iOS·원본 시각 동일성은 미검증으로 유지한다.

현재 안내한 사용자 검사 묶음은 통과했고 추가 반복을 요청하지 않는다. 다음 작업은2단계 원본 서체·배치·자산과 시작 화면의 대조 조건 및 남은 차이 정리다. 이 보고 반영 당시에는 문서만 변경했으며 앱 테스트·앱 조작·추가 커밋·push를 수행하지 않았다.

후속 사용자 요청에 따라 최근11개 통과 기록을 포함한3문서를 `40b7aff`로 로컬 커밋했다. 제품 코드 변경 없이 문서 링크144개·diff 검사를 통과했다. 이후 런처 아이콘 실제 적용/복원과 완전 종료 후 시작 화면 검사를 안내했으며 결과는 아래에 구분한다.

<a id="startup-user-pass-20261126"></a>

### 런처 아이콘 적용·복원과 완전 종료 후 시작 사용자 확인 — 2026-11-26

안내한3개 검사에 대해 사용자가 “전부 다 동작해. 다음은 뭐 해?”라고 보고했다. **Android 에뮬레이터 사용자 수동 확인 통과**로 기록한다.

| 번호 | 안내한 동작과 정상 결과 | 판정 |
| --- | --- | --- |
| 1 | Custom app icon→필요 시 Friend 모의 선택→Wordmark White 적용→Android 전체 앱 목록에서 변경된 아이콘 확인·진입 | 사용자 확인 통과 |
| 2 | 원래 아이콘 적용→Android 전체 앱 목록에서 복원 확인·재진입 | 사용자 확인 통과 |
| 3 | Android App info→Force stop→OK→앱 아이콘으로 재실행; 시작 로고/아이콘 잘림·왜곡, 지속되는 빈 화면·빨간 오류 없이 앱 진입 | 사용자 확인 통과 |

실제 결제·로그인/초안의 프로세스 종료 후 영속 복구·원본 시작 화면과 픽셀 동일성·실제 휴대폰/iOS까지 통과로 확대하지 않는다. 에이전트의 후속 기사 대조 시 앱은 모의 로그아웃 상태였으며 별도 로그인이나 데이터 초기화를 실행하지 않았다. 다음은 [공통 디자인 결과](FE_COMMON_DESIGN_02_RESULT.md)의 S037 실제 대조와 로그아웃 박수 표시 보정이다.
