CREATE TABLE denial_reasons (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    denial_code VARCHAR(50) NOT NULL,
    denial_reasons VARCHAR(2000) NOT NULL,
    UNIQUE KEY uk_denial_reasons_code (denial_code)
);
