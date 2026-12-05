# 조건부 6사안 — 기술 계약 보완

2026-12-05. [상세 설계](../DB_API_DETAIL.md) · [통합본](../DB_API_INTEGRATION.md) · [검토 기록](../../../TODO/DB_API_STAGE5_REVIEW.md#six-conditions-20261205).

FE·보관 medium의 동작, 멤버십·구독·결제·혜택 유지와 Facebook 제외를 변경하지 않는다. 이 문서는 Medium의 내부 구현을 추정한 설명이 아니라 확인된 동작을 구현할 우리 서버의 내부 계약이다. 아래 기술 결정은 채택하지만 실제 공급자 설정·관측되지 않은 제품 규칙·실행 성공을 대신하지 않는다. 과거 문서의 포괄적인 ‘기술 설계 미정’은 아래에서 해결한 범위만 좁힌다.

## 1. CA-P03 — 완전한 오프라인 사본과 외부 사진

직접 근거: [다운로드 테스트](../../../FE/src/features/downloads/publishedDownload.test.ts)의 본문·사진 완전성, [보관 다운로드](<../../../medium/flows/Library/List detail/Downloading a list/ANALYSIS.md>). 로컬 fixture의 `source:unsplash`와 로컬 번들 bytes는 실제 Unsplash API 사본의 허가 증거가 아니다.

채택: 자산 port는 실제 origin(로컬/업로드/외부 API), 원본 asset/version, 이용 근거 버전, 영속 기기 사본 허용 여부, 출처 표시, 재연결 시 검증/철회 조건을 구별한다. 근거 버전은 배포 구성의 불변 문서 식별자이며 key나 고객 개인정보를 담지 않는다. API 출처 문자열이나 일반 이미지 라이선스만으로 허용으로 승격하지 않는다. 이미 승인된 origin에는 다운로드를 제공하며 외부 사진 하나라도 미확인이면 해당 글의 완전한 패키지를 성공으로 내주지 않는다.

MED-004/005는 같은 `contentVersion`의 모든 파일에 대해 현재 자산 정책을 검사한다. manifest 생성과 bytes 전달 사이의 정책 철회도 재검사한다. bytes·길이·SHA 검증과 출처 정보가 모두 완료된 뒤 기기가 사본을 원자 교체한다. 부분 파일은 준비 자료로 취급하고 성공 목록에 넣지 않는다. 온라인 URL 서명 유효기간은 오프라인 이용권 기간이 아니다. 오프라인 중 즉시 철회를 보장할 수 없으며 재연결 검사와 로컬 제거의 실제 기기 시험이 필요하다.

대안은 사진 생략, 외부 사진의 무조건 서버 복사, 다운로드 기능 제거였다. 모두 기존 완전성 또는 외부 계약과 충돌하므로 채택하지 않는다. 새 사용자 화면·새 HTTP API·별도 사진 원본 테이블은 추가하지 않는다. 기존 Asset의 origin/attribution과 MED 패키지 계약을 사용한다.

남는 자료: 실제 사용 API 앱에 적용되는 영속 오프라인 사본·출처·사용 통지·재연결·삭제 조건을 명시한 공급자 근거. 확인 방법은 해당 앱/계약 식별자와 근거 문서를 대응시키고, 승인된 사진으로 기기 다운로드·철회·재연결을 시험하는 것이다. 이번에 문의·사본 생성은 실행하지 않았다. CA-F17과 MM-F15는 같은 CA-P03 한 사안이다.

## 2. MM-P01 — 15개 음성 매핑과 긴 본문

직접 근거: [음성 목록](../../../FE/src/features/listening/listeningOptions.ts), [재생 테스트](../../../FE/src/features/listening/createListeningStore.test.ts). 기본 Emma, 15개 논리 음성, 속도 선택과 음성 변경 시 기존 위치 보존을 유지한다. 다른 언어 메뉴가 번역 기능을 뜻하지 않는다.

### 불변 매핑과 분할

`voice_binding_id`는 공급자/계정 범위·API 버전·model·실제 voice ID·지원 입력 언어·출력 형식·사용/보관 조건을 결속한다. 카탈로그는 모든 페이지를 끝까지 조회한 자료와 15개별 표기/출력 확인 근거를 요구한다. 같은 이름만으로 매핑하거나 한 음성을 15개에 중복 배정하지 않는다. 미설정 항목은 unavailable이며 UI 선택지를 삭제하지 않는다. 자격·매핑 확인 후에만 외부 유료 호출을 한다.

채택한 내부 프로토콜:

1. 기존 불변 revision/representation에서 제목과 읽을 본문을 결정적으로 추출한다. 이미지·제어 문법·마크업 처리의 추출 버전을 입력 digest에 포함한다. 중간 공백을 버리거나 본문을 잘라 성공시키지 않는다.
2. 공급자와 API 버전의 실제 한도 이내로 문단→문장→유니코드 경계 순서로 분할한다. 문장 하나가 상한을 넘으면 grapheme 경계로 나누되 단일 grapheme도 넘으면 명시 실패다. UTF-16 offset과 공급자가 세는 Unicode code point/전송량을 별도로 검사한다. plain text를 사용하고 임의 SSML 삽입으로 발화 내용을 바꾸지 않는다.
3. AUD02에 `segmentation_version/segment_count/input_utf16_length`, AUD03에 전체 `[start,end)` 계획과 조각 hash를 **같은 TX**에 확정한다. ordinal은 0부터 연속, 첫 start=0, 이전 end=다음 start, 마지막 end=전체 길이이며 서로 겹치거나 빠지지 않는다. 분할 규칙 버전도 `input_digest`에 들어가 서로 다른 계획이 같은 자원 unique로 합쳐지지 않는다. 선언 CHECK는 각 행 범위만, 전체 연속성은 서버 TX와 검증이 담당한다.
4. parent resource→segment 순서로 잠근다. worker는 resource generation과 lease token을 확인해 sending을 먼저 commit하고 외부 합성을 수행한다. 이미 검증된 ready 조각은 재사용한다. 응답 유실·lease 만료는 unknown이며, 확인된 공급자 task/결과 식별자 또는 공급자가 보장하는 동일 멱등 요청으로만 회복한다. 공개 API에서 멱등 보장을 확인하지 못한 경우 신규 POST로 자동 재합성하지 않는다.
5. 모든 조각의 출력 길이·hash·형식과 전체 텍스트 범위를 확인하고 하나의 최종 audio/mpeg로 decode/연결/encode한다. MP3 bytes를 단순 연결하지 않는다. 최종 파일을 다시 검사한 실제 duration/byteLength/hash로 AUD02 ready를 한 번 확정한다. 일부 조각 성공은 MED-003 ready가 아니다. 취소/권한 철회/세대 변경 이후의 늦은 결과는 이전 세대 자료이며 현재 preparation에 적용하지 않는다.
6. 재생 위치·속도는 기존 기기 상태다. 전체 완성 파일만 기존 MED-003 형태로 전달하여 chunk API나 새 플레이어 UX를 요구하지 않는다. 음성 교체 중 오류는 기존 재생/선택 복구 계약을 유지한다. 시간축 차이와 기기 위치 복구는 실제 음원으로 검증한다.

이유: 본문 한도를 공급자 한 번 호출에 맞춰 줄이지 않고 전체 내용을 보존하며 실패한 조각과 불명 호출을 구분한다. 대안인 한 번 호출은 긴 본문을 처리하지 못하고, 클라이언트 직접 streaming은 기존 완성 음원·권한·결과 복구 계약을 바꾼다. 비용은 조각 메타와 최종 조합 작업이다. 병렬도·rate는 실제 계정 한도 이하의 구성값이며 일괄 숫자를 제품 제한으로 고정하지 않는다.

남는 자료: 인증된 실제 전체 음성 카탈로그, 선택한 API/model 버전·계정 한도·산출물 사용/보관 조건, 15개 매핑별 출력 비교, 경계 길이/아주 긴 본문/중간 응답 유실/세대 교체 시험. 현재 공개 Speechify 안내가 과거 Medium이 사용한 음원과 동일함을 입증하지 않는다.

## 3. MM-U01 — 스토어 구성 확인 계약

직접 근거: [구매 시트](../../../FE/src/features/membership/MembershipSheet.tsx), [구매 세션 테스트](../../../FE/src/features/membership/createMembershipSession.test.ts), [보관 구독](<../../../medium/flows/Onboarding/Subscribing to Medium/ANALYSIS.md>). Member/Friend × monthly/annually, 같은 플랜 재구매 없음, Friend→Member 직접 선택 제한을 유지한다. 로컬 월 가격은 캡처 재현 값이며 운영 스토어 값의 증거가 아니다.

제품 선택을 다시 받지 않는다. 배포 전 확인 자료를 다음과 같이 구체화한다.

| 자료 | 필수 대조 | 실패 시 범위 |
| --- | --- | --- |
| Apple 상품 내역 | bundle/environment, product ID, subscription group, Member/Friend 등급, 월/연 기간, storefront별 판매 가능/현지 가격, 변경 효력 | 불일치 상품/변경 경로만 unavailable |
| Google 상품 내역 | package/environment, product ID/basePlan ID/필요 offer ID, 기간·판매 지역·현지 가격, 실제 Billing 버전, 이전 token과 교체 mode/효력 | 미설정 변경 경로만 차단, 기존 검증 혜택 유지 |
| 검증/통지 설정 내역 | Apple 검증 대상·신뢰 체인, Google 서비스 권한·Pub/Sub audience/subscription, 앱 계정 binding | 통지 decode만으로 혜택 확정 금지 |

각 구성은 기존 상품별 `mappingVersion`·활성 집합 `offerVersion`과 근거 hash로 배포하며 비밀키는 증거 파일이나 OpenAPI에 넣지 않는다. 서버 MEM01과 기기의 스토어 ProductDetails가 같은 상품/기간/지역을 가리키는지 구매 전 확인한다. 새 카탈로그가 나와도 진행 중 purchase_operation의 구성을 덮어쓰지 않는다. 선택→구매 요청→검증 거래→현재 혜택을 분리하고, 스토어 성공 응답 유실은 같은 구매 식별자의 결과 재확인으로 복구한다.

변경 mode와 청구 효력은 실제 스토어 구성과 native 확인 화면의 결과를 서버 검증값에 대응시킨다. 공개 문서의 예시 mode를 해당 앱의 운영값으로 택하지 않는다. 아직 알 수 없는 앱 연간 SGD를 웹 USD에서 환산하지 않는다. 대안인 고정 fixture SKU/가격·일괄 즉시 승급은 실제 거래와 달라 배제한다. 실제 자료를 얻으면 조회 대조→sandbox 신규/변경/보류/취소/복원/철회 시험 순서로 확인한다. 실제 상품 생성이나 구매는 이번 범위가 아니다.

## 4. NS-U01 — 알림 분배와 Digest 일정의 복구

직접 근거: [알림 타입·기본값](../../../FE/src/features/notifications/types.ts), [Digest 저장소](../../../FE/src/features/digest/createDigestStore.ts). 17개 설정의 필드별 저장, tailored/all/off, 앱·메일 빈도 독립, 최근 10호와 원본 보존의 구분을 유지한다.

사건을 수신자 정책과 분리한다. 기존 follow/list-story/clap/response/mention은 이미 있는 kind/target만 사용한다. 사건의 actor/원본/발행 상태·수신 후보 관계와 최신 차단·권한을 검증하고, 수신 정책 버전이 허용한 후보만 선정한다. writers 이메일은 원본 발행의 이메일 통지 선택과 작가별 구독을 확인하며 단순 follow를 이메일 동의로 바꾸지 않는다. highlights 같은 선호가 있다고 관찰하지 못한 새 알림 kind를 만들지 않는다. tailored를 all로 대체하거나 event 수만큼 이메일을 보내지 않는다.

### 기존 SYS02를 사용하는 영속 분배

1. 원본 변경 TX는 `notification.fanout` root를 동일 producer/eventId로 예약한다. root scope는 원본 ID이며 notification.create 수신자 scope와 consumer로 구분된다. payload 허용 키는 `policyVersion,eventKind,selectionAsOf`이고 값은 불변 버전/등록된 kind/UTC 시각이다. 원본 본문·이메일·token은 넣지 않는다. 원본 범위별 recipient의 시간 기준은 검증된 resolver 계약이 정하며 미설정이면 root를 quarantine한다.
2. root 잠금 아래 REPEATABLE READ에서 후보 집합을 한 번 고정하고 수신자별 기존 `notification.create` outbox를 bulk insert한다. 모든 child와 root done은 한 TX다. root의 hash는 최초 payload hash를 유지하며 결과 집합 hash를 요청 hash로 덮지 않는다. child의 unique(producer,eventId,consumer,scopeId)가 수신자 manifest 역할을 한다. 성공 후 follow 변화로 후보를 다시 조회하여 추가 생성하지 않는다. rollback이면 child 0개이고 재시도 가능하다.
3. child들은 기존 pending index/lease generation으로 독립 처리한다. 일부 처리 뒤 죽어도 남은 child만 재개한다. root done을 알림 전달 완료로 해석하지 않는다. 중복 child는 같은 hash일 때만 재사용하고 충돌은 경보/격리다. 현재 접근·차단·선호·기기 binding은 생성 및 발송 시 다시 검사한다.
4. 대상이 많아 snapshot TX의 기술 시간 한도를 넘으면 전체 rollback하여 준비를 보류한다. 수신자 일부만 성공시키지 않는다. 실제 규모로 성능을 검증한 후 필요할 때 별도 audience manifest 구조로 변경한다. 현 단계에서는 기존 durable child 행이 이미 집합을 보관하므로 동일 목적의 추가 테이블을 만들지 않는다.

Digest에는 `digest.schedule` root를 사용한다. 안정 키는 `(recipient,channel,frequency,slotStartUTC,slotEndUTC)`의 정규 값으로 만든 SYS02 schedule_key SHA-256이다. event ID는 기존 UUIDv4를 유지하고 unique(producer,consumer,scope_id,schedule_key) 충돌 시 이미 영속화한 같은 task/event ID를 조회한다. hash 충돌은 보관된 정규 구간과 대조하여 거절한다. payload는 policyVersion/channel/frequency/slotStartUTC/slotEndUTC만 허용하고 수신자는 scope_id에 결속한다. 정책 버전은 payload에 결속하되 단순 구성 버전 변경으로 같은 slot을 다시 발행하지 않는다. 빈도/시간대 변경은 수신자 AppUser 잠금 아래 마지막 확정 경계 이후의 겹치지 않는 slot부터 적용한다. 기존 슬롯의 겹침은 root payload의 정규 구간과 대조하며, scheduler 최소 구간 근거는 일정 identity의 수명 동안 남긴다. 별도 scheduler 선점 여부와 무관하게 SYS02 unique가 이중 실행을 막고 NOT05의 source_task_id가 한 발행분을 고정한다. 예약 재시도는 같은 task ID를 사용한다. 슬롯·편성 정책이 없으면 실행하지 않고 fixture 08:00, UTC 자정, 임의 상위 N개를 채우지 않는다.

내부 키·원자 저장·중복 복구는 결정했다. 공개 문서에 없는 정확한 tailored 선정/빈 호 발행/발송 시각/개인화 조합은 여전히 관측 근거가 없다. 필요한 것은 해당 동작을 식별할 로컬 또는 공식 자료·적용 가능한 공급자 계약이고 새로운 기능 선택 설문이 아니다. 이 공백 때문에 확인된 선호 저장·알림 읽음·기기 연결·조회 계약을 다시 미정으로 돌리지 않는다.

## 5. NS-U02 — 입력 범위와 집계 완료의 분리

직접 근거: [통계 검증](../../../FE/src/features/story-stats/statsValidation.ts). View ≥ 5초, Read ≥ 30초, 사용자/일 중복 제거 의미, UTC·Updated daily, 정렬·paired null·전체 Lifetime 대상은 유지한다. FE userId는 작성자 소유 범위이며 독자 식별 증거가 아니다.

### 이번에 결정한 내부 계약

ANA06은 작성자별 접수 순번/인정 순번/보고서 세대의 영속 high-water다. AppUser→ANA06 잠금 순서로 증가시키고 접수 ANA03·인정 ANA04·예약 SYS02를 각각 해당 업무 TX에서 함께 확정한다. rollback한 미사용 순번은 데이터로 관찰되지 않으며 commit된 순번은 purge 후에도 재사용하지 않는다. `MAX(현재 남은 fact)+1` 방식을 폐기한다. 최초 실행 전 기존 자료가 있다면 최대값·소유권·미판정 건수 대조와 backfill을 별도 migration으로 해야 하며 이 신규 설치 DDL로 묵시 승격하지 않는다.

보고서 생성은 다음 단계로 나눈다.

1. 작성자 잠금과 짧은 REPEATABLE READ에서 ANA06의 접수 순번을 cut으로 고정하고 ANA02 building/ANA05 전체 글 manifest/ANA07을 함께 생성한다. ANA07은 작성자와 coverage를 복합 FK로 연결한다. asOf는 이때 고정한다.
2. cut 이하 입력의 pending/quarantined를 조회한다. 모든 확정 판정이 끝나기 전에는 해당 기간의 0/complete를 만들지 않는다. quarantine을 rejected로 임의 전환하여 완료 수를 맞추지 않는다. 해결 후 작성자 잠금 아래 fact watermark를 고정한다. 이 값은 building 동안 최종 고정하며 ready 뒤 바꾸지 않는다.
3. 집계는 `fact.author_sequence <= source_watermark`뿐 아니라 **source receipt.author_id 일치 및 intake_sequence <= intake_watermark**를 모두 검사한다. cut 뒤 새 입력에서 먼저 인정된 fact가 끼어들지 않게 한다. source receipt 최소 열은 이 join과 재전송 검증에 필요하므로 근거 JSON과 함께 삭제하지 않는다.
4. 실제 수집기의 활성 구간·장애 구간·서버 접수 감시 근거를 별도 운영 관측물로 확인해 collectorVersion/hash/coveredFrom/Until/gapCount를 넣는다. 근거 원문은 내부 관측 자료로 보존·접근 통제하고 클라이언트가 제공하지 않는다. 설정이 없거나 감시 자료가 없으면 NULL이다. 서버가 접수한 행 0개 또는 정상 heartbeat 한 번은 수집 구간 전체 완료 증거가 아니다.
5. pending=0, quarantined=0, 알려진 gapCount=0이고 해당 셀의 범위를 덮는 검증 근거가 있을 때만 cut seal과 셀 complete를 확정한다. ANA07 CHECK는 최소 형태를, 서버는 원본 건수·범위·policy·hash 진위를 검증한다. 알려지지 않은 과거 날짜를 0으로 채우지 않는다. 여러 구간 중 공백이 있는 보고서는 보수적으로 partial을 유지하며 누락 구간을 합쳐 완전한 하나의 범위라고 기록하지 않는다.
6. 빈 작성자는 소유글 0건이라는 명시적 snapshot으로 빈 보고서를 만들 수 있다. 이는 수집 성공 증거가 아니다. complete 셀이 있는 보고서는 seal과 범위 검증을 요구한다. 원자 ready 공개·페이지 유예·늦은 generation 차단은 기존 계약을 적용한다.
7. cut 이후의 늦은 입력은 다음 보고서 세대로 처리한다. 이전 공개 수치/제목/기간/asOf는 제자리 변경하지 않는다. 오래된 범위가 정리된 경우에는 아래 접수 종료 경계가 먼저 거절하고 새 사실을 생성하지 않는다.

이유: 인정 사실의 최대 순번만으로는 미판정 입력이나 수집 단절을 발견할 수 없다. 대안인 received_at 최대값은 동시 transaction·시계·응답 유실에서 확정 순서를 보장하지 않으며, 매번 전체 입력을 다시 계산하는 방식은 최소 원본 폐기와 충돌한다. 추가 비용은 작성자별 순번 행과 보고서별 cut 행이다. 작성자별 lock 경합/큰 기간의 batch 성능은 격리 실행 검증 대상이다.

### 여전히 확인되지 않은 측정 의미

관찰 시간의 방문 누적/날짜 분할, guest의 지속 범위와 로그인 전후 연결, 자기 글·봇 제외, 글 포함 중복 키와 작가 합산, 허용 지연/일 경계는 공개 사용자/일 설명만으로 동일 동작을 확정할 수 없다. 실제 수집기가 없는 FE에서 이를 검증했다고 하지 않는다. 이를 임의 상수나 비공개 Medium 구현 추정으로 채우지 않고 versioned recognition port의 필수 계약으로 유지한다. 누락 시 신규 수집 503과 기존 receipt 재확인만 허용한다. 공개 5초/30초 정의 자체를 다시 미정으로 돌리지 않는다.

## 6. NS-U03 — 정리할 자료와 남겨야 할 근거

기술적 수명은 목적별로 분리한다. terminal outbox의 전달 payload(일정 중복 검증에 필요한 최소 slot 근거 제외), 외부 재POST용 암호화 주소/본문, 분석 evidence, 최소 중복 receipt, 인정 사실, 공개 집계는 서로 다른 자료다. 무기한 원문 보관도, 모든 자료를 14일에 일괄 삭제하는 것도 채택하지 않는다.

| 자료 | 지금 확정한 정리 순서 | 남는 조건 |
| --- | --- | --- |
| SYS02 payload | done/suppressed 확정 후 같은 root/child와 active worker가 더 읽지 않음을 확인하고 NULL. key/hash/결과 연결은 유지하며 digest.schedule의 최소 slot payload는 구간 중복 검증을 위해 남김 | 최소 표식의 업무 identity 수명 이후 폐기 근거 |
| NOT04 재POST payload | suppressed/명백한 terminal 결과 또는 허용 재POST 창 종료를 잠금 아래 확정 → 재POST 금지 fence → 암호화 주소/본문 NULL. 이미 sending인 호출 결과를 실패로 바꾸지 않음 | 공급자 결과 조회용 ID/최소 표식의 목적별 보존 근거 |
| ANA03 evidence/visit | pending/quarantined는 정리 금지. 확정된 정책의 재판정 필요가 끝났다는 근거와 build 보호를 확인한 뒤 세 열 동시 NULL | 재판정 근거를 없애면 앞으로는 당시 사실 재합산만 가능함을 기록 |
| ANA03 최소 receipt / ANA04 fact | 자동 삭제는 아직 금지. 승인된 범위 폐기 때 ANA06 admission_closed_before를 먼저 단조 증가시키고 이전 범위 신규 접수를 거절. 이어 진행 중 build/cursor/참조를 검사 | 완전한 비식별 checkpoint/복구 근거가 없으면 fact 또는 참조 receipt 삭제 불가 |
| ANA02/05/07 보고서 | 현재 ready·진행 중 build·유효 cursor가 참조하지 않는 만료 세대만 기존 캐시 정책으로 정리. ANA07은 coverage CASCADE | 캐시 정리를 원본 보존 정책으로 확대하지 않음 |
| ANA06 순번/종료 경계 | 원본/집계 정리 후에도 유지하여 순번·폐기 구간을 다시 열지 않음 | 계정 최종 폐기 시 접근 철회와 identity 재사용 금지까지 포함한 별도 순서 |
| NOT03/05/06 받은 사건·Digest | 읽음, 화면 이탈, 최근 10호 밖 이동을 삭제 신호로 쓰지 않음 | 계정/목적별 실제 보존·폐기 범위 |

purge는 목적·자료 종류·대상 범위·근거 버전·cutoff·복구 가능 범위의 명시적 계획을 만들고 dry-run 건수/FK 참조/worker lease/활성 snapshot을 검증한 뒤 작은 transaction으로 수행하는 내부 절차다. 외부 bytes 삭제는 generation을 선점한 뒤 TX 밖에서 실행하고 확인된 동일 결과로만 확정한다. 결과 불명은 ‘삭제 완료’가 아니다. 승인된 의미 없이 정기 job이나 새 계정 삭제 API를 만들지 않는다. HMAC 처리만으로 익명화되었다고 하지 않는다.

이유: payload 삭제는 중복 방지 표식 삭제와 다르며, 집계 원본을 지우면 이전 날짜의 입력을 다시 받아 카운트할 수 있다. 대안인 원본 전체 무기한 보관과 날짜 기준 일괄 CASCADE는 목적 제한·응답 복구·FK를 함께 만족하지 못한다. 종료 fence를 먼저 두면 폐기된 날짜의 신규 인정과 순번 재사용을 방지할 수 있지만 원본 없이 임의 재집계/개별 독자 소급 삭제를 지원한다고 주장하지 않는다.

공개 Medium 정책의 유럽 추가 공개 부분에 있는 계정 종료 후 14일은 적용 문맥이 제한된 안내이며 우리 NOT/ANA/SYS 각 자료의 보존 기간이 아니다. 수신·집계 최소 자료의 보존 기간 및 백업/법적 보존·공급자 폐기 조건은 공개 자료만으로 확인되지 않은 범위로 남긴다. 이는 사용자에게 기존 기능을 다시 선택하라는 뜻이 아니다. 실제 서비스에 적용할 근거와 공급자 자료를 확보하기 전 수집/자동 원본 purge를 활성화하지 않는다.

## 7. 공식 근거·적용 조건

모두 2026-12-05 직접 확인. 공개 문서 확인은 계정 설정·호출 성공 검증이 아니다.

| 출처 | 적용 범위·차이·한계 |
| --- | --- |
| [Unsplash API Terms](https://unsplash.com/api-terms) §6/§9 | API 이미지 제공 경로·사용 통지·출처 의무. 실제 앱 영속 오프라인 허용 확인으로 확대하지 않음 |
| [Speechify Create Speech](https://docs.speechify.ai/build/api-reference/v1/audio/speech), [API Limits](https://docs.speechify.ai/build/guides/concepts/api-limits), [Voices](https://docs.speechify.ai/build/api-reference/v1/voices/get) | 현재 speech는 발화 2,000 code points/전송 20,000, stream은 발화 20,000/전송 32,000. 계정 전체 rate·concurrency와 별개. API 버전을 고정해 적용하며 실제 음성 매핑/계정 한도는 미확인. stream 선택을 강제하지 않고 본문 분할 프로토콜의 한도 검증 근거로 사용 |
| [Apple 구독 설정](https://developer.apple.com/help/app-store-connect/reference/in-app-purchases-and-subscriptions/auto-renewable-subscription-information), [Google 구독](https://developer.android.com/google/play/billing/subscriptions) | 등급/기간/변경 구성은 실제 앱과 대응 필요. 과거 캡처를 최신 상품이나 변경 모드로 덮어쓰지 않음 |
| [Medium Stats](https://help.medium.com/hc/en-us/articles/215108608-Stats), [Stats FAQ](https://help.medium.com/hc/en-us/articles/360024113314-Frequently-asked-questions-about-Medium-Stats) | 공개 임계값·중복 제거·안정 집계 구분. 현재 시간별 갱신은 로컬 Updated daily를 변경할 근거로 채택하지 않음. 내부 식별·완료 알고리즘은 공개되지 않음 |
| [Medium 이메일 설정](https://help.medium.com/hc/en-us/articles/115004745947-Adjust-email-preferences), [개인정보 정책](https://help.medium.com/hc/en-us/articles/213481328-Medium-Privacy-Policy) | 선호 종류·이메일 발행 및 적용 문맥의 보존 안내. 개인화 순위·시각·테이블별 TTL은 확인 불가 |
| [PostgreSQL 17 잠금](https://www.postgresql.org/docs/17/explicit-locking.html), [제약](https://www.postgresql.org/docs/17/ddl-constraints.html) | 행 잠금·unique/FK·NULL/CHECK 의미의 기술 근거. 행 CHECK로 교차 행/외부 효과를 보장하지 않음. 실제 서버 버전/실행은 미검증 |

## 8. 적용·검증 경계

기존 000→010→020 다음 030을 적용하는 **신규 빈 격리 DB용 통합 초안**이다. 010/020에도 열·제약 변경이 있으므로 이미 적용한 DB에 030만 붙이는 upgrade가 아니다. 실행 시 전 파일을 `ON_ERROR_STOP`으로 중단하고 실패 transaction을 rollback한 뒤 해당 격리 DB를 다시 만든다. 운영·공유 DB나 Supabase 관리 schema를 생성/변경하지 않는다. 환경 설치·변경은 이번에 하지 않는다.

HTTP 115개와 화면 동작은 유지한다. OpenAPI의 `x-conditional-contract`는 각 API의 근거·완료 금지 조건을 연결하는 설명이며 보안 검사나 서버 구현을 대신하지 않는다. 추가 DDL 3개는 내부 복구 자료다. 신규 수집·음원·공급자 기능을 자동 활성화하지 않는다. 6사안의 기술 보완 작성과 9개 행의 조건부 해소·실제 실행 통과를 분리한다.

**활성 조건의 적용 범위:** 신규 발송/편성·외부 합성·상품 구매/변경·측정 입력에 필요한 조건과 기존 조회를 구별한다. CNT-001은 수집 미설정일 때 readerContext만 생략하며 본문 조회를 막지 않는다. NOT 설정·읽음·기존 Digest, MED-001의 15개 음성 메뉴, 기존 검증 혜택/구매 결과·검증된 통계 snapshot은 해당 기존 계약을 유지한다. 새 recognition 구성이 없다는 이유로 과거 ready 결과를 삭제하지 않는다. OpenAPI의 연결 메타데이터를 모든 endpoint 공통 차단기로 구현하지 않는다.
