# 서비스7 계정·프로필·기본 설정 구현 기록

**서비스7 세 번째 묶음 인계 소비 — 2026-12-07:** [토픽·추천·팔로우·온보딩6개 제품 API](BACKEND_ONBOARDING_RESULT.md#onboarding-final-review)를 구현하고 기존 계정8개를 회귀했다. 아래 계정 당시98개와 이번 전체121개 검사를 구분한다. COM-001은 조회, COM-002는 Follow 설정·해제, COM-003은 작가 이메일 선택이며 아래 후속 설명의 잘못된 묶음 표기를 정정했다.

**최신 추가 검토:** [a2b5d7c 커밋 후 재검토](#account-post-commit-review-20261207). 아래96개/커밋 전 HEAD는 최초 구현 당시 근거다.

착수: 2026-12-06, HEAD `48b70cdc12d23352765ac05226c8afcd7880a7c9`, tracked/untracked 변경 없음. 기준 파일 해시는 `BE/build/reports/account-20261206/baseline.sha256`에 보존했다. 다른 터미널 변경은 편집 직전에 다시 확인한다.

## 승인 범위와 진행

A(ACC-001/002) → B(ACC-003/004) → C(ACC-007/008) → D(ACC-009/010) → E 연결 검토 순서다. A~E 제품 구현·격리 검증을 수행했다. 최종 판정은 아래 결과이며 과거71개를 이번 통과 수치로 사용하지 않는다. 온보딩·업로드·공개 프로필·다른 업무 API·FE 교체·커밋은 제외한다.

| 단위 | 요구·직접 근거 | 저장·계약 | 상태 |
| --- | --- | --- | --- |
| A | AUTH-001~004; FE auth/createAuthStore·createEmailAttempt; medium Logging in 분석 | ACC-001/002, AppUser/Profile, Auth 현재 사용자 조회 | 실제 HTTP/PG 5건 통과 후 B 착수 |
| B | SOC-001/SET-002; ProfileEditorSheet·profileValidation·pronouns·profilePhoto; medium 프로필 편집/대명사 분석 | ACC-003/004, Profile/Asset/AssetPreparation/MutationReceipt | A+B 10건 통과 |
| C | READ-002; createReadingSettingsStore·DefaultLevelSheet·useEntryExplanationPreference | ACC-007/008, ReadingPreference/MutationReceipt | A~C 12건 통과 |
| D | SET-001; createDisplaySettingsStore·displayTypes·SettingsExtrasScreen; medium Settings/다크모드 분석 | ACC-009/010, DisplayPreference/MutationReceipt | A~D 15건, 최종 계정 통합24건 통과 |

## 기술 경계

- 기존 Kotlin/Spring MVC 모듈형 모놀리스를 유지한다. account application이 거래를 소유하고 assets 공개 application 계약으로 사진 잠금/준비 보호를 이전한다. SQL 잠금·CAS를 직접 표현하는 JDBC를 사용하며 불필요한 JPA entity 복제는 하지 않는다.
- Auth 외부 조회는 DB 거래 밖에서 수행한다. 검증된 principal에는 원문 토큰을 추가 저장하지 않고 요청 수명 안에서만 adapter가 현재 Bearer를 전달한다. GET me/bootstrap 외 개인 조회·저장에는 Auth HTTP를 강제하지 않는다.
- bootstrap의 자연 키와 세 종류 CAS 영수증을 분리한다. 준비 보호와 프로필 참조는 같은 DB 거래에서 확정하며 파일 업로드/정리 worker를 구현하지 않는다.
- 기존 V1~V4와 Supabase 보존 볼륨을 유지한다. PostgreSQL 17.12 전용 Testcontainers와 합성 auth.users만 사용하며 기존 local Supabase 실행 근거와 구분한다.

## 자료·규칙 적용 기록

직접 계약은 ACCOUNT 최신 유효 범위, CONTENT_ASSETS 사진/수명, 통합 DDL/OpenAPI다. 상위 요구·기능·관계·API와 서비스6 및 공통 기반 인계를 함께 대조한다. FE/보관 medium이 제품 동작 기준이고 공식 기술 자료는 서버 연동 계약만 보완한다. 이번 medium 분석 열람을 과거 원본 전체 재열람/기기 실행으로 표현하지 않는다.

공식 확인(2026-12-06): [Supabase getUser](https://supabase.com/docs/reference/javascript/auth-getuser), [JWT](https://supabase.com/docs/guides/auth/jwts). 현재 사용자 네트워크 조회와 서명된 JWT 신원을 구분한다. 실제 프로젝트 issuer·키·로그인·Storage 설정은 미검증이다.

완료 집계·규칙 ID→구현→검증 연결·실패/재실행·잔여는 각 단위 실행 뒤 아래에 갱신한다. 조건부 9행/6사안 및 실제 Auth/Storage/FE/기기 잔여는 유지한다.

## 단위 실행과 발견 이력

- A 첫 실행 5개 중1 실패: 시험에서 요청 문구의 `app.mutation_receipt`를 사용했으나 기존 통합 DDL은 `app.command_receipt`였다. 제품 bootstrap은 정상이고 잘못된 시험 조회를 수정했다. 계정 상세에는 DB-SYS-01 물리 이름을 명시했다. V1~V4 변경 없음. 재실행5/5.
- B 첫 실행10개 중2 실패: 고립 surrogate를 Java HTTP UTF-8 encoder가 `?`로 바꾼 시험 입력과 같은 transaction에서 캐시된 pg_stat_activity 조회였다. ASCII JSON `\\uD800` 전송 및 pg_stat_clear_snapshot 이후 관측으로 고쳤다. 기대값이나 제품 제약은 완화하지 않았다. 재실행10/10, 두 runtime 연결의 동시 Lock 대기 확인.
- B 직접 계약 발견: ACC004Request의 원문 maxLength가 FE의 NFC 후 코드 포인트 제한과 달랐다. ACCOUNT/OpenAPI에 원문64KiB와 정규화 후50/160을 구분했다. 응답 Profile 제한·bootstrap 원문40 UTF-16 유지.
- C 실행12/12. GET 무삽입,0→1, 같은 ID replay/다른 입력 충돌, 다른 사용자·명령 종류 격리, 실제 첫 저장 잠금 경합 확인.
- 한 번의 재실행 명령을 저장소 루트에서 호출하여 출력 경로가 없어 셸 종료1이었다. DB 시험은 시작되지 않았으며 올바른 BE 작업 위치에서 실행했다.

실행 로그: BE/build/reports/account-20261206/{a-test,a-retest,b-test,b-retest,c-test,d-test}.log. 최초 실패 XML은 a-first-failure.xml/b-first-failure.xml로 보존했다. 각 Gradle task의 소스/DDL 해시와 UTC 시작 시각은 build/reports/verification에 생성된다. 최종 변경 이후 전체 검사는 별도 기록한다.

## 내부 선택의 이유·대안·영향

- bootstrap: INSERT ON CONFLICT(auth_subject) DO NOTHING으로 경쟁 loser의 transaction을 실패 상태로 만들지 않고 다음 READ COMMITTED 조회로 winner를 읽는다. 별도 unique 예외 후 transaction 재개보다 단순하고 AppUser/Profile 원자성은 유지한다. operationId는 추적 입력이며 이 CAS receipt에 넣지 않는다.
- 세 CAS 명령: account 전용 AccountMutations 내부 절차를 공유한다. 다른 업무의 발행/구매/신고 receipt를 합치는 범용 엔진은 아니다. AppUser 비키 잠금→aggregate→preparation→정렬 asset→receipt, 잠금 전/후 receipt 확인과 이후 가변 상태 검증을 유지한다.
- 사진: profile.photo_asset_id가 실제 참조 원본이다. 별도 사용처 복제 테이블·정리 큐를 만들지 않는다. assets public application 서비스가 MANDATORY 거래에서 준비/파일을 잠그고 active 보호만 transferred로 증가시킨다. 다른 hold나 bytes는 변경하지 않는다.
- 현재 Auth 사용자: issuer에 고정한 /user, publishable API key, 현재 요청 bearer만 사용한다. 계정 GET/bootstrap만 외부 조회를 호출하며 controller·receipt·principal에 토큰을 복사하지 않는다. 기존 legacy anon key를 추측해 허용하지 않고 현재 publishable 키 설정을 요구한다. 실제 프로젝트 키 종류 확인은 연결 전제다.
- DB 장애: lock timeout 등 일시 실패는503, 읽기는later/쓰기는sameOperation이다. deadlock/serialization만 전체 transaction 최대2회, 무결성 오류는500으로 드러낸다. 임의 Retry-After는 생성하지 않는다.


<a id="account-final-review"></a>

## E 연결 검토와 현재 판정 — 2026-12-07 KST

착수 HEAD와 종료 HEAD는 `48b70cdc12d23352765ac05226c8afcd7880a7c9`이며 커밋하지 않았다. A→B→C→D별 구현/시험 뒤 E에서 독립 관점으로 원문·제품 코드·실제 응답·DB 상태를 다시 대조했다. 제품 Controller3개/HTTP8개이며 테스트 Controller로 제품 구현을 대신하지 않았다. 새 제품 Entity 없이 JDBC로 기존 PostgreSQL 제약과 명시 잠금을 소비한다.

**판정:** 이번8개 제품 API, 통제된 Auth HTTP/JWKS, 일반 PostgreSQL17.12와 실제 Spring HTTP/application/transaction의 승인 범위는 구현·검증했다. 실제 Supabase 프로젝트의 Auth/Storage·FE 연결·기기 흐름과 계정 영역 전체 완료는 아니다. 온보딩·공개 프로필·업로드·수신/차단/로그아웃 API는 이번에 구현하지 않았다. 서비스5 상세135/135·계약126/135·조건부9행/6사안은 바꾸지 않는다.

### API별 구현·검증 연결

경로는 `BE/src/main/kotlin/com/kostolany/server/` 기준이다. 시험은 `BE/src/test/kotlin/com/kostolany/account/AccountApiIntegrationTest.kt`에서 실제8개 제품 경로를 소비한다. 단위 이름은 JUnit 개별 메서드 또는 동일 접두사 그룹이며 반복 입력 사례를 별도 시험 개수로 부풀리지 않는다.

| API | 요구와 직접 근거 | DTO → 저장 → 제품 구현 | 이번 실제 검증 |
| --- | --- | --- | --- |
| ACC-001 GET me | AUTH-001/003/004, SET-002, SOC-001; auth store·설정 현재 이메일 | MeResponse → app_user/profile 조회 → AccountController/AccountService/AccountTransactions | aReadAndBootstrap…, aProviderFailures…, eAllEight…, eBootstrapProviderName…: 무행200·GET 무삽입·현재 Auth 이메일·장애/무결성 오류 |
| ACC-002 bootstrap | AUTH-001/002/004/005; createEmailAttempt의 이름40 UTF-16·시도 수명 | BootstrapRequest/MeResponse → app_user/profile/story_list → AccountTransactions + library.application.DefaultReadingList | aBootstrapInput…, aConcurrentBootstrap…, aBootstrapFailure…, aDefaultReadingList…: 이름 후보·기존 보존·실제 동시 최초 생성·목록 포함 rollback·같은 ID 재조회 |
| ACC-003 프로필 GET | SOC-001/SET-002; ProfileEditorSheet/store | ProfileSnapshot → profile → ProfileController/ProfileService | bProfileValidation…/eAllEight…: 본인·미초기화·필수 인증·SQL 장애, 공개 프로필과 분리 |
| ACC-004 프로필 PUT | SOC-001/SET-002; profileValidation/pronouns/profilePhoto | ProfileRequest/AccountWriteResult<ProfileSnapshot> → profile/asset/asset_preparation/command_receipt → ProfileService/AccountMutations + assets.application.ProfilePhotoReferences | b*·eProfileMetadata…·eCompetingDifferentInputs…: 정규화·전체 snapshot·사진 연결/유지/제거·준비 이전·낡은 버전/동시 충돌·receipt 실패 rollback |
| ACC-007 읽기 GET | READ-002; reading store·DefaultLevelSheet·useEntryExplanationPreference | ReadingSnapshot → reading_preference → PreferenceController/PreferenceService | c*·eAllEight…: adult/v0/null·GET 무삽입·본문 임시 선택과 분리 |
| ACC-008 읽기 PUT | READ-002; 기존 기본값 저장 흐름 | ReadingRequest/AccountWriteResult<ReadingSnapshot> → reading_preference/command_receipt → AccountMutations.reading | c*·eCompetingDifferentInputs…·eTransactionRetry…:0→1·최초 경쟁·enum·버전/명령 분리·실제 재시도 한도 |
| ACC-009 표시 GET | SET-001; display store/types·SettingsExtrasScreen | DisplaySnapshot → display_preference → PreferenceController/PreferenceService | d*·eAllEight…: system/system/100/default/true·v0/null·GET 무삽입 |
| ACC-010 표시 PUT | SET-001; 테마/서체/크기/하이라이트 표시 설정 | DisplayRequest/AccountWriteResult<DisplaySnapshot> → display_preference/command_receipt → AccountMutations.display | d*·eCompetingDifferentInputs…:5필드 원자 저장·필수/null/범위/간격·첫 저장 경쟁·다른 설정 보존 |

DB-ACC-01/02/04/05, DB-AST-01/02, DB-SYS-01과 기본 목록 DB-LIB-01만 직접 소비한다. Auth 관리 객체는 시험 전용 합성 fixture이며 제품 코드가 auth.users를 쓰지 않는다. 원본 trace의 ACC-002→DB-LIB-01 및 관련4개 AUTH 요구의 연결 누락도 양방향으로 보완했다. DB-ACC-03 등 설계 추적의 후속 의존이 존재한다고 이번에 해당 테이블을 구현한 것으로 표현하지 않는다.

### 직접 확인한 재현 근거

- FE 인증: `src/features/auth/createAuthStore.ts`, `createEmailAttempt.ts`, 관련 store 시험의 가입/로그인 후보·이전 시도·초기화 실패 계약.
- FE 프로필: `ProfileEditorSheet.tsx`, `createProfileStore.ts`와 시험, `profileValidation.ts/.test.ts`, `pronouns.ts`, `profilePhoto.ts/.test.ts`. 최종 Save·대명사 순서·임시 사진 수명·NFC/코드 포인트를 대조했다.
- FE 기본 설정: `createReadingSettingsStore.ts/.test.ts`, `DefaultLevelSheet.tsx`, `article/useEntryExplanationPreference.ts`, `createDisplaySettingsStore.ts/.test.ts`, `displayTypes.ts`, `SettingsExtrasScreen.tsx`. FE의 취소/늦은 응답 폐기는 서버 transaction 취소와 구분한다.
- medium은 관련 Logging in·프로필 편집·Adding pronouns·Settings·Switching to dark mode의 보관 분석을 참조했다. 이번에 이미지로 직접 연 화면은 프로필 편집05(`sc_05df03a16c6b466b8ba91d9d6244c2f5`)와 다크모드02(`sc_9b1044709d764fe682a5e95603fd5c56`) **2장**이다. 전 흐름 원본 전수 재열람이나 기기 실행이라고 하지 않는다.
- 상위 요구/기능/관계/API 윤곽과 최신1~6단계 검토는 이번8개와 직접 의존에 한정해 읽었다. 전체80개를 새로 검토/실행한 결과가 아니다. 최신 멤버십·구독·결제·혜택 유지/Facebook 제외를 보존했다.

공식 기술 확인일2026-12-06: [Auth getUser](https://supabase.com/docs/reference/javascript/auth-getuser), [JWT](https://supabase.com/docs/guides/auth/jwts), [API keys](https://supabase.com/docs/guides/getting-started/api-keys), [Auth 공개 REST OpenAPI](https://raw.githubusercontent.com/supabase/auth/master/openapi.yaml). `/auth/v1/user`의 현재 사용자 조회, 프로젝트 API key와 사용자 Bearer의 구분만 적용했다. 공개 master 문서는 실제 프로젝트 배포 버전 증거가 아니며 최신 Medium UI로 로컬 기준을 바꾸지 않았다. 새 Auth SDK를 도입하지 않고 JDK21 HTTP client를 사용한다.

### 발견·보완·별도 재검토

| ID | 발견과 수정 | 이유·대안·영향·확인 |
| --- | --- | --- |
| S7-A01 | 요청/시험의 mutation_receipt 표현과 실제 DB-SYS-01 command_receipt 이름 차이 | 기존 DDL 명칭을 재사용하고 ACCOUNT에 논리/물리 이름을 명시. 새 테이블·migration 없음. receipt 재현 시험으로 확인 |
| S7-A02 | OpenAPI의 ACC004 원문 maxLength가 FE의 NFC 후50/160 코드 포인트와 충돌 | 요청2필드만 x-normalized-maxLength와 정규화 규칙으로 교정. 원문64KiB·응답 길이·bootstrap40 UTF-16은 유지. 자르기/길이 확대 대안은 거절. 실제 NFD50자 HTTP/DB 성공,51자 거절, AJV 확장과 검사기 반례 연결 |
| S7-A03 | ACCOUNT의 영역3 인계에 있는 bootstrap Reading list 보장을 최초 제품 코드와 추적표가 누락 | 기존 `library.ensureReadingList` 계약에 해당하는 최소 공개 application 호출만 추가. profile/기본 목록/사용자를 같은 transaction으로 확정. 목록 API·항목/Undo/worker는 구현하지 않음. 실제 두 DB 연결 bootstrap 경쟁과 목록 삽입 실패 전체 rollback·GET 무삽입 확인 |
| S7-A04 | Kotlin/HTTP 시험 입력 및 관측 fixture의 오류 | 고립 surrogate의 wire encoding과 pg_stat_activity snapshot을 수정. 기대 계약 완화 없이 재검증. 상세 실패는 위 이력 보존 |
| S7-A05 | 시험의 기본 properties보다 application 설정 파일이 우선해 Spring이8080에서 실행됨 | 실제 로그를 보고 명시 시작 인자로 server.port=0/loopback을 전달하고 적용값을 검증했다. 제품 설정은 그대로이며 다른 서버를 종료하지 않았다. 마지막 재실행의 실제 임시 포트는 아래 기록 |

S7-A06: 최종 필드 오류 예시 대조에서 설명 수준/배율 간격이 일반 INVALID_VALUE이고 JSON 변환 오류는 빈 fieldErrors였음을 확인했다. 명세의 INVALID_ENUM/INVALID_STEP 및 선언된 DTO 필드의 INVALID_TYPE/UUID INVALID_FORMAT을 실제 HTTP에서 확인하도록 보완했다. 공통 JSON 오류 변환은 reflection으로 확인한 선언 필드만 노출하며 미지 필드명·입력값·예외 메시지는 반환하지 않는다. JSON 구문/확인 불가 위치는 기존 빈 배열을 유지한다. 실제8개 API 및 기존 공통 HTTP 전체 회귀로 확인한다.

최종 코드 대조는 인증 subject→AppUser→소유 singleton, static validation→receipt precheck→AppUser/aggregate 잠금→receipt 재확인→CAS→가변 사진 검증→원본/보호/receipt commit 순서를 확인했다. bootstrap 자연 키는 세 CAS 영수증과 분리했다. 성공 replay는 appliedVersion과 현재 snapshot을 함께 반환하며 이후 사진 정리 상태로 과거 성공을 실패시키지 않는다. 읽기/표시 version과 command kind가 분리되고 다른 사용자 데이터는 바뀌지 않는다.

추가 점검에서 ACCOUNT의 초기 계정별120/분·쓰기60/분은 **도입 시 분산 집계/429를 검증할 제안값**임을 확인했다. 이번에 분산 rate limiter나 실제 부하 SLO를 구현/입증한 것으로 올리지 않는다. Auth API 응답1MiB·전체 timeout은 내부 보호값이며 제품 보존 정책이 아니다.

### 적용 규칙 → 코드 → 증거

| 규칙 | 적용 위치와 실제 근거 |
| --- | --- |
| ENG-RULE-001/002, ENG-DESIGN-001, QLT-WORK-001 | 최신 사용자 범위·착수 해시·수정 전 대조·위 기술 선택. FE/medium 및 고정 빌드/DDL 보존 |
| BE-ARCH-001/002, BE-KT-001/002/003 | account api/application/domain/infrastructure, assets/library 공개 application, 기존 Wrapper·버전. architectureTest3건과 컴파일된 금지 의존 반례 통과 |
| BE-SEC-001, API-SEC-001, SB-AUTH-001 | 검증된 subject만 Controller 인자로 사용; Auth adapter의 ID/anonymous/실패 검사. eAllEight…와 기존 실제 서명 HTTP 회귀 |
| API-SPEC-001, API-COMPAT-001 |8개 DTO·실제 HTTP 표본→OpenAPI 검사, 정규화2필드만 명시 허용한 기존 전체 wire 회귀. 빈 Controller/빈 성공 없음 |
| API-WRITE-001, BE-TX-001/003/004 | AccountMutations/Transactions·bounded database retry·실제 Spring proxy. bootstrap/첫 저장 경합, 같은/다른 명령 충돌, receipt 실패 rollback, 별도 연결 최종 관측 |
| BE-TX-002 | CurrentAuthUserAdapter는 transaction 밖; assets/library MANDATORY. Auth/Storage 외부 효과 rollback을 주장하지 않음; outbox/worker는 후속 기능 |
| BE-QUERY-001, DB-MODEL-001, DB-AUTH-001, DB-INDEX-001 | auth_subject unique/본인 singleton PK·receipt 복합키 조회·profile FK·기본 reading partial unique. 기존 인덱스 사용, 광역 조회/범용 CRUD 없음; 실제 데이터 규모 성능은 후속 |
| DB-SCHEMA-001, DB-MIG-001, DB-DOC-001, SB-DB-001 | V1~V4 그대로, 실제 PostgreSQL 제약/권한 및 migration/schemaCommentTest. 이번 DDL 추가/변경 없음 |
| SB-CONFIG-001, SB-FILE-001 | 실제 프로젝트와 합성 auth fixture 구분. 파일 연결/준비 보호 DB 검증만 수행; Storage 정책/파일 검사·정리는 업로드 묶음에서 검증 |
| BE-DOC-001, QLT-GATE-001 | 제품/테스트 Kotlin 선언 KDoc·PSI 검사2건, 아키텍처3건, 필수 check. 신규 JS 검사기/보조 코드에도 한글 책임 설명 |
| QLT-LOOP-001, QLT-TEST-001/002, QLT-OPS-001, QLT-DONE-001 | 실패 기록·수정·독립 연결 경합·제한 시간·자원 종료·현재 해시/시각. 공통 requestId/MDC/안전 오류/캐시 헤더를 실제 제품 HTTP에서 소비 |
| API-LIST-001 | 이번8개는 단건 조회/명령이므로 페이지/snapshot API 비대상. 기본 목록의 존재 보장만 구현, 목록 API 승인 시 적용 |

FRONT_AGENT는 FE 동작 해석과 유지 기준으로 참조했다. FE 코드를 변경하거나 모바일 접근성·초점·OS 상태·세션 복원을 실행하지 않았으므로 해당 구현 규칙 준수 완료를 새로 주장하지 않는다. RSS/AI/초기 작성자 예시를 제품 기능 근거로 쓰지 않는다.

### 실행 환경·명령·결과

- 작업 위치: 저장소 `BE/`. Corretto21.0.5/JDK21, Wrapper8.14.3, Kotlin2.2.21, Boot3.5.16, 기존 Hibernate6.6.53.Final/Flyway11.7.2/JDBC42.7.11/Testcontainers1.21.4를 유지했다. 도구 설치·버전 교체 없음.
- Docker Desktop4.49.0/Engine28.5.1, 로컬 `unix:///Users/jaegeunsong/.docker/run/docker.sock`을 명령별 DOCKER_HOST로 사용했다. PostgreSQL17.12-bookworm/UTF8, 신규 전용 `kostolany_integration_stage7`, bootstrap fixture 관리자와 foundation_migration/foundation_runtime 분리다.
- DB/JWKS/Auth는 각 실행의127.0.0.1 임시 포트다. 초기 Spring 시험은127.0.0.1:8080이었으며 S7-A05 수정 뒤 마지막 실행은 임시 포트다. 각 실제 값은 해당 실행 XML/stdout에 남는다. DB/JWT 비밀값을 문서·명령 인자에 넣지 않았다. 데이터는 해당 일회성 컨테이너 안의 합성 자료다.
- 이번 실행에는 KOSTOLANY_DB_TEST_APPROVED=true/TESTCONTAINERS_RYUK_DISABLED=true를 사용했고 대상 socket/전용 DB 확인을 대신하는 것으로 쓰지 않았다. 사용자 홈 설정·기존 컨테이너/볼륨을 변경하지 않았다.

주요 명령(각 실행 전 JDK/DOCKER_HOST를 명령 환경으로 설정):

```sh
# 작업 위치 BE, 각 단위에서는 해당 시점의 계정 시험 전체를 실행했다.
./gradlew formatApply integrationTest --tests 'com.kostolany.account.AccountApiIntegrationTest' --console=plain
./gradlew test --tests 'com.kostolany.account.AccountContractTest' koreanDocCheck architectureTest --console=plain
./gradlew formatApply check bootJar --continue --console=plain
./gradlew check bootJar --continue --console=plain
```

최종 필수 결과: test58·koreanDocCheck2·architectureTest3·integrationTest28(기존4+계정24)·migrationTest4·schemaCommentTest1 = **JUnit96개**, 실패/skip0. formatCheck·localEnvironmentGuardTest(정상3/반례12)·check·bootJar도 성공했다. Kotlin plugin의 불필요 오류 검사 SKIPPED/compileJava NO-SOURCE는 DB 시험 skip과 다르며 JUnit skip0에 포함하지 않는다. 기존 `supabaseTest`1개 XML은 **이전 실행**이고 이번96개에 합치지 않는다.

- A5→B10→C12→D15→E20→E23→Reading list 직접 의존 포함24건 순서로 계정 통합 시험을 확장했다.
- 최초 전체 검사는95개 성공이었다. 이후 기본 목록 의존 보완으로 다시 실행했으며 변경 전 성공을 변경 후 증거로 재사용하지 않았다.
- 기본 목록 추가 후 `--tests '...a*'`로 bootstrap6건만 골랐을 때 본문6건은 성공했지만 AfterAll의 **전체8API 표본 요구**가 실패해 task 종료1이었다. 기대조건을 줄이지 않고 계정 전체를 포함한 check로 재실행했다. `library-filter-first.xml`/`library-dependency-test.log` 보존.
- 원문/추적 정적 검사 결과는 기존2026-12-05/06 이력을 덮지 않고 build/reports/account-20261206/static으로 분리한다. 출력 경로만 옮긴 build 전용 wrapper이며 판정·반례는 기존 검사기를 그대로 실행한다. 내부 결과의 date는 원 검사기 정의일이며 이번 실제 실행 시각은 상위 executedAtUTC를 기준으로 한다.

실행 파일·시각·해시는 `build/reports/verification/<task>-inputs.sha256`, `<task>-started-at-utc.txt`; 실패 및 단위 로그는 `build/reports/account-20261206/`에 있다. XML/HTML은 `build/test-results/`, `build/reports/tests/`이고 모두 Git 제외다. 최종 source/DDL hash와 artifact 확인은 아래 최종 증거 절에 기록한다.

### 정적 검사 보완 이력

- 처음 정적 연결 검사에서 아직 갱신하지 않은 ACCOUNT 소스 해시 때문에 실패했다. 변경 내용을 대조한 뒤 해당 해시만 갱신했다.
- 추가로 DATABASE_EXECUTION.md의 해시가 착수 커밋부터 과거 값인 것을 발견했다. 현재 파일이48b70cd와 byte 단위 동일하며 첫 묶음 C/D 실행 링크만 이미 추가된 상태임을 확인했다. 원본 문서/과거 DB 결과를 수정하지 않고 추적 해시만 현재 보관 입력과 일치시켰다.
- bootstrap→Reading list의 원래 상세 계약을 추적 양방향에 추가했기 때문에 과거 스냅샷 검사에도 정확히 해당 edge/요구4개의 허용 변경만 명시했다. 무관한 테이블/열/키/다른 wire 변경은 계속 거절한다.
- 최종 시험 검토에서 Auth 대역의 실제 apikey 전달 검사를 명시했고, 시각 비교는 밀리초0에서 문자열 표기 차이로 흔들리지 않도록 Instant 값끼리 비교했다. 이 변경 후 관련 시험과 gate를 다시 확인한다.
- `contract-final-check.log`는96개 중1개 실패(exit1)였다. ACC-010의 showHighlights:null에 fieldErrors가 비어 있음을 새 직접 대조가 검출했다. 기대 오류를 완화하지 않고 공통 JSON 오류 위치/코드를 보완했으며 `field-error-before-fix.xml`을 보존했다. 마지막 `contract-fixed-check.log`가 해당 보완 후 전체 재실행이다.

### 실제 검증과 미실행의 경계

| 구분 | 판정 |
| --- | --- |
| 실제 제품 HTTP→Spring→PostgreSQL |8개 API의 성공/오류/인증/입력·원자 저장·독립 연결 경합 검증 |
| response 유실 복구 | 성공 응답을 소비하지 않은 뒤 같은 operation 재호출/현재 조회를 시험. 실제 socket 절단·모바일 네트워크 단절은 미실행 |
| 실제 Auth adapter 코드 | 통제된 HTTP 대역의200/401/403/5xx/잘못된 JSON/ID/크기/timeout·anonymous·현재 이메일을 검증. 실제 Supabase 사용자 조회 성공 아님 |
| 실제 Storage/사진 | 합성 ready asset의 연결/유지/제거·owner/purpose/state 거절·준비 이전만 검증. bytes 업로드·URL·기기 사진 복구 없음 |
| 일반 PostgreSQL과 Supabase | 이번 일반PG 합성 auth.users 사용. 기존 로컬Supabase 관리객체/FK 실행은 첫 묶음 이력. 보존 프로젝트 재실행0, 원격 프로젝트 접속0 |
| 신규/기존 migration |000→010→020→030/V1~V4 변경0. 새 migration0. 기존 적용 DB를 초기화/repair/clean하지 않음 |
| FE/medium·기존 자료 | 읽기만 수행. FE 자동시험을 이번 수치에 재사용하지 않으며 기존 FE timeout2건의 원인 해결도 주장하지 않음 |
| 조건부 |CA-P03/MM-P01/MM-U01/NS-U01/NS-U02/NS-U03 유지. CA-F17/MM-F15는 같은 CA-P03; 9행/6사안 그대로 |

### 인계·사용자 준비 시점

1. 다음 기능 후보: 토픽 카탈로그/작가 선택 조회(DIS-004/008)와 Follow 조회(COM-001)·설정/해제(COM-002)의 필요한 공개 계약(COM-003 작가 이메일 선택은 별도) → 온보딩 ACC-005/006의 재개·단계 저장. 연결 순서는 다음 승인에서 구체화하고 이번에는 시작하지 않았다. 기존 기본 목록 보장만으로 목록/관계 기능 전체를 완료 처리하지 않는다.
2. 실제 Auth 연결 전: 대상 개발 Supabase 프로젝트의 issuer/audience/JWKS·현재 signing key 종류(RS256/ES256)·publishable key·사용할 로그인 provider/이메일 설정·테스트 사용자 준비. 값을 채팅/문서에 붙이지 말고 승인된 환경 주입 경로 사용. legacy HS256/anon JWT만 있으면 키 호환성 범위를 먼저 확인한다.
3. 실제 DB 배포 전: 신규/기존 DB 구분, migration/runtime 역할, 버전/UTF8, direct 또는 검증한 pooler/TLS/CA/연결 예산과 업무 Data API 노출 확인. 이번 로컬 비TLS 성공을 배포 보안 검증으로 대체하지 않는다.
4. 사진 업로드 묶음 전: Storage bucket·정책·준비/접근/정리 계약, 실제 파일 검증·서명 URL·기기 복구 시험. 현재 프로필 사진 참조 시험만으로 이 부분을 완료하지 않는다.
5. FE 연결 시: 실제 OTP/OAuth·세션 복원/로그아웃·계정 전환·취소 후 늦은 응답·화면 초점/기기 테스트를 별도 수행한다. 원격 삭제/로그아웃의 즉시 반영을 JWT 서명 검증만으로 보장하지 않는다.

추가 자료 없이 이번 로컬8API 범위는 진행 가능했다. 이미 정한 기능을 다시 제품 선택으로 돌리지 않았다. 새 상품/보존/통계 정책은 만들지 않았고 조건부 기능을 활성화하지 않았다.


### 최종 실행 증거와 자원 종료

- 최종 명령은 `formatApply check bootJar --continue --console=plain`, 작업 위치BE, 종료0. 이번 최종 task 시작 범위는2026-12-06 15:14:07~15:14:59 UTC(한국2026-12-07 00:14:07~00:14:59)이며1분8초에 전체 성공했다. 당시 파일들과 현재 파일을 다시 해시 대조해 불일치0이었다.
- 최종 JUnit96/96·실패/오류/skip0. 실제8개 API의 HTTP 요청·응답 표본262개와 검사기 반례2개가 통과했다. 표본 수는 시험 메서드 개수가 아니다.
- 최종 입력 manifest SHA-256: `dd6423e41e90e6d1d375273f51da11a01b3a0c28fffab01536999fa2bc273b50` (6개 Test task 동일 입력 집합). 각 파일 목록과 task 시각은 verification 디렉터리, 집계는 `build/reports/account-20261206/completion-evidence.json`이다.
- bootJar SHA-256: `005440fbb0e2989b237cef89f40133285da65514da5925e6b95614b13c4b0adf`. 제품 account Controller3개 포함, 테스트 Controller/fixture/시험 클래스 미포함을 확인했다.
- 최종 계정 시험: Spring `127.0.0.1:54461`, Auth/JWKS `127.0.0.1:54450`, PostgreSQL `127.0.0.1:55061/kostolany_integration_stage7`. 다른 시험의 임시 포트는 각각 XML에 기록된다. 모두 해당 시험 수명만 사용하며 마지막 Docker ps의 실행 컨테이너는0이었다.
- 보존 볼륨은 `supabase_db_kostolany-stage7`, `supabase_storage_kostolany-stage7` 2개 그대로다. 이 프로젝트는 시작/초기화/삭제하지 않았다. Docker Desktop과 기존 Gradle daemon은 그대로 두었다. 종료/정리한 것은 이번 시험의 HTTP 서버·worker·일회 컨테이너뿐이다.
- 정적 재검토: DDL10,340 assertions/반례10, OpenAPI12,263 assertions/예시279/부정256/검토64, 기존 추적69문서·링크/앵커10,494·원문63/근거15해시, 서비스5회귀1,344 assertions, 조건부140 assertions/반례8, 서비스6회귀5,064 assertions/반례17 통과. 이는 문서 검사이며 위 실제HTTP/DB96시험과 다른 집계다.
- 별도 진행/결과 문서 링크·앵커1,018개도 기존 파서로 확인했다. 보조 일회 링크 확인의 첫 명령은 Markdown `<경로>`를 처리하지 못해 종료1이었고, 기존 프로젝트 검사기의 파서를 재사용해 오류0으로 확인했다. 문서 링크 자체를 바꿔 실패를 숨기지 않았다.
- FE/Web/medium·원본DDL·과거 결과 JSON의 착수 해시1,170개를 대조해 변경0이었다. Git HEAD는 착수값 그대로, commit/push0이다. 신규/수정 파일은 BE 소스·시험·규칙 상태/진행 문서·통합 계약/검사 자료로 한정한다.

마지막 공통 오류 보완 후 한글 주석·아키텍처·전체 HTTP/DB 검사를 다시 확인했다. 현재 확인 범위에서 추가 차단 결함은 발견하지 않았으며 실제 공급자·FE·기기 미실행을 해소한 것으로 판정하지 않는다. 이번8개 범위를 마치고 다음 업무 묶음은 시작하지 않는다.


<a id="account-post-commit-review-20261207"></a>

## 커밋 후 추가 재검토 — 2026-12-07

사용자의 이번 요청에 따라 기존45개 파일의 구현·계약·문서를 `a2b5d7c16dbe3eb5d496aba3e8e213d0b72cf31e` (`feat: implement account bootstrap profile and preferences APIs`)로 먼저 커밋했다. 커밋 전 최종96개 실행의 입력과 현재 파일이 같은지 확인했으며 직후 작업 트리는 깨끗했다. 아래는 커밋된 결과를 대상으로 한 추가 검토이며 기존 검토를 전수 실제 공급자 검증으로 확대하지 않는다.

- 검토 범위:8개 Controller/DTO, Auth 현재 사용자 adapter, ProfileText와 FE profileValidation/pronouns·기본 설정 기준, transaction/receipt·assets/library의 공개 application·SQL, 공통 JSON 오류, 실제 HTTP 시험/정적 검사 범위와 기존 결과 기록. ACCOUNT·파일 준비/수명·통합 제약을 양방향으로 대조했다. 별도 원본 화면 전수 열람이나 전체80요구 재검토는 아니다.
- 규칙: QLT-LOOP/TEST/GATE, BE-ARCH/KT/TX/DOC, API-SEC/WRITE, DB-AUTH/MIG 및 Supabase 경계의 기존 적용을 확인했다. 다른 모듈 저장소 직접 호출·GET 생성·원문 receipt 저장·실패 transaction에서 계속 조회·가변 사진 검증으로 성공 replay 차단·소유권 주입·외부 HTTP 중 DB 잠금의 새 위반을 찾지 못했다.
- 추가 경계 검증1: 기존 Auth 시험에 없던 Content-Type 불일치와302를 실제 통제 HTTP 대역으로 시험했다. JSON body여도 text/html/application/problem+json이면503, redirect 목적지 호출0·사용자 생성0, 정상 응답 복구 뒤 같은 신원 bootstrap 성공을 확인하는 시험이다.
- 추가 경계 검증2: 읽기/표시 각각 마지막 허용 버전까지 정상 저장→새 명령 VERSION_EXHAUSTED→동일 성공 명령 replay→현재 조회/receipt 불변을 시험한다. 기존 읽기 상한 거절 시험을 대체하지 않고 마지막 성공·상한에서의 replay·표시 경계를 보완한다.
- 변경은 AccountApiIntegrationTest의2개 시험과 로컬 공급자 대역, 본 기록/실행 계획 인계다. 제품 코드·8개 API 계약·통합 DDL·FE/medium은 이 재검토에서 바꾸지 않았다. 새 제품 결함을 만들어 기록하거나 조건부를 닫지 않았다.
- 실행 환경은 기존 Corretto21.0.5/Wrapper8.14.3·Docker28.5.1·postgres17.12-bookworm, 실제 로컬 Unix socket·loopback 임시 포트·전용 합성 데이터다. 보존 Supabase 프로젝트/볼륨을 시작하거나 초기화하지 않았다. 이전 XML·입력 manifest는 `BE/build/reports/account-recheck-20261207/prior-*`로 보존하고 이번 로그는 같은 디렉터리 check.log에 분리한다.

이번 실행 집계·해시·자원 종료 확인은 아래에 기록한다. 실제 Supabase Auth/Storage·FE/기기·socket 단절은 계속 미검증이며 조건부9행/6사안과 다음 온보딩/카탈로그/Follow 후보는 유지한다. 커밋 후 검토를 이유로 다음 기능은 시작하지 않는다.


### 이번 추가 검토의 최종 결과

- 명령: BE에서 기존 명령별 JAVA_HOME/DOCKER_HOST와 승인 플래그를 사용한 `./gradlew formatApply check bootJar --continue --console=plain`. 종료0,1분31초. 이번 task 시작 범위2026-12-06 15:23:42~15:24:59 UTC(한국2026-12-07 00:23:42~00:24:59).
- **JUnit98/98**, 실패/오류/skip0: test58·주석2·아키텍처3·integration30(기존 기반4+계정26)·migration4·schemaComment1. formatCheck 및 로컬 환경 guard도 성공. 추가 두 시험은 첫 실행에 통과했고 이번 실행의 실패/통과할 때까지 반복은 없었다.
- 8개 API의 실제 합성 HTTP 표본277개와 검사기 반례2개 통과. 입력 manifest SHA-256은 `32a40031367c471c48fea844e6aadc2d3bc556ac0e71d0baf4a1be38bfb050b8`이고6개 Test task 동일 입력/현재 파일 일치를 확인했다. 집계·task 시각·포트는 `BE/build/reports/account-recheck-20261207/result.json`이다.
- 제품 소스가 불변이므로 bootJar는 UP-TO-DATE였다. SHA-256 `005440fbb0e2989b237cef89f40133285da65514da5925e6b95614b13c4b0adf`로 최초 구현 결과와 동일함을 확인했다. 이번 제품 재빌드라고 표현하지 않는다. 변경 없는 전체 설계 검사도 불필요하게 반복하지 않았으며 기존 입력 해시와 현재 계약의 동일성을 확인했다.
- 이번 계정 시험의 실제 주소는 Spring127.0.0.1:54992, Auth/JWKS127.0.0.1:54981, PG127.0.0.1:55000/kostolany_integration_stage7이었다. 종료 후 실행 컨테이너0, 보존 Supabase 볼륨2개 그대로이며 원격 DB/공급자/FE/기기 실행0이다.
- 커밋된8개 API의 승인 범위 판정은 유지한다. **검토 범위에서 새 제품 결함은 발견하지 않았다.** 부족했던 직접 경계 검증2건을 보강했으며 전체 계약 확정·실제 Supabase/기기 완료로 확대하지 않는다. 기존 조건부9행/6사안·후속 범위는 바꾸지 않는다.
