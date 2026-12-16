# 다음 작업 시작점 — 본인 프로필 조회·수정 실제 연결

**최신 Git 요청 2026-12-16 17:30 KST:** 사용자 요청으로 검증된 프로필 연결과 아이폰 확인 기록18파일을 로컬 커밋 범위로 확정했다(`feat: connect profile editing to account APIs`). [커밋 전 확인](FE_PROFILE_CONNECTION_RESULT.md#h-커밋-전-확인)을 따른다. 아래 미커밋/커밋 금지는 각 당시 이력이며 push는 요청하지 않았다. 다음 사진 연결과 Local 등 개발용 UX 문구 정리는 아직 시작하지 않았다.

**최신 사용자 확인 2026-12-16 17:24 KST 기록:** A→본인의 다른 이메일 B→A 전환에서 프로필 혼입 없음과 A의 기존 값 유지를 사용자가 “ㅇㅇ 동작함.”으로 확인했다. 이번 아이폰의 정상 저장·재실행·Cancel·통신 실패 Retry·계정 격리 기본 흐름 확인 완료다. [프로필 결과 G절](FE_PROFILE_CONNECTION_RESULT.md#g-아이폰-사용자-확인)에 근거를 남겼다. 소개/대명사 개별 수동 확인·Android·사진 업로드는 별도이며 다음 권장 연결은 프로필 사진 선택/업로드/저장/표시다. 새 사진 작업은 아직 시작하지 않았고 프로필 작업의 미커밋·push 금지를 유지한다. 아래 계정 격리 대기는 당시 이력이다.

**최신 사용자 확인 2026-12-16 17:20 KST 기록:** 아이폰에서 통신 단절 중 Save 실패·입력 유지와 인터넷 복구 후 동일 입력 Retry 저장을 사용자가 확인했다. 정상 이름 저장·재실행 유지·Cancel·통신 실패 복구는 기기 확인 완료다. 계정 격리는 자동 시험 통과와 실제 두 계정 기기 확인 대기를 구분한다. [프로필 결과 G절](FE_PROFILE_CONNECTION_RESULT.md#g-아이폰-사용자-확인)에 기록했으며 제품 추가 변경·커밋·push는 없다. 아래 대기 문장은 당시 이력이다.

**추가 사용자 확인 2026-12-16 17:19 KST 기록:** 앱 완전 종료·재실행 후 저장한 이름 유지와 미제출 수정→Cancel 뒤 기존 이름 유지를 사용자가 확인했다. 프로필의 정상 저장·재실행·취소는 기기 확인 완료이며 다음은 통신 실패 후 입력 유지·Retry다. 계정 격리의 기기 확인과 Android는 잔여다. [프로필 결과 G절](FE_PROFILE_CONNECTION_RESULT.md#g-아이폰-사용자-확인)에 기록했고 미커밋 상태를 유지한다.

**최신 사용자 확인 2026-12-16 17:18 KST 기록:** 아이폰 Profile→Edit your profile→이름 변경→Save 안내 후 사용자가 “변경 됌”으로 반영 성공을 확인했다. [프로필 결과 G절](FE_PROFILE_CONNECTION_RESULT.md#g-아이폰-사용자-확인)을 우선한다. 재실행 후 유지·Cancel·장애 복구·계정 격리의 기기 확인은 아직 잔여다. 아래 저장 확인 대기는 당시 기록으로 보존한다. 문서만 갱신했고 이번 프로필 작업은 미커밋으로 유지한다.

**최신 작업 2026-12-16:** 사용자 요청으로 앞선 온보딩 작업을 `b9887d172cf05bd47e9234b1d4b61440500888aa` (`feat: connect onboarding to account APIs`)로 커밋했다. 이후 본인 프로필 ACC-003/004 연결은 **미커밋이며 push하지 않는다**. 현재 UI에서 이름·소개·대명사 조회/저장, 버전 충돌·같은 명령 복구·계정 격리를 연결했다. [이번 결과·아이폰 확인 순서](FE_PROFILE_CONNECTION_RESULT.md)를 최신 기준으로 사용한다. 사진 업로드/실제 표시·다른 FE 기능은 제외하고 저장 시 기존 서버 사진 ID를 보존한다. 아래 이전 ‘최신/다음/미커밋’ 문장은 당시 이력이다.

휴대폰 프록시는 본인 프로필 GET/PUT을 포함한10경로다. 임시 HTTPS 재발급의429 실패 이후 연결을 복구하고 `FE/.env.local`에 새 주소를 반영했다. 현재 실행 정보는 기존 private `phone-connection-state.json`에서 확인하며 주소·비밀값을 문서에 옮기지 않는다. origin 변경 때문에 이메일 OTP 로그인 재요청이 가능하다. 새 프로필의 실기기 저장/취소/복구는 사용자 확인 전이며 설치·자동 검증과 구분한다.

**이번 검증/설치:** FE348suite·2079시험 통과·기존 플랫폼skip1·실패0, 타입/lint 통과. Spring 계정/FE통합29개 통과 후 최종store수정에 따른3개 adapter를 재실행해 통과했다. 본인 Personal Team Release를08:08 UTC 아이폰에 업데이트 설치·실행했고 기존 앱 데이터는 지우지 않았다. 전용 시험 컨테이너는0개, 휴대폰용 Spring/HTTPS는 유지한다. 다음은 Profile→Edit your profile→Save·Cancel·실패 Retry의 실제 기기 확인이다. 기존 온보딩 정상 흐름을 다시 처음부터 검증할 필요는 없다.

**최신 사용자 확인 2026-12-16 16:43 KST:** Release8에서 알림 권한 오류 해소→Skip this step→Continue reading→앱 완전 종료·재실행 후 온보딩 미재노출을 사용자가 “다 동작해”로 확인했다. 관심사 저장·추천 단계 중간 재개를 포함한 **이번 아이폰 정상 온보딩 흐름 확인 완료**다. [연결 결과 H절의 후속 확인](FE_ONBOARDING_CONNECTION_RESULT.md#h-아이폰-알림-권한-조회-실패와-native-호출-수정)을 따른다. 아래 대기 표시는 당시 기록으로 보존하며, 확인된 같은 정상 흐름을 이유 없이 반복하지 않는다. 실제 추천 대상 Follow·통신 실패/계정 전환의 기기 검증·Android·원격 푸시는 잔여다. 제품 변경 없이 문서만 갱신했고 **커밋·push는 하지 않았다**.

**최신 수정 2026-12-16 16:39 KST:** 사용자가 Finish→Stay up to date 이동을 확인했으나 알림 권한 조회 오류를 보고했다. 무인수 Expo native 함수에 Promise가 `undefined` 인수를 전달하는 결함을 재현·수정했다. 수정 전 반례2실패, 수정 후 관련92시험·typecheck/lint 통과. **본인 Personal Team Release8 업데이트 설치·실행 완료**, 로그인 저장소와 서버 진행 보존. 다음은 알림 단계 오류 해소 확인→Skip this step→Continue reading→완료 후 재실행이다. [연결 결과 H절](FE_ONBOARDING_CONNECTION_RESULT.md#h-아이폰-알림-권한-조회-실패와-native-호출-수정)을 우선한다. 실제 화면 오류 해소·온보딩 전체 완료·원격 푸시는 아직 확인 대기이며 커밋·push는 하지 않았다.

**최신 수정·기기 확인:** 실제 아이폰 Next가400으로 실패해 등록한 관심사38개의 UUID v5 오류를 확인했다. 참조/receipt0개를 재확인한 뒤 이름·순서를 유지하며 UUID v4로 정정했다. FE 응답 검증을 강화했고 관련128시험·실제 Spring 연결2시험 통과, Release7 설치·실행 완료다. **16:28 KST: Next→Recommended for you 이동·빈 추천 안내·Finish 표시 성공, 16:30 KST: 앱 완전 종료 뒤 같은 추천 단계 재개를 사용자가 확인했다.** 다음은 Finish 이후 온보딩 완료와 완료 후 재실행 확인이다. [연결 결과 G절](FE_ONBOARDING_CONNECTION_RESULT.md#g-실제-아이폰-next-실패와-uuid-등록-자료-정정)을 따른다. 아래 Release6/전체2031개는 이 결함 발견 전 근거다.

**최신 후속 2026-12-16:** [이번 연결 결과와 아이폰 확인 순서](FE_ONBOARDING_CONNECTION_RESULT.md)가 현재 작업 원본이다. 착수 HEAD는 `2d5fccd1d25ea8d6c6207332b91a5097be04a176`, 커밋·push 금지 요청을 유지한다. 기존 UI로 관심사/Follow 저장·진행 전이·보안 저널 복구를 연결했다. 실제 Supabase에는 승인된 관심사38개만 추가했고 추천 작가·Publication·집계는 만들지 않았다. 현재 추천0건에서도 Finish→Skip→Continue reading이 가능하다. 아래 인증 첫 묶음의 미연결/3경로/PID는 당시 기록이다.

현재 프록시는 `FE/dev/phoneApiProxy.cjs`의8경로이며 private 실행기가 이를 불러온다. `phone-connection-state.json`의 현재 주소/PID를 사용한다. 터널 재시작으로 API origin이 바뀌어 `.env.local`과 내장 Release 번들을 갱신했다. 새 origin에서 로그인 재요청이 가능하다. 이전 인증·서버·실기기 기록은 삭제하지 않는다. 최신 검증·설치 여부는 결과 E절을 확인하고, 기기 완료로 확인되지 않은 항목을 완료로 옮기지 않는다.

**이번 최종 결과:** FE 전체346 suite/2031시험 통과·기존 플랫폼skip1, Spring 통합24개 통과와 최종adapter2개 재실행, HTTP419표본/위반 반례6개 확인. 늦은 Follow 결과 폐기·새 인증 범위 재조회 결함의 실패/수정 기록을 보존했다. 최종 Release6을 본인 아이폰에07:08 UTC 업데이트 설치·실행했다. 실제 관심사3개→Next→Finish→Skip→Continue reading, 중간 재개/실패 복구는 이제 아이폰에서 확인할 차례다. 전용 시험 컨테이너는0개이고 실제 휴대폰용 Spring/HTTPS 연결은 유지한다. 이번 변경은 미커밋이다.

최신 추가 확인: **2026-12-16 — 실제 아이폰 OTP 로그인·온보딩 진입·앱 재실행 로그인 유지 성공**. Resend custom SMTP·두 OTP 템플릿 저장 뒤 발견한8자리/6칸 불일치는 길이6 설정 안내 후 사용자 재시험에서 해소됐고, 사용자가 로그인 후 다음 온보딩 화면 이동을 명시 확인했다. **앱 완전 종료→재실행 뒤 로그인 유지도 사용자가 확인했다.** 해당 재실행 항목은 완료이며 같은 조건으로 반복하지 않는다. 실제 로그아웃·재로그인과 만료 갱신 등의 나머지 세션 항목은 별도로 구분한다. 관심사·Follow·온보딩 저장 연결 완료로 확대하지 않는다. 이번에 Spring loopback과 임시 HTTPS 모두 비인증 GET /v1/me의401·no-store·requestId를 재확인했다. 실제 로그인/초기화 서버 로그·DB 행은 별도로 확인하지 않았다. iPhone은 본인 Personal Team Release이고 Android 기기는 없다. 대표님 팀·인증서는 사용하지 않는다. 이전 실패·수정과 검증 범위는 [인증·계정 연결 결과](FE_AUTH_ACCOUNT_CONNECTION_RESULT.md)의 K~R절, 전체 순서는 [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md)을 따른다.

## 1. 직전 인증 첫 묶음 당시 단계와 완료 범위

프로젝트는 **Medium의 기존 기능·화면·흐름 재현 → 코스톨라니 고유 기능** 순서다. 아래 표는 서비스7의 **인증·계정 FE 실제 연결 첫 묶음 당시 기록**이다. 이후 관심사·Follow·온보딩 저장 연결 및8경로 프록시는 문서 맨 위의 최신 후속과 연결 결과를 따른다. 서비스8 전체 통합·서비스9 출시·서비스10 운영 완료 단계가 아니다.

| 구분 | 확인한 상태 | 남은 범위 |
| --- | --- | --- |
| 백엔드 API·DB 구현 | 기존 115개 제품 경로의 구현·격리 검증 및 전체 재검수 기록 존재. R01 멤버십 주기 재검증·Apple 이력 복구는 V5로 보완 | 모든 API의 실제 공급자·FE·기기 연결과 운영 준비를 의미하지 않음. 이번 인계 문서 작성에서 115개를 재시험하지 않음 |
| 인증·계정 FE 코드 | 이메일 OTP, 세션 저장·복원·갱신·로그아웃, 본인 계정 조회, 명시적 bootstrap, 온보딩 현재 진행 조회/진입 구현·커밋 | 아이폰 OTP 로그인·온보딩 진입·앱 재실행 로그인 유지는 사용자 확인. 만료 갱신·로그아웃·계정 전환은 후속 기기 검증 |
| 실제 Supabase Auth | 공개 설정·JWKS HTTP200 확인. 이메일 인증/가입 허용, ES256 공개 키 확인 | SMTP·두 템플릿 저장 후 길이 불일치 해소 및 실제 OTP 로그인은 사용자 확인. 관리자 설정값의 독립 조회·다른 계정 시험은 미실행 |
| 실제 Supabase PostgreSQL | V1~V5 최초 적용·검증 성공. 앱 테이블74개·컬럼854개·함수7개·FK174개, 테이블/컬럼 주석928개 위반0 | 사용자 기기에서 로그인 후 온보딩 진입 확인. 실제 사용자 DB 행·업무 저장은 별도 조회/검증하지 않음 |
| Mac Spring 서버 | `127.0.0.1:8080` 유지. 승인된 Cloudflare 임시 HTTPS → loopback 프록시 → 인증/계정3경로 연결. 미인증401·no-store·requestId와 비허용404 확인 | 이번 비인증 연결도401·no-store·requestId 확인. 실제 기기 로그인 후 온보딩 진입은 사용자 확인이며 상시 호스팅/배포는 아님 |
| FE 설정 | 실제 Auth 설정·server 모드를 유지하고 **임시 HTTPS API origin 설정 및 내장 JS 반영 완료** | 터널 종료/새 주소 발급 시 환경과 내장 JS 재빌드 필요 |
| 실기기 | iPhone12mini에 Release 업데이트 설치·process launch 성공(PID22957). 내장 Debug에서 발생한 Expo 개발 도구 오류 코드는 Release 번들에 없음 | 사용자가 OTP 로그인·관심사 선택 진입·완전 종료 후 로그인 유지를 명시 확인. 만료 갱신·로그아웃 등 나머지 세션 검증과 Android 기기는 잔여 |
| Apple/Google 개발자 계정 | **재근 송 (Personal Team)**·실제 서명·프로파일·등록 아이폰 일치 확인. 프로파일 만료2026-12-23 02:59:37 UTC. 대표님 팀/인증서 **사용 금지** | 무료 팀의 이번 로컬 앱은 원격 푸시 제외. 키체인 초기화·인증서 삭제는 하지 않음 |

이 첫 묶음 당시에는 관심사·Follow·온보딩 전이 저장도 연결 범위 밖이었다. 현재는 상단 후속에서 이 세 흐름을 연결했고, 프로필 편집/사진 저장과 나머지 기능은 별도 범위로 유지한다. 기존 mock 화면이 보인다는 이유로 서버 연동 완료로 판단하지 않는다. 미연결 저장을 mock 성공으로 숨기지 않는다.

## 2. Git 기준과 보존

- 12월16일 재개 HEAD는 `7fe775a07090e3ecb67c9aa3469456c6b286ba20` (`docs: record local development shutdown`)이고 시작 시 index·작업 트리 변경0이었다. 재개 당시에는 커밋·push 요청이 없었다. 이후 사용자가 이번 인증·실기기 연결 기록의 로컬 Git 커밋을 요청했다. 이번에는 push 요청이 없으며 아래 push 요청과 결과는 전날 기록이다.
- 현재 제품 코드 기준: **`602dacc222d892d70ae79c3a5dc045a67d554c98` — `feat: connect email authentication and account sessions`**, 34개 파일 변경.
- 선행 R01 기준: `697baf92680bff8ae5dbf6b7548d0b895cdba441` — `feat: add membership revalidation and Apple history recovery`.
- 12월15일 최초 인계 문서 작성 당시 main의 index·작업 트리·미추적 목록은 비어 있었다. `git fetch origin main` 종료0, 그 시점 `origin/main`과 HEAD는602dacc로 일치했다.
- 12월15일 사용자 요청은 **진행 기록 작성 → Git 커밋 → `git push origin main`**이었다. 이 문서 자체의 커밋은 `git log -1 -- TODO/CURRENT_WORK_HANDOFF.md`로 확인한다. push 성공 여부는 실제 명령 결과와 원격 ref로 확인하며 미실행을 완료로 기록하지 않는다.
- 실제 DB 적용은 위 제품 커밋 이후 별도 승인으로 실행했다. DB 데이터·로컬 비밀·실행 프로세스는 Git 커밋에 포함되지 않는다.
- 다음 착수에서도 HEAD·원격·스테이징·미커밋·미추적 상태를 다시 확인하고, 각 파일 편집 직전 재확인한다. `.DS_Store`·에디터 설정·다른 터미널 작업을 정리하지 않는다.

## 3. 현재 연결 구조와 실제 DB 적용

```text
React Native / Expo 앱
  ├─ Supabase Auth: 이메일 OTP, access/refresh token
  └─ Kotlin / Spring Boot: JWT 검증 → 계정·업무 API
       └─ 실제 Supabase PostgreSQL: 제한 권한 JDBC 연결
```

Spring은 현재 Mac에서 실행한다. 모바일 업무 데이터를 Supabase Data API로 직접 읽고 쓰지 않는다. 실제 Storage 사용은 이번에 연결하지 않았다.

실제 DB 적용은 사용자 승인 후 **2026-12-15 08:11:06~08:11:28 UTC**, 검증된 제품 JAR의 `DatabaseMigration.configured(...).migrate()`로 실행했고 `.validate()`도 성공했다. 사전 계획의 Gradle task 대신 같은 제품 migration 진입점을 별도 Java 실행기로 호출했다. 관리 자격은 이 초기 적용 프로세스에만 사용했다. 적용 전 app/history/앱 역할 부재와 대상 프로젝트 결속을 재확인했다.

| Flyway | checksum | 결과 |
| --- | ---: | --- |
| V1 prerequisites | 1615734480 | success |
| V2 confirmed structure | 407308755 | success |
| V3 conditional measurement | 880048247 | success |
| V4 internal support | 1544798505 | success |
| V5 membership refresh | 706178311 | success |

원본000→010→020→030→040과 기존 migration은 변경하지 않았다. clean/baseline/repair·자동 DDL·fixture·운영 상품 삽입은 실행하지 않았다. `app_migrations.flyway_schema_history`에는 도구의 schema 생성 기록과 V1~V5 성공 기록이 있다.

DB는 PostgreSQL17.12·UTF8, DB 이름 `postgres`다. 현재 Mac에서 Direct IPv6 접속이 되지 않아 Dashboard의 **Session pooler5432**를 사용한다. 공식 CA와 `sslmode=verify-full`로 인증서·호스트를 검증한다. 프로젝트 ref·호스트·비밀번호는 이 문서에 남기지 않는다.

`kostolany_runtime`은 별도 임의 비밀번호, LOGIN·NOINHERIT·연결 상한5로 생성했다. superuser/createdb/createrole/replication/bypassrls 모두false, 역할 membership0이다. app USAGE,74개 테이블 SELECT/INSERT/UPDATE/DELETE와 app 함수 EXECUTE를 부여했다. schema/database CREATE, TRUNCATE/TRIGGER, auth/storage/history USAGE는 없다. 제품의 시작 시 관리 권한 거절 검사도 통과했다. app RLS는0이며 업무 권한은 Spring에서 검사한다. Data API가 이 업무 경계를 대신한다고 가정하지 않는다.

적용 직후 Auth 사용자·Storage 객체·bucket·public 테이블은 모두0이고, Auth/Storage/public 구조 digest는 적용 전후 같았다. 기존 관리 영역을 변경하거나 가짜 Auth 사용자를 만들지 않았다. 이 수치는 당시 점검값이며 다음 세션의 현재 사용자 수를 단정하는 근거가 아니다.

**이 DB는 이제 초기화된 실제 프로젝트다. 최초 적용 스크립트를 재실행하거나 DB를 초기화하지 않는다.** 다음 스키마 작업이 필요하면 기존 이력·checksum·데이터 영향을 먼저 확인한다.

## 4. 로컬 설정·서버 재시작

아래는 이 Mac에 존재하는 경로다. 모두 Git에서 제외되며 값은 출력하지 않는다.

| 로컬 경로 | 용도·주의 |
| --- | --- |
| `FE/.env.local` | 실제 Auth URL·Publishable key·server 모드·현재 임시 HTTPS API origin. DB/secret/service-role 키를 넣지 않음 |
| `BE/.env.local` | 사용자 제공 DB 접속 URI와 별도 관리자 비밀번호. 읽기 점검/승인된 관리 작업용이며 Spring에 전달하지 않음 |
| `BE/build/auth-account-local/runtime.json` | 권한0600. 제한 계정 비밀번호, Auth 설정, 명시적 pagination 키, worker 비활성화 설정 |
| `BE/build/auth-account-local/server.cjs` | 시작/종료 실행기. Spring 자격은 런타임 설정에서만 읽고 로그의 설정값을 가림 |
| `BE/build/auth-account-local/server-state.json` | 실행 PID·포트·시각. 오래된 PID만 보고 프로세스를 종료하지 않음 |
| `BE/build/auth-account-local/server.log` | 민감 설정값을 가린 서버 실행 로그 |
| `BE/build/auth-account-local/ios-signing.json` | 권한0600. 사용자가 지정한 본인 Apple 계정과 사용 금지 계정을 구분. 본인 팀 확인 전 `team=null`로 서명 보류. 계정 이메일을 Git 문서에 복사하지 않음 |
| `BE/build/auth-account-local/PersonalTeam.entitlements` | 본인 팀의 로컬 시험용 원격 푸시 제외 서명 입력. Debug에 연결돼 있고 Release는 앱 타깃의 KOSTOLANY_APP_ENTITLEMENTS 명령 인자로 선택. 원본 entitlements와 Release 기본 경로는 보존 |
| `BE/build/auth-account-local/metro-runner.cjs`·`metro-state.json`·`metro.log` | Node24 Metro8081 실행기·가림 로그. 최신 supervisor57180·Metro57181은 내장 JS 검증을 위해 중지함. 다른 개발 서버는 보존 |
| `BE/build/auth-account-local/phone-auth-proxy.cjs` | 인증·계정3개 경로만 전달하는 loopback 프록시. 합성 검사8개 성공. 사용자 승인 후 임시 HTTPS에 연결 |
| `BE/build/auth-account-local/phone-connection.cjs`·`phone-connection-state.json` | 임시 연결 start/stop/status 실행기와 실제 PID/주소. 현재 supervisor56536·cloudflared56537·loopback 프록시50606. 종료는 Node24로 `phone-connection.cjs stop`; 기존 다른 터널/서버를 종료하지 않음 |
| `FE/ios/.xcode.env.updates` | Git 제외된 이전 내장 Debug 시도. 조건3개는 통과했으나 Expo 실행 오류가 있어 현재 사용하지 않는다. 현재는 표준 Release 내장 번들 사용 |
| `BE/build/reports/fe-auth-account-stage7/prod-ca-2021.crt` | 공식 공개 CA. runtime이 이 절대 경로를 참조 |

**`BE/build`의 이 설정·실행기·인증서는 로컬 파일이며 Git clone으로 복원되지 않는다.** `gradlew clean`이나 build 디렉터리 정리 전에 runtime 비밀·pagination 키의 안전한 보관/복구 경로를 마련해야 한다. 다른 Mac에서는 기존 비밀을 승인된 방법으로 공급하고 실행기를 재구성한다. 비밀번호를 잃었다고 DB나 역할을 지우거나 임의의 새 값으로 접속하지 않는다.

서버는08:12:46 UTC에 시작해08:12:56에 기동 완료했고, **08:22:34 UTC에 사용자 요청으로 종료**했다. 당시 Java PID85722와 supervisor PID85721의 종료,8080 listener 부재를 확인했다. Java 종료143은 요청한 SIGTERM 종료이며 기동 실패가 아니다. Corretto21.0.5, Gradle Wrapper8.14.3, Node24.10.0을 사용한다. 다음 실행의 PID는 달라지므로 기록된 번호를 재사용하지 않는다.

```sh
cd /Users/jaegeunsong/Desktop/workplace/kostolany

# 현재 소유 서버 확인. /v1/me의 미인증 401은 정상이다.
lsof -nP -iTCP:8080 -sTCP:LISTEN
curl -i --max-time 5 http://127.0.0.1:8080/v1/me

# 종료된 경우에만 시작. 이미 실행 중이면 중복 시작하지 않는다.
/opt/homebrew/opt/node@24/bin/node BE/build/auth-account-local/server.cjs start

# 이 실행기가 기록한 제품 프로세스임을 검사한 뒤 종료한다.
/opt/homebrew/opt/node@24/bin/node BE/build/auth-account-local/server.cjs stop
```

실행 JAR은 `BE/build/libs/kostolany-server-0.1.0-SNAPSHOT.jar`, SHA-256은 `ee93e357a973783d7b6083ac17378184950776b8d9278b5d60ee260b8f0fd55d`다. 새 코드를 빌드하면 실행 JAR/소스 일치를 다시 확인한다. Mac 절전/종료 후 서버가 계속 실행된다고 가정하지 않는다.

사진 로컬 검증·Unsplash, 구매 검증/복원/통지, 멤버십 주기 재검증·Apple 이력 복구, 음원, 기기 challenge의 예약 worker는 비활성화했다. 재시작해도 이 설정을 임의 변경하지 않는다. 실행 중인 컨테이너0을 재확인한 후 Docker Desktop을 정상 종료했다. 이 작업의 유휴 Corretto Gradle/Kotlin daemon도 종료했다. 다른 프로젝트의 개발 서버와 VS Code 관리 프로세스는 보존했다. 실제 Supabase를 쓰는 Spring 재시작에 로컬 Docker가 필수인 것은 아니며, 격리 PostgreSQL 시험을 다시 할 때 Docker 상태를 확인한다.

## 5. 검증 근거와 미검증

상세 실행·실패·수정 기록은 [결과 G~J절](FE_AUTH_ACCOUNT_CONNECTION_RESULT.md)에 보존한다. 로컬 산출물은 `BE/build/reports/fe-auth-account-stage7/`에 있으며 Git에 포함되지 않는다.

- 이전 R01 전체929개 성공은 과거 실행 근거다.
- 인증 연결 후 최신 BE 대상 검사149개 통과, 실패/오류/JUnit skip0: 단위85·문서2·구조3·통합53·migration5·schema1. formatCheck·check·bootJar 포함. 전체929개 재실행이 아니다.
- 최신 FE 대상 검사80개 통과, 실패/skip0, typecheck·lint 종료0. 앞선 전체 FE는1,991통과·2실패·1기존 skip이었다. App의 mock 기본값 가정2개를 수정하고 해당14개와 최종80개를 재검증했다. 수정 후 전체 FE를 다시 실행했다고 표현하지 않는다.
- 제품 클래스999개가 최종 컴파일 결과/JAR와 일치했다. iOS/Android JS·Hermes export 성공은 native 설치/실기기 성공과 구분한다.
- 실제 DB migrate/role/inspect/runtime 실행 모두 종료0. 실제 서버 `/v1/me` 미인증401·캐시·requestId 확인은 **인증 성공이나 계정 bootstrap 성공 검증이 아니다**.
- 이번 인계 편집은 문서 전용이다. 문서 링크·diff·비밀 비포함·Git 상태를 검증하며 새 제품 전체 시험을 실행한 것으로 집계하지 않는다.

## 6. 바로 다음에 할 작업

1. 이 문서와 적용 AGENTS/규칙을 읽고 Git·서버·private 설정 존재·현재 DB 적용 이력을 확인한다. 기존 초기 적용을 반복하지 않는다.
2. **본인 Personal Team의 Release 서명·설치와 Metro 없는 process launch는 성공했다. 대표님 팀/인증서는 사용하지 않는다.** 사용자는 로고 이후 오류 해소와 정상 동작을 확인했다. 사용자가 Android 기기를 보유하지 않았다고 정정했다. Android 실기기 검증은 미완료로 남긴다. 아이폰의 OTP 로그인·온보딩 진입·앱 재실행 로그인 유지는 사용자 확인이 끝났으므로 같은 조건으로 다시 요청하지 않는다. 내장 Debug를 정상 실행 구성으로 다시 사용하지 않는다. 임의 재설치/앱 삭제·키체인 초기화로 데이터를 지우지 않는다.
3. 임시 HTTPS 연결이 살아 있고 FE 및 내장 JS가 현재 주소를 사용하는지 확인한다. 터널은 종료 후 같은 주소로 복구된다고 가정하지 않는다. 새 주소이면 `FE/.env.local`을 보존하며 API origin만 갱신하고 본인 팀의 **Release** 앱을 재빌드·서명 검사 후 업데이트 설치한다. `build-personal-release.py`·`verify-personal-release.py`의 팀/장치 검증을 재사용하되 새 실행 로그명으로 이전 실패와 결과를 보존한다. 임의 LAN HTTP로 보안 검증을 낮추지 않는다.
4. SecureStore는 설치 앱에 포함했고 두 메일 템플릿·6자리 OTP의 실제 로그인은 확인됐다. 설정이 바뀌거나 다른 프로젝트로 이동할 때는 템플릿과 Email OTP length를 함께 대조한다. Resend 시험용 발송은 가입 수신 주소로 제한되므로 계정 A/B 시험에는 허용된 발송 환경이 선행돼야 한다.
5. 사용자 확인은 실제 로그인 후 온보딩 진입까지다. 필요한 남은 초기화·중복·응답 유실 시나리오만 별도로 검증하고, 실패 후에도 같은 operation/payload를 재사용한다. 사용자 생성은 명시적인 실제 가입으로 수행하고 관리 SQL로 Auth 사용자를 만들지 않는다.
6. 앱 완전 종료→재실행 복원은 사용자 확인 완료다. 남은 로그아웃·만료 갱신·통신 장애·응답 유실·중복 요청·계정 A→B→A·닫기 뒤 늦은 응답은 기존 자동 시험과 실제 연결에서 필요한 검증을 구분해 진행한다. 기대 결과와 오류 분류는 결과 문서 F절을 따른다.
7. 인증·계정 첫 묶음의 실제 연결 결과를 기록한 뒤, 다음 묶음에서 관심사·Follow·온보딩 전이 저장을 연결한다. 미연결 기능을 임의로 완료 처리하지 않는다.

다음 요청 예시:

> `TODO/CURRENT_WORK_HANDOFF.md`와 인증·계정 결과 문서를 읽고, 서비스7 인증·계정 실제 휴대폰 연결을 이어서 진행해줘. 실제 Git·설정·서버·DB 적용 상태를 다시 확인하고 기존 작업을 보존해. Supabase V1~V5 최초 적용은 이미 끝났으니 반복하지 마. 아이폰 Release 설치·OTP 로그인·온보딩 진입·재실행 로그인 유지는 이미 확인됐으니 반복하지 마. 현재 API 연결을 확인하고 남은 로그아웃·만료 갱신·실패 복구를 검증해. 미연결 온보딩 저장·다른 기능·공급자 worker 활성화로 범위를 넓히지 말고, 실행 결과와 다음 조건을 인계 문서에 갱신해줘.

조건부9행6사안 **CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03**은 유지한다. CA-F17과 MM-F15는 같은 CA-P03이다. 실제 공급자 키/상품 설정·청구·푸시/메일 발송 worker·운영 활성화·외부 호스팅·UI 개편·코스톨라니 고유 기능은 이번 인계 완료에 포함하지 않는다.
