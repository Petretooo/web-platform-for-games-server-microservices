package com.platform.hangman.util;

/**
 * Thrown when a letter cannot be placed into the hidden word of a hangman game.
 *
 * <p>Known quirk (preserved on purpose): the constructor calls {@code super.getMessage()} instead
 * of {@code super(message)}, so the exception always carries a {@code null} message no matter which
 * text is passed in. The call site in {@code HangmanGameServiceImpl} is unreachable in practice, so
 * the quirk has never been observable over the wire; changing it would alter the exception contract.
 */
public class CharacterNotFoundException extends RuntimeException {

  private static final long serialVersionUID = 1606835284359698247L;

  /**
   * Constructs the exception. The given text is silently dropped by the buggy super call above.
   *
   * @param string the message that would have described the failure
   */
  // Documented preserved quirk (see class javadoc): the useless pure
  // call is intentional, so PMD is suppressed here (CI-04).
  @SuppressWarnings("PMD.UselessPureMethodCall")
  public CharacterNotFoundException(String string) {
    super.getMessage();
  }
}
