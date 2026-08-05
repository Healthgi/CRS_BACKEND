CREATE TABLE encounter_types (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    encounter_type VARCHAR(50) NOT NULL,
    encounter_type_description VARCHAR(500) NOT NULL,
    patient_type VARCHAR(50) NOT NULL,
    UNIQUE KEY uk_encounter_types_type (encounter_type)
);
