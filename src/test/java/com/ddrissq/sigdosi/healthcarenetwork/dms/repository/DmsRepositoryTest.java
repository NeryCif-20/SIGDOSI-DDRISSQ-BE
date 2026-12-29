package com.ddrissq.sigdosi.healthcarenetwork.dms.repository;

import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@JpaTest
class DmsRepositoryTest {

    private final DmsRepository repository;

    private Dms existing;

    @BeforeEach
    void setUp() {
        existing = repository.saveAndFlush(DmsTestData.aDms().build());
    }

    @Test
    @DisplayName(value = "Reconoce un nombre existente ignorando mayúsculas")
    void givenExistingName_whenExistsByName_thenReturnsTrueIgnoringCase() {
        // When + Then
        assertThat(repository.existsByNameIgnoreCase(NAME.toUpperCase())).isTrue();
        assertThat(repository.existsByNameIgnoreCase(DIFFERENT_NAME)).isFalse();
    }

    @Test
    @DisplayName(value = "Excluye el propio DMS al comprobar nombres duplicados")
    void givenOwnId_whenExistsByNameAndIdNot_thenExcludesIt() {
        // When + Then
        assertThat(repository.existsByNameIgnoreCaseAndIdNot(NAME, existing.getId())).isFalse();
        assertThat(repository.existsByNameIgnoreCaseAndIdNot(NAME, DIFFERENT_ID)).isTrue();
    }

    @Test
    @DisplayName(value = "La base de datos impide dos DMS con el mismo nombre")
    void givenDuplicateName_whenSave_thenViolatesConstraint() {
        // Given
        Dms duplicate = DmsTestData.aDms().build();
        // When + Then
        assertThatThrownBy(() -> repository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

}
