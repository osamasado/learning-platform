package com.learningplatform.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class NotificationTemplateServiceTest {

    @Autowired
    private NotificationTemplateService templateService;

    @Autowired
    private UserRepository userRepository;

    private User admin() {
        return userRepository.save(TestUsers.build("template-admin@example.com", "hash", Role.ADMIN,
                UserStatus.ACTIVE));
    }

    private static SaveNotificationTemplateRequest text(String subject, String body) {
        return new SaveNotificationTemplateRequest(subject, body);
    }

    @Test
    void builtInDefaultsKeepTheOriginalWording() {
        NotificationTemplateService.Rendered trial = templateService.render(NotificationType.TRIAL_BOOKING, "en",
                Map.of("fullName", "Tina", "email", "tina@example.com", "courseSlug", "german-a1",
                        "message", "(none)"));
        assertThat(trial.subject()).isEqualTo("New trial lesson request: german-a1");
        assertThat(trial.body()).isEqualTo(
                "Full name: Tina\nEmail: tina@example.com\nCourse: german-a1\nMessage: (none)");

        NotificationTemplateService.Rendered reminder = templateService.render(NotificationType.LESSON_REMINDER,
                "de", Map.of("lessonTitle", "Greetings", "courseSlug", "german-a1",
                        "startsAt", "2026-12-01T17:00:00Z", "joinLine", " Join: https://m.test/x"));
        assertThat(reminder.subject()).isEqualTo("Lesson reminder: Greetings");
        assertThat(reminder.body()).isEqualTo(
                "Your lesson 'Greetings' (german-a1) starts at 2026-12-01T17:00:00Z (UTC). Join: https://m.test/x");
    }

    @Test
    void aSavedTextReplacesTheDefaultForThatLanguageOnly() {
        User admin = admin();
        templateService.save(admin, NotificationType.LESSON_CANCELLED, "de",
                text("Abgesagt: {{lessonTitle}}", "Die Stunde {{lessonTitle}} fällt aus. Grund: {{reason}}"));
        Map<String, String> values = Map.of("lessonTitle", "Begrüßung", "courseSlug", "german-a1", "reason", "krank");

        NotificationTemplateService.Rendered german = templateService.render(NotificationType.LESSON_CANCELLED,
                "de", values);
        NotificationTemplateService.Rendered arabic = templateService.render(NotificationType.LESSON_CANCELLED,
                "ar", values);

        assertThat(german.subject()).isEqualTo("Abgesagt: Begrüßung");
        assertThat(german.body()).isEqualTo("Die Stunde Begrüßung fällt aus. Grund: krank");
        assertThat(arabic.subject()).isEqualTo("Lesson cancelled: Begrüßung");
    }

    @Test
    void otherLanguagesFallBackToTheCustomEnglishTextBeforeTheDefault() {
        templateService.save(admin(), NotificationType.CONTACT_MESSAGE, "en",
                text("Contact: {{fullName}}", "{{message}}"));

        NotificationTemplateService.Rendered arabic = templateService.render(NotificationType.CONTACT_MESSAGE, "ar",
                Map.of("fullName", "Sam", "email", "s@example.com", "message", "Hi"));

        assertThat(arabic.subject()).isEqualTo("Contact: Sam");
        assertThat(arabic.body()).isEqualTo("Hi");
    }

    @Test
    void anUnknownLanguageUsesEnglish() {
        NotificationTemplateService.Rendered rendered = templateService.render(NotificationType.CONTACT_MESSAGE,
                "xx", Map.of("fullName", "Sam", "email", "s@example.com", "message", "Hi"));

        assertThat(rendered.subject()).isEqualTo("New contact message from Sam");
    }

    @Test
    void valuesAreNotExpandedAgainAndSubjectsStayOnOneLine() {
        NotificationTemplateService.Rendered rendered = templateService.render(NotificationType.CONTACT_MESSAGE,
                "en", Map.of("fullName", "Evil\r\nBcc: x@evil.test {{email}}", "email", "secret@example.com",
                        "message", "$1 \\ {{fullName}}"));

        assertThat(rendered.subject()).isEqualTo("New contact message from Evil Bcc: x@evil.test {{email}}");
        assertThat(rendered.subject()).doesNotContain("\n").doesNotContain("secret@example.com");
        assertThat(rendered.body()).endsWith("Message: $1 \\ {{fullName}}");
    }

    @Test
    void placeholdersOutsideTheAllowedListAreRejected() {
        User admin = admin();

        assertThatThrownBy(() -> templateService.save(admin, NotificationType.CONTACT_MESSAGE, "en",
                text("Hi {{fullName}}", "Password: {{password}}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("{{password}}");
        assertThat(templateService.list().stream().filter(NotificationTemplateDto::custom)).isEmpty();
    }

    @Test
    void unknownTypeOrLanguageIsRejected() {
        User admin = admin();

        assertThatThrownBy(() -> templateService.save(admin, "nope", "en", text("S", "B")))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> templateService.save(admin, NotificationType.CONTACT_MESSAGE, "fr", text("S", "B")))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void listCoversEveryTypeAndLanguageAndMarksCustomTexts() {
        templateService.save(admin(), NotificationType.TRIAL_BOOKING, "ar", text("طلب", "{{fullName}}"));

        var all = templateService.list();

        assertThat(all).hasSize(NotificationTemplateDefinition.ALL.size() * 3);
        assertThat(all.stream().filter(NotificationTemplateDto::custom))
                .singleElement().satisfies(custom -> {
                    assertThat(custom.type()).isEqualTo(NotificationType.TRIAL_BOOKING);
                    assertThat(custom.locale()).isEqualTo("ar");
                    assertThat(custom.defaultSubject()).isEqualTo("New trial lesson request: {{courseSlug}}");
                });
    }

    @Test
    void resetBringsBackTheDefault() {
        User admin = admin();
        templateService.save(admin, NotificationType.CONTACT_MESSAGE, "en", text("Custom", "Custom body"));

        NotificationTemplateDto reset = templateService.reset(admin, NotificationType.CONTACT_MESSAGE, "en");

        assertThat(reset.custom()).isFalse();
        assertThat(reset.subject()).isEqualTo("New contact message from {{fullName}}");
        assertThat(templateService.render(NotificationType.CONTACT_MESSAGE, "en",
                Map.of("fullName", "Sam", "email", "e", "message", "m")).subject())
                .isEqualTo("New contact message from Sam");
    }
}
