# 8. Frontend

One Angular 22 application with three areas: a public one without login, one for the staff and one for companies, both behind Keycloak.

## Screens

| Path | Screen | Access |
|---|---|---|
| `/` | Shop presentation and choice of services. "Approve" opens the booking form in a modal | Public |
| `/booking-sent` | "Check your inbox" confirmation | Public |
| `/track/:token` | Repair progress, quote, approve or refuse | Public, with link |
| `/staff` | Sends each role to its first screen | Staff |
| `/staff/dashboard` | First screen of a manager: visits, repairs by stage, amounts invoiced, parts to order. Refreshed every 30 seconds | MANAGER |
| `/staff/appointments` | Table of all visits with their status, filtered by dates. Confirm, check in, add walk-ins | MANAGER |
| `/sign-in-error` | The account has no role, or the server does not answer | Public |
| `/staff/orders` | One table, with a search field and a status list. A mechanic sees only their own | Staff |
| `/staff/orders/:id` | Diagnosis, quote, history and the next possible action | MANAGER, assigned MECHANIC |
| `/staff/parts` | Parts, available stock, receipts | MANAGER; MECHANIC read-only |
| `/staff/services` | Fixed-price services, their prices and parts. Editing opens a modal | MANAGER |
| `/staff/customers` | Customer list. A click opens contact details, vehicles and past repairs in a modal. The contact details can be edited. Companies are added here, with one invoice per repair or per month | MANAGER |
| `/staff/invoices` | Issued invoices, with search and dates | MANAGER |
| `/staff/invoices/:id` | Invoice, to print or to download as a PDF | MANAGER, assigned MECHANIC |
| `/staff/settings` | Shop settings | ADMIN |
| `/business` | Quotes to approve, repairs in progress, next visits. "Book a visit" opens a modal | BUSINESS |
| `/business/repairs`, `/business/repairs/:id` | Repairs of the company, and the progress and quote of one | BUSINESS |
| `/business/invoices`, `/business/invoices/:id` | Invoices of the company, same screens as the staff | BUSINESS |

`/staff/orders/:id` is the most important screen. It shows only the actions allowed for the current status and role, so the user always knows what to do next.

## Technical choices

- **Standalone components and signals**, the current Angular style. No NgRx: the application does not need it.
- **Angular Material** for forms, tables and dialogs, to save time.
- **`keycloak-angular` 22 with `keycloak-js` 26** for login, token refresh and adding the token to requests.
- **The token is only added to gateway requests**, never to `/api/public` or other sites.
- **Route guards hide screens by role.** This is for comfort only. The services enforce the real rules.
- **Status updates:** the tracking and order pages refresh every 10 seconds while visible. WebSockets are not worth the time here.
- **Language:** English in version 1, with texts kept out of the business logic so that French can be added.
- **The public area must work well on a phone.** Staff screens target a computer or tablet.

## Rules for all tables

The Appointments page is the reference.

**Row actions** (`shared/row-actions.ts`). When rows have actions, the last column holds one button:

- one possible action: a button with the icon of that action, for example a pencil for edit or an eye for view;
- several possible actions: a gear that opens a menu, with an icon and a label for each action.

**Search in two stages** (`tableSearch` in `core/ui.ts`, `shared/search-bar.ts`):

| Stage | Filters | Table | Button |
|---|---|---|---|
| 1 | Locked, showing the search behind the rows | Filled | "New Search" |
| 2 | Reset to their defaults and open | Empty | "Search": calls the API, then back to stage 1 |

**Pages** (`shared/pager.ts`): 10 rows per page (`PAGE_SIZE` in `core/api.ts`), with the number of rows and Previous / Next buttons below the table. A new search starts at the first page.

A page opens in stage 1 with its default filters, or with those of the link that opened it: `/staff/orders?stage=To collect`, `/staff/parts?low=true`. The automatic refresh stops during stage 2.

## Folder structure

```text
src/app/
  core/       login, HTTP, error handling, guards
  shared/     status badge, confirmation dialog, amount display
  public/     booking, tracking
  staff/      appointments, orders, parts, services, customers, settings
  business/   portal of the companies
  billing/    invoices, shared by the staff and the companies
```
