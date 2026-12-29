package com.ddrissq.sigdosi.iam.security.authorization;

import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import com.ddrissq.sigdosi.iam.exception.AuthorizationException;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import com.ddrissq.sigdosi.iam.permission.model.PermissionCatalog;
import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.security.provider.CurrentUserProvider;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class PrivilegePolicy {

    private final UserRepository repository;
    private final CurrentUserProvider currentUserProvider;

    public Actor lockAndLoadActor(String... requiredAnyOf) {
        repository.lockAdministration();
        User user = repository.findById(currentUserProvider.getUserId())
                .orElseThrow(() -> new AccessDeniedException("Unknown actor"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AccessDeniedException("Inactive actor");
        }
        Set<String> authorities = repository.findAuthoritiesById(user.getId()).stream()
                .filter(authority -> authority.module() != null)
                .map(authority -> authority.module() + "_" + authority.action())
                .collect(Collectors.toSet());
        if (Arrays.stream(requiredAnyOf).noneMatch(authorities::contains)) {
            throw new AccessDeniedException("Missing authority " + String.join(" or ", requiredAnyOf));
        }
        return new Actor(user.getId(), user.getRole().getId(), authorities);
    }

    public record Actor(
            UUID userId,
            UUID roleId,
            Set<String> authorities
    ) {

        public void require(String authority) {
            if (!authorities.contains(authority)) {
                throw new AccessDeniedException("Missing authority " + authority);
            }
        }

        public boolean isEquivalentTo(Role role) {
            Set<String> own = authorities.stream()
                    .filter(PermissionCatalog.AUTHORITIES::contains)
                    .collect(Collectors.toSet());
            Set<String> other = role.getPermissions().stream()
                    .filter(PermissionCatalog::contains)
                    .map(Permission::getAuthority)
                    .collect(Collectors.toSet());
            return own.equals(other);
        }

        public void requireCovers(Role role) {
            requireCovers(role.getPermissions());
        }

        public void requireCovers(Collection<Permission> permissions) {
            boolean exceeds = permissions.stream()
                    .filter(PermissionCatalog::contains)
                    .anyMatch(permission -> !authorities.contains(permission.getAuthority()));
            if (exceeds) {
                throw new AuthorizationException(IamErrorDescriptor.PRIVILEGE_EXCEEDED);
            }
        }
    }
}
