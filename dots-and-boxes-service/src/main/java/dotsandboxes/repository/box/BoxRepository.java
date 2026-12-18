package dotsandboxes.repository.box;

import dotsandboxes.model.Box;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The persistence access to the boxes of the boards.
 */
public interface BoxRepository extends JpaRepository<Box, String> {}
