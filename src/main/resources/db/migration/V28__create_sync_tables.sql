CREATE TABLE IF NOT EXISTS sync (
    table_id BIGINT NOT NULL,
    sync_time DATETIME NOT NULL,
    PRIMARY KEY (table_id)
);

CREATE TABLE IF NOT EXISTS sync_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    table_id BIGINT NOT NULL,
    sync_type VARCHAR(100) NOT NULL,
    sync_datetime DATETIME NOT NULL,
    execution_time_ms BIGINT NOT NULL,
    INDEX idx_sync_log_table_id (table_id),
    INDEX idx_sync_log_datetime (sync_datetime)
);
