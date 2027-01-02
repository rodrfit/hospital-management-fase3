package br.com.hospitalmanagement.agendamento.appointment.domain;

import br.com.hospitalmanagement.agendamento.patient.domain.Patient;
import br.com.hospitalmanagement.agendamento.professional.domain.Professional;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "appointments")
public class Appointment {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "professional_id", nullable = false)
    private Professional professional;

    @Column(nullable = false)
    private OffsetDateTime startsAt;

    @Column(nullable = false)
    private OffsetDateTime endsAt;

    @Column(length = 1000)
    private String reason;

    @Column(columnDefinition = "text")
    private String clinicalNote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    protected Appointment() {
    }

    public Appointment(Patient patient, Professional professional, OffsetDateTime startsAt,
                       OffsetDateTime endsAt, String reason) {
        this.patient = patient;
        this.professional = professional;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.reason = reason;
        this.status = AppointmentStatus.SCHEDULED;
    }

    public void update(Patient patient, Professional professional, OffsetDateTime startsAt,
                       OffsetDateTime endsAt, String reason, AppointmentStatus status) {
        this.patient = patient;
        this.professional = professional;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.reason = reason;
        this.status = status;
    }

    public void recordClinicalNote(String clinicalNote) {
        this.clinicalNote = clinicalNote;
    }

    public UUID getId() {
        return id;
    }

    public Patient getPatient() {
        return patient;
    }

    public Professional getProfessional() {
        return professional;
    }

    public OffsetDateTime getStartsAt() {
        return startsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public String getReason() {
        return reason;
    }

    public String getClinicalNote() {
        return clinicalNote;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }
}
