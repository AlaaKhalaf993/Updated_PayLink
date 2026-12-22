ALTER TABLE reconciliation_differences
DROP CONSTRAINT IF EXISTS reconciliation_differences_difference_type_check;

ALTER TABLE reconciliation_differences
ADD CONSTRAINT reconciliation_differences_difference_type_check
CHECK (difference_type IN ('SETTLED_BUT_FAILED', 'UNKNOWN_NOT_IN_FILE',
'AMOUNT_MISMATCH', 'UNKNOWN_REFERENCE'));
