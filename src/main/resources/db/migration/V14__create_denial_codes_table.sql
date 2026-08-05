CREATE TABLE denial_codes (
    denial_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    denial_code VARCHAR(50) NOT NULL,
    denial_type VARCHAR(100),
    UNIQUE KEY uk_denial_code (denial_code)
);

