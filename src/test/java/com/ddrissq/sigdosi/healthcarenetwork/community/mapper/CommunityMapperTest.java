package com.ddrissq.sigdosi.healthcarenetwork.community.mapper;

import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityResponse;
import com.ddrissq.sigdosi.healthcarenetwork.community.dto.CommunityUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.community.model.Community;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityRequestTestData;
import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.mapper.DmsMapperImpl;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.mapper.RissMapperImpl;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

class CommunityMapperTest {

    private final CommunityMapper mapper = new CommunityMapperImpl(new RissMapperImpl(new DmsMapperImpl()));

    @Test
    @DisplayName(value = "Mapea la creación normalizando nombre y sector, sin asignar la RISS")
    void givenCreateRequest_whenToCommunity_thenNormalizesNameAndSector() {
        // When
        Community community = mapper.toCommunity(
                new CommunityCreateRequest(ID, " sAMPLE   community ", TERRITORY, "a", POPULATION));
        // Then
        assertThat(community.getName()).isEqualTo(NAME);
        assertThat(community.getSector()).isEqualTo(SECTOR);
        assertThat(community.getTerritory()).isEqualTo(TERRITORY);
        assertThat(community.getPopulation()).isEqualTo(POPULATION);
        assertThat(community.getRiss()).isNull();
    }

    @Test
    @DisplayName(value = "Mapea la comunidad con su RISS y DMS a la respuesta")
    void givenCommunity_whenToResponse_thenMapsTerritorialChain() {
        // Given
        Riss riss = RissTestData.aRiss().dms(DmsTestData.aDms().build()).build();
        Community community = CommunityTestData.aCommunity().riss(riss).build();
        community.setId(ID);
        // When
        CommunityResponse response = mapper.toResponse(community);
        // Then
        assertThat(response.id()).isEqualTo(ID);
        assertThat(response.name()).isEqualTo(NAME);
        assertThat(response.riss().name()).isEqualTo(riss.getName());
        assertThat(response.riss().dms().name()).isEqualTo(riss.getDms().getName());
    }

    @Test
    @DisplayName(value = "Conserva todos los campos cuando la actualización no envía ninguno")
    void givenEmptyRequest_whenUpdateCommunity_thenKeepsFields() {
        // Given
        Community community = CommunityTestData.aCommunity().build();
        // When
        mapper.updateCommunity(CommunityRequestTestData.anEmptyUpdateRequest(), community);
        // Then
        assertThat(community.getName()).isEqualTo(NAME);
        assertThat(community.getTerritory()).isEqualTo(TERRITORY);
        assertThat(community.getSector()).isEqualTo(SECTOR);
        assertThat(community.getPopulation()).isEqualTo(POPULATION);
    }

    @Test
    @DisplayName(value = "Actualiza y normaliza los campos enviados")
    void givenFields_whenUpdateCommunity_thenNormalizesThem() {
        // Given
        Community community = CommunityTestData.aCommunity().build();
        // When
        mapper.updateCommunity(new CommunityUpdateRequest(
                null, " example  COMMUNITY ", DIFFERENT_TERRITORY, "b", DIFFERENT_POPULATION), community);
        // Then
        assertThat(community.getName()).isEqualTo(DIFFERENT_NAME);
        assertThat(community.getTerritory()).isEqualTo(DIFFERENT_TERRITORY);
        assertThat(community.getSector()).isEqualTo(DIFFERENT_SECTOR);
        assertThat(community.getPopulation()).isEqualTo(DIFFERENT_POPULATION);
    }

    @Test
    @DisplayName(value = "No asigna la RISS desde el identificador de la solicitud")
    void givenRissId_whenToCommunity_thenIgnoresIt() {
        // When
        Community community = mapper.toCommunity(CommunityRequestTestData.aCreateRequest(ID));
        // Then
        assertThat(community.getRiss()).isNull();
        assertThat(community.getId()).isNull();
    }

}
