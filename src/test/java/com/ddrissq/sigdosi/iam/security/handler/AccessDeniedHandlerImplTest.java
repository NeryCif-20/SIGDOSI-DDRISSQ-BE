package com.ddrissq.sigdosi.iam.security.handler;

import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.iam.error.IamErrorDescriptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(value = MockitoExtension.class)
class AccessDeniedHandlerImplTest {

    private final ObjectMapper mapper = JsonMapper.builder()
            .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
            .build();

    @Mock
    private MessageService messageService;

    @Test
    @DisplayName(value = "Responde 403 con el detalle del acceso denegado")
    void givenDeniedRequest_whenHandle_thenWritesForbiddenProblem() throws IOException {
        // Given
        IamErrorDescriptor descriptor = IamErrorDescriptor.ACCESS_DENIED;
        given(messageService.getMessage(descriptor.messageKey())).willReturn("detail");
        given(messageService.getMessage(descriptor.titleKey())).willReturn("title");
        MockHttpServletResponse response = new MockHttpServletResponse();
        // When
        new AccessDeniedHandlerImpl(mapper, messageService).handle(
                new MockHttpServletRequest("GET", "/v1/users"), response, new AccessDeniedException("x"));
        // Then
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(mapper.readTree(response.getContentAsString()).get("code").asString())
                .isEqualTo(descriptor.code());
        verify(messageService).getMessage(descriptor.messageKey());
        verify(messageService).getMessage(descriptor.titleKey());
    }

}
