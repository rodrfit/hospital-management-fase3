package br.com.hospitalmanagement.agendamento.security;

import org.springframework.security.authentication.AuthenticationServiceException;

public class IdentityServiceUnavailableException extends AuthenticationServiceException {

    public IdentityServiceUnavailableException(Throwable cause) {
        super("Identity service is unavailable", cause);
    }

    public IdentityServiceUnavailableException() {
        super("Identity service returned an invalid response");
    }
}
