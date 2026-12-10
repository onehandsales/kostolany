// 기존 FE/node_modules/ajv 6.x만 사용. 설치·네트워크·서버 호출 없음.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const root = path.resolve(__dirname, '../../../..');
const Ajv = require(path.join(root, 'FE/node_modules/ajv'));
const ajv = new Ajv({allErrors: true, schemaId: 'auto', nullable: true, unknownFormats: 'ignore', jsonPointers: true, logger: false});
require('./account-profile-keyword.cjs')(ajv);
ajv.addMetaSchema(require(path.join(root, 'FE/node_modules/ajv/lib/refs/json-schema-draft-04.json')));
ajv.addKeyword('x-length-unit', {type: 'string', errors: false, validate(unit, value, schema) {
  const length = unit === 'UTF-16' ? value.length : Buffer.byteLength(value, 'utf8');
  return (schema.maxLength === undefined || length <= schema.maxLength) && (schema.minLength === undefined || length >= schema.minLength);
}});
const read = name => JSON.parse(fs.readFileSync(path.join(__dirname, name), 'utf8'));
const document = read('../openapi/openapi.json');
const meta = read('openapi-3.0-schema-2024-10-18.json');
const trace = read('traceability.json');
let assertions = 0;
function assert(value, message) { assertions++; if (!value) throw new Error(message); }
assert(ajv.validate(meta, document), 'OpenAPI 3.0 schema: ' + JSON.stringify(ajv.errors));
const operations = new Map();
const identifiers = new Set();
for (const [route, methods] of Object.entries(document.paths)) {
  for (const [method, operation] of Object.entries(methods)) {
    assert(!identifiers.has(operation.operationId), 'duplicate operationId'); identifiers.add(operation.operationId);
    const id = operation['x-api-id']; assert(!operations.has(id), 'duplicate API ID');
    operations.set(id, {operation, route, method});
    const names = [...route.matchAll(/\{([^}]+)\}/g)].map(m => m[1]).sort();
    const pathNames = operation.parameters.filter(p => p.in === 'path' && p.required).map(p => p.name).sort();
    assert(JSON.stringify(names) === JSON.stringify(pathNames), id + ' path parameters');
    assert(!['get', 'head', 'delete'].includes(method) || !operation.requestBody, id + ' body ignored by OAS 3.0.4 consumers');
    const keys = operation.parameters.map(p => p.in + ':' + p.name);
    assert(new Set(keys).size === keys.length, id + ' duplicate parameter');
    assert(operation['x-requirements'].length > 0, id + ' no requirement');
    assert(!route.includes('facebook'), 'excluded Facebook route');
  }
}
assert(operations.size === trace.apis.length, 'operation coverage');
assert(Object.keys(trace.requirements).length === 80, 'requirement coverage');
for (const row of trace.apis) {
  const actual = operations.get(row.id);
  assert(actual && actual.route === row.path && actual.method.toUpperCase() === row.method, row.id + ' trace route');
  assert(JSON.stringify([...actual.operation['x-requirements']].sort()) === JSON.stringify([...row.requirements].sort()), row.id + ' requirement edge');
}
let refs = 0;
function walk(value) {
  if (!value || typeof value !== 'object') return;
  if (value.$ref) {
    assert(value.$ref.startsWith('#/'), 'unresolved external ref ' + value.$ref);
    let target = document;
    for (const part of value.$ref.slice(2).split('/')) target = target && target[part.replace(/~1/g, '/').replace(/~0/g, '~')];
    assert(!!target, 'missing ref ' + value.$ref); refs++;
  }
  if (value.type === 'array') assert(!!value.items, 'empty array items');
  if (value.type === 'object') assert(value.properties || value.additionalProperties && typeof value.additionalProperties === 'object', 'untyped object');
  for (const child of Object.values(value)) walk(child);
}
walk(document);
const cache = new Map();
function compile(schema) {
  const key = JSON.stringify(schema);
  if (!cache.has(key)) cache.set(key, ajv.compile({...schema, components: document.components}));
  return cache.get(key);
}
function schemaFor(example) {
  const op = operations.get('API-' + example.api).operation;
  if (example.role === 'error') return {$ref: '#/components/schemas/Error'};
  if (example.role === 'decoded-provider') return {$ref: '#/components/schemas/RTDNDecoded'};
  if (example.role === 'body') return op.requestBody.content['application/json'].schema;
  if (example.role === 'success') return Object.entries(op.responses).find(([status]) => status.startsWith('2'))[1].content['application/json'].schema;
  const fields = op.parameters.filter(p => p.in === (example.role === 'headers' ? 'header' : 'query') && (example.role !== 'headers' || p['x-command-field']));
  return {type: 'object', additionalProperties: false, properties: Object.fromEntries(fields.map(p => [p.name, p.schema])), required: fields.filter(p => p.required).map(p => p.name)};
}
const examples = read('examples.json');
for (const example of examples) {
  const valid = compile(schemaFor(example));
  assert(valid(example.value), `${example.api} ${example.source}:${example.line}: ${JSON.stringify(valid.errors)}`);
  const source = fs.readFileSync(path.join(root, example.source), 'utf8');
  const block = source.split('\n').slice(example.line - 1).join('\n').match(/^```json\s*([\s\S]*?)```/);
  assert(block && JSON.stringify(JSON.parse(block[1])) === JSON.stringify(example.value), `${example.api} example/source mismatch`);
}
// Every ordinary request object rejects omissions of required top-level fields and unknown input keys.
let negative = 0;
for (const example of examples.filter(e => ['body', 'headers'].includes(e.role) && !e.api.startsWith('MEM-008') && !e.api.startsWith('MEM-009'))) {
  const valid = compile(schemaFor(example));
  const unexpected = {...example.value, __integration_unknown: true};
  assert(!valid(unexpected), example.api + ' unknown request field accepted'); negative++;
  const original = schemaFor(example);
  const actual = original.$ref ? document.components.schemas[original.$ref.split('/').pop()] : original;
  for (const field of actual.required || []) {
    const value = {...example.value}; delete value[field];
    assert(!valid(value), example.api + ' missing required ' + field); negative++;
  }
}
function reject(schema, value, label) { assert(!compile({$ref: '#/components/schemas/' + schema})(value), label); negative++; }
reject('Me', {state: 'ready', userId: null, accountKind: null, email: null, profile: null}, 'ready account nulls');
reject('StatsDay', {date: '2026-12-01', views: 0, reads: null}, 'half-null statistics');
reject('UUID', '00000000-0000-0000-0000-000000000000', 'non-v4 UUID');
reject('V', 9007199254740992, 'unsafe integer');
reject('Decimal', '01.00', 'invalid decimal');
reject('Decimal', '1e3', 'floating monetary exponent');
reject('StoreProof', {provider: 'google', purchaseToken: 'x', signedTransaction: 'y'}, 'mixed store proof');
assert(!compile({type: 'string', maxLength: 3, 'x-length-unit': 'UTF-16'})('😀😀'), 'UTF16 supplementary-plane limit'); negative++;
assert(!compile({type: 'string', maxLength: 5, 'x-length-unit': 'UTF-8 bytes'})('가나'), 'UTF8 byte limit'); negative++;
// 정규화 이후 메모 한도는 원문 코드 포인트나 바이트 수로 대체하지 않는다.
const noteInput = compile(document.components.schemas.LIB011Request.properties.text);
assert(noteInput('가'.repeat(10922) + 'ab'), 'NFC note at byte limit');
assert(noteInput('😀'.repeat(8192)), 'UTF8 note at byte limit');
assert(!noteInput('가'.repeat(10922) + 'abc'), 'NFC note over byte limit'); negative++;
assert(!noteInput('😀'.repeat(8192) + 'x'), 'UTF8 note over byte limit'); negative++;
assert(!noteInput(null), 'note null must be rejected'); negative++;
const providerDate = compile(document.components.schemas.PubSubMessage);
assert(providerDate({messageId: 'fixture', data: 'e30=', publishTime: '2026-12-04T00:00:00Z'}), 'provider RFC3339 date');
const storyExample = examples.find(e => e.api === 'CNT-001' && e.role === 'success');
assert(!!storyExample, 'online Story example missing');
const onlineStory = {...storyExample.value, readerContext: 'integration-fixture-only'};
assert(compile({$ref: '#/components/schemas/StoryRead'})(onlineStory), 'online conditional context');
reject('Story', onlineStory, 'online context leaked into offline/canonical Story');
reject('OfflineHTTPS', 'https://example.invalid/' + 'a'.repeat(2048), 'offline attribution URL limit');
const reviewCases = read('review-cases.json');
for (const test of reviewCases) {
  const valid = compile({$ref: test.schema});
  assert(valid(test.value) === test.valid, 'review regression: ' + test.name + ' ' + JSON.stringify(valid.errors));
  assert(fs.existsSync(path.join(root, test.evidence)), 'review evidence missing: ' + test.evidence);
  if (!test.valid) negative++;
}
const results = {date: '2026-12-05', openapiVersion: document.openapi, validator: 'existing FE AJV ' + require(path.join(root, 'FE/node_modules/ajv/package.json')).version, operations: operations.size, schemas: Object.keys(document.components.schemas).length, refs, examples: examples.length, negativeCases: negative, assertions, officialSchemaSha256: crypto.createHash('sha256').update(fs.readFileSync(path.join(__dirname, 'openapi-3.0-schema-2024-10-18.json'))).digest('hex'), result: 'passed', scope: 'static OpenAPI/schema/example/trace validation; no HTTP/provider execution'};
results.reviewCases = reviewCases.length;
results.artifactSha256 = crypto.createHash('sha256').update(fs.readFileSync(path.join(__dirname, '../openapi/openapi.json'))).digest('hex');
fs.writeFileSync(path.join(__dirname, 'openapi-result.json'), JSON.stringify(results, null, 2) + '\n');
console.log(JSON.stringify(results, null, 2));
