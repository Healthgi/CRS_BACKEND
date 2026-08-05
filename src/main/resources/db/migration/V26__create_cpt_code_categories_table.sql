CREATE TABLE cpt_code_categories (
    table_id BIGINT PRIMARY KEY AUTO_INCREMENT,
    cpt_code VARCHAR(50) NOT NULL UNIQUE,
    cpt_category VARCHAR(255) NOT NULL
);
