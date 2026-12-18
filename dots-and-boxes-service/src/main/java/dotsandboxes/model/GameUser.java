package dotsandboxes.model;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

/**
 * The join row between a game and one of its players: the player took part in the game.
 */
@Entity
@Table(name = "game_user")
@Setter
@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class GameUser {

  /**
   * The composite id of the row (game and user).
   */
  @EmbeddedId private GameUserId dotsAndBoxesGameUserId;
}
