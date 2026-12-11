# 서비스7 열아홉 번째 묶음 · 토픽 상세·글·큐레이션

<a id="topic-discovery-20261211"></a>

2026-12-11 · 착수 HEAD `7550d2bfd03e0a0f79e90afe61f419b2d03c9071` (`feat: add public identity discovery APIs`). 착수 작업 트리와 스테이징은 비어 있었으며 편집 전 변경 파일을 다시 확인했다. 상위와 변경 경로의 적용 가능한 AGENTS.md는 발견하지 못했다. 기존 제품 64/115개와 586개 검사는 [열여덟 번째 묶음의 재검토 기록](BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-rereview-20261211)에 속한다.

## A. 현재 계약과 재현 근거

- [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md), [F03/F04 재현 범위](MEDIUM_PARITY/SCOPE.md#f03--설명과-설계의-경계), [비교 기준](MEDIUM_PARITY/COMPARISON_BASELINE.md), [서비스6 인계](DB_API_STAGE6_REVIEW.md), [직접 API 상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-dis-005), [공통 DTO와 오류](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/CONTRACTS.md), [DB-CAT-03~07](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md#db-cat-03-apptopic), 통합 DDL·OpenAPI를 기준으로 삼았다.
- 실제 열람한 보관 PNG는 [Life 헤더·칩·글](<../medium/flows/Explore/Topic detail/screens/02_sc_4602e853aca341a697239bc9f55b6da3.png>), [Self Improvement 큐레이션·전체 목록 버튼](<../medium/flows/Explore/Topic detail/Browse curated list/screens/03_sc_974be74d8855401e84cbad9f01dc8e93.png>), [이동한 공개 목록](<../medium/flows/Explore/Topic detail/Browse curated list/screens/04_sc_15a122b14ac84b3d80c37fb84dfae4c7.png>)이다. Life의 Follow와 Self Improvement의 Following은 서로 다른 토픽이다. 토픽 Follow 실행과 추천 0건, 모든 목록 글의 중간 화면·토픽 전환 과정은 [U-F03/F04](MEDIUM_PARITY/UNKNOWN.md#u-f03)의 미확인 기록을 유지한다. 이미지 크기·보관 수치·보이는 카드 수는 표시 근거다.
- [TopicScreen](../FE/src/features/topics/TopicScreen.tsx)과 [TopicProvider](../FE/src/features/topics/TopicProvider.tsx)의 헤더·칩·카드·오류 분기, [Topics 카탈로그](../FE/src/features/topics/data/topicCatalog.ts)·[preview source](../FE/src/features/topics/data/topicPreview.ts)·[토픽 글 원본](../FE/src/features/feed/data/mediumTopicStories.ts), Explore의 [DiscoveryScreen](../FE/src/features/topics/DiscoveryScreen.tsx)·[DiscoveryRow](../FE/src/features/topics/DiscoveryRow.tsx), [FollowControl](../FE/src/features/community/FollowControl.tsx), [PublicListProvider](../FE/src/features/public-lists/PublicListProvider.tsx)·[PublicListScreen](../FE/src/features/public-lists/PublicListScreen.tsx), 토픽 source/관계/탐색 시험을 대조했다. 현재 FE preview는 fixture에서 목록 owner ID와 curator ID의 일치를 가정하고 공통 추천 제외를 적용한다. 제품 DIS-007은 상세 계약에 따라 독립적인 typed 큐레이터와 `listId`를 사용하고 공개 목록의 직접 접근을 적용한다. 이 차이는 실제 연결 단계의 adapter에 반영한다.

## B~D. 요구·DTO·원본·실행 추적

제품 진입점은 [TopicDiscoveryController](../BE/src/main/kotlin/com/kostolany/server/discovery/api/TopicDiscoveryController.kt), 읽기 경계는 [TopicDiscoveryQueries](../BE/src/main/kotlin/com/kostolany/server/discovery/application/TopicDiscoveryQueries.kt), 카탈로그 원본은 [TopicDiscoveryRepository](../BE/src/main/kotlin/com/kostolany/server/catalog/infrastructure/TopicDiscoveryRepository.kt), HTTP·PG 시험은 [PublicIdentityApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/discovery/PublicIdentityApiIntegrationTest.kt)다.

| 단계 | 요구·화면 | API·DTO | 원본 및 검증 |
| --- | --- | --- | --- |
| B | DISC-003·SOC-002, 헤더 수치·관련 칩·큐레이션 | DIS-005 `GET /v1/topics/{topicId}`, `TopicDetail` | CAT-03/04/06/07 `topic/related_topic/curation/topic_curation`, CNT-03/06 `story/story_topic`, COM-01/03 `follow/block`, LIB-01 `story_list`. 동명·비활성·역방향 제외·자기 칩 순서·집계·공개 철회·1MiB 보호를 실제 응답으로 확인한다. |
| C | DISC-003/004·READ-001, 추천 글 목록과 토픽 관심사 | DIS-006 `GET /v1/topics/{topicId}/stories`, `Page<StoryCard>` | CAT-05 `discovery_placement` 및 CNT 카드·COM 필터/반응·LIB 개인 상태. 명시 배치와 태그만 있는 글의 구분, Block/Mute/Hidden/Unlisted, 페이지 문맥과 변경, 기존 카드 일치, 최대 페이지 일괄 질의를 확인한다. |
| D | DISC-003·LIST-006, 캐러셀과 See the full list | DIS-007 `GET /v1/curations/{curationId}`, `Curation` | CAT-05/06 및 LIB-01/02 `story_list/list_item`·ACC/CAT 공개 신원. 현재 목록에 속하는 접근 가능 배치 중 최대 여섯 개와 같은 `listId`의 실제 전체 조회를 대조한다. typed 큐레이터·Unlisted 저자 예외·공개 수명·Remove를 검증한다. |

### 선택과 영향

- **토픽 집계.** 상세의 실제 글 수는 `StoryTopic`에 연결된 현재 공개·발행 Story 중 조회자에게 차단되지 않은 글 수다. 추천용 슬롯과 별도이며 미배치 태그 글도 집계한다. 물리 PK가 같은 Story와 토픽의 중복 소속을 막는다. 팔로워 수는 활성 typed topic Follow의 실제 집계다. 추천 목록의 길이를 헤더 수로 사용하면 배치와 Mute/Hidden에 따라 토픽 집계의 의미가 달라져 제외했다. 보관 숫자는 `referenceDisplay`에 원래 표시 문자열로 남는다.
- **공개 경계.** 토픽 글 목록은 공개 배치에 추천 제외를 적용한다. 큐레이션은 연결 목록의 현재 public·미삭제·소유자 Block, 그리고 공개 목록과 같은 카드별 Block/Unlisted 저자 예외를 적용한다. 최대 여섯 개는 소속과 접근 확인 이후 계산한다. 목록 전체는 원본 LIB-002/003에 위임하며 preview 순서와 목록 순서가 독립적이다.
- **일관성과 비용.** 각 HTTP 조회 하나를 읽기 전용 REPEATABLE READ로 실행한다. 기존 `SnapshotPages`에 계정/guest·토픽·limit과 배치/필터/카드의 근거를 결속한다. `400 INVALID_CURSOR`는 위변조·문맥 오류, `409 COLLECTION_CHANGED/reload`는 유효했던 문맥의 집합 변경, `404 RESOURCE_UNAVAILABLE`은 현재 공개 자원 부재에 적용한다. 요청 간 거래는 보유하지 않는다. 동률 대비 DB ID 보조 키와 첫 배치 기준 중복 제거를 갖췄다. 현 DDL은 같은 슬롯의 동일 position 및 동일 StoryID 배치를 제한한다. 후보·공개 목록 소유자·카드를 일괄 조회하며 큰 실자료의 후보 스캔과 캐시/색인은 실제 실행 계획과 부하 근거가 확보된 후 검토한다.

## E~F. 연결·규칙·검증 기록

| 규칙 | 구현 위치와 실행 근거 |
| --- | --- |
| API-SPEC-001 / API-SEC-001 / API-COMPAT-001 | 요구·보관 흐름 추적, 제품 정책 등록과 선택 인증, 잘못된 입력·공통 오류 응답, 실제 HTTP 및 [OpenAPI 검사기 반례](../BE/validation/public-identity-contract.cjs). |
| API-LIST-001 / BE-TX-001 / BE-TX-004 | TopicDiscoveryQueries의 읽기 거래와 SnapshotPages. 실제 JDBC 진입점 latch에서 독립 연결의 배치·Mute/Hide·공개 범위·구성 commit 전후를 확인한다. 읽기 시험에는 actor 배타 잠금이나 응답 도착 순서를 사용하지 않는다. |
| BE-ARCH-001 / BE-SEC-001 / BE-QUERY-001 / BE-DOC-001 | catalog/content/community/library/reading·collections의 공개 query와 현재 권한을 재사용한다. 아키텍처·한글 KDoc·최대 페이지 JDBC 횟수·응답 제한을 검사한다. |
| DB-MODEL-001 / DB-MIG-001 / DB-DOC-001 / QLT-TEST-002 / QLT-GATE-001 | 기존 원본과 고정 마이그레이션, 전용 일반 PostgreSQL과 통제 Auth/JWKS, migration/schemaComment 및 전체 gate에 연결한다. |

이번 묶음은 읽기만 추가한다. 쓰기 멱등성·공급자 후속 거래 규칙은 해당 명령 구현 시점, FE 상태/계정 수명 규칙은 실제 adapter·기기 연결 시점에 적용한다.

실행 명령은 저장소 `BE/`에서 고정 Corretto 21.0.5·Gradle Wrapper 8.14.3을 사용한다. Docker Client/Engine 28.5.1과 기존 `postgres:17.12-bookworm` 이미지 SHA-256 `1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`를 확인했다. `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 적용하며 시험마다 loopback 임시 포트와 전용 DB를 사용한다.

단계별 로그와 입력 해시는 `BE/build/reports/topic-discovery-stage7/<실행>/`에 있다. 아래 명령은 모두 `./gradlew --no-daemon` 뒤의 인자다. 지정 discovery HTTP 시험은 공통 `--tests com.kostolany.discovery.PublicIdentityApiIntegrationTest`를 썼다.

| 실행 | 2026-12-11 UTC | 명령과 종료 |
| --- | --- | --- |
| `detail-01` | 03:02:48~03:03:28 | 지정 `integrationTest`, 21개 통과, 0 |
| `stories-01` | 03:04:36~03:05:19 | 지정 `integrationTest`, 22개 통과, 0 |
| `curation-01` | 03:07:58~03:08:55 | 지정 `integrationTest`, 23개 통과, 0 |
| `format-01` | 03:10:17~03:10:33 | `formatApply`, 0. 이 실행에서 Kotlin 포맷을 적용했다. 시험은 미실행이다. |
| `connections-01` | 03:10:52~03:12:02 | `formatCheck koreanDocCheck architectureTest`와 지정 `integrationTest`, HTTP/PG 28개 통과, 0. |
| `full-01` | 03:12:07~03:17:30 | `formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --rerun-tasks`, 0. |

- 단계별 재검토에서 공개 목록 접근의 공통 카드 판정을 재사용하고 큐레이션 권한 조회를 ID와 개인 소유자로 줄였다. 실제 HTTP에서 원래 카드·집계와 대조하고 회원/guest, 413, 권한 회수 주입에 따른 장애, GET 전후 업무 행 해시를 재검증했다. 독립 커밋 뒤 구 페이지는 409, 진행 중 큐레이션은 조회를 시작한 snapshot에서 일관되게 완료되고 새 조회는 공개 철회 시 404, 항목 제거 시 공개 상태의 빈 미리보기를 반환했다.
- `connections-01`의 토픽 글은 한 후보와 101후보/100개 페이지에서 각각 JDBC 14회였다. 최대 페이지는 61,910바이트였고 마지막 페이지 한 건은 앞 페이지와 중복되지 않았다. 공급자나 운영 부하 성능 측정은 후속이다.
- 최종 전체 검사는 594개를 실제 재실행했다. 단위 71, 한글 선언 2, 아키텍처 3, 통합 513, migration 4, schemaComment 1이며 실패·오류·JUnit skip은 각각 0이다. Gradle의 Kotlin 플러그인 설정 task `SKIPPED`와 소스 없는 task `NO-SOURCE`는 이 집계와 별개다. 실행 task의 이전 시험 결과를 재사용하지 않았다. 기존 K1 검사기 API의 향후 폐기 경고를 확인했다.
- 기존 공개 신원 포함 실제 HTTP 표본 199개를 7개 OpenAPI 연산과 대조하고 위반 반례 22개를 거절했다. 신규 세 연산 반례는 9개다. 기존 제품 64개와 세 신규 경로를 함께 검사했으며 제품 매핑은 중복 없이 67/115개다. 이번 단계 실행의 실패는 없었다. 기존 묶음의 실패·수정 이력은 기존 기록에 보존한다.
- 최종 실행 입력 197개의 묶음 SHA-256은 `9ae612d90e18579edea0b08f1ea1e0aa9996464e56317090c3566ef77aa0516a`다. 실행 전후·현재 입력 해시 불일치는 0이다. 재생성한 bootJar SHA-256은 `59addd5e794c9d49f8765b98ee4fb95d8f7cc31e6826ae3c516dce103b8429c8`이며 main 400개 클래스가 패키지와 바이트 일치했다. 원본 000/010/020/030과 Flyway V1~V4는 직전 해시와 일치한다. 패키지 안의 V1~V4도 생성본과 같다. OpenAPI·DDL·FE/Web/보관 원본의 Git 변경은 없다. HEAD와 스테이징을 보존했으며 이번 코드는 작업 트리에 있다.
- 최종 discovery 시험의 DB/Spring/JWKS는 각각 `127.0.0.1:55006`, `127.0.0.1:50972`, `127.0.0.1:50963`이었다. 전용 `kostolany_integration_stage7`의 PostgreSQL 17.12·UTF8, bootstrap `fixture_admin`, migration `foundation_migration`, runtime `foundation_runtime`을 확인했다. 별도 전용 컨테이너의 실제 Docker 매핑 `127.0.0.1:55004→5432`와 볼륨 `/var/lib/postgresql/data`를 관측했다. 관리자는 해당 전용 DB에서 역할을 준비했고, migration은 DB CREATE, runtime은 app USAGE·topic SELECT가 있으며 app CREATE·auth USAGE는 없다. 최종 실행 컨테이너 시작/종료 16/16, 관측 포트 35개 중 남은 listener 0, 현재 Docker 컨테이너·볼륨은 0이다.
- `BE/build/supabase-stage7`은 존재한다. `supabaseTest`와 프로젝트·공급자 접속은 이번에 실행하지 않았다. 첫 묶음의 로컬 Supabase 검증은 과거 근거이며 현재 예전 볼륨의 보존 여부나 부재 원인은 판정할 수 없다. 전체 로그·실행 메타데이터·격리 환경·해시는 `full-01/gradle.log`, `full-01/execution.json`, `full-01/runtime-inspect.txt`, `final-audit.json`에 있다.

확인한 구현·검사 범위에서 미해결 결함을 발견하지 않았다. 실제 재현 자료·FE·기기와 공급자 검증은 아래 후속 범위에 있다.

## 실제 연결 후속

- 기존 UI의 문자열 ID를 토픽·큐레이션·글·공개 목록의 canonical UUID에 연결한다. See the full list는 같은 `listId`로 기존 LIB-002/003을 호출하며 owner와 curator를 각각 표시한다. 공개 목록의 직접 접근과 토픽 글의 추천 정책을 각각 적용한다. 보관 숫자와 실제 집계의 화면 표시도 별도 데이터로 유지한다.
- 계정·토픽·탭 전환과 뒤로가기에서 이전 요청 결과를 폐기한다. opaque cursor를 해석하지 않고 목록이 변경되면 첫 페이지부터 갱신한다. Follow·Block·공개 범위·구성 변경 후 캐시를 다시 읽고 빈 결과·접근 불가·재시도 오류를 구분한다.
- 실제 재현 카탈로그의 토픽/방향/슬롯/목록/카드 UUID, 공개 revision과 이미지 bundle/Storage 매핑을 준비한 후 실제 Supabase·Auth/Storage와 FE를 연결하고 기기에서 왕복 흐름을 검증한다. 다음 구현 후보는 DIS-001~003 홈·Explore·검색이며 전역 카탈로그 슬롯·표시 원본·검색 문맥·추천 제외·페이지 계약을 선행 대조한다. CNT-008 발행 토픽 검색과 서비스8~10은 후속이다.
- 조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03을 유지한다. CA-F17/MM-F15는 같은 CA-P03이다.

<a id="topic-discovery-rereview-20261211"></a>

## 추가 재검토 및 커밋 인계

착수 HEAD는 `7550d2bfd03e0a0f79e90afe61f419b2d03c9071`이며 기존 묶음의 미커밋 변경 18개를 인계받았다. 스테이징은 비어 있었고 이전 실행의 입력 해시 197개가 착수 소스와 일치했다. 이전에는 594개 검사를 통과했다. 이번에는 DIS-005~007의 현재 공개 원본·typed 소유권·차단·페이지 기준을 계약과 다시 대조했다.

| 검증 공백 | 추가한 실제 HTTP/PostgreSQL 회귀 |
| --- | --- |
| 상세의 글 수·팔로워 수가 큐레이션 공개 권한과 서로 다른 커밋으로 섞이는지 | `reviewTopicDetailKeepsCountsAndCurationInOneSnapshot`. 실제 JDBC 카운트 직전 읽기를 멈추고, 다른 연결로 글을 Unlisted로 전환하고 실제 Follow·목록 비공개 명령을 커밋한다. 진행 중 응답은 이전 글 수·관계 수·큐레이션 ID를, 후속 응답은 변경한 세 값을 확인한다. |
| 배치가 그대로인 글 공개 철회가 이전 페이지에 반영되는지 | `reviewStoryWithdrawalInvalidatesTopicCursor`. 커서로 다음 카드에 도달한 뒤 그 글만 Unlisted로 변경한다. 예전 커서 409/reload, 새 페이지에서 일반 사용자와 글 작성자의 동일한 공개 결과, 원본 배치 두 건 보존을 확인한다. |
| Publication 목록과 같은 UUID를 쓰는 작가의 차단이 목록과 항목에 각각 적용되는지 | `reviewPublicationCurationSeparatesOwnerFromStoryBlock`. 개인 목록은 접근을 철회하고 Publication 목록은 유지한다. 차단한 작가의 글만 제외되며 같은 목록 ID의 LIB-003 카드와 큐레이션 미리보기가 일치한다. |

제품 코드·OpenAPI·DDL에는 수정할 문제를 발견하지 않았다. 세 회귀를 기존 HTTP 통합 시험에 추가했다. 이 재검토는 실제 공급자·FE·기기 연결이나 다음 탐색 묶음을 포함하지 않는다.

- `BE/`에서 기존 Corretto 21.0.5·Gradle 8.14.3·Docker 28.5.1 환경을 사용했다. `targeted-01`은 03:20:37~03:21:45 UTC에 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest integrationTest --tests com.kostolany.discovery.PublicIdentityApiIntegrationTest`를 실행했다. 종료 0, HTTP/PG 31개가 통과했고 제품 컴파일은 UP-TO-DATE였다.
- `full-01`은 03:22:03~03:27:11 UTC에 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --rerun-tasks`를 실행했다. 종료 0. 단위 71·한글 선언 2·아키텍처 3·통합 516·migration 4·schemaComment 1로 **597개를 실제 재실행했고 실패·오류·JUnit skip은 0**이다. 실제 HTTP 표본 210개를 OpenAPI에 대조했고 위반 반례 22개를 거절했다.
- 실행 입력 197개 SHA-256 `30cde72e5aa407ba03d684c7ee1ab8fbbdee894bd847d86eb954bfaad3143314`, 실행 전후·현재 입력 불일치 0이다. 재생성 bootJar SHA-256 `15787f8d7c3b2b99cac788945519711725f7b2bafdcd6ee874a41074cb682066`. main 400개와 패키지 클래스가 일치하며 이전 패키지의 제품 클래스 400개 해시도 모두 동일하다. V1~V4는 이전 생성본 및 이번 패키지와 일치했다.
- 이번 전용 DB는 PostgreSQL 17.12·UTF8이며 Docker의 실제 loopback 매핑과 runtime 권한을 재확인했다. 최종 실행 컨테이너 시작·종료 16/16, 관측 포트 35개 중 잔여 listener 0, 컨테이너·볼륨 0이다. `BE/build/supabase-stage7`은 존재하며 `supabaseTest`는 미실행이다. 로그와 해시는 `BE/build/reports/topic-discovery-rereview-20261211/`의 단계별 `execution.json`, `full-01/runtime-inspect.txt`, `final-audit.json`에 있다.
- 확인한 범위에서 미해결 결함을 발견하지 않았다. 제품 67/115개와 실제 연결 잔여를 유지한다. 사용자 승인에 따라 최초 구현과 재검토를 단일 로컬 커밋 `feat: add topic discovery and curation APIs`로 인계한다.

후속 [DIS-001~003 홈·Explore·검색 구현 및 검증](BACKEND_DISCOVERY_RESULT.md#discovery-20261211)에서 기존 토픽·큐레이션·카드 계약의 연결 결과를 확인할 수 있다.
