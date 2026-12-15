# 결제·구독·혜택·미디어 DB·API 상세 설계

**6사안 기술 보완 — 2026-12-05:** 영역4 저장12개(기존11+AUD03), API 수와 제품 동작은 유지한다. [조건부 기술 계약](CONDITIONAL_CONTRACTS.md)에서 새 내부 구조·실제 자료/실행 잔여를 구분한다. 기존 조건부 행을 완료로 변경하지 않는다.

기준일: 2026-12-04 · 입력 HEAD: `3f0524c` 및 작업 시작 시 존재한 미커밋 문서 · 서비스 10단계 중 **5의 영역4**. 전체 상세 설계 완료가 아니다. Facebook 가입·로그인·설정 연결/해제와 계정 P01은 [범위 제외로 종결](../../PROJECT_SCOPE.md#facebook-excluded-20261204)한다.

[전체 목차](../DB_API_DETAIL.md) · [DB](MEMBERSHIP_MEDIA/DATABASE.md) · [DTO·공통 처리](MEMBERSHIP_MEDIA/CONTRACTS.md) · [결제 API](MEMBERSHIP_MEDIA/API_MEMBERSHIP.md) · [미디어 API·기기 저장](MEMBERSHIP_MEDIA/API_MEDIA.md) · [공식 근거·설정 조건](MEMBERSHIP_MEDIA/PROVIDERS.md) · [체크리스트](../../../TODO/DB_API_DETAIL_CHECKLIST.md#membership-media-progress)

작성20/20·계약 대조17/20·조건부3행, 공통 품질9/9·적용 규칙23/23(비대상2)이다. 최종 검토 이력과 조건부 완료 제한은 연결된 체크리스트를 따른다. **2026-12-05 보완:** [FE·보관 medium 우선, 없는 내용은 Medium 공식 문서](MEMBERSHIP_MEDIA/PROVIDERS.md#medium-baseline-20261205)로 대조했다. 세 사안의 제품 재현 방향은 확정이며, 조건부는 공개 자료로 해소되지 않은 공급자 매핑/기술 상세와 실제 검증을 구분한 것이다. 새 제품 선택을 요청하지 않는다.

이 문서군은 문서 설계·대조 결과다. 실제 Supabase/스토어 연결, 결제·복원·음성 합성·기기 오프라인 실행 증거가 아니다. 전체 DDL·최종 OpenAPI와 실행 검증은 후속이다.

<a id="scope"></a>

## 1. 범위·책임·기존 결정

기준은 [요구사항](../REQUIREMENTS.md), [기능 명세](../FUNCTIONAL_SPEC.md)의 [MEMBERSHIP](../FUNCTIONAL_SPEC/MEMBERSHIP.md)·[MEDIA](../FUNCTIONAL_SPEC/MEDIA.md)·[SHARING](../FUNCTIONAL_SPEC/SHARING.md), [데이터 관계](../DATA_MODEL.md#membership), [API 윤곽](../API_OUTLINE/MEMBERSHIP_MEDIA.md), [공통 기준](../DB_API_FOUNDATION.md)이다. [계정](ACCOUNT.md), [콘텐츠/자산](CONTENT_ASSETS.md), [목록/공유](LIBRARY_COMMUNITY.md)의 현재 계약을 구체화한다.

| 소유자 | 맡는 일 | 맡지 않는 일 |
| --- | --- | --- |
| membership | 판매 매핑, 구매 명령, 검증 거래·구독·복원·공급자 수신, QRY-03 현재 혜택/공개 표시 | 카드 번호, 자체 결제 승인, 작가 정산, Auth 가입일로 회원 이력 추정 |
| media | 불변 본문별 음원 준비·조회, 다운로드 manifest/현재 접근 검사 | 목록 원본 편집, 본문 생성, 공유 grant 중복 작성 |
| 앱/source adapter | StoreKit/Play Billing 진입·증거 전달, 화면 수명, 실제 플레이어, 사용자별 디스크 캐시 | fixture·로컬 tier로 서버 권한 확정 |
| Apple/Google | 사용자 구매 확인·청구·갱신·취소/환불 효력·원본 증거 | 앱 계정 자동 이전이나 우리 DB transaction |
| OS/기기 | 아이콘 실제 적용·재조회, 앱 전용 파일/키·재생 위치·옵션 | 서버에 다운로드 완료를 대신 확정하거나 계정 간 사본 공유 |

Member/Friend × monthly/annually, 기본 monthly, 동일 플랜 선택 비활성, Friend→Member 직접 선택 금지, `choosing→pending→success→welcome`를 유지한다. 월 가격 6.98/19.98 SGD는 FE·보관 화면의 재현 표시 기준이다. 실제 청구 성공이나 스토어 등록 증거는 아니며 mock confirmedAt도 실제 거래 시각이 아니다. 로컬 미수록 연간 가격은 공식 자료의 채널/통화가 일치하는 범위에서만 보완한다. 실제 앱 구매 가격은 검증된 OS 상품 조회를 따른다. 설명만 있는 수익·Mastodon·도메인·Publication 생성의 실행 기능, 새 환불/등급 변경 화면, 무료 횟수/paywall을 만들지 않는다. 공개·Unlisted 직접 읽기와 현재 memberOnly 표시를 유지한다.

SHR-001~003은 [영역3](LIBRARY_COMMUNITY.md#sharing)이 원본이다. 이 영역은 발급 자격만 공급한다. 공유 카드에는 본문 사진이 없고 앱 아이콘은 설치 상태다. 이 둘에 서버 파일/설정 테이블을 만들지 않는다.

<a id="decisions"></a>

## 2. 이번 기술 선택·대안·영향

| ID | 선택·이유 | 대안·영향·완료 제한 |
| --- | --- | --- |
| MM-D01 | 결제 명령·검증 거래·구독 현재 항목을 분리한다. 같은 거래가 여러 명령/통지로 도착하고 Google의 예약 변경은 한 token에 복수 lineItems를 가질 수 있다 | user.tier 단일행/거래=요청은 갱신·복원·예약 변경을 잃는다. MEM-08 항목과 MEM-09 복원 항목을 추가한다 |
| MM-D02 | MEM-07은 안정된 구매자 연결과 계정별 동기화 세대/혜택 version만 저장한다. tier는 원본으로 저장하지 않는다 | Auth subject/이메일 노출·클라이언트 소유권 주장을 배제한다. Apple UUID token·Google 불투명 account ID를 생성 후 변경하지 않는다 |
| MM-D03 | 공급자 이벤트는 재조회 신호, 사용자별 fenced worker가 현재 공급자 상태를 조회하고 짧은 DB transaction으로 반영한다 | 수신 시각 정렬/max expires만으로는 환불·재활성화가 깨진다. 브로커 대신 기존 DB 작업행을 사용하며 전달 중복을 허용하되 상태 적용은 멱등이다 |
| MM-D04 | 현재 혜택은 유효 구독의 합집합, 등급은 friend 우선, 같은 등급은 종료가 늦은 근거→구독 UUID 순으로 대표값을 정한다 | 후착 스토어가 다른 스토어 자격을 덮지 않는다. 이는 실제 중복 구독의 정합성 규칙이며 중복 구매 권장/자동 환불 정책이 아니다 |
| MM-D05 | 서버 준비 음원+기기 플레이어를 선택한다. 정확한 길이·초 단위 탐색·플랫폼 공통 음성을 지원하기 위해 AUD-01/02를 채택한다 | 온디바이스 TTS는 음성 설치/타임라인 차이, 즉시 합성 스트림은 재시도·탐색 복구가 어렵다. 실제 15개 음성의 공급자 매핑은 MM-P01 제한이며 무음 mock을 제품 음원으로 사용하지 않는다 |
| MM-D06 | 다운로드 원본·작업은 기기에만 저장한다. 서버는 현재 원본의 서명 manifest와 글별 package를 조회한다 | 서버 download_job은 현재 기능에 독립 업무 수명이 없다. 페이지 중 변경은409로 재시작하고 DB transaction을 기기 작업 동안 열지 않는다 |
| MM-D07 | 오프라인 권한은 마지막 서버 검증의 서명 grant로, 공급자가 확인한 유효 구간 밖으로 연장하지 않는다 | 임의 7/30일 유예나 영구 권한을 만들지 않는다. 단절 중 원격 철회를 즉시 알 수 없다는 한계를 명시한다. 기기 시간/키 검증은 MM-E03 |
| MM-D08 | 최소 거래/명령/소유 경계는 신원 수명, 민감한 제출 전문은 처리 완료 후 제거한다 | 사진 hold 30일을 거래 보존으로 복사하지 않는다. 법정/회계 보존과 계정 영구 삭제는 후속 운영 검토이며 이번 수치로 확정하지 않는다 |

<a id="purchase-lifecycle"></a>

## 3. 구매·복원·동기화의 확정 경계

1. MEM-001 매핑과 OS의 최신 상품 가격/기간을 대조한다. 미등록·가격 조회 실패·표시 후 가격 변경은 선택을 보존하고 재조회한다. 앱이 서버에 보낸 표시 가격은 UI 대조 자료이며 결제 증거가 아니다.
2. MEM-003은 operationId와 선택을 영속 접수하고 안정된 구매자 binding을 반환한다. **준비만으로 청구하지 않는다.** 기기는 승인한 한 시도에 대해 StoreKit/Play UI를 한 번 연다. timeout 때 자동으로 다시 구매창을 열지 않는다.
3. 구매 증거는 MEM-004, 이미 끝난/외부에서 발생한 거래·재설치 복구는 MEM-006으로 검증한다. 서명·앱·환경·상품·실제 계정 결속을 검증한 뒤 거래/구독 항목과 자격 version을 같은 transaction에서 확정한다. 타 계정 증거는 현재 계정에 귀속하지 않는다.
4. `confirmed`는 선택과 일치하는 **효력 있는 거래**를 확정한 경우다. 단순 SDK success, 구매 준비, Ask to Buy/Play PENDING, 예약 변경은 confirmed가 아니다. 이미 만료된 과거 성공은 결과로 보존하지만 current와 구분한다.
5. Apple finish는 앱이 서버의 처리 완료와 서비스 제공을 확인한 후 수행하고 unfinished/updates로 재개한다. Google acknowledge는 검증·제공 확정 후 서버 worker가 담당한다. 응답 유실 시 현재 acknowledgement 상태를 재조회한다. renewals에 신규 구매를 실행하지 않는다.
6. 닫기/뒤로가기/주기 변경/로그아웃은 화면 세대를 폐기한다. 이미 공급자에게 전달한 거래를 취소하지 않는다. OS의 명시적 userCancelled는 그 호출의 취소 관찰이며 서버 구독 삭제가 아니다. 미확정 시 MEM-005/006으로 확인하고 다른 계정의 새 token으로 옛 작업을 자동 전송하지 않는다.
7. 재설치·로그인 시 currentEntitlements/unfinished/updates 또는 queryPurchasesAsync의 증거와 서버가 이미 아는 구독을 조정한다. Apple sync()는 명시적 사용자 행동에만 가능하다. 새로운 복원 페이지는 추가하지 않으며 수동 복구 진입은 MM-H01에 남긴다.

**플랜 변경:** Apple 같은 등급의 다른 기간은 다음 갱신 적용일 수 있다. Google 변경 모드는 실제 청구/효력에 영향을 준다. 검증된 `scheduledChange`와 현재 tier/period를 구분하고 예약 상태를 현재 플랜으로 표시하지 않는다. 현재와 선택이 일치하지 않으면 기존 성공/환영을 열지 않는다. 실제 판매 설정이 없는 조합은 `changeUnavailable`로 막고 명세에 없는 즉시 청구 방식을 추정하지 않는다(MM-U01). 다른 스토어의 기존 구독은 이 기기의 스토어 구매로 변경하지 않는다.

**동일 계정 양 플랫폼:** 앱 계정은 하나, 공급자 구독은 여러 개일 수 있다. 알려진 유효 타 스토어 구독이 있으면 새 준비는409 SUBSCRIPTION_MANAGED_ELSEWHERE다. 복원/통지는 모두 반영한다. 기기·외부 스토어에서 이미 발생한 별도 거래는 삭제/합산 청구/자동 환불하지 않으며 두 유효 근거를 보존한다. 앱의 잠금이 외부 스토어에서 발생하는 모든 중복 청구를 막는다고 보장하지 않는다.

<a id="entitlement"></a>

## 4. 현재 자격·공개 표시·영역 간 계약

| 검증 상태 | 현재 자격 |
| --- | --- |
| active | 해당 항목의 시작 포함·유효 종료 제외 구간에서 허용 |
| grace | 공급자가 확인한 grace 종료까지 허용. 우리 서비스의 추가 유예 아님 |
| 자동 갱신 off/canceled | 기존 유효 구간은 유지. 즉시 free로 만들지 않음 |
| billingRetry/hold/paused | 공급자가 현재 자격을 주지 않는 구간은 불허. 다른 유효 구독은 유지 |
| expired/revoked | 해당 항목 효력 종료. 환불 통지 이름만으로 모든 구독을 삭제하지 않음 |
| pending/unknown/검증 실패 | 새 혜택 부여 금지. 확인 실패를 free 성공값으로 숨기지 않음 |

QRY-03은 원본 snapshot과 `asOf`로 계산한다. 저장된 상태 변경 version뿐 아니라 시간 경계도 검사한다. 같은 version이라도 시간이 흘러 expiry를 넘으면 tier가 달라질 수 있으므로 FE는 version만으로 응답 동등성을 판단하지 않는다. `validUntil`은 현재 판정이 다음에 바뀔 가장 이른 경계, `verifiedAt`은 공급자 확인 시각이다. 조회 장애는503이며 실제로 구독이 없는 사용자는 free/version0 가상값이다. GET에서 MEM-07을 생성하지 않는다.

일시적인 외부 조회 실패는 MEM-07 작업 오류/재시도로 기록하고 이미 검증된 MEM-04/08 snapshot을 unknown 값으로 덮지 않는다. 새 증거의 pending/unknown은 새 혜택을 주지 않지만 기존에 검증된 다른 구독의 유효 구간도 삭제하지 않는다. 명시적으로 검증된 철회/hold/만료만 해당 효력을 변경한다. 아직 한 번도 확인하지 못한 구독의 unknown과 확인된 사실 이후의 통신 오류를 구분한다.

LC-H01의 `PublicMembership`은 writer에 `{member,friend,memberSince,friendSince}`를 제공한다. member는 유효 Member/Friend, friend는 유효 Friend다. 날짜는 **현재 연속 유효 구간의 시작이 검증 이력으로 확인되는 경우** UTC `YYYY-MM`, 그 이전 이력이 비어 있어 정확한 시작을 모르면 null이다. 가입일/최초 관측일/fixture로 보충하지 않는다. 이력에 명백한 단절이 있으면 이후 구간만 사용한다. free는 두 boolean=false·두 날짜=null, Publication은 membership=null이다. 공개 표시로 영수증·스토어 계정·구매 token을 노출하지 않는다.

`membership.requireBenefit(actor, benefit, asOf)`는 audio/offline=Member 또는 Friend, customIcon=Friend를 판정한다. SHR-002는 자체 author 예외를 먼저 처리하고 타인 발급만 Friend 포트를 요구한다. 신규 발급과 자격 변경은 같은 AppUser 잠금에 참여한다. 이미 발급한 grant는 tier 하락으로 자동 철회하지 않는다. CNT 직접 읽기에 이 포트를 얹어 새로운 paywall을 만들지 않는다.

영역5에 넘길 사실은 `MembershipStateChanged {eventId,userId,entitlementVersion,occurredAt,reason,sourceKind,sourceId}`다. reason은 purchase/renewal/change/cancellation/expiry/revocation/recovery이며 실제 검증 결과 변화에만 생긴다. 소비자가 필요하면 기존 SYS-02 outbox를 같은 transaction에서 사용한다. payload 전체 거래/이메일/구매 token은 금지한다. 알림 생성·메일 발송·독서 Views/Reads 증가는 자동으로 연결하지 않으며 소비/전달 상세는 영역5다.

<a id="transactions"></a>

## 5. 잠금·외부 호출·역순·재처리

전역 순서: AppUser **FOR NO KEY UPDATE** → MEM-07 → subscription UUID 순 → 업무 operation/event/reconciliation UUID 순. 다른 영역의 list/catalog 잠금이 필요한 혜택 명령은 AppUser→MEM-07 다음 기존 [영역3 순서](LIBRARY_COMMUNITY.md#transactions)를 따른다. FK의 KEY SHARE와 불필요한 충돌을 피하고 PK는 변경하지 않는다. 외부 인증/스토어/TTS/Storage 호출은 transaction 밖이다.

접수는 `(actor,operationId)` unique와 canonical fingerprint 검사→잠금 후 재검사→저장이다. store event는 별도 provider/app/eventId unique다. 환경은 검증 원본에서 얻고 Google은 수신 시 미상일 수 있다. 같은 event ID·다른 hash는 오염 경보로 격리하며 기존 정상 원문을 덮지 않는다. 다른 event ID의 같은 거래는 거래 unique와 구독 현재 상태로 합류한다. 실제 다른 갱신 거래는 합치지 않는다.

worker는 잠금 없는 due 후보 조회 후 위 순서로 `requestedGeneration`, `leaseToken`, `leaseUntil`을 확보하고 commit한다. 한 사용자에 한 유효 lease만 허용한다. 외부 현재 상태 조회 후 같은 lease와 claim 세대를 확인해 반영한다. 새 이벤트가 요청 세대를 올렸으면 기존 결과는 현재값에 적용하지 않고 새 조회한다. 전달 시각으로 상태를 정렬하지 않는다. lease 만료 후 옛 worker 응답은 폐기한다. Apple의 서명 시각/거래별 사실도 검증하며, Google에는 전역 증가 revision이 없으므로 검증 조회 직렬화+새 신호 재조회로 수렴한다. 공급자 자체의 최신성 지연까지 강한 선형 일관성으로 보장하지 않는다.

MEM-02/05/09의 W는 개별 제출/수신 작업의 준비·진단이고, 같은 사용자의 외부 상태 적용과 acknowledge는 MEM-07 lease 아래 직렬화한다. 두 worker가 서로 다른 operation을 통해 같은 구독을 동시에 덮지 않는다. 공급자 결과로 scheduled 선택이 실제 current가 되면 해당 subscription에 연결된 미종결 operation의 선택 offer를 대조해 새 검증 거래에 연결한다. SKU만 같다는 이유로 unrelated 과거 intent를 확인된 새 청구로 합치지 않으며, 원래 거래/공급자 변경 연결 근거가 없으면 재확인 상태를 유지한다.

버전/세대 안전정수 상한에서 wrap하지 않고409 VERSION_EXHAUSTED 또는 내부 경보로 적용을 보류한다. DB deadlock/serialization만 같은 immutable 명령으로 transaction 전체 최대2회, 외부 부수 효과는 이 반복 안에 없다. worker가 먼저 AUD만 잠근 뒤 AppUser를 다시 잡는 역순은 금지한다. 음원 GC는 AUD 하나만 잠그고 다른 업무 잠금을 기다리지 않는다.

초기 기술값: worker lease60초·외부 단일 호출10초·DB lock2초. 읽기 검증 실패는1/5/30/300초 지연 후15분 간격, 연속10회 또는1시간 미확정 시 경보를 남기며 작업을 성공/실패 확정으로 바꾸지 않는다. Google acknowledge는 구매 확정부터 즉시 시도, 실패 시 현재 ack 상태 재조회 후 같은 token만 재시도한다. 공급자 기한 전에 운영 경보를 올리고 기한 경과는 refund/expiry를 재확인한다. SDK 자동 retry는 끄고 작업 소유자 한 곳에서 예산을 관리한다. 429는 Retry-After를 우선한다.

활성/유예/미확정 구독은 due worker가 15분 간격 및 유효 종료 직전에 재조회한다. 이벤트·앱 재진입 조정을 병행한다. Google 조회 가능 기한이 지난 종료 token은 재조회 불가능 표식을 남기고 새 유효 권한을 추정하지 않는다. Apple 누락 통지/거래 이력은 공식 조회로 보충한다. 조회 실패 시 이미 검증된 아직 유효한 구간까지만 사용할 수 있고, unknown 원본에 의존하는 신규 승급/새 구매는 보류한다.

### R01 구현 보완 — 주기 조회와 Apple 이력의 독립 진행

2026-12-15 R01 저장 구조 확장을 승인받았다. 기존 V1~V4는 보존하고 V5에서 구독별 `refresh_next_at/attempts/first_failed_at/error_code`와 DB-MEM-10을 추가한다. [설계·승인·검증 기록](../../../TODO/BACKEND_MEMBERSHIP_REFRESH_RESULT.md)은 저장소 루트 TODO에 있다.

- 한 번의 재검증은 한 구독이다. 활성/유예/미확정 기존 구독의 최초 예약은 작업 활성화 후 발견하며, 계정 임대를 확보하고 커밋한 뒤 공급자를 조회한다. 정상 재조회는 15분과 아직 지나지 않은 종료 60초 전 중 이른 시각을 사용한다. 이미 그 구간에서 조회했으면 짧은 무한 반복을 만들지 않는다. 실패 시 기존 검증 구간을 보존하고 구독별 재시도/최초 실패를 관리한다. 실제 조회 종료 또는 소유 모순·버전 상한은 보류·경보로 구분한다.
- 구매/복원/통지에서 같은 구독의 현재 상태 검증이 성공한 경우에도 공통 관측 거래가 해당 구독의 주기 실패 횟수·최초 실패를 해소하고 정상 재조회 시각을 계산한다. 다른 구독의 실패 및 과거 거래 페이지는 이 성공으로 지우지 않는다. 이 진단 변경만으로 자격 버전을 올리지 않는다.
- Apple 통지 이력은 앱/환경별 고정 시작·종료와 암호화 paginationToken을 저장한다. 각 통지를 기존 검증 및 수신함 경로로 커밋한 뒤 페이지를 완료한다. 중간 실패는 같은 구간/페이지를 재요청하고 기존 전달 유일 키로 합류한다. 공급자 보존 범위를 벗어난 구간은 자동으로 건너뛰지 않고 보류한다.
- Apple 거래 이력은 이미 검증된 소유 구독에만 연결한다. ASCENDING·AUTO_RENEWABLE·PURCHASED 고정 조건과 revision으로 이어 읽는다. 같은 고객의 다른 계열은 필터링하며, 현재 계열에서도 서명·앱·환경·구매자 결속을 검사한다. 누락된 경제 거래의 최초 기록만 보충하고 기존 거래·현재 구독 항목·소유를 과거 응답으로 덮지 않는다. 페이지 반영 뒤 현재 구독 재조회 예약으로 연결한다. 이력 완료 시각은 현재 자격의 유효 시각이나 전체 계정 이력 완전성의 증거가 아니다.
- 두 작업은 기본 비활성이다. `app.membership.refresh-scheduled=true`와 별도의 `app.membership.history-scheduled=true`/명시 `history-start`를 배포에서 결정한다. 실제 운영 활성화·초기 기간·보존 범위 이전 누락 확인은 별도 검증이며 공개 운영 API는 추가하지 않는다.

<a id="retention"></a>

## 6. 보존·삭제·관측

거래 identity·구독 소유·상품 버전·명령 fingerprint/결과 참조·event ID/hash·복원 결과의 최소 기록은 앱/업무 식별자 수명 동안 보존한다. 클라이언트 timeout·로그아웃·아이콘 변경·다운로드 제거로 거래를 삭제하지 않는다. 자동 사진 만료와 무관하다. 모든 FK는 명시적 참조 동작을 따르며 Auth 삭제 연쇄 CASCADE는 없다. 법정 보존 수치를 정한 것이 아니며 계정 영구 폐기/정산 보존 정책은 MM-H02다.

구매/복원 제출의 암호화 JWS/token 사본은 검증 완료 후 필요한 공급자 조회 원본을 subscription에 이관하고 전문을 지운다. event 전문은 적용/무관/지원하지 않는 유형을 확정한 뒤 정규화 사실+hash만 남긴다. 미확정/격리는 조용히 purge하지 않고 운영 경보·사유를 유지한다. 미확정 원문 보존 종료는 운영 처리와 함께 정할 항목이며 무기한 보관 승인으로 표현하지 않는다. 공급자 재조회에 필요한 Google token은 암호화 보관하고 검색은 전용 HMAC digest로 수행한다. digest 키의 파괴/회전은 중복 소유 검사를 깨뜨리므로 키 버전/이관을 검증하기 전 제거하지 않는다.

음원은 재생 가능한 참조 중 보호하고, 원문 삭제/접근 종료가 알려지면 신규 전달을 중지한다. 기기 다운로드 삭제는 계정별 참조를 제거한 뒤 공유 blob의 마지막 참조일 때만 bytes를 지운다. 서버 사진 GC가 개인 기기 bytes를 즉시 회수한다고 보장하지 않는다. 원문 변경/목록 항목 제거 뒤 Undo는 새 다운로드를 대신하지 않는다.

진단에는 requestId·operationId·내부 transaction/subscription ID·단계·안전한 오류만 남긴다. 결제 증거·서명 URL·token·오프라인 본문·사용자 이메일은 일반 로그/오류에 쓰지 않는다. 최소 메트릭은 미확정 작업 나이/ack 지연/격리 이벤트/동기화 실패/부분 다운로드이며 매출·독서 통계를 임의 생성하지 않는다.

<a id="open-items"></a>

## 7. 미해결 분류·완료 제한

| ID·종류 | 현재 판정·이유 | 영향·완료 조건 |
| --- | --- | --- |
| MM-T01 기술 | 거래 소유·역순·복원·현재 자격·장애 복구 설계 완료 | DB/worker/실거래 검증은 MM-E01/02이며 설계만으로 성공 주장 금지 |
| MM-T02 기술 | 서버 음원 준비와 기기 캐시/manifest·완전성 설계 완료 | 공급자 음성 매핑과 실제 파일 검증은 아래 별도 |
| MM-P01 공급자/기술 설정 | 15개 논리 음성·선택/속도 동작은 FE·보관 medium 기준 확정. Medium 공식 도움말에도 실제 음성 ID·전체 매핑·최대 본문 합성 방식은 미공개 | [공식 대조](MEMBERSHIP_MEDIA/PROVIDERS.md#medium-baseline-20261205)·[공급자 비교](MEMBERSHIP_MEDIA/PROVIDERS.md#audio). 보관 Speechify 표시를 먼저 추적하며 이름이 비슷한 다른 음성으로 대체하지 않음. 매핑/긴 입력 분할·완전성 상세는 기술 잔여, 실제 합성/탐색은 MM-E03. 사용자 음성 정책 선택 대기 아님 |
| CA-P03 공급자 | 목록 다운로드·오프라인 읽기·제거는 로컬/Medium 공식 도움말로 확정. 우리 앱의 Unsplash 영속 사본 허용·통지/삭제 조건은 미확인 | 해당 자산은 blocked, 전체 다운로드 완료 금지. 공식 근거/사용 사례 답변의 evidenceRef 필요. 기능 채택 여부가 아닌 외부 자산 적용 조건 잔여; 문의 미발송 |
| MM-U01 재현 기준 확정·스토어 설정 확인 | 기존 상품/월 표시 가격/선택 제한은 로컬 기준. 앱 미수록 연간 SGD·지역별 운영 SKU·Medium의 Google 변경 모드 값은 공식 도움말에도 없음 | [공식 대조](MEMBERSHIP_MEDIA/PROVIDERS.md#medium-baseline-20261205). 스토어 확인·검증된 실제 효력을 반영하는 계약 유지. 공개 웹 USD를 앱 SGD로 환산/대체하지 않음. 동일 재현을 위한 공급자 설정/기술 확인이며 새 가격·변경 정책 설문이 아님. 미확인 조합의 구매 활성화만 제한 |
| MM-H01 출시/연동 인계 | Apple 명시적 수동 복구 수단 및 미제공 구매 처리 필요. FE에는 독립 복원 페이지 없음 | 기존 오류/재시도 진입을 쓰는 adapter와 스토어 요구를 출시 전 대조. 새 화면·환불 API를 여기서 추가하지 않음 |
| MM-H02 운영 인계 | 거래·격리 증거 보존/영구 계정 삭제·회계 범위 미결정 | 제품 삭제 기능이나 법적 기간을 임의 추가하지 않는다. 실제 판매 전 보존/접근 운영 검토 |
| MM-E01 실제 환경 | Supabase 미연결. role/Storage/암호키/PG 제약·잠금·worker·backup 미실행 | 격리 PostgreSQL·실제 bucket/권한·장애 복구 검사 |
| MM-E02 실제 환경 | 실제 상품/스토어 계정·sandbox 거래/복원/서버 통지·ack/finish 미검증 | 양 OS·양 계정·동일 거래 중복·역순·재설치·실거래 소유 시나리오 |
| MM-E03 실제 환경 | 실제 음성/속도/탐색·디스크/시간/키·아이콘 미검증 | kill→비행기 모드→재시작, 일부 파일·디스크 부족·시계 역행·다른 계정·권한 변경 |

현재 재현 동작 자체에 새 의사결정을 요구하지 않는다. MM-U01은 추적 ID를 유지하되 위 최신 사용자 결정으로 제품 선택 대기가 아닌 스토어 설정/기술 확인으로 분류한다. 확인된 거래 검증·자격·음원 준비·manifest 계약의 DDL/OpenAPI 통합 준비는 독립 진행 가능하다. 미확인 공급자 설정, 긴 본문 합성 상세와 실제 연동 완료는 별도로 추적하며 조건부3행을 완료로 바꾸지 않는다. 이번에는 전체 DDL·최종 OpenAPI를 작성하지 않았다.

<a id="evidence"></a>

## 8. 현재 코드·보관 근거와 적용 한계

| 근거 | 본문에서 확인한 계약·상세 연결 |
| --- | --- |
| [membership session](../../../FE/src/features/membership/createMembershipSession.ts) · [session tests](../../../FE/src/features/membership/createMembershipSession.test.ts) · [source](../../../FE/src/features/membership/createMockMembershipSource.ts) | 선택/실패/닫기/계정 수명·canonical 기록 대조·과거 요청 재사용. 실제 가격/날짜는 fixture이며 서버 거래 근거가 아님. MEM-001~007 |
| [F54 구매 분석](<../../../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>) | 월간 안내→처리→성공→환영6장. 실제 영수증·연간 가격·복원/환불 화면 없음. 상품 설정은 MM-U01 |
| [listening store](../../../FE/src/features/listening/createListeningStore.ts) · [옵션](../../../FE/src/features/listening/listeningOptions.ts) · [테스트](../../../FE/src/features/listening/createListeningStore.test.ts) | 음성15·속도8·위치보존·취소·세대·background pause. 무음 mock과 실제 파일 재생을 구분. MED-001~003 |
| [듣기 분석](<../../../medium/flows/Home/Story detail/Listening to a story/ANALYSIS.md>) · [음성](<../../../medium/flows/Home/Story detail/Listening to a story/Changing voice/ANALYSIS.md>) · [배속](<../../../medium/flows/Home/Story detail/Listening to a story/Changing playback speed/ANALYSIS.md>) | 스피너/미니/확장·10/30초·Speechify 표시·관찰WPM. 실제 엔진/길이/큐는 캡처로 확인되지 않음 |
| [download store](../../../FE/src/features/downloads/createDownloadStore.ts) · [tests](../../../FE/src/features/downloads/createDownloadStore.test.ts) · [published bytes 경계](../../../FE/src/features/downloads/publishedDownload.ts) · [published tests](../../../FE/src/features/downloads/publishedDownload.test.ts) | 본인목록·모든사진·부분재시도·written 원본변경·제거Undo 미복구·기기소유. 현재 메모리 참조를 영속 bytes 성공으로 표현하지 않음. MED-004/005 |
| [다운로드 분석](<../../../medium/flows/Library/List detail/Downloading a list/ANALYSIS.md>) | 시작/중단/완료 아이콘3장·4항목은 캡처값. 용량/보존기간/실제 비행기 모드 성공은 미관찰 |
| [icon store](../../../FE/src/features/app-icon/createAppIconStore.ts) · [tests](../../../FE/src/features/app-icon/createAppIconStore.test.ts) · [분석](<../../../medium/flows/Profile/Settings/Custom app icon/ANALYSIS.md>) | Friend·지원기기·확정 OS결과·실패재조회·로그아웃 후설치값유지. 서버표추가없음 |

기존 문서의 T03/T06·LC-H01은 이 상세와 미해결 표로 연결한다. 초기 Google 로그인/RSS MVP 예시는 현재 전체 재현/Facebook 제외보다 우선하지 않는다. 테스트 파일은 동작 근거로 읽었으며 이번에 FE 테스트/에뮬레이터를 실행한 것은 아니다. 보관 ANALYSIS의 관찰·해석·미수록을 구분했고 새 Gummble/PNG 전수 시각 검토는 수행하지 않았다.

UI Elements에는 별도 분석 본문이 없음을 [보관 검토 범위](../../../medium/REVIEW_R2.md)와 확인했다. 이번에는 [멤버십 선택 PNG](../../../medium/ui-elements/medium-sc_b4e85416681544c9b996826eefa22432.png)와 [다운로드 진행 PNG](../../../medium/ui-elements/medium-sc_d23a5b4ea6ff462f8a05ce2371e90734.png) 2개를 직접 열어 월/연·선택·월간가격 표시와 Stop/4개 항목 표시를 대조했다. 정적 표시를 실제 결제/파일 저장 성공 증거로 사용하지 않았다.

## 영역5 연결 보완 — 2026-12-04

검증된 MembershipStateChanged는 영역5 outbox/공개 port로 인계한다. 현재 알림 kind에 없는 결제 사건을 새 사용자 알림으로 자동 생성하지 않는다. 다운로드/음원 준비는 View/Read 근거가 아니며 MM-P01·CA-P03·MM-U01 상태를 바꾸지 않는다. [상세](NOTIFICATIONS_STATS.md) · [재검토 기록](../../../TODO/DB_API_DETAIL_CHECKLIST.md#ns-review).
