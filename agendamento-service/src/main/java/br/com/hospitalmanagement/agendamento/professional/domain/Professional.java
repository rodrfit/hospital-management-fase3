package br.com.hospitalmanagement.agendamento.professional.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "professionals")
public class Professional {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, length = 160)
    private String fullName;

    @Column(nullable = false, unique = true, length = 40)
    private String registrationNumber;

    @Column(nullable = false, length = 120)
    private String specialty;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "identity_user_id", unique = true)
    private UUID identityUserId;

    protected Professional() {
    }

    public Professional(String fullName, String registrationNumber, String specialty) {
        this(fullName, registrationNumber, specialty, true);
    }

    public Professional(String fullName, String registrationNumber, String specialty, boolean active) {
        this.fullName = fullName;
        this.registrationNumber = registrationNumber;
        this.specialty = specialty;
        this.active = active;
    }

    public void update(String fullName, String registrationNumber, String specialty) {
        this.fullName = fullName;
        this.registrationNumber = registrationNumber;
        this.specialty = specialty;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public UUID getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getSpecialty() {
        return specialty;
    }

    public boolean isActive() {
        return active;
    }

    public UUID getIdentityUserId() {
        return identityUserId;
    }

    public void associateIdentityUser(UUID identityUserId) {
        this.identityUserId = identityUserId;
    }
}
