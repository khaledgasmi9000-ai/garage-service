import {
  Appointment,
  Customer,
  DemoEmail,
  InvoiceSummary,
  OrderDetail,
  OrderSummary,
  Page,
  Part,
} from '../core/models';
import { MockServer, Problem, fixedPriceQuote, quoteFromLines } from './mock-server';

/** These rules must also hold in the Java services. */
describe('Workshop rules', () => {
  let server: MockServer;
  let time: number;

  const as =
    (user: string | null) =>
    <T>(method: string, path: string, body: unknown = {}) => {
      time += 5000; // Leaves time for the stock to answer.
      return server.handle(method, path, body, user) as T;
    };
  const client = as(null);
  const manager = as('leila');
  const sami = as('sami');
  const nour = as('nour');

  const status = (id: number) =>
    manager<OrderDetail>('GET', `/api/workshop/repair-orders/${id}`).status;
  const problem = (run: () => unknown): number => {
    try {
      run();
    } catch (e) {
      if (e instanceof Problem) return e.status;
      throw e;
    }
    return 200;
  };
  const partNamed = (text: string) =>
    manager<Page<Part>>('GET', '/api/inventory/parts').content.find((p) => p.name.includes(text))!;

  function checkedIn(services: number[], mechanicId: string | null = 'sami') {
    client('POST', '/api/public/appointments', {
      type: services.length ? 'FIXED_PRICE' : 'DIAGNOSIS',
      serviceIds: services,
      problem: 'Strange noise',
      contactName: 'Test Client',
      contactEmail: 'test@mail.example',
      contactPhone: '+216 20 555 199',
      plateNumber: '1 TU 1',
      make: 'Seat',
      model: 'Ibiza',
      preferredAt: new Date(time + 86_400_000).toISOString(),
    });
    const token = client<DemoEmail[]>('GET', '/api/demo/emails')[0].link!.split('/').pop();
    const visit = manager<Page<Appointment>>('GET', '/api/workshop/appointments')
      .content.filter((a) => a.plateNumber === '1 TU 1')
      .sort((a, b) => b.id - a.id)[0];
    const path = `/api/workshop/appointments/${visit.id}`;
    manager('POST', `${path}/confirm`, { scheduledAt: new Date(time).toISOString() });
    const order = manager<OrderDetail>('POST', `${path}/check-in`, { mechanicId });
    return { id: order.id, token, order };
  }

  function sentQuote(partId: number, quantity: number) {
    const repair = checkedIn([]);
    const path = `/api/workshop/repair-orders/${repair.id}`;
    sami('POST', `${path}/diagnosis`, {
      diagnosis: 'Worn part',
      lines: [
        { type: 'PART', partId, quantity, unitPrice: 0.001 },
        { type: 'LABOR', description: 'Work', quantity: 1, unitPrice: 35 },
      ],
    });
    const { quote } = sami<OrderDetail>('POST', `${path}/quote/send`);
    return { ...repair, path, quote: quote! };
  }

  beforeEach(() => {
    server = new MockServer(null);
    time = Date.now();
    server.clock = () => time;
  });

  it('calculates tax, forwards and backwards', () => {
    const line = { type: 'LABOR' as const, partId: null, description: 'Work' };
    const quote = quoteFromLines([{ ...line, quantity: 1.5, unitPrice: 35 }], 19, 1);
    expect([quote.subtotal, quote.taxAmount, quote.total]).toEqual([52.5, 9.975, 62.475]);

    const booked = (price: number) => ({ serviceId: 1, name: 'Service', price });
    const fixed = fixedPriceQuote([booked(145)], 19, '');
    expect([fixed.subtotal, fixed.taxAmount, fixed.total]).toEqual([121.849, 23.151, 145]);

    // Three rounded lines must still add up to the exact total.
    const several = fixedPriceQuote([booked(145), booked(135), booked(60.01)], 19, '');
    const lines = several.lines.reduce((sum, l) => sum + l.lineTotal, 0);
    expect(lines).toBeCloseTo(several.subtotal, 6);
    expect(several.subtotal + several.taxAmount).toBeCloseTo(340.01, 6);
  });

  it('takes a fixed-price service from booking to delivery and uses the stock', () => {
    const before = partNamed('Oil filter');
    const { id, order } = checkedIn([1]);
    expect(order.status).toBe('APPROVED');
    expect(status(id)).toBe('READY_FOR_REPAIR');
    expect(partNamed('Oil filter').reserved).toBe(before.reserved + 1);

    const path = `/api/workshop/repair-orders/${id}`;
    sami('POST', `${path}/start`);
    const done = sami<OrderDetail>('POST', `${path}/complete`);
    expect(done.status).toBe('COMPLETED');
    expect(done.invoiceId).not.toBeNull();
    expect(partNamed('Oil filter')).toMatchObject({
      onHand: before.onHand - 1,
      reserved: before.reserved,
    });
    manager('POST', `${path}/deliver`);
    expect(status(id)).toBe('DELIVERED');
  });

  it('books several services at once and reserves all their parts', () => {
    const oil = partNamed('Engine oil');
    const pads = partNamed('Front brake pads');
    // Oil change and yearly maintenance both use oil.
    const { id, order } = checkedIn([1, 2, 3]);
    expect(order.title).toBe('Oil change, Yearly maintenance, Front brake pads');
    expect(order.quote?.total).toBe(500);
    expect(status(id)).toBe('READY_FOR_REPAIR');
    expect(partNamed('Engine oil').reserved).toBe(oil.reserved + 2);
    expect(partNamed('Front brake pads').reserved).toBe(pads.reserved + 1);
  });

  it('searches repairs by order or plate number, and filters by status and date', () => {
    const orders = (query: Record<string, string>) =>
      (
        server.handle(
          'GET',
          '/api/workshop/repair-orders',
          null,
          'leila',
          query,
        ) as Page<OrderSummary>
      ).content;
    expect(orders({ search: '142 3856' }).map((o) => o.number)).toEqual([
      orders({})[orders({}).length - 1].number,
    ]);
    expect(orders({ search: orders({})[0].number.slice(-4) })).toHaveLength(1);
    expect(orders({ status: 'DELIVERED,COMPLETED' })).toHaveLength(2);

    const now = new Date(time).toISOString();
    const visits = server.handle('GET', '/api/workshop/appointments', null, 'leila', { from: now });
    const { content } = visits as Page<Appointment>;
    expect(content.length).toBeGreaterThan(0);
    expect(content.every((a) => (a.scheduledAt ?? a.preferredAt) >= now)).toBe(true);
  });

  it('skips the reservation when a service needs no part', () => {
    expect(checkedIn([5]).order.status).toBe('READY_FOR_REPAIR');
  });

  it('takes the price of a part from Inventory, not from the browser', () => {
    const part = partNamed('Battery');
    expect(sentQuote(part.id, 1).quote.lines[0].unitPrice).toBe(part.unitPrice);
  });

  it('waits for missing parts, then moves on when stock arrives', () => {
    const part = partNamed('Coolant');
    const { id, token, quote } = sentQuote(part.id, part.available + 2);
    client('POST', `/api/public/tracking/${token}/quote/approve`, { revision: quote.revision });
    expect(status(id)).toBe('WAITING_PARTS');

    manager('POST', `/api/inventory/parts/${part.id}/receipts`, { quantity: 1 });
    expect(status(id)).toBe('WAITING_PARTS');
    manager('POST', `/api/inventory/parts/${part.id}/receipts`, { quantity: 1 });
    expect(status(id)).toBe('READY_FOR_REPAIR');
  });

  it('gives the last part to one order only, and passes it on after a cancellation', () => {
    const part = partNamed('Battery');
    const first = sentQuote(part.id, part.available);
    const second = sentQuote(part.id, 1);
    for (const { token, quote } of [first, second]) {
      client('POST', `/api/public/tracking/${token}/quote/approve`, { revision: quote.revision });
    }
    expect(status(first.id)).toBe('READY_FOR_REPAIR');
    expect(status(second.id)).toBe('WAITING_PARTS');
    manager('POST', `${first.path}/cancel`);
    expect(status(second.id)).toBe('READY_FOR_REPAIR');
    expect(partNamed('Battery').available).toBe(part.available - 1);
  });

  it('refuses a second answer and an outdated quote', () => {
    const { token, quote, path } = sentQuote(partNamed('Coolant').id, 1);
    const approve = (revision: number) =>
      problem(() => client('POST', `/api/public/tracking/${token}/quote/approve`, { revision }));

    sami('POST', `${path}/quote/revise`);
    expect(approve(quote.revision)).toBe(409);
    sami('POST', `${path}/quote/send`);
    expect(approve(quote.revision)).toBe(409);
    expect(approve(quote.revision + 1)).toBe(200);
    expect(approve(quote.revision + 1)).toBe(409);
  });

  it('protects staff data by role and by assignment', () => {
    const { id } = checkedIn([]);
    const path = `/api/workshop/repair-orders/${id}`;
    expect(problem(() => client('GET', path))).toBe(401);
    expect(problem(() => nour('GET', path))).toBe(403);
    expect(problem(() => nour('POST', `${path}/diagnosis`, {}))).toBe(403);
    expect(problem(() => sami('GET', path))).toBe(200);
    expect(problem(() => sami('GET', '/api/workshop/invoices'))).toBe(403);
    expect(problem(() => manager('PUT', '/api/workshop/settings', {}))).toBe(403);
    const mine = nour<Page<OrderSummary>>('GET', '/api/workshop/repair-orders').content;
    expect(mine.every((o) => o.mechanicId === 'nour')).toBe(true);
  });

  it('rejects steps in the wrong order and unknown links', () => {
    const { id } = checkedIn([]);
    expect(problem(() => sami('POST', `/api/workshop/repair-orders/${id}/start`))).toBe(409);
    expect(problem(() => sami('POST', `/api/workshop/repair-orders/${id}/quote/send`))).toBe(409);
    expect(problem(() => client('GET', '/api/public/tracking/unknown'))).toBe(404);
  });

  it('starts with one repair in every column of the board', () => {
    const orders = manager<Page<OrderSummary>>('GET', '/api/workshop/repair-orders').content;
    expect(new Set(orders.map((o) => o.status))).toEqual(
      new Set([
        'RECEIVED',
        'AWAITING_APPROVAL',
        'WAITING_PARTS',
        'READY_FOR_REPAIR',
        'IN_PROGRESS',
        'COMPLETED',
        'DELIVERED',
      ]),
    );
  });

  it('sends lists page by page', () => {
    const read = (page: string) =>
      server.handle('GET', '/api/inventory/parts', {}, 'leila', { page, size: '4' }) as Page<Part>;
    const all = manager<Page<Part>>('GET', '/api/inventory/parts');
    expect(read('0').content).toEqual(all.content.slice(0, 4));
    expect(read('1').content).toEqual(all.content.slice(4, 8));
    expect(read('1').totalElements).toBe(all.content.length);
    expect(read('99').content).toEqual([]);
  });

  it('searches invoices by number, client, plate and date', () => {
    const find = (query: Record<string, string>) =>
      (
        server.handle('GET', '/api/workshop/invoices', {}, 'leila', query) as Page<InvoiceSummary>
      ).content.map((i) => i.number);
    const all = manager<Page<InvoiceSummary>>('GET', '/api/workshop/invoices').content;
    const one = all[0];
    expect(all.length).toBeGreaterThan(1);
    expect(find({ search: one.number.toLowerCase() })).toEqual([one.number]);
    expect(find({ search: one.customerName.split(' ')[1] })).toEqual([one.number]);
    expect(find({ search: one.plateNumber.replace(' TU ', ' ') })).toEqual([one.number]);
    expect(find({ from: one.issuedAt, to: one.issuedAt })).toEqual([one.number]);
    expect(find({ from: new Date(time + 86_400_000).toISOString() })).toEqual([]);
  });

  it('lets only managers correct a client, and replaces the link when the email changes', () => {
    const repair = checkedIn([]);
    const path = `/api/workshop/customers/${
      manager<Page<Customer>>('GET', '/api/workshop/customers').content.find(
        (c) => c.email === 'test@mail.example',
      )!.id
    }`;
    const body = { fullName: 'Right Name', phone: '+216 20 555 200', email: 'test@mail.example' };
    expect(problem(() => sami('PUT', path, body))).toBe(403);
    expect(problem(() => manager('PUT', path, { ...body, email: 'wrong' }))).toBe(400);

    manager('PUT', path, body);
    client('GET', `/api/public/tracking/${repair.token}`); // Same email: the link still works.
    expect(sami<OrderDetail>('GET', `/api/workshop/repair-orders/${repair.id}`).customerName).toBe(
      'Right Name',
    );

    manager('PUT', path, { ...body, email: 'right@mail.example' });
    expect(problem(() => client('GET', `/api/public/tracking/${repair.token}`))).toBe(404);
    const [mail] = client<DemoEmail[]>('GET', '/api/demo/emails');
    expect(mail.to).toBe('right@mail.example');
    client('GET', mail.link!.replace('/track/', '/api/public/tracking/'));
  });
});
