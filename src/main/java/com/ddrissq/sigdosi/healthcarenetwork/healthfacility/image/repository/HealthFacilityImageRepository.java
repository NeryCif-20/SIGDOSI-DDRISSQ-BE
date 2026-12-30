package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.repository;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.model.HealthFacilityImage;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface HealthFacilityImageRepository extends JpaRepository<HealthFacilityImage, UUID> {

    Collection<HealthFacilityImage> findByHealthFacilityId(UUID healthFacility);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<HealthFacilityImage> findLockedByIdAndHealthFacilityId(UUID id, UUID healthFacilityId);


    int countByHealthFacilityId(UUID healthFacility);

}
