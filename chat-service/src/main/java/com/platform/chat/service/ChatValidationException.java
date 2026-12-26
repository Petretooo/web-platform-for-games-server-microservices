package com.platform.chat.service;

/**
 * A chat message that failed validation (CHAT-05): blank, whitespace-only or over the maximum
 * length. The controller turns it into a STOMP ERROR frame for the sender, so the rejection is
 * visible instead of silently dropping or persisting the message.
 */
public class ChatValidationException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /**
   * Constructs the exception with the reason the message was rejected.
   *
   * @param reason why the message was rejected
   */
  public ChatValidationException(String reason) {
    super(reason);
  }
}
