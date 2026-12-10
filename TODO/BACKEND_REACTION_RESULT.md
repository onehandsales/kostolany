# 서비스7 박수 구현·검증 기록

**후속 인계 — 2026-12-10:** 박수 이후의 [S7-D01 토론·응답 조회4개 API](BACKEND_DISCUSSION_RESULT.md#discussion-final-20261210)는 별도 단일 기록을 따른다. 아래 S7-R01/02 실행·커밋 근거는 보존하며 이번 조회 구현으로 응답 작성/반응 변경이나 실제 FE 연결을 완료 처리하지 않는다.

<a id="reactions-rereview-20261210"></a>

## S7-R02 — 추가 재검토 (2026-12-10, 승인 범위 완료)

**최신 판정:** 계약·최종 코드·실행 결과를 다시 대조했고 확인 범위의 미해결 제품 오류는 발견하지 못했다. 부족했던 경계 검증3개를 실제 HTTP/PostgreSQL 시험으로 보강했다. 전체check434개가 이번에 실제 실행되어 실패/오류/JUnit skip0이다. 제품 API47개·제품 코드·DDL·OpenAPI·보조 검사기는 S7-R01과 동일하다. 아래431개는 최초 구현의 과거 실행 근거다.

착수 HEAD는 `6a7eb1ca85a0b047d5d64df7f95ae0f495606f93`이며 기존 미커밋16파일을 보존했다. 착수 시 이전 최종 보존 해시와 불일치0, 추적/미추적 원본1571파일 해시를 `BE/build/reports/reactions-rereview-20261210/baseline.json`에 기록했다. 편집 직전에도 대상 파일을 대조했다. 이번 변경은 [LibraryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)와 이 기록·기존6개 후속 색인이다. 커밋/push·다음 묶음·FE 연결은 수행하지 않았다.

### 검토한 경계와 보강

S7-R01의 FE/보관 화면 대조·요구 추적을 재사용하고 COM008/009·Clap DTO·DB-COM-05·공통 명령/오류 계약을 최종 Controller/application/repository·시험과 다시 비교했다. 이번에는 보관 PNG를 새로 열람한 것으로 집계하지 않는다. 현재 viewer의 대상 소유자 Block과 다른 기여자 Block, actor별 CAS와 대상 전체 SUM, receipt의 과거 appliedVersion과 현재 mine/total, 읽기 RR와 쓰기 잠금의 경계를 중점 검토했다.

| 보강한 검증 | 실제 제품 HTTP/PG 확인 | 연결 계약·규칙 |
| --- | --- | --- |
| `clapOtherContributorBlockAndReplayTotals` | story/list 모두 다른 기여자를 Block해도 전체 SUM 보존. 타인의 reset 뒤 옛 성공 replay는 재적용 없이 최신 합계 반환. 0 기여 행과 version 표식 보존 | REQ-SOC-004·COM008/009·DB-COM-05, BE-SEC-001·API-WRITE-001 |
| `clapDifferentActorsResetAndAddSerialize` | 두 actor의 reset/add가 같은 story/list를 기다리는 양방향 경합. 실제 PostgreSQL Lock 대기 뒤 첫 결과4 또는25, 최종5와 각 version2를 별도 연결에서 확인 | BE-TX-001/003/004·QLT-TEST-002, actor→대상 잠금과 receipt |
| `clapReadWhileCommandIsUncommitted` | add/reset/Block/공개 철회/삭제 쓰기를 trigger에서 실제 대기시킨 뒤 시작한 GET은 이전 확정 상태를 읽는다. 미확정 값을 노출하거나 불필요하게 쓰기 잠금을 기다리지 않고, commit 뒤 재조회는 새 기여 또는404 | BE-QUERY-001·BE-TX-001/003, COM008 현재 접근·단일 snapshot |

경합은 독립 연결과 전용 trigger/advisory 장치·실제 잠금 대기·제한 시간·worker 종료·예외 전파·별도 연결 최종 상태로 확인했다. 시험 장치는 finally에서 해제한다. 앞선 ‘읽기 snapshot이 먼저 시작된 경우’와 이번 ‘쓰기가 먼저 시작됐으나 미확정인 경우’를 구분해 양쪽 경계를 검증했다. 운영 실시간 선형화나 대규모 처리량을 보장하는 결과로 확대하지 않는다.

제품 재검토에서 입력/선택 인증·typed UUID·Reading/Publication·직접 읽기와 Mute/Hide의 구분, 0..50·버전 상한, 잠금 전후 receipt 검사, 현재 접근 철회 뒤 replay, 원본/receipt/결과 투영/지연 commit 실패 rollback, S7-L11 revision 재조회, 카드 실제 합계와 보관 baseline 분리를 확인했다. 추가 제품 수정은 필요하지 않았다. 기존 QLT-WORK-001·QLT-LOOP-001·BE-DOC-001 적용과 범위 밖 규칙의 후속은 아래 S7-R01 표를 유지한다.

### 이번 실행 근거

Corretto21.0.5·Wrapper8.14.3·Docker Client/Engine28.5.1·기존 PostgreSQL17.12-bookworm 이미지와 실제 Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`을 재확인했다. 실행기는 DOCKER_HOST를 이 socket으로 명시하고 기존 승인 플래그를 적용했다. 전용 DB `kostolany_integration_stage7`의 PostgreSQL17.12·UTF8·fixture_admin/foundation_migration/foundation_runtime 역할과 실제 loopback bind는 기존 IsolatedDatabase 검사로 확인했다. 다운로드·설치·helper/홈/시스템 설정 변경은 없었다.

작업 디렉터리 `BE`의 명령은 `./gradlew --no-daemon formatApply formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`다. **2026-12-10 06:59:59→07:03:27 UTC(15:59:59→16:03:27 KST), 종료0.** 새 시험 추가에 따른 전체 gate 실행은 한 번이며 실패·수정 후 재실행은 없었다. 세부 명령/환경/시각/종료코드·로그·XML·입력 해시는 `BE/build/reports/reactions-rereview-20261210/full-01/`에 보존한다.

| 이번 실제 실행 | JUnit |
| --- | ---: |
| test | 70 |
| koreanDocCheck | 2 |
| architectureTest | 3 |
| integrationTest | 354 |
| migrationTest | 4 |
| schemaCommentTest | 1 |
| 합계 | 434 |

모두 실패/오류/skip0. formatCheck·check 및 localEnvironmentGuard의 정상3/반례12도 성공했다. Gradle Kotlin 구성 확인 SKIPPED·Java NO-SOURCE는 JUnit/필수 DB 미실행이 아니다. Library 관련216개에 이번3개가 포함되며 나머지 기존 회귀도 전체 integrationTest에서 실제 실행됐다. 수집된24개 API의 실제 HTTP 표본2845개를 기존 OpenAPI와 대조하고 형식 위반 반례147개를 거절했다. 검사기는 이번에 변경하지 않았고 스키마 통과와 권한/원자성/최종 DB 상태 시험을 별도로 수행했다.

여섯 JUnit gate의 입력187파일은 최종 시험 소스와 모두 일치했다. 공통 manifest SHA-256은 `36e016aa92d75790ed5df5223a15f8d698de2b44cdfa35fb0800dae28887a0e4`다. **bootJar는 UP-TO-DATE**였으며 SHA-256 `1eae22be1d02c992c7d33be58f44029490882f4b2665dbb16f5f6bc5e9662fc4`가 S7-R01과 같고 현재 main314개와 패키지314개가 byte 동일하다. 이번에 JAR를 재생성했다고 기록하지 않는다. 제품/DDL/OpenAPI와 원본000→010→020→030·V1~V4는 불변이며 신규 migration은 없다. 이력 문서 보완 후 링크와 변경 보존을 별도로 확인한다.

### 종료·미확인 범위

이번 DB 포트는127.0.0.1:55000~55014였고 실제 Spring·Auth/JWKS도 각각 loopback 임시 포트였다. 시험 종료 후 관측한 포트 listener0·컨테이너0·볼륨0, `BE/build/supabase-stage7` 디렉터리 존재를 확인했다. Docker Desktop 자체와 다른 사용자 프로세스는 그대로 두었다. 현재 볼륨 부재로 과거 Supabase 자료의 보존 여부나 부재 원인을 추측하지 않는다. supabaseTest는 미실행이며 복사된 과거 XML을434개에서 제외했다. FE/Web/medium·기존 검증 원본은 보존했다.

최종 보존/패키지 근거는 같은 폴더의 `final-audit.json`·`final-preservation.json`, 문서 링크 결과는 `static-01/changed-document-links.json`을 따른다. 기존 validate_traceability.py를 문서 사본에서 실행한 결과와 변경7문서의 상대 링크/anchor1509개는 오류0이었다(07:06:11→07:06:13 UTC, 종료0). 전체 S6 검사를 다시 돌리거나 원본 검증 JSON을 덮어쓰지 않았다. 이 재검토는 같은 에이전트의 별도 검토 패스다. 확인한 범위의 미해결 오류가 없다는 판정이며 실제 Supabase/Auth/Storage·FE/OS/기기·운영 전체 무결함 보장은 아니다. 실제 socket 강제 단절·FE 연타/취소/늦은 응답·실제 공급자 검증은 미실행이다. 조건부9행·6사안과 실제 연결/다음 후보의 선행 조건은 아래 S7-R01 인계를 유지하고 다음 기능은 시작하지 않는다.

<a id="reactions-20261210"></a>

## S7-R01 — 열세 번째 묶음 (2026-12-10, 승인 범위 완료)

**최종 판정:** COM008/009의 두 제품 API와 승인된 실제 Spring HTTP↔일반 PostgreSQL 검증을 완료했다. 제품47/115·전체check431개 성공(실패/오류/JUnit skip0). 실제 카탈로그·Supabase/Auth/Storage·FE/기기 및 조건부9행/6사안은 잔여다. 이번 bootJar는 재생성했고 현재 main314개와 byte 일치한다. 커밋/push·다음 기능은 시작하지 않았다.

착수 HEAD `6a7eb1ca85a0b047d5d64df7f95ae0f495606f93` (`feat: implement reading history APIs`), 작업 트리 clean. 적용 범위와 상위 경로의 AGENTS.md는 없었다. 최초 추적 파일 해시는 `BE/build/reports/reactions-20261210/baseline.json`에 보관한다. 이전 45개 API·408개 시험·main305개는 S7-L14의 과거 근거다. 이번 작업은 COM008/009만 추가하며 commit/push·다음 묶음·FE 연결은 하지 않는다.

### A — 원본·추적·기술 선택

| 요구·행동 | FE·보관 원본 | API·DTO | 논리/물리 원본 | 구현·검증 |
| --- | --- | --- | --- | --- |
| REQ-SOC-004 개인0..50·실제 합계·typed target | reactions/types·createClapStore·ClapControl·ClapProvider·mock source·시험, publicListReactions | COM008 `Clap` | DB-COM-05 `app.clap_contribution` | collections.ClapQueries → community.Claps/ClapRepository; LibraryApiIntegrationTest의 clapRead 계열 |
| REQ-READ-001·REQ-LIST-006 현재 읽기 | 본문/작성 글/카드/ReadingList/PublicList의 ClapControl 소비 | COM008/009 target story/list | Story/current revision·StoryList·Block | StoryReferences, ListQueries.available, Relationships 공개 계약 |
| REQ-SOC-004 addOne·내 기여 전체 초기화·재전송 | FE 목표 수 저장과 실패/연타/늦은 응답/Undo 시험 | COM009 `Mutation<Clap>` | DB-COM-05 + DB-SYS-01 `app.command_receipt` | ClapCommands → Claps/ClapRepository·ListMutations; clapCommandLifecycleAndFiftyLimit·clapReplayKeepsCurrentIntentAndFingerprint·clapFailuresRollbackAndRecover |

실제 열람한 원본 화면: `medium/flows/Home/Story detail/Sending claps/screens/`의 01·02·03 PNG 전부, `medium/flows/Library/List detail/screens/03_sc_0b1e7b64b9f14f2cb5358161e0f67a94.png`. Sending claps 분석 전체와 목록 상세의 관련 분석을 대조했다. 글 화면은 18K·일시적 +16·채워진 아이콘, 목록 화면은 하단 반응 컨트롤을 확인했다. +16을 실제16요청/서버증가로 환산하지 않는다. 보관 캡처에 내 기여 Undo의 실행 결과·최대50·실패/재진입은 미수록이며 FE와 확정 SOC004/COM 계약의 수용 기준으로 검증한다. 최신 공식 동작을 다시 도입하지 않았다.

선택과 영향:

- collections가 계정·현재 대상·기여를 조율하고 community는 기여 원본을 소유한다. community→reading/collections를 추가하면 순환하므로 배제했다. 다른 모듈 repository와 본문 전문은 읽지 않는다. ListQueries의 기존 접근식을 nullable 공개 내부 조회로 추출하여 목록 GET과 반응이 같은 권한을 사용한다.
- 조회는 REPEATABLE_READ, 단일 SUM SQL로 mine/total/version을 묶는다. 읽기에 actor 배타 잠금을 추가하지 않는다. 동시 변경과 겹친 읽기는 그 snapshot의 권한·합계를 반환하며 다음 읽기에서 새 commit을 본다.
- 명령은 기존 actor→Story/StoryList→기여/receipt 순서를 사용한다. 동일 대상의 여러 사용자 변경은 대상 잠금으로 직렬화하여 정확한 현재 합계를 반환한다. 높은 동시성보다 기존 현재 접근·집계 일관성을 우선하며 운영 부하 보장은 하지 않는다. 상대 작성자/소유자 AppUser를 배타 잠그지 않는다.
- 기존 ListMutations의 공개 최소 receipt/DB시각 계약과 ListMutation current union을 재사용한다. 이름은 기존 목록 조율에서 시작했지만 기존 강조·이력도 쓰는 공통 성공 표식이다. 새 범용 멱등 엔진/별도 테이블·응답 전문 보존을 추가하지 않는다.
- 기여 테이블에는 처리 시각 열이 없으므로 열을 창작하지 않는다. 필요한 잠금 뒤 receipt.completed_at을 취한다. reset도 새 승인 명령이면 version을 증가시키고 count0 행은 남긴다. 집계는 실제 SUM이며 보관 baseline은 별도 표시다.

### 실행 환경

Corretto21.0.5·Wrapper8.14.3·Docker Client/Engine28.5.1. 실제 Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`을 DOCKER_HOST로 지정한다. 고정 PostgreSQL17.12-bookworm 이미지 ID `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`를 확인했다. 시작 시 컨테이너/볼륨0, `BE/build/supabase-stage7` 존재. 과거 Supabase 볼륨 보존 여부나 부재 원인은 단정하지 않는다. Docker Desktop의 기존 엔진을 사용하며 helper·설정 수리를 하지 않았다.

전용 Testcontainers DB `kostolany_integration_stage7`, bootstrap fixture_admin·migration foundation_migration·runtime foundation_runtime, UTF8/버전/권한을 기존 IsolatedDatabase로 확인한다. PostgreSQL·Spring·Auth/JWKS는127.0.0.1 임시 포트, 데이터는 자기 컨테이너/전용 볼륨이고 finally/AfterAll에서 정리한다. 실행별 명령·UTC시각·종료코드·소스 해시는 `BE/build/reports/reactions-20261210/*/execution.json`, 로그·XML·검사 입력 해시도 같은 위치에 둔다.

### B — 조회 진행 기록

- COM008 정식 Controller→ClapQueries→Claps→PostgreSQL을 구현했다. guest·본인/타인·Reading/Publication·Unlisted/memberOnly·Mute/Block·typed UUID·무행/실제합계·GET 무쓰기·실패 닫힘 시험을 추가했다.
- `b-01`: integrationTest의 LibraryApiIntegrationTest194개 중3개 실패. 신규 합성 reference_display 필수 필드 누락, 인증 오류 기대값 오기, 존재하지 않는 writer_block 시험 테이블명이 원인이다. 실제 `app.block`·공통 인증/입력 오류 계약·완전한 보관 표시 fixture로 수정했다. 제품 코드는 이 실패로 변경하지 않았다.
- `b-02`: 관련 HTTP/PG194개 모두 통과·실패/오류/skip0, 표본2165개를 기존 OpenAPI에 대조했다. 반례137개(기존 출력133 + 박수4) 거절. 조회 코드와 계약 별도 검토 후 C로 진행했다.

### C — 명령 구현·별도 검토

COM009는 `ClapController → ClapCommands → community.Claps/ClapRepository`와 기존 `ListMutations` 공개 receipt 계약을 사용한다. 인증·엄격한 입력 → actor 확인·정규 지문 → 잠금 전 receipt 충돌 확인 → actor/대상 잠금과 현재 접근 조회 → receipt 재확인 → 새 명령의 접근/CAS/상한 → 기여·receipt 확정 → 현재 Clap 반환 순서다. replay에서는 현재 접근 불가를 unavailable로 표현하고 새 명령의 가변 조건·한도를 다시 적용하지 않는다. 다른 입력은 대상이 현재 없더라도 OPERATION_CONFLICT다.

지문에는 actor·명령 종류·`{kind,id}`·action·expectedContributionVersion을 포함한다. 동일 UUID의 story/list를 합치지 않는다. resetMine은 본인 전체 기여0이며 다른 기여와 baseline은 보존한다. count0에도 버전 표식을 남긴다. 추가 scope/session 입력은 없지만 기존 JWT 공통 검증의 session_id 요건은 유지한다.

- `c-01`: Library HTTP/PG203개 중2개 시험 실패. Story에 없는 `visibility=deleted` 합성 상태를 사용한 점과 기존 JWT session_id 필수 검증을 빠뜨린 기대값이 원인이다. Story 삭제 정책을 만들지 않고 Block 접근 철회·실제 목록 삭제로 수정했고 잘못된 JWT는 AUTH_INVALID를 기대하도록 고쳤다. 제품 변경으로 계약을 완화하지 않았다.
- `c-02`: 같은203개 모두 통과·실패/오류/skip0. 최초0 reset·0→50·한도/버전 상한·100회 replay·후속 의도·typed 지문·receipt/결과 구성/지연 commit 실패 rollback·실제 actor 대기 경합을 확인했다. 응답 BodyHandlers.discarding 시험은 본문 미소비이며 실제 TCP socket 단절 시험은 아니다.
- C 별도 검토에서 Controller의 엄격 입력/인증 정책, application의 실제 Spring proxy 거래, actor→대상 잠금과 FK, 새 명령/현재 결과 분리, community 원본 소유 및 기존45개 응답 불변을 다시 대조한 뒤 D로 진행했다.

### D — 연결·경합 검증 기록

여러 actor의 같은 대상 합계, Block/공개 철회/삭제와 add/reset 양방향 경합, 조회 snapshot과 확정 변경, revision 교체 대기, 카드의 실제 합계·baseline·과거 cursor, Reading/Publication·계정 격리·다른 업무 원본 보존을 제품 HTTP로 연결한다. `ordered`는 전용 DB trigger/advisory 장치로 첫 쓰기를 멈추고 PostgreSQL Lock 대기를 관측한 뒤 풀며 finally로 제거한다. 동시 응답 도착 순서나 sleep을 commit 순서 증거로 삼지 않는다.

`d-01`은 지역 함수형 변수4개의 KDoc 누락으로 koreanDocCheck에서 실패했다. 해당 선언에 한 줄 한글 KDoc을 보완했다. 이 실행에서 integrationTest는 시작되지 않았으며 복사된 과거 XML을 이번 결과로 세지 않는다. 보관 숫자 fixture의 문자열/정수 혼동도 실행 전 계약 대조에서 정수로 바로잡았다.

`d-02`는 관련213개 HTTP/PG 시험 모두 통과·실패/오류/skip0, 실제 표본2755개·형식 위반 반례147개를 기존 OpenAPI에 대조했다. 여러 actor의 합계1/2/3, Block·공개 철회/삭제의 선행/후행 모두, 새 revision 대기 후 재조회, 읽기 snapshot, 관련 글/목록 카드와 과거 cursor 거절, 다른 업무 행 전체 보존을 확인했다. 합성 SQLSTATE40P01/40001에서 새 거래 최대2회와 소진 후 무변경, 실제 대상 잠금 timeout도 검증했다. 이는 실제 교착 고리 발생을 주장하는 시험은 아니며 분류/재시도 경로의 오류 주입이다.

조회는 0명/10명 기여 모두6회 JDBC query였으며 합계는 그중 단일 SQL이다. `clap-query-plan.json`의 EXPLAIN ANALYZE/BUFFERS는 기존 `db_com_05_ix_2`를 이용한 Bitmap Index Scan→Aggregate를 확인한다. 작은 합성 데이터의 실행 계획이며 운영 지연·부하·대규모 처리 보장은 아니다. 추가 인덱스·캐시·배치 집계를 도입하지 않았다.

D 별도 검토에서 실제 잠금 관측과 worker/trigger 정리, 다른 연결의 최종 상태, 카드 baseline/실제 기여 분리, RR의 commit 전/후 읽기 경계, 기존 S7-L11 revision 잠금 재조회와 S7-L04~14 회귀를 확인했다. 다음 E의 전체 gate를 실행하며 새로운 제품 정책/기능은 추가하지 않는다.

### 변경 위치

| 단위 | 정식 파일과 책임 |
| --- | --- |
| A/B | [ClapQueries](../BE/src/main/kotlin/com/kostolany/server/collections/application/ClapQueries.kt), [ListQueries](../BE/src/main/kotlin/com/kostolany/server/collections/application/ListQueries.kt)의 현재 접근 재사용 |
| B/C | [ClapController](../BE/src/main/kotlin/com/kostolany/server/collections/api/ClapController.kt)의 두 HTTP 계약·인증/전송 정책 |
| C | [ClapCommands](../BE/src/main/kotlin/com/kostolany/server/collections/application/ClapCommands.kt)의 거래·잠금·receipt·현재 결과 |
| B/C | [Claps](../BE/src/main/kotlin/com/kostolany/server/community/application/Claps.kt)의 공개 application/DTO와 [ClapRepository](../BE/src/main/kotlin/com/kostolany/server/community/infrastructure/ClapRepository.kt)의 실제 기여 조회/저장 |
| B~E | [LibraryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)의 신규23개·기존 회귀, [ReadingApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/reading/ReadingApiIntegrationTest.kt)의 실제 mapping47개 확인 |
| E | [library-contract.cjs](../BE/validation/library-contract.cjs)의 COM008/009 실제 요청/응답·current union/입력 반례, 이 기록과 기존6개 진행/후속 색인 |

### 적용 규칙과 후속 범위

| 규칙 | 구현 위치·선택 | 실제 검증 연결 |
| --- | --- | --- |
| ENG-RULE-001/002·ENG-DESIGN-001·API-SPEC-001 | 이 기록의 범위·추적·조율 owner 선택, FE/보관 우선 | 직접 계약/FE/PNG 대조·변경 해시·정적 추적 검사 |
| BE-ARCH-001/002·BE-KT-002/003 | ClapController/application/community repository와 공개 모듈 계약 | architectureTest·실제 Spring HTTP/PG |
| BE-SEC-001·API-SEC-001·SB-AUTH-001 | 검증 Auth→AccountAccess, StoryReferences/ListQueries·Block | clapReadAccessAndPublication·clapCommandStrictInputAndAuthentication·clapTypedWritesAndBusinessPreservation |
| BE-TX-001/003/004·API-WRITE-001 | actor→대상·CAS·최소 receipt·현재 결과 | clapConcurrentFirstAndDuplicateCommands·clapMultipleActorsSerializeOnTarget·clapFailuresRollbackAndRecover·clapDatabaseRetryBudgetAndTimeout |
| BE-QUERY-001·DB-INDEX-001·API-LIST-001 | 단일 집계 SQL·기존 StoryInteractions 카드 집계/페이지 | clapAggregateQueryCountAndPlan·clapReadSnapshotOverlapsContributionAndAccess·clapConnectsCardsAndInvalidatesPages |
| BE-KT-001·BE-DOC-001·QLT-GATE-001 | 고정 Wrapper/JDK·한글 KDoc·기존 gate 재사용 | formatCheck·koreanDocCheck와 선언 반례·check·bootJar |
| DB-MODEL-001·DB-AUTH-001·DB-SCHEMA-001·DB-MIG-001·DB-DOC-001·SB-DB-001 | 기존 typed FK/unique/기여 제약·V1~V4·역할 분리 | migrationTest·schemaCommentTest·IsolatedDatabase 및 DDL SHA 대조 |
| QLT-WORK-001·QLT-LOOP-001·QLT-TEST-001/002·QLT-OPS-001·QLT-DONE-001 | 중간 실패를 별도 보존·회복/경합·실행/자원 정리 | 실행별 manifest·독립 연결의 최종 상태·최종 감사 |

BE-TX-002 외부 후속 작업, CONTENT_PIPELINE의 RSS/AI/발행, SB-FILE-001 Storage 전송은 이번 두 API에 외부 부작용이 없어 적용 대상이 아니다. 해당 기능 구현 시 별도 transaction/보상·공급자 검증을 적용한다. API-COMPAT-001은 기존 응답/클라이언트 계약 보존으로 적용하고 실제 모바일 adapter/기기 호환 검증은 연결 단계에 남긴다. Data API 미사용은 설계 방향이며 실제 프로젝트 설정/RLS 전체 확인을 이번 일반PG 결과로 대체하지 않는다.

### 후속 연결·제외

FE의 article 문자열 ID→서버 story UUID, 사용자/인증 수명→검증된 AppUser, 절대 mine/mock commandId→`addOne/resetMine`·UUID operationId·expectedContributionVersion 변환이 필요하다. 연타는 순차 명령, 결과 불명은 같은 명령 재확인, 버전 충돌은 재조회 후 사용자 의도 확인이다. baseline은 한 번만 표시 결합하고 실제 total에 저장하지 않는다. FE UI/아이콘·provider·기기 동작은 수정/검증하지 않는다.

조건부9행·6사안 CA-P03(CA-F17/MM-F15 동일), MM-P01, MM-U01, NS-U01, NS-U02, NS-U03 유지. 실제 카탈로그·Supabase/Auth/Storage·FE·OS/기기·운영은 별도다. 박수는 회원/독자 수·실제 읽기 측정·추천 학습·알림·전체 보존 정책 완료가 아니다. 댓글/반응 사용자 명단/신고·추가 반응 종류·범용 엔진은 제외한다.

### E — 전체 검사·최종 별도 재검토

루트의 `BE/build/reports/reactions-20261210/run.py`가 위 고정 환경을 주입하고 작업 디렉터리 `BE`에서 Wrapper를 실행했다. 아래 시각은 모두 2026-12-10 UTC(한국 시각은 +9시간)다. 각 폴더의 execution.json·gradle.log·XML은 덮어쓰지 않았다.

| 실행 | UTC 시작→종료 | 종료 | 실제 범위 |
| --- | --- | --- | --- |
| b-01 | 06:30:57→06:32:27 | 1 | GET 집중 검증194개 중 신규 시험3개 실패·원인/수정은 B 기록 |
| b-02 | 06:32:43→06:34:13 | 0 | GET 수정 검증194개 성공 |
| c-01 | 06:37:31→06:39:09 | 1 | 명령 집중 검증203개 중 시험2개 실패·원인/수정은 C 기록 |
| c-02 | 06:39:21→06:41:09 | 0 | 명령203개 성공 |
| d-01 | 06:44:59→06:45:42 | 1 | KDoc 누락으로 중단·HTTP/DB 미실행 |
| d-02 | 06:46:55→06:48:53 | 0 | KDoc·연결/경합·기존 회귀213개 성공 |
| full-01 | 06:50:14→06:53:14 | 0 | 전체 필수 gate 성공 |
| static-01 | 06:52:25→06:52:57 | 0 | 문서 사본의 기존 정적 회귀·양방향 추적·변경 링크 검사 |

최종 명령은 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`다. B/C/D 집중 명령의 정확한 목록은 각 execution.json에 기록되어 있다. full-01은 test70·architecture3·integration351·migration4·schemaComment1을 실제 실행했다. koreanDocCheck2는 d-02에서 실제 실행한 동일 입력으로 UP-TO-DATE였으며 실행 시각과 해시를 확인했다. 따라서 최신 전체check가 소비한 JUnit은431개이며 실패/오류/skip0, 이 명령에서 새로 실행된 JUnit은429개다. Gradle의 Kotlin plugin 구성 확인 SKIPPED·Java NO-SOURCE는 JUnit/DB 미실행을 숨긴 결과가 아니다. formatCheck·localEnvironmentGuard(정상3/반례12)·check·bootJar도 성공했다.

실제 Library/박수 HTTP 표본2755개를 기존 OpenAPI와 대조했고 반례147개를 거절했다. 이 수치는 해당 수집기의24개 API 표본이며 전체47개 endpoint의 표본 수로 확대하지 않는다. 기존 Account/Onboarding/Moderation/Hidden/Reading의 검증도 전체 integrationTest에 포함된다. static-01은 기존 검사기의 DDL/OpenAPI/trace·S5/S6/조건부 회귀이며 새80개 요구 설계 검토가 아니다. S6 assertion5065·반례18, 변경7문서 링크/anchor1508개에서 오류0이었다. 정상 원본의 기존 validation JSON은 덮어쓰지 않고 BE/build의 문서 사본에서 실행했다.

최종 코드 재검토에서는 다음을 다시 확인했다: 정식 mapping47개, 입력/인증/권한 거절의 무변경, 전체 SUM과 개인 version, 이전 승인과 현재 결과의 분리, actor→대상 잠금과 S7-L11의 fresh revision 조회, DB 오류 후 실패한 거래에서 후속 SQL을 실행하지 않는 경계, 다른45개 API와 원본 보존. 함수형 변수 KDoc과 합성 자료/기대값 오류는 수정됐고, 실행 계획의 서비스10단계 anchor에 남은 과거 ‘최신41개’도 이력으로 구분했다. 추가 미해결 제품 오류는 발견하지 못했다. 같은 에이전트의 별도 검토 패스이며 외부 리뷰나 운영 전체 무결함 보장이 아니다. 새 제품 변경 없이 전체 검사 반복은 하지 않았다.

현재 결과 구성 실패는 transaction 안의 DB 투영 실패로 검증했다. HTTP 전송/클라이언트 응답 미인지까지 DB rollback으로 단정하지 않으며 결과 불명은 같은 operation과 현재 조회로 확인한다. 실제 socket 강제 단절·FE 연타/취소/늦은 응답의 기기 실행은 이번에 수행하지 않았다.

### 실행본·migration·자원 확인

`final-audit.json`에서 여섯 JUnit gate의 입력187파일이 최종 소스와 모두 일치했다. 공통 manifest SHA-256은 `e3535ed93e65ad1dc1b2d4502398aaa68c3945682b0b8525b7bea273f64055ee`다. bootJar SHA-256은 `1eae22be1d02c992c7d33be58f44029490882f4b2665dbb16f5f6bc5e9662fc4`, 현재 main314개/패키지314개가 byte 동일하다. 이전408개·main305개의 해시 확인으로 이번 실행을 대신하지 않았다.

신규 migration 없음. 원본000→010→020→030과 생성 V1~V4를 재사용했고 기존 적용 이력·checksum·OpenAPI·Auth/Storage 관리 객체는 변경하지 않았다. 감사에서 HEAD와 같은 DDL SHA-256을 확인했다.

| 원본 | SHA-256 |
| --- | --- |
| 000_prerequisites.sql | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| 010_confirmed_structure.sql | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| 020_conditional_measurement.sql | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| 030_internal_support.sql | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |

full-01의 DB는 전부127.0.0.1 임시 포트55001~55015, `kostolany_integration_stage7`·PostgreSQL17.12·UTF8였고 실제 Spring/Auth·JWKS 임시 포트와 연결/역할 확인은 XML 및 감사의 databaseExecutions에 남겼다. 종료 후 해당 포트 listener0·컨테이너0·볼륨0을 확인했다. 테스트 worker/HTTP서버·trigger/오류 주입은 finally/AfterAll로 정리했다. Docker Desktop 자체와 사용자 프로세스는 종료하지 않았다.

`BE/build/supabase-stage7`는 존재한다. 현재 엔진의 볼륨0과 첫 묶음의 과거 로컬 Supabase 실행은 별개의 사실이며 부재 원인/보존 여부를 추측하지 않는다. supabaseTest는 이번 미실행이며 복사된 과거 XML을431개 합계에서 제외했다. 디렉터리/백업 삭제·Supabase 초기화/복원·다른 context 접속은 하지 않았다. FE/Web/medium·기존 검증 원본은 착수 해시와 같고 변경은 이번 정식 BE/시험/검사기 및 최소 문서16파일뿐이다.

### 다음 작업과 실제 연결 준비

다음 후보는 **토론 상태·응답 조회 COM010~013**이다. 현 typed Story/List 접근을 재사용하되 Discussion open/closed/hidden·삭제 자리/직접 자식·owner Block 표시·Relevant/Recent/preview·현재 권한과 페이지 일관성을 FE responses 및 보관 원본과 먼저 대조해야 한다. 댓글 작성/편집/삭제·구절 응답/반응·관리·신고는 승인 범위를 나누어 후속 구현하며 이번에는 착수하지 않는다.

지금 추가 공급자 자료 없이 다음 승인된 BE 묶음을 진행할 수 있다. 실제 FE/프로젝트 연결 직전에는 재현용 Story/List UUID와 소유자/공개 상태·보관 baseline의 입력 자료, 검증용 계정/테스트 시나리오, 실제 Auth/JWKS 설정·앱 API 주소를 안전한 환경 주입 경로로 준비해야 한다. 파일을 사용하는 연결에서는 별도 Storage/asset 자료도 필요하다. 키나 token을 문서/대화에 붙여넣는 것을 요구하지 않는다. 새 계정 수명·순차 명령/CAS·응답 유실/재조회와 화면 표시를 실제 adapter/기기에서 확인해야 Medium 전체 재현 완료 여부를 판정할 수 있다.

설명할 수 있는 설계 사례는 ① 중복 요청과 새로운 연타를 receipt/CAS로 구분한 이유 ② 자기 actor와 대상 잠금으로 Block/공개 철회·여러 기여 합계를 직렬화한 이유와 처리량 제약 ③ 읽기에 배타 잠금을 강제하지 않고 RR snapshot을 사용한 경계 ④ 본인 reset과 실제 합계/보관 baseline의 분리 ⑤ receipt/투영/commit 실패 rollback과 응답 미인지 복구다. 합성 로컬 검증을 실제 운영·금융 업무·대규모 성능 경험으로 확대하지 않는다.
