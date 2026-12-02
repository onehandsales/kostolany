# Kostolany Web

서비스 소개 랜딩과 앱 외부의 지원·정책 안내를 위한 React + TypeScript 웹사이트다. `FE/`의 React Native 앱과 독립적으로 실행한다. 현재는 로컬에서 검토할 수 있는 초안이며 공개 배포·스토어 제출을 완료한 상태가 아니다.

## 실행

Node.js 20.19 이상 또는 22.12 이상이 필요하다. 프로젝트 검증 환경은 Windows, Node.js 24.18.0, npm 10.9.0이다.

```powershell
Set-Location D:\git_repository\kostolany_project\Web
npm.cmd ci
npm.cmd run dev
```

기본 주소는 `http://127.0.0.1:5173`이다. 포트가 사용 중이면 Vite가 출력한 주소를 확인한다. macOS/Linux에서는 `npm.cmd` 대신 `npm`을 사용한다.

| 경로 | 내용 |
| --- | --- |
| `/` | 큰 사진·짧은 소개 아래에 실제 카드로 렌더링한 더미 콘텐츠 피드 |
| `/#contents` | 홈의 콘텐츠 미리보기로 직접 이동 |
| `/contents` | 작성자·제목·요약·사진을 갖춘 콘텐츠 목록과 본문 읽기 |
| `/launch` | iOS·Android 출시 준비 상태와 콘텐츠·문의 진입 |
| `/#app` | 이전 출시 안내 링크를 `/launch`로 연결 |
| `/support` | 간단한 서비스 설명, 문의 작성, 운영자 정보 |
| `/support#account-deletion` | 로그인 없이 볼 수 있는 계정 삭제 요청 안내 |
| `/privacy` | 개인정보 처리방침 초안과 문서 목차 |
| `/terms` | 무료 이용·작성 콘텐츠·이용 원칙·신고·AI 콘텐츠 관련 약관 초안 |

## 연락처 설정

`.env.example`을 `.env.local`로 복사하고 실제 운영자와 수신 가능한 이메일을 넣는다. `VITE_` 값은 브라우저에 공개되므로 비밀 값을 입력하지 않는다. 설정 변경 후 개발 서버를 다시 시작하거나 배포 빌드를 다시 생성한다.

```dotenv
VITE_OPERATOR_NAME=
VITE_SUPPORT_EMAIL=
```

- 이메일이 비어 있거나 지원하는 일반 이메일 형식이 아니면 전송 버튼을 비활성화하고 준비 중으로 표시한다. 주소의 로컬 부분은 영문·숫자·마침표·밑줄·더하기·하이픈을 지원한다.
- 문의 작성 → 입력 검증 → 기기 메일 앱에 `mailto:`로 전달한다. 실제 전송은 사용자가 메일 앱에서 수행하며 웹사이트는 접수 성공을 표시하지 않는다.
- 메일 앱이 없거나 긴 본문 전달을 지원하지 않으면 ‘내용 복사’ 후 표시된 문의 주소에 직접 보낸다. 복사는 보안 컨텍스트와 브라우저 클립보드 권한이 필요하며 실패 안내가 있다.
- 입력은 React 메모리에만 존재한다. 서버, 쿠키, localStorage, sessionStorage로 저장하지 않으며 새로고침·페이지 이탈 시 사라진다.
- 계정 삭제 요청 버튼은 작성한 내용을 유지한 채 문의 유형과 이메일 입력 초점을 전환한다. 실제 본인 확인·데이터 삭제를 실행하지 않는다.
- 문의 테이블/API는 추가하지 않았다. 실제 문의 운영 방식이 결정되면 별도 계약으로 연결한다.

## 화면과 코드

- 모든 페이지 푸터의 **Kostolany 로고 아래에서 Kor / Eng** 두 언어를 선택한다. 헤더에는 언어·테마 선택기를 두지 않는다. 첫 방문은 한국어이며, 선택한 언어는 `localStorage`의 `kostolany-web-language` 키에 `ko`/`en`으로 저장한다. 기존 경로를 유지하고 이동·새로고침·다른 탭에도 반영한다.
- 랜딩·예시 글 3개·지원·계정 삭제·정책 전문·없는 페이지·메뉴와 접근성 이름·문서 제목을 함께 전환한다. 문의 오류/상태 안내와 메일·복사 항목명도 선택한 언어를 사용하며 입력한 이메일/내용은 번역하거나 지우지 않는다.
- `src/shared/messages.ts`가 두 언어의 공통 문구를, `LanguageProvider.tsx`가 선택과 `html lang`을 관리한다. 예시 글과 정책의 영문 본문은 각 기능의 `*.en.ts`에 둔다. 영문 정책도 기존 한국어 문서와 같은 초안이며 새 운영 정책을 확정하지 않는다.
- 푸터의 Kor / Eng 아래에서 라이트·다크 모드를 선택한다. PC·모바일 모두 텍스트 없이 해·달 아이콘만 표시하고 현재 선택을 강조한다. 버튼의 접근성 이름과 최소 44×44px 터치 영역은 유지한다. 첫 방문은 기기 설정을 따르며 직접 선택한 뒤에는 기기 설정보다 사용자 선택을 우선한다.
- 화면 테마는 `localStorage`의 `kostolany-web-theme` 키에 `light`/`dark`로 저장한다. 저장하는 정보는 언어와 테마 선택 두 가지이며 문의 내용은 저장하지 않는다. 저장소가 차단되면 현재 페이지를 사용하는 동안 선택을 유지한다.
- `public/theme-init.js`가 첫 렌더링 전에 테마를 적용하고, `src/shared/ThemeSwitcher.tsx`가 선택·기기 변경·탭 간 동기화를 처리한다. 다크 모드는 본문·폼·예시 글 대화상자에도 적용하며 인쇄는 밝은 배경을 사용한다.
- 홈(`/`)·콘텐츠(`/contents`)·출시 안내(`/launch`)는 독립 페이지다. 모든 페이지의 헤더에서 콘텐츠·출시 안내·고객지원으로 이동한다. 개인정보·약관·계정 삭제 안내는 푸터에서 접근하며 로고는 홈으로 돌아간다.
- 최신 사용자 요청은 설명을 최소화하고 직관적으로 만드는 것이다. 긴 소개·철학·독자/작가 설명 문단을 제거하고 사진, 짧은 제목과 미리 보기 버튼을 사용한다. 개인정보·약관 본문은 이 축약 대상이 아니다.
- 홈과 Contents는 같은 `ContentFeed`와 더미 글 세 개를 사용한다. 작성자·썸네일·제목·요약·주제·읽기 시간을 실제 DOM 카드로 렌더링한다. 사진·카드를 누르면 해당 글의 이미지와 본문을 대화상자로 읽으며 닫기/Escape 후 선택한 카드로 초점이 복귀한다. 예시 작성자·글은 소개용 가상 데이터이며 실제 발행이나 AI 생성 결과로 표시하지 않는다.
- 앱 출시 전에는 다운로드 성공이나 가입을 모의하지 않는다. `출시 안내`는 준비 상태와 지원 문의로 연결하며 외부 스토어 주소는 출시 후 설정한다.
- 라이트는 흰색 `#ffffff`와 검정색 계열, 다크는 `#121212` 배경·`#1b1b1b` 읽기/입력 면·`#f2f2f2` 본문을 사용한다. 랜딩 헤더는 테마를 따르고 지원·정책의 검정 헤더는 유지한다. 앱 초록은 콘텐츠 분류·밑줄·초점·일부 링크에만 쓰며 다크에서는 읽기 쉬운 밝기로 조정한다. 초록색 면·카드·배지와 노란색은 사용하지 않는다.
- 2026-12-02 사용자 피드백에 따라 첫 시안의 홍보 문구·장식용 도형/점·연두색 패널을 제거했다. Gummble Medium Help Center의 검정 헤더와 단순한 안내 구조, Settings의 본문/보조 열과 얇은 구분선을 기준으로 수정했다.
- 한국어는 [Pretendard v1.3.9](https://github.com/orioncactus/pretendard/tree/v1.3.9)를 원본 WOFF2 파일로 포함하여 제공한다. 출처는 `packages/pretendard/dist/web/variable/woff2/PretendardVariable.woff2`, 라이선스는 `public/fonts/OFL-Pretendard.txt`다. 워드마크는 시스템 Georgia를 사용하며 외부 폰트 서버·광고·분석 SDK에 요청하지 않는다.
- `src/app`: 공통 레이아웃·라우팅·반응형 스타일.
- `src/features/support`: 문의 폼과 메일/복사 처리.
- `src/features/landing`: 사진·서비스 소개와 콘텐츠 미리보기를 연결하는 홈.
- `src/features/contents`: 독립 콘텐츠 페이지, 홈과 공유하는 피드·예시 데이터·본문 읽기.
- `src/features/launch`: 독립 앱 출시 안내 페이지.
- `src/features/policies`: 정책 데이터와 목차가 있는 문서 화면.
- `src/shared/siteConfig.ts`: 공개 운영 정보.

참고: [Gummble Medium Web 첫 화면](https://gummble.com/screens/sc_7720430537e845e38b9cab1c48ba00da), [Medium 개인정보 처리방침](https://policy.medium.com/medium-privacy-policy-f03bf92035c9), [이용약관](https://policy.medium.com/medium-terms-of-service-9db0094a1e0f), [문의 양식](https://help.medium.com/hc/en-us/requests/new). 참고 화면은 수집 당시 디자인이며 현재 Medium 사이트와의 동일성을 뜻하지 않는다.

수정 시 MCP로 직접 확인한 주요 화면: [Help Center](https://gummble.com/screens/sc_2d794f14c8334467a0ce0aee467dd219), [Settings](https://gummble.com/screens/sc_e420815ee6c04d979cb0222bf02bc152), [약관 읽기](https://gummble.com/screens/sc_61d639975fe142559a8b92f82c7c1fa5). 모두 Medium WEB, 원본 1440×900이다. 첫 시안은 사용자가 원본 재현 수준과 시각 품질을 수용하지 않았으며, 수정 결과도 사용자 디자인 승인과 구분한다.

이전 랜딩은 Gummble MCP의 [Customer.io](https://gummble.com/screens/sc_b297e91c0e7644d2b645b2eae0533bcd)·[Linear](https://gummble.com/screens/sc_d7c4a98458284c159ba3c5a518fbc21a)를 참고했다. 사용자가 설명량과 구성을 다시 거부하여 최신 랜딩은 2026-12-02 직접 확인한 [토스](https://toss.im/)·[배달의민족](https://www.baemin.com/)의 큰 사진과 짧은 제목, 간단한 행동 진입을 참고해 재구성했다. Gummble의 해당 검색은 Linear 또는 결과 없음으로 반환되어 토스·배민 화면을 MCP에서 확인한 것으로 기록하지 않는다. 두 사이트의 사진·로고·문구를 복사하지 않았다.

랜딩 사진 `public/images/reading-cafe.jpg`는 [Haberdoedas의 Unsplash 원본](https://unsplash.com/photos/man-looking-at-phone-at-a-cafe-counter-8-fl-PriNh8)이며 [Unsplash License](https://unsplash.com/license)를 확인했다. 1920px JPEG를 프로젝트에서 직접 제공하여 런타임 외부 이미지 요청은 없다. 사진은 읽는 상황을 보여주는 이미지이며 실제 사용자 후기나 Kostolany 앱 사용 인증으로 표시하지 않는다.

콘텐츠 사진도 2026-12-02 각 원본의 무료 [Unsplash License](https://unsplash.com/license) 표시를 확인해 900×675 JPEG로 직접 제공한다. 글의 주제를 보여주는 이미지이며 특정 기업과의 제휴나 추천을 의미하지 않는다.

| 파일 | 사진 출처 |
| --- | --- |
| `public/images/content-interest.jpg` | [Mikhail Mamaev — 은행 건물](https://unsplash.com/photos/deutsche-bank-building-facade-with-repeating-pattern-3TQkfBOB4-E) |
| `public/images/content-prices.jpg` | [Ella — 마트 진열대](https://unsplash.com/photos/a-display-in-a-grocery-store-filled-with-lots-of-apples-D4I943pL8t0) |
| `public/images/content-business.jpg` | [Mihály Köles — 유리 외벽 건물](https://unsplash.com/photos/a-very-tall-building-with-a-lot-of-windows-p8rkN3RghYw) |

## 검증

```powershell
npx.cmd playwright install chromium
npm.cmd run check
```

`check`는 타입·lint·Playwright·배포 빌드를 순서대로 실행한다. 브라우저 검사는 4175·4176 포트를 사용하고 종료 시 자체 서버를 정리한다. 미설정/설정된 문의 상태를 별도 Vite 모드와 캐시로 실행하기 위해 테스트 명령에만 `--bypass-lock`을 사용한다. 실제 사용자 개발 서버를 재사용하거나 종료하지 않는다. 테스트용 `example.test` 주소는 운영 설정에 반영하지 않는다.

실제 브라우저 캡처와 실패 근거는 Git에서 제외한 `test-results/`에 생성한다. 검사 범위와 미검증 항목은 [작업 결과](../TODO/WEB_SUPPORT_01_RESULT.md)에 기록한다.

## 공개 전 남은 일

1. 실제 운영자·문의 수신 주소·출시 지역을 확정하고 수신 및 회신을 확인한다.
2. 앱의 실제 수집 항목, 이용 목적, 위탁·이전, 보유/파기, 연령 정책을 확정하여 개인정보 처리방침을 완성한다.
3. 게시물 권리·이용 허락, 신고·차단·검토·이의 제기 및 계정 삭제의 대상·기간·예외를 확정한다. 초안 표시와 시행일은 실제 검토 완료 후 변경한다.
4. 실제 삭제 처리 및 앱 내부 삭제 경로를 구현한다. 외부 안내 페이지는 앱 내부 계정 삭제 기능을 대신하지 않는다.
5. HTTPS 공개 주소에 `dist/`를 배포하고 `/`, `/contents`, `/launch`, `/support`, `/privacy`, `/terms`를 직접 열어도 `index.html`로 연결되도록 SPA fallback을 설정한다. 로그인·지역 제한 없이 접근할 수 있는지 확인한다.
6. 초안용 `index.html`의 `noindex, nofollow`를 공개 정책에 맞춰 검토하고 앱과 스토어의 지원·개인정보·삭제 URL을 실제 공개 주소로 연결한다.

참고 공식 기준: [Apple 앱 심사 지침](https://developer.apple.com/app-store/review/guidelines/), [Google 사용자 데이터 정책](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en), [Google 계정 삭제 안내](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en). 페이지 제작, 실제 정책·처리 절차, 공개 배포와 심사 결과는 각각 별도 상태다.
