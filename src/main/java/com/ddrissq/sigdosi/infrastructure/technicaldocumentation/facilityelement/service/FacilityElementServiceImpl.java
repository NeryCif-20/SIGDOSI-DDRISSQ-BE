package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.service;

import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.util.ValueResolver;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service.HealthFacilityService;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.model.BuildingElement;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingelement.service.BuildingElementService;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.model.BuildingMaterial;
import com.ddrissq.sigdosi.infrastructure.catalog.buildingmaterial.service.BuildingMaterialService;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementCreateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementResponse;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementSearchRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.dto.FacilityElementUpdateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.error.FacilityElementErrorDescriptor;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.mapper.FacilityElementMapper;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.model.FacilityElement;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.repository.FacilityElementRepository;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.facilityelement.specification.FacilityElementSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class FacilityElementServiceImpl implements FacilityElementService {

    private final FacilityElementRepository repository;
    private final FacilityElementMapper mapper;
    private final HealthFacilityService healthFacilityService;
    private final BuildingElementService buildingElementService;
    private final BuildingMaterialService buildingMaterialService;

    @Override
    public List<FacilityElementResponse> get(UUID healthFacilityId, FacilityElementSearchRequest request) {
        healthFacilityService.getByIdOrThrow(healthFacilityId);
        Specification<FacilityElement> spec = Specification.allOf(
                FacilityElementSpecification.hasHealthFacility(healthFacilityId),
                FacilityElementSpecification.hasBuildingElementName(request.search()),
                FacilityElementSpecification.hasBuildingMaterial(request.buildingMaterials()));
        return repository.findAll(spec).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    public FacilityElementResponse create(UUID healthFacilityId, FacilityElementCreateRequest request) {
        HealthFacility healthFacility = healthFacilityService.getByIdOrThrow(
                healthFacilityId);
        BuildingElement buildingElement = buildingElementService.getByIdOrThrow(
                request.buildingElement());
        validateUniqueHealthFacilityBuildingElement(
                healthFacility.getId(),
                buildingElement.getId());
        boolean hasBuildingMaterial = buildingElement.getHasBuildingMaterial();
        if (hasBuildingMaterial && request.buildingMaterial() == null) {
            throw new BusinessRuleException(
                    FacilityElementErrorDescriptor.MATERIAL_MISSING);
        }
        BuildingMaterial buildingMaterial = hasBuildingMaterial
                ? buildingMaterialService.getByIdOrThrow(request.buildingMaterial())
                : null;
        FacilityElement facilityElement = FacilityElement.builder()
                .healthFacility(healthFacility)
                .buildingElement(buildingElement)
                .buildingMaterial(buildingMaterial)
                .build();
        FacilityElement savedFacilityElement = repository.save(facilityElement);
        return mapper.toResponse(savedFacilityElement);
    }

    @Override
    public FacilityElementResponse update(UUID healthFacilityId, UUID id, FacilityElementUpdateRequest request) {
        FacilityElement facilityElement = getByIdOrThrow(healthFacilityId, id);
        BuildingElement buildingElement = ValueResolver.resolveByKey(
                request.buildingElement(),
                facilityElement.getBuildingElement(),
                BuildingElement::getId,
                buildingElementService::getByIdOrThrow);
        validateUniqueHealthFacilityBuildingElement(
                healthFacilityId,
                buildingElement.getId(),
                id);
        boolean hasBuildingMaterial = buildingElement.getHasBuildingMaterial();
        BuildingMaterial buildingMaterial = hasBuildingMaterial
                ? ValueResolver.resolveByKey(
                request.buildingMaterial(),
                facilityElement.getBuildingMaterial(),
                BuildingMaterial::getId,
                buildingMaterialService::getByIdOrThrow)
                : null;
        if (hasBuildingMaterial && buildingMaterial == null) {
            throw new BusinessRuleException(
                    FacilityElementErrorDescriptor.MATERIAL_MISSING);
        }
        facilityElement.setBuildingElement(buildingElement);
        facilityElement.setBuildingMaterial(buildingMaterial);
        return mapper.toResponse(facilityElement);
    }

    @Override
    public void delete(UUID healthFacilityId, UUID id) {
        FacilityElement facilityElement = getByIdOrThrow(healthFacilityId, id);
        repository.delete(facilityElement);
    }

    @Override
    public FacilityElement getByIdOrThrow(UUID healthFacilityId, UUID id) {
        return repository.findByIdAndHealthFacilityId(id, healthFacilityId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        FacilityElementErrorDescriptor.NOT_FOUND));
    }

    private void validateUniqueHealthFacilityBuildingElement(UUID healthFacility, UUID buildingElement) {
        validateUniqueHealthFacilityBuildingElement(healthFacility, buildingElement, null);
    }

    private void validateUniqueHealthFacilityBuildingElement(UUID healthFacility, UUID buildingElement, UUID id) {
        boolean exists = id == null
                ? repository.existsByHealthFacilityIdAndBuildingElementId(
                        healthFacility, buildingElement)
                : repository.existsByHealthFacilityIdAndBuildingElementIdAndIdNot(
                        healthFacility, buildingElement, id);
        if (exists) {
            throw new ResourceAlreadyExistsException(
                    FacilityElementErrorDescriptor.ALREADY_EXISTS);
        }
    }

}
