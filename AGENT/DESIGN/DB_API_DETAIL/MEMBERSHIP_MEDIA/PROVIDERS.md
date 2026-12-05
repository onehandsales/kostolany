# 공급자 확인·실제 설정의 경계

[영역 계약](../MEMBERSHIP_MEDIA.md) · 확인일 **2026-12-04**. 아래는 공식 문서/공식 저장소 조사이며 프로젝트 로그인·설정·구매·환불·합성·공급자 문의를 실행하지 않았다. 공급자 문서의 현재 동작과 과거 Medium 캡처가 다르면 재현 UI 범위는 FE/보관 자료, 실제 외부 효과는 검증된 공급자 계약을 따른다.

<a id="medium-baseline-20261205"></a>

## FE·보관 medium 우선 / Medium 공식 문서 보완 — 2026-12-05

[최신 사용자 결정](../../../PROJECT_SCOPE.md#medium-official-fallback-20261205)에 따라 로컬에서 이미 확인한 기능은 재선택하지 않는다. 아래는 공개 문서와 로컬 코드/분석의 대조다. 실제 스토어·음성 카탈로그·공급자 계약/계정에 접근한 결과가 아니다. 이전 검색 결과의 제목/내용보다 이번에 직접 연 공식 본문을 근거로 사용했다.

| 사안 | FE·보관 medium 근거 | Medium 공식 근거·확인일 | 적용·차이·남은 확인 |
| --- | --- | --- | --- |
| 상품·가격 | [MembershipSheet](../../../../FE/src/features/membership/MembershipSheet.tsx)·[구독 분석](<../../../../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>): Member/Friend, 월/연 탭, 월 Member 6.98 SGD·Friend 19.98 SGD. 연간은 FE에서도 price unrecorded | [Medium plans](https://help.medium.com/hc/en-us/articles/115004545567-Medium-plans), 2026-12-05 확인: 웹 USD Member 월5/연50, Friend 월15/연150. 앱 가격은 스토어별로 다를 수 있음 | 로컬 월 표시값·상품 구성을 재현 기준으로 유지. 공식 웹 연간 USD는 해당 채널 참고값이며 미수록 앱 연간 SGD를 대체하거나 환산하지 않는다. 실제 앱은 정확한 SKU의 현지화 가격을 구매 전에 표시. 스토어 상품/지역별 값 연결이 잔여이며 새 가격 설문으로 돌리지 않음 |
| 현재 플랜·변경 | [mock source](../../../../FE/src/features/membership/createMockMembershipSource.ts)·[session tests](../../../../FE/src/features/membership/createMembershipSession.test.ts): 같은 플랜 재구매 없음, Friend→Member 직접 선택 거절 | [Change your plan in the Medium app](https://help.medium.com/hc/en-us/articles/45307877984919-Change-your-plan-in-the-Medium-app), 2026-12-05 확인: 앱 구매는 해당 스토어에서 변경 확인, 청구/효력은 스토어 규칙 적용 | 기존 선택 제한 유지. 공식 페이지의 Pro Writer Tools·Friend 하향 진입은 현재 FE와 달라 추가하지 않는다. 공개 안내에 Medium의 Google ReplacementMode 값은 없음. 웹 변경 정산 규칙을 앱에 복사하지 않음. MM-U01은 동일 동작을 위한 매핑/기술 확인 잔여 |
| 듣기·음성·속도 | [listeningOptions](../../../../FE/src/features/listening/listeningOptions.ts)·[음성 변경 분석](<../../../../medium/flows/Home/Story detail/Listening to a story/Changing voice/ANALYSIS.md>): 15개 논리 음성·선택/속도, 보관 플레이어의 Speechify 표시 | [About audio](https://help.medium.com/hc/en-us/articles/4635049283351-About-audio), 2026-12-05 확인: 활성 멤버십, Listen·재생/일시정지·속도/음성 선택. 현재 도움말의 지원 본문 언어는 영어 | 기존 15개 이름/국가/선택 동작을 보존. 다국가 음성 메뉴가 번역 증거는 아님. 공식 문서는 실제 음성 ID·15개 전체 매핑·최대 본문 합성 분할을 제공하지 않음. MM-P01은 이를 확인/설계하는 기술 잔여이며 새 음성 메뉴나 임의 대체 음성을 고르는 제품 질문이 아님 |
| 오프라인 다운로드·제거 | [다운로드 분석](<../../../../medium/flows/Library/List detail/Downloading a list/ANALYSIS.md>)·[publishedDownload tests](../../../../FE/src/features/downloads/publishedDownload.test.ts): 다운로드/완료 표시와 현재 본문·파일 완전성 | [Create and manage lists](https://help.medium.com/hc/en-us/articles/214993247-Create-and-manage-lists), 2026-12-05 확인: 목록을 다운로드해 오프라인에서 읽고 같은 버튼으로 내려받은 내용을 제거 | 기능 재현은 확정. 이 도움말은 우리 앱의 Unsplash API 이미지 보관·통지/삭제 조건을 설명하지 않는다. CA-P03은 해당 외부 자산 적용 조건 확인만 남고, 다운로드 기능 채택 여부는 미정이 아님 |

**현재 공식 자료와 로컬 기준의 차이:** 직접 연 Medium plans에는 Pro Writer Tools·TK Pro와 달라진 혜택 구성이 있다. 기존 Member/Friend 구성·혜택을 그 내용으로 바꾸지 않는다. 위 두 구매 문서에 명시된 웹/앱 가격 차이와 앱의 스토어 확인 절차만 빈 계약을 보완하는 근거로 사용한다. SGD 연간 가격, 운영 SKU/판매 지역, Google 변경 모드, 실제 음성 ID, Unsplash 적용 조건은 이 공식 도움말만으로 확정할 수 없다.

**처리 기준:** 재현할 제품 동작은 위 기준으로 정해졌다. MM-U01·MM-P01·CA-P03을 사용자 제품 선택 대기로 취급하지 않는다. 공개 근거로 확인되는 계약은 설계/통합에 사용하고, 미공개 공급자 매핑과 실제 검증은 영향받는 조합에 한정해 남긴다. 기술 선택은 기존 동작을 보존하는 이유·대안·영향을 남겨 설계하며, 관찰하지 못한 Medium 내부 구현과 동일하다고 주장하지 않는다.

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

## 조건부 기술 보완 — 2026-12-05

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)을 함께 적용한다. 실제 자산 이용 근거·음성/스토어 구성은 검증된 자료에만 연결한다. AUD03 전체 본문 분할, SYS02 영속 분배/일정 키, ANA06/07 입력 cut·순번과 목적별 정리 순서를 구체화했다. 이 문서의 기존 API·화면·성공/오류 형태는 유지하며, 기술 설계 보완을 실제 실행 또는 미공개 제품 규칙 확인으로 판정하지 않는다.
