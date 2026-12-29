// Demo only: plays the end of a month for Medina Taxi: node infra/demo-month-end.mjs
// Its repairs waiting for the monthly invoice are moved to the last day of the month before, then Billing starts again.
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const compose = (args, input) => execFileSync('docker', ['compose', ...args], {
  cwd: fileURLToPath(new URL('..', import.meta.url)), input, encoding: 'utf8', stdio: ['pipe', 'pipe', 'pipe'],
});
const moved = compose(['exec', '-T', 'mysql', 'sh', '-c',
  'MYSQL_PWD=$BILLING_DB_PASSWORD mysql -N -h127.0.0.1 -ubilling billing_db'], `
  UPDATE billed_repair r JOIN billing_client c ON c.customer_id = r.customer_id
  SET r.completed_at = r.completed_at - INTERVAL DAYOFMONTH(r.completed_at) DAY
  WHERE r.invoice_id IS NULL AND c.email = 'contact@medina-taxi.example';
  SELECT ROW_COUNT();`).trim();

if (moved === '0') {
  console.log('No repair of Medina Taxi waits for the monthly invoice: finish one first.');
} else {
  compose(['restart', 'billing-service']);
  console.log(`Repairs moved to last month: ${moved}. The invoice and its email arrive in about three minutes.`);
}
