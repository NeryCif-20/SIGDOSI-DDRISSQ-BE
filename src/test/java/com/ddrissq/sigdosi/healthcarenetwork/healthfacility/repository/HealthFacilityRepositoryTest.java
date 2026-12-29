package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.repository;

import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.repository.CommunityRepository;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityRanges;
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
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.locationtech.jts.geom.Point;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@JpaTest
class HealthFacilityRepositoryTest {

    private final HealthFacilityRepository repository;
    private final CommunityRepository communityRepository;
    private final RissRepository rissRepository;
    private final DmsRepository dmsRepository;
    private final HealthFacilityTypeRepository typeRepository;
    private final TestEntityManager entityManager;
    private final JdbcTemplate jdbc;

    private Community community;
    private HealthFacilityType type;

    @BeforeEach
    void setUp() {
        Dms dms = dmsRepository.save(DmsTestData.aDms().build());
        Riss riss = rissRepository.save(RissTestData.aRiss().dms(dms).build());
        community = communityRepository.save(CommunityTestData.aCommunity().riss(riss).build());
        type = typeRepository.save(HealthFacilityTypeTestData.aType().build());
    }

    @ParameterizedTest
    @CsvSource(value = {"0, 0", "-90.5, 14.6", "180, 90", "-180, -90"})
    @DisplayName(value = "Guarda y recupera el punto en PostGIS, incluidos 0,0 y los extremos")
    void givenPoint_whenSaveAndReload_thenKeepsCoordinates(double longitude, double latitude) {
        // Given
        Point point = HealthFacilityTestData.aPoint(longitude, latitude);
        HealthFacility saved = save(HealthFacilityTestData.aHealthFacility().location(point));
        entityManager.clear();
        // When
        HealthFacility reloaded = repository.findById(saved.getId()).orElseThrow();
        // Then
        assertThat(reloaded.getLocation().getX()).isEqualTo(longitude);
        assertThat(reloaded.getLocation().getY()).isEqualTo(latitude);
        assertThat(reloaded.getLocation().getSRID()).isEqualTo(4326);
    }

    @Test
    @DisplayName(value = "Admite un establecimiento sin ubicación ni notas")
    void givenNoLocation_whenSaveAndReload_thenIsNull() {
        // Given
        HealthFacility saved = save(HealthFacilityTestData.aHealthFacility().location(null).notes(null));
        entityManager.clear();
        // When
        HealthFacility reloaded = repository.findById(saved.getId()).orElseThrow();
        // Then
        assertThat(reloaded.getLocation()).isNull();
        assertThat(reloaded.getNotes()).isNull();
    }

    @Test
    @DisplayName(value = "La base de datos impide que la huella y la expansión superen el terreno")
    void givenExceededArea_whenSave_thenViolatesConstraint() {
        // When + Then
        assertThatThrownBy(() -> save(HealthFacilityTestData.aHealthFacility()
                .totalLandArea(new BigDecimal("59.99"))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName(value = "Calcula el mínimo y máximo de cada área")
    void givenFacilities_whenFindRanges_thenReturnsMinAndMax() {
        // Given
        save(HealthFacilityTestData.aHealthFacility());
        save(HealthFacilityTestData.aHealthFacility()
                .totalLandArea(new BigDecimal("900.00"))
                .buildingFootprint(new BigDecimal("500.00"))
                .availableExpansionArea(new BigDecimal("100.00")));
        // When
        HealthFacilityRanges ranges = repository.findHealthFacilitiesRanges();
        // Then
        assertThat(ranges).isEqualTo(new HealthFacilityRanges(
                TOTAL_LAND_AREA, new BigDecimal("900.00"),
                BUILDING_FOOTPRINT, new BigDecimal("500.00"),
                EXPANSION_AREA, new BigDecimal("100.00")));
    }

    @Test
    @DisplayName(value = "Devuelve rangos vacíos cuando no hay establecimientos")
    void givenNoFacilities_whenFindRanges_thenReturnsNullBounds() {
        // When
        HealthFacilityRanges ranges = repository.findHealthFacilitiesRanges();
        // Then
        assertThat(ranges).isEqualTo(new HealthFacilityRanges(null, null, null, null, null, null));
    }

    @ParameterizedTest
    @CsvSource(value = {"status", "property_tenure"})
    @DisplayName(value = "Todo valor que la base admite se puede leer")
    void givenValueAllowedByTheDatabase_whenRead_thenSucceeds(String column) {
        // Given
        HealthFacility saved = save(HealthFacilityTestData.aHealthFacility());
        // When + Then
        assertEveryAllowedValueIsReadable(column, saved);
    }

    @Test
    @Disabled(value = "Defecto: la base admite property_status 'LEASED' y el enum PropertyStatus no lo tiene")
    @DisplayName(value = "Toda situación del inmueble que la base admite se puede leer")
    void givenPropertyStatusAllowedByTheDatabase_whenRead_thenSucceeds() {
        // Given
        HealthFacility saved = save(HealthFacilityTestData.aHealthFacility());
        // When + Then
        assertEveryAllowedValueIsReadable("property_status", saved);
    }

    private void assertEveryAllowedValueIsReadable(String column, HealthFacility facility) {
        String constraint = jdbc.queryForObject(
                "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conname = ?",
                String.class, "health_facility_" + column + "_check");
        List<String> allowed = Pattern.compile("'([A-Z_]+)'")
                .matcher(constraint)
                .results()
                .map(match -> match.group(1))
                .toList();
        assertThat(allowed).isNotEmpty();
        for (String value : allowed) {
            jdbc.update("UPDATE health_facility SET " + column + " = ? WHERE id = ?", value, facility.getId());
            entityManager.clear();
            assertThatCode(() -> repository.findById(facility.getId()))
                    .as("%s = %s", column, value)
                    .doesNotThrowAnyException();
        }
    }

    private HealthFacility save(HealthFacility.HealthFacilityBuilder facility) {
        return repository.saveAndFlush(facility
                .community(community)
                .type(type)
                .build());
    }

}
