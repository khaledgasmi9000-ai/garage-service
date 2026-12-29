-- Invoices now belong to the Billing service, with its own database. infra/move-invoices.mjs copies the existing ones.
-- The tables invoice and invoice_line stay here, unused, for one version.

-- What Billing must know from the start. Only Billing receives these events: until it has created its queue,
-- they stay at the head of the outbox and hold back the finished repairs behind them, so that no invoice is lost.
INSERT INTO outbox_event (event_id, type, payload, occurred_at)
SELECT UUID(), 'shop.updated', JSON_OBJECT('name', shop_name, 'address', address, 'phone', phone,
    'currency', currency, 'timeZone', time_zone), UTC_TIMESTAMP(3)
FROM shop_settings;

INSERT INTO outbox_event (event_id, type, payload, occurred_at)
SELECT UUID(), 'client.updated', JSON_OBJECT('customerId', id, 'name', company_name, 'contactName', full_name,
    'email', email, 'phone', phone, 'taxNumber', tax_number, 'address', address), UTC_TIMESTAMP(3)
FROM customer WHERE company_name IS NOT NULL;
