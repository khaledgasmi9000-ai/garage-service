// Runs both kinds of repair, from the booking to the invoice, on a running installation: node infra/flow-test.mjs
// For development only: it leaves two clients and two invoices behind, and reads the private links in the database,
// because the emails do not exist yet.
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { call, check, finish, signIn } from './lib.mjs';

const run = Date.now().toString().slice(-7);
const [sami, leila] = [await signIn('sami'), await signIn('leila')];

async function ok(user, method, path, body = method === 'GET' ? undefined : {}) {
  const answer = await call(path, { token: user, method, body });
  if (answer.status >= 300) throw new Error(`${method} ${path}: ${answer.status} ${JSON.stringify(answer.body)}`);
  return answer.body;
}

// As the frontend does after each sign-in: a mechanic can be chosen once they are known.
await ok(sami, 'GET', '/api/workshop/me');

function link(plate) {
  const sql = `SELECT tracking_token FROM appointment WHERE plate_number = '${plate}' ORDER BY id DESC LIMIT 1`;
  const token = execFileSync('docker', ['compose', 'exec', '-T', 'mysql', 'sh', '-c',
    'MYSQL_PWD=$WORKSHOP_DB_PASSWORD mysql -h127.0.0.1 -uworkshop -N workshop_db'],
    { cwd: fileURLToPath(new URL('..', import.meta.url)), input: sql, encoding: 'utf8' }).trim();
  return `/api/public/tracking/${token}`;
}

async function checkIn(plate, booking) {
  await ok(null, 'POST', '/api/public/appointments', {
    contactName: `Test ${run}`, contactEmail: 'test@mail.example', contactPhone: '+216 20 000 000',
    plateNumber: plate, make: 'Peugeot', model: '208', problem: '', serviceIds: [],
    preferredAt: new Date(Date.now() + 86_400_000).toISOString(), ...booking,
  });
  const visits = await ok(leila, 'GET', '/api/workshop/appointments');
  const { id } = visits.content.find((v) => v.plateNumber === plate);
  await ok(leila, 'POST', `/api/workshop/appointments/${id}/confirm`, { scheduledAt: new Date().toISOString() });
  const order = await ok(leila, 'POST', `/api/workshop/appointments/${id}/check-in`, { mechanicId: 'sami' });
  return `/api/workshop/repair-orders/${order.id}`;
}

/** The answer of the stock arrives a moment later. */
async function waitFor(order, status) {
  let current;
  for (let i = 0; i < 20; i++) {
    current = await ok(sami, 'GET', order);
    if (current.status === status) break;
    await new Promise((r) => setTimeout(r, 500));
  }
  return current.status;
}

async function repair(order) {
  await ok(sami, 'POST', `${order}/start`);
  const { invoiceId } = await ok(sami, 'POST', `${order}/complete`);
  await ok(leila, 'POST', `${order}/deliver`);
  const invoice = await ok(leila, 'GET', `/api/workshop/invoices/${invoiceId}`);
  return `${invoice.total} for ${invoice.lines.length} lines`;
}

const createService = (name, price, partId) => ok(leila, 'POST', '/api/workshop/services',
  { name: `${name} (test ${run})`, description: '', price, parts: [{ partId, quantity: 1 }] });
const services = [await createService('Oil change', 145, 1), await createService('Brake pads', 135, 4),
  await createService('Timing belt', 480, 6)];

let order;
await check('fixed price: ready once the parts are reserved', 'READY_FOR_REPAIR', async () => {
  order = await checkIn(`${run} TU 1`, { type: 'FIXED_PRICE', serviceIds: [services[0].id, services[1].id] });
  return waitFor(order, 'READY_FOR_REPAIR');
});
await check('fixed price: the invoice is the displayed price', '280 for 2 lines', () => repair(order));

await check('diagnosis: the client sees the quote', 281.435, async () => {
  order = await checkIn(`${run} TU 2`, { type: 'DIAGNOSIS', problem: 'The wheel shakes' });
  await ok(sami, 'POST', `${order}/diagnosis`, {
    diagnosis: 'Front discs are warped.',
    lines: [{ type: 'PART', partId: 5, quantity: 2 },
      { type: 'LABOR', description: 'Replace discs', quantity: 1.5, unitPrice: 35 }],
  });
  await ok(sami, 'POST', `${order}/quote/send`);
  return (await ok(null, 'GET', link(`${run} TU 2`))).quote.total;
});
await check('diagnosis: ready once the client approves', 'READY_FOR_REPAIR', async () => {
  await ok(null, 'POST', `${link(`${run} TU 2`)}/quote/approve`, { revision: 1 });
  return waitFor(order, 'READY_FOR_REPAIR');
});
await check('diagnosis: the invoice is the approved quote', '281.435 for 2 lines', () => repair(order));

await check('a missing part blocks the repair', 'WAITING_PARTS', async () => {
  order = await checkIn(`${run} TU 3`, { type: 'FIXED_PRICE', serviceIds: [services[2].id] });
  return waitFor(order, 'WAITING_PARTS');
});
await ok(leila, 'POST', `${order}/cancel`);
for (const { id, ...service } of services) {
  await ok(leila, 'PUT', `/api/workshop/services/${id}`, { ...service, active: false });
}

finish();
