// 실제 공개 신원 HTTP 표본을 기존 OpenAPI 요청과 응답에 대조한다.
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

const base = '/v1/identities/{kind}/{identityId}';
const paths = ['', '/stories', '/lists', '/relationships'].map(suffix => base + suffix);
const samples = JSON.parse(fs.readFileSync(0, 'utf8'));
const observed = new Map();

// 실제 경로 값과 성공한 query를 OpenAPI의 선언 타입으로 확인한다.
function validateRequest(op, match, rawQuery) {
  const query = new URLSearchParams(rawQuery ?? '');
  for (const [key] of query) {
    if (query.getAll(key).length !== 1 || !op.parameters.some(p => p.in === 'query' && p.name === key)) {
      throw new Error('Invalid successful query');
    }
  }
  for (const parameter of op.parameters) {
    const {in: location, name, schema, required} = parameter;
    let value = location === 'path' ? match[name === 'kind' ? 1 : 2] : query.get(name);
    if (value === null) {
      if (required) throw new Error('Missing parameter');
      continue;
    }
    if (schema.type === 'integer') {
      if (!/^-?[0-9]+$/.test(value)) throw new Error('Invalid integer');
      value = Number(value);
    }
    validate(schema, value);
  }
}

for (const sample of samples) {
  const match = sample.path.match(/^\/v1\/identities\/([^/]+)\/([^/]+)(\/stories|\/lists|\/relationships)?$/);
  if (!match) throw new Error('Unknown public identity sample');
  const endpoint = base + (match[3] ?? '');
  const op = document.paths[endpoint].get;
  const response = op.responses[String(sample.status)];
  if (!response) throw new Error('Undocumented status: ' + sample.status);
  validate(response.content['application/json'].schema, sample.response);
  if (sample.status === 200) {
    validateRequest(op, match, sample.query);
    const current = observed.get(endpoint);
    if (!current || (sample.response.items?.length ?? 0) > (current.items?.length ?? 0)) observed.set(endpoint, sample.response);
  }
}

let rejected = 0;
// 성공 표본을 변형하여 필수 필드 누락과 틀린 타입을 실제 검사기로 거절한다.
function reject(schema, original, mutate) {
  const copy = JSON.parse(JSON.stringify(original));
  mutate(copy);
  try {
    validate(schema, copy);
  } catch (_) {
    rejected++;
    return;
  }
  throw new Error('Public identity counterexample accepted');
}

for (const endpoint of paths) {
  if (!observed.has(endpoint)) throw new Error('Missing success coverage: ' + endpoint);
  const value = observed.get(endpoint);
  const schema = document.paths[endpoint].get.responses['200'].content['application/json'].schema;
  if (endpoint === base) {
    reject(schema, value, v => { delete v.pronouns; });
    reject(schema, value, v => { v.identity.kind = 'topic'; });
    reject(schema, value, v => { v.canReadLists = null; });
    if (value.identity.kind === 'writer') reject(schema, value, v => { v.membership = null; });
  } else {
    if (!value.items.length) throw new Error('Missing populated success coverage');
    reject(schema, value, v => { delete v.snapshot; });
    reject(schema, value, v => { v.total = '1'; });
    if (endpoint.endsWith('/stories')) reject(schema, value, v => { v.pinnedIds = null; });
    if (endpoint.endsWith('/lists')) reject(schema, value, v => { v.items[0].itemCount = null; });
    if (endpoint.endsWith('/relationships')) reject(schema, value, v => { delete v.items[0].relationship.version; });
  }
}
console.log('Public identity HTTP samples=' + samples.length + ' operations=' + observed.size + ' rejected=' + rejected);
