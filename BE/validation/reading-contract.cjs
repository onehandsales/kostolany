// 합성 시험 응답만 표준입력에서 읽고 실제 HTTP 결과와 기존 OpenAPI를 대조한다.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const Ajv = require(path.join(root, 'FE/node_modules/ajv'));
const document = JSON.parse(fs.readFileSync(path.join(root, 'AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json'), 'utf8'));
const ajv = new Ajv({allErrors: true, nullable: true, jsonPointers: true, logger: false});
// Digest의 표시 날짜는 자릿수뿐 아니라 달력상 가능한 날인지도 검사한다.
ajv.addFormat('date', new Ajv({format: 'full', logger: false}).compile({type: 'string', format: 'date'}));
require(path.join(root, 'AGENT/DESIGN/DB_API_INTEGRATION/validation/account-profile-keyword.cjs'))(ajv);
ajv.addKeyword('x-length-unit', {
  type: 'string', errors: false,
  // 가입 이름의 UTF-16 제한을 JSON Schema의 코드 포인트 제한과 함께 검사한다.
  validate(unit, value, schema) { return unit !== 'UTF-16' || value.length <= schema.maxLength; },
});
const cache = new Map();
// 같은 스키마의 컴파일을 재사용하며 검증 실패에도 응답 원문이나 인증 정보를 출력하지 않는다.
function validate(schema, value, label) {
  const key = JSON.stringify(schema);
  if (!cache.has(key)) cache.set(key, ajv.compile({...schema, components: document.components}));
  const check = cache.get(key);
  if (!check(value)) throw new Error(label + ': ' + check.errors.map(error => error.dataPath + ':' + error.keyword).join(','));
}
const observed = new Set();
const samples = JSON.parse(fs.readFileSync(0, 'utf8'));
for (const sample of samples) {
  const operation = document.paths[sample.path][sample.method];
  const response = operation.responses[String(sample.status)];
  if (!response) throw new Error(operation.operationId + ': undocumented HTTP status ' + sample.status);
  validate(response.content['application/json'].schema, sample.response, operation.operationId + ' response');
  if ([200, 201, 202].includes(sample.status)) {
    observed.add(operation['x-api-id']);
    if (sample.request !== null) validate(operation.requestBody.content['application/json'].schema, sample.request, operation.operationId + ' request');
  }
}
// 실제 성공 표본에 작은 형식 위반을 넣어 union·nullable·선택 좌표·카드 검사를 확인한다.
let rejected = 0;
// 유효 요청과 응답의 필수·타입 조건을 각 방향의 스키마로 확인한다.
function reject(sample, mutate, request = false) {
  if (!sample) throw new Error('Missing counterexample source');
  const value = JSON.parse(JSON.stringify(request ? sample.request : sample.response));
  mutate(value);
  const operation = document.paths[sample.path][sample.method];
  const schema = (request ? operation.requestBody : operation.responses[String(sample.status)]).content['application/json'].schema;
  let failed = false;
  try { validate(schema, value, 'counterexample'); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('Counterexample accepted');
}
// 판별형과 빈 값 등 지정한 분기를 실제 성공 표본에서 찾는다.
function successful(id, predicate = () => true, status = 200) {
  return samples.find(s => s.status === status && document.paths[s.path][s.method]['x-api-id'] === id && predicate(s.response));
}
for (const id of ['API-CNT-001', 'API-CNT-002', 'API-DIS-013']) {
  const sample = successful(id);
  if (!sample) throw new Error('Missing reading HTTP sample ' + id);
  reject(sample, value => { if (id === 'API-DIS-013') delete value.snapshot; else delete value.contentVersion; });
  reject(sample, value => { if (id === 'API-DIS-013') value.nextCursor = 17; else value.selection = {contentVersion: value.contentVersion, text: 'x', blocks: [{text:'x', selectable:true, start:-1, end:1}]}; });
}
for (const kind of ['written','reference','leveled']) {
  const sample = successful('API-CNT-001', value => value.body.kind === kind);
  reject(sample, value => { value.body.kind = 'unknown'; });
  reject(sample, value => { value.body.extra = true; });
}
reject(successful('API-CNT-001'), value => { value.hero = {kind:'bundle', bundleKey:null, description:'', caption:''}; });
reject(successful('API-CNT-001'), value => { value.publication = {}; });
reject(successful('API-CNT-002'), value => { value.paragraphs = [null]; });
reject(successful('API-DIS-013', value => value.items.length > 0), value => { value.items[0].bookmarked = null; });
reject(successful('API-DIS-013', value => value.items.length > 0), value => { value.items[0].referenceDisplay = {claps:1,roots:0,evidenceRef:null}; });
reject(successful('API-SHR-001'), value => { value.card.bodyImagesIncluded = true; });
reject(successful('API-SHR-001'), value => { delete value.passage; });
reject(successful('API-SHR-001'), value => { value.target.kind = 'profile'; }, true);
reject(successful('API-SHR-002', value => value.current.status === 'available'), value => { value.current.value.url = null; });
reject(successful('API-SHR-002', value => value.current.status === 'unavailable'), value => { value.current.url = 'https://example.test/'; });
reject(successful('API-SHR-003'), value => { value.destination = 'draft'; });
reject(successful('API-SHR-003'), value => { delete value.friendLinkToken; });
reject(successful('API-SHR-003', value => value.passage !== null), value => { value.passage.text = null; });
reject(successful('API-SHR-003'), value => { value.url = null; }, true);
const offers = successful('API-MEM-001', value => value.offers.length > 0);
reject(offers, value => { value.offers[0].selection = 'unknown'; });
reject(offers, value => { delete value.offers[0].store.offerId; });
reject(offers, value => { value.offers[0].price = 1; });
const membership = successful('API-MEM-002', value => value.tier === 'friend');
reject(membership, value => { delete value.currentPlan.confirmationId; });
reject(membership, value => { value.activeProviders.push('unknown'); });
reject(membership, value => { value.capabilities.audio = 'true'; });
reject(successful('API-MEM-002', value => value.tier === 'free'), value => { delete value.validUntil; });
const preparedApple = successful('API-MEM-003', value => value.binding.provider === 'apple', 201);
const preparedGoogle = successful('API-MEM-003', value => value.binding.provider === 'google', 201);
if (!successful('API-MEM-003')) throw new Error('Missing purchase preparation replay');
reject(preparedApple, value => { value.binding.appAccountToken = null; });
reject(preparedGoogle, value => { value.binding.appAccountToken = '00000000-0000-4000-8000-000000000000'; });
reject(preparedApple, value => { value.purchase.state = 'confirmed'; });
reject(preparedApple, value => { delete value.purchase.current; });
reject(preparedApple, value => { value.displayedPrice.amount = 6.98; }, true);
reject(preparedGoogle, value => { value.provider = 'google'; }, true);
const verifying = successful('API-MEM-004', value => value.state === 'verifying', 202);
const confirmedPurchase = successful('API-MEM-004', value => value.state === 'confirmed');
const confirmedResult = successful('API-MEM-005', value => value.state === 'confirmed');
const scheduledResult = successful('API-MEM-005', value => value.state === 'scheduled');
reject(verifying, value => { value.proof[value.proof.provider === 'apple' ? 'purchaseToken' : 'signedTransaction'] = 'unexpected'; }, true);
reject(verifying, value => { value.result = confirmedPurchase.response.result; });
reject(confirmedPurchase, value => { value.result = null; });
reject(confirmedResult, value => { delete value.current; });
reject(confirmedResult, value => { value.binding = preparedGoogle.response.binding; });
reject(scheduledResult, value => { value.scheduledChange = null; });
const restore = successful('API-MEM-006', value => value.items.length > 0, 202);
const restoreResult = successful('API-MEM-007', value => value.items.some(item => item.state === 'accountMismatch'));
reject(restore, value => { delete value.proofs; }, true);
reject(restore, value => { value.proofs = [null]; }, true);
reject(restoreResult, value => { value.state = 'confirmed'; });
reject(restoreResult, value => { delete value.nextPollAfterSeconds; });
reject(restoreResult, value => { value.items[0].subscriptionId = 5; });
reject(restoreResult, value => { value.items[0].proof = 'synthetic'; });
for (const id of ['API-MEM-008', 'API-MEM-009']) {
  const receipt = successful(id);
  reject(receipt, value => { delete value.received; });
  reject(receipt, value => { value.received = false; });
  reject(receipt, value => { value.proof = 'synthetic'; });
  if (id === 'API-MEM-008') reject(receipt, value => { delete value.signedPayload; }, true);
  else reject(receipt, value => { value.message.data = '#invalid'; }, true);
}
const voices = successful('API-MED-001', value => value.items[0]?.availability === 'unconfigured');
const readyVoice = successful('API-MED-001', value => value.items[0]?.availability === 'ready');
if (!successful('API-MED-001', value => value.items.length === 0)) throw new Error('Missing empty voice search');
reject(voices, value => { delete value.defaultVoiceId; });
reject(voices, value => { delete value.items[0].bindingVersion; });
reject(voices, value => { value.items[0].availability = 'unknown'; });
reject(voices, value => { value.items[0].bindingVersion = 'synthetic'; });
reject(readyVoice, value => { value.items[0].bindingVersion = null; });
reject(readyVoice, value => { value.items[0].supportedLanguages = [42]; });
reject(readyVoice, value => { value.items[0].providerVoiceId = 'synthetic'; });
const preparingAudio = successful('API-MED-002', value => value.status === 'preparing', 202);
const readyAudio = successful('API-MED-003', value => value.status === 'ready');
const unknownAudio = successful('API-MED-003', value => value.status === 'unknown');
reject(preparingAudio, value => { delete value.preparationId; });
reject(preparingAudio, value => { value.storageKey = 'synthetic'; }, true);
reject(readyAudio, value => { value.resource = null; });
reject(readyAudio, value => { value.resource.generation = 0; });
reject(unknownAudio, value => { value.resource = readyAudio.response.resource; });
const downloadManifest = successful('API-MED-004', value => value.items.some(item => item.status === 'eligible'));
const unavailableDownload = successful('API-MED-004', value => value.items.some(item => item.status === 'unavailable'));
const downloadPackage = successful('API-MED-005', value => value.files.some(file => file.asset.origin === 'bundle'));
reject(downloadManifest, value => { delete value.snapshotId; });
reject(downloadManifest, value => { value.items[0].incarnationId = null; });
reject(unavailableDownload, value => { value.items.find(item => item.status === 'unavailable').note = 'private'; });
reject(downloadPackage, value => { delete value.bodyHash; });
reject(downloadPackage, value => { delete value.files.find(file => file.asset.origin === 'bundle').expiresAt; });
reject(downloadPackage, value => { value.files[0].asset.storageKey = 'internal'; });
const availableNotice = successful('API-NOT-001', value => value.notifications.some(row => row.availability === 'available'));
const maskedNotice = successful('API-NOT-001', value => value.notifications.some(row => row.availability === 'unavailable'));
const listDestination = successful('API-NOT-002', value => value.target.kind === 'list');
const responseDestination = successful('API-NOT-002', value => value.target.kind === 'response');
const readNotice = successful('API-NOT-003', value => value.current.read && !value.replayed);
reject(availableNotice, value => { delete value.unreadCount; });
reject(availableNotice, value => { value.notifications.find(row => row.availability === 'available').actor = null; });
reject(availableNotice, value => { value.notifications.find(row => row.availability === 'available').subject = '🎧'.repeat(5001); });
reject(maskedNotice, value => { value.notifications.find(row => row.availability === 'unavailable').subject = 'private'; });
reject(listDestination, value => { delete value.target.owner; });
reject(responseDestination, value => { value.target.url = 'https://example.test'; });
reject(readNotice, value => { value.current.readAt = null; });
reject(readNotice, value => { value.current.inboxVersion = 0; });
reject(readNotice, value => { value.read = false; }, true);
reject(readNotice, value => { delete value.readProof; }, true);
const preferences = successful('API-NOT-004');
const preferenceWrite = successful('API-NOT-005');
if (!successful('API-NOT-005', value => value.replayed && value.current.version > value.appliedVersion)) throw new Error('Missing preference replay with newer current state');
reject(preferences, value => { delete value.preferences.emailEnabled; });
reject(preferences, value => { value.preferences.editors = 'true'; });
reject(preferences, value => { value.preferences.digestFrequency = 'all'; });
reject(preferences, value => { delete value.fieldVersions.mentions; });
reject(preferences, value => { value.fieldVersions.mentions = -1; });
reject(preferences, value => { value.osPermission = 'granted'; });
reject(preferenceWrite, value => { value.current.version = 0; });
reject(preferenceWrite, value => { delete value.current.value; });
reject(preferenceWrite, value => { value.current.field = 'unknown'; });
reject(preferenceWrite, value => { value.expectedFieldVersion = 9007199254740992; }, true);
reject(preferenceWrite, value => { value.value = null; }, true);
const pendingDevice = successful('API-NOT-006', value => value.current.state === 'pending', 202);
const activeDevice = successful('API-NOT-006', value => value.current.canDispatch);
const removedDevice = successful('API-NOT-007', value => value.current.state === 'unbound');
const maskedDevice = successful('API-NOT-010', value => value.state === 'pending' && !value.belongsToCurrentUser);
reject(pendingDevice, value => { value.current.canDispatch = true; });
reject(pendingDevice, value => { value.current.challenge.nonce = 'synthetic'; });
reject(pendingDevice, value => { value.providerToken = null; }, true);
reject(activeDevice, value => { value.current.challenge = pendingDevice.response.current.challenge; });
reject(activeDevice, value => { value.current.providerToken = 'synthetic'; });
reject(removedDevice, value => { delete value.current.registrationGeneration; });
reject(maskedDevice, value => { value.challenge = pendingDevice.response.current.challenge; });
reject(maskedDevice, value => { value.userId = maskedDevice.response.installationId; });
const recentDigest = successful('API-NOT-008', value => value.issues.length === 10);
const digestPage = successful('API-NOT-009', value => value.digest.articleIds.length > 0 && value.nextCursor !== null);
if (!successful('API-NOT-008', value => value.issues.length === 0) ||
    !successful('API-NOT-009', value => value.digest.articleIds.length === 0 && value.nextCursor === null)) {
  throw new Error('Missing empty Digest HTTP sample');
}
reject(recentDigest, value => { delete value.issues[0].publishedAt; });
reject(recentDigest, value => { value.issues.push(value.issues[0]); });
reject(recentDigest, value => { value.issues[0].date = null; });
reject(recentDigest, value => { value.issues[0].date = '2026-02-30'; });
reject(digestPage, value => { delete value.nextCursor; });
reject(digestPage, value => { value.nextCursor = 1; });
reject(digestPage, value => { value.digest.version = 0; });
reject(digestPage, value => { value.digest.articleIds.push(value.digest.articleIds[0]); });
reject(digestPage, value => { value.digest.position = 1; });
reject(digestPage, value => { value.digest.date = '1900-02-29'; });
const partialStats = successful('API-STA-001', value => value.aggregation.status === 'partial' && value.aggregation.completeDates.length > 0);
const missingStats = successful('API-STA-001', value => value.aggregation.status === 'unavailable');
const lifetimeStats = successful('API-STA-002', value => value.stories.length > 0 && value.nextCursor !== null);
if (!successful('API-STA-001', value => value.aggregation.status === 'complete') ||
    !successful('API-STA-002', value => value.stories.length === 0 && value.firstPublishedAt === null)) {
  throw new Error('Missing complete or empty stats HTTP sample');
}
reject(partialStats, value => { value.days[0].reads = null; });
reject(partialStats, value => { value.aggregation.calculatedAsOf = null; });
reject(partialStats, value => { value.month = '2024-13'; });
reject(missingStats, value => { value.days[0].views = 0; value.days[0].reads = 0; });
reject(lifetimeStats, value => { delete value.snapshotId; });
reject(lifetimeStats, value => { value.stories[0].reads = null; });
reject(lifetimeStats, value => { value.stories[0].views = 9007199254740992; });
reject(lifetimeStats, value => { value.stories[0].title = '😀'.repeat(5001); });
const measurement = successful('API-STA-003', value => value.receiptStatus === 'received', 202);
if (!successful('API-STA-003', value => value.receiptStatus === 'duplicate', 202)) throw new Error('Missing measurement replay');
reject(measurement, value => { value.aggregationStatus = 'counted'; });
reject(measurement, value => { value.reads = 1; });
reject(measurement, value => { delete value.eventId; });
reject(measurement, value => { value.sequence = 9007199254740992; }, true);
reject(measurement, value => { value.evidence.foreground = 'true'; }, true);
reject(measurement, value => { value.evidence.reads = 1; }, true);
reject(measurement, value => { value.readerContext = null; }, true);
reject(successful('API-CNT-001', value => typeof value.readerContext === 'string'), value => { value.readerContext = null; });
console.log(JSON.stringify({operations:[...observed],samples:samples.length,counterexamples:rejected,result:'passed'}));
