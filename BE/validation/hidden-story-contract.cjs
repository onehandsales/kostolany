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
// 단위별 실행에서도 수집한 API 각각의 실제 표본과 반례를 검사한다.
const expected = ['API-LIB-023', 'API-COM-007'];
let rejected=0;
for (const id of expected.filter(id=>observed.has(id))) {
  const sample=samples.find(s=>s.status===200 && document.paths[s.path][s.method]['x-api-id']===id);
  const schema=document.paths[sample.path].put.responses['200'].content['application/json'].schema;
  const bad=JSON.parse(JSON.stringify(sample.response)); bad.appliedVersion=0;
  const union=JSON.parse(JSON.stringify(sample.response)); union.current.status='invalid';
  for(const value of [bad,union]) {
    let failed=false; try {validate(schema,value,'counterexample');} catch (_) {failed=true; rejected++;}
    if(!failed) throw new Error('Contract counterexample accepted');
  }
}
if (expected.some(id=>!observed.has(id))) throw new Error('Both new product APIs need actual HTTP samples');
console.log(JSON.stringify({operations:[...observed],samples:samples.length,counterexamples:rejected,result:'passed',scope:'synthetic actual HTTP schema only'}));

// 실제 숨김 입력의 금지 null과 Undo 필수 식별자 누락도 스키마가 거절해야 한다.
const hide=samples.find(s=>s.status===200 && s.path==='/v1/me/hidden-stories/{storyId}' && s.request.hidden===true);
const undo=samples.find(s=>s.status===200 && s.path==='/v1/me/hidden-stories/{storyId}' && s.request.hidden===false);
if(!hide || !undo) throw new Error('Hide and Undo successful samples required');
const requestSchema=document.paths[hide.path].put.requestBody.content['application/json'].schema;
const nullId={...hide.request,hideOperationId:null};
const missingId={...undo.request}; delete missingId.hideOperationId;
for(const value of [nullId,missingId]) {
  let failed=false;try {validate(requestSchema,value,'request counterexample');} catch (_) {failed=true;}
  if(!failed) throw new Error('Hide/Undo input counterexample accepted');
}
console.log('Hide/Undo input counterexamples: 2 rejected');
