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
    REPAIR_ORDER ||--o| INVOICE : produces
    INVOICE ||--|{ INVOICE_LINE : contains
```

| Table                             | Main columns                                                                                                                                                                                                                                                                            |
| --------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `service_offering`                | name, description, price (tax included), active                                                                                                                                                                                                                                         |
| `service_offering_part`           | service_offering_id, part_id, part_name, quantity                                                                                                                                                                                                                                       |
| `customer`                        | full_name, email, phone                                                                                                                                                                                                                                                                 |
| `vehicle`                         | customer_id, plate_number (unique), make, model, year, mileage                                                                                                                                                                                                                          |
| `appointment`                     | type (`FIXED_PRICE`, `DIAGNOSIS`), contact_name, contact_email, contact_phone, plate_number, make, model, problem, preferred_at, scheduled_at, status, source (`ONLINE`, `WALK_IN`), tracking_token (unique), customer_id, vehicle_id |
| `appointment_service` | appointment_id, service_offering_id, service_name, service_price. No row for a diagnosis |
| `staff_member`                    | keycloak_id (unique), full_name, email, role                                                                                                                                                                                                                                            |
| `repair_order`                    | number (unique), appointment_id (unique), mechanic_id, status, diagnosis, closed_at, version                                                                                                                                                                                            |
| `order_status_history`            | repair_order_id, from_status, to_status, changed_by, changed_at                                                                                                                                                                                                                         |
| `quote`                           | repair_order_id (unique), revision, subtotal, tax_rate, tax_amount, total, sent_at, decided_at                                                                                                                                                                                          |
| `quote_line`                      | quote_id, type (`SERVICE`, `PART`, `LABOR`), part_id, description, quantity, unit_price, line_total                                                                                                                                                                                     |
| `invoice`                         | number (unique), repair_order_id (unique), customer details copied, subtotal, tax_rate, tax_amount, total, issued_at                                                                                                                                                                    |
| `invoice_line`                    | invoice_id, description, quantity, unit_price, line_total                                                                                                                                                                                                                               |
| `shop_settings`                   | one row: shop_name, address, phone, currency, tax_rate, labor_rate, time_zone                                                                                                                                                                                                           |
| `outbox_event`, `processed_event` | see [Architecture](02-architecture.md#reliable-messaging)                                                                                                                                                                                                                               |

### Choices to note

- **The booking form does not touch `customer` or `vehicle`.** Its content stays on the appointment. The manager links or creates the records at check-in, so a stranger cannot change an existing customer by typing their email.
- **Fixed prices are copied to `appointment_service`** at booking, so a later price change does not affect the client.
- **A fixed-price quote has one `SERVICE` line per service.** The parts used are reserved but not listed with prices. Its displayed price includes tax, so the amount before tax is calculated backwards from the total. The last line takes the rounding difference.
- **Invoices have no payment status**, because payments are outside the application.
- **Every repair order starts from an appointment.** For a walk-in, the manager creates the appointment on the spot, so there is only one path to maintain.
- **Prices and customer details are copied** onto quotes and invoices. Later changes never alter old documents.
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
| `reservation` | repair_order_id (unique), status (`PENDING`, `RESERVED`, `CONSUMED`, `RELEASED`) |
| `reservation_line` | reservation_id, part_id, quantity |
| `outbox_event`, `processed_event` | same as in Workshop |

**Available stock = `quantity_on_hand` - `quantity_reserved`.** It can never be negative.

Reservation rules:

1. **All or nothing:** a reservation covers every part of the order, or stays `PENDING`.
2. **Safe with simultaneous requests:** the part rows are locked during the operation, always in id order to avoid deadlocks.
3. **Automatic retry:** when stock is received, pending reservations are tried again, oldest first.

## notification_db

| Table | Main columns |
|---|---|
| `email_log` | event_id, event_type, recipient, subject, status (`SENT`, `FAILED`), error, sent_at |
| `processed_event` | event_id |

Tracking links are never written to `email_log`.
