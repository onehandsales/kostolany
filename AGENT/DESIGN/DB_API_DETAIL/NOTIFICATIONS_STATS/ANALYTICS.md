# 측정·작성자 통계 상세

[영역 기준](../NOTIFICATIONS_STATS.md) · [DB ANA01~05](DATABASE.md#db-ana-01) · [공통 API 오류](API_NOTIFICATIONS.md)

## 책임과 정책 경계

**2026-12-05 내부 순서6 통합 기준:** 최신 요구·기능·관계·API 재검토에 따라 View는 5초 이상, Read는 30초 이상이며 공개 사용자/일 단위 중복 제거 의미를 채택한다. FE의 UTC·Updated daily 표시는 유지한다. 공식 최신 시간별 갱신·추가 통계 화면은 도입하지 않는다. 실제 독자 식별, 시간 누적, 글 포함 중복 키의 범위, 일 경계, 수집 완료 근거와 보존은 NS-U02/03 잔여다. 작성자 fixture userId는 독자 식별 근거가 아니다. [통합 계약과 한계](../../DB_API_INTEGRATION.md)를 함께 적용한다.

REQ-STATS-001/002·READ-001. 실제 FE는 `createMockStoryStatsSource`에 주입한 수치를 읽으며 조회/체류/스크롤 수집 adapter가 없다. 보관 Medium의11/2·0/0·Updated daily는 계산식/운영 SLA가 아니다. 이번에 수집·인정·집계·조회 프로토콜을 구체화하되 **NS-U02/03 전에는 실사용 측정 수집·인정을 활성화하지 않는다**. 알 수 없는 지표를0으로 만들거나 새로운 분석 SDK를 설치하지 않는다.

현재 FE 통계 대상은 DraftSource에서 본인이 발행한 written의 Public/Unlisted 글이다. 보관 reference/leveled의 표시용 날짜·카운트를 본인의 실제 발행/측정으로 합성하지 않는다. 해당 source에서 날짜 미상의 written이 발견되면 데이터 오류이며 임의 UTC 날짜를 채우지 않는다.

통계 owner는 작성자다. 로그인 독자 신원과 guest 측정 범위는 원문 접근 및 인정 중복 검사에 제한적으로 사용하고 작성자가 독자별 이력을 조회하는 API는 없다. History 삭제·박수·북마크·알림 읽음·음성·다운로드와 독립적이다. 데이터 원본과 삭제 수명을 공유하지 않는다.

<a id="measurement"></a>

## API-STA-003 — POST `/v1/measurement-events` — 조건부 상세

관련 DB ANA03/04·SYS02, FE **실제 호출부 없음**. 후속 앱 읽기 세션 adapter가 관찰 후보를 제출하는 진입점이며 counter 직접 증가 API가 아니다. 서버 GET 관측만으로 화면 표시·능동 열람을 구별할 수 없어 endpoint 후보를 유지한다. 단순 GET도 발송/Views/Reads를 증가시키지 않는다.

허용 수집 정책이 활성화되기 전 신규 입력은503 MEASUREMENT_NOT_CONFIGURED, DB수집0행. 기존 접수의 중복 확인은 아래 재전송 계약을 따르며 새 수집/인정을 만들지 않는다. 신규 접수와 기존 접수 확인 모두 JWT가 있으면 완전 검증한 현재 AppUser/session을 사용한다. bearer가 잘못됐으면401이며 guest로 재해석하지 않는다. guest는 정책이 guest범위 발급/수명/고지를 정한 경우에만 서버 서명 `readerContext`로 허용하고, 없거나 정책에서 허용하지 않으면403 MEASUREMENT_SCOPE_UNAVAILABLE이다. 앱에서 보낸 임의 userId/이메일/기기광고ID/IP hash를 신원으로 신뢰하지 않는다.

`readerContext`는 기존 CNT-001의 권한 있는 실제 읽기 응답에 추가하는 **서명된 불투명 수집 허용 문맥**이다. {purpose,storyId,revisionId,viewerScope,authSessionId 또는 guestScope,issuedAt,expiresAt,policyVersion}를 결속한다. 발급은 DB측정/집계 쓰기 없이 가능하며 이 토큰 자체가 실제 읽기 인정은 아니다. guestScope의 지속/수명·context 허용 지연은 NS-U02/03에서 필수 구성하고 미설정이면 발급하지 않는다. 따라서 기존 모든 본문 응답에 새 tracking ID를 무조건 넣지 않는다.

| 요청 필드 | 타입·필수/NULL·검증 |
| --- | --- |
| eventId | UUID 필수/non-null, 관찰 후보 하나의 고정 ID |
| readerContext | string1..4096ASCII 필수, 서버 서명/목적 검사. 신규 접수는 현재 세션·글·policy·기한 검사, 기존 접수 확인은 아래 재전송 계약 적용 |
| storyId/revisionId | UUID 각각필수, context 및 불변본문 관계 일치 |
| observedAt | ISO UTC밀리초 필수, 발행 이후·context 허용 구간·서버미래허용오차 내 |
| visitId | UUID 필수, 기기 읽기 세션에서 고정한 식별이며 동일인 보장이 아님 |
| sequence | 안전정수1 이상, 방문 내 관찰 순번 |
| evidence | 필수object, allowed `visibleMillis:integer0..86400000`, `foreground:boolean`, `bodyPresented:boolean`만. 합계카운트/read=true/view=true/임의URL/본문 금지 |

86400000ms는 단일 후보 자원/형식 보호 상한이지 Read 인정 시간·하루중복정책이 아니다. 과거/미래 시각 허용값·한 방문 누적합산·background/offline 인정·측정 빈도는 NS-U02의 정책 설정이며 값이 없으면 기각/성공을 임의 생성하지 않는다. 서버는 클라이언트 evidence를 **관찰 주장**으로 처리하고 진짜 독서·사람임을 암호학적으로 입증했다고 하지 않는다. 조작 탐지/속도 제한 및 정책 검증을 통과한 결과만 인정한다.

```json
{"eventId":"60000000-0000-4000-8000-000000000001","readerContext":"example.signed.reader-context","storyId":"61000000-0000-4000-8000-000000000001","revisionId":"62000000-0000-4000-8000-000000000001","observedAt":"2026-12-04T01:00:10.000Z","visitId":"63000000-0000-4000-8000-000000000001","sequence":1,"evidence":{"visibleMillis":10000,"foreground":true,"bodyPresented":true}}
```

이는 입력 형식 예시이며10000ms가 view/read로 인정된다는 뜻이 아니다. 정상202는 입력 접수/중복만 반환한다. `{eventId,receiptStatus:"received"|"duplicate",aggregationStatus:"pending"}` 전부필수, 실제 인정 수는 공개하지 않는다. 같은eventId/다른payload409 MEASUREMENT_CONFLICT, scope불일치404 RESOURCE_NOT_FOUND, 입력형식400, 인증401, 상한429. 동기 validation 실패는 저장없음. 승인 후 응답유실은 같은eventId/payload 재전송한다. 프로세스종료 후 미보관입력을 새로운ID로 자동생성하지 않는다. offline queue·다중event batch는 이번 API에 추가하지 않는다.

```json
{"eventId":"60000000-0000-4000-8000-000000000001","receiptStatus":"received","aggregationStatus":"pending"}
```
```json
{"code":"MEASUREMENT_NOT_CONFIGURED","message":"측정 수집이 준비되지 않았어요.","requestId":"90000000-0000-4000-8000-000000000012","fieldErrors":[],"retry":"none"}
```

<a id="input-replay"></a>

**접수 응답 유실과 재처리:** 동일 eventId/정규 payload가 이미 접수된 경우 현재 인증된 동일 독자 범위와 서명 문맥의 무결성을 검증한 뒤 duplicate를 반환한다. 이 확인만으로는 만료된 문맥을 새 입력에 허용하거나 옛 Auth session을 재활성화하지 않는다. 같은 계정 새 세션은 기존 접수 확인만 가능하며 최초 미접수 입력은 옛 세션 문맥으로 새로 접수하지 않는다. 다른 계정/검증할 수 없는 guest 범위는 결과를 노출하지 않는다. context가 만료되었거나 원문 접근이 철회된 후의 응답 유실 복구에서도 입력/인정을 재생성하지 않는다. 같은 eventId/다른 payload는409, 새 eventId는 신규 접수 검사를 모두 거친다. 필요한 검증 키/최소 receipt 수명은 NS-U03과 연결하며 비밀 토큰 원문은 저장하지 않는다.

visitId/sequence는 ANA03의 방문2열과 evidence로 재처리할 수 있어야 한다. hash는 동일성 확인용이므로 근거 복원용으로 사용하지 않는다. visibleMillis가 구간 값인지 방문 누적인지, 날짜를 넘긴 방문/늦게 도착한 순번을 어떻게 인정하는지는 현재 FE/medium에서 확인되지 않았다. 공개 5초/30초·사용자/일 의미는 채택했지만, 이 관찰값의 누적 방식·시간 허용오차·일 경계를 임의로 확정하지 않는다. 근거를 지운 뒤에는 당시 인정 사실의 재합산만 가능하며 새로운 인정 판정을 보장하지 않는다.

수용: 기존 GET/Refresh로수집0회, 동일event동시수신한receipt, 다른event같은인정범위는한fact, 시간/본문/권한/context불일치, 자기글·guest·늦은event는확정정책버전대로분기, A→B→A에서관찰을Bbearer로전송금지. rate 기술초기값: 확인된 reader scope당60후보/분, 요청64KiB; anonymous 네트워크 남용 제한은 키를 일반 로그에 남기지 않는 edge구성으로 실제 부하검증. 인정정책과 rate를혼동하지않는다.

<a id="aggregation"></a>

## 인정·중복·집계 공개·재집계

1. 요청 형식·현재 인증/검증된 reader 범위를 확인한 뒤 기존 eventId와 정규 입력 hash를 대조한다. 기존 접수의 동일 범위/동일 hash는 중복 확인만 반환하고, 신규 입력만 현재 원문 권한/context 기한/정책을 검사하여 ANA03에 접수한다. unique(eventId) 경합은 전체 transaction 재시도 후 같은 순서로 확인한다. 상태조회/재전송은 count를 늘리지 않는다.
2. 인정 worker는 고정 policyVersion을 읽고 원문소유·발행시각/불변본문을 재검사한다. `recognitionKey=HMAC(policyVersion,metric,확정된 지표 대상 범위,검증reader범위,확정된 일 경계)`으로 같은인정 중복을 제거한다. 이때 read와view는 별도키이며 근거없이Reads<=Views를가정하지않는다. 자기글/봇/재방문/guest판정은 policy version의 규칙이 없으면 quarantine이다.
3. writer AppUser→ANA06 잠금 아래 영속 last_fact_sequence를 증가시켜 author_sequence를 발급하고 fact insert·receipt 판정·SYS02 analytics.build 예약을 같은TX에확정한다. 기존 factunique충돌은 기존인정 재사용이며 두번증가없음. 다른날짜로늦게들어온fact는관찰일정책대로그날짜집계대상이다. observedAt를receivedAt로조용히바꾸지않는다.
4. build는 짧은 REPEATABLE READ로 **고정 입력 cut과 판정 완료 후의 원본사실 watermark·현재 작성자 written Public/Unlisted 글집합·발행시각·policy·기준시각**을 고정한다. ANA02 building과 ANA05의 전체 글 manifest를 같은 transaction에 저장한다. 이후 별도 batch transaction은 ANA05와 불변 fact의 고정 watermark까지 읽는다. 원본삭제/수정과경합하지않도록해당build의 watermark까지근거를보존한다. worker generation은 SYS02 claim이소유한다. 각batch1000셀·단일DBtransaction5초, 전체build60초를초기경보한도로두고초과는중단/재시작·분할복구한다. 큰작가보고서를허위완료로줄이지않는다.
5. ANA01에 글×발행일~기준일의 필요한 셀을 채운다. **검증된 수집 원본이 해당 구간까지 완전하며 대상 글이 포함됨을 확인한 경우에만0**이다. 입력커버리지미확인/부분batch면둘다NULL·complete=false다. 현재날짜 complete는하루종료가아니라그세대asOf/watermark까지완료라는뜻이다. 원본수집단절은row부재와다르며 ingest감시/정책상watermark확인없이는완료로승격하지않는다.
6. 모든 셀·storySetHash/count·expected/complete수를 대조한 뒤 사용자 잠금 아래 ready 공개한다. 이전 ready가 더높은generation이면늦은build는폐기한다. 데이터+coverage전환은같은TX, building/failed를조회에노출하지않는다. 최신원본집합과불일치한새조회는월간null 또는 Lifetime503로새집계를기다린다. cursor로고정한기존세대는그asOf의보고서로만읽는다.
7. 다음세대가ready가되어도이전세대는15분페이지유예동안유지한다. 새cursor는발급시부터최대15분이며 **세대교체시각+15분을넘기지않는다**. 최신세대에는만료를설정하지않는다. 만료cursor409 STATS_SNAPSHOT_EXPIRED→첫page부터다시조회한다. 현재작성자소유권은매page확인한다.

글별→작가 합산은 공개 사용자/일 중복 제거에서 글 식별자가 지표 대상 범위에 포함됨을 확인한 경우에만 가능하다. 작성자 전체에서 같은 독자를 하루 한 번 세는 정의라면 단순 글별 SUM은 중복을 만들므로 별도 작성자 인정/집계 구조가 필요하며 NS-U02가 해결되기 전 확정하지 않는다. 월간 author/day의 0도 확정된 중복 범위와 대상 모든 글/day의 완료 근거가 있어야 한다. 하나라도누락/미집계면그날은두수NULL; 합계에는완료된날짜만포함한다. 발행전날짜도작성자글집합과수집커버리지의완료근거로0을표시하며자료부재를근거로채우지않는다. 글없는작성자는명시적인소유글0건확인으로빈집합/완료0을만들수있다.

현재 DB의ready snapshot만으로 소스 수집 완전성을 증명하지 않는다. **집계 계산의 완료와 실제 관찰 누락 없음은 다르다**. 정책/수집기가정한확정구간이없으면coverage는partial로남는다. 실제수집완료의watermark규칙은NS-U02이며모든기기에서모든독서를관찰했다는보장은아니다.

**NS-F21 기술 보완 — 2026-12-05:** ANA06 영속 순번·ANA07 입력 cut과 ANA03 접수 순번을 추가했다. [6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)의 접수 상한·미판정/격리·수집 단절 근거를 검증한 뒤에만 셀 완료를 판단한다. source_watermark만으로 완료를 판정하지 않는다. 고정 접수 순번 이하 receipt에 연결된 사실만 합산하고, 늦은 입력은 새 세대로 처리한다. 실제 수집기의 범위/관측 증거와 인정 정책 의미는 여전히 미확인이며 구조 작성만으로 실측 완료를 뜻하지 않는다.

재집계는 보관된 ANA04 사실로 새 generation을 만들고 합산/해시/개수를 검증한 뒤 공개한다. 인정 정책 자체를 재평가하려면 ANA03 evidence가 남아 있어야 한다. evidence 제거 이후에는 당시 인정 사실의 재합산만 가능하다. ANA04까지 제거한 기간은 검증된 checkpoint/백업과 policy/cutoff가 필요하며 없으면복구불가/미집계다. 미보관기간을0으로메우지않는다. NS-U03의보존/익명화결정전원본을자동purge하지않으며무기한개인정보보관을승인한것도아니다.

<a id="api-sta-001"></a>

## API-STA-001 — GET `/v1/me/story-stats/monthly`

REQ-STATS-001/002. ANA01/02/05+QRY05·Storyowner. FE StoryStatsSource.readMonthly/statsValidation/StoryStatsScreen. 본인JWT필수, body없음. query `month` 필수YYYY-MM·유효UTC월·요청시점미래금지. 날짜선택/Views·Reads탭은기기상태이며서버query/저장필드가아니다.

| 응답 필드 | 타입·NULL·의미 |
| --- | --- |
| userId/month | 본인UUID / 요청월문자열 |
| period | {start,endExclusive,asOf} UTC문자열. start=월첫날, endExclusive=min(다음월시작,asOf의UTC다음날00시). asOf는이조회서버기준시각 |
| days | period내모든날짜가오름차순1회씩. {date:YYYY-MM-DD,views:integer 또는NULL,reads:integer 또는NULL}. 두수는함께NULL/안전정수 |
| views/reads | 완료날짜합의안전정수. 모든날짜NULL여도DTO합계0 |
| aggregation | {snapshotId:UUID 또는NULL,calculatedAsOf:UTC 또는NULL,status:complete/partial/unavailable,completeDates:YYYY-MM-DD[]} |

`period.asOf`는 FE가 기간끝을 검증하는 서버현재기준이고 `calculatedAsOf`는 선택 집계의 계산기준이다. 자료가오래됐으면없는날짜는NULL이며갱신된값으로가장하지않는다. snapshot없으면days전부NULL·합계0·unavailable, 실제DB조회실패는503이다. 이전월조회도query시각을asOf로사용하되기간은해당월에고정한다. 월간sumoverflow는503 STATS_UNAVAILABLE이며JS정수를넘겨보내지않는다.

예시 month=2026-12, asOf=12월4일이므로4일을반환한다. 이 값은정책/실측예시가아니다.

```json
{"userId":"10000000-0000-4000-8000-000000000001","month":"2026-12","period":{"start":"2026-12-01T00:00:00.000Z","endExclusive":"2026-12-05T00:00:00.000Z","asOf":"2026-12-04T02:00:00.000Z"},"days":[{"date":"2026-12-01","views":0,"reads":0},{"date":"2026-12-02","views":3,"reads":1},{"date":"2026-12-03","views":null,"reads":null},{"date":"2026-12-04","views":null,"reads":null}],"views":3,"reads":1,"aggregation":{"snapshotId":"70000000-0000-4000-8000-000000000001","calculatedAsOf":"2026-12-04T01:30:00.000Z","status":"partial","completeDates":["2026-12-01","2026-12-02"]}}
```

미래월/잘못된월400 /month, 타인userIdquery400. 정상저장효과없음. 실패503은다른Lifetime성공을되돌리지않는다.

```json
{"code":"VALIDATION_FAILED","message":"조회할 월을 확인해 주세요.","requestId":"90000000-0000-4000-8000-000000000013","fieldErrors":[{"path":"/month","code":"INVALID_MONTH","message":"유효한 현재 또는 과거 월이 필요합니다."}],"retry":"none"}
```

수용: 윤년/월말/UTC일경계, 일부글미집계→날짜NULL, 전체NULL화면합계미집계,0완료,부분합·양수안전정수,asOf/end정확성·새글포함hash변화. 빠른월선택은요청세대검사,월변경은선택날짜초기화. Refresh는기존값을가리고해당query loading;뒤로/계정변경은late응답폐기. 조회로ANA03/04를쓰지않는다.

<a id="api-sta-002"></a>

## API-STA-002 — GET `/v1/me/story-stats/lifetime`

REQ-STATS-001/002. ANA01/02/05+QRY05, FE readLifetime/validateLifetimeStats. JWT본인. query sort=latest/views/reads 기본latest, limit1..100 기본20, cursor선택. cursor에는owner/sort/limit/snapshot/마지막정렬값/만료를결속한다. 다른정렬에같은cursor400.

응답 `{userId,sort,asOf,firstPublishedAt,stories,nextCursor,snapshotId}` 필수. `firstPublishedAt`는**페이지가아닌전체보고서**의최초발행UTC시각(글0이면NULL), `asOf`는고정집계기준이다. stories는 `{storyId:UUID,title:string·nonblank·10,000 UTF-16 이하(콘텐츠 원문 한도),publishedAt:UTC,unlisted:boolean,views:nonnegative safe integer,reads:nonnegative safe integer}` 배열. Lifetime값을nullable로확대하지않는다. 보고서안모든대상글의필요구간이완료되기전503 STATS_NOT_READY이며비어있는페이지/가짜0으로성공시키지않는다. 단,검증된글0건은200 stories=[]·firstPublishedAt=null·nextCursor=null이다.

모든 manifest 행은 publishedAt<=고정 asOf이고, 제목·Unlisted·발행일·본문 revision·전체 최초 발행일을 같은 세대로 고정한다. 현재 작성자 소유/접근 철회는 페이지마다 재확인한다.

정렬 Latest=publishedAt DESC→storyId ASC, Views/Reads=해당값 DESC→publishedAt DESC→storyId ASC. SQL SUM과응답합계의overflow검증은각각수행한다. 다른정책세대fact를합산하지않는다. cursor의보고서가오래됐어도asOf를새요청시각으로바꾸지않는다.

```json
{"userId":"10000000-0000-4000-8000-000000000001","sort":"views","asOf":"2026-12-04T01:30:00.000Z","firstPublishedAt":"2026-12-01T00:00:00.000Z","stories":[{"storyId":"61000000-0000-4000-8000-000000000001","title":"첫 번째 기록","publishedAt":"2026-12-01T00:00:00.000Z","unlisted":true,"views":3,"reads":1}],"nextCursor":null,"snapshotId":"70000000-0000-4000-8000-000000000002"}
```
```json
{"code":"STATS_NOT_READY","message":"통계 집계를 아직 확인할 수 없어요.","requestId":"90000000-0000-4000-8000-000000000014","fieldErrors":[],"retry":"later"}
```

실패: sort=popular400/ sort, 만료snapshot409 STATS_SNAPSHOT_EXPIRED/reload, DB/집계503,owner접근401/404. 본문접근은글을눌렀을때다시검사한다. 다른작성자의private통계/Unlisted내용이검색으로노출되지않는다.

현재 FE `validateLifetimeStats`는 전달된전체stories의최솟값이firstPublishedAt와같은지검사한다. 후속adapter는동일snapshot의모든page를완료한뒤기존source에전달하거나별도의page검증을도입해야한다. 한page의최솟값으로global최솟값을검증하지않는다. 두번째page실패/만료면부분보고서를전체성공으로표시하지않고같은snapshot재시도/전체재조회한다. 추가page표시는이번제품변경이아니다.

수용: 동점/Unlisted·자기글소유,전체최초발행과page부분집합,수치정렬중새집계,만료cursor,글0건vs미집계,Monthly성공/Lifetime실패및개별Retry. 정렬은즉시조회이며Done저장없음. 조회계열취소/계정수명은공통계약을따른다.

## 이후 구현 검증 시나리오

| ID | 준비·실행 | 기대 DB/응답 |
| --- | --- | --- |
| NS-A01 | 같은event가응답유실뒤동시재접수 | receipt1·정책이 인정한 각 지표별 fact1·count1,다른payload충돌 |
| NS-A02 | 다른event같은reader/중복범위·다른metric | policy의unique대로중복배제,view/read별독립 |
| NS-A03 | UTC23:59:59.999와00:00:00.000,늦은입력 | policy에맞는UTC날짜·수집시각대체없음·해당과거세대재구축 |
| NS-A04 | 글2개중1개집계실패 | 월간해당일NULL,전체완료Lifetime503,가짜0없음 |
| NS-A05 | build중새글/새fact·오래된worker완료 | snapshot대상/watermark일관·새자료다음generation·상태역전없음 |
| NS-A06 | 집계일부손상후재집계/근거삭제후복구 | 남은fact기준복구,없는근거는미집계/명시실패 |
| NS-A07 | Historyclear/알림read/재생/다운로드/Statsrefresh | 인정fact·측정원본무변경 |
| NS-A08 | 통계JSON에반null/float/중복글/합계오류 | adapter가잘못된성공거절,DBrollback을추측하지않음 |

위는 문서 수용 시나리오이며 실제 실행하지 않았다. 인정정책/개인정보보존·공급자/실제PG·기기 계측을 검증하기 전 실측 서비스 완료로 표시하지 않는다.

## 조건부 기술 보완 — 2026-12-05

[6사안 기술 보완](../CONDITIONAL_CONTRACTS.md)을 함께 적용한다. 실제 자산 이용 근거·음성/스토어 구성은 검증된 자료에만 연결한다. AUD03 전체 본문 분할, SYS02 영속 분배/일정 키, ANA06/07 입력 cut·순번과 목적별 정리 순서를 구체화했다. 이 문서의 기존 API·화면·성공/오류 형태는 유지하며, 기술 설계 보완을 실제 실행 또는 미공개 제품 규칙 확인으로 판정하지 않는다.
