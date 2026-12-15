// 실제 초안·발행·멘션·사진 HTTP 표본을 기존 OpenAPI에 대조한다.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const Ajv = require(path.join(root, 'FE/node_modules/ajv'));
const document = JSON.parse(fs.readFileSync(path.join(root, 'AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json'), 'utf8'));
const ajv = new Ajv({allErrors: true, nullable: true, jsonPointers: true, logger: false});
const cache = new Map();

// 같은 스키마를 한 번만 컴파일하고 구성 실패를 호출자에게 전달한다.
function validator(schema) {
  const key = JSON.stringify(schema);
  if (!cache.has(key)) cache.set(key, ajv.compile({...schema, components: document.components}));
  return cache.get(key);
}

// 실패 위치만 보고하고 응답 원문을 출력하지 않는다.
function validate(schema, value) {
  const check = validator(schema);
  if (!check(value)) throw new Error(check.errors.map(e => e.dataPath + ':' + e.keyword).join(','));
}

const samples = JSON.parse(fs.readFileSync(0, 'utf8'));
let counterexamples = 0;
const operations = new Set();
const operationIds = new Set();
const branches = new Set();
for (const sample of samples) {
  const base = '/v1/me/drafts';
  const [actualId, action, checkedOperation] = sample.path.startsWith(base + '/') ? sample.path.slice(base.length + 1).split('/') : [];
  const preparationBase = '/v1/me/asset-preparations';
  const [preparationId, preparationAction] = sample.path.startsWith(preparationBase + '/') ? sample.path.slice(preparationBase.length + 1).split('/') : [];
  const assetMatch = /^\/v1\/assets\/([^/]+)\/access$/.exec(sample.path);
  const holdMatch = /^\/v1\/me\/asset-holds\/([^/]+)$/.exec(sample.path);
  const template = holdMatch ? '/v1/me/asset-holds/{holdId}' : assetMatch ? '/v1/assets/{assetId}/access' : preparationId !== undefined
    ? preparationBase + '/{preparationId}' + (preparationAction ? '/confirmation' : '')
    : actualId === undefined ? sample.path : base + '/{draftId}' + (action ? '/publications' : '') + (checkedOperation ? '/{operationId}' : '');
  const operation = document.paths[template][sample.method];
  const response = operation.responses[String(sample.status)].content['application/json'].schema;
  validate(response, sample.response);
  if (sample.status === 409 && action === 'publications') {
    if ((sample.response.code === 'DRAFT_ALREADY_PUBLISHED') !== ('existingStoryId' in sample.response)) throw new Error('Publication conflict target mismatch');
  }
  if (![200, 201, 202].includes(sample.status)) continue;
  operations.add(template + ':' + sample.method);
  operationIds.add(operation['x-api-id']);
  if (actualId !== undefined) validate(operation.parameters.find(p => p.in === 'path' && p.name === 'draftId').schema, actualId);
  if (checkedOperation) validate(operation.parameters.find(p => p.in === 'path' && p.name === 'operationId').schema, checkedOperation);
  if (preparationId !== undefined) validate(operation.parameters.find(p => p.in === 'path' && p.name === 'preparationId').schema, preparationId);
  const query = new URLSearchParams(sample.query ?? '');
  for (const {name} of operation.parameters.filter(p => p.in === 'query' && p.required)) {
    if (!query.has(name)) throw new Error('Required successful query is missing');
  }
  for (const name of new Set(query.keys())) {
    const parameter = operation.parameters.find(p => p.in === 'query' && p.name === name);
    if (!parameter) throw new Error('Unexpected successful query');
    const values = query.getAll(name);
    if (parameter.schema.type === 'array' && parameter.explode) {
      validate(parameter.schema, values);
    } else {
      if (values.length !== 1) throw new Error('Unexpected repeated successful query');
      if (parameter.schema.type === 'integer' && !/^-?[0-9]+$/.test(values[0])) throw new Error('Unexpected successful integer syntax');
      validate(parameter.schema, parameter.schema.type === 'integer' ? Number(values[0]) : values[0]);
      if (parameter.schema['x-length-unit'] === 'UTF-16' && values[0].length > parameter.schema.maxLength) throw new Error('Unexpected successful UTF-16 overflow');
    }
  }
  if (operation.requestBody) {
    const schema = operation.requestBody.content['application/json'].schema;
    validate(schema, sample.request);
    const {operationId, ...missingId} = sample.request;
    rejects(schema, missingId);
    if (holdMatch) {
      rejects(schema, {...sample.request, expectedVersion: -1});
      rejects(schema, {...sample.request, assetIds: [operationId, operationId]});
      rejects(schema, {...sample.request, assetIds: [null]});
    } else if (template === '/v1/me/asset-preparations') {
      rejects(schema, {...sample.request, bucket: 'wrong-bucket'});
      rejects(schema, {...sample.request, ...(sample.request.file ? {selectionToken: 'fixture'} : {file: {}})});
      rejects(schema, {...sample.request, recoveryOfAssetId: null});
    } else if (preparationAction) {
      rejects(schema, {...sample.request, sha256: null});
      rejects(schema, {...sample.request, sha256: 'AB'.repeat(32)});
      rejects(schema, {...sample.request, ownerId: operationId});
    } else {
      rejects(schema, {...sample.request, document: {...sample.request.document, body: null}});
      rejects(schema, {...sample.request, publishing: {...sample.request.publishing, unlisted: 'false'}});
    }
    if (sample.response.current) branches.add(sample.response.current.state);
  }
  if (action === 'publications') {
    validatePublicationState(sample, response, checkedOperation);
  }
  if (preparationId !== undefined) {
    const value = sample.response;
    if (value.preparationId !== preparationId.toLowerCase()) throw new Error('Preparation path mismatch');
    if (preparationAction && ((sample.status === 202) !== (value.state === 'verifying'))) throw new Error('Preparation status mismatch');
    if (sample.status === 202 && value.confirmationOperationId !== sample.request.operationId.toLowerCase()) throw new Error('Confirmation operation mismatch');
    rejects(response, {...value, preparationId: null});
    rejects(response, {...value, asset: value.asset === null ? {} : null});
    rejects(response, {...value, storageKey: 'internal'});
    const {confirmationOperationId, ...missingConfirmation} = value;
    rejects(response, missingConfirmation);
  }
  if (template === '/v1/me/asset-preparations') {
    const {preparation, upload, replayed} = sample.response;
    if (replayed !== (sample.status === 200) || preparation.operationId !== sample.request.operationId.toLowerCase()) {
      throw new Error('Preparation replay or operation mismatch');
    }
    if ((upload !== null) !== (preparation.state === 'awaiting_upload')) throw new Error('Preparation upload state mismatch');
    if (upload && upload.path !== 'staging/' + preparation.preparationId + '/source') throw new Error('Preparation staging path mismatch');
    rejects(response, {...sample.response, preparation: {...preparation, assetAvailability: 'wrong'}});
    rejects(response, {...sample.response, preparation: {...preparation, deadlineAt: null}});
    if (upload) rejects(response, {...sample.response, upload: {...upload, upsert: true}});
  }
  if (sample.response.state) branches.add(sample.response.state);
  const missing = {...sample.response};
  delete missing[Object.keys(missing)[0]];
  rejects(response, missing);
  if (sample.response.state === 'published') rejects(response, {...sample.response, document: null});
  if ('nextCursor' in sample.response) rejects(response, {...sample.response, nextCursor: 0});
  if ('catalogVersion' in sample.response) rejects(response, {...sample.response, catalogVersion: 'bad'});
  if ('selected' in sample.response) {
    rejects(response, {...sample.response, selected: null});
    const selected = sample.response.selected;
    if (!matchesSelection(selected, query.getAll('selectedIds'))) throw new Error('Selected topic state mismatch');
    if (selected.length) {
      rejects(response, {...sample.response, selected: [{...selected[0], status: 'unknown'}]});
      rejectsVerdict(matchesSelection([], [selected[0].id]));
      rejectsVerdict(matchesSelection([{...selected[0], status: 'valid', topic: null}], [selected[0].id]));
    }
    const available = selected.find(item => item.topic !== null);
    if (available) rejectsVerdict(matchesSelection([{...available, status: 'unavailable'}], [available.id]));
  }
  if ('allowNoPublication' in sample.response) rejects(response, {...sample.response, allowNoPublication: false});
  if (template === '/v1/mention-candidates' && sample.response.items.length) {
    const [candidate] = sample.response.items;
    const {handle, ...missingHandle} = candidate;
    for (const variant of [missingHandle, {...candidate, handle: ''}, {...candidate, writerId: null}, {...candidate, photoAssetId: 1}, {...candidate, email: 'synthetic@example.test'}]) {
      rejects(response, {...sample.response, items: [variant]});
    }
  }
  if (template === '/v1/assets/image-candidates' && sample.response.items.length) {
    const [candidate] = sample.response.items;
    const {selectionToken, ...missingToken} = candidate;
    for (const variant of [missingToken, {...candidate, width: 0}, {...candidate, previewUrl: 'http://example.test/photo'}, {...candidate, selectionExpiresAt: null}, {...candidate, downloadLocation: 'https://example.test'}]) {
      rejects(response, {...sample.response, items: [variant]});
    }
  }
  if (assetMatch) validateAssetAccess(sample, response, operation, assetMatch[1], query);
  if (holdMatch) validateHold(sample, response, operation, holdMatch[1]);
}

// 보유 세대와 명령 적용 세대를 대조하고 종결 집합의 반례를 거절한다.
function validateHold(sample, schema, operation, id) {
  const {operationId, appliedVersion, replayed, current} = sample.response;
  validate(operation.parameters.find(p => p.in === 'path').schema, id);
  for (const {name, schema: headerSchema} of operation.parameters.filter(p => p.in === 'header')) {
    const value = sample.headers[name];
    if (!Array.isArray(value) || value.length !== 1) throw new Error('Invalid successful hold header');
    validate(headerSchema, value[0]);
  }
  const expectedOperation = sample.request?.operationId ?? sample.headers['Idempotency-Key'][0];
  if (current.holdId !== id.toLowerCase() || operationId !== expectedOperation.toLowerCase() ||
    (replayed ? appliedVersion > current.version : appliedVersion !== current.version) || !validHoldState(current)) throw new Error('Hold result mismatch');
  if (sample.method === 'delete' && current.state === 'active') throw new Error('Release returned active hold');
  if (sample.method === 'put' && !replayed) {
    const requested = sample.request.assetIds.map(value => value.toLowerCase()).sort();
    if (current.state !== 'active' || current.editingSessionId !== sample.request.editingSessionId.toLowerCase() ||
      current.purpose !== sample.request.purpose || JSON.stringify(requested) !== JSON.stringify(current.assetIds) ||
      Date.parse(current.expiresAt) - Date.parse(current.updatedAt) !== 30 * 86400000) throw new Error('Put hold result mismatch');
  }
  rejects(schema, {...sample.response, appliedVersion: 0});
  rejects(schema, {...sample.response, current: {...current, state: 'closed'}});
  rejects(schema, {...sample.response, current: {...current, expiresAt: null}});
  rejectsVerdict(validHoldState({...current, state: 'expired', assetIds: [current.holdId]}));
}

// 종결 세대의 항목은 비어 있으며 활성 집합은 정규 순서로 반환된다.
function validHoldState(hold) {
  return hold.state === 'active' ? hold.assetIds.every((id, index) => index === 0 || hold.assetIds[index - 1] < id) : hold.assetIds.length === 0;
}

// 사진 응답의 문맥과 읽기 권한 분기를 실제 표본 및 위반 반례로 확인한다.
function validateAssetAccess(sample, schema, operation, assetId, query) {
  validate(operation.parameters.find(p => p.in === 'path' && p.name === 'assetId').schema, assetId);
  const {asset, access} = sample.response;
  if (asset.assetId !== assetId.toLowerCase() || !assetQueryAllowed(query)) throw new Error('Asset access context mismatch');
  if ((asset.origin === 'unsplash') !== (access.kind === 'external')) throw new Error('Asset origin and capability mismatch');
  if (query.has('expectedAssetVersion') && asset.version !== Number(query.get('expectedAssetVersion'))) throw new Error('Asset version mismatch');
  const {expiresAt, ...missingExpiry} = access;
  rejects(schema, {asset, access: missingExpiry});
  rejects(schema, {asset, access: {...access, expiresAt: expiresAt === null ? '2026-12-12T00:00:00Z' : null}});
  rejects(schema, {asset, access: {...access, url: 'http://example.invalid'}});
  rejects(schema, {asset: {...asset, storageKey: 'internal'}, access});
  rejects(schema, {asset: {...asset, width: 0}, access});
  rejectsVerdict(assetQueryAllowed(new URLSearchParams('context=story')));
  rejectsVerdict(assetQueryAllowed(new URLSearchParams('context=draft&contentVersion=current')));
  rejectsVerdict(assetQueryAllowed(new URLSearchParams('context=profile&friendLinkToken=fixture')));
}

// 문맥에 따라 동적으로 달라지는 query 필드를 검사한다.
function assetQueryAllowed(query) {
  return query.get('context') === 'story' ? query.has('contentVersion') : !query.has('contentVersion') && !query.has('friendLinkToken');
}

// 발행 판별 상태와 전송 코드의 의미를 대조하고 조합 반례를 거절한다.
function validatePublicationState(sample, schema, checkedOperation) {
  const value = sample.response;
  if (value.state === 'unresolved') {
    rejects(schema, {...value, result: {}});
    return;
  }
  const result = value.state === 'committed' ? value.result : value;
  if (result.replayed !== (sample.status === 200)) throw new Error('Publication HTTP and replay mismatch');
  if (result.operationId !== (checkedOperation ?? sample.request.operationId).toLowerCase()) throw new Error('Publication operation mismatch');
  if (result.terminalStoredVersion !== result.sourceStoredVersion + 1) throw new Error('Publication version mismatch');
  if (value.state === 'committed') rejects(schema, {...value, result: null});
  else rejects(schema, {...value, receiptId: null});
}

// 선택 응답의 순서와 ID가 요청과 같고 상태와 상세의 조합이 유효한지 확인한다.
function matchesSelection(items, requested) {
  return items.length === requested.length && items.every((item, index) =>
    item.id === requested[index].toLowerCase() &&
    (item.status === 'valid' ? item.topic?.id === item.id : item.status === 'unavailable' && item.topic === null));
}

// 기존 스키마에 반례를 대조하고 검사기 실행 실패는 그대로 전달한다.
function rejects(schema, value) {
  rejectsVerdict(validator(schema)(value));
}

// 실제로 거절된 반례만 검증 수에 포함한다.
function rejectsVerdict(accepted) {
  if (accepted) throw new Error('Draft contract accepted a counterexample');
  counterexamples++;
}

if (counterexamples === 0) throw new Error('Draft counterexamples missing');
console.log('Draft HTTP=' + samples.length + ' operations=' + operations.size + ' variants=' + [...branches].sort().join(',') + ' rejected=' + counterexamples);

// 성공 표본에서 관측한 API 식별자만 전수 추적에 남긴다.
console.log(JSON.stringify({operationIds:[...operationIds].sort(),samples:samples.length,counterexamples,result:'passed'}));
