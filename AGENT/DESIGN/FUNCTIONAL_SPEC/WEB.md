# 공개 Web 페이지 기능 명세

기준일: 2026-12-03 · 코드 HEAD: `3c905ea`

[전체 색인](../FUNCTIONAL_SPEC.md) · [작성·검토 체크리스트](../../../TODO/FUNCTIONAL_SPEC_CHECKLIST.md) · [공통 계약](COMMON.md)

기존 Web 6개 경로와 동작 유지가 범위다. Web의 무료 서비스 계획 문구는 향후 계획 안내이며 현재 앱 멤버십·결제 재현 범위를 변경하는 정책 근거로 사용하지 않는다. 실제 공개 문구와 서비스 상태의 정합성은 출시 전 T09에서 보완한다.

근거 코드: [App.tsx](../../../Web/src/app/App.tsx) · [LanguageProvider.tsx](../../../Web/src/shared/LanguageProvider.tsx) · [ThemeSwitcher.tsx](../../../Web/src/shared/ThemeSwitcher.tsx) · [siteConfig.ts](../../../Web/src/shared/siteConfig.ts) · [contact.ts](../../../Web/src/features/support/contact.ts) · [ContactForm.tsx](../../../Web/src/features/support/ContactForm.tsx) · [SupportPage.tsx](../../../Web/src/features/support/SupportPage.tsx)

근거 범위: 기존 Web 산출물을 유지하며 모바일 Medium 63개 흐름에 새 원본 흐름으로 합치지 않는다. 더미 본문은 [ContentFeed](../../../Web/src/features/contents/ContentFeed.tsx)와 [ExampleReader](../../../Web/src/features/contents/ExampleReader.tsx)의 dialog 동작을 따르고, 출시 안내는 [LaunchPage](../../../Web/src/features/launch/LaunchPage.tsx)를 따른다.

<a id="req-web-001"></a>

## REQ-WEB-001 — 홈·Contents·Launch·정책·Support

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | 로그인 없이 /, /contents, /launch, /privacy, /terms, /support에 진입한다. 로고·헤더·푸터 링크와 직접 URL 접근을 지원한다. |
| 입력·검증 | 등록된 경로와 정책/문의 anchor를 구분한다. 과거 /#app 진입은 /launch로 연결하고 미등록 경로는 not-found 안내와 Support 복귀를 제공한다. |
| 처리·성공 상태 | 홈 사진·간결한 소개와 더미 피드, 별도 Contents의 더미 목록/본문을 유지한다. Launch는 iOS/Android 준비 중 표시와 Contents·Support 이동이며 실제 다운로드/스토어 구매 버튼은 없다. Privacy/Terms는 현재 언어의 문서, Support는 문의·삭제 안내를 표시한다. 페이지 변경 시 제목·설명·본문 초점/스크롤을 갱신한다. |
| 실패·취소·복귀·재진입 | 더미 본문은 별도 경로가 아닌 dialog이며 Close/Escape로 닫으면 선택한 카드에 초점을 돌린다. 브라우저 뒤로가기는 실제 경로 이력을 따른다. 직접 재진입·새로고침 때 해당 경로를 제공하도록 실제 호스팅은 T09에서 검증한다. 로드 실패를 실제 발행 데이터 없음으로 위장하지 않는다. |
| 소유·저장·삭제·연계 | 현재 콘텐츠는 공유 더미 데이터이며 실제 사용자 발행/AI 생성/서버 피드가 아니다. 화면 탐색이 계정·결제·발행 데이터를 만들지 않는다. 기존 무료 계획 문구를 이유로 앱 유료 재현을 삭제하지 않는다. |
| 수용 기준 | 6개 경로·로고/메뉴/정책 anchor·/#app·없는 경로, 더미 목록/본문 왕복, Kor/Eng 제목·문서, 키보드 초점 이동을 확인한다. 실제 호스팅 경로 복구는 배포 후 별도 증거를 남긴다. |

<a id="req-web-002"></a>

## REQ-WEB-002 — 푸터 언어·테마

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | 모든 페이지 푸터의 Kostolany 아래 Kor/Eng, 그 아래 라이트/다크 아이콘에서 선택한다. 헤더에 중복 제어를 만들지 않는다. |
| 입력·검증 | 언어 ko/en 두 값, 기본은 저장된 en 이외 ko. 테마 light/dark 수동 선택, 최초 선택 없으면 OS 선호를 따른다. 알 수 없는 저장값은 안전한 기본 처리. |
| 처리·성공 상태 | 즉시 문구/문서 언어와 document lang 변경, 테마/브라우저 theme-color 변경. 브라우저 저장으로 다음 방문에 유지하고 storage 이벤트로 다른 탭 변경을 반영한다. 테마 아이콘의 접근성 이름·선택 상태는 유지한다. |
| 실패·취소·복귀·재진입 | 저장 차단/실패라도 현재 페이지 선택은 작동한다. 별도 제출/Cancel 없음, 뒤로가기가 선택 취소가 아니다. 재진입은 저장 가능한 경우 저장값, 수동 테마 없을 때 OS 변화 반영. |
| 소유·저장·삭제·연계 | 브라우저 로컬 설정으로 앱 로그인 계정의 설정과 독립적이다. 이 요구로 모바일 앱에 언어 선택을 추가하지 않는다. 언어 변경은 문의 입력/더미 원본 소유권을 바꾸지 않는다. |
| 수용 기준 | 푸터 순서·두 언어·아이콘만 표시, 저장 가능/차단, 새로고침/다른 탭·OS 변화, 문서 lang·aria 선택 상태를 확인한다. |

<a id="req-web-003"></a>

## REQ-WEB-003 — 문의 작성·메일 전달·삭제 안내

| 항목 | 기능 계약 |
| --- | --- |
| 진입·권한 | Support의 문의 폼 또는 /support#account-deletion에서 진입. 서버 로그인/문의 접수 API는 현재 없다. |
| 입력·검증 | 주제 general/content/deletion, 이메일 trim 후 현재 형식 검증·입력 최대254 UTF-16, 메시지 trim 후 필수·입력 최대1,000 UTF-16. 실제 폼에 없는 이름/필수 동의 체크를 추가하지 않는다. |
| 처리·성공 상태 | 유효 문의를 설정된 supportEmail에 mailto로 전달하거나 같은 서식으로 클립보드 복사한다. 삭제 안내 버튼은 주제를 deletion으로 바꾸고 입력을 유지한 채 이메일에 초점. 유효한 문의 이메일이 없으면 채널 미설정 안내·메일 버튼 비활성, 복사는 가능하다. 운영자 이름만 없으면 준비 중 표시이며 문의 이메일이 유효한 메일 버튼까지 막지 않는다. |
| 실패·취소·복귀·재진입 | 검증 실패는 첫 오류 입력에 초점, 입력 유지. 복사 실패는 오류·재시도. 메일 전달은 mailOpened이지 접수 성공이 아니며 OS 메일 앱의 발송/취소를 확정할 수 없다. 페이지 이탈·재진입 시 폼의 로컬 임시 입력을 영속 보관한다고 보장하지 않는다. |
| 소유·저장·삭제·연계 | 폼은 서버 저장이 아닌 브라우저 작성·외부 메일 전달이다. 삭제 안내는 실제 계정/글/댓글 삭제 명령이 아니다. 연락처·운영자·공개 정책 확정은 T09에서 다루며 새 문의 테이블/탈퇴 정책을 이번 단계에 추가하지 않는다. |
| 수용 기준 | 문의 이메일 유/무와 운영자 이름 유/무의 조합, 형식/길이/공백 검증, 복사 성공·실패, 삭제 주제 전환 후 입력 보존, 메일 전달과 서버 접수의 구분을 확인한다. |
