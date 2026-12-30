package com.ddrissq.sigdosi.common.validation.annotation;

import com.ddrissq.sigdosi.common.validation.error.ValidationError;
import com.ddrissq.sigdosi.common.validation.validator.ValidCoordinatesValidator;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

@Target(value = { ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.TYPE_USE })
@Retention(value = RetentionPolicy.RUNTIME)
@Documented
@Constraint(validatedBy = ValidCoordinatesValidator.class)
public @interface ValidCoordinates {

    String message() default ValidationError.COORDINATES;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
