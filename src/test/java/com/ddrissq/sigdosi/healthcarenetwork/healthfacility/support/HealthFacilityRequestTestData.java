package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityCreateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilitySearchRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.dto.HealthFacilityUpdateRequest;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacilityStatus;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.PropertyStatus;
import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.PropertyTenure;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.NoArgsConstructor;
import org.locationtech.jts.geom.Geometry;

import java.math.BigDecimal;
import java.util.UUID;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityRequestTestData {

    public static CreateRequestBuilder aCreateRequest() {
        return emptyCreateRequest()
                .community(ID)
                .type(DIFFERENT_ID)
                .isHeadquarters(false)
                .status(STATUS)
                .totalLandArea(TOTAL_LAND_AREA)
                .buildingFootprint(BUILDING_FOOTPRINT)
                .availableExpansionArea(EXPANSION_AREA)
                .propertyTenure(TENURE)
                .propertyStatus(PROPERTY_STATUS)
                .notes(NOTES)
                .location(HealthFacilityTestData.aPoint(LONGITUDE, LATITUDE));
    }

    public static HealthFacilitySearchRequest anEmptySearchRequest() {
        return new HealthFacilitySearchRequest(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    @Builder(builderMethodName = "emptyCreateRequest", builderClassName = "CreateRequestBuilder")
    private static HealthFacilityCreateRequest createRequest(
            UUID community,
            UUID type,
            Boolean isHeadquarters,
            HealthFacilityStatus status,
            BigDecimal totalLandArea,
            BigDecimal buildingFootprint,
            BigDecimal availableExpansionArea,
            PropertyTenure propertyTenure,
            PropertyStatus propertyStatus,
            String notes,
            Geometry location) {
        return new HealthFacilityCreateRequest(community, type, isHeadquarters, status, totalLandArea,
                buildingFootprint, availableExpansionArea, propertyTenure, propertyStatus, notes, location);
    }

    @Builder(builderMethodName = "anUpdateRequest", builderClassName = "UpdateRequestBuilder")
    private static HealthFacilityUpdateRequest updateRequest(
            UUID community,
            UUID type,
            Boolean isHeadquarters,
            HealthFacilityStatus status,
            BigDecimal totalLandArea,
            BigDecimal buildingFootprint,
            BigDecimal availableExpansionArea,
            PropertyTenure propertyTenure,
            PropertyStatus propertyStatus,
            String notes,
            Geometry location) {
        return new HealthFacilityUpdateRequest(community, type, isHeadquarters, status, totalLandArea,
                buildingFootprint, availableExpansionArea, propertyTenure, propertyStatus, notes, location);
    }

}
