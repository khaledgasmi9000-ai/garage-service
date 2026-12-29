// Runs both kinds of repair, from the booking to the invoice, on a running installation: node infra/flow-test.mjs
// For development only: it leaves test clients, parts and invoices behind. The private links are read in Mailpit.
import { check, email, finish, ok, signIn, trackingPath, until } from './lib.mjs';

const run = Date.now().toString().slice(-7);
const client = `test${run}@mail.example`;
const [sami, leila] = [await signIn('sami'), await signIn('leila')];

// As the frontend does after each sign-in: a mechanic can be chosen once they are known.
await ok(sami, 'GET', '/api/workshop/me');

async function checkIn(plate, booking) {
  await ok(null, 'POST', '/api/public/appointments', {
    contactName: `Test ${run}`, contactEmail: client, contactPhone: '+216 20 000 000',
    plateNumber: plate, make: 'Peugeot', model: '208', problem: '', serviceIds: [],
    preferredAt: new Date(Date.now() + 86_400_000).toISOString(), ...booking,
  });
  const visits = await ok(leila, 'GET', '/api/workshop/appointments');
  const { id } = visits.content.find((v) => v.plateNumber === plate);
  await ok(leila, 'POST', `/api/workshop/appointments/${id}/confirm`, { scheduledAt: new Date().toISOString() });
  const order = await ok(leila, 'POST', `/api/workshop/appointments/${id}/check-in`, { mechanicId: 'sami' });
  return `/api/workshop/repair-orders/${order.id}`;
}

const statusOf = async (order) => (await ok(sami, 'GET', order)).status;
/** The answer of the stock arrives a moment later. */
const waitFor = (order, status) => until((s) => s === status, () => statusOf(order));
const stock = async (id) => {
  const { onHand, reserved } = await ok(sami, 'GET', `/api/inventory/parts/${id}`);
  return `${onHand} on hand, ${reserved} reserved`;
};

async function repair(order) {
  await ok(sami, 'POST', `${order}/start`);
  const { id } = await ok(sami, 'POST', `${order}/complete`);
  await ok(leila, 'POST', `${order}/deliver`);
  // Billing makes the invoice a moment later.
  const { invoiceId } = await until((i) => i.state === 'ISSUED', () => ok(sami, 'GET', `/api/billing/repairs/${id}`));
  const invoice = await ok(leila, 'GET', `/api/billing/invoices/${invoiceId}`);
  return `${invoice.total} for ${invoice.details[0].lines.length} lines`;
}

async function createPart(name, unitPrice, quantity) {
  const { id } = await ok(leila, 'POST', '/api/inventory/parts',
    { reference: `${name}-${run}`, name: `${name} (test ${run})`, unitPrice, lowStockThreshold: 0 });
  if (quantity) await ok(leila, 'POST', `/api/inventory/parts/${id}/receipts`, { quantity });
  return id;
}
const [oil, pads, disc, belt] = [await createPart('oil', 78, 1), await createPart('pads', 65, 1),
  await createPart('disc', 92, 2), await createPart('belt', 210, 0)];
const createService = (name, price, partId) => ok(leila, 'POST', '/api/workshop/services',
  { name: `${name} (test ${run})`, description: '', price, parts: [{ partId, quantity: 1 }] });
const services = [await createService('Oil change', 145, oil), await createService('Brake pads', 135, pads),
  await createService('Timing belt', 480, belt)];

let order;
await check('fixed price: ready once the parts are reserved', 'READY_FOR_REPAIR', async () => {
  order = await checkIn(`${run} TU 1`, { type: 'FIXED_PRICE', serviceIds: [services[0].id, services[1].id] });
  return waitFor(order, 'READY_FOR_REPAIR');
});
await check('the parts are reserved', '1 on hand, 1 reserved', () => stock(oil));
await check('fixed price: the invoice is the displayed price', '280 for 2 lines', () => repair(order));
await check('the parts have left the stock', '0 on hand, 0 reserved',
  () => until((s) => s.startsWith('0'), () => stock(oil)));

await check('diagnosis: the client sees the quote', 281.435, async () => {
  order = await checkIn(`${run} TU 2`, { type: 'DIAGNOSIS', problem: 'The wheel shakes' });
  await ok(sami, 'POST', `${order}/diagnosis`, {
    diagnosis: 'Front discs are warped.',
    lines: [{ type: 'PART', partId: disc, quantity: 2 },
      { type: 'LABOR', description: 'Replace discs', quantity: 1.5, unitPrice: 35 }],
  });
  await ok(sami, 'POST', `${order}/quote/send`);
  return (await ok(null, 'GET', await trackingPath(client, 'Your quote is ready'))).quote.total;
});
await check('diagnosis: ready once the client approves', 'READY_FOR_REPAIR', async () => {
  await ok(null, 'POST', `${await trackingPath(client, 'Your quote is ready')}/quote/approve`, { revision: 1 });
  return waitFor(order, 'READY_FOR_REPAIR');
});
await check('diagnosis: the invoice is the approved quote', '281.435 for 2 lines', () => repair(order));

await check('a missing part blocks the repair', 'WAITING_PARTS', async () => {
  order = await checkIn(`${run} TU 3`, { type: 'FIXED_PRICE', serviceIds: [services[2].id] });
  return waitFor(order, 'WAITING_PARTS');
});
await check('the shop is told about it', true, async () => {
  const { number } = await ok(leila, 'GET', order);
  return (await email('workshop@garage.example', `Parts missing: ${number}`)).includes(`(test ${run})`);
});
await check('the delivery releases the repair', 'READY_FOR_REPAIR', async () => {
  await ok(leila, 'POST', `/api/inventory/parts/${belt}/receipts`, { quantity: 1 });
  return waitFor(order, 'READY_FOR_REPAIR');
});
await check('a cancelled repair gives its parts back', '1 on hand, 0 reserved', async () => {
  await ok(leila, 'POST', `${order}/cancel`);
  return until((s) => s.endsWith(' 0 reserved'), () => stock(belt));
});
await check('the client gets the price', true, async () =>
  /Total: 281\.435 TND, tax included/.test(await email(client, 'Your car is ready')));

for (const { id, ...service } of services) {
  await ok(leila, 'PUT', `/api/workshop/services/${id}`, { ...service, active: false });
}

finish();
