# 서비스7 인증·계정 FE 연결 첫 묶음 — 2026-12-15

**후속 2026-12-16:** [관심사·Follow·온보딩 전이 실제 연결](FE_ONBOARDING_CONNECTION_RESULT.md)을 진행했다. 아래 온보딩 읽기만 연결/저장 미연결이라는 문장은 당시 범위이며, 새 source·격리 시험·실제 사전 등록과 아이폰 확인은 후속 기록에서 구분한다.

**최신 인계:** [현재 작업·재시작·다음 휴대폰 연결](CURRENT_WORK_HANDOFF.md)을 먼저 확인한다. A~I절의 미실행/차단 표시는 각 기록 시점의 근거이며, 사용자 승인 후 실제 DB 적용·서버 시작 결과는 J절에 이어 기록했다. 이전 실패 기록은 보존한다.

## A. 범위·착수·현재 판정

착수 HEAD `697baf92680bff8ae5dbf6b7548d0b895cdba441` (`feat: add membership revalidation and Apple history recovery`), index·작업 트리·미추적 목록은 비어 있었다. 06:42:25 UTC에 추적 파일 1,779개의 SHA-256을 `BE/build/reports/fe-auth-account-stage7/baseline.json`에 보존했다. 이전 929개 성공은 이번 실행 수치로 합산하지 않는다. 저장소와 상위 경로에 적용 AGENTS.md가 없음을 확인했다. 기존 Supabase 자료·원본 DDL·Flyway V1~V5·OpenAPI·Web·medium은 변경하지 않는다. 이번 커밋/push/배포는 수행하지 않는다.

**제품 adapter 구현 및 로컬 격리 검증과 실제 Supabase·기기 연결은 별도다.** 착수 시 FE/BE의 실제 연결 설정 파일과 비운영 Auth 대상이 없었다. Supabase connector도 제공되지 않았다. 따라서 원격 프로젝트·메일 발송·운영/공유 DB에 접속하지 않았다. 연결 정보가 없어도 가능한 코드·시험·실패 수정은 진행했다.

기존 Medium 이메일/코드 화면과 navigation을 재사용한다. 로그인 성공을 임의 fixture 계정으로 바꾸지 않는다. 현재 범위는 이메일 인증·세션·본인 계정·온보딩 **현재 진행 조회/진입**이다. 실제 관심사/Follow/온보딩 전이 저장, 프로필 편집·사진 저장은 다음 연결 범위로 남긴다. 새 source의 미연결 저장은 명시 오류이며 mock 성공을 반환하지 않는다. 앱의 나머지 기능 전체가 서버에 연결됐다는 뜻은 아니다.

## B. 요구·원본·계약·구현

| 요구·원본 | 확정 계약과 구현 | 실행 근거 |
| --- | --- | --- |
| AUTH-001/002, 보관 Logging in 이메일·6자리 코드 | `supabaseAuthGateway`: 공식 Auth SDK의 `signInWithOtp`/`verifyOtp`. 로그인 `shouldCreateUser=false`, 가입 true. 실제 OTP를 화면에 출력하거나 fixture 5분 수명을 적용하지 않음 | gateway 시험, ConnectedAuthNavigation, 실제 Node→Auth HTTP 대역 |
| AUTH-003/004, 취소·로그아웃·복원 | `createConnectedAuthSource`: 후보→현재 세션→AppUser 분리; `AuthProvider/createAuthStore`의 계정·요청 세대. foreground 갱신 한 곳, SDK 자동 갱신/영속화/URL 감지 끔 | 동시 refresh·일시 실패·확정 만료·로그아웃 응답 유실·앱 재시작·늦은 응답 시험 |
| ACC-001/002, ACCOUNT §2.1·인증 세션 결속 | Auth subject와 AppUser UUID 분리. GET `/v1/me`→needsInitialization이면 PUT `/v1/me/bootstrap`. 후보 저장 시 operationId와 가입 이름 고정. GET ready면 재초기화하지 않음 | 실제 PostgreSQL에 한 AppUser, bootstrap 응답 유실 후 복원, AccountApiIntegrationTest의 동시 최초 생성/rollback |
| AUTH-005/006, 기존 온보딩 진행 | 실제 GET `/v1/me/onboarding`; existing의 null step은 FE의 complete에만 대응. GET 기본 행 생성 없음. `accountResponse`에서 union/null/version/소유자·대명사·진행 상태 검증 | HTTP 대역이 아닌 실제 Spring DTO, onboarding_progress·receipt 0행 확인, 기존 OnboardingApiIntegrationTest |
| SET-002 현재 계정 표시 | 실제 이름·이메일과 본인 profile read. 사진은 AST 접근 미연결이므로 fixture URL로 대체하지 않음 | 실제 AppUser 응답, 다른 userId read 거절 |

직접 대조한 FE는 AuthProvider/createAuthStore/createEmailAttempt/emailAuthSource, AppNavigator, 온보딩 session/source 및 관련 navigation 시험이다. 보관 `medium/flows/Logging in/ANALYSIS.md`와 Onboarding 분석을 읽고, Logging in 원본 `04_sc_1d3dc01005c343c18427fe2c199e4075.png`와 `05_sc_10e0a1c6f1154b3b85f8d5ed18b692d7.png`를 열었다. 이메일 입력→코드 입력 화면은 관찰 근거이고, 원본 화면이 Supabase·세션 저장·DB 멱등성을 증명하지는 않는다. 실제 기기 시각 비교는 미실행이다.

## C. 세션·저장·실패 경계

- `createAuthRuntime`이 앱 조립에서 실제 source를 주입한다. `EXPO_PUBLIC_AUTH_MODE=mock`을 명시할 때만 기존 미리보기를 사용한다. 설정 누락/오류는 실제 모드의 실패이며 자동 mock 전환이 없다. 기존 소셜 버튼은 유지하지만 미연결 제공자로 인증 성공을 만들지 않는다.
- `@supabase/auth-js@2.120.0`은 인증 전용이다. 업무 데이터에 `supabase.from`/Data API를 사용하지 않고 Spring으로 전송한다. 별도 앱 JWT 발급은 없다. 공개 키는 `sb_publishable_` 형식만 받으며 기존 BE와 같이 legacy anon JWT를 자동 대체하지 않는다.
- refresh는 한 세대에 한 요청이다. issuer는 구성에 고정하고 subject·`session_id`를 결속한다. refresh 전후 세션이 달라지면 기존 명령을 재전송하지 않는다. JWT 내용 해석은 클라이언트 요청 수명 비교이며 서버 서명 검증을 대신하지 않는다. 업무 401 뒤 갱신/같은 payload 자동 재전송은 최대 한 번이다. bootstrap 명령 ID는 바뀌지 않는다.
- SDK 내부 refresh 재시도를 중첩하지 않도록 refresh HTTP는 adapter에서 한 번 보낸다. 429 Retry-After 및 최소 30초 갱신 실패 대기를 적용한다. 일시 장애로 계정/보안 저장 세션을 지우지 않는다. 확정 만료는 세션 경계를 종료한다. 공급자 회전 응답 자체를 잃었거나 기기 저장에 실패한 경우 재로그인이 필요할 수 있으며 무손실을 보장하지 않는다.
- 현재 기기 logout은 `scope=local` 응답을 확인한 뒤 로컬 계정을 제거한다. 전송 전 logoutPending을 보안 저장하고, 결과 불명 동안 refresh를 금지한다. 재시작은 같은 세션 해제 확인부터 수행한다. 401/403 하나만 성공으로 해석하지 않고 Auth 현재 사용자 확인까지 거친다. 이미 발급된 JWT의 남은 수명은 별도 한계다.
- `expo-secure-store@57.0.4`의 native Keychain/Keystore 경계를 사용한다. Expo57.0.33의 권장 native 버전에 맞춘 `expo-crypto@57.0.4`로 UUID를 생성한다. 토큰을 AsyncStorage·navigation·로그에 저장하지 않는다. SecureStore 항목은 최대 500 code points(최대 2,000 UTF-8 bytes), 포인터 교체와 pending 정리 기록으로 부분 저장·중단을 구분한다. 성공 포인터를 바꾼 후 정리 실패는 확정된 새 세션을 실패로 되돌리지 않는다. 재시작 시 비활성 조각만 정리한다. 실제 OS 백업/재설치/잠금 동작은 아직 미검증이다.
- 웹 미리보기는 메모리 저장이다. 브라우저 재실행 영속 복원을 native 보안 저장 검증으로 주장하지 않는다. SDK 생성/초기화/해제 수명은 요청 안에 한정한다. SDK의 웹 다중 인스턴스 경고와 실제 브라우저 실행은 후속 확인 대상이다.
- HTTP는 redirect error/no-store, 전체 10초와 응답 UTF-8 256KiB 수용 상한을 둔다. native fetch가 본문을 버퍼링하는 경우 수신 중 메모리의 엄격한 스트리밍 상한을 검증한 것은 아니다. 공급자 원문/URL/토큰을 에러 메시지로 전달하지 않는다.

## D. 규칙 추적·별도 재검토

| 규칙 | 적용 위치·판정 근거 |
| --- | --- |
| ENG-RULE-001/002·ENG-DESIGN-001 | 사용자 승인한 실제 인증 도입이 종전 fixture 단계 제한보다 우선. 기존 UI/모의 회귀를 보존하고 실제 연결 미확인을 분리 |
| API-SPEC-001·API-COMPAT-001 | ACCOUNT/DTO와 FE runtime parser 대조; BE/OpenAPI 변경 없음. 기존 source 인터페이스의 선택 확장 |
| API-SEC-001·SB-AUTH-001 | 인증 공급자와 Spring 권한 분리, 현재 사용자 확인, JWT 세션 결속, 타인 profile 호출 차단, safe error |
| API-WRITE-001·BE-TX-001~004 | 고정 bootstrap operation/payload, 과거 후보 복원. BE 기존 계정 자연키·잠금·원자성·재시도 그대로 사용하고 실제 Account 통합 회귀 |
| BE-ARCH-001/002·BE-SEC-001·BE-QUERY-001 | BE 제품 변경 없음. 테스트에서 제품 모듈과 기존 JDBC/인증 경로 사용. 신규 SQL·인덱스·공급자 worker 없음 |
| BE-DOC-001 | 신규 Kotlin 시험의 선언 첫 줄 한글 KDoc; koreanDocCheck/formatCheck |
| DB-MIG-001·DB-INDEX-001·DB-DOC-001·SB-DB-001 | 전용 PG에 기존 V1~V5 적용, 별도 migration/runtime 역할, migration/schema 시험. 실제 Supabase에 migration 실행하지 않음 |
| FRONT 상태·보안·시험 규칙 | runtime JSON 검사, source/store/UI 분리, StrictMode·취소·복원·401 경합·로그아웃·보안 저장 실패·iOS/Android Jest 및 native bundle 구분 |
| SB-FILE-001 | 이번에 Storage 접근·사진 업로드/서명·파일 정책 변경 없음 |

자기 재검토이며 별도 에이전트/제3자 검수로 표현하지 않는다. 새로 발견한 결함을 실패 시험으로 확인한 뒤 수정했다.

| 발견 | 수정 전 근거 | 수정·영향 검증 |
| --- | --- | --- |
| 명시 logout 이벤트와 store 응답이 겹쳐 기존 가입 진입 소실 | `review-reproduction.log` 첫 실패: dialog null | 명시 logout은 호출 store만 화면 전이 확정. 연결 UI 로그아웃 실패/재시도와 기존 모의 회귀 |
| 저장 포인터 확정 후 이전 조각 삭제 실패를 refresh 저장 실패로 오판 | 같은 로그 두 번째 실패 | 정리 journal과 현재 포인터 구분, 재시작 정리. vault 시험 |
| abort를 무시하는 응답 본문이 10초 이후에도 끝나지 않음 | 같은 로그 세 번째 실패: 제한 시간 초과 | 전체 Promise 기한과 abort 정리. 가짜 시간에서 수신 중단 반례 통과 |
| 같은 계정의 다른 Auth 세션으로 갱신될 때 결속 검사가 부족 | ACCOUNT §2.1 코드 대조 | session_id·subject 확인, gateway 거절과 401 대기 중 재로그인/이전 payload 미전송 시험 |
| SDK 비동기 dispose를 기다리지 않음 | 설치한 2.120.0 source의 initialize/dispose 반환형 대조 | initialize와 dispose 완료를 요청 수명 안에서 대기. 마지막 gateway·HTTP 영향 재검증 |
| refresh 오류의 현행 `code`와 종전 `error_code` 분류 차이 | `refresh-rejection-reproduction.log`: refresh 원본 부재400을 AUTH_REJECTED로 처리해 시험 실패 | 양쪽 오류 필드 지원, 확정 만료와 5xx 분리. `refresh-rejection-fixed.log` 및 최종 인증 시험 |
| 업무 API의 Retry-After 대기 보존 누락 | ACCOUNT §2.2와 request 경로 대조 | 429/503와 401 뒤 재전송 응답의 Retry-After를 보존하고 이른 수동 복구 송신 차단. 가짜 시각 경계 시험 |
| source 교체 시 이미 로그인한 source의 늦은 갱신과 실제→mock 계정 전달 | AuthProvider/취소 경로 재대조 | 수명 종료에서 현재 계정도 요청 세대를 무효화하되 저장된 복원 세션은 보존. 연결 source가 관련된 교체는 사용자 전달 금지. 마지막 80개 검사에 늦은 refresh 저장 불변 포함 |

초기 도구/시험 실패도 보존한다. `typecheck2.log`: 새 Jest mock generic 선언 오류, 수정 뒤 typecheck3/4/5 통과. `lint1.log`: AccountScreen의 중복 import 경고, 정리 뒤 lint2/3 통과. `backend-targeted1.log`: 새 Kotlin 시험 형식 오류 때문에 integration 미실행, formatApply 뒤 targeted2 통과. `auth-tests3.log`: 새 UI 시험이 실제 접근성 이름 `Sign in with Email` 대신 임의 이름을 기대해 4건 실패; 제품 문구를 바꾸지 않고 시험 선택자를 맞춰 `navigation-fix.log` 4건 통과. 전체 검사 기대값 완화·인증 우회 없음.

## E. 실제 실행 환경·결과

산출물 루트는 `BE/build/reports/fe-auth-account-stage7/`다. 설치 Node24.10.0은 `/opt/homebrew/opt/node@24/bin`에서 명시했다. 기본 shell의 Node22를 FE 실행에 사용하지 않는다. 새 npm 의존성은 고정 버전이며 설치 중 기존 Tiptap peer 경고는 `install.log`에 보존했다.

BE는 Corretto21.0.5·GradleWrapper8.14.3, 확인한 `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, Docker28.5.1, `docker.io/library/postgres:17.12-bookworm`을 사용했다. 기존 이미지 ID `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`를 재사용했다. DB/Spring/Auth/JWKS는 127.0.0.1 임시 포트만 사용한다. DB `kostolany_integration_stage7`, PG17.12·UTF8을 실제 조회했다. fixture_admin은 합성 준비 전용, `foundation_migration`과 `foundation_runtime`은 분리했다. DB 데이터는 시험 컨테이너의 `/var/lib/postgresql/data`에 있으며 사용자 작업 디렉터리를 mount하지 않는다. 시험 소유 컨테이너만 close/finally로 제거한다.

`FeAuthAccountIntegrationTest`는 FE 제품 TypeScript를 Node로 실행해 공식 Auth SDK→통제 Auth HTTP→실제 Spring JWT/JWKS→전용 PG 경로를 통과한다. 테스트만의 계정 인증 우회가 없다. 초기화 응답을 실제 commit 뒤 버려도 재시작 GET으로 기존 AppUser를 복구한다. OTP 1회, verify 1회, bootstrap 1회, logout 1회, refresh 0회. 온보딩 진행/receipt 기본 행은 0이다. 기기 SecureStore만 메모리 경계이며 실제 Supabase 성공 증거는 아니다.

이번 전체 FE 및 해당 BE 검사 결과·종료 코드·JUnit/UP-TO-DATE·해시는 최종 실행 기록에 이어 적는다. BE 통합은 계정/온보딩/FE 연결 대상으로 제한했으며 전체 929개 재실행이라고 표현하지 않는다. BE 제품과 DDL 변경이 없어 기존 모든 업무 통합을 반복하지 않는다.

## F. 필요한 설정·사용자 확인 순서

사용자가 제공할 최소 정보는 **비운영 Supabase Project URL, 해당 프로젝트의 Publishable key, 비운영 대상 확인**이다. key는 채팅보다 git-ignore된 `FE/.env.local`에 넣는다. [설정 예제](../FE/.env.example)를 복사하되 기존 파일은 덮어쓰지 않는다. `sb_secret_`·service_role·DB 비밀번호를 FE에 넣지 않는다. Publishable key는 앱에 포함할 수 있는 공개 식별값이고 로그인 사용자 권한은 access token이 담당한다. [공식 API keys](https://supabase.com/docs/guides/getting-started/api-keys), 2026-12-15 열람.

```dotenv
EXPO_PUBLIC_AUTH_MODE=server
EXPO_PUBLIC_SUPABASE_URL=https://<development-project>.supabase.co
EXPO_PUBLIC_SUPABASE_PUBLISHABLE_KEY=sb_publishable_<local-value>
EXPO_PUBLIC_API_ORIGIN=https://<approved-development-api-origin>
```

Spring API origin은 Supabase URL과 별개다. 서버의 `APP_AUTH_ISSUER`, `APP_AUTH_JWKS`, `APP_AUTH_AUDIENCE`, `APP_AUTH_ALGORITHMS`, `APP_AUTHUSER_PUBLISHABLEKEY`, DB runtime 설정은 [BE 설정 계약](../BE/README.md)대로 실제 대상을 확인한 뒤 로컬 비밀 공급 경계에서 설정한다. 일반적인 issuer/JWKS 경로를 곧바로 검증 완료로 취급하지 않는다. 비운영 DB의 auth.users와 AppUser FK·기존 적용 이력 V1~V5·runtime 권한을 먼저 확인한다. 지금 DB 비밀번호를 채팅으로 요청하거나 원격 DB에 변경하지 않았다.

메일 설정은 **6자리 OTP 템플릿**과 허용된 시험 수신자를 확인해야 한다. `signInWithOtp`의 기본 템플릿은 magic link일 수 있으므로 기존 코드 입력 화면과 연결하려면 `{{ .Token }}`을 사용하는 설정이 필요하다. 로그인은 미가입자를 자동 생성하지 않고 가입만 허용한다. 실제 메일 제한·만료 설정은 원격 확인 대상이다. [공식 이메일 인증](https://supabase.com/docs/guides/auth/auth-email-passwordless), 2026-12-15 열람. 이번에는 callback을 소비하지 않는 OTP 방식이며 기존 `kostolany` scheme을 유지한다. redirect 허용 목록·OAuth·설치/미설치 딥링크를 확인했다고 하지 않는다.

Native 세션 보존은 새 SecureStore plugin을 포함한 개발 앱 재빌드가 필요하다. JS/Hermes export는 설치·메일 수신·Keychain/Keystore 성공의 대체 근거가 아니다. [Expo SecureStore](https://docs.expo.dev/versions/latest/sdk/securestore/)와 설치된57.0.4 구현, [Supabase React Native](https://supabase.com/docs/guides/auth/quickstarts/react-native), [세션 계약](https://supabase.com/docs/guides/auth/sessions)을 2026-12-15 확인했다. OS 재설치/백업/잠금과 실제 회전 실패는 기기에서 검증해야 한다.

설정 연결 후 직접 눌러볼 순서:

1. 앱 시작→프로필→로그인→이메일. 예시 계정/모의 코드가 표시되지 않고 실제 시험 메일로 코드를 받아야 한다. 잘못된 코드에서는 계정에 진입하지 않는다.
2. 가입은 기존 Create account→이름/이메일→코드. Auth 성공 뒤 서버 계정과 기본 읽기 목록이 한 번만 생성되고 서버의 온보딩 현재 단계로 진입해야 한다. 관심사/Follow 전이 저장은 이번 미연결 범위이므로 다음 API 연결 전 완료 성공으로 처리하면 안 된다.
3. 서버 응답 유실/통신 차단 후 Retry 또는 앱 재시작. 같은 저장 후보/operation으로 복구하고 새 계정·새 OTP 검증을 자동 반복하지 않아야 한다.
4. 앱 background→foreground 및 재실행. 같은 현재 계정 복원, 만료 전 갱신, 일시 장애 시 실패 표시, 확정 세션 만료 시 로그인 안내를 확인한다.
5. 로그아웃 취소→실패→재시도. provider 해제 확인 전 완료 표시를 하지 않고 성공 뒤 기존 가입 진입으로 돌아간다. A→B→A, 코드 검증/계정 조회 중 닫기 뒤 이전 응답이 새 계정을 바꾸지 않아야 한다.
6. 실패 시 FE의 안전 오류 분류와 서버 X-Request-Id를 확인한다. 토큰/OTP/공급자 원문을 복사해 로그나 이슈에 붙이지 않는다. 설정 누락·메일 전송 실패·JWT/JWKS 실패·bootstrap 실패·기기 저장 실패를 분리한다.

후속은 비운영 Auth/API/DB 연결 확인→실제 이메일/세션·기기 검증→실제 토픽/Follow/온보딩 전이의 source 연결이다. 프로필 사진·구매·공급자 worker·코스톨라니 고유 기능으로 범위를 넓히지 않는다. 조건부9행6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03과 서비스8~10 미착수는 유지한다.

## G. 최종 실행·보존·인계

명령 전체·UTC 시작/종료·종료 코드는 산출물의 `backend-final-command.json`, `fe-final-commands.json`, `review-final-commands.json`, `auth-final-commands.json`, `closing-commands.json`에 보존했다. 복합 실행 wrapper의 종료0과 내부 개별 명령 실패를 혼동하지 않는다.

| 실제 실행 | 결과·한계 |
| --- | --- |
| FE 전체 Jest, 07:03:40~07:13:51 UTC | 344 suites, **1,991 통과·2 실패·1 기존 platform skip**, exit1. 실패2개는 App 시험의 모의 기본 모드 가정이다. 그대로 로그를 보존하고 해당 시험을 명시 mock 모드로 수정했다. 설정 없는 server 모드 차단 시험도 별도로 추가했다. 이후 전체 녹색 재실행을 했다고 표현하지 않는다 |
| App 수정 후 대상 재실행 | iOS/Android 14개 통과, 실패0. `app-mode-fixed.log/json`. 기존 iOS 전용 NativePassageText 높이 시험을 Android에서 `it.skip`하는1건은 이번에 변경하지 않음 |
| 인증·기존 온보딩/탐색 경계 회귀 | `auth-final-regression`113개 통과. 이 실행 중 추가된 source 수명 보완과 App 시험 변경 때문에 입력4개 차이가 기록됐고, 마지막 고정 소스 실행으로 해당 범위를 다시 확인함 |
| **마지막 고정 소스 FE 검사**, 07:14:18~07:15:59 UTC | typecheck0, lint0, 인증 core/gateway/vault·StrictMode UI·App·AuthBoundary **80개 통과, 실패/skip0**. `closing-inputs.json`581개 입력이 실행 전후 변경0. 전체 FE 반복 없이 새 수정 영향 범위를 확인함 |
| BE 해당 전체 검사 세트, 07:01:15~07:03:00 UTC | formatCheck·koreanDocCheck·architectureTest·test·계정/온보딩/FE integrationTest·migrationTest·schemaCommentTest·check·bootJar, exit0. 보존 JUnit143개: 단위83·문서2·구조3·통합49·migration5·schema1, 실패/오류/JUnit skip0. 문서2는 이 명령에서 UP-TO-DATE였고 별도 대상 실행에서 실제 재실행함 |
| 마지막 제품 FE→실제 Spring/PG 재실행, 07:13:41~07:14:45 UTC | `auth-final-http` exit0, 실제 HTTP 시험1개 통과. 제품 FE 최종 수정 시각07:13:21 이후 실행. formatCheck 실행, kotlin 문서 검사는 직전 실행본 UP-TO-DATE. 원래929개 전체 통합 재실행은 아님 |
| Expo 의존성 검사 | `npx expo install --check` **exit1 유지**. 기존 @expo/metro-runtime57.0.18→57.0.19, expo57.0.33→57.0.34, image-manipulator57.0.22→57.0.23, image-picker57.0.21→57.0.22, notifications57.0.25→57.0.26 권고. 기존 버전5개를 이번 인증 작업에서 일괄 변경하거나 검사 제외하지 않음. 새 SecureStore/Crypto57.0.4는 설치된 Expo의 bundledNativeModules `~57.0.4`와 일치 |
| Native JS/Hermes export | iOS 07:13:53~07:14:43, Android07:14:43~07:15:19 UTC, 각각 exit0. 최종 제품 소스 이후 생성. FE/dist 아래 git-ignore 산출물이며 APK/IPA 설치·실기기 검증은 미실행 |

전체 FE 실행에는 기존 SharingNavigation/VirtualizedList의 act 경고가 남아 있다. 이를 숨기거나 기기 렌더 성공으로 바꾸지 않았다. 전체 실행의 App 실패와 새로운 인증 결함은 영향 범위 재실행에서 해소했다. Expo 기존 패키지5개 호환성 권고와 실제 native 빌드·기기 검증은 여전히 남아 있으므로 모든 검사/연결 완료로 표현하지 않는다.

최종 HTTP 전용 자원은 DB127.0.0.1:55001, Auth/JWKS127.0.0.1:56866, Spring127.0.0.1:56878이었다. 컨테이너 `3d0ecd46e92c2ce637d90cba68733cf7a4b231b59b99c03ec6d1efcda6842483`의 종료 표식, Spring context 종료, Node/HTTP executor 종료를 `final-fe-http.xml`에 보존했다. 최종 Docker 목록에서 실행 중 컨테이너0을 확인했다. 다른 자원에 prune/일괄 종료를 하지 않았다.

원본 BE 제품/AGENT 설계·DDL/OpenAPI/Web/medium 보호 대상817개는 착수 hash와 변경0. `preservation-jar.json`, `source-ddl-hashes.json`에 SHA-256을 남겼다. BE 제품 수정이 없어 bootJar는 **UP-TO-DATE**였으며 재생성했다고 주장하지 않는다. 기존 JAR SHA-256은 `90a013ec7ad8d09deb4376fcfd6ed87fb4f92ec69a2b1226760dc56b450839a1`, 제품 클래스999개와 현재 컴파일 결과가 바이트 일치한다. 검증 대상 FE581개는 마지막 고정 소스 검사에서 변경0이다. index는 비어 있고 HEAD는 착수와 같다.

**종료 판정:** 인증·계정 연결 adapter와 격리 검증 범위는 구현했다. 실제 비운영 Supabase·API/DB 대상, 이메일 템플릿/수신·JWKS·세션 설정 확인은 정보 대기이며 실기기 확인은 미실행이다. 운영 준비 완료나 Medium 재현 전체 완료가 아니다. 실제 알림 기기 등록이 연결되면 NOT-007 세대/세션 해제를 provider logout보다 먼저 적용하는 후속도 함께 검증해야 한다. 환경 값을 바꾼 뒤에는 Metro와 앱을 재시작하고 SecureStore plugin이 반영된 개발 앱을 사용한다. 커밋/push/배포는 하지 않았다.

## H. 사용자 설정 저장 뒤 실제 Auth 읽기 점검

2026-12-15 07:26:31 UTC, 사용자가 `FE/.env.local` 저장을 알린 뒤 값 노출 없이 다시 검사했다. Supabase Project URL과 Publishable key가 존재하고 형식 검사를 통과했다. 이 파일은 Git ignore 대상이며 추적되지 않는다. `EXPO_PUBLIC_API_ORIGIN`은 아직 비어 있고, 현재 실행 환경과 BE의 `.env`/`.env.local`에서 서버 Auth·DB 설정을 확인하지 못했다. 별도 프로세스의 설정이나 원격 DB 상태까지 부재라고 판정한 것은 아니다.

입력된 HTTPS Supabase origin에 redirect와 자동 재시도 없이 GET 두 번을 실행했다. 요청별 10초·응답 256KiB 상한을 적용했고 원문·호스트·키를 기록하지 않았다. 명령 종료0, 안전한 결과는 `BE/build/reports/fe-auth-account-stage7/supabase-readiness-*.json`에 보존했다.

| 실제 점검 | 결과 | 확인하지 않은 범위 |
| --- | --- | --- |
| `/auth/v1/settings`, 해당 Publishable key 사용 | HTTP200, 이메일 인증 활성, 신규 가입 허용, 이메일 자동 확인 비활성 | OTP 템플릿·SMTP·시험 수신자·실제 메일 수신 |
| `/auth/v1/.well-known/jwks.json` | HTTP200, ES256/EC 공개 키1개, Node 공개 키 import 성공 | 실제 발급 JWT의 서명·issuer/audience·현재 signing key·회전 |
| 업무·계정 변경 | 요청0 | 로그인·가입·DB 초기화·migration·bootstrap·실기기 |

[Supabase signing keys](https://supabase.com/docs/guides/auth/signing-keys)와 [API keys](https://supabase.com/docs/guides/getting-started/api-keys)를 같은 날짜에 다시 열람했다. 문서 확인, 실제 공개 Auth endpoint 성공, 사용자 로그인 성공은 각각 다른 증거다. 개발/테스트 대상 여부와 Spring 실행 위치·기존 서버 설정 파일 경로를 사용자에게 확인 중이다. 실제 DB 연결 대상·적용 이력·runtime 역할은 이어서 확인해야 한다.

설정 재점검 중 별도 진단에서 미설치 `dotenv`를 참조해 실패했으며, 의존성을 추가하지 않고 Node24의 `process.loadEnvFile`로 재실행했다. 제품 결함이나 제품 검사 실패로 집계하지 않는다. 직전 고정 소스 FE581개와의 비교는 변경0이었고 이번 후속은 설정 읽기·외부 GET·기록만 수행했으므로 동일 전체 검사를 반복하지 않았다. 루트 `.DS_Store`, 기존 프로세스와 Supabase 자료를 보존했다. 실제 연결 전체 완료 판정은 계속 보류한다.

2026-12-15 후속으로 DB 연결 정보 입력용 `BE/.env.local`을 새로 만들었다. 기존 파일 부재·Git ignore를 확인하고 배타적 생성·권한0600을 적용했다. `SUPABASE_DB_CONNECTION_URI`와 별도 `SUPABASE_DB_PASSWORD`는 연결 상태 점검용이며 Spring runtime의 관리자 자격으로 자동 사용하지 않는다. 사용자가 두 값을 저장한 뒤 존재 여부만 확인했고 원문은 출력하지 않았다.

07:42:02 UTC 직접 접속 대상이 앞서 확인한 Auth 프로젝트의 DB 호스트와 일치함을 확인했다. 기본 주소 조회/TCP 시도는 `ENOTFOUND`였고, 07:42:21 UTC 별도 DNS 확인에서 IPv4 레코드0·IPv6 레코드1, 해당 IPv6 주소의 TCP 연결은 `EHOSTUNREACH`였다. 각각 `db-network-*.json`, `db-address-family-*.json`에 안전한 분류만 기록했다. 진단 명령 자체 종료0과 DB 연결 실패를 구분한다. 비밀번호 인증·SQL·migration·DB 변경은 아직 실행하지 않았다.

현재 네트워크의 대안은 Dashboard에서 제공하는 **Session pooler** URI다. 호스트와 접속 사용자 이름은 Dashboard 원본을 사용하고 프로젝트/리전에서 임의로 조합하지 않는다. 동일한 별도 비밀번호를 유지하되 새 URI의 실제 접속·TLS·DB 구조와 V1~V5 이력·최소 권한 역할을 다음에 검증한다. [공식 DB 연결 안내](https://supabase.com/docs/guides/database/connecting-to-postgres)를 2026-12-15 대조했다. 이번 연결 실패를 비밀번호 오류나 원격 스키마 부재로 판단하지 않는다.

## I. Session pooler 실제 접속·설정 보완·최초 적용 대기

사용자가 Session pooler URI를 저장한 뒤 07:48:48 UTC 네트워크 연결이 성공했다. URI의 접속 계정 접미사와 FE Auth 프로젝트의 일치를 검사했으며 값은 출력하지 않았다. 최초 Java 기본 신뢰 저장소의 TLS 접속은 SQLSTATE08006·SSLHandshakeException/인증 경로 확인 실패로 종료2였다. [공식 SSL 안내](https://supabase.com/docs/guides/platform/ssl-enforcement)와 Supabase 공식 문서가 직접 연결한 공개 `prod-ca-2021.crt`를 확인하고 다운로드했다. 인증서 파일 SHA-256은 `700723581420dd1ac98fd7e9ac529f0ef210eadcaf87fc868a3ad7d114c2f3b7`이다. TLS/호스트 검증을 낮추지 않고 `verify-full`과 공식 CA를 적용했다.

07:51:20 및07:55:24 UTC 실제 PostgreSQL17.12·UTF8·read_only=on 접속과 조회가 성공했다. app/public 업무 테이블0, Auth 사용자0, app/app_migrations·Flyway 이력·검사한 앱 역할 부재를 확인했다. 현재 관리 주체는 auth USAGE·auth.users REFERENCES 자체 권한이 있지만 이를 별도 역할에 재부여할 grant option은 없다. 역할·스키마 생성 권한은 있다. 07:58:13 UTC 추가 조회로 이 차이를 확인했다. 기본 신뢰 실패·성공·권한 확인은 `db-readonly-*.json`에 분리해 보존했다. 원격 DB에는 DDL/DML·Auth 계정 생성·데이터 변경을 실행하지 않았다.

| 발견·규칙 | 수정 전 근거 | 수정·검증 |
| --- | --- | --- |
| Session pooler의 `역할.프로젝트ref` 계정 형식을 runtime 설정이 거절; SB-DB-001·BE-KT-001 | `pooler-config-reproduction`07:53:29~07:53:45, exit1·시험1개 실패 | 공식 pooler5432에서만 역할+소문자 영숫자20자 ref 허용. 관리자 역할·다른 host·transaction 포트·잘못된 결속 거절. 실제 접속 후 관리 권한 검사는 유지 |
| migration 명령에 별도 CA 전달 경로 없음; SB-DB-001·DB-MIG-001 | 실제 원격 TLS 신뢰 실패와 제품 설정 대조 | `MIGRATION_SSLROOTCERTIFICATEPATH`를 검증해 Flyway JDBC `sslrootcert`로 전달. 기존 URL verify-full·비밀 분리 유지. 경로/설정 시험 및 실제 제품 DataSource 연결 확인 |

수정 파일은 `RuntimeDatabaseProperties.kt`, `DatabaseMigration.kt`, `ConfigurationTest.kt`다. Kotlin 선언 바로 위 한글 KDoc과 설정의 안전한 오류 이름을 유지했다. 07:54:30~07:55:08 설정 대상 formatCheck·koreanDocCheck·test는 종료0이었다. 이어 07:56:31~07:58:49에 formatCheck·koreanDocCheck·architectureTest·test·foundation/계정/온보딩/FE 연결 integrationTest·migrationTest·schemaCommentTest·check·bootJar를 실행해 종료0, 입력 변경0을 확인했다. 기존 전체929개를 재실행한 것은 아니다.

최종 JUnit은 **149개 통과, 실패/오류/skip0**: 단위85·문서2·구조3·통합53·migration5·schema1이다. 로그의 Gradle plugin 설정 검사 `SKIPPED`는 JUnit skip과 구분한다. compileKotlin/compileTestKotlin·원본 migration 생성 등6개 task는 UP-TO-DATE였고, 실행 task10개에는 위 시험 task와 bootJar가 포함된다. 이번 bootJar는 실제 재생성했으며 SHA-256 `ee93e357a973783d7b6083ac17378184950776b8d9278b5d60ee260b8f0fd55d`, 제품 클래스999개가 컴파일 결과와 바이트 일치했다. 상세 명령·시각·종료 코드·원본 DDL 해시·JUnit 사본·자원 종료는 `pooler-backend-regression.json/log`, `pooler-final-verification.json`, `pooler-final-junit/`에 보존했다. 전용 시험 컨테이너 종료 뒤 실행 컨테이너0을 확인했고 기존 Supabase 자료·다른 프로세스는 보존했다.

07:59:16 UTC에는 새 JAR의 실제 `DatabaseMigration.configured`가 만든 DataSource로 동일 원격 DB에 연결해 read_only=true와 history 부재를 확인했다. `migrate()`는 호출하지 않았으며 결과는 `db-product-readonly-*.json`에 기록했다. 따라서 CA 전달은 설정값 비교만의 근거가 아니다. 실제 runtime 역할 로그인은 역할 생성 전이므로 미검증이다.

현재 FE의 Supabase URL·Publishable key는 유지하고 `EXPO_PUBLIC_API_ORIGIN`은 아직 빈 값이다. Spring을 실행한 뒤 검증할 앱 실행 위치에 맞춰 설정한다. [원격 최초 적용안](../BE/build/reports/fe-auth-account-stage7/remote-initialization-plan.md)은 기존 V1~V5·74개 테이블·854개 컬럼과 제한된 runtime 역할 생성, worker 비활성화, 실패 시 이력 보존을 명시한다. 현 프로젝트의 관리 주체로 최초 migration을 별도 실행하는 대안과 관리 자격을 Spring에 주입하지 않는 경계를 설명했다. 원래 요청에서 운영 DB 변경을 제외했고 사용자는 실제 Supabase 프로젝트라고 설명했으므로, 구체적인 적용안을 확인 요청했다. 사용자는 이어서 진행을 승인하고 **먼저 Git 커밋한 뒤 진행**하도록 지시했다. 이 커밋 시점에는 **원격 최초 적용·Spring 상시 실행·실제 로그인·기기 확인을 아직 하지 않았다.**

커밋 직전 FE 최종 검증 입력581개 및 BE 후속 검사 입력을 다시 대조해 변경0을 확인했다. 기존 전체 FE 실패·수정·대상 재검증, Expo 의존성 권고와 미검증 범위는 G절 기록을 유지한다. 실제 비밀 설정 두 파일은 ignore·비추적이며 루트 `.DS_Store`는 별도 로컬 파일로 제외한다. 이후 승인된 원격 최초 적용과 로컬 서버 실행 결과는 다음 기록으로 구분한다.

## J. 승인 후 실제 Supabase 적용·Spring 실행·휴대폰 인계

사용자는 최초 앱 스키마 적용·제한 권한 역할·Mac Spring 실행을 승인한 뒤 먼저 Git 커밋하도록 요청했다. **2026-12-15 17:04:21 KST**, `602dacc222d892d70ae79c3a5dc045a67d554c98` (`feat: connect email authentication and account sessions`)에 제품·시험·기록34개 파일을 커밋했다. 당시 실제 DB 변경과 서버 시작은 커밋 이후 단계였다. 사용자 설정·비밀·build 산출물은 제외했다.

다음 명령은 저장소 루트에서 Node24로 `BE/build/reports/fe-auth-account-stage7/approved-initialize.cjs <mode>`를 실행한 것이다. 비밀은 private 파일에서 읽어 Java 표준 입력으로만 전달했고, 로그는 허용된 구조 정보와 오류 분류만 보존한다. 적용안의 Gradle 명령 대신 **동일한 검증 제품 JAR의 `DatabaseMigration.configured(...).migrate()`**를 별도 Java 프로세스에서 호출했다. 새로운 SQL migration 구현이나 원본 변경은 없다.

| UTC 실행 시각 | mode/명령 | 종료·관측 |
| --- | --- | --- |
| 08:10:55~08:10:56 | preflight | exit0. 대상 결속, PG17.12·UTF8, app/history/역할 부재, 관리 주체의 Auth FK 참조 권한 재확인 |
| 08:11:06~08:11:28 | migrate | exit0. V1~V5 적용5개, Flyway validate 성공. 파일 단위 적용 이력 보존 |
| 08:11:35~08:11:37 | role | exit0. `kostolany_runtime` 생성·app DML/함수 권한을 한 거래로 확정. 임의 비밀번호는 SCRAM 검증값으로 DB에 전달 |
| 08:11:57~08:11:59 | inspect | exit0. app 테이블74·컬럼854·함수7·FK174, 실제 주석928개 위반0, RLS0. 관리 구조 digest 동일, Auth 사용자/Storage 객체/bucket/public 테이블 모두0 |
| 08:12:03~08:12:04 | runtime | exit0. 새 제한 역할로 verify-full 실제 접속, read_only=true, app_user0 |
| 08:12:46~08:12:56 | `node BE/build/auth-account-local/server.cjs start` | 실행기 exit0, Spring 기동 완료. Corretto21.0.5·127.0.0.1:8080, Java PID85722. 서버는 계속 실행 |
| 08:16:26 | 실제 GET `/v1/me` | 진단 exit0.401 AUTH_REQUIRED, no-store·requestId. 미인증 거절이며 실제 로그인 성공 근거가 아님 |

V1~V5 checksum은 각각1615734480,407308755,880048247,1544798505,706178311이다. 원본 DDL/checksum·자동 DDL·clean/baseline/repair는 변경/실행하지 않았다. 관리 자격은 Spring 프로세스에 전달하지 않았다. runtime은 LOGIN·NOINHERIT·최대5연결, superuser/createdb/createrole/replication/bypassrls=false·membership0, app USAGE/DML/함수 EXECUTE만 승인했다. database/schema CREATE·TRUNCATE/TRIGGER·auth/storage/history USAGE는 없고 제품 시작 권한 검사를 통과했다. SB-DB-001·DB-MIG-001·DB-DOC-001의 실제 접속/적용 근거다. 원격 DB에 위반 fixture를 삽입하지 않았으며 제약/동시성의 격리 검증과 구분한다.

실행기·runtime.json·PID/로그는 `BE/build/auth-account-local/`, CA·안전한 관측 결과는 `BE/build/reports/fe-auth-account-stage7/`에 있다. runtime.json 권한0600·Git 제외를 확인했다. `approved-{mode}-{시각}.json`, `actual-server-http-check.json`이 위 실행 근거다. 원격 DB와 로컬 서버를 사용자의 요청대로 남기며 시험 자원 정리와 혼동하지 않는다. DB는 실제 Supabase에 유지된다. 파일별 목적·재시작/종료·build 정리 전 비밀 보존 주의는 [현재 인계](CURRENT_WORK_HANDOFF.md)에 적었다.

사진·Unsplash·구매/복원/통지·멤버십 재검증/Apple 이력·음원·기기 challenge의 예약 worker는 모두false다. 운영 상품/키·fixture·Auth 사용자·Storage 자료를 생성하지 않았다. 실제 Supabase 쓰기는 승인한 앱 스키마·이력·제한 역할 초기 적용 범위다. 이후 운영 활성화나 임의 데이터 초기화의 포괄 승인을 뜻하지 않는다.

사용자는 **실제 휴대폰**에서 시험하고 본인 명의 Apple/Google 개발자 계정으로 진행하겠다고 알렸다. 기종(iPhone/Android/둘 다), 개발자 등록·결제·앱 서명 준비는 아직 확인하지 않았다. 개발자 등록과 앱 내부 구독 구매 검증을 구분한다. FE의 실제 Auth 설정은 유지했고 API origin은 아직 빈 값이다. 폰의 localhost가 Mac과 다르므로 기종별 연결 경로를 확인한 뒤 설정한다. 실제 OTP 메일·JWT·bootstrap·SecureStore·재실행·계정 전환은 계속 미검증이다.

이번 후속의 제품 소스와 DDL은602dacc에서 바뀌지 않았고 동일 전체 검사를 반복하지 않았다. JAR 해시는 I절과 동일하다. 인계 문서 작성 직전 main·origin/main이602dacc로 일치하고 작업 트리/index가 비어 있음을 확인했다. 사용자 추가 요청에 따라 현재 상태 문서와 관련 최신 안내를 커밋하고 origin/main에 push하는 범위까지 진행한다. 실제 push 결과는 Git 원격 ref와 최종 보고로 확인한다.

## K. 인계 push 후 사용자 요청에 따른 로컬 종료

현재 인계 문서는 `91f88e0cca3a9e576a48bdb6b2d36863423cf88b` (`docs: record auth connection progress and device handoff`)로 커밋했다. 08:20:14~08:20:16 UTC `git push origin main` 종료0, `ls-remote`의 main과 로컬 HEAD 일치·작업 트리 변경0을 확인했다. 문서 링크·비밀 비포함 검사를 수행했으며 CommonMark 각괄호 링크를 처음 진단기가 잘못 해석한 오탐은 검사기를 수정하고 정상/부재 링크 반례로 확인했다. 제품 코드·기존 실패 기록은 변경하지 않았다.

사용자가 이어 Docker 등을 모두 종료하도록 요청했다. 기존 실행 자원과 다른 터미널 자원을 구분한 뒤 `server.cjs stop`으로 이 작업의 Java PID85722에 SIGTERM을 보냈다. **08:22:34 UTC 종료143**, supervisor85721 종료,8080 listener 부재를 확인했다. 이는 요청한 정상 종료 절차이며 Spring 시작 실패가 아니다.

확인한 Unix socket에서 실행 컨테이너0을 두 번 확인한 후 `docker desktop stop --timeout 30`을 실행해 종료0을 받았다. 이후 Docker Desktop 앱/backend 프로세스0, status 조회의 비실행 안내를 확인했다. `gradlew --status`에서 IDLE인 Corretto Gradle23032와 식별한 Kotlin compiler24416만 SIGTERM으로 종료했다. VS Code 관리 Gradle2990·다른 프로젝트 Node33333/81402는 보존했다. Docker 이미지/volume, 실제 Supabase 데이터, private 설정/CA/JAR를 삭제하지 않았다.

종료 기록은 `BE/build/auth-account-local/server-state.json`, `BE/build/reports/fe-auth-account-stage7/local-shutdown.json`과 실행 로그에 있다. 다음 세션은 [현재 인계](CURRENT_WORK_HANDOFF.md)의 재시작 절차를 사용하며 서버가 계속 살아 있다고 가정하지 않는다. 종료 이후에도 API origin·실기기 기종·실제 로그인 미검증 상태는 동일하다.

## L. 2026-12-16 iPhone 연결 재개와 서명 계정 경계

재개 HEAD는 `7fe775a07090e3ecb67c9aa3469456c6b286ba20`이며 시작 시 index·미커밋·미추적 변경0을 확인했다. 현재 제품 코드 기준602dacc와 전날 실행/종료 기록을 유지한다. 이번에는 새 Git 커밋·push를 요청받지 않았다.

02:13:26 UTC 기존 `server.cjs start`로 제한 권한 Spring을 시작했고 02:13:37 기동 완료를 확인했다. Java PID26847·supervisor26844, loopback8080이다. 02:18:10 UTC 미인증 GET `/v1/me`는401 `AUTH_REQUIRED`, `private, no-store`, requestId 헤더를 반환했다. 기존 JAR 해시와 예약 worker 비활성 설정을 확인했고 migration·DB 초기화·Docker 시작은 실행하지 않았다. 이는 실제 사용자 인증 성공 검증이 아니다.

Xcode27.2(27B52)와 USB 연결된 iPhone12mini(iOS26.6.1)의 paired·connected·개발자 모드를 확인했다. 기기 고유 식별자는 인계/일반 로그에 복사하지 않았다. 기존 생성 iOS 파일40개를 `BE/build/reports/fe-auth-iphone-20261216/ios-before-prebuild`에 보존하고 Node24에서 `expo prebuild --platform ios --no-install --no-clean`을 실행했다. 02:15:21~02:15:22 UTC 종료0, package.json 변경0이다. 이어 기존 `FE/ios`에서 `pod install`을 실행해 02:15:50~02:16:17 UTC 종료0, SecureStore native 의존성 포함을 확인했다. 보고서 경로의 prebuild/pod-install 로그·JSON에 실행 결과를 남겼다. 이 단계는 앱 컴파일·서명·기기 설치 성공을 의미하지 않는다.

Mac의 Apple Development 인증서1개를 발견했지만 사용자 확인 전에 사용하지 않았다. 사용자는 **해당 인증서가 대표님 소유이며 사용하면 안 되고 본인 계정을 따로 사용해야 한다**고 명시했다. 기존 인증서/계정은 보존하며 이 프로젝트 서명에 선택하지 않는다. 로컬에서 추출했던 잠정 팀 값은 승인된 서명 설정으로 간주하지 않고 비활성화한다. 생성 Xcode 프로젝트에 DEVELOPMENT_TEAM 설정이 없음을 확인했으며 앱 서명·프로비저닝 발급·설치를 실행하지 않았다.

다음 설치 조건은 사용자가 Xcode Settings → Apple Accounts에서 송재근님 본인 계정을 추가하고 본인 팀임을 확인하는 것이다. [Apple 기기 실행 안내](https://developer.apple.com/documentation/Xcode/running-your-app-on-simulated-or-physical-devices)를 2026-12-16 확인했다. 계정 비밀번호를 채팅으로 받지 않는다. 휴대폰용 HTTPS API 연결 경로도 아직 준비 전이며 `EXPO_PUBLIC_API_ORIGIN`은 빈 값이다. 외부 터널·Metro·실제 OTP·bootstrap은 실행하지 않았다. 이번 변경은 로컬 준비와 문서 기록이며 제품 전체 검사를 재실행한 것으로 집계하지 않는다.

이후 사용자가 Xcode Apple Accounts의 두 계정 중 본인 계정과 대표님 계정을 명시적으로 구분했다. 허용/제외 계정은 권한0600의 로컬 `BE/build/auth-account-local/ios-signing.json`에 기록했으며 이메일 원문은 Git 문서에 복사하지 않았다. 본인 팀 연결과 개발 인증서는 아직 확인 전이므로 팀 값은 null을 유지한다. Xcode 계정 캐시의 불투명 식별자나 다른 사람의 기존 인증서를 본인 팀의 근거로 사용하지 않는다. 기존 계정·키체인·인증서는 변경하지 않는다.

서명 전 생성 native 설정을 대조하니 `aps-environment=development`가 기존 백업에도 존재했다. 이번 prebuild가 새로 추가한 권한이 아니며 임의로 제거하지 않았다. 무료 Personal Team은 원격 푸시 자격을 제공하지 않으므로 본인 팀의 상태에 따라 인증 시험용 서명 구성과 실제 푸시 연결을 구분해야 한다. [Expo 푸시 자격 요건](https://docs.expo.dev/push-notifications/push-notifications-setup/)을 2026-12-16 확인했으며 유료 가입·푸시 설정/발송을 대신 수행하지 않았다. 백업과 현재 생성물의 비교에서 변경 파일은 `Kostolany/Info.plist`, `Podfile.lock` 두 개였고 Git 추적 native 파일은0개였다.

사용자는 이어 **본인 Personal Team으로 진행**하도록 정했고 Xcode의 해당 팀 화면에서 On Device Testing·0 Provisioned Devices를 확인했다고 알렸다. 이는 팀 화면 확인이며 기기 프로비저닝/설치 완료가 아니다. 로컬 `PersonalTeam.entitlements`에는 원격 푸시 항목만 제외한 값을 준비하고, 생성 Xcode 프로젝트의 앱 Debug `CODE_SIGN_ENTITLEMENTS`에만 연결했다. 원본 entitlements와 Release 설정은 보존했고 두 plist 형식 검사는 종료0이었다. 변경 전 project.pbxproj도 보고서 경로에 별도 보존했다. 앱 프로젝트를 Xcode로 열었으며 사용자가 본인 Personal Team을 선택하면 실제 팀 ID·서명 인증서·프로파일의 결속을 확인한다. 대표님 팀 자동 선택이나 유료 가입을 수행하지 않는다. 이 Debug 빌드로 원격 푸시 성공을 주장하지 않는다.

02:48:31~02:56:46 UTC `xcodebuild -workspace FE/ios/Kostolany.xcworkspace -scheme Kostolany -configuration Debug -sdk iphoneos -destination generic/platform=iOS -derivedDataPath BE/build/reports/fe-auth-iphone-20261216/ios-derived-data -jobs 4 CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY= DEVELOPMENT_TEAM= build`가 종료0으로 완료됐다. 실제 실행에는 workspace·derivedDataPath의 절대 경로를 사용했다. 컴파일 오류0이며 서명 비활성화가 명시된 명령이다. 이후 `codesign -dv` 종료1의 `not signed at all`을 확인했다. 이는 예상한 미서명 산출물 검증 결과이며 빌드 실패가 아니다. 앱 실행 파일 SHA-256은 `08934e8bc875866b2ba33a5ceacc9edcf7babf6f46b31b5d8159db511546f4f9`다. 서명·기기 설치·실제 로그인은 미실행이다. 이 컴파일은 Personal Team용 서명 입력 연결 전 시작한 것으로, 본인 팀 설정 후 최종 서명 빌드는 별도로 수행한다. 실행/산출물 근거는 `ios-unsigned-build.log/json`, `ios-unsigned-artifact.json`에 있다.

사용자의 프로젝트 Team 선택 뒤 Xcode 캐시의 `재근 송 (Personal Team)`·무료 팀 속성과 프로젝트의 단일 팀 ID가 일치함을 확인했다. 해당 팀 OU를 가진 Apple Development 인증서가 유효한 서명 identity임을 대조하고 로컬 signing guard에 결속했다. 대표님 인증서는 선택하지 않았다. 실제 연결 iPhone의 식별자는 로컬 파일로만 관리한다.

03:01:09~03:01:18 UTC 첫 서명 빌드는 자동 서명에 인증서 fingerprint를 직접 지정해 Pod 대상의 provisioning 설정 충돌로 종료65였다. 이를 `CODE_SIGN_IDENTITY=Apple Development`와 본인 `DEVELOPMENT_TEAM` 고정으로 바꾸고 대상별 기본 서명 설정을 유지했다. 03:02:14~03:08:25 두 번째 실행은 컴파일 이후 `ExpoImageManipulator.framework` 서명에서 `errSecInternalComponent`, 종료65였다. 대기 중 codesign 명령이 본인 인증서 fingerprint를 사용함을 확인했으며 사용자는 승인 창에서 ESC를 눌렀다고 알렸다. 암호를 자동 입력하거나 키체인을 초기화/삭제하지 않았다. 실제 입력 암호는 어떤 파일에도 기록하지 않는다. 사용자 요청에 따라 03:11:33 UTC 같은 본인 팀으로 세 번째 증분 빌드를 시작했으며 결과는 `ios-personal-team-build-3.log/json`에서 확인한다. 첫 두 실패 로그/JSON도 보존한다. 기기 설치와 실제 로그인은 아직 미실행이다.

세 번째 서명 빌드는 **03:11:59 UTC 종료0**이었다. `codesign --verify --deep --strict` 성공, 실제 서명 TeamIdentifier·entitlement의 팀·프로파일 TeamIdentifier 일치, 연결 아이폰 포함·기한 유효·원격 푸시 권한 부재를 확인했다. 프로파일 만료는2026-12-23 02:59:37 UTC이며 실행 파일 SHA-256은 `25354d8e5cc2366fb0a8c3fd3493d95dedf31bcc131c0a16b38cb183ea59096b`다. 근거는 `ios-signed-artifact.json`이다. 03:12:30~03:12:37 `devicectl device install app` 종료0·outcome success로 실제 iPhone에 `com.kostolany.mobile` 설치를 확인했다. 앱 삭제·기존 사용자 데이터 초기화는 실행하지 않았다.

03:13:21 Node24 Metro를 시작했고 supervisor54109·Metro54110,8081 `/status`의200 `packager-status:running`을 확인했다. Spring8080은 loopback을 유지한다. 03:14:30 기기 launch는 종료1·CoreDevice10002/FBS Security로 거절됐다. 메시지는 서명·entitlement 또는 명시적 개발자 신뢰를 확인하도록 안내한다. 로컬 검사가 성공한 상태에서 기기의 본인 개발자 앱 신뢰 여부를 먼저 확인하도록 안내했으며 아직 UI 실행 성공으로 판정하지 않는다. 실행/설치 결과는 `iphone-install.json`, `iphone-launch.json`, 기기 식별자가 포함된 원본은 권한0600 로컬 파일로 분리했다.

휴대폰용 API 연결은 별도다. loopback 프록시 초안은 GET `/v1/me`, GET `/v1/me/onboarding`, PUT `/v1/me/bootstrap`만 허용하고 실제 권한은 Spring이 검사한다. 합성 HTTP 대역으로 정상 전달·헤더 제한·다른 경로/명령 차단·1MiB 초과·대역 장애8개를 확인했으며 실제 업무 쓰기와 외부 호출은0회다. 임시 HTTPS 연결의 Cloudflare 경유와 시험 후 종료를 설명하고 사용자에게 방식을 물었다. 아직 터널 실행·API origin 변경·실제 OTP·bootstrap은 하지 않았다. 이것은 제품 API 추가나 전체 회귀 재실행이 아니다.

## M. 임시 HTTPS 연결과 개발 서버 없이 실행할 앱 준비

사용자가 추천한 임시 HTTPS 방식으로 진행하도록 승인했다. Homebrew 자동 업데이트·설치 후 정리를 비활성화한 채 cloudflared2026.12.0을 설치했고 상시 서비스 등록은 하지 않았다. `phone-connection.cjs`는 loopback 프록시와 임시 터널만 소유하며 start/stop/status를 제공한다. 최초03:17:40 연결은 공급자의429로 실패했고 상태·로그를 보존했다. 종료 후79초가 지난03:19:02 한 번 재시도해 임시 HTTPS 주소 발급·연결에 성공했다. 이는 상시 호스팅/운영 배포가 아니다.

외부 HTTPS를 통해 `/v1/me`, `/v1/me/onboarding`의 미인증401 `AUTH_REQUIRED`·no-store·requestId와 비허용 자산 경로404를 확인했다. 실제 계정 쓰기0이며 JWT 권한 검사는 기존 Spring 경로를 유지한다. 기존 `FE/.env.local`이 Git에서 제외되고 API origin만 비어 있음을 재확인한 뒤 그 한 값만 설정했다. 기존 값은 권한0600 로컬 백업으로 보존했다. 자체 소유 Metro만 재시작했으며 이 시점 supervisor57180·Metro57181이다. 실제 터널 PID/주소는 로컬 `phone-connection-state.json`을 읽고 종료 시 같은 실행기의 stop을 사용한다. 현재 주소를 Git 문서에 넣지 않는다.

사용자는 본인 개발자 앱의 신뢰 설정 후 앱이 열리지만 `No script URL provided` 오류가 나온다고 알렸다. 기존 앱에 `main.jsbundle`이 없고 Debug의 `SKIP_BUNDLING=1`로 Metro가 필요함을 재현했다. Mac에서 내장 packager 주소의 `/status`는200이지만 이것은 아이폰의 LAN 접근 성공을 입증하지 않는다. USB 연결만으로 Metro 네트워크 연결을 보장하지 않는다. 기존 RN0.86.3의 bundle URL provider는 packager를 찾지 못하면 내장 main.jsbundle을 사용하는 경로가 있어 앱 소스 수정 없이 로컬 빌드 구성을 보완했다.

기존 Expo 빌드 단계가 지원하는 미추적 `FE/ios/.xcode.env.updates`에 **`KOSTOLANY_BUNDLED_DEBUG=1`인 Debug 빌드만** SKIP_BUNDLING을 해제하는 설정을 추가했다. 비선택 Debug와 Release를 보존하는3개 조건 검사를 통과했다. 03:22:47부터 본인 팀의 네 번째 빌드를 시작했으며 실제 Auth·HTTPS API 공개 설정을 JS에 포함한다. 모의 성공이나 임의 LAN HTTP 허용으로 바꾸지 않았다. 최종 결과는 `ios-personal-team-build-4.log/json`을 확인한다. 임시 터널의 주소가 바뀌면 환경 갱신과 내장 JS 재빌드가 필요하다.

네 번째 빌드는 **03:23:31 UTC 종료0**, 컴파일 오류0이었다. 실제 앱의 main.jsbundle7,165,459bytes·SHA-256 `9da9c6dd8a73d5320ae3801dcf1150730a21ddf7409dffd0fc0a96f00d5f65ef`와 현재 HTTPS origin 포함을 확인했다. 서명 deep/strict 검사, 본인 팀·아이폰 포함 프로파일 검사를 다시 통과했다. 자체 Metro supervisor57180·Metro57181만 종료하고 03:24:27~03:24:35 앱을 삭제하지 않고 갱신 설치해 종료0을 받았다. 03:24:50~03:24:51 `devicectl device process launch --terminate-existing`는 **종료0·outcome success·PID22700**이었다. 이는 Metro 없이 프로세스 실행을 확인한 근거이며 실제 UI 표시·OTP·로그인·bootstrap 성공과 구분한다. 근거는 `ios-embedded-artifact.json`, `iphone-install-2.json`, `iphone-launch-3.json`이다. Spring과 승인된 HTTPS 터널은 사용자의 이어지는 실기기 확인을 위해 실행 중이다.


## N. 내장 Debug의 개발 도구 연결 오류와 Release 전환

12월16일 사용자가 Medium 로고 다음 `runtime not ready`와 `Cannot create devtools websocket connections in embedded environments`를 보고했다. M절의 설치·process launch 성공은 실제 JS 초기화 성공을 입증하지 못했다. 설치된 Expo57.0.33 `src/Expo.fx.tsx`는 `__DEV__`이면 `async-require/messageSocket.native.ts`를 초기화하고, 해당 코드가 내장 번들의 `bundleLoadedFromServer=false`에서 같은 오류를 던짐을 직접 대조했다. 앞선 Debug 강제 번들 방식은 이 실행 조건을 놓쳤으며 현재 해결 완료로 보지 않는다.

[Expo 로컬 빌드 문서](https://docs.expo.dev/guides/local-app-development/)를 2026-12-16 확인하고 개발 도구를 제외하는 표준 Release 구성을 선택했다. 앱/라이브러리 소스의 오류를 무시하거나 `node_modules`를 수정하지 않는다. Git 제외된 Xcode 앱 타깃 Release에 한해 기존 entitlement 기본 경로를 유지하면서 명령 인자로 본인 Personal Team용 파일을 선택할 수 있도록 바꿨다. 원격 푸시는 여전히 제외하며 대표님 팀·인증서와 제품 UI·인증 정책을 변경하지 않는다. 이전 native 프로젝트는 로컬 백업에 보존했다.

`build-personal-release.py`는 승인된 팀과 장치를 재검사하고 `xcodebuild -configuration Release -sdk iphoneos ... build`를 실행한다. 실제 Auth/HTTPS 공개 설정을 포함하되 로그에서 설정값·계정·기기/팀 식별자를 가린다. 실행 근거는 `BE/build/reports/fe-auth-iphone-20261216/ios-personal-team-release-build.log/json`이다. 최종 빌드·서명·설치·실행·UI 확인은 아래 결과로 구분한다.

Release 최종 결과 — 03:31:20~03:39:28 UTC 빌드 종료0, 컴파일 오류0. `ios-release-artifact.json`에서 JS4,309,541bytes·SHA-256 `c79c3f941b96ae52978540040377ab5b1bc0f2ed7b3bf0ebe98f3f2244000609`, 실행 파일SHA-256 `6f1f94e911355f3b0d287c98f74d6ba1f6951bff850c158ef0f149c6d3437767`를 확인했다. 원본 JS의 `__DEV__=false`, JS/바이트코드에서 제보 오류 문자열 제외, 현재 HTTPS origin 포함을 검사했다. Debug 번들에 같은 오류가 존재하는 수정 전 근거는 `embedded-debug-runtime-failure.json`에 보존했다. 서명 deep/strict와13개 앱/프레임워크 구성요소의 본인 팀·등록 아이폰·인증서를 확인했다.

03:39:51~03:39:59 앱 삭제 없이 Release 업데이트 설치가 종료0·success였고, 03:40:08 재실행도 종료0·success·PID22957이었다(`iphone-release-install.json`, `iphone-release-launch.json`). Metro는 중지 상태다. 실제 로그인 화면과 OTP·bootstrap은 사용자 화면 확인이 필요하며, process launch를 해당 성공으로 확대하지 않는다. 인증 HTTPS 경로는 이번에도 미인증401 `AUTH_REQUIRED`·private,no-store·requestId로 정상 응답했다. 제품 TypeScript·백엔드·DB·UI는 변경하지 않았고 전체 FE/BE 검사는 재실행하지 않았다. 이번 새 검증은 native Release 빌드·산출물·서명·설치·실행과 미인증 연결 검사다. Git 커밋/push는 하지 않았다.


사용자 후속 확인 — Release 설치 후 사용자가 “동작한다. 전부”라고 정상 동작을 확인했다. 앞선 로고 이후 개발 도구 오류는 사용자 관찰에서도 해소된 것으로 기록한다. 실제 OTP·bootstrap·세션 복원/갱신/로그아웃 각각의 수행 여부·서버 결과는 이 짧은 확인만으로 모두 검증 완료로 확장하지 않는다. 다음은 보유 Android 기기의 동일 흐름 확인이며, 현재 PATH·ANDROID_HOME·기본 SDK 경로에서는 adb를 찾지 못했다. Android 설치·실행은 아직 미검증이다.

사용자 정정 — Android 기기는 현재 없으므로 Android 실기기 연결은 보류한다. 아이폰 실제 인증·계정·세션 검증과 다음 온보딩 연결의 독립 작업은 계속할 수 있으며, Android 검증을 완료로 처리하지 않는다.

실기기 검증 범위 명확화 — 사용자는 앞선 “전부 동작”이 앱 실행 확인만을 뜻한다고 명시했다. 실제 이메일 인증·로그인·bootstrap·세션 복원/갱신·로그아웃은 아직 실행하지 않았으며 다음 사용자 조작으로 검증한다. 기존 UI의 Create account → Sign up with Email → 이름/본인 이메일 → Create account 순서로 최초 이메일 요청부터 확인한다.


## O. 실제 이메일 요청 거절과 발송 설정 확인 대기

사용자가 최초 가입 조작 뒤 “인증 정보를 확인해 주세요. 코드를 다시 요청할 수 있어요.”와 메일 미수신을 보고했다. 실제 요청 시도는 있었으며 OTP 수신·검증·앱 계정 초기화 성공은 아직 없다. `supabaseAuthGateway.fail`이 여러 공급자4xx를 `AUTH_REJECTED`로 합치므로 화면 문구만으로 이메일 오입력·가입 거절·발송 대상 제한의 어느 원인인지 확정할 수 없다.

2026-12-16 현재 FE의 실제 공개 설정으로 읽기 전용 `/auth/v1/settings`를 조회해200, email=true, disable_signup=false, mailer_autoconfirm=false를 확인했다. 이 공개 응답은 SMTP 구성·템플릿·실패 요청 로그를 제공하지 않는다. 진단 과정에서 추가 OTP 요청이나 사용자 생성·관리 설정 변경은 하지 않았다.

[Supabase 공식 SMTP 문서](https://supabase.com/docs/guides/auth/auth-smtp)를 같은 날 확인했다. 기본 SMTP는 조직 팀에 등록된 주소에만 발송하며 그 밖의 주소는 `email_address_not_authorized`가 될 수 있다. 이는 현재 사건의 확정 원인이 아니라 로그로 확인할 후보이다. [공식 오류 코드](https://supabase.com/docs/guides/auth/debugging/error-codes)의 code/status로 구분해야 한다. 또한 [공식 OTP 문서](https://supabase.com/docs/guides/auth/auth-email-passwordless)에 따라 기존 확인 계정의 Magic link or OTP와 신규/미확인 계정의 Confirm sign up 양쪽 템플릿에 `{{ .Token }}`이 필요하다. 실제 구성은 아직 확인하지 않았으며 사용자에게 인증번호·비밀번호를 요구하지 않는다. 다음 근거는 방금 `/otp` 실패 요청의 안전한 error_code/message다.


실제 실패 코드 확인 — 사용자가 제공한 2026-12-16 05:25:50 UTC 요청 로그는 POST `/otp` HTTP422, `otp_disabled`, `Signups not allowed for otp`였다. 원문 IP·사용자 식별 자료는 복사하지 않았다. [Supabase Auth 공식 소스의 OTP 분기](https://github.com/supabase/auth/blob/master/internal/api/otp.go)를 대조하면 `create_user=false`이고 대상 계정이 없을 때 같은 거절을 반환한다. 05:32:49 UTC 공개 설정 재조회도 이메일 허용·신규 가입 허용·이메일 확인 필요를 반환했다. 따라서 이번 로그를 SMTP 수신 주소 제한으로 판정하지 않는다. 실제 폰에서 가입 화면(이름 입력 포함)이었는지 로그인 화면이었는지 확인해야 하며, 기기 요청 본문을 수집하지 않은 상태에서 조작 실수나 제품 결함을 단정하지 않는다.

현재 제품 경로는 EmailLogin의 joining → createConnectedAuthSource → gateway.requestCode → 공식 SDK의 shouldCreateUser로 전달한다. 기존 `supabaseAuthGateway.test.ts`를 이번에 실제 실행해 iOS/Android 프로젝트2개·시험10개 전부 통과했고, 로그인 `create_user=false`·가입 `create_user=true` 송신을 확인했다. 이는 합성 공급자 경계 검증이며 실제 Android 기기 검증이 아니다. 이번 실행 시간3.704초·종료0이며 제품 코드를 변경하지 않았다.

DB 현재 상태도 기존 읽기 전용 probe로 실제 재조회했다. PostgreSQL17.12·UTF8·transaction_read_only=on, app 테이블74개, public 테이블0개, Auth 사용자0개, V1~V5 success 및 기존 checksum 일치를 확인했다. 최초 실제 적용은12월15일이며 이번에는 SELECT와 rollback만 수행했다. 근거는 `BE/build/reports/fe-auth-iphone-20261216/db-current-readonly.json`이다. DB 미적용으로 인한 오류가 아니며 초기 migration을 재실행하지 않는다.


## P. 가입 메일 수신 성공과 링크형 템플릿 불일치

사용자는 이전 요청에서 이름 없이 이메일만 입력했다고 확인했다. 이후 가입 경로로 진행해 `Confirm your email address` 메일을 실제 수신했고, 메일 링크 클릭 뒤 localhost 연결 실패를 보고했다. 최초 otp_disabled와 메일 미수신은 이 후속 성공과 구분해 보존한다. 실제 메일 수신은 확인됐으나 앱의 코드 검증·Spring 계정 초기화 성공은 아직 아니다. 링크의 Auth 처리 성공 여부도 최종 localhost 이동 실패만으로 확정하지 않는다.

현재 제품 UI와 gateway는6자리 코드를 입력받아 `verifyOtp(type=email)`을 실행한다. 2026-12-16 [공식 OTP 안내](https://supabase.com/docs/guides/auth/auth-email-passwordless)와 [메일 템플릿](https://supabase.com/docs/guides/auth/auth-email-templates)을 다시 대조했다. 신규/미확인 계정의 Confirm sign up과 기존 확인 계정의 Magic link or OTP 양쪽 본문을 `{{ .Token }}`으로 맞춰야 한다. 현재 localhost로 이동하는 링크를 Spring API origin으로 단순 교체하는 방식은 사용하지 않는다. 브라우저 콜백·딥링크를 새로 구현하지 않고 기존 OTP 계약을 유지한다.

관리자 설정 접근은 현재 연결돼 있지 않으므로 실제 템플릿 변경은 사용자 대시보드에서 수행할 단계로 남긴다. 공식 문서는2026-06-03 이후 생성된 Free 프로젝트의 기본 메일 사용 시 템플릿 수정 제한과 custom SMTP/Send Email hook/유료 플랜의 해제 조건을 설명한다. 해당 프로젝트의 생성일·플랜·편집 가능 여부는 미확인이다. 비밀번호·관리 키를 채팅으로 요청하거나 인증 확인을 끄지 않는다. 설정을 저장한 다음 새 메일 한 건으로6자리 코드 수신과 앱 검증을 확인하고, 발송 제한이 발생하면 반복 요청하지 않는다.


## Q. Custom SMTP·템플릿 저장과 실제 OTP 길이 불일치

사용자는 기본 메일의 템플릿 편집 제한을 확인한 뒤 Resend에 가입하고 API 키를 Supabase custom SMTP에 저장했다고 확인했다. Confirm sign up 및 Magic link or OTP 양쪽 템플릿도 저장했다고 확인했다. API 키·수신 주소·실제 코드는 기록하지 않는다. Resend 시험용 발신 주소는 `onboarding@resend.dev`이고 수신은 Resend 가입 주소로 제한된다. Resend 서비스 가입과 앱 계정 생성은 별개다. 실제 관리자 설정 조회로 SMTP/템플릿 저장을 독립 확인한 것은 아니다.

사용자의 디자인 요청에 따라 가입·로그인 HTML 두 개를 `BE/build/auth-account-local/email-templates/`에 작성했다. `{{ .Token }}`을 그대로 유지하고 외부 이미지·추적·미확정 유효 시간을 넣지 않았다. Chromium의390px 모바일 viewport에서 문서 너비390px를 확인했다. 브라우저 미리보기는 실제 메일 클라이언트 표시 검증과 구분하며, 실제 Supabase에 저장한 HTML과 로컬 파일의 일치는 미확인이다.

후속 실기기 실패: 사용자는 실제 메일에서8자리 코드를 받았지만 앱은6칸이라 입력할 수 없다고 보고했다. `EmailLogin.tsx`의6개 셀·maxLength6·정규식, `createEmailAttempt.ts`의6자리 제출 제한을 실제 소스로 확인했다. REQ-AUTH-002, API_OUTLINE/BOUNDARIES 및 DB_API_DETAIL/ACCOUNT의 사용자 입력 계약도 ASCII 숫자6자리다. 앞선 안내는 Token 템플릿만 확인하고 프로젝트의 OTP 길이 설정을 누락했다. 메일 템플릿의 Token 자체가 길이를6자리로 고정하지 않는다.

2026-12-16 Supabase 공식 Studio의 `AuthProvidersFormValidation.tsx`에서 `MAILER_OTP_LENGTH` / `Email OTP length`와 허용6~10자리, Management API의 `mailer_otp_length`를 확인했다. 공식 설명 문서의6자리 예시는 해당 프로젝트 설정의 실제 확인 근거가 아니었다. 원격 설정 값을 관리자 API로 읽은 상태는 아니므로8자리는 사용자 수신 관찰로 기록한다.

확정 계약 안의 조치: Authentication → Sign In / Providers → Email의 Email OTP length를6으로 저장하고 새 코드를 요청해6자리 수신·앱 검증·Spring bootstrap을 확인한다. 이전8자리 코드를 자르거나 템플릿에서 잘라 출력하지 않는다. 확인 메일을 끄거나 UI를 임의로8칸으로 바꾸지 않는다. 현재 조치 상태는 대시보드 설정 변경 및 새 코드 검증 대기이며 해결 완료로 기록하지 않는다.

이번 확인은 코드·계약·공식 설정 대조와 문서 보완이다. 제품 소스·DB·인증 정책의 임의 변경, 새 메일 요청, 실제 OTP 검증, FE/BE 전체 검사 재실행은 하지 않았다. 새 인증 코드 수신 후 실제 결과를 추가한다.

근거: [Supabase 공식 설정 소스](https://github.com/supabase/supabase/blob/master/apps/studio/components/interfaces/Auth/AuthProvidersFormValidation.tsx), [Auth 구성 변경 API](https://supabase.com/docs/reference/api/v1-update-auth-service-config). 기록 시각: 2026-12-16 06:07 UTC.


## R. 실제 이메일 OTP 로그인과 온보딩 진입 성공

OTP 길이를6에 맞추도록 안내한 뒤 사용자가 동작 성공을 보고했고, 후속으로 **로그인되고 관심사 선택 등 다음 화면으로 이동했다**고 명시 확인했다. 실제 아이폰에서 코드 수신·입력·로그인·온보딩 진입이 확인된 범위다. Q절의8자리/6칸 실패는 사용자 재시험에서 해소됐다. 이전 실패와 설정 누락 기록은 그대로 보존한다. 실제 OTP·세션 토큰·사용자 이메일은 수집하거나 저장하지 않았다.

이번에 Mac loopback Spring과 현재 임시 HTTPS의 GET /v1/me를 비인증으로 각각 재확인해 두 경로 모두401 AUTH_REQUIRED, private/no-store, requestId 존재를 받았다. Auth 성공·bootstrap의 서버 내부 실행을 이 비인증 검사만으로 증명하지 않는다. 사용자 기기의 로그인 후 온보딩 진입 관찰과 서버 연결 상태 재확인을 구분한다. 이번에는 사용자별 DB 행·인증 요청 로그를 별도 조회하지 않았다.

다음 실제 기기 검증은 앱 완전 종료→재실행의 세션 복원, 이후 로그아웃→로그인 재진입이다. 세션 갱신·갱신 실패·통신 장애·계정 전환·응답 유실은 아직 별도 확인이 필요하다. 관심사 선택 화면의 표시 성공을 관심사·Follow·온보딩 저장 API의 실제 연결 완료로 확대하지 않는다. Android 기기 검증, 다른 기능 연결과 조건부9행6사안은 그대로 남는다.

이번에는 문서만 보완했고 제품 코드·DB·설정을 직접 변경하거나 Git 커밋/push를 하지 않았다. FE/BE 전체 검사 재실행도 하지 않았다. 기록 시각: 2026-12-16 06:16 UTC.


사용자 후속 확인 — 앱을 완전히 종료하고 다시 연 뒤에도 로그인 상태가 유지된다고 명시 확인했다. 실제 아이폰 Release·Supabase 연결에서 재실행 복원이 동작한 근거이며, 만료 후 갱신·로그아웃·계정 전환까지 확인한 것으로 확장하지 않는다. 에뮬레이터 검사를 전부 수동 반복하는 계획이 아니라 실제 인증 공급자·iOS 보안 저장소·설치 빌드의 연결 확인이다. 같은 조건의 재실행 확인은 추가 변경이나 실패 없이 반복하지 않는다. 제품 코드 변경·추가 자동 시험·커밋·push는 수행하지 않았다. 기록 시각: 2026-12-16 06:20 UTC.


## S. 실기기 인증 기록의 커밋 전 확인

사용자가12월16일 로컬 Git 커밋을 요청했다. 대상은 이 결과 문서와 CURRENT_WORK_HANDOFF 두 파일이며 실제 아이폰 Release 실행, OTP 길이 불일치와 해소, 로그인·온보딩 진입·재실행 로그인 유지의 사용자 확인과 미검증 세션 경계를 반영한다. 재개 당시 커밋 미요청 기록과 과거 실패는 당시 이력으로 보존하고 현재 인계의 다음 순서를 갱신했다.

제품 FE/BE 소스·DDL·환경·서명 입력·실행 프로세스를 커밋을 위해 변경하지 않는다. native 생성물·메일 HTML 시안·실행 근거·비밀 설정은 기존 Git 제외 범위다. 문서만 변경하므로 제품 전체 검사는 반복하지 않고 diff 형식·문서 링크·변경 범위·비밀 비포함과 스테이징을 검사한다. 이번 요청에 push는 포함되지 않는다. 실제 커밋 식별자는 이 문서의 git log로 확인한다.
