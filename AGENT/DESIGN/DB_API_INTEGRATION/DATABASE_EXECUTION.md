# 통합 DDL 격리 실행 검증

**서비스7 추가 실행 — 2026-12-06:** [공통 기반 C/D 결과](../../../TODO/BACKEND_FOUNDATION_RESULT.md#service7-database-execution-20261206)는 실제Spring+일반PG9시험과 로컬Supabase1시험의 별도 근거다. 이 문서의 기존1,764검사/5경합/26테이블 실행과 집계를 섞지 않는다. 원본DDL/검증SQL/과거JSON은 그대로 보존했고 원격Supabase/업무/기기/공급자 검증은 남아 있다.

**2026-12-06 추가 검토:** [검증 도구 보완·재실행](#rereview-20261206). 기존 DDL 두 수정은 유지하며, 검증의 잘못된 성공 가능성을 보완했다. 최신 결과는 일반 PG 17.12의 1,764 assertions·실제5경합·DB 부정 대조6건과 별도 도구 실패 시험9건이다. Supabase/서버/공급자 실행과 구분한다.

기준 커밋 `fd77045`, 요청 기준일 2026-12-05. [실제 결과](validation/database-execution-result.json) · [실행 도구](validation/run_postgres_validation.py) · [검증 SQL](validation/validate_database.sql) · [현재 체크리스트](../../../TODO/DB_API_INTEGRATION_CHECKLIST.md#database-execution-fd77045).

**일반 PostgreSQL 17의 신규 적용·실제 제약·SQL 절차·독립 연결 경합·파일 실패 복구를 검증했다. Supabase 플랫폼 호환성, Spring 연동, 전체 계약 확정과는 별도 판정이다.** 73개 전체의 카탈로그와 주석을 검사했으며, 실제 입력/변경 시나리오는 최신 결과의 `dataScenarioTables`에 표시한 26개 테이블 범위다. 기존 23개 표기에서 빠졌던 topic(정상 입력/중복 순번), related_topic(없는 대상 FK), story_day_aggregate(완료 수치의 반쪽 NULL) 검증을 포함하며, 26개 모두의 정상 전체 흐름이 검증된 것은 아니다. 모든 테이블의 모든 상태 조합이나 전체 사용자 흐름을 실행했다는 뜻은 아니다.

## 입력과 규칙

- [프로젝트 범위](../../PROJECT_SCOPE.md), [소프트웨어 규칙](../../SOFTWARE_AGENT/README.md), COMMON의 [엔지니어링](../../SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md)·[API 계약](../../SOFTWARE_AGENT/COMMON/API_CONTRACT.md)·[품질/작업](../../SOFTWARE_AGENT/COMMON/QUALITY_AND_WORKFLOW.md).
- BACKEND의 [책임/구조](../../SOFTWARE_AGENT/BACKEND_AGENT/README.md)·[Kotlin/Spring](../../SOFTWARE_AGENT/BACKEND_AGENT/KOTLIN_SPRING.md)·[트랜잭션](../../SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md), [DB 규칙](../../SOFTWARE_AGENT/DB_AGENT/README.md)·[Supabase 방향](../../SOFTWARE_AGENT/DB_AGENT/SUPABASE_SETUP.md). 관련 규칙 전체에서 실행·권한·모듈·주석·외부 효과 경계를 확인했다. QLT-TEST-002의 격리 환경/실제 migration/fixture 한계와 BE-DOC-001의 한글 보조 코드 주석을 적용했다.
- [요구](../REQUIREMENTS.md)·[기능](../FUNCTIONAL_SPEC.md)·[논리 관계](../DATA_MODEL.md)·[API 윤곽](../API_OUTLINE.md)의 최신 재검토/인계, [공통 기준](../DB_API_FOUNDATION.md)·[영역1~5](../DB_API_DETAIL.md)·[6사안](../DB_API_DETAIL/CONDITIONAL_CONTRACTS.md), [통합 추적](TRACEABILITY.md), 관련 TODO의 조건부 판정을 입력으로 사용했다. 이전 전체 영역 검토를 재수행한 것으로 집계하지 않는다.
- FE → Spring application → JPA/JDBC → Supabase PostgreSQL 방향과 모듈형 모놀리스를 유지한다. Auth/Storage/발송/결제 효과를 JDBC 트랜잭션으로 간주하지 않는다. 제품 백엔드/FE 구현은 이번 범위에 없다.
- 멤버십·구독·결제·혜택 유지, Facebook/P01 제외. 수정 근거는 아래 직접 FE 근거와 보관 medium이다. 최신 공식 Medium으로 로컬 동작을 바꾸거나 새 제품 정책을 정하지 않았다.

## 실제 환경과 변경 범위

| 항목 | 실제 사용/한계 |
| --- | --- |
| 시작 상태 | HEAD=fd77045, 작업 트리 깨끗함. 기존 tracked 파일 1,379개의 SHA-256을 먼저 보관 |
| Docker/Supabase | 기존 Docker Desktop 시작을 시도했으나 privileged port mapping/vmnetd 초기화 오류로 엔진 접속 실패. 관리자 설정/권한 도우미를 수리하지 않았으며 컨테이너·볼륨·실제 Supabase 프로젝트를 만들지 않음 |
| PostgreSQL | 공식 17.12 source tarball을 임시 디렉터리에 빌드. macOS arm64, UTF8, UTC, libc `C/C` locale. 실제 버전/빌드 옵션은 결과 JSON의 environment |
| 설치 범위 | 기존 컴파일러 사용. Homebrew 설치/업그레이드·서비스 등록·shell PATH·프로젝트 환경 설정 변경 없음. `--without-icu --without-readline --without-zlib`; SSL/외부 확장은 구성하지 않음 |
| 접속 | 이번 도구가 새로 만든 `/tmp/kostolany-pg-*`의 0700 private Unix socket. 소켓 번호 55432, `listen_addresses=''`, 외부 TCP 포트 없음. 외부 PG 환경 변수/사용자 psqlrc/연결 URL을 사용하지 않음 |
| DB | `kostolany_integration_review`, 복구용 `kostolany_integration_recovery`. 매 실행에서 새 initdb, 기존 데이터가 있는 DB를 입력으로 받지 않음 |
| 역할 | fixture_admin은 격리 bootstrap만 담당. 비슈퍼유저 ddl_owner가 앱 DDL을 적용. 별도 app_runtime의 DML/함수 권한 및 DDL 거절, unrelated의 app 접근 거절 시험 |
| 관리 객체 대체 | 별도 bootstrap이 `auth.users(id uuid PRIMARY KEY)`와 합성 ID 3개만 생성. 소유자는 fixture_admin, ddl_owner에는 schema USAGE/테이블 REFERENCES만 부여. 앱 migration에 관리 객체를 편입하지 않음 |
| 확장 | 기본 plpgsql만 사용. 앱 DDL에 필요한 추가 확장 없음. Supabase 확장·Auth migration·Storage schema·RLS·Data API·관리 역할·TLS/풀러는 미검증 |
| 종료 | 각 실행에서 전용 서버를 정상 종료하고 해당 cluster data를 삭제. 실제 테스트 프로세스의 종료/정리 결과와 로그 위치는 결과 JSON에 기록. 빌드와 조사 자료는 작업용 임시 디렉터리이며 프로젝트 런타임 의존성이 아님 |

공식 source SHA-256: `9cf136a703d8ee2f83465c43be4e9e8e7930c82b0bfba13be7e2537be769ac55`. 로컬 source/binary 경로와 실행 시간은 결과/실행 기록에 남긴다. 다운로드한 공식 checksum과 직접 계산값을 대조했다. 실제 Supabase PostgreSQL의 패치 버전·locale·설정이 이 환경과 같다고 확인한 것은 아니다.

## 실제 실행 결과

| 검증 | 결과와 정확한 범위 |
| --- | --- |
| 적용/컴파일 | 비슈퍼유저로 000 → 010 → 020 → 030 모두 적용. SQL/PLpgSQL 함수 생성 및 호출, 순환 참조 생성 순서 확인 |
| 전체 카탈로그 | 73테이블·831컬럼의 이름/타입/NULL/default/명시 C collation, 173FK의 열/대상/삭제/지연 속성, 616테이블 제약·154별도 인덱스 개수를 추적표와 대조. PK/UNIQUE 자동 인덱스는 154에 중복 계산하지 않음 |
| 주석/기본 SQL | 73테이블·831컬럼의 한 줄 한글 주석, Unicode/JSON 함수, 정상 입력과 CHECK/unique/FK 반례, 주석 검사 자체의 부정 대조. 두 신규 NULL 반례도 기존 validate_database.sql에 추가 |
| 소유/본문/삭제 | 잘못된 본문 revision·발행 소유자·다른 토론 부모 거절. 댓글 tombstone 뒤 자식 유지, 참조 중 파일/음원/인정 원본 삭제 거절, 초안 참조 CASCADE 및 rollback 복원 |
| 실제 동시 연결 5건 | 동일 Digest slot/다른 event ID, 순번 할당 rollback, expectedVersion 충돌, 발행 직렬화/응답 유실 재조회, 부모 잠금과 음원 정리 경쟁. 각 사례에서 별도 backend PID 및 `pg_blocking_pids`의 실제 대기를 관측한 후 확정/롤백하고 최종 상태 검사 |
| 통계 | 입력 cut 뒤지만 낮은 fact 순번인 자료가 단일 watermark로 누출되는 반례 확인. receipt cut+fact watermark의 이중 조건으로 제외. 미판정 입력/NULL gap의 sealed 거절, 합성 완료 근거 수용, terminal 근거 정리와 최소 영수증 유지, purge 뒤 영속 순번 사용 |
| 음원/기기 | 조각 PK 중복·불완전 ready·lease 없는 sending 거절. SQL 완성 조회에서 pending/범위 누락 거절, 연속된 합성 ready 수용. 오래된 부모 generation 및 A→B→A 기기 연결의 이전 generation 명령이 0행 변경 |
| 역할 | unrelated 접근과 PUBLIC 함수 호출 거절. runtime DML 수용/DDL 거절, 앱 migration/runtime의 auth fixture 쓰기/조회 제한. 실제 Supabase 권한 설정의 결과가 아님 |
| 복구/재현 | 기존 app 재적용 가드와 auth 전제 누락 거절. 010/020/030 끝에 각각 오류를 주입하여 실패 파일만 rollback, 앞 파일의 0/68/70 테이블 상태 유지 확인. 실패 파일 재적용 후 깨끗한 DB의 제약 fingerprint 일치 및 검증 SQL 재실행 |
| 실행 계획 | 목록 정렬·미판정 입력·pending outbox의 SELECT에 EXPLAIN ANALYZE/BUFFERS 실행. 작은 합성 데이터의 계획/실행 근거이며 운영 규모의 인덱스 효율·지연·부하 통과가 아님 |

동시성 시험은 시간 sleep으로 우연한 충돌을 가정하지 않는다. 연결 A의 완료 표식 → 연결 B 명령 → 서버의 blocking PID 확인 → A 확정/롤백 → B 결과/종료 회수 순서이며 bounded deadline을 둔다. 조회 polling의 짧은 대기는 동기화 근거가 아니다.

잠금·버전 WHERE·세대 fence·cut 조회·조각 완성 조회는 **시험용 SQL 절차**다. 향후 Spring application이 같은 트랜잭션/잠금 순서/오류 재시도 경계를 구현해야 한다. DB가 자동으로 호출해 주거나 `@Transactional` proxy/권한/외부 응답 처리가 검증된 것은 아니다. 5초/30초·공개 사용자/일 정의는 유지하되 이 합성 자료로 실제 독자 식별·시간 누적·일 경계·수집 완전성을 확정하지 않는다.

## 발견과 수정 전후

| ID/분류 | 수정 전 실제 결과 | 수정/근거/영향 |
| --- | --- | --- |
| DBE-01 / DDL 누락 | mention의 end_offset=NULL이 CHECK 결과 NULL로 수용됨 | db_cnt_08_4에 `end_offset IS NOT NULL` 추가. [FE editorModel](../../../FE/src/features/editor/editorModel.ts)의 start/end 안전 정수·end>start, [상세 관계](../DB_API_DETAIL/CONTENT_ASSETS/DATABASE.md#db-cnt-08-appdocument_reference), [보관 멘션 흐름](<../../../medium/flows/Home/Publishing a story/Mentioning a user/ANALYSIS.md>)와 대조. image의 NULL 끝 위치는 그대로 허용. 정상 mention 형태는 수용, 누락은 SQLSTATE23514 |
| DBE-02 / DDL 누락 | ready Unsplash 이미지의 width/height=NULL 수용 | db_ast_01_17의 ready/deleting/deleted 외부 치수에 두 IS NOT NULL 추가. FE editorModel/useImageInsertion의 양수 치수와 상세 DB-AST-01의 ready 이후 치수 유지 계약. local/preparing의 기존 수명은 유지. 정상 외부 치수는 수용, 누락은23514 |
| DBE-T01 / 새 검사 도구 | 카탈로그 format_type의 text+별도 C collation, character(3) 표기를 manifest와 단순 문자열 비교해 실패 | 타입 별칭과 정렬 규칙을 구분하여 비교. DDL 타입을 바꾸지 않음 |
| DBE-T02 / 새 시험 fixture | 복구 반례가 이전 성공 영수증의 ID를 재사용해 의도한 소유 FK보다 먼저 unique23505로 실패 | 복구 반례에 독립 ID를 부여하여 실제23503 및 전부 rollback을 확인. 제품 제약을 완화하지 않음 |

DBE-01/02의 이유는 기존 계약의 필수 값을 DB에서도 보존하는 것이다. 애플리케이션 검사에만 맡기는 대안은 직접 JDBC 명령/동시 경로에서 잘못된 원본을 허용하므로 채택하지 않았다. 컬럼의 전역 NOT NULL은 image/preparing의 유효 NULL을 막으므로 채택하지 않았다. 행 상태별 CHECK만 강화했으며 테이블/컬럼/API 수와 사용자 동작은 변하지 않는다.

OpenAPI의 Mention은 start/end/target 필수이고 end는 Positive, AssetMetadata의 width/height는 필수 Positive다. 이미 동일 계약이므로 해당 JSON을 불필요하게 변경하지 않았고 전체 OAS/예시 검사를 다시 수행했다. 원본 상세 문서, DDL, 기존 검증 SQL, 실행 도구, 추적 source hash와 검토 기록을 함께 갱신한다. 이전 fd77045의 정적 통과 기록은 이 두 실행 결함이 없다는 증거로 재사용하지 않는다.

## 재현 절차와 안전 범위

이미 준비된 **PostgreSQL 17 실행 파일**을 지정한다. 이 도구는 DB URL을 받지 않으며 새 cluster만 생성한다. 설치가 필요하면 필요 범위/경로/정리 방법을 먼저 알린다. 일반 PostgreSQL fixture 검증을 허용한 이번 요청에 따라 아래 절차를 사용했다.

```sh
python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/run_postgres_validation.py \
  --pg-bin /absolute/path/to/postgresql17/bin \
  --result /absolute/path/to/database-execution-result.json
```

사용한 source 빌드는 공식 `postgresql-17.12.tar.bz2`/`.sha256` 다운로드·checksum 비교 → 전용 임시 경로 압축 해제 → `./configure --prefix=<전용 임시 경로>/pg17 --without-icu --without-readline --without-zlib` → `make -j6` → `make install` 순서다. 기존 PostgreSQL 설치나 Supabase 프로젝트에는 이 절차를 적용하지 않는다. prefix 밖에 설치하지 않았고 brew services/initdb 기본 데이터 경로도 사용하지 않았다.

도구 내부의 정확한 실행은 initdb(UTF8/C) → private socket pg_ctl start → fixture/역할 bootstrap → 파일별 psql `-X -v ON_ERROR_STOP=1` → catalog/validate_database.sql → 관계/5경합/절차/역할/SELECT 계획 → 별도 새 DB의 실패 주입/재적용 → pg_ctl fast stop → 해당 data 삭제다. 오류가 나도 결과에 실패를 기록한다. 로그는 합성 식별자/SQLSTATE만 사용하며 비밀키·실사용자 자료가 없다.

수동 psql 재현이 필요한 경우에도 새 전용 환경임을 확인해야 한다. validate_database.sql의 주소/DB명 검사는 보조 가드이며 운영/공유 DB를 시험 가능하게 만드는 허가가 아니다. 이 신규 설치 초안을 기존 데이터에 upgrade migration처럼 적용하지 않는다. Supabase 관리 객체/역할을 app migration으로 생성하지 않는다.

## 조건부와 서비스6 인계

| 사안 | 이번에 좁힌 범위 | 유지하는 잔여 |
| --- | --- | --- |
| CA-P03 | 자산/본문 참조와 NULL 치수/삭제 제약 | 실제 앱에서 Unsplash 영속 오프라인 적용 조건. CA-F17/MM-F15 중복 집계 없음 |
| MM-P01 | 음원 조각 제약·세대/전체 계획 SQL·삭제 경합 | 실제15음성 binding, 긴 본문 합성/출력/기기 재생, 공급자 unknown 복구 |
| MM-U01 | 물리 모델 생성/카탈로그 | 실제 스토어 상품·가격·변경 설정·서명/거래 연동 |
| NS-U01 | 동일 슬롯 unique와 실제 경합 | 발생/수신자/tailored/Digest 편성·시간의 미확인 범위와 실제 발송 |
| NS-U02 | 접수/인정 구분·cut·미판정/단절 상태·순번/경합 | 실제 독자 식별·누적·키 범위·일 경계·collector 완전성/집계 완료 근거 |
| NS-U03 | FK·rollback·최소 영수증·순번 유지와 정리 순서 | 목적별 보존/폐기 근거, 익명화/접수 종료 정책, 실제 정리/복구/공급자 자료 수명 |

상세 작성135/135·계약 검토126/135·조건부9행/6사안, 요구80·테이블73·컬럼831·HTTP115를 유지한다. 통합 산출물 작성/정적 대조에 **이 문서에 한정한 일반 PostgreSQL 실행 검증**이 추가되었다. Supabase 호환성·서버 연동·전체 계약 동결을 완료로 바꾸지 않는다.

서비스6 전체 상세 설계 검토에는 다음을 넘긴다: (1) 이번 두 CHECK 보완과 검증 범위/SQL 절차의 application 책임, (2) 실제 Supabase 17 버전·관리 Auth/Storage·roles/RLS·Data API 방향·TLS/풀러 확인, (3) 6사안의 공급자/공개 자료 한계와 실제 연동 준비, (4) Spring 구현 후 transaction 경계/권한/중복/계정 전환/외부 효과 시험, (5) 운영 규모 성능·백업/PITR·장애 복구. 문서 검토는 이 근거로 진행할 수 있지만 미확인을 실행 성공으로 닫을 수는 없다.

## 공식 기술 자료

2026-12-05 확인. 로컬 FE/medium의 제품 재현 기준은 변경하지 않는다.

| 자료 | 적용/한계 |
| --- | --- |
| [PostgreSQL17 CHECK/FK](https://www.postgresql.org/docs/17/ddl-constraints.html) | CHECK의 NULL 수용, NOT NULL과 상태별 필수 조건 구분, 참조/지연 제약. 실제17.12에서 반례 실행 |
| [PostgreSQL17 잠금](https://www.postgresql.org/docs/17/explicit-locking.html) | 독립 연결/행 잠금 경합과 rollback 후 결과 대조. Spring 트랜잭션 구현의 증거는 아님 |
| [공식17.12 source](https://ftp.postgresql.org/pub/source/v17.12/), [빌드 전제](https://www.postgresql.org/docs/17/install-requirements.html), [initdb](https://www.postgresql.org/docs/17/app-initdb.html), [pg_ctl](https://www.postgresql.org/docs/17/app-pg-ctl.html) | 기존 도구로 임시 prefix 빌드/UTF8 cluster/기동·종료. 운영 DB 설치/업그레이드 절차가 아님 |
| [Supabase Docker](https://supabase.com/docs/guides/self-hosting/docker), [확인한 compose](https://github.com/supabase/supabase/blob/9140cc71a49e5d90fd83ce740655bb5c661ec2ff/docker/docker-compose.yml) | 격리 Supabase 우선 검토. 당시 postgres17.6.1.136/gotrue2.199.0 구성 확인만 수행, 이미지/관리 Auth 실행 없음. 일반 PG fixture 성공으로 해당 조합 호환성을 주장하지 않음 |

## 별도 재검토 기록

실패 재현 뒤 원본 계약/FE → DDL, DDL → OAS/추적을 다시 대조했다. NULL 강화가 image/preparing의 유효 상태를 제거하지 않는 긍정 사례를 포함했다. 새 도구의 잘못된 타입 비교와 fixture ID 충돌도 제품 결함과 구분해 수정했다. 이후 전체 적용·관계·실제5경합·파일별 rollback·깨끗한 DB 재생성을 다시 실행하고 기존 정적 검사/예시/추적 검사를 재수행했다. 최종 판정은 연결된 결과 JSON의 성공과 파일 hash에 한정하며, 미실행 Supabase/서버/공급자 항목은 그대로 열린다.

최초 실행은 1,755 assertions·실제5경합을 통과했다. [두 NULL 반례의 실제 수정 전후](validation/database-regression-result.json)와 [최초 변경 보존 검사](validation/database-preservation-result.json)를 별도 보관한다. DDL 정적10,340 assertions/부정10건, OAS7,501 assertions/예시279개, 서비스5 회귀1,344 assertions, 6사안140 assertions/부정8건 및 링크/추적 검사를 통과했다. 검사 도구별 “정적만 수행” 범위는 해당 도구 자체의 범위이며 이번 별도 DB 실행 결과와 합쳐서 표현하지 않는다.

<a id="rereview-20261206"></a>

## 추가 검토 — 2026-12-06

직전 작업의 미커밋21개 파일을 포함하여 1,384개 파일의 hash를 먼저 보관했다. 기존 변경을 되돌리지 않고 DDL 차이·원본 계약/OAS·전체 카탈로그 판정·SQL 시나리오·실행 결과와 도구 코드를 다시 대조했다. COMMON/BACKEND/DB 규칙, 기존 FE/medium 근거와 아키텍처/지원 경계는 유지한다. 제품 설계를 새로 정하거나 다른 영역의 잔여를 닫는 작업이 아니다.

| ID | 발견과 근거 | 보완·대안·영향 |
| --- | --- | --- |
| DBE-R01 | 기존 음원 중복 시험은 동일 PK와 output_locator를 동시에 복제했다. 격리 DB에서 PK만 제거해도 locator UNIQUE 때문에23505로 실패하여 기존 시험이 통과하는 것을 실제 재현 | 별도 locator로 동일 복합 PK만 충돌시키고 SQLSTATE와 제약 이름을 함께 확인. PK 제거 시 새 입력이 수용됨도 대조했다. 개수/SQLSTATE만 검사하는 대안은 목표 제약 누락을 놓치므로 채택하지 않음. DDL 변경 없음 |
| DBE-R02 | cut 완료/terminal 근거 정리 시험은 SQL 오류가 없으면 True로 기록하고 변경 행/최종 필드를 확인하지 않았다. 순번 할당 뒤 실제 영수증 존재와 예약 경합 뒤 최종1행 확인도 약했음 | RETURNING ID·정리 후 NULL/유지 필드·접수 종료 경계·확정 영수증·예약 건수를 조회하여 비교. 0행/빈 결과 주입은 별도 도구 시험에서 실패한다. 실제 collector/보존 정책 확정과는 무관 |
| DBE-R03 | 검증 SQL의 `IF 값<>기대값`/`IF NOT 값`은 뜻밖의 SQL NULL을 거절하지 못할 수 있음. 격리 트랜잭션에서 UTF16 함수를 NULL 반환으로 교체하자 기존 비교식이 오류를 놓침 | Unicode/배열/JSON 긍정·부정 벡터를 `IS DISTINCT FROM`으로 변경. 동일 함수 변형에서 새 검증 SQL의 P0001 실패와 rollback 후 정상 함수 복원을 실제 확인. 앱 함수/DDL을 변경하지 않음 |
| DBE-R04 | 종료 명령이 실패하면 close가 결과 쓰기 전에 예외를 내어 이전 passed 파일이 남을 수 있음을 도구 실패 주입으로 확인. 부분 기동 실패와 출력이 계속 오는 deadline 경로도 보완 필요 | 시작 즉시 running을 원자 기록하고 종료 실패도 failed로 저장. postmaster 표식의 부분 기동 정리, 등록된 세션 회수, 고정 deadline, 실행 전후 입력 hash 변경 감지를 추가. 실제 정리 실패를 성공으로 숨기지 않는다. DB 실패를 실제로 발생시켰다는 뜻은 아니며 오류 주입 시험으로 구분 |

R01 구현 중 psql verbose 출력의 제약 이름 앞 공백 두 칸을 새 파서가 읽지 못한 실패도 수정했다. 실제 공백 형식의 정상 대조와 다른 제약의 거절을 별도 시험한다. 이 실패를 제품 DDL 결함으로 집계하지 않는다.

[최신 실제 DB 결과](validation/database-execution-result.json)는 PostgreSQL 17.12/UTF8/C·private socket·새 cluster에서 000→030, 전체 카탈로그/주석, 실제5경합, 파일별 실패 rollback과 새 DB 재현을 다시 실행한 결과다. 추가 DB 대조6건은 각각 별도 transaction에서 PK/CHECK/함수를 시험 목적으로 변경하고 rollback했으며 앱 DDL 파일은 그대로다. 원래 멘션/이미지 NULL 두 반례도 같은 방식으로 재확인했다. 최신 결과의 데이터 시나리오 대상은 26개다(2026-12-06 서비스6에서 안내/추적의 23개 표기 누락을 교정). 일부 테이블은 특정 거절 사례만 실행했으며 운영 성능 미검증 한계는 유지한다.

[도구 시험9건](validation/database-tool-result.json)·[시험 코드](validation/test_postgres_validation.py)는 종료 실패/부분 기동/입력 변경/다른 제약/psql 공백/0행 변경/표식 누락/대기 deadline 등을 주입한 시험이다. 이9건을 DB9건 실행 또는 실제 Supabase 장애 복구로 집계하지 않는다.

```sh
python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/test_postgres_validation.py
python3 AGENT/DESIGN/DB_API_INTEGRATION/validation/run_postgres_validation.py \
  --pg-bin /absolute/path/to/postgresql17/bin
```

이전 임시 빌드는 정리된 상태였으므로, 사전 범위 안내 후 동일 공식 source/hash를 다시 전용 임시 경로에 빌드했다. Docker/호스트 패키지/서비스 설정은 변경하지 않는다. 전용 cluster 종료·데이터 및 임시 빌드 정리, 기존 변경/제품 파일 보존은 [추가 검토 결과](validation/database-rereview-result.json)에 기록한다. 로그/실행 자료에는 합성 ID만 사용한다.

공식 기술 확인일 2026-12-06, PostgreSQL17: [비교식과 NULL](https://www.postgresql.org/docs/17/functions-comparison.html), [PL/pgSQL 조건식](https://www.postgresql.org/docs/17/plpgsql-control-structures.html). 공개 기술 정의를 실제17.12의 함수 변형/거절 결과와 대조했으며 Medium 제품 정책이나 실제 Supabase 설정으로 확대하지 않는다.

검토 후 해당 범위의 추가 DDL/상위 계약 수정은 없고 테이블73·컬럼831·HTTP115, 상세135/126·조건부9행/6사안을 유지한다. 정적/예시/추적 검사도 다시 확인한다. 서비스6 인계 범위와 실제 Supabase·Spring·공급자·기기·운영 보존/복구 잔여는 위 판정 그대로다.

**서비스6 근거 정합성 보완 — 2026-12-06:** [전체 검토](../../../TODO/DB_API_STAGE6_REVIEW.md)의 S6-R02에서 위 3개 테이블을 추적표에 연결했다. DB 결과·DDL·실행 도구·검증 SQL은 변경하지 않았다. 결과 JSON의 traceability 해시는 실행 당시 원본으로 보존하며, 이후 추적 설명 변경을 새 DB 실행 성공으로 간주하지 않는다.
