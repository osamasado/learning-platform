package com.learningplatform.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpNotificationSenderTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    @Test
    void sendsAPlainTextMessageWithFromToAndReplyTo() {
        new SmtpNotificationSender(mailSender, "noreply@school.test")
                .send("staff@school.test", "visitor@example.com", "Trial request", "Details");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getFrom()).isEqualTo("noreply@school.test");
        assertThat(message.getTo()).containsExactly("staff@school.test");
        assertThat(message.getReplyTo()).isEqualTo("visitor@example.com");
        assertThat(message.getSubject()).isEqualTo("Trial request");
        assertThat(message.getText()).isEqualTo("Details");
    }

    @Test
    void omitsReplyToWhenThereIsNone() {
        new SmtpNotificationSender(mailSender, "noreply@school.test")
                .send("student@example.com", null, "Hello", "Body");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getReplyTo()).isNull();
    }

    @Test
    void refusesToStartWithoutASenderAddress() {
        assertThatThrownBy(() -> new SmtpNotificationSender(mailSender, " "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.notifications.from-address");
    }
}
