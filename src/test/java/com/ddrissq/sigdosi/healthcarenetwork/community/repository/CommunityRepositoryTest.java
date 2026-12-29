package com.ddrissq.sigdosi.healthcarenetwork.community.repository;

import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.CommunityRanges;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.repository.DmsRepository;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.repository.RissRepository;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import com.ddrissq.sigdosi.shared.annotation.JpaTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@RequiredArgsConstructor
@JpaTest
class CommunityRepositoryTest {

    private final CommunityRepository repository;
    private final RissRepository rissRepository;
    private final DmsRepository dmsRepository;

    private Riss riss;

    @BeforeEach
    void setUp() {
        Dms dms = dmsRepository.save(DmsTestData.aDms().build());
        riss = rissRepository.save(RissTestData.aRiss().dms(dms).build());
    }

    @Test
    @DisplayName(value = "Identifica una comunidad por RISS, nombre, territorio y sector")
    void givenExistingCommunity_whenExists_thenRequiresTheFourValues() {
        // Given
        save(CommunityTestData.aCommunity());
        // When + Then
        assertThat(exists(NAME.toUpperCase(), TERRITORY, SECTOR.toLowerCase())).isTrue();
        assertThat(exists(DIFFERENT_NAME, TERRITORY, SECTOR)).isFalse();
        assertThat(exists(NAME, DIFFERENT_TERRITORY, SECTOR)).isFalse();
        assertThat(exists(NAME, TERRITORY, DIFFERENT_SECTOR)).isFalse();
        assertThat(repository.existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCase(
                DIFFERENT_ID, NAME, TERRITORY, SECTOR)).isFalse();
    }

    @Test
    @DisplayName(value = "Excluye la propia comunidad al comprobar duplicados")
    void givenOwnId_whenExistsAndIdNot_thenExcludesIt() {
        // Given
        Community existing = save(CommunityTestData.aCommunity());
        // When + Then
        assertThat(repository.existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCaseAndIdNot(
                riss.getId(), NAME, TERRITORY, SECTOR, existing.getId())).isFalse();
        assertThat(repository.existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCaseAndIdNot(
                riss.getId(), NAME, TERRITORY, SECTOR, DIFFERENT_ID)).isTrue();
    }

    @Test
    @DisplayName(value = "La base de datos impide repetir la misma comunidad")
    void givenDuplicate_whenSave_thenViolatesConstraint() {
        // Given
        save(CommunityTestData.aCommunity());
        // When + Then
        assertThatThrownBy(() -> save(CommunityTestData.aCommunity()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName(value = "La base de datos impide un territorio negativo")
    void givenNegativeTerritory_whenSave_thenViolatesConstraint() {
        // When + Then
        assertThatThrownBy(() -> save(CommunityTestData.aCommunity().territory((short) -1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName(value = "Calcula la población mínima y máxima")
    void givenCommunities_whenFindRanges_thenReturnsMinAndMax() {
        // Given
        save(CommunityTestData.aCommunity());
        save(CommunityTestData.aCommunity().name(DIFFERENT_NAME).population(DIFFERENT_POPULATION));
        // When
        CommunityRanges ranges = repository.findCommunityRanges();
        // Then
        assertThat(ranges).isEqualTo(new CommunityRanges(POPULATION, DIFFERENT_POPULATION));
    }

    @Test
    @DisplayName(value = "Devuelve un rango vacío cuando no hay comunidades")
    void givenNoCommunities_whenFindRanges_thenReturnsNullBounds() {
        // When
        CommunityRanges ranges = repository.findCommunityRanges();
        // Then
        assertThat(ranges).isEqualTo(new CommunityRanges(null, null));
    }

    private Community save(Community.CommunityBuilder community) {
        return repository.saveAndFlush(community.riss(riss).build());
    }

    private boolean exists(String name, Short territory, String sector) {
        return repository.existsByRissIdAndNameIgnoreCaseAndTerritoryAndSectorIgnoreCase(
                riss.getId(), name, territory, sector);
    }

}
