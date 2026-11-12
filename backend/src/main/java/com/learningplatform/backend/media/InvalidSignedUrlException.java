package com.learningplatform.backend.media;

/** A media download link is expired, tampered with, or otherwise not validly signed. Maps to 403. */
public class InvalidSignedUrlException extends RuntimeException {

    public InvalidSignedUrlException() {
        super("This download link is invalid or has expired.");
    }
}
