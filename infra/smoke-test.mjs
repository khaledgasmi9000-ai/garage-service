// Checks a running installation: node infra/smoke-test.mjs
// Signs in through the Keycloak login page, as the browser does, then calls the API through the gateway.
import { createHash, randomBytes } from 'node:crypto';
import { readFileSync } from 'node:fs';

const GATEWAY = 'http://localhost:8080';
const REALM = 'http://localhost:8180/realms/garage/protocol/openid-connect';
const WEB = 'http://localhost:4200';

const env = readFileSync(new URL('../.env', import.meta.url), 'utf8');
const password = env.match(/^DEMO_PASSWORD=(.*)$/m)[1].trim();
const ask = (url, options = {}) => fetch(url, { redirect: 'manual', signal: AbortSignal.timeout(10_000), ...options });

async function signIn(username) {
  const verifier = randomBytes(32).toString('base64url');
  const login = await ask(`${REALM}/auth?` + new URLSearchParams({
    client_id: 'garage-web', response_type: 'code', scope: 'openid', redirect_uri: `${WEB}/staff`,
    code_challenge_method: 'S256', code_challenge: createHash('sha256').update(verifier).digest('base64url'),
  }));
  const action = (await login.text()).match(/action="([^"]+)"/)?.[1].replaceAll('&amp;', '&');
  if (!action) throw new Error(`no login page (${login.status})`);
  const cookie = login.headers.getSetCookie().map((c) => c.split(';')[0]).join('; ');
  const back = await ask(action, { method: 'POST', headers: { cookie }, body: new URLSearchParams({ username, password }) });
  const location = back.headers.get('location');
  if (!location) throw new Error(`login refused (${back.status})`);
  const answer = await ask(`${REALM}/token`, {
    method: 'POST',
    body: new URLSearchParams({
      grant_type: 'authorization_code', client_id: 'garage-web', redirect_uri: `${WEB}/staff`,
      code: new URL(location).searchParams.get('code'), code_verifier: verifier,
    }),
  });
  return (await answer.json()).access_token;
}

let failed = 0;
async function check(name, expected, actual) {
  let result;
  try {
    result = await actual();
  } catch (e) {
    result = e.message;
  }
  const ok = result === expected;
  if (!ok) failed++;
  console.log(`${ok ? 'ok  ' : 'FAIL'} ${name}${ok ? '' : `: expected ${expected}, got ${result}`}`);
}

const call = (path, token) => ask(GATEWAY + path, token ? { headers: { Authorization: `Bearer ${token}` } } : {});
const status = async (path, token) => (await call(path, token)).status;

await check('no token is refused', 401, () => status('/api/workshop/me'));
await check('an invalid token is refused', 401, () => status('/api/workshop/me', 'not.a.token'));
await check('an unknown path is not found', 404, () => status('/api/other'));

const tokens = {};
for (const [user, role] of [['sami', 'MECHANIC'], ['nour', 'MECHANIC'], ['leila', 'MANAGER'], ['karim', 'ADMIN']]) {
  await check(`${user} signs in and is ${role}`, `${user} ${role}`, async () => {
    tokens[user] = await signIn(user);
    const answer = await call('/api/workshop/me', tokens[user]);
    if (!answer.ok) return answer.status;
    const me = await answer.json();
    return `${me.id} ${me.role}`;
  });
}

const [head, body, signature] = (tokens.sami ?? '..').split('.');
await check('a token with a changed role is refused', 401, () => {
  const claims = JSON.parse(Buffer.from(body, 'base64url'));
  claims.realm_access.roles = ['ADMIN', 'MANAGER'];
  return status('/api/workshop/me', [head, Buffer.from(JSON.stringify(claims)).toString('base64url'), signature].join('.'));
});
await check('Inventory accepts the token too', 404, () => status('/api/inventory/not-built-yet', tokens.sami));

console.log(failed ? `${failed} failed` : 'All checks passed');
process.exitCode = failed ? 1 : 0;
