package com.learningplatform.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import org.junit.jupiter.api.Test;

class SecretCipherTest {

    private static final String KEY = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
    private static final String OTHER_KEY =
            Base64.getEncoder().encodeToString("fedcba9876543210fedcba9876543210".getBytes());

    @Test
    void roundTripsAndNeverStoresThePlainText() {
        SecretCipher cipher = new SecretCipher(KEY);

        String stored = cipher.encrypt("s3cret-password");

        assertThat(stored).doesNotContain("s3cret-password");
        assertThat(cipher.decrypt(stored)).isEqualTo("s3cret-password");
    }

    @Test
    void usesAFreshIvSoTheSameValueEncryptsDifferently() {
        SecretCipher cipher = new SecretCipher(KEY);

        assertThat(cipher.encrypt("same")).isNotEqualTo(cipher.encrypt("same"));
    }

    @Test
    void aWrongKeyOrTamperedValueCannotBeDecrypted() {
        String stored = new SecretCipher(KEY).encrypt("value");

        assertThatThrownBy(() -> new SecretCipher(OTHER_KEY).decrypt(stored))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("cannot be decrypted");
    }

    @Test
    void withoutAKeyNothingCanBeEncrypted() {
        SecretCipher cipher = new SecretCipher("");

        assertThat(cipher.isConfigured()).isFalse();
        assertThatThrownBy(() -> cipher.encrypt("value")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsAKeyOfTheWrongLength() {
        String shortKey = Base64.getEncoder().encodeToString("too-short".getBytes());

        assertThatThrownBy(() -> new SecretCipher(shortKey)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }
}
