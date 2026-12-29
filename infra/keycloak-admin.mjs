// Changes the Keycloak realm through its administration API, with the administrator password of .env.
// Run directly, it adds to an existing installation what the company accounts need: node infra/keycloak-admin.mjs
// A new installation gets the same from infra/keycloak/garage-realm.json. Running it again changes nothing.
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

const KEYCLOAK = process.env.KEYCLOAK_ADDRESS ?? 'http://localhost:8180';
const text = (path) => readFileSync(new URL(path, import.meta.url), 'utf8');
const setting = (name) => text('../.env').match(new RegExp(`^${name}=(.*)$`, 'm'))[1].trim();
const model = JSON.parse(text('keycloak/garage-realm.json'));

let token;
async function admin(method, path, body) {
  const answer = await fetch(`${KEYCLOAK}/admin/realms/garage${path}`, {
    method,
    headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
    body: body && JSON.stringify(body),
  });
  if (!answer.ok) throw new Error(`Keycloak: ${method} ${path}: ${answer.status} ${await answer.text()}`);
  const content = await answer.text();
  return content ? JSON.parse(content) : null;
}

async function connect() {
  const answer = await fetch(`${KEYCLOAK}/realms/master/protocol/openid-connect/token`, {
    method: 'POST',
    body: new URLSearchParams({
      grant_type: 'password', client_id: 'admin-cli', username: 'admin', password: setting('KEYCLOAK_ADMIN_PASSWORD'),
    }),
  });
  if (!answer.ok) throw new Error('Keycloak refused the administrator password of .env.');
  token = (await answer.json()).access_token;
}

/** The role, the company number in the token, and the rule that only an administrator can change that number. */
export async function prepareCompanies() {
  await connect();
  const role = model.roles.realm.find((r) => r.name === 'BUSINESS');
  if (!(await admin('GET', '/roles')).some((r) => r.name === role.name)) await admin('POST', '/roles', role);

  // The rule comes before the number can enter a token.
  const [provider] = model.components['org.keycloak.userprofile.UserProfileProvider'];
  const number = JSON.parse(provider.config['kc.user.profile.config'][0]).attributes.find((a) => a.name === 'customer_id');
  const profile = await admin('GET', '/users/profile');
  profile.attributes = [...profile.attributes.filter((a) => a.name !== number.name), number];
  await admin('PUT', '/users/profile', profile);

  const mapper = model.clients[0].protocolMappers.find((m) => m.name === 'company number');
  const [client] = await admin('GET', '/clients?clientId=garage-web');
  if (!client.protocolMappers.some((m) => m.name === mapper.name)) {
    await admin('POST', `/clients/${client.id}/protocol-mappers/models`, mapper);
  }
}

/** Demo account of a company, with the password of the other demo accounts. */
export async function companyAccount(username, firstName, lastName, customerId) {
  await connect();
  const user = {
    username, firstName, lastName, email: `${username}@company.example`, emailVerified: true, enabled: true,
    attributes: { customer_id: [String(customerId)] },
  };
  const find = async () => (await admin('GET', `/users?exact=true&username=${username}`))[0];
  const known = await find();
  if (known) await admin('PUT', `/users/${known.id}`, { ...known, ...user });
  else await admin('POST', '/users', { ...user, credentials: [{ type: 'password', value: setting('DEMO_PASSWORD') }] });
  const { id } = await find();
  await admin('POST', `/users/${id}/role-mappings/realm`, [await admin('GET', '/roles/BUSINESS')]);
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  await prepareCompanies();
  console.log('Keycloak is ready for company accounts.');
}
