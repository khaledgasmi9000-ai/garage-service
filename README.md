# Garage Platform

A web platform for a vehicle repair shop. It follows a car from the booking request to the invoice.

> **Status:** works from the booking form to the invoice, in the browser, with stock, emails and accounts for companies. The demo still has to be rehearsed. See the [handover notes](docs/11-handover.md).

- **Clients** book a fixed-price service or a diagnosis on a public page, then follow the repair through a private link.
- **Staff** (mechanics, managers, admin) sign in to handle appointments, repairs, parts and invoices.
- **Companies** sign in to book for their vehicles, answer quotes and find their invoices.
- **One installation serves one shop.** Each customer of the product gets its own deployment and data.

## Technology

| Need | Choice |
|---|---|
| Backend | Java 21, Spring Boot 4.2.1 |
| Gateway | Spring Cloud Gateway (Spring Cloud 2026.0.1) |
| Frontend | Angular 22 |
| Database | MySQL 8.4 |
| Messaging | RabbitMQ 4.3 |
| Security | Keycloak 26.8, JWT, roles |
| Deployment | Docker Compose |
| Test inbox | Mailpit 1.35 (catches emails locally) |

## Documents

Read them in this order. If time is short, review 1, 4 and 10 first: they hold the choices that are costly to change.

| # | Document | Question it answers |
|---|---|---|
| 1 | [Scope](docs/01-scope.md) | What are we building, and what are we leaving out? |
| 2 | [Architecture](docs/02-architecture.md) | Which services exist, and how do they talk? |
| 3 | [Data model](docs/03-data-model.md) | What does each service store? |
| 4 | [Workflow and events](docs/04-workflow-and-events.md) | How does a repair move forward? |
| 5 | [API](docs/05-api.md) | Which endpoints exist, and who may call them? |
| 6 | [Security](docs/06-security.md) | How do login, roles and private links work? |
| 7 | [Deployment](docs/07-deployment.md) | What must be installed, and how does it run? |
| 8 | [Frontend](docs/08-frontend.md) | Which screens are needed? |
| 9 | [Work plan](docs/09-work-plan.md) | What gets done when, within 48 hours? |
| 10 | [Decisions](docs/10-decisions.md) | What was chosen, why, and what is still open? |
| 11 | [Handover notes](docs/11-handover.md) | What is built, why, and what comes next? |
| 12 | [Test plan](docs/12-test-plan.md) | How do I try every feature by hand? |
| 13 | [The `.env` file](docs/13-environment-file.md) | Which passwords and settings must I fill in? |
| 14 | [Business clients and Billing](docs/14-b2b-and-billing.md) | How do company accounts and the monthly invoice work? |

## Start

Needs Docker, and Node.js for the scripts. Details in [Deployment](docs/07-deployment.md) and [The `.env` file](docs/13-environment-file.md).

```text
copy .env.example .env          (then fill in the values)
docker compose up -d --build
node infra/smoke-test.mjs       (checks sign-in and access)
node infra/demo-data.mjs        (optional: invented parts, visits and repairs)
```

| Address | What |
|---|---|
| http://localhost:4200 | Client site. The staff area is under `/staff`, the one of the companies under `/business` |
| http://localhost:8080/api/docs | Description of the API, to read and try |
| http://localhost:8025 | Every email the platform sends |
| http://localhost:8761 | Eureka: the services that run |
| http://localhost:15672 | RabbitMQ console, user `garage` |
| http://localhost:8180 | Keycloak console, user `admin` |

On Windows, the `.bat` files of `scripts` do all this with a double-click: see [Shortcuts](docs/07-deployment.md#shortcuts-for-windows).

Demo accounts: `sami` and `nour` (mechanics), `leila` (manager), `karim` (admin), `ines` and `youssef` (companies). Their password is `DEMO_PASSWORD` in `.env`.

## Repository layout

```text
garage-platform/
  docs/                    architecture documents
  backend/
    gateway/               Spring Cloud Gateway
    workshop-service/      appointments, repairs, quotes, companies
    eureka-server/         list of the running services
    billing-service/       invoices, monthly invoices, PDF
    inventory-service/     parts, stock, reservations
    notification-service/  emails
  frontend/                Angular application
  infra/
    keycloak/              realm definition: roles, client, demo users
    keycloak-theme/        look of the sign-in page
    mysql/                 database and user creation
    smoke-test.mjs         checks sign-in and access on a running installation
    token.mjs              prints a token to try the API page
    demo-data.mjs          fills an empty installation with invented data
    demo-companies.mjs     adds two companies and their accounts
    demo-month-end.mjs     plays the end of a month for one of them
    move-invoices.mjs      updates an installation made before Billing
    flow-test.mjs          runs both kinds of repair on it, for development
  scripts/                 shortcuts for Windows: start, stop, logs, token...
  docker-compose.yml
  .env.example             variable names, without real secrets
```
