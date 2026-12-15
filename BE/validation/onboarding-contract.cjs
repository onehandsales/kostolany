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
const expected = ['API-DIS-004','API-DIS-008','API-COM-001','API-COM-002','API-ACC-005','API-ACC-006'];
if (expected.some(id => !observed.has(id))) throw new Error('Expected discovery operations need actual HTTP samples');
// 실제 정상 응답을 변형해 nullable·필수·union·버전 검사가 무력하지 않은지 확인한다.
const bad = [
  ['PageTopic', {items:[],nextCursor:null,snapshot:'invalid',total:0,showTotal:true}],
  ['PageTopic', {items:[],nextCursor:null,snapshot:'a'.repeat(64),total:-1,showTotal:true}],
];
// 요청·응답 표본에는 합성 자료만 있으며 실패 시 원문을 출력하지 않는다.
function actual(api) {
  const sample = samples.find(s => s.status === 200 && document.paths[s.path][s.method]['x-api-id'] === api);
  if (!sample) throw new Error('Missing actual sample for counterexample');
  return JSON.parse(JSON.stringify(sample.response));
}
const missingNullable = actual('API-ACC-005'); delete missingNullable.notificationChoice;
bad.push(['Onboarding', missingNullable]);
const wrongVersion = actual('API-COM-002'); wrongVersion.appliedVersion = 0;
bad.push(['MutationRelationship', wrongVersion]);
const mixedUnion = actual('API-COM-002'); mixedUnion.current = {status:'unavailable',id:'00000001-0000-4000-8000-000000000001',value:mixedUnion.current.value};
bad.push(['MutationRelationship', mixedUnion]);
const wrongStep = actual('API-ACC-006'); wrongStep.current.step = 'invented';
bad.push(['WriteOnboarding', wrongStep]);
let rejected = 0;
for (const [name,value] of bad) {
  try {validate({$ref:'#/components/schemas/'+name},value,'counterexample');} catch (_) {rejected++;}
}
if(rejected!==bad.length) throw new Error('Contract counterexamples accepted');
console.log(JSON.stringify({operations:observed.size,operationIds:[...observed].sort(),samples:samples.length,counterexamples:rejected,result:'passed',scope:'synthetic actual HTTP schema only'}));
