package br.com.hospitalmanagement.agendamento.patient.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "patients")
public class Patient {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(nullable = false, length = 160)
    private String fullName;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(name = "identity_user_id", unique = true)
    private UUID identityUserId;

    @Column(nullable = false)
    private boolean active = true;

    protected Patient() {
    }

    public Patient(String fullName, String email, String phone) {
        this(fullName, email, phone, true);
    }

    public Patient(String fullName, String email, String phone, boolean active) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.active = active;
    }

    public void update(String fullName, String email, String phone) {
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
    }

    public void associateIdentityUser(UUID identityUserId) {
        this.identityUserId = identityUserId;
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

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public UUID getIdentityUserId() {
        return identityUserId;
    }

    public boolean isActive() {
        return active;
    }
}
