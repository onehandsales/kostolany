# 서비스7 여섯 번째 묶음 — 본문·설명·관련 글

**최신 판정:** [S7-RD10 사용자 요청 재검토](#reading-rereview-20261209)에서 본문 범위/선택 표현·카드 사진 수치 검증을 수정했다. 전체check214개·읽기 HTTP33개·단위6개 통과, bootJar 재생성·현재 클래스 일치를 확인했다. 이전210개/208개와 실패·재실행 이력은 아래에 보존한다.

## 착수와 승인 범위

- 착수: 2026-12-09, HEAD `1cd624e9296d823948903ce4ef3f2fa7009e4552`, 미커밋 변경 없음. 기준 manifest는 `BE/build/reports/reading-20261209/baseline.json`이다.
- A 공통 읽기 의존 → B CNT-001 → C CNT-002 → D DIS-013 → E 연결·검증·인계 순서로 진행한다. 구현·단위별 시험을 마쳤으며 완료 판정은 아래 최종 실행 기록으로 구분한다.
- 제품 API는 이번 3개만 추가한다. GET은 방문·측정·설정·관계·receipt를 쓰지 않는다. FE/Web/medium·DDL V1~V4·보존 Supabase는 수정하지 않는다. Git commit/push와 다음 묶음은 실행하지 않는다.
- 기존 175개 시험은 과거 근거다. 이번 실행 수치는 별도로 기록한다. 조건부 9행·6사안(CA-P03, MM-P01, MM-U01, NS-U01/02/03)은 유지한다.

## 구현 선택과 수용 기준

- `reading` application이 읽기 유스케이스를 조율한다. 기존 community→content 참조는 유지하고 content→community 역방향을 추가하지 않는다. 각 원본은 소유 모듈의 공개 application query로 읽으며 shared에 업무 접근 정책을 넣지 않는다.
- 한 HTTP 조회의 본문/revision/개인 필터/공개 프로필/카드 집계는 PostgreSQL REPEATABLE READ의 첫 SQL snapshot으로 읽는다. 겹친 변경은 진행 중 조회에 섞이지 않고 다음 요청에서 보인다. 읽기에 actor 배타 잠금을 추가하지 않는다. 페이지 간에는 기존 HMAC snapshot digest로 변경을 거절한다.
- 기술 근거(2026-12-09): [PostgreSQL17 transaction isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [Spring6.2.19 Transactional](https://docs.spring.io/spring-framework/docs/6.2.19/javadoc-api/org/springframework/transaction/annotation/Transactional.html). 실제 proxy와 별도 연결의 관측된 잠금 대기로 검증했다.
- written/reference/leveled, SelectionDocument UTF-16·두 LF·비선택 블록, 설명 revision 충돌을 각각 시험한다. memberOnly는 표시이며 Mute/Hidden은 직접 읽기를 금지하지 않는다.
- 관련 글은 명시 story 슬롯만 읽고 기준 글 자체와 현재 개인 추천 제외를 적용한다. 회원 bookmark/viewed와 실제 반응/응답 집계는 persistence에서 읽고 보관 reference 숫자와 분리한다.
- Friend Link는 독립 키와 저장 grant의 MAC/digest/Story 결속만 검증한다. 발급·구매·외부 URL fetch는 구현하지 않는다.

## 환경

- Docker28.5.1, Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`, PostgreSQL17.12-bookworm arm64 image `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7` 확인. 착수 실행 컨테이너 없음.
- 보존 볼륨 `supabase_db_kostolany-stage7`, `supabase_storage_kostolany-stage7`는 그대로 둔다. 신규 설치 전용 supabaseTest는 이번에 재실행하지 않는다.
- 시험 DB/Spring/Auth·JWKS는 loopback 임시 포트이며 각 시험 종료 시 자신이 생성한 서버·연결·컨테이너만 정리한다. 증거/정상 산출물은 `BE/build`에 남긴다.

## A~C 중간 검토·실행

- 초기 compile은 종료0. 첫 KDoc은 통과했으나 architectureTest에서 reading→content.domain 공개 경계 위반1사안(5개 bytecode edge)이 발견되어 integrationTest는 미실행. 선택 DTO/순수 함수를 content.application 공개 계약으로 옮겼다.
- 두 번째 실행에서 architecture3개 통과, 새 HTTP8개 중3개 실패: reference image 필드 수 검사 오류(8→7), repository의 무결성 오류가 Spring exception translation을 거쳐503으로 분류됨(명시500으로 수정), 시험 Block fixture가 존재하지 않는 id 컬럼 사용(복합PK로 수정). Unicode 기대 좌표도 직접 계산하여8 UTF-16으로 수정했다.
- `reading-bc-third.log`: formatApply·실제 Spring HTTP/PG8개 종료0. 본문3종·정책/요약·설명4수준·current profile·인증/입력·Block/Mute·합성 Friend MAC/grant·무결성 오류를 확인했다. 이 중간 수치를 최종 전체 gate로 재사용하지 않는다.
- 이후 D 관련 글 및 실제 집계/개인 상태 읽기를 구현·검증했다. 신규 migration 없음.

## Friend Link 기술 계약

- 기존 표본과 호환되는 wire를 `fl1.<keyId>.<grant UUID 소문자 v4>.<base64url MAC 무패딩>`으로 고정한다. MAC은 기존 LIBRARY_COMMUNITY.md §8의 `friend-link-v1\n<grantUUID>\n<storyUUID>` ASCII bytes에 HMAC-SHA256을 적용한다. 전체 token의 SHA256을 기존 grant.token_digest와 constant-time 비교하고 key_id/story_id를 대조한다. URI를 가져오지 않는다.
- 상위 영역 문서에 이미 정확한 MAC bytes가 정의돼 있다. 하위 파일만 읽고 임시 wire를 구성한 초기 코드를 별도 재검토에서 발견해 기존 계약으로 수정했다(S7-RD03). 신규 제품/직렬화 정책을 확정한 것으로 기록하지 않는다. 후속 SHR-002 발급자도 같은 기존 계약을 소비해야 한다. 키 교체 시 이전 grant를 검증하는 키는 보존해야 하며 운영 폐기/침해대응은 LC-E03 후속이다.
- `app.friend-links.keys.<keyId>`에 Base64 32~64byte 키를 환경/승인된 비밀 경로로 주입한다. 기본 키 없음, 잘못된 키/ID는 안전한 시작 실패. 빈 map은 일반 읽기만 허용하고 token 제공 요청은503으로 실패한다. cursor/JWT 키와 공유하지 않는다. 이후 실제 발급과 수신자 해석은 [SHR-001~003 공유 인계](BACKEND_SHARING_RESULT.md#sharing-implementation-20261213)에 연결한다.
- `app.reading.bundle-keys`는 배포 manifest에서 검증된 ASCII 식별자 집합이며 기본은 빈 집합이다. 합성 키는 시험 설정에만 있다. FE require 경로를 운영 키/URL로 자동 승격하지 않으며 실제 반영 전에 키→앱 배포 파일 매핑/자료 이용 근거를 확인해야 한다.


## A~E 구현과 직접 추적

| 단위·요구 | FE/원본 행동 | API·DTO | 논리 원본 → 실제 테이블 | 구현·직접 시험 |
| --- | --- | --- | --- | --- |
| A/B REQ-READ-001/003/004, WRITE-007, MEM-012, SHARE-003, SOC-006 | ArticleDetailScreen/ReferenceArticleView/WrittenStoryScreen의 세 본문·표시·현재 접근 | CNT-001 StoryRead/StoryBody/SelectionDocument | CNT-03/04/06/08 → story/published_revision/story_topic/document_reference; ACC-02 profile, CAT publication/topic, AST asset | ReadingController→ReadingQueries→PublishedContents, PublicProfiles, ReadingCatalog, ReadingAssets; bReference/bSummary/bWritten/bDirect/bStrict, fAsset/fPublication, gMalformedWritten |
| C REQ-READ-002/003/004 | ExplanationSection/useExplanation/useEntryExplanationPreference의 임시 수준·다음 진입 기본값 분리 | CNT-002 ExplanationRead | CNT-05 level_content, 현재 story revision; reading_preference는 변경하지 않음 | ReadingQueries.explanation, cLeveled/gFriend, eConcurrentRevision |
| D REQ-DISC-003/READ-001 | ReferenceArticleFooter/useRecommendedArticles의 두 슬롯·저장·Viewed·반응 표시 | DIS-013 Page<StoryCard> | discovery_placement(story context), profile/publication, follow/mute/block/hidden_story, clap_contribution/discussion/response, story_list/list_item/reading_history | RelatedStories, StoryInteractions, StoryLibraryStates, dRelated/dActual/dHide/dProfile, fRoot/fConcurrent, gMaximumPage |
| A/B/C SHARE 문맥 | Sharing a story의 Friend Link 표시와 실제 발급 미수록 구분 | 선택 friendLinkToken, 새 발급 endpoint 없음 | SHR-01 friend_link_grant | FriendLinks/FriendGrantRepository; cFriend/gFriend/fMissingFriendKey |
| E 기존 수명 | 숨김/Undo·scope 종료·다른 계정·Block/Mute의 차이 | 기존 COM-004/005/006/007·LIB-023 소비 | 기존 원본·receipt·removal 유지 | dHideUndoMuteBlockAndScopeConnections, fConcurrentHideUndoAndRelatedSnapshot 및 이전20개 API 전체 회귀 |

제품 추가 파일은 `BE/src/main/kotlin/com/kostolany/server/reading/{api,application}`, `content/application/{PublishedContent,SelectionDocument,PublishedDocumentIntegrity}.kt`, `content/infrastructure/PublishedContentRepository.kt`, `sharing/{application,infrastructure}`와 assets/catalog/community/library의 `ReadingAssets`, `ReadingCatalog`, `StoryInteractions`, `StoryLibraryStates` 공개 읽기 및 각각의 JDBC repository다. 기존 제품20개 API 구현 파일은 수정하지 않았다. 새 제품3개만 등록되는 것을 기존20개 포함 실제 Spring handler23개로 확인했다.

시험은 `BE/src/test/kotlin/com/kostolany/reading/{ReadingApiIntegrationTest,ReadingPolicyTest}.kt`와 `BE/validation/reading-contract.cjs`다. 빌드는 입력 해시 대상에 새 검사기·직접 콘텐츠 계약만 추가했고 고정 의존성을 변경하지 않았다. ArchitectureTest의 실제 controller 모듈 목록에 reading을 추가했으며 금지 의존·순환·반례 규칙을 완화하지 않았다.

### FE와 보관 자료의 직접 대조

- FE 실제 경로는 `FE/src/features/` 아래 article의 ArticleDetailScreen/ReferenceArticleView/ReferenceArticleFooter/ExplanationSection/useExplanation/useEntryExplanationPreference/articleSelectionDocument, editor의 WrittenStoryScreen/publishedArticle/publishedSelection/editorModel.documentReaderBlocks, highlights/selectionDocument, recommendations/useRecommendedArticles, moderation/articleModeration이다. 본문 원본과 기존 관련 시험을 대조했다. 정규식 이름 검색만으로 호출 의미를 판단하지 않았다.
- written 줄 배열·사진 U+FFFC·bullet/numbered 파생과 두 LF, reference text/divider/missing/image 순서와 고정 강조, leveled facts와 선택 설명을 구분했다. 정책 원본의 personalPassage=false와 summaryOnly의 subtitle/title 선택 기준을 유지했다. 현재 author 표시 변경은 불변 selection/contentVersion을 바꾸지 않는다.
- 직접 읽은 분석은 `medium/flows/Home/Story detail/ANALYSIS.md`와 Changing display, Responses/Medium policy, Highlighting a phrase, Sharing a story의 관련 분석이다. 과거 분석의 전수 열람 표시는 이번 실행의 전수 열람 근거가 아니다.
- 이번 직접 연 원본 PNG는 Story detail02 `sc_332d5b0923e546fcbf6a8fc613cda6a4`(memberOnly·제목/부제·표시 날짜·Hero/본문·보관 숫자), Story detail07 `sc_92624aea551d44a7bbcf71d7d78aff4c`(More from Jordan·두 카드·저장·표시 숫자), Medium policy02 `sc_063290fab51b4acd913212f85acde70d`(정책 문단과 보관 강조) **3장**이다. 전체 흐름/모든 화면을 열람했다고 판정하지 않는다. 표시 날짜는 캡처일이나 확정 timestamp가 아니다.
- 원본은 메뉴·표시 근거이며 실제 Friend Link 발급/구매·개인 강조 서버 저장·Storage 파일 수신·기기 선택 좌표의 완료 증거가 아니다. 본문 미수록 구간과 실제 빈 배열·summaryOnly를 구분하고 추가 문단/설명을 만들지 않았다.

## 기술 결정과 검토 결과

| ID | 발견·선택과 이유 | 수정·검증·남은 경계 |
| --- | --- | --- |
| S7-RD01 | community→content 기존 방향에 content→community를 추가하면 순환한다. | reading 유스케이스가 공개 query들을 조율한다. 순수 selection 공개 타입을 content.application에 두며 architecture 실제 금지 반례 통과. shared에 개인 권한을 옮기지 않음. |
| S7-RD02 | 한 요청의 current revision·개인 권한·프로필·집계를 READ COMMITTED 여러 SQL로 읽으면 시점이 섞일 수 있다. | REPEATABLE READ를 읽기 유스케이스에만 적용. 첫 SQL 이전에 확정된 상태를 함께 관측하며 진행 중 Block/revision 변경은 다음 요청에서 반영. 실제 pg_locks 대기와 독립 commit을 확인. 응답 전 최신 commit을 항상 재검사한다는 보장은 하지 않음. |
| S7-RD03 | 초기 Friend MAC 구성은 상위 문서의 정확한 계약과 달랐다. | 상위 LIBRARY_COMMUNITY §8의 bytes로 수정, 정상/다른 글/없는 grant/키 교체/잘못된 digest/Block/설명 동시 검증. 일반 읽기는 키 없을 때도 가능하고 token 요청만503 SHARE_KEY_UNAVAILABLE(retry none, Retry-After 없음). 기존503의 구체 코드 선택이며 새 공유 정책이 아님. |
| S7-RD04 | reference 이미지 필드 수와 예외 분류, fixture schema/FK 불일치. | 이미지7필드·무결성500·Block 복합PK·history_story_boundary를 수정. 원본 DDL/제약은 완화하지 않음. |
| S7-RD05 | DB는 EditorDocument 중첩 mark/image/mention 전체 의미를 검증하지 않는다. | PublishedDocumentIntegrity가 범위·surrogate 경계·LF·원문 멘션·http/https 링크·사진 placeholder/unique/한도를 검증. 잘못된 본문은500이며 잘라내거나 정규화하지 않음. reference 50,000 UTF-16 한도와 표시 문자열 타입/길이도 확인. |
| S7-RD06 | 초기 관련 글 조회는 본문 전문까지 가져왔고 지원 수준 조회도 설명 전문을 읽었다. | 카드 전용 metadata/첫 사진 projection, 지원 level 이름 조회, CNT-002 요청 level만 PK 조회로 분리. 본문 body는 CNT-001에서만 읽음. 실제101후보/최대100페이지와 1후보 모두 동일14업무 JDBC query 호출 확인. |
| S7-RD07 | DB가 허용하는 빈 interactionLabels 객체를 referenceCounts로 그대로 투영하면 evidenceRef=null이 계약에 어긋난다. | 빈 보관 집계는 referenceDisplay=null, 실제 claps/rootResponses는 persistence만 사용. owner의 Block 응답 subtree·hidden/deleted roots 필터를 대조. |
| S7-RD08 | 반례 없는 JSON 비교·순차 조회만으로 union/경합을 증명할 수 없다. | 실제 HTTP 표본의3본문 union·null·selection·카드·페이지·오류와17개 작은 형식 반례. revision/Block/profile/Mute/Hide/Undo 변경을 실제 독립 연결과 관측된 SQL 대기로 겹침. |

### 조회 비용과 일관성의 적용 한계

- 공개/개인 카드·본문의 조립은 같은 read-only Spring transaction에서 끝난다. JPA Entity/lazy proxy/외부 SDK/파일 경로를 응답에 넣지 않는다. GET에서 Auth 사용자 network 조회·외부 URL fetch·쓰기 명령을 만들지 않는다.
- related에는 기존 SnapshotPages의 **전체 명시 후보 metadata digest**를 재사용한다. page limit은 기본20/최대100이며 실제 응답은 이 범위를 지킨다. 원본·배치·프로필·집계·개인 저장/조회 상태·필터 변경 시 오래된 cursor는 INVALID_CURSOR 또는 COLLECTION_CHANGED로 거절된다. DB page 일부를 합쳐 total을 추정하지 않는다.
- BE-QUERY-001의 DB에서 페이지 범위만 읽는 지향과는 달리, 기존 digest 계약은 후보 metadata 전체가 필요하다. 명시 슬롯의 일관된 total/변경 거절을 유지하기 위한 현재 구현 선택이다. 본문 전문/N+1은 제거했으나 후보 수에 따른 O(n) digest/metadata 비용은 남는다. 대안은 SQL 집합 digest와 keyset projection 분리이며, 배치 규모/실행 계획·응답 시간 예산이 커질 때 백엔드 읽기 담당이 전환·재검토한다. 임의 후보 상한/캐시/인덱스/운영 SLA를 만들지 않았다. 작은 fixture의 쿼리 수와 EXPLAIN을 운영 성능 보장으로 확대하지 않는다.
- `gMaximumPageUsesBulkQueries`의 계측은 test BeanPostProcessor가 실제 JdbcTemplate에 위임하며 query 호출 수만 센다. SQL 인자/토큰을 저장하지 않는다. 전체 wire protocol/풀 초기화 SQL 수가 아닌 업무 query 수다. 시험 query counter는 제품 jar에 포함하지 않는다.
- 시간대·표시 설정·사진 파일은 표현 좌표를 바꾸지 않는다. DB UTC timestamp와 보관 publishedLabel/null을 구분한다. current revision 변경은 설명409, 현재 본문 무결성 오류는500이며 빈 본문으로 대체하지 않는다.

## 규칙 → 코드 → 근거

| 규칙 | 적용 위치 | 실제 검증·후속 |
| --- | --- | --- |
| ENG-RULE-001/002, ENG-DESIGN-001, QLT-WORK-001/LOOP-001 | 이 기록·새 reading 조율 및 기존 공개 query | 범위/대안/실패 이력, 아래 source 해시·보존 검사. 현재 요청 우선, 과거 RSS/AI·초기 운영자 예시는 제외. |
| BE-ARCH-001/002, BE-KT-002/003 | reading application·소유 모듈 공개 application/JDBC | ArchitectureTest 3개와 금지 의존/순환 자체 반례, 실제 proxy HTTP. repository/Entity 타 모듈 직접 조작 없음. |
| BE-SEC-001, API-SEC-001, DB-AUTH-001 | VerifiedIdentity→AccountAccess, ReadingQueries/RelatedStories/FriendLinks | guest/invalid JWT/service-role/anonymous/미초기화/계정 분리·Block·Friend 결속. 실제 Auth 발급/원격 폐기는 후속. |
| BE-QUERY-001, API-LIST-001, DB-INDEX-001, QLT-OPS-001 | 카드 projection·bulk query·SnapshotPages·reference/실제 집계 | 최대100·101후보·쿼리 수·실제 EXPLAIN, cursor 문맥/변경 거절·조회 실패. 전체 후보 metadata 비용의 조건부 개선은 위에 명시. |
| API-SPEC-001/COMPAT-001, BE-KT-002 | typed DTO·SelectionDocument·PublishedDocumentIntegrity | 기존 OpenAPI HTTP 표본/17반례, written/reference/leveled·UTF-16·revision/level. FE adapter는 후속이며 FE는 미수정. |
| BE-TX-001/002/004, QLT-TEST-001/002 | readOnly+REPEATABLE_READ, 실제 Spring/일반PG | 관측된 잠금 대기·worker 종료·다른 연결 commit, GET 부작용 없음. 이번 신규 쓰기/외부효과 rollback은 N/A; 기존 명령·Spring 원자성은 전체 회귀. |
| BE-TX-003, API-WRITE-001 | 기존 scope/Hidden/관계 receipt 재사용 | 새 GET receipt 없음. 기존 Hide/Undo/scope/Block 실제 소비와 이전 명령 재시도 회귀. 새 범용 엔진 없음. |
| BE-KT-001, BE-DOC-001, QLT-GATE-001/DONE-001 | 기존 Wrapper/toolchain·typed 신규 설정·모든 신규 KDoc | formatCheck/koreanDocCheck와 PSI 자체 반례, 필수 gate·bootJar·입력 manifest. 한글 설명 정확성은 별도 코드 검토. |
| DB-MODEL-001/SCHEMA-001/DOC-001/MIG-001, SB-DB-001 | 기존 V1~V4·runtime 최소 권한·합성 fixture | migrationTest/schemaCommentTest/DatabaseIntegrationTest 재실행. 신규 구조/forward migration 없음. 로컬Supabase는 과거 근거, 배포TLS/pooler/Data API실제설정은 미검증. |
| BE-PIPE-003 | published_revision·level_content 불변 읽기 | 현재 revision 소속/종류/표현 버전. 생성·발행 변경은 미구현이며 BE-PIPE-001/002/004(RSS/AI/worker)는 후속 해당 묶음에서 적용. |
| FRONT_AGENT FE 상태/계약·사용자 수명 | FE 코드 읽기와 변환 인계 | FE 변경 없음. 임시 수준/늦은 응답/취소/OS 선택·파일 접근은 실제 연결 단계에서 검증. |

## 완료 범위와 다음 인계

- 이번은 **3개 제품 GET 구현·격리 검증**이다. 누적23/115 제품 HTTP API와 공통 기반까지이며 서비스7 전체 완료가 아니다. 조건부9행·6사안(CA-P03=CA-F17/MM-F15, MM-P01, MM-U01, NS-U01/02/03)은 불변이다. 서비스1~2 문서 검토,3~4 STATS2조건부,5 조건부 상세,6 조건부 구현 인계를 유지하고8~10은 미착수다.
- 실제 일반PG/Spring과 통제 Auth/JWKS·합성 본문/asset/grant/관계/집계는 이번 시험이다. 첫 묶음의 제한된 로컬Supabase 관리 객체·migration/권한은 과거 별도 근거다. 이번 supabaseTest/실제 프로젝트/Auth발급·Storage파일·OS/기기·운영 성능은 미실행이다.
- 실제 재현용 자료 반영 전에는 안정적 UUID 매핑·본문 종류/coverage·현재 revision/소속·수준 원문·실제 확보 사진/참조·검증된 bundle manifest·명시 추천 두 슬롯·표시 label/evidence를 준비해야 한다. 시험 fixture를 제품 시작 seed로 승격하지 않는다.
- Friend Link 실제 연결 전에는 기존 발급자와 정확한 wire/MAC bytes·grant ID/Story/key_id/digest·독립 키 보관/교체를 맞춰야 한다. 일반 본문 조회는 키가 없어도 가능하다. 키 원문·token·원문 URL은 문서/로그에 남기지 않는다. 실제 발급/구매/Storage AST-004는 후속이다.
- FE 연결 전에 문자열 ID→UUID, 기존 본문 version→`cv1:<revision>:body|level`, body union/nullable/coverage·bundle 해석·UTF-16 selection을 adapter로 맞춘다. explanation은 현재 revisionId를 보내고409에서 본문 재조회, 늦은 응답은 화면 수명별 폐기한다. 계정 기본 수준 저장과 현재 선택을 합치지 않는다. 이번에는 FE에 이 코드를 넣지 않았다.
- 다음 후보는 **목록 조회·저장·Remove/Restore**다. 현재 bootstrap Reading list·카드 읽기·ScopeAccess/명시 종료와 removal 원문 정리를 재사용한다. 다음 승인에서 API_LIBRARY의 정확한 대상 API를 먼저 확정하고 본인/공개 목록 접근, Story 현재 접근·Block, 전체 소속 snapshot/CAS, item incarnation·원래 순서/앞뒤 이웃·note snapshot, 동일 scope Undo/종결·receipt 원자성·동시 제거/복구·목록 삭제 경합을 수용 조건으로 삼는다. 삭제/이력/다운로드/댓글 등을 메뉴에 있다는 이유로 함께 시작하지 않는다.
- 방치 scope worker와 실제 Auth 세션 폐기, 피드/본문 작성·발행/방문 측정/반응·댓글 쓰기는 아직 별도다. card read 검증을 해당 쓰기 구현으로 집계하지 않는다. GET은 readerContext를 발급하지 않고 NS-U02/03 측정을 활성화하지 않는다.


## E 첫 전체 실행·재검토 — 2026-12-09 (208개 이력)

착수 HEAD는 `1cd624e9296d823948903ce4ef3f2fa7009e4552`이며 현재 HEAD도 같다. 첫 전체 실행은 조회 경량화 후 설명 contentVersion 함수의 인자 불일치로 compileKotlin에서 종료1, 시험은 미실행이었다. 함수 계약을 수정한 `full-final.log`는 종료0이다. 실패를 JUnit 통과에 합치지 않는다.

최종 명령의 작업 위치는 저장소 root, `BE/gradlew -p BE`다. 프로세스 범위의 JAVA_HOME은 `/Users/jaegeunsong/Library/Java/JavaVirtualMachines/corretto-21.0.5/Contents/Home`, DOCKER_HOST는 `unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`다. 실제 대상 확인 뒤 사용했으며 전역 설정·도구·이미지를 변경하지 않았다.

```text
BE/gradlew -p BE formatApply formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --console=plain
```

출력은 `BE/build/reports/reading-20261209/full-final.log`에 두었다. 아래 Test task는 **이번 실제 실행**, prepareMigrations/processResources는 원본 불변으로 UP-TO-DATE다. Kotlin의 `checkKotlinGradlePluginConfigurationErrors SKIPPED`는 오류 없음 때 실행하지 않는 plugin 검사이며 JUnit DB skip이 아니다. compileJava/processTestResources 등 NO-SOURCE도 시험 통과 수치에 포함하지 않는다.

| 필수 검사 | 이번 결과 | 시작 UTC·근거 |
| --- | --- | --- |
| formatCheck | 성공 | full-final.log |
| test | 67개 통과·실패/오류/skip0 | 2026-12-09T04:37:02.493998Z |
| koreanDocCheck | 2개 통과·실패/오류/skip0 | 2026-12-09T04:37:13.150191Z |
| architectureTest | 3개 통과·실패/오류/skip0 | 2026-12-09T04:37:15.146685Z |
| integrationTest | 131개 통과·실패/오류/skip0 | 2026-12-09T04:37:18.888451Z |
| migrationTest | 4개 통과·실패/오류/skip0 | 2026-12-09T04:38:17.219329Z |
| schemaCommentTest | 1개 통과·실패/오류/skip0 | 2026-12-09T04:38:27.449316Z |
| check | 성공, JUnit 합계208개 | 필수6 Test task 집계 |
| bootJar | 이번 새 생성 | 아래 해시와 main class 비교 |
| supabaseTest | 이번 미실행 | 보존된 신규 설치 완료 볼륨 초기화하지 않음 |

기존175개와 신규33개(읽기 단위6·제품 HTTP27)를 이번 전체 검사에서 함께 재실행했다. 신규 HTTP 시험은 여러 실제 요청/경합을 포함하므로 요청 표본 수를 JUnit 수와 혼동하지 않는다. 새 HTTP179표본(이번3개 및 기존 직접 소비5개 API 포함), 형식 반례17개 통과다. 기존 각 API suite의 OpenAPI 표본도 전체 regression에서 별도 통과했다.

모든 Test task의 입력 manifest SHA256은 `1b190cb292c17d5554731bd7008854070a215f137d45ee408dfaa52b90b16253`이고 종료 후 대상 파일 재계산 불일치0이다. bootJar SHA256은 `ec3f11602eb918fb4533ec693030cd380336c5635263745fdbaa4890916da151`이며 현재 main class **221개**와 jar bytes가 모두 일치했다. 시험 전용 Application/JdbcObservation/IsolatedDatabase가 제품 class 영역에 없는 것도 확인했다. 의존성 Spring Boot3.5.16/Spring6.2.19/Hibernate6.6.53.Final/JDBC42.7.11/Flyway11.7.2는 그대로다.

### 실패·수정·재실행 이력

- architecture 첫 실패는 공개 layer 위치 위반, B/C의3실패는 image 필드 수·repository 오류 분류·Block fixture였다. d-first의1실패는 읽기 이력 fixture의 경계 FK 누락이었다. 원본 제약을 완화하지 않고 수정했다.
- reading-review-first는 wildcard import로 formatApply가 종료1, 시험 미실행. explicit import 후 단위4/HTTP22 통과했다.
- reading-final-review의25HTTP 중1실패는 키 교체 fixture에서 불일치 digest를 모두0으로 두어 기존 UNIQUE를 위반한 것이다. 서로 다른 불일치 digest로 고쳐 같은 suite25개 통과. 중첩 문서 검토 후 단위6/HTTP26, 비용 검토 후 HTTP27 통과했다.
- cost-review는 당시 컴파일 산출물의 비용 측정 중간 기록이다. 그 뒤 수준 조회를 이름/요청 수준으로 더 좁힌 소스의 최종 근거는 full-final뿐이다. 과거 XML/UP-TO-DATE 수치를 최신 소스 실행으로 사용하지 않는다.
- full-check의 compile 실패는 설명 조회가 카드용 revision projection을 사용하도록 바꾼 뒤 contentVersion(level) 함수 인자 연결을 빠뜨린 것이다. 수정 후 full-final에서 전체 필수 gate·bootJar를 다시 실행했다.
- JVM의 class sharing warning은 기존 시험 instrumentation 경고이며 시험 실패·기기 동작·운영 장애가 아니다. 오류를 숨기거나 통과할 때까지 무작정 반복하지 않았다.

시각은 각 로그 마지막 기록 mtime(UTC)이다. 미기록 초기 시작 시각은 추정하지 않고 최종 task 시작은 위 실제 manifest 시각을 사용한다. 모든 Gradle 명령은 root에서 `BE/gradlew -p BE ... --console=plain`, 동일 JDK/socket/승인 환경으로 실행했다.

| 로그 | 마지막 기록 UTC | 종료 | 실행 범위 |
| --- | --- | --- | --- |
| compile-initial.log | 2026-12-09T04:11:28.359485+00:00 | 0 | formatApply compileKotlin |
| reading-bc-first.log | 2026-12-09T04:13:19.507207+00:00 | 1 | formatApply koreanDocCheck architectureTest integrationTest(읽기 suite) |
| reading-bc-second.log | 2026-12-09T04:14:02.596187+00:00 | 1 | formatApply architectureTest integrationTest(읽기 suite) |
| reading-bc-third.log | 2026-12-09T04:14:48.541153+00:00 | 0 | formatApply integrationTest(읽기 suite) |
| reading-d-first.log | 2026-12-09T04:19:16.042290+00:00 | 1 | formatApply koreanDocCheck architectureTest integrationTest(읽기 suite) |
| reading-d-second.log | 2026-12-09T04:20:20.284037+00:00 | 0 | formatApply integrationTest(읽기 suite) |
| reading-review-first.log | 2026-12-09T04:22:06.016580+00:00 | 1 | formatApply test(ReadingPolicyTest) integrationTest(읽기 suite) |
| reading-review-second.log | 2026-12-09T04:22:47.346538+00:00 | 0 | formatApply test(ReadingPolicyTest) integrationTest(읽기 suite) |
| reading-final-review.log | 2026-12-09T04:29:31.639570+00:00 | 1 | formatApply koreanDocCheck architectureTest test(ReadingPolicyTest) integrationTest(읽기 suite) |
| reading-final-review-fixed.log | 2026-12-09T04:30:17.179967+00:00 | 0 | formatApply integrationTest(읽기 suite) |
| reading-nested-review.log | 2026-12-09T04:32:23.006397+00:00 | 0 | formatApply test(ReadingPolicyTest) integrationTest(읽기 suite) |
| reading-cost-review.log | 2026-12-09T04:33:52.781716+00:00 | 0 | formatApply integrationTest(읽기 suite) |
| full-check.log | 2026-12-09T04:34:40.195580+00:00 | 1 | 필수 gate 전체·bootJar, compile 실패로 후속 미실행 |
| full-final.log | 2026-12-09T04:38:31.515324+00:00 | 0 | 위 최종 전체 명령 |

### 대상·자원·보존

최종 읽기 suite DB는 `127.0.0.1:55011/kostolany_integration_stage7`, PostgreSQL17.12(Debian17.12-1.pgdg12+1)/UTF8였다. container `f37f21c4d5fffcb75dc3905083295a91644b186fb4ee3f9ac626c800e9999d95`, bootstrap fixture_admin·migration foundation_migration·runtime foundation_runtime을 구분했다. Flyway history는 foundation_migration 소유 `app_migrations` schema, 관리 Auth는 일반PG의 합성 auth.users다. 실제 Supabase 관리 Auth 객체를 시험했다고 하지 않는다.

Spring은127.0.0.1:49923, 키 설정 분기 재시작 시50233/50238, Auth/JWKS는127.0.0.1:49915였다. 실제 Tomcat address/localPort·server.port=0을 assertion했다. 최종 현재 조작용 서버가 아니라 **종료된 일회성 시험 주소**다. 각 컨테이너 생성/종료·주소·역할·버전은 `final-execution.json`과 JUnit stdout에 기록했다. Docker ps 실행 컨테이너0, 위 HTTP/JWKS 포트 LISTEN 없음(lsof 종료1=일치 없음), 자신이 만든 전용 DB 종료를 확인했다.

보존 Supabase `kostolany-stage7`의 `BE/build/supabase-stage7`와 DB/Storage 볼륨2개는 정지·보존했다. Docker 내부 위치는 `/var/lib/docker/volumes/supabase_db_kostolany-stage7/_data`, `/var/lib/docker/volumes/supabase_storage_kostolany-stage7/_data`다. 이번에는 해당 자료 정리·초기화·재설치·Docker 전체 종료를 하지 않았다. 신규 build/test/temp만 BE/build에 두고 Git에 포함하지 않는다.

착수 manifest와 대조한 FE/Web/medium·원본 DDL/OpenAPI 변경0, 신규 migration0이다. 기존 사용자 데이터·실제 Supabase·공급자 설정은 접속/변경하지 않았다. 원본 SQL4파일은 전체 migration/schemaComment 시험에서 재적용·검증했고 원본/생성 migration의 외곽 BEGIN/COMMIT 제거 계약과 checksum을 그대로 유지했다.

별도 최종 검토는 실제 계약·원본·최종코드·HTTP/PG 결과·규칙/모듈 경계를 대조했다. 이번 확인 범위의 발견된 미해결 오류는 없으며 위 후보 metadata 비용/실제 자료·공급자·기기 잔여는 남는다. 다음 묶음·커밋·push·배포를 시작하지 않고 보고 후 종료한다.


### 정적 계약·추적 검사

`trace-check.log`/`openapi-check.log`는 root에서 기존 `validate_traceability.py`(Python runpy), `validate_openapi.cjs`(Node require)를 실행한 종료0 기록이다. 자동 저장 위치를 먼저 확인해 **결과 파일의 write만 BE/build/reports/reading-20261209로 전환**했다. 원본 검사기·과거 trace-result/openapi-result를 덮어쓰지 않았다.

- 추적80요구·73테이블·115API·양방향 연결·source63/review15해시·링크/anchor10508개, 오류0. 상세135작성/126검토·조건부9행/6사안을 재확인했다.
- OpenAPI3.0.4, schema256·refs4910·예시279·negative256·review64·assertions12263 통과. OpenAPI SHA256 `483318b75df8b5168bfdaa831d5faac9705b55363876084ee6854d5b910f4218` 불변.
- 검사기가 출력하는 고정 date `2026-12-05`는 이번 실행일이 아니다. 실제 시각은 로그 mtime/최종 실행 artifact로 별도 기록한다. 이 검사는 구조·schema/예시 범위이며 업무 의미·권한·실제 공급자 성공의 대체 근거가 아니다.


<a id="reading-final-review"></a>

## S7-RD09 최종 추가 검증·인계

최종 검증표 대조에서 두 경합을 추가로 직접 확인했다. `eConcurrentExplanationRevisionAndBlock`은 설명 SQL이 실제 대기한 동안 별도 연결에서 revision을 바꾸고 제품 Block API를 확정한다. 진행 중 결과는 같은 과거 snapshot의 설명, 다음 요청은403, Unblock 후에는 오래된 revision에409다. `eConcurrentPlacementAndRelatedSnapshot`은 집계 조회가 실제 대기하는 동안 추천 배치를 추가하여 진행 중 total/items는 원래 후보2개, 다음 요청은3개, 이전 cursor는409인 것을 확인했다.

제품 코드·정책·DDL·OpenAPI는 이 추가 검토에서 변경하지 않았다. 신규 HTTP suite는29개, 순수 단위6개다. `reading-concurrency-final.log`는 해당 HTTP suite 종료0, `full-final-rereview.log`는 **전체check210개(실패/오류/JUnit skip0)·종료0**이다. 변경 없는 전체 검사를 반복한 것이 아니라 새 경합2개를 포함한 최종 필수 gate 실행이다.

최종 명령은 동일 root/JDK/socket/승인 환경의 `BE/gradlew -p BE formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar --console=plain`이다. formatApply는 직전 targeted 실행에서 완료했고 최종 formatCheck도 통과했다. Test6개 task는 모두 이번 실제 실행, compile/main resources/bootJar는 UP-TO-DATE다.

| 검사 | 이번 통과 | 실제 시작 UTC |
| --- | --- | --- |
| test | 67 | 2026-12-09T04:44:41.535807Z |
| koreanDocCheck | 2 | 2026-12-09T04:44:52.531869Z |
| architectureTest | 3 | 2026-12-09T04:44:54.567515Z |
| integrationTest | 133 | 2026-12-09T04:44:57.246138Z |
| migrationTest | 4 | 2026-12-09T04:45:56.685569Z |
| schemaCommentTest | 1 | 2026-12-09T04:46:07.393602Z |

최종 입력 manifest SHA256은 `4f27608509653a62bcf584f143f43dc85fc95d86f46bcfb13f7f27a79703f85a`이며 모든 현재 대상 파일 재계산 불일치0이다. jar는 첫208개 실행에서 생성한 `ec3f11602eb918fb4533ec693030cd380336c5635263745fdbaa4890916da151`와 같고 현재 main class221개를 다시 byte 대조해 불일치0이다. HTTP191표본/17형식 반례가 성공했으며8개 표본 API 중 새 제품 API는3개다.

최종 읽기 시험 주소는 DB `127.0.0.1:55008/kostolany_integration_stage7`, Spring `127.0.0.1:52779`(설정 분기 재시작53099/53104), Auth/JWKS `127.0.0.1:52772`다. PostgreSQL17.12/UTF8·fixture_admin/foundation_migration/foundation_runtime 구분은 동일하다. container `71989f5f1b8f354b0b41daf40930d9c876cc12bb8982cf3f94e8e88593aaf076` 종료를 확인했다. 첫208개 실행 JSON은 `full-final-208.json`, 최신 결과는 `final-execution.json`으로 구분했다. 보존 Supabase·사용자 자료·FE/medium과 원본 DDL/OpenAPI는 그대로다.

- `reading-concurrency-final.log`: 종료0, 마지막 기록 UTC `2026-12-09T04:44:23.759435+00:00`.
- `full-final-rereview.log`: 종료0, 마지막 기록 UTC `2026-12-09T04:46:11.920377+00:00`.
- `trace-check.log`: 종료0, 마지막 기록 UTC `2026-12-09T04:41:55.388504+00:00`.
- `openapi-check.log`: 종료0, 마지막 기록 UTC `2026-12-09T04:41:56.869057+00:00`.

최종 변경은 제품 소스21파일·새 시험2파일·검사기1파일·구현 결과1파일과 기존 빌드/아키텍처 시험·진행 문서8파일이다. 규칙·API·본문/설명·접근·페이지·실제 경합과 결과 artifact를 재대조했으며 확인 범위에서 미해결 오류는 발견하지 않았다. 앞서 기록한 후보 metadata 전체 digest 비용·실제 자료 반영·Supabase/Auth/Storage/FE/OS/기기·조건부9행/6사안은 그대로 남는다. 다음 목록 묶음은 착수하지 않았고 커밋/push·배포도 하지 않았다.


<a id="reading-rereview-20261209"></a>

## S7-RD10 사용자 요청 추가 재검토·수정

재검토 착수 UTC는 `2026-12-09T05:08:05.493403+00:00`, HEAD는 `1cd624e9296d823948903ce4ef3f2fa7009e4552`다. 최초 구현 때와 달리 **기존 미커밋 변경33파일(수정8·미추적25)**이 있었다. `BE/build/reports/reading-rereview-20261209/baseline.json`에서 이전 최종 산출물과 현재 파일의 차이0을 확인하고 보존했다. 이번 재검토의 제품 변경은 `ReadingPresentation.kt` 한 파일, 시험 변경은 `ReadingApiIntegrationTest.kt` 한 파일이다. 나머지는 이 기록과 기존 진행 색인의 최신 연결이며 새 API·migration·제품 정책은 추가하지 않았다.

### 발견·수정과 직접 반례

| 발견 | 계약·직접 근거 | 수정과 시험 |
| --- | --- | --- |
| 실제 빈 reference 본문을 summaryOnly와 혼동하여 부제/제목을 선택 원문으로 생성 | CONTENT_ASSETS §3.1, FE `articleSelectionDocument`의 referenceContent 존재 분기 | selection은 `bodyCoverage=summaryOnly`에서만 부제/제목을 사용한다. captured의 blocks=[]는 text=""/blocks=[]다. `hEmptyCapturedBodyIsNotSummaryOnly`가 수정 전 부제 삽입으로 실패하고 수정 후 통과한다. |
| 본문 종류와 모순되는 bodyCoverage를 정상 응답으로 허용 | CONTENT_ASSETS/DATABASE DB-CNT-04: reference는 captured/summaryOnly 명시, written/leveled 기본 complete | reference complete·leveled captured를 무결성 오류500으로 거절한다. `hCoverageMustMatchBodyKind`가 이전200을 재현하고 수정 후 양쪽500을 확인한다. 원본 값을 조용히 고치거나 DB 제약을 완화하지 않는다. |
| 카드 첫 사진의 offset·치수 변환이 큰 정수·소수를 잘라 유효 참조처럼 취급 | 기존 EditorImage의 UTF-16 정수 offset·양의 안전 정수 치수와 정확한 document_reference 계약 | 변환 전에 타입·변환 가능 범위·기존 본문 한도를 검사한다. `hCardImageOffsetDoesNotWrap`의4294967298→2 및 `hCardImageDimensionsDoNotTruncate`의10.5→10 반례는 수정 전200, 수정 후500이다. 카드에 본문 전문을 읽어오는 우회 없이 첫 사진 projection을 유지한다. |

원본 본문·DB/API 계약을 읽은 뒤 동작 차이를 실제 제품 HTTP↔PostgreSQL로 재현했다. 처음부터 성공하도록 기대값을 바꾸지 않았다. 두 실패 실행은 각각2개 반례 실패/오류0/skip0이며 실패 원인·후속 통과를 별도 artifact에 보존했다. 새 시험4개는 fixture 전용 DB의 원본만 준비하며 기존 사용자 자료나 적용된 revision을 수정한 것이 아니다.

### 별도 재검토와 적용 규칙

- `QLT-WORK-001/QLT-TEST-001/002`: 편집 전 해시 재확인, 이전 변경 보존, 결함4조건의 실패→수정→재실행, 격리 PG 및 기존 API 회귀로 연결했다.
- `BE-DOC-001/QLT-GATE-001`: 신규 private `imageOffset`·회귀 메서드·fixture helper에 한글 KDoc을 작성하고 실제 구문 검사·반례와 Gradle gate를 실행했다.
- `BE-ARCH-001/002`: presentation 입력 경계 안에서 수정하여 모듈 간 공개 query·reading 조율 방향과 기존 순환 금지를 유지했다. architectureTest를 통과했다.
- `BE-QUERY-001`: 카드 첫 사진 metadata만 검증한다. 기존 최대100카드/101후보 시험과 쿼리 수 검사를 재실행하며 전체 후보 metadata snapshot 비용의 기존 한계는 유지한다.
- `BE-TX-001/002/004`: 기존 실제 Spring REPEATABLE READ 조회와 독립 연결의 revision·Block·개인 필터·프로필/배치 경합을 회귀했다. GET에 잠금·업무 쓰기·새 transaction 정책을 추가하지 않았다.

재검토에서는 세 본문 유형·UTF-16/빈 문단/사진/구분선·설명 버전과 기본 설정 불변, Friend Link MAC/grant/키 분리, 직접 읽기와 Block/Mute/Hidden의 차이, 실제 집계와 보관 표시·회원 bookmark/viewed, 페이지 current/snapshot·GET 부작용·기존 scope/receipt를 다시 대조했다. FE 코드/보관 분석의 기존 근거를 재사용하고 필요한 FE 본문 표현 코드를 직접 읽었다. 이번에 보관 원본 화면을 새로 전수 열람하거나 실제 기기 동작을 검증했다고 표시하지 않는다.

### 이번 최종 실행 근거

작업 위치는 저장소 root이며 모든 Gradle 명령은 `BE/gradlew -p BE ... --console=plain`이다. Corretto21.0.5·Wrapper8.14.3·Docker28.5.1·고정 PostgreSQL17.12-bookworm 및 `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, 기존 `TESTCONTAINERS_RYUK_DISABLED=true`를 사용했다. 실제 socket/이미지/대상을 확인한 뒤 실행했고 홈 설정·시스템 서비스는 변경하지 않았다. 환경·JDK 경로와 이미지 digest는 앞의 환경 기록과 일치한다.

| 로그(BE/build/reports/reading-rereview-20261209) | 명령 범위 | 종료·실제 결과 | 마지막 기록 UTC |
| --- | --- | --- | --- |
| coverage-before-fix.log | `formatApply integrationTest --tests com.kostolany.reading.ReadingApiIntegrationTest` | 1; HTTP31 중 추가 반례2 실패 | 2026-12-09T05:11:58.577279+00:00 |
| coverage-after-fix.log | `formatApply test --tests com.kostolany.reading.ReadingPolicyTest integrationTest --tests com.kostolany.reading.ReadingApiIntegrationTest` | 0; 단위6·HTTP31 통과 | 2026-12-09T05:12:51.295101+00:00 |
| card-before-fix.log | `formatApply integrationTest --tests com.kostolany.reading.ReadingApiIntegrationTest` | 1; HTTP33 중 추가 반례2 실패 | 2026-12-09T05:13:47.425143+00:00 |
| card-after-fix.log | `formatApply koreanDocCheck architectureTest test --tests com.kostolany.reading.ReadingPolicyTest integrationTest --tests com.kostolany.reading.ReadingApiIntegrationTest` | 0; 단위6·KDoc2·아키텍처3·HTTP33 통과 | 2026-12-09T05:14:52.741891+00:00 |
| full-check.log | `formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar` | 0; 전체check214 통과·bootJar 재생성 | 2026-12-09T05:16:49.470532+00:00 |

| 필수 JUnit task | 통과/실패/오류/skip | 실제 실행 시작 UTC | 최종 full-check 처리 |
| --- | --- | --- | --- |
| test | 67/0/0/0 | 2026-12-09T05:15:14.240482Z | 실제 실행 |
| koreanDocCheck | 2/0/0/0 | 2026-12-09T05:14:22.102415Z | UP-TO-DATE; 같은 재검토의 card-after-fix에서 실행 |
| architectureTest | 3/0/0/0 | 2026-12-09T05:14:27.098782Z | UP-TO-DATE; 같은 재검토의 card-after-fix에서 실행 |
| integrationTest | 137/0/0/0 | 2026-12-09T05:15:25.829782Z | 실제 실행 |
| migrationTest | 4/0/0/0 | 2026-12-09T05:16:31.142025Z | 실제 실행 |
| schemaCommentTest | 1/0/0/0 | 2026-12-09T05:16:43.510118Z | 실제 실행 |

`formatCheck`·localEnvironmentGuardTest도 통과했다. Gradle의 Kotlin plugin configuration-errors SKIPPED·Java NO-SOURCE는 오류 없는 plugin/Java 소스 부재의 task 상태이며 DB/JUnit skip으로 합치지 않았다. 필수 DB 검사는 실제 실행했다. 별도 `supabaseTest`는 이번 미실행이며 첫 묶음의 과거 근거와 구분한다.

최종 Test6개 task의 입력 manifest SHA256은 모두 `52290e0fac313035b21382f80f816376efe6b94cdfe0f617d464b8d17a75e476`이며 현재 소스/DDL 재계산 불일치0이다. bootJar는 제품 수정 때문에 이번에 재생성했으며 SHA256 `6ae0785286bb30f6b28eb6e2e99c64cd4f95319e766a492ee585040d2c1391d5`이다. main class221개와 jar의 byte 불일치0, 시험 전용 class 혼입0을 확인했다. 이전 ec3f... jar/210개 실행은 이번 결과로 재사용하지 않았다. 최종 JSON은 `final-execution.json`, 수정 전 반례는 `coverage-before-fix.json`/`card-before-fix.json`에 남겼다.

읽기 suite는33개이며 실제 HTTP201표본·17개 형식 반례를 통과했다. 기존 API의 별도 HTTP/OpenAPI suite도 전체 회귀했다. 최대 페이지 비용 시험은 후보101/limit100, JDBC 업무 query14회(후보1개도14회), 응답56,710UTF8bytes다. 작은 합성 시험의 비용 근거이며 운영 규모 성능을 보장하지 않는다.

최종 읽기 시험 DB는 `127.0.0.1:55011/kostolany_integration_stage7`, PostgreSQL17.12/UTF8다. bootstrap=fixture_admin, migration=foundation_migration, runtime=foundation_runtime이며 history=app_migrations다. 합성 auth.users를 사용하는 일반PG 시험이며 실제 Supabase 관리 객체를 이번에 확인한 것은 아니다. Spring 주소는127.0.0.1:57654(키 설정 재시작57994/57999), Auth/JWKS는127.0.0.1:57647이다. 실제 bind assertion을 유지했다. 시험 container `13188fe460f7819cb9f51d6b6895813b37ce963159726378dded5b651c0d9214`는 종료했다.

### 보존·완료 범위와 다음 조건

확인한 코드·계약·자동 시험 범위에서 발견한 결함은 수정·재검증했고, 후속 별도 대조에서 추가 미해결 오류를 발견하지 않았다. 이는 실제 공급자·기기·운영 전체의 무결함 보장이 아니다. 제품 API23/115·서비스7 진행 상태를 유지하고 서비스8~10 전체 통합/사용자 검수 완료로 올리지 않는다.

FE/Web/medium·원본 DDL/OpenAPI·기존 사용자 자료는 이번 재검토에서 불변이다. 새 migration0이며 적용된 V1~V4를 고치지 않았다. preserved Supabase `kostolany-stage7` DB/Storage 볼륨2개는 정지·보존하고 신규 설치 시험에 사용하지 않았다. 각 시험이 만든 서버/컨테이너만 종료한다.

실제 카탈로그/본문·bundle 자료 반영, 실제 Supabase Auth/Storage·Friend 발급/키 운영·FE adapter와 OS/기기, 측정·조건부9행/6사안은 기존 후속으로 유지한다. 실제 입력 자료는 안정적 UUID/revision/지원 수준과 bundle manifest를 준비한 뒤 반영 검증해야 한다. 다음 후보는 목록 조회·저장·Remove/Restore이며 현재 Story 접근·기본 Reading list·scope/session·incarnation/순서/메모·receipt 계약을 소비한다. 이번에는 시작하지 않았고 Git commit/push·배포도 하지 않았다.

이번 정적 추적/OpenAPI 검사는 결과 저장만 위 build 전용 경로로 전환하여 원본 과거 증거를 보존했다. `trace-check.log`는80요구·73테이블·115API·양방향 추적·10508링크/anchor에서 오류0, `openapi-check.log`는256schema·279예시·256negative·64review·12263assertions 통과다. 두 실행 종료0이며 기존 검사기의 고정 date2026-12-05와 이번 실제 로그 시각을 구분한다.

- `trace-check.log` 마지막 기록 UTC: `2026-12-09T05:18:26.279345+00:00`.
- `openapi-check.log` 마지막 기록 UTC: `2026-12-09T05:18:28.244930+00:00`.

종료 점검에서 Docker 실행 컨테이너0, 위 마지막 DB/Spring/Auth·JWKS 포트 LISTEN 없음, Supabase 보존 볼륨2개 존재를 확인했다. `git diff --check`도 통과했다. 재검토 착수 해시와 현재 파일 대조에서 변경은 위 제품1·시험1·결과/진행 문서7파일뿐이며 FE/Web/medium·DDL/OpenAPI·보관 검사 결과에는 차이가 없다.

### 후속 로컬 커밋 승인 — 2026-12-09

사용자의 명시적 커밋 요청에 따라 여섯 번째 묶음의33개 변경 파일을 로컬 커밋한다. 직전 최종214개 통과 소스/시험/DDL·문서 해시와 현재 작업 파일의 차이0을 확인했다. 이 승인 기록만 문서에 추가했고 제품/시험은 변경하지 않아 전체 검사를 다시 반복하지 않았다. 빌드/검증 산출물·FE/Web/medium·기존 사용자 데이터는 커밋 대상이 아니다. 원격 push·배포·다음 묶음 구현은 수행하지 않는다.


## 일곱 번째 묶음 소비 인계 — 2026-12-09

[목록 조회·생성·저장·Remove/Restore 구현·검증](BACKEND_LIBRARY_RESULT.md#library-final-review)에서 기존 StoryCard를 공개 StoryCards query로 추출해 재사용했다. 목록의 직접 읽기/보존 계약에 관련 글 추천의 Mute/Hidden 제외를 적용하지 않는다. 실제 전체 소유 목록 union이 관련 글 bookmarked에 반영됨을 검증했다. 기존 S7-RD10과23개 API를 회귀했고 이번 전체check248개·제품31개다. 이 문서의214개·221class·과거 해시는 이전 실행 근거로 보존한다. 본문/설명 표현·원본 DDL·FE는 불변이며 실제 자료/Storage/Friend Link 발급·기기 연결과 조건부9행/6사안은 유지한다.
