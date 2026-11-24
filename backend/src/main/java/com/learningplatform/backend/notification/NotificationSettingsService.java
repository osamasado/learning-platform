package com.learningplatform.backend.notification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.audit.AuditService;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.User;

/**
 * Notification settings an admin can change at runtime (#103). Each value is the saved one when a row
 * exists in {@code app_settings}, otherwise the application property default, so existing deployments
 * keep working until the first save. Saving writes every value, which from then on overrides the
 * properties.
 */
@Service
public class NotificationSettingsService {

    public static final String AUDIT_ACTION = "settings.notifications.updated";
    public static final String AUDIT_ENTITY = "notification_settings";
    /** audit_events needs an entity id; the settings are a singleton, so it is a fixed one. */
    public static final UUID AUDIT_ENTITY_ID = new UUID(0L, 0L);

    private static final String SENDER = "sender";
    private static final String ENABLED = "enabled";
    private static final String MAX_ATTEMPTS = "max_attempts";
    private static final String STAFF_ADDRESS = "staff_address";
    private static final String FROM_ADDRESS = "from_address";
    private static final String FROM_NAME = "from_name";
    private static final String SMTP_HOST = "smtp_host";
    private static final String SMTP_PORT = "smtp_port";
    private static final String SMTP_USERNAME = "smtp_username";
    private static final String SMTP_PASSWORD = "smtp_password";
    private static final String SMTP_AUTH = "smtp_auth";
    private static final String SMTP_STARTTLS = "smtp_starttls";
    private static final String TYPE_PREFIX = "type_enabled.";

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s,;<>]++@[^@\\s,;<>.]++\\.[^@\\s,;<>]++$");

    private final AppSettingRepository repository;
    private final SecretCipher cipher;
    private final AuditService auditService;

    private final String defaultSender;
    private final boolean defaultEnabled;
    private final int defaultMaxAttempts;
    private final String defaultStaffAddress;
    private final String defaultFromAddress;
    private final String defaultFromName;
    private final String defaultHost;
    private final int defaultPort;
    private final String defaultUsername;
    private final String defaultPassword;
    private final boolean defaultAuth;
    private final boolean defaultStartTls;

    public NotificationSettingsService(AppSettingRepository repository, SecretCipher cipher,
            AuditService auditService,
            @Value("${app.notifications.sender:log}") String defaultSender,
            @Value("${app.notifications.enabled:true}") boolean defaultEnabled,
            @Value("${app.notifications.max-attempts:5}") int defaultMaxAttempts,
            @Value("${app.notifications.staff-address:}") String defaultStaffAddress,
            @Value("${app.notifications.from-address:}") String defaultFromAddress,
            @Value("${app.notifications.from-name:}") String defaultFromName,
            @Value("${spring.mail.host:}") String defaultHost,
            @Value("${spring.mail.port:587}") int defaultPort,
            @Value("${spring.mail.username:}") String defaultUsername,
            @Value("${spring.mail.password:}") String defaultPassword,
            @Value("${spring.mail.properties.mail.smtp.auth:false}") boolean defaultAuth,
            @Value("${spring.mail.properties.mail.smtp.starttls.enable:false}") boolean defaultStartTls) {
        this.repository = repository;
        this.cipher = cipher;
        this.auditService = auditService;
        this.defaultSender = defaultSender;
        this.defaultEnabled = defaultEnabled;
        this.defaultMaxAttempts = defaultMaxAttempts;
        this.defaultStaffAddress = defaultStaffAddress;
        this.defaultFromAddress = defaultFromAddress;
        this.defaultFromName = defaultFromName;
        this.defaultHost = defaultHost;
        this.defaultPort = defaultPort;
        this.defaultUsername = defaultUsername;
        this.defaultPassword = defaultPassword;
        this.defaultAuth = defaultAuth;
        this.defaultStartTls = defaultStartTls;
    }

    public NotificationSettings effective() {
        return effective(load());
    }

    /** The SMTP password in clear text, for building the mail connection only; never expose it. */
    public String smtpPassword() {
        String saved = load().get(SMTP_PASSWORD);
        if (saved == null) {
            return defaultPassword;
        }
        return saved.isEmpty() ? "" : cipher.decrypt(saved);
    }

    public boolean isTypeEnabled(String type) {
        String saved = load().get(TYPE_PREFIX + type);
        return saved == null || Boolean.parseBoolean(saved);
    }

    /** Why delivery cannot run with the current settings, or empty when it can. */
    public Optional<String> deliveryBlockedReason() {
        return blockedReason(effective());
    }

    public NotificationSettingsDto read() {
        Map<String, String> saved = load();
        NotificationSettings current = effective(saved);
        List<NotificationSettingsDto.TypeSetting> types = NotificationTemplateDefinition.ALL.stream()
                .map(definition -> new NotificationSettingsDto.TypeSetting(definition.type(), definition.label(),
                        definition.audience(), !"false".equals(saved.get(TYPE_PREFIX + definition.type()))))
                .toList();
        return new NotificationSettingsDto(current.sender(), current.enabled(), current.maxAttempts(),
                current.staffAddress(), current.fromAddress(), current.fromName(),
                new NotificationSettingsDto.Smtp(current.smtpHost(), current.smtpPort(), current.smtpUsername(),
                        current.smtpPasswordSet(), current.smtpAuth(), current.smtpStartTls()),
                types, cipher.isConfigured(), blockedReason(current).orElse(null));
    }

    @Transactional
    public NotificationSettingsDto update(User actor, UpdateNotificationSettingsRequest request) {
        validate(request);
        Map<String, String> before = load();
        NotificationSettings previous = effective(before);

        UpdateNotificationSettingsRequest.Smtp smtp = request.smtp();
        List<String> changed = new ArrayList<>();
        save(actor, SENDER, request.sender());
        save(actor, ENABLED, String.valueOf(request.workerEnabled()));
        save(actor, MAX_ATTEMPTS, String.valueOf(request.maxAttempts()));
        save(actor, STAFF_ADDRESS, request.staffAddress().trim());
        save(actor, FROM_ADDRESS, request.fromAddress().trim());
        save(actor, FROM_NAME, request.fromName().trim());
        save(actor, SMTP_HOST, smtp.host().trim());
        save(actor, SMTP_PORT, String.valueOf(smtp.port()));
        save(actor, SMTP_USERNAME, smtp.username().trim());
        save(actor, SMTP_AUTH, String.valueOf(smtp.auth()));
        save(actor, SMTP_STARTTLS, String.valueOf(smtp.startTls()));

        if (smtp.password() != null && !smtp.password().isEmpty()) {
            save(actor, SMTP_PASSWORD, cipher.encrypt(smtp.password()));
            changed.add("smtp password (changed)");
        } else if (smtp.clearPassword()) {
            save(actor, SMTP_PASSWORD, "");
            changed.add("smtp password (removed)");
        }
        for (NotificationTemplateDefinition definition : NotificationTemplateDefinition.ALL) {
            Boolean enabled = request.typeEnabled().get(definition.type());
            if (enabled != null) {
                String old = before.get(TYPE_PREFIX + definition.type());
                if (!String.valueOf(enabled).equals(old == null ? "true" : old)) {
                    changed.add(definition.type() + (enabled ? " enabled" : " disabled"));
                }
                save(actor, TYPE_PREFIX + definition.type(), String.valueOf(enabled));
            }
        }

        NotificationSettings now = effective(load());
        compare(changed, "sender", previous.sender(), now.sender());
        compare(changed, "worker enabled", previous.enabled(), now.enabled());
        compare(changed, "max attempts", previous.maxAttempts(), now.maxAttempts());
        compare(changed, "staff address", previous.staffAddress(), now.staffAddress());
        compare(changed, "from address", previous.fromAddress(), now.fromAddress());
        compare(changed, "from name", previous.fromName(), now.fromName());
        compare(changed, "smtp host", previous.smtpHost(), now.smtpHost());
        compare(changed, "smtp port", previous.smtpPort(), now.smtpPort());
        compare(changed, "smtp username", previous.smtpUsername(), now.smtpUsername());
        compare(changed, "smtp auth", previous.smtpAuth(), now.smtpAuth());
        compare(changed, "smtp starttls", previous.smtpStartTls(), now.smtpStartTls());

        auditService.record(actor.getId(), AUDIT_ACTION, AUDIT_ENTITY, AUDIT_ENTITY_ID,
                changed.isEmpty() ? "Saved without changes." : "Changed: " + String.join(", ", changed) + ".");
        return read();
    }

    private void validate(UpdateNotificationSettingsRequest request) {
        String staff = request.staffAddress().trim();
        if (!staff.isEmpty()) {
            for (String address : staff.split("[,;]")) {
                if (!EMAIL.matcher(address.trim()).matches()) {
                    throw new InvalidRequestException("'" + address.trim() + "' is not a valid staff email address.");
                }
            }
        }
        String from = request.fromAddress().trim();
        if (!from.isEmpty() && !EMAIL.matcher(from).matches()) {
            throw new InvalidRequestException("'" + from + "' is not a valid sender email address.");
        }
        for (String type : request.typeEnabled().keySet()) {
            if (NotificationTemplateDefinition.find(type).isEmpty()) {
                throw new InvalidRequestException("Unknown notification type '" + type + "'.");
            }
        }
        UpdateNotificationSettingsRequest.Smtp smtp = request.smtp();
        boolean newPassword = smtp.password() != null && !smtp.password().isEmpty();
        if (newPassword && !cipher.isConfigured()) {
            throw new InvalidRequestException(
                    "The SMTP password cannot be saved because no encryption key is configured on the server "
                            + "(app.settings.encryption-key).");
        }
        if (newPassword && smtp.clearPassword()) {
            throw new InvalidRequestException("Enter a new password or remove the saved one, not both.");
        }
    }

    private Map<String, String> load() {
        Map<String, String> values = new HashMap<>();
        repository.findAll().forEach(setting -> values.put(setting.getKey(), setting.getValue()));
        return values;
    }

    private NotificationSettings effective(Map<String, String> saved) {
        String password = saved.get(SMTP_PASSWORD);
        boolean passwordSet = password == null ? !defaultPassword.isBlank() : !password.isEmpty();
        return new NotificationSettings(
                text(saved, SENDER, defaultSender),
                Boolean.parseBoolean(text(saved, ENABLED, String.valueOf(defaultEnabled))),
                Integer.parseInt(text(saved, MAX_ATTEMPTS, String.valueOf(defaultMaxAttempts))),
                text(saved, STAFF_ADDRESS, defaultStaffAddress),
                text(saved, FROM_ADDRESS, defaultFromAddress),
                text(saved, FROM_NAME, defaultFromName),
                text(saved, SMTP_HOST, defaultHost),
                Integer.parseInt(text(saved, SMTP_PORT, String.valueOf(defaultPort))),
                text(saved, SMTP_USERNAME, defaultUsername),
                passwordSet,
                Boolean.parseBoolean(text(saved, SMTP_AUTH, String.valueOf(defaultAuth))),
                Boolean.parseBoolean(text(saved, SMTP_STARTTLS, String.valueOf(defaultStartTls))));
    }

    private static Optional<String> blockedReason(NotificationSettings settings) {
        if (!NotificationSettings.SENDER_SMTP.equals(settings.sender())) {
            return Optional.empty();
        }
        if (settings.smtpHost().isBlank()) {
            return Optional.of("The SMTP server host is not set.");
        }
        if (settings.fromAddress().isBlank()) {
            return Optional.of("The sender (from) address is not set.");
        }
        return Optional.empty();
    }

    private static String text(Map<String, String> saved, String key, String fallback) {
        String value = saved.get(key);
        return value == null ? fallback : value;
    }

    private void save(User actor, String key, String value) {
        AppSetting setting = repository.findById(key).orElseGet(AppSetting::new);
        setting.setKey(key);
        setting.setValue(value);
        setting.setUpdatedAt(Instant.now());
        setting.setUpdatedBy(actor.getId());
        repository.save(setting);
    }

    private static void compare(List<String> changed, String name, Object before, Object after) {
        if (!before.equals(after)) {
            changed.add(name);
        }
    }
}
