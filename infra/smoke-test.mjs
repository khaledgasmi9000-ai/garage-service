// Checks sign-in and access on a running installation: node infra/smoke-test.mjs
// Signs in through the Keycloak login page, as the browser does, then calls the API through the gateway.
import { call, check, finish, signIn } from './lib.mjs';

const status = async (path, token) => (await call(path, { token })).status;

await check('no token is refused', 401, () => status('/api/workshop/me'));
await check('an invalid token is refused', 401, () => status('/api/workshop/me', 'not.a.token'));
await check('an unknown path is not found', 404, () => status('/api/other'));

const tokens = {};
for (const [user, role] of [['sami', 'MECHANIC'], ['nour', 'MECHANIC'], ['leila', 'MANAGER'], ['karim', 'ADMIN']]) {
  await check(`${user} signs in and is ${role}`, `${user} ${role}`, async () => {
    tokens[user] = await signIn(user);
    const { status, body } = await call('/api/workshop/me', { token: tokens[user] });
    return status === 200 ? `${body.id} ${body.role}` : status;
  });
}

const [head, body, signature] = (tokens.sami ?? '..').split('.');
await check('a token with a changed role is refused', 401, () => {
  const claims = JSON.parse(Buffer.from(body, 'base64url'));
  claims.realm_access.roles = ['ADMIN', 'MANAGER'];
  return status('/api/workshop/me', [head, Buffer.from(JSON.stringify(claims)).toString('base64url'), signature].join('.'));
});
await check('Inventory accepts the token too', 200, () => status('/api/inventory/parts', tokens.sami));
await check('Billing accepts the token too', 200, () => status('/api/billing/summary', tokens.leila));
await check('the website answers', 200, async () => (await fetch('http://localhost:4200/staff')).status);

finish();
