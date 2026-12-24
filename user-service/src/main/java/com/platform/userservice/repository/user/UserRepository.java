package com.platform.userservice.repository.user;

import com.platform.userservice.model.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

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

  /**
   * Lists every account with its roles fetched in the same query (DB-05): the plain {@code
   * findAll()} left the LAZY {@code roles} collection to one extra query per account, which the
   * controllers then loaded while mapping to {@code UserResponse}.
   *
   * @return every account, roles initialized
   */
  @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.roles")
  List<User> findAllWithRoles();
}
