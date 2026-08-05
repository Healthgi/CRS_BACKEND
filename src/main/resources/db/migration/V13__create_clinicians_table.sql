CREATE TABLE clinicians (
    clinician_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    clinicianno VARCHAR(50),
    clinician_name VARCHAR(100),
    doctor_name_as_per_heartbeat VARCHAR(100),
    department_id BIGINT,
    FOREIGN KEY (department_id) REFERENCES departments(department_id) ON DELETE SET NULL
);

