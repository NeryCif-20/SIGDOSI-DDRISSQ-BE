package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.specification;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.repository.HealthFacilityTypeRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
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

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class HealthFacilityTypeSpecificationTest {

    private final HealthFacilityTypeRepository repository;

    private HealthFacilityType first;
    private HealthFacilityType second;

    @BeforeEach
    void setUp() {
        first = repository.save(HealthFacilityTypeTestData.aType().build());
        second = repository.save(HealthFacilityTypeTestData.aType()
                .code(DIFFERENT_CODE)
                .name(DIFFERENT_NAME)
                .build());
    }

    @Test
    @DisplayName(value = "Filtra por parte del código o del nombre ignorando mayúsculas y espacios")
    void givenPartialValue_whenFindAll_thenReturnsMatchingTypes() {
        // When + Then
        assertThat(repository.findAll(HealthFacilityTypeSpecification.hasCode(" sm "))).containsExactly(first);
        assertThat(repository.findAll(HealthFacilityTypeSpecification.hasName(" EXAM "))).containsExactly(second);
    }

    @Test
    @DisplayName(value = "La búsqueda combinada encuentra coincidencias en cualquiera de los dos campos")
    void givenSearch_whenCombinedWithOr_thenMatchesCodeOrName() {
        // When + Then
        assertThat(search("exm")).containsExactly(second);
        assertThat(search("sample")).containsExactly(first);
        assertThat(search("type")).containsExactlyInAnyOrder(first, second);
        assertThat(search("zzz")).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    @DisplayName(value = "La búsqueda combinada nula o blanca devuelve todos los tipos")
    void givenBlankSearch_whenCombinedWithOr_thenReturnsAll(String value) {
        // When + Then
        assertThat(search(value)).containsExactlyInAnyOrder(first, second);
    }

    private List<HealthFacilityType> search(String value) {
        return repository.findAll(Specification.anyOf(
                HealthFacilityTypeSpecification.hasCode(value),
                HealthFacilityTypeSpecification.hasName(value)));
    }

}
