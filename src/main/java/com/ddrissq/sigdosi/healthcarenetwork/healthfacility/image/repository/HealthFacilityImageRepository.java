package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.repository;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.model.HealthFacilityImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface HealthFacilityImageRepository extends JpaRepository<HealthFacilityImage, UUID> {

    Collection<HealthFacilityImage> findByHealthFacilityId(UUID healthFacility);
    Optional<HealthFacilityImage> findByIdAndHealthFacilityId(UUID id, UUID healthFacilityId);

    int countByHealthFacilityId(UUID healthFacility);

}
