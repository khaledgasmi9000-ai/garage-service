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
  source: 'ONLINE' | 'WALK_IN' | 'BUSINESS';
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
  /** Company that booked, or that owns a car with this plate. */
  company: { id: number; name: string } | null;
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
  /** Tax included. null until the repair is finished. */
  totalToPay: number | null;
}

export interface Vehicle {
  id: number;
  plateNumber: string;
  make: string;
  model: string;
  mileage: number | null;
}

export interface Company {
  name: string;
  taxNumber: string;
  address: string;
}

export interface Customer {
  id: number;
  fullName: string;
  email: string;
  phone: string;
  /** null for an individual. For a company, the name, email and phone are those of its contact. */
  company: Company | null;
  vehicleCount: number;
}

export type CustomerInput = Pick<Customer, 'fullName' | 'email' | 'phone' | 'company'>;

export interface CustomerDetail extends Customer {
  vehicles: Vehicle[];
  orders: OrderSummary[];
}

export interface InvoiceSummary {
  id: number;
  number: string;
  /** Such as "2026-12". null for the invoice of one repair. */
  month: string | null;
  /** Number of repairs. */
  repairs: number;
  /** These three are null for a monthly invoice. */
  repairOrderId: number | null;
  orderNumber: string | null;
  plateNumber: string | null;
  customerName: string;
  total: number;
  issuedAt: string;
}

export interface Invoice extends InvoiceSummary {
  customerEmail: string;
  customerPhone: string;
  /** Only for a company. */
  taxNumber: string | null;
  address: string | null;
  details: {
    repairOrderId: number;
    orderNumber: string;
    plateNumber: string;
    vehicle: string;
    completedAt: string;
    lines: QuoteLine[];
    subtotal: number;
  }[];
  subtotal: number;
  taxRate: number;
  taxAmount: number;
}

/** Invoice of a repair. PREPARING: Billing does not know the repair yet. MONTHLY: it waits for the end of the month. */
export interface RepairInvoice {
  state: 'PREPARING' | 'MONTHLY' | 'ISSUED';
  /** null when this person may not open it. */
  invoiceId: number | null;
  number: string | null;
}

export type BillingMode = 'PER_REPAIR' | 'MONTHLY';

/** Total includes tax. */
export interface MonthTotal {
  month: string;
  invoices: number;
  total: number;
}

export interface Dashboard {
  visitsToConfirm: number;
  /** Confirmed for today, and not checked in yet. */
  visitsToday: number;
  /** Only the statuses with at least one repair. */
  openOrders: Partial<Record<OrderStatus, number>>;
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

/** Someone signed in for a company. */
export interface CompanyUser {
  fullName: string;
  companyName: string;
  phone: string;
}

export type CompanyVehicle = Omit<Vehicle, 'mileage'>;

export interface CompanyVisit {
  id: number;
  type: BookingType;
  status: AppointmentStatus;
  title: string;
  plateNumber: string;
  vehicle: string;
  bookedBy: string;
  preferredAt: string;
  scheduledAt: string | null;
}

export type CompanyOrder = Omit<OrderSummary, 'customerName' | 'mechanicId' | 'mechanicName'> & {
  bookedBy: string;
};

export type CompanyBooking = Pick<
  BookingRequest,
  'type' | 'serviceIds' | 'problem' | 'plateNumber' | 'make' | 'model' | 'preferredAt'
> & { phone: string };
