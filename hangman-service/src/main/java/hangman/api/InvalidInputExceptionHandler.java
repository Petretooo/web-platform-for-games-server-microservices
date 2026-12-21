package hangman.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps invalid-input rejections (GAME-05: null/empty/multi-character guesses and invalid words)
 * to HTTP 400 instead of a 500.
 */
@RestControllerAdvice
public class InvalidInputExceptionHandler {

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<String> handleInvalidInput(IllegalArgumentException exception) {

    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(exception.getMessage());
  }
}
