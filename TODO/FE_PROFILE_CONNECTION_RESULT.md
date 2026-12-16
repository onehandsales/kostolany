# 서비스7 본인 프로필 조회·수정 FE 연결

**최신 Git 범위 2026-12-16 17:30 KST:** 아이폰 사용자 확인 후 로컬 커밋 요청을 받았다. 프로필 연결 코드·시험·기기 확인 기록18파일을 `feat: connect profile editing to account APIs` 범위로 확정했다. 아래 커밋 금지는 착수 당시 이력이며 이번 요청으로 로컬 커밋만 승인됐다. push·사진 업로드·개발용 UX 문구 정리는 포함하지 않는다.

착수2026-12-16 KST. 사용자 요청에 따라 완료된 온보딩28파일을 먼저 `b9887d1` (`feat: connect onboarding to account APIs`)로 커밋했다. 검증 입력581개 일치·staged diff 검사 후 커밋했고 직후 작업 트리는 비어 있었다. 이번 프로필 작업은 **커밋·push하지 않는다**. 기존 UI와 실제 Supabase 자료·서버·로그인 저장소를 보존하며 사진 업로드는 제외한다.

[직전 온보딩](FE_ONBOARDING_CONNECTION_RESULT.md) · [현재 인계](CURRENT_WORK_HANDOFF.md) · [백엔드 계정](BACKEND_ACCOUNT_RESULT.md) · [계정 상세](../AGENT/DESIGN/DB_API_DETAIL/ACCOUNT.md#api-acc-003)

## A. 범위·원본·규칙

현재 `ProfileScreen`·`ProfileEditorSheet`·`ProfileProvider`·`createProfileStore`·`profileValidation`과 화면/navigation 시험을 대조했다. `medium/flows/Profile/Editing profile information/ANALYSIS.md`·Adding pronouns 분석을 확인하고 원본05(`sc_05df03a16c6b466b8ba91d9d6244c2f5.png`)를 직접 열었다. 기존 Name50·bio160·대명사4개·자식 Done과 최종 Save 구분·Cancel 동작을 유지한다. 이번에는 새 화면/배치/스타일을 만들지 않는다. 보관 화면은 서버 저장·오류·멱등성의 실행 증거가 아니다.

| 계약·규칙 | 변경/검증 위치와 의미 |
| --- | --- |
| REQ-SOC-001·SET-002, ACC-003/004 | `createConnectedProfileSource`: 본인 GET/PUT `/v1/me/profile`, name/bio/pronouns 전체 snapshot, 현재 version CAS, 최소 receipt 기반 replay를 소비 |
| API-WRITE-001·API-COMPAT-001 | 발송 전 계정별 SecureStore 저널에 operationId·기대 버전·정규 입력·기존 photoAssetId 고정; 결과 불명은 같은 명령으로 복구; 현재 상태와 과거 적용 버전 구분 |
| API-SEC-001, FRONT PERFORMANCE_AND_SECURITY | 기존 `accountApi`의 JWT 갱신/요청 세대 재사용; 다른 계정의 journal을 보내지 않음; 토큰·프로필 원문을 로그에 남기지 않음 |
| FRONT ARCHITECTURE·STATE_AND_DATA | source가 통신/응답/저널 소유, store는 확정 표시/제출/세션 수명 소유; A→B→A 뒤 늦은 결과·미발송 queue 폐기, 새 조회로 복구 |
| FRONT CODE_CONVENTIONS·TESTING_AND_DELIVERY | TypeScript strict·한글 설명, 실제 사용자 Save/Cancel/재개·경합 반례 및 양 플랫폼 시험; native 설치와 기기 수동 확인을 분리 |
| BE-ARCH-001/002·BE-TX-001~004·DB-MIG-001 | BE 제품 경로/DDL/V1~V5 변경 없음; 기존 권한·AppUser/Profile 잠금·CAS·receipt·rollback 경로를 실제 HTTP/전용 PG로 검증 |
| BE-DOC-001 | 추가 Kotlin 통합 시험과 시나리오 선택 함수의 선언 바로 위 한글 KDoc 유지 |

사진 표시는 기존 인증 첫 연결과 같이 placeholder를 유지하며 서버의 `photoAssetId`는 source 내부에 보존한다. 텍스트 저장이 사진 제거 요청으로 바뀌지 않는다. 로컬 사진을 선택한 채 저장하는 경로는 차단하고, 실제 연결 모드의 picker는 기존 미지원 안내를 사용한다. 업로드·AST-004 표시·hold·실제 Storage는 후속이다. FE의 다른 화면/작가 관계/목록·글 전체를 실제 연결한 것으로 확대하지 않는다.

## B. 구현과 발견 사항

- **P01 미연결:** 기존 인증 adapter의 프로필은 `/v1/me` 읽기와 `PROFILE_WRITE_NOT_CONNECTED`였다. 실제 `ACC-003/004` source를 앱 조립에 연결하고 별도 `.profile.v1` 보안 저널을 둔다. 인증값은 이 저널에 복제하지 않는다.
- **P02 세션 수명:** 기존 store는 이전 세션의 저장 성공을 commit하고 대기 명령까지 다음 세션에서 보낼 수 있었다. 새 세션에서 개인 프로필 cache/대기를 비우고 이전 결과를 폐기하며 현재 조회를 다시 수행한다. 수정 전 신규 반례 실패를 보존했다.
- **P03 replay 현재값:** 기존 store는 응답 필드가 당시 제출과 다르면 무조건 실패했다. 검증된 replay는 최신 프로필·version을 표시하며 과거 값으로 복원하지 않는다.
- **P04 버전·사진 보존:** 편집 시작 버전을 제출에 결속하고 직접 확정한 앞선 저장만 같은 세션의 다음 제출 버전으로 이어 준다. 충돌 때 최신 조회를 하되 입력은 유지하고, 닫고 다시 열어 검토한 후 명시 Save를 요구한다. 기존 사진 ID는 전체 snapshot에 그대로 포함한다.
- **P05 시험의 옛 기대:** 기존 navigation 시험은 A→B→A 뒤 첫 A의 늦은 응답 자체를 표시하도록 기대했다. 새 A 조회 원본만 표시하도록 강화했다. 이전 저장 실패 직후 즉시 cache가 남아 있다는 시험도 새 조회의 완료를 기다리도록 수정했다. 실패를 숨기기 위해 서버 계약을 완화하지 않았다.
- **P06 전체 회귀에서 발견한 표시·사진 수명:** 세션 전환 때 개인 cache를 비우면서 관계 화면에서 쓰는 이미 확정한 공개 표시까지 잃었고, 이전 세션이 제출한 로컬 사진의 참조를 서버 원본 재조회 전에 해제했다. 첫 전체 실행의 기존 Android navigation 두 시험에서 재현했다. 개인 편집 snapshot과 확정 공개 표시를 분리하고 제출 사진은 재조회/해제까지 보존하도록 수정했다. 이 두 기존 시험의 기대값은 변경하지 않았다. 새 계정의 개인 편집에 이전 계정의 결과를 표시하지 않는다. mock 사진 회귀 보존은 실제 사진 업로드 연결을 의미하지 않는다.

## C. 실행·환경과 실패 보존

산출물: `BE/build/reports/fe-profile-20261216/`. 비밀 설정은 기존 Git 제외 경계에만 둔다.

- `store-before.log/json`: 수정 전 두 반례를 iOS/Android로 실행해 **4실패**, 선택 제외34skip. 이 skip은 전체 실행/JUnit skip과 구분한다.
- `typecheck-first.log/json`: 새 parser의 `never` 함수형 변수에 대한 TypeScript 흐름 좁히기 오류로 종료2. 명시 함수 선언으로 수정했고 `typecheck-second.log`는 종료0이다.
- `related-first.log`:10 suite 중4실패·6통과, 시험4실패·116통과. P05의 옛 세션 기대 두 가지를 양 플랫폼에서 확인했다. 신규 source의 계약/반례 시험은 통과했다.
- `reviewed-checks.json`·`related-second.log`: typecheck/lint·Node proxy2개·관련10suite120시험 통과. `fe-full.json/log`의 첫 전체 실행은07:57:54~08:02:33 UTC, 종료1,348suite 중2실패346통과·2시험 실패2077통과·기존skip1이다. 이후 P06 수정 후 `profile-regression-final`10suite114시험과 typecheck/lint를 새로 통과했다. 전체 재실행은 이 실제 결함과 제품 수정 때문에 수행한다.
- 휴대폰용 프로필 두 경로를 적용하려고 프록시/임시 HTTPS를 재시작했다. 첫 신규 주소 발급은 Cloudflare429로 실패했고 재시작 상태를 먼저 조회한 보조 점검도 origin 부재로 중단했다. `phone-restart-first-failure.json`을 보존한다. 시간 간격 후 단일 재시도는07:59:48~07:59:52 UTC에 성공했다(`phone-retry-2.json`). 새 origin은 기존 Git 제외 `.env.local`에만 반영했다.08:05:06 UTC의 `live-profile-unauthenticated.json`에서 loopback/휴대폰 HTTPS의 GET·PUT 모두401·private,no-store·requestId를 확인했다. 이 점검의 실제 사용자 업무 쓰기는0회다.
- 이번 Docker socket은 `/Users/jaegeunsong/.docker/run/docker.sock`, Docker28.5.1, 이미지postgres17.12-bookworm ID `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`다. Corretto21.0.5·Gradle8.14.3·Node24를 사용한다.
- 전용 DB는 `kostolany_integration_stage7`, fixture_admin/foundation_migration/foundation_runtime 역할 분리·UTF8·PG17.12 검증, 컨테이너 내부 `/var/lib/postgresql/data`를 사용한다. DB/Spring/Auth/JWKS는127.0.0.1 임시 포트이며 기존 `IsolatedDatabase`의 명시 종료로 정리한다. 실제 Supabase와 `BE/build/supabase-stage7`은 재초기화하지 않는다.
- 실제 명령·시각·종료 코드는 각 실행 JSON에 저장한다. BE 제품을 변경하지 않으므로 기존 JAR을 재빌드하거나 BE 전체 검사 통과 수치를 재사용하지 않는다. 계정 integration·정적/architecture 검사와 실제 FE adapter 시험을 실행한다.

## D. 최종 검증·기기 설치·잔여

실행 산출물은 모두 `BE/build/reports/fe-profile-20261216/`에 두었다. 주요 명령은 다음과 같고 각 이름의JSON에 시작·종료 UTC와 종료 코드를 남겼다.

| 실행 | 실제 결과·범위 |
| --- | --- |
| `npm run typecheck`, `npm run lint` | 최종 종료0. `typecheck-final`·`lint-final` |
| `node --test test/phoneApiProxy.test.cjs` | 2개 통과. 허용 프로필 GET/PUT, query·POST·DELETE·사진 업로드 경로 거절 |
| `node node_modules/jest/bin/jest.js --runInBand --runTestsByPath …` | 최종 관련10suite114시험 통과·skip0. 새 source/store·기존 Profile/Details/Relationship navigation 포함 |
| `node node_modules/jest/bin/jest.js --maxWorkers=2 --json --outputFile=…/fe-full-final-results.json` | 최종348suite 통과·2079시험 통과·실패0·기존 플랫폼skip1.08:05:36~08:10:46 UTC·종료0. 실행 입력742개 해시 불일치0 |
| `BE/gradlew -p BE formatCheck koreanDocCheck architectureTest integrationTest --tests com.kostolany.account.FeAuthAccountIntegrationTest --tests com.kostolany.account.AccountApiIntegrationTest` | 종료0. 계정26+실제FE연결3=29개 통과·실패/오류/JUnit skip0.11task 중6실행5UP-TO-DATE를 구분. `spring-first`와 복사한JUnit 원본 보존 |
| `BE/gradlew -p BE integrationTest --tests com.kostolany.account.FeAuthAccountIntegrationTest` | P06 이후 실제 auth/onboarding/profile adapter3개 재실행·통과, 실패/오류/JUnit skip0.08:05:38~08:06:23 UTC. `spring-final` |

첫 Spring 실행의 기존 계정HTTP277표본·위반 반례2개와 새 프로필12표본·반례9개를 구분한다. 새 프로필 표본에는 실제200·409, 응답 유실 뒤 재전송과 동일body, 앱 저장소 복원 뒤 같은operation 복구가 포함된다. 최종 재실행에서도12/9를 확인했다. 전용 PostgreSQL 최종 조회에서 프로필version6·최소receipt5개를 확인했다. 읽기·동일값 Save·replay가 별도 업무 저장을 늘리지 않는다. 프로필 원문/토큰은 시험 요약에 남기지 않는다.

전체 FE의 기존skip1은 `NativePassageText.test.tsx`의 iOS 내용 높이 시나리오를 다른 플랫폼 프로젝트에서 제외한 항목이다. 이번 profile 시험을 건너뛴 것이 아니다. 최종 전체 로그에 VirtualizedList의 `act` 경고2건이 있으며 실패0과 구분한다. 경고를 숨기거나 전부 해소됐다고 판정하지 않았다. 범위가 같은 실제 회귀의 새 실패는 없으므로 전체 검사를 다시 반복하지 않는다. 마지막 Kotlin 변경은 시험 설명을 실제 범위에 맞춰 명확하게 한 KDoc만이며 `backend-doc-final`의 formatCheck/koreanDocCheck로 따로 확인한다.

BE 제품·원본DDL·OpenAPI298개 입력은 HEAD와 바이트 일치했다. 기존bootJar SHA-256은 `ee93e357a973783d7b6083ac17378184950776b8d9278b5d60ee260b8f0fd55d`다. 이번에는 BE 제품·스키마를 바꾸지 않아 전체BE test/check/migration/schemaComment/bootJar는 재실행하지 않았다. 과거929개를 이번 전체 통과로 적지 않는다. source와hash목록은 `fe-final-inputs.sha256`, `unchanged-backend-ddl-openapi.sha256`, `final-input-verification.json`을 사용한다.

아이폰은 본인 Personal Team만 사용해 Release를08:05:37~08:06:28 UTC 빌드했다. codesign 전체13구성·등록 기기·본인 인증서·내장 JS·현재 임시 HTTPS·`__DEV__=false`·원격 push entitlement 부재를 확인했다.08:07:59~08:08:06 UTC 업데이트 설치·실행 종료0, 앱 제거/키체인 초기화는 하지 않았다. 번들4,350,570bytes의 SHA-256은 `e1fb700b7f527f2566654c2c2066190783ef2e73ecaed514f348dd1936c8afcc`이며 프로파일 만료는2026-12-23 02:59:37 UTC다. 프로필 Save를 실제 손으로 눌러본 성공은 아직 사용자 확인 전이다.

08:08:53 UTC 전용 시험 컨테이너0개를 확인했다. 기존 Supabase 자료를 초기화하지 않았고 실제 사용자의 프로필은 자동 시험에서 변경하지 않았다. 휴대폰 확인용 Mac Spring·loopback 프록시·임시 HTTPS는 유지한다. 비밀 파일은 기존 Git 제외 경계에 두며 이번 프로필 변경은 미커밋·push없음이다.

## E. 아이폰 확인 순서

1. 업데이트된 앱을 열고 로그인 화면이면 기존 이메일 OTP로 로그인한다. 새 임시 API origin 때문에 재로그인이 필요할 수 있다. 기존 완료된 온보딩이 다시 뜨면 저장을 진행하지 말고 알려준다.
2. 하단 Profile → **Edit your profile**을 연다. 이름·소개·대명사를 확인하고 사진은 변경하지 않는다. 소개/대명사의 자식 화면 Done은 아직 최종 서버 저장이 아니다.
3. 이름이나 소개를 조금 바꾸고 **Save**를 누른다. 시트가 닫힌 후 프로필 이름·About의 소개가 반영되는지 확인한다. 앱을 완전히 종료했다 다시 열어 값이 유지되는지 확인한다.
4. Edit profile에서 다른 값으로 바꾸고 **Cancel**로 닫는다. 다시 열었을 때3번에서 저장한 값이 남아야 한다. Save를 이미 누른 뒤 닫는 것은 발송한 서버 명령의 취소/rollback이 아니다.
5. Edit profile을 연 상태에서 비행기 모드로 전환하고 값을 수정해 Save한다. 실패 안내와 입력이 유지되어야 한다. 인터넷을 복구한 뒤 입력을 바꾸지 않고 **Retry**한다. 같은 명령으로 결과를 확인하고 성공한 값이 표시되어야 한다. 실제 서버 커밋 후 응답 유실은 격리 시험에서 재현했으며 비행기 모드만으로 그 정확한 경계를 증명하지 않는다.
6. 다른 기기에서 변경했거나 복구한 명령과 새 입력이 다르면 ‘닫은 뒤 다시 열어 최신 내용을 확인’ 안내가 나온다. 입력을 필요하면 따로 보관하고 닫아 최신 프로필을 읽은 후 새로 명시 Save한다. 자동으로 최신 version에 덮어쓰지 않는다.
7. 계정 전환 시험용 두 번째 **본인 계정**이 준비된 경우 로그아웃→다른 계정→첫 계정으로 이동한다. 서로의 개인 프로필·편집 입력이 섞이지 않고 각 서버 값이 복구되어야 한다. 다른 사람/대표님 계정은 사용하지 않는다. 이 흐름은 자동 격리 시험에서 검증했고 실제 두 계정 기기 시험은 대기다.

통신 실패가 계속되면 Mac Spring8080·현재 `phone-connection-state.json`·아이폰 인터넷을 확인한다. 토큰/비밀번호/프로필 원문 없이 실패 단계와 화면 오류만 기록한다. 터널을 다시 만들면 앱 내장 origin도 바뀌므로 임의 재시작하지 않는다. 화면 터치의 직접 자동 조작은 이 환경에 설정하지 않았으며 설치/실행 성공을 수동 성공으로 확대하지 않는다.

## F. 범위와 후속

이름·소개·대명사 조회/저장의 코드·격리 검증과 iOS 설치를 완료했다. **아이폰의 프로필 변경 반영·재실행 후 이름 유지·Cancel·통신 실패 시 입력 유지와 Retry 저장·A→B→A 계정 격리는 아래 G절에서 사용자 확인 완료**다. 소개/대명사 각각의 수동 시험과 Android 실기기는 별도 미확인으로 유지한다. 실제 사진 업로드·AST-004 표시, 공개 신원/Follow 등 다른 화면의 전체 실제 연결, 외부 공급자·배포는 후속이다. 기존 온보딩 실기기 성공을 새 프로필 성공으로 재사용하지 않는다. 조건부9행6사안 CA-P03·MM-P01·MM-U01·NS-U01·NS-U02·NS-U03은 유지한다.

## G. 아이폰 사용자 확인

2026-12-16 17:18 KST 기록: Profile→Edit your profile→이름 변경→Save 안내 후 사용자가 “변경 됌”으로 변경 반영을 확인했다. 정상 저장 뒤 화면 반영의 사용자 관찰 근거다. 별도 DB 조회나 재실행·취소·장애 복구까지 확인한 것으로 확대하지 않는다. 다음은 앱 완전 종료 후 값 유지와 미제출 수정의 Cancel 확인이다. 이번에는 문서만 갱신했으며 제품 변경·검사 재실행·커밋·push는 하지 않았다.

2026-12-16 17:19 KST 추가 기록: 앱 완전 종료·재실행 뒤 이름 유지와 미제출 수정→Cancel 뒤 기존 이름 유지를 요청했고 사용자가 “ㅇㅇ”으로 확인했다. 이 두 수동 확인을 완료로 기록한다. 다음은 네트워크 단절 중 저장 실패·입력 유지와 복구 후 동일 입력 Retry다. 실패 복구나 두 계정 격리까지 완료로 확대하지 않으며 제품 변경·검사 재실행·커밋·push는 하지 않았다.

2026-12-16 17:20 KST 추가 기록: 편집 중 비행기 모드·Wi-Fi 끄기→Save 실패 안내와 입력 유지→인터넷 복구→동일 입력 Retry 저장 순서를 안내했고 사용자가 “ㅇㅇ”으로 확인했다. 실제 기기의 통신 실패 복구 확인으로 기록한다. 서버 커밋 직후 응답만 유실된 정확한 시점은 격리 시험 근거로 구분하며 두 계정 기기 시험·소개/대명사 각각의 수동 시험까지 확인한 것으로 확대하지 않는다. 문서만 갱신했고 커밋·push는 하지 않았다.

2026-12-16 17:24 KST 추가 기록: A 로그아웃→본인의 다른 이메일 B 로그인→A의 이름/소개 혼입 없음→A 재로그인 후 기존 프로필 유지 순서를 안내했고 사용자가 “ㅇㅇ 동작함.”으로 확인했다. A→B→A의 실제 기기 계정 격리를 사용자 확인 완료로 기록한다. 계정 이메일·프로필 원문은 남기지 않는다. 이번 범위의 저장·취소·복구·계정 전환 기본 흐름은 아이폰 확인을 마쳤다. 사진 업로드 연결은 다음 별도 요청이며 이번에는 문서 갱신만 수행하고 커밋·push하지 않았다.

## H. 커밋 전 확인

2026-12-16 17:30 KST HEAD는 `b9887d1`, index는 비어 있었고 변경18파일은 이번 프로필 연결·시험·기록과 일치했다. 최종 FE 검사 입력742개와 현재 파일의 해시 불일치0, 최종 변경 manifest의 비문서 코드 불일치0을 확인했다. FE 전체348suite·2079시험 통과/기존skip1, Spring29개 및 최종adapter3개 통과, 마지막 formatCheck/koreanDocCheck 종료0의 실행 근거를 그대로 사용한다. 이후 제품 변경이나 새 실패가 없어 같은 전체 검사는 반복하지 않았다. 새 확인은 입력 일치·Git diff·스테이징 범위 검사이며 신규 시험 실행으로 계산하지 않는다. 실제 커밋 식별자는 이 파일의 `git log -1 -- TODO/FE_PROFILE_CONNECTION_RESULT.md`로 확인한다. 비밀 설정·build 산출물·실제 DB·사진 업로드·UX 문구 정리는 커밋 대상에 추가하지 않았다.
