-- Fix claims table to allow duplicate claim_ids
-- Step 1: Drop existing foreign key from claim_activities that references claim_id
ALTER TABLE claim_activities DROP FOREIGN KEY fk_activity_claim;

-- Step 2: Add auto-increment id column as new primary key
ALTER TABLE claims ADD COLUMN id BIGINT AUTO_INCREMENT FIRST;

-- Step 3: Drop the primary key constraint from claim_id and set id as primary key
ALTER TABLE claims DROP PRIMARY KEY;
ALTER TABLE claims ADD PRIMARY KEY (id);

-- Step 4: Rename transaction_id to remittance_header_id to match entity mapping
ALTER TABLE claims CHANGE COLUMN transaction_id remittance_header_id VARCHAR(50) NOT NULL;

-- Step 5: Update foreign key constraint name
ALTER TABLE claims DROP FOREIGN KEY fk_claim_transaction;
ALTER TABLE claims ADD CONSTRAINT fk_claim_transaction
    FOREIGN KEY (remittance_header_id)
    REFERENCES remittance_header(transaction_id);

-- Step 6: Fix claim_activities to reference claims.id instead of claims.claim_id
-- Rename old claim_id column temporarily
ALTER TABLE claim_activities CHANGE COLUMN claim_id claim_id_old VARCHAR(50);

-- Add new claim_id column that references claims.id (BIGINT)
ALTER TABLE claim_activities ADD COLUMN claim_id BIGINT NULL AFTER activity_id;

-- Populate claim_id_new by joining with claims table using the old claim_id
UPDATE claim_activities ca
INNER JOIN claims c ON ca.claim_id_old = c.claim_id
SET ca.claim_id = c.id;

-- Make it NOT NULL and drop old column
ALTER TABLE claim_activities MODIFY COLUMN claim_id BIGINT NOT NULL;
ALTER TABLE claim_activities DROP COLUMN claim_id_old;

-- Add new foreign key constraint
ALTER TABLE claim_activities ADD CONSTRAINT fk_activity_claim 
    FOREIGN KEY (claim_id) REFERENCES claims(id);

