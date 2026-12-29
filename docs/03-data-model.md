# 3. Data model

## Conventions

- Primary keys are `BIGINT` auto-increment, except event ids, which are UUIDs.
- Amounts use `DECIMAL(12,3)`, because some currencies, such as the Tunisian dinar, have three decimals.
- Dates and times are stored in UTC. The shop's time zone is a setting.
- `created_at` and `updated_at` exist on every business table and are not repeated below.

## workshop_db

```mermaid
erDiagram
    SERVICE_OFFERING ||--o{ SERVICE_OFFERING_PART : uses
    APPOINTMENT ||--o{ APPOINTMENT_SERVICE : books
    SERVICE_OFFERING ||--o{ APPOINTMENT_SERVICE : "booked as"
    CUSTOMER ||--o{ VEHICLE : owns
    CUSTOMER ||--o{ APPOINTMENT : "linked at check-in"
    VEHICLE ||--o{ APPOINTMENT : "linked at check-in"
    APPOINTMENT ||--o| REPAIR_ORDER : opens
    STAFF_MEMBER ||--o{ REPAIR_ORDER : "is assigned"
    REPAIR_ORDER ||--o{ ORDER_STATUS_HISTORY : records
    REPAIR_ORDER ||--o| QUOTE : has
    QUOTE ||--|{ QUOTE_LINE : contains
```

| Table                             | Main columns                                                                                                                                                                                                                                                                            |
| --------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `service_offering`                | name, description, price (tax included), active                                                                                                                                                                                                                                         |
| `service_offering_part`           | service_offering_id, part_id, part_name, quantity                                                                                                                                                                                                                                       |
| `customer` | full_name, email, phone. For a company also company_name, tax_number and address: the first three are then those of its contact |
| `vehicle` | customer_id, plate_number (unique), make, model, mileage |
| `appointment`                     | type (`FIXED_PRICE`, `DIAGNOSIS`), contact_name, contact_email, contact_phone, plate_number, make, model, problem, preferred_at, scheduled_at, status, source (`ONLINE`, `WALK_IN`, `BUSINESS`), tracking_token (unique), customer_id, vehicle_id |
| `appointment_service` | appointment_id, service_offering_id, service_name, service_price. No row for a diagnosis |
| `staff_member` | keycloak_id (unique), username (unique), full_name, email, role. Saved at each sign-in |
| `repair_order` | number (unique), appointment_id (unique), mechanic_id, quote_id (unique), status, diagnosis, closed_at, version |
| `order_status_history` | repair_order_id, position, status, changed_by, changed_at |
| `repair_order_missing_part` | repair_order_id, description, as received from Inventory |
| `quote` | revision, subtotal, tax_rate, tax_amount, total, sent_at, decided_at |
| `quote_line`                      | quote_id, type (`SERVICE`, `PART`, `LABOR`), part_id, description, quantity, unit_price, line_total                                                                                                                                                                                     |
| `shop_settings`                   | one row: shop_name, address, phone, currency, tax_rate, labor_rate, time_zone                                                                                                                                                                                                           |
| `document_number` | series (for example `RO-2027`), last_number. The locked row gives numbers without duplicates or gaps |
| `outbox_event`, `processed_event` | see [Architecture](02-architecture.md#reliable-messaging)                                                                                                                                                                                                                               |

The tables `invoice` and `invoice_line` still exist, unused since the invoices moved to Billing. Drop them in a later version.

### Choices to note

- **The booking form does not touch `customer` or `vehicle`.** Its content stays on the appointment. The manager links or creates the records at check-in, so a stranger cannot change an existing customer by typing their email.
- **Fixed prices are copied to `appointment_service`** at booking, so a later price change does not affect the client.
- **A fixed-price quote has one `SERVICE` line per service.** The parts used are reserved but not listed with prices. Its displayed price includes tax, so the amount before tax is calculated backwards from the total. The last line takes the rounding difference.
- **A company is a customer with a company name**, not another table. Vehicles, visits and history work without change.
- **Every repair order starts from an appointment.** For a walk-in, the manager creates the appointment on the spot, so there is only one path to maintain.
- **Prices are copied** onto quotes. Later changes never alter old documents.
- **`part_id` is only a reference** to Inventory. A foreign key across databases is not possible.
- **`repair_order.version`** is used for optimistic locking, so two people cannot silently overwrite each other.

## inventory_db

```mermaid
erDiagram
    PART ||--o{ STOCK_MOVEMENT : "changed by"
    RESERVATION ||--|{ RESERVATION_LINE : contains
    PART ||--o{ RESERVATION_LINE : "reserved in"
```

| Table | Main columns |
|---|---|
| `part` | reference (unique), name, unit_price, quantity_on_hand, quantity_reserved, low_stock_threshold, active |
| `stock_movement` | part_id, type (`RECEIPT`, `CONSUMPTION`, `ADJUSTMENT`), quantity, reason, created_by |
| `reservation` | repair_order_id (unique), order_number, status (`PENDING`, `RESERVED`, `CONSUMED`, `RELEASED`), missing: what was missing at the last attempt |
| `reservation_line` | reservation_id, part_id, quantity |
| `outbox_event`, `processed_event` | same as in Workshop |

**Available stock = `quantity_on_hand` - `quantity_reserved`.** It can never be negative.

Reservation rules:

1. **All or nothing:** a reservation covers every part of the order, or stays `PENDING`.
2. **Safe with simultaneous requests:** the part rows are locked during the operation, always in id order to avoid deadlocks.
3. **Automatic retry:** when stock is received or an order is cancelled, pending reservations are tried again, oldest first. They are also tried every minute, in case the service stopped between the two.

## billing_db

```mermaid
erDiagram
    BILLING_CLIENT ||--o{ BILLED_REPAIR : "is billed for"
    INVOICE |o--|{ BILLED_REPAIR : groups
    BILLED_REPAIR ||--|{ BILLED_REPAIR_LINE : contains
```

| Table | Main columns |
|---|---|
| `billed_repair` | repair_order_id (unique), order_number, customer_id, mechanic_id, plate_number, vehicle, subtotal, tax_rate, tax_amount, total, completed_at, invoice_id (empty while it waits for the monthly invoice) |
| `billed_repair_line` | repair_id, type, description, quantity, unit_price, line_total |
| `invoice` | number (unique), month (monthly invoices only), customer or company details copied, subtotal, tax_rate, tax_amount, total, issued_at |
| `billing_client` | Companies only: customer_id, details copied from Workshop, mode (`PER_REPAIR`, `MONTHLY`) |
| `shop_details` | One row, copy of the shop settings that an invoice needs |
| `document_number`, `outbox_event`, `processed_event` | Same as in Workshop |

- **One repair, one invoice:** `repair_order_id` is unique, so an event received twice changes nothing.
- **An issued invoice never changes.** Everything it shows about the client is copied. The name and address of the shop are the current ones.
- **Invoices have no payment status**, because payments are outside the application.

## notification_db

| Table | Main columns |
|---|---|
| `email_log` | event_id, event_type, recipient, subject, status (`SENT`, `FAILED`), error, sent_at |
| `processed_event` | event_id |

Tracking links are never written to `email_log`.
