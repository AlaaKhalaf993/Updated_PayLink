ALTER TABLE settlement_files
ADD COLUMN biller_file_ref VARCHAR(100) NOT NULL DEFAULT 'legacy';

ALTER TABLE settlement_files
ADD CONSTRAINT uq_settlement_file
UNIQUE (biller_id, file_date, biller_file_ref);