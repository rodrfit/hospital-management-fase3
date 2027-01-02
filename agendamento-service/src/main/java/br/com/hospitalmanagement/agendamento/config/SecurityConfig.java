package br.com.hospitalmanagement.agendamento.config;

import br.com.hospitalmanagement.agendamento.security.IdentityAuthenticationProvider;
import br.com.hospitalmanagement.agendamento.security.IdentityUnavailableAuthenticationEntryPoint;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
public class SecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain internalSecurityFilterChain(
            HttpSecurity http,
            @Value("${app.identity.service-username}") String serviceUsername,
            @Value("${app.identity.service-password}") String servicePassword,
            PasswordEncoder passwordEncoder,
            @Value("${app.security.require-https:true}") boolean requireHttps) {
        http
                .securityMatcher("/internal/**")
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .anyRequest().hasRole("SERVICE"))
                .authenticationProvider(daoAuthenticationProvider(
                        internalServiceUserDetails(serviceUsername, servicePassword, passwordEncoder),
                        passwordEncoder))
                .httpBasic(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (requireHttps) {
            http.redirectToHttps(https -> https.requestMatchers(
                    PathPatternRequestMatcher.withDefaults().matcher("/internal/**")));
        }

        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            IdentityAuthenticationProvider identityAuthenticationProvider,
            IdentityUnavailableAuthenticationEntryPoint authenticationEntryPoint,
            @Value("${app.security.require-https:true}") boolean requireHttps) {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/appointments", "/api/v1/appointments/**")
                        .hasAnyRole("MEDICO", "ENFERMEIRO", "PACIENTE")
                        .requestMatchers(HttpMethod.POST, "/api/v1/appointments", "/api/v1/appointments/**")
                        .hasAnyRole("MEDICO", "ENFERMEIRO")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/appointments", "/api/v1/appointments/**")
                        .hasAnyRole("MEDICO", "ENFERMEIRO")
                        .requestMatchers("/graphql").hasAnyRole("MEDICO", "PACIENTE")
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

    private UserDetailsService internalServiceUserDetails(
            String username, String password, PasswordEncoder passwordEncoder) {
        return new InMemoryUserDetailsManager(User.withUsername(username)
                .password(passwordEncoder.encode(password))
                .roles("SERVICE")
                .build());
    }

    private AuthenticationProvider daoAuthenticationProvider(
            UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }
}
