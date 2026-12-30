package com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.service;

import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDirectoryDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.storage.model.StorageResource;
import com.ddrissq.sigdosi.common.file.storage.service.StorageService;
import com.ddrissq.sigdosi.common.util.ValueResolver;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service.HealthFacilityService;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanCreateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanResponse;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanSearchRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.dto.PlanUpdateRequest;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.error.PlanErrorDescriptor;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.mapper.PlanMapper;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.model.Plan;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.repository.PlanRepository;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plan.specifcation.PlanSpecification;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plantype.model.PlanType;
import com.ddrissq.sigdosi.infrastructure.technicaldocumentation.plantype.service.PlanTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class PlanServiceImpl implements PlanService {

    private final PlanRepository repository;
    private final PlanMapper mapper;
    private final PlanTypeService planTypeService;
    private final HealthFacilityService healthFacilityService;
    private final StorageService storageService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public PlanResponse create(UUID healthFacilityId, PlanCreateRequest request) {
        PlanType type = planTypeService.getByIdOrThrow(request.type());
        HealthFacility healthFacility = healthFacilityService.getByIdOrThrow(
                healthFacilityId);
        validateUniqueHealthFacilityTypeVersion(
                healthFacility.getId(), type.getId(), request.version());
        Plan plan = mapper.toPlan(request);
        plan.setHealthFacility(healthFacility);
        plan.setType(type);
        Plan savedPlan = repository.save(plan);
        String path = storageService.save(request.file(), StoragePath.forResource(
                StorageResource.HEALTH_FACILITIES, healthFacility.getId())
                .subResource(StorageResource.PLANS, savedPlan.getId()));
        savedPlan.setPath(path);
        return mapper.toResponse(savedPlan);
    }

    @Override
    public PlanResponse update(UUID healthFacilityId, UUID id, PlanUpdateRequest request) {
        Plan plan = getByIdOrThrow(healthFacilityId, id);
        PlanType type = ValueResolver.resolveByKey(
                request.type(),
                plan.getType(),
                PlanType::getId,
                planTypeService::getByIdOrThrow);
        Short version = ValueResolver.resolve(request.version(), plan.getVersion());
        validateUniqueHealthFacilityTypeVersion(
                plan.getHealthFacility().getId(),
                type.getId(),
                version,
                id);
        mapper.updatePlan(request, plan);
        if (request.file() != null) {
            String oldPath = plan.getPath();
            String path = storageService.save(request.file(), StoragePath.forResource(
                    StorageResource.HEALTH_FACILITIES, plan.getHealthFacility().getId())
                    .subResource(StorageResource.PLANS, plan.getId()));
            plan.setPath(path);
            eventPublisher.publishEvent(StorageDeletedEvent.builder()
                    .path(oldPath)
                    .build());
        }
        return mapper.toResponse(plan);
    }

    @Override
    public void delete(UUID healthFacilityId, UUID id) {
        Plan plan = getByIdOrThrow(healthFacilityId, id);
        repository.delete(plan);
        eventPublisher.publishEvent(StorageDirectoryDeletedEvent.builder()
                .path(StoragePath.forResource(
                        StorageResource.HEALTH_FACILITIES, plan.getHealthFacility().getId())
                        .subResource(StorageResource.PLANS, plan.getId()))
                .build());
    }

    @Override
    public List<PlanResponse> getAll(UUID healthFacilityId, PlanSearchRequest request) {
        Specification<Plan> spec = Specification.allOf(
                PlanSpecification.hasHealthFacility(healthFacilityId),
                PlanSpecification.hasType(request.types()),
                PlanSpecification.hasVersion(request.version()));
        return repository.findAll(spec).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Override
    public Plan getByIdOrThrow(UUID healthFacilityId, UUID id) {
        return repository.findByIdAndHealthFacilityId(id, healthFacilityId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        PlanErrorDescriptor.NOT_FOUND));
    }

    private void validateUniqueHealthFacilityTypeVersion(UUID healthFacility, UUID type, Short version) {
        validateUniqueHealthFacilityTypeVersion(healthFacility, type, version, null);
    }

    private void validateUniqueHealthFacilityTypeVersion(UUID healthFacility, UUID type, Short version, UUID id) {
        boolean exists = id == null
                ? repository.existsByHealthFacilityIdAndTypeIdAndVersion(
                        healthFacility, type, version)
                : repository.existsByHealthFacilityIdAndTypeIdAndVersionAndIdNot(
                        healthFacility, type, version, id);
        if (exists) {
            throw new ResourceAlreadyExistsException(
                    PlanErrorDescriptor.ALREADY_EXISTS);
        }
    }

}
