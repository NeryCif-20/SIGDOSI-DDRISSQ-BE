package com.ddrissq.sigdosi.healthcarenetwork.dms.specification;

import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class DmsSpecificationTest {

    private final DmsRepository repository;

    @Test
    @DisplayName(value = "Filtra por parte del nombre ignorando mayúsculas y espacios")
    void givenPartialName_whenFindAll_thenReturnsMatchingDms() {
        // Given
        Dms expected = repository.save(DmsTestData.aDms().build());
        repository.save(DmsTestData.aDms().name(DIFFERENT_NAME).build());
        // When
        List<Dms> result = repository.findAll(DmsSpecification.hasName("  SAMP "));
        // Then
        assertThat(result).containsExactly(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    @DisplayName(value = "Devuelve todos los DMS cuando la búsqueda es nula o blanca")
    void givenBlankName_whenFindAll_thenReturnsAll(String name) {
        // Given
        Dms first = repository.save(DmsTestData.aDms().build());
        Dms second = repository.save(DmsTestData.aDms().name(DIFFERENT_NAME).build());
        // When
        List<Dms> result = repository.findAll(DmsSpecification.hasName(name));
        // Then
        assertThat(result).containsExactlyInAnyOrder(first, second);
    }

    @Test
    @DisplayName(value = "Devuelve una lista vacía cuando ningún nombre coincide")
    void givenNonMatchingName_whenFindAll_thenReturnsEmpty() {
        // Given
        repository.save(DmsTestData.aDms().build());
        // When
        List<Dms> result = repository.findAll(DmsSpecification.hasName(DIFFERENT_NAME));
        // Then
        assertThat(result).isEmpty();
    }

}
