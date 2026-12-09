# 서비스7 이메일 선택·개인 관계 설정 구현 기록

**다섯 번째 묶음 인계 소비 — 2026-12-09:** [Show less/Undo·scope 구현 결과](BACKEND_HIDDEN_STORY_RESULT.md)에서 LIB-023·COM-007을 제품 구현하고 기존 COM-004 hiddenStories와 연결했다. 이 문서의150개 및 당시 미구현 범위는 과거 근거이며 최신 실행·남은 FE/Auth/worker 경계는 새 기록을 따른다.

**후속 커밋 승인 — 2026-12-07:** 사용자 요청으로 이번4개 API 구현·추가 검토·시험·인계 문서를 로컬 커밋한다. 최신150개 시험의6task 입력 해시가 현재 소스와 일치함을 확인했으며 변경 없는 전체 시험은 반복하지 않았다. 아래 커밋 제외 문구는 각 작업 당시 이력이다. build 산출물·비밀값은 포함하지 않고 push·배포·다음 묶음은 수행하지 않는다.

**최종 추가 검토 — 2026-12-07:** [S7-M07 순서 고정 경합 검증과 종료 판정](#relationship-finalpass-20261207). 전체check150개·실패/오류/skip0, 제품 코드·DDL/OpenAPI 불변. 이번4개 API와 직접 연결 범위에서 발견한 미해결 제품 오류0이며, 실제 공급자·FE/기기 미검증과 조건부9행/6사안은 유지한다. 아래149/147개는 각 실행 당시 이력이다.

**추가 재검토 — 2026-12-07:** [S7-M06 추가 검증](#relationship-rereview-20261207)에서 제품 코드·DDL/OpenAPI 변경 없이 조회/rollback 시험2개를 보강했다. 최신 전체check149개 성공·실패/오류/skip0, bootJar는 UP-TO-DATE이며 기존 해시·현재 클래스 일치를 확인했다. 아래147개·새 jar 생성은 최초 구현 검증 이력이다.

착수 2026-12-07 KST, HEAD `aa6c45dbd3c2fc045b07b95821ef95ae9ca7531f`, 기존 변경 없음. A COM-004 → B COM-003 → C COM-005 → D COM-006 → E 연결·별도 검토 순서로 진행했다. **이번4개 제품 API와 승인된 일반PG/Spring 검증 완료**, 전체147개 성공·실패/오류/skip0이다. 실제 프로젝트·FE·기기·메일 연결은 후속이다.

## 범위와 직접 추적

| 요구 | 직접 근거 | API·저장 | 구현·검증 |
| --- | --- | --- | --- |
| SOC-003, DISC-004/005, SET-002 | moderation/types, RefineRecommendationsScreen, recommendation 숨김 source | COM-004; mute/block/hidden_story, catalog 배치 | ModerationQueries/Storage/Controller; RelationshipApiIntegrationTest A |
| SOC-002, NOTI-002, SET-002 | FollowControl 이메일 메뉴·createRelationshipStore | COM-003; follow·command_receipt | 이메일 명령·B 시험 |
| SOC-003, DISC-004 | mockModerationSource, articleModeration, RefineRecommendationsScreen | COM-005; mute·command_receipt | 음소거 명령·C 시험 |
| SOC-003/007, SET-002 | ModerationDialogs·차단 목록, FollowControl 차단 중 Unfollow | COM-006; block·command_receipt | 차단 명령·D/E 시험 |

상위 요구/명세/관계/API, ACCOUNT 신원·CAS, LIBRARY_COMMUNITY CONTRACTS/DATABASE/API_COMMUNITY/API_DISCOVERY_SHARING, CONTENT_ASSETS 카탈로그, 통합 DDL/OpenAPI와 이전 세 묶음 인계를 소비한다. 전체80개 설계를 새로 검토하는 작업이 아니다. FE/Web/medium·원본 DDL V1~V4·실제 공급자·보존 Supabase·커밋은 변경하지 않는다.

## 근거와 구현 선택

- FE의 ModerationValue는 사용자 집합 version이지만 서버는 대상별 CAS다. FollowControl의 통합 Follow/email 제출은 COM-002와 COM-003을 구분하는 후속 adapter가 필요하다. COM-003은 작가만 지원한다. FE fixture의 Publication 이메일 표현을 새 endpoint로 확대하지 않는다.
- 보관 분석 Muting/Blocking/Following/Unfollowing/Refine/Filtering의 관찰·미수록을 구분한다. 이번 직접 PNG: Muting03 `sc_c8b24e7669734e74922bee69b751350b`(Following·글 유지), Blocking03 `sc_ff143e1e9b4d4e5ab0579b3fdc61dc1a`(토스트·Follow 표시), Following04 `sc_1da36ea095e64ec0a5b6b9478b032524`. 정적 캡처를 실제 저장 성공으로 사용하지 않으며 전체 화면 재열람을 주장하지 않는다.
- 관리 조회 일반 목록은 FE의 활성 설정 집합에 대응한다. 해제 표식은 명시 대상 조회에서 반환한다. 미조회 대상은 무행으로 추측하지 않는다.
- 음소거 순서는 `global/catalog` 배치 position → typed key, 미배치는 끝에서 typed key다. 종류별 position 동률은 기술적 안정 정렬이며 추천 슬롯을 대체하지 않는다. 비활성·미배치 관리 관계를 삭제/숨기지 않는다. 표시 프로필과 배치 버전도 snapshot에 결속한다. 이름순 대안은 기존 catalog순 계약과 달라 채택하지 않았다.
- hidden_story는 community 원본만 조회한다. scope의 소유자는 기존 `(scope_id,actor_id)` FK, Story는 원본 FK로 연결한다. 내용·접근권·Undo 가능 여부를 반환하지 않으므로 새 콘텐츠/Undo API 또는 다른 모듈 repository 접근이 필요 없다. ended scope가 숨김을 해제하지 않는다.
- 기존 REPEATABLE_READ 후보 digest·HMAC 페이지를 재사용한다. 전체 후보 투영은 기존 전략이며 대규모 성능 보증은 아니다.

## 환경과 검증 기록

Docker28.5.1, 로컬 socket `/Users/jaegeunsong/.docker/run/docker.sock`; 시작 시 실행 컨테이너0, Supabase DB/Storage 볼륨2개 보존. PostgreSQL17.12-bookworm·기존 JDK21/Wrapper·loopback 임시 포트와 합성 데이터만 사용한다. 시험 후 자기 컨테이너/HTTP 대역만 종료한다. 신규 프로젝트 전용 supabaseTest는 실행하지 않는다.

과거 결과와 착수 상태는 `BE/build/reports/relationship-20261207/previous/`, `baseline.txt`에 보존했다. 이번 결과·입력 해시는 별도 기록했다. 규칙 ID/실행 결과/인계는 아래 최종 기록에 연결한다.

조건부9행·6사안(CA-P03, MM-P01, MM-U01, NS-U01/02/03)을 유지한다. 이메일 선택은 발송이 아니며 최소 version/receipt 표식은 자료 보존 정책의 해결이 아니다. COM-007·scope 변경·신고·본문/목록/댓글 독립 구현과 실제 FE/Auth/Storage/기기 연결은 후속이다.

<a id="relationship-implementation"></a>

## A~E 구현과 적용 규칙

| 단위 | 제품 구현 | 직접 실행 근거 |
| --- | --- | --- |
| A COM-004 | [ModerationController](../BE/src/main/kotlin/com/kostolany/server/community/api/ModerationController.kt), [ModerationQueries](../BE/src/main/kotlin/com/kostolany/server/community/application/ModerationQueries.kt), [ModerationStorage](../BE/src/main/kotlin/com/kostolany/server/community/infrastructure/ModerationStorage.kt), catalog 공개 managementOrder | A4개 시험: 세 종류·명시100개/무행/순서/limit·계정격리·nullable·catalog/updatedAt 정렬·cursor·종료 scope·GET 무변경 |
| B COM-003 | [EmailController](../BE/src/main/kotlin/com/kostolany/server/community/api/EmailController.kt), [EmailCommands](../BE/src/main/kotlin/com/kostolany/server/community/application/EmailCommands.kt), 기존 FollowStorage.saveEmail | B4개: Follow 공유 version·same-state 시각·refollow off·Unfollow 이후 replay·차단·상한·receipt 실패 rollback·실제 겹친 email/Unfollow |
| C COM-005 | [ModerationCommands.mute](../BE/src/main/kotlin/com/kostolany/server/community/application/ModerationCommands.kt), ModerationStorage.saveMute | C3개: 본인 음소거·동일UUID writer/publication·Follow/email 보존·추천 제외/복구·비활성 해제·미가용 replay·상한·최초 중복·rollback |
| D COM-006 | ModerationCommands.block, ModerationStorage.saveBlock | D4개: 자기 차단 거절·Follow/email 원본 보존·차단 중 Unfollow/관리 조회·Block/Mute 중첩·차단↔Follow/email 실제 경합·상한·rollback |
| E 연결·재검토 | [PreferenceReceipts](../BE/src/main/kotlin/com/kostolany/server/community/infrastructure/PreferenceReceipts.kt), 기존 actor 잠금·제한 DB 재시도·HMAC 페이지·오류/JWT | E9개: 네 경로 입력/인증·fail-closed·actor/command/target 격리·다른 본문/같은 버전 경합·전역설정/완료온보딩 보존·응답 미소비 복구·페이지 읽기/쓰기 중첩·catalog 반례2개 |

시험은 [RelationshipApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/relationship/RelationshipApiIntegrationTest.kt), 실제 HTTP 스키마 대조는 [relationship-contract.cjs](../BE/validation/relationship-contract.cjs)다. 새24개 시험의 이름 접두사 A~E와 위 표를 연결한다. 성공·오류/입력·Page.complete·Mutation.current union의 실제 표본을 검사하고, 누락 nullable/complete·잘못된 종류/버전/union·요청 필수값의7반례도 거절한다. OpenAPI 형식 검사를 업무 의미·권한 시험으로 대신하지 않는다.

| 적용 규칙 | 코드 위치와 검증 | 경계 |
| --- | --- | --- |
| ENG-RULE-001/002, ENG-DESIGN-001, QLT-WORK/LOOP-001 | 이 기록의 근거/선택/발견, 착수·diff 보존, A~E 순차 실행 | 옛 RSS/AI/초기 운영자 정책 미적용; 기능 확장 없음 |
| BE-ARCH-001/002, BE-QUERY-001 | community api→application→자기 infrastructure, account.AccountAccess·catalog.CatalogQuery 공개 계약, architectureTest | domain·불필요한 Entity/port 추가 없음; 자기 모듈 JDBC 허용; N+1 대신 일괄 원본 조회. 큰 목록 성능 실측은 후속 |
| BE-SEC-001, API-SEC-001, DB-AUTH-001 | 검증된 sub→AppUser, 네 AppEndpointPolicy, eEveryRoute…·eReceiptScopes… | 실제 Supabase 계정/세션 철회·기기 연결 아님 |
| API-SPEC/LIST/COMPAT-001 | DTO·ModerationPage/Current, managementOrder, SnapshotPages 재사용·페이지 변경/권한/정렬 시험 | FE 집합 version 변환 및 실제 모바일 수명은 adapter 단계 |
| API-WRITE-001, BE-TX-001~004 | application proxy transaction·actor→catalog→관계→receipt, PreferenceReceipts·FollowStorage, B/C/D/E rollback·독립 연결 Lock 대기 | 일반PG 신규 격리 DB에서 확인. 외부 발송/Storage/신고 transaction 아님 |
| BE-KT-001~003, BE-DOC-001, QLT-GATE-001 | 고정 Wrapper/JDK/의존성 유지; 모든 선언 KDoc; formatCheck/koreanDocCheck/architectureTest/check | 주석·아키텍처 검사기 기존 실제 반례도 재실행. 설명 의미는 별도 코드 검토 |
| DB-MODEL/SCHEMA/DOC/MIG-001, SB-CONFIG/DB/AUTH-001 | 기존 DDL V1~V4·역할·FK/제약·주석 시험 그대로 재사용 | 새 migration/관리 객체 변경0, 로컬Supabase/배포 TLS/pooler 이번 미실행 |
| QLT-TEST-001/002, QLT-DONE-001, QLT-OPS-001 | 실제 HTTP/PG·새 격리 DB·JVM 종료/컨테이너 정리·입력 SHA와 실행 시각 | 실제 socket 단절·운영 부하·클라이언트 늦은 응답/OS 시험 아님 |
| FRONT STATE_AND_DATA·TESTING_AND_DELIVERY | FE store/provider/화면의 scope·확정·취소·retry를 서버 명령과 대조하고 아래 adapter 인계 | FE 변경/재시험/기기 검수 없음. 기존 timeout2건을 해결 처리하지 않음 |

### 쓰기·페이지 선택과 검토

- 세 명령은 `app.command_receipt`의 actor/command_kind/operation_id를 재사용한다. command_kind는 `community.email.set/mute.set/block.set`만 허용한다. target kind/id·expected version·desired를 고정 키 정렬 JSON의 SHA-256으로 결속한다. API 필드명이 다른 이메일 expectedRelationshipVersion도 정규 입력의 expectedVersion 값으로 반영한다. 원문 토큰·이메일·requestId·응답 전문을 넣지 않는다.
- 과거 receipt를 잠금 전/후 확인하고, fingerprint 불일치는 대상이 달라도 OPERATION_CONFLICT다. actor 잠금 뒤 CAS·가변 상태 확인, 관계 쓰기와 receipt 같은 commit. 이메일은 Follow와 버전을 공유한다. 실패한 PostgreSQL transaction에서 조회를 계속하지 않고 기존 경계의 제한 재시도를 사용한다.
- 각 행의 상태가 같으면 version만 증가하고 updatedAt/followedAt을 유지한다. 승인 시각은 잠금 후 한 번 취해 receipt에 기록한다. 바뀐 원본과 receipt의 처리 시각은 같다. 최소 표식을 물리 삭제하지 않는다.
- replay는 가변 Block/Follow 상태 검사보다 먼저 처리한다. 이후 Unfollow/Unmute/Unblock을 다시 적용하거나 되돌리지 않는다. 현재 관리 가능 관계는 available, 비활성 Publication 등 현재 원본 미가용은 unavailable union으로 반환한다. 본인 관리 상태와 추천 접근을 분리한다.
- catalog의 writer/publication만 전용 소유 query로 읽는다. 글·목록 배치가 공존하는 합법적 입력을 회귀했다. 명시 배치 여부 → position → typed key 순서로 미배치를 마지막에 둔다. `Int.MAX_VALUE`를 부재 sentinel로 사용하는 대안은 실제 최대 position과 충돌해 폐기했다.
- 관리 조회는 추천 필터로 본인 설정을 감추지 않는다. Block이 추천·새 Follow/email 소비에 실제 반영되며 본문/목록/댓글 접근의 제품 연동은 아직 없다. 관리 페이지에 scope 상태를 현재 Undo 허가처럼 투영하지 않는다.

## 발견·수정·재실행 이력

| ID | 분류·실제 문제 | 수정·직접 검증 |
| --- | --- | --- |
| S7-M01 | 시험 SQL: 목록 보존 query의 owner_id 오기 | 원본 DDL의 owner_user_id로 수정. D 최초15개 중1실패 이력 보존 |
| S7-M02 | 시험 비교: JDBC Array 객체 동일성 때문에 같은 프로필 행이 불일치 | 전체 행의 PostgreSQL jsonb 표현을 비교하여 배열 내용 포함 검증. D 재실행4개 중1실패→수정 후4개 성공. 기대 보존 컬럼을 줄이지 않음 |
| S7-M03 | 합성 fixture: 완료 progress의 필수 show_welcome/show_membership 누락 | 원본 계약의 true/true·skipped를 명시. E21개 중1실패→수정 후21개 성공. 제약 완화 없음 |
| S7-M04 | 제품 신규 관리 query: 일반 catalog에 list/story가 있으면 잘못된 Target ID로 조회 실패 가능 | list 배치를 넣어 HTTP500을 실제 재현. 전용 writer/publication query로 제한; 수정 후 같은 반례 성공. 추천 슬롯/DDL 불변 |
| S7-M05 | 제품 신규 정렬: 최대 position과 미배치 sentinel이 동률 | 미배치 UUID가 앞서도록 반례를 구성하여 순서 오류 재현. 명시 배치 여부를 첫 정렬키로 분리; 수정 후 동일 시험 성공 |

별도 검토는 코드를 다시 읽고 FE·상세·DDL·OpenAPI와 양방향으로 대조했다. 처음 전체check145개 성공 뒤에도 M04/05를 발견했으므로 그 성공을 수정 후 결과로 재사용하지 않았다. M04/05 반례6개 중2실패→수정 후6개 성공을 확인하고 최종 전체 검사를 다시 실행했다. 검사기7반례는 업무 권한·보존 의미 검토와 별개다.

명령 위치는 `BE/`이며 환경 변수는 명령에 한정해 지정했다. 개별 로그는 `BE/build/reports/relationship-20261207/`에 있다. 실제 최종 실행 명령은 다음과 같다.

```sh
JAVA_HOME=/Users/jaegeunsong/Library/Java/JavaVirtualMachines/corretto-21.0.5/Contents/Home \
DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock \
KOSTOLANY_DB_TEST_APPROVED=true TESTCONTAINERS_RYUK_DISABLED=true \
./gradlew check bootJar --console=plain > build/reports/relationship-20261207/final-check.log 2>&1
```

| 로그·명령 범위 | 실제 결과 |
| --- | --- |
| a-test: formatApply integrationTest --tests RelationshipApiIntegrationTest | 4/4, 종료0 |
| b-test: 위 명령, 이메일 추가 | 8/8, 종료0 |
| c-test: 위 명령, 음소거 추가 | 11/11, 종료0 |
| d-test / d-retest / d-retest2 | 14/15 종료1 / 3/4 종료1 / 4/4 종료0; M01/02 |
| e-test / e-retest | 20/21 종료1 / 21/21 종료0; M03 |
| full-check: formatApply check bootJar | 145/145, 종료0, 변경 전 근거 |
| review-counterexample / review-fixed: 새2반례와 d* | 4/6 종료1 / 6/6 종료0; M04/05 |
| final-check: check bootJar | 147/147, 종료0, 1분16초; 변경 후 전체 재실행·bootJar 새 생성 |

도구용 읽기 명령의 Python 괄호 오타1건도 수정해 다시 읽었으며 제품/시험 결과로 집계하지 않는다. 컴파일러 조건 task의 SKIPPED와 JUnit skipped를 구분한다. 필수 DB 시험을 생략한 결과는 없다.

<a id="relationship-final-review"></a>

## 최종 판정과 인계

제품 HTTP 연산은 기존14+이번4=18개이며 전체115개 구현 완료가 아니다. DDL73테이블/831컬럼·OpenAPI115개·서비스5 상세135/135/계약126/135/조건부9행·6사안을 변경하지 않는다.

| 검사 | 이번 최종 결과 |
| --- | --- |
| formatCheck | 성공 |
| test | 61개 성공 |
| koreanDocCheck / architectureTest | 2 / 3개 성공; 기존 검사기 반례 포함 |
| integrationTest | 76개 성공 = 기존52 + 이번24; 새로운 전용 DB에서 실행 |
| migrationTest / schemaCommentTest | 4 / 1개 성공; DDL 원본·checksum·제약·전체 주석 기존 검사 |
| check / bootJar | 성공 / 새 생성. 전체147개, 실패·오류·skip0 |
| relationship-contract | 실제 표본331개·성공 API12종(직접 소비 포함), 필수 새4개 모두 포함; 반례7개 거절 |
| localEnvironmentGuardTest | 기존 양성3/음성12·Python 선언 주석 성공 |
| 설계 추적·문서 연결 | 기존 검사기와 추가6문서: 요구80·테이블73·API115·로컬 링크/anchor11540개 대조, 오류0. 정적 연결 범위이며 전체 업무 실행 판정 아님 |
| supabaseTest | 이번 미실행. 보존 DB/Storage 볼륨 초기화 없음 |

최종 관계 시험 UTC `2026-12-07T08:07:27.589Z`(KST17:07:27), DB `127.0.0.1:55028`, Spring `127.0.0.1:53242`, Auth/JWKS `127.0.0.1:53235`. PostgreSQL `17.12 (Debian 17.12-1.pgdg12+1)`/UTF8, DB명 `kostolany_integration_stage7`, bootstrap `fixture_admin`, migration/runtime `foundation_migration`/`foundation_runtime`. 모두 이번 전용 합성 환경이며 자기 자원 종료를 로그와 Docker 목록으로 확인했다. 기존 Supabase 볼륨2개는 정지·보존, Docker 자체는 종료하지 않았다.

실행파일 SHA-256 `0651b6768c26a3ff5a4129816093d3102b72064851a4b3fdea4f607ea56ac335`. bootJar의 main class 파일 전체가 현재 컴파일 결과와 일치한다. `BE/build/reports/verification/*-inputs.sha256` 6task 모두 현재 입력과 불일치0이며 시작 UTC도 함께 기록한다. `final-summary.json`·각 실행 로그는 ignored build 자료다. 이전 UP-TO-DATE jar를 이번 생성으로 표시하지 않았다.

정적 추적 검사 UTC는 `2026-12-07T08:11:27.223723+00:00`이다. 기존 검사기의 과거 결과 파일은 덮어쓰지 않고 출력 위치만 `BE/build/reports/relationship-20261207/trace-check.json`으로 바꾸어 실행했다. 결과의 기존 `date=2026-12-05`와 이번 `executedAtUtc`를 구분한다. 검사기 소스·기존 실행 증거는 불변이다.

과거 `supabaseTest-inputs.sha256`는 현재 입력과11개 차이가 난다. 이번6개 task의 입력 일치 판정에 포함하지 않으며, 과거 Supabase 성공을 이번 제품 코드의 Supabase 실행 성공으로 재사용하지 않는다. 보존 환경을 초기화해 재실행하지 않았다.

기능 명세의 수용 조건과 반대 방향의 새 클래스/SQL 소비를 별도 재검토했다. M04/05 수정 뒤 영향 반례·D 연결 및 전체 회귀를 마쳤고 추가 수정이 필요한 결함은 확인되지 않았다. 현재 검사 범위에서의 판정이며 운영·기기·미구현 소비 기능의 무결함 보증이 아니다.

### FE·후속 기능·환경 준비

1. FE adapter 연결 때 Auth subject와 AppUser UUID·보관 문자열 ID를 구분하고, Follow와 email 명령을 분리한다. 이메일은 최신 Relationship.version을 사용한다. 기존 FE의 사용자 집합 version을 대상별 서버 버전에 복사하지 않는다.
2. COM-004는 종류별 cursor/snapshot/complete다. 한 종류의 마지막 페이지 또는 명시 대상 batch만으로 모든 설정을 알았다고 간주하지 않는다. 이전 계정·scope·요청 세대의 늦은 응답 폐기는 FE 연결 시 실제 기기로 확인한다. scopeId가 있어도 Undo 권한 확인을 대신하지 않는다.
3. 본문·공개 목록·댓글의 소유 모듈은 현재 `Relationships` 공개 query로 개인 Block을 재확인하고, owner의 댓글 subtree 필터와 독자별 가시성을 구분해야 한다. 저장된 원본 삭제와 접근 철회를 혼동하지 않는다. 신고/alsoBlock의 최초 원자 확정과 이후 해제 후 replay 비재적용은 신고 구현 시 검증한다.
4. 다음 후보는 **Show less/Undo(COM-007)·작업 scope(LIB-023)**와 필요한 최소 Story 접근 계약이다. 콘텐츠 읽기/소유/멤버십·개인 Block 검증이 선행 의존이며, 별도 묶음의 실제 승인 범위를 먼저 정리한다. 이번에는 구현하지 않았다. 신고·본문/목록/댓글 전체 및 전역 수신/발송은 별도다.
5. 실제 재현용 카탈로그 적용 전, 보관 Writer/Publication/Story의 안정 ID 매핑·표시 자료·global/catalog 및 추천 slot 순서와 검증된 입력 자료가 필요하다. 시험 fixture를 운영 seed로 사용하지 않는다.
6. 실제 Auth/FE 연결 전에 프로젝트 issuer/audience/서명/JWKS·publishable key, migration/runtime 자격과 최소 권한·TLS/pooler·Data API 노출 설정 증거를 안전한 환경 주입 경로로 준비한다. 비밀값을 대화/문서에 붙이지 않는다. 실제 메일 계정·발송 설정은 발송 묶음 시점에 필요하며 이번에는 필요하지 않다.

실제 Supabase/Storage·메일·FE·OS·기기·운영 부하·socket 강제 단절은 미실행이다. 응답 미소비 시험은 BodyHandlers.discarding으로 본문만 버린 정상 HTTP이며 네트워크 단절 시험이 아니다. 기존 Supabase 관리 객체·Auth FK·역할 근거는 첫 묶음의 당시 검증으로 유지한다. FE/Web/medium 및 사용자 원본 데이터 변경0, 배포/커밋/push0. 최종 보고 후 다음 묶음은 시작하지 않는다.

<a id="relationship-rereview-20261207"></a>

## 추가 재검토 — 2026-12-07

사용자의 추가 검토 요청으로 같은 HEAD `aa6c45dbd3c2fc045b07b95821ef95ae9ca7531f`와 위 미커밋 구현을 다시 검토했다. 착수 파일 해시와 기존147개 실행 자료는 `BE/build/reports/relationship-rereview-20261207/baseline.json`, `previous/`에 보존했다. 이번 변경은 관계 통합 시험1파일과 인계 문서뿐이다. 기존 제품 소스·빌드 설정·DDL/OpenAPI의 착수 해시와 비교해 불변을 확인했다.

### 직접 재검토 범위와 판정

- 네 Controller의 입력·인증 정책 → Email/Moderation application → 원본/receipt 저장, 기존 FollowCommands/Relationships·CatalogQuery/Repository·SnapshotPages/PageParameters·AccountAccess를 다시 대조했다. actor 잠금 전/후 receipt 재확인, 가변 Follow/Block 조건보다 먼저 replay, 공유 Follow 버전, same-state 시각 보존, 공개 모듈 경계, 개인정보 비노출을 확인했다.
- API_COMMUNITY COM-003~006·CONTRACTS·원본 hidden_story/library_undo_scope FK와 CHECK·통합 OpenAPI, COMMON 품질 규칙과 BE 트랜잭션/KDoc 규칙을 대조했다. FE moderation/relationship/recommendation source의 사용자 집합 버전·원하는 상태·과거 성공 재조회와 보관 Muting/Blocking 분석을 다시 확인했다. 원본 PNG는 최초 검토의 열람 근거를 유지하며 이번에 전 화면을 재열람하지 않았다. 새 제품 정책이나 외부 기술 계약을 채택하지 않았다.
- 이전 S7-M01~05 수정과 판정은 유효하다. 이번에 제품 수정이 필요한 새 결함은 확인하지 않았다. 검증 보강 S7-M06은 아래 두 경계이며 이전 시험의 확인 범위를 넓히는 것이지 미구현 업무 API를 추가하는 작업이 아니다.

| S7-M06 추가 시험 | 확인한 내용과 한계 |
| --- | --- |
| `fHiddenPagesAndInactiveMarkersSurviveScopeEnd` | 숨긴 글 여러 페이지의 updatedAt 순서·typed key 동률, 다른 계정 cursor 거절, 종료 scope 뒤 기존 snapshot/숨김 보존, 명시 입력 순서의 비활성v6/활성v1/무행v0·nullable, 원본 변경 후 COLLECTION_CHANGED. 합성 DB 행 변경으로 조회를 검증했으며 COM-007/Undo/scope API의 저장·권한 검증은 아니다. |
| `fExistingModerationUpdateRollsBackAndRecovers` | 이미 존재하는 Mute/Block을 해제하는 중 receipt 제약 실패를 주입해 원본 전체·버전·시각/표식이 rollback됨을 별도 연결에서 확인. 같은 operation 재시도는한 번 승인되고 replay는 재변경하지 않으며 변경행 updatedAt과 receipt completedAt 일치. 최초 행 생성 실패 시험과 구분한다. |

새 숨김 fixture의 첫 실행은 library_undo_scope.state 필수값을 누락해 실패했다. 원본 DDL의 state='active'를 명시해 수정했으며 DB 제약이나 기대 결과는 완화하지 않았다. `targeted.log`·`targeted-failure.xml`에6개 중1실패, `targeted-fixed.log`·`targeted-passed.xml`에수정 후6개 성공을 보존했다. 제품 HTTP가 실패한 결함으로 분류하지 않는다. 읽기 명령에서 짧은 이미지 이름 inspect가 실패했으나 canonical `docker.io/library/postgres:17.12-bookworm`의 기존 동일 이미지 ID를 확인했고 설치·이미지 변경은 없었다.

### 이번 실행과 이전 실행의 구분

작업 위치 `BE/`, 기존 JDK21.0.5·Wrapper·Docker28.5.1·로컬 Unix socket·PostgreSQL17.12-bookworm을 그대로 사용했다. 위 최종 명령과 동일한 환경 변수로 다음을 실행했다.

```sh
./gradlew formatApply integrationTest --tests 'com.kostolany.relationship.RelationshipApiIntegrationTest.f*' --tests 'com.kostolany.relationship.RelationshipApiIntegrationTest.d*' --console=plain
./gradlew check bootJar --console=plain
```

표본 검사기가 네 API 성공 표본을 모두 요구하므로 새 f2개와 기존 d4개를 함께 실행했다. 그 뒤 새로운 전용 DB의 전체 회귀를 실행했다. 새 실패·변경 없이 전체 검사를 반복하지 않았다.

| 검사 | 이번 결과 |
| --- | --- |
| 전체 check | 종료0, 1분18초; JUnit149개·실패/오류/skip0 |
| test / koreanDocCheck / architectureTest | 61 / 2 / 3개 성공 |
| integrationTest | 78개 성공; 관계26개=기존24+추가2 |
| migrationTest / schemaCommentTest | 4 / 1개 성공 |
| formatCheck / localEnvironmentGuardTest | 성공; 기존 guard 양성3/음성12·주석 검사 성공 |
| 실제 HTTP/OpenAPI | 관계 시험 표본352개·성공 API12종·검사기 반례7개 거절 |
| bootJar | UP-TO-DATE. 기존 SHA-256 `0651b6768c26a3ff5a4129816093d3102b72064851a4b3fdea4f607ea56ac335`와 일치; main class 전체 일치. 새 생성으로 집계하지 않음 |
| 실행 입력 | 이번6task SHA-256 manifest와 현재 입력 불일치0. `summary.json` UTC `2026-12-07T08:34:47.324985+00:00` |
| 추적·문서 검사 | 기존 요구80/테이블73/API115 추적과 변경 문서6개의 링크·anchor 오류0, git diff --check 성공. 이전 결과를 덮어쓰지 않고 이번 trace-check.json에 기록 |
| Supabase·실제 공급자·기기 | 이번 미실행, 이전 근거/미확인 범위 유지 |

이번 관계 시험 UTC `2026-12-07T08:34:01.433Z`, DB `127.0.0.1:55008`/`kostolany_integration_stage7`, Spring `127.0.0.1:55125`, Auth/JWKS `127.0.0.1:55118`. PostgreSQL17.12/UTF8·fixture_admin·foundation_migration/runtime 역할을 사용했다. 컨테이너 `9dcc0abc4b82a1861420ef078da492c88c3c79c23fd241863829b345fc814f71` 종료와 실행 컨테이너0을 확인했다. Supabase DB/Storage 볼륨2개 보존·Docker 자체 유지. 테스트 XML/로그·입력 해시는 위 ignored build 경로에 기록했다.

추가 시험 자체와 인접 조회/명령 계약을 다시 읽고 검증 후 제품 코드 변경이 없음을 확인했다. 이번4개 API/누적18개 승인 범위의 완료 판정은 유지한다. 조건부9행·6사안, 실제 카탈로그·Supabase·Auth/Storage·메일·FE/OS/기기, Show less/Undo와 본문/목록/댓글/신고의 후속 소비도 그대로다. 범위 밖 기능·커밋·push·배포는 수행하지 않는다.

<a id="relationship-finalpass-20261207"></a>

## 최종 추가 검토와 종료 판정 — 2026-12-07

사용자의 재요청에 따라 같은 HEAD와 기존 미커밋 변경을 보존하고 앞선 검토의 반대 방향으로 다시 대조했다. 기준 해시와149개 실행 근거는 `BE/build/reports/relationship-finalreview-20261207/baseline.json`, `previous/`에 보존했다. 이번 변경은 관계 통합 시험과 진행 기록뿐이며 제품 소스·빌드 설정·검사기·DDL/OpenAPI는 불변이다.

**S7-M07 — 순서 고정 경합 검증 보강:** 이전 dBlockInteractionRacesActuallyOverlap은 두 명령의 겹침과 허용되는 두 직렬 순서의 결과를 검증한다. 추가 `gBlockCommittedBeforeWaitingInteractionMustRejectIt`는 첫 Block의 actor 잠금 획득 뒤 실제 INSERT를 전용 fixture trigger/advisory lock에서 멈추고, 후속 Follow/이메일 HTTP가 actor 잠금에서 대기함을 pg_stat_activity로 확인한다. guard 해제 후 Block200 → 대기한 상호작용404 RESOURCE_UNAVAILABLE을 반드시 요구하며, Follow 원본 전체 보존·거절 operation의 receipt0도 별도 연결에서 확인한다. 응답 도착 시각이나 단순 sleep으로 처리 순서를 추측하지 않는다. 새 JUnit1개 안에서 Follow·이메일2경우를 각각 검증했다.

이 시험은 actor 잠금 제거뿐 아니라 차단 검사를 잠금 전에만 수행하는 잘못된 변경을 검출하도록 구성했다. 제품 코드를 고의로 변경해 돌린 mutation 시험은 아니다. 임시 trigger/function은 각 경우의 finally에서 제거하고 전용 DB도 종료한다. 제품 migration·실제 Supabase에는 넣지 않는다.

### 검토 패스와 확인 결과

| 대조 | 결과 |
| --- | --- |
| 요청→Controller→application→DB | 인증된 actor·strict JSON/path/query·desired 상태·공유 Follow version·안전 정수·같은 상태 시각·개인 관계 보존 일치 |
| DB/receipt→현재 응답 | actor/명령/operation 범위·target 포함 지문·잠금 전/후 replay·현재 union·과거 명령 비재적용·실패 rollback 일치 |
| 현재 상태→페이지 | 명시 batch 전체/무행·nullable·종류별 complete·catalog/updatedAt/typed key 정렬·종료 scope·현재 후보 snapshot/HMAC 결속 일치 |
| 차단→기존 상호작용 | 새 순서 고정 시험에서 대기한 Follow/email 거절과 원본/receipt 보존 확인. Mute·추천·관리 조회·Unfollow는 기존 회귀 유지 |
| 검사기·오류 경계 | 실제 HTTP/OpenAPI 형식 검증과 기존7반례, 공통 입력/오류/헤더와 DB 재시도 경계를 다시 검토. schema 검사만으로 업무 권한 판정하지 않음 |
| 마지막 별도 패스 | 추가 시험의 실제 잠금 순서·bounded 대기·worker 종료·fixture 정리, 제품/원본 불변과 실행 입력 일치 확인. 새 수정 필요 사항 없음 |

실행 위치 `BE/`, 기존 JDK21.0.5·Wrapper·Docker28.5.1·Unix socket과 고정 PostgreSQL17.12-bookworm/UTF8을 사용했다. 환경 변수는 앞선 명령과 같고 다음 명령을 실행했다.

```sh
./gradlew formatApply integrationTest --tests 'com.kostolany.relationship.RelationshipApiIntegrationTest.g*' --tests 'com.kostolany.relationship.RelationshipApiIntegrationTest.d*' --console=plain
./gradlew check bootJar --console=plain
```

`targeted.log`는5개 성공·종료0·20초, `full-check.log`는전체150개 성공·종료0·1분27초다. 이번 실행에서 실패/오류/skip은0이며 앞선 fixture 실패 이력은 삭제하지 않았다. test61·documentation2·architecture3·integration79(관계27)·migration4·schema1, format/guard/check 성공. 실제 HTTP 표본361개·성공 API12종·반례7개 거절. Supabase 시험은 이번에도 미실행이다.

이번 관계 시험 UTC `2026-12-07T08:44:11.840Z`, DB `127.0.0.1:55007`/`kostolany_integration_stage7`, Spring `127.0.0.1:56834`, Auth/JWKS `127.0.0.1:56827`; 역할은 fixture_admin·foundation_migration/runtime이다. 컨테이너 `2007420a6582089326e4a5e3b173515f31e839f92ff8583e8b5e2d1639a95be6` 종료·실행 컨테이너0·Supabase 보존 볼륨2개를 확인했다.

`summary.json` UTC `2026-12-07T08:45:30.293297+00:00`: 이번6task 입력 해시 불일치0, bootJar는 UP-TO-DATE·기존 SHA-256 `0651b6768c26a3ff5a4129816093d3102b72064851a4b3fdea4f607ea56ac335` 및 현재 main class 전체와 일치한다. 재생성으로 보고하지 않는다.

**종료 판정:** 확인한 이번4개 API·기존 직접 소비·격리 실행 범위에서 발견한 미해결 제품 오류는0이다. 추가 검증을 마친 뒤 별도 검토에서도 새 결함을 발견하지 않아 이번 검토를 종료한다. 이는 실제 Supabase/메일/FE/기기·운영 성능·미구현 소비 기능까지 무결함을 보증하는 판정이 아니다. 조건부9행/6사안·누적18개 API·다음 구현 후보와 선행 조건은 유지하며 커밋/push/배포·다음 묶음은 수행하지 않는다.
