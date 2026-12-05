# 구매·구독·복원 HTTP 상세

[영역 기준](../MEMBERSHIP_MEDIA.md) · [타입/공통 실패](CONTRACTS.md) · [DB](DATABASE.md) · [공식 공급자 계약](PROVIDERS.md)

API-MEM-001~009의 상세 초안이다. 아래 JSON의 계정·상품·가격·시각·서명 문자열은 설명용이며 실제 판매 설정/검증 증거가 아니다. 응답의 중첩 필드는 [DTO 표](CONTRACTS.md#membership-dto)에 정의한다. 앱 endpoint는 초기화된 현재 사용자 JWT·사용 가능 계정을 요구하고 요청 userId로 소유자를 정하지 않는다. provider endpoint는 사용자 JWT와 분리한다. 모두 no-store이며 원문 증거/가격 조회 실패를 성공으로 축약하지 않는다.

각 API의 실패는 [공통 오류 JSON](CONTRACTS.md#errors)에 아래 code/HTTP/retry를 적용한다. 변경은 operationId와 canonical fingerprint, 소유자 검사 뒤 replay, 세대/현재 권한 검사를 적용한다. JSON body의 알 수 없는 필드는400, 공급자 payload의 확장 필드는 별도 엄격한 필수 검증 뒤 허용한다. 모든 앱 API에401/403 ACCOUNT_UNAVAILABLE/429/503, 잘못된 형식에400/413이 적용된다.

<a id="api-mem-001"></a>

## API-MEM-001 상품·혜택

`GET /v1/membership/offers`

REQ-MEM-001/002/003/008/012 · [기능](../../FUNCTIONAL_SPEC/MEMBERSHIP.md) · [MembershipSheet](../../../../FE/src/features/membership/MembershipSheet.tsx). MEM-01 읽기, QRY-03을 통해 선택 가능 상태를 투영한다.

| 입력 | 필수·타입·검증 |
| --- | --- |
| query.platform | 필수 ios/android. 환경/app ID는 서버 배포 구성에서 결정 |
| query.locale | 선택 string1..64 ASCII, 없으면 OS 기본 표시 맥락 없음. null/빈값 불가 |
| query.storefront | 선택 string1..64 ASCII, 없으면 미제공. 공급자 지역 정보의 대조용이며 판매 권한 근거 아님 |

응답200 `{offerVersion:string1..64,offers:Offer[]}`. offerVersion은 활성 매핑 집합의 digest다. 고정 순서 Member monthly/annually→Friend monthly/annually, 검색/페이지 없음. 미설정 매핑은 판매하지 않고 빈 offers+설정 version을 반환할 수 있다. 혜택 설명은 기존 문구/실행 구분을 유지한다. 실제 가격은 정확히 매핑된 OS ProductDetails/Product의 현지화 금액/기간으로 표시한다. 서버의 tiers와 다른 store 상품은 선택 금지다.

[2026-12-05 재현 근거 대조](PROVIDERS.md#medium-baseline-20261205): FE·보관 자료의 월 6.98/19.98 SGD와 기존 상품 구성은 표시 재현 기준이며 새 가격 선택을 요구하지 않는다. 공식 Medium의 웹 USD 월/연 가격은 앱의 미수록 SGD 연간값을 대신하지 않는다. 앱 가격은 스토어별로 다를 수 있다는 공식 안내에 따라 SKU/통화/주기를 대조한다. MM-U01의 운영 매핑 미확인을 제품 정책 미결정으로 처리하지 않는다.

```json
{"offerVersion":"catalog-1","offers":[{"id":"40000000-0000-4000-8000-000000000001","mappingVersion":1,"tier":"member","period":"monthly","store":{"provider":"apple","productId":"example.member.monthly","basePlanId":null,"offerId":null,"subscriptionGroupId":"example-group"},"selection":"available","benefits":[{"code":"audio","mode":"executable"},{"code":"earnings","mode":"information"}]}]}
```

실패:400 VALIDATION_FAILED(none),503 MEMBERSHIP_UNAVAILABLE(later). 닫기/주기 전환은 로컬 수명을 따르고 오래된 조회가 새 선택을 덮지 않는다.

수용: fixture 가격 없이 정확한 SKU가 매칭되고 같은 플랜·직접 하향·알려진 타 스토어·변경 미설정 상태가 구분된다. 카탈로그 구성 장애를 empty 성공으로 숨기지 않는다.

<a id="api-mem-002"></a>

## API-MEM-002 현재 구독·기능 자격

`GET /v1/me/membership`

REQ-MEM-001/004~012, REQ-MEDIA-001~004, REQ-SHARE-002 · [기능](../../FUNCTIONAL_SPEC/MEMBERSHIP.md) · [MembershipProvider](../../../../FE/src/features/membership/MembershipProvider.tsx). 입력/body 없음. 본인의 MEM-03/04/07/08→QRY-03, GET은 외부 조회 명령이나 DB 기본행을 만들지 않는다.

응답200 Membership. 확인된 무구독은 아래 가상 기본값이다. 유효 구독의 대표 currentPlan과 실제 capabilities는 [자격 규칙](../MEMBERSHIP_MEDIA.md#entitlement)을 따른다. verifiedAt=null은 거래 확인 이력이 없는 상태이며 조회 실패를 뜻하지 않는다. free의 validUntil=null, active의 다음 expiry/grace/예약 변경 경계는 UTC다. 예정 변경이 복수면 가장 이른 확인된 effectiveAt→subscriptionId 순 대표1개를 반환하며 모든 원본은 보존한다. effectiveAt 미상은 알려진 시각 뒤에 놓는다.

```json
{"userId":"40000000-0000-4000-8000-000000000010","entitlementVersion":0,"asOf":"2026-12-04T00:00:00.000Z","verifiedAt":null,"validUntil":null,"tier":"free","currentPlan":null,"capabilities":{"audio":false,"offline":false,"customIcon":false,"friendLinkForOthers":false},"activeProviders":[],"hasMultipleActiveSubscriptions":false,"scheduledChange":null,"refreshStatus":"idle"}
```

장애503 MEMBERSHIP_UNAVAILABLE(later)와 확인된 free를 구분한다. 마지막 검증 구간이 아직 유효하면 해당 근거+refreshStatus=error를 반환할 수 있으나 종료를 연장하지 않는다. 재진입/로그인/만료 경계에서 재조회, 계정·session generation 불일치 응답은 폐기한다. active confirmedAt/requestId는 해당 검증 거래의 first_verified_at/origin operation에서 나오며 재조회 시각으로 바꾸지 않는다.

수용: 같은 entitlementVersion의 시간 경계 전후도 재평가한다. 늦은 이전 계정 응답·오래된 구매 성공이 최신 혜택을 되돌리지 않는다. 다른 스토어의 유효 구독을 한 스토어 만료로 잃지 않는다.

<a id="api-mem-003"></a>

## API-MEM-003 구매 준비

`POST /v1/me/purchase-operations`

REQ-MEM-003/004/005/007/008 · [createMembershipSession](../../../../FE/src/features/membership/createMembershipSession.ts). AppUser→MEM-07 잠금 아래 현재 자격/매핑을 확인하고 MEM-02 생성. 필요한 경우 MEM-07 최초 생성. 공급자 청구는 없음.

| 요청 필드 | 필수·타입·검증 |
| --- | --- |
| operationId | 필수 UUID, 최초 전송 전에 기기에 영속 저장 |
| offerId, mappingVersion | 필수 UUID/Version>=1, MEM-001의 해당 매핑과 같아야 함 |
| expectedEntitlementVersion | 필수 정수0..JS안전정수. version 같아도 현재 시각 자격 재검사 |
| displayedPrice | 필수 Money. 소수 문자열·통화3자리. 가격의 진위는 OS 재조회로 확인 |
| locale, storefront | 필수 string1..64 ASCII. OS 값 없으면 구매 시작 보류, 임의 지역 사용 금지 |

```json
{"operationId":"40000000-0000-4000-8000-000000000020","offerId":"40000000-0000-4000-8000-000000000001","mappingVersion":1,"expectedEntitlementVersion":0,"displayedPrice":{"amount":"1.00","currency":"USD"},"locale":"en-US","storefront":"USA"}
```

신규201 PreparedPurchase, 동일 명령 replay200. binding은 준비 소유자에게만 반환한다. Apple appAccountToken, Google obfuscatedAccountId 중 해당 플랫폼 하나만 nonnull; Google 기존 상품 교체가 승인된 구성일 때만 replacementMode/existingPurchaseToken nonnull이다. 반환 token과 OS 현재 구매가 일치하지 않으면 구매창을 열지 않고 MEM-006으로 조정한다. 표시 가격이 다시 변하면 기존 요청을 변조하지 않고 사용자에게 새 조건을 보여 준 후 새 operationId로 준비한다.

여기서 승인된 구성은 기존 재현 동작과 스토어 계약을 대조한 배포 설정을 뜻한다. 사용자에게 새로운 청구 정책을 선택받았다는 뜻이 아니다. Medium 공식 앱 안내의 스토어 확인·효력 반영을 따르되 공개되지 않은 Google ReplacementMode를 추정하거나 웹 변경 규칙을 적용하지 않는다. 같은 플랜/Friend 직접 하향 제한과 현재/예약 효력 분리는 유지한다.

```json
{"purchase":{"operationId":"40000000-0000-4000-8000-000000000020","userId":"40000000-0000-4000-8000-000000000010","version":1,"offerId":"40000000-0000-4000-8000-000000000001","state":"prepared","result":null,"scheduledChange":null,"rejectionCode":null,"current":{"userId":"40000000-0000-4000-8000-000000000010","entitlementVersion":1,"asOf":"2026-12-04T00:00:01.000Z","verifiedAt":null,"validUntil":null,"tier":"free","currentPlan":null,"capabilities":{"audio":false,"offline":false,"customIcon":false,"friendLinkForOthers":false},"activeProviders":[],"hasMultipleActiveSubscriptions":false,"scheduledChange":null,"refreshStatus":"idle"},"nextPollAfterSeconds":null},"binding":{"provider":"apple","appAccountToken":"40000000-0000-4000-8000-000000000030","obfuscatedAccountId":null,"replacementMode":null,"existingPurchaseToken":null}}
```

실패409 OPERATION_CONFLICT(none)/OFFER_CHANGED(reload)/VERSION_CONFLICT(reload)/PLAN_ALREADY_ACTIVE(reload)/PLAN_CHANGE_NOT_ALLOWED(none)/SUBSCRIPTION_MANAGED_ELSEWHERE(none)/PLAN_CHANGE_UNCONFIGURED(none). 같은 계정에 검증 중/pending/unknown인 제출 증거가 있으면409 PURCHASE_IN_PROGRESS(checkOperation), 오류에 다른 계정/거래 ID를 넣지 않는다. provider의 명시적 취소 관찰이 없는 오래된 prepared는 임의 만료하지 않는다. 앱은 같은 계정에 보존한 시도 ID로005를 조회하고 OS current/unfinished와006으로 조정한다. prepared만 있다는 이유로 이후 명시적 구매를 영구 차단하지 않는다. OS가 userCancelled를 명시적으로 반환한 호출은 현재 자격 재조회 뒤 사용자가 새 시도를 선택할 수 있다. timeout/kill처럼 결과가 불명인 호출은 SDK 구매 조회/unfinished와006으로 먼저 확인하고 새 구매창을 자동 반복하지 않는다. 서버는 로컬 취소를 거래 취소 증거로 저장하지 않는다.

수용: 응답 유실 시005 조회→없음이면 같은 명령만 재전송. 준비 재전송이나 동일 버튼 중복으로 OS 청구가 자동 반복되지 않는다. 닫기/주기 변경은 선택 UI만 초기화하며 DB 구매 원본을 삭제하지 않는다.

<a id="api-mem-004"></a>

## API-MEM-004 증거 제출·검증

`POST /v1/me/purchase-operations/{purchaseOperationId}/verification`

REQ-MEM-003~008/010 · [session 검증](../../../../FE/src/features/membership/createMembershipSession.ts). path UUID·소유자. 요청 `{proof:StoreProof}` 필수. StoreProof는 `{provider:'apple',signedTransaction:string<=256KiB}` 또는 `{provider:'google',purchaseToken:string1..4096 ASCII}`이며 서로의 필드는 금지다. token/JWS 자체를 operationId로 쓰지 않는다. 환경·package·상품은 매핑/검증 원본에서 얻는다.

```json
{"proof":{"provider":"apple","signedTransaction":"illustrative-jws-not-a-valid-proof"}}
```

접수202 Purchase(verifying/pending/unknown/scheduled), 이미 확정200 Purchase(confirmed/rejected). 인증·형식/선택 불일치가 즉시 확인되면 오류 HTTP이며, 영속 접수 후 판정은 Purchase.state+rejectionCode다. timeout/공급자5xx/DB 적용 실패는 rejected가 아니라 unknown/재처리다. 외부 검증은 transaction 밖; 검증 거래·구독 전체 항목·혜택 version·명령 결과는 함께 commit한다.

증거 identity는 검증된 Apple transactionId 또는 Google token이다. 같은 identity의 재서명/갱신된 관측은 허용하며 raw JWS hash 동일을 요구하지 않는다. 다른 identity로 같은 의도를 바꾸면409 OPERATION_CONFLICT. 같은 경제 거래가 다른 operation/event에서 오면 MEM-03 unique로 합류하고 **원래 confirmationId/requestId/confirmedAt을 반환**한다. 현재 요청 ID로 원래 requestId를 고쳐 쓰지 않는다. 준비 선택과 다른 상품/계정이면 확정 거절이며 타 계정 기존 자격을 철회하지 않는다.

접수 단계에서 추출한 identity는 검증 대기용 지문일 뿐이다. 다른 JWS bytes가 같은 ID를 주장해도 서명·상품·소유·환경 검증을 통과하기 전 기존 암호문이나 검증 거래를 덮지 않는다. MEM-006의 정렬 지문에도 같은 원칙을 적용한다. 검증되지 않은 digest만으로 다른 사용자의 거래 존재를 응답하지 않는다.

```json
{"operationId":"40000000-0000-4000-8000-000000000020","userId":"40000000-0000-4000-8000-000000000010","version":3,"offerId":"40000000-0000-4000-8000-000000000001","state":"confirmed","result":{"confirmationId":"40000000-0000-4000-8000-000000000040","requestId":"40000000-0000-4000-8000-000000000020","userId":"40000000-0000-4000-8000-000000000010","tier":"member","period":"monthly","confirmedAt":"2026-12-04T00:00:05.000Z"},"scheduledChange":null,"rejectionCode":null,"current":{"userId":"40000000-0000-4000-8000-000000000010","entitlementVersion":2,"asOf":"2026-12-04T00:00:05.000Z","verifiedAt":"2026-12-04T00:00:04.000Z","validUntil":"2027-01-04T00:00:03.000Z","tier":"member","currentPlan":{"tier":"member","period":"monthly","subscriptionId":"40000000-0000-4000-8000-000000000050","confirmationId":"40000000-0000-4000-8000-000000000040","requestId":"40000000-0000-4000-8000-000000000020","confirmedAt":"2026-12-04T00:00:05.000Z"},"capabilities":{"audio":true,"offline":true,"customIcon":false,"friendLinkForOthers":false},"activeProviders":["apple"],"hasMultipleActiveSubscriptions":false,"scheduledChange":null,"refreshStatus":"idle"},"nextPollAfterSeconds":null}
```

실패例(400 PROOF_INVALID, 실패 후에도 실제 청구 없음으로 단정하지 않음):

```json
{"code":"PROOF_INVALID","message":"구매 증거를 확인할 수 없어요.","requestId":"40000000-0000-4000-8000-000000000099","fieldErrors":[{"path":"/proof","code":"INVALID_PROOF","message":"스토어 구매 결과를 다시 확인해 주세요."}],"retry":"checkOperation"}
```

그 외404 RESOURCE_NOT_FOUND(none),409 PURCHASE_ACCOUNT_MISMATCH(none)/PURCHASE_PRODUCT_MISMATCH(reload),503 PROVIDER_UNAVAILABLE(checkOperation). FE는 canonical result의 사용자/선택/시각·서버 기록 참조를 대조한다. **새 요청 ID와 과거 canonical requestId가 다르다는 이유만으로 유효 재전송을 실패시키지 않는다.** 현재 선택과 현재 혜택도 맞을 때 열린 같은 시트에서만 success→welcome. historical confirmed/current free이면 과거 결과만 보여 주고 유료 UI를 복구하지 않는다. scheduled는 환영으로 넘어가지 않는다.

수용: store 성공→DB 실패→같은 증거 재시도에 거래1개. 타 계정 전환 중 결과는 새 계정에 적용 안 함. Google PENDING/Apple pending은 혜택 없음. refund/만료 후 같은 거래 replay가 자격을 부활시키지 않음.

<a id="api-mem-005"></a>

## API-MEM-005 구매 결과

`GET /v1/me/purchase-operations/{purchaseOperationId}`

REQ-MEM-004~007/010 · [session](../../../../FE/src/features/membership/createMembershipSession.ts). path UUID만, 본인의 MEM-02/03와 현재 QRY-03 읽기. 응답200 Purchase는004의 전체 JSON과 같은 구조다. 준비/미확정 예시는003의 purchase 객체다.404는 타인/없음 공통,503은 현재 자격 조회 실패다. GET은 작업 lease·보호기한 연장·새 청구를 하지 않는다.

재시도: nextPollAfterSeconds는2/5/10초 제안값, 화면 대기60초 이후 자동 연속 polling을 중단하고 명시적 재확인 또는 서버 worker에 맡긴다. 계정·시트 세대가 같을 때만 반영한다. 닫힌 시트에는 성공 화면을 다시 열지 않되 동일 계정 전역 자격의 최신 version은 갱신할 수 있다.

수용: 유실 뒤 결과 조회로 충분하며 새 operation/구매창 불필요. pending/unknown과 영속 확정 거절을 구분한다. 오래된 결과가 최신 상태를 덮지 않는다.

<a id="api-mem-006"></a>

## API-MEM-006 복원·재동기화

`POST /v1/me/membership-reconciliations`

REQ-MEM-007/010/011 · [MembershipProvider](../../../../FE/src/features/membership/MembershipProvider.tsx). 요청 필수 operationId:UUID, platform:ios/android, proofs:StoreProof[0..20]. null 금지. 동일 identity 중복은400. 전체2MiB·각256KiB, 초과 SDK 결과는20개 이하의 서로 다른 명령으로 분할하고 일부 batch 성공을 전체 복원 완료로 표시하지 않는다. fingerprint는 user/platform/증거 identity의 정렬 집합이다.

```json
{"operationId":"40000000-0000-4000-8000-000000000060","platform":"android","proofs":[{"provider":"google","purchaseToken":"illustrative-not-a-valid-token"}]}
```

MEM-06/09를 접수하고 요청 증거+해당 사용자의 알려진 구독(양 스토어 포함)을 중복 제거한다. 무행이면 MEM-07 생성하지만 새 binding이 기존 타인 거래를 승계하지 않는다. 알려지지 않은 거래는 검증된 binding 또는 검증된 predecessor의 기존 owner와 일치해야 한다. owner/binding이 모순되면 격리한다. binding이 없고 과거 소유 근거도 없으면 accountMismatch이며 자동 이메일 병합/이전은 없다.

신규202 Reconciliation, 이미 종결된 명령 replay200. empty proofs도 알려진 구독 재조회에 사용할 수 있다. 같은 ID 재전송은 완료 항목을 되돌리지 않고 unknown만 worker가 재확인한다. 새 explicit조정은 새 ID이며 새 청구가 아니다. 현재 원본 검증이 취소된 UI 뒤 완료돼도 계정 귀속 원본은 보존한다.

```json
{"operationId":"40000000-0000-4000-8000-000000000060","userId":"40000000-0000-4000-8000-000000000010","version":1,"state":"processing","items":[{"id":"40000000-0000-4000-8000-000000000061","state":"pending","subscriptionId":null,"confirmationId":null,"errorCode":null}],"nextCursor":null,"current":{"userId":"40000000-0000-4000-8000-000000000010","entitlementVersion":1,"asOf":"2026-12-04T00:00:00.000Z","verifiedAt":null,"validUntil":null,"tier":"free","currentPlan":null,"capabilities":{"audio":false,"offline":false,"customIcon":false,"friendLinkForOthers":false},"activeProviders":[],"hasMultipleActiveSubscriptions":false,"scheduledChange":null,"refreshStatus":"processing"},"nextPollAfterSeconds":2}
```

실패400 VALIDATION_FAILED/413 PAYLOAD_TOO_LARGE/409 OPERATION_CONFLICT. 개별 invalid/mismatch는 항목 rejected/accountMismatch로 기록해 다른 유효 항목을 막지 않는다. 원문·상대 계정 정보 미반환. AppStore.sync는 명시적인 사용자 복구에서만 호출하며 앱 시작마다 인증 dialog를 띄우지 않는다. StoreKit unfinished/updates와 Play queryPurchasesAsync 재시작 관찰은 adapter의 책임이다.

수용: A계정 거래를 B가 제출해도 이동/중복 혜택 없음. A로 돌아와 재확인 가능. iOS에서 Android 구독이 이미 서버에 있으면 함께 조정하되 해당 스토어 SDK 증거가 없다고 삭제하지 않는다.

<a id="api-mem-007"></a>

## API-MEM-007 조정 결과

`GET /v1/me/membership-reconciliations/{reconciliationId}`

REQ-MEM-010/011 · [membership/types](../../../../FE/src/features/membership/types.ts). 본인 path UUID, 선택 query limit1..100(기본20),cursor<=2048. 결과200 Reconciliation(006 JSON); items는 UUID 오름차순, cursor는 actor/reconciliation/version/limit/lastID를 서명한다. 자식 결과가 바뀌면 부모 version 증가→409 CURSOR_STALE(reload), 첫페이지부터 재조회한다. 작업 접수 시 항목 집합을 고정하고 새 발견 predecessor는 해당 항목 내부 처리로 반영한다. 무한히 페이지 집합을 추가하지 않는다.

complete는 applied/noEntitlement만; partial은 일부 성공+거절/미확정, unknown이 있으면 nextPollAfterSeconds nonnull; 모든 항목이 거절이면 failed. 성공과 noEntitlement는 현 자격 확인 성공이며 유료가 된다는 뜻이 아니다.404 RESOURCE_NOT_FOUND,400 INVALID_CURSOR,503 MEMBERSHIP_UNAVAILABLE. 목록 결과 조회가 복원/구매 명령을 재시작하지 않는다.

수용: 일부 실패·유실을 성공 batch에 숨기지 않고 unknown 재개가 가능하다. 과거 complete가 현재 유효 구독을 보장하지 않는다. 복원 완료 표시 전에 모든 batch·모든 페이지 종결을 확인한다.

<a id="api-mem-008"></a>

## API-MEM-008 Apple 서버 통지

`POST /v1/provider-events/apple/subscriptions`

REQ-MEM-007/010/011 · FE 직접 호출 없음; 결과 소비는 MembershipProvider. `{signedPayload:string}` 필수, 원문2MiB 이내. App Store Server Notifications V2의 공식 envelope이며 JWS에서 notificationUUID,notificationType,subtype?,signedDate,data?(bundleId/environment/appAppleId/signedTransactionInfo/signedRenewalInfo)를 검증한다. 모든 유형에 transactionInfo를 강제하지 않으며 TEST 등은 별도 처리한다. 공개키/JWS 체인/앱/환경 검증은 [공식 라이브러리](PROVIDERS.md#apple)를 따른다. 설정된 Apple root 외 임의 x5u/jku로 네트워크 호출 금지다.

```json
{"signedPayload":"illustrative-jws-not-a-valid-proof"}
```

내부 receipt MEM-05를 durable commit한 뒤200, 같은 ID/hash도200. 외부 조회/혜택 확정은 그 뒤 worker; 반환 성공이 결제 확정이라는 뜻은 아니다.

```json
{"received":true}
```

형식400 PROVIDER_PAYLOAD_INVALID, 서명/앱/환경403 PROVIDER_AUTH_INVALID, 영속 접수 실패503 PROVIDER_INGEST_UNAVAILABLE. 앱 오류 DTO의 retry는 later; provider가 JSON retry값을 따르는 계약이 아니며 HTTP 공식 재전송 규칙이 우선이다. 유효하지만 지원하지 않는 이벤트는 격리 후200·경보, 동일 eventId에 다른 내용도 기존 사실을 보존한 격리 조사 후200(권한 적용 안 함). 인증되지 않은 공격 요청에200 주지 않는다.

수용: 중복/역순 이벤트가 동일 거래를 재발급하지 않는다. 앱 미수신 거래도 binding으로 복구. refund/revoke/grace/renewal preference는 현재 API 재조회로 반영한다. sandbox는 자동 재전송을 전제하지 않아 수동 테스트 재발송/이력 복구를 별도 검증한다.

<a id="api-mem-009"></a>

## API-MEM-009 Google RTDN

`POST /v1/provider-events/google/subscriptions`

REQ-MEM-007/010/011 · FE 직접 호출 없음. Pub/Sub authenticated push JWT의 issuer/audience/email/email_verified/expiry를 검증하고 구성된 subscription 리소스와 앱 package를 대조한다. body2MiB. envelope의 message.messageId/data(base64),subscription 필수; publishTime/attributes는 공급자 계약대로 선택. data decode는 엄격한 UTF-8 JSON이며 version/packageName/eventTimeMillis와 subscriptionNotification의 version/notificationType/purchaseToken을 읽는다. testNotification/oneTimeProductNotification/voidedPurchaseNotification은 판별 union이고 구독 아닌 유형을 구독 승인으로 처리하지 않는다.

```json
{"message":{"messageId":"example-message-1","data":"e30=","publishTime":"2026-12-04T00:00:00Z"},"subscription":"projects/example/subscriptions/example-rtdn"}
```

위 `e30=`는 구조 설명용 빈 JSON이며 실제 validation 성공 예제가 아니다. **유효 데이터 모양**은 아래와 같고 transport에서는 UTF-8/base64로 들어간다.

```json
{"version":"1.0","packageName":"example.app","eventTimeMillis":"1796342400000","subscriptionNotification":{"version":"1.0","notificationType":2,"purchaseToken":"illustrative-not-a-valid-token"}}
```

서버는 인증된 앱의 inbox에 environment=null로 저장하고200 `{"received":true}`. Google testPurchase 유무/실제 상품 환경은 subscriptionsv2 조회 후 채운다. 하나의 앱 RTDN topic에 시험/실제 구매가 함께 올 수 있으므로 route만으로 환경을 단정하거나 topic 분리를 필수로 가정하지 않는다. 확인된 환경의 상품/구독에만 적용하고 sandbox 사실로 production 자격을 주지 않는다. 실제 전송/환경 격리는 MM-E02에서 검증한다. messageId는 전달 dedup, latestSuccessfulOrderId는 경제 거래 dedup, purchaseToken은 구독 식별이다.

실패400 PROVIDER_PAYLOAD_INVALID,403 PROVIDER_AUTH_INVALID,503 PROVIDER_INGEST_UNAVAILABLE; 앱 오류 구조+later/none를 사용하되 HTTP ack가 원본이다. 인증된 유효 unknown유형은 보관/격리 후200. RTDN 자체로 tier/종료/가격 확정 금지. 이벤트 payload에 없는 환경/원래 계정을 추측하지 않는다.

수용: 먼저 온 renew 뒤 늦은 cancel에도 현재 공급자 상태로 수렴한다. ack 응답 유실 재조회, PENDING→PURCHASED 기한 시작, grace→hold→recovery, linked token 교체, 누락 통지 후006 복구를 sandbox에서 검사한다. 현재 Google 계약이 요구하는 확정 미제공 구매의 처리/운영은 MM-H01이며 여기서 실제 revoke/refund 호출이나 새 고객 환불 기능을 만들지 않는다.

<a id="verification-matrix"></a>

## 구매 adapter·worker 통합 수용 시나리오

| 사건 | DB/공급자 기대 | FE/검증 판정 |
| --- | --- | --- |
| 청구 성공 직후 네트워크 종료·앱 kill | 미확정 작업 또는 unfinished 증거→동일 거래 검증 | 재설치/재진입005/006, 새 charge 금지 |
| 동일 거래를2 operation·통지3회로 전달 | 거래 unique1개·원래 confirmation 유지 | 이전 결과와 현재 자격 분리 |
| 신규 signal 중 worker A 만료·B 완료 후 A 반환 | lease/generation 불일치 A 폐기 | B현재값 유지 |
| 사용자 취소와 이미 완료된 거래 경합 | OS 취소로 거래/자격 삭제 안 함 | 닫힌 시트는 닫힌 채, 계정 최신 혜택만 갱신 |
| A→B→A 계정 전환 | 증거를 다른 actor로 자동 재전송 금지 | 이전 세션 결과 폐기, A의 미확정 명령 재확인 |
| 갱신 off/환불/만료와 다른 스토어 활성 공존 | 해당 근거만 종료, 합집합 자격 | 현재 플랜/혜택이 남은 검증 사실과 일치 |
| 선택 기간 변경이 다음 갱신 적용 | scheduled item, 현재 item 유지 | 선택을 현재 플랜/환영으로 허위표시 금지 |
| stale 가격/판매 설정/알 수 없는 새 SKU | 새 구매 비활성·명확한 오류 | 기존 유효 구독 제거 금지. 미지원 scheduled item은 격리하되 확인 가능한 current는 유지 |

이 표는 이후 구현 검증 계획이다. 현재 실제 스토어/DB/앱을 실행한 결과가 아니다.

## 조건부 기술 보완 — 2026-12-05

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)을 함께 적용한다. 실제 자산 이용 근거·음성/스토어 구성은 검증된 자료에만 연결한다. AUD03 전체 본문 분할, SYS02 영속 분배/일정 키, ANA06/07 입력 cut·순번과 목적별 정리 순서를 구체화했다. 이 문서의 기존 API·화면·성공/오류 형태는 유지하며, 기술 설계 보완을 실제 실행 또는 미공개 제품 규칙 확인으로 판정하지 않는다.
