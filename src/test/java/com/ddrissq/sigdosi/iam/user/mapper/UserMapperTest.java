package com.ddrissq.sigdosi.iam.user.mapper;

import com.ddrissq.sigdosi.iam.role.support.RoleTestData;
import com.ddrissq.sigdosi.iam.user.dto.UserCreateRequest;
import com.ddrissq.sigdosi.iam.user.dto.UserResponse;
import com.ddrissq.sigdosi.iam.user.model.User;
import com.ddrissq.sigdosi.iam.user.model.UserProfile;
import com.ddrissq.sigdosi.iam.user.model.UserStatus;
import com.ddrissq.sigdosi.iam.user.support.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

class UserMapperTest {

    private final UserMapper mapper = new UserMapperImpl();

    @Test
    @DisplayName(value = "Mapea el DTO de creación normalizando el correo y sin rol ni estado")
    void givenCreateRequest_whenToUser_thenNormalizesEmail() {
        // Given
        UserCreateRequest request = UserCreateRequestTestData.aRequest()
                .email(" " + EMAIL.toUpperCase() + " ")
                .build();
        // When
        User user = mapper.toUser(request);
        // Then
        assertThat(user.getEmail()).isEqualTo(EMAIL);
        assertThat(user.getRole()).isNull();
        assertThat(user.getStatus()).isNull();
        assertThat(user.getPasswordHash()).isNull();
    }

    @Test
    @DisplayName(value = "Mapea el DTO de creación a un perfil sin avatar")
    void givenCreateRequest_whenToProfile_thenMapsPersonalData() {
        // When
        UserProfile profile = mapper.toProfile(UserCreateRequestTestData.aRequest().build());
        // Then
        assertThat(profile.getCui()).isEqualTo(CUI);
        assertThat(profile.getPhoneNumber()).isEqualTo(PHONE_NUMBER);
        assertThat(profile.getAvatar()).isNull();
    }

    @Test
    @DisplayName(value = "Mapea un usuario con su perfil y rol a su DTO de respuesta")
    void givenUserEntity_whenToResponse_thenMapsProfileAndRole() {
        // Given
        User user = user();
        user.getProfile().setFirstName("sample name");
        // When
        UserResponse response = mapper.toResponse(user);
        // Then
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.firstName()).isEqualTo("Sample Name");
        assertThat(response.cui()).isEqualTo(CUI);
        assertThat(response.role().name()).isEqualTo(user.getRole().getName());
    }

    @Test
    @DisplayName(value = "La actualización administrativa conserva los campos omitidos, el rol y el estado")
    void givenPartialUpdateRequest_whenUpdate_thenKeepsOmittedFields() {
        // Given
        User user = user();
        // When
        mapper.update(UserUpdateRequestTestData.aRequest()
                .firstName("other")
                .status(UserStatus.DISABLED)
                .build(), user);
        // Then
        assertThat(user.getProfile().getFirstName()).isEqualTo("Other");
        assertThat(user.getProfile().getPhoneNumber()).isEqualTo(PHONE_NUMBER);
        assertThat(user.getEmail()).isEqualTo(EMAIL);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    @DisplayName(value = "Las dos actualizaciones guardan el correo en minúsculas")
    void givenUpperCaseEmail_whenUpdate_thenStoresItInLowerCase() {
        // Given
        User administered = user();
        User own = user();
        // When
        mapper.update(UserUpdateRequestTestData.aRequest()
                .email("Other@Example.Test")
                .build(), administered);
        mapper.update(UserProfileUpdateRequestTestData.aRequest()
                .email("Other@Example.Test")
                .build(), own);
        // Then
        assertThat(administered.getEmail()).isEqualTo("other@example.test");
        assertThat(own.getEmail()).isEqualTo("other@example.test");
    }

    @Test
    @DisplayName(value = "Una cadena vacía elimina el teléfono en la actualización del perfil propio")
    void givenEmptyPhoneNumber_whenUpdate_thenRemovesIt() {
        // Given
        User user = user();
        // When
        mapper.update(UserProfileUpdateRequestTestData.aRequest()
                .phoneNumber("")
                .build(), user);
        // Then
        assertThat(user.getProfile().getPhoneNumber()).isNull();
        assertThat(user.getProfile().getFirstName()).isEqualTo(FIRST_NAME);
    }

    private User user() {
        User user = UserTestData.aUser()
                .role(RoleTestData.aRole().build())
                .build();
        user.setProfile(UserProfileTestData.aProfile().build());
        return user;
    }

}
