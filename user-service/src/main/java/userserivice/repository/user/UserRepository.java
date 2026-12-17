package userserivice.repository.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import userserivice.model.User;

/**
 * JPA repository of the platform accounts.
 */
@Repository
public interface UserRepository extends JpaRepository<User, String> {

  /**
   * Finds the account with the given username; usernames are unique.
   *
   * @param username the login name to look up
   * @return the account when present, empty otherwise
   */
  Optional<User> findByUsername(String username);
}
