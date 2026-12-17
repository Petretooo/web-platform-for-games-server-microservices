package userserivice.dto;

import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import userserivice.model.Role;
import userserivice.model.User;

/**
 * INTERNAL transport object carrying the user INCLUDING the password hash, so security-service can
 * run BCrypt authentication against it. Only served on /api/v1/users/internal/** which the
 * api-gateway blocks from outside; all service-to-service calls reach it via Eureka
 * (http://user-service/...).
 */
@Getter
@Setter
@NoArgsConstructor
public class UserCredentialsDto {

  /**
   * Generated UUID identifying the account.
   */
  private String userId;

  /**
   * Unique login name.
   */
  private String username;

  /**
   * Unique email address.
   */
  private String email;

  /**
   * BCrypt password hash the authentication runs against.
   */
  private String password;

  /**
   * Roles granted to the account.
   */
  private Set<Role> roles;

  /**
   * Maps a persisted user to the internal credentials dto.
   *
   * @param user the account to map
   * @return the credentials dto carrying the account, including its password hash
   */
  public static UserCredentialsDto from(User user) {

    UserCredentialsDto dto = new UserCredentialsDto();
    dto.setUserId(user.getUserId());
    dto.setUsername(user.getUsername());
    dto.setEmail(user.getEmail());
    dto.setPassword(user.getPassword());
    dto.setRoles(user.getRoles());
    return dto;
  }
}
