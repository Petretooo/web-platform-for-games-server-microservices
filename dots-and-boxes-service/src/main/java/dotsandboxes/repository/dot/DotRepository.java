package dotsandboxes.repository.dot;

import dotsandboxes.model.Dot;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The persistence access to the dots of the boards.
 */
public interface DotRepository extends JpaRepository<Dot, String> {}
