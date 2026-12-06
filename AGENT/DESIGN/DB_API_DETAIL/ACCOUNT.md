# 계정·프로필·온보딩·설정·인증 연결 상세 설계

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**영역3 영향 — 2026-12-04:** [공개 조회·목록·관계 상세](LIBRARY_COMMUNITY.md)와의 대조로 공개 신원/보관 표시·카탈로그 배치·관심사/Follow 포트·scope 종료 인계를 구체화했다. 영향받은 기존 검토 항목을 열어 [재검토 완료](../../../TODO/DB_API_DETAIL_CHECKLIST.md#lc-review)이다. 기존 P01·CA-P03과 파일 수명/CA-P02 계약은 유지한다.

**콘텐츠 영역 영향 검토 — 2026-12-04:** SOC-001 사진·AUTH-005 토픽의 연결을 [콘텐츠 상세](CONTENT_ASSETS.md#catalog)와 다시 대조했다. AppUser 직렬화는 비키 변경용 FOR NO KEY UPDATE로 다른 신원 FK의 KEY SHARE와 양립한다. 프로필 Save는 AppUser→profile→보호 이전 preparation→새/이전 asset ID순→receipt로 잠그고 준비 보호를 참조로 이전한다. 사진의 준비/접근/hold/정리는 AST-002~007이 소유하며 AST-007 GET 자체가 정리 명령은 아니다. 토픽 공통 UUID·활성 검증은 catalog, 최소3/Follow 부분 성공은 기존 account/community 책임이다. P01 및 T08 잔여와 기존11/12 판정은 유지하며 [검토 기록](../../../TODO/DB_API_DETAIL_CHECKLIST.md#content-assets-progress)에 영향 근거를 남긴다.

기준일: 2026-12-04 · 최초 코드 기준: `5b1cb46` · 최초 후속 대조 HEAD: `f5fafbf` · 최신 상태: Facebook 제외 후 적용 기능 작성12/12·기능 계약 대조12/12(FB-R1/R2). P01은 범위 제외로 종결했으며 실제 연동은 미검증이다. [잔여와 정정 근거](#open-items)를 따른다.

[전체 상세 설계](../DB_API_DETAIL.md) · [체크리스트·검토 이력](../../../TODO/DB_API_DETAIL_CHECKLIST.md) · [API 윤곽](../API_OUTLINE/ACCOUNT.md) · [논리 관계](../DATA_MODEL.md#account) · [공통 기준](../DB_API_FOUNDATION.md)

<a id="scope"></a>

## 1. 범위·우선순위·책임

이번 문서는 DB-ACC-01~07과 API-ACC-001~013을 상세화한다. 기존 공통 DB-SYS-01은 계정 명령에 필요한 사용 계약만 정하며 다른 영역 전체를 재설계하지 않는다. 테이블 7개를 Auth identity 7개나 API 13개와 일대일로 연결하지 않는다.

| 기능·요구 | 책임·저장 위치 | 이번 상세·다른 영역 의존 |
| --- | --- | --- |
| REQ-AUTH-001/002 가입·로그인·이메일 인증 | Supabase Auth가 신원/OTP/refresh session 소유; 기기 Auth adapter가 시도 수명 소유 | [인증 연결](#auth); AppUser/Profile 최초 생성만 ACC-002 |
| REQ-AUTH-003/004 복귀·로그아웃·복원 | 앱 화면 맥락·revision은 기기, 계정 연결은 PostgreSQL | ACC-001/002; NOT-006/007 기기 수신자 계약과 별도 확정 |
| REQ-SOC-001 프로필·사진·공개 표시 | account 원본, assets 파일 준비/접근, discovery 공개 투영 | ACC-003/004; AST-002~007, DIS-009~012, CNT-003. 다른 영역 API의 최종 DTO는 후속 |
| REQ-AUTH-005/006 온보딩 | account 진행, community Follow, catalog Topic, OS 실제 권한 | ACC-005/006; COM-001/002, DIS-004/008, NOT-006, MEM-001/002 |
| REQ-READ-002 기본 설명 수준 | 계정 원본과 현재 글의 일시 선택 분리 | ACC-007/008; CNT-002 설명 조회 |
| REQ-SET-001 표시 설정 | 계정 전체 snapshot; guest 별도 로컬 | ACC-009/010; 앱 system→OS, 본문 system→앱 최종 테마 |
| REQ-SET-002 계정·관계 설정 | 계정 정보 조회·이메일 수신·차단·로그아웃 진입 | [현재 계약](#account-settings); Facebook/P01 및 전용 API/DB는 범위 제외. ACC-001/003과 NOT/COM·AUTH-004 연결 유지 |
| REQ-SET-003/004 외부 안내·More controls | 정적 허용 목적지·화면/OS | 새 테이블/API 없음. 내부 안내→명시적 열기→복귀, OS 실패 안내 유지 |

품질 NFR-001~009는 모든 행에 적용하며 [품질 대응](#quality)에 구체화한다. 공개 작가·Publication의 동일시, 작성자 별도 가입 등 새 권한을 만들지 않는다. 멤버십 등급·회원 시작 월·Friend 시작 월은 membership의 검증 projection이며 Profile이나 AppUser의 독립 원본이 아니다.

기존 결정은 [현재 범위](../../PROJECT_SCOPE.md#reproduction-baseline-20261202), [AUTH](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md), [SOC](../FUNCTIONAL_SPEC/SOCIAL.md), [SET](../FUNCTIONAL_SPEC/SETTINGS_STATS.md), BASE-01~10을 따른다. 초기 Google 전용·뉴스 MVP·3탭·검색/작성 제외 예시보다 현재 전체 재현이 우선한다. 공급자 샘플의 `public.profiles`, Auth trigger, `ON DELETE CASCADE`, AsyncStorage 예제를 프로젝트에 그대로 적용하지 않는다. 근거와 대안은 [기술 선택](#decisions)에 기록한다.

<a id="contract-common"></a>

## 2. 공통 전송·저장 계약

업무 schema는 `app`, DB는 snake_case, JSON은 camelCase다. ID는 UUID 문자열(36자 표준 하이픈 표기, 대소문자는 수신 시 정규화)이며 파싱 가능한 의미를 넣지 않는다. UUID v4를 서버/클라이언트의 안전한 난수 생성기로 발급한다. 예시 ID·시각은 설명용이다. 이름·이메일·provider account ID는 앱 식별자가 아니다.

모든 API는 iOS·Android 공용 HTTPS, `Authorization: Bearer <Supabase access token>`을 요구한다. 아래의 JWT 검증 후 `sub`로 AppUser를 조회하며 body/query의 userId·authSubject·role 입력은 허용하지 않는다. ACC-001/002만 초기화 전 subject를 허용한다. 나머지는 미초기화면 409 `ACCOUNT_NOT_INITIALIZED`다. 본인 단건만 다루므로 다른 계정을 선택하는 query·검색·정렬·페이지 파라미터는 없다. public profile은 DIS-009의 별도 권한이다.

서명 검증은 허용 알고리즘을 고정하고 키 회전은 issuer의 JWKS 정책으로 처리한다. 프로젝트 사용자 토큰인지 확인하고 service-role 토큰·Supabase anonymous user를 앱 회원으로 초기화하지 않는다. JWT의 임의 user_metadata/요청 role은 권한 원본이 아니다. Supabase anonymous sign-in은 현재 guest 읽기와 다른 기능이며 이번 범위에 없다. 이메일 확인과 provider 허용 설정은 P02에서 실제 설정 검증 대상이다.

GET은 body 없음, 쓰기는 `application/json` 객체다. 알 수 없는 요청 필드·중복 JSON key·잘못된 enum·float version·허용하지 않은 null은 400이다. 쓰기 본문 상한 64 KiB(해제 후 UTF-8 byte), 초과는 413; 잘못된 media type은 415. 이는 작은 계정 DTO의 자원 보호 기술 선택이며 이름 등 제품 제한을 대체하지 않는다. 응답의 선택 데이터는 명시적 null/빈 배열을 쓰고, 명시된 union 외에는 필드를 생략하지 않는다. FE는 모르는 응답 필드를 무시하되 알 수 없는 상태/enum을 성공으로 해석하지 않는다.

모든 시각은 `timestamptz(3)` ↔ ISO 8601 UTC `...Z`, 서버 사건 시각이다. `created_at` 기본 `CURRENT_TIMESTAMP`, `updated_at` 초기 동일값이고 승인된 변경 시 transaction에서 함께 갱신한다. 앱 시계나 UI 시각으로 순서를 판정하지 않는다. 버전은 `bigint`/Kotlin Long, API JSON integer `0..9007199254740991`(JS 안전 정수)다. 0은 가상 미저장값, 저장행은 1부터 시작한다. 상한에서 더 쓰면 409 `VERSION_EXHAUSTED`; reset/overflow하지 않는다. 계정 revision·화면 draftVersion과 다르다.

변경 경로는 **모든 필수 잠금을 얻은 뒤** DB `clock_timestamp()`를 밀리초 정밀도로 한 번 취하고, 기존 updated_at/created_at보다 작지 않은 값을 해당 명령의 처리 시각으로 사용한다. 같은 transaction의 profile/receipt 등에는 그 시각을 공유한다. 신규 관련 행도 이 값을 명시해 생성 시각을 맞춘다. CURRENT_TIMESTAMP는 transaction 시작값이므로 잠금을 오래 기다린 뒤 수정 시각으로 재사용하지 않는다. 표의 CURRENT_TIMESTAMP는 직접 생성을 위한 기본값이며 업무 변경은 이 명시적 시각 규칙이 우선한다. 시각은 처리 시점 기록으로 실제 commit 완료의 정밀 타임스탬프가 아니며 사건 순서는 version으로 판정한다.

서버 요청 상관관계 `X-Request-Id`는 서버가 발급한 UUID다. 오류 JSON의 requestId와 일치한다. 응답에 `Cache-Control: private, no-store`를 적용한다. 앱 내부 계정별 캐시/초안은 별도 수명으로 관리하며 CDN 공용 캐시에 /me 응답을 넣지 않는다.

<a id="write-protocol"></a>

### 2.1 저장·멱등성·늦은 응답

ACC-004/006/008/010 쓰기 요청에는 `operationId: UUID`, `expectedVersion: 안전 정수`를 필수로 둔다. `operationId`는 최초 제출 때 발급하고 같은 명령의 timeout 또는 **동일 인증 세션 안의 토큰 갱신 후** 재전송에는 보존한다. 새 선택·재조회 후 새 승인 의도에는 새 ID를 쓴다. 기존 FE 숫자 commandId를 그대로 보내지 않는다.

1. 형식/인증/본인 접근을 확인하고 `(actor, command_kind, operation_id)`의 명령 근거를 검사한다. fingerprint는 정렬된 key의 canonical JSON(UTF-8)에 **명령 종류·대상 UUID·행동·정규화 입력·expectedVersion**을 포함한 SHA-256이다. 숫자는 정수 십진, 문자열은 정의된 정규화, 대명사는 선택 순서 유지, 토픽 집합은 UUID 정렬한다. access token/requestId는 제외한다. 원문은 receipt에 복사하지 않는다.
2. 완료 receipt가 있으면 같은 fingerprint에만 당시 `appliedVersion`을 재응답한다. 현재 version이 바뀌어도 명령을 다시 적용하지 않는다. 다른 fingerprint면 409 `OPERATION_CONFLICT`다. 이 확인 전에는 JSON 형식·필드 타입·정적 enum/길이·인증/소유권만 검사한다. 현재 온보딩 step에 따른 조건부 필드 필수 여부, 현재 follow/asset 유효성, version·완료 여부 등 **변할 수 있는 업무 상태 검증은 새 명령에만** 적용한다. 과거 성공 이후 unfollow·사진 교체·온보딩 완료가 발생해도 원래 성공의 replay를 실패로 바꾸지 않는다.
3. 새 명령은 AppUser와 해당 aggregate를 정해진 순서로 잠근다. **잠금 획득 후 receipt를 다시 조회**해 기다리는 동안 같은 명령이 완료되었으면 replay한다. 그 다음 기대 버전을 검사한다. 없는 singleton은 AppUser 행 잠금으로 최초 생성 경쟁을 직렬화한다. 기존 version과 다르면 409 `VERSION_CONFLICT`; 유효성 검증·원본 변경·receipt 삽입은 같은 짧은 transaction이다. version은 승인된 새 명령마다 1 증가한다. 프로필/기본 수준의 미변경 Save 생략과 온보딩 same-step의 허용 명령은 각 기능 계약을 따르며 서버에서 일률적으로 동일값 요청을 거부하지 않는다.
4. 외부 호출이 없는 쓰기는 DB rollback이면 receipt도 없다. 동시 같은 명령은 unique 충돌 후 **새 transaction에서** 기존 결과를 확인한다. 처리 중 lock 대기는 제한하며 503 `WRITE_RETRY_REQUIRED`로 같은 명령 재시도; 실패한 transaction 안에서 후속 SQL을 실행하지 않는다.
5. 정상/재전송 결과는 아래 `WriteResult<T>`다. `appliedVersion`은 그 명령의 성공 버전, `current`는 응답 시 읽은 같은 자원의 최신 스냅샷이다. `current.version >= appliedVersion`. 둘이 다르면 FE는 당시 입력이 지금도 원본이라고 표시하지 않고 최신 값을 반영하되 미제출 초안은 보존한다. 전체 과거 프로필 응답을 영구 복사하지 않아도 성공을 판정할 수 있다.

| WriteResult 필드 | 타입·필수/null | 의미 |
| --- | --- | --- |
| operationId | UUID·필수/non-null | 요청 명령의 ID |
| appliedVersion | integer·필수/non-null | 그 명령이 한 번 적용된 저장 버전, 1 이상 |
| replayed | boolean·필수/non-null | 기존 receipt에 대한 재확인인지 여부 |
| current | 해당 T·필수/non-null | 현재 동일 소유 자원의 유효 스냅샷; 당시 입력 echo와 구분 |

현재 FE store는 `응답 필드 == 제출 필드`를 검사한다. 실제 source 도입 때 WriteResult를 이해하는 명령 결과/확정값 경계로 바꿔야 한다. 다른 기기 후속 변경이 있는 정상 replay를 실패로 바꾸거나 현재값을 옛 제출값으로 되돌리지 않는다. 프로필·설명 수준은 저장 중 최신 제출 한 건을 대기시키되 앞선 결과 불명부터 같은 ID로 해소한다. 표시 설정은 최신 변경 필드 집합을 현재 snapshot과 대조하여 전체값으로 제출한다. 재조회 실패를 기본값 성공으로 간주하지 않는다.

**첫 편집부터의 기준 버전:** 프로필/기본 수준 편집창은 열 때의 확정 snapshot과 version을 함께 보관한다. Save는 그 편집 기준을 store/source에 전달하며, 저장 직전 공유 캐시에서 새 version만 가져와 붙이지 않는다. 편집 중 GET이나 다른 화면이 v2를 읽어도 v1 기반 초안의 expectedVersion은 v1이다. 충돌 후 새 Save는 최신 원본을 확인하고 보존한 변경을 재확정한 뒤에만 새 기준을 얻는다. 표시 설정도 명시적으로 바꾼 필드와 기준 snapshot을 함께 관리하며 최초 조회 전 변경만 ACC-009의 초기 patch 규칙을 적용한다. 같은 요청의 재시도에는 이 기준을 바꾸지 않는다.

**대기 명령의 기준값:** 아직 전송하지 않은 후속 편집은 작성 기준 snapshot/version·명시적으로 바꾼 필드·목표값을 보존한다. 먼저 제출한 자기 명령이 성공하고 `current.version == appliedVersion`이면 그 확인 버전을 기준으로 순차 전송할 수 있다. `current.version > appliedVersion`이거나409 충돌이면 **버전 숫자만 최신으로 교체해 오래된 전체 payload를 보내지 않는다**. 프로필·기본 수준은 대기 의도를 보존하고 최신값 확인/새 Save를 거친다. 표시 설정은 최초 편집 기준과 최신값을 필드별 비교해 충돌 없는 로컬 변경만 병합할 수 있으며, 같은 필드가 다르게 바뀌었으면 사용자 재확정이 필요하다. 전송 전까지는 대기 intent이고 최초 전송 시 operationId/payload/expectedVersion을 고정한다. 전송한 뒤에는 같은 ID의 payload/version을 바꾸지 않는다.

**요청과 인증 세션의 결속:** 최초 호출 시 `(issuer, authSub, appUserId, Auth session_id, FE revision)`을 캡처한다. bootstrap 전 appUserId만 미정이다. HTTP 전송 직전과401 refresh 전후에 현재 세션이 캡처와 같은지 확인한다. refresh는 세션별 한 번에 한 요청으로 조율하고, 동일 session_id의 token 교체만 기존 명령에 허용한다. A의 요청이401을 받은 사이 B 또는 새 A 로그인으로 바뀌면 전역 SDK의 새 bearer를 붙여 A의 payload를 재전송하지 않는다. 해당 대기 명령은 새 세션에서 자동 실행하지 않고 서버 확정값 재조회/사용자 재승인으로 넘긴다. SDK의 session_id는 클라이언트 수명 결속에 사용하며 서버 권한은 검증한 JWT로 판단한다. 이미 서버에 접수된 A의 변경을 UI 취소로 rollback했다는 보장은 하지 않는다.

응답 적용도 동일 세션·최신 요청 세대·aggregate version을 함께 확인한다. 이미 채택한 version보다 작은 `current`는 명령 성공 확인에만 쓰고 화면/store 원본에는 적용하지 않는다. 같은 저장 version(1 이상)의 원본 값은 일치해야 하며 불일치하면 계약 오류로 재조회한다. 온보딩 v0의 가상 표시 flags는 시작 전 정책을 반영하므로 최신 조회 세대를 따르며 저장행과 혼동하지 않는다. Facebook version이 보호하는 원본은 connected다. 같은 version에서도 verifiedAt·activeOperationId·이번 조회의 verification은 달라질 수 있으므로 전체 응답 동등성 검사에 넣지 않으며, 최신 요청 세대의 결과만 채택한다.

WriteResult는 성공 처리 전에 응답 operationId=전송 명령 ID, current의 DTO 형식·버전 범위, `current.version>=appliedVersion>=1`, Profile이면 userId=캡처한 소유자를 검사한다. 불일치/잘린 JSON/알 수 없는 enum은 성공을 인정하지 않되 **서버 rollback 증거로도 취급하지 않는다**. 원래 명령은 결과 불명으로 유지하고 동일 ID 확인 또는 확정값 재조회를 제공한다. 새 ID로 같은 변경을 자동 재전송하지 않는다.

명령 receipt의 최소 필요 열은 기존 DB-SYS-01의 `actor_id uuid`, `command_kind varchar(32)`, `operation_id uuid` 복합 PK, `target_id uuid`, `request_fingerprint bytea`(32byte), `applied_version bigint`, `completed_at timestamptz(3)`다. 모두 NOT NULL, 시각 외 자동 기본값 없음, actor FK는 AppUser RESTRICT/NO ACTION. target은 계정 명령에서 actor_id와 동일하다는 CHECK를 해당 command_kind에 적용한다. 종류는 `account.profile.save`, `account.onboarding.transition`, `account.reading.save`, `account.display.save`다. 반환 원본의 별도 과거 snapshot·토큰·이메일·OTP·전체 응답 JSON을 저장하지 않는다. 다른 모듈의 receipt 구조까지 여기서 고정하지 않는다.

서비스7 구현 대조(2026-12-06): 이 DB-SYS-01의 통합 DDL 물리 이름은 `app.command_receipt`다. 요청에서 부른 mutation receipt도 이 객체를 뜻하며 별도 테이블이나 migration을 만들지 않는다.

계정4종 SYS-01 receipt는 [콘텐츠 후속의 공통 보존 결정](CONTENT_ASSETS.md#retention)에 따라 AppUser 식별자 수명 동안 위 최소 열을 유지한다. 원문/응답 전문을 추가 보관하지 않으며 시간 기준 삭제로 같은 ID를 새 명령으로 만들지 않는다. 탈퇴/식별자 영구 폐기 시의 삭제는 해당 범위에서 별도 설계한다. Facebook connection_operation은 범위에서 제외되어 별도 수명 설계가 필요하지 않다.

계정 명령 receipt에도 fingerprint 길이32와 applied_version의1..JS안전정수 범위 CHECK를 적용한다. 같은 requestId는 진단만 위한 것이므로 중복 방지 key로 쓰지 않는다. 화면 Close 후 살아 있는 store/adapter는 미확정 ID를 유지한다. 프로세스 종료로 그 일시 명령이 사라졌다면 재시작 때 새 ID로 자동 재전송하지 않고 GET으로 현재값을 확인한다. 이후 사용자가 명시적으로 저장한 새 의도만 새 ID를 얻는다. Facebook 진행 명령은 DB-ACC-07/ACC-011의 activeOperationId로 다시 찾는다. 미제출 초안을 새로 영구 저장하는 기능은 추가하지 않는다.

<a id="errors"></a>

### 2.2 오류·재시도

오류 객체는 `code:string`, `message:string`, `requestId:UUID`, `fieldErrors:array`, `retry:enum`을 항상 포함한다. fieldErrors의 각 원소는 `path`(JSON Pointer, 예 `/name`), `code`, `message` 문자열이다. 배열은 없으면 `[]`, 문자열에 입력 원문·토큰·SQL을 넣지 않는다. retry는 `none | sameOperation | reload | reauthenticate | later | checkOperation` 중 하나이며 자동 실행 명령이 아니라 FE 처리 힌트다. 429/일시 장애의 `Retry-After`는 정수 초로 헤더에 전달한다.

| HTTP·code | 조건·FE 처리 | DB 효과 |
| --- | --- | --- |
| 400 VALIDATION_FAILED | 필드 표시, 초안 유지; 수정은 새 명령 | 없음 |
| 401 AUTH_REQUIRED / AUTH_INVALID | 누락/서명·iss·aud·exp 오류. 캡처한 동일 인증 세션의 refresh 최대1회 뒤 같은 명령. 계정/revision/session_id 변경 시 자동 재전송 금지; 만료 확정이면 로그인 안내 | 없음 |
| 403 ACCOUNT_UNAVAILABLE | 서버가 실제 확인한 계정 사용 불가; 임의 차단 정책/관리 API 신설 없음 | 없음 |
| 404 OPERATION_NOT_FOUND | 없는/타인 Facebook operation 동일 응답. 로컬에 승인·제출한 동일 명령이 있을 때만 같은POST로 접수 여부 확인 | 없음 |
| 409 ACCOUNT_NOT_INITIALIZED | ACC-002 완료 후 재조회 | 없음 |
| 409 INITIAL_NAME_REQUIRED | 신규 초기 이름이 없음/공급자 값 부적합. 현재 FE 로그인 error/Retry로 표시하고 앱 로그인 완료 금지. 같은 값 자동 반복 금지 | 초기 사용자/프로필 생성 없음; 기본 이름·추가 이름 화면 생성 없음 |
| 409 VERSION_CONFLICT | 확정값 재조회, 로컬 초안/변경 필드 대조; 사용자 의도 없이 덮어쓰기 금지 | 없음 |
| 409 OPERATION_CONFLICT | 같은 ID의 다른 의도; transport 버그 또는 새 명령 필요 | 없음 |
| 409 INVALID_TRANSITION / TOPICS_NOT_CONFIRMED | 진행/관계 재조회; 성공한 Follow 보존 | 진행 변경 없음 |
| 409 ASSET_NOT_ATTACHABLE | 준비 미완료·권한/목적 불일치·정리 확보; 사진 재준비 또는 기존 사진 유지 | 프로필 전체 무변경 |
| 409 CONNECTION_BUSY / CONNECTION_VERSION_CONFLICT | 진행 작업 확인 또는 최신 연결 조회; 반대 명령 중복 시작 금지 | 새 외부 실행 없음 |
| 409 VERSION_EXHAUSTED | 운영 오류 접수, 자동 재시도 금지 | 없음 |
| 413 PAYLOAD_TOO_LARGE / 415 UNSUPPORTED_MEDIA_TYPE | 허용 크기/형식으로 재작성 | 없음 |
| 429 RATE_LIMITED | 실제 Retry-After 후 제한된 재시도 | 접수 전 거절이면 없음 |
| 502 PROVIDER_RESPONSE_INVALID | 신원/형식 불일치. 성공 표시 금지, 해당 부분 재조회. ACC-011의 검증 실패는 DB 작업 탐색을 보존하는 verification 결과로 구분 | 새 검증 결과 확정 없음 |
| 503 AUTH_PROVIDER_UNAVAILABLE / WRITE_RETRY_REQUIRED | 일시 장애. GET은 재조회, 쓰기는 같은 명령으로 확인 | 쓰기는 응답 유실 가능성을 배제하지 않음 |
| 503 CONNECTION_PROVIDER_NOT_CONFIGURED | ACC-012 새 작업의 공급자 설정 누락. ACC-011의 동일 상황은 verification.unavailable로 표현하고 기존 작업 ID를 반환 | 새 작업/외부 실행 없음 |
| 500 INTERNAL_ERROR | requestId로 진단. 쓰기 실패 확정 여부 불명이면 같은 명령 확인 | rollback 또는 commit 후 전달 실패를 구분 |

오류 예시 E-VALIDATION(ACC-004/008/010/006의 해당 path에 같은 구조 적용):

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"10000000-0000-4000-8000-000000000001","fieldErrors":[{"path":"/name","code":"REQUIRED","message":"이름을 입력해 주세요."}],"retry":"none"}
```

E-AUTH(모든 GET/쓰기), E-VERSION(조건부 변경), E-NOT-FOUND(ACC-013):

```json
{"code":"AUTH_REQUIRED","message":"로그인이 필요해요.","requestId":"10000000-0000-4000-8000-000000000002","fieldErrors":[],"retry":"reauthenticate"}
```

```json
{"code":"VERSION_CONFLICT","message":"다른 변경이 있어요. 최신 내용을 확인해 주세요.","requestId":"10000000-0000-4000-8000-000000000003","fieldErrors":[],"retry":"reload"}
```

```json
{"code":"OPERATION_NOT_FOUND","message":"요청 결과를 찾을 수 없어요.","requestId":"10000000-0000-4000-8000-000000000004","fieldErrors":[],"retry":"sameOperation"}
```

기술 기본안: 클라이언트는 GET 일시 오류에 초기 1회+자동 재시도 최대 2회(1초/2초 지연과 jitter), 쓰기는 자동 새 ID 발급 없이 동일 명령 최대 1회 재전송 후 사용자의 Retry/결과 조회로 넘긴다. 서버는 deadlock/serialization 실패에만 전체 transaction 최대 2회 실행한다. 외부 부수 효과는 이 반복 안에 넣지 않는다. 잠금 대기 2초·DB statement 5초·외부 connect 3초/전체 10초는 초기 보호값이며 실제 부하·공급자 측정 후 설정으로 조정한다. 호출량은 계정 단위 읽기 120/분·변경 60/분, 연결 시작 5/분의 초기 기술 상한(재전송도 자원 사용에 포함)으로 제안한다. 인증 전 IP 제한·OTP 공급자 rate limit은 별도 P02이며 이 숫자로 메일 전송 제한을 확정하지 않는다. 도입 시 환경별 예산·분산 집계·429 예제를 검증한다.

**재시도 소유자·총예산:** 업무 HTTP adapter 한 곳이 자동 재전송을 소유한다. 위 GET 총3회/쓰기 총2회에는401 갱신 뒤 원래 요청을 다시 보내는 횟수도 포함한다. 예를 들어 쓰기401→refresh→재전송503이면 세 번째 자동 쓰기를 하지 않는다. 인증 refresh 자체는 동일 세션에서 최대1회이며 SDK refresh 조율과 공유해 이중 갱신하지 않는다. 업무 요청에 query library·HTTP interceptor·SDK의 별도 자동 재시도를 겹치지 않는다. 명시적 Retry는 같은 미확정 명령의 새 예산이며 새 operationId가 아니다. 서버 transaction 총2회는 HTTP 요청 하나 안의 상한으로, 자동 쓰기 총2회라면 DB transaction 실행은 최대4회이고 외부 호출을 이 곱셈 안에 넣지 않는다.

FE의 업무 HTTP 요청당 deadline은30초, 한 자동 재시도 묶음의 전체 deadline은60초라는 초기 기술 상한을 둔다. 대기·refresh도 전체 예산에 포함하고 남은 시간을 넘는 재시도는 사용자 Retry로 넘긴다.429/503의 Retry-After가 더 길면 그 대기 하한을 보존해 조기 수동/자동 재요청을 막고 나중에 다시 시도하게 한다. 화면을 닫으면 해당 조회/폴링은 멈추지만, 이미 제출한 쓰기와 같은 명령의 결과 확인은 살아 있는 계정 store의 수명에서 계속할 수 있다. 계정/revision/session_id 변경 때는 자동 재전송을 멈춘다. OS가 백그라운드 실행을 중단한 경우 결과 불명을 유지하고 복귀 시 원래 명령/확정값을 확인하며 완료를 가정하지 않는다. ACC-013 폴링은 매 조회에 이 GET 재시도를 중첩하지 않고 다음 poll을 그 재시도로 삼으며,401 refresh 1회·같은 조회 재전송만 단일 요청 수명 안에서 허용한다. OTP 발송·검증과 외부 연결 실행의 공급자별 총예산은 P01~03에서 별도 검증하며 일반 업무 API 재시도로 감싸지 않는다.

### 2.3 실패 요청·응답 예시의 적용

GET-001/003/005/007/009/011/013은 JSON 요청 본문이 없다. Authorization을 생략한 동일 GET 요청은401 E-AUTH, ACC-013의 존재하지 않는 UUID는404 E-NOT-FOUND다. 아래는 각 쓰기의 **완전한 실패 요청 본문**과400 응답 예시다. 업무 데이터 변경/외부 부수 효과 없이 거절하며 필요한 인증·상태 조회와 구분한다. API별 추가409/503 예시는 해당 절을 따른다. 정상 요청/응답은 각 API 절에 있다.

ACC-002: UUID가 아닌 operationId.

```json
{"operationId":"invalid","initialName":"지민"}
```

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"10000000-0000-4000-8000-000000000022","fieldErrors":[{"path":"/operationId","code":"INVALID_FORMAT","message":"올바른 요청 식별자가 필요해요."}],"retry":"none"}
```

ACC-004: 대명사 중복.

```json
{"operationId":"20000000-0000-4000-8000-000000000024","expectedVersion":2,"name":"지민","bio":"","pronouns":["she","she"],"photoAssetId":null}
```

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"10000000-0000-4000-8000-000000000024","fieldErrors":[{"path":"/pronouns","code":"DUPLICATE","message":"같은 대명사를 중복 선택할 수 없어요."}],"retry":"none"}
```

ACC-006: 현재 interests 단계에서 관심사2개로 following 전이 요청.

```json
{"operationId":"20000000-0000-4000-8000-000000000026","expectedVersion":2,"nextStep":"following","selectedTopicIds":["40000000-0000-4000-8000-000000000001","40000000-0000-4000-8000-000000000002"]}
```

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"10000000-0000-4000-8000-000000000026","fieldErrors":[{"path":"/selectedTopicIds","code":"MIN_ITEMS","message":"관심사를3개 이상 선택해 주세요."}],"retry":"none"}
```

ACC-008: 정의되지 않은 설명 수준.

```json
{"operationId":"20000000-0000-4000-8000-000000000028","expectedVersion":0,"defaultLevel":"college"}
```

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"10000000-0000-4000-8000-000000000028","fieldErrors":[{"path":"/defaultLevel","code":"INVALID_ENUM","message":"제공된 설명 수준 중 선택해 주세요."}],"retry":"none"}
```

ACC-010: 허용20간격이 아닌 배율.

```json
{"operationId":"20000000-0000-4000-8000-000000000030","expectedVersion":0,"appTheme":"dark","readerTheme":"system","fontScale":90,"fontFamily":"serif","showHighlights":false}
```

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"10000000-0000-4000-8000-000000000030","fieldErrors":[{"path":"/fontScale","code":"INVALID_STEP","message":"지원하는 글자 크기를 선택해 주세요."}],"retry":"none"}
```

ACC-012: boolean 자리에 문자열.

```json
{"operationId":"20000000-0000-4000-8000-000000000032","expectedVersion":1,"desiredConnected":"true"}
```

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"10000000-0000-4000-8000-000000000032","fieldErrors":[{"path":"/desiredConnected","code":"INVALID_TYPE","message":"연결 여부 형식을 확인해 주세요."}],"retry":"none"}
```

<a id="database"></a>

## 3. 계정 테이블 상세

아래 각 의미 셀은 후속 DDL의 한글 한 줄 COMMENT 원본이다. 실제 DDL/DB 적용은 하지 않았다. `N`은 NOT NULL, `Y`는 nullable, `—`는 자동 기본값 없음이다. 모든 FK의 ON UPDATE는 NO ACTION; UUID는 불변이다. 명시되지 않은 인덱스를 습관적으로 추가하지 않는다. 이름 unique·email unique·모든 열 deleted_at은 두지 않는다.

<a id="db-acc-01"></a>

### DB-ACC-01 `app.app_user` — 업무 사용자와 인증 신원의 연결

소유: account. REQ-AUTH-001~006, REQ-SET-002 및 모든 개인 API의 행위자. 생성 ACC-002, 조회 ACC-001 및 본인 접근 매핑. Auth users와 다른 UUID를 PK로 쓴다.

| 컬럼 | 타입·길이 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | 서버 UUID v4 | 업무 데이터가 참조하는 앱 사용자 식별자다. |
| auth_subject | uuid | N | — | 검증된 단일 Supabase 프로젝트 Auth 사용자 ID다. |
| account_kind | varchar(8) | N | `new` | new는 신규 온보딩 대상이고 existing은 검증된 기존 이관 계정이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 앱 사용자 초기화가 확정된 UTC 시각이다. |

PK(id), UNIQUE(auth_subject), CHECK account_kind IN(new,existing). auth_subject → auth.users(id) **ON DELETE RESTRICT**. Auth 소유 테이블은 PK만 참조하며 INSERT/UPDATE하지 않는다. AppUser/Profile은 bootstrap transaction에서 함께 생성해 1:1을 보장한다. DB FK만으로 Profile의 필수 존재가 보장된다고 주장하지 않으며 생성 경로·권한/통합 검사로 빈 프로필 계정을 막는다.

Auth 삭제가 연결된 업무 사용자를 연쇄 삭제하지 못하게 RESTRICT를 선택했다. 탈퇴 실행은 이번 범위 밖이므로 운영자가 Auth 계정을 지우는 행위를 지원된 탈퇴로 간주하지 않는다. 운영 삭제 정책·참조 정리·철회는 별도 승인/설계 전제다. AppUser 행은 일반 사용자 API로 삭제/재연결하지 않는다. API에는 authSubject를 반환하지 않는다. 이메일·provider list·토큰·멤버십 tier를 중복 저장하지 않는다.

인덱스는 PK와 unique auth_subject만이다. 모든 /me 조회가 auth_subject equality로 1행을 찾는다. created_at 정렬/범위 조회가 없으므로 추가 인덱스 없음. 계정 상태 수정 API를 신설하지 않으며 현재 DTO의 ready는 AppUser/Profile 무결성이 갖춰졌다는 초기화 상태다.

<a id="db-acc-02"></a>

### DB-ACC-02 `app.profile` — 최종 Save로 확정되는 공개 프로필

소유: account. REQ-SOC-001/SET-002, ACC-002/003/004; 공개 DIS-009 등에는 허용 projection만 제공한다.

| 컬럼 | 타입·길이 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 프로필 소유 AppUser 식별자이며 기본키다. |
| name | varchar(50) | N | — | NFC와 공백 정리 후 1~50 코드 포인트인 표시 이름이다. |
| bio | varchar(160) | N | `''` | NFC와 줄바꿈 정리 후 최대 160 코드 포인트인 짧은 소개다. |
| pronouns | text[] | N | 빈 배열 | 허용 사전에서 선택한 중복 없는 최대 4개 대명사의 순서 있는 목록이다. |
| photo_asset_id | uuid | Y | null | 확정 사진의 Asset ID이며 null은 사진 없음을 뜻한다. |
| public_metadata | jsonb | N | `{}` | 편집 API가 수정하지 않는 기존 공개 작가 소개 메타데이터다. |
| version | bigint | N | 1 | 프로필 최종 Save 및 허용 메타 변경의 단조 저장 버전이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 프로필이 최초 확정된 UTC 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 마지막 승인된 프로필 변경의 UTC 시각이다. |

PK/FK(user_id) → app_user(id) RESTRICT; photo_asset_id → asset(id) RESTRICT. assets 물리 상세와 합치는 통합 DDL에서 이 FK를 작성한다. 사진 제거는 SET NULL cascade가 아니라 본인 Save의 명시적 null이다. 참조 사진 삭제가 profile을 조용히 바꾸지 못한다.

CHECK: 이름 char_length 1..50, 소개 0..160, version 1..JS최댓값, updated_at>=created_at. pronouns는 1차원/빈 배열, NULL 원소 없음, 허용 집합 포함, cardinality<=4, 중복 없음이다. 사전은 `he,her,him,it,she,them,they,xe,xem,xer,ze,zem,zim`; 자유 입력/서버 검색 없음. 중복 검사는 immutable 검증 함수 또는 동등 제약으로 DDL 단계에서 구현·시험한다. 단순 배열 containment만으로 중복 금지를 주장하지 않는다.

이름은 NFC→ECMAScript `trim`과 `\s+` 공백 병합, 소개는 NFC→CRLF/CR을 LF→trim을 적용한다. 정규화 후 U+0000..001F 중 TAB/LF 이외와 DEL을 거절한다. UTF-8 PostgreSQL의 char_length와 API Unicode 코드 포인트 수를 맞춘다. Kotlin `String.length`만 사용하면 안 된다. 이름/소개를 임의로 잘라 저장하지 않는다. 한글 조합형·단일/조합 이모지·NBSP/FEFF 등 FE 공백 집합과의 대조가 후속 검사다.

public_metadata는 [PublicIdentity](../../../FE/src/features/community/types.ts)의 `handle?`, `website?`, `about?:string[]`, `verified?:boolean`, 보관 자료 전용 `reference?:object`를 허용하는 제한된 객체다. `{}`는 추가 소개 없음, 개별 key 생략은 미제공, null 불허. 입력/공개 화면에 존재하는 읽기 전용 자료를 보존하며 profile Save가 덮지 않는다. handle/website는 text, about는 순서 있는 문자열 배열이다. **전체 JSON UTF-8 직렬화 64 KiB, handle 256 코드 포인트, website 4096 코드 포인트, about 64항목·각 4096 코드 포인트**를 import 보호 상한으로 제안한다. 현 자료보다 충분한 기술 상한이며 초과 import는 거절/검토하고 자르지 않는다. website는 http/https만 허용, 서버 fetch 없음. 이름·실제 사진 asset·실제 팔로워수·회원 자격·글 ID를 이 JSON에 복제하지 않는다. 영역3에서 현재 publicDirectory의 보관 표시를 보존하기 위해 reference 객체를 구체화했다. 허용 key는 avatarBundleKey(256 ASCII·배포 manifest), followers/memberSince/friendSince(각256 codepoint), followingCount(0..JS안전정수), friend(boolean), evidenceRef(1..512 ASCII·필수)뿐이다. 그 외 key/null/잘못된 타입은 거절하며 reference 전체4KiB 이하이고 public_metadata64KiB에 포함한다. 생략한 표시 필드는 공개 DTO에서 null이다. 실제 photo_asset_id가 있으면 avatarBundleKey는 반환하지 않는다. 이 객체는 사용자 편집·가입월·Friend 자격의 원본이 아니며 검증된 import만 쓸 수 있다. 실제 seed와 공개 DTO의 수치 확정은 discovery 상세에서 재대조하고 사용자가 수정하는 새 API를 만들지 않는다.

public_metadata의 객체형·허용 key·key별 타입/길이·배열 원소·null 금지는 immutable 검증 함수의 CHECK로 강제한다. 용량 기준은 PostgreSQL `public_metadata::text`를 UTF-8로 변환한 byte 수이며 import 검증도 같은 기준을 사용한다. name/bio의 정확한 FE 공백 정규화는 application 책임, DB는 길이·빈 이름·제어문자 배제와 NFC 정규형을 보조 CHECK로 검사한다. JSON에 고립된 UTF-16 surrogate 등 유효하지 않은 Unicode가 있으면400으로 거부하고 DB 인코딩 오류까지 보내지 않는다. 실제 검증 함수/제약 문법·PG 버전 지원은 E02에서 확인한다.

인덱스: PK(user_id), `photo_asset_id WHERE photo_asset_id IS NOT NULL`(사용처 검사/정리 조회). 이름 검색 GIN/FTS는 DIS 상세의 실제 query/EXPLAIN 이후; public_metadata 무조건 GIN 없음. 공개 캐시를 쓰면 Profile version으로 무효화한다. 이름 변경은 auth revision·글 작성자 ID·목록 소유자·기존 저장 인용 snapshot을 변경하지 않는다.

<a id="db-acc-03"></a>

### DB-ACC-03 `app.onboarding_progress` — 시작·재개·완료 진행

소유: account. REQ-AUTH-005/006, ACC-001/005/006. accountKind는 app_user에서 읽고 이 표에 중복 저장하지 않는다. bootstrap은 진행행을 생성하지 않는다. 미저장 new 계정은 version0·started=false·welcome(또는 표시 정책의 interests) 가상값, 첫 ACC-006에서 행을 생성한다. existing은 eligible=false 가상값으로 읽고 새 진행을 만들지 않는다.

| 컬럼 | 타입·길이 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 진행을 소유한 신규 AppUser 식별자다. |
| step | varchar(16) | N | — | 마지막으로 확정된 welcome/interests/following/notifications/membership/complete 단계다. |
| show_welcome | boolean | N | — | 시작 시 적용한 환영 단계 표시 조건이다. |
| show_membership | boolean | N | — | 시작 시 적용한 멤버십 안내 단계 표시 조건이다. |
| notification_choice | varchar(8) | Y | null | enabled/denied/skipped 선택이며 null은 아직 선택하지 않음을 뜻한다. |
| version | bigint | N | 1 | 진행 명령이 확정될 때 증가하는 저장 버전이다. |
| started_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 첫 명시적 진행 저장이 확정된 UTC 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 최근 단계 명령이 확정된 UTC 시각이다. |
| completed_at | timestamptz(3) | Y | null | 완료 전이는 UTC 시각을 남기며 미완료이면 null이다. |

PK/FK(user_id) → app_user RESTRICT. CHECK step/choice 허용값, version 범위, `show_welcome=false => step<>welcome`, `show_membership=false => step<>membership`, `step=complete`와 completed_at NOT NULL의 동치, membership/complete는 notification_choice NOT NULL, updated_at>=started_at, completed_at 있으면 started_at<=completed_at<=updated_at. 행 존재가 started=true의 원본이므로 별도 started boolean 없음. 허용 전이는 application에서 현재행 잠금 후 검사; CHECK만으로 이전→다음 순서를 보장하지 않는다. app_user.account_kind=new 조건도 같은 transaction에서 검증한다.

기본 표시 정책은 현 FE 기본 true/true다. 기존 showWelcome/showMembership=false 분기를 지원하되 임의 실험 배정이나 구매 상태에 따른 자동 생략 정책은 추가하지 않는다. flags는 최초 시작 시 고정하고 이후 client가 수정하지 못한다. 가상값 조회와 첫 저장 사이 표시 정책이 바뀌어 요청 전이가 허용되지 않으면409 `INVALID_TRANSITION` 후 재조회한다. 첫 저장에 적용한 flags는 응답에 포함하며 클라이언트가 최신 응답으로 단계 표시를 갱신한다. 진행 완료를 위해 구매 거래/혜택을 만들지 않는다. 인덱스는 본인 PK만; 현재 전체 미완료 계정 배치 조회 요구 없음.

<a id="db-acc-04"></a>

### DB-ACC-04 `app.display_preference` — 전체 표시 설정

소유: account. REQ-SET-001, ACC-009/010. 행이 없으면 아래 기본값과 version0을 반환하며 GET에서 INSERT하지 않는다.

| 컬럼 | 타입·길이 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 표시 설정을 소유한 AppUser 식별자다. |
| app_theme | varchar(6) | N | `system` | 앱 테마를 system/light/dark 중 선택한 값이다. |
| reader_theme | varchar(6) | N | `system` | 본문 테마를 system/light/dark 중 선택한 값이다. |
| font_scale | smallint | N | 100 | 본문 글자 크기의 백분율이며 80~200에서 20 간격이다. |
| font_family | varchar(7) | N | `default` | 본문 서체를 default/serif/sans 중 선택한 값이다. |
| show_highlights | boolean | N | true | 보관 본문의 타인 강조 표시 여부이며 개인 Highlight 삭제 여부가 아니다. |
| version | bigint | N | 1 | 다섯 표시 필드 전체 snapshot의 저장 버전이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 최초 표시 설정 저장의 UTC 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 마지막 전체값 저장의 UTC 시각이다. |

PK/FK(user_id) → app_user RESTRICT. CHECK 각 enum, font_scale BETWEEN80AND200 AND mod(font_scale-80,20)=0, version 범위, 시각 순서. PK 외 인덱스 없음. OS 현재 light/dark·시스템 글자 배율은 저장하지 않는다. guest→회원의 자동 설정 이관 없음. Web의 언어/테마 저장소도 별개다. 모든 필드를 원자적으로 확정하며 알림 설정의 필드별 version과 합치지 않는다.

<a id="db-acc-05"></a>

### DB-ACC-05 `app.reading_preference` — 기본 설명 수준

소유: account. REQ-READ-002, ACC-007/008. 행 없음은 adult/version0 가상값이다.

| 컬럼 | 타입·길이 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 기본 설명 수준을 소유한 AppUser 식별자다. |
| default_level | varchar(10) | N | `adult` | elementary/middle/high/adult 중 다음 본문 진입의 기본 수준이다. |
| version | bigint | N | 1 | 기본 수준 저장에만 사용하는 단조 버전이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 최초 기본 수준 저장의 UTC 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 마지막 기본 수준 저장의 UTC 시각이다. |

PK/FK(user_id) → app_user RESTRICT; CHECK level enum, version 범위와 시각 순서. PK 외 인덱스 없음. 나이·학교·현재 글의 수준은 컬럼이 아니다. 취소는 미제출 선택만 폐기한다. 다음 글 기본값을 바꾸며 이미 사용자가 고른 현재 글 수준을 늦은 GET으로 덮지 않는다.

<a id="db-acc-06"></a>

### DB-ACC-06 `app.external_connection` — 검증한 외부 연결 상태 — 범위 제외·보관

> 2026-12-04 사용자 결정으로 폐기한 설계다. 아래 형식·경로·검증 규칙은 당시 기록이며 구현·DDL·최종 OpenAPI 대상에서 제외한다.

소유: account. REQ-SET-002, ACC-011~013. **Facebook 로그인 identity 연결의 마지막 검증 snapshot**이다. 의미는 공식 Medium 자료로 확인했으며 실제 link/unlink handoff 상세는 P01이다. 아래 boolean은 검증된 Auth identity 조회 결과이며 Auth identity 테이블의 대체 원본이 아니다.

| 컬럼 | 타입·길이 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 연결 설정을 소유한 AppUser 식별자다. |
| provider | varchar(8) | N | `facebook` | 현재 지원하는 외부 연결 공급자다. |
| connected | boolean | N | — | 마지막 공급자 확인에서 연결 여부가 확정된 값이다. |
| version | bigint | N | 1 | 확인된 연결 상태가 변경될 때 증가하는 저장 버전이다. |
| observation_token | uuid | N | 서버 UUID v4 | 같은 상태를 재확인한 경우에도 늦은 공급자 조회의 반영을 거르는 내부 세대 식별자다. |
| verified_at | timestamptz(3) | N | — | 공급자에서 마지막으로 상태를 확인한 UTC 시각이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 최초 검증 상태 저장의 UTC 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 마지막 상태 반영의 UTC 시각이다. |

PK(user_id,provider), user_id FK→app_user RESTRICT; CHECK provider=facebook, version 범위, 시각 순서. 외부 subject/접속 token을 중복 저장하지 않고 검증된 본인 Auth user의 identities에서 연결을 확인한다. 독립 Meta 게시/연락처 권한 연결 테이블을 추가하지 않는다. P01에서 handoff의 일시 검증 자료가 필요해지면 기기/서버의 소유·보존·폐기를 정하며 7개라는 수를 유지하려고 필요한 저장을 생략하지 않는다.

시각 CHECK는 created_at<=updated_at 및 verified_at<=updated_at이다. verified_at은 서버가 공급자 조회를 완료한 시각으로, 최초 검증 뒤 행을 만들면 created_at보다 앞설 수 있다. 동일 상태 재확인도 verified_at/updated_at은 함께 갱신하되 저장 version은 그대로다. 이 저장의 updated_at은 공통 시각 하한에 이번 verified_at도 포함하여 시계 보정/호스트 차이로 CHECK가 역전되지 않게 한다.

공급자 관찰 결과를 DB에 반영하는 모든 경로(ACC-011 조회·연결 worker 최종 확인)는 같은 상태라도 observation_token을 새 UUID로 교체한다. 외부 조회 전에 캡처한 token과 잠금 후 token이 같을 때만 그 관찰을 반영한다. 무행 캡처는 ‘행 없음’이며 이후 행이 생겼으면 충돌이다. timestamp(3)는 같은 밀리초 값이 반복될 수 있으므로 version+verified_at을 동시성 판정 키로 쓰지 않는다. 이 token은 API에 노출하지 않는 CAS 근거이며 provider 인증 토큰이 아니다. 값으로 검색하지 않아 인덱스/전역 unique는 필요 없고, PK 행의 잠금·대조가 경계다. 연결 명령의 결과 저장은 추가로 DB-ACC-07의 현재 lease/상태를 검사한다.

행이 없으면 `connected:null, version:0, verifiedAt:null`이라는 **미확인**을 반환한다. 빈 행을 false로 합성하지 않는다. 마지막 확인 상태와 지금의 공급자 실제 상태를 구분하고 verifiedAt을 숨기지 않는다. 조회 시 provider 확인을 요구하는 실제 정책은 [연결 절차](#connections)에 명시한다. PK 외 인덱스 없음; 전체 연결 목록 검색 기능 없음.

<a id="db-acc-07"></a>

### DB-ACC-07 `app.connection_operation` — 외부 연결 명령과 결과 — 범위 제외·보관

> 2026-12-04 사용자 결정으로 폐기한 설계다. 아래 형식·경로·검증 규칙은 당시 기록이며 구현·DDL·최종 OpenAPI 대상에서 제외한다.

소유: account. REQ-SET-002, ACC-012/013. 공통 receipt에 같은 명령을 중복 저장하지 않는다. P01에서 Auth identity link/unlink adapter의 handoff를 구체화하기 전 외부 인증 절차 필드는 조건부다.

| 컬럼 | 타입·길이 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | 명령을 제출한 AppUser 식별자다. |
| operation_id | uuid | N | — | 재전송 때 보존하는 외부 연결 명령 ID다. |
| provider | varchar(8) | N | `facebook` | 명령의 대상 공급자다. |
| desired_connected | boolean | N | — | 확인창에서 확정한 연결 또는 해제 의도다. |
| expected_version | bigint | N | — | 시작 시 읽은 연결 상태 버전이며 미확인이면 0이다. |
| request_fingerprint | bytea(논리 길이32) | N | — | 주체·공급자·의도·기대 버전을 고정하는 SHA-256이다. |
| status | varchar(16) | N | `pending` | pending/awaiting_user/reconciling/succeeded/failed/cancelled 중 처리 상태다. |
| result_connected | boolean | Y | null | 해당 명령의 확정 결과이며 성공 전에는 null이다. |
| result_version | bigint | Y | null | 성공 당시 external_connection 버전이며 성공 전에는 null이다. |
| failure_code | varchar(48) | Y | null | 확정 실패 또는 취소의 안전한 분류 코드다. |
| attempt_count | integer | N | 0 | 내부 검증/실행을 확보한 횟수이며 0 이상이다. |
| lease_token | uuid | Y | null | 현재 내부 실행자만 결과를 반영하도록 하는 확보 식별자다. |
| lease_until | timestamptz(3) | Y | null | 현재 실행 확보의 만료 시각이며 작업 취소 시각과 다르다. |
| next_check_at | timestamptz(3) | Y | null | 결과 재확인이 필요한 다음 UTC 시각이다. |
| created_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 명령이 DB에 접수된 UTC 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 작업 상태를 마지막으로 반영한 UTC 시각이다. |
| completed_at | timestamptz(3) | Y | null | 성공·확정 실패·취소로 종결된 UTC 시각이다. |

PK(user_id,operation_id), user_id FK→app_user RESTRICT; 외부 연결행이 없어도 작업 기록 가능하므로 external_connection 존재를 필수 FK로 묶지 않는다. CHECK provider=facebook, fingerprint octet_length=32, version 0..최댓값, count>=0, lease 두 필드 함께 null/비null, 시각 순서. succeeded만 result_* 둘 다 비null이며 result_connected=desired_connected; 나머지 상태는 둘 다 null. failed/cancelled만 failure_code 비null; terminal 세 상태만 completed_at 비null. 성공 버전은1 이상, no-op 검증 성공은 기존 version 사용 가능하다.

UNIQUE(user_id,provider) WHERE status IN(pending,awaiting_user,reconciling)으로 진행 명령 1개를 보장한다. `(next_check_at,created_at)` partial index는 pending/reconciling 작업의 회수 조회용이며 null은 스케줄 제외다. operation 조회는 PK를 쓴다. 원시 callback·OAuth code·provider token·전체 오류는 저장하지 않는다. 미확정 작업의 lease 만료는 외부 실패 증거가 아니므로 반대 명령의 슬롯을 풀지 않는다. [P01](#open-items)이 이 결과를 확정할 공급자 절차·최대 대기/회수 한계를 닫기 전 해당 외부 실행은 구현 기준 확정이 아니다.

접수 transaction은 pending의 next_check_at을 서버 현재 시각으로 명시하고, 회수 가능한 reconciling은 다음 재확인 시각을 기록한다. awaiting_user는 callback/검증 대기라 null 가능하다. worker가 결과를 확인하기 전에 DB 접수 성공만으로 connected를 바꾸지 않는다. 외부 후속 작업은 이 durable operation 자체가 원본이며 같은 내용의 별도 outbox를 중복 생성하지 않는다.

worker 재개를 위한 CHECK/전이 조건도 함께 적용한다. pending/reconciling은 next_check_at 필수, terminal은 next_check_at 및 lease 두 필드가 모두 null이다. active 상태의 lease 만료와 due 시각을 함께 검사한다. awaiting_user의 미복귀·callback 유실을 회수하는 timeout/확인 경로는 P01이 닫기 전 실행 준비 완료로 판정하지 않는다. 상태 전이는 [연결 절차](#connection-transitions)를 따르며 terminal 결과를 다시 pending으로 바꾸지 않는다.

<a id="auth"></a>

## 4. 인증 공급자·앱 세션 경계

REQ-AUTH-001~004 / API-ACC-001/002 / API 윤곽 N01을 함께 적용한다. 자체 비밀번호·OTP·refresh-token 테이블과 중복 로그인 API를 만들지 않는다. Auth 공급자 토큰은 Auth adapter, 앱의 업무 식별자는 account가 소유한다.

| 경로 | 책임·입력·검증 | 성공·실패·취소·재진입 계약 |
| --- | --- | --- |
| Google/Apple 가입, Google/Apple/X 로그인 | 공급자 SDK/OAuth가 로그인과 이메일 검증을 담당한다. 서버는 프로젝트 issuer/audience/signature/expiry/sub를 검증하고 sub로 AppUser를 찾는다. 앱이 보낸 providerUserId/email/name을 인증 증거로 쓰지 않는다. | 가입/로그인 선택은 현재 UI 유지. 토큰 검증→ACC-001→필요 시002→앱 세션 확정. X는 현재 로그인 메뉴에만 있다. 인증 성공만으로 저장·댓글 등 이전 행동을 재실행하지 않는다. |
| 이메일 가입 | UI name은 trim 후 비어 있지 않고 원본 최대40 UTF-16 코드 단위다. 공급자 발송 전 이 조건을 검사하며 bootstrap에서는 프로필 정규화/50 코드 포인트 제약도 적용한다. email은 trim 후 공급자 검증; 임의의 엄격한 자체 정규식·예시 계정 allowlist를 추가하지 않는다. | 가입 name은 현재 시도에만 보관한다. Terms/Privacy 열람 후 입력 복귀. 이메일 변경·뒤로가기·닫기·재전송은 시도 세대를 갱신하고 이전 코드/늦은 결과를 무효화한다. |
| 이메일 코드 | 사용자 입력은 ASCII 숫자6자리, 인증은 Supabase OTP adapter가 한다. 응답을 임의 account ID로 바꾸지 않는다. Confirm signup 및 Magiclink 템플릿의 Token 표시를 실제 설정에서 확인해야 한다. | 잘못된/만료된 코드는 입력 유지와 수정·재전송. 제한은 provider Retry-After에 따른다. 5분 fixture를 운영 TTL로 쓰지 않는다. Auth 성공 후 bootstrap 실패는 확보한 인증 세션으로002를 재시도하며 사용한 OTP를 재검증하지 않는다. |
| 이메일 로그인 | 이메일→코드의 현재 흐름. 공식 Medium의 미가입 주소 오류에 따라 Login에서 새 Auth 사용자를 자동 생성하지 않는다(U03). Supabase `signInWithOtp`의 `shouldCreateUser:false`로 대응한다. | 미가입/발송 실패는 현재 오류·입력 수정·다른 로그인/가입 진입으로 처리하며 자동 가입 전환하지 않는다. 별도 주소 존재 검색 API를 추가하지 않는다. 명시적 이메일 가입에서만 `shouldCreateUser:true`를 사용한다. Auth 사용자는 있지만 AppUser 초기화가 실패한 경우002 재시도는 신규 Auth 자동 가입과 구별한다. 실제 공급자 오류 매핑·가입 허용 설정 검증은 P02다. |
| 세션 복원 | 기기 보안 저장소의 Auth 세션→SDK 유효성/갱신→ACC-001 및 개인 데이터 재조회. 유효하지 않은 JWT를 서버가 자체 복구하지 않는다. | offline/공급자 장애와 만료·취소를 구별한다. 검증 전 개인 변경은 막는다. 앱 재시작을 새 계정으로 만들지 않고 guest/A/B 캐시를 분리한다. 기기에 Auth secret, DB에는 sub 매핑만 저장한다. |
| 로그아웃 | 현재 기기 scope=local, 확인창 확정 뒤 실행. 실패 시 기존 앱 상태 보존이라는 현재 계약을 유지한다. | provider 해제 확인 전 로컬 세션을 먼저 지우는 SDK 호출은 그대로 채택하지 않는다. 아래 adapter 순서와 불명 상태 처리가 필요하다. Cancel은 호출 없음, 성공은 revision 갱신·개인 시트/초안/캐시 분리. |

**로그아웃 기술안:** 공식 Auth REST의 `POST /auth/v1/logout?scope=local`(현재 access token 및 publishable API key)을 Auth adapter에서 먼저 실행하고 204 확인 후 로컬 세션·refresh loop·구독을 정리한다. 사용자 JWT로 호출하며 service-role 비밀을 기기에 넣지 않는다. 현재 공식 JS local signOut은 로컬을 먼저 제거하므로 이 순서와 다르다. 실제 채택 SDK 버전의 로컬 정리·중복 호출·이벤트 동작은 P03/E01에서 검증한다. default global을 사용하지 않는다. 기존 access JWT는 만료까지 유효할 수 있어 서버의 즉시 모든 토큰 폐기를 완료했다고 말하지 않는다.

응답 유실이면 외부 revoke가 이미 일어났을 수 있다. 화면 상태를 유지하는 것과 토큰이 계속 유효하다는 보장은 다르다. `logoutUnknown`에서 같은 시도 재확인/현재 인증 검증을 하며 실패를 성공으로 바꾸거나 새 refresh token을 몰래 발급해 해제를 취소하지 않는다. 이미 만료된 세션의 401은 신원 재확인 후 로컬 정리 가능; 공급자 네트워크 장애를 401로 합성하지 않는다. NOT-007 기기 해제는 인증이 유효한 동안 선행하되 그 실패/완료 후 로그아웃 실패의 재등록은 알림 영역의 generation 계약과 함께 검증한다. 결제/글/팔로우 원본은 삭제하지 않는다.

**늦은 인증 결과:** 시도 ID+인증 revision을 검사하는 candidate session을 거쳐 현재 시도만 활성화한다. SDK 자동 세션 이벤트가 닫힌 로그인이나 A의 늦은 callback을 B의 전역 세션으로 적용하지 못하게 adapter에서 격리한다. PKCE verifier는 해당 시도에 결합하고 동시에 여러 로그인 교환을 실행하지 않는다. callback의 scheme/host/path·state/PKCE·nonce(해당 provider 사용 시)·현재 시도를 검증한다. 취소 후 도착한 토큰은 앱 세션으로 승격하지 않고 안전하게 폐기한다. 외부 로그인 완료 자체를 되돌렸다고 표시하지 않는다.

**신원 연결:** Supabase가 검증한 동일 sub의 여러 identities는 한 앱 계정이다. 다른 sub를 email 일치만으로 병합하지 않는다. user_metadata는 사용자가 바꿀 수 있으므로 권한/멤버십/이관 여부의 원본이 아니다. 공급자가 준 이름은 표시 입력으로만 정규화한다. 신규 계정의 이름이 없거나 유효하지 않으면 현재 FE의 로그인 실패 경로를 유지하며 "Reader" 등 기본 이름이나 추가 입력 화면을 만들지 않는다(U02). 기존 AppUser는 현재 Profile 이름을 사용한다. 앱 Account 초기화 실패가 이미 성공한 Auth 가입을 자동 삭제하지 않는다.

<a id="transactions"></a>

## 5. 트랜잭션·이웃 영역 계약

Kotlin/Spring MVC의 account application service가 트랜잭션을 소유한다. controller는 인증/DTO/오류 변환, domain은 정규화·전이 검증, infrastructure는 SQL/Auth port 구현을 담당한다. 다른 영역 repository 직접 접근 대신 공개 port를 쓴다. JDBC 요청에 JWT RLS가 자동 적용된다고 가정하지 않는다. runtime DB 계정의 app schema 최소 권한과 명시적 owner 조건이 필요하다.

| 작업 | 함께 commit할 것 | 분리할 것·복구 |
| --- | --- | --- |
| bootstrap | auth_subject unique 아래 AppUser+Profile 한 번 생성 | Auth 검증/이메일/로그인은 transaction 밖. unique 경쟁 loser는 rollback 뒤 새 조회로 winner 계정을 반환한다. 중간 profile 누락은 정상 ready가 아닌 무결성 오류로 처리한다. |
| 프로필 Save | profile CAS·사진 사용 참조 변경·receipt | assets public port로 소유자/준비 완료/용도 검증 및 attach/release를 같은 DB transaction에 참여시킨다. 외부 Storage 업로드/삭제는 transaction 밖이며 성공한 참조가 있는 파일을 정리하지 않는다. 실패 시 기존 사진 유지, 미사용 업로드는 [파일 수명](CONTENT_ASSETS.md#assets)을 따르며 AST-007은 상태 조회만 한다. |
| 온보딩 전이 | progress CAS·receipt; 관심사 검증 시 catalog와 follow의 유효 상태 확인 | COM-002 개별 follow 저장은 먼저 별도 확정. 전이 실패로 성공한 follow를 롤백하지 않는다. 알림 OS 요청·기기 등록·MEM 구입은 transaction 밖이다. |
| 표시/읽기 저장 | 해당 singleton CAS·receipt | 기사 본문·기기 OS 값·개인 highlight·Web 설정을 갱신하지 않는다. |
| Facebook | 접수/진행 확보와 최종 검증 상태+operation 종결은 각각 짧은 transaction | 외부 인증/연결/해제를 DB 잠금 안에서 호출하지 않는다. 결과 불명은 reconciling. 워커 lease token 비교 후 결과 반영, 오래된 실행자의 결과 폐기. |

기본 격리는 READ COMMITTED+명시적 row lock/CAS다. 한 transaction의 순서는 AppUser→해당 aggregate→이웃 port의 정렬된 식별자→receipt이며 동일 aggregate 안에서는 한 순서를 유지한다. 초기 구현에서는 계정 쓰기 모두 AppUser를 먼저 잠가 단순한 일관 순서를 사용하고, 경쟁 측정 후 잠금 축소를 검토한다. 다른 영역이 account와 함께 잠그면 같은 전역 순서를 채택해야 하므로 assets/community 상세 검토 항목으로 넘긴다. unique/deadlock 후 같은 실패 transaction에서 계속 조회하지 않는다.

연결 작업의 접수·claim·결과 반영도 AppUser→ExternalConnection(존재 시)→ConnectionOperation 순서로 잠근다. worker의 due 후보 목록은 잠금 없는 읽기이며, 후보마다 위 순서로 잠금을 얻은 뒤 status/next_check_at/lease를 재검사하고 claim을 commit한다. operation을 먼저 잠근 채 AppUser를 기다리는 반대 순서를 만들지 않는다. 외부 호출은 claim commit 뒤, 결과 반영은 새 transaction에서 같은 순서와 lease_token 재검사 뒤 수행한다. 두 worker가 같은 후보를 읽어도 하나만 유효한 claim을 얻어야 한다. 이 lease는 **DB 결과 반영자**를 가를 뿐 공급자에 이미 전달된 호출을 취소/중복 방지하는 기능이 아니다. 회수 후 외부 재실행 안전성은 P01의 idempotency/조회 계약으로 따로 증명한다.

관심사→following 검증은 선택 ID가 현재 DIS-004 카탈로그에 있고 본인 활성 follow인지 같은 일관 시점에서 확인한다. catalog/follow port가 해당 행을 ID 순으로 잠그거나 동등한 snapshot 검증을 제공해야 한다. 이후 다른 기기의 unfollow는 허용되며 온보딩 완료를 자동 취소하지 않는다. 선택 배열·follow 원본·온보딩에 같은 관계를 중복 저장하지 않는다.

사진은 UUID asset 참조가 원본이며 local URI·서명 URL을 profile에 저장하지 않는다. 공개 프로필/댓글/글의 작성자 표시는 profile 원본을 account read port로 읽어 갱신되도록 한다. 이미 확정된 오프라인 package 표시값은 그 영역의 snapshot 갱신 정책으로 다룬다. 계정 이름 변경으로 auth revision·membership entitlement를 바꾸지 않는다. 프로필 편집에는 public handle·website·verified·가입일·권한 변경을 추가하지 않는다.

**보존:** 이번 범위에는 계정 삭제/복구 기능이 없다. RESTRICT는 우발적인 Auth/앱 행 삭제 방지이며 무기한 개인정보 보관 정책 승인이 아니다. 삭제 요청/법적 보존/익명화는 전체 삭제 설계와 제품 정책 검토가 필요하다. 로그아웃·프로필 사진 해제·연결 해제는 계정·글·댓글 삭제와 별개다. 모든 테이블에 deleted_at을 기계적으로 추가하지 않는다.

<a id="dto"></a>

## 6. 공통 응답 DTO와 생략/null

이 절의 필드는 **명시적으로 선택이라고 쓴 경우 외 모두 응답 필수**다. 숫자는 JSON number, UUID/시간/enum은 JSON string이다. unknown field를 요청에서 거부하고 응답 확장 필드는 클라이언트가 무시할 수 있게 한다. 쓰기 요청의 필수 필드는 생략하면400이며 null은 아래 허용 필드에만 쓴다. 배열 빈값과 null을 같게 취급하지 않는다.

| DTO | 필드·타입·의미·DB 원천 |
| --- | --- |
| Me | `state:"ready"\|"needsInitialization"`, `userId:UUID\|null`, `accountKind:"new"\|"existing"\|null`, `email:string\|null`(검증한 Auth user의 현재 표시용 이메일, 앱 DB 복제 없음), `profile:Profile\|null`. 미초기화는 userId/accountKind/profile 모두 null. ready는 모두 비null. email 없는 provider는 null; 이메일을 요구하는 추가 UI 정책은 만들지 않는다. |
| Profile | `userId:UUID`, `name:string`, `bio:string`, `pronouns:string[]`, `photoAssetId:UUID\|null`, `version:integer>=1`, `createdAt:UTC`, `updatedAt:UTC`. 사진 표시 URL은 AST-004로 별도 얻는다. 상대 URI/secret는 반환하지 않는다. |
| Onboarding | `accountKind:new\|existing`, `eligible:boolean`, `started:boolean`, `step:welcome\|interests\|following\|notifications\|membership\|complete\|null`, `showWelcome:boolean`, `showMembership:boolean`, `notificationChoice:enabled\|denied\|skipped\|null`, `version:integer>=0`, `startedAt:UTC\|null`, `updatedAt:UTC\|null`, `completedAt:UTC\|null`. eligible은 new이고 미완료. 기존 계정 무행이면 eligible=false/step=null/flags=false, 신규 무행이면 eligible=true/started=false/초기 step/flags/시각null/v0. 완료면 eligible=false. |
| Reading | `defaultLevel:elementary\|middle\|high\|adult`, `version:integer>=0`, `updatedAt:UTC\|null`. 무행 adult/v0/null. |
| Display | `appTheme:system\|light\|dark`, `readerTheme:system\|light\|dark`, `fontScale:integer80..200/20`, `fontFamily:default\|serif\|sans`, `showHighlights:boolean`, `version:integer>=0`, `updatedAt:UTC\|null`. 무행은 DB-ACC-04 가상 기본값/v0/null. |
| WriteResult&lt;T&gt; | `operationId:UUID`, `appliedVersion:integer>=1`, `replayed:boolean`, `current:T`. 과거 명령 성공과 현재 조회 snapshot을 구분한다. 오류에는 이 객체를 반환하지 않는다. |
| Connection | `provider:"facebook"`, `connected:boolean\|null`, `version:integer>=0`, `verifiedAt:UTC\|null`, `activeOperationId:UUID\|null`, `verification:{status:verified\|pending\|unavailable,code:string\|null}`. connected/verifiedAt은 마지막 검증 snapshot, verification은 이번 조회의 확인 결과이며 DB에 중복 저장하지 않는다. verified는 이번 확인 성공, pending은 진행 작업이 있어 새 검증하지 않음, unavailable은 장애/미설정/형식 실패/경쟁으로 이번 확인 불가다. code는 unavailable일 때만 AUTH_PROVIDER_UNAVAILABLE/CONNECTION_PROVIDER_NOT_CONFIGURED/PROVIDER_RESPONSE_INVALID/CONNECTION_VERSION_CONFLICT 중 하나. 무행은 connected=null/version0/verifiedAt=null이며 false로 합성하지 않는다. |
| ConnectionOperation | `operationId:UUID`, `provider:"facebook"`, `desiredConnected:boolean`, `status:pending\|awaiting_user\|reconciling\|succeeded\|failed\|cancelled`, `result:ConnectionResult\|null`, `failureCode:string\|null`, `createdAt:UTC`, `updatedAt:UTC`, `completedAt:UTC\|null`. result는 성공에만 `{connected:boolean,version:integer>=1}`; failureCode는 실패/취소에만 비null. 외부 인증 handoff 필드는 P01에서 추가 확정해야 하며 아래13개를 최종 OpenAPI라고 표시하지 않는다. |

Connection의 조합 제약: version0이면 connected/verifiedAt 모두 null, version1 이상이면 boolean/UTC 모두 비null이다. verified는 version1 이상·activeOperationId=null·code=null, pending은 activeOperationId 비null·code=null, unavailable은 activeOperationId=null·허용 오류 code 비null이다. DB를 다시 읽을 때 진행 작업이 발견되면 unavailable 대신 pending으로 반환한다. activeOperationId 유무와 마지막 확인행 유무는 독립적이므로 pending/version0도 가능하다.

email은 유효한 토큰의 sub로 Auth 현재 사용자 조회 port에서 확인하고, 현재 이메일이 필요 없는 개인 API까지 매번 Auth 네트워크를 호출하지 않는다. ACC-001의 이 조회 장애는503이며 fixture 이메일로 대체하지 않는다. 주어진 JWT의 email claim을 현재 변경된 이메일의 확정값으로 쓰지 않는다.

<a id="api-acc-001"></a>

## 7. API-ACC-001 현재 앱 계정 — GET `/v1/me`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-001) · [인증 명세](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md) · REQ-AUTH-001/003/004, REQ-SET-002, REQ-SOC-001. FE: `auth/createAuthStore.ts`, `profile/ProfileScreen.tsx`, `settings/SettingsExtrasScreen.tsx`. DB-ACC-01/02 조회; 가입 여부 검색 API가 아니다.

요청은 bearer만, body/query 없음. 본인 JWT subject만 사용. 정상200 Me, 유효한 Auth+앱 무행은200 needsInitialization(404/자동 생성 아님). 실패401 E-AUTH, Auth 조회 장애503 AUTH_PROVIDER_UNAVAILABLE, ready에 profile 무행은500 무결성 오류. GET 반복은 무변경. 화면 닫힘/계정 전환 후 늦은 응답 폐기, 재진입 재조회; 초기화 필요를 인증 실패로 취급하지 않는다.

```json
{"state":"needsInitialization","userId":null,"accountKind":null,"email":"reader@example.com","profile":null}
```

수용: 같은 sub는 같은 userId, 타인 userId query는400, 미초기화 조회 후 테이블 행이 늘지 않는다. ready 예시는 ACC-002와 동일 구조다.

<a id="api-acc-002"></a>

## 8. API-ACC-002 최초 연결 — PUT `/v1/me/bootstrap`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-002) · REQ-AUTH-001/002/004/005, [인증 명세](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md). FE: `auth/createAuthStore.ts`, `auth/createEmailAttempt.ts`, `onboarding/onboardingSource.ts`. DB-ACC-01/02 생성; 온보딩·설정 행을 미리 생성하지 않는다.

| 요청 필드 | 타입·필수·검증 |
| --- | --- |
| operationId | UUID, 필수. 같은 초기화 시도 재사용·추적용. bootstrap의 중복 방지는 auth_subject unique라는 자연키다. 다른 ID/재로그인도 기존 AppUser를 덮어쓰지 않는다. 네 개 CAS 명령의 receipt/같은 ID 다른 본문409 규칙과 구분한다. |
| initialName | string, API에서는 선택·null 금지. 이메일 가입 **화면**은 발송 전에 이름을 필수로 받고 이 필드로 전달한다. 서버가 요청의 joining/provider 표시만으로 가입 맥락을 신뢰해 조건부 필수를 판정하지 않는다. 요청 이름이 있으면 원본40 UTF-16 이하, trim 비공백 및 profile 정규화/길이/제어문자 조건을 적용한다. 요청에 없으면 인증된 Auth 응답의 표시명 후보를 profile 규칙으로 검증해 사용할 수 있다. user_metadata의 이름은 수정 가능한 표시 자료이며 공급자가 검증한 실명/권한 증거가 아니다. |

앱 무행이면 검증한 표시 이름으로 app_user(account_kind=new)+profile(v1, bio빈값, pronouns빈값, photo없음)를 atomic 생성한다. 이관 existing은 신뢰된 별도 이관 근거만 허용한다. 기존 앱 계정에는 제공된 initialName의 형식을 검증하되 저장하지 않고 현재 Me를 반환하며 Auth 이름 fallback을 요구하지 않는다. 기존 사용자는 initialName 없이 호출 가능하다. 신규이며 유효한 이름 후보가 없으면409 INITIAL_NAME_REQUIRED, retry=none이다. adapter는 이를 현재 FE의 로그인 error/Retry로 전달하고 앱 세션을 확정하지 않는다. 기본 이름·추가 이름 입력 화면은 도입하지 않는다. 같은 이름 부재로 자동 재시도하지 않으며, 사용자가 Retry하면 아직 유효한 인증 후보로 bootstrap만 다시 확인한다. 사용한 OTP를 재검증하지 않는다. 공급자 이름이 계속 없으면 같은 경로로 가입을 완료할 수 없는 현재 FE의 한계가 유지된다. 최신 Medium의 추가 입력 화면과의 차이는 U02에 별도 기록한다.

```json
{"operationId":"20000000-0000-4000-8000-000000000001","initialName":"지민"}
```

200 응답(신규/기존 모두 같은 안정된 Me 형식):

```json
{"state":"ready","userId":"30000000-0000-4000-8000-000000000001","accountKind":"new","email":"reader@example.com","profile":{"userId":"30000000-0000-4000-8000-000000000001","name":"지민","bio":"","pronouns":[],"photoAssetId":null,"version":1,"createdAt":"2026-12-04T01:00:00.000Z","updatedAt":"2026-12-04T01:00:00.000Z"}}
```

실패 요청 `{"operationId":"bad","initialName":" "}`는400 VALIDATION_FAILED, fieldErrors `/operationId`:INVALID_FORMAT, `/initialName`:REQUIRED. 공통 E-VALIDATION 형식이며 앱 행 없음. 503 WRITE_RETRY_REQUIRED면 인증을 다시 하지 않고 같은 인증 후보로 재시도. 닫기 후 이미 commit된 AppUser는 남지만 현재 시도 세대가 아니면 FE 로그인 완료 처리 금지. 수용: 동시 초기화2개가 사용자/프로필 각각1행, 기존 이름·설정 미덮어쓰기, 부분 저장 없음.

<a id="api-acc-003"></a>

## 9. API-ACC-003 프로필 편집 조회 — GET `/v1/me/profile`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-003) · REQ-SOC-001/SET-002 · [소셜 명세](../FUNCTIONAL_SPEC/SOCIAL.md#req-soc-001). FE: `profile/ProfileEditorSheet.tsx`, `profile/createProfileStore.ts`. 본인만, body/query 없음. DB-ACC-02 원본;200 Profile. 공개 작가 조회는 DIS-009다.

```json
{"userId":"30000000-0000-4000-8000-000000000001","name":"지민","bio":"책과 기록","pronouns":["she","her"],"photoAssetId":null,"version":2,"createdAt":"2026-12-04T01:00:00.000Z","updatedAt":"2026-12-04T02:00:00.000Z"}
```

401 E-AUTH,409 ACCOUNT_NOT_INITIALIZED,503 WRITE_RETRY_REQUIRED(읽기 장애는 retry=later). 실패를 빈값 성공으로 바꾸지 않는다. 취소는 로컬 초안 폐기; 재진입은 서버확정값, 같은 세션의 늦은 GET도 새 편집 초안을 덮지 않는다. 사진 URL 로딩 실패가 다른 편집값 초기화를 유발하지 않는다. 수용: GET은 version 불변, 타인의 편집 필드 미노출, 조회 실패 뒤 Save로 빈 profile 생성 불가.

<a id="api-acc-004"></a>

## 10. API-ACC-004 프로필 최종 Save — PUT `/v1/me/profile`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-004) · REQ-SOC-001/SET-002 · FE `ProfileEditorSheet.tsx`, `profileValidation.ts`, `profilePhoto.ts`, `createProfileStore.ts`. 본인 initialized; DB-ACC-02+assets 사용참조+DB-SYS-01 receipt.

필수: operationId UUID, expectedVersion 정수1이상, name string, bio string, pronouns string[] 0~4, photoAssetId UUID 또는null. **전체 snapshot**이므로 생략은 유지가 아니라400이다. null은 사진 제거만 허용. name/bio/pronouns는 DB-ACC-02와 동일 검증. 자식 대명사 Done/사진 선택/소개 수정은 화면 draft만 바꾸며 최종 Save에만 호출한다.

서비스7 정규화 대조(2026-12-06): 원문 전송 제한은 공통 64KiB JSON이고 name/bio 표시 길이는 정규화 후 50/160 코드 포인트다. OpenAPI 요청의 정규화 전 `maxLength`는 FE가 허용하는 조합형·공백 입력을 잘못 거절할 수 있어 `x-normalized-maxLength`와 설명으로 구분했다. 응답 Profile의 50/160 한도와 bootstrap 원문 40 UTF-16 한도는 유지한다. 고립 surrogate는 400이며 잘라내지 않는다.

```json
{"operationId":"20000000-0000-4000-8000-000000000004","expectedVersion":2,"name":"지민","bio":"기록을 나눕니다.","pronouns":["she","her"],"photoAssetId":null}
```

200:

```json
{"operationId":"20000000-0000-4000-8000-000000000004","appliedVersion":3,"replayed":false,"current":{"userId":"30000000-0000-4000-8000-000000000001","name":"지민","bio":"기록을 나눕니다.","pronouns":["she","her"],"photoAssetId":null,"version":3,"createdAt":"2026-12-04T01:00:00.000Z","updatedAt":"2026-12-04T03:00:00.000Z"}}
```

실패 입력 `pronouns:["she","she"]`는400 VALIDATION_FAILED(`/pronouns`,DUPLICATE); 이름빈값은 E-VALIDATION, expectedVersion=1이면409 E-VERSION. 타인/미준비 사진은409 ASSET_NOT_ATTACHABLE(존재·소유자 상세 숨김), 변경 없음. 인증/503/중복 공통 오류 적용.

실패는 draft 유지, Cancel 전 미제출 무변경, **제출 후 Close는 rollback 아님**. 저장 중 새 편집은 다른 draft generation, 늦은 응답으로 새 편집창을 닫지 않는다. 응답 유실은 같은 ID/본문 재전송; conflict는 최신조회 후 사용자가 새 Save, 자동으로 새 version을 붙여 덮어쓰지 않는다. 재진입은 확정값. 사진 참조가 성공하기 전 임시 파일 hold를 명시 해제하지 않는다. 장기 중단에 따른 서버 임대 만료와 기기 복구·불명 명령 확인은 [파일 수명 계약](CONTENT_ASSETS.md#retention)을 따른다. 이미 제출한 photoAssetId/operation payload를 복구 중 몰래 바꾸지 않는다. 프로필의 이전/선택 사진은 필요한 동안 검증 final bytes를 확보하며 정리된 local 사진 복구는 AST-002의 recoveryOfAssetId로 같은 bytes·새 asset ID를 사용한다. 성공/확정 실패 여부를 먼저 확인하고 새로운 Save에만 새 ID를 반영한다. 수용: 정상 정규화, 최대길이/emoji/제어문자, 자식Cancel/최종Save, 사진 교체 실패 보존, 중복1회증가, A→B 늦은 결과 격리.

<a id="api-acc-005"></a>

## 11. API-ACC-005 온보딩 조회 — GET `/v1/me/onboarding`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-005) · REQ-AUTH-005/006 · [명세](../FUNCTIONAL_SPEC/AUTH_ONBOARDING.md#req-auth-005). FE: `onboardingSource.ts`, `createOnboardingSession.ts`, `ProfileScreen.tsx`. 본인 initialized, body/query 없음, DB-ACC-01/03 읽기.200 Onboarding:

```json
{"accountKind":"new","eligible":true,"started":false,"step":"welcome","showWelcome":true,"showMembership":true,"notificationChoice":null,"version":0,"startedAt":null,"updatedAt":null,"completedAt":null}
```

조회는 시작 행을 생성하지 않는다. 신규미완료 중 joining 또는 started이면 자동 열림, 프로필 Continue setup은 수동 재개. 기존/완료는 새 온보딩을 만들지 않는다. 오류401/409 초기화/503이며 재시도 전 잘못된 기본 step을 저장하지 않는다. Close/back은 화면 상태만 정리, GET취소/늦은 결과가 started를 바꾸지 않는다. 수용: 위 가상값 조회 전후 DB0행; 저장 후 재진입은 실제version/step/시각; 기존 계정은 step=null.

<a id="api-acc-006"></a>

## 12. API-ACC-006 온보딩 전이 — POST `/v1/me/onboarding/transitions`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-006) · REQ-AUTH-005/006 · FE: `OnboardingScreen.tsx`, `onboardingSource.ts`, `createOnboardingSession.ts`. DB-ACC-03+receipt; 새 progress 시작도 이 API다.

| 입력 | 필수·검증·생략 의미 |
| --- | --- |
| operationId / expectedVersion | 필수 UUID / 정수0이상. 무행 첫 저장만v0. |
| nextStep | 필수 enum, 현재 허용 전이만. 첫 same-step 저장은 started 확정이다. |
| notificationChoice | enum(enabled/denied/skipped), null 금지. **notifications→membership/complete에서는 이번 요청에 반드시 포함**한다. 이미 저장한 선택이 있어도 생략을 허용하지 않는 현재 source 계약이다. 그 외 전이에서는 선택이며 생략 시 기존값 유지. 이전 단계로 돌아가도 기존 선택은 지우지 않는다. |
| selectedTopicIds | interests→following에서 필수, UUID배열·중복 없음·최소3·전부 현재 카탈로그+활성 follow. 그 외 전이에서는 생략(제공 시400). HTTP64KiB가 전송 상한이며 별도 유료/추천 수 제한을 만들지 않는다. 서버 progress에 배열을 복제 저장하지 않는다. |

| 현재 | 허용 nextStep |
| --- | --- |
| welcome | welcome, interests |
| interests | interests, following, welcome(showWelcome=true일 때) |
| following | following, interests, notifications |
| notifications | notifications, following, membership(showMembership=true), complete(showMembership=false) |
| membership | membership, notifications, complete |
| complete / 기존 계정 | 신규 명령 불가. 완료 전 성공 명령의 재전송 receipt 확인은 먼저 한다. |

showWelcome=false의 초기 step은 interests. 무행에도 가상 초기 step에서 같은 표를 적용하며 첫 정상 전이는 startedAt을 설정한다. showWelcome/showMembership/accountKind/eligible은 서버 소유·요청금지. 재조회 후 서버 표시조건 변경으로 nextStep이 무효면409 INVALID_TRANSITION, 새 값 재조회. 완료는 completedAt과version을 함께 확정하고 멤버십 권한을 부여하지 않는다.

```json
{"operationId":"20000000-0000-4000-8000-000000000006","expectedVersion":0,"nextStep":"welcome"}
```

200:

```json
{"operationId":"20000000-0000-4000-8000-000000000006","appliedVersion":1,"replayed":false,"current":{"accountKind":"new","eligible":true,"started":true,"step":"welcome","showWelcome":true,"showMembership":true,"notificationChoice":null,"version":1,"startedAt":"2026-12-04T04:00:00.000Z","updatedAt":"2026-12-04T04:00:00.000Z","completedAt":null}}
```

같은 시작 명령의 응답이 유실된 뒤 다른 기기에서 완료한 경우, 동일 요청의 replay도200이다. 당시 명령은v1에서 성공했고 현재는v6에서 완료됐으므로 welcome으로 되돌리지 않는다.

```json
{"operationId":"20000000-0000-4000-8000-000000000006","appliedVersion":1,"replayed":true,"current":{"accountKind":"new","eligible":false,"started":true,"step":"complete","showWelcome":true,"showMembership":true,"notificationChoice":"skipped","version":6,"startedAt":"2026-12-04T04:00:00.000Z","updatedAt":"2026-12-04T04:10:00.000Z","completedAt":"2026-12-04T04:10:00.000Z"}}
```

실패 요청 `nextStep:"complete"`(현재welcome)는409 INVALID_TRANSITION; interests→following에 선택2개는400 VALIDATION_FAILED(`/selectedTopicIds`,MIN_ITEMS);3개지만 미저장 follow면409 TOPICS_NOT_CONFIRMED. 오류 JSON:

```json
{"code":"TOPICS_NOT_CONFIRMED","message":"관심사 저장을 확인한 뒤 다시 시도해 주세요.","requestId":"10000000-0000-4000-8000-000000000006","fieldErrors":[],"retry":"reload"}
```

Next 전 COM-002 저장 결과 확인; 부분 실패면 성공관계 유지·실패항목 재시도 후 progress를 저장한다. 카탈로그 밖 기존 follow를 Next가 일괄 삭제하지 않는다. 추천 작가/Publication은 개별팔로우,0개도다음허용. Enable 권한거부는 denied 저장 후진행, 요청오류/미지원은현재유지하며Retry/Skip. OS상태와 notificationChoice가 달라도 기록을 조작하지 않는다. membership Explore는 별도MEM, Continue reading은미구매완료.

뒤로가기도 표의 실제 전이면 저장명령이다. 닫기는 저장취소보장 없음, 재진입GET. 응답불명 동안 반대 단계 새명령 금지, 같은ID확인. 수용: 모든표간선+금지점프·same-step시작·완료receipt·표시조건생략·알림3결과·부분follow·미구매완료·A/B 격리.

<a id="api-acc-007"></a>

## 13. API-ACC-007 기본 설명 수준 조회 — GET `/v1/me/preferences/reading`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-007) · REQ-READ-002 · [읽기 명세](../FUNCTIONAL_SPEC/READING.md#req-read-002). FE: `settings/createReadingSettingsStore.ts`, `article/useEntryExplanationPreference.ts`. 본인 initialized, body/query없음, DB-ACC-05.200 Reading:

```json
{"defaultLevel":"adult","version":0,"updatedAt":null}
```

401/409 초기화/503 공통 오류를 적용한다. guest는 로컬 adult이며 이 API를 호출하지 않는다. GET 중 본문에서 직접 고른 수준을 늦은 응답이 덮지 않는다. Close/재진입은 본문 진입의 임시 선택과 서버의 기본 설정을 구분한다. 수용 기준은 GET 무행 유지, adult 가상값, 다음 새 본문 진입에서의 기본값 적용, 나이 수집 없음이다.

<a id="api-acc-008"></a>

## 14. API-ACC-008 기본 설명 수준 Save — PUT `/v1/me/preferences/reading`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-008) · REQ-READ-002 · FE: `settings/DefaultLevelSheet.tsx`, `createReadingSettingsStore.ts`. 본인 initialized. 필수 operationId UUID/expectedVersion 정수0이상/defaultLevel enum, 모두null금지. DB-ACC-05+receipt.

```json
{"operationId":"20000000-0000-4000-8000-000000000008","expectedVersion":0,"defaultLevel":"high"}
```

200:

```json
{"operationId":"20000000-0000-4000-8000-000000000008","appliedVersion":1,"replayed":false,"current":{"defaultLevel":"high","version":1,"updatedAt":"2026-12-04T05:00:00.000Z"}}
```

실패 입력 `defaultLevel:"college"`는400 VALIDATION_FAILED(`/defaultLevel`,INVALID_ENUM), 오래된 version은409 E-VERSION이다. 저장 실패는 선택을 유지한다. Save 전 Cancel은 무변경, 제출 후 Close는 저장 계속, 저장 중 새 선택은 별도 Save다. 재진입 시 확정값을 읽고, 응답 유실은 같은 ID로 확인하며 충돌은 재조회 후 선택을 다시 확정한다. 현재 본문의 수준 변경은 이 API를 호출하지 않는다. 수용 기준은 DB/DTO의 네 enum 일치, 가상0→실제1, 중복 한 번 적용, 본문 선택 분리, 계정 전환 격리다.

<a id="api-acc-009"></a>

## 15. API-ACC-009 표시 설정 조회 — GET `/v1/me/preferences/display`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-009) · REQ-SET-001 · [설정 명세](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-001). FE: `settings/createDisplaySettingsStore.ts`, `displayTypes.ts`. 본인initialized,body/query없음,DB-ACC-04.200 Display:

```json
{"appTheme":"system","readerTheme":"system","fontScale":100,"fontFamily":"default","showHighlights":true,"version":0,"updatedAt":null}
```

401/409 초기화/503 공통 오류를 적용한다. 최초 GET 실패 시 전체 기본값으로 서버를 덮지 않는다. GET 중 변경한 필드만 draft patch에 보존하고 응답의 나머지 필드와 병합한다. appTheme=system은 OS, readerTheme=system은 앱 테마를 따르며 계산된 light/dark는 저장하지 않는다. guest·Web은 별개다. 수용 기준은 읽기 무변경, 지연 GET 중 선택 보존, 서버의 미변경 필드 보존, A/B 캐시 분리다.

<a id="api-acc-010"></a>

## 16. API-ACC-010 표시 설정 저장 — PUT `/v1/me/preferences/display`

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-010) · REQ-SET-001 · FE: `settings/createDisplaySettingsStore.ts`, `displayTypes.ts`, `SettingsExtrasScreen.tsx`. 본인initialized, DB-ACC-04+receipt. operationId/expectedVersion과 Display의5개설정필드전부필수·null금지,응답전용version/updatedAt입력금지. theme두종류각system/light/dark,scale정수80~200의20간격,서체default/serif/sans,showHighlightsboolean.

```json
{"operationId":"20000000-0000-4000-8000-000000000010","expectedVersion":0,"appTheme":"dark","readerTheme":"system","fontScale":120,"fontFamily":"serif","showHighlights":false}
```

200:

```json
{"operationId":"20000000-0000-4000-8000-000000000010","appliedVersion":1,"replayed":false,"current":{"appTheme":"dark","readerTheme":"system","fontScale":120,"fontFamily":"serif","showHighlights":false,"version":1,"updatedAt":"2026-12-04T06:00:00.000Z"}}
```

실패 입력 `fontScale:90`은400 VALIDATION_FAILED(`/fontScale`,INVALID_STEP), `showHighlights:null`은 같은 오류의 필드 코드 INVALID_TYPE이다. 오래된 version은409 E-VERSION이다. 실패는 사용자 선택을 유지하고 Retry를 제공하며 서버 성공으로 표시하지 않는다. 변경 즉시 제출하고 뒤로가기/닫기는 이미 접수된 저장을 되돌리지 않는다. 연속 변경은 pending 명령 결과를 확인한 후 최신 전체 snapshot을 새 ID/확인한 version으로 저장한다. 유실된 명령 ID를 Retry 버튼으로 바꾸지 않는다. 충돌은 서버 최신값과 로컬 변경 필드를 대조하고 충돌한 필드는 사용자가 다시 확정한다. 수용 기준은5필드 atomic 저장, 연속 조작의 최신 의도, 다른 설정 보존, 개인 하이라이트 미삭제, OS 실제값 미저장이다.

<a id="account-settings"></a>

## 현재 REQ-SET-002 계약 — Facebook 제외 후 계정·관계 설정

계정 정보는 ACC-001의 검증된 인증 정보와 ACC-003의 본인 Profile을 사용한다. 이메일/표시 이름의 원본을 합치지 않으며 이메일 변경 입력을 추가하지 않는다. 프로필 변경은 ACC-004가 소유한다. 이메일 수신 메뉴는 REQ-NOTI-002·COM-001/003, 차단 목록은 REQ-SOC-003·COM-004/006, 로그아웃은 REQ-AUTH-004의 Auth adapter로 연결한다. 단순 메뉴 이동의 전용 테이블/API는 없다.

조회 실패는 기존 오류·Retry로 처리하고 뒤로가기는 설정으로 복귀한다. 계정 변경 후 늦은 응답은 버리고 현재 계정으로 재조회한다. 저장·삭제·실패·취소 효과는 각 소유 기능의 계약을 따른다. Facebook 버튼·전용 화면·상태·전용 API는 후속 구현에서 제거한다. 검토 근거는 SettingsExtrasScreen의 account 분기(표시 이름/이메일/수신/차단), SettingsScreen, AUTH-004 및 영역3 COM-001/003/004/006이다. 이번 검토는 문서/코드 대조이며 FE 제거 테스트 실행은 아니다.

<a id="connections"></a>

## 17. Facebook 연결 — 범위 제외·이전 설계 보관

이 절과 하위 ACC-011~013·연결 상태 전이는 현재 적용하지 않는다. P01은 사용자 범위 제외로 종결했으며 실제 구현 완료라는 뜻이 아니다.

현재 FE는 mock boolean을 바꾸고 보관 Medium은 Connect 행만 수록한다. **공식 Medium 도움말의 같은 Settings→Social→Facebook 경로는 로그인 수단 연결임을 확인했다(U01,2026-12-04).** 이를 Supabase의 동일 사용자 identity linking으로 대응하는 것은 이번 기술 선택이다. API-ACC-011~013의 소유권·조회·명령 접수·결과 형식은 유지하며 실제 OAuth handoff는 P01에서 상세화해야 한다. 의미 확인을 외부 연동 완료로 표시하거나 raw boolean을 연결 성공으로 직접 저장하지 않는다.

1. ACC-011은 먼저 DB의 마지막 확인값과 activeOperationId를 같은 DB snapshot에서 읽는다. 진행 작업이 있으면 외부 확인 없이 verification=pending으로 반환하고 ACC-013 조회를 연결한다. 진행 작업이 없으면 observation_token(또는 무행)을 캡처하고 provider를 transaction 밖에서 확인한다. 성공 결과는 §5의 AppUser→ExternalConnection 잠금 순서 아래 token과 activeOperationId를 재검사한 뒤 반영한다. token/행 유무가 달라졌으면 오래된 관찰을 저장하지 않는다. 성공·실패 모두 최종 DB snapshot의 진행 작업이 있으면 pending, 그 외 관찰 충돌은 unavailable/CONNECTION_VERSION_CONFLICT로 반환한다. 공급자 장애/미설정도 unavailable과 오류 분류로 반환해 **기존 작업 ID 탐색까지 막지 않는다**. 최초 확인행은v1, 같은 상태 확인은 version 유지·observation_token 교체·verifiedAt 갱신, 상태 변경은 version+1이다. 조회가 연결/해제를 대신 실행하지 않는다. verified는 관찰 시점의 결과이지 이후 공급자 상태가 바뀌지 않는다는 보장이 아니다.
2. ACC-012는 operation ID/본문 지문 확인→version 검사→진행 중 unique 확보→202 접수다. 접수 경로도 AppUser 잠금을 얻은 뒤 동일 operation을 다시 조회해 대기 중 완료된 중복을 replay한다. 같은 ID의 기존 작업은 새 작업에 대한 공급자 설정/version/진행 슬롯 검사보다 먼저 반환한다. 이미 원하는 상태여도 새 명령은 provider 확인 후에만 succeeded다. 다른 작업 진행 중이면409 CONNECTION_BUSY, 같은 ID의 다른 본문은409 OPERATION_CONFLICT다. pending/reconciling에서는 외부 재호출 전에 현재 결과를 확인한다.
3. 현재 사용자의 linkIdentity/identities 확인/unlinkIdentity를 로그인 연결의 기술 대응으로 사용한다. 공식 Supabase의 마지막 identity 삭제 제약·manual linking 설정·다른 사용자에게 연결된 identity 오류를 반영해야 한다. 연결 중 새 앱 계정을 만들거나 본인과 타인을 자동 병합하지 않는다. 실제 SDK 호출 위치와 보호 절차는 P01에서 확정한다.
4. 별도 Meta 게시/연락처 연동은 이번 연결의 책임이 아니다. 로그인 identity를 원본으로 두고, 앱 계정 boolean은 마지막 검증 snapshot만 저장한다. Facebook Page 연결·게시·연락처 가져오기 기능을 추가하지 않는다.
5. 브라우저/SDK 대화가 필요하면 awaiting_user다. **handoff 생성·검증 callback·PKCE/nonce 보관·앱 복귀 입력은 P01에서 추가 상세가 필요**하다. 현재13개 API로 교환까지 완결되었다고 하지 않는다. ACC-012의 nextAction과 완료 입력/API를 정할 때 역대조를 다시 연다.
6. 닫기는 외부 요청 취소 증거가 아니다. provider가 취소를 확인해야 cancelled이며 네트워크 결과 불명은 reconciling이다. 워커는 lease 획득 후 외부를 확인하고 현재 lease로만 최종 결과를 반영한다. 재시도 상한에도 결과 불명이면 진행 상태와 운영 진단을 유지하며 반대 명령을 허용하지 않는다. 강제 실패/취소 복구 정책은 P01의 실제 provider 계약으로 결정한다.

<a id="connection-transitions"></a>

허용 작업 전이(같은 상태의 lease/관측 갱신 제외):

| 현재 | 허용 다음 상태 | 필요한 근거 |
| --- | --- | --- |
| pending | awaiting_user, reconciling, succeeded, failed, cancelled | handoff 준비, 전달/결과 불명, 목표 상태 검증 성공, 확정 거절, 외부 미실행/취소 확정 중 해당 근거 |
| awaiting_user | reconciling, succeeded, failed, cancelled | 검증된 callback/후속 조회/취소. 앱 창 닫힘만으로 종결 금지 |
| reconciling | succeeded, failed, cancelled | 실제 결과가 확인된 경우에만 종결. 단순 timeout/재시도 횟수 초과는 실패 증거가 아님 |
| succeeded/failed/cancelled | 없음 | 동일 작업 재전송은 같은 종결 결과 조회. 재시도 의도는 확정 결과를 본 뒤 새 작업으로 제출 |

claim/callback/회수자 모두 current status와 lease 소유권을 검사한다. terminal은 immutable이며 외부에서 나중에 다른 연결 상태가 관찰되면 external_connection의 새 상태로 기록하고 과거 operation 결과는 고치지 않는다. 결과 확인 폴링은 한 번에 한 HTTP 요청만 유지하고, 이전 요청 완료 후 지연을 시작한다. 화면/계정/operation 세대가 바뀐 응답은 폐기하며 동일 작업에서 이미 확인한 terminal을 늦은 pending으로 되돌리지 않는다. timestamp를 status 순서의 유일한 근거로 쓰지 않는다. awaiting_user timeout/보호 callback/외부 실행 재시도의 공급자별 증거는 계속 P01 조건이다.

<a id="api-acc-011"></a>

### API-ACC-011 GET `/v1/me/connections/facebook` — 범위 제외·보관

> 2026-12-04 사용자 결정으로 폐기한 설계다. 아래 형식·경로·검증 규칙은 당시 기록이며 구현·DDL·최종 OpenAPI 대상에서 제외한다.

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-011) · REQ-SET-002 · [설정 명세](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-set-002). FE: `settings/accountConnectionSource.ts`, `SettingsExtrasScreen.tsx`. 본인 initialized, body/query 없음. DB-ACC-06+07 참조.200 Connection의 verification으로 공급자 확인 성공/진행/확인 불가를 구분한다. 이번 확인 성공 예시:

```json
{"provider":"facebook","connected":false,"version":1,"verifiedAt":"2026-12-04T07:00:00.000Z","activeOperationId":null,"verification":{"status":"verified","code":null}}
```

아직 검증한 행이 없고 공급자가 응답하지 않는 예시(HTTP200이 연결 확인 성공을 의미하지 않음):

```json
{"provider":"facebook","connected":null,"version":0,"verifiedAt":null,"activeOperationId":null,"verification":{"status":"unavailable","code":"AUTH_PROVIDER_UNAVAILABLE"}}
```

앱 재시작 뒤 진행 작업을 다시 찾는 예시(공급자 호출 없이 DB에서 복구):

```json
{"provider":"facebook","connected":false,"version":1,"verifiedAt":"2026-12-04T07:00:00.000Z","activeOperationId":"20000000-0000-4000-8000-000000000012","verification":{"status":"pending","code":null}}
```

인증 실패401, 앱 초기화 필요409, DB 조회 실패503 WRITE_RETRY_REQUIRED는 공통 오류 JSON이다. DB가 읽히지만 공급자 검증만 실패하면200 Connection+verification.unavailable을 반환하고 이전 connected/version/verifiedAt을 보존한다. UI는 unavailable을 오류/Retry로, pending을 진행 결과 조회로 표현하며 Connect/Disconnect 확정 성공으로 표시하지 않는다. 새 변경은 검증 가능한 상태를 확인한 뒤 명시적으로 제출한다. A/B 전환·뒤로가기 후 늦은 응답을 폐기하고 재진입 때 현재 DB/검증 상태를 다시 조회한다. 수용 기준은 공급자 장애 중 작업 ID 복구, 실패를false로합성하지 않음, 오래된 관찰 결과의 경쟁 차단이다. P01은 미완료다.

<a id="api-acc-012"></a>

### API-ACC-012 POST `/v1/me/connections/facebook/operations` — 범위 제외·보관

> 2026-12-04 사용자 결정으로 폐기한 설계다. 아래 형식·경로·검증 규칙은 당시 기록이며 구현·DDL·최종 OpenAPI 대상에서 제외한다.

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-012) · REQ-SET-002 · FE동일. 본인initialized+확인창확정. 필수operationIdUUID,expectedVersion정수0이상,desiredConnectedboolean;null/나머지필드거부. 연결실행자료는P01후별도확정전까지받지않는다. DB-ACC-07접수·06최종검증반영.

```json
{"operationId":"20000000-0000-4000-8000-000000000012","expectedVersion":1,"desiredConnected":true}
```

202 접수 예시(외부성공아님);동일작업재전송은진행중202,종결이면200현재Operation:

```json
{"operationId":"20000000-0000-4000-8000-000000000012","provider":"facebook","desiredConnected":true,"status":"pending","result":null,"failureCode":null,"createdAt":"2026-12-04T07:01:00.000Z","updatedAt":"2026-12-04T07:01:00.000Z","completedAt":null}
```

202는Location을ACC-013해당UUID경로로설정,Retry-After:2초의초기poll권고. 입력 `desiredConnected:"true"`→400VALIDATION_FAILED(`/desiredConnected`,INVALID_TYPE). 공급자미설정의503은접수/외부호출없음. 오래된version409CONNECTION_VERSION_CONFLICT,진행중반대명령409CONNECTION_BUSY(retry=checkOperation),지문불일치409OPERATION_CONFLICT(none).

```json
{"code":"CONNECTION_BUSY","message":"이전 연결 요청의 결과를 확인하고 있어요.","requestId":"10000000-0000-4000-8000-000000000012","fieldErrors":[],"retry":"checkOperation"}
```

확인창Cancel미호출,제출후닫기·시스템뒤로는화면만종료. 유실은013조회/같은POST재전송,새ID로반대작업금지. succeeded는 해당 명령의 종료를 표시하며 **과거 result.connected를 현재 연결로 바로 덮지 않는다**. 모든 종결 결과 뒤011의 최신 연결을 확인하며 unavailable이면 과거 성공과 현재 확인 불가를 구분한다. 이미 채택한 더 높은 연결 version은 오래된 작업 결과로 되돌리지 않는다. 수용:접수중복1작업·외부성공DB반영실패복구·오래된lease폐기·마지막identity제약(선택시). 인증handoff미확정으로전체기능구현완료판정불가.

<a id="api-acc-013"></a>

### API-ACC-013 GET `/v1/me/connections/facebook/operations/{operationId}` — 범위 제외·보관

> 2026-12-04 사용자 결정으로 폐기한 설계다. 아래 형식·경로·검증 규칙은 당시 기록이며 구현·DDL·최종 OpenAPI 대상에서 제외한다.

[윤곽](../API_OUTLINE/ACCOUNT.md#api-acc-013) · REQ-SET-002 · FE동일. pathUUID필수,body/query없음;actor+operationPK로검색,타인작업도404E-NOT-FOUND.200 ConnectionOperation,진행중에도200(status로구분). HTTP200이연결성공을뜻하지않는다.

```json
{"operationId":"20000000-0000-4000-8000-000000000012","provider":"facebook","desiredConnected":true,"status":"succeeded","result":{"connected":true,"version":2},"failureCode":null,"createdAt":"2026-12-04T07:01:00.000Z","updatedAt":"2026-12-04T07:02:00.000Z","completedAt":"2026-12-04T07:02:00.000Z"}
```

확정실패도200으로작업결과를보여준다:

```json
{"operationId":"20000000-0000-4000-8000-000000000012","provider":"facebook","desiredConnected":true,"status":"failed","result":null,"failureCode":"IDENTITY_ALREADY_LINKED","createdAt":"2026-12-04T07:01:00.000Z","updatedAt":"2026-12-04T07:02:00.000Z","completedAt":"2026-12-04T07:02:00.000Z"}
```

path 형식 오류는400 VALIDATION_FAILED(`/operationId`,INVALID_FORMAT), 없음404,401/503은 공통 오류다. failureCode는 USER_CANCELLED(cancelled), IDENTITY_ALREADY_LINKED/LAST_IDENTITY/PROVIDER_REJECTED(failed) 후보이며 P01로 실제 지원 집합을 확정한다. provider 원문은 노출하지 않는다. 폴링은 활성 화면에서 요청 완료 후2초부터 최대10초 backoff로 한 번에 한 요청만 실행하며, 닫기/백그라운드에서 중단하고 복귀 시 조회한다. DB의 작업 조회는 공급자 네트워크 호출을 필요로 하지 않는다.404는 접수 유실 가능성을 포함하며, **같은 계정/승인된 원래 payload를 가지고 있는 경우만** 동일 POST로 접수 여부를 확인한다. 임의/타인 UUID나 새 payload로 작업을 만들어 복구하지 않는다. 과거 결과 확인 후011로 최신 연결을 조회하되 unavailable이면 과거 성공이 현재도 유지된다고 표시하지 않는다. 수용 기준은 타인 작업404, 실패200과전송실패 구분, 단일 폴링/terminal 역행 방지, 공급자 장애 중 복구다.

<a id="fe-adapters"></a>

### 실제 FE adapter 도입 시 함께 바뀌어야 할 계약

이는 제품 동작 축소가 아니라 mock 자료형과 서버 계약의 표현 차이다. 아래 소비자를 함께 바꾸기 전 현재 FE에 JSON만 꽂아 연결 완료라고 하지 않는다.

| 현재 FE 표현 | 이번 서버 표현 | 필요한 변환·검증 |
| --- | --- | --- |
| mock AuthUser ID/목록·name | AppUser UUID + mutable Profile | fixture allowlist 제거, sub→userId 매핑 유지, profile 이름 변경으로 Auth revision 증가 금지 |
| Profile.photo의 id/uri/width/height·lease | photoAssetId + AST 조회 | assets adapter에서 읽기 권한/표시 URL/규격 해석, 새 source에서도 기존 사진 hold/cleanup 수명 유지 |
| OnboardingRecord.userId·항상 step enum | bearer owner·eligible·기존 계정의 step=null | 현재 owner를 응답에 결합하고 비대상 union을 명시적으로 처리하도록 validOnboarding/session을 조정. null을 가짜 welcome으로 바꾸지 않음 |
| OnboardingCommand.step·서버 검증용 선택 ID 없음 | nextStep·interests→following의 selectedTopicIds | screen에서 실제 선택한 유효 토픽 ID를 source로 전달. follow 성공 뒤 동일 선택집합의 진행 검증. notifications 전진은 notificationChoice를 매번 명시 |
| 읽기/표시 source의 owner wrapper·숫자 command | 본인 DTO·UUID operationId·version | source/store가 owner/revision/session_id를 캡처하고401 refresh 전후 동일성 검사. 숫자 command와 서버 재시도 ID 구분 |
| ProfileEditorSheet의 initialProfile·DefaultLevelSheet의 initialLevel만 전달 | 편집 기준 snapshot/version과 변경값 | 편집 시작부터 기준 version을 보존해 store.save로 전달. 처음 Save에서도 공유 캐시의 최신 version만 붙이지 않음. 자기 저장의 성공 확인 후 후속 편집 기준 갱신은 §2.1을 따름 |
| 응답 필드=제출값 검사·onboarding의 record.step=제출 step 검사 | WriteResult.appliedVersion와 current | 대기 편집의 기준값/변경 필드를 보존하고 더 최신 current의 버전만 재사용하지 않음. 다른 기기가 온보딩을 더 진행한 replay도 appliedVersion으로 해당 명령 성공을 판정하고 최신 단계/완료를 반영. 이전 응답으로 새 draft/최신 원본을 덮지 않음 |
| connection boolean·모의 즉시 성공 | 마지막 검증 snapshot+verification·operation 조회 | unavailable은 오류/Retry, pending은activeOperationId 복구, verified만이번확인성공. P01 이후 callback/result 추가;200을연결성공으로단정하지않음 |

위 전환 검증은 각 수용 기준과 FE store/session 테스트를 함께 수정하는 후속 구현 작업이다. 이번에는 제품 코드를 변경하지 않았다.

<a id="non-server"></a>

## 18. 서버 API가 필요 없는 설정·외부 작업

REQ-SET-003/004는 [SettingsExtrasScreen](../../../FE/src/features/settings/SettingsExtrasScreen.tsx), [외부 목적지 경계](../API_OUTLINE/BOUNDARIES.md)의 현재 메뉴를 유지한다. Help/Terms/Privacy의 내부 안내를 연 뒤 사용자가 명시적으로 외부 링크를 열며, 허용 scheme/host/path만 전달한다. 실패·미지원은 오류 안내와 재시도, 외부 앱에서 복귀하면 원래 설정 화면이다. 계정 이메일 변경·데이터 초기화·탈퇴 기능을 새로 만들지 않는다.

More app controls의 기기 앱 설정/알림 설정/앱 아이콘은 OS adapter 또는 기존 화면 책임이다. 기기 권한·아이콘 적용 상태를 계정 테이블에 복제하지 않는다. Friend 아이콘의 권한은 MEM-002, 아이콘 실제 적용은 MEDIA/OS 상세에서 검증한다. 앱 평가의 실제 스토어 ID·서비스 정책 URL 전환은 출시 단계이며 현재 참고 주소를 실제 Kostolany 운영 주소라고 표시하지 않는다. 접속 성공·스토어 제출을 이번 문서 작성으로 확인했다고 하지 않는다.

<a id="decisions"></a>

## 19. 기존 결정과 이번 기술 선택

| ID | 분류·선택 | 이유·대안·영향 |
| --- | --- | --- |
| D01 | 기존: 모든 회원의 작성·현재 멤버십/구독/결제/혜택 재현 | REQUIREMENTS 현재 기준. 무료화/AI·새 삭제 정책으로 범위 변경하지 않는다. 계정 초기화가 결제 자격을 주지 않는다. |
| D02 | 기존: Auth 원본과 앱 UUID 분리, 이메일 병합 금지 | FOUNDATION BASE-01. Auth provider identity ID를 모든 FK로 쓰는 대안보다 업무 참조를 안정적으로 유지한다. |
| D03 | 이번: bootstrap application transaction, Auth FK RESTRICT | provider trigger 예제보다 요청 오류/재시도를 앱 계약으로 통제한다. CASCADE는 계정 삭제 정책 없이 타 영역 데이터를 지울 수 있어 배제. 나중에 승인된 삭제 절차에서 재검토한다. |
| D04 | 이번: singleton 무행 v0, 쓰기에 실제 행 생성 | 읽기 부수 효과·기본값 중복 저장을 줄인다. 모든 가입 시 7행을 만드는 대안은 연결 미확인을 false로 만드는 문제가 있다. 첫 쓰기 owner lock이 필요하다. |
| D05 | 기존+상세: 전체 profile/display snapshot, 별도 읽기 수준 | FE Save/순차 저장 기준. 서버 PATCH로 일부 필드만 쓰는 대안을 기본으로 채택하지 않는다. notification의 필드별 저장 계약과 구별한다. |
| D06 | 이번: CAS+receipt, 과거 appliedVersion와 현재 snapshot 분리 | 단순 last-write-wins는 최신값을 잃고, 과거 응답 본문 영구 저장은 개인정보 중복이다. 현재 FE의 응답=제출값 검사를 새 결과 모델에 맞게 수정해야 한다. 제품 코드 수정은 후속이다. |
| D07 | 이번: 프로필 대명사 배열, 제한된 readonly public_metadata JSONB | 순서/0~4 선택을 보존한다. 대명사별 관계 테이블은 불필요. public_metadata는 현재 공개 화면의 보조 원천만 포함하며 권한/집계를 저장하지 않는다. 검색 요구가 생기면 명시 컬럼과 인덱스를 다시 설계한다. |
| D08 | 이번: PostgreSQL READ COMMITTED+owner/aggregate lock+CAS | 외부 호출 없는 짧은 변경에서 불필요한 전역 SERIALIZABLE 비용을 피한다. 강한 격리를 대체할 구체 잠금·unique를 검증해야 하며 PG 통합 테스트 전 실행 증명은 아니다. |
| D09 | 이번: PKCE·보안 기기 저장·현재 기기 로그아웃 adapter | AsyncStorage/implicit 예제를 그대로 복제하지 않는다. SDK 버전·iOS/Android callback·토큰 폐기는 E01/P03 확인이 필요하다. |
| D10 | 이번: 64KiB 요청·안전 정수 버전·초기 timeout/rate 예산 | 작은 DTO의 자원 상한과 JS 정확성을 보장하려는 기술 시작값이다. 성능 SLO·운영 처리량 달성 주장과 다르다. 실제 측정 후 수치 변경 시 호환·재시도 계약을 재검토한다. |
| D11 | 분류 정정: U01/U03 공식 근거 보충, U02 현재 FE 실패 동작 유지 | 사용자에게 제품을 다시 고르게 하는 대안은 PROJECT_SCOPE의 재현 기준과 충돌한다. Facebook 로그인 연결·이메일 Login 자동 가입 금지를 공식 자료로 보충하고 이름 부재는 현 FE 오류로 처리한다. 최신 Medium 이름 추가 입력과 현 FE의 차이는 공개하며 새 UI를 임의 도입하지 않는다. 공급자 세부 실행은 P01~03으로 분리한다. |
| D12 | 추가 검토 선택: 연결 snapshot 조회와 provider 확인 결과 분리 | provider 장애마다 전체GET을503으로 만들면 재시작 후 activeOperationId를 찾지 못한다.200의 verification으로 실패를 명시하고 DB 작업 탐색을 유지한다. 별도 작업 목록 API 추가 대안보다 기존13후보의 책임 안에서 복구 가능하다. UI/source 응답 해석을 함께 수정해야 한다. |
| D13 | 추가 검토 선택: 인증 세션별 재시도·대기 편집 기준값 보존 | 전역 최신 bearer 재사용이나 version 숫자만 바꾸는 재전송은 다른 계정/기기의 변경을 침범할 수 있다. 토큰 refresh 수명 결속·원래 edit base 대조를 사용한다. 화면 결과 무시만으로 요청 자체의 오발송을 막는 대안은 충분하지 않다. |
| D14 | 반복 검토 선택: 첫 편집 기준 고정·HTTP 재시도 단일 예산 | 캐시의 최신 version을 Save 때 주입하면 최초 저장도 타기기 변경을 덮는다. 편집창부터 기준을 전달한다. HTTP/인증 갱신 재시도의 별도 중첩 대신 GET3/쓰기2의 기존 상한에 함께 포함하고30/60초 deadline을 초기값으로 제안한다. 실제 부하와 SDK 조합 확인은 E01/02 후속이다. |
| D15 | 반복 검토 선택: 관찰 token과 연결 version 분리 | 같은 connected 재확인도 늦은 조회를 무효화해야 하지만 millisecond 시각은 고유 세대가 아니다. 내부 UUID를 교체하고 비교한다. 연결 version을 조회마다 증가시키는 대안은 사용자의 expectedVersion 충돌을 불필요하게 늘린다. token은 API/제품 상태를 추가하지 않으며 DB-ACC-06의 보조 컬럼이다. |

<a id="evidence"></a>

## 20. 확인 근거와 공급자 출처

코드 근거는 기준 HEAD의 본문/테스트 내용을 읽은 결과다. 이 작업에서 FE 테스트를 실행하거나 emulator/Supabase를 연결하지 않았다. Medium ANALYSIS는 보관 캡처 관찰과 미확인을 구분한다. 픽셀·폰트 전수 비교나 모든 이미지 재검사를 수행하지 않았다.

추가 원본 이미지 확인(2026-12-04, 보관 Medium iOS 자료): F52 단계04 `sc_1d3dc01005c343c18427fe2c199e4075`의 이메일 로그인 입력, F53 단계07 `sc_3795c955a89d404c85112e637857e74a`의 환영/Continue, F56 단계06 `sc_20bfc41de9f845119aea54bb5971a01e`의 최종Save·50/4/160 표시, F58 단계02 `sc_ddd51660cb8346a1b200ed970a2d5c45`의 계정/멤버십/표시설정 메뉴를 직접 보았다. 이는 네 이미지의 행동 대조이며 새 앱 실행·전수 시각검사·공급자 성공 증거가 아니다. F53의 업데이트 환영 문구를 신규 전용 정책의 근거로 쓰지 않고, 신규 전용은 현재 FE/기능 명세의 채택 결정으로 구분했다.

| 근거 | 읽고 대조한 내용 |
| --- | --- |
| [createAuthStore](../../../FE/src/features/auth/createAuthStore.ts), [테스트](../../../FE/src/features/auth/createAuthStore.test.ts), [createEmailAttempt](../../../FE/src/features/auth/createEmailAttempt.ts), [email 테스트](../../../FE/src/features/auth/emailAuth.test.ts), [AuthDialogs](../../../FE/src/features/auth/AuthDialogs.tsx) | 시도 세대·로그아웃 실패 보존·기존 행동 자동 재실행 없음·코드/재전송·fixture 구별 |
| [ProfileEditorSheet](../../../FE/src/features/profile/ProfileEditorSheet.tsx), [검증](../../../FE/src/features/profile/profileValidation.ts), [store](../../../FE/src/features/profile/createProfileStore.ts), [store 테스트](../../../FE/src/features/profile/createProfileStore.test.ts), [사진 수명](../../../FE/src/features/profile/profilePhoto.ts), [ProfileScreen](../../../FE/src/features/profile/ProfileScreen.tsx) | 자식 Done과 최종 Save·정규화/제어문자·새 편집 중 이전 응답·사진 lease·가입 월 fixture |
| [onboardingSource](../../../FE/src/features/onboarding/onboardingSource.ts), [screen](../../../FE/src/features/onboarding/OnboardingScreen.tsx), [session](../../../FE/src/features/onboarding/createOnboardingSession.ts), [테스트](../../../FE/src/features/onboarding/onboarding.test.ts) | 허용 전이·same-step 최초 저장·관심사 개별 확정·알림 거부/실패·미구매 완료 |
| [displayTypes](../../../FE/src/features/settings/displayTypes.ts), [display store](../../../FE/src/features/settings/createDisplaySettingsStore.ts), [테스트](../../../FE/src/features/settings/createDisplaySettingsStore.test.ts), [기본 수준 시트](../../../FE/src/features/settings/DefaultLevelSheet.tsx), [reading store](../../../FE/src/features/settings/createReadingSettingsStore.ts), [connection source](../../../FE/src/features/settings/accountConnectionSource.ts), [connection 테스트](../../../FE/src/features/settings/accountConnectionSource.test.ts), [설정 화면](../../../FE/src/features/settings/SettingsExtrasScreen.tsx) | 최초 조회 중 patch·전체 저장·4개 수준·제출 뒤 Close·연결 확인/취소·모의 외부 성공·OS/내부 화면 경계 |
| F52 [Logging in](<../../../medium/flows/Logging in/ANALYSIS.md>), F53 [Onboarding](../../../medium/flows/Onboarding/ANALYSIS.md), F54 [Subscribing](<../../../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>) | 가입/로그인 제공자·6자리 코드·관심사·추천·멤버십 안내; 실제 OAuth/TTL/결제 보장은 미수록 |
| F55~58 [Medium 흐름 색인](../../../medium/README.md), [기존 추적표](../FUNCTIONAL_SPEC/TRACEABILITY.md) | 내 프로필·대명사·편집·설정 분석의 입력/저장 경계; Facebook 실제 연결 분기 미수록 |
| F24 [Changing display](<../../../medium/flows/Home/Story detail/Changing display/ANALYSIS.md>), F61/F62 [기존 흐름 추적](../REQUIREMENTS.md) | 표시 설정·로그아웃·다크 모드 관찰. 재진입/오류/수치 경계의 미수록은 FE 채택 동작으로 보충 |

공식 자료 확인일 **2026-12-04**. 문서 확인은 실제 프로젝트 설정/접속/동작 검증이 아니다. 외부 문서 변경 시 구현 전 다시 확인하고 SDK/provider 버전을 고정한다.

| 출처 | 확인 사실·우리 설계에 주는 영향 |
| --- | --- |
| [Supabase JWT](https://supabase.com/docs/guides/auth/jwts), [사용자 데이터](https://supabase.com/docs/guides/auth/managing-user-data) | 토큰 검증과 Auth PK 참조. 메타데이터를 권한 원본으로 쓰지 않는다. profile trigger/CASCADE는 공식 예시이며 우리 필수 정책이 아니다. |
| [Auth 세션](https://supabase.com/docs/guides/auth/sessions), [JWT claims](https://supabase.com/docs/guides/auth/jwt-fields) | 추가 검토에서 session_id와 토큰 refresh 관계를 확인했다. 동일 세션 토큰 갱신과 사용자 재로그인을 구분하는 adapter 결속의 근거다. 실제 SDK 이벤트 순서는 E01/P03 검증 대상이다. |
| [PostgreSQL 문자열/정규형](https://www.postgresql.org/docs/current/functions-string.html) | UTF8의 char_length/byte 길이와 NFC 검사 구분. 현재 공식 버전 설명을 실제 Supabase DB 버전 확인으로 대체하지 않는다. |
| [PostgreSQL 잠금](https://www.postgresql.org/docs/current/explicit-locking.html) | 추가 검토의 claim/결과 transaction 잠금 순서 근거. 후보조회만으로 독점 실행을 주장하지 않으며 실제 PG 경쟁 검증은 E02다. |
| [PostgreSQL 시간 정밀도](https://www.postgresql.org/docs/current/datatype-datetime.html), [시간 함수](https://www.postgresql.org/docs/current/functions-datetime.html) | R7에서 timestamp(p)의 소수 초 정밀도와 clock_timestamp의 시각 의미를 재확인했다. 시각을 고유 세대로 보장하지 않는다는 점에 따라 관찰 token을 별도 선택했다. 실제 Supabase PostgreSQL 버전 확인은 아니다. |
| [이메일 passwordless](https://supabase.com/docs/guides/auth/auth-email-passwordless) | OTP/템플릿·shouldCreateUser·재전송/만료 설정. 미가입 자동 생성의 기본값을 false로 막을 수 있음을 재확인하고 Login에 적용한다. 명시적 Signup은 true. 실제 프로젝트 설정 확인이 아니며 OTP 5분 fixture를 채택하지 않는다. |
| [PKCE](https://supabase.com/docs/guides/auth/sessions/pkce-flow), [모바일 deep link](https://supabase.com/docs/guides/auth/native-mobile-deep-linking) | verifier·일회성 code 교환과 앱 callback. PKCE code의 유효시간을 email OTP TTL로 혼동하지 않는다. |
| [Google](https://supabase.com/docs/guides/auth/social-sign-in/auth-google), [Facebook](https://supabase.com/docs/guides/auth/social-sign-in/auth-facebook), [Apple](https://supabase.com/docs/guides/auth/social-sign-in/auth-apple), [X](https://supabase.com/docs/guides/auth/social-sign-in/auth-twitter) | 제공자별 프로젝트/앱 설정 필요. X 새 OAuth2 공급자 ID는 x이며 과거 twitter OAuth1 예제를 그대로 선택하지 않는다. 이름/이메일 제공 여부를 fixture로 보장하지 않는다. |
| [identity linking](https://supabase.com/docs/guides/auth/auth-identity-linking), [identities](https://supabase.com/docs/guides/auth/identities) | verified email 기반 공급자 자동 연결과 앱 email 병합은 별개다. 로그인한 사용자의 manual linking 설정 및 unlink 시 최소 다른 identity가 필요하다. U01의 기능을 이 계약에 대응하며 실제 handoff/설정은 P01/E01 미검증이다. |
| [JS signOut](https://supabase.com/docs/reference/javascript/auth-signout), [signout guide](https://supabase.com/docs/guides/auth/signout), [공식 Auth REST 원본](https://raw.githubusercontent.com/supabase/auth/master/openapi.yaml) | scope local/global/others·JWT 만료 전 잔존. 현재 JS local 선삭제와 REST logout 확인 순서를 구분한다. REST/SDK 버전의 실제 조합 검증은 P03. |

| 추가 확인 출처 | 확인 사실·우리 설계에 주는 영향 |
| --- | --- |
| [Medium 소셜 연결](https://help.medium.com/hc/en-us/articles/115004746907-Connect-social-media-accounts) | 2026-11-13 갱신. 앱 Settings→Social의 Facebook 연결은 해당 계정으로 로그인하기 위한 연결이다. U01의 의미를 확인했으며 Medium의 내부 구현이 Supabase라는 뜻은 아니다. |
| [Medium 로그인](https://help.medium.com/hc/en-us/articles/115004915268-Sign-in-to-Medium) | 2026-11-26 갱신. 미가입 이메일은 인식하지 못한 주소 오류이며 다른 주소/수단으로 다시 로그인한다. U03은 이메일 Login에서 자동 가입하지 않는 것으로 보충한다. |
| [Medium 계정 생성](https://help.medium.com/hc/en-us/articles/45331135071383-Create-a-Medium-account) | 2026-11-26 갱신. 소셜 가입 중 이름이 필요하면 Almost there! 입력 화면이 있다. 현 FE에는 없으므로 그 차이를 U02에 기록하고 이번 상세에서는 현 FE 실패 동작을 유지한다. 최신 도움말의 LinkedIn 등 새 흐름도 이번 재현 범위에 자동 추가하지 않는다. |

**분류 정정의 우선순위:** 현재 사용자 결정·[PROJECT_SCOPE](../../PROJECT_SCOPE.md)·현 FE/보관 Medium을 기본으로 삼고, 미수록 외부 의미를 공식 자료로 보충했다. 현 FE의 명시 동작과 최신 도움말이 다른 U02는 최신 화면을 몰래 추가하지 않는다. 이 대조는 현 기준을 명확히 한 것이며 최신 Medium의 모든 동작과 일치한다는 판정이 아니다. FE 이름 검증은 createAuthStore의 빈 이름 거부/기존 error 경로, 이메일 fixture는 [emailAuthSource](../../../FE/src/features/auth/emailAuthSource.ts)의 가입·로그인 공용 테스트 데이터 제한을 직접 대조했다.

<a id="quality"></a>

## 21. 품질·수용 기준·후속 실행 시나리오

| 품질 ID | 계정 상세 적용 | 이후 실제 검증 |
| --- | --- | --- |
| NFR-001 | 13 API bearer/sub/owner, private와 public DTO 분리, metadata 권한 금지 | guest/A/B·위조/만료 JWT·타인 operation/asset·membership 영향 없음 |
| NFR-002 | 7 저장 후보와 Auth/Storage/기기/화면 구분, virtual0 | 재시작·재로그인·다른 기기의 서버 확정값 및 guest 분리 |
| NFR-003 | CAS/receipt·natural bootstrap key·connection operation/lease | 동일명령·동시 초기화·응답 유실·외부 성공 후 DB 실패·역순 결과 |
| NFR-004 | 각 API 정상/오류/취소/뒤로/재진입/Retry | pending 중 Close·새 draft·복귀·오류 입력 유지·onboarding 전이 |
| NFR-005 | photo asset 참조/소유자/수명 port | 준비 안 된 사진·다른 계정 사진·교체 rollback·cleanup 경합 |
| NFR-006 | OS/앱테마 분리·알림거부·키보드/큰글자·native callback | 변경한 adapter 영향 범위의 iOS/Android 실제 실행. 과거 emulator 결과 재사용 금지 |
| NFR-007 | requestId/operationId/aggregate/version/outcome | token/OTP/email/name/bio 원문 로그 금지, 안전한 error code·시간·retry만 운영 진단 |
| NFR-008 | 정확한 singleton 인덱스·제한된 재시도·상한·unknown enum | PG 잠금/인덱스/부하·SDK 호환·장애복구·기기 보안 저장 검증 |
| NFR-009 | 현재 문서·FE mock·공식 자료·미접속 표시 | 실제 provider/메일/기기/DB 결과는 별도 실행 증거 확보 |

후속 구현의 최소 검증 묶음(이번에는 **시나리오 설계/코드 대조**, 실행 통과 아님):

| 시나리오 | 정상 판정 |
| --- | --- |
| AC01 제공자·이메일·복원 | 현재 가입4종/로그인5종과 email OTP를 유지. 취소·오류·잘못된 callback·이전 재전송 세대가 세션을 만들지 않음 |
| AC02 bootstrap | 동시2요청도 AppUser/Profile 각1개, Auth 성공/DB실패 분리, 기존 계정 덮어쓰기 없음. 신규 이름 부재409→기존 로그인 오류·앱 세션 미확정·DB무행; 기본 이름/추가 화면 없음. 기존 Profile이 있으면 공급자 이름 부재만으로 초기화를 거부하지 않음 |
| AC02-E 이메일 Login/Signup | 미가입 이메일 Login은 shouldCreateUser=false로 Auth 계정 자동 생성 없음·오류 입력 수정/기존 가입 진입 유지. 명시적 가입만 true. Auth 생성 후 AppUser 실패는 유효한 인증 후보로002만 재시도하며 OTP 재사용 없음. fixture 두 계정을 실제 가입 allowlist로 사용하지 않음 |
| AC03 로그아웃·A→B→A | 실패 시 UI 보존과 외부 불명 재확인을 구분. 오래된 계정의 요청/시트/초안이 새 세션에 적용되지 않음 |
| AC04 프로필 | 50/160 codepoint·40 UTF-16 가입입력·NFC/공백/CRLF·TAB/LF/DEL·대명사 0~4/중복·자식Cancel·사진참조 원자성 |
| AC05 저장 수명 | 제출 전Cancel 무변경, 제출 후Close 저장지속, 새draft가 이전응답으로 닫히지 않음 |
| AC06 멱등/경쟁 | 같은ID같은입력 한 번, 다른입력409, v0 생성경쟁, 다른기기변경 뒤 replay.current 최신, version 최대값 거부 |
| AC06-T 잠금 대기와 시간 | 먼저 시작했지만 나중에 잠금을 얻은 transaction의 updatedAt이 기존값보다 과거가 되지 않음. 동일 명령의 원본/receipt 시각 일치, DB 시계 보정에도 version 단조 |
| AC07 온보딩 | 전이표 모든 허용/불허 간선, 신규/기존/완료·flags·same-step 시작·뒤로·Close·재개 |
| AC08 의존 효과 | 관심사3개 미만/미저장 거부, 부분follow 보존, 추천0개·알림거부·미구매완료 허용, OS오류는 Retry/Skip |
| AC09 표시/설명 | 5필드atomic·처음GET중선택·연속저장·동시충돌·테마상속·본문임시수준과기본값분리 |
| AC10 Facebook — 비대상 | 사용자 범위 제외로 연결/해제 실행 검증은 비대상이다. 후속 FE 제거는 별도 인계의 수용 기준으로 검증하며 이 행을 공급자 테스트 통과로 세지 않는다. |
| AC11 외부메뉴 | 허용목적지·실패·미지원·뒤로복귀, 앱아이콘 entitlement와OS실행 분리 |
| AC12 보안·운영 | auth schema 권한 격리·서비스키 미노출·private cache·민감 로그 없음·429/503 재시도 예산·실제 PG 인덱스/rollback |
| AC13 대기 편집과 다른 기기 | A의 첫 Save(v1→v2) 유실 중 후속 편집을 대기하고, 다른 기기가v3을 저장한 뒤 replay.current=v3 반환. 대기 payload에v3만 붙여 자동 전송하지 않음. 프로필/읽기는 재확정, 표시는 충돌 없는 필드만 기준값 대조 후 병합 |
| AC14 401과 인증 전환 | A의 요청401→refresh 대기→B 또는 새 A 로그인. 전역 최신 bearer로 A payload 전송0회. 동일session_id 내 refresh만 원래operationId로최대1회 재전송 |
| AC15 연결 장애·재시작 | pending 작업 후 앱 종료·provider 장애.011에서activeOperationId/verification.pending을 복구하고013 DB 조회 가능. 미확인 상태는null,과거값이있으면보존하되unavailable을확인성공으로표시안함 |
| AC16 연결 claim·종결·역순 | 두 worker의같은후보 claim은1개유효,외부호출중DB잠금없음,옛lease결과차단. terminal재실행금지,terminal뒤늦은pending응답폐기,API재전송과worker의잠금순서동일 |
| AC17 첫 편집과 캐시 갱신 | v1로 편집 시작→다른 기기의 v2를 공유 캐시에서 확인→v1 초안 Save. expectedVersion=v1 또는 명시적 재확정이어야 하며 v2만 붙여 무수정 필드를 덮지 않음. 자기 저장 성공 뒤의 추가 편집은 별도 기준 갱신/재승인으로 처리 |
| AC18 replay와 변경된 의존 상태 | 관심사 전이 성공 뒤 unfollow/완료, 사진 Save 뒤 사진 교체, 연결 완료 뒤 설정 미준비가 발생해도 같은 ID/본문의 기존 성공을 재검증 실패로 바꾸지 않음. 새 ID는 현재 상태 제약 적용. 잘못된 응답 operationId/DTO는 성공도 확정 실패도 아님 |
| AC19 재시도 총횟수 | 쓰기401→refresh→503은 업무 HTTP 총2회 후 자동 중지, 같은 ID로 명시적 Retry. GET 총3회·업무 HTTP30초/묶음60초·Retry-After 하한·poll 중첩 없음. DB 전체 재실행도 요청당2회 이내. 시간 초과가 서버 rollback을 뜻하지 않음 |
| AC20 연결 관찰 경합·과거 결과 | 같은 connected/version/verifiedAt인 두 관찰도 token 교체 뒤 옛 token 결과는 반영되지 않음. 무행 캡처 후 다른 요청이 생성한 행을 덮지 않음. 작업 성공 v2 뒤 현재 연결 v3일 때 옛 작업 결과로 표시를 되돌리지 않음 |

<a id="open-items"></a>

## 22. 분류 정정·미해결·완료 제한·다음 영역 인계

**U01~03을 사용자 결정 대기로 묶었던 분류를 정정한다(2026-12-04).** 기존 재현 방향을 다시 묻지 않고 FE·공식 자료로 아래처럼 처리한다. U ID는 과거 검토 기록 추적을 위해 유지한다. 세 항목 모두 현재 사용자 답변 대기가 아니다. 최신 Medium과 현재 FE의 이름 부재 동작 차이는 남기되 이번 범위를 새 화면으로 확장하지 않는다.

| ID·종류 | 미해결/확인할 것 | 영향·완료 제한·후속 담당 |
| --- | --- | --- |
| U01 근거 확인 완료 | 공식 Medium의 Facebook 연결은 로그인 수단 연결. Supabase 동일 사용자 identity linking으로 대응 | 의미에 대한 사용자 결정 불필요. ACC-011~013·DB-ACC-06/07의 실제 handoff와 마지막 identity 제한·복구 상세는 P01로 남음 |
| U02 현재 FE 기준 확인 완료·참고 차이 기록 | 신규 이름 부재/부적합은 로그인 실패로 유지. 임의 기본 이름·새 추가 입력 화면 없음. 최신 Medium은 이름 추가 입력을 제공하므로 현 FE와 차이 있음 | ACC-002는409 INITIAL_NAME_REQUIRED→기존 error 경로. 기존 Profile 이름은 유지. 현 FE 기준의 검토 완료이며 최신 Medium과 동일하다는 판정 아님. 향후 그 화면까지 재현 범위가 바뀌면 AUTH-001/002·002·관련 FE를 함께 재검토 |
| U03 근거 확인 완료 | 이메일 Login은 미가입 주소 자동 가입 금지; Signup과 분리. Supabase shouldCreateUser=false/true로 대응 | AUTH-001/002 문서 계약 대조 완료. 실제 공급자 설정/오류 표시·발송 검증은 P02/E01. 테스트 fixture 제한을 서버 정책으로 채택하지 않음 |
| P01 범위 제외로 종결(N/A) | Facebook 가입·로그인·설정 연결/해제 전부 제외 | 사용자 결정 2026-12-04. 추가 공급자 확인·handoff 설계·구현 대기 없음. 전용3 API와2테이블은 보관 전용이며 유효 계정 계약은10 API·5테이블 |
| P02 공급자 설정 | 실제 OTP 템플릿/SMTP·TTL/재전송 rate·가입허용·provider app/scopes/redirect 설정 | 공식 문서 확인 완료, 프로젝트 미연결. 실제 발송/실패·기기 복귀 확인 전 Auth 연동 완료 아님 |
| P03 공급자/SDK 검증 | local signout REST→로컬 정리 순서·SDK 자동 이벤트·토큰갱신 경합 | FE 실패보존 계약과 실제 공급자 효과 검증. 편의상 global로 변경 금지 |
| T08 계정 공통 계약 유지 | 계정4종 공통 receipt의 최소 표식/옛 키 차단은 콘텐츠 §5.4로 확정. Facebook connection_operation의 수명·삭제 설계는 범위 제외 | SYS-01 표식은 AppUser ID 수명에 맞춰 보존하며 원문을 중복 저장하지 않는다. 다른 영역의 명령 수명·실제 정리 검증까지 완료했다는 뜻은 아님 |
| T-PORT 기술 후속 | asset attach/release·follow/catalog 잠금·membership/notification read/write port·공개메타 import 원천 | 다른 영역 상세에서 실제 column/FK/조회형식/잠금순서 확정. profile의 사진 성공·관심사전이는 port 통합 검증 전 실행완료 아님 |
| E01 실제 환경 | Supabase issuer/audience/JWKS·프로젝트키·DB권한/연결·Auth SDK/보안저장·iOS/Android callback | 문서 조사와 분리. 이번에는 env/설정/DB 변경·접속 없음 |
| E02 실제 환경 | PG 제약·JSONB/배열 check·인덱스·트랜잭션·동시성·부하·복구 | DDL/OpenAPI 통합 및 격리 PostgreSQL/Testcontainers 단계에서 검증. 현재 문서 JSON 파싱은 DB 실행 증거 아님 |

현재 계정 문서는 Facebook 제외 후 적용 기능 작성12/12·기능 계약 대조12/12다. SET-002의 남은 계정·관계 메뉴를 다시 대조했으며 Facebook/P01은 범위 제외로 종결했다. P02/P03·T-PORT·E01/E02가 남아 있으므로 계정 전체의 구현 준비·외부 연동·전체 DB/API 상세 설계를 완료로 표시하지 않는다. 재현 범위/공급자 근거/다른 영역 설계가 바뀌면 해당 기능·규칙 체크를 다시 연다.

다음 독립 설계 순서: 콘텐츠·카탈로그·파일 → 목록·소통·검색·공유 → 멤버십·구독·결제·혜택/미디어 → 알림·통계 → 전체 DDL/OpenAPI 통합·문법/계약 검증 → 서비스6 전체 상세 설계 검토. U01~03에 대한 사용자 답변을 선행조건으로 두지 않는다. P01은 범위 제외로 종결했다. Facebook 이외의 T08·P02/P03·실제 환경 검증은 각각 기존 책임을 유지한다. 제품 코드 구현은 서비스7이다.

## 영역3로 연결하는 공개·작업 수명 포트

공개 identity query는 현재 profile 이름/사진/bio/pronouns와 제한된 public_metadata를 읽어 [공개 DTO](LIBRARY_COMMUNITY/CONTRACTS.md#dto)로 투영한다. About은 문자열 배열, verified는 회원 자격과 별개다. bootstrap의 Reading list 초기화는 같은 application transaction에서 library.ensureReadingList를 호출한다. GET이 목록을 생성하지 않는다. 온보딩 토픽/작가 Follow는 [COM-001~003](LIBRARY_COMMUNITY/API_COMMUNITY.md) 원본을 사용하고 부분 성공을 되돌리지 않는다.

account 소유 읽기 adapter는 JWT sub/session_id에 대응하는 auth.sessions 및 실제 적용된 최대 수명/비활동 만료를 최소 권한으로 검증한다. 행 존재만으로 모든 활성 조건을 충족한다고 판단하지 않는다. 설정 또는 만료를 확인할 수 없으면 권한 확인 실패로 처리한다. 앱 세션의 최종 폐기 확인이 library scope 종료로 연결되며 Auth 관리표에 이 영역의 FK/쓰기 권한을 추가하지 않는다. 정상 store 수명 교체는 LIB-023으로 명시 종료한다. 폐기 조회 실패는 정리 보류이며 실제 권한/동작은 LC-E02다. Facebook P01의 handoff 설계를 이 기능으로 대체하지 않는다.

## 영역5 수신 연결 인계 — 2026-12-04

NOT006/007/010의 proof·단조 세대·Auth session·challenge 및 logout 부분 실패는 [기기 연결 상세](NOTIFICATIONS_STATS/DELIVERY.md#installation)를 따른다. 해제 실패와 Auth revoke 성공/실패를 구별하고 Auth 실패 시 기존 화면 상태 유지 계약을 보존한다. 이미 revoke된 session은 발송 직전 검사에서 차단하며 작업 실패를 기기 권한 변경으로 합성하지 않는다. Supabase session 행 존재와 실제 유효성의 차이는 [공식 자료](NOTIFICATIONS_STATS/PROVIDERS.md)에 확인일/한계를 남겼다. P01은 계속 제외다.
