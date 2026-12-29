// Once, on an installation older than the Billing service: gives Billing its database, and moves the invoices there.
//   node infra/move-invoices.mjs
// Also after restoring a backup made before the move: restore-backup.bat then runs it by itself.
// The website is closed meanwhile. Run again, it finds the invoices already moved and only starts the platform.
import { execFileSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { appendFileSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('..', import.meta.url));
const envFile = new URL('../.env', import.meta.url);

function compose(args, options = {}) {
  return execFileSync('docker', ['compose', ...args], { cwd: root, stdio: 'inherit', ...options });
}
/** Runs as root in the MySQL container, which knows the password. Stops at the first error. */
function sql(text) {
  return compose(['exec', '-T', 'mysql', 'sh', '-c',
    'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysql -uroot --default-character-set=utf8mb4 -N'],
  { input: text, stdio: ['pipe', 'pipe', 'inherit'], encoding: 'utf8' }).trim();
}

const setting = () => readFileSync(envFile, 'utf8').match(/^BILLING_DB_PASSWORD=[ \t]*(\S+)/m)?.[1];
if (!setting()) {
  const text = readFileSync(envFile, 'utf8');
  if (/^BILLING_DB_PASSWORD=/m.test(text)) throw new Error('Fill in BILLING_DB_PASSWORD in .env, then try again.');
  appendFileSync(envFile, `${text.endsWith('\n') ? '' : '\n'}BILLING_DB_PASSWORD=${randomBytes(18).toString('hex')}\n`);
  console.log('A password for the new database was added to .env.');
}
const password = setting();
if (!/^[A-Za-z0-9]+$/.test(password)) throw new Error('BILLING_DB_PASSWORD must hold letters and digits only.');

console.log('\n1. Close the website, then save everything');
// Built first: the website stays closed for less time.
compose(['build']);
// MySQL restarts to receive the new password: nobody may be connected to it.
compose(['stop', 'frontend', 'gateway', 'workshop-service', 'inventory-service', 'notification-service', 'keycloak']);
compose(['up', '-d', '--wait', 'mysql', 'keycloak', 'backup']);
compose(['exec', '-T', 'backup', 'bash', '/backup.sh', 'now'], { env: { ...process.env, MSYS_NO_PATHCONV: '1' } });

console.log('\n2. Create the database of Billing');
sql(`CREATE DATABASE IF NOT EXISTS billing_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
  CREATE USER IF NOT EXISTS 'billing'@'%' IDENTIFIED BY '${password}';
  ALTER USER 'billing'@'%' IDENTIFIED BY '${password}';
  GRANT ALL PRIVILEGES ON billing_db.* TO 'billing'@'%';`);
compose(['up', '-d', '--wait', 'billing-service']); // Creates its tables and its queue.

console.log('\n3. Move the invoices');
if (sql('SELECT COUNT(*) FROM billing_db.invoice') !== '0') {
  console.log('Already done: nothing was copied.');
} else {
  console.log(sql(readFileSync(new URL('move-invoices.sql', import.meta.url), 'utf8')));
}

console.log('\n4. Start the platform');
compose(['up', '-d', '--wait']);
console.log('\nDone. The old invoices also stay in workshop_db, unused.');
