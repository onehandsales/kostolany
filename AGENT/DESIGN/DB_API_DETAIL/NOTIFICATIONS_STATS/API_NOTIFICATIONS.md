# 알림·수신 선호·기기·Digest API 상세

[영역 기준](../NOTIFICATIONS_STATS.md) · [DB](DATABASE.md) · [발송/설치 프로토콜](DELIVERY.md)

## 공통 DTO·오류·FE 처리

예시 UUID/시각/문구는 합성 데이터다. 필드는 표에서 선택이라고 명시하지 않으면 필수/non-null이다. GET은 body 없음. 쓰기 body는 JSON, `operationId`는 UUID이며 재시도에 유지한다. `version/generation/appliedVersion`은 안전 정수다. NULL은 명시된 union/미존재 의미이고 생략으로 초기화하지 않는다. 알 수 없는 입력/중복 JSON key는400이다. 쓰기 정상은200이며 `operationId,appliedVersion,replayed,current`를 반환한다. pending challenge는202로 같은 결과형을 사용한다. 요청 실패는 아래 Error와 일치하며 각 API의 실패표는 code/retry/fieldErrors만 바꾼다.

```json
{"code":"VALIDATION_FAILED","message":"입력값을 확인해 주세요.","requestId":"90000000-0000-4000-8000-000000000001","fieldErrors":[{"path":"/value","code":"INVALID_VALUE","message":"허용되지 않는 값입니다."}],"retry":"none"}
```

공통: 400 VALIDATION_FAILED/CURSOR_INVALID,401 AUTH_REQUIRED/AUTH_INVALID(re-auth),403 ACCOUNT_INACTIVE,404 RESOURCE_NOT_FOUND,409 VERSION_CONFLICT/OPERATION_CONFLICT/VERSION_EXHAUSTED,413 PAYLOAD_TOO_LARGE,415 UNSUPPORTED_MEDIA_TYPE,429 RATE_LIMITED(Retry-After),503 READ_UNAVAILABLE/WRITE_RETRY_REQUIRED. retry는 ACCOUNT의 `none/sameOperation/reload/reauthenticate/later/checkOperation` enum을 쓴다. 재시도 가능한 외부 장애를 성공한 빈 배열/기본값으로 바꾸지 않는다. 서버/FE 자동 retry의 수명·예산은 [ACCOUNT](../ACCOUNT.md#errors)를 적용하며 화면의 수동 Retry와 중첩하지 않는다.

읽기 취소·뒤로가기·inactive·계정 변경은 응답 적용/이동을 중지한다. 정상 재진입은 기능의 세션 상태를 따르고 새 query key의 늦은 결과를 이전 데이터로 채우지 않는다. 모든 오류의 fieldErrors는 없으면[]다. FE는 code로 분기하고 공급자 원문/message를 파싱하지 않는다. 결과 불명 쓰기는 같은 ID 확인 전 새 ID로 자동 반복하지 않는다.

<a id="api-not-001"></a>

## API-NOT-001 — GET `/v1/me/notifications`

REQ-NOTI-001·AUTH-004, DB-NOT-03/07. FE `NotificationSource.readInbox`, `createNotificationStore`, 홈 unread dot.

| 입력/결과 | 타입·검증·의미 |
| --- | --- |
| query limit/cursor | 선택 integer1..100 기본20 / 선택 opaque<=4096ASCII. 빈 문자열/null 거절 |
| userId/version | 본인UUID / inboxVersion(행 없으면0) |
| notifications | NotificationRow 배열. limit 이하, 중복 id/eventId 없음 |
| unreadCount | 현재 본인 알림 전체 중 readAt=NULL 수, 현 페이지 개수가 아님 |
| nextCursor | string 또는NULL. 끝/빈 결과는NULL |
| NotificationRow | id,eventId(UUID), occurredAt(UTC),read(boolean),readAt(UTC 또는NULL),version>=1,availability=available/unavailable,kind=follow/list-story/clap/response/mention, actor/subject/target |
| actor | available이면 {id:UUID,name:string1..50codepoint,photoAssetId:UUID 또는NULL,avatarBundleKey:string1..256ASCII 또는NULL(배포 manifest 키)}; unavailable이면NULL |
| subject | available이면 현재 권한 있는 제목·안전한 표시값 string0..10,000 UTF-16; unavailable이면NULL. response 원문 미리보기는 추가하지 않음 |
| target | available이면 아래 typed union, unavailable이면NULL |

사진 asset이 있으면 avatarBundleKey는NULL이며 둘 다 없으면 기본 아이콘이다. 공개 계정 사진 참조는 [영역3 IdentityRef](../LIBRARY_COMMUNITY/CONTRACTS.md)의 같은 projection에서 가져오고 다운로드 URL은 AST004의 publicProfile 문맥으로 조회한다.

Target: writer `{kind:"writer",id:UUID}`, story `{kind:"story",id:UUID}`, list `{kind:"list",id:UUID,owner:{kind:"writer"|"publication",id:UUID}}`, response `{kind:"response",storyId:UUID,responseId:UUID}`. 실제 FE의 article/articleId/ownerId 표현으로 source 경계에서 변환하며 owner kind를 잃지 않는다. 삭제/숨김/private/차단으로 대상 접근이 안 되면 행은 **일반 이용 불가 표시**로 유지하고 actor/subject/target을 모두NULL로 마스킹한다. 반면 차단 작가의 writer 프로필 대상은 공개 소개 접근이 허용된다. 현재 FE의 필수 actorName 타입은 unavailable union을 처리하도록 후속 변경해야 하며 가짜 이름/ID를 채우지 않는다.

정렬 occurredAt DESC→id ASC. cursor는 소유자/inboxVersion/마지막 정렬키/발급시각·만료를 서명 결속한다. NOT07 version이 바뀌면409 INBOX_CHANGED로 첫 페이지 재조회한다. read 상태와 미읽음 count를 같은 SQL snapshot에서 읽는다. 각 페이지에도 현재 접근을 재검사하되 unavailable 행을 숨겨 페이지/count를 다르게 만들지 않는다. 서명 cursor만으로 과거 제목/사진을 반환하지 않는다.

```json
{"userId":"10000000-0000-4000-8000-000000000001","version":4,"notifications":[{"id":"20000000-0000-4000-8000-000000000001","eventId":"21000000-0000-4000-8000-000000000001","occurredAt":"2026-12-04T01:00:00.000Z","read":false,"readAt":null,"version":1,"availability":"available","kind":"follow","actor":{"id":"10000000-0000-4000-8000-000000000002","name":"민수","photoAssetId":null,"avatarBundleKey":null},"subject":"","target":{"kind":"writer","id":"10000000-0000-4000-8000-000000000002"}}],"unreadCount":1,"nextCursor":null}
```

실패 요청 `?limit=0`→400/limit 필드, 유효 cursor 뒤 새 알림→409 아래. 오류로 기존 세션을 다른 계정 데이터로 교체하지 않는다.

```json
{"code":"INBOX_CHANGED","message":"알림을 새로 불러와 주세요.","requestId":"90000000-0000-4000-8000-000000000002","fieldErrors":[],"retry":"reload"}
```

수용: 동률 정렬/빈함/다음 페이지/삽입·읽음 경합, 늦게 접수된 과거 occurredAt, 알림 내용 마스킹과 unread 일치, 조회 반복 시 읽음/측정 무변경. 같은 세션 ensureInbox는 이미 읽은 상태를 사용하고 pull refresh/Retry/새 인증 세션에서 재조회한다.

<a id="api-not-002"></a>

## API-NOT-002 — GET `/v1/me/notifications/{notificationId}/destination`

REQ-NOTI-001, DB-NOT03·기존 content/community/library 읽기 포트. FE `NotificationsScreen.open`.

입력 notificationId UUID. 수신자 확인 후 writer 존재·현재 story 접근·list owner/공개·response가 같은 story의 표시 가능한 미삭제 응답인지 검사한다. 개인 정책 조회 실패는503이고 빈 차단목록으로 진행하지 않는다. 정상200: `notificationId,target,readProof`. readProof는 string<=2048ASCII 서명값으로 `{purpose:notification.read,userId,authSessionId,notificationId,targetDigest,issuedAt,keyVersion}`를 결속한다. 일반 본문 접근에 쓸 수 없고 임의 URL이 아니다. GET은 DB 쓰기/읽음 변경 없음이다.

```json
{"notificationId":"20000000-0000-4000-8000-000000000001","target":{"kind":"writer","id":"10000000-0000-4000-8000-000000000002"},"readProof":"example.signed.read-proof"}
```

실패: 타인/없는 알림404 RESOURCE_NOT_FOUND, 자신의 알림이지만 현재 대상 불가404 DESTINATION_UNAVAILABLE. 서버는 상세 삭제 이유/비공개 제목을 노출하지 않는다.

```json
{"code":"DESTINATION_UNAVAILABLE","message":"대상을 열 수 없어요.","requestId":"90000000-0000-4000-8000-000000000003","fieldErrors":[],"retry":"reload"}
```

FE는 현재 화면 수명에서만 target으로 이동한다. 성공적인 onOpen 뒤 proof와 고정 읽음 명령을 제출한다. 뒤로/inactive/계정 변경 또는 navigation 실패면 NOT003 호출 없음. 목적지 화면/본문 API도 현재 권한을 확인하므로 이 proof로 접근 철회를 우회하지 않는다. 수용: 차단 작가 프로필 허용, 차단 작가 글 거절, private목록·삭제/숨김응답 거절, 이동 대기 중 계정변경과 late response 무효.

<a id="api-not-003"></a>

## API-NOT-003 — PUT `/v1/me/notifications/{notificationId}/read`

REQ-NOTI-001, NOT03/07·SYS01. FE `markRead`, `onRetryRead`.

입력 `{operationId:UUID,read:true,readProof:string}` 모두필수; false/null 거절. 새 명령은 수신자·현재 JWT session과 proof/고정 target 일치를 확인한다. proof는 해당 Auth 세션 수명에만 유효하고 고정 분 단위 TTL로 이미 이동한 읽음만 재시도하는 동작을 깨지 않는다. 키 회전 시 살아 있는 세션 proof 검증 키를 보존한다. 최초 proof 발급 이후 대상이 삭제/숨김/private로 바뀌어도 읽음만 허용하며 원문 접근을 재허가하지 않는다. 서버가 실제 UI 이동을 증명하는 것은 아니다.

```json
{"operationId":"30000000-0000-4000-8000-000000000001","read":true,"readProof":"example.signed.read-proof"}
```
```json
{"operationId":"30000000-0000-4000-8000-000000000001","appliedVersion":2,"replayed":false,"current":{"notificationId":"20000000-0000-4000-8000-000000000001","version":2,"read":true,"readAt":"2026-12-04T01:01:00.000Z","inboxVersion":5,"unreadCount":0}}
```

이미 읽은 행에 새 유효 명령이면 readAt/version 유지, 해당 결과를 receipt로 확정한다. 같은 명령 replay는 proof의 현재 세션 폐기/대상 변경보다 앞서 인증된 수신자와 지문으로 기존 결과만 반환한다. 다른 사용자는 replay 불가. 최초 미적용 proof 오류는409 READ_PROOF_INVALID, `/read`=false는400이다.

```json
{"code":"READ_PROOF_INVALID","message":"알림의 이동 상태를 다시 확인해 주세요.","requestId":"90000000-0000-4000-8000-000000000004","fieldErrors":[],"retry":"reload"}
```

읽음 저장만 실패한 같은 세션은 같은 proof/operationId로 재시도하며 navigation 반복 없음. 새 로그인으로 최초 미적용 proof가 만료되면 재로그인 화면 상태에서 성공을 가장하지 않는다. 수용: commit 후 유실/다른 명령 중복/대상 삭제 후 재전송, readAt 불변·미읽음 한 번 감소·History/Reads 무변경.

<a id="api-not-004"></a>

## API-NOT-004 — GET `/v1/me/notification-preferences`

REQ-NOTI-002/003·AUTH-006·SET-002, NOT01. FE readPreferences/NotificationSettingsScreen/Digest settings. 입력 없음. 정상 `{userId,preferences,fieldVersions}`이며 두 map에 정확히17개 키를 포함한다. 각 fieldVersion은 저장행1 이상/가상기본0. OS permission/기기등록/Follow를 응답에 섞지 않는다.

```json
{"userId":"10000000-0000-4000-8000-000000000001","preferences":{"digestPush":true,"topStory":true,"editors":true,"featured":true,"applause":true,"saves":true,"writers":"tailored","claps":"tailored","highlights":"tailored","responses":"tailored","mentions":"tailored","emailEnabled":true,"emailDigest":true,"emailWriters":true,"emailSocial":true,"digestFrequency":"daily","emailFrequency":"daily"},"fieldVersions":{"digestPush":0,"topStory":0,"editors":0,"featured":0,"applause":0,"saves":0,"writers":0,"claps":0,"highlights":0,"responses":0,"mentions":0,"emailEnabled":0,"emailDigest":0,"emailWriters":0,"emailSocial":0,"digestFrequency":0,"emailFrequency":0}}
```

실패 요청 `?userId=타인`은400 알 수 없는 입력, DB조회 실패503:

```json
{"code":"READ_UNAVAILABLE","message":"수신 설정을 불러오지 못했어요.","requestId":"90000000-0000-4000-8000-000000000005","fieldErrors":[],"retry":"later"}
```

수용: 일부 행만 저장돼도 나머지 가상기본 유지, 오류를 기본값 확정으로 표현하지 않음, A/B 격리. FE의 기존 단일 PreferenceResponse.version은 필드 버전 map으로 교체해야 한다. 임의 max(version)로 전체 응답 최신성을 판단하지 않는다.

<a id="api-not-005"></a>

## API-NOT-005 — PUT `/v1/me/notification-preferences/{field}`

REQ-NOTI-002, NOT01·SYS01. field는 DB의17개 enum, 입력 value는 boolean 또는 키에 맞는 enum, expectedFieldVersion 안전정수0 이상, operationId 필수. read→편집 기준 버전을 고정한다.

```json
{"operationId":"30000000-0000-4000-8000-000000000002","expectedFieldVersion":0,"value":"weekly"}
```
```json
{"operationId":"30000000-0000-4000-8000-000000000002","appliedVersion":1,"replayed":false,"current":{"userId":"10000000-0000-4000-8000-000000000001","field":"digestFrequency","value":"weekly","version":1}}
```

같은 field만 직렬 제출하며 다른 field 응답은 독립 병합한다. current.version>appliedVersion인 replay에서 제출값 echo를 기대하지 않는다. 중간 실패가 다른 필드 성공을 rollback하지 않는다. 동일 필드 다른 기기 변경은409 VERSION_CONFLICT 후 현재값 조회/의도 재확인; 단순히 version만 바꿔 오래된 의도를 재전송하지 않는다. pending 최신선택은 앞선 자기 명령의 current==applied일 때만 후속 제출한다.

```json
{"code":"VERSION_CONFLICT","message":"이 항목의 최신 설정을 확인해 주세요.","requestId":"90000000-0000-4000-8000-000000000006","fieldErrors":[],"retry":"reload"}
```

실패 입력 `/writers`에 value=true는400 /value. 즉시 토글과 선택 시트 Done을 구분한다. Cancel은 미제출 초안만 폐기, 닫기 이후 제출 명령은 계속될 수 있다. emailEnabled=false도 개별 email flags/작가 Follow를 지우지 않는다. 수용: on→off→on, 서로 다른 필드 성공/실패 역전, 재시도 연타·잘못된 타입·A→B→A·빈도 두 필드 독립.

<a id="api-not-006"></a>

## API-NOT-006 — PUT `/v1/me/device-registrations/{installationId}`

REQ-NOTI-003·AUTH-004/006, NOT02/08·SYS01/02. FE에는 실제 token등록 source가 아직 없으며 기존 permission adapter에 후속 연결한다. OS permission 읽기/명시적 요청을 자동 가입 알림으로 바꾸지 않는다.

필수 헤더 `X-Installation-Proof`: 앱 보안 저장소의32byte 난수를 base64url로 인코딩한43문자. 최초 설치에 생성하고 서버는 HMAC만 저장한다. 이 값은 JWT 대체물이 아니며 URL/로그에 넣지 않는다. 최초 등록은 현재JWT와 proof 둘다 필요하다. action별 엄격한 body union:

| action | 필수 입력 | 검증·결과 |
| --- | --- | --- |
| register | operationId, registrationGeneration>=1, platform=ios/android, environment=development/production, permission, providerToken:string1..4096ASCII 또는NULL | permission=granted이면 Expo token 필수, 그 외는NULL. 서버 배포 환경과 허용 앱의 고정 Expo projectId 취득 경로를 대조하되, 불투명 토큰 문자열만으로 프로젝트 소유를 검증했다고 간주하지 않는다. 실제 공급자 credential/오류·challenge는 NS-P01/E02에서 검증. 현재 token 소유검증이 없는 새 토큰은202 pending challenge |
| confirm | operationId, registrationGeneration,challengeId:UUID,nonce:base64url43문자 | 동일 설치/proof/user/Auth session·미만료 pending·nonce hash 확인. 성공200 active. 다른 필드 입력 금지 |

```json
{"action":"register","operationId":"30000000-0000-4000-8000-000000000003","registrationGeneration":4,"platform":"ios","environment":"production","permission":"granted","providerToken":"ExponentPushToken[example-token]"}
```
```json
{"operationId":"30000000-0000-4000-8000-000000000003","appliedVersion":4,"replayed":false,"current":{"installationId":"40000000-0000-4000-8000-000000000001","registrationGeneration":4,"version":4,"state":"pending","belongsToCurrentUser":true,"permission":"granted","challenge":{"id":"41000000-0000-4000-8000-000000000001","expiresAt":"2026-12-04T01:10:00.000Z"},"canDispatch":false}}
```

같은 challenge가 기기 데이터 메시지로 도착한 뒤 confirm:

```json
{"action":"confirm","operationId":"30000000-0000-4000-8000-000000000004","registrationGeneration":4,"challengeId":"41000000-0000-4000-8000-000000000001","nonce":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"}
```
```json
{"operationId":"30000000-0000-4000-8000-000000000004","appliedVersion":5,"replayed":false,"current":{"installationId":"40000000-0000-4000-8000-000000000001","registrationGeneration":4,"version":5,"state":"active","belongsToCurrentUser":true,"permission":"granted","challenge":null,"canDispatch":true}}
```

Registration DTO는 모든 필드가 필수다: installationId UUID, registrationGeneration/version 안전정수1 이상, state=unbound/pending/active/invalid, belongsToCurrentUser/canDispatch boolean, permission=granted/denied/undetermined/unsupported, challenge=null 또는 {id:UUID,expiresAt:UTC}. canDispatch는 현재 binding·session·허용 권한의 파생값이고 특정 알림 선호/실제 수신 성공을 뜻하지 않는다. pending/active의 본인에게만 belongsToCurrentUser=true, 본인 pending의 유효 challenge만 제공한다. 만료 challenge 조회는 null이며 GET으로 갱신하지 않는다.

기존 소유 확인 token과 같은 설치의 계정 교체는 새 generation으로 바로 active 전환할 수 있다. permission!=granted는 binding을 unbound로 만들고 현재token/user/session을 지운다. permission은OS관찰이지 원격수신 보장이 아니다. body의 사용자ID 금지. 현재 환경/계정/세대가 맞지 않으면 canDispatch=false다.

실패: 이전 generation409 REGISTRATION_STALE, proof403 INSTALLATION_PROOF_INVALID, nonce/기한409 CHALLENGE_INVALID, providerToken 형식400. 실제 공급자 접수 실패는 pending 유지·등록오류/재시도이고 성공토스트 금지.

```json
{"code":"REGISTRATION_STALE","message":"기기의 현재 연결 상태를 확인해 주세요.","requestId":"90000000-0000-4000-8000-000000000007","fieldErrors":[],"retry":"reload"}
```

수용: A4→B5→A6 후 늦은 A4 등록·해제, 토큰 교체 중 이전 invalid결과, 새 설치의 같은 token 재확인, challenge유실/중복/만료/다른계정·앱kill. [설치 프로토콜](DELIVERY.md#installation)의 결과 유실/복구를 따른다.

<a id="api-not-007"></a>

## API-NOT-007 — DELETE `/v1/me/device-registrations/{installationId}`

REQ-NOTI-003·AUTH-004. NOT02/08·SYS01, 현재 계정 binding/pending만 해제한다. JWT+설치proof 필수. DELETE body는 없으며 아래 JSON은 전송 헤더의 예시다. 기존 X-Installation-Proof도 필수다.

헤더 매핑: operationId → `Idempotency-Key`, expectedRegistrationGeneration → `X-Expected-Registration-Generation`, registrationGeneration → `X-Registration-Generation`. 숫자는 정규 십진 안전 정수, 중복/빈 헤더·body는400이다. 입력 operationId, `expectedRegistrationGeneration`(조회한현재), `registrationGeneration`(기기에서 새로 증가, 기대값보다 큼) 필수. 정상은 unbound 상태 WriteResult. 기존 최소proof/세대는 남기고 token/user/session·pendingnonce를 제거한다. 다른 계정 또는 다른 generation이면409; 전체 설치 행 물리삭제로 ABA보호를 잃지 않는다.

```json
{"Idempotency-Key":"30000000-0000-4000-8000-000000000005","X-Expected-Registration-Generation":4,"X-Registration-Generation":5}
```
```json
{"operationId":"30000000-0000-4000-8000-000000000005","appliedVersion":6,"replayed":false,"current":{"installationId":"40000000-0000-4000-8000-000000000001","registrationGeneration":5,"version":6,"state":"unbound","belongsToCurrentUser":false,"permission":"granted","challenge":null,"canDispatch":false}}
```

실패 예: 오래된 해제가 B의 binding을 만나면409 REGISTRATION_STALE, 응답 유실은 같은명령 재시도.

```json
{"code":"WRITE_RETRY_REQUIRED","message":"기기 연결 해제 결과를 다시 확인해 주세요.","requestId":"90000000-0000-4000-8000-000000000008","fieldErrors":[],"retry":"sameOperation"}
```

서버 해제 후 Auth logout 실패는 기존 세션 검증 후 새 generation 등록으로 복구한다. 해제 전에 인증이 이미 폐기됐다면 JWT 없는 임의 DELETE를 허용하지 않고 발송 시 활성 Auth session 검사로 차단하며 청소 worker가 남은 연결을 해제한다. offline logout 성공을 새 기능으로 약속하지 않는다. 수용: 해제 유실 재시도·Auth 실패 복구·새B보존·다른기기와선호/OS권한보존.

<a id="api-not-008"></a>

## API-NOT-008 — GET `/v1/me/digest-issues`

REQ-NOTI-004, NOT05. FE DigestSource.fetchIssues/createDigestStore. query 없음(임의 userId/limit 거절), 수신자 본인만. `publishedAt DESC,id ASC` 최신10개이며 날짜 중복도 issueID로 구별한다. 결과 `{userId,issues:[{id,publishedAt,date}]}`; date는YYYY-MM-DD의 유효 달력 날짜다. 보존 기간·시간대는 이 조회 개수로 결정하지 않는다.

```json
{"userId":"10000000-0000-4000-8000-000000000001","issues":[{"id":"50000000-0000-4000-8000-000000000001","publishedAt":"2026-12-04T00:00:00.000Z","date":"2026-12-04"}]}
```

조회 실패503이며 정상 발행 없음은issues=[]다.

```json
{"code":"READ_UNAVAILABLE","message":"Digest 목록을 불러오지 못했어요.","requestId":"90000000-0000-4000-8000-000000000009","fieldErrors":[],"retry":"later"}
```

수용: 10개 불연속 날짜/빈호/동시각ID순, 기존 선택이 있으면유지·없으면최신, 목록 실패와 내용 실패분리. 기존 FE 소스가 동일시각을 입력순으로 유지하던 부분은 명세의 안정 ID순으로 변환한다.

<a id="api-not-009"></a>

## API-NOT-009 — GET `/v1/me/digest-issues/{issueId}`

REQ-NOTI-004·READ001, NOT05/06+Story/현재Block/Mute. FE fetchDigest/DigestPanel.

입력 issueId UUID, 선택 limit1..100 기본20/cursor. 최근10개는 NOT008의 목록 선택 범위다. 이미 받은 본인 issueId는 새 호가 추가되어도 그 이유만으로 접근을 차단하지 않는다. 보관 원본이 존재하고 본인 소유이면 현재 접근 필터를 적용해 조회한다. 과거 browsing UI를 새로 추가하지 않는다. 타인/없는호404. 콘텐츠는 public 또는 수신자 본인 Unlisted만 편성 가능(타인 Unlisted 직접 링크와 발견은 구분). 현재 접근 불가·writer/Publication mute는 필터하고 HiddenStory는 적용하지 않는다. 응답은 `{userId,digest:{id,date,publishedAt,version,articleIds},nextCursor}`; 각 페이지는 필터 후 position ASC이며 articleIds UUID중복없음. 카드의 내용은 기존 CNT 읽기/공개 projection을 통해현재권한으로 조회하며 snapshot사진/제목을 복제하지 않는다.

```json
{"userId":"10000000-0000-4000-8000-000000000001","digest":{"id":"50000000-0000-4000-8000-000000000001","publishedAt":"2026-12-04T00:00:00.000Z","date":"2026-12-04","version":1,"articleIds":[]},"nextCursor":null}
```

Digest push가 후속 연결되면 이 API의 본인 issueId/현재 접근 검사를 재사용한다. 활동 알림용 NOT002와 다른 참조이며 NOT03에 digest kind나 가짜 actor를 추가하지 않는다. 기존 최근10호/선택 UI는 유지하고 실제 수신·화면 연결은 NS-E02에서 확인한다.

고정 편성은 불변이다. cursor는user/issue/version/마지막position/기한에 결속. 차단·mute·권한은 페이지마다 재검사하며 새로 제한된 항목이 빠질 수 있다. 이전 페이지로 돌아와 자동 보충하지 않고 새로고침에서 현재 필터를 반영한다. 이미 로딩한 카드도 권한 변화 관측 후 제거한다. 수신자 소유권과 현재 대상 접근은 매 요청 적용한다.

```json
{"code":"DIGEST_SELECTION_CHANGED","message":"현재 Digest 목록을 다시 확인해 주세요.","requestId":"90000000-0000-4000-8000-000000000010","fieldErrors":[],"retry":"reload"}
```

FE 기존source는 한 호의 전체articleIds를 기대한다. adapter가 같은호 페이지를 합쳐 중복/버전/수명을 검사하고 완료한 자료만 기존 화면 source로 전달하거나 후속 페이지 UI를 별도 검증한다. 부분 실패를 빈호 성공으로 만들지 않는다. 날짜시트Cancel은현재호유지,Done뒤조회; 다른호선택은스크롤초기화·같은호왕복은보존. 수용: 빈호/전부필터/목록실패/내용실패/중간page실패/A→B→A·mute해제·최신호추가.

<a id="api-not-010"></a>

## API-NOT-010 — GET `/v1/me/device-registrations/{installationId}` — 추가

REQ-NOTI-003·AUTH-004, NOT02/08. 앱 재시작/응답유실에서 설치세대·pending결과를 복구하는 최소조회다. 새로운 사용자화면이 아니다. JWT+설치proof 필수, query/body없음. 없는설치404, proof불일치403. 정상은 NOT006의current와같은Registration DTO다. 다른계정의binding이면 ownerID/token/challenge를내보내지않고belongsToCurrentUser=false·canDispatch=false·challenge=null로마스킹한다. 실제소유계정identity는응답하지않는다.

```json
{"installationId":"40000000-0000-4000-8000-000000000001","registrationGeneration":5,"version":6,"state":"unbound","belongsToCurrentUser":false,"permission":"granted","challenge":null,"canDispatch":false}
```
```json
{"code":"INSTALLATION_PROOF_INVALID","message":"기기 연결을 확인할 수 없어요.","requestId":"90000000-0000-4000-8000-000000000011","fieldErrors":[],"retry":"none"}
```

GET은 연결/nonce/기한을갱신하지않는다. 보안저장소손상은기존ID재사용금지→새ID/비밀→NOT006challenge로현재token수신능력확인. 같은설치에서 로컬세대가낮으면현재generation확인후 **현재인증수명의새등록의도**만새세대로발급한다. 과거A의payload에새B의bearer/세대를붙이지않는다. 수용: 유실pending/confirm결과조회·다른계정마스킹·재설치토큰중복·저장실패시허위active금지.
