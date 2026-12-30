package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.repository;

import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.repository.CommunityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.repository.HealthFacilityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service.HealthFacilityService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.repository.HealthFacilityTypeRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.repository.RissRepository;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanResponse;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanSearchRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.mapper.PlanMapperImpl;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.model.Plan;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.service.PlanServiceImpl;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plantype.model.PlanType;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plantype.service.PlanTypeService;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@RequiredArgsConstructor
@JpaTest
class PlanSearchTest {

    private final PlanRepository repository;
    private final HealthFacilityRepository healthFacilityRepository;
    private final CommunityRepository communityRepository;
    private final RissRepository rissRepository;
    private final DmsRepository dmsRepository;
    private final HealthFacilityTypeRepository typeRepository;
    private final TestEntityManager entityManager;

    private PlanServiceImpl service;
    private HealthFacility healthFacility;
    private PlanType architecture;
    private PlanType electrical;
    private Plan architectureFirst;
    private Plan architectureSecond;
    private Plan electricalFirst;

    @BeforeEach
    void setUp() {
        service = new PlanServiceImpl(
                repository,
                new PlanMapperImpl(),
                mock(PlanTypeService.class),
                mock(HealthFacilityService.class),
                mock(StorageService.class),
                mock(ApplicationEventPublisher.class));

        Dms dms = dmsRepository.save(DmsTestData.aDms().build());
        Riss riss = rissRepository.save(RissTestData.aRiss().dms(dms).build());
        Community community = communityRepository.save(CommunityTestData.aCommunity().riss(riss).build());
        HealthFacilityType type = typeRepository.save(HealthFacilityTypeTestData.aType().build());
        healthFacility = healthFacilityRepository.save(
                HealthFacilityTestData.aHealthFacility().community(community).type(type).build());
        HealthFacility otherFacility = healthFacilityRepository.save(
                HealthFacilityTestData.aHealthFacility().community(community).type(type).build());

        architecture = planType("EJ-ARQ", "Arquitectura de ejemplo");
        electrical = planType("EJ-ELE", "Electricidad de ejemplo");

        architectureFirst = plan(healthFacility, architecture, 1);
        architectureSecond = plan(healthFacility, architecture, 2);
        electricalFirst = plan(healthFacility, electrical, 1);
        plan(otherFacility, architecture, 1);
        plan(otherFacility, electrical, 2);
        entityManager.flush();
    }

    @Test
    @DisplayName(value = "Sin filtros devuelve solo los planos del establecimiento")
    void givenNoFilters_whenGetAll_thenReturnsOnlyPlansOfFacility() {
        // When + Then
        assertFound(null, null, architectureFirst, architectureSecond, electricalFirst);
        assertFound(Set.of(), null, architectureFirst, architectureSecond, electricalFirst);
    }

    @Test
    @DisplayName(value = "Filtra por uno o varios tipos de plano")
    void givenTypes_whenGetAll_thenFiltersByType() {
        // When + Then
        assertFound(Set.of(electrical.getId()), null, electricalFirst);
        assertFound(Set.of(architecture.getId(), electrical.getId()), null,
                architectureFirst, architectureSecond, electricalFirst);
    }

    @Test
    @DisplayName(value = "Filtra por versión")
    void givenVersion_whenGetAll_thenFiltersByVersion() {
        // When + Then
        assertFound(null, (short) 1, architectureFirst, electricalFirst);
        assertFound(null, (short) 9);
    }

    @Test
    @DisplayName(value = "Combina tipo y versión dentro del establecimiento")
    void givenTypesAndVersion_whenGetAll_thenAppliesBoth() {
        // When + Then
        assertFound(Set.of(architecture.getId()), (short) 2, architectureSecond);
        assertFound(Set.of(electrical.getId()), (short) 2);
    }

    private void assertFound(Set<UUID> types, Short version, Plan... expected) {
        List<PlanResponse> found = service.getAll(
                healthFacility.getId(),
                PlanSearchRequest.builder()
                        .types(types)
                        .version(version)
                        .build());
        assertThat(found)
                .extracting(PlanResponse::id)
                .containsExactlyInAnyOrder(List.of(expected).stream()
                        .map(Plan::getId)
                        .toArray(UUID[]::new));
    }

    private PlanType planType(String code, String name) {
        return entityManager.persist(PlanType.builder()
                .code(code)
                .name(name)
                .build());
    }

    private Plan plan(HealthFacility facility, PlanType type, int version) {
        return repository.save(Plan.builder()
                .healthFacility(facility)
                .type(type)
                .version((short) version)
                .build());
    }

}
