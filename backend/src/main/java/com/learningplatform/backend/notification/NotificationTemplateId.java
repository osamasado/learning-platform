package com.learningplatform.backend.notification;

import java.io.Serializable;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
public class NotificationTemplateId implements Serializable {

    private String type;
    private String locale;

    public NotificationTemplateId(String type, String locale) {
        this.type = type;
        this.locale = locale;
    }
}
