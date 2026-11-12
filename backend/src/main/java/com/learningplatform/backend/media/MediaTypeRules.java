package com.learningplatform.backend.media;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import com.learningplatform.backend.common.InvalidRequestException;

/**
 * Allow-list of uploadable file types. A file is accepted only when its extension is allowed, the
 * declared content type is one of that extension's types, and the first bytes look like that
 * format, so a renamed executable or HTML file cannot pass as a PDF or image.
 */
final class MediaTypeRules {

    static final int HEADER_BYTES = 16;

    private record Rule(Set<String> contentTypes, Predicate<byte[]> magic) {
    }

    private static final Map<String, Rule> RULES = Map.of(
            "pdf", new Rule(Set.of("application/pdf"), h -> startsWith(h, 0, "%PDF-")),
            "png", new Rule(Set.of("image/png"),
                    h -> h.length >= 4 && (h[0] & 0xFF) == 0x89 && startsWith(h, 1, "PNG")),
            "jpg", new Rule(Set.of("image/jpeg"), MediaTypeRules::isJpeg),
            "jpeg", new Rule(Set.of("image/jpeg"), MediaTypeRules::isJpeg),
            "mp3", new Rule(Set.of("audio/mpeg"), MediaTypeRules::isMp3),
            "wav", new Rule(Set.of("audio/wav", "audio/x-wav", "audio/wave"),
                    h -> startsWith(h, 0, "RIFF") && startsWith(h, 8, "WAVE")),
            "ogg", new Rule(Set.of("audio/ogg", "application/ogg"), h -> startsWith(h, 0, "OggS")),
            "mp4", new Rule(Set.of("video/mp4"), h -> startsWith(h, 4, "ftyp")));

    private MediaTypeRules() {
    }

    /** Validates the upload and returns the normalized content type to store. */
    static String validate(String filename, String declaredContentType, byte[] header) {
        String extension = extensionOf(filename);
        Rule rule = RULES.get(extension);
        if (rule == null) {
            throw new InvalidRequestException("Files of this type are not allowed. Allowed extensions: "
                    + String.join(", ", RULES.keySet().stream().sorted().toList()) + ".");
        }
        String contentType = normalize(declaredContentType);
        if (!rule.contentTypes().contains(contentType)) {
            throw new InvalidRequestException("The declared content type does not match the file extension.");
        }
        if (!rule.magic().test(header)) {
            throw new InvalidRequestException("The file content does not match its declared type.");
        }
        return contentType;
    }

    private static String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String normalize(String contentType) {
        if (contentType == null) {
            return "";
        }
        int semicolon = contentType.indexOf(';');
        String base = semicolon < 0 ? contentType : contentType.substring(0, semicolon);
        return base.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean startsWith(byte[] header, int offset, String ascii) {
        if (header.length < offset + ascii.length()) {
            return false;
        }
        for (int i = 0; i < ascii.length(); i++) {
            if (header[offset + i] != (byte) ascii.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isJpeg(byte[] h) {
        return h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
    }

    private static boolean isMp3(byte[] h) {
        if (startsWith(h, 0, "ID3")) {
            return true;
        }
        return h.length >= 2 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xE0) == 0xE0;
    }
}
