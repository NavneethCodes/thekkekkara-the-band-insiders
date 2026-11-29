
package com.thekkekkara.insiders.identity.service.impl;

import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.stereotype.Service;

import com.thekkekkara.insiders.identity.domain.UserCredentials;
import com.thekkekkara.insiders.identity.config.JwtTokenVersion;
import com.thekkekkara.insiders.identity.config.PasswordPolicy;
import com.thekkekkara.insiders.identity.repository.UserRepository;
import com.thekkekkara.insiders.identity.dto.auth.LoginRequest;
import com.thekkekkara.insiders.identity.dto.auth.LoginResponse;
import com.thekkekkara.insiders.identity.service.AuthenticationService;

@Service
public class AuthenticationServiceImpl implements AuthenticationService {

        private static final long ACCESS_TOKEN_EXPIRY_SECONDS = 900;

        private final UserRepository userRepository;
        private final PasswordEncoder passwordEncoder;
        private final JwtEncoder jwtEncoder;
        private final String jwtIssuerString;
        private final String jwtAudienceString;
        private final String dummyPasswordHash;

        public AuthenticationServiceImpl(
                        UserRepository userRepository,
                        PasswordEncoder passwordEncoder,
                        JwtEncoder jwtEncoder,
                        @Value("${JWT_ISSUER}") String jwtIssuerString,
                        @Value("${identity.jwt.audience}") String jwtAudienceString) {

                this.userRepository = userRepository;
                this.passwordEncoder = passwordEncoder;
                this.jwtEncoder = jwtEncoder;
                this.jwtIssuerString = jwtIssuerString;
                this.jwtAudienceString = jwtAudienceString;
                this.dummyPasswordHash = passwordEncoder.encode("non-account-dummy-verification-value");
        }

        @Override
        public LoginResponse login(LoginRequest loginRequest) {
                if (!PasswordPolicy.isValidLoginPassword(loginRequest.passwordString())) {
                        throw new BadCredentialsException("Invalid username or password");
                }
                UserCredentials user = this.userRepository.findForAuthenticationByUsername(loginRequest.usernameString())
                        .orElse(null);
                String hash = user == null || user.passwordHash() == null ? dummyPasswordHash : user.passwordHash();
                boolean matches;
                try {
                        matches = this.passwordEncoder.matches(loginRequest.passwordString(), hash);
                } catch (IllegalArgumentException exception) {
                        throw new BadCredentialsException("Invalid username or password");
                }
                if (user == null || !user.enabled() || user.locked() || user.passwordHash() == null || !matches) {
                        throw new BadCredentialsException("Invalid username or password");
                }
                boolean platformAdminBoolean = user.platformAdmin();

                Instant issuedAt = Instant.now();
                Instant expiresAt = issuedAt.plusSeconds(
                                ACCESS_TOKEN_EXPIRY_SECONDS);

                // Create the claims included in the signed JWT.
                JwtClaimsSet claims = JwtClaimsSet.builder()
                                .issuer(this.jwtIssuerString)
                                .subject(user.userId().toString())
                                .audience(List.of(this.jwtAudienceString))
                                .issuedAt(issuedAt)
                                .expiresAt(expiresAt)
                                .claim("username", user.username())
                                .claim(JwtTokenVersion.CLAIM, user.authVersion())
                                .claim("platform_admin", platformAdminBoolean)
                                .build();

                String accessToken = this.jwtEncoder
                                .encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
                                .getTokenValue();

                // Return the token and the admin status.
                return new LoginResponse(
                                accessToken,
                                "Bearer",
                                ACCESS_TOKEN_EXPIRY_SECONDS,
                                platformAdminBoolean);
        }
}
