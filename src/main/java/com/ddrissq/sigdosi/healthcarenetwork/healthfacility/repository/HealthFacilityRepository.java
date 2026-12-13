package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.repository;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityRanges;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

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

}
