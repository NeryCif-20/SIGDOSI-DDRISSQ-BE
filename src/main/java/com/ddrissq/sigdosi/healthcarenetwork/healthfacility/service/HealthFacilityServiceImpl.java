package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service;

import com.ddrissq.sigdosi.common.dto.Range;
import com.ddrissq.sigdosi.common.exception.BusinessRuleException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDirectoryDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.storage.model.StorageResource;
import com.ddrissq.sigdosi.common.util.ValueResolver;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.service.CommunityService;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.*;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.error.HealthFacilityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.mapper.HealthFacilityMapper;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityRanges;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.repository.HealthFacilityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.specification.HealthFacilitySpecification;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.service.HealthFacilityTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class HealthFacilityServiceImpl implements HealthFacilityService {

    private final HealthFacilityRepository repository;
    private final HealthFacilityMapper mapper;
    private final CommunityService communityService;
    private final HealthFacilityTypeService healthFacilityTypeService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public HealthFacilityResponse get(UUID id) {
        HealthFacility healthFacility = getByIdOrThrow(id);
        return mapper.toResponse(healthFacility);
    }

    @Override
    public HealthFacilityResponse create(HealthFacilityCreateRequest request) {
        Community community = communityService.getByIdOrThrow(
                request.community());
        HealthFacilityType healthFacilityType = healthFacilityTypeService.getByIdOrThrow(
                request.type());
        validateTotalLandArea(
                request.totalLandArea(),
                request.buildingFootprint(),
                request.availableExpansionArea());
        HealthFacility healthFacility = mapper.toHealthFacility(request);
        healthFacility.setCommunity(community);
        healthFacility.setType(healthFacilityType);
        HealthFacility savedHealthFacility = repository.save(healthFacility);
        return mapper.toResponse(savedHealthFacility);
    }

    @Override
    public HealthFacilityResponse update(UUID id, HealthFacilityUpdateRequest request) {
        HealthFacility healthFacility = getByIdOrThrow(id);
        Community community = ValueResolver.resolveByKey(
                request.community(),
                healthFacility.getCommunity(),
                Community::getId,
                communityService::getByIdOrThrow);
        HealthFacilityType healthFacilityType = ValueResolver.resolveByKey(
                request.type(),
                healthFacility.getType(),
                HealthFacilityType::getId,
                healthFacilityTypeService::getByIdOrThrow);
        BigDecimal totalLandArea = ValueResolver.resolve(
                request.totalLandArea(),
                healthFacility.getTotalLandArea());
        BigDecimal buildingFootprint = ValueResolver.resolve(
                request.buildingFootprint(),
                healthFacility.getBuildingFootprint());
        BigDecimal availableExpansionArea = ValueResolver.resolve(
                request.availableExpansionArea(),
                healthFacility.getAvailableExpansionArea());
        validateTotalLandArea(totalLandArea, buildingFootprint, availableExpansionArea);
        mapper.updateHealthFacility(request, healthFacility);
        healthFacility.setCommunity(community);
        healthFacility.setType(healthFacilityType);
        healthFacility.setNotes(request.notes());
        return mapper.toResponse(healthFacility);
    }

    @Override
    public void delete(UUID id) {
        HealthFacility healthFacility = getByIdOrThrow(id);
        repository.delete(healthFacility);
        eventPublisher.publishEvent(StorageDirectoryDeletedEvent.builder()
                .path(StoragePath.forResource(
                        StorageResource.HEALTH_FACILITIES, id))
                .build());
    }

    @Override
    public Page<HealthFacilityResponse> getAll(HealthFacilitySearchRequest request, Pageable pageable) {
        Specification<HealthFacility> spec = Specification.allOf(
                HealthFacilitySpecification.hasCommunity(request.communities()),
                HealthFacilitySpecification.hasRiss(request.riss()),
                HealthFacilitySpecification.hasDms(request.dms()),
                HealthFacilitySpecification.hasType(request.types()),
                HealthFacilitySpecification.hasStatus(request.statuses()),
                HealthFacilitySpecification.isHeadquarters(request.isHeadquarters()),
                HealthFacilitySpecification.hasPropertyStatus(request.propertyStatuses()),
                HealthFacilitySpecification.hasPropertyTenure(request.propertyTenures()),
                HealthFacilitySpecification.hasTotalLandAreaBetween(
                        request.minTotalLandArea(),
                        request.maxTotalLandArea()),
                HealthFacilitySpecification.hasBuildingFootprintBetween(
                        request.minBuildingFootprint(),
                        request.maxBuildingFootprint()),
                HealthFacilitySpecification.hasAvailableExpansionAreaBetween(
                        request.minAvailableExpansionArea(),
                        request.maxAvailableExpansionArea()));
        return repository.findAll(spec, pageable)
                .map(mapper::toResponse);
    }

    @Override
    public HealthFacility getByIdOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        HealthFacilityErrorDescriptor.NOT_FOUND));
    }

    @Override
    public HealthFacility getByIdForImageOrThrow(UUID id) {
        return repository.findByIdForImage(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        HealthFacilityErrorDescriptor.NOT_FOUND));
    }

    @Override
    public HealthFacilityFiltersResponse getFilters() {
        HealthFacilityRanges ranges = repository.findHealthFacilitiesRanges();
        return HealthFacilityFiltersResponse.builder()
                .totalLandArea(Range.<BigDecimal>builder()
                        .min(ranges.minTotalLandArea())
                        .max(ranges.maxTotalLandArea())
                        .build())
                .buildingFootprint(Range.<BigDecimal>builder()
                        .min(ranges.minBuildingFootprint())
                        .max(ranges.maxBuildingFootprint())
                        .build())
                .availableExpansionArea(Range.<BigDecimal>builder()
                        .min(ranges.minAvailableExpansionArea())
                        .max(ranges.maxAvailableExpansionArea())
                        .build())
                .build();
    }

    private void validateTotalLandArea(
            BigDecimal totalLandArea,
            BigDecimal buildingFootprint,
            BigDecimal availableExpansionArea) {
        BigDecimal estimatedTotalLandArea = buildingFootprint.add(
                availableExpansionArea);
        if (estimatedTotalLandArea.compareTo(totalLandArea) > 0) {
            throw new BusinessRuleException(
                    HealthFacilityErrorDescriptor.TOTAL_LAND_AREA_EXCEEDED);
        }
    }

}
