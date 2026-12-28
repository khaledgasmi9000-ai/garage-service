/** Data exchanged with the API. See docs/05-api.md. */

export type Role = 'MECHANIC' | 'MANAGER' | 'ADMIN';
export type BookingType = 'FIXED_PRICE' | 'DIAGNOSIS';
export type AppointmentStatus = 'REQUESTED' | 'CONFIRMED' | 'REJECTED' | 'CANCELLED' | 'CHECKED_IN';
export type OrderStatus =
  | 'RECEIVED'
  | 'DIAGNOSED'
  | 'AWAITING_APPROVAL'
  | 'APPROVED'
  | 'WAITING_PARTS'
  | 'READY_FOR_REPAIR'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'DELIVERED'
  | 'REFUSED'
  | 'CANCELLED';
export type LineType = 'SERVICE' | 'PART' | 'LABOR';

export interface Page<T> {
  content: T[];
  totalElements: number;
}

export interface StaffMember {
  id: string;
  fullName: string;
  email: string;
  role: Role;
}

export interface Shop {
  name: string;
  address: string;
  phone: string;
  currency: string;
}

export interface Settings {
  shopName: string;
  address: string;
  phone: string;
  currency: string;
  /** Percentage, for example 19. */
  taxRate: number;
  laborRate: number;
}

export interface PublicService {
  id: number;
  name: string;
  description: string;
  /** Tax included. */
  price: number;
}

export interface ServicePart {
  partId: number;
  partName: string;
  quantity: number;
}

export interface ServiceOffering extends PublicService {
  active: boolean;
  parts: ServicePart[];
}

export interface BookingRequest {
  type: BookingType;
  /** Fixed-price services. Empty for a diagnosis. */
  serviceIds: number[];
  problem: string;
  contactName: string;
  contactEmail: string;
  contactPhone: string;
  plateNumber: string;
  make: string;
  model: string;
  preferredAt: string;
  /** Hidden field: only bots fill it in. */
  website?: string;
}

export interface BookedService {
  serviceId: number;
  name: string;
  price: number;
}

export interface Appointment {
  id: number;
  type: BookingType;
  source: 'ONLINE' | 'WALK_IN';
  status: AppointmentStatus;
  /** Services with the price shown at booking. Empty for a diagnosis. */
  services: BookedService[];
  /** Sum of the fixed prices, or null for a diagnosis. */
  total: number | null;
  problem: string;
  contactName: string;
  contactEmail: string;
  contactPhone: string;
  plateNumber: string;
  make: string;
  model: string;
  preferredAt: string;
  scheduledAt: string | null;
  createdAt: string;
  repairOrderId: number | null;
}

export interface QuoteLine {
  type: LineType;
  partId: number | null;
  description: string;
  quantity: number;
  /** Before tax. */
  unitPrice: number;
  lineTotal: number;
}

export interface Quote {
  revision: number;
  lines: QuoteLine[];
  subtotal: number;
  taxRate: number;
  taxAmount: number;
  total: number;
  sentAt: string | null;
  decidedAt: string | null;
}

export interface StatusChange {
  status: OrderStatus;
  changedBy: string;
  changedAt: string;
}

export interface OrderSummary {
  id: number;
  number: string;
  type: BookingType;
  status: OrderStatus;
  /** Service names, or the problem described by the client. */
  title: string;
  customerName: string;
  plateNumber: string;
  vehicle: string;
  mechanicId: string | null;
  mechanicName: string | null;
  updatedAt: string;
}

export interface OrderDetail extends OrderSummary {
  customerPhone: string;
  customerEmail: string;
  mileage: number | null;
  diagnosis: string;
  quote: Quote | null;
  missingParts: string[];
  history: StatusChange[];
  invoiceId: number | null;
}

export interface QuoteDraft {
  diagnosis: string;
  lines: Pick<QuoteLine, 'type' | 'partId' | 'description' | 'quantity' | 'unitPrice'>[];
}

export interface Tracking {
  type: BookingType;
  title: string;
  plateNumber: string;
  vehicle: string;
  preferredAt: string;
  scheduledAt: string | null;
  appointmentStatus: AppointmentStatus;
  orderNumber: string | null;
  orderStatus: OrderStatus | null;
  diagnosis: string;
  quote: Quote | null;
  invoiceTotal: number | null;
}

export interface Vehicle {
  id: number;
  plateNumber: string;
  make: string;
  model: string;
  mileage: number | null;
}

export interface Customer {
  id: number;
  fullName: string;
  email: string;
  phone: string;
  vehicleCount: number;
}

export type CustomerInput = Pick<Customer, 'fullName' | 'email' | 'phone'>;

export interface CustomerDetail extends Customer {
  vehicles: Vehicle[];
  orders: OrderSummary[];
}

export interface InvoiceSummary {
  id: number;
  number: string;
  repairOrderId: number;
  orderNumber: string;
  customerName: string;
  plateNumber: string;
  total: number;
  issuedAt: string;
}

export interface Invoice extends InvoiceSummary {
  customerEmail: string;
  customerPhone: string;
  vehicle: string;
  lines: QuoteLine[];
  subtotal: number;
  taxRate: number;
  taxAmount: number;
}

export interface Dashboard {
  visitsToConfirm: number;
  /** Confirmed for today, and not checked in yet. */
  visitsToday: number;
  /** Only the statuses with at least one repair. */
  openOrders: Partial<Record<OrderStatus, number>>;
  /** Oldest first, the current month last. Totals include tax. */
  months: { month: string; invoices: number; total: number }[];
}

export interface Part {
  id: number;
  reference: string;
  name: string;
  unitPrice: number;
  onHand: number;
  reserved: number;
  available: number;
  lowStockThreshold: number;
  active: boolean;
}

export type PartInput = Pick<
  Part,
  'reference' | 'name' | 'unitPrice' | 'lowStockThreshold' | 'active'
>;

export interface StockMovement {
  id: number;
  type: 'RECEIPT' | 'CONSUMPTION' | 'ADJUSTMENT';
  quantity: number;
  reason: string;
  createdBy: string;
  createdAt: string;
}
