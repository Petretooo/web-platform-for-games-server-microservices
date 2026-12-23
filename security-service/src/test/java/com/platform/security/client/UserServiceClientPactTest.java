package com.platform.security.client;

import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTest;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import com.platform.security.model.User;
import com.platform.security.util.RoleEnum;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * Consumer-driven contract tests (QA-04) for the security service's calls into the user
 * service. Each {@code @Pact} method pins one interaction of {@link UserServiceClient} - the
 * internal credential lookup (with the password hash), the public lookup, user creation and the
 * 404 shape - and the test then drives the real declarative client against Pact's mock server,
 * proving the wire shape deserializes into the security service's {@link User} model. The
 * generated pact is verified on the provider side by user-service's
 * {@code UserServicePactVerificationTest}.
 */
@PactConsumerTest
@PactTestFor(providerName = "user-service")
class UserServiceClientPactTest {

  private static final String INTERNAL_SECRET = "test-internal-secret";

  // Only the internal-service credential is pinned: the client sends no Accept
  // header, and Pact ignores headers the pact does not specify.
  private static final Map<String, String> REQUEST_HEADERS =
      Map.of("X-Internal-Service", INTERNAL_SECRET);

  private static final Map<String, String> JSON_HEADERS =
      Map.of("Content-Type", "application/json");

  @Pact(provider = "user-service", consumer = "security-service")
  V4Pact findInternalByUsernamePact(PactDslWithProvider builder) {

    return builder
        .given("a user alice exists")
        .uponReceiving("a request for alice's credentials by username")
        .path("/api/v1/internal/users/by-username/alice")
        .method("GET")
        .headers(REQUEST_HEADERS)
        .willRespondWith()
        .status(200)
        .headers(JSON_HEADERS)
        .body(
            newJsonBody(
                    body -> {
                      body.stringType("userId", "user-123");
                      body.stringType("username", "alice");
                      body.stringType("email", "alice@example.com");
                      body.stringType(
                          "password", "$2b$12$abcdefghijklmnopqrstuvABCDEFGHIJKLMNOPQRSTUV");
                      body.array(
                          "roles",
                          roles -> {
                            roles.object(role -> {
                              role.stringType("roleId", "role-1");
                              role.stringType("role", "ROLE_USER");
                              role.array(
                                  "permissions",
                                  permissions -> {
                                    permissions.object(permission -> {
                                      permission.stringType("permissionId", "perm-1");
                                      permission.stringType("permission", "READ");
                                    });
                                  });
                            });
                          });
                    })
                .build())
        .toPact(V4Pact.class);
  }

  @Pact(provider = "user-service", consumer = "security-service")
  V4Pact findInternalByUsernameNotFoundPact(PactDslWithProvider builder) {

    return builder
        .given("no user nobody exists")
        .uponReceiving("a request for nobody's credentials by username")
        .path("/api/v1/internal/users/by-username/nobody")
        .method("GET")
        .headers(REQUEST_HEADERS)
        .willRespondWith()
        .status(404)
        // RFC 7807 ProblemDetail responses carry this media type.
        .headers(Map.of("Content-Type", "application/problem+json"))
        .body(
            newJsonBody(
                    body -> {
                      body.stringType("type", "/errors/not-found");
                      body.stringType("title", "Not Found");
                      body.numberType("status", 404);
                      body.stringType("detail", "User not found: nobody");
                      body.stringType("instance", "/api/v1/internal/users/by-username/nobody");
                      body.stringType("requestId", "req-1");
                    })
                .build())
        .toPact(V4Pact.class);
  }

  @Pact(provider = "user-service", consumer = "security-service")
  V4Pact findByUsernamePact(PactDslWithProvider builder) {

    return builder
        .given("a user alice exists")
        .uponReceiving("a public request for alice by username")
        .path("/api/v1/users/by-username/alice")
        .method("GET")
        .headers(REQUEST_HEADERS)
        .willRespondWith()
        .status(200)
        .headers(JSON_HEADERS)
        .body(
            newJsonBody(
                    body -> {
                      body.stringType("userId", "user-123");
                      body.stringType("username", "alice");
                      body.stringType("email", "alice@example.com");
                      body.array(
                          "roles",
                          roles -> {
                            roles.object(role -> {
                              role.stringType("roleId", "role-1");
                              role.stringType("role", "ROLE_USER");
                            });
                          });
                    })
                .build())
        .toPact(V4Pact.class);
  }

  @Pact(provider = "user-service", consumer = "security-service")
  V4Pact createUserPact(PactDslWithProvider builder) {

    return builder
        .given("no user bob exists")
        .uponReceiving("a request to create user bob")
        .path("/api/v1/users")
        .method("POST")
        .headers(REQUEST_HEADERS)
        // The client serializes the whole User model, nulls and empty
        // collections included; the pact pins that exact shape.
        .body(
            "{\"userId\":null,\"username\":\"bob\",\"email\":\"bob@example.com\","
                + "\"password\":\"$2b$12$abcdefghijklmnopqrstuvABCDEFGHIJKLMNOPQRSTUV\","
                + "\"roles\":[],\"userStats\":null,\"rank\":null}")
        .willRespondWith()
        .status(201)
        .headers(JSON_HEADERS)
        .body(
            newJsonBody(
                    body -> {
                      body.stringType("userId", "user-456");
                      body.stringType("username", "bob");
                      body.stringType("email", "bob@example.com");
                      body.array(
                          "roles",
                          roles -> {
                            roles.object(role -> {
                              role.stringType("roleId", "role-1");
                              role.stringType("role", "ROLE_USER");
                            });
                          });
                    })
                .build())
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "findInternalByUsernamePact")
  void internalLookupDeserializesThePasswordHashAndRoles(MockServer mockServer) {

    User user = client(mockServer).findInternalByUsername("alice");

    assertThat(user.getUserId()).isEqualTo("user-123");
    assertThat(user.getUsername()).isEqualTo("alice");
    assertThat(user.getEmail()).isEqualTo("alice@example.com");
    assertThat(user.getPassword()).startsWith("$2b$12$");
    assertThat(user.getRoles()).hasSize(1);
    assertThat(user.getRoles().iterator().next().getRole()).isEqualTo(RoleEnum.ROLE_USER);
  }

  @Test
  @PactTestFor(pactMethod = "findInternalByUsernameNotFoundPact")
  void internalLookupOfAnUnknownUserIsA404(MockServer mockServer) {

    HttpStatusCodeException exception =
        assertThrows(
            HttpStatusCodeException.class,
            () -> client(mockServer).findInternalByUsername("nobody"));

    assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(UserServiceClient.isNotFound(exception)).isTrue();
  }

  @Test
  @PactTestFor(pactMethod = "findByUsernamePact")
  void publicLookupCarriesNoPasswordHash(MockServer mockServer) {

    User user = client(mockServer).findByUsername("alice");

    assertThat(user.getUserId()).isEqualTo("user-123");
    assertThat(user.getUsername()).isEqualTo("alice");
    assertThat(user.getPassword()).isNull();
    assertThat(user.getRoles()).hasSize(1);
  }

  @Test
  @PactTestFor(pactMethod = "createUserPact")
  void createUserReturnsTheCreatedUser(MockServer mockServer) {

    User created =
        client(mockServer)
            .createUser(
                new User(
                    "bob",
                    "bob@example.com",
                    "$2b$12$abcdefghijklmnopqrstuvABCDEFGHIJKLMNOPQRSTUV"));

    assertThat(created.getUserId()).isEqualTo("user-456");
    assertThat(created.getUsername()).isEqualTo("bob");
    assertThat(created.getEmail()).isEqualTo("bob@example.com");
    assertThat(created.getRoles()).hasSize(1);
  }

  /**
   * Builds the real declarative client against the mock server, mirroring the production
   * wiring in {@code UserServiceClientConfig} (base URL plus the internal-service header).
   */
  private static UserServiceClient client(MockServer mockServer) {

    RestClient restClient =
        RestClient.builder()
            .baseUrl(mockServer.getUrl())
            .defaultHeader("X-Internal-Service", INTERNAL_SECRET)
            .build();
    return HttpServiceProxyFactory.builder()
        .exchangeAdapter(RestClientAdapter.create(restClient))
        .build()
        .createClient(UserServiceClient.class);
  }
}
