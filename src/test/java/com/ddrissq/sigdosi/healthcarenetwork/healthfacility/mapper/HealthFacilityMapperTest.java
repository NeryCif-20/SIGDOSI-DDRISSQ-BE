package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.mapper;

import com.ddrissq.sigdosi.healthcarenetwork.community.support.CommunityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.dms.support.DmsTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityResponse;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityRequestTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestData;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacilitytype.support.HealthFacilityTypeTestData;
import com.ddrissq.sigdosi.healthcarenetwork.riss.support.RissTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestConstants.*;
import static org.assertj.core.api.Assertions.assertThat;

class HealthFacilityMapperTest {

    private final HealthFacilityMapper mapper = new HealthFacilityMapperImpl();

    @Test
    @DisplayName(value = "Mapea la creación con su punto y sin asignar relaciones")
    void givenCreateRequest_whenToHealthFacility_thenMapsFieldsAndIgnoresRelations() {
        // When
        HealthFacility facility = mapper.toHealthFacility(HealthFacilityRequestTestData.aCreateRequest().build());
        // Then
        assertThat(facility.getTotalLandArea()).isEqualTo(TOTAL_LAND_AREA);
        assertThat(facility.getStatus()).isEqualTo(STATUS);
        assertThat(facility.getLocation()).isEqualTo(HealthFacilityTestData.aPoint(LONGITUDE, LATITUDE));
        assertThat(facility.getNotes()).isEqualTo(NOTES);
        assertThat(facility.getCommunity()).isNull();
        assertThat(facility.getType()).isNull();
    }

    @Test
    @DisplayName(value = "Elimina de las notas el contenido peligroso y protege los enlaces")
    void givenUnsafeNotes_whenToHealthFacility_thenSanitizesThem() {
        // Given
        String notes = "<p onclick=\"x()\">Texto</p><script>alert(1)</script>"
                + "<a href=\"javascript:alert(1)\">malo</a><a href=\"https://example.test\">bueno</a>";
        // When
        HealthFacility facility = mapper.toHealthFacility(
                HealthFacilityRequestTestData.aCreateRequest().notes(notes).build());
        // Then
        assertThat(facility.getNotes())
                .contains("<p>Texto</p>", "href=\"https://example.test\"", "noopener")
                .doesNotContain("script", "onclick", "javascript", "alert");
    }

    @Test
    @DisplayName(value = "Mapea el establecimiento con su cadena territorial a la respuesta")
    void givenHealthFacility_whenToResponse_thenMapsRelations() {
        // Given
        HealthFacility facility = HealthFacilityTestData.aHealthFacility()
                .community(CommunityTestData.aCommunity()
                        .riss(RissTestData.aRiss().dms(DmsTestData.aDms().build()).build())
                        .build())
                .type(HealthFacilityTypeTestData.aType().build())
                .build();
        facility.setId(ID);
        // When
        HealthFacilityResponse response = mapper.toResponse(facility);
        // Then
        assertThat(response.id()).isEqualTo(ID);
        assertThat(response.community().riss().dms().name()).isNotBlank();
        assertThat(response.type().code()).isEqualTo(facility.getType().getCode());
        assertThat(response.location()).isEqualTo(facility.getLocation());
    }

    @Test
    @DisplayName(value = "Conserva todos los campos cuando la actualización no envía ninguno")
    void givenEmptyRequest_whenUpdate_thenKeepsFields() {
        // Given
        HealthFacility facility = HealthFacilityTestData.aHealthFacility().build();
        // When
        mapper.updateHealthFacility(HealthFacilityRequestTestData.anUpdateRequest().build(), facility);
        // Then
        assertThat(facility.getIsHeadquarters()).isFalse();
        assertThat(facility.getStatus()).isEqualTo(STATUS);
        assertThat(facility.getTotalLandArea()).isEqualTo(TOTAL_LAND_AREA);
        assertThat(facility.getBuildingFootprint()).isEqualTo(BUILDING_FOOTPRINT);
        assertThat(facility.getAvailableExpansionArea()).isEqualTo(EXPANSION_AREA);
        assertThat(facility.getPropertyTenure()).isEqualTo(TENURE);
        assertThat(facility.getPropertyStatus()).isEqualTo(PROPERTY_STATUS);
        assertThat(facility.getNotes()).isEqualTo(NOTES);
        assertThat(facility.getLocation()).isEqualTo(HealthFacilityTestData.aPoint(LONGITUDE, LATITUDE));
    }

    @Test
    @DisplayName(value = "Actualiza solo los campos enviados")
    void givenSomeFields_whenUpdate_thenChangesOnlyThose() {
        // Given
        HealthFacility facility = HealthFacilityTestData.aHealthFacility().build();
        // When
        mapper.updateHealthFacility(HealthFacilityRequestTestData.anUpdateRequest()
                .status(DIFFERENT_STATUS)
                .location(HealthFacilityTestData.aPoint(0, 0))
                .build(), facility);
        // Then
        assertThat(facility.getStatus()).isEqualTo(DIFFERENT_STATUS);
        assertThat(facility.getLocation()).isEqualTo(HealthFacilityTestData.aPoint(0, 0));
        assertThat(facility.getNotes()).isEqualTo(NOTES);
        assertThat(facility.getTotalLandArea()).isEqualTo(TOTAL_LAND_AREA);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "<script>alert(1)</script>"})
    @DisplayName(value = "Borra las notas al enviar una cadena vacía o sin contenido admitido")
    void givenNotesWithoutContent_whenUpdate_thenClearsThem(String notes) {
        // Given
        HealthFacility facility = HealthFacilityTestData.aHealthFacility().build();
        // When
        mapper.updateHealthFacility(
                HealthFacilityRequestTestData.anUpdateRequest().notes(notes).build(), facility);
        // Then
        assertThat(facility.getNotes()).isNull();
    }

}
