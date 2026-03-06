package com.gaurav.fhir.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * SMART on FHIR Security Configuration.
 *
 * SMART on FHIR (Substitutable Medical Applications, Reusable Technologies)
 * is the OAuth2 profile for FHIR APIs. It defines scopes like:
 *   - patient.read     → read patient resources
 *   - patient.write    → create/update patient resources
 *   - observation.read → read observations
 *   - launch/patient   → EHR launch context
 *
 * JWT tokens are validated against the configured OAuth2 issuer (e.g., Keycloak, Azure AD).
 * Scopes are extracted from the JWT 'scope' claim and used for method-level security.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // FHIR APIs are stateless — no session
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Disable CSRF — stateless JWT API
                .csrf(AbstractHttpConfigurer::disable)

                .authorizeHttpRequests(auth -> auth
                        // Public: health check, API docs, metrics
                        .requestMatchers("/actuator/health/**").permitAll()
                        .requestMatchers("/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()

                        // FHIR capability statement (server metadata)
                        .requestMatchers(HttpMethod.GET, "/fhir/r4/metadata").permitAll()

                        // All FHIR endpoints require authentication
                        .requestMatchers("/fhir/r4/**").authenticated()

                        .anyRequest().authenticated()
                )

                // SMART on FHIR: validate JWT Bearer tokens
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(smartOnFhirAuthConverter()))
                )

                .build();
    }

    /**
     * Custom JWT converter that extracts SMART on FHIR scopes from JWT 'scope' claim.
     * Scopes are prefixed with 'SCOPE_' for use with @PreAuthorize('hasAuthority(SCOPE_patient.read)')
     */
    @Bean
    public JwtAuthenticationConverter smartOnFhirAuthConverter() {
        JwtGrantedAuthoritiesConverter grantedAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();
        // SMART on FHIR uses 'scope' claim (space-separated)
        grantedAuthoritiesConverter.setAuthoritiesClaimName("scope");
        grantedAuthoritiesConverter.setAuthorityPrefix("SCOPE_");

        JwtAuthenticationConverter jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(grantedAuthoritiesConverter);
        return jwtConverter;
    }
}
