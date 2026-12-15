# 결제·미디어 테이블 상세

[영역 계약](../MEMBERSHIP_MEDIA.md) · [API DTO](CONTRACTS.md) · [공통 후보](../../DB_API_FOUNDATION/TABLE_CATALOG.md)

<a id="common"></a>

## 공통 타입·제약·저장 경계

초기 11개 업무 테이블과 후속 AUD-03·R01 MEM-10을 포함한 13개는 `app` schema와 Spring 소유 repository를 사용한다. MEM-01~06을 구체화하고 MEM-07~09를 추가하며 조건부 AUD-01/02는 서버 음원 방식으로 채택한다. SYS-01에 전문 명령을 이중 기록하지 않는다. SYS-02는 영역5 소비가 필요한 확정 사실의 인계 계약이고 이 문서에서 전체 컬럼을 다시 정의하지 않는다.

표의 N/Y는 NULL 불가/허용, `—`는 자동 기본값 없음이다. UUID는 v4, V는 bigint CHECK 1..9007199254740991, H는 bytea CHECK octet_length=32, T는 timestamptz(3)다. 모든 PK/FK 식별자는 갱신하지 않으며 **ON UPDATE NO ACTION**, 별도 표기 없으면 **ON DELETE RESTRICT**다. 설명 열은 이후 SQL COMMENT의 한글 원문이다. DB TEXT라도 표의 byte/문자 제한을 application과 CHECK에서 함께 적용한다. 모든 저장 원본의 외부 값은 검증된 adapter만 쓴다.

공통 열 C는 각 표에 실제로 포함된다: `created_at T N CURRENT_TIMESTAMP` 생성 시각, `updated_at T N CURRENT_TIMESTAMP` 마지막 승인 변경 시각. 업무 transaction은 필수 잠금 이후 얻은 같은 서버 시각을 명시하고 updated_at>=created_at을 검사한다. W를 쓰는 표는 다음 **실제 열**도 포함한다. 작업 claim만 바뀐 것을 사용자 entitlement version 증가로 계산하지 않는다.

| W 컬럼 | 타입 | NULL | 기본값 | 의미/제약 |
| --- | --- | --- | --- | --- |
| attempts | integer | N | 0 | 외부 시도 수이며 0 이상이다. |
| next_attempt_at | T | Y | NULL | 다음 시도 가능 시각이며 terminal에서는 null이다. |
| lease_token | uuid | Y | NULL | 현재 worker의 결과 반영 권한이다. |
| lease_until | T | Y | NULL | lease 종료 시각이며 token과 함께 존재하거나 함께 없다. |
| last_error_code | varchar(64) | Y | NULL | 입력 원문 없는 내부 안전 오류 코드다. |

작업 상태/원본+receipt/복원 항목 결과+부모 완료는 같은 짧은 transaction에서 확정한다. 부분 성공을 부모 실패로 되돌리지 않는다. 인덱스는 실제 조건의 후보이며 EXPLAIN·부하 검증을 했다는 뜻이 아니다. 비밀 전문은 AEAD 암호화 envelope bytea(키 ID+nonce+tag 포함), 전용 HMAC 검색키와 분리한다. 키는 DB/문서 밖 비밀 관리에 둔다. proof의 256KiB 제한은 복호화된 원문에 적용하고 저장 암호문은 envelope 여유를 포함해320KiB다. event의 원문2MiB는 암호화 후 최대2MiB+64KiB다. 이 한도는 API 원문 최대값을 암호화 overhead 때문에 거부하지 않도록 구분한 기술값이다.

<a id="db-mem-01"></a>

## DB-MEM-01 `app.product_offer`

역할: 검증 가능한 앱 상품·기간 매핑의 버전 원본. membership 소유, REQ-MEM-001~003/008/012, API-MEM-001/003/004. 지역별 표시 가격의 원본은 OS 상품 조회이며 이 행에 fixture 가격을 넣지 않는다.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 불변 매핑 버전 식별자다. |
| provider | varchar(8) | N | — | apple 또는 google이다. |
| environment | varchar(16) | N | — | sandbox 또는 production이다. |
| app_identifier | varchar(255) | N | — | 검증 대상 bundle ID 또는 package name이다. |
| product_id | varchar(255) | N | — | 공급자가 등록한 상품 ID다. |
| base_plan_id | varchar(255) | Y | NULL | Google 월/연 base plan ID이며 Apple은 null이다. |
| store_offer_id | varchar(255) | Y | NULL | Google 선택 offer ID이며 기본 판매는 null이다. |
| tier | varchar(8) | N | — | member 또는 friend다. |
| period | varchar(8) | N | — | monthly 또는 annually다. |
| subscription_group_id | varchar(255) | Y | NULL | Apple 구독 group이며 Google은 null이다. |
| mapping_version | V | N | 1 | 공급자 매핑의 공개 버전이다. |
| sale_enabled | boolean | N | false | 설정 검증 후 신규 판매 노출 여부다. |
| configuration_ref | varchar(512) | N | — | 비밀이 없는 설정 검증 근거다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK(id), unique(id,provider,environment), 활성행의 unique(provider,environment,app_identifier,product_id,coalesce(base_plan_id,''),coalesce(store_offer_id,'')); 빈 ID 금지로 null 대체 sentinel 충돌을 막는다. Apple이면 group 필수/basePlan·offer null, Google이면 basePlan 필수/group null CHECK. enum/ASCII 1..길이 CHECK. 한 등급·기간에 같은 공급자 활성 기본 매핑 하나만 허용하며 확장 offer는 명시적 설정 없으면 비활성이다. 같은 외부 SKU/base plan의 tier/period 의미는 과거 검증 거래와 일치하게 고정한다. 의미 변경은 새 외부 SKU/base plan과 새 id를 사용하고 과거 행을 보존한다. 같은 외부 키의 설정 버전만 새로 만들 경우 의미 동일성을 검증한다. 동일 외부 키(provider/environment/app/product/basePlan/offer의 null 정규화 값)와 mapping_version 조합은 비활성 행까지 unique다. 매핑 조회는 기존 transaction/operation의 offer 참조 우선, 신규 증거는 같은 외부 키의 최신 mapping_version으로 하고 과거 의미를 바꾸지 않는다. sale_enabled=false여도 과거 거래 검증 매핑은 살아 있다. 인덱스 `(provider,environment,sale_enabled,tier,period)`는 offers 조회. 삭제는 거래/시도 참조가 있으면 RESTRICT다.

<a id="db-mem-07"></a>

## DB-MEM-07 `app.membership_account`

역할: 구매자 binding·사용자별 동기화 순서·자격 변경 version. account의 app_user를 복제하지 않으며 membership 소유다. MEM 전체, MED 혜택, SHR-002/DIS-009가 소비한다. 최초 명시 구매 준비/복원 명령에서 생성하고 GET은 무행 free/version0으로 읽는다. 신규 binding 생성은 타 계정 거래의 소유 이전 근거가 아니다.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| user_id | uuid | N | — | AppUser PK/FK다. |
| apple_account_token | uuid | N | — | 사용자당 고정 무작위 Apple 구매 결속 값이다. |
| google_account_id | varchar(64) | N | — | 사용자당 고정 43자 base64url 난수 값이다. |
| entitlement_version | V | N | 1 | 검증된 구독 사실이 바뀔 때 증가한다. |
| requested_generation | bigint | N | 0 | 접수된 동기화 신호의 단조 세대다. |
| completed_generation | bigint | N | 0 | 마지막으로 반영한 동기화 세대다. |
| claimed_generation | bigint | Y | NULL | 현재 외부 조회가 확보한 세대다. |
| last_verified_at | T | Y | NULL | 해당 계정의 완료된 공급자 조정 시각이다. |
| W | 공통 작업 열 | — | — | 계정별 외부 현재 조회의 claim·재시도다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK/FK user_id→app_user.id, unique apple_account_token/google_account_id. google_account_id CHECK `^[A-Za-z0-9_-]{43}$`; 이메일/userId 원문이 아니다. 0<=completed<=requested<=JS안전정수, claimed가 있으면 completed<=claimed<=requested이며 lease와 함께 존재한다. tier/expiry/복제 entitlement JSON은 없다. pending query/준비생성만으로 entitlement_version을 올리지 않는다. `(next_attempt_at,user_id)` partial due 인덱스. AppUser 잠금 아래만 생성·세대 증가. 사용자 binding은 앱 사용자당 하나이며 구독/거래의 provider environment와 함께 조회한다. QRY-03/공개 표시/기능 자격은 서버 배포가 허용한 환경만 계산하며 production에서 sandbox 사실로 권한을 주지 않는다. 별도 환경의 사실을 저장해도 이 필터를 생략하지 않는다.

<a id="db-mem-02"></a>

## DB-MEM-02 `app.purchase_operation`

역할: 구매 의도·불명 결과·그 의도에 대한 확정 결과. REQ-MEM-003~008/010, API-MEM-003~005. client `operationId`는 이 표의 id이며 user+id 확인을 항상 한다.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 최초 전송에 고정한 구매 명령 ID다. |
| user_id | uuid | N | — | 준비를 승인한 AppUser다. |
| offer_id | uuid | N | — | 선택한 불변 매핑 버전이다. |
| request_fingerprint | H | N | — | user·명령·offer·기대 자격 version·표시 조건을 결속한다. |
| expected_entitlement_version | bigint | N | — | 준비 승인 전 조회한 version이며 0 이상이다. |
| state | varchar(24) | N | 'prepared' | prepared/verifying/pending/unknown/scheduled/confirmed/rejected다. |
| displayed_currency | char(3) | N | — | OS에서 조회해 표시한 통화의 대조 snapshot이다. |
| displayed_amount | numeric(24,9) | N | — | OS 표시 decimal 금액이며 검증된 실제 청구액이 아니다. |
| display_locale | varchar(64) | N | — | 해당 OS 표시 locale이다. |
| storefront | varchar(64) | N | — | OS가 보고한 storefront/region의 불투명 코드다. |
| proof_digest | H | Y | NULL | 처음 제출한 증거의 identity digest다. |
| proof_ciphertext | bytea | Y | NULL | 검증 전 증거의 암호화 전문이며 원문256KiB/암호문320KiB 이하다. |
| subscription_id | uuid | Y | NULL | 검증으로 연결된 동일 계정 구독이다. |
| result_transaction_id | uuid | Y | NULL | 실제 선택 효력이 확인된 경제적 거래다. |
| confirmed_at | T | Y | NULL | 연결 거래의 first_verified_at과 같은 canonical 확정 시각이다. |
| rejection_code | varchar(64) | Y | NULL | 확정 거절의 안전한 사유다. |
| version | V | N | 1 | 시도 상태 변경의 버전이다. |
| W | 공통 작업 열 | — | — | 증거 검증의 재개 상태다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK(id), unique(id,user_id). user FK→membership_account.user_id, offer FK→product_offer.id, 복합 FK(subscription_id,user_id)→subscription(id,user_id), (result_transaction_id,user_id)→verified_transaction(id,user_id). confirmed이면 result_transaction/confirmed_at 필수, scheduled이면 subscription 필수/result_transaction null, rejected⇔rejection_code nonnull CHECK. confirmed 이후 expiry/refund로 이 결과를 rejected로 덮지 않는다. confirmed 결과도 API에서는 현재 자격 별도 검사. price>=0·currency `[A-Z]{3}`·locale/storefront 1..64. 다른 payload로 같은 id면409. 검증 전문을 지워도 digest/상태/결과는 남는다. 같은 공급자 거래는 여러 operation 결과로 연결 가능하다. `(user_id,created_at DESC,id)` 결과 복구, `(next_attempt_at,id)` partial 비종결 작업 인덱스. 무증거 prepared의 시간 경과만으로 외부 미청구를 확정하지 않는다.

상태별 NULL을 반대 방향도 검사한다: **confirmed⇔result_transaction_id와 confirmed_at이 모두 nonnull**, confirmed의 subscription_id도 필수다. 다른 상태에서는 결과 거래/확정 시각이 모두 null이다. 같은 transaction 안에서 결과 거래의 subscription/선택한 상품 의미·소유자와 명령의 연결을 대조한다. 이 제약은 API의 result nonnull 조건과 일치하며, unknown 행에 확정 결과가 함께 남아 성공으로 직렬화되는 것을 막는다.

<a id="db-mem-04"></a>

## DB-MEM-04 `app.subscription`

역할: 공급자 한 구독 식별의 소유·현재 검증 snapshot. REQ-MEM-007/009~011, MEM-002/004/006~009·INT-02. Apple originalTransactionId는 한 계열, Google purchaseToken은 교체마다 달라질 수 있어 predecessor를 따로 연결한다.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 내부 구독 ID다. |
| user_id | uuid | N | — | 변경 불가능한 앱 소유자다. |
| provider | varchar(8) | N | — | apple/google다. |
| environment | varchar(16) | N | — | sandbox/production이다. |
| app_identifier | varchar(255) | N | — | 검증한 bundle/package다. |
| provider_key_digest | H | N | — | 공급자 계열 ID/token의 전용 HMAC이다. |
| provider_key_ciphertext | bytea | N | — | 재조회에 필요한 계열 ID/token의 암호문이다. |
| predecessor_id | uuid | Y | NULL | Google linkedPurchaseToken 등으로 검증한 이전 구독이다. |
| provider_state | varchar(64) | N | — | 공급자가 실제 반환한 상태다. |
| normalized_state | varchar(16) | N | — | active/grace/inactive/expired/revoked/pending/unknown이다. |
| snapshot_digest | H | N | — | 현재 검증된 정규화 상태/항목의 지문이다. |
| provider_signed_at | T | Y | NULL | Apple 서명 시각이며 Google에는 임의 생성하지 않는다. |
| verified_at | T | N | — | 외부 조회 결과 확인 시각이다. |
| history_from | T | Y | NULL | 이후 연속 구간의 검증 이력이 완전한 시작이다. |
| query_unavailable_at | T | Y | NULL | 종료 token의 조회 불가가 확정된 시각이다. |
| ack_state | varchar(16) | N | 'notApplicable' | notApplicable/pending/acknowledged/unknown이다. |
| ack_due_at | T | Y | NULL | 신규 Google 구매의 acknowledge 기한이다. |
| ack_next_at | T | Y | NULL | 현재 상태 확인 후 acknowledge 재시도 시각이다. |
| ack_attempts | integer | N | 0 | acknowledge 외부 호출 수다. |
| version | V | N | 1 | 검증 snapshot 변경 버전이다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK(id), unique(id,user_id), unique(id,user_id,provider,environment), unique(provider,environment,app_identifier,provider_key_digest). user FK→membership_account, predecessor 복합 FK(id,user_id,provider,environment)로 같은 소유/공급자/환경만 허용, 자기 참조 금지·acyclic은 application에서 체인 검증한다. provider_key_ciphertext<=16KiB. token은 1..4096 ASCII 입력 범위, 초과는 지원 확인 없이 자르지 않는다. normalized/provider 상태 매핑은 PROVIDERS 원본. Apple ack_state=notApplicable/ack_due_at=null, Google pending/unknown ack의 due는 공급자가 확인한 PURCHASED 시작으로 계산한다. 그 시각이 미상이면 due=null·즉시 운영 경보이며 처음 관측한 시각+3일로 기한을 늦춰 추정하지 않는다. ack_attempts>=0. `(user_id,environment,id)` 현재 혜택 조회, `(ack_next_at,id) WHERE ack_state IN ('pending','unknown')` worker, predecessor FK 인덱스. SDK finish 상태를 서버의 검증 원본으로 저장하지 않는다.

<a id="db-mem-08"></a>

## DB-MEM-08 `app.subscription_item`

역할: 한 구독의 현재·예약 상품과 유효 구간. Google 복수 lineItems/Apple renewal preference를 한 현재 tier로 뭉개지 않는다. MEM-002/004/006~009, MED/SHR 자격. membership 소유의 검증 snapshot이며 검증 거래 이력과 다르다.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| subscription_id | uuid | N | — | 현재 구독 snapshot의 부모다. |
| offer_id | uuid | N | — | 항목의 불변 상품 매핑이다. |
| item_role | varchar(12) | N | — | current 또는 scheduled다. |
| access_from | T | Y | NULL | 검증한 현재 효력 시작이며 예약 미확인은 null이다. |
| access_until | T | Y | NULL | 검증한 현재 효력 종료이며 예약 미확인은 null이다. |
| grace_until | T | Y | NULL | 공급자 grace의 실제 종료 시각이다. |
| effective_at | T | Y | NULL | 예약 변경의 확인된 적용 시각이다. |
| auto_renew | boolean | Y | NULL | 검증된 갱신 선택이며 미제공은 null이다. |
| revoked_at | T | Y | NULL | 현재 항목의 효력 철회 시각이다. |
| proof_transaction_id | uuid | Y | NULL | 현재 효력의 검증 경제적 거래다. |
| C | 공통 열 | — | — | snapshot 생성·변경 시각이다. |

PK(subscription_id,offer_id,item_role), FK subscription→MEM-04, offer→MEM-01, proof_transaction→MEM-03. 현재 항목은 access_until/proof_transaction 필수이며 access_from은 공급자에서 확인하지 못하면 null이다. from/until이 모두 있으면 from<until, grace가 있으면 grace>=until. scheduled는 proof_transaction=null이며 가격/청구가 확정됐다고 표시하지 않는다. 서로 다른 supplier/env/app의 offer/transaction 연결은 application에서 같은 transaction으로 검사하며 transaction의 subscription 일치도 검사한다. 이 보완 제약은 최종 DDL에서 복합 FK로 강화할 수 있지만 무검사 저장은 불가다. Google 현재 항목의 시작이 응답에 없으면 검증된 거래/history에서 구하며 모르면 access_from/history_from=null이다. 검증 관측 시각을 구매/기간 시작 원본으로 대체하지 않는다. 시작 미상이어도 공급자가 현재 active/grace임을 확인하고 종료가 미래이면 그 관측 이후의 현재 자격은 계산할 수 있다. 미확인 상태를 current 유료 행으로 생성하지 않는다.

동기화가 전체 item set을 같은 transaction에서 교체한다. 동일 snapshot 재확인은 version을 올리지 않는다. 과거 거래 FK가 이 현재 item 행을 참조하지 않아 갱신 시 과거 이력을 지우지 않는다. `(offer_id,subscription_id)` FK, `(subscription_id,item_role,access_until)` 혜택 조회. 현재 사용자에게 여러 유효 항목이 있어도 QRY-03 합집합으로 계산한다.

<a id="db-mem-03"></a>

## DB-MEM-03 `app.verified_transaction`

역할: 서명/공급자 API로 검증된 경제적 거래와 이후 철회 관측. REQ-MEM-003/006/007/010/011, MEM-002/004~009. Google token 하나가 갱신 거래 ID 하나라는 가정은 하지 않는다.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 내부 검증 거래/confirmation ID다. |
| user_id | uuid | N | — | 검증한 유일 소유자다. |
| subscription_id | uuid | N | — | 속한 공급자 구독이다. |
| provider | varchar(8) | N | — | apple/google다. |
| environment | varchar(16) | N | — | sandbox/production이다. |
| provider_transaction_id | varchar(255) | N | — | Apple transactionId 또는 Google 검증된 successful order ID다. |
| offer_id | uuid | N | — | 검증된 상품/기간 매핑이다. |
| origin_operation_id | uuid | Y | NULL | 최초 검증 때 입증된 구매 의도이며 갱신/복원/통지 선도착은 null 가능하다. 삽입 후 null도 불변이다. |
| purchased_at | T | Y | NULL | 공급자가 확인한 해당 경제적 거래의 발생 시각이며 미제공이면 null이다. |
| period_start | T | Y | NULL | 해당 거래의 확인된 유효 시작이다. |
| period_end | T | Y | NULL | 해당 거래의 확인된 유효 종료다. |
| amount | numeric(24,9) | Y | NULL | 검증된 실제 거래 금액이며 표시/차기 갱신 가격과 다르다. |
| currency | char(3) | Y | NULL | 실제 거래 금액의 통화다. |
| amount_source | varchar(24) | Y | NULL | appleTransaction/googleOrder 등 실제 금액 근거다. |
| evidence_digest | H | N | — | 검증한 증거의 digest다. |
| first_verified_at | T | N | — | 최초 검증 확정 시각이다. |
| last_verified_at | T | N | — | 마지막 검증 관측 시각이다. |
| revoked_at | T | Y | NULL | 공급자에서 확인한 권리 철회 시각이다. |
| revocation_kind | varchar(64) | Y | NULL | 공급자 정규화 철회 종류다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK(id), unique(id,user_id), unique(provider,environment,provider_transaction_id). 복합 FK(subscription_id,user_id,provider,environment)→MEM-04 동일 열, (offer_id,provider,environment)→MEM-01, (origin_operation_id,user_id)→MEM-02. nullable 순환 참조는 operation→transaction을 나중에 같은 transaction에서 채운다. providerTransactionID ASCII1..255; 금액>=0, 금액/통화/source는 모두 null 또는 모두 nonnull, 통화 `[A-Z]{3}`. period_start/end 둘 다 확인했으면 start<end. Apple amount는 milliunits/1000의 정확한 decimal, Google recurringPrice를 실제 납부액으로 복사하지 않는다. 실제 주문 금액을 별도 조회하지 않았으면 null이다. Google 구독 startTime을 갱신 거래 purchased_at으로 복사하지 않는다. 누락된 구매 시각은 null이고 first_verified_at과 구분한다.

소유/상품/확인된 구매 시각은 불변이다. 미확인 null 시각은 같은 거래의 검증 근거를 확보했을 때만 보충하며 다른 값으로 덮지 않는다. 환불 관측은 검증된 최신 supplier 상태로만 갱신한다. 기존 소유와 충돌하면 격리·기존 owner 유지. 신규 공급자 상태가 환불 취소/회복을 확정하면 revocation 관측도 재조정하며 단순 max 시각을 쓰지 않는다. `(user_id,purchased_at,id)` 회원 이력, `(subscription_id,purchased_at,id)` 거래 이력, offer/origin FK 인덱스. provider의 미확인 과거 거래를 생성해서 이력을 채우지 않는다.

<a id="db-mem-05"></a>

## DB-MEM-05 `app.provider_event`

역할: 공급자 수신 근거·중복 배제·재처리 inbox. REQ-MEM-007/011, MEM-008/009, INT-02. 앱 command receipt와 별개다.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 내부 수신 ID다. |
| provider | varchar(8) | N | — | apple/google다. |
| environment | varchar(16) | Y | NULL | 검증된 sandbox/production이며 Google 수신 직후에는 미상이다. |
| app_identifier | varchar(255) | N | — | 허용된 bundle/package다. |
| provider_event_id | varchar(255) | N | — | Apple notificationUUID 또는 검증된 Pub/Sub messageId다. |
| payload_digest | H | N | — | 동일 ID 재전송의 일치 근거다. |
| payload_ciphertext | bytea | Y | NULL | 처리 전 검증된 전문이며 해제 후2MiB 이하다. |
| event_type | varchar(128) | N | — | 원본 event 종류이며 모르는 종류를 성공 구매로 매핑하지 않는다. |
| occurred_at | T | Y | NULL | 공급자 발생 시각이며 수신 순서 판정 근거가 아니다. |
| received_at | T | N | CURRENT_TIMESTAMP | 서버 영속 접수 시각이다. |
| user_id | uuid | Y | NULL | binding 검증 후 확인한 소유자다. |
| subscription_id | uuid | Y | NULL | 확인된 관련 구독이며 아직 없으면 null이다. |
| requested_generation | bigint | Y | NULL | 이 신호가 올린 계정 동기화 세대다. |
| state | varchar(16) | N | 'received' | received/applied/quarantined/ignored다. |
| completed_at | T | Y | NULL | applied/ignored 처리 시각이다. |
| W | 공통 작업 열 | — | — | binding 확인·동기화 접수 재처리다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK(id), unique(provider,app_identifier,provider_event_id). user FK→MEM-07, 복합 (subscription_id,user_id)→MEM-04이며 subscription 존재 시 user 필수 CHECK. ID ASCII1..255. applied/ignored는 completed_at 필수, received는 null. applied는 검증된 environment 필수다. Apple은 서명 envelope에서, Google은 현재 구매 API의 testPurchase에서 환경을 확인하며 RTDN 전송 route로 추측하지 않는다. user/generation은 함께 존재, generation>=1. `(state,next_attempt_at,id)` due, `(subscription_id,received_at,id)` 추적. 외부 인증/서명/앱 검증 실패를 이 정상 inbox에 넣지 않고 보안 진단만 제한 저장한다. 유효하지만 지원하지 않는 유형은 ignored 또는 quarantined로 명시해 경보하며 무조건 entitlement를 변경하지 않는다. providerEvent↔모든 거래 join 테이블은 생성하지 않고 해당 subscription·수신 신호·동기화 세대로 연관시킨다.

<a id="db-mem-06"></a>

## DB-MEM-06 `app.membership_reconciliation`

역할: 계정 복원/재동기화 한 명령의 처리 범위와 부분 결과. REQ-MEM-010/011, MEM-006/007.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 복원 operationId다. |
| user_id | uuid | N | — | 요청한 앱 계정이다. |
| platform | varchar(8) | N | — | ios/android다. |
| request_fingerprint | H | N | — | 계정·platform·정렬된 증거 identity 집합을 결속한다. |
| state | varchar(16) | N | 'processing' | processing/complete/partial/failed다. |
| version | V | N | 1 | 항목/완료 변경 버전이다. |
| completed_at | T | Y | NULL | 모든 항목의 해당 회차 판정이 끝난 시각이다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK(id), unique(id,user_id), user FK→MEM-07. processing이면 completed=null, complete/failed이면 nonnull이다. partial은 일부 판정과 미확정/실패가 섞인 상태로, pending/unknown이 남으면 completed=null·poll 가능, 모두 판정됐으면 nonnull이다. complete는 전부 applied/noEntitlement, failed는 전부 확정 거절, 나머지 혼합 결과는 partial이다. 자식0개인 조정은 complete다. 부모 실패가 이미 반영한 항목을 롤백하지 않는다. `(user_id,created_at DESC,id)` 재진입 조회. item 수/성공수는 자식에서 계산하며 중복 수치 원본을 두지 않는다.

<a id="db-mem-09"></a>

## DB-MEM-09 `app.membership_reconciliation_item`

역할: 복원 입력 증거 또는 서버가 알고 있는 구독 하나의 처리 결과·재시도. 여러 스토어 거래를 한 boolean으로 잃지 않는다. MEM-006/007, REQ-MEM-007/010/011.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 복원 항목 ID다. |
| reconciliation_id | uuid | N | — | 부모 조정 명령이다. |
| user_id | uuid | N | — | 부모와 같은 소유자다. |
| identity_digest | H | N | — | 공급자·환경·token/거래 identity의 digest다. |
| proof_ciphertext | bytea | Y | NULL | 검증 전 제출 전문이며 원문256KiB/암호문320KiB 이하다. |
| subscription_id | uuid | Y | NULL | 검증 완료한 동일 소유 구독이다. |
| state | varchar(24) | N | 'pending' | pending/applied/noEntitlement/accountMismatch/rejected/unknown이다. |
| result_transaction_id | uuid | Y | NULL | 확인한 거래가 있으면 연결한다. |
| completed_at | T | Y | NULL | 해당 항목의 최종 판정 시각이다. |
| W | 공통 작업 열 | — | — | 확인 가능한 항목만 재개하는 작업 상태다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK(id), unique(reconciliation_id,identity_digest). 복합 FK(reconciliation_id,user_id)→MEM-06, (subscription_id,user_id)→MEM-04, (result_transaction_id,user_id)→MEM-03. accountMismatch는 상대 user/subscription/transaction FK를 채우지 않는다. applied는 subscription 필수. pending/unknown은 completed null, 나머지 nonnull. `(next_attempt_at,id)` partial pending/unknown, subscription FK 인덱스. 동일 명령의 재시도는 applied 항목을 다시 발급하지 않으며 unknown만 현재 공급자 조회로 조정한다.

<a id="db-aud-01"></a>

## DB-AUD-01 `app.audio_preparation`

역할: 현재 사용자·불변 본문·논리 음성에 결속된 비동기 준비 결과. media 소유, REQ-MEDIA-001/MEM-009, MED-002/003.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | preparation operationId다. |
| user_id | uuid | N | — | 준비 요청자다. |
| story_id | uuid | N | — | 대상 글이다. |
| revision_id | uuid | N | — | 불변 본문 revision이다. |
| representation | varchar(12) | N | — | body/elementary/middle/high/adult다. |
| voice_id | varchar(64) | N | — | FE 논리 음성 식별자다. |
| voice_catalog_version | varchar(64) | N | — | 확인한 매핑 버전이다. |
| request_fingerprint | H | N | — | 사용자·글·본문·음성·catalog 버전을 결속한다. |
| resource_id | uuid | Y | NULL | 합성/재사용하는 동일 음원이다. |
| resource_generation | V | Y | NULL | 요청이 확보한 음원 객체 세대다. |
| state | varchar(16) | N | 'preparing' | preparing/ready/failed/unknown/unavailable다. |
| version | V | N | 1 | 준비 결과 버전이다. |
| W | 공통 작업 열 | — | — | 준비·복구 claim이다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |

PK(id), unique(id,user_id), user FK→app_user, 복합 FK(story_id,revision_id)→published_revision(story_id,id), resource FK→AUD-02. resource/generation은 함께 null 또는 nonnull, ready⇒둘 다 nonnull, enum/voiceASCII1..64 CHECK. 현재 resource.generation과 다르면 과거 준비는 unavailable이고 새 객체 URL을 내주지 않는다. 권한은 매조회에 다시 확인하며 과거 ready가 URL 영구 권한이 아니다. `(user_id,created_at,id)` 결과 복구, resource FK, due partial 인덱스. 속도/위치/재생중/패널 열림을 저장하지 않는다. 최소 명령 표식은 사용자 수명, 음원 bytes 수명과 별개다.

<a id="db-aud-02"></a>

## DB-AUD-02 `app.audio_resource`

역할: 확정 본문에서 합성한 재사용 가능한 음원 메타·외부 결과 복구. 공개 음원 원본이 아니라 권한 검증 후 전달하는 파생 산출물이다. MED-002/003, REQ-MEDIA-001/NFR-005.

| 컬럼 | 타입 | NULL | 기본값 | 의미 |
| --- | --- | --- | --- | --- |
| id | uuid | N | — | 음원 자원 ID다. |
| story_id | uuid | N | — | 대상 글이다. |
| revision_id | uuid | N | — | 합성한 불변 revision이다. |
| representation | varchar(12) | N | — | 정확한 본문 표현이다. |
| input_digest | H | N | — | 제목/읽을 본문과 변환 버전의 지문이다. |
| voice_binding_id | varchar(128) | N | — | 공급자·실제 음성·엔진/설정 버전을 가리키는 불변 구성 키다. |
| state | varchar(16) | N | 'preparing' | preparing/ready/failed/unknown/deleting/deleted다. |
| provider_task_id | varchar(255) | Y | NULL | 공급자가 확인한 합성 작업 ID다. |
| output_locator | varchar(1024) | Y | NULL | 허용 저장소의 사전 예약 객체 경로이며 공개 URL이 아니다. |
| storage_key | varchar(512) | Y | NULL | 최종 private Storage 불변 객체 키다. |
| generation | V | N | 1 | 삭제/재합성 객체의 세대다. |
| duration_ms | bigint | Y | NULL | 완성 파일을 검사한 실제 재생 길이다. |
| byte_length | bigint | Y | NULL | 최종 음원 바이트 수다. |
| sha256 | H | Y | NULL | 완성 파일의 무결성 hash다. |
| mime_type | varchar(64) | Y | NULL | 확인된 audio/mpeg다. |
| last_access_granted_at | T | Y | NULL | 권한 검사를 통과한 전달 승인 시각이다. |
| protected_until | T | Y | NULL | 명시적 준비가 확보한 전달/정리 보호 기한이다. |
| W | 공통 작업 열 | — | — | 합성·확인·정리의 fencing 상태다. |
| C | 공통 열 | — | — | 생성·변경 시각이다. |
| segmentation_version | varchar(64) | N | — | 본문 추출과 유니코드 분할 규칙의 불변 버전이다. |
| segment_count | integer | N | — | 전체 본문 분할 계획에 포함된 조각 수다. |
| input_utf16_length | bigint | N | — | 전체 합성 입력의 UTF-16 길이이며 부분 생략을 검사한다. |

PK(id), unique(revision_id,representation,input_digest,voice_binding_id), 복합FK(story_id,revision_id)→published_revision. ready이면 storage_key/duration_ms/byte_length/sha256/mime 필수, duration_ms>0·byte_length>0, 모두 JS안전정수 이내. 파일 검사 전 공급자 completed만으로 ready 금지. 원본의 immutable contentVersion과 매핑이 일치해야 한다. storage_key unique, story FK/상태 due 인덱스. 동일 입력 동시 요청은 이 unique 아래 하나의 resource로 모이고 각 사용자 preparation은 별도다.

ready 조회에서 last_access_granted_at을 갱신하는 GET 부작용을 만들지 않는다. 이 두 보호 열은 **명시 준비 MED-002에서만** 최신 승인/최대 전달 기한을 기록한다. MED-003은 이미 확보한 protected_until 이내의 URL만 발급한다. 준비 승인 시 보호 24시간은 서버 재생 자료의 기술 임대이며 구독/오프라인 보존 기간이 아니다. 만료 뒤 MED-002의 새 명시 준비가 현재 접근을 재검사해 보호를 연장한다. 동일 command replay만으로 기간을 늘리지 않는다.

정리는 보호가 끝나고 진행 중 합성이 없을 때 resource 잠금으로 deleting을 확보한다. 새로운 MED-002와 같은 잠금/세대를 비교한다. 외부 삭제 후 같은 세대만 deleted로 확정하며 결과 불명은 deleting으로 재확인한다. storage key를 재사용하지 않는다. deleted 상태에서 새 승인 준비는 generation+1의 새 객체로 재합성하고 옛 preparation의 ready 표시/URL은 무효화한다. 실제 준비/Storage 미확정에 자동 반복 합성을 붙이지 않는다. [외부 음원 복구](API_MEDIA.md#audio-lifecycle)의 한계를 따른다.

<a id="storage"></a>

## DB 밖 저장·전체 역방향

| 저장소 | 자료 | 원본/수명 |
| --- | --- | --- |
| Supabase Auth | 인증 subject·세션 | account 소유, 구매 귀속 원본은 앱 binding/검증 거래다. |
| private Storage | 서버 음원·기존 AST 사진 | 음원은 media의 AUD 수명, 사진은 CA-T01 수명이다. QRY-01 사진 참조를 음원 GC에 재사용하지 않는다. |
| 배포 구성 | 15 논리 음성→검증 provider/voice/engine/지역/버전, 상품 설정, 서명 공개키 | 구성 버전별 불변. 개인 음성 선호 테이블을 만들지 않는다. |
| 기기 앱 전용 DB/파일 | manifest·항목/사진 bytes·job 세대·암호화 키 참조 | [기기 저장 계약](API_MEDIA.md#device-storage). 계정/목록/버전/소속 incarnation 분리. |
| 화면/플레이어 | 선택 플랜/주기·오류·success/welcome·배속·음성 초안·현재 위치 | 닫기/계정 전환 수명. 구매 결과 원본과 다르다. |
| OS 설치 상태 | 실제 적용 아이콘 | 서버 회원 프로필/설정과 별도이며 로그아웃으로 자동 초기화하지 않는다. |

MEM-01→상품·선택, MEM-02→의도·결과, MEM-03/04/08→검증/구독·혜택·공개 회원 표시, MEM-05→수신·재처리, MEM-06/09→복원·부분 성공, MEM-07→소유/binding·동시성, AUD-01/02→실제 재생 준비로 역추적한다. 다운로드 작업/파일, OS 아이콘, 공유 카드·grant는 이 영역의 새 DB 원본으로 추가하지 않는다.


<a id="db-aud-03"></a>

## DB-AUD-03 `audio_segment` — 조건부 내부 복구 구조

media 소유 전체 본문 분할 계획과 조각별 불명 결과. 재생 속도·위치는 저장하지 않는다.

| 컬럼 | 타입 | NULL | 기본값 | 한글 의미·제약 |
| --- | --- | --- | --- | --- |
| resource_id | uuid | N | — | 소속 음원 AUD02 FK다. |
| resource_generation | bigint | N | — | 음원 합성 객체의 고정 세대다. |
| ordinal | integer | N | — | 분할 순번으로 0부터 연속한다. |
| start_utf16 | bigint | N | — | 추출한 합성 입력의 시작 UTF-16 위치다. |
| end_utf16 | bigint | N | — | 합성 입력의 끝 제외 UTF-16 위치다. |
| input_hash | bytea | N | — | 해당 조각과 binding 및 분할 버전을 결속한 SHA-256이다. |
| state | varchar(8) | N | 'pending' | pending/sending/ready/failed/unknown 상태다. |
| provider_task_id | varchar(255) | Y | — | 공급자에게 확인한 이 조각의 작업 식별자다. |
| output_locator | varchar(1024) | N | — | 이 세대와 순번에 예약된 private 결과 경로다. |
| sha256 | bytea | Y | — | 검사 완료한 조각 음원의 SHA-256이다. |
| duration_ms | bigint | Y | — | 검사 완료한 조각의 실제 길이다. |
| byte_length | bigint | Y | — | 검사 완료한 조각 바이트 수다. |
| attempts | integer | N | 0 | 이 조각의 외부 호출 시도 횟수다. |
| lease_token | uuid | Y | — | 외부 작업 결과 확정의 fencing 토큰이다. |
| lease_until | timestamptz(3) | Y | — | 조각 작업 lease 만료 시각이다. |
| updated_at | timestamptz(3) | N | CURRENT_TIMESTAMP | 같은 세대 결과의 마지막 변경 시각이다. |

제약: PRIMARY KEY (resource_id,resource_generation,ordinal); UNIQUE (output_locator); CHECK (resource_generation BETWEEN 1 AND 9007199254740991 AND ordinal>=0 AND start_utf16>=0 AND end_utf16>start_utf16 AND end_utf16<=9007199254740991); CHECK (octet_length(input_hash)=32 AND octet_length(sha256)=32); CHECK (state IN ('pending','sending','ready','failed','unknown')); CHECK (state<>'ready' OR (num_nonnulls(sha256,duration_ms,byte_length)=3 AND duration_ms>0 AND byte_length>0)); CHECK (duration_ms BETWEEN 1 AND 9007199254740991 AND byte_length BETWEEN 1 AND 9007199254740991); CHECK (attempts>=0 AND num_nonnulls(lease_token,lease_until) IN (0,2) AND (state<>'sending' OR lease_token IS NOT NULL)). FK: resource_id → audio_resource(id), DELETE RESTRICT. ID UPDATE는 NO ACTION이다.

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)의 잠금·원자 확정·삭제 순서를 함께 적용한다. 선언 제약만으로 교차 행 완료 판정이나 외부 실행을 보장하지 않는다.


## R01 확장 — DB-MEM-04 예약 및 DB-MEM-10 이력 진행

2026-12-15 사용자 승인으로 신규 `040_membership_refresh.sql`/Flyway V5를 추가한다. 기존 V1~V4와 자격·거래 원본은 보존한다. 기존 구독에는 nullable 예약/오류/최초 실패와 기본 0의 연속 시도 횟수만 추가하며 최초 데이터 변경은 없다.

| 원본 | 열 | 책임 |
| --- | --- | --- |
| subscription | refresh_next_at | 구독별 현재 상태 재조회 예약. null과 오류 분류로 신규 발견·중단을 구분 |
| subscription | refresh_attempts, refresh_first_failed_at, refresh_error_code | 호출 전 영속 시도와 최초 미확정·안전한 분류. 다른 구독 성공이 이 실패를 지우지 않음 |
| apple_history_scan | id, app_identifier, environment, kind | 앱/환경과 notifications/transactions 작업 식별 |
| apple_history_scan | subscription_id, user_id | 거래 이력만 기존 구독·소유 복합 FK를 사용. 통지는 둘 다 null |
| apple_history_scan | window_start, window_end, completed_through | 통지 고정 구간 및 최종 완결 위치. 거래의 완료 시각은 해당 계열 조회 완료만 의미 |
| apple_history_scan | cursor_ciphertext | 전용 AAD로 암호화한 paginationToken/revision. API·로그 비노출 |
| apple_history_scan | version, lease_token, lease_until | 페이지 버전과 60초 작업 소유. 거래 이력은 MEM-07 임대도 결속 |
| apple_history_scan | attempts, first_failed_at, next_attempt_at, last_error_code | 독립 재시도·장기 미확정·안전한 오류. 오류 시 확정 페이지는 유지 |
| apple_history_scan | created_at, updated_at | 최초 생성과 마지막 진행 변경 시각 |

소유 모듈은 membership이다. `UNIQUE NULLS NOT DISTINCT(app_identifier,environment,kind,subscription_id)`로 통지 작업과 구독별 거래 작업을 각각 하나로 유지한다. 복합 FK는 `(subscription_id,user_id)`→MEM-04이며 삭제 NO ACTION이다. version 1..안전 정수, 실패 횟수≥0, 임대·구간의 두 열 동시 null, 구간 시작<종료, 암호문 1..16,384바이트, 갱신 시각≥생성 시각을 DB에서 검사한다. 실제 공급자 범위와 소유·계정 세대는 application 잠금 아래 재검사한다. due 신규 인덱스는 apple_history_scan(next_attempt_at,id)의 예약 nonnull 부분 인덱스다. subscription 최초 발견의 OR 조건과 기존 예약을 함께 조회한 대표 실행 계획에서 제안한 단일 예약 인덱스를 사용하지 않아 V5 최종안에서는 제외했다. 구독 규모가 커질 때에는 해당 실제 계획을 근거로 조회 분리와 인덱스를 함께 재검토한다. 운영 데이터 규모/DDL 잠금 예산은 격리 결과와 별도로 확인한다.
