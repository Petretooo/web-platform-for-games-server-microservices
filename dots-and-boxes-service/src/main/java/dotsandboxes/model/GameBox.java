package dotsandboxes.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The join row between a game and one of its boxes: who owns the box within the game.
 */
@Entity
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class GameBox {

  /**
   * The composite id of the row (game and box).
   */
  @EmbeddedId private GameBoxId gameBoxId;

  /**
   * The game the box belongs to.
   */
  @ManyToOne
  @MapsId("gameId")
  @JoinColumn(name = "game_id")
  @JsonProperty
  Game game;

  /**
   * The box of the game.
   */
  @ManyToOne
  @MapsId("boxId")
  @JoinColumn(name = "box_id")
  @JsonProperty
  Box box;

  /**
   * Whether the box is still unowned (available) or already drawn by a player.
   */
  @Column @JsonProperty boolean isBoxAvailable;

  /**
   * The id of the player owning the box, null while the box is unowned.
   */
  @Column @JsonProperty private String userId;
}
