package br.com.hospitalmanagement.identity.application;

import br.com.hospitalmanagement.identity.api.dto.ProfessionalAssociationRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

@Component
public class ProfessionalAssociationClient {

    private final RestClient restClient;
    private final String serviceUsername;
    private final String servicePassword;

    public ProfessionalAssociationClient(
            @Qualifier("agendamentoRestClient") RestClient restClient,
            @Value("${app.security.internal-username}") String serviceUsername,
            @Value("${app.security.internal-password}") String servicePassword) {
        this.restClient = restClient;
        this.serviceUsername = serviceUsername;
        this.servicePassword = servicePassword;
    }

    public void associate(UUID identityUserId, String registrationNumber) {
        try {
            var response = restClient.post()
                    .uri("/internal/v1/professional-associations")
                    .headers(headers -> headers.setBasicAuth(serviceUsername, servicePassword))
                    .body(new ProfessionalAssociationRequest(identityUserId, registrationNumber))
                    .retrieve()
                    .toBodilessEntity();
            if (response.getStatusCode() != HttpStatus.NO_CONTENT) {
                throw new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE, "Unexpected response from professional association service.");
            }
        } catch (HttpClientErrorException.NotFound exception) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.NOT_FOUND, "No professional matches the registration number.");
        } catch (HttpClientErrorException.Conflict exception) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.CONFLICT, "The professional record is already associated.");
        } catch (RestClientException exception) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Professional association service unavailable.");
        }
    }
}
