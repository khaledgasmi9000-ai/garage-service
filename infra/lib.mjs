// Shared by the checks of this folder: sign-in through the real Keycloak page, and calls through the gateway.
import { createHash, randomBytes } from 'node:crypto';
import { readFileSync } from 'node:fs';

const GATEWAY = 'http://localhost:8080';
const REALM = 'http://localhost:8180/realms/garage/protocol/openid-connect';
const WEB = 'http://localhost:4200';
const MAILPIT = 'http://localhost:8025';

const env = readFileSync(new URL('../.env', import.meta.url), 'utf8');
const password = env.match(/^DEMO_PASSWORD=(.*)$/m)[1].trim();
const ask = (url, options = {}) => fetch(url, { redirect: 'manual', signal: AbortSignal.timeout(10_000), ...options });

export async function signIn(username) {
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
export async function check(name, expected, actual) {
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

/** Returns the status and the decoded answer. */
export async function call(path, { token, method = 'GET', body } = {}) {
  const answer = await ask(GATEWAY + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }) },
    body: body && JSON.stringify(body),
  });
  const text = await answer.text();
  return { status: answer.status, body: text ? JSON.parse(text) : null };
}

/** Same as call, but anything other than a success stops the script. */
export async function ok(token, method, path, body = method === 'GET' ? undefined : {}) {
  const answer = await call(path, { token, method, body });
  if (answer.status >= 300) throw new Error(`${method} ${path}: ${answer.status} ${JSON.stringify(answer.body)}`);
  return answer.body;
}

/** Repeats until the result is accepted, because events take a moment. Returns the last result. */
export async function until(accepted, attempt) {
  let result;
  for (let i = 0; i < 40; i++) {
    result = await attempt();
    if (accepted(result)) break;
    await new Promise((r) => setTimeout(r, 500));
  }
  return result;
}

/** Text of the newest email to this address with this subject, read in Mailpit. */
export async function email(to, subject) {
  const search = `${MAILPIT}/api/v1/search?limit=1&query=${encodeURIComponent(`to:"${to}" subject:"${subject}"`)}`;
  const id = await until(Boolean, async () => (await (await ask(search)).json()).messages[0]?.ID);
  if (!id) throw new Error(`no email "${subject}" to ${to}`);
  return (await (await ask(`${MAILPIT}/api/v1/message/${id}`)).json()).Text;
}

/** Private link of a client, as an address of the API. */
export async function trackingPath(to, subject) {
  return `/api/public/tracking/${(await email(to, subject)).match(/\/track\/([\w-]+)/)[1]}`;
}

export function finish() {
  console.log(failed ? `${failed} failed` : 'All checks passed');
  process.exitCode = failed ? 1 : 0;
}
