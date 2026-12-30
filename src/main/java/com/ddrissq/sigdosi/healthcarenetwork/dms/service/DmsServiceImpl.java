package com.ddrissq.sigdosi.healthcarenetwork.dms.service;


import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.exception.ResourceNotFoundException;
import com.ddrissq.sigdosi.common.mapping.util.StringFunctions;
import com.ddrissq.sigdosi.common.util.ValueResolver;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsResponse;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsSearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.error.DmsErrorDescriptor;
import com.ddrissq.sigdosi.healthcarenetwork.dms.mapper.DmsMapper;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.specification.DmsSpecification;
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
public class DmsServiceImpl implements DmsService {

    private final DmsRepository repository;
    private final DmsMapper mapper;

    @Override
    public DmsResponse get(UUID id) {
        Dms dms = getByIdOrThrow(id);
        return mapper.toResponse(dms);
    }

    @Override
    public DmsResponse create(DmsCreateRequest request) {
        validateUniqueName(request.name());
        Dms dms = mapper.toDms(request);
        Dms savedDms = repository.save(dms);
        return mapper.toResponse(savedDms);
    }

    @Override
    public DmsResponse update(UUID id, DmsUpdateRequest request) {
        Dms dms =  getByIdOrThrow(id);
        String name = ValueResolver.resolve(
                request.name(), dms.getName());
        validateUniqueName(name, id);
        mapper.updateDms(request, dms);
        return mapper.toResponse(dms);
    }

    @Override
    public Page<DmsResponse> getAll(DmsSearchRequest request, Pageable pageable) {
        Specification<Dms> spec = Specification.allOf(
                DmsSpecification.hasName(request.search()));
        return repository.findAll(spec, pageable)
                .map(mapper::toResponse);
    }

    @Override
    public Dms getByIdOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        DmsErrorDescriptor.NOT_FOUND));
    }

    private void validateUniqueName(String name) {
        validateUniqueName(name, null);
    }

    private void validateUniqueName(String name, UUID id) {
        String capitalizedName = StringFunctions.capitalize(name);
        boolean exists = id == null
                ? repository.existsByNameIgnoreCase(capitalizedName)
                : repository.existsByNameIgnoreCaseAndIdNot(capitalizedName, id);
        if (exists) {
            throw new ResourceAlreadyExistsException(
                    DmsErrorDescriptor.ALREADY_EXISTS);
        }
    }

}
