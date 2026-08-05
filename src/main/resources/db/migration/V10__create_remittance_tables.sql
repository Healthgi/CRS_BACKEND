CREATE TABLE remittance_header (
    transaction_id        VARCHAR(50) PRIMARY KEY,
    sender_id             VARCHAR(50) NOT NULL,
    receiver_id           VARCHAR(50) NOT NULL,
    transaction_date      DATETIME NOT NULL,
    record_count          INT NOT NULL,
    disposition_flag      VARCHAR(20) NOT NULL,
    created_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE claims (
    claim_id              VARCHAR(50) PRIMARY KEY,
    transaction_id        VARCHAR(50) NOT NULL,
    payer_id              VARCHAR(50),
    provider_id           VARCHAR(50),
    facility_id           VARCHAR(50),
    payment_reference     VARCHAR(50),
    settlement_date       DATETIME,
    comments              TEXT,
    created_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_claim_transaction
      FOREIGN KEY (transaction_id)
      REFERENCES remittance_header(transaction_id)
);

CREATE TABLE claim_activities (
    activity_id           VARCHAR(50) PRIMARY KEY,
    claim_id              VARCHAR(50) NOT NULL,
    activity_start        DATETIME,
    activity_type         INT,
    activity_code         VARCHAR(50),
    quantity              INT,
    net_amount            DECIMAL(10,2),
    payment_amount        DECIMAL(10,2),
    clinician_id          VARCHAR(50),
    denial_code           VARCHAR(50),
    created_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_activity_claim
      FOREIGN KEY (claim_id)
      REFERENCES claims(claim_id)
);

