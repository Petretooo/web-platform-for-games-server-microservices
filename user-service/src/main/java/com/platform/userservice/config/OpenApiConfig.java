package com.platform.userservice.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The published OpenAPI document for this service (API-04): service identity and the platform
 * Bearer JWT security scheme applied to every operation. Public endpoints opt out with
 * {@code @SecurityRequirements} on the operation.
 */
@Configuration
public class OpenApiConfig {

  /** Name of the Bearer JWT security scheme, referenced by every operation. */
  static final String BEARER_SCHEME = "bearerAuth";

  /**
   * Builds the OpenAPI document served at {@code /v3/api-docs} and rendered by Swagger UI at
   * {@code /swagger-ui.html}.
   *
   * @return the service's OpenAPI document
   */
  @Bean
  OpenAPI openApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("User Service API")
                .description(
                    "User accounts and profiles under /api/v1/users. The internal credential surface is service-to-service only and hidden from this spec.")
                .version("1.0.0"))
        .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
        .components(
            new Components()
                .addSecuritySchemes(
                    BEARER_SCHEME,
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Platform JWT issued by POST /api/v1/auth/tokens")));
  }
}
