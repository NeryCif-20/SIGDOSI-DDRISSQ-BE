package com.ddrissq.sigdosi.healthcarenetwork.riss.specification;

import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.repository.RissRepository;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class RissSpecificationTest {

    private final RissRepository repository;
    private final DmsRepository dmsRepository;

    private Dms firstDms;
    private Dms secondDms;
    private Riss first;
    private Riss second;

    @BeforeEach
    void setUp() {
        firstDms = dmsRepository.save(DmsTestData.aDms().build());
        secondDms = dmsRepository.save(DmsTestData.aDms().name(DmsTestConstants.DIFFERENT_NAME).build());
        first = repository.save(RissTestData.aRiss().dms(firstDms).build());
        second = repository.save(RissTestData.aRiss().name(DIFFERENT_NAME).dms(secondDms).build());
    }

    @Test
    @DisplayName(value = "Filtra por parte del nombre ignorando mayúsculas y espacios")
    void givenPartialName_whenFindAll_thenReturnsMatchingRiss() {
        // When
        List<Riss> result = repository.findAll(RissSpecification.hasName(" SAMP "));
        // Then
        assertThat(result).containsExactly(first);
    }

    @Test
    @DisplayName(value = "Filtra por uno o varios DMS y no restringe cuando no se indica ninguno")
    void givenDms_whenFindAll_thenReturnsTheirRiss() {
        // When + Then
        assertThat(repository.findAll(RissSpecification.hasDms(Set.of(secondDms.getId()))))
                .containsExactly(second);
        assertThat(repository.findAll(RissSpecification.hasDms(Set.of(firstDms.getId(), secondDms.getId()))))
                .containsExactlyInAnyOrder(first, second);
        assertThat(repository.findAll(RissSpecification.hasDms(Set.of())))
                .containsExactlyInAnyOrder(first, second);
        assertThat(repository.findAll(RissSpecification.hasDms(null)))
                .containsExactlyInAnyOrder(first, second);
        assertThat(repository.findAll(RissSpecification.hasDms(Set.of(UUID.randomUUID()))))
                .isEmpty();
    }

    @Test
    @DisplayName(value = "Combina nombre y DMS exigiendo ambos")
    void givenNameAndDms_whenFindAll_thenRequiresBoth() {
        // Given
        Specification<Riss> matching = Specification.allOf(
                RissSpecification.hasName(NAME),
                RissSpecification.hasDms(Set.of(firstDms.getId())));
        Specification<Riss> contradictory = Specification.allOf(
                RissSpecification.hasName(NAME),
                RissSpecification.hasDms(Set.of(secondDms.getId())));
        // When + Then
        assertThat(repository.findAll(matching)).containsExactly(first);
        assertThat(repository.findAll(contradictory)).isEmpty();
    }

}
