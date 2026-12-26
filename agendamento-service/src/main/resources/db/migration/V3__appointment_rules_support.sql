ALTER TABLE patients
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE professionals
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE appointments
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

CREATE INDEX idx_appointments_patient_schedule
    ON appointments (patient_id, status, starts_at, id);

CREATE INDEX idx_appointments_professional_schedule
    ON appointments (professional_id, status, starts_at, id);
