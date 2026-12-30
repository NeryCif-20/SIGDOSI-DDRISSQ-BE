package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.repository;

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
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.mapper.BuildingElementMapperImpl;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.model.BuildingElement;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.service.BuildingElementService;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.mapper.BuildingMaterialMapperImpl;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.model.BuildingMaterial;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.service.BuildingMaterialService;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementResponse;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementSearchRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.mapper.FacilityElementMapperImpl;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.model.FacilityElement;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.service.FacilityElementServiceImpl;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@RequiredArgsConstructor
@JpaTest
class FacilityElementSearchTest {

    private final FacilityElementRepository repository;
    private final HealthFacilityRepository healthFacilityRepository;
    private final CommunityRepository communityRepository;
    private final RissRepository rissRepository;
    private final DmsRepository dmsRepository;
    private final HealthFacilityTypeRepository typeRepository;
    private final TestEntityManager entityManager;

    private FacilityElementServiceImpl service;
    private HealthFacility healthFacility;
    private BuildingMaterial concrete;
    private BuildingMaterial metal;
    private FacilityElement wall;
    private FacilityElement roof;
    private FacilityElement door;

    @BeforeEach
    void setUp() {
        service = new FacilityElementServiceImpl(
                repository,
                new FacilityElementMapperImpl(new BuildingElementMapperImpl(), new BuildingMaterialMapperImpl()),
                mock(HealthFacilityService.class),
                mock(BuildingElementService.class),
                mock(BuildingMaterialService.class));

        Dms dms = dmsRepository.save(DmsTestData.aDms().build());
        Riss riss = rissRepository.save(RissTestData.aRiss().dms(dms).build());
        Community community = communityRepository.save(CommunityTestData.aCommunity().riss(riss).build());
        HealthFacilityType type = typeRepository.save(HealthFacilityTypeTestData.aType().build());
        healthFacility = healthFacilityRepository.save(
                HealthFacilityTestData.aHealthFacility().community(community).type(type).build());
        HealthFacility otherFacility = healthFacilityRepository.save(
                HealthFacilityTestData.aHealthFacility().community(community).type(type).build());

        BuildingElement wallElement = element("Muro de ejemplo", true);
        BuildingElement roofElement = element("Techo de ejemplo", true);
        BuildingElement doorElement = element("Puerta de ejemplo", false);
        concrete = material("EJ-CON", "Concreto de ejemplo");
        metal = material("EJ-LAM", "Lámina de ejemplo");

        wall = facilityElement(healthFacility, wallElement, concrete);
        roof = facilityElement(healthFacility, roofElement, metal);
        door = facilityElement(healthFacility, doorElement, null);
        facilityElement(otherFacility, wallElement, concrete);
        facilityElement(otherFacility, roofElement, metal);
        entityManager.flush();
    }

    @Test
    @DisplayName(value = "Sin filtros devuelve solo los elementos del establecimiento")
    void givenNoFilters_whenGet_thenReturnsOnlyElementsOfFacility() {
        // When + Then
        assertFound(null, null, wall, roof, door);
        assertFound("  ", Set.of(), wall, roof, door);
    }

    @Test
    @DisplayName(value = "Filtra por nombre del elemento sin distinguir mayúsculas")
    void givenSearch_whenGet_thenFiltersByElementName() {
        // When + Then
        assertFound("  MURO ", null, wall);
        assertFound("de ejemplo", null, wall, roof, door);
        assertFound("ventana", null);
    }

    @Test
    @DisplayName(value = "Filtra por uno o varios materiales y excluye los elementos sin material")
    void givenBuildingMaterials_whenGet_thenFiltersByMaterial() {
        // When + Then
        assertFound(null, Set.of(metal), roof);
        assertFound(null, Set.of(concrete, metal), wall, roof);
    }

    @Test
    @DisplayName(value = "Combina la búsqueda y los materiales dentro del establecimiento")
    void givenSearchAndBuildingMaterials_whenGet_thenAppliesBoth() {
        // When + Then
        assertFound("techo", Set.of(metal), roof);
        assertFound("techo", Set.of(concrete));
    }

    private void assertFound(String search, Set<BuildingMaterial> materials, FacilityElement... expected) {
        List<FacilityElementResponse> found = service.get(
                healthFacility.getId(),
                FacilityElementSearchRequest.builder()
                        .search(search)
                        .buildingMaterials(materials == null
                                ? null
                                : materials.stream().map(BuildingMaterial::getId).collect(Collectors.toSet()))
                        .build());
        assertThat(found)
                .extracting(FacilityElementResponse::id)
                .containsExactlyInAnyOrder(List.of(expected).stream()
                        .map(FacilityElement::getId)
                        .toArray(UUID[]::new));
    }

    private BuildingElement element(String name, boolean hasBuildingMaterial) {
        return entityManager.persist(BuildingElement.builder()
                .name(name)
                .hasBuildingMaterial(hasBuildingMaterial)
                .build());
    }

    private BuildingMaterial material(String code, String name) {
        return entityManager.persist(BuildingMaterial.builder()
                .code(code)
                .name(name)
                .build());
    }

    private FacilityElement facilityElement(
            HealthFacility facility, BuildingElement element, BuildingMaterial material) {
        return repository.save(FacilityElement.builder()
                .healthFacility(facility)
                .buildingElement(element)
                .buildingMaterial(material)
                .build());
    }

}
