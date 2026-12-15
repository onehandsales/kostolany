# 다음 작업 시작점 — 인증·계정 실제 휴대폰 연결

최종 상태 확인: **2026-12-15 17:24 KST / 08:24 UTC**. 사용자 추가 요청으로 **로컬 Spring·Docker Desktop·이 작업의 Gradle/Kotlin 프로세스를 종료했다.** 실제 Supabase 데이터와 로컬 설정은 유지한다. 이 문서는 다음 세션에서 먼저 읽을 현재 인계다. 과거 실행·실패·수정의 상세 근거는 [인증·계정 연결 결과](FE_AUTH_ACCOUNT_CONNECTION_RESULT.md), 전체 순서는 [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md)을 따른다. 다음 작업이 끝나면 이 문서의 현재 상태와 다음 순서를 갱신한다.

## 1. 지금 단계와 완료 범위

프로젝트는 **Medium의 기존 기능·화면·흐름 재현 → 코스톨라니 고유 기능** 순서다. 현재는 서비스7의 **인증·계정 FE 실제 연결 첫 묶음**이며, 서비스8 전체 통합·서비스9 출시·서비스10 운영 완료 단계가 아니다.

| 구분 | 확인한 상태 | 남은 범위 |
| --- | --- | --- |
| 백엔드 API·DB 구현 | 기존 115개 제품 경로의 구현·격리 검증 및 전체 재검수 기록 존재. R01 멤버십 주기 재검증·Apple 이력 복구는 V5로 보완 | 모든 API의 실제 공급자·FE·기기 연결과 운영 준비를 의미하지 않음. 이번 인계 문서 작성에서 115개를 재시험하지 않음 |
| 인증·계정 FE 코드 | 이메일 OTP, 세션 저장·복원·갱신·로그아웃, 본인 계정 조회, 명시적 bootstrap, 온보딩 현재 진행 조회/진입 구현·커밋 | 실제 휴대폰 로그인·메일·세션 검증 미실행 |
| 실제 Supabase Auth | 공개 설정·JWKS HTTP200 확인. 이메일 인증/가입 허용, ES256 공개 키 확인 | OTP 템플릿·SMTP/수신·실제 발급 JWT·세션 설정 미검증. 실제 로그인/가입 요청을 수행하지 않음 |
| 실제 Supabase PostgreSQL | V1~V5 최초 적용·검증 성공. 앱 테이블74개·컬럼854개·함수7개·FK174개, 테이블/컬럼 주석928개 위반0 | 실제 사용자 bootstrap·업무 데이터 저장은 아직 미검증 |
| Mac Spring 서버 | 제한 권한 DB 계정으로 기동·HTTP 확인 후 **사용자 요청으로 종료**. 기동 당시 `127.0.0.1:8080`, 비인증 GET `/v1/me`는401 `AUTH_REQUIRED`, no-store·requestId 확인 | 다음 작업에서 필요할 때 재시작. 휴대폰 연결 경로 미설정. 외부 호스팅/배포 아님 |
| FE 설정 | 실제 Supabase URL·Publishable key와 server 모드 저장 | **`EXPO_PUBLIC_API_ORIGIN`은 아직 비어 있음** |
| 실기기 | 사용자가 실제 휴대폰으로 시험할 의사를 확인 | **iPhone/Android/둘 다 중 기종 답변 대기**, 개발 앱 설치·서명·네트워크 연결 미실행 |
| Apple/Google 개발자 계정 | 사용자 본인 명의 계정으로 진행할 의사 확인 | 등록·결제 완료, 팀/앱 식별자·서명 설정은 확인하지 않음. 앱 내부 멤버십 구매와 별도 |

관심사·Follow·온보딩 전이 저장, 프로필 편집/사진 저장과 나머지 기능은 아직 실제 FE source 연결 범위 밖이다. 기존 mock 화면이 보인다는 이유로 서버 연동 완료로 판단하지 않는다. 미연결 저장을 mock 성공으로 숨기지 않는다.

## 2. Git 기준과 보존

- 현재 제품 코드 기준: **`602dacc222d892d70ae79c3a5dc045a67d554c98` — `feat: connect email authentication and account sessions`**, 34개 파일 변경.
- 선행 R01 기준: `697baf92680bff8ae5dbf6b7548d0b895cdba441` — `feat: add membership revalidation and Apple history recovery`.
- 이 인계 문서 편집 직전 main의 index·작업 트리·미추적 목록은 비어 있었다. `git fetch origin main` 종료0, 그 시점 `origin/main`과 HEAD는602dacc로 일치했다.
- 사용자 요청은 **진행 기록 작성 → Git 커밋 → `git push origin main`**이다. 이 문서 자체의 커밋은 `git log -1 -- TODO/CURRENT_WORK_HANDOFF.md`로 확인한다. push 성공 여부는 실제 명령 결과와 원격 ref로 확인하며 미실행을 완료로 기록하지 않는다.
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
| `FE/.env.local` | 실제 Auth URL·Publishable key·server 모드. API origin은 아직 빈 값. DB/secret/service-role 키를 넣지 않음 |
| `BE/.env.local` | 사용자 제공 DB 접속 URI와 별도 관리자 비밀번호. 읽기 점검/승인된 관리 작업용이며 Spring에 전달하지 않음 |
| `BE/build/auth-account-local/runtime.json` | 권한0600. 제한 계정 비밀번호, Auth 설정, 명시적 pagination 키, worker 비활성화 설정 |
| `BE/build/auth-account-local/server.cjs` | 시작/종료 실행기. Spring 자격은 런타임 설정에서만 읽고 로그의 설정값을 가림 |
| `BE/build/auth-account-local/server-state.json` | 실행 PID·포트·시각. 오래된 PID만 보고 프로세스를 종료하지 않음 |
| `BE/build/auth-account-local/server.log` | 민감 설정값을 가린 서버 실행 로그 |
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
2. **사용자에게 실제 휴대폰이 iPhone/Android/둘 다인지 확인한다.** 사용자 본인 명의 개발자 계정 준비 의사와 가입/결제/개발 서명 준비 완료를 구분한다. 계정 비밀번호·인증서 비밀을 채팅으로 받지 않는다.
3. 기종에 맞는 개발 앱 빌드/설치와 Mac API 연결 경로를 마련한다. 휴대폰의 localhost는 Mac이 아니다. 현 FE는 HTTPS 또는 개발용 loopback HTTP만 허용하므로 임의 LAN HTTP로 검증을 낮추지 않는다. 기종별 전달 방식이나 승인된 HTTPS 개발 연결을 확인한 뒤 `EXPO_PUBLIC_API_ORIGIN`을 설정한다. 공개 배포와 임시 개발 연결은 구분한다.
4. SecureStore native plugin을 포함한 개발 앱을 설치한다. Metro 재시작과 실제 서버 모드를 확인한다. Supabase OTP가 기존6자리 코드 화면과 맞는 템플릿인지, 메일 수신/제한이 맞는지 확인한다. 실제 JWT의 issuer/audience/세션 결속과 Spring 검증 성공은 이때 확인한다.
5. 실제 이메일 가입/로그인 → GET `/v1/me` → 필요할 때 같은 operation/payload의 bootstrap → 온보딩 현재 단계 진입을 검증한다. 사용자 생성은 명시적인 실제 가입으로 수행하고 관리 SQL로 Auth 사용자를 만들지 않는다.
6. 앱 재실행·세션 복원/갱신·로그아웃, 통신 장애·응답 유실·중복 요청·계정 A→B→A·닫기 뒤 늦은 응답을 기기에서 검증한다. 기대 결과와 오류 분류는 결과 문서 F절을 따른다.
7. 인증·계정 첫 묶음의 실제 연결 결과를 기록한 뒤, 다음 묶음에서 관심사·Follow·온보딩 전이 저장을 연결한다. 미연결 기능을 임의로 완료 처리하지 않는다.

다음 요청 예시:

> `TODO/CURRENT_WORK_HANDOFF.md`와 인증·계정 결과 문서를 읽고, 서비스7 인증·계정 실제 휴대폰 연결을 이어서 진행해줘. 실제 Git·설정·서버·DB 적용 상태를 다시 확인하고 기존 작업을 보존해. Supabase V1~V5 최초 적용은 이미 끝났으니 반복하지 마. 기종별 개발 앱 설치와 API 연결을 준비하고 실제 이메일 인증·bootstrap·세션 복원/갱신/로그아웃을 검증해. 미연결 온보딩 저장·다른 기능·공급자 worker 활성화로 범위를 넓히지 말고, 실행 결과와 다음 조건을 인계 문서에 갱신해줘.

조건부9행6사안 **CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03**은 유지한다. CA-F17과 MM-F15는 같은 CA-P03이다. 실제 공급자 키/상품 설정·청구·푸시/메일 발송 worker·운영 활성화·외부 호스팅·UI 개편·코스톨라니 고유 기능은 이번 인계 완료에 포함하지 않는다.
