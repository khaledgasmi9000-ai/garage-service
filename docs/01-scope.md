# 1. Scope

## Goal

Replace phone calls and paper job sheets. The client always knows the state of the car and approves the cost before work starts. The shop knows who is working on what, and which parts are missing.

## People

| Person | Signs in? | What they do |
|---|---|---|
| Client | No | Books a visit, follows the repair, approves or refuses a quote made after a diagnosis |
| Mechanic | Yes | Writes the diagnosis, prepares and sends the quote, carries out the repair |
| Manager | Yes | Confirms visits, assigns mechanics, manages stock and the list of fixed-price services |
| Admin | Yes | Everything a manager does, plus the shop settings |

Staff accounts are created in the Keycloak console, not in our application.

## Two kinds of booking

| | Fixed-price service | Diagnosis |
|---|---|---|
| **Example** | Oil change, brake pads, yearly maintenance | "There is a noise when I brake" |
| **Price** | Known in advance and shown on the booking page | Unknown until a mechanic has seen the car |
| **Quote** | Sent automatically, right after the booking | Written and sent by the mechanic after the diagnosis |
| **Client approval** | Given by booking at the displayed price | Requested through the private link |
| **Invoice** | Created from the quote when the work is finished | Same |

Several fixed-price services can be booked together. A diagnosis is booked on its own.

If a mechanic finds another problem during a fixed-price service, it becomes a new diagnosis visit.

## Version 1

### Must have

1. Public booking: one or several fixed-price services, or a diagnosis. Then a form with contact details, vehicle, preferred date.
2. Private tracking page, opened from a link sent by email.
3. Staff login with screens that depend on the role.
4. Appointment handling: confirm, reject, check in the vehicle.
5. Fixed-price services: name, price and the parts normally used.
6. Repair orders: assignment, diagnosis, quote, repair, completion.
7. Automatic quote for fixed-price services, and approval or refusal of diagnosis quotes.
8. Parts catalogue, stock entries and automatic reservation.
9. Invoice created on completion and viewable on screen.
10. Emails to the client at each important step.
11. Correction of a client's name, phone or email, by a manager only.

### Added afterwards

1. Invoice as a PDF.
2. Manager dashboard: visits, open repairs by stage, amounts invoiced, parts to order.
3. Low-stock email.
4. Company (B2B) accounts: booking, quotes, repairs and invoices, see [Business clients and Billing](14-b2b-and-billing.md).
5. Monthly invoice for the companies that want one.

### Not in version 1

- Payments of any kind: the application issues the invoice, and the shop collects the money its own way
- SMS, photos, supplier orders
- Several shops in one installation
- A staff management screen
- Additional quotes once a repair has started
- Automatic calculation of free time slots: the client gives a preference, the manager sets the final time

## Success criteria for the demo

1. A visitor books an oil change and immediately receives the quote by email.
2. Another visitor books a diagnosis. A manager confirms it, checks in the car and assigns a mechanic.
3. The mechanic writes the diagnosis and sends the quote.
4. The client approves the quote from the email.
5. A missing part puts the order on hold. Adding stock releases it without any manual step.
6. Completing the repair lowers the stock and creates the invoice.
7. A mechanic is denied access to another mechanic's order.
