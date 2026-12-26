package br.com.hospitalmanagement.agendamento.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class IdentityUnavailableAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final String REALM = "Basic realm=\"hospital-management\"";
    private static final String UNAVAILABLE_BODY =
            "{\"status\":503,\"error\":\"Service Unavailable\",\"message\":\"Identity service unavailable\"}";

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException, ServletException {
        if (authException instanceof AuthenticationServiceException) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(UNAVAILABLE_BODY);
            return;
        }

        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, REALM);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    }
}
