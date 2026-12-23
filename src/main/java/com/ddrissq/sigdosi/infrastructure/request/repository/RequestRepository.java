package com.ddrissq.sigdosi.infrastructure.request.repository;

import com.ddrissq.sigdosi.infrastructure.request.model.Request;
import com.ddrissq.sigdosi.infrastructure.request.model.RequestRanges;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface RequestRepository extends JpaRepository<Request, UUID>, JpaSpecificationExecutor<Request> {

    @Query(value = "SELECT nextval('request_reference_code')", nativeQuery = true)
    long getNextValue();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Request r WHERE r.id = :id")
    Optional<Request> findByIdForAttachment(UUID id);

    @Query("""
        SELECT new com.ddrissq.sigdosi.infrastructure.request.model.RequestRanges(
            MIN(r.aproximateCost),
            MAX(r.aproximateCost),
            MIN(r.roomsToExpand),
            MAX(r.roomsToExpand),
            MIN(r.requestedDate),
            MAX(r.requestedDate)
        )
        FROM Request r
    """)
    RequestRanges findRequestsRanges();

}
