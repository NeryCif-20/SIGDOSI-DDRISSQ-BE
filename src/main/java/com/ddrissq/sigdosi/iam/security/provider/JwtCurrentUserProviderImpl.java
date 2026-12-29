package com.ddrissq.sigdosi.iam.security.provider;

import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Component
public class JwtCurrentUserProviderImpl implements CurrentUserProvider {

    private final MessageService messageService;

    @Override
    public UUID getUserId() {
        String userId = getJwt().getSubject();
        if (userId == null) {
            throw new AuthenticationException(
                    IamErrorDescriptor.TOKEN_INVALID);
        }
        return UUID.fromString(userId);
    }

    @Override
    public List<String> getAuthorities() {
        return SecurityContextHolder.getContext()
                .getAuthentication()
                .getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }

    private Jwt getJwt() {
        Authentication auth = SecurityContextHolder
                .getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return jwtAuth.getToken();
        }
        throw new AuthenticationException(
                IamErrorDescriptor.CREDENTIALS_INVALID);
    }

}
