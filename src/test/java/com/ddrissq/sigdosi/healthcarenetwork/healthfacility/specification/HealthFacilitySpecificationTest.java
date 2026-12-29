package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.specification;

import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.repository.CommunityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.repository.HealthFacilityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.repository.HealthFacilityTypeRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.repository.RissRepository;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

@RequiredArgsConstructor
@JpaTest
class HealthFacilitySpecificationTest {

    private final HealthFacilityRepository repository;
    private final CommunityRepository communityRepository;
    private final RissRepository rissRepository;
    private final DmsRepository dmsRepository;
    private final HealthFacilityTypeRepository typeRepository;

    private HealthFacility first;
    private HealthFacility second;

    @BeforeEach
    void setUp() {
        Dms firstDms = dmsRepository.save(DmsTestData.aDms().build());
        Dms secondDms = dmsRepository.save(DmsTestData.aDms().name(DmsTestConstants.DIFFERENT_NAME).build());
        Riss firstRiss = rissRepository.save(RissTestData.aRiss().dms(firstDms).build());
        Riss secondRiss = rissRepository.save(
                RissTestData.aRiss().name(RissTestConstants.DIFFERENT_NAME).dms(secondDms).build());
        Community firstCommunity = communityRepository.save(
                CommunityTestData.aCommunity().riss(firstRiss).build());
        Community secondCommunity = communityRepository.save(CommunityTestData.aCommunity()
                .name(CommunityTestConstants.DIFFERENT_NAME)
                .riss(secondRiss)
                .build());
        HealthFacilityType firstType = typeRepository.save(HealthFacilityTypeTestData.aType().build());
        HealthFacilityType secondType = typeRepository.save(HealthFacilityTypeTestData.aType()
                .code(HealthFacilityTypeTestConstants.DIFFERENT_CODE)
                .build());
        first = repository.save(HealthFacilityTestData.aHealthFacility()
                .community(firstCommunity)
                .type(firstType)
                .build());
        second = repository.save(HealthFacilityTestData.aHealthFacility()
                .community(secondCommunity)
                .type(secondType)
                .isHeadquarters(true)
                .status(DIFFERENT_STATUS)
                .propertyTenure(DIFFERENT_TENURE)
                .propertyStatus(DIFFERENT_PROPERTY_STATUS)
                .totalLandArea(new BigDecimal("900.00"))
                .buildingFootprint(new BigDecimal("500.00"))
                .availableExpansionArea(new BigDecimal("100.00"))
                .build());
    }

    @Test
    @DisplayName(value = "Filtra por DMS, RISS, comunidad y tipo")
    void givenRelationFilters_whenFindAll_thenReturnsMatchingFacilities() {
        // When + Then
        assertThat(find(HealthFacilitySpecification.hasDms(Set.of(dms(second).getId())))).containsExactly(second);
        assertThat(find(HealthFacilitySpecification.hasRiss(Set.of(riss(first).getId())))).containsExactly(first);
        assertThat(find(HealthFacilitySpecification.hasCommunity(Set.of(second.getCommunity().getId()))))
                .containsExactly(second);
        assertThat(find(HealthFacilitySpecification.hasType(Set.of(first.getType().getId()))))
                .containsExactly(first);
        assertThat(find(HealthFacilitySpecification.hasRiss(Set.of(riss(first).getId(), riss(second).getId()))))
                .containsExactlyInAnyOrder(first, second);
    }

    @Test
    @DisplayName(value = "Filtra por sede, estado, tenencia y situación del inmueble")
    void givenAttributeFilters_whenFindAll_thenReturnsMatchingFacilities() {
        // When + Then
        assertThat(find(HealthFacilitySpecification.isHeadquarters(true))).containsExactly(second);
        assertThat(find(HealthFacilitySpecification.isHeadquarters(false))).containsExactly(first);
        assertThat(find(HealthFacilitySpecification.hasStatus(Set.of(STATUS)))).containsExactly(first);
        assertThat(find(HealthFacilitySpecification.hasStatus(Set.of(STATUS, DIFFERENT_STATUS))))
                .containsExactlyInAnyOrder(first, second);
        assertThat(find(HealthFacilitySpecification.hasPropertyTenure(Set.of(DIFFERENT_TENURE))))
                .containsExactly(second);
        assertThat(find(HealthFacilitySpecification.hasPropertyStatus(Set.of(PROPERTY_STATUS))))
                .containsExactly(first);
    }

    @Test
    @DisplayName(value = "Filtra cada área con límites inclusivos")
    void givenAreaBounds_whenFindAll_thenIncludesTheLimits() {
        // When + Then
        assertThat(find(HealthFacilitySpecification.hasTotalLandAreaBetween(TOTAL_LAND_AREA, TOTAL_LAND_AREA)))
                .containsExactly(first);
        assertThat(find(HealthFacilitySpecification.hasTotalLandAreaBetween(new BigDecimal("900"), null)))
                .containsExactly(second);
        assertThat(find(HealthFacilitySpecification.hasBuildingFootprintBetween(null, BUILDING_FOOTPRINT)))
                .containsExactly(first);
        assertThat(find(HealthFacilitySpecification.hasBuildingFootprintBetween(
                BUILDING_FOOTPRINT, new BigDecimal("500"))))
                .containsExactlyInAnyOrder(first, second);
        assertThat(find(HealthFacilitySpecification.hasAvailableExpansionAreaBetween(new BigDecimal("11"), null)))
                .containsExactly(second);
        assertThat(find(HealthFacilitySpecification.hasAvailableExpansionAreaBetween(null, EXPANSION_AREA)))
                .containsExactly(first);
        assertThat(find(HealthFacilitySpecification.hasAvailableExpansionAreaBetween(
                new BigDecimal("11"), new BigDecimal("99")))).isEmpty();
    }

    @Test
    @DisplayName(value = "No restringe cuando los filtros no se indican o están vacíos")
    void givenNoFilters_whenFindAll_thenReturnsAll() {
        // Given
        Specification<HealthFacility> spec = Specification.allOf(
                HealthFacilitySpecification.hasDms(Set.of()),
                HealthFacilitySpecification.hasRiss(null),
                HealthFacilitySpecification.hasCommunity(Set.of()),
                HealthFacilitySpecification.hasType(null),
                HealthFacilitySpecification.hasStatus(Set.of()),
                HealthFacilitySpecification.isHeadquarters(null),
                HealthFacilitySpecification.hasPropertyTenure(null),
                HealthFacilitySpecification.hasPropertyStatus(Set.of()),
                HealthFacilitySpecification.hasTotalLandAreaBetween(null, null),
                HealthFacilitySpecification.hasBuildingFootprintBetween(null, null),
                HealthFacilitySpecification.hasAvailableExpansionAreaBetween(null, null));
        // When + Then
        assertThat(find(spec)).containsExactlyInAnyOrder(first, second);
    }

    @Test
    @DisplayName(value = "Combina filtros territoriales exigiendo todos")
    void givenCombinedTerritory_whenFindAll_thenRequiresAll() {
        // Given
        Specification<HealthFacility> matching = Specification.allOf(
                HealthFacilitySpecification.hasDms(Set.of(dms(first).getId())),
                HealthFacilitySpecification.hasRiss(Set.of(riss(first).getId())),
                HealthFacilitySpecification.hasCommunity(Set.of(first.getCommunity().getId())),
                HealthFacilitySpecification.hasStatus(Set.of(STATUS)));
        Specification<HealthFacility> contradictory = Specification.allOf(
                HealthFacilitySpecification.hasDms(Set.of(dms(first).getId())),
                HealthFacilitySpecification.hasCommunity(Set.of(second.getCommunity().getId())));
        // When + Then
        assertThat(find(matching)).containsExactly(first);
        assertThat(find(contradictory)).isEmpty();
    }

    private Riss riss(HealthFacility facility) {
        return facility.getCommunity().getRiss();
    }

    private Dms dms(HealthFacility facility) {
        return riss(facility).getDms();
    }

    private List<HealthFacility> find(Specification<HealthFacility> spec) {
        return repository.findAll(spec);
    }

}
