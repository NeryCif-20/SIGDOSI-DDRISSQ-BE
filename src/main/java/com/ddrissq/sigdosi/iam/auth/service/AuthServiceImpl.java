package com.ddrissq.sigdosi.iam.auth.service;

import com.ddrissq.sigdosi.iam.auth.configuration.AuthProperties;
import com.ddrissq.sigdosi.iam.auth.dto.AuthIdentifyRequest;
import com.ddrissq.sigdosi.iam.auth.dto.AuthLoginRequest;
import com.ddrissq.sigdosi.iam.auth.dto.AuthPasswordSetupRequest;
import com.ddrissq.sigdosi.iam.auth.dto.AuthPasswordValidateRequest;
import com.ddrissq.sigdosi.iam.auth.flowtoken.model.FlowToken;
import com.ddrissq.sigdosi.iam.auth.flowtoken.model.FlowTokenCreateResult;
import com.ddrissq.sigdosi.iam.auth.flowtoken.service.FlowTokenService;
import com.ddrissq.sigdosi.iam.auth.mail.model.PasswordSetupMailData;
import com.ddrissq.sigdosi.iam.auth.mail.service.AuthMailService;
import com.ddrissq.sigdosi.iam.auth.model.*;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordToken;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.model.PasswordTokenCreateResult;
import com.ddrissq.sigdosi.iam.auth.passwordtoken.service.PasswordTokenService;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshToken;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.model.RefreshTokenIssueResult;
import com.ddrissq.sigdosi.iam.auth.refreshtoken.service.RefreshTokenService;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.iam.exception.RefreshTokenReuseException;
import com.ddrissq.sigdosi.iam.security.jwt.model.JwtGenerateData;
import com.ddrissq.sigdosi.iam.security.jwt.service.JwtService;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@RequiredArgsConstructor
@Service
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UserService userService;
    private final AuthProperties props;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final FlowTokenService flowTokenService;
    private final RefreshTokenService refreshTokenService;
    private final PasswordTokenService passwordTokenService;
    private final AuthMailService mailService;

    @Override
    public AuthIdentifyResult identify(AuthIdentifyRequest request) {
        User user = userService.getByEmailOrThrow(request.email());
        if (user.getStatus() == UserStatus.PENDING) {
            PasswordTokenCreateResult result = passwordTokenService.create(
                    user, PasswordSetupAction.SET);
            mailService.sendPasswordSetupMail(buildPasswordSetupMailData(result));
            return PasswordSetupRequired.builder().build();
        }
        FlowTokenCreateResult result = flowTokenService.create(user);
        return PasswordRequired.builder()
                .flowToken(result.token())
                .expiresAt(result.expiresAt())
                .build();
    }

    @Override
    public AuthResult login(String token, AuthLoginRequest request) {
        FlowToken flowToken = flowTokenService.getByTokenOrThrow(token);
        User user = flowToken.getUser();
        boolean passwordInvalid = !passwordEncoder.matches(
                request.password(),
                user.getPasswordHash());
        if (passwordInvalid) {
            throw new AuthenticationException(
                    IamErrorDescriptor.CREDENTIALS_INVALID);
        }
        validateNotDisabled(user);
        flowToken.setRevokedAt(Instant.now());
        RefreshTokenIssueResult result = refreshTokenService.create(user);
        return AuthResult.builder()
                .accessToken(issueAccessToken(user))
                .refreshToken(result.token())
                .expiresAt(result.expiresAt())
                .build();
    }

    @Override
    @Transactional(noRollbackFor = RefreshTokenReuseException.class)
    public AuthResult refresh(String token) {
        RefreshToken refreshToken = refreshTokenService.getByTokenOrThrow(token);
        validateNotDisabled(refreshToken.getUser());
        RefreshTokenIssueResult result = refreshTokenService.rotate(refreshToken);
        return AuthResult.builder()
                .accessToken(issueAccessToken(refreshToken.getUser()))
                .refreshToken(result.token())
                .expiresAt(result.expiresAt())
                .build();
    }

    @Override
    public void sendForgotPasswordMail(String token) {
        FlowToken flowToken = flowTokenService.getByTokenOrThrow(token);
        User user = flowToken.getUser();
        if (user.getStatus() != UserStatus.DISABLED) {
            PasswordTokenCreateResult result = passwordTokenService.create(
                    user, PasswordSetupAction.RESET);
            mailService.sendPasswordSetupMail(buildPasswordSetupMailData(result));
        }
        flowToken.setRevokedAt(Instant.now());
    }

    @Override
    public void validatePasswordToken(AuthPasswordValidateRequest request) {
        passwordTokenService.getByTokenOrThrow(request.token());
    }

    @Override
    public AuthResult setupPassword(AuthPasswordSetupRequest request) {
        PasswordToken passwordToken = passwordTokenService
                .getByTokenOrThrow(request.token());
        User user = passwordToken.getUser();
        validateNotDisabled(user);
        String newPasswordHash = passwordEncoder.encode(request.newPassword());
        user.setPasswordHash(newPasswordHash);
        if (user.getStatus() == UserStatus.PENDING) {
            user.setStatus(UserStatus.ACTIVE);
        }
        passwordToken.setRevokedAt(Instant.now());
        RefreshTokenIssueResult result = refreshTokenService.create(user);
        return AuthResult.builder()
                .accessToken(issueAccessToken(user))
                .refreshToken(result.token())
                .expiresAt(result.expiresAt())
                .build();
    }

    @Override
    public void logout(String token) {
        refreshTokenService.revokeFamilyByToken(token);
    }

    private void validateNotDisabled(User user) {
        if (user.getStatus() == UserStatus.DISABLED) {
            throw new AuthenticationException(
                    IamErrorDescriptor.AUTHENTICATION_DISABLED);
        }
    }

    private String issueAccessToken(User user) {
        Duration timeToLive = props.accessToken().timeToLive();
        JwtGenerateData params = JwtGenerateData.builder()
                .subject(user.getId().toString())
                .timeToLive(timeToLive)
                .build();
        return jwtService.generate(params);
    }

    private PasswordSetupMailData buildPasswordSetupMailData(PasswordTokenCreateResult result) {
        return PasswordSetupMailData.builder()
                .to(result.user().getEmail())
                .name(result.user().getProfile().getFullName())
                .action(result.purpose())
                .token(result.token())
                .expiresAt(result.expiresAt())
                .build();
    }

}
