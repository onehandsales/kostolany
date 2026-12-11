// 실제 초안 목록·재개·저장 HTTP 표본을 기존 OpenAPI에 대조한다.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const Ajv = require(path.join(root, 'FE/node_modules/ajv'));
const document = JSON.parse(fs.readFileSync(path.join(root, 'AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json'), 'utf8'));
const ajv = new Ajv({allErrors: true, nullable: true, jsonPointers: true, logger: false});
const cache = new Map();

// 실패 위치만 보고하고 응답 원문을 출력하지 않는다.
function validate(schema, value) {
  const key = JSON.stringify(schema);
  if (!cache.has(key)) cache.set(key, ajv.compile({...schema, components: document.components}));
  const check = cache.get(key);
  if (!check(value)) throw new Error(check.errors.map(e => e.dataPath + ':' + e.keyword).join(','));
}

const samples = JSON.parse(fs.readFileSync(0, 'utf8'));
let counterexamples = 0;
const operations = new Set();
const branches = new Set();
for (const sample of samples) {
  const base = '/v1/me/drafts';
  const actualId = sample.path === base ? null : sample.path.slice(base.length + 1);
  const template = actualId === null ? base : base + '/{draftId}';
  const operation = document.paths[template][sample.method];
  const response = operation.responses[String(sample.status)].content['application/json'].schema;
  validate(response, sample.response);
  if (sample.status !== 200) continue;
  operations.add(template + ':' + sample.method);
  if (actualId !== null) validate(operation.parameters.find(p => p.in === 'path').schema, actualId);
  const query = new URLSearchParams(sample.query ?? '');
  for (const name of new Set(query.keys())) {
    const parameter = operation.parameters.find(p => p.in === 'query' && p.name === name);
    if (!parameter || query.getAll(name).length !== 1) throw new Error('Unexpected successful query');
    validate(parameter.schema, name === 'limit' ? Number(query.get(name)) : query.get(name));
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
}

// 기존 계약이 누락·타입·판별 반례를 실제로 거절하는지 검사한다.
function rejects(schema, value) {
  try {
    validate(schema, value);
  } catch {
    counterexamples++;
    return;
  }
  throw new Error('Draft contract accepted a counterexample');
}

if (counterexamples === 0) throw new Error('Draft counterexamples missing');
console.log('Draft HTTP=' + samples.length + ' operations=' + operations.size + ' variants=' + [...branches].sort().join(',') + ' rejected=' + counterexamples);
