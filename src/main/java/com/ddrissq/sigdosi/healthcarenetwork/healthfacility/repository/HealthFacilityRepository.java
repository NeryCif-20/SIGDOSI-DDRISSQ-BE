package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.repository;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityRanges;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface HealthFacilityRepository extends JpaRepository<HealthFacility, UUID>, JpaSpecificationExecutor<HealthFacility> {

    @Query("""
        SELECT new com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityRanges(
            MIN(hf.totalLandArea),
            MAX(hf.totalLandArea),
            MIN(hf.buildingFootprint),
            MAX(hf.buildingFootprint),
            MIN(hf.availableExpansionArea),
            MAX(hf.availableExpansionArea)
        )
        FROM HealthFacility hf
    """)
    HealthFacilityRanges findHealthFacilitiesRanges();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT hf FROM HealthFacility hf WHERE hf.id = :id")
    Optional<HealthFacility> findByIdForImage(UUID id);

}
