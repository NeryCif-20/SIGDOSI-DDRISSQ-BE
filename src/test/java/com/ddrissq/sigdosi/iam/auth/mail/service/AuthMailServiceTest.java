package com.ddrissq.sigdosi.iam.auth.mail.service;

import com.ddrissq.sigdosi.configuration.ApplicationProperties;
import com.ddrissq.sigdosi.common.mail.model.SendMailCommand;
import com.ddrissq.sigdosi.common.mail.service.MailService;
import com.ddrissq.sigdosi.common.message.service.MessageService;
import com.ddrissq.sigdosi.iam.auth.mail.configuration.AuthMailProperties;
import com.ddrissq.sigdosi.iam.auth.mail.model.AuthMailTemplate;
import com.ddrissq.sigdosi.iam.auth.mail.model.PasswordSetupMailData;
import com.ddrissq.sigdosi.iam.auth.model.PasswordSetupAction;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.ZoneId;

import static com.ddrissq.sigdosi.iam.auth.support.AuthTestConstants.TOKEN;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.EMAIL;
import static com.ddrissq.sigdosi.iam.user.support.UserTestConstants.FIRST_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(value = MockitoExtension.class)
class AuthMailServiceTest {

    @Mock
    private MailService mailService;

    @Mock
    private ApplicationProperties applicationProps;

    @Mock
    private AuthMailProperties authMailProps;

    @Mock
    private MessageService messageService;

    @InjectMocks
    private AuthMailService service;

    @Test
    @DisplayName(value = "Envía el correo con el enlace y la expiración en la zona de la aplicación")
    void givenMailData_whenSendPasswordSetupMail_thenBuildsCommand() {
        // Given
        given(applicationProps.zone()).willReturn(ZoneId.of("America/Guatemala"));
        given(applicationProps.client())
                .willReturn(new ApplicationProperties.ClientProperties("https://client.example.test"));
        given(authMailProps.setupPasswordPath()).willReturn("/setup/%s");
        given(messageService.getMessage("template.mail.auth.password-setup.reset.subject"))
                .willReturn("subject");
        // When
        service.sendPasswordSetupMail(PasswordSetupMailData.builder()
                .to(EMAIL)
                .name(FIRST_NAME)
                .action(PasswordSetupAction.RESET)
                .token(TOKEN)
                .expiresAt(Instant.parse("2026-01-15T18:30:00Z"))
                .build());
        // Then
        ArgumentCaptor<SendMailCommand> captor = ArgumentCaptor.forClass(SendMailCommand.class);
        verify(messageService).getMessage("template.mail.auth.password-setup.reset.subject");
        verify(mailService).sendMail(captor.capture());
        SendMailCommand command = captor.getValue();
        assertThat(command.to()).isEqualTo(EMAIL);
        assertThat(command.subject()).isEqualTo("subject");
        assertThat(command.template()).isEqualTo(AuthMailTemplate.PASSWORD_SETUP.getPath());
        assertThat(command.templateVariables())
                .containsEntry("action", "reset")
                .containsEntry("name", FIRST_NAME)
                .containsEntry("buttonLink", "https://client.example.test/setup/" + TOKEN)
                .containsEntry("expiresAt", "15/01/2026 a las 12:30");
    }

}
