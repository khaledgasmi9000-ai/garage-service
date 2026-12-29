-- Copies the invoices of Workshop into Billing, with the same ids and numbers. Run by move-invoices.mjs, as root.
START TRANSACTION;

INSERT INTO billing_db.invoice (id, number, customer_id, customer_name, customer_email, customer_phone,
    subtotal, tax_rate, tax_amount, total, issued_at)
SELECT i.id, i.number, a.customer_id, i.customer_name, i.customer_email, i.customer_phone,
    i.subtotal, i.tax_rate, i.tax_amount, i.total, i.issued_at
FROM workshop_db.invoice i
    JOIN workshop_db.repair_order o ON o.id = i.repair_order_id
    JOIN workshop_db.appointment a ON a.id = o.appointment_id;

INSERT INTO billing_db.billed_repair (id, repair_order_id, order_number, customer_id, mechanic_id, plate_number,
    vehicle, subtotal, tax_rate, tax_amount, total, completed_at, invoice_id)
SELECT i.id, o.id, o.number, a.customer_id, m.keycloak_id, i.plate_number,
    i.vehicle, i.subtotal, i.tax_rate, i.tax_amount, i.total, i.issued_at, i.id
FROM workshop_db.invoice i
    JOIN workshop_db.repair_order o ON o.id = i.repair_order_id
    JOIN workshop_db.appointment a ON a.id = o.appointment_id
    LEFT JOIN workshop_db.staff_member m ON m.id = o.mechanic_id;

INSERT INTO billing_db.billed_repair_line (repair_id, position, type, description, quantity, unit_price, line_total)
SELECT invoice_id, position, type, description, quantity, unit_price, line_total FROM workshop_db.invoice_line;

INSERT INTO billing_db.document_number SELECT * FROM workshop_db.document_number WHERE series LIKE 'INV-%';

-- When they differ, two rows where one is expected stop the script here, and nothing is saved.
SELECT CASE WHEN w.result = b.result AND w.result = r.result THEN CONCAT('Same on both sides: ', w.result)
    ELSE (SELECT 'different' UNION ALL SELECT 'amounts') END
FROM (SELECT CONCAT(COUNT(*), ' invoices, total ', COALESCE(SUM(total), 0), ', lines ',
          (SELECT CONCAT(COUNT(*), ' for ', COALESCE(SUM(line_total), 0)) FROM workshop_db.invoice_line)) AS result
      FROM workshop_db.invoice) w,
     (SELECT CONCAT(COUNT(*), ' invoices, total ', COALESCE(SUM(total), 0), ', lines ',
          (SELECT CONCAT(COUNT(*), ' for ', COALESCE(SUM(line_total), 0)) FROM billing_db.billed_repair_line)) AS result
      FROM billing_db.invoice) b,
     (SELECT CONCAT(COUNT(*), ' invoices, total ', COALESCE(SUM(total), 0), ', lines ',
          (SELECT CONCAT(COUNT(*), ' for ', COALESCE(SUM(line_total), 0)) FROM billing_db.billed_repair_line)) AS result
      FROM billing_db.billed_repair) r;

COMMIT;
