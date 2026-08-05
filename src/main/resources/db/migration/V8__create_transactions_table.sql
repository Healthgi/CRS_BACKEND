CREATE TABLE transactions (
    transaction_id BIGINT PRIMARY KEY AUTO_INCREMENT,
    file_id VARCHAR(100),
    file_name VARCHAR(255),
    sender_id VARCHAR(100),
    receiver_id VARCHAR(100),
    transaction_date DATETIME,
    record_count INT,
    is_downloaded BOOLEAN DEFAULT FALSE,
    office_id BIGINT NOT NULL,
    FOREIGN KEY (office_id) REFERENCES offices(office_id)
);

