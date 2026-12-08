package com.ddrissq.sigdosi.iam.user.service;

import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.storage.model.StorageResource;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.common.util.ValueResolver;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthenticationException;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.service.RoleService;
import com.ddrissq.sigdosi.iam.security.provider.CurrentUserProvider;
import com.ddrissq.sigdosi.iam.user.dto.*;
import com.ddrissq.sigdosi.iam.user.error.UserErrorDescriptor;
import com.ddrissq.sigdosi.iam.user.mapper.UserMapper;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserProfile;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.specification.UserSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class UserServiceImpl implements UserService {

    private final UserRepository repository;
    private final UserMapper mapper;
    private final RoleService roleService;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserProvider currentUserProvider;
    private final StorageService storage;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public UserResponse get(UUID id) {
        User user = getByIdOrThrow(id);
        return mapper.toResponse(user);
    }

    @Override
    public UserResponse create(UserCreateRequest request) {
        validateEmail(request.email());
        validateCui(request.cui());
        validatePhoneNumber(request.phoneNumber());
        Role role = roleService.getByIdOrThrow(request.role());
        String passwordHash = passwordEncoder.encode(UUID.randomUUID().toString());
        User user = mapper.toUser(request);
        UserProfile profile = mapper.toProfile(request);
        user.setProfile(profile);
        user.setRole(role);
        user.setPasswordHash(passwordHash);
        user.setStatus(UserStatus.PENDING);
        User savedUser = repository.save(user);
        return mapper.toResponse(savedUser);
    }

    @Override
    public UserResponse update(UUID id, UserUpdateRequest request) {
        User user = getByIdOrThrow(id);
        Role role = ValueResolver.resolveByKey(
                request.role(),
                user.getRole(),
                Role::getId,
                roleService::getByIdOrThrow);
        user.setRole(role);
        UserStatus newStatus = request.status();
        UserStatus currentStatus = user.getStatus();
        boolean involvesPendingStatus = currentStatus == UserStatus.PENDING
                || newStatus == UserStatus.PENDING;
        if (involvesPendingStatus) {
            throw new BusinessRuleException(
                    UserErrorDescriptor.STATUS_NOT_ALLOWED,
                    currentStatus,
                    newStatus);
        }
        user.setStatus(newStatus);
        return updateUser(user, request);
    }

    @Override
    public Page<UserResponse> getAll(UserSearchRequest request, Pageable pageable) {
        Specification<User> spec = Specification.allOf(
                Specification.anyOf(
                        UserSpecification.hasEmail(request.search()),
                        UserSpecification.hasCui(request.search()),
                        UserSpecification.hasName(request.search()),
                        UserSpecification.hasPhoneNumber(request.search())
                ),
                UserSpecification.hasStatus(request.statuses()),
                UserSpecification.hasRole(request.roles()));
        return repository.findAll(spec, pageable)
                .map(mapper::toResponse);
    }

    @Override
    public UserResponse get() {
        UUID id = currentUserProvider.getUserId();
        return get(id);
    }

    @Override
    public UserResponse update(UserProfileUpdateRequest request) {
        UUID id = currentUserProvider.getUserId();
        User user = getByIdOrThrow(id);
        return updateUser(user, request);
    }

    @Override
    public UserResponse updateAvatar(UserAvatarUpdateRequest request) {
        UUID id = currentUserProvider.getUserId();
        User user = getByIdOrThrow(id);
        String avatar = storage.save(
                request.avatar(),
                StoragePath.forResource(
                        StorageResource.USERS,
                        id));
        String oldAvatar = user.getProfile().getAvatar();
        user.getProfile().setAvatar(avatar);
        if (oldAvatar != null) {
            eventPublisher.publishEvent(StorageDeletedEvent.builder()
                    .path(oldAvatar)
                    .build());
        }
        return mapper.toResponse(user);
    }

    @Override
    public UserResponse deleteAvatar() {
        UUID id = currentUserProvider.getUserId();
        User user = getByIdOrThrow(id);
        String avatar = user.getProfile().getAvatar();
        user.getProfile().setAvatar(null);
        if (avatar != null) {
            eventPublisher.publishEvent(StorageDeletedEvent.builder()
                    .path(avatar)
                    .build());
        }
        return mapper.toResponse(user);
    }

    @Override
    public void updatePassword(UserPasswordUpdateRequest request) {
        UUID id = currentUserProvider.getUserId();
        User user = getByIdOrThrow(id);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new AuthenticationException(
                    IamErrorDescriptor.CREDENTIALS_INVALID);
        }
        String newPasswordHash = passwordEncoder.encode(request.newPassword());
        user.setPasswordHash(newPasswordHash);
    }

    @Override
    public User getByIdOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        UserErrorDescriptor.NOT_FOUND));
    }

    @Override
    public User getByEmailOrThrow(String email) {
        return repository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        UserErrorDescriptor.NOT_FOUND));
    }

    private void validateEmail(String email) {
        validateEmail(email, null);
    }

    private void validateEmail(String email, UUID id) {
        boolean exists = id == null
                ? repository.existsByEmailIgnoreCase(email)
                : repository.existsByEmailIgnoreCaseAndIdNot(email, id);
        if (exists) {
            throw new ResourceAlreadyExistsException(
                    UserErrorDescriptor.EMAIL_ALREADY_EXISTS);
        }
    }

    private void validateCui(String cui) {
        validateCui(cui, null);
    }

    private void validateCui(String cui, UUID id) {
        boolean exists = id == null
                ? repository.existsByProfileCui(cui)
                : repository.existsByProfileCuiAndIdNot(cui, id);
        if (exists) {
            throw new ResourceAlreadyExistsException(
                    UserErrorDescriptor.CUI_ALREADY_EXISTS);
        }
    }

    private void validatePhoneNumber(String phoneNumber) {
        validatePhoneNumber(phoneNumber, null);
    }

    private void validatePhoneNumber(String phoneNumber, UUID id) {
        boolean exists = id == null
                ? repository.existsByProfilePhoneNumber(phoneNumber)
                : repository.existsByProfilePhoneNumberAndIdNot(phoneNumber, id);
        if (exists) {
            throw new ResourceAlreadyExistsException(
                    UserErrorDescriptor.PHONE_NUMBER_ALREADY_EXISTS);
        }
    }

    private UserResponse updateUser(User user, UserUpdateData request) {
        UUID id = user.getId();
        String email = ValueResolver.resolve(
                request.email(),
                user.getEmail()
        );
        validateEmail(email, id);
        String cui = ValueResolver.resolve(
                request.cui(),
                user.getProfile().getCui()
        );
        validateCui(cui, id);
        String phoneNumber = ValueResolver.resolve(
                request.phoneNumber(),
                user.getProfile().getPhoneNumber()
        );
        validatePhoneNumber(phoneNumber, id);
        mapper.update(request, user);
        return mapper.toResponse(user);
    }

}
