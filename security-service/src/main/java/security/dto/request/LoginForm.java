package security.dto.request;

import lombok.Getter;
import lombok.Setter;

/**
 * The sign-in request: the username and the plain password typed at the login form.
 */
@Getter
@Setter
public class LoginForm {

  /**
   * The username typed at the login form.
   */
  private String username;

  /**
   * The plain password typed at the login form.
   */
  private String password;
}
