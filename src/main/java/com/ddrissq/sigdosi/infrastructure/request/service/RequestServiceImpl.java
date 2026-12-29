package com.ddrissq.sigdosi.infrastructure.request.service;

import com.ddrissq.sigdosi.common.dto.Range;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.file.storage.model.StorageDirectoryDeletedEvent;
import com.ddrissq.sigdosi.common.file.storage.model.StoragePath;
import com.ddrissq.sigdosi.common.file.storage.model.StorageResource;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.service.HealthFacilityService;
import com.ddrissq.sigdosi.iam.security.provider.CurrentUserProvider;
import com.ddrissq.sigdosi.infrastructure.request.dto.*;
import com.ddrissq.sigdosi.infrastructure.request.error.RequestErrorDescriptor;
import com.ddrissq.sigdosi.infrastructure.request.mapper.RequestMapper;
import com.ddrissq.sigdosi.infrastructure.request.model.Request;
import com.ddrissq.sigdosi.infrastructure.request.model.RequestRanges;
import com.ddrissq.sigdosi.infrastructure.request.model.RequestStatus;
import com.ddrissq.sigdosi.infrastructure.request.repository.RequestRepository;
import com.ddrissq.sigdosi.infrastructure.request.specification.RequestSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

@RequiredArgsConstructor
@Service
@Transactional
public class RequestServiceImpl implements RequestService {

    private final RequestRepository repository;
    private final RequestMapper mapper;
    private final HealthFacilityService healthFacilityService;
    private final ApplicationEventPublisher eventPublisher;
    private final CurrentUserProvider currentUserProvider;

    @Override
    public RequestResponse get(UUID id) {
        Request request = getByIdOrThrow(id);
        return mapper.toResponse(request);
    }

    @Override
    public RequestResponse create(RequestCreateRequest request) {
        if (request.status() != RequestStatus.TO_DO) {
            requireAuthority("REQUEST_STATUS_UPDATE");
        }
        HealthFacility healthFacility = healthFacilityService.getByIdOrThrow(
                request.healthFacility());
        Request newRequest = mapper.toRequest(request);
        newRequest.setHealthFacility(healthFacility);
        newRequest.setReferenceCode(generateReferenceCode());
        Request savedRequest = repository.save(newRequest);
        return mapper.toResponse(savedRequest);
    }

    @Override
    public RequestResponse update(UUID id, RequestUpdateRequest request) {
        Request currentRequest = getLockedByIdOrThrow(id);
        if (changesData(request)) {
            requireAuthority("REQUESTS_UPDATE");
        }
        if (request.status() != null && request.status() != currentRequest.getStatus()) {
            requireAuthority("REQUEST_STATUS_UPDATE");
        }
        mapper.updateRequest(request, currentRequest);
        return mapper.toResponse(currentRequest);
    }

    @Override
    public void delete(UUID id) {
        Request request = getByIdOrThrow(id);
        repository.delete(request);
        eventPublisher.publishEvent(StorageDirectoryDeletedEvent.builder()
                .path(StoragePath.forResource(
                        StorageResource.HEALTH_FACILITIES, request.getHealthFacility().getId())
                        .subResource(StorageResource.REQUESTS, request.getId()))
                .build());
    }

    @Override
    public Page<RequestResponse> getAll(RequestSearchRequest request, Pageable pageable) {
        Specification<Request> spec = Specification.allOf(
                Specification.anyOf(
                        RequestSpecification.hasReferenceCode(request.search()),
                        RequestSpecification.hasRequesterName(request.search()),
                        RequestSpecification.hasRequesterPhoneNumber(request.search()),
                        RequestSpecification.hasRequesterEmail(request.search())),
                RequestSpecification.hasDms(request.dms()),
                RequestSpecification.hasRiss(request.riss()),
                RequestSpecification.hasCommunity(request.communities()),
                RequestSpecification.hasHealthFacility(request.healthFacilities()),
                RequestSpecification.hasStatus(request.status()),
                RequestSpecification.aproximateCostBetween(
                        request.minAproximateCost(), request.maxAproximateCost()),
                RequestSpecification.roomsToExpandBetween(
                        request.minRoomsToExpand(), request.maxRoomsToExpand()),
                RequestSpecification.requestedDateBetween(
                        request.minRequestedDate(), request.maxRequestedDate()));
        return repository.findAll(spec, pageable)
                .map(mapper::toResponse);
    }

    @Override
    public Request getByIdOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        RequestErrorDescriptor.NOT_FOUND));
    }

    @Override
    public Request getLockedByIdOrThrow(UUID id) {
        return repository.findLockedById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        RequestErrorDescriptor.NOT_FOUND));
    }

    @Override
    public RequestFiltersResponse getFilters() {
        RequestRanges ranges = repository.findRequestsRanges();
        return RequestFiltersResponse.builder()
                .aproximateCost(Range.<BigDecimal>builder()
                        .min(ranges.minAproximateCost())
                        .max(ranges.maxAproximateCost())
                        .build())
                .roomsToExpand(Range.<Short>builder()
                        .min(ranges.minRoomsToExpand())
                        .max(ranges.maxRoomsToExpand())
                        .build())
                .requestedDate(Range.<LocalDate>builder()
                        .min(ranges.minRequestedDate())
                        .max(ranges.maxRequestedDate())
                        .build())
                .build();
    }

    private boolean changesData(RequestUpdateRequest request) {
        return Stream.of(
                        request.requesterName(),
                        request.requesterEmail(),
                        request.requesterPhoneNumber(),
                        request.requesterOfficialPosition(),
                        request.requesterFunctionalPosition(),
                        request.roomsToExpand(),
                        request.aproximateCost(),
                        request.notes(),
                        request.requestedDate())
                .anyMatch(Objects::nonNull);
    }

    private void requireAuthority(String authority) {
        if (!currentUserProvider.getAuthorities().contains(authority)) {
            throw new AccessDeniedException("Missing authority " + authority);
        }
    }

    private String generateReferenceCode() {
        long nextValue = repository.getNextValue();
        String generatedCode = Long.toString(nextValue, 36).toUpperCase();
        String formattedCode = String.format("%6s", generatedCode).replace(' ', '0');
        int year = Year.now().getValue();
        return String.format("%d-%s", year, formattedCode);
    }

}
