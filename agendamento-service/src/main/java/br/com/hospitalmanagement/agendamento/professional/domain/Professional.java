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

    protected Professional() {
    }

    public Professional(String fullName, String registrationNumber, String specialty) {
        this.fullName = fullName;
        this.registrationNumber = registrationNumber;
        this.specialty = specialty;
    }

    public void update(String fullName, String registrationNumber, String specialty) {
        this.fullName = fullName;
        this.registrationNumber = registrationNumber;
        this.specialty = specialty;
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
}
