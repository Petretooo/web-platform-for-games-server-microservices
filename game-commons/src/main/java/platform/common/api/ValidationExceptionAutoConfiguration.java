package platform.common.api;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Registers the shared field-level validation handler (API-01) in every
 * service that depends on game-commons. The handler is a
 * {@code @RestControllerAdvice} bean, so Spring's exception-handler
 * mapping picks it up for all controllers in the consuming service.
 */
@AutoConfiguration
public class ValidationExceptionAutoConfiguration {

  /**
   * The shared validation exception handler.
   *
   * @return the handler mapping validation failures to field-level 400s
   */
  @Bean
  public ValidationExceptionHandler validationExceptionHandler() {

    return new ValidationExceptionHandler();
  }
}
