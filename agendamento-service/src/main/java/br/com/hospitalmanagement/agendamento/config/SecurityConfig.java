package br.com.hospitalmanagement.agendamento.config;

import br.com.hospitalmanagement.agendamento.security.IdentityAuthenticationProvider;
import br.com.hospitalmanagement.agendamento.security.IdentityUnavailableAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.http.HttpMethod;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            IdentityAuthenticationProvider identityAuthenticationProvider,
            IdentityUnavailableAuthenticationEntryPoint authenticationEntryPoint,
            @Value("${app.security.require-https:true}") boolean requireHttps) {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/appointments", "/api/v1/appointments/**")
                        .hasAnyRole("MEDICO", "ENFERMEIRO", "PACIENTE")
                        .requestMatchers(HttpMethod.POST, "/api/v1/appointments", "/api/v1/appointments/**")
                        .hasAnyRole("MEDICO", "ENFERMEIRO")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/appointments", "/api/v1/appointments/**")
                        .hasAnyRole("MEDICO", "ENFERMEIRO")
                        .requestMatchers("/api/v1/patients", "/api/v1/patients/**",
                                "/api/v1/professionals", "/api/v1/professionals/**")
                        .hasAnyRole("MEDICO", "ENFERMEIRO")
                        .anyRequest().denyAll())
                .authenticationProvider(identityAuthenticationProvider)
                .httpBasic(basic -> basic.authenticationEntryPoint(authenticationEntryPoint))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (requireHttps) {
            http.redirectToHttps(https -> https.requestMatchers(
                    PathPatternRequestMatcher.withDefaults().matcher("/api/**")));
        }

        return http.build();
    }
}
