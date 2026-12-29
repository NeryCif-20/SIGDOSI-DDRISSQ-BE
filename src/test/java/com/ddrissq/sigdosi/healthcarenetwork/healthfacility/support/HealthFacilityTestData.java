package com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support;

import com.ddrissq.sigdosi.healthcarenetwork.healthfacility.model.HealthFacility;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import static com.ddrissq.sigdosi.healthcarenetwork.healthfacility.support.HealthFacilityTestConstants.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HealthFacilityTestData {

    private static final GeometryFactory GEOMETRY = new GeometryFactory(new PrecisionModel(), 4326);

    public static HealthFacility.HealthFacilityBuilder aHealthFacility() {
        return HealthFacility.builder()
                .isHeadquarters(false)
                .status(STATUS)
                .totalLandArea(TOTAL_LAND_AREA)
                .buildingFootprint(BUILDING_FOOTPRINT)
                .availableExpansionArea(EXPANSION_AREA)
                .propertyTenure(TENURE)
                .propertyStatus(PROPERTY_STATUS)
                .notes(NOTES)
                .location(aPoint(LONGITUDE, LATITUDE));
    }

    public static Point aPoint(double longitude, double latitude) {
        return GEOMETRY.createPoint(new Coordinate(longitude, latitude));
    }

}
