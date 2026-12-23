package com.platform.userservice.repository.role;

import com.platform.userservice.model.Role;
import com.platform.userservice.util.RoleEnum;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * JPA repository of the seeded platform roles. Roles are reference data: they are looked up by
 * name and attached to accounts, never created or deleted through a user (CODE-04).
 */
@Repository
public interface RoleRepository extends JpaRepository<Role, String> {

  /**
   * Finds one seeded role with the given name. {@code findFirst} is deliberate: the old
   * {@code User.roles} cascade persisted a duplicate role row per signup, so the table can
   * hold several rows per name until the dedupe migration (V1.0.11) runs (CODE-04).
   *
   * @param role the role name to look up
   * @return one seeded role when present, empty otherwise
   */
  Optional<Role> findFirstByRole(RoleEnum role);
}
