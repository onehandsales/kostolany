// 합성 HTTP 표본만 읽어 목록 API의 요청·응답과 기존 OpenAPI를 대조한다.
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '../..');
const Ajv = require(path.join(root, 'FE/node_modules/ajv'));
const document = JSON.parse(fs.readFileSync(path.join(root, 'AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json'), 'utf8'));
const ajv = new Ajv({allErrors: true, nullable: true, jsonPointers: true, logger: false});
require(path.join(root, 'AGENT/DESIGN/DB_API_INTEGRATION/validation/account-profile-keyword.cjs'))(ajv);
ajv.addKeyword('x-length-unit', {type: 'string', errors: false,
  // 공개 문자열의 코드 포인트 상한과 별도로 전송 단위 한도를 검사한다.
  validate(unit, value, schema) { return unit === 'UTF-16' ? value.length <= schema.maxLength : unit === 'UTF-8 bytes' ? Buffer.byteLength(value, 'utf8') <= schema.maxLength : true; },
});
const cache = new Map();
// 원문 없이 오류 위치와 규칙 이름만 출력한다.
function validate(schema, value, label) {
  const key = JSON.stringify(schema);
  if (!cache.has(key)) cache.set(key, ajv.compile({...schema, components: document.components}));
  const check = cache.get(key);
  if (!check(value)) throw new Error(label + ': ' + check.errors.map(e => e.dataPath + ':' + e.keyword).join(','));
}
// 실제 URL은 원본 OpenAPI의 경로 형식으로만 매칭한다.
function operation(sample) {
  const key = document.paths[sample.path]?.[sample.method] ? sample.path : Object.keys(document.paths).find(p => document.paths[p][sample.method] && new RegExp('^' + p.replace(/\{[^}]+\}/g, '[^/]+') + '$').test(sample.path));
  if (!key || !document.paths[key][sample.method]) throw new Error('Unknown HTTP sample');
  return document.paths[key][sample.method];
}
// 실전송된 명령 헤더를 매핑하여 body 없는 DELETE 입력도 원본 스키마와 대조한다.
function validateHighlightHeaders(op, headers) {
  const command = {};
  for (const parameter of op.parameters.filter(p => p['x-command-field'])) {
    const raw = headers[parameter.name];
    if (typeof raw !== 'string' || !raw.length) throw new Error('Invalid command header');
    const numeric = parameter['x-command-field'] !== 'operationId';
    if (numeric && !/^(0|[1-9][0-9]*)$/.test(raw)) throw new Error('Invalid integer header');
    command[parameter['x-command-field']] = numeric ? Number(raw) : raw;
  }
  validate(op['x-command-schema'], command, 'highlight DELETE command');
}
// 명세의 조건부 필드와 JSON 스키마를 성공 신고 표본에 함께 적용한다.
function validateReportRequest(op, body) {
  validate(op.requestBody.content['application/json'].schema, body, op.operationId + ' request');
  if ((body.target.kind === 'response') !== Object.hasOwn(body, 'parent') ||
      (body.alsoBlock && !Object.hasOwn(body, 'expectedBlockVersion'))) {
    throw new Error('Invalid report request condition');
  }
}
const samples = JSON.parse(fs.readFileSync(0, 'utf8'));
const ids = ['001','002','003','004','005','006','007','008','009','010','011','012','013','014','015','016','017','018','019','020','021','022'].map(id => 'API-LIB-' + id).concat('API-COM-008','API-COM-009','API-COM-010','API-COM-011','API-COM-012','API-COM-013','API-COM-014','API-COM-015','API-COM-016','API-COM-017','API-COM-018','API-COM-019','API-COM-020','API-COM-021','API-COM-022');
// 고정 clear 경로가 가변 storyId 경로에 가려지는 검사기 회귀를 막는다.
if (operation({path:'/v1/me/reading-history/clear', method:'post'})['x-api-id'] !== 'API-LIB-022') throw new Error('Static path matching failed');
const observed = new Set();
for (const sample of samples) {
  const op = operation(sample);
  const response = op.responses[String(sample.status)];
  if (!response) throw new Error(op.operationId + ': undocumented HTTP status ' + sample.status);
  validate(response.content['application/json'].schema, sample.response, op.operationId + ' response');
  if (sample.status === 200) {
    observed.add(op['x-api-id']);
    if (op['x-api-id'] === 'API-COM-021') {
      validateReportRequest(op, sample.request);
    } else if (sample.request !== null) {
      validate(op.requestBody.content['application/json'].schema, sample.request, op.operationId + ' request');
    }
    if (op['x-api-id'] === 'API-COM-022') {
      const parameter = op.parameters.find(p => p.in === 'path' && p.name === 'operationId');
      validate(parameter.schema, sample.path.split('/').at(-1), 'report operation path');
    }
    if (['API-LIB-018','API-LIB-021','API-COM-016'].includes(op['x-api-id'])) validateHighlightHeaders(op, sample.commandHeaders);
    if (['API-LIB-019','API-COM-010','API-COM-011','API-COM-012','API-COM-013','API-COM-020'].includes(op['x-api-id'])) {
      if (!sample.query || typeof sample.query !== 'object') throw new Error('Missing query sample');
      for (const [name, value] of Object.entries(sample.query)) {
        const parameter = op.parameters.find(p => p.in === 'query' && p.name === name);
        if (!parameter) throw new Error('Unknown query parameter');
        validate(parameter.schema, value, 'query');
      }
    }
  }
}
let rejected = 0;
// 작은 형식 위반을 실제 검증기로 거절하여 성공 표본만 비교하는 검사를 피한다.
function reject(sample, mutate) {
  const value = JSON.parse(JSON.stringify(sample.response));
  mutate(value);
  let failed = false;
  try { validate(operation(sample).responses['200'].content['application/json'].schema, value, 'counterexample'); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('Counterexample accepted');
}
// 각 endpoint의 정상 표본이 있어야 전체 목록 계약 검사로 판정한다.
for (const id of ids) {
  const sample = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === id);
  if (!sample) throw new Error('Missing HTTP sample ' + id);
  reject(sample, v => { v.unexpected = true; });
  reject(sample, v => { delete v[Object.keys(v)[0]]; });
}
const mutation = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-008');
reject(mutation, v => { v.current = {status:'available', id:'00000000-0000-4000-8000-000000000000'}; });
reject(mutation, v => { v.current.value.item.story = null; });
reject(mutation, v => { v.current.value.item.incarnation = null; });
const page = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-003');
const savedPage = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-013' && s.response.items.length);
reject(savedPage, v => { v.items[0].savedVersion = null; });
reject(savedPage, v => { v.items[0].referenceDisplay = 4; });
reject(savedPage, v => { v.snapshot = null; });
reject(page, v => { v.nextCursor = 4; });
reject(page, v => { v.compositionVersion = 0; });
const edit = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-005');
reject(edit, v => { v.current.value.description = null; });
reject(edit, v => { v.current.value.metadataVersion = 0; });
const deleted = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-006');
reject(deleted, v => { v.current = {status:'deleted', value:{}}; });
const visibility = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-007');
reject(visibility, v => { v.current.value.publicEpoch = 0; });
// 부분 수정의 생략과 null·전송 소유권은 성공 응답 검사와 별도로 확인한다.
function rejectInput(id, value) {
  const sample = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === id);
  let failed = false;
  try { validate(operation(sample).requestBody.content['application/json'].schema, value, 'input counterexample'); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('Input counterexample accepted');
}
rejectInput('API-LIB-005', {...edit.request, name:null});
rejectInput('API-LIB-005', {...edit.request, description:null});
rejectInput('API-LIB-005', {...edit.request, owner:'00000000-0000-4000-8000-000000000000'});
rejectInput('API-LIB-007', {...visibility.request, visibility:'unlisted'});

const note = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-011');
rejectInput('API-LIB-011', {...note.request, text:null});
rejectInput('API-LIB-011', {...note.request, text:'가'.repeat(10923)});
rejectInput('API-LIB-011', {...note.request, text:'가'.repeat(10923)});
rejectInput('API-LIB-011', {...note.request, expectedItemVersion:9007199254740992});
validate(operation(note).requestBody.content['application/json'].schema, {...note.request, text:'가'.repeat(10922)+'ab'}, 'NFC byte boundary');
const order = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-012');
reject(order, v => { v.current.value.storyIds = null; });
reject(order, v => { v.current.value.compositionVersion = 0; });
rejectInput('API-LIB-012', {...order.request, storyIds:null});
rejectInput('API-LIB-012', {...order.request, storyIds:['00000000-0000-4000-8000-000000000000','00000000-0000-4000-8000-000000000000']});
rejectInput('API-LIB-012', {...order.request, expectedCompositionVersion:1.5});
const saved = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-015' && s.request.saved);
reject(saved, v => { v.current.value.version = 0; });
reject(saved, v => { delete v.current.value.publicEpoch; });
reject(saved, v => { v.current = {status:'unavailable', value:v.current.value}; });
rejectInput('API-LIB-015', {...saved.request, expectedPublicEpoch:null});
rejectInput('API-LIB-015', {...saved.request, expectedPublicEpoch:0});
rejectInput('API-LIB-015', {...saved.request, saved:false});
rejectInput('API-LIB-015', {...saved.request, saved:null});
const missingEpoch = {...saved.request};
delete missingEpoch.expectedPublicEpoch;
rejectInput('API-LIB-015', missingEpoch);
rejectInput('API-LIB-015', {...saved.request, expectedVersion:9007199254740992});
const highlights = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-016' && s.response.items.length);
reject(highlights, v => { v.version = null; });
reject(highlights, v => { v.items[0].canOpen = null; });
reject(highlights, v => { v.items[0].passage.start = -1; });
reject(highlights, v => { v.items[0].authorName = null; });
const highlightSave = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-017');
reject(highlightSave, v => { v.current.value.version = null; });
reject(highlightSave, v => { v.current.value.item.canOpen = 'true'; });
rejectInput('API-LIB-017', {...highlightSave.request, passage:null});
rejectInput('API-LIB-017', {...highlightSave.request, expectedCollectionVersion:9007199254740992});
rejectInput('API-LIB-017', {...highlightSave.request, passage:{...highlightSave.request.passage, title:'untrusted'}});
const highlightDelete = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-018');
reject(highlightDelete, v => { delete v.current.value.item; });
reject(highlightDelete, v => { v.current.value.item = {}; });
reject(highlightDelete, v => { v.current = {status:'unavailable', value:v.current.value}; });
for (const headers of [{...highlightDelete.commandHeaders, 'X-Expected-Version':'9007199254740992'}, {...highlightDelete.commandHeaders, 'X-Expected-Collection-Version':'01'}, {...highlightDelete.commandHeaders, 'Idempotency-Key':null}]) {
  let failed = false;
  try { validateHighlightHeaders(operation(highlightDelete), headers); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('DELETE header counterexample accepted');
}
// 이력 페이지의 상태·문맥·nullable과 각 명령의 현재 결과를 독립 반례로 확인한다.
const history = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-019' && s.response.items.length);
reject(history, v => { v.version = null; });
reject(history, v => { v.clearGeneration = -1; });
reject(history, v => { v.items[0].viewed = false; });
reject(history, v => { v.items[0].boundaryVersion = 0; });
reject(history, v => { v.items[0].availability = 'available'; v.items[0].story = null; });
reject(history, v => { v.items[0].visitedAt = 'not-time'; });
const context = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-019' && s.response.visitContext);
reject(context, v => { v.visitContext.token = null; });
reject(context, v => { v.visitContext.token = 'x'.repeat(2049); });
reject(context, v => { v.visitContext.storyBoundaryVersion = 9007199254740992; });
const viewed = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-019' && s.response.viewedStates.length);
reject(viewed, v => { v.viewedStates[0].viewed = null; });
reject(viewed, v => { delete v.viewedStates[0].boundaryVersion; });
for (const id of ['020','021','022']) {
  const change = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-' + id);
  reject(change, v => { v.current.value.version = 0; });
  reject(change, v => { delete v.current.value.entry; });
  reject(change, v => { v.current.value.boundaryVersion = -1; });
  reject(change, v => { v.current = {status:'unavailable', value:v.current.value}; });
}
const visit = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-020');
rejectInput('API-LIB-020', {...visit.request, visitContext:null});
rejectInput('API-LIB-020', {...visit.request, visitContext:''});
rejectInput('API-LIB-020', {...visit.request, visitedAt:'2026-12-10T00:00:00.000Z'});
const clear = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-022');
rejectInput('API-LIB-022', {...clear.request, expectedHistoryGeneration:null});
rejectInput('API-LIB-022', {...clear.request, expectedHistoryGeneration:9007199254740992});
rejectInput('API-LIB-022', {...clear.request, actor:'00000000-0000-4000-8000-000000000000'});
const historyDelete = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-LIB-021');
for (const headers of [{...historyDelete.commandHeaders, 'X-Expected-Boundary-Version':'9007199254740992'}, {...historyDelete.commandHeaders, 'X-Expected-Clear-Generation':'01'}, {...historyDelete.commandHeaders, 'Idempotency-Key':null}]) {
  let failed = false;
  try { validateHighlightHeaders(operation(historyDelete), headers); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('History DELETE header counterexample accepted');
}
const historyParameters = operation(history).parameters.filter(p => p.in === 'query');
for (const [name, value] of [['limit',101], ['limit',null], ['storyIds',[]], ['storyIds',Array(101).fill(history.response.items[0].storyId)], ['contextStoryId','invalid'], ['cursor','']]) {
  let failed = false;
  try { validate(historyParameters.find(p => p.name === name).schema, value, 'history query counterexample'); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('History query counterexample accepted');
}

// 박수 값은 실제 합계·typed target·본인 상한을 독립 필드로 검사한다.
const clap = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-008');
reject(clap, v => { v.mine = 51; });
reject(clap, v => { v.total = null; });
reject(clap, v => { v.target.kind = 'article'; });
reject(clap, v => { v.version = -1; });
// 명령의 현재 결과 union과 필수 CAS 입력을 실제 표본으로 검사한다.
const clapCommand = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-009');
reject(clapCommand, v => { v.current = {status:'available',id:v.operationId}; });
reject(clapCommand, v => { v.current.value.mine = null; });
reject(clapCommand, v => { v.appliedVersion = 0; });
reject(clapCommand, v => { v.current.value.total = 9007199254740992; });
rejectInput('API-COM-009', {...clapCommand.request,action:'toggle'});
rejectInput('API-COM-009', {...clapCommand.request,expectedContributionVersion:null});
rejectInput('API-COM-009', {...clapCommand.request,expectedContributionVersion:1.5});
rejectInput('API-COM-009', {...clapCommand.request,actor:clapCommand.request.operationId});
// 토론과 응답의 nullable·실제 반응·구절·직접 이동 맥락을 작은 위반으로 검증한다.
const discussion = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-010');
reject(discussion, v => { v.owner = null; });
reject(discussion, v => { v.responsesVersion = -1; });
reject(discussion, v => { v.canWrite = 'true'; });
const roots = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-011' && s.response.items.length);
reject(roots, v => { v.items[0].author = null; });
reject(roots, v => { v.items[0].reaction.total = null; });
reject(roots, v => { v.items[0].reaction.version = -1; });
reject(roots, v => { v.items[0].childCount = 1.5; });
reject(roots, v => { delete v.items[0].quote; });
reject(roots, v => { v.discussion = null; });
const quoted = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-013' && s.response.response.quote);
reject(quoted, v => { v.response.quote.start = -1; });
reject(quoted, v => { v.response.quote.contentVersion = 'bad'; });
reject(quoted, v => { v.ancestorIds = null; });
reject(quoted, v => { v.ancestorIds = [1]; });
reject(quoted, v => { v.target.kind = 'article'; });
const replies = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-012' && s.response.items.length);
reject(replies, v => { v.items[0].canEdit = 'false'; });
reject(replies, v => { v.snapshot = null; });
for (const [name, value] of [['limit',101],['limit',null],['preview','true'],['sort','popular'],['cursor','']]) {
  const parameter = operation(roots).parameters.find(p => p.in === 'query' && p.name === name);
  let failed = false;
  try { validate(parameter.schema, value, 'discussion query counterexample'); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('Discussion query counterexample accepted');
}
// 응답 명령의 nullable와 현재 결과 union을 실제 성공 표본의 작은 위반으로 확인한다.
for (const id of ['API-COM-014','API-COM-015','API-COM-016']) {
  const sample = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === id && s.response.current.status === 'available');
  reject(sample, v => { v.appliedVersion = -1; });
  reject(sample, v => { delete v.current.value.quote; });
  reject(sample, v => { v.current.value.body = false; });
  reject(sample, v => { v.current.value.version = 1.5; });
  reject(sample, v => { v.current.value.author = null; });
  reject(sample, v => { v.current = {status:'deleted'}; });
  reject(sample, v => { v.current = {status:'unavailable',id:v.current.value.id,value:v.current.value}; });
}
// 입력 스키마는 필수 nullable의 생략과 명시 null 및 UTF-16 한도를 구분한다.
function rejectResponseRequest(sample, mutate) {
  const value = JSON.parse(JSON.stringify(sample.request));
  mutate(value);
  let failed = false;
  try { validate(operation(sample).requestBody.content['application/json'].schema, value, 'response request counterexample'); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('Response request counterexample accepted');
}
const responseCreate = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-014');
const responseEdit = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-015');
for (const field of ['operationId','body','parentId','quote']) rejectResponseRequest(responseCreate, v => { delete v[field]; });
for (const sample of [responseCreate,responseEdit]) {
  rejectResponseRequest(sample, v => { v.body = null; });
  rejectResponseRequest(sample, v => { v.body = '😀'.repeat(2501); });
  rejectResponseRequest(sample, v => { v.authorId = '00000000-0000-4000-8000-000000000000'; });
}
rejectResponseRequest(responseEdit, v => { v.expectedVersion = null; });
rejectResponseRequest(responseEdit, v => { v.quote = null; });
const responseDelete = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-016');
for (const headers of [{...responseDelete.commandHeaders,'X-Expected-Version':'01'},{...responseDelete.commandHeaders,'X-Expected-Version':'9007199254740992'},{...responseDelete.commandHeaders,'Idempotency-Key':null},{...responseDelete.commandHeaders,'Idempotency-Key':['duplicate','duplicate']}]) {
  let failed = false;
  try { validateHighlightHeaders(operation(responseDelete), headers); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('Response DELETE counterexample accepted');
}
// 단일 반응의 실제 표본은 글 박수와 다른 boolean 및 개인 버전 계약으로 검사한다.
const responseReaction = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-017' && s.response.current.status === 'available');
reject(responseReaction, v => { v.current.value.active = 1; });
reject(responseReaction, v => { v.current.value.total = -1; });
reject(responseReaction, v => { v.current.value.version = null; });
reject(responseReaction, v => { v.current = {status:'unavailable', value:v.current.value}; });
rejectResponseRequest(responseReaction, v => { v.active = null; });
rejectResponseRequest(responseReaction, v => { v.expectedContributionVersion = 9007199254740992; });
// 토론 상태 결과는 독립 상태 버전과 현재 관리권을 필수로 유지한다.
const stateCommand = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-018' && s.response.current.status === 'available');
reject(stateCommand, v => { v.current.value.state = 'deleted'; });
reject(stateCommand, v => { v.current.value.responsesVersion = null; });
reject(stateCommand, v => { delete v.current.value.canManage; });
rejectResponseRequest(stateCommand, v => { v.state = null; });
rejectResponseRequest(stateCommand, v => { v.expectedVersion = -1; });
// 숨김 관리 결과도 원문과 nullable 및 현재 결과 union을 전체 검사한다.
const visibilityCommand = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-019' && s.response.current.status === 'available');
reject(visibilityCommand, v => { v.current.value.hidden = null; });
reject(visibilityCommand, v => { delete v.current.value.quote; });
reject(visibilityCommand, v => { v.current = {status:'unavailable',value:v.current.value}; });
rejectResponseRequest(visibilityCommand, v => { v.hidden = 1; });
rejectResponseRequest(visibilityCommand, v => { delete v.expectedVersion; });
// 숨김 관리 페이지도 기존 응답의 필수·nullable와 페이지 계약을 검증한다.
const hiddenPage = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-020' && s.response.items.length);
reject(hiddenPage, v => { v.items[0].parentId = 1; });
reject(hiddenPage, v => { v.items[0].reaction.active = null; });
reject(hiddenPage, v => { v.items[0].body = 1; });
reject(hiddenPage, v => { delete v.items[0].quote; });
reject(hiddenPage, v => { v.snapshot = null; });
reject(hiddenPage, v => { v.total = -1; });
for (const [name, value] of [['limit',101],['limit',null],['cursor','']]) {
  const parameter = operation(hiddenPage).parameters.find(p => p.in === 'query' && p.name === name);
  let failed = false;
  try { validate(parameter.schema, value, 'hidden query counterexample'); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('Hidden query counterexample accepted');
}
// 접수와 본인 확정 조회는 서로 다른 응답 필드와 비공개 경계를 유지한다.
const report = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-021' && s.request.target.kind === 'response');
const reportResult = samples.find(s => s.status === 200 && operation(s)['x-api-id'] === 'API-COM-022');
reject(report, v => { delete v.replayed; });
reject(report, v => { v.replayed = null; });
reject(report, v => { v.state = 'resolved'; });
reject(report, v => { delete v.blockedWriterId; });
reject(reportResult, v => { v.replayed = false; });
reject(reportResult, v => { v.details = 'synthetic'; });
reject(reportResult, v => { v.blockedWriterId = 1; });
for (const change of [
  v => { delete v.parent; },
  v => { v.target.kind = 'story'; },
  v => { delete v.expectedBlockVersion; },
  v => { v.details = '😀'.repeat(1001); },
  v => { v.details = null; },
  v => { v.target.writerId = v.target.id; },
]) {
  const value = JSON.parse(JSON.stringify(report.request));
  change(value);
  let failed = false;
  try { validateReportRequest(operation(report), value); } catch (_) { failed = true; rejected++; }
  if (!failed) throw new Error('Report request counterexample accepted');
}
console.log(JSON.stringify({operations:[...observed].sort(),samples:samples.length,counterexamples:rejected,result:'passed'}));
