# 4. Workflow and events

## Appointment statuses

```mermaid
stateDiagram-v2
    [*] --> REQUESTED
    REQUESTED --> CONFIRMED : manager sets the time
    REQUESTED --> REJECTED : manager
    CONFIRMED --> CHECKED_IN : vehicle arrives
    CONFIRMED --> CANCELLED : manager
    CHECKED_IN --> [*]
    REJECTED --> [*]
    CANCELLED --> [*]
```

For a fixed-price service, the email sent at `REQUESTED` already contains the quote. Check-in creates the repair order. A walk-in appointment starts directly in `CONFIRMED`.

## Repair order statuses

```mermaid
stateDiagram-v2
    [*] --> RECEIVED : check-in, diagnosis
    [*] --> APPROVED : check-in, fixed price with parts
    [*] --> READY_FOR_REPAIR : check-in, fixed price without parts
    RECEIVED --> DIAGNOSED : mechanic submits diagnosis
    DIAGNOSED --> AWAITING_APPROVAL : mechanic sends quote
    AWAITING_APPROVAL --> DIAGNOSED : quote taken back
    AWAITING_APPROVAL --> REFUSED : client refuses
    AWAITING_APPROVAL --> APPROVED : client approves, parts needed
    AWAITING_APPROVAL --> READY_FOR_REPAIR : client approves, labor only
    APPROVED --> READY_FOR_REPAIR : parts reserved
    APPROVED --> WAITING_PARTS : parts missing
    WAITING_PARTS --> READY_FOR_REPAIR : stock received
    READY_FOR_REPAIR --> IN_PROGRESS : mechanic starts
    IN_PROGRESS --> COMPLETED : mechanic finishes
    COMPLETED --> DELIVERED : car collected
    REFUSED --> [*]
    DELIVERED --> [*]
```

A manager can also move an order to `CANCELLED` from any status before `IN_PROGRESS`, except `REFUSED`. It is left out of the diagram to keep it readable.

A fixed-price order skips the diagnosis and approval steps, because the client accepted the price when booking.

`READY_FOR_REPAIR` was added to the first draft. Without it, a mechanic could not tell "approved, stock not checked yet" from "parts are set aside, you can start".

### Rules

- Only the assigned mechanic can submit the diagnosis, start or finish the repair. A manager can reassign the order.
- The assigned mechanic writes and sends the quote. A manager can do it too, for example if the mechanic is absent.
- A diagnosis quote can only be edited in `DIAGNOSED`, and needs at least one line to be sent.
- The client approves a precise quote **revision**. If it was changed in the meantime, the client must reload the page.
- Completing the repair publishes `repair.completed`. Billing then makes the invoice from the quote, a moment later, or keeps the repair for the [monthly invoice](14-b2b-and-billing.md#monthly-invoice) of a company.
- `DELIVERED` only records that the car was collected. Payment is not tracked.

## Main path: diagnosis

A fixed-price service follows the same path, without the diagnosis and approval steps: `parts.requested` is sent at check-in.

```mermaid
sequenceDiagram
    actor C as Client
    actor S as Staff
    participant W as Workshop
    participant Q as RabbitMQ
    participant I as Inventory
    participant B as Billing
    participant N as Notification

    C->>W: Booking form
    W->>Q: appointment.requested
    Q->>N: Email with tracking link
    S->>W: Confirm, check in, diagnose, send quote
    W->>Q: quote.sent
    Q->>N: Email with quote link
    C->>W: Approve quote
    W->>Q: quote.approved
    Q->>N: Email to the shop
    W->>Q: parts.requested
    Q->>I: Reserve parts
    alt Everything in stock
        I->>Q: parts.reserved
    else Something missing
        I->>Q: parts.unavailable
        Q->>W: Status WAITING_PARTS
        S->>I: Record received stock
        I->>Q: parts.reserved
    end
    Q->>W: Status READY_FOR_REPAIR
    S->>W: Start, then finish the repair
    W->>Q: repair.completed
    Q->>I: Consume reserved parts
    Q->>B: Create the invoice
    Q->>N: Email: car is ready
```

## Event catalogue

All events go through one topic exchange, `garage.events`. The event name is the routing key.

| Event | Sender | Inventory does | Workshop does | Notification does |
|---|---|---|---|---|
| `appointment.requested` | Workshop | | | Emails the client the tracking link, with the quote for a fixed-price service |
| `appointment.confirmed` | Workshop | | | Emails the client the final time |
| `appointment.rejected` | Workshop | | | Emails the client |
| `appointment.cancelled` | Workshop | | | Emails the client that the confirmed visit is cancelled |
| `tracking.link-renewed` | Workshop | | | Emails the client the new link, after a manager changed their email |
| `quote.sent` | Workshop | | | Emails the client the quote link |
| `quote.approved` | Workshop | | | Emails the shop |
| `quote.refused` | Workshop | | | Emails the shop |
| `parts.requested` | Workshop | Reserves the parts | | |
| `parts.reserved` | Inventory | | Moves to `READY_FOR_REPAIR` | |
| `parts.unavailable` | Inventory | | Moves to `WAITING_PARTS` | Emails the shop |
| `repair.completed` | Workshop | Consumes the reservation | | Emails the client that the car is ready |
| `order.cancelled` | Workshop | Releases the reservation | | Emails the client |
| `stock.low` | Inventory | | | Emails the shop the parts to order |
| `client.updated` | Workshop | | | |
| `shop.updated` | Workshop | | | |
| `invoice.issued` | Billing | | | Emails a company its monthly invoice |

Billing receives three of them: `repair.completed` (makes the invoice), `client.updated` (details of a company) and `shop.updated` (settings of the shop).

| Queue | Receives |
|---|---|
| `inventory.events` | `parts.requested`, `repair.completed`, `order.cancelled` |
| `workshop.events` | `parts.reserved`, `parts.unavailable` |
| `billing.events` | `repair.completed`, `client.updated`, `shop.updated` |
| `notification.events` | Every event except `parts.requested`, `parts.reserved`, `client.updated` and `shop.updated` |

Each queue has its own dead-letter queue, named with a `.dlq` suffix, and one consumer, which keeps events in order.

## Message format

```json
{
  "eventId": "5b0c7a52-6f0e-4d8e-9a53-2f1f0a7c1d11",
  "type": "parts.requested",
  "occurredAt": "2027-01-04T09:30:00Z",
  "payload": {
    "repairOrderId": 42,
    "orderNumber": "RO-2027-0042",
    "parts": [
      { "partId": 7, "quantity": 2 }
    ]
  }
}
```

`parts.unavailable` lists the missing parts with their names, so that Workshop can show them. It is sent again only when that list changes, with `first` set to false: the screen is updated, but the shop gets one email per order.

`stock.low` is sent once, when the available quantity of a part goes from above its limit to the limit or below, after a reservation or a correction. It is sent again only if the part was above its limit in between. The parts of one repair are in one event.

Events carry what the receivers need, so Notification never has to call another service.

## Special cases

| Case | Behaviour |
|---|---|
| The same event arrives twice | The second one is ignored, thanks to `eventId` |
| `parts.reserved` arrives after a cancellation | Workshop ignores it. Inventory releases the parts when it handles `order.cancelled` |
| No parts are needed | `parts.requested` is not sent and Workshop goes straight to `READY_FOR_REPAIR` |
| Billing is stopped when a repair is finished | The event waits in `billing.events`. The invoice is made when Billing returns |
| RabbitMQ is down | Events wait in the outbox and are sent when it returns |
| The client clicks "approve" twice | The second request gets a 409 response and the page shows the current status |
