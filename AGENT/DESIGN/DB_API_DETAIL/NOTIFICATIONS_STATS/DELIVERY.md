# 사건 전달·발송·기기 연결·수명

[영역 목차](../NOTIFICATIONS_STATS.md) · [DB](DATABASE.md) · [API](API_NOTIFICATIONS.md) · [공급자 근거](PROVIDERS.md). 기준일 2026-12-04. 아래 절차는 설계이며 worker·실제 전송은 미구현/미검증이다.

<a id="events"></a>

## 1. 사건과 알림·발송을 분리한다

producer의 업무 commit에 SYS02를 함께 넣는다. `producer/eventId/consumer/scopeId`가 처리 단위이며 같은 업무 사건이 알림 생성과 발송 준비를 각각 요구할 수 있다. eventId만 unique로 만들지 않는다. 원본이 rollback되면 작업도 없다. 외부 호출·다른 모듈 repository 수정은 그 transaction에 넣지 않는다.

내부 입력은 `schemaVersion:1`, UUID eventId/sourceId/actorId(시스템 사건은 null), UTC occurredAt, 안전 정수 sourceVersion, 등록된 eventType 및 typed target이다. 업무 사건 producer는 account/content/library/community/membership 중 등록된 값만 허용하며, 후속 발송·집계 작업에는 notification/analytics 내부 producer도 허용한다. 업무 사건의 target은 notification DB의 writer/story/list/response 조합과 같다. device.challenge는 challengeId, analytics.build는 작성자/고정 정책/인정 사실 watermark, digest.publish는 확정 편성 입력을 사용하는 소비별 schema다. 이 내부 작업에 가짜 actor나 활동 알림 target을 채우지 않는다. 검증된 멤버십 변경은 membership source 참조와 자격 버전만 전달하고 알림 종류로 임의 변환하지 않는다. 토큰·이메일 주소·제목·본문·가격·구매 증거를 event payload에 복제하지 않는다. 원본 공개 port에서 확인한다.

| 내부 작업 | 업무·원자적 효과 | 정책/중복 경계 |
| --- | --- | --- |
| notification.create | 수신자 정책 평가 → 현재 대상 접근 검사 → NOT03 삽입+NOT07 증가+작업 done | `(recipient,eventId)` unique. 이미 있으면 읽음/문구/시각을 초기화하지 않는다. NS-U01 미설정은 quarantined이며 임의 수신자 선정 없음 |
| delivery.prepare | 채널별 수신 조건·목적지·정책/템플릿 확인 → 고정 payload/hash와 NOT04 queued 생성+작업 done | `(sourceTask,channel,destinationKey)` unique. 알림함 생성 성공이 실제 발송 성공이 아님 |
| digest.publish | 후보/순서 검증 → NOT05+NOT06 전체 commit+후속 발송 task+작업 done | 사용자·발행 사건별 1회. 빈 발행분은 정책이 허용할 때만; NS-U01 전에는 자동 편성하지 않는다 |
| analytics.build | 인정 사실 watermark와 정책을 고정한 집계 세대 생성 | STA GET은 이 작업을 새 측정으로 만들지 않는다. [통계 계약](ANALYTICS.md#aggregation) |
| device.challenge | 토큰 소유 확인 데이터 전송 | 일반 활동 알림·Digest와 독립. 동일 challenge nonce 반복은 업무 효과가 없는 검증 메시지 |

NS-U01이 정의할 정책 표는 사건 종류별 recipient 산출·자기 알림·채널·선호 필드·묶음 기준·현재 접근·발행 일정을 포함한다. 현재 `follow/response/mention/clap/list-story`의 UI 지원과 실제 발생 정책은 다르다. `tailored`를 `all`로 대신 처리하거나 임의 추천 알고리즘을 확정하지 않는다. 정책 미설정은 모니터링 가능한 보류이며 “발송 성공”이 아니다.

정책이 정한 수신자별 scopeId로 작업을 분리한다. 대량 fan-out의 수신자 snapshot·진행 cursor·누락 없는 재개는 NS-U01의 정책 입력과 함께 구체화해야 하며, 현재 원본에 없는 수신자를 임의 선정해서 발송을 활성화하지 않는다. 단일 수신자 처리 계약과 이 조건부 확장 경계를 구분한다. notification.create가 성공하면 필요한 delivery.prepare 작업을 같은 commit에 기록하고 실제 채널 처리는 그 작업이 소유한다.

claim transaction은 즉시 commit하고 업무 transaction은 수신자/작성자 잠금부터 시작한다. outbox row를 잠근 채 AppUser 잠금을 기다리는 역순을 만들지 않는다.

소비자는 짧은 transaction에서 `FOR UPDATE SKIP LOCKED`로 SYS02 작업을 claim하고 그 행의 generation을 올린다. NOT04 발송 claim의 lease_generation과 구분한다. 초깃값 lease60초, 외부 call timeout10초, 지수 backoff+jitter 최대1시간, 명백한 일시 실패의 자동 시도 최대8회 후 quarantine은 기술 운영 기본값이다. Retry-After가 더 크면 우선한다. 업무 transaction의 deadlock 재시도2회와 외부 전송 재시도는 별도다. 완료 결과는 현재 lease generation에만 적용한다. lease가 끝났다는 이유로 이미 외부 호출을 시작한 발송을 새로 보내지 않는다.

<a id="installation"></a>

## 2. 설치·토큰·계정의 연결

기기는 UUID installationId와 256bit 난수 installationProof를 보안 저장 adapter에 함께 저장한다. proof는 Base64url43자이며 로그·분석 이벤트·응답에 노출하지 않는다. 서버는 key version이 있는 HMAC만 저장한다. generation은 기기에서 원자적으로 증가시키고 요청 전 저장한다. 계정 전환/토큰 교체/해제마다 새 generation이며 현재 값 유실 시 NOT010으로 복구한다. proof까지 잃으면 새 설치 ID로 시작한다. Auth session은 계정 ID와 별도로 구분한다.

1. 신규 설치의 register는 proof를 최초 연결하고 generation을 수락한다. 이미 존재하는 설치는 proof 일치와 더 높은 generation이 필요하다. 같은 generation의 다른 payload는409, 같은 완료 operation은 receipt 재생이다.
2. 같은 설치의 **이전에 소유 확인한 동일 토큰**은 새 활성 Auth session으로 원자적으로 연결할 수 있다. 이전 작업/발송은 이전 generation과 session을 참조하므로 무효다. 새 토큰/새 설치는 pending이며 일반 발송하지 않는다.
3. pending에는 NOT08 challenge(256bit nonce,10분 기술 만료)를 만들고 SYS02 검증 전송을 같은 transaction에 넣는다. API에는 challenge ID/만료만 반환한다. nonce는 token으로 향한 데이터 push에만 담는다. UI 제목/본문·사용자 이름·이메일·글 내용은 넣지 않는다. 해당 앱 설치의 현재 계정·generation에만 confirm한다.
4. confirm은 JWT 현재 session, proof, challenge user/session/generation/nonce/만료 및 현재 NOT02 generation을 모두 검사한다. current generation이 바뀐 challenge는 superseded다. nonce를 알더라도 이전 계정 session으로 새 연결을 탈취할 수 없다.
5. 같은 provider/env/token의 이전 설치가 있으면 관련 설치 UUID 순으로 잠근 뒤 조건을 재검사한다. 새 설치를 active로 만들고 이전 설치를 invalid로 바꾸며 해당 pending challenge를 폐기한다. 이전 설치의 generation+version도 증가시켜 오래된 응답을 차단한다. token unique 경쟁의 패자는 새 transaction에서 다시 조회한다. 기존 설치의 소유 확인 실패만으로 다른 설치를 무효화하지 않는다.
6. confirm과 terminal challenge 민감값 제거, NOT02 변경, SYS01 성공 기록은 함께 commit한다. 응답 유실 후 같은 operation은 재생되고 NOT010에서도 active를 확인한다. challenge가 소모된 뒤 새 operation의 재확정은 현재 동일 연결이면 현재 상태를 반환하며, 그 외409다.

등록 취소/뒤로가기는 제출된 연결을 취소하지 않는다. OS denied/undetermined/unsupported 등록은 수신 가능한 상태로 만들지 않으며 명시 해제 또는 새 generation으로 token/owner를 비운다. provisional은 native adapter의 실제 허용 의미를 유지하고 새 권한 팝업을 자동 호출하지 않는다. OS가 백그라운드 검증 메시지를 전달하지 않으면 pending을 유지하고 앱 foreground 복귀에서 재시도한다. 기술적으로 보장되지 않는 수신을 가입·로그인 실패로 만들지 않는다.

NOT007 해제는 현재 owner+session과 proof, expectedRegistrationGeneration을 모두 요구한다. 오래된 해제는 이후 등록을 지우지 않는다. A→B→A는 generation1→2→3이며 A의1번 등록/해제/confirm/발송 응답은3번에 적용되지 않는다. 세션 revoke 전 해제를 시도하고 실패는 별도로 알린다. 이미 세션이 사라진 경우 발송기는 account port로 차단하고 설치가 다음 등록될 때 정리한다. logout 화면에서 해제가 실패해도 인증 보안을 위해 사용자가 sign-out을 완료할 수 있어야 하며, 서버 수신 차단은 Auth session 검사와 함께 보장한다. 현재 FE 화면/흐름 추가를 요구하지 않는다.

토큰 무효 응답은 `installationId+registrationGeneration+tokenDigest`가 원래 발송 대상과 일치할 때만 invalid로 만든다. 새 토큰을 이전 DeviceNotRegistered/UNREGISTERED 오류로 무효화하지 않는다. 설치 표식을 일정 일수 뒤 지우면 오래된 register가 재생될 수 있으므로 proof와 세대 fence는 설치 identity 수명 동안 유지한다. 실제 개인정보 폐기 때는 재사용 금지된 설치 ID 표식과 신규 등록 절차를 함께 처리한다.

<a id="dispatch"></a>

## 3. 발송 직전 검사와 철회 경계

NOT04의 한 행은 논리 발송1개다. 공급자 발송 시각·TTL·템플릿은 정책 버전이 준비되어야 하며 미설정이면 queued로 무한 대기시키지 않고 운영 보류로 격리한다. 재시도마다 새로운 행/키를 만들지 않는다. 수신자 AppUser 잠금 하에 선호의 해당 필드, 필요한 follow/email 선택, 차단·대상 현재 접근, 검증 이메일 또는 active 설치+generation+Auth session을 확인한다. Auth는 session 행 존재뿐 아니라 실제 적용된 최대 수명/비활동 만료도 판단해야 한다. 확인할 수 없으면 보내지 않는다. delivery.prepare에서 목적지 HMAC·정책/템플릿·immutable provider payload/hash를 queued와 함께 고정한다. sending claim에서는 현재 조건을 다시 검사하고 그 payload를 그대로 사용한다. 목적지/문구가 달라져야 한다면 같은 논리 발송의 payload를 덮어쓰지 않고 미전송 작업을 억제한다. claim은 commit한 후 외부 호출한다.

외부 호출 직전 다시 현재 binding/수신 철회를 확인한다. 취소가 먼저 commit되면 suppressed로 종료한다. **마지막 검사 이후 공급자 호출 사이의 철회를 DB transaction으로 원자화할 수는 없다.** 이미 공급자가 접수한 메시지는 회수 보장하지 않는다. 그 한계 때문에 push에는 용도별 불투명 참조와 설치 generation을 넣고 잠금화면에는 민감한 대상 내용 없이 일반 안내만 사용한다. 활동 알림은 notificationId와 NOT002, Digest는 issueId와 NOT009의 본인 소유/현재 접근 검사를 사용한다. Digest 발행이 활동 알림 NOT03 행을 필요로 한다고 가정하지 않는다. 앱은 현재 session/generation을 먼저 확인한다. 기존 Digest 화면·최근10호 선택 규칙과 수신 handler 연결은 후속 adapter 검증 대상이며 새 과거 조회 UI를 추가하지 않는다. 계정이 다르면 표시/이동하지 않는다. 이메일은 전송 당시 권한으로 준비되며 도착 후 철회된 내용을 회수할 수 없으므로 본문 원문을 복제하지 않고 인증 후 현재 대상 조회 링크를 사용한다. 구체 템플릿은 NS-U01의 운영 내용이다.

불명 작업이 있는 동안 같은 사건의 새로운 recipient/destination으로 자동 재발송하지 않는다. 새 기기 세대는 기존 논리 발송의 새로운 재시도 대상이 아니다. 재시도 중 선호·토큰·메일 주소가 바뀌면 아직 미접수임이 확인된 요청만 suppress하고 결과 불명은 reconciliation 대상으로 유지한다. 과거 payload를 새 토큰/주소로 바꾸어 같은 idempotency key를 재사용하지 않는다.

| NOT04 상태 | 의미·전이 |
| --- | --- |
| queued | 아직 외부 요청 없음. 철회되면 suppressed, claim하면 sending |
| sending | 외부 호출 시작 가능. 프로세스 종료/timeout 뒤 원격 미접수라고 추정하지 않음 |
| accepted | 공급자가 ID를 반환하여 접수 확인. 실제 도착은 미확인 |
| handedOff | Expo receipt의 APNs/FCM 인계 확인. 기기 수신 성공이 아님 |
| delivered | 이메일 공급자가 수신 메일 서버의 수락을 보고함. 사용자의 열람/받은편지함 위치는 미확인 |
| rejected | 명확한 영구 거절/실패. 같은 실패를 성공으로 덮지 않음 |
| suppressed | 전송 전 현재 조건 불충족. 전송 시도를 실행하지 않음 |
| unknown | 호출 결과·최종 상태 불명. 성공/실패로 임의 확정하거나 새 ID로 재발송하지 않음 |

공급자 늦은 결과는 목적지/요청/현재 lease를 검증한 같은 행의 관측 결과로 남긴다. 철회 후 accepted 결과가 도착해도 현재 설치를 되살리지 않는다. `accepted→unknown`은 확인된 접수를 지우지 않고 최종 전달 확인 불명 사유를 last_error_code로 남긴다. unknown→accepted/handedOff/delivered/rejected는 같은 원격 ID/동일 멱등 결과로 증명할 때만 허용한다. 알 수 없는 공급자 enum은 성공 매핑하지 않는다.

### Expo 경계

ticket ID가 있으면 동일 ID의 receipt 조회를 재시도한다. 15분 뒤 조회를 기본으로 하고 공급자24시간 보관 한계 전에 처리한다. ticket을 잃은 요청의 결과를 idempotency key로 조회/재생하는 보장은 확인되지 않았다. 그러므로 일반 알림은 unknown으로 보류하고 새 발송을 금지한다. provider가 명백히 거절한 일시 오류만 동일 논리 행에서 재시도한다. 외부 호출 전 중단임을 입증할 수 없는 worker lease 만료도 unknown이다. 네트워크 라이브러리의 POST 자동 재시도는 끈다.

challenge는 사용자 알림이 아닌 동일 nonce의 검증 데이터이므로 만료 전 중복 전송을 허용하되 최대8회 기술 한도와 TTL 잔여시간을 적용한다. 공급자 중복 전달 자체를 막는 보장은 없으며 confirm의 원자적 소비로 업무 중복을 막는다. 일반 push의 TTL은 NS-U01의 시의성 정책으로 정하고 공급자 기본4주를 제품 정책으로 채택하지 않는다.

### Resend 경계

key=`delivery/<deliveryId>`(256자 이하), 같은 destination·본문·sender·headers의 고정 payload를 사용한다. first_attempt_at은 외부 호출 전에 기록하며 최초 시도부터23시간 이내에만 동일 key/payload 재요청을 허용한다. 이는 공급자24시간 멱등 창에 여유를 둔 기술값이고 저장 보존 정책이 아니다. 전송 철회가 있으면 복구 목적이라도 재요청하지 않고 ID가 있을 때 조회만 한다.

ID가 있으면 Retrieve Email의 last_event를 조회한다. ID가 없고 창이 지났으면 unknown으로 격리하고 자동 재발송하지 않는다. 조회 실패/404만으로 미발송이라 단정하지 않는다. 409 concurrent 요청은 동일 key로 지연 재시도, payload 불일치는 구현 오류로 quarantine한다. delivered 이후 open/click는 전송 성공을 취소하지 않으며 사용자 열람 통계를 이 서비스 Views/Reads로 사용하지 않는다. Resend last_event의 queued/scheduled/sent/delivery_delayed는 accepted의 관측 상태, delivered/opened/clicked/complained는 전달 확인(열람 통계 아님), bounced/failed는 rejected로 매핑한다. provider suppressed는 전송 미실행이 확인된 suppressed다. email accepted에는 provider ID를 보존하고 delivery_delayed 때 자체 신규 POST를 하지 않는다. 초기안은 ID 조회 polling이며 웹훅 수신 API를 추가하지 않는다. 규모 때문에 webhook이 필요해지면 서명·이벤트 중복·순서·저장 계약을 별도 확장한다.

<a id="digest"></a>

## 4. Digest 편성·발행·조회

digestFrequency는 앱 발행 빈도이고 emailFrequency는 Digest 메일 빈도다. digestPush/emailDigest/emailEnabled 및 작가별 email 선택과 각각 독립이다. push off가 기존 알림함/Digest를 지우지 않고 emailEnabled off는 하위 선택을 삭제하지 않는다. 시트 Done만 선택 명령을 보낸다. 취소/뒤로가기는 미제출 값만 폐기한다.

NS-U01이 후보 선택·발행 시간대/일정·빈 호 처리·메일 주기를 제공해야 scheduler를 활성화한다. 같은 기간을 임의 `Daily=매일 UTC00시`로 해석하지 않는다. 한 발행분의 entry 순서는 발행 시 고정하고 관련 행+issue를 함께 commit한다. 삽입 중 장애는 부분 발행분을 노출하지 않는다. 최근10호 목록과 발행분의 저장 수명은 별개다. 조회 시 접근·차단/음소거는 최신으로 필터하며 원본 발행 항목은 바꾸지 않는다. Show less를 Digest 필터에 추가하지 않는다. 삭제/비공개 항목 제외로 빈 화면이 될 수 있으며 접근 실패와 실제 빈 목록은 구분한다.

<a id="retention"></a>

## 5. 저장·삭제·보존과 운영 관측

| 자료 | 유지/정리 조건 | 미확정·재처리 제한 |
| --- | --- | --- |
| NOT01/03/05/06 | 계정 선호·받은 사건·발행 원본. 화면 이탈/읽음/최근10호 밖 이동으로 삭제하지 않음 | 실제 보존/탈퇴 폐기는 NS-U03. 현재 자동 기간 삭제 없음은 무기한 보관 승인 아님 |
| NOT02/08 | 해제는 목적지·owner 제거와 fence 유지. terminal challenge의 암호화 token/nonce는 같은 commit에서 제거 | 재설치 새 ID와 기존 토큰 교체를 함께 처리. nonce 해시/최소 receipt는 재전송 판단용 |
| NOT04 | provider ID/목적지 HMAC/결과·최소 시도 표식과 재POST용 주소/본문을 분리. 허용 재POST 종료 뒤 주소/본문 제거 가능 | unknown도 원문 무기한 보존 사유가 아님. ID 조회에 필요한 최소 근거는 따로 유지. 실제 보존 기간 NS-U03 전 미확정 |
| SYS01/02 | 결과 참조·canonical hash·키와 consumer/최종 상태는 그 업무 identity의 재전송 가능 수명 동안 유지 | 응답 캐시 제거와 최소 표식 제거를 분리. 정리된 키 재사용은 새 업무로 수락하지 않음 |
| ANA03/04 | 정책별 인정 중복 근거·집계 원본. 재집계/늦은 입력 허용 기간 안에서 삭제 금지 | NS-U02/03 없이는 실제 수집하지 않음. 원본 정리 전 불변 checkpoint와 인정 중복 fence의 별도 설계/검토 필요 |
| ANA01/02/05 | 현재 ready 세대 유지, 과거 페이지 세대는 cursor15분 종료 후 제거 가능 | 원본 fact 삭제와 다름. 진행 중 build/referenced generation은 GC 제외 |

기술안의10분 challenge·15분 cursor·23시간 복구 창·worker lease를 사용자 데이터 보존 기간으로 복사하지 않는다. expired cursor는409이며 원본 삭제가 아니다. snapshot cleanup은 reader와 같은 generation 참조를 검사한다. 정리 worker도 적은 batch/조건부 DELETE/결과 기록을 사용하고 외부 호출을 transaction 안에 넣지 않는다.

**불명 발송의 정리:** Expo ticket 유실은 일반 알림 재POST를 허용하지 않으므로 결과 불명이라는 이유만으로 주소/본문 암호문을 계속 보관하지 않는다. Resend는 철회 또는23시간 복구 창 종료로 재POST가 닫히면 원문과 최소 provider ID/hash/상태를 분리할 수 있다. 만료를 delivered/rejected로 바꾸거나 새 키로 다시 보내지 않는다. 공급자 조회가 끝나지 않아도 ID 기반 조회에 불필요한 원문까지 보존해야 하는 것은 아니다. 별도 조사 보존이 필요하면 NS-U03의 목적/기간 근거가 필요하다. 로컬 삭제가 공급자 사본 삭제를 보장하지 않는다.

**삭제·재생 경계:** NOT03/05의 원본을 향후 보존 계약에 따라 정리해도 SYS02 완료 표식을 제거해 같은 사건을 다시 생성하지 않는다. 알림 원본 정리는 NOT07 버전/미읽음 결과와 함께 일관되게 처리해야 한다. ANA03/04 최소 표식·사실의 자동 purge는 허용하지 않는다. 순번은 ANA06 영속 high-water로 분리했으며 사실의 MAX를 다시 계산하지 않는다. 근거가 사라진 기간은 재집계0으로 복원하지 않는다. 백업 복구도 삭제/철회와 중복 방지 표식을 대조한 뒤 공개·발송을 재개하는 실제 검증 대상이다. 이 문단은 새 삭제 기능이나 보존 기간을 정하지 않는다.

계정 폐기는 현재 계정 영역의 정책/참조 순서를 따른다. Auth 계정 삭제를 전체 업무 행 CASCADE로 연결하지 않는다. 수신 원본·거래·댓글 보존과 분석 삭제 의미가 다르므로 익명화·삭제·집계 재생성 범위를 NS-U03에서 연결한다. 기술 기본값으로 개인정보 영구 보존 또는 사용자 글 삭제를 추가하지 않는다.

관측은 task/delivery/event ID, consumer, state, 시도 수, 지연, lease 충돌, quarantine 수, cursor 만료, 집계 watermark/완료 cell 수를 사용한다. 이메일·token·proof·nonce·JWT·본문·readerContext는 로그/trace에서 제외한다. unknown 급증·최고 대기시간·중복 억제·session 확인 불가를 경보한다. 운영 재처리는 같은 source/task/key를 유지하며 원격 결과 불명에 “다시 보내기”를 기본 제공하지 않는다.

## 6. 구현 시 수용 시나리오

| ID | 정상 판정 |
| --- | --- |
| NS-D01 | producer commit 직후 종료해도 task가 남고, 같은 사건 재수신 시 notification/delivery가 중복 생성되지 않음 |
| NS-D02 | send 응답 유실·worker lease 만료 때 Expo는 unknown, Resend는 창 안 동일 payload/key만 복구; 창 밖 신규 발송0회 |
| NS-D03 | A→B→A 후 A1 해제/confirm·지연 토큰 무효 결과가 A3 연결을 바꾸지 못함 |
| NS-D04 | 다른 설치에서 같은 token을 주장해도 challenge 전 기존 연결을 탈취/해제하지 못함 |
| NS-D05 | 발송 전 철회는 suppressed, 발송 후 철회는 회수 보장 없이 현재 대상 접근 차단·private 내용 비노출 |
| NS-D06 | 공급자 accepted/handedOff/delivered를 각각 구분하고 앱 도착/열람으로 부풀리지 않음 |
| NS-D07 | Digest 항목 삽입 중 실패 시 부분 발행 없음;11번째 호가 생겨도 과거 원본 삭제 없음 |
| NS-D08 | 최소 receipt·집계 원본·nonce 정리 조건을 분리하고 오래된 operation을 신규 업무로 실행하지 않음 |

위 시나리오는 이후 구현에서 검증한다. 이번 문서 검토는 해당 실패 경로의 저장·응답 계약이 함께 정의됐는지 확인한 것이다.

## 조건부 기술 보완 — 2026-12-05

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)을 함께 적용한다. 실제 자산 이용 근거·음성/스토어 구성은 검증된 자료에만 연결한다. AUD03 전체 본문 분할, SYS02 영속 분배/일정 키, ANA06/07 입력 cut·순번과 목적별 정리 순서를 구체화했다. 이 문서의 기존 API·화면·성공/오류 형태는 유지하며, 기술 설계 보완을 실제 실행 또는 미공개 제품 규칙 확인으로 판정하지 않는다.
