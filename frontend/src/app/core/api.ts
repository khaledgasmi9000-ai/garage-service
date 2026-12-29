import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { Auth } from './auth';
import { config } from './config';
import {
  Appointment,
  BillingMode,
  BookingRequest,
  CompanyBooking,
  CompanyOrder,
  CompanyVehicle,
  CompanyVisit,
  Customer,
  CustomerDetail,
  CustomerInput,
  Dashboard,
  Invoice,
  InvoiceSummary,
  MonthTotal,
  OrderDetail,
  OrderStatus,
  OrderSummary,
  Page,
  Part,
  PartInput,
  PublicService,
  QuoteDraft,
  RepairInvoice,
  ServiceOffering,
  Settings,
  Shop,
  StaffMember,
  StockMovement,
  Tracking,
} from './models';

const GATEWAY = config.gateway;
/** Rows shown on one page of a table. */
export const PAGE_SIZE = 10;
/** For the lists of choices in forms, which are not paged. */
const ALL_SIZE = 500;

@Injectable({ providedIn: 'root' })
export class PublicApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${GATEWAY}/api/public`;

  /** Loaded before the first screen, then used everywhere for the name and currency. */
  readonly shop = signal<Shop>({ name: '', address: '', phone: '', currency: 'TND' });

  loadShop(): Observable<Shop> {
    return this.http.get<Shop>(`${this.url}/shop`).pipe(tap((shop) => this.shop.set(shop)));
  }
  services() {
    return this.http.get<PublicService[]>(`${this.url}/services`);
  }
  book(request: BookingRequest) {
    return this.http.post<void>(`${this.url}/appointments`, request);
  }
  track(token: string) {
    return this.http.get<Tracking>(`${this.url}/tracking/${token}`);
  }
  approve(token: string, revision: number) {
    return this.http.post<Tracking>(`${this.url}/tracking/${token}/quote/approve`, { revision });
  }
  refuse(token: string, revision: number, reason: string) {
    return this.http.post<Tracking>(`${this.url}/tracking/${token}/quote/refuse`, {
      revision,
      reason,
    });
  }
}

export type OrderAction =
  'start' | 'complete' | 'deliver' | 'cancel' | 'quote/send' | 'quote/revise';

@Injectable({ providedIn: 'root' })
export class WorkshopApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${GATEWAY}/api/workshop`;

  dashboard() {
    return this.http.get<Dashboard>(`${this.url}/dashboard`);
  }

  mechanics() {
    return this.http.get<StaffMember[]>(`${this.url}/staff`, { params: { role: 'MECHANIC' } });
  }

  /** Dates are ISO texts. An empty one means no limit. */
  appointments(from: string, to: string, page = 0) {
    return this.http.get<Page<Appointment>>(`${this.url}/appointments`, {
      params: { page, size: PAGE_SIZE, ...(from && { from }), ...(to && { to }) },
    });
  }
  createWalkIn(request: Omit<BookingRequest, 'preferredAt'>) {
    return this.http.post<Appointment>(`${this.url}/appointments`, request);
  }
  confirm(id: number, scheduledAt: string) {
    return this.http.post<Appointment>(`${this.url}/appointments/${id}/confirm`, { scheduledAt });
  }
  reject(id: number, reason: string) {
    return this.http.post<Appointment>(`${this.url}/appointments/${id}/reject`, { reason });
  }
  cancelVisit(id: number) {
    return this.http.post<Appointment>(`${this.url}/appointments/${id}/cancel`, {});
  }
  checkIn(
    id: number,
    body: { customerId: number | null; mileage: number | null; mechanicId: string | null },
  ) {
    return this.http.post<OrderDetail>(`${this.url}/appointments/${id}/check-in`, body);
  }

  orders(search: string, statuses: OrderStatus[], page = 0) {
    return this.http.get<Page<OrderSummary>>(`${this.url}/repair-orders`, {
      params: { search, status: statuses.join(','), page, size: PAGE_SIZE },
    });
  }
  order(id: number) {
    return this.http.get<OrderDetail>(`${this.url}/repair-orders/${id}`);
  }
  assign(id: number, mechanicId: string) {
    return this.http.put<OrderDetail>(`${this.url}/repair-orders/${id}/mechanic`, { mechanicId });
  }
  submitDiagnosis(id: number, draft: QuoteDraft) {
    return this.http.post<OrderDetail>(`${this.url}/repair-orders/${id}/diagnosis`, draft);
  }
  changeQuote(id: number, draft: QuoteDraft) {
    return this.http.put<OrderDetail>(`${this.url}/repair-orders/${id}/quote`, draft);
  }
  act(id: number, action: OrderAction) {
    return this.http.post<OrderDetail>(`${this.url}/repair-orders/${id}/${action}`, {});
  }

  services(page = 0) {
    return this.http.get<Page<ServiceOffering>>(`${this.url}/services`, {
      params: { page, size: PAGE_SIZE },
    });
  }
  saveService(id: number | null, service: Omit<ServiceOffering, 'id'>) {
    return id === null
      ? this.http.post<ServiceOffering>(`${this.url}/services`, service)
      : this.http.put<ServiceOffering>(`${this.url}/services/${id}`, service);
  }

  customers(search: string, page = 0) {
    return this.http.get<Page<Customer>>(`${this.url}/customers`, {
      params: { search, page, size: PAGE_SIZE },
    });
  }
  customer(id: number) {
    return this.http.get<CustomerDetail>(`${this.url}/customers/${id}`);
  }
  addCompany(customer: CustomerInput) {
    return this.http.post<CustomerDetail>(`${this.url}/customers`, customer);
  }
  changeCustomer(id: number, customer: CustomerInput) {
    return this.http.put<CustomerDetail>(`${this.url}/customers/${id}`, customer);
  }

  settings() {
    return this.http.get<Settings>(`${this.url}/settings`);
  }
  saveSettings(settings: Settings) {
    return this.http.put<Settings>(`${this.url}/settings`, settings);
  }
}

@Injectable({ providedIn: 'root' })
export class BillingApi {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(Auth);
  private readonly url = `${GATEWAY}/api/billing`;

  /** A company has its own addresses, which only give its own invoices. */
  private invoicesUrl() {
    return `${this.url}${this.auth.companyUser() ? '/business' : ''}/invoices`;
  }
  /** Dates are ISO texts. An empty one means no limit. */
  invoices(search: string, from: string, to: string, page = 0) {
    return this.http.get<Page<InvoiceSummary>>(this.invoicesUrl(), {
      params: { search, page, size: PAGE_SIZE, ...(from && { from }), ...(to && { to }) },
    });
  }
  invoice(id: number) {
    return this.http.get<Invoice>(`${this.invoicesUrl()}/${id}`);
  }
  invoicePdf(id: number) {
    return this.http.get(`${this.invoicesUrl()}/${id}/pdf`, { responseType: 'blob' });
  }

  ofRepair(orderId: number) {
    return this.http.get<RepairInvoice>(`${this.url}/repairs/${orderId}`);
  }
  /** The last six months, oldest first. */
  summary() {
    return this.http.get<{ months: MonthTotal[] }>(`${this.url}/summary`);
  }
  client(customerId: number) {
    return this.http.get<{ mode: BillingMode }>(`${this.url}/clients/${customerId}`);
  }
  changeClient(customerId: number, mode: BillingMode) {
    return this.http.put<{ mode: BillingMode }>(`${this.url}/clients/${customerId}`, { mode });
  }
}

/** For the company of the signed-in user: the server reads it in the token. */
@Injectable({ providedIn: 'root' })
export class BusinessApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${GATEWAY}/api/business`;

  vehicles() {
    return this.http.get<CompanyVehicle[]>(`${this.url}/vehicles`);
  }
  visits() {
    return this.http.get<CompanyVisit[]>(`${this.url}/appointments`);
  }
  book(booking: CompanyBooking) {
    return this.http.post<void>(`${this.url}/appointments`, booking);
  }
  orders(search: string, statuses: OrderStatus[], page = 0) {
    return this.http.get<Page<CompanyOrder>>(`${this.url}/repair-orders`, {
      params: { search, status: statuses.join(','), page, size: PAGE_SIZE },
    });
  }
  order(id: number) {
    return this.http.get<Tracking>(`${this.url}/repair-orders/${id}`);
  }
  approve(id: number, revision: number) {
    return this.http.post<Tracking>(`${this.url}/repair-orders/${id}/quote/approve`, { revision });
  }
  refuse(id: number, revision: number, reason: string) {
    return this.http.post<Tracking>(`${this.url}/repair-orders/${id}/quote/refuse`, {
      revision,
      reason,
    });
  }
}

@Injectable({ providedIn: 'root' })
export class InventoryApi {
  private readonly http = inject(HttpClient);
  private readonly url = `${GATEWAY}/api/inventory/parts`;

  /** @param low only the parts to order */
  parts(search: string, low = false, page = 0) {
    return this.http.get<Page<Part>>(this.url, { params: { search, low, page, size: PAGE_SIZE } });
  }
  /** Every part, to choose from in a form. */
  allParts() {
    return this.http.get<Page<Part>>(this.url, { params: { size: ALL_SIZE } });
  }
  save(id: number | null, part: PartInput) {
    return id === null
      ? this.http.post<Part>(this.url, part)
      : this.http.put<Part>(`${this.url}/${id}`, part);
  }
  receive(id: number, quantity: number, reason: string) {
    return this.http.post<Part>(`${this.url}/${id}/receipts`, { quantity, reason });
  }
  adjust(id: number, quantity: number, reason: string) {
    return this.http.post<Part>(`${this.url}/${id}/adjustments`, { quantity, reason });
  }
  movements(id: number) {
    return this.http.get<Page<StockMovement>>(`${this.url}/${id}/movements`, {
      params: { size: 50 },
    });
  }
}
