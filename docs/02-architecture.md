# 2. Architecture

## Overview

```mermaid
flowchart TB
    Browser["Browser: Angular application"]
    GW["API Gateway"]
    KC["Keycloak"]
    WS["Workshop service"]
    INV["Inventory service"]
    BIL["Billing service"]
    NOT["Notification service"]
    MQ{{"RabbitMQ"}}
    WDB[("workshop_db")]
    IDB[("inventory_db")]
    NDB[("notification_db")]
    BDB[("billing_db")]
    Mail["SMTP server (Mailpit locally)"]

    Browser -->|"login of staff and companies"| KC
    Browser -->|"REST"| GW
    EU["Eureka: list of the services"]
    GW -.->|"finds the services"| EU
    WS -.->|"finds Inventory"| EU
    GW --> WS
    GW --> INV
    GW --> BIL
    WS -->|"read part name and price"| INV
    WS <-->|"events"| MQ
    INV <-->|"events"| MQ
    BIL <-->|"events"| MQ
    MQ --> NOT
    WS --> WDB
    INV --> IDB
    BIL --> BDB
    NOT --> NDB
    NOT --> Mail
```

The gateway and all services that expose an API also read Keycloak's public keys to check tokens.

## Components

| Component        | Responsible for                                                                                    | Not responsible for             |
| ---------------- | -------------------------------------------------------------------------------------------------- | ------------------------------- |
| **Gateway**      | Single entry point, routing, first token check, CORS                                               | Business rules                  |
| **Workshop**     | Appointments, fixed-price services, customers and companies, vehicles, repair orders, quotes, settings | Stock levels, invoices          |
| **Inventory**    | Parts, prices, stock, reservations                                                                 | Knowing why a part is needed    |
| **Billing**      | Invoices, their numbers and PDF, monthly invoices, amounts of the dashboard | Repairs in progress, payments   |
| **Notification** | Turning events into emails, keeping a sending log                                                  | Deciding when something happens |
| **Keycloak**     | Accounts of the staff and the companies, passwords, roles, tokens                                  | Client data                     |
| **Eureka**       | List of the running services and their addresses                                                    | Carrying requests or events     |

## Communication rules

1. **The browser only calls the gateway**, plus Keycloak for login.
2. **Services inform each other through RabbitMQ.** The sender does not wait for the result.
3. **There is one direct call between services.** When a part is added to a quote or to a fixed-price service, Workshop asks Inventory for its name and price. The answer is needed immediately, and the price must not come from the browser.
4. **A service never reads another service's database.** Each one has its own MySQL user, limited to its own database.

If Inventory is down, adding a part fails with a clear message. The rest of Workshop keeps working.

If Billing is down, repairs can still be finished. Their invoices are made when it returns.

## Finding the services: Eureka

- Workshop, Inventory, Billing, Notification and the gateway register in Eureka when they start, then say every 10 seconds that they are alive. The diagram only shows who reads the list.
- The gateway (`lb://workshop-service`) and the call from Workshop to Inventory (`http://inventory-service`) use a name. Eureka gives the address.
- A stopped service is marked DOWN at once, and a crashed one leaves the list after about a minute. Its callers answer 503.
- Every service keeps a copy of the list: if Eureka stops, the platform keeps working.

Eureka and RabbitMQ do different jobs. Eureka tells **where** a service is, for a direct call. RabbitMQ **carries the events**, and needs no address of a service.

## Reliable messaging

Saving data and publishing a message are two separate operations, and one can fail without the other. Two small patterns cover this:

- **Outbox (sender):** the event is saved in an `outbox_event` table in the same transaction as the business change. A scheduled task publishes it to RabbitMQ and marks it as sent once the broker confirms.
- **Idempotent consumer (receiver):** each event has a unique `eventId`. The receiver records it in `processed_event`, in the same transaction as its own change, and ignores repeats.

Messages that still fail after three attempts go to a dead-letter queue, where they can be inspected.

An email is not part of a database transaction, so in rare cases a crash could send one twice. This is accepted.

## Structure inside a service

One package per feature, with the same simple layers in each:

```text
controller  ->  service  ->  repository
                   |
                   +->  events (outbox)
```

- Controllers exchange DTOs, never database entities.
- Business rules live in the service layer and the entities.
- Status changes go through one class that holds the allowed transitions.
- Flyway creates and updates the tables. Hibernate only validates them.
- Services share no common library. The few duplicated event classes are cheaper than coupling the services.
