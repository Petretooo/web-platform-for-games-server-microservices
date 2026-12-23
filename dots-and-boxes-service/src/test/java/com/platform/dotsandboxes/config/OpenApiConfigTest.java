package com.platform.dotsandboxes.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;

/**
 * Verifies the published OpenAPI document (API-04): service identity and the platform Bearer
 * JWT security scheme every operation inherits.
 */
class OpenApiConfigTest {

  @Test
  void testOpenApiDocumentCarriesServiceIdentityAndBearerScheme() {

    OpenAPI openApi = new OpenApiConfig().openApi();

    assertThat(openApi.getInfo().getTitle()).isEqualTo("Dots and Boxes API");
    assertThat(openApi.getInfo().getVersion()).isEqualTo("1.0.0");
    assertThat(openApi.getSecurity()).hasSize(1);
    assertThat(openApi.getSecurity().get(0).get(OpenApiConfig.BEARER_SCHEME)).isEmpty();

    SecurityScheme scheme =
        openApi.getComponents().getSecuritySchemes().get(OpenApiConfig.BEARER_SCHEME);
    assertThat(scheme).isNotNull();
    assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
    assertThat(scheme.getScheme()).isEqualTo("bearer");
    assertThat(scheme.getBearerFormat()).isEqualTo("JWT");
  }
}
