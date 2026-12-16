# 서비스7 관심사·Follow·온보딩 서버 연결

**후속 2026-12-16:** 사용자 승인으로 이 온보딩 작업을 `b9887d172cf05bd47e9234b1d4b61440500888aa` (`feat: connect onboarding to account APIs`)로 커밋했다. 다음 [본인 프로필 조회·수정 연결](FE_PROFILE_CONNECTION_RESULT.md)은 미커밋으로 유지한다. 아래 커밋 금지는 최초 작업 당시 기록이며 이전 실패·수정·기기 확인 근거를 보존한다.

착수 2026-12-16 KST, HEAD `2d5fccd1d25ea8d6c6207332b91a5097be04a176` (`docs: record iPhone authentication and session verification`). index·작업 트리·미추적 변경0에서 시작했다. 사용자의 범위는 기존 UI 유지, 실제 API 저장·중간 재개·실패 복구·아이폰 확인 순서 기록이며 **커밋·push는 하지 않는다**. 아래 이전 인증/서버 기록을 지우지 않고 이번 실행 근거를 별도로 남긴다.

[직전 인증 연결](FE_AUTH_ACCOUNT_CONNECTION_RESULT.md) · [현재 인계](CURRENT_WORK_HANDOFF.md) · [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md) · [백엔드 온보딩](BACKEND_ONBOARDING_RESULT.md)

**최신 확인 — 2026-12-16 16:43 KST 기록:** Release8에서 알림 권한 조회 오류 해소, Skip this step→Continue reading 완료, 앱 완전 종료·재실행 후 온보딩 미재노출을 사용자가 “다 동작해”로 확인했다. 관심사 저장·추천 단계 중간 재개와 함께 이번 아이폰의 정상 온보딩 흐름은 사용자 확인 완료다. UUID 등록 오류와 native 호출 오류의 실패·수정은 [G절](#g-실제-아이폰-next-실패와-uuid-등록-자료-정정)·[H절](#h-아이폰-알림-권한-조회-실패와-native-호출-수정)에 보존한다. 실제 추천 대상 Follow·통신 실패의 기기 조작·Android·원격 푸시는 별도 잔여다.

## A. 계약과 구현

| 요구·규칙 | 제품 연결과 검증 |
| --- | --- |
| REQ-AUTH-005/006, ACCOUNT ACC-005/006 | 기존 `OnboardingScreen` 화면/버튼을 유지한다. `createConnectedOnboardingSource`가 GET 진행 조회와 POST transitions를 처리한다. Next 전에 활성 Follow를 저장하고 `selectedTopicIds`를 UUID 집합으로 결속한다. notifications 전이는 매 요청 선택을 보낸다. 완료는 가입 혜택을 만들지 않는다. |
| DIS-004/008, API-LIST-001 | 서버 토픽과 context=onboarding 추천을 전 페이지 수신·snapshot/total/중복 검증한 뒤 제공한다. UUID·사전 순서를 유지한다. 추천0건은 오류가 아니며 Follow 없이 Finish 가능하다. |
| COM-001/002, API-WRITE-001 | 대상별 서버 버전, UUID operationId, 저장 전 보안 저널, 같은 명령 복구. 현재 Follow와 당시 appliedVersion/replayed를 구분한다. inactive 행을 무조건version0으로 추측하지 않는다. 이미 읽은 버전은 전송 직전 새 값으로 바꾸지 않는다. |
| FRONT STATE_AND_DATA / PERFORMANCE_AND_SECURITY, API-SEC-001 | `createConnectedAuthSource.accountApi`가 인증 epoch와 본인 계정에 요청을 결속하고 기존 refresh/401 한 번 재전송을 공유한다. A→B→A의 첫 요청은 마지막 A에 적용되지 않는다. 저널은 계정별이며 access/refresh token을 복제하지 않는다. SecureStore vault를 별도 namespace로 재사용한다. |
| FRONT ARCHITECTURE / TESTING_AND_DELIVERY | 온보딩 모달 내부의 source를 실제 서버로 교체한다. 다른 기능 전체를 실제 연결했다고 표시하지 않는다. `authoritative` 서버 추천에 mockUsers를 추가하지 않는다. 미연결 구매는 실패로 남기며 모의 구매 성공으로 완료하지 않는다. |
| BE-ARCH-001/002, BE-TX-001~004, DB-MIG-001 | BE 제품 코드/거래/DDL/V1~V5는 변경하지 않았다. 기존 Spring 권한·현재 버전·최소 receipt 경로를 실제 FE TypeScript→HTTP→PostgreSQL 시험으로 통과했다. BE 변경은 통합 시험뿐이다. |
| BE-DOC-001 | 추가 Kotlin 시험 선언 바로 위 한글 KDoc, koreanDocCheck 통과. |

적용 범위·상위 AGENTS.md는 없었다. COMMON ENGINEERING_RULES/API_CONTRACT/QUALITY_AND_WORKFLOW, FRONT_AGENT의 아키텍처·상태·보안·시험 규칙과 기존 BACKEND/DB 규칙을 대조했다. 변경 직전 Git 상태와 파일 원문/해시를 확인했다. 기록 위치는 `BE/build/reports/fe-onboarding-20261216/`다.

FE `OnboardingScreen`, `createOnboardingSession`, `createRelationshipStore`, `FollowControl`, `OnboardingNavigation.test`를 읽고 보관 [Onboarding 분석](../medium/flows/Onboarding/ANALYSIS.md) 및 원본08·10을 직접 열람했다. 최소3개 선택·Next·추천 작가/Publication·Finish 표시를 확인했다. 화면 캡처 자체는 서버 저장·실제 Follow·OS 권한·구매 성공의 근거가 아니다. 앱 레이아웃/스타일/문구의 개편이나 Medium 외 기능은 추가하지 않았다.

## B. 저장·복구와 발견/수정

- 관심사 체크는 현재 화면의 미제출 선택이다. **Next 때 서버 Follow를 순서대로 저장**한다. 일부 실패하면 이미 성공한 Follow는 유지하고 선택과 실패 안내를 남긴다. 전이를 성공해야 다음 단계로 간다. 현재 카탈로그 밖의 기존 Follow를 일괄 해제하지 않는다.
- 전송 전에 원래 operationId·expectedVersion·payload를 보안 저장소에 기록한다. 저장 실패에는 HTTP 변경0회. 응답 유실/timeout/5xx/429는 결과 불명으로 유지한다. 복구와 새 명령은 직렬화하고, 다른 의도가 기존 미확정 명령을 덮지 않는다.
- 앱 재시작/Continue setup 시 본인 미확정 명령을 동일 payload로 확인한 뒤 서버 현재 상태를 읽는다. **GET 자체는 쓰기를 하지 않는다**. 클라이언트 재개 중 보존된 명령의 POST/PUT 복구와 GET을 별도 동작으로 구분한다. 서버 미접수·기기 저장 실패나 최초 로딩 오류를 빈 성공으로 처리하지 않는다.
- 명확한 입력/권한/버전 충돌은 미확정 명령을 정리하고 재조회/사용자의 명시적 재시도를 요구한다. 401은 기존 세션 갱신 경계를 사용하고 동일 payload로 최대1회 재전송한다. 로그아웃/계정 전환 뒤 이전 응답은 폐기한다.
- 닫기/화면 이탈은 서버 rollback의 증거가 아니다. 미제출 선택은 기존 UI 계약처럼 폐기될 수 있다. 서버에 저장된 일부 Follow/진행은 재개 때 복원한다. 완전한 오프라인 편집/미제출 초안 복원은 추가하지 않았다.
- **O01:** 기존 세션/관계의 화면용 operation 문자열은 UUID 계약에 맞지 않았다. 서버 source의 UUID 발급 경계를 추가했다.
- **O02:** interests→following의 selectedTopicIds 누락을 실제 서버 요청에 연결했다. 다음 단계 진입을 Follow 확인과 분리하지 않는다.
- **O03:** replay의 current.step/current Follow가 과거 요청과 다르면 오류로 보던 부분을 수정했다. 검증된 replay의 현재 상태가 더 진행돼 있어도 되돌리지 않는다.
- **O04:** 서버 추천에 mockUsers를 합치는 경로를 차단했다. 추천이 실제로 비었을 때 임시 작가가 나타나지 않는다.
- **O05:** Follow 저장 직전 무조건 최신 버전을 다시 읽으면 사용자가 본 상태 이후의 변경을 덮을 수 있었다. 이미 조회한 버전을 유지하고, 최초 미조회 대상만 단건 조회한다. v1→다른 기기v2 뒤 요청은 충돌하며 명시적 재시도 후 진행하는 반례를 추가했다.
- **O06:** 인증 세대가 바뀐 뒤 대기 중 관계 명령을 실행/반영하지 않도록 store의 쓰기 범위도 결속했다.
- **O07:** 추천 Follow 처리 중 Finish로 빠져나갈 수 있던 경합을 막았다. 저장 응답까지 Finish를 비활성화하며 지연 응답 시험으로 확인했다. 최초 시험은 가상 목록 밖의 예시 독자 버튼을 찾아 실패했으므로 화면에 실제 렌더된 Publication 버튼으로 재현 대상을 고쳤다. 제품 기대값은 완화하지 않았다.
- **O08:** Publication bio의 확정 상한4096자와 실제 추천 페이지의1MiB 계약을 적용했다. 기존 인증 응답의256KiB 상한은 유지하고 업무 API 요청 경계만1MiB로 확장했다. 유효한 큰 페이지와 상한 초과 거절을 각각 시험했다.
- **O09:** 전체 회귀에서 기존 FollowControl 시험은 A→B→A 뒤 첫 A의 늦은 성공을 현재 화면에 반영하도록 기대했다. FRONT STATE_AND_DATA의 인증 세대 폐기 규칙에 맞춰 이전 응답을 버리고 새 조회로만 확정을 복구하도록 시험을 강화했다. 그 과정에서 인증 범위 변경 뒤 이미 읽은 store가 재조회하지 않는 결함을 추가 재현했다(`follow-reread-before.log`, 양 플랫폼2실패). 새 인증 범위마다 조회를 재개하도록 수정했다. 늦은 성공/실패·아직 발송하지 않은 대기 명령 폐기·현재 조회로 이미 커밋된 관계 복원을 함께 확인했다.

관련 제품 파일: [서버 source](../FE/src/features/onboarding/data/createConnectedOnboardingSource.ts), [응답 검증](../FE/src/features/onboarding/data/onboardingResponses.ts), [인증 요청 경계](../FE/src/features/auth/data/createConnectedAuthSource.ts), [세션](../FE/src/features/onboarding/createOnboardingSession.ts), [화면](../FE/src/features/onboarding/OnboardingScreen.tsx), [모달 source 구성](../FE/src/features/onboarding/OnboardingProvider.tsx).

## C. 실제 Supabase와 휴대폰 연결

연결 전 실제 Spring GET `/v1/topics?limit=100`과 추천 조회 모두200/0건이었다. 사용자는 제시한 SQL을 확인하는 질문 뒤 **기존 관심사38개만 등록하는 권고에 동의**했다. `topic-catalog-proposal.json/sql`은 현재 FE의38개 이름과 온보딩 화면 순서에 서버 UUID를 부여한다. follower/storyCount·작가·Publication·추천 배치를 만들지 않는다.

실제 DB는 PostgreSQL17.12·UTF8, 기존 `kostolany_runtime`의 Session pooler 연결과 TLS verify-full을 사용했다. 사전 테이블이 비어 있는지 잠금 안에서 확인하고 한 거래로 추가했다. 06:47:12~14 UTC 제약 검증 후 rollback, **06:48:04~06 UTC 실제38행 commit**, 종료0. 실제 HTTP로38개 ID·이름·순서가 승인안과 일치함을 확인했다. DDL/기존 migration checksum/사용자 Follow/온보딩 진행을 초기화하지 않았다. 실제 사용자의 진행은 아이폰에서 조작할 때 저장된다.

휴대폰 프록시는 기존 인증3경로에서 인증·온보딩8경로로 제한 확장했다. 제품 인증은 여전히 Spring이 수행한다. [프록시](../FE/dev/phoneApiProxy.cjs)와 [실제 HTTP 반례](../FE/test/phoneApiProxy.test.cjs)를 기록했다. 다른 업무 API/경로 혼동은404로 차단한다. 본문/응답 상한·헤더 선별·private,no-store를 유지한다.

승인된 임시 HTTPS 터널을 새로 시작하면서 **API origin이 바뀌었다**. 실제 Auth 설정은 보존하고 `.env.local`의 API origin만 갱신했다. vault namespace가 API origin에도 결속돼 있으므로 새 설치본은 로그인 재요청이 가능하다. 이전 인증값을 다른 origin으로 자동 이전하거나 키체인을 지우지 않는다. Spring127.0.0.1:8080과 임시 터널은 후속 아이폰 시험을 위해 유지한다. 실제 공급자 worker는 계속 비활성이다.

## D. 이번 실행과 실패 기록

- Corretto21.0.5, Gradle8.14.3, Node24.10.0. Docker28.5.1, 확인한 socket `/Users/jaegeunsong/.docker/run/docker.sock`만 DOCKER_HOST로 사용했다. 이미지postgres:17.12-bookworm의 로컬ID `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`.
- 전용 DB `kostolany_integration_stage7`, PostgreSQL17.12/UTF8, fixture_admin→foundation_migration/runtime 분리. DB·Spring·Auth/JWKS는127.0.0.1 임시 포트다. 전용 컨테이너 데이터는 컨테이너 종료와 함께 제거하고 기존 `BE/build/supabase-stage7`은 보존한다.
- 최초 Docker 기동은 privileged port mapping의 macOS 권한 오류로 실패했다. 사용자 실행/승인 뒤 socket·버전·기존 컨테이너0을 확인해 재개했다. factory reset은 하지 않았다.
- 최초 명령 경로 실수2건: 루트에서 FE 상대 로그 경로 사용, FE 작업 위치에서 FE 접두어로 시험 파일 생성 시도. 제품 시험 실패와 구분하며 누락 파일을 만든 뒤 재실행했다. `adapter-first.log`의 ENOENT는 유지한다.
- 최초 사전 점검은 pooler 사용자명 접미사를 역할명과 동일하게 비교해 연결 전에 차단됐다. 접미사와 runtime 역할을 구분한 뒤 rollback 검증→승인된 등록으로 진행했다. `catalog-validation*.json`, `catalog-apply.json` 보존.
- 첫 FE check는 새 Node 프록시의 Buffer 명시 import 누락으로 lint2건 실패했다. `node:buffer` import 후 재실행했다. 실패 로그를 보존하며 검사를 완화하지 않았다.
- 최초 iOS 빌드는 USB 대상 미탐지로 종료70. 이전 로그를 보존하고 generic iOS Release 대상으로 빌드·본인 팀/등록 기기 프로파일 검증을 진행했다. 이전 내장 Debug 오류를 재도입하지 않는다.
- `fe-check-second.log`는 typecheck/lint 성공 후346 suite 중344통과·2실패, 시험2024통과·2실패·기존1skip이다. O09의 이전 기대와 재조회 누락을 분리해 재현·수정했다. 공통 관계 저장소 변경의 영향 때문에 최종 전체 FE 검사를 한 번 더 실행하며, 새 근거 없는 반복과 구분한다.
- `related-final.log`의2실패는 O07 시험의 가상화된 목록 밖 버튼 선택이었다. 이를 고친 `related-reviewed.log`는122시험 통과지만 존재하지 않는 `authConnection.test.ts`를 명령에 넣어2 suite 실행 실패했다. 올바른 시험 파일로 실행한 `related-after-reread.log`는18 suite/156시험 통과다. 최초 실행 로그는 덮어쓰지 않았다. 기존 `typecheck-final.log`와 이름이 겹친 후속 실행기는 파일 생성 단계에서 차단됐으며, 검사 미실행으로 구분하고 `after-reread` 이름으로 새 실행을 기록했다.

실행 명령은 저장소 루트 기준 `PATH=/opt/homebrew/opt/node@24/bin:$PATH npm --prefix FE run check`, 관련 Jest `--runTestsByPath`, `node --test FE/test/phoneApiProxy.test.cjs`다. 최종 FE 검사는 FE 디렉터리에서 `npm run typecheck`, `npm run lint`, `node node_modules/jest/bin/jest.js --maxWorkers=2`로 같은 전체 시험 집합을 실행한다. 시각·종료 코드는 `fe-after-reread-execution.json`에 기록한다. BE는 승인 env와 명시 DOCKER_HOST/JAVA_HOME으로 `BE/gradlew -p BE formatCheck koreanDocCheck architectureTest integrationTest --tests com.kostolany.account.FeAuthAccountIntegrationTest --tests com.kostolany.onboarding.OnboardingApiIntegrationTest`를 실행했다. 마지막 adapter 보완 뒤 FeAuthAccountIntegrationTest2개를 재검증했다(`spring-reviewed.log`, 종료0). 이후 수정은 UI 관계 store/시험이며 HTTP adapter·BE 제품에는 변경이 없다. BE 제품 변경이 없어 전체929개·bootJar 재생성을 이번 실행으로 주장하지 않는다.

최종 결과·해시·설치 상태는 아래 E절에 확정한다.

## E. 최종 검증과 남은 확인

**2026-12-16 최종 판정: 현재 UI의 실제 서버 저장·조회·재개·명령 복구 구현과 격리 검증 완료, 실제 아이폰 업무 조작 확인 대기.** 앱 설치/실행 성공을 실제 온보딩 저장 성공으로 확대하지 않는다. Git HEAD/index는 착수 때와 같고 커밋·push는 하지 않았다.

| 범위 | 이번 실제 실행 결과 | 근거 |
| --- | --- | --- |
| FE typecheck·lint | 각각 종료0. 최종07:07:27~57 UTC | `typecheck-after-reread.log`, `lint-after-reread.log`, `fe-after-reread-execution.json` |
| FE 전체 회귀 | **346 suite 통과, 2031시험 통과·실패0·기존skip1**. 07:07:57~07:12:20 UTC, 종료0 | `fe-full-after-reread.log`. skip은 `NativePassageText.test.tsx`의 iOS 전용 높이 이벤트 시험을 Android에서 제외한 기존 분기다. 시험 수 증가와 이전 실행 도중 보완을 구분하며 최종 입력은 별도 해시로 고정했다. |
| 영향 범위 선행 재검증 | 18 suite/156시험 통과·skip0 | `related-after-reread.log`. 최종 전체 실행에 포함된 시험이므로 중복 합산하지 않는다. |
| 실제 FE→Spring→PostgreSQL | 온보딩22개+FE 인증/온보딩2개, **24통과·실패/오류/JUnit skip0**. adapter 최종 보완 뒤 FE 연결2개 재실행 통과 | `spring-first-results`, `spring-reviewed-results`. 최신2개 시작07:00:21 UTC, JUnit 실행24.887초. 실제 FE가 Follow와 진행의 commit 직후 응답을 각각 잃고 같은 명령으로 복구한다. 최종진행complete/v5, receipt9개, 추가 Auth OTP발급0회 확인. |
| 기존 API 계약·부정/경합·rollback | 실제 HTTP **419표본·9 operation** 대조, 검사기 위반 반례6개 거절 | 이번 `OnboardingApiIntegrationTest` 출력. 기존 결과의 표본 수를 재사용하지 않았다. |
| BE 검사 | formatCheck, koreanDocCheck2개, architectureTest3개 성공 | 첫 Gradle11 task 중6실행·5UP-TO-DATE. 최종 FE 연결 재실행7 task 중1실행·6UP-TO-DATE. 업무 제품 변경이 없어 BE 전체test/check/migrationTest/schemaCommentTest/bootJar 재생성은 이번 미실행이다. |
| 제한 프록시 | Node 시험2개 통과. 허용 경로 전달·8개 거절 반례·실제 HTTP 확인 | `proxy-final.log`, `FE/test/phoneApiProxy.test.cjs`. 임시 개발 연결이며 제품 API를 대체하지 않는다. |
| 실제 연결 | loopback와 휴대폰 HTTPS 모두 GET me=401·토픽=200/38개, no-store/requestId 확인 | `live-connection-final.json`, 07:08:43 UTC. 실제 사용자 업무 쓰기는 수행하지 않았다. |
| iPhone Release | 최종빌드6 종료0, 본인 팀/등록 기기·서명13구성요소 확인. **07:08:07~17 UTC 업데이트 설치·process launch 종료0** | `ios-personal-team-release-build-6.json`, `ios-release-artifact-6.json`, `iphone-install-6-summary.json`, `iphone-launch-6-summary.json`. 앱 삭제/키체인 초기화 없음. |

최종 iOS 내장 bundle은4336432바이트, SHA-256 `8230e1e41eb0fad8512f6a493d57c2d9365a07efd38e02fa6d968a9e4f0724eb`다. 실행파일 SHA-256은 `ac6af34c3e048e8ff29b95d0844d5102941757ce905eec4b8826f53dad6f614b`. Release의 `__DEV__=false`, 현재 HTTPS origin 내장, 과거 devtools websocket 오류 코드 부재, 원격 push entitlement 부재를 확인했다. 본인 Personal Team 프로파일 만료는2026-12-23 02:59:37 UTC이며 대표님 계정/인증서는 사용하지 않았다.

`after-reread-fe-inputs.sha256`는 최종 FE 소스·시험 입력 전부를 고정한다. 최종 검사/기기 빌드 뒤 해당 입력이 바뀌지 않았음을 확인했다. 기존 BE bootJar SHA-256 `ee93e357a973783d7b6083ac17378184950776b8d9278b5d60ee260b8f0fd55d`와 원본DDL5개·JAR의 V1~V5·OpenAPI 해시는 `preserved-backend-hashes.json`에 기록했다. DDL은 HEAD 원문과 동일하고, JAR migration은 기존 외곽 transaction 제거 규칙의 결과와 바이트 일치한다. FE 환경·DB 자격은 Git 미추적/ignore 상태를 확인했고 변경 파일에서 로컬 설정값 유출이 없음을 검사했다.

시험 전용 PostgreSQL·Spring·Auth/JWKS·Node 프록시는 종료했다. Docker의 실행 컨테이너0개를 확인했고 기존 Supabase 자료·다른 작업은 보존했다. **실제 아이폰 시험용 Spring127.0.0.1:8080·loopback 프록시·임시 HTTPS 터널과 Docker Desktop은 유지**한다. 현재 PID/주소는 private `BE/build/auth-account-local/phone-connection-state.json`에서 확인하며 예전 PID로 다른 자원을 종료하지 않는다.

남은 확인은 아이폰의 실제 관심사 저장·부분 실패 재시도·중간 종료/재개·온보딩 완료와 실제 작가/Publication 추천 배치 후 Follow다. 현재 추천0건은 정상이며 합성 작가를 실제 DB에 만들지 않았다. Android 실기기, 실제 구매·프로필 사진/다른 업무 FE 연결, 푸시 발송은 미검증/별도 범위다. 기존 실제 OTP 로그인·앱 재실행 세션 유지의 사용자 확인은 직전 기록으로 보존하며 이번 저장 검증의 근거와 섞지 않는다.

## F. 아이폰에서 확인할 순서

1. Mac의 Spring·휴대폰 HTTPS 연결을 켜 둔다. 최신 Release 앱을 업데이트 설치하고 실행한다. 임시 API 주소 변경으로 로그인 화면이면 기존 이메일 OTP로 로그인한다. 앱 삭제/키체인 초기화는 하지 않는다.
2. 온보딩이 자동으로 열리지 않으면 **프로필 → Continue setup**을 누른다. 관심사 화면에서 기존 이름38개가 보이는지 확인한다. 2개일 때 Next 비활성, 3개 이상일 때 활성이어야 한다.
3. 관심사3개를 선택하고 **Next**. 성공하면 추천 화면이다. 현재 실제 추천 배치는0개이므로 **추천할 항목이 없으며 Follow 없이 계속 가능** 안내가 정상이다. 가짜 작가나 Publication은 나타나지 않아야 한다.
4. 여기서 닫고 앱을 완전히 종료·다시 실행하거나 Continue setup으로 재진입한다. 저장된 다음 단계가 열려야 한다. 뒤로 관심사에 가면 서버에 저장된 선택이 유지돼야 한다.
5. 저장 복구 확인은 완료 전, 비행기 모드에서 Next/단계 저장을 한 번 누른다. 다음 단계로 성공 처리하면 안 된다. 연결을 복원하고 Retry/같은 동작을 실행한다. 저장되면 정상 진행한다. 실제 commit 직후 응답 유실은 자동 격리 시험 근거와 구분한다.
6. **Finish → Skip this step → Continue reading**으로 완료한다. 완료 후 재실행하면 온보딩이 다시 자동 시작되면 안 된다. 완료는 유료 멤버십/푸시 발송 성공을 뜻하지 않는다. Explore membership의 실제 구매는 미연결이다.
7. 실제 작가/Publication Follow는 추천 배치가 준비된 뒤 추가 확인한다. 이번 격리 시험은 합성 Publication으로 실제 HTTP 저장·조회·receipt를 확인했다. 현재 실서비스에 시험용 작가를 만든 것은 아니다.

실패하면 화면 단계·버튼·온라인 여부·발생 시각을 기록한다. OTP·JWT·URL 원문·보안 저장소를 채팅/로그/Git에 복사하지 않는다. 서버 requestId로 안전한 오류 분류를 확인한다. 이 테스트가 끝나기 전 프로필·본문·목록 등 나머지 FE 화면이 실제 데이터라고 가정하지 않는다.

다음 범위는 이번 아이폰 확인 후 프로필/관계 관리 등 후속 FE 연결을 별도 요청으로 정한다. Android 실기기는 미확인이다. 조건부9행6사안 CA-P03·MM-P01·MM-U01·NS-U01·NS-U02·NS-U03과 서비스8~10 미착수는 유지한다.

## G. 실제 아이폰 Next 실패와 UUID 등록 자료 정정

사용자가 관심사3개 선택 후 Next에서 “관심사를 저장하지 못했어요. 선택을 유지했으니 다시 시도해주세요.”를 보고했다. 실제 서버의16:18:29·35·48 KST 요청은400 `VALIDATION_FAILED`였다. 영향은 실제 온보딩의 관심사 저장 차단이며, 데이터 삭제/타인 권한 문제는 확인되지 않았다.

원인은 **이번에 등록한38개 토픽을 UUID v5로 만든 등록 실수**다. `LIBRARY_COMMUNITY/CONTRACTS.md`는 UUID v4를 요구하고 제품 `PageParameters.parseIds`·`ScalarParameterBinding`은 이를 검증한다. DB의 uuid 타입은 v5도 저장하므로 토픽 목록은200이었지만 해당 ID를 Follow 조회/저장에 사용할 수 없었다. FE 응답 parser도 당시에는 UUID 형식만 검사했다. 격리 시험은 UUID v4 합성 자료를 사용해 성공했으므로 실제 사전 등록 자료의 오류를 검출하지 못했다. 이전 결과/실패는 지우지 않고 검증 범위의 누락으로 기록한다.

수정은 서버의 입력 검사를 완화하는 방식으로 하지 않았다. 승인된38행의 기존ID·이름·순서·version1·active·표시 자료를 재확인하고, **모든 topic 참조 FK와 해당 ID를 가리키는 최소 receipt가0개일 때만** ID를 새 UUID v4로 수정하도록 조건을 걸었다. 다른 자료/참조가 생겼거나 잠금/제약 검증이 실패하면 전체 rollback한다. 신규 스키마·migration/기존 checksum 변경·행 삭제/계정 초기화는 없다. 이름·순서·그 외 토픽 속성은 유지했다.

- `uuid-repair/mapping.json`, `repair.sql`: 기존/신규 ID 대응과 조건부 정정 SQL. 기존 `topic-catalog-proposal.json/sql`은 실패 원본으로 보존하며 재사용하지 않는다.
- 07:22:26~27 UTC 실제 DB 조건 확인·수정 후 rollback 검증 종료0. FK/receipt가 존재하면 실패하는 guard를 통과했다.
- **07:23:07 UTC 동일 조건 재확인 후38행 commit**, 종료0. 실제 사용자 Follow·온보딩 진행은 변경하지 않았다.
- 07:23:43 UTC loopback/휴대폰 HTTPS GET 모두200, **38개 전부 UUID v4·RFC4122 variant**, 이름/순서 동일, 이전ID0개 확인. 스냅샷/선택에 결속된 ID가 바뀌므로 새 목록을 읽고 미저장 관심사3개를 다시 선택해야 한다.
- `onboardingResponses.uuid`도 응답/명령의 UUID v4와 variant를 검사한다. v5 및 잘못된 variant 반례는 수정 전 양 플랫폼4개 실패했고 수정 후 통과했다. 실패 원본 `uuid-repair/before-client-fix.log` 보존.
- 수정 후 영향 범위 **12 suite/128시험 통과·skip0**, typecheck/lint 종료0. 실제 FE→Spring→전용 PostgreSQL의 저장·응답 유실 복구2개 재실행 통과·실패/오류/JUnit skip0(`uuid-repair/spring-results`, Gradle28초·1실행/6UP-TO-DATE). E절의 전체2031개는 이전 소스 근거이며 이번에는 변경한 parser와 관련 흐름을 재검증했다.
- 최종 기기 빌드는 **Release7**,07:24:02~38 UTC 종료0. 내장 bundle4336866바이트, SHA-256 `55c305187b77c7616f7a539ed422a7c90eeca6859747e22727d4a38f60f6933f`. 본인 Personal Team/등록 기기·13구성요소 서명·현재 origin을 재확인했다. 설치/실행의 실제 시각·종료는 `uuid-repair/iphone-install-7-summary.json`, `iphone-launch-7-summary.json`에 남긴다.

Release7 업데이트 설치는07:24:56~07:25:03 UTC 종료0, process launch도07:25:03 UTC 종료0이다. 이번 수정의 소스 입력은 `uuid-repair/fe-inputs.sha256`에 고정했다. 기존 로그인 키체인·DB 사용자 진행은 유지했다. 실제 서버/휴대폰 터널은 유지하고 시험 전용 컨테이너0개를 확인했다. 커밋·push는 계속 미실행이다.

**사용자 실기기 재확인 — 2026-12-16 16:28 KST 기록:** 수정 후 Next를 누르자 `Recommended for you`로 이동하고 “추천할 항목이 없어요. 팔로우 없이 계속할 수 있어요.”와 하단 Finish가 표시된다고 사용자가 확인했다. 실제 아이폰의 관심사 저장·추천 단계 진입 실패는 재시험에서 해소됐다. 이번 확인은 사용자 조작/화면 관찰 근거이며 사용자 DB 행을 별도 조회한 근거와 구분한다.

**16:30 KST 추가 사용자 확인:** 앱 완전 종료→재실행 후 `Recommended for you`로 이어지는지 묻는 확인에 사용자가 “ㅇㅇ”로 답했다. 같은 추천 단계의 중간 재개는 실기기 확인 완료로 기록한다. 통신 실패 복구의 기기 조작, Finish 이후 온보딩 완료와 완료 후 재실행은 아직 확인 대기다.

## H. 아이폰 알림 권한 조회 실패와 native 호출 수정

사용자는 Finish 후 **Stay up to date**로 이동했으나 “기기 알림 권한을 조회하지 못했어요. 다시 요청하거나 건너뛰세요.”가 표시된다고 보고했다. 추천→알림 단계 이동은 사용자 확인이며, 온보딩 전체 완료와 원격 푸시 수신은 아직 확인한 것이 아니다.

원인은 `notificationPermissionAdapter.native.ts`의 `Promise.resolve().then(readPermission)`이다. Promise의 성공 콜백은 `undefined`를 한 인수로 전달하는데, 설치된 ExpoNotifications57.0.25의 `getPermissionsAsync`는 JS 인수0개인 native 함수다. `PermissionsModule.swift:19`와 expo-modules-core `JavaScriptUtils.swift:16`의 초과 인수 거절을 대조했다. 기존 Jest mock은 인수 개수를 검사하지 않아 이 문제를 놓쳤다. 실제 기기의 native 오류 로그를 별도로 수집했다고 주장하지 않으며, 제품 호출과 설치된 bridge 계약 및 엄격한 반례 시험으로 원인을 재현했다.

호출을 **`.then(() => readPermission())`**로 고치고 native bridge처럼 인수0개만 허용하는 회귀 시험을 추가했다. 실패를 숨기거나 OS 권한을 허용으로 간주하지 않는다. 조회는 프롬프트를 띄우지 않고, 사용자 요청 시에만 권한을 요청하는 기존 경계를 유지한다. 공식 [Expo 권한 조회 문서](https://docs.expo.dev/versions/latest/sdk/notifications/#getpermissionsasync)도 무인수 호출을 설명하지만, 해당 최신 문서와 설치된 버전을 구분해 실제 설치 소스를 우선했다(열람2026-12-16). 권한 조회는 원격 push token 등록과 별개이며 Personal Team의 push entitlement를 추가하지 않았다.

이번 산출물은 `BE/build/reports/fe-onboarding-20261216/notification-permission/`에 보존한다.

| 검증 | 이번 결과와 실행 근거 |
| --- | --- |
| 수정 전 반례 | `before.log`: iOS/Android 각각 새 반례 실패, **2 suite 실패·2시험 실패·10통과**. 기존 구현이 native 호출 계약을 어기는 것을 확인했다. |
| 수정 후 영향 회귀 | `after.log`: 권한 adapter·NotificationNavigation·OnboardingNavigation·onboarding 시험 **8 suite/92시험 통과·실패/skip0**. 명령은 `PATH=/opt/homebrew/opt/node@24/bin:$PATH npm --prefix FE test -- --runTestsByPath src/features/notifications/notificationPermissionAdapter.test.ts src/app/navigation/NotificationNavigation.test.tsx src/app/navigation/OnboardingNavigation.test.tsx src/features/onboarding/onboarding.test.ts`. |
| 정적 검사 | `npm run typecheck`07:36:47~07:37:00 UTC, `npm run lint`07:37:00~39 UTC 각각 종료0. `checks.json`과 개별 로그 보존. FE 전체/BE 전체는 이번 작은 native 호출 수정으로 반복 실행하지 않았다. |
| Release8 | `ios-personal-team-release-build-8.json`:07:36:48~07:37:27 UTC 빌드 종료0. `ios-release-artifact-8.json`: 본인 Personal Team·등록 기기·13구성요소 서명·현재 HTTPS origin·내장 Release를 확인했다. |
| 기기 업데이트 | `iphone-install-8-summary.json`:07:39:42~45 UTC 설치 종료0. `iphone-launch-8-summary.json`:07:39:45~46 UTC 실행 종료0. **앱 삭제 없이 업데이트**, 기존 로그인/진행 저장소 보존. |
| 입력 일치 | `fe-inputs.sha256`의 FE 입력581개를 빌드/검사 후 재대조해 변경0개(`input-match.json`). |

Release8 bundle은4336938바이트, SHA-256 `48fff7825d9e10e92f17bd90f0ebaf77485a9bd9fb37c329611a47f731753981`, 실행파일 SHA-256은 `28a43e11e1f45a8428d7af7b987cd2e42a2dc3be0771b9b029faa21c8336586f`다. 이전 Release6/7와 실패 로그는 보존한다. BE 제품·DB·migration·실제 계정 진행을 이번 수정에서 변경하지 않았다. Spring/휴대폰 HTTPS는 계속 유지하며 커밋·push는 하지 않았다.

다음 실기기 확인은 **Stay up to date 재진입 → 권한 조회 오류가 사라졌는지 확인 → Skip this step → Continue reading → 완료 후 앱 재실행** 순서다. 필요하면 프로필의 Continue setup으로 현재 저장 단계를 다시 연다. 이 결과는 아직 사용자 확인 대기다. 설치·실행·로그 조회는 연결된 아이폰에서 수행할 수 있지만, 현재 환경에는 화면 터치 자동화를 구성하지 않았다. 직접 버튼을 누르거나 화면을 자동 관찰한 결과로 기록하지 않는다.

**후속 사용자 확인 — 2026-12-16 16:43 KST 기록:** 위 세 가지 확인(알림 권한 조회 오류 해소, Skip this step→Continue reading, 완전 종료·재실행 후 온보딩 미재노출)을 안내한 뒤 사용자가 **“다 동작해”**라고 답했다. Release8의 해당 아이폰 정상 흐름을 사용자 수동 검증 완료로 갱신한다. 자동 화면 관찰이나 실제 사용자 DB 행을 별도로 대조한 근거로 확대하지 않는다. G절의 관심사 저장·추천 단계 재개 확인도 유지한다.

현재 남은 항목은 실제 추천 대상이 준비된 뒤의 작가/Publication Follow, 통신 실패·계정 전환 등의 실기기 복구 확인, Android 실기기 및 원격 푸시다. 실패 복구·동시성의 기존 격리 시험 근거는 그대로 유지한다. 이번 후속에서는 확인 기록만 갱신했고 제품 소스·설정·DB는 변경하지 않았다. 새 실패나 코드 변경이 없어 검사·빌드·설치를 반복하지 않았으며 커밋·push는 하지 않았다.
