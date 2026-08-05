-- Add denial_code column to claims table
ALTER TABLE claims ADD COLUMN denial_code VARCHAR(50);

-- Add list and prior_authorization_id columns to claim_activities table
ALTER TABLE claim_activities ADD COLUMN list VARCHAR(50);
ALTER TABLE claim_activities ADD COLUMN prior_authorization_id VARCHAR(50);

