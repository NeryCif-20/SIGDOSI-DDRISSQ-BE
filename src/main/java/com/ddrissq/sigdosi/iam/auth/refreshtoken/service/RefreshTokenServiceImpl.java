package com.ddrissq.sigdosi.iam.auth.refreshtoken.service;

import com.ddrissq.sigdosi.iam.auth.configuration.AuthProperties;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshToken;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshTokenIssueResult;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.repository.RefreshTokenRepository;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.iam.exception.RefreshTokenReuseException;
import com.ddrissq.sigdosi.common.hash.service.HashService;
import com.ddrissq.sigdosi.iam.security.securetoken.service.SecureTokenService;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenRepository repository;
    private final SecureTokenService tokenService;
    private final AuthProperties props;
    private final HashService hashService;
    private final UserRepository userRepository;

    @Override
    public RefreshTokenIssueResult create(User user) {
        return issue(user);
    }

    @Override
    public RefreshTokenIssueResult rotate(RefreshToken refreshToken) {
        refreshToken.setRevokedAt(Instant.now());
        return issue(
                refreshToken.getUser(),
                refreshToken.getFamilyId());
    }

    @Override
    @Transactional(noRollbackFor = RefreshTokenReuseException.class)
    public RefreshToken getByTokenOrThrow(String token) {
        repository.findUserIdByTokenHash(hashService.digestHex(token, "SHA-256"))
                .ifPresent(userRepository::findSharedById);
        RefreshToken refreshToken = findLockingFamily(token)
                .orElseThrow(() -> new AuthenticationException(
                        IamErrorDescriptor.CREDENTIALS_INVALID));
        if (refreshToken.isRevoked()) {
            repository.revokeAllByFamilyId(refreshToken.getFamilyId());
            throw new RefreshTokenReuseException();
        }
        if (refreshToken.isExpired()) {
            throw new AuthenticationException(
                    IamErrorDescriptor.CREDENTIALS_INVALID);
        }
        return refreshToken;
    }

    @Override
    public void revokeFamilyByToken(String token) {
        findLockingFamily(token).ifPresent(refreshToken ->
                repository.revokeAllByFamilyId(refreshToken.getFamilyId()));
    }

    @Override
    public void revokeAllByUser(UUID userId) {
        repository.revokeAllByUserId(userId);
    }

    @Override
    public void deleteAllExpiredTokens() {
        repository.deleteAllExpired();
    }

    private Optional<RefreshToken> findLockingFamily(String token) {
        String tokenHash = hashService.digestHex(token, "SHA-256");
        return repository.findFamilyIdByTokenHash(tokenHash)
                .flatMap(familyId -> {
                    repository.findFirstByFamilyIdOrderByCreatedAtAscIdAsc(familyId);
                    return repository.findByTokenHash(tokenHash);
                });
    }

    private RefreshTokenIssueResult issue(User user) {
        return issue(user, null);
    }

    private RefreshTokenIssueResult issue(User user, UUID familyId) {
        String token = tokenService.generate();
        String tokenHash = hashService.digestHex(token, "SHA-256");;
        Instant expiresAt = Instant.now().plus(
                props.refreshToken().timeToLive());
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(expiresAt)
                .familyId(familyId != null
                        ? familyId
                        : UUID.randomUUID())
                .build();
        repository.save(refreshToken);
        return RefreshTokenIssueResult.builder()
                .token(token)
                .expiresAt(expiresAt)
                .build();
    }

}
