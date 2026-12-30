# 11. Handover notes

For whoever continues this project, person or agent. Read [Scope](01-scope.md) and [Workflow and events](04-workflow-and-events.md) first: this file only says what was built, why, and what is left.

## Where things stand

| Part | State |
|---|---|
| Architecture documents | Approved on 2026-12-28 |
| Frontend | Connected to the real API and to Keycloak. Design approved on 2026-12-28 |
| Backend | Complete: Workshop, Inventory, Billing, Notification, gateway, Eureka |
| Docker | Everything starts with one command, from empty volumes. Demo data comes from a script |
| API description | At http://localhost:8080/api/docs, written from the code |
| Added after version 1 | API page, dashboard, PDF invoice, low-stock email, daily backup, company accounts, Billing service, monthly invoice |
| Not built | Payments, negotiated prices, a screen to manage the accounts, credit notes |

## Working agreements with the owner

- The frontend design is final. Work happens on the `develop` branch.
- One installation per shop, no payments. Companies have accounts, individual clients do not.
- Commits in this repository use the owner's personal email, already set locally. Commit and push only when the owner asks.
- Update this file at the end of each part.

## Part 1: frontend core

**Built:** `frontend/`, generated with Angular CLI 22.2 (standalone components, SCSS, Vitest), plus Angular Material and the Barlow fonts.

| File | Content |
|---|---|
| `src/app/core/models.ts` | Every type exchanged with the API |
| `src/app/core/api.ts` | One class per service: `PublicApi`, `WorkshopApi`, `InventoryApi` |
| `src/app/core/auth.ts` | Current user, roles, token interceptor, route guards |
| `src/app/core/ui.ts` | Error messages, running an action, loading and refreshing data |

**Decisions**

- Screens only use the API classes and `Auth`.
- Fonts are installed as packages, so no visitor data goes to a font provider.
- Signals hold the screen state. No NgRx.

## Part 2: simulated API (removed)

The first screens ran on an API simulated in the browser, `src/app/mock/`. It was deleted in part 8, once the real services answered the same way. It is still in the Git history, in commit `e7e237f`. The notes of parts 1 to 4 and of the design reviews describe that period: where they mention demo accounts, the demo inbox or the yellow bar, read Keycloak and Mailpit instead.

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
- "Print" uses the browser's print function. The PDF made by the server came in part 13.

## Design

- **Number plates identify the cars** on every screen, drawn like Tunisian plates (`shared/plate.ts`). Other formats are shown as typed.
- **Colours and fonts** are variables at the top of `src/styles.scss`: orange-red for the main action, black for structure, and dark red only for blocked repairs.
- **Status names and colours** are in one table in `shared/status.ts`.

## How to run and check

See [Deployment](07-deployment.md).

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

- When the email changes, each open repair of this client gets a new private link, sent to the new address, and the old link stops working (`CustomerService` in Workshop). Changing only the name or phone keeps the link.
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
| `stock` | `InventoryClient`: name and price of a part. `StockListener`: answers of Inventory |
| `common` | Errors, paging, amounts, document numbers |

**Decisions**

- Two people changing the same order or visit: the second one gets a 409 (`version` column). This does not cover a form left open for a long time: the last save wins.
- Numbers (`RO-2027-0001`, `INV-2027-0001`) restart each year, in the time zone of the shop, without gaps.
- A mechanic who also has the manager role still has to be assigned to start or finish a repair.
- The settings start with neutral values. Demo data is separate, see part 9.
- The form is checked before the role, so a mechanic who sends an invalid form to a manager page gets 400 instead of 403. Nothing is revealed or saved.

**Tests:** calculations and status changes without a database, then the whole API on a real MySQL (`ApiTest` holds the shared steps): both paths, access by role, simultaneous approvals and check-ins, renewed and expired links. `node infra/flow-test.mjs` runs both paths through Keycloak and the gateway. It leaves test records in the database.

## Part 7: Inventory, RabbitMQ and emails (2026-12-28)

**Built:**

| Where | Content |
|---|---|
| `inventory-service`, package `part` | Parts, receipts, corrections, history |
| `inventory-service`, package `reservation` | Reserve, consume and release the parts of an order. `OrderListener` receives the events |
| `notification-service` | `EventListener` receives, `EmailWriter` holds every text, `EmailLog` keeps the result |
| `events/Messaging` in each service | Exchange, queue and dead-letter queue, created at start |
| `events/OutboxPublisher` in Workshop and Inventory | Sends the outbox every half second, oldest first |
| `events/Inbox` in each service | Ignores an event received twice |
| `stock/InventoryClient` in Workshop | The only direct call between services, with the token of the user |

**Decisions**

- An event is marked as sent only when RabbitMQ confirms it **and** a queue has received it. Otherwise it stays in the outbox, and the next ones wait behind it to keep the order.
- Each queue is read one event at a time. An event that fails three times goes to the `.dlq` queue. Nobody is told: look there first when an order stays in `APPROVED`.
- A reservation is always locked before its parts, and parts in id order. The database also refuses a negative stock.
- Receiving stock saves the receipt first, then tries the waiting orders one by one. A problem with one order never cancels the receipt.
- The shop gets one email per order with missing parts, not one per delivery.
- Emails are plain text, so nothing a visitor types can become HTML. Line breaks are removed from subjects.
- The simulated stock moved to the tests of Workshop (`FakeInventory`), which run without the other services.

**Traps met**

- RabbitMQ 4.3 refuses temporary queues that are not exclusive. The tests use a durable one.
- A background task that changes data during a test gives random failures. `ApiTest` slows the publisher down, and the tests call it themselves.

## Part 8: frontend connected (2026-12-28)

**Built:** `core/auth.ts` rewritten with `keycloak-angular`, `core/config.ts`, the `sign-in-error` screen, the frontend container and the Keycloak theme. The simulated API, the demo inbox, the demo sign-in and the yellow bar are gone.

**Decisions**

- The addresses of the gateway and of Keycloak come from `config.js`, written by the container when it starts. The same build therefore runs for any shop.
- Keycloak is only contacted when somebody opens `/staff`. Clients never meet it.
- The first screen of the staff area waits for `/api/workshop/me`, which gives the role and makes a mechanic available for assignment.
- When a session ends, the next request opens the sign-in page, then the same screen. Text being typed is lost.
- If the sign-in itself fails, a page says so. Sending the user back at once could loop for ever.
- "Sign out" also ends the Keycloak session.
- The theme only adds a style sheet, fonts and three texts to the standard Keycloak page. The name at the top is `displayName` in the realm, not the shop name of the settings.
- Staff sign in with their username only, not their email.

**Changes in texts:** cancelling a visit now says that the client gets an email.

## Part 9: demo data and full check (2026-12-28)

**Built:** `infra/demo-data.mjs`, and more checks in `flow-test.mjs`.

**Decisions**

- The documents planned a `demo` profile in the services. A script that calls the API replaced it: the data then follows the real rules in the three databases, the emails exist, and no demo code ships to a shop.
- Only the dates of the older repairs are changed in the database afterwards. The emails and the stock history keep today's date.
- Cars already in the shop are entered as walk-ins, because the public form accepts five requests in 10 minutes. The script uses exactly five: wait 10 minutes before booking from the same computer, or raise `BOOKING_LIMIT`.

**Checked on 2026-12-28, starting from empty volumes:**

- 57 backend tests (Workshop 37, Inventory 8, Notification 6, Gateway 6) and 9 frontend tests pass.
- `smoke-test.mjs` and `flow-test.mjs` pass, emails included.
- In the browser: a wrong password, sign-in and sign-out, the screens of a manager, a booking, a part received that releases a repair, a diagnosis written by a mechanic, the settings of the admin, and the quote approved from the link of the email, at phone size.
- RabbitMQ stopped while a client approved a quote: the events waited, and the repair moved on after the restart.
- Inventory stopped: Workshop keeps working, and adding a part gives a clear message.

**Found and fixed during these checks**

- `docker compose up` returned before the gateway answered, so the next command failed. It now waits.
- The gateway answered 500 when a service was down. It now answers 503 (`ServiceDownFilter`), after 2 seconds at most.
- The action button of Repairs, and the Settings link of the admin, were cut on a screen 1,024 px wide.

**Not checked:** other browsers, screen readers, a real mail server.

## Part 10: API description (2026-12-28)

**Built:** springdoc 3.3.1 in Workshop and Inventory (`ApiDocs.java` in each), Swagger UI in the gateway, `infra/token.mjs`. How to use it: [Trying the API](05-api.md#trying-the-api).

**Decisions**

- Each service describes itself, and the gateway only shows the page. There is still one address, so the browser needs no extra permission.
- The role shown is read from the `@PreAuthorize` rule of the endpoint, so it cannot disagree with it. "Assigned to the repair" is checked inside the services: that text is written by hand in `@Operation`.
- The page is public, because it holds no data and every call still needs its token. A real installation should turn it off: `API_DOCS=false`.
- The page takes a pasted token instead of opening the Keycloak sign-in. Signing in from the page would need another return address in the realm, which is only imported on the first start.
- The hidden field that catches bots is left out of the description.

**Checked on 2026-12-28**

- 63 backend tests pass (Workshop 41, Inventory 9, Notification 6, Gateway 7). Notification did not change and was not run again. One new test fails if an endpoint has no description.
- The 42 endpoints and their roles match [API](05-api.md).
- On the running platform: `smoke-test.mjs`, the page in the browser, and the page turned off (404).

**To know:** a new endpoint needs `@Operation(summary = ...)`, and `@Tag` on its class.

## Part 11: shortcuts (2026-12-28)

**Built:** `scripts/`, one `.bat` file per command. The list is in [Deployment](07-deployment.md#shortcuts-for-windows).

**Decisions**

- Restarting means stopping, then `docker compose up`, and not `docker compose restart`: that one ignores the order, and the services fail until MySQL answers.
- `reset-data` is the only one that erases something. It asks to type `ERASE`.
- No script holds or shows a password.
- Programs of the current folder are called with `.\`: some Windows settings refuse them otherwise.

**Checked on 2026-12-28:** `stop-all`, `restart-all`, `reset-data`, `dev-infra`, `stop-service` and `rebuild-service` as a dry run only. `open-pages` was not run. The others were run for real.

## Part 12: low-stock email (2026-12-28)

**Built:** the `stock.low` event (`PartService.warnIfLow`), its email (`EmailWriter.lowStock`), and the `low` filter of the parts list.

**Decisions**

- "Low" means that the available quantity, without the reserved one, is at the limit or below: the same rule as the yellow mark on the screen (`Part.isLow`). Inactive parts never count.
- The email is sent when the limit is crossed, and not again while the part stays low. Nothing is stored for this: the code compares before and after, while the row is locked.
- A new part starts empty, so it gives no email until it has been above its limit once. Raising the limit of a part sends nothing either: the person doing it sees the result.
- One email for all the parts of a repair, not one per part.

## Part 13: PDF invoice (2026-12-28)

**Built:** `InvoicePdf.java`, `GET /api/workshop/invoices/{id}/pdf`, and "Download PDF" on the invoice and in the list.

**Decisions**

- OpenPDF 3.0.8, drawn in Java. The file is made on request and never stored: an invoice cannot change.
- The name, address and phone of the shop are the current ones, as on the screen. They are not copied into the invoice.
- The DejaVu fonts hold Latin and Arabic letters, for the names of the clients. They come from `jasperreports-fonts`, used only for its font files.
- The number plate is written as text (`187 TU 902`), without the drawing of the screen.
- The website asks for the file with its token, then gives it to the browser. A plain link could not carry the token.

## Part 14: dashboard (2026-12-28)

**Built:** `DashboardController.java`, `staff/dashboard.ts`.

**Decisions**

- It is now the first screen of managers. Mechanics still start on Repairs.
- Workshop does not ask Inventory for the low stock: the page calls both. If Inventory is down, only that block shows an error.
- Repairs are grouped by the stages of the Repairs filter (`STAGES` in `shared/status.ts`), so that a link opens the same rows as the number.
- Months follow the time zone of the shop. The amounts include tax, and only count issued invoices.
- Every bar has its name and its value next to it: no colour or hover is needed to read it.

**Checked on 2026-12-28 for parts 12 to 14**

- 76 backend tests (Workshop 48, Inventory 13, Notification 8, Gateway 7) and 9 frontend tests pass. The gateway did not change and was not run again.
- In Edge: both roles, the links of the dashboard, both downloads, and the dashboard at 1280, 1024 and 390 px. The PDF was read by eye, with an Arabic name.
- The low-stock email is checked by the tests in two halves, the event in Inventory and the email in Notification. The whole chain was not run on the running platform, to leave its data alone: it is test 31 of the [Test plan](12-test-plan.md).

**Also fixed:** the labels of the totals were not aligned on quotes and invoices.

## Part 15: daily backup (2026-12-28)

**Built:** `infra/backup/backup.sh`, the `backup` container, `scripts/backup-now.bat`, `scripts/restore-backup.bat`. How to use them: [Backups](07-deployment.md#backups).

**Decisions**

- No cron. The script looks every 30 seconds whether a backup was made since the last planned time. A computer that is off at night therefore still gets its backup.
- The four databases are read in one transaction, so that a repair and its stock match in the file.
- The script checks the last line of the file, which `mysqldump` writes only when it is complete, before giving it its final name. Old files are removed only after a success.
- It uses the `root` account of MySQL, because a restore creates the databases again. The accounts of the services are not in the file: `infra/mysql/init.sh` creates them, so on a new computer start the platform once, then restore.
- A folder of the computer and not a Docker volume, so that `down -v` does not erase the backups with the data.
- No email on failure. The state of the container shows it.

**Checked on 2026-12-28,** on a separate MySQL, never on the data of the platform: first backup, missed day, 3 files kept, two backups at once, MySQL stopped, cut file refused, and both scripts. A backup of the platform was restored there: the 130 tables had the same checksums. The first real run at 02:00 worked, on 2026-12-29. Not checked: a restore followed by the real services starting.

## Part 16: GitHub and the `.env` guide (2026-12-29)

- The code is in a public GitHub repository, branches `main` and `develop`. Before the first push, the whole history was searched for the generated passwords and for private keys: none.
- [Filling in the `.env` file](13-environment-file.md) explains every value. A new setting must be added there and in `.env.example`.

## Part 17: company accounts (2026-12-29)

**Built:** the `business` package and `V3__companies.sql` in Workshop, the role and the `customer_id` attribute in the realm, `infra/keycloak-admin.mjs`, `infra/demo-companies.mjs`, and `frontend/src/app/business`. The design is in [Business clients and Billing](14-b2b-and-billing.md).

**Decisions**

- Booking is a modal, like on the client site, and not a page of its own.
- The portal shows a repair with the same component as the private link (`shared/repair-view`). What a client must not see (mechanic, missing parts) is therefore left out in one place.
- Only visits not started yet are listed as visits. Once checked in, they are repairs.
- The realm file is only read on the first start. `keycloak-admin.mjs` brings an existing installation to the same state, and can run again without harm.

**Checked:** a user trying to change their own `customer_id` gets an error, and their token keeps the right one. A company opening the documents of another gets 404, and staff addresses answer 403.

## Part 18: Billing service (2026-12-29)

**Built:** `backend/billing-service`, `infra/move-invoices.mjs` with its `.sql`, and `V4__billing.sql` in Workshop. The invoices, their PDF and their tests left Workshop.

**Decisions**

- Billing never calls Workshop. Events bring the lines, the client and the shop settings.
- `shop.updated`, put first in the outbox by `V4__billing.sql`, holds back every other event until the queue of Billing exists. No invoice can be lost at the first start, and Workshop does not have to wait for Billing.
- The email "Your car is ready" shows the total and no longer the invoice number, unknown at that moment.
- The invoice screens are shared by the staff and the companies. Only the address called differs (`BillingApi`).
- The old tables stay in `workshop_db`. Drop them in a later version.

**Checked**

- The six invoices of the platform were moved. The data, the amounts of the dashboard and the text of the PDF files are identical before and after.
- A repair finished while Billing was stopped: the email left, and one invoice was made at the restart.
- On a copy, a damaged move was refused and left nothing behind.

## Part 19: monthly invoice (2026-12-29)

**Built:** `BillingService.invoiceEndedMonths`, `MonthlyInvoices` (at the start, then every hour), the `invoice.issued` event and its email, "Invoicing" on the Customers page, `infra/demo-month-end.mjs`.

**Decisions**

- The mode is offered for companies only.
- One invoice per company, month and tax rate. The amounts are the sums of the quotes, never calculated again.
- A mechanic cannot open a monthly invoice: it also holds the repairs of others.
- `demo-month-end` changes the dates of the waiting repairs of Medina Taxi, only to show the result without waiting for the 1st.

**Checked:** on the running platform, two repairs moved to November, one of them at 23:59 on the 30th: one invoice, with the right sum, email and PDF. A third one, later, gave a second invoice. The tests cover midnight at the end of a month, a change of tax rate and a change of mode.

**Checked for parts 17 to 19:** 97 backend tests (Workshop 52, Billing 16, Inventory 13, Notification 9, Gateway 7) and 10 frontend tests pass.

**Not checked**

- **Restoring a backup with the new `restore-backup`**, for a backup made before Billing or after it. Do test 37 of the [Test plan](12-test-plan.md) before relying on it.
- `demo-data.mjs` from empty volumes, since Billing was added.
- Other browsers than Edge.

## Part 20: Eureka (2026-12-30)

**Built:** `backend/eureka-server`, its client in the four services and the gateway, `EUREKA_URL` and `SERVICE_HOST` in `docker-compose.yml`. How it works: [Architecture](02-architecture.md#finding-the-services-eureka).

**Decisions**

- The gateway and Workshop no longer hold any address of a service. `WORKSHOP_URL`, `INVENTORY_URL` and `BILLING_URL` only remain for the tests of the gateway.
- A service registers with the name of its container, not its IP address, which changes.
- Self-preservation is off. With five services, it would keep stopped ones in the list. The page of Eureka shows a red warning about it: this is expected.
- The tests run without Eureka (`src/test/resources/config/application.yaml`).
- RabbitMQ did not change: events need no address of a service.

**Checked:** 101 backend tests pass (Workshop 54, Billing 16, Inventory 13, Notification 9, Gateway 8, Eureka 1). On the running platform: the five registrations, Inventory stopped (503 with a clear message) then started again, and Eureka stopped (everything still answers) then started again (all registered within 12 seconds).

**Not checked:** two instances of one service at the same time.

## Differences from the approved documents

Found while building, and already added to the documents:

- Mechanics can read the shop settings, because they need the tax and labor rates.
- The details of a repair order, and the `parts.unavailable` event, list the missing parts.

- `appointment.cancelled` was added, so that the client gets an email when a manager cancels a confirmed visit. The screen now says that an email is sent.

## Next steps

1. Rehearse the demo twice, as planned in [Work plan](09-work-plan.md). The [Test plan](12-test-plan.md) lists what to try.
2. Do the restore test (37 of the test plan), never done with the present version.
3. Ask an accountant to confirm the monthly invoice before a real use.
4. Before a real installation, follow the list at the end of [Security](06-security.md).
