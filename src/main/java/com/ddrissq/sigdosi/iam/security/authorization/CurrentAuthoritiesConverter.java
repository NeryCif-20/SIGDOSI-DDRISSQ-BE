package com.ddrissq.sigdosi.iam.security.authorization;

import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Component
public class CurrentAuthoritiesConverter {

    private final UserRepository repository;

    public Collection<GrantedAuthority> convert(Jwt jwt) {
        List<UserAuthority> authorities = repository.findAuthoritiesById(toUserId(jwt.getSubject()));
        if (authorities.isEmpty()) {
            throw new InvalidBearerTokenException("Unknown subject");
        }
        if (authorities.getFirst().status() == UserStatus.DISABLED) {
            throw new DisabledException("User is disabled");
        }
        return authorities.stream()
                .filter(authority -> authority.module() != null)
                .<GrantedAuthority>map(authority -> new SimpleGrantedAuthority(
                        authority.module() + "_" + authority.action()))
                .toList();
    }

    private UUID toUserId(String subject) {
        if (subject == null) {
            throw new InvalidBearerTokenException("Missing subject");
        }
        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException ex) {
            throw new InvalidBearerTokenException("Invalid subject");
        }
    }
}
