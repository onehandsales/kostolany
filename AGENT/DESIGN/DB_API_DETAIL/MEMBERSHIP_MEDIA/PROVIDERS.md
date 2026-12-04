# 공급자 확인·실제 설정의 경계

[영역 계약](../MEMBERSHIP_MEDIA.md) · 확인일 **2026-12-04**. 아래는 공식 문서/공식 저장소 조사이며 프로젝트 로그인·설정·구매·환불·합성·공급자 문의를 실행하지 않았다. 공급자 문서의 현재 동작과 과거 Medium 캡처가 다르면 재현 UI 범위는 FE/보관 자료, 실제 외부 효과는 검증된 공급자 계약을 따른다.

<a id="apple"></a>

## Apple

| 공식 근거 | 확인한 계약 | 적용·미검증 |
| --- | --- | --- |
| [Transaction](https://developer.apple.com/documentation/StoreKit/Transaction), [currentEntitlements](https://developer.apple.com/documentation/storekit/transaction/currententitlements), [finish](https://developer.apple.com/documentation/storekit/transaction/finish%28%29) | 현재 권리와 unfinished/updates가 있으며 finish는 서비스 제공 후 처리한다 | SDK success만으로 서버 권한 생성 금지. native listener는 화면 수명보다 길게 유지. 실제 SDK 버전/서명·finish 재진입 검증은 MM-E02 |
| [sync](https://developer.apple.com/documentation/storekit/appstore/sync%28%29) | 강제 동기화는 인증창을 표시할 수 있어 명시적 사용자 행동에만 사용한다 | 재로그인마다 sync 강제 호출 금지. 자동 복구는 currentEntitlements/unfinished와 서버 조정, 수동 진입 수단은 MM-H01 |
| [서명 거래 필드](https://developer.apple.com/documentation/AppStoreServerAPI/JWSTransactionDecodedPayload) | appAccountToken은 앱이 제공한 UUID, transaction/originalTransaction·product·environment·expires/revocation·price 단위가 별개다 | token을 요청 userId로 대체하지 않음. milliunits 가격만 정확히 decimal 변환; 없음은 null |
| [공식 Java verifier](https://github.com/apple/app-store-server-library-java/blob/main/src/main/java/com/apple/itunes/storekit/verification/SignedDataVerifier.java), [설치/검증 안내](https://github.com/apple/app-store-server-library-java) | Apple root chain·ES256·bundle/environment, production appAppleId 등을 검증한다 | server adapter는 검증된 payload만 domain으로 변환. local-testing/Xcode 검증 우회 모드는 운영에서 금지. 인증서/온라인 검증 실패는 unknown이며 decode-only 승급 금지 |
| [통지 응답](https://developer.apple.com/documentation/appstoreservernotifications/responding-to-app-store-server-notifications), [Server API](https://developer.apple.com/documentation/appstoreserverapi) | V2 통지를 영속 접수한 뒤 성공 HTTP를 반환하고, 장애 뒤 상태/거래/통지 이력 조회로 복구할 수 있다 | notificationUUID unique inbox; 동일 거래의 다른 통지는 별도. sandbox의 재전송 특성을 production과 동일하게 가정하지 않음. 실제 통지 누락 복구는 MM-E02 |
| [구독 등급·기간 변경](https://developer.apple.com/help/app-store-connect/reference/in-app-purchases-and-subscriptions/auto-renewable-subscription-information) | 구독 group의 등급과 기간이 upgrade/crossgrade 효력을 정한다. 다른 기간의 같은 등급 변경은 다음 갱신일 적용이다 | Member/Friend 각 월/연을 하나의 검증된 group과 tier 순서로 매핑할 설정 초안. 가격/group ID 실제 등록 없음. 예약 변경을 즉시 현재 혜택으로 쓰지 않음 |

서명 거래의 `isUpgraded`/revocation 및 서버의 현재 subscription status/renewal 정보를 함께 해석한다. active는 expiresDate, grace는 공급자 gracePeriodExpiresDate의 확인된 구간만 허용한다. billing retry만으로 기한을 연장하지 않는다. 알 수 없는 새 status/transaction type·Family Sharing/다좌석/번들 상품은 이번 앱의 단일 구매자 소유로 자동 해석하지 않고 격리한다. 가입 수단인 Apple 로그인과 구매용 Apple Account는 다른 신원이며 이메일로 연결하지 않는다.

<a id="google"></a>

## Google

| 공식 근거 | 확인한 계약 | 적용·미검증 |
| --- | --- | --- |
| [Billing 연동](https://developer.android.com/google/play/billing/integrate) | PENDING에는 혜택을 주지 않고 구매 업데이트와 재조회로 PURCHASED를 처리한다. 구독 acknowledge는 서버에서 수행 가능하다 | 새 token의 서비스 제공을 DB에 확정한 뒤 ack. 반영 실패/유실은 같은 token 재조회. 새 구매 자동 반복 금지 |
| [구독 수명](https://developer.android.com/google/play/billing/lifecycle/subscriptions) | subscriptionsv2.get을 현재 상태 근거로 사용한다. active/grace/canceled-but-not-expired와 hold/expiry를 구분한다. 종료 후 조회 가능 기간이 제한된다 | 60일 뒤 종료 token 조회를 영구 복구 수단으로 가정하지 않음. 원본 기간/검증 최소 증거를 자체 보존. 실제 grace 설정은 미확인 |
| [검증/소유 보호](https://developer.android.com/google/play/billing/security) | purchaseToken을 서버 검증·중복 검사하고 obfuscatedAccountId로 앱 계정을 결속할 수 있다 | MEM-07의 고정 난수 값 사용. token은 암호화/HMAC 검색, orderId만으로 소유권 인정 금지 |
| [subscriptionsv2 스키마](https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.subscriptionsv2) | linkedPurchaseToken·externalAccountIdentifiers·lineItems·acknowledgementState, 항목별 latestSuccessfulOrderId를 제공한다 | 교체 token의 이전 owner 확인·현재/예약 항목 분리. recurringPrice는 실제 납부액이 아니며 Google 거래 amount는 별도 검증 전 null |
| [구독 교체](https://developer.android.com/google/play/billing/subscriptions), [ReplacementMode](https://developer.android.com/reference/com/android/billingclient/api/BillingFlowParams.ProductDetailsParams.SubscriptionProductReplacementParams.ReplacementMode) | 교체 방식에 따라 즉시 청구/비례 정산/지연 적용이 다르다. deferred token도 즉시 처리할 수 있고 항목의 실제 효력은 별개다 | 모드를 임의 선택하지 않음(MM-U01). 승인된 설정이 없으면 해당 변경만 unavailable. 과거 ProrationMode 예제를 신규 구현 계약으로 쓰지 않음 |
| [Pub/Sub push 인증](https://docs.cloud.google.com/pubsub/docs/authenticate-push-subscriptions) | push JWT 서명과 audience·service-account email 등 수신 대상 검증이 필요하다 | 허용 issuer/audience/email/email_verified/exp 및 정확한 subscription/topic 배치 설정 확인. 앱 JWT와 구분. 실제 IAM/RTDN 연결 미검증 |
| [구독 acknowledge 기한](https://developer.android.com/google/play/billing/release-notes) | 신규 token의 acknowledge 기한은 PURCHASED 전환부터 계산하며 갱신 자체에 재ack를 만들지 않는다 | 통상3일보다 빨리 제공 직후 처리. sandbox의 단축 조건은 시험 설정에서 확인. pending 동안 최초 준비 시각으로 기한 계산 금지 |

서버 매핑: ACTIVE→active, IN_GRACE_PERIOD→grace, CANCELED→기간 내 active(autoRenew=false), ON_HOLD/PAUSED→inactive, EXPIRED→expired, PENDING/PENDING_PURCHASE_CANCELED→pending/해당 신규 효력 없음이다. 후자의 linkedPurchaseToken이 유효한 이전 구독을 가리키면 그 권한은 유지한다. REVOKED/voided 통지는 현재 supplier 결과로 해당 효력을 재판정한다. RTDN 이름/발생시각만으로 원본 tier를 덮지 않는다.

공식 Billing 안내는 **실제로 제공할 수 없다고 확정한 구매**를 단순 ack 기한 만료에 맡기지 않는 처리도 요구한다. 다른 계정이 남의 token을 제출한 것은 정당한 원소유자의 구매를 환불할 근거가 아니다. 해당 요청만 거절하고 기존 owner와 provider 조회로 분리한다. 공급자 검증 불명·일시 장애를 확정 미제공으로 오판해 자동 환불하지 않는다. 확정 미제공의 내부 운영 조치/안전한 원거래 지정은 MM-H01 출시 인계이며 이번에 새 사용자 환불 화면/API나 실제 revoke 호출을 추가하지 않는다.

<a id="audio"></a>

**보관 Medium의 Speechify 표시 추가 대조(2026-12-04):** [Speechify voices](https://docs.speechify.ai/build/api-reference/v1/voices/get)는 인증된 호출자가 접근 가능한 음성 ID·표시명·언어·모델을 페이지로 반환한다. [인증 문서](https://docs.speechify.ai/build/guides/get-started/authentication)는 서버 API key 사용을 요구한다. 공개 문서의 예제만으로 당시 FE 15개 이름의 실제 카탈로그 ID·음색 일치를 입증할 수 없다. key/실제 카탈로그 호출·합성은 수행하지 않았다. 아래 Polly/Azure는 대안 비교이며 Medium이 이 엔진으로 구현됐다는 뜻이 아니다. 실제 mapping, 모델·API버전 고정, 최대 본문 합성/재시도·산출물 보관 조건을 확인해야 MM-P01을 닫을 수 있다.

## 음원 엔진·15개 논리 음성

[FE listeningOptions](../../../../FE/src/features/listening/listeningOptions.ts)는 15개 이름/국가와 default Emma를 정하지만 공급자 ID를 정하지 않는다. [Polly 공식 음성 목록](https://docs.aws.amazon.com/polly/latest/dg/available-voices.html), [표준 음성](https://docs.aws.amazon.com/polly/latest/dg/standard-voices.html), [Neural 음성](https://docs.aws.amazon.com/polly/latest/dg/neural-voices.html), [Azure 음성 SSML](https://learn.microsoft.com/en-us/azure/ai-services/speech-service/speech-synthesis-markup-voice)을 대조했다. 이름 유사성은 음질·지역·동일 음성의 증거가 아니다.

| 논리 voiceId | 확인 결과 | 적용 상태 |
| --- | --- | --- |
| emma | FE US, Polly Emma는 en-GB라 그대로 같은 국가라고 표시할 수 없음. Azure en-US Emma 계열은 다른 후보 | 기본 이름/선택은 보존, 최종 provider binding 미확정 |
| matthew, salli | Polly en-US 동명 후보 확인 | 실제 region/engine 출력 검증 전 설정 후보 |
| simon, diego, stephanie | 조사한 Polly 공식 목록에서 FE 표기와 일치하는 binding 미확인 | 조용한 다른 음성 대체 금지 |
| lupe, miguel | Polly es-US 동명 후보. FE ENGLISH 섹션과 같은 언어 지원이라고 단정 불가 | 섹션 표시와 실제 발화 지원 구분·매핑 검증 필요 |
| vicki, hans, carla, giorgio, seoyeon, camila, ricardo | 동명 de-DE/it-IT/ko-KR/pt-BR 후보 확인 | 특정 엔진·지역의 실제 사용 가능성과 본문 언어 검증 필요 |

이 결과는 MM-P01이며 원래 메뉴를 삭제하거나 모든 논리 ID를 Emma로 매핑해 완료하지 않는다. server audio adapter의 입력/결과/불명/재사용 계약은 작성하되 `voice_binding_id`의 실제 값은 검증된 배포 구성만 받는다. 음성 선택은 번역 요청이 아니다. 본문 언어와 맞지 않는 binding은 명시적 실패로 처리하고 선택·기존 재생을 보존한다.

비동기 공급자 후보의 [Polly StartSpeechSynthesisTask](https://docs.aws.amazon.com/polly/latest/APIReference/API_StartSpeechSynthesisTask.html)·[GetSpeechSynthesisTask](https://docs.aws.amazon.com/polly/latest/APIReference/API_GetSpeechSynthesisTask.html)는 작업 ID와 출력 위치를 제공한다. Start 응답을 잃었을 때 임의 idempotency key 지원을 가정하지 않는다. 아직 provider가 최종 선정되지 않았으므로 특정 S3 bucket/계정도 만들지 않았다. 확인된 task ID는 결과 조회, 없으면 사전 기록한 유일 출력 위치·공급자 task 조회에서 한 작업임이 입증되는 경우만 복구한다. 입증 불가면 unknown/운영 확인이며 자동 유료 재합성 금지다. 공급자별 제한 때문에 전체 본문이 한 작업에 맞지 않으면 일부만 잘라 재생 성공시키지 않는다(MM-P01의 긴 본문 시험 포함).

<a id="assets"></a>

## Storage·Unsplash·기기

[Supabase private download](https://supabase.com/docs/guides/storage/serving/downloads)는 private 객체의 인증 읽기/기한 있는 서명 URL을 설명한다. 이 문서는 프로젝트 bucket/RLS 설정을 확인한 것이 아니다. Spring 현재 권한 검사 뒤 발급한 짧은 URL도 유효 시간 동안 bearer 권한이며 즉시 취소를 보장하지 않는다. final URL/Storage service key를 앱 원본이나 일반 로그에 저장하지 않는다.

[Unsplash API Terms §6](https://unsplash.com/api-terms)·[Hotlinking](https://help.unsplash.com/en/articles/2511271-guideline-hotlinking-images)을 다시 대조했다. API 이미지 URL 직접 사용·사용 event 의무와 별도 인프라 협의 경로는 확인했으나 앱 영속 오프라인 사본의 통지·재연결·삭제 조건을 자동 허용하는 설명은 찾지 못했다. 따라서 **CA-P03은 공급자 확인 잔여**다. CA-P02의 선택 event 복구를 offline view 통지로 재사용하지 않는다. 사진을 누락하고 전체 다운로드를 성공시킬 수 없다. 현재 공유 카드는 본문 사진을 포함하지 않으므로 이 잔여의 영향 대상이 아니다.

앱 아이콘은 기존 [AppIconStore](../../../../FE/src/features/app-icon/createAppIconStore.ts)의 read/apply·미지원·결과 일치 검사를 유지한다. 이번에는 native 모듈/스토어 실제 실행·새 SDK 호환성을 검증하지 않았다. 디스크 캐시·암호키·시계 역행·OS 삭제/복구는 기기 adapter의 수용 시나리오이며 웹 메모리 성공으로 대체하지 않는다.
