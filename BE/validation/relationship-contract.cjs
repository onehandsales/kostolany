// 합성 시험 응답만 표준입력에서 읽고 실제 HTTP 결과와 기존 OpenAPI를 대조한다.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const Ajv = require(path.join(root, 'FE/node_modules/ajv'));
const document = JSON.parse(fs.readFileSync(path.join(root, 'AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json'), 'utf8'));
const ajv = new Ajv({allErrors: true, nullable: true, jsonPointers: true, logger: false});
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
  if (sample.status === 200) {
    observed.add(operation['x-api-id']);
    if (sample.request !== null) validate(operation.requestBody.content['application/json'].schema, sample.request, operation.operationId + ' request');
  }
}
const expected = ['API-COM-003','API-COM-004','API-COM-005','API-COM-006'];
if (expected.some(id => !observed.has(id))) throw new Error('Expected relationship operations need actual HTTP samples');
// 실제 성공 표본을 복사해 필수 nullable·판별 union·페이지 검사의 반례를 만든다.
function actual(api) {
  const sample = samples.find(s => s.status === 200 && document.paths[s.path][s.method]['x-api-id'] === api);
  if (!sample) throw new Error('Missing actual sample for counterexample');
  return JSON.parse(JSON.stringify(sample));
}
const pageSchema = document.paths['/v1/me/moderation-preferences'].get.responses['200'].content['application/json'].schema;
const page = actual('API-COM-004').response; delete page.complete;
const bad = [[pageSchema,page]];
const badComplete = actual('API-COM-004').response; badComplete.complete = 'true';
bad.push([pageSchema,badComplete]);
const entry = actual('API-COM-005').response.current.value; delete entry.scopeId;
bad.push([{$ref:'#/components/schemas/ModerationEntry'},entry]);
const badKind = actual('API-COM-005').response.current.value; badKind.target.kind = 'topic';
bad.push([{$ref:'#/components/schemas/ModerationEntry'},badKind]);
const version = actual('API-COM-006').response; version.appliedVersion = 0;
bad.push([{$ref:'#/components/schemas/MutationModerationEntry'},version]);
const union = actual('API-COM-006').response; union.current = {status:'unavailable', id:'00000001-0000-4000-8000-000000000001', value:union.current.value};
bad.push([{$ref:'#/components/schemas/MutationModerationEntry'},union]);
const email = actual('API-COM-003'); delete email.request.expectedRelationshipVersion;
bad.push([document.paths[email.path].put.requestBody.content['application/json'].schema,email.request]);
let rejected=0;
for (const [schema,value] of bad) {
  try {validate(schema,value,'counterexample');} catch (_) {rejected++;}
}
if(rejected!==bad.length) throw new Error('Contract counterexample accepted');
console.log(JSON.stringify({operations:observed.size,operationIds:[...observed].sort(),samples:samples.length,counterexamples:rejected,result:'passed',scope:'synthetic actual HTTP schema only'}));
