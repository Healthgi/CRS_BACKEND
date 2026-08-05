CREATE TABLE
    offices (
        office_id BIGINT PRIMARY KEY AUTO_INCREMENT,
        prefix VARCHAR(100),
        office_name VARCHAR(100),
        office_code VARCHAR(50),
        address_1 VARCHAR(250),
        address_2 VARCHAR(250),
        address_3 VARCHAR(250),
        office_tele VARCHAR(50),
        office_mobile VARCHAR(50),
        pincode VARCHAR(50),
        trn VARCHAR(50) NOT NULL UNIQUE,
        facility_id VARCHAR(50) NOT NULL UNIQUE,
        dhp_id VARCHAR(100) NOT NULL UNIQUE,
        dhp_password VARCHAR(255) NOT NULL
    );