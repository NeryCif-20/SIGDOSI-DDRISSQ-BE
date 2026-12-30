package com.ddrissq.sigdosi.common.validation.validator;

import com.ddrissq.sigdosi.common.validation.annotation.ValidCoordinates;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.Point;

public class ValidCoordinatesValidator implements ConstraintValidator<ValidCoordinates, Geometry> {

    private static final int WGS84_SRID = 4326;
    private static final double MAX_LONGITUDE = 180;
    private static final double MAX_LATITUDE = 90;

    @Override
    public boolean isValid(Geometry geometry, ConstraintValidatorContext context) {
        // Other geometry types are rejected by AllowedGeometryTypes.
        if (!(geometry instanceof Point point)) {
            return true;
        }
        if (point.isEmpty() || point.getSRID() != WGS84_SRID) {
            return false;
        }
        Coordinate coordinate = point.getCoordinate();
        // NaN and infinite values fail both range checks. An absent Z is NaN.
        return Math.abs(coordinate.getX()) <= MAX_LONGITUDE
                && Math.abs(coordinate.getY()) <= MAX_LATITUDE
                && Double.isNaN(coordinate.getZ());
    }

}
