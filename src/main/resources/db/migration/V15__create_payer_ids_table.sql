CREATE TABLE payer_ids (
    payerid BIGINT AUTO_INCREMENT PRIMARY KEY,
    payeridno VARCHAR(50) NOT NULL,
    payername VARCHAR(100) NOT NULL,
    UNIQUE KEY uk_payeridno (payeridno)
);

