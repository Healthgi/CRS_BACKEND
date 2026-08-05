ALTER TABLE activity_report
    ADD COLUMN OfficeID BIGINT NULL,
    ADD COLUMN SubmissionTransactionDate VARCHAR(50) NULL,
    ADD COLUMN RemittanceTransactionDate VARCHAR(50) NULL,
    ADD COLUMN SettlementDate VARCHAR(50) NULL;