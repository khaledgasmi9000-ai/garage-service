import { OrderDetail, Part, ServiceOffering, Settings, StaffMember } from '../core/models';
import type { MockServer } from './mock-server';

/** Invented demo data. Names, plates and prices are only examples. */

export const STAFF: StaffMember[] = [
  { id: 'sami', fullName: 'Sami Trabelsi', email: 'sami@garage.example', role: 'MECHANIC' },
  { id: 'nour', fullName: 'Nour Ben Ali', email: 'nour@garage.example', role: 'MECHANIC' },
  { id: 'leila', fullName: 'Leila Mansour', email: 'leila@garage.example', role: 'MANAGER' },
  { id: 'karim', fullName: 'Karim Haddad', email: 'karim@garage.example', role: 'ADMIN' },
];

/** Demo accounts only: the username is the id. Keycloak will hold the real accounts. */
export const DEMO_PASSWORD = 'demo';

export const startingSettings = (): Settings => ({
  shopName: 'Garage El Medina',
  address: '12 Rue des Ateliers, Tunis',
  phone: '+216 71 555 012',
  currency: 'TND',
  taxRate: 19,
  laborRate: 35,
});

type Row = Omit<Part, 'available'>;

const part = (
  id: number,
  reference: string,
  name: string,
  unitPrice: number,
  onHand: number,
  lowStockThreshold: number,
): Row => ({
  id,
  reference,
  name,
  unitPrice,
  onHand,
  reserved: 0,
  lowStockThreshold,
  active: true,
});

export const startingParts = (): Row[] => [
  part(1, 'OIL-5W30-5L', 'Engine oil 5W-30, 5 L', 78, 24, 6),
  part(2, 'FLT-OIL', 'Oil filter', 14.5, 30, 8),
  part(3, 'FLT-AIR', 'Air filter', 22, 12, 4),
  part(4, 'BRK-PAD-F', 'Front brake pads, set', 65, 9, 3),
  part(5, 'BRK-DSC-F', 'Front brake disc', 92, 5, 4),
  part(6, 'BLT-TIMING', 'Timing belt kit', 210, 0, 2),
  part(7, 'BAT-60AH', 'Battery 60 Ah', 245, 4, 2),
  part(8, 'SPK-PLUG', 'Spark plug', 11.8, 32, 12),
  part(9, 'WPR-SET', 'Wiper blades, pair', 28, 2, 4),
  part(10, 'CLT-5L', 'Coolant, 5 L', 32, 10, 3),
];

export const startingServices = (): ServiceOffering[] => [
  {
    id: 1,
    name: 'Oil change',
    description: 'New oil and oil filter, fluid levels checked',
    price: 145,
    active: true,
    parts: [
      { partId: 1, partName: 'Engine oil 5W-30, 5 L', quantity: 1 },
      { partId: 2, partName: 'Oil filter', quantity: 1 },
    ],
  },
  {
    id: 2,
    name: 'Yearly maintenance',
    description: 'Oil change, air filter and a 30-point inspection',
    price: 220,
    active: true,
    parts: [
      { partId: 1, partName: 'Engine oil 5W-30, 5 L', quantity: 1 },
      { partId: 2, partName: 'Oil filter', quantity: 1 },
      { partId: 3, partName: 'Air filter', quantity: 1 },
    ],
  },
  {
    id: 3,
    name: 'Front brake pads',
    description: 'New pads, discs measured, road test',
    price: 135,
    active: true,
    parts: [{ partId: 4, partName: 'Front brake pads, set', quantity: 1 }],
  },
  {
    id: 4,
    name: 'Timing belt',
    description: 'Belt, tensioner and rollers replaced',
    price: 480,
    active: true,
    parts: [{ partId: 6, partName: 'Timing belt kit', quantity: 1 }],
  },
  {
    id: 5,
    name: 'Wheel alignment',
    description: 'Front and rear geometry, with a printed report',
    price: 60,
    active: true,
    parts: [],
  },
];

type Person = [name: string, phone: string, plate: string, make: string, model: string];

/** Creates the demo data through the same rules as the screens, with the clock set in the past. */
export function seed(server: MockServer): void {
  const start = Date.now();
  const HOUR = 3_600_000;
  let hoursAgo = 0;
  let steps = 0;
  // A few seconds pass between two calls, so that waiting events get delivered.
  server.clock = () => start - hoursAgo * HOUR + steps * 5000;

  const call = <T>(user: string | null, method: string, path: string, body: unknown = {}): T => {
    steps++;
    return server.handle(method, path, body, user) as T;
  };
  const at = (hours: number) => {
    hoursAgo = hours;
    steps = 0;
  };
  const inHours = (hours: number) => {
    const date = new Date(start + hours * HOUR);
    date.setMinutes(0, 0, 0);
    // Keep the visits inside opening hours.
    date.setHours(Math.min(16, Math.max(8, date.getHours())));
    return date.toISOString();
  };

  const book = (person: Person, services: number[], problem = '', visitIn = 48) => {
    const [contactName, contactPhone, plateNumber, make, model] = person;
    const contactEmail = `${contactName.toLowerCase().replaceAll(' ', '.')}@mail.example`;
    call(null, 'POST', '/api/public/appointments', {
      type: services.length ? 'FIXED_PRICE' : 'DIAGNOSIS',
      serviceIds: services,
      problem,
      contactName,
      contactPhone,
      contactEmail,
      plateNumber,
      make,
      model,
      preferredAt: inHours(visitIn),
    });
    const list = call<{ content: { id: number; plateNumber: string }[] }>(
      'leila',
      'GET',
      '/api/workshop/appointments',
    );
    return Math.max(...list.content.filter((a) => a.plateNumber === plateNumber).map((a) => a.id));
  };
  const confirm = (id: number, visitIn: number) =>
    call('leila', 'POST', `/api/workshop/appointments/${id}/confirm`, {
      scheduledAt: inHours(visitIn),
    });
  const checkIn = (id: number, mechanicId: string | null, mileage: number) => {
    confirm(id, -hoursAgo);
    return call<OrderDetail>('leila', 'POST', `/api/workshop/appointments/${id}/check-in`, {
      mechanicId,
      mileage,
    }).id;
  };
  const act = (user: string, order: number, action: string, body: unknown = {}) =>
    call(user, 'POST', `/api/workshop/repair-orders/${order}/${action}`, body);
  const approve = (order: number) => {
    const { quote, customerEmail } = call<OrderDetail>(
      'leila',
      'GET',
      `/api/workshop/repair-orders/${order}`,
    );
    const emails = call<{ to: string; link: string | null }[]>(null, 'GET', '/api/demo/emails');
    const token = emails
      .find((e) => e.to === customerEmail)
      ?.link?.split('/')
      .pop();
    call(null, 'POST', `/api/public/tracking/${token}/quote/approve`, {
      revision: quote?.revision,
    });
  };

  // Delivered last week.
  at(150);
  const oil = checkIn(
    book(['Amine Jaziri', '+216 20 555 101', '142 TU 3856', 'Volkswagen', 'Golf 7'], [1]),
    'sami',
    98400,
  );
  act('sami', oil, 'start');
  at(146);
  act('sami', oil, 'complete');
  at(143);
  act('leila', oil, 'deliver');

  // Visits that did not take place.
  at(120);
  const refused = book(
    ['Sonia Mejri', '+216 53 555 110', '190 TU 8812', 'Opel', 'Corsa'],
    [4],
    '',
    -90,
  );
  call('leila', 'POST', `/api/workshop/appointments/${refused}/reject`, {
    reason: 'We are fully booked this week.',
  });
  const missed = book(
    ['Karim Louati', '+216 55 555 111', '215 TU 640', 'Skoda', 'Fabia'],
    [1],
    '',
    -70,
  );
  confirm(missed, -70);
  call('leila', 'POST', `/api/workshop/appointments/${missed}/cancel`);

  // Finished, waiting to be collected.
  at(52);
  const brakes = checkIn(
    book(
      ['Hela Gharbi', '+216 22 555 102', '187 TU 902', 'Peugeot', '208'],
      [],
      'The steering wheel shakes when I brake',
    ),
    'sami',
    61250,
  );
  act('sami', brakes, 'diagnosis', {
    diagnosis: 'Both front discs are warped and the pads are worn down to 2 mm.',
    lines: [
      { type: 'PART', partId: 5, quantity: 2 },
      { type: 'PART', partId: 4, quantity: 1 },
      { type: 'LABOR', description: 'Replace discs and pads', quantity: 2, unitPrice: 35 },
    ],
  });
  act('sami', brakes, 'quote/send');
  at(47);
  approve(brakes);
  at(28);
  act('sami', brakes, 'start');
  at(3);
  act('sami', brakes, 'complete');

  // Waiting for a part that is out of stock.
  at(30);
  checkIn(
    book(['Yassine Khelifi', '+216 24 555 103', '203 TU 4471', 'Renault', 'Clio 4'], [4]),
    'nour',
    134900,
  );

  // Being repaired.
  at(26);
  const yearly = checkIn(
    book(['Rim Bouazizi', '+216 26 555 104', '211 TU 7730', 'Kia', 'Picanto'], [2]),
    'nour',
    45100,
  );
  at(1);
  act('nour', yearly, 'start');

  // Quote sent, no answer yet.
  at(22);
  const battery = checkIn(
    book(
      ['Mehdi Sassi', '+216 28 555 105', '176 TU 1209', 'Hyundai', 'i20'],
      [],
      'The engine struggles to start in the morning',
    ),
    'sami',
    82300,
  );
  at(5);
  act('sami', battery, 'diagnosis', {
    diagnosis: 'The battery holds only 40% of its charge. Alternator and starter are fine.',
    lines: [
      { type: 'PART', partId: 7, quantity: 1 },
      { type: 'LABOR', description: 'Replace and test the battery', quantity: 0.5, unitPrice: 35 },
    ],
  });
  act('sami', battery, 'quote/send');

  // Ready to start.
  at(4);
  checkIn(
    book(['Ines Chaabane', '+216 50 555 106', '229 TU 5518', 'Citroën', 'C3'], [3], '', 48),
    'sami',
    57800,
  );

  // Needs a diagnosis.
  at(2);
  checkIn(
    book(
      ['Walid Ferjani', '+216 52 555 107', '168 TU 6042', 'Ford', 'Fiesta'],
      [],
      'Clicking noise from the front left wheel when turning',
    ),
    'sami',
    119700,
  );

  // Visits to come.
  at(6);
  confirm(
    book(['Salma Dridi', '+216 54 555 108', '235 TU 318', 'Toyota', 'Yaris'], [5], '', 20),
    20,
  );
  at(1.5);
  book(['Amine Jaziri', '+216 20 555 101', '142 TU 3856', 'Volkswagen', 'Golf 7'], [3, 5], '', 30);
  at(0.5);
  book(
    ['Omar Riahi', '+216 58 555 109', '199 TU 2764', 'Fiat', 'Panda'],
    [],
    'The air conditioning only blows warm air',
    52,
  );
  at(0);
}
