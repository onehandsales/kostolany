# 서비스7 서른한 번째 묶음 공유 주소와 Friend Link

<a id="sharing-implementation-20261213"></a>

## A. 착수와 계약 대조

착수 HEAD는 `8736c792e21e3bef9d6aba8a250a17cb68b2372f` (`feat: prepare Unsplash photos and track usage`)였다. 앞선 커밋은 `93af938`, `8120f85`, `743850d`, `395fedf`였다. INDEX와 작업 트리에 변경이 없었고 상위·작업 경로의 별도 `AGENTS.md`는 발견되지 않았다. 이전 85개 제품 경로와 723개 통과 근거, 첫 전체 회귀의 JDBC 집계 실패 및 수정은 [Unsplash 추가 재검토](BACKEND_UNSPLASH_PREPARATION_RESULT.md#unsplash-preparation-review-20261213)에 보존한다.

[프로젝트 범위](../AGENT/PROJECT_SCOPE.md), [실행 계획](MEDIUM_PARITY/EXECUTION_PLAN.md), [서비스6 상세 검토](DB_API_STAGE6_REVIEW.md), [공통 규칙](../AGENT/SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md), [Backend](../AGENT/SOFTWARE_AGENT/BACKEND_AGENT/README.md), [DB](../AGENT/SOFTWARE_AGENT/DB_AGENT/README.md), [FE](../AGENT/SOFTWARE_AGENT/FRONT_AGENT/README.md)를 대조했다. [공유 상세 §8](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#sharing), [SHR-001~003](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/API_DISCOVERY_SHARING.md#api-shr-001), [DB-SHR-01](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY/DATABASE.md#db-shr-01), [QRY-06](../AGENT/DESIGN/DB_API_FOUNDATION/TABLE_CATALOG.md#qry-06), [현재 멤버십 자격](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement), [OpenAPI](../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json)를 적용했다. [본문](BACKEND_READING_RESULT.md)·[목록](BACKEND_LIBRARY_RESULT.md)·[공개 신원](BACKEND_PUBLIC_IDENTITY_RESULT.md)·[사진 권한](BACKEND_ASSET_ACCESS_RESULT.md)의 현재 접근 검사와 토큰 검증을 재사용한다.

보관 원본의 카드 시트(02), 링크 복사 안내(03), 이미지 저장 안내(Downloading an image 02)를 직접 열었다. Friend Link와 Share via는 메뉴에 보인다. 발급·수신이나 사진 앨범의 실제 파일은 그 화면으로 확인할 수 없다. FE는 SharingProvider에서 계정·세대에 따라 시트를 닫고 ShareSheet에서 닫힌 요청을 폐기한다. `articleShareTarget`과 `types`는 글과 구절의 미리보기 주소를 만들며 native와 Web adapter가 복사·OS 전달·캡처를 맡는다. U-F39/40은 유지한다. [보관 공유 분석](<../medium/flows/Home/Story detail/Sharing a story/ANALYSIS.md>) · [카드 저장](<../medium/flows/Home/Story detail/Sharing a story/Downloading an image/ANALYSIS.md>) · [FE 공유 코드](../FE/src/features/sharing/ShareSheet.tsx) · [수명 시험](../FE/src/app/navigation/SharingNavigation.test.tsx)

주소·grant·해석은 sharing 소유다. reading이 소유한 `FriendLinkVerification` 인터페이스를 기존 `FriendLinks`가 구현하도록 의존 방향을 조정했다. 이 방식으로 sharing이 reading과 collections의 현재 접근·구절 공개 계약을 호출할 수 있고, 기존 검증용 DB 저장소는 sharing 안에 남는다. 상태를 조회하는 `SHR-001/003`은 읽기 스냅샷을 소유한다. `SHR-002`의 발급 근거는 DB-SHR-01 행에 저장하고, QRY-06은 별도 테이블 없이 파생한다.

## B. SHR-001 일반 공유 주소

`ShareController.address → ShareQueries.address → ShareUrls.address`가 글·작가·Publication·토픽·공개 목록의 typed UUID 주소와 `ShareAddress`를 만든다. 공용 본문 카드, 공개 프로필 사진과 검증된 보관 아바타, 현재 공개 목록을 조합한다. 인용 없는 글은 본문 전문을 읽지 않는다. 인용은 `PassageReading`과 같은 현재 표현·선택 가능 블록·UTF-16 경계를 검사하고 fragment에는 버전과 좌표만 싣는다. 사진 없는 카드와 명시적인 nullable 구절을 반환한다. 소유한 private 목록에는 `SHARING_NOT_ALLOWED`를 반환한다.

## C. SHR-002 Friend Link 발급

`FriendLinkIssuance`는 현재 계정을 잠근 뒤 계정·operation으로 과거 grant를 확인한다. 최초 발급에는 Story를 잠그고 현재 접근과 `memberOnly`, 작성자 또는 현재 검증된 Friend를 확인한다. 작성자 예외에는 entitlement version이 없고 Friend는 DB-MEM-07의 확인 버전을 저장한다. 발급 자격은 DB 시각과 기존 검증 거래 및 구독 유효 구간에서 파생한다. `FriendGrantRepository`는 자격 근거, 당시 origin, 키 ID와 digest를 한 번만 저장한다. 서명 원문은 전용 비밀 키와 고정 입력으로 재현한다.

같은 operation의 다른 Story는 `OPERATION_CONFLICT`다. 동일 입력의 replay는 당시 발급 사실을 확인하면서 현재 대상 접근을 검사한다. 접근 철회는 기존 grant 식별자만 포함한 `unavailable`이고, 키 교체 후 재응답은 당시 origin과 보존한 검증 키를 사용한다. `memberOnly`는 발급 요건으로 사용하며 일반 읽기의 접근 정책은 기존 CNT 경로를 따른다.

## D. SHR-003 URL 해석과 수신자 접근

`ShareUrls.parse`는 origin·포트·typed 경로·query와 fragment를 메모리에서 검사한다. `ShareQueries.resolve`는 같은 읽기 스냅샷에서 원본 유형, 현재 접근, 필요한 Friend 서명과 grant 및 구절의 현재 표현을 확인한다. 공유 컨트롤러는 클라이언트가 보낸 URL을 외부 요청에 사용하지 않는다. 후속 CNT-001/002·AST-004와 공개 목록·신원 조회는 각 요청에서 원본 상태를 다시 확인한다.

## E. 검증 및 인계

| 요구 | 전송 값·원본 | 실제 검증 |
| --- | --- | --- |
| REQ-SHARE-001 · REQ-READ-004 · REQ-SHARE-004 | 주소 복사와 카드 미리보기에 필요한 `ShareAddress`·`ShareCardData`·`Passage`. QRY-06에서 프로필·목록·카탈로그·현재 revision과 선택 표현을 조합 | 다섯 종류의 주소→해석→목적지, UTF-16 두 칸인 문자, 본문 버전·원문 불일치, private 목록·Block, 본문 사진 제외와 no-store |
| REQ-SHARE-002 · REQ-MEM-009 | 작성자 또는 현재 검증 Friend의 `FriendGrantResult`. QRY-03의 자격, DB-MEM-07과 DB-SHR-01에 저장한 발급 증거 | 작성자·Friend·Member·Free/Sandbox·미확정 구분, 계정별 operation, 경합·커밋 실패·단절·키 교체 |
| REQ-SHARE-003 | `ResolvedLink`와 선택적 token·구절. 허용 origin, 저장 grant 및 수신자의 현재 원본 | 무효 origin·경로·query·fragment, grant 변조·부재, 목록 비공개·삭제, Block·본문 버전 변경 및 후속 CNT-001/002·AST-004 |

[통합 추적표](../AGENT/DESIGN/DB_API_INTEGRATION/TRACEABILITY.md)의 구조 대조 이후 이번 단계의 실제 실행 근거는 이 문서에서 관리한다.

| 규칙 | 구현과 검증 위치 |
| --- | --- |
| BE-ARCH-001/002 · BE-DOC-001 | sharing Controller/application/저장소, reading의 검증 포트, `ArchitectureTest`, 한글 KDoc·format 검사 |
| BE-SEC-001 · API-SEC-001 | 공통 인증 레이어와 no-store, `ShareUrls`의 허용 origin과 로컬 해석, `FriendLinks`의 MAC·grant·digest, `ReadingApiIntegrationTest`의 인증 및 오류 시험 |
| BE-TX-001~004 · API-WRITE-001 | 읽기 스냅샷, actor→Story 잠금, 단일 grant 커밋과 replay, PostgreSQL 잠금 관측·커밋 실패와 응답 유실 시험 |
| BE-QUERY-001 · DB-INDEX-001 | 카드 최소 투영, 기존 PK 및 actor+operation 유일 제약, JDBC 관측과 실행 계획 |
| API-COMPAT-001 · DB-MIG-001 | OpenAPI HTTP 표본·위반 반례, V1~V4 migration·schema 주석 검사, 원본 해시 비교 |

FE adapter는 실행 직전의 현재 접근을 확인하고, Friend Link의 복사 실패나 응답 유실에는 기존 operationId로 복구한다. 화면·계정이 바뀌면 늦게 온 응답을 버린다. 링크 해석에는 fragment를 포함한 전체 URL을 전달하고, 선택 범위와 접근 불가 안내는 서버의 현재 결과를 사용한다. 검증용 token은 일시적인 문맥으로만 전달한다. navigation 영속화·분석 데이터·공유 로그에는 넣지 않는다.

LC-E03에는 실제 공개 HTTPS origin·키 회전과 복구, iOS/Android 앱 설치 여부에 따른 AASA/assetlinks 및 Web fallback, 실제 기기 복사·OS 전달·사진첩 저장과 상대방 열기가 남는다. U-F39/40 및 조건부 9행·6사안(CA-P03, MM-P01, MM-U01, NS-U01, NS-U02, NS-U03)은 유지한다. CA-F17과 MM-F15는 같은 CA-P03이다.

### 환경과 실행 이력

명령은 `BE`에서 실행했고 Java는 기존 Corretto 21.0.5, Wrapper는 Gradle 8.14.3을 사용했다. Docker 28.5.1의 로컬 `unix:///Users/jaegeunsong/.docker/run/docker.sock`을 명시하고, 설치돼 있던 `docker.io/library/postgres:17.12-bookworm`(digest `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`)으로 실행했다. 확인된 DB는 `kostolany_integration_stage7`, PostgreSQL 17.12, UTF8, UTC다. `foundation_runtime`은 app USAGE와 grant INSERT 권한이 있고 app CREATE와 auth USAGE 권한이 없었다. DB 데이터는 전용 컨테이너 볼륨의 `/var/lib/postgresql/data`에 두었다. `grant-01` 중 DB가 `127.0.0.1:55002`로 매핑됐고, Spring과 Auth/JWKS도 각 실행의 loopback 임시 포트만 사용했다. 시험 종료 훅에서 해당 컨테이너와 익명 볼륨을 제거하고 HTTP 서버를 종료한다.

격리 DB 실행에는 `DOCKER_HOST=unix:///Users/jaegeunsong/.docker/run/docker.sock`, `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`와 고정 `JAVA_HOME`을 명령별로 지정했다. 실행별 시간과 입력 SHA-256, Gradle 로그 및 신규 JUnit XML은 `BE/build/reports/sharing-stage7/<실행명>/`에 있다. 집중 명령은 `/usr/bin/caffeinate -di ./gradlew --no-daemon --continue architectureTest integrationTest --tests '*ReadingApiIntegrationTest'`다. 표의 시간은 UTC다.

| 실행 | 시작–종료 UTC | 종료 코드 | 결과 |
| --- | --- | ---: | --- |
| address-01 | 10:00:49–10:01:01 | 1 | 공개 목록 name/description의 nullable 타입 때문에 Kotlin 컴파일 실패. 공개 원본의 필수 필드를 명시적으로 확인하도록 수정 |
| address-02 | 10:01:33–10:01:57 | 1 | 아키텍처 시험의 HTTP 모듈 목록에 sharing이 빠진 것을 확인. 동일 의존 검사가 공유 API에도 적용되도록 등록 |
| address-03 | 10:02:45–10:03:23 | 1 | 통합 시험의 잘못된 JWT 오류 기대값을 실제 공통 계약 `AUTH_INVALID`로 수정 |
| address-04 | 10:03:40–10:04:17 | 0 | 아키텍처 3개와 실제 HTTP·PostgreSQL 35개 통과 |
| grant-01 | 10:07:57–10:08:56 | 0 | 아키텍처 3개와 실제 HTTP·PostgreSQL 38개 통과 |
| resolve-01 | 10:13:53–10:15:02 | 1 | DB 시험 명령에 승인 환경 변수가 누락됐다. 승인 가드가 실행을 거절했고 통합 시험은 시작되지 않았다 |
| resolve-02 | 10:15:21–10:16:57 | 0 | 같은 소스에서 고정 환경을 명시해 재실행. 아키텍처 3개, 실제 HTTP·PostgreSQL 40개, OpenAPI HTTP 표본 305개·위반 반례 26개 통과 |
| format-01 | 10:18:33–10:19:36 | 0 | 변경 Kotlin만 정렬한 뒤 전체 `formatCheck` 및 `koreanDocCheck` 통과 |
| sharing-review-01 | 10:20:14–10:22:03 | 1 | 아키텍처 3개·KDoc 2개 통과. 통합 43개 중 삭제 목록 fixture 1개가 `db_lib_01_10`에 거절됐다. 삭제 시 이름·검색키·설명을 함께 비우도록 fixture를 수정했다. 발급 응답을 읽지 못한 실제 TCP 단절과 동일 명령 복구, JDBC 계획 시험은 통과했다 |
| sharing-review-02 | 10:23:06–10:24:43 | 0 | 아키텍처 3개, KDoc 2개, 실제 HTTP·PostgreSQL 43개 통과. 읽기·사진·공개 목록·신원·토픽을 포함한 HTTP 표본 329개와 위반 반례 26개를 확인했다 |
| full-01 | 10:25:10–10:37:14 | 0 | 필수 검사를 새로 실행해 732개 통과. 최종 OpenAPI 검사기는 세 공유 API의 성공 표본이 모두 있어야 통과하며 요청·응답 위반 반례 26개를 거절했다 |

독립 검토에서 URL 경로의 UUID가 공용 UUID v4 판정과 달랐다. version과 variant를 일치시키고 유효한 ASCII 대문자 UUID도 받도록 수정했다. HTTPS scheme과 호스트는 대소문자를 정규화하며 경로 종류와 포트는 고정 계약을 적용한다. 집중 시험에 비-v4 거절과 같은 origin의 대문자 입력 왕복을 추가했다.

### 비용과 PostgreSQL 동시성 근거

`sharingQueryCostAndGrantIndex`는 전용 DB에 합성 grant 1,200건을 삽입하고 같은 글에 새 발급을 실행했다. `ANALYZE` 뒤 runtime 계정에서 제품과 동일한 두 grant 조회를 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`으로 확인했다. actor+operation은 `db_shr_01_5`, ID 검증은 `db_shr_01_4`를 사용하는 index scan이었다. 각 계획은 실제 1행 및 공유 버퍼 hit 3회였다. 새 인덱스가 필요하다는 근거는 없었다. 수치는 합성 단건 요청과 해당 실행 환경에 대한 결과다.

| 요청 | JDBC 조회 시도/성공 | 쓰기 호출 | 응답 UTF-8 bytes |
| --- | ---: | ---: | ---: |
| guest 글 주소 | 2/2 | 0 | 357 |
| 작성자 신규 Friend Link | 6/6 | 1 | 471 |
| 작성자 동일 operation 재확인 | 5/5 | 0 | 470 |
| guest Friend Link 해석 | 2/2 | 0 | 218 |
| guest 미등록 preview 인자 거절 | 0/0 | 0 | 257 |

같은 operation의 동시 요청은 잠금이 걸린 계정 행에서 실제 PostgreSQL 대기를 관측했다. 잠금 해제 후 신규 응답과 replay가 같은 URL·grant ID로 수렴했고, 별도 연결의 grant는 1건이었다. 지연 제약 trigger로 commit을 실패시켜 grant 0건을 확인한 뒤 동일 명령으로 복구했다. 연결 유실 시험은 PostgreSQL 대기 중 TCP를 닫고 잠금을 풀었다. 새 POST 전 별도 연결에서 최초 grant를 확인했으며 이후 replay에서 같은 grant의 수신자 링크를 열었다.

해석 도중 PostgreSQL 대기와 별도 연결의 Block, 목록 비공개 전환, 현재 revision 변경을 각각 관측했다. 이미 시작한 요청은 자기 스냅샷을 사용했고 새 요청은 차단·비공개·오래된 구절을 각각 거절했다. 본문·설명·사진 endpoint도 차단 후 재진입을 거절했다. 주소와 해석 호출에서 원본·receipt·읽기 행의 건수는 바뀌지 않았고 발급만 grant 한 건을 썼다.

### 최종 검사와 자원 종료

최종 실행 명령은 `/usr/bin/caffeinate -di ./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`다. 단위 76개, PostgreSQL 통합 646개, 아키텍처 3개, 한글 KDoc 2개, migration 4개, schema comment 1개로 총 **732개**를 실행했다. 최종 JUnit 실패·오류·skip은 각 0개다. 기존 85개와 이번 공유 3개를 합쳐 제품 매핑은 **88/115개**다. 통합 검사 중 읽기 43개에 이번 공유 9개가 포함되고 사진 71개도 재실행했다. 읽기 검사기의 실제 HTTP 표본은 329개, 위반 반례는 26개다. 최종 Gradle 작업 16개는 실행됐고 Kotlin 플러그인 진단의 `SKIPPED`는 JUnit과 별개다. `supabaseTest`는 이번 격리 범위 밖이다.

검증 입력 254개의 실행 전후 및 감사 시점 해시가 일치한다. 소스 manifest SHA-256은 `da38cd1ebcf22cda548b4841817f6bae4df30bad15c925156e54607667331f35`다. `bootJar` SHA-256은 `8d2d03c8c493ac3df347678dc66fb0684e3aa0023535b82b64772a35c8031881`이고 패키지 클래스 633개를 로컬 컴파일 결과와 바이트 단위로 맞췄다. 네 원본 DDL·OpenAPI와 JAR에 들어간 Flyway V1~V4의 개별 SHA-256은 인계 검증본과 일치하며 `BE/build/reports/sharing-stage7/final-audit.json`에 기록했다. 제품 설정에는 배포 키나 실제 origin을 넣은 변경이 없다.

전체 실행의 전용 PostgreSQL 컨테이너 18개와 모든 실행에서 생성한 전용 컨테이너 24개의 종료를 각 ID로 대조했다. 관측한 loopback 포트 92개에 남은 리스너가 없고 해당 로컬 Docker의 컨테이너와 볼륨은 각 0개다. `BE/build/supabase-stage7`는 처음과 같은 inode로 보존돼 있다. FE·Web·보관 medium과 실행 도중 생긴 다른 작업의 미추적 항목도 그대로다. HEAD는 인계 커밋이며 이번 변경은 작업 트리에 있다.

<a id="sharing-precommit-review-20261213"></a>

## 커밋 전 추가 재검토

착수 HEAD는 `8736c792e21e3bef9d6aba8a250a17cb68b2372f`였고 INDEX는 비어 있었다. 앞선 공유 구현과 별도 미추적 디렉터리를 각각 확인했다. [후속 색인](FE_MEDIUM_PARITY_BACKLOG.md#service-followups), [REQ-SHARE-001~004](../AGENT/DESIGN/FUNCTIONAL_SPEC/SHARING.md), [공통 전송 한도](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md#protocol), [현재 멤버십 자격](../AGENT/DESIGN/DB_API_DETAIL/MEMBERSHIP_MEDIA.md#entitlement)을 다시 대조했다.

| 규칙과 발견 | 수정 및 실제 HTTP/PostgreSQL 회귀 |
| --- | --- |
| API-SEC-001·API-COMPAT-001, REQ-SHARE-001/004. 공백뿐인 인용 입력, 원본 제목, 해석한 선택이 각각200이었다. | `ShareController`와 `ShareQueries`에서 FE와 같은 ECMAScript 공백으로 입력과 원본을 판정한다. 빈 구절400, 공유할 수 없는 제목403, 해석된 공백 구절409를 확인한다. 정상 구절의 원문 공백을 보존하고 NUL·짝 없는 서러게이트·뒤집힌 좌표는400으로 거절한다. |
| BE-QUERY-001·API-SEC-001. 짧은 URL에 담긴 좌표로 한국어 약 36만 자를 선택해도1MiB를 넘는 JSON을200으로 받았다. | 주소와 해석은 실제 UTF-8 JSON을 기준으로 공통 상한을 적용한다. 짧은 구절200과 전체 구절413을 비교하며 일부 응답을 보내지 않는다. 발급 응답은 최대 4,096자의 ASCII origin과 고정 길이 식별자·토큰으로 조합돼 상한 안에 있다. |
| BE-SEC-001, REQ-MEM-009. 동일 앱·구독의 Friend 현재 항목에 Member 증명 거래를 연결해도 발급됐다. | `PublicMembershipRepository.current`가 상품과 증명 거래의 등급 일치를 검사한다. 결속 오류는503이며 grant가 없는 것을 별도 연결로 확인한다. 같은 등급의 기존 상품 매핑은 계속 비교 대상에 포함하며, 작성자 예외와 이미 확정한 발급의 replay는 그대로 검증한다. |

| 실행 | 시작–종료 UTC | 종료 코드 | 결과 |
| --- | --- | ---: | --- |
| precommit-repro-01 | 10:43:19–10:44:37 | 1 | 실제 HTTP·PostgreSQL 46개 중 공백 인용, 제목, 응답 크기 3건 재현 |
| precommit-repro-02 | 10:45:21–10:46:24 | 1 | 실제 HTTP·PostgreSQL 48개. 복원한 공백 구절과 잘못 결속된 Member 증명을 추가해 5건이 모두 기존200으로 재현 |
| precommit-focus-01 | 10:47:13–10:48:57 | 0 | 변경 Kotlin 포맷 적용과 포맷·KDoc·아키텍처 검사 통과. 읽기 48개와 공개 신원 45개 통합 통과, 실제 HTTP 표본 348개·스키마 위반 26개 확인 |
| precommit-full-01 | 10:49:12–10:56:45 | 0 | 필수 gate와 JAR 모두 재실행. JUnit 737개 통과, 실패·오류·skip 각 0개 |

재현 실행은 본문과 같은 고정 Corretto·Docker·PostgreSQL 및 loopback 환경에서 `/usr/bin/caffeinate -di ./gradlew --no-daemon --continue integrationTest --tests '*ReadingApiIntegrationTest'`를 사용했다. 요구와 상세 계약에 명시된 경계를 적용해 DDL·Flyway·OpenAPI 수정이 필요하지 않았다.

포맷 적용을 포함한 집중 실행은 `/usr/bin/caffeinate -di ./gradlew --no-daemon --continue -I build/reports/sharing-stage7/format-targets.gradle formatApply formatCheck koreanDocCheck architectureTest integrationTest --tests '*ReadingApiIntegrationTest' --tests '*PublicIdentityApiIntegrationTest'`였다. 단일 grant 조회는 기존 유일 인덱스 두 개를 계속 사용했고 주소·발급·재확인·해석의 JDBC 호출 횟수는 앞선 측정과 일치했다. 현재 공유에는 추가 외부 호출이 없다. JDBC의 공통 기본 연결 3초, SQL 5초, 잠금 대기 2초와 제한된 재시도 경계를 그대로 사용했다.

최종 명령은 `/usr/bin/caffeinate -di ./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`였다. PostgreSQL 통합 651개 중 읽기 48개, 공유 14개, 사진 71개가 포함됐으며, 단위 76개·아키텍처 3개·한글 KDoc 2개·migration 4개·schema comment 1개로 총 737개다. 읽기 검사기는 실제 HTTP 표본 348개와 위반 반례 26개를 대조했다. 제품 매핑 88/115개를 재확인했다. 기존 Gradle Kotlin 플러그인 진단만 `SKIPPED`로 표기됐고 `supabaseTest`는 이번 범위 밖이다.

이번 검증 입력 manifest SHA-256은 `a8d2bfef23b066ebd76ef00b94b704cea15219fa09476f32cc8d7433b32f21bc`다. `bootJar` SHA-256은 `06b743b79c9ba9bb5b42032368e3ae0b39452ec9738da1bbf2d829fdd99a22be`이고 제품 클래스 634개가 실제 컴파일 결과와 바이트 일치했다. 네 원본 DDL·OpenAPI·패키지 Flyway V1~V4 해시와 Git 보호 경로를 이전 실행과 대조했다. 이전 감사와 구분한 결과는 `BE/build/reports/sharing-stage7/precommit-final-audit.json`에 있다.

재검토 전용 컨테이너 22개는 같은 ID로 모두 종료를 확인했다. 재검토에서 관측한 포트 73개에 리스너가 없고 로컬 Docker 컨테이너·볼륨은 각 0개다. 이전부터 있던 Supabase 경로와 다른 미추적 작업은 보존했다. 실제 공개 origin·키 운영·FE·기기 및 LC-E03, 조건부 9행·6사안은 기존 인계를 따른다. 확정된 공유 구현과 이 재검토를 사용자 요청에 따라 한 로컬 커밋에 담는다.
