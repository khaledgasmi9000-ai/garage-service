# 6. Security

## Three kinds of access

| Who | How | Access to |
|---|---|---|
| Staff | Keycloak login, JWT | What their role allows |
| Company | Keycloak login, JWT with its customer number | Its own visits, repairs and invoices |
| Client | Private link with a random token | One appointment and its repair |

## Staff login

```mermaid
sequenceDiagram
    actor U as Staff member
    participant A as Angular
    participant K as Keycloak
    participant G as Gateway
    participant S as Service

    U->>A: Open the staff area
    A->>K: Redirect to login (PKCE)
    U->>K: Username and password
    K->>A: Access token and refresh token
    A->>G: Request with the access token
    G->>G: Check signature, issuer, expiry
    G->>S: Forward request and token
    S->>S: Check the token again, then the role
    S->>A: Response, through the gateway
```

- Our application never sees a password. The sign-in page belongs to Keycloak, with a theme in the colours of the application (`infra/keycloak-theme`).
- Tokens stay in memory, not in `localStorage`, where a script injection could read them. After a page reload, Keycloak recognises its session and sends the user straight back.
- The website sends a Content Security Policy: only its own scripts run, and the page only talks to the gateway and Keycloak.
- **Services check the token again.** The gateway is not the only barrier, and only the service knows, for example, which mechanic is assigned.

## Keycloak setup

| Item | Value |
|---|---|
| Realm | `garage` |
| Client | `garage-web`: public, authorization code flow with PKCE |
| Realm roles | `MECHANIC`, `MANAGER`, `ADMIN`, `BUSINESS` |
| Composite role | `ADMIN` includes `MANAGER` |
| Self-registration | Disabled |
| Access token lifetime | 5 minutes |
| Token audience | `garage-api`, checked by every service |

Spring reads the roles from the `realm_access.roles` claim and turns them into `ROLE_...` authorities.

The realm is defined in a file under `infra/keycloak/` and imported on first start, so nobody has to configure it by hand.

### Known trap: the issuer address

The browser reaches Keycloak at `http://localhost:8180`, but inside Docker, `localhost` means the container itself. If this is not handled, valid tokens are rejected.

- Keycloak always announces `http://localhost:8180` as the issuer.
- Services expect that issuer, but download the public keys from `http://keycloak:8080`, the internal Docker address.

## Company accounts

- The role is `BUSINESS`, never combined with a staff role. Every staff address refuses it.
- The attribute `customer_id` of the account says which company it belongs to. Keycloak copies it into the token. Only an administrator can change it: the user profile of the realm says so.
- The company always comes from the token, never from the address or the body of a request. A document of another company answers 404, as if it did not exist.
- A token without a valid company number is refused with 403, in Workshop and in Billing.
- **A wrong number typed in Keycloak opens another company.** Check the company name at the top of the portal at the first sign-in.
- A disabled account can still read for up to 5 minutes, the lifetime of a token.

To give access to a company:

1. As a manager, open Customers, then **Add a company**, or edit an existing client. Note the company number shown in its window.
2. In the Keycloak console, realm `garage`, create a user with that number in **Company number**, and set a password.
3. Give that user the role `BUSINESS`.

## Client tracking link

- The token holds 256 random bits, so it cannot be guessed.
- It gives access to one appointment only and shows no other customer data.
- Opening the link never changes anything. Email scanners open links automatically, so approval needs a button and a `POST` request.
- It stops working 30 days after the order is closed.
- It is replaced when a manager corrects the client's email, because the old one may have reached a stranger.
- It must not appear in application logs or in links to other sites (`Referrer-Policy: no-referrer`). For this reason, the web server of the frontend keeps no access log.

**Accepted for version 1:** anyone who has the link can approve the quote, and the token is stored unencrypted in the database. Before commercial use, consider an SMS code for approval and storing only a hash.

## Public booking form

- Server-side validation and length limits on every field
- A hidden field that only bots fill in
- At most 5 requests per 10 minutes for one IP address, counted in memory (`BOOKING_LIMIT`). The address is the last value of `X-Forwarded-For`, added by the gateway: what the caller sends is ignored. Behind another proxy, every client would share one address, so the limit must then move to that proxy
- Text entered by visitors is always displayed as text, never as HTML, including in emails

## Eureka

Its page and its list have no password. In Docker, port 8761 is only open for this machine. Never open it to the internet: anybody who reaches it could register a false service, which would then receive the tokens of the users.

## Secrets

- Passwords live in `.env`, which is ignored by Git. `.env.example` lists only the names.
- Demo accounts are for local use and must not exist in a real installation.

## Before a real installation

HTTPS everywhere, the API page off (`API_DOCS=false`), new passwords, no demo users, Keycloak in production mode, the daily backups on another disk, only the reverse proxy exposed to the internet, and a check of local rules on personal data and invoicing.
