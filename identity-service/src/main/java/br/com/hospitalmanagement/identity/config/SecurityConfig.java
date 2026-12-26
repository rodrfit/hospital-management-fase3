package br.com.hospitalmanagement.identity.config;

import br.com.hospitalmanagement.identity.infrastructure.IdentityUserRepository;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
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
            PasswordEncoder passwordEncoder,
            @Value("${app.security.internal-username}") String serviceUsername,
            @Value("${app.security.internal-password}") String servicePassword,
            @Value("${app.security.require-https:true}") boolean requireHttps) {
        http
                .securityMatcher("/internal/**")
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .anyRequest().hasRole("SERVICE"))
                .authenticationProvider(daoAuthenticationProvider(
                        serviceUserDetailsService(serviceUsername, servicePassword, passwordEncoder), passwordEncoder))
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
    SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            UserDetailsService identityUserDetailsService,
            PasswordEncoder passwordEncoder,
            @Value("${app.security.require-https:true}") boolean requireHttps) {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/api/v1/me").authenticated()
                        .requestMatchers("/api/v1/users", "/api/v1/users/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .authenticationProvider(daoAuthenticationProvider(
                        identityUserDetailsService, passwordEncoder))
                .httpBasic(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (requireHttps) {
            http.redirectToHttps(https -> https.requestMatchers(
                    PathPatternRequestMatcher.withDefaults().matcher("/api/**")));
        }

        return http.build();
    }

    @Bean
    UserDetailsService identityUserDetailsService(IdentityUserRepository userRepository) {
        return username -> userRepository.findByUsernameIgnoreCase(username)
                .map(identityUser -> User.withUsername(identityUser.getUsername())
                        .password(identityUser.getPasswordHash())
                        .roles(identityUser.getRole().name())
                        .disabled(!identityUser.isActive())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    private UserDetailsService serviceUserDetailsService(
            String username,
            String password,
            PasswordEncoder passwordEncoder) {
        return new InMemoryUserDetailsManager(User.withUsername(username)
                .password(passwordEncoder.encode(password))
                .roles("SERVICE")
                .build());
    }

    private DaoAuthenticationProvider daoAuthenticationProvider(
            UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }
}
