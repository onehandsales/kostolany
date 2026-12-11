# 서비스7 열일곱 번째 묶음 — 신고 접수와 확정 결과

<a id="report-backend-20261211"></a>

2026-12-11 착수 HEAD는 `76d8d15d9a546dc0a6cfabd464f4271fcb4144f3` (`feat: implement response reactions and discussion management`)이며 작업 트리는 깨끗했다. 저장소와 상위 경로에 적용할 AGENTS.md가 없었다. 실제 시작 시각·기준 파일 SHA256은 `BE/build/reports/report-20261211/baseline.json`에 있다. [S7-D06](BACKEND_DISCUSSION_RESULT.md#discussion-management-rereview-20261211)의 58개 API·550개 검사와 최초 실패/수정은 인계 기준이다.

COM-021/022를 추가해 제품 API 60개이며, 아래 최종 검사와 계약 재검토를 마쳤다. 최초 구현 종료 시점에는 확인 범위에서 미해결 오류를 발견하지 못했고 작업 트리에 15개 파일을 남겼다. 최신 재검토와 커밋 인계는 [커밋 전 재검토](#report-pre-commit-review-20261211)에 기록한다.

## A — 원본, 범위와 구현 판단

| 요구와 확인한 소비자 | API·DTO·DB | 구현·검증 위치 |
| --- | --- | --- |
| [REQ-SOC-007](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-007) · 사유 선택, 설명, 접수 | [COM-021](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-021), ReportRequest·ReportResult + replayed, DB-COM-10 | ReportController → ReportCommands.submit → Reports/ReportRepository, LibraryApiIntegrationTest의 report 계열 |
| [REQ-SOC-003](../AGENT/DESIGN/FUNCTIONAL_SPEC/SOCIAL.md#req-soc-003) · Also block과 기존 해제 | COM-021과 COM-006, Block 기대 버전, DB-COM-03 | ModerationCommands.changeBlock의 공유 CAS, 접수/차단 동시 저장 및 재전송 검증 |
| REQ-SOC-007 · 결과 불명과 재확인 | [COM-022](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_COMMUNITY.md#api-com-022), ReportResult, DB-COM-10 actor/operation | 확정 결과 조회와 계정 격리·커밋 가시성 시험 |

구현은 [HTTP 전송](../BE/src/main/kotlin/com/kostolany/server/collections/api/ReportController.kt), [권한·트랜잭션 조율](../BE/src/main/kotlin/com/kostolany/server/collections/application/ReportCommands.kt), [신고 저장소](../BE/src/main/kotlin/com/kostolany/server/community/infrastructure/ReportRepository.kt)에 있다. [실제 HTTP 회귀](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)와 [OpenAPI 검사기](../BE/validation/library-contract.cjs)에서 결과·실패·원본을 대조한다.

현재 FE의 `moderation/types`, `createModerationStore`, Provider/Context, Dialogs, `articleModeration`, mock/preview와 시험을 대조했다. Story detail/관련 카드와 PublicIdentityScreen/PublicListScreen의 글·목록 신고, ModerationDialogs의 작가 메뉴, ResponseCard의 실제 부모 전달을 확인했다. mock은 화면 표시용 설명에 trim을 사용하며, 서버는 현재 DB-COM-10 계약의 UTF-16 원문을 저장한다. FE의 직접 차단은 별도 기존 흐름으로 유지한다.

보관 `Reporting an author/ANALYSIS.md`와 실제 원본 화면03 및05를 열람했다. 03에서 네 사유·Also block·정책/권리 링크와 사유 선택 전 제출 비활성, 05에서 접수 토스트를 확인했다. 관련 Blocking an author 및 Medium policy 분석은 별도 원본이다. 선택 차단을 체크한 신고의 영속성, 다른 대상의 모든 화면, 운영 처리 결과는 이 캡처로 입증되지 않으며 FE·상세 계약 및 격리 검증에서 다룬다.

- 신규 접수는 actor 잠금 다음 Story/List 원본, 응답이면 토론과 응답, 선택 시 본인 Block 행 순으로 잠근다. 사용자 직접 차단과 같은 actor 및 같은 관계 버전을 사용한다. writer 대상은 공개 프로필을 읽고 기존 외래키가 AppUser를 보호한다. 상대 계정에 배타 잠금을 추가하지 않는다. 명령 처리 시각은 필요한 잠금 뒤 취한다.
- 응답의 실제 부모는 기존 토론에서, 작성자는 해당 응답에서 도출한다. 일반 응답 표시의 숨긴 토론·개별/조상 숨김·소유자 Block 경계를 따른다. closed는 기존 읽기가 유지되므로 신고도 가능하다. 삭제 자리 자체는 신고할 현재 응답 원문이 없다. 신고자가 Story/List 소유자를 차단한 경우 상위 원본에 접근할 수 없다. 기존 작가 프로필 접근은 유지되므로 차단 상태에서도 작가 직접 신고가 가능하다. Publication 소유 공개 목록은 개인 작가가 없으므로 신고만 허용한다.
- 상세/OpenAPI에서 `expectedBlockVersion`은 true일 때 필수이고 false일 때 금지 규칙이 없다. false에 동봉된 유효한 버전은 지문에는 남지만 Block CAS를 실행하지 않는다. 명시 null·음수·안전 정수 상한 초과는 거절한다. response에서만 parent를 받고 detail 생략은 빈 문자열과 동일한 명령으로 처리한다.
- 지문은 정규화 UUID를 포함한 종류/대상·부모·사유·설명 원문·차단 의도·기대 버전을 포함한다. 계정별 `app.report` 유일키를 사용하며 잠금 전후 최초 접수를 확인한다. 최초 접수의 ID·시각·당시 차단 상대를 반환하므로 이후 접근 철회·해제와 분리된다. 별도 receipt와 후속 차단 HTTP 호출은 각각 원본 중복과 부분 성공을 일으키므로 기존 전문 원본과 한 거래를 사용한다.

| 규칙 | 구현과 검사 근거 |
| --- | --- |
| API-SPEC-001·API-SEC-001 | REQ-SOC-003/007 → 기존 DTO/DDL 및 입력·권한·오류 실제 HTTP/OpenAPI 대조 |
| BE-ARCH-001·BE-KT-003·DB-MODEL-001 | collections의 공개 모듈 조율, community의 원본 소유, architectureTest |
| API-WRITE-001·BE-TX-001/003/004 | 기존 DB 재시도, actor/대상/관계 잠금 및 최초 결과, 독립 연결 경합과 원본·결과/커밋 실패 복구 |
| QLT-TEST-002·DB-SCHEMA-001·DB-MIG-001 | 고정 이미지의 전용 DB, 기존 DDL/Flyway와 제약·주석 확인 |
| BE-DOC-001·QLT-LOOP-001 | 선언 위 한글 KDoc, 단위별 실행·별도 대조·발견 및 영향 검증 |

환경은 기존 Corretto 21.0.5, Gradle Wrapper 8.14.3, Docker Client/Engine 28.5.1, `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, PostgreSQL 17.12-bookworm 이미지 SHA256 `1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. 착수 시 컨테이너·볼륨 0, `BE/build/supabase-stage7` 존재를 확인했다. HTTP·Spring·JWKS와 DB는 loopback 임시 포트를 사용하고 DB는 전용 익명 볼륨의 `/var/lib/postgresql/data`에 둔다. 각 실행 후 자기 시험 자원을 닫으며 보존 자료에는 접속하지 않는다.

## B — 신고 접수

- 2026-12-11 `b-01` 01:25:04Z~01:28:25Z, 종료 0. `BE/`에서 고정 JDK/소켓·전용 DB 승인 환경으로 `./gradlew --no-daemon formatApply koreanDocCheck architectureTest integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`를 실행했다. Library 336개·문서 2개·아키텍처 3개 실패/오류/skip 0이다. 실제 접수, 네 종류의 대상 FK·UTF-16 원문, 차단 CAS·상한·전체 rollback과 기존 경계를 확인했다.
- 별도 권한 검토에서 부모 불일치 검사를 접근 확인보다 앞에 두면 비공개 응답의 존재 여부를 구분할 수 있는 문제를 발견했다. 실제 상위 접근·토론/응답 일반 표시를 먼저 판정하도록 수정했다. 보이는 응답의 다른 부모는 400이며, 숨긴 응답은 다른 부모를 제출해도 404다. C의 영향 검증에 함께 포함했다.

## C — 본인 확정 결과 조회

- `c-01` 01:28:43Z~01:31:54Z, 종료 0. 같은 위치/환경에서 `formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest`를 실행했다. Library 338개와 문서 2개가 실패/오류/skip 없이 통과했다. 실제 HTTP 4605개 표본의 37개 연산과 검사기 반례 269개를 확인했다. 신고 설명은 관측 표본에서 같은 UTF-16 길이의 대체 문자열로 바꾼다.
- 미확정과 타인 명령은 404/OPERATION_NOT_FOUND/checkOperation으로 처리한다. 기존 신고자만 접수 ID·operationId·accepted·당시 차단 상대·접수 시각을 조회하며, 조회 SQL에도 설명과 대상 원문이 없다. 조회 장애는 503으로 전파한다. 별도 HTTP 요청과 실제 PostgreSQL advisory 잠금 대기를 사용해 커밋 전 미확인과 커밋 뒤 최초 결과를 관측했다. 본문 미소비 후 같은 GET/POST로 복구를 확인했다. 실제 socket 단절 검증과 구분한다.

## D — 기존 조회와 실제 경합

- `d-01` 01:32:06Z~01:35:36Z, 종료 1. 같은 위치/환경에서 `formatApply koreanDocCheck integrationTest --tests com.kostolany.collections.LibraryApiIntegrationTest --tests com.kostolany.reading.ReadingApiIntegrationTest`를 실행했다. 총 379개 중 1개 실패. 새 연결 시험의 본문 접근 거절 예상이 404였으나 기존 본문은 403/STORY_ACCESS_DENIED다. 목록·응답 상세의 404/RESOURCE_UNAVAILABLE과 구분하도록 시험 기대만 수정했다. 삭제된 목록의 최초 결과 GET 보존 확인도 추가했다.
- 동시성 시험의 선행·후행 HTTP 요청은 독립 연결에서 실제 pg_stat_activity의 Lock 대기와 미완료 future를 확인하며, 승인 후 별도 연결로 report/Block과 버전을 대조한다. advisory/trigger는 전용 DB에서만 사용하며 종료 시 제거한다. S7-D06의 잠금 관측과 제품 2초 lock timeout을 그대로 사용한다.
- `d-02` 01:35:57Z~01:39:31Z, 종료 0. 같은 명령으로 Library 345개·Reading 34개·문서 2개를 통과했다. 동일/다른 operation 입력, 같은 버전의 신규 신고 및 해제 경쟁, 커밋 중 replay의 비재차단, 목록/응답/토론 철회와 Story 작성자 교체의 실제 대기, 동일 UUID의 대상/명령 종류 분리, 목록 삭제 후 GET 결과 보존을 확인했다. 차단이 개인 설정·추천·본문/목록/토론에 반영되고 Follow/이메일과 다른 원본의 지문은 유지됐다. 실제 제품 매핑은 60개다.

## E — 전체 검사·별도 최종 검토

`full-01` 시작 2026-12-11 **01:39:50Z**, 종료 **01:43:54Z**, exit 0. 같은 `BE/`와 고정 환경에서 다음 명령을 실행했다. 실행 중 에이전트 서버 재시작 뒤 기존 프로세스가 계속 실행 중임을 확인했으며 검사 명령을 중복 시작하지 않았다.

```sh
./gradlew --no-daemon formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar
```

| 검사 | 이번 결과 |
| --- | --- |
| formatCheck | 실행 통과 |
| koreanDocCheck | d-02에서 2개 실제 통과, full-01에서 같은 입력으로 UP-TO-DATE |
| architectureTest | 3개 실제 실행 통과 |
| test | 71개 실제 실행 통과 |
| integrationTest | 483개 실제 실행 통과, Library 345개와 Reading 34개 포함 |
| migrationTest / schemaCommentTest | 4개·1개 실제 실행 통과 |
| check | 564개 성공, 실패/오류/JUnit skip 0. 전체 실행 562개와 이번 d-02 동일 입력 2개 |
| bootJar | 실제 재생성. 현재 main 364개와 패키지 364개 클래스 바이트 일치 |

- 여섯 Test task 입력 205개와 실행 소스/DDL이 현재와 일치한다. 입력 manifest SHA256은 `0cab9e98b9d3345c082eb9b6d2fa112b3641ecdbab2048f662a7e76ecacef2ff`, bootJar SHA256은 `8f5061bcf3f4da4bb497694044babec8c59f0dc7f9c3e4c0abdf929b73375c1c`다. 원본 000/010/020/030은 HEAD와 바이트 일치하고, 생성된 V1~V4는 S7-D06과 동일하다. 개별 SHA256·실제 task 시각은 `final-audit.json`, 정확한 명령·환경·종료·소스 해시는 각 실행의 `execution.json`에 있다.
- `prepareMigrations` 등 UP-TO-DATE, Kotlin configuration 검사의 조건부 SKIPPED, Java NO-SOURCE는 JUnit 실패/skip 집계와 별도다. `localEnvironmentGuardTest`의 3개 정상·12개 반례를 통과했다. `supabaseTest` 미실행이며 복사된 과거 XML은 집계에서 제외했다.
- 최종 실제 HTTP 표본 4682개·37개 연산과 형식 반례 269개를 기존 OpenAPI 및 보조 조건 검사로 확인했다. 신고 경로 표본 122개에서 설명 원문/응답 노출 0을 확인했다. 전체 산출물의 JWT·개인키·credential URL·방문 token 패턴도 0이다. OpenAPI 형식 확인과 별도로 실제 권한·버전·접수 원본·트랜잭션 효과를 검증했다.
- 전용 PostgreSQL 17.12/UTF8 `kostolany_integration_stage7` DB 15개와 관측 loopback 임시 포트 33개를 사용했다. PostgreSQL 관리 `fixture_admin`, migration `foundation_migration`, 앱 `foundation_runtime`의 분리와 runtime 권한을 기존 harness/DB 시험에서 확인했다. 실행 중 Docker inspect로 실제 `127.0.0.1:55007→5432`와 익명 볼륨 `/var/lib/postgresql/data`를 검증했다.
- 종료 시 시험 컨테이너·볼륨·관측 포트 잔류 0이다. `BE/build/supabase-stage7`은 존재하고 기존 로컬 엔진에서 당시 Supabase 볼륨 보존 여부나 부재 원인을 단정할 근거는 없다. Supabase 복원/초기화·실제 프로젝트 접속은 미실행이다.
- HEAD는 착수와 같고 스테이징 0이다. 변경은 제품 5파일·시험 2파일·검사기 1파일·인계 문서 7개다. 보존 대상 FE/Web/medium·DDL/OpenAPI 1156개 SHA256 불일치 0이다. 다른 터미널의 코드와 프로세스를 건드리지 않았으며 실행 산출물은 `BE/build` 아래에 있다.

별도 최종 검토에서 공개 application 의존 방향, actor→대상→토론/응답→Block 순서, 현재 표시 이전에 숨김 정보를 공개하지 않는 판정, 원본/차단의 동시 rollback과 최초 결과의 계정 격리를 다시 대조했다. 설명할 설계 사례는 두 가지다. actor 잠금과 DB 유일키가 기존 차단 명령과 신고를 직렬화하고 최종 접수 중복을 막는다. report 원본이 승인 당시 결과를 보존하므로 이후 접근 철회나 해제를 되돌리지 않으며, 미확정 GET 뒤에도 같은 원래 명령으로 결과를 확인할 수 있다. FIN/운영·실제 공급자 검증의 범위는 확대하지 않는다.

## FE 연결과 다음 묶음의 조건

기존 신고 UI는 구현돼 있다. 실제 연결 시 표시 사유 `Spam/Harassment/Rules violation/AI-generated`를 `spam/harassment/rulesViolation/aiGenerated`로, `article`을 `story`로 명시 매핑한다. 실제 app UUID 및 response의 parent를 연결하고 클라이언트 표시용 writerId를 제출하지 않는다. 선택 차단은 COM-004의 해당 작가 Block 버전, 재시도는 같은 operationId와 원래 입력을 사용한다. Mock의 집합 version·신고 전문 저장/trim과 서버의 제한된 결과는 다른 소비 계약이다. 최초 blockedWriterId를 현재 차단 상태로 쓰지 않고 최신 관계를 재조회한다. 제출 전 취소와 제출 후 닫기·전송 결과 불명, 세션/route 변경이나 A→B→A의 늦은 결과 폐기는 실제 FE 연결에서 검증한다.

후속 공개 신원 조회의 구현과 검증은 [열여덟 번째 묶음 인계](BACKEND_PUBLIC_IDENTITY_RESULT.md#public-identity-20261211)에서 관리한다.

당시 다음 구현 후보는 [DIS-009~012 공개 신원·글·목록·관계 조회](../AGENT/DESIGN/API_OUTLINE/DISCOVERY.md#api-dis-009)다. 승인된 실제 재현용 Story/List/응답·공개 작가 및 Publication UUID 맵, 카탈로그 배치와 현재 공개/Block 조건 및 기존 페이지 계약을 먼저 대조한다. 실제 공급자와 FE 연결에는 별도 프로젝트 환경의 migration·권한, 실제 Auth 세션과 Storage metadata/파일이 필요하다. 조건부 9행/6사안 CA-P03·MM-P01·MM-U01·NS-U01/02/03(CA-F17/MM-F15는 CA-P03), 운영 심사·자동 제재·신고 보존 정책은 후속이다. 서비스7 구현을 Medium 전체 재현이나 실제 운영 검증으로 환산하지 않는다.

<a id="report-pre-commit-review-20261211"></a>

## 커밋 전 재검토 — 2026-12-11

재검토 시작 HEAD는 최초 구현과 같은 `76d8d15d9a546dc0a6cfabd464f4271fcb4144f3`이며 상속한 미커밋 15개와 직전 검증 실행 입력 232개 SHA256이 일치했다. 별도 스테이징은 없었다. 신고 두 API와 관련 원본을 SOC-003/007·COM-021/022, Block/토론 선행 계약과 대조했다. 현재 접근을 먼저 검사해 비공개 응답의 존재가 드러나지 않는 순서, 최초 결과의 actor 격리와 설명 미포함, 신고/차단의 단일 거래와 재전송 경계를 유지했다.

| 보강한 실제 HTTP/PostgreSQL 시험 | 확인하는 회귀 |
| --- | --- |
| `reportForPublicationReplyUsesItsTypedParentAndWriter` | 같은 UUID의 Story 토론을 출판물 목록 응답의 부모로 제출하면 신고와 차단 모두 거절된다. 실제 목록의 삭제된 상위 응답에 붙은 답글을 신고하면 실제 답글 작성자만 차단하고 composite FK·최초 결과를 확정한다. |
| `reportCommitRetryRespectsBudgetAndPreservesBlock` | 전용 DB의 지연 제약 트리거로 커밋 직전 SQLSTATE 40001을 주입한다. 한 번 실패하면 새 거래에서 성공하며, 두 번 실패하면 503/sameOperation·미확정 조회와 기존 비활성 차단 원본을 확인한다. 같은 요청 재전송이 성공한 뒤 차단 버전은 한 번만 증가한다. |

검증 코드는 [LibraryApiIntegrationTest](../BE/src/test/kotlin/com/kostolany/collections/LibraryApiIntegrationTest.kt)에 있다. 이번 보강은 실제 동시성으로 인한 직렬화 오류 재현이 아니라 DB에서 같은 오류를 주입하여 재시도·롤백 계약을 검증한다. 실제 잠금 경합 근거는 위 D절과 별도다. 같은 고정 JDK/Wrapper·Docker Unix socket·PostgreSQL 이미지와 전용 loopback 환경을 사용한다. 실행 기록은 `BE/build/reports/report-rereview-20261211/`에 있다.

재검토의 `full-01`은 2026-12-11 **01:55:39Z~02:02:01Z**, 종료 0이다. 위 E절과 같은 전체 필수 명령을 한 번 실행했다. 단위 71개, 문서 2개, 아키텍처 3개, 통합 485개(Library 347개), migration 4개, schemaComment 1개로 **566개 모두 실제 실행·통과**, 실패/오류/JUnit skip 0이다. `formatCheck` 및 로컬 환경 보조 검사도 통과했다. `bootJar`는 UP-TO-DATE이며 직전 SHA256과 main/패키지 364개 바이트가 일치한다.

- 입력 205개 manifest SHA256은 `d0f99700cd79510b437882ab030dcfb9534609d68c06e6550a25bfa7b245f1d1`이다. 실행 소스/DDL·manifest 불일치 0이며 기존 V1~V4가 직전과 일치한다. 실제 HTTP 4703개·37개 연산과 반례 269개를 확인했고 신고 표본 132개의 설명 원문/응답 노출은 0이다.
- PostgreSQL 17.12 전용 DB 15개와 loopback 포트 33개를 관측했다. 실행 중 Docker inspect에서 `127.0.0.1:55001→5432`와 `/var/lib/postgresql/data`의 전용 볼륨을 확인했다. 종료 시 컨테이너·볼륨·관측 포트 listener는 0이다. `BE/build/supabase-stage7`은 존재하고 Supabase 시험은 미실행이다.
- 확인 범위에서 추가 제품 오류를 발견하지 못했다. 이번 재검토 변경은 시험과 이 기록이다. 기존 신고 제품과 FE/Web/보관 원본/DDL/OpenAPI의 SHA256을 보존했으며 확인 범위는 격리 HTTP/PG와 통제 JWKS다. 사용자 요청에 따라 기존 구현과 재검토를 포함한 15개 파일을 로컬 커밋에 인계한다. 후속 기능 및 실제 연동은 위 인계를 따른다.
