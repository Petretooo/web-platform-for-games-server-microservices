package com.platform.security.dto.response;

/**
 * The message response: the single text reported back to the client,
 * e.g. the registration outcome. Immutable (API-01).
 *
 * @param message the message text reported to the client
 */
public record ResponseMessage(String message) {}
