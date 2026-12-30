# 10. Decisions

## Decided by the project owner

| Decision | Consequence |
|---|---|
| One installation per shop | No `shop_id`, simpler queries and security |
| Clients have no account in version 1 | Public form, then a private link by email |
| B2B accounts, a Billing service and a monthly invoice, on 2026-12-29 | See [Business clients and Billing](14-b2b-and-billing.md) |
| Every account of a company may approve a quote | The history of the repair shows the person signed in |
| No negotiated prices for companies | Quotes are the same for everybody |
| Two kinds of booking: fixed price or diagnosis | The fixed-price quote is automatic, the diagnosis quote is written by the mechanic |
| Several services in one booking | A list of booked services instead of one, with one quote and one repair order |
| No payment handling | No payment status, and handing over the car does not depend on payment |
| TND and 19% tax | Initial values of the shop settings |
| No other requirement from the professor | No CI/CD or monitoring in version 1. Service discovery was added later |
| 48 hours, one person | Strict scope, see [Work plan](09-work-plan.md) |

## Technical decisions

| Decision | Why | Alternative not chosen |
|---|---|---|
| Four business services | Each has its own data and keeps working when another is stopped | One service per entity: more setup, no benefit |
| Invoices in a separate Billing service, first inside Workshop | A monthly invoice groups several repairs, so it no longer belongs to one | Staying in Workshop: simpler, and the invoice existed as soon as the repair ended |
| No "B2B" service | A company books and follows repairs, which is the work of Workshop | A separate service: would ask Workshop for almost everything |
| One MySQL container, one database per service | Data stays separated with less memory and setup | One container per service |
| Outbox table | No lost event if RabbitMQ is down | Publishing directly: simpler, but can lose events |
| Services found through Eureka, on 2026-12-30 | Asked by the owner: the usual directory of Spring Cloud, with a page that shows what runs | Fixed addresses through Docker Compose, used before: one container less |
| API description written from the code (springdoc) | It cannot fall behind the code | A file written by hand |
| Backups by a small container with `mysqldump` | The same image as the server, one readable script, and it runs even when the Java services are stopped | A Spring scheduled task: needs `mysqldump` and the administrator password in a Java service. Windows Task Scheduler: one more thing to set up on each computer |
| PDF drawn by Billing with OpenPDF | Free licence, no other program to install, and the invoice data is there | Printing the web page on the server: needs a browser in the container |
| Separate Maven projects | Each service builds and deploys alone | Shared parent: couples the services |
| Spring Boot 4.2.1 with Spring Cloud 2026.0.1 | Current versions, built to work together | Older versions: more examples, shorter support |
| Java 21 | Long-term support, already installed | Newer version: nothing needed from it |

## Assumed: please confirm or correct

These are defaults I chose. Each one is easy to change now and harder later.

| # | Question | Default used |
|---|---|---|
| 1 | Does booking a fixed-price service count as accepting its price? | Yes, no second approval is asked |
| 2 | Does a diagnosis quote still need the client's approval before the repair? | Yes |
| 3 | Do displayed fixed prices include tax? | Yes |
| 4 | Is the fixed price the same for every vehicle? | Yes, one price per service |
| 5 | Can a client cancel a visit online? | No, they call the shop |
| 6 | Who sets the final appointment time? | The manager |
| 7 | Which language for the screens? | English, with French possible later |

Questions 1, 2 and 4 matter most, because they affect the workflow and the data model.
