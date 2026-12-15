const fs = require('node:fs');
const assert = require('node:assert/strict');
const { randomUUID } = require('node:crypto');
const ts = require('typescript');

// 제품 TypeScript를 그대로 불러오되 기기 저장소만 메모리 대역으로 두고 HTTP는 실제 서버에 보낸다.
require.extensions['.ts'] = (module, filename) => {
  const source = fs.readFileSync(filename, 'utf8');
  const compiled = ts.transpileModule(source, { compilerOptions: {
    module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true,
  } });
  module._compile(compiled.outputText, filename);
};
const { createSupabaseAuthGateway } = require('../src/features/auth/data/supabaseAuthGateway.ts');
const { createConnectedAuthSource } = require('../src/features/auth/data/createConnectedAuthSource.ts');

async function main() {
  const config = JSON.parse(fs.readFileSync(0, 'utf8'));
  for (const value of [config.authUrl, config.apiOrigin]) {
    assert.equal(new URL(value).hostname, '127.0.0.1');
    assert.equal(new URL(value).protocol, 'http:');
  }
  let stored = null; let lost = false; let bootstrapCalls = 0;
  const vault = { read: async () => stored, write: async value => { stored = value; } };
  const fetcher = async (url, init) => {
    const response = await fetch(url, init);
    if (url.endsWith('/bootstrap')) {
      bootstrapCalls++;
      if (response.ok && !lost) { lost = true; await response.text(); throw new Error('synthetic-response-loss'); }
    }
    return response;
  };
  const gateway = createSupabaseAuthGateway(config);
  const options = { config, gateway, vault, fetcher, newId: randomUUID };
  const connection = createConnectedAuthSource(options);
  const email = connection.auth.email;
  const attemptId = email.begin(); const signal = new AbortController().signal;
  const challenge = await email.request({ attemptId, email: 'synthetic@example.test', name: '격리 연결 독자', joining: true }, signal);
  const candidate = await email.verify({ attemptId, challengeId: challenge.id, code: '123456' }, signal);
  await assert.rejects(connection.auth.signIn({ userId: candidate, provider: 'Email', scenario: 'success' }));
  assert.equal(lost, true);
  const restored = createConnectedAuthSource(options);
  const user = await restored.auth.restore();
  assert.ok(user); assert.equal(user.name, '격리 연결 독자');
  const onboarding = await restored.onboarding.read(user.id, signal);
  assert.equal(onboarding.version, 0); assert.equal(onboarding.started, false);
  assert.equal(onboarding.accountKind, 'new');
  assert.equal((await restored.profile.readProfile(user.id)).name, '격리 연결 독자');
  await assert.rejects(restored.profile.readProfile(randomUUID()));
  await restored.auth.signOut({ userId: user.id, scenario: 'success' });
  assert.equal(stored, null);
  assert.equal(await createConnectedAuthSource(options).auth.restore(), null);
  assert.equal(bootstrapCalls, 1);
  process.stdout.write(JSON.stringify({ success: true, userId: user.id, bootstrapCalls, recoveredAfterResponseLoss: true }));
}
main().catch(() => { process.stderr.write('FE_AUTH_HTTP_CHECK_FAILED\n'); process.exitCode = 1; });
