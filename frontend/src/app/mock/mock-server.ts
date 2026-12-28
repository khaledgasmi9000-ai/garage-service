import {
  Appointment,
  BookedService,
  BookingType,
  CustomerDetail,
  DemoEmail,
  Invoice,
  InvoiceSummary,
  OrderDetail,
  OrderStatus,
  OrderSummary,
  Page,
  Part,
  Quote,
  QuoteLine,
  Role,
  ServiceOffering,
  Settings,
  StaffMember,
  StatusChange,
  StockMovement,
  Tracking,
  Vehicle,
} from '../core/models';
import { STAFF, seed, startingParts, startingServices, startingSettings } from './mock-seed';

/**
 * Simulated backend, used until the real services exist.
 * It applies the rules of docs/04-workflow-and-events.md and answers the endpoints of docs/05-api.md.
 */

export class Problem extends Error {
  constructor(
    readonly status: number,
    readonly detail: string,
    readonly code = 'ERROR',
  ) {
    super(detail);
  }
}

interface AppointmentRow extends Appointment {
  token: string;
}

interface CustomerRow {
  id: number;
  fullName: string;
  email: string;
  phone: string;
}

interface VehicleRow extends Vehicle {
  customerId: number;
}

interface OrderRow {
  id: number;
  number: string;
  appointmentId: number;
  customerId: number;
  vehicleId: number;
  mechanicId: string | null;
  status: OrderStatus;
  diagnosis: string;
  quote: Quote | null;
  reservation: {
    status: 'PENDING' | 'RESERVED' | 'CONSUMED' | 'RELEASED';
    lines: { partId: number; quantity: number }[];
  } | null;
  missingParts: string[];
  history: StatusChange[];
  invoiceId: number | null;
  updatedAt: string;
}

type PartRow = Omit<Part, 'available'>;

export interface MockState {
  nextId: number;
  settings: Settings;
  services: ServiceOffering[];
  parts: PartRow[];
  movements: (StockMovement & { partId: number })[];
  appointments: AppointmentRow[];
  customers: CustomerRow[];
  vehicles: VehicleRow[];
  orders: OrderRow[];
  invoices: Invoice[];
  emails: DemoEmail[];
  /** Stands in for RabbitMQ: reservation requests that Inventory has not handled yet. */
  queue: { orderId: number; dueAt: number }[];
}

interface Context {
  id: number;
  param: string;
  query: Record<string, string>;
  // The body is checked by each handler, as a real server would do.
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  body: any;
  user: StaffMember;
}

type Access = Role[] | 'PUBLIC';
type Route = [method: string, path: string, access: Access, handler: (c: Context) => unknown];

const ALL: Role[] = ['MECHANIC', 'MANAGER', 'ADMIN'];
const MANAGERS: Role[] = ['MANAGER', 'ADMIN'];
const CANCELLABLE: OrderStatus[] = [
  'RECEIVED',
  'DIAGNOSED',
  'AWAITING_APPROVAL',
  'APPROVED',
  'WAITING_PARTS',
  'READY_FOR_REPAIR',
];
const CLOSED: OrderStatus[] = ['DELIVERED', 'REFUSED', 'CANCELLED'];
const STORAGE_KEY = 'garage-demo-v2';
const RESERVATION_DELAY_MS = 2500;
const TRACKING_DAYS = 30;

export const round3 = (value: number) => Math.round((value + Number.EPSILON) * 1000) / 1000;

export function quoteFromLines(
  lines: Omit<QuoteLine, 'lineTotal'>[],
  taxRate: number,
  revision: number,
): Quote {
  const priced = lines.map((l) => ({ ...l, lineTotal: round3(l.quantity * l.unitPrice) }));
  const subtotal = round3(priced.reduce((sum, l) => sum + l.lineTotal, 0));
  const taxAmount = round3((subtotal * taxRate) / 100);
  return {
    revision,
    lines: priced,
    subtotal,
    taxRate,
    taxAmount,
    total: round3(subtotal + taxAmount),
    sentAt: null,
    decidedAt: null,
  };
}

/**
 * Displayed prices include tax, so the amount before tax is calculated backwards from the total.
 * The last line takes the rounding difference: the lines always add up to the subtotal.
 */
export function fixedPriceQuote(services: BookedService[], taxRate: number, at: string): Quote {
  const total = round3(services.reduce((sum, s) => sum + s.price, 0));
  const subtotal = round3(total / (1 + taxRate / 100));
  let left = subtotal;
  const lines = services.map((s, i): QuoteLine => {
    const amount = i === services.length - 1 ? left : round3(s.price / (1 + taxRate / 100));
    left = round3(left - amount);
    return {
      type: 'SERVICE',
      partId: null,
      description: s.name,
      quantity: 1,
      unitPrice: amount,
      lineTotal: amount,
    };
  });
  return {
    revision: 1,
    lines,
    subtotal,
    taxRate,
    taxAmount: round3(total - subtotal),
    total,
    sentAt: at,
    decidedAt: at,
  };
}

const newToken = () => (crypto.randomUUID() + crypto.randomUUID()).replaceAll('-', '');

/** Ignores spaces and the TU / تونس part, so "142 3856" finds "142 TU 3856". */
const searchable = (text: string) => text.toLowerCase().replace(/tu|تونس|[\s-]/g, '');

const titleOf = (a: Appointment) => a.services.map((s) => s.name).join(', ') || a.problem;

export class MockServer {
  private state: MockState;
  private readonly routes: { method: string; regex: RegExp; access: Access; run: Route[3] }[];
  /** Moved into the past while the demo data is created. */
  clock: () => number = () => Date.now();

  constructor(private readonly storage: Storage | null) {
    this.routes = this.defineRoutes().map(([method, path, access, run]) => ({
      method,
      regex: new RegExp(`^${path.replace(/:\w+/g, '([^/]+)')}$`),
      access,
      run,
    }));
    this.state = this.read() ?? this.fresh();
    this.save();
  }

  handle(
    method: string,
    path: string,
    body: unknown = null,
    userId: string | null = null,
    query: Record<string, string> = {},
  ): unknown {
    this.deliverEvents();
    const route = this.routes.find((r) => r.method === method && r.regex.test(path));
    if (!route) throw new Problem(404, 'This address does not exist.', 'NOT_FOUND');

    const user = STAFF.find((s) => s.id === userId);
    if (route.access !== 'PUBLIC') {
      if (!user) throw new Problem(401, 'Please sign in again.', 'UNAUTHENTICATED');
      if (!route.access.includes(user.role)) throw this.forbidden();
    }
    const param = route.regex.exec(path)?.[1] ?? '';
    const result = route.run({
      id: Number(param),
      param,
      query,
      body: body ?? {},
      user: user as StaffMember,
    });
    this.save();
    return result === undefined ? null : structuredClone(result);
  }

  // ---------------------------------------------------------------- routes

  private defineRoutes(): Route[] {
    return [
      ['GET', '/api/public/shop', 'PUBLIC', () => this.shop()],
      [
        'GET',
        '/api/public/services',
        'PUBLIC',
        () =>
          this.state.services
            .filter((s) => s.active)
            .map(({ id, name, description, price }) => ({ id, name, description, price })),
      ],
      ['POST', '/api/public/appointments', 'PUBLIC', (c) => this.book(c.body)],
      ['GET', '/api/public/tracking/:token', 'PUBLIC', (c) => this.track(c.param)],
      [
        'POST',
        '/api/public/tracking/:token/quote/approve',
        'PUBLIC',
        (c) => this.decide(c.param, c.body.revision, true),
      ],
      [
        'POST',
        '/api/public/tracking/:token/quote/refuse',
        'PUBLIC',
        (c) => this.decide(c.param, c.body.revision, false, c.body.reason),
      ],

      ['GET', '/api/workshop/me', ALL, (c) => c.user],
      [
        'GET',
        '/api/workshop/staff',
        MANAGERS,
        (c) => STAFF.filter((s) => !c.query['role'] || s.role === c.query['role']),
      ],

      ['GET', '/api/workshop/appointments', MANAGERS, (c) => this.listAppointments(c)],
      ['POST', '/api/workshop/appointments', MANAGERS, (c) => this.walkIn(c.body)],
      ['POST', '/api/workshop/appointments/:id/confirm', MANAGERS, (c) => this.confirm(c)],
      ['POST', '/api/workshop/appointments/:id/reject', MANAGERS, (c) => this.reject(c)],
      ['POST', '/api/workshop/appointments/:id/cancel', MANAGERS, (c) => this.cancelVisit(c)],
      ['POST', '/api/workshop/appointments/:id/check-in', MANAGERS, (c) => this.checkIn(c)],

      ['GET', '/api/workshop/services', MANAGERS, (c) => page(this.state.services, c)],
      ['POST', '/api/workshop/services', MANAGERS, (c) => this.saveService(null, c.body)],
      ['PUT', '/api/workshop/services/:id', MANAGERS, (c) => this.saveService(c.id, c.body)],

      ['GET', '/api/workshop/customers', MANAGERS, (c) => this.listCustomers(c)],
      ['GET', '/api/workshop/customers/:id', MANAGERS, (c) => this.customer(c.id)],
      ['PUT', '/api/workshop/customers/:id', MANAGERS, (c) => this.changeCustomer(c)],

      ['GET', '/api/workshop/repair-orders', ALL, (c) => this.listOrders(c)],
      ['GET', '/api/workshop/repair-orders/:id', ALL, (c) => this.detail(this.order(c))],
      ['PUT', '/api/workshop/repair-orders/:id/mechanic', MANAGERS, (c) => this.assign(c)],
      ['POST', '/api/workshop/repair-orders/:id/diagnosis', ['MECHANIC'], (c) => this.diagnose(c)],
      ['PUT', '/api/workshop/repair-orders/:id/quote', ALL, (c) => this.changeQuote(c)],
      ['POST', '/api/workshop/repair-orders/:id/quote/send', ALL, (c) => this.sendQuote(c)],
      ['POST', '/api/workshop/repair-orders/:id/quote/revise', ALL, (c) => this.reviseQuote(c)],
      ['POST', '/api/workshop/repair-orders/:id/start', ['MECHANIC'], (c) => this.start(c)],
      ['POST', '/api/workshop/repair-orders/:id/complete', ['MECHANIC'], (c) => this.complete(c)],
      ['POST', '/api/workshop/repair-orders/:id/deliver', MANAGERS, (c) => this.deliver(c)],
      ['POST', '/api/workshop/repair-orders/:id/cancel', MANAGERS, (c) => this.cancelOrder(c)],

      ['GET', '/api/workshop/invoices', MANAGERS, (c) => this.listInvoices(c)],
      ['GET', '/api/workshop/invoices/:id', ALL, (c) => this.invoice(c)],
      ['GET', '/api/workshop/settings', ALL, () => this.state.settings],
      ['PUT', '/api/workshop/settings', ['ADMIN'], (c) => this.saveSettings(c.body)],

      ['GET', '/api/inventory/parts', ALL, (c) => this.listParts(c)],
      ['GET', '/api/inventory/parts/:id', ALL, (c) => toPart(this.part(c.id))],
      ['POST', '/api/inventory/parts', MANAGERS, (c) => this.savePart(null, c.body)],
      ['PUT', '/api/inventory/parts/:id', MANAGERS, (c) => this.savePart(c.id, c.body)],
      ['POST', '/api/inventory/parts/:id/receipts', MANAGERS, (c) => this.receive(c)],
      ['POST', '/api/inventory/parts/:id/adjustments', MANAGERS, (c) => this.adjust(c)],
      [
        'GET',
        '/api/inventory/parts/:id/movements',
        MANAGERS,
        (c) => page(this.state.movements.filter((m) => m.partId === c.id).reverse(), c),
      ],

      ['GET', '/api/demo/emails', 'PUBLIC', () => [...this.state.emails].reverse()],
      ['POST', '/api/demo/reset', 'PUBLIC', () => void (this.state = this.fresh())],
    ];
  }

  // ---------------------------------------------------------------- public area

  private shop() {
    const { shopName, address, phone, currency } = this.state.settings;
    return { name: shopName, address, phone, currency };
  }

  private book(body: Context['body']) {
    if (body.website) return undefined; // A bot filled in the hidden field: pretend it worked.
    if (!(new Date(body.preferredAt).getTime() > this.clock())) {
      throw new Problem(400, 'Choose a date in the future.', 'INVALID_FIELDS');
    }
    const appointment = this.createAppointment(body, 'ONLINE');
    const { total } = appointment;
    this.email(
      appointment.contactEmail,
      total === null ? 'We received your request' : `Your quote: ${titleOf(appointment)}`,
      total === null
        ? `We will confirm the time of your diagnosis visit for ${appointment.plateNumber}.`
        : `${titleOf(appointment)} for ${appointment.plateNumber}: ${this.money(total)}, tax included. We will confirm the time of your visit.`,
      `/track/${appointment.token}`,
    );
    return undefined;
  }

  private createAppointment(body: Context['body'], source: Appointment['source']): AppointmentRow {
    const type = body.type as BookingType;
    const required = [
      'contactName',
      'contactEmail',
      'contactPhone',
      'plateNumber',
      'make',
      'model',
    ];
    if (type === 'DIAGNOSIS') required.push('problem');
    if (required.some((f) => !String(body[f] ?? '').trim())) {
      throw new Problem(400, 'Fill in all the required fields.', 'INVALID_FIELDS');
    }
    if (!/^\S+@\S+\.\S+$/.test(body.contactEmail)) {
      throw new Problem(400, 'The email address is not valid.', 'INVALID_FIELDS');
    }
    const wanted = type === 'FIXED_PRICE' ? [...new Set((body.serviceIds ?? []) as number[])] : [];
    const services = wanted.map((id) => {
      const service = this.state.services.find((s) => s.id === id && s.active);
      if (!service) throw new Problem(400, 'This service is not available.', 'INVALID_FIELDS');
      return { serviceId: service.id, name: service.name, price: service.price };
    });
    if (type === 'FIXED_PRICE' && !services.length) {
      throw new Problem(400, 'Choose at least one service.', 'INVALID_FIELDS');
    }

    const walkIn = source === 'WALK_IN';
    const row: AppointmentRow = {
      id: this.newId(),
      token: newToken(),
      type,
      source,
      status: walkIn ? 'CONFIRMED' : 'REQUESTED',
      services,
      total: services.length ? round3(services.reduce((sum, s) => sum + s.price, 0)) : null,
      problem: String(body.problem ?? '').trim(),
      contactName: body.contactName.trim(),
      contactEmail: body.contactEmail.trim(),
      contactPhone: body.contactPhone.trim(),
      plateNumber: body.plateNumber.trim().toUpperCase(),
      make: body.make.trim(),
      model: body.model.trim(),
      preferredAt: walkIn ? this.now() : body.preferredAt,
      scheduledAt: walkIn ? this.now() : null,
      createdAt: this.now(),
      repairOrderId: null,
    };
    this.state.appointments.push(row);
    return row;
  }

  private byToken(token: string): AppointmentRow {
    const row = this.state.appointments.find((a) => a.token === token);
    const order = this.state.orders.find((o) => o.appointmentId === row?.id);
    const closed = order && CLOSED.includes(order.status);
    const age = this.clock() - new Date(order?.updatedAt ?? 0).getTime();
    if (!row || (closed && age > TRACKING_DAYS * 86_400_000)) {
      throw new Problem(404, 'This link is not valid or has expired.', 'NOT_FOUND');
    }
    return row;
  }

  private track(token: string): Tracking {
    const a = this.byToken(token);
    const order = this.state.orders.find((o) => o.appointmentId === a.id);
    // A quote that is still being written is not shown to the client.
    const quote = order
      ? order.quote?.sentAt
        ? order.quote
        : null
      : a.services.length
        ? fixedPriceQuote(a.services, this.state.settings.taxRate, a.createdAt)
        : null;
    return {
      type: a.type,
      title: titleOf(a),
      plateNumber: a.plateNumber,
      vehicle: `${a.make} ${a.model}`,
      preferredAt: a.preferredAt,
      scheduledAt: a.scheduledAt,
      appointmentStatus: a.status,
      orderNumber: order?.number ?? null,
      orderStatus: order?.status ?? null,
      diagnosis: quote ? (order?.diagnosis ?? '') : '',
      quote,
      invoiceTotal: this.state.invoices.find((i) => i.id === order?.invoiceId)?.total ?? null,
    };
  }

  private decide(token: string, revision: number, approved: boolean, reason = ''): Tracking {
    const a = this.byToken(token);
    const order = this.state.orders.find((o) => o.appointmentId === a.id);
    if (!order?.quote || order.status !== 'AWAITING_APPROVAL') {
      throw new Problem(409, 'This quote has already been answered.', 'QUOTE_ALREADY_DECIDED');
    }
    if (order.quote.revision !== revision) {
      throw new Problem(409, 'The quote has changed. Check the new version.', 'QUOTE_CHANGED');
    }
    order.quote.decidedAt = this.now();
    if (approved) {
      this.emailShop(
        `Quote approved: ${order.number}`,
        `${a.contactName} approved the quote.`,
        order,
      );
      this.requestParts(
        order,
        order.quote.lines
          .filter((l) => l.partId !== null)
          .map((l) => ({ partId: l.partId as number, quantity: l.quantity })),
        a.contactName,
      );
    } else {
      this.move(order, 'REFUSED', a.contactName);
      const text = reason.trim() ? ` Reason: ${reason.trim()}` : '';
      this.emailShop(
        `Quote refused: ${order.number}`,
        `${a.contactName} refused the quote.${text}`,
        order,
      );
    }
    return this.track(token);
  }

  // ---------------------------------------------------------------- appointments

  /** Visits that need an action come first, soonest first. Then the others, latest first. */
  private listAppointments(c: Context): Page<Appointment> {
    const { from = '', to = '' } = c.query;
    const date = (a: Appointment) => a.scheduledAt ?? a.preferredAt;
    const rank = (a: Appointment) => ['REQUESTED', 'CONFIRMED'].indexOf(a.status) + 1 || 3;
    return page(
      this.state.appointments
        .map(toAppointment)
        .filter((a) => (!from || date(a) >= from) && (!to || date(a) <= to))
        .sort(
          (x, y) => rank(x) - rank(y) || date(x).localeCompare(date(y)) * (rank(x) === 3 ? -1 : 1),
        ),
      c,
    );
  }

  private walkIn(body: Context['body']): Appointment {
    return toAppointment(this.createAppointment(body, 'WALK_IN'));
  }

  private appointment(id: number, status: Appointment['status']): AppointmentRow {
    const row = find(this.state.appointments, id);
    if (row.status !== status) {
      throw new Problem(409, 'This appointment has already been handled.', 'INVALID_TRANSITION');
    }
    return row;
  }

  private confirm(c: Context): Appointment {
    const a = this.appointment(c.id, 'REQUESTED');
    if (!c.body.scheduledAt) throw new Problem(400, 'Choose a time.', 'INVALID_FIELDS');
    a.scheduledAt = c.body.scheduledAt as string;
    a.status = 'CONFIRMED';
    const time = new Date(a.scheduledAt).toLocaleString('en-GB', {
      dateStyle: 'full',
      timeStyle: 'short',
    });
    this.email(
      a.contactEmail,
      'Your visit is confirmed',
      `We expect ${a.plateNumber} on ${time}.`,
      `/track/${a.token}`,
    );
    return toAppointment(a);
  }

  private reject(c: Context): Appointment {
    const a = this.appointment(c.id, 'REQUESTED');
    a.status = 'REJECTED';
    const reason = String(c.body.reason ?? '').trim();
    this.email(
      a.contactEmail,
      'We cannot take your request',
      reason || 'Please call us to find another solution.',
      null,
    );
    return toAppointment(a);
  }

  private cancelVisit(c: Context): Appointment {
    const a = this.appointment(c.id, 'CONFIRMED');
    a.status = 'CANCELLED';
    return toAppointment(a);
  }

  private checkIn(c: Context): OrderDetail {
    const a = this.appointment(c.id, 'CONFIRMED');
    const mechanicId = c.body.mechanicId ? this.mechanic(c.body.mechanicId).id : null;
    let customer = c.body.customerId ? find(this.state.customers, Number(c.body.customerId)) : null;
    if (!customer) {
      customer = {
        id: this.newId(),
        fullName: a.contactName,
        email: a.contactEmail,
        phone: a.contactPhone,
      };
      this.state.customers.push(customer);
    }
    let vehicle = this.state.vehicles.find((v) => v.plateNumber === a.plateNumber);
    if (!vehicle) {
      vehicle = {
        id: this.newId(),
        customerId: customer.id,
        plateNumber: a.plateNumber,
        make: a.make,
        model: a.model,
        mileage: null,
      };
      this.state.vehicles.push(vehicle);
    }
    vehicle.customerId = customer.id;
    if (c.body.mileage) vehicle.mileage = Number(c.body.mileage);

    const id = this.newId();
    const sequence = this.state.orders.length + 1;
    const order: OrderRow = {
      id,
      number: `RO-${new Date(this.clock()).getFullYear()}-${String(sequence).padStart(4, '0')}`,
      appointmentId: a.id,
      customerId: customer.id,
      vehicleId: vehicle.id,
      mechanicId,
      status: 'RECEIVED',
      diagnosis: '',
      quote: null,
      reservation: null,
      missingParts: [],
      history: [],
      invoiceId: null,
      updatedAt: this.now(),
    };
    this.state.orders.push(order);
    a.status = 'CHECKED_IN';
    a.repairOrderId = id;

    if (a.services.length) {
      order.quote = fixedPriceQuote(a.services, this.state.settings.taxRate, a.createdAt);
      const parts = a.services.flatMap(
        (booked) => this.state.services.find((s) => s.id === booked.serviceId)?.parts ?? [],
      );
      this.requestParts(order, parts, c.user.fullName);
    } else {
      this.move(order, 'RECEIVED', c.user.fullName);
    }
    return this.detail(order);
  }

  // ---------------------------------------------------------------- repair orders

  /** A mechanic can only reach the orders assigned to them. */
  private order(c: Context): OrderRow {
    const row = find(this.state.orders, c.id);
    if (c.user.role === 'MECHANIC' && row.mechanicId !== c.user.id) throw this.forbidden();
    return row;
  }

  private listOrders(c: Context): Page<OrderSummary> {
    const search = searchable(c.query['search'] ?? '');
    const statuses = c.query['status']?.split(',');
    return page(
      this.state.orders
        .filter((o) => c.user.role !== 'MECHANIC' || o.mechanicId === c.user.id)
        .map((o) => this.summary(o))
        .filter((o) => !statuses || statuses.includes(o.status))
        .filter((o) => [o.number, o.plateNumber].some((t) => searchable(t).includes(search)))
        .sort((x, y) => y.updatedAt.localeCompare(x.updatedAt)),
      c,
    );
  }

  private assign(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, [...CANCELLABLE, 'IN_PROGRESS']);
    order.mechanicId = this.mechanic(c.body.mechanicId).id;
    order.updatedAt = this.now();
    return this.detail(order);
  }

  private diagnose(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, ['RECEIVED', 'DIAGNOSED']);
    this.writeQuote(order, c.body);
    if (order.status === 'RECEIVED') this.move(order, 'DIAGNOSED', c.user.fullName);
    return this.detail(order);
  }

  private changeQuote(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, ['DIAGNOSED']);
    this.writeQuote(order, c.body);
    return this.detail(order);
  }

  private writeQuote(order: OrderRow, body: Context['body']): void {
    const diagnosis = String(body.diagnosis ?? '').trim();
    if (!diagnosis) throw new Problem(400, 'Describe the diagnosis.', 'INVALID_FIELDS');
    const lines = ((body.lines ?? []) as QuoteLine[]).map((l) => {
      const quantity = Number(l.quantity);
      // The price of a part always comes from Inventory, never from the browser.
      const part = l.type === 'PART' ? this.part(Number(l.partId)) : null;
      const unitPrice = part ? part.unitPrice : Number(l.unitPrice);
      const description = part ? part.name : String(l.description ?? '').trim();
      const wholeParts = !part || Number.isInteger(quantity);
      if (!(quantity > 0) || !(unitPrice >= 0) || !description || !wholeParts) {
        throw new Problem(
          400,
          'Check the description, quantity and price of each line.',
          'INVALID_FIELDS',
        );
      }
      return { type: l.type, partId: part?.id ?? null, description, quantity, unitPrice };
    });
    order.diagnosis = diagnosis;
    order.quote = quoteFromLines(lines, this.state.settings.taxRate, order.quote?.revision ?? 1);
    order.updatedAt = this.now();
  }

  private sendQuote(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, ['DIAGNOSED']);
    if (!order.quote?.lines.length) {
      throw new Problem(400, 'Add at least one line to the quote.', 'EMPTY_QUOTE');
    }
    order.quote.sentAt = this.now();
    this.move(order, 'AWAITING_APPROVAL', c.user.fullName);
    this.emailClient(
      order,
      'Your quote is ready',
      `Total: ${this.money(order.quote.total)}, tax included. The repair starts after your approval.`,
    );
    return this.detail(order);
  }

  private reviseQuote(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, ['AWAITING_APPROVAL']);
    if (order.quote) {
      order.quote.revision++;
      order.quote.sentAt = null;
    }
    this.move(order, 'DIAGNOSED', c.user.fullName);
    return this.detail(order);
  }

  private start(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, ['READY_FOR_REPAIR']);
    this.move(order, 'IN_PROGRESS', c.user.fullName);
    return this.detail(order);
  }

  private complete(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, ['IN_PROGRESS']);
    const { quote } = order;
    if (!quote) throw new Problem(409, 'This order has no quote.', 'INVALID_TRANSITION');
    const customer = find(this.state.customers, order.customerId);
    const sequence = this.state.invoices.length + 1;
    const invoice: Invoice = {
      id: this.newId(),
      number: `INV-${new Date(this.clock()).getFullYear()}-${String(sequence).padStart(4, '0')}`,
      repairOrderId: order.id,
      orderNumber: order.number,
      customerName: customer.fullName,
      customerEmail: customer.email,
      customerPhone: customer.phone,
      ...this.vehicleLabels(order),
      lines: structuredClone(quote.lines),
      subtotal: quote.subtotal,
      taxRate: quote.taxRate,
      taxAmount: quote.taxAmount,
      total: quote.total,
      issuedAt: this.now(),
    };
    this.state.invoices.push(invoice);
    order.invoiceId = invoice.id;
    this.move(order, 'COMPLETED', c.user.fullName);

    if (order.reservation?.status === 'RESERVED') {
      for (const line of order.reservation.lines) {
        const part = this.part(line.partId);
        part.onHand -= line.quantity;
        part.reserved -= line.quantity;
        this.movement(part.id, 'CONSUMPTION', -line.quantity, order.number, 'System');
      }
      order.reservation.status = 'CONSUMED';
    }
    this.emailClient(
      order,
      'Your car is ready',
      `You can collect ${invoice.plateNumber}. Invoice ${invoice.number}: ${this.money(invoice.total)}.`,
    );
    return this.detail(order);
  }

  private deliver(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, ['COMPLETED']);
    this.move(order, 'DELIVERED', c.user.fullName);
    return this.detail(order);
  }

  private cancelOrder(c: Context): OrderDetail {
    const order = this.order(c);
    this.expect(order, CANCELLABLE);
    if (order.reservation?.status === 'RESERVED') {
      for (const line of order.reservation.lines) this.part(line.partId).reserved -= line.quantity;
    }
    if (order.reservation) order.reservation.status = 'RELEASED';
    order.missingParts = [];
    this.move(order, 'CANCELLED', c.user.fullName);
    this.emailClient(order, 'Your repair was cancelled', 'Call us if you have any questions.');
    this.retryReservations();
    return this.detail(order);
  }

  // ---------------------------------------------------------------- reservations

  /** Workshop side: publishes parts.requested, or skips the step when no part is needed. */
  private requestParts(
    order: OrderRow,
    needed: { partId: number; quantity: number }[],
    by: string,
  ): void {
    if (!needed.length) return this.move(order, 'READY_FOR_REPAIR', by);
    const totals = new Map<number, number>();
    for (const l of needed) totals.set(l.partId, (totals.get(l.partId) ?? 0) + l.quantity);
    order.reservation = {
      status: 'PENDING',
      lines: [...totals].map(([partId, quantity]) => ({ partId, quantity })),
    };
    this.move(order, 'APPROVED', by);
    this.state.queue.push({ orderId: order.id, dueAt: this.clock() + RESERVATION_DELAY_MS });
  }

  /** Plays the role of RabbitMQ: handles the messages whose delay has passed. */
  private deliverEvents(): void {
    const due = this.state.queue.filter((e) => e.dueAt <= this.clock());
    if (!due.length) return;
    this.state.queue = this.state.queue.filter((e) => !due.includes(e));
    for (const event of due) this.reserve(find(this.state.orders, event.orderId));
    this.save();
  }

  /** Inventory side: reserves every part, or none. */
  private reserve(order: OrderRow): void {
    const reservation = order.reservation;
    if (reservation?.status !== 'PENDING') return;
    const missing = reservation.lines.filter((l) => {
      const part = this.part(l.partId);
      return part.onHand - part.reserved < l.quantity;
    });
    if (missing.length) {
      order.missingParts = missing.map((l) => {
        const part = this.part(l.partId);
        const short = l.quantity - (part.onHand - part.reserved);
        return `${short} × ${part.name}`;
      });
      if (order.status === 'APPROVED') {
        this.move(order, 'WAITING_PARTS', 'System');
        this.emailShop(`Parts missing: ${order.number}`, order.missingParts.join(', '), order);
      }
      return;
    }
    for (const l of reservation.lines) this.part(l.partId).reserved += l.quantity;
    reservation.status = 'RESERVED';
    order.missingParts = [];
    this.move(order, 'READY_FOR_REPAIR', 'System');
  }

  /** Oldest order first. */
  private retryReservations(): void {
    for (const order of this.state.orders) {
      if (order.status === 'WAITING_PARTS') this.reserve(order);
    }
  }

  // ---------------------------------------------------------------- inventory

  private part(id: number): PartRow {
    return find(this.state.parts, id);
  }

  private listParts(c: Context): Page<Part> {
    const text = (c.query['search'] ?? '').trim().toLowerCase();
    return page(
      this.state.parts
        .filter((p) => `${p.reference} ${p.name}`.toLowerCase().includes(text))
        .map(toPart)
        .sort((x, y) => x.name.localeCompare(y.name)),
      c,
    );
  }

  private savePart(id: number | null, body: Context['body']): Part {
    const reference = String(body.reference ?? '')
      .trim()
      .toUpperCase();
    const name = String(body.name ?? '').trim();
    const unitPrice = Number(body.unitPrice);
    const lowStockThreshold = Number(body.lowStockThreshold ?? 0);
    if (!reference || !name || !(unitPrice >= 0) || !(lowStockThreshold >= 0)) {
      throw new Problem(400, 'Check the reference, name and price.', 'INVALID_FIELDS');
    }
    if (this.state.parts.some((p) => p.reference === reference && p.id !== id)) {
      throw new Problem(409, 'This reference already exists.', 'DUPLICATE_REFERENCE');
    }
    const row = id === null ? { id: this.newId(), onHand: 0, reserved: 0 } : this.part(id);
    const saved: PartRow = Object.assign(row, {
      reference,
      name,
      unitPrice,
      lowStockThreshold,
      active: body.active !== false,
    });
    if (id === null) this.state.parts.push(saved);
    return toPart(saved);
  }

  private receive(c: Context): Part {
    const part = this.part(c.id);
    const quantity = Number(c.body.quantity);
    if (!Number.isInteger(quantity) || quantity <= 0) {
      throw new Problem(400, 'Enter a whole number above zero.', 'INVALID_FIELDS');
    }
    part.onHand += quantity;
    this.movement(part.id, 'RECEIPT', quantity, c.body.reason || 'Delivery', c.user.fullName);
    this.retryReservations();
    return toPart(part);
  }

  private adjust(c: Context): Part {
    const part = this.part(c.id);
    const quantity = Number(c.body.quantity);
    const reason = String(c.body.reason ?? '').trim();
    if (!Number.isInteger(quantity) || quantity === 0 || !reason) {
      throw new Problem(400, 'Enter a quantity and a reason.', 'INVALID_FIELDS');
    }
    if (part.onHand + quantity < part.reserved) {
      throw new Problem(409, 'The stock cannot go below the reserved quantity.', 'STOCK_TOO_LOW');
    }
    part.onHand += quantity;
    this.movement(part.id, 'ADJUSTMENT', quantity, reason, c.user.fullName);
    this.retryReservations();
    return toPart(part);
  }

  private movement(
    partId: number,
    type: StockMovement['type'],
    quantity: number,
    reason: string,
    createdBy: string,
  ): void {
    this.state.movements.push({
      id: this.newId(),
      partId,
      type,
      quantity,
      reason,
      createdBy,
      createdAt: this.now(),
    });
  }

  // ---------------------------------------------------------------- services, customers, invoices

  private saveService(id: number | null, body: Context['body']): ServiceOffering {
    const name = String(body.name ?? '').trim();
    const price = Number(body.price);
    if (!name || !(price > 0)) {
      throw new Problem(400, 'Enter a name and a price above zero.', 'INVALID_FIELDS');
    }
    const parts = ((body.parts ?? []) as ServiceOffering['parts']).map((p) => {
      if (!Number.isInteger(Number(p.quantity)) || Number(p.quantity) <= 0) {
        throw new Problem(400, 'Check the quantity of each part.', 'INVALID_FIELDS');
      }
      const part = this.part(Number(p.partId));
      return { partId: part.id, partName: part.name, quantity: Number(p.quantity) };
    });
    const values = {
      name,
      price: round3(price),
      description: String(body.description ?? '').trim(),
      active: body.active !== false,
      parts,
    };
    if (id !== null) return Object.assign(find(this.state.services, id), values);
    const created = { id: this.newId(), ...values };
    this.state.services.push(created);
    return created;
  }

  private listCustomers(context: Context) {
    const text = (context.query['search'] ?? '').trim().toLowerCase();
    return page(
      this.state.customers
        .map((c) => ({ customer: c, vehicles: this.vehiclesOf(c.id) }))
        .filter(({ customer: c, vehicles }) =>
          [c.fullName, c.email, c.phone, ...vehicles.map((v) => v.plateNumber)]
            .join(' ')
            .toLowerCase()
            .includes(text),
        )
        .map(({ customer, vehicles }) => ({ ...customer, vehicleCount: vehicles.length }))
        .sort((x, y) => x.fullName.localeCompare(y.fullName)),
      context,
    );
  }

  private customer(id: number): CustomerDetail {
    const customer = find(this.state.customers, id);
    const vehicles = this.vehiclesOf(id);
    return {
      ...customer,
      vehicleCount: vehicles.length,
      vehicles: vehicles.map(({ customerId: _, ...v }) => v),
      orders: this.state.orders
        .filter((o) => o.customerId === id)
        .map((o) => this.summary(o))
        .reverse(),
    };
  }

  /**
   * A wrong email may have reached a stranger. When it changes, each visit in progress gets
   * a new private link, sent to the new address, and the old link stops working.
   * Invoices already issued keep the details they were printed with.
   */
  private changeCustomer(c: Context): CustomerDetail {
    const customer = find(this.state.customers, c.id);
    const [fullName, email, phone] = ['fullName', 'email', 'phone'].map((key) =>
      String(c.body[key] ?? '').trim(),
    );
    if (!fullName || !/^\S+@\S+\.\S+$/.test(email) || !/^\+?[\d\s().-]{8,20}$/.test(phone)) {
      throw new Problem(400, 'Check the name, phone and email.', 'INVALID_FIELDS');
    }
    const emailChanged = email.toLowerCase() !== customer.email.toLowerCase();
    Object.assign(customer, { fullName, email, phone });
    if (emailChanged) {
      const open = this.state.orders.filter(
        (o) => o.customerId === c.id && !CLOSED.includes(o.status),
      );
      for (const order of open) {
        const visit = find(this.state.appointments, order.appointmentId);
        visit.contactEmail = email;
        visit.token = newToken();
        this.emailClient(
          order,
          'Your new private link',
          `Follow the repair of ${visit.plateNumber} here. The previous link no longer works.`,
        );
      }
    }
    return this.customer(c.id);
  }

  private vehiclesOf(customerId: number): VehicleRow[] {
    return this.state.vehicles.filter((v) => v.customerId === customerId);
  }

  private listInvoices(c: Context): Page<InvoiceSummary> {
    const { from = '', to = '' } = c.query;
    const search = searchable(c.query['search'] ?? '');
    return page(
      this.state.invoices
        .filter((i) => (!from || i.issuedAt >= from) && (!to || i.issuedAt <= to))
        .filter((i) =>
          [i.number, i.customerName, i.plateNumber].some((t) => searchable(t).includes(search)),
        )
        .reverse(),
      c,
    );
  }

  private invoice(c: Context): Invoice {
    const invoice = find(this.state.invoices, c.id);
    this.order({ ...c, id: invoice.repairOrderId });
    return invoice;
  }

  private saveSettings(body: Settings): Settings {
    const { shopName, address, phone, currency } = body;
    const taxRate = Number(body.taxRate);
    const laborRate = Number(body.laborRate);
    if (!shopName?.trim() || !/^[A-Z]{3}$/.test(currency) || !(taxRate >= 0) || !(laborRate >= 0)) {
      throw new Problem(400, 'Check the shop name, currency and rates.', 'INVALID_FIELDS');
    }
    return (this.state.settings = { shopName, address, phone, currency, taxRate, laborRate });
  }

  // ---------------------------------------------------------------- helpers

  private move(order: OrderRow, status: OrderStatus, changedBy: string): void {
    order.status = status;
    order.updatedAt = this.now();
    order.history.push({ status, changedBy, changedAt: order.updatedAt });
  }

  private expect(order: OrderRow, allowed: OrderStatus[]): void {
    if (!allowed.includes(order.status)) {
      throw new Problem(
        409,
        'This is not possible at the current stage of the repair.',
        'ORDER_INVALID_TRANSITION',
      );
    }
  }

  private mechanic(id: string): StaffMember {
    const found = STAFF.find((s) => s.id === id && s.role === 'MECHANIC');
    if (!found) throw new Problem(400, 'Choose a mechanic.', 'INVALID_FIELDS');
    return found;
  }

  private vehicleLabels(order: OrderRow) {
    const v = find(this.state.vehicles, order.vehicleId);
    return { plateNumber: v.plateNumber, vehicle: `${v.make} ${v.model}` };
  }

  private summary(order: OrderRow): OrderSummary {
    const a = find(this.state.appointments, order.appointmentId);
    return {
      id: order.id,
      number: order.number,
      type: a.type,
      status: order.status,
      title: titleOf(a),
      customerName: find(this.state.customers, order.customerId).fullName,
      ...this.vehicleLabels(order),
      mechanicId: order.mechanicId,
      mechanicName: STAFF.find((s) => s.id === order.mechanicId)?.fullName ?? null,
      updatedAt: order.updatedAt,
    };
  }

  private detail(order: OrderRow): OrderDetail {
    const customer = find(this.state.customers, order.customerId);
    return {
      ...this.summary(order),
      customerPhone: customer.phone,
      customerEmail: customer.email,
      mileage: find(this.state.vehicles, order.vehicleId).mileage,
      diagnosis: order.diagnosis,
      quote: order.quote,
      missingParts: order.missingParts,
      history: order.history,
      invoiceId: order.invoiceId,
    };
  }

  private forbidden(): Problem {
    return new Problem(403, 'You do not have access to this.', 'FORBIDDEN');
  }

  private money(amount: number): string {
    return `${amount.toFixed(3)} ${this.state.settings.currency}`;
  }

  private email(to: string, subject: string, body: string, link: string | null): void {
    this.state.emails.push({ id: this.newId(), to, subject, body, link, sentAt: this.now() });
  }

  private emailClient(order: OrderRow, subject: string, body: string): void {
    const a = find(this.state.appointments, order.appointmentId);
    this.email(a.contactEmail, subject, body, `/track/${a.token}`);
  }

  private emailShop(subject: string, body: string, order: OrderRow): void {
    this.email('workshop@garage.example', subject, body, `/staff/orders/${order.id}`);
  }

  private newId(): number {
    return this.state.nextId++;
  }

  private now(): string {
    return new Date(this.clock()).toISOString();
  }

  // ---------------------------------------------------------------- storage

  private fresh(): MockState {
    this.state = {
      nextId: 1000,
      settings: startingSettings(),
      services: startingServices(),
      parts: startingParts(),
      movements: [],
      appointments: [],
      customers: [],
      vehicles: [],
      orders: [],
      invoices: [],
      emails: [],
      queue: [],
    };
    seed(this);
    this.clock = () => Date.now();
    this.deliverEvents();
    return this.state;
  }

  private read(): MockState | null {
    try {
      return JSON.parse(this.storage?.getItem(STORAGE_KEY) ?? 'null') as MockState | null;
    } catch {
      return null;
    }
  }

  private save(): void {
    this.storage?.setItem(STORAGE_KEY, JSON.stringify(this.state));
  }
}

/** Pages start at 0, as in Spring Data. Without a size, everything is returned. */
function page<T>(rows: T[], { query }: Pick<Context, 'query'>): Page<T> {
  const size = Number(query['size']) || rows.length;
  const start = (Number(query['page']) || 0) * size;
  return { content: rows.slice(start, start + size), totalElements: rows.length };
}

function find<T extends { id: number }>(rows: T[], id: number): T {
  const row = rows.find((r) => r.id === id);
  if (!row) throw new Problem(404, 'This item does not exist.', 'NOT_FOUND');
  return row;
}

function toPart(row: PartRow): Part {
  return { ...row, available: row.onHand - row.reserved };
}

function toAppointment({ token: _t, ...appointment }: AppointmentRow): Appointment {
  return appointment;
}
