package com.learningplatform.backend.meeting;

/** A meeting provider call failed (network error, rejected credentials, provider outage, bad response). */
public class MeetingProviderException extends RuntimeException {

    public MeetingProviderException(String message, Throwable cause) {
        super(message, cause);
    }

    public MeetingProviderException(String message) {
        super(message);
    }
}
