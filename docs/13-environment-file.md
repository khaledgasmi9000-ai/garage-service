# 13. Filling in the `.env` file

`.env` holds the passwords and the settings of one installation. Git ignores it: **never commit it, and never send it by email or chat.** `.env.example` is its empty model.

## Steps

1. In the project folder, copy the model:

   ```text
   copy .env.example .env
   ```

2. Create the eight passwords of the [first table](#passwords). This command prints them, one per line:

   ```text
   node -e "for (let i = 0; i < 8; i++) console.log(crypto.randomBytes(12).toString('hex'))"
   ```

3. Open `.env` in a text editor and paste one after each of these names. Then choose `DEMO_PASSWORD` yourself. The [other settings](#other-settings) can stay as they are on a development machine.
4. Check the file. No message means that nothing is missing:

   ```text
   docker compose config -q
   ```

5. Start the platform, as described in [Deployment](07-deployment.md#starting).

**Do this before the first start.** The passwords are stored in the databases at that moment, and [changing them later](#changing-a-value-later) takes more work.

## How to write a value

- One `NAME=value` per line, without spaces around `=` and without quotes.
- Only letters and digits in the passwords. For example, Docker reads `ab$cd` as `ab`, and cuts a value at a space followed by `#`.
- A line that starts with `#` is a comment.

## Passwords

All eight are required: without one of them, nothing starts.

| Name | Protects | Do you type it? |
|---|---|---|
| `MYSQL_ROOT_PASSWORD` | The administrator of MySQL, also used by the backups | Only to open MySQL yourself, user `root` |
| `WORKSHOP_DB_PASSWORD` | The database of Workshop | No |
| `INVENTORY_DB_PASSWORD` | The database of Inventory | No |
| `BILLING_DB_PASSWORD` | The database of Billing | No |
| `NOTIFICATION_DB_PASSWORD` | The database of Notification | No |
| `KEYCLOAK_DB_PASSWORD` | The database of Keycloak | No |
| `RABBITMQ_PASSWORD` | RabbitMQ | For its console, http://localhost:15672, user `garage` |
| `KEYCLOAK_ADMIN_PASSWORD` | The administrator of Keycloak | For its console, http://localhost:8180, user `admin` |

`DEMO_PASSWORD` is the ninth, and also required. It is the one you type most: the password of `sami`, `nour`, `leila` and `karim` in the staff area, and of `ines` and `youssef`, the demo companies. Choose one that is easy to type for a demo. These accounts must not exist in a real installation.

## Other settings

If a line is missing, its default is used.

| Name | Default | Meaning | In a real shop |
|---|---|---|---|
| `BOOKING_LIMIT` | `5` | Booking forms accepted from one address in 10 minutes | Keep 5. Use more, such as 100, only to run the tests |
| `SHOP_EMAIL` | `workshop@garage.example` | Receives the answers to the quotes, the missing parts and the low stock | The mailbox of the shop |
| `SHOP_TIME_ZONE` | `Africa/Tunis` | Time zone of `BACKUP_TIME` only | The one of the shop |
| `BACKUP_TIME` | `02:00` | Time of the daily backup, always with 4 digits | A quiet hour |
| `BACKUP_KEEP` | `14` | Number of backups kept | 14 or more |
| `BACKUP_DIR` | `./backups` | Folder of the backups. Write a Windows path with `/`, such as `E:/garage-backups` | Another disk |
| `API_DOCS` | `true` | The page that describes the API | `false` |

Not in this file:

- The name, address, tax, currency, labor rate and time zone of the shop are in the website, under **Settings**.
- The email server is set in `docker-compose.yml` (`MAIL_HOST`). It is Mailpit, which keeps every email on the machine.

## Changing a value later

| Value | What to do |
|---|---|
| Other settings | Change the file, then run `docker compose up -d` |
| `DEMO_PASSWORD`, `KEYCLOAK_ADMIN_PASSWORD` | Read only when Keycloak starts for the first time. Change the password of the account in the Keycloak console, then write the same one in the file, because the scripts read `DEMO_PASSWORD` there |
| Databases and RabbitMQ | Changing the file alone **locks the services out**: MySQL and RabbitMQ keep the old password. Put the old value back, or, if the data can be lost, run `scripts\reset-data.bat`, which **erases everything** and loads the demo data |

## If something goes wrong

| Message or symptom | Cause |
|---|---|
| `required variable ... is missing a value` | That line is empty or missing in `.env` |
| `Access denied for user` in the log of a service | The database password was changed after the first start |
| `BACKUP_TIME must look like 02:00` in the log of `backup` | The time is written differently, such as `2:00` |
| "The username or password is not correct" for `leila` | `DEMO_PASSWORD` was changed after the first start: the first one is still valid |

Keep a copy of `.env` in a safe place, such as a password manager. It is not in the backups.
