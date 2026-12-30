# 7. Deployment

## Development machine

Checked on 2026-12-27.

| Requirement | Found | Status |
|---|---|---|
| Java 21 JDK | Microsoft OpenJDK 21.0.12.1 | OK |
| Node.js | 24.21.0, npm 11.19.0 | OK |
| Angular CLI | 22.2.0 | OK |
| Git | 2.55.0 | OK |
| Maven | Not installed | Not needed: each service includes the Maven Wrapper |
| Virtualization | Active | OK |
| Memory | 31.7 GB, 12.6 GB free | OK |
| Disk | C: 31 GB free, D: 389 GB free | Store Docker data on D: |
| WSL 2 and Docker Desktop | Installed on 2026-12-28, data stored on D: | OK |

MySQL 8.4 is installed as a Windows service, but it is stopped and the project does not use it.

### Installing Docker on another machine

1. Open PowerShell **as administrator** and run `wsl --install --no-distribution`.
2. Restart Windows.
3. Run `winget install -e --id Docker.DockerDesktop`.
4. Start Docker Desktop. In **Settings > Resources**, move the disk image location to D:.
5. Check with `docker run --rm hello-world`.

## Containers

| Container | Image | Address on the machine |
|---|---|---|
| `frontend` | Built here (Nginx with the Angular files) | http://localhost:4200 |
| `gateway` | Built here | http://localhost:8080, API page at http://localhost:8080/api/docs |
| `workshop-service` | Built here | Internal only |
| `inventory-service` | Built here | Internal only |
| `billing-service` | Built here | Internal only |
| `eureka-server` | Built here | http://localhost:8761 (list of the services) |
| `notification-service` | Built here | Internal only |
| `keycloak` | `keycloak/keycloak:26.8.4` | http://localhost:8180 |
| `rabbitmq` | `rabbitmq:4.3.9-management` | http://localhost:15672 (console) |
| `mysql` | `mysql:8.4` | localhost:3306 |
| `backup` | `mysql:8.4` | None. Writes in the `backups` folder |
| `mailpit` | `axllent/mailpit:v1.35.1` | http://localhost:8025 (inbox) |

- The project uses the default ports. Keycloak is the exception: its default, 8080, is taken by the gateway, so it uses 8180.
- MySQL uses 3306, so the MySQL84 Windows service must stay stopped while the project runs.
- One MySQL container holds five databases: `workshop_db`, `inventory_db`, `billing_db`, `notification_db` and `keycloak_db`. Each has its own user.

## Starting

```text
copy .env.example .env      (then fill in the values)
docker compose up -d --build
node infra/smoke-test.mjs
node infra/demo-data.mjs    (optional)
```

- [Filling in the `.env` file](13-environment-file.md) explains each value.
- `smoke-test.mjs` checks the result: it signs in with the demo accounts and calls the API through the gateway.
- `demo-data.mjs` fills an empty installation with parts, services, visits, repairs in every status and two companies. It does nothing if parts already exist.

- Health checks make the services wait for MySQL, RabbitMQ, Eureka and Keycloak.
- **The first start takes a few minutes**: Keycloak creates its tables, which took about 2 minutes on the development machine.
- Flyway creates the tables of the services on first start.
- Data survives restarts in Docker volumes. `docker compose down -v` erases it.

## Shortcuts for Windows

The `scripts` folder holds one `.bat` file per command. Double-click it, or run it from a terminal. Where a service or a user is needed, add its name (`scripts\logs.bat gateway`) or choose it in the list.

| File | What it does |
|---|---|
| `start-all`, `stop-all`, `restart-all` | The whole platform. The data is kept, but stopping Mailpit empties the test inbox |
| `status` | Which containers run |
| `start-service`, `stop-service`, `restart-service` | One container |
| `logs` | Follows the log of one container |
| `open-pages` | Opens the pages of the demo in the browser |
| `token` | Copies a token to the clipboard, for the [API page](05-api.md#trying-the-api) |
| `demo-rabbitmq-off`, `demo-rabbitmq-on` | The failure shown in the demo |
| `demo-month-end` | Plays the end of a month for the company Medina Taxi. Its monthly invoice arrives about three minutes later |
| `queues` | Messages waiting in RabbitMQ, dead letters included |
| `check` | Sign-in, roles and refused tokens, on the running platform |
| `reset-data` | **Erases all the data**, then loads the demo data. Asks first |
| `backup-now` | Makes a backup at once |
| `restore-backup` | **Replaces all the data** with those of a backup. Asks first |
| `rebuild-service` | Builds one service again after a change in its code |
| `dev-infra` | Runs only MySQL, RabbitMQ, Keycloak, Eureka and Mailpit in Docker |
| `dev-run` | Runs one service, or the website, from its source code |
| `test-all` | Every automatic test |

## Backups

The `backup` container copies the five databases once a day into one compressed file, such as `backups/garage_2026-12-28_020000.sql.gz`. The accounts are inside, since Keycloak keeps them in MySQL.

| In `.env` | Default | Meaning |
|---|---|---|
| `BACKUP_TIME` | `02:00` | Time of the daily backup, in the time zone of the shop |
| `BACKUP_KEEP` | `14` | Number of files kept. Those made by hand count too |
| `BACKUP_DIR` | `./backups` | Folder of the files. Use another disk, or a synchronized folder, in a real shop |

- If the computer was off at that time, the backup is made at the next start. The first one is made at installation.
- The shop can keep working during a backup.
- A failed backup is tried again every 5 minutes, and never replaces a good one. When the daily backup is missing, `status` shows the container as `unhealthy`, and `logs backup` tells why.
- `restore-backup` stops the services, saves the present state as one more backup, restores the chosen file, then starts everything again. A cut or damaged file is refused.
- `reset-data` and `docker compose down -v` do not erase the backups.
- **The files hold the personal data of the clients and are not encrypted.** Git ignores the default folder. Protect any other folder you choose.
- Not in the backups: `.env` (keep a copy in a safe place), the messages waiting in RabbitMQ, and the test inbox. Before a restore, check with `queues` that nothing is waiting: such a message would be applied to the restored data.

## Updating an installation made before Billing

Invoices were part of Workshop until 2026-12-29. Such an installation needs one command, run once:

```text
node infra/move-invoices.mjs
```

It adds the missing password to `.env`, builds the new version, closes the website, makes a backup, copies the invoices with their numbers, compares both sides, then starts everything. It stops if a number or an amount differs. Running it again changes nothing. `docker compose` refuses to start the new version before that, because of the missing password.

A backup made before the move holds the invoices in `workshop_db`. `restore-backup` recognises it and runs the move again.

**If you ever delete the RabbitMQ volume alone**, start `billing-service` before `workshop-service`. Until its queue exists, a finished repair would never reach it.

## Daily development

Rebuilding containers after every change is slow. Run only the infrastructure in Docker, and the part being changed directly on the machine:

```text
docker compose up -d mysql rabbitmq keycloak eureka-server mailpit
docker compose stop frontend         (before ng serve, which uses the same port)
```

They read the passwords from the same `.env` file. The services then start with `mvnw spring-boot:run`, from their own folder, on ports 8081 (Workshop), 8082 (Inventory), 8083 (Notification) and 8084 (Billing), with the gateway on 8080. Angular runs with `ng serve` on 4200. Stop the container of a service before running it on the machine (`docker compose stop workshop-service`). It registers in Eureka as `localhost`.

Only `gateway` and the infrastructure open a port, and only for this machine (`127.0.0.1`). The gateway container calls the service containers, so run the gateway on the machine too when a service runs there.

### Checks

| Command | Checks |
|---|---|
| `mvnw test`, in each folder of `backend` | Rules, access and messaging, on real MySQL and RabbitMQ containers. Docker must run |
| `npm test -- --watch=false`, in `frontend` | Sign-in and table search |
| `node infra/smoke-test.mjs` | A running installation: sign-in, roles, refused tokens |
| `node infra/flow-test.mjs` | A running installation: both kinds of repair, stock and emails. Leaves test records |

`flow-test.mjs` sends three booking forms. With the normal limit of 5 in 10 minutes, a second run is refused: raise `BOOKING_LIMIT` in `.env` for development.

## Selling to a shop

The addresses `http://localhost:...` in `docker-compose.yml` and in the Keycloak realm are the ones the browser uses. Replace them all with the addresses of the shop.

Each shop gets its own server, `.env` file, database and Keycloak. Name, tax, currency and labor rate are settings, so the code stays identical for all shops.
