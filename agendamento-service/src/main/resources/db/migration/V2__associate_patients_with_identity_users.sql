ALTER TABLE patients
    ADD COLUMN identity_user_id UUID;

CREATE UNIQUE INDEX uq_patients_identity_user_id
    ON patients (identity_user_id)
    WHERE identity_user_id IS NOT NULL;
