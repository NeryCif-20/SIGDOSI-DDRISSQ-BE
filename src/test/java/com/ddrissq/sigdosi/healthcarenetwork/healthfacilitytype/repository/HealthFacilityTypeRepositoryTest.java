package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.repository;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@JpaTest
class HealthFacilityTypeRepositoryTest {

    private final HealthFacilityTypeRepository repository;

    private HealthFacilityType existing;

    @BeforeEach
    void setUp() {
        existing = repository.saveAndFlush(HealthFacilityTypeTestData.aType().build());
    }

    @Test
    @DisplayName(value = "Reconoce un código existente ignorando mayúsculas")
    void givenExistingCode_whenExistsByCode_thenReturnsTrueIgnoringCase() {
        // When + Then
        assertThat(repository.existsByCodeIgnoreCase(CODE.toLowerCase())).isTrue();
        assertThat(repository.existsByCodeIgnoreCase(DIFFERENT_CODE)).isFalse();
    }

    @Test
    @DisplayName(value = "Excluye el propio tipo al comprobar códigos duplicados")
    void givenOwnId_whenExistsByCodeAndIdNot_thenExcludesIt() {
        // When + Then
        assertThat(repository.existsByCodeIgnoreCaseAndIdNot(CODE, existing.getId())).isFalse();
        assertThat(repository.existsByCodeIgnoreCaseAndIdNot(CODE, DIFFERENT_ID)).isTrue();
    }

    @Test
    @DisplayName(value = "La base de datos impide códigos repetidos pero admite nombres repetidos")
    void givenDuplicates_whenSave_thenOnlyCodeIsUnique() {
        // Given
        repository.saveAndFlush(HealthFacilityTypeTestData.aType().code(DIFFERENT_CODE).build());
        HealthFacilityType duplicate = HealthFacilityTypeTestData.aType().name(DIFFERENT_NAME).build();
        // When + Then
        assertThatThrownBy(() -> repository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

}
