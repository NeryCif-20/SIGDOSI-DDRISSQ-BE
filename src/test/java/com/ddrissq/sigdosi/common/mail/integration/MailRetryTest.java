package com.ddrissq.sigdosi.common.mail.integration;

import com.ddrissq.sigdosi.iam.auth.mail.model.PasswordSetupMailData;
import com.ddrissq.sigdosi.iam.auth.mail.service.AuthMailService;
import com.ddrissq.sigdosi.iam.auth.model.PasswordSetupAction;
import com.ddrissq.sigdosi.shared.annotation.IntegrationTest;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@RequiredArgsConstructor
@IntegrationTest
@DirtiesContext
class MailRetryTest {

    private final AuthMailService authMailService;
    private final Executor mailAsyncExecutor;

    @MockitoBean
    private JavaMailSender mailSender;

    private final List<String> threads = new CopyOnWriteArrayList<>();

    @DynamicPropertySource
    static void shortDelays(DynamicPropertyRegistry registry) {
        registry.add("app.retry.mail.delay", () -> "10ms");
    }

    @BeforeEach
    void setUp() {
        given(mailSender.createMimeMessage()).willAnswer(invocation -> new MimeMessage((Session) null));
    }

    @ParameterizedTest
    @EnumSource(value = PasswordSetupAction.class)
    @DisplayName(value = "Un fallo temporal del servidor SMTP se reintenta en el ejecutor de correo")
    void givenTemporarySmtpFailure_whenSend_thenRetriesUntilItSucceeds(PasswordSetupAction action) {
        // Given
        failingAttempts(2, new MailSendException("Fallo provocado por la prueba"));
        // When
        sendAndAwait(action);
        // Then
        verify(mailSender, times(3)).send(any(MimeMessage.class));
        assertThat(threads).hasSize(3).allMatch(thread -> thread.startsWith("Mail-"));
    }

    @Test
    @DisplayName(value = "Un fallo persistente del servidor SMTP se intenta cuatro veces")
    void givenPersistentSmtpFailure_whenSend_thenStopsAtTheMaximum() {
        // Given
        failingAttempts(Integer.MAX_VALUE, new MailSendException("Fallo provocado por la prueba"));
        // When
        sendAndAwait(PasswordSetupAction.SET);
        // Then
        verify(mailSender, times(4)).send(any(MimeMessage.class));
    }

    @Test
    @DisplayName(value = "Una excepción no contemplada no se reintenta")
    void givenUnexpectedFailure_whenSend_thenDoesNotRetry() {
        // Given
        failingAttempts(Integer.MAX_VALUE, new IllegalStateException("Fallo provocado por la prueba"));
        // When
        sendAndAwait(PasswordSetupAction.SET);
        // Then
        verify(mailSender).send(any(MimeMessage.class));
    }

    private void failingAttempts(int failures, RuntimeException failure) {
        willAnswer(invocation -> {
            threads.add(Thread.currentThread().getName());
            if (threads.size() <= failures) {
                throw failure;
            }
            return null;
        }).given(mailSender).send(any(MimeMessage.class));
    }

    /**
     * Every attempt runs inside the same asynchronous task, so its completion means there are no more retries.
     */
    private void sendAndAwait(PasswordSetupAction action) {
        ThreadPoolExecutor tasks = ((ThreadPoolTaskExecutor) mailAsyncExecutor).getThreadPoolExecutor();
        long completed = tasks.getCompletedTaskCount();
        authMailService.sendPasswordSetupMail(PasswordSetupMailData.builder()
                .to("usuario@example.com")
                .name("Sample User")
                .action(action)
                .token("sample-token")
                .expiresAt(Instant.now())
                .build());
        Instant limit = Instant.now().plus(Duration.ofSeconds(20));
        while (tasks.getCompletedTaskCount() <= completed) {
            assertThat(Instant.now()).as("El envío no terminó").isBefore(limit);
            Thread.onSpinWait();
        }
    }

}
