# Garage Platform

A web platform for a vehicle repair shop. It follows a car from the booking request to the invoice.

> **Status:** architecture approved on 2026-12-28. The frontend is approved and runs with a simulated API. The backend runs in Docker, and the Workshop API covers the whole path from booking to invoice, with a simulated stock. Inventory, emails and the link with the frontend come next. See the [handover notes](docs/11-handover.md).

- **Clients** book a fixed-price service or a diagnosis on a public page, then follow the repair through a private link.
- **Staff** (mechanics, managers, admin) sign in to handle appointments, repairs, parts and invoices.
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

## Start

Needs Docker, and Node.js for the frontend. Details in [Deployment](docs/07-deployment.md).

```text
copy .env.example .env          (then fill in the values)
docker compose up -d --build
node infra/smoke-test.mjs       (checks sign-in and token checks)

cd frontend
npm install
npx ng serve                    (http://localhost:4200, still with simulated data)
```

## Repository layout

```text
garage-platform/
  docs/                    architecture documents
  backend/
    gateway/               Spring Cloud Gateway
    workshop-service/      appointments, repairs, quotes, invoices
    inventory-service/     parts, stock, reservations
    notification-service/  emails
  frontend/                Angular application
  infra/
    keycloak/              realm definition: roles, client, demo users
    mysql/                 database and user creation
    smoke-test.mjs         checks sign-in and access on a running installation
    flow-test.mjs          runs both kinds of repair on it, for development
  docker-compose.yml
  .env.example             variable names, without real secrets
```
