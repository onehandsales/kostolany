# 서비스7 스물한 번째 묶음 · 2026-12-11

<a id="drafts-20261211"></a>

착수 HEAD는 `32a5797e94b37c7d3e7849a5947d08852a8b6691`이었다. 최근 이력은 `32a5797` 홈·Explore·검색, `8409ffb` 토픽 탐색, `7550d2b` 공개 신원, `f5685c5` 신고였다. 작업 트리와 스테이징이 비어 있었고 편집 범위의 상태를 다시 확인했다. 상위·프로젝트·대상 디렉터리에 적용되는 AGENTS.md는 발견하지 못했다. [직전 실행 근거](BACKEND_DISCOVERY_RESULT.md#discovery-rereview-20261211)의 70/115개·611개 통과 수치는 이번 실행과 별개다.

## A. 자료와 수용 경계

- [WRITING 요구](../AGENT/DESIGN/FUNCTIONAL_SPEC/WRITING.md), [작성 API 윤곽](../AGENT/DESIGN/API_OUTLINE/CONTENT_ASSETS.md), [콘텐츠·카탈로그·Asset 상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md), [HTTP 상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md), [DB 상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md) 및 [통합 추적](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)을 대조했다. HTTP 상세의 전송·검증 계약, 고정 통합 DDL/OpenAPI 및 연결되는 계정·카탈로그·Asset·본문 소유 모듈을 적용했다.
- 보관 원본 `Publishing a story/Drafts` 01~03에서 이미지가 포함된 편집기와 Close/Next, 더보기의 Drafts 경로, 목록의 제목과 수정 시각을 확인했다. 상위 흐름 07·08·10에서 편집 이미지, Story preview, topic·Publication·Unlisted 옵션을 확인했다. Changing text format 02~04의 본문 서식·인용·글머리와 Mentioning a user 03~04의 동명이인 후보·삽입된 표시 이름을 원본으로 확인했다. 보관 화면에 재개·직접 삭제·오프라인 충돌과 저장 요청 결과가 수록되어 있지 않다. [Drafts 원본과 분석](<../medium/flows/Home/Publishing a story/Drafts/ANALYSIS.md>) · [작성·발행 분석](<../medium/flows/Home/Publishing a story/ANALYSIS.md>) · [서식 분석](<../medium/flows/Home/Publishing a story/Changing text format/ANALYSIS.md>) · [멘션 분석](<../medium/flows/Home/Publishing a story/Mentioning a user/ANALYSIS.md>) · [토픽 분석](<../medium/flows/Home/Publishing a story/Adding topics/ANALYSIS.md>)
- FE의 목록은 계정과 요청 세대를 확인한다. 프로필의 내 초안과 작성기 메뉴에서 접근한다. 재개가 실패하면 Try again을 표시하고, 성공하면 저장 문서와 옵션을 복원하며 현재 커서와 Undo 이력을 초기화한다. 저장은 600ms debounce 후 직렬화한다. 현재 FE는 변경이 남은 Close·목록 이동과 Publish 확정 시 flush를 호출한다. Next 버튼은 현재 미리보기로 전환하며, Next 전 flush는 기존 서버 연결 계약의 검증 항목이다. 이전 응답·계정 전환·세 가지 저장 실패 이탈 경로의 근거는 FE 코드와 시험이다. [목록](../FE/src/features/editor/DraftsScreen.tsx) · [편집](../FE/src/features/editor/StoryEditorScreen.tsx) · [세션](../FE/src/features/editor/createDraftSession.ts) · [세션 시험](../FE/src/features/editor/draftSession.test.ts) · [모델](../FE/src/features/editor/editorModel.ts) · [Undo](../FE/src/features/editor/editorHistory.ts) · [저장 source](../FE/src/features/editor/draftSource.ts) · [화면 전환](../FE/src/app/navigation/AppNavigator.tsx) · [계정 전환 시험](../FE/src/app/navigation/PublishedLibrarySession.test.tsx)

## B~D. 구현과 추적

| 단계·요구 | 화면 행동과 API | 원본과 검증 |
| --- | --- | --- |
| B · REQ-WRITE-004/007, REQ-SOC-001 | Drafts 목록 → CNT-003 | DB-CNT-01의 본인 editable과 `updated_at DESC,id ASC` → `SimplePageDraftSummary`. 위치를 HMAC으로 계정·limit·정렬에 결속하고 SQL에서 계약 미리보기를 투영한다. `draftListUsesOwnerAndMovingKeyset` |
| C · REQ-WRITE-001~005/007 | 저장 항목 재개 → CNT-004 | DB-CNT-01/02/07/08 → `DraftState`. 저장 문서·옵션·확정 참조를 일관된 읽기 시점에서 대조한다. published는 receipt의 확정 글과 revision을 사용한다. `draftResumeDistinguishesEditableAndPublished` |
| D · REQ-WRITE-001~005/007 | 편집·서식·사진·멘션·옵션 → CNT-005 | DB-CNT-01/02/08, DB-SYS-01과 DB-CAT-01/02/03·DB-AST-01·공개 Profile을 사용한다. 문서 검증, 두 버전, 명령 지문, 현재 원본 검사 및 확정 참조를 실제 HTTP·PG에서 확인한다. `draftSaveVersionsReplayAndTerminal`, `draftSaveVerifiesCurrentReferencesAndPreservesSnapshots`, `draftInputBoundariesAndTransport` |

제품 경로는 [DraftController](../BE/src/main/kotlin/com/kostolany/server/content/api/DraftController.kt) → [DraftQueries](../BE/src/main/kotlin/com/kostolany/server/content/application/DraftQueries.kt)·[DraftCommands](../BE/src/main/kotlin/com/kostolany/server/content/application/DraftCommands.kt) → [DraftRepository](../BE/src/main/kotlin/com/kostolany/server/content/infrastructure/DraftRepository.kt)다. 회귀 근거는 [제품 HTTP 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)과 [OpenAPI 검사기](../BE/validation/draft-contract.cjs)에 있다.

### 설계 선택과 영향

- 목록은 쓰기가 일어나는 동안에도 마지막 정렬 위치 뒤를 이어 읽는다. 오프셋과 전량 snapshot 방식은 각각 위치 밀림과 저장마다 cursor 만료를 일으킨다. 키가 앞쪽으로 이동한 항목은 새로고침으로 다시 읽으며 실제 연결에서 FE가 ID 중복을 제거한다.
- 편집 버전은 Undo를 포함한 문서 편집 순서이고 저장 버전은 서버가 수락한 원자 변경 순서다. 같은 operation은 당시 적용된 저장 버전과 현재 문서 또는 종결 참조를 반환한다. 문서·옵션의 정렬된 객체 키, 원본 문자열과 배열 순서, 대상·계정·기대 버전을 지문에 결속한다.
- 본인 계정→초안 행 또는 신규 PK→선택한 사진의 준비 행→정렬된 카탈로그→이전·새 사진의 합집합→receipt 순서로 확정한다. 신규 PK 경쟁에는 `ON CONFLICT (id) DO NOTHING`을 사용해 충돌 결과를 확인할 수 있고, 0행이면 소유권과 버전으로 분기한다. 초안의 `document_reference` 교체는 Asset 잠금 아래 수행한다. 멘션의 현재 이름이나 이전 문서 snapshot을 사용할 수 있고, 계정 참조는 FK로 확인한다. AppUser의 FOR NO KEY UPDATE는 다른 계정을 가리키는 FK의 KEY SHARE와 함께 사용할 수 있다.
- 사진 원본의 소유자·용도·ready·출처·치수·credit을 확인하고 설명은 당시 문서의 snapshot으로 보존한다. 재개 응답으로 복원한 문서의 확정 참조와 실제 파일 접근의 관계는 후속 AST-004에 연결한다. 실행 중 접근이 철회된 Asset·Publication이 있더라도 동일 명령의 확인은 최신 저장 상태를 반환한다.
- 발행 문서 검증과 동일한 구조·UTF-16 검사를 사용한다. 서버는 제목·본문·링크 텍스트를 바꾸지 않는다. HTTP의 2MiB와 DB JSONB CHECK의 크기 판정을 각 저장 표현에 적용한다.

| 규칙 | 구현과 실행 근거 |
| --- | --- |
| API-SPEC-001, API-SEC-001, API-LIST-001, API-COMPAT-001 | DraftController와 읽기 정책, 명시적 필수·nullable·판별 DTO, signed keyset, 실제 인증·입력·응답과 OpenAPI 반례 |
| API-WRITE-001, BE-TX-001, BE-TX-004 | DraftCommands의 버전·receipt·트랜잭션, PostgreSQL 잠금 관측, 실패 주입과 독립 연결의 결과 확인 |
| BE-ARCH-001, BE-SEC-001, BE-QUERY-001 | content의 저장소 소유, account/catalog/assets 공개 계약, 본인 조건 및 좁은 목록 SQL, 아키텍처 바이트코드 검사와 위반 fixture |
| BE-DOC-001, DB-MODEL-001, DB-MIG-001, DB-DOC-001, QLT-TEST-002 | 한글 KDoc 검사, 기존 DDL·Flyway·스키마 주석, 실제 전용 PostgreSQL 및 실행·자원 증거 |

## E. 연동 인계

FE adapter에서 초안 UUID, 편집 버전과 저장 버전, 첫 송신에서 고정한 operation UUID를 매핑한다. 현재 목록은 mock의 전체 Draft에서 제목을 꺼낸다. 연결 시 CNT-003의 목록 요약을 표시하고 선택한 뒤 CNT-004로 문서와 옵션을 읽는다. 같은 세션의 재송신은 같은 요청을 사용한다. 현재 mock 세션은 JSON.stringify로 문서를 대조한다. DB JSONB의 객체 키 순서와 무관하게 필드 값·배열 순서·원문 문자열을 대조하도록 실제 adapter에서 확인한다. 사용자가 나가거나 계정을 전환하면 이전 결과를 적용하는 경계를 닫는다. 저장 중 후속 입력은 직전 적용과 현재 버전을 확인한 뒤 보내고, 충돌은 입력을 보관한 상태에서 다시 읽고 재확정한다. Close와 Next의 최신 저장 확인, 재개 때 사진의 현재 접근 확인, 실제 기기 복구와 실제 공급자 검증은 연결 단계의 확인 항목이다.

조건부 9행·6사안 CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03을 유지한다. CA-F17과 MM-F15는 같은 CA-P03이다.

### 실행 기록과 별도 재검토

위치는 프로젝트 `BE/`다. Corretto 21.0.5와 Wrapper 8.14.3, Docker Client/Engine 28.5.1, 로컬 소켓 `unix:///Users/jaegeunsong/.docker/run/docker.sock`, 고정 PostgreSQL 이미지 digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`를 사용했다. 승인 플래그와 시험 소유 컨테이너의 명시 종료로 범위를 한정했다. 컨테이너 볼륨의 `/var/lib/postgresql/data`가 전용 데이터 위치다. Spring·JWKS·DB는 loopback 임시 포트에 바인딩했다. 실행별 `execution.json`은 환경, 인수, 시각, 종료 코드, 전후 입력 해시와 JUnit XML을 보존한다.

| 실행 | 2026-12-11 UTC | 명령과 결과 |
| --- | --- | --- |
| `b-list-01` | 04:43:18~04:43:51 | `./gradlew --no-daemon integrationTest --tests com.kostolany.content.DraftApiIntegrationTest`, 종료 0. 목록 시험 1개와 OpenAPI 표본 12개 통과. |
| `c-resume-01` | 04:44:46~04:45:18 | 동일 명령, 종료 0. 목록과 재개 시험 2개 및 표본 20개 통과. |
| `d-format.log` | 저장 첫 구현 뒤 | `formatApply`, 종료 1. 상수 이름 규칙을 수정했다. `d-format-02.log`와 `d-format-03.log`에서 종료 0. |
| `d-save-01` | 04:50:50~04:52:14 | `formatCheck koreanDocCheck architectureTest integrationTest --tests com.kostolany.content.DraftApiIntegrationTest`, 종료 1. 새 content Controller를 제품 검사 허용 모듈에 포함하고 위반 반례를 유지했다. 통합 시험 미실행. |
| `d-save-02` | 04:53:14~04:54:20 | 같은 명령, 종료 1. 통합 10개 중 3개는 fixture의 `publishing_search_key` 누락으로 본 검증 전에 실패했다. DB CHECK에 맞는 자료로 수정했다. |
| `d-save-03` | 04:54:55~04:55:02 | `formatCheck kotlinDocCheck`, 종료 1. 작업명 오기로 시험 미실행. 다음 실행은 `koreanDocCheck`를 사용했다. |
| `d-save-04` | 04:55:08~04:55:59 | D 저장 검사 명령으로 종료 0. 초안 HTTP/PG 시험 10개 통과. 실패·오류·JUnit skip 0. |
| `full-01` | 04:56:11~04:57:39 | `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --rerun-tasks`, 종료 1. 단위 71개 중 기존 읽기 단위 시험 1개 실패. 초안 전송의 최상위 schemaVersion·version 검사가 기존 발행 문서 검증에도 적용된 것이 원인이었다. 읽기 검증의 기존 입구를 복원했으며, 이 실행의 통합·migration·schemaComment는 미실행이다. |
| `e-regress-01` | 04:58:26~04:59:43 | `formatCheck koreanDocCheck test --tests com.kostolany.reading.ReadingPolicyTest integrationTest --tests com.kostolany.content.DraftApiIntegrationTest`, 종료 0. 기존 읽기 단위 6개와 초안 HTTP/PG 10개 통과. 조회 권한을 회수했을 때 목록과 단건은 503을 반환했고 권한 복구 뒤 단건을 다시 확인했다. 실제 HTTP 표본 108개와 위반 반례 98개를 대조했다. |
| `full-02` | 04:59:49~05:05:57 | 전체 검사 재실행, 종료 1. 단위·KDoc·아키텍처 통과. 통합 540개 중 숨김 시험 1개에서 스캔된 새 초안 3경로가 기대 목록에 없어 실패했다. 숨김 시험의 기존 20경로에 실제 세 경로를 추가해 정확한 집합과 중복 검사를 유지했다. 이 실행의 migration·schemaComment는 미실행이다. |
| `full-03` | 05:06:18~05:13:10 | 동일 전체 검사 명령, 종료 0. 실행 작업 15개 모두 재실행. |

- 저장 단계에서 실제 HTTP 105개를 기존 OpenAPI 3개 경로와 대조했다. editable/published 판별과 필수 필드, null·타입 오입력 반례 96개가 검사에서 거절됐다.
- 계정 잠금 뒤의 같은 명령, 서로 다른 쓰기, 두 계정의 같은 PK 최초 저장, 토픽 철회·Asset 변경과 저장, 읽기 거래 중 원본 변경의 대기를 `pg_stat_activity`와 `pg_blocking_pids`로 확인했다. 응답 순서를 근거로 사용하지 않았고 종료와 상태를 독립 연결에서 확인했다.
- receipt 쓰기, 결과 투영, 지연 제약의 commit 실패를 구분해 주입했다. 각 실패 후 기존 문서와 토픽·사진/멘션 참조·receipt의 상태를 직접 대조했다. 응답 본문을 버린 HTTP 저장은 같은 operation으로 결과를 복구했다. 소켓 강제 단절은 별도 시험 범위다.

실행 역할은 전용 DB `kostolany_integration_stage7`에서 확인했다. PostgreSQL 17.12·UTF8을 사용했고 관측 시 DB 매핑은 `127.0.0.1:55015→5432`였다. 관리 역할은 `fixture_admin`이다. `foundation_migration`은 전용 DB CREATE 권한을 가졌고, `foundation_runtime`은 app USAGE·초안 SELECT/INSERT/UPDATE·참조 DELETE를 확인했다. 실행 역할의 app CREATE와 auth USAGE는 없었다.

### 최종 판정

- 제품 경로는 73/115개다. 전체 실행에서 기존 70개 API와 추가 초안 3개를 회귀했다. 단위 71·KDoc 2·아키텍처 3·통합 540·migration 4·schemaComment 1로 총 621개를 실제 재실행했다. 실패·오류·JUnit skip은 각각 0개다. Gradle 설정 검사기의 `SKIPPED` 및 소스가 비어 있는 `NO-SOURCE`는 JUnit과 별개다. 기존 K1 검사기 사용 중단 예정 경고를 확인했다.
- 제품 Spring HTTP 표본 108개가 기존 OpenAPI의 초안 경로 3개와 editable/published 판별을 충족했다. 의도적으로 만든 위반 사례 98개는 모두 거절됐다. `node --check BE/validation/draft-contract.cjs`와 `git diff --check`도 통과했다.
- 실행 입력 207개 묶음 SHA-256은 `68d9bf7a6e8e5a48e06c2089b62e5a84ae3fb863ea7870940bad048f7209aa8b`다. 실행 전후와 현재 작업 트리의 입력 해시가 일치했다. `bootJar` SHA-256은 `9fb204fe5b5477b4f5118a60edf201c77cc5620e0a5e54b573c43c6cb6039f35`이며 제품 클래스 444개가 JAR와 바이트 일치했다. 원본 DDL과 V1~V4 해시는 직전 근거와 일치했고, 패키지 내 V1~V4를 빌드 산출물과 대조했다.
- 초안 시험의 실제 주소는 DB `127.0.0.1:55018`, Spring `127.0.0.1:53923`, JWKS `127.0.0.1:53914`였다. DB 17개를 모두 종료했고 관측 포트 38개에 열린 리스너가 없었다. 최종 로컬 Docker 컨테이너·볼륨은 각각 0개였다. 기존 `BE/build/supabase-stage7` 디렉터리가 있음을 확인했다.
- HEAD는 착수 기준 커밋이며 스테이징은 비어 있다. FE·Web·보관 medium·DDL·OpenAPI의 Git 변경은 0건이다. 실행·자원·해시 근거는 `BE/build/reports/draft-stage7/full-03/`과 `BE/build/reports/draft-stage7/final-audit.json`에 있다. 발행·Asset의 원격 API·실제 Auth/Storage·기기 검증은 후속 범위다.


<a id="drafts-rereview-20261211"></a>

## 추가 재검토와 커밋 인계 · 2026-12-11

착수 HEAD는 `32a5797e94b37c7d3e7849a5947d08852a8b6691`이다. 작업 트리의 스물한 번째 묶음 21개 경로와 빈 스테이징을 확인했고 직전 실행 입력 207개가 모두 기존 해시와 일치했다. 이번 요청에 따라 초안 묶음과 추가 수정분을 한 로컬 커밋으로 인계한다.

- 콘텐츠·Asset 계약 §5.3과 CNT-005를 다시 대조했다. 초안의 첫 사진 참조를 확정할 때 준비 보호를 `transferred`로 이전해야 한다. 기존 코드는 `document_reference`를 작성한 후 준비 행을 계속 `active`로 남겼다. 문서에서 사진을 뺀 이후에도 남은 준비 보호가 정리 기준에 영향을 줄 수 있었다. 실제 HTTP에서 성공 후 `active` 잔존을 재현했고 별도의 연결이 준비 행을 잠근 상황에서도 쓰기가 대기하지 않는 것을 확인했다. [보호 수명 계약](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md)
- 작성 저장이 선택한 본인 editor 준비를 ID 순으로 먼저 잠근 뒤 카탈로그와 이전·새 Asset을 잠근다. 참조 교체·준비 상태/버전 갱신·receipt는 함께 commit한다. 한 사진의 여러 위치는 같은 준비 행을 한 번 이전한다. 상태를 이미 넘긴 사진이나 같은 명령의 응답을 읽을 때 준비 버전은 다시 오르지 않는다. 문서와 보호 이전의 시각은 관련 잠금 획득 뒤 고정한다. 프로필 사진 저장도 같은 준비 보호 저장소를 사용한다. [초안 저장](../BE/src/main/kotlin/com/kostolany/server/content/application/DraftCommands.kt) · [사진 참조 경계](../BE/src/main/kotlin/com/kostolany/server/assets/application/DraftPhotoReferences.kt) · [준비 보호 저장소](../BE/src/main/kotlin/com/kostolany/server/assets/infrastructure/AssetPreparationRepository.kt)
- 실제 HTTP 회귀 2개를 추가했다. 한 사진을 두 위치에서 참조하는 최초 이전, 동일 명령 재전송과 새 저장, 준비 버전 상한 거절을 검증한다. 지연 commit 실패 뒤 보호·참조·초안·receipt rollback을 확인한다. 준비 행 대기 동안 다음 카탈로그와 Asset 행을 독립 연결에서 `NOWAIT`로 잠가 순서를 확인한다. [회귀 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)

### 이번 재검토 실행

명령 위치는 프로젝트 `BE/`다. Corretto 21.0.5와 Gradle Wrapper 8.14.3, 기존 로컬 Docker Client/Engine 28.5.1 및 `unix:///Users/jaegeunsong/.docker/run/docker.sock`을 사용한다. 고정 PostgreSQL 17.12 이미지와 기존 전용 시험 승인 플래그를 적용하고 시험이 생성한 컨테이너를 명시 종료한다.

| 실행 | 2026-12-11 UTC | 명령과 결과 |
| --- | --- | --- |
| `repro-01` | 05:18:22~05:18:58 | `./gradlew --no-daemon integrationTest`에서 새 회귀 2개만 선택. 종료 1. 사진 보호가 `active`로 남았고 준비 행의 실제 대기가 관측되지 않았다. |
| `fixed-01` | 05:20:09~05:21:11 | `formatCheck koreanDocCheck architectureTest integrationTest` 및 초안·계정 통합 시험 선택. 종료 0, 초안 12개와 계정 26개 통과. 공통 준비 보호 이전을 검증했다. 잠금 규약과 다시 대조해 준비를 카탈로그보다 앞에서 잠그도록 조정했다. |
| `fixed-02` | 05:21:49~05:38:17 | `formatCheck koreanDocCheck architectureTest integrationTest` 및 초안·계정 통합 시험 선택. 종료 0, 초안 12개와 계정 26개 통과. 준비 행 대기 중 카탈로그·Asset의 후속 잠금이 미획득 상태인 것을 독립 연결로 검증했다. |
| `rereview/full-01` | 05:38:25~05:52:43 | `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --rerun-tasks`, 종료 0. 실행 작업 15개 모두 재실행. |

- 단위 71·KDoc 2·아키텍처 3·실제 HTTP/PostgreSQL 통합 542·migration 4·schemaComment 1로 총 623개가 통과했다. 실패·오류·JUnit skip은 각각 0개다. 초안 실제 HTTP 표본 114개와 기존 OpenAPI를 대조했고, 위반 반례 114개를 모두 거절했다.
- 실행 전후 및 커밋 직전 입력 209개가 일치했다. 입력 매니페스트 SHA-256은 `e162de8082c64522ba4935ac46111945181f6885241f50a813c22a05a5a5645a`다. 재생성한 `bootJar` SHA-256은 `6c17b676ab38ce3d509a66bb17b0bbb6183efda61499c96aee53894af87a5b48`이며 제품 클래스 447개가 패키지와 바이트 일치했다. 원본 DDL 및 Flyway V1~V4 해시는 직전 근거와 일치했다. FE·Web·보관 medium·통합 OpenAPI에도 변경이 없다.
- 전용 PostgreSQL 17.12·UTF8을 `127.0.0.1:55037`에서 관측했다. `kostolany_integration_stage7`의 migration 역할은 DB CREATE, runtime 역할은 app USAGE·초안 읽기와 쓰기·참조 삭제 권한을 가졌다. runtime 역할에 app CREATE와 auth USAGE는 없었다. 전용 DB 17개를 모두 종료했고 관측 포트에 남은 리스너가 없었다. 확인한 로컬 엔진의 컨테이너·볼륨은 각각 0개였고 기존 `BE/build/supabase-stage7` 디렉터리는 남아 있다. 이번 검증은 일반 PostgreSQL과 통제된 로컬 Auth/JWKS에서 수행했다. 실제 Auth·Storage·FE·기기 연결은 후속 범위다.
- 실행 정보·JUnit XML은 `BE/build/reports/draft-stage7/rereview/full-01/`에, 입력·JAR·DDL·자원 최종 대조는 같은 재검토 디렉터리의 `final-audit.json`에 있다.

<a id="draft-list-query-cost-20261211"></a>

## CNT-003 조회 비용 보완 · 2026-12-11

착수 HEAD는 `3d2234e406c954b5231328d1c1bb46969fe4e7c9`였으며 작업 트리와 스테이징은 비어 있었다. 최근 제품 이력은 `3d2234e` 초안, `32a5797` 홈·Explore·검색, `8409ffb` 토픽 탐색, `7550d2b` 공개 신원이었다. 앞선 전체 검사 623개는 해당 커밋의 근거다.

### 계약·측정 범위

- `REQ-WRITE-004/007` → 본인 Drafts 목록의 제목·수정 시각 → `GET /v1/me/drafts`의 `SimplePageDraftSummary` → `DB-CNT-01 app.draft` → [DraftQueries](../BE/src/main/kotlin/com/kostolany/server/content/application/DraftQueries.kt)와 [DraftRepository](../BE/src/main/kotlin/com/kostolany/server/content/infrastructure/DraftRepository.kt) → [HTTP/PostgreSQL 비용 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)으로 연결했다. Drafts 보관 화면 `03_sc_c020fbe7604a43569b5bf77da2725119.png`에서 제목·수정 시각을 다시 확인했다. 현재 FE mock의 본인 목록 및 저장 원본과 서버 요약·keyset 페이지의 대응은 기존 인계를 유지한다. [HTTP 상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-cnt-003) · [FE 목록](../FE/src/features/editor/DraftsScreen.tsx) · [보관 분석](<../medium/flows/Home/Publishing a story/Drafts/ANALYSIS.md>)
- `BE-QUERY-001`·`NFR-008`은 실제 요청의 SQL 횟수·응답 바이트와 측정 범위로, `DB-INDEX-001`·`CA-AC12`는 실제 SQL의 실행 계획·필터·버퍼와 기존 편집 가능 초안 부분 인덱스로 확인한다. `API-LIST-001`은 본인/타 계정, limit 결속, 동률 순서, 수정 시각으로 이동한 항목의 새로고침, 마지막 cursor, 미리보기와 연결한다. [BE 조회 규칙](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md#be-query-001--조회-비용과-응답-경계) · [DB 인덱스 규칙](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md#db-index-001--조회-근거가-있는-인덱스와-집계)
- 기존 `ReadingJdbcObservation`의 실제 JDBC 호출에 연결했다. HTTP가 완료한 계정 조회와 목록 조회를 세고 목록 SQL과 동일 바인딩을 메모리에서 받아 runtime 역할의 별도 연결로 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`을 실행한다. 응답 바이트는 HTTP 본문의 UTF-8 길이이며 헤더·프레이밍은 제외한다. DB 프로토콜의 거래 제어·커넥션 초기화는 JDBC 업무 조회 횟수에서 제외한다. 계획은 각 HTTP 뒤 동일 데이터에서 1회 실행했고 독립 연결의 계획 수치로 기록한다. 전체 조회 전후에는 초안·문서 참조·저장 receipt·발행 receipt 지문을 비교한다.
- 합성 계정 7개에 편집 가능 초안 7,190개와 발행 종결 1개를 넣었다. 빈 계정 1개, 소량 계정 3건, 대상 계정 1,043건, 다른 계정 4개에 각 1,536건이다. 대상의 같은 millisecond 수정 시각 700건은 ID 조건이 늦은 페이지에서 실제로 어느 범위를 읽는지 보기 위한 집중 사례다. 일반 본문은 반복된 한글·보조 평면 이모지 등을 포함한 48·1,024·8,192 code point이며 장문은 대상 계정에만 만들었다. 사진 표식·문서 참조가 있는 별도 행과 실제 발행 receipt를 갖는 종결 행을 준비했다. 제약을 적용한 상태에서 적재하고 `ANALYZE app.draft`·`ANALYZE app.app_user` 뒤 단일 HTTP 클라이언트로 순차 측정했다.

### 재현과 변경

변경 전 첫 페이지는 대상 계정의 `db_cnt_01_ix_1` 범위를 사용했다. 대상의 첫 페이지 1·20·100개와 후속 페이지까지 모두 계정 조회 1회와 목록 조회 1회였다. 700건을 읽은 뒤의 cursor는 인덱스에서 `updated_at <= 경계`까지만 조건으로 사용했다. 이미 반환된 동률 행 579개를 필터에서 제거하면서 101개를 읽어 100개를 응답했고 공유 버퍼 적중은 45개였다. 동률이 적은 후속 구간의 제거 행은 3개였다. 소량 3건의 별도 정렬은 작은 입력에서 관측한 계획으로 기록했다.

후속 페이지에서 `(updated_at = 경계 AND id > 경계 ID)`와 `(updated_at < 경계)`를 한 SQL의 서로 겹치지 않는 범위로 읽는다. 각 범위는 동일한 본인·편집 가능 조건과 순서로 `limit + 1`까지만 후보를 공급하고 최종 정렬·행 한도를 원래와 같게 적용한다. 두 범위는 기존 인덱스의 탐색 조건으로 표현할 수 있다. 인덱스를 추가하거나 정렬 키·cursor 형식을 바꿀 경우의 마이그레이션·캐시 이행 비용을 피했다. 후보 범위별 탐색이 추가될 수 있어 동률이 적은 후속 구간도 같은 자료로 비교했다. [제품 SQL](../BE/src/main/kotlin/com/kostolany/server/content/infrastructure/DraftRepository.kt)

### 측정 결과

계정별로 초안 UUID가 모여 있던 최초 자료의 전후 대조다. 각 성공 요청의 JDBC 조회는 모두 계정 1회·목록 1회였다. 동일 응답 본문 바이트, 전후 공유 버퍼 적중과 필터 제거 행을 아래에 기록한다. 버퍼 디스크 읽기는 이 실행에서 모두 0이었다.

| 요청 | 응답 항목 | 본문 B | 공유 버퍼 적중 전→후 | 필터 제거 행 전→후 |
| --- | ---: | ---: | ---: | ---: |
| 빈 계정 기본 | 0 | 30 | 2→2 | 0→0 |
| 소량 계정 기본 | 3 | 1,214 | 9→9 | 0→0 |
| 첫 1개 | 1 | 2,313 | 4→4 | 0→0 |
| 첫 기본 20개 | 20 | 11,956 | 5→5 | 0→0 |
| 첫 최대 100개 | 100 | 54,276 | 10→10 | 0→0 |
| 100건 뒤 | 100 | 53,245 | 9→12 | 3→0 |
| 700건 뒤, 다수 동률 중간 | 100 | 53,777 | 45→12 | 579→0 |
| 900건 뒤 | 100 | 53,245 | 9→12 | 3→0 |
| 1,000건 뒤, 마지막 | 43 | 22,995 | 6→8 | 3→0 |

수정 뒤 동률 구간에서 `Merge Append`가 두 범위의 순서를 합쳤다. 오래된 범위에는 `db_cnt_01_ix_1`, 이 자료의 밀집 동률 범위에는 UUID 기본 키 인덱스와 한 범위의 정렬을 선택했다. 작은 동률 범위에는 bitmap 탐색과 정렬도 관측했다. 첫 페이지는 같은 부분 인덱스를 썼고, 후속 페이지의 범위 탐색으로 동률이 적을 때 버퍼 적중이 2~3개 늘었다. 수정 전후 한 번씩 관측한 DB 실행 시간은 700건 뒤에서 1.336→1.039ms였다. 응답 지연이나 운영 p95 산출에는 사용하지 않는다.

기본 키 인덱스 선택이 계정별 UUID 배치에 기대는지 추가 검토했다. 각 계정의 UUID가 동일한 순서 범위 안에 섞이도록 합성 자료만 수정하고, 같은 크기와 수정 시각 분포에서 제품 SQL을 다시 실행했다. 이 자료에서 700건 뒤 동률 범위는 `db_cnt_01_ix_1`에 `author_id = … AND updated_at = … AND id > …`를 모두 넣어 101개를 읽었다. 이전 시각 범위도 같은 부분 인덱스를 사용해 합치기용 다음 후보 1개를 읽었다. 총 공유 버퍼 적중 12·디스크 읽기 0·필터 제거 행 0, DB 실행 시간 0.693ms였다. HTTP 100개·53,777B와 총 SQL 2회는 동일했다. 11페이지를 돌며 본인 1,043건의 ID 순서를 모두 대조했고 업무 원본·참조·receipt 지문이 GET 전후 같았다. 수정 전후 부분 인덱스의 실측 크기는 각 581,632B와 655,360B였고 UUID를 섞은 자료에서는 647,168B였다. 별도 적재와 인덱스 페이지 배치에 따른 관측치이며, 이번 변경의 인덱스 정의·유지 비용 추가는 없다.

### 실행 기록

작업 위치 `BE/`, 호스트 macOS 26.7.3 arm64, Corretto 21.0.5.11.1, Gradle Wrapper 8.14.3, Docker Client/Engine 28.5.1 linux/arm64, `unix:///Users/jaegeunsong/.docker/run/docker.sock`을 사용했다. 고정 `docker.io/library/postgres:17.12-bookworm` manifest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. 전용 DB `kostolany_integration_stage7`는 PostgreSQL 17.12·UTF8이며 컨테이너 데이터 위치는 `/var/lib/postgresql/data`다. `fixture_admin`은 합성 자료 준비와 통계 수집에, `foundation_runtime`은 제품 조회와 계획 검증에 사용했다. runtime의 초안 SELECT 권한은 있었고 app CREATE·auth USAGE 권한은 없었다. 승인 변수를 설정하고 자신의 DB만 `close`하는 기존 시험 환경을 사용했다.

| 실행 | 2026-12-11 UTC | 명령과 판정 |
| --- | --- | --- |
| `baseline` | 06:26:15~06:26:51 | `./gradlew --no-daemon formatCheck koreanDocCheck integrationTest --tests com.kostolany.content.DraftApiIntegrationTest.draftListMeasuresProductionQueryAcrossPages`, 종료 1. 포맷 문제로 DB 시험 미실행. 해당 줄바꿈을 수정했다. |
| `baseline-02` | 06:27:27~06:32:17 | 같은 명령, 종료 1. 긴 본문으로 주변 계정까지 적재하는 도중 전용 DB의 합성 자료 INSERT를 취소했다. 포맷·KDoc 통과, 요청과 계획은 미측정이다. 행 수·동률 그룹을 유지하고 긴 본문을 대상 계정에 제한했다. DB `127.0.0.1:55000` 종료. |
| `baseline-03` | 06:32:42~06:34:20 | 같은 명령, 종료 0. 수정 전 제품 SQL로 측정 시험 1개와 KDoc 검사 2개 통과. DB `127.0.0.1:55001`, Spring `127.0.0.1:54857`, JWKS `127.0.0.1:54846`. |
| `range-01` | 06:35:14~06:40:22 | `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test bootJar integrationTest`에서 `DraftApiIntegrationTest`, `ReadingApiIntegrationTest`, `PublicIdentityApiIntegrationTest` 선택. 종료 0. 단위 71·KDoc 2·아키텍처 3·통합 92개로 168개 통과. 초안 HTTP 표본 131개 및 위반 반례 144개를 대조했다. |
| `interleaved-01` | 06:40:54~06:43:03 | `./gradlew --no-daemon formatCheck koreanDocCheck integrationTest`에서 초안 측정과 `LibraryApiIntegrationTest.moderationHiddenBatchPlanAndBound` 선택. 두 시험 메서드와 포맷·KDoc은 통과했다. 목록 클래스의 종료 검사에서 전체 클래스가 공급하는 `API-LIB-001` 표본이 없어 작업 종료 1. 초안은 HTTP 표본 17개와 위반 반례 30개를 대조했다. 초안 DB `127.0.0.1:55006`, Spring `127.0.0.1:57320`, JWKS `127.0.0.1:57293`. |
| `library-01` | 06:43:14~06:50:19 | `./gradlew --no-daemon integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`, 종료 0. 클래스 전체 347개 통과, 실제 HTTP 표본 4,703개 및 위반 반례 269개를 대조했다. DB `127.0.0.1:55007`, Spring `127.0.0.1:57402`, Auth/JWKS `127.0.0.1:57391`. |

### 종료 판정

- 수정한 범위의 최종 통합 실행과 목록 클래스 전체는 실패·오류·JUnit skip 0건이다. UUID를 섞은 초안 측정 1개도 독립적으로 통과했다. 대상 SQL·시험 관측기·기록을 변경했다. 별도 `migrationTest`·`schemaCommentTest`·전체 `check`는 이번에 재실행하지 않았다. 통합 시험은 새 PostgreSQL에 기존 Flyway V1~V4를 적용했다.
- 최신 실행 입력 203개가 실행 전후와 현재 파일에 일치했다. 입력 매니페스트 SHA-256은 `a34dfc8c26ec4d9a13ffb32d3f273f87ebda2aaf40d605c65555188f2b4a95ad`다. 재생성한 `bootJar` SHA-256은 `ec0ac8b3acbe057655b82ba73a719f9c4623347e94807021c1bdb61069db3ea7`이며 제품 클래스 447개가 패키지와 바이트 일치했다. 원본 DDL, Flyway V1~V4와 패키지 내 SQL의 해시는 직전 기준과 일치했다. OpenAPI·FE·Web·보관 medium의 Git 변경은 없다.
- 시험이 만든 전용 DB 8개를 모두 종료했다. 관측한 임시 포트 26개에 남은 리스너는 없었고 확인한 로컬 엔진의 컨테이너·볼륨은 각각 0개였다. 기존 `BE/build/supabase-stage7` 디렉터리를 확인했다. Supabase 프로젝트·Storage·FE 실연결은 기존 잔여로 유지한다.
- 측정 JSON·JUnit XML·실행 기록은 `BE/build/reports/draft-stage7/query-cost/` 아래의 실행별 디렉터리, 입력·DDL/JAR·자원 대조는 `final-audit.json`에 있다. HEAD와 빈 스테이징을 유지하고 이번 변경은 작업 트리에 둔다.

<a id="draft-query-cost-rereview-20261211"></a>

## CNT-003 추가 재검토와 커밋 인계 · 2026-12-11

착수 HEAD `3d2234e406c954b5231328d1c1bb46969fe4e7c9`와 위 작업의 변경 4개, 빈 스테이징을 다시 확인했다. 추가 재검토에서 보강한 두 Kotlin 시험 파일과 이 기록을 기존 변경에 포함한다.

- `API-LIST-001`과 CNT-003을 대조했다. 커서 조건은 같은 수정 시각의 더 큰 UUID와 더 오래된 시각의 합집합이다. 전역 상위 `limit + 1`개에 포함될 행은 자기 범위에서도 상위 `limit + 1`개 안에 있으므로 각 범위에 한도를 적용해도 결과가 같다. 두 범위의 정렬 키와 소유자·editable 조건을 확인했다. 제품 SQL과 서명 cursor의 형식·문맥은 직전 검증본과 일치한다.
- `QLT-TEST-001`의 순서 경계를 보강했다. 수정 시각 끝 1ms 차이와 역순 UUID로, 한 페이지의 같은 시각 행이 UUID가 더 작은 오래된 행보다 먼저 오고 다음 cursor가 세 번째 페이지까지 이어지는지 실제 HTTP로 확인한다. [추가 회귀 시험](../BE/src/test/kotlin/com/kostolany/content/DraftApiIntegrationTest.kt)
- `BE-QUERY-001`과 `DB-INDEX-001`의 측정 근거를 대조했다. 직전 시험은 JDBC에서 성공한 호출을 셌다. 재검토에서는 같은 요청 구간의 JDBC 시도 횟수도 비교하여 중간 실패가 있으면 성공 횟수에 가려지지 않게 했다. 기존 호출 수 관측기를 재사용하고 활성 관측은 `finally`에서 해제한다.

- `rereview-01`은 `BE/`에서 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test bootJar integrationTest --tests com.kostolany.content.DraftApiIntegrationTest`를 2026-12-11 07:09:37~07:14:54 UTC에 실행해 종료 0이었다. 포맷 검사와 단위 71개·KDoc 2개·아키텍처 3개·초안 HTTP/PostgreSQL 통합 14개가 통과했다. 실패·오류·JUnit skip은 각각 0개다. 실제 초안 HTTP 표본 134개를 대조했고 OpenAPI 위반 반례 150개를 거절했다. 측정 요청 9개는 각각 JDBC 시도 2회·성공 2회였다. 동률 구간 700건 뒤 페이지의 필터 제거 행 0개와 HTTP 본문 53,777B를 다시 확인했다.
- 기존 Corretto 21.0.5·Wrapper 8.14.3과 Docker 28.5.1의 로컬 Unix 소켓·고정 PostgreSQL 17.12 이미지를 사용했다. 실제 DB `127.0.0.1:55000`, Spring `127.0.0.1:49468`, JWKS `127.0.0.1:49432`를 확인했고 전용 컨테이너와 리스너를 모두 종료했다. 확인한 엔진의 컨테이너·볼륨은 0개였으며 `BE/build/supabase-stage7` 디렉터리를 확인했다.
- 실행 입력 203개의 최종 매니페스트 SHA-256은 `1c4ed45ec046e863f21783a776b8560f7d407906f5418a195c1109355b0fe512`이다. `bootJar`는 `UP-TO-DATE`였고 직전 SHA-256 `ec0ac8b3acbe057655b82ba73a719f9c4623347e94807021c1bdb61069db3ea7`와 제품 클래스 447개의 바이트 및 패키지 V1~V4 해시를 대조했다. 원본 DDL·OpenAPI·FE·Web·보관 medium은 기존 커밋 내용과 일치한다. 이번 실행은 직접 변경된 범위와 정적 검사에 한정했고 전체 `check`는 직전 기록을 유지한다.
- 실행 명령·시각·JUnit XML·입력/패키지와 자원 대조는 `BE/build/reports/draft-stage7/query-cost/rereview-01/`에 남겼다. 이번 묶음 4개 파일만 로컬 커밋 대상으로 확정했다.

발행 화면의 공통 토픽 사전·본인 Publication 작성권을 CNT-005의 현재 자격 재검사와 연결한 근거는 [후속 CNT-008·009 결과](BACKEND_PUBLISHING_OPTIONS_RESULT.md#publishing-options-20261211)에 기록한다.
