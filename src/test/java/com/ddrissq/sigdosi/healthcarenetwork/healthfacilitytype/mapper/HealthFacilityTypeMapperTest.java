package com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.mapper;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.dto.HealthFacilityTypeUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.model.HealthFacilityType;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

class HealthFacilityTypeMapperTest {

    private final HealthFacilityTypeMapper mapper = new HealthFacilityTypeMapperImpl();

    @Test
    @DisplayName(value = "Mapea la creación con el código en mayúsculas y el nombre capitalizado")
    void givenCreateRequest_whenToType_thenNormalizesCodeAndName() {
        // When
        HealthFacilityType type = mapper.toHealthFacilityType(
                new HealthFacilityTypeCreateRequest(" smp ", " sAMPLE   type "));
        // Then
        assertThat(type.getCode()).isEqualTo(CODE);
        assertThat(type.getName()).isEqualTo(NAME);
    }

    @Test
    @DisplayName(value = "Mapea un tipo a su respuesta")
    void givenType_whenToResponse_thenMapsAllFields() {
        // Given
        HealthFacilityType type = HealthFacilityTypeTestData.aType().build();
        type.setId(ID);
        // When
        HealthFacilityTypeResponse response = mapper.toResponse(type);
        // Then
        assertThat(response).isEqualTo(new HealthFacilityTypeResponse(ID, CODE, NAME));
    }

    @Test
    @DisplayName(value = "Conserva los campos omitidos en la actualización")
    void givenOmittedFields_whenUpdateType_thenKeepsThem() {
        // Given
        HealthFacilityType type = HealthFacilityTypeTestData.aType().build();
        // When
        mapper.updateHealthFacilityType(new HealthFacilityTypeUpdateRequest(null, null), type);
        // Then
        assertThat(type.getCode()).isEqualTo(CODE);
        assertThat(type.getName()).isEqualTo(NAME);
    }

    @Test
    @DisplayName(value = "Normaliza los campos enviados en la actualización")
    void givenFields_whenUpdateType_thenNormalizesThem() {
        // Given
        HealthFacilityType type = HealthFacilityTypeTestData.aType().build();
        // When
        mapper.updateHealthFacilityType(new HealthFacilityTypeUpdateRequest("exm", "example TYPE"), type);
        // Then
        assertThat(type.getCode()).isEqualTo(DIFFERENT_CODE);
        assertThat(type.getName()).isEqualTo(DIFFERENT_NAME);
    }

}
