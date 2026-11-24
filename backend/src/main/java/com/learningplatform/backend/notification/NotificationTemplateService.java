package com.learningplatform.backend.notification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.audit.AuditService;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.User;

import lombok.RequiredArgsConstructor;

/**
 * Renders the email text for a notification and lets admins replace the built-in text (#103).
 * Lookup order: the admin's text for the recipient's language, the admin's English text, then the
 * built-in English default. Rendering replaces {@code {{name}}} in one pass, so a value that itself
 * contains {@code {{...}}} is never expanded, and line breaks are removed from the subject.
 */
@Service
@RequiredArgsConstructor
public class NotificationTemplateService {

    public static final List<String> LOCALES = List.of("en", "ar", "de");
    public static final String AUDIT_ACTION_SAVED = "settings.template.saved";
    public static final String AUDIT_ACTION_RESET = "settings.template.reset";
    public static final String AUDIT_ENTITY = "notification_template";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");

    private final NotificationTemplateRepository repository;
    private final AuditService auditService;

    public record Rendered(String subject, String body) {
    }

    public Rendered render(String type, String locale, Map<String, String> values) {
        NotificationTemplateDefinition definition = definition(type);
        String language = LOCALES.contains(locale) ? locale : "en";
        String subject = definition.defaultSubject();
        String body = definition.defaultBody();
        Optional<NotificationTemplate> custom = repository.findById(new NotificationTemplateId(type, language));
        if (custom.isEmpty() && !"en".equals(language)) {
            custom = repository.findById(new NotificationTemplateId(type, "en"));
        }
        if (custom.isPresent()) {
            subject = custom.get().getSubject();
            body = custom.get().getBody();
        }
        return new Rendered(singleLine(fill(subject, values)), fill(body, values));
    }

    @Transactional(readOnly = true)
    public List<NotificationTemplateDto> list() {
        List<NotificationTemplateDto> result = new ArrayList<>();
        for (NotificationTemplateDefinition definition : NotificationTemplateDefinition.ALL) {
            for (String locale : LOCALES) {
                result.add(toDto(definition, locale,
                        repository.findById(new NotificationTemplateId(definition.type(), locale)).orElse(null)));
            }
        }
        return result;
    }

    @Transactional
    public NotificationTemplateDto save(User actor, String type, String locale,
            SaveNotificationTemplateRequest request) {
        NotificationTemplateDefinition definition = definition(type);
        requireLocale(locale);
        String subject = request.subject().trim();
        String body = request.body();
        requirePlaceholdersAllowed(definition, subject + "\n" + body);

        NotificationTemplate template = repository.findById(new NotificationTemplateId(type, locale))
                .orElseGet(NotificationTemplate::new);
        template.setType(type);
        template.setLocale(locale);
        template.setSubject(subject);
        template.setBody(body);
        template.setUpdatedAt(Instant.now());
        template.setUpdatedBy(actor.getId());
        repository.save(template);

        auditService.record(actor.getId(), AUDIT_ACTION_SAVED, AUDIT_ENTITY, entityId(type, locale),
                "Saved the " + locale + " text of '" + type + "'.");
        return toDto(definition, locale, template);
    }

    @Transactional
    public NotificationTemplateDto reset(User actor, String type, String locale) {
        NotificationTemplateDefinition definition = definition(type);
        requireLocale(locale);
        NotificationTemplateId id = new NotificationTemplateId(type, locale);
        if (repository.existsById(id)) {
            repository.deleteById(id);
            auditService.record(actor.getId(), AUDIT_ACTION_RESET, AUDIT_ENTITY, entityId(type, locale),
                    "Reset the " + locale + " text of '" + type + "' to the default.");
        }
        return toDto(definition, locale, null);
    }

    private static NotificationTemplateDto toDto(NotificationTemplateDefinition definition, String locale,
            NotificationTemplate custom) {
        return new NotificationTemplateDto(definition.type(), definition.label(), definition.audience(), locale,
                custom == null ? definition.defaultSubject() : custom.getSubject(),
                custom == null ? definition.defaultBody() : custom.getBody(), custom != null,
                definition.defaultSubject(), definition.defaultBody(), definition.placeholders());
    }

    private static NotificationTemplateDefinition definition(String type) {
        return NotificationTemplateDefinition.find(type)
                .orElseThrow(() -> new NoSuchElementException("No notification type '" + type + "'"));
    }

    private static void requireLocale(String locale) {
        if (!LOCALES.contains(locale)) {
            throw new InvalidRequestException("Unknown language '" + locale + "'. Use one of " + LOCALES + ".");
        }
    }

    private static void requirePlaceholdersAllowed(NotificationTemplateDefinition definition, String text) {
        Set<String> allowed = new LinkedHashSet<>();
        definition.placeholders().forEach(placeholder -> allowed.add(placeholder.name()));
        Set<String> unknown = new LinkedHashSet<>();
        Matcher matcher = PLACEHOLDER.matcher(text);
        while (matcher.find()) {
            if (!allowed.contains(matcher.group(1))) {
                unknown.add("{{" + matcher.group(1) + "}}");
            }
        }
        if (!unknown.isEmpty()) {
            throw new InvalidRequestException("Unknown placeholder(s) " + String.join(", ", unknown)
                    + ". Allowed: " + allowed.stream().map(name -> "{{" + name + "}}").toList() + ".");
        }
    }

    private static String fill(String template, Map<String, String> values) {
        return PLACEHOLDER.matcher(template).replaceAll(match -> Matcher.quoteReplacement(
                values.getOrDefault(match.group(1), "")));
    }

    private static String singleLine(String subject) {
        String flat = subject.replaceAll("[\\r\\n]+", " ").trim();
        return flat.length() > 200 ? flat.substring(0, 200) : flat;
    }

    private static UUID entityId(String type, String locale) {
        return UUID.nameUUIDFromBytes((type + ":" + locale).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
