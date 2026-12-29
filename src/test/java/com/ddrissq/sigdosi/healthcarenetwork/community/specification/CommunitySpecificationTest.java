package com.ddrissq.sigdosi.healthcarenetwork.community.specification;

import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.repository.CommunityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.repository.RissRepository;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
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

import static com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class CommunitySpecificationTest {

    private final CommunityRepository repository;
    private final RissRepository rissRepository;
    private final DmsRepository dmsRepository;

    private Riss firstRiss;
    private Riss secondRiss;
    private Community first;
    private Community second;

    @BeforeEach
    void setUp() {
        Dms firstDms = dmsRepository.save(DmsTestData.aDms().build());
        Dms secondDms = dmsRepository.save(DmsTestData.aDms().name(DmsTestConstants.DIFFERENT_NAME).build());
        firstRiss = rissRepository.save(RissTestData.aRiss().dms(firstDms).build());
        secondRiss = rissRepository.save(
                RissTestData.aRiss().name(RissTestConstants.DIFFERENT_NAME).dms(secondDms).build());
        first = repository.save(CommunityTestData.aCommunity().riss(firstRiss).build());
        second = repository.save(CommunityTestData.aCommunity()
                .riss(secondRiss)
                .name(DIFFERENT_NAME)
                .territory(DIFFERENT_TERRITORY)
                .sector(DIFFERENT_SECTOR)
                .population(DIFFERENT_POPULATION)
                .build());
    }

    @Test
    @DisplayName(value = "Filtra por parte del nombre, territorio y sector")
    void givenSimpleFilters_whenFindAll_thenReturnsMatchingCommunities() {
        // When + Then
        assertThat(find(CommunitySpecification.hasName(" SAMP "))).containsExactly(first);
        assertThat(find(CommunitySpecification.hasTerritory(DIFFERENT_TERRITORY))).containsExactly(second);
        assertThat(find(CommunitySpecification.hasSector(" b "))).containsExactly(second);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    @DisplayName(value = "No restringe cuando los filtros de texto son nulos o blancos")
    void givenBlankTextFilters_whenFindAll_thenReturnsAll(String value) {
        // When + Then
        assertThat(find(CommunitySpecification.hasName(value))).containsExactlyInAnyOrder(first, second);
        assertThat(find(CommunitySpecification.hasSector(value))).containsExactlyInAnyOrder(first, second);
    }

    @Test
    @DisplayName(value = "Filtra la población con límites inclusivos, uno o ambos")
    void givenPopulationBounds_whenFindAll_thenIncludesTheLimits() {
        // When + Then
        assertThat(find(CommunitySpecification.populationBetween(DIFFERENT_POPULATION, null)))
                .containsExactly(second);
        assertThat(find(CommunitySpecification.populationBetween(null, POPULATION)))
                .containsExactly(first);
        assertThat(find(CommunitySpecification.populationBetween(POPULATION, DIFFERENT_POPULATION)))
                .containsExactlyInAnyOrder(first, second);
        assertThat(find(CommunitySpecification.populationBetween(POPULATION + 1, DIFFERENT_POPULATION - 1)))
                .isEmpty();
        assertThat(find(CommunitySpecification.populationBetween(null, null)))
                .containsExactlyInAnyOrder(first, second);
    }

    @Test
    @DisplayName(value = "Filtra por varios DMS y RISS, sin restringir cuando no se indican")
    void givenTerritorialIds_whenFindAll_thenReturnsTheirCommunities() {
        // When + Then
        assertThat(find(CommunitySpecification.hasDms(Set.of(secondRiss.getDms().getId()))))
                .containsExactly(second);
        assertThat(find(CommunitySpecification.hasRiss(Set.of(firstRiss.getId()))))
                .containsExactly(first);
        assertThat(find(CommunitySpecification.hasRiss(Set.of(firstRiss.getId(), secondRiss.getId()))))
                .containsExactlyInAnyOrder(first, second);
        assertThat(find(CommunitySpecification.hasDms(Set.of()))).containsExactlyInAnyOrder(first, second);
        assertThat(find(CommunitySpecification.hasRiss(null))).containsExactlyInAnyOrder(first, second);
    }

    @Test
    @DisplayName(value = "No devuelve nada cuando el DMS y la RISS seleccionados no se corresponden")
    void givenContradictoryTerritory_whenFindAll_thenReturnsEmpty() {
        // Given
        Specification<Community> spec = Specification.allOf(
                CommunitySpecification.hasDms(Set.of(firstRiss.getDms().getId())),
                CommunitySpecification.hasRiss(Set.of(secondRiss.getId())));
        // When + Then
        assertThat(find(spec)).isEmpty();
    }

    private List<Community> find(Specification<Community> spec) {
        return repository.findAll(spec);
    }

}
