# 8. Frontend

One Angular 22 application with two areas: a public one without login, and a staff one behind Keycloak.

## Screens

| Path | Screen | Access |
|---|---|---|
| `/` | Shop presentation, fixed-price services and booking form | Public |
| `/booking-sent` | "Check your inbox" confirmation | Public |
| `/track/:token` | Repair progress, quote, approve or refuse | Public, with link |
| `/staff` | Sends each role to its first screen | Staff |
| `/staff/appointments` | Requests to confirm, today's arrivals, walk-ins | MANAGER |
| `/staff/orders` | Repair orders by status. A mechanic sees only their own | Staff |
| `/staff/orders/:id` | Diagnosis, quote, history and the next possible action | MANAGER, assigned MECHANIC |
| `/staff/parts` | Parts, available stock, receipts | MANAGER; MECHANIC read-only |
| `/staff/services` | Fixed-price services, their prices and parts | MANAGER |
| `/staff/customers` | Customers, vehicles, past repairs | MANAGER |
| `/staff/invoices` | Issued invoices | MANAGER |
| `/staff/invoices/:id` | Printable invoice | MANAGER, assigned MECHANIC |
| `/staff/settings` | Shop settings | ADMIN |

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

## Folder structure

```text
src/app/
  core/       login, HTTP, error handling, guards
  shared/     status badge, confirmation dialog, amount display
  public/     booking, tracking
  staff/      appointments, orders, parts, services, customers, invoices, settings
```
