package com.ddrissq.sigdosi.healthcarenetwork.dms.mapper;

import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsResponse;
import com.ddrissq.sigdosi.healthcarenetwork.dms.dto.DmsUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.ID;
import static com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestConstants.NAME;
import static org.assertj.core.api.Assertions.assertThat;

class DmsMapperTest {

    private final DmsMapper mapper = new DmsMapperImpl();

    @Test
    @DisplayName(value = "Mapea la creación capitalizando y compactando el nombre")
    void givenCreateRequest_whenToDms_thenNormalizesName() {
        // When
        Dms dms = mapper.toDms(new DmsCreateRequest("  sAMPLE    dms "));
        // Then
        assertThat(dms.getName()).isEqualTo(NAME);
        assertThat(dms.getId()).isNull();
    }

    @Test
    @DisplayName(value = "Mapea un DMS a su respuesta")
    void givenDms_whenToResponse_thenMapsAllFields() {
        // Given
        Dms dms = DmsTestData.aDms().build();
        dms.setId(ID);
        // When
        DmsResponse response = mapper.toResponse(dms);
        // Then
        assertThat(response).isEqualTo(new DmsResponse(ID, NAME));
    }

    @Test
    @DisplayName(value = "Conserva el nombre cuando la actualización lo omite")
    void givenOmittedName_whenUpdateDms_thenKeepsName() {
        // Given
        Dms dms = DmsTestData.aDms().build();
        // When
        mapper.updateDms(new DmsUpdateRequest(null), dms);
        // Then
        assertThat(dms.getName()).isEqualTo(NAME);
    }

    @Test
    @DisplayName(value = "Normaliza el nombre enviado en la actualización")
    void givenName_whenUpdateDms_thenNormalizesName() {
        // Given
        Dms dms = DmsTestData.aDms().build();
        // When
        mapper.updateDms(new DmsUpdateRequest(" example  DMS "), dms);
        // Then
        assertThat(dms.getName()).isEqualTo("Example Dms");
    }

}
