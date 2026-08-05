ALTER TABLE activity_report
    ADD COLUMN ChainKey VARCHAR(150) NULL;

CREATE INDEX idx_activity_report_office_invoice_chain
    ON activity_report (OfficeID, InvoiceNo, ChainKey);
