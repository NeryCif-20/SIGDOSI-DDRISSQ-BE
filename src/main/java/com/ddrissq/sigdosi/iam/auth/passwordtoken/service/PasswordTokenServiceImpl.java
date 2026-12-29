package com.ddrissq.sigdosi.iam.auth.passwordtoken.service;

import com.ddrissq.sigdosi.iam.auth.configuration.AuthProperties;
import com.ddrissq.sigdosi.iam.auth.model.PasswordSetupAction;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordToken;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordTokenCreateResult;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.repository.PasswordTokenRepository;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.security.securetoken.service.SecureTokenService;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class PasswordTokenServiceImpl implements PasswordTokenService {

    private final PasswordTokenRepository repository;
    private final SecureTokenService tokenService;
    private final AuthProperties props;
    private final HashService hashService;
    private final UserRepository userRepository;

    @Override
    public PasswordTokenCreateResult create(User user, PasswordSetupAction purpose) {
        repository.revokeAllActiveByUserId(user.getId());
        String token = tokenService.generate(32);
        String tokenHash = hashService.digestHex(token, "SHA-256");
        Instant expiresAt = Instant.now().plus(
                props.passwordToken().timeToLive());
        PasswordToken passwordToken = PasswordToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .purpose(purpose)
                .expiresAt(expiresAt)
                .build();
        repository.save(passwordToken);
        return PasswordTokenCreateResult.builder()
                .user(user)
                .token(token)
                .purpose(purpose)
                .expiresAt(expiresAt)
                .build();
    }

    @Override
    public PasswordToken getByTokenOrThrow(String token) {
        String tokenHash = hashService.digestHex(token, "SHA-256");
        repository.findUserIdByTokenHash(tokenHash)
                .ifPresent(userRepository::findLockedById);
        return repository.findValidByTokenHash(tokenHash)
                .orElseThrow(() -> new AuthenticationException(
                        IamErrorDescriptor.CREDENTIALS_INVALID));
    }

    @Override
    public void revokeAllByUser(UUID userId) {
        repository.revokeAllActiveByUserId(userId);
    }

    @Override
    public void deleteAllExpiredTokens() {
        repository.deleteAllExpired();
    }

}
