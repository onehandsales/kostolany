# 서비스7 글 숨김·Undo·작업 수명 구현 기록

**후속 읽기 구현 — 2026-12-09:** [여섯 번째 묶음 CNT-001/002·DIS-013](BACKEND_READING_RESULT.md#reading-rereview-20261209)에서 실제 본문/설명/관련 글과 숨김·Undo·scope 종료의 직접 읽기/추천 차이를 연결했다. 전체check214개·제품 API23개. 아래 다섯 번째 묶음175개와 S7-H08은 당시 근거로 보존한다. 목록 Remove/Restore·방치 scope worker·실제 Auth/FE/기기·조건부9행/6사안은 후속이다.

**후속 로컬 커밋 승인 — 2026-12-09:** 사용자 요청으로 LIB-023·COM-007 구현과 S7-H08 추가 검토를 포함한39파일을 로컬 커밋한다. 검증 입력 SHA·jar 일치·변경 범위를 다시 확인했으며 아래 커밋 제외 문구는 각 실행 당시 이력이다. push·배포·여섯 번째 묶음 구현은 수행하지 않는다.

**최신 추가 재검토 — 2026-12-09:** [S7-H08 재검토](#hidden-story-rereview-20261209)에서 같은 세션의 서로 다른 scope Undo·실제 편성된 신원 추천 보존 시험2개를 보강했다. 제품 코드·DDL/OpenAPI 불변, 전체check175개 성공(실패/오류/skip0). 아래173개는 최초 구현의 실행 이력이며 실제 Supabase·FE/기기·방치 scope 정리 잔여는 그대로다.

<a id="hidden-story-rereview-20261209"></a>

## 추가 재검토 — 2026-12-09

착수 HEAD는 동일한 `5fe5e842e55e8ec6bd30841f583ed6f4d9140ea5`이며 이전 묶음의 미커밋39파일을 보존했다. 이번 변경은 아래 시험 파일과 이 기록·BE/README·EXECUTION_PLAN의4파일에 한정된다. 신규 제품 기능·커밋·push는 없다. 착수 파일1510개의 SHA/상태와 이번 실행 근거는 `BE/build/reports/hidden-story-rereview-20261209`에 둔다.

**직접 검토:** ScopeController/Commands/Access/Repository·AccountScopeAccess, HiddenStoryController/Commands/Storage, StoryReferences/Repository, 기존 ModerationQueries·Relationships·PreferenceReceipts·DB 오류 처리·JWT/엄격한 JSON 경계를 원본 LIB-023/COM-007·공통 DTO·물리 DDL과 다시 대조했다. actor/session 소유권과 terminal 상태의 분리, 잠금 후 receipt 재확인, CAS/상한·새 명령/과거 replay·current 공개, removal 원문 정리와 실패 rollback, 실제 잠금 대기 시험 및 최종 상태 assertion을 검토했다. FE의 createRecommendationStore·createUserListStore와 Removing a story 보관 분석도 직접 대조했다. 이번에는 추가 PNG 열람이나 실제 기기 실행을 하지 않았으며 앞선2개 PNG 열람을 이번 새 실행으로 세지 않는다. 기존 규칙의 BE-ARCH/SEC/TX/DOC·QLT-GATE/WORK/DONE·DB-MIG 경계는 유지한다.

**S7-H08 — 검증의 빈틈2건:** 새 제품 오류는 발견하지 않았으나 기존 시험만으로 다음 두 경계를 충분히 입증할 수 없었다.

1. `fUndoRequiresTheCurrentHideScope`: 같은 actor/session에 활성 scope2개를 만들고, 정확한 hideOperationId·최신 expectedVersion이어도 다른 scope의 Undo는409 UNDO_INVALIDATED인지 확인한다. 거절 시 원본/receipt 불변, 다른 scope의 새 hide, 옛 scope 종료 뒤 current가 새 hide를 유지하는 replay, 정확한 새 scope의 Undo까지 실제 HTTP/PG로 검증했다. 세션이 같다는 이유로 scope를 대체하는 구현을 잡는 시험이다.
2. `fHiddenStoryPreservesPopulatedIdentityRecommendations`: 기존 `cReadPageAndOtherDataPreservation`의 DIS-008 확인은 빈 배치였으므로 작가/Publication 추천이 유지됨을 증명하지 못한다. 실제 Story 작성자와 연결된 Publication을 explore/onboarding/refine에 합성 배치하고 hide→Undo→재hide→scope 종료 전후의 비어 있지 않은 추천 items/total/snapshot 전체를 비교했다. 시험이 만든 배치는 finally에서만 정리하며 제품 카탈로그 입력 경로를 추가하지 않았다.

두 시험은 기존23개와 함께 통과했다. 제품 소스·통합 DDL/OpenAPI·검사기·기대 계약은 변경하지 않았다. 별도 최종 검토 패스에서 시험의 positive 자료·정확한 거절 원인·원본 보존·정리 범위와 인접 계약을 다시 읽었고 추가 미해결 문제는 발견하지 못했다. 동일 에이전트의 재검토이며 제3자 리뷰나 운영 무결함 보장은 아니다. EXECUTION_PLAN의 서비스10단계 anchor에서12월6일 ‘최신’ 문구를 이력으로 구분하고12월9일 현재 상태를 연결했다.

**이번 실행:** 저장소 루트에서 기존 Corretto21.0.5 `JAVA_HOME`, `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 명시했다. Docker28.5.1·고정 PG17.12-bookworm/UTF8·loopback 전용 DB·migration/runtime 역할 분리를 그대로 사용했다. 짧은 이미지 이름의 첫 inspect는 No such image를 반환했으나 image ls와 ID/정규 이미지 경로 조회에서 기존 SHA `1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`를 확인했다. 원인은 확정하지 않았으며 설치·pull·환경 수리 없이 기존 이미지로 실제 시험을 완료했다.

| 명령·근거 | 결과 |
| --- | --- |
| `BE/gradlew -p BE formatCheck koreanDocCheck architectureTest integrationTest --tests 'com.kostolany.hiddenstory.HiddenStoryApiIntegrationTest' --console=plain` | 종료0·27초, 새 기능25 + KDoc2 + architecture3 통과. targeted.log·targeted-summary.json 보존 |
| `BE/gradlew -p BE check bootJar --console=plain` | 종료0·1분19초, 최종 UTC03:50:41/KST12:50:41. full-check.log |
| test / integrationTest / migrationTest / schemaCommentTest | 이번 전체 명령에서61 / 104 / 4 / 1 실제 실행·모두 통과 |
| koreanDocCheck / architectureTest | 바로 앞 동일 입력의2 / 3 성공을 전체check에서 UP-TO-DATE로 재사용. 전체 명령에서 재실행했다고 쓰지 않음 |
| 합계 | 175개·실패0·오류0·JUnit skip0. 이전173개와 구분 |
| formatCheck / localEnvironmentGuardTest | 통과·guard3긍정/12거절과 Python 선언 검사 통과 |
| 실제 HTTP/OpenAPI | 새 기능 fixture의249표본·관측7API, 응답 반례4+입력 반례2 거절. 표본 수를 독립 업무 시나리오 수로 쓰지 않음 |
| bootJar | UP-TO-DATE, SHA `9d53f6172fde94570d156f083297bd38526591ea406c92cf2812ab2d2ed964d9` 유지·현재 main 클래스 전부 일치·시험 클래스 미포함 |

여섯 task의 입력 manifest SHA는 모두 `3eaf0081b6ff1e9e1b296ca3e441df492aa4e12c34da48be786e3d6ed2b07514`다. 최종 파일 대조 불일치0이며 task별 UTC·환경·jar 대조는 final-execution.json에 기록했다. 전체 명령의 숨김 시험은 PG `127.0.0.1:55006/kostolany_integration_stage7`, Spring `127.0.0.1:60836`, Auth/JWKS 대역 `127.0.0.1:60829`였다. fixture_admin/foundation_migration/foundation_runtime·app/app_migrations/합성 auth.users 경계를 유지했다. 종료 후 해당 listener 없음·전용 컨테이너 전부 종료를 확인했다. 보존 Supabase DB/Storage2볼륨과 Docker Desktop은 그대로이며 supabaseTest·실제 프로젝트·FE/기기·실제 socket 단절 시험은 이번 미실행이다. 원본 통합 OpenAPI/추적 정적 도구의 전수 실행은 최초 묶음 이력으로 유지하고 이번 성공으로 재사용하지 않는다. 이번 HTTP 스키마·소스 동등성·migration/주석 검사는 위 새 실행이다.

**진행 판정과 다음 순서:** 서비스1~2 문서 검토 완료,3~4 문서 작성/대조 완료이나 STATS2조건부,5 상세135/135·계약126/135·조건부9행/6사안 유지,6 전체 설계 검토 후 조건부 인계 완료다. 서비스7은 공통 기반과 계정8·카탈로그/Follow/온보딩6·개인 관계4·숨김/scope2의 제품 API20/115까지 승인된 백엔드 격리 검증을 마쳤다. 이는 기능 개수 비율이지 전체 개발 진척률이 아니다. 서비스8 전체 통합,9 출시/배포/심사,10 운영은 미착수다.

다음 후보는 콘텐츠 읽기·본문 버전·카드 조회 기반이다. 기존 CNT-001/002 등 대상의 공개/Unlisted·Block·본문 유형·선택 앵커·사진 metadata/FriendLink 같은 직접 의존을 먼저 묶음 범위로 구체화해야 하며 이번에는 구현하지 않았다. 이후 목록 조회/저장·Remove/Restore에서 이번 scope를 소비한다. 실제 환경 연결 전 필요한 카탈로그 원본/안정적 ID·개발용 Auth/DB/Storage 설정과 FE adapter·기기 수용 조건은 아래 후속 절을 유지한다. 이번 재검토에 사용자가 새 계정/환경을 준비할 필요는 없었다. 조건부9행/6사안과 방치 scope worker·실제 연동 잔여는 해소로 올리지 않는다.

2026-12-09 KST · 착수 HEAD `5fe5e842e55e8ec6bd30841f583ed6f4d9140ea5` · 최초 tracked/untracked 변경 없음. 착수 UTC `2026-12-09T02:55:18.883154Z`, tracked1496개 SHA는 `BE/build/reports/hidden-story-20261209/baseline.json`에 보존했다. 현재 보고는 이번 승인 범위이며 커밋·push·FE/medium·실제 프로젝트 변경은 하지 않는다.

**진행:** A 공개 신원/Story 계약 → B LIB-023 → C COM-007 → D 관리 조회·경합 → E 전체 검사·별도 재검토. **승인 범위 구현·별도 재검토 완료. 전체 check173개 성공·실패/오류/skip0**이며 새2개 제품 API의23개 시험을 포함한다. 최종 실행은 아래 종료 판정을 따른다. 과거150개 통과를 이번 결과로 재사용하지 않는다.

## 직접 근거·양방향 추적

| 요구·경계 | FE/보관 자료 | API·DTO·원본 | 제품·시험 |
| --- | --- | --- | --- |
| REQ-DISC-001/005 | recommendations/types·createRecommendationStore·시험·mock source, RecommendationProvider의 내부 ShowLessDialog; HomeFeedScreen, ReferenceArticleView 더보기·articleModeration | COM-007; HiddenStoryRequest → ModerationResult/Current; DB-COM-04 `app.hidden_story`, SYS-01 `app.command_receipt` | HiddenStoryController/Commands/Storage, HiddenStoryApiIntegrationTest b·d·e |
| REQ-LIST-004의 수명 부분, REQ-DISC-005, NFR-002/003 | bookmarks/createUserListStore scope/Undo·시험, RecommendationProvider 계정 revision/readScope | LIB-023; ScopeRequest → ScopeResult/ScopeSnapshot; LIB-09 `app.library_undo_scope`, LIB-04 `app.list_item_removal`, SYS-01 | ScopeController/Commands/Access/Repository, a6개·dEndFirst·eCrossActor |
| 기존 개인 설정 조회·필터 | RefineRecommendationsScreen·createModerationStore·articleModeration, 기존 네 번째 묶음 | COM-004 ModerationPage/ModerationEntry, AppUser·Story·현재 revision·Block | 기존 ModerationQueries/Storage 재사용; cReadPage·ePageRead·기존 관계 회귀 |
| 신원·트랜잭션 | 기존 bootstrap/Auth 규칙과 계정 공개 계약 | JWT sub/session_id → AppUser; session은 제품 응답/receipt 원문에 없음 | AccountScopeAccess·ScopeActorAccess·VerifiedIdentity, 실제 JWT/HTTP 시험 |

상위 REQUIREMENTS·FUNCTIONAL_SPEC의 DISCOVERY/LIBRARY/SOCIAL/READING/COMMON, DATA_MODEL·API_OUTLINE의 COMMUNITY/LIBRARY/DISCOVERY와 최신 재검토 기록을 이번 원본/명령 경계에서 대조했다. DB_API_FOUNDATION·ACCOUNT·CONTENT_ASSETS의 Story/memberOnly·LIBRARY_COMMUNITY의 CONTRACTS/DATABASE/API_COMMUNITY/API_LIBRARY·통합 DDL/OpenAPI/TRACEABILITY·실행 자료와 서비스6/공통기반/계정/온보딩/관계 인계를 소비한다. 전체80개 설계나200개 화면 전수 재검토가 아니다.

직접 원본 PNG 열람은 다음2개다. Changing display02 `sc_d62e32234117483b85b4c73ed63249cd`의 Show less 메뉴, Removing a story02 `sc_a79a8c62cfd64776ae74f84e0d98b5c3`의 제거 안내·Undo 링크. 해당 ANALYSIS는 행동 결과·Undo 실행·TTL/메모/순서 복구가 미수록임을 명시한다. 실제 동작 기준은 현재 FE와 확정 계약이며 메뉴 표시를 실행 성공으로 쓰지 않는다. player/Home/Refine의 관련 코드·분석은 직접 소비 범위만 대조하고 모든 원본 화면을 확인했다고 하지 않는다. 없는 기능을 최신 Medium 동작으로 확장하지 않았다.

## 구조·기술 선택과 원자성

- 기존 `account → library` bootstrap 의존을 유지한다. library가 필요한 `ScopeActorAccess` 계약만 정의하고 account가 구현한다. 반대 방향으로 AccountAccess를 직접 참조하는 대안은 모듈 순환이므로 채택하지 않았다. 실제 필요한 한 port이며 CRUD 전반을 interface로 나누지 않는다.
- 기존 account에 있던 **기술적 DB 재시도/오류 변환 함수만** `shared/application/DatabaseExecution.kt`로 옮겼다. 동작·최대2회·40P01/40001 대상은 동일하다. 계정/관계 업무 receipt나 정책은 shared로 옮기지 않았다. 기존 소비자 전체 회귀가 필요하다.
- 콘텐츠는 `StoryReferences → StoryReferenceRepository`로 현재 Story/소속 revision/작성자/visibility/memberOnly만 읽는다. 개인 Block 판정은 community가 소유한다. content→community 역의존·본문/Card API·가짜 Member/항상 허용 adapter는 없다. 현재 DDL에 없는 삭제/정지 상태 컬럼을 창작하지 않는다. Unlisted 직접 접근 및 표시용 memberOnly는 새 paywall이 아니다.
- LIB-023: 검증된 actor/session과 scope 최초 결속 → receipt 사전 확인 → actor → scope 행 잠금/소유권 재확인 → receipt 재확인 → terminal/CAS/상한 → 원본·제거 payload·receipt. 같은 상태의 **새** 승인 명령은 version을 증가시키며 최초 createdAt/endedAt은 유지한다. 첫 ended도 version1 표식을 만든다. scope 충돌 삽입은 `ON CONFLICT DO NOTHING` 후404로 종결하여 실패한 거래에서 조회하지 않는다.
- 종료 시 해당 actor/scope의 active removal만 ID 오름차순으로 잠그고 ended로 변경한다. note/previous/next/index를 null로 정리하며 restored/invalidated/이미 ended 표식·다른 scope·목록·Story·숨김은 보존한다. 실패하면 scope/removal/receipt 전부 rollback한다.
- COM-007: 입력·scope 세션 소유권 → receipt 사전 확인 → actor → scope → receipt 재확인 → 새 명령이면 active scope → Story → HiddenStory → CAS/Undo 근거 → 원본/receipt 확정. actor 잠금이 Block과 직렬화한다. scope/Story에는 `FOR NO KEY UPDATE`, 숨김/removal에는 행 잠금을 사용하며 상대 작성자 AppUser는 배타 잠그지 않는다. Story 원본 변경자가 같은 행 잠금을 사용하는 후속 계약을 유지한다.
- 새 hidden=true 명령은 같은 상태여도 새로운 hideOperationId/scopeId를 소유하므로 버전·updatedAt을 갱신한다. 옛 특정 hide의 Undo는 이를 취소하지 못한다. 무조건 토글·active만 비교하는 대안은 현재 Undo 근거를 훼손한다. false는 새 operation과 현재 특정 hide/scope를 요구하며 inactive+두 참조 null을 함께 저장한다.
- 지문은 정렬된 고정 필드의 SHA256으로 actor/명령 종류/대상/세션/scope/expectedVersion/행동/해당 hide ID를 결속한다. 키는 기존 actor·command_kind·operation_id이며 세션 결속의 대체물이 아니다. 원문 JWT·requestId·성공 전문·개인 원문은 저장하지 않는다. 원본과 receipt에는 잠금 뒤 얻은 동일 밀리초 처리 시각을 쓴다.
- replay는 과거 appliedVersion과 현재 원본을 구별한다. 같은 세션에서 종료된 scope의 과거 성공은200 확인되지만 다른 세션은404다. Block 등 현재 접근 변경 시 COM-007 current는 unavailable이며 새 쓰기를 재적용하지 않는다. 성공 확인에서도 개인 필터 장애는503이다. Hidden/Mute 자체는 직접 읽기 금지가 아니다.
- 외부 HTTP·Auth 관리표 쓰기·Storage 효과는 이번 transaction에 없다. 기존 원본 DDL 000→010→020→030/Flyway V1~V4, OpenAPI 응답·입력 형식은 불변이며 새 migration도 없다.

## 적용 규칙과 검증

| 규칙 | 실제 위치·근거 | 후속·비대상 |
| --- | --- | --- |
| ENG-RULE-001/002, ENG-DESIGN-001, QLT-WORK/LOOP-001 | 착수 SHA·직접 자료·기술 선택·이 기록의 발견/실행 | 옛 RSS/AI 예시는 신규 기능 근거로 쓰지 않음 |
| BE-ARCH-001/002, BE-QUERY-001 | library/account 단방향 port, content 공개 query, community 자기 저장소; bytecode architectureTest | Entity/SDK 응답·모듈 내부 직접 접근 없음. 전체 콘텐츠 접근 엔진은 비대상 |
| BE-SEC-001, API-SEC-001, DB-AUTH-001 | VerifiedIdentity·두 AppEndpointPolicy·scope actor/session 검증, aIdentity/bSession/eCrossActor | 실제 Auth 세션 폐기 즉시 확인·기기 로그인은 후속 |
| API-SPEC/LIST/WRITE/COMPAT-001 | 두 DTO·current union·COM-004 기존 snapshot, 실제 HTTP/OpenAPI 검사와 반례 | FE 집합 version/readScope 변환은 후속 |
| BE-TX-001~004 | 두 Commands proxy, 공개 MANDATORY 계약, 실제 rollback·Lock 대기·독립 관측 | 외부 효과/방치 scope worker 없음 |
| BE-KT-001~003, BE-DOC-001, QLT-GATE-001 | 고정 빌드·모든 신규 선언 KDoc·format/PSI·아키텍처 반례·전체 gate | 주석 의미·업무 권한은 별도 코드 검토 |
| DB-MODEL/SCHEMA/DOC/MIG-001, SB-CONFIG/DB/AUTH-001 | 기존 migration/권한/제약/한글 주석 회귀, auth 관리 객체는 시험 fixture만 | 배포 TLS·pooler·실제 설정·보존 Supabase 재실행 없음 |
| QLT-TEST-001/002, QLT-DONE/OPS-001 | 실제 제품 HTTP/PG·합성 자료·세션/JWKS·worker 종료·입력 SHA/시각 | 실제 socket 단절·운영 부하·FE 늦은 응답은 미검증 |

## 발견·수정·별도 검토

| ID | 근거·문제 | 수정·검증 |
| --- | --- | --- |
| S7-H01 | account가 이미 library를 소비하므로 scope에서 반대 의존하면 순환 | library 소유 최소 신원 port와 shared 기술적 DB 오류 함수; architectureTest 반례 포함 통과 |
| S7-H02 | 초안의 scope 소유권 확인 뒤 별도 재조회 사이 다른 actor가 같은 ID를 만들 수 있음 | 잠근 동일 행에서 소유권 확인, 삽입 충돌 무변경404; eCrossActorScopeCollision 실제 두 연결 대기 검증 |
| S7-H03 | 새 시험의 인증 오류명을 AUTH_INVALID 대신 다른 코드로 기대; bytea 객체 비교/중복 alias 교정 미완료; 페이지 오류명을 다른 코드로 기대 | 제품 계약은 유지. 실제 공통 코드 대조·명시 hex 투영·COLLECTION_CHANGED로 시험 수정. 각 실패와 재실행은 아래 이력 |
| S7-H04 | 종료의 다중 removal 행 잠금 순서가 초안에서 명시되지 않음 | active ID 정렬 잠금 후 bulk 정리; 종료 rollback·다른 수명/최소 표식 보존 재실행 |
| S7-H05 | 최소 초기 시험만으로 종료 선행·Block 선행·Story 접근 변경·페이지 경합을 주장할 수 없음 | 시험 전용 trigger/advisory 및 pg_stat_activity Lock 대기로 순서 고정; d/e 시험 추가, finally 정리 |
| S7-H07 | 전체 회귀의 계정 fixture가 library를 스캔하면서도 경로가 기존8개뿐이라고 기대 | 계정8개+직접 의존 scope1개를 정확히 검사하고 전체 구성에서는 승인20개 경로의 exact set 검사 추가. 제품 응답·권한을 완화하지 않음 |
| S7-H06 | 기존 추적표 COM-003~006 실행 상태가 네 번째 묶음 결과와 달리 미검증으로 남음 | 당시 실행 근거 링크로 상태 정정하고 이번 회귀와 구별. 새 LIB-023/COM-007만 추가 구현으로 집계 |

별도 검토는 동일 에이전트가 최종 코드·원본 계약·인접 소비를 다시 대조한 패스이며 제3자 리뷰가 아니다. `hidden-review`에서 새23개 모두 성공했다. 해당 범위에서 추가 미해결 제품 오류를 확인하지 못했으나 공급자/기기/운영의 무결함 보장은 아니다.

## 환경·실행 이력

기존 macOS arm64·Corretto21.0.5·Wrapper8.14.3·Kotlin2.2.21·Boot3.5.16, Docker28.5.1 및 확인된 `unix:///Users/jaegeunsong/.docker/run/docker.sock`. 고정 `postgres:17.12-bookworm`, UTF8, Testcontainers 전용 `kostolany_integration_stage7` DB. 관리/bootstrap `fixture_admin`, migration `foundation_migration`, runtime `foundation_runtime`를 사용한다. history는 `app_migrations`, 앱 원본은 `app`, 합성 관리 fixture는 `auth.users(id)`이며 실제 Auth 관리 객체·trigger·세션은 대체 검증하지 않는다. PG/Spring/Auth/JWKS는127.0.0.1 임시 포트이며 실 bind/동적 포트를 시험에서 확인한다.

Docker는 이미 실행 중이었고 추가 설치·전역 설정 변경 없이 사용했다. PostgreSQL 이미지 ID `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`. 보존 `supabase_db_kostolany-stage7`·`supabase_storage_kostolany-stage7` 및 BE/build/supabase-stage7는 건드리지 않았다. 신규 프로젝트용 supabaseTest는 이번에 실행하지 않는다.

기본 명령은 `BE/`에서 위 JDK의 JAVA_HOME과 확인된 DOCKER_HOST, `KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true`를 명시한다. 실제 세부 명령·시각·종료 코드는 아래 최종 근거에 정리한다. 정상 산출물은 `BE/build/reports/hidden-story-20261209`, `build/test-results`, `build/reports/verification`이며 Git에서 제외된다.

| 실행 로그 | 범위 | 실제 결과 |
| --- | --- | --- |
| scope-first | formatApply·새 scope5개 | 4성공/1실패: 시험 AUTH_INVALID 기대값 오기; 초기 보조 JS 생성 명령의 작업경로 오기도 바로잡음 |
| scope-second | payload 원자성 추가6개 | 5성공/1실패: bytea 배열 객체 동일성 비교 오류 |
| scope-third | 동일6개 | 5성공/1실패: 중복 열 alias가 원래 bytea를 대체하지 못함. 임의 반복이 아닌 교정 실패 이력 |
| scope-fourth | 명시 hex 컬럼으로 비교6개 | 6성공·실패/오류/skip0, B 마무리 |
| hidden-first | 숨김·조회 추가13개 | 12성공/1실패: 페이지 오류명 기대값 오기. 뒤 architecture/KDoc은 이 실행에서 미실행 |
| hidden-second | 종료/Block 순서 등18개 + architecture/KDoc | 18+3+2성공·실패/오류/skip0, 로컬 guard 반례 별도 통과 |
| hidden-review | 추가 검토23개 | 23성공·실패/오류/skip0. 전체 기존150개 재실행과 구분 |

## 후속 FE·Auth·목록 소비와 종료 조건

- FE adapter는 AppUser/Auth sub/session_id/scopeId/operationId를 분리한다. 기존 문자열 operation과 `:undo`, 집합 version/readScope를 그대로 서버에 보내지 않는다. 서버 UUID 명령·글별 version·hideOperationId를 보존하고, 불명 결과는 같은 operation/입력으로 확인한다. scope 시작 성공 뒤 새 숨김을 보내며 종료 전달 실패/프로세스 중단은 별도 복구 상태다. 상세 뒤로가기 자체는 scope 종료가 아니다.
- 같은 session 토큰 갱신은 같은 수명으로 사용하지만 새 로그인은 새 scope다. A→B→새A에서 이전 요청을 새 bearer로 재포장하지 않는다. COM-004는 새 세션에서도 개인 숨김을 보여 주지만 반환된 옛 scopeId는 Undo 권한이 아니다. 실제 늦은 UI 응답·닫기/초점/OS 수명은 FE 연결 때 검증한다.
- 방치 scope 정리는 ACCOUNT의 Auth 세션 확인 adapter 후속이다. auth.sessions 행 존재만으로 활성/만료 전부를 보장하지 않으며 실제 최대 수명/비활동 설정·최소 읽기 권한을 확인해야 한다. 최종 폐기를 확인한 경우에만 종료로 연결하고 조회 장애는 보류/제한 재시도한다. 이번에는 관리표 조회/수정·운영 worker·시간 TTL을 추가하지 않았다.
- Remove/Restore 후속은 scope 잠금과 같은 transaction에서 removal을 생성/소비하고, incarnation·목록 version·현재 접근·메모/순서·정렬 복구·재제거·scope 종료와 경합을 검증해야 한다. 이번 합성 payload 정리는 Remove/Restore 구현 완료가 아니다.
- 홈/토픽 글/관련 글은 현재 공개 접근 및 Block과 추천용 Mute/Hidden을 구별해 소비해야 한다. Undo 성공 후에도 남은 필터/현재 편성 때문에 노출되지 않을 수 있다. DIS-008의 writer/publication/topic 추천을 숨긴 Story 때문에 자동 제외하지 않는다. 실제 피드·본문 API/FE 카드 제거·복원은 미구현/미검증이다.
- 다음 후보는 **콘텐츠 공개 읽기·카드/카탈로그 조회의 최소 묶음**이다. 현재 StoryReferences를 재사용하고 공개/Unlisted·현재 revision·작성자·개인 접근·보관 표시/실제 값·원본 ID 매핑의 수용 기준을 먼저 확정 범위에서 연결한다. 이후 목록 조회/저장·Remove/Restore로 scope를 소비한다. 다음 묶음은 이번에 시작하지 않는다.
- 사용자는 현 격리 검증에 추가 계정을 준비할 필요가 없다. 실제 연결 직전에 개발용 Supabase 환경의 issuer/audience/JWKS/session 정책·허용 redirect·DB runtime/migration 권한/연결·TLS/Data API 노출 증거, 안정적 Story/작가/카탈로그 매핑 자료를 준비한다. 비밀값은 문서/채팅/소스 대신 승인된 환경 비밀 경로에 주입한다. FE 검증 때 iOS/Android 계정 전환·재로그인/종료 전달·기기 세션 복원 환경을 준비한다.

조건부9행·6사안 CA-P03(CA-F17/MM-F15 같은 사안), MM-P01, MM-U01, NS-U01, NS-U02, NS-U03 유지. 명시 scope 종료와 removal 원문 정리는 전체 보존/폐기/복구 정책의 확정이 아니다. 서비스5 계약 전체 확정·서비스7 전체 구현·서비스8 통합 완료로 확대하지 않는다.

## 공식 기술 근거

2026-12-09 확인. [PostgreSQL17 행 잠금](https://www.postgresql.org/docs/17/explicit-locking.html)은 FK 참조와 함께 쓰는 NO KEY UPDATE 및 거래 종료까지의 잠금 근거다. [Spring6.2.19 Transactional](https://docs.spring.io/spring-framework/docs/6.2.19/javadoc-api/org/springframework/transaction/annotation/Transactional.html)은 REQUIRED·동일 thread transaction·checked rollback 구분의 근거다. 최신 reference7.1 설명을 프로젝트 버전으로 쓰지 않았고 버전 지정 reference URL 접근 실패 뒤6.2 API 자료로 확인했다. [Supabase sessions](https://supabase.com/docs/guides/auth/sessions)는 session_id와 갱신/폐기·설정 경계의 근거이며 실제 프로젝트 설정 확인은 아니다. Medium 공식 동작으로 로컬 기준을 변경하지 않았다.

<a id="hidden-story-final-review"></a>

## 최종 실행·종료 판정 — 2026-12-09

| 단위 | 이번 완료 | 남은 경계 |
| --- | --- | --- |
| A 신원·Story | AccountScopeAccess·library 소유 port·content 공개 참조·현재 Block 판정 | 실제 Auth 현재 세션/폐기 조회·본문/전체 카드 없음 |
| B LIB-023 | 시작·terminal 종료·같은 세션 replay·active removal payload 정리·동시성/rollback | 방치 scope worker·실제 로그아웃 전달 없음 |
| C COM-007 | 제품 hide/Undo·특정 명령/CAS·원본/receipt·과거 replay/current union | 실제 FE 카드 제거·Storage·유사 글 자동 숨김 없음 |
| D 기존 연결 | COM-004 일반/명시 조회·페이지/종료·현재 필터·기존18개 API 회귀 | 홈/토픽/관련 글·목록 Remove/Restore는 후속 |
| E 전체 검사 | 모든 필수 gate·bootJar 내용·입력 해시·정적 추적·별도 검토 | 공급자/기기/운영 환경 무결함 보증이 아님 |

제품 진입점은 [ScopeController](../BE/src/main/kotlin/com/kostolany/server/library/api/ScopeController.kt)와 [HiddenStoryController](../BE/src/main/kotlin/com/kostolany/server/community/api/HiddenStoryController.kt), 공개 콘텐츠 경계는 [StoryReferences](../BE/src/main/kotlin/com/kostolany/server/content/application/StoryReferences.kt)다. 실제 시험은 [HiddenStoryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/hiddenstory/HiddenStoryApiIntegrationTest.kt), HTTP 대조/6반례는 [검사기](../BE/validation/hidden-story-contract.cjs)다. 테스트 클래스·시험 전용 endpoint는 bootJar에 없고 현재 제품 main 클래스의 바이트와 jar 내용이 전부 일치한다.

**최종 명령:** 저장소 루트에서 기존 JAVA_HOME/DOCKER_HOST와 승인 플래그를 명시해 `BE/gradlew -p BE formatApply formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --console=plain` 실행, 종료0. `full-final.log`는 UTC03:22:19.961698 최종 기록(12:22:19 KST), 1분32초. 여섯 Test task는 모두 이번에 실제 실행했다. Kotlin plugin의 오류가 없을 때만 실행되는 내부 검사 SKIPPED 및 compileJava NO-SOURCE는 JUnit skip과 구별한다.

| 필수 검사 | 이번 결과 | Test task 시작 UTC |
| --- | --- | --- |
| formatCheck | 통과 | full-final 로그 |
| test | 61/61 | 03:20:58.642524 |
| koreanDocCheck | 2/2, localEnvironmentGuard 별도3긍정/12거절·Python 선언 검사 | 03:21:09.792559 |
| architectureTest | 3/3, 실제 컴파일 반례 포함 | 03:21:11.939742 |
| integrationTest | 102/102, 새23 포함 | 03:21:15.325639 |
| migrationTest | 4/4, 신규 설치/재실행/실패·복구/checksum/기존 데이터 거절 | 03:22:05.601620 |
| schemaCommentTest | 1/1, 실제 전체 주석/거절 반례 | 03:22:15.650741 |
| check | 성공, 총173·실패/오류/skip0 | 위 task 집계 |
| bootJar | 첫 full-check에서 새 생성, 최종은 UP-TO-DATE·같은 해시/현재 main 클래스 일치 | 재생성으로 기록하지 않음 |
| supabaseTest | 이번 미실행 | 보존 볼륨이 적용된 신규 설치 환경이 아니므로 초기화하지 않음 |

여섯 task의 입력 manifest SHA256은 모두 `f7ca2d49f8d438d327cd2b52c33f033aeaf660abf06570364b78faf03f305c72`이며 종료 후 각 대상 파일과 다시 대조해 불일치0이다. bootJar SHA256은 `9d53f6172fde94570d156f083297bd38526591ea406c92cf2812ab2d2ed964d9`. jar의 실제 Spring6.2.19·Hibernate6.6.53.Final·JDBC42.7.11·Flyway11.7.2를 확인했고 버전을 변경하지 않았다. `final-execution.json`에 task별 시각·입력 해시·jar 비교·전용 DB 생성/종료 내역을 보존했다.

최종 새 기능 시험의 전용 DB는 `127.0.0.1:55022/kostolany_integration_stage7`, PG17.12 Debian/UTF8, 컨테이너 `e2ba12bf46f1838066be5424069bfcc22141a653edfc8887f34f7375daa08ded`였다. Spring은127.0.0.1:58504, Auth/JWKS 대역은127.0.0.1:58497이다. Tomcat 실제 protocol address/localPort와 설정을 함께 assertion했다. 이 주소는 종료된 일회성 시험 주소이지 사용자 실행 서버가 아니다. runtime·migration 역할/권한·일반PG 제약과 실제 Spring commit/rollback은 이번에 재확인했으며 실제 Supabase 관리 객체·Auth 발급/세션 폐기·Storage·배포 TLS/pooler는 새로 검증하지 않았다.

HTTP219표본의 성공/오류·두 요청/응답 union과6개 형식 반례를 검사했다. 이 중 기존 직접 소비 API의 표본도 포함되며 219개 독립 유스케이스나7개 신규 API라는 뜻은 아니다. 정적 OpenAPI115개·schema256·예시279·거절256개·review64개 통과, 양방향 추적80요구/73테이블/115API·링크10507개 오류0이다. 원래 검사기의 고정 date `2026-12-05`는 바꾸지 않고 이번 실행 시각은 별도 로그에 기록했다. 결과 쓰기만 build 경로로 돌려 과거 openapi-result/trace-result를 덮어쓰지 않았다.

첫 전체 실행 `full-check.log`는 기존 계정 mapping 기대값1건으로 종료1이며 migration/schemaComment는 그 실행에서 미실행이었다. 수정 후 `regression-fix.log`의 계정26+새23=49개가 종료0, 최종 전체173개가 종료0이다. 실패를 재실행 통과 수치에 섞지 않는다. 원본 DDL/OpenAPI와 FE/Web/medium의 착수 SHA를 대조해 변경0, HEAD도 착수 값 그대로다. 새 migration·커밋·push·운영/공유 데이터 변경0이다.

전용 컨테이너는 시험 종료 내역과 Docker ps에서 잔여0을 확인했다. 이번 HTTP/JWKS 서버도 종료했다. Docker Desktop은 종료하지 않았다. 기존 Supabase DB/Storage 볼륨2개와 프로젝트 경로는 정지/보존 상태를 유지한다. 자동 build/test 결과만 BE/build에 남으며 소스/보관 원본과 섞거나 Git에 넣지 않는다.

검토 종료는 **다섯 번째 승인 묶음의 제품 API·일반PG/Spring 실행 범위**다. 누적 제품 HTTP20/통합115개이며 서비스7 전체는 진행 중이다. 서비스5 조건부9행·6사안과 실제 프로젝트/FE/Auth·기기·카탈로그 반영·방치 scope worker·목록/피드 후속을 유지한다. 다음 후보를 문서로만 인계하고 이 작업을 종료한다.

### 실행 로그 시각·명령 분류

시각은 로그의 최종 기록 mtime(UTC)이며 초기 명령의 미기록 시작 시각을 추정하지 않는다. 최종 Test task 시작은 위 실제 manifest 기록이다.

| 로그 | 최종 기록 UTC | 종료 | 명령·작업 위치 |
| --- | --- | --- | --- |
| scope-first | 2026-12-09T03:03:36.664716+00:00 | 1 | formatApply integrationTest --tests *HiddenStoryApiIntegrationTest; BE/ |
| scope-second | 2026-12-09T03:04:58.783653+00:00 | 1 | formatApply integrationTest --tests *HiddenStoryApiIntegrationTest; BE/ |
| scope-third | 2026-12-09T03:05:38.922535+00:00 | 1 | formatApply integrationTest --tests *HiddenStoryApiIntegrationTest; root, BE/gradlew -p BE |
| scope-fourth | 2026-12-09T03:06:16.800446+00:00 | 0 | formatApply integrationTest --tests *HiddenStoryApiIntegrationTest; root, BE/gradlew -p BE |
| hidden-first | 2026-12-09T03:09:15.454617+00:00 | 1 | root, BE/gradlew -p BE formatApply integrationTest --tests *HiddenStoryApiIntegrationTest architectureTest koreanDocCheck |
| hidden-second | 2026-12-09T03:11:41.815538+00:00 | 0 | root, BE/gradlew -p BE formatApply integrationTest --tests *HiddenStoryApiIntegrationTest architectureTest koreanDocCheck |
| hidden-review | 2026-12-09T03:13:38.096812+00:00 | 0 | root, BE/gradlew -p BE formatApply integrationTest --tests *HiddenStoryApiIntegrationTest |
| full-check | 2026-12-09T03:18:33.665904+00:00 | 1 | BE/, ./gradlew 필수 gate 전체와 bootJar |
| regression-fix | 2026-12-09T03:19:54.911010+00:00 | 0 | root, formatApply integrationTest --tests *AccountApiIntegrationTest --tests *HiddenStoryApiIntegrationTest |
| full-final | 2026-12-09T03:22:19.961698+00:00 | 0 | root, BE/gradlew -p BE 필수 gate 전체와 bootJar |
| trace-check | 2026-12-09T03:18:22.878007+00:00 | 0 | root, 기존 validate_traceability.py (Python runpy); 결과 write만 BE/build로 전환 |
| openapi-check | 2026-12-09T03:18:26.123434+00:00 | 0 | root, 기존 validate_openapi.cjs (Node require); 결과 write만 BE/build로 전환 |
