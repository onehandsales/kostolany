# 서비스7 스물여덟 번째 묶음 사진 읽기 권한

<a id="asset-access-20261213"></a>

## A. 착수와 계약 대조

2026-12-12 UTC에 착수했다. `main`은 `743850da578dfef558d2ac9be912d32065682598` (`feat: add asset confirmation and preparation status APIs`)였고 `origin/main`보다 30개 앞섰다. 스테이징·미커밋·미추적 파일은 없었다. 편집 전 대상 경로 상태를 다시 확인했다. 서비스7 직전 82/115개와 검사 689개는 이전 실행이며 절전 경합으로 실패한 첫 전체 실행과 동일 소스 재실행은 [직전 사진 확인 기록](BACKEND_ASSET_CONFIRMATION_RESULT.md#asset-confirmation-rereview-20261212)에 보존했다.

| 요구와 확인한 동작 | API와 원본 | 구현과 검증 |
| --- | --- | --- |
| REQ-SOC-001의 프로필 사진 선택과 저장 후 표시 | `AssetMetadata`와 현재 `app.profile.photo_asset_id` → DB-AST-01 | `PublicProfiles`, `ReferencedAssetAccess`, 프로필 Save와 guest 조회 및 교체·제거·발급 중 철회 |
| REQ-WRITE-003의 편집기 삽입 후 표시와 초안 복원 | 본인 AST-007 준비 FK 또는 편집 가능한 본인 초안과 DB-CNT-08 사진 참조 | `AssetReads`, `DraftQueries.containsImage`, 준비 전후와 실제 worker, 초안에서 제거하고 발행한 뒤 옛 초안 문맥 거절 |
| REQ-READ-001·REQ-SHARE-004의 본문 사진 | CNT-001·DB-SHR-01·현재 revision 및 정확한 본문 `contentVersion`과 DB-CNT-08 | `ReadingQueries`, 현재 접근과 Block, 공유 증명의 대상과 원본 부재, 옛 표현 및 옛 revision 참조 |
| REQ-MEDIA-003·NFR-005 및 CA-AC01/10의 다운로드 준비 | AST-004의 `access.kind`·UTC `expiresAt`, DB-AST-01 비공개 final 파일 또는 Unsplash 검증 URL | `StorageUploadAdapter.signRead`와 `AssetReads`, Storage 대역의 한 경로·60초·실패를 확인한다. 기기 검증 bytes와 오프라인 조건은 실제 연결 후속에 둔다. |

직접 대조한 기존 FE는 [이미지 원본](../FE/src/features/editor/imageSource.ts), [기기 원본](../FE/src/features/editor/createDeviceEditorImageSource.ts), [삽입](../FE/src/features/editor/useImageInsertion.ts), [본문 렌더러](../FE/src/features/editor/DocumentReader.tsx), [프로필 선택](../FE/src/features/profile/useProfilePhotoSelection.ts)과 편집기 이미지·프로필·본문 전환 시험이다. 편집기는 취소·원본 교체 시 늦은 준비 결과의 기기 lease를 정리한다. 프로필 선택도 이전 요청 abort와 현재 요청 비교로 늦은 결과를 폐기한다. 본문은 사진 ID별 resolve와 이미지 재시도 UI를 사용한다. 이 경로와 함께 보관 [편집기 삽입 후 07](<../medium/flows/Home/Publishing a story/screens/07_sc_bed3857c8edc4a02b07af1e095ad7fba.png>), [본문 사진 02](<../medium/flows/Home/Story detail/screens/02_sc_332d5b0923e546fcbf6a8fc613cda6a4.png>), [프로필 사진 반영 07](<../medium/flows/Profile/Editing profile information/screens/07_sc_be99c4fdcf634190a324ec9820a84f43.png>)의 PNG를 직접 열었다. 화면에서 사진이 표시된 상태를 확인했다. 문맥 UUID·권한·만료·철회 경합은 [AST-004 상세](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS/API.md#api-ast-004)와 [자산 수명](../AGENT/DESIGN/DB_API_DETAIL/CONTENT_ASSETS.md)을 따른다.

통합 OpenAPI의 AST-004 query에 옛 `revisionId`가 남아 있었다. 상세의 `expectedAssetVersion`과 story 전용 `contentVersion`·`friendLinkToken`을 반영했고 `AssetAccess`의 signed 시각 필수/external null 조합도 검증한다. 전체 OpenAPI를 역사 기준과 비교하는 `FoundationContractTest`는 해당 변경만 추가로 허용한다. CNT-001의 Friend Link는 발급 시각, 대상, 키와 digest를 사용한다. 확정 계약에는 링크 자체의 자동 만료나 회수 UI가 없으며, 현재 접근 제한·키/대상·grant 검증으로 판정한다. 취소·철회에 해당하는 독립 증거는 전용 시험에서 grant 원본 부재 및 현재 Block으로 만든다. [공유 상세](../AGENT/DESIGN/DB_API_DETAIL/LIBRARY_COMMUNITY.md)

## B. 권한과 조회 거래

`AssetAccessController`의 공통 선택 인증 정책으로 공개 프로필·글의 guest를 허용하고 잘못된 bearer는 401로 거절한다. 본인 초안·준비에는 초기화된 로그인 계정이 필요하다. draft/preparation 소유권과 부모의 실제 참조, story 접근 및 실제 현재 리비전 참조를 자산 상태·경로·버전보다 먼저 확인한다. 과거에만 포함된 사진과 무관한 사진은 404다. 현재 포함된 사진에 다른 본문 버전을 보내면 409 `CONTENT_VERSION_CHANGED`, 요청한 현재 사진이 아직 준비 중이면 409 `ASSET_NOT_READY`, ready에서 기대 버전이 다르면 409 `ASSET_VERSION_CHANGED`다. 삭제·정리 중 자산은 404다.

BE-ARCH-001·002와 BE-SEC-001·API-SEC-001에 따라 읽기 모듈이 계정·본문·초안·자산 소유 모듈의 공개 application 계약을 조율한다. 계정과 사진의 현재 상태를 읽기 전용 `REPEATABLE READ`에서 확인한다. 그 거래를 끝내고 Storage에 서명을 요청한 다음 별도 스냅샷에서 동일 권한·자산을 다시 확인한다. 참조 철회나 버전 변경이 커밋돼 있으면 늦은 응답을 폐기한다. 최종 권한 판단은 이 재조회 스냅샷 기준이다. DB가 승인한 자격과 외부 서명의 전역 원자성을 가정할 수 없으므로 DB 잠금으로 외부 호출을 감싸지 않았다. 외부 URL은 원래 공개 링크이므로 첫 읽기 스냅샷에서의 확인을 적용한다. BE-TX-001·002, BE-QUERY-001, DB-INDEX-001의 실행 증거는 아래 검증 기록에 연결한다.

## C. 읽기 서명과 캐시

로컬 사진은 제품이 기록한 final 버킷과 검증 경로를 공급자의 `/storage/v1/object/sign/…`에만 보낸다. 본문에는 `expiresIn=60`만 넣는다. 대역의 `signedURL`과 읽기 JWT의 객체 경로·용도·시간을 대조하며, 외부 응답의 URL에는 HTTP 요청을 보내지 않는다. 서명 검증은 접근을 수행하는 Storage의 책임이며 백엔드는 TLS로 연결된 프로젝트 공급자 응답을 검증한다. 앱의 만료 시각은 공급자 exp와 요청 시작 시각+60초 중 더 빠른 값을 사용한다. 실패는 503 `PROVIDER_UNAVAILABLE`과 `later`로 안내한다. 운영 응답은 HTTPS이며, 대역에서는 반환 URI 원점·경로와 요청을 대조한다. [Supabase 읽기 서명 API](https://supabase.com/docs/reference/javascript/storage-from-createsignedurl) · [공급자 서명 응답 구현](https://github.com/supabase/storage/blob/master/src/http/routes/object/getSignedURL.ts)

Unsplash는 검증된 이미지 HTTPS와 출처를 `external`, `expiresAt=null`로 반환한다. AST-004의 `private, no-store`는 guest를 포함한 API 응답에 적용한다. 받은 파일·이미 발급한 URL·외부 공개 URL은 권한 변경만으로 즉시 회수할 수 없다. Smart CDN에서는 URL 토큰 수명과 객체 캐시 수명이 별개다. 실제 비공개 버킷·서비스 키·객체/CDN/기기 캐시 설정의 교차 검증은 SB-FILE-001과 CA-E01 후속이다. [Supabase Smart CDN](https://supabase.com/docs/guides/storage/cdn/smart-cdn)

## D. 실행 기록과 다음 묶음

`BE`에서 `JAVA_HOME`에 Corretto 21.0.5 경로를 지정하고 Wrapper 8.14.3을 사용했다. Docker 28.5.1의 확인된 Unix socket은 `unix:///Users/jaegeunsong/.docker/run/docker.sock`이다. 고정 `docker.io/library/postgres:17.12-bookworm` 이미지 digest는 `sha256:1eff563f6c868b9b433566e9f3cf6e5c79fbd3b95bf70ec7277d376cdbfc50d7`이다. 전용 시험은 `KOSTOLANY_DB_TEST_APPROVED=true`, `TESTCONTAINERS_RYUK_DISABLED=true`와 명시적 로컬 socket으로 실행하고, `caffeinate -i`를 실행 프로세스에만 적용했다. 시험 DB는 `kostolany_integration_stage7`, 데이터 위치는 전용 volume의 `/var/lib/postgresql/data`다. 별도 Docker 검사에서 `127.0.0.1:55000` 매핑, PostgreSQL 17.12·UTF8, `foundation_runtime`의 `app` 사용·사진 읽기 허용, `app` 객체 생성과 `auth` schema 사용 거절을 확인했다. 초기 접속은 migration 전에 도착해 `app.asset` 부재를 반환했고 같은 전용 컨테이너에서 migration이 끝난 뒤 재확인했다.

| 실행 | UTC 및 종료 코드 | 범위와 확인 사항 |
| --- | --- | --- |
| `contract-01` | 12-12 15:00:39~15:01:16, 0 | `test --tests com.kostolany.foundation.FoundationContractTest`로 AST-004 외 계약 보존과 통합 OpenAPI 검사 통과 |
| `focused-01` | 12-12 15:04:56~15:07:58, 1 | AST-004 집중 시험과 매핑 시험을 실제 실행했다. 발행 fixture가 저장본과 다른 문서 버전을 제출하고 교체 revision이 유일 순번을 재사용했다. 만료 assertion은 공급자 JWT의 초 단위 `exp`와 밀리초 시계를 직접 비교했다. 본문 단일 시험 실행으로 본문 검사기에 필요한 성공 표본도 빠졌다. 각 fixture/시각 assertion을 수정하고 본문 재검증은 클래스 단위로 실행했다. |
| `format-01` | 12-12 15:10:09~15:10:25, 0 | 변경 Kotlin에만 `formatApply` 적용 |
| `focused-02` | 12-12 15:10:37~15:14:17, 1 | 본문·사진 두 통합 클래스에서 78개 중 77개를 통과했다. 서명 전후 회원 본문 조회가 각각 추천 관계 조합까지 실행해서 호출 예산 시험만 실패했다. 사진에 필요한 기존 Block 전용 조회를 사용했고, 본문·설명과 같은 차단 판정 함수를 호출한다. |
| `format-02`와 `focused-03` | 12-12 15:15:35~15:19:02, 모두 0 | 변경 Kotlin에 서식 적용 후 `formatCheck koreanDocCheck architectureTest integrationTest --tests …`로 사진 집중 7개·한글 KDoc 2개·아키텍처 3개를 통과했다. 서명 토큰 헤더 누락 반례를 보강하고 실제 HTTP 108개와 위반 357개를 검사했다. |
| `full-01` | 12-12 15:19:07~15:32:16, 0 | `./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`를 모두 실행했다. |
| 검사기 독립 반례 | 종료 0 | `node --check validation/draft-contract.cjs`와 독립 합성 입력 검사에서 정상 1개를 수락하고 잘못된 만료·URL·kind·기대 버전·옛 query·문맥의 6개를 각각 거절했다. |

프로필 Save로 사진을 제거하는 경합을 Storage 대역 latch와 독립 DB 연결로 실행했다. 서명 요청이 대역에 도착했을 때 `pg_stat_activity`에서 제품 runtime의 열린 거래가 0개였고, 사진 제거를 커밋한 뒤 늦은 서명 응답을 보냈다. 진행 중 요청과 이후 요청이 각각 404였으며 이후 요청에서 Storage 호출이 늘지 않았다. HTTP 타임아웃 시험에서는 대역 응답을 멈춘 상태로 제품 503을 먼저 관측했고 업무 행·자산/준비 버전·보호 시각을 별도 연결로 대조했다. 소유자와 다른 계정, 귀속이 다른 부모, 버전 충돌, 준비 중·정리 중·삭제, Unlisted 직접 읽기와 Block, 본문의 다른 표현 및 이전 revision, 기한 뒤 새 서명을 제품 경로로 검사했다.

| 읽기 문맥 | JDBC 시도·성공 | Storage | 응답 바이트 |
| --- | ---: | ---: | ---: |
| 프로필 guest | 4·4 | 1 | 884 |
| 본문 guest | 6·6 | 1 | 883 |
| 본문 회원 | 10·10 | 1 | 883 |
| 초안 본인 | 6·6 | 1 | 883 |
| 준비 본인 | 6·6 | 1 | 883 |

모두 `focused-03`의 단일 요청 실측으로, JDBC 쓰기 0회였다. 로컬 경로의 조회 횟수는 서명 전·후의 두 스냅샷을 합한 값이다. 외부 링크는 대역 호출 없이 저장 metadata를 반환했다. 같은 제품 SQL의 `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)`를 runtime 역할로 실행하기 위해 사진·준비·초안·문서 참조를 각 1,600개 추가하고 `ANALYZE`했다. 자산은 `db_ast_01_7`로 shared hit 3, 준비는 `db_ast_02_12`로 hit 3, 초안 참조는 `db_cnt_01_5`와 `db_cnt_08_ix_1`로 hit 6, revision 참조는 `db_cnt_08_ix_2`로 hit 2, 현재 Story 및 revision은 각각 `db_cnt_03_2`·`db_cnt_04_2`로 hit 4였다. 소량 프로필은 순차 스캔에서 1페이지 hit였다. 각 계획의 disk read는 0이었고 워밍된 소형 격리 환경의 수치다. [측정과 대표 SQL](../BE/src/test/kotlin/com/kostolany/assets/ImageCandidatesIntegrationTest.kt)

각 Gradle 실행 기록과 산출물은 `BE/build/reports/asset-access-stage7`의 실행별 `execution.json`, `gradle.log` 및 JUnit 결과에서 확인한다. 브라우저·기기에서 서명 URL로 실제 공급자의 Blob을 받아 캐시하는 동작은 후속 공급자 실행의 범위다.

최종 전체 실행에서 **695개**를 실제 재실행했다. 단위 75개, HTTP/PostgreSQL 통합 610개, 한글 KDoc 2개, 아키텍처 3개, migration 4개, schema comment 1개가 모두 통과했고 실패·오류·JUnit skip은 0이다. Spring에서 제품 API **83/115개**의 고유 매핑과 기존 82개 경로 회귀를 확인했다. 사진 통합 44개는 실제 HTTP 표본 427개를 사진 API 5개 계약과 대조해 위반 1,607개를 거절했다. Gradle 플러그인 구성 태스크의 `SKIPPED`, Java `NO-SOURCE`와 `testClasses UP-TO-DATE`는 JUnit 미실행을 뜻하지 않는다. 기존 한글 주석 검사 도구의 Kotlin K1 API 사용에 대한 2.3 향후 폐기 경고는 컴파일 출력에 남아 있다.

별도 재검토는 본문·설명의 기존 권한 확인, 인덱스 조회, 외부 응답 검증과 전용 자원 종료까지 대조했다. 마지막 전체 실행 도중 실행 입력 240개에 변경이 없었다. 실행 소스 목록 SHA-256은 `1203e5770a82dc54121c736e79c290c6743c7e3813c70d152068b2334945bf1f`, OpenAPI는 `e54065a9f550e811d724e260fa51d88aefeb7187a626659d44183bd00dd2f237`, 재생성한 `bootJar`는 `bf920c12f46dc99f0e52433fecabcfd9a70c7388587cbbf7c231bc7dbed4fa76`다. JAR의 제품 클래스 575개는 이번 컴파일과 바이트가 일치한다. DB-MIG-001과 DB-DOC-001에 따라 원본 DDL 000→010→020→030 및 Flyway V1~V4를 직전 검증본과 대조했고 개별 해시는 `final-audit.json`에 있다. FE/Web/보관 medium의 Git diff와 스테이징은 비어 있다.

최종 사진 시험은 DB `55006`, Spring `56829`·`56832`·`57482`, JWKS `56818`, Storage 대역 `56819`를 loopback에 열었다. 이번 집중·전체 실행에서 전용 컨테이너 23개의 생성과 종료 ID가 일치했다. 관측한 TCP 포트 69개의 리스너, 로컬 컨테이너와 볼륨은 각각 0개였다. 기존 `BE/build/supabase-stage7` 디렉터리와 인계 HEAD를 보존했다. 실제 Supabase 프로젝트 실행과 `supabaseTest`는 이 실행 범위에서 제외했다.

FE adapter의 조회와 캐시 키는 계정/guest, `assetId`, `context`, `contextId`, 본문 `contentVersion` 및 확인한 `assetVersion`을 결속한다. 만료 시 권한을 새로 조회하고 화면 이탈·계정 전환·사진 교체 뒤에는 이전 응답을 폐기한다. 로컬 다운로드는 수신 bytes의 hash를 검증한 뒤 상위 오프라인 자격을 별도로 판정한다. 외부 URL은 온라인 표시와 출처 연결에만 사용한다.

다음 AST-005·006은 본인 hold의 용도·소유권·현재 버전, 실제 참조/준비 보호 이전, 기기 편집 이력과 복구 bytes의 수명을 선행 계약으로 삼는다. 준비·참조를 읽는 AST-004 및 AST-007과 명시적 hold 변경을 연결해야 한다. 실제 Supabase/Auth/Storage·Unsplash·카탈로그·FE·기기, 운영 캐시와 정리·만료 worker는 후속이다. 조건부 9행·6사안 `CA-P03`, `MM-P01`, `MM-U01`, `NS-U01`, `NS-U02`, `NS-U03`을 유지한다. `CA-F17`과 `MM-F15`는 같은 `CA-P03`이다.

<a id="asset-access-rereview-20261213"></a>

## E. 추가 재검토와 커밋 인계

후속 구현과 실행 근거는 [AST-005·006 편집 사진 임시 보유](BACKEND_ASSET_HOLD_RESULT.md#asset-hold-20261213)에 기록한다.

2026-12-13 UTC에 `743850da578dfef558d2ac9be912d32065682598`에서 다시 확인했다. 스테이징은 비어 있었고 앞선 전체 실행의 입력 240개가 현재 파일과 일치했다. 함께 발견한 미추적 `.vscode/settings.json`은 작업 범위 밖의 변경으로 보존했다.

- API-SEC-001·API-COMPAT-001 및 DB-AST-01을 대조했다. 기존 JSON 제약은 허용 키와 크기를 검사하며 각 값의 타입이나 링크는 앱에서 확인한다. 사진 주소가 정상이더라도 저장된 `photographerUrl`이 HTTP이면 AST-004가 200을 반환하는 결함을 전용 DB에서 재현했다. `rereview-reproduce-01`의 실제 HTTP 시험은 UTC 00:20:48~00:21:48에 실행해 종료 코드 1이었다. AST-004에서 500 대신 200을 관측했고 실제 응답을 받은 OpenAPI 검사도 해당 URL을 거절했다.
- `AssetMetadata`의 공유 투영에서 출처 문자열의 타입과 Unsplash 링크의 HTTPS·원점·포트를 확인한다. AST-007도 같은 메타데이터를 사용한다. AST-001에서 사용하는 이미지 및 출처 주소 기준을 재사용하고 유효한 저장 URL의 출처 쿼리는 보존한다. AST-004는 손상된 주소·출처를 앱 내부 데이터 오류 500으로 반환한다. 사용자 응답과 공급자 호출에서 오류 원문이 제외되는지 시험한다. [Unsplash 출처 계약](https://help.unsplash.com/en/articles/2511315-guideline-attribution)
- BE-TX-001·002 및 SB-FILE-001의 발급 후 재확인을 다시 검증한다. Storage 대역에서 첫 서명 요청을 멈추고 독립 DB 연결에서 자산 버전만 변경한다. 요청이 버전을 생략한 경우에도 늦은 URL을 폐기하고 409 `ASSET_VERSION_CHANGED`를 반환해야 하며, 옛 버전 재요청에는 새 Storage 호출 없이 409가 유지된다. 새 조회에서는 변경된 버전으로만 서명을 반환한다.
- `rereview-format-01`은 변경 Kotlin 5개에 `formatApply`를 실행했고 UTC 00:23:50~00:24:25에 종료 코드 0이었다. `rereview-focused-01`은 `formatCheck koreanDocCheck architectureTest integrationTest --tests com.kostolany.assets.ImageCandidatesIntegrationTest`로 UTC 00:24:25~00:26:42에 종료 코드 0이었다. 실제 HTTP/PostgreSQL 사진 통합 45개, 한글 KDoc 2개, 아키텍처 3개가 통과했다. 사진 HTTP 표본 439개와 위반 반례 1,638개를 확인했다. 저장된 링크·타입 위반은 500 응답으로 차단됐고 정상 출처의 URL·쿼리는 유지됐다. 버전 경합과 옛 버전 재시도에서도 늦은 URL이 노출되지 않았다.
- `rereview-full-01`은 `BE`에서 UTC 00:26:42~00:33:07에 `./gradlew --no-daemon --continue --rerun-tasks formatCheck koreanDocCheck architectureTest test integrationTest migrationTest schemaCommentTest check bootJar`를 실행해 종료 코드 0이었다. **696개**를 실제 재실행했다. 단위 75개, 통합 611개, 아키텍처 3개, 한글 KDoc 2개, migration 4개, schema comment 1개가 통과했고 실패·오류·JUnit skip은 0이다. 제품 Spring 매핑은 83/115개다. 전체 실행의 사진 통합 및 OpenAPI 표본은 집중 실행과 같은 수치다.
- 실행 입력 240개는 검사 중 바뀌지 않았다. 실행 소스 목록 SHA-256은 `0c15569e8c12b8dbf30f637b787248c55470c6637bd9631ab61cf56c764b6cb1`, 재생성한 JAR은 `cae36ed026d86f9b7136f534360e12a8f57fb4234258d41160a5d74469739776`이다. 제품 클래스 575개가 컴파일 결과와 바이트 일치했다. 원본 DDL·Flyway V1~V4·OpenAPI의 해시는 초기 AST-004 전체 실행과 일치했다. FE/Web/보관 medium의 변경은 없었다.
- 최종 사진 시험의 전용 DB는 `127.0.0.1:55003`, Spring은 `55650`·`55653`·`56337`, JWKS는 `55642`, Storage 대역은 `55643`에 열렸다. PostgreSQL 17.12·UTF8과 `foundation_runtime`의 앱 읽기 권한 및 스키마 생성·관리 Auth 접근 제약을 독립 연결에서 확인했다. 이번 재현·집중·전체 실행에서 전용 DB 컨테이너 20개를 종료했고 로컬 컨테이너·볼륨과 관측 포트 56개의 리스너는 0개였다. 기존 Supabase 작업 디렉터리와 별도 편집기 설정 파일은 보존했다. 실행 산출물은 `BE/build/reports/asset-access-stage7/rereview-final-audit.json`과 각 실행 디렉터리에 기록했다.
