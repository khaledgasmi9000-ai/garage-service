# 11. Handover notes

For whoever continues this project, person or agent. Read [Scope](01-scope.md) and [Workflow and events](04-workflow-and-events.md) first: this file only says what was built, why, and what is left.

## Where things stand

| Part | State |
|---|---|
| Architecture documents | Approved on 2026-12-28 |
| Frontend | All version 1 screens work with a simulated API. Design approved on 2026-12-28 |
| Backend skeleton | Runs in Docker: MySQL, RabbitMQ, Keycloak, Mailpit, gateway and three services. Sign-in, roles and token checks work |
| Workshop API | Complete, from booking to invoice. The answer of the stock is simulated |
| Inventory API, RabbitMQ, emails | Not started |
| Frontend container, Keycloak login theme | Not started |

## Working agreements with the owner

- The frontend design is final. Work happens on the `develop` branch.
- One installation per shop, no payments, no client accounts in version 1.
- Commits in this repository use the owner's personal email, already set locally. Nothing is pushed anywhere.
- Update this file at the end of each part.

## Part 1: frontend core

**Built:** `frontend/`, generated with Angular CLI 22.2 (standalone components, SCSS, Vitest), plus Angular Material and the Barlow fonts.

| File | Content |
|---|---|
| `src/app/core/models.ts` | Every type exchanged with the API |
| `src/app/core/api.ts` | One class per service: `PublicApi`, `WorkshopApi`, `InventoryApi`, and `DemoApi` |
| `src/app/core/auth.ts` | Current user, roles, token interceptor, route guards |
| `src/app/core/ui.ts` | Error messages, running an action, loading and refreshing data |

**Decisions**

- Screens only use the API classes and `Auth`. They do not know that the data is simulated.
- Fonts are installed as packages, so no visitor data goes to a font provider.
- Signals hold the screen state. No NgRx.
- Login is a username and password form, with demo accounts from `mock-seed.ts`. It is checked in the browser and protects nothing. `Auth` is the only class to rewrite for Keycloak.

## Part 2: simulated API

**Built:** `src/app/mock/`

| File | Content |
|---|---|
| `mock-server.ts` | Endpoints of [API](05-api.md), with the real rules: status changes, roles, prices, reservations, invoices |
| `mock-seed.ts` | Demo staff, parts, services and repairs, created by calling the simulated endpoints |
| `mock-api.interceptor.ts` | Catches `/api` requests and adds a short delay |

**Decisions**

- The simulation applies the rules instead of returning fixed answers, so the whole flow can be tried and the design judged on real behaviour. It also serves as a readable reference for the Java code.
- Data is kept in the browser's `localStorage` under `garage-demo-v2`. Change that key if `MockState` changes shape.
- RabbitMQ is imitated by a small queue: a reservation is handled 2.5 seconds after approval, on the next request. The `APPROVED` status is therefore briefly visible, as it will be in reality.
- `/api/demo/*` does not exist in the real API. It stands in for the Mailpit inbox.

**Not simulated:** request limits, paging beyond the first page, simultaneous edits.

## Part 3: public pages

**Built:** `src/app/public/`: home page with booking form, confirmation, tracking page with quote approval, and the demo inbox.

**Decisions**

- The client first chooses the services, then "Approve" opens the form in a modal (`booking-dialog.ts`). The price is seen before any typing. Diagnosis stands apart in black, because it has no price yet.
- After booking, the page does not show the tracking link. It only arrives by email, as decided in [Security](06-security.md).
- The tracking page opens with one sentence on the current state. All these sentences are in `HEADLINES`, in `track.ts`.
- A quote being written is never sent to the client, not even hidden in the data.
- The tracking page refreshes every 10 seconds.

## Part 4: staff screens

**Built:** `src/app/staff/`: demo sign-in, appointments, repairs board, repair order with quote editor, parts, fixed-price services, customers, invoices, settings.

**Decisions**

- Repairs are one table with a search field and a status list, open and closed together, at the owner's request. It replaced a board with one column per stage.
- The repair order has one black box saying what happens next, with the button only for the person whose turn it is. The logic is in `next`, in `order-detail.ts`.
- The order refreshes every 4 seconds, except while the quote is being edited, to protect typed text.
- Small forms and confirmations share `shared/form-dialog.ts`. A dialog stays open with its content if saving fails.
- Customers are matched by email at check-in. The manager can choose to create a new record instead.
- "Print or save as PDF" uses the browser's print function. A PDF made by the server is still optional.

## Design

- **Number plates identify the cars** on every screen, drawn like Tunisian plates (`shared/plate.ts`). Other formats are shown as typed.
- **Colours and fonts** are variables at the top of `src/styles.scss`: orange-red for the main action, black for structure, and dark red only for blocked repairs.
- **Status names and colours** are in one table in `shared/status.ts`.

## How to run and check

```text
cd frontend
npm install
npm start          then open http://localhost:4200
npm test -- --watch=false
npm run build
```

The yellow bar at the bottom gives access to the client site, the staff area, the inbox and a reset of the demo data.

**Checked on 2026-12-28:** production build, 20 tests of the business rules and of the table search, and a diagnosis repair followed in the browser from booking to invoice, including a missing part. Every screen was opened at 390 px width without sideways scrolling.

**Not checked:** other browsers, screen readers. There are no automated tests of the screens.

## Design review 1 (2026-12-28)

Changes asked by the owner after seeing the first version:

| Request | What was done |
|---|---|
| One table for open and closed repairs | `staff/orders.ts`: search by order or plate number, one checkbox per stage. Review 3 replaced the checkboxes with a list |
| Select several services | `services` list on the appointment. All parts are reserved together, with one quote and one repair order |
| "Approve" button, form in a modal | `public/home.ts` and `public/booking-dialog.ts`. A click outside does not close the modal, to protect typed text |
| Real login screen | `staff/login.ts` |
| Appointments as a table, with old visits and dates | `staff/appointments.ts`. It opens on the last 7 days and everything to come |
| Client details in a modal | `staff/customer-dialog.ts` |

**Choices made without asking the owner**

- A diagnosis cannot be combined with services, because its price is unknown and the client must approve it later. Choosing one clears the other.
- In appointments, visits that need an action come first, whatever their date.
- Searching ignores spaces and the "TU" part: `142 3856` finds `142 TU 3856`.

## Design review 2 (2026-12-28)

The owner set two rules for all tables: one action button per row, and a search in two stages. They are described in [Frontend](08-frontend.md).

| Table | Row actions | Search |
|---|---|---|
| Appointments | Gear: confirm and reject, or check in and cancel. Eye once checked in. Nothing for rejected or cancelled visits | Dates |
| Repairs | Eye | Text and status |
| Parts | Gear: receive, edit, correct stock, history. Nothing for mechanics | Text |
| Customers | Gear: view, edit | Text |
| Services | Pencil | None |
| Invoices | Eye | Text and dates |

**Choices made without asking the owner**

- Customers and Services were lists of cards. They became tables, to follow the same rules.
- The rows of the quote editor and of the parts of a service have a bin icon, their only action.
- "Reset" means back to the default filters: empty text, no status chosen (which means all), last 7 days and everything to come.
- Clicking a row with an underlined first cell still opens it, like the eye or pencil.

To add a table: return a `RowAction[]` for each row, and create its search with `tableSearch`.

## Design review 3 (2026-12-28)

- "All dates" was removed from Appointments. To see everything, clear both date fields.
- Repairs: shorter search field, and one status list with several choices instead of checkboxes. Parts and Customers have the same field width.
- Services are created and edited in a modal, `staff/service-dialog.ts`.
- "Add" buttons have a plus icon, and the print button a printer icon. All icons are in `shared/icon.ts`.
- Added without being asked: a click outside no longer closes a modal that has fields, and printing keeps the colours of the number plate.

The invoice was printed to PDF with Edge: one A4 page.

**Gaps found when comparing the screens with the documents, closed in review 4**

1. Lists ask for 50 rows and show nothing beyond. Real use needs page buttons under the tables.
2. Invoices has no search, although the API plans a filter by date.
3. A customer's phone or email cannot be corrected. With a wrong email, the client never gets the private link. This was not in the approved scope.

## Design review 4 (2026-12-28)

- **Pages** under every table, 10 rows each. The lists of parts inside forms are not paged: they ask for up to 500 parts (`allParts`).
- **Invoice search** by number, client or plate, and by date. It shows all invoices at first.
- **Client details** can be edited by managers, and by admins, who have every manager right. Mechanics have no access to customers at all.

**Rules for the backend**

- When the email changes, each open repair of this client gets a new private link, sent to the new address, and the old link stops working (`changeCustomer` in `mock-server.ts`). Changing only the name or phone keeps the link.
- Issued invoices keep the old details.

**Limit:** the contact details typed in a booking cannot be corrected before the car is checked in, because the customer record is created at check-in.

## Part 5: backend skeleton (2026-12-28)

**Built:** `backend/` (four separate Maven projects from start.spring.io), `infra/`, `docker-compose.yml`, `.env.example`.

| Where | Content |
|---|---|
| `infra/mysql/init.sh` | One database and one user per service. Runs only when the MySQL volume is empty |
| `infra/keycloak/garage-realm.json` | Realm, roles, client and demo accounts. Imported only if the realm does not exist |
| `infra/smoke-test.mjs` | Signs in through the real login page (PKCE), then checks the API and refused tokens |
| `gateway` | Routes in `application.yaml`, first token check and CORS in `SecurityConfig` |
| `workshop-service` | Token and role checks, `GET /api/workshop/me` |
| `inventory-service` | Token and role checks, no endpoint yet |
| `notification-service` | Starts and connects. No API, so no token check |
| `V1__messaging.sql` in each service | `outbox_event` and `processed_event` (Notification only has the second one) |

**Decisions**

- Services refuse every path that is not listed in their `SecurityConfig`, so a forgotten endpoint is closed, not open.
- `SecurityConfig` is duplicated in Workshop and Inventory: no shared library, as decided in the architecture.
- The user id sent to the frontend is the Keycloak username (`preferred_username`), like in the simulated API.
- `/me` reads the token only. Saving a `staff_member` record comes with the Workshop tables.
- Password login without the Keycloak page (direct access grants) is off, so the smoke test goes through the page too.
- Passwords in `.env` were generated on this machine. The password of the demo accounts is `DEMO_PASSWORD` in that file. It differs from the one of the simulated login.
- The exchange, queues and dead-letter queues are not declared yet. They come with the first event.

**Traps met**

- Files mounted from Windows count as executable, so MySQL runs `init.sh` as a separate program instead of sourcing it. The helper functions of the image do not exist there: the script calls `mysql` directly.
- If the first start of MySQL fails, the volume stays half-filled and the script never runs again. Remove the volume before retrying.
- Changing `garage-realm.json` or a password in `.env` has no effect on existing volumes.

## Part 6: Workshop API (2026-12-28)

**Built:** every Workshop and public endpoint of [API](05-api.md), with the same answers as the simulated API. One package per feature in `com.garage.workshop`:

| Package | Content |
|---|---|
| `appointment` | Booking form, request limit, visits, check-in |
| `order` | Repair orders and quotes. `OrderStatus` holds the allowed changes, `RepairOrderService` the workflow |
| `tracking` | Private link: what the client sees, and their answer |
| `invoice`, `customer`, `offering`, `settings`, `staff` | One feature each |
| `events` | `Events.publish` saves an event in `outbox_event`. `publishForClient` adds what an email needs |
| `stock` | `PartCatalog`: name and price of a part. **`SimulatedInventory` is temporary** |
| `common` | Errors, paging, amounts, document numbers |

**The simulated stock:** once per second, `SimulatedInventory` answers the `parts.requested` events of the outbox. It knows the ten parts of the demo. Everything is in stock except part 6, the timing belt kit, which stays missing for ever. To replace it:

1. implement `PartCatalog` with a call to Inventory, passing on the user's token;
2. publish the outbox to RabbitMQ;
3. call `RepairOrderService.partsReserved` and `partsMissing` from the listener of `workshop.events`, with the `processed_event` check;
4. delete the class.

The other events already wait in the outbox with `sent_at` empty. **Empty the development database before turning on the publisher**, otherwise old events become emails.

**Decisions**

- Two people changing the same order or visit: the second one gets a 409 (`version` column). This does not cover a form left open for a long time: the last save wins.
- Numbers (`RO-2027-0001`, `INV-2027-0001`) restart each year, in the time zone of the shop, without gaps.
- A mechanic who also has the manager role still has to be assigned to start or finish a repair.
- The settings start with neutral values. Demo data comes later, in a `demo` profile.
- The form is checked before the role, so a mechanic who sends an invalid form to a manager page gets 400 instead of 403. Nothing is revealed or saved.

**Not built:** the OpenAPI description mentioned in [API](05-api.md).

**Tests:** calculations and status changes without a database, then the whole API on a real MySQL (`ApiTest` holds the shared steps): both paths, access by role, simultaneous approvals and check-ins, renewed and expired links. `node infra/flow-test.mjs` runs both paths through Keycloak and the gateway. It leaves test records in the database.

## Differences from the approved documents

Found while building, and already added to the documents:

- Mechanics can read the shop settings, because they need the tax and labor rates.
- The details of a repair order, and the `parts.unavailable` event, list the missing parts.

- `appointment.cancelled` was added, so that the client gets an email when a manager cancels a confirmed visit. The screen still asks the manager to call: change that text when emails work.

## Next steps

1. Build Inventory and Notification, following [Work plan](09-work-plan.md), then replace `SimulatedInventory` (see part 6). `mock-server.ts` holds the exact rules and the answers the screens expect.
2. Connect the frontend:
   - set `GATEWAY` in `core/api.ts` to the gateway address;
   - remove `mockApiInterceptor` from `app.config.ts`;
   - rewrite the inside of `Auth` with `keycloak-angular` (not installed yet) and remove `staff/login.ts`. Give Keycloak a login theme that looks like it;
   - remove `src/app/mock/`, the demo inbox, `DemoApi` and the yellow bar in `app.ts`.
