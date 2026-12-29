package com.ddrissq.sigdosi.iam.user.specification;

import com.ddrissq.sigdosi.iam.role.model.Role;
import com.ddrissq.sigdosi.iam.role.repository.RoleRepository;
import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.repository.UserRepository;
import com.ddrissq.sigdosi.iam.user.support.UserProfileTestData;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Set;

import static com.ddrissq.sigdosi.iam.role.support.RoleTestConstants.DIFFERENT_NAME;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class UserSpecificationTest {

    private final UserRepository repository;
    private final RoleRepository roleRepository;

    private User user;
    private User otherUser;

    @BeforeEach
    void setUp() {
        user = save(EMAIL, CUI, FIRST_NAME, PHONE_NUMBER, UserStatus.ACTIVE,
                roleRepository.save(RoleTestData.aRole().build()));
        otherUser = save(DIFFERENT_EMAIL, DIFFERENT_CUI, "Other", DIFFERENT_PHONE_NUMBER, UserStatus.DISABLED,
                roleRepository.save(RoleTestData.aRole().name(DIFFERENT_NAME).build()));
    }

    @Test
    @DisplayName(value = "Filtra por correo ignorando mayúsculas y espacios")
    void givenEmail_whenFindAll_thenReturnsMatchingUsers() {
        // Given
        Specification<User> spec = UserSpecification.hasEmail(" SAMPLE@ ");
        // When
        List<User> users = repository.findAll(spec);
        // Then
        assertThat(users).containsExactly(user);
    }

    @Test
    @DisplayName(value = "Filtra por una parte del CUI")
    void givenCui_whenFindAll_thenReturnsMatchingUsers() {
        // Given
        Specification<User> spec = UserSpecification.hasCui(" 98765 ");
        // When
        List<User> users = repository.findAll(spec);
        // Then
        assertThat(users).containsExactly(otherUser);
    }

    @Test
    @DisplayName(value = "Filtra por nombre o apellido ignorando mayúsculas")
    void givenName_whenFindAll_thenReturnsMatchingUsers() {
        // Given
        Specification<User> firstNameSpec = UserSpecification.hasName("OTHER");
        Specification<User> lastNameSpec = UserSpecification.hasName(LAST_NAME.toLowerCase());
        // When
        List<User> byFirstName = repository.findAll(firstNameSpec);
        List<User> byLastName = repository.findAll(lastNameSpec);
        // Then
        assertThat(byFirstName).containsExactly(otherUser);
        assertThat(byLastName).containsExactlyInAnyOrder(user, otherUser);
    }

    @Test
    @DisplayName(value = "Filtra por una parte del teléfono")
    void givenPhoneNumber_whenFindAll_thenReturnsMatchingUsers() {
        // Given
        Specification<User> spec = UserSpecification.hasPhoneNumber("8765432");
        // When
        List<User> users = repository.findAll(spec);
        // Then
        assertThat(users).containsExactly(otherUser);
    }

    @Test
    @DisplayName(value = "Filtra por los estados solicitados")
    void givenStatuses_whenFindAll_thenReturnsMatchingUsers() {
        // Given
        Specification<User> disabledSpec = UserSpecification.hasStatus(Set.of(UserStatus.DISABLED));
        Specification<User> emptySpec = UserSpecification.hasStatus(Set.of());
        // When
        List<User> disabled = repository.findAll(disabledSpec);
        List<User> unfiltered = repository.findAll(emptySpec);
        // Then
        assertThat(disabled).containsExactly(otherUser);
        assertThat(unfiltered).containsExactlyInAnyOrder(user, otherUser);
    }

    @Test
    @DisplayName(value = "Filtra por los roles solicitados")
    void givenRoles_whenFindAll_thenReturnsMatchingUsers() {
        // Given
        Specification<User> roleSpec = UserSpecification.hasRole(Set.of(user.getRole().getId()));
        Specification<User> emptySpec = UserSpecification.hasRole(Set.of());
        // When
        List<User> byRole = repository.findAll(roleSpec);
        List<User> unfiltered = repository.findAll(emptySpec);
        // Then
        assertThat(byRole).containsExactly(user);
        assertThat(unfiltered).containsExactlyInAnyOrder(user, otherUser);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    @DisplayName(value = "Ignora los filtros de texto nulos o blancos")
    void givenNullOrBlankText_whenFindAll_thenReturnsAllUsers(String value) {
        // Given
        Specification<User> spec = Specification.allOf(
                UserSpecification.hasEmail(value),
                UserSpecification.hasCui(value),
                UserSpecification.hasName(value),
                UserSpecification.hasPhoneNumber(value));
        // When
        List<User> users = repository.findAll(spec);
        // Then
        assertThat(users).containsExactlyInAnyOrder(user, otherUser);
    }

    private User save(
            String email,
            String cui,
            String firstName,
            String phoneNumber,
            UserStatus status,
            Role role) {
        User saved = UserTestData.aUser()
                .email(email)
                .status(status)
                .role(role)
                .build();
        saved.setProfile(UserProfileTestData.aProfile()
                .cui(cui)
                .firstName(firstName)
                .phoneNumber(phoneNumber)
                .build());
        return repository.saveAndFlush(saved);
    }

}
