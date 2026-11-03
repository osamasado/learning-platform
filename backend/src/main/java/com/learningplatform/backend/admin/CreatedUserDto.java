package com.learningplatform.backend.admin;

/**
 * Wraps the created account with the raw activation token (#38). Until Phase 8's email delivery
 * exists, this is how the admin actually gets the token to the new user - there is no other way to
 * make the account usable yet, so this field is a deliberate, temporary stand-in for an email, not a
 * security-sensitive echo to suppress once email exists.
 */
public record CreatedUserDto(AdminUserDto user, String activationToken) {
}
