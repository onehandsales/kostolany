# 알림·발송·통계 DB·API 상세 설계

**6사안 기술 보완 — 2026-12-05:** 영역5 저장16개(기존14+ANA06/07), API 수와 제품 동작은 유지한다. [조건부 기술 계약](CONDITIONAL_CONTRACTS.md)에서 새 내부 구조·실제 자료/실행 잔여를 구분한다. 기존 조건부 행을 완료로 변경하지 않는다.

기준일: 2026-12-04 · 최초 입력 HEAD `6058a43` · **2026-12-05 FE/보관 medium 기준 재검증·보완(계약 조건부5행 유지).** [전체 목차](../DB_API_DETAIL.md) · [진행·검토 원본](../../../TODO/DB_API_DETAIL_CHECKLIST.md#notifications-stats-progress)

현재 FE·보관 Medium의 전체 재현을 유지한다. Facebook 가입·로그인·설정 연결/해제와 계정 P01은 범위 제외로 종결했다. 이번 문서는 서비스10단계의5 내부 영역5이며 전체 상세 설계 완료·실제 연동 완료가 아니다. 이전 모바일7단계와 구분한다.

## 문서 구성

| 문서 | 소유 내용 |
| --- | --- |
| [DB](NOTIFICATIONS_STATS/DATABASE.md) | NOT8·ANA5·SYS02의 컬럼·제약·조회 인덱스 및 기존 SYS01 사용 |
| [알림·설정 API](NOTIFICATIONS_STATS/API_NOTIFICATIONS.md) | NOT001~010, 정상/실패 JSON·기기 연결·FE 변환 |
| [측정·통계](NOTIFICATIONS_STATS/ANALYTICS.md) | STA001~003, 인정 입력·완료범위·재집계·페이지 처리 |
| [발송·수명](NOTIFICATIONS_STATS/DELIVERY.md) | 사건 전달·외부 호출·중복·기기 세대·보존·장애 복구 |
| [공식 근거](NOTIFICATIONS_STATS/PROVIDERS.md) | 공급자 비교·출처·확인일·실제 검증 경계 |

<a id="scope"></a>

## 1. 범위·책임·저장 위치

| 소유자 | 책임·입력 | 저장·연결 |
| --- | --- | --- |
| notification | 수신자 알림함·읽음·17개 수신 선호·설치 수신 계정·Digest·발송 결과 | PostgreSQL NOT01~08. 알림 문구/미읽음은 현재 원본의 조회 결과 |
| analytics | 최소 측정 근거·인정 사실·글/UTC 날짜 집계·완료범위 | PostgreSQL ANA01~05. QRY05는 조회 계약이며 별도 원본 아님 |
| 공통 persistence | 제한된 명령 receipt·내구성 있는 후속 작업 | 기존 SYS01, 이번 채택 SYS02. command/consumer별 업무 판단은 소유 모듈 |
| account/Auth | JWT→AppUser, 활성 Auth session 확인·검증 이메일 조회 | 기존 account 공개 port와 Supabase Auth. 별도 이메일/사용자 원본 없음 |
| content/community/library | 현재 글·목록·토론·작성자 접근, 관계·차단·음소거·발행 사실 | 기존 public query/command port. 다른 모듈의 repository 직접 수정 금지 |
| membership | 검증된 자격 변화·공개 표시 | LC-H01/영역4 계약 유지. 검증 사건만 전달하며 자동 결제 알림·독서 측정 없음 |
| 앱·OS | 권한 확인/명시적 요청, 설치 비밀·세대, navigation·시트·스크롤·늦은 응답 차단 | OS 원본/기기 보안 저장소/화면 세션. 선호나 실제 전달 성공과 구분 |
| 외부 공급자 | push/email 접수·가능한 결과 조회 | 공급자 결과를 내부 상태로 변환. DB commit과 원자적이지 않음 |

서버는 OS 권한 팝업을 열거나 UI 이동 성공을 관찰하지 않는다. Stats 조회·알림 GET·읽음 저장·History·박수·다운로드·음원 준비를 Views/Reads 증가로 연결하지 않는다. 공유 카드에 본문 사진을 넣지 않으며 미디어·공유·멤버십 전체를 다시 설계하지 않는다.

<a id="choices"></a>

## 2. 기존 결정과 이번 기술 선택

| 선택 | 구분·이유 | 주요 대안·영향 |
| --- | --- | --- |
| 필드별 선호 행과 버전 | 기존 BASE 계약 구체화. 무관 필드 실패/성공 격리 | 전체 JSON version은 다른 필드 충돌을 유발. GET은 가상 기본값을 합성하며 쓰지 않음 |
| 읽음 전용 서명 증거 | 기술 선택. 대상 확인 후 이동했으나 저장만 실패한 흐름 보존 | 매 Retry마다 현재 대상 검사는 이미 이동한 삭제 대상의 읽음 복구를 막음. 증거는 원문 접근권이 아님 |
| 설치 비밀·단조 증가 세대·토큰 소유 확인 challenge | 기술 선택. A→B→A, 재설치, 토큰 중복 등록을 계정 ID 비교만으로 해결할 수 없음 | 기기 ID/토큰만 신뢰하면 과거 등록이 새 계정을 탈취. challenge는 데이터 메시지이고 수신 실패 시 등록 미완료 |
| NOT07 계정 알림 버전 | 기술 선택. 삽입/읽음과 페이지 경계를 같은 commit으로 식별 | 매 조회 전체 hash 계산은 비용 증가. 미읽음 숫자는 중복 원본으로 저장하지 않음 |
| SYS02 영속 작업 채택 | 기술 선택. commit 직후 프로세스 종료·발송 결과 유실 복구에 필요 | 메모리 이벤트/afterCommit만으로는 유실. PostgreSQL worker로 시작하며 Kafka/Redis 추가 없음 |
| Expo Push·Resend HTTP adapter | 기술 제안 채택, 실제 계약/계정 설정 아님 | 직접 APNs/FCM은 두 전송 경로 관리; Expo는 기존 Expo FE와 맞고 receipt 제공. 일반 SMTP만으로는 접수 유실 복구 계약이 부족함; Resend는 HTTP 및 공급자 전용 SMTP 헤더의 제한된 멱등 요청을 제공하므로 HTTP만 가능하다는 뜻은 아님. [비교·한계](NOTIFICATIONS_STATS/PROVIDERS.md) |
| 최소 인정 사실 ANA04와 세대별 집계 | 기술 선택. 입력 재전송과 서로 다른 입력의 같은 인정 중복을 분리 | raw 클릭 전량/History 재사용은 목적·삭제 수명이 다름. View 5초·Read 30초·공개 사용자/일 의미는 채택. 실제 식별·누적·중복 범위·완료 근거는 NS-U02 잔여 |
| 불변 집계 세대+단기 페이지 수명 | 기술 선택. 숫자 정렬 도중 갱신으로 중복/누락되는 문제 방지 | 매 페이지 최신 정렬은 불안정. 오래된 집계 세대는 캐시이고 원본 사실 보존과 구분 |

추가 구조는 NOT07(알림 목록 버전), NOT08(새 토큰 소유 확인), ANA04(중복 제거한 인정 사실), ANA05(집계 세대의 글 목록) 4개다. SYS02는 기존 조건부에서 채택, ANA03은 인정 정책 확정 전 조건부로 유지한다. API-NOT-010은 설치 현재 세대 복구용 GET으로 추가한다. 기존 12개 후보를 포함해 영역 HTTP13개이며 STA003의 수집 활성화는 조건부다.

<a id="contracts"></a>

## 3. 전송·권한·트랜잭션 공통 계약

[ACCOUNT 공통 계약](ACCOUNT.md#write-protocol)의 UUID·UTC 밀리초·안전 정수·64KiB 쓰기 상한·알 수 없는 필드 거절·WriteResult·오류 구조·동일 Auth session 재시도를 따른다. 실제 오류 JSON은 하위 API에 둔다. 모든 /me API는 JWT의 sub→활성 AppUser 본인, private/no-store다. 타인 ID는404, 미초기화409, 인증 오류401이며 잘못된 bearer를 guest로 낮추지 않는다. STA003의 guest 분기는 [측정 계약](NOTIFICATIONS_STATS/ANALYTICS.md#measurement)에 별도로 제한한다.

새 명령은 고정 operationId+정규 경로/행동/기대 버전/입력의 canonical SHA-256으로 식별한다. 완료 receipt는 현재 인증/소유권과 지문을 확인한 뒤 재응답하며 업무 효과를 다시 실행하지 않는다. 현재 값과 appliedVersion을 분리하고, 과거 성공을 현재 필드값으로 덮어쓰지 않는다. 미적용 오류는 DB 효과·receipt 없음이다. commandKind의 구체 값/결과 참조는 DB 문서에 둔다.

잠금 순서는 해당 **행위자 AppUser FOR NO KEY UPDATE → notification_account_state → field/notification 또는 installation → challenge → receipt/outbox**다. 설치 교체는 새 사용자만 잠그고 이전 사용자를 역순 잠그지 않는다. 여러 설치 토큰 연결을 교체하는 confirm은 관련 installation UUID 오름차순이다. 새 binding의 실제 대상 검사는 잠금 뒤 반복한다. 기기 행을 잠근 채 다른 계정 잠금을 기다리지 않는다.

업무 사건 producer는 자신의 기존 잠금/트랜잭션에서 SYS02만 추가하며 수신자의 AppUser를 잠그지 않는다. 소비자는 producer 잠금을 잡지 않는다. 접근 조회는 소유 모듈 읽기 포트의 같은 DB snapshot을 사용한다. 발송 직전 검사/claim과 설정 변경은 수신자 AppUser 잠금에 참여하되 **외부 네트워크는 commit 이후**다. 두 경계 사이 철회 한계는 [발송 계약](NOTIFICATIONS_STATS/DELIVERY.md#dispatch)에 명시한다.

DB lock 대기2초·명령 transaction5초, deadlock/serialization은 동일 명령 전체를 새 transaction에서 최대2회 재시도하는 초기 기술값이다. 외부 호출은 이 재시도 안에 넣지 않는다. GET 기본/최대 페이지20/100, cursor 최대4096 ASCII, 목록 snapshot 유효15분은 기술 자원 한도다. Digest 최근10개는 기존 제품 조회 계약이다. 소비자 요청 제한은 계정당 GET120회/분·쓰기60회/분, 설치등록10회/분이며 초기 부하 검증 뒤 조정한다. 429 Retry-After를 존중하고 무한 Retry 없음.

<a id="handoff"></a>

## 4. 영역 간 연결과 취소·재진입

| 연결 | 유지/이번 상세화 |
| --- | --- |
| ACCOUNT 로그아웃 | 유효 세션에서 NOT007 선행. 해제 실패는 별도로 기록하고 Auth revoke 자체를 무조건 막지 않음. revoke 성공 시 발송은 활성 session 검사로 차단. revoke 실패 시 화면 유지·현재 세션 재확인 후 **새 설치 세대**로 재등록; 과거 해제는 새 연결을 끊지 못함 |
| 온보딩 | enabled/skipped는 사용자의 당시 선택. OS granted·선호17개·실제 토큰 등록을 하나의 boolean으로 합치지 않음 |
| LC-H02 | eventId/발생시각/검증된 actor·typed target/원본 version만 전달. 수신자/발송 조건은 NS-U01 정책 계약이 필요하며 모든 버튼을 자동 알림으로 만들지 않음 |
| 영역4 검증 상태 | MembershipStateChanged의 verified sourceId/version만 받아 처리 근거를 남길 수 있음. 지원하는 알림 종류에 membership이 없으므로 임의 알림 행 생성 금지 |
| 콘텐츠·파일 | 현재 접근 포트로 글/목록/응답 검사. 알림/Digest에 철회된 제목·본문·사진 사본을 보관해 우회하지 않음. 알림 계정 사진은 현재 Profile 참조 |
| CA-T01/T08·CA-P02 | 사진 lease/GC·외부 사진 사용 기록의 결과 불명 복구 유지. 발송/측정/명령 보존에 사진24시간/7일/30일을 복사하지 않음 |
| 미디어/공유 | 다운로드/재생은 읽기 증거 아님. CA-P03·MM-P01·MM-U01은 독립 잔여로 유지 |

FE는 owner+Auth session_id+인증 revision+요청 세대를 캡처한다. 뒤로가기/화면 inactive는 navigation을 막지만 제출한 쓰기를 rollback하지 않는다. 같은 알림함 세션 재진입은 기존 상태, pull refresh/Retry/새 세션은 재조회다. 시트 Done 전 Cancel은 미제출 초안만 폐기한다. 제출 이후 닫기/timeout은 결과 불명일 수 있다. 앱 재실행으로 사라진 명령을 새 ID로 자동 재실행하지 않고 현재 원본부터 확인한다. 설치 세대/비밀만은 기기 보안 저장 adapter의 별도 지속 자료다.

<a id="open-items"></a>

## 5. 미해결 분류·완료 제한

**2026-12-05 검증 기준:** 현재 FE 코드·테스트와 보관 medium을 재현 원본으로 대조한다. 아래 NS-U01~03은 원본에서 확인하지 못한 범위이며 새로운 정책 선택을 일괄 요청하는 목록이 아니다. 기존 기능을 다시 미정으로 만들거나 조건부 체크를 올리기 위해 추천 알고리즘·시간·보존 일수를 추가하지 않는다. [이번 판정](#verification-20261205)과 [검토 기록](../../../TODO/DB_API_DETAIL_CHECKLIST.md#ns-verification-20261205)을 함께 따른다.

| ID·종류 | 근거·미완료 이유 | 영향·완료 조건 |
| --- | --- | --- |
| NS-T01 기술 해결 | 필드 독립 저장·목적지/읽음 분리·ABA/토큰 소유·내구 전달·집계 세대 계약 작성 | 문서 검토 범위. 실제 제약/경합/장애 주입은 E01~03 |
| NS-U01 제품 운영 정책 | FE/보관 자료에 알림 종류별 발생/수신자·자기 알림·묶음·tailored 선정·Digest 편성/발송 일정/시간대가 없음 | 타입·수신 선호/조회는 확정. 실제 생성/발송 활성화 전 근거 있는 정책 버전/적용 표 필요. 새 사용자 화면을 만들지 않음 |
| NS-U02 측정 정책 | FE는 주입 수치, 보관 캡처는 계산식 미확인. 현재 Medium 도움말을 과거 계약에 소급할 수 없음 | View/Read 인정·동일인/guest·중복 범위·늦은/offline 입력·자기 글·bot 처리의 적용 기준 필요. 정하지 않은 숫자로 인정/청구/정산하지 않음. STA003·ANA03/04 인정 분기 조건부 |
| NS-U03 보존·운영 정책 | 현재 UI에 알림/Digest 삭제 기간과 분석 원시/인정 근거 보존 기간이 없음 | 최소 표식/기술 캐시 정리는 설계. 개인정보가 있는 수집/발송 운영 전 보존/접근/영구 폐기·backup 범위 확정. 임의 TTL 또는 무기한 보관 승인 아님 |
| NS-P01 공급자·운영 설정 | Expo/Resend 기술안의 공식 계약 확인, 실제 서비스 계정/발신 도메인/전송 환경·한도 미설정 | 인증된 전송·발신자 검증·오류/멱등 창·quota·재설치 challenge 실제 확인. 새 공급자 승인/문의는 실행하지 않음 |
| NS-E01 실제 DB | Supabase 미연결, DDL/실행 미포함 | 격리 PG unique/FK/잠금/롤백·EXPLAIN·최소 role·집계 재구축/백업 복구 검증 |
| NS-E02 실제 모바일 | 원격 토큰·challenge·A→B→A·OS 백그라운드 미검증 | iOS/Android 실제 binary, 복귀·재설치·보안 저장 손상·중복/늦은 메시지·계정 개인정보 격리 |
| NS-E03 실제 공급자 | 실제 push/email 발송·도착/유실·결과 조회 미실행 | 공급자 접수/거부/불명·24시간 경계·토큰 무효/교체·철회 경합을 각각 검증 |

U항목은 **이번에 사용자에게 다시 결정받아야 하는 기존 재현 기능**을 뜻하지 않는다. 기존 자료에 없는 운영 정책만 분리한 것으로, 사용자가 즉시 답해야 문서 작업이 진행되는 구조가 아니다. 해결된 Facebook P01이나 기존 FE 기본값을 미확정으로 되돌리지 않는다. 기술 구조를 작성했다는 이유로 U항목의 검토 체크를 올리지 않는다.

다음은 전체 DDL/OpenAPI의 **통합 준비·확정 계약 부분 작성**으로 진행할 수 있다. 최종 전 범위 명세 동결/실제 수집·발송 활성화에는 NS-U01~03·NS-P01과 기존 영역 잔여의 영향 분기를 먼저 정리해야 한다. 이번에 전체 DDL/OpenAPI 또는 실행 검증을 수행하지 않는다.

<a id="verification-20261205"></a>

## 6. FE·보관 medium 기준 재검증 — 2026-12-05

현재 입력 HEAD `b930ef7`, 시작 작업 트리는 깨끗했다. 앞선 대화에서 설명된 DELIVERY/DATABASE 확장안(notification.plan·일정 slot·input_watermark 등)은 현재 파일/diff에 없으므로 되돌리거나 재적용하지 않았다. 이 검증은 현재 저장된6문서와 FE·medium 원본의 대조다. 앞서 제시했다가 철회한 tailored/Digest 추천 정책·5초/30초 채택 질문은 제품 결정 근거가 아니다.

### 요청한 여섯 분류의 판정

| 분류 | 확인 내용·조치 |
| --- | --- |
| FE/medium과 일치 | 알림5종·17개 선호/기본값·이동 후 읽음/읽음만 Retry·OS 권한 분리·두 빈도 독립·최근10호·현재 mute/block 필터·월간null/0·Lifetime 정렬/소유·계정/조회 세대는 유지. source/store/test와 보관5흐름을 대조 |
| 기존 근거의 누락 | STA003 visitId/sequence의 DB 보관, analytics의 중복 판정용 reader 범위 사용, analytics/notification 내부 producer, ANA05 소유 범위 표기 보완 |
| 충돌/과도한 해석 | 모든 push가 NOT03 notificationId를 요구하던 설명을 활동/Digest 참조로 분리. queued 필수 hash를 sending 때 처음 확정하던 순서 수정. unknown을 이유로 주소/본문 정리를 막던 해석 제거. 실제 재현 원본에 새 제품 정책을 추가하지 않음 |
| 필요한 내부 기술 설계 | 기존 수신자/event unique·필드 CAS·설치 generation/challenge·outbox·고정 집계 세대 유지. 위 누락은 기존 재시도/수신 기능을 성립시키는 최소 보완. 수신자 fan-out 재개·일정 중복 방지·수집 완료 근거는 아래 기술 잔여로 명시 |
| 자료만으로 확인 불가 | tailored 알고리즘, 실제 발생/반복 행동 묶음·수신자 전수, Digest 후보/글 수/시각·두 빈도 상호작용, View/Read 인정·guest/늦은 입력, 자료군별 보존 기간. 신규 정책으로 메우지 않음 |
| 실제 연동 후 확인 | PG 제약/동시성/부하·Auth session·기기 계정 전환/토큰·푸시/메일 응답 유실·공급자/백업 정리는 NS-P01/E01~03. 문서 검토나 FE mock 통과로 완료하지 않음 |

### 조건부5행의 미완료 원인과 영향

| 항목 | 원본에서 확인된 범위 | 기술 설계/검증 잔여 | 자료의 한계·현재 판정 |
| --- | --- | --- | --- |
| NS-F12 / U01 | types와 화면의 알림5종·17개 선택, fixture의 목적지, F06/F59의 행/토글 | 대량 수신자 집합의 고정·재개·현재 철회 검사 연결은 미완료. 기존 수신자/event unique는 재전송 방지이며 서로 다른 실제 행동의 묶음 규칙이 아님 | receive에 주입된 fixture는 실제 발생/선정 로직이 아니다. 원본 미확인 유지; tailored를 all/임의 추천으로 대체하지 않음 |
| NS-F17 / U01 | digestFrequency와 emailFrequency, 최근10호·빈 호/발행 없음의 표시·Done/Cancel | 실제 일정을 연결할 때 동일 발행 사건/slot의 중복 생성·빈도 변경 경합 계약을 추가 검토해야 함. 완성 issue/entry의 원자 저장은 유지 | fixture08:00Z·연속 날짜·기사 수는 운영 일정/편성 규칙이 아니다. 메일/앱 편성 공유 여부·빈 후보의 자동 발행 여부도 미확인 |
| NS-F20 / U02 | mock은 주입 수치만 집계; GET/History/박수/알림 읽음은 측정 아님 | 방문2열·접수 중복 확인 순서 보완. 실제 수집 adapter와 인정/시간 누적 프로토콜은 미구현/조건부 | 현재 공식 Medium의5초/30초·사용자/일 규칙은 비교 자료일 뿐 채택 근거가 아님. guest/자기 글/늦은 측정 포함 기준 미확인 |
| NS-F21 / U02 | UTC·null/0·부분합·고정 글 목록/정렬·새로고침의 독립성 | 인정 사실 watermark 외 미판정 입력/수집 단절의 고정 완료 근거가 빠져 있음. 이는 사용자 선택이 아닌 기술 상세 잔여. 늦은 fact는 새 세대, 기존세대 불변 | Updated daily·fixture0은 수집 완료/SLA 증거가 아니다. 실제 완료 기준과 근거 구조가 갖춰질 때까지 조건부 |
| NS-F22 / U03 | 읽음/화면 이탈/빈도off/최근10호 밖 이동은 원본 삭제가 아님; History와 통계 수명 분리 | unknown의 payload/최소표식 분리 보완. fact/receipt의 물리 purge에는 checkpoint·중복 방지·삭제/백업 복구 계약이 선행되어야 함 | 실제 보존/폐기 기간은 미확인. 기술10분/15분/23시간을 보존 기간으로 복사하지 않음. 신규 자동 삭제/무기한 보관 승인 없음 |

### 수정한 기술 선택의 이유·대안·영향

| 선택 | 이유·대안·영향 |
| --- | --- |
| ANA03 방문2열 보완 | API가 받은 visitId/sequence를 hash에서 복원할 수 없음. 원문 요청 통째 저장 대신 최소 두 필드만 추가하고 evidence 정리와 수명 연결. 인정 기준/테이블 수/HTTP 수는 불변 |
| queued와 고정 payload/hash 함께 확정 | 필수 DB 컬럼과 멱등 재전송이 일치해야 함. 임시 hash/전송 직전 문구 교체는 같은 key의 다른 payload가 되므로 배제. 이후 claim은 현재 허용 검사만 수행 |
| 활동/Digest push 참조 구분 | 기존 digestPush 기능에 NOT03의 새 kind/가짜 actor가 필요하지 않음. 각각 NOT002/009로 현재 권한 확인. 새로운 화면/HTTP 추가 없음; 실제 handler는 E02 |
| 접수 중복 확인과 신규 검증 분리 | 응답 유실 뒤 문맥 만료가 접수 성공을 다시 실행하게 해서는 안 됨. 기존 receipt/hash 대조 후 중복 확인만 허용, 신규 입력은 현재 권한/세션/기한 검증. 다른 계정 노출 금지 |
| 재POST 원문과 불명 최소표식 분리 | 원격 조회는 ID만으로 가능한 경우가 있음. unknown 전체를 영구 원문 보관하거나 전부 삭제하는 대안 모두 배제. 목적지/본문은 재POST 종료 뒤 분리 정리 가능; 기간은 미정 |

### DDL·OpenAPI 통합 가능 범위

알림 조회/읽음·17개 설정·설치 등록/해제/복구·Digest 조회·월간/Lifetime **조회 DTO**, 확정된 소유권·오류·멱등성 계약은 통합 준비 가능하다. NOT01~08의 확정 필드와 SYS01/02 공통 뼈대도 사용할 수 있으나 정책 기본값을 임의 삽입하지 않는다. ANA01/02/05의 조회 구조는 재사용하되 **집계 완료 근거까지 확정된 실행 스키마로 동결하지 않는다**.

조건부 범위는 실제 발생/fan-out·Digest 일정/편성, STA003와 ANA03/04 인정/보존, 수집 완료 근거, 자동 폐기다. 위 기술 잔여와 원본 미확인 사항을 각각 남긴다. NS-P01/E01~03 및 다른 영역 MM-P01·CA-P03·MM-U01도 독립적으로 유지한다. 이번 검증을 전체 상세 설계 완료·실서비스 활성화 판단으로 확대하지 않는다.

<a id="evidence"></a>

## 7. 읽은 근거·대조 한계

| 근거 | 실제 확인 내용 |
| --- | --- |
| [요구사항](../REQUIREMENTS.md#integration-inputs), [알림 기능](../FUNCTIONAL_SPEC/NOTIFICATIONS.md), [통계 기능](../FUNCTIONAL_SPEC/SETTINGS_STATS.md#req-stats-001), [공통](../FUNCTIONAL_SPEC/COMMON.md) | NOTI4·STATS2와 AUTH/SET/READ/SOC 연결, T05/T08·NFR9 |
| [관계](../DATA_MODEL.md#notifications), [윤곽](../API_OUTLINE/NOTIFICATIONS_STATS.md), [내부 처리](../API_OUTLINE/BOUNDARIES.md), [구성](../DB_API_FOUNDATION/TABLE_CATALOG.md) | 기존NOT6/ANA3/SYS02·HTTP12 후보를 출발점으로 누락된 설치 복구/집계 근거 도출 |
| [알림 타입](../../../FE/src/features/notifications/types.ts), [store](../../../FE/src/features/notifications/createNotificationStore.ts), [tests](../../../FE/src/features/notifications/notifications.test.ts), [화면](../../../FE/src/features/notifications/NotificationsScreen.tsx) | occurredAt DESC/ID ASC, 같은 이벤트 중복, 이동 실패/읽음 실패, 필드별 실패·A→B→A |
| [권한 adapter](../../../FE/src/features/notifications/notificationPermissionAdapter.native.ts), [설정 화면](../../../FE/src/features/notifications/NotificationSettingsScreen.tsx) | OS 조회/명시적 요청·provisional·이메일/빈도·Done/취소; 실제 토큰 등록 구현과 다름 |
| [Digest store](../../../FE/src/features/digest/createDigestStore.ts), [tests](../../../FE/src/features/digest/createDigestStore.test.ts), [화면](../../../FE/src/features/digest/DigestPanel.tsx) | 최근10호·계정/날짜/중복·Mute/Block·Show less 미적용·선택/스크롤 |
| [통계 타입](../../../FE/src/features/story-stats/types.ts), [검증](../../../FE/src/features/story-stats/statsValidation.ts), [source](../../../FE/src/features/story-stats/createMockStoryStatsSource.ts), [hook](../../../FE/src/features/story-stats/useStoryStats.ts) | null/0·정수·UTC·정렬·전체 목록 firstPublishedAt·분리된 Refresh; fixture는 실측 아님 |
| [알림 F06](../../../medium/flows/Home/Notifications/ANALYSIS.md), [설정 F59](../../../medium/flows/Profile/Settings/Changing%20notification%20settings/ANALYSIS.md) | 행위자/목적지 표시·독립 스위치와 tailored. 원본은 실제 발송/기기 동기화 증거 없음 |
| [Digest F43](../../../medium/flows/Library/Filtering%20digest/ANALYSIS.md), [F44](../../../medium/flows/Library/Filtering%20digest/Digest%20settings/ANALYSIS.md), [통계 F63](../../../medium/flows/Profile/Story%20stats/ANALYSIS.md) | 최근10개·Daily/Push/Email 분리·UTC11/2 대 Lifetime0/0 및 현재 도움말과의 시점 차이 |

분석 문서/코드/테스트 본문에 대한 자기 검토다. 이번에 Gummble 재조회·PNG 전수 시각 검토·FE 테스트 실행·실제 공급자 계정 접속을 수행한 것으로 표현하지 않는다. 외부 출처의 적용 조건은 별도 공급자 문서에 둔다.
