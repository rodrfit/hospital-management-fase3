ALTER TABLE appointments
    ADD COLUMN clinical_note TEXT;

ALTER TABLE professionals
    ADD COLUMN identity_user_id UUID UNIQUE;
