package dotsandboxes.repository.gameuser;

import org.springframework.data.jpa.repository.JpaRepository;

import dotsandboxes.model.GameUser;
import dotsandboxes.model.GameUserId;

/**
 * P1 fix: enables explicit deletion of game_user join rows when a player
 * leaves. The old code tried Set&lt;User&gt;.remove(user) - a type-mismatch
 * no-op - so join rows leaked forever.
 */
public interface GameUserRepository extends JpaRepository<GameUser, GameUserId> {
}