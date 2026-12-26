package br.com.hospitalmanagement.agendamento.security;

import br.com.hospitalmanagement.agendamento.AgendamentoServiceApplication;
import br.com.hospitalmanagement.agendamento.patient.domain.Patient;
import br.com.hospitalmanagement.agendamento.patient.infrastructure.PatientRepository;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class InterServicePatientAssociationIntegrationTests {

    private static final String SERVICE_USERNAME = "cross-service";
    private static final String SERVICE_PASSWORD = "cross-service-password";
    private static final String ADMIN_USERNAME = "admin@example.test";
    private static final String ADMIN_PASSWORD = "cross-service-admin-password";

    private static ConfigurableApplicationContext identityContext;
    private static ConfigurableApplicationContext agendamentoContext;
    private static int identityPort;
    private static int agendamentoPort;
    private static URLClassLoader identityClassLoader;
    private static ClassLoader previousClassLoader;
    private static RestClient identityClient;
    private static RestClient agendamentoClient;
    private static PatientRepository patientRepository;

    @BeforeAll
    static void startServices() throws IOException {
        identityPort = availablePort();
        agendamentoPort = availablePort();

        previousClassLoader = Thread.currentThread().getContextClassLoader();
        Path identityClasses = Path.of("..", "identity-service", "target", "classes")
                .toAbsolutePath()
                .normalize();
        identityClassLoader = new URLClassLoader(
                new java.net.URL[] {identityClasses.toUri().toURL()}, previousClassLoader);
        Thread.currentThread().setContextClassLoader(identityClassLoader);
        Class<?> identityApplication = loadIdentityApplication(identityClassLoader);
        identityContext = new SpringApplicationBuilder(identityApplication).run(
                "--spring.profiles.active=local",
                "--server.port=" + identityPort,
                "--spring.datasource.url=jdbc:h2:mem:identity_wire_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "--spring.datasource.username=sa",
                "--spring.datasource.password=",
                "--spring.datasource.driver-class-name=org.h2.Driver",
                "--spring.jpa.hibernate.ddl-auto=create-drop",
                "--spring.flyway.enabled=false",
                "--app.security.require-https=false",
                "--app.security.internal-username=" + SERVICE_USERNAME,
                "--app.security.internal-password=" + SERVICE_PASSWORD,
                "--app.bootstrap-admin.username=" + ADMIN_USERNAME,
                "--app.bootstrap-admin.password=" + ADMIN_PASSWORD,
                "--app.agendamento.url=http://127.0.0.1:" + agendamentoPort);
        agendamentoContext = new SpringApplicationBuilder(AgendamentoServiceApplication.class)
                .profiles("test")
                .run(
                        "--server.port=" + agendamentoPort,
                        "--spring.datasource.url=jdbc:h2:mem:agendamento_wire_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                        "--spring.datasource.username=sa",
                        "--spring.datasource.password=",
                        "--spring.datasource.driver-class-name=org.h2.Driver",
                        "--spring.jpa.hibernate.ddl-auto=create-drop",
                        "--spring.flyway.enabled=false",
                        "--spring.rabbitmq.username=guest",
                        "--spring.rabbitmq.password=guest",
                        "--management.health.rabbit.enabled=false",
                        "--app.security.require-https=false",
                        "--app.identity.url=http://127.0.0.1:" + identityPort,
                        "--app.identity.service-username=" + SERVICE_USERNAME,
                        "--app.identity.service-password=" + SERVICE_PASSWORD,
                        "--app.outbox.publisher.enabled=false");

        patientRepository = agendamentoContext.getBean(PatientRepository.class);
        identityClient = RestClient.builder()
                .baseUrl(identityUrl())
                .build();
        agendamentoClient = RestClient.builder()
                .baseUrl(agendamentoUrl())
                .build();
    }

    @AfterAll
    static void stopServices() throws IOException {
        if (agendamentoContext != null) {
            agendamentoContext.close();
        }
        if (identityContext != null) {
            identityContext.close();
        }
        if (identityClassLoader != null) {
            identityClassLoader.close();
        }
        if (previousClassLoader != null) {
            Thread.currentThread().setContextClassLoader(previousClassLoader);
        }
    }

    @BeforeEach
    void prepareData() {
        patientRepository.deleteAll();
    }

    @Test
    void adminProvisioningAuthenticatesAcrossServicesAndLinksOnlyAnExistingPatient() {
        patientRepository.saveAndFlush(new Patient(
                "Existing Patient", "patient@example.test", "11999990000"));

        var response = identityClient.post()
                .uri("/api/v1/users")
                .headers(headers -> headers.setBasicAuth(ADMIN_USERNAME, ADMIN_PASSWORD))
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "username": "PATIENT@example.test",
                          "password": "patient-account-password",
                          "role": "PACIENTE"
                        }
                        """)
                .retrieve()
                .toEntity(String.class);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        String responseBody = Objects.requireNonNull(response.getBody());
        assertFalse(responseBody.contains("passwordHash"));
        assertFalse(responseBody.contains("patient-account-password"));

        String location = Objects.requireNonNull(response.getHeaders().getLocation()).getPath();
        UUID createdUserId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        Patient linkedPatient = patientRepository.findAllByEmailIgnoreCase("patient@example.test").getFirst();
        assertEquals(createdUserId, linkedPatient.getIdentityUserId());
    }

    @Test
    void missingPatientRollsBackPatientAccountCreation() {
        HttpStatus adminStatus = identityClient.get()
                .uri("/api/v1/users")
                .headers(headers -> headers.setBasicAuth(ADMIN_USERNAME, ADMIN_PASSWORD))
                .exchange((request, response) -> HttpStatus.valueOf(response.getStatusCode().value()));
        assertEquals(HttpStatus.OK, adminStatus);

        HttpStatus internalNotFoundStatus = agendamentoClient.post()
                .uri("/internal/v1/patient-associations")
                .headers(headers -> headers.setBasicAuth(SERVICE_USERNAME, SERVICE_PASSWORD))
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "identityUserId": "a9bdf87b-ef20-43cf-a76b-3ca4dbd2387c",
                          "email": "missing@example.test"
                        }
                        """)
                .exchange((request, response) -> HttpStatus.valueOf(response.getStatusCode().value()));
        assertEquals(HttpStatus.NOT_FOUND, internalNotFoundStatus);

        HttpStatus status = identityClient.post()
                .uri("/api/v1/users")
                .headers(headers -> headers.setBasicAuth(ADMIN_USERNAME, ADMIN_PASSWORD))
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "username": "missing@example.test",
                          "password": "patient-account-password",
                          "role": "PACIENTE"
                        }
                        """)
                .exchange((request, response) -> HttpStatus.valueOf(response.getStatusCode().value()));

        assertEquals(HttpStatus.NOT_FOUND, status);
        String listedUsers = identityClient.get()
                .uri("/api/v1/users?size=1000")
                .headers(headers -> headers.setBasicAuth(ADMIN_USERNAME, ADMIN_PASSWORD))
                .retrieve()
                .body(String.class);
        assertFalse(Objects.requireNonNull(listedUsers).contains("missing@example.test"));
    }

    @Test
    void internalPatientAssociationRejectsUnauthenticatedCallers() {
        HttpStatus status = agendamentoClient.post()
                .uri("/internal/v1/patient-associations")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "identityUserId": "a9bdf87b-ef20-43cf-a76b-3ca4dbd2387c",
                          "email": "patient@example.test"
                        }
                        """)
                .exchange((request, response) -> (HttpStatus) response.getStatusCode());

        assertEquals(HttpStatus.UNAUTHORIZED, status);
    }

    private static int availablePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static String identityUrl() {
        return "http://127.0.0.1:" + identityPort;
    }

    private static String agendamentoUrl() {
        return "http://127.0.0.1:" + agendamentoPort;
    }

    private static Class<?> loadIdentityApplication(ClassLoader classLoader) {
        try {
            return Class.forName(
                    "br.com.hospitalmanagement.identity.IdentityServiceApplication", true, classLoader);
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("Could not load identity service test application.", exception);
        }
    }
}
