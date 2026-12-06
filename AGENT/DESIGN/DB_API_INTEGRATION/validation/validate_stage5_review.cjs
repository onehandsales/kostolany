// Documentation contracts only: no product import, network, provider or DB execution.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const {execFileSync} = require('child_process');
const root = path.resolve(__dirname, '../../../..');
const Ajv = require(path.join(root, 'FE/node_modules/ajv'));
const read = name => JSON.parse(fs.readFileSync(path.join(__dirname, name), 'utf8'));
const current = read('../openapi/openapi.json');
const baselineCommit = 'b22653bdbfa078a5a153f3e185a148a6ff14674b';
const artifact = 'AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json';
const baselineBytes = execFileSync('git', ['show', baselineCommit + ':' + artifact], {cwd: root, maxBuffer: 8 * 1024 * 1024});
const before = JSON.parse(baselineBytes);
const ajv = new Ajv({allErrors: true, nullable: true, unknownFormats: 'ignore', logger: false});
ajv.addKeyword('x-length-unit', {type: 'string', validate(unit, value, schema) {
  const n = unit === 'UTF-16' ? value.length : Buffer.byteLength(value, 'utf8');
  return (schema.maxLength === undefined || n <= schema.maxLength) && (schema.minLength === undefined || n >= schema.minLength);
}});
let assertions = 0;
const check = (ok, message) => { assertions++; if (!ok) throw new Error(message); };
const compile = (doc, schema) => ajv.compile({...schema, components: doc.components});
const cases = read('stage5-review-cases.json');
let positive = 0, correctedNegative = 0;
for (const test of cases) {
  check(fs.existsSync(path.join(root, test.evidence)), 'evidence: ' + test.name);
  const old = compile(before, {$ref: test.schema});
  const now = compile(current, {$ref: test.schema});
  check(old(test.value), 'baseline did not accept case: ' + test.name);
  check(now(test.value) === test.valid, test.name + ': ' + JSON.stringify(now.errors));
  if (test.valid) positive++; else correctedNegative++;
}
const operations = doc => new Map(Object.values(doc.paths).flatMap(ms => Object.entries(ms).map(([method, op]) => [op['x-api-id'], {method, op}])));
const oldOps = operations(before), newOps = operations(current);
const headers = read('examples.json').filter(e => e.role === 'headers');
const toCommand = (op, wire) => {
  const command = {};
  for (const param of op.parameters.filter(p => p['x-command-field'])) {
    const raw = wire[param.name];
    if (raw === undefined) {
      if (param.required) throw new Error('missing header');
      if (param['x-command-null-on-omission']) command[param['x-command-field']] = null;
      continue;
    }
    if (typeof raw !== 'string' || !raw.length) throw new Error('invalid scalar header');
    const schema = param.schema.$ref ? current.components.schemas[param.schema.$ref.split('/').pop()] : param.schema;
    let value = raw;
    if (schema.type === 'integer') {
      if (!/^(0|[1-9][0-9]*)$/.test(raw) || !Number.isSafeInteger(Number(raw))) throw new Error('invalid integer header');
      value = Number(raw);
    }
    if (!compile(current, param.schema)(value)) throw new Error('invalid header');
    command[param['x-command-field']] = value;
  }
  return command;
};
let transportCases = 0;
for (const e of headers) {
  const api = 'API-' + e.api, {method, op} = newOps.get(api);
  check(method === 'delete' && !op.requestBody, api + ' DELETE body');
  check(!!oldOps.get(api).op.requestBody, api + ' baseline transport');
  const commandSchema = current.components.schemas[op['x-command-schema'].$ref.split('/').pop()];
  const fields = op.parameters.filter(p => p['x-command-field']).map(p => p['x-command-field']).sort();
  check(JSON.stringify(fields) === JSON.stringify(Object.keys(commandSchema.properties).sort()), api + ' field coverage');
  const wire = Object.fromEntries(Object.entries(e.value).map(([k, v]) => [k, String(v)]));
  check(compile(current, op['x-command-schema'])(toCommand(op, wire)), api + ' wire command'); transportCases++;
  for (const p of op.parameters.filter(p => p['x-command-field'] && p.required)) {
    const missing = {...wire}; delete missing[p.name]; let failed = false;
    try { toCommand(op, missing); } catch { failed = true; }
    check(failed, api + ' missing ' + p.name); transportCases++;
  }
  if (api === 'API-LIB-009') {
    const noUndo = {...wire}; delete noUndo['X-Library-Scope-Id'];
    const command = toCommand(op, noUndo);
    check(command.scopeId === null && compile(current, op['x-command-schema'])(command), 'Remove without Undo'); transportCases++;
  }
  if (api === 'API-NOT-007') check(op.parameters.some(p => p.name === 'X-Installation-Proof' && p.required), 'installation proof preserved');
  const numeric = op.parameters.find(p => p['x-command-field'] && p.name.includes('Expected'));
  for (const bad of ['01', '-1', '1e2', '1.0', '9007199254740992', '']) {
    let failed = false;
    try { toCommand(op, {...wire, [numeric.name]: bad}); } catch { failed = true; }
    check(failed, api + ' invalid wire integer'); transportCases++;
  }
}
check(headers.length === 6, 'repaired DELETE coverage');
check([...newOps.values()].filter(v => v.method === 'delete').length === 7, 'all DELETE coverage');
for (const {method, op} of newOps.values()) check(!['get', 'head', 'delete'].includes(method) || !op.requestBody, op.operationId + ' ignored request body');
const inventory = read('stage5-review-inventory.json'), trace = read('traceability.json');
check(inventory.baselineCommit === baselineCommit, 'inventory baseline');
check(JSON.stringify(Object.keys(inventory.requirements).sort()) === JSON.stringify(Object.keys(trace.requirements).sort()), 'all requirement IDs');
for (const [id, row] of Object.entries(inventory.requirements)) {
  // 서비스7에서 ACCOUNT의 기존 bootstrap→Reading list 직접 의존 누락만 보완한다.
  for (const field of ['apis', 'tables', 'boundaries']) {
    const reviewed = field === 'tables' && ['REQ-AUTH-001','REQ-AUTH-002','REQ-AUTH-004','REQ-AUTH-005'].includes(id)
      ? [...new Set([...row[field], 'DB-LIB-01'])].sort() : row[field];
    check(JSON.stringify(reviewed) === JSON.stringify(trace.requirements[id][field]), id + ' ' + field);
  }
  check(inventory.evidenceGroups[row.evidenceGroup].length > 0, id + ' direct evidence group');
  const source = path.resolve(root, 'AGENT/DESIGN/API_OUTLINE', row.functionalSource.split('#')[0]);
  check(fs.existsSync(source), id + ' functional source');
  for (const flow of row.mediumFlows) check(!!inventory.mediumFlows[flow], id + ' flow');
}
for (const kind of ['tables', 'apis']) {
  check(JSON.stringify(inventory[kind].map(r => r.id).sort()) === JSON.stringify(trace[kind].map(r => r.id).sort()), kind + ' complete coverage');
  for (const row of inventory[kind]) check(row.execution === 'not_run' && fs.existsSync(path.join(root, row.source)), row.id + ' source/runtime boundary');
}
check(Object.keys(inventory.mediumFlows).length === 63, 'all archived flows');
for (const [file, hash] of Object.entries(inventory.evidenceHashes)) check(crypto.createHash('sha256').update(fs.readFileSync(path.join(root, file))).digest('hex') === hash, 'evidence changed: ' + file);
check(JSON.stringify(inventory.conditions) === JSON.stringify(read('stage5-status.json').issues), 'nine rows/six issues');
const result = {date: '2026-12-05', baselineCommit, baselineOpenapiSha256: crypto.createHash('sha256').update(baselineBytes).digest('hex'), currentOpenapiSha256: crypto.createHash('sha256').update(fs.readFileSync(path.join(root, artifact))).digest('hex'), schemaCases: cases.length, positivePreserved: positive, previouslyAcceptedNowRejected: correctedNegative, repairedDeleteOperations: headers.length, transportCases, assertions, result: 'passed', scope: 'synthetic document/schema/header conversion checks only; no HTTP, product, proxy, provider or DB execution'};
result.coverage = {requirements: Object.keys(inventory.requirements).length, tables: inventory.tables.length, apis: inventory.apis.length, archivedFlows: Object.keys(inventory.mediumFlows).length, evidenceHashes: Object.keys(inventory.evidenceHashes).length};
fs.writeFileSync(path.join(__dirname, 'stage5-review-result.json'), JSON.stringify(result, null, 2) + '\n');
console.log(JSON.stringify(result, null, 2));
