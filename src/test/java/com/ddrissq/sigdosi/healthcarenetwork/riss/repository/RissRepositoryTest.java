package com.ddrissq.sigdosi.healthcarenetwork.riss.repository;

import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@JpaTest
class RissRepositoryTest {

    private final RissRepository repository;
    private final DmsRepository dmsRepository;

    private Dms dms;
    private Dms otherDms;
    private Riss existing;

    @BeforeEach
    void setUp() {
        dms = dmsRepository.save(DmsTestData.aDms().build());
        otherDms = dmsRepository.save(DmsTestData.aDms().name(DmsTestConstants.DIFFERENT_NAME).build());
        existing = repository.saveAndFlush(RissTestData.aRiss().dms(dms).build());
    }

    @Test
    @DisplayName(value = "Reconoce el nombre solo dentro de su DMS e ignorando mayúsculas")
    void givenExistingName_whenExistsByDmsAndName_thenIsScopedToTheDms() {
        // When + Then
        assertThat(repository.existsByDmsIdAndNameIgnoreCase(dms.getId(), NAME.toUpperCase())).isTrue();
        assertThat(repository.existsByDmsIdAndNameIgnoreCase(otherDms.getId(), NAME)).isFalse();
    }

    @Test
    @DisplayName(value = "Excluye la propia RISS al comprobar nombres duplicados")
    void givenOwnId_whenExistsByDmsAndNameAndIdNot_thenExcludesIt() {
        // When + Then
        assertThat(repository.existsByDmsIdAndNameIgnoreCaseAndIdNot(dms.getId(), NAME, existing.getId()))
                .isFalse();
        assertThat(repository.existsByDmsIdAndNameIgnoreCaseAndIdNot(dms.getId(), NAME, DIFFERENT_ID))
                .isTrue();
    }

    @Test
    @DisplayName(value = "La base de datos admite el mismo nombre en otro DMS pero no en el mismo")
    void givenSameName_whenSave_thenConstraintIsScopedToTheDms() {
        // Given
        repository.saveAndFlush(RissTestData.aRiss().dms(otherDms).build());
        Riss duplicate = RissTestData.aRiss().dms(dms).build();
        // When + Then
        assertThatThrownBy(() -> repository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

}
