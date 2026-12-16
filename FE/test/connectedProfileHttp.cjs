const fs = require('node:fs');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const ts = require('typescript');
require.extensions['.ts'] = (module, filename) => module._compile(ts.transpileModule(fs.readFileSync(filename, 'utf8'), {
  compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true },
}).outputText, filename);
const { createSupabaseAuthGateway } = require('../src/features/auth/data/supabaseAuthGateway.ts');
const { createConnectedAuthSource } = require('../src/features/auth/data/createConnectedAuthSource.ts');
const { createConnectedProfileSource } = require('../src/features/profile/data/createConnectedProfileSource.ts');
const { createProfileStore } = require('../src/features/profile/createProfileStore.ts');

async function main() {
  const config = JSON.parse(fs.readFileSync(0, 'utf8'));
  for (const value of [config.authUrl, config.apiOrigin]) assert.equal(new URL(value).hostname, '127.0.0.1');
  let session = null; let journal = null; let lose = false; const samples = []; const writes = [];
  const fetcher = async (url, init) => {
    const response = await fetch(url, init);
    assert.ok(response.headers.get('cache-control').includes('no-store')); assert.ok(response.headers.get('x-request-id'));
    if (new URL(url).pathname === '/v1/me/profile') {
      const payload = await response.clone().json();
      samples.push({ method: init?.method.toLowerCase() ?? 'get', status: response.status, response: payload, request: init?.body ? JSON.parse(init.body) : null });
      if (init?.body) writes.push(init.body);
      if (lose && init?.body && response.ok) { lose = false; await response.text(); throw Error('synthetic-loss-after-commit'); }
    }
    return response;
  };
  const options = { config, gateway: createSupabaseAuthGateway(config), fetcher, newId: randomUUID,
    vault: { read: async () => session, write: async value => { session = value; } } };
  let connection = createConnectedAuthSource(options);
  const vault = { read: async () => journal, write: async value => { journal = value; } };
  const signal = new AbortController().signal; const email = connection.auth.email; const attemptId = email.begin();
  const challenge = await email.request({ attemptId, email: 'synthetic@example.test', name: '격리 연결 독자', joining: true }, signal);
  const candidate = await email.verify({ attemptId, challengeId: challenge.id, code: '123456' }, signal);
  await connection.auth.signIn({ userId: candidate, provider: 'Email', scenario: 'success' });
  const userId = connection.getUser().id;
  let source = createConnectedProfileSource(connection, vault, randomUUID);
  const store = createProfileStore(source, userId); store.setReadScope('session-1'); await store.reload();
  assert.equal(store.getSnapshot().profile.version, 1);
  const fields = { name: '한글😀', bio: '첫 줄\n둘째 줄', pronouns: ['he', 'him'], photo: null };
  assert.equal((await store.save(fields)).status, 'saved'); assert.equal(store.getSnapshot().profile.version, 2);
  assert.equal((await store.save(fields)).status, 'saved'); assert.equal(writes.length, 1);
  lose = true; const lost = { ...fields, name: '응답 유실 복구' };
  assert.equal((await store.save(lost)).status, 'failed'); assert.ok(journal);
  assert.equal((await store.save(lost)).status, 'saved'); assert.equal(store.getSnapshot().profile.version, 3);
  assert.equal(writes[1], writes[2]); assert.equal(journal, null);
  await connection.accountApi(userId).request('/v1/me/profile', { method: 'PUT', body: {
    operationId: randomUUID(), expectedVersion: 3, name: '다른 기기', bio: '', pronouns: [], photoAssetId: null,
  } });
  await assert.rejects(source.saveProfile({ userId, commandId: 4, expectedVersion: 3, fields }), /reload-required/);
  const latest = await source.readProfile(userId); assert.equal(latest.version, 4); assert.equal(latest.name, '다른 기기');
  assert.equal((await source.saveProfile({ userId, commandId: 5, expectedVersion: 4, fields })).version, 5);
  lose = true;
  await assert.rejects(source.saveProfile({ userId, commandId: 6, expectedVersion: 5, fields: { ...fields, name: '재시작 복구' } }));
  assert.ok(journal);
  connection = createConnectedAuthSource(options); await connection.auth.restore();
  source = createConnectedProfileSource(connection, vault, randomUUID);
  assert.equal((await source.readProfile(userId)).name, '재시작 복구'); assert.equal(journal, null);
  assert.equal((await source.readProfile(userId)).version, 6);
  assert.throws(() => source.readProfile(randomUUID()), /CANCELLED/);
  const Ajv = require('ajv'); const ajv = new Ajv({ allErrors: true, nullable: true, logger: false });
  require('../../AGENT/DESIGN/DB_API_INTEGRATION/validation/account-profile-keyword.cjs')(ajv);
  const document = JSON.parse(fs.readFileSync('../AGENT/DESIGN/DB_API_INTEGRATION/openapi/openapi.json', 'utf8'));
  const operation = document.paths['/v1/me/profile']; const cache = new Map();
  const check = (schema, value) => {
    const key = JSON.stringify(schema); if (!cache.has(key)) cache.set(key, ajv.compile({ ...schema, components: document.components }));
    return cache.get(key)(value);
  };
  for (const sample of samples) {
    assert.ok(check(operation[sample.method].responses[String(sample.status)].content['application/json'].schema, sample.response), 'Actual profile response schema');
    if (sample.request) assert.ok(check(operation.put.requestBody.content['application/json'].schema, sample.request), 'Actual profile request schema');
  }
  const valid = samples.find(s => s.method === 'get' && s.status === 200).response;
  const invalid = [{ ...valid, version: 0 }, { ...valid, name: null }, { ...valid, pronouns: null }, { ...valid, userId: 5 },
    { ...valid, photoAssetId: undefined }, { ...valid, createdAt: null }];
  for (const value of invalid) assert.equal(check(operation.get.responses['200'].content['application/json'].schema, value), false);
  const mutation = samples.find(s => s.method === 'put' && s.status === 200).response;
  for (const value of [{ ...mutation, replayed: null }, { ...mutation, current: null }, { ...mutation, appliedVersion: '2' }])
    assert.equal(check(operation.put.responses['200'].content['application/json'].schema, value), false);
  await connection.auth.signOut({ userId, scenario: 'success' });
  process.stdout.write(JSON.stringify({ success: true, profileSamples: samples.length, counterexamples: invalid.length + 3,
    writes: writes.length, finalVersion: 6, canonicalReceipts: 5 }));
}
main().catch(error => { process.stderr.write(`FE_PROFILE_HTTP_CHECK_FAILED ${error.name}: ${String(error.message).slice(0, 180)}\n`); process.exitCode = 1; });
