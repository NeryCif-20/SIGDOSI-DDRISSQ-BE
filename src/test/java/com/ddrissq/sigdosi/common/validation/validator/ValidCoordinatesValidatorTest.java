package com.ddrissq.sigdosi.common.validation.validator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import static org.assertj.core.api.Assertions.assertThat;

class ValidCoordinatesValidatorTest {

    private final ValidCoordinatesValidator validator = new ValidCoordinatesValidator();

    @Test
    @DisplayName(value = "Admite la ausencia de ubicación y el punto 0,0")
    void givenNullOrOrigin_whenValidated_thenIsValid() {
        // When + Then
        assertThat(validator.isValid(null, null)).isTrue();
        assertThat(validator.isValid(point(4326, new Coordinate(0, 0)), null)).isTrue();
    }

    @Test
    @DisplayName(value = "Rechaza un punto vacío y un punto en otro sistema de referencia")
    void givenEmptyPointOrOtherSrid_whenValidated_thenIsInvalid() {
        // Given
        Point empty = new GeometryFactory(new PrecisionModel(), 4326).createPoint();
        // When + Then
        assertThat(validator.isValid(empty, null)).isFalse();
        assertThat(validator.isValid(point(32615, new Coordinate(0, 0)), null)).isFalse();
    }

    private Point point(int srid, Coordinate coordinate) {
        return new GeometryFactory(new PrecisionModel(), srid).createPoint(coordinate);
    }

}
