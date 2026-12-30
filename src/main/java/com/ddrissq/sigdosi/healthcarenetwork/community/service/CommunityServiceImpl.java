package com.ddrissq.sigdosi.healthcarenetwork.community.service;

import com.ddrissq.sigdosi.common.dto.Range;
import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.mapping.util.StringFunctions;
import com.ddrissq.sigdosi.common.util.ValueResolver;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.*;
import com.ddrissq.sigdosi.healthcarenetwork.community.error.CommunityErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.community.mapper.CommunityMapper;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.CommunityRanges;
import com.ddrissq.sigdosi.healthcarenetwork.community.repository.CommunityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.community.specification.CommunitySpecification;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.service.RissService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@RequiredArgsConstructor
@Service
@Transactional
public class CommunityServiceImpl implements CommunityService {

    private final CommunityRepository repository;
    private final CommunityMapper mapper;
    private final RissService rissService;

    @Override
    public CommunityResponse get(UUID id) {
        Community community =  getByIdOrThrow(id);
        return mapper.toResponse(community);
    }

    @Override
    public CommunityResponse create(CommunityCreateRequest request) {
        Riss riss = rissService.getByIdOrThrow(request.riss());
        validateUniqueRissNameTerritorySector(
                request.riss(),
                request.name(),
                request.territory(),
                request.sector());
        Community community = mapper.toCommunity(request);
        community.setRiss(riss);
        Community savedCommunity = repository.save(community);
        return mapper.toResponse(savedCommunity);
    }

    @Override
    public CommunityResponse update(UUID id, CommunityUpdateRequest request) {
        Community community = getByIdOrThrow(id);
        Riss riss = ValueResolver.resolveByKey(
                request.riss(),
                community.getRiss(),
                Riss::getId,
                rissService::getByIdOrThrow);
        String name = ValueResolver.resolve(
                request.name(), community.getName());
        Short territory = ValueResolver.resolve(
                request.territory(), community.getTerritory());
        String sector = ValueResolver.resolve(
                request.sector(), community.getSector());
        validateUniqueRissNameTerritorySector(
                riss.getId(), name, territory, sector, id);
        mapper.updateCommunity(request, community);
        community.setRiss(riss);
        return mapper.toResponse(community);
    }

    @Override
    public Page<CommunityResponse> getAll(CommunitySearchRequest request, Pageable pageable) {
        Specification<Community> spec = Specification.allOf(
                Specification.anyOf(
                        CommunitySpecification.hasName(request.search())),
                CommunitySpecification.hasTerritory(request.territory()),
                CommunitySpecification.hasSector(request.sector()),
                CommunitySpecification.populationBetween(
                        request.minPopulation(), request.maxPopulation()),
                CommunitySpecification.hasDms(request.dms()),
                CommunitySpecification.hasRiss(request.riss()));
        return repository.findAll(spec, pageable)
                .map(mapper::toResponse);
    }

    @Override
    public CommunityFiltersResponse getFilters() {
        CommunityRanges ranges = repository.findCommunityRanges();
        return CommunityFiltersResponse.builder()
                .population(Range.<Long>builder()
                        .max(ranges.maxPopulation())
                        .min(ranges.minPopulation())
                        .build())
                .build();
    }

    @Override
    public Community getByIdOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        CommunityErrorDescriptor.NOT_FOUND));
    }

    private void validateUniqueRissNameTerritorySector(
            UUID riss, String name, Short territory, String sector) {
        validateUniqueRissNameTerritorySector(riss, name, territory, sector, null);
    }

    private void validateUniqueRissNameTerritorySector(
            UUID riss, String name, Short territory, String sector, UUID id) {
        String capitalizedName = StringFunctions.capitalize(name);
        String upperSector = StringFunctions.toUpperCase(sector);
        boolean exists = id == null
                ? repository.existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCase(
                        riss, capitalizedName, territory, upperSector)
                : repository.existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCaseAndIdNot(
                        riss, capitalizedName, territory, upperSector, id);
        if (exists) {
            throw new ResourceAlreadyExistsException(
                    CommunityErrorDescriptor.ALREADY_EXISTS);
        }
    }

}
