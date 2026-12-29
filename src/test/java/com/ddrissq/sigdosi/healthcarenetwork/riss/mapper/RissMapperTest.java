package com.ddrissq.sigdosi.healthcarenetwork.riss.mapper;

import com.ddrissq.sigdosi.healthcarenetwork.dms.mapper.DmsMapperImpl;
import com.ddrissq.sigdosi.healthcarenetwork.dms.model.Dms;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissResponse;
import com.ddrissq.sigdosi.healthcarenetwork.riss.dto.RissUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.riss.model.Riss;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

class RissMapperTest {

    private final RissMapper mapper = new RissMapperImpl(new DmsMapperImpl());

    @Test
    @DisplayName(value = "Mapea la creación normalizando el nombre y sin asignar el DMS")
    void givenCreateRequest_whenToRiss_thenNormalizesNameAndIgnoresDms() {
        // When
        Riss riss = mapper.toRiss(new RissCreateRequest(ID, " sAMPLE   riss "));
        // Then
        assertThat(riss.getName()).isEqualTo(NAME);
        assertThat(riss.getDms()).isNull();
    }

    @Test
    @DisplayName(value = "Mapea la RISS con su DMS a la respuesta")
    void givenRiss_whenToResponse_thenMapsDms() {
        // Given
        Dms dms = DmsTestData.aDms().build();
        Riss riss = RissTestData.aRiss().dms(dms).build();
        riss.setId(ID);
        // When
        RissResponse response = mapper.toResponse(riss);
        // Then
        assertThat(response.id()).isEqualTo(ID);
        assertThat(response.name()).isEqualTo(NAME);
        assertThat(response.dms().name()).isEqualTo(dms.getName());
    }

    @Test
    @DisplayName(value = "La actualización no toca el DMS ni el nombre omitido")
    void givenOmittedName_whenUpdateRiss_thenKeepsFields() {
        // Given
        Dms dms = DmsTestData.aDms().build();
        Riss riss = RissTestData.aRiss().dms(dms).build();
        // When
        mapper.updateRiss(new RissUpdateRequest(DIFFERENT_ID, null), riss);
        // Then
        assertThat(riss.getName()).isEqualTo(NAME);
        assertThat(riss.getDms()).isSameAs(dms);
    }

    @Test
    @DisplayName(value = "Normaliza el nombre enviado en la actualización")
    void givenName_whenUpdateRiss_thenNormalizesName() {
        // Given
        Riss riss = RissTestData.aRiss().build();
        // When
        mapper.updateRiss(new RissUpdateRequest(null, " example  RISS "), riss);
        // Then
        assertThat(riss.getName()).isEqualTo(DIFFERENT_NAME);
    }

}
