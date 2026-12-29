package com.ddrissq.sigdosi.iam.user.model;

import com.ddrissq.sigdosi.iam.user.support.UserProfileTestData;
import com.ddrissq.sigdosi.iam.user.support.UserTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserTest {

    @Test
    @DisplayName(value = "Asocia el perfil con el usuario en ambos sentidos")
    void givenProfile_whenSetProfile_thenLinksBothSides() {
        // Given
        User user = UserTestData.aUser()
                .build();
        UserProfile profile = UserProfileTestData.aProfile()
                .build();
        // When
        user.setProfile(profile);
        // Then
        assertThat(user.getProfile()).isSameAs(profile);
        assertThat(profile.getUser()).isSameAs(user);
    }

}
