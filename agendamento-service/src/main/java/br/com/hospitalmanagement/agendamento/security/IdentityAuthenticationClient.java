package br.com.hospitalmanagement.agendamento.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class IdentityAuthenticationClient {

    private final RestClient restClient;
    private final String serviceUsername;
    private final String servicePassword;

    public IdentityAuthenticationClient(
            RestClient identityRestClient,
            @Value("${app.identity.service-username}") String serviceUsername,
            @Value("${app.identity.service-password}") String servicePassword) {
        this.restClient = identityRestClient;
        this.serviceUsername = serviceUsername;
        this.servicePassword = servicePassword;
    }

    public IdentityAuthenticationResponse authenticate(String username, String password) {
        try {
            IdentityAuthenticationResponse response = restClient.post()
                    .uri("/internal/v1/authenticate")
                    .headers(headers -> headers.setBasicAuth(serviceUsername, servicePassword))
                    .body(new IdentityAuthenticationRequest(username, password))
                    .retrieve()
                    .body(IdentityAuthenticationResponse.class);
            if (response == null) {
                throw new IdentityServiceUnavailableException();
            }
            return response;
        } catch (RestClientException exception) {
            throw new IdentityServiceUnavailableException(exception);
        }
    }
}
