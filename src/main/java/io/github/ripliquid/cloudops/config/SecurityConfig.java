package io.github.ripliquid.cloudops.config;

import java.time.Instant;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // Allow browser CORS preflight requests
                        .requestMatchers(
                                HttpMethod.OPTIONS,
                                "/**"
                        ).permitAll()

                        // Public health endpoint
                        .requestMatchers(
                                "/actuator/health"
                        ).permitAll()

                        // Admins and demo users can VIEW incidents
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/incidents/**"
                        ).hasAnyAuthority(
                                "GROUP_Admins",
                                "GROUP_DemoUsers"
                        )

                        // Admins and demo users can CREATE incidents
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/incidents/**"
                        ).hasAnyAuthority(
                                "GROUP_Admins",
                                "GROUP_DemoUsers"
                        )

                        // Only admins can EDIT incidents
                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/incidents/**"
                        ).hasAuthority(
                                "GROUP_Admins"
                        )

                        // Only admins can DELETE incidents
                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/incidents/**"
                        ).hasAuthority(
                                "GROUP_Admins"
                        )

                        .requestMatchers(HttpMethod.HEAD, "/api/incidents/**")
                        .hasAnyAuthority("GROUP_Admins", "GROUP_DemoUsers")
                        .requestMatchers("/api/incidents/**").denyAll()

                        // Everything else requires authentication
                        .anyRequest()
                        .authenticated()
                )

                .oauth2ResourceServer(
                        oauth2 -> oauth2.jwt(
                                jwt -> jwt
                                        .jwtAuthenticationConverter(
                                                jwtAuthenticationConverter()
                                        )
                        )
                );

        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer,
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
            @Value("${cloudops.security.cognito-client-id}") String clientId
    ) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(cognitoAccessTokenValidator(issuer, clientId));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> cognitoAccessTokenValidator(String issuer, String clientId) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                new JwtClaimValidator<Instant>("exp", Objects::nonNull),
                new JwtClaimValidator<String>("token_use", "access"::equals),
                new JwtClaimValidator<String>("client_id", clientId::equals)
        );
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter groupsConverter =
                new JwtGrantedAuthoritiesConverter();

        groupsConverter.setAuthoritiesClaimName(
                "cognito:groups"
        );

        groupsConverter.setAuthorityPrefix(
                "GROUP_"
        );

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(
                groupsConverter
        );

        return converter;
    }
}
