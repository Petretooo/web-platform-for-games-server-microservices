package com.platform.userservice.web;

import com.platform.userservice.dto.UserCredentialsDto;
import com.platform.userservice.dto.UserResponse;
import com.platform.userservice.service.user.UserService;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * INTERNAL service-to-service surface of the user service: {@code /api/v1/internal/users}.
 * These endpoints return users INCLUDING the password hash for BCrypt authentication in
 * security-service, and the full user list for the leaderboard. The api-gateway blocks
 * {@code /api/v1/internal/**} from outside; only service-to-service calls (via Eureka) can reach
 * these endpoints. A missing user is a 404 (API-03).
 */
@Validated
@RestController
@RequestMapping(InternalUserController.INTERNAL_USERS_BASE_PATH)
@Hidden
@Tag(
    name = "Internal Users",
    description = "Service-to-service user surface (hidden from the public spec)")
public class InternalUserController {

  /**
   * Base path of the internal user collection.
   */
  static final String INTERNAL_USERS_BASE_PATH = "/api/v1/internal/users";

  /**
   * User service performing the account operations.
   */
  private final UserService userService;

  /**
   * Constructs the internal user controller over the user service.
   *
   * @param userService the service performing the account operations
   */
  public InternalUserController(UserService userService) {
    this.userService = userService;
  }

  /**
   * Returns every user (service-to-service only; the public collection is paginated).
   *
   * @return all persisted users
   */
  @Operation(
      summary = "Returns every user (service-to-service only; the public collection is paginated)")
  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<List<UserResponse>> listAllUsers() {

    List<UserResponse> users = userService.getAllUsers().stream().map(UserResponse::from).toList();
    return ResponseEntity.ok(users);
  }

  /**
   * Returns the user with the given id INCLUDING the password hash.
   *
   * @param userId id of the user whose credentials are requested
   * @return the credentials dto
   * @throws ResponseStatusException with 404 when no user matches the id
   */
  @Operation(summary = "Returns the user with the given id INCLUDING the password hash")
  @GetMapping(value = "/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserCredentialsDto> getUserCredentials(
      @PathVariable("userId") @NotBlank @Size(max = 100) String userId) {

    return ResponseEntity.ok(
        userService
            .findUserById(userId)
            .map(UserCredentialsDto::from)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + userId)));
  }

  /**
   * Returns the user with the given username INCLUDING the password hash.
   *
   * @param username username of the user whose credentials are requested
   * @return the credentials dto
   * @throws ResponseStatusException with 404 when no user matches the username
   */
  @Operation(summary = "Returns the user with the given username INCLUDING the password hash")
  @GetMapping(value = "/by-username/{username}", produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<UserCredentialsDto> getUserCredentialsByUsername(
      @PathVariable("username") @NotBlank @Size(max = 20) String username) {

    return ResponseEntity.ok(
        userService
            .findUserByUsername(username)
            .map(UserCredentialsDto::from)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + username)));
  }
}
