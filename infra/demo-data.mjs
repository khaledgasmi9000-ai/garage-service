// Fills an empty installation with invented parts, services, visits and repairs: node infra/demo-data.mjs
// Everything goes through the API, with the demo accounts, so the data follows the real rules and the emails are
// in Mailpit. Only the dates of the older repairs are then moved back in the database.
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { ok, signIn, trackingPath, until } from './lib.mjs';

const [sami, nour, leila, karim] = await Promise.all(['sami', 'nour', 'leila', 'karim'].map(signIn));
// As the website does after each sign-in: Workshop then knows the mechanics.
await Promise.all([sami, nour, leila, karim].map((user) => ok(user, 'GET', '/api/workshop/me')));

const { totalElements } = await ok(leila, 'GET', '/api/inventory/parts');
if (totalElements) {
  console.log('This installation already has parts: nothing was added.');
  process.exit();
}

await ok(karim, 'PUT', '/api/workshop/settings', {
  shopName: 'Garage El Medina', address: '12 Rue des Ateliers, Tunis', phone: '+216 71 555 012',
  currency: 'TND', taxRate: 19, laborRate: 35,
});

const parts = {};
for (const [key, reference, name, unitPrice, quantity, lowStockThreshold] of [
  ['oil', 'OIL-5W30-5L', 'Engine oil 5W-30, 5 L', 78, 24, 6],
  ['oilFilter', 'FLT-OIL', 'Oil filter', 14.5, 30, 8],
  ['airFilter', 'FLT-AIR', 'Air filter', 22, 12, 4],
  ['pads', 'BRK-PAD-F', 'Front brake pads, set', 65, 9, 3],
  ['disc', 'BRK-DSC-F', 'Front brake disc', 92, 5, 4],
  ['belt', 'BLT-TIMING', 'Timing belt kit', 210, 0, 2],
  ['battery', 'BAT-60AH', 'Battery 60 Ah', 245, 4, 2],
  ['plug', 'SPK-PLUG', 'Spark plug', 11.8, 32, 12],
  ['wipers', 'WPR-SET', 'Wiper blades, pair', 28, 2, 4],
  ['coolant', 'CLT-5L', 'Coolant, 5 L', 32, 10, 3],
]) {
  const { id } = await ok(leila, 'POST', '/api/inventory/parts', { reference, name, unitPrice, lowStockThreshold });
  parts[key] = id;
  if (quantity) await ok(leila, 'POST', `/api/inventory/parts/${id}/receipts`, { quantity, reason: 'First delivery' });
}

const services = {};
for (const [key, name, description, price, used] of [
  ['oil', 'Oil change', 'New oil and oil filter, fluid levels checked', 145, ['oil', 'oilFilter']],
  ['yearly', 'Yearly maintenance', 'Oil change, air filter and a 30-point inspection', 220, ['oil', 'oilFilter', 'airFilter']],
  ['pads', 'Front brake pads', 'New pads, discs measured, road test', 135, ['pads']],
  ['belt', 'Timing belt', 'Belt, tensioner and rollers replaced', 480, ['belt']],
  ['alignment', 'Wheel alignment', 'Front and rear geometry, with a printed report', 60, []],
]) {
  const service = { name, description, price, parts: used.map((part) => ({ partId: parts[part], quantity: 1 })) };
  services[key] = (await ok(leila, 'POST', '/api/workshop/services', service)).id;
}

/** During opening hours, a number of days from now. */
function day(days, hour) {
  const date = new Date();
  date.setDate(date.getDate() + days);
  date.setHours(hour, 0, 0, 0);
  return date.toISOString();
}
const mailOf = (name) => `${name.toLowerCase().replaceAll(' ', '.')}@mail.example`;
/** Either the names of services, or the description of a problem. */
function request([contactName, contactPhone, plateNumber, make, model], wanted) {
  const problem = typeof wanted === 'string' ? wanted : '';
  return {
    type: problem ? 'DIAGNOSIS' : 'FIXED_PRICE', serviceIds: problem ? [] : wanted.map((key) => services[key]), problem,
    contactName, contactPhone, contactEmail: mailOf(contactName), plateNumber, make, model,
  };
}

/** From the public page. Only five of these, because of the limit on the form. */
async function book(person, wanted, preferredAt) {
  await ok(null, 'POST', '/api/public/appointments', { ...request(person, wanted), preferredAt });
  const { content } = await ok(leila, 'GET', '/api/workshop/appointments?size=100');
  return content.find((visit) => visit.plateNumber === person[2] && visit.status === 'REQUESTED').id;
}
const visit = (id, action, body) => ok(leila, 'POST', `/api/workshop/appointments/${id}/${action}`, body);
const act = (user, order, action, body) => ok(user, 'POST', `/api/workshop/repair-orders/${order}/${action}`, body);

/** A car brought to the shop, with its repair order. */
async function receive(person, wanted, mechanicId, mileage) {
  const { id } = await ok(leila, 'POST', '/api/workshop/appointments', request(person, wanted));
  return (await visit(id, 'check-in', { mechanicId, mileage })).id;
}
const reach = async (order, status) => {
  const current = await until((s) => s === status,
    async () => (await ok(leila, 'GET', `/api/workshop/repair-orders/${order}`)).status);
  if (current !== status) throw new Error(`Order ${order} is ${current} instead of ${status}`);
};

const amine = ['Amine Jaziri', '+216 20 555 101', '142 TU 3856', 'Volkswagen', 'Golf 7'];

// Delivered last week.
const oil = await receive(amine, ['oil'], 'sami', 98400);
await reach(oil, 'READY_FOR_REPAIR');
await act(sami, oil, 'start');
await act(sami, oil, 'complete');
await act(leila, oil, 'deliver');

// Finished, waiting to be collected.
const hela = ['Hela Gharbi', '+216 22 555 102', '187 TU 902', 'Peugeot', '208'];
const brakes = await receive(hela, 'The steering wheel shakes when I brake', 'sami', 61250);
await act(sami, brakes, 'diagnosis', {
  diagnosis: 'Both front discs are warped and the pads are worn down to 2 mm.',
  lines: [
    { type: 'PART', partId: parts.disc, quantity: 2 },
    { type: 'PART', partId: parts.pads, quantity: 1 },
    { type: 'LABOR', description: 'Replace discs and pads', quantity: 2, unitPrice: 35 },
  ],
});
await act(sami, brakes, 'quote/send');
await ok(null, 'POST', `${await trackingPath(mailOf(hela[0]), 'Your quote is ready')}/quote/approve`, { revision: 1 });
await reach(brakes, 'READY_FOR_REPAIR');
await act(sami, brakes, 'start');
await act(sami, brakes, 'complete');

// Waiting for a part that is out of stock.
const belt = await receive(['Yassine Khelifi', '+216 24 555 103', '203 TU 4471', 'Renault', 'Clio 4'], ['belt'], 'nour', 134900);
await reach(belt, 'WAITING_PARTS');

// Being repaired.
const yearly = await receive(['Rim Bouazizi', '+216 26 555 104', '211 TU 7730', 'Kia', 'Picanto'], ['yearly'], 'nour', 45100);
await reach(yearly, 'READY_FOR_REPAIR');
await act(nour, yearly, 'start');

// Quote sent, no answer yet.
const battery = await receive(['Mehdi Sassi', '+216 28 555 105', '176 TU 1209', 'Hyundai', 'i20'],
  'The engine struggles to start in the morning', 'sami', 82300);
await act(sami, battery, 'diagnosis', {
  diagnosis: 'The battery holds only 40% of its charge. Alternator and starter are fine.',
  lines: [
    { type: 'PART', partId: parts.battery, quantity: 1 },
    { type: 'LABOR', description: 'Replace and test the battery', quantity: 0.5, unitPrice: 35 },
  ],
});
await act(sami, battery, 'quote/send');

// Ready to start.
const pads = await receive(['Ines Chaabane', '+216 50 555 106', '229 TU 5518', 'Citroën', 'C3'], ['pads'], 'sami', 57800);
await reach(pads, 'READY_FOR_REPAIR');

// Needs a diagnosis.
await receive(['Walid Ferjani', '+216 52 555 107', '168 TU 6042', 'Ford', 'Fiesta'],
  'Clicking noise from the front left wheel when turning', 'sami', 119700);

// Visits that will not take place.
const refused = await book(['Sonia Mejri', '+216 53 555 110', '190 TU 8812', 'Opel', 'Corsa'], ['belt'], day(1, 9));
await visit(refused, 'reject', { reason: 'We are fully booked this week.' });
const missed = await book(['Karim Louati', '+216 55 555 111', '215 TU 640', 'Skoda', 'Fabia'], ['oil'], day(2, 14));
await visit(missed, 'confirm', { scheduledAt: day(2, 14) });
await visit(missed, 'cancel');

// Visits to come.
const yaris = await book(['Salma Dridi', '+216 54 555 108', '235 TU 318', 'Toyota', 'Yaris'], ['alignment'], day(1, 10));
await visit(yaris, 'confirm', { scheduledAt: day(1, 10) });
await book(amine, ['pads', 'alignment'], day(3, 11));
await book(['Omar Riahi', '+216 58 555 109', '199 TU 2764', 'Fiat', 'Panda'], 'The air conditioning only blows warm air', day(4, 15));

// The past: the whole story of each order moves together.
const moveBack = (order, hours) => `
  UPDATE repair_order o JOIN appointment a ON a.id = o.appointment_id
    LEFT JOIN quote q ON q.id = o.quote_id
  SET o.created_at = o.created_at - INTERVAL ${hours} HOUR, o.updated_at = o.updated_at - INTERVAL ${hours} HOUR,
    o.closed_at = o.closed_at - INTERVAL ${hours} HOUR, a.created_at = a.created_at - INTERVAL ${hours} HOUR,
    a.preferred_at = a.preferred_at - INTERVAL ${hours} HOUR, a.scheduled_at = a.scheduled_at - INTERVAL ${hours} HOUR,
    q.sent_at = q.sent_at - INTERVAL ${hours} HOUR, q.decided_at = q.decided_at - INTERVAL ${hours} HOUR
  WHERE o.id = ${order};
  UPDATE order_status_history SET changed_at = changed_at - INTERVAL ${hours} HOUR WHERE repair_order_id = ${order};`;
const moveInvoiceBack = (order, hours) => `
  UPDATE billed_repair r JOIN invoice i ON i.id = r.invoice_id
  SET r.completed_at = r.completed_at - INTERVAL ${hours} HOUR, i.issued_at = i.issued_at - INTERVAL ${hours} HOUR
  WHERE r.repair_order_id = ${order};`;
const past = [[oil, 144], [brakes, 48], [belt, 30], [yearly, 26], [battery, 22], [pads, 4]];
/** Uses the account of the service, whose password is known in the container. */
const sql = (service, change) => execFileSync('docker', ['compose', 'exec', '-T', 'mysql', 'sh', '-c',
  `MYSQL_PWD=$${service.toUpperCase()}_DB_PASSWORD mysql -h127.0.0.1 -u${service} ${service}_db`], {
  cwd: fileURLToPath(new URL('..', import.meta.url)), stdio: ['pipe', 'ignore', 'inherit'],
  input: past.map(([order, hours]) => change(order, hours)).join('\n'),
});
// The invoices arrive in Billing a moment after the end of the repairs.
for (const [order] of past) {
  if (['COMPLETED', 'DELIVERED'].includes((await ok(leila, 'GET', `/api/workshop/repair-orders/${order}`)).status)) {
    await until((i) => i.state === 'ISSUED', () => ok(leila, 'GET', `/api/billing/repairs/${order}`));
  }
}
sql('workshop', moveBack);
sql('billing', moveInvoiceBack);

console.log('Demo data added: 10 parts, 5 services, 7 repairs and 5 visits.');

await import('./demo-companies.mjs');
