# 9. Work plan

The 48 hours start once these documents are approved and Docker works. The hours below are deadlines, not effort, and leave room for sleep.

| By hour | What must work | How to check |
|---|---|---|
| **6** | Skeleton: all containers start, staff login works | A protected test endpoint answers through the gateway with a token, and returns 401 without one |
| **16** | Workshop API: booking to invoice | Both booking types run through API calls, with the stock reply simulated |
| **22** | Inventory and Notification connected | A missing part blocks an order, receiving stock releases it, emails appear in Mailpit |
| **36** | Angular screens for the full flow | The demo works using only the browser |
| **42** | Tests, demo data, fixes. **No new features after this** | Everything starts from an empty Docker volume |
| **48** | README, diagrams, rehearsed demo | The demo has been rehearsed twice without a problem |

## If we fall behind

Cut in this order. The main flow and the required technologies stay intact.

1. Customer screen
2. Settings screen: values come from the initial data instead
3. Fixed-price services screen: same solution
4. Quote revision after sending
5. Stock adjustments and movement history
6. Request limit on the booking form

Never cut: roles, the two booking types, reservation through RabbitMQ, the "parts missing" case, starting with one command.

## Tests

Only where a mistake would be costly:

| What                                                                          | Type                                           |
| ----------------------------------------------------------------------------- | ---------------------------------------------- |
| Allowed and forbidden status changes                                          | Unit                                           |
| Quote and invoice totals, rounding, price before tax of a fixed-price service | Unit                                           |
| Two orders competing for the last part                                        | Integration with a real MySQL (Testcontainers) |
| The same event received twice                                                 | Integration                                    |
| Access by role, and a mechanic opening someone else's order                   | Web layer                                      |
| Complete demo path                                                            | Manual, with a checklist                       |

## Main risks

| Risk | Response |
|---|---|
| Docker or WSL installation fails | Install **before** the 48 hours start |
| Keycloak and the gateway disagree on token addresses | Solved in the first checkpoint, see [Security](06-security.md#known-trap-the-issuer-address) |
| Spring Boot 4 examples online are rare or outdated | Generate projects from start.spring.io and rely on the official documentation |
| The code works but is hard to explain | At each checkpoint, review the code and explain the flow aloud |

## Questions the professor may ask

- Why RabbitMQ rather than a direct call?
- What happens if a message is lost, or arrives twice?
- What happens if two orders need the last part?
- Why does each service check the token again?
- Why does each service have its own database?

The answers are in documents [2](02-architecture.md), [3](03-data-model.md), [4](04-workflow-and-events.md) and [6](06-security.md).
