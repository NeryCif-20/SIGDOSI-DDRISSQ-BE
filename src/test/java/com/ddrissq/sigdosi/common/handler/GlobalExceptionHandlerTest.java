package com.ddrissq.sigdosi.common.handler;

import com.ddrissq.sigdosi.common.exception.ResourceAlreadyExistsException;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.healthcarenetwork.dms.error.DmsErrorDescriptor;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(value = MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @Mock
    private MessageService messageService;

    @InjectMocks
    private GlobalExceptionHandler handler;

    @Test
    @DisplayName(value = "Una restricción de unicidad responde igual que la comprobación previa")
    void givenUniqueConstraint_whenHandled_thenMatchesThePreviousCheck() {
        // Given
        DmsErrorDescriptor descriptor = DmsErrorDescriptor.ALREADY_EXISTS;
        given(messageService.getMessage(descriptor.messageKey())).willReturn("detalle");
        given(messageService.getMessage(descriptor.titleKey())).willReturn("titulo");
        ProblemDetail expected = handler.handleResourceAlreadyExistsException(
                new ResourceAlreadyExistsException(descriptor));
        // When
        ProblemDetail detail = handler.handleDataIntegrityViolationException(violationOf("dms_name_key"));
        // Then
        assertThat(detail.getStatus()).isEqualTo(409);
        assertThat(detail.getDetail()).isEqualTo(expected.getDetail());
        assertThat(detail.getTitle()).isEqualTo(expected.getTitle());
        assertThat(detail.getProperties()).containsEntry("code", descriptor.code());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"health_facility_image_path_key", "community_territory_check", "role_name_key"})
    @DisplayName(value = "Cualquier otra violación de integridad no se convierte en conflicto")
    void givenOtherViolation_whenHandled_thenRethrowsIt(String constraint) {
        // Given
        DataIntegrityViolationException exception = violationOf(constraint);
        // When + Then
        assertThatThrownBy(() -> handler.handleDataIntegrityViolationException(exception))
                .isSameAs(exception);
        verifyNoInteractions(messageService);
    }

    private DataIntegrityViolationException violationOf(String constraint) {
        return new DataIntegrityViolationException(
                "violación", new ConstraintViolationException("violación", new SQLException(), constraint));
    }

}
