-- A customer with a company name is a company: its contact stays in full_name, email and phone.
ALTER TABLE customer
    ADD COLUMN company_name VARCHAR(120),
    ADD COLUMN tax_number   VARCHAR(40),
    ADD COLUMN address      VARCHAR(255);
