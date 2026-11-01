package com.learningplatform.backend.common;

/**
 * A request was well-formed (passed bean validation) but refers to
 * something that doesn't exist or doesn't make sense in context — e.g. a
 * course slug that isn't a real published course. Maps to 400, not 404,
 * because the problem is with the request body, not a missing resource at
 * the requested URL.
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
