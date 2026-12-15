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
const expected = ['001','002','003','004','007','008','009','010'].map(id => 'API-ACC-' + id);
if (expected.some(id => !observed.has(id)) || observed.size !== expected.length) throw new Error('Eight account operations must have actual successful HTTP samples');
// 작은 잘못된 응답과 정규화 경계가 실제 검사 실패·성공으로 구분되는지 확인한다.
let rejected = false;
try { validate({$ref:'#/components/schemas/Reading'}, {defaultLevel:'adult',version:0,updatedAt:'2026-12-06T00:00:00.000Z'}, 'counterexample'); } catch (_) { rejected = true; }
if (!rejected) throw new Error('Invalid virtual timestamp was accepted');
validate(document.components.schemas.ACC004Request.properties.name, '가'.repeat(50), 'NFC input');
rejected = false;
try { validate(document.components.schemas.ACC004Request.properties.name, '가'.repeat(51), 'length counterexample'); } catch (_) { rejected = true; }
if (!rejected) throw new Error('Normalized length overflow was accepted');
console.log(JSON.stringify({operations:observed.size,operationIds:[...observed].sort(),samples:samples.length,counterexamples:2,result:'passed',scope:'actual synthetic Spring HTTP request/response schema; no provider/device execution'}));
