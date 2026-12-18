package dotsandboxes.repository.gameuser;

import dotsandboxes.model.GameUser;
import dotsandboxes.model.GameUserId;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The persistence access to the player join rows of the games: who took part in which game.
 *
 * <p>The repository exists so a player leaving a game can have his join row deleted explicitly;
 * the old code tried {@code Set.remove(user)} — a type-mismatch no-op — so the join rows leaked
 * forever (P1 fix).
 */
public interface GameUserRepository extends JpaRepository<GameUser, GameUserId> {}
