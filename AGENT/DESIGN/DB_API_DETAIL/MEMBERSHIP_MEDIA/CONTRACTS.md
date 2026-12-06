# 결제·미디어 DTO·오류·수명 공통 계약

[영역 계약](../MEMBERSHIP_MEDIA.md) · [DB](DATABASE.md) · [결제 API](API_MEMBERSHIP.md) · [미디어 API](API_MEDIA.md)

<a id="types"></a>

## 타입·필수·검증

응답 DTO의 열거 필드는 모두 필수다. `T?`는 **필수이며 null 허용**, 요청의 `optional`만 생략 가능하다. 빈 배열은 조회된 빈 집합, null은 미확인/해당 없음의 명시된 의미다. UUID는36자 정규 v4, V는 JSON 안전 정수0..9007199254740991, 시각은 UTC 밀리초 ISO8601, H는 SHA-256 lowercase hex64다. decimal은 부호 없는 `0` 또는 선행0 없는 정수+소수1..9자리 문자열이며 정수부 최대15자리다. DB numeric(24,9)와 일치한다. currency는 `[A-Z]{3}`다. Text는 유효 Unicode이며 U+0000/단독 surrogate는 금지한다. 외부 opaque proof/token은 내용 정규화·trim 금지다.

토큰을 보낸 모든 앱 API는 [ACCOUNT 인증](../ACCOUNT.md#write-protocol)을 따른다. actor는 JWT→AppUser, userId/role/binding/가격을 권한으로 받지 않는다. 개인 자원은 타인/부재 모두404, 확인된 혜택 부족은403, 상태 충돌409다. MEM-008/009는 별도 공급자 인증이고 앱 JWT로 호출할 수 없다. 환경/app ID는 배포 설정과 검증된 증거에서 결정하며 일반 요청 query로 production/sandbox를 고르지 않는다.

앱 JSON 요청은 알 수 없는 key·중복 key·잘못된 null/enum을400으로 거절한다. 외부 공급자 JSON은 문서화된 extensible parser로 미지 필드를 무시하되 모르는 **상태/유형을 성공으로 해석하지 않는다**. 보안·소유·상품 필수 필드 누락은 적용 불가다. 앱 GET은 body가 없다. 모든 개인 응답은 `Cache-Control: private,no-store`, 서버 UUID `X-Request-Id`다.

초기 기술 제한: 일반 앱 본문64KiB, 단일 proof256KiB, 복원 본문2MiB/최대20증거, 공급자 inbox2MiB, 일반 JSON 응답2MiB. proof 제출은 JSON envelope를 포함한320KiB까지다. MED-005는 기존2MiB 콘텐츠와 파일 메타 envelope를 수용하도록8MiB다. 초과413·media type415, 데이터 잘라 성공 금지다. 기존 콘텐츠 최대값을 실제 직렬화해 이 한도가 충분한지 통합 명세 검사에서 확인한다. 목록 manifest page 기본20/최대100, cursor ASCII≤2048. offers/15voices는 고정 집합으로 페이지 없음. 복원 결과는 입력20+서버 기존 구독을 처리하므로 별도 페이지를 사용한다.

rate 초기값: 계정별 준비/검증/복원 각각 분당10회, audio 준비 분당20회, 개인 조회 분당120회, manifest/package 분당120회. 같은 동작의 replay도 자원 요청으로 계산하되429는 결과 실패가 아니다. 공급자 inbox에는 앱 계정 rate를 적용하지 않고 영속 수신 용량/인증별 backpressure503으로 재전달을 요청한다. 수치는 제품 구입 횟수/다운로드 개수 제한이 아니며 MM-E01 측정 후 조정한다.

<a id="membership-dto"></a>

## 멤버십 DTO

| DTO | 필드·타입·의미 |
| --- | --- |
| Money | amount:decimal, currency:currency. OS 표시 자료 또는 명시한 공급자 실제 금액이며 두 출처를 혼합하지 않음 |
| StoreMapping | provider:apple/google, productId:ASCII1..255, basePlanId:ASCII1..255?, offerId:ASCII1..255?, subscriptionGroupId:ASCII1..255?. Apple base/offer null, Google group null |
| Offer | id:UUID, mappingVersion:V>=1, tier:member/friend, period:monthly/annually, store:StoreMapping, selection:samePlan/downgradeBlocked/managedElsewhere/changeUnavailable/available, benefits:BenefitDescription[]. 가격은 SDK 결합 전 없음 |
| BenefitDescription | code:reading/audio/offline/friendLink/customIcon/authorSupport/earnings/mastodon/customDomain/publication, mode:executable/information. reading은 기존 읽기 허용이며 새로운 paywall 아님 |
| Capabilities | audio:boolean, offline:boolean, customIcon:boolean, friendLinkForOthers:boolean. 본인 저자의 Friend Link 예외는 sharing에서 별도 적용 |
| ConfirmedPlan | tier:member/friend, period:monthly/annually, subscriptionId:UUID, confirmationId:UUID, requestId:UUID, confirmedAt:Time. requestId는 검증 거래의 originOperationId, 없으면 confirmationId를 canonical 식별자로 사용. 성공 화면의 현재 요청 ID와 같을 필요는 없으나 결과 참조와 반드시 일치 |
| ScheduledChange | subscriptionId:UUID, tier:member/friend, period:monthly/annually, effectiveAt:Time?. null은 공급자가 적용시각을 확정하지 않은 예약이며 현재 권한 아님 |
| Membership | userId:UUID, entitlementVersion:V, asOf:Time, verifiedAt:Time?, validUntil:Time?, tier:free/member/friend, currentPlan:ConfirmedPlan?, capabilities:Capabilities, activeProviders:(apple/google)[], hasMultipleActiveSubscriptions:boolean, scheduledChange:ScheduledChange?, refreshStatus:idle/processing/error. 배열은 apple→google 순/중복 없음. 예약은 가장 이른 확인 effectiveAt→subscriptionId 순 대표1개이며 미상 시각은 뒤에 정렬. 추가 구독 상태를 삭제하지 않음 |
| Purchase | operationId:UUID, userId:UUID, version:V>=1, offerId:UUID, state:prepared/verifying/pending/unknown/scheduled/confirmed/rejected, result:PurchaseConfirmation?, scheduledChange:ScheduledChange?, rejectionCode:ASCII1..64?, current:Membership, nextPollAfterSeconds:integer1..60?. confirmed면 result 필수, rejected면 rejectionCode 필수, scheduled면 scheduledChange 필수 |
| PurchaseConfirmation | confirmationId:UUID, requestId:UUID, userId:UUID, tier:member/friend, period:monthly/annually, confirmedAt:Time. 과거 구매 결과이며 current와 다를 수 있음 |
| PurchaseBinding | provider:apple/google, appAccountToken:UUID?, obfuscatedAccountId:ASCII43?, replacementMode:ASCII1..64?, existingPurchaseToken:string?. Apple는 첫 값, Google은 둘째 값 필수. Google 현재 기기의 검증된 소유 token을 SDK 변경에 써야 할 때만 마지막 값 제공하며 로그 제외. 상대 계정 token 제공 금지 |
| PreparedPurchase | purchase:Purchase, binding:PurchaseBinding. replay에서도 새 청구 허가가 아니라 이미 준비한 같은 의도의 복구 자료 |
| ReconciliationItem | id:UUID, state:pending/applied/noEntitlement/accountMismatch/rejected/unknown, subscriptionId:UUID?, confirmationId:UUID?, errorCode:ASCII1..64?. accountMismatch는 두 ID=null이며 상대 사용자 정보 없음 |
| Reconciliation | operationId:UUID, userId:UUID, version:V>=1, state:processing/complete/partial/failed, items:ReconciliationItem[], nextCursor:string?, current:Membership, nextPollAfterSeconds:integer1..60?. 항목이 없고 기존 구독도 없으면 complete+[] |

Membership free는 currentPlan=null·capabilities 모두 false·validUntil=null일 수 있다. 유료면 currentPlan과 verifiedAt·validUntil 필수다. validUntil은 만료뿐 아니라 예약 효력/현재 대표 플랜 전환 등 다음 판정 경계의 최소값이다. 현재 플랜의 확인 거래가 없는 pending을 유료 currentPlan으로 만들지 않는다. **같은 version이라도 asOf 경계가 다르면 현재값이 달라질 수 있다.** 갱신 source가 실패했어도 마지막 검증된 유효 기간 안에서만 last-known 권한을 제공하며 refreshStatus=error를 숨기지 않는다. 원본 자체를 읽지 못했거나 해석 불가면503이다.

<a id="media-dto"></a>

## 미디어 DTO

| DTO | 필드·타입·의미 |
| --- | --- |
| Voice | id:ASCII1..64, name:Text1..64, gender:Female/Male, section:FEATURED/ENGLISH/GERMAN/ITALIAN/KOREAN/PORTUGUESE, country:Text1..64, countryCode:US/GB/DE/IT/KR/BR, availability:ready/unconfigured, supportedLanguages:BCP47[], bindingVersion:ASCII1..64?. country는 United States 등 FE 표시/검색 원문. 미확정이면 마지막 값=null이며 빈 언어 배열을 전 언어 지원으로 해석하지 않음 |
| AudioPreparation | preparationId:UUID, userId:UUID, storyId:UUID, contentVersion:ContentVersion, voiceId:ASCII1..64, version:V>=1, status:preparing/ready/failed/unknown/unavailable, resource:AudioResource?, errorCode:ASCII1..64?, nextPollAfterSeconds:integer1..60?. ready에서만 resource nonnull |
| AudioResource | id:UUID, generation:V>=1, durationMs:V>=1, byteLength:V>=1, sha256:H, mimeType:audio/mpeg, streamUrl:HTTPS≤4096, expiresAt:Time. URL은 현재 권한·보호기한 내 최대60초로 발급하며 영구 캐시 키 아님 |
| ContentVersion | `cv1:<revision UUID>:body/elementary/middle/high/adult`의 기존 정확한 불변 표현 신원. 설명용 표기의 slash는 실제 값에서 대안 하나만 선택 |
| DownloadList | id:UUID, version:V>=1, compositionVersion:V>=1, publicEpoch:V>=1, name:Text1..60 codepoint, description:Text≤280 codepoint, isPrivate:boolean. 활성 owner 조회이며 description 미설정은 빈 문자열 |
| DownloadAsset | assetId:UUID?, bundleKey:ASCII1..256?, version:V>=1, origin:local/bundle/unsplash, byteLength:V?, sha256:H?, mimeType:string?, attribution:Attribution?, offlineDisposition:eligible/providerConfirmationRequired, evidenceRef:Text≤512?. assetId/bundleKey XOR, bundle은 후자만. eligible이면 양수 길이/hash/mime 필수 |
| Attribution | text:Text≤1024, photographerUrl:HTTPS≤2048?, providerUrl:HTTPS≤2048?. 링크/문구는 기존 asset 원본의 표시 계약으로 가져옴 |
| ManifestItem | storyId:UUID, incarnationId:UUID, position:V, note:Text≤32KiB UTF-8?, contentVersion:ContentVersion?, status:eligible/unavailable/rightsUnverified, bodyHash:H?, assets:DownloadAsset[]. unavailable에는 contentVersion/bodyHash=null·assets=[]·note=null, ID/position만 보존 |
| DownloadManifest | schemaVersion:1, userId:UUID, list:DownloadList, snapshotId:H, issuedAt:Time, items:ManifestItem[], totalItems:V, nextCursor:string?, offlineGrant:string≤16384. items는 position→storyId 순, 전체 페이지 같은 snapshotId |
| FileDelivery | asset:DownloadAsset, url:HTTPS≤4096?, expiresAt:Time?. bundle이면 둘 다null, 나머지는 둘 다필수. eligible 자산만 제공하며 권한·URL 만료는 별개 |
| DownloadPackage | schemaVersion:1, userId:UUID, listId:UUID, snapshotId:H, incarnationId:UUID, storyId:UUID, contentVersion:ContentVersion, body:ContentPackage, bodyHash:H, files:FileDelivery[], offlineGrant:string≤16384. 모든 필요한 사진을 포함하며 일부만 successful package로 반환하지 않음 |
| ContentPackage | story:Story. [기존 콘텐츠 DTO](../CONTENT_ASSETS/API.md#dto)의 모든 필드/NULL/타입을 그대로 재사용하며 written/reference/leveled 모두 포함. CNT-001 전송 전용 StoryRead.readerContext는 제외하여 서명된 수집 문맥을 사본/hash에 보관하지 않음. [본문/파일 hash](API_MEDIA.md#package-body)로 전체 사본을 결속 |

<a id="errors"></a>

## 오류·취소·재시도

모든 앱 오류는 `code,message,requestId,fieldErrors,retry`를 포함한다. fieldErrors는 `{path,code,message}` 배열, path는 JSON Pointer다. retry는 기존 none/sameOperation/reload/reauthenticate/later/checkOperation이다. 메시지 파싱 금지. provider 수신의 성공은200 `{"received":true}`이며 실패도 공급자 재전달을 유도할 HTTP를 사용한다. retry=none/later는 내부 진단이고 공급자의 HTTP 재전송 계약이 우선이다.

| HTTP·code | 판정·FE 처리 | 적용 API |
| --- | --- | --- |
| 400 VALIDATION_FAILED | 입력 보존, 해당 필드 수정. 같은 명령의 payload 수정은409이므로 새 의도로만 새 ID | 모든 앱 요청 |
| 401 AUTH_REQUIRED/AUTH_INVALID | 동일 세션 token refresh 최대1회, A→B→A에는 옛 명령 자동 전달 금지 | 앱 API |
| 403 MEMBERSHIP_REQUIRED/FRIEND_REQUIRED | 확인된 현재 자격 부족, 기존 멤버십 진입. 파일/재생 stop, 사본 제거는 허용 | MED/아이콘 |
| 404 RESOURCE_NOT_FOUND | 부재/타인 동일. 현재 계정의 로컬 고정 ID만 결과 재확인 | MEM-005/007, MED-003~005 |
| 409 OPERATION_CONFLICT | 같은 ID·다른 정규 의도/증거 identity. 기존 명령을 새 의도로 바꾸지 않음 | MEM-003/004/006, MED-002 |
| 409 VERSION_CONFLICT/OFFER_CHANGED | 현재 자격/상품 재조회, 선택 재승인. 청구 재실행 금지 | MEM-003 |
| 409 PLAN_ALREADY_ACTIVE/PLAN_CHANGE_NOT_ALLOWED/SUBSCRIPTION_MANAGED_ELSEWHERE/PLAN_CHANGE_UNCONFIGURED/PURCHASE_IN_PROGRESS | 현재 플랜/상품 조건 표시, 다른 상품 자동 선택 금지 | MEM-003 |
| 409 PURCHASE_ACCOUNT_MISMATCH | 요청 계정에는 미적용, 원래 소유자/이메일 비노출. 재로그인 또는 기존 복구 안내 | MEM-004/006 |
| 409 CONTENT_CHANGED/COLLECTION_CHANGED | 기존 허용 사본은 보존, 새 manifest/표현 확인. 불명 작업을 성공으로 만들지 않음 | MED-002/004/005 |
| 409 ASSET_OFFLINE_RIGHTS_UNVERIFIED | 해당 글 미완료, 허용 사본은 유지. 공급자 근거 없이 재시도 루프 금지 | MED-005 |
| 409 OFFLINE_GRANT_INVALID | 서명/대상/세대 불일치, 온라인 재조회 | MED-005 |
| 413 PAYLOAD_TOO_LARGE /415 UNSUPPORTED_MEDIA_TYPE | 입력/기존 파일 보존, 자동 자르기 없음 | 해당 요청 |
| 422 AUDIO_INPUT_UNSUPPORTED | 선택한 합성 입력의 크기/언어 미지원. retry=none, 본문을 잘라 성공시키거나 자동 재합성하지 않음 | MED-002; 기존 개별 API의 오류를 공통 표에도 연결 |
| 429 RATE_LIMITED | Retry-After 뒤 동일 조회/명령, 새 구매 UI를 열지 않음 | 앱 API |
| 503 PROVIDER_UNAVAILABLE/MEMBERSHIP_UNAVAILABLE/VOICE_NOT_CONFIGURED/VOICE_CATALOG_UNAVAILABLE/ASSET_METADATA_UNAVAILABLE | 실제 성공/Free 아님. 기존 선택·부분 사본 보존. 가능한 작업 조회/재확인 | 해당 API |
| 500 INTERNAL_ERROR | 안전한 requestId만, 확정 여부 불명은 원래 명령 조회 | 모든 API |

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"00000000-0000-4000-8000-000000000099","fieldErrors":[{"path":"/operationId","code":"UUID_REQUIRED","message":"명령 ID 형식이 올바르지 않습니다."}],"retry":"none"}
```

GET 자동 retry는 네트워크/일시5xx/429에 최초 포함3회, 1초/3초 지연+Retry-After,401 refresh는 동일 세션 최대1회만이다. 결과 poll은2/5/10초 간격 최대60초까지 한 화면에서 수행하고 이 GET retry를 중첩하지 않는다. 이후 pending 유지·명시 재확인으로 전환한다. 서버 worker 재시도와 앱의 재구매는 다르다. POST 유실은 동일 operation을 조회/재전송하되 구매창·TTS 유료 호출을 다시 실행하는 의미가 아니다.

자동 POST 전송은 최초 포함2회, GET은 위3회가 총예산이며401 refresh 뒤 원래 HTTP 재전송도 이 횟수에 포함한다. SDK/interceptor/query library retry를 중첩하지 않는다. 요청30초·묶음60초, refresh/대기도 묶음에 포함한다. 긴 Retry-After는 화면이 닫혀도 조기 재요청하지 않는다. 이 수치는 초기 기술값이며 worker의 공급자 재조회 예산과 구분한다. 원문 body/파일은 UTF-16/byte 제한을 각 원본 DTO에 맞추고 모든 버전 상한 초과는409 VERSION_EXHAUSTED(none)다.

응답 적용은 userId·캡처한 Auth session/revision·source 세대·현재 대상·operation ID를 확인한다. 닫기/뒤로/계정 교체는 UI 적용을 막되 접수된 서버 처리는 계속 복구한다. error/unknown 응답을 받고 최신 current를 과거 선택값으로 덮지 않는다. 구매 성공 UI는 result와 currentPlan의 confirmation/tier/period·계정 일치 및 현재 자격을 확인한 뒤에만 가능하다. 과거 성공 조회는 현재 무료 사용자에게 환영 화면을 다시 띄우는 신호가 아니다.

## 조건부 기술 보완 — 2026-12-05

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)을 함께 적용한다. 실제 자산 이용 근거·음성/스토어 구성은 검증된 자료에만 연결한다. AUD03 전체 본문 분할, SYS02 영속 분배/일정 키, ANA06/07 입력 cut·순번과 목적별 정리 순서를 구체화했다. 이 문서의 기존 API·화면·성공/오류 형태는 유지하며, 기술 설계 보완을 실제 실행 또는 미공개 제품 규칙 확인으로 판정하지 않는다.
