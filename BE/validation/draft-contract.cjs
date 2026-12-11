// 실제 초안과 발행 옵션 HTTP 표본을 기존 OpenAPI에 대조한다.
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
const branches = new Set();
for (const sample of samples) {
  const base = '/v1/me/drafts';
  const actualId = sample.path.startsWith(base + '/') ? sample.path.slice(base.length + 1) : null;
  const template = actualId === null ? sample.path : base + '/{draftId}';
  const operation = document.paths[template][sample.method];
  const response = operation.responses[String(sample.status)].content['application/json'].schema;
  validate(response, sample.response);
  if (sample.status !== 200) continue;
  operations.add(template + ':' + sample.method);
  if (actualId !== null) validate(operation.parameters.find(p => p.in === 'path').schema, actualId);
  const query = new URLSearchParams(sample.query ?? '');
  for (const name of new Set(query.keys())) {
    const parameter = operation.parameters.find(p => p.in === 'query' && p.name === name);
    if (!parameter) throw new Error('Unexpected successful query');
    const values = query.getAll(name);
    if (parameter.schema.type === 'array' && parameter.explode) {
      validate(parameter.schema, values);
    } else {
      if (values.length !== 1) throw new Error('Unexpected repeated successful query');
      validate(parameter.schema, name === 'limit' ? Number(values[0]) : values[0]);
      if (parameter.schema['x-length-unit'] === 'UTF-16' && values[0].length > parameter.schema.maxLength) throw new Error('Unexpected successful UTF-16 overflow');
    }
  }
  if (sample.method === 'put') {
    const schema = operation.requestBody.content['application/json'].schema;
    validate(schema, sample.request);
    const {operationId, ...missingId} = sample.request;
    rejects(schema, missingId);
    rejects(schema, {...sample.request, document: {...sample.request.document, body: null}});
    rejects(schema, {...sample.request, publishing: {...sample.request.publishing, unlisted: 'false'}});
    branches.add(sample.response.current.state);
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
