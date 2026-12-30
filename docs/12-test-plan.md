# 12. Test plan

Manual tests in the browser, with the demo data. The automatic checks are in [Deployment](07-deployment.md#checks).

## Features

| Area | What you can do | Details |
|---|---|---|
| Client site | Book one or more fixed-price services, or a diagnosis | [Scope](01-scope.md) |
| Private link | Follow the repair, approve or refuse a quote | [Security](06-security.md) |
| Dashboard | Visits, repairs by stage, amounts invoiced, parts to order | [Frontend](08-frontend.md) |
| Backup | Daily copy of the databases, and restore | [Deployment](07-deployment.md#backups) |
| Appointments | Confirm, reject, cancel, check in, add a walk-in | [Workflow](04-workflow-and-events.md) |
| Repairs | Assign a mechanic, diagnose, quote, repair, hand over | [Workflow](04-workflow-and-events.md) |
| Parts | Receive and correct stock, see its history, reserve automatically | [Data model](03-data-model.md) |
| Companies | Sign in, book, answer quotes, follow repairs, find invoices | [Business clients](14-b2b-and-billing.md) |
| Billing | One invoice per repair, or one a month for a company | [Billing](14-b2b-and-billing.md#billing) |
| Services, customers, invoices, settings | Manage them, search, print an invoice or download its PDF | [Frontend](08-frontend.md) |
| Emails | Client and shop are told about each step | [Event catalogue](04-workflow-and-events.md#event-catalogue) |
| Roles | Mechanic, manager, admin | [API](05-api.md) |
| API page | Read and try every endpoint | [Trying the API](05-api.md#trying-the-api) |

## Before starting

- Start from clean demo data, see [below](#starting-again-with-clean-data). The repair numbers in the tests are those of the demo data, and start with `RO-` and the current year.
- Addresses and accounts are in the [README](../README.md).
- Use a normal window for `leila` and a private window for the mechanics: one browser holds only one session. Same for `leila` and a company.
- Keep the inbox open: http://localhost:8025
- Do the tests in order. Some reuse the same repairs.

## 1. Fixed price, start to finish

| # | Who | Do | Expect |
|---|---|---|---|
| 1 | Client | Choose **Oil change**, press Approve, fill in the form with a new plate | "Check your inbox", then an email with 145.000 TND and a link |
| 2 | `leila` | Appointments: gear, **Confirm** | Status "Confirmed", and an email with the time |
| 3 | `leila` | Gear, **Check in**, choose Sami | A repair opens and becomes "Ready to start" within seconds |
| 4 | `sami` | Open it, **Start the repair**, then **Finish the repair** | Invoice created, "car is ready" email |
| 5 | `leila` | **Hand over the car**, then open the invoice and print it | "Delivered", total 145.000 TND |
| 6 | `leila` | Parts: Engine oil, **Show history** | One unit used, with the repair number |

## 2. Diagnosis and approval

| # | Who | Do | Expect |
|---|---|---|---|
| 7 | `sami` | Open repair 0007, write a diagnosis, add a battery and labor, send the quote | "Waiting for client", quote email to Walid |
| 8 | Client | Open the link in that email, press **Approve** | The repair becomes "Ready to start", and the shop gets an email |
| 9 | `sami` | Open repair 0005, **Take back the quote**, change it, send it again | A second quote email to Mehdi |
| 10 | Client | Open Mehdi's link, press **Refuse** | The repair is refused, and the shop gets an email |

## 3. Missing part

| # | Who | Do | Expect |
|---|---|---|---|
| 11 | `leila` | Open repair 0003 | Red box: timing belt kit missing |
| 12 | `leila` | Parts: Timing belt kit, **Receive**, 1 | The repair becomes "Ready to start" by itself |
| 13 | `leila` | Cancel that repair | The kit is available again |

## 4. Rights and errors

| # | Who | Do | Expect |
|---|---|---|---|
| 14 | Anyone | Sign in with a wrong password | Clear error message |
| 15 | `nour` | Check the menu, then open http://localhost:4200/staff/orders/7 (Sami's repair) | Only Repairs and Parts in the menu, and the repair is not shown |
| 16 | `leila` | Open http://localhost:4200/staff/settings | Sent back to the Dashboard |
| 17 | `karim` | Settings: change the phone number | The new number appears on the client site after a reload |
| 18 | `leila` | Customers: edit Ines's email | New link sent to the new address |
| 19 | `leila` | Appointments: reject Omar's request, cancel Salma's visit | One email each |
| 20 | `leila` | Add a walk-in | It appears as "Confirmed" |

## 5. RabbitMQ failure

| # | Who | Do | Expect |
|---|---|---|---|
| 21 | Terminal | `docker compose stop rabbitmq` | |
| 22 | `leila` | Add a walk-in for **Front brake pads** and check it in | The repair stays at "Checking stock" |
| 23 | Terminal | `docker compose start rabbitmq` | The repair moves to "Ready to start" within a minute |

## 6. API page

| # | Who | Do | Expect |
|---|---|---|---|
| 24 | Anyone | Open http://localhost:8080/api/docs, try `GET /api/public/shop` | 200, with the name of the shop |
| 25 | Anyone | Try `GET /api/workshop/customers` | 401 |
| 26 | `leila` | Authorize with the token of `node infra/token.mjs leila`, try it again | 200, with the customers |
| 27 | `sami` | Log out in the Authorize window, use a token for `sami`, try it again | 403 |

## 7. Dashboard, PDF and low stock

| # | Who | Do | Expect |
|---|---|---|---|
| 28 | `leila` | Sign in | The Dashboard opens first |
| 29 | `leila` | Compare "Repairs in the shop", then press **To collect** | Repairs opens with that filter, and the same number of rows |
| 30 | `leila` | Invoices: gear, **Download PDF** | A file named after the invoice, with the amounts of the screen |
| 31 | `leila` | Parts: Coolant, **Correct stock**, a difference that leaves 3 | Email "Low stock: Coolant, 5 L" to the shop |
| 32 | `leila` | Correct it by -1 | No second email |
| 33 | `leila` | Open the link of the email | Parts opens on the low stock only, with Coolant |
| 34 | `leila` | Correct the stock back | Coolant leaves "Parts to order" of the Dashboard |
| 35 | `sami` | Open http://localhost:4200/staff/dashboard | Sent back to Repairs |

## 8. Backup and restore

| # | Do | Expect |
|---|---|---|
| 36 | `scripts\backup-now.bat` | One more file in `backups` |
| 37 | As `leila`, change the phone of a client. Then `scripts\restore-backup.bat`, with the file of test 36 | After about two minutes, the old phone is back |
| 38 | `scripts\restore-backup.bat`, answer anything but RESTORE | "Nothing was changed" |

## 9. Companies

Repairs 0008 to 0010 are those of the demo data. Use the number shown on the screen if you did other tests before.

| # | Who | Do | Expect |
|---|---|---|---|
| 39 | `ines` | Client site, **Company sign-in** at the bottom | Portal of Carthage Livraison, its name at the top |
| 40 | `ines` | Open the quote to approve, press **Approve** | "Ready to start". As `leila`, the history of the repair shows Ines Mejri |
| 41 | `ines` | **Book a visit**, choose a Berlingo, then **Diagnosis**, and describe a problem | The visit is in "Next visits". `leila` sees it in Appointments, with the company |
| 42 | `leila` | Confirm that visit, then check it in | The company is already chosen |
| 43 | `youssef` | Copy the address of a repair of `ines`, open it as `youssef` | Not found |
| 44 | `ines` | Open http://localhost:4200/staff | Sent back to the portal |
| 45 | `leila` | Customers: **Add a company** | It is in the list, with its company number |

## 10. Billing

| # | Who | Do | Expect |
|---|---|---|---|
| 46 | Terminal | `scripts\stop-service.bat billing-service` | |
| 47 | `sami` | Finish a repair | It works. The page says that the invoice cannot be shown |
| 48 | Terminal | `scripts\start-service.bat billing-service` | The invoice appears by itself, only once |
| 49 | `leila` | Customers: Medina Taxi, gear, **Invoicing** | "One per month" |
| 50 | `leila` | Open the finished repair of Medina Taxi | "This repair will be on the monthly invoice" |
| 51 | Terminal | `scripts\demo-month-end.bat`, then wait three minutes | Email "Your invoice for" the month before |
| 52 | `youssef` | Invoices: open it, **Download PDF** | One invoice for the month, with the repairs listed one by one |

## 11. Eureka

| # | Who | Do | Expect |
|---|---|---|---|
| 53 | Anyone | Open http://localhost:8761 | Five services, all `UP` |
| 54 | Terminal | `scripts\stop-service.bat inventory-service`, reload the page | `INVENTORY-SERVICE` is `DOWN`, then disappears after about a minute |
| 55 | `leila` | Open Parts | A message says that the server cannot be reached. Repairs still work |
| 56 | Terminal | `scripts\start-service.bat inventory-service` | `UP` again, and Parts works |
| 57 | Terminal | `scripts\stop-service.bat eureka-server` | The site still works. Then start it again |

## Starting again with clean data

From the project folder. The first command **erases all data** of the platform, and the second takes about two minutes.

```text
docker compose down -v
docker compose up -d
node infra/demo-data.mjs
```
