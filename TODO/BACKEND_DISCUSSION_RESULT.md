# 서비스7 토론·응답 구현 기록

**서비스7 후속 — 2026-12-11:** [열일곱 번째 묶음의 신고/선택적 차단 및 확정 결과 조회](BACKEND_REPORT_RESULT.md#report-backend-20261211)는 별도 기록에서 관리한다. 아래 S7-D01~D06의 구현·실행 및 커밋 인계는 당시 근거다.

<a id="discussion-management-rereview-20261211"></a>

## S7-D06 — 토론 관리 추가 재검토·커밋 인계 (2026-12-11)

사용자의 추가 검토·로컬 Git 커밋 요청에 따라 S7-D05의 COM017~020과 직접 영향 범위를 다시 대조했다. 착수 HEAD는 `1f3f6b024bb73284fa4a1cc68a5f3803037a5404`이며 기존 미커밋16파일의 해시가 직전 최종 검증본과 모두 일치했다. 기존 제품 구현을 보존하고 다음 세 회귀 시험을 보강했다. 현재 제품58개이며 이번 재검토에서 새 endpoint를 추가하지 않았다. 아래 S7-D05의 커밋 미수행은 당시 기록이고, 이번 사용자는 검증 후 로컬 커밋을 명시적으로 요청했다. push와 다음 묶음은 범위 밖이다.

| 보강 경계·규칙 | 실제 HTTP/PostgreSQL 시험과 확인 내용 |
| --- | --- |
| 현재 관리권·삭제 결과·API-WRITE-001 | `moderationOwnDeletedResultAndRevokedManagement`: 소유자의 본인 응답 삭제 뒤 옛 숨김 성공은 최소 deleted 표식만 확인한다. 새 숨김은 RESPONSE_REMOVED이며, 소유권 철회 뒤 옛 요청은 unavailable이고 어떤 replay도 원본을 재적용하지 않는다. |
| 최초 생성·BE-TX-001/003/004 | `moderationInitialStateDeferredCommitRecovery`: 무행에서 open/hidden 최초 상태 명령의 지연 commit 실패는 discussion과 receipt를 함께 rollback한다. GET은 가상0을 유지하고 같은 입력 재시도는 한 번만 생성하며 후속 closed 뒤 옛 요청도 현재 closed를 확인한다. |
| 조회 snapshot·API-LIST-001·QLT-TEST-002 | `moderationHiddenSnapshotAcrossBlockAndProfileCommit`: 독립 HTTP/DB 연결과 latch로 관리 조회를 실제 진행 중에 멈추고 Block 명령과 프로필 변경을 commit한다. 기존 조회는 이전 snapshot 전체, 다음 조회는 현재 프로필과 명시 hidden 전체를 반환하며 옛 cursor는 COLLECTION_CHANGED다. 읽기에 actor 배타 잠금을 추가하지 않는다. |

세 시험은 [LibraryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)에 있다. 잠금/트리거는 격리 DB에만 두고 finally에서 해제하며 worker 종료·제한 시간·별도 연결 최종 저장 상태를 확인한다. 응답 미소비와 실제 socket 단절을 구분하는 기존 한계는 유지한다.

별도 검토에서는 Controller의 엄격한 입력, collections 조율과 community 원본 소유, actor→대상→discussion→response/reaction→receipt 잠금, 개인 반응/Response/Discussion/responsesVersion의 독립성, 일반 표시와 관리 조회, closed/hidden과 삭제/반응의 별도 허용, replay의 현재 결과 공개를 상세 계약·최종 코드와 대조했다. FE mock source의 반응/관리 권한과 기존 보관 화면 근거는 S7-D05를 재사용하며 새 화면을 열람했다고 확대하지 않는다. BE-ARCH-001·BE-KT-003·BE-DOC-001과 기존 규칙 추적도 유지한다. 이 단계에서 제품 결함을 발견하지 못했고 제품·DDL·OpenAPI 변경 없이 시험을 보강했다. 제3자 독립 리뷰나 운영 전체 무결함 보장은 아니다.

현재 환경은 Corretto21.0.5/Wrapper8.14.3, Docker Client/Engine28.5.1, 명시 `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, 기존 postgres17.12-bookworm이다. 시작 컨테이너/볼륨0과 `BE/build/supabase-stage7` 존재를 확인했다. DB·Spring·JWKS는 전용 loopback 임시 포트이며 실제 DB/UTF8/역할 검증 뒤 기존 승인 플래그를 사용한다. 생성물은 `BE/build/reports/discussion-management-rereview-20261211/`에만 두며 Supabase 복원/초기화·다른 context·prune·시스템 설정 변경은 없다.

### 이번 재검토의 실행·인계

`focused-01`은 **2026-12-11 00:29:04Z~00:33:20Z, exit0**이다. `BE/`에서 고정 환경의 `./gradlew --no-daemon formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`를 실행해 Library331개와 문서2개를 실제 통과했다. 실패/오류/JUnit skip0이며 복사된 다른 과거 XML은 부분 실행에 포함하지 않는다. 보강한 세 시험도 모두 실제 실행됐다.

전체 검사를 실행하던 중 에이전트 서버가 재시작되었지만 기존 Gradle/기록 프로세스는 계속 실행 중임을 확인했다. 같은 검사를 중복 시작하거나 중단된 것으로 처리하지 않고 그 실행 결과를 기다렸다. `daemon-recovery.json`에 당시 확인을 남겼다. 이는 제품 오류나 DB 시험 skip이 아니다.

`full-01`은 **2026-12-11 00:34:15Z~00:45:29Z, exit1**이다. integrationTest469개 중 기존 `moderationStoryAccessChangesWhileWaiting` 한 개가 `awaitLocks`의 실제 대기 수 기대1/관측0으로 실패했다. 이 실행의 migrationTest/schemaCommentTest/check는 도달하지 않았으며 복사된 과거 XML을 이번 통과로 집계하지 않는다. 부분 시험 통과를 전체 성공으로 재사용하지 않았다.

실패 지점은 HTTP 작업 제출 뒤 DB 대기를 관측하는 시험 함수의1초 제한이었다. 당시 다른 호스트 빌드도 실행 중이었고 load average 급증을 읽기 전용으로 확인했으며 `lock-observation-investigation.json`에 남겼다. 부하만으로 제품 결함 유무를 단정하지 않고, 시험의 요청 도착 여유를5초로 수정했다. 시간 경과가 성공 조건이 되지는 않는다. 실제 `pg_stat_activity.wait_event_type='Lock'`의 정확한 수, 미완료 future, 명령 결과와 별도 연결 최종 상태를 모두 계속 검증한다. 제품의2초 lock timeout·제한된 재시도·권한/저장 동작은 바꾸지 않았다. 다른 프로세스/터미널은 종료하거나 수정하지 않았다. 이 보조 함수가 쓰이는 기존 경합 시험까지 포함해 `full-02`로 영향 검증한다.

`full-02`는 **2026-12-11 00:47:08Z~01:01:16Z, exit0**이다. `BE/`에서 다음 명령으로 수정 영향을 포함한 전체 필수 검사를 실행했다.

```sh
./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar
```

| gate | 이번 최종 결과 |
| --- | --- |
| formatCheck | 실제 실행 통과 |
| koreanDocCheck·architectureTest | 각각2개·3개 실제 재실행 통과 |
| test | 71개 실제 재실행 통과 |
| integrationTest | 469개 실제 재실행 통과, Library331개와 기존 직접 영향 회귀 포함 |
| migrationTest·schemaCommentTest | 각각4개·1개 실제 재실행 통과 |
| check | 합계550개, 실패/오류/JUnit skip0; 이번 full-02에서550개 모두 재실행 |
| bootJar | UP-TO-DATE, S7-D05의 기존 해시와 현재 main354개/패키지354개 byte 일치 |

Kotlin configuration 검사의 조건부 SKIPPED와 Java의 NO-SOURCE는 필수 DB/JUnit skip이 아니다. `supabaseTest`는 이번 미실행이며 과거 복사 XML을550개에 넣지 않았다. `localEnvironmentGuardTest`의3정상/12반례와 선언 문서 검사도 통과했다. 실패 원인·수정 후 영향 재실행을 구분했고, 최종 성공 뒤 같은 전체 검사를 반복하지 않았다.

- 여섯 Test task의201개 입력 manifest SHA256은 모두 `adb1a3e0c7cd9540cda1ec314fe8c6a72ddf84b20673abcd92e4ed555504be4e`이며 현재 파일과 불일치0이다. `execution.json`의 실행 소스/DDL 해시도 불일치0이다.
- bootJar SHA256은 `52c261ff50dae85be7769abe4c5b67b4175e0e30c58f6793f759fa8352efd1ee`로 S7-D05와 같다. 이번 재검토의 제품 코드와 원본 DDL/OpenAPI는 불변이며 기존000→010→020→030과 generated V1~V4 해시도 동일하다. 새 migration·관리 Auth/Storage 객체 변경은 없다.
- 실제 HTTP4479개 표본·35개 연산과252개 형식 위반 반례를 기존 OpenAPI 검사기로 확인했다. 다른23개 제품 연산은 기존 개별 계약 검사와 실제 HTTP 회귀에 포함한다. 스키마 검사를 권한·원본·경합 검증의 대체로 사용하지 않는다.
- 최종 실행은 전용 DB15회·관측 loopback 포트33개다. PostgreSQL17.12/UTF8·`kostolany_integration_stage7`·fixture_admin/foundation_migration/foundation_runtime 역할과 권한을 기존 harness에서 확인했다. 실제 inspect의127.0.0.1:55000→5432, 고정 이미지와 전용 익명 volume `/var/lib/postgresql/data`도 대조했다.
- 종료 컨테이너0·볼륨0·관측 포트 listener0이다. `BE/build/supabase-stage7`은 존재하며 삭제/초기화하지 않았다. 현재 엔진의 과거 Supabase 볼륨 부재 원인이나 보존 여부를 추측하지 않는다. Docker Desktop과 다른 터미널/IDE는 종료하지 않았다.
- FE/Web/medium·DDL/OpenAPI 보존 대상1156개 변경0이며, 재검토 중 제품 코드 변경0이다. 이번에 추가한 회귀3개와 잠금 관측 보조 함수 수정·기록 갱신을 기존 S7-D05 구현에 합쳐 제품7파일·시험2파일·검사기1파일·결과/색인6문서, 총16파일만 로컬 커밋에 인계한다. 생성물과 공급자 자료를 Git에 넣거나 push하지 않는다.
- `final-audit.json`에 실제 counts/입력 manifest·소스/DDL/generated migration·패키지 비교·DB/포트/자원 검사를 보존했다. 실패 실행을 포함한 XML/JSON/log/txt 산출물의 JWT/private key/credential URL/방문 token 패턴 검사는 모두0이다. 실제 비밀값이나 개인 원문을 결과 문서에 복제하지 않는다.

**최종 판정:** 발견한 시험의 관측 시간 가정을 수정하고 영향 검증·최종 코드/규칙 대조를 마쳤다. 확인 범위에서 미해결 제품 오류·계약 누락을 발견하지 못했다. 실제 Supabase/Auth/Storage·FE/기기 연결과 조건부9행/6사안은 계속 잔여이며 실제 공급자·기기·운영 전체의 무결함이나 Medium 전체 재현 완료를 보장하지 않는다. 기존 S7-D05의 FE adapter·신고 묶음 선행 조건을 유지하고 다음 묶음은 착수하지 않는다. 사용자 요청 범위의 로컬 커밋 후 보고하고 정지한다.

<a id="discussion-management-20261210"></a>

## S7-D05 — 응답 반응·토론 관리 (2026-12-10~11, 승인 범위 완료)

**최종 판정:** A→F의 네 제품 API와 기능별 실제 HTTP/PostgreSQL·기존 기능 연결·전체 검사·별도 검토를 마쳤다. 제품58개, 최종 check JUnit547개 실패/오류/skip0이다. 이 중542개는 전체 실행에서 재실행했고 문서2개·architecture3개는 이번 f-02의 동일 입력 결과를 UP-TO-DATE로 확인했다. 아래 과거506개를 이번 결과로 재사용한 것이 아니다. 확인 범위에서 미해결 오류를 발견하지 못했으며 실제 공급자/FE/기기/운영 전체의 무결함이나 Medium 전체 재현 완료를 뜻하지 않는다. 커밋/push·다음 묶음은 수행하지 않았다.

착수 HEAD는 `1f3f6b024bb73284fa4a1cc68a5f3803037a5404`이며 작업 트리는 clean이었다. S7-D01~04의 제품54개·과거506개 결과를 이번 실행으로 재사용하지 않는다. 기존 변경과 다른 터미널 작업을 확인하고 편집 직전 재확인한다. 이번 커밋/push·FE 연결 승인은 없다.

### A — 계약·현재 권한·잠금·추적

| 요구와 FE 행동 | API·DTO·원본 | 구현·시험 연결 |
| --- | --- | --- |
| SOC-008 타인 단일 반응·같은 의도 재시도 | COM017·Mutation<ResponseReaction>·DB-COM-09/SYS-01 → response_reaction/command_receipt | DiscussionManagementController→DiscussionCommands.react→ResponseWrites; moderationReaction 계열 실제 HTTP 시험 |
| SOC-006 open/closed/hidden·현재 owner | COM018·Mutation<Discussion>·DB-COM-06 → discussion | state 명령·상태/응답 조회 버전 독립·최초 생성 경쟁 |
| SOC-006/009 개별 숨김/해제·독립 자식 | COM019·Mutation<Response>·DB-COM-07/08/09 → response/quote/reaction | visibility 명령·일반 표시와 관리 결과·Block 독립 |
| SOC-006 명시 숨김 관리 목록 | COM020·Page<Response>·COM-06/07/08/09 | DiscussionQueries 관리 페이지·batch 현재 author/반응·snapshot |

직접 대조: FUNCTIONAL_SPEC/SOCIAL의006/008/009, API_OUTLINE/COMMUNITY017~020, LIBRARY_COMMUNITY/CONTRACTS·DATABASE·API_COMMUNITY와 통합 DDL/OpenAPI. 현재 FE의 types/createResponseStore/ResponseProvider/ResponsesPanel/ResponseCard/ResponseManagement/responseRows/responseVisibility/mock source·Moderation/comparison 시험을 읽었다. pending 연타와 같은 의도 Retry·계정 수명 폐기는 FE adapter 후속이며 서버 UUID/operationId/네 종류 버전과 FE 집합 version은 같지 않다.

보관 Responses 분석과 실제 `medium/flows/Home/Story detail/Responses/screens/03_sc_9c9af2f5f8ad43c193c0c30ef0974156.png`를 열람했다. 화면의 글쓴이별 박수 수와 Hide replies는 반응 표시 및 화면 접기 근거다. 토론 관리의 모든 화면이 수록되었다고 주장하지 않는다. 미수록 관리/경합 분기는 현재 FE와 확정 상세 계약으로 검증한다. FE/Web/medium은 읽기만 한다.

- 읽기는 REPEATABLE READ와 기존 SnapshotPages, 쓰기는 actor→현재 대상→discussion→response/reaction→receipt 순서다. source 소유는 community, 조율은 collections이며 account→library·reading→library 방향을 유지한다. 다른 모듈 repository 직접 접근이나 shared 권한 엔진을 만들지 않는다.
- 전체 closed/hidden은 새 작성/편집 제한이다. 반응은 상위 접근·타인·개별 비삭제/비숨김·직접 작성자 Block으로 판정한다. FE source처럼 전체 숨김/숨긴 조상만으로 모든 명령을 일괄 금지하지 않으며 결과 공개는 현재 일반 표시 경계를 다시 따른다. 관리 결과는 현재 owner의 별도 투영으로 Block과 숨김 조상 때문에 해제가 막히지 않는다.
- state는 Discussion.version만, 반응은 개인 반응 version과 responsesVersion, visibility는 Response.version과 responsesVersion을 승인마다 증가시킨다. 동일 상태 새 명령도 CAS/receipt를 처리하며 replay는 재적용하지 않는다. 시각 컬럼이 없는 원본에 임의 시각을 추가하지 않고 receipt 처리 시각은 필요한 잠금 뒤 취한다.
- 대안인 자식 hidden 일괄 변경·전체 hidden에 대한 일괄 명령 거절·다른 사용자 배타 잠금·범용 토론 엔진은 기존 재현/소유 계약을 깨거나 불필요하여 사용하지 않는다. 후보 전체 digest의 비용은 기존 페이지 방식과 함께 측정하며 운영 규모 성능을 보장하지 않는다.
- 규칙 연결: BE-ARCH-001/BE-KT-003 계층은 Controller→application→공개 모듈 계약/architectureTest, BE-TX-001/003/004·API-WRITE-001은 CAS/receipt/실제 잠금 대기·rollback, BE-DOC-001은 선언 직전 한글 KDoc/koreanDocCheck, API 입력/오류/페이지는 실제 HTTP와 OpenAPI 반례, QLT-LOOP-001은 단위별 구현→시험→별도 대조→수정 기록으로 확인한다. 실제 규칙 ID는 기존 S7-D03 추적도 함께 유지한다.
- DB migration·Auth/Storage 관리·외부 네트워크·발송·운영 보존 정책은 이번 변경 대상이 아니다. 실제 공급자/FE/기기 연결 단계에서 검증하며 조건부9행/6사안을 유지한다.

환경: Corretto21.0.5/Wrapper8.14.3, Docker Client/Engine28.5.1·Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`·기존 postgres17.12-bookworm 해시를 재확인했다. 시작 컨테이너/볼륨0, `BE/build/supabase-stage7` 존재다. 고정 DOCKER_HOST와 전용 DB 승인 플래그 및 harness의 실제 loopback/DB/UTF8/역할 검증을 사용한다. 시험 데이터는 전용 익명 볼륨, 산출물은 `BE/build/reports/discussion-management-20261210/`이다. 자기 시험 자원만 종료하며 Supabase 복원/초기화·다른 context·prune은 하지 않는다. 과거 볼륨 부재 원인은 추측하지 않는다.

### B~F — 실제 실행 기록

모든 시각은 **2026-12-10 UTC**이며 KST로12월10~11일에 걸친 작업이다. 위치는 `BE/`, 명령은 고정 환경의 `./gradlew --no-daemon`이다. 아래 Library 수치는 **tests/failures/errors/skipped**이며 복사된 다른 과거 XML을 이번 부분 실행으로 집계하지 않는다. 실패를 수정한 후 영향 범위를 재실행했으며 통과할 때까지 원인 없이 반복하지 않았다.

| 실행 | UTC 시각 | 종료 | 실제 Library 결과 | 원인·수정·판정 |
| --- | --- | --- | --- | --- |
| `b-01` | 14:28:44~14:33:06 | 1 | Library 293/1/0/0 | 합성 reference의 evidence 키가 기존 evidenceRef 계약과 달라1실패. fixture 수정, 제품 불변. |
| `b-02` | 14:33:36~14:36:56 | 0 | Library 293/0/0/0 | 수정 영향·B 정상/실패/상한/실제 삭제 경합을 통과하고 별도 검토 후 C 진행. |
| `c-01` | 14:38:45~14:39:44 | 1 | DB 미실행 | 지역 함수형 val 두 곳의 KDoc 누락으로 문서 검사1실패. DB 미실행이며 skip으로 처리하지 않음. |
| `c-02` | 14:40:21~14:43:24 | 0 | Library 299/0/0/0 | KDoc 보완 후 C 상태 버전·최초 생성·현재 관리권과 경합 통과, 별도 검토 후 D 진행. |
| `d-01` | 14:45:47~14:48:43 | 0 | Library 305/0/0/0 | D 원문 보존·부모/자식·Block·숨김과 기존 편집/삭제/답글/반응의 실제 순서 경합 통과. |
| `e-01` | 14:51:09~14:55:42 | 1 | Library 311/1/0/0 | 합성 deleted/hidden 동시 true가 기존 CHECK에 거절되어1실패. deleted의 hidden=false로 fixture 수정, 제품/DDL 불변. |
| `e-02` | 14:56:11~15:00:31 | 0 | Library 311/0/0/0 | E 명시 숨김 집합·관리 결과·RR 읽기·batch/페이지 통과, 별도 대조 후 F 진행. |
| `f-01` | 15:04:10~15:08:24 | 1 | Library 326/3/0/0 | 새 시험 오류 코드 기대값3실패: 접근 철회 RESOURCE_UNAVAILABLE 두 건, profile 조회 장애 WRITE_RETRY_REQUIRED 한 건. 제품/공통 계약 유지·시험 수정. Story 접근 변경·cursor 문맥 교차 시험 추가. |

- b-01/02·d-01·e-02: `formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`.
- c-01/02·e-01·f-01/02: 위 명령에 `architectureTest` 포함. c-01은 문서에서 중단됐고 그 외 기록된 문서2개·architecture3개는 실제 해당 task 실행 로그를 따른다.
- f-02 `15:09:12~15:14:22Z` exit0: Library328개·문서2개·architecture3개 실패/오류/skip0. 세 기대값을 바로잡고 추가 Story 잠금/현재 접근·관리 cursor 문맥 교차를 통과했다. 같은 에이전트의 별도 최종 계약/코드 검토에서 미해결 제품 오류를 발견하지 못했으며 전체 필수 검사로 진행한다. 제3자 독립 리뷰로 표현하지 않는다.
- 개별 실행의 정확한 명령·환경·시각·종료·소스/DDL SHA256은 `BE/build/reports/discussion-management-20261210/<실행>/execution.json`, 로그/JUnit/입력 manifest는 같은 디렉터리에 있다. 생성물은 Git에 넣지 않는다.

### 구현·별도 검토·기술 선택

[전송 Controller](../BE/src/main/kotlin/com/kostolany/server/collections/api/DiscussionManagementController.kt)와 [명령 조율](../BE/src/main/kotlin/com/kostolany/server/collections/application/DiscussionCommands.kt)을 추가하고, [현재 결과/관리 조회](../BE/src/main/kotlin/com/kostolany/server/collections/application/DiscussionQueries.kt), community의 [공개 쓰기](../BE/src/main/kotlin/com/kostolany/server/community/application/ResponseWrites.kt)·[공개 조회](../BE/src/main/kotlin/com/kostolany/server/community/application/Discussions.kt)·[쓰기 원본](../BE/src/main/kotlin/com/kostolany/server/community/infrastructure/ResponseWriteRepository.kt)·[읽기 원본](../BE/src/main/kotlin/com/kostolany/server/community/infrastructure/ResponseRepository.kt)의 필요한 부분만 확장했다. 기존 COM010~016과 library 원본 소유 및 공개 계약을 유지한다.

| 규칙·경계 | 구현 판단·실제 검증 |
| --- | --- |
| BE-ARCH-001·BE-KT-003·DB-MODEL-001 | collections는 현재 account/target/Block을 조율하고 community만 response/discussion/reaction 저장소에 접근. architectureTest의 실제 bytecode/반례·ReadingApiIntegrationTest의58개 제품 mapping 검증. |
| API-SEC-001·API-COMPAT-001 | 엄격한 DTO/EndpointPolicy·현재 관리권. moderationAuthenticationAndTransport 및 각 InputAndOwners/InputAndAccess, 원본 OpenAPI의 실제 HTTP·형식 위반 반례. |
| API-WRITE-001·BE-TX-001/003 | actor→대상→discussion→response/reaction→receipt. 같은 operation은 잠금 전/후 지문 확인 후 현재 결과만 반환. moderationOperationConflictsAndKinds·IndependentVersionsAndActorKeys·DiscardedResponseRecovery. |
| BE-TX-004·QLT-TEST-002 | moderationAtomicFailurePoints가 세 명령×receipt/projection/deferred commit 실패를 주입하고 별도 연결로 원본/receipt 동시 rollback 확인. moderationRetryBudgetAndTimeout은 SQLSTATE40P01/40001 최대2회·잠금 timeout 검증. 실패 transaction에서 후속 SQL을 계속하지 않음. |
| API-LIST-001·DB-INDEX-001 | RR·HMAC에 actor/target/mode/limit/정렬/현재 소유권·Block·상태/응답 버전·프로필/원본 digest 결속. HiddenPagesAndInvalidation·CursorCannotCrossReadModes·ReadSnapshotsOverlapCommands. |
| DB-SCHEMA-001·DB-MIG-001·DB-DOC-001 | 기존000→010→020→030 및 V1~V4 재사용. schemaComment/migrationTest와 DDL HEAD byte 비교. 새 테이블/인덱스/migration/관리 Auth 객체 변경 없음. |
| BE-DOC-001·QLT-LOOP-001 | 제품/시험·private/local/override 선언 직전 한글 KDoc 및 PSI 검사기 반례. 단위별 별도 검토와 실패/수정/재실행 기록. |

[실제 HTTP/PG 시험](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)은 독립 연결·latch/제한 시간·실제 pg lock wait·worker 종료·finally 정리를 사용한다. ReactionDeleteOrdered/VisibilityOrderedWrites/StateFirstCreateOrdered/StateOrderedWithWrites/ReactionOrderedAccessRevocation/ManagementOrderedDeletion/StoryAccessChangesWhileWaiting은 양방향 선행 확정을 확인한다. MultipleReactors는 여러 회원 합계, IndependentParentChildRace는 자식 hidden 독립, ReadSnapshotsOverlapCommands/HiddenReadOverlapsUncommittedRows는 불필요한 actor 배타 잠금 없는 읽기를 확인한다. 순차 실행·응답 순서·sleep을 경합 근거로 사용하지 않는다.

같은 상태의 새 명령도 해당 승인 버전과 receipt를 증가시키고, replay는 과거 appliedVersion과 현재 version을 분리한다. 반응 변경은 Response.version/본문/quote/시각/정렬을 보존한다. visibility는 해당 hidden만 변경하고 자식의 독립 hidden·본문/quote/반응/baseline을 유지한다. 상태 변경은 responsesVersion을 변경하지 않지만 state/version이 페이지 fingerprint에 포함되어 cursor를 무효화한다. 무행 첫 state와 첫 작성은 같은 대상 잠금으로 직렬화한다. 대량 자식 UPDATE·범용 명령 엔진·공유 권한 계층은 이 계약에 필요하지 않아 추가하지 않았다.

[FE mock source](../FE/src/features/responses/data/createMockResponseSource.ts)의 react는 전체 closed/hidden 및 숨긴 조상만으로 일괄 거절하지 않는다. 현재 상위 읽기·직접 작성자 Block·개별 비삭제/비숨김·타인 여부를 확인한 새 명령과, 현재 일반 표시 아래 current 공개를 분리했다. 전체 숨김/숨긴 조상 때문에 current=unavailable일 수 있어도 승인된 반응을 재적용하지 않는다. 관리 조회/결과는 현재 owner만 별도 허용하며 Publication 표시를 관리권으로 확대하지 않는다. 소유자가 Block한 응답은 그 소유자의 일반 표시에서만 제외되고 다른 독자에게 전파되지 않는다.

숨김1개/100개 조회 모두14 SQL이었다. `BE/build/reports/discussion-management-query-plan.json`에 합성 자료의 실제 EXPLAIN을 남겼다. 후보 전체 digest와 tree는 O(n)이며 페이지의 원문만 batch로 읽는다. 카드/응답마다 본문 전문을 재조회하거나 새 인덱스/캐시를 추가하지 않았고 작은 fixture 결과를 운영 규모 성능으로 표현하지 않는다. 1MiB 응답 초과는413이며 본문을 잘라 성공시키지 않는다.

### F — 전체 필수 검사·실행본 일치·종료

`full-01`은 **2026-12-10 15:14:33Z~15:21:35Z, exit0**이다. `BE/`에서 다음 명령을 실행했다. JAVA_HOME/DOCKER_HOST/DB 승인 플래그는 위에서 확인한 환경을 사용했고 대상 확인을 플래그로 대신하지 않았다.

```sh
./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar
```

| gate | 이번 결과 |
| --- | --- |
| formatCheck | 실제 실행 통과 |
| koreanDocCheck | f-02 실제2개 통과·동일 입력 UP-TO-DATE |
| architectureTest | f-02 실제3개 통과·동일 입력 UP-TO-DATE |
| test | 이번 전체 실행71개 통과 |
| integrationTest | 이번 전체 실행466개 통과, Library328개와 기존 직접 영향 회귀 포함 |
| migrationTest | 이번 전체 실행4개 통과 |
| schemaCommentTest | 이번 전체 실행1개 통과 |
| check | 합계547개, 실패/오류/JUnit skip0 |
| bootJar | 실제 재생성, 현재 main354개와 패키지354개 byte 일치 |

compileKotlin/compileTestKotlin·prepareMigrations/processResources/jar는 이번 부분 실행에서 준비한 결과를 UP-TO-DATE로 소비했다. Gradle의 Kotlin configuration 검사는 오류 조건 부재로 SKIPPED이며 필수 DB/JUnit skip과 다르다. `supabaseTest`는 이번 미실행이고 복사된 과거 XML을547개에 넣지 않았다. `localEnvironmentGuardTest`의3정상/12반례와 선언 문서 검사도 통과했다.

- 여섯 Test task의 입력201개 SHA256은 모두 `c9b70d3c70b6fd8d2c57ecc4e6564636305f52d36badcef572b11c6464a55418`이며 현재 입력과 불일치0이다. 문서/architecture 시작 시각15:10:22Z/15:10:28Z는 f-02이며 나머지는 full-01이다. `execution.json`의 소스/DDL 해시도 현재와 불일치0이다.
- bootJar SHA256: `52c261ff50dae85be7769abe4c5b67b4175e0e30c58f6793f759fa8352efd1ee`. 이전 main348개/기존 해시를 이번 결과로 사용하지 않았다.
- library 계약 검사기는 실제 HTTP4449개 표본·35개 기존/신규 연산과252개 형식 위반 반례를 통과했다. 새 네 API의 입력·nullable·Page<Response>·Mutation/current union을 포함한다. 다른23개 제품 연산은 기존 개별 계약 검사/HTTP 회귀로 유지한다. 스키마 성공을 권한/원본/원자성 검증으로 대체하지 않는다.
- 최종 audit은 전용 DB15회·관측 loopback 임시 포트33개를 대조했다. PostgreSQL17.12/UTF8, DB `kostolany_integration_stage7`, bootstrap `fixture_admin`·migration `foundation_migration`·runtime `foundation_runtime` 역할을 기존 harness/권한 시험으로 확인했다. 전체 실행 중 실제 inspect는127.0.0.1:55008→5432, 고정 이미지 SHA256 및 익명 volume `/var/lib/postgresql/data`를 확인했다. 이 볼륨은 자기 Testcontainers 종료로 정리됐고 최종 컨테이너0·볼륨0·관측 포트 listener0이다.
- `BE/build/supabase-stage7` 디렉터리는 존재한다. 현재 엔진에 과거 Supabase 볼륨이 보존되었다고 단정하거나 부재 원인을 추정하지 않는다. Supabase 복원/초기화·다른 context·prune·실제 공급자 접속/변경은 없었다. Docker Desktop 자체나 다른 터미널/IDE 프로세스는 종료하지 않았다.
- 보존 대상 FE/Web/medium·DDL/OpenAPI1156개 변경0, Git HEAD 불변, 새 migration0이다. generated V1~V4의 해시는 직전 S7-D04 audit과 동일하며 적용 checksum/관리 Auth 객체를 바꾸지 않았다. 제품7파일·시험2파일·보조 검사기1파일·결과/색인6문서의 총16개 변경만 남긴다.
- `final-audit.json`에 task별 counts/manifests·소스/DDL/generated V1~V4 해시·패키지 byte 비교·실제 DB 실행/포트·자원·비밀값 패턴 검사를 보존했다. 전체 실행 산출물의 JWT/private key/credential URL/방문 token 패턴 노출0이다. receipt에는 본문/quote 전문이나 token을 저장하지 않으며 HTTP 증거에는 합성 자료와 토큰 제거 표본만 남긴다.

원본 DDL SHA256(각 파일은 HEAD와 byte 동일):

| 원본 | SHA256 |
| --- | --- |
| 000_prerequisites.sql | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| 010_confirmed_structure.sql | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| 020_conditional_measurement.sql | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| 030_internal_support.sql | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |

이번 발견/수정은 합성 reference 키·deleted/hidden 제약 위반·한글 KDoc 누락·시험의 공통 오류 코드 기대값이었다. 실패를 남기고 fixture/시험/문서를 바로잡았으며 제품/DDL 제약을 완화하지 않았다. B~E에서 구현한 제품을 연결·별도 검토한 뒤 추가 수정이 필요하지 않아 전체 검사를 이유 없이 반복하지 않는다.

### 최종 연결·후속 조건

정상/가상0→타인 단일 반응→off/과거 on replay→closed/hidden→작성·편집 제한과 삭제/반응 예외→개별/부모·자식 숨김→관리 목록/해제→공개 철회·목록 삭제·Block·현재 소유권→과거 성공 current→원본/receipt rollback을 연결한다. ConnectsCardsAndOwnerBlock은 실제 rootResponses와 보관 roots90을 구분하고, PreservesOtherBusinessData는 목록/메모/강조/이력/Viewed/관계/설정/알림/측정 원본을 보존한다. 기존 S7-D04의 NEL trim·정규 지문·삭제 commit 실패 quote/반응 복구·숨긴 조상 뒤 replay 회귀를 유지한다.

- 실제 FE 연결 전: 재현용 Story/개인·Publication 목록/응답/quote 자료와 공개 계정 UUID 매핑, 현재 Supabase 환경/마이그레이션/권한 확인, 통제 대역과 구분된 실제 Auth 세션·Storage metadata/파일 조건을 준비해야 한다. 이번에는 공급자나 파일을 접속/변경하지 않았다.
- FE adapter: `article`→`story` typed target/UUID 변환, operationId 재사용·응답 불명 재확인, 개인 reaction/Response/Discussion/responsesVersion을 집합 version과 분리한다. 새 동일 상태 승인과 replay·현재 unavailable 결과·일반/관리 페이지·충돌 재조회·취소/계정 전환/늦은 응답 폐기를 실제 화면에서 검증한다. 기존 UI를 미구현으로 되돌리지 않는다.
- 응답 미소비는 HTTP BodyHandlers.discarding으로 확인했으며 실제 socket 단절 시험으로 표현하지 않는다. 실제 Auth/Storage·FE/OS/기기·운영 성능/장애 경험과 구분한다.
- 다음 후보는 [COM021 신고/선택적 차단 접수·COM022 확정 결과 조회](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-021)다. typed target와 response 부모 검증, 서버 writer 도출, 신고/Block CAS 원자성, actor별 operation 재확인과 Unblock 뒤 옛 요청의 비재차단을 먼저 대조해야 한다. 신고 사유 독립 API·운영 심사/제재·알림·다음 묶음은 구현하지 않았다.
- 조건부9행/6사안 CA-P03·MM-P01·MM-U01·NS-U01·NS-U02·NS-U03 유지(CA-F17/MM-F15는 CA-P03). BE-TX-002 외부 효과/outbox·발송, CONTENT_PIPELINE 작성/발행/수집, 전체 자료 보존/폐기·실제 측정은 후속 기능/정책 확인 때 적용한다.
- 설명할 설계 사례는 상태/응답/개인 반응 버전의 분리, 현재 owner의 관리권과 일반 표시의 분리, 부모 숨김의 파생 처리, target 잠금으로 무행 생성/접근 철회를 직렬화하는 이유, receipt 이후 실패까지 rollback하고 과거 성공은 최신 의도를 되돌리지 않는 과정이다. 금융 업무·실제 운영 경험으로 확대하지 않는다.

<a id="response-commands-rereview-20261210"></a>

## S7-D04 — 추가 재검토·수정·커밋 인계 (2026-12-10, 승인 범위 완료)

**최신 판정:** 응답 본문 공백 처리의 제품 오류1건을 재현·수정하고 회귀 시험4개를 보강했다. 이번 전체check의 JUnit506개는 실패/오류/skip0이며,504개는 전체 실행에서 재실행하고 문서2개는 이번 부분 실행의 동일 입력 결과를 UP-TO-DATE로 확인했다. 수정 후 별도 계약/코드 검토에서 미해결 오류를 발견하지 못했다. 제품54개이며 실제 공급자·FE/기기·운영 전체의 무결함이나 Medium 전체 재현 완료를 뜻하지 않는다.

- 사용자 요청에 따라 COM014~016과 직접 의존의 누락/결함을 재검토하고 검증본을 로컬 커밋한다. 시작 HEAD는 `587b629fcbf542f954f802c58c430a004af767d5`이며 S7-D03의17개 변경 파일은 아직 미커밋이었다. 이전 실행 소스 해시와 현재 파일의 불일치0을 확인하고 해당 변경을 보존했다. 아래 커밋 미승인/미수행은 이전 구현 당시 기록이며 이번 로컬 커밋 승인은 push·다음 묶음 승인이 아니다.
- 발견한 제품 결함: `ResponseBodies`의 Java 정규식 `$`는 최종 U+0085(NEL) 직전에도 일치한다. ECMAScript trim에서 공백이 아닌 NEL 앞의 공백까지 제거하여 작성/편집 원문 및 정규 멱등 지문을 FE와 다르게 만들 수 있었다. 실제 Node trim 결과와 수정 전 제품 단위 시험을 대조해 재현했다. `reproduce-01` 13:33:27Z~13:33:45Z exit1,1개 시험 실패이며 기대 `본문 + SPACE + NEL`, 실제 `본문 + NEL`이었다.
- 수정은 같은 공백 집합을 유지하면서 정규식 경계를 `\A`/`\z`로 바꾼 것이다. NFC·본문 길이·quote 원문·새 사용자 정책을 변경하지 않는다. 인접 목록 이름 규칙은 공백 통합 뒤 명시 문자 trim을 사용하여 같은 `$` 문제가 없음을 대조했다. 새 운영 자료 보정이나 migration을 수행하지 않는다.
- [ResponseBodiesTest](../BE/src/test/kotlin/com/kostolany/community/ResponseBodiesTest.kt)의 단위 회귀1개와 [LibraryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)의 실제 HTTP/일반 PostgreSQL 시험3개를 보강했다. `responseBodyBoundaryPreservesTextAndFingerprint`는 작성/편집/인용의 NEL 앞 공백 보존과 같은 operation의 공백 차이 충돌, `responseDeleteCommitFailureRestoresEveryPayload`는 활성/비활성 반응·인용·baseline·자식이 함께 있는 삭제 commit 실패의 전체 rollback/복구, `responseReplayRespectsHiddenAncestorAndIndependentVersions`는 숨긴 조상 뒤 원문 비공개 replay·해제 뒤 최신 편집 보존·상태 version 상한과 응답조회 version의 독립을 검증한다.
- 현재 접근·개별/전체 hidden 예외·parent 불변·삭제 자리·활성 반응 버전 정리·receipt 현재 결과·잠금 순서를 재대조했다. 테스트 전용 변경 API나 새 endpoint를 만들지 않으며 기존54개 제품 API와 조건부9행/6사안을 유지한다. FE/Web/medium·DDL/OpenAPI는 변경하지 않는다.
- 실행 전 Corretto21.0.5·Wrapper8.14.3, Docker Client/Engine28.5.1과 Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`, 기존 PostgreSQL17.12-bookworm 이미지 해시를 재확인했다. 시작 컨테이너/볼륨0·Supabase 디렉터리 존재다. 기존 전용 Testcontainers의 익명 볼륨·loopback 임시 DB/Spring/JWKS와 역할 검증을 재사용하고 자기 시험 자원만 정리한다. 과거 Supabase 볼륨의 보존/부재 원인은 추측하지 않는다.
- 이번 산출물·시작 파일 해시는 `BE/build/reports/response-commands-rereview-20261210/`에 둔다. 규칙 연결은 BE-KT-002/BE-DOC-001·API-WRITE-001의 문자/지문, BE-TX-001/003/004의 삭제 원자성·현재 결과, QLT-LOOP-001/TEST-002의 재현→수정→회귀이며 S7-D03의 기존 추적을 유지한다. 실제 공급자·FE/기기·socket 단절·알림 발송·반응/토론 관리 API는 이번 미실행 범위다.

- `focused-01` 13:35:17Z~13:39:27Z exit0: 수정 단위1개·문서2개·Library 실제 HTTP/PostgreSQL287개 모두 실패/오류/skip0. 새 회귀와 기존 명령/조회 연결을 통과했다. 이 부분 실행에 복사된 다른 과거 XML은 이번 실행으로 집계하지 않는다.

### 추가 재검토의 최종 실행·원본 일치·인계

- `full-01`: 2026-12-10 **13:39:39Z~13:45:35Z**(KST22:39:39~22:45:35), `BE`에서 기존 고정 환경으로 `./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`, exit0이다. 확인한 Unix socket을 DOCKER_HOST로 지정하고 기존 전용 DB 승인 플래그와 harness의 실제 대상/역할 검증을 함께 사용했다.
- test71·architectureTest3·integrationTest425·migrationTest4·schemaCommentTest1은 이번 전체 실행에서 재실행했다. koreanDocCheck2개는 이번 `focused-01`의 같은 입력 결과로 UP-TO-DATE이며 합계**506개, 실패/오류/JUnit skip0**이다. formatCheck·check·환경 guard의 정상3/거절12개도 통과했다. Kotlin 플러그인 설정검사 SKIPPED·Java NO-SOURCE를 DB 시험이나 JUnit skip으로 계산하지 않는다.
- Library 실제 HTTP/PostgreSQL은287개다. 현재 HTTP 표본3755개·기존31개 operation의 OpenAPI 대조와219개 위반 반례 거절을 확인했다. 새 시험4개는 원문/지문·commit rollback·현재 결과의 회귀이며 기존 S7-D03의 실제 독립 연결/잠금 대기 경합 시험도 함께 재실행했다. 이번에 새 동시성 시험4개를 만들었다는 의미가 아니다. 응답 미소비와 실제 socket 단절 미실행의 구분은 유지한다.
- 여섯 Test task의199개 입력 목록 SHA256은 모두 `81d0408a8e5e934f68fcf2f5db0b24f3695e0dc96af9726c598a69b109faebca`이며 현재 입력과 불일치0이다. `full-01/execution.json`의 실행 소스/DDL 해시도 불일치0이다. DDL000~030은 HEAD와 byte 일치하고 생성 V1~V4·OpenAPI는 불변이며 새 migration은 없다. 아래 S7-D03의198개 입력/502개 결과와 구분한다.
- bootJar는 수정 제품을 반영해 **실제 재생성**했다. SHA256 `37ffd57b4c0af98651ed75c3cd33510451303beefcca205cb22cd7e783809c95`, 현재 main348개와 패키지348개 byte 일치다. compileKotlin/compileTestKotlin/prepareMigrations/processResources/jar는 이번 전체 실행에서 UP-TO-DATE이며 부분 실행에서 컴파일한 현재 결과를 소비했다.
- 최종 audit13:46:38Z exit0: 전용 DB15회·관측 loopback 임시 포트33개, PostgreSQL17.12/UTF8·관리/migration/runtime 역할 분리를 확인했다. 컨테이너0·볼륨0·관측 포트 listener0이다. `BE/build/supabase-stage7`은 존재하지만 과거 볼륨 보존/부재 원인은 판단하지 않는다. 이번 supabaseTest는 미실행이며 복사된 과거 XML은506개 집계에서 제외했다. Docker 전체 초기화·다른 context·실제 공급자 접속은 수행하지 않았다.
- 최종 문서 링크 검사13:47:55Z exit0: 변경 기록/색인6개의1494개 링크·anchor 오류0이다. 기존 추적 검사기의 읽기 전용 링크 함수만 재사용했으며 서비스6 보고서를 덮어쓰지 않았다.13:47:56Z의 실패 실행 포함76개 산출물 검사에서도 JWT·private key·credential URL·방문 token 패턴 노출0, 실행 소스 불일치0·보존 대상 변경0을 확인했다. 상세 결과는 `final-document-links.json`·`final-preservation.json`에 있다.
- 검증본 커밋 범위는 S7-D03의17개 파일과 새 단위 시험1개의 총18개다. 이번 재검토의 제품 수정은 `ResponseBodies` 하나이며 이전 응답 구현을 보존한다. FE/Web/medium·DDL/OpenAPI·기존 사용자 자료는 변경하지 않는다. 산출물은 `BE/build` 아래에만 두고 커밋하지 않는다. 사용자의 이번 로컬 커밋 승인을 적용하되 push·다음 묶음·실제 FE 연결은 수행하지 않는다.
- 다음 응답 반응/토론 관리의 선행 조건과 FE adapter·실제 자료 준비는 S7-D03 인계를 유지한다. 설명할 추가 사례는 Java의 줄 끝 정규식과 FE의 trim 의미 차이를 실제 실패로 재현하고, 원문 보존뿐 아니라 멱등 지문 충돌까지 연결하여 수정·검증한 과정이다.

<a id="response-commands-20261210"></a>

## S7-D03 — 응답 작성·편집·삭제 (2026-12-10, 승인 범위 완료)

**최종 판정:** COM014~016 세 제품 API와 기능별 실제 HTTP/PostgreSQL·기존 조회 연결·전체 검사·별도 검토를 완료했다. 현재 제품54개, 최종 check의 JUnit502개 실패/오류/skip0이다. 이 중 문서2개는 같은 입력으로 이번 `e-03`에서 실행한 결과를 UP-TO-DATE로 재사용했으며 나머지500개는 `full-01`에서 재실행했다. 확인 범위의 미해결 오류는 발견하지 못했다. 실제 공급자·FE·기기·운영 전체의 무결함이나 Medium 전체 재현 완료를 뜻하지 않는다. 커밋/push·다음 기능은 수행하지 않았다.

- 착수 HEAD는 `587b629fcbf542f954f802c58c430a004af767d5`, 직전 제품 구현은 `766d0cdfd2dfec05669bb5193a87e1acbe819ee0`이다. 착수 작업 트리는 clean이며 기존 S7-D01/D02와 검증 산출물을 보존한다. 이번 커밋·push 승인은 없고 FE/Web/medium은 읽기만 한다. 과거51개/466개는 이번 실행 결과가 아니다.
- A→B(COM014)→C(COM015)→D(COM016)→E 연결→F 전체 검사 순서로 구현·시험·별도 대조를 마쳤다. 최초 실패와 수정·재실행은 아래 단계별 기록에 보존한다.
- 환경 재확인: Corretto21.0.5, Wrapper8.14.3, Docker Client/Engine28.5.1, Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`, 고정 PostgreSQL17.12-bookworm 이미지 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`. 착수 컨테이너/볼륨0, `BE/build/supabase-stage7` 존재. 과거 볼륨 보존 여부/부재 원인은 추론하지 않는다. 기존 harness의 loopback 임시 포트·전용 DB·역할/UTF8 검사·자기 익명 볼륨 정리를 재사용한다.
- 정상 산출물과 변경 전 파일 해시는 `BE/build/reports/response-commands-20261210/`에 보존한다. Supabase 시험·복원·실제 공급자·FE/기기는 이번 미실행이며 조건부9행/6사안을 유지한다.

### B — 작성 단계 실행 이력

- `b-01` 12:27:55Z~12:30:14Z exit1: 신규5개 포함253개 중 시험2개 실패. 잘못된 JWT 기대코드와 합성 highlight 소유 열을 수정했다. 제품 오류를 성공으로 숨긴 것이 아니다.
- `b-02` 12:30:54Z~12:33:14Z exit1: 신규8개 포함256개 중 시험3개 실패. 잘못된 surrogate가 HTTP 전송 인코더에서 `?`로 치환되어 정상 입력이 된 시험을 JSON escape 전송으로 바꾸고, Story에 없는 삭제 열 가정을 제거해 실제 Block 접근 철회로 검증한다. 권한 오류 주입의 공통503을500으로 잘못 기대한 시험도 수정했다. 제품 body 정규화는 불변이다.
- 별도 코드 대조에서 명시 잠금 순서를 보강했다. 작성 부모는 discussion 다음에 같은 discussion 조건의 응답 잠금을 얻고 다시 읽는다. replay의 current도 discussion 잠금 아래 조립한다. 타 토론의 잘못된 부모를 배타 잠그지 않는다.

- `b-03` 12:33:59Z~12:36:14Z exit1: 권한 오류 시험의500 기대가 실제 대상 줄에 남아 있어1개 실패했다. 해당 줄을503으로 수정한 `b-04` 12:37:26Z~12:40:09Z exit0:256개 실패/오류/skip0. 작성의 별도 코드/계약 검토와 변경 범위 검사를 완료했다.
- 추가 원본 열람: Replying03의 대상/Cancel/작성 입력, Highlighting03의 본문 강조 표시. 이 화면을 구절 응답 저장 성공으로 해석하지 않는다.

### C — 편집 수용 경계

개별 Response.version CAS와 responsesVersion 증가를 분리한다. 같은 내용의 새 명령도 두 버전을 승인하되 공통 DB의 내용 불변 시각 보존 규칙을 적용한다. 실제 본문 변경은 editedAt을 기록하고 FE와 같이 보관 dateLabel을 제거한다. createdAt/parent/quote/relevance는 유지한다. 전체 hidden·개별 hidden·삭제·타인 편집을 구분하고 정상 replay는 최신 current만 반환한다.

- C `c-01` 12:41:54Z~12:42:27Z exit1: 시험의 CountDownLatch import 누락으로 compileTestKotlin 실패, HTTP 미실행. 명시 타입으로 수정하고 시험 구절의 표현명을 서버 계약 `body`로 바로잡았다. 별도 FE validPassage 대조에서 공백만인 quote 거절 누락을 발견하여 기존 ECMAScript trim 판정과400 회귀를 추가했다. 구절 원문 자체는 변형하지 않는다.

- C `c-02` 12:42:48Z~12:45:03Z exit1:261개 중1개 실패. 목록용403 helper를 재사용하여 응답의 ACTION_NOT_ALLOWED 대신 FORBIDDEN을 반환하는 제품 계약 오류를 발견했다. 기존 목록 계약은 바꾸지 않고 응답 전용 오류로 수정했으며 부모 작성자 Block에도 적용한다.

- C `c-03` 12:45:21Z~12:47:23Z exit0:261개 실패/오류/skip0. 편집 고정 인용·same-state 시각·버전·권한·상한·rollback·CAS 경쟁과 기존 작성/조회 회귀를 통과했다. 별도 오류/잠금/투영 검토 후 D로 진행한다.

### D — 삭제 수용 경계

삭제는 actor→현재 대상→discussion→response→actor ID 정렬 활성 reaction 잠금 아래 확정한다. 개별 숨김/삭제는 거절하지만 전체 closed/hidden은 본인 원문 정리를 막지 않는다. 활성 반응만 false/version+1, 비활성 version은 유지하며 quote/body/baselineClaps를 제거한다. 작성자/부모/기존 자식/dateLabel은 유지한다. 응답·조회·유효 반응 버전의 상한을 모두 확인한 뒤 처리 시각을 취한다. 일반 조회에서 제외되는 삭제 leaf와 명령 current의 삭제 확인은 별개다.

- D `d-01` 12:49:15Z~12:51:35Z exit1:267개 중1개 실패. 합성 reference_display의 근거 키를 `evidence`로 잘못 넣어 실제 CHECK가 거절했다. 기존 물리 DDL/OpenAPI와 읽기 시험의 `evidenceRef`로 fixture를 수정한다. 제품/DDL 제약을 완화하지 않는다.

- D `d-02` 12:51:55Z~12:54:13Z exit0:267개 실패/오류/skip0. 별도 ACCOUNT 쓰기 시각 대조에서 편집/삭제의 기존 createdAt/editedAt 하한 전달 누락을 발견했다. `ListMutations.time(floor)`를 재사용하고 미래 원본 시각 시험을 추가했다. 세 명령 각각 receipt/응답 구성/지연 commit 실패 주입도 보강하여 재검증한다.

- D `d-03` 12:55:04Z~12:57:24Z exit1,269개 중1개 실패. 시각 하한 제품 수정과 실패 지점2개 시험을 포함한다. 시각 시험이 receipt의 실제 열 `completed_at`을 `created_at`으로 잘못 조회하여 실패했다. 실제 원본 열을 대조해 시험을 수정했으며 제품 시각/rollback 처리를 바꾸지 않는다.

- D `d-04` 12:57:44Z~13:00:11Z exit0:269개 실패/오류/skip0. 시각 하한과 세 명령 각각의 receipt/현재 결과/지연 commit 실패 및 같은 명령 복구를 통과했다. 최종 삭제 원문·반응·자식·잠금 대조 후 E 연결 검증으로 진행한다.

### E — 연결 검증

실제 쓰기와 기존 루트/답글 snapshot overlap, 카드 rootResponses, 현재 revision 잠금 후 선택 재검사, 두 작성자의 최초 토론 생성, 같은 operation/서로 다른 입력·명령 종류, 실제 Block/공개 철회/삭제와 쓰기 순서를 검증한다. 반응·토론 상태·revision의 아직 없는 변경 API는 전용 DB 합성 transaction으로만 준비한다. 응답 미소비 시험은 socket 단절 시험과 구분한다. OpenAPI 검사기는 COM014~016 입력/nullable/current union/DELETE 헤더의 위반 반례를 추가한다.

- E `e-01` 13:04:42Z~13:08:18Z exit1:282개 중1개 실패(architecture3개는 통과). leveled facts의 마지막 빈 문단까지 무조건 전체 선택한 시험은 실제 선택 가능 끝 경계를 벗어나409가 맞다. 유효 문단 끝까지의 성공과 빈 문단 뒤 두 LF까지 포함한 거절을 각각 검사하도록 수정했다. 제품 SelectionDocument/PassageReading은 유지한다. 보존 비교에는 알림4개 원본도 명시적으로 포함한다.

- E `e-02` 13:08:35Z~13:11:33Z exit0:282개 실패/오류/skip0. 유효 선택 범위와 비선택 경계 및 업무 원본 보존을 통과했다. 별도 검토에서 직접 부모 Block과 일반 독자/소유자의 조상 Block 차이, 비활성 반응의 최대 버전 보존2개를 더 명시하여 `e-03`에서 검증한다.

- E `e-03` 13:14:44Z~13:19:08Z exit0:284개 실패/오류/skip0. 일반 독자의 직접 부모 Block403과 조상만 Block한 경우의 답글 허용, 소유자의 조상 Block409, trim 지문 replay/다른 대상 충돌, 비활성 최대 버전 반응의 보존을 통과했다. 별도 최종 코드/계약 검토에서 미해결 제품 오류를 발견하지 않았으며 전체 필수 검사로 진행한다.

### A — 계약·잠금·추적

| 요구·행동 | 계약·원본 | 구현·검증 연결 |
| --- | --- | --- |
| REQ-SOC-005 댓글/다단계 답글·재전송 | COM014, Mutation<Response>, DB-COM-06/07·SYS-01 → app.discussion/response/command_receipt | ResponseCommandController→ResponseCommands→ResponseWrites/ResponseWriteRepository; responseCreateAndReplyLifecycle·responseCreateConcurrentFirstAndReplay |
| REQ-READ-004 구절 응답 | Passage·cv1 revision/representation·UTF-16; DB-COM-08 → app.response_quote | 기존 PassageReading.resolve의 Story 잠금 후 재조회/선택 검증; responseCreateQuoteValidation |
| REQ-SOC-005/006 본인 편집·삭제 | COM015/016, Response.version·responsesVersion 분리, 인용/반응 정리 | ResponseCommands.edit/delete→ResponseWrites; responseEditLifecycleAndQuote·responseEditStateAndReplay·responseDeletePayloadReactionAndChildren·responseDeleteAndReplyRealLockOrder |
| REQ-SOC-006/009 현재 표시·직접 자식 자리 | 기존 COM010~013·ResponseTree·현재 owner Block | DiscussionQueries의 제품 읽기 유지·commandResult 현재 공개; responseCommandsConnectCardsCountsAndCurrentMetadata·responseQueriesOverlapActualCommands |

FE `responses/types/createResponseStore/ResponseProvider/ResponsesPanel`, mock source의 원시5000 UTF-16·ECMAScript trim·작성/편집/삭제 분기, responseRows/responseVisibility·ResponseCard/ResponseQuoteBlock·Passage 선택 계약을 직접 대조한다. 서버는 FE 임시 응답 ID/authorName을 받지 않고 검증 AppUser·서버 UUID를 사용한다. 필수 nullable parentId/quote는 생략과 명시 null을 구분한다. FE 집합 version과 서버 state/응답조회/개별응답 version은 별개다.

보관 분석은 Responses/Commenting a story/Editing a response/Deleting a response/Replying a response 및 Highlighting a phrase를 사용한다. 이번 실제 원본 열람은 작성02 `sc_cebfd0...`, 편집03 `sc_081797...`, 삭제03 `sc_aa1b32...`이며 전체 원본을 재확인했다고 계산하지 않는다. 편집 화면의 “Replying” 문구는 새 답글이 아니라 편집 흐름이라는 분석과 일치한다. 삭제 성공 토스트의 수치는 가려져 있어 집계 증거로 사용하지 않는다. 미수록 취소·동시성·숨김/삭제 부모 분기는 확정 FE/DB/API 계약으로 시험한다.

선택 이유: collections가 account/current target/reading 구절을 조율하고 community가 응답을 소유한다. community→reading 역방향 의존이나 shared 업무 권한을 추가하지 않는다. actor→Story/List→discussion→response/reaction→receipt 순서를 사용하며 target 잠금이 토론 무행의 최초 생성도 직렬화한다. 동일 operation은 잠금 전/후 확인하고 가변 접근/부모/revision 검사로 과거 성공을 다시 실행하지 않는다. 현재 결과는 기존 DTO 투영을 재사용하되 삭제 자리 확인과 일반 목록 표시를 구분한다. 일반 GET에 쓰기를 넣거나 상태 version을 응답조회 version으로 대체하지 않는다.

새 migration은 현재 불필요하다. 원본000→010→020→030·V1~V4의 이미 있는 COM06~09/SYS01을 사용한다. 상대 작성자 AppUser 배타 잠금·전역 SERIALIZABLE·범용 권한/멱등 엔진은 도입하지 않는다. 대상별 직렬화는 동시 쓰기 처리량 비용이 있으므로 운영 규모 성능 보장으로 표현하지 않는다.

규칙 연결: BE-ARCH-001(공개 application 경계), BE-KT-002/003·BE-DOC-001(명시 DTO·Unicode·KDoc), BE-TX-001/003/004(원자성·중복·잠금·실패), API-SEC-001/WRITE-001/LIST-001/COMPAT-001(입력/현재 접근/현재 결과/OpenAPI), DB-SCHEMA-001/MIG-001(기존 제약/불변 migration), QLT-LOOP-001/TEST-001/002(단위별 검토와 실제 PG)를 적용한다. BE-TX-002의 외부 이벤트·발송, CONTENT_PIPELINE 수집/발행, Storage/실제 공급자, FE 기기 수명은 제외된 후속 기능 착수 시 적용하며 이번 응답 저장 성공으로 완료 처리하지 않는다.


### F — 최종 검토의 연결 근거

이번 수정은 [전송 Controller](../BE/src/main/kotlin/com/kostolany/server/collections/api/ResponseCommandController.kt), [명령 조율](../BE/src/main/kotlin/com/kostolany/server/collections/application/ResponseCommands.kt), [community 공개 쓰기](../BE/src/main/kotlin/com/kostolany/server/community/application/ResponseWrites.kt), [본문 규칙](../BE/src/main/kotlin/com/kostolany/server/community/domain/ResponseBodies.kt), [원본 저장](../BE/src/main/kotlin/com/kostolany/server/community/infrastructure/ResponseWriteRepository.kt)와 기존 DiscussionQueries/Discussions/DiscussionRepository의 필요한 직접 경계에 한정한다. [실제 HTTP/PostgreSQL 시험](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)과 기존 ReadingApiIntegrationTest의 제품 endpoint 집계를 연결한다. 원본 API/DDL과 FE는 변경하지 않는다.

| 규칙·수용 조건 | 구현 위치·판단 | 실제 검증 근거 |
| --- | --- | --- |
| BE-ARCH-001/002·BE-KT-003 | collections가 account/reading/library/community 공개 계약을 조율, repository는 소유 모듈 내부만 사용 | architectureTest, Controller 직접 repository 접근·순환 검사 |
| API-SEC-001·BE-KT-002·BE-DOC-001 | 필수 nullable parent/quote, 엄격 JSON/header, raw5000 UTF-16·ECMAScript trim·NFC 불변 | responseCreateInputAndAuthentication·responseEditInputAndOwnership·responseDeleteTransportAndIdentity·responseCommandsAuthenticationAndTransport, koreanDocCheck |
| BE-TX-001/003·API-WRITE-001 | actor→target→discussion→response/active reaction→receipt, 같은 단계 actor ID 정렬, 상태/조회/개별/관계 버전 구분 | responseFirstDiscussionAcrossActors·responseOperationConcurrencyAndIsolation·responseEditConcurrentCas·responseDeleteAndReplyRealLockOrder |
| REQ-READ-004·API-COMPAT-001 | 기존 PassageReading의 불변 revision/representation·UTF-16 검증과 잠금 후 재조회 | responseQuotesAcrossRepresentationsAndSelectionBoundaries·responseQuoteWaitsForRevisionCommit, written/reference/leveled·네 설명 수준·정책/빈 자료·surrogate/조합형/LF |
| BE-TX-004·QLT-TEST-002 | 원본/quote/반응/조회 버전/receipt 원자성, 실패 transaction을 버리고 제한된 재시도 | responseCommandFailurePointsRollbackAndRecover·responseRetryBudgetAndLockTimeout, 세 명령 각각 receipt/응답 구성/지연 commit 실패와 별도 연결 비교 |
| API-LIST-001·BE-QUERY-001 | 기존 RR 읽기와 cursor에 현재 쓰기 결과·실제 집계 반영, 삭제 자리/미삭제 root 수/보관 숫자 분리 | responseQueriesOverlapActualCommands·responseCommandsConnectCardsCountsAndCurrentMetadata, 진행 중 조회와 실제 쓰기 overlap·과거 cursor409 |
| DB-MIG-001·DB-SCHEMA-001·DB-DOC-001 | 원본000~030·생성 V1~V4 불변, 새 migration 없음 | migrationTest·schemaCommentTest·원본/실행 해시 비교 |
| QLT-LOOP-001·QLT-GATE-001·QLT-OPS-001 | 각 단계 검토·실패 수정·영향 재검증, 고정 도구·전용 loopback 자원·비밀값 비노출 | 단계별 execution.json/gradle.log/XML, 최종 audit·OpenAPI 반례·변경/자원 보존 검사 |

- 별도 검토에서 공백만인 quote 입력 검증, 응답 권한 오류 코드, 편집/삭제 시각 하한을 수정했다. 테스트 입력/기대값의 잘못은 위 실패 기록과 구분한다. 동일 본문의 새 편집은 두 승인 버전을 증가시키되 editedAt/dateLabel을 유지하고, 실제 편집은 createdAt/parent/quote를 유지하면서 editedAt을 기록하고 dateLabel만 제거한다.
- 토론 무행의 최초 생성은 Story/List 잠금과 기존 unique를 함께 사용한다. 전역 SERIALIZABLE이나 상대 작성자 배타 잠금을 추가하는 대안은 채택하지 않았다. 같은 대상의 쓰기는 직렬화 비용이 있고 current 구성은 기존 토론 구조 읽기를 소비한다. 작은 합성 결과를 운영 규모 처리량 보장으로 표현하지 않는다.
- 핵심 경합은 독립 연결의 실제 pg_stat_activity Lock 대기를 확인한 뒤 선행 거래를 확정했다. actor/target/discussion/reaction 잠금, 삭제↔reply, revision 교체, Block/공개 철회/삭제를 포함한다. 순차 시험을 동시성으로 계산하지 않는다. 읽기 overlap은 latch로 RR snapshot 진입을 관측하며 actor 배타 잠금을 추가하지 않았다.
- 응답 미소비는 HTTP BodyHandlers.discarding으로 서버 commit과 클라이언트 본문 인지를 구분했다. 세 명령의 같은 operation 재전송과 현재 조회 복구를 확인했으며 실제 socket 단절·FE 취소/계정 전환/기기 동작은 이번 미실행이다.
- 실패 주입의 trigger/권한/지연 constraint는 전용 DB에만 두고 finally로 복구했다. 합성 토론 관리/반응/revision 변경을 미구현 관리·반응·발행 API의 완료로 계산하지 않는다. 이력·강조·목록·관계·설정·알림 원본 보존은 별도 assertion으로 확인한다.

### FE adapter·다음 묶음·설명할 설계 사례

- 현재 작성/답글/구절/편집/삭제 UI는 구현되어 있다. 연결 단계에서 FE 임시 ID를 서버 UUID로 치환하고, 같은 계정/대상의 결과 불명 요청은 같은 operationId와 같은 입력으로 확인한다. Response.version과 Discussion.version·responsesVersion을 구분하며 편집 충돌은 초안을 보존하고 재조회한다. 자동 새 댓글 생성이나 최신 버전으로 무조건 덮어쓰기를 하지 않는다.
- parentId/quote의 명시 null, 원시 body 한도와 trim, 서버 cv1 표현/UTF-16 좌표를 adapter에 반영한다. 서버 삭제 body=null과 FE 자리 표현, 과거 appliedVersion과 현재 current를 구분한다. 후속 편집/삭제 뒤 replay의 current를 과거 원문 echo로 해석하지 않는다. 제출 후 닫기·취소·A→B→A의 늦은 응답 폐기는 실제 연결/기기에서 검증한다.
- 실제 연결 전에 재현용 Story/List/Response UUID와 revision/representation·인용 근거, 허용된 Auth 신원/세션과 비밀 주입 경로, 필요한 사진 metadata/별도 파일 접근 자료를 준비한다. 운영 카탈로그 import·실제 Auth/Storage 접속을 이번에 수행한 것이 아니다. Supabase 로컬 과거 실행 근거와 이번 일반 PostgreSQL 시험은 별도다.
- 다음 후보는 COM017 응답 반응과 COM018 토론 상태·COM019 숨김 관리·COM020 숨김 응답 조회다. actor→target→discussion→response/reaction 잠금, 관계/응답/토론 버전, 삭제 후 반응 효력, closed/hidden 예외, 현재 소유권과 Publication 관리권 제외, 기존 페이지 무효화를 선행 수용 조건으로 삼는다. COM021 신고·알림/발송은 별도 범위이며 이번에 착수하지 않는다.
- 직접 설명할 사례는 최초 토론/작성 중복 방지, revision 변경 중 정확한 UTF-16 인용 확정, 삭제 선행 시 늦은 답글 거절, 원본/인용/반응/receipt의 commit 실패 rollback, 성공 replay와 현재 공개 결과의 분리다. 이 검증을 실제 금융 업무·운영 규모·공급자 운영 경험으로 확대하지 않는다.
- 조건부9행/6사안 CA-P03·MM-P01·MM-U01·NS-U01/02/03을 유지한다. CA-F17/MM-F15는 같은 CA-P03이다. 응답 원문 정리는 전체 보존/폐기 정책이나 알림 발송·읽기 측정 완료가 아니다. 실제 FE/프로젝트/기기 검증과 Medium 전체 재현 판정은 후속이다.

### 최종 전체 실행·해시·자원 확인

`full-01`: 2026-12-10 **13:19:37Z~13:26:48Z**(KST22:19:37~22:26:48), `BE`에서 다음 명령을 실행해 exit0이다. Corretto21.0.5·Wrapper8.14.3·확인한 Unix socket을 명시한 기존 환경과 `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`를 사용했다. 승인 플래그와 별도로 harness가 전용 DB 주소/버전/UTF8·관리 역할을 출력하고 migration/runtime 권한 검사를 수행했다. 자격·서명키는 출력하지 않는다.

```sh
./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar
```

| 필수 gate | JUnit | 이번 full-01 실행 상태 |
| --- | ---: | --- |
| test | 70 | 재실행·통과 |
| koreanDocCheck | 2 | e-03의 같은 입력·성공 결과 UP-TO-DATE |
| architectureTest | 3 | 재실행·통과 |
| integrationTest | 422 | 재실행·통과 |
| migrationTest | 4 | 재실행·통과 |
| schemaCommentTest | 1 | 재실행·통과 |
| 합계 | **502** | 실패/오류/JUnit skip **0/0/0** |

- formatCheck·check도 성공했고 bootJar는 **이번 실제 재생성**이다. compileKotlin/compileTestKotlin/prepareMigrations/processResources/jar는 UP-TO-DATE다. Kotlin 플러그인 설정검사 SKIPPED와 Java NO-SOURCE는 JUnit skip이나 DB 미실행을 뜻하지 않는다. 과거466개를 이번 결과로 재사용하지 않았다.
- LibraryApiIntegrationTest는 기존248개+이번36개=284개다. 작성8·편집5·삭제8·연결/최종 경계15개이며 각각 여러 입력/실패/경합 분기를 포함한다. 기존51개 API의 전체 회귀는 모든 integration suite와 기존 계약 검사기를 실행해 확인했다. 실제 HTTP 표본3730개·LIB22/COM9개 operation의 기존 OpenAPI 대조와219개 위반 반례가 통과했다. 스키마와 별도로 권한·현재 저장 원본·집계·rollback을 assert했다.
- 여섯 Test task가 결속한198개 입력 목록 SHA256은 모두 `fd0519911d785614d01a03e42a88f5ae040624556803f144e4a0af862a011702`이며 현재 파일과 불일치0이다. `full-01/execution.json`의 전체 실행 소스/DDL 해시도 불일치0이다. 원본000/010/020/030은 착수 HEAD와 byte 일치하고 OpenAPI/검증 원본은 불변이다. 새 migration·Auth/Storage 관리 객체 변경은 없다. 기존 생성 V1~V4의 해시는 `final-audit.json.generatedMigrations`에 보존했고 migration 재실행을 통과했다.
- bootJar SHA256은 `60e4a5cac0e3ea5046f071b60ffccf5e71b5c32b920feac28a93f53d53ced4f6`이다. 현재 main348개와 패키지348개가 byte 일치한다. 제품8개 파일(신규5·기존3), 시험2개, 보조 검사기1개, 기록/색인6개를 변경했다. FE/Web/medium과 원본 DDL/OpenAPI의 변경은0이며 실제 착수 HEAD를 유지한다.
- 추적표 양방향 검사는 원본을 덮어쓰지 않는 `static-01/project` 사본에서13:19:18Z~13:19:21Z exit0으로 수행했다. 기존80개 요구/73개 논리 테이블/115개 API의 연결과 조건부9행/6사안을 보존했다. 이는 전체 요구를 새로 설계 검토하거나 공급자를 검증한 결과가 아니다. 초기 연결 문서7개의1499개 링크/anchor 오류0을 확인했다. 최종 기록 추가 뒤13:29:21Z에 기존 링크 함수만 실행해 변경 문서6개의1488개 링크/anchor 오류0·exit0을 확인했으며 전체 추적/DB 시험을 다시 실행하지 않았다.
- 최종 audit13:27:15Z exit0: 전용 DB15회·관측 loopback 임시 포트33개, PostgreSQL17.12/UTF8·fixture_admin 및 foundation_migration/foundation_runtime 분리를 확인했다. 컨테이너0·볼륨0·관측 포트 listener0이다. 이번 시험 자원만 정리했고 Docker 전체 초기화/prune·다른 context 접속을 수행하지 않았다.
- `BE/build/supabase-stage7` 디렉터리는 존재한다. 현재 엔진의 볼륨0과 과거 Supabase 검증 기록은 별개이며 과거 보존 여부나 부재 원인을 추측하지 않는다. supabaseTest는 이번 **미실행**이고 복사된 과거 XML은502개 집계에서 제외했다. 실제 Supabase 프로젝트·Auth/Storage·카탈로그·FE/기기 연결도 미실행이다.
- 이번 최종 log/XML/JSON/text의 JWT·private key·credential URL·방문 token 패턴 노출 수는0이었다. 실패 실행까지 포함한384개 산출물도13:29:21Z에 같은 패턴 노출0·exit0으로 확인했다. 정상 산출물은 모두 `BE/build/reports/response-commands-20261210/`에 있으며 Git에 포함하지 않는다. 실제 비밀값이나 사용자 원문을 시험 자료로 사용하지 않았다.

<a id="discussion-rereview-20261210"></a>

## S7-D02 — 추가 재검토·커밋 인계 (2026-12-10, 승인 범위 완료)

**최신 판정:** 제품51개·제품 코드/DDL/OpenAPI 불변, 실제 HTTP/PostgreSQL 시험3개 보강. 이번 최종 전체check466개 통과·실패/오류/JUnit skip0이며 검토 범위에서 미해결 오류를 발견하지 못했다. 사용자 요청에 따라 아래 검증본5개 파일을 로컬 커밋에 인계한다. push·다음 기능·실제 공급자/FE/기기 연결은 수행하지 않는다.

- 사용자 요청으로 COM010~013의 추가 검토와 필요한 보완·로컬 커밋을 수행한다. 착수 HEAD `766d0cdfd2dfec05669bb5193a87e1acbe819ee0`, 작업 트리는 clean이었다. S7-D01의463개는 과거 실행이며 이번 결과는 아래에 구분한다.
- 최종 제품6개 파일과 공개 의존, FE responseRows/responseVisibility·상세 DTO/COM010~013·DB COM06~09의 제약을 다시 대조했다. 소유자와 일반 독자의 Block 차이, 삭제 자리 직접 자식 규칙, closed의 읽기/삭제와 작성/편집 권한 구분, 전체 hidden의 조회 경계, guest·미초기화 신원, quote/반응/프로필의 snapshot을 검토했다. 제품 코드·DDL·OpenAPI의 수정이 필요한 오류는 발견하지 않았다.
- 보관 응답 metadata의 타입/null/안전 정수는 기존 `app.reference_metadata_valid(...,'response')` CHECK가 보장한다. 없는 선택 필드의 기본값을 잘못된 저장 타입의 허용으로 확대하지 않는다. quote의 Story 결속·UTF-16 길이 무결성 오류는 일부 결과나 빈 성공으로 바꾸지 않는다. 정확한 본문 substring 저장 검증과 응답 작성 API는 다음 묶음의 책임을 유지한다.
- 검증 누락을 보강하여 아래 실제 HTTP/PostgreSQL 시험3개를 추가했다. 제품 정책이나 API는 변경하지 않는다.

| 추가 시험 | 확인할 계약·관측 |
| --- | --- |
| discussionTypedPagesAndIndependentVersions | 같은 UUID의 story/list 실제 토론·응답과 cursor 격리, 상태 version만 또는 responsesVersion만 변경해도 루트/답글의 과거 cursor409, 다른 typed target의 페이지는 유지 |
| discussionStateTransitionsOverlapAllReads | open→closed/hidden을 네 GET의 진행 중에 별도 연결에서 commit, latch로 실제 query overlap 확인, 이전 RR snapshot과 후속 권한/집계/404 분리, worker/finally 정리 |
| discussionQuoteIntegrityAndRecovery | 조합형 한글·이모지·LF의 UTF-16 quote, 다른 Story/revision 또는 길이 손상에서 루트/답글/직접 조회500·원문 비노출·GET 무변경, 원본 복구 후 동일 조회 |

- 규칙 연결: API-SEC-001/API-LIST-001의 현재 공개·cursor 분리, BE-TX-001/003/004의 실제 거래 snapshot, BE-QUERY-001의 페이지 일관성·원문 크기, BE-DOC-001의 신규 시험 KDoc, QLT-LOOP-001/QLT-TEST-002의 검토→보강→실제 검증을 적용했다. 기존 아키텍처·기능별 추적은 S7-D01을 재사용한다.
- 환경 재확인: Docker Client/Engine28.5.1, socket `/Users/jaegeunsong/.docker/run/docker.sock`, 고정 `postgres:17.12-bookworm` 이미지 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`, Corretto21.0.5/Wrapper8.14.3. 시작 시 컨테이너/볼륨0·Supabase 디렉터리 존재. 기존 harness가 대상/DB/UTF8/역할과 loopback 임시 포트를 검사하며 자기 컨테이너/익명 볼륨만 정리한다. Supabase 복원·실제 공급자 접속·새 환경 설정은 없다.
- 산출물은 `BE/build/reports/discussions-rereview-20261210/`에 보존한다. 전체 필수 gate의 이번 실행 결과·소스 일치·자원 종료 확인은 아래에 기록했다. 응답 변경 API·FE 연결·조건부9행/6사안은 잔여다.

### 추가 검토의 실패·수정 이력

`full-01`: 2026-12-10T08:27:43Z~08:31:04Z, `BE`에서 고정 환경으로 `./gradlew --no-daemon formatApply formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`, exit1. 추가 시험 중2개가 합성 토론의 responses_version 기본값을1로 잘못 가정하여 각각 기대2/실제1, 기대1/실제0으로 실패했다. 상세 DATABASE DB-COM-06과 원본010 DDL의 기본값0을 재확인하고 시험 기대값만 수정했으며, 무행이 아닌 실제 토론의 stateVersion1/responsesVersion0도 직접 assert했다. SQL fixture 삽입을 아직 없는 제품 응답 쓰기 명령으로 간주하지 않는다. 이번 제품 코드·DDL에 오류를 수정한 것으로 기록하지 않는다.

첫 실행의 실패/입력 해시/XML을 보존했다. integrationTest 실패로 뒤의 migrationTest/schemaCommentTest/check는 실행되지 않았으며 사본에 남은 과거 XML을 이번 성공으로 집계하지 않는다. 수정 후 전체 gate는 별도 `full-02`에 재실행하여 결과를 분리한다.

### 수정 후 전체 검사·최종 검토·인계

- `full-02`: 2026-12-10T08:31:19Z~08:37:31Z(KST17:31:19~17:37:31), `BE`에서 첫 실행과 같은 명령·고정 환경으로 exit0. formatCheck·koreanDocCheck·architectureTest·test·integrationTest·migrationTest·schemaCommentTest·check·bootJar 모두 통과했다. JUnit은 test70+문서2+아키텍처3+통합386+migration4+schema1=**466개**, 실패/오류/skip0. LibraryApiIntegrationTest는248개이며 새3개 모두 실제 실행·통과했다.
- 이번 HTTP3221표본·28개 기존 operation의 OpenAPI 대조와176개 위반 반례 거절을 확인했다. 검사기 코드 자체는 변경하지 않았다. 추가 시험의 본문·조상·권한·버전·실제 DB 저장 상태 assertion은 스키마 검사와 별개로 수행했다.
- 최종 별도 검토에서 새 테스트의 초기 version1/responsesVersion0, typed target별 cursor, 네 GET의 snapshot 시작/commit 관측, closed의 canDelete 보존과 hidden 직접 이동404, quote 복구/finally 및 worker 종료를 재확인했다. 제품 동작을 새 정책으로 바꾸지 않았고 이번 검사에서 미해결 오류를 발견하지 않았다.
- 여섯 Test task의193개 입력 목록 SHA256은 모두 `4e4a5b36e5f3c3c4fb2489c6af5b8821006ea71ff8713d1d24fde7427a0590bb`, 현재 입력과 불일치0이다. 기존4개 원본 DDL 해시는 S7-D01과 같으며 HEAD와 byte 일치한다. V1~V4/검증 원본 변경·신규 migration은 없다.
- bootJar는 이번 **UP-TO-DATE**였으며 SHA256 `3284e26808c3f5330fb34685556ff48be201a025e7e6d634e497192ebbd0121f`로 기존 해시와 같다. 현재 main340개와 패키지340개 byte 일치도 다시 확인했다. 새 jar를 생성했다고 기록하지 않는다.
- 실제 전용 DB15회·loopback 임시 포트33개, PostgreSQL17.12/UTF8·migration/runtime 역할 확인을 포함했다. 종료 audit에서 컨테이너0·볼륨0·관측 포트 listener0이다. Supabase 디렉터리는 존재하며 supabaseTest는 이번 미실행·과거 XML 집계 제외다. 과거 볼륨의 보존/부재 원인은 추측하지 않고 다른 context/원격/실제 공급자에 접속하지 않았다.
- 변경은 `LibraryApiIntegrationTest.kt`와 이 기록·EXECUTION_PLAN·BE/README·IMPLEMENTATION_STATUS의5개 파일이다. 제품/FE/Web/medium/원본 DDL/OpenAPI는 착수 커밋과 동일하다. 비밀값 패턴 검사는 이번 log/XML/JSON/text에서 JWT·private key·credential URL 노출0이었으며 실제 공급자 자료를 사용하지 않았다.
- 다음 후보 COM014~016과 실제 FE adapter·카탈로그/프로젝트/기기 선행 조건은 S7-D01 인계를 유지한다. 현재 검토 범위의 판정이며 실제 운영 전체의 무결함이나 Medium 전체 재현 완료를 보장하지 않는다.

<a id="discussion-final-20261210"></a>

## S7-D01 — 토론·응답 조회 구현·최종 검증 (2026-12-10, 승인 범위 완료)

**최신 판정:** COM010~013 네 제품 GET의 구현·기능별 실제 HTTP/일반 PostgreSQL·연결 검증과 별도 검토를 완료했다. 제품51개, 이번 전체check463개 통과·실패/오류/JUnit skip0이다. 현재 확인 범위의 미해결 오류는 발견하지 못했다. 실제 공급자·기기·운영 전체의 무결함이나 Medium 전체 재현 완료를 뜻하지 않는다. 커밋/push·다음 기능은 수행하지 않았다.

- 착수 HEAD `d007dfbaf75fb4e275c44c92b237521dc92319ef`, 작업 트리 clean. 기준은 박수 구현·S7-R02이며 과거 434개 시험을 이번 결과로 재사용하지 않는다.
- 승인 범위는 COM-010~013의 네 제품 GET과 직접 읽기·회귀·격리 검증이다. 응답 작성/수정/삭제, 반응/토론 상태 변경, 알림 읽음, FE 연결은 후속이다.
- 기존 collections 조율→community 원본, account/content/library/reading 공개 query 방향을 유지한다. community에서 reading을 역참조하거나 GET으로 discussion을 생성하지 않는다.
- 권한·본문·현재 프로필·집계는 REPEATABLE READ의 한 snapshot을 사용한다. actor 배타 잠금 없이 조회 시작 당시의 commit 상태를 읽고 다음 요청은 새 상태를 확인한다. 페이지 사이에는 거래를 유지하지 않고 기존 HMAC snapshot이 변경을 거절한다.
- 직접 대조: FE `responses/responseVisibility.ts`, `responseRows.ts`, panel/preview/store 및 DB/API CONTRACTS·DATABASE·API_COMMUNITY. 소유자가 보는 Block만 해당 응답/하위에 적용하며 일반 독자의 개인 Block을 모든 응답에 확대하지 않는다.
- 삭제 자리/childCount는 필터 적용 후 직접 자식의 `!deleted || 직접 자식 존재` 판정을 따른다. 전체 후손 중 살아 있는 응답 존재 여부로 재귀 축약하지 않는다. rootCount는 미삭제 루트, Page.total은 표시 자리, 보관 미수록 수는 별도다.
- 실제 원본 화면 열람: Responses `02_sc_915888473ac24e8987c996b8954f54c6.png`의 다단계 답글/Read more/Hide replies, Sorting responses `03_sc_280ed6ce41b24f6f876aac698f4a8119.png`의 Most Recent, Deleting a response `03_sc_aa1b32e30ce5436b8ca8fcc4c7d74d1b.png`의 삭제 성공 toast. 서버 삭제 원자성이나 모든 미수록 분기를 화면만으로 입증하지 않는다.
- 실행 준비: Docker Client/Engine28.5.1, Unix socket `/Users/jaegeunsong/.docker/run/docker.sock`, Corretto21.0.5, 기존 `postgres:17.12-bookworm` 이미지 확인. 현재 컨테이너·볼륨0, `BE/build/supabase-stage7` 존재. 과거 볼륨 보존 여부/부재 원인은 추측하지 않는다.
- 실행 산출물과 착수 해시: `BE/build/reports/discussions-20261210/`. 전용 Testcontainers와 loopback 임시 HTTP/JWKS만 사용하며 자기 자원만 정리한다. Supabase 실행·복원은 하지 않는다.

| 요구/행동 | API/DTO | 논리/물리 원본 | 구현·검증 |
| --- | --- | --- | --- |
| SOC-005/006/009, 토론 상태·현재 소유자 | COM-010/Discussion | DB-COM-06 `app.discussion`, Story/List·프로필/Block | DiscussionController.read→DiscussionQueries.read→Discussions/DiscussionRepository; LibraryApiIntegrationTest.discussionState* 5개 |
| SOC-005/006/009·READ-001, Relevant/Recent·미리보기 | COM-011/Page<Response>+Discussion | DB-COM-07~09 `app.response/response_quote/response_reaction` | Controller.roots→Queries.roots/page→Discussions/ResponseRepository; discussionRoots* 6개 |
| SOC-005/009, 직접 답글 | COM-012/Page<Response> | 동일 원본·부모 관계 | Controller.replies→Queries.replies/responseContext/page; discussionReplies* 4개 |
| SOC-005/009·NOTI-001, 직접 이동 | COM-013/ResponseContext | 동일 원본·조상 관계 | Controller.detail→Queries.detail/ResponseTree.ancestors; discussionDetail* 6개 |

조건부9행·6사안(CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03), 실제 공급자/카탈로그/FE/기기 검증은 유지한다. 완료 판정과 최종 실행 근거는 아래 최종 전체 실행에 기록했다.

### B 최초 시험과 수정

`b-first`: 2026-12-10T07:29:13Z~07:30:07Z, `formatApply koreanDocCheck integrationTest --tests ...discussionState*`, exit1. 새 시험5개 중4개 통과,1개는 bytea가 포함된 JDBC Map의 배열 참조 비교 때문에 불변 행을 다르게 판정했다. SQL의 정렬된 JSON 값 비교로 수정했다. 종료 검사는 기존 모든 LIB API의 HTTP 표본을 요구하여 부분 실행에서 별도 실패했다. 검사기를 느슨하게 바꾸지 않고 후속 실행은 전체 LibraryApiIntegrationTest로 수행한다. 제품 접근·상태 분기 실패는 없었다.

`b-verified`: 07:30:33Z~07:34:18Z, 동일 gate와 전체 LibraryApiIntegrationTest, exit0·221시험 실패/오류/skip0. COM010 성공/오류 표본은 기존 OpenAPI로 검사했다. 별도 코드 검토: 현재 owner·Reading/Publication·같은 UUID typed target·closed/hidden·무행·owner Block·조회 실패를 대조했다. B 제품 코드의 추가 미해결 문제는 발견하지 않았다. 다음 단위의 직접 의존인 응답 자료형/구조 조회는 준비했으며 C 실행에서 처음 검증한다.

### C 기술 선택

- 숨김/owner Block 하위는 community 소유의 재귀 SQL로 제외한다. UNION의 중복 제거와 구조 검증으로 순환을 방어하며 기술 실패를 일부 트리 성공으로 숨기지 않는다.
- 전체 구조는 ID/부모/작성자/삭제만 읽는다. 해당 부모의 후보는 DB SHA256 digest·정렬값, 공개 프로필과 실제 반응 집계를 배치로 읽는다. 본문/quote는 선택한 페이지에만 조회하여 N+1과 전체 본문 운반을 피한다. snapshot 비용은 구조·후보 수에 비례하며 운영 성능 보장이 아니다.
- preview는 기존 PageQuery를 유지하면서 한 페이지를 min(limit,3)으로 제한한다. total은 표시 가능한 전체 루트 수이고 다음 위치는 불투명 cursor다. 원래 요청 limit과 preview를 별도로 결속하여 같은 유효 크기라도 다른 요청 문맥을 혼용하지 않는다. FE 미리보기는 첫 응답 최대3개만 사용하고 전체 패널은 preview=false로 새 조회한다.
- 삭제 자리의 body/quote=null·reaction total0/activefalse를 투영하되 자기 reaction 버전 표식은 유지한다. 과거 인용은 저장 revision/representation의 cv1을 사용한다. 일반 독자가 차단한 응답은 표시를 유지하되 해당 작성자에게 새 답글을 쓸 수 있다는 canReply를 주지 않는다.

### 직접 근거와 규칙 적용

- [SOC005/006/008/009](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md), [API 윤곽 COM010~013](../AGENT/DESIGN/API_OUTLINE/COMMUNITY.md), [공통 DTO·직접 자식 표시 규칙](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/CONTRACTS.md), [상세 API](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md), [DB COM06~09](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md)와 통합 010 DDL/현재 OpenAPI를 대조했다. account 공개 프로필, StoryReferences/ListQueries, 기존 StoryInteractions 루트 집계도 직접 확인했다.
- FE `types/createResponseStore/ResponseProvider/ResponsesPanel/ResponsePreview/ResponseButton/ResponseCard/ResponseQuoteBlock/responseRows/responseVisibility`, mock source, ResponseModeration/responseComparison 및 publicListReactions 시험의 직접 경로를 읽었다. 목록·본문은 같은 ResponseTarget 계열을 소비하지만 FE article 문자열과 서버 story UUID는 adapter가 매핑해야 한다.
- 추가 원본 열람: Responses `03_sc_9c9af2f5f8ad43c193c0c30ef0974156.png`의 edited·Read more·See more replies(4), Library/List detail `03_sc_0b1e7b64b9f14f2cb5358161e0f67a94.png`의 목록 말풍선 진입. 목록 응답 실행 결과는 이 화면에 없다. Responses·Sorting·Deleting a response·List detail 분석의 미수록/관찰 한계를 유지한다. UNKNOWN의 빈 토론/closed/hidden·최대 깊이·더 보기 실패 미수록을 새 서버 정책의 근거로 삼지 않는다.
- Replying a response 분석의 표시·미수록 경계와 `04_sc_60bd813234264b59b304bd3ac3df0af4.png` 원본도 열람했다. 들여쓴 본인 답글·중첩 답글·Hide replies/See more replies/Read more의 서로 다른 표시를 확인했다. 캡처의 총수832로 서버 집계 규칙이나 저장 성공을 추론하지 않는다.
- REQ-NOTI-001은 COM013의 목적지 읽기 계약에만 연결된다. 알림 읽음·생산/발송은 이번 부작용이 아니다. referenceMissingRootCount/referenceClaps는 실제 응답/반응과 별도이며 fixture 숫자를 관계 행으로 생성하지 않는다.

| 규칙 | 적용 위치·검증 |
| --- | --- |
| ENG-RULE-001·ENG-DESIGN-001·QLT-WORK-001·QLT-LOOP-001 | 최신 사용자 범위와 FE/보관 원본 우선, 이 기록의 선택/대안/실패 이력 및 최종 변경 보존 검사 |
| BE-ARCH-001/002·DB-MODEL-001 | collections 조율→community 공개 Discussions, 원본 Repository는 community 내부에 한정; 실제 architectureTest로 계층·순환 검증 |
| BE-SEC-001·SB-AUTH-001·API 계약 | 검증된 optional JWT→AccountAccess, 대상 접근→owner/ancestor 표시; HTTP 인증/입력/권한/헤더 시험과 OpenAPI 비교 |
| BE-TX-001/003/004 | application REPEATABLE READ, 같은 DataSource 참여; 독립 연결의 조회/변경 overlap과 commit 전후 결과 대조, 실패를 빈 성공으로 변환하지 않음 |
| BE-QUERY-001·DB-SCHEMA-001·DB-INDEX-001·QLT-OPS-001 | 최소 구조·후보 digest와 선택 페이지 payload, batch 프로필/반응; query 수/실행 계획·응답 크기와 cursor 변경 시험 |
| BE-KT-001/002/003·BE-DOC-001 | 기존 고정 빌드와 모든 신규 선언 바로 위 한글 KDoc, formatCheck/koreanDocCheck 및 검사기 자체 반례 |
| DB-DOC-001·DB-MIG-001·SB-DB-001·QLT-TEST-002·QLT-GATE-001 | 기존 DDL/권한/주석·checksum 유지, 전용 PostgreSQL17.12·UTF8·역할·loopback 검증, migration/schemaComment/full check |
| FRONT 상태/데이터 수명 | 서버 page와 UI 첫1/+5/접기·Read more 구분, 사용자/대상/정렬별 cache·늦은 응답 폐기는 실제 FE 연결 단계로 인계 |

적용하지 않은 범위: BE-PIPE-001/002/004의 수집/생성/worker, BE-TX-002의 외부효과/outbox, SB-FILE-001의 파일 전송, 실제 Supabase Data API 설정·공급자·기기 실행. 각 기능 구현 또는 실제 연결 단계에서 적용한다. 이번 읽기는 불변 revision의 구절 참조만 재사용하며 새 생성/발행을 수행하지 않는다.

### D/E 수용 경계

C `c-first`: 07:38:01Z~07:48:10Z, formatApply/koreanDocCheck/전체 LibraryApiIntegrationTest exit0. 227시험 실패/오류/skip0. 루트 실제 HTTP와 COM010/011 OpenAPI 표본 검증 및 기존 목록 회귀를 통과했다. 별도 FE·계약·코드 검토에서 추가 미해결 제품 문제는 발견하지 않았다. 준비된 직접 자식 조회 계약을 사용하는 D 구현을 이어간다.

D `d-first`: 07:49:39Z~08:01:22Z, 같은 gate·전체 LibraryApiIntegrationTest exit0·231시험 실패/오류/skip0. 직접 자식 페이지와 COM012의 성공/오류 OpenAPI 표본, 삭제 부모·숨긴 조상·Block·private 철회·부모/계정 cursor를 확인했다. 별도 검토에서 새 세션/scope 입력이나 쓰기 부작용을 추가하지 않았음을 대조했다. 실행 지연 점검의 jcmd는 이미 종료된 worker를 대상으로 하여 exit1이었으며 검사 실패가 아니다. E 직접 이동 구현으로 이어간다.

E `e-first`: 08:03:01Z~08:05:33Z, 같은 gate·전체 LibraryApiIntegrationTest exit0·237시험 실패/오류/skip0. COM013 직접 이동·전체 조상·삭제/숨김·현재 프로필·과거 revision quote·비활성 반응 버전·공개 철회/삭제를 검증했다. 27,000행 합성 체인의 크기 초과는413, 손상 순환은500으로 종료하며 일부 결과를 반환하지 않는다. 후속 별도 검토에서 새 깊이 정책이나 GET 쓰기·알림 처리가 없음을 확인했다.

### F 연결 검증의 판정 기준

`f-connections`: 08:08:52Z~08:11:09Z, formatApply/koreanDocCheck/전체 LibraryApiIntegrationTest exit0·244시험 실패/오류/skip0. HTTP 표본3142개·기존 LIB22/COM6개 operation·반례176개를 기존 OpenAPI로 검증했다. 추가 마지막 검토에서 답글/직접 이동의 조상 경로 변경 overlap을1개 더 보강하여 최종 전체 실행에 포함했다. 이 수치는 아래 최종 전체 실행과 구분한다.

대표 조회의 SQL 호출은 응답1개와100개 모두13회였다. 100행 projection/quote join의 EXPLAIN에서는 기존 db_com_07_ix_1과 db_com_08_1을 사용했으며, 이 실행의 계획0.368ms/실행0.997ms는 작은 합성 자료·warm buffer의 측정이다. DB 내부 nested loop와 HTTP 항목별 추가 SQL을 혼동하지 않는다. 새 인덱스/캐시는 추가하지 않았고 전체 트리와 후보 fingerprint는 여전히 O(구조+후보) 비용이다. 운영 규모 성능 보장이 아니며 원본 `discussion-query-plan.json`과 최종 실행 사본을 보존한다.

- RR snapshot은 최초 DB 읽기에서 정해진다. 변경이 commit되기 전에 시작한 조회는 이전 확정 상태를 끝까지 읽을 수 있다. 다음 요청은 새 상태를 확인하며 과거 cursor는 변경/권한 철회를 우회하지 못한다. 읽기에 actor 배타 잠금을 강제하는 대안은 현재 요구에 불필요하여 채택하지 않았다.
- latch는 실제 Spring query가 거래 안에 들어간 뒤 한 지점만 정지한다. 다른 연결의 응답/반응/프로필·실제 Block/visibility/delete 명령을 확정한 뒤 이전 조회와 새 조회를 비교한다. 실제 테이블 잠금 대기 시험은 pg_stat_activity의 Lock을 관측한 뒤 해제한다. 시간 경과나 응답 순서를 commit 순서의 증거로 쓰지 않는다.
- 조회하는 사람이 토론 소유자일 때의 Block은 card.rootResponses와 Discussion.rootCount 양쪽에 같은 의미다. 삭제 자리는 Page.total에만 포함되고 referenceMissingRootCount/referenceDisplay.roots는 보관 표시다.
- 알림/작업 원본은 시험에서만 합성하여 read_at·state·version의 불변을 확인한다. 생산·전송·알림 읽음 API나 worker를 구현한 것이 아니다. 이번 GET은 재조회로 복구할 수 있으며 실제 socket 단절이나 FE 화면 취소를 실행한 것으로 표현하지 않는다.
- 요청/성공/오류 HTTP 표본은 기존 OpenAPI로 검사한다. query의 타입과 Response/quote/reaction/ancestorIds의 nullable·필수/범위 위반 반례도 추가한다. 스키마 통과와 업무 의미 검증은 별도 시험이다.

답글은 요청한 부모의 직접 자식만 반환하고 삭제 부모의 기존 자식 읽기를 허용한다. 숨긴 조상과 소유자에게 차단된 조상은 하위 직접 ID 조회로 우회하지 못한다. 직접 이동의 ancestorIds는 전체 root→직접 부모 순서이며 크기 초과는 CONTEXT_TOO_LARGE다. 임의 깊이 제한이나 일부 조상 반환을 새 정책으로 만들지 않는다. 인증된 미초기화 신원은 ID 존재 여부를 조회하기 전에 기존 계정 오류로 처리한다. 실제 구현/시험 완료 근거는 아래 최종 전체 실행과 연결한다.

### FE adapter와 후속 구현 조건

- 현재 FE의 응답 UI/store/provider는 구현되어 있다. FE article 문자열 ID와 서버 story/list UUID, 응답 UUID를 매핑하고 Discussion.version·responsesVersion·Response.version·본인 reaction.version을 서로 구분해야 한다. FE 집합 version이나 mock 성공을 서버 버전으로 그대로 보내지 않는다.
- Relevant/Recent 전환과 preview/전체 패널은 독립 페이지 문맥이다. 서버 응답의 childCount·nextCursor를 UI 첫1/+5/접기 상태에 연결하며 접기로 서버 원본을 삭제하지 않는다. 미리보기는 첫 페이지 최대3개만 소비한다. COLLECTION_CHANGED는 해당 문맥을 처음부터 재조회하며 여러 snapshot을 합치지 않는다.
- 고정 quote는 저장한 contentVersion과 UTF-16 범위를 사용하고 Highlight API로 새 개인 강조를 만들지 않는다. excerptOnly는 미수록 뒷본문을 생성하지 않는다. 현재 author와 실제 reaction을 보관 dateLabel/referenceClaps와 구분한다.
- 계정/대상/정렬/화면 수명 교체 뒤 늦은 응답을 폐기해야 한다. canX는 현재 UI 표시용 판정이며 미래 명령 권한의 증거가 아니다. 직접 이동은 ancestorIds 순서대로 부모 맥락을 찾아 펼치되 삭제 자리를 유지하고 hidden/현재 접근 불가면 목적지 오류를 표시한다. 알림 읽음은 별도 명령이다.
- 다음 후보는 COM014/015/016의 응답 작성·편집·삭제다. 현재 대상/부모/조상 접근, actor→대상→discussion 잠금, quote의 불변 SelectionDocument 대조, response/responsesVersion·receipt 원자성 및 삭제 자리/quote 원문 정리가 선행 수용 조건이다. 응답 반응 변경·토론 상태/숨김 관리·신고·알림 생산/발송까지 자동 확장하지 않는다.
- 실제 연결 전 준비할 자료는 재현용 UUID 카탈로그와 응답/인용의 근거·revision 매핑, 허용된 Auth 신원·세션/환경 설정, 실제 파일 metadata와 별도 접근 경로다. 비밀값은 소스/보고서 대신 승인된 비밀 설정 경로로 주입한다. FE 연결 단계에서 화면 수명·기기·실제 Auth/Storage를 검증하고 백엔드 합성 검증으로 대체하지 않는다.
- 이직 자료로 설명할 문제는 소유자 Block과 일반 독자의 표시 차이, 삭제 자리/직접 자식/실제 루트 집계의 구분, read-only snapshot과 페이지 사이 변경 감지, batch 조회와 실패를 빈 성공으로 바꾸지 않는 처리다. 운영 규모 성능·실제 공급자 운영 경험으로 확대하지 않는다.

### 최종 전체 실행·별도 검토

`full-01`: 2026-12-10 **08:12:39Z~08:16:34Z**(KST17:12:39~17:16:34), `BE`에서 exit0. 고정 Corretto21.0.5/Wrapper8.14.3과 확인한 Unix socket을 명시하고 `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`로 실행했다. 자격·서명키는 출력하지 않는다.

```sh
./gradlew --no-daemon formatApply formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar
```

| 실제 실행 | JUnit 수 | 실패/오류/skip |
| --- | ---: | --- |
| test | 70 | 0/0/0 |
| koreanDocCheck | 2 | 0/0/0 |
| architectureTest | 3 | 0/0/0 |
| integrationTest | 383 | 0/0/0 |
| migrationTest | 4 | 0/0/0 |
| schemaCommentTest | 1 | 0/0/0 |
| 합계 | **463** | **0/0/0** |

- formatCheck·check·bootJar도 성공했다. 이번 bootJar는 실제 재생성했고 compileKotlin/prepareMigrations/processResources/jar는 UP-TO-DATE였다. Gradle 플러그인 설정검사의 SKIPPED와 Java 소스의 NO-SOURCE는 JUnit skip이나 DB 미실행을 뜻하지 않는다. 예전434개를 이번 결과로 재사용하지 않았다.
- LibraryApiIntegrationTest245개에는 기존216개와 이번29개가 포함된다. B5/C6/D4/E6/F8이며 F는 카드 집계,100행 쿼리/크기,29개 업무 테이블 불변·합성 unread 알림/작업,읽기 실패 복구,8종 변경 overlap,실제 테이블 잠금 대기,미확정 쓰기 중 읽기,답글/직접 이동 조상 변경을 검증했다.
- 최종 HTTP3150표본·LIB22/COM6개 operation의 OpenAPI 검증과176개 위반 반례가 통과했다. 기존 계정/관계/온보딩/숨김/읽기 검사는 각 기존 검사기를 포함한 전체 integrationTest로 수행했다. 기존 S7-L04~14·S7-R02 시험을 보존했다.
- 별도 검토는 최종 Controller→application→공개 모듈→repository, 현재 대상/소유자/조상, 삭제 직접 자식 규칙, quote/현재 프로필/실제 반응, 페이지 결속·응답 한도, GET 부작용·실패 처리, 계층 의존·한글 선언 주석을 대상으로 했다. 발견한 시험 비교 오류와 부분 실행 표본 범위 문제는 위 B에 실패/수정 이력으로 남겼다. 일반 독자 Block의 표시와 canReply, 직접 이동의 신원 검사 순서를 분리했고 마지막에 조상 경로 overlap 검증을 보강했다.
- 원본을 덮어쓰지 않은 사본에서 추적표 양방향 검사를 수행했다(`static-01`,08:14:57Z~08:14:58Z,exit0). 마지막 기록 추가 후08:21:04Z에 기존 검사기의 링크 함수만 실행하여 변경 문서7개의1485개 링크·anchor에 오류0·exit0을 확인했다(`final-document-links.json`). 실행 소스 해시 불일치0·HEAD 불변과 변경 범위도 재확인했다. 기존 검증 원본 결과 파일은 불변이다.

### 실행 입력·패키지·DDL 일치

- 여섯 Test task가 실행 직전에 기록한193개 입력의 SHA256 목록은 모두 `b23f471bf0fe9f615604be8f9e0f48760898c55856c7b401acb6f16ddb591efe`이고 현재 파일과 불일치0이다. 시작 시각은 test08:13:29Z,문서08:13:42Z,아키텍처08:13:45Z,통합08:13:50Z,migration08:16:19Z,schema08:16:29Z이다.
- 별도 실행 소스/보조 검사/DDL171개 목록 `executed-source-and-ddl.sha256`의 해시는 `ee71c18aee3b754c8123a5391933b1ec681bbe675f136b43d80deaaa2f58a47e`이다. 개별 파일 해시는 정상 ignored 산출물에 보존한다.
- bootJar SHA256 `3284e26808c3f5330fb34685556ff48be201a025e7e6d634e497192ebbd0121f`, 현재 main340개와 패키지340개 전체 byte 일치. 기존314개나 과거 jar 해시로 대체하지 않았다.
- 신규 migration0, 원본000→010→020→030·V1~V4 생성 계약과 checksum에 변경0. 원본 DDL/OpenAPI·Auth/Storage 관리 객체·FE/Web/medium·기존 추적 검증 근거를 변경하지 않았다.

| 원본 DDL | 이번 SHA256(HEAD와 동일) |
| --- | --- |
| 000_prerequisites | `22fee924a5cb4f37142c240cc7e79ea0cf6a4fe7110714ef03e478090f8be246` |
| 010_confirmed_structure | `988a09294668a086a903e392ce98910515641f4e6148fbb3d3ac83681bd5bcc1` |
| 020_conditional_measurement | `6b62ab8b9b8ec1bd18d5ef1f31274b53e0363e09ffed68fd4e6234c758403ee0` |
| 030_internal_support | `66e2631e9db1f6ea45149a89018c4d425d73cf9dffa7e99a9a077f62a4c6eeda` |

### 자원·완료 범위·변경 위치

- 전체 실행의 전용 DB15회에서 `127.0.0.1` 임시 포트, `kostolany_integration_stage7`, PostgreSQL17.12 Debian/UTF8·fixture_admin을 실제 출력/검사했다. foundation_migration/runtime의 분리와 제한은 기존 연결 guard·실제 권한/migration 시험을 통과했다. 제품 DB 접근은 JDBC이며 실제 Supabase Data API 설정을 확인한 것은 아니다.
- 데이터는 자기 컨테이너의 `/var/lib/postgresql/data` 익명 볼륨에만 두었다. 종료 audit에서 컨테이너0·볼륨0, 관측한33개 임시 포트의 잔여 listener0을 확인했다. Docker Desktop·다른 터미널의 프로세스는 임의 종료하지 않았다.
- `BE/build/supabase-stage7`은 현재 존재한다. 과거 Supabase 실행 근거는 첫 묶음에 있고 이번 supabaseTest는 **미실행**이다. 복사된 과거 supabaseTest 보고서는 이번463개 집계에서 제외했다. 현재 볼륨0을 과거 보존 성공이나 이번 삭제 원인으로 추론하지 않는다. Supabase 복원·초기화·다른 context 접속은 수행하지 않았다.
- 제품 변경은 collections의 `DiscussionController/DiscussionQueries`, community의 `Discussions/ResponseRecords/DiscussionRepository/ResponseRepository`6개 파일이다. 기존 StoryReferences/ListQueries/PublicProfiles/Relationships/ReadingCatalog/ReadingPresentation/SnapshotPages를 공개 계약으로 재사용한다. 기존 제품 코드는 변경하지 않았다.
- 시험은 `LibraryApiIntegrationTest`의29개 추가와 `ReadingApiIntegrationTest`의 실제 endpoint51개 등록 확인, 보조 검사는 `library-contract.cjs`를 수정했다. 결과 문서는 이 파일 하나이며 진행/README/기존 박수/서비스6/FE후속 색인에서 연결한다.
- 승인 범위의 네 조회와 합성 PostgreSQL·Auth/JWKS 검증은 완료다. 응답 작성/편집/삭제·반응/관리/신고 변경, 알림 읽음/발송, 실제 카탈로그·Supabase·Auth/Storage·FE·OS·기기는 미완료다. 조건부9행/6사안과 NS-U03 전체 보존 정책은 유지한다. 최종 보고 후 다음 요청을 기다린다.
