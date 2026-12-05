# DB·API 상세 설계 — 공통 기준과 전체 테이블 구성

**6사안 보완 — 2026-12-05:** 현재 통합 저장 구조는 **73개(기존 70 + 내부 복구 3)**, HTTP 115개·요구 80개다. AUD03·ANA06/07과 기존 6개 열을 보완했다. 원래 9행·6사안은 실제 구성/공개 근거/실행 잔여가 있어 조건부를 유지한다. [결정·대안·영향](DB_API_DETAIL/CONDITIONAL_CONTRACTS.md)과 [검토 기록](../../TODO/DB_API_STAGE5_REVIEW.md#six-conditions-20261205)을 따른다. 아래 이전 70개/검사 집계는 당시 이력이며 신규 설치 DDL은 000→010→020→030 순서다.

**통합 반영 — 2026-12-05:** [전체 DDL·OpenAPI](DB_API_INTEGRATION.md)에 저장70개·컬럼789·HTTP115개를 작성했다. TABLE_CATALOG의 오래된 66개 분류 합계를 70개로 바로잡고, SET-002 이메일 설정의 NOT01/NOT004·005 추적 누락을 보완했다. 조회7개는 SQL view로 강제하지 않았다. [검토·미실행·조건부](../../TODO/DB_API_INTEGRATION_CHECKLIST.md)를 현재 인계로 읽으며 아래 과거 통합 준비/미착수 표현은 당시 이력이다.

**영역5 현재 진척 — 2026-12-04:** [알림·발송·통계](DB_API_DETAIL/NOTIFICATIONS_STATS.md)의 상세 문서6개·테이블14개(조건부2 포함)·HTTP13개를 작성하고 별도 검토했다. 작성24/24·계약 대조19/24·조건부5행, 품질9/9·규칙23/23(비대상2)이며 실제 실행 검증은 별도다. 현재 유효 저장 후보70개(기본68·조건부2)·조회7개, HTTP115개(조건부 STA003 포함). 작성/검토 판정·잔여는 [영역5 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음은 미확정 영향 정리와 전체 DDL/OpenAPI 통합 준비다. Facebook/P01 제외 및 MM-P01·CA-P03·MM-U01은 유지한다. 실제 연결·발송·제품 변경·전체 설계 완료가 아니다. 아래 영역1~4의 현재/다음/집계는 당시 이력이다.

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**영역3 작성 당시 진척 — 2026-12-04:** [목록·소통·탐색·공유](DB_API_DETAIL/LIBRARY_COMMUNITY.md)의 20개 테이블·61개 API와 기기 공유 경계를 작성·검토했다. 기능 체크62/62·공통 품질9/9·적용 규칙23/23(비대상2)이며 실제 실행 검증과 구분한다. [작성·검토 기록](../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)이 최신 판정 원본이다. 계정 P01은 Facebook 제외로 종결했고 남은 계정 메뉴 계약은 재대조했다. 콘텐츠16/17·Unsplash 영속 오프라인 CA-P03 및 실제 연동 검증은 별도 잔여다. 현재 서비스10단계의5 내부 영역3이며 모바일 재현7단계와 구분한다. 다음은 결제·구독·혜택·미디어 상세 설계다. 전체 DB/API·통합 DDL/OpenAPI·실제 연동은 미완료이며 아래 이전 시점의 기록은 당시 이력이다.

기준일: 2026-12-03 · 입력 HEAD: `6d59f9c` · 상태: **공통 기준·전체 구성 작성 및 반복 문서 검토 완료**

[요구사항](REQUIREMENTS.md) · [기능 명세](FUNCTIONAL_SPEC.md) · [데이터 관계](DATA_MODEL.md) · [API 윤곽](API_OUTLINE.md) · [작성·검토 체크리스트](../../TODO/DB_API_FOUNDATION_CHECKLIST.md)

이번 문서는 사용자 진행표 **5번의 첫 작업**이다. 공통 기준과 전체 저장 배치를 정하며 DB·API 상세 설계 전체 완료가 아니다. 영역별 전체 컬럼·정밀 제약/인덱스·최종 요청/응답·DDL/OpenAPI는 다음 작업이다. 제품 코드·실제 DB·외부 설정·커밋은 변경하지 않는다.

## 문서 역할과 읽는 순서

| 문서 | 소유하는 내용 |
| --- | --- |
| 이 문서 | 공통 설계 기준, 이번 기술 선택·대안, 인계와 검토 경계 |
| [전체 구성표](DB_API_FOUNDATION/TABLE_CATALOG.md) | 후보별 역할·소유 모듈·키/관계·수명과 API/요구 역방향 연결 |
| [저장 지도](DB_API_FOUNDATION/STORAGE_MAP.md) | 논리 객체의 PostgreSQL/Auth/Storage/기기/세션 배치, 원본·파생·조건부·비서버 구분 |
| [양방향 추적](DB_API_FOUNDATION/TRACEABILITY.md) | 80개 요구와 현재115개 API에서 구성으로 가는 연결 |
| [TODO 체크리스트](../../TODO/DB_API_FOUNDATION_CHECKLIST.md) | 작성/검토를 별도로 판정, 발견·보완·재개방·검증 기록 |

제품 동작의 원본은 기능 명세, 논리 관계의 원본은 DATA_MODEL, HTTP 작업의 목적/권한/입력·결과 윤곽은 API_OUTLINE이다. 위 내용을 복제하여 다른 규칙으로 만들지 않는다. 현재 구성표와 통합본은 기본68개·측정 조건부2개·조회 구조7개다(영역5 반영, Facebook 전용2개 제외). 이전64+2는 영역5 반영 전 집계다. 통합 구조 작성과 전체 계약 확정·DB 실행 검증은 구분한다. 논리 객체·API마다 테이블 하나를 만들라는 의미가 아니다.

범위는 현재 FE·보관 Medium의 전체 재현이다. Member/Friend·월/연 구독·결제·복원·갱신/환불 결과·혜택을 유지한다. 모든 회원의 작성/발행, 공개 및 Unlisted 직접 읽기, 현재 memberOnly의 읽기 경계를 유지한다. 무료화·AI/RSS·새 paywall·Publication 운영·초안 직접 삭제·발행 후 편집/삭제·History Undo·새 문의접수/탈퇴 실행은 추가하지 않는다.

<a id="standards"></a>

## 공통 설계 기준

**기존 계약**은 요구/기능/API 및 개발 규칙에서 이미 정한 내용이고, **이번 선택**은 그 계약을 구현하기 위해 채택한 기술 초안이다. 기술 초안은 다음 영역 설계에서 바뀔 수 있으나 변경 이유·영향·재검토를 기록해야 한다. 제품 권리/동작을 바꾸는 선택은 기술 구현 편의로 대신 확정하지 않는다.

<a id="base-01"></a>

### BASE-01 — 사용자 식별·인증·권한·소유권

기존 계약: Supabase Auth가 인증 신원·세션을 관리하고 Spring application이 업무 권한을 판단한다. reader/writer는 별도 사용자 종류가 아니다. 로그인 provider identity, Supabase subject, AppUser ID를 구분한다. [BACKEND 규칙](../SOFTWARE_AGENT/BACKEND_AGENT/README.md)과 [Auth 경계](API_OUTLINE/BOUNDARIES.md#n01)를 따른다.

이번 선택: `app_user`의 독립 UUID와 고유 `auth_subject`를 연결한다. 검증된 issuer의 JWT 서명·유효 시간·예상 issuer/audience 검증 후 subject로 조회한다. `bootstrap`은 동일 subject에 대한 unique 경쟁을 처리하여 AppUser/Profile을 한 번만 만들고 Auth 성공 후 업무 DB 실패는 bootstrap만 재시도한다. 이메일/이름으로 기존 계정을 합치거나 요청의 userId를 행위자로 신뢰하지 않는다. 계정 정보 이메일은 Auth 소유 값이며 공개 Profile 이름과 구분한다.

Auth 행과의 관계는 1→0..1이고 AppUser 쪽 활성 신원 연결은 필수다. `auth.users`를 외래키로 직접 참조할지 검증된 subject 매핑만 유지할지는 managed schema 의존성을 비교하여 계정 상세에서 정한다. 어떤 안에서도 Auth 삭제에 업무 글/결제/답글 전체 CASCADE를 넣지 않는다. 계정 삭제 실행은 현재 명세에 없다.

공개 조회라도 토큰을 보냈으면 검증 실패를 guest로 바꿔 개인 제한을 우회하지 않는다. 본문·목록·파일·공유링크·알림 목적지·검색 count 모두 현재 권한을 확인한다. Unlisted는 직접 읽기/본인 관리와 공개 탐색을 구분하고 private 목록은 소유자만 허용한다. 유료 혜택은 검증된 entitlement를 사용하며 화면의 tier나 memberOnly 표시만으로 읽기 차단을 새로 넣지 않는다. 타 모듈은 소유 모듈의 public port/query를 쓰고 repository/entity를 직접 수정하지 않는다.

<a id="base-02"></a>

### BASE-02 — 명명·타입·시간·NULL

| 항목 | 이번 공통 선택과 적용 경계 |
| --- | --- |
| DB 이름 | 업무 schema는 비노출 `app` 제안, 단수 snake_case 테이블/컬럼. Auth/Storage managed schema는 별도. 기존 public schema 사용 대안도 가능하나 역할별 grant/기본 privilege·비노출을 동일하게 검증해야 한다. schema 이름 자체는 보안 장치가 아니다. |
| API 이름 | 기존 `/v1` 복수 resource 경로·camelCase DTO 유지. entity/SDK 객체 직접 응답 금지. 테이블 명칭과 경로를 강제 1:1로 맞추지 않는다. |
| ID | 독립 자원 UUID, 1:1 종속 객체는 owner PK/FK, 순수 관계는 복합 unique. 공개 ID는 opaque 문자열. fixture의 owned:/reading-list/membership-1 등은 이관 시 명시적 매핑하며 영속 키로 그대로 확정하지 않는다. UUID 생성 버전/라이브러리는 실제 스택에서 정한다. |
| 정수/버전 | DB 카운터·mutationVersion은 bigint 후보. DTO는 JS 안전 정수 범위를 보장할 값과 opaque 문자열 버전을 구분하여 각 상세에 고정한다. bigint를 무제한 JSON number로 내보내거나 FE number를 몰래 string으로 바꾸지 않는다. |
| 금액 | 부동소수점 금지. 정밀 수치와 통화·단위·provider 원문 단위를 함께 매핑한다. 영역4는 numeric(24,9)와 API decimal 문자열을 채택했다. Apple milliunits는 정확히1000으로 나누고 Google 표시/갱신 가격을 실제 납부액으로 바꾸지 않는다([상세](DB_API_DETAIL/MEMBERSHIP_MEDIA/DATABASE.md#db-mem-03)). 표시 가격을 검증/청구 원본으로 삼지 않는다. |
| 시각 | 사건 시각/생성/확정/검증/만료를 구분, DB timestamptz와 API ISO 8601 UTC `Z` 기본. 서버 시각이 확정 시각의 기준이고 외부 발생 시각/수신 시각은 별개다. 날짜는 date/`YYYY-MM-DD`; Stats는 UTC `[start,end)`. 날짜를 임의 현지 자정 timestamp로 바꾸지 않는다. |
| NULL·생략 | 미설정/해당 없음/미집계 null과 빈 문자열·빈 배열·0을 구분한다. PATCH 생략은 변경 없음, null은 해당 필드에서 명시적으로 허용한 제거만. 전체 PUT과 부분 PATCH 의미를 섞지 않는다. DB 기본값과 가상 조회 기본값도 구분한다. |
| 본문 | Draft/revision의 검증된 문서 aggregate는 JSONB 후보. 소유자·publication·topics·사진/멘션 참조·공개 범위는 제약 가능한 관계로 분리한다. 본문과 참조는 한 트랜잭션에서 검증하여 다른 두 원본이 되지 않게 한다. 일반 업무 속성 전체를 JSONB/EAV로 넣지 않는다. |
| 문자열·enum | NFC·공백 처리·대소문자·길이 단위는 각 기능 계약 그대로. 목록명은 코드 포인트, 댓글/선택은 UTF-16 등 서로 다르므로 SQL char_length 하나로 검증을 대신하지 않는다. enum은 허용 목록을 검사하고 DB check/참조 사전의 선택은 영역 상세에서 정한다. |
| 문서화 | 이후 실제 테이블·컬럼·view의 한국어 한 줄 설명과 단위·nullable·키·의미를 모두 작성한다. 이번 역할 표를 전체 컬럼 설명 완료로 세지 않는다. |

PostgreSQL timestamptz는 내부 UTC를 저장하며 원래 입력한 시간대는 보존하지 않는다. 필요해진 업무의 시간대 ID는 별도 의미로 모델링해야 한다. 이는 [공식 타입 설명](https://www.postgresql.org/docs/current/datatype-datetime.html)의 확인 사항이며 프로젝트 DB 버전/설정 확인 결과는 아니다.

<a id="base-03"></a>

### BASE-03 — 저장 버전·본문 버전·동시 수정

| 구분 | 책임·비교 원칙 |
| --- | --- |
| mutationVersion | 변경 가능한 저장 단위의 단조 증가 값. 기존값과 같아지는 Undo도 과거 버전으로 되돌리지 않는다. CAS 조건/unique/필요한 짧은 lock으로 검사와 쓰기를 같은 확정 단위에 둔다. |
| document schemaVersion | 문서 포맷 해석 버전. FE의 schemaVersion3는 입력 호환 근거이며 저장 횟수/발행 횟수가 아니다. |
| 편집 documentVersion | FE `EditorDocument.version`의 편집 순서 값. 입력/Undo/Redo로 증가하며 여러 편집이 한 번에 저장될 수 있다. 서버 저장을 비교하는 `expectedStoredVersion`/mutationVersion과 구분한다. 문서 version 숫자만으로 여러 기기의 저장 순서·같은 내용·발행 입력의 동일성을 판정하지 않는다. |
| published revision / contentVersion | 발행 불변 묶음과 정확한 수준별 표현의 신원. 선택 텍스트·경계·음원·오프라인이 같은 표현을 참조한다. FE contentVersion 문자열 형식을 영구 PK로 확정하지 않는다. |
| 화면/session generation | 계정/대상 전환 뒤 늦은 응답을 버리는 FE 책임. DB version이 화면 generation을 대신하지 않는다. 서버에는 필요한 계정/작업/세대 결속만 전달한다. |
| 설치 generation | 기기 수신자 A→B→A에서 옛 등록/해제를 가르는 단조 세대. 현재 userId 일치만으로 옛 요청을 허용하지 않는다. |

변경 단위: Profile 최종 Save, Draft 본문+옵션+참조, DisplayPreference 전체값, ReadingPreference 단일값, NotificationPreference **각 필드**를 구분한다. 목록 항목 구성/순서와 메모는 소유 목록의 일관성을 검사하고 재정렬은 현재 전체 항목 집합+기대 version을 확인한다. 받은 한 페이지만 전체 목록으로 덮어쓰지 않는다. 하이라이트/이력의 빈 집합에도 version·삭제 경계가 필요하므로 library_user_state를 둔다.

초안은 [CNT-005/006](API_OUTLINE/CONTENT_ASSETS.md#api-cnt-005)의 `expectedStoredVersion`과 고정 문서/옵션을 함께 검사한다. 문서 version은 저장 payload 안에 보존하고, 별도 컬럼으로 꺼내면 같은 값의 검증된 투영으로 관리한다. 서버 저장 version을 문서 version에서 무조건 계산하거나 서로 다른 기기의 같은 문서 version을 같은 저장으로 취급하지 않는다. 재개/충돌 후의 버전 전달·새 편집 재적용은 T02에서 최종 요청/응답과 함께 정하며, 이미 발행한 초안의 종결 검사를 건너뛰지 않는다.

삭제→재추가로 값이 같아지는 경우에도 과거 명령은 새 대상을 바꾸면 안 된다. Follow/Mute/Block/HiddenStory/SavedList/ResponseReaction 같은 set 관계는 필요한 범위에서 **비활성 최소 행의 version/세대**를 유지하거나 동등한 영속 경계를 둔다. 활성 관계 조회는 비활성 행을 제외한다. 이는 모든 업무 행의 soft delete를 강제하는 규칙이 아니다. ListItem은 목록 version·항목 incarnation·제거 receipt, Highlight는 새 저장 신원/incarnation과 삭제 receipt, History는 사용자 clear 세대+글별 경계를 이용한다. 처리된 operationId 캐시만으로 아직 도착하지 않은 낡은 요청을 구분할 수 있다고 가정하지 않는다.

충돌은 조용한 last-write-wins로 덮지 않고 409와 재조회/재적용 경로를 제공한다. version이 다른 요청을 서버가 자동 새 의도로 바꾸지 않는다. 상세별 expectedVersion 전달 위치·결과 snapshot·생성 시 최초 버전 규칙은 다음 단계에서 요청/응답과 함께 확정한다.

<a id="base-04"></a>

### BASE-04 — 오류와 입력 검증

이번 선택은 입력 형식·필드 검증 오류를 **400으로 통일**한다. 422 대안도 가능하지만 같은 검증에 두 상태를 혼용하지 않고 FE 처리 분기를 줄이기 위해 400을 택했다. 인증은401, 확인된 권한 부족은403, 개인 자원 존재 은닉은404, 상태/버전/명령 키 충돌은409, 요청 제한은429, 예기치 않은 내부 오류는500·일시 외부/서비스 장애는성격에 맞는5xx다. 세부 domain code·provider 재시도 응답/ack는 영역별 상세에서 정한다.

공통 오류에는 안정적인 code, 사용자용 message, requestId를 둔다. 필드 오류는 path/code, 재시도 안내는 실제 안전성에 근거한 정보를 추가할 수 있다. 이것은 필드 역할의 기준이며 최종 JSON/전체 enum은 이번 산출물이 아니다. UI는 message 문자열을 파싱하지 않는다. SQL/stack/토큰/서명 URL/신고본문/구매 원문 증거를 오류·일반 로그에 노출하지 않는다.

검증은 형식→인증 주체→대상/소유권/현재 공개·혜택→도메인 제약→기대 version/중복 판정→확정 순서를 기본으로 하되, 중복 명령의 **이미 확정된 결과 조회**와 재실행은 구분한다. 재전송에도 인증/소유권은 재확인하되 이미 성공한 발행/신고를 현재 원본 상태만 보고 다시 실행하거나 잃어버리지 않는다. normalized unique·FK·XOR·nonnegative 등 DB 제약으로도 지켜야 할 불변식을 상세 설계에서 도출한다. 요청 크기/파일/횟수 제한은 후속 수치가 미정이지 무제한 허용이 아니다.

<a id="base-05"></a>

### BASE-05 — 중복·응답 유실·재시도

명령의 동일성은 검증 주체+종류+operationId+고정 payload fingerprint다. 동일 의도 재전송은 같은 ID, 새 의도는 새 ID이며 같은 키·다른 내용은409다. operationId는 비밀/권한 증명이 아니다. 진행 중/확정/실패/외부 결과 불명을 구분하고 화면 Close·timeout을 미실행 또는 취소의 증거로 사용하지 않는다.

여기서 payload는 HTTP body만을 뜻하지 않는다. 검증된 주체와 명령 종류의 범위 안에서 **정규 대상의 종류/ID(경로·업무상 query 포함), 행동, 검증·정규화한 입력, 기대 version/세대**를 하나의 고정 명령으로 결속한다. 예를 들어 같은 operationId와 빈 body로 다른 목록을 DELETE해도 같은 명령이 아니다. 반대로 인증 access token 갱신·추적용 requestId 변경은 같은 업무 명령을 새 실행으로 만들지 않는다. 생략/null·순서 있는 배열·본문 표현을 임의로 같게 만들지 않으며, API별 정규화/동일성 판정 자료·fingerprint 방식은 T08과 각 영역에서 상세화한다. 공급자 이벤트/거래는 앱 명령과 별도 식별·검증 계약을 유지한다.

| 유형 | 영속 근거와 처리 |
| --- | --- |
| 자연키 set·단순 편집 | unique/기대 version과 삭제 뒤 경계가 충분하면 별도 명령행 강제 없음. 늦은 반대 의도를 차단해야 하며 timestamp의 대소만 믿지 않는다. |
| 증가·생성·제거/보상 | addOne 박수, 새 댓글/목록, 삭제·Undo 등은 결과 또는 명령 receipt로 중복 효과를 막는다. 제한된 mutation_receipt를 공용 저장 수단으로 사용할 수 있으나 업무 판정은 각 소유 모듈에 둔다. |
| 발행 | publish_receipt와 Story/revision·Draft 종결을 같은 트랜잭션에 둔다. 동일 draft는 다른 명령으로도 재발행하지 않는다. 늦은 자동 저장도 terminal 근거를 검사한다. |
| 구매/복원 | purchase_operation·provider 거래 unique·reconciliation/event를 분리한다. 여러 구매시도가 같은 검증거래로 합류할 수 있다. pending/불명은 entitlement 승급 근거가 아니다. |
| 외부 준비/연결 | asset_preparation/connection_operation/조건부 audio_preparation으로 결과를 확인한다. 공급자 결과 확정 전 새 유료 작업을 무조건 재실행하지 않는다. |
| 신고 | report에 명령과 확정 결과를 함께 보관한다. 같은 신고 재전송은 나중의 Unblock을 취소하지 않는다. |
| Friend Link 발급 | 발급명령→같은 grant→기존 발급 URL을 다시 얻을 수 있어야 한다. token digest는 검증용이며 URL 복구 근거가 아니다. 발급 시 고정한 payload/키 버전/주소 구성으로 동일 URL을 재구성하거나 보호된 token 자료를 복구하는 방식 중 하나를 T07에서 선택한다. 공통 receipt에는 grant 참조만 두고 token을 로그/일반 응답 기록에 복제하지 않는다. 복사 실패·응답 유실로 새 grant를 발급하지 않는다. |

mutation_receipt가 전문 receipt/구매/신고 원본을 다시 복제하지 않는다. 최소 actor/종류/키/fingerprint/상태/결과 참조·필요한 incarnation을 보존하고 원문 전체 응답/민감값 무기한 복사 저장을 기본으로 하지 않는다. 보존 기간은 T08과 각 영역에서 업무 수명·늦은 요청 한계·개인정보 영향을 함께 정한다. 만료 후에도 옛 명령이 새 업무로 적용되지 않게 경계/거절 규칙이 있어야 한다. 구체 TTL을 근거 없이 24시간 등으로 정하지 않는다. **2026-12-04 후속:** 계정4종·draft.save·hold 명령과 발행/준비의 최소 표식은 [영역 보존 결정](DB_API_DETAIL/CONTENT_ASSETS.md#retention)에 따라 AppUser/업무 식별자 수명에 맞춰 유지한다. 사진 bytes의24시간/7일/30일 기술 기한과 같은 수명이 아니다. 다른 종류의 명령·거래·개인 이력은 해당 영역에서 따로 검토한다.

실패 DB 트랜잭션은 롤백하고 재시도 가능한 동시성 오류만 **전체 유스케이스**를 새 트랜잭션에서 재시도한다. 재시도 책임 계층/횟수·backoff는 한 곳에 두며 서버와 FE가 중복 반복하여 외부 효과를 증폭하지 않는다. [PostgreSQL 격리 문서](https://www.postgresql.org/docs/current/transaction-iso.html)와 [프로젝트 트랜잭션 규칙](../SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md)을 따른다.

<a id="base-06"></a>

### BASE-06 — 정렬·검색·페이지

계속 늘어나는 목록은 cursor 기반을 기본 제안으로 한다. 정적 사전/작은 고정 선택 목록은 전체 조회가 가능하며 통계의 UTC 기간 조회는 별도다. cursor는 사용자/필터/정렬·필요 snapshot/version에 결속된 opaque 값이며 변경/권한 확인을 우회하지 못한다. 유효하지 않은 cursor는 명시적 오류·첫 페이지 재조회로 처리한다. 끝은 다음 cursor 없음, 빈 결과는 성공한 빈 집합이다. 명세의 명확한 정렬을 임의 ID 순서로 바꾸지 않는다. 명세에 동률 조건이 없으면 도메인 상세에서 기술 안정 순서를 제안하고 기존 의미에 영향이 없는지 검토한다.

페이지와 total/count는 같은 접근·필터 집합을 쓴다. offset은 작은 고정 자료 대안이며 큰 변경 목록의 누락/중복 비용 때문에 기본에서 제외한다. cursor도 변경 중 완전 snapshot을 자동 보장하지 않으므로 목록마다 snapshot 유지 또는 변경 시 재시작 의미를 상세화한다. 캐시/색인/물리화는 원본이 아니며 공개 철회·차단을 최종 query에서 재검증한다. 필터를 적용하기 전 페이지를 자른 후 count만 맞추는 방식은 금지한다.

기능별 주의: 검색5종의 정규화/필드/발행글 우선 및 count는 DIS003, 댓글 Relevant/Recent·삭제/숨김/조회자 필터는 COM011~013, 목록 사용자 순서는 LIB003/012, 통계 기간/정렬은 STA001/002를 원본으로 한다. FE page8·최근이력500을 서버 한도/보존으로 복제하지 않는다. Digest 최신10개는 **조회 결과 계약**이며 보존 기간이 아니다. 저장된 모든 기록을 무제한 한 번에 응답한다는 뜻도 아니다.

<a id="base-07"></a>

### BASE-07 — 트랜잭션·외부 호출·후속 처리

application이 트랜잭션 경계를 소유한다. 기본은 짧은 PostgreSQL READ COMMITTED 트랜잭션+unique/check/FK+조건부 update이며 불변식에 필요한 경우 행 잠금/더 높은 격리를 선택한다. 단순 check-then-write만으로 동시 권한·수량·version을 보장하지 않는다. cross-module 유스케이스도 하나의 조정 책임을 두고 public port로 원자적 효과를 묶는다. blanket SERIALIZABLE·다중DB·MSA를 도입하지 않는다.

| 확정 단위 | 같이 지키는 상태 |
| --- | --- |
| bootstrap | 동일 authSubject의 AppUser/Profile. 기본 Reading list는 bootstrap 또는 최초 쓰기에서 unique로 생성하며 GET은 생성하지 않음 |
| 프로필/문서/발행 | 사진/멘션 참조+부모 Save, Draft/토픽/참조; 발행 시 Story/revision/topics/receipt/종결. Publication 자격과 파일 상태 재확인 |
| 목록 | 항목/메모/순서/제거 근거/목록 version. private·삭제는 SavedList 효력 종료와 접근 철회를 같이 보장. Save to 여러 목록 성공분은 보존 |
| 관계/토론 | unfollow+작가 이메일 off, report+선택 block, 현재 discussion/부모/숨김 검증+응답 쓰기. 삭제는 자식/작성자 보존 |
| 구독 | 검증 거래 소유/구독 상태/자격 version/적용 기록. 외부 승인 자체는 DB rollback으로 취소되지 않음 |
| 설치·이력 | 기기 수신자/세대 전이, 이력 clear/개별 경계와 방문 확정 순서. 통계 인정/개인 이력 수명 분리 |

Auth/OAuth·Storage 업로드·스토어·TTS·push/email 네트워크는 DB lock을 잡은 채 기다리지 않는다. 외부 검증 후 DB CAS/재검증으로 확정하며 결과 불명과 실패를 구분한다. 확정 뒤 반드시 실행해야 하는 비동기 효과에는 transaction과 함께 outbox 근거를 남기는 안을 채택한다. 같은 DB 내 동기 저장으로 충분하면 outbox/queue 테이블이 필요 없다. 전달은 중복될 수 있으므로 수신 측 eventId 처리도 멱등해야 한다. worker/스케줄/브로커/lease 수치는 T05/T08 상세에 남긴다.

<a id="base-08"></a>

### BASE-08 — 삭제·보존·파일 수명

| 대상 | 기존 효과와 이번 저장 기준 |
| --- | --- |
| 일반 목록 | 원문 글 보존. 항목/메모/접근/타인 저장 효력 종료, 재공개로 저장 부활 금지. 댓글/박수/신고의 참조 정리와 보존 수명은 일괄 CASCADE 대신 영역별 결정. 전체 목록 삭제 Undo 없음 |
| 항목 | 소속/메모 제거, 특정 제거만 Undo. 인접 위치와 메모 snapshot 필요; 다른 목록·원문·별도 제거 파일은 보존/복원 구분 |
| 응답 | 본문·인용 제거, 삭제 자리·작성자·타인 자식 유지. 삭제와 hide는 다른 상태. 삭제 응답의 반응 효력 제거 |
| 개인 강조 | 저장 정보 삭제, 새 재저장은 새로운 incarnation. block 이후 기존 저장 quote/title/author 조회·삭제 허용; 새 저장/원문 열기는 현재 권한 |
| 개인 이력 | 활성 방문 제거, 삭제 경계 최소 정보만 유지하여 옛 방문 재전송 차단; 새 실제 방문 가능. History Undo·작가 통계 감소 없음 |
| 파일 | Profile/DocumentReference를 확정 원본으로, Hold를 임시 보호로 확인. 참조가 없고 진행 중 보호도 없을 때만 정리 후보. 정리 확보와 새 참조/hold 확정이 같은 자산 상태를 원자적으로 검사해야 함. 사용처 재조회만으로 삭제 경합을 해결했다고 보지 않음 |
| 구독/receipt/신고 | 현재 UI 제거와 처리 증거 삭제를 같게 취급하지 않음. 법적 기간/업무상 보존 수치는 근거 없이 고정하지 않으며 T03/T04/T08에서 최소 저장·접근/정리 방식 결정 |

기본은 필요한 원본/관계와 최소 처리 증거만 보관한다. 모든 행에 deletedAt을 일괄 넣거나 모든 관계에 CASCADE를 일괄 넣지 않는다. 파일 본문을 DB bytea로 중복 저장하거나 URL만으로 소유/접근을 판정하지 않는다. private 파일·토큰은 최소 권한으로 다루고 공개 글 이미지의 실제 독자 접근 경로를 함께 설계한다. 다운로드/앱 아이콘은 계정 DB에서 일괄 삭제/초기화하지 않고 기존 설치 수명을 따른다.

파일 정리는 짧은 DB 트랜잭션에서 사용처/보호를 검사하고 해당 자산의 정리 권한을 확보한 뒤 외부 Storage 삭제를 수행한다. 프로필 Save·Draft Save·발행·hold 갱신도 같은 자산 상태의 잠금/CAS 또는 동등한 상호 배제에 참여해야 한다. 참조 확정이 먼저면 정리를 확보할 수 없고, 정리 확보가 먼저면 새 참조를 성공 처리하지 않는다. 외부 삭제가 실패하거나 결과 불명이면 근거를 남겨 재확인하며 확인 없이 자산을 다시 사용 가능하게 돌리지 않는다. 늦은 삭제 요청이 새 파일을 지우지 않도록 저장 키/세대도 재사용과 구분한다. 사진의 상태·잠금·오류·임시 보호 수명은 [상세 §5.4](DB_API_DETAIL/CONTENT_ASSETS.md#retention)에 구체화했다. 만료 worker가 active 보호를 원자적으로 종결한 뒤 GC가 참조를 검사하며, 기기 복구 adapter 없이 만료만 켜지 않는다. T02/T08의 다른 영역 과제는 유지한다. QRY-01의 사진 사용처를 서버 음원·공유 캡처·기기 사본의 정리 근거로 재사용하지 않는다.

<a id="base-09"></a>

### BASE-09 — 조회·원본·조건부 저장

조회는 원본을 바꾸지 않는다. 기본 설정/빈 discussion/Reading list의 화면 표현 때문에 GET에서 쓰기를 만들지 않는다. 초기값은 bootstrap/최초 명시 명령 또는 가상 기본값으로 다루고 unique 경합을 고려한다. 계정 없는 guest를 업무 AppUser로 자동 생성하지 않는다.

북마크는 ListItem 합집합, 파일 사용처는 Profile/DocumentReference/Hold, 현재 혜택은 검증 구독/거래, 반응 수는 개인 기여, AuthorStats는 집계/완료범위의 조회 결과다. 별도 원본 flag나 user.tier로 이중 쓰기를 만들지 않는다. 물리 캐시가 필요해져도 기준 version·재생성·무효화·최종 접근 확인을 명시해야 한다. 전체 저장 구분은 [저장 지도](DB_API_FOUNDATION/STORAGE_MAP.md)가 담당한다.

통계의 재집계 가능 범위는 실제 보관된 인정 측정 근거에 달려 있다. 조건부 measurement_receipt를 곧바로 전 기간 재생 가능한 원시 이벤트 저장소로 간주하지 않는다. T05/T08에서는 재집계할 원본 범위와 보존 수명, 그 밖의 기간을 복구할 검증된 집계 checkpoint/백업 및 완료범위를 함께 정한다. 어느 근거도 없는 기간을 0 또는 복구 완료로 채우지 않는다. 이는 원시 활동 전량의 무기한 보관을 결정하는 것이 아니며 Monthly의 null/완료0·Lifetime 정수 계약도 바꾸지 않는다.

<a id="base-10"></a>

### BASE-10 — 검증·운영·변경 추적

로그는 requestId/operationId/주체의 보호된 식별/대상/version/결과 단계로 추적하되 토큰·본문·신고·메일·구매증거·서명 URL 원문은 일반 로그에 넣지 않는다. 로그/receipt의 저장 범위·권한·보존은 별개다. DB connection role, service key, Data API 비노출과 Storage 정책은 실제 환경에서 별도 검증한다. Data API OFF라는 문구만으로 Storage 정책까지 안전하다고 보지 않는다.

이후 Flyway migration과 한국어 COMMENT·실제 PostgreSQL의 unique/FK/CAS/rollback 검증, API DTO/OpenAPI와 FE adapter 대조, query plan/페이지 크기/부하·복구·배포 호환 검증을 수행한다. 이번 문서 검토는 그 테스트를 대신하지 않는다. 변경 시 요구→기능→논리 관계→API→테이블→체크리스트 영향 범위를 다시 열고 재검토한다. 자료에 없는 수치나 새 동작을 채워서 완료로 표시하지 않는다.

<a id="choices"></a>

## 이번 선택·이유·주요 대안

| 선택 | 기존 계약 또는 새 선택 | 이유·대안·비용 | 다음 검증/변경 조건 |
| --- | --- | --- | --- |
| 독립 AppUser UUID+Auth subject unique | DATA_MODEL의 분리 결정 구체화 | Auth와 동일PK는 단순하지만 수명이 결합; 별도 매핑 비용 수용 | 중복 bootstrap·잘못된issuer·계정전환, 실제 Auth FK 방식 |
| app schema+Spring 업무 통로 | 기존 단일 서버 방향+이번 schema 제안 | public 사용도 가능하나 노출/grant 확인 필요; schema만으로 권한 해결 안 됨 | 실제 DB 역할/비노출·Storage 권한 검사 |
| JSONB 문서+정규화 핵심 FK/참조 | 이번 저장 선택 | 블록 전체 행 정규화보다 편집 snapshot 교체가 단순; 참조 중복은 동일transaction 검증 비용 | doc 호환·ref 누락·발행 원자성·문서 크기 |
| typed nullable FK+kind/XOR | 논리 대상 다형성의 이번 물리화 방향 | 범용 targetId는 FK 약화; 종류별 테이블 분리는 중복 query 증가 | Follow/Clap/Report/Notification/List owner별 허용 조합·삭제 제약 |
| 필드별 NotificationPreference 행 | 필드 독립 계약의 이번 선택 | 전체JSON+version은 무관 필드충돌; 고정컬럼+필드version 대안도 가능 | 허용 key/type 제약, 두필드 실패·동시성. 범용 EAV 금지 |
| 전문 receipt 우선+제한적 mutation_receipt | API G-C/G-V 구체화 | 모든 HTTP요청 저장 비용 회피; 자연unique만으로 증가/삭제이력 보호 불충분 | 재전송·새의도·키충돌·삭제후재추가/미도착옛명령 |
| 관계 비활성 최소version·library 경계 | 삭제/재방문/응답유실 계약 구체화 | 물리삭제만하면 과거세대 정보 소실; 전량 이벤트로그 대신 최소경계 | A→B→A, 전체삭제 전/후 신규방문, 보존종료 뒤 안전거절 |
| NotificationTarget은 알림 typed필드 | 논리객체 병합 제안 | 독립수명 없는 target을 별도1:1행으로 만들 이유 부족 | Story/List/Response/identity 허용target·current접근 |
| FriendLinkGrant 저장 | 기존 실제발급 요구의 이번 선택 | 서명토큰만보다 결과재확인/자격추적이 쉬움; 토큰 보관/조회비용 발생 | 도메인·보안·중복발급·TTL/회수 요구가 실제 필요할 때 제품경계 검토 |
| cursor 기본·선택적 outbox·조건부음원/측정 | 이번 기술 기준 | offset/동기처리/온디바이스 엔진도 맥락별 대안 | 데이터변경 페이지·외부결과유실·엔진 선택 이후 후보 조정 |
| 입력 오류400 | API 윤곽400/422 선택지의 기술 확정 | 두검증코드 혼용 없이 FE 분기 단순화;422대안 비용 기록 | API별 code/field detail과 FE 변환 검증 |

<a id="providers"></a>

## 공식 확인·실제 설정·제품 결정의 구분

2026-12-03 문서 확인: [Supabase JWT](https://supabase.com/docs/guides/auth/jwts)는 sub/서명 검증 경계를, [Data API 보안](https://supabase.com/docs/guides/api/securing-your-api)은 노출 schema·grant/RLS·Data API 끄기 경계를, [Storage 접근제어](https://supabase.com/docs/guides/storage/security/access-control)는 별도 정책과 서버 service key의 RLS 우회 특성을 확인하는 데 사용했다. 이는 우리 테이블 설계를 공급자가 요구한다는 뜻도, 실제 설정을 확인했다는 뜻도 아니다. PostgreSQL 공식 자료는 위 시간/트랜잭션 원칙에 한해 확인했으며 운영 버전/확장 지원은 미확인이다.

공통 기준 작성 당시에는 Apple/Google의 E03/E04 경계만 조사했다. 2026-12-04 영역4에서 JWS·RTDN·ack·복원·계정결속·복수 구독과 미디어 공급자 공식 자료를 [추가 대조](DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md)했다. 실제 상품/판매값과 공급자 설정·실행은 미검증이다. T03/T06의 설계 해결분과 MM-P01·CA-P03·MM-U01·실제 환경 잔여는 [영역4 판정](DB_API_DETAIL/MEMBERSHIP_MEDIA.md#open-items)을 따른다. push/email·딥링크 실제 운영 설정은 별도 후속이다.

**2026-12-03 공통 구성 검토 당시에는 재현 동작을 정의하기 위한 추가 사용자 결정을 발견하지 않았다.** 이후2026-12-04 계정 상세에서 U01~03을 사용자 결정 대기로 분류했으나, 같은 날 후속 검토에서 현 FE·공식 Medium·Supabase 근거로 그 분류를 정정했다. Facebook 로그인 연결·현 FE의 이름 부재 오류·미가입 이메일 Login 자동 생성 금지가 현재 기준이다. 최신 Medium 이름 입력 화면과의 차이 및 P01 기술 상세·실제 환경 제한은 [현재 계정 목록](DB_API_DETAIL/ACCOUNT.md#open-items)과 [상세 검토 상태](../../TODO/DB_API_DETAIL_CHECKLIST.md)를 따른다. 이를 계정 전체 구현 준비 완료라는 뜻으로 적용하지 않는다. 자료에 없는 운영값(실제 상품/가격·연락처/도메인)은 담당자/사용자 확인이 필요하며 임의 값으로 출시하지 않는다. 보존기간·계정통합·FriendLink 만료/회수·오프라인 유예·측정 인정 기준 등이 사용자 권리/동작을 바꾸는 결정을 요구하게 되면 근거와 선택지/영향을 제시한다. 아직 필요성이 입증되지 않은 새 제품 정책 질문을 필수 작업으로 만들지 않는다. 구현수단 선택은 아래 기술 상세 과제로 구분한다.

<a id="handoff"></a>

## 다음 영역별 상세 설계 순서

| 순서 | 함께 설계할 DB와 API | 이번 이후 완료시킬 것 |
| --- | --- | --- |
| 1 | 계정·프로필·온보딩·설정·인증연결 | 실제 타입/길이/필수·Auth FK/초기화, JWT/identity mapping, version·400오류·계정세대·JSON. T01/T08 |
| 2 | 카탈로그·문서·초안·발행·이미지 | revision/본문표현·참조·Publication자격·업로드/hold, 발행receipt·원자성·자산수명. T02/T07 |
| 3 | 목록·개인강조/이력·관계·토론·신고·탐색·공유 | 순서/version·삭제/Undo·tombstone·typed FK·입력범위·공개철회/현재접근. T04 |
| 4 | 멤버십·구독·거래·미디어혜택 | 실제 공급자 상품/검증·복원/역순/환불/복수구독, grant·음원/오프라인 근거. T03/T06/T07 |
| 5 | 알림·기기·Digest·통계 | 영역3 조회 인계·발송·등록세대·측정정의·집계완료·SYS02 채택·측정 receipt 조건부·정확한null/수치. [영역5 상세](DB_API_DETAIL/NOTIFICATIONS_STATS.md)에서 T05/T08 기술 경계 구체화 |
| 6 | 전체 DDL/OpenAPI 대조·검증 | 전체 참조/제약/인덱스·최종JSON/error·호환/동시성·실제PG 검사. 이후 사용자 진행표6번 전체 상세설계 검토로 이동 |

각 영역은 DB만 모두 고정한 뒤 API를 테이블 노출 형태로 맞추지 않고 함께 작성·즉시 검토한다. 다른 영역 영향이 나오면 이전 항목을 다시 연다. 고정된3차 횟수로 종료하지 않는다. 이번 완료 판정과 남은 한계는 [체크리스트](../../TODO/DB_API_FOUNDATION_CHECKLIST.md#review-evidence)를 따른다.

추가 검토(2026-12-03): 알림 행위자·토픽 공유·HTTP/내부 저장 연결·파일 정리 경합·Friend Link 결과 복구·통계 재집계 범위를 보완했다. [발견과 재검토 근거](../../TODO/DB_API_FOUNDATION_CHECKLIST.md#recheck-20261203)를 따르며 전체 상세 설계 완료를 의미하지 않는다.

반복 검토2(2026-12-03): 편집 documentVersion/서버 저장 version 분리와 명령 fingerprint의 대상·기대 세대 결속을 보완했다. [보완 후 최종 대조](../../TODO/DB_API_FOUNDATION_CHECKLIST.md#recheck-20261203-2)에서 확인한 범위의 추가 보완사항은0건이며, 영역별 DB·API 상세 설계·실제 실행 검증은 후속이다.
