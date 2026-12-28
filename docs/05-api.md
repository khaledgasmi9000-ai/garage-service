# 5. API

Every URL below is called through the gateway at `http://localhost:8080`.

## Gateway routes

| Path | Goes to | Token required |
|---|---|---|
| `/api/public/**` | Workshop | No |
| `/api/workshop/**` | Workshop | Yes |
| `/api/inventory/**` | Inventory | Yes |
| `/api/docs` | The gateway itself: [description of the API](#trying-the-api) | No |

Notification has no API. Anything else returns 404.

## Public

| Method and path | Purpose |
|---|---|
| `GET /api/public/shop` | Shop name, address and phone |
| `GET /api/public/services` | Fixed-price services with their prices |
| `POST /api/public/appointments` | Send the booking form. `type` is `FIXED_PRICE` with one or more `serviceIds`, or `DIAGNOSIS` with a `problem` |
| `GET /api/public/tracking/{token}` | Status, vehicle, quote and invoice total |
| `POST /api/public/tracking/{token}/quote/approve` | Approve the quote. Body: `revision` |
| `POST /api/public/tracking/{token}/quote/refuse` | Refuse the quote. Body: `revision`, `reason` (optional) |

The browser sends only the service ids. The price is always read from the database.

The booking response does not contain the tracking link. It is only sent by email, which also proves the address is right.

## Workshop

`MANAGER` below always includes `ADMIN`.

| Method and path | Purpose | Roles |
|---|---|---|
| `GET /api/workshop/me` | Current user. Creates or updates their `staff_member` record | All staff |
| `GET /api/workshop/dashboard` | Visits to confirm and expected today, open repairs by status, amounts invoiced in the last six months | MANAGER |
| `GET /api/workshop/staff?role=MECHANIC` | Mechanics available for assignment. A mechanic appears after their first sign-in | MANAGER |
| `GET /api/workshop/appointments` | List, filtered with `from` and `to`. Visits needing an action come first, then the others, latest first | MANAGER |
| `POST /api/workshop/appointments` | Create a walk-in | MANAGER |
| `POST /api/workshop/appointments/{id}/confirm` | Set the final time | MANAGER |
| `POST /api/workshop/appointments/{id}/reject` | Reject the request | MANAGER |
| `POST /api/workshop/appointments/{id}/cancel` | Cancel a confirmed visit | MANAGER |
| `POST /api/workshop/appointments/{id}/check-in` | Link customer and vehicle, open the repair order | MANAGER |
| `GET /api/workshop/services` | Fixed-price services, including inactive ones | MANAGER |
| `POST /api/workshop/services` | Create a service with its parts | MANAGER |
| `PUT /api/workshop/services/{id}` | Change or deactivate a service | MANAGER |
| `GET /api/workshop/customers?search=` | Find a customer | MANAGER |
| `GET /api/workshop/customers/{id}` | Customer with vehicles and past repairs | MANAGER |
| `PUT /api/workshop/customers/{id}` | Correct the name, phone or email. A new email renews the private links of open repairs | MANAGER |
| `GET /api/workshop/repair-orders` | List, filtered with `search` (order or plate number) and `status` (comma-separated). A mechanic only gets their own | All staff |
| `GET /api/workshop/repair-orders/{id}` | Details, status history and missing parts | MANAGER, assigned MECHANIC |
| `PUT /api/workshop/repair-orders/{id}/mechanic` | Assign or reassign | MANAGER |
| `POST /api/workshop/repair-orders/{id}/diagnosis` | Submit the diagnosis with parts and labor | Assigned MECHANIC |
| `PUT /api/workshop/repair-orders/{id}/quote` | Change the quote lines | Assigned MECHANIC, MANAGER |
| `POST /api/workshop/repair-orders/{id}/quote/send` | Send the quote to the client | Assigned MECHANIC, MANAGER |
| `POST /api/workshop/repair-orders/{id}/quote/revise` | Take back a sent quote | Assigned MECHANIC, MANAGER |
| `POST /api/workshop/repair-orders/{id}/start` | Start the repair | Assigned MECHANIC |
| `POST /api/workshop/repair-orders/{id}/complete` | Finish and create the invoice | Assigned MECHANIC |
| `POST /api/workshop/repair-orders/{id}/deliver` | Hand over the car | MANAGER |
| `POST /api/workshop/repair-orders/{id}/cancel` | Cancel the order | MANAGER |
| `GET /api/workshop/invoices` | List, filtered with `search` (invoice number, client or plate), `from` and `to` | MANAGER |
| `GET /api/workshop/invoices/{id}` | Invoice details | MANAGER, assigned MECHANIC |
| `GET /api/workshop/invoices/{id}/pdf` | The invoice as a PDF file | MANAGER, assigned MECHANIC |
| `GET /api/workshop/settings` | Shop settings. Mechanics need the tax and labor rates to write a quote | All staff |
| `PUT /api/workshop/settings` | Change the settings | ADMIN |

## Inventory

| Method and path | Purpose | Roles |
|---|---|---|
| `GET /api/inventory/parts?search=` | Search parts, with available stock. `low=true` keeps the parts to order | All staff |
| `GET /api/inventory/parts/{id}` | One part. Also called by Workshop | All staff |
| `POST /api/inventory/parts` | Create a part | MANAGER |
| `PUT /api/inventory/parts/{id}` | Change a part or deactivate it | MANAGER |
| `POST /api/inventory/parts/{id}/receipts` | Record received stock | MANAGER |
| `POST /api/inventory/parts/{id}/adjustments` | Correct the stock, with a reason | MANAGER |
| `GET /api/inventory/parts/{id}/movements` | Stock history | MANAGER |

When Workshop calls Inventory, it passes on the token of the signed-in user.

## Conventions

- **Actions are explicit** (`/approve`, `/start`). The status is never sent by the browser.
- **Lists are paged** with `page` (starting at 0) and `size`. The answer holds `content` and `totalElements`. The server chooses the order.
- **Dates** use ISO 8601 in UTC.
- **Errors** use the standard Problem Details format:

```json
{
  "type": "about:blank",
  "title": "Invalid status change",
  "status": 409,
  "detail": "The repair cannot start while parts are missing.",
  "code": "ORDER_INVALID_TRANSITION"
}
```

| Code | Meaning |
|---|---|
| 400 | Invalid fields |
| 401 | Missing or expired token |
| 403 | Role not allowed |
| 404 | Not found, including an unknown tracking token |
| 409 | Not possible in the current status, or changed by someone else |
| 429 | Too many booking requests from one address |
| 503 | A service cannot be reached |

## Trying the API

The page http://localhost:8080/api/docs describes every endpoint (OpenAPI, shown with Swagger UI). Choose Workshop or Inventory at the top, open an endpoint, press **Try it out**, then **Execute**. It works on the real data.

Endpoints with a lock need a token:

1. Run `node infra/token.mjs leila`, with the name of any demo account.
2. Press **Authorize**, paste the token, and press Authorize again. It lasts 5 minutes.

The descriptions alone, for other tools: `/api/docs/workshop` and `/api/docs/inventory`.

The page is written from the code of the services, roles included. For an endpoint open to a mechanic, it also says when that mechanic must be the assigned one. `API_DOCS=false` in `.env` turns it off.
