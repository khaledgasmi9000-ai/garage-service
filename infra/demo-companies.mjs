// Adds two invented companies, their accounts (ines and youssef) and a few visits: node infra/demo-companies.mjs
// Also run by demo-data.mjs. Uses no parts, so the stock does not change. Does nothing if the companies exist.
import { companyAccount, prepareCompanies } from './keycloak-admin.mjs';
import { call, ok, signIn, until } from './lib.mjs';

const COMPANIES = [
  { name: 'Carthage Livraison', taxNumber: '1234567/A/M/000', address: '8 Rue du Lac, Tunis',
    fullName: 'Ines Mejri', phone: '+216 71 555 210', email: 'contact@carthage-livraison.example', username: 'ines' },
  { name: 'Medina Taxi', taxNumber: '7654321/B/M/000', address: '45 Avenue de la Liberté, Tunis',
    fullName: 'Youssef Karoui', phone: '+216 71 555 320', email: 'contact@medina-taxi.example', username: 'youssef' },
];

await prepareCompanies();
const [sami, leila] = await Promise.all(['sami', 'leila'].map(signIn));
await ok(sami, 'GET', '/api/workshop/me');

const { content } = await ok(leila, 'GET', `/api/workshop/customers?search=${encodeURIComponent(COMPANIES[0].name)}`);
if (content.length) {
  console.log('The demo companies already exist: nothing was added.');
  process.exit();
}

const tokens = [];
for (const { name, taxNumber, address, username, ...contact } of COMPANIES) {
  const { id } = await ok(leila, 'POST', '/api/workshop/customers', { ...contact, company: { name, taxNumber, address } });
  const [first, last] = contact.fullName.split(' ');
  await companyAccount(username, first, last, id);
  tokens.push(await signIn(username));
}
const [ines, youssef] = tokens;

const services = await ok(null, 'GET', '/api/public/services');
const alignment = services.find((s) => s.name === 'Wheel alignment')?.id;
const labor = (description, quantity) => ({ type: 'LABOR', description, quantity, unitPrice: 35 });
const inDays = (days) => new Date(Date.now() + days * 86_400_000).toISOString();

async function book(company, plateNumber, make, model, problem, serviceIds = []) {
  await ok(company, 'POST', '/api/business/appointments', {
    type: serviceIds.length ? 'FIXED_PRICE' : 'DIAGNOSIS', serviceIds, problem, plateNumber, make, model,
    phone: '+216 20 555 400', preferredAt: inDays(2),
  });
  return (await ok(company, 'GET', '/api/business/appointments')).find((v) => v.plateNumber === plateNumber).id;
}

async function checkIn(visit) {
  await ok(leila, 'POST', `/api/workshop/appointments/${visit}/confirm`, { scheduledAt: new Date().toISOString() });
  const { id } = await ok(leila, 'POST', `/api/workshop/appointments/${visit}/check-in`, { mechanicId: 'sami', mileage: 84000 });
  return `/api/workshop/repair-orders/${id}`;
}

async function sendQuote(order, diagnosis, ...lines) {
  await ok(sami, 'POST', `${order}/diagnosis`, { diagnosis, lines });
  await ok(sami, 'POST', `${order}/quote/send`);
}

async function repair(order) {
  await ok(sami, 'POST', `${order}/start`);
  await ok(sami, 'POST', `${order}/complete`);
}

// Finished, waiting for an answer, and still to confirm, for the first company.
let order;
if (alignment) {
  order = await checkIn(await book(ines, '201 TU 4410', 'Citroen', 'Berlingo', '', [alignment]));
  await repair(order);
}
order = await checkIn(await book(ines, '201 TU 4411', 'Citroen', 'Berlingo', 'The sliding door does not close'));
await sendQuote(order, 'The rail of the door is bent.', labor('Straighten the rail, adjust the door', 2));
await book(ines, '205 TU 118', 'Renault', 'Kangoo', 'The heating blows cold air');

// One finished repair for the second, which gets one invoice a month. Billing hears about a company a moment later.
const medina = (await ok(leila, 'GET', `/api/workshop/customers?search=${encodeURIComponent(COMPANIES[1].name)}`)).content[0].id;
await until((answer) => answer.status === 200, () => call(`/api/billing/clients/${medina}`, { token: leila }));
await ok(leila, 'PUT', `/api/billing/clients/${medina}`, { mode: 'MONTHLY' });
order = await checkIn(await book(youssef, '198 TU 7302', 'Hyundai', 'Accent', 'The horn does not work'));
await sendQuote(order, 'A wire of the horn is cut.', labor('Repair the wiring of the horn', 1));
await ok(youssef, 'POST', `/api/business/${order.split('/').slice(3).join('/')}/quote/approve`, { revision: 1 });
await repair(order);

console.log('Two companies added. Accounts: ines (Carthage Livraison) and youssef (Medina Taxi).');
