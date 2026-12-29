# 14. Business clients and Billing

> **Status: approved and built on 2026-12-29.** This is the design, corrected where the result differs. How it was built is in the [handover notes](11-handover.md#part-17-company-accounts-2026-12-29).

## Goal

- A company with several vehicles signs in, books visits, approves quotes, and finds all its repairs and invoices.
- The shop can send a company one invoice a month instead of one per repair.
- Invoices move to a fourth service, **Billing**, with its own database.

Nothing changes for individual clients: public form, private link, no account.

### Left out

- Payments, as already decided, and negotiated prices: see the questions
- A screen to manage the accounts: they are created in Keycloak, like those of the staff
- Different rights inside one company: every account of a company sees and does the same
- Credit notes, and corrections of an issued invoice: not possible today either

## Who does what

| Service | Before | After |
|---|---|---|
| Workshop | Clients, visits, repairs, quotes, **invoices** | Clients, now also companies, visits, repairs, quotes |
| Billing | Did not exist | Invoices, their numbers and PDF, monthly invoices, amounts of the dashboard |
| Inventory | Parts, stock | No change |
| Notification | Emails | One more email: the monthly invoice |

```mermaid
flowchart LR
    Web["Website"] --> G["Gateway"]
    G --> W["Workshop"]
    G --> I["Inventory"]
    G --> B["Billing (new)"]
    W -- "repair.completed, client.updated, shop.updated" --> Q(["RabbitMQ"])
    Q --> B
    Q --> I
    Q --> N["Notification"]
    B -- "invoice.issued" --> Q
```

There is no "B2B" service. A company books, owns vehicles and follows repairs, which is the work of Workshop: a separate service would have to ask Workshop for almost everything.

Billing never calls Workshop. Events bring it all it needs, so each one works while the other is stopped.

## Company accounts

### Data (Workshop)

A company is a **customer with a company name**, not a new table. Vehicles, visits and history already hang on `customer`, so they work without change.

| Table | Change |
|---|---|
| `customer` | `company_name`, `tax_number`, `address`. A customer is a company when `company_name` is filled, and the two others are then required. `full_name`, `email` and `phone` are those of its contact |
| `appointment` | `source` accepts `BUSINESS`. `customer_id` is filled at booking for these visits, instead of at check-in |

- A manager adds a company on the Customers page, or turns an existing customer into one. **Every account of the company then sees the whole history of that customer**, so the page warns about it.
- The visit keeps its own contact: the employee who booked gets the emails, not the head office.
- At check-in, the company is already chosen and cannot be changed.
- Check-in gives the vehicle to the customer chosen by the manager. If an employee books through the public form, the manager could take a vehicle away from its company by mistake. Check-in therefore warns when the plate belongs to a company, and proposes that company.

### Sign-in and rights

| Item | Choice |
|---|---|
| Role | `BUSINESS`, new in the Keycloak realm. Never combined with a staff role |
| Which company | A user attribute `customer_id` in Keycloak, copied into the token |
| Who creates the account | The admin, in the Keycloak console, with the number shown on the page of the company |

The token names the company, so Workshop and Billing can both check it without asking each other.

**Rules that keep companies apart**

1. The company always comes from the token, never from the address or the body of a request.
2. The attribute can be changed by an administrator only. Keycloak must be told so in the user profile of the realm: otherwise a user could be allowed to edit it, and would see another company.
3. A document of another company answers 404, as if it did not exist.
4. A `BUSINESS` token is refused by every staff address. This is already the case in Workshop and Inventory, which require a staff role.
5. A `BUSINESS` token without a valid company number is refused with 403.

A wrong number typed in Keycloak would open another company. The portal shows the company name at the top of each page, and the admin checks it at the first sign-in.

A disabled account can still read for up to 5 minutes, the lifetime of a token.

### Screens

Same design and table rules as the staff area.

| Address | Content |
|---|---|
| `/business` | Quotes to approve, repairs in progress, next visits. **Book a visit** opens a form: one of the vehicles or a new plate, then the same choices as the public form |
| `/business/repairs`, `/business/repairs/:id` | Search by number, plate and status. Diagnosis, quote with Approve and Refuse, progress |
| `/business/invoices`, `/business/invoices/:id` | Search, view, download the PDF |

The names of the mechanics and the missing parts are not shown. The quote email still holds the private link: it opens one repair without signing in, as today.

### API

All with the role `BUSINESS`.

| Method and path | Service | Purpose |
|---|---|---|
| `GET /api/business/me` | Workshop | Name of the user and of the company |
| `GET /api/business/vehicles` | Workshop | Vehicles of the company |
| `GET /api/business/appointments` | Workshop | Its visits not started yet. The others are repairs |
| `POST /api/business/appointments` | Workshop | Book a visit |
| `GET /api/business/repair-orders`, `GET .../{id}` | Workshop | Its repairs |
| `POST /api/business/repair-orders/{id}/quote/approve`, `.../refuse` | Workshop | Answer a quote. Body as on the private link, `revision` included |
| `GET /api/billing/business/invoices`, `GET .../{id}`, `GET .../{id}/pdf` | Billing | Its invoices |

A manager adds a company with `POST /api/workshop/customers`.

The gateway has two more routes, `/api/business/**` to Workshop and `/api/billing/**` to Billing, both in its list of addresses that need a token.

## Billing

### From repair to invoice

```mermaid
sequenceDiagram
    actor M as Mechanic
    participant W as Workshop
    participant Q as RabbitMQ
    participant B as Billing
    participant N as Notification

    M->>W: Finish the repair
    W->>Q: repair.completed, with the lines and the client
    Q->>N: Email: car is ready, with the total
    Q->>B: Save the finished repair
    alt Individual, or company billed per repair
        B->>B: Create the invoice at once
    else Company billed monthly
        B->>B: Wait for the end of the month
        B->>B: Create one invoice for all the repairs
        B->>Q: invoice.issued
        Q->>N: Email to the company
    end
```

**What changes for the staff:** the invoice appears a moment after the end of the repair. The page of the repair asks Billing for it, and says "The invoice is being prepared", "Will be on the monthly invoice" or "Billing cannot be reached". The rest of the page works in all cases.

**What changes for the client:** the email "Your car is ready" keeps the total, which comes from the quote, but loses the invoice number, not known yet at that moment. The private link shows the same total.

### Data (`billing_db`)

```mermaid
erDiagram
    BILLED_REPAIR ||--|{ BILLED_REPAIR_LINE : contains
    INVOICE ||--|{ BILLED_REPAIR : groups
    BILLING_CLIENT ||--o{ BILLED_REPAIR : "is billed for"
```

| Table | Main columns |
|---|---|
| `billed_repair` | repair_order_id (unique), order_number, customer_id, mechanic_id, plate_number, vehicle, subtotal, tax_rate, tax_amount, total, completed_at, invoice_id (empty while waiting) |
| `billed_repair_line` | Same columns as `invoice_line` in Workshop before |
| `invoice` | number (unique), month (empty for a single repair), customer_id, client or company details copied, tax_number, subtotal, tax_rate, tax_amount, total, issued_at |
| `billing_client` | customer_id, name, contact, tax_number, address, email, phone, mode (`PER_REPAIR`, `MONTHLY`). Companies only |
| `shop_details` | One row, copy of the shop settings that an invoice needs |
| `document_number`, `outbox_event`, `processed_event` | Same as in Workshop |

- `repair_order_id` is unique: an event received twice cannot create two invoices.
- The numbers continue the present series (`INV-2026-0005`), without gaps. Only Billing gives them.
- Workshop owns the details of a company. Billing owns its `mode`, and keeps a copy of the rest.
- The mechanic is stored so that the assigned one can still open the invoice of the repair.

### Monthly invoice

- Every hour, Billing looks for repairs still waiting from a month that has ended, in the time zone of the shop. If the computer was off on the 1st, the invoice is made at the next start, as for the backups.
- A repair belongs to the month in which it was finished.
- One invoice per company and per tax rate. There are two only if the rate changed during the month.
- The amounts are the sum of those already accepted on the quotes. They are never calculated again, so the tax can differ by a few thousandths from the rate applied to the sum.
- An event that arrives late, after the invoice of its month, gives a second invoice. An issued invoice never changes.
- When a company goes back to one invoice per repair, the repairs already waiting stay on the monthly one.

### API

| Method and path | Purpose | Roles |
|---|---|---|
| `GET /api/billing/invoices` | Same search as before, by number, client, company or plate | MANAGER |
| `GET /api/billing/invoices/{id}`, `GET .../{id}/pdf` | Details and PDF | MANAGER, assigned MECHANIC |
| `GET /api/billing/repairs/{repairOrderId}` | Its invoice, or "waiting for the monthly invoice" | MANAGER, assigned MECHANIC |
| `GET /api/billing/summary` | Amounts of the last six months, for the dashboard | MANAGER |
| `GET /api/billing/clients/{customerId}`, `PUT` the same | Billing mode of a company | MANAGER |

`/api/workshop/invoices` disappeared, as did the `months` of `/api/workshop/dashboard`.

### Events

| Event | Sender | Change |
|---|---|---|
| `repair.completed` | Workshop | Also carries the customer, the mechanic, the lines and the amounts. No longer carries the invoice number |
| `client.updated` | Workshop | New. A company was created or changed |
| `shop.updated` | Workshop | New. The settings were changed. Also sent once by the migration, so that Billing starts with the right name and time zone |
| `invoice.issued` | Billing | New, for monthly invoices only: individuals already get the "car is ready" email |

**Risk handled:** RabbitMQ gives a copy to each queue that exists. If `billing.events` did not exist yet, Workshop would see that Inventory received `repair.completed`, mark it as sent, **and the invoice would never be made**. So the migration of Workshop puts `shop.updated` first in its outbox. Only Billing receives that event: until its queue exists, it cannot be sent, and nothing after it leaves either. Workshop therefore does not need Billing to start.

## Moving the present data

`init.sh` only runs on an empty volume, so an existing installation needs `node infra/move-invoices.mjs`, run once ([how to use it](07-deployment.md#updating-an-installation-made-before-billing)). It:

1. Closes the website and makes a backup, since no repair may be finished meanwhile.
2. Creates `billing_db` and its user, and lets Billing create its tables.
3. Copies the invoices with the same ids and numbers, then the last number of the `INV` series, all in one transaction.
4. Compares the number of invoices, the totals and the lines. If they differ, nothing is kept.
5. Starts the new version of everything. The old tables stay in `workshop_db`, unused.

The Keycloak realm file is not read again on an existing installation: `infra/keycloak-admin.mjs` adds the role, the attribute and its rule. `demo-companies.mjs` runs it.

**Backups:** `billing_db` is included. A backup made before the move holds the invoices in `workshop_db`: `restore-backup` runs the move again after it.

## Order of work

Each step leaves a platform that works, and can be the last one.

| Step | Result | Main risk |
|---|---|---|
| **A. Company accounts** | Companies sign in, book, approve, follow. Invoices still in Workshop, which serves them to the portal for the time being | One company seeing the data of another |
| **B. Billing** | Four services. Same screens and same PDF as before | Losing or doubling an invoice during the move |
| **C. Monthly invoice** | Billing mode, monthly invoice and its email | Wrong month or wrong sum |

### Checks

- **A:** with two companies, each address of the portal is tried with the number of a document of the other one. Staff addresses are tried with a company token, and the portal with a staff token.
- **B:** Billing stopped while a repair is finished, then started: exactly one invoice. The same event sent twice: one invoice. The invoices before and after the move are compared, PDF included.
- **C:** repairs just before and after midnight at the end of a month, a computer off on the 1st, a change of tax rate, a change of mode.

## Cost

- One more Java container, limited to 640 MB like the others, one more database and one more password in `.env`.
- The four services repeat some code (outbox, security, paging), as the three do today. A shared library would tie their versions together.
- An invoice is no longer created in the same transaction as the end of the repair. This is the price of independence, and the reason for the "being prepared" message.

## Answers of the owner (2026-12-29)

| # | Question | Accepted answer |
|---|---|---|
| 1 | Should Billing record whether an invoice is **paid**? You decided on no payment status | Keep that decision. If a shop asks, add a "paid on" date later: it only concerns Billing |
| 2 | Do you want the **monthly invoice** (step C)? | Yes, but last. It is the best reason for Billing to exist. An accountant should confirm the rules before a real use |
| 3 | Do companies get **negotiated prices**? | Not now. It would change the quotes, not only the invoices |
| 4 | May **every account** of a company approve a quote? | Yes. The history of the repair shows the person signed in, not the contact of the visit as with the private link |
| 5 | How far do we go **before the demo**? | All three steps |
