# 전체 API 윤곽

**5단계 통합 인계 — 2026-12-05:** [전체 DDL·OpenAPI](DB_API_INTEGRATION.md)에 기존115개 후보를 통합했다. SET-002의 이메일 설정→NOT004/005 추적만 보완했으며 endpoint·4단계 적합78/조건부2 및 API112/3 판정은 유지한다. 현재 다음 작업은 [통합본의 조건부·실행 잔여 검토](../../TODO/DB_API_INTEGRATION_CHECKLIST.md#remaining)다. 아래 이전 인계의 상세 설계 재검토/통합 미착수는 그 시점의 기록이다.

**4단계 전체 재검토 — 2026-12-05:** 입력 HEAD `bd349bc`, 최신 1~3단계와 FE·보관 medium을 기준으로 80개 요구·115개 HTTP 후보·비HTTP 6개/내부 5개 경계를 다시 대조했다. 작성/대조 수행 80/80·윤곽 적합 78/80이며, 통계 STATS-001/002와 STA-001~003은 인정/중복/집계 완료 계약이 조건부다. 최신 판정·근거·5단계 재검토 순서는 [이번 기록](../../TODO/API_OUTLINE_CHECKLIST.md#recheck-20261205)을 따른다. 아래 과거 단계 완료 수치·당시 다음 순서는 이력이며 이번에 다른 단계의 잔여를 완료로 바꾸지 않았다.

**영역5 현재 진척 — 2026-12-04:** [알림·발송·통계](DB_API_DETAIL/NOTIFICATIONS_STATS.md)의 상세 문서6개·테이블14개(조건부2 포함)·HTTP13개를 작성하고 별도 검토했다. 작성24/24·계약 대조19/24·조건부5행, 품질9/9·규칙23/23(비대상2)이며 실제 실행 검증은 별도다. 현재 유효 저장 후보70개(기본68·조건부2)·조회7개, HTTP115개(조건부 STA003 포함). 작성/검토 판정·잔여는 [영역5 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음은 미확정 영향 정리와 전체 DDL/OpenAPI 통합 준비다. Facebook/P01 제외 및 MM-P01·CA-P03·MM-U01은 유지한다. 실제 연결·발송·제품 변경·전체 설계 완료가 아니다. 아래 영역1~4의 현재/다음/집계는 당시 이력이다.

**영역4 상세 작성·문서 검토 — 2026-12-04:** [결제·구독·혜택·미디어](DB_API_DETAIL/MEMBERSHIP_MEDIA.md)에 11개 테이블·14개 기존 API와 기기 저장/혜택 경계를 작성·대조했다. 작성20/20·계약 검토17/20이며 공급자/판매 설정의 조건부3행을 구분한다. 현재 판정·조건부 계약·검토 근거는 [영역4 체크리스트](../../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress)가 원본이다. 서비스10단계의5 진행 중이며 다음 영역은 알림·발송·통계다. Facebook/P01 제외 유지. 실제 Supabase/스토어/기기 연동·전체 DDL/OpenAPI·커밋은 수행하지 않았다. 아래 이전 시점의 현재/다음 표현은 당시 기록이다.

**최신 범위 변경 — 2026-12-04:** [사용자 결정으로 Facebook 전체 제외](../PROJECT_SCOPE.md#facebook-excluded-20261204). 가입·로그인·설정 연결/해제와 전용 공급자 연동을 제외하며 계정 P01은 범위 제외로 종결(N/A)한다. API-ACC-011~013·DB-ACC-06/07·ExternalConnection은 보관 전용이고 구현 대상이 아니다. 아래 Facebook/P01 잔여 설명·종전 집계는 변경 전 기록으로만 읽는다. 계정 정보·이메일 수신·차단·로그아웃과 CA-P03 잔여는 유지한다. 제품 코드의 Facebook 제거는 후속 구현이다.

**현재 설계 진척 — 2026-12-04:** [목록·소통·탐색·공유](DB_API_DETAIL/LIBRARY_COMMUNITY.md)의 20개 테이블·61개 API와 기기 공유 경계를 작성·검토했다. 기능 체크62/62·공통 품질9/9·적용 규칙23/23(비대상2)이며 실제 실행 검증과 구분한다. [작성·검토 기록](../../TODO/DB_API_DETAIL_CHECKLIST.md#library-community-progress)이 최신 판정 원본이다. 계정 P01은 Facebook 제외로 종결했고 남은 계정 메뉴 계약은 재대조했다. 콘텐츠16/17·Unsplash 영속 오프라인 CA-P03 및 실제 연동 검증은 별도 잔여다. 현재 서비스10단계의5 내부 영역3이며 모바일 재현7단계와 구분한다. 다음은 결제·구독·혜택·미디어 상세 설계다. 전체 DB/API·통합 DDL/OpenAPI·실제 연동은 미완료이며 아래 이전 시점의 기록은 당시 이력이다.

최초 작성 이력: 2026-12-03 · 당시 기준 코드/문서 HEAD: `49751cb` · 상태: **API 윤곽 작성·문서 대조 검토 완료**

[요구사항](REQUIREMENTS.md) · [기능 명세](FUNCTIONAL_SPEC.md) · [데이터 관계](DATA_MODEL.md) · [작성·검토 체크리스트](../../TODO/API_OUTLINE_CHECKLIST.md) · [양방향 대조](API_OUTLINE/TRACEABILITY.md)

기존 상세 설계 입구(다음 작업은 최신 입력에 대한 재검토): [공통 기준·전체 테이블 구성](DB_API_FOUNDATION.md) · [체크리스트](../../TODO/DB_API_FOUNDATION_CHECKLIST.md). 전체 컬럼·최종JSON·DDL/OpenAPI는 미완료다. 아래 윤곽의 선택지는 후속 기준과 함께 읽는다.

<a id="scope"></a>

## 범위와 상태

현재 FE·보관 Medium의 전체 재현 범위이며 멤버십·구독·결제·혜택을 포함한다. 71개 기능과 9개 공통 요구를 **API 후보 또는 서버 API가 필요 없는 경계**에 연결한다. API는 요구사항과 1:1이 아니다. 동일 본문·프로필·목록·관계·구독 API를 여러 화면이 사용한다.

아래 method/path·ID·분할은 우리 서비스의 **설계 초안**이다. Medium 내부 API를 알아낸 결과가 아니며 실행 서버가 있다는 뜻도 아니다. 경로의 `/v1`도 호환성 검토를 위한 초안이다. 분할 후보는 구현 adapter에 따라 합치거나 없앨 수 있다. 이러한 분할 선택과 통계 인정/완료 근거의 조건부 판정은 구분한다. 현재 서버 음원 선택은 유지하며 실제 공급자 매핑 확인은 별도다. 물리 테이블·DDL·최종 OpenAPI·전체 DTO·제품 코드·배포·Git 커밋은 이번 작업에 포함하지 않는다.

제품 동작은 [기능 명세](FUNCTIONAL_SPEC.md), 논리 관계는 [DATA_MODEL](DATA_MODEL.md)이 원본이다. 이 문서는 그 사이의 조회·명령 계약을 소유하고 진행/발견 기록은 TODO에만 남긴다. 서로 다른 초안을 중복 생성하지 않는다.

현재 **115개 HTTP 작업 후보**(영역5 NOT010 추가; 이전117개에서 Facebook 전용3개 제외한114개가 직전 기준; 최초116개 이력 보존)이며 공급자 수신 2개·조건부 후보를 포함한다. 구현 endpoint 개수 확정이 아니다. 앱 호출 후보 113개와 공급자 수신 2개이며, 윤곽 적합 112개·통계 조건부 3개(STA-001~003)다. STA-003은 수집 방식에 따라 존재 자체도 조건부이고, STA-001/002는 필요한 조회이나 인정/집계 결과의 정확성이 조건부다. 적합은 이 단계의 책임/사용자 동작/추적 계약 판정이며 외부 공급자·최종 상세·실행 잔여 완료가 아니다.

| 상세 문서 | 후보 수 |
| --- | --- |
| [계정·프로필·온보딩·표시 설정](API_OUTLINE/ACCOUNT.md) | 10(ACC-011~013은 제외·보관) |
| [탐색·카탈로그·공개 신원](API_OUTLINE/DISCOVERY.md) | 13 |
| [본문·초안·발행·이미지](API_OUTLINE/CONTENT_ASSETS.md) | 17 |
| [개인·공개 목록·하이라이트·읽기 기록](API_OUTLINE/LIBRARY.md) | 23 |
| [관계·개인 표시 제어·박수·토론·신고](API_OUTLINE/COMMUNITY.md) | 22 |
| [구매·구독·혜택·듣기·오프라인·공유](API_OUTLINE/MEMBERSHIP_MEDIA.md) | 17 |
| [알림·기기 등록·Digest·작성자 통계](API_OUTLINE/NOTIFICATIONS_STATS.md) | 13 |


[API가 필요 없는 행동·인증/OS/외부 책임·내부 처리](API_OUTLINE/BOUNDARIES.md)도 전체 범위의 일부다. Web 6개 페이지·언어/테마·mailto, 편집 Undo/Redo, 재생 제어, 공유 캡처, OS 권한/아이콘에는 별도의 업무 API를 강제하지 않는다. 단, 대상 읽기 권한·회원 자격·최종 저장은 해당 서버 계약을 사용한다.

<a id="rules"></a>

## 모든 후보가 함께 따르는 계약

각 후보의 아래 규칙 참조는 설명 생략이 아니라 공통 계약 적용이다. 개별 항목은 변경 데이터·예외·동시성·외부 효과를 추가로 명시한다. 아직 수치를 정하지 않은 제한/보존/시간 정책은 해당 T항목의 상세 설계 미완료이며 무제한 허용을 뜻하지 않는다.

| 코드 | 공통 계약 |
| --- | --- |
| G-R | 조회는 원본 상태를 변경하지 않는다. 로딩/빈 결과/접근 불가/일시 실패를 구분하고 같은 조건으로 재시도한다. 취소·뒤로·비활성·계정/대상 전환 후 늦은 결과는 새 화면에 반영하지 않는다. 재진입은 기능 명세의 캐시/재조회 조건을 따른다. 알림함의 단순 재진입은 기존 세션 상태 유지 예외다. |
| G-C | 변경은 주체+명령 종류+충돌하지 않는 operationId와 고정 payload로 식별한다. 재전송은 같은 ID, 새 의도는 새 ID. 다른 payload의 키 재사용은 충돌, 처리 중 중복과 완료 후 재전송을 구분한다. 확정 결과 재확인과 현재 상태 재조회도 구분한다. set boolean을 재시도마다 반전하지 않는다. 자연 unique만으로 충분한 set에는 범용 명령 테이블을 강제하지 않지만 후속 반대 의도를 낡은 재전송으로 뒤집어서는 안 된다. |
| G-V | 조건부 쓰기의 기대 version/세대와 현재 상태를 비교하고 충돌이면 최신 자료+사용자 의도를 대조한다. 화면 revision·명령 counter·저장 version·본문 contentVersion은 같은 값이 아니다. stale save나 늦은 삭제로 최신 값/종결 자원을 되살리지 않는다. version 전달 위치·409 응답·lock/unique는 상세 설계에서 함께 정한다. |
| G-X | 외부 요청과 DB 확정을 분리한다. timeout/창 닫기/앱 종료는 외부 취소 증거가 아니다. 결과 불명은 같은 작업/거래 조회·증거 재검증으로 확인한다. 검증한 결과의 DB 확정과 후속 재처리 근거를 연결하고 미확정 결과를 성공으로 표시하지 않는다. 외부 호출을 DB lock을 오래 쥔 채 실행하지 않는다. |
| G-L | 조회 권한은 모든 페이지·count·파일·캐시에 동일 적용. cursor는 사용자/필터/정렬/version에 결속하고 인증 근거로 사용하지 않는다. 잘못된 cursor·빈 목록·마지막 페이지·데이터 변경 중 페이지 경계를 계약화한다. 현재 FE 페이지8/최근500 같은 로컬 상수는 서버 한도/보존 정책으로 복제하지 않는다. 확정 정렬에 임의 tie-breaker를 추가하지 않고 미정 항목은 T04/T05로 남긴다. |

미제출 Cancel은 쓰기 없음, 제출 후 Close는 확정 취소가 아니다. 목록 항목 Undo·Show less Undo·박수 내 기여 Undo는 각각 별도 의미의 보상 명령이며 범용 rollback endpoint를 만들지 않는다. 서버가 실행하지 않았음을 확인하지 못하면 무작정 새 명령으로 재시도하지 않는다. 클라이언트 실패 표시만으로 서버 데이터를 원복하지 않는다.

진입점마다 대상 ID를 직접 신뢰하지 않는다. 검증된 Supabase access token의 subject에서 AppUser를 찾고 application이 소유권·현재 접근·혜택을 검사한다. 공개 조회에서 로그인 신원을 사용하는 경우 잘못된 토큰을 조용히 guest로 바꾸어 차단을 우회하지 않는다. 개별 authorId/ownerId는 대상 정보이며 행위자 인증 대체값이 아니다. 공개 프로필·읽기와 개인 변경 권한을 분리한다.

HTTP 초안은 인증 문제 `401`, 인증 후 권한 부족 `403`, 존재 은닉이 필요한 개인 자원 `404` 선택, 상태/버전/명령 충돌 `409`, 입력 검증 `400` 또는 `422` 중 상세 계약에서 통일한다. 공급자 실패/제한/일시 장애는 안정적인 code와 재시도 가능성을 별도 제공한다. 오류 기본안은 `code/message/requestId`; 원시 오류·SQL·토큰·서명 URL·구매 증거를 노출하지 않는다. 정확한 success/error JSON·필수/null/생략·최대값·상태 코드 확정은 다음 상세 설계의 완료 조건이다.

후속 [BASE-04](DB_API_FOUNDATION.md#base-04)에서 일반 입력 검증은400으로 통일하는 기술안을 선택했다. 위400/422는 윤곽 작성 당시 선택지이며 API별 최종 오류JSON·code는 아직 상세화 전이다.

요청/응답은 camelCase DTO, 시각은 의미를 밝힌 ISO 8601 UTC를 기본으로 한다. ID는 opaque 값이며 로컬 `reading-list`, `owned:…`, `membership-1`, 숫자 commandId를 무검증 영속 키로 사용하지 않는다. 한국어 이름의 코드 포인트와 댓글/검색/인증 입력의 UTF-16 길이를 섞지 않는다. 허용 enum·문서 schema·URL scheme·외부 파일 출처를 검증하며 entity/proxy/provider SDK 객체를 직접 노출하지 않는다.

<a id="quality"></a>

## 공통 품질 요구의 API 연결

| 요구 | 적용 API·경계 | 이번 윤곽의 검토 기준 / 상세 설계 증거 |
| --- | --- | --- |
| [NFR-001](FUNCTIONAL_SPEC/COMMON.md#nfr-001) | 모든 앱 API; MEM-008/009는 공급자 인증 별도 | A/B 소유권·공개/Unlisted/private·차단·Member/Friend 실행 권한. 서버 권한 거부 계약 테스트는 후속. |
| [NFR-002](FUNCTIONAL_SPEC/COMMON.md#nfr-002) | 모든 변경; ACC-004/008/010, NOT-005, CNT-005/006, LIB-008~012, N02/N05 | 부모 Save/즉시 저장/필드별 저장/로컬 선택/설치 상태를 구분. source 전체 snapshot을 서버 정책으로 복사하지 않음. |
| [NFR-003](FUNCTIONAL_SPEC/COMMON.md#nfr-003) | 모든 변경·외부 결과; CNT-006/007, MEM-003~009, LIB-009/010/020~022, COM-009/021/022 | G-C/G-V/G-X, payload 고정·응답 유실·경합·옛 결과·중복 거래. 실제 concurrent/rollback 검증은 후속. |
| [NFR-004](FUNCTIONAL_SPEC/COMMON.md#nfr-004) | 모든 조회/변경·N01~N05 | 로딩/빈/실패/Cancel/뒤로/재진입/Retry를 기능별로 보존. 화면이 닫혔다고 외부 결과를 취소하지 않음. |
| [NFR-005](FUNCTIONAL_SPEC/COMMON.md#nfr-005) | CNT-001~007, AST-001~007, LIB-016~018, COM-014/015, MED-004/005, SHR-001~003 | 본문 표현 version/UTF-16·사진/멘션 참조·임시 파일 보유·확정 참조·캐시 완전성. 실제 native 선택/파일 검증은 후속. |
| [NFR-006](FUNCTIONAL_SPEC/COMMON.md#nfr-006) | AST, MED, MEM, SHR, NOT-006/007/010, N01/N03/N04/N05 | iOS/Android/브라우저 지원·거부·미지원·실제 결과. 화면 접근성/포커스는 FE 책임, 공급자/OS 실기기 검증과 문서 검토 구분. |
| [NFR-007](FUNCTIONAL_SPEC/COMMON.md#nfr-007) | 모든 API·내부 INT-01~05 | requestId·업무/operation ID·version·결과 단계로 추적. 인증/메일/내용/신고/결제 증거/토큰/서명URL 로그 최소화, 접근 제한·보존 T08. |
| [NFR-008](FUNCTIONAL_SPEC/COMMON.md#nfr-008) | 모든 API, 특히 DIS/LIB/COM 목록·MEM/AST 외부 처리 | G-L·페이지/본문/업로드 크기·rate limit·지원 모바일 버전·enum/필드 호환·복구. 숫자/성능 목표·migration·부하 검증은 T08. |
| [NFR-009](FUNCTIONAL_SPEC/COMMON.md#nfr-009) | 전 후보·TRACEABILITY·TODO | 기능 명세/FE mock/보관 자료/공식 문서/실제 설정/실제 실행을 다른 근거로 기록. 문서 체크 완료는 구현·결제·스토어·실기기 완료가 아님. |

모든 후보는 이 9개 공통 검토를 적용하고, 상세 문서에는 직접 연관 NFR도 덧붙인다. 별도 품질 API를 생성하지 않는다.

<a id="consistency"></a>

## 책임·함께 확정할 범위

[Backend 계층/모듈](../SOFTWARE_AGENT/BACKEND_AGENT/README.md) · [트랜잭션](../SOFTWARE_AGENT/BACKEND_AGENT/TRANSACTION.md) · [DB](../SOFTWARE_AGENT/DB_AGENT/README.md) · [Supabase](../SOFTWARE_AGENT/DB_AGENT/SUPABASE_SETUP.md) · [API 규칙](../SOFTWARE_AGENT/COMMON/API_CONTRACT.md) · [공통](../SOFTWARE_AGENT/COMMON/ENGINEERING_RULES.md)

Kotlin/Spring 단일 배포의 논리 책임 분리를 기본으로 한다. api→application→소유 데이터/공개 query로 연결하며 다른 모듈의 repository/entity를 직접 수정하지 않는다. DATA_MODEL의 account/content/assets/library/community/membership/sharing/notification/analytics 책임을 사용하고 실제 패키지·테이블 분할은 이후 확정한다. 단일 서버라고 외부 Auth/스토어/Storage까지 하나의 DB 트랜잭션으로 만들지 않는다.

| 유스케이스 | 함께 확정하거나 순서를 지킬 효과 | 실패·경합 처리 |
| --- | --- | --- |
| 앱 초기화 | 같은 authSubject→AppUser/Profile 한 번 | Auth 성공 후 앱 DB 실패만 재시도. guest 설정 자동 이관 정책 추가 없음. |
| 온보딩 | topic Follow 성공분→3개 이상 유효 상태→진행 전이 | 각 Follow 성공은 보존, 진행 실패만 재시도. OS 선택과 실제 권한 분리. |
| 프로필/초안 | 소유 문서·옵션·확정 사진/멘션 참조·version | assets의 투영은 원본 참조와 일치, 파일 준비 실패 기존 문서 보존. |
| 발행 | PublishedRevision/Story·PublishReceipt·Draft 종결 | 같은 발행 결과, 늦은 save 금지. 파일 준비/Publication 작성권 재검증. |
| Save to/항목 Undo | 목록별 소속·메모·순서·제거 근거 | 목록 간 성공 보존, 복구 근거와 현재 구성 재검증. |
| 목록 private/삭제 | 원본 접근 철회·SavedList 효력 종료 | public 재전환에 저장 자동 부활 없음. 비동기 정리 지연도 접근 허용 근거 아님. |
| Unfollow/신고 | Unfollow+작가 수신 off; 신고+선택 Block | 분리 접수 성공 금지, 후일 Unblock 뒤 옛 신고 재전송이 재차단하지 않음. |
| 응답/관리 | 현재 토론/조상/소유 조건과 응답 변경 | 숨김≠삭제, closed의 작성/편집 제한, 삭제 자리/타인 답글 보존. |
| 구독 | 검증된 거래·구독·자격·적용 결과 | 외부 승인과 DB 반영 분리, 역순/중복/누락 재동기화. |
| 알림/등록 | 대상 검사→이동→읽음; 설치 현재 수신자 세대 | 읽음 실패만 Retry, A의 늦은 해제가 B 등록을 지우지 않음. |
| 이력/통계 | 개인 방문/삭제는 별도, 측정/집계는 analytics | 삭제 전 방문 재전송과 삭제 후 새 방문 구분; 조회로 Reads 생성 없음. |

추가 비교: 화면별 endpoint 전체 복제 대신 공통 자원 조회/명령을 재사용한다. 복합 화면은 FE 조합을 기본으로 하며 실제 왕복/N+1 비용이 확인되면 읽기 전용 projection을 추가한다. typed target 범용 URL은 DTO 편의일 뿐 FK/XOR 검증을 생략하지 않는다. 모든 비동기 작업에 범용 job 테이블을 강제하지 않고 실제 외부 준비/결과 유실 경로에 한해 상태 조회 후보를 둔다.

<a id="providers"></a>

## 외부 계약 확인 범위

2026-12-03 공식 문서를 조회해 아래 경계를 확인했다. **프로젝트 설정·실제 상품·실거래·토큰·운영 URL을 확인한 것은 아니다.** 아래의 미확인 사항은 각 API에서도 T항목으로 연결한다.

| 근거 | 이번 확인 | 아직 확인하지 않은 사항 |
| --- | --- | --- |
| E01 [Supabase JWT](https://supabase.com/docs/guides/auth/jwts), [passwordless email](https://supabase.com/docs/guides/auth/auth-email-passwordless) | sub/서명 검증 및 토큰 경계, 이메일 요청의 OTP/링크 방식은 템플릿·설정과 연결됨 | 실제 서명키/issuer/audience·가입/로그인 공급자 활성화·6자리 UI와 템플릿·만료/재전송·세션 정책(Facebook/P01은 후속 범위 제외) |
| E02 [Storage 접근 제어](https://supabase.com/docs/guides/storage/security/access-control) | 파일 접근 제어에 Storage 정책/권한 경계 필요 | 실제 bucket/public 여부·RLS·서명 URL·업로드 제한·파일 검증/고아 정리·service key 사용 경로 |
| E03 [App Store Server Notifications](https://developer.apple.com/documentation/appstoreservernotifications) | 서버 통지와 HTTPS 수신 URL, 환경별 설정 및 V2 경계 확인 | 실제 구독 상품·가격·구매 증거/JWS 검증·이벤트별 필드·재전송 응답·finish·플랜 변경 효력/환불/복원 |
| E04 [Play Billing 보안](https://developer.android.com/google/play/billing/security), [RTDN](https://developer.android.com/google/play/billing/rtdn-reference) | 서버 구매 검증·pending 자격 금지, RTDN 후 Developer API로 현재 구매 상태 확인, messageId 중복 경계 | 실제 상품/offer·계정 binding·API 버전·Pub/Sub 인증/ack·구독 변경·환불/복원·acknowledgement 재처리 |
| E05 일부 공식 확인/설정 미검증 | 영역2/4에서 Unsplash·Storage·음성 후보 공식 자료를 대조. 실제15음성/긴 본문 매핑 MM-P01·Unsplash 영속 보관 CA-P03 잔여. APNs/FCM/이메일/운영 도메인은 후속 | [현재 공급자 근거](DB_API_DETAIL/MEMBERSHIP_MEDIA/PROVIDERS.md). 문서 확인은 실제 계정 설정·합성·파일 저장·전송 성공이 아님 |

공식 설명으로 내부 테이블/우리 실제 인증 설정을 추정하지 않는다. iOS/Android 경로 후보가 있다는 이유로 플랫폼 심사·결제 정책 검증을 끝냈다고 표시하지 않는다.

<a id="handoff"></a>

## 상세 설계로 넘길 항목과 제품 결정의 구분

T01~T09는 [요구사항에서 이어진 기술 인계](FUNCTIONAL_SPEC/COMMON.md#design-handoff)다. API 윤곽 작성 중 발견한 누락은 이미 후보에 반영하고, 아래의 구현 선택/운영값은 상세 설계 과제로 남긴다. **윤곽 완성과 구현 기준 확정은 다른 상태**다.

| 항목 | 상세 설계에서 닫을 계약 | 영향 |
| --- | --- | --- |
| T01 | Auth 공급자·OTP/세션·앱 bootstrap·로그아웃/기기 해제·현재 세대 복구 순서. Facebook/P01 제외 | ACC, N01, NOT-006/007/010 |
| T02 | 문서 schema/길이/URL·본문 표현/선택·버전·발행 영수증·Publication 권한·파일 준비/검증/임시 참조 | CNT/AST, ACC-004, LIB-017, COM-014, SHR |
| T03 | [영역4 설계 반영](DB_API_DETAIL/MEMBERSHIP_MEDIA.md#purchase-lifecycle): binding·거래/구독/복원·검증/순서·ack/finish·합집합. 실제 판매값/Google 변경 설정 MM-U01·실행 MM-E02는 잔여 | MEM 전체·혜택 API |
| T04 | typed target FK/XOR·목록 순서/Undo 증거·소속/북마크 집계·토론·반응·신고·이력 삭제 경계·정규화 | LIB/COM/DIS의 개인 상태 |
| T05 | 검색/추천/관련 글/관계 목록의 운영 순위·페이지·알림 읽음 증거·기기 세대·발송/편성. 통계의 공개 5초/30초·사용자/일 정의 채택 후 실제 식별/시간 누적/중복 키·일 경계·합산 조건·완료 근거/재집계는 [조건부](API_OUTLINE/NOTIFICATIONS_STATS.md#stats-contract) | DIS/NOT/STA·INT-01/03/05 |
| T06 | [영역4 설계 반영](DB_API_DETAIL/MEMBERSHIP_MEDIA/API_MEDIA.md): 서버 음원·기기 완전성/서명 자격·재조정/정리. 실제15음성/대형 합성 MM-P01·Unsplash CA-P03·실기기 MM-E03은 잔여 | MED/AST·N03/N05 |
| T07 | 도메인·딥링크/fallback·일반 주소·Friend Link 증거/검증·구절 매핑 | SHR |
| T08 | PK/FK/unique/check/index·명령 키/보존·lock/transaction·DTO/null/단위/HTTP/오류·숫자 한도·관측/호환/복구·migration·앱 소유 테이블/컬럼/뷰의 한글 한 줄 주석 및 실제 PostgreSQL 검증 | 전 API·DB 상세 설계 |
| T09 | 운영자/문의·Help/정책/스토어 실제 URL·공개 문구와 서비스 상태 정합성 | Web·N03/N04·외부 출시 설정 |

현재 자료에서 API 후보를 나누기 위해 새로 확정해야 하는 **추가 제품 정책은 발견하지 않았다**. 미정 기술/운영값을 이미 결정됐다고 의미하지 않는다. 실제 공급자 제약 때문에 현재 UX가 불가능하거나 가격·권한·보존/오프라인 허용·Friend Link 수신 권리를 바꾸는 선택이 필요하면 그때 근거·대안·영향받는 요구를 제시하여 사용자 결정을 받는다. 임의 기간/산식/새 과금·새 관리 화면을 이번에 결정하지 않는다.

<a id="review"></a>

## 검토 및 다음 순서

2026-12-03 당시 116개 후보와 비API 경계에 요구80개를 연결했다. 초기 1~4차 기록에 이어 [사용자 요청 5차 추가 검토](../../TODO/API_OUTLINE_CHECKLIST.md#fifth-review)에서 공개 프로필 표시 정보·개인 강조 조회/재저장·검색 결과·추천 문맥의 4개 발견 묶음을 보완했다. 영향받는 API 요구13개·관계 요구6개를 다시 대조했고 마지막 의미 대조에서 추가 문제를 발견하지 않았다. 전체 후보의 입력·권한·결과·효과 및 요구→API/비API·API→기능/FE/논리 데이터 연결을 확인했다. 보관 Medium63개 흐름·FE27개 영역·C01~C72 연결도 유지한다. 기존 테스트 첫 실행의 1건 시간 초과와 단독 재실행 통과를 TODO에 함께 기록했다. 이미지 전수 재검사·실제 API/결제/OS 실행 검증은 이번 문서 검토가 아니다.

현재 다음 작업은 **5단계 기존 DB/API 상세 설계 재검토**다. [인계 순서](../../TODO/API_OUTLINE_CHECKLIST.md#handoff-20261205)에 따라 공통 기준과 영역1~5를 최신 입력에 대조하고 통계 조건부·공급자 잔여를 구분한다. 이번 판정은 전체 DDL/최종 OpenAPI 통합 착수·완료 판정이 아니다. 상세 계약이 달라지면 영향받은 요구/관계/API/검토를 다시 연다.
