CREATE TABLE office_licenses (
    license_id BIGINT PRIMARY KEY AUTO_INCREMENT,
    office_id BIGINT NOT NULL,

    license_no VARCHAR(100) NOT NULL UNIQUE,
    license_authority ENUM('DHA','DOH','MOHAP') NOT NULL,
    license_expiry DATE NOT NULL,
    license_issue_date DATE,
    is_active BOOLEAN DEFAULT TRUE,

    FOREIGN KEY (office_id) REFERENCES offices(office_id)
);
