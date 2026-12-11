# 서비스7 열여덟 번째 묶음 · 공개 신원 조회

<a id="public-identity-20261211"></a>

2026-12-11 · 착수 HEAD `f5685c51e91c300ce48bcc6cd0510917ea505874` · `feat: add report submission and result lookup APIs` · 착수 미커밋 및 스테이징 0. 상위 경로와 변경 범위에 적용되는 AGENTS.md를 발견하지 못했다. [직전 신고 구현과 재검토](BACKEND_REPORT_RESULT.md#report-pre-commit-review-20261211)의 60개 제품 API·566개 시험과 최초 실패/수정 기록은 당시 근거다.

## A. 근거와 접근 경계

- [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md)·재현 범위/비교 기준/미확인 항목·[서비스6 인계](DB_API_STAGE6_REVIEW.md)부터 확인했다. 직접 제품 계약은 [DIS-009~012 상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-009), [DTO·오류·페이지 공통](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/CONTRACTS.md), [정렬·snapshot](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#queries), [공개 회원 표시](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement), 원본 DDL/OpenAPI를 따랐다.
- 직접 연 보관 원본은 [Stories 고정 글](<../medium/flows/Home/Story detail/Author detail/screens/02_sc_3de359a1c13340968c4b733188faa6d1.png>), [Lists](<../medium/flows/Home/Story detail/Author detail/screens/03_sc_334d50df678445baaa7ba445c96861ba.png>), [About](<../medium/flows/Home/Story detail/Author detail/screens/04_sc_74429222aa3d45a89f1980b3aa0b6f9e.png>), [Following](<../medium/flows/Home/Story detail/Author detail/Following list/screens/02_sc_7c89f4496e7f4cb0b5c23b776080b6bf.png>), [Follow](<../medium/flows/Home/Story detail/Author detail/Following an author/screens/04_sc_1da36ea095e64ec0a5b6b9478b032524.png>), [Unfollow](<../medium/flows/Home/Story detail/Author detail/Following an author/Unfollowing an author/screens/02_sc_b606d8b25cf248c28200cbfd24da865f.png>), [Block 뒤](<../medium/flows/Home/Story detail/Author detail/Blocking an author/screens/04_sc_8208a84fba4c4046aa1d364055d14db7.png>)다. Block 종단 캡처에는 Stories 카드가 남아 있으므로 해당 단일 캡처로 현재 서버 접근을 판정하지 않았다. 현재 FE와 확정 계약은 About 유지와 Stories/Lists 차단을 구분한다.
- [PublicIdentityScreen](../FE/src/features/community/PublicIdentityScreen.tsx)의 고정/발행/보관 카드 결합과 [ConnectionsScreen](../FE/src/features/community/ConnectionsScreen.tsx)의 Following 디렉터리를 대조했다. Followers 실데이터와 Publication Following은 해당 보관 흐름에서 확인되지 않았고 FE Followers는 빈 예시다. 서버는 실제 활성 역관계를 계산하고 Publication Following은 계약의 원본 없는 빈 집합을 반환한다. 본인 Unlisted/Drafts 구분은 [ProfileScreen](../FE/src/features/profile/ProfileScreen.tsx)과 [ProfileStories](../FE/src/features/profile/ProfileStories.tsx)·발행 원본에서 확인했다. 보관 화면에 나타난 숫자와 회원 월은 표시 근거다.
- [DirectoryProvider](../FE/src/features/community/DirectoryProvider.tsx), [RelationshipProvider](../FE/src/features/community/RelationshipProvider.tsx), [RelationshipScreenLifetime.test](../FE/src/features/community/RelationshipScreenLifetime.test.tsx), [공개 목록 화면](../FE/src/features/public-lists/PublicListScreen.tsx)에서 계정/탭 수명, 읽기 실패와 로딩, 목록 저장 동작을 확인했다. 앱과 보관 자료에는 수정이 없다.

## B~E. 요구·API·원본·실행 추적

공개 제품 경로는 [PublicIdentityController](../BE/src/main/kotlin/com/kostolany/server/discovery/api/PublicIdentityController.kt), 조율은 [PublicIdentityQueries](../BE/src/main/kotlin/com/kostolany/server/discovery/application/PublicIdentityQueries.kt), 실제 HTTP 시험은 [PublicIdentityApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/discovery/PublicIdentityApiIntegrationTest.kt)다.

| 단계 | 요구·화면 | API·DTO | DB/API 경계 및 검증 |
| --- | --- | --- | --- |
| B | SOC-001·DISC-003·SHARE-001. About·사진·회원 월·고정 표시 | DIS-009 `GET /v1/identities/{kind}/{identityId}`, `PublicIdentity` | DB-ACC-02 `profile`, CAT-01/05 `publication/discovery_placement`, COM-01/03 `follow/block`, MEM-01/03/04/07/08의 검증 사실. 같은 UUID의 두 신원, Block/Unblock, 실제 Profile Save, 무료·Member/Friend·이력 미상·연속/끊긴 구간·grace·철회·sandbox 제외·저장소 장애를 검증. |
| C | SOC-001·WRITE-007·DISC-003. 고정 글, 공개/본인 Unlisted, Drafts 별도 | DIS-010 `GET …/stories`, `Page<StoryCard> + pinnedIds` | CNT-03/04 `story/published_revision`, CAT-05 고정 및 카탈로그. 공통 `StoryCards`로 본문·관련 카드 표시와 일치. 현재 접근·타인/Publication Unlisted 거절·정렬 동률·페이지 간 고정 ID·철회와 범위별 cursor를 검증. |
| D | SOC-001·LIST-005/006. 공개 목록 카드·스토리 수·저장 버튼 | DIS-011 `GET …/lists`, `Page<List>` | LIB-01/02/03 `story_list/list_item/saved_list`와 CAT-05. `ListQueries.project`의 public 투영. writer/Publication 소유 XOR·Reading/private/삭제 제외·itemCount/저장 버전/epoch·공개 철회/재공개/삭제·Block을 검증. |
| E | SOC-001/002. Following 디렉터리와 조회자 Follow 버튼 | DIS-012 `GET …/relationships`, `Page<Recommendation>` | COM-01 `follow`와 ACC/CAT 공개 표시. 활성 reverse/forward 관계, catalog position→미배치 followedAt→typed key. 조회 대상의 이메일/버전은 공개 조회 SQL에서 선택하지 않는다. viewer 버튼 상태만 별도 조회하여 계정 격리·타인의 이메일 변경 뒤 cursor 유지·동률·빈 Publication Following 검증. |

### 구현 선택

- 읽기 전용 REPEATABLE READ 1회에서 대상·권한·표시·집계를 읽고 기존 `SnapshotPages`의 HMAC cursor에 해당 query 문맥과 후보 fingerprint를 묶는다. 맞지 않는 문맥은 400, 유효 cursor 뒤 결과 변경은 409/reload, 현재 접근 철회는 권한 오류를 먼저 적용한다. 요청 간 DB 거래는 유지하지 않는다. `snapshot`은 이미 받은 응답을 회수하는 기능을 제공하지 않는다.
- 고정 목록의 화면 표시는 현재 public이며 소유자/소속이 맞고 접근 가능한 대상만 포함한다. unlisted는 소유한 writer만 접근하고 고정 공개 ID와 섞지 않는다. 작성 글은 발행 시각 DESC NULLS LAST와 UUID, 보관 카탈로그는 position, 미배치 보관 글은 안정 UUID 순으로 둔다. topic 관계에는 global catalog 슬롯이 없으므로 관계 시각 안정 순서를 사용한다. 기존 DDL의 배치 matrix 안에서 처리한다.
- 실제 상태에 필요한 SQL을 소유 모듈에 두고 discovery는 공개 계약으로 조율한다. scope별 후보는 일괄 조회하며 카드 본문 전문과 목록 메모 전문을 읽지 않는다. 첫 재현 데이터 규모에서 기존 전체 후보 digest를 재사용한다. 더 큰 재현 자료의 실행 계획, page revision과 색인은 실제 계측 근거가 확보되면 검토한다.
- 공개 회원 port의 기존 제품 구현은 없었고 확정된 원본 표는 존재했다. [PublicMemberships](../BE/src/main/kotlin/com/kostolany/server/membership/application/PublicMemberships.kt)와 [읽기 저장소](../BE/src/main/kotlin/com/kostolany/server/membership/infrastructure/PublicMembershipRepository.kt)만 추가했다. production으로 검증된 구독·항목·상품·거래 소유권, 현재 시각/종료·grace·철회 경계를 적용한다. 검증된 활동 구간의 합집합과 연속 이력 근거로 UTC 시작 월을 계산하며 그 직전까지의 검증 근거가 없으면 null이다. 동일 소유·상품 조건이 확인된 검증 거래가 현재 항목의 미상 시작을 입증할 수 있다. 현재 유효한 검증 근거는 새 거래 미확정이나 갱신 관측 오류로 지우지 않는다. 현재 자격을 확인할 수 없으면 503이다. 구매·복원·재검증·갱신 및 실제 공급자 검증은 후속이다.

## F~G. 검증과 별도 재검토

- 원본 Profile Save·사진 준비 이전, Block/Unblock·Follow/Unfollow·이메일 설정, 목록 생성·저장·공개 철회·삭제와 직접 연결했다. 어노테이션 확인만으로 읽기 정합성을 판정하지 않고 실제 JDBC 진입점을 latch로 멈춘 두 요청에서 별도 연결의 commit 전/후 응답·후속 cursor·최종 DB 상태를 대조했다. 읽기 시험에는 writer/actor 배타 잠금을 요구하지 않는다.
- 기존 60개 API 시험과 연결한 라우트 등록/중복 검사, 새 제품 경로와 공개 스키마 [검사기](../BE/validation/public-identity-contract.cjs)를 실행했다. 성능 근거는 검사 결과에 적은 최대 페이지의 실제 query 횟수/응답 바이트 범위다. PostgreSQL SELECT 권한 오류로 실제 빈 페이지와 장애를 구분하고 전후 업무 행 fingerprint를 비교했다.
- API-SPEC-001/SEC-001/LIST-001/COMPAT-001은 위 요구 추적·제품 입력·OpenAPI 반례·현재 권한과 동기화 시험, BE-ARCH-001/SEC-001/QUERY-001·BE-TX-001/004는 공개 포트·실제 proxy·독립 연결과 쿼리 수·architectureTest에 연결했다. BE-DOC-001은 Kotlin 선언 바로 위 KDoc과 정적 검사로 확인한다. DB-MODEL-001/MIG-001·QLT-TEST-002/GATE-001은 기존 원본·전용 일반PG·네 migration/주석 gate를 따른다.

### 현재 실행 기록

명령 위치는 저장소 `BE/`다. 고정 Corretto 21.0.5·Gradle Wrapper 8.14.3·Docker Client/Engine 28.5.1을 사용했다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 적용했다. 기존 `postgres:17.12-bookworm` 이미지의 SHA-256은 `1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다.

| 실행 | 2026-12-11 UTC | 종료 및 조치 |
| --- | --- | --- |
| B-01, B-02 | 02:14:49~02:15:25 / 02:16:11~02:17:08 | 각각 1. 시험 클래스패스의 아키텍처 반례 Controller가 전체 스캔에 포함됐다. 두 번째 시도의 제외 필터도 시작 클래스의 재스캔 때문에 실패했다. 실제 제품 모듈을 명시해서 스캔하고 부분 회귀는 기존 discovery 빈만 가져오도록 정리했다. |
| B-03, B-04 | 02:17:30~02:18:08 / 02:18:28~02:19:03 | 1→0. 무효 JWT의 기대값을 `AUTH_INVALID`로 교정하고 Block fixture를 제품 명령으로 교체했다. 회원 fixture의 UTC를 명시하고, 현재 Member 연속 구간과 끊긴 과거 Friend 구간을 구분했다. B-04 HTTP/PG 5개 통과. |
| C-01, C-02 | 02:21:06~02:21:39 / 02:21:57~02:22:43 | 1→0. 글 정렬의 배치 근거에 구체 타입을 사용하고 보관 집계 fixture를 원본 타입과 맞췄다. C-02 누적 7개 통과. |
| D-01, E-01 | 02:23:47~02:24:37 / 02:26:13~02:26:49 | 각각 0. 누적 9개·11개 통과. |
| F-01, F-02 | 02:28:36~02:28:51 / 02:29:16~02:29:34 | 각각 1. ktlint가 import 그룹·표현식/인자 줄바꿈을 거절했다. 해당 포맷을 수정했다. |
| F-03 | 02:29:53~02:30:58 | 0. format·KDoc·아키텍처와 HTTP/PG 17개 통과. 동일 상품 검증 거래로 현재 항목의 누락 시작을 입증하는 분기와 공개 접근의 최소 Block/Follow 조회도 재검증했다. |
| G-01 | 02:31:39.029~02:36:42.965 | 0. 별도 검토에서 다른 API·종류·ID·visibility로의 cursor 이동 및 네 GET body 거절을 보강했다. 전체 Gate 실제 실행. |

B~E 명령은 `./gradlew --no-daemon integrationTest --tests com.kostolany.discovery.PublicIdentityApiIntegrationTest`였다. F는 동일 시험과 `formatCheck koreanDocCheck architectureTest`를 실행했다. G는 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --rerun-tasks`였다.

- G의 actionable task 15개를 모두 실제 실행했다. 단위 71·한글 문서 2·아키텍처 3·통합 503·migration 4·schemaComment 1로 **584개 통과**, 실패·오류·JUnit skip 0이다. 새 공개 신원 실제 HTTP/PG 시험은 18개다. OpenAPI 실제 HTTP 표본 113개·4개 연산을 대조했고 의도적 위반 13개를 거절했다.
- 글 후보 1개와 101개에서 업무 JDBC query는 각각 12회, limit 100 응답은 61,925바이트다. 동일 전용 DB의 runtime 역할에서 대표 조건 EXPLAIN을 수행해 작성자 범위/revision 결합, 공개 목록, 활성 역관계가 각각 기존 `db_cnt_03_ix_1/db_cnt_04_2`, `db_lib_01_ix_3`, `db_com_01_ix_2`를 사용하는 계획을 관찰했다. 측정 범위는 합성 자료의 query 호출·계획이다.
- 전용 DB는 `kostolany_integration_stage7`, 관리 `fixture_admin`, migration `foundation_migration`, runtime `foundation_runtime`, PostgreSQL 17.12·UTF8이었다. 실제 bind `127.0.0.1:55009→5432` 및 전용 볼륨 `/var/lib/postgresql/data`를 inspect로 확인했다. runtime은 app CREATE와 auth USAGE 권한이 없었다. 전용 DB 시작 16·종료 16, 관측 loopback 포트 35개 중 남은 listener 0, Docker 컨테이너·볼륨 0이다. `BE/build/supabase-stage7`은 존재한다. `supabaseTest`는 미실행이며 과거 볼륨 상태는 추정하지 않는다.
- 입력 193개 manifest SHA-256 `da1ebc3d5dda39a0f2789d7eb2ca4bf54363d1604c944e45fa6a65e7efb257db`, 실행 전/후 및 현재 소스 불일치 0. bootJar 재생성, SHA-256 `006d30f89aaa7506046229bc6360b026fe615726e1623766fa2aaa15b9bcc73c`, main/패키지 390개 바이트 일치. 원본 000/010/020/030과 생성 V1~V4는 직전과 해시가 같다. 보호 경로의 OpenAPI·통합 DDL·FE/Web/보관 원본은 Git에서 변경이 없다. 상세 기록은 `BE/build/reports/public-identity-stage7/`의 `G-01/execution.json`, `G-01/runtime-inspect.txt`, `G-01/discovery-explain.txt`, `final-audit.json` 및 단계별 로그에 있다.
- 이번 확인 범위에서 미해결 결함은 발견하지 않았다. 서비스7 제품 HTTP API는 **64/115개**, 잔여 계약 수는 51개다. 이번 변경은 미커밋 작업 트리에 있으며 착수 HEAD와 스테이징은 보존됐다.

<a id="public-identity-rereview-20261211"></a>

## 추가 재검토 및 커밋 인계

시작 HEAD는 `f5685c51e91c300ce48bcc6cd0510917ea505874`이며 스테이징은 비어 있었다. 상속한 변경 28개와 직전 G-01 실행 입력 193개를 확인했고 입력 해시 불일치는 0이었다. DIS-009~012의 typed 신원·직접 접근·Block·조회자 관계·페이지 문맥·기존 API 투영을 상세 계약과 다시 대조했다. 공개 회원 표시는 [MEMBERSHIP_MEDIA의 유효 구간](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement)과 MEM-08의 증명 결속을 기준으로 검토했다.

| 발견 및 수정 | 실제 HTTP/PostgreSQL 회귀 |
| --- | --- |
| 시작이 생략된 현재 항목에서 미래 시작 거래가 날짜 미상으로 취급돼 곧바로 유효한 회원으로 표시됐다. 증명 거래의 알려진 시작과 현재 항목의 종료/철회를 별도로 검사하며 시작 포함·종료 제외 경계를 적용했다. | `reviewMembershipWaitsForVerifiedStart`는 미래 증명 거래가 연결된 항목에서 시작을 생략하거나 과거로 명시해도 유효한 자격이 표시되지 않는지 확인한다. 증명과 항목 모두 시작이 미상이면 검증된 현재 자격의 플래그를 표시하고 시작 월을 null로 유지한다. |
| 구독과 현재 항목의 앱 식별자를 대조했지만 거래의 증명 상품은 공급자·환경이 같으면 다른 앱이어도 결속 검사를 통과했다. 증명 상품의 앱 식별자도 구독과 일치해야 한다. | `reviewMembershipRejectsCrossAppProof`는 동일 계정·구독·공급자·환경에서 증명 상품의 앱만 다를 때 `503 MEMBERSHIP_UNAVAILABLE` 및 `retry=later`를 확인한다. |

`BE/build/reports/public-identity-rereview-20261211/`에 실행 기록을 보관했다. 직전과 같은 고정 JDK·Wrapper·Docker Unix socket·PostgreSQL 17.12와 loopback 전용 환경을 사용했다.

- `repro-01` (UTC 02:40:25.922~02:41:01.431, 종료 1)은 `./gradlew --no-daemon integrationTest --tests com.kostolany.discovery.PublicIdentityApiIntegrationTest`였다. 기존 구현에서 미래 증명 거래가 true를 반환하고 다른 앱 증명 상품이 200을 반환하는 두 실패를 재현했다. 기존 18개는 통과했다.
- `fixed-01` (UTC 02:41:22.907~02:42:12.351, 종료 0)은 `formatCheck koreanDocCheck architectureTest`와 동일 HTTP/PG 시험을 실행했다. 새 회귀를 포함한 20개 모두 통과했다. 이어 증명 시작 검사에 명시된 항목 시작이 있어도 예외를 두지 않는 분기를 보강해 최종 전체 검사에 포함했다.

- `full-01` UTC 02:42:30.909~02:49:47.117, 종료 0. `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --rerun-tasks`의 actionable task 15개를 모두 실행했다. **586개 통과**, 실패·오류·JUnit skip 0이다. 단위 71·한글 KDoc 2·아키텍처 3·통합 505·migration 4·schemaComment 1이다. 공개 신원 실제 HTTP/PG 시험 20개, OpenAPI HTTP 표본 118개와 위반 반례 13개를 확인했다.
- 입력 193개 manifest SHA-256은 `ae7c690d06dfc104278718898b1773474889843c8724b9710ce1505413a3e553`이며 실행 전후 및 현재 소스 불일치는 0이다. 재생성 bootJar SHA-256은 `1c59ba4cc4e40ae0e3911db5ecc5879c69bcffe45372b1e20c7a87b5ac50189d`, main/패키지 390개 클래스의 바이트가 일치한다. 원본 DDL·OpenAPI·생성 V1~V4와 FE/Web/보관 원본을 보존했다.
- 전용 일반 PostgreSQL 시작 16·종료 16, 관측 loopback 포트 35개에 남은 listener 0, Docker 컨테이너·볼륨 0이다. 기존 `BE/build/supabase-stage7`은 존재한다. `supabaseTest`는 미실행이며 실제 프로젝트·공급자·FE/기기 연결은 후속이다.
- 확인 범위에서 추가 미해결 오류를 발견하지 않았다. 제품 HTTP API는 64/115개다. 사용자 요청에 따라 열여덟 번째 묶음 최초 구현과 이번 수정·검증 이력을 단일 로컬 커밋 `feat: add public identity discovery APIs`에 인계한다.

## 실제 연결과 다음 후보

- adapter에서 `(kind, canonical UUID)`와 FE 문자열 alias를 명시 매핑하고 `direction`/`visibility`/`limit`을 cursor 문맥과 함께 유지한다. `COLLECTION_CHANGED`는 첫 페이지부터 재조회하고 인증·계정/탭 세대가 변경되면 늦은 응답을 폐기한다. 200 빈 결과·404 권한/부재·503 재시도를 UI에서 구분한다. 저장 epoch와 현재 공개 itemCount 및 실제 집계/보관 표시 출처도 변환 시 유지한다.
- 실제 연결은 승인된 작가/Publication/Story/List/Topic UUID 및 공개 소개·고정·카탈로그 배치 매핑, 검증된 자격과 시간을 입증하는 실제 공급자 데이터, 별도 Supabase 프로젝트의 권한·migration·Auth 세션·Storage asset 메타데이터와 파일, FE 실제 adapter·iOS/Android 기기 검증이 준비된 시점에 수행한다.
- 다음 구현 후보는 [DIS-005~007 토픽 상세·글·큐레이션 미리보기](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-005)다. 기존 topic·related_topic·topic_curation·StoryList와 CAT-05의 typed 배치, 현재 Block·공개 접근, 원본 화면의 표시 순서를 선행 대조한다. DIS-013 관련 글은 기존 구현 범위이며 DIS-001~003 홈·Explore·검색은 별도 묶음이다.
- 조건부 9행·6사안 CA-P03·MM-P01·MM-U01·NS-U01/02/03을 유지한다. CA-F17/MM-F15는 CA-P03 한 사안이다. 서비스8~10 및 실제 공급자·기기 연결은 남아 있다.

이후 DIS-005~007의 구현과 검증은 [서비스7 열아홉 번째 묶음 기록](BACKEND_TOPIC_DISCOVERY_RESULT.md#topic-discovery-20261211)을 따른다.
