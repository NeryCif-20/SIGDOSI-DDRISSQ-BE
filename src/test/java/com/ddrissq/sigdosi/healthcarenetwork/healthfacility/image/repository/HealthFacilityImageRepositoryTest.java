package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.repository;

import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.repository.CommunityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.model.HealthFacilityImage;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.HealthFacilityImageTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.repository.HealthFacilityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.repository.HealthFacilityTypeRepository;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.repository.RissRepository;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.image.support.HealthFacilityImageTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@JpaTest
class HealthFacilityImageRepositoryTest {

    private final HealthFacilityImageRepository repository;
    private final HealthFacilityRepository facilityRepository;
    private final CommunityRepository communityRepository;
    private final RissRepository rissRepository;
    private final DmsRepository dmsRepository;
    private final HealthFacilityTypeRepository typeRepository;

    private HealthFacility facility;
    private HealthFacility otherFacility;
    private HealthFacilityImage image;

    @BeforeEach
    void setUp() {
        Dms dms = dmsRepository.save(DmsTestData.aDms().build());
        Riss riss = rissRepository.save(RissTestData.aRiss().dms(dms).build());
        Community community = communityRepository.save(CommunityTestData.aCommunity().riss(riss).build());
        HealthFacilityType type = typeRepository.save(HealthFacilityTypeTestData.aType().build());
        facility = facilityRepository.save(
                HealthFacilityTestData.aHealthFacility().community(community).type(type).build());
        otherFacility = facilityRepository.save(
                HealthFacilityTestData.aHealthFacility().community(community).type(type).build());
        image = repository.saveAndFlush(HealthFacilityImageTestData.anImage().healthFacility(facility).build());
    }

    @Test
    @DisplayName(value = "Consulta y cuenta solo las imágenes de cada establecimiento")
    void givenImages_whenFindAndCountByFacility_thenAreIsolated() {
        // When + Then
        assertThat(repository.findByHealthFacilityId(facility.getId())).containsExactly(image);
        assertThat(repository.countByHealthFacilityId(facility.getId())).isOne();
        assertThat(repository.findByHealthFacilityId(otherFacility.getId())).isEmpty();
        assertThat(repository.countByHealthFacilityId(otherFacility.getId())).isZero();
    }

    @Test
    @DisplayName(value = "No encuentra una imagen a través de otro establecimiento")
    void givenImage_whenFindByIdAndFacility_thenRequiresItsOwner() {
        // When + Then
        assertThat(repository.findLockedByIdAndHealthFacilityId(image.getId(), facility.getId())).contains(image);
        assertThat(repository.findLockedByIdAndHealthFacilityId(image.getId(), otherFacility.getId())).isEmpty();
    }

    @Test
    @DisplayName(value = "La base de datos impide registrar dos veces la misma ruta")
    void givenDuplicatePath_whenSave_thenViolatesConstraint() {
        // Given
        HealthFacilityImage duplicate = HealthFacilityImageTestData.anImage()
                .healthFacility(otherFacility)
                .build();
        // When + Then
        assertThatThrownBy(() -> repository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

}
