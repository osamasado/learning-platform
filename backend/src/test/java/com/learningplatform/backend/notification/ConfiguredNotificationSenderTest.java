package com.learningplatform.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.learningplatform.backend.common.InvalidRequestException;

class ConfiguredNotificationSenderTest {

    private final NotificationSettingsService settingsService = mock(NotificationSettingsService.class);
    private final MailSenderFactory factory = mock(MailSenderFactory.class);
    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final ConfiguredNotificationSender sender = new ConfiguredNotificationSender(settingsService, factory);

    private static NotificationSettings settings(String senderName, String host, String from, String fromName) {
        return new NotificationSettings(senderName, true, 5, "", from, fromName, host, 587, "user", true, true, true);
    }

    private SimpleMailMessage sentMessage() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }

    @Test
    void logSenderSendsNoEmail() {
        when(settingsService.effective()).thenReturn(settings("log", "", "", ""));

        sender.send("a@example.com", null, "Hello", "Body");

        verify(factory, never()).create(any(), any());
    }

    @Test
    void smtpSenderBuildsTheConnectionFromTheCurrentSettingsAndSendsPlainText() {
        NotificationSettings current = settings("smtp", "smtp.school.test", "noreply@school.test", "Language School");
        when(settingsService.effective()).thenReturn(current);
        when(settingsService.smtpPassword()).thenReturn("secret");
        when(factory.create(current, "secret")).thenReturn(mailSender);

        sender.send("staff@school.test", "visitor@example.com", "Trial request", "Details");

        SimpleMailMessage message = sentMessage();
        assertThat(message.getFrom()).isEqualTo("Language School <noreply@school.test>");
        assertThat(message.getTo()).containsExactly("staff@school.test");
        assertThat(message.getReplyTo()).isEqualTo("visitor@example.com");
        assertThat(message.getSubject()).isEqualTo("Trial request");
        assertThat(message.getText()).isEqualTo("Details");
    }

    @Test
    void sendsToEveryAddressOfAStaffList() {
        NotificationSettings current = settings("smtp", "smtp.school.test", "noreply@school.test", "");
        when(settingsService.effective()).thenReturn(current);
        when(settingsService.smtpPassword()).thenReturn("");
        when(factory.create(current, "")).thenReturn(mailSender);

        sender.send("a@school.test, b@school.test;c@school.test", null, "Subject", "Body");

        SimpleMailMessage message = sentMessage();
        assertThat(message.getFrom()).isEqualTo("noreply@school.test");
        assertThat(message.getTo()).containsExactly("a@school.test", "b@school.test", "c@school.test");
        assertThat(message.getReplyTo()).isNull();
    }

    @Test
    void testEmailUsesSmtpEvenWhenTheLogSenderIsSelected() {
        NotificationSettings current = settings("log", "smtp.school.test", "noreply@school.test", "");
        when(settingsService.effective()).thenReturn(current);
        when(settingsService.smtpPassword()).thenReturn("secret");
        when(factory.create(current, "secret")).thenReturn(mailSender);

        sender.sendTestEmail("admin@school.test");

        assertThat(sentMessage().getTo()).containsExactly("admin@school.test");
    }

    @Test
    void testEmailExplainsWhatIsMissing() {
        when(settingsService.effective()).thenReturn(settings("smtp", "", "noreply@school.test", ""));
        assertThatThrownBy(() -> sender.sendTestEmail("admin@school.test"))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("host");

        when(settingsService.effective()).thenReturn(settings("smtp", "smtp.school.test", "", ""));
        assertThatThrownBy(() -> sender.sendTestEmail("admin@school.test"))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("from");
    }
}
