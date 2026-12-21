CREATE TABLE patients (
    id UUID NOT NULL PRIMARY KEY,
    full_name VARCHAR(160) NOT NULL,
    email VARCHAR(254) NOT NULL,
    phone VARCHAR(30) NOT NULL
);

CREATE TABLE professionals (
    id UUID NOT NULL PRIMARY KEY,
    full_name VARCHAR(160) NOT NULL,
    registration_number VARCHAR(40) NOT NULL UNIQUE,
    specialty VARCHAR(120) NOT NULL
);

CREATE TABLE appointments (
    id UUID NOT NULL PRIMARY KEY,
    patient_id UUID NOT NULL REFERENCES patients (id),
    professional_id UUID NOT NULL REFERENCES professionals (id),
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reason VARCHAR(1000),
    status VARCHAR(20) NOT NULL
);

CREATE TABLE outbox_events (
    id UUID NOT NULL PRIMARY KEY,
    exchange_name VARCHAR(120) NOT NULL,
    routing_key VARCHAR(120) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE,
    attempts INTEGER NOT NULL,
    last_error VARCHAR(1000)
);

CREATE INDEX idx_outbox_pending ON outbox_events (published_at, created_at);
