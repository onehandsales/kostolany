const fs = require('node:fs');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const ts = require('typescript');
require.extensions['.ts'] = (module, filename) => module._compile(ts.transpileModule(fs.readFileSync(filename, 'utf8'), {
  compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true },
}).outputText, filename);
const { createSupabaseAuthGateway } = require('../src/features/auth/data/supabaseAuthGateway.ts');
const { createConnectedAuthSource } = require('../src/features/auth/data/createConnectedAuthSource.ts');
const { createConnectedOnboardingSource } = require('../src/features/onboarding/data/createConnectedOnboardingSource.ts');
async function main() {
  const config = JSON.parse(fs.readFileSync(0, 'utf8'));
  for (const value of [config.authUrl, config.apiOrigin]) assert.equal(new URL(value).hostname, '127.0.0.1');
  let session = null; let journal = null; let loss = ''; const writes = []; const observations = [];
  const fetcher = async (url, init) => {
    const response = await fetch(url, init); const path = new URL(url).pathname;
    observations.push({ path, status: response.status, cache: response.headers.get('cache-control'), requestId: Boolean(response.headers.get('x-request-id')) });
    if (init?.body) writes.push({ path, body: init.body });
    if (loss && path.includes(loss) && init?.body && response.ok) {
      loss = ''; await response.text(); throw Error('synthetic-loss-after-commit');
    }
    return response;
  };
  const options = { config, gateway: createSupabaseAuthGateway(config), fetcher, newId: randomUUID,
    vault: { read: async () => session, write: async v => { session = v; } } };
  let connection = createConnectedAuthSource(options);
  const vault = { read: async () => journal, write: async v => { journal = v; } };
  const signal = new AbortController().signal;
  const email = connection.auth.email; const attemptId = email.begin();
  const challenge = await email.request({ attemptId, email: 'synthetic@example.test', name: '격리 연결 독자', joining: true }, signal);
  const candidate = await email.verify({ attemptId, challengeId: challenge.id, code: '123456' }, signal);
  await connection.auth.signIn({ userId: candidate, provider: 'Email', scenario: 'success' });
  const userId = connection.getUser().id;
  let source = createConnectedOnboardingSource(connection, vault, randomUUID);
  const initial = await source.read(userId, signal); assert.equal(initial.version, 0);
  const topics = (await source.services.topics()).topics; assert.equal(topics.length, 38);
  const directory = await source.services.directory(); assert.equal(directory.identities.length, 1);
  let record = await source.save(userId, { operationId: randomUUID(), expectedVersion: 0, step: 'interests' }, signal);
  await source.services.relationships.read(userId);
  for (const [index, topic] of topics.slice(0, 3).entries()) {
    const command = { operationId: randomUUID(), relationship: { target: { kind: 'topic', id: topic.id }, following: true, email: false } };
    if (index === 1) {
      loss = '/follows/'; await assert.rejects(source.services.relationships.set(userId, command));
      const recovered = await source.services.relationships.set(userId, { ...command, operationId: randomUUID() });
      assert.equal(recovered.replayed, true);
    } else await source.services.relationships.set(userId, command);
  }
  loss = '/transitions';
  await assert.rejects(source.save(userId, { operationId: randomUUID(), expectedVersion: record.version, step: 'following', selectedTopicIds: topics.slice(0, 3).map(t => t.id) }, signal));
  assert.ok(journal);
  connection = createConnectedAuthSource(options); await connection.auth.restore();
  source = createConnectedOnboardingSource(connection, vault, randomUUID);
  record = await source.read(userId, signal); assert.equal(record.step, 'following'); assert.equal(journal, null);
  const relation = source.services.relationships; assert.equal((await relation.read(userId)).relationships.length, 3);
  const target = directory.identities[0];
  await relation.set(userId, { operationId: randomUUID(), relationship: { target: { kind: target.kind, id: target.id }, following: true, email: false } });
  for (const step of ['notifications', 'membership', 'complete']) record = await source.save(userId,
    { operationId: randomUUID(), expectedVersion: record.version, step, ...(step === 'membership' ? { notificationChoice: 'skipped' } : {}) }, signal);
  assert.equal((await source.read(userId, signal)).step, 'complete');
  assert.equal(record.version, 5);
  for (const item of observations) { assert.ok(item.cache.includes('no-store')); assert.equal(item.requestId, true); }
  const duplicated = writes.filter((v, i) => writes.findIndex(w => w.body === v.body) !== i);
  assert.equal(duplicated.length, 2);
  await connection.auth.signOut({ userId, scenario: 'success' });
  process.stdout.write(JSON.stringify({ success: true, topics: topics.length, finalVersion: record.version,
    recoveredWrites: duplicated.length, apiRequests: observations.length, mutations: writes.length }));
}
main().catch(error => { process.stderr.write(`FE_ONBOARDING_HTTP_CHECK_FAILED ${String(error.message).slice(0, 250)}\n`); process.exitCode = 1; });
